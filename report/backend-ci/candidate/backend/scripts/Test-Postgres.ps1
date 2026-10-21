param(
    [string]$PostgresBin = 'C:/Program Files/PostgreSQL/18/bin',
    [int]$Port = 55439,
    [string]$Tests = '*',
    [string]$LogName = 'postgres-verification.log'
)
$ErrorActionPreference = 'Stop'
$backendRoot = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$testRoot = Join-Path $backendRoot ('target/pg-test-' + [guid]::NewGuid().ToString('N'))
$dataPath = Join-Path $testRoot 'data'
New-Item -ItemType Directory -Path $testRoot -Force | Out-Null
$started = $false
Push-Location $backendRoot
try {
    & (Join-Path $PostgresBin 'initdb.exe') -D $dataPath -U hms_test -A trust --encoding=UTF8 --locale=C > (Join-Path $testRoot 'initdb.log') 2>&1
    if ($LASTEXITCODE -ne 0) { throw 'Isolated PostgreSQL initialization failed' }
    # This fresh cluster listens only on loopback; no existing database is used.
    & (Join-Path $PostgresBin 'pg_ctl.exe') -D $dataPath -l (Join-Path $testRoot 'postgres.log') -o "-p $Port -h 127.0.0.1" -w start
    if ($LASTEXITCODE -ne 0) { throw 'Isolated PostgreSQL startup failed' }
    $started = $true
    & (Join-Path $PostgresBin 'createdb.exe') -h 127.0.0.1 -p $Port -U hms_test hms_test
    if ($LASTEXITCODE -ne 0) { throw 'Test database creation failed' }
    & mvn -o "-Dhms.test.jdbc-url=jdbc:postgresql://127.0.0.1:$Port/hms_test" "-Dtest=$Tests" test *> (Join-Path $backendRoot "target/$LogName")
    $testExitCode = $LASTEXITCODE
} finally {
    if ($started) {
        & (Join-Path $PostgresBin 'pg_ctl.exe') -D $dataPath -m fast -w stop
    }
    Pop-Location
}
exit $testExitCode
