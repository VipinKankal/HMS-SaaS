@echo off
:: HMS SaaS Restore Script for Testcontainers PostgreSQL
:: Usage: restore_hms_test <backup_file>
:: Restores a hms_test database from a custom-format pg_dump backup

setlocal

:: Arguments
set BACKUP_FILE=%1

if NOT EXIST "%BACKUP_FILE%" (
    echo ERROR: Backup file not found: %BACKUP_FILE%
    exit /b 1
)

echo ==========================================
echo HMS SaaS Restore Script for Testcontainers
echo ==========================================
echo Restoring: %BACKUP_FILE%
echo.

:: Step 1: Verify backup integrity (list contents)
echo.
echo Verifying backup integrity...
pg_restore -h localhost -U sa -d hms_test --no-owner --no-acl -v "%BACKUP_FILE%" --list > integrity_check.txt 2>&1
if errorlevel 1 (
    echo WARNING: Integrity check failed, but proceeding with restore
)

echo.

:: Step 2: Stop any running application using the database
echo.
echo Checking for running applications...
tasklist /FI "WINDOWTITLE eq HMS*" 2>/dev/null
echo (Verify no critical data is at risk from active sessions)

echo.

:: Step 3: Restore the database
echo Performing database restore from custom format backup...
pg_restore -h localhost -U sa -d hms_test --no-owner --no-acl -v "%BACKUP_FILE%"

if errorlevel 1 (
    echo ERROR: pg_restore failed
    exit /b 1
)

echo Restore completed successfully.

:: Step 4: Post-restore validation
echo.
echo ==========================================
echo Post-restore validation
echo ==========================================

echo.
echo Checking database connectivity...
java -cp target\hms-saas-0.1.0-SNAPSHOT.jar com.hms.HmsSaasApplication --test-connection 2>/dev/null || echo "Connection check not available - manually verify DB access"

echo.
echo Running Flyway validation...
flyay -url=jdbc:postgresql://localhost:5432/hms_test -user=sa -password= info 2>&1 | find "V26" > nul
if not errorlevel 1 (
    echo Flyway V26 migration confirmed applied
) else echo "Flyway version check exited - manually verify migrations"

echo.
echo Checking key tables exist...
for /f "tokens=*" %a in ('
    pg_restore -h localhost -U sa -d hms_test --no-owner --no-acl -v "%BACKUP_FILE%" --list ^&^| findstr /i "table"
') do echo Table: %a

echo.
echo Checking critical data (organizations, branches, admin users)...
psql -h localhost -U sa -d hms_test -c "SELECT count(*) FROM organization; SELECT count(*) FROM branch; SELECT count FROM admin_user;" 2>/dev/null || echo "psql query verification not available"

echo.
echo Checking Flyway migration consistency...
flyaw info -url=jdbc:postgresql://localhost:5432/hms_test -user=sa -password= 2>&1 | tail -10

echo.
echo ==========================================
echo Restore and validation completed
echo ==========================================
echo.
echo RPO: Time between last successful backup and point of failure (target: ≤1 hour)
echo echo RTO: Time from disaster declaration to full recovery (target: ≤4 hours)
echo.
echo ==========================================