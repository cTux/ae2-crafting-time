$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot
$runtimes = @(
    'ae2-crafting-time/src/testDriver1201/java/com/ctux/ae2craftingtime/testdriver/TestDriverRuntime.java',
    'ae2-crafting-time/26.1.2-neoforge/src/testDriver/java/com/ctux/ae2craftingtime/testdriver/TestDriverRuntime.java'
)
$platforms = @(
    'ae2-crafting-time/1.20.1-forge/src/testDriver/java/com/ctux/ae2craftingtime/testdriver/DriverPlatform.java',
    'ae2-crafting-time/1.20.1-fabric/src/testDriver/java/com/ctux/ae2craftingtime/testdriver/DriverPlatform.java',
    'ae2-crafting-time/1.21.1-neoforge/src/testDriver/java/com/ctux/ae2craftingtime/testdriver/DriverPlatform.java',
    'ae2-crafting-time/26.1.2-neoforge/src/testDriver/java/com/ctux/ae2craftingtime/testdriver/DriverPlatform.java'
)
$mixinConfigs = @(
    'ae2-crafting-time/src/testDriver1201/resources/ae2craftingtime_test_driver.mixins.json',
    'ae2-crafting-time/1.21.1-neoforge/src/testDriver/resources/ae2craftingtime_test_driver.mixins.json',
    'ae2-crafting-time/26.1.2-neoforge/src/testDriver/resources/ae2craftingtime_test_driver.mixins.json'
)
$accessor = 'ae2-crafting-time/src/testDriver1201/java/com/ctux/ae2craftingtime/testdriver/mixin/JoinMultiplayerScreenAccessor.java'
$scenario = 'ae2-crafting-time/src/testDriver1201/java/com/ctux/ae2craftingtime/testdriver/CpuListTtcScenario.java'

foreach ($relative in $runtimes) {
    $text = Get-Content -LiteralPath (Join-Path $root $relative) -Raw
    if ($text -notmatch 'initialDedicatedParent = DriverPlatform\.prepareInitialDedicatedConnect\(minecraft\)' -or
        $text -notmatch 'minecraft\.screen == initialDedicatedParent' -or
        $text -notmatch 'connectInitialDedicatedServer\(\s*initialDedicatedParent,') {
        throw "Initial dedicated connection does not use the prepared multiplayer screen callback: $relative"
    }
}

foreach ($relative in $platforms) {
    $text = Get-Content -LiteralPath (Join-Path $root $relative) -Raw
    if ($text -notmatch 'new net\.minecraft\.client\.gui\.screens\.multiplayer\.JoinMultiplayerScreen\(' -or
        $text -notmatch 'minecraft\.setScreen\(multiplayer\)' -or
        $text -notmatch 'JoinMultiplayerScreenAccessor\)\s+multiplayer' -or
        $text -notmatch 'ae2craftingtime_test_driver\$setEditingServer\(server\)' -or
        $text -notmatch 'ae2craftingtime_test_driver\$directJoinCallback\(true\)' -or
        $text -notmatch 'static double blockInteractionRange\(') {
        throw "Platform does not invoke the initialized multiplayer screen direct-join callback: $relative"
    }
}

$fabricPlatform = Get-Content -LiteralPath (Join-Path $root $platforms[1]) -Raw
if ($fabricPlatform -notmatch 'CompletableFuture\.delayedExecutor\(\s*1,\s*java\.util\.concurrent\.TimeUnit\.SECONDS\)' -or
    $fabricPlatform -notmatch '\(\)\s*->\s*minecraft\.execute\(\s*\(\)\s*->\s*connectServer\(') {
    throw 'Fabric reconnect does not wait for the dedicated server to finish the prior disconnect'
}

$accessorText = Get-Content -LiteralPath (Join-Path $root $accessor) -Raw
if ($accessorText -notmatch '@Accessor\("editingServer"\)' -or
    $accessorText -notmatch '@Invoker\("directJoinCallback"\)') {
    throw 'Multiplayer screen accessor does not expose the direct-join callback contract'
}

foreach ($relative in $mixinConfigs) {
    $config = Get-Content -LiteralPath (Join-Path $root $relative) -Raw | ConvertFrom-Json
    if ($config.client -notcontains 'JoinMultiplayerScreenAccessor') {
        throw "Test-driver mixin config does not register the multiplayer screen accessor: $relative"
    }
    foreach ($mixin in @('RecurrentNativePlanMixin', 'RecurrentPacketMixin')) {
        if ($config.client -notcontains $mixin) {
            throw "Test-driver mixin config does not register recurrent-plan observer ${mixin}: $relative"
        }
    }
}

$scenarioText = Get-Content -LiteralPath (Join-Path $root $scenario) -Raw
$openTerminal = [regex]::Match($scenarioText,
    '(?s)private void openTerminal\(.*?DriverPlatform\.blockInteractionRange\(minecraft\).*?distanceToSqr\(.*?return;.*?opening = true;')
if (!$openTerminal.Success) {
    throw 'Connected CPU-list terminal interaction does not wait for the server teleport to reach the client'
}

Write-Host 'Connected dedicated driver direct-join callback contract passed'
