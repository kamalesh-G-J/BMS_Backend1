@echo off
echo.
echo ================================================
echo   BookMyShow Backend - Git Setup for Render
echo ================================================
echo.
cd /d "%~dp0"
powershell -ExecutionPolicy Bypass -File "%~dp0setup_git.ps1"
