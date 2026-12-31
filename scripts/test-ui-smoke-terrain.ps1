$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/ui-smoke-terrain.ps1"
$root = Join-Path ([IO.Path]::GetTempPath()) "ae2ct-terrain-$([guid]::NewGuid().ToString('N'))"
try {
    $cache = "$root/cache"
    function New-TestWorld($Id) {
        $path = "$root/$Id"
        New-Item -ItemType Directory -Path "$path/data/minecraft" -Force | Out-Null
        Set-Content "$path/level.dat" seed
        return $path
    }
    $world = New-TestWorld first
    $target = '1.20.1-fabric'
    $cold = Initialize-SmokeTerrain $cache $world $target bundle
    if ($cold.hit -or !(Test-Path "$world/.capture-terrain")) { throw 'Expected capture request' }
    if (Publish-SmokeTerrain $cache $world $cold.key) { throw 'Published missing snapshot' }
    New-Item -ItemType Directory -Path "$world/.terrain-ready" | Out-Null
    if (Publish-SmokeTerrain $cache $world $cold.key) { throw 'Published empty snapshot' }
    Set-Content "$world/.terrain-ready/r.-1.0.mca" clean
    Set-Content "$world/.terrain-ready/c.1.-3.mcc" external
    Set-Content "$world/.terrain-ready/player.dat" forbidden
    if (Publish-SmokeTerrain $cache $world $cold.key) { throw 'Published unexpected data' }
    Remove-Item -LiteralPath "$world/.terrain-ready/player.dat"
    if (!(Publish-SmokeTerrain $cache $world $cold.key)) { throw 'Missing publication' }
    $copy = New-TestWorld second
    if (!(Initialize-SmokeTerrain $cache $copy $target bundle).hit) { throw 'Expected hit' }
    Set-Content "$copy/region/r.-1.0.mca" changed
    if ((Get-Content "$cache/region/r.-1.0.mca") -ne 'clean') { throw 'Cache changed with copy' }
    try { Initialize-SmokeTerrain $cache $copy $target bundle; throw 'Overwrote terrain' }
    catch { if ($_.Exception.Message -notmatch 'metadata-only') { throw } }
    if ((Initialize-SmokeTerrain $cache (New-TestWorld mods) $target other).hit) { throw 'Reused other mods' }
    $seed = New-TestWorld metadata
    Set-Content "$seed/level.dat" other
    if ((Initialize-SmokeTerrain $cache $seed $target bundle).hit) { throw 'Reused other seed' }
    Set-Content "$cache/region/r.-1.0.mca" corrupt
    if ((Initialize-SmokeTerrain $cache (New-TestWorld corrupt) $target bundle).hit) { throw 'Accepted corrupt region' }
    Set-Content "$cache/manifest.json" '{'
    if ((Initialize-SmokeTerrain $cache (New-TestWorld invalid) $target bundle).hit) { throw 'Accepted corrupt manifest' }
    $target = '26.1.2-neoforge'
    $modern = New-TestWorld modern
    Set-Content "$modern/data/minecraft/world_gen_settings.dat" generation
    $next = Initialize-SmokeTerrain $cache $modern $target bundle
    if (!(Publish-SmokeTerrain $cache $world $next.key)) { throw 'Cannot replace cache' }
    if (!(Initialize-SmokeTerrain $cache $modern $target bundle).hit -or
            !(Test-Path "$modern/dimensions/minecraft/overworld/region/r.-1.0.mca")) { throw 'Missing modern terrain' }
    $other = New-TestWorld generation
    Set-Content "$other/data/minecraft/world_gen_settings.dat" changed
    if ((Initialize-SmokeTerrain $cache $other $target bundle).hit) { throw 'Reused other generation settings' }
    Write-Host 'PASS: clean terrain, independent copies, both layouts, invalidation and corruption recovery'
} finally {
    Remove-Item -LiteralPath $root -Recurse -Force
}
