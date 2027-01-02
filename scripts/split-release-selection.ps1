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
            if ($release.tag_name -cnotmatch '^(?:(core|guide|monitor|debug|standalone)-)?release-(\d+\.\d+\.\d+|patch-[0-9a-f]{12})$') { continue }
            $id = if ($Matches[1]) { $Matches[1] } else { 'time' }
            $tagVersion = $Matches[2]
            $item = $config.products | Where-Object id -eq $id
            foreach ($target in $targets) {
                if ($target.products -and $id -notin $target.products) { continue }
                $key = "$id/$($target.id)"
                if ($published.ContainsKey($key)) { continue }
                $stem = [regex]::Escape($item.stem)
                $suffix = [regex]::Escape("-$($target.loader)-$($target.minecraftVersion).jar")
                $pattern = "^$stem-(\d+\.\d+\.\d+)$suffix$"
                $assets = @($release.assets | Where-Object name -cmatch $pattern)
                if (!$assets.Count) { continue }
                $name = $assets[0].name
                $version = [regex]::Match($name, $pattern).Groups[1].Value
                if ($tagVersion -notlike 'patch-*' -and $tagVersion -ne $version) { throw "Unexpected version for $name" }
                if (!$latest[$id] -or [version]$version -gt [version]$latest[$id]) { $latest[$id] = $version }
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
        # The first release of each legacy port has no earlier file to compare.
        if ($row.target -in '1.16.5-forge','1.16.5-fabric','1.18.2-fabric','1.18.2-forge','1.19.2-fabric','1.19.2-forge') { continue }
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

function Get-NextVersion($row, $history, $features) {
    $id = $row.product
    if ($id -in $features) {
        $latest = [version]$history.latest[$id]
        if (!$latest) { throw "Missing feature baseline for $id" }
        return "$($latest.Major).$($latest.Minor + 1).0"
    }
    $old = $history.assets["$id/$($row.target)"]
    if (!$old) { return $row.version }
    $v = [version]$old.version
    return "$($v.Major).$($v.Minor).$($v.Build + 1)"
}

function Set-PlannedVersions($selected, $history, $features) {
    foreach ($row in $selected) {
        $key = "$($row.product)Version"
        $next = Get-NextVersion $row $history $features
        if ($row.product -in $features) { $versions[$key] = $next }
        $override = "$key.$($row.target)"
        if ($next -eq $versions[$key]) { $versions.Remove($override) }
        else { $versions[$override] = $next }
        Write-Host "$($row.product)/$($row.target) -> $next"
    }
    if ($selected.Count) {
        $lines = foreach ($key in ($versions.Keys | Sort-Object)) { "$key=$($versions[$key])" }
        [IO.File]::WriteAllText($versionPath, ($lines -join "`n") + "`n", [Text.UTF8Encoding]::new($false))
    }
}

function Get-ReleaseTag($id, $files) {
    $prefix = if ($id -eq 'time') { 'release' } else { "$id-release" }
    $unique = @($files.version | Sort-Object -Unique)
    if ($unique.Count -eq 1 -and $files.Count -eq @($rows | Where-Object product -eq $id).Count) {
        return "$prefix-$($unique[0])"
    }
    # A later patch on another loader can legitimately reuse the same version.
    $bytes = [Text.Encoding]::UTF8.GetBytes(($files.fileName | Sort-Object) -join ',')
    $hash = [Convert]::ToHexString([Security.Cryptography.SHA256]::HashData($bytes)).ToLowerInvariant()
    return "$prefix-patch-$($hash.Substring(0,12))"
}
