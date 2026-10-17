#requires -Version 5.1
<# Runs browser E2E without Docker against a fresh local PostgreSQL cluster. #>
param(
  [string]$PostgresBin = 'C:/Program Files/PostgreSQL/18/bin',
  [int]$PgPort = 55441,
  [int]$BackendPort = 18080
)
$ErrorActionPreference = 'Stop'
$repoRoot = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\..'))
$backendDir = Join-Path $repoRoot 'backend'
$testRoot = Join-Path $backendDir ('target/pg-e2e-' + [guid]::NewGuid().ToString('N'))
$dataPath = Join-Path $testRoot 'data'
$logDir = Join-Path $testRoot 'logs'
$started = $false; $backend = $null
$mutex = New-Object System.Threading.Mutex($false, 'Global\HmsSaasNativeE2E')
$lockTaken = $false
New-Item -ItemType Directory -Force -Path $logDir | Out-Null
function Assert-PortAvailable([int]$Port, [string]$Name) {
  $listener = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
  if ($listener) { throw "$Name port $Port is already owned by process $($listener.OwningProcess); refusing to alter it." }
}
function Wait-ForUrl([string]$Url, [int]$Seconds) {
  $until = (Get-Date).AddSeconds($Seconds)
  while ((Get-Date) -lt $until) {
    try { if ((Invoke-WebRequest -UseBasicParsing -TimeoutSec 2 -Uri $Url).StatusCode -eq 200) { return $true } } catch {}
    Start-Sleep -Seconds 1
  }
  return $false
}
try {
  if (-not $mutex.WaitOne(0)) { throw 'Another HMS native E2E run is active; wait for it to finish.' }
  $lockTaken = $true
  Assert-PortAvailable $PgPort 'PostgreSQL'
  Assert-PortAvailable $BackendPort 'Backend'
  & (Join-Path $PostgresBin 'initdb.exe') -D $dataPath -U hms_e2e -A trust --encoding=UTF8 --locale=C *> (Join-Path $logDir 'initdb.log')
  if ($LASTEXITCODE -ne 0) { throw 'initdb failed for disposable E2E database' }
  & (Join-Path $PostgresBin 'pg_ctl.exe') -D $dataPath -l (Join-Path $logDir 'postgres.log') -o "-p $PgPort -h 127.0.0.1" -w start
  if ($LASTEXITCODE -ne 0) { throw 'temporary PostgreSQL failed to start' }; $started = $true
  & (Join-Path $PostgresBin 'createdb.exe') -h 127.0.0.1 -p $PgPort -U hms_e2e hms_e2e
  if ($LASTEXITCODE -ne 0) { throw 'creating hms_e2e failed' }
  $env:HMS_DB_URL = "jdbc:postgresql://127.0.0.1:$PgPort/hms_e2e"; $env:HMS_DB_USER = 'hms_e2e'; $env:HMS_DB_PASSWORD = ''
  $env:HMS_BOOTSTRAP_SUPER_ADMIN_ENABLED = 'true'; $env:HMS_BOOTSTRAP_SUPER_ADMIN_EMAIL = 'admin@hms.local'; $env:HMS_BOOTSTRAP_SUPER_ADMIN_PASSWORD = 'Platform-bootstrap-pass-42'
  $env:HMS_BOOTSTRAP_COMPANY_NAME = 'HMS E2E Platform'; $env:HMS_BOOTSTRAP_COMPANY_CODE = 'HMSE2E'; $env:HMS_BOOTSTRAP_COMPANY_EMAIL = 'e2e@hms.local'
  $backend = Start-Process -FilePath 'cmd.exe' -ArgumentList '/c', "mvn -o spring-boot:run -Dspring-boot.run.arguments=--server.port=$BackendPort" -WorkingDirectory $backendDir -PassThru -WindowStyle Hidden -RedirectStandardOutput (Join-Path $logDir 'backend.log') -RedirectStandardError (Join-Path $logDir 'backend.err.log')
  if (-not (Wait-ForUrl "http://127.0.0.1:$BackendPort/actuator/health" 180)) { throw "Backend health check failed; see $logDir" }
  $env:E2E_BACKEND_ORIGIN = "http://127.0.0.1:$BackendPort"; $env:E2E_API_ORIGIN = $env:E2E_BACKEND_ORIGIN
  Push-Location (Split-Path $PSScriptRoot -Parent); try { & npx playwright test; $result = $LASTEXITCODE } finally { Pop-Location }
  exit $result
} finally {
  # $backend is the Start-Process result from this run only.
  if ($backend) { Stop-Process -Id $backend.Id -Force -ErrorAction SilentlyContinue }
  if ($started) { & (Join-Path $PostgresBin 'pg_ctl.exe') -D $dataPath -m fast -w stop }
  if ($lockTaken) { $mutex.ReleaseMutex() }
  $mutex.Dispose()
}
