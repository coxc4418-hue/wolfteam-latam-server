<?php
header('Content-Type: application/json');

$host = '127.0.0.1';
$db   = 'wolfteam';
$user = 'wt';
$pass = (getenv('WT_DB_PASS') ?: 'CHANGE_ME_MYSQL_PASS');

try {
    $pdo = new PDO(
        "mysql:host=$host;dbname=$db;charset=utf8",
        $user,
        $pass,
        [
            PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION
        ]
    );
} catch (PDOException $e) {
    echo json_encode([
        "ok" => false,
        "error" => "Database error"
    ]);
    exit;
}

$username = $_POST["user"] ?? "";
$password = $_POST["pass"] ?? "";

try {
    $stmt = $pdo->prepare("SELECT id FROM users WHERE username=? AND password=? AND status=1");
    $stmt->execute([$username, $password]);
} catch (PDOException $e) {
    // Old database without the status column: plain check as before.
    $stmt = $pdo->prepare("SELECT id FROM users WHERE username=? AND password=?");
    $stmt->execute([$username, $password]);
}

$row = $stmt->fetch(PDO::FETCH_ASSOC);

if (!$row) {
    // v1.6.35: mensaje claro en espanol (antes "Invalid login."); avisa si la cuenta esta bloqueada
    $msg = "Usuario o contrasena incorrectos.";
    try {
        $b = $pdo->prepare("SELECT status FROM users WHERE username=? AND password=?");
        $b->execute([$username, $password]);
        $st = $b->fetchColumn();
        if ($st !== false && (int)$st === 0) $msg = "Tu cuenta esta bloqueada. Contacta al administrador.";
    } catch (PDOException $e) { }
    echo json_encode([
        "ok" => false,
        "error" => $msg
    ]);
    exit;
}

$pdo->prepare("UPDATE users SET last_login=NOW() WHERE id=?")->execute([$row["id"]]);

echo json_encode([
    "ok"    => true,
    "ip"    => "127.0.0.1",
    "port"  => "40706",
    "token" => strtoupper(bin2hex(random_bytes(16)))
]);