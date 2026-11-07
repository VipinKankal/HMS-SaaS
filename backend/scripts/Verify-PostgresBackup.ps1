[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)] [string] $BackupFile,
    [string] $PgBin = 'C:\Program Files\PostgreSQL\18\bin',
    [string] $DbHost = 'localhost',
    [int] $Port = 5432,
    [Parameter(Mandatory = $true)] [string] $Database,
    [Parameter(Mandatory = $true)] [string] $Username
)

$ErrorActionPreference = 'Stop'
$dump = Join-Path $PgBin 'pg_restore.exe'
$psql = Join-Path $PgBin 'psql.exe'

foreach ($tool in @($dump, $psql)) {
    if (-not (Test-Path -LiteralPath $tool)) { throw "PostgreSQL tool not found: $tool" }
}
if (-not (Test-Path -LiteralPath $BackupFile)) { throw "Backup file not found: $BackupFile" }

$item = Get-Item -LiteralPath $BackupFile
$hash = Get-FileHash -LiteralPath $BackupFile -Algorithm SHA256
Write-Output "Backup: $($item.FullName)"
Write-Output "SizeBytes: $($item.Length)"
Write-Output "SHA256: $($hash.Hash)"

& $dump -l $BackupFile *> $null
if ($LASTEXITCODE -ne 0) { throw "pg_restore archive listing failed" }
Write-Output 'Archive listing: PASS'

$query = "SELECT current_database(), current_user, inet_server_addr(), inet_server_port(), version();"
& $psql -h $DbHost -p $Port -U $Username -d $Database -v ON_ERROR_STOP=1 -c $query
if ($LASTEXITCODE -ne 0) { throw "Read-only database identity check failed" }
Write-Output 'Database identity check: PASS'

$history = "SELECT version, success FROM flyway_schema_history ORDER BY installed_rank DESC LIMIT 1;"
& $psql -h $DbHost -p $Port -U $Username -d $Database -v ON_ERROR_STOP=1 -c $history
if ($LASTEXITCODE -ne 0) { throw "Read-only Flyway history check failed" }
Write-Output 'Flyway history check: PASS'
Write-Output 'No database writes, restore, migration, or cleanup were performed.'
