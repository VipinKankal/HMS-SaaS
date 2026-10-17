#requires -Version 5.1
<#
.SYNOPSIS
  Runs the Playwright browser end-to-end suite for FLOW-01 and FLOW-02 against an
  isolated PostgreSQL database and a real Spring Boot backend (no mocked APIs).

.DESCRIPTION
  Orchestrates the full stack for a single, throwaway run:
    1. Starts an isolated PostgreSQL container (Docker).
    2. Boots the backend with the dev profile + platform bootstrap against that DB.
    3. Lets Playwright start the Vite dev server and drive Chromium.
    4. Tears the backend and container down afterwards.

  The database and any data it contains are disposable and removed on exit.
#>
param(
  [int]$PgPort = 55433,
  [int]$BackendPort = 8080,
  [string]$ContainerName = 'hms-e2e-pg',
  [switch]$KeepRunning
)

$ErrorActionPreference = 'Stop'
$repoRoot = Resolve-Path (Join-Path $PSScriptRoot '..\..')
$backendDir = Join-Path $repoRoot 'backend'
$frontendDir = Join-Path $repoRoot 'frontend'
$logDir = Join-Path $env:TEMP 'hms-e2e'
New-Item -ItemType Directory -Force -Path $logDir | Out-Null
$backendLog = Join-Path $logDir 'backend.log'
$backendErr = Join-Path $logDir 'backend.err.log'
$backendPid = $null

function Wait-ForUrl([string]$Url, [int]$TimeoutSeconds) {
  $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
  while ((Get-Date) -lt $deadline) {
    try {
      $response = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 3
      if ($response.StatusCode -eq 200) { return $true }
    } catch { }
    Start-Sleep -Seconds 2
  }
  return $false
}

try {
  Write-Host "[e2e] Removing any existing container $ContainerName"
  docker rm -f $ContainerName 2>$null | Out-Null

  Write-Host "[e2e] Starting PostgreSQL on port $PgPort"
  docker run -d --name $ContainerName `
    -e POSTGRES_USER=hms -e POSTGRES_PASSWORD=hms -e POSTGRES_DB=hms_e2e `
    -p "${PgPort}:5432" postgres:14-alpine | Out-Null

  $ready = $false
  for ($i = 0; $i -lt 30; $i++) {
    docker exec $ContainerName pg_isready -U hms 2>$null | Out-Null
    if ($LASTEXITCODE -eq 0) { $ready = $true; break }
    Start-Sleep -Seconds 2
  }
  if (-not $ready) { throw "PostgreSQL container did not become ready." }

  Write-Host "[e2e] Starting backend on port $BackendPort"
  $env:HMS_DB_URL = "jdbc:postgresql://localhost:$PgPort/hms_e2e"
  $env:HMS_DB_USER = 'hms'
  $env:HMS_DB_PASSWORD = 'hms'
  $env:HMS_BOOTSTRAP_SUPER_ADMIN_ENABLED = 'true'
  $env:HMS_BOOTSTRAP_SUPER_ADMIN_EMAIL = 'admin@hms.local'
  $env:HMS_BOOTSTRAP_SUPER_ADMIN_PASSWORD = 'Platform-bootstrap-pass-42'
  $env:HMS_BOOTSTRAP_COMPANY_NAME = 'HMS Bootstrap Operator'
  $env:HMS_BOOTSTRAP_COMPANY_CODE = 'HMSBOOT'
  $env:HMS_BOOTSTRAP_COMPANY_EMAIL = 'contact@hms.local'

  $backendProcess = Start-Process -FilePath 'cmd.exe' `
    -ArgumentList '/c', "mvn -o spring-boot:run -Dspring-boot.run.arguments=--server.port=$BackendPort" `
    -WorkingDirectory $backendDir -PassThru -WindowStyle Hidden `
    -RedirectStandardOutput $backendLog -RedirectStandardError $backendErr
  $backendPid = $backendProcess.Id

  if (-not (Wait-ForUrl "http://localhost:$BackendPort/actuator/health" 180)) {
    throw "Backend did not become healthy. See $backendLog"
  }
  Write-Host "[e2e] Backend is healthy"

  Write-Host "[e2e] Running Playwright"
  $env:E2E_BACKEND_ORIGIN = "http://localhost:$BackendPort"
  $env:E2E_API_ORIGIN = "http://localhost:$BackendPort"
  Push-Location $frontendDir
  try {
    & npx playwright test
    $exit = $LASTEXITCODE
  } finally {
    Pop-Location
  }

  if ($exit -ne 0) { Write-Host "[e2e] Playwright reported failures (exit $exit)" }
  exit $exit
}
finally {
  if (-not $KeepRunning) {
    if ($backendPid) {
      Write-Host "[e2e] Stopping backend (pid $backendPid)"
      taskkill /PID $backendPid /T /F 2>$null | Out-Null
    }
    Write-Host "[e2e] Removing container $ContainerName"
    docker rm -f $ContainerName 2>$null | Out-Null
  }
}
