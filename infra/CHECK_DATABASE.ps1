# Check MySQL/MariaDB Connection and wolfteam tables
$dbHost = "127.0.0.1"
$dbUser = "root"
$dbName = "wolfteam"

Write-Host "Verificando conexion con Base de Datos '$dbName'..." -ForegroundColor Cyan

$mysqlExe = Get-Command mysql -ErrorAction SilentlyContinue
if (-not $mysqlExe) {
    if (Test-Path "C:\Program Files\MariaDB 13.0\bin\mysql.exe") {
        $mysqlPath = "C:\Program Files\MariaDB 13.0\bin\mysql.exe"
    } elseif (Test-Path "C:\xampp\mysql\bin\mysql.exe") {
        $mysqlPath = "C:\xampp\mysql\bin\mysql.exe"
    } else {
        $mysqlPath = $null
    }
} else {
    $mysqlPath = $mysqlExe.Source
}

if ($mysqlPath) {
    Write-Host "[OK] mysql.exe detectado en: $mysqlPath" -ForegroundColor Green
    $output = & $mysqlPath -u $dbUser -e "USE $dbName; SHOW TABLES;" 2>&1
    if ($LASTEXITCODE -eq 0) {
        Write-Host "[CONECTADO] Tablas encontradas en '$dbName':" -ForegroundColor Green
        $output | ForEach-Object { Write-Host "  - $_" -ForegroundColor White }
    } else {
        Write-Host "[ERROR] No se pudo conectar a la base de datos '$dbName':" -ForegroundColor Red
        Write-Host $output -ForegroundColor Red
        Write-Host "Asegurate de que el servicio de MariaDB / MySQL este iniciado." -ForegroundColor Yellow
    }
} else {
    Write-Host "[AVISO] No se encontro mysql.exe en PATH ni en rutas estandar." -ForegroundColor Yellow
    Write-Host "Intentando comprobacion mediante PHP..." -ForegroundColor Cyan
    $phpCheck = & php -r "try { \$p = new PDO('mysql:host=127.0.0.1;dbname=wolfteam', 'root', ''); echo '[OK] Conectado exitosamente via PDO'; } catch (Exception \$e) { echo '[FALLO] ' . \$e->getMessage(); }" 2>&1
    Write-Host $phpCheck
}
