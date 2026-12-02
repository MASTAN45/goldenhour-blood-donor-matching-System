@echo off
echo ====================================================
echo Starting LifeLink Backend (Spring Boot on port 8080)
echo ====================================================
cd /d "%~dp0backend"
call mvn spring-boot:run
pause
