#!/usr/bin/env bash
echo "==================================================="
echo "Compilando Servidor WolfTeam 2009-2010 (Linux)..."
echo "==================================================="
cd "$(dirname "$0")"
mkdir -p bin

find . -name "*.java" > sources.txt
javac -d bin -sourcepath . -encoding utf8 @sources.txt

if [ $? -eq 0 ]; then
    echo "[EXITO] Servidor compilado correctamente en bin/"
else
    echo "[ERROR] Fallo la compilacion. Verifique OpenJDK 8 o superior."
    exit 1
fi
