<?php
// ============================================================
// WolfTeam Private Server 2009-2010 - Admin API Backend (v2)
// Cada accion escribe en las MISMAS tablas que lee el servidor del juego
// (htdocs/wolfteam/users.php y channels.php), asi que los cambios se ven en el juego.
// ============================================================

header('Content-Type: application/json; charset=utf-8');
header('Cache-Control: no-store, no-cache, must-revalidate, max-age=0');
header('Pragma: no-cache');
header('Expires: Thu, 01 Jan 1970 00:00:00 GMT');
require_once __DIR__ . '/config.php';


function out($data) { echo json_encode($data); exit; }
function slen($s) { return function_exists('mb_strlen') ? mb_strlen($s, 'UTF-8') : (int)preg_match_all('/./us', $s); }
function fail($msg) { out(['ok' => false, 'error' => $msg]); }
function need($role) { if (!check_permission($role)) fail('Permisos insuficientes para esta acción.'); }
function post_int($k, $def = 0) { return isset($_POST[$k]) && $_POST[$k] !== '' ? (int)$_POST[$k] : $def; }
function post_str($k, $def = '') { return trim((string)($_POST[$k] ?? $def)); }
function require_reason() {
    $r = post_str('reason');
    if ($r === '') fail('El motivo es obligatorio para el registro de auditoría.');
    return $r;
}
function get_user($pdo, $id, $cols = 'id, username') {
    $st = $pdo->prepare("SELECT $cols FROM users WHERE id = ?");
    $st->execute([(int)$id]);
    return $st->fetch();
}
function load_catalog() {
    static $cat = null;
    if ($cat !== null) return $cat;
    $cat = [];
    $f = __DIR__ . '/catalog.json';
    if (file_exists($f)) {
        foreach ((json_decode(file_get_contents($f), true) ?: []) as $it) $cat[(int)$it['id']] = $it;
    }
    return $cat;
}
// Same convention the game server uses when buying (BuyItemAck): codes >= 30000 are characters.
function item_type_for($item_id) { return ($item_id >= 30000 && $item_id <= 30999) ? 1 : 0; }

// The panel creates the shop/settings tables itself, so nothing has to be run by hand.
function ensure_schema($pdo) {
    // Brings ANY existing wolfteam database (including the old wolfteam_db.sql one, which has no
    // status column, admin tables or clans) up to what the panel and users.php need. Idempotent and
    // only does real work once (server_settings.schema_version).
    $pdo->exec("CREATE TABLE IF NOT EXISTS `server_settings` (
        `name` VARCHAR(64) NOT NULL PRIMARY KEY,
        `value` VARCHAR(255) NOT NULL
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
    $ver = $pdo->query("SELECT value FROM server_settings WHERE name = 'schema_version'")->fetchColumn();
    if ($ver === '2') return;

    $has_col = function ($table, $col) use ($pdo) {
        $st = $pdo->prepare("SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?");
        $st->execute([$table, $col]);
        return (int)$st->fetchColumn() > 0;
    };
    $add = [
        ['users', 'status', "TINYINT DEFAULT 1"],
        ['users', 'last_ip', "VARCHAR(45) DEFAULT NULL"],
        ['users', 'created_at', "DATETIME DEFAULT CURRENT_TIMESTAMP"],
        ['users', 'kill', "INT DEFAULT 0"],
        ['users', 'death', "INT DEFAULT 0"],
        ['inventory', 'quantity', "INT DEFAULT 1"],
        ['channels', 'enabled', "TINYINT(1) DEFAULT 1"],
    ];
    foreach ($add as [$t, $c, $def]) {
        if (!$has_col($t, $c)) $pdo->exec("ALTER TABLE `$t` ADD COLUMN `$c` $def");
    }
    $pdo->exec("CREATE TABLE IF NOT EXISTS `shop_items` (
        `item_id` INT NOT NULL PRIMARY KEY,
        `enabled` TINYINT(1) NOT NULL DEFAULT 1,
        `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
    $pdo->exec("INSERT IGNORE INTO server_settings (name, value) VALUES ('shop_default_enabled', '1')");
    $pdo->exec("CREATE TABLE IF NOT EXISTS `admin_users` (
        `id` INT AUTO_INCREMENT PRIMARY KEY,
        `username` VARCHAR(64) NOT NULL UNIQUE,
        `password_hash` VARCHAR(255) NOT NULL,
        `role` ENUM('SUPERADMIN', 'ADMIN', 'MODERATOR') NOT NULL DEFAULT 'MODERATOR',
        `full_name` VARCHAR(128) NOT NULL DEFAULT '',
        `is_active` TINYINT(1) NOT NULL DEFAULT 1,
        `last_login` DATETIME DEFAULT NULL,
        `last_ip` VARCHAR(45) DEFAULT NULL,
        `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
    if ((int)$pdo->query("SELECT COUNT(*) FROM admin_users")->fetchColumn() === 0) {
        $pdo->prepare("INSERT INTO admin_users (username, password_hash, role, full_name) VALUES ('superadmin', ?, 'SUPERADMIN', 'Super Administrador')")
            ->execute([SEED_ADMIN_HASH]);
    }
    $pdo->exec("CREATE TABLE IF NOT EXISTS `admin_audit_logs` (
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
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
    $pdo->exec("CREATE TABLE IF NOT EXISTS `clans` (
        `id` INT AUTO_INCREMENT PRIMARY KEY,
        `name` VARCHAR(32) NOT NULL UNIQUE,
        `leader_id` INT NOT NULL,
        `level` INT DEFAULT 1,
        `exp` INT DEFAULT 0,
        `win` INT DEFAULT 0,
        `lose` INT DEFAULT 0,
        `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
    $pdo->exec("CREATE TABLE IF NOT EXISTS `clan_members` (
        `clan_id` INT NOT NULL,
        `user_id` INT NOT NULL PRIMARY KEY,
        `rank` TINYINT NOT NULL DEFAULT 3,
        `joined_at` DATETIME DEFAULT CURRENT_TIMESTAMP
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
    $pdo->exec("INSERT INTO server_settings (name, value) VALUES ('schema_version', '2') ON DUPLICATE KEY UPDATE value = '2'");
}
function get_setting($pdo, $name, $def) {
    $st = $pdo->prepare("SELECT value FROM server_settings WHERE name = ?");
    $st->execute([$name]);
    $v = $st->fetchColumn();
    return $v === false ? $def : $v;
}

// Placeholder hash shipped in wolfteam_full_database.sql. While an admin row still has it,
// the default password is accepted ONCE and immediately replaced by a real bcrypt hash.
const SEED_ADMIN_HASH = '$2y$10$e8w.xT0mE5d8XU92UjFj2OB0E3YjJtU0C12kZyjM0mP8f5Y3Q10Kq';
const SEED_ADMIN_PASSWORDS = ['SuperAdmin2026!', 'admin123'];


// v1.6.27: rank = class.txt SerialNumber (61 Recruit ... 0 G of the Army, 62 GM). Same table as Ranks.java.
const RANK_GP = [1000,2000,3000,4500,6000,8000,10000,12500,15000,18000,21000,25000,30000,35000,40000,46000,
    52000,60000,68000,76000,85000,95000,105000,115000,130000,145000,160000,175000,195000,215000,235000,255000,
    280000,305000,330000,360000,390000,420000,455000,490000,530000,570000,610000,650000,700000,750000,800000,850000,
    910000,970000,1030000,1100000,1200000,1300000,1400000,1500000,1700000,2000000,2400000,2800000,3500000];
const RANK_NAMES = [60 => 'Private', 56 => 'Private 1st Class', 52 => 'Corporal', 48 => 'Sergeant',
    44 => 'Staff Sergeant', 40 => 'Sergeant 1st Class', 36 => 'Master Sergeant', 32 => 'Sergeant Major',
    28 => '2nd Lieutenant', 24 => '1st Lieutenant', 20 => 'Captain', 16 => 'Major', 12 => 'Lieutenant Colonel',
    8 => 'Colonel', 4 => 'Brigadier General', 3 => 'Major General', 2 => 'Lieutenant General', 1 => 'General', 0 => 'General of the Army'];
function rank_for_gp($gp) { $lv = 61; foreach (RANK_GP as $i => $need) if ($gp >= $need) $lv = 60 - $i; return $lv; }
function rank_name($lv) {
    $lv = (int)$lv;
    if ($lv === 62) return 'GM';
    if ($lv === 61) return 'Recruit';
    foreach (RANK_NAMES as $from => $name) {
        if ($lv <= $from && $lv > $from - 4 && $from >= 8) return $name . ' ' . ($from - $lv + 1);
        if ($lv === $from && $from < 5) return $name;
    }
    return 'Rango ' . $lv;
}

$action = $_GET['action'] ?? $_POST['action'] ?? '';

$schema_error = null;
if ($pdo !== null) {
    try { ensure_schema($pdo); } catch (Exception $e) { $schema_error = $e->getMessage(); }
}

// -------------------------------------------------------------
// LOGIN / SESSION
// -------------------------------------------------------------
if ($action === 'login') {
    $username = post_str('username');
    $password = $_POST['password'] ?? '';
    if ($username === '' || $password === '') fail('Usuario y contraseña requeridos.');

    if ($pdo === null) {
        if ($username === 'superadmin' && $password === 'SuperAdmin2026!') {
            $_SESSION['admin_user'] = ['id' => 1, 'username' => 'superadmin', 'role' => 'SUPERADMIN',
                                       'full_name' => 'Super Administrador (Offline Mode)'];
            out(['ok' => true, 'user' => $_SESSION['admin_user'], 'warning' => 'Base de datos desconectada.']);
        }
        fail('Base de datos desconectada: ' . ($db_connection_error ?? ''));
    }

    try {
        $stmt = $pdo->prepare("SELECT * FROM admin_users WHERE username = ? AND is_active = 1");
        $stmt->execute([$username]);
        $admin = $stmt->fetch();
        $valid = false;
        if ($admin) {
            if (password_verify($password, $admin['password_hash'])) {
                $valid = true;
            } elseif ($admin['password_hash'] === SEED_ADMIN_HASH && in_array($password, SEED_ADMIN_PASSWORDS, true)) {
                // First login with the default password: store a real hash so the default stops working
                // for everyone else (before, ANY admin accepted 'admin123' forever).
                $valid = true;
                $pdo->prepare("UPDATE admin_users SET password_hash = ? WHERE id = ?")
                    ->execute([password_hash($password, PASSWORD_DEFAULT), $admin['id']]);
            }
        }
        if (!$valid) fail('Credenciales administrativas inválidas.');

        $_SESSION['admin_user'] = ['id' => $admin['id'], 'username' => $admin['username'],
                                   'role' => $admin['role'], 'full_name' => $admin['full_name']];
        $ip = $_SERVER['REMOTE_ADDR'] ?? '127.0.0.1';
        $pdo->prepare("UPDATE admin_users SET last_login = NOW(), last_ip = ? WHERE id = ?")->execute([$ip, $admin['id']]);
        record_audit_log($pdo, 'ADMIN_LOGIN', 'ADMIN_PORTAL', $admin['id'], null, 'LOGIN_SUCCESS', 'Inicio de sesión en panel administrativo');
        out(['ok' => true, 'user' => $_SESSION['admin_user']]);
    } catch (Exception $e) {
        fail('Error de autenticación: ' . $e->getMessage());
    }
}

if ($action === 'logout') {
    if (!empty($_SESSION['admin_user'])) {
        record_audit_log($pdo, 'ADMIN_LOGOUT', 'ADMIN_PORTAL', $_SESSION['admin_user']['id'], null, 'LOGOUT', 'Cierre de sesión');
    }
    $_SESSION = [];
    if (ini_get('session.use_cookies')) {
        $p = session_get_cookie_params();
        setcookie(session_name(), '', time() - 86400, $p['path'], $p['domain'], $p['secure'], $p['httponly']);
    }
    session_destroy();
    out(['ok' => true]);
}

if ($action === 'check_session') {
    if (!empty($_SESSION['admin_user'])) out(['ok' => true, 'authenticated' => true, 'user' => $_SESSION['admin_user']]);
    out(['ok' => true, 'authenticated' => false]);
}

// Everything below needs a logged-in admin AND the database.
if (empty($_SESSION['admin_user'])) {
    http_response_code(401);
    fail('No autorizado. Inicie sesión en el panel.');
}
if ($pdo === null) fail('Base de datos no disponible: ' . ($db_connection_error ?? 'sin conexión'));

if ($schema_error !== null) fail('No se pudo actualizar la base de datos: ' . $schema_error);

try {

// -------------------------------------------------------------
// MI CUENTA DE ADMIN
// -------------------------------------------------------------
if ($action === 'admin_change_password') {
    $current = $_POST['current_password'] ?? '';
    $new = $_POST['new_password'] ?? '';
    if (strlen($new) < 8) fail('La nueva clave debe tener al menos 8 caracteres.');
    $st = $pdo->prepare("SELECT password_hash FROM admin_users WHERE id = ?");
    $st->execute([$_SESSION['admin_user']['id']]);
    $hash = $st->fetchColumn();
    $ok = $hash !== false && (password_verify($current, $hash)
          || ($hash === SEED_ADMIN_HASH && in_array($current, SEED_ADMIN_PASSWORDS, true)));
    if (!$ok) fail('La clave actual no es correcta.');
    $pdo->prepare("UPDATE admin_users SET password_hash = ? WHERE id = ?")
        ->execute([password_hash($new, PASSWORD_DEFAULT), $_SESSION['admin_user']['id']]);
    record_audit_log($pdo, 'ADMIN_PASSWORD_CHANGE', $_SESSION['admin_user']['username'], $_SESSION['admin_user']['id'], null, null, 'Cambio de clave propia');
    out(['ok' => true]);
}

// -------------------------------------------------------------
// DASHBOARD
// -------------------------------------------------------------
if ($action === 'dashboard') {
    $q = fn($sql) => (int)$pdo->query($sql)->fetchColumn();
    $default = get_setting($pdo, 'shop_default_enabled', '1');
    // in-game shop: same rule as shop_list / launcher (tienda.php)
    $shop_state = [];
    try { foreach ($pdo->query("SELECT item_id, enabled FROM shop_items") as $r) $shop_state[(int)$r['item_id']] = (int)$r['enabled'] === 1; } catch (Throwable $e) { }
    $shop_default_on = get_setting($pdo, 'shop_default_enabled', '1') === '1';
    $catalog_count = 0; $shop_on = 0;
    foreach (load_catalog() as $sid => $sit) {
        if (empty($sit['shop'])) continue;
        $catalog_count++;
        $sell = !empty($sit['client_on_sale']) || !empty($sit['has_price']);
        $on = array_key_exists($sid, $shop_state) ? ($shop_state[$sid] && $sell) : ($shop_default_on && !empty($sit['client_on_sale']));
        if ($on) $shop_on++;
    }
    $disabled = $q("SELECT COUNT(*) FROM shop_items WHERE enabled = 0");
    $enabled = $q("SELECT COUNT(*) FROM shop_items WHERE enabled = 1");
    out([
        'ok' => true,
        'stats' => [
            'total_users' => $q("SELECT COUNT(*) FROM users"),
            'active_users' => $q("SELECT COUNT(*) FROM users WHERE status = 1"),
            'banned_users' => $q("SELECT COUNT(*) FROM users WHERE status <> 1"),
            'total_gold' => $q("SELECT COALESCE(SUM(gold), 0) FROM users"),
            'total_gp' => $q("SELECT COALESCE(SUM(gp), 0) FROM users"),
            'total_cash' => $q("SELECT COALESCE(SUM(cash), 0) FROM users"),
            'channels' => $q("SELECT COUNT(*) FROM channels WHERE enabled = 1"),
            'shop_open' => $shop_on,
            'shop_total' => $catalog_count,
        ],
        'recent_logs' => $pdo->query("SELECT * FROM admin_audit_logs ORDER BY id DESC LIMIT 8")->fetchAll()
    ]);
}

// -------------------------------------------------------------
// SERVER MONITOR
// -------------------------------------------------------------
if ($action === 'server_status') {
    $probe = function ($port) {
        $fp = @fsockopen('127.0.0.1', $port, $errno, $errstr, 1);
        if ($fp) { fclose($fp); return 'ONLINE'; }
        return 'OFFLINE';
    };
    // The game server talks to the DB through htdocs/wolfteam/*.php on port 80; if that web
    // server is down, logins, shop and inventories all fail even with Java running.
    out([
        'ok' => true,
        'services' => [
            'login' => ['port' => 8444, 'status' => $probe(8444), 'name' => 'Login Server'],
            'broker' => ['port' => 40706, 'status' => $probe(40706), 'name' => 'Broker / Lobby'],
            'game' => ['port' => 40707, 'status' => $probe(40707), 'name' => 'Game Server (salas / canales)'],
            'web' => ['port' => 80, 'status' => $probe(80), 'name' => 'Web API (users.php / channels.php)'],
            'database' => ['port' => 3306, 'status' => 'ONLINE', 'name' => 'MariaDB / MySQL'],
        ],
        'server_info' => ['os' => PHP_OS, 'php_version' => PHP_VERSION, 'time' => date('Y-m-d H:i:s')]
    ]);
}

// -------------------------------------------------------------
// CUENTAS
// -------------------------------------------------------------
if ($action === 'accounts_list') {
    $search = trim($_GET['search'] ?? '');
    $sql = "SELECT id, username, callsign, level, gp, gold, wc, cash, `kill`, `death`, status, last_login, last_ip, created_at FROM users";
    $params = [];
    if ($search !== '') {
        $sql .= " WHERE username LIKE ? OR callsign LIKE ? OR id = ?";
        $params = ["%$search%", "%$search%", ctype_digit($search) ? (int)$search : -1];
    }
    $sql .= " ORDER BY id DESC LIMIT 200";
    $st = $pdo->prepare($sql);
    $st->execute($params);
    $rows = $st->fetchAll();
    foreach ($rows as &$r) { $lv = (int)$r['level'] === 62 ? 62 : rank_for_gp((int)$r['gp']); $r['level'] = $lv; $r['rank'] = rank_name($lv); }
    unset($r);
    out(['ok' => true, 'accounts' => $rows]);
}

if ($action === 'account_create') {
    need('ADMIN');
    $username = post_str('username');
    $password = post_str('password');
    $callsign = post_str('callsign');
    $gp = max(0, post_int('gp', 30000));
    $level = post_int('gm', 0) === 1 ? 62 : rank_for_gp($gp);   // v1.6.27: rank from GP
    $gold = max(0, post_int('gold', 50000));
    $cash = max(0, post_int('cash', 30000));
    $wc = max(0, post_int('wc', 0));
    $reason = post_str('reason', 'Creación manual desde Panel') ?: 'Creación manual desde Panel';

    if ($username === '' || $password === '' || $callsign === '') fail('Usuario, Contraseña y Callsign son obligatorios.');
    if (!preg_match('/^[A-Za-z0-9_]{3,16}$/', $username)) fail('El usuario debe tener 3-16 letras, números o _ (el juego no acepta otros caracteres).');
    // v1.6.15: callsigns con simbolos (p. ej. [GM]†Anderson™) congelan el lobby del juego.
    if (!preg_match('/^[A-Za-z0-9_]{2,12}$/', $callsign)) fail('El callsign debe tener 2-12 letras, números o _ (sin espacios, tildes ni símbolos: el juego se congela).');

    $dupe = $pdo->prepare("SELECT username, callsign FROM users WHERE username = ? OR callsign = ?");
    $dupe->execute([$username, $callsign]);
    if ($d = $dupe->fetch()) fail(strcasecmp($d['username'], $username) === 0 ? 'Ese usuario ya existe.' : 'Ese callsign ya está en uso.');

    $pdo->beginTransaction();
    $pdo->prepare("INSERT INTO users (username, password, callsign, level, gold, cash, gp, wc, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 1)")
        ->execute([$username, $password, $callsign, $level, $gold, $cash, $gp, $wc]);
    $new_id = (int)$pdo->lastInsertId();
    // Starter kit: same rows the game expects for a fresh account.
    $pdo->prepare("INSERT INTO inventory (user_id, item_id, type, upgrade, expiry) VALUES (?, 1001, 0, 0, 'permanent'), (?, 2001, 0, 0, 'permanent'), (?, 3001, 0, 0, 'permanent'), (?, 9001, 0, 0, 'permanent'), (?, 30005, 1, 0, 'permanent'), (?, 30006, 1, 0, 'permanent')")
        ->execute(array_fill(0, 6, $new_id));
    $pdo->prepare("INSERT INTO char_slots (user_id, slot, char_id) VALUES (?, 8, 30005), (?, 10, 30006)")->execute([$new_id, $new_id]);
    $pdo->prepare("INSERT INTO character_loadout (user_id, red_char_id, blue_char_id) VALUES (?, 30006, 30005)")->execute([$new_id]);
    $pdo->commit();

    record_audit_log($pdo, 'ACCOUNT_CREATE', $username, $new_id, null, ['callsign' => $callsign, 'level' => $level], $reason);
    out(['ok' => true, 'id' => $new_id]);
}

if ($action === 'account_update') {
    need('ADMIN');
    $user_id = post_int('user_id');
    $callsign = post_str('callsign');
    $reason = require_reason();
    $user = get_user($pdo, $user_id, 'id, username, callsign');
    if (!$user) fail('Cuenta no encontrada.');
    if (!preg_match('/^[A-Za-z0-9_]{2,12}$/', $callsign)) fail('El callsign debe tener 2-12 letras, números o _ (sin espacios, tildes ni símbolos: el juego se congela).');
    $dupe = $pdo->prepare("SELECT id FROM users WHERE callsign = ? AND id <> ?");
    $dupe->execute([$callsign, $user_id]);
    if ($dupe->fetch()) fail('Ese callsign ya está en uso.');
    $pdo->prepare("UPDATE users SET callsign = ? WHERE id = ?")->execute([$callsign, $user_id]);
    record_audit_log($pdo, 'ACCOUNT_CALLSIGN', $user['username'], $user_id, $user['callsign'], $callsign, $reason);
    out(['ok' => true]);
}

if ($action === 'account_toggle_status') {
    need('MODERATOR');
    $user_id = post_int('user_id');
    $status = post_int('status');
    if (!in_array($status, [0, 1], true)) fail('Estado inválido.');
    $reason = require_reason();
    $user = get_user($pdo, $user_id, 'username, status');
    if (!$user) fail('Cuenta no encontrada.');
    $pdo->prepare("UPDATE users SET status = ? WHERE id = ?")->execute([$status, $user_id]);
    record_audit_log($pdo, $status === 1 ? 'ACCOUNT_UNBAN' : 'ACCOUNT_BAN', $user['username'], $user_id, $user['status'], $status, $reason);
    out(['ok' => true]);
}

if ($action === 'account_change_password') {
    need('ADMIN');
    $user_id = post_int('user_id');
    $new_password = post_str('new_password');
    $reason = require_reason();
    if (strlen($new_password) < 4) fail('La nueva contraseña debe tener al menos 4 caracteres.');
    $user = get_user($pdo, $user_id);
    if (!$user) fail('Cuenta no encontrada.');
    $pdo->prepare("UPDATE users SET password = ? WHERE id = ?")->execute([$new_password, $user_id]);
    record_audit_log($pdo, 'PASSWORD_CHANGE', $user['username'], $user_id, '***', '***', $reason);
    out(['ok' => true]);
}

// -------------------------------------------------------------
// DIVISAS
// -------------------------------------------------------------
if ($action === 'currency_modify') {
    need('ADMIN');
    $user_id = post_int('user_id');
    $currency = strtolower(post_str('currency_type', 'gold'));
    $operation = post_str('operation', 'add');
    $amount = post_int('amount');
    $reason = require_reason();
    if (!in_array($currency, ['gold', 'cash', 'gp', 'wc'], true)) fail('Tipo de moneda inválido.');
    if (!in_array($operation, ['add', 'remove', 'set'], true)) fail('Operación inválida.');
    if ($amount < 0 || $amount > 999999999) fail('El monto debe estar entre 0 y 999.999.999.');

    $pdo->beginTransaction();
    $st = $pdo->prepare("SELECT id, username, `$currency` FROM users WHERE id = ? FOR UPDATE");
    $st->execute([$user_id]);
    $user = $st->fetch();
    if (!$user) { $pdo->rollBack(); fail('Usuario no encontrado.'); }
    $old = (int)$user[$currency];
    $new = $operation === 'add' ? $old + $amount : ($operation === 'remove' ? max(0, $old - $amount) : $amount);
    $new = min($new, 999999999);
    $pdo->prepare("UPDATE users SET `$currency` = ? WHERE id = ?")->execute([$new, $user_id]);
    $pdo->commit();

    record_audit_log($pdo, 'CURRENCY_' . strtoupper($currency) . '_' . strtoupper($operation), $user['username'], $user_id, $old, $new, $reason);
    out(['ok' => true, 'old_value' => $old, 'new_value' => $new, 'currency' => $currency, 'username' => $user['username']]);
}

// -------------------------------------------------------------
// PROGRESION
// -------------------------------------------------------------
if ($action === 'progression_modify') {
    need('ADMIN');
    $user_id = post_int('user_id');
    $gp = post_int('gp', 0);
    $level = post_int('gm', 0) === 1 ? 62 : rank_for_gp(max(0, $gp));   // v1.6.27: rank follows GP
    $reason = require_reason();
    if ($gp < 0 || $gp > 999999999) fail('GP inválido.');
    $user = get_user($pdo, $user_id, 'username, level, gp');
    if (!$user) fail('Usuario no encontrado.');
    $pdo->prepare("UPDATE users SET level = ?, gp = ? WHERE id = ?")->execute([$level, $gp, $user_id]);
    record_audit_log($pdo, 'PROGRESSION_MODIFY', $user['username'], $user_id, ['level' => $user['level'], 'gp' => $user['gp']], ['level' => $level, 'gp' => $gp], $reason);
    out(['ok' => true, 'level' => $level, 'gp' => $gp, 'rank' => rank_name($level)]);
}

// -------------------------------------------------------------
// INVENTARIO
// -------------------------------------------------------------
if ($action === 'inventory_list') {
    $user_id = (int)($_GET['user_id'] ?? 0);
    $user = get_user($pdo, $user_id, 'id, username, callsign');
    if (!$user) fail('Cuenta no encontrada.');
    $st = $pdo->prepare("SELECT * FROM inventory WHERE user_id = ? ORDER BY id DESC");
    $st->execute([$user_id]);
    $items = $st->fetchAll();
    $cat = load_catalog();
    $eq = $pdo->prepare("SELECT item_id FROM equipment WHERE user_id = ? AND item_id <> 0");
    $eq->execute([$user_id]);
    $equipped = array_map('intval', $eq->fetchAll(PDO::FETCH_COLUMN));
    $lo = $pdo->prepare("SELECT red_char_id, blue_char_id FROM character_loadout WHERE user_id = ?");
    $lo->execute([$user_id]);
    $loadout = $lo->fetch() ?: ['red_char_id' => 0, 'blue_char_id' => 0];
    foreach ($items as &$it) {
        $id = (int)$it['item_id'];
        $it['name'] = $cat[$id]['name'] ?? "Item #$id";
        $it['category'] = $cat[$id]['category'] ?? ((int)$it['type'] === 1 ? 'Personajes' : 'Desconocido');
        $it['equipped'] = in_array($id, $equipped, true)
            || $id === (int)$loadout['red_char_id'] || $id === (int)$loadout['blue_char_id'];
    }
    out(['ok' => true, 'user' => $user, 'items' => $items]);
}

if ($action === 'designs') {
    // v1.6.29: "Diseños propios" - custom skins / backpacks made for this server (designs.json, images in
    // img/designs/<code>.png, both generated by Herramientas_WolfTeam/lt/build_designs_panel.py).
    $d = json_decode(@file_get_contents(__DIR__ . '/designs.json'), true) ?: ['groups' => []];
    $cat = load_catalog();
    $ids = [];
    foreach ($d['groups'] as $g) foreach ($g['items'] as $it) $ids[] = (int)$it['id'];
    $owners = [];
    if ($ids) {
        $in = implode(',', array_fill(0, count($ids), '?'));
        $st = $pdo->prepare("SELECT item_id, COUNT(DISTINCT user_id) AS n FROM inventory WHERE item_id IN ($in) GROUP BY item_id");
        $st->execute($ids);
        foreach ($st->fetchAll() as $r) $owners[(int)$r['item_id']] = (int)$r['n'];
    }
    foreach ($d['groups'] as &$g) {
        foreach ($g['items'] as &$it) {
            $id = (int)$it['id'];
            $it['game_name'] = $cat[$id]['name'] ?? '';
            $it['category'] = $cat[$id]['category'] ?? '';
            $it['owners'] = $owners[$id] ?? 0;
            $it['image'] = is_file(__DIR__ . "/img/designs/$id.png") ? "img/designs/$id.png?v=" . filemtime(__DIR__ . "/img/designs/$id.png") : '';
        }
        unset($it);
    }
    unset($g);
    out(['ok' => true, 'groups' => $d['groups']]);
}

if ($action === 'give_item') {
    need('ADMIN');
    $user_id = post_int('user_id');
    $item_id = post_int('item_id');
    $duration_days = post_int('duration_days', 0);
    $reason = require_reason();
    if ($user_id <= 0 || $item_id <= 0 || $item_id > 65535) fail('Cuenta e Ítem ID válidos son requeridos (el juego usa códigos 1-65535).');
    if ($duration_days < 0 || $duration_days > 3650) fail('Duración inválida.');
    if (($item_id >= 10050 && $item_id <= 10064)) fail('Los slots de poder/armas (10050-10064) se activan desde la tienda del juego, no como ítem.');
    $user = get_user($pdo, $user_id);
    if (!$user) fail('Cuenta no encontrada.');
    $cat = load_catalog();
    if (!isset($cat[$item_id]) && post_str('force') !== '1') fail("El ítem #$item_id no está en el catálogo. Verifique el ID.");

    $type = item_type_for($item_id);   // must match the game's rule or characters show up as weapons
    $expiry = $duration_days === 0 ? 'permanent' : (new DateTimeImmutable('now'))->modify("+$duration_days days")->format('YmdHis');
    $inv_id = 0;
    if ($duration_days > 0) {
        // Same rule as the in-game shop: a timed item the player already has is EXTENDED
        // (a duplicate row would be hidden by the game and the days lost).
        $ex = $pdo->prepare("SELECT id, expiry FROM inventory WHERE user_id = ? AND item_id = ? AND expiry REGEXP '^[0-9]{14}$' AND expiry < '20990101000000' ORDER BY expiry DESC LIMIT 1");
        $ex->execute([$user_id, $item_id]);
        if ($row = $ex->fetch()) {
            $base = DateTimeImmutable::createFromFormat('YmdHis', $row['expiry']);
            $now = new DateTimeImmutable('now');
            if (!$base || $base < $now) $base = $now;
            $expiry = $base->modify("+$duration_days days")->format('YmdHis');
            $pdo->prepare("UPDATE inventory SET expiry = ? WHERE id = ?")->execute([$expiry, $row['id']]);
            $inv_id = (int)$row['id'];
        }
    }
    if ($inv_id === 0) {
        $pdo->prepare("INSERT INTO inventory (user_id, item_id, type, upgrade, quantity, expiry) VALUES (?, ?, ?, 0, 1, ?)")
            ->execute([$user_id, $item_id, $type, $expiry]);
        $inv_id = (int)$pdo->lastInsertId();
    }
    record_audit_log($pdo, 'GIVE_ITEM', $user['username'], $user_id, null, ['item_id' => $item_id, 'name' => $cat[$item_id]['name'] ?? '', 'expiry' => $expiry], $reason);
    out(['ok' => true, 'inventory_id' => $inv_id, 'name' => $cat[$item_id]['name'] ?? "Item #$item_id", 'username' => $user['username']]);
}

if ($action === 'inventory_remove') {
    need('ADMIN');
    $inv_id = post_int('inventory_id');
    $reason = require_reason();
    $st = $pdo->prepare("SELECT i.*, u.username FROM inventory i JOIN users u ON u.id = i.user_id WHERE i.id = ?");
    $st->execute([$inv_id]);
    $inv = $st->fetch();
    if (!$inv) fail('Ítem en inventario no encontrado.');
    $uid = (int)$inv['user_id'];
    $item_id = (int)$inv['item_id'];

    $lo = $pdo->prepare("SELECT red_char_id, blue_char_id FROM character_loadout WHERE user_id = ?");
    $lo->execute([$uid]);
    $loadout = $lo->fetch();
    $others = $pdo->prepare("SELECT COUNT(*) FROM inventory WHERE user_id = ? AND item_id = ? AND id <> ?");
    $others->execute([$uid, $item_id, $inv_id]);
    $last_copy = (int)$others->fetchColumn() === 0;
    if ($last_copy && $loadout && in_array($item_id, [(int)$loadout['red_char_id'], (int)$loadout['blue_char_id']], true)) {
        fail('Ese personaje está seleccionado como personaje activo (rojo/azul). Quitarlo dejaría al jugador sin personaje: que elija otro en el juego primero.');
    }

    $pdo->beginTransaction();
    $pdo->prepare("DELETE FROM inventory WHERE id = ?")->execute([$inv_id]);
    if ($last_copy) {
        // Do not leave the item equipped / in a character slot after it is gone.
        $pdo->prepare("UPDATE equipment SET item_id = 0 WHERE user_id = ? AND item_id = ?")->execute([$uid, $item_id]);
        $pdo->prepare("DELETE FROM char_slots WHERE user_id = ? AND char_id = ?")->execute([$uid, $item_id]);
    }
    $pdo->commit();
    record_audit_log($pdo, 'REMOVE_ITEM', $inv['username'], $uid, ['inventory_id' => $inv_id, 'item_id' => $item_id], null, $reason);
    out(['ok' => true]);
}

// -------------------------------------------------------------
// PERSONAJES
// -------------------------------------------------------------
if ($action === 'characters_info') {
    $user_id = (int)($_GET['user_id'] ?? 0);
    $user = get_user($pdo, $user_id, 'id, username, callsign');
    if (!$user) fail('Cuenta no encontrada.');
    $cat = load_catalog();
    $name = fn($id) => $cat[(int)$id]['name'] ?? ((int)$id ? "Personaje #$id" : '—');
    $st = $pdo->prepare("SELECT DISTINCT item_id, expiry FROM inventory WHERE user_id = ? AND type = 1 ORDER BY item_id");
    $st->execute([$user_id]);
    $owned = array_map(fn($r) => ['item_id' => (int)$r['item_id'], 'name' => $name($r['item_id']), 'expiry' => $r['expiry']], $st->fetchAll());
    $st = $pdo->prepare("SELECT slot, char_id FROM char_slots WHERE user_id = ? ORDER BY slot");
    $st->execute([$user_id]);
    $slots = array_map(fn($r) => ['slot' => (int)$r['slot'], 'char_id' => (int)$r['char_id'], 'name' => $name($r['char_id'])], $st->fetchAll());
    $st = $pdo->prepare("SELECT red_char_id, blue_char_id FROM character_loadout WHERE user_id = ?");
    $st->execute([$user_id]);
    $lo = $st->fetch() ?: ['red_char_id' => 0, 'blue_char_id' => 0];
    out(['ok' => true, 'user' => $user, 'owned' => $owned, 'slots' => $slots,
         'loadout' => ['red' => (int)$lo['red_char_id'], 'red_name' => $name($lo['red_char_id']),
                       'blue' => (int)$lo['blue_char_id'], 'blue_name' => $name($lo['blue_char_id'])]]);
}

// -------------------------------------------------------------
// CATALOGO
// -------------------------------------------------------------
if ($action === 'catalog') {
    $category = $_GET['category'] ?? '';
    $search = trim($_GET['search'] ?? '');
    $items = array_values(load_catalog());
    if ($category !== '') {
        $cats = array_map('trim', explode(',', $category));
        $items = array_filter($items, fn($it) => in_array($it['category'] ?? '', $cats, true));
    }
    if ($search !== '') {
        $items = array_filter($items, fn($it) => stripos($it['name'], $search) !== false || (string)$it['id'] === $search);
    }
    $items = array_values($items);
    if (isset($_GET['page'])) {
        $per = min(500, max(10, (int)($_GET['per_page'] ?? 100)));
        $total = count($items);
        $pages = max(1, (int)ceil($total / $per));
        $page = min(max(1, (int)$_GET['page']), $pages);
        out(['ok' => true, 'total' => $total, 'page' => $page, 'pages' => $pages,
             'items' => array_slice($items, ($page - 1) * $per, $per)]);
    }
    out(['ok' => true, 'items' => $items]);
}

// -------------------------------------------------------------
// TIENDA (activar / desactivar items a la venta)
// El servidor del juego (users.php req=purchase) consulta shop_items antes de cobrar.
// -------------------------------------------------------------
// v1.6.27: which client shop shows the item (Item Shop = oro / WC Shop) and an optional price.
function ensure_shop_store_schema($pdo) {
    $st = $pdo->query("SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'shop_items' AND COLUMN_NAME = 'store'");
    if ((int)$st->fetchColumn() === 0) {
        $pdo->exec("ALTER TABLE shop_items ADD COLUMN `store` VARCHAR(8) DEFAULT NULL, ADD COLUMN `price` INT DEFAULT NULL");
    }
}

if ($action === 'shop_list') {
    // v3: the in-game shop follows this list (the launcher applies it when the game starts).
    // Not configured items keep what the original client shows ("Como el juego") or, in gradual
    // launch mode, stay hidden. An item can only be put on sale if the client has a price for it.
    ensure_shop_store_schema($pdo);
    $default = get_setting($pdo, 'shop_default_enabled', '1') === '1';
    $state = [];
    $store = [];
    foreach ($pdo->query("SELECT item_id, enabled, store, price FROM shop_items") as $r) {
        $state[(int)$r['item_id']] = (int)$r['enabled'] === 1;
        if ($r['store'] || $r['price']) $store[(int)$r['item_id']] = ['store' => $r['store'] ?: '', 'price' => (int)$r['price']];
    }
    $category = $_GET['category'] ?? '';
    $search = trim($_GET['search'] ?? '');
    $filter = $_GET['filter'] ?? 'all';
    $page = max(1, (int)($_GET['page'] ?? 1));
    $per = min(500, max(10, (int)($_GET['per_page'] ?? 100)));
    $rows = [];
    $counts = ['on' => 0, 'off' => 0];
    foreach (load_catalog() as $id => $it) {
        if (empty($it['shop'])) continue;                       // not in the client shop at all
        $sellable = !empty($it['client_on_sale']) || !empty($it['has_price']) || !empty($store[$id]['price']);
        $explicit = array_key_exists($id, $state);
        $on = $explicit ? ($state[$id] && $sellable) : ($default && !empty($it['client_on_sale']));
        $counts[$on ? 'on' : 'off']++;
        if ($category !== '' && ($it['category'] ?? '') !== $category) continue;
        if ($search !== '' && stripos($it['name'], $search) === false && (string)$id !== $search) continue;
        if ($filter === 'on' && !$on) continue;
        if ($filter === 'off' && $on) continue;
        if ($filter === 'client' && empty($it['client_on_sale'])) continue;
        if ($filter === 'changed' && !$explicit) continue;
        if ($filter === 'wc' && (($store[$id]['store'] ?? '') ?: ($it['store'] ?? 'item')) !== 'wc') continue;
        if ($filter === 'itemshop' && !in_array((($store[$id]['store'] ?? '') ?: ($it['store'] ?? 'item')), ['item', 'cash'], true)) continue;
        $rows[] = ['id' => $id, 'name' => $it['name'], 'category' => $it['category'] ?? '', 'enabled' => $on,
                   'explicit' => $explicit, 'mode' => $it['mode'] ?? '', 'sellable' => $sellable,
                   'client_on_sale' => !empty($it['client_on_sale']), 'prices' => $it['prices'] ?? [],
                   'store_orig' => $it['store'] ?? 'item', 'store' => $store[$id]['store'] ?? '',
                   'price' => $store[$id]['price'] ?? 0, 'price_gold' => $it['price_gold'] ?? [],
                   'price_wc' => $it['price_wc'] ?? [], 'price_ap' => $it['price_ap'] ?? []];
    }
    $total = count($rows);
    $pages = max(1, (int)ceil($total / $per));
    $page = min($page, $pages);
    $cats = [];
    foreach (load_catalog() as $it) if (!empty($it['shop'])) $cats[$it['category'] ?? ''] = true;
    ksort($cats);
    out(['ok' => true, 'default_enabled' => $default, 'counts' => $counts, 'total' => $total,
         'page' => $page, 'pages' => $pages, 'per_page' => $per,
         'ids_all' => array_column($rows, 'id'),
         'items' => array_slice($rows, ($page - 1) * $per, $per), 'categories' => array_keys($cats)]);
}

if ($action === 'shop_toggle') {
    need('ADMIN');
    $ids = array_values(array_filter(array_map('intval', explode(',', post_str('item_ids'))), fn($i) => $i > 0 && $i <= 65535));
    $enabled = post_int('enabled') === 1 ? 1 : 0;
    if (!$ids) fail('No se indicaron ítems.');
    if (count($ids) > 2000) fail('Demasiados ítems en una sola operación.');
    $pdo->beginTransaction();
    $st = $pdo->prepare("INSERT INTO shop_items (item_id, enabled) VALUES (?, ?) ON DUPLICATE KEY UPDATE enabled = VALUES(enabled)");
    foreach ($ids as $id) $st->execute([$id, $enabled]);
    $pdo->commit();
    record_audit_log($pdo, $enabled ? 'SHOP_ENABLE' : 'SHOP_DISABLE', 'TIENDA', 0, null,
        count($ids) <= 20 ? implode(',', $ids) : count($ids) . ' items', post_str('reason', 'Cambio de tienda') ?: 'Cambio de tienda');
    out(['ok' => true, 'changed' => count($ids)]);
}

if ($action === 'shop_set_store') {
    // store: '' = como el juego, 'item' = Item Shop (oro), 'cash' = Item Shop (cash), 'wc' = WC Shop. price: precio de la opcion
    // mas corta en esa moneda (las demas duraciones se escalan igual); 0 = el precio original.
    need('ADMIN');
    ensure_shop_store_schema($pdo);
    $ids = array_values(array_filter(array_map('intval', explode(',', post_str('item_ids'))), fn($i) => $i > 0 && $i <= 65535));
    $store_v = post_str('store');
    $price = post_int('price', 0);
    if (!in_array($store_v, ['', 'item', 'wc', 'cash'], true)) fail('Tienda inválida.');
    if ($price < 0 || $price > 99999999) fail('Precio inválido (0 - 99.999.999).');
    if (!$ids) fail('No se indicaron ítems.');
    $cat = load_catalog();
    foreach ($ids as $id) {
        $it = $cat[$id] ?? null;
        if (!$it || empty($it['shop'])) fail("El ítem #$id no está en la tienda del juego.");
        $target = $store_v ?: ($it['store'] ?? 'item');
        $orig = $target === 'wc' ? ($it['price_wc'] ?? []) : ($target === 'cash' ? ($it['price_ap'] ?? []) : ($it['price_gold'] ?? []));
        $any = !empty($it['price_wc']) || !empty($it['price_gold']) || !empty($it['price_ap']);
        if ($price === 0 && !$orig && !$any) fail("El ítem #$id no tiene precio en el juego: indique un precio.");
    }
    $pdo->beginTransaction();
    $st = $pdo->prepare("INSERT INTO shop_items (item_id, enabled, store, price) VALUES (?, ?, ?, ?)
                         ON DUPLICATE KEY UPDATE store = VALUES(store), price = VALUES(price)");
    $default = get_setting($pdo, 'shop_default_enabled', '1') === '1';
    foreach ($ids as $id) {
        // a new row keeps the visibility the item had (default rule)
        $st->execute([$id, ($default && !empty($cat[$id]['client_on_sale'])) ? 1 : 0, $store_v === '' ? null : $store_v, $price ?: null]);
    }
    $pdo->commit();
    $label = ['' => 'como el juego', 'item' => 'Item Shop (oro)', 'cash' => 'Item Shop (cash)', 'wc' => 'WC Shop'][$store_v];
    record_audit_log($pdo, 'SHOP_STORE', 'TIENDA', 0, null,
        (count($ids) <= 20 ? implode(',', $ids) : count($ids) . ' items') . " -> $label" . ($price ? " precio $price" : ''),
        post_str('reason', 'Cambio de tienda') ?: 'Cambio de tienda');
    out(['ok' => true, 'changed' => count($ids)]);
}

if ($action === 'shop_set_default') {
    need('ADMIN');
    $val = post_int('enabled') === 1 ? '1' : '0';
    $pdo->prepare("INSERT INTO server_settings (name, value) VALUES ('shop_default_enabled', ?) ON DUPLICATE KEY UPDATE value = VALUES(value)")->execute([$val]);
    record_audit_log($pdo, 'SHOP_DEFAULT', 'TIENDA', 0, null, $val === '1' ? 'abierta' : 'lanzamiento gradual', 'Cambio de modo de tienda');
    out(['ok' => true]);
}

// -------------------------------------------------------------
// CANALES (los lee el broker en cada conexión a través de channels.php)
// -------------------------------------------------------------
if ($action === 'channels_list') {
    out(['ok' => true, 'channels' => $pdo->query("SELECT * FROM channels ORDER BY id ASC")->fetchAll()]);
}

if ($action === 'channel_save') {
    need('ADMIN');
    $id = post_int('id');
    $name = post_str('name');
    $port = post_int('port', 40707);
    $is_open = post_int('is_open', 1) ? 1 : 0;
    $enabled = post_int('enabled', 1) ? 1 : 0;
    $f2 = post_int('f2', 10000);
    $f4 = post_int('f4', 0);
    if ($name === '' || slen($name) > 40) fail('El nombre debe tener entre 1 y 40 caracteres.');
    if (strpos($name, ';') !== false) fail('El nombre no puede contener ";" (rompe la lista del juego).');
    if ($port < 1 || $port > 65535) fail('Puerto inválido.');
    if ($f2 < 0) fail('Capacidad inválida.');
    if ($id > 0) {
        $old = $pdo->prepare("SELECT * FROM channels WHERE id = ?");
        $old->execute([$id]);
        $o = $old->fetch();
        if (!$o) fail('Canal no encontrado.');
        $pdo->prepare("UPDATE channels SET name = ?, port = ?, is_open = ?, enabled = ?, f2 = ?, f4 = ? WHERE id = ?")
            ->execute([$name, $port, $is_open, $enabled, $f2, $f4, $id]);
        record_audit_log($pdo, 'CHANNEL_UPDATE', $name, $id, $o, compact('name', 'port', 'is_open', 'enabled', 'f2', 'f4'), 'Edición de canal');
    } else {
        $pdo->prepare("INSERT INTO channels (name, port, is_open, enabled, f1, f2, f3, f4) VALUES (?, ?, ?, ?, 0, ?, 0, ?)")
            ->execute([$name, $port, $is_open, $enabled, $f2, $f4]);
        $id = (int)$pdo->lastInsertId();
        record_audit_log($pdo, 'CHANNEL_CREATE', $name, $id, null, compact('name', 'port'), 'Creación de canal');
    }
    out(['ok' => true, 'id' => $id]);
}

if ($action === 'channel_delete') {
    need('ADMIN');
    $id = post_int('id');
    $st = $pdo->prepare("SELECT * FROM channels WHERE id = ?");
    $st->execute([$id]);
    $c = $st->fetch();
    if (!$c) fail('Canal no encontrado.');
    $left = (int)$pdo->query("SELECT COUNT(*) FROM channels WHERE enabled = 1")->fetchColumn();
    if ((int)$c['enabled'] === 1 && $left <= 1) fail('No se puede borrar el único canal activo: los jugadores no podrían entrar.');
    $pdo->prepare("DELETE FROM channels WHERE id = ?")->execute([$id]);
    record_audit_log($pdo, 'CHANNEL_DELETE', $c['name'], $id, $c, null, 'Eliminación de canal');
    out(['ok' => true]);
}

// -------------------------------------------------------------
// MODOS Y MAPAS (v1.6.27). El servidor del juego los lee en htdocs/wolfteam/gamerules.php al
// crear una sala: si el modo o el mapa estan apagados, cambia la sala a uno activo (rotacion).
// -------------------------------------------------------------
function ensure_rules_schema($pdo) {
    $pdo->exec("CREATE TABLE IF NOT EXISTS `game_modes` (
        `code` BIGINT NOT NULL PRIMARY KEY,
        `enabled` TINYINT(1) NOT NULL DEFAULT 1,
        `updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
    $pdo->exec("CREATE TABLE IF NOT EXISTS `game_maps` (
        `map_id` INT NOT NULL PRIMARY KEY,
        `enabled` TINYINT(1) NOT NULL DEFAULT 1,
        `updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
}
function load_rules_data() {
    $d = json_decode(@file_get_contents(__DIR__ . '/game_rules.json'), true);
    return $d ?: ['maps' => [], 'modes' => []];
}

if ($action === 'rules_get') {
    ensure_rules_schema($pdo);
    $data = load_rules_data();
    $off_modes = []; $off_maps = [];
    foreach ($pdo->query("SELECT code, enabled FROM game_modes") as $r) $off_modes[(string)$r['code']] = (int)$r['enabled'] === 0;
    foreach ($pdo->query("SELECT map_id, enabled FROM game_maps") as $r) $off_maps[(int)$r['map_id']] = (int)$r['enabled'] === 0;
    foreach ($data['maps'] as &$m) $m['enabled'] = empty($off_maps[(int)$m['id']]);
    unset($m);
    $on_maps = [];
    foreach ($data['maps'] as $m) if ($m['enabled'] && (int)$m['id'] !== 254) $on_maps[(int)$m['id']] = true;
    foreach ($data['modes'] as &$m) {
        $m['enabled'] = empty($off_modes[(string)$m['code']]);
        $m['active_maps'] = count(array_filter($m['maps'], fn($id) => isset($on_maps[(int)$id])));
    }
    unset($m);
    out(['ok' => true, 'maps' => $data['maps'], 'modes' => $data['modes']]);
}

if ($action === 'rules_set') {
    need('ADMIN');
    ensure_rules_schema($pdo);
    $kind = post_str('kind');
    $enabled = post_int('enabled') === 1 ? 1 : 0;
    $data = load_rules_data();
    if ($kind === 'mode') {
        $valid = array_map(fn($m) => (string)$m['code'], $data['modes']);
        $ids = array_values(array_filter(explode(',', post_str('ids')), fn($c) => in_array($c, $valid, true)));
        $st = $pdo->prepare("INSERT INTO game_modes (code, enabled) VALUES (?, ?) ON DUPLICATE KEY UPDATE enabled = VALUES(enabled)");
    } elseif ($kind === 'map') {
        $valid = array_map(fn($m) => (int)$m['id'], $data['maps']);
        $ids = array_values(array_filter(array_map('intval', explode(',', post_str('ids'))), fn($i) => in_array($i, $valid, true)));
        $st = $pdo->prepare("INSERT INTO game_maps (map_id, enabled) VALUES (?, ?) ON DUPLICATE KEY UPDATE enabled = VALUES(enabled)");
    } else {
        fail('Tipo inválido.');
    }
    if (!$ids) fail('No se indicó ningún modo o mapa válido.');
    $pdo->beginTransaction();
    foreach ($ids as $id) $st->execute([$id, $enabled]);
    $pdo->commit();
    record_audit_log($pdo, ($kind === 'mode' ? 'MODE_' : 'MAP_') . ($enabled ? 'ENABLE' : 'DISABLE'), 'MODOS_Y_MAPAS', 0, null,
        implode(',', array_slice($ids, 0, 30)), post_str('reason', 'Rotación de modos y mapas') ?: 'Rotación de modos y mapas');
    out(['ok' => true, 'changed' => count($ids)]);
}

// -------------------------------------------------------------
// AUDITORIA
// -------------------------------------------------------------
if ($action === 'audit_logs') {
    $search = trim($_GET['search'] ?? '');
    $sql = "SELECT * FROM admin_audit_logs";
    $params = [];
    if ($search !== '') {
        $sql .= " WHERE admin_username LIKE ? OR target_account LIKE ? OR action LIKE ? OR reason LIKE ?";
        $params = array_fill(0, 4, "%$search%");
    }
    $sql .= " ORDER BY id DESC LIMIT 200";
    $st = $pdo->prepare($sql);
    $st->execute($params);
    out(['ok' => true, 'logs' => $st->fetchAll()]);
}

// -------------------------------------------------------------
// CLANES
// -------------------------------------------------------------
if ($action === 'clans_list') {
    try {
        $st = $pdo->query("SELECT c.*, u.username AS leader_name, (SELECT COUNT(*) FROM clan_members WHERE clan_id = c.id) AS members_count FROM clans c LEFT JOIN users u ON u.id = c.leader_id ORDER BY c.id DESC");
        out(['ok' => true, 'clans' => $st->fetchAll()]);
    } catch (Exception $e) {
        out(['ok' => true, 'clans' => [], 'warning' => 'Tabla de clanes no disponible.']);
    }
}

fail('Acción no reconocida.');

} catch (Throwable $e) {
    if ($pdo->inTransaction()) $pdo->rollBack();
    fail('Error de base de datos: ' . $e->getMessage());
}
