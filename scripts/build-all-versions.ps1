$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
& "$root/gradlew.bat" -p $root checkAllSplitArtifacts @args
if ($LASTEXITCODE) { throw "Artifact checks failed ($LASTEXITCODE)" }
