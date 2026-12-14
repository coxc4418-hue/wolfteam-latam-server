# Check status of WolfTeam services
Write-Host "Estado de la Plataforma WolfTeam 2009-2010:" -ForegroundColor Cyan
Write-Host "=========================================="

$checkPort = {
    param($port, $name)
    $c = Get-NetTCPConnection -LocalPort $port -ErrorAction SilentlyContinue
    if ($c) {
        Write-Host "  [ONLINE]  $name (Puerto $port)" -ForegroundColor Green
    } else {
        Write-Host "  [OFFLINE] $name (Puerto $port)" -ForegroundColor Red
    }
}

& $checkPort 80 "Web API / Login"
& $checkPort 8080 "Admin Panel Web"
& $checkPort 8444 "Login Server (CCommEngine)"
& $checkPort 40706 "Broker Server (Lobby/Mundo)"
& $checkPort 40707 "Game Server"
& $checkPort 3306 "Base de Datos MariaDB / MySQL"

Write-Host "=========================================="
