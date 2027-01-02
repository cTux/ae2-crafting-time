$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$script = Join-Path $PSScriptRoot 'split-release.ps1'
$receipts = Join-Path $root '.split-release'
$before = if (Test-Path -LiteralPath $receipts) {
    @(Get-ChildItem -LiteralPath $receipts -Recurse -File | ForEach-Object FullName)
} else { @() }

& python "$PSScriptRoot/test-compare-split-jars.py"
if ($LASTEXITCODE) { throw 'Version comparison checks failed' }

# Simulate a partial Core release followed by the previous complete set.
$settings = Get-Content "$PSScriptRoot/split-release.json" -Raw | ConvertFrom-Json
$products = $settings.products
$versions = ConvertFrom-StringData (Get-Content "$root/gradle/mod-versions.properties" -Raw)
function Read-Version($id, $target) {
    $override = $versions["$($id)Version.$target"]
    if ($override) { return $override }
    return $versions["$($id)Version"]
}
$matrix = Get-Content "$PSScriptRoot/release-matrix.json" -Raw | ConvertFrom-Json
$mockReleases = @()
$downloads = @{}
foreach ($mod in $products) {
    $prefix = if ($mod.id -eq 'time') { '' } else { "$($mod.id)-" }
    $assets = foreach ($entry in $matrix) {
        if ($entry.products -and $mod.id -notin $entry.products) { continue }
        $suffix = "$($entry.loader)-$($entry.minecraftVersion).jar"
        $jar = "$root/build/split-artifacts/$($entry.id)/$($mod.stem)-$(Read-Version $mod.id $entry.id)-$suffix"
        $hash = (Get-FileHash -LiteralPath $jar).Hash.ToLowerInvariant()
        $downloads[$hash] = $jar
        @{ name="$($mod.stem)-0.0.1-$suffix"; digest="sha256:$hash" }
    }
    $mockReleases += @{ tag_name="${prefix}release-0.0.1"; assets=$assets }
}
$priorCore = $mockReleases[0].assets
$core = [version](Read-Version core '1.20.1-forge')
$priorVersion = if ($core.Build) { "$($core.Major).$($core.Minor).$($core.Build - 1)" } else { '0.0.2' }
$mockReleases = @(@{tag_name='core-release-patch-abcdef012345'; assets=@(@{
    name=$priorCore[0].name.Replace('0.0.1',$priorVersion); digest=$priorCore[0].digest
})}) + $mockReleases
function script:gh {
    $global:LASTEXITCODE = 0
    if ($args[0] -eq 'api') { return ConvertTo-Json -InputObject $mockReleases -Depth 6 }
    if ($args[1] -eq 'download') {
        $destination = $args[-1]
        Copy-Item -LiteralPath $downloads[(Split-Path -Leaf $destination)] -Destination $destination
        return
    }
    if ($args[1] -ne 'view') { throw 'Unexpected GitHub request' }
    $productId = if ($args[2] -match '^(.+)-release-') { $Matches[1] } else { 'time' }
    @{isDraft=$false; assets=@($files | Where-Object product -eq $productId | ForEach-Object {
        @{name=$_.fileName; digest="sha256:$($_.sha256)"}
    })} | ConvertTo-Json -Depth 4
}
$empty = & $script -Mode Preview 6>&1
if (($empty[0] | ConvertFrom-Json).files.Count -ne 0) { throw 'Unchanged artifacts were selected' }
$priorAssets = $mockReleases[1].assets
$mockReleases[1].assets = @($priorAssets | Where-Object name -notmatch '-(forge|fabric)-1[.](16[.]5|1[89][.]2)[.]jar$')
$firstPort = & $script -Mode Preview 6>&1
$newFiles = ($firstPort[0] | ConvertFrom-Json).files
if ($newFiles.Count -ne 6 -or ($newFiles.target | Sort-Object) -join ',' -ne '1.16.5-fabric,1.16.5-forge,1.18.2-fabric,1.18.2-forge,1.19.2-fabric,1.19.2-forge' -or
        @($newFiles | Where-Object product -ne 'core').Count) {
    throw 'The new port must be selected without a previous release'
}
$mockReleases[1].assets = $priorAssets
$mockReleases[0].assets[0].digest = $priorCore[1].digest
$partial = & $script -Mode Preview 6>&1
$plan = $partial[0] | ConvertFrom-Json
if ($plan.files.Count -ne 1 -or $plan.stageOrder -join ',' -ne 'core' -or
    $plan.releaseBodyMarkers.core -ne '<!-- release-targets: 1.20.1-forge -->') { throw 'Wrong partial release plan' }
$explicit = & $script -Mode Preview -IncludeProduct guide -IncludeTarget 1.20.1-fabric 6>&1
if (($explicit[0] | ConvertFrom-Json).files.Count) { throw 'Filter forced an unchanged JAR' }
if ($plan.releaseTags.core -notmatch '^core-release-patch-[0-9a-f]{12}$') { throw 'Missing partial tag' }

$compare = & $script -Mode Compare 2>&1
if ($LASTEXITCODE) { throw 'Split comparison failed' }
if (@($compare | Where-Object { $_ -match '^\{"product":"(core|time|guide|monitor|debug|standalone)"' }).Count -ne 60) {
    throw 'Split comparison must cover all product/target pairs'
}
$partialHistory = $mockReleases
# Simulate a payload change on every target to inspect all platform metadata.
$mockReleases = $partialHistory[1..6] | ConvertTo-Json -Depth 6 | ConvertFrom-Json
foreach ($release in $mockReleases) {
    foreach ($asset in $release.assets) {
        $asset.digest = if ($asset.digest -eq $priorCore[0].digest) { $priorCore[1].digest } else { $priorCore[0].digest }
    }
}
$preview = & $script -Mode Preview 6>&1 2>&1
if ($LASTEXITCODE -or -not @($preview | Where-Object { $_ -match '^Approval digest: [0-9a-f]{64}$' }).Count) {
    throw 'Split preview lacks an approval digest'
}
$files = ($preview[0] | ConvertFrom-Json).files
if ($files.Count -ne 60) { throw 'Expected all enabled products' }
$notesConfig = Get-Content "$PSScriptRoot/split-release.json" -Raw | ConvertFrom-Json
foreach ($file in $files) {
    $expectedJect = $file.product -eq 'time' -and $file.target -in @(
        '1.20.1-forge', '1.20.1-fabric', '1.21.1-neoforge', '26.1.2-neoforge')
    foreach ($relations in $file.curseRelations, $file.uploadMetadata.relations.projects) {
        if ($file.target -in '1.18.2-forge','1.19.2-forge') {
            $optional = @($relations | Where-Object type -eq 'optionalDependency')
            $expected = if ($file.product -ne 'time') { 0 } elseif ($file.target -eq '1.18.2-forge') { 9 } else { 10 }
            if (@($optional.slug | Sort-Object -Unique | Where-Object { $_ }).Count -ne $expected) {
                throw "Incorrect legacy Forge addon relations for $($file.fileName)"
            }
        }
        $ject = @($relations | Where-Object slug -eq 'just-enough-crafting-tree-ject')
        if ($ject.Count -ne [int]$expectedJect -or ($expectedJect -and $ject[0].type -ne 'optionalDependency')) {
            throw "Incorrect JECT discovery relation for $($file.fileName)"
        }
    }
    if ($file.target -like '1.16.5-*') {
        $required = @('applied-energistics-2')
        if ($file.product -notin 'core','standalone') { $required += 'ae2-crafting-core' }
        if ($file.target -eq '1.16.5-fabric') { $required += 'fabric-api' }
        if (($file.uploadMetadata.relations.projects.slug -join ',') -ne ($required -join ',') -or
            ($file.modrinthRelations.slug -join ',') -ne ($required -join ',') -or
            'appliedenergistics2' -notin $file.archiveDependencies.id) { throw "Invalid dependencies for $($file.fileName)" }
    }
    if ($file.target -in '1.18.2-fabric','1.19.2-fabric') {
        $requester = $file.product -eq 'time'
        if (('merequester' -in $file.curseRelations.slug) -ne $requester -or
            ('merequester' -in $file.modrinthRelations.slug) -ne $requester -or
            'merequester' -in $file.archiveDependencies.id) { throw 'Incorrect Fabric ME Requester relation' }
        $needsApi = $file.product -ne 'core'
        if (('fabric-api' -in $file.archiveDependencies.id) -ne $needsApi -or
            ('fabric-api' -in $file.curseRelations.slug) -ne $needsApi -or
            ('fabric-api' -in $file.modrinthRelations.slug) -ne $needsApi -or
            'ae2' -notin $file.archiveDependencies.id) { throw "Invalid Fabric dependencies for $($file.fileName)" }
    }
    $notes = $notesConfig.targetChangelogs.($file.product).($file.target)
    if ($file.target -in '1.18.2-forge','1.19.2-forge') {
        $optional = @($file.modrinthRelations | Where-Object type -eq 'optional')
        $expected = if ($file.product -eq 'time') { 8 } else { 0 }
        if (@($optional.projectId | Sort-Object -Unique | Where-Object { $_ }).Count -ne $expected) {
            throw "Incorrect Modrinth addon relations for $($file.fileName)"
        }
        if ($file.product -notin 'core','standalone') {
            $coreDependency = $file.archiveDependencies | Where-Object id -eq 'ae2craftingcore'
            if ($coreDependency.range -ne '[1.2.0,2)') { throw "Unexpected Core minimum for $($file.fileName)" }
        }
    }
    if (!$notes) { $notes = $notesConfig.changelogs.($file.product) }
    $extra = $notesConfig.targetNotes.($file.product).($file.target)
    if ($extra) { $notes += "`n`n$extra" }
    if ($notes -notmatch 'https://github\.com/cTux/ae2-crafting-time/issues/\d+') {
        throw "Missing source issue for $($file.fileName)"
    }
    if (!$notes -or $notes -ne $file.changelog -or $notes -ne $file.uploadMetadata.changelog) {
        throw "Unexpected notes for $($file.fileName)"
    }
}
# Use the immediate predecessor of each staged JAR. A product on x.y.0
# across all targets is an explicit feature. Skip unchanged zero patches.
$features = @()
foreach ($mod in $products) {
    $group = @($files | Where-Object product -eq $mod.id)
    $release = $mockReleases[[array]::IndexOf($products, $mod)]
    $release.tag_name = $release.tag_name.Replace('0.0.1','patch-abcdef012345')
    $feature = @($group.version | Sort-Object -Unique).Count -eq 1 -and ([version]$group[0].version).Build -eq 0
    if ($feature) { $features += $mod.id }
    for ($i = 0; $i -lt $group.Count; $i++) {
        $v = [version]$group[$i].version
        $previous = if ($feature) { "$($v.Major).$($v.Minor - 1).4" }
                    elseif ($v.Build) { "$($v.Major).$($v.Minor).$($v.Build - 1)" }
                    else {
                        $release.assets[$i].digest = "sha256:$($group[$i].sha256)"
                        $group[$i].version
                    }
        $release.assets[$i].name = $release.assets[$i].name.Replace('0.0.1',$previous)
    }
}
$stageHistory = $mockReleases
$preview = & $script -Mode Preview -FeatureProduct $features 6>&1
$files = ($preview[0] | ConvertFrom-Json).files
$digest = [regex]::Match(([string]::Join("`n", @($preview))), 'Approval digest: ([0-9a-f]{64})').Groups[1].Value
$errorText = $null
try { & $script -Mode Stage -FeatureProduct $features -ApprovalDigest ('0' * 64) -AuthorSettingsVerified 2>&1 | Out-Null }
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
    try { & $script -Mode Stage -FeatureProduct $features -ApprovalDigest $digest -AuthorSettingsVerified -AuthorFileListVerified -ReceiptDirectory $first 2>&1 | Out-Null }
    catch { $errorText = $_.Exception.Message }
    if ($errorText -notmatch 'simulated rejection' -or $global:uploadCount -ne 2) { throw 'Mocked partial upload did not stop at the failed response' }
    $coreReceipts = @(Get-ChildItem (Join-Path $first "core/$($files[0].version)") -Filter '*.json')
    if ($coreReceipts.Count -ne 2 -or (Test-Path (Join-Path $first "core/$($files[0].version)/completed-$digest.json"))) { throw 'Partial Core upload advanced completion' }
    $pending = Get-Content (Join-Path $first "core/$($files[0].version)/1.20.1-fabric.json") -Raw | ConvertFrom-Json
    if ($pending.status -ne 'uncertain' -or $pending.error -notmatch 'simulated rejection' -or $pending.error -match 'offline-test-token') {
        throw 'Failed upload receipt lost its sanitized diagnostic'
    }
    $errorText = $null
    try { & $script -Mode Stage -FeatureProduct $features -ApprovalDigest $digest -AuthorSettingsVerified -AuthorFileListVerified -ReceiptDirectory $first 2>&1 | Out-Null }
    catch { $errorText = $_.Exception.Message }
    if ($errorText -notmatch 'Uncertain receipt' -or $global:uploadCount -ne 2) { throw 'Uncertain receipt permitted a duplicate upload' }

    $second = Join-Path $testRoot 'product-boundary'
    $global:uploadCount = 0
    $global:failAt = $matrix.Count + 1
    try { & $script -Mode Stage -FeatureProduct $features -ApprovalDigest $digest -AuthorSettingsVerified -AuthorFileListVerified -ReceiptDirectory $second 2>&1 | Out-Null }
    catch { }
    if ($global:uploadCount -ne $global:failAt -or -not (Test-Path (Join-Path $second "core/$($files[0].version)/completed-$digest.json")) -or
        (Test-Path (Join-Path $second "time/$($files[$matrix.Count].version)/completed-$digest.json")) -or (Test-Path (Join-Path $second 'debug'))) {
        throw 'One product failure advanced another product incorrectly'
    }

    # Run verification against copies, with no way to touch the real smoke queue.
    $fixture = Join-Path $testRoot 'verify'
    foreach ($dir in 'scripts','gradle','build') {
        New-Item -ItemType Directory -Path (Join-Path $fixture $dir) -Force | Out-Null
    }
    foreach ($name in 'split-release.ps1','split-release-selection.ps1','compare-split-jars.py','CompareClasses.java','standalone.py','split-release.json','release-matrix.json') {
        Copy-Item -LiteralPath "$PSScriptRoot/$name" -Destination "$fixture/scripts"
    }
    Copy-Item -LiteralPath "$root/gradle/mod-versions.properties" -Destination "$fixture/gradle"
    Copy-Item -LiteralPath "$root/build/release-tools" -Recurse -Destination "$fixture/build"
    Copy-Item -LiteralPath "$root/build/split-artifacts" -Recurse -Destination "$fixture/build"
    'param($Mode,$ReleaseCommit); if (!$ReleaseCommit) { throw "Missing release commit" }; if ($Mode -ne "Clean") { throw "Unexpected mode" }; "clean"' |
        Set-Content -LiteralPath "$fixture/scripts/smoke-output.ps1"
    $verifyScript = "$fixture/scripts/split-release.ps1"
    $mockReleases = $partialHistory
    $versionFile = "$fixture/gradle/mod-versions.properties"
    & $verifyScript -Mode Prepare -FeatureProduct core
    $prepared = ConvertFrom-StringData (Get-Content $versionFile -Raw)
    $base = [version]$priorVersion
    if ($prepared.coreVersion -ne "$($base.Major).$($base.Minor + 1).0" -or $prepared.timeVersion -ne $versions.timeVersion) { throw 'Minor reset failed' }
    Copy-Item "$root/gradle/mod-versions.properties" $versionFile -Force
    $originalHash = $priorCore[1].digest
    $mockReleases[1].assets[1].digest = $priorCore[0].digest
    & $verifyScript -Mode Prepare
    $prepared = ConvertFrom-StringData (Get-Content $versionFile -Raw)
    if ($prepared.'coreVersion.1.20.1-fabric' -ne '0.0.2' -or $prepared.'coreVersion.1.21.1-neoforge') { throw 'Independent patches failed' }
    Copy-Item "$root/gradle/mod-versions.properties" $versionFile -Force
    $mockReleases[1].assets[1].digest = $originalHash
    $mockReleases = $stageHistory
    # A missing file for one loader must not inherit the other loader's relation.
    $fixtureConfig = Get-Content "$fixture/scripts/split-release.json" -Raw | ConvertFrom-Json
    $time = $fixtureConfig.products | Where-Object id -eq 'time'
    $ject = $time.curseDiscovery | Where-Object slug -eq 'just-enough-crafting-tree-ject'
    $ject.files.PSObject.Properties.Remove('1.20.1-fabric')
    $fixtureConfig | ConvertTo-Json -Depth 12 | Set-Content "$fixture/scripts/split-release.json"
    $missing = & $verifyScript -Mode Preview -IncludeProduct time -IncludeTarget 1.20.1-fabric 6>&1
    $row = ($missing[0] | ConvertFrom-Json).files[0]
    if ($row.product -ne 'time' -or 'just-enough-crafting-tree-ject' -in $row.uploadMetadata.relations.projects.slug) {
        throw 'JECT advertised without a matching file'
    }
    Copy-Item "$PSScriptRoot/split-release.json" "$fixture/scripts" -Force
    # Simulate a first release with no previous bundle tag.
    $originalHistory = $partialHistory
    $mockReleases = $partialHistory
    $mockReleases = @($mockReleases | Where-Object { $_.tag_name -notlike 'standalone-*' })
    $mockReleases[0].assets[0].digest = $priorCore[0].digest
    $initial = & $verifyScript -Mode Preview 6>&1
    $initialFiles = ($initial[0] | ConvertFrom-Json).files
    if ($initialFiles.Count -ne $matrix.Count -or @($initialFiles | Where-Object product -ne 'standalone').Count) {
        throw 'Only Standalone should lack a baseline'
    }
    $mockReleases[0].assets[0].digest = $priorCore[1].digest
    $one = & $verifyScript -Mode Preview -IncludeProduct standalone -IncludeTarget 1.20.1-forge 6>&1
    $bundleArgs = @{ ApprovalDigest=("$($one[1])" -replace '^Approval digest: ',''); ReceiptDirectory="$fixture/bundle" }
    $errorText = $null
    try { & $verifyScript -Mode Stage -IncludeProduct standalone -IncludeTarget 1.20.1-forge @bundleArgs -AuthorSettingsVerified -AuthorFileListVerified }
    catch { $errorText = $_.Exception.Message }
    if ($errorText -notmatch 'First Standalone release') { throw "Partial initial release guard failed: $errorText" }
    $bundlePreview = & $verifyScript -Mode Preview -IncludeProduct standalone 6>&1
    $bundleArgs.ApprovalDigest = "$($bundlePreview[1])" -replace '^Approval digest: ',''
    $originalFiles = $files
    $files = ($bundlePreview[0] | ConvertFrom-Json).files
    if ($files.Count -ne $matrix.Count) { throw 'Expected Standalone on every target' }
    foreach ($row in $files) {
        if ($row.target -like '1.16.5-*') { continue }
        if ($row.target -in '1.18.2-forge','1.19.2-forge') {
            if ($row.product -ne 'standalone' -or $row.version -ne (Read-Version standalone $row.target) -or $row.curseProjectId -ne 1906288 -or
                ($row.curseRelations.slug -join ',') -ne 'applied-energistics-2' -or
                ($row.modrinthRelations.slug -join ',') -ne 'applied-energistics-2' -or
                ($row.archiveDependencies.id -join ',') -ne 'ae2,forge,minecraft') { throw 'Invalid legacy Forge bundle' }
            continue
        }
        $api = if ($row.target -like '*-fabric') { 'fabric-api' } else { 'guideme' }
        if ($row.product -ne 'standalone' -or $row.version -ne (Read-Version standalone $row.target) -or $row.curseProjectId -ne 1906288 -or
            ($row.curseRelations.slug -join ',') -ne "applied-energistics-2,$api" -or
            ($row.modrinthRelations.slug -join ',') -ne "applied-energistics-2,$api" -or
            $api -notin $row.archiveDependencies.id) { throw "Incorrect Standalone metadata for $($row.target)" }
    }
    $global:failAt = -1
    & $verifyScript -Mode Stage -IncludeProduct standalone @bundleArgs -AuthorSettingsVerified -AuthorFileListVerified
    & $verifyScript -Mode Verify @bundleArgs | Out-Null
    $files = $originalFiles
    $mockReleases = $originalHistory
    $arguments = @{ApprovalDigest=$digest; ReceiptDirectory="$fixture/receipts"}
    $global:failAt = -1
    $partialArgs = @{ApprovalDigest=("$($partial[1])" -replace '^Approval digest: ',''); ReceiptDirectory="$fixture/partial"}
    $allFiles = $files
    $files = $plan.files
    $global:uploadCount = 0
    if ($core.Build) {
        & $verifyScript -Mode Stage @partialArgs -AuthorSettingsVerified -AuthorFileListVerified
        $complete = Get-Content "$fixture/partial/core/$($files[0].version)/completed-$($partialArgs.ApprovalDigest).json" -Raw | ConvertFrom-Json
        if ($global:uploadCount -ne 1 -or ($complete.targets -join ',') -ne '1.20.1-forge' -or
            (Test-Path "$fixture/partial/time")) { throw 'Partial stage included unselected files' }
        $mockReleases[0].assets[0].digest = $priorCore[0].digest
        & $verifyScript -Mode Verify @partialArgs | Out-Null
    }
    $files = $allFiles
    $mockReleases = $stageHistory
    & $verifyScript -Mode Stage @arguments -FeatureProduct $features -AuthorSettingsVerified -AuthorFileListVerified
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
