@echo off
cd D:\HMS-SaaS\backend
mvn spring-boot:run > backend.log 2>&1 &
echo %ERRORLEVEL% > backend.pid
timeout /t 45 /nobreak > nul