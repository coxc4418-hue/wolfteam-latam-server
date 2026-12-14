@echo off
echo ============================================================
echo  WolfTeam 2009-2010 - Comprobacion de Base de Datos
echo ============================================================
echo.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0CHECK_DATABASE.ps1"
pause
