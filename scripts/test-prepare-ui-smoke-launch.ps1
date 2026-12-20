$ErrorActionPreference = 'Stop'
$temp = Join-Path ([IO.Path]::GetTempPath()) ('ae2ct-native-' + [guid]::NewGuid().ToString('N'))
$scripts = Join-Path $temp 'scripts'
$bundle = Join-Path $temp 'bundle'
$runtime = Join-Path $temp 'build/ui-smoke/test/runtime'
$evidence = Join-Path $temp 'evidence'
New-Item -ItemType Directory -Path $scripts, "$bundle/mods", $evidence -Force | Out-Null
Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'prepare-ui-smoke-launch.ps1') -Destination $scripts
Set-Content (Join-Path $scripts 'get-java-home.ps1') 'param([int]$Major); if ($Major -notin @(17,21)) { throw "wrong Java" }; "C:\Java$Major"'
try {
    $profile = @{schema=1;target='1.20.1-forge';profile='compatible';java=17;loader='47.4.10';dependencyMode='base'}
    $profile | ConvertTo-Json | Set-Content "$bundle/profile.json"
    Set-Content "$bundle/mods/mod.jar" 'unchanged artifact'
    '["mod.jar"]' | Set-Content "$bundle/mods/.ae2-crafting-time-run-mods.json"
    $launch = @{target='1.20.1-forge';java=17;guest=(Join-Path $temp 'prepared');arguments=@('-Xmx1G','-Dae2craftingtime.test.world=old',
        '-cp','C:\Native Loader\client.jar','example.Client','--version','1.20.1-forge-47.4.10',
        '--username','PreparedPlayer','--uuid','0123456789abcdef0123456789abcdef',
        '--gameDir','C:\Old Game','--quickPlaySingleplayer','old')}
    $manifest = Join-Path $temp 'launch.json'
    $launch | ConvertTo-Json | Set-Content $manifest
    $parameters = @{LaunchManifest=$manifest;BundleDirectory=$bundle;RuntimeDirectory=$runtime;Target='1.20.1-forge'
        Profile='compatible';Scenario='delayed-status';World=('ae2ct-'+'a'*32);Evidence=$evidence}
    $prepared = & (Join-Path $scripts 'prepare-ui-smoke-launch.ps1') @parameters
    if ($prepared.executable -ne 'C:\Java17\bin\java.exe') { throw 'Wrong Java executable' }
    $arguments = Get-Content (Join-Path $runtime 'ui-smoke-java.args') -Raw
    if ($arguments.Contains('old') -or $arguments.Contains('-Xmx1G') -or -not $arguments.Contains('-Xmx8G') -or
            -not $arguments.Contains('scenario=delayed-status') -or -not $arguments.Contains('C:\\Native Loader\\client.jar')) {
        throw 'Native launch lost the installed classpath or retained previous run arguments'
    }
    if ((Get-Content "$runtime/mods/mod.jar" -Raw) -ne (Get-Content "$bundle/mods/mod.jar" -Raw)) { throw 'Artifact changed during staging' }
    if (!$arguments.Contains('PreparedPlayer') -or !$arguments.Contains('0123456789abcdef0123456789abcdef')) {
        throw 'Ordinary launch identity was changed'
    }
    $book = Join-Path $temp 'm1-book.dat'
    [IO.File]::WriteAllBytes($book, [byte[]](31, 139, 8, 0))
    $parameters.Scenario = 'guide-engine'
    $parameters.World = 'ae2-crafting-time'
    & (Join-Path $scripts 'prepare-ui-smoke-launch.ps1') @parameters -GuidePhase removed-restart -GuideBook $book -GuideLocale uk_ua -GuideWorldId ('a' * 32) | Out-Null
    $guideArguments = Get-Content (Join-Path $runtime 'ui-smoke-java.args') -Raw
    if (!$guideArguments.Contains('guidePhase=removed-restart') -or
            !$guideArguments.Contains('guideLocale=uk_ua') -or
            !$guideArguments.Contains('guideBook=') -or
            !$guideArguments.Contains(('guideWorldId=' + ('a' * 32))) -or
            !$guideArguments.Contains('scenario=guide-engine')) {
        throw 'Guide preservation launch lost bounded phase, source stack or locale'
    }
    $rejectedGuide = $false
    try {
        & (Join-Path $scripts 'prepare-ui-smoke-launch.ps1') @parameters -GuidePhase removed-restart -GuideBook (Join-Path $temp 'missing.dat') -GuideLocale uk_ua -GuideWorldId ('a' * 32) | Out-Null
    } catch { $rejectedGuide = $_.Exception.Message -like '*Guide engine requires*' }
    if (!$rejectedGuide) { throw 'Guide launch accepted a missing M1 stack' }
    $parameters.Scenario = 'delayed-status'
    $parameters.World = ('ae2ct-'+'a'*32)
    $rejectedGuide = $false
    try {
        & (Join-Path $scripts 'prepare-ui-smoke-launch.ps1') @parameters -GuidePhase import -GuideBook $book -GuideLocale en_us | Out-Null
    } catch { $rejectedGuide = $_.Exception.Message -like '*Guide launch options require*' }
    if (!$rejectedGuide) { throw 'Ordinary scenario accepted Guide launch options' }
    $parameters.Scenario = 'monitor-engine'
    $parameters.World = 'monitor-abcdef123456'
    & (Join-Path $scripts 'prepare-ui-smoke-launch.ps1') @parameters -MonitorCase minimal | Out-Null
    $monitorArgs = Get-Content (Join-Path $runtime 'ui-smoke-java.args') -Raw
    if (!$monitorArgs.Contains('ae2issuesmonitor.test.case=minimal') -or
            !$monitorArgs.Contains('--quickPlaySingleplayer'))
        { throw 'Isolated Monitor case was not prepared' }
    & (Join-Path $scripts 'prepare-ui-smoke-launch.ps1') @parameters -MonitorCase privacy `
        -Role beta -OfflineName Ae2ctBeta -OfflineUuid fb410ed6b38c4d06b76d47ec97aaaadd `
        -DedicatedAddress '127.0.0.1:25930' -ControlDirectory (Join-Path $temp 'monitor-control') `
        -MonitorServerOutput (Join-Path $temp 'monitor-server') | Out-Null
    $monitorArgs = Get-Content (Join-Path $runtime 'ui-smoke-java.args') -Raw
    if (!$monitorArgs.Contains('--quickPlayMultiplayer') -or !$monitorArgs.Contains('127.0.0.1:25930') -or
            !$monitorArgs.Contains('ae2issuesmonitor.test.serverOutput='))
        { throw 'Connected Monitor role lost its private server identity' }
    $parameters.Scenario = 'delayed-status'
    $parameters.World = ('ae2ct-'+'a'*32)
    $rejectedMonitor = $false
    try { & (Join-Path $scripts 'prepare-ui-smoke-launch.ps1') @parameters -MonitorCase minimal | Out-Null }
    catch { $rejectedMonitor = $_.Exception.Message -like '*Monitor options require*' }
    if (!$rejectedMonitor) { throw 'Unrelated scenario accepted Monitor options' }
    $parameters.Scenario = 'recurrent-plan'
    & (Join-Path $scripts 'prepare-ui-smoke-launch.ps1') @parameters -Role alpha -OfflineName Ae2ctAlpha `
        -OfflineUuid 446b6d0ccadd3e57baf699d70f01a628 -DedicatedAddress '127.0.0.1:25565' `
        -ControlDirectory (Join-Path $temp 'roles') | Out-Null
    $roleArguments = Get-Content (Join-Path $runtime 'ui-smoke-java.args') -Raw
    if (!$roleArguments.Contains('Ae2ctAlpha') -or $roleArguments.Contains('PreparedPlayer')) { throw 'Role identity was not replaced' }
    $parameters.Scenario = 'stored-variant-plan'
    & (Join-Path $scripts 'prepare-ui-smoke-launch.ps1') @parameters -Role alpha -OfflineName Ae2ctAlpha `
        -OfflineUuid 446b6d0ccadd3e57baf699d70f01a628 -DedicatedAddress '127.0.0.1:25565' `
        -ControlDirectory (Join-Path $temp 'roles') | Out-Null
    if (!(Get-Content (Join-Path $runtime 'ui-smoke-java.args') -Raw).Contains('scenario=stored-variant-plan')) {
        throw 'Bounded stored-variant connected launch was not prepared'
    }
    $parameters.Scenario = 'crafting-suspension'
    foreach ($role in @('alpha', 'beta')) {
        $name = if ($role -eq 'alpha') { 'Ae2ctAlpha' } else { 'Ae2ctBeta' }
        $uuid = if ($role -eq 'alpha') { '446b6d0ccadd3e57baf699d70f01a628' } else { 'fb410ed6b38c4d06b76d47ec97aaaadd' }
        & (Join-Path $scripts 'prepare-ui-smoke-launch.ps1') @parameters -Role $role -OfflineName $name `
            -OfflineUuid $uuid -DedicatedAddress '127.0.0.1:25565' -ControlDirectory (Join-Path $temp $role) `
            -ResourceFixtureId ('c' * 32) -HeadSha ('a' * 40) -GraphIdentity ('b' * 64) -SuspensionReload | Out-Null
        $roleArguments = Get-Content (Join-Path $runtime 'ui-smoke-java.args') -Raw
        if ([regex]::Matches($roleArguments, '--username').Count -ne 1 -or
                [regex]::Matches($roleArguments, '--uuid').Count -ne 1 -or
                !$roleArguments.Contains($name) -or !$roleArguments.Contains($uuid) -or
                !$roleArguments.Contains('-Xmx8G') -or !$roleArguments.Contains('suspensionReload=true')) {
            throw 'Suspension launch lost its distinct role identity, heap or reload phase'
        }
    }
    $parameters.Scenario = 'recurrent-plan'
    foreach ($invalid in @(
        @{name='OtherPlayer';uuid='446b6d0ccadd3e57baf699d70f01a628';address='127.0.0.1:25565'},
        @{name='Ae2ctAlpha';uuid='0123456789abcdef0123456789abcdef';address='127.0.0.1:25565'},
        @{name='Ae2ctAlpha';uuid='446b6d0ccadd3e57baf699d70f01a628';address='192.0.2.1:25565'})) {
        $refusedRole = $false
        try {
            & (Join-Path $scripts 'prepare-ui-smoke-launch.ps1') @parameters -Role alpha -OfflineName $invalid.name `
                -OfflineUuid $invalid.uuid -DedicatedAddress $invalid.address -ControlDirectory (Join-Path $temp 'roles') | Out-Null
        } catch { $refusedRole = $_.Exception.Message -like '*bounded offline identity*' }
        if (!$refusedRole) { throw 'Unbounded or mismatched recurrent role was accepted' }
    }
    $parameters.Scenario = 'delayed-status'
    $continuation = Join-Path $evidence 'cpu-list-continuation.json'
    Set-Content -LiteralPath $continuation -Value '{"schema":1,"phase":"relaunch-ready"}'
    & (Join-Path $scripts 'prepare-ui-smoke-launch.ps1') @parameters -ContinuationPath $continuation -CampaignId 'campaign-a' | Out-Null
    $continuedArguments = Get-Content (Join-Path $runtime 'ui-smoke-java.args') -Raw
    if (-not $continuedArguments.Contains('continuation=') -or -not $continuedArguments.Contains('campaign=campaign-a')) {
        throw 'Relaunch continuation and campaign identity were not passed to the second client'
    }
    $parameters.Scenario = 'standard-status-controls'
    & (Join-Path $scripts 'prepare-ui-smoke-launch.ps1') @parameters -CampaignId 'campaign-a' | Out-Null
    $statusArguments = Get-Content (Join-Path $runtime 'ui-smoke-java.args') -Raw
    if (!$statusArguments.Contains('statusRelaunch=true') -or $statusArguments.Contains('continuation=')) {
        throw 'Status phase one did not enable clean relaunch'
    }
    & (Join-Path $scripts 'prepare-ui-smoke-launch.ps1') @parameters -CampaignId 'campaign-a' -ContinuationPath $continuation | Out-Null
    $statusArguments = Get-Content (Join-Path $runtime 'ui-smoke-java.args') -Raw
    if (!$statusArguments.Contains('statusRelaunch=true') -or !$statusArguments.Contains('continuation=')) {
        throw 'Status phase two did not retain its continuation'
    }
    $parameters.Scenario = 'badge-background'
    & (Join-Path $scripts 'prepare-ui-smoke-launch.ps1') @parameters -CampaignId 'campaign-a' | Out-Null
    $badgeArguments = Get-Content (Join-Path $runtime 'ui-smoke-java.args') -Raw
    if (!$badgeArguments.Contains('badgeRelaunch=true') -or $badgeArguments.Contains('continuation=')) {
        throw 'Badge phase one did not enable clean relaunch'
    }
    & (Join-Path $scripts 'prepare-ui-smoke-launch.ps1') @parameters -CampaignId 'campaign-a' -ContinuationPath $continuation | Out-Null
    $badgeArguments = Get-Content (Join-Path $runtime 'ui-smoke-java.args') -Raw
    if (!$badgeArguments.Contains('badgeRelaunch=true') -or !$badgeArguments.Contains('continuation=')) {
        throw 'Badge phase two did not retain its continuation'
    }
    $parameters.Scenario = 'cpu-list-total-ttc'
    $resumed = & (Join-Path $scripts 'prepare-ui-smoke-launch.ps1') @parameters -ContinuationPath $continuation `
        -CampaignId 'campaign-a' -ResumeOnly
    $resumeArguments = Get-Content (Join-Path $runtime 'ui-smoke-java.args') -Raw
    if (-not $resumeArguments.Contains('resumeOnly=true') -or $resumed.finalApproval -ne $false) {
        throw 'Resume-only launch was not marked as diagnostic and non-final'
    }
    $parameters.Scenario = 'delayed-status'
    & (Join-Path $scripts 'prepare-ui-smoke-launch.ps1') @parameters -Interactive | Out-Null
    if (-not (Get-Content (Join-Path $runtime 'ui-smoke-java.args') -Raw).Contains('interactive=true')) { throw 'Interactive mode was discarded' }
    & (Join-Path $scripts 'prepare-ui-smoke-launch.ps1') @parameters -ProjectId rxYaglEe | Out-Null
    if (-not (Get-Content (Join-Path $runtime 'ui-smoke-java.args') -Raw).Contains('advancedStatus=true')) { throw 'AdvancedAE status mode was discarded' }
    $control = Join-Path $temp 'connected-control'
    & (Join-Path $scripts 'prepare-ui-smoke-launch.ps1') @parameters -DedicatedAddress '127.0.0.1:25565' -ControlDirectory $control | Out-Null
    $connectedArguments = Get-Content (Join-Path $runtime 'ui-smoke-java.args') -Raw
    if (-not $connectedArguments.Contains('connectedDedicated=true') -or
            -not $connectedArguments.Contains('dedicatedAddress=127.0.0.1:25565') -or
            $connectedArguments.Contains('--quickPlayMultiplayer') -or
            $connectedArguments.Contains('--quickPlaySingleplayer')) {
        throw 'Connected dedicated launch did not defer connection until the test driver is ready'
    }
    $parameters.Scenario = 'craft-plan'
    $coreObservation = @{DedicatedAddress='127.0.0.1:25565';ObservationMode=$true;ClientInstalled=$true
        ObservationFile=(Join-Path $evidence 'core-observation.json');ConnectionEpoch='core-a'
        ProductionSha256=('a' * 64);DriverSha256=('b' * 64)}
    & (Join-Path $scripts 'prepare-ui-smoke-launch.ps1') @parameters @coreObservation -CoreDeferredConnect | Out-Null
    $coreArguments = Get-Content (Join-Path $runtime 'ui-smoke-java.args') -Raw
    if (!$coreArguments.Contains('ae2craftingcore.test.deferredConnect=127.0.0.1:25565') -or
            $coreArguments.Contains('--quickPlayMultiplayer')) {
        throw 'Forge Core observation did not defer its one loopback connect'
    }
    $rejectedCore = $false
    try {
        $invalidCoreObservation = $coreObservation.Clone()
        $invalidCoreObservation.DedicatedAddress = '192.0.2.1:25565'
        & (Join-Path $scripts 'prepare-ui-smoke-launch.ps1') @parameters @invalidCoreObservation `
            -CoreDeferredConnect | Out-Null
    } catch { $rejectedCore = $_.Exception.Message -like '*Core deferred connect*' }
    if (!$rejectedCore) { throw 'Core deferred connect accepted a non-loopback address' }
    $parameters.Scenario = 'debug-engine'
    $parameters.World = 'debug-abcdef123456'
    $debugRole = @{DedicatedAddress='127.0.0.1:25930';ControlDirectory=(Join-Path $temp 'debug-control')
        Role='alpha';OfflineName='Ae2ctAlpha';OfflineUuid='446b6d0ccadd3e57baf699d70f01a628'}
    & (Join-Path $scripts 'prepare-ui-smoke-launch.ps1') @parameters @debugRole -DebugCase full | Out-Null
    $debugArgs = Get-Content (Join-Path $runtime 'ui-smoke-java.args') -Raw
    if (!$debugArgs.Contains('ae2craftingdebug.test.case=full') -or
            !$debugArgs.Contains('ae2craftingcore.test.deferredConnect=127.0.0.1:25930') -or
            $debugArgs.Contains('--quickPlayMultiplayer'))
        { throw 'Forge Debug case lost its bounded deferred loopback launch' }
    foreach ($pair in @('time','time-guide','time-monitor','time-debug','guide-debug','monitor-debug')) {
        & (Join-Path $scripts 'prepare-ui-smoke-launch.ps1') @parameters @debugRole -DebugCase $pair | Out-Null
        $pairArgs = Get-Content (Join-Path $runtime 'ui-smoke-java.args') -Raw
        if (!$pairArgs.Contains("ae2craftingdebug.test.case=$pair") -or
                !$pairArgs.Contains('ae2craftingcore.test.deferredConnect=127.0.0.1:25930') -or
                $pairArgs.Contains('--quickPlayMultiplayer')) {
            throw "M10 Debug pair $pair lost its exact bounded launch"
        }
    }
    $parameters.World = 'wrong-world'
    $rejectedDebug = $false
    try { & (Join-Path $scripts 'prepare-ui-smoke-launch.ps1') @parameters @debugRole -DebugCase full | Out-Null }
    catch { $rejectedDebug = $_.Exception.Message -like '*Debug engine requires*' }
    if (!$rejectedDebug) { throw 'Debug case accepted an unmarked world name' }
    $parameters.World = 'debug-abcdef123456'
    $rejectedContract = $false
    try { & (Join-Path $scripts 'prepare-ui-smoke-launch.ps1') @parameters @debugRole `
            -DebugCase debug -DebugContract advanced_ae | Out-Null }
    catch { $rejectedContract = $_.Exception.Message -like '*reviewed NeoForge*' }
    if (!$rejectedContract) { throw 'Debug contract projection accepted the wrong target' }
    $parameters.Scenario = 'craft-plan'
    $parameters.World = ('ae2ct-'+'a'*32)
    $profile.target = '1.21.1-neoforge'; $profile.java = 21; $profile.loader = '21.1.238'
    $profile | ConvertTo-Json | Set-Content "$bundle/profile.json"
    $launch.target = '1.21.1-neoforge'; $launch.java = 21; $launch.arguments[[Array]::IndexOf($launch.arguments, '--version') + 1] = '1.21.1-21.1.238'
    $launch | ConvertTo-Json | Set-Content $manifest
    $parameters.Target = '1.21.1-neoforge'
    $config = Join-Path $runtime 'config/fml.toml'
    $template = Join-Path $launch.guest 'config/fml.toml'
    New-Item -ItemType Directory -Path (Split-Path $config) -Force | Out-Null
    New-Item -ItemType Directory -Path (Split-Path $template) -Force | Out-Null
    $configBytes = [byte[]](0, 1, 2, 255)
    $templateBytes = [byte[]](4, 5, 6, 255)
    [IO.File]::WriteAllBytes($config, $configBytes)
    [IO.File]::WriteAllBytes($template, $templateBytes)
    & (Join-Path $scripts 'prepare-ui-smoke-launch.ps1') @parameters | Out-Null
    if (Compare-Object $templateBytes ([IO.File]::ReadAllBytes($config)) -SyncWindow 0) { throw 'Version-matched FML config was not staged' }
    if (Compare-Object $configBytes ([IO.File]::ReadAllBytes((Join-Path $evidence 'fml-prelaunch.toml'))) -SyncWindow 0) {
        throw 'Pre-launch FML config evidence changed bytes'
    }
    Remove-Item -LiteralPath $config -Force
    & (Join-Path $scripts 'prepare-ui-smoke-launch.ps1') @parameters | Out-Null
    if (-not (Test-Path -LiteralPath (Join-Path $evidence 'fml-prelaunch.absent')) -or
            (Test-Path -LiteralPath (Join-Path $evidence 'fml-prelaunch.toml'))) { throw 'Missing pre-launch FML config was not recorded' }
    if (Compare-Object $templateBytes ([IO.File]::ReadAllBytes($config)) -SyncWindow 0) { throw 'Missing runtime FML config was not initialized from the prepared loader' }
    $profile.target = '1.20.1-forge'; $profile.java = 17; $profile.loader = '47.4.10'
    $profile | ConvertTo-Json | Set-Content "$bundle/profile.json"
    $launch.target = '1.20.1-forge'; $launch.java = 17; $launch.arguments[[Array]::IndexOf($launch.arguments, '--version') + 1] = '1.20.1-forge-47.4.10'
    $launch | ConvertTo-Json | Set-Content $manifest
    $parameters.Target = '1.20.1-forge'
    function Assert-Rejected([string]$expected) {
        try { & (Join-Path $scripts 'prepare-ui-smoke-launch.ps1') @parameters | Out-Null }
        catch { if ($_.Exception.Message -like "*$expected*") { return }; throw }
        throw "Accepted invalid native setup: $expected"
    }
    $parameters.RuntimeDirectory = Join-Path $temp 'unowned'
    Assert-Rejected 'allowed runtime root'
    $parameters.RuntimeDirectory = $runtime
    $parameters.Target = '1.20.1-fabric'
    Assert-Rejected 'mismatch'
    $parameters.Target = '1.20.1-forge'
    $profile.loader = '47.9.9'
    $profile | ConvertTo-Json | Set-Content "$bundle/profile.json"
    Assert-Rejected 'Prepared loader'
    $profile.loader = '47.4.10'
    $profile | ConvertTo-Json | Set-Content "$bundle/profile.json"
    '["../escape.jar"]' | Set-Content "$bundle/mods/.ae2-crafting-time-run-mods.json"
    Assert-Rejected 'Invalid bundle filename'
    Write-Host 'Native artifact launcher checks passed'
} finally {
    $resolved = [IO.Path]::GetFullPath($temp)
    if ($resolved.StartsWith([IO.Path]::GetFullPath([IO.Path]::GetTempPath()), [StringComparison]::OrdinalIgnoreCase)) {
        Remove-Item -LiteralPath $resolved -Recurse -Force
    }
}
