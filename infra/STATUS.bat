@echo off
echo ============================================================
echo  WolfTeam 2009-2010 - Estado de Servicios Activos
echo ============================================================
echo.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0STATUS.ps1"
pause
