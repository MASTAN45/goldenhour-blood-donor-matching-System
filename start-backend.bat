@echo off
title GoldenHour Backend (Port 8080)
cd /d "%~dp0backend"
echo ===================================================
echo Starting GoldenHour Spring Boot Backend on :8080...
echo ===================================================
mvn spring-boot:run
pause
