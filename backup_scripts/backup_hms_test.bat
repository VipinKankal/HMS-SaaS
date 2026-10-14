@echo off
:: HMS SaaS Backup Script for Testcontainers PostgreSQL
:: Usage: backup_hms_test <backup_dir>
:: Creates a full pg_dump backup of the hms_test database

setlocal

:: Arguments
set BACKUP_DIR=%1
if NOT EXISTS "%BACKUP_DIR%" (
    echo Creating backup directory: %BACKUP_DIR%
    mkdir "%BACKUP_DIR%"
)

set TIMESTAMP=%DATE:~-4%%DATE:~3,2%%DATE:~0,2%_%TIME:~-2%%TIME:~0,2%
set BACKUP_NAME=hms_test_%TIMESTAMP%

echo ==========================================
echo HMS SaaS Backup Script for Testcontainers
echo ==========================================
echo Backup directory: %BACKUP_DIR%
echo Backup name: %BACKUP_NAME%
echo.

:: Step 1: Determine PostgreSQL connection details
:: For Testcontainers, the URL is typically jdbc:postgresql://localhost:PORT/hms_test
echo.
echo Checking PostgreSQL connectivity...

set POSTGRES_HOST=localhost
set POSTGRES_PORT=5432
set POSTGRES_USER=sa
set POSTGRES_DB=hms_test

:: Verify PostgreSQL is reachable
ping -n 1 -w 1000 %POSTGRES_HOST% >nul 2>&1
if errorlevel 1 (
    echo WARNING: PostgreSQL host %POSTGRES_HOST% not reachable via ping
    echo Proceeding with pg_dump anyway - check JDBC URL manually
)

echo.

:: Step 2: Perform logical backup using pg_dump (recommended - custom format)
echo Performing pg_dump backup (custom format - compressed)...
pg_dump -h %POSTGRES_HOST% -p %POSTGRES_PORT% -U %POSTGRES_USER% -d %POSTGRES_DB% ^
    --no-owner --no-acl -Fc -f "%BACKUP_DIR%\%BACKUP_NAME%.backup"

if errorlevel 1 (
    echo ERROR: pg_dump failed
    exit /b 1
)

echo pg_dump completed successfully.

:: Step 3: Also save schema separately for reference
echo.
echo Performing schema-only backup...
pg_dump -s -h %POSTGRES_HOST% -p %POSTGRES_PORT% -U %POSTGRES_USER% -d %POSTGRES_DB% --no-owner --no-acl ^
    "%BACKUP_DIR%\%BACKUP_NAME%_schema.sql"

if errorlevel 1 (
    echo WARNING: Schema-only backup failed, but full backup succeeded
)

echo Schema backup completed.

:: Step 4: Save data-only backup
echo.
echo Performing data-only backup...
pg_dump -a -h %POSTGRES_HOST% -p %POSTGRES_PORT% -U %POSTGRES_USER% -d %POSTGRES_DB% --no-owner --no-acl ^
    "%BACKUP_DIR%\%BACKUP_NAME%_data.sql"

if errorlevel 1 (
    echo WARNING: Data-only backup failed
)

echo Backup completed successfully.
echo.
echo Backup location: %BACKUP_DIR%\%BACKUP_NAME%
echo.
echo Next steps:
echo 1. Verify backup integrity: pg_restore -v "%BACKUP_DIR%\%BACKUP_NAME%.backup" --list
echo 2. Store backup in secure, off-site location
echo 2. Encrypt backup if required: gpg --symmetric --cipher-algo AES256 "%BACKUP_DIR%\%BACKUP_NAME%.backup"
echo 3. Record RPO: time since last successful backup
echo 4. Record RTO: time to restore from backup when needed
echo.

:: Retention management (optional - comment out if not desired)
set RETENTION_DAYS=30
echo Running retention cleanup (keep last %RETENTION_DAYS% days)...
forfiles /p "%BACKUP_DIR%" /s /m *.backup /d -%RETENTION_DAYS% -c "cmd /c del /p @path" 2>/dev/null

echo.
echo ==========================================
echo Backup script completed
echo ==========================================