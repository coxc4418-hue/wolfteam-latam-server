# Start all WolfTeam services (Intelligent XAMPP / PHP / Java Detector)
$baseDir = Split-Path -Parent $MyInvocation.MyCommand.Path

Write-Host "Iniciando Plataforma Completa WolfTeam 2009-2010..." -ForegroundColor Cyan
Write-Host "Directorio Base: $baseDir"

# Detect PHP executable
$phpExe = Get-Command php -ErrorAction SilentlyContinue
if (-not $phpExe) {
    if (Test-Path "C:\xampp\php\php.exe") {
        $phpPath = "C:\xampp\php\php.exe"
    } else {
        $phpPath = $null
    }
} else {
    $phpPath = $phpExe.Source
}

# 1. Configurar Web API en Apache de XAMPP o PHP standalone
$htdocsSource = Join-Path $baseDir "02_SERVER\htdocs"
if (Test-Path "C:\xampp\htdocs") {
    Write-Host "1. Detectado XAMPP. Copiando API y Login a C:\xampp\htdocs..." -ForegroundColor Green
    if (-not (Test-Path "C:\xampp\htdocs\api")) { New-Item -ItemType Directory -Path "C:\xampp\htdocs\api" -Force | Out-Null }
    if (-not (Test-Path "C:\xampp\htdocs\wolfteam")) { New-Item -ItemType Directory -Path "C:\xampp\htdocs\wolfteam" -Force | Out-Null }
    Copy-Item -Path "$htdocsSource\api\*" -Destination "C:\xampp\htdocs\api\" -Force -Recurse
    Copy-Item -Path "$htdocsSource\wolfteam\*" -Destination "C:\xampp\htdocs\wolfteam\" -Force -Recurse
    # Launcher news (noticias.txt / promo.png): copied once, later edits on the VPS are kept
    if (-not (Test-Path "C:\xampp\htdocs\launcher")) { Copy-Item -Path "$htdocsSource\launcher" -Destination "C:\xampp\htdocs\launcher" -Recurse -Force }

    # Copy Admin Panel to XAMPP htdocs/admin so Apache serves it directly!
    $panelSource = Join-Path $baseDir "06_ADMIN_PANEL"
    if (-not (Test-Path "C:\xampp\htdocs\admin")) { New-Item -ItemType Directory -Path "C:\xampp\htdocs\admin" -Force | Out-Null }
    Copy-Item -Path "$panelSource\*" -Destination "C:\xampp\htdocs\admin\" -Force -Recurse
    Write-Host "   -> [OK] API y Panel Administrativo vinculados a Apache (C:\xampp\htdocs)." -ForegroundColor Green
} elseif ($phpPath) {
    Write-Host "1. Levantando API Web y Servicio de Login con PHP standalone (Puerto 80)..." -ForegroundColor Yellow
    Start-Process -FilePath $phpPath -ArgumentList "-S 0.0.0.0:80 -t `"$htdocsSource`"" -WindowStyle Minimized -PassThru | Out-Null

    $panelPath = Join-Path $baseDir "06_ADMIN_PANEL"
    Write-Host "2. Levantando Panel Administrativo Web con PHP standalone (Puerto 8080)..." -ForegroundColor Yellow
    Start-Process -FilePath $phpPath -ArgumentList "-S 0.0.0.0:8080 -t `"$panelPath`"" -WindowStyle Minimized -PassThru | Out-Null
} else {
    Write-Host "[AVISO] No se encontro php.exe ni XAMPP. Por favor instale XAMPP o anada PHP al PATH." -ForegroundColor Red
}

# 3. Start WTServer Java Core
$serverPath = Join-Path $baseDir "02_SERVER\WTServer"
Write-Host "3. Levantando Nucleo Servidor Java (Login 8444 / Broker 40706 / Game 40707)..." -ForegroundColor Yellow

$javaRunning = Get-Process -Name "java" -ErrorAction SilentlyContinue
if (-not $javaRunning) {
    Start-Process -FilePath "java" -ArgumentList "-cp bin wtserver.WTServer" -WorkingDirectory $serverPath
} else {
    Write-Host "   -> [INFO] El servidor Java ya esta en ejecucion en otra ventana." -ForegroundColor Green
}

Start-Sleep -Seconds 1

Write-Host ""
Write-Host "============================================================" -ForegroundColor Green
Write-Host " [PLATAFORMA WOLFTEAM OPERATIVA]" -ForegroundColor Green
Write-Host "============================================================" -ForegroundColor Green
Write-Host "  - Web API / Login:       http://localhost/api/login.php" -ForegroundColor White
Write-Host "  - Panel Administrativo:  http://localhost/admin  (o puerto 8080)" -ForegroundColor White
Write-Host "  - Broker / Lobby:        Puerto TCP 40706" -ForegroundColor White
Write-Host "  - Game Server:           Puerto TCP 40707 y UDP 40707-40709" -ForegroundColor White
Write-Host "============================================================" -ForegroundColor Green
