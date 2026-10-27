$psql = "C:\Program Files\PostgreSQL\18\bin\psql"
$result = & $psql -U hms_saas_v1 -d hms_saas_v1 -c "SELECT id, email, role FROM users;" 2>&1
Write-Host "=== USERS ==="
Write-Host $result