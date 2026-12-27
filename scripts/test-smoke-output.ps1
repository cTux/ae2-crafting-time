# Isolated clone and linked worktree. Never clean the developer's queue.
$ErrorActionPreference = 'Stop'
$temp = Join-Path ([IO.Path]::GetTempPath()) ('ae2-output-' + [guid]::NewGuid().ToString('N'))
$repo = Join-Path $temp 'repo'
$other = Join-Path $temp 'other'
function Write-Fixture($Path, $Text) {
    [IO.Directory]::CreateDirectory((Split-Path $Path)) | Out-Null
    [IO.File]::WriteAllText($Path, $Text)
}
function Assert-Present($Path, $Expected) {
    if ((Test-Path -LiteralPath $Path) -ne $Expected) { throw "Expected presence $Expected for $Path" }
}
try {
    git init -q $repo
    $tool = Join-Path $repo 'scripts/smoke-output.ps1'
    [IO.Directory]::CreateDirectory((Split-Path $tool)) | Out-Null
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'smoke-output.ps1') -Destination $tool
    git -C $repo add scripts
    git -C $repo -c user.email=test@example.invalid -c user.name=test -c core.hooksPath=disabled commit -qm test
    git -C $repo worktree add -q --detach $other
    if ($LASTEXITCODE) { throw 'Could not prepare test worktree' }
    $clean = Join-Path $other 'scripts/smoke-output.ps1'
    & $clean -Mode Clean
    $scratch = & $clean -Mode Prepare
    Write-Fixture "$scratch/crop.png" 'preview'
    Write-Fixture "$scratch/downloads/core.jar" 'download'
    $release = git -C $repo rev-parse HEAD
    & $clean -Mode Clean -ReleaseCommit ('a' * 40)
    Assert-Present $scratch $true
    $lease = & $tool -Mode Begin
    try {
        $base = Join-Path $repo 'build/ui-smoke'
        $run = '20261226T080453256Z'
        $campaign = Join-Path $base "campaigns/$run/compatible"
        $archive = Join-Path $temp "custom/$run-1234abcd"
        $gate = '{"runId":"20261226T080453256Z","cleanupResult":"PASS","archiveResult":"PASS"}'
        foreach ($dir in $campaign,$archive) {
            Write-Fixture "$dir/gate.json" $gate
            Write-Fixture "$dir/run/evidence/craft-plan.png" 'image'
        }
        $bundleRoot = Join-Path $base 'bundle-cache/123456789abc/987654321abc'
        $cache = "$bundleRoot/1.20.1-forge/latest/base/primary"
        $bundles = @(
            $cache
            "$bundleRoot/1.21.1-neoforge/compatible/catalogue/rxYaglEe"
            "$bundleRoot/1.20.1-forge/latest/catalogue/udZtKfzP"
        )
        $invalid = @(
            "$repo/build/other/bundle-cache/123456789abc/987654321abc/1.20.1-forge/latest/catalogue/udZtKfzP"
            "$bundleRoot/1.20.1-forge/latest/catalogue/extra/udZtKfzP"
            "$bundleRoot/1.20.1-forge/latest/catalogue/bad.id"
            "$bundleRoot/1.20.1-forge/latest/base/PrimaryCase"
            "$bundleRoot/1.20.1-forge/Latest/catalogue/invalidProfile"
        )
        foreach ($dir in $bundles + $invalid) {
            Write-Fixture "$dir/bundle-identity.json" '{"bundleSha256":"abc"}'
        }
        Write-Fixture "$cache/mods/driver.jar" 'jar'
        $profile = Join-Path $base '1.20.1-forge/latest'
        $status = '{"phase":"passed","exitCode":0,"runId":"old"}'
        foreach ($name in 'plan','modified','fixture','paused','linked') {
            Write-Fixture "$profile/$name/status.json" $status
            Write-Fixture "$profile/$name/evidence/screen.png" 'test'
        }
        Write-Fixture "$profile/fixture/.ae2-crafting-time-dedicated-fixture.json" 'fixture'
        Write-Fixture "$profile/paused/pause.flag" 'paused'
        Write-Fixture "$profile/busy/status.json" '{"phase":"running","runId":"active"}'
        Write-Fixture "$temp/.codex-dedicated-fixtures/server.jar" 'server'
        Write-Fixture "$temp/custom/other.png" 'unrelated'
        $live = @('plan','modified','fixture','paused','busy','linked') | ForEach-Object { "$profile/$_" }
        & $tool -Mode Record -Campaign $campaign -Archive $archive -Live $live -Bundles ($bundles + $invalid)
        & $clean -Mode Clean -ReleaseCommit $release
        Assert-Present $scratch $true
        Assert-Present $campaign $true
    } finally { $lease.Dispose() }

    $rotated = Join-Path $profile 'previous-abc'
    [IO.Directory]::CreateDirectory($rotated) | Out-Null
    [IO.Directory]::Move("$profile/plan", "$rotated/plan")
    Write-Fixture "$profile/plan/status.json" '{"phase":"running"}'
    Write-Fixture "$profile/modified/extra.txt" 'later'
    $link = Join-Path $profile 'linked/target'
    $type = if ($env:OS -eq 'Windows_NT') { 'Junction' } else { 'SymbolicLink' }
    New-Item -ItemType $type -Path $link -Target "$temp/.codex-dedicated-fixtures" | Out-Null
    try {
        & $tool -Mode Clean -AfterSmoke
        Assert-Present $scratch $false
        foreach ($p in $bundles + @($campaign,$archive,"$rotated/plan")) { Assert-Present $p $false }
        foreach ($p in $invalid) { Assert-Present "$p/bundle-identity.json" $true }
        foreach ($p in $live + @("$temp/custom/other.png","$temp/.codex-dedicated-fixtures/server.jar")) {
            Assert-Present $p $true
        }
    } finally { [IO.Directory]::Delete($link) }
    & $clean -Mode Clean
    Assert-Present "$profile/linked" $false
    Assert-Present "$profile/modified/extra.txt" $true
    $headCache = $cache.Replace('123456789abc',$release.Substring(0,12))
    Write-Fixture "$headCache/bundle-identity.json" '{"bundleSha256":"cached"}'
    Write-Fixture "$campaign/gate.json" $gate
    Write-Fixture "$campaign/screenshots/check.png" 'image'
    Write-Fixture "$archive/gate.json" $gate
    Write-Fixture "$archive/review.png" 'image'
    & $tool -Mode Record -Campaign $campaign -Archive $archive -Bundles @($headCache)
    & $tool -Mode Clean -AfterSmoke
    Assert-Present $campaign $false
    Assert-Present $archive $false
    Assert-Present $headCache $true
    Write-Fixture "$campaign/gate.json" $gate
    Write-Fixture "$campaign/review.png" 'image'
    & $tool -Mode Record -Campaign $campaign -KeepEvidence
    & $tool -Mode Clean -AfterSmoke
    Assert-Present "$campaign/review.png" $true
    & $tool -Mode Clean -ReleaseCommit $release
    Assert-Present $campaign $false
    Assert-Present $headCache $false
    Write-Host 'Smoke cleanup checks passed.'
} finally {
    if ((Split-Path $temp -Leaf) -match '^ae2-output-[0-9a-f]{32}$' -and (Test-Path -LiteralPath $temp)) {
        Remove-Item -LiteralPath $temp -Recurse -Force
    }
}
