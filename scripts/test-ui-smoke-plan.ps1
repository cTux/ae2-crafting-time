$ErrorActionPreference = 'Stop'
$temp = Join-Path ([IO.Path]::GetTempPath()) ('ae2ct-plan-' + [guid]::NewGuid().ToString('N'))
$planner = Join-Path $PSScriptRoot 'get-ui-smoke-plan.ps1'
New-Item -ItemType Directory -Path $temp | Out-Null
function Invoke-FixtureGit([string[]]$Arguments) {
    & git -C $temp @Arguments | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "Fixture Git failed: $Arguments" }
}
function Put([string]$Path, [string]$Text) {
    $file = Join-Path $temp $Path
    New-Item -ItemType Directory -Path (Split-Path $file) -Force | Out-Null
    [IO.File]::WriteAllText($file, $Text, [Text.UTF8Encoding]::new($false))
}
function Plan { & $planner -Changed -BaseRef baseline -Repository $temp }
function Assert([bool]$Condition, [string]$Message) { if (!$Condition) { throw $Message } }
function Reject([scriptblock]$Action, [string]$Message) {
    $failed = $false
    try { & $Action | Out-Null } catch { $failed = $true }
    Assert $failed $Message
}
function Clean {
    Invoke-FixtureGit @('reset','--hard','baseline')
    # Git clean is confined to this newly created disposable repository.
    Invoke-FixtureGit @('clean','-fd')
}
try {
    Invoke-FixtureGit @('init','-b','main')
    Invoke-FixtureGit @('config','user.name','Smoke plan test')
    Invoke-FixtureGit @('config','user.email','smoke-test@example.invalid')
    Invoke-FixtureGit @('config','core.hooksPath','disabled-hooks')
    Invoke-FixtureGit @('config','core.protectNTFS','false')
    Put 'README.md' 'baseline'
    $lang = 'ae2-crafting-time/resources/assets/ae2craftingtime/lang/en_us.json'
    Put $lang '{"text.ae2craftingtime.ttc_delayed":"DELAYED","other":"value"}'
    Put 'ae2-crafting-time/1.20.1-forge/src/main/Old.java' 'old'
    Invoke-FixtureGit @('add','.')
    Invoke-FixtureGit @('commit','-m','fixture')
    Invoke-FixtureGit @('tag','baseline')
    Assert ((Plan).result -eq 'NOT_REQUIRED') 'Empty diff must not launch'
    # Git can contain names that Windows cannot materialize. Use the index so
    # this exercises actual NUL-delimited Git output on Windows as well.
    $blob = & git -C $temp rev-parse baseline:README.md
    $newlinePath = "unknown`nline.java"
    Invoke-FixtureGit @('-c','core.protectNTFS=false','update-index','--add','--cacheinfo',"100644,$blob,$newlinePath")
    $newlinePlan = Plan
    Assert ($newlinePlan.targets.Count -eq 4) 'Newline filename must select all targets'
    Assert ($newlinePath -cin $newlinePlan.changes.path) 'Newline filename must remain one exact path'
    Invoke-FixtureGit @('update-index','--force-remove','--',$newlinePath)
    Clean
    Put 'docs/new.md' 'docs'
    Put 'docs/StallDiagnostic.java' 'documented example'
    Put 'shared/src/test/java/Test.java' 'tests'
    Assert ((Plan).result -eq 'NOT_REQUIRED') 'Docs and tests require no runtime'
    Clean
    Put 'scripts/ui-smoke-impact.json' 'policy'
    Assert ((Plan).result -eq 'NOT_REQUIRED') 'Smoke selection policy requires planner checks, not runtime'
    Clean
    foreach ($pair in @(
        @('ae2-crafting-time/1.20.1-forge/src/main/New.java',1),
        @('ae2-crafting-core/1.20.1-common/src/main/java/Packet.java',2),
        @('ae2-crafting-time/neoforge-common/src/main/java/Packet.java',2),
        @('ae2-crafting-time/src/mc1201/java/Packet.java',3),
        @('ae2-crafting-time/src/mc2612/java/Packet.java',1),
        @('ae2-crafting-core/src/neoforge/java/Packet.java',2),
        @('ae2-crafting-time/src/testDriver1201/java/UnclassifiedScenario.java',4),
        @('ae2-crafting-time/src/testDriverAddons/java/Fixture.java',2),
        @('other/StallDiagnostic.java',4),
        @('unknown space ü.txt',4))) {
        Put $pair[0] 'changed'
        $plan = Plan
        Assert ($plan.targets.Count -eq $pair[1]) "Wrong ownership: $($pair[0])"
        Assert (@($plan.targets | Where-Object mode -ne 'full').Count -eq 0) 'Unknown runtime must widen'
        Clean
    }
    Put 'ae2-crafting-time/src/testDriver1201/java/com/ctux/ae2craftingtime/testdriver/NoSpaceScenario.java' 'shared fixture'
    $sharedFixture = Plan
    Assert ($sharedFixture.targets.Count -eq 3 -and '26.1.2-neoforge' -notin $sharedFixture.targets.target) 'Replaced fixture must exclude 26.1.2'
    Clean
    Put 'ae2-crafting-time/26.1.2-neoforge/src/testDriver/java/com/ctux/ae2craftingtime/testdriver/NoSpaceScenario.java' 'native fixture'
    $nativeFixture = Plan
    Assert ($nativeFixture.targets.Count -eq 1 -and $nativeFixture.targets[0].target -eq '26.1.2-neoforge') 'Native replacement must select only 26.1.2'
    Clean
    Put 'ae2-crafting-core/src/main/java/com/ctux/ae2craftingtime/core/CraftingSuspension.java' 'Forge-only native state'
    $suspensionCore = Plan
    Assert ($suspensionCore.targets.Count -eq 1 -and $suspensionCore.targets[0].target -eq '1.20.1-forge') 'Suspension core must own only Forge'
    Assert ($suspensionCore.targets[0].mode -eq 'focused' -and $suspensionCore.targets[0].cases.Count -eq 1 -and
            $suspensionCore.targets[0].cases[0] -eq 'crafting-suspension') 'Suspension core must select the focused case'
    Clean
    Put 'ae2-crafting-core/1.20.1-forge/src/main/java/com/ctux/ae2craftingtime/mc1201/mixin/CraftingSuspensionLogicMixin.java' 'native hook'
    $suspensionHook = Plan
    Assert ($suspensionHook.targets.Count -eq 1 -and $suspensionHook.targets[0].cases.Count -eq 1 -and
            $suspensionHook.targets[0].cases[0] -eq 'crafting-suspension') 'Forge suspension hook must select the focused case'
    Clean
    foreach ($fixture in @('StandardAe2Scenario','StandardCraftFixture','DedicatedCpuScenario',
            'CraftPlanScenario','DriverProgress','CpuListTtcControl')) {
        Put "ae2-crafting-time/src/testDriver1201/java/com/ctux/ae2craftingtime/testdriver/$fixture.java" 'suspension fixture'
        $fixturePlan = Plan
        Assert (@($fixturePlan.targets | Where-Object { $_.target -eq '1.20.1-forge' -and
                    'crafting-suspension' -cin $_.cases }).Count -eq 1) "$fixture must select Forge suspension"
        Assert (@($fixturePlan.targets | Where-Object { $_.target -ne '1.20.1-forge' -and
                    'crafting-suspension' -cin $_.cases }).Count -eq 0) "$fixture must not select suspension on other loaders"
        Clean
    }
    Reject { & "$PSScriptRoot/expand-ui-smoke-groups.ps1" -Target 1.20.1-fabric -Scenarios crafting-suspension } `
        'Fabric must reject the Forge-only suspension case'
    Reject { & "$PSScriptRoot/expand-ui-smoke-groups.ps1" -Target 26.1.2-neoforge -Scenarios crafting-suspension } `
        'NeoForge 26 must reject the Forge-only suspension case'
    Clean
    Put 'ae2-crafting-core/src/main/java/com/ctux/ae2craftingtime/core/StallDiagnostic.java' 'delayed'
    $plan = Plan
    Assert ($plan.targets.Count -eq 4) 'Dedicated delayed file must reach all targets'
    Assert (@($plan.targets | Where-Object { $_.graphs.Count -ne 1 }).Count -eq 0) 'Focused core cases must keep one compatible graph'
    Assert (@($plan.targets | Where-Object { $_.cases.Count -ne 1 -or $_.cases[0] -ne 'delayed-status' }).Count -eq 0) 'Dedicated file must narrow'
    Put 'ae2-crafting-time/1.20.1-forge/src/main/Packet.java' 'packet'
    $plan = Plan
    Assert (($plan.targets | Where-Object target -eq '1.20.1-forge').mode -eq 'full') 'Broad rule must dominate only its target'
    Assert (@($plan.targets | Where-Object mode -eq 'focused').Count -eq 3) 'Mixed changes must union'
    Clean
    foreach ($path in @(
            'ae2-crafting-time/src/main/java/com/ctux/ae2craftingtime/core/CpuTtcCache.java',
            'ae2-crafting-time/src/mcCommon/java/com/ctux/ae2craftingtime/mc1201/ClientStats.java',
            'ae2-crafting-time/src/testDriver1201/java/com/ctux/ae2craftingtime/testdriver/TestDriverRuntime.java',
            'ae2-crafting-time/src/testDriver1201/resources/ae2craftingtime_test_driver.mixins.json',
            'ae2-crafting-time/1.20.1-fabric/src/main/java/com/ctux/ae2craftingtime/mc1201/Ae2CraftingTimeClient.java',
            'ae2-crafting-time/1.20.1-forge/src/testDriver/java/com/ctux/ae2craftingtime/testdriver/DriverPlatform.java',
            'versions/1.21.1-neoforge/build.gradle',
            'ae2-crafting-time/26.1.2-neoforge/src/testDriver/java/com/ctux/ae2craftingtime/testdriver/TestDriverRuntime.java',
            'scripts/run-client.ps1',
            'scripts/ui-smoke-scheduled-java.ps1')) {
        Put $path 'cpu-list implementation boundary'
    }
    $cpuPlan = Plan
    Assert ($cpuPlan.targets.Count -eq 4) 'CPU-list feature must reach all four targets'
    Assert (@($cpuPlan.targets | Where-Object { $_.cases.Count -ne 1 -or $_.cases[0] -ne 'cpu-list-total-ttc' }).Count -eq 0) `
        'CPU-list feature must not add unrelated standard cases'
    Assert (@($cpuPlan.targets | Where-Object { $_.graphs.Count -ne 1 -or $_.graphs[0].id -ne 'primary' }).Count -eq 0) `
        'CPU-list feature must not add optional-addon graphs'
    Assert (@($cpuPlan.targets | Where-Object { !$_.graphs[0].baseOnly }).Count -eq 0) `
        'CPU-list primary graph must resolve only AE2 and the test driver'
    Clean
    foreach ($runner in @('run-connected-dedicated-ui-smoke','run-ui-smoke','prepare-ui-smoke-launch')) {
        Put "scripts/$runner.ps1" 'shared CPU-list and Forge suspension runner'
        $runnerPlan = Plan
        Assert ($runnerPlan.targets.Count -eq 4) "$runner must retain all CPU-list targets"
        Assert (@($runnerPlan.targets | Where-Object { $_.target -eq '1.20.1-forge' -and
                    @($_.cases).Count -eq 2 -and 'cpu-list-total-ttc' -cin $_.cases -and 'crafting-suspension' -cin $_.cases }).Count -eq 1) `
            "$runner must select both Forge cases"
        Assert (@($runnerPlan.targets | Where-Object { $_.target -ne '1.20.1-forge' -and
                    (@($_.cases).Count -ne 1 -or $_.cases[0] -cne 'cpu-list-total-ttc') }).Count -eq 0) `
            "$runner must not schedule Forge-only suspension on other targets"
        Clean
    }
    Put 'ae2-crafting-time/src/main/java/com/ctux/ae2craftingtime/core/CpuTtcCache.java' 'shared CPU-list change'
    Put 'scripts/run-connected-dedicated-ui-smoke.ps1' 'shared runner change'
    $mixedRunner = Plan
    Assert ($mixedRunner.targets.Count -eq 4 -and @($mixedRunner.targets | Where-Object {
                $_.target -eq '1.20.1-forge' -and @($_.cases).Count -eq 2 }).Count -eq 1) `
        'Mixed CPU-list and runner changes must keep Forge suspension scoped'
    Clean
    Put 'ae2-crafting-time/src/mcCommon/java/com/ctux/ae2craftingtime/mc1201/mixin/CraftingStatusTableRendererMixin.java' 'only delayed method changed'
    Assert ((Plan).targets[0].cases.Count -eq 13) 'Never narrow mixed renderers by keywords'
    Clean
    Put $lang '{"text.ae2craftingtime.ttc_delayed":"late","other":"value"}'
    Assert ((Plan).targets[0].cases[0] -eq 'delayed-status') 'English delayed value must narrow'
    $saved = Plan
    Put $lang '{"text.ae2craftingtime.ttc_delayed":"later","other":"value"}'
    Reject { & $planner -Changed -BaseRef baseline -Repository $temp -ExpectedFingerprint $saved.fingerprint } 'Changed local content must invalidate plan'
    Put $lang '{"text.ae2craftingtime.ttc_delayed":"late","other":"staged"}'
    Invoke-FixtureGit @('add','--',$lang)
    Put $lang '{"text.ae2craftingtime.ttc_delayed":"late","other":"value"}'
    Assert ((Plan).targets[0].mode -eq 'full') 'Index and worktree key changes must union'
    Clean
    Put $lang '{"text.ae2craftingtime.ttc_delayed":"DELAYED","text.ae2craftingtime.plan.recurrent":"Recurrent: %s","text.ae2craftingtime.plan.recurrent_hint":"Recurrent dependency","other":"value"}'
    $recurrentLanguage = Plan
    Assert (@($recurrentLanguage.targets | Where-Object { $_.cases.Count -ne 2 -or 'recurrent-plan' -notin $_.cases -or 'standard-plan-controls' -notin $_.cases }).Count -eq 0) `
        'English recurrent-plan labels must select only the recurrence matrix'
    Clean
    Put $lang '{"text.ae2craftingtime.ttc_delayed":"DELAYED","text.ae2craftingtime.plan.stored_variant":"Stored variant","text.ae2craftingtime.plan.stored_variant.explanation":"Saved data differs","text.ae2craftingtime.plan.stored_variant.suggestion":"Re-encode the pattern","other":"value"}'
    $variantLanguage = Plan
    Assert (@($variantLanguage.targets | Where-Object { $_.cases.Count -ne 3 -or 'stored-variant-plan' -notin $_.cases -or 'recurrent-plan' -notin $_.cases -or 'standard-plan-controls' -notin $_.cases }).Count -eq 0) `
        'English stored-variant labels must select variant and native-plan regressions'
    Clean
    Put $lang '{"text.ae2craftingtime.ttc_delayed":"DELAYED","text.ae2craftingtime.status.amounts":"%s","text.ae2craftingtime.status.amounts_legend":"A/C/S","config.ae2craftingtime.compactStatusAmounts":"Compact","other":"value"}'
    $amountLanguage = Plan
    Assert (@($amountLanguage.targets | Where-Object { $_.cases.Count -ne 1 -or $_.cases[0] -ne 'standard-status-controls' }).Count -eq 0) `
        'English compact-status labels must select only the status relaunch leaf'
    Clean
    $unicodeLanguage = '{"text.ae2craftingtime.ttc_delayed":"DELAYED","other":"value' + [char]0x2026 + '"}'
    Put $lang $unicodeLanguage
    Invoke-FixtureGit @('add','--',$lang)
    Invoke-FixtureGit @('commit','-m','UTF-8 language baseline')
    Put $lang ($unicodeLanguage.Replace('DELAYED','LATE'))
    $unicodePlan = & $planner -Changed -BaseRef HEAD -Repository $temp
    Assert (@($unicodePlan.targets | Where-Object { $_.cases.Count -ne 1 -or $_.cases[0] -ne 'delayed-status' }).Count -eq 0) 'Unchanged UTF-8 values must not broaden delayed selection'
    Assert ($unicodePlan.targets.Count -eq 4) 'UTF-8 delayed edit must select all targets'
    Clean
    foreach ($invalid in @('{', '{"key":"one","key":"two"}', '{"key":2}')) {
        Put $lang $invalid
        Reject { Plan } 'Malformed or duplicate language JSON must fail'
    }
    Clean
    Put $lang "{`n  `"other`": `"value`", `"text.ae2craftingtime.ttc_delayed`": `"DELAYED`"`n}"
    Assert ((Plan).result -eq 'NOT_REQUIRED') 'Language formatting must not select UI'
    Clean
    New-Item -ItemType Directory -Path (Join-Path $temp 'ae2-crafting-time/1.20.1-fabric/src/main') -Force | Out-Null
    Invoke-FixtureGit @('mv','ae2-crafting-time/1.20.1-forge/src/main/Old.java','ae2-crafting-time/1.20.1-fabric/src/main/Renamed.java')
    Assert ((Plan).targets.Count -eq 2) 'Cross-target rename must retain both owners'
    Clean
    Invoke-FixtureGit @('rm','ae2-crafting-time/1.20.1-forge/src/main/Old.java')
    Assert ((Plan).targets[0].target -eq '1.20.1-forge') 'Deleted path must retain ownership'
    Clean
    Put 'ae2-crafting-core/src/main/java/com/ctux/ae2craftingtime/core/StallDiagnostic.java' 'committed'
    Invoke-FixtureGit @('add','.')
    Invoke-FixtureGit @('commit','-m','changed')
    Assert ((Plan).targets[0].cases[0] -eq 'delayed-status') 'Committed change missing'
    $saved = Plan
    Invoke-FixtureGit @('commit','--allow-empty','-m','head change')
    Reject { & $planner -Changed -BaseRef baseline -Repository $temp -ExpectedFingerprint $saved.fingerprint } 'Changed HEAD must invalidate plan'
    Clean
    Reject { & $planner -Changed -BaseRef missing-ref -Repository $temp } 'Missing base must fail'
    Reject { & $planner -Changed -Repository $temp -Target '1.20.1-forge' } 'Changed target override must fail'
    Reject { & $planner -Changed -Repository $temp -Scenario delayed-status } 'Changed scenario override must fail'
    Reject { & $planner -Changed -Repository $temp -Latest } 'Changed latest override must fail'
    Reject { & $planner -Interactive -Repository $temp -Target '1.20.1-forge' -Scenario standard-ae2 } 'Interactive group must fail'
    $manual = & $planner -Repository $temp -Target '1.20.1-forge' -Scenario delayed-status
    Assert ($manual.mode -eq 'manual' -and $manual.targets.Count -eq 1) 'Manual scope must remain labelled manual'
    $chance = & $planner -Repository $temp -Target '1.20.1-forge' -Scenario chance-output-status
    Assert ($chance.targets.Count -eq 1 -and $chance.targets[0].graphs[0].projectId[0] -eq 'IiATswDj' `
        -and !$chance.targets[0].graphs[0].baseOnly) 'Chance fixture must select the pinned Mekanism graph'
    Reject { & $planner -Repository $temp -Target '1.20.1-forge' -Scenario chance-output-status -BaseOnly } `
        'Chance fixture must reject base-only graph'
    Reject { & $planner -Repository $temp -Target '1.20.1-forge' -Scenario chance-output-status -ProjectId rxYaglEe } `
        'Chance fixture must reject graphs without Mekanism'
    Reject { & $planner -Repository $temp -Target '1.20.1-forge' -Scenario chance-output-status -Latest } `
        'Chance fixture must reject unpinned latest recipe graph'
    $full = & $planner -Repository $temp
    $forgeGraphs = @($full.targets[0].graphs)
    $advancedGraphs = @($full.targets.graphs | Where-Object id -eq 'rxYaglEe')
    Assert ($forgeGraphs.Count -eq 6 -and $forgeGraphs[2].cases.Count -eq 2) 'Full Forge must schedule relaunch and newest-adapter graphs separately'
    $aelisGraph = @($forgeGraphs | Where-Object id -eq '1665696')
    Assert ($aelisGraph.Count -eq 1 -and $aelisGraph[0].profile -eq 'compatible' -and @($aelisGraph[0].cases)[0] -eq 'aelis-plan') 'AELIS must use its pinned focused fixture'
    foreach ($entry in $full.targets) {
        $statusGraphs = @($entry.graphs | Where-Object { 'standard-status-controls' -cin $_.cases })
        $expectedStatusGraphs = if ($entry.target -eq '1.21.1-neoforge') { 2 } else { 1 }
        Assert ($statusGraphs.Count -eq $expectedStatusGraphs -and @($statusGraphs | Where-Object { $_.cases.Count -ne 1 }).Count -eq 0) `
            'Status relaunch must run outside suites'
    }
    $statusOnly = & $planner -Repository $temp -Target '1.20.1-forge' -Scenario standard-status-controls
    Assert ($statusOnly.targets[0].graphs.Count -eq 1) 'Focused status relaunch must not duplicate its graph'
    Assert (!$statusOnly.targets[0].graphs[0].baseOnly) 'Focused status relaunch must use the prepared compatible catalogue'
    Assert (!$forgeGraphs[0].baseOnly) 'Full Forge primary graph must install dependencies for direct addon cases'
    Assert (@($forgeGraphs | Where-Object { $_.baseOnly -and $_.cases.Count -eq 1 -and $_.cases[0] -eq 'cpu-list-total-ttc' }).Count -eq 1) `
        'Full Forge must isolate the CPU-list relaunch in one base-only graph'
    $tree = & $planner -Repository $temp -Target '1.20.1-forge' -Scenario 'crafting-tree-screen'
    Assert (!$tree.targets[0].graphs[0].baseOnly) 'Direct addon UI scenario must install its dependency catalogue'
    Assert ($advancedGraphs.Count -eq 3 -and @($advancedGraphs | Where-Object { $_.cases.Count -ne 5 }).Count -eq 0) 'AdvancedAE must repeat all provider status leaves on three targets'
    Assert ($full.targets[0].cases.Count -eq 43) 'Expanded Forge suite must contain 43 leaves'
    Assert ($full.targets[1].cases.Count -eq 26 -and 'ae2networkanalyser-screen' -cin $full.targets[1].cases) `
        'Expanded Fabric suite must contain 26 leaves including Network Analyser'
    Assert ($full.targets[2].cases.Count -eq 46 -and 'data-energistics-cpu' -cin $full.targets[2].cases -and
            'ae2networkanalyser-screen' -cin $full.targets[2].cases -and
            'ae2things-cpu' -cin $full.targets[2].cases -and
            'data-energistics-trinity-cpu' -cin $full.targets[2].cases -and
            'data-energistics-trinity-counted-cpu' -cin $full.targets[2].cases -and
            'data-energistics-trinity-cancel-cpu' -cin $full.targets[2].cases -and
            'data-energistics-trinity-global-option-cpu' -cin $full.targets[2].cases -and
            'data-energistics-trinity-provider-cpu' -cin $full.targets[2].cases -and
            'data-energistics-trinity-admission-cpu' -cin $full.targets[2].cases -and
            'omnisequence-cpu' -cnotin $full.targets[2].cases -and
            'neoeco-cpu' -cnotin $full.targets[2].cases -and
            @($full.targets[2].graphs | Where-Object { $_.profile -eq 'latest' -or $_.id -eq 'udZtKfzP' }).Count -eq 0) `
        'Full compatible NeoForge suite must exclude NeoEco and latest graphs'
    $dataGraphs = @($full.targets[2].graphs | Where-Object { $_.id -eq '1565514' -or $_.id -eq '1565514-status-amounts' })
    Assert ($dataGraphs.Count -eq 2 -and @($dataGraphs | Where-Object {
        $_.profile -eq 'compatible' -and @($_.projectId).Count -eq 1 -and [string]$_.projectId[0] -eq '1565514'
    }).Count -eq 2) 'Data Energistics must use focused compatible graphs'
    Assert (@($dataGraphs | Where-Object { 'data-energistics-cpu' -cin $_.cases -and
            'data-energistics-trinity-cpu' -cin $_.cases -and
            'data-energistics-trinity-counted-cpu' -cin $_.cases -and
            'data-energistics-trinity-cancel-cpu' -cin $_.cases -and
            'data-energistics-trinity-global-option-cpu' -cin $_.cases -and
            'data-energistics-trinity-provider-cpu' -cin $_.cases -and
            'data-energistics-trinity-admission-cpu' -cin $_.cases -and
            'craft-lifecycle' -cin $_.cases }).Count -eq 1 -and
            @($dataGraphs | Where-Object { @($_.cases).Count -eq 1 -and $_.cases[0] -eq 'standard-status-controls' }).Count -eq 1) `
        'Data Energistics focused graphs must cover CPU, native lifecycle, and status relaunch'
    Assert (@($full.targets[2].graphs | Where-Object id -eq 'primary' | Where-Object {
        'data-energistics-cpu' -cin $_.cases -or 'craft-lifecycle' -cnotin $_.cases
    }).Count -eq 0) 'NeoForge primary graph must retain native lifecycle without the Data CPU fixture'
    $trinity = & $planner -Repository $temp -Target '1.21.1-neoforge' -Scenario data-energistics-trinity -ProjectId 1565514
    $trinityCases = @($trinity.targets[0].graphs[0].cases)
    Assert ($trinity.targets.Count -eq 1 -and $trinity.targets[0].graphs.Count -eq 1 -and
            $trinity.targets[0].graphs[0].id -eq 'primary' -and
            @($trinity.targets[0].graphs[0].projectId).Count -eq 1 -and
            [string]$trinity.targets[0].graphs[0].projectId[0] -eq '1565514' -and
            $trinityCases.Count -eq 7 -and
            @($trinityCases | Where-Object { $_ -notin @(
                'data-energistics-cpu', 'data-energistics-trinity-cpu',
                'data-energistics-trinity-counted-cpu', 'data-energistics-trinity-cancel-cpu',
                'data-energistics-trinity-global-option-cpu', 'data-energistics-trinity-provider-cpu',
                'data-energistics-trinity-admission-cpu') }).Count -eq 0 -and
            'data-energistics-trinity-reload-cpu' -cnotin $trinityCases) `
        'Focused Trinity qualification must be exactly seven cases in one compatible Data graph'
    Assert ($full.targets[3].cases.Count -eq 31 -and 'extendedae-plus-cpu' -cin $full.targets[3].cases -and
            'merequester-screen' -cin $full.targets[3].cases -and 'ae2wcwt-terminal' -cnotin $full.targets[3].graphs.cases -and
            'ae2wcwt-terminal' -cin $full.targets[3].notSelectedCases) 'Only the incompatible WCWT terminal leaves the 26.1.2 compatible suite'
    $latest26 = (& $planner -Repository $temp -Target '26.1.2-neoforge' -Latest).targets[0]
    Assert ('ae2wcwt-terminal' -cin $latest26.graphs.cases -and
            'ae2wcwt-terminal' -cin $full.targets[0].graphs.cases -and
            'ae2wcwt-terminal' -cin $full.targets[2].graphs.cases) 'Keep WCWT diagnostics and both unaffected loaders'
    Reject { & $planner -Repository $temp -Target 1.20.1-forge -SplitConflicts } 'Never split the compatible suite'
    foreach ($id in '1.20.1-forge','1.21.1-neoforge') {
        $original = (& $planner -Repository $temp -Target $id -Latest).targets[0]
        $split = (& $planner -Repository $temp -Target $id -Latest -SplitConflicts).targets[0]
        if ($id -eq '1.21.1-neoforge') {
            $emc = @($split.graphs | Where-Object { 'appliede-cpu' -cin $_.cases })
            Assert ($emc.Count -eq 2 -and $emc[0].id -eq 'primary' -and 'projectcell-cpu' -cin $emc[0].cases -and
                '1631756' -notin $emc[0].projectId -and $emc[1].id -eq 'appliede-thunderbolt' -and
                $emc[1].projectId -join ',' -ceq 'SyKS54UY,226410,IZPmgTLT,1631756') 'Check AppliedE with and without Thunderbolt'
            foreach ($plan in $original,$split) {
                Assert ('data-energistics-cpu' -cin $plan.cases -and
                    !@($plan.cases -clike 'data-energistics-trinity-*').Count) 'Keep pinned Trinity fixtures out of latest'
            }
        }
        $isolated = if ($id -eq '1.20.1-forge') { '1527395' } else { '1565514' }
        Assert (@($split.graphs | Where-Object {
            $_.baseOnly -and $_.cases.Count -eq 1 -and $_.cases[0] -eq 'no-power-status'
        }).Count -eq 1) 'Split profile must exercise the low-power case on the base grid'
        $power = @($split.graphs | Where-Object { 'no-power-status' -in $_.cases -and !$_.baseOnly })
        if ($id -eq '1.20.1-forge') {
            Assert ($power.Count -eq 1 -and $power[0].id -eq 'primary' -and 'rxYaglEe' -cin $power[0].projectId) 'Exercise the Forge AdvancedAE grid too'
        } else { Assert (!$power.Count) 'Keep the NeoForge low-power graph unchanged' }
        $pair = @($split.graphs | Where-Object id -eq 'neoeco-omni')
        if ($id -eq '1.20.1-forge') {
            Assert ($pair.Count -eq 1 -and !$pair[0].baseOnly -and $pair[0].profile -eq 'latest' -and
                $pair[0].projectId -join ',' -ceq 'udZtKfzP,1624558,JiOqfoFM,1665696' -and
                $pair[0].cases -join ',' -ceq 'omnisequence-cpu,neoeco-cpu,neoeco-fastpath-cpu' -and
                'neoeco-omni' -notin $original.graphs.id) 'Test both Forge CPUs together only in the split diagnostic'
            Assert (@($split.graphs | Where-Object {
                $_.projectId -join ',' -ceq 'udZtKfzP' -and $_.cases -join ',' -ceq 'neoeco-cpu,neoeco-fastpath-cpu'
            }).Count -eq 1 -and @($split.graphs | Where-Object {
                $_.id -eq 'primary' -and '1624558' -in $_.projectId -and 'udZtKfzP' -cnotin $_.projectId -and
                'omnisequence-cpu' -in $_.cases
            }).Count -eq 1 -and @($split.graphs | Where-Object {
                $_.id -eq '1527395' -and $_.projectId -join ',' -ceq '1527395,1631756' -and
                $_.cases -join ',' -ceq 'lightningtech-cpu'
            }).Count -eq 1) 'Keep independent Forge CPU controls'
            $forgeJoint = @($split.graphs | Where-Object id -eq 'forge-neoeco-lightning')
            Assert ($forgeJoint.Count -eq 1 -and !$forgeJoint[0].baseOnly -and $forgeJoint[0].profile -eq 'latest' -and
                $forgeJoint[0].projectId -join ',' -ceq 'udZtKfzP,1527395,1631756' -and
                $forgeJoint[0].cases -join ',' -ceq 'lightningtech-cpu,neoeco-cpu,neoeco-fastpath-cpu' -and
                'forge-neoeco-lightning' -notin $original.graphs.id) 'Check Forge NeoEco and Lightning Tech together only in the split diagnostic'
        } else {
            Assert (!$pair.Count) 'Keep the Forge package check off NeoForge'
            Assert (!@($split.graphs | Where-Object id -eq 'forge-neoeco-lightning').Count) 'Keep the Forge joint graph off NeoForge'
        }
        $joint = @($split.graphs | Where-Object id -eq 'neoeco-lightning')
        if ($id -eq '1.21.1-neoforge') {
            Assert ($joint.Count -eq 1 -and $joint[0].projectId -join ',' -eq 'udZtKfzP,1527395,1631756' -and
                $joint[0].cases -join ',' -eq 'lightningtech-cpu,neoeco-cpu,neoeco-fastpath-cpu' -and
                '1527395' -in $split.graphs.id -and 'neoeco-lightning' -notin $original.graphs.id) 'Keep both planning APIs under test'
        } else { Assert (!$joint.Count) 'Do not replace the Forge planning pair' }
        $focused = @($split.graphs | Where-Object id -eq $isolated)
        Assert ($original.mode -eq 'full' -and !$original.graphs[0].projectId.Count -and
            $split.mode -eq 'split' -and $focused.Count -eq 1 -and
            $isolated -in $focused[0].projectId -and $isolated -notin $split.graphs[1].projectId -and
            'ArHeh5Fz' -cnotin $split.graphs[1].projectId -and 'u6dRKJwZ' -cin $split.graphs[1].projectId -and
            !@($original.cases | Where-Object { $_ -notin $split.cases }).Count -and
            !(Compare-Object $split.cases @($split.graphs.cases))) 'Split runs must retain every scenario and keep JEI on the main client'
    }
    $neoecoLatest = & $planner -Repository $temp -Target '1.21.1-neoforge' -Scenario neoeco-cpu -Latest -ProjectId udZtKfzP
    Assert ($neoecoLatest.targets[0].cases.Count -eq 1 -and $neoecoLatest.targets[0].graphs.Count -eq 1 -and
            $neoecoLatest.targets[0].graphs[0].profile -eq 'latest' -and
            $neoecoLatest.targets[0].graphs[0].projectId[0] -eq 'udZtKfzP') `
        'Explicit latest NeoEco diagnostic must remain addressable'
    $omniLatest = & $planner -Repository $temp -Target '1.21.1-neoforge' -Scenario omnisequence-cpu -Latest -ProjectId 1624558
    Assert ($omniLatest.targets[0].cases.Count -eq 1 -and $omniLatest.targets[0].graphs.Count -eq 1 -and
            $omniLatest.targets[0].graphs[0].profile -eq 'latest' -and
            [string]$omniLatest.targets[0].graphs[0].projectId[0] -eq '1624558') `
        'Explicit latest OmniSequence diagnostic must remain addressable'
    $channel = & $planner -Repository $temp -Scenario no-channel-status
    Assert (@($channel.targets.graphs | Where-Object id -eq 'rxYaglEe').Count -eq 3) 'Native base graph must not suppress later AdvancedAE targets'
    $nativeChannel = & $planner -Repository $temp -Scenario no-channel-status -BaseOnly
    Assert ($nativeChannel.targets.Count -eq 4 -and @($nativeChannel.targets.graphs).Count -eq 4) 'Explicit base-only must select four native graphs'
    Assert (@($nativeChannel.targets.graphs | Where-Object { !$_.baseOnly }).Count -eq 0) 'Explicit base-only must persist across all targets'
    Reject { & $planner -Changed -Repository $temp -BaseOnly } 'Changed base-only override must fail'
    Reject { & $planner -Repository $temp -ProjectId rxYaglEe -BaseOnly } 'Conflicting dependency selectors must fail'
    Invoke-FixtureGit @('checkout','-b','conflict-side')
    Put 'README.md' 'theirs'
    Invoke-FixtureGit @('add','.')
    Invoke-FixtureGit @('commit','-m','theirs')
    Invoke-FixtureGit @('checkout','main')
    Put 'README.md' 'ours'
    Invoke-FixtureGit @('add','.')
    Invoke-FixtureGit @('commit','-m','ours')
    & git -C $temp merge conflict-side 2>&1 | Out-Null
    Assert ($LASTEXITCODE -ne 0) 'Fixture must contain a real conflict'
    Reject { Plan } 'Unmerged files must fail preflight'
    Invoke-FixtureGit @('merge','--abort')
    Clean
    Reject { & $planner -Repository (Join-Path $temp 'missing') } 'Native command failure cannot mean NOT_REQUIRED'
    $maps = Join-Path $temp 'maps'
    New-Item -ItemType Directory -Path $maps | Out-Null
    Get-ChildItem -LiteralPath $PSScriptRoot -Filter '*.json' | Copy-Item -Destination $maps
    $saved = & $planner -Repository $temp -MatrixDirectory $maps
    $rulePath = Join-Path $maps 'ui-smoke-impact.json'
    $original = Get-Content -LiteralPath $rulePath -Raw
    $rules = $original | ConvertFrom-Json
    $rules.behavior[0].reason = 'updated rule'
    $rules | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath $rulePath
    Reject { & $planner -Repository $temp -MatrixDirectory $maps -ExpectedFingerprint $saved.fingerprint } 'Rule changes must invalidate plans'
    foreach ($mutation in @('id','pattern','target','case')) {
        $rules = $original | ConvertFrom-Json
        switch ($mutation) {
            id { $rules.behavior[0].id = $rules.ownership[0].id }
            pattern { $rules.behavior[0].pattern = '[' }
            target { $rules.ownership[0].targets = @('unknown-target') }
            case { $rules.behavior[0].cases = @('unknown-case') }
        }
        $rules | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath $rulePath
        Reject { & $planner -Repository $temp -MatrixDirectory $maps } "Invalid rule $mutation must fail"
    }
    Set-Content -LiteralPath $rulePath -Value $original
    $groupPath = Join-Path $maps 'ui-smoke-groups.json'
    $original = Get-Content -LiteralPath $groupPath -Raw
    foreach ($member in @('standard-ae2','unknown-case','delayed-status')) {
        $groups = $original | ConvertFrom-Json
        $groups.groups.'standard-ae2' += $member
        $groups | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath $groupPath
        Reject { & $planner -Repository $temp -MatrixDirectory $maps } 'Nested, missing and duplicate leaves must fail'
    }
    $fullPlan = & $planner -Repository $temp -Scenario suite
    Assert (@($fullPlan.targets.graphs.cases | Where-Object { $_ -like '*-read-recovery' }).Count -eq 0) 'Full campaigns must exclude incompatible read fixtures'
    Assert (@($fullPlan.targets.graphs.cases | Where-Object { $_ -in @('delayed-resource-icons','appmek-resource-icons') }).Count -eq 0) `
        'Ordinary suites must exclude fixture-only resource leaves'
    $expand = Join-Path $PSScriptRoot 'expand-ui-smoke-groups.ps1'
    foreach ($targetId in @('1.20.1-forge','1.20.1-fabric','1.21.1-neoforge','26.1.2-neoforge')) {
        Assert ((& $expand -Target $targetId -Scenarios 'delayed-resource-icons') -ceq 'delayed-resource-icons') `
            "Native resource fixture must be available as a focused case on $targetId"
    }
    foreach ($targetId in @('1.20.1-forge','1.21.1-neoforge')) {
        Assert ((& $expand -Target $targetId -Scenarios 'appmek-resource-icons') -ceq 'appmek-resource-icons') `
            "AppMek resource fixture must be available as a focused case on $targetId"
    }
    Reject { & $expand -Target '1.20.1-fabric' -Scenarios 'appmek-resource-icons' } 'Fabric must reject the chemical fixture'
    Reject { & $expand -Target '26.1.2-neoforge' -Scenarios 'appmek-resource-icons' } '26.1.2 must reject the chemical fixture'
    $nativeResource = & $planner -Repository $temp -Target '1.20.1-fabric' -Scenario 'delayed-resource-icons'
    Assert ($nativeResource.targets[0].graphs.Count -eq 1 -and $nativeResource.targets[0].graphs[0].baseOnly) `
        'Focused native resource fixture must use the base graph'
    $chemicalResource = & $planner -Repository $temp -Target '1.21.1-neoforge' -Scenario 'appmek-resource-icons'
    Assert ($chemicalResource.targets[0].graphs.Count -eq 1 -and !$chemicalResource.targets[0].graphs[0].baseOnly -and
            $chemicalResource.targets[0].graphs[0].projectId.Count -eq 1) `
        'Focused chemical resource fixture must use the unique AppMek graph'
    Assert ((& $expand -Target '1.20.1-forge' -Scenarios 'crafting-tree-read-recovery') -ceq 'crafting-tree-read-recovery') 'Forge must accept focused Tree recovery'
    Assert ((& $expand -Target '1.20.1-fabric' -Scenarios 'merequester-read-recovery') -ceq 'merequester-read-recovery') 'Fabric must accept focused Requester recovery'
    Reject { & $expand -Target '1.20.1-fabric' -Scenarios 'crafting-tree-read-recovery' } 'Unavailable Fabric Tree must remain unsupported'
    Assert ((& $expand -Target '26.1.2-neoforge' -Scenarios 'merequester-read-recovery') -ceq 'merequester-read-recovery') '26 Requester read recovery'
    Clean
    foreach ($path in @(
        'ae2-crafting-time/src/main/java/com/ctux/ae2craftingtime/core/ThroughputNumbers.java',
        'ae2-crafting-core/src/main/java/com/ctux/ae2craftingtime/core/OptionFeature.java',
        'ae2-crafting-core/src/main/java/com/ctux/ae2craftingtime/core/ClientConfigFile.java',
        'ae2-crafting-time/src/mcCommon/java/com/ctux/ae2craftingtime/mc1201/TtcText.java',
        'ae2-crafting-time/src/mcCommon/java/com/ctux/ae2craftingtime/mc1201/StatsChatServer.java',
        'ae2-crafting-time/src/mcCommon/java/com/ctux/ae2craftingtime/mc1201/mixin/CraftConfirmTableRendererMixin.java',
        'ae2-crafting-time/src/mcCommon/java/com/ctux/ae2craftingtime/mc1201/mixin/CraftingStatusTableRendererMixin.java',
        'ae2-crafting-time/src/testDriver1201/java/com/ctux/ae2craftingtime/testdriver/CompactHoverNumbersScenario.java')) {
        Put $path 'changed'
        Assert (@((Plan).targets | Where-Object { 'compact-hover-numbers' -notin $_.cases }).Count -eq 0) "Missing compact hover selection: $path"
        Clean
    }
    Clean
    Put $lang '{"text.ae2craftingtime.ttc_delayed":"DELAYED","other":"value","config.ae2craftingtime.compactHoverNumbers":"Compact hover"}'
    $hoverLanguage = Plan
    Assert (@($hoverLanguage.targets | Where-Object { 'compact-hover-numbers' -notin $_.cases }).Count -eq 0) 'English hover label must select native hover on every target'
    Assert (@($hoverLanguage.targets | Where-Object { $_.target -in @('1.20.1-fabric','26.1.2-neoforge') -and 'crafting-tree-screen' -in $_.cases }).Count -eq 0) 'Absent Tree must remain excluded'
    Clean
    Put 'ae2-crafting-time/resources/assets/ae2craftingtime/lang/uk_ua.json' '{}'
    Assert ((Plan).result -eq 'NOT_REQUIRED') 'Ukrainian-only text must not select compact hover or conflict with behavior rules'
    Clean
    Put 'ae2-crafting-core/src/main/java/com/ctux/ae2craftingtime/core/StallDiagnostic.java' 'changed'
    Assert ('compact-hover-numbers' -notin (Plan).targets.cases) 'Unrelated diagnostics must not select compact hover'
    Clean
    foreach ($targetId in @('1.20.1-forge','1.20.1-fabric','1.21.1-neoforge','26.1.2-neoforge')) {
        Assert ('compact-hover-numbers' -cin @(& $expand -Target $targetId -Scenarios 'standard-ae2')) "Group missing compact hover: $targetId"
        Assert ((& $expand -Target $targetId -Scenarios 'compact-hover-numbers') -ceq 'compact-hover-numbers') "Standalone compact hover rejected: $targetId"
    }
    Write-Host 'PASS: diff ownership, union, language keys, aliases, manual modes and freshness'
} finally {
    $resolved = [IO.Path]::GetFullPath($temp)
    if (!$resolved.StartsWith([IO.Path]::GetFullPath([IO.Path]::GetTempPath()), [StringComparison]::OrdinalIgnoreCase) -or
            (Split-Path $resolved -Leaf) -notmatch '^ae2ct-plan-[a-f0-9]{32}$') { throw 'Unsafe test cleanup' }
    Remove-Item -LiteralPath $resolved -Recurse -Force
}
