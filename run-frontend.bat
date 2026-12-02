@echo off
echo ====================================================
echo Starting LifeLink Frontend (Vite on port 5173)
echo ====================================================
cd /d "%~dp0frontend"
if not exist node_modules (
    echo node_modules not found. Installing packages...
    call npm install
)
call npm run dev
pause
