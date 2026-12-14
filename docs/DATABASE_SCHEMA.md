# WolfTeam 2009-2010 Database Schema Specification

Este documento detalla el esquema real y verificado de la base de datos `wolfteam` para la generación clásica 2009-2010, analizado a partir del código del servidor Java, scripts PHP de soporte (`users.php`), migraciones `001_` a `010_` y volcados reales.

---

## 1. Tabla: `users`
- **Propósito:** Almacena las cuentas de jugador, credenciales, balance económico (Gold, GP, Cash, WC), estadísticas de combate (kills, deaths) y marcas de tiempo de sesión.
- **Campos Importantes:**
  - `id` (INT, PK, AUTO_INCREMENT): Identificador único numérico del jugador.
  - `username` (VARCHAR(32), UNIQUE, NOT NULL): Nombre de usuario para login.
  - `password` (VARCHAR(64), NOT NULL): Hash o credencial de acceso del usuario.
  - `callsign` (VARCHAR(32), NOT NULL): Nickname/apodo visible dentro del juego (personaje).
  - `level` (INT, DEFAULT 1): Nivel de rango del jugador (1 a 99).
  - `gp` (INT, DEFAULT 0): Puntos de experiencia / Game Points.
  - `gold` (INT, DEFAULT 0): Moneda del juego ganada en partidas (Oro).
  - `wc` (INT, DEFAULT 0): Wolf Coins / Moneda de eventos.
  - `cash` (INT, DEFAULT 0): Moneda premium (Aeria Points / Softnyx Cash).
  - `kill` (INT, DEFAULT 0): Total de bajas acumuladas.
  - `death` (INT, DEFAULT 0): Total de muertes acumuladas.
  - `status` (TINYINT, DEFAULT 1): Estado de la cuenta (1=Activa, 0=Bloqueada/Baneada, 2=Desactivada).
  - `created_at` (DATETIME, DEFAULT CURRENT_TIMESTAMP): Fecha de registro de la cuenta.
  - `last_login` (DATETIME): Última fecha y hora en que el jugador inició sesión.
  - `last_ip` (VARCHAR(45)): Dirección IP del último inicio de sesión.
- **Relaciones:**
  - `inventory.user_id` -> `users.id` (ON DELETE CASCADE)
  - `equipment.user_id` -> `users.id` (ON DELETE CASCADE)
  - `char_slots.user_id` -> `users.id` (ON DELETE CASCADE)
  - `character_loadout.user_id` -> `users.id` (ON DELETE CASCADE)
  - `power_slots.user_id` -> `users.id` (ON DELETE CASCADE)
  - `weapon_slot_extensions.user_id` -> `users.id` (ON DELETE CASCADE)
  - `kill_log.killer_id` -> `users.id` (ON DELETE CASCADE)
  - `kill_log.victim_id` -> `users.id` (ON DELETE CASCADE)
- **Riesgos:**
  - Modificar manualmente `id` rompe todas las relaciones foráneas.
  - Overflow de GP/Gold/Cash si se ingresan valores superiores a 2,147,483,647 (INT con signo). Los límites seguros son 999,999,999.
  - El servidor en 0x1404 espera números positivos.

---

## 2. Tabla: `inventory`
- **Propósito:** Almacena los ítems adquiridos por el jugador (armas, personajes, mochilas, consumibles, potenciadores).
- **Campos Importantes:**
  - `id` (INT, PK, AUTO_INCREMENT): Identificador único de fila en inventario.
  - `user_id` (INT, FK NOT NULL): Propietario del ítem.
  - `item_id` (INT NOT NULL): Código real del ítem según el catálogo oficial del juego (ej. 1001=EM-92 FS, 2001=Basic Knife, 30005=Duane Eddy).
  - `type` (INT DEFAULT 0): Clasificación técnica del ítem (0 = arma/accesorio/consumible, 1 = personaje).
  - `upgrade` (INT DEFAULT 0): Nivel de mejora del arma/ítem.
  - `quantity` (INT DEFAULT 1): Cantidad en caso de consumibles o ítems acumulables (Lucky Box, etc.).
  - `expiry` (VARCHAR(32) DEFAULT 'permanent'): Tiempo de validez. Formato `'permanent'` para ítems sin vencimiento, o marca temporal `YYYYMMDDHHmmss` (ej. `'20991231235959'`).
- **Relaciones:**
  - Clave foránea con `users(id)` ON DELETE CASCADE.
- **Riesgos:**
  - Los ítems de slots de poder (10050 a 10059) y extensiones de armas (10061 a 10064) son manejados por tablas dedicadas (`power_slots` y `weapon_slot_extensions`); duplicar registros con IDs idénticos sin control de proyección produce inconsistencia en los estados de compra del cliente.

---

## 3. Tabla: `equipment`
- **Propósito:** Mapea el equipamiento activo de armas y accesorios por slots del jugador.
- **Campos Importantes:**
  - `id` (INT, PK, AUTO_INCREMENT): Identificador único de equipamiento.
  - `user_id` (INT, FK NOT NULL): ID del usuario.
  - `slot` (INT NOT NULL): Índice del slot (0 a 33).
    - `0` = Arma principal (Primary Weapon)
    - `2` = Arma secundaria (Pistol)
    - `4` = Cuchillo (Melee / Knife)
    - `5` = Granada 1 (Grenade 1)
    - `3` = Granada 2 (Grenade 2)
    - `24` a `33` = Slots de poder / Power items
  - `item_id` (INT NOT NULL DEFAULT 0): Identificador del ítem equipado.
- **Relaciones:**
  - Clave única `(user_id, slot)` para evitar slots duplicados.
- **Riesgos:**
  - Equipar ítems que el usuario no posee en `inventory` puede provocar cierres de cliente (crash en lectura de texturas/modelos).

---

## 4. Tabla: `char_slots`
- **Propósito:** Mapea los personajes asignados a los slots de selección del cliente en el protocolo `0x1438`.
- **Campos Importantes:**
  - `id` (INT, PK, AUTO_INCREMENT).
  - `user_id` (INT, FK NOT NULL).
  - `slot` (INT NOT NULL): Slot de equipo (Slot 8 = Azul / Blue Team, Slot 10 = Rojo / Red Team).
  - `char_id` (INT NOT NULL DEFAULT 0): ID de ítem del personaje (ej. 30005, 30006, 30048, 30071).
- **Relaciones:**
  - Clave única `(user_id, slot)`.
- **Riesgos:**
  - El slot 9 es un registro de agregación en la trama de red (`wire aggregate`) y **nunca** debe persistirse en la base de datos (eliminado expresamente en migración `010`).
  - Asignar un personaje de facción incorrecta al slot azul o rojo genera error de HP 0 o modelo corrupto.

---

## 5. Tabla: `character_loadout`
- **Propósito:** Mantiene la selección persistente y autoritativa de los dos personajes activos (Rojo y Azul) para el spawn y la sala de espera.
- **Campos Importantes:**
  - `user_id` (INT, PK): ID del jugador.
  - `red_char_id` (INT NOT NULL): ID del personaje del equipo rojo (ej. William Kroll 30006).
  - `blue_char_id` (INT NOT NULL): ID del personaje del equipo azul (ej. Duane Eddy 30005).
  - `red_slot` (TINYINT UNSIGNED NOT NULL DEFAULT 0): Índice legado transicional.
  - `blue_slot` (TINYINT UNSIGNED NOT NULL DEFAULT 0): Índice legado transicional.
  - `updated_at` (DATETIME): Última actualización de la configuración.
- **Relaciones:**
  - `user_id` referencia a `users(id)` ON DELETE CASCADE.
- **Riesgos:**
  - El cliente espera IDs de ítems reales descubiertos en el catálogo de personajes. Valores arbitrarios o `0` causan fallo al ingresar a la partida.

---

## 6. Tabla: `power_slots`
- **Propósito:** Registra los slots de poder desbloqueados permanentemente para la cuenta (slots 1 al 10).
- **Campos Importantes:**
  - `user_id` (INT NOT NULL): ID del usuario.
  - `slot` (TINYINT UNSIGNED NOT NULL): Índice del slot de poder (1 a 10).
  - `unlocked_at` (DATETIME): Fecha de desbloqueo.
- **Relaciones:**
  - PK compuesta `(user_id, slot)`.
  - FK a `users(id)`.
- **Riesgos:**
  - No debe comprarse dos veces el mismo slot. La activación se refleja en `inventory` con el rango 10050..10059 como proyección de UI.

---

## 7. Tabla: `weapon_slot_extensions`
- **Propósito:** Registra las 4 extensiones de slots de armas principales desbloqueadas (sets 0 al 3: 10061=Standard, 10062=WP1, 10063=WP2, 10064=WP3).
- **Campos Importantes:**
  - `user_id` (INT NOT NULL).
  - `set_index` (TINYINT UNSIGNED NOT NULL, 0 a 3).
  - `unlocked_at` (DATETIME).
- **Relaciones:**
  - PK compuesta `(user_id, set_index)`.
  - FK a `users(id)`.
- **Riesgos:**
  - Índices superiores a 3 no están soportados por la interfaz de WolfTeam 2009-2010.

---

## 8. Tabla: `kill_log`
- **Propósito:** Registro histórico y auditoría de bajas y muertes en combates dentro de salas de juego.
- **Campos Importantes:**
  - `id` (INT, PK, AUTO_INCREMENT).
  - `killer_id` (INT NOT NULL): ID del atacante.
  - `victim_id` (INT NOT NULL): ID de la víctima.
  - `timestamp` (DATETIME DEFAULT CURRENT_TIMESTAMP).
- **Relaciones:**
  - FK a `users(id)` para ambos participantes.
- **Riesgos:**
  - En muertes por bots AI, el `killer_id` puede ser `0` (sistema sintético). El servidor debe manejar IDs 0 sin violar la clave foránea.

---

## 9. Tabla: `channels`
- **Propósito:** Define los servidores y canales disponibles en la lista de mundos/canales (World/Channel List) del broker.
- **Campos Importantes:**
  - `id` (INT, PK, AUTO_INCREMENT).
  - `name` (VARCHAR(64) NOT NULL): Nombre visible del canal en el lobby.
  - `port` (INT DEFAULT 40708): Puerto TCP/UDP al que el cliente debe conectarse al seleccionar el canal.
  - `is_open` (TINYINT(1) DEFAULT 1): Canal abierto (1) o cerrado (0).
  - `enabled` (TINYINT(1) DEFAULT 1): Canal activo en la lista.
  - `f1` a `f4` (INT): Metadatos de estadísticas del canal (f2=capacidad máxima, f4=nivel mínimo/máximo permitido).
- **Relaciones:**
  - No tiene claves foráneas hacia `users`.
- **Riesgos:**
  - Configurar un puerto que no coincida con el `GameServer` en ejecución impedirá a los jugadores entrar al canal tras seleccionarlo en la lista.

---

## 10. Tabla: `admin_users` (Módulo Administrativo)
- **Propósito:** Gestión de cuentas administrativas independientes con control de acceso basado en roles (RBAC).
- **Campos Importantes:**
  - `id` (INT, PK, AUTO_INCREMENT).
  - `username` (VARCHAR(64) UNIQUE NOT NULL): Usuario administrativo.
  - `password_hash` (VARCHAR(255) NOT NULL): Contraseña hasheada (Argon2 / Bcrypt / SHA-256 salted).
  - `role` (ENUM('SUPERADMIN', 'ADMIN', 'MODERATOR') NOT NULL): Rol de privilegios.
  - `full_name` (VARCHAR(128)): Nombre del operador.
  - `is_active` (TINYINT(1) DEFAULT 1): Estado de la cuenta administrativa.
  - `created_at` (DATETIME DEFAULT CURRENT_TIMESTAMP).
  - `last_login` (DATETIME): Último acceso al panel.
- **Riesgos:**
  - Solo el rol `SUPERADMIN` puede crear o eliminar otros administradores y ver logs de auditoría sin restricciones.

---

## 11. Tabla: `admin_audit_logs` (Módulo de Auditoría)
- **Propósito:** Registro inmutable de cada acción administrativa ejecutada desde el panel web.
- **Campos Importantes:**
  - `id` (INT, PK, AUTO_INCREMENT).
  - `admin_id` (INT NOT NULL): ID del administrador que ejecutó la acción.
  - `admin_username` (VARCHAR(64) NOT NULL): Nombre del administrador.
  - `action` (VARCHAR(64) NOT NULL): Acción (ej. GIVE_GP, SET_CASH, GIVE_ITEM, BAN_ACCOUNT, EDIT_CHARACTER).
  - `target_account` (VARCHAR(64) NOT NULL): Cuenta o personaje afectado.
  - `target_id` (INT): ID numérico del objetivo.
  - `old_value` (TEXT): Valor anterior (JSON o texto).
  - `new_value` (TEXT): Valor nuevo asignado.
  - `reason` (TEXT NOT NULL): Motivo obligatorio ingresado por el administrador.
  - `ip_address` (VARCHAR(45)): Dirección IP del operador.
  - `created_at` (DATETIME DEFAULT CURRENT_TIMESTAMP).
- **Riesgos:**
  - La interfaz gráfica no debe proveer botones de edición ni eliminación sobre esta tabla para asegurar integridad forense.

---

## 12. Tabla: `clans` y `clan_members` (Soporte Prides/Clanes)
- **Propósito:** Gestión de clanes y sus integrantes si la base de datos y el protocolo lo activan.
- **Campos Importantes:**
  - `clans`: `id`, `name`, `leader_id`, `level`, `exp`, `win`, `lose`, `created_at`.
  - `clan_members`: `clan_id`, `user_id`, `rank` (1=Master, 2=Officer, 3=Member), `joined_at`.
- **Riesgos:**
  - Verificar que el `leader_id` pertenezca al clan antes de cualquier cambio.
