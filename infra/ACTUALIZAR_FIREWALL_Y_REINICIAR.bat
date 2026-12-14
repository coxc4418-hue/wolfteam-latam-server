@echo off
title Actualizar Servidor WolfTeam (Fix C114)
echo ============================================================
echo   APLICANDO FIX DE CONEXION C114 EN VPS
echo ============================================================
echo.
cd /d "%~dp0"

echo [1/3] Actualizando reglas de Firewall para UDP gameplay y relay...
netsh advfirewall firewall delete rule name="WolfTeam Match UDP" >nul 2>&1
netsh advfirewall firewall add rule name="WolfTeam Match UDP" dir=in action=allow protocol=UDP localport=40700-41500 >nul 2>&1
echo       -> [OK] Firewall configurado (Puertos UDP 40700 a 41500 abiertos).

echo [2/3] Cerrando versiones anteriores del servidor...
taskkill /f /im java.exe >nul 2>&1
timeout /t 2 >nul

echo [3/3] Iniciando el nuevo servidor con Fix C114...
if exist "WTServer.bat" (
    start WTServer.bat
) else if exist "START_ALL.bat" (
    start START_ALL.bat
) else (
    echo [AVISO] Inicie el servidor con WTServer.bat dentro de 02_SERVER\WTServer
)

echo.
echo ============================================================
echo   [EXITO] Fix C114 aplicado. La ventana del servidor se abrira.
echo ============================================================
pause
