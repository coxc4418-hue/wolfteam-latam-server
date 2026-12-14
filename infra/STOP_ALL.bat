@echo off
echo ============================================================
echo  WolfTeam 2009-2010 - Detener Todos los Servicios
echo ============================================================
echo.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0STOP_ALL.ps1"
pause
