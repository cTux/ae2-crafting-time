param(
    [Parameter(Mandatory)][string]$OutputPath,
    [Parameter(Mandatory)][int]$X,
    [Parameter(Mandatory)][int]$Y,
    [Parameter(Mandatory)][ValidateRange(1, 16384)][int]$Width,
    [Parameter(Mandatory)][ValidateRange(1, 16384)][int]$Height
)

# Capture only the private Linux compositor, never the host desktop.
$ErrorActionPreference = 'Stop'
if (!$IsLinux -or !$env:HYPRLAND_INSTANCE_SIGNATURE -or $env:WAYLAND_DISPLAY -ne 'wayland-1') {
    throw 'Use qa run in the private Ubuntu session'
}
if ([IO.Path]::GetExtension($OutputPath) -ne '.png') { throw 'Output must be a PNG' }
$screen = @(& hyprctl -j monitors | ConvertFrom-Json)
if ($LASTEXITCODE -or $screen.Count -ne 1 -or $screen[0].scale -ne 1 -or
    $X -lt 0 -or $Y -lt 0 -or $X + $Width -gt $screen[0].width -or $Y + $Height -gt $screen[0].height) {
    throw 'Capture region is outside the private desktop'
}
& grim -g "$X,$Y ${Width}x${Height}" ([IO.Path]::GetFullPath($OutputPath))
if ($LASTEXITCODE) { throw 'Private desktop capture failed' }
