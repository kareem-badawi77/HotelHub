param([switch]$Acceptance, [string]$Date)
$ErrorActionPreference = 'Stop'
Push-Location -LiteralPath $PSScriptRoot
try {
    $jarPath = Join-Path $PSScriptRoot 'target\hotelhub-1.0-SNAPSHOT.jar'
    if (-not (Test-Path -LiteralPath $jarPath)) { & (Join-Path $PSScriptRoot 'build.ps1') }
    $javaArguments = @('-jar', $jarPath)
    if ($Acceptance) { $javaArguments += '--acceptance' }
    if ($Date) { $javaArguments += @('--date', $Date) }
    & java @javaArguments
    if ($LASTEXITCODE -ne 0) { throw "HotelHub failed with exit code $LASTEXITCODE" }
} finally { Pop-Location }
