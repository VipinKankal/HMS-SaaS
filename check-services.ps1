# Check service status
Write-Host "=== Checking Services ==="

# Check if port 8080 is listening
$tcpTest = Test-NetConnection -Port 8080 -Quiet
Write-Host "Backend port 8080: $tcpTest"

# Check if port 5173 is listening  
$tcpTest2 = Test-NetConnection -Port 5173 -Quiet
Write-Host "Frontend port 5173: $tcpTest2"

# Try simple curl equivalent
try {
    $result = Invoke-WebRequest -Uri "http://127.0.0.1:5173/" -Method Get -TimeoutSec 3
    Write-Host "Frontend response: $($result.StatusCode)"
} catch {
    Write-Host "Frontend not reachable: $_"
}

try {
    $result = Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/v1/auth/login" -Body "{\"email\":\"admin@hms.local\",\"password\":\"Platform-bootstrap-pass-42\"}" -ContentType "application/json" -TimeoutSec 3
    Write-Host "Backend login response: success"
} catch {
    Write-Host "Backend not reachable: $_"
}

Write-Host "=== Done ==="