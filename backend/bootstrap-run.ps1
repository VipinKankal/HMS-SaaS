# Loads backend/.env into the process environment, then starts the Spring Boot app.
# Usage:
#   .\bootstrap-run.ps1                 # first run: creates platform SUPER_ADMIN
#   .\bootstrap-run.ps1 -SkipBootstrap  # later runs: disables the bootstrap runner
param(
    [switch]$SkipBootstrap
)

$ErrorActionPreference = "Stop"
$envFile = Join-Path $PSScriptRoot ".env"

if (-not (Test-Path -LiteralPath $envFile)) {
    throw "Missing $envFile. Copy .env.example to .env and fill in values."
}

Get-Content -LiteralPath $envFile | ForEach-Object {
    $line = $_.Trim()
    if ($line -eq "" -or $line.StartsWith("#")) { return }
    $idx = $line.IndexOf("=")
    if ($idx -lt 1) { return }
    $name = $line.Substring(0, $idx).Trim()
    $value = $line.Substring($idx + 1).Trim().Trim('"')
    [Environment]::SetEnvironmentVariable($name, $value, "Process")
}

if ($SkipBootstrap) {
    $env:HMS_BOOTSTRAP_SUPER_ADMIN_ENABLED = "false"
}

Write-Host "Starting HMS SaaS backend (bootstrap enabled: $env:HMS_BOOTSTRAP_SUPER_ADMIN_ENABLED)..."
Push-Location -LiteralPath $PSScriptRoot
try {
    mvn spring-boot:run
} finally {
    Pop-Location
}
