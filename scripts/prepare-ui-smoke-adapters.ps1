param(
    [Parameter(Mandatory)][string]$Target,
    [Parameter(Mandatory)][string]$BundleDirectory,
    [switch]$BaseOnly,
    [switch]$ValidateOnly,
    [string[]]$ProjectId
)
$ErrorActionPreference = 'Stop'
function Resolve-UiSmokeTreeAdapter([string]$Target, [string]$Mods,
        $Pin, [string]$PinnedSha512) {
    if ($Target -cnotin '1.21.1-neoforge','1.20.1-forge') { return 'tree-layout' }
    $forge = $Target -ceq '1.20.1-forge'
    $filename = "ae2ct-$($Target.Split('-')[0])-1.1.1.jar"
    $original = Join-Path $Mods $filename
    if (!(Test-Path -LiteralPath $original -PathType Leaf)) { return 'tree-layout' }
    $projectId = if ($forge) { 'a1RwDz90' } else { '1086241' }
    $fileId = if ($forge) { '7182165' } else { '7182163' }
    $file = if ($forge) { $Pin.compatible_curseforge } else { $Pin.compatible }
    if ($null -eq $Pin -or [string]$Pin.project_id -cne $projectId -or
            [string]$Pin.mod_id -cne 'ae2ct' -or
            [string]$file.file_id -cne $fileId -or
            [string]$file.filename -cne $filename -or
            [string]$file.sha512 -cne $PinnedSha512 -or
            (Get-FileHash -LiteralPath $original -Algorithm SHA512).Hash.ToLowerInvariant() -cne $PinnedSha512) {
        throw "Crafting Tree original pin or artifact hash differs from the reviewed $Target helper contract"
    }
    return 'tree-helper'
}
$identityPath = Join-Path $BundleDirectory 'bundle-identity.json'
if (Test-Path -LiteralPath $identityPath) {
    $identity = Get-Content -LiteralPath $identityPath -Raw | ConvertFrom-Json
    if ($identity.target -cne $Target -or [bool]$identity.baseOnly -ne [bool]$BaseOnly) { throw 'Sealed adapter graph policy mismatch' }
    $null = & (Join-Path $PSScriptRoot 'use-ui-smoke-bundle-cache.ps1') -Mode Reuse -CacheDirectory $BundleDirectory `
        -HeadSha $identity.headSha -Fingerprint $identity.fingerprint -Target $Target -Profile $identity.profile `
        -GraphId $identity.graphId -BaseOnly:$BaseOnly -ProjectId $ProjectId
    $ValidateOnly = $true
}
$mods = Join-Path $BundleDirectory 'mods'
$driver = @(Get-ChildItem -LiteralPath $mods -Filter 'ae2-crafting-time-*-test-driver.jar')
$production = @(Get-ChildItem -LiteralPath $mods -Filter 'ae2-crafting-time-*.jar' | Where-Object Name -NotLike '*-test-driver.jar')
if ($driver.Count -ne 1 -or $production.Count -ne 1) { throw 'Adapter preflight needs exact production and driver artifacts' }
$core = @(Get-ChildItem -LiteralPath $mods -Filter 'ae2-crafting-core-*.jar' |
    Where-Object Name -NotLike '*-test-driver.jar')
if ($core.Count -gt 1) { throw 'Adapter preflight needs one exact Core artifact' }
$split = $core.Count -eq 1
if ($split) {
    $suffix = "$($Target.Split('-')[-1])-$($Target.Substring(0,$Target.LastIndexOf('-')))"
    $versions = ConvertFrom-StringData (Get-Content -Raw -LiteralPath "$PSScriptRoot/../gradle/mod-versions.properties")
    foreach ($key in @($versions.Keys)) {
        if ($versions["$key.$Target"]) { $versions[$key] = $versions["$key.$Target"] }
    }
    if ($core[0].Name -cne "ae2-crafting-core-$($versions.coreVersion)-$suffix.jar") {
        throw 'Adapter preflight requires the exact current Core artifact'
    }
    $timeVersion = $versions.timeVersion
    if ($production[0].Name -cne "ae2-crafting-time-$timeVersion-$($Target.Split('-')[-1])-$($Target.Substring(0,$Target.LastIndexOf('-'))).jar" -or
            $driver[0].Name -cne "ae2-crafting-time-$timeVersion-$($Target.Split('-')[-1])-$($Target.Substring(0,$Target.LastIndexOf('-')))-test-driver.jar") {
        throw 'Split Time bundle does not contain the exact current version'
    }
}
$major = if ($Target -like '1.20.1-*') { 17 } elseif ($Target -eq '1.21.1-neoforge') { 21 } else { 25 }
$javaHome = & (Join-Path $PSScriptRoot 'get-java-home.ps1') -Major $major
$classPath = if ($split) { "$($driver[0].FullName);$($production[0].FullName);$($core[0].FullName)" }
    else { "$($driver[0].FullName);$($production[0].FullName)" }
$catalogArgs = @($Target)
if ($split) { $catalogArgs += '--split-core' }
$lines = & (Join-Path $javaHome 'bin/java.exe') -cp $classPath com.ctux.ae2craftingtime.testdriver.SmokeAdapterCatalog @catalogArgs
if ($LASTEXITCODE -ne 0) { throw 'Packaged adapter catalogue could not be read' }
$expected = [ordered]@{}
if (!$BaseOnly) {
    foreach ($line in $lines) {
        if ($line -cnotmatch '^([a-z0-9_]+)\t([a-z0-9.-]+)$' -or $expected.Contains($Matches[1])) { throw "Invalid packaged adapter entry: $line" }
        $expected[$Matches[1]] = $Matches[2]
    }
    if (!$expected.Count) { throw 'No adapter catalogue entries for target' }
    $profiles = Get-Content -LiteralPath (Join-Path $PSScriptRoot 'run-client-versions.json') -Raw | ConvertFrom-Json
    $client = $profiles | Where-Object id -CEQ $Target
    if ($ProjectId) {
        $selected = @(@($client.projects) + @($client.curseforge) |
            Where-Object project_id -in $ProjectId | ForEach-Object mod_id)
        if ($selected -ccontains 'data_energistics') { $selected += 'data_energistics_trinity_ui' }
        foreach ($dependency in @($expected.Keys)) {
            if ($dependency -notin $selected) { $expected.Remove($dependency) }
        }
    } elseif ($Target -ceq '1.21.1-neoforge') {
        # The compatible primary graph runs native lifecycle cases without Trinity.
        $profilePath = Join-Path $BundleDirectory 'profile.json'
        $data = $client.curseforge | Where-Object mod_id -CEQ 'data_energistics'
        if ($data.compatible_full_profile -eq $false -and (Test-Path -LiteralPath $profilePath) -and
                (Get-Content -LiteralPath $profilePath -Raw | ConvertFrom-Json).profile -ceq 'compatible') {
            $expected.Remove('data_energistics')
            $expected.Remove('data_energistics_trinity_ui')
        }
    }
    if ($Target -ceq '1.21.1-neoforge' -and $expected.Contains('neoecoae') -and
            (Test-Path -LiteralPath (Join-Path $mods 'neoecoae-21.3.2.jar'))) {
        $expected['neoecoae'] = 'grid-long'
    }
    if ($expected.Contains('data_energistics') -and
            (Test-Path -LiteralPath (Join-Path $mods 'data_energistics-1.21.1-3.3.5.jar'))) {
        $expected['data_energistics'] = 'trinity-3-3-5'
    }
    if ($Target -ceq '1.20.1-forge' -and $expected.Contains('ae2ct')) {
        $pin = $client.projects | Where-Object project_id -CEQ 'a1RwDz90'
        $expected['ae2ct'] = Resolve-UiSmokeTreeAdapter $Target $mods $pin `
            '962bc5ff0421a959a0ddac6684e8b97bbcdb84b963c26b983283b1d3750221ae31dd5ff7a7db8aa794a62f29f50be6ce659e71de093a674775bb34f2918d3737'
    } elseif ($Target -ceq '1.21.1-neoforge' -and $expected.Contains('ae2ct')) {
        $pins = @($client.curseforge | Where-Object project_id -EQ 1086241)
        if ($pins.Count -ne 1) { throw 'Crafting Tree original pin is not unique' }
        $expected['ae2ct'] = Resolve-UiSmokeTreeAdapter $Target $mods $pins[0] `
            'e3972c2eadbb643c2be9ad0d4bf409f32c8aa60774084ac7c27593af41be555fc4fceaa7004a6198a14caa8dd878cd7a94a7374408520e3aeaa26231b3470bf6'
    }
}
$expectedPath = Join-Path $BundleDirectory 'expected-adapters.json'
if ($ValidateOnly) {
    $actual = Get-Content -LiteralPath $expectedPath -Raw | ConvertFrom-Json
    if ($null -eq $actual -or @($actual.psobject.Properties).Count -ne $expected.Count) { throw 'Sealed adapter expectations differ from the selected graph' }
    foreach ($key in $expected.Keys) {
        $property = @($actual.psobject.Properties | Where-Object Name -CEQ $key)
        if ($property.Count -ne 1 -or $property[0].Value -cne $expected[$key]) { throw 'Sealed adapter expectations differ from the selected graph' }
    }
} else {
    $keys = [string[]]@($expected.Keys); [Array]::Sort($keys,[StringComparer]::Ordinal)
    $ordered = [ordered]@{}; foreach ($key in $keys) { $ordered[$key] = $expected[$key] }
    [IO.File]::WriteAllText($expectedPath,($ordered | ConvertTo-Json -Compress),[Text.UTF8Encoding]::new($false))
}
