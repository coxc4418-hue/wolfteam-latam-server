#!/usr/bin/env bash
# ============================================================
# WolfTeam 2009-2010 - Estado de Servicios (Linux VPS)
# ============================================================

echo "============================================================"
echo " Estado de la Plataforma WolfTeam 2009-2010"
echo "============================================================"

# Hardware & OS Info
echo "--- Informacion del Sistema VPS ---"
echo "OS:     $(uname -s -r -m)"
echo "CPU:    $(lscpu 2>/dev/null | grep 'Model name' | cut -d: -f2 | xargs || echo 'N/A')"
echo "RAM:    $(free -h 2>/dev/null | awk '/Mem:/ {print $3 "/" $2}' || echo 'N/A')"
echo "Disco:  $(df -h / | awk 'NR==2 {print $3 "/" $2 " (" $5 ")"}' || echo 'N/A')"
echo "IP Ext: $(curl -s https://ifconfig.me 2>/dev/null || echo '127.0.0.1')"
echo "-----------------------------------"

check_port() {
    local port=$1
    local name=$2
    if nc -z 127.0.0.1 "$port" 2>/dev/null || ss -tuln | grep -q ":$port "; then
        echo -e "  \e[32m[ONLINE]\e[0m  $name (Puerto $port)"
    else
        echo -e "  \e[31m[OFFLINE]\e[0m $name (Puerto $port)"
    fi
}

check_port 80 "Web API / Login"
check_port 8080 "Admin Panel Web"
check_port 8444 "Login Server (CCommEngine)"
check_port 40706 "Broker Server"
check_port 40707 "Game Server"
check_port 3306 "MySQL / MariaDB"

echo "============================================================"
