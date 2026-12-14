@echo off
title Servidor Java WolfTeam (WTServer)
cd /d "%~dp002_SERVER\WTServer"
echo ============================================================
echo   Iniciando Servidor WolfTeam (TCP 8444,40706,40707 - UDP 40707-40710 + relay 40711-40799)
echo ============================================================
echo.

where java >nul 2>&1
if %ERRORLEVEL% equ 0 (
    java -cp "bin;.;*" wtserver.WTServer
) else (
    if exist "C:\Program Files\Common Files\Oracle\Java\javapath\java.exe" (
        "C:\Program Files\Common Files\Oracle\Java\javapath\java.exe" -cp "bin;.;*" wtserver.WTServer
    ) else (
        echo [ERROR] No se encontro Java instalado en el sistema.
    )
)

echo.
echo Servidor detenido.
pause
