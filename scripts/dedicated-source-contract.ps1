# Shared validation for the fixed compatible dedicated sources and their consumer.
function Get-DedicatedSha256([string]$Text) {
    $hash = [Security.Cryptography.SHA256]::Create()
    try { return ([BitConverter]::ToString($hash.ComputeHash([Text.Encoding]::UTF8.GetBytes($Text))) -replace '-','').ToLowerInvariant() }
    finally { $hash.Dispose() }
}

function Assert-DedicatedPath([string]$Path, [switch]$Tree) {
    if ($IsLinux) {
        if (!$Path.StartsWith('/') -or $Path.Contains('\') -or $Path -match '(^|/)\.\.(/|$)') {
            throw 'Dedicated paths must be absolute local paths without traversal'
        }
        $full = [IO.Path]::GetFullPath($Path).TrimEnd('/')
        if (!$full -or $full -match '^/mnt(/|$)') { throw 'Use a Linux-local dedicated workspace' }
    } else {
        if ($Path -notmatch '^[A-Za-z]:[\\/]' -or $Path -match '(^|[\\/])\.\.([\\/]|$)' -or $Path.Substring(2).Contains(':')) {
            throw 'Dedicated paths must be absolute local paths without traversal or alternate streams'
        }
        $full = [IO.Path]::GetFullPath($Path).TrimEnd('\','/')
        if ($full.Length -le 3) { throw 'A filesystem root is not a dedicated workspace' }
        foreach ($part in $Path.Substring(3).TrimEnd('\','/').Split([char[]]@('\','/'))) {
            if ($part -match '^(?i:con|prn|aux|nul|com[1-9]|lpt[1-9])(?:\.|$)' -or $part.TrimEnd(' ','.') -cne $part) {
                throw 'Dedicated paths cannot name a device or an ambiguous Windows component'
            }
        }
    }
    for ($cursor = $full; $cursor; $cursor = Split-Path -Parent $cursor) {
        if (Test-Path -LiteralPath $cursor) {
            $entry = Get-Item -LiteralPath $cursor -Force
            if ($entry.Attributes -band [IO.FileAttributes]::ReparsePoint) { throw 'Dedicated path has a linked ancestor' }
        }
    }
    if ($Tree -and (Test-Path -LiteralPath $full)) {
        # Enumerate one directory at a time, rejecting links before descending.
        $pending = [Collections.Generic.Queue[string]]::new()
        $pending.Enqueue($full)
        while ($pending.Count) {
            $directory = $pending.Dequeue()
            foreach ($entry in Get-ChildItem -LiteralPath $directory -Force) {
                if ($entry.Attributes -band [IO.FileAttributes]::ReparsePoint) { throw 'Dedicated tree contains a filesystem link' }
                if ($entry.PSIsContainer) { $pending.Enqueue($entry.FullName) }
                else {
                    if ($entry.LinkType) { throw 'Dedicated file is hard-linked' }
                }
            }
        }
    }
    return $full
}

function Assert-DedicatedRoots([string[]]$Roots, [string[]]$ProtectedRoots) {
    foreach ($root in $Roots) {
        Assert-DedicatedPath $root | Out-Null
        for ($ancestor = $root; $ancestor; $ancestor = Split-Path -Parent $ancestor) {
            if ((Test-Path -LiteralPath (Join-Path $ancestor '.git')) -or
                    (Test-Path -LiteralPath (Join-Path $ancestor '.ae2-crafting-time-dedicated-fixture.json'))) {
                throw 'Dedicated writable roots cannot be inside a checkout or existing source'
            }
        }
    }
    for ($i = 0; $i -lt $Roots.Count; $i++) {
        foreach ($other in @($Roots | Select-Object -Skip ($i + 1)) + $ProtectedRoots) {
            $a = [IO.Path]::GetFullPath($Roots[$i]).TrimEnd('\','/')
            $b = [IO.Path]::GetFullPath($other).TrimEnd('\','/')
            if ($a -ieq $b -or $a.StartsWith($b + [IO.Path]::DirectorySeparatorChar,[StringComparison]::OrdinalIgnoreCase) -or
                    $b.StartsWith($a + [IO.Path]::DirectorySeparatorChar,[StringComparison]::OrdinalIgnoreCase)) {
                throw 'Dedicated roots must be distinct and outside protected inputs'
            }
        }
    }
}

function Read-DedicatedJson([string]$Path, [long]$Limit = 10MB) {
    Assert-DedicatedPath $Path | Out-Null
    $file = Get-Item -LiteralPath $Path -Force
    if ($file.PSIsContainer -or $file.Length -gt $Limit) { throw 'Dedicated JSON is missing, non-regular or oversized' }
    $stream = [IO.File]::OpenRead($Path)
    try {
        $bytes = [byte[]]::new($Limit + 1)
        $count = 0
        do { $read = $stream.Read($bytes,$count,$bytes.Length-$count); $count += $read } while ($read -gt 0 -and $count -lt $bytes.Length)
        if ($count -gt $Limit) { throw 'Dedicated JSON exceeded its read bound' }
        $parsed = [Text.Encoding]::UTF8.GetString($bytes,0,$count).TrimStart([char]0xfeff) | ConvertFrom-Json
        return $parsed
    } finally { $stream.Dispose() }
}

function Get-DedicatedTree([string]$Root, [int]$MaxFiles = 20000, [long]$MaxBytes = 4GB) {
    $rootPath = Assert-DedicatedPath $Root -Tree
    $total = 0L
    $files = @(Get-ChildItem -LiteralPath $rootPath -File -Recurse -Force | Where-Object {
        $_.FullName -ne (Join-Path $rootPath '.ae2-crafting-time-dedicated-fixture.json') -and
        $_.FullName -ne (Join-Path $rootPath 'source-seal.json') -and
        $_.FullName -ne (Join-Path $rootPath '.provisioning-quarantine.json')
    } | Sort-Object FullName | ForEach-Object {
        $total += $_.Length
        if ($_.Length -gt 512MB -or $total -gt $MaxBytes) { throw 'Dedicated tree exceeds its byte bound' }
        [ordered]@{path=$_.FullName.Substring($rootPath.Length + 1).Replace('\','/');size=$_.Length
            sha256=(Get-FileHash -LiteralPath $_.FullName -Algorithm SHA256).Hash.ToLowerInvariant()}
    })
    if ($files.Count -gt $MaxFiles) { throw 'Dedicated tree exceeds its file-count bound' }
    return [ordered]@{schema=1;files=$files;bytes=$total}
}

function Assert-DedicatedSeal([string]$Root, [switch]$AllowPendingPublication) {
    Assert-DedicatedPath $Root -Tree | Out-Null
    if (!$AllowPendingPublication -and (Test-Path -LiteralPath (Join-Path $Root '.provisioning-quarantine.json'))) {
        throw 'Source publication is pending or quarantined; reuse refused'
    }
    $markerPath = Join-Path $Root '.ae2-crafting-time-dedicated-fixture.json'
    $marker = Read-DedicatedJson $markerPath
    if ($marker.schema -ne 2 -or $marker.role -ne 'source' -or $marker.sourceFixtureId -ne 'ae2-crafting-time' -or
            $marker.provisioning.schema -ne 1 -or $marker.provisioning.sealPath -cne 'source-seal.json' -or
            $marker.provisioning.sourceKey -cnotmatch '^[a-f0-9]{64}$') { throw 'Invalid provisioned source identity' }
    $sealPath = Join-Path $Root 'source-seal.json'
    if ((Get-FileHash -LiteralPath $sealPath -Algorithm SHA256).Hash -ine $marker.provisioning.sealSha256) {
        throw 'Source seal changed; quarantine the source without deleting it'
    }
    $seal = Read-DedicatedJson $sealPath
    $tree = Get-DedicatedTree $Root
    [string[]]$expected = @($seal.files | ForEach-Object { "$($_.path)|$($_.size)|$($_.sha256)" })
    [string[]]$actual = @($tree.files | ForEach-Object { "$($_.path)|$($_.size)|$($_.sha256)" })
    [Array]::Sort($expected, [StringComparer]::Ordinal)
    [Array]::Sort($actual, [StringComparer]::Ordinal)
    if ($seal.schema -ne 1 -or $seal.bytes -ne $tree.bytes -or $expected.Count -ne $actual.Count -or
            (($expected -join "`n") -cne ($actual -join "`n"))) {
        throw 'Source inventory changed; quarantine the source without deleting it'
    }
    return $marker
}

function Assert-DedicatedPublicationPaths([string]$Destination, $Seal) {
    $rootPath = [IO.Path]::GetFullPath($Destination).TrimEnd('\','/')
    # Windows PowerShell 5 filesystem cmdlets use legacy MAX_PATH: 260 includes
    # the terminating NUL. Check the final keyed root, not the shorter staging root.
    foreach ($relative in @($Seal.files.path) + @('source-seal.json','.ae2-crafting-time-dedicated-fixture.json','.provisioning-quarantine.json')) {
        $path = $rootPath + '\' + $relative.Replace('/','\')
        if ($path.Length -ge 260) { throw "Published source path reaches legacy MAX_PATH ($($path.Length) characters); choose a shorter SourceRoot: $relative" }
    }
}

function Publish-DedicatedSource([string]$Staging, [string]$Destination, $Result) {
    $Result.cleanup = 'NOT_PUBLISHED'
    Assert-DedicatedSeal $Staging | Out-Null
    Assert-DedicatedPublicationPaths $Destination (Read-DedicatedJson (Join-Path $Staging 'source-seal.json'))
    # Establish durable fail-closed state before the directory can become visible
    # under a source key. Never publish if this exclusive marker write fails.
    New-Item -ItemType File -Path (Join-Path $Staging '.provisioning-quarantine.json') `
        -Value '{"schema":1,"result":"UNVALIDATED"}' -ErrorAction Stop | Out-Null
    foreach ($file in Get-ChildItem -LiteralPath $Staging -File -Recurse -Force) { $file.IsReadOnly = $true }
    Move-Item -LiteralPath $Staging -Destination $Destination
    $Result.cleanup = 'RETAINED_UNVALIDATED_SOURCE'
    $Result.quarantinedSource = $Destination
    # Only this publication step may validate the underlying inventory while the
    # marker remains. Any failure below retains it; normal consumers always reject it.
    Assert-DedicatedSeal $Destination -AllowPendingPublication | Out-Null
    $Result.sourceMarkerSha256 = (Get-FileHash -LiteralPath (Join-Path $Destination '.ae2-crafting-time-dedicated-fixture.json')).Hash
    # Clearing pending is the last fallible operation, after destination validation.
    Remove-Item -LiteralPath (Join-Path $Destination '.provisioning-quarantine.json') -Force -ErrorAction Stop
    $Result.source = $Destination; $Result.result = 'PREPARED'; $Result.cleanup = 'PUBLISHED'
    $Result.quarantinedSource = $null
}

function Get-DedicatedGraph([string]$Target, [string]$BundleDirectory, [string]$PreparedLaunch) {
    $rows = Get-Content -LiteralPath (Join-Path $PSScriptRoot 'release-matrix.json') -Raw | ConvertFrom-Json
    $pins = Get-Content -LiteralPath (Join-Path $PSScriptRoot 'run-client-versions.json') -Raw | ConvertFrom-Json
    $row = @($rows | Where-Object id -eq $Target)
    $pin = @($pins | Where-Object id -eq $Target)
    if ($Target -notin @('1.20.1-forge','1.20.1-fabric','1.21.1-neoforge','26.1.2-neoforge') -or $row.Count -ne 1 -or $pin.Count -ne 1) {
        throw 'Unsupported dedicated target'
    }
    $profile = Read-DedicatedJson (Join-Path $BundleDirectory 'profile.json')
    $launch = Read-DedicatedJson $PreparedLaunch
    $identity = Read-DedicatedJson (Join-Path $BundleDirectory 'bundle-identity.json')
    $java = if ($Target -like '1.20.1-*') { 17 } elseif ($Target -eq '1.21.1-neoforge') { 21 } else { 25 }
    if ($profile.schema -ne 1 -or $profile.target -ne $Target -or $profile.profile -cne 'compatible' -or
            $profile.java -ne $java -or $profile.loader -cne $pin[0].compatible.loader_version -or
            $profile.ae2 -cne $pin[0].compatible.ae2_version -or $launch.target -ne $Target -or $launch.java -ne $java) {
        throw 'Dedicated target, compatible pins, prepared launch or Java mismatch'
    }
    Assert-DedicatedPath $BundleDirectory -Tree | Out-Null
    & (Join-Path $PSScriptRoot 'use-ui-smoke-bundle-cache.ps1') -Mode Reuse -CacheDirectory $BundleDirectory `
        -HeadSha $identity.headSha -Fingerprint $identity.fingerprint -Target $Target -Profile compatible `
        -GraphId $identity.graphId -BaseOnly:([bool]$identity.baseOnly) -ProjectId $identity.projectId | Out-Null
    $loaderVersion = $profile.loader -replace ('^' + [regex]::Escape($row[0].minecraftVersion) + '-'),''
    if (!@($launch.arguments | Where-Object { $_ -match "(^|[-])$([regex]::Escape($loaderVersion))($|[-])" }).Count) {
        throw 'Prepared client loader does not match the exact compatible loader'
    }
    $names = @(Read-DedicatedJson (Join-Path $BundleDirectory 'mods/.ae2-crafting-time-run-mods.json'))
    $files = @(Get-ChildItem -LiteralPath (Join-Path $BundleDirectory 'mods') -File -Filter '*.jar')
    if ($names.Count -ne $files.Count -or @($names | Select-Object -Unique).Count -ne $names.Count -or
            @(Compare-Object @($names | Sort-Object) @($files.Name | Sort-Object)).Count) { throw 'Bundle mod inventory mismatch' }
    # Split consumers are project artifacts, not part of the native dependency graph.
    # Only the exact milestone versions and selected target may be excluded.
    $targetParts = $Target.Split('-')
    $splitSuffix = "$($targetParts[1])-$($targetParts[0]).jar"
    $versions = ConvertFrom-StringData (Get-Content -Raw -LiteralPath "$PSScriptRoot/../gradle/mod-versions.properties")
    foreach ($key in @($versions.Keys)) {
        if ($versions["$key.$Target"]) { $versions[$key] = $versions["$key.$Target"] }
    }
    $splitConsumers = @("ae2-crafting-core-$($versions.coreVersion)-$splitSuffix",
        "ae2-crafting-time-$($versions.timeVersion)-$splitSuffix", "ae2-crafting-guide-$($versions.guideVersion)-$splitSuffix",
        "ae2-crafting-issues-monitor-$($versions.monitorVersion)-$splitSuffix", "ae2-crafting-debug-$($versions.debugVersion)-$splitSuffix")
    $splitArtifacts = @($splitConsumers) + @($splitConsumers | ForEach-Object { $_.Replace('.jar','-test-driver.jar') })
    if (@($files | Where-Object { $_.Name -like 'ae2-crafting-*.jar' -and $_.Name -cnotin $splitArtifacts }).Count) {
        throw 'Dedicated graph contains an unreviewed split artifact name or version'
    }
    $dependencies = @($files | Where-Object { $_.Name -cnotin $splitArtifacts } | Sort-Object Name)
    $m4Group = if ($identity.graphId -cmatch '^m4-([a-z0-9]+)$') { $Matches[1] } else { $null }
    $m4Graph = $null
    if ($m4Group) {
        $inventory = Read-DedicatedJson (Join-Path $PSScriptRoot 'core-integration-graphs.json') 1MB
        $targetGraphs = $inventory.graphs.PSObject.Properties[$Target]
        $selected = if ($targetGraphs) { $targetGraphs.Value.PSObject.Properties[$m4Group] } else { $null }
        if ($inventory.schema -ne 1 -or !$selected -or $selected.Value.graphId -cne $identity.graphId -or
                $identity.baseOnly -ne $false -or $profile.dependencyMode -cne 'catalogue' -or
                (@($identity.projectId | Sort-Object -CaseSensitive) -join ',') -cne
                    (@($selected.Value.projectIds | Sort-Object -CaseSensitive) -join ',') -or
                @($selected.Value.projectIds | Select-Object -Unique).Count -ne @($selected.Value.projectIds).Count) {
            throw 'M4 graph seal, profile mode or selected project IDs disagree with the reviewed inventory'
        }
        $m4Graph = $selected.Value
        $baseProjects = @('XxWD5pD3') + $(if ($Target -eq '1.20.1-fabric') { @('P7dR8mSH') } else { @('Ck4E7v7R') })
        $selectedIds = @($m4Graph.projectIds) + $baseProjects
        $modIds = @($m4Graph.artifacts | ForEach-Object modIds)
        $compatibleAppMek = $Target -eq '1.21.1-neoforge' -and $m4Group -eq 'resource' -and
            @($m4Graph.artifacts | Where-Object { $_.fileName -ceq 'Applied-Mekanistics-1.6.3.jar' -and
                $_.modIds -contains 'appmek' }).Count -eq 1
        foreach ($artifact in @($m4Graph.artifacts)) {
            # Mekanism's raw conflict is appmek <=1.6.0-alpha.2; reviewed 1.6.3 is outside it.
            $activeConflicts = @($artifact.conflicts | Where-Object { $_ -in $modIds -and
                !($compatibleAppMek -and $_ -ceq 'appmek' -and $artifact.modIds -contains 'mekanism') })
            if ($artifact.projectId -notin @($m4Graph.projectIds) -or
                    @($artifact.requiredProjectIds | Where-Object { $_ -notin $selectedIds }).Count -or
                    $activeConflicts.Count) {
                throw "M4 graph has an unselected dependency or active conflict: $($artifact.projectId)"
            }
            $actual = @($dependencies | Where-Object Name -CEQ $artifact.fileName)
            if ($actual.Count -ne 1 -or
                    (Get-FileHash -LiteralPath $actual[0].FullName -Algorithm SHA256).Hash -ine $artifact.sha256) {
                throw "M4 graph artifact missing or changed: $($artifact.fileName)"
            }
        }
    }
    $chemical = @($dependencies | Where-Object Name -Like 'applied-mekanistics-*').Count -eq 1
    if ($chemical -and $Target -notin @('1.20.1-forge','1.21.1-neoforge')) { throw 'Unsupported chemical graph' }
    if (!$m4Graph -and ([bool]$identity.baseOnly -eq $chemical -or $profile.dependencyMode -cne $(if ($chemical) {'catalogue'} else {'base'}))) {
        throw 'Dedicated graph must be explicitly native or focused AppMek'
    }
    $expected = @($(if ($Target -like '*-neoforge') {"appliedenergistics2-$($profile.ae2).jar"}
        else {"appliedenergistics2-$($row[0].loader)-$($profile.ae2).jar"}))
    if ($Target -eq '1.20.1-fabric') { $expected += "fabric-api-$($pin[0].compatible.fabric_api_version).jar" }
    else { $expected += "guideme-$(@($pin[0].compatible.versions | Where-Object project_id -eq 'Ck4E7v7R')[0].version).jar" }
    if ($m4Graph) {
        $expected += @($m4Graph.artifacts | ForEach-Object fileName)
    } elseif ($chemical) {
        $appmek = @($pin[0].compatible.versions | Where-Object project_id -eq 'IiATswDj')[0].version
        $mekanism = @($pin[0].compatible.versions | Where-Object project_id -eq 'Ce6I4WUE')[0].version
        $expected += "applied-mekanistics-$appmek.jar", "Mekanism-$($row[0].minecraftVersion)-$mekanism.jar"
    }
    if (@(Compare-Object @($expected | Sort-Object) @($dependencies.Name | Sort-Object)).Count) {
        throw 'Unknown, client-only, missing or differently pinned dedicated dependency'
    }
    $dependencyIdentity = @($dependencies | ForEach-Object {
        [ordered]@{name=$_.Name;sha256=(Get-FileHash -LiteralPath $_.FullName -Algorithm SHA256).Hash.ToLowerInvariant()}
    })
    $installer = switch ($Target) {
        '1.20.1-forge' { "https://maven.minecraftforge.net/net/minecraftforge/forge/$($profile.loader)/forge-$($profile.loader)-installer.jar" }
        '1.20.1-fabric' { 'https://maven.fabricmc.net/net/fabricmc/fabric-installer/1.1.2/fabric-installer-1.1.2.jar' }
        default { "https://maven.neoforged.net/releases/net/neoforged/neoforge/$($profile.loader)/neoforge-$($profile.loader)-installer.jar" }
    }
    $launcher = if ($Target -eq '1.20.1-fabric') {'fabric-server-launch.jar'} elseif ($Target -eq '1.20.1-forge') {
        "libraries/net/minecraftforge/forge/$($profile.loader)/win_args.txt"
    } else { "libraries/net/neoforged/neoforge/$($profile.loader)/win_args.txt" }
    return [ordered]@{target=$Target;java=$java;loader=$profile.loader;minecraft=$row[0].minecraftVersion
        graph=$(if ($m4Graph){$identity.graphId}elseif($chemical){'appmek'}else{'native'});dependencies=$dependencyIdentity
        installerUrl=$installer;launcher=$launcher;bundleSha256=$identity.bundleSha256;headSha=$identity.headSha}
}
