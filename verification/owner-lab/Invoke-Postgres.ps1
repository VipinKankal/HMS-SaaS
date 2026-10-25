param(
    [string]$PostgresBin = 'C:/Program Files/PostgreSQL/18/bin',
    [int]$Port = 55489,
    [string]$Tests = 'LaboratoryPricingIntegrationTest,DoctorConsultationPricingIntegrationTest',
    [string]$LogName = 'postgres-integration.log'
)
$ErrorActionPreference = 'Stop'
$backendRoot = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../../backend'))
$testRoot = Join-Path $backendRoot ('.test-data/pg-test-' + [guid]::NewGuid().ToString('N'))
$dataPath = Join-Path $testRoot 'data'
New-Item -ItemType Directory -Path $testRoot -Force | Out-Null
$started = $false
function Invoke-PostgresTool([string]$Name, [string[]]$Arguments) {
    $process = Start-Process -FilePath (Join-Path $PostgresBin $Name) -ArgumentList $Arguments -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $testRoot "$Name.out") -RedirectStandardError (Join-Path $testRoot "$Name.err")
    # Retain the process handle before it exits, and wait only for the launcher.
    # Start-Process -Wait also waits for postgres descendants on Windows.
    $null = $process.Handle
    $process.WaitForExit()
    $process.Refresh()
    if ($process.ExitCode -ne 0) { throw "$Name failed; see $testRoot" }
}
Push-Location $backendRoot
try {
    Invoke-PostgresTool 'initdb.exe' @('-D', $dataPath, '-U', 'hms_test', '-A', 'trust', '--encoding=UTF8', '--locale=C')
    # This fresh cluster listens only on loopback; no existing database is used.
    Invoke-PostgresTool 'pg_ctl.exe' @('-D', $dataPath, '-l', (Join-Path $testRoot 'postgres.log'), '-o', "`"-p $Port -h 127.0.0.1`"", '-w', 'start')
    $started = $true
    Invoke-PostgresTool 'createdb.exe' @('-w', '-h', '127.0.0.1', '-p', "$Port", '-U', 'hms_test', 'hms_test')
    New-Item -ItemType Directory -Force -Path (Join-Path $backendRoot 'target') | Out-Null
    & mvn -o -f owner-lab-verification.pom.xml "-Dhms.test.jdbc-url=jdbc:postgresql://127.0.0.1:$Port/hms_test" "-Dtest=$Tests" test *> (Join-Path $backendRoot "../verification/owner-lab/$LogName")
    $testExitCode = $LASTEXITCODE
} finally {
    if ($started) {
        Invoke-PostgresTool 'pg_ctl.exe' @('-D', $dataPath, '-m', 'fast', '-w', 'stop')
    }
    Pop-Location
}
exit $testExitCode
