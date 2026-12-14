@echo off
title WolfTeam Solo Test Bot (ProbeBot)
echo ===================================================
echo     WOLFTEAM SOLO TEST BOT (ProbeBot)
echo ===================================================
echo.
echo Este bot entra como segundo jugador a tu sala y da READY
echo para que puedas probar e iniciar la partida TU SOLO sin tu amigo.
echo.
set /p ROOM_NUM="Introduce el numero de tu sala (usualmente 0 si es la primera sala): "
if "%ROOM_NUM%"=="" set ROOM_NUM=0

echo.
echo Conectando como 'admin' a la sala %ROOM_NUM% en 181.215.254.225...
java -cp bin WTProbe admin test123 181.215.254.225 40707 match %ROOM_NUM%

pause
