param(
    [Parameter(Mandatory)][ValidateSet('1.20.1-forge','1.20.1-fabric',
        '1.21.1-neoforge','26.1.2-neoforge')][string]$Target,
    [Parameter(Mandatory)][string]$M1ArchiveDirectory,
    [Parameter(Mandatory)][string]$CandidateWorldDirectory,
    [Parameter(Mandatory)][string[]]$GraphModId,
    [switch]$RequireOriginalCopy,
    [switch]$OriginalRecovery,
    [string]$ReceiptPath
)
$ErrorActionPreference = 'Stop'

# These are the complete stopped M1 SHA256SUMS digests, not hashes of a
# transplanted profile or of one SavedData file. A different source is not M1.
$known = @{
    '1.20.1-forge' = @{world='monitor-2e10a818f001'; manifest='29EAF000EC58516C3B83F9FE3B60309FB0E93F5E44A4EE0813F95D1D55B9C595'}
    '1.20.1-fabric' = @{world='monitor-2e10a818f002'; manifest='31AE8B38CC750DE50DC45CB5FDDED7B6A1395656FC715F90AC5BB021BF1331C8'}
    '1.21.1-neoforge' = @{world='monitor-2e10a818f003'; manifest='9AC8F50CAA2ED37613E99681385C48A2E52BA0A2512B5C594BED1B0EDAFD581C'}
    '26.1.2-neoforge' = @{world='monitor-2e10a818f004'; manifest='07A3B4ACD57BD9D532E2187744FFF2E5BDF3FFBFA41A35A46B0E1695032BD998'}
}
function Assert-Owners([string]$target, [string[]]$ids, [bool]$recovery) {
    if (@($ids | Where-Object { $_ -cnotmatch '^[a-z][a-z0-9_]*$' }).Count -ne 0 -or
            @($ids | Select-Object -Unique).Count -ne $ids.Count) {
        throw 'M1 owner preflight requires distinct loader mod IDs'
    }
    $required = if ($recovery) { @('ae2craftingtime','ae2issuesmonitor','ae2') }
        else { @('ae2craftingcore','ae2issuesmonitor','ae2') }
    if ($recovery -and @($ids | Where-Object { $_ -cin @(
            'ae2craftingcore','ae2craftingguide','ae2craftingdebug') }).Count -ne 0) {
        throw 'Original recovery must not include split Core, Guide or Debug'
    }
    if ($target -cne '1.20.1-fabric') { $required += 'guideme' }
    $missing = @($required | Where-Object { $_ -cnotin $ids })
    if ($missing.Count -ne 0) {
        throw "M1 saved content owner is missing: $($missing -join ', '); restore its matching binary before boot"
    }
    return $required
}

$archive = [IO.Path]::GetFullPath($M1ArchiveDirectory)
$world = [IO.Path]::GetFullPath($CandidateWorldDirectory)
function Test-InDirectory([string]$path, [string]$directory) {
    return $path.TrimEnd('\','/').Equals($directory.TrimEnd('\','/'), [StringComparison]::OrdinalIgnoreCase) -or
        $path.StartsWith($directory.TrimEnd('\','/') + [IO.Path]::DirectorySeparatorChar,
            [StringComparison]::OrdinalIgnoreCase)
}
function Assert-NoReparseAncestor([string]$path) {
    $cursor = $path
    while ($cursor) {
        if (Test-Path -LiteralPath $cursor) {
            $item = Get-Item -LiteralPath $cursor -Force
            if (($item.Attributes -band [IO.FileAttributes]::ReparsePoint) -ne 0) {
                throw 'M1 preflight paths must not traverse filesystem links'
            }
        }
        $parent = [IO.Directory]::GetParent($cursor)
        $cursor = if ($parent) { $parent.FullName } else { $null }
    }
}
Assert-NoReparseAncestor $archive
Assert-NoReparseAncestor $world
if ((Test-InDirectory $world $archive) -or (Test-InDirectory $archive $world)) {
    throw 'Candidate world must be a separate disposable copy outside the M1 archive'
}
if ($OriginalRecovery -and !$RequireOriginalCopy) {
    throw 'Original recovery requires RequireOriginalCopy before boot'
}
$sumPath = Join-Path $archive 'SHA256SUMS'
if (!(Test-Path -LiteralPath $sumPath -PathType Leaf) -or
        (Get-FileHash -LiteralPath $sumPath -Algorithm SHA256).Hash -cne $known[$Target].manifest) {
    throw 'M1 source archive is not the audited stopped manifest for this target'
}
$expectedPrefix = "saves\$($known[$Target].world)\"
$originalFiles = [Collections.Generic.HashSet[string]]::new([StringComparer]::Ordinal)
$worldEntries = 0
$count = 0
foreach ($line in Get-Content -LiteralPath $sumPath) {
    if ($line -cnotmatch '^([A-Fa-f0-9]{64})  ([^:]+)$') { throw 'Malformed M1 archive manifest' }
    $digest = $Matches[1]
    $relative = $Matches[2]
    if ([IO.Path]::IsPathRooted($relative) -or $relative -match '(^|[\\/])\.\.([\\/]|$)' -or
            $relative -match '(^|[\\/])\.([\\/]|$)') { throw 'M1 manifest path escapes archive' }
    $file = Join-Path $archive $relative
    Assert-NoReparseAncestor $file
    if (!(Test-Path -LiteralPath $file -PathType Leaf) -or
            (Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash -ine $digest) {
        throw "M1 source archive hash mismatch: $relative"
    }
    if ($relative.StartsWith($expectedPrefix, [StringComparison]::Ordinal)) { $worldEntries++ }
    if ($RequireOriginalCopy -and $relative.StartsWith($expectedPrefix, [StringComparison]::Ordinal)) {
        $inside = $relative.Substring($expectedPrefix.Length)
        if (!$originalFiles.Add($inside)) { throw "Duplicate M1 world file: $inside" }
        $copiedFile = Join-Path $world $inside
        Assert-NoReparseAncestor $copiedFile
        if (!(Test-Path -LiteralPath $copiedFile -PathType Leaf) -or
                (Get-FileHash -LiteralPath $copiedFile -Algorithm SHA256).Hash -ine $digest) {
            throw "M1 candidate copy differs from stopped source: $inside"
        }
    }
    $count++
}
if ($count -lt 10 -or $worldEntries -lt 5) { throw 'M1 manifest lacks complete stopped world' }
if ($RequireOriginalCopy) {
    foreach ($candidateFile in Get-ChildItem -LiteralPath $world -Force -Recurse) {
        if (($candidateFile.Attributes -band [IO.FileAttributes]::ReparsePoint) -ne 0) {
            throw 'M1 candidate copy contains a filesystem link'
        }
        if ($candidateFile.PSIsContainer) { continue }
        $inside = $candidateFile.FullName.Substring($world.Length).TrimStart('\','/')
        if (!$originalFiles.Contains($inside)) {
            throw "M1 candidate copy contains an unreviewed file: $inside"
        }
    }
}
if ((Split-Path -Leaf $world) -cne $known[$Target].world -or
        !(Test-Path -LiteralPath $world -PathType Container) -or
        !(Test-Path -LiteralPath (Join-Path $world 'level.dat') -PathType Leaf) -or
        !(Test-Path -LiteralPath (Join-Path $world '.monitor-disposable') -PathType Leaf)) {
    throw 'Candidate is not a marked disposable M1 descendant world'
}
$name = Split-Path -Leaf $world
if ((Get-Content -LiteralPath (Join-Path $world '.monitor-disposable') -Raw).Trim() -cne $name) {
    throw 'Candidate world marker does not match its folder'
}
$requiredOwners = @(Assert-Owners $Target $GraphModId ([bool]$OriginalRecovery))
$receipt = [ordered]@{
    schema = 1; result = 'PASS'; target = $Target; sourceWorld = $known[$Target].world
    candidateWorld = $name; archiveManifestSha256 = $known[$Target].manifest
    archiveFileCount = $count; worldFileCount = $worldEntries
    originalBytesChecked = [bool]$RequireOriginalCopy
    originalRecovery = [bool]$OriginalRecovery
    requiredOwners = $requiredOwners; graphModIds = @($GraphModId)
}
if ($ReceiptPath) {
    $absoluteReceipt = [IO.Path]::GetFullPath($ReceiptPath)
    if ($absoluteReceipt -cne $ReceiptPath) { throw 'ReceiptPath must be absolute and normalized' }
    Assert-NoReparseAncestor $absoluteReceipt
    if ((Test-InDirectory $absoluteReceipt $archive) -or (Test-InDirectory $absoluteReceipt $world)) {
        throw 'ReceiptPath must be outside the protected source archive and candidate world'
    }
    $receipt | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath $absoluteReceipt -Encoding UTF8
}
$receipt | ConvertTo-Json -Depth 5
