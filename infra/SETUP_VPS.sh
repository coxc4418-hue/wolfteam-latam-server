#!/usr/bin/env bash
# ============================================================
# WolfTeam 2009-2010 - Instalador Automático de VPS
# ============================================================

set -e

echo "============================================================"
echo " Instalador Autónomo WolfTeam Classic 2009-2010 (VPS)"
echo "============================================================"

# 1. Detección automática del sistema
echo "[1/6] Detectando recursos del VPS..."
OS=$(uname -s -r -m)
CPU=$(lscpu 2>/dev/null | grep 'Model name' | cut -d: -f2 | xargs || echo 'Generico')
RAM=$(free -h 2>/dev/null | awk '/Mem:/ {print $2}' || echo 'N/A')
DISK=$(df -h / | awk 'NR==2 {print $2}' || echo 'N/A')
PUBLIC_IP=$(curl -s https://ifconfig.me 2>/dev/null || curl -s https://api.ipify.org 2>/dev/null || echo '127.0.0.1')

echo "  -> OS:        $OS"
echo "  -> CPU:       $CPU"
echo "  -> RAM Total: $RAM"
echo "  -> Disco:     $DISK"
echo "  -> IP Publica: $PUBLIC_IP"

# 2. Instalar solo dependencias estrictamente necesarias
echo "[2/6] Instalando dependencias necesarias (Java, PHP, MariaDB, UFW)..."
if command -v apt-get >/dev/null 2>&1; then
    sudo apt-get update -y
    sudo apt-get install -y default-jdk php php-mysql php-cli mariadb-server ufw curl net-tools
elif command -v yum >/dev/null 2>&1; then
    sudo yum install -y java-latest-openjdk-devel php php-mysqlnd mariadb-server firewalld curl net-tools
fi

# 3. Iniciar MariaDB y asegurar que NO esté expuesta públicamente
echo "[3/6] Configurando Base de Datos segura..."
sudo systemctl enable mariadb || true
sudo systemctl start mariadb || true

# Importar base de datos maestra
if [ -f "02_SERVER/wolfteam_full_database.sql" ]; then
    echo "  -> Importando esquema maestro wolfteam_full_database.sql..."
    sudo mysql < 02_SERVER/wolfteam_full_database.sql
    echo "  -> Base de datos importada con exito."
fi

# 4. Configurar server.properties con la IP pública del VPS
echo "[4/6] Configurando endpoint de red..."
cat <<EOF > 02_SERVER/WTServer/server.properties
# Configuracion generada automaticamente para VPS
server.public_ip=$PUBLIC_IP
server.login_port=8444
server.broker_port=40706
server.game_port=40707
api.url=http://127.0.0.1/wolfteam/
EOF

# 5. Compilar núcleo Java
echo "[5/6] Compilando servidor Java..."
bash 02_SERVER/WTServer/compile.sh

# 6. Configurar Firewall (Permitir solo puertos estrictos, MySQL CERRADO)
echo "[6/6] Configurando Firewall (UFW)..."
if command -v ufw >/dev/null 2>&1; then
    sudo ufw allow 22/tcp comment 'SSH' || true
    sudo ufw allow 80/tcp comment 'WolfTeam Web Login API' || true
    sudo ufw allow 8080/tcp comment 'WolfTeam Admin Panel' || true
    sudo ufw allow 8444/tcp comment 'WolfTeam Login CComm' || true
    sudo ufw allow 40706/tcp comment 'WolfTeam Broker Server' || true
    sudo ufw allow 40707/tcp comment 'WolfTeam Game Server TCP' || true
    sudo ufw allow 40707:40709/udp comment 'WolfTeam Match UDP Gameplay' || true
    # MySQL 3306 NO se abre hacia afuera
    sudo ufw deny 3306/tcp comment 'Deny Remote MySQL' || true
    echo "y" | sudo ufw enable || true
    echo "  -> Firewall configurado y activo."
fi

# Permisos ejecutables a todos los scripts
chmod +x *.sh 02_SERVER/WTServer/*.sh 06_ADMIN_PANEL/*.sh 08_BACKUPS/*.sh || true

echo ""
echo "============================================================"
echo " [INSTALACION COMPLETA EN VPS]"
echo "============================================================"
echo " Para iniciar todos los servicios ejecute:"
echo "   ./START_ALL.sh"
echo ""
echo " Para supervisar el estado:"
echo "   ./STATUS.sh"
echo ""
echo " Panel Administrativo Web:"
echo "   http://$PUBLIC_IP:8080"
echo "   Usuario: superadmin   Clave: SuperAdmin2026!"
echo "============================================================"
