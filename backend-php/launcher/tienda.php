<?php
// Lista de la tienda para el launcher de los jugadores (solo lectura, publica).
// Formato de texto:
//   default=1          1 = items sin configurar como el juego original, 0 = ocultos
//   codigo;1|0         items configurados en el panel (1 = a la venta, 0 = oculto)
// El launcher aplica esto a la tienda del cliente antes de abrir el juego.
header('Content-Type: text/plain; charset=utf-8');
header('Cache-Control: no-store');
require __DIR__ . '/../admin/config.php';
if (!$pdo) { http_response_code(503); exit("error=db\n"); }
$def = '1';
try {
    $st = $pdo->query("SELECT value FROM server_settings WHERE name='shop_default_enabled'");
    $v = $st ? $st->fetchColumn() : false;
    if ($v !== false) $def = ($v === '1') ? '1' : '0';
} catch (Throwable $e) { }
echo "default=$def\n";
try {
    foreach ($pdo->query("SELECT item_id, enabled FROM shop_items ORDER BY item_id") as $r) {
        echo (int)$r['item_id'] . ';' . ((int)$r['enabled'] === 1 ? '1' : '0') . "\n";
    }
} catch (Throwable $e) { }
// v1.6.27: tienda elegida en el panel. t=codigo;item|wc|-;precio  (- = la tienda original del juego,
// precio 0 = el original). Los launchers anteriores ignoran estas lineas.
try {
    foreach ($pdo->query("SELECT item_id, store, price FROM shop_items WHERE store IS NOT NULL OR price IS NOT NULL ORDER BY item_id") as $r) {
        $s = in_array($r['store'], ['item', 'wc', 'cash'], true) ? $r['store'] : '-';
        echo 't=' . (int)$r['item_id'] . ';' . $s . ';' . max(0, (int)$r['price']) . "\n";
    }
} catch (Throwable $e) { }
echo "fin\n";
