@echo off
REM WolfTeam Private Server - Veritabani Kurulumu
REM XAMPP MySQL kullanir: C:\xampp\mysql\bin\mysql.exe
REM Calistirmadan once XAMPP MySQL'in acik oldugundan emin olun.

set MYSQL=C:\xampp\mysql\bin\mysql.exe

if not exist "%MYSQL%" (
    echo [HATA] mysql.exe bulunamadi: %MYSQL%
    echo XAMPP'in dogru yolda olup olmadigini kontrol edin.
    echo Veya Python scriptini kullanin: python import_db.py
    pause
    exit /b 1
)

echo [OK] mysql.exe bulundu, veritabani kuruluyor...
"%MYSQL%" -u root < "%~dp0wolfteam_db.sql"

if %ERRORLEVEL% NEQ 0 (
    echo [HATA] Kurulum basarisiz oldu.
    pause
    exit /b 1
)

echo [OK] Veritabani basariyla kuruldu!
echo.
echo Kullanici: admin
echo Sifre:     admin
echo DB:        wolfteam
echo.
pause
