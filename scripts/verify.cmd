@echo off
REM Lifelink Verification Runner for Windows Command Prompt (CMD)
REM Stage 1: Backend test-compile check before running full pipeline

cd /d "%~dp0..\backend"
call mvn -B test-compile
if errorlevel 1 (
    echo [ERROR] test sources do not compile
    exit /b 1
)

cd /d "%~dp0.."
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0verify.ps1" %*
exit /b %ERRORLEVEL%
