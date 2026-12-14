# Stop all WolfTeam processes
Write-Host "Deteniendo plataforma WolfTeam 2009-2010..." -ForegroundColor Cyan

# Stop Java WTServer
Get-Process -Name "java" -ErrorAction SilentlyContinue | Where-Object { $_.CommandLine -like "*wtserver.WTServer*" -or $_.Path -like "*jdk*" } | ForEach-Object {
    Write-Host "Cerrando proceso Java Servidor [PID $($_.Id)]..." -ForegroundColor Yellow
    Stop-Process -Id $_.Id -Force
}

# Stop PHP standalone servers
Get-Process -Name "php" -ErrorAction SilentlyContinue | Where-Object { $_.CommandLine -like "*-S 0.0.0.0:80*" -or $_.CommandLine -like "*-S 0.0.0.0:8080*" } | ForEach-Object {
    Write-Host "Cerrando servidor PHP [PID $($_.Id)]..." -ForegroundColor Yellow
    Stop-Process -Id $_.Id -Force
}

Write-Host "[LISTO] Servicios detenidos." -ForegroundColor Green
