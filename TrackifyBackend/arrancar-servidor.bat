@echo off
title Trackify - Servidor
cd /d "%~dp0"

if not exist ".env" (
    echo No encuentro el archivo .env en %~dp0
    pause
    exit /b 1
)

for /f "usebackq eol=# tokens=1,* delims==" %%A in (".env") do (
    if not "%%B"=="" set "%%A=%%B"
)

call mvnw.cmd spring-boot:run

pause
