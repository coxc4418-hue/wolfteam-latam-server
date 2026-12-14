<?php
// register.php - v1.6.34: registro de cuentas desde el launcher (POST user, pass, callsign).
// Crea la cuenta igual que el panel (admin/api.php account_create): mismo kit inicial, personajes
// y registro en la auditoria, asi que aparece en el panel como las demas.
// Sin limite de cuentas por IP durante la beta.
// Respuesta JSON: {"ok":true,"id":N} o {"ok":false,"error":"texto para el jugador"}.
header('Content-Type: application/json; charset=utf-8');

function fail($msg) { echo json_encode(['ok' => false, 'error' => $msg], JSON_UNESCAPED_UNICODE); exit; }

if (($_SERVER['REQUEST_METHOD'] ?? '') !== 'POST') fail('Metodo no permitido.');

try {
    $pdo = new PDO('mysql:host=127.0.0.1;dbname=wolfteam;charset=utf8mb4', 'wt', (getenv('WT_DB_PASS') ?: 'CHANGE_ME_MYSQL_PASS'),
        [PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION, PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC]);
} catch (PDOException $e) {
    fail('El servidor no esta disponible. Intenta mas tarde.');
}

$username = trim($_POST['user'] ?? '');
$password = $_POST['pass'] ?? '';
$callsign = trim($_POST['callsign'] ?? '');
$ip = $_SERVER['REMOTE_ADDR'] ?? '';

// mismas reglas que el panel (el juego no acepta otros caracteres)
if (!preg_match('/^[A-Za-z0-9_]{3,16}$/', $username)) fail('El usuario debe tener de 3 a 16 letras, numeros o _ (sin espacios).');
if (!preg_match('/^[A-Za-z0-9_]{2,12}$/', $callsign)) fail('El apodo debe tener de 2 a 12 letras, numeros o _ (sin espacios, tildes ni simbolos).');
if (!preg_match('/^[\x21-\x7E]{4,32}$/', $password)) fail('La contrasena debe tener de 4 a 32 caracteres, sin espacios ni tildes.');
if (strcasecmp($username, $password) === 0) fail('La contrasena no puede ser igual al usuario.');

// v1.6.34b: SIN limite de cuentas por IP (fase de pruebas, pedido del dueño). Se sigue anotando la IP en
// register_log por si hay que volver a limitar: contar filas de la IP en las ultimas 24 h y cortar aqui.
$pdo->exec("CREATE TABLE IF NOT EXISTS register_log (id INT AUTO_INCREMENT PRIMARY KEY, ip VARCHAR(45) NOT NULL,
            user_id INT NOT NULL, created_at DATETIME DEFAULT CURRENT_TIMESTAMP, KEY (ip, created_at))");

$dupe = $pdo->prepare("SELECT username FROM users WHERE username = ? OR callsign = ?");
$dupe->execute([$username, $callsign]);
if ($d = $dupe->fetch()) fail(strcasecmp($d['username'], $username) === 0 ? 'Ese usuario ya existe. Elige otro.' : 'Ese apodo ya esta en uso. Elige otro.');

try {
    $pdo->beginTransaction();
    // rango inicial Sargento Junior (Sergeant 1 = level 48, 30.000 GP), 50.000 oro, 30.000 cash
    $pdo->prepare("INSERT INTO users (username, password, callsign, level, gold, cash, gp, wc, status, last_ip) VALUES (?, ?, ?, 48, 50000, 30000, 30000, 0, 1, ?)")
        ->execute([$username, $password, $callsign, $ip]);
    $id = (int)$pdo->lastInsertId();
    $pdo->prepare("INSERT INTO inventory (user_id, item_id, type, upgrade, expiry) VALUES (?, 1001, 0, 0, 'permanent'), (?, 2001, 0, 0, 'permanent'), (?, 3001, 0, 0, 'permanent'), (?, 9001, 0, 0, 'permanent'), (?, 30005, 1, 0, 'permanent'), (?, 30006, 1, 0, 'permanent')")
        ->execute(array_fill(0, 6, $id));
    $pdo->prepare("INSERT INTO char_slots (user_id, slot, char_id) VALUES (?, 8, 30005), (?, 10, 30006)")->execute([$id, $id]);
    $pdo->prepare("INSERT INTO character_loadout (user_id, red_char_id, blue_char_id) VALUES (?, 30006, 30005)")->execute([$id]);
    $pdo->prepare("INSERT INTO register_log (ip, user_id) VALUES (?, ?)")->execute([$ip, $id]);
    $pdo->prepare("INSERT INTO admin_audit_logs (admin_id, admin_username, action, target_account, target_id, old_value, new_value, reason, ip_address)
                   VALUES (0, 'LAUNCHER', 'ACCOUNT_REGISTER', ?, ?, NULL, ?, 'Registro desde el launcher', ?)")
        ->execute([$username, $id, json_encode(['callsign' => $callsign, 'level' => 48, 'gp' => 30000, 'gold' => 50000, 'cash' => 30000]), $ip]);
    $pdo->commit();
} catch (PDOException $e) {
    if ($pdo->inTransaction()) $pdo->rollBack();
    if ($e->getCode() === '23000') fail('Ese usuario ya existe. Elige otro.');
    fail('No se pudo crear la cuenta. Intenta de nuevo.');
}

echo json_encode(['ok' => true, 'id' => $id]);
