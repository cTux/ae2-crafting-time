# A partial release advances only the targets it actually shipped.
function Get-PublishedTargets {
    $published = @{}
    $latest = @{}
    for ($page = 1; $published.Count -lt $rows.Count; $page++) {
        $response = & gh api "repos/cTux/ae2-crafting-time/releases?per_page=30&page=$page"
        if ($LASTEXITCODE -or !$response) { throw 'Cannot read GitHub release history' }
        $releases = @($response | ConvertFrom-Json)
        foreach ($release in $releases) {
            if ($release.draft -or $release.prerelease) { continue }
            if ($release.tag_name -cnotmatch '^(?:(core|guide|monitor|debug|standalone)-)?release-(\d+\.\d+\.\d+)$') { continue }
            $id = if ($Matches[1]) { $Matches[1] } else { 'time' }
            $version = $Matches[2]
            if (!$latest[$id]) { $latest[$id] = $version }
            $item = $config.products | Where-Object id -eq $id
            foreach ($target in $targets) {
                if ($target.products -and $id -notin $target.products) { continue }
                $key = "$id/$($target.id)"
                if ($published.ContainsKey($key)) { continue }
                $name = "$($item.stem)-$version-$($target.loader)-$($target.minecraftVersion).jar"
                $assets = @($release.assets | Where-Object name -ceq $name)
                if (!$assets.Count) { continue }
                if ($assets.Count -ne 1 -or $assets[0].digest -cnotmatch '^sha256:[0-9a-f]{64}$') {
                    throw "Missing or ambiguous published digest for $name"
                }
                $published[$key] = @{ tag=$release.tag_name; version=$version; name=$name; hash=$assets[0].digest.Substring(7) }
            }
        }
        if ($releases.Count -lt 30) { break }
    }
    foreach ($row in $rows) {
        if ($published.ContainsKey("$($row.product)/$($row.target)")) { continue }
        if ($row.product -eq 'standalone' -and !$latest.standalone) { continue }
        # The first release of each legacy Forge port has no earlier file to compare.
        if ($row.target -in '1.18.2-forge','1.19.2-forge') { continue }
        throw "Incomplete GitHub release history for $($row.product)/$($row.target)"
    }
    return @{ assets=$published; latest=$latest }
}

function Get-ChangedFiles($history) {
    $cache = Join-Path $root 'build/release-baselines'
    New-Item -ItemType Directory -Force -Path $cache | Out-Null
    $pairs = @()
    foreach ($row in $rows) {
        $old = $history.assets["$($row.product)/$($row.target)"]
        if (!$old) { $row.fileName; continue }
        if ($row.sha256 -eq $old.hash) { continue }
        $path = Join-Path $cache $old.hash
        if (!(Test-Path -LiteralPath $path)) {
            & gh release download $old.tag --repo cTux/ae2-crafting-time --pattern $old.name --output $path
            if ($LASTEXITCODE) { throw "Cannot download $($old.name)" }
        }
        if ((Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash -ne $old.hash) {
            throw "Published hash mismatch for $($old.name). Clear the cached file at $path and retry."
        }
        $pairs += @{
            file=$row.fileName; product=$row.product; version=$row.version; previous=$old.version
            local=(Join-Path $root "build/split-artifacts/$($row.target)/$($row.fileName)"); published=$path
        }
    }
    if ($pairs.Count) {
        $result = ConvertTo-Json -InputObject $pairs -Compress | & python "$PSScriptRoot/compare-split-jars.py"
        if ($LASTEXITCODE -or !$result) { throw 'Split JAR comparison failed' }
        $result | ConvertFrom-Json
    }
}
