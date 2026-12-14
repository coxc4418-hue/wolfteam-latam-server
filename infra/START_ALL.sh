#!/usr/bin/env bash
# ============================================================
# WolfTeam 2009-2010 - Iniciar Plataforma (Linux VPS)
# ============================================================

DIR="$(cd "$(dirname "$0")" && pwd)"
echo "Iniciando Plataforma WolfTeam 2009-2010 en Linux VPS..."

# 1. Start PHP Web API on Port 80
echo "1. Levantando API Web y Servicio de Login (Puerto 80)..."
nohup php -S 0.0.0.0:80 -t "${DIR}/02_SERVER/htdocs" > "${DIR}/02_SERVER/web_api.log" 2>&1 &
echo $! > "${DIR}/.web_api.pid"

# 2. Start Admin Panel on Port 8080
echo "2. Levantando Panel Administrativo Web (Puerto 8080)..."
nohup php -S 0.0.0.0:8080 -t "${DIR}/06_ADMIN_PANEL" > "${DIR}/06_ADMIN_PANEL/panel.log" 2>&1 &
echo $! > "${DIR}/.panel.pid"

# 3. Start WTServer Java Core
echo "3. Levantando Nucleo Servidor Java..."
cd "${DIR}/02_SERVER/WTServer"
nohup java -cp bin wtserver.WTServer > "${DIR}/02_SERVER/wtserver.log" 2>&1 &
echo $! > "${DIR}/.wtserver.pid"
cd "${DIR}"

sleep 2
echo "[EXITO] Servicios iniciados en segundo plano."
echo "  - Web API / Login:      http://<IP_VPS>:80"
echo "  - Panel Administrativo:  http://<IP_VPS>:8080"
echo "  - Broker / Lobby:        TCP 40706"
echo "  - Game Server:           TCP 40707 / UDP 40707-40709"
echo "Ejecute ./STATUS.sh para monitorear."
