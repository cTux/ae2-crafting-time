$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$script = Join-Path $PSScriptRoot 'split-release.ps1'
$receipts = Join-Path $root '.split-release'
$before = if (Test-Path -LiteralPath $receipts) {
    @(Get-ChildItem -LiteralPath $receipts -Recurse -File | ForEach-Object FullName)
} else { @() }

$compare = & $script -Mode Compare 2>&1
if ($LASTEXITCODE) { throw 'Split comparison failed' }
if (@($compare | Where-Object { $_ -match '^\{"product":"(core|time|guide|monitor|debug)"' }).Count -ne 20) {
    throw 'Split comparison must cover twenty product/target pairs'
}
$preview = & $script -Mode Preview 6>&1 2>&1
if ($LASTEXITCODE -or -not @($preview | Where-Object { $_ -match '^Approval digest: [0-9a-f]{64}$' }).Count) {
    throw 'Split preview lacks an approval digest'
}
$files = ($preview[0] | ConvertFrom-Json).files
if ($files.Count -ne 20) { throw 'Expected all five products' }
foreach ($file in $files) {
    $notes = $file.uploadMetadata.changelog
    if (!$notes -or $notes -ne $file.changelog -or
        (($notes -match '#740') -ne ($file.product -eq 'core' -and $file.target -eq '1.21.1-neoforge')) -or
        (($notes -match '#789') -ne ($file.product -eq 'time' -and $file.target -eq '1.20.1-forge')) -or
        (($notes -match '#786') -ne ($file.product -eq 'time' -and $file.target -eq '1.21.1-neoforge'))) {
        throw "Unexpected notes for $($file.fileName)"
    }
}
$digest = [regex]::Match(([string]::Join("`n", @($preview))), 'Approval digest: ([0-9a-f]{64})').Groups[1].Value
$errorText = $null
try { & $script -Mode Stage -ApprovalDigest ('0' * 64) -AuthorSettingsVerified 2>&1 | Out-Null }
catch { $errorText = $_.Exception.Message }
if ($errorText -notmatch 'Approval digest') { throw 'Wrong digest did not block staging' }
$after = if (Test-Path -LiteralPath $receipts) {
    @(Get-ChildItem -LiteralPath $receipts -Recurse -File | ForEach-Object FullName)
} else { @() }
if (($before -join "`n") -ne ($after -join "`n")) { throw 'Comparison or rejected stage wrote receipts' }

# The function shadows curl.exe. Refuse to exercise Stage if command resolution
# could reach the network instead of this deterministic upload stand-in.
$priorToken = $env:CURSEFORGE_TOKEN
$env:CURSEFORGE_TOKEN = 'offline-test-token'
$global:uploadCount = 0
$global:failAt = 2
function script:curl.exe {
    $global:uploadCount++
    if ($global:uploadCount -eq $global:failAt) {
        $global:LASTEXITCODE = 22
        return '{"error":"simulated rejection","token":"offline-test-token"}'
    }
    $global:LASTEXITCODE = 0
    return ('{"id":' + (1000 + $global:uploadCount) + '}')
}
if ((Get-Command curl.exe).CommandType -ne 'Function') { throw 'curl mock did not shadow the native command' }
$testRoot = Join-Path $receipts ('offline-test-' + [guid]::NewGuid().ToString('N'))
try {
    $first = Join-Path $testRoot 'partial'
    $errorText = $null
    try { & $script -Mode Stage -ApprovalDigest $digest -AuthorSettingsVerified -AuthorFileListVerified -ReceiptDirectory $first 2>&1 | Out-Null }
    catch { $errorText = $_.Exception.Message }
    if ($errorText -notmatch 'simulated rejection' -or $global:uploadCount -ne 2) { throw 'Mocked partial upload did not stop at the failed response' }
    $coreReceipts = @(Get-ChildItem (Join-Path $first 'core/1.0.2') -Filter '*.json')
    if ($coreReceipts.Count -ne 2 -or (Test-Path (Join-Path $first 'core/1.0.2/completed.json'))) { throw 'Partial Core upload advanced completion' }
    $pending = Get-Content (Join-Path $first 'core/1.0.2/1.20.1-fabric.json') -Raw | ConvertFrom-Json
    if ($pending.status -ne 'uncertain' -or $pending.error -notmatch 'simulated rejection' -or $pending.error -match 'offline-test-token') {
        throw 'Failed upload receipt lost its sanitized diagnostic'
    }
    $errorText = $null
    try { & $script -Mode Stage -ApprovalDigest $digest -AuthorSettingsVerified -AuthorFileListVerified -ReceiptDirectory $first 2>&1 | Out-Null }
    catch { $errorText = $_.Exception.Message }
    if ($errorText -notmatch 'Uncertain receipt' -or $global:uploadCount -ne 2) { throw 'Uncertain receipt permitted a duplicate upload' }

    $second = Join-Path $testRoot 'product-boundary'
    $global:uploadCount = 0
    $global:failAt = 5
    try { & $script -Mode Stage -ApprovalDigest $digest -AuthorSettingsVerified -AuthorFileListVerified -ReceiptDirectory $second 2>&1 | Out-Null }
    catch { }
    if ($global:uploadCount -ne 5 -or -not (Test-Path (Join-Path $second 'core/1.0.2/completed.json')) -or
        (Test-Path (Join-Path $second 'time/2.0.1/completed.json')) -or (Test-Path (Join-Path $second 'debug'))) {
        throw 'One product failure advanced another product incorrectly'
    }

    # Run verification against copies, with no way to touch the real smoke queue.
    $fixture = Join-Path $testRoot 'verify'
    foreach ($dir in 'scripts','gradle','build') {
        New-Item -ItemType Directory -Path (Join-Path $fixture $dir) -Force | Out-Null
    }
    foreach ($name in 'split-release.ps1','split-release.json','release-matrix.json') {
        Copy-Item -LiteralPath "$PSScriptRoot/$name" -Destination "$fixture/scripts"
    }
    Copy-Item -LiteralPath "$root/gradle/mod-versions.properties" -Destination "$fixture/gradle"
    Copy-Item -LiteralPath "$root/build/split-artifacts" -Recurse -Destination "$fixture/build"
    'param($Mode,$ReleaseCommit); if (!$ReleaseCommit) { throw "Missing release commit" }; if ($Mode -ne "Clean") { throw "Unexpected mode" }; "clean"' |
        Set-Content -LiteralPath "$fixture/scripts/smoke-output.ps1"
    $verifyScript = "$fixture/scripts/split-release.ps1"
    $arguments = @{ApprovalDigest=$digest; ReceiptDirectory="$fixture/receipts"}
    $global:failAt = -1
    & $verifyScript -Mode Stage @arguments -AuthorSettingsVerified -AuthorFileListVerified
    function script:gh {
        $global:LASTEXITCODE = 0
        @{isDraft=$false; assets=@($files | ForEach-Object {
            @{name=$_.fileName; digest="sha256:$($_.sha256)"}
        })} | ConvertTo-Json -Depth 4
    }
    $original = $files[-1].sha256
    $files[-1].sha256 = 'wrong'
    $errorText = $null
    try { & $verifyScript -Mode Verify @arguments } catch { $errorText = $_.Exception.Message }
    if ($errorText -notmatch 'GitHub asset mismatch') { throw "Unexpected verification result $errorText" }
    $files[-1].sha256 = $original
    $verified = @(& $verifyScript -Mode Verify @arguments)
    if ($verified.Count -ne 1 -or $verified[0] -ne 'clean') { throw 'Verified deployment did not clean once' }
    $arguments.ReceiptDirectory = $first
    $errorText = $null
    try { & $verifyScript -Mode Verify @arguments } catch { $errorText = $_.Exception.Message }
    if ($errorText -notmatch 'Unconfirmed CurseForge receipt') { throw 'Partial deployment passed verification' }
} finally {
    Remove-Item Function:\gh -ErrorAction SilentlyContinue
    Remove-Item Function:\curl.exe -ErrorAction SilentlyContinue
    $env:CURSEFORGE_TOKEN = $priorToken
    if (Test-Path $testRoot) {
        $resolvedTestRoot = (Resolve-Path -LiteralPath $testRoot).Path
        $resolvedReceipts = (Resolve-Path -LiteralPath $receipts).Path
        if ((Split-Path -Parent $resolvedTestRoot) -ne $resolvedReceipts -or (Split-Path -Leaf $resolvedTestRoot) -notmatch '^offline-test-[0-9a-f]{32}$') { throw 'Unsafe test cleanup path' }
        Remove-Item -LiteralPath $resolvedTestRoot -Recurse -Force
    }
}
Write-Host 'Split release offline guards passed.'
