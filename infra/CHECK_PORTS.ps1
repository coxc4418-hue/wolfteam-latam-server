# WolfTeam Ports Checker
$ports = @(
    @{ Proto="TCP"; Port=8444;  Desc="Login Server (CCommEngine)" },
    @{ Proto="TCP"; Port=40706; Desc="Broker Server (Lobby/Channels)" },
    @{ Proto="TCP"; Port=40707; Desc="Game Server (Matches)" },
    @{ Proto="TCP"; Port=80;    Desc="Web API / Launcher Login (HTTP)" },
    @{ Proto="TCP"; Port=8080;  Desc="Admin Panel Web (HTTP)" },
    @{ Proto="TCP"; Port=3306;  Desc="MariaDB / MySQL Database" },
    @{ Proto="UDP"; Port=40707; Desc="Game Match UDP Socket 1" },
    @{ Proto="UDP"; Port=40708; Desc="Game Match UDP Socket 2" },
    @{ Proto="UDP"; Port=40709; Desc="Game Match UDP Socket 3" }
)

Write-Host "Verificando disponibilidad y estado de puertos de WolfTeam..." -ForegroundColor Cyan
Write-Host "------------------------------------------------------------"

foreach ($p in $ports) {
    $port = $p.Port
    $desc = $p.Desc
    $proto = $p.Proto

    if ($proto -eq "TCP") {
        $tcpConn = Get-NetTCPConnection -LocalPort $port -ErrorAction SilentlyContinue
        if ($tcpConn) {
            $state = $tcpConn.State[0]
            $procId = $tcpConn.OwningProcess[0]
            $procName = (Get-Process -Id $procId -ErrorAction SilentlyContinue).ProcessName
            Write-Host "[OCUPADO] TCP $port -> $desc (Proceso: $procName [$procId] Estado: $state)" -ForegroundColor Yellow
        } else {
            Write-Host "[LIBRE]   TCP $port -> $desc" -ForegroundColor Green
        }
    } else {
        $udpConn = Get-NetUDPEndpoint -LocalPort $port -ErrorAction SilentlyContinue
        if ($udpConn) {
            $procId = $udpConn.OwningProcess[0]
            $procName = (Get-Process -Id $procId -ErrorAction SilentlyContinue).ProcessName
            Write-Host "[OCUPADO] UDP $port -> $desc (Proceso: $procName [$procId])" -ForegroundColor Yellow
        } else {
            Write-Host "[LIBRE]   UDP $port -> $desc" -ForegroundColor Green
        }
    }
}
Write-Host "------------------------------------------------------------"
