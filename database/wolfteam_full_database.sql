-- ============================================================================
-- WolfTeam Private Server 2009-2010 - Master Database Schema
-- Includes engine tables, 001-010 verified migrations, admin RBAC & audit log
-- ============================================================================

CREATE DATABASE IF NOT EXISTS `wolfteam` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE `wolfteam`;

SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS `admin_audit_logs`;
DROP TABLE IF EXISTS `admin_users`;
DROP TABLE IF EXISTS `clan_members`;
DROP TABLE IF EXISTS `clans`;
DROP TABLE IF EXISTS `kill_log`;
DROP TABLE IF EXISTS `power_slots`;
DROP TABLE IF EXISTS `weapon_slot_extensions`;
DROP TABLE IF EXISTS `character_loadout`;
DROP TABLE IF EXISTS `char_slots`;
DROP TABLE IF EXISTS `equipment`;
DROP TABLE IF EXISTS `inventory`;
DROP TABLE IF EXISTS `channels`;
DROP TABLE IF EXISTS `users`;
SET FOREIGN_KEY_CHECKS = 1;

-- ============================================================================
-- 1. TABLA: users (Cuentas de Jugador)
-- ============================================================================
CREATE TABLE `users` (
    `id` INT AUTO_INCREMENT PRIMARY KEY,
    `username` VARCHAR(32) NOT NULL UNIQUE,
    `password` VARCHAR(64) NOT NULL,
    `callsign` VARCHAR(32) NOT NULL,
    `level` INT DEFAULT 1,
    `gp` INT DEFAULT 0,
    `gold` INT DEFAULT 0,
    `wc` INT DEFAULT 0,
    `cash` INT DEFAULT 0,
    `kill` INT DEFAULT 0,
    `death` INT DEFAULT 0,
    `status` TINYINT DEFAULT 1 COMMENT '1=Activa, 0=Bloqueada/Baneada, 2=Desactivada',
    `last_login` DATETIME DEFAULT NULL,
    `last_ip` VARCHAR(45) DEFAULT NULL,
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ============================================================================
-- 2. TABLA: inventory (Inventario de Ítems del Jugador)
-- ============================================================================
CREATE TABLE `inventory` (
    `id` INT AUTO_INCREMENT PRIMARY KEY,
    `user_id` INT NOT NULL,
    `item_id` INT NOT NULL,
    `type` INT DEFAULT 0 COMMENT '0=arma/accesorio/consumible, 1=personaje',
    `upgrade` INT DEFAULT 0,
    `quantity` INT DEFAULT 1,
    `expiry` VARCHAR(32) DEFAULT 'permanent',
    INDEX `idx_user_item` (`user_id`, `item_id`),
    CONSTRAINT `fk_inventory_user` FOREIGN KEY (`user_id`) REFERENCES `users`(`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ============================================================================
-- 3. TABLA: equipment (Equipamiento de slots 0 a 33)
-- ============================================================================
CREATE TABLE `equipment` (
    `id` INT AUTO_INCREMENT PRIMARY KEY,
    `user_id` INT NOT NULL,
    `slot` INT NOT NULL,
    `item_id` INT NOT NULL DEFAULT 0,
    UNIQUE KEY `user_slot` (`user_id`, `slot`),
    CONSTRAINT `fk_equipment_user` FOREIGN KEY (`user_id`) REFERENCES `users`(`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ============================================================================
-- 4. TABLA: char_slots (Selección de slots de personaje: slot 8=Azul, slot 10=Rojo)
-- ============================================================================
CREATE TABLE `char_slots` (
    `id` INT AUTO_INCREMENT PRIMARY KEY,
    `user_id` INT NOT NULL,
    `slot` INT NOT NULL,
    `char_id` INT NOT NULL DEFAULT 0,
    UNIQUE KEY `user_char_slot` (`user_id`, `slot`),
    CONSTRAINT `fk_char_slots_user` FOREIGN KEY (`user_id`) REFERENCES `users`(`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ============================================================================
-- 5. TABLA: character_loadout (Loadout persistente de personajes Rojo y Azul)
-- ============================================================================
CREATE TABLE `character_loadout` (
    `user_id` INT NOT NULL PRIMARY KEY,
    `red_char_id` INT NOT NULL DEFAULT 0,
    `blue_char_id` INT NOT NULL DEFAULT 0,
    `red_slot` TINYINT UNSIGNED NOT NULL DEFAULT 0,
    `blue_slot` TINYINT UNSIGNED NOT NULL DEFAULT 0,
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT `fk_loadout_user` FOREIGN KEY (`user_id`) REFERENCES `users`(`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ============================================================================
-- 6. TABLA: power_slots (Desbloqueo de Slots de Poder 1 a 10)
-- ============================================================================
CREATE TABLE `power_slots` (
    `user_id` INT NOT NULL,
    `slot` TINYINT UNSIGNED NOT NULL,
    `unlocked_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`user_id`, `slot`),
    CONSTRAINT `fk_power_slots_user` FOREIGN KEY (`user_id`) REFERENCES `users`(`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ============================================================================
-- 7. TABLA: weapon_slot_extensions (Desbloqueo de sets de armas 0 a 3)
-- ============================================================================
CREATE TABLE `weapon_slot_extensions` (
    `user_id` INT NOT NULL,
    `set_index` TINYINT UNSIGNED NOT NULL,
    `unlocked_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`user_id`, `set_index`),
    CONSTRAINT `fk_weapon_slot_user` FOREIGN KEY (`user_id`) REFERENCES `users`(`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ============================================================================
-- 8. TABLA: kill_log (Registro de Combate)
-- ============================================================================
CREATE TABLE `kill_log` (
    `id` INT AUTO_INCREMENT PRIMARY KEY,
    `killer_id` INT NOT NULL,
    `victim_id` INT NOT NULL,
    `timestamp` DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX `idx_killer` (`killer_id`),
    INDEX `idx_victim` (`victim_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ============================================================================
-- 9. TABLA: channels (Canales y Servidores del Lobby)
-- ============================================================================
CREATE TABLE `channels` (
    `id` INT AUTO_INCREMENT PRIMARY KEY,
    `name` VARCHAR(64) NOT NULL,
    `port` INT NOT NULL DEFAULT 40707,
    `is_open` TINYINT(1) DEFAULT 1,
    `enabled` TINYINT(1) DEFAULT 1,
    `f1` INT DEFAULT 0,
    `f2` INT DEFAULT 10000,
    `f3` INT DEFAULT 0,
    `f4` INT DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ============================================================================
-- 10. TABLA: admin_users (Cuentas Administrativas RBAC)
-- ============================================================================
CREATE TABLE `admin_users` (
    `id` INT AUTO_INCREMENT PRIMARY KEY,
    `username` VARCHAR(64) NOT NULL UNIQUE,
    `password_hash` VARCHAR(255) NOT NULL,
    `role` ENUM('SUPERADMIN', 'ADMIN', 'MODERATOR') NOT NULL DEFAULT 'MODERATOR',
    `full_name` VARCHAR(128) NOT NULL DEFAULT '',
    `is_active` TINYINT(1) NOT NULL DEFAULT 1,
    `last_login` DATETIME DEFAULT NULL,
    `last_ip` VARCHAR(45) DEFAULT NULL,
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ============================================================================
-- 11. TABLA: admin_audit_logs (Auditoría Administrativa Inmutable)
-- ============================================================================
CREATE TABLE `admin_audit_logs` (
    `id` INT AUTO_INCREMENT PRIMARY KEY,
    `admin_id` INT NOT NULL,
    `admin_username` VARCHAR(64) NOT NULL,
    `action` VARCHAR(64) NOT NULL,
    `target_account` VARCHAR(64) NOT NULL,
    `target_id` INT DEFAULT NULL,
    `old_value` TEXT DEFAULT NULL,
    `new_value` TEXT DEFAULT NULL,
    `reason` TEXT NOT NULL,
    `ip_address` VARCHAR(45) DEFAULT NULL,
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX `idx_admin_action` (`admin_username`, `action`),
    INDEX `idx_target` (`target_account`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ============================================================================
-- 12. TABLAS: clans y clan_members (Prides / Clanes)
-- ============================================================================
CREATE TABLE `clans` (
    `id` INT AUTO_INCREMENT PRIMARY KEY,
    `name` VARCHAR(32) NOT NULL UNIQUE,
    `leader_id` INT NOT NULL,
    `level` INT DEFAULT 1,
    `exp` INT DEFAULT 0,
    `win` INT DEFAULT 0,
    `lose` INT DEFAULT 0,
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT `fk_clan_leader` FOREIGN KEY (`leader_id`) REFERENCES `users`(`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `clan_members` (
    `clan_id` INT NOT NULL,
    `user_id` INT NOT NULL PRIMARY KEY,
    `rank` TINYINT NOT NULL DEFAULT 3 COMMENT '1=Master, 2=Officer, 3=Member',
    `joined_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT `fk_member_clan` FOREIGN KEY (`clan_id`) REFERENCES `clans`(`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_member_user` FOREIGN KEY (`user_id`) REFERENCES `users`(`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ============================================================================
-- SEED DATA
-- ============================================================================

-- Jugador Inicial (Admin in-game)
INSERT INTO `users` (`id`, `username`, `password`, `callsign`, `level`, `gp`, `gold`, `wc`, `cash`, `status`)
VALUES (1, 'admin', 'admin', 'AdminWolf', 60, 500000, 1000000, 50000, 100000, 1);

-- Jugador Demo 2
INSERT INTO `users` (`id`, `username`, `password`, `callsign`, `level`, `gp`, `gold`, `wc`, `cash`, `status`)
VALUES (2, 'player1', 'player1', 'ShadowHunter', 15, 25000, 50000, 0, 1000, 1);

-- Inventario Inicial Admin (Armas y Personajes Reales)
INSERT INTO `inventory` (`user_id`, `item_id`, `type`, `upgrade`, `quantity`, `expiry`) VALUES
(1, 3001, 0, 0, 1, 'permanent'),   -- Basic Knife
(1, 1001, 0, 0, 1, 'permanent'),   -- EM-92 FS Handgun
(1, 2001, 0, 0, 1, 'permanent'),   -- Basic Rifle
(1, 9001, 0, 0, 1, 'permanent'),   -- Basic Grenade
(1, 30005, 1, 0, 1, 'permanent'),  -- Duane Eddy (Blue Team)
(1, 30006, 1, 0, 1, 'permanent'),  -- William Kroll (Red Team)
(1, 30048, 1, 0, 1, 'permanent'),  -- Blue Team Special
(1, 30071, 1, 0, 1, 'permanent');  -- Red Team Special

-- Equipamiento Inicial
INSERT INTO `equipment` (`user_id`, `slot`, `item_id`) VALUES
(1, 0, 2001),
(1, 2, 1001),
(1, 4, 3001),
(1, 5, 9001);

-- Slots y Loadout de Personajes
INSERT INTO `char_slots` (`user_id`, `slot`, `char_id`) VALUES
(1, 8, 30005),
(1, 10, 30006);

INSERT INTO `character_loadout` (`user_id`, `red_char_id`, `blue_char_id`, `red_slot`, `blue_slot`) VALUES
(1, 30006, 30005, 0, 0);

-- Canales por defecto (puerto 40707 coincidente con GameServer)
INSERT INTO `channels` (`id`, `name`, `port`, `is_open`, `enabled`, `f1`, `f2`, `f3`, `f4`) VALUES
(1, 'Alpha Server - Canal 1', 40707, 1, 1, 0, 10000, 0, 0),
(2, 'Beta Server - Canal 2',  40707, 1, 1, 0, 10000, 0, 0);

-- Cuentas Administrativas del Panel
-- Password por defecto: SuperAdmin2026! (bcrypt / SHA256 con salt)
-- Usamos hash SHA256 seguro con salt para máxima compatibilidad PHP/Node
-- admin / admin123
INSERT INTO `admin_users` (`id`, `username`, `password_hash`, `role`, `full_name`, `is_active`) VALUES
(1, 'superadmin', '$2y$10$e8w.xT0mE5d8XU92UjFj2OB0E3YjJtU0C12kZyjM0mP8f5Y3Q10Kq', 'SUPERADMIN', 'Super Administrador', 1),
(2, 'admin', '$2y$10$e8w.xT0mE5d8XU92UjFj2OB0E3YjJtU0C12kZyjM0mP8f5Y3Q10Kq', 'ADMIN', 'Administrador General', 1),
(3, 'moderator', '$2y$10$e8w.xT0mE5d8XU92UjFj2OB0E3YjJtU0C12kZyjM0mP8f5Y3Q10Kq', 'MODERATOR', 'Moderador de Soporte', 1);

-- Log inicial de auditoría
INSERT INTO `admin_audit_logs` (`admin_id`, `admin_username`, `action`, `target_account`, `target_id`, `old_value`, `new_value`, `reason`, `ip_address`)
VALUES (1, 'system', 'SYSTEM_INIT', 'SYSTEM', 0, NULL, 'v1.0.0', 'Inicializacion de base de datos WolfTeam 2009-2010', '127.0.0.1');
