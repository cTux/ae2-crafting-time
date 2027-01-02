param(
    [Parameter(Mandatory = $true)]
    [ValidateSet("1.20.1-forge", "1.20.1-fabric", "1.21.1-neoforge", "26.1.2-neoforge")]
    [string]$Target,
    [switch]$Latest,
    [switch]$NeoEcoPair,
    [switch]$ResolveOnly,
    [switch]$Packaged,
    [switch]$PublishedOnly,
    [string]$Root,
    [string]$VersionMatrix,
    [string]$RuntimeDirectory,
    [string]$DriverScenario,
    [string]$DriverOutputDirectory,
    [string]$DriverWorld,
    [string[]]$ProjectId,
    [switch]$BaseOnly,
    [switch]$Interactive,
    [Parameter(ValueFromRemainingArguments = $true)]
    [string[]]$GradleArgs
)

$ErrorActionPreference = "Stop"
if (!$ResolveOnly) { throw "Use scripts/run-ui-smoke.ps1 for live checks on private Ubuntu" }
if ($PublishedOnly -and (-not $ResolveOnly -or -not $Packaged -or -not $RuntimeDirectory -or
        (Test-Path -LiteralPath $RuntimeDirectory) -or -not $ProjectId -or $DriverScenario)) {
    throw 'PublishedOnly requires ResolveOnly, Packaged, ProjectId and a new RuntimeDirectory without a driver scenario'
}
if ($ProjectId) {
    $ProjectId = @($ProjectId | ForEach-Object { $_ -split ',' } | ForEach-Object {
        if ($_ -cnotmatch '^[A-Za-z0-9]+$') { throw 'Invalid ProjectId' }
        $_
    })
}
if ($Packaged -and -not $ResolveOnly) { throw 'Packaged preparation requires -ResolveOnly; launch copied artifacts in Ubuntu' }
if ($BaseOnly -and $ProjectId) { throw 'Base-only preparation cannot select optional projects' }
$javaHomes = @{}
foreach ($major in 17, 21, 25) {
    $javaHomes[$major] = & (Join-Path $PSScriptRoot 'get-java-home.ps1') -Major $major
    [Environment]::SetEnvironmentVariable("JAVA_HOME_$major", $javaHomes[$major], 'Process')
}
$clientJava = if ($Target -like '1.20.1-*') { 17 } elseif ($Target -eq '1.21.1-neoforge') { 21 } else { 25 }
$env:JAVA_HOME = $javaHomes[[Math]::Min($clientJava, 21)]
$env:Path = "$(Join-Path $env:JAVA_HOME 'bin');$env:Path"
$GradleArgs += @('-Porg.gradle.java.installations.fromEnv=JAVA_HOME_17,JAVA_HOME_21,JAVA_HOME_25',
    '-Porg.gradle.java.installations.auto-detect=false', '-Porg.gradle.java.installations.auto-download=false')
Write-Host "runtime java $clientJava ($($javaHomes[$clientJava]))"
$api = "https://api.modrinth.com/v2"
$profiles = @{
    "1.20.1-forge" = [pscustomobject]@{
        Module = "mc_1_20_1_forge"; Game = "1.20.1"; Loader = "forge"
        LoaderMetadata = "https://maven.minecraftforge.net/net/minecraftforge/forge/maven-metadata.xml"
        LoaderPrefix = "1.20.1-"
        LoaderProperty = "runtimeForge1201Version"; Ae2Property = "runtimeAe2Forge1201Version"
    }
    "1.20.1-fabric" = [pscustomobject]@{
        Module = "fabric_1_20_1"; Game = "1.20.1"; Loader = "fabric"
        LoaderMetadata = "https://maven.fabricmc.net/net/fabricmc/fabric-loader/maven-metadata.xml"
        LoaderPrefix = ""
        LoaderProperty = "runtimeFabricLoader1201Version"; Ae2Property = "runtimeAe2Fabric1201Version"
    }
    "1.21.1-neoforge" = [pscustomobject]@{
        Module = "mc_1_21_1_neoforge"; Game = "1.21.1"; Loader = "neoforge"
        LoaderMetadata = "https://maven.neoforged.net/releases/net/neoforged/neoforge/maven-metadata.xml"
        LoaderPrefix = "21.1."
        LoaderProperty = "runtimeNeoForge1211Version"; Ae2Property = "runtimeAe2NeoForge1211Version"
    }
    "26.1.2-neoforge" = [pscustomobject]@{
        Module = "mc_26_1_2_neoforge"; Game = "26.1.2"; Loader = "neoforge"
        LoaderMetadata = "https://maven.neoforged.net/releases/net/neoforged/neoforge/maven-metadata.xml"
        LoaderPrefix = "26.1.2."
        LoaderProperty = "runtimeNeoForge2612Version"; Ae2Property = "runtimeAe2NeoForge2612Version"
    }
}
$provided = [Collections.Generic.HashSet[string]]::new([string[]]@("XxWD5pD3", "P7dR8mSH"))
$visited = [Collections.Generic.HashSet[string]]::new()
$managed = [Collections.Generic.List[string]]::new()
$profile = $profiles[$Target]
$root = if ($Root) { $Root } else { Split-Path -Parent $PSScriptRoot }
$runName = if ($Latest) { "run-latest" } else { "run-dev" }
$run = if ($RuntimeDirectory) { [IO.Path]::GetFullPath($RuntimeDirectory) } else { Join-Path $root "versions\$Target\$runName" }
$mods = Join-Path $run $(if ($Target -eq "1.20.1-forge" -and -not $Packaged) { "resolved-mods" } else { "mods" })
$manifest = Join-Path $mods ".ae2-crafting-time-run-mods.json"
New-Item -ItemType Directory -Path $mods -Force | Out-Null
$matrixPath = if ($VersionMatrix) { $VersionMatrix } else { Join-Path $PSScriptRoot "run-client-versions.json" }
$matrix = Get-Content -LiteralPath $matrixPath -Raw | ConvertFrom-Json
$matrixEntry = $matrix | Where-Object { $_.id -eq $Target }
if (-not $matrixEntry) { throw "No run-client version entry for $Target" }
$requestedProjects = @($ProjectId | Where-Object { $_ } | ForEach-Object { [string]$_ })
if ($NeoEcoPair -and (!$Latest -or $Target -ne '1.21.1-neoforge' -or
        'udZtKfzP' -cnotin $requestedProjects -or '1527395' -notin $requestedProjects)) {
    throw 'NeoEcoPair needs a focused latest 1.21.1 NeoForge client with NeoEco and Lightning Tech'
}
$availableProjects = @($matrixEntry.projects.project_id | ForEach-Object { [string]$_ }) +
    @($matrixEntry.curseforge.project_id | ForEach-Object { [string]$_ })
foreach ($requestedProject in $requestedProjects) {
    if ($requestedProject -notin $availableProjects) { throw "Unknown project $requestedProject for $Target" }
}
if (-not $Latest) {
    $excludedCurse = @($matrixEntry.curseforge | Where-Object { $_.compatible -eq $false -and [string]$_.project_id -in $requestedProjects })
    if ($excludedCurse) { throw "Focused project $($excludedCurse[0].project_id) is excluded from the compatible profile" }
}
foreach ($replacement in @($matrixEntry.curseforge | Where-Object {
    -not $BaseOnly -and $_.replaces_project_id -and
        ($requestedProjects.Count -eq 0 -or [string]$_.project_id -in $requestedProjects)
})) {
    if ($replacement.replaces_project_id -in $requestedProjects) {
        throw "Cannot load projects $($replacement.project_id) and $($replacement.replaces_project_id) together"
    }
    $null = $provided.Add([string]$replacement.replaces_project_id)
}
$projects = @($matrixEntry.projects | Where-Object {
    -not $BaseOnly -and ($Latest -or $_.compatible -ne $false) -and
        ($requestedProjects.Count -eq 0 -or [string]$_.project_id -in $requestedProjects)
} | Select-Object -ExpandProperty project_id)
if (-not $Latest) {
    $excluded = @($matrixEntry.projects | Where-Object {
        $_.compatible -eq $false -and [string]$_.project_id -in $requestedProjects
    })
    if ($excluded) { throw "Focused project $($excluded[0].project_id) is excluded from the compatible profile" }
}
$versionPins = @{}
foreach ($dependency in @($matrixEntry.compatible.versions)) {
    $versionPins[$dependency.project_id] = $dependency.version_id
}

if ($Target -eq "1.20.1-forge" -and -not $Packaged) {
    $legacyMods = Join-Path $run "mods"
    $oldManifest = Join-Path $legacyMods ".ae2-crafting-time-run-mods.json"
    if (Test-Path -LiteralPath $oldManifest) {
        foreach ($filename in (Get-Content -LiteralPath $oldManifest -Raw | ConvertFrom-Json)) {
            Remove-Item -LiteralPath (Join-Path $legacyMods ([IO.Path]::GetFileName($filename))) -Force -ErrorAction SilentlyContinue
        }
        Remove-Item -LiteralPath $oldManifest -Force
    }
}

function Get-ProjectVersion([string]$projectId) {
    if (-not $Latest) {
        $versionId = $versionPins[$projectId]
        if (-not $versionId) { throw "Missing compatible version for Modrinth project $projectId" }
        return Invoke-RestMethod -Uri "$api/version/$versionId"
    }
    $game = [uri]::EscapeDataString("[`"$($profile.Game)`"]")
    $loader = [uri]::EscapeDataString("[`"$($profile.Loader)`"]")
    $versions = Invoke-RestMethod -Uri "$api/project/$projectId/version?game_versions=$game&loaders=$loader"
    return $versions[0]
}

function Get-LatestMavenVersion([string]$url, [string]$prefix) {
    [xml]$metadata = (Invoke-WebRequest -UseBasicParsing -Uri $url).Content
    $versions = @($metadata.metadata.versioning.versions.version | Where-Object { $_ -like "$prefix*" })
    if ($versions.Count -eq 0) { throw "No Maven version starts with $prefix at $url" }
    return $versions[-1]
}

function Get-Sha512([string]$path) {
    $algorithm = [Security.Cryptography.SHA512]::Create()
    $stream = [IO.File]::OpenRead($path)
    try { return (([BitConverter]::ToString($algorithm.ComputeHash($stream)) -replace "-", "").ToLowerInvariant()) }
    finally { $stream.Dispose(); $algorithm.Dispose() }
}

function Install-File($file) {
    $destination = Join-Path $mods $file.filename
    $expected = $file.hashes.sha512
    if (-not (Test-Path -LiteralPath $destination) -or
            (Get-Sha512 $destination) -ne $expected) {
        $download = "$destination.download"
        Invoke-WebRequest -UseBasicParsing -Uri $file.url -OutFile $download
        if ((Get-Sha512 $download) -ne $expected) {
            Remove-Item -LiteralPath $download -Force
            throw "Hash mismatch for $($file.filename)"
        }
        Move-Item -LiteralPath $download -Destination $destination -Force
    }
    $managed.Add($file.filename)
    Write-Host "mod $($file.filename)"
}

function Install-CurseForgeFile($file) {
    if ($file.url) {
        Install-File ([pscustomobject]@{ filename = $file.filename; hashes = @{ sha512 = $file.sha512 }; url = $file.url })
        return
    }
    $fileId = [string]$file.file_id
    $group = $fileId.Substring(0, $fileId.Length - 3)
    $rest = [int]$fileId.Substring($fileId.Length - 3)
    Install-File ([pscustomobject]@{
        filename = $file.filename
        hashes = [pscustomobject]@{ sha512 = $file.sha512 }
        url = "https://mediafilez.forgecdn.net/files/$group/$rest/$([uri]::EscapeDataString($file.filename))"
    })
}

function Install-Project([string]$projectId) {
    if ($provided.Contains($projectId) -or -not $visited.Add($projectId)) { return }
    $version = Get-ProjectVersion $projectId
    if (-not $version) {
        throw "No $($profile.Game) $($profile.Loader) version for Modrinth project $projectId"
    }
    foreach ($dependency in @($version.dependencies | Where-Object dependency_type -eq "required")) {
        Install-Project $dependency.project_id
    }
    $project = $matrixEntry.projects | Where-Object project_id -eq $projectId | Select-Object -First 1
    foreach ($dependency in @($project.modrinth_dependencies | Where-Object { $_ })) {
        Install-Project $dependency
    }
    $override = if ($Latest) { $project.latest_curseforge } else { $project.compatible_curseforge }
    if ($override) {
        Install-CurseForgeFile $override
        return
    }
    $file = $version.files | Where-Object primary | Select-Object -First 1
    if (-not $file) { $file = $version.files | Select-Object -First 1 }
    if (-not $file) { throw "Modrinth version $($version.id) has no files" }
    Install-File $file
}

foreach ($projectId in $projects) { Install-Project $projectId }
if ($DriverScenario -and $requestedProjects.Count) {
    foreach ($projectId in @($matrixEntry.test_driver_projects | Where-Object { $_ })) { Install-Project $projectId }
}
$curseforgeProjects = [Collections.Generic.HashSet[string]]::new()
function Add-CurseForgeProject([string]$projectId) {
    if (-not $curseforgeProjects.Add($projectId)) { return }
    $dependency = $matrixEntry.curseforge | Where-Object { [string]$_.project_id -eq $projectId } | Select-Object -First 1
    foreach ($requiredProject in @($dependency.dependencies)) { Add-CurseForgeProject ([string]$requiredProject) }
}
if ($BaseOnly) {
    # AE2 and its required dependencies are installed below. Optional catalogue
    # projects are deliberately excluded from the primary direct-behavior graph.
} elseif ($requestedProjects.Count) {
    foreach ($requestedProject in $requestedProjects) {
        if ($requestedProject -in @($matrixEntry.curseforge.project_id | ForEach-Object { [string]$_ })) {
            Add-CurseForgeProject $requestedProject
        }
    }
} else {
    foreach ($dependency in @($matrixEntry.curseforge | Where-Object { $_ -and ($Latest -or ($_.compatible -ne $false -and $_.compatible_full_profile -ne $false)) })) {
        $null = $curseforgeProjects.Add([string]$dependency.project_id)
    }
}
foreach ($dependency in @($matrixEntry.curseforge | Where-Object { [string]$_.project_id -in $curseforgeProjects })) {
    foreach ($projectId in @($dependency.modrinth_dependencies | Where-Object { $_ })) { Install-Project $projectId }
    $file = if ($NeoEcoPair -and $dependency.neoeco_pair) { $dependency.neoeco_pair }
        elseif ($Latest) { $dependency.latest } else { $dependency.compatible }
    foreach ($projectId in @($file.modrinth_dependencies | Where-Object { $_ })) { Install-Project $projectId }
    foreach ($required in $file.required_files) { Install-CurseForgeFile $required }
    Install-CurseForgeFile $file
}

$loaderVersion = if ($Latest) { Get-LatestMavenVersion $profile.LoaderMetadata $profile.LoaderPrefix } else { $matrixEntry.compatible.loader_version }
if ($Latest) {
    $game = [uri]::EscapeDataString("[`"$($profile.Game)`"]")
    $loader = [uri]::EscapeDataString("[`"$($profile.Loader)`"]")
    $ae2Versions = Invoke-RestMethod -Uri "$api/project/XxWD5pD3/version?game_versions=$game&loaders=$loader"
    $ae2Version = $ae2Versions[0]
} else {
    $ae2Version = Invoke-RestMethod -Uri "$api/version/$($matrixEntry.compatible.ae2_version_id)"
}
if (-not $Latest -and $ae2Version.version_number -ne $matrixEntry.compatible.ae2_version) {
    throw "AE2 version lock mismatch for $Target"
}
foreach ($dependency in @($ae2Version.dependencies | Where-Object dependency_type -eq "required")) {
    Install-Project $dependency.project_id
}
# The packaged runtime gets its own Modrinth JAR, which can precede Maven publication.
$compileAe2 = $ae2Version.version_number
if ($matrixEntry.compatible.ae2_compile_version -and (!$Latest -or $Packaged) -and !$PublishedOnly) {
    $compileAe2 = $matrixEntry.compatible.ae2_compile_version
    Write-Host "compile ae2 $compileAe2"
}
$runtimeArgs = @("-P$($profile.LoaderProperty)=$loaderVersion", "-P$($profile.Ae2Property)=$compileAe2", "-PruntimeRunDirectory=$run")
Write-Host "profile $(if ($Latest) { 'latest' } else { 'compatible' })"
if ($requestedProjects.Count) { Write-Host "focused projects $($requestedProjects -join ', ')" }
if ($BaseOnly) { Write-Host 'base-only dependencies' }
Write-Host "runtime loader $loaderVersion"
Write-Host "runtime ae2 $($ae2Version.version_number)"
if ($Target -eq "1.20.1-fabric") {
    if ($Latest) {
        $game = [uri]::EscapeDataString("[`"$($profile.Game)`"]")
        $loader = [uri]::EscapeDataString("[`"$($profile.Loader)`"]")
        $fabricApiVersions = Invoke-RestMethod -Uri "$api/project/P7dR8mSH/version?game_versions=$game&loaders=$loader"
        $fabricApiVersion = $fabricApiVersions[0]
    } else {
        $fabricApiVersion = Invoke-RestMethod -Uri "$api/version/$($matrixEntry.compatible.fabric_api_version_id)"
    }
    if (-not $Latest -and $fabricApiVersion.version_number -ne $matrixEntry.compatible.fabric_api_version) {
        throw "Fabric API version lock mismatch for $Target"
    }
    $runtimeArgs += "-PruntimeFabricApi1201Version=$($fabricApiVersion.version_number)"
    Write-Host "runtime fabric-api $($fabricApiVersion.version_number)"
}
if ($Target -eq "1.21.1-neoforge") {
    $runtimeArgs += "-PruntimeAe2NeoForge1211Group=org.appliedenergistics"
    $runtimeArgs += "-PruntimeLatestNeoForge1211"
    Write-Host "runtime ae2 group org.appliedenergistics"
}

if ($DriverScenario) {
    if ($Target -notin @("1.20.1-forge", "1.20.1-fabric", "1.21.1-neoforge", "26.1.2-neoforge") -or -not $DriverOutputDirectory -or -not $DriverWorld) {
        throw "Test-driver scenarios require a supported target, an output directory, and a disposable world"
    }
    $runtimeArgs += "-PtestDriverScenario=$DriverScenario"
    $runtimeArgs += "-PtestDriverProfile=$(if ($Latest) { 'latest' } else { 'compatible' })"
    $runtimeArgs += "-PtestDriverOutput=$([IO.Path]::GetFullPath($DriverOutputDirectory))"
    $runtimeArgs += "-PtestDriverWorld=$DriverWorld"
    if ($DriverScenario -in @('no-channel-status','no-target-status','input-blocked-status','locked-status') -and
            'rxYaglEe' -in $requestedProjects) { $runtimeArgs += '-PtestDriverAdvancedStatus=true' }
    if ($Interactive) { $runtimeArgs += "-PtestDriverInteractive=true" }
}

if ($Packaged) {
    Install-File ($ae2Version.files | Where-Object primary | Select-Object -First 1)
    if ($Target -eq '1.20.1-fabric') {
        Install-File ($fabricApiVersion.files | Where-Object primary | Select-Object -First 1)
    }
    [ordered]@{ schema = 1; target = $Target; profile = $(if ($Latest) { 'latest' } else { 'compatible' })
        loader = $loaderVersion; ae2 = $ae2Version.version_number; java = $clientJava
        dependencyMode = $(if ($BaseOnly) { 'base' } else { 'catalogue' })
    } | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $run 'profile.json') -Encoding UTF8
    if ($PublishedOnly) {
        [IO.File]::WriteAllText($manifest, (ConvertTo-Json -InputObject $managed.ToArray()), [Text.UTF8Encoding]::new($false))
        return
    }
}

if ($Target -eq "1.20.1-forge" -and -not $Packaged) {
    foreach ($filename in $managed) {
        Remove-Item -LiteralPath (Join-Path $legacyMods $filename) -Force -ErrorAction SilentlyContinue
    }
}

$previous = if (Test-Path -LiteralPath $manifest) { Get-Content -LiteralPath $manifest -Raw | ConvertFrom-Json } else { @() }
foreach ($filename in $previous) {
    if ($managed -notcontains $filename) {
        Remove-Item -LiteralPath (Join-Path $mods ([IO.Path]::GetFileName($filename))) -Force -ErrorAction SilentlyContinue
    }
}
foreach ($pattern in @("ae2ct-*.jar", "jei-*.jar")) {
    Get-ChildItem -Path (Join-Path $mods $pattern) -File -ErrorAction SilentlyContinue |
        Where-Object Name -NotIn $managed |
        Remove-Item -Force
}

if ($Target -in @("1.20.1-forge", "1.20.1-fabric", "1.21.1-neoforge", "26.1.2-neoforge")) {
    $versions = ConvertFrom-StringData (Get-Content -Raw -LiteralPath (Join-Path $root 'gradle/mod-versions.properties'))
    foreach ($key in @($versions.Keys)) {
        if ($versions["$key.$Target"]) { $versions[$key] = $versions["$key.$Target"] }
    }
    $modVersion = $versions.timeVersion
    if (!$modVersion -or !$versions.coreVersion) { throw 'Missing Time or Core version' }
    $driverName = "ae2-crafting-time-$modVersion-$($profile.Loader)-$($profile.Game)-test-driver.jar"
    $buildTasks = @("$($profile.Module):splitDrivers")
    if ($Packaged) { $buildTasks += "$($profile.Module):splitArtifacts" }
    & (Join-Path $root "gradlew.bat") @buildTasks @runtimeArgs @GradleArgs
    if ($LASTEXITCODE -ne 0) { throw "Test-driver build failed" }
    $driverArtifact = Join-Path $root "build\split-drivers\$Target\$driverName"
    if (-not (Test-Path -LiteralPath $driverArtifact -PathType Leaf)) {
        throw "Missing exact test-driver artifact $driverArtifact"
    }
    Get-ChildItem -LiteralPath $mods -Filter "ae2-crafting-time-*-$($profile.Loader)-$($profile.Game)-test-driver.jar" -File |
        Where-Object Name -ne $driverName | Remove-Item -Force
    Copy-Item -LiteralPath $driverArtifact -Destination (Join-Path $mods $driverName) -Force
    $managed.Add($driverName)
    if ($Packaged) {
        $productionName = "ae2-crafting-time-$modVersion-$($profile.Loader)-$($profile.Game).jar"
        $coreName = "ae2-crafting-core-$($versions.coreVersion)-$($profile.Loader)-$($profile.Game).jar"
        foreach ($name in $coreName, $productionName) {
            Copy-Item -LiteralPath (Join-Path $root "build/split-artifacts/$Target/$name") -Destination $mods -Force
            $managed.Add($name)
            Write-Host "mod $name"
        }
    }
    Write-Host "mod $driverName"
}
[IO.File]::WriteAllText($manifest, ($managed | ConvertTo-Json), [Text.UTF8Encoding]::new($false))
