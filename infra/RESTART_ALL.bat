@echo off
echo ============================================================
echo  WolfTeam 2009-2010 - Reiniciar Plataforma Completa
echo ============================================================
call "%~dp0STOP_ALL.bat"
timeout /t 2 /nobreak >nul
call "%~dp0START_ALL.bat"
