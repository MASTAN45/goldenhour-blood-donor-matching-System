@echo off
echo ====================================================
echo   Starting LifeLink Blood Donor System
echo ====================================================
set "ROOT_DIR=%~dp0"

echo [1/2] Launching Backend (Spring Boot on Port 8080)...
start "LifeLink Backend [Port 8080]" cmd /k "call "%ROOT_DIR%run-backend.bat""

echo [2/2] Launching Frontend (Vite on Port 5173)...
start "LifeLink Frontend [Port 5173]" cmd /k "call "%ROOT_DIR%run-frontend.bat""

echo.
echo ====================================================
echo Both services launched in separate terminal windows:
echo   - Backend:  http://localhost:8080
echo   - Swagger:  http://localhost:8080/swagger-ui/index.html
echo   - Frontend: http://localhost:5173
echo ====================================================
