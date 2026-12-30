$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$temp = Join-Path ([IO.Path]::GetTempPath()) ('ae2ct-adapters-' + [guid]::NewGuid().ToString('N'))
try {
    $mods = Join-Path $temp 'mods'
    New-Item -ItemType Directory -Path $mods -Force | Out-Null
    $versions = ConvertFrom-StringData (Get-Content "$root/gradle/mod-versions.properties" -Raw)
    function Install-TestArtifacts($target) {
        $game, $loader = $target.Split('-')
        $time = "ae2-crafting-time-$($versions.timeVersion)-$loader-$game"
        $core = "ae2-crafting-core-$($versions.coreVersion)-$loader-$game"
        Get-ChildItem -LiteralPath $mods -File -Filter 'ae2-crafting-*.jar' | Remove-Item
        Copy-Item "$root/build/split-drivers/$target/$time-test-driver.jar" $mods
        Copy-Item "$root/build/split-artifacts/$target/$time.jar" $mods
        Copy-Item "$root/build/split-artifacts/$target/$core.jar" $mods
    }
    Install-TestArtifacts '1.20.1-forge'
    $adapterSource = Get-Content -LiteralPath (Join-Path $PSScriptRoot 'prepare-ui-smoke-adapters.ps1') -Raw
    $parseErrors = $null
    $adapterAst = [Management.Automation.Language.Parser]::ParseInput($adapterSource, [ref]$null, [ref]$parseErrors)
    if ($parseErrors.Count) { throw 'Adapter preparation has invalid PowerShell syntax' }
    $helper = @($adapterAst.FindAll({ param($node)
        $node -is [Management.Automation.Language.FunctionDefinitionAst] -and
            $node.Name -eq 'Resolve-UiSmokeTreeAdapter'
    }, $true))
    if ($helper.Count -ne 1) { throw 'Crafting Tree pin policy is missing' }
    . ([scriptblock]::Create($helper[0].Extent.Text))
    $treePath = Join-Path $mods 'ae2ct-1.21.1-1.1.1.jar'
    [IO.File]::WriteAllText($treePath, 'original-tree-fixture')
    $treeHash = (Get-FileHash -LiteralPath $treePath -Algorithm SHA512).Hash.ToLowerInvariant()
    $treePin = [pscustomobject]@{project_id=1086241;mod_id='ae2ct';compatible=[pscustomobject]@{
        file_id=7182163;filename='ae2ct-1.21.1-1.1.1.jar';sha512=$treeHash}}
    if ((Resolve-UiSmokeTreeAdapter '1.21.1-neoforge' $mods $treePin $treeHash) -cne 'tree-helper' -or
            (Resolve-UiSmokeTreeAdapter '1.20.1-forge' $mods $treePin $treeHash) -cne 'tree-layout') {
        throw 'NeoForge Tree file affected Forge adapter selection'
    }
    $forgeTree = Join-Path $mods 'ae2ct-1.20.1-1.1.1.jar'
    Copy-Item $treePath $forgeTree
    $forgePin = @{ project_id='a1RwDz90'; mod_id='ae2ct'; compatible_curseforge=@{
        file_id=7182165; filename='ae2ct-1.20.1-1.1.1.jar'; sha512=$treeHash } }
    if ((Resolve-UiSmokeTreeAdapter '1.20.1-forge' $mods $forgePin $treeHash) -cne 'tree-helper' -or
            (Resolve-UiSmokeTreeAdapter '1.20.1-fabric' $mods $forgePin $treeHash) -cne 'tree-layout') {
        throw 'Forge Tree helper selection leaked across loaders'
    }
    try {
        Resolve-UiSmokeTreeAdapter '1.20.1-forge' $mods $treePin $treeHash
        throw 'Forge accepted the NeoForge pin'
    } catch { if ($_.Exception.Message -notlike '*hash differs*') { throw } }
    Remove-Item -LiteralPath $forgeTree
    [IO.File]::WriteAllText($treePath, 'changed-tree-fixture')
    $rejected = $false
    try { Resolve-UiSmokeTreeAdapter '1.21.1-neoforge' $mods $treePin $treeHash | Out-Null }
    catch { $rejected = $_.Exception.Message -like '*hash differs*' }
    if (!$rejected) { throw 'Mismatched original Tree JAR fell back to helper or layout' }
    [IO.File]::WriteAllText($treePath, 'original-tree-fixture')
    $treePin.compatible.file_id = 1
    $rejected = $false
    try { Resolve-UiSmokeTreeAdapter '1.21.1-neoforge' $mods $treePin $treeHash | Out-Null }
    catch { $rejected = $_.Exception.Message -like '*hash differs*' }
    if (!$rejected) { throw 'Mismatched original Tree metadata was accepted' }
    Remove-Item -LiteralPath $treePath
    if ((Resolve-UiSmokeTreeAdapter '1.21.1-neoforge' $mods $treePin $treeHash) -cne 'tree-layout') {
        throw 'Refreshed Tree graph lost the newest layout requirement'
    }
    & (Join-Path $PSScriptRoot 'prepare-ui-smoke-adapters.ps1') -Target 1.20.1-forge -BundleDirectory $temp -BaseOnly
    $base = Get-Content (Join-Path $temp 'expected-adapters.json') -Raw | ConvertFrom-Json
    if (@($base.psobject.Properties).Count -ne 0) { throw 'BaseOnly expected adapters' }
    & (Join-Path $PSScriptRoot 'prepare-ui-smoke-adapters.ps1') -Target 1.20.1-forge -BundleDirectory $temp -ProjectId rxYaglEe
    $advanced = Get-Content (Join-Path $temp 'expected-adapters.json') -Raw | ConvertFrom-Json
    if (@($advanced.psobject.Properties).Count -ne 1 -or $advanced.advanced_ae -ne 'advanced-cpu-1201') { throw 'AdvancedAE graph expectation' }
    & (Join-Path $PSScriptRoot 'prepare-ui-smoke-adapters.ps1') -Target 1.20.1-forge -BundleDirectory $temp -ProjectId 1665696
    $aelis = Get-Content (Join-Path $temp 'expected-adapters.json') -Raw | ConvertFrom-Json
    if (@($aelis.psobject.Properties).Count -ne 1 -or $aelis.appliedenhancements -ne 'aelis-plan-114') { throw 'CurseForge AELIS graph expectation' }
    & (Join-Path $PSScriptRoot 'prepare-ui-smoke-adapters.ps1') -Target 1.20.1-forge -BundleDirectory $temp
    $full = Get-Content (Join-Path $temp 'expected-adapters.json') -Raw | ConvertFrom-Json
    if (@($full.psobject.Properties).Count -lt 5 -or $full.advanced_ae -ne 'advanced-cpu-1201') { throw 'Full catalogue expectation' }
    & (Join-Path $PSScriptRoot 'prepare-ui-smoke-adapters.ps1') -Target 1.20.1-forge -BundleDirectory $temp -ProjectId udZtKfzP
    $splitEco = Get-Content (Join-Path $temp 'expected-adapters.json') -Raw | ConvertFrom-Json
    if (@($splitEco.psobject.Properties).Count -ne 1 -or $splitEco.neoecoae -cne 'external-bridge-20.5') {
        throw 'Split NeoEco adapter expectation did not use Core catalogue'
    }
    Install-TestArtifacts '1.21.1-neoforge'
    $profilePath = Join-Path $temp 'profile.json'
    $neo = @{ Target='1.21.1-neoforge'; BundleDirectory=$temp }
    $prepare = Join-Path $PSScriptRoot 'prepare-ui-smoke-adapters.ps1'
    foreach ($profile in 'compatible','latest') {
        @{profile=$profile} | ConvertTo-Json | Set-Content -LiteralPath $profilePath
        & $prepare @neo
        $adapters = Get-Content (Join-Path $temp 'expected-adapters.json') -Raw | ConvertFrom-Json
        if (!$adapters.advanced_ae -or [bool]$adapters.data_energistics -ne ($profile -eq 'latest') -or
                [bool]$adapters.data_energistics_trinity_ui -ne ($profile -eq 'latest')) {
            throw "Wrong Trinity expectations for $profile primary graph"
        }
        & $prepare @neo -ProjectId 1565514
        $focused = Get-Content (Join-Path $temp 'expected-adapters.json') -Raw | ConvertFrom-Json
        if ($focused.data_energistics -cne 'trinity-3-4-7' -or
                $focused.data_energistics_trinity_ui -cne 'trinity-material-3-3-5') {
            throw "Missing focused Trinity checks for $profile"
        }
    }
    $oldEco = Join-Path $mods 'neoecoae-21.3.2.jar'
    foreach ($variant in 'grid-planner','grid-long') {
        if ($variant -eq 'grid-long') { New-Item -ItemType File -Path $oldEco | Out-Null }
        & $prepare @neo -ProjectId udZtKfzP
        if ((Get-Content (Join-Path $temp 'expected-adapters.json') -Raw | ConvertFrom-Json).neoecoae -cne $variant) {
            throw "Expected NeoEco adapter $variant"
        }
    }
    Remove-Item -LiteralPath $oldEco
    $oldData = Join-Path $temp 'mods/data_energistics-1.21.1-3.3.5.jar'
    New-Item -ItemType File -Path $oldData | Out-Null
    & $prepare @neo -ProjectId 1565514
    if ((Get-Content (Join-Path $temp 'expected-adapters.json') -Raw | ConvertFrom-Json).data_energistics -cne 'trinity-3-3-5') {
        throw 'Missing retained 3.3.5 adapter expectation'
    }
    Remove-Item -LiteralPath $oldData
    Remove-Item -LiteralPath $profilePath
    foreach($target in @('1.20.1-forge','1.20.1-fabric','1.21.1-neoforge','26.1.2-neoforge')) {
    Install-TestArtifacts $target
    foreach($native in @($true)+$(if($target -in @('1.20.1-forge','1.21.1-neoforge')){@($false)}else{@()})) {
        $parameters=@{Target=$target;BundleDirectory=$temp;BaseOnly=$native}
        if(!$native){$parameters.ProjectId=@('IiATswDj')}
        & (Join-Path $PSScriptRoot 'prepare-ui-smoke-adapters.ps1') @parameters
        $path=Join-Path $temp 'expected-adapters.json'
        if([IO.File]::ReadAllText($path) -cne '{}'){throw 'Native and focused AppMek shared hooks require an empty custom-adapter contract'}
        $before=(Get-FileHash $path).Hash
        & (Join-Path $PSScriptRoot 'prepare-ui-smoke-adapters.ps1') @parameters
        if((Get-FileHash $path).Hash -cne $before){throw 'Adapter generation is nondeterministic'}
        $cache=@{CacheDirectory=$temp;HeadSha=('a'*40);Fingerprint='adapter-test';Target=$target;Profile='compatible';GraphId='focused';BaseOnly=$native;ProjectId=@($parameters.ProjectId | Where-Object { $_ })}
        $sealed=& (Join-Path $PSScriptRoot 'use-ui-smoke-bundle-cache.ps1') @cache -Mode Seal
        $timestamp=(Get-Item $path).LastWriteTimeUtc
        & (Join-Path $PSScriptRoot 'prepare-ui-smoke-adapters.ps1') @parameters
        & (Join-Path $PSScriptRoot 'prepare-ui-smoke-adapters.ps1') @parameters -ValidateOnly
        $reused=& (Join-Path $PSScriptRoot 'use-ui-smoke-bundle-cache.ps1') @cache -Mode Reuse
        if($reused.bundleSha256 -cne $sealed.bundleSha256 -or (Get-Item $path).LastWriteTimeUtc -ne $timestamp){throw 'Sealed adapter validation mutated bundle identity'}
        if(!$native){
            try { & (Join-Path $PSScriptRoot 'prepare-ui-smoke-adapters.ps1') -Target $target -BundleDirectory $temp -ProjectId rxYaglEe;throw 'Accepted wrong focused adapter policy' }
            catch { if($_.Exception.Message -eq 'Accepted wrong focused adapter policy'){throw} }
            if((Get-FileHash $path).Hash -cne $before){throw 'Rejected focused policy mutated sealed adapters'}
        }
        Remove-Item (Join-Path $temp 'bundle-identity.json')
    }
    }
    Write-Host 'prepare-ui-smoke-adapters checks passed'
} finally {
    if (Test-Path $temp) { Remove-Item -LiteralPath $temp -Recurse -Force }
}
