$ErrorActionPreference = 'Stop'
Push-Location (Split-Path $PSScriptRoot -Parent)
try {
    & .\gradlew.bat --no-daemon clean test jar @args
    exit $LASTEXITCODE
} finally {
    Pop-Location
}
