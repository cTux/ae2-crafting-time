param(
    [Parameter(Mandatory)][ValidateSet('1.20.1-forge','1.20.1-fabric','1.21.1-neoforge','26.1.2-neoforge')][string]$Target,
    [Parameter(Mandatory)][ValidatePattern('^[a-z0-9-]+$')][string]$Scenario,
    [Parameter(Mandatory)][string]$BundleDirectory,
    [Parameter(Mandatory)][string]$CasesBase64,
    [string[]]$ProjectId,
    [switch]$BaseOnly,
    [switch]$Latest,
    [ValidateSet('advancedae-cpu','neoeco-cpu','lightningtech-cpu')][string]$SuspensionFixture,
    [string]$SuspensionServer,
    [switch]$AcceptMinecraftEula,
    [ValidateSet('compatible','neoeco-20.3')][string]$VerificationProfile = 'compatible',
    [switch]$Interactive,
    [switch]$ResourceFixtureOnly,
    [int]$StartupTimeoutSeconds = 300
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$head = (& git -C $root rev-parse HEAD).Trim()
$bundle = (Resolve-Path -LiteralPath $BundleDirectory).Path
$seal = Get-Content -Raw -LiteralPath (Join-Path $bundle 'bundle-identity.json') | ConvertFrom-Json
$profile = if ($Latest) { 'latest' } else { 'compatible' }
$null = & (Join-Path $PSScriptRoot 'use-ui-smoke-bundle-cache.ps1') -Mode Reuse -CacheDirectory $bundle -HeadSha $head -Fingerprint $seal.fingerprint -Target $Target -Profile $profile -GraphId $seal.graphId -BaseOnly:$BaseOnly -ProjectId $ProjectId
$request = @{
    VerificationProfile=$VerificationProfile
    SuspensionFixture=$SuspensionFixture; Target=$Target; Scenario=$Scenario; HeadSha=$head; CasesBase64=$CasesBase64
    StartupTimeoutSeconds=$StartupTimeoutSeconds; ProjectId=@($ProjectId)
    Latest=[bool]$Latest; Interactive=[bool]$Interactive; ResourceFixtureOnly=[bool]$ResourceFixtureOnly
}
if ($VerificationProfile -eq 'neoeco-20.3' -and $SuspensionFixture -ne 'neoeco-cpu') {
    throw 'The neoeco-20.3 profile requires the NeoEco suspension fixture'
}
if ($SuspensionServer) {
    if (!$AcceptMinecraftEula) { throw 'Connected execution requires explicit Minecraft EULA acceptance' }
    $request.AcceptMinecraftEula = $true
    if ($Target -ne '1.20.1-forge' -or $Scenario -ne 'crafting-suspension' -or $Latest -or $Interactive) {
        throw 'Connected suspension requires the compatible Forge 1.20.1 crafting-suspension case'
    }
    . (Join-Path $PSScriptRoot 'dedicated-source-contract.ps1')
    $source = (Resolve-Path -LiteralPath $SuspensionServer).Path
    Assert-DedicatedSeal $source | Out-Null
    $request.SuspensionServer = $source
}
$encoded = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes(($request | ConvertTo-Json -Compress)))
$wsl = @('-d','Codex-Weaselway','--cd','/')
if (Get-Process -Name sdl-freerdp -ErrorAction SilentlyContinue) { throw 'Close the Weaselway viewer before background checks' }
& wsl.exe @wsl -u root --exec /usr/local/sbin/qa-start
if ($LASTEXITCODE) { throw 'Cannot start the private Ubuntu desktop' }
$script = & wsl.exe @wsl -u codex --exec wslpath -a -u (Join-Path $PSScriptRoot 'ubuntu-smoke.py')
if ($LASTEXITCODE -or !$script) { throw 'Cannot locate Ubuntu smoke runner' }
& wsl.exe @wsl -u codex --exec /usr/local/bin/qa run /home/codex/.local/share/ae2ct/py/bin/python $script $encoded $bundle
if ($LASTEXITCODE) { throw "Ubuntu smoke failed with exit $LASTEXITCODE. Check the retained report." }
