# PowerShell script to launch both LifeLink backend and frontend in separate windows
Write-Host "====================================================" -ForegroundColor Cyan
Write-Host "   Starting LifeLink Blood Donor System" -ForegroundColor Cyan
Write-Host "====================================================" -ForegroundColor Cyan

$root = $PSScriptRoot

# Backend
Write-Host "Starting Backend in separate terminal..." -ForegroundColor Green
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd '$root\backend'; Write-Host '--- Starting LifeLink Backend on Port 8080 ---' -ForegroundColor Green; mvn spring-boot:run"

# Frontend
Write-Host "Starting Frontend in separate terminal..." -ForegroundColor Green
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd '$root\frontend'; Write-Host '--- Starting LifeLink Frontend on Port 5173 ---' -ForegroundColor Green; if (-not (Test-Path 'node_modules')) { npm install }; npm run dev"

Write-Host "`nBoth services launched!" -ForegroundColor Yellow
Write-Host "  Backend API:  http://localhost:8080" -ForegroundColor White
Write-Host "  Swagger UI:   http://localhost:8080/swagger-ui/index.html" -ForegroundColor White
Write-Host "  Frontend App: http://localhost:5173" -ForegroundColor White
