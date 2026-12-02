@echo off
setlocal

rem Convenience script to launch MySQL client for GoldenHour database
rem Default binary location: C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe

if "%MYSQL_BIN%"=="" (
    if exist "C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe" (
        set "MYSQL_BIN=C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe"
    ) else if exist "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" (
        set "MYSQL_BIN=C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe"
    ) else (
        set "MYSQL_BIN=mysql"
    )
)

set DB_USER=%DB_USERNAME%
if "%DB_USER%"=="" set DB_USER=lifelink

set DB_PASS=%DB_PASSWORD%
if "%DB_PASS%"=="" set DB_PASS=LifeLink@123

set DB_NAME=lifelink
if not "%~1"=="" set DB_NAME=%~1

echo Connecting to %DB_NAME% as %DB_USER% using %MYSQL_BIN%...
"%MYSQL_BIN%" -u "%DB_USER%" -p"%DB_PASS%" "%DB_NAME%"
