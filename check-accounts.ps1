$psql = "C:\Program Files\PostgreSQL\18\bin\psql"
# Try connecting via TCP
$result = & $psql -h 127.0.0.1 -U hms_saas_v1 -d hms_saas_v1 -c "SELECT 'connected' as status;" 2>&1
Write-Host "Result: $result"