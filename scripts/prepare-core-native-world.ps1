param(
    [Parameter(Mandatory)][ValidateSet('1.20.1-forge','1.20.1-fabric','1.21.1-neoforge','26.1.2-neoforge')][string]$Target,
    [Parameter(Mandatory)][string]$SourceWorldDirectory,
    [Parameter(Mandatory)][string]$DestinationWorldDirectory,
    [string]$M1ArchiveDirectory,
    [ValidateSet('native','profiling-disabled','history-disabled')][string]$Mode = 'native',
    [int]$X = 16,
    [int]$Y = 80,
    [int]$Z = 16
)
$ErrorActionPreference = 'Stop'
$source = [IO.Path]::GetFullPath($SourceWorldDirectory)
$destination = [IO.Path]::GetFullPath($DestinationWorldDirectory)
if (!(Test-Path -LiteralPath $source -PathType Container) -or
        !(Test-Path -LiteralPath (Join-Path $source 'level.dat') -PathType Leaf) -or
        (Test-Path -LiteralPath $destination) -or
        $destination.StartsWith($source.TrimEnd('\') + '\', [StringComparison]::OrdinalIgnoreCase) -or
        $source.StartsWith($destination.TrimEnd('\') + '\', [StringComparison]::OrdinalIgnoreCase)) {
    throw 'Core preparation requires a stopped source world and a fresh, separate destination'
}
$nativePath = Join-Path $source '.ae2-crafting-time-native-world.json'
if (!(Test-Path -LiteralPath $nativePath -PathType Leaf)) { throw 'Source has no native-world attestation' }
$native = Get-Content -LiteralPath $nativePath -Raw | ConvertFrom-Json
if ($native.target -cne $Target -or $native.stopped -ne $true -or
        $native.driverRegistryClean -ne $true -or
        $native.levelDatSha256 -ine (Get-FileHash -LiteralPath (Join-Path $source 'level.dat') -Algorithm SHA256).Hash) {
    throw 'Source native-world identity or clean-stop attestation failed'
}
if (@(Get-Item -LiteralPath $source) + @(Get-ChildItem -LiteralPath $source -Recurse -Force) |
        Where-Object { $_.Attributes -band [IO.FileAttributes]::ReparsePoint }) {
    throw 'Core source world contains filesystem links'
}
$restart = !$M1ArchiveDirectory
if ($restart -and !(Test-Path -LiteralPath (Join-Path $source '.ae2-crafting-core-fixture.json') -PathType Leaf)) {
    throw 'Restart phase requires a previously marked Core world'
}
$transplants = @()
$archive = $null
$m1World = $null
$manifest = @{}
if (!$restart) {
    $archive = [IO.Path]::GetFullPath($M1ArchiveDirectory)
    $sumPath = Join-Path $archive 'SHA256SUMS'
    if (!(Test-Path -LiteralPath $sumPath -PathType Leaf)) { throw 'M1 archive lacks SHA256SUMS' }
    foreach ($line in Get-Content -LiteralPath $sumPath) {
        if ($line -cnotmatch '^([A-Fa-f0-9]{64})  (.+)$') { throw 'Malformed M1 SHA256SUMS line' }
        if ([IO.Path]::IsPathRooted($Matches[2]) -or $Matches[2] -match '(^|[\\/])\.\.([\\/]|$)') {
            throw 'M1 manifest path escapes its archive'
        }
        if ($manifest.ContainsKey($Matches[2])) { throw 'Duplicate M1 manifest path' }
        $manifest[$Matches[2]] = $Matches[1].ToUpperInvariant()
    }
    foreach ($item in $manifest.GetEnumerator()) {
        $file = Join-Path $archive $item.Key
        if (!(Test-Path -LiteralPath $file -PathType Leaf) -or
                (Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash -ine $item.Value) {
            throw "M1 archive hash mismatch: $($item.Key)"
        }
    }
    $profile = Get-Content -LiteralPath (Join-Path $archive 'evidence/profile.json') -Raw | ConvertFrom-Json
    if ($profile.target -cne $Target -or $profile.schema -ne 1) { throw 'M1 archive target/profile mismatch' }
    $worlds = @(Get-ChildItem -LiteralPath (Join-Path $archive 'saves') -Directory)
    if ($worlds.Count -ne 1) { throw 'M1 archive must contain exactly one saved world' }
    $m1World = $worlds[0]
    $worldRelative = "saves\$($m1World.Name)"
    if ($Target -eq '26.1.2-neoforge') {
        $savedRelatives = @('dimensions\minecraft\overworld\data\ae2craftingtime\ae2-crafting-time.dat',
            'data\ae2-crafting-time.dat')
    } else { $savedRelatives = @('data\ae2-crafting-time.dat') }
    $savedRelatives += 'serverconfig\ae2craftingtime-server.toml'
    foreach ($relative in $savedRelatives) {
        $manifestKey = "$worldRelative\$relative"
        $m1File = Join-Path $archive $manifestKey
        if (!$manifest.ContainsKey($manifestKey) -or !(Test-Path -LiteralPath $m1File -PathType Leaf) -or
                (Get-FileHash -LiteralPath $m1File -Algorithm SHA256).Hash -ine $manifest[$manifestKey]) {
            throw "M1 manifest hash mismatch: $manifestKey"
        }
        $transplants += [ordered]@{relative=$relative;source=$m1File;sha256=$manifest[$manifestKey]}
    }
}
Copy-Item -LiteralPath $source -Destination $destination -Recurse
foreach ($item in $transplants) {
    $targetFile = Join-Path $destination $item.relative
    New-Item -ItemType Directory -Path (Split-Path -Parent $targetFile) -Force | Out-Null
    Copy-Item -LiteralPath $item.source -Destination $targetFile -Force
    if ((Get-FileHash -LiteralPath $targetFile -Algorithm SHA256).Hash -ine $item.sha256) {
        throw "Transplant copy changed bytes: $($item.relative)"
    }
}
$configPath = Join-Path $destination 'serverconfig/ae2craftingtime-server.toml'
if (!(Test-Path -LiteralPath $configPath -PathType Leaf)) { throw 'Core world lacks server options' }
$configLines = @(Get-Content -LiteralPath $configPath | Where-Object { $_ -notmatch '^\s*(enabled|saveHistory|craftingSuspension)\s*=' })
$configLines += "enabled = $(if($Mode -eq 'profiling-disabled'){'false'}else{'true'})"
$configLines += "saveHistory = $(if($Mode -eq 'history-disabled'){'false'}else{'true'})"
if ($Target -eq '1.20.1-forge') { $configLines += 'craftingSuspension = true' }
[IO.File]::WriteAllLines($configPath, [string[]]$configLines, [Text.UTF8Encoding]::new($false))
$copyNativePath = Join-Path $destination '.ae2-crafting-time-native-world.json'
[IO.File]::WriteAllText($copyNativePath, ($native | ConvertTo-Json -Depth 12), [Text.UTF8Encoding]::new($false))
$corePath = Join-Path $destination '.ae2-crafting-core-fixture.json'
$core = if ($restart) { Get-Content -LiteralPath $corePath -Raw | ConvertFrom-Json } else { [pscustomobject]@{} }
foreach ($property in @{
    sourceFixtureId='ae2-crafting-core';disposableWorldId=([guid]::NewGuid().ToString('N'));
    x=$X;y=$Y;z=$Z;outputId='minecraft:smooth_stone';mode=$Mode
}.GetEnumerator()) {
    $core | Add-Member -NotePropertyName $property.Key -NotePropertyValue $property.Value -Force
}
if (!$restart) {
    $core | Add-Member -NotePropertyName historicalDiamondAmount -NotePropertyValue 4 -Force
    $core | Add-Member -NotePropertyName historicalDiamondDurationTicks -NotePropertyValue 60 -Force
}
[IO.File]::WriteAllText($corePath, ($core | ConvertTo-Json -Depth 12), [Text.UTF8Encoding]::new($false))
$receipt = [ordered]@{schema=1;target=$Target;phase=$(if($restart){'restart'}else{'m1-transplant'});
    mode=$Mode;sourceWorld=$source;destinationWorld=$destination;sourceLevelDatSha256=$native.levelDatSha256;
    destinationLevelDatSha256=(Get-FileHash -LiteralPath (Join-Path $destination 'level.dat') -Algorithm SHA256).Hash;
    m1ManifestSha256=$(if($restart){$null}else{(Get-FileHash -LiteralPath $sumPath -Algorithm SHA256).Hash});
    transplants=@($transplants | ForEach-Object { [ordered]@{relative=$_.relative;sha256=$_.sha256} });
    serverConfigSha256=(Get-FileHash -LiteralPath $configPath -Algorithm SHA256).Hash;
    nativeMarkerSha256=(Get-FileHash -LiteralPath $copyNativePath -Algorithm SHA256).Hash;
    coreMarkerSha256=(Get-FileHash -LiteralPath $corePath -Algorithm SHA256).Hash}
$receipt | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath (Join-Path $destination '.ae2-crafting-core-preparation.json') -Encoding UTF8
$receipt
