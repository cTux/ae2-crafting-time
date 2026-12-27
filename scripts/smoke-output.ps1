# One queue for all worktrees. Never infer ownership from an archive root or a drive scan.
param(
    [Parameter(Mandatory)][ValidateSet('Begin','Record','Prepare','Clean')][string]$Mode,
    [ValidatePattern('^[a-f0-9]{40}$')][string]$ReleaseCommit,
    [switch]$AfterSmoke, [switch]$KeepEvidence,
    [string]$Campaign, [string]$Archive, [string[]]$Live, [string[]]$Bundles
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$common = & git -C $root rev-parse --path-format=absolute --git-common-dir
if ($LASTEXITCODE -or !$common) { throw 'Cannot locate the smoke cleanup queue' }
$queue = Join-Path $common 'ae2ct-smoke-output'
$lock = Join-Path $queue 'campaign.lock'

function Assert-PlainPath([string]$Path) {
    for ($dir = [IO.DirectoryInfo]::new($Path); $dir; $dir = $dir.Parent) {
        if ($dir.Attributes -band [IO.FileAttributes]::ReparsePoint) { throw "Linked path: $dir" }
        if ($dir.Name -match '^(\.codex-dedicated-fixtures|\.split-release|\.git|prepared|saves)$') {
            throw "Protected path: $dir"
        }
    }
}

function Get-OutputFiles([string]$Path) {
    foreach ($item in Get-ChildItem -LiteralPath $Path -Force) {
        if ($item.Attributes -band [IO.FileAttributes]::ReparsePoint -or
            $item.Name -match '^(\.git|\.?pause(d)?|resume|hold|keep|\.ae2-crafting-time-dedicated-fixture|\.provisioning-owner|receipts|server\.properties|level\.dat|saves|\.codex-dedicated-fixtures|\.split-release)(\.|$)') {
            throw "Protected content: $($item.FullName)"
        }
        if ($item.PSIsContainer) { Get-OutputFiles $item.FullName }
        $item
    }
}

function Remove-Output([string]$Path, $Items) {
    # Postorder, nonrecursive deletion. Never remove new arrivals.
    foreach ($item in $Items) {
        if ($item.PSIsContainer) { [IO.Directory]::Delete($item.FullName) }
        else {
            Remove-Item -LiteralPath $item.FullName -Force
            $totals.bytes += $item.Length
            if ($item.Extension -eq '.png') { $totals.screenshots++ }
        }
    }
    [IO.Directory]::Delete($Path)
}

function Get-Stamp($Items, [string]$Path) {
    # Relative names also identify a previous-* report rotated by ubuntu-smoke.py.
    $lines = foreach ($item in $Items) {
        $name = $item.FullName.Substring($Path.Length)
        if ($item.PSIsContainer) { "D $name" }
        else { "$name $($item.Length) $($item.LastWriteTimeUtc.Ticks)" }
    }
    $sha = [Security.Cryptography.SHA256]::Create()
    try { [Convert]::ToBase64String($sha.ComputeHash([Text.Encoding]::UTF8.GetBytes(($lines | Sort-Object) -join '\n'))) }
    finally { $sha.Dispose() }
}

function Get-OutputKind([string]$Path) {
    $p = $Path.Replace('\','/')
    if ($p -cmatch '/build/ui-smoke/campaigns/[0-9]{8}T[0-9]{9}Z/(compatible|latest)$') { return 'campaign' }
    if ($p -cmatch '/build/ui-smoke/bundle-cache/(split/)?[a-f0-9]{12}/[a-f0-9]{12}/[0-9.]+-[a-z]+/(compatible|latest)/(base/[a-z0-9-]+|catalogue/[A-Za-z0-9-]+)$') { return 'bundle' }
    if ($p -cmatch '/build/ui-smoke/[0-9.]+-[a-z]+/(compatible|latest)/(previous-[a-z0-9_]+/)?[a-z0-9-]+$') { return 'live' }
    if ($p -cmatch '/[0-9]{8}T[0-9]{9}Z-[a-f0-9]{8}$') { return 'archive' }
    throw "Unexpected smoke output path: $Path"
}

if ($Mode -eq 'Prepare') {
    $commit = & git -C $root rev-parse HEAD
    if ($LASTEXITCODE -or $commit -notmatch '^[a-f0-9]{40}$') { throw 'Missing release commit' }
    $scratch = Join-Path $root "build/release-temp/$commit"
    $marker = Join-Path $scratch '.release-scratch'
    if ((Test-Path -LiteralPath $scratch) -and !(Test-Path -LiteralPath $marker -PathType Leaf)) {
        throw "Refusing to adopt an existing directory: $scratch"
    }
    [IO.Directory]::CreateDirectory($scratch) | Out-Null
    Assert-PlainPath $scratch
    if (!(Test-Path -LiteralPath $marker)) {
        [IO.File]::Open($marker,'CreateNew','Write','None').Dispose()
    }
    [IO.Directory]::CreateDirectory($queue) | Out-Null
    return $scratch
}

if ($Mode -eq 'Begin') {
    [IO.Directory]::CreateDirectory($queue) | Out-Null
    # Shared while building, launching and archiving. The OS releases this even on cancellation.
    return [IO.File]::Open($lock,'OpenOrCreate','Read','Read')
}
if ($Mode -eq 'Record') {
    $records = foreach ($path in @($Campaign,$Archive) + $Live + $Bundles | Sort-Object -Unique) {
        if (!$path -or !(Test-Path -LiteralPath $path -PathType Container)) { continue }
        $full = [IO.Path]::GetFullPath($path)
        try {
            Assert-PlainPath $full
            $kind = Get-OutputKind $full
            $identity = switch ($kind) {
                'bundle' { 'bundle-identity.json' }
                'live' { 'status.json' }
                default { 'gate.json' }
            }
            $info = Get-Content -LiteralPath (Join-Path $full $identity) -Raw | ConvertFrom-Json
            if ($kind -eq 'bundle') {
                if (!$info.bundleSha256) { continue }
            } elseif ($kind -eq 'live') {
                if (!$info.runId -or $null -eq $info.exitCode -or $info.phase -notin 'passed','failed') { continue }
            } elseif ($info.cleanupResult -ne 'PASS' -or $info.archiveResult -ne 'PASS' -or
                $info.runId -ne (Split-Path (Split-Path $Campaign) -Leaf)) { continue }
            $items = @(Get-OutputFiles $full)
            @{path=$full; stamp=Get-Stamp $items $full; keep=[bool]$KeepEvidence}
        } catch { Write-Warning "Skipped smoke output $full. $_" }
    }
    if ($records) {
        $file = Join-Path $queue ([guid]::NewGuid().ToString('N') + '.json')
        ConvertTo-Json -InputObject @($records) | Set-Content -LiteralPath $file -Encoding UTF8
    }
    return
}

if (!(Test-Path -LiteralPath $queue)) { return }
# A deployment can finish while a different worktree is running a smoke.
# Publish its cleanup request atomically before attempting the exclusive lock.
if ($ReleaseCommit) {
    $request = Join-Path $queue ("deploy-$ReleaseCommit-" + [guid]::NewGuid().ToString('N'))
    [IO.File]::WriteAllText("$request.tmp",$root)
    [IO.File]::Move("$request.tmp",$request)
}
try { $lease = [IO.File]::Open($lock,'OpenOrCreate','ReadWrite','None') }
catch [IO.IOException] { Write-Warning 'Smoke output in use. Cleanup deferred until the last active smoke finishes.'; return }
try {
    $totals = @{ bytes=0L; screenshots=0 }
    $requests = @(Get-ChildItem -LiteralPath $queue -File -Filter 'deploy-*' | Where-Object {
        $_.Name -cmatch '^deploy-[a-f0-9]{40}-[a-f0-9]{32}$' -and !($_.Attributes -band [IO.FileAttributes]::ReparsePoint)
    })
    if ($requests.Count) {
        $AfterSmoke = $false
        $worktrees = @(git -C $root worktree list --porcelain | Where-Object { $_.StartsWith('worktree ') } |
            ForEach-Object { [IO.Path]::GetFullPath($_.Substring(9)) })
        foreach ($request in $requests) {
            $checkout = [IO.File]::ReadAllText($request.FullName)
            if ($checkout -notin $worktrees) { throw 'Release cleanup requires a registered worktree' }
            $commit = $request.Name.Substring(7,40)
            $scratch = Join-Path $checkout "build/release-temp/$commit"
            if (Test-Path -LiteralPath (Join-Path $scratch '.release-scratch') -PathType Leaf) {
                Assert-PlainPath $scratch
                Remove-Output $scratch @(Get-OutputFiles $scratch)
            }
            Remove-Item -LiteralPath $request.FullName
        }
    }
    $head = if ($AfterSmoke) { (git -C $root rev-parse HEAD).Substring(0,12) }
    foreach ($file in Get-ChildItem -LiteralPath $queue -File -Filter '*.json') {
        if ($file.Name -notmatch '^[a-f0-9]{32}\.json$' -or $file.Attributes -band [IO.FileAttributes]::ReparsePoint) { continue }
        $pending = @()
        foreach ($record in (Get-Content -LiteralPath $file.FullName -Raw | ConvertFrom-Json)) {
            try {
                $path = [IO.Path]::GetFullPath($record.path)
                $kind = Get-OutputKind $path
                if ($AfterSmoke -and ($record.keep -or ($kind -eq 'bundle' -and
                        $path.Replace('\','/').Contains("/bundle-cache/$head/")))) {
                    $pending += $record
                    continue
                }
                $candidates = @($path)
                if ($kind -eq 'live') {
                    $parent = Split-Path $path
                    if (Test-Path -LiteralPath $parent) {
                        Assert-PlainPath $parent
                        foreach ($old in Get-ChildItem -LiteralPath $parent -Directory -Filter 'previous-*') {
                            $candidates += Join-Path $old.FullName (Split-Path $path -Leaf)
                        }
                    }
                }
                foreach ($candidate in $candidates) {
                    if (!(Test-Path -LiteralPath $candidate -PathType Container)) { continue }
                    Assert-PlainPath $candidate
                    $items = @(Get-OutputFiles $candidate)
                    if ((Get-Stamp $items $candidate) -cne $record.stamp) { continue }
                    Remove-Output $candidate $items
                    # Only prune empty, generated ancestors below the smoke root.
                    if ($kind -ne 'archive') {
                        $parent = Split-Path -Parent $candidate
                        while ($parent.Replace('\','/') -match '/build/ui-smoke/.+') {
                            if (Get-ChildItem -LiteralPath $parent -Force) { break }
                            [IO.Directory]::Delete($parent,$false)
                            $parent = Split-Path -Parent $parent
                        }
                    }
                    break
                }
            } catch { $pending += $record; Write-Warning "Smoke cleanup skipped $($record.path). $_" }
        }
        if (!$pending.Count) { Remove-Item -LiteralPath $file.FullName }
        else {
            ConvertTo-Json -InputObject $pending | Set-Content -LiteralPath $file.FullName -Encoding UTF8
        }
    }
    Write-Host "Cleanup removed $($totals.bytes) bytes including $($totals.screenshots) screenshots."
} finally { $lease.Dispose() }
