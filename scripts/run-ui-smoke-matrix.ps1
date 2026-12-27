param(
    [switch]$Changed,
    [string]$BaseRef = 'origin/master',
    [switch]$PlanOnly,
    [switch]$KeepEvidence,
    [switch]$FreshWorldPerCase,
    [string]$Target,
    [switch]$Latest,
    [switch]$SplitConflicts,
    [switch]$Interactive,
    [switch]$ResourceFixtureOnly,
    [switch]$BaseOnly,
    [string]$Scenario = 'suite',
    [string[]]$ProjectId,
    [int]$StartupTimeoutSeconds = 300,
    [string]$ArchiveRoot = 'E:/games/mc-instances/.codex-test-results/ui-smoke/clients'
)
$ErrorActionPreference = 'Stop'
if ($FreshWorldPerCase -and ($Changed -or $Latest -or !$Target -or $Scenario -ne 'provider-dispatch-statuses')) {
    throw 'FreshWorldPerCase requires one compatible target and -Scenario provider-dispatch-statuses'
}
$resourceScenario = $Scenario -in @('delayed-resource-icons','appmek-resource-icons')
if ($Changed -and $ResourceFixtureOnly) { throw 'Changed mode cannot opt into fixture-only resource execution' }
if ($ResourceFixtureOnly -and !$resourceScenario) {
    throw 'ResourceFixtureOnly requires a focused resource fixture scenario'
}
if ($Scenario -eq 'appmek-resource-icons' -and $Target -and $Target -notin @('1.20.1-forge','1.21.1-neoforge')) {
    throw 'AppMek resource fixtures are supported only on Forge 1.20.1 and NeoForge 1.21.1'
}
$root = Split-Path -Parent $PSScriptRoot
$planning = @{ Changed=$Changed; BaseRef=$BaseRef; Target=$Target; Latest=$Latest; SplitConflicts=$SplitConflicts; Interactive=$Interactive; BaseOnly=$BaseOnly; ProjectId=$ProjectId }
if ($PSBoundParameters.ContainsKey('Scenario')) { $planning.Scenario = $Scenario }
$plan = & (Join-Path $PSScriptRoot 'get-ui-smoke-plan.ps1') @planning
if ($PlanOnly) { $plan | ConvertTo-Json -Depth 20; return }
$targets = @($plan.targets)
$profile = if ($Latest) { 'latest' } else { 'compatible' }
if ($plan.result -eq 'NOT_REQUIRED') { Write-Host 'NOT_REQUIRED: no runtime changes; normal checks still required'; return }
& (Join-Path $PSScriptRoot 'complete-ui-smoke-evidence.ps1') -ArchiveRoot $ArchiveRoot -Preflight
$runId = [DateTime]::UtcNow.ToString('yyyyMMddTHHmmssfffZ')
$campaign = Join-Path $root "build/ui-smoke/campaigns/$runId/$profile"
New-Item -ItemType Directory -Path $campaign -Force | Out-Null
$plan | ConvertTo-Json -Depth 20 | Set-Content -LiteralPath (Join-Path $campaign 'selection.json') -Encoding UTF8
$outputScript = Join-Path $PSScriptRoot 'smoke-output.ps1'
$lease = & $outputScript -Mode Begin
$bundles = @()
$reports = @()
$gate = $null
try {
$results = @()
$commit = $plan.headSha
$stopCampaign = $false
foreach ($targetEntry in $targets) {
  foreach ($graph in $targetEntry.graphs) {
    $row = $targetEntry
    $runCases = @($graph.cases)
    $resourceCases = @($runCases | Where-Object { $_ -in @('delayed-resource-icons','appmek-resource-icons') })
    if ($resourceCases.Count -and $resourceCases.Count -ne $runCases.Count) {
        throw 'Resource fixture cases cannot share a JVM with non-resource suite cases'
    }
    $runResourceFixtureOnly = $ResourceFixtureOnly -and $resourceCases.Count -gt 0

    $runLatest = $graph.profile -eq 'latest'
    $profile = $graph.profile
    $runProjects = @($graph.projectId)
    $selection = & (Join-Path $PSScriptRoot 'get-ui-smoke-project-selection.ps1') -ProjectId $runProjects
    $Scenario = if ($runCases.Count -eq 1) { $runCases[0] } else { 'suite' }
    $casesBase64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes((ConvertTo-Json -InputObject @($runCases) -Compress)))
    $report = Join-Path $campaign "$($row.target)/$($graph.id)"
    New-Item -ItemType Directory -Path $report -Force | Out-Null
    $started = [DateTime]::UtcNow.ToString('o')
    $live = Join-Path $root "build/ui-smoke/$($row.target)/$profile/$Scenario"
    $result = 'FAIL_SETUP'
    $message = ''
    $coverage = @()
    $clientExitConfirmed = $true
    try {
        $coverage = @(& (Join-Path $PSScriptRoot 'get-ui-smoke-coverage.ps1') -Target $row.target -Latest:$runLatest)
        $coverage | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath (Join-Path $report 'coverage.json') -Encoding UTF8
        $null = & (Join-Path $PSScriptRoot 'get-ui-smoke-plan.ps1') @planning -ExpectedFingerprint $plan.fingerprint
        $dependencyMode = if ($graph.baseOnly) { 'base' } else { 'catalogue' }
        # Keep the Windows cache path below the legacy directory-length limit;
        # the full immutable identities are still validated inside the seal.
        $sha = [Security.Cryptography.SHA256]::Create()
        try { $cacheKey = ([BitConverter]::ToString($sha.ComputeHash([Text.Encoding]::UTF8.GetBytes("$($plan.fingerprint):$($selection.digest)"))) -replace '-', '').Substring(0,12).ToLowerInvariant() }
        finally { $sha.Dispose() }
        $cache = Join-Path $root "build/ui-smoke/bundle-cache/$($commit.Substring(0,12))/$cacheKey/$($row.target)/$profile/$dependencyMode/$($graph.id)"
        $cacheParameters = @{CacheDirectory=$cache;HeadSha=$commit;Fingerprint=$plan.fingerprint;Target=$row.target;Profile=$profile;GraphId=$graph.id;BaseOnly=[bool]$graph.baseOnly;ProjectId=$runProjects}
        if (Test-Path -LiteralPath (Join-Path $cache 'bundle-identity.json') -PathType Leaf) {
            $cacheIdentity = & (Join-Path $PSScriptRoot 'use-ui-smoke-bundle-cache.ps1') @cacheParameters -Mode Reuse
        } else {
            # Build under this campaign, so a failed resolver never leaves a partial cache.
            $staging = Join-Path $report 'resolving'
            & (Join-Path $PSScriptRoot 'run-client.ps1') -Target $row.target -Latest:$runLatest -NeoEcoPair:($graph.id -eq 'neoeco-lightning') -ResolveOnly -Packaged -RuntimeDirectory $staging -ProjectId $runProjects -BaseOnly:([bool]$graph.baseOnly)
            & (Join-Path $PSScriptRoot 'prepare-ui-smoke-adapters.ps1') -Target $row.target -BundleDirectory $staging `
                -ProjectId $runProjects -BaseOnly:([bool]$graph.baseOnly)
            $cacheParameters.CacheDirectory = $staging
            $cacheIdentity = & (Join-Path $PSScriptRoot 'use-ui-smoke-bundle-cache.ps1') @cacheParameters -Mode Seal
            [IO.Directory]::CreateDirectory((Split-Path -Parent $cache)) | Out-Null
            [IO.Directory]::Move($staging,$cache)
        }
        $bundles += $cache
        # Stage an immutable bundle per Ubuntu run.
        $bundle = Join-Path $report 'bundle'
        Copy-Item -LiteralPath $cache -Destination $bundle -Recurse
        Get-ChildItem -LiteralPath (Join-Path $bundle 'mods') -Filter '*.jar' -File | ForEach-Object {
            [ordered]@{ file = $_.Name; sha256 = (Get-FileHash -LiteralPath $_.FullName).Hash }
        } | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $report 'artifact-hashes.json') -Encoding UTF8
        $cacheIdentity | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $report 'bundle-reuse.json') -Encoding UTF8
        $adapterParameters = @{ Target=$row.target; BundleDirectory=$bundle; BaseOnly=[bool]$graph.baseOnly; ValidateOnly=$true }
        if ($runProjects.Count) { $adapterParameters.ProjectId = $runProjects }
        & (Join-Path $PSScriptRoot 'prepare-ui-smoke-adapters.ps1') @adapterParameters
        $null = & (Join-Path $PSScriptRoot 'get-ui-smoke-plan.ps1') @planning -ExpectedFingerprint $plan.fingerprint
        $plan | ConvertTo-Json -Depth 20 | Set-Content -LiteralPath (Join-Path $report 'selection.json') -Encoding UTF8
        $arguments = @{ Target = $row.target; Latest = $runLatest; Scenario = $Scenario
            CasesBase64 = $casesBase64; BundleDirectory = $bundle; ProjectId = $runProjects; BaseOnly = [bool]$graph.baseOnly; Interactive = $Interactive }
        if ($runResourceFixtureOnly) { $arguments.ResourceFixtureOnly = $true }
        if ($FreshWorldPerCase) { $arguments.FreshWorldPerCase = $true }
        $arguments.StartupTimeoutSeconds = $StartupTimeoutSeconds
        $clientExitConfirmed = $false
        & (Join-Path $PSScriptRoot 'invoke-ui-smoke-ubuntu.ps1') @arguments
        $deadline = [DateTime]::UtcNow.AddSeconds(15)
        do {
            if ([DateTime]::UtcNow -gt $deadline) {
                $stopCampaign = $true
                throw 'Ubuntu report did not reach a terminal status'
            }
            Start-Sleep -Seconds 2
            $status = $null
            try {
                $status = Get-Content -LiteralPath (Join-Path $live 'status.json') -Raw | ConvertFrom-Json
            } catch {
                # Wait for the terminal report to become readable.
                # Keep the existing deadline and never interpret that gap as exit.
                Write-Verbose "Waiting for readable guest status: $($_.Exception.Message)"
            }
        } while (!$status -or !$status.phase -or $status.phase -in @('queued', 'preparing', 'running'))
        Copy-Item -LiteralPath $live -Destination (Join-Path $report 'run') -Recurse
        if ($status.pid -and $null -eq $status.exitCode) {
            $stopCampaign = $true
            throw 'Recorded client exit is unconfirmed; refusing to launch another client'
        }
        $clientExitConfirmed = $true
        $reports += $live
        if ($status.phase -ne 'passed') { $result = 'FAIL'; throw $status.message }
        $fixtureTarget = if ($row.target -like '*-neoforge') { $row.target } else { '1.20.1-forge' }
        & (Join-Path $PSScriptRoot 'get-ui-smoke-environment.ps1') -Target $row.target -ArtifactHashes (Join-Path $report 'artifact-hashes.json') -Evidence (Join-Path $report 'run/evidence') -FixtureDirectory (Join-Path $root "versions/$fixtureTarget/run/saves/ae2-crafting-time") |
            ConvertTo-Json -Depth 6 | Set-Content -LiteralPath (Join-Path $report 'environment.json') -Encoding UTF8

        $result = 'PASS'
    } catch {
        if (!$clientExitConfirmed) { $stopCampaign = $true }
        $message = $_.Exception.Message
        if ($Latest) { $result = 'DIAGNOSTIC_FAILURE' }
        Write-Warning "$($row.target) $profile $result`: $message"
    } finally {
        $runReport = Join-Path $report 'run'
        if (!(Test-Path -LiteralPath $runReport) -and (Test-Path -LiteralPath (Join-Path $live 'status.json') -PathType Leaf)) {
            try {
                $liveStatus = Get-Content -LiteralPath (Join-Path $live 'status.json') -Raw | ConvertFrom-Json
                $currentStatus = $liveStatus.target -ceq $row.target -and $liveStatus.profile -ceq $profile `
                    -and $liveStatus.scenario -ceq $Scenario -and $liveStatus.startedAt `
                    -and [DateTimeOffset]$liveStatus.startedAt -ge [DateTimeOffset]$started
                if ($currentStatus) {
                    Copy-Item -LiteralPath $live -Destination $runReport -Recurse
                }
            } catch {
                Write-Warning "Could not retain failed live evidence: $($_.Exception.Message)"
            }
        }
        if ($result -ne 'PASS' -and (Test-Path -LiteralPath (Join-Path $runReport 'status.json') -PathType Leaf)) {
            $recordedStatus = Get-Content -LiteralPath (Join-Path $runReport 'status.json') -Raw | ConvertFrom-Json
            if ($recordedStatus.phase -eq 'failed' -and $null -ne $recordedStatus.exitCode) {
                if ($recordedStatus.message) { $message = $recordedStatus.message }
                $result = if ($Latest) { 'DIAGNOSTIC_FAILURE' } else { 'FAIL' }
                $clientExitConfirmed = $true
                $reports += $live
            }
        }
        $leaves = @(& (Join-Path $PSScriptRoot 'get-ui-smoke-results.ps1') -Target $row.target -Profile $profile -Scenarios $runCases -Evidence (Join-Path $report 'run/evidence') -ExpectedAdapters (Join-Path $report 'bundle/expected-adapters.json'))
        $groups = @()
        $catalogue = Get-Content -LiteralPath (Join-Path $PSScriptRoot 'ui-smoke-groups.json') -Raw | ConvertFrom-Json
        foreach ($group in $catalogue.groups.psobject.Properties) {
            $members = @($group.Value)
            $outcomes = @($leaves | Where-Object { $_.scenario -cin $members })
            $groupResult = if (@($outcomes | Where-Object result -eq 'FAIL').Count) { 'FAIL' }
                elseif ($outcomes.Count -eq $members.Count -and @($outcomes | Where-Object result -ne 'PASS').Count -eq 0) { 'PASS' } else { 'NOT_RUN' }
            $groups += [pscustomobject]@{ scenario=$group.Name; result=$groupResult; cases=$members }
        }
        foreach ($entry in $coverage) {
            if ($entry.result -eq 'NOT_APPLICABLE') { continue }
            $outcome = @($leaves) + @($groups) | Where-Object scenario -CEQ $entry.scenario
            if ($outcome) { $entry.result = $outcome.result }
        }
        if ($result -eq 'PASS' -and @($leaves | Where-Object result -ne 'PASS').Count) {
            $result = if ($Latest) { 'DIAGNOSTIC_FAILURE' } else { 'FAIL' }
            $message = 'Selected leaf evidence is missing or invalid'
        }
        $coverage | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath (Join-Path $report 'coverage.json') -Encoding UTF8
        $results += [ordered]@{ target = $row.target; graph = $graph.id; required = !$Latest; profile = $profile; result = $result; message = $message
            startedAt = $started; finishedAt = [DateTime]::UtcNow.ToString('o'); report = $report; mode = $(if ($graph.id -eq 'primary') { $row.mode } else { 'focused' }); cases = $leaves; groups = $groups }
        [ordered]@{ schema = 1; runId = $runId; commit = $commit; results = $results } |
            ConvertTo-Json -Depth 10 | Set-Content -LiteralPath (Join-Path $campaign 'result.json') -Encoding UTF8
    }
    if ($stopCampaign) { break }
  }
  if ($stopCampaign) { break }
}
Write-Host "UI smoke campaign: $campaign"
$gate = & (Join-Path $PSScriptRoot 'complete-ui-smoke-evidence.ps1') -CampaignDirectory $campaign -ArchiveRoot $ArchiveRoot
if ($gate.cleanupResult -eq 'PASS' -and $gate.archiveResult -eq 'PASS' -and $clientExitConfirmed) {
    & $outputScript -Mode Record -Campaign $campaign -Archive $gate.archive -Live $reports -Bundles $bundles -KeepEvidence:$KeepEvidence
}
} finally {
    $lease.Dispose()
    & $outputScript -Mode Clean -AfterSmoke
}
Write-Host "Evidence gate: $($gate.overall)"
if ($KeepEvidence) { Write-Host "Archive: $($gate.archive)" }
foreach ($reason in $gate.reasons) { Write-Warning $reason }
if ($gate.overall -eq 'FAIL') { exit 1 }
if ($gate.overall -eq 'REVIEW_REQUIRED') { exit 2 }
exit 0
