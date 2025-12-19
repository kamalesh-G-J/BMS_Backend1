@echo off
echo.
echo ================================================
echo   BookMyShow - Fix and Deploy to Render
echo ================================================
echo.
cd /d "%~dp0"
powershell -ExecutionPolicy Bypass -File "%~dp0fix_and_deploy.ps1"
