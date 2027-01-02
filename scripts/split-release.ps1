param(
    [ValidateSet('Compare', 'Prepare', 'Preview', 'Stage', 'Verify', 'Check1165')][string]$Mode = 'Compare',
    [string[]]$FeatureProduct,
    [string[]]$IncludeProduct,
    [string[]]$IncludeTarget,
    [string]$ApprovalDigest,
    [switch]$AuthorSettingsVerified,
    [switch]$AuthorFileListVerified,
    [string]$ReceiptDirectory = (Join-Path (Split-Path -Parent $PSScriptRoot) '.split-release')
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$config = Get-Content (Join-Path $PSScriptRoot 'split-release.json') -Raw | ConvertFrom-Json
$targets = @(Get-Content (Join-Path $PSScriptRoot 'release-matrix.json') -Raw | ConvertFrom-Json)
$versionPath = Join-Path $root 'gradle/mod-versions.properties'
$versions = ConvertFrom-StringData (Get-Content -Raw -LiteralPath $versionPath)
function Get-TargetVersion($id, $target) {
    $value = $versions["$($id)Version.$target"]
    if (!$value) { $value = $versions["$($id)Version"] }
    if ($value -notmatch '^\d+\.\d+\.\d+$') { throw "Invalid version for $id/$target" }
    return $value
}

function Write-Json([string]$path, $value) {
    $parent = Split-Path -Parent $path
    if (-not (Test-Path $parent)) { New-Item -ItemType Directory -Force $parent | Out-Null }
    $temp = "$path.tmp"
    [IO.File]::WriteAllText($temp, ($value | ConvertTo-Json -Depth 12), (New-Object Text.UTF8Encoding($false)))
    Move-Item -LiteralPath $temp -Destination $path -Force
}

function Safe-Diagnostic([string]$value) {
    $safe = $value -replace [regex]::Escape($env:CURSEFORGE_TOKEN), '[redacted]'
    $safe = $safe -replace '(?i)(token|authorization|api.key)\s*[=:]\s*[^\s,}\"]+', '$1=[redacted]'
    if ($safe.Length -gt 1000) { $safe = $safe.Substring(0, 1000) }
    return $safe
}

function Read-ZipText($archive, [string]$name) {
    $entry = $archive.GetEntry($name)
    if (-not $entry) { throw "Missing $name" }
    $reader = New-Object IO.StreamReader($entry.Open(), [Text.Encoding]::UTF8)
    try { return $reader.ReadToEnd() } finally { $reader.Dispose() }
}

function Assert-Artifact($item, $target, [string]$path) {
    if ($item.id -eq 'standalone') {
        $parts = foreach ($id in 'core','time','guide') {
            if ($target.products -and $id -notin $target.products) { continue }
            $part = $config.products | Where-Object id -eq $id
            Join-Path (Split-Path -Parent $path) "$($part.stem)-$(Get-TargetVersion $id $target.id)-$($target.loader)-$($target.minecraftVersion).jar"
        }
        & python "$PSScriptRoot/standalone.py" verify $target.id $path @parts
        if ($LASTEXITCODE) { throw "Invalid Standalone bundle: $path" }
        # These exact files have already passed the individual archive checks.
        return $rows | Where-Object { $_.target -eq $target.id -and $_.product -in 'core','time','guide' } |
            ForEach-Object { $_.archiveDependencies } | Where-Object { $_.id -notin 'ae2craftingcore','ae2craftingtime' } |
            Sort-Object { $_.id } -Unique
    }
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $zip = [IO.Compression.ZipFile]::OpenRead($path)
    try {
        $names = @($zip.Entries | ForEach-Object FullName)
        if (@($names | Where-Object { $_ -match '(?i)(test.driver|driverbootstrap|testdriver)' }).Count) {
            throw "Driver content found in $path"
        }
        $legacy = $target.minecraftVersion -eq '1.16.5'
        $expected = @('ae2')
        if ($legacy) { $expected = @('appliedenergistics2') }
        if ($item.id -ne 'core') { $expected += 'ae2craftingcore' }
        if (!$legacy -and $item.id -eq 'guide' -and $target.loader -ne 'fabric' -and $target.id -notin '1.16.5-forge','1.18.2-forge','1.19.2-forge') { $expected += 'guideme' }
        $dependencies = @()
        if ($target.loader -eq 'fabric') {
            $meta = Read-ZipText $zip 'fabric.mod.json' | ConvertFrom-Json
            if ($meta.id -ne $item.modId -or $meta.version -ne $item.version -or $meta.depends.minecraft -ne $target.minecraftVersion) {
                throw "Fabric identity or game mismatch: $path"
            }
            if ($legacy) { $expected += 'fabric' }
            elseif (($target.id -in '1.18.2-fabric','1.19.2-fabric' -and $item.id -eq 'time') -or $item.id -in @('guide', 'monitor', 'debug')) { $expected += 'fabric-api' }
            foreach ($dep in @('fabricloader', 'java') + $expected) {
                if (-not $meta.depends.PSObject.Properties[$dep]) { throw "Missing Fabric dependency $dep in $path" }
            }
            if ($item.id -eq 'guide' -and $meta.depends.PSObject.Properties['guideme']) { throw "Fabric Guide must use AE2's native guide" }
            if (!$legacy -and $item.id -eq 'core' -and ($meta.breaks.ae2craftingtime -ne '<2.0.0' -or $meta.breaks.ae2issuesmonitor -ne '<1.1.0')) {
                throw "Core compatibility boundary missing in $path"
            }
            foreach ($property in $meta.depends.PSObject.Properties) {
                $dependencies += [ordered]@{ id = $property.Name; range = [string]$property.Value; relation = 'required' }
            }
            if ($meta.breaks) {
                foreach ($property in $meta.breaks.PSObject.Properties) {
                    $dependencies += [ordered]@{ id = $property.Name; range = [string]$property.Value; relation = 'incompatible' }
                }
            }
        } else {
            $metaPath = if ($target.loader -eq 'forge') { 'META-INF/mods.toml' } else { 'META-INF/neoforge.mods.toml' }
            $meta = Read-ZipText $zip $metaPath
            if ($meta -notmatch [regex]::Escape("modId=`"$($item.modId)`"") -or
                $meta -notmatch [regex]::Escape("version=`"$($item.version)`"") -or
                $meta -notmatch [regex]::Escape("versionRange=`"[$($target.minecraftVersion)]`"") ) {
                throw "Loader identity or game mismatch: $path"
            }
            foreach ($dep in @($target.loader) + $expected) {
                $section = @($meta -split '\[\[dependencies\.' | Where-Object { $_ -match [regex]::Escape("modId=`"$dep`"") })
                if ($section.Count -ne 1 -or $section[0] -notmatch $(if ($target.loader -eq 'forge') { 'mandatory=true' } else { 'type="REQUIRED"' })) {
                    throw "Missing required loader dependency $dep in $path"
                }
            }
            foreach ($section in @($meta -split '\[\[dependencies\.' | Select-Object -Skip 1)) {
                if ($section -notmatch 'modId="([^"]+)"' -or $section -notmatch 'versionRange="([^"]+)"') { throw "Unparseable loader dependency in $path" }
                $depId = [regex]::Match($section, 'modId="([^"]+)"').Groups[1].Value
                $range = [regex]::Match($section, 'versionRange="([^"]+)"').Groups[1].Value
                $relation = if ($section -match 'mandatory=false|type="OPTIONAL"') { 'optional' } else { 'required' }
                $dependencies += [ordered]@{ id = $depId; range = $range; relation = $relation }
            }
        }
        return $dependencies
    } finally { $zip.Dispose() }
}

function Get-Relations($item, $target) {
    $slugs = @('applied-energistics-2')
    if ($item.id -notin 'core','standalone') { $slugs += 'ae2-crafting-core' }
    if ($item.id -in 'guide','standalone' -and $target.loader -ne 'fabric' -and
        $target.id -notin '1.16.5-forge','1.18.2-forge','1.19.2-forge') { $slugs += 'guideme' }
    if ($target.loader -eq 'fabric' -and ($target.minecraftVersion -eq '1.16.5' -or ($target.id -in '1.18.2-fabric','1.19.2-fabric' -and $item.id -eq 'time') -or $item.id -in @('guide', 'monitor', 'debug', 'standalone'))) { $slugs += 'fabric-api' }
    $slugs | ForEach-Object { [ordered]@{ slug = $_; type = 'requiredDependency' } }
    foreach ($project in $item.curseDiscovery) {
        if ($project.files.($target.id)) {
            [ordered]@{ slug = $project.slug; type = 'optionalDependency' }
        }
    }
}

function Get-ModrinthRelations($item, $target) {
    $relations = @([ordered]@{ slug = 'applied-energistics-2'; projectId = 'XxWD5pD3'; type = 'required' })
    if ($item.id -notin 'core','standalone') { $relations += [ordered]@{ slug = 'ae2-crafting-core'; projectId = $null; type = 'required' } }
    if ($item.id -in 'guide','standalone' -and $target.loader -ne 'fabric' -and
        $target.id -notin '1.16.5-forge','1.18.2-forge','1.19.2-forge') {
        $relations += [ordered]@{ slug = 'guideme'; projectId = 'Ck4E7v7R'; type = 'required' }
    }
    if ($target.loader -eq 'fabric' -and ($target.minecraftVersion -eq '1.16.5' -or ($target.id -in '1.18.2-fabric','1.19.2-fabric' -and $item.id -eq 'time') -or $item.id -in @('guide', 'monitor', 'debug', 'standalone'))) {
        $relations += [ordered]@{ slug = 'fabric-api'; projectId = 'P7dR8mSH'; type = 'required' }
    }
    if ($item.id -eq 'time' -and $target.client -eq 'prism') {
        foreach ($dependency in $target.modrinthDependencies) {
            if ($dependency.dependency_type -eq 'optional') {
                $relations += [ordered]@{ slug = $dependency.slug; projectId = $dependency.project_id; type = 'optional' }
            }
        }
    }
    return $relations
}

if ($targets.Count -ne 10 -or $config.products.Count -ne 6 -or
    (@($config.stageOrder) -join ',') -ne 'core,time,guide,monitor,debug,standalone') { throw 'Unexpected split selection or target matrix' }
foreach ($pair in @(@('core', 1891504), @('time', 1591476), @('guide', 1891508), @('monitor', 1884429), @('debug', 1891511), @('standalone', 1906288))) {
    if (@($config.products | Where-Object { $_.id -eq $pair[0] -and $_.curseProjectId -eq $pair[1] }).Count -ne 1) {
        throw "Unexpected CurseForge destination for $($pair[0])"
    }
}
$source = (git rev-parse HEAD).Trim()
if ($LASTEXITCODE) { throw 'Cannot identify source revision' }
if ($Mode -eq 'Check1165') {
    $targets = @($targets | Where-Object minecraftVersion -eq '1.16.5')
}
$rows = @()
foreach ($productId in $config.stageOrder) {
    $item = $config.products | Where-Object id -eq $productId
    $item = $item | Select-Object *, version
    foreach ($target in $targets) {
        if ($target.products -and $item.id -notin $target.products) { continue }
        $item.version = Get-TargetVersion $item.id $target.id
        $fileName = "$($item.stem)-$($item.version)-$($target.loader)-$($target.minecraftVersion).jar"
        $path = Join-Path $root "build/split-artifacts/$($target.id)/$fileName"
        if (-not (Test-Path -LiteralPath $path)) { throw "Missing production artifact: $path" }
        $archiveDependencies = @(Assert-Artifact $item $target $path)
        if ($Mode -eq 'Check1165') {
            $rows += [ordered]@{
                product = $item.id; target = $target.id; fileName = $fileName
                sha256 = (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash.ToLowerInvariant()
                archiveDependencies = $archiveDependencies
            }
            continue
        }
        $notes = $config.targetChangelogs.($item.id).($target.id)
        if (!$notes) { $notes = $config.changelogs.($item.id) }
        $extra = $config.targetNotes.($item.id).($target.id)
        if ($extra) { $notes += "`n`n$extra" }
        $rows += [ordered]@{
            product = $item.id; target = $target.id; version = $item.version
            sourceRevision = $source; fileName = $fileName
            sha256 = (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash.ToLowerInvariant()
            archiveDependencies = $archiveDependencies
            optionalComparison = 'pending: optional loader relationships are archive facts, platform mappings need author review'
            curseProjectId = $item.curseProjectId; curseRelations = @(Get-Relations $item $target)
            modrinthProjectId = $item.modrinthProjectId
            modrinthRelations = @(Get-ModrinthRelations $item $target)
            modrinthComparison = 'pending: no verified split dependency model or destination'
            changelog = $notes
            uploadMetadata = if ($item.id -in $config.stageOrder) {
                [ordered]@{
                    changelog = $notes; changelogType = 'markdown'
                    displayName = [IO.Path]::GetFileNameWithoutExtension($fileName)
                    gameVersionNames = @($target.minecraftVersion, $target.loaderName, 'Client', 'Server')
                    releaseType = 'release'; isMarkedForManualRelease = $false
                    relations = [ordered]@{ projects = @(Get-Relations $item $target) }
                }
            } else { $null }
        }
    }
}
if ($Mode -eq 'Check1165') {
    if ($rows.Count -ne 12) { throw 'Expected six 1.16.5 distributions per loader' }
    Write-Json (Join-Path $root 'build/1.16.5-archives.json') $rows
    Write-Host 'Verified 12 production JARs for Minecraft 1.16.5'
    return
}
if ($rows.Count -ne 60 -or @($targets.id | Sort-Object -Unique).Count -ne $targets.Count) { throw 'Invalid release matrix' }
. "$PSScriptRoot/split-release-selection.ps1"
if ($FeatureProduct -and $IncludeTarget) { throw 'Feature releases must include every target' }
foreach ($id in $FeatureProduct) {
    if ($id -notin $config.stageOrder -or ($IncludeProduct -and $id -notin $IncludeProduct)) { throw "Invalid feature product $id" }
}
foreach ($id in $IncludeProduct) { if ($id -notin $config.stageOrder) { throw "Unknown product $id" } }
foreach ($id in $IncludeTarget) { if ($id -notin $targets.id) { throw "Unknown target $id" } }
if ($Mode -in 'Stage','Verify') {
    if ($ApprovalDigest -cnotmatch '^[0-9a-f]{64}$') { throw 'Approval digest required' }
    $planPath = Join-Path $ReceiptDirectory "$ApprovalDigest.json"
}
if ($Mode -eq 'Verify') {
    # Publishing moves the GitHub baselines. Reconstruct the approved set from Stage.
    $names = @(Get-Content -LiteralPath $planPath -Raw | ConvertFrom-Json)
} else {
    $history = Get-PublishedTargets
    $changed = @(Get-ChangedFiles $history)
    $changedProducts = @($rows | Where-Object { $_.fileName -in $changed } | ForEach-Object { $_.product })
    $names = $rows | Where-Object {
        (!$IncludeProduct -or $_.product -in $IncludeProduct) -and (!$IncludeTarget -or $_.target -in $IncludeTarget) -and
        ($_.fileName -in $changed -or ($_.product -in $FeatureProduct -and $_.product -in $changedProducts))
    } | ForEach-Object { $_.fileName }
}
$selected = @($rows | Where-Object { $_.fileName -in $names } |
    Sort-Object @{ Expression = { [array]::IndexOf(@($config.stageOrder), $_.product) } },
        @{ Expression = { [array]::IndexOf(@($targets.id), $_.target) } })
$order = @($config.stageOrder | Where-Object { $_ -in $selected.product })
if ($Mode -eq 'Prepare') {
    Set-PlannedVersions $selected $history $FeatureProduct
    return
}
$tags = [ordered]@{}
$markers = [ordered]@{}
foreach ($id in $order) {
    $tags[$id] = Get-ReleaseTag $id @($selected | Where-Object product -eq $id)
    $ids = @($selected | Where-Object product -eq $id | ForEach-Object { $_.target })
    if ($ids.Count -lt @($rows | Where-Object product -eq $id).Count) { $markers[$id] = "<!-- release-targets: $($ids -join ',') -->" }
}
$preview = [ordered]@{ sourceRevision = $source; stageOrder = $order; releaseTags = $tags; releaseBodyMarkers = $markers; files = $selected }
if (!$selected.Count -and $Mode -in 'Stage','Verify') { throw 'No JARs selected for release' }
$json = $preview | ConvertTo-Json -Depth 12 -Compress
$sha = [Security.Cryptography.SHA256]::Create()
try { $digest = ([BitConverter]::ToString($sha.ComputeHash([Text.Encoding]::UTF8.GetBytes($json))) -replace '-', '').ToLowerInvariant() }
finally { $sha.Dispose() }

if ($Mode -eq 'Compare') {
    foreach ($row in $rows) {
        $row.selected = $row.fileName -in $names
        if ($row.selected) { $row.nextVersion = Get-NextVersion $row $history $FeatureProduct }
        $row.baseline = $history.assets["$($row.product)/$($row.target)"].name
        $row | ConvertTo-Json -Depth 12 -Compress
    }
    Write-Host 'CurseForge relations are proposed metadata; verify live files and author-side project settings separately.'
} elseif ($Mode -eq 'Preview') {
    $preview | ConvertTo-Json -Depth 12
    Write-Host "Approval digest: $digest"
} elseif ($Mode -eq 'Verify') {
    if ($ApprovalDigest -ne $digest) { throw 'Expected the approved release digest' }
    foreach ($id in $order) {
        $tag = $tags[$id]
        $release = & gh release view $tag --repo cTux/ae2-crafting-time --json isDraft,assets | ConvertFrom-Json
        if ($LASTEXITCODE -or !$release -or $release.isDraft) { throw "Unpublished release $tag" }
        $expected = @($selected | Where-Object product -eq $id)
        if (@($release.assets | Where-Object name -like '*.jar').Count -ne $expected.Count) {
            throw "Unexpected GitHub JAR set for $tag"
        }
        foreach ($row in $expected) {
            $path = Join-Path $ReceiptDirectory "$id/$($row.version)/$($row.target).json"
            $receipt = Get-Content -LiteralPath $path -Raw | ConvertFrom-Json
            if ($receipt.status -ne 'accepted' -or !$receipt.fileId -or $receipt.approvalDigest -ne $digest -or
                $receipt.destination -ne "curseforge:$($row.curseProjectId)" -or
                $receipt.fileName -ne $row.fileName -or $receipt.sha256 -ne $row.sha256) {
                throw "Unconfirmed CurseForge receipt for $($row.fileName)"
            }
            $asset = @($release.assets | Where-Object name -ceq $row.fileName)
            if ($asset.Count -ne 1 -or $asset[0].digest -ne "sha256:$($row.sha256)") {
                throw "GitHub asset mismatch for $($row.fileName)"
            }
        }
        Write-Host "Verified $tag"
    }
    & (Join-Path $PSScriptRoot 'smoke-output.ps1') -Mode Clean -ReleaseCommit $source
} else {
    if ($ApprovalDigest -ne $digest) { throw 'Approval digest does not match the current source, files, metadata and changelogs' }
    if (-not $AuthorSettingsVerified) { throw 'Confirm author-side project identity, public visibility, MIT license, and third-party distribution for selected projects first' }
    if (-not $AuthorFileListVerified) { throw 'Confirm author-side file lists contain no selected filename and accepted receipts match their file IDs before staging' }
    if (-not $env:CURSEFORGE_TOKEN) { throw 'CURSEFORGE_TOKEN is required for staging' }
    if ($PSVersionTable.PSVersion -lt [version]'7.3') { throw 'Stage requires PowerShell 7.3+ for exact curl multipart argument passing' }
    $PSNativeCommandArgumentPassing = 'Standard'
    $PSNativeCommandUseErrorActionPreference = $false
    if ((git status --porcelain)) { throw 'Stage requires a clean worktree' }
    foreach ($id in $order) {
        if ($id -eq 'standalone' -and !$history.latest[$id] -and
            @($selected | Where-Object product -eq $id).Count -ne @($rows | Where-Object product -eq $id).Count) { throw 'First Standalone release requires all targets' }
    }
    foreach ($row in $selected) {
        $next = Get-NextVersion $row $history $FeatureProduct
        if ($row.version -ne $next) { throw "Expected $next for $($row.fileName). Run Prepare and rebuild." }
    }
    Write-Json $planPath @($selected.fileName)
    foreach ($id in $order) {
        $item = @($config.products | Where-Object id -eq $id)[0]
        foreach ($row in @($selected | Where-Object product -eq $id)) {
            $receiptPath = Join-Path $ReceiptDirectory "$id/$($row.version)/$($row.target).json"
            if (Test-Path $receiptPath) {
                $receipt = Get-Content $receiptPath -Raw | ConvertFrom-Json
                if ($receipt.approvalDigest -ne $digest -or $receipt.sha256 -ne $row.sha256 -or $receipt.fileName -ne $row.fileName) { throw "Receipt mismatch: $receiptPath" }
                if ($receipt.status -ne 'accepted' -or -not $receipt.fileId) { throw "Uncertain receipt: $receiptPath; reconcile manually" }
                continue
            }
            $metadataPath = [IO.Path]::GetTempFileName()
            try {
                Write-Json $metadataPath $row.uploadMetadata
                $jar = Join-Path $root "build/split-artifacts/$($row.target)/$($row.fileName)"
                Write-Json $receiptPath ([ordered]@{ product = $id; target = $row.target; version = $row.version
                    sourceRevision = $source; sha256 = $row.sha256; destination = "curseforge:$($item.curseProjectId)"
                    fileName = $row.fileName; fileId = 0; moderationState = 'unknown'; approvalDigest = $digest; status = 'uncertain' })
                $metadataJson = Get-Content -LiteralPath $metadataPath -Raw
                $response = "X-Api-Token: $env:CURSEFORGE_TOKEN" | & curl.exe -sS --fail-with-body -H '@-' --form-string "metadata=$metadataJson" -F "file=@$jar;type=application/java-archive" "https://minecraft.curseforge.com/api/projects/$($item.curseProjectId)/upload-file" 2>&1
                if ($LASTEXITCODE) {
                    $diagnostic = Safe-Diagnostic ([string]::Join("`n", @($response)))
                    $failed = Get-Content $receiptPath -Raw | ConvertFrom-Json
                    $failed | Add-Member -NotePropertyName error -NotePropertyValue $diagnostic -Force
                    Write-Json $receiptPath $failed
                    throw "Upload failed for $($row.fileName): $diagnostic. Inspect CurseForge before retry"
                }
                $uploaded = $response | ConvertFrom-Json
                $fileId = if ($uploaded.id) { [int]$uploaded.id } elseif ($uploaded.data.id) { [int]$uploaded.data.id } else { 0 }
                $receipt = [ordered]@{ product = $id; target = $row.target; version = $row.version; sourceRevision = $source
                    sha256 = $row.sha256; destination = "curseforge:$($item.curseProjectId)"; fileName = $row.fileName
                    fileId = $fileId; moderationState = 'unknown'; approvalDigest = $digest; status = 'uncertain' }
                Write-Json $receiptPath $receipt
                if (-not $fileId) { throw "Upload response lacks file ID: $receiptPath; reconcile manually" }
                $receipt.status = 'accepted'
                Write-Json $receiptPath $receipt
            } finally { Remove-Item -LiteralPath $metadataPath -Force -ErrorAction SilentlyContinue }
        }
        foreach ($group in ($selected | Where-Object product -eq $id | Group-Object { $_.version })) {
            Write-Json (Join-Path $ReceiptDirectory "$id/$($group.Name)/completed-$digest.json") ([ordered]@{
                product = $id; version = $group.Name; approvalDigest = $digest; targets = @($group.Group.target)
            })
        }
    }
}
