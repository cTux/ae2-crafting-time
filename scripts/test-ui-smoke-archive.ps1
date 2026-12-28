$ErrorActionPreference='Stop'
$temp=Join-Path ([IO.Path]::GetTempPath()) ('ae2ct-archive-' + [guid]::NewGuid().ToString('N'))
$campaign=Join-Path $temp 'campaign'
$archive=Join-Path $temp 'archive'
New-Item -ItemType Directory -Path $campaign | Out-Null
function Assert($condition,$message) {if(!$condition){throw $message}}
try {
    & "$PSScriptRoot/complete-ui-smoke-evidence.ps1" -ArchiveRoot $archive -Preflight
    Assert (@(Get-ChildItem $archive -Force).Count -eq 0) 'Preflight must leave no probe'
    @{schema=1;runId='test-run';commit='test-sha';results=@(@{target='1.20.1-forge';graph='primary';required=$true;result='FAIL_SETUP';report=(Join-Path $campaign 'forge');cases=@(@{scenario='craft-plan'})})} |
        ConvertTo-Json -Depth 8 | Set-Content (Join-Path $campaign 'result.json')
    $result=& "$PSScriptRoot/complete-ui-smoke-evidence.ps1" -CampaignDirectory $campaign -ArchiveRoot $archive
    Assert ($result.overall -eq 'FAIL' -and $result.archiveResult -eq 'PASS') ("Failed campaign must stay failed but archive: " + ($result | ConvertTo-Json -Depth 8 -Compress))
    Assert (Test-Path (Join-Path $result.archive 'report.md')) 'Archive report missing'
    $manifest=Get-Content (Join-Path $result.archive 'manifest.json') -Raw | ConvertFrom-Json
    foreach($file in $manifest) {Assert ((Get-FileHash (Join-Path $result.archive $file.path)).Hash -eq $file.sha256) 'Archived hash mismatch'}
    $rejected=$false
    try {& "$PSScriptRoot/complete-ui-smoke-evidence.ps1" -CampaignDirectory $campaign -ArchiveRoot $archive} catch {$rejected=$true}
    Assert $rejected 'Finalized attempts must never be overwritten'
    $other=Join-Path $temp 'second'
    New-Item -ItemType Directory $other | Out-Null
    Copy-Item (Join-Path $campaign 'result.json') (Join-Path $other 'result.json')
    $nested=Join-Path $other 'nested'
    $rejected=$false
    try {& "$PSScriptRoot/complete-ui-smoke-evidence.ps1" -CampaignDirectory $other -ArchiveRoot $nested} catch {$rejected=$true}
    Assert $rejected 'Recursive archive destination must be rejected'
    $blocked=Join-Path $temp 'file-not-directory'
    Set-Content $blocked 'fixture'
    $rejected=$false
    try {& "$PSScriptRoot/complete-ui-smoke-evidence.ps1" -ArchiveRoot $blocked -Preflight} catch {$rejected=$true}
    Assert $rejected 'Unwritable archive must fail preflight'
    Add-Type -AssemblyName System.Drawing
    foreach($mode in @('review','automatic','mismatch','missing-pid','unconfirmed-exit','diagnostic')) {
        $sample=Join-Path $temp $mode
        $graph=Join-Path $sample 'forge'
        $evidence=Join-Path $graph 'run/evidence'
        $scripts=Join-Path $sample 'scripts'
        $references=Join-Path $sample 'test-fixtures/ui-smoke-visuals'
        New-Item -ItemType Directory -Path $evidence,$scripts,$references,(Join-Path $graph 'bundle') -Force|Out-Null
        $world='ae2ct-' + [guid]::NewGuid().ToString('N')
        $bitmap=[Drawing.Bitmap]::new(2,2)
        try {$bitmap.Save((Join-Path $evidence 'checkpoint.png'),[Drawing.Imaging.ImageFormat]::Png); $bitmap.Save((Join-Path $references 'baseline.png'),[Drawing.Imaging.ImageFormat]::Png)} finally {$bitmap.Dispose()}
        $image=Join-Path $evidence 'checkpoint.png'
        $snapshot=@{screen='fixture';screenWidth=2;screenHeight=2;guiScale=1;gui=@{x=0;y=0;width=2;height=2};capture=@{schema=1;id="$world/checkpoint.png";world=$world;scenario='advancedae-cpu';profile='compatible';frame=1;width=2;height=2;renderer='fixture';sha256=(Get-FileHash $image).Hash}}
        $snapshot|ConvertTo-Json -Depth 8|Set-Content (Join-Path $evidence 'checkpoint.json')
        @{schema=1;complete=$true;result='PASS';target='1.20.1-forge';profile='compatible';scenario='advancedae-cpu';language='en_us';screenshots=@('checkpoint.png');checks=@{}}|ConvertTo-Json -Depth 8|Set-Content (Join-Path $evidence 'result.json')
        @{schema=1;cases=@(@{scenario='advancedae-cpu';world=$world})}|ConvertTo-Json -Depth 8|Set-Content (Join-Path $evidence 'suite-plan.json')
        @{schema=1;target='1.20.1-forge';graphSha256='graph';fixtureSha256='fixture';resourceSha256='resource';os='fixture';gpuDriver='fixture'}|ConvertTo-Json|Set-Content (Join-Path $graph 'environment.json')
        '{}'|Set-Content (Join-Path $graph 'bundle/expected-adapters.json')
        New-Item -ItemType Directory -Path (Join-Path $graph 'bundle/mods'),(Join-Path $graph 'runtime')|Out-Null
        [IO.File]::WriteAllBytes((Join-Path $graph 'bundle/mods/test-artifact.jar'),[byte[]](80,75,3,4))
        'excluded runtime data'|Set-Content (Join-Path $graph 'runtime/options.txt')
        $status=@{pid=123;exitCode=0}
        if($mode -eq 'missing-pid'){$status.pid=$null}
        if($mode -eq 'unconfirmed-exit'){$status.exitCode=$null}
        $status|ConvertTo-Json|Set-Content (Join-Path $graph 'run/status.json')
        $required=$mode -ne 'diagnostic'
        @{schema=1;runId=$mode;commit='fixture';results=@(@{target='1.20.1-forge';profile='compatible';graph='primary';required=$required;result='PASS';report=$graph;cases=@(@{scenario='advancedae-cpu'})})}|ConvertTo-Json -Depth 8|Set-Content (Join-Path $sample 'result.json')
        $catalogue=Join-Path $scripts 'contracts.json'
        @{schema=1;checkpoints=@()}|ConvertTo-Json|Set-Content $catalogue
        if($mode -in @('automatic','mismatch')) {
            $visual=@(& "$PSScriptRoot/test-ui-smoke-visuals.ps1" -Evidence $evidence -Target 1.20.1-forge -Profile compatible -Scenarios advancedae-cpu -SuitePlan (Join-Path $evidence 'suite-plan.json') -EnvironmentFile (Join-Path $graph 'environment.json') -ContractsFile $catalogue -OutputDirectory (Join-Path $graph 'visuals'))
            @{schema=1;checkpoints=@(@{scenario='advancedae-cpu';image='checkpoint.png';environmentId=$visual[0].environmentId;disposition='automatic';revision=1;qualification='synthetic gate regression';regions=@(@{baseline='baseline.png';sha256=(Get-FileHash (Join-Path $references 'baseline.png')).Hash;rect=@(0,0,2,2);masks=@()})})}|ConvertTo-Json -Depth 12|Set-Content $catalogue
            if($mode -eq 'mismatch') {
                $changed=[Drawing.Bitmap]::new(2,2)
                try {$changed.SetPixel(0,0,[Drawing.Color]::Red);$changed.Save($image,[Drawing.Imaging.ImageFormat]::Png)} finally {$changed.Dispose()}
                $snapshot.capture.sha256=(Get-FileHash $image).Hash
                $snapshot|ConvertTo-Json -Depth 8|Set-Content (Join-Path $evidence 'checkpoint.json')
            }
        }
        $result=& "$PSScriptRoot/complete-ui-smoke-evidence.ps1" -CampaignDirectory $sample -ArchiveRoot $archive -ContractsFile $catalogue
        $expected=switch($mode){'review'{'REVIEW_REQUIRED'} 'automatic'{'PASS'} 'diagnostic'{'PASS'} default{'FAIL'}}
        Assert ($result.overall -eq $expected) ("$mode must produce $expected, got " + ($result|ConvertTo-Json -Depth 12 -Compress))
        Assert (Test-Path (Join-Path $result.archive 'forge/bundle/expected-adapters.json')) 'Archive must retain adapter validation contract'
        Assert ((Get-FileHash (Join-Path $result.archive 'forge/bundle/mods/test-artifact.jar')).Hash -eq (Get-FileHash (Join-Path $graph 'bundle/mods/test-artifact.jar')).Hash) 'Archive must retain exact tested artifacts'
        Assert (!(Test-Path (Join-Path $result.archive 'forge/runtime'))) 'Archive must exclude the live runtime'
        $reportText=Get-Content (Join-Path $result.archive 'report.md') -Raw
        if($mode -notin @('missing-pid','unconfirmed-exit')) {
            Assert ($reportText.Contains('[Image](forge/run/evidence/checkpoint.png)') -and $reportText.Contains('[Snapshot](forge/run/evidence/checkpoint.json)')) 'Review queue must link actual image and snapshot'
        }
        if($mode -eq 'mismatch'){Assert ($reportText.Contains('[Diff](forge/visuals/advancedae-cpu-checkpoint-1.diff.png)')) 'Mismatch must link its retained diff'}
        Assert ((Get-FileHash (Join-Path $result.archive 'visual-contracts/scripts/catalogue.json')).Hash -eq (Get-FileHash $catalogue).Hash) 'Archive must retain the visual contract'
        Assert ((Get-FileHash (Join-Path $result.archive 'visual-contracts/test-fixtures/ui-smoke-visuals/baseline.png')).Hash -eq (Get-FileHash (Join-Path $references 'baseline.png')).Hash) 'Archive must retain baseline pixels'
    }
    foreach ($mode in @('valid','atm-valid','atm-seven','atm-pack','atm-version','atm-hash','atm-time','automatic-no-plan','suite-plan','leaf','selection','bundle','optional','wrong-case','driver-mode',
        'missing-exit','bad-exit','bad-pid','string-exit','wrong-run','wrong-process','schema','log-hash','renderer','missing-renderer',
        'startup','shutdown','fatal','missing-core','invalid-mod','wrong-version','no-title','extra-image','image-hash','corrupt','bmp')) {
        $sample = Join-Path $temp "manual-$mode"
        $graph = Join-Path $sample 'forge'
        $run = Join-Path $graph 'run'
        $evidence = Join-Path $run 'evidence'
        New-Item -ItemType Directory -Path $evidence -Force | Out-Null
        $case = @{scenario='manual-startup';result='PASS'}
        $row = @{target='1.20.1-forge';profile='manual-prism';graph='pack';required=$true;result='PASS';report=$graph;cases=@($case)}
        $status = @{pid=123;exitCode=0}
        $log = @('- ae2 15.4.12','- ae2craftingcore 1.0.3','  \-- ae2craftingtime 2.0.2',
            '[Render thread/INFO] [Client/]: OpenGL Renderer: llvmpipe (LLVM)',
            '[Render thread/INFO] [Sound/]: Sound engine started','[Render thread/INFO] [Client/]: Stopping!')
        $title = Join-Path $evidence 'title.png'
        $bitmap = [Drawing.Bitmap]::new(4,3)
        try {
            $format = if ($mode -eq 'bmp') {[Drawing.Imaging.ImageFormat]::Bmp} else {[Drawing.Imaging.ImageFormat]::Png}
            $bitmap.Save($title,$format)
        } finally { $bitmap.Dispose() }
        if ($mode -eq 'corrupt') { Set-Content $title 'invalid' }
        $mods = @{ae2='15.4.12';ae2craftingcore='1.0.3';ae2craftingtime='2.0.2'}
        $record = @{schema=1;runId='prism';pid=123;expectedMods=$mods;images=@{'title.png'=(Get-FileHash $title).Hash}}
        switch ($mode) {
            'valid' { Copy-Item $title "$evidence/mods.png"; $record.images['mods.png']=$record.images['title.png'] }
            'automatic-no-plan' { $row.profile='compatible' }
            'suite-plan' { Set-Content "$evidence/suite-plan.json" '{}' }
            'leaf' { Set-Content "$evidence/result.json" '{}' }
            'selection' { Set-Content "$sample/selection.json" '{}' }
            'bundle' { New-Item -ItemType Directory "$graph/bundle" | Out-Null }
            'optional' { $row.required=$false }
            'wrong-case' { $case.scenario='craft-plan' }
            'driver-mode' { $row.mode='focused' }
            'missing-exit' { $status.exitCode=$null }
            'bad-exit' { $status.exitCode=1 }
            'bad-pid' { $status.pid=-1 }
            'string-exit' { $status.exitCode='0' }
            'wrong-run' { $record.runId='other' }
            'wrong-process' { $record.pid=124 }
            'schema' { $record.schema=2 }
            'renderer' { $log[3]=$log[3].Replace('llvmpipe','hardware') }
            'missing-renderer' { $log[3]='llvmpipe' }
            'startup' { $log[4]='' }
            'shutdown' { $log[5]='' }
            'fatal' { $log+='[main/FATAL] crash' }
            'missing-core' { $mods.Remove('ae2craftingcore') }
            'invalid-mod' { $mods['.*']='1' }
            'wrong-version' { $mods.ae2craftingtime='2.0' }
            'no-title' { $record.images=@{} }
            'extra-image' { Copy-Item $title "$evidence/extra.png" }
            'image-hash' { $record.images['title.png']='stale' }
        }
        if ($mode -like 'atm-*') {
            $row.target = if ($mode -eq 'atm-seven') { '1.18.2-forge' } else { '1.19.2-forge' }
            $log[3] = '[now] [Render thread/INFO] [Oculus/]: GPU: llvmpipe (LLVM)'
            $lines = foreach ($id in $mods.Keys) {
                "[now] [main/DEBUG] [net.minecraftforge.fml.loading.moddiscovery.ModFileInfo/LOADING]: Found valid mod file $id.jar with {$id} mods - versions {$($mods[$id])}"
                "[now] [Render thread/DEBUG] [net.minecraftforge.client.loading.ClientModLoader/CORE]: Generating PackInfo named mod:$id for mod file /mods/$id.jar"
            }
            if ($mode -eq 'atm-pack') { $lines = $lines -notmatch 'PackInfo named mod:ae2 ' }
            if ($mode -eq 'atm-version') { $mods.ae2 = '12.9.8' }
            $lines + $log[3] | Set-Content "$run/debug.log"
            if ($mode -eq 'atm-time') { $log[3] = $log[3].Replace('now','later') }
            $record.debugSha256 = (Get-FileHash "$run/debug.log").Hash
            if ($mode -eq 'atm-hash') { $record.debugSha256 = 'wrong' }
        }
        $log | Set-Content "$run/latest.log"
        $record.logSha256 = (Get-FileHash "$run/latest.log").Hash
        if ($mode -eq 'log-hash') { $record.logSha256='stale' }
        $record | ConvertTo-Json -Depth 5 | Set-Content "$run/manual-startup.json"
        $status | ConvertTo-Json | Set-Content "$run/status.json"
        @{schema=1;runId='prism';commit='fixture';results=@($row)} | ConvertTo-Json -Depth 8 | Set-Content "$sample/result.json"
        $result = & "$PSScriptRoot/complete-ui-smoke-evidence.ps1" -CampaignDirectory $sample -ArchiveRoot $archive
        Assert ($result.archiveResult -eq 'PASS') "Missing manual archive for $mode"
        if ($mode -in 'atm-valid','atm-seven') {
            Assert ($result.overall -eq 'REVIEW_REQUIRED') "ATM review missing: $($result.reasons)"
        } elseif ($mode -eq 'valid') {
            Assert ($result.overall -eq 'REVIEW_REQUIRED' -and $result.visualResults[0].checkpoints.Count -eq 2) "Manual review missing: $($result.reasons)"
            $text = Get-Content "$($result.archive)/report.md" -Raw
            Assert ($text.Contains('[Image](forge/run/evidence/title.png)') -and $text.Contains('[Launch log](forge/run/latest.log)') -and !$text.Contains('[Snapshot]')) 'Incorrect manual report links'
        } else {
            Assert ($result.overall -eq 'FAIL') "Accepted invalid manual evidence for $mode"
            if ($mode -eq 'automatic-no-plan') { Assert ($result.reasons -match 'Missing suite identity') 'Missing driver plan bypassed' }
        }
    }
    Write-Host 'PASS: archive preflight, gate verdicts, cleanup, manifests and immutable attempts'
} finally {
    $resolved=[IO.Path]::GetFullPath($temp)
    if (!(Split-Path $resolved -Leaf).StartsWith('ae2ct-archive-') -or !$resolved.StartsWith([IO.Path]::GetFullPath([IO.Path]::GetTempPath()),[StringComparison]::OrdinalIgnoreCase)) {throw 'Unsafe archive test cleanup'}
    Remove-Item -LiteralPath $resolved -Recurse -Force
}
