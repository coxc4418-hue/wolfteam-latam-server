<?php
// prides.php - clanes (Pride) para el servidor Java (PrideHandler.java). Solo localhost.
// Respuestas de una linea: registros separados por ';', campos por '|', textos con rawurlencode.
if (!in_array($_SERVER['REMOTE_ADDR'] ?? '', ['127.0.0.1', '::1'], true)) {
    http_response_code(403);
    exit('forbidden');
}
$pdo = new PDO('mysql:host=127.0.0.1;dbname=wolfteam;charset=utf8mb4', 'wt', (getenv('WT_DB_PASS') ?: 'CHANGE_ME_MYSQL_PASS'));
$pdo->setAttribute(PDO::ATTR_ERRMODE, PDO::ERRMODE_EXCEPTION);
$pdo->setAttribute(PDO::ATTR_DEFAULT_FETCH_MODE, PDO::FETCH_ASSOC);
try { $pdo->exec("ALTER TABLE clans ADD COLUMN intro VARCHAR(120) NOT NULL DEFAULT ''"); } catch (Throwable $e) { }
try { $pdo->exec("ALTER TABLE clans CONVERT TO CHARACTER SET utf8mb4"); } catch (Throwable $e) { }

$req = $_GET['req'] ?? '';
$uid = intval($_GET['uid'] ?? 0);
$e = 'rawurlencode';

function my_clan($pdo, $uid) {
    $st = $pdo->prepare('SELECT clan_id, `rank` FROM clan_members WHERE user_id=?');
    $st->execute([$uid]);
    return $st->fetch() ?: null;
}
function clan_line($pdo, $id) {
    $st = $pdo->prepare('SELECT c.*, u.callsign AS leader, (SELECT COUNT(*) FROM clan_members m WHERE m.clan_id=c.id) AS n
                         FROM clans c LEFT JOIN users u ON u.id=c.leader_id WHERE c.id=?');
    $st->execute([$id]);
    $c = $st->fetch();
    if (!$c) return '0';
    return implode('|', [$c['id'], rawurlencode($c['name']), rawurlencode($c['intro'] ?? ''), rawurlencode($c['leader'] ?? ''),
        $c['n'], $c['level'], $c['exp'], $c['win'], $c['lose'], substr($c['created_at'], 0, 10), $c['leader_id']]);
}

// v1.6.49: MEMO del clan (ventana PRIDE > MAIN > MEMO)
function memo_table($pdo) {
    $pdo->exec("CREATE TABLE IF NOT EXISTS pride_memos (id INT AUTO_INCREMENT PRIMARY KEY, clan_id INT NOT NULL,
        user_id INT NOT NULL, nick VARCHAR(32) NOT NULL, text VARCHAR(200) NOT NULL,
        created_at DATETIME DEFAULT CURRENT_TIMESTAMP, KEY (clan_id)) DEFAULT CHARSET=utf8mb4");
}
if ($req === 'memolist') {               // id|nick|texto|fecha ; ...  (ultimos 30)
    memo_table($pdo);
    $m = my_clan($pdo, $uid);
    if (!$m) exit('');
    $st = $pdo->prepare('SELECT * FROM pride_memos WHERE clan_id=? ORDER BY id DESC LIMIT 30');
    $st->execute([$m['clan_id']]);
    $out = [];
    foreach ($st as $r) $out[] = implode('|', [$r['id'], $e($r['nick']), $e($r['text']), date('YmdHi', strtotime($r['created_at']))]);
    exit(implode(';', $out));
}
if ($req === 'memoadd') {
    memo_table($pdo);
    $m = my_clan($pdo, $uid);
    if (!$m) exit('err|sinclan');
    $text = trim(mb_substr($_GET['text'] ?? '', 0, 200));
    if ($text === '') exit('err|vacio');
    $st = $pdo->prepare('SELECT callsign FROM users WHERE id=?');
    $st->execute([$uid]);
    $nick = (string)($st->fetchColumn() ?: '');
    $pdo->prepare('INSERT INTO pride_memos (clan_id, user_id, nick, text) VALUES (?,?,?,?)')->execute([$m['clan_id'], $uid, $nick, $text]);
    exit('ok');
}
if ($req === 'memodel') {                // el autor o el lider
    memo_table($pdo);
    $m = my_clan($pdo, $uid);
    if (!$m) exit('err|sinclan');
    $st = $pdo->prepare('DELETE FROM pride_memos WHERE id=? AND clan_id=? AND (user_id=? OR ?=1)');
    $st->execute([intval($_GET['memo'] ?? 0), $m['clan_id'], $uid, intval($m['rank'])]);
    exit($st->rowCount() ? 'ok' : 'err|permiso');
}

if ($req === 'my') {                     // -> id|rank  (0|0 sin clan)
    $m = my_clan($pdo, $uid);
    exit($m ? $m['clan_id'] . '|' . $m['rank'] : '0|0');
}
if ($req === 'info') {
    exit(clan_line($pdo, intval($_GET['id'] ?? 0)));
}
if ($req === 'create') {                 // -> ok|<clan line>  o  err|<motivo>
    $name = trim($_GET['name'] ?? '');
    $intro = trim($_GET['intro'] ?? '');
    if ($name === '' || mb_strlen($name) > 16) exit('err|nombre');
    if (my_clan($pdo, $uid)) exit('err|yatiene');
    $st = $pdo->prepare('SELECT id FROM clans WHERE name=?');
    $st->execute([$name]);
    if ($st->fetch()) exit('err|existe');
    // el cliente avisa: 30.000 de oro para fundar el clan
    $g = $pdo->prepare('UPDATE users SET gold = gold - 30000 WHERE id=? AND gold >= 30000');
    $g->execute([$uid]);
    if ($g->rowCount() < 1) exit('err|oro');
    $pdo->prepare('INSERT INTO clans (name, leader_id, intro) VALUES (?,?,?)')->execute([$name, $uid, mb_substr($intro, 0, 60)]);
    $id = $pdo->lastInsertId();
    $pdo->prepare('INSERT INTO clan_members (clan_id, user_id, `rank`) VALUES (?,?,1)')->execute([$id, $uid]);
    exit('ok|' . clan_line($pdo, $id));
}
if ($req === 'join') {                   // auto-aceptado (sin lista de espera)
    $id = intval($_GET['id'] ?? 0);
    if (my_clan($pdo, $uid)) exit('err|yatiene');
    $st = $pdo->prepare('SELECT id FROM clans WHERE id=?');
    $st->execute([$id]);
    if (!$st->fetch()) exit('err|noexiste');
    $pdo->prepare('INSERT INTO clan_members (clan_id, user_id, `rank`) VALUES (?,?,3)')->execute([$id, $uid]);
    exit('ok|' . clan_line($pdo, $id));
}
// v1.6.31: postulacion con aprobacion del lider (antes se aceptaba al instante)
try {
    $pdo->exec("CREATE TABLE IF NOT EXISTS clan_requests (user_id INT NOT NULL PRIMARY KEY, clan_id INT NOT NULL,
                created_at DATETIME DEFAULT CURRENT_TIMESTAMP, KEY (clan_id))");
} catch (Throwable $e) { }
if ($req === 'ask') {                    // -> ok|<clan line>
    $id = intval($_GET['id'] ?? 0);
    if (my_clan($pdo, $uid)) exit('err|yatiene');
    $st = $pdo->prepare('SELECT id FROM clans WHERE id=?');
    $st->execute([$id]);
    if (!$st->fetch()) exit('err|noexiste');
    $pdo->prepare('REPLACE INTO clan_requests (user_id, clan_id) VALUES (?,?)')->execute([$uid, $id]);
    exit('ok|' . clan_line($pdo, $id));
}
if ($req === 'waiting') {                // postulantes del clan del lider: id|usuario|apodo|nivel|kill|death|gp|fecha ; ...
    $m = my_clan($pdo, $uid);
    if (!$m) exit('');
    $st = $pdo->prepare('SELECT u.id, u.username, u.callsign, u.level, u.`kill`, u.death, u.gp, r.created_at FROM clan_requests r
                         JOIN users u ON u.id=r.user_id WHERE r.clan_id=? ORDER BY r.created_at LIMIT 40');
    $st->execute([$m['clan_id']]);
    $out = [];
    foreach ($st as $r) $out[] = implode('|', [$r['id'], $e($r['username']), $e($r['callsign']), $r['level'], $r['kill'], $r['death'], $r['gp'], substr($r['created_at'], 0, 10)]);
    exit(implode(';', $out));
}
if ($req === 'decide') {                 // lider acepta (ok=1) o rechaza (ok=0) a un postulante (por usuario)
    $m = my_clan($pdo, $uid);
    if (!$m || intval($m['rank']) !== 1) exit('err|permiso');
    $st = $pdo->prepare('SELECT u.id FROM users u JOIN clan_requests r ON r.user_id=u.id WHERE r.clan_id=? AND (u.username=? OR u.callsign=?)');
    $st->execute([$m['clan_id'], $_GET['who'] ?? '', $_GET['who'] ?? '']);
    $tid = $st->fetchColumn();
    if (!$tid) exit('err|nopostulo');
    $pdo->prepare('DELETE FROM clan_requests WHERE user_id=?')->execute([$tid]);
    if (intval($_GET['ok'] ?? 0) !== 1) exit('no|' . $tid . '|' . clan_line($pdo, $m['clan_id']));
    if (my_clan($pdo, $tid)) exit('err|yatiene');
    $pdo->prepare('INSERT INTO clan_members (clan_id, user_id, `rank`) VALUES (?,?,3)')->execute([$m['clan_id'], $tid]);
    exit('ok|' . $tid . '|' . clan_line($pdo, $m['clan_id']));
}
if ($req === 'leave') {
    $m = my_clan($pdo, $uid);
    if (!$m) exit('err|sinclan');
    $pdo->prepare('DELETE FROM clan_members WHERE user_id=?')->execute([$uid]);
    $n = $pdo->prepare('SELECT user_id FROM clan_members WHERE clan_id=? ORDER BY `rank`, joined_at LIMIT 1');
    $n->execute([$m['clan_id']]);
    $next = $n->fetchColumn();
    if ($next === false) {
        $pdo->prepare('DELETE FROM clans WHERE id=?')->execute([$m['clan_id']]);
    } elseif (intval($m['rank']) === 1) {     // el lider se fue: el mas antiguo pasa a lider
        $pdo->prepare('UPDATE clans SET leader_id=? WHERE id=?')->execute([$next, $m['clan_id']]);
        $pdo->prepare('UPDATE clan_members SET `rank`=1 WHERE user_id=?')->execute([$next]);
    }
    exit('ok|' . $m['clan_id']);
}
if ($req === 'close') {                  // el lider disuelve el clan
    $m = my_clan($pdo, $uid);
    if (!$m || intval($m['rank']) !== 1) exit('err|permiso');
    $n = $pdo->prepare('SELECT name FROM clans WHERE id=?');
    $n->execute([$m['clan_id']]);
    $name = $n->fetchColumn();
    $pdo->prepare('DELETE FROM clan_members WHERE clan_id=?')->execute([$m['clan_id']]);
    $pdo->prepare('DELETE FROM clans WHERE id=?')->execute([$m['clan_id']]);
    exit('ok|' . $m['clan_id'] . '|' . rawurlencode($name));
}
if ($req === 'kickname') {               // v1.6.33: el lider expulsa por usuario/apodo -> ok|id|apodo
    $st = $pdo->prepare('SELECT id, callsign FROM users WHERE username=? OR callsign=?');
    $st->execute([$_GET['who'] ?? '', $_GET['who'] ?? '']);
    $t = $st->fetch();
    if (!$t) exit('err|noexiste');
    $_GET['target'] = $t['id'];
    $m = my_clan($pdo, $uid);
    $tc = my_clan($pdo, intval($t['id']));
    if (!$m || intval($m['rank']) !== 1 || !$tc || $tc['clan_id'] != $m['clan_id'] || intval($t['id']) === $uid) exit('err|permiso');
    $pdo->prepare('DELETE FROM clan_members WHERE user_id=?')->execute([intval($t['id'])]);
    exit('ok|' . $t['id'] . '|' . rawurlencode($t['callsign']));
}
if ($req === 'kick') {                   // solo el lider
    $m = my_clan($pdo, $uid);
    $t = my_clan($pdo, intval($_GET['target'] ?? 0));
    if (!$m || intval($m['rank']) !== 1 || !$t || $t['clan_id'] != $m['clan_id'] || intval($_GET['target']) === $uid) exit('err|permiso');
    $pdo->prepare('DELETE FROM clan_members WHERE user_id=?')->execute([intval($_GET['target'])]);
    exit('ok');
}
if ($req === 'members') {                // username|callsign|rank|level|kill|death|gp|joined ; ...
    $id = intval($_GET['id'] ?? 0);
    $st = $pdo->prepare('SELECT u.id, u.username, u.callsign, m.`rank`, u.level, u.`kill`, u.death, u.gp, m.joined_at, u.win, u.lose, u.last_login
                         FROM clan_members m JOIN users u ON u.id=m.user_id WHERE m.clan_id=? ORDER BY m.`rank`, u.callsign LIMIT 60');
    $st->execute([$id]);
    $out = [];
    foreach ($st as $r) {
        $last = $r['last_login'] ? strtotime($r['last_login']) : strtotime($r['joined_at']);
        $out[] = implode('|', [$r['id'], $e($r['username']), $e($r['callsign']), $r['rank'], $r['level'], $r['kill'], $r['death'], $r['gp'], substr($r['joined_at'], 0, 10),
            intval($r['win']), intval($r['lose']), date('YmdHi', $last ?: time())]);   // v1.6.49: + win|lose|ultimo acceso
    }
    exit(implode(';', $out));
}
if ($req === 'list') {                   // busqueda opcional por nombre, 15 por pagina
    $q = trim($_GET['q'] ?? '');
    $page = max(1, intval($_GET['page'] ?? 1));
    $where = $q !== '' ? 'WHERE c.name LIKE ?' : '';
    $args = $q !== '' ? ['%' . $q . '%'] : [];
    $tot = $pdo->prepare("SELECT COUNT(*) FROM clans c $where");
    $tot->execute($args);
    $pages = max(1, (int)ceil($tot->fetchColumn() / 15));
    $st = $pdo->prepare("SELECT c.id, c.name, c.intro, u.callsign AS leader FROM clans c LEFT JOIN users u ON u.id=c.leader_id $where
                         ORDER BY c.exp DESC, c.id LIMIT 15 OFFSET " . (($page - 1) * 15));
    $st->execute($args);
    $out = [$page . '|' . $pages];
    foreach ($st as $r) $out[] = implode('|', [$r['id'], $e($r['name']), $e($r['leader'] ?? ''), $e($r['intro'] ?? '')]);
    exit(implode(';', $out));
}
exit('err|req');
