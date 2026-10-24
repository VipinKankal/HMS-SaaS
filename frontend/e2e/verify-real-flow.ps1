param(
    [string]$BackendDir,
    [string]$PostgresBin = 'C:/Program Files/PostgreSQL/18/bin',
    [int]$PgPort = 55481,
    [int]$BackendPort = 18081,
    [int]$FrontendPort = 15173
)
$ErrorActionPreference = 'Stop'
$java25Home = 'C:/Users/vipin/.jdks/loom-ea-25-loom+1-11'
if (Test-Path (Join-Path $java25Home 'bin/java.exe')) {
    $env:JAVA_HOME = $java25Home
    $env:PATH = "$java25Home/bin;$env:PATH"
}
$repoRoot = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
if (-not $BackendDir) { $BackendDir = Join-Path $repoRoot 'backend' }
$BackendDir = [IO.Path]::GetFullPath($BackendDir)
$testRoot = Join-Path $BackendDir ('.test-data/e2e-' + [guid]::NewGuid().ToString('N'))
$dataPath = Join-Path $testRoot 'data'
New-Item -ItemType Directory -Force -Path $testRoot | Out-Null
function Invoke-Pg([string]$Name, [string[]]$Arguments) {
    $process = Start-Process -FilePath (Join-Path $PostgresBin $Name) -ArgumentList $Arguments -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $testRoot "$Name.out") -RedirectStandardError (Join-Path $testRoot "$Name.err")
    $null = $process.Handle
    $process.WaitForExit()
    $process.Refresh()
    if ($process.ExitCode -ne 0) { throw "$Name failed; see $testRoot" }
}
foreach ($port in @($PgPort, $BackendPort, $FrontendPort)) {
    $probe = New-Object System.Net.Sockets.TcpListener([System.Net.IPAddress]::Loopback, $port)
    try { $probe.Start() } finally { $probe.Stop() }
}
$started = $false
$backend = $null
try {
    Invoke-Pg 'initdb.exe' @('-D', $dataPath, '-U', 'hms_e2e', '-A', 'trust', '--encoding=UTF8', '--locale=C')
    Invoke-Pg 'pg_ctl.exe' @('-D', $dataPath, '-l', (Join-Path $testRoot 'postgres.log'), '-o', "`"-p $PgPort -h 127.0.0.1`"", '-w', 'start')
    $started = $true
    Invoke-Pg 'createdb.exe' @('-w', '-h', '127.0.0.1', '-p', "$PgPort", '-U', 'hms_e2e', 'hms_e2e')
    $env:HMS_DB_URL = "jdbc:postgresql://127.0.0.1:$PgPort/hms_e2e"
    $env:HMS_DB_USERNAME = 'hms_e2e'
    $env:HMS_DB_PASSWORD = ''
    $env:HMS_BOOTSTRAP_SUPER_ADMIN_ENABLED = 'true'
    $env:HMS_BOOTSTRAP_SUPER_ADMIN_EMAIL = 'flow@hms.local'
    $env:HMS_BOOTSTRAP_SUPER_ADMIN_PASSWORD = 'Isolated-flow-pass-42'
    $env:HMS_BOOTSTRAP_COMPANY_NAME = 'HMS Healthcare'
    $env:HMS_BOOTSTRAP_COMPANY_CODE = 'HMS'
    $env:HMS_BOOTSTRAP_COMPANY_EMAIL = 'e2e@hms.local'
    $env:HMS_MAIL_ENABLED = 'false'
    $env:HMS_TENANT_LOGIN_URL_TEMPLATE = "http://127.0.0.1:$FrontendPort/login?tenant={slug}"
    $env:HMS_INVITATION_ACCEPT_URL_TEMPLATE = "http://127.0.0.1:$FrontendPort/accept-invitation?token=__TOKEN__&type=owner&tenant={slug}"
    $env:HMS_SECURITY_CORS_ALLOWED_ORIGINS = "http://127.0.0.1:$FrontendPort"
    $command = "mvn -o spring-boot:run `"-Dspring-boot.run.arguments=--server.port=$BackendPort --hms.mail.enabled=false --hms.notification.worker.enabled=false --hms.jobs.enabled=false`""
    $backend = Start-Process -FilePath 'cmd.exe' -ArgumentList @('/c', $command) -WorkingDirectory $BackendDir -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $testRoot 'backend.log') -RedirectStandardError (Join-Path $testRoot 'backend.err')
    $ready = $false
    $deadline = (Get-Date).AddSeconds(180)
    while ((Get-Date) -lt $deadline) {
        try {
            if ((Invoke-WebRequest -UseBasicParsing -TimeoutSec 2 -Uri "http://127.0.0.1:$BackendPort/actuator/health").StatusCode -eq 200) { $ready = $true; break }
        } catch { }
        if ($backend.HasExited) { throw "Backend exited; see $testRoot" }
        Start-Sleep -Seconds 1
    }
    if (-not $ready) { throw "Backend did not become healthy; see $testRoot" }
    $invitationTimingSql = Join-Path $testRoot 'e2e-invitation-timing.sql'
    @"
UPDATE hospital_owner_invitations SET created_at = now() - interval '6 minutes';
CREATE OR REPLACE FUNCTION codex_e2e_age_invitation() RETURNS trigger
LANGUAGE plpgsql AS 'BEGIN NEW.created_at := now() - interval ''6 minutes''; RETURN NEW; END;';
CREATE TRIGGER codex_e2e_age_invitation_trigger
BEFORE INSERT ON hospital_owner_invitations
FOR EACH ROW EXECUTE FUNCTION codex_e2e_age_invitation();
"@ | Set-Content -Path $invitationTimingSql -Encoding ascii
    Invoke-Pg 'psql.exe' @('-w', '-h', '127.0.0.1', '-p', "$PgPort", '-U', 'hms_e2e', '-f', $invitationTimingSql, 'hms_e2e')
    $env:E2E_ISOLATED = 'true'
    $env:E2E_BASE_URL = "http://127.0.0.1:$FrontendPort"
    $env:E2E_VITE_PORT = "$FrontendPort"
    $env:E2E_CORS_ORIGIN = $env:E2E_BASE_URL
    $env:E2E_BACKEND_ORIGIN = "http://127.0.0.1:$BackendPort"
    $env:E2E_API_ORIGIN = $env:E2E_BACKEND_ORIGIN
    $env:E2E_SUPER_EMAIL = $env:HMS_BOOTSTRAP_SUPER_ADMIN_EMAIL
    $env:E2E_SUPER_PASSWORD = $env:HMS_BOOTSTRAP_SUPER_ADMIN_PASSWORD
    Push-Location (Join-Path $repoRoot 'frontend')
    $previousErrorActionPreference = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        & npx playwright test e2e/full-onboarding-workflows.spec.js *> (Join-Path $testRoot 'browser.log')
        $result = $LASTEXITCODE
    } finally {
        $ErrorActionPreference = $previousErrorActionPreference
        Pop-Location
    }
    Write-Output "Browser exit: $result; evidence: $testRoot"
} finally {
    if ($backend -and -not $backend.HasExited) { & taskkill.exe /PID $backend.Id /T /F > $null 2>&1 }
    if ($started) { Invoke-Pg 'pg_ctl.exe' @('-D', $dataPath, '-m', 'fast', '-w', 'stop') }
}
exit $result
