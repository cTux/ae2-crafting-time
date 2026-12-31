$ErrorActionPreference = "Stop"
$script = Join-Path $PSScriptRoot "run-client.ps1"
$matrix = Get-Content -LiteralPath (Join-Path $PSScriptRoot "run-client-versions.json") -Raw | ConvertFrom-Json
$forge = $matrix | Where-Object id -eq "1.20.1-forge"
$crazyAe2 = $forge.projects | Where-Object project_id -eq "anaGQD2Q"
foreach ($dependency in 'p19vrgc2','B1CBVXHX') {
    if ($dependency -notin @($crazyAe2.modrinth_dependencies) -or
            $dependency -notin @($forge.compatible.versions.project_id)) {
        throw "Crazy AE2 Addons must include Fusion and LDLib even without NeoEco. Missing $dependency"
    }
}
$neoForge = $matrix | Where-Object id -eq "1.21.1-neoforge"
$omniSequence = $neoForge.curseforge | Where-Object project_id -eq 1624558
if ("B1CBVXHX" -notin @($omniSequence.modrinth_dependencies) -or
        "B1CBVXHX" -notin @($neoForge.compatible.versions.project_id)) {
    throw "The OmniSequence diagnostic graph must include its required LDLib2 dependency"
}
$temp = Join-Path ([IO.Path]::GetTempPath()) ("ae2ct-run-client-" + [guid]::NewGuid().ToString("N"))
$bytes = [Text.Encoding]::UTF8.GetBytes("test mod")
$sha512 = [Security.Cryptography.SHA512]::Create()
try { $hash = ([BitConverter]::ToString($sha512.ComputeHash($bytes)) -replace "-", "").ToLowerInvariant() } finally { $sha512.Dispose() }
New-Item -ItemType Directory -Path $temp -Force | Out-Null
New-Item -ItemType Directory -Path "$temp/gradle" -Force | Out-Null
Copy-Item "$PSScriptRoot/../gradle/mod-versions.properties" "$temp/gradle"
$versions = ConvertFrom-StringData (Get-Content "$temp/gradle/mod-versions.properties" -Raw)
$modVersion = $versions.timeVersion
$coreVersion = $versions.coreVersion
[IO.File]::WriteAllText((Join-Path $temp "gradlew.bat"), @"
@echo off
>"%~dp0java-selection.txt" echo %JAVA_HOME%
>>"%~dp0java-selection.txt" echo %*
if defined AE2CT_DRIVER_BUILD_FAIL exit /b 9
if not exist "%~dp0build\split-drivers\1.20.1-forge" mkdir "%~dp0build\split-drivers\1.20.1-forge"
>"%~dp0build\split-drivers\1.20.1-forge\ae2-crafting-time-$modVersion-forge-1.20.1-test-driver.jar" echo artifact
if not exist "%~dp0build\split-artifacts\1.20.1-forge" mkdir "%~dp0build\split-artifacts\1.20.1-forge"
>"%~dp0build\split-artifacts\1.20.1-forge\ae2-crafting-time-$modVersion-forge-1.20.1.jar" echo artifact
>"%~dp0build\split-artifacts\1.20.1-forge\ae2-crafting-core-$coreVersion-forge-1.20.1.jar" echo artifact
if not exist "%~dp0build\split-drivers\1.20.1-fabric" mkdir "%~dp0build\split-drivers\1.20.1-fabric"
>"%~dp0build\split-drivers\1.20.1-fabric\ae2-crafting-time-$modVersion-fabric-1.20.1-test-driver.jar" echo artifact
if not exist "%~dp0build\split-artifacts\1.20.1-fabric" mkdir "%~dp0build\split-artifacts\1.20.1-fabric"
>"%~dp0build\split-artifacts\1.20.1-fabric\ae2-crafting-time-$modVersion-fabric-1.20.1.jar" echo artifact
>"%~dp0build\split-artifacts\1.20.1-fabric\ae2-crafting-core-$coreVersion-fabric-1.20.1.jar" echo artifact
if not exist "%~dp0build\split-drivers\1.21.1-neoforge" mkdir "%~dp0build\split-drivers\1.21.1-neoforge"
>"%~dp0build\split-drivers\1.21.1-neoforge\ae2-crafting-time-$modVersion-neoforge-1.21.1-test-driver.jar" echo artifact
if not exist "%~dp0build\split-artifacts\1.21.1-neoforge" mkdir "%~dp0build\split-artifacts\1.21.1-neoforge"
>"%~dp0build\split-artifacts\1.21.1-neoforge\ae2-crafting-time-$modVersion-neoforge-1.21.1.jar" echo artifact
>"%~dp0build\split-artifacts\1.21.1-neoforge\ae2-crafting-core-$coreVersion-neoforge-1.21.1.jar" echo artifact
if not exist "%~dp0build\split-drivers\26.1.2-neoforge" mkdir "%~dp0build\split-drivers\26.1.2-neoforge"
>"%~dp0build\split-drivers\26.1.2-neoforge\ae2-crafting-time-$modVersion-neoforge-26.1.2-test-driver.jar" echo artifact
if not exist "%~dp0build\split-artifacts\26.1.2-neoforge" mkdir "%~dp0build\split-artifacts\26.1.2-neoforge"
>"%~dp0build\split-artifacts\26.1.2-neoforge\ae2-crafting-time-$modVersion-neoforge-26.1.2.jar" echo artifact
>"%~dp0build\split-artifacts\26.1.2-neoforge\ae2-crafting-core-$coreVersion-neoforge-26.1.2.jar" echo artifact

exit /b 0
"@, [Text.UTF8Encoding]::new($false))
$testMatrix = Join-Path $temp "run-client-versions.json"
foreach ($entry in $matrix) {
    foreach ($project in $entry.projects) {
        if ($project.latest_curseforge) { $project.latest_curseforge.sha512 = $hash }
        if ($project.compatible_curseforge) { $project.compatible_curseforge.sha512 = $hash }
    }
    foreach ($dependency in @($entry.curseforge | Where-Object { $_ })) {
        if ($dependency.compatible -isnot [bool]) { $dependency.compatible.sha512 = $hash }
        $dependency.latest.sha512 = $hash
        foreach ($required in @($dependency.latest.required_files) + @($dependency.compatible.required_files) | Where-Object { $_ }) { $required.sha512 = $hash }
        if ($dependency.neoeco_pair) { $dependency.neoeco_pair.sha512 = $hash }
    }
}
[IO.File]::WriteAllText($testMatrix, ($matrix | ConvertTo-Json -Depth 20), [Text.UTF8Encoding]::new($false))

$global:Ae2CtVersions = @{}
$global:Ae2CtRequestedUris = [Collections.Generic.List[string]]::new()
$releaseTargets = @(((Get-Content -LiteralPath (Join-Path $PSScriptRoot "release-matrix.json") -Raw | ConvertFrom-Json) | Where-Object client -ne "prism").id)
if (Compare-Object $releaseTargets @($matrix.id)) { throw "Run-client and release target matrices differ" }
foreach ($entry in $matrix) {
    if (@($entry.projects.project_id | Group-Object | Where-Object Count -gt 1).Count) { throw "Duplicate projects in $($entry.id)" }
    if (@($entry.compatible.versions.project_id | Group-Object | Where-Object Count -gt 1).Count) { throw "Duplicate compatible locks in $($entry.id)" }
    foreach ($project in @($entry.projects | Where-Object { $_.compatible -ne $false }).project_id) {
        if ($project -notin $entry.compatible.versions.project_id) { throw "Missing compatible lock for $project in $($entry.id)" }
    }
    foreach ($project in @($entry.test_driver_projects | Where-Object { $_ })) {
        if ($project -notin $entry.compatible.versions.project_id) { throw "Missing test-driver fixture lock for $project in $($entry.id)" }
    }
    foreach ($version in @($entry.compatible.versions)) { $global:Ae2CtVersions[$version.version_id] = @($version.project_id, $version.version) }
    $global:Ae2CtVersions[$entry.compatible.ae2_version_id] = @("XxWD5pD3", $entry.compatible.ae2_version)
    if ($entry.compatible.fabric_api_version_id) { $global:Ae2CtVersions[$entry.compatible.fabric_api_version_id] = @("P7dR8mSH", $entry.compatible.fabric_api_version) }
}

function Invoke-WebRequest {
    param([switch]$UseBasicParsing, [string]$Uri, [string]$OutFile)
    if ($Uri -like 'https://mediafilez.forgecdn.net/*' -and $Uri -notmatch '/files/\d+/(0|[1-9]\d{0,2})/') { throw "Invalid CDN path $Uri" }
    if ($OutFile) {
        if ($Uri -like '*/core.jar' -and $Uri -ne 'https://mediafilez.forgecdn.net/files/10500/483/core.jar') {
            throw "Wrong CurseForge download URL: $Uri"
        }
        [IO.File]::WriteAllBytes($OutFile, $(if ($global:Ae2CtBadDownload) { [byte[]](0) } else { $bytes }))
        return
    }
    $versions = if ($Uri -like "*minecraftforge*") { @("1.20.1-1", "1.20.1-99") } elseif ($Uri -like "*fabric-loader*") { @("0.1.0", "0.99.0") } else { @("21.1.1", "21.1.99", "26.1.2.1", "26.1.2.100") }
    [pscustomobject]@{ Content = "<metadata><versioning><versions>$($versions.ForEach({ "<version>$_</version>" }) -join '')</versions></versioning></metadata>" }
}

function New-TestVersion([string]$project, [string]$version) {
    [pscustomobject]@{
        id = "$project-$version"; version_number = $version
        dependencies = @([pscustomobject]@{
            project_id = $(if ($project -eq "XxWD5pD3" -and $global:Ae2CtAe2Dependency) { "Ck4E7v7R" } else { "XxWD5pD3" })
            version_id = "old-pin"; dependency_type = "required"
        })
        files = @([pscustomobject]@{ filename = "$project.jar"; hashes = [pscustomobject]@{ sha512 = $hash }; url = "https://example.invalid/$project.jar"; primary = $true })
    }
}

function Invoke-RestMethod {
    param([string]$Uri)
    $global:Ae2CtRequestedUris.Add($Uri)
    $versionId = [regex]::Match($Uri, "/version/([^/?]+)").Groups[1].Value
    if ($versionId) {
        $record = $global:Ae2CtVersions[$versionId]
        if (-not $record) { throw "Unknown mocked version $versionId" }
        return New-TestVersion $record[0] $record[1]
    }
    $project = [regex]::Match($Uri, "/project/([^/]+)/version").Groups[1].Value
    $decoded = [uri]::UnescapeDataString($Uri)
    $version = if ($project -eq "XxWD5pD3") {
        if ($decoded -like '*26.1.2*') { "26.99.0-beta" } elseif ($decoded -like '*1.21.1*') { "19.99.0" } else { "15.99.0" }
    } elseif ($project -eq "P7dR8mSH") { "0.99.0+1.20.1" } else { "latest" }
    return @(New-TestVersion $project $version)
}

function Assert-Line([string]$text, [string]$expected) {
    if ($expected -notin ($text -split "`r?`n")) { throw "Missing exact line '$expected' in:`n$text" }
}

try {
    $baseRuntime = Join-Path $temp 'base-only-runtime'
    $baseOutput = (& $script -Target '1.20.1-forge' -Root $temp -VersionMatrix $testMatrix -RuntimeDirectory $baseRuntime `
        -DriverScenario cpu-list-total-ttc -DriverOutputDirectory $temp -DriverWorld ae2ct-00000000000000000000000000000000 `
        -ResolveOnly -Packaged -BaseOnly 6>&1 | Out-String)
    Assert-Line $baseOutput 'base-only dependencies'
    $baseProfile = Get-Content (Join-Path $baseRuntime 'profile.json') -Raw | ConvertFrom-Json
    if ($baseProfile.dependencyMode -ne 'base') { throw 'Base-only profile omitted its dependency mode' }
    $baseManifest = @((Get-Content (Join-Path $baseRuntime 'mods/.ae2-crafting-time-run-mods.json') -Raw | ConvertFrom-Json).ForEach({ [string]$_ }))
    if (@($baseManifest | Where-Object { $_ -match '^(anaGQD2Q|pNabrMMw|rxYaglEe|u6dRKJwZ|1605404|1624558)\.jar$' }).Count) {
        throw "Base-only profile loaded optional catalogue projects: $($baseManifest -join ', ')"
    }
    if (@($baseManifest | Where-Object { $_ -like '*test-driver.jar' }).Count -ne 1 -or
            @($baseManifest | Where-Object { $_ -like 'ae2-crafting-time-*.jar' -and $_ -notlike '*test-driver.jar' }).Count -ne 1 -or
            "ae2-crafting-core-$coreVersion-forge-1.20.1.jar" -notin $baseManifest -or
            'XxWD5pD3.jar' -notin $baseManifest) {
        throw "Base-only packaged profile omitted AE2, production, or driver artifacts: $($baseManifest -join ', ')"
    }
    try {
        & $script -Target '1.20.1-forge' -Root $temp -VersionMatrix $testMatrix -ResolveOnly -BaseOnly -ProjectId pNabrMMw 6>&1 | Out-Null
        throw 'Base-only profile accepted an optional project'
    } catch { if ($_.Exception.Message -eq 'Base-only profile accepted an optional project') { throw } }

    foreach ($entry in $matrix) {
        if ($entry.id -in @("1.20.1-forge", "1.20.1-fabric", "1.21.1-neoforge", "26.1.2-neoforge")) {
            $game, $loader = $entry.id.Split("-", 2)
            $leaf = if ($loader -eq "forge") { "resolved-mods" } else { "mods" }
            $stale = Join-Path $temp "versions\$($entry.id)\run-dev\$leaf\ae2-crafting-time-old-$loader-$game-test-driver.jar"
            New-Item -ItemType Directory -Path (Split-Path -Parent $stale) -Force | Out-Null
            Set-Content -LiteralPath $stale -Value "stale"
        }
        $output = (& $script -Target $entry.id -Root $temp -VersionMatrix $testMatrix -ResolveOnly 6>&1 | Out-String)
        $major = if ($entry.id -like '1.20.1-*') { 17 } elseif ($entry.id -eq '1.21.1-neoforge') { 21 } else { 25 }
        Assert-Line $output "runtime java $major ($([Environment]::GetEnvironmentVariable("JAVA_HOME_$major")))"
        $selection = Get-Content -LiteralPath (Join-Path $temp 'java-selection.txt')
        if ($selection[0] -ne [Environment]::GetEnvironmentVariable("JAVA_HOME_$([Math]::Min($major, 21))") -or
                $selection[1] -notlike '*-Porg.gradle.java.installations.fromEnv=JAVA_HOME_17,JAVA_HOME_21,JAVA_HOME_25*' -or
                $selection[1] -notlike '*-Porg.gradle.java.installations.auto-detect=false*' -or
                $selection[1] -notlike '*-Porg.gradle.java.installations.auto-download=false*') {
            throw "Wrong Gradle Java selection for $($entry.id)"
        }
        Assert-Line $output "profile compatible"
        Assert-Line $output "runtime loader $($entry.compatible.loader_version)"
        Assert-Line $output "runtime ae2 $($entry.compatible.ae2_version)"
        if ($entry.id -eq '26.1.2-neoforge') {
            Assert-Line $output 'runtime ae2 26.1.16-beta'
            if ($selection[1] -notlike '*-PruntimeAe2NeoForge2612Version=26.1.15-beta *') {
                throw 'The 26.1.2 driver needs the published AE2 build artifact'
            }
        }
        if ($entry.compatible.fabric_api_version) { Assert-Line $output "runtime fabric-api $($entry.compatible.fabric_api_version)" }
        $replacedProjects = @($entry.curseforge.replaces_project_id)
        $compatibleProjects = @($entry.projects | Where-Object {
            $_.compatible -ne $false -and $_.project_id -notin $replacedProjects
        })
        foreach ($project in $compatibleProjects) {
            $expectedFile = if ($project.compatible_curseforge) { $project.compatible_curseforge.filename } else { "$($project.project_id).jar" }
            Assert-Line $output "mod $expectedFile"
        }
        $compatibleCurse = @($entry.curseforge | Where-Object { $_ -and $_.compatible -ne $false -and $_.compatible_full_profile -ne $false })
        $extraProjects = @(@($compatibleCurse.modrinth_dependencies) + @($compatibleCurse.compatible.modrinth_dependencies) + @($entry.projects.modrinth_dependencies) | Where-Object {
            $_ -and $_ -notin $compatibleProjects.project_id
        } | Sort-Object -Unique)
        foreach ($project in $extraProjects) { Assert-Line $output "mod $project.jar" }
        $mods = Join-Path $temp "versions\$($entry.id)\run-dev\$(if ($entry.id -eq '1.20.1-forge') { 'resolved-mods' } else { 'mods' })"
        $manifest = Get-Content -LiteralPath (Join-Path $mods ".ae2-crafting-time-run-mods.json") -Raw | ConvertFrom-Json
        if ($entry.id -eq '1.21.1-neoforge' -and
                ('ae2lt-3.0.0-pre-alpha.1.jar' -notin $manifest -or 'thunderbolt-2.1.0.jar' -notin $manifest)) {
            throw 'The compatible CPU list requires the reviewed Lightning Tech and Thunderbolt pair (#1075)'
        }
        if ($entry.id -eq '1.21.1-neoforge' -and 'udZtKfzP.jar' -in $manifest) {
            throw 'Known-crashing NeoEco leaked into the compatible NeoForge graph'
        }
        if ($entry.id -eq '1.21.1-neoforge' -and 'data_energistics-1.21.1-3.4.7.jar' -in $manifest) {
            throw 'The primary NeoForge lifecycle control must run without Data Energistics'
        }
        if ($entry.id -eq '1.21.1-neoforge' -and 'omnisequence-transfinite-21.3.1.3.jar' -in $manifest) {
            throw 'Excluded OmniSequence leaked into the compatible NeoForge graph'
        }
        if ($entry.id -eq '1.20.1-forge' -and ('4inoel9g.jar' -notin $manifest -or
                'u6dRKJwZ.jar' -notin $manifest -or @($manifest -like 'jei_plus_plus-*.jar').Count)) {
            throw 'Forge needs WCWT and JEI in the primary graph and JEI++ in a separate client'
        }
        $curseCount = $compatibleCurse.Count
        $driverCount = if ($entry.id -in @("1.20.1-forge", "1.20.1-fabric", "1.21.1-neoforge", "26.1.2-neoforge")) { 1 } else { 0 }
        if ($manifest.Count -ne $compatibleProjects.Count + $extraProjects.Count + $curseCount + $driverCount) { throw "Unexpected compatible managed-mod count for $($entry.id)" }
        foreach ($project in $replacedProjects) {
            if ("$project.jar" -in $manifest) { throw "Replaced project $project was also installed" }
        }
        if ($entry.id -in @("1.20.1-forge", "1.20.1-fabric", "1.21.1-neoforge", "26.1.2-neoforge")) {
            $driverName = "ae2-crafting-time-$modVersion-$loader-$game-test-driver.jar"
            if ($driverName -notin $manifest -or -not (Test-Path -LiteralPath (Join-Path $mods $driverName))) { throw "Missing compatible driver" }
            if (Test-Path -LiteralPath $stale) { throw "Stale driver was not removed" }
        } elseif (Get-ChildItem -LiteralPath $mods -Filter "*test-driver.jar" -File -ErrorAction SilentlyContinue) {
            throw "Driver leaked into $($entry.id)"
        }

        $output = (& $script -Target $entry.id -Root $temp -VersionMatrix $testMatrix -Latest -ResolveOnly 6>&1 | Out-String)
        Assert-Line $output "profile latest"
        foreach ($project in @($entry.projects | Where-Object { $_.project_id -notin $replacedProjects })) {
            $expectedFile = if ($project.latest_curseforge) { $project.latest_curseforge.filename } else { "$($project.project_id).jar" }
            Assert-Line $output "mod $expectedFile"
        }
        $latestMods = Join-Path $temp "versions\$($entry.id)\run-latest\$(if ($entry.id -eq '1.20.1-forge') { 'resolved-mods' } else { 'mods' })"
        if (-not (Test-Path -LiteralPath (Join-Path $latestMods ".ae2-crafting-time-run-mods.json"))) { throw "Missing latest manifest for $($entry.id)" }
        $latestManifest = @((Get-Content -LiteralPath (Join-Path $latestMods '.ae2-crafting-time-run-mods.json') -Raw |
            ConvertFrom-Json).ForEach({ [string]$_ }))
        if ($entry.id -eq '26.1.2-neoforge') {
            $argsFile = Join-Path $temp 'java-selection.txt'
            if ((Get-Content $argsFile -Raw) -notlike '*-PruntimeAe2NeoForge2612Version=26.99.0-beta *') {
                throw 'Unpackaged latest must use the resolved AE2 version'
            }
            $stage = Join-Path $temp 'packaged-latest'
            $log = (& $script -Target $entry.id -Root $temp -VersionMatrix $testMatrix -RuntimeDirectory $stage `
                -Packaged -Latest -BaseOnly -ResolveOnly 6>&1 | Out-String)
            Assert-Line $log "compile ae2 $($entry.compatible.ae2_compile_version)"
            Assert-Line $log 'runtime ae2 26.99.0-beta'
            if ((Get-Content $argsFile -Raw) -notlike "*-PruntimeAe2NeoForge2612Version=$($entry.compatible.ae2_compile_version) *" -or
                    (Get-Content (Join-Path $stage 'profile.json') -Raw | ConvertFrom-Json).ae2 -ne '26.99.0-beta' -or
                    !(Test-Path (Join-Path $stage 'mods/XxWD5pD3.jar'))) {
                throw 'Packaged latest must compile against the baseline and load the resolved AE2 release'
            }
        }
        if ($entry.id -eq '26.1.2-neoforge' -and ('M5jhzZXH.jar' -notin $latestManifest -or 'M5jhzZXH.jar' -notin $manifest)) {
            throw 'Both 26.1.2 Lightning Tech builds require Thunderbolt'
        }
        if ($entry.id -eq '1.21.1-neoforge' -and 'udZtKfzP.jar' -notin $latestManifest) {
            throw 'NeoEco disappeared from the latest NeoForge diagnostic graph'
        }
        if ($entry.id -eq '1.21.1-neoforge' -and
                ('ae2lt-3.0.0-pre-alpha.1.jar' -notin $latestManifest -or
                 'thunderbolt-2.1.0.jar' -notin $latestManifest -or
                 'data_energistics-1.21.1-3.4.7.jar' -notin $latestManifest -or
                 'mixinextras-neoforge-0.5.5.jar' -notin $latestManifest)) {
            throw 'The latest NeoForge diagnostic graph lost a Data or Lightning Tech prerequisite'
        }
        if ($entry.id -eq '1.21.1-neoforge' -and 'omnisequence-transfinite-21.3.1.3.jar' -notin $latestManifest) {
            throw 'OmniSequence disappeared from the latest NeoForge diagnostic graph'
        }
    }

    & $script -Target "1.20.1-fabric" -Root $temp -VersionMatrix $testMatrix -DriverScenario craft-plan `
        -DriverOutputDirectory $temp -DriverWorld ae2ct-00000000000000000000000000000000 -ResolveOnly 6>&1 | Out-Null
    foreach ($focusedTarget in @("1.20.1-fabric", "1.21.1-neoforge")) {
        $focusedRuntime = Join-Path $temp "focused-$focusedTarget"
        & $script -Target $focusedTarget -Root $temp -VersionMatrix $testMatrix -DriverScenario no-space-status `
            -DriverOutputDirectory $temp -DriverWorld ae2ct-00000000000000000000000000000000 `
            -RuntimeDirectory $focusedRuntime -ProjectId u6dRKJwZ -ResolveOnly 6>&1 | Out-Null
        $focusedMods = @((Get-Content (Join-Path $focusedRuntime "mods/.ae2-crafting-time-run-mods.json") -Raw | ConvertFrom-Json).ForEach({ [string]$_ }))
        if (@($focusedMods).Count -ne 2 -or "u6dRKJwZ.jar" -notin $focusedMods) {
            throw "Focused $focusedTarget must allow an absent driver dependency list"
        }
    }
    foreach ($focusedTarget in @('1.20.1-forge', '1.21.1-neoforge', '26.1.2-neoforge')) {
        $entry = $matrix | Where-Object id -eq $focusedTarget
        $plus = $entry.projects | Where-Object project_id -eq 'xr109llC'
        if (@($plus.modrinth_dependencies).Count -ne 1 -or $plus.modrinth_dependencies[0] -ne 'JiOqfoFM') {
            throw "ExtendedAE-Plus must declare exactly one ExtendedAE prerequisite for $focusedTarget"
        }
        foreach ($latestProfile in @($false, $true)) {
            $global:Ae2CtRequestedUris.Clear()
            $focusedRuntime = Join-Path $temp "extendedae-plus-$focusedTarget-$latestProfile"
            $params = @{ Target = $focusedTarget; Root = $temp; VersionMatrix = $testMatrix
                RuntimeDirectory = $focusedRuntime; ProjectId = 'xr109llC'; ResolveOnly = $true }
            if ($latestProfile) { $params.Latest = $true }
            & $script @params 6>&1 | Out-Null
            $leaf = if ($focusedTarget -eq '1.20.1-forge') { 'resolved-mods' } else { 'mods' }
            $focusedMods = @((Get-Content (Join-Path $focusedRuntime "$leaf/.ae2-crafting-time-run-mods.json") -Raw | ConvertFrom-Json).ForEach({ [string]$_ }))
            $driver = "ae2-crafting-time-$modVersion-$(if ($focusedTarget -eq '1.20.1-forge') { 'forge-1.20.1' } else { 'neoforge-' + $focusedTarget.Split('-')[0] })-test-driver.jar"
            $extendedFile = if ($latestProfile) { ($entry.projects | Where-Object project_id -eq 'JiOqfoFM').latest_curseforge.filename }
                else { ($entry.projects | Where-Object project_id -eq 'JiOqfoFM').compatible_curseforge.filename }
            if ($focusedMods.Count -ne 3 -or @($focusedMods | Where-Object { $_ -eq $extendedFile }).Count -ne 1 -or
                    'xr109llC.jar' -notin $focusedMods -or $driver -notin $focusedMods) {
                throw "Focused ExtendedAE-Plus graph included missing, duplicate, or unrelated projects for $focusedTarget (latest=$latestProfile): $($focusedMods -join ', ')"
            }
            foreach ($project in @('xr109llC', 'JiOqfoFM')) {
                $pin = $entry.compatible.versions | Where-Object project_id -eq $project
                $expected = if ($latestProfile) { "/project/$project/version?" } else { "/version/$($pin.version_id)" }
                if (-not @($global:Ae2CtRequestedUris | Where-Object { $_.Contains($expected) }).Count) {
                    throw "Focused ExtendedAE-Plus graph did not request $project through $expected for $focusedTarget"
                }
            }
        }
    }
    $customRuntime = Join-Path $temp "custom-runtime"
    $global:Ae2CtAe2Dependency = $true
    try {
        $focusedOutput = (& $script -Target "1.20.1-forge" -Root $temp -VersionMatrix $testMatrix `
            -RuntimeDirectory $customRuntime -DriverScenario ae2wtlib-terminal -DriverOutputDirectory $temp `
            -DriverWorld ae2ct-00000000000000000000000000000000 -ProjectId pNabrMMw -ResolveOnly 6>&1 | Out-String)
    } finally { $global:Ae2CtAe2Dependency = $false }
    Assert-Line $focusedOutput "focused projects pNabrMMw"
    if (-not (Test-Path -LiteralPath (Join-Path $customRuntime "resolved-mods\ae2-crafting-time-$modVersion-forge-1.20.1-test-driver.jar"))) {
        throw "Custom runtime directory did not receive the driver"
    }
    $focusedManifest = @((Get-Content -LiteralPath (Join-Path $customRuntime "resolved-mods\.ae2-crafting-time-run-mods.json") -Raw | ConvertFrom-Json).ForEach({ [string]$_ }))
    if (@($focusedManifest).Count -ne 4 -or "pNabrMMw.jar" -notin $focusedManifest -or
            "Ck4E7v7R.jar" -notin $focusedManifest -or "PbNc6qBY.jar" -notin $focusedManifest) {
        throw "Focused profile omitted an AE2 dependency or loaded unrelated projects"
    }

    & $script -Target "1.20.1-forge" -Root $temp -VersionMatrix $testMatrix -RuntimeDirectory $customRuntime `
        -ProjectId 1624558 -ResolveOnly 6>&1 | Out-Null
    $curseManifest = @((Get-Content -LiteralPath (Join-Path $customRuntime "resolved-mods\.ae2-crafting-time-run-mods.json") -Raw | ConvertFrom-Json).ForEach({ [string]$_ }))
    if (@($curseManifest).Count -ne 6 -or
            "omnisequence-transfinite-2.1.3-forge.jar" -notin $curseManifest -or
            "ExtendedAE-1.20-1.4.22-forge.jar" -notin $curseManifest -or
            "appliedenhancements-1.2.4-forge.jar" -notin $curseManifest -or
            "Glodium-1.20-1.5-forge.jar" -notin $curseManifest -or
            "ProjectE-1.20.1-PE1.0.1.jar" -notin $curseManifest) {
        throw "Focused CurseForge profile omitted an explicit dependency"
    }
    $pairRuntime = Join-Path $temp 'neoeco-lightning'
    $pairArgs = @{ Target='1.21.1-neoforge'; Root=$temp; VersionMatrix=$testMatrix; RuntimeDirectory=$pairRuntime
        ProjectId=@('udZtKfzP','1527395'); ResolveOnly=$true; Latest=$true }
    foreach ($paired in $true,$false) {
        & $script @pairArgs -NeoEcoPair:$paired 6>&1 | Out-Null
        $installed = Get-Content (Join-Path $pairRuntime 'mods/.ae2-crafting-time-run-mods.json') -Raw | ConvertFrom-Json
        $expected = if ($paired) { 'neoeco_pair' } else { 'latest' }
        foreach ($dependency in $neoForge.curseforge | Where-Object neoeco_pair) {
            if ($dependency.$expected.filename -notin $installed) { throw "Missing $expected file for $($dependency.name)" }
        }
    }
    try {
        & $script @pairArgs -NeoEcoPair -Latest:$false 6>&1 | Out-Null
        throw 'Accepted paired files in a compatible client'
    } catch { if ($_.Exception.Message -notlike 'NeoEcoPair needs*') { throw } }
    $jeiRuntime = Join-Path $temp 'focused-jei-plus'
    & $script -Target '1.20.1-forge' -Root $temp -VersionMatrix $testMatrix -RuntimeDirectory $jeiRuntime `
        -ProjectId 1645653 -ResolveOnly 6>&1 | Out-Null
    $jeiMods = Get-Content (Join-Path $jeiRuntime 'resolved-mods/.ae2-crafting-time-run-mods.json') -Raw | ConvertFrom-Json
    if ('u6dRKJwZ.jar' -notin $jeiMods -or '4inoel9g.jar' -in $jeiMods -or
            @($jeiMods -like 'jei_plus_plus-*.jar').Count -ne 1) {
        throw 'The focused JEI++ client needs JEI and must exclude WCWT'
    }
    $dataRuntime = Join-Path $temp 'focused-data-energistics'
    & $script -Target '1.21.1-neoforge' -Root $temp -VersionMatrix $testMatrix -RuntimeDirectory $dataRuntime `
        -ProjectId 1565514 -ResolveOnly 6>&1 | Out-Null
    $dataManifest = @((Get-Content -LiteralPath (Join-Path $dataRuntime 'mods/.ae2-crafting-time-run-mods.json') -Raw |
        ConvertFrom-Json).ForEach({ [string]$_ }))
    if ('data_energistics-1.21.1-3.4.7.jar' -notin $dataManifest -or 'B1CBVXHX.jar' -notin $dataManifest -or
            @($dataManifest -like 'ae2lt-*.jar').Count -or @($dataManifest -like 'thunderbolt-*.jar').Count) {
        throw 'Focused Data Energistics graph lost its prerequisite or included unrequested Lightning Tech/Thunderbolt'
    }

    try {
        & $script -Target "1.20.1-forge" -Root $temp -VersionMatrix $testMatrix -ProjectId missing -ResolveOnly 6>&1 | Out-Null
        throw "Expected an unknown focused project failure"
    } catch {
        if ($_.Exception.Message -ne "Unknown project missing for 1.20.1-forge") { throw }
    }

    & $script -Target "1.20.1-forge" -Root $temp -VersionMatrix $testMatrix -RuntimeDirectory $customRuntime `
        -ProjectId 1605404 -ResolveOnly 6>&1 | Out-Null
    $forkManifest = @((Get-Content -LiteralPath (Join-Path $customRuntime "resolved-mods\.ae2-crafting-time-run-mods.json") -Raw | ConvertFrom-Json).ForEach({ [string]$_ }))
    if (@($forkManifest).Count -ne 3 -or "pfjLUfGv.jar" -notin $forkManifest -or
            "applied-botanics-forge-1.5.2.jar" -notin $forkManifest -or "545hUrw9.jar" -in $forkManifest) {
        throw "Focused fork profile did not replace the original with its Botania dependency"
    }
    & $script -Target "1.20.1-forge" -Root $temp -VersionMatrix $testMatrix -RuntimeDirectory $customRuntime `
        -ProjectId 545hUrw9 -ResolveOnly 6>&1 | Out-Null
    $originalManifest = @((Get-Content -LiteralPath (Join-Path $customRuntime "resolved-mods\.ae2-crafting-time-run-mods.json") -Raw | ConvertFrom-Json).ForEach({ [string]$_ }))
    if (@($originalManifest).Count -ne 2 -or "545hUrw9.jar" -notin $originalManifest -or
            "applied-botanics-forge-1.5.2.jar" -in $originalManifest) {
        throw "Focused original profile retained the fork"
    }
    try {
        & $script -Target "1.20.1-forge" -Root $temp -VersionMatrix $testMatrix -ProjectId 1605404,545hUrw9 -ResolveOnly 6>&1 | Out-Null
        throw "Expected mutually exclusive project rejection"
    } catch {
        if ($_.Exception.Message -ne "Cannot load projects 1605404 and 545hUrw9 together") { throw }
    }
    $previousErrorAction = $ErrorActionPreference
    try {
        $ErrorActionPreference = 'Continue'
        $fileOutput = (& powershell.exe -NoProfile -ExecutionPolicy Bypass -File $script -Target '1.20.1-forge' `
            -Root $temp -VersionMatrix $testMatrix -ProjectId '1605404,545hUrw9' -ResolveOnly 2>&1 | Out-String)
    } finally { $ErrorActionPreference = $previousErrorAction }
    if ($LASTEXITCODE -eq 0 -or $fileOutput -notmatch 'Cannot load projects 1605404 and 545hUrw9 together' -or
            $fileOutput -match 'positional parameter') {
        throw "PowerShell -File did not preserve both selected projects: $fileOutput"
    }
    try {
        & $script -Target "1.20.1-forge" -Root $temp -VersionMatrix $testMatrix -ProjectId ayN3DZKb -ResolveOnly 6>&1 | Out-Null
        throw "Expected an excluded focused project failure"
    } catch {
        if ($_.Exception.Message -ne "Focused project ayN3DZKb is excluded from the compatible profile") { throw }
    }
    try {
        & $script -Target '1.21.1-neoforge' -Root $temp -VersionMatrix $testMatrix -ProjectId udZtKfzP -ResolveOnly 6>&1 | Out-Null
        throw 'Expected NeoEco compatible-project rejection'
    } catch {
        if ($_.Exception.Message -ne 'Focused project udZtKfzP is excluded from the compatible profile') { throw }
    }
    try {
        & $script -Target '1.21.1-neoforge' -Root $temp -VersionMatrix $testMatrix -ProjectId 1624558 -ResolveOnly 6>&1 | Out-Null
        throw 'Expected compatible OmniSequence project rejection'
    } catch {
        if ($_.Exception.Message -ne 'Focused project 1624558 is excluded from the compatible profile') { throw }
    }

    $extraMatrix = Join-Path $temp "extra-dependencies.json"
    $extraData = Get-Content $testMatrix -Raw | ConvertFrom-Json
    $extraForge = $extraData | Where-Object id -eq "1.20.1-forge"
    ($extraForge.projects | Where-Object project_id -eq "ayN3DZKb").modrinth_dependencies = @("rxYaglEe", "rxYaglEe", "XxWD5pD3")
    $extraForge.projects | Where-Object project_id -eq "rxYaglEe" |
        Add-Member -NotePropertyName modrinth_dependencies -NotePropertyValue @("ayN3DZKb") -Force
    [IO.File]::WriteAllText($extraMatrix, ($extraData | ConvertTo-Json -Depth 20), [Text.UTF8Encoding]::new($false))
    & $script -Target "1.20.1-forge" -Root $temp -VersionMatrix $extraMatrix -RuntimeDirectory $customRuntime `
        -Latest -ProjectId ayN3DZKb -ResolveOnly 6>&1 | Out-Null
    $extraManifest = @((Get-Content (Join-Path $customRuntime "resolved-mods\.ae2-crafting-time-run-mods.json") -Raw | ConvertFrom-Json).ForEach({ [string]$_ }))
    if ($extraManifest.Count -ne 3 -or @($extraManifest | Where-Object { $_ -eq "rxYaglEe.jar" }).Count -ne 1 -or
            ($extraForge.projects | Where-Object project_id -eq "ayN3DZKb").latest_curseforge.filename -notin $extraManifest -or "XxWD5pD3.jar" -in $extraManifest) {
        throw "Explicit Modrinth dependencies were omitted, duplicated, or failed to terminate a cycle: $($extraManifest -join ', ')"
    }

    $env:AE2CT_DRIVER_BUILD_FAIL = "1"
    try {
        & $script -Target "1.20.1-forge" -Root $temp -VersionMatrix $testMatrix -ResolveOnly 6>&1 | Out-Null
        throw "Expected a test-driver build failure"
    } catch {
        if ($_.Exception.Message -ne "Test-driver build failed") { throw }
    } finally { Remove-Item Env:\AE2CT_DRIVER_BUILD_FAIL -ErrorAction SilentlyContinue }

    $treeFile = ($forge.projects | Where-Object project_id -eq 'a1RwDz90').compatible_curseforge.filename
    $badFile = Join-Path $temp "versions\1.20.1-forge\run-dev\resolved-mods\$treeFile"
    Remove-Item -LiteralPath $badFile -Force
    $global:Ae2CtBadDownload = $true
    try {
        & $script -Target "1.20.1-forge" -Root $temp -VersionMatrix $testMatrix -ResolveOnly 6>&1 | Out-Null
        throw "Expected a hash mismatch"
    } catch {
        if ($_.Exception.Message -ne "Hash mismatch for $treeFile") { throw }
    } finally { $global:Ae2CtBadDownload = $false }
    foreach ($target in @('1.20.1-forge','1.20.1-fabric')) {
        $packaged = Join-Path $temp "packaged-$target"
        # A second preparation must keep the resolved files listed in the manifest.
        foreach ($attempt in 1,2) {
            & $script -Target $target -Root $temp -VersionMatrix $testMatrix -ResolveOnly -Packaged -RuntimeDirectory $packaged 6>&1 | Out-Null
            $files = Get-Content (Join-Path $packaged 'mods/.ae2-crafting-time-run-mods.json') -Raw | ConvertFrom-Json
            foreach ($file in $files) {
                if (-not (Test-Path -LiteralPath (Join-Path $packaged "mods/$file"))) { throw "Packaged manifest refers to a missing file: $file" }
            }
            if (-not (Test-Path -LiteralPath (Join-Path $packaged 'profile.json'))) { throw 'Packaged loader identity is missing' }
            $packagedProfile = Get-Content -LiteralPath (Join-Path $packaged 'profile.json') -Raw | ConvertFrom-Json
            if ($packagedProfile.dependencyMode -ne 'catalogue') { throw 'Catalogue profile omitted its dependency mode' }
        }
    }
    $published = Join-Path $temp 'published'
    $forge.curseforge = @([pscustomobject]@{ project_id = 1891504
        compatible = @{ file_id = 10500483; filename = 'core.jar'; sha512 = $hash } })
    $forge | ConvertTo-Json -Depth 20 | Set-Content $testMatrix
    $options = @{ Target = '1.20.1-forge'; Root = $temp; VersionMatrix = $testMatrix; RuntimeDirectory = $published
        ResolveOnly = $true; Packaged = $true; PublishedOnly = $true; ProjectId = '1891504' }
    & $script @options
    $installed = Get-ChildItem "$published/mods" -Filter '*.jar'
    if ('core.jar' -notin $installed.Name -or 'XxWD5pD3.jar' -notin $installed.Name -or
        ($installed.Name -like 'ae2-crafting-time-*')) { throw 'Wrong published mod set' }
    try { & $script @options; throw 'Reused a populated runtime' }
    catch { if ($_.Exception.Message -notlike 'PublishedOnly requires*') { throw } }
    Write-Host "run-client checks passed"
} finally {
    $tempRoot = [IO.Path]::GetFullPath([IO.Path]::GetTempPath())
    $resolvedTemp = [IO.Path]::GetFullPath($temp)
    if ($resolvedTemp.StartsWith($tempRoot, [StringComparison]::OrdinalIgnoreCase) -and (Test-Path -LiteralPath $resolvedTemp)) { Remove-Item -LiteralPath $resolvedTemp -Recurse -Force }
}
