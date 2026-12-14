@echo off
title PRUEBA RELAY sin juego - parte PC
cd /d "%~dp0"
echo Entra a la sala RelayTest del VPS desde tu PC (otra IP).
set /p BOTUSER="Cuenta para este bot [mod2]: "
if "%BOTUSER%"=="" set BOTUSER=mod2
set /p ROOM="Numero de sala RelayTest [0]: "
if "%ROOM%"=="" set ROOM=0
java -cp bin WTProbe %BOTUSER% x 181.215.254.225 40707 match %ROOM%
pause
