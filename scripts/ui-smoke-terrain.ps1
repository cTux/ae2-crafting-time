# The Ubuntu dispatcher serializes launches. Keep only the last successful entry per target/profile.
function Get-SmokeRegionHash([string]$Directory) {
    if ((Get-Item -LiteralPath $Directory -Force).LinkType) { throw 'Linked terrain directory' }
    $files = @(Get-ChildItem -LiteralPath $Directory -Force | Sort-Object Name)
    if (!$files.Count) { throw 'Empty terrain snapshot' }
    $rows = foreach ($file in $files) {
        if ($file.LinkType -or $file.PSIsContainer -or $file.Name -cnotmatch '^(r\.-?\d+\.-?\d+\.mca|c\.-?\d+\.-?\d+\.mcc)$') {
            throw 'Unexpected terrain file'
        }
        "$($file.Name)|$((Get-FileHash -LiteralPath $file.FullName).Hash)"
    }
    return [Convert]::ToHexString([Security.Cryptography.SHA256]::HashData([Text.Encoding]::UTF8.GetBytes($rows -join "`n")))
}

function Initialize-SmokeTerrain($Cache, $World, $Target, $BundleHash) {
    $generation = Join-Path $World 'data/minecraft/world_gen_settings.dat'
    $key = "$Target|$BundleHash|$((Get-FileHash -LiteralPath "$World/level.dat").Hash)"
    if (Test-Path -LiteralPath $generation) { $key += "|$((Get-FileHash -LiteralPath $generation).Hash)" }
    $state = [ordered]@{key=$key;hit=$false;published=$false}
    $region = if ($Target -eq '26.1.2-neoforge') { "$World/dimensions/minecraft/overworld/region" } else { "$World/region" }
    if (Test-Path -LiteralPath $region) { throw 'Terrain cache requires a metadata-only world' }
    try {
        if (Test-Path -LiteralPath "$Cache/manifest.json") {
            $manifest = Get-Content -LiteralPath "$Cache/manifest.json" -Raw | ConvertFrom-Json
            if ($manifest.key -ceq $key -and (Get-SmokeRegionHash "$Cache/region") -ceq $manifest.hash) {
                [IO.Directory]::CreateDirectory((Split-Path -Parent $region)) | Out-Null
                Copy-Item -LiteralPath "$Cache/region" -Destination "$World/.terrain-copy" -Recurse
                [IO.Directory]::Move("$World/.terrain-copy", $region)
                $state.hit = $true
                return $state
            }
        }
    } catch { Write-Warning "Ignoring unavailable terrain cache: $_" }
    [IO.File]::WriteAllText("$World/.capture-terrain", '')
    return $state
}

function Publish-SmokeTerrain($Cache, $World, $Key) {
    try {
        $snapshot = "$World/.terrain-ready"
        $hash = Get-SmokeRegionHash $snapshot
        [IO.Directory]::CreateDirectory($Cache) | Out-Null
        if ((Get-Item -LiteralPath $Cache -Force).LinkType) { throw 'Linked terrain cache' }
        $pending = Join-Path $Cache ([guid]::NewGuid().ToString('N'))
        Copy-Item -LiteralPath $snapshot -Destination $pending -Recurse
        if (Test-Path -LiteralPath "$Cache/region") { Remove-Item -LiteralPath "$Cache/region" -Recurse -Force }
        [IO.Directory]::Move($pending, "$Cache/region")
        $json = @{key=$Key;hash=$hash} | ConvertTo-Json
        [IO.File]::WriteAllText("$pending.json", $json)
        [IO.File]::Move("$pending.json", "$Cache/manifest.json", $true)
        return $true
    } catch {
        Write-Warning "Skipping terrain cache publication: $_"
        return $false
    }
}
