# Exercise a release plan with synthetic destinations. Never invoke build or upload.
$ErrorActionPreference = 'Stop'
$root = Join-Path ([IO.Path]::GetTempPath()) ("monitor-test-" + [guid]::NewGuid())
$addon = Join-Path $root 'ae2-crafting-issues-monitor'
$matrix = Get-Content "$PSScriptRoot/monitor-release-matrix.json" -Raw | ConvertFrom-Json
$savedGit = $env:GIT_DIR
$savedMr = $env:MODRINTH_PROJECT_ID
$savedCf = $env:CURSEFORGE_PROJECT_ID
try {
    foreach ($dir in 'scripts','ae2-crafting-issues-monitor/common','ae2-crafting-issues-monitor/legacy','ae2-crafting-issues-monitor/mc1201') {
        New-Item -ItemType Directory -Path "$root/$dir" -Force | Out-Null
    }
    Copy-Item "$PSScriptRoot/deploy-changed.ps1" "$root/scripts"
    Set-Content "$addon/version.properties" 'modVersion=1.0.0'
    foreach ($file in 'build.gradle','settings.gradle','ae2-crafting-issues-monitor/monitor.gradle') {
        Set-Content "$root/$file" 'test'
    }
    foreach ($row in $matrix) {
        if ($row.curseProjectId -ne '1884429' -or $row.modrinthProjectId) { throw 'Wrong monitor platform' }
        New-Item -ItemType Directory -Path "$root/$($row.projectDir)/src/main","$root/versions/$($row.id)" -Force | Out-Null
        Set-Content "$root/versions/$($row.id)/build.gradle" 'test'
        Set-Content "$root/$($row.projectDir)/build.gradle" 'test'
    }
    $matrix | ConvertTo-Json -Depth 8 | Set-Content "$root/scripts/monitor-release-matrix.json"
    # Keep the working directory on a real commit without copying the checkout.
    $env:GIT_DIR = git rev-parse --absolute-git-dir
    $env:MODRINTH_PROJECT_ID = 'LyDZjvxd'
    $env:CURSEFORGE_PROJECT_ID = '1591476'
    $plan = & "$root/scripts/deploy-changed.ps1" -Monitor -Deploy -DryRun 6>&1 | Out-String
    foreach ($expected in 'monitor-release-1.0.0','AE2 Crafting Issues Monitor 1.0.0','ae2-crafting-time:requiredDependency',
            'dry-run Modrinth: skipped','fabric-api:requiredDependency','next development version: 1.0.1') {
        if (!$plan.Contains($expected)) { throw "Missing $expected in $plan" }
    }
    foreach ($row in $matrix) {
        if (!$plan.Contains("ae2-crafting-issues-monitor-1.0.0-$($row.loader)-$($row.minecraftVersion).jar")) {
            throw "Missing monitor target $($row.id)"
        }
    }
    if (Test-Path "$addon/.release-state.json") { throw 'Dry run wrote release state' }
    $matrix[0].curseProjectId = '1591476'
    $matrix | ConvertTo-Json -Depth 8 | Set-Content "$root/scripts/monitor-release-matrix.json"
    try {
        & "$root/scripts/deploy-changed.ps1" -Monitor -Deploy -DryRun
        throw 'Accepted TTC as a monitor destination'
    } catch {
        if ($_.Exception.Message -notlike '*Unsafe monitor*') { throw }
    }
    Write-Host 'Monitor release checks passed'
} finally {
    $env:GIT_DIR = $savedGit
    $env:MODRINTH_PROJECT_ID = $savedMr
    $env:CURSEFORGE_PROJECT_ID = $savedCf
    if ((Split-Path $root -Leaf) -match '^monitor-test-[0-9a-f-]{36}$' -and (Test-Path $root)) {
        Remove-Item -LiteralPath $root -Recurse -Force
    }
}
