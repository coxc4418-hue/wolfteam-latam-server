@echo off
echo ===================================================
echo Compilando Servidor WolfTeam 2009-2010...
echo ===================================================
cd /d "%~dp0"
if not exist "bin" mkdir "bin"

dir /s /B *.java > sources.txt
javac -d bin -sourcepath . -encoding utf8 @sources.txt

if %ERRORLEVEL% equ 0 (
    echo [EXITO] Servidor compilado correctamente en bin\
) else (
    echo [ERROR] Fallo la compilacion. Verifique JDK 8 o superior.
)
pause
