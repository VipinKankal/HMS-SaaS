param(
    [string]$PostgresBin = 'C:/Program Files/PostgreSQL/18/bin',
    [int]$PgPort = 55487,
    [int]$BackendPort = 18087,
    [int]$FrontendPort = 15187
)
$ErrorActionPreference = 'Stop'
$repoRoot = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$backendRoot = Join-Path $repoRoot 'backend'
$testRoot = Join-Path $backendRoot ('target/bed-e2e-' + [guid]::NewGuid().ToString('N'))
$dataPath = Join-Path $testRoot 'data'
New-Item -ItemType Directory -Force -Path $testRoot | Out-Null
$env:JAVA_HOME = 'C:/Users/vipin/.jdks/loom-ea-25-loom+1-11'
$env:PATH = "$env:JAVA_HOME/bin;$env:PATH"
foreach ($port in @($PgPort,$BackendPort,$FrontendPort)) {
    $probe = New-Object System.Net.Sockets.TcpListener([System.Net.IPAddress]::Loopback,$port)
    try { $probe.Start() } finally { $probe.Stop() }
}
function Invoke-Pg([string]$Name,[string[]]$Arguments) {
    $process = Start-Process -FilePath (Join-Path $PostgresBin $Name) -ArgumentList $Arguments -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $testRoot "$Name.out") -RedirectStandardError (Join-Path $testRoot "$Name.err")
    $null = $process.Handle
    $process.WaitForExit()
    $process.Refresh()
    if ($process.ExitCode -ne 0) { throw "$Name failed; see $testRoot" }
}
$started = $false
$backendProcess = $null
$result = 1
try {
    Invoke-Pg 'initdb.exe' @('-D',$dataPath,'-U','hms_test','-A','trust','--encoding=UTF8','--locale=C')
    Invoke-Pg 'pg_ctl.exe' @('-D',$dataPath,'-l',(Join-Path $testRoot 'postgres.log'),'-o',"`"-p $PgPort -h 127.0.0.1`"",'-w','start')
    $started = $true
    Invoke-Pg 'createdb.exe' @('-w','-h','127.0.0.1','-p',"$PgPort",'-U','hms_test','hms_test')
    $env:E2E_ISOLATED = 'true'
    $env:HMS_E2E_FIXTURE_PASSWORD = 'Inventory-' + [guid]::NewGuid().ToString('N') + '-42'
    $env:E2E_BED_FIXTURE = Join-Path $testRoot 'fixture.json'
    Push-Location $backendRoot
    try {
        & mvn -o "-Dhms.test.jdbc-url=jdbc:postgresql://127.0.0.1:$PgPort/hms_test" "-Dhms.test.bed-e2e-fixture=$env:E2E_BED_FIXTURE" '-Dtest=BedInventoryBrowserFixtureTest' test *> (Join-Path $testRoot 'fixture.log')
        if ($LASTEXITCODE -ne 0) { throw "Isolated fixture failed; see $testRoot/fixture.log" }
    } finally { Pop-Location }
    $env:HMS_DB_URL = "jdbc:postgresql://127.0.0.1:$PgPort/hms_test"
    $env:HMS_DB_USERNAME = 'hms_test'
    $env:HMS_DB_PASSWORD = ''
    $env:HMS_MAIL_ENABLED = 'false'
    $env:HMS_SECURITY_CORS_ALLOWED_ORIGINS = "http://127.0.0.1:$FrontendPort"
    $command = "mvn -o spring-boot:run `"-Dspring-boot.run.arguments=--spring.datasource.url=jdbc:postgresql://127.0.0.1:$PgPort/hms_test --spring.datasource.username=hms_test --spring.datasource.password= --spring.flyway.url=jdbc:postgresql://127.0.0.1:$PgPort/hms_test --spring.flyway.user=hms_test --spring.flyway.password= --server.address=127.0.0.1 --server.port=$BackendPort --hms.mail.enabled=false --hms.notification.worker.enabled=false --hms.jobs.enabled=false --logging.level.root=INFO --logging.level.org.springframework=INFO --logging.level.org.hibernate=WARN`""
    $backendProcess = Start-Process -FilePath 'cmd.exe' -ArgumentList @('/c',$command) -WorkingDirectory $backendRoot -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $testRoot 'backend.log') -RedirectStandardError (Join-Path $testRoot 'backend.err')
    $ready = $false
    $deadline = (Get-Date).AddSeconds(180)
    while ((Get-Date) -lt $deadline) {
        try { if ((Invoke-WebRequest -UseBasicParsing -TimeoutSec 2 -Uri "http://127.0.0.1:$BackendPort/actuator/health").StatusCode -eq 200) { $ready = $true; break } } catch { }
        if ($backendProcess.HasExited) { throw "Backend exited; see $testRoot/backend.log" }
        Start-Sleep -Seconds 1
    }
    if (-not $ready) { throw "Backend health unavailable; see $testRoot" }
    $env:E2E_BASE_URL = "http://127.0.0.1:$FrontendPort"
    $env:E2E_VITE_PORT = "$FrontendPort"
    $env:E2E_CORS_ORIGIN = $env:E2E_BASE_URL
    $env:E2E_BACKEND_ORIGIN = "http://127.0.0.1:$BackendPort"
    $env:E2E_API_ORIGIN = $env:E2E_BACKEND_ORIGIN
    $env:E2E_SKIP_WEBSERVER = ''
    Push-Location (Join-Path $repoRoot 'frontend')
    try {
        & npx playwright test e2e/create-bed.spec.js --reporter=list *> (Join-Path $testRoot 'browser.log')
        $result = $LASTEXITCODE
    } finally { Pop-Location }
    Write-Output "Bed browser exit: $result; evidence: $testRoot"
} finally {
    if ($backendProcess -and -not $backendProcess.HasExited) { & taskkill.exe /PID $backendProcess.Id /T /F > $null 2>&1 }
    if ($started) { Invoke-Pg 'pg_ctl.exe' @('-D',$dataPath,'-m','fast','-w','stop') }
    $env:HMS_E2E_FIXTURE_PASSWORD = ''
}
exit $result
