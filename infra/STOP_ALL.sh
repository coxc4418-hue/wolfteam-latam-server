#!/usr/bin/env bash
# ============================================================
# WolfTeam 2009-2010 - Detener Plataforma (Linux VPS)
# ============================================================

DIR="$(cd "$(dirname "$0")" && pwd)"
echo "Deteniendo servicios de WolfTeam..."

if [ -f "${DIR}/.wtserver.pid" ]; then
    kill -9 $(cat "${DIR}/.wtserver.pid") 2>/dev/null
    rm -f "${DIR}/.wtserver.pid"
fi

if [ -f "${DIR}/.web_api.pid" ]; then
    kill -9 $(cat "${DIR}/.web_api.pid") 2>/dev/null
    rm -f "${DIR}/.web_api.pid"
fi

if [ -f "${DIR}/.panel.pid" ]; then
    kill -9 $(cat "${DIR}/.panel.pid") 2>/dev/null
    rm -f "${DIR}/.panel.pid"
fi

pkill -f "wtserver.WTServer" 2>/dev/null
pkill -f "php -S 0.0.0.0:80" 2>/dev/null
pkill -f "php -S 0.0.0.0:8080" 2>/dev/null

echo "[LISTO] Todos los servicios han sido detenidos."
