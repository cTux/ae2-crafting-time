param([string]$Campaign, [string]$Report, [string]$RunId, [int]$ClientPid, [string]$Target)
$ErrorActionPreference = 'Stop'

# A manual startup has no driver output. Reject mixed or relabelled campaigns.
$run = Join-Path $Report 'run'
$evidence = Join-Path $run 'evidence'
foreach ($item in Get-ChildItem -LiteralPath $Campaign -Recurse -Force) {
    if ($item.PSIsContainer) {
        if ($item.FullName -notin @($Report,$run,$evidence)) { throw "Unexpected manual directory: $($item.Name)" }
    } elseif (!(($item.DirectoryName -eq $Campaign -and $item.Name -eq 'result.json') -or
        ($item.DirectoryName -eq $run -and $item.Name -in @('status.json','manual-startup.json','latest.log','debug.log','instance.cfg','mmc-pack.json')) -or
        ($item.DirectoryName -eq $evidence -and $item.Name -cmatch '^[A-Za-z0-9_-]+\.png$'))) {
        throw "Unexpected manual evidence: $($item.Name)"
    }
}
$record = Get-Content -LiteralPath (Join-Path $run 'manual-startup.json') -Raw | ConvertFrom-Json
if ($record.schema -ne 1 -or $record.runId -cne $RunId -or $record.pid -ne $ClientPid) {
    throw 'Manual launch identity mismatch'
}
$logPath = Join-Path $run 'latest.log'
if ((Get-FileHash -LiteralPath $logPath).Hash -ne $record.logSha256) { throw 'Launch log hash mismatch' }
$log = Get-Content -LiteralPath $logPath -Raw
$atm = $Target -cin '1.18.2-forge','1.19.2-forge'
$marker = if ($atm) { '\[Oculus/\]: GPU: ' } else { 'OpenGL Renderer: ' }
$renderers = [regex]::Matches($log,'(?m)^.*\[Render thread/INFO\].*' + $marker + '([^\r\n]+)')
if ($renderers.Count -ne 1 -or $renderers[0].Groups[1].Value -cnotmatch '^llvmpipe( |$)') {
    throw 'Expected one llvmpipe renderer in the client log'
}
$startup = $log.IndexOf('Sound engine started', $renderers[0].Index)
if ($startup -lt 0 -or $log.IndexOf('Stopping!', $startup) -lt 0 -or $log -match '/FATAL\]|Reported exception thrown|Crash report saved') {
    throw 'Missing clean client startup and shutdown'
}
if ($atm) {
    # Forge 40 and 43 report versions and loaded resource packs in debug.log.
    $debugPath = Join-Path $run 'debug.log'
    if ((Get-FileHash -LiteralPath $debugPath).Hash -ne $record.debugSha256) { throw 'Debug log hash mismatch' }
    $debugLog = Get-Content -LiteralPath $debugPath -Raw
    if (!$debugLog.Contains($renderers[0].Value)) { throw 'Renderer timestamp differs between logs' }
}
$mods = $record.expectedMods
if (!$mods.ae2 -or !$mods.ae2craftingcore) { throw 'Expected AE2 and Core versions are required' }
foreach ($mod in $mods.PSObject.Properties) {
    if ($mod.Name -cnotmatch '^[a-z0-9_]+$' -or $mod.Value -isnot [string] -or $mod.Value -match '^$|\s') {
        throw 'Invalid expected mod ID or version'
    }
    $version = [regex]::Escape($mod.Value)
    if ($atm) {
        $discovery = [regex]::Match($debugLog, "(?m)^\[.*?\] \[main/DEBUG\] \[net\.minecraftforge\.fml\.loading\.moddiscovery\.ModFileInfo/LOADING\]: Found valid mod file ([^/\r\n]+\.jar) with \{$($mod.Name)\} mods - versions \{$version\}\r?$")
        if (!$discovery.Success) { throw "Missing Forge version for $($mod.Name)" }
        $jar = [regex]::Escape($discovery.Groups[1].Value)
        if ($debugLog -cnotmatch "(?m)^\[.*?\] \[Render thread/DEBUG\] \[net\.minecraftforge\.client\.loading\.ClientModLoader/CORE\]: Generating PackInfo named mod:$($mod.Name) for mod file .*/$jar\r?$") {
            throw "Missing active Forge pack for $($mod.Name)"
        }
    } elseif ($log -cnotmatch "(?m)^[ \t]*[-|\\+]+ $($mod.Name) $version[ \t]*\r?$") {
        throw "Missing loaded mod $($mod.Name) $($mod.Value)"
    }
}
$images = @(Get-ChildItem -LiteralPath $evidence -File -Force)
if (!$record.images.'title.png' -or @($record.images.PSObject.Properties).Count -ne $images.Count) {
    throw 'Expected title.png and one hash per screenshot'
}
Add-Type -AssemblyName System.Drawing
foreach ($image in $images) {
    $hash = (Get-FileHash -LiteralPath $image.FullName).Hash
    if ($hash -ne $record.images.($image.Name)) { throw "Screenshot hash mismatch: $($image.Name)" }
    $bitmap = [Drawing.Bitmap]::new($image.FullName)
    try {
        if ($bitmap.RawFormat.Guid -ne [Drawing.Imaging.ImageFormat]::Png.Guid) { throw 'Expected native PNG' }
        [pscustomobject]@{
            scenario='manual-startup'; image=$image.Name; sha256=$hash
            renderer=$renderers[0].Groups[1].Value; width=$bitmap.Width; height=$bitmap.Height
            result='REVIEW_REQUIRED'; reason='Inspect the native Prism screenshot and confirm startup and mod versions.'
        }
    } finally { $bitmap.Dispose() }
}
