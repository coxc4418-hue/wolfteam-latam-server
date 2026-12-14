#!/usr/bin/env bash
DB_NAME="${WT_DB_NAME:-wolfteam}"
DB_USER="${WT_DB_USER:-root}"

echo "Comprobando conexion con base de datos '${DB_NAME}'..."
if mysql -u "${DB_USER}" -e "USE ${DB_NAME}; SHOW TABLES;" 2>/dev/null; then
    echo -e "\e[32m[OK] Conexion exitosa. Tablas disponibles.\e[0m"
else
    echo -e "\e[31m[ERROR] No se pudo conectar a la base de datos '${DB_NAME}'.\e[0m"
    echo "Ejecute: sudo mysql < 02_SERVER/wolfteam_full_database.sql"
fi
