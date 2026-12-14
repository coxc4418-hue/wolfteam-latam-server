@echo off
echo ============================================================
echo  WolfTeam 2009-2010 - Comprobacion de Puertos (Windows)
echo ============================================================
echo.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0CHECK_PORTS.ps1"
pause
