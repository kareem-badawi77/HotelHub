param([switch]$SkipTests)
$ErrorActionPreference = 'Stop'
Push-Location -LiteralPath $PSScriptRoot
try {
    $mavenCommand = Get-Command mvn.cmd -ErrorAction SilentlyContinue
    $mavenPath = $null
    if ($mavenCommand) { $mavenPath = $mavenCommand.Source }
    if (-not $mavenPath) {
        $jetbrainsPath = Join-Path $env:ProgramFiles 'JetBrains'
        $mavenPath = Get-ChildItem -LiteralPath $jetbrainsPath -Directory -Filter 'IntelliJ IDEA*' -ErrorAction SilentlyContinue |
            Sort-Object Name -Descending |
            ForEach-Object { Join-Path $_.FullName 'plugins\maven\lib\maven3\bin\mvn.cmd' } |
            Where-Object { Test-Path -LiteralPath $_ } |
            Select-Object -First 1
    }
    if (-not $mavenPath) { throw 'Maven was not found. Use IntelliJ Maven > Lifecycle > package.' }
    if (-not $env:JAVA_HOME) {
        $compilerPath = (Get-Command javac.exe -ErrorAction Stop).Source
        $env:JAVA_HOME = Split-Path (Split-Path $compilerPath)
    }
    $mavenArguments = @('-B', 'package')
    if ($SkipTests) { $mavenArguments += '-DskipTests' }
    & $mavenPath @mavenArguments
    if ($LASTEXITCODE -ne 0) { throw "Maven failed with exit code $LASTEXITCODE" }
} finally { Pop-Location }
