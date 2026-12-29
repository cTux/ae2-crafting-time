param(
    [Parameter(Mandatory)][string]$Staging,
    [Parameter(Mandatory)][hashtable]$CacheParameters,
    [scriptblock]$Move = { param($Source, $Destination) [IO.Directory]::Move($Source, $Destination) }
)
$ErrorActionPreference = 'Stop'
$cache = $CacheParameters.CacheDirectory
$contract = Join-Path $PSScriptRoot 'use-ui-smoke-bundle-cache.ps1'
$pending = $CacheParameters.Clone()
$pending.CacheDirectory = $Staging
$null = & $contract @pending -Mode Seal
[IO.Directory]::CreateDirectory((Split-Path -Parent $cache)) | Out-Null

# A Windows scanner can still hold the just-written bundle. Never replace a competing writer.
for ($attempt = 1; ; $attempt++) {
    if (Test-Path -LiteralPath $cache) { throw "Bundle destination already exists: $cache" }
    try {
        & $Move $Staging $cache
        break
    } catch [UnauthorizedAccessException], [IO.IOException] {
        $code = $_.Exception.GetBaseException().HResult -band 0xffff
        if ($attempt -ge 6 -or $code -notin 5, 32, 33) { throw }
        Start-Sleep -Milliseconds (100 * $attempt)
    }
}

$identity = & $contract @CacheParameters -Mode Reuse
$identity.reused = $false
return $identity
