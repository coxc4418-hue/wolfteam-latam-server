# Project Status: WolfTeam Private Platform (2009-2010 Clásico)

**Última actualización:** 03 de Octubre de 2026

---

## [OK]
- **Código Fuente del Servidor Java Identificado y Descomprimido:**
  - LoginServer (puerto TCP 8444 para CCommEngine).
  - BrokerServer (puerto TCP 40706).
  - GameServer (puerto TCP 40707 y sockets UDP de partida 40707, 40708, 40709).
  - Criptografía de red: `BrokerCrypto.java` y `LTMatchCrypto.java`.
  - Conexión a Base de Datos relacional implementada mediante API en `Users.java` y `DatabaseConnection.java`.
- **API Web de Autenticación y Base de Datos (PHP):**
  - `htdocs/api/login.php` (autenticación segura de cliente con token de sesión hex).
  - `htdocs/wolfteam/users.php` (login, compra atómica en transacción, inventario, carga de loadout azul/rojo, equipamiento y slots de poder).
  - `htdocs/wolfteam/channels.php` (lista dinámica de canales de juego).
- **Esquema de Base de Datos y Migraciones Verificadas:**
  - `wolfteam_db.sql` con esquema relacional para cuentas (`users`), inventario (`inventory`), equipamiento (`equipment`), slots de selección (`char_slots`), loadout persistente (`character_loadout`), slots de poder (`power_slots`) y extensiones de armas (`weapon_slot_extensions`).
  - Migraciones `001_` a `010_` validadas para slots 8 (Azul) y 10 (Rojo).
- **Cliente de Referencia Completo (2009-2010):**
  - Descomprimido en `01_REFERENCE_CLIENT/WolfTeamClient/`.
  - Contiene binarios originales (`Wolfteam.bin`, `ServerDir.dll`, `server.dll`, `sound.xfs`, `wolf.xfs`, `sl.dat`).
  - Catálogo verificado de ítems originales (más de 9,000 líneas con códigos oficiales de armas, personajes, lobos y potenciadores).
- **Arquitectura de Launcher Autónomo:**
  - Modo normal verificado (`Wolfteam.bin <user> <token> 1 0`), evitando el flag `_!!DEBUG!!_` que anulaba la renderización de la lista de servidores.

---

## [INCOMPATIBLE]
- **Hardcoding de IP Hamachi previa en código:**
  - `ServerConfig.java` tenía fijada una dirección IP estática previa de Hamachi (`25.41.207.152`). Se desacopla para admitir configuración dinámica vía `server.properties` o detección automática de IP pública del VPS, eliminando por completo cualquier necesidad de Hamachi/Radmin.
- **Formato de contraseñas de cuentas de juego:**
  - El cliente clásico envía un hash cifrado propio en la conexión directa TCP del juego, mientras que el launcher autentica contra la API web HTTP. Se mantiene la separación segura entre el hash web y la verificación de sesión del broker.

---

## [BLOQUEADO]
- **Ninguno a nivel de código o dependencias.**
  - Todos los archivos fuente, binarios del cliente, esquemas de base de datos y catálogos de ítems están presentes localmente en el workspace.

---

## [NEXT]
1. Configurar `ServerConfig.java` para lectura dinámica de configuración (`server.properties`).
2. Compilar el servidor Java y empaquetar binarios limpios listos para ejecución en Windows y Linux.
3. Crear el Panel Administrativo web completo en `06_ADMIN_PANEL/` con roles (SUPERADMIN, ADMIN, MODERATOR), gestión completa de cuentas, personajes, inventario con catálogo real de IDs, armas, wolves, mochilas, GP, Cash, auditoría inmutable y monitor de servidor.
4. Generar el script y configuración del Launcher en `10_PRODUCTION/CLIENT/`.
5. Crear scripts de control unificados (`START_ALL`, `STOP_ALL`, `RESTART_ALL`, `STATUS`, `BACKUP`, `RESTORE`, `CHECK_PORTS`, `CHECK_DATABASE`) tanto en `.bat/.ps1` como en `.sh` para VPS Linux.
6. Empaquetar el ZIP final optimizado y documentar la guía paso a paso de despliegue en VPS para el usuario.
