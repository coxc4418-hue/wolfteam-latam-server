@echo off
REM ============================================================
REM  WolfTeam Server Console
REM  Put these 3 files in your SERVER folder (the one with bin\ and your .java):
REM    wtserver_console.py   wtserver_bg.png   run_server_console.bat
REM  Then double-click this file.
REM ============================================================
cd /d "%~dp0"
python wtserver_console.py
echo.
echo (Console stopped. You can close this window.)
pause
