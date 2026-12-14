<?php
// v1.6.27: items que se venden en la WC Shop (la del juego original + los que el panel movio).
// El cliente manda el mismo codigo de moneda (4) en la Item Shop (oro) y en la WC Shop, asi que el
// servidor del juego (database/ShopStores.java) usa esta lista para cobrar en WC y no en oro.
// Una sola linea: codigo;codigo;...;fin   (?modo=moneda: codigo:g|c|w;...;fin con la moneda de cada item)
if (!in_array($_SERVER['REMOTE_ADDR'] ?? '', ['127.0.0.1', '::1'], true)) {
    http_response_code(403);
    exit('forbidden');
}
header('Content-Type: text/plain; charset=utf-8');
header('Cache-Control: no-store');
require __DIR__ . '/../admin/config.php';
$wc = [];
$cur = [];   // v1.6.28: currency of every shop item: g = gold, c = cash, w = wc
foreach ((json_decode(@file_get_contents(__DIR__ . '/../admin/catalog.json'), true) ?: []) as $it) {
    $st = $it['store'] ?? '';
    if ($st === 'wc') $wc[(int)$it['id']] = true;
    if ($st === 'item' && empty($it['price_gold']) && !empty($it['price_wc'])) $st = 'wc';   // Item Shop item priced in WC
    if (in_array($st, ['item', 'cash', 'wc'], true)) $cur[(int)$it['id']] = ['item' => 'g', 'cash' => 'c', 'wc' => 'w'][$st];
}
if (!empty($pdo)) {
    try {
        foreach ($pdo->query("SELECT item_id, store FROM shop_items WHERE store IS NOT NULL") as $r) {
            $id = (int)$r['item_id'];
            if ($r['store'] === 'wc') $wc[$id] = true;
            elseif ($r['store'] === 'item' || $r['store'] === 'cash') unset($wc[$id]);
            if (isset(['item' => 1, 'cash' => 1, 'wc' => 1][$r['store']])) $cur[$id] = ['item' => 'g', 'cash' => 'c', 'wc' => 'w'][$r['store']];
        }
    } catch (Throwable $e) { }
}
if (($_GET['modo'] ?? '') === 'moneda') {
    // codigo:g|c|w;...;fin  (el servidor cobra en esta moneda, no en la que diga el cliente)
    ksort($cur);
    $out = [];
    foreach ($cur as $id => $c) $out[] = $id . ':' . $c;
    echo implode(';', $out) . ";fin\n";
    exit;
}
ksort($wc);
echo implode(';', array_keys($wc)) . ";fin\n";
