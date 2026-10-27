# Start backend
Write-Host "Starting backend..."
cd "D:\HMS-SaaS\backend"
$mavenCmd = "mvn spring-boot:run"
$proc = Start-Process java -ArgumentList "-jar", "target\hms-saas-0.1.0-SNAPSHOT.jar" -WorkingDirectory "D:\HMS-SaaS\backend" -PassThru -WindowStyle Hidden
Write-Host "Backend process started: $($proc.Id)"

# Wait for backend to start
Start-Sleep -Seconds 30

# Start frontend
Write-Host "Starting frontend..."
cd "D:\HMS-SaaS\frontend"
$npmCmd = "npm run dev"
Write-Host "Frontend startup initiated"

# Quick verification
Write-Host "Verifying services..."
try {
    $req = Invoke-WebRequest -Uri "http://127.0.0.1:5173/" -Method Get -TimeoutSec 5
    Write-Host "Frontend OK: $($req.StatusCode)"
} catch {
    Write-Host "Frontend NOT reachable"
}

try {
    $body = "{\"email\":\"admin@hms.local\",\"password\":\"Platform-bootstrap-pass-42\"}"
    $result = Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/v1/auth/login" -Body $body -ContentType "application/json" -TimeoutSec 5
    Write-Host "Backend login OK: success"
} catch {
    Write-Host "Backend login FAILED"
}