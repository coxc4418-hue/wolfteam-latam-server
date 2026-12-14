@echo off
setlocal enabledelayedexpansion
title Instalador y Configurador WolfTeam 2009-2010 (Windows VPS)
echo ============================================================
echo   WolfTeam Classic 2009-2010 - Setup para Windows VPS
echo ============================================================
echo.

cd /d "%~dp0"

:: 1. Detectar IP del VPS
set VPS_IP=181.215.254.225
echo [1/5] Configurando IP publica del servidor: %VPS_IP%

:: Escribir en server.properties
(
echo # Configuracion automatica Windows VPS
echo server.public_ip=%VPS_IP%
echo server.login_port=8444
echo server.broker_port=40706
echo server.game_port=40707
echo api.url=http://127.0.0.1/wolfteam/
) > "%~dp002_SERVER\WTServer\server.properties"
echo      -> server.properties actualizado correctamente.

:: 2. Verificar Java
echo.
echo [2/5] Comprobando Java...
where java >nul 2>&1
if %ERRORLEVEL% equ 0 (
    echo      -> [OK] Java detectado en el sistema.
    java -version
) else (
    echo      -> [ALERTA] Java no esta en el PATH.
    echo         Por favor descargue e instale Java (OpenJDK o JRE 8/17/21):
    echo         https://adoptium.net/temurin/releases/
)

:: 3. Verificar PHP
echo.
echo [3/5] Comprobando PHP...
where php >nul 2>&1
if %ERRORLEVEL% equ 0 (
    echo      -> [OK] PHP detectado en el sistema.
    php -v
) else (
    echo      -> [ALERTA] PHP no detectado. Puede instalar XAMPP o PHP para Windows.
)

:: 4. Reglas del Firewall de Windows (Abrir solo puertos necesarios)
echo.
echo [4/5] Configurando Firewall de Windows para los puertos del juego...
netsh advfirewall firewall add rule name="WolfTeam Web API" dir=in action=allow protocol=TCP localport=80 >nul 2>&1
netsh advfirewall firewall add rule name="WolfTeam Admin Panel" dir=in action=allow protocol=TCP localport=8080 >nul 2>&1
netsh advfirewall firewall add rule name="WolfTeam Login CComm" dir=in action=allow protocol=TCP localport=8444 >nul 2>&1
netsh advfirewall firewall add rule name="WolfTeam Broker" dir=in action=allow protocol=TCP localport=40706 >nul 2>&1
netsh advfirewall firewall add rule name="WolfTeam Game Server TCP" dir=in action=allow protocol=TCP localport=40707 >nul 2>&1
netsh advfirewall firewall add rule name="WolfTeam Match UDP" dir=in action=allow protocol=UDP localport=40700-41500 >nul 2>&1
echo      -> [OK] Puertos 80, 8080, 8444, 40706, 40707 TCP y 40700-41500 UDP habilitados en Firewall.

:: 5. Base de datos
echo.
echo [5/5] Base de datos:
echo      El archivo maestro SQL esta en:
echo      C:\WolfTeam\02_SERVER\wolfteam_full_database.sql
echo      (Importelo en su MySQL / MariaDB o phpMyAdmin con base de datos 'wolfteam')

echo.
echo ============================================================
echo [CONFIGURACION LISTA]
echo Para iniciar el servidor completo haga doble clic en:
echo    START_ALL.bat
echo ============================================================
pause
