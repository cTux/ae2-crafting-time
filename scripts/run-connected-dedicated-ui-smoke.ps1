param(
    [Parameter(Mandatory)][ValidateSet('1.20.1-forge','1.20.1-fabric','1.21.1-neoforge','26.1.2-neoforge')][string]$Target,
    [Parameter(Mandatory)][string]$ServerDirectory,
    [Parameter(Mandatory)][string]$PreparedLaunch,
    [Parameter(Mandatory)][string]$BundleDirectory,
    [Parameter(Mandatory)][string]$ReportDirectory,
    [ValidatePattern('^[a-f0-9]{40}$')][string]$HeadSha,
    [string]$Address = '127.0.0.1:25565',
    [string]$JavaHome,
    [ValidateRange(1, 1800)][int]$ServerStartupTimeoutSeconds = 300,
    [switch]$ScheduledJava,
    [string]$InteractiveUser = 'Codex',
    [ValidateSet('cpu-list-total-ttc','recurrent-plan','stored-variant-plan','delayed-resource-icons','appmek-resource-icons','crafting-suspension','core-engine','core-settings','time-engine')][string]$Scenario = 'cpu-list-total-ttc',
    [switch]$ResourceFixtureOnly,
    [switch]$Prewarm,
    [switch]$AcceptMinecraftEula,
    [switch]$PlanOnly,
    [switch]$ObservationMode,
    [ValidateSet('both','server-only','client-only','neither')][string]$InstallationMode = 'both',
    [string]$NativeWorldDirectory,
    [switch]$CoreSeedOnly,
    [string]$CoreSeedWorldDirectory,
    [string]$CoreGraph,
    [ValidateSet('migration-first','migration-repeat','configure-base','configure-contributor','configure-missing','operator','nonoperator','stale','rejected','timeout','no-server')][string]$CoreSettingsCase,
    [string]$CoreSettingsClientConfig,
    [string]$CoreSettingsModMenuJar,
    [ValidateSet('en_us','uk_ua')][string]$CoreSettingsLanguage = 'en_us',
    [switch]$CoreWithTime,
    [switch]$TimeRemovalProof,
    [ValidateRange(60,3600)][int]$ManualTimeoutSeconds = 1200,
    [string]$ClientSessionDirectory,
    [string]$PauseFile,
    [ValidateRange(1,100)][int]$ConnectionOrdinal = 1,
    [switch]$KeepClientAlive
)
$ErrorActionPreference = 'Stop'
$modVersions = ConvertFrom-StringData (Get-Content -Raw -LiteralPath "$PSScriptRoot/../gradle/mod-versions.properties")
foreach ($key in @($modVersions.Keys)) {
    if ($modVersions["$key.$Target"]) { $modVersions[$key] = $modVersions["$key.$Target"] }
}
$timeVersion = $modVersions.timeVersion
$coreVersion = $modVersions.coreVersion
if ($ObservationMode -and ((!$NativeWorldDirectory -and !$CoreSeedOnly) -or $Prewarm -or $ResourceFixtureOnly)) {
    throw 'Observation requires a stopped native world and no scenario-specific fixture mode'
}
$serverInstalled = $InstallationMode -in @('both','server-only')
$clientInstalled = $InstallationMode -in @('both','client-only')
$observationClientRetained = $false
$coreClient = $null
$coreTaskName = $null
$windowOptions = if ($IsLinux) { @{} } else { @{WindowStyle='Hidden'} }
function Stop-RetainedObservationClient {
    if (!$observationClientRetained) { return }
    $sessionRoot = if ($ClientSessionDirectory) { $ClientSessionDirectory } else { Join-Path $report 'client-session' }
    $session = Get-Content -LiteralPath (Join-Path $sessionRoot 'session.json') -Raw | ConvertFrom-Json
    $owned = Get-Process -Id $session.processId -ErrorAction SilentlyContinue
    if ($owned -and $owned.StartTime.ToUniversalTime().Ticks -eq ([datetime]$session.processStartedAt).ToUniversalTime().Ticks -and
        $owned.Path -ieq $session.executable) {
        $owned.Kill(); $owned.WaitForExit(); $owned.Dispose()
    }
}
. (Join-Path $PSScriptRoot 'resource-fixture-contract.ps1')
. (Join-Path $PSScriptRoot 'ui-smoke-dependency-identity.ps1')
. (Join-Path $PSScriptRoot 'dedicated-source-contract.ps1')
. (Join-Path $PSScriptRoot 'ui-smoke-scheduled-java.ps1')
function Assert-CoreNotPaused {
    if ($coreScenario -and $PauseFile -and (Test-Path -LiteralPath $PauseFile)) {
        throw "Core smoke paused by $PauseFile"
    }
}
if (!$PlanOnly -and !$AcceptMinecraftEula) { throw 'Connected execution requires explicit -AcceptMinecraftEula consent' }
$resourceScenario = $Scenario -in @('delayed-resource-icons','appmek-resource-icons')
$timeScenario = $Scenario -eq 'time-engine'
$coreScenario = $Scenario -in @('core-engine','core-settings','time-engine')
$settingsScenario = $Scenario -eq 'core-settings'
$artifactPattern = if ($coreScenario) { 'ae2-crafting-core-*.jar' } else { 'ae2-crafting-time-*.jar' }
if ($coreScenario -and !$ObservationMode) { throw 'Core engine uses the marked native-world observation path' }
if ($timeScenario -and ($CoreGraph -or $CoreWithTime -or $CoreSeedOnly -or $InstallationMode -ne 'both')) {
    throw 'Time engine requires the exact native Core + Time graph on both sides'
}
if ($TimeRemovalProof -and ($Scenario -cne 'core-engine' -or !$ObservationMode -or
        $CoreGraph -or $CoreWithTime -or $CoreSeedOnly)) {
    throw 'Time removal proof requires the marked native Core-only engine path'
}
if ($settingsScenario -and (!$CoreSettingsCase -or $CoreGraph -or $CoreWithTime -or $CoreSeedOnly)) {
    throw 'Core settings requires an exact case and the sealed Core-only graph'
}
if (!$settingsScenario -and ($CoreSettingsCase -or $CoreSettingsClientConfig -or $CoreSettingsModMenuJar -or
        $CoreSettingsLanguage -ne 'en_us')) { throw 'Core settings inputs require core-settings' }
if ($CoreSettingsModMenuJar -and $Target -cne '1.20.1-fabric') {
    throw 'Optional Mod Menu is supported only by the Fabric settings case'
}
if ($CoreSettingsModMenuJar) {
    if (!(Test-Path -LiteralPath $CoreSettingsModMenuJar -PathType Leaf) -or
        [IO.Path]::GetFileName($CoreSettingsModMenuJar) -cnotmatch '^modmenu-7\.2\.2.*\.jar$' -or
        (Get-FileHash -LiteralPath $CoreSettingsModMenuJar -Algorithm SHA256).Hash -cne
            'A041B0F0305FFA5EB90120AA23768E1CFBB27583904B1751E3783C0F69382F1A') {
        throw 'Fabric settings Mod Menu must be the reviewed 7.2.2 artifact'
    }
}
if ($CoreSettingsClientConfig) {
    if (!(Test-Path -LiteralPath $CoreSettingsClientConfig -PathType Container) -or
        @(Get-ChildItem -LiteralPath $CoreSettingsClientConfig -Force -Recurse -Attributes ReparsePoint).Count -or
        @(Get-ChildItem -LiteralPath $CoreSettingsClientConfig -Force -Recurse | Where-Object {
            $_.PSIsContainer -or $_.Name -cnotmatch '^ae2crafting(?:core|time|coredriver)-client\.toml(?:\.m5-migrated|\.m5-original-[a-f0-9]{64}\.bak)?$'
        }).Count) {
        throw 'Core settings client config copy contains unreviewed files'
    }
}
if ($settingsScenario -and $CoreSettingsCase -in @('migration-first','migration-repeat') -and
        (!$CoreSettingsClientConfig -or !(Test-Path -LiteralPath (Join-Path $CoreSettingsClientConfig 'ae2craftingtime-client.toml') -PathType Leaf))) {
    throw 'Core settings migration requires a copied legacy client settings file'
}
if ($settingsScenario -and $CoreSettingsCase -eq 'configure-missing' -and
        (!$CoreSettingsClientConfig -or !(Test-Path -LiteralPath (Join-Path $CoreSettingsClientConfig 'ae2craftingcoredriver-client.toml') -PathType Leaf))) {
    throw 'Missing-contributor case requires the retained contributor settings file'
}
if ($CoreSeedOnly -and (!$coreScenario -or !$ObservationMode -or $InstallationMode -ne 'neither' -or
        !$CoreSeedWorldDirectory -or $NativeWorldDirectory)) {
    throw 'Core seed requires core-engine observation, neither installation, and a fresh output world'
}
if ($coreScenario -and !$CoreSeedOnly -and $InstallationMode -ne 'both') {
    throw 'Core native driver requires Core on both server and client'
}
if ($CoreGraph -and (!$coreScenario -or $CoreSeedOnly -or $CoreGraph -cnotmatch '^[a-z0-9]+$')) {
    throw 'CoreGraph requires a non-seed Core engine observation and a selected graph name'
}
if ($CoreWithTime -and (!$CoreGraph -or $Target -cne '1.20.1-forge' -or
        $CoreGraph -notin @('external9','external10'))) {
    throw 'CoreWithTime is limited to the reviewed Forge NeoEco external caller graphs'
}
if ($Scenario -eq 'crafting-suspension' -and ($Target -ne '1.20.1-forge' -or $HeadSha -cnotmatch '^[a-f0-9]{40}$' -or
        $ObservationMode -or $ResourceFixtureOnly -or $Prewarm)) {
    throw 'Crafting suspension connected proof requires Forge 1.20.1, exact head and normal two-client execution'
}
if ($Prewarm -and (!$resourceScenario -or $HeadSha -cnotmatch '^[a-f0-9]{40}$')) {
    throw 'Prewarm requires resource fixture mode and the complete tested head'
}
function Get-ResourceFixtureScreenshots([string[]]$FixtureCases, [bool]$Production = $false) {
    $values = foreach ($fixtureCase in $FixtureCases) {
        $prefix = $fixtureCase.ToLowerInvariant().Replace('_','-')
        $checkpoints = @('held') + $(if ($Production -and $fixtureCase -ceq 'WATER') { @('resource-reloaded','chunk-reloaded') }) +
            @('rejoined') + $(if ($fixtureCase.EndsWith('OVERLAP')) { @('winner-promoted') } else { @() }) +
            @('completed','cancel-held') +
            $(if ($Production -and $fixtureCase.EndsWith('OVERLAP')) { @('provider-removed') }) + @('cancelled')
        foreach ($checkpoint in $checkpoints) { "$prefix-$checkpoint.png" }
    }
    $values += $FixtureCases[-1].ToLowerInvariant().Replace('_','-') + '-cleanup.png'
    return @($values)
}
if ($ResourceFixtureOnly -and !$resourceScenario) {
    throw 'ResourceFixtureOnly requires a resource fixture scenario'
}
if ($Scenario -eq 'appmek-resource-icons' -and $Target -notin @('1.20.1-forge','1.21.1-neoforge')) {
    throw 'AppMek resource fixtures are supported only on Forge 1.20.1 and NeoForge 1.21.1'
}
$sourceServer = [IO.Path]::GetFullPath($ServerDirectory)
$bundle = [IO.Path]::GetFullPath($BundleDirectory)
$dependencyIdentity = if ($resourceScenario -and !$ResourceFixtureOnly -and !$PlanOnly) {
    Get-UiSmokeDependencyIdentity $bundle
}
$prepared = [IO.Path]::GetFullPath($PreparedLaunch)
$report = [IO.Path]::GetFullPath($ReportDirectory)
if ($CoreSeedOnly) {
    $seedOutput = [IO.Path]::GetFullPath($CoreSeedWorldDirectory)
    if ((Test-Path -LiteralPath $seedOutput) -or
            $seedOutput.StartsWith($sourceServer.TrimEnd('\','/') + [IO.Path]::DirectorySeparatorChar, $(if ($IsLinux) { [StringComparison]::Ordinal } else { [StringComparison]::OrdinalIgnoreCase })) -or
            $seedOutput.StartsWith($report.TrimEnd('\','/') + [IO.Path]::DirectorySeparatorChar, $(if ($IsLinux) { [StringComparison]::Ordinal } else { [StringComparison]::OrdinalIgnoreCase }))) {
        throw 'Core seed output must be a fresh path outside the prepared server and report'
    }
}
if ($Address -notmatch '^(?<host>[^:]+):(?<port>\d+)$' -or [int]$Matches.port -lt 1 -or [int]$Matches.port -gt 65535) {
    throw 'Dedicated address must be host:port with a valid TCP port'
}
$serverHost = $Matches.host; $serverPort = [int]$Matches.port
if ($ObservationMode -and $serverPort -ge 65535) { throw 'Observation requires a free adjacent RCON port' }
if ($serverHost -notin @('127.0.0.1', 'localhost')) { throw 'Disposable dedicated smoke requires a loopback address' }
if (Test-Path -LiteralPath $report) { throw 'Connected smoke requires a new report directory to preserve prior evidence' }
if ($report.StartsWith($sourceServer.TrimEnd('\','/') + [IO.Path]::DirectorySeparatorChar, $(if ($IsLinux) { [StringComparison]::Ordinal } else { [StringComparison]::OrdinalIgnoreCase }))) {
    throw 'The report must be outside the prepared source server'
}
if (!(Test-Path -LiteralPath $sourceServer -PathType Container)) { throw "Missing prepared dedicated server $sourceServer" }
if ((Get-Item -LiteralPath $sourceServer).Attributes -band [IO.FileAttributes]::ReparsePoint -or
        @(Get-ChildItem -LiteralPath $sourceServer -Recurse -Force -Attributes ReparsePoint).Count) {
    throw 'Prepared dedicated server must not contain filesystem links'
}
if (!(Test-Path -LiteralPath $prepared -PathType Leaf)) { throw "Missing prepared client launch $prepared" }
$markerPath = Join-Path $sourceServer '.ae2-crafting-time-dedicated-fixture.json'
if (!(Test-Path -LiteralPath $markerPath -PathType Leaf)) { throw 'Prepared server is not marked as an AE2 Crafting Time source fixture' }
$marker = Get-Content -LiteralPath $markerPath -Raw | ConvertFrom-Json
$provisionedSource = $null -ne $marker.provisioning
if ($provisionedSource) { Assert-DedicatedSeal $sourceServer | Out-Null }
if ($marker.schema -ne 2 -or $marker.sourceFixtureId -ne 'ae2-crafting-time' -or
        $marker.role -ne 'source' -or $marker.target -ne $Target) {
    throw 'Prepared server marker does not match the requested source fixture and target'
}
$profilePath = Join-Path $bundle 'profile.json'
if (!(Test-Path -LiteralPath $profilePath -PathType Leaf)) { throw 'Connected bundle has no profile.json' }
$allArtifacts = @(Get-ChildItem -LiteralPath (Join-Path $bundle 'mods') -File -Filter $artifactPattern)
$splitTimeSupport = @()
if (!$coreScenario) {
    $support = @(Get-ChildItem -LiteralPath (Join-Path $bundle 'mods') -File -Filter 'ae2-crafting-core-*.jar')
    if ($support.Count) {
        $suffix = "$($Target.Split('-')[-1])-$($Target.Substring(0,$Target.LastIndexOf('-')))"
        if ($support.Count -ne 1 -or $support[0].Name -cne "ae2-crafting-core-$coreVersion-$suffix.jar" -or
                @($allArtifacts | Where-Object { $_.Name -cnotlike "ae2-crafting-time-$timeVersion-*" }).Count) {
            throw 'Split Time UI graph requires current Core and Time production/driver artifacts'
        }
        $splitTimeSupport = @([ordered]@{path=$support[0].FullName;name=$support[0].Name;
            sha256=(Get-FileHash -LiteralPath $support[0].FullName -Algorithm SHA256).Hash})
    }
}
$coreConsumers = @()
if ($coreScenario) {
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $consumerSpecs = [ordered]@{time='ae2-crafting-time-';guide='ae2-crafting-guide-';
        monitor='ae2-crafting-issues-monitor-';debug='ae2-crafting-debug-'}
    $allSplit = @(Get-ChildItem -LiteralPath (Join-Path $bundle 'mods') -File -Filter 'ae2-crafting-*.jar' |
        Where-Object { $_.Name -notlike 'ae2-crafting-core-*.jar' -and
            ($_.BaseName -notmatch '-test-driver$' -or !$timeScenario) })
    foreach ($entry in $consumerSpecs.GetEnumerator()) {
        $consumerJars = @($allSplit | Where-Object { $_.Name.StartsWith($entry.Value, [StringComparison]::Ordinal) })
        if ($consumerJars.Count -gt 1) { throw "Duplicate Core consumer $($entry.Key)" }
        if (!$consumerJars.Count) { continue }
        $consumerVersion = $modVersions["$($entry.Key)Version"]
        $consumerTarget = $Target.Split('-')
        $expectedName = "$($entry.Value)$consumerVersion-$($consumerTarget[1])-$($consumerTarget[0]).jar"
        if ($consumerJars[0].Name -cne $expectedName) { throw "Wrong split consumer version/target: $($consumerJars[0].Name)" }
        $jar = [IO.Compression.ZipFile]::OpenRead($consumerJars[0].FullName)
        try {
            $names = @($jar.Entries | Where-Object { !$_.FullName.EndsWith('/') } | ForEach-Object FullName)
            $expectedClass = "com/ctux/split/$($entry.Key)/Bootstrap.class"
            $metadata = if ($Target -like '*-fabric') { 'fabric.mod.json' }
                elseif ($Target -like '*-forge' -and $Target -notlike '*-neoforge') { 'META-INF/mods.toml' }
                else { 'META-INF/neoforge.mods.toml' }
            if ($consumerJars[0].BaseName.EndsWith('-test-driver') -or $expectedClass -notin $names -or
                    $metadata -notin $names -or (!$timeScenario -and @($names | Where-Object {
                        $_ -like 'com/ctux/ae2craftingtime/*' -or
                        ($_.EndsWith('.class') -and $_ -ne $expectedClass)
                    }).Count)) {
                throw "Core consumer is not a bootstrap-only split artifact: $($consumerJars[0].Name)"
            }
            if ($timeScenario -and $entry.Key -eq 'time' -and
                    ('ae2craftingtime-split.mixins.json' -notin $names -or
                    'com/ctux/split/time/internal/mc1201/StatsRequestHandler.class' -notin $names -or
                    'com/ctux/split/time/internal/mc1201/DelayedNotificationServer.class' -notin $names)) {
                throw 'Time consumer lacks its presentation or notification implementation'
            }
            $reader = [IO.StreamReader]::new($jar.GetEntry($metadata).Open())
            try { $metaText = $reader.ReadToEnd() } finally { $reader.Dispose() }
            if ($metaText -notmatch 'ae2craftingcore') { throw "Core consumer lacks a Core dependency: $($consumerJars[0].Name)" }
            if ($timeScenario -and $entry.Key -eq 'time') {
                if ($Target -like '*-fabric') {
                    $timeInfo = $metaText | ConvertFrom-Json
                    if ($timeInfo.id -cne 'ae2craftingtime' -or
                            $timeInfo.depends.ae2craftingcore -cne '>=1.0.0 <2') {
                        throw 'Time production metadata does not bind the split Core graph'
                    }
                } elseif ($metaText -cnotmatch 'modId="ae2craftingtime"' -or
                        $metaText -cnotmatch '(?m)^modId="ae2craftingcore"\r?\n(?:mandatory=true|type="REQUIRED")\r?\nversionRange="\[1\.0\.0,2\)"') {
                    throw 'Time production metadata does not bind the split Core graph'
                }
            }
            $coreConsumers += [ordered]@{name=$consumerJars[0].Name;sha256=(Get-FileHash -LiteralPath $consumerJars[0].FullName -Algorithm SHA256).Hash}
        } finally { $jar.Dispose() }
    }
    $expectedConsumerCount = if ($CoreGraph) { $(if($CoreWithTime){1}else{0}) } else { $null }
    if (($settingsScenario -and $coreConsumers.Count -ne 0) -or
            ($timeScenario -and ($coreConsumers.Count -ne 1 -or
                $coreConsumers[0].name -cnotlike "ae2-crafting-time-$timeVersion-*.jar")) -or
            ($CoreGraph -and ($coreConsumers.Count -ne $expectedConsumerCount -or
            ($CoreWithTime -and $coreConsumers[0].name -notlike 'ae2-crafting-time-*.jar'))) -or
            (!$CoreGraph -and !$settingsScenario -and !$timeScenario -and $coreConsumers.Count -notin @(0,4)) -or
            $allSplit.Count -ne $coreConsumers.Count) {
        throw 'Core bundle has an unexpected split consumer set'
    }
    if ($CoreSeedOnly -and $coreConsumers.Count) { throw 'Core seed must not load split consumers' }
    if ($TimeRemovalProof -and $coreConsumers.Count) {
        throw 'Time removal proof must load Core without any split consumer'
    }
}
$drivers = @($allArtifacts | Where-Object BaseName -Match '-test-driver$')
$production = @($allArtifacts | Where-Object BaseName -NotMatch '-test-driver$')
if ($drivers.Count -ne 1 -or $production.Count -ne 1) {
    throw 'Connected dedicated smoke requires exactly one production and one test-driver artifact'
}
$artifacts = @($production[0], $drivers[0]) | ForEach-Object {
    [ordered]@{ path=$_.FullName; name=$_.Name; sha256=(Get-FileHash -LiteralPath $_.FullName -Algorithm SHA256).Hash }
}
if ($timeScenario) {
    $timeProductionName = $coreConsumers[0].name
    $timeDriverName = $timeProductionName.Replace('.jar', '-test-driver.jar')
    $timeDriver = Join-Path $bundle "mods/$timeDriverName"
    if (!(Test-Path -LiteralPath $timeDriver -PathType Leaf)) {
        throw 'Time engine requires the matching split Time test driver'
    }
    $expectedTimeArtifacts = @($production[0].Name, $drivers[0].Name, $timeProductionName, $timeDriverName)
    $actualTimeArtifacts = @(Get-ChildItem -LiteralPath (Join-Path $bundle 'mods') -File -Filter 'ae2-crafting-*.jar')
    if ($actualTimeArtifacts.Count -ne 4 -or @($actualTimeArtifacts | Where-Object {
            $_.Name -cnotin $expectedTimeArtifacts }).Count) {
        throw 'Time engine requires exactly Core, Time, and their two drivers'
    }
    $timeDriverJar = [IO.Compression.ZipFile]::OpenRead($timeDriver)
    try {
        $timeDriverEntries = @($timeDriverJar.Entries | ForEach-Object FullName)
        if ('com/ctux/ae2craftingtime/testdriver/TestDriverMod.class' -notin $timeDriverEntries -or
                'com/ctux/ae2craftingtime/testdriver/CraftPlanScenario.class' -notin $timeDriverEntries) {
            throw 'Time test driver does not contain the real UI scenario classes'
        }
        $driverMetadataPath = if ($Target -like '*-fabric') { 'fabric.mod.json' }
            elseif ($Target -eq '1.20.1-forge') { 'META-INF/mods.toml' }
            else { 'META-INF/neoforge.mods.toml' }
        $driverMetadataEntry = $timeDriverJar.GetEntry($driverMetadataPath)
        if (!$driverMetadataEntry) { throw 'Time test driver lacks loader metadata' }
        $driverReader = [IO.StreamReader]::new($driverMetadataEntry.Open())
        try { $driverMetadata = $driverReader.ReadToEnd() } finally { $driverReader.Dispose() }
        if ($Target -like '*-fabric') {
            $driverInfo = $driverMetadata | ConvertFrom-Json
            if ($driverInfo.id -cne 'ae2craftingtime_test_driver' -or
                    $driverInfo.depends.ae2craftingtime -cne $timeVersion -or
                    $driverInfo.depends.ae2craftingcore -cne '>=1.0.0 <2') {
                throw 'Time test driver metadata does not bind the split Time/Core graph'
            }
        } elseif ($driverMetadata -cnotmatch 'modId="ae2craftingtime_test_driver"' -or
                $driverMetadata -cnotmatch ('(?m)^modId="ae2craftingtime"\r?\n(?:mandatory=true|type="REQUIRED")\r?\nversionRange="\[' + [regex]::Escape($timeVersion) + '\]"') -or
                $driverMetadata -cnotmatch '(?m)^modId="ae2craftingcore"\r?\n(?:mandatory=true|type="REQUIRED")\r?\nversionRange="\[1\.0\.0,2\)"') {
            throw 'Time test driver metadata does not bind the split Time/Core graph'
        }
    } finally { $timeDriverJar.Dispose() }
    $artifacts += [ordered]@{path=$timeDriver;name=$timeDriverName;
        sha256=(Get-FileHash -LiteralPath $timeDriver -Algorithm SHA256).Hash}
}
if (@($artifacts | Where-Object { !$_.sha256 -or $_.sha256.Length -ne 64 }).Count) {
    throw 'Connected dedicated artifact validation did not produce SHA-256 identities'
}
$profile = Get-Content -LiteralPath $profilePath -Raw | ConvertFrom-Json
$coreGraphIdentity = if ($CoreGraph) { Get-DedicatedGraph $Target $bundle $prepared } else { $null }
if ($CoreGraph -and $coreGraphIdentity.graph -cne "m4-$CoreGraph") {
    throw 'Selected Core graph disagrees with the sealed bundle inventory'
}
$expectedJava = if ($Target -like '1.20.1-*') { 17 } elseif ($Target -eq '1.21.1-neoforge') { 21 } else { 25 }
$targetParts = $Target.Split('-')
if ($profile.target -ne $Target -or $profile.java -ne $expectedJava -or !$profile.loader) {
    throw 'Connected bundle target, Java, and loader must match the requested target'
}
if ($production[0].Name -notlike "*-$($targetParts[1])-$($targetParts[0]).jar" -or
        $drivers[0].BaseName -ne ($production[0].BaseName + '-test-driver')) {
    throw 'Production and driver filenames must identify the same version and target'
}
$preparedProfile = Get-Content -LiteralPath $prepared -Raw | ConvertFrom-Json
if ($settingsScenario) {
    $usernameAt = [Array]::IndexOf([string[]]@($preparedProfile.arguments), '--username')
    if ($usernameAt -lt 0 -or $usernameAt + 1 -ge $preparedProfile.arguments.Count -or
        [string]$preparedProfile.arguments[$usernameAt + 1] -cnotmatch '^[A-Za-z0-9_]{3,16}$') {
        throw 'Core settings requires one bounded offline client username'
    }
    $coreSettingsUsername = [string]$preparedProfile.arguments[$usernameAt + 1]
}
if ($Prewarm) {
    $prewarmGraph = Get-DedicatedGraph $Target $bundle $prepared
    if ($prewarmGraph.headSha -cne $HeadSha) { throw 'Prewarm bundle does not identify the tested head' }
    $adapters = Read-DedicatedJson (Join-Path $bundle 'expected-adapters.json') 64KB
    if ($Scenario -eq 'delayed-resource-icons' -and @($adapters.PSObject.Properties).Count -ne 0) {
        throw 'Native prewarm requires the empty base adapter contract'
    }
    if ($Scenario -eq 'appmek-resource-icons' -and (@($adapters.PSObject.Properties).Count -ne 0 -or $prewarmGraph.graph -cne 'appmek')) {
        throw 'Chemical prewarm requires the focused AppMek shared-hooks graph and its empty adapter contract'
    }
    if ($Scenario -eq 'delayed-resource-icons' -and $prewarmGraph.graph -cne 'native') {
        throw 'Native prewarm requires the native dependency graph'
    }
}
if ($preparedProfile.target -ne $Target -or $preparedProfile.java -ne $expectedJava) {
    throw 'Prepared client target and Java must match the connected server'
}
$loaderVersion = $profile.loader -replace ('^' + [regex]::Escape($targetParts[0]) + '-'), ''
$loader = if ($Target -eq '1.20.1-forge') { "net/minecraftforge/forge/1.20.1-$loaderVersion" }
    elseif ($Target -like '*-neoforge') { "net/neoforged/neoforge/$($profile.loader)" }
    else { $null }
$launcherRelative = if ($Target -eq '1.20.1-fabric') { 'fabric-server-launch.jar' }
    else { "libraries/$loader/$(if ($IsLinux) { 'unix_args.txt' } else { 'win_args.txt' })" }
$launcher = Join-Path $sourceServer $launcherRelative
if (!(Test-Path -LiteralPath $launcher -PathType Leaf)) { throw "Prepared server launcher is missing: $launcher" }
$sourceArtifacts = @(Get-ChildItem -LiteralPath (Join-Path $sourceServer 'mods') -File -Filter 'ae2-crafting-*.jar' -ErrorAction SilentlyContinue)
if ($sourceArtifacts.Count) { throw 'Prepared source fixture must not contain AE2 Crafting Time artifacts' }
$sourceDependencies = @(Get-ChildItem -LiteralPath (Join-Path $sourceServer 'mods') -File -Filter '*.jar' | Sort-Object Name | ForEach-Object {
    [ordered]@{name=$_.Name;sha256=(Get-FileHash -LiteralPath $_.FullName -Algorithm SHA256).Hash}
})
$bundleDependencies = @(Get-ChildItem -LiteralPath (Join-Path $bundle 'mods') -File -Filter '*.jar' | Where-Object {
    $_.Name -notlike 'ae2-crafting-core-*.jar' -and
        (!$timeScenario -or $_.Name -cne $timeDriverName) -and
        (!$coreScenario -and $_.Name -notlike 'ae2-crafting-time-*.jar' -or
            $coreScenario -and $_.Name -notin @($coreConsumers | ForEach-Object name))
} | Sort-Object Name | ForEach-Object {
    [ordered]@{name=$_.Name;sha256=(Get-FileHash -LiteralPath $_.FullName -Algorithm SHA256).Hash}
})
$sourceDependencyKeys = @($sourceDependencies | ForEach-Object { "$($_.name)|$($_.sha256)" })
$bundleDependencyKeys = @($bundleDependencies | ForEach-Object { "$($_.name)|$($_.sha256)" })
$markerDependencyKeys = @($marker.dependencies | Sort-Object name | ForEach-Object { "$($_.name)|$($_.sha256)" })
if ($marker.javaMajor -ne $expectedJava -or $marker.loader -ne $profile.loader -or
        $marker.launcher.path -ne $launcherRelative.Replace('\\', '/') -or
        $marker.launcher.sha256 -ne (Get-FileHash -LiteralPath $launcher -Algorithm SHA256).Hash -or
        @(Compare-Object $sourceDependencyKeys $bundleDependencyKeys -SyncWindow 0).Count -or
        @(Compare-Object $sourceDependencyKeys $markerDependencyKeys -SyncWindow 0).Count) {
    throw 'Prepared source loader, Java, launcher, or dependency identity does not match its marker and connected bundle'
}
if (!$JavaHome) { $JavaHome = & (Join-Path $PSScriptRoot 'get-java-home.ps1') -Major $profile.java }
$java = Join-Path ([IO.Path]::GetFullPath($JavaHome)) $(if ($IsLinux) { 'bin/java' } else { 'bin/java.exe' })
if (!(Test-Path -LiteralPath $java -PathType Leaf)) { throw "Java executable is missing: $java" }
$campaignId = [guid]::NewGuid().ToString('N')
$connectionEpoch = [guid]::NewGuid().ToString('N')
$connectionFixture = [guid]::NewGuid().ToString('N')
function Assert-ConnectedCopyLengths([string]$Source, [string]$Destination) {
    if ($IsLinux) { return }
    foreach ($entry in @(Get-Item -LiteralPath $Source) + @(Get-ChildItem -LiteralPath $Source -Recurse -Force)) {
        $relative = $entry.FullName.Substring($Source.TrimEnd('\').Length).TrimStart('\')
        $path = if ($relative) { Join-Path $Destination $relative } else { $Destination }
        $limit = if ($entry.PSIsContainer) { 248 } else { 260 }
        if ($path.Length -ge $limit) { throw "Temporary server path exceeds the Windows PowerShell 5.1 limit: $path" }
    }
}

# All inputs are validated before the disposable copy is created or mutated.
New-Item -ItemType Directory -Path $report -Force | Out-Null
$runtimeRoot = Join-Path $report 'runtime'
$archiveServer = Join-Path $runtimeRoot "server-$Target"
$workspace = Join-Path ([IO.Path]::GetTempPath()) "ae2ct-$campaignId"
$ownerPath = Join-Path $workspace 'ownership.json'
$server = Join-Path $workspace "server-$Target"
$resolvedRuntime = [IO.Path]::GetFullPath($runtimeRoot)
$resolvedServer = [IO.Path]::GetFullPath($server)
$serverProcess = $null
$coreClientIdentity = $null
$workspaceAllocated = $false
$runFailure = $null
$shutdownFailure = $null
$archiveFailure = $null
try {
Assert-DedicatedRoots @($workspace) @($sourceServer,$bundle,$report) | Out-Null
if (Test-Path -LiteralPath $workspace) { throw "Temporary server workspace already exists: $workspace" }
Assert-ConnectedCopyLengths $sourceServer $resolvedServer
foreach ($relative in @('ownership.json',"server-$Target/eula.txt","server-$Target/server.properties",
        "server-$Target/logs/latest.log","server-$Target/ae2ct-cpu-list-connected/level.dat") +
        @(@($artifacts) + @($splitTimeSupport) | ForEach-Object { "server-$Target/mods/$($_.name)" })) {
    if ((Join-Path $workspace $relative).Length -ge 260) {
        throw "Temporary server path exceeds the Windows PowerShell 5.1 limit: $relative"
    }
}
foreach ($relative in @("server-$Target/mods","server-$Target/logs","server-$Target/ae2ct-cpu-list-connected")) {
    if ((Join-Path $workspace $relative).Length -ge 248) {
        throw "Temporary server directory exceeds the Windows PowerShell 5.1 limit: $relative"
    }
}
New-Item -ItemType Directory -Path $workspace | Out-Null
$workspaceAllocated = $true
[ordered]@{schema=1;campaignId=$campaignId;report=$report;server=$resolvedServer} |
    ConvertTo-Json | Set-Content -LiteralPath $ownerPath -Encoding UTF8
Assert-DedicatedPath $workspace -Tree | Out-Null
Copy-Item -LiteralPath $sourceServer -Destination $resolvedServer -Recurse
if ($provisionedSource) {
    Assert-DedicatedSeal $resolvedServer | Out-Null
    Assert-DedicatedSeal $sourceServer | Out-Null
}
# A read-only VMware source share projects that attribute onto copied files.
# The copy is report-owned and must be writable; the validated source stays untouched.
foreach ($entry in @(Get-Item -LiteralPath $resolvedServer) + @(Get-ChildItem -LiteralPath $resolvedServer -Recurse -Force)) {
    if ($entry.Attributes -band [IO.FileAttributes]::ReadOnly) {
        $entry.Attributes = $entry.Attributes -bxor [IO.FileAttributes]::ReadOnly
    }
}
$copyMarker = [ordered]@{ schema=2; sourceFixtureId='ae2-crafting-time'; role='disposable'; target=$Target
    source=[IO.Path]::GetFullPath($sourceServer); createdAt=[DateTime]::UtcNow.ToString('o') }
$copyMarker | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $resolvedServer '.ae2-crafting-time-dedicated-fixture.json') -Encoding UTF8
$validatedCopy = Get-Content -LiteralPath (Join-Path $resolvedServer '.ae2-crafting-time-dedicated-fixture.json') -Raw | ConvertFrom-Json
if ($validatedCopy.role -ne 'disposable' -or $validatedCopy.source -ne $sourceServer -or $resolvedServer -eq $sourceServer) {
    throw 'Connected runner refused an unmarked or in-place dedicated server'
}
$worldName = if ($CoreSeedOnly) { 'ae2ct-core-seed' } else { 'ae2ct-cpu-list-connected' }
$copiedWorld = [IO.Path]::GetFullPath((Join-Path $resolvedServer $worldName))
if (!$copiedWorld.StartsWith($resolvedServer.TrimEnd('\','/') + [IO.Path]::DirectorySeparatorChar, $(if ($IsLinux) { [StringComparison]::Ordinal } else { [StringComparison]::OrdinalIgnoreCase }))) {
    throw 'Disposable world path escapes its server directory'
}
if (Test-Path -LiteralPath $copiedWorld) { Remove-Item -LiteralPath $copiedWorld -Recurse -Force }
if ($ObservationMode -and !$CoreSeedOnly) {
    $nativeWorld = [IO.Path]::GetFullPath($NativeWorldDirectory)
    $nativeMarkerPath = Join-Path $nativeWorld '.ae2-crafting-time-native-world.json'
    if (!(Test-Path -LiteralPath $nativeWorld -PathType Container) -or
        !(Test-Path -LiteralPath (Join-Path $nativeWorld 'level.dat') -PathType Leaf) -or
        !(Test-Path -LiteralPath $nativeMarkerPath -PathType Leaf) -or
        $nativeWorld.StartsWith($resolvedServer.TrimEnd('\','/') + [IO.Path]::DirectorySeparatorChar, $(if ($IsLinux) { [StringComparison]::Ordinal } else { [StringComparison]::OrdinalIgnoreCase }))) {
        throw 'Observation requires a marked stopped native world outside the disposable server'
    }
    $nativeMarker = Get-Content -LiteralPath $nativeMarkerPath -Raw | ConvertFrom-Json
    if ($nativeMarker.target -cne $Target -or $nativeMarker.stopped -ne $true -or
        $nativeMarker.driverRegistryClean -ne $true -or
        $nativeMarker.levelDatSha256 -ine (Get-FileHash -LiteralPath (Join-Path $nativeWorld 'level.dat') -Algorithm SHA256).Hash) {
        throw 'Native world identity or reviewed registry-clean attestation failed'
    }
    if ($coreScenario) {
        $coreMarkerPath = Join-Path $nativeWorld '.ae2-crafting-core-fixture.json'
        if (!(Test-Path -LiteralPath $coreMarkerPath -PathType Leaf)) { throw 'Core observation needs its disposable native-grid fixture marker' }
        $coreMarker = Get-Content -LiteralPath $coreMarkerPath -Raw | ConvertFrom-Json
        if ($coreMarker.sourceFixtureId -cne 'ae2-crafting-core' -or !$coreMarker.disposableWorldId -or
            $coreMarker.outputId -cne 'minecraft:smooth_stone') { throw 'Core fixture marker is invalid' }
        if ($settingsScenario) {
            $expectedSettingsStage = if ($CoreSettingsCase -ceq 'migration-first') { 'first' }
                elseif ($CoreSettingsCase -ceq 'migration-repeat') { 'second' } else { 'single' }
            if ($coreMarker.mode -cne 'settings' -or $coreMarker.settingsCase -cne $CoreSettingsCase -or
                    $coreMarker.settingsStage -cne $expectedSettingsStage -or $coreMarker.integrationGraph -or
                    $coreMarker.integrationCase) {
                throw 'Core settings marker case or stage does not match the selected observation'
            }
        }
        if (!$settingsScenario -and $coreMarker.mode -ceq 'settings') {
            throw 'Core settings fixture requires core-settings scenario'
        }
        if ($CoreGraph -and ($coreMarker.mode -cne 'integration' -or
                $coreMarker.integrationGraph -cne "m4-$CoreGraph" -or
                $coreMarker.integrationCase -cnotmatch '^[a-z0-9]+(?:-[a-z0-9]+)*$')) {
            throw 'Core fixture marker case does not match the selected M4 graph'
        }
        if ($CoreGraph) {
            $cases = Get-Content -LiteralPath (Join-Path $PSScriptRoot 'core-integration-cases.json') -Raw | ConvertFrom-Json
            $targetCases = $cases.targets.PSObject.Properties[$Target]
            $groupCases = if ($targetCases) { $targetCases.Value.PSObject.Properties[$CoreGraph] } else { $null }
            if ($cases.schema -ne 1 -or !$groupCases -or $coreMarker.integrationCase -cnotin @($groupCases.Value)) {
                throw 'Core integration case is not reviewed for this target and graph'
            }
            $stage = [string]$coreMarker.integrationStage
            if ($stage -and $stage -cnotin @('hold','resume')) {
                throw 'Core integration recovery stage is not reviewed'
            }
            $targetRecovery = $cases.recoveryCases.PSObject.Properties[$Target]
            $groupRecovery = if ($targetRecovery) { $targetRecovery.Value.PSObject.Properties[$CoreGraph] } else { $null }
            if ($stage -and (!$groupRecovery -or $coreMarker.integrationCase -cnotin @($groupRecovery.Value))) {
                throw 'Core integration recovery case is not reviewed for this target and graph'
            }
            if (($stage -cne 'resume' -and ($coreMarker.expectedJobId -or $null -ne $coreMarker.expectedAddonSamples)) -or
                    ($stage -ceq 'resume' -and ($coreMarker.expectedJobId -cnotmatch
                        '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$' -or
                        $null -eq $coreMarker.expectedAddonSamples -or $coreMarker.expectedAddonSamples -lt 0))) {
                throw 'Core recovery marker has invalid native job or sample expectation'
            }
        }
        if (!$CoreGraph -and $coreMarker.mode -eq 'integration') {
            throw 'Core integration fixture requires an explicit CoreGraph'
        }
    }
    Assert-ConnectedCopyLengths $nativeWorld $copiedWorld
    Copy-Item -LiteralPath $nativeWorld -Destination $copiedWorld -Recurse
    if ($coreScenario -and $CoreGraph -ceq 'resource' -and
            $coreMarker.integrationCase -ceq 'mekanism-sawmill-chance') {
        # The chance detector is opt-in. Enable it only in this disposable world,
        # before the dedicated server loads its world-owned configuration.
        $serverOptions = Join-Path $copiedWorld 'serverconfig/ae2craftingtime-server.toml'
        $serverOptionsDirectory = Split-Path -Parent $serverOptions
        New-Item -ItemType Directory -Path $serverOptionsDirectory -Force | Out-Null
        $optionLines = if (Test-Path -LiteralPath $serverOptions -PathType Leaf) {
            @(Get-Content -LiteralPath $serverOptions)
        } else { @() }
        $optionLines = @($optionLines | Where-Object { $_ -cnotmatch '^\s*chanceOutputDetection\s*=' })
        $optionLines += 'chanceOutputDetection = true'
        [IO.File]::WriteAllLines($serverOptions, [string[]]$optionLines, [Text.UTF8Encoding]::new($false))
    }
}

$control = Join-Path $report 'control'
$serverResult = Join-Path $report 'server-result.json'
$serverOut = Join-Path $report 'server.stdout.log'
$serverErr = Join-Path $report 'server.stderr.log'
New-Item -ItemType Directory -Path $control -Force | Out-Null
$mods = Join-Path $resolvedServer 'mods'
New-Item -ItemType Directory -Path $mods -Force | Out-Null
Get-ChildItem -LiteralPath $mods -File -Filter 'ae2-crafting-*.jar' | Remove-Item -Force
if (!$CoreSeedOnly -and (!$ObservationMode -or $serverInstalled)) {
    foreach ($artifact in $artifacts) { Copy-Item -LiteralPath $artifact.path -Destination (Join-Path $mods $artifact.name) }
    foreach ($artifact in $splitTimeSupport) { Copy-Item -LiteralPath $artifact.path -Destination (Join-Path $mods $artifact.name) }
    if ($coreScenario) {
        foreach ($consumer in $coreConsumers) {
            Copy-Item -LiteralPath (Join-Path $bundle "mods/$($consumer.name)") -Destination (Join-Path $mods $consumer.name)
        }
    }
}
[ordered]@{ target=$Target; sourceServer=$sourceServer; disposableServer=$resolvedServer
    archiveServer=$archiveServer
    artifacts=@($artifacts | ForEach-Object { [ordered]@{name=$_.name;sha256=$_.sha256} });coreConsumers=$coreConsumers
    splitTimeSupport=$splitTimeSupport
    dependencies=@(Get-ChildItem -LiteralPath $mods -File -Filter '*.jar' | Sort-Object Name | ForEach-Object {
        [ordered]@{name=$_.Name;sha256=(Get-FileHash -LiteralPath $_.FullName -Algorithm SHA256).Hash}
    }) } | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath (Join-Path $report 'dedicated-artifacts.json') -Encoding UTF8
if ($AcceptMinecraftEula) {
    Set-Content -LiteralPath (Join-Path $resolvedServer 'eula.txt') -Value 'eula=true' -Encoding Ascii
}
if ($Scenario -eq 'crafting-suspension') {
    # Alpha and Beta are ordinary players. Enable the feature before the disposable world loads.
    $config = New-Item -ItemType Directory -Force -Path (Join-Path $copiedWorld 'serverconfig')
    Set-Content -LiteralPath (Join-Path $config.FullName 'ae2craftingcore-server.toml') -Value 'craftingSuspension = true' -Encoding Ascii
}
if ($settingsScenario) {
    # The disposable offline server derives its own UUID from the login name.
    $md5 = [Security.Cryptography.MD5]::Create()
    try { $uuidBytes = $md5.ComputeHash([Text.Encoding]::UTF8.GetBytes("OfflinePlayer:$coreSettingsUsername")) }
    finally { $md5.Dispose() }
    $uuidBytes[6] = ($uuidBytes[6] -band 0x0f) -bor 0x30
    $uuidBytes[8] = ($uuidBytes[8] -band 0x3f) -bor 0x80
    $uuidHex = [BitConverter]::ToString($uuidBytes).Replace('-', '').ToLowerInvariant()
    $coreSettingsUuid = "$($uuidHex.Substring(0,8))-$($uuidHex.Substring(8,4))-$($uuidHex.Substring(12,4))-$($uuidHex.Substring(16,4))-$($uuidHex.Substring(20,12))"
    $operatorCase = $CoreSettingsCase -in @('operator','stale','timeout','rejected')
    [object[]]$operators = @()
    if ($operatorCase) {
        $operators = @([ordered]@{uuid=$coreSettingsUuid;name=$coreSettingsUsername;level=4;bypassesPlayerLimit=$false})
    }
    [IO.File]::WriteAllText((Join-Path $resolvedServer 'ops.json'),
        (ConvertTo-Json -InputObject $operators -Depth 4), [Text.UTF8Encoding]::new($false))
}
@("level-name=$worldName",'online-mode=false','enforce-secure-profile=false', 'server-ip=127.0.0.1', "server-port=$serverPort",
    'pause-when-empty-seconds=-1','view-distance=6','simulation-distance=6') +
    $(if ($CoreSeedOnly) { @('level-type=minecraft:flat') } else { @() }) +
    $(if ($ObservationMode) {
        $rconPassword = [guid]::NewGuid().ToString('N')
        @('enable-rcon=true',"rcon.port=$($serverPort + 1)","rcon.password=$rconPassword")
    } else { @() }) |
    Set-Content -LiteralPath (Join-Path $resolvedServer 'server.properties') -Encoding Ascii

$serverArgs = @("-Dae2ct.testDriver.serverScenario=$Scenario-connected",
    "-Dae2ct.testDriver.serverTarget=$Target", "-Dae2ct.testDriver.serverResult=$serverResult",
    "-Dae2ct.testDriver.serverControl=$control", "-Dae2ct.testDriver.serverCampaign=$connectionEpoch",
    "-Dae2craftingtime.test.resourceFixture=$connectionFixture", '-Xmx4G')
if ($Scenario -eq 'crafting-suspension') {
    $serverArgs = @('-Dae2craftingtime.test.persistentFixture=true') +
        @($serverArgs | Where-Object { $_ -cne '-Xmx4G' }) + @('-Xmx2G')
}
if ($ObservationMode) {
    $serverArgs = @('-Xmx4G')
    if ($serverInstalled) {
        $serverArgs = @('-Dae2craftingtime.test.observeConnection=true',
            "-Dae2craftingtime.test.expectUnsupportedPeer=$($InstallationMode -eq 'server-only')",
            "-Dae2craftingtime.test.target=$Target",'-Dae2craftingtime.test.role=server',
            "-Dae2craftingtime.test.connectionEpoch=$connectionEpoch",
            "-Dae2craftingtime.test.observationFile=$(Join-Path $report 'server-observation-{epoch}.json')",
            "-Dae2craftingtime.test.productionSha256=$($artifacts[0].sha256)",
            "-Dae2craftingtime.test.driverSha256=$($artifacts[1].sha256)",'-Xmx4G')
    }
}
if ($timeScenario) {
    $serverArgs = @('-Dae2ct.timeDriverProbe=true','-Dae2ct.timeEngineNative=true') + $serverArgs
}
if ($ResourceFixtureOnly) { $serverArgs = @('-Dae2craftingtime.test.resourceFixtureOnly=true') + $serverArgs }
if ($Prewarm) {
    $prewarmDeadline = [DateTimeOffset]::UtcNow.AddSeconds(600).ToUnixTimeMilliseconds()
    foreach ($property in @('prewarm=true',"prewarmDeadline=$prewarmDeadline","prewarmHead=$HeadSha",
            "prewarmBundle=$($prewarmGraph.bundleSha256)","prewarmEpoch=$connectionEpoch")) {
        $serverArgs = @("-Dae2craftingtime.test.$property") + $serverArgs
    }
}
if ($Target -eq '1.20.1-fabric') { $serverArgs += @('-jar','fabric-server-launch.jar','nogui') }
$argsFile = Join-Path $report 'dedicated-java.args'
$quotedServerArgs = @($serverArgs | ForEach-Object { '"' + $_.Replace('\', '\\').Replace('"', '\"') + '"' })
[IO.File]::WriteAllLines($argsFile, $quotedServerArgs, [Text.UTF8Encoding]::new($false))
$launchArguments = @("@$argsFile")
if ($Target -ne '1.20.1-fabric') { $launchArguments += @("@libraries/$loader/$(if ($IsLinux) { 'unix_args.txt' } else { 'win_args.txt' })", 'nogui') }
$launchCommandLine = ($launchArguments | ForEach-Object {
    '"' + ($_ -replace '(\\*)"', '$1$1\"' -replace '(\\+)$', '$1$1') + '"'
}) -join ' '
$planPath = Join-Path $report 'connected-runner-plan.json'
$sourceIdentity = [ordered]@{ markerSha256=(Get-FileHash -LiteralPath $markerPath -Algorithm SHA256).Hash
    launcherSha256=(Get-FileHash -LiteralPath $launcher -Algorithm SHA256).Hash
    loader=$profile.loader; javaMajor=$expectedJava; javaPath=$java; javaVersion="required-$expectedJava"
    dependencies=$sourceDependencies;provisioned=$provisionedSource
    provisioning=$(if($provisionedSource){$marker.provisioning}else{$null}) }
$runnerPlan = [ordered]@{ target=$Target; headSha=$HeadSha; campaignId=$campaignId; connectionEpoch=$connectionEpoch; resourceFixture=$connectionFixture
    sourceServer=$sourceServer; disposableServer=$resolvedServer; archiveServer=$archiveServer; java=$java
    sourceIdentity=$sourceIdentity; relaunch=[ordered]@{required=($Scenario -eq 'cpu-list-total-ttc');minimumProcesses=$(if ($Scenario -eq 'cpu-list-total-ttc') { 2 } else { 1 })}
    scheduledJava=$ScheduledJava.IsPresent; interactiveUser=$InteractiveUser
    argumentFile=$argsFile; arguments=$serverArgs; launchArguments=$launchArguments
    launchCommandLine=$launchCommandLine; preparedLaunch=$prepared; address=$Address }
$runnerPlan |
    ConvertTo-Json -Depth 4 | Set-Content -LiteralPath $planPath -Encoding UTF8
if ($PlanOnly) { Write-Host "Connected runner plan validated: $planPath"; return }
function Invoke-SuspensionClients([string]$epoch, [int]$phase) {
    $jobs = @()
    try {
        foreach ($role in @('alpha','beta')) {
            $roleReport = Join-Path $report "phase-$phase-$role"
            $parameters = @{
                Target=$Target; Scenario='crafting-suspension'; ReportDirectory=$roleReport
                RuntimeDirectory=(Join-Path $roleReport 'runtime'); BundleDirectory=$bundle
                PreparedLaunch=$prepared; DedicatedAddress=$Address
                ControlDirectory=(Join-Path $control $role); CampaignId=$epoch
                ResourceFixtureId=$connectionFixture; HeadSha=$HeadSha; Role=$role
                OfflineName=$(if($role -eq 'alpha'){'Ae2ctAlpha'}else{'Ae2ctBeta'})
                OfflineUuid=$(if($role -eq 'alpha'){'446b6d0ccadd3e57baf699d70f01a628'}else{'fb410ed6b38c4d06b76d47ec97aaaadd'})
                FailOnInitialDisconnect=$true; StartupTimeoutSeconds=$ServerStartupTimeoutSeconds
                SuspensionReload=($phase -eq 2)
            }
            if ($ScheduledJava) { $parameters.ScheduledJava=$true; $parameters.InteractiveUser=$InteractiveUser }
            $jobs += Start-Job -Name "suspension-$phase-$role" -ScriptBlock {
                param($runner, $arguments)
                & $runner @arguments
                if ($LASTEXITCODE) { throw "Suspension client failed with exit $LASTEXITCODE" }
            } -ArgumentList (Join-Path $PSScriptRoot 'run-ui-smoke.ps1'), $parameters
        }
        $completed = @(Wait-Job -Job $jobs -Timeout 1200)
        if ($completed.Count -ne 2) { throw "Suspension phase $phase clients timed out" }
        foreach ($job in $jobs) {
            Receive-Job -Job $job -ErrorAction Stop | Out-Host
            if ($job.State -ne 'Completed') { throw "Suspension client job failed: $($job.Name) $($job.State)" }
        }
    } finally {
        foreach ($job in $jobs) { if ($job.State -eq 'Running') { Stop-Job -Job $job }; Remove-Job -Job $job -Force }
    }
}
function Read-SuspensionClientEvidence([int]$phase) {
    $records = @()
    foreach ($role in @('alpha','beta')) {
        $root = Join-Path $report "phase-$phase-$role"
        $resultPath = Join-Path $root 'evidence/result.json'
        $statusPath = Join-Path $root 'status.json'
        if (!(Test-Path -LiteralPath $resultPath -PathType Leaf) -or !(Test-Path -LiteralPath $statusPath -PathType Leaf))
            { throw "Suspension $phase $role lacks client evidence" }
        $result = Get-Content -LiteralPath $resultPath -Raw | ConvertFrom-Json
        $status = Get-Content -LiteralPath $statusPath -Raw | ConvertFrom-Json
        if ($result.result -cne 'PASS' -or !$result.complete -or $status.phase -cne 'passed' -or
                @($status.processes).Count -ne 1 -or !$status.processes[0].pid -or
                $status.processes[0].exitCode -ne 0) {
            throw "Suspension $phase $role client evidence did not pass cleanly"
        }
        $records += [ordered]@{ role=$role; result=$resultPath; status=$statusPath
            process=$status.processes[0]; checks=$result.checks; screenshots=$result.screenshots }
    }
    return ,$records
}
function Stop-OwnedSuspensionClients {
    foreach ($phase in 1,2) { foreach ($role in @('alpha','beta')) {
        $statusPath = Join-Path $report "phase-$phase-$role/status.json"
        if (!(Test-Path -LiteralPath $statusPath -PathType Leaf)) { continue }
        $status = Get-Content -LiteralPath $statusPath -Raw | ConvertFrom-Json
        foreach ($entry in @($status.processes)) {
            if (!$entry.pid -or !$entry.startedAt -or !$entry.executable) { continue }
            $owned = Get-Process -Id $entry.pid -ErrorAction SilentlyContinue
            if ($owned -and $owned.Path -ieq $entry.executable -and
                    $owned.StartTime.ToUniversalTime().Ticks -eq ([datetime]$entry.startedAt).ToUniversalTime().Ticks) {
                $owned.Kill(); $owned.WaitForExit(); $owned.Dispose()
            }
        }
    }}
}
$javaVersionOut = Join-Path $report 'java-version.stdout.log'
$javaVersionErr = Join-Path $report 'java-version.stderr.log'
if (!$IsLinux -or !$env:HYPRLAND_INSTANCE_SIGNATURE -or $env:LIBGL_ALWAYS_SOFTWARE -ne '1' -or $env:GALLIUM_DRIVER -ne 'llvmpipe') {
    throw 'Live checks require the private Ubuntu desktop and llvmpipe'
}
$javaVersionProcess = Start-Process -FilePath $java -ArgumentList '-version' -Wait -PassThru @windowOptions `
    -RedirectStandardOutput $javaVersionOut -RedirectStandardError $javaVersionErr
$javaIdentity = @(
    Get-Content -LiteralPath $javaVersionOut
    Get-Content -LiteralPath $javaVersionErr
) -join "`n"
$javaMajorPattern = '(?:version |openjdk )"?{0}(?:\.|\")' -f $expectedJava
if ($javaVersionProcess.ExitCode -ne 0 -or $javaIdentity -notmatch $javaMajorPattern) {
    throw "Dedicated Java runtime does not match required major $expectedJava"
}
$sourceIdentity.javaVersion = $javaIdentity
$runnerPlan | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath $planPath -Encoding UTF8

$portReservation = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, $serverPort)
try { $portReservation.Start() } catch { throw "Dedicated smoke port $serverPort is already in use" }
finally { $portReservation.Stop() }
if ($ObservationMode) {
    $rconReservation = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, $serverPort + 1)
    try { $rconReservation.Start() } catch { throw "Observation RCON port $($serverPort + 1) is already in use" }
    finally { $rconReservation.Stop() }
}

$serverProcess = Start-Process -FilePath $java -ArgumentList $launchCommandLine -WorkingDirectory $resolvedServer `
    -PassThru @windowOptions -RedirectStandardOutput $serverOut -RedirectStandardError $serverErr
$null = $serverProcess.Handle
$serverStartedAt = $serverProcess.StartTime.ToUniversalTime()
try {
    $deadline = if ($Prewarm) { [DateTimeOffset]::FromUnixTimeMilliseconds($prewarmDeadline).UtcDateTime }
        else { [DateTime]::UtcNow.AddSeconds($ServerStartupTimeoutSeconds) }
    $ready = $false
    while ([DateTime]::UtcNow -lt $deadline -and !$ready) {
        if ($serverProcess.HasExited) { throw "Dedicated server exited $($serverProcess.ExitCode) before accepting a client" }
        $probe = [Net.Sockets.TcpClient]::new()
        try {
            $connect = $probe.ConnectAsync($serverHost, $serverPort)
            $ready = $connect.Wait(250) -and $probe.Connected
        } catch { $ready = $false } finally { $probe.Dispose() }
    }
    if ([DateTime]::UtcNow -ge $deadline) { throw 'Dedicated server did not become ready' }
    $ready = $false
    $serverLog = Join-Path $resolvedServer 'logs/latest.log'
    while ([DateTime]::UtcNow -lt $deadline -and !$ready) {
        if ($serverProcess.HasExited) { throw "Dedicated server exited $($serverProcess.ExitCode) during startup" }
        if (Test-Path -LiteralPath $serverLog -PathType Leaf) {
            $ready = [bool](Select-String -LiteralPath $serverLog -SimpleMatch ']: Done (' -Quiet)
        }
        if (!$ready) { Start-Sleep -Milliseconds 250 }
    }
    if (!$ready) { throw 'Dedicated server did not finish startup' }
    if ($timeScenario) {
        $startupText = Get-Content -LiteralPath $serverLog -Raw
        foreach ($required in @("AE2 split bootstrap: ae2craftingcore $coreVersion",
                "AE2 split bootstrap: ae2craftingtime $timeVersion",
                "TIME_ENGINE presentation_context target=$Target side=dedicated_server",
                'TIME_ENGINE owner_registered owner=ae2craftingtime',
                'TIME_ENGINE warning_sink_installed', 'TIME_ENGINE locate_command_registered')) {
            if (!$startupText.Contains($required)) { throw "Independent Time server startup lacks $required" }
        }
        if ($startupText -match 'joined the game') { throw 'Independent Time startup already had a player' }
        $startupLog = Join-Path $report 'time-server-startup.log'
        Copy-Item -LiteralPath $serverLog -Destination $startupLog
        [ordered]@{schema=1;target=$Target;headSha=$HeadSha;clientLaunched=$false
            serverPid=$serverProcess.Id;serverStartedAt=$serverStartedAt.ToString('o')
            capturedAt=[DateTime]::UtcNow.ToString('o');artifacts=$artifacts;coreConsumers=$coreConsumers
            logSha256=(Get-FileHash -LiteralPath $startupLog -Algorithm SHA256).Hash} |
            ConvertTo-Json -Depth 6 | Set-Content -LiteralPath (Join-Path $report 'time-server-startup.json') -Encoding UTF8
    }
    if ($CoreSeedOnly) {
        if (!(Test-Path -LiteralPath (Join-Path $copiedWorld 'level.dat') -PathType Leaf)) {
            throw 'Core seed server did not create a native world'
        }
        return
    }
    if ($Scenario -eq 'crafting-suspension') {
        Invoke-SuspensionClients $connectionEpoch 1
        if (!$serverProcess.WaitForExit(60000)) { throw 'Suspension phase 1 server did not halt cleanly' }
        if ($serverProcess.ExitCode -ne 0 -or !(Test-Path -LiteralPath $serverResult -PathType Leaf))
            { throw 'Suspension phase 1 server result missing or abnormal exit' }
        $phase1 = Get-Content -LiteralPath $serverResult -Raw | ConvertFrom-Json
        if ($phase1.result -cne 'PASS' -or $phase1.suspensionEvidence.phase -ne 1 -or
                $phase1.suspensionEvidence.suspended -ne $true -or
                $phase1.suspensionEvidence.jobId -cnotmatch '^[a-f0-9-]{36}$') {
            throw 'Suspension phase 1 did not save a real paused job'
        }
        $firstClients = Read-SuspensionClientEvidence 1
        Copy-Item -LiteralPath (Join-Path $resolvedServer 'logs/latest.log') -Destination (Join-Path $report 'server-phase-1.log')
        $phase1Process = [ordered]@{ pid=$serverProcess.Id; startedAt=$serverStartedAt.ToString('o')
            exitedAt=[DateTime]::UtcNow.ToString('o'); exitCode=$serverProcess.ExitCode }
        $phase2Epoch = [guid]::NewGuid().ToString('N')
        $phase2Result = Join-Path $report 'server-phase-2-result.json'
        $continuation = [ordered]@{ schema=1; target=$Target; headSha=$HeadSha; campaignId=$campaignId
            firstEpoch=$connectionEpoch; secondEpoch=$phase2Epoch; jobId=$phase1.suspensionEvidence.jobId
            firstState=$phase1.suspensionEvidence; artifactHashes=@(@($artifacts) + @($splitTimeSupport) | ForEach-Object sha256)
            world=(Join-Path $resolvedServer 'ae2ct-cpu-list-connected'); phase1Server=$phase1Process }
        $continuationPath = Join-Path $report 'suspension-continuation.json'
        $continuation | ConvertTo-Json -Depth 6 | Set-Content -LiteralPath $continuationPath -Encoding UTF8
        if (!(Test-Path -LiteralPath (Join-Path $continuation.world 'level.dat') -PathType Leaf))
            { throw 'Suspension continuation has no saved same-world level.dat' }
        foreach ($artifact in $artifacts) {
            if ((Get-FileHash -LiteralPath (Join-Path $mods $artifact.name) -Algorithm SHA256).Hash -ine $artifact.sha256)
                { throw "Suspension artifact changed before reload: $($artifact.name)" }
        }
        # Save a separate copy for startup recovery before either restart can change the job.
        $recoveryWorld = Join-Path $resolvedServer 'ae2ct-disabled'
        Copy-Item -LiteralPath $continuation.world -Destination $recoveryWorld -Recurse
        $phase2Args = @('-Dae2craftingtime.test.suspensionReload=true',
            "-Dae2craftingtime.test.suspensionJob=$($continuation.jobId)") + @($serverArgs | ForEach-Object {
            if ($_ -ceq "-Dae2ct.testDriver.serverResult=$serverResult") { "-Dae2ct.testDriver.serverResult=$phase2Result" }
            elseif ($_ -ceq "-Dae2ct.testDriver.serverCampaign=$connectionEpoch") { "-Dae2ct.testDriver.serverCampaign=$phase2Epoch" }
            else { $_ }
        })
        $phase2ArgsFile = Join-Path $report 'dedicated-phase-2-java.args'
        [IO.File]::WriteAllLines($phase2ArgsFile,
            @($phase2Args | ForEach-Object { '"' + $_.Replace('\', '\\').Replace('"', '\"') + '"' }),
            [Text.UTF8Encoding]::new($false))
        $phase2Launch = @("@$phase2ArgsFile") + @($launchArguments | Select-Object -Skip 1)
        $phase2Line = ($phase2Launch | ForEach-Object {
            '"' + ($_ -replace '(\\*)"', '$1$1\"' -replace '(\\+)$', '$1$1') + '"'
        }) -join ' '
        $serverProcess.Dispose()
        $serverProcess = $null
        $serverProcess = Start-Process -FilePath $java -ArgumentList $phase2Line -WorkingDirectory $resolvedServer `
            -PassThru @windowOptions -RedirectStandardOutput (Join-Path $report 'server-phase-2.stdout.log') `
            -RedirectStandardError (Join-Path $report 'server-phase-2.stderr.log')
        $null = $serverProcess.Handle
        $serverStartedAt = $serverProcess.StartTime.ToUniversalTime()
        $deadline = [DateTime]::UtcNow.AddSeconds($ServerStartupTimeoutSeconds)
        $ready = $false
        while ([DateTime]::UtcNow -lt $deadline -and !$ready) {
            if ($serverProcess.HasExited) { throw 'Suspension phase 2 server exited before startup' }
            $probe = [Net.Sockets.TcpClient]::new()
            try { $ready = $probe.ConnectAsync($serverHost, $serverPort).Wait(250) -and $probe.Connected }
            catch { $ready = $false } finally { $probe.Dispose() }
        }
        if (!$ready) { throw 'Suspension phase 2 server did not bind its port' }
        $ready = $false
        while ([DateTime]::UtcNow -lt $deadline -and !$ready) {
            if ($serverProcess.HasExited) { throw 'Suspension phase 2 server exited during startup' }
            $ready = [bool](Select-String -LiteralPath (Join-Path $resolvedServer 'logs/latest.log') `
                -SimpleMatch ']: Done (' -Quiet -ErrorAction SilentlyContinue)
            if (!$ready) { Start-Sleep -Milliseconds 250 }
        }
        if (!$ready) { throw 'Suspension phase 2 server did not finish startup' }
        Invoke-SuspensionClients $phase2Epoch 2
        if (!$serverProcess.WaitForExit(600000)) { throw 'Suspension phase 2 server did not complete native craft' }
        if ($serverProcess.ExitCode -ne 0 -or !(Test-Path -LiteralPath $phase2Result -PathType Leaf))
            { throw 'Suspension phase 2 server result missing or abnormal exit' }
        $phase2 = Get-Content -LiteralPath $phase2Result -Raw | ConvertFrom-Json
        if ($phase2.result -cne 'PASS' -or $phase2.suspensionEvidence.phase -ne 2 -or
                $phase2.suspensionEvidence.jobId -cne $continuation.jobId -or
                $phase2.suspensionEvidence.networkOutput -ne 64) {
            throw 'Suspension reload changed job identity or final native output count'
        }
        $secondClients = Read-SuspensionClientEvidence 2
        Copy-Item -LiteralPath (Join-Path $resolvedServer 'logs/latest.log') -Destination (Join-Path $report 'server-phase-2.log')
        $phase2Process = [ordered]@{pid=$serverProcess.Id;startedAt=$serverStartedAt.ToString('o')
            exitedAt=[DateTime]::UtcNow.ToString('o');exitCode=$serverProcess.ExitCode}
        $serverProcess.Dispose()
        $serverProcess = $null
        $properties = Join-Path $resolvedServer 'server.properties'
        (Get-Content -LiteralPath $properties) -replace '^level-name=.*$', 'level-name=ae2ct-disabled' |
            Set-Content -LiteralPath $properties -Encoding Ascii
        @('craftingSuspension = false','enabled = false','advancedAe = false','neoEco = false','ae2LightningTech = false') |
            Set-Content -LiteralPath (Join-Path $recoveryWorld 'serverconfig/ae2craftingcore-server.toml') -Encoding Ascii
        $recoveryResult = Join-Path $report 'server-recovery-result.json'
        $recoveryArgs = Join-Path $report 'dedicated-recovery-java.args'
        @('-Dae2craftingtime.test.suspensionRecovery=true',
            "-Dae2craftingtime.test.savedTasks=$($phase1.suspensionEvidence.undispatched)") +
            @((Get-Content -LiteralPath $phase2ArgsFile).Replace($phase2Result, $recoveryResult)) |
            Set-Content -LiteralPath $recoveryArgs -Encoding Ascii
        $serverProcess = Start-Process -FilePath $java -ArgumentList ($phase2Line.Replace($phase2ArgsFile, $recoveryArgs)) `
            -PassThru @windowOptions -WorkingDirectory $resolvedServer -RedirectStandardOutput (Join-Path $report 'recovery.stdout.log') `
            -RedirectStandardError (Join-Path $report 'recovery.stderr.log')
        if (!$serverProcess.WaitForExit(600000) -or $serverProcess.ExitCode -ne 0) { throw 'Disabled startup recovery failed' }
        $recovery = Get-Content -LiteralPath $recoveryResult -Raw | ConvertFrom-Json
        if ($recovery.result -cne 'PASS' -or $recovery.suspensionEvidence.jobId -cne $continuation.jobId -or
                $recovery.suspensionEvidence.suspended -ne $false -or
                $recovery.suspensionEvidence.networkOutput -ne 64 -or $recovery.suspensionEvidence.networkRaw -ne 2 -or
                $recovery.suspensionEvidence.undispatched -ge $phase1.suspensionEvidence.undispatched) {
            throw "Disabled startup failed to dispatch the saved job: $($recovery.error)"
        }
        [ordered]@{ schema=1; target=$Target; headSha=$HeadSha; campaignId=$campaignId
            artifacts=$artifacts; continuation=$continuationPath; phase1=$phase1.suspensionEvidence
            phase2=$phase2.suspensionEvidence; firstServer=$phase1Process
            secondServer=$phase2Process; recovery=$recovery.suspensionEvidence
            firstClients=$firstClients; secondClients=$secondClients } |
            ConvertTo-Json -Depth 12 | Set-Content -LiteralPath (Join-Path $report 'suspension-evidence.json') -Encoding UTF8
        return
    }
    if ($ObservationMode) {
        if ($coreScenario) {
            Assert-CoreNotPaused
            $coreClientRoot = Join-Path $report 'core-client'
            New-Item -ItemType Directory -Path $coreClientRoot -Force | Out-Null
            New-Item -ItemType Directory -Path (Join-Path $coreClientRoot 'evidence') -Force | Out-Null
            $coreLaunch = & (Join-Path $PSScriptRoot 'prepare-ui-smoke-launch.ps1') `
                -LaunchManifest $prepared -BundleDirectory $bundle `
                -RuntimeDirectory (Join-Path $coreClientRoot 'runtime') -AllowedRuntimeRoot $coreClientRoot `
                -Target $Target -Profile $profile.profile -Scenario 'craft-plan' `
                -World 'ae2ct-cpu-list-connected' -Evidence (Join-Path $coreClientRoot 'evidence') `
                -DedicatedAddress $Address -ObservationMode -ClientInstalled `
                -CoreDeferredConnect:($Target -ceq '1.20.1-forge') `
                -ObservationFile (Join-Path $coreClientRoot 'observation-{epoch}.json') `
                -ProductionSha256 $artifacts[0].sha256 -DriverSha256 $artifacts[1].sha256 `
                -ConnectionEpoch $connectionEpoch
            if ($timeScenario) {
                Add-UiSmokeJavaProperties -ArgumentFile (Join-Path $coreClientRoot 'runtime/ui-smoke-java.args') `
                    -Properties @('-Dae2ct.timeEngineNative=true')
            }
            if ($settingsScenario) {
                $clientConfig = Join-Path $coreClientRoot 'runtime/config'
                New-Item -ItemType Directory -Path $clientConfig -Force | Out-Null
                if ($CoreSettingsClientConfig) {
                    foreach ($setting in @(Get-ChildItem -LiteralPath $CoreSettingsClientConfig -File)) {
                        Copy-Item -LiteralPath $setting.FullName -Destination (Join-Path $clientConfig $setting.Name)
                        if ((Get-FileHash -LiteralPath $setting.FullName -Algorithm SHA256).Hash -ine
                                (Get-FileHash -LiteralPath (Join-Path $clientConfig $setting.Name) -Algorithm SHA256).Hash) {
                            throw 'Core settings client config copy changed bytes'
                        }
                    }
                }
                if ($CoreSettingsModMenuJar) {
                    $modMenuDest = Join-Path $coreClientRoot "runtime/mods/$([IO.Path]::GetFileName($CoreSettingsModMenuJar))"
                    Copy-Item -LiteralPath $CoreSettingsModMenuJar -Destination $modMenuDest
                    if ((Get-FileHash -LiteralPath $modMenuDest -Algorithm SHA256).Hash -cne
                            'A041B0F0305FFA5EB90120AA23768E1CFBB27583904B1751E3783C0F69382F1A') {
                        throw 'Staged Mod Menu hash changed'
                    }
                }
            }
            # Match the disposable client settings in run-ui-smoke.ps1 before Quick Play starts.
            [IO.File]::WriteAllText((Join-Path (Join-Path $coreClientRoot 'runtime') 'options.txt'), @"
version:3465
fullscreen:false
onboardAccessibility:false
tutorialStep:none
overrideWidth:854
overrideHeight:480
guiScale:0
lang:$CoreSettingsLanguage
maxFps:60
pauseOnLostFocus:false
soundCategory_master:0.0
"@, [Text.UTF8Encoding]::new($false))
            if ($settingsScenario) {
                Add-UiSmokeJavaProperties -ArgumentFile (Join-Path $coreClientRoot 'runtime/ui-smoke-java.args') `
                    -Properties @("-Dae2ct.coreSettingsCase=$CoreSettingsCase",
                    "-Dae2ct.coreSettingsEvidence=$([IO.Path]::GetFullPath((Join-Path $coreClientRoot 'evidence')))",
                    "-Dae2ct.coreSettingsLanguage=$CoreSettingsLanguage",
                    "-Dae2ct.coreSettingsModMenu=$([bool]$CoreSettingsModMenuJar)")
            }
            $coreArguments = [string]$coreLaunch.arguments
            if ($ScheduledJava) {
                $coreTaskName = "AE2 Crafting Core Java $campaignId"
                $coreScheduled = Start-UiSmokeScheduledJava -Executable $coreLaunch.executable `
                    -Arguments $coreArguments -WorkingDirectory (Join-Path $coreClientRoot 'runtime') `
                    -TaskName $coreTaskName -InteractiveUser $InteractiveUser
                $coreClient = $coreScheduled.process
            } else {
                $coreClient = Start-Process -FilePath $coreLaunch.executable -ArgumentList $coreArguments `
                    -WorkingDirectory (Join-Path $coreClientRoot 'runtime') -PassThru @windowOptions `
                    -RedirectStandardOutput (Join-Path $coreClientRoot 'client.stdout.log') `
                    -RedirectStandardError (Join-Path $coreClientRoot 'client.stderr.log')
            }
            $null = $coreClient.Handle
            $coreStarted = $coreClient.StartTime.ToUniversalTime()
            $coreDeadline = [DateTime]::UtcNow.AddSeconds($ManualTimeoutSeconds)
            $coreLog = Join-Path $resolvedServer 'logs/latest.log'
            $corePassed = $false
            while ([DateTime]::UtcNow -lt $coreDeadline -and !$corePassed) {
                Assert-CoreNotPaused
                if ($serverProcess.HasExited -or $coreClient.HasExited) { throw 'Core server or client exited before native driver finished' }
                $coreText = Get-Content -LiteralPath $coreLog -Raw -ErrorAction SilentlyContinue
                $coreClientText = if ($settingsScenario -or $timeScenario -or $TimeRemovalProof) {
                    Get-Content -LiteralPath (Join-Path $coreClientRoot 'runtime/logs/latest.log') -Raw -ErrorAction SilentlyContinue
                } else { '' }
                if ($coreText -match 'CORE_DRIVER FAIL') { throw 'Core native driver reported failure' }
                if ($settingsScenario -and $coreClientText -match 'CORE_SETTINGS CLIENT_FAIL') {
                    throw 'Core settings client driver reported failure'
                }
                if ($timeScenario -and $coreClientText -match 'AE2CT.*FAIL|Time.*failed to load') {
                    throw 'Time client reported a driver or loader failure'
                }
                $corePassMarker = switch ($coreMarker.mode) {
                    'settings' { "CORE_SETTINGS SERVER_PASS case=$CoreSettingsCase " }
                    'profiling-disabled' { 'CORE_DRIVER PASS collection_disabled' }
                    'history-disabled' { 'CORE_DRIVER PASS history_disabled' }
                    'integration' { switch ([string]$coreMarker.integrationStage) {
                            'hold' { "CORE_DRIVER INTEGRATION_HELD graph=m4-$CoreGraph case=$($coreMarker.integrationCase) " }
                            'resume' { "CORE_DRIVER INTEGRATION_RECOVERED graph=m4-$CoreGraph case=$($coreMarker.integrationCase) " }
                            default { "CORE_DRIVER INTEGRATION_PASS graph=m4-$CoreGraph case=$($coreMarker.integrationCase) " }
                        } }
                    default { 'CORE_DRIVER PASS cancellation' }
                }
                $corePassed = $coreText -match 'joined the game' -and $coreText -match [regex]::Escape($corePassMarker)
                if ($timeScenario) {
                    $corePassed = $corePassed -and
                        $coreText -match 'AE2 split bootstrap: ae2craftingtime 2\.0\.0' -and
                        $coreText -match 'TIME_ENGINE owner_registered owner=ae2craftingtime' -and
                        $coreText -match 'TIME_ENGINE warning_sink_installed' -and
                        $coreText -match 'TIME_ENGINE locate_command_registered' -and
                        $coreText -match 'TIME_ENGINE settings warning_enabled=true' -and
                        $coreText -match 'TIME_ENGINE private_warning recipient=[0-9a-f-]{36} online=1 output=minecraft:[a-z0-9_]+ idle_ticks=[1-9][0-9]*' -and
                        $coreClientText -match 'AE2 split bootstrap: ae2craftingtime 2\.0\.0'
                    if ($Target -ceq '1.20.1-forge') {
                        $corePassed = $corePassed -and
                            $coreText -match 'TIME_ENGINE settings warning_enabled=true suspension_enabled=true' -and
                            $coreText -match
                            [regex]::Escape('CORE_DRIVER forge_suspension authorized=true stale_rejected=true ' +
                                'context_rejected=true container_rejected=true disabled_rejected=true ' +
                                'custom_types_rejected=true off_thread_rejected=true bridge_signatures=true')
                    }
                }
                if ($TimeRemovalProof) {
                    $corePassed = $corePassed -and
                        $coreText -notmatch 'TIME_ENGINE|AE2 split bootstrap: ae2craftingtime' -and
                        $coreClientText -match 'AE2 split bootstrap: ae2craftingcore 1\.0\.1' -and
                        $coreClientText -notmatch 'TIME_ENGINE|AE2 split bootstrap: ae2craftingtime'
                }
                if ($settingsScenario) {
                    $corePassed = $corePassed -and $coreClientText -match
                        [regex]::Escape("CORE_SETTINGS CLIENT_PASS case=$CoreSettingsCase ")
                    $expectedSettingsShots = @("$CoreSettingsCase-client.png", "$CoreSettingsCase-server.png") +
                        $(if ($CoreSettingsCase -eq 'timeout') { @("$CoreSettingsCase-timeout.png") }
                        elseif ($CoreSettingsCase -eq 'no-server') { @("$CoreSettingsCase-no-server.png") } else { @() })
                    if ($CoreSettingsCase -eq 'configure-base') {
                        $expectedSettingsShots += 'configure-base-server-scrolled.png'
                    }
                    foreach ($shot in $expectedSettingsShots) {
                        $file = Join-Path $coreClientRoot "evidence/$shot"
                        $corePassed = $corePassed -and (Test-Path -LiteralPath $file -PathType Leaf) -and
                            (Get-Item -LiteralPath $file -ErrorAction SilentlyContinue).Length -gt 1000
                    }
                    if ($CoreSettingsCase -eq 'operator') {
                        $corePassed = $corePassed -and $coreText -match 'CORE_SETTINGS accepted player='
                    } elseif ($CoreSettingsCase -eq 'nonoperator') {
                        $corePassed = $corePassed -and $coreText -match 'CORE_SETTINGS rejected player=.*authorized=false'
                    } elseif ($CoreSettingsCase -eq 'stale') {
                        $corePassed = $corePassed -and $coreText -match 'CORE_SETTINGS rejected player=.*stale=true'
                    } elseif ($CoreSettingsCase -eq 'rejected') {
                        $corePassed = $corePassed -and $coreText -match 'CORE_SETTINGS invalid update rejected'
                    }
                } elseif ($coreMarker.mode -notin @('profiling-disabled','history-disabled','integration')) {
                    $corePassed = $corePassed -and $coreText -match 'CORE_DRIVER native_sample'
                }
                if (!$corePassed) { Start-Sleep -Milliseconds 250 }
            }
            if (!$corePassed) { throw 'Core native craft and cancellation evidence timed out' }
            if ($settingsScenario -and $CoreSettingsClientConfig) {
                foreach ($original in @(Get-ChildItem -LiteralPath $CoreSettingsClientConfig -File)) {
                    $copied = Join-Path $coreClientRoot "runtime/config/$($original.Name)"
                    if (!(Test-Path -LiteralPath $copied -PathType Leaf) -or
                        (Get-FileHash -LiteralPath $original.FullName -Algorithm SHA256).Hash -ine
                            (Get-FileHash -LiteralPath $copied -Algorithm SHA256).Hash -and
                            ($original.Name -like 'ae2craftingtime-*.toml' -or $CoreSettingsCase -eq 'configure-missing')) {
                        throw 'Core settings run changed copied legacy client source bytes'
                    }
                }
            }
            $coreClientIdentity = [ordered]@{pid=$coreClient.Id;startedAt=$coreStarted.ToString('o')}
            return
        }
        & (Join-Path $PSScriptRoot 'run-connection-observation-cell.ps1') -Target $Target `
            -InstallationMode $InstallationMode -ReportDirectory $report -BundleDirectory $bundle `
            -PreparedLaunch $prepared -Address $Address -ConnectionEpoch $connectionEpoch `
            -ProductionSha256 $artifacts[0].sha256 -DriverSha256 $artifacts[1].sha256 `
            -ServerStartedAtUtc $serverStartedAt -ManualTimeoutSeconds $ManualTimeoutSeconds `
            -ClientSessionDirectory $ClientSessionDirectory -ConnectionOrdinal $ConnectionOrdinal -KeepClientAlive:$KeepClientAlive
        $observationClientRetained = [bool]$KeepClientAlive
        if ($serverProcess.HasExited) { throw "Dedicated server exited $($serverProcess.ExitCode) during observation" }
        return
    }
    $clientParameters = @{ Target=$Target; Scenario=$Scenario; ReportDirectory=(Join-Path $report 'client')
        BundleDirectory=$bundle; PreparedLaunch=$prepared; DedicatedAddress=$Address
        ControlDirectory=$control; CampaignId=$connectionEpoch; ResourceFixtureId=$connectionFixture; FailOnInitialDisconnect=$true
        StartupTimeoutSeconds=$ServerStartupTimeoutSeconds }
    if ($ResourceFixtureOnly) { $clientParameters.ResourceFixtureOnly = $true }
    if ($Prewarm) {
        $clientParameters.Prewarm=$true; $clientParameters.PrewarmDeadline=$prewarmDeadline
        $clientParameters.PrewarmBundle=$prewarmGraph.bundleSha256
        $clientParameters.PrewarmServerProcessId=$serverProcess.Id
        $clientParameters.PrewarmServerStartedAt=$serverProcess.StartTime.ToUniversalTime()
        $clientParameters.FailOnInitialDisconnect=$false
        $clientParameters.StartupTimeoutSeconds=300
    }
    if ($resourceScenario) {
        $clientParameters.OfflineName = 'Ae2ctAlpha'
        $clientParameters.OfflineUuid = '446b6d0ccadd3e57baf699d70f01a628'
    }
    if ($Scenario -in @('recurrent-plan','stored-variant-plan')) {
        $clientParameters.Role = 'alpha'; $clientParameters.OfflineName = 'Ae2ctAlpha'
        $clientParameters.OfflineUuid = '446b6d0ccadd3e57baf699d70f01a628'
    }
    if ($HeadSha) { $clientParameters.HeadSha = $HeadSha }
    if ($ScheduledJava) { $clientParameters.ScheduledJava = $true; $clientParameters.InteractiveUser = $InteractiveUser }
    $attempts = @()
    $attemptLedger = Join-Path $report 'client-attempts.json'
    $clientPassed = $false
    $maxAttempts = 3
    if ($Prewarm) { $maxAttempts = 1 }
    for ($attempt = 1; $attempt -le $maxAttempts; $attempt++) {
        $attemptReport = Join-Path $report "client-attempt-$attempt"
        $clientParameters.ReportDirectory = $attemptReport
        $clientParameters.RuntimeDirectory = Join-Path $attemptReport 'runtime'
        $clientError = $null
        try {
            & (Join-Path $PSScriptRoot 'run-ui-smoke.ps1') @clientParameters
            if ($LASTEXITCODE) { throw "Connected client smoke exited $LASTEXITCODE" }
            $clientPassed = $true
        } catch {
            $clientError = $_
        }
        $statusPath = Join-Path $attemptReport 'status.json'
        $progressPath = Join-Path $attemptReport 'evidence/driver-progress.json'
        $fixturePath = Join-Path $attemptReport 'evidence/fixture-hashes.json'
        $status = if (Test-Path -LiteralPath $statusPath -PathType Leaf) {
            Get-Content -LiteralPath $statusPath -Raw | ConvertFrom-Json
        } else { $null }
        $progress = if (Test-Path -LiteralPath $progressPath -PathType Leaf) {
            Get-Content -LiteralPath $progressPath -Raw | ConvertFrom-Json
        } else { $null }
        $fixture = if (Test-Path -LiteralPath $fixturePath -PathType Leaf) {
            Get-Content -LiteralPath $fixturePath -Raw | ConvertFrom-Json
        } else { $null }
        $processes = @($status.processes)
        $startupFailure = $null -ne $clientError -and $status.phase -eq 'failed' -and
            $processes.Count -eq 1 -and $processes[0].phase -eq 1 -and
            $progress.pid -eq $processes[0].pid -and
            $status.message -in @('UI-smoke phase 1 watchdog: initial-disconnect',
                'UI-smoke phase 1 watchdog: startup-timeout') -and
            !(Test-Path -LiteralPath (Join-Path $attemptReport 'evidence/result.json')) -and
            !(Test-Path -LiteralPath (Join-Path $attemptReport 'evidence/relaunch-evidence.json')) -and
            (!$resourceScenario -or !(Test-Path -LiteralPath (Join-Path $control 'resource/command.properties')))
        $processAlive = $processes.Count -and $null -ne (Get-Process -Id $processes[0].pid -ErrorAction SilentlyContinue)
        $taskAlive = $ScheduledJava -and $processes.Count -and $processes[0].taskName -and
            $null -ne (Get-ScheduledTask -TaskName $processes[0].taskName -ErrorAction SilentlyContinue)
        $worldsRemoved = $fixture -and @($fixture.disposableWorlds | Where-Object { !$_.removed }).Count -eq 0
        $retry = $startupFailure -and !$processAlive -and !$taskAlive -and $worldsRemoved -and $attempt -lt $maxAttempts
        $reason = if ($clientPassed) { 'PASS' }
            elseif ($startupFailure -and $attempt -eq $maxAttempts) { 'startup-failure-cap-exhausted' }
            elseif ($retry) { 'startup-failure-retry' }
            else { $clientError.Exception.Message }
        $attempts += [ordered]@{ attempt=$attempt; report=$(if($clientPassed){'client'}else{Split-Path -Leaf $attemptReport}); result=$(if($clientPassed){'PASS'}else{'FAIL'})
            reason=$reason; checkpoint=$(if($progress){$progress.checkpoint}else{$null}); processes=@($processes | ForEach-Object {
                [ordered]@{ phase=$_.phase; pid=$_.pid; startedAt=$_.startedAt; exitedAt=$_.exitedAt; exitCode=$_.exitCode }
            }) }
        ConvertTo-Json -InputObject @($attempts) -Depth 5 | Set-Content -LiteralPath $attemptLedger -Encoding UTF8
        if ($clientPassed) {
            Move-Item -LiteralPath $attemptReport -Destination (Join-Path $report 'client')
            break
        }
        if ($retry) { continue }
        if ($startupFailure -and $attempt -eq $maxAttempts) {
            throw "Connected client exhausted $maxAttempts pre-fixture startup attempts"
        }
        throw $clientError
    }
    if (!$clientPassed) { throw 'Connected client smoke did not pass' }
    if (!$serverProcess.WaitForExit(60000)) { throw 'Dedicated server did not finish after client evidence completed' }
    if (!(Test-Path -LiteralPath $serverResult -PathType Leaf)) { throw 'Connected server produced no result artifact' }
    $result = Get-Content -LiteralPath $serverResult -Raw | ConvertFrom-Json
    if ($result.result -ne 'PASS') { throw "Connected dedicated server failed: $($result.error)" }
    $stateFiles = if ($resourceScenario) {
        @(Join-Path $control 'resource/state.properties')
    } elseif ($Scenario -eq 'recurrent-plan') {
        @(Join-Path $control 'alpha/state.properties')
    } elseif ($Scenario -eq 'stored-variant-plan') {
        @(Join-Path $control 'variant/state.properties')
    } else { @(Join-Path $control 'state.properties') }
    foreach ($required in @((Join-Path $resolvedServer 'logs/latest.log')) + @($stateFiles)) {
        if (!(Test-Path -LiteralPath $required -PathType Leaf)) { throw "Connected evidence is missing: $required" }
    }
    if ($resourceScenario) {
        $fixtureEvidencePath = Join-Path $report "client/evidence/resource-fixture-evidence.json"
        if (!(Test-Path -LiteralPath $fixtureEvidencePath -PathType Leaf)) { throw 'Resource fixture evidence is missing' }
        $fixtureEvidence = Get-Content -LiteralPath $fixtureEvidencePath -Raw | ConvertFrom-Json
        $fixtureEvidence | Add-Member -NotePropertyName sidecars -NotePropertyValue @($fixtureEvidence.screenshots | ForEach-Object {
            Get-Content -LiteralPath (Join-Path $report "client/evidence/$($_.name.Replace('.png','.json'))") -Raw | ConvertFrom-Json
        }) -Force
        Assert-ResourceFixtureContract $fixtureEvidence $Scenario $Target $true $connectionEpoch $connectionFixture | Out-Null
        if (!$ResourceFixtureOnly) {
            $iconPath = Join-Path $report 'client/evidence/resource-icon-evidence.json'
            if (!(Test-Path -LiteralPath $iconPath -PathType Leaf)) { throw 'Connected resource icon evidence is missing' }
            $icon = Get-Content -LiteralPath $iconPath -Raw | ConvertFrom-Json
            Assert-ResourceIconEvidence $icon $fixtureEvidence $HeadSha $dependencyIdentity.catalogueSha256
        }
        if ($fixtureEvidence.schema -ne 1 -or $fixtureEvidence.fixtureResult -ne 'PASS' -or
                $fixtureEvidence.productionIconAcceptance -ne 'NOT_RUN' -or !$fixtureEvidence.receipts.Count -or
                !$fixtureEvidence.screenshots.Count -or !$fixtureEvidence.clientObservations.Count) {
            throw 'Resource fixture evidence contract failed validation'
        }
        Assert-ResourceFixtureChecks $fixtureEvidence.checks $Scenario $true ([bool]$ResourceFixtureOnly)
        $expectedCases = if ($Scenario -eq 'appmek-resource-icons') {
            @('OXYGEN','HYDROGEN','CHEMICAL_OVERLAP')
        } else {
            @('ITEM','WATER','LAVA') + $(if ($Target -eq '1.20.1-forge') { @('BUCKETLESS') } else { @() }) + @('FLUID_OVERLAP')
        }
        $expectedCaptures = Get-ResourceFixtureScreenshots $expectedCases (!$ResourceFixtureOnly)
        if ($fixtureEvidence.connected -ne $true -or $fixtureEvidence.serverState.epoch.Replace('-','') -cne $connectionEpoch -or
                $fixtureEvidence.serverState.fixture.Replace('-','') -cne $connectionFixture -or !$fixtureEvidence.clientEvidence.digest -or
                $fixtureEvidence.clientEvidence.captures -ne $expectedCaptures.Count -or
                (Compare-Object $expectedCaptures @($fixtureEvidence.screenshots.name) -SyncWindow 0 -CaseSensitive) -or
                (Compare-Object $expectedCaptures @($fixtureEvidence.clientObservations.checkpoint) -SyncWindow 0 -CaseSensitive)) {
            throw 'Connected resource fixture capture/evidence acknowledgement is invalid'
        }
        foreach ($fixtureCase in $expectedCases) {
            $caseReceipts = @($fixtureEvidence.receipts | Where-Object { $_.case -ceq $fixtureCase })
            $requiredActions = @('CREATE') + $(if (!$ResourceFixtureOnly -and $fixtureCase -ceq 'WATER') { @('UNLOAD_RELOAD') }) +
                @('REJOIN_PREPARE','RECONNECT','RELEASE','RESET','CREATE','CANCEL','RESET')
            if ($fixtureCase.EndsWith('OVERLAP')) {
                $requiredActions = @('CREATE','REJOIN_PREPARE','RECONNECT','RELEASE','RELEASE','RESET','CREATE') +
                    $(if (!$ResourceFixtureOnly -and $fixtureCase -ceq $expectedCases[-1]) { @('REMOVE_PROVIDER') }) +
                    @('CANCEL','CANCEL','RESET')
            }
            if ($fixtureCase -ceq $expectedCases[-1]) { $requiredActions += 'COMPLETE' }
            if ((Compare-Object $requiredActions @($caseReceipts.action) -SyncWindow 0 -CaseSensitive) -or
                    @($caseReceipts | Where-Object { $_.sequence -le 0 -or $_.revision -le 0 -or
                        $_.ackRevision -ne $_.revision -or $_.stateRevision -ne
                            $(if ($_.action -ceq 'RESET') { $_.revision + 1 } else { $_.revision }) }).Count) {
                throw "Resource fixture receipts failed independent validation for $fixtureCase"
            }
        }
        if (Compare-Object $expectedCases @($fixtureEvidence.receipts.case | Select-Object -Unique) -CaseSensitive) {
            throw 'Resource fixture evidence contains a missing or unexpected case'
        }
        foreach ($capture in @($fixtureEvidence.screenshots)) {
            $capturePath = Join-Path $report "client/evidence/$($capture.name)"
            $sidecarPath = [IO.Path]::ChangeExtension($capturePath, '.json')
            if (!(Test-Path -LiteralPath $capturePath -PathType Leaf) -or
                    !(Test-Path -LiteralPath $sidecarPath -PathType Leaf) -or
                    (Get-FileHash -LiteralPath $capturePath -Algorithm SHA256).Hash -ine $capture.sha256) {
                throw "Resource fixture capture hash mismatch: $($capture.name)"
            }
            $sidecar = Get-Content -LiteralPath $sidecarPath -Raw | ConvertFrom-Json
            if ($sidecar.capture.sha256 -ine $capture.sha256 -or $sidecar.screen -cne 'world') {
                throw "Resource fixture semantic capture mismatch: $($capture.name)"
            }
        }
        $serverEvidence = $result.resourceEvidence
        Assert-ResourceFixtureServerTiming @($serverEvidence.receipts) | Out-Null
        if (!$ResourceFixtureOnly -and $Scenario -eq 'delayed-resource-icons') {
            Assert-ResourceFixtureServerUnloaded @($serverEvidence.receipts)
        }
        if ($serverEvidence.fixtureResult -cne 'PASS' -or $serverEvidence.epoch -cne $fixtureEvidence.serverState.epoch -or
                $serverEvidence.fixture -cne $fixtureEvidence.serverState.fixture -or
                $serverEvidence.player -cne $fixtureEvidence.player -or $serverEvidence.teardownComplete -ne $true -or
                $serverEvidence.clientEvidence.digest -cne $fixtureEvidence.clientEvidence.digest -or
                $serverEvidence.clientEvidence.captures -ne $fixtureEvidence.clientEvidence.captures -or
                $serverEvidence.clientEvidence.revision -ne $fixtureEvidence.clientEvidence.revision -or
                $result.resourceCleanup.liveCleanup -cne 'PASS' -or $result.resourceCleanup.originalFailure) {
            throw 'Authoritative server resource identity or cleanup evidence is invalid'
        }
        foreach ($fixtureCase in $expectedCases) {
            $facts = $serverEvidence.caseFacts.$fixtureCase
            if (!$facts -or $facts.storageValidated -eq $false -or
                    ($fixtureCase -ceq 'BUCKETLESS' -and ($facts.hasBucket -ne $false -or
                        $facts.tintArgb -ne -16711681 -or $facts.id -cne 'ae2craftingtime_test_driver:resource_fixture_fluid'))) {
                throw "Authoritative server resource facts are invalid for $fixtureCase"
            }
        }
        if (@($serverEvidence.receipts).Count -ne @($fixtureEvidence.receipts).Count) {
            throw 'Client and authoritative server receipt counts differ'
        }
        for ($i = 0; $i -lt @($serverEvidence.receipts).Count; $i++) {
            $serverReceipt = $serverEvidence.receipts[$i]
            $clientReceipt = $fixtureEvidence.receipts[$i]
            if ($serverReceipt.sequence -ne $clientReceipt.sequence -or
                    $serverReceipt.revision -ne $clientReceipt.revision -or
                    $serverReceipt.stateRevision -ne $clientReceipt.stateRevision -or
                    $serverReceipt.action -cne $clientReceipt.action -or
                    $serverReceipt.case -cne $clientReceipt.case -or
                    $serverReceipt.slot -ne $clientReceipt.slot -or
                    $serverReceipt.phase -cne $clientReceipt.phase -or
                    ($serverReceipt.jobs | ConvertTo-Json -Depth 12 -Compress) -cne
                        ($clientReceipt.jobs | ConvertTo-Json -Depth 12 -Compress)) {
                throw "Client and authoritative server receipt $i differ"
            }
            if ($serverReceipt.action -notin @('RESET','COMPLETE') -and !$serverReceipt.jobs.Count) {
                throw "Authoritative server receipt $i omitted its job snapshot"
            }
            if ($serverReceipt.serverTick -lt 0 -or ($serverReceipt.action -notin @('RESET','COMPLETE') -and
                    @($serverReceipt.jobs | Where-Object { !$_.resource -or !$_.keyFingerprint -or !$_.keyEncoding -or
                        !$_.cpu -or !$_.provider -or $_.rawAmount -le 0 -or $_.dispatchCount -ne 1 }).Count)) {
                throw "Authoritative server receipt $i has incomplete job facts"
            }
        }
        [ordered]@{schema=1;fixtureResult='PASS';productionIconAcceptance='NOT_RUN';scope='fixture-only'
            headSha=$HeadSha;target=$Target;scenario=$Scenario;campaignId=$campaignId;epoch=$connectionEpoch
            sourceIdentity=$sourceIdentity;artifacts=$artifacts;dependencies=$sourceDependencies
            client=$fixtureEvidence;server=$result} | ConvertTo-Json -Depth 20 |
            Set-Content -LiteralPath (Join-Path $report 'resource-fixture-evidence.json') -Encoding UTF8
    }
    Copy-Item -LiteralPath (Join-Path $resolvedServer 'logs/latest.log') -Destination (Join-Path $report 'server.latest.log')
    if ($Scenario -eq 'cpu-list-total-ttc') {
        Copy-Item -LiteralPath (Join-Path $control 'state.properties') -Destination (Join-Path $report 'server-estimates.properties')
    }
} catch {
    $runFailure = $_
    try { Stop-RetainedObservationClient } catch { $shutdownFailure = $_ }
} finally {
    try {
    if ($coreClient) {
        if (!$coreClient.HasExited -and $coreClient.StartTime.ToUniversalTime().Ticks -eq $coreStarted.Ticks) {
            $null = $coreClient.CloseMainWindow()
            if (!$coreClient.WaitForExit(10000)) {
                $coreClient.Kill()
                if (!$coreClient.WaitForExit(10000)) { throw 'Owned Core client did not exit after termination' }
            }
        }
        $coreClient.Dispose()
    }
    if ($coreTaskName) { Remove-UiSmokeScheduledJava -TaskName $coreTaskName; $coreTaskName = $null }
    if ($Scenario -eq 'crafting-suspension') { Stop-OwnedSuspensionClients }
    if ($serverProcess -and $ObservationMode -and !$serverProcess.HasExited) {
        try {
            & (Join-Path $PSScriptRoot 'stop-observation-server.ps1') -Port ($serverPort + 1) -Password $rconPassword
            if (!$serverProcess.WaitForExit(60000)) { throw 'Dedicated server did not stop within 60 seconds' }
            Set-Content -LiteralPath (Join-Path $report 'server-stop.txt') -Value 'clean' -Encoding Ascii
        } catch {
            Stop-RetainedObservationClient
            Set-Content -LiteralPath (Join-Path $report 'server-stop.txt') -Value "failed: $_" -Encoding UTF8
            if (!$serverProcess.HasExited) { $serverProcess.Kill(); $serverProcess.WaitForExit() }
            throw
        }
    } elseif ($serverProcess -and !$serverProcess.HasExited) { $serverProcess.Kill(); $serverProcess.WaitForExit() }
    if ($serverProcess) { $serverProcess.Dispose() }
    $serverProcess = $null
    if ($Prewarm) {
        $prewarmDirectory = Join-Path $control 'prewarm'
        $receipts = @(Get-ChildItem -LiteralPath $prewarmDirectory -File -ErrorAction SilentlyContinue | ForEach-Object {
            [ordered]@{name=$_.Name;sha256=(Get-FileHash -LiteralPath $_.FullName).Hash;size=$_.Length;publishedAt=$_.LastWriteTimeUtc.ToString('o')}
        })
        $clientPrewarmPath = Join-Path $report 'client-attempt-1/prewarm-evidence.json'
        $clientPrewarm = if (Test-Path -LiteralPath $clientPrewarmPath) { Read-DedicatedJson $clientPrewarmPath 64KB } else { $null }
        [ordered]@{schema=1;readinessResult=$(if(Test-Path -LiteralPath (Join-Path $prewarmDirectory 'armed.json')){'READY'}else{'FAILED'})
            deadlineMillis=$prewarmDeadline;headSha=$HeadSha;bundleSha256=$prewarmGraph.bundleSha256
            phaseTimings=[ordered]@{startedAt=[DateTimeOffset]::FromUnixTimeMilliseconds($prewarmDeadline-600000).ToString('o')
                serverProcessStartedAt=$serverStartedAt.ToString('o');finishedAt=[DateTime]::UtcNow.ToString('o')}
            clientReadiness=$clientPrewarm
            receiptHashes=$receipts;serverCleanup='EXITED';sourceMarkerSha256=(Get-FileHash -LiteralPath $markerPath).Hash
            fixtureResult=$(if($clientPassed){'PASS'}else{'NOT_QUALIFIED'})} |
            ConvertTo-Json -Depth 8 | Set-Content -LiteralPath (Join-Path $report 'prewarm-evidence.json') -Encoding UTF8
    }
    if ($provisionedSource) { Assert-DedicatedSeal $sourceServer | Out-Null }
    } catch { $shutdownFailure = $_ }
}
} catch {
    if ($runFailure) { $shutdownFailure = $_ } else { $runFailure = $_ }
} finally {
    $archiveStatus = 'not-created'
    try {
        if ($serverProcess) {
            if (!$serverProcess.HasExited) { $serverProcess.Kill(); $serverProcess.WaitForExit() }
            $serverProcess.Dispose()
            $serverProcess = $null
        }
        if ($shutdownFailure) { throw "Owned-process cleanup failed: $($shutdownFailure.Exception.Message)" }
        if ($workspaceAllocated -and (Test-Path -LiteralPath $workspace)) {
            Assert-DedicatedPath $workspace -Tree | Out-Null
            $owner = Get-Content -LiteralPath $ownerPath -Raw | ConvertFrom-Json
            if ($owner.schema -ne 1 -or $owner.campaignId -cne $campaignId -or
                    $owner.report -ine $report -or $owner.server -ine $resolvedServer -or
                    $resolvedServer -ine (Join-Path $workspace "server-$Target")) {
                throw 'Temporary server workspace ownership changed'
            }
            if (Test-Path -LiteralPath $resolvedServer -PathType Container) {
                Assert-DedicatedPath $archiveServer | Out-Null
                New-Item -ItemType Directory -Path $runtimeRoot -Force | Out-Null
                if ($IsLinux) {
                    Copy-Item -LiteralPath $resolvedServer -Destination $archiveServer -Recurse -Force
                } else {
                    & robocopy.exe $resolvedServer $archiveServer /E /COPY:DAT /DCOPY:DAT /R:0 /W:0 /XJ | Out-Null
                    if ($LASTEXITCODE -lt 0 -or $LASTEXITCODE -gt 7 -or
                            !(Test-Path -LiteralPath $archiveServer -PathType Container)) {
                        throw "Temporary server archive failed (robocopy exit $LASTEXITCODE)"
                    }
                }
                if ($CoreSeedOnly -and !$PlanOnly -and $runFailure -eq $null) {
                    if ((Get-Content -LiteralPath (Join-Path $report 'server-stop.txt') -Raw).Trim() -cne 'clean') {
                        throw 'Core seed requires a clean dedicated stop'
                    }
                    $seedWorld = Join-Path $archiveServer 'ae2ct-core-seed'
                    $seedLevel = Join-Path $seedWorld 'level.dat'
                    if (!(Test-Path -LiteralPath $seedLevel -PathType Leaf)) { throw 'Stopped Core seed has no level.dat' }
                    $seedMods = @(Get-ChildItem -LiteralPath (Join-Path $archiveServer 'mods') -File -Filter '*.jar' |
                        Sort-Object Name | ForEach-Object {
                            [ordered]@{name=$_.Name;sha256=(Get-FileHash -LiteralPath $_.FullName -Algorithm SHA256).Hash}
                        })
                    if (@($seedMods | Where-Object { $_.name -like 'ae2-crafting-*.jar' -or
                            $_.name -like '*test-driver*.jar' }).Count -or
                            @(Compare-Object -ReferenceObject @($seedMods | ForEach-Object { "$($_.name)|$($_.sha256)" }) `
                                -DifferenceObject @($sourceDependencies | ForEach-Object { "$($_.name)|$($_.sha256)" })).Count) {
                        throw 'Core seed acquired non-native mods'
                    }
                    Copy-Item -LiteralPath $seedWorld -Destination $seedOutput -Recurse
                    $seedHash = (Get-FileHash -LiteralPath (Join-Path $seedOutput 'level.dat') -Algorithm SHA256).Hash
                    if ($seedHash -ine (Get-FileHash -LiteralPath $seedLevel -Algorithm SHA256).Hash) {
                        throw 'Core seed world copy changed level.dat'
                    }
                    [ordered]@{schema=1;target=$Target;stopped=$true;driverRegistryClean=$true;
                        sourceFixtureId='ae2-crafting-core-seed';levelDatSha256=$seedHash;
                        sourceMarkerSha256=(Get-FileHash -LiteralPath $markerPath -Algorithm SHA256).Hash} |
                        ConvertTo-Json -Depth 5 | Set-Content -LiteralPath (Join-Path $seedOutput '.ae2-crafting-time-native-world.json') -Encoding UTF8
                    [ordered]@{schema=1;target=$Target;result='PASS';world=$seedOutput;
                        stoppedServerWorld=$seedWorld;cleanStop=$true;levelDatSha256=$seedHash;
                        dependencies=$seedMods} | ConvertTo-Json -Depth 6 |
                        Set-Content -LiteralPath (Join-Path $report 'core-seed-evidence.json') -Encoding UTF8
                }
                if ($coreScenario -and !$CoreSeedOnly -and !$PlanOnly -and $runFailure -eq $null) {
                    if ((Get-Content -LiteralPath (Join-Path $report 'server-stop.txt') -Raw).Trim() -cne 'clean') {
                        throw 'Core restart source requires a clean dedicated stop'
                    }
                    $stoppedWorld = Join-Path $archiveServer 'ae2ct-cpu-list-connected'
                    $stoppedLevel = Join-Path $stoppedWorld 'level.dat'
                    $stoppedNativeMarker = Join-Path $stoppedWorld '.ae2-crafting-time-native-world.json'
                    $stoppedCoreMarker = Join-Path $stoppedWorld '.ae2-crafting-core-fixture.json'
                    foreach ($required in @($stoppedLevel, $stoppedNativeMarker, $stoppedCoreMarker)) {
                        if (!(Test-Path -LiteralPath $required -PathType Leaf)) {
                            throw "Core restart source is missing $required"
                        }
                    }
                    $stoppedLog = Get-Content -LiteralPath (Join-Path $archiveServer 'logs/latest.log') -Raw
                    if ($TimeRemovalProof -and $stoppedLog -match 'TIME_ENGINE|AE2 split bootstrap: ae2craftingtime') {
                        throw 'Core-only removal restart source loaded Time delivery or bootstrap'
                    }
                    if ($timeScenario -and ($stoppedLog -notmatch 'TIME_ENGINE owner_registered owner=ae2craftingtime' -or
                            $stoppedLog -notmatch 'TIME_ENGINE warning_sink_installed' -or
                            $stoppedLog -notmatch 'TIME_ENGINE locate_command_registered')) {
                        throw 'Time restart source lacks registered owner, delivery sink, or command'
                    }
                    $coreAttestation = Get-Content -LiteralPath $stoppedCoreMarker -Raw | ConvertFrom-Json
                    if ($settingsScenario) {
                        if ($stoppedLog -notmatch [regex]::Escape("CORE_SETTINGS SERVER_PASS case=$CoreSettingsCase ")) {
                            throw 'Core settings restart source lacks server result'
                        }
                        if ($CoreSettingsCase -in @('migration-first','migration-repeat')) {
                            $legacySource = Join-Path $nativeWorld 'serverconfig/ae2craftingtime-server.toml'
                            $legacyStopped = Join-Path $stoppedWorld 'serverconfig/ae2craftingtime-server.toml'
                            if (!(Test-Path -LiteralPath $legacySource -PathType Leaf) -or
                                !(Test-Path -LiteralPath $legacyStopped -PathType Leaf) -or
                                (Get-FileHash -LiteralPath $legacySource -Algorithm SHA256).Hash -ine
                                    (Get-FileHash -LiteralPath $legacyStopped -Algorithm SHA256).Hash -or
                                @(Get-ChildItem -LiteralPath (Split-Path -Parent $legacyStopped) -File -Filter 'ae2craftingtime-server.toml.m5-original-*.bak').Count -lt 1) {
                                throw 'Core server migration changed or failed to retain the legacy source'
                            }
                        }
                        $nativeAttestation = Get-Content -LiteralPath $stoppedNativeMarker -Raw | ConvertFrom-Json
                        $nativeAttestation.levelDatSha256 = (Get-FileHash -LiteralPath $stoppedLevel -Algorithm SHA256).Hash
                        $nativeAttestation.stopped = $true
                        $nativeAttestation | ConvertTo-Json -Depth 12 |
                            Set-Content -LiteralPath $stoppedNativeMarker -Encoding UTF8
                        if ($CoreSettingsCase -ceq 'migration-first') {
                            $coreAttestation | Add-Member -NotePropertyName settingsCase -NotePropertyValue 'migration-repeat' -Force
                            $coreAttestation | Add-Member -NotePropertyName settingsStage -NotePropertyValue 'second' -Force
                            [IO.File]::WriteAllText($stoppedCoreMarker,
                                ($coreAttestation | ConvertTo-Json -Depth 12), [Text.UTF8Encoding]::new($false))
                        }
                        [ordered]@{schema=1;world=$stoppedWorld;sourceWorld=$nativeWorld;cleanStop=$true
                            mode='settings';settingsCase=$coreAttestation.settingsCase;settingsStage=$coreAttestation.settingsStage
                            levelDatSha256=$nativeAttestation.levelDatSha256
                            nativeMarkerSha256=(Get-FileHash -LiteralPath $stoppedNativeMarker -Algorithm SHA256).Hash
                            coreMarkerSha256=(Get-FileHash -LiteralPath $stoppedCoreMarker -Algorithm SHA256).Hash
                            legacyServerConfigSha256=$(if($CoreSettingsCase -in @('migration-first','migration-repeat')){
                                (Get-FileHash -LiteralPath $legacyStopped -Algorithm SHA256).Hash}else{$null})
                            serverConfigSha256=(Get-FileHash -LiteralPath (Join-Path $stoppedWorld 'serverconfig/ae2craftingcore-server.toml') -Algorithm SHA256).Hash} |
                            ConvertTo-Json -Depth 6 | Set-Content -LiteralPath (Join-Path $report 'core-restart-source.json') -Encoding UTF8
                    } else {
                    $samplePattern = if ($coreAttestation.mode -eq 'integration' -and
                            $coreAttestation.integrationStage -eq 'hold') {
                        "CORE_DRIVER INTEGRATION_HELD graph=m4-$CoreGraph case=$([regex]::Escape($coreAttestation.integrationCase)) job=([0-9a-f-]{36}) sample_count=(\d+)"
                    } elseif ($coreAttestation.mode -eq 'integration' -and
                            $coreAttestation.integrationStage -eq 'resume') {
                        "CORE_DRIVER INTEGRATION_RECOVERED graph=m4-$CoreGraph case=$([regex]::Escape($coreAttestation.integrationCase)) .*sample_count=(\d+)"
                    } elseif ($coreAttestation.mode -eq 'integration') {
                        "CORE_DRIVER INTEGRATION_PASS graph=m4-$CoreGraph case=$([regex]::Escape($coreAttestation.integrationCase)) .*sample_count=(\d+)"
                    } elseif ($coreAttestation.mode -eq 'history-disabled') {
                        'CORE_DRIVER restored samples=(\d+)'
                    } else { 'CORE_DRIVER PASS .*sample_count=(\d+)' }
                    if ($stoppedLog -notmatch $samplePattern) {
                        throw 'Core restart source has no expected sample-count receipt'
                    }
                    $heldJob = if ($coreAttestation.integrationStage -eq 'hold') { [string]$Matches[1] } else { $null }
                    $sampleCount = [int]$Matches[$(if ($heldJob) { 2 } else { 1 })]
                    # Disabled profiling hides reads; it does not delete persisted history.
                    if ($coreAttestation.mode -eq 'profiling-disabled' -and
                            $null -ne $coreAttestation.expectedSamples) {
                        $sampleCount = [int]$coreAttestation.expectedSamples
                    }
                    $nativeAttestation = Get-Content -LiteralPath $stoppedNativeMarker -Raw | ConvertFrom-Json
                    $nativeAttestation.levelDatSha256 = (Get-FileHash -LiteralPath $stoppedLevel -Algorithm SHA256).Hash
                    $nativeAttestation.stopped = $true
                    $nativeAttestation | ConvertTo-Json -Depth 12 |
                        Set-Content -LiteralPath $stoppedNativeMarker -Encoding UTF8
                    if ($heldJob) {
                        $coreAttestation | Add-Member -NotePropertyName integrationStage -NotePropertyValue 'resume' -Force
                        $coreAttestation | Add-Member -NotePropertyName expectedJobId -NotePropertyValue $heldJob -Force
                        $coreAttestation | Add-Member -NotePropertyName expectedAddonSamples -NotePropertyValue $sampleCount -Force
                    } elseif ($coreAttestation.mode -ne 'integration') {
                        $coreAttestation | Add-Member -NotePropertyName expectedSamples -NotePropertyValue $sampleCount -Force
                    }
                    if ($coreAttestation.mode -notin @('profiling-disabled','history-disabled','integration')) {
                        $coreAttestation | Add-Member -NotePropertyName expectedResolvedIncidents -NotePropertyValue 1 -Force
                    }
                    [IO.File]::WriteAllText($stoppedCoreMarker,
                        ($coreAttestation | ConvertTo-Json -Depth 12), [Text.UTF8Encoding]::new($false))
                    [ordered]@{schema=1;world=$stoppedWorld;sourceWorld=$nativeWorld
                        cleanStop=$true;levelDatSha256=$nativeAttestation.levelDatSha256
                        nativeMarkerSha256=(Get-FileHash -LiteralPath $stoppedNativeMarker -Algorithm SHA256).Hash
                        coreMarkerSha256=(Get-FileHash -LiteralPath $stoppedCoreMarker -Algorithm SHA256).Hash
                        expectedSamples=$sampleCount;mode=$coreAttestation.mode
                        integrationGraph=$coreAttestation.integrationGraph;integrationCase=$coreAttestation.integrationCase
                        integrationStage=$coreAttestation.integrationStage;expectedJobId=$coreAttestation.expectedJobId
                        expectedAddonSamples=$coreAttestation.expectedAddonSamples} |
                        ConvertTo-Json -Depth 5 |
                        Set-Content -LiteralPath (Join-Path $report 'core-restart-source.json') -Encoding UTF8
                    }
                }
                $archiveStatus = 'archived'
                Assert-DedicatedPath $workspace -Tree | Out-Null
                $owner = Get-Content -LiteralPath $ownerPath -Raw | ConvertFrom-Json
                if ($owner.campaignId -cne $campaignId -or $owner.report -ine $report -or
                        $owner.server -ine $resolvedServer) { throw 'Temporary server workspace ownership changed before cleanup' }
                Remove-Item -LiteralPath $workspace -Recurse -Force
                if ($coreScenario -and !$CoreSeedOnly -and !$PlanOnly -and $runFailure -eq $null) {
                    if (!$corePassed -or !$coreClientIdentity -or
                            (Get-Content -LiteralPath (Join-Path $report 'server-stop.txt') -Raw).Trim() -cne 'clean') {
                        throw 'Core PASS receipt requires a completed driver and clean dedicated stop'
                    }
                    $archivedLog = Join-Path $archiveServer 'logs/latest.log'
                    if (!(Test-Path -LiteralPath $archivedLog -PathType Leaf)) {
                        throw 'Core PASS receipt requires an archived server log'
                    }
                    [ordered]@{target=$Target;headSha=$HeadSha;scenario=$Scenario;result='PASS'
                        artifacts=$artifacts;sourceMarker=$coreMarker.disposableWorldId
                        settingsCase=$CoreSettingsCase;settingsStage=$coreMarker.settingsStage
                        settingsLanguage=$(if($settingsScenario){$CoreSettingsLanguage}else{$null})
                        settingsModMenuSha256=$(if($CoreSettingsModMenuJar){(Get-FileHash -LiteralPath $CoreSettingsModMenuJar -Algorithm SHA256).Hash}else{$null})
                        settingsScreenshots=$(if($settingsScenario){@($expectedSettingsShots | ForEach-Object {
                            $file = Join-Path $report "core-client/evidence/$_"
                            [ordered]@{name=$_;sha256=(Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash}
                        })}else{@()})
                        integrationGraph=$coreMarker.integrationGraph;integrationCase=$coreMarker.integrationCase
                        timeRemovalProof=[bool]$TimeRemovalProof
                        clientPid=$coreClientIdentity.pid;clientStartedAt=$coreClientIdentity.startedAt
                        serverLogSha256=(Get-FileHash -LiteralPath $archivedLog -Algorithm SHA256).Hash} |
                        ConvertTo-Json -Depth 6 | Set-Content -LiteralPath (Join-Path $report 'core-driver-evidence.json') -Encoding UTF8
                }
            } else { $archiveStatus = 'no-server-tree' }
        }
    } catch {
        $archiveFailure = $_
        $archiveStatus = 'failed'
    }
    $receiptFailure = $null
    try {
        [ordered]@{schema=1;campaignId=$campaignId;workspace=$workspace;archiveServer=$archiveServer
            status=$archiveStatus;workspaceRetained=(Test-Path -LiteralPath $workspace)
            error=$(if($archiveFailure){$archiveFailure.Exception.Message}else{$null})} |
            ConvertTo-Json | Set-Content -LiteralPath (Join-Path $report 'connected-server-archive.json') -Encoding UTF8
    } catch { $receiptFailure = $_ }
    if ($archiveFailure -or $receiptFailure) {
        $reason = if ($runFailure) { "$($runFailure.Exception.Message); " } else { '' }
        $shutdown = if ($shutdownFailure) { "shutdown: $($shutdownFailure.Exception.Message); " } else { '' }
        $archiveError = if ($archiveFailure) { $archiveFailure.Exception.Message } else { '' }
        $receiptError = if ($receiptFailure) { "receipt: $($receiptFailure.Exception.Message)" } else { '' }
        throw "${reason}${shutdown}Temporary server archive/cleanup failed; workspace: $workspace (retained=$(Test-Path -LiteralPath $workspace)); $archiveError $receiptError"
    }
}
if ($runFailure -and $shutdownFailure) {
    throw "$($runFailure.Exception.Message); shutdown: $($shutdownFailure.Exception.Message)"
}
if ($runFailure) { throw $runFailure }
