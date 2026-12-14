<?php
// users.php - WolfTeam Private Server PHP API
// Handles all requests from wtserver Users.java
// Place at: http://localhost/wolfteam/users.php

// Solo el servidor del juego (Java, en esta misma maquina) puede usar este archivo.
// Antes cualquiera en internet podia llamar req=addpoints / additem / purchase y darse oro o items.
if (!in_array($_SERVER['REMOTE_ADDR'] ?? '', ['127.0.0.1', '::1'], true)) {
    http_response_code(403);
    exit('forbidden');
}

$host = '127.0.0.1';
$db   = 'wolfteam';
$user = 'wt';
$pass = (getenv('WT_DB_PASS') ?: 'CHANGE_ME_MYSQL_PASS');

try {
    $pdo = new PDO("mysql:host=$host;dbname=$db;charset=utf8", $user, $pass);
    $pdo->setAttribute(PDO::ATTR_ERRMODE, PDO::ERRMODE_EXCEPTION);
} catch (PDOException $e) {
    die('-1');
}

$req = $_GET['req'] ?? '';

function shop_item_allowed($pdo, $item_id) {
    try {
        $st = $pdo->prepare("SELECT enabled FROM shop_items WHERE item_id=?");
        $st->execute([$item_id]);
        $v = $st->fetchColumn();
        if ($v !== false) return intval($v) === 1;
        $st = $pdo->query("SELECT value FROM server_settings WHERE name='shop_default_enabled'");
        $d = $st->fetchColumn();
        return $d === false || $d === '1';
    } catch (Throwable $e) {
        return true;
    }
}

// --------------------------------------------------
// req=login  ->  returns user_id or -1 on fail
// --------------------------------------------------

// v1.6.48: same list as ItemListAck.COUNT_RANGES (shopdata byte 61 == 1)
function wt_is_count_item($c) {
    foreach ([[10011,10014],[10019,10024],[10026,10026],[10032,10037],[10039,10039],[10046,10046],[10050,10064],
              [14021,14022],[15001,15114],[17001,17019],[19001,19002],[19501,19502]] as $r)
        if ($c >= $r[0] && $c <= $r[1]) return true;
    return false;
}


// v1.6.48: gift box (REGALOS) ------------------------------------------------------------
function wt_gift_table($pdo) {
    $pdo->exec("CREATE TABLE IF NOT EXISTS gifts (id INT AUTO_INCREMENT PRIMARY KEY, user_id INT NOT NULL,
        item_id INT NOT NULL, days INT NOT NULL DEFAULT 0, qty INT NOT NULL DEFAULT 1, sender VARCHAR(32) NOT NULL DEFAULT '',
        created_at DATETIME DEFAULT CURRENT_TIMESTAMP, INDEX(user_id))");
}
/** gives an item to the inventory like a box prize: count items add units, timed items extend, 0 days = permanent */
function wt_give_item($pdo, $id, $item, $days, $qty) {
    $type = ($item >= 30000 && $item <= 30999) ? 1 : 0;
    $ex = $pdo->prepare("SELECT id, expiry FROM inventory WHERE user_id=? AND item_id=? ORDER BY id LIMIT 1");
    $ex->execute([$id, $item]);
    $have = $ex->fetch(PDO::FETCH_ASSOC);
    if (wt_is_count_item($item)) {
        if ($have) $pdo->prepare("UPDATE inventory SET quantity=GREATEST(quantity,1)+?, expiry='permanent' WHERE id=?")->execute([$qty, $have['id']]);
        else $pdo->prepare("INSERT INTO inventory (user_id,item_id,type,upgrade,expiry,quantity) VALUES (?,?,?,0,'permanent',?)")->execute([$id, $item, $type, $qty]);
        return 'permanent';
    }
    if ($have && $have['expiry'] === 'permanent') return 'permanent';
    if ($days <= 0) {
        if ($have) $pdo->prepare("UPDATE inventory SET expiry='permanent' WHERE id=?")->execute([$have['id']]);
        else $pdo->prepare("INSERT INTO inventory (user_id,item_id,type,upgrade,expiry) VALUES (?,?,?,0,'permanent')")->execute([$id, $item, $type]);
        return 'permanent';
    }
    $base = time();
    if ($have && preg_match('/^\d{14}$/', $have['expiry'])) {
        $t = DateTime::createFromFormat('YmdHis', $have['expiry']);
        if ($t && $t->getTimestamp() > $base) $base = $t->getTimestamp();
    }
    $exp = date('YmdHis', $base + $days * 86400);
    if ($have) $pdo->prepare("UPDATE inventory SET expiry=? WHERE id=?")->execute([$exp, $have['id']]);
    else $pdo->prepare("INSERT INTO inventory (user_id,item_id,type,upgrade,expiry) VALUES (?,?,?,0,?)")->execute([$id, $item, $type, $exp]);
    return $exp;
}
if (in_array($req, ['giftadd', 'giftcount', 'giftlist', 'giftuse', 'giftget', 'purchase', 'openbox'], true)) wt_gift_table($pdo);

if ($req === 'login') {
    $name     = $_GET['name']     ?? '';
    $password = $_GET['password'] ?? '';

    // NOTE: Password is NOT checked here because the WolfTeam game client sends an
    // ENCRYPTED password blob (not plaintext). The launcher (api/login.php) handles
    // plaintext authentication separately. For the game server, username-only lookup
    // is the expected behaviour for this protocol version.
    // status: 1 = activa. Cuentas bloqueadas desde el panel (0) o desactivadas (2) no entran.
    try {
        $stmt = $pdo->prepare("SELECT id FROM users WHERE username=? AND status=1");
        $stmt->execute([$name]);
    } catch (PDOException $e) {
        // Old database without the status column (panel never opened yet): plain lookup as before.
        $stmt = $pdo->prepare("SELECT id FROM users WHERE username=?");
        $stmt->execute([$name]);
    }
    $row = $stmt->fetch(PDO::FETCH_ASSOC);

    if ($row) {
        $pdo->prepare("UPDATE users SET last_login=NOW() WHERE id=?")->execute([$row['id']]);
        echo $row['id'];
    } else {
        echo '-1';
    }
}

// --------------------------------------------------
// req=get  ->  returns callsign;level;gp;gold;wc;cash;kill;death
// --------------------------------------------------
elseif ($req === 'get') {
    $id = intval($_GET['id'] ?? 0);
    // v1.6.36: + kills by headshot / special weapon / wolf (users.hs_kill, sw_kill, wolf_kill)

    $stmt = $pdo->prepare("SELECT callsign,level,gp,gold,wc,cash,`kill`,`death`,`win`,`lose`,hs_kill,sw_kill,wolf_kill FROM users WHERE id=?");
    $stmt->execute([$id]);
    $row = $stmt->fetch(PDO::FETCH_ASSOC);

    if ($row) {
        echo implode(';', $row);
    } else {
        echo '-1';
    }
}

// --------------------------------------------------
// v1.6.36: req=idbyname&who=  -> id of an account by login name or call sign (-1 if none)
// --------------------------------------------------
elseif ($req === 'idbyname') {
    $who = $_GET['who'] ?? '';
    $st = $pdo->prepare("SELECT id FROM users WHERE username=? OR callsign=? ORDER BY (username=?) DESC LIMIT 1");
    $st->execute([$who, $who, $who]);
    $v = $st->fetchColumn();
    echo $v === false ? '-1' : intval($v);
}

// --------------------------------------------------
// v1.6.36: Power User settings (chat colour + adorned call sign). req=puget&id= -> "color;nick" (color -1 = default)
//          req=puset&id=&color=&nick=  (nick = UTF-8, max 24 chars)
// --------------------------------------------------
elseif ($req === 'puget') {
    $st = $pdo->prepare("SELECT pu_color, pu_nick FROM users WHERE id=?");
    $st->execute([intval($_GET['id'] ?? 0)]);
    $r = $st->fetch(PDO::FETCH_ASSOC);
    echo $r ? intval($r['pu_color']) . ';' . str_replace(';', '', (string)$r['pu_nick']) : '-1;';
}
elseif ($req === 'puset') {
    $nick = mb_substr(str_replace(';', '', (string)($_GET['nick'] ?? '')), 0, 24, 'UTF-8');
    $pdo->prepare("UPDATE users SET pu_color=?, pu_nick=? WHERE id=?")
        ->execute([intval($_GET['color'] ?? -1), $nick, intval($_GET['id'] ?? 0)]);
    echo 'ok';
}

// --------------------------------------------------
// v1.6.36: req=statkill&id=&hs=&sw=&wolf=  -> add headshot / special weapon / wolf kills
// --------------------------------------------------
elseif ($req === 'statkill') {
    $id = intval($_GET['id'] ?? 0);
    $hs = max(0, min(500, intval($_GET['hs'] ?? 0)));
    $sw = max(0, min(500, intval($_GET['sw'] ?? 0)));
    $wolf = max(0, min(500, intval($_GET['wolf'] ?? 0)));
    $pdo->prepare("UPDATE users SET hs_kill=hs_kill+?, sw_kill=sw_kill+?, wolf_kill=wolf_kill+? WHERE id=?")->execute([$hs, $sw, $wolf, $id]);
    echo 'ok';
}

// --------------------------------------------------
// req=getitem  ->  returns item_id;type;upgrade;expiry; (repeating)
// --------------------------------------------------
elseif ($req === 'getitem') {
    $id = intval($_GET['id'] ?? 0);

    // v1.6.41: items whose time ran out are removed (they stayed in the inventory forever) and unequipped
    // unless the player still has another, valid unit of the same item.
    $now = date('YmdHis');
    $old = $pdo->prepare("SELECT id, item_id FROM inventory WHERE user_id=? AND expiry REGEXP '^[0-9]{14}$' AND expiry < ?");
    $old->execute([$id, $now]);
    foreach ($old->fetchAll(PDO::FETCH_ASSOC) as $o) {
        $pdo->prepare("DELETE FROM inventory WHERE id=?")->execute([$o['id']]);
        $left = $pdo->prepare("SELECT COUNT(*) FROM inventory WHERE user_id=? AND item_id=?");
        $left->execute([$id, $o['item_id']]);
        if (intval($left->fetchColumn()) === 0)
            $pdo->prepare("UPDATE equipment SET item_id=0 WHERE user_id=? AND item_id=?")->execute([$id, 2000000000 + intval($o['item_id'])]);
    }

    $stmt = $pdo->prepare("SELECT item_id,type,upgrade,expiry,quantity FROM inventory WHERE user_id=? ORDER BY id ASC");
    $stmt->execute([$id]);
    $rows = $stmt->fetchAll(PDO::FETCH_ASSOC);
    $withQty = isset($_GET['q']);   // v1.6.48: the game server asks for the units too (boxes, kits...)

    $parts = [];
    foreach ($rows as $row) {
        $parts[] = $row['item_id'] . ';' . $row['type'] . ';' . $row['upgrade'] . ';' . $row['expiry']
            . ($withQty ? ';' . max(1, intval($row['quantity'])) : '');
    }
    echo implode(';', $parts);
}

// --------------------------------------------------
// req=additem  ->  adds item to inventory
// --------------------------------------------------
elseif ($req === 'additem') {
    $id      = intval($_GET['id']   ?? 0);
    $item_id = intval($_GET['item_id'] ?? 0);
    $type    = intval($_GET['type'] ?? 0);

    $stmt = $pdo->prepare("INSERT INTO inventory (user_id, item_id, type, upgrade, expiry) VALUES (?,?,?,0,'permanent')");
    $stmt->execute([$id, $item_id, $type]);
    echo '1';
}

// --------------------------------------------------
// req=purchase -> atomically debits the selected currency and grants the
// item/account entitlement. Wire currency codes observed in 0x1404 are:
// 1=AP(cash), 2=WC, 4=Gold.
// --------------------------------------------------
elseif ($req === 'purchase') {
    $id       = intval($_GET['id'] ?? 0);
    $item_id  = intval($_GET['item_id'] ?? 0);
    $type     = intval($_GET['type'] ?? 0);
    $days     = intval($_GET['days'] ?? 0);
    $currency = intval($_GET['currency'] ?? 0);
    $priceRaw = $_GET['price'] ?? '';

    $currencyColumns = [1 => 'cash', 2 => 'wc', 4 => 'gold'];
    if ($id < 1 || $item_id < 1 || $days < 0 || $days > 3650
            || !isset($currencyColumns[$currency])
            || !preg_match('/^[0-9]{1,10}$/', $priceRaw)) {
        echo '0;invalid-request';
    } else {
        $price = intval($priceRaw);
        $column = $currencyColumns[$currency];
        $isPowerSlot = ($item_id >= 10050 && $item_id <= 10059);
        $isWeaponSlot = ($item_id >= 10061 && $item_id <= 10064);
        $expiry = $days === 0
            ? '20991231235959'
            : (new DateTimeImmutable('now'))->modify('+' . $days . ' days')->format('YmdHis');

        $pdo->beginTransaction();
        try {
            $stmt = $pdo->prepare("SELECT gold,wc,cash FROM users WHERE id=? FOR UPDATE");
            $stmt->execute([$id]);
            $balance = $stmt->fetch(PDO::FETCH_ASSOC);
            if (!$balance) {
                throw new RuntimeException('user-not-found');
            }

            // Permanent account upgrades cannot be bought/charged twice.
            if ($isPowerSlot) {
                $slot = $item_id - 10049;
                $owned = $pdo->prepare("SELECT 1 FROM power_slots WHERE user_id=? AND slot=?");
                $owned->execute([$id, $slot]);
                if ($owned->fetchColumn()) throw new RuntimeException('already-owned');
            } elseif ($isWeaponSlot) {
                $set = $item_id - 10061;
                $owned = $pdo->prepare("SELECT 1 FROM weapon_slot_extensions WHERE user_id=? AND set_index=?");
                $owned->execute([$id, $set]);
                if ($owned->fetchColumn()) throw new RuntimeException('already-owned');
            }

            // Tienda controlada desde el panel (tabla shop_items + server_settings.shop_default_enabled).
            // Si las tablas aun no existen (panel nunca abierto) todo queda a la venta, como antes.
            if (!shop_item_allowed($pdo, $item_id)) {
                throw new RuntimeException('item-disabled');
            }

            if ($price < 0 || intval($balance[$column]) < $price) {
                throw new RuntimeException('insufficient-funds');
            }
            $stmt = $pdo->prepare("UPDATE users SET `$column`=`$column`-? WHERE id=?");
            $stmt->execute([$price, $id]);

            if ($isPowerSlot) {
                $slot = $item_id - 10049;
                $stmt = $pdo->prepare("INSERT INTO power_slots (user_id,slot) VALUES (?,?)");
                $stmt->execute([$id, $slot]);
            } elseif ($isWeaponSlot) {
                $set = $item_id - 10061;
                $stmt = $pdo->prepare("INSERT INTO weapon_slot_extensions (user_id,set_index) VALUES (?,?)");
                $stmt->execute([$id, $set]);
            } else {
                // v1.6.9: buying a timed item you already own EXTENDS it (before, a second row was
                // inserted, the game only shows the latest one, so the extra days/coins were lost).
                $extended = false;
                // v1.6.48: gift box. Packages and boxes bought in the shop go to the gift box (REGALOS),
                // the player takes them from there (USE) when he wants: the inventory no longer fills up.
                if (!empty($_GET['gift'])) {
                    $isCnt = wt_is_count_item($item_id);
                    $pdo->prepare("INSERT INTO gifts (user_id,item_id,days,qty,sender) VALUES (?,?,?,?,?)")
                        ->execute([$id, $item_id, $isCnt ? 0 : $days, $isCnt ? max(1, $days) : 1, 'TIENDA']);
                    $expiry = '20991231235959';
                    $extended = true;
                }
                // v1.6.48: count items (boxes, kits, tickets...: shopdata byte 61 == 1). The shop sends the
                // NUMBER OF UNITS in the days field; it was stored as N days of ONE unit, so buying 10 boxes
                // gave one box that expired (and was deleted) after N days.
                if (!$extended && wt_is_count_item($item_id)) {
                    $units = max(1, $days);
                    $expiry = '20991231235959';
                    $ex = $pdo->prepare("SELECT id FROM inventory WHERE user_id=? AND item_id=? ORDER BY id LIMIT 1");
                    $ex->execute([$id, $item_id]);
                    $rid = $ex->fetchColumn();
                    if ($rid) $pdo->prepare("UPDATE inventory SET quantity=GREATEST(quantity,1)+?, expiry='permanent' WHERE id=?")->execute([$units, $rid]);
                    else $pdo->prepare("INSERT INTO inventory (user_id,item_id,type,upgrade,expiry,quantity) VALUES (?,?,?,0,'permanent',?)")->execute([$id, $item_id, $type, $units]);
                    $extended = true;
                }
                if ($days > 0 && !$extended) {
                    $ex = $pdo->prepare("SELECT id, expiry FROM inventory WHERE user_id=? AND item_id=? AND expiry REGEXP '^[0-9]{14}$' AND expiry < '20990101000000' ORDER BY expiry DESC LIMIT 1");
                    $ex->execute([$id, $item_id]);
                    $row = $ex->fetch(PDO::FETCH_ASSOC);
                    if ($row) {
                        $base = DateTimeImmutable::createFromFormat('YmdHis', $row['expiry']);
                        $now  = new DateTimeImmutable('now');
                        if (!$base || $base < $now) $base = $now;
                        $expiry = $base->modify('+' . $days . ' days')->format('YmdHis');
                        $pdo->prepare("UPDATE inventory SET expiry=? WHERE id=?")->execute([$expiry, $row['id']]);
                        $extended = true;
                    }
                }
                if (!$extended) {
                    $stmt = $pdo->prepare("INSERT INTO inventory (user_id,item_id,type,upgrade,expiry) VALUES (?,?,?,0,?)");
                    $stmt->execute([$id, $item_id, $type, $expiry]);
                }
            }

            $stmt = $pdo->prepare("SELECT gold,wc,cash FROM users WHERE id=?");
            $stmt->execute([$id]);
            $after = $stmt->fetch(PDO::FETCH_ASSOC);
            $pdo->commit();
            echo '1;' . $expiry . ';' . $after['gold'] . ';' . $after['wc'] . ';' . $after['cash'];
        } catch (Throwable $e) {
            if ($pdo->inTransaction()) $pdo->rollBack();
            echo '0;' . $e->getMessage();
        }
    }
}

// --------------------------------------------------
// req=unlockpowerslot -> persists an immediate Power Slot activation.
// Item codes 10050..10059 are one-time account entitlements and must never
// be inserted into inventory as ordinary EX items.
// --------------------------------------------------
elseif ($req === 'unlockpowerslot') {
    $id   = intval($_GET['id'] ?? 0);
    $slot = intval($_GET['slot'] ?? 0);
    if ($id < 1 || $slot < 1 || $slot > 10) {
        echo '0';
    } else {
        $stmt = $pdo->prepare("INSERT IGNORE INTO power_slots (user_id, slot) VALUES (?,?)");
        $stmt->execute([$id, $slot]);
        echo '1';
    }
}

// --------------------------------------------------
// req=getpowerslots -> returns unlocked positions as 1;2;... .
// The binary response encoder deliberately consumes these flags only after
// its field offsets have been verified from the client handler.
// --------------------------------------------------
elseif ($req === 'getpowerslots') {
    $id = intval($_GET['id'] ?? 0);
    $stmt = $pdo->prepare("SELECT slot FROM power_slots WHERE user_id=? ORDER BY slot ASC");
    $stmt->execute([$id]);
    echo implode(';', $stmt->fetchAll(PDO::FETCH_COLUMN));
}

// Synchronize the client-visible EX-item projection of account slot upgrades.
// The entitlement tables remain authoritative.  WolfTeam rebuilds the lock
// widgets from these inventory rows after login, so deleting them causes the
// shop to say "Possessing" while the equipment page locks the slots again.
// Rebuild the small projection atomically to remove old duplicates safely.
elseif ($req === 'syncslotvouchers') {
    $id = intval($_GET['id'] ?? 0);
    if ($id < 1) {
        echo '0';
    } else {
        $pdo->beginTransaction();
        try {
            $stmt = $pdo->prepare("DELETE FROM inventory WHERE user_id=? AND item_id BETWEEN 10050 AND 10064");
            $stmt->execute([$id]);

            $stmt = $pdo->prepare("
                INSERT INTO inventory (user_id, item_id, type, upgrade, expiry)
                SELECT user_id, 10049 + slot, 0, 0, 'permanent'
                FROM power_slots WHERE user_id=? ORDER BY slot
            ");
            $stmt->execute([$id]);

            $stmt = $pdo->prepare("
                INSERT INTO inventory (user_id, item_id, type, upgrade, expiry)
                SELECT user_id, 10061 + set_index, 0, 0, 'permanent'
                FROM weapon_slot_extensions WHERE user_id=? ORDER BY set_index
            ");
            $stmt->execute([$id]);
            $pdo->commit();
            echo '1';
        } catch (Throwable $e) {
            if ($pdo->inTransaction()) $pdo->rollBack();
            echo '0';
        }
    }
}

// Compatibility for an older server binary.  Do not delete the projection.
elseif ($req === 'cleanslotvouchers') {
    $id = intval($_GET['id'] ?? 0);
    if ($id < 1) {
        echo '0';
    } else {
        $_GET['req'] = 'syncslotvouchers';
        $pdo->beginTransaction();
        try {
            $stmt = $pdo->prepare("DELETE FROM inventory WHERE user_id=? AND item_id BETWEEN 10050 AND 10064");
            $stmt->execute([$id]);
            $stmt = $pdo->prepare("INSERT INTO inventory (user_id,item_id,type,upgrade,expiry) SELECT user_id,10049+slot,0,0,'permanent' FROM power_slots WHERE user_id=? ORDER BY slot");
            $stmt->execute([$id]);
            $stmt = $pdo->prepare("INSERT INTO inventory (user_id,item_id,type,upgrade,expiry) SELECT user_id,10061+set_index,0,0,'permanent' FROM weapon_slot_extensions WHERE user_id=? ORDER BY set_index");
            $stmt->execute([$id]);
            $pdo->commit();
            echo '1';
        } catch (Throwable $e) {
            if ($pdo->inTransaction()) $pdo->rollBack();
            echo '0';
        }
    }
}

// --------------------------------------------------
// req=unlockweaponslot / getweaponslots -> four permanent main-weapon
// expansions: 10061=Standard, 10062=WP1, 10063=WP2, 10064=WP3.
// --------------------------------------------------
elseif ($req === 'unlockweaponslot') {
    $id  = intval($_GET['id'] ?? 0);
    $set = intval($_GET['set'] ?? -1);
    if ($id < 1 || $set < 0 || $set > 3) {
        echo '0';
    } else {
        $stmt = $pdo->prepare("INSERT IGNORE INTO weapon_slot_extensions (user_id, set_index) VALUES (?,?)");
        $stmt->execute([$id, $set]);
        echo '1';
    }
}

elseif ($req === 'getweaponslots') {
    $id = intval($_GET['id'] ?? 0);
    $stmt = $pdo->prepare("SELECT set_index FROM weapon_slot_extensions WHERE user_id=? ORDER BY set_index ASC");
    $stmt->execute([$id]);
    echo implode(';', $stmt->fetchAll(PDO::FETCH_COLUMN));
}

// --------------------------------------------------
// req=shophidden -> item codes to take off the in-game shop, "code;code;..."
// (admin panel: shop_items + server_settings.shop_default_enabled). shop_codes.txt holds every
// code the client's ShopData.dat lists, needed when the default is "blocked" (gradual release).
// The game server sends them to the client as "not on sale" (0x143F).
// --------------------------------------------------
elseif ($req === 'shophidden') {
    $hidden = [];
    try {
        $default = '1';
        $d = $pdo->query("SELECT value FROM server_settings WHERE name='shop_default_enabled'")->fetchColumn();
        if ($d !== false) $default = $d;
        $state = [];
        foreach ($pdo->query("SELECT item_id, enabled FROM shop_items") as $r) {
            $state[intval($r['item_id'])] = intval($r['enabled']);
        }
        $universe = [];
        $f = __DIR__ . '/shop_codes.txt';
        if (file_exists($f)) {
            foreach (file($f, FILE_IGNORE_NEW_LINES | FILE_SKIP_EMPTY_LINES) as $line) {
                $c = intval(trim($line));
                if ($c > 0) $universe[$c] = true;
            }
        }
        foreach ($universe as $c => $_) {
            $on = array_key_exists($c, $state) ? $state[$c] === 1 : $default === '1';
            if (!$on) $hidden[$c] = true;
        }
        foreach ($state as $c => $on) {
            if ($on === 0) $hidden[$c] = true;
        }
    } catch (Throwable $e) {
        // tables not created yet (panel never opened): nothing hidden
    }
    $codes = array_keys($hidden);
    sort($codes);
    echo implode(';', $codes);
}

// --------------------------------------------------
// req=equip  ->  sets a single equip slot
// field = slot name/number, value = item_id
// --------------------------------------------------
elseif ($req === 'equip') {
    $id    = intval($_GET['id']    ?? 0);
    $field = intval($_GET['field'] ?? 0);
    $value = intval($_GET['value'] ?? 0);

    // Upsert the slot
    $stmt = $pdo->prepare("
        INSERT INTO equipment (user_id, slot, item_id) VALUES (?,?,?)
        ON DUPLICATE KEY UPDATE item_id=?
    ");
    $stmt->execute([$id, $field, $value, $value]);
    echo '1';
}

// --------------------------------------------------
// req=equiplist  ->  returns 34 slot values separated by ;
// --------------------------------------------------
elseif ($req === 'equiplist') {
    $id = intval($_GET['id'] ?? 0);

    $stmt = $pdo->prepare("SELECT slot, item_id FROM equipment WHERE user_id=? ORDER BY slot ASC");
    $stmt->execute([$id]);
    $rows = $stmt->fetchAll(PDO::FETCH_ASSOC);

    // 0..23 = weapon presets, 24..33 = the ten persisted Power slots.
    $slots = array_fill(0, 34, 0);
    foreach ($rows as $row) {
        $slot = intval($row['slot']);
        if ($slot >= 0 && $slot < count($slots)) {
            $slots[$slot] = $row['item_id'];
        }
    }
    echo implode(';', $slots);
}

// --------------------------------------------------
// req=kill  ->  logs a kill and updates kill/death counts
// id = victim, value = killer
// --------------------------------------------------
elseif ($req === 'kill') {
    $victim_id = intval($_GET['id']    ?? 0);
    $killer_id = intval($_GET['value'] ?? 0);

    $pdo->prepare("INSERT INTO kill_log (killer_id, victim_id) VALUES (?,?)")->execute([$killer_id, $victim_id]);
    // `kill` is a reserved word in MySQL/MariaDB: without backticks this UPDATE failed and
    // no kill/death was ever counted.
    $pdo->prepare("UPDATE users SET `kill`=`kill`+1 WHERE id=?")->execute([$killer_id]);
    $pdo->prepare("UPDATE users SET `death`=`death`+1 WHERE id=?")->execute([$victim_id]);
    echo '1';
}

// --------------------------------------------------
// req=useitem  ->  v1.6.31: EX items used from the inventory (id = user, item = code, text = new name)
//   10011/10019 change call sign, 10012 reset kill/death, 10013/10026 reset win/lose, 10014 change pride name.
//   Consumes one unit of the item. Answer: ok|<new text>  or  err|<reason>
// --------------------------------------------------
elseif ($req === 'useitem') {
    $id = intval($_GET['id'] ?? 0);
    $item = intval($_GET['item'] ?? 0);
    $text = trim($_GET['text'] ?? '');
    $own = $pdo->prepare("SELECT id FROM inventory WHERE user_id=? AND item_id=? ORDER BY id LIMIT 1");
    $own->execute([$id, $item]);
    $row = $own->fetchColumn();
    if (!$row) { echo 'err|noitem'; exit; }
    $out = '';
    if ($item === 10011 || $item === 10019) {
        if (mb_strlen($text) < 2 || mb_strlen($text) > 12 || preg_match('/[^\p{L}\p{N}_\-\.\[\]]/u', $text)) { echo 'err|nombre'; exit; }
        $chk = $pdo->prepare("SELECT id FROM users WHERE callsign=? AND id<>?");
        $chk->execute([$text, $id]);
        if ($chk->fetchColumn()) { echo 'err|existe'; exit; }
        $pdo->prepare("UPDATE users SET callsign=? WHERE id=?")->execute([$text, $id]);
        $out = $text;
    } elseif ($item === 10012) {
        $pdo->prepare("UPDATE users SET `kill`=0, `death`=0 WHERE id=?")->execute([$id]);
    } elseif ($item === 10013 || $item === 10026) {
        $pdo->prepare("UPDATE users SET `win`=0, `lose`=0 WHERE id=?")->execute([$id]);
    } elseif ($item === 10014) {
        $m = $pdo->prepare("SELECT clan_id, `rank` FROM clan_members WHERE user_id=?");
        $m->execute([$id]);
        $mc = $m->fetch(PDO::FETCH_ASSOC);
        if (!$mc || intval($mc['rank']) !== 1) { echo 'err|lider'; exit; }
        if (mb_strlen($text) < 1 || mb_strlen($text) > 16) { echo 'err|nombre'; exit; }
        $chk = $pdo->prepare("SELECT id FROM clans WHERE name=? AND id<>?");
        $chk->execute([$text, $mc['clan_id']]);
        if ($chk->fetchColumn()) { echo 'err|existe'; exit; }
        $pdo->prepare("UPDATE clans SET name=? WHERE id=?")->execute([$text, $mc['clan_id']]);
        $out = $text;
    } elseif ($item >= 15001 && $item <= 15099) {
        // v1.6.41: Gold / WC / GP coupons. The amount is in the item name of the catalog ("30K Gold Coupon",
        // "700WC Coupon", "1500 GP Coupon"). They were "not usable" and the client dropped the connection.
        $name = '';
        $cat = @json_decode(@file_get_contents('/var/www/html/admin/catalog.json'), true);
        $list = isset($cat['items']) ? $cat['items'] : (is_array($cat) ? $cat : []);
        foreach ($list as $it) { if (is_array($it) && intval($it['id'] ?? 0) === $item) { $name = (string)($it['name'] ?? ''); break; } }
        if (!preg_match('/([0-9]+)\s*(K?)\s*(Gold|WC|GP)/i', $name, $mm)) { echo 'err|nousable'; exit; }
        $amount = intval($mm[1]) * (strtoupper($mm[2]) === 'K' ? 1000 : 1);
        $field = ['GOLD' => 'gold', 'WC' => 'wc', 'GP' => 'gp'][strtoupper($mm[3])];
        $pdo->prepare("UPDATE users SET `$field` = `$field` + ? WHERE id=?")->execute([$amount, $id]);
        $out = $amount . ' ' . strtoupper($mm[3]);
    } else {
        echo 'err|nousable'; exit;
    }
    $q = $pdo->prepare("SELECT quantity FROM inventory WHERE id=?");
    $q->execute([$row]);
    if (intval($q->fetchColumn()) > 1) $pdo->prepare("UPDATE inventory SET quantity=quantity-1 WHERE id=?")->execute([$row]);
    else $pdo->prepare("DELETE FROM inventory WHERE id=?")->execute([$row]);
    // v1.6.42: units left of that item (the game removes the item from its list when it is 0)
    $lq = $pdo->prepare("SELECT COALESCE(SUM(GREATEST(quantity,1)),0) FROM inventory WHERE user_id=? AND item_id=?");
    $lq->execute([$id, $item]);
    echo 'ok|' . $out . '|' . intval($lq->fetchColumn());
}

// --------------------------------------------------
// req=consume  ->  v1.6.46: spends one unit of an item (Full up kit...). Answers ok|<units left> or err|noitem
// --------------------------------------------------
elseif ($req === 'consume') {
    $id = intval($_GET['id'] ?? 0);
    $item = intval($_GET['item'] ?? 0);
    $own = $pdo->prepare("SELECT id, quantity FROM inventory WHERE user_id=? AND item_id=? ORDER BY id LIMIT 1");
    $own->execute([$id, $item]);
    $b = $own->fetch(PDO::FETCH_ASSOC);
    if (!$b) { echo 'err|noitem'; exit; }
    if (intval($b['quantity']) > 1) $pdo->prepare("UPDATE inventory SET quantity=quantity-1 WHERE id=?")->execute([$b['id']]);
    else $pdo->prepare("DELETE FROM inventory WHERE id=?")->execute([$b['id']]);
    $lq = $pdo->prepare("SELECT COALESCE(SUM(GREATEST(quantity,1)),0) FROM inventory WHERE user_id=? AND item_id=?");
    $lq->execute([$id, $item]);
    $left = intval($lq->fetchColumn());
    // Full up kit: the weapon gets 7 more days (the game says so). Answers ok|<left>|<new expiry>
    $ext = intval($_GET['extend'] ?? 0);
    $days = max(0, min(30, intval($_GET['days'] ?? 0)));
    $newexp = '';
    if ($ext > 0 && $days > 0) {
        $w = $pdo->prepare("SELECT id, expiry FROM inventory WHERE user_id=? AND item_id=? ORDER BY expiry DESC LIMIT 1");
        $w->execute([$id, $ext]);
        if ($wr = $w->fetch(PDO::FETCH_ASSOC)) {
            $cur = preg_replace('/[^0-9]/', '', (string)$wr['expiry']);
            if (strlen($cur) === 14) {
                $t = DateTime::createFromFormat('YmdHis', $cur);
                $now = new DateTime();
                if ($t < $now) $t = $now;
                $t->modify("+$days days");
                $newexp = $t->format('YmdHis');
                $pdo->prepare("UPDATE inventory SET expiry=? WHERE id=?")->execute([$newexp, $wr['id']]);
            }
        }
    }
    echo 'ok|' . $left . '|' . $newexp;
}

// v1.6.48: gift box ---------------------------------------------------------------------
elseif ($req === 'giftadd') {            // id, item, days, qty, sender
    $pdo->prepare("INSERT INTO gifts (user_id,item_id,days,qty,sender) VALUES (?,?,?,?,?)")
        ->execute([intval($_GET['id'] ?? 0), intval($_GET['item'] ?? 0), max(0, intval($_GET['days'] ?? 0)),
                   max(1, intval($_GET['qty'] ?? 1)), substr($_GET['sender'] ?? '', 0, 32)]);
    echo 'ok|' . $pdo->lastInsertId();
}
elseif ($req === 'giftcount') {
    $st = $pdo->prepare("SELECT COUNT(*) FROM gifts WHERE user_id=?");
    $st->execute([intval($_GET['id'] ?? 0)]);
    echo intval($st->fetchColumn());
}
elseif ($req === 'giftlist') {           // id, page, per -> total ; giftid|item|days|qty|sender|yyyy-mm-dd ; ...
    $id = intval($_GET['id'] ?? 0);
    $per = max(1, min(50, intval($_GET['per'] ?? 13)));
    $page = max(0, intval($_GET['page'] ?? 0));
    $st = $pdo->prepare("SELECT COUNT(*) FROM gifts WHERE user_id=?");
    $st->execute([$id]);
    $out = [intval($st->fetchColumn())];
    $st = $pdo->prepare("SELECT id,item_id,days,qty,sender,created_at FROM gifts WHERE user_id=? ORDER BY id DESC LIMIT $per OFFSET " . ($page * $per));
    $st->execute([$id]);
    foreach ($st as $r) $out[] = implode('|', [$r['id'], $r['item_id'], $r['days'], $r['qty'], str_replace(['|', ';'], '', $r['sender']), date('Ymd', strtotime($r['created_at']))]);
    echo implode(';', $out);
}
elseif ($req === 'giftget') {            // id, gift -> giftid|item|days|qty|sender|yyyymmdd
    $st = $pdo->prepare("SELECT id,item_id,days,qty,sender,created_at FROM gifts WHERE id=? AND user_id=?");
    $st->execute([intval($_GET['gift'] ?? 0), intval($_GET['id'] ?? 0)]);
    $r = $st->fetch(PDO::FETCH_ASSOC);
    echo $r ? implode('|', [$r['id'], $r['item_id'], $r['days'], $r['qty'], str_replace(['|', ';'], '', $r['sender']), date('Ymd', strtotime($r['created_at']))]) : '';
}
elseif ($req === 'giftuse') {            // id, gift -> ok|item|days|qty|expiry|gold|cash  (moves it to the inventory)
    $id = intval($_GET['id'] ?? 0);
    $gid = intval($_GET['gift'] ?? 0);
    $pdo->beginTransaction();
    try {
        $st = $pdo->prepare("SELECT * FROM gifts WHERE id=? AND user_id=? FOR UPDATE");
        $st->execute([$gid, $id]);
        $g = $st->fetch(PDO::FETCH_ASSOC);
        if (!$g) throw new RuntimeException('nogift');
        $pdo->prepare("DELETE FROM gifts WHERE id=?")->execute([$gid]);
        $exp = wt_give_item($pdo, $id, intval($g['item_id']), intval($g['days']), intval($g['qty']));
        $u = $pdo->prepare("SELECT gold,cash FROM users WHERE id=?");
        $u->execute([$id]);
        $b = $u->fetch(PDO::FETCH_ASSOC);
        $pdo->commit();
        echo 'ok|' . $g['item_id'] . '|' . $g['days'] . '|' . $g['qty'] . '|' . ($exp === 'permanent' ? '20991231235959' : $exp) . '|' . intval($b['gold']) . '|' . intval($b['cash']);
    } catch (Throwable $e) {
        if ($pdo->inTransaction()) $pdo->rollBack();
        echo 'err|' . $e->getMessage();
    }
}

// --------------------------------------------------
// req=deleteitem  ->  v1.6.31: the player throws an item away (id = user, item = code)
// --------------------------------------------------
elseif ($req === 'deleteitem') {
    $id = intval($_GET['id'] ?? 0);
    $item = intval($_GET['item'] ?? 0);
    $st = $pdo->prepare("SELECT id FROM inventory WHERE user_id=? AND item_id=? ORDER BY id LIMIT 1");
    $st->execute([$id, $item]);
    $row = $st->fetchColumn();
    if (!$row) { echo 'err|noitem'; exit; }
    $pdo->prepare("DELETE FROM inventory WHERE id=?")->execute([$row]);
    $pdo->prepare("UPDATE equipment SET item_id=0 WHERE user_id=? AND item_id=?")->execute([$id, 2000000000 + $item]);
    echo 'ok|';
}

// --------------------------------------------------
// v1.6.31: GM commands from the in-game chat (GmCommands.java). who = call sign or username.
// --------------------------------------------------
elseif ($req === 'gmgive') {
    $f = $_GET['field'] ?? '';
    if (!in_array($f, ['gold', 'wc', 'cash'], true)) { echo 'campo invalido'; exit; }
    $n = intval($_GET['n'] ?? 0);
    $st = $pdo->prepare("UPDATE users SET `$f`=GREATEST(0, `$f`+?) WHERE callsign=? OR username=?");
    $st->execute([$n, $_GET['who'] ?? '', $_GET['who'] ?? '']);
    echo $st->rowCount() ? 'ok' : 'no existe';
}
elseif ($req === 'gmstatus') {
    $st = $pdo->prepare("UPDATE users SET status=? WHERE (callsign=? OR username=?) AND level<>62");
    $st->execute([intval($_GET['status'] ?? 1) === 0 ? 0 : 1, $_GET['who'] ?? '', $_GET['who'] ?? '']);
    echo $st->rowCount() ? 'ok' : 'no existe (o es GM)';
}
elseif ($req === 'gmlog') {
    try {
        $pdo->exec("CREATE TABLE IF NOT EXISTS gm_log (id INT AUTO_INCREMENT PRIMARY KEY, gm_id INT, what VARCHAR(255), at DATETIME DEFAULT CURRENT_TIMESTAMP)");
        $pdo->prepare("INSERT INTO gm_log (gm_id, what) VALUES (?,?)")->execute([intval($_GET['gm'] ?? 0), mb_substr($_GET['what'] ?? '', 0, 250)]);
    } catch (Throwable $e) { }
    echo '1';
}

// --------------------------------------------------
// req=openbox  ->  v1.6.32: consume one box (id = user, box = code) and give the reward (item, days; 0 = permanent).
//   Characters (30xxx) are type 1. An item already owned with an expiry gets the days added.
// --------------------------------------------------
elseif ($req === 'openbox') {
    $id = intval($_GET['id'] ?? 0);
    $box = intval($_GET['box'] ?? 0);
    $item = intval($_GET['item'] ?? 0);
    $days = intval($_GET['days'] ?? 0);
    $own = $pdo->prepare("SELECT id, quantity FROM inventory WHERE user_id=? AND item_id=? ORDER BY id LIMIT 1");
    $own->execute([$id, $box]);
    $b = $own->fetch(PDO::FETCH_ASSOC);
    if (!$b) { echo 'err|nobox'; exit; }
    if (intval($b['quantity']) > 1) $pdo->prepare("UPDATE inventory SET quantity=quantity-1 WHERE id=?")->execute([$b['id']]);
    else $pdo->prepare("DELETE FROM inventory WHERE id=?")->execute([$b['id']]);
    $lq = $pdo->prepare("SELECT COALESCE(SUM(GREATEST(quantity,1)),0) FROM inventory WHERE user_id=? AND item_id=?");
    $lq->execute([$id, $box]);
    $left = intval($lq->fetchColumn());              // v1.6.33: cajas que quedan (0 = el cliente debe quitarla)
    if (!empty($_GET['gift'])) {                     // v1.6.48: the prize goes to the gift box (the client says so)
        $pdo->prepare("INSERT INTO gifts (user_id,item_id,days,qty,sender) VALUES (?,?,?,?,?)")
            ->execute([$id, $item, max(0, $days), 1, 'CAJA']);
        echo 'ok|' . $item . '|' . $days . '|' . $left; exit;
    }
    $type = ($item >= 30000 && $item <= 30999) ? 1 : 0;
    $ex = $pdo->prepare("SELECT id, expiry FROM inventory WHERE user_id=? AND item_id=? ORDER BY id LIMIT 1");
    $ex->execute([$id, $item]);
    $have = $ex->fetch(PDO::FETCH_ASSOC);
    if ($have && $have['expiry'] === 'permanent') { echo 'ok|' . $item . '|0|' . $left; exit; }
    if ($days <= 0) {
        if ($have) $pdo->prepare("UPDATE inventory SET expiry='permanent' WHERE id=?")->execute([$have['id']]);
        else $pdo->prepare("INSERT INTO inventory (user_id, item_id, type, upgrade, expiry) VALUES (?,?,?,0,'permanent')")->execute([$id, $item, $type]);
    } else {
        $base = time();
        if ($have && preg_match('/^\d{14}$/', $have['expiry'])) {
            $t = DateTime::createFromFormat('YmdHis', $have['expiry']);
            if ($t && $t->getTimestamp() > $base) $base = $t->getTimestamp();
        }
        $exp = date('YmdHis', $base + $days * 86400);
        if ($have) $pdo->prepare("UPDATE inventory SET expiry=? WHERE id=?")->execute([$exp, $have['id']]);
        else $pdo->prepare("INSERT INTO inventory (user_id, item_id, type, upgrade, expiry) VALUES (?,?,?,0,?)")->execute([$id, $item, $type, $exp]);
    }
    echo 'ok|' . $item . '|' . $days . '|' . $left;
}

// --------------------------------------------------
// req=addwc  ->  v1.6.31: clan battle reward (WC only) + win/lose
// --------------------------------------------------
elseif ($req === 'addwc') {
    $id = intval($_GET['id'] ?? 0);
    $pdo->prepare("UPDATE users SET wc=wc+? WHERE id=?")->execute([max(0, intval($_GET['wc'] ?? 0)), $id]);
    if (isset($_GET['won'])) {
        $pdo->prepare(intval($_GET['won']) === 1 ? "UPDATE users SET `win`=`win`+1 WHERE id=?" : "UPDATE users SET `lose`=`lose`+1 WHERE id=?")->execute([$id]);
    }
    echo '1';
}

// --------------------------------------------------
// req=death  ->  v1.6.31: suicide / fall (death without a kill)
// --------------------------------------------------
elseif ($req === 'death') {
    $pdo->prepare("UPDATE users SET `death`=`death`+1 WHERE id=?")->execute([intval($_GET['id'] ?? 0)]);
    echo '1';
}

// --------------------------------------------------
// req=addpoints  ->  adds gold and gp after a match
// --------------------------------------------------
elseif ($req === 'addpoints') {
    $id   = intval($_GET['id']   ?? 0);
    $gold = intval($_GET['gold'] ?? 0);
    $gp   = intval($_GET['gp']   ?? 0);

    $stmt = $pdo->prepare("UPDATE users SET gold=gold+?, gp=gp+? WHERE id=?");
    $stmt->execute([$gold, $gp, $id]);
    // v1.6.27: rank (emblem) for the new GP; a GM (62) keeps its rank.
    if (isset($_GET['level'])) {
        $lv = intval($_GET['level']);
        if ($lv >= 0 && $lv <= 61) $pdo->prepare("UPDATE users SET level=? WHERE id=? AND level<>62")->execute([$lv, $id]);
    }
    if (isset($_GET['won'])) {   // v1.6.27: win / lose count
        $pdo->prepare(intval($_GET['won']) === 1 ? "UPDATE users SET `win`=`win`+1 WHERE id=?" : "UPDATE users SET `lose`=`lose`+1 WHERE id=?")->execute([$id]);
    }
    echo '1';
}

// --------------------------------------------------
// req=removecharslot  ->  removes one character slot (user_id, slot)
// --------------------------------------------------
elseif ($req === 'removecharslot') {
    $id   = intval($_GET['id']   ?? 0);
    $slot = intval($_GET['slot'] ?? 0);

    $stmt = $pdo->prepare("DELETE FROM char_slots WHERE user_id=? AND slot=?");
    $stmt->execute([$id, $slot]);
    echo '1';
}

// --------------------------------------------------
// req=setcharslot  ->  saves one character slot (slot=1..8, char=item_id)
// --------------------------------------------------
elseif ($req === 'setcharslot') {
    $id     = intval($_GET['id']   ?? 0);
    $slot   = intval($_GET['slot'] ?? 0);
    $charId = intval($_GET['char'] ?? 0);

    if ($id < 1 || $slot < 1 || $slot > 10 || $slot === 9 || $charId < 1) {
        echo '0';
    } else {
        $stmt = $pdo->prepare("
            INSERT INTO char_slots (user_id, slot, char_id) VALUES (?,?,?)
            ON DUPLICATE KEY UPDATE char_id=?
        ");
        $stmt->execute([$id, $slot, $charId, $charId]);
        echo '1';
    }
}

// --------------------------------------------------
// req=getcharslots  ->  returns slot;char_id|slot;char_id|...
// --------------------------------------------------
elseif ($req === 'getcharslots') {
    $id = intval($_GET['id'] ?? 0);

    $stmt = $pdo->prepare("SELECT slot, char_id FROM char_slots WHERE user_id=? ORDER BY slot ASC");
    $stmt->execute([$id]);
    $rows = $stmt->fetchAll(PDO::FETCH_ASSOC);

    $parts = [];
    foreach ($rows as $row) {
        $parts[] = $row['slot'] . ';' . $row['char_id'];
    }
    echo implode('|', $parts);
}

// --------------------------------------------------
// req=setcharloadout -> saves active red/blue character ITEM IDs.
// 0x143A list indices are resolved in Java against CharItemListAck order.
// --------------------------------------------------
elseif ($req === 'setcharloadout') {
    $id       = intval($_GET['id'] ?? 0);
    $redCharId  = intval($_GET['red_char_id'] ?? 0);
    $blueCharId = intval($_GET['blue_char_id'] ?? 0);

    if ($id < 1 || $redCharId < 1 || $blueCharId < 1) {
        echo '0';
    } else {
        $stmt = $pdo->prepare("
            INSERT INTO character_loadout (user_id, red_slot, blue_slot, red_char_id, blue_char_id) VALUES (?,0,0,?,?)
            ON DUPLICATE KEY UPDATE red_char_id=?, blue_char_id=?
        ");
        $stmt->execute([$id, $redCharId, $blueCharId, $redCharId, $blueCharId]);
        echo '1';
    }
}

// --------------------------------------------------
// req=getcharloadout -> red_char_id;blue_char_id (blank means no selection saved yet)
// --------------------------------------------------
elseif ($req === 'getcharloadout') {
    $id = intval($_GET['id'] ?? 0);
    $stmt = $pdo->prepare("SELECT red_char_id, blue_char_id FROM character_loadout WHERE user_id=?");
    $stmt->execute([$id]);
    $row = $stmt->fetch(PDO::FETCH_ASSOC);
    if ($row) {
        echo $row['red_char_id'] . ';' . $row['blue_char_id'];
    }
}

else {
    echo '0';
}
?>
