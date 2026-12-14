<?php
// ============================================================
// WolfTeam Private Server 2009-2010 - Admin Panel Configuration
// ============================================================

session_start();

$db_host = getenv('WT_DB_HOST') ?: '127.0.0.1';
$db_name = getenv('WT_DB_NAME') ?: 'wolfteam';
$db_user = getenv('WT_DB_USER') ?: 'root';
$db_pass = getenv('WT_DB_PASS') !== false ? getenv('WT_DB_PASS') : '';
$db_port = getenv('WT_DB_PORT') ?: '3306';

// Read config.ini if present
if (file_exists(__DIR__ . '/config.ini')) {
    $ini = parse_ini_file(__DIR__ . '/config.ini', true);
    if (!empty($ini['database'])) {
        $db_host = $ini['database']['host'] ?? $db_host;
        $db_name = $ini['database']['name'] ?? $db_name;
        $db_user = $ini['database']['user'] ?? $db_user;
        $db_pass = $ini['database']['pass'] ?? $db_pass;
        $db_port = $ini['database']['port'] ?? $db_port;
    }
}

try {
    $pdo = new PDO(
        "mysql:host=$db_host;port=$db_port;dbname=$db_name;charset=utf8mb4",
        $db_user,
        $db_pass,
        [
            PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
            PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
            PDO::ATTR_EMULATE_PREPARES => false
        ]
    );
} catch (PDOException $e) {
    // If running in standalone mode or DB not connected yet, capture error gracefully
    $pdo = null;
    $db_connection_error = $e->getMessage();
}

/**
 * Log administrative action to immutable audit log table
 */
function record_audit_log($pdo, $action, $target_account, $target_id, $old_val, $new_val, $reason) {
    if (!$pdo) return false;
    $admin_id = $_SESSION['admin_user']['id'] ?? 0;
    $admin_user = $_SESSION['admin_user']['username'] ?? 'SYSTEM';
    $ip = $_SERVER['REMOTE_ADDR'] ?? '127.0.0.1';

    $stmt = $pdo->prepare("
        INSERT INTO admin_audit_logs (admin_id, admin_username, action, target_account, target_id, old_value, new_value, reason, ip_address)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
    ");
    return $stmt->execute([
        $admin_id,
        $admin_user,
        $action,
        $target_account,
        $target_id,
        is_array($old_val) ? json_encode($old_val) : (string)$old_val,
        is_array($new_val) ? json_encode($new_val) : (string)$new_val,
        $reason,
        $ip
    ]);
}

/**
 * Check RBAC role permission
 */
function check_permission($required_role = 'MODERATOR') {
    if (empty($_SESSION['admin_user'])) {
        return false;
    }
    $role = strtoupper(trim($_SESSION['admin_user']['role'] ?? ''));
    if ($role === 'SUPERADMIN') return true;
    if ($required_role === 'ADMIN' && in_array($role, ['ADMIN', 'SUPERADMIN'])) return true;
    if ($required_role === 'MODERATOR') return in_array($role, ['SUPERADMIN', 'ADMIN', 'MODERATOR']);
    return false;
}
