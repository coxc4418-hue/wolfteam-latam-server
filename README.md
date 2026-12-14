# WolfTeam Latam — Servidor Completo, Backend PHP, Panel Admin, Bot de Discord y Web

Repositorio maestro con el código fuente y configuración de infraestructura del servidor privado **WolfTeam Latam**.

> **Nota de seguridad:** Las credenciales de producción (contraseñas de MySQL y token de Discord) fueron reemplazadas por variables de entorno y plantillas (`config.ini.example`, `.env.example`). Los binarios pesados del cliente/instalador (>100 MB) se distribuyen vía Releases en [`wolfteam-latam-client`](https://github.com/coxc4418-hue/wolfteam-latam-client).

## Estructura del Repositorio

```text
├── server/               # Servidor del juego en Java (Login, Broker, GameServer, Handlers, cajas.tsv, server.properties)
├── backend-php/          # Backend PHP en producción (/var/www/html)
│   ├── admin/            # Panel de Administración Web (usuarios, inventario, catálogo, diseños, reglas)
│   ├── api/              # Endpoints de registro y login para el Launcher (register.php, login.php)
│   ├── wolfteam/         # API interna consumida por el servidor Java (users.php, prides.php, channels.php, wcshop.php)
│   └── launcher/         # Recursos, noticias, enlaces y tienda del launcher
├── discord-bot/          # WolfBot (Python) — Bot oficial de Discord con estadísticas y gráficas
├── web/                  # Sitio web oficial (React + Vite + Firebase Hosting: wolfteam-latam.web.app)
├── launcher-installer/   # Launcher PowerShell (WolfTeamLauncher.ps1) y script Inno Setup (WolfTeamLatam.iss)
├── database/             # Esquema SQL de producción (wolfteam_schema_prod.sql), migraciones y scripts de importación
├── infra/                # Servicios systemd (wolfteam.service, wolfbot.service), Apache vhost y scripts de operación
└── docs/                 # Documentación técnica, análisis de red y puertos
```

## Compilación y Ejecución Rápida (Linux / Ubuntu)

### 1. Base de datos (MySQL / MariaDB)
```bash
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS wolfteam CHARACTER SET utf8mb4;"
mysql -u root -p wolfteam < database/wolfteam_schema_prod.sql
```

### 2. Backend PHP + Panel Admin
Copiar `backend-php/*` a `/var/www/html/`, configurar `backend-php/admin/config.ini` a partir de `config.ini.example` y exportar la variable `WT_DB_PASS` (o configurar Apache/PHP).

### 3. Compilar y ejecutar el Servidor Java
```bash
cd server
chmod +x compile.sh
./compile.sh
java -Xms128m -Xmx512m -cp bin:. wtserver.WTServer
```
Revisar `server/server.properties` para ajustar `server.public_ip` y `api.url`.

### 4. Bot de Discord (`wolfbot`)
```bash
cd discord-bot
cp .env.example .env   # completar DISCORD_TOKEN
python3 -m venv venv
./venv/bin/pip install -r requirements.txt
./venv/bin/python -u bot.py
```

### 5. Web Oficial (`web/`)
```bash
cd web
npm install
npm run build
```
