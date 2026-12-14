<?php
// Modos y mapas activos (panel admin -> "Modos y mapas"). Lo consulta el servidor del juego
// (database/GameRules.java) al crear una sala o cambiar sus reglas.
// Una sola linea (el servidor lee solo la primera):
//   M,<codigo modo>,<1|0>,<mapas compatibles separados por |>,<nombre>;  ...  P,<id mapa>,<1|0>,<nombre>;  ...  fin
// Sin filas en la base de datos = todo activo (como el juego original).
if (!in_array($_SERVER['REMOTE_ADDR'] ?? '', ['127.0.0.1', '::1'], true)) {
    http_response_code(403);
    exit('forbidden');
}
header('Content-Type: text/plain; charset=utf-8');
header('Cache-Control: no-store');
require __DIR__ . '/../admin/config.php';
$data = json_decode(@file_get_contents(__DIR__ . '/../admin/game_rules.json'), true);
if (!$data || empty($pdo)) exit("fin\n");

$off_modes = [];
$off_maps = [];
try {
    foreach ($pdo->query("SELECT code, enabled FROM game_modes") as $r) $off_modes[(string)$r['code']] = (int)$r['enabled'] === 0;
    foreach ($pdo->query("SELECT map_id, enabled FROM game_maps") as $r) $off_maps[(int)$r['map_id']] = (int)$r['enabled'] === 0;
} catch (Throwable $e) {
    exit("fin\n");   // tablas aun no creadas (panel nunca abierto): todo activo
}
$clean = fn($s) => str_replace([',', ';', '|', "\n", "\r"], ' ', $s);
$out = [];
foreach ($data['modes'] as $m) {
    $c = (string)$m['code'];
    $out[] = 'M,' . $c . ',' . (empty($off_modes[$c]) ? 1 : 0) . ',' . implode('|', $m['maps']) . ',' . $clean($m['name']);
}
foreach ($data['maps'] as $m) {
    $out[] = 'P,' . (int)$m['id'] . ',' . (empty($off_maps[(int)$m['id']]) ? 1 : 0) . ',' . $clean($m['name']);
}
$out[] = 'fin';
echo implode(';', $out) . "\n";
