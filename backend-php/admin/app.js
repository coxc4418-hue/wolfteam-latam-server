// ============================================================
// WolfTeam Classic 2009-2010 - Admin Panel Controller (v2)
// ============================================================

const API_URL = 'api.php';
let currentUser = null;
let currentTab = 'dashboard';
let catalogCache = null;
let shopRows = [];
let channelRows = [];

document.addEventListener('DOMContentLoaded', () => {
    checkSession();
});

async function apiCall(action, method = 'GET', data = null) {
    const url = `${API_URL}?action=${action}`;
    const options = { method: method, credentials: 'same-origin' };
    if (method === 'POST') {
        const formData = new FormData();
        if (data) for (const key in data) formData.append(key, data[key]);
        options.body = formData;
    }
    try {
        const response = await fetch(url, options);
        if (response.status === 401) {
            showAuth(true);
            return { ok: false, error: 'Sesión expirada' };
        }
        const text = await response.text();
        try {
            return JSON.parse(text);
        } catch (e) {
            console.error('Respuesta no JSON:', text);
            return { ok: false, error: 'Respuesta inválida del servidor: ' + text.substring(0, 200) };
        }
    } catch (e) {
        console.error('API Error:', e);
        return { ok: false, error: 'Error de conexión con el servidor API.' };
    }
}

function toast(msg) { alert(msg); }

async function checkSession() {
    const res = await apiCall('check_session');
    if (res && res.authenticated) {
        currentUser = res.user;
        showAuth(false);
        setupUserUI();
        switchTab(location.hash ? location.hash.substring(1) : 'dashboard');
    } else {
        showAuth(true);
    }
}

function showAuth(show) {
    document.getElementById('auth-modal').style.display = show ? 'flex' : 'none';
    document.getElementById('main-layout').style.display = show ? 'none' : 'flex';
}

function setupUserUI() {
    if (!currentUser) return;
    const role = String(currentUser.role || 'ADMIN').toUpperCase();
    document.getElementById('nav-username').innerText = currentUser.username || 'Admin';
    const roleElem = document.getElementById('nav-user-role');
    roleElem.innerText = role;
    roleElem.className = `role-badge role-${role.toLowerCase().replace(/[^a-z]/g, '') || 'admin'}`;
}

async function handleLogin(e) {
    e.preventDefault();
    const alertBox = document.getElementById('login-alert');
    alertBox.style.display = 'none';
    const res = await apiCall('login', 'POST', {
        username: document.getElementById('login-username').value.trim(),
        password: document.getElementById('login-password').value
    });
    if (res.ok) {
        currentUser = res.user;
        showAuth(false);
        setupUserUI();
        switchTab('dashboard');
    } else {
        alertBox.innerText = res.error || 'Credenciales inválidas.';
        alertBox.style.display = 'block';
    }
}

async function handleLogout() {
    await apiCall('logout', 'POST');
    currentUser = null;
    showAuth(true);
}

async function changeOwnPassword() {
    const current = prompt('Clave actual del panel:');
    if (current === null) return;
    const next = prompt('Nueva clave (mínimo 8 caracteres):');
    if (!next) return;
    if (prompt('Repita la nueva clave:') !== next) return toast('Las claves no coinciden.');
    const res = await apiCall('admin_change_password', 'POST', { current_password: current, new_password: next });
    toast(res.ok ? 'Clave del panel actualizada.' : (res.error || 'No se pudo cambiar la clave.'));
}

const TAB_TITLES = {
    'dashboard': 'Dashboard Operacional',
    'server': 'Monitor de Servidores y Puertos',
    'accounts': 'Gestión de Cuentas',
    'characters': 'Personajes & Loadouts de Combate',
    'inventory': 'Inventario de Jugadores',
    'currency': 'Gestión de Monedas',
    'shop': 'Tienda del Juego',
    'channels': 'Canales del Lobby',
    'rules': 'Modos y Mapas (rotación)',
    'weapons': 'Arsenal de Armas',
    'wolves': 'Lobos, Mochilas & Poderes',
    'catalog': 'Catálogo General de Ítems',
    'designs': 'Diseños Propios',
    'give-item': 'Entregar Ítems',
    'progression': 'Ajuste de Rango & Experiencia',
    'clans': 'Clanes / Prides',
    'audit': 'Registro de Auditoría'
};

function switchTab(tabId) {
    if (!TAB_TITLES[tabId]) tabId = 'dashboard';
    currentTab = tabId;
    document.querySelectorAll('.nav-item').forEach(el => el.classList.remove('active'));
    const activeLink = document.querySelector(`.nav-item[href="#${tabId}"]`);
    if (activeLink) activeLink.classList.add('active');
    document.querySelectorAll('.tab-pane').forEach(el => el.classList.remove('active'));
    const pane = document.getElementById(`tab-${tabId}`);
    if (pane) pane.classList.add('active');
    document.getElementById('view-title').innerText = TAB_TITLES[tabId];
    if (location.hash !== '#' + tabId) history.replaceState(null, '', '#' + tabId);

    if (tabId === 'dashboard') loadDashboard();
    if (tabId === 'server') loadServerStatus();
    if (tabId === 'accounts') loadAccounts();
    if (tabId === 'weapons') filterCatalog('Pistolas,Cuchillos,Rifles,Subfusiles,Francotiradores,Escopetas,Armas pesadas,Granadas', 'weapons-table-body');
    if (tabId === 'wolves') filterCatalog('Lobos,Mochilas,EX-Items (poderes),Slots (poder / armas)', 'wolves-table-body');
    if (tabId === 'catalog') searchCatalog();
    if (tabId === 'designs') loadDesigns();
    if (tabId === 'shop') loadShop();
    if (tabId === 'channels') loadChannels();
    if (tabId === 'rules') loadRules();
    if (tabId === 'clans') loadClans();
    if (tabId === 'audit') loadAuditLogs();
    if (tabId === 'give-item') previewGiveItem();
}

// -------------------------------------------------------------
// DASHBOARD / MONITOR
// -------------------------------------------------------------
async function loadDashboard() {
    const res = await apiCall('dashboard');
    const tbody = document.getElementById('dashboard-recent-logs');
    if (!res.ok) {
        tbody.innerHTML = `<tr><td colspan="5" class="text-center">${escapeHtml(res.error)}</td></tr>`;
        return;
    }
    const s = res.stats;
    document.getElementById('stat-total-users').innerText = s.total_users;
    document.getElementById('stat-active-users').innerText = s.active_users;
    document.getElementById('stat-banned-users').innerText = s.banned_users;
    document.getElementById('stat-total-gp').innerText = Number(s.total_gp).toLocaleString();
    document.getElementById('stat-total-cash').innerText = Number(s.total_cash).toLocaleString();
    document.getElementById('stat-channels').innerText = s.channels;
    const shopEl = document.getElementById('stat-shop');
    if (shopEl) shopEl.innerText = `${s.shop_open} / ${s.shop_total}`;

    tbody.innerHTML = (res.recent_logs && res.recent_logs.length) ? res.recent_logs.map(log => `
        <tr>
            <td>${escapeHtml(log.created_at)}</td>
            <td><strong>${escapeHtml(log.admin_username)}</strong></td>
            <td><span class="role-badge">${escapeHtml(log.action)}</span></td>
            <td>${escapeHtml(log.target_account)}</td>
            <td>${escapeHtml(log.reason)}</td>
        </tr>`).join('') : '<tr><td colspan="5" class="text-center">No hay actividad reciente.</td></tr>';
}

async function loadServerStatus() {
    const container = document.getElementById('services-container');
    const res = await apiCall('server_status');
    if (!res.ok) { container.innerHTML = `<div class="alert-box">${escapeHtml(res.error)}</div>`; return; }
    container.innerHTML = Object.values(res.services).map(s => `
        <div class="service-card">
            <div class="service-name">${escapeHtml(s.name)}</div>
            <div class="service-port">Puerto: ${s.port}</div>
            <span class="status-badge status-${s.status.toLowerCase()}">${s.status}</span>
        </div>`).join('');
}

// -------------------------------------------------------------
// CUENTAS
// -------------------------------------------------------------
async function loadAccounts() {
    const search = document.getElementById('accounts-search').value.trim();
    const res = await apiCall(`accounts_list&search=${encodeURIComponent(search)}`);
    const tbody = document.getElementById('accounts-table-body');
    if (!res.ok || !res.accounts || res.accounts.length === 0) {
        tbody.innerHTML = `<tr><td colspan="12" class="text-center">${escapeHtml(res.error || 'No se encontraron cuentas.')}</td></tr>`;
        return;
    }
    tbody.innerHTML = res.accounts.map(acc => {
        const active = Number(acc.status) === 1;
        const uname = jsArg(acc.username);
        return `
            <tr>
                <td><strong>#${acc.id}</strong></td>
                <td>${escapeHtml(acc.username)}</td>
                <td>${escapeHtml(acc.callsign)}</td>
                <td>${escapeHtml(acc.rank || ('Lvl ' + acc.level))}</td>
                <td>${Number(acc.gp).toLocaleString()}</td>
                <td>${Number(acc.gold).toLocaleString()}</td>
                <td>${Number(acc.cash).toLocaleString()}</td>
                <td>${Number(acc.wc).toLocaleString()}</td>
                <td>${Number(acc.kill || 0)} / ${Number(acc.death || 0)}</td>
                <td><span class="status-badge ${active ? 'status-online' : 'status-offline'}">${active ? 'ACTIVO' : 'BLOQUEADO'}</span></td>
                <td>${escapeHtml(acc.last_login || 'Nunca')}</td>
                <td style="white-space:nowrap">
                    <button class="btn btn-sm btn-secondary" onclick="gotoInventory(${acc.id})">Inventario</button>
                    <button class="btn btn-sm btn-secondary" onclick="gotoCurrency(${acc.id})">Monedas</button>
                    <button class="btn btn-sm btn-secondary" onclick="gotoGive(${acc.id})">Dar ítem</button>
                    <button class="btn btn-sm btn-secondary" onclick="renameAccount(${acc.id}, ${uname}, ${jsArg(acc.callsign)})">Callsign</button>
                    <button class="btn btn-sm btn-secondary" onclick="openPasswordModal(${acc.id}, ${uname})">Clave</button>
                    <button class="btn btn-sm ${active ? 'btn-danger' : 'btn-primary'}" onclick="toggleBan(${acc.id}, ${active ? 0 : 1}, ${uname})">${active ? 'Bloquear' : 'Desbloquear'}</button>
                </td>
            </tr>`;
    }).join('');
}

function gotoInventory(id) { switchTab('inventory'); document.getElementById('inv-user-id').value = id; loadUserInventory(); }
function gotoCurrency(id) { switchTab('currency'); document.getElementById('curr-user-id').value = id; document.getElementById('curr-amount').focus(); }
function gotoGive(id) { switchTab('give-item'); document.getElementById('give-user-id').value = id; document.getElementById('give-item-id').focus(); }

async function toggleBan(userId, targetStatus, username) {
    const word = targetStatus === 1 ? 'DESBLOQUEAR' : 'BLOQUEAR';
    const reason = prompt(`Confirme ${word} la cuenta "${username}".\n` +
        (targetStatus === 0 ? 'No podrá iniciar sesión en el juego (si está conectado, al reconectar).\n' : '') +
        'Motivo de auditoría:');
    if (!reason) return;
    const res = await apiCall('account_toggle_status', 'POST', { user_id: userId, status: targetStatus, reason });
    if (res.ok) { toast(`Cuenta ${username} actualizada.`); loadAccounts(); }
    else toast(res.error || 'Error al actualizar cuenta.');
}

async function renameAccount(userId, username, oldCallsign) {
    const callsign = prompt(`Nuevo callsign para ${username} (actual: ${oldCallsign}):`, oldCallsign);
    if (!callsign || callsign === oldCallsign) return;
    const reason = prompt('Motivo del cambio:');
    if (!reason) return;
    const res = await apiCall('account_update', 'POST', { user_id: userId, callsign, reason });
    if (res.ok) { toast('Callsign actualizado (se ve al reconectar).'); loadAccounts(); }
    else toast(res.error || 'Error al cambiar callsign.');
}

async function openPasswordModal(userId, username) {
    const newPass = prompt(`Nueva contraseña de juego para ${username} (mínimo 4 caracteres):`);
    if (!newPass) return;
    const reason = prompt('Motivo del cambio de clave:');
    if (!reason) return;
    const res = await apiCall('account_change_password', 'POST', { user_id: userId, new_password: newPass, reason });
    toast(res.ok ? 'Contraseña actualizada.' : (res.error || 'Error al actualizar contraseña.'));
}

function openCreateAccountModal() {
    document.getElementById('create-account-form').reset();
    document.getElementById('ca-gold').value = '100000';
    document.getElementById('ca-gp').value = '0';
    document.getElementById('ca-cash').value = '0';
    document.getElementById('ca-wc').value = '0';
    document.getElementById('ca-gm').checked = false;
    document.getElementById('ca-reason').value = 'Creación manual desde Panel Administrativo';
    const alertEl = document.getElementById('ca-alert');
    alertEl.style.display = 'none';
    document.getElementById('ca-submit-btn').disabled = false;
    document.getElementById('ca-submit-btn').innerText = '✔ CREAR CUENTA';
    document.getElementById('create-account-modal').style.display = 'flex';
    setTimeout(() => document.getElementById('ca-username').focus(), 100);
}

function closeCreateModal() { document.getElementById('create-account-modal').style.display = 'none'; }

async function submitCreateAccount(e) {
    e.preventDefault();
    const alertEl = document.getElementById('ca-alert');
    alertEl.style.display = 'none';
    const data = {
        username: document.getElementById('ca-username').value.trim(),
        password: document.getElementById('ca-password').value,
        callsign: document.getElementById('ca-callsign').value.trim(),
        gm: document.getElementById('ca-gm').checked ? 1 : 0,
        gold: document.getElementById('ca-gold').value,
        gp: document.getElementById('ca-gp').value,
        cash: document.getElementById('ca-cash').value,
        wc: document.getElementById('ca-wc').value,
        reason: document.getElementById('ca-reason').value.trim() || 'Creación manual desde Panel Administrativo'
    };
    const showErr = msg => { alertEl.innerText = msg; alertEl.style.display = 'block'; };
    if (!data.username || !data.password || !data.callsign) return showErr('Usuario, Contraseña y Callsign son obligatorios.');
    if (!/^[A-Za-z0-9_]{3,16}$/.test(data.username)) return showErr('El usuario debe tener 3-16 letras, números o _.');
    if (data.password.length < 4) return showErr('La contraseña debe tener al menos 4 caracteres.');

    const btn = document.getElementById('ca-submit-btn');
    btn.disabled = true;
    btn.innerText = 'Creando...';
    const res = await apiCall('account_create', 'POST', data);
    btn.disabled = false;
    btn.innerText = '✔ CREAR CUENTA';
    if (res.ok) {
        closeCreateModal();
        toast(`Cuenta "${data.username}" creada con ID #${res.id}.`);
        loadAccounts();
    } else showErr(res.error || 'Error desconocido al crear la cuenta.');
}

// -------------------------------------------------------------
// MONEDAS
// -------------------------------------------------------------
async function handleCurrencySubmit(e) {
    e.preventDefault();
    const data = {
        user_id: document.getElementById('curr-user-id').value,
        currency_type: document.getElementById('curr-type').value,
        operation: document.getElementById('curr-op').value,
        amount: document.getElementById('curr-amount').value,
        reason: document.getElementById('curr-reason').value
    };
    const opText = { add: 'Añadir', remove: 'Retirar', set: 'Fijar en' }[data.operation];
    if (!confirm(`Cuenta #${data.user_id}: ${opText} ${Number(data.amount).toLocaleString()} ${data.currency_type.toUpperCase()}. ¿Confirmar?`)) return;
    const res = await apiCall('currency_modify', 'POST', data);
    if (res.ok) {
        toast(`Listo (${res.username}).\n${res.currency.toUpperCase()}: ${Number(res.old_value).toLocaleString()} → ${Number(res.new_value).toLocaleString()}`);
        document.getElementById('curr-amount').value = '';
    } else toast(res.error || 'Error en la operación.');
}

// -------------------------------------------------------------
// ENTREGAR ITEM
// -------------------------------------------------------------
async function getCatalog() {
    if (catalogCache) return catalogCache;
    const res = await apiCall('catalog');
    catalogCache = {};
    if (res.ok) res.items.forEach(it => { catalogCache[it.id] = it; });
    return catalogCache;
}

async function previewGiveItem() {
    const id = Number(document.getElementById('give-item-id').value);
    const nameEl = document.getElementById('give-item-name');
    if (!id) { nameEl.value = ''; return; }
    const cat = await getCatalog();
    const it = cat[id];
    nameEl.value = it ? `${it.name} — ${it.category}` : 'ID no encontrado en el catálogo';
}

async function handleGiveItemSubmit(e) {
    e.preventDefault();
    const data = {
        user_id: document.getElementById('give-user-id').value,
        item_id: document.getElementById('give-item-id').value,
        duration_days: document.getElementById('give-duration').value,
        reason: document.getElementById('give-reason').value
    };
    const name = document.getElementById('give-item-name').value || `#${data.item_id}`;
    if (!confirm(`¿Entregar "${name}" a la cuenta #${data.user_id}?`)) return;
    const res = await apiCall('give_item', 'POST', data);
    if (res.ok) toast(`"${res.name}" entregado a ${res.username}. Lo verá al reconectar o reabrir el inventario.`);
    else toast(res.error || 'Error al otorgar ítem.');
}

function presetGiveItem(itemId) {
    switchTab('give-item');
    document.getElementById('give-item-id').value = itemId;
    previewGiveItem();
}

function giveToInventoryUser() {
    const id = document.getElementById('inv-user-id').value;
    switchTab('give-item');
    if (id) document.getElementById('give-user-id').value = id;
}

// -------------------------------------------------------------
// PROGRESION
// -------------------------------------------------------------
async function handleProgressionSubmit(e) {
    e.preventDefault();
    const data = {
        user_id: document.getElementById('prog-user-id').value,
        gm: document.getElementById('prog-gm').checked ? 1 : 0,
        gp: document.getElementById('prog-gp').value,
        reason: document.getElementById('prog-reason').value
    };
    if (!confirm(`¿Poner la cuenta #${data.user_id} con ${data.gp} GP${data.gm ? ' (GM)' : ''}? El rango se calcula solo.`)) return;
    const res = await apiCall('progression_modify', 'POST', data);
    toast(res.ok ? 'Progresión actualizada (se ve al reconectar).' : (res.error || 'Error al actualizar progresión.'));
}

// -------------------------------------------------------------
// INVENTARIO
// -------------------------------------------------------------
async function loadUserInventory() {
    const userId = document.getElementById('inv-user-id').value;
    if (!userId) return;
    const res = await apiCall(`inventory_list&user_id=${encodeURIComponent(userId)}`);
    const tbody = document.getElementById('inventory-table-body');
    const owner = document.getElementById('inv-owner');
    if (!res.ok) {
        owner.innerText = '';
        tbody.innerHTML = `<tr><td colspan="8" class="text-center">${escapeHtml(res.error)}</td></tr>`;
        return;
    }
    owner.innerHTML = `Cuenta <b>#${res.user.id} ${escapeHtml(res.user.username)}</b> (${escapeHtml(res.user.callsign)}) — ${res.items.length} ítems`;
    if (res.items.length === 0) {
        tbody.innerHTML = '<tr><td colspan="8" class="text-center">El inventario está vacío.</td></tr>';
        return;
    }
    tbody.innerHTML = res.items.map(it => `
        <tr>
            <td>#${it.id}</td>
            <td><strong>${it.item_id}</strong></td>
            <td>${escapeHtml(it.name)}</td>
            <td>${escapeHtml(it.category)}</td>
            <td>${Number(it.type) === 1 ? 'Personaje' : 'Arma / Ítem'}</td>
            <td>${it.equipped ? '<span class="equipped-tag">EN USO</span>' : '-'}</td>
            <td>${formatExpiry(it.expiry)}</td>
            <td><button class="btn btn-sm btn-danger" onclick="removeInventoryItem(${it.id}, ${jsArg(it.name)})">Quitar</button></td>
        </tr>`).join('');
}

function formatExpiry(exp) {
    if (!exp || exp === 'permanent' || exp === '20991231235959') return '<span class="status-badge status-online">PERMANENTE</span>';
    const m = /^(\d{4})(\d{2})(\d{2})(\d{2})(\d{2})/.exec(exp);
    if (!m) return escapeHtml(exp);
    const d = new Date(+m[1], +m[2] - 1, +m[3], +m[4], +m[5]);
    const expired = d < new Date();
    return `<span class="status-badge ${expired ? 'status-offline' : ''}">${expired ? 'VENCIDO ' : 'Hasta '}${m[3]}/${m[2]}/${m[1]}</span>`;
}

async function removeInventoryItem(invId, name) {
    const reason = prompt(`Quitar "${name}" del inventario.\nMotivo obligatorio:`);
    if (!reason) return;
    const res = await apiCall('inventory_remove', 'POST', { inventory_id: invId, reason });
    if (res.ok) { toast('Ítem quitado. El jugador lo deja de ver al reconectar.'); loadUserInventory(); }
    else toast(res.error || 'Error al quitar ítem.');
}

// -------------------------------------------------------------
// PERSONAJES
// -------------------------------------------------------------
async function loadUserCharacters() {
    const userId = document.getElementById('char-user-id').value;
    if (!userId) return;
    const res = await apiCall(`characters_info&user_id=${encodeURIComponent(userId)}`);
    const display = document.getElementById('characters-display');
    if (!res.ok) { display.innerHTML = `<div class="alert-box">${escapeHtml(res.error)}</div>`; return; }
    const lo = res.loadout;
    display.innerHTML = `
        <h4>#${res.user.id} ${escapeHtml(res.user.username)} (${escapeHtml(res.user.callsign)})</h4>
        <div class="services-grid mt-3">
            <div class="service-card"><div class="service-name">Activo equipo ROJO</div><div class="service-port">${escapeHtml(lo.red_name)} (#${lo.red})</div></div>
            <div class="service-card"><div class="service-name">Activo equipo AZUL</div><div class="service-port">${escapeHtml(lo.blue_name)} (#${lo.blue})</div></div>
        </div>
        <h4 class="mt-4">Personajes que posee (${res.owned.length})</h4>
        <div class="services-grid mt-3">
            ${res.owned.length ? res.owned.map(c => `
                <div class="service-card">
                    <div class="service-name">${escapeHtml(c.name)}</div>
                    <div class="service-port">Item ID: ${c.item_id}</div>
                    ${formatExpiry(c.expiry)}
                </div>`).join('') : '<div class="empty-state">No posee personajes.</div>'}
        </div>
        <h4 class="mt-4">Slots guardados</h4>
        <p class="section-desc">${res.slots.length ? res.slots.map(s => `Slot ${s.slot}: ${escapeHtml(s.name)}`).join(' &bull; ') : 'Sin slots guardados.'}</p>`;
}

// -------------------------------------------------------------
// CATALOGO
// -------------------------------------------------------------
async function filterCatalog(categories, tbodyId) {
    const tbody = document.getElementById(tbodyId);
    if (!tbody) return;
    const res = await apiCall(`catalog&category=${encodeURIComponent(categories)}`);
    if (!res.ok || !res.items.length) {
        tbody.innerHTML = '<tr><td colspan="4" class="text-center">No hay registros disponibles.</td></tr>';
        return;
    }
    tbody.innerHTML = res.items.map(it => `
        <tr>
            <td class="col-img">${itemThumb(it)}</td>
            <td><strong>#${it.id}</strong></td>
            <td>${escapeHtml(it.name)}</td>
            <td>${escapeHtml(it.category)}${it.mode ? ' · ' + escapeHtml(it.mode) : ''}</td>
            <td><button class="btn btn-sm btn-primary" onclick="presetGiveItem(${it.id})">Otorgar</button></td>
        </tr>`).join('');
}

let catalogPage = 1;
async function searchCatalog(page) {
    catalogPage = page || 1;
    const search = document.getElementById('catalog-search').value.trim();
    const res = await apiCall(`catalog&search=${encodeURIComponent(search)}&page=${catalogPage}&per_page=100`);
    const tbody = document.getElementById('catalog-table-body');
    if (!res.ok || !res.items.length) {
        tbody.innerHTML = '<tr><td colspan="6" class="text-center">No se encontraron ítems.</td></tr>';
        return;
    }
    catalogPage = res.page;
    tbody.innerHTML = res.items.map(it => `
        <tr>
            <td><strong>#${it.id}</strong></td>
            <td>${escapeHtml(it.name)}</td>
            <td>${escapeHtml(it.category)}</td>
            <td>${it.id >= 31000 && it.id < 34000 ? 'Pieza de personaje' : (it.id >= 30000 && it.id <= 30999 ? 'Personaje' : 'Arma / Ítem')}</td>
            <td><button class="btn btn-sm btn-primary" onclick="presetGiveItem(${it.id})">Otorgar</button></td>
        </tr>`).join('') + pagerRow(6, res.page, res.pages, res.total, 'searchCatalog');
}

// Item images (img/items/<code>.png, large view img/items/large/<code>.png), generated from the
// client's own icons by Herramientas_WolfTeam\servidor\item_icons.py. Missing image -> placeholder.
const itemInfo = {};
function itemThumb(it) {
    itemInfo[it.id] = it;
    return `<img class="item-thumb" src="img/items/${it.id}.png" alt="" loading="lazy"
        onerror="this.onerror=null;this.src='img/items/none.svg'" onclick="openItemImage(${it.id})" title="Ver imagen grande">`;
}
function openItemImage(id) {
    const it = itemInfo[id] || { id, name: 'Ítem #' + id };
    document.getElementById('item-image-title').innerText = `#${it.id} · ${it.name}`;
    const img = document.getElementById('item-image-big');
    img.onerror = () => { img.onerror = () => { img.src = 'img/items/none.svg'; }; img.src = `img/items/${it.id}.png`; };
    img.src = `img/items/large/${it.id}.png`;
    const estado = (it.enabled === undefined) ? ''
        : `<span class="status-badge ${it.enabled ? 'status-online' : 'status-offline'}">${it.enabled ? 'A LA VENTA' : 'OCULTO'}</span>`;
    document.getElementById('item-image-info').innerHTML = `${escapeHtml(it.category || '')} ${estado}`;
    document.getElementById('item-image-modal').style.display = 'flex';
}
function closeItemImage() { document.getElementById('item-image-modal').style.display = 'none'; }
document.addEventListener('keydown', e => { if (e.key === 'Escape') closeItemImage(); });

// Pager row shared by the long lists: page N of M, previous / next / first / last.
function pagerRow(cols, page, pages, total, fn) {
    if (pages <= 1) return `<tr><td colspan="${cols}" class="text-center"><small>${total} ítems</small></td></tr>`;
    const b = (p, txt, dis) => `<button class="btn btn-sm" ${dis ? 'disabled' : ''} onclick="${fn}(${p})">${txt}</button>`;
    return `<tr><td colspan="${cols}" class="text-center">
        ${b(1, '&laquo; Primera', page <= 1)} ${b(page - 1, '&lsaquo; Anterior', page <= 1)}
        <b>&nbsp;Página ${page} de ${pages}&nbsp;</b> <small>(${total} ítems)</small>
        ${b(page + 1, 'Siguiente &rsaquo;', page >= pages)} ${b(pages, 'Última &raquo;', page >= pages)}
    </td></tr>`;
}

// -------------------------------------------------------------
// TIENDA
// -------------------------------------------------------------
let shopPage = 1;
let shopAllIds = [];
async function loadShop(page) {
    if (page) shopPage = page;
    const params = `shop_list&search=${encodeURIComponent(document.getElementById('shop-search').value.trim())}` +
        `&category=${encodeURIComponent(document.getElementById('shop-category').value)}` +
        `&filter=${encodeURIComponent(document.getElementById('shop-filter').value)}` +
        `&page=${shopPage}&per_page=100`;
    const res = await apiCall(params);
    const tbody = document.getElementById('shop-table-body');
    if (!res.ok) { tbody.innerHTML = `<tr><td colspan="7" class="text-center">${escapeHtml(res.error)}</td></tr>`; return; }
    shopRows = res.items;
    shopAllIds = res.ids_all || [];
    shopPage = res.page;
    const catSel = document.getElementById('shop-category');
    if (catSel.options.length <= 1 && res.categories) {
        res.categories.forEach(c => { const o = document.createElement('option'); o.value = c; o.textContent = c; catSel.appendChild(o); });
    }
    document.getElementById('shop-default').checked = res.default_enabled;
    document.getElementById('shop-default-text').innerText = res.default_enabled
        ? 'Ítems sin configurar: COMO EL JUEGO ORIGINAL (se ven los que el juego trae a la venta)'
        : 'Ítems sin configurar: OCULTOS (solo se ve lo que actives a mano)';
    document.getElementById('shop-counts').innerHTML =
        `<b class="text-green">${res.counts.on}</b> a la venta en el juego &bull; <b class="text-red">${res.counts.off}</b> ocultos`;
    if (!shopRows.length) { tbody.innerHTML = '<tr><td colspan="7" class="text-center">Ningún ítem coincide con el filtro.</td></tr>'; return; }
    const price = p => (p && p.length && p.some(v => v > 0 && v < 4294967295)) ? p.filter(v => v > 0).map(v => v.toLocaleString()).join(' / ') : '';
    tbody.innerHTML = shopRows.map(it => `
        <tr class="${it.enabled ? 'row-on' : 'row-off'}">
            <td class="col-img">${itemThumb(it)}</td>
            <td><strong>#${it.id}</strong></td>
            <td>${escapeHtml(it.name)}${it.client_on_sale ? '' : ' <small class="text-red">(el juego original no lo vende)</small>'}</td>
            <td>${escapeHtml(it.category)}${it.mode ? ' · ' + escapeHtml(it.mode) : ''}</td>
            <td><span class="status-badge ${it.enabled ? 'status-online' : 'status-offline'}">${it.enabled ? 'A LA VENTA' : 'OCULTO'}</span>
                ${it.explicit ? '' : '<br><small>(sin configurar)</small>'}</td>
            <td>${storeCell(it)}</td>
            <td>${it.sellable
                ? `<button class="btn btn-sm ${it.enabled ? 'btn-danger' : 'btn-primary'}" onclick="shopToggle([${it.id}], ${it.enabled ? 0 : 1})">${it.enabled ? 'Ocultar' : 'Poner a la venta'}</button>`
                : '<small>Sin precio: elija tienda y precio</small>'}</td>
        </tr>`).join('') + pagerRow(7, res.page, res.pages, res.total, 'loadShop');
}

// Tienda y precio de un ítem: Item Shop (oro), Item Shop (cash) o WC Shop; precio de la duración más corta.
function storeCell(it) {
    const cur = it.store || it.store_orig;
    const fmt = a => (a || []).map(v => Number(v).toLocaleString()).join(' / ');
    const orig = [it.price_gold && it.price_gold.length ? `${fmt(it.price_gold)} G` : '',
                  it.price_wc && it.price_wc.length ? `${fmt(it.price_wc)} WC` : '',
                  it.price_ap && it.price_ap.length ? `${fmt(it.price_ap)} cash` : ''].filter(Boolean).join(' · ');
    return `<div class="store-cell">
        <select id="store-${it.id}" class="store-select is-${cur}" onchange="this.className='store-select is-'+this.value">
            <option value="item" ${cur === 'item' ? 'selected' : ''}>Item Shop (oro)${it.store_orig === 'item' ? ' · original' : ''}</option>
            <option value="cash" ${cur === 'cash' ? 'selected' : ''}>Item Shop (cash)${it.store_orig === 'cash' ? ' · original' : ''}</option>
            <option value="wc" ${cur === 'wc' ? 'selected' : ''}>WC Shop${it.store_orig === 'wc' ? ' · original' : ''}</option>
        </select>
        <input type="number" id="price-${it.id}" class="price-input" min="0" max="99999999" placeholder="precio" title="Precio en la moneda de la tienda elegida (duración más corta)" value="${it.price || ''}">
        <button class="btn btn-sm btn-secondary" onclick="saveStore(${it.id})">Guardar</button>
        ${it.store || it.price ? `<button class="btn btn-sm btn-secondary" title="Volver a la tienda y precio originales" onclick="resetStore(${it.id})">&#8634;</button>` : ''}
        <div><small>${it.store || it.price ? '<b class="text-gold">Cambiado en el panel</b> · ' : ''}Original: ${orig || 'sin precio'}</small></div>
    </div>`;
}

async function saveStore(id) {
    const it = shopRows.find(r => Number(r.id) === id);
    const store = document.getElementById('store-' + id).value;
    const price = Number(document.getElementById('price-' + id).value || 0);
    const target = store === 'wc' ? it.price_wc : (store === 'cash' ? it.price_ap : it.price_gold);
    if (!price && !(target && target.length) && !(it.price_gold.length || it.price_wc.length || it.price_ap.length))
        return toast('Este ítem no tiene precio en el juego: escriba un precio.');
    const res = await apiCall('shop_set_store', 'POST', { item_ids: String(id), store: store === it.store_orig && !price ? '' : store, price,
        reason: `Tienda: ${({wc: 'WC Shop', cash: 'Item Shop (cash)', item: 'Item Shop (oro)'})[store]}${price ? ' ' + price : ''}` });
    if (!res.ok) return toast(res.error || 'No se pudo guardar.');
    loadShop(shopPage);
}

async function resetStore(id) {
    const res = await apiCall('shop_set_store', 'POST', { item_ids: String(id), store: '', price: 0, reason: 'Tienda original' });
    if (!res.ok) return toast(res.error || 'No se pudo guardar.');
    loadShop(shopPage);
}

async function shopToggle(ids, enabled, reason) {
    const res = await apiCall('shop_toggle', 'POST', { item_ids: ids.join(','), enabled, reason: reason || 'Cambio de tienda' });
    if (!res.ok) return toast(res.error || 'No se pudo cambiar la tienda.');
    loadShop(shopPage);
}

async function shopBulk(enabled) {
    if (!shopAllIds.length) return toast('No hay ítems listados.');
    const word = enabled ? 'PONER A LA VENTA' : 'OCULTAR';
    if (!confirm(`¿${word} los ${shopAllIds.length} ítems del filtro actual (todas las páginas)?`)) return;
    shopToggle(shopAllIds, enabled, `Cambio masivo (${shopAllIds.length} ítems)`);
}

async function setShopDefault(enabled) {
    const msg = enabled
        ? 'Los ítems que no haya configurado se verán como en el juego original. ¿Continuar?'
        : 'Lanzamiento gradual: solo se verán en la tienda los ítems que active a mano. ¿Continuar?';
    if (!confirm(msg)) { document.getElementById('shop-default').checked = !enabled; return; }
    const res = await apiCall('shop_set_default', 'POST', { enabled: enabled ? 1 : 0 });
    if (!res.ok) toast(res.error || 'No se pudo cambiar el modo.');
    loadShop();
}

// -------------------------------------------------------------
// CANALES
// -------------------------------------------------------------
async function loadChannels() {
    const res = await apiCall('channels_list');
    const tbody = document.getElementById('channels-table-body');
    if (!res.ok) { tbody.innerHTML = `<tr><td colspan="8" class="text-center">${escapeHtml(res.error)}</td></tr>`; return; }
    channelRows = res.channels;
    if (!channelRows.length) { tbody.innerHTML = '<tr><td colspan="8" class="text-center">No hay canales. Cree uno.</td></tr>'; return; }
    tbody.innerHTML = channelRows.map(c => `
        <tr>
            <td>#${c.id}</td>
            <td><strong>${escapeHtml(c.name)}</strong></td>
            <td>${c.port}${Number(c.port) !== 40707 ? ' <span class="text-red">(debe ser 40707)</span>' : ''}</td>
            <td>${Number(c.f2).toLocaleString()}</td>
            <td>${Number(c.f4) === 20 ? 'Novatos' : 'Normal'}</td>
            <td><span class="status-badge ${Number(c.enabled) ? 'status-online' : 'status-offline'}">${Number(c.enabled) ? 'SÍ' : 'OCULTO'}</span></td>
            <td><span class="status-badge ${Number(c.is_open) ? 'status-online' : 'status-offline'}">${Number(c.is_open) ? 'ABIERTO' : 'CERRADO'}</span></td>
            <td style="white-space:nowrap">
                <button class="btn btn-sm btn-secondary" onclick="editChannel(${c.id})">Editar</button>
                <button class="btn btn-sm btn-secondary" onclick="quickChannel(${c.id}, 'is_open')">${Number(c.is_open) ? 'Cerrar' : 'Abrir'}</button>
                <button class="btn btn-sm btn-secondary" onclick="quickChannel(${c.id}, 'enabled')">${Number(c.enabled) ? 'Ocultar' : 'Mostrar'}</button>
                <button class="btn btn-sm btn-danger" onclick="deleteChannel(${c.id}, ${jsArg(c.name)})">Borrar</button>
            </td>
        </tr>`).join('');
}

function editChannel(id) {
    const c = channelRows.find(x => Number(x.id) === id) || { id: 0, name: '', port: 40707, f2: 10000, f4: 0, enabled: 1, is_open: 1 };
    document.getElementById('channel-modal-title').innerText = id ? `Editar canal #${id}` : 'Nuevo canal';
    document.getElementById('ch-id').value = c.id;
    document.getElementById('ch-name').value = c.name;
    document.getElementById('ch-port').value = c.port;
    document.getElementById('ch-f2').value = c.f2;
    document.getElementById('ch-f4').value = Number(c.f4) === 20 ? '20' : '0';
    document.getElementById('ch-enabled').value = Number(c.enabled) ? '1' : '0';
    document.getElementById('ch-open').value = Number(c.is_open) ? '1' : '0';
    document.getElementById('ch-alert').style.display = 'none';
    document.getElementById('channel-modal').style.display = 'flex';
}

function closeChannelModal() { document.getElementById('channel-modal').style.display = 'none'; }

async function saveChannel(e) {
    e.preventDefault();
    const res = await apiCall('channel_save', 'POST', {
        id: document.getElementById('ch-id').value,
        name: document.getElementById('ch-name').value.trim(),
        port: document.getElementById('ch-port').value,
        f2: document.getElementById('ch-f2').value,
        f4: document.getElementById('ch-f4').value,
        enabled: document.getElementById('ch-enabled').value,
        is_open: document.getElementById('ch-open').value
    });
    if (res.ok) { closeChannelModal(); loadChannels(); }
    else {
        const a = document.getElementById('ch-alert');
        a.innerText = res.error || 'No se pudo guardar.';
        a.style.display = 'block';
    }
}

async function quickChannel(id, field) {
    const c = channelRows.find(x => Number(x.id) === id);
    if (!c) return;
    const data = { id: c.id, name: c.name, port: c.port, f2: c.f2, f4: c.f4, enabled: c.enabled, is_open: c.is_open };
    data[field] = Number(c[field]) ? 0 : 1;
    const res = await apiCall('channel_save', 'POST', data);
    if (!res.ok) toast(res.error || 'No se pudo cambiar el canal.');
    loadChannels();
}

async function deleteChannel(id, name) {
    if (!confirm(`¿Borrar el canal "${name}"? Para ocultarlo temporalmente use "Ocultar".`)) return;
    const res = await apiCall('channel_delete', 'POST', { id });
    if (!res.ok) toast(res.error || 'No se pudo borrar.');
    loadChannels();
}

// -------------------------------------------------------------
// MODOS Y MAPAS (rotación)
// -------------------------------------------------------------
let rulesData = { modes: [], maps: [] };
async function loadRules() {
    const res = await apiCall('rules_get');
    const mBox = document.getElementById('rules-modes');
    const pBox = document.getElementById('rules-maps');
    if (!res.ok) { mBox.innerHTML = pBox.innerHTML = `<p class="section-desc">${escapeHtml(res.error)}</p>`; return; }
    rulesData = res;
    const mapName = id => (res.maps.find(m => Number(m.id) === Number(id)) || {}).name || ('Mapa ' + id);
    const groups = {};
    res.modes.forEach(m => (groups[m.group] = groups[m.group] || []).push(m));
    mBox.innerHTML = Object.keys(groups).map(g => `
        <div class="rules-group">
            <div class="rules-group-title">${escapeHtml(g)}
                <span>
                    <button class="btn btn-sm btn-secondary" onclick="rulesGroup(${jsArg(g)}, 1)">Todo</button>
                    <button class="btn btn-sm btn-secondary" onclick="rulesGroup(${jsArg(g)}, 0)">Nada</button>
                </span>
            </div>
            ${groups[g].map(m => `
            <label class="rule-row ${m.enabled ? 'on' : 'off'}" title="${escapeHtml(m.maps.map(mapName).join(', '))}">
                <input type="checkbox" ${m.enabled ? 'checked' : ''} onchange="rulesSet('mode', [${jsArg(m.code)}], this.checked)">
                <span class="rule-name">${escapeHtml(m.name)}</span>
                <span class="rule-meta ${m.enabled && !m.active_maps ? 'text-red' : ''}">${m.active_maps}/${m.maps.filter(id => Number(id) !== 254).length} mapas activos</span>
            </label>`).join('')}
        </div>`).join('');
    const onModes = res.modes.filter(m => m.enabled);
    pBox.innerHTML = res.maps.map(p => {
        const usedBy = onModes.filter(m => m.maps.map(Number).includes(Number(p.id))).length;
        return `
        <label class="map-card ${p.enabled ? 'on' : 'off'}">
            <img src="img/maps/${p.id}.png" alt="" onerror="this.style.visibility='hidden'">
            <div class="map-info">
                <input type="checkbox" ${p.enabled ? 'checked' : ''} onchange="rulesSet('map', [${p.id}], this.checked)">
                <div>
                    <div class="map-name">${escapeHtml(p.name)}</div>
                    <small>${Number(p.id) === 254 ? 'Elige uno de la rotación' : `${usedBy} modos activos lo usan`}</small>
                </div>
                <span class="status-badge ${p.enabled ? 'status-online' : 'status-offline'}">${p.enabled ? 'ACTIVO' : 'APAGADO'}</span>
            </div>
        </label>`;
    }).join('');
    const onMaps = res.maps.filter(m => m.enabled && Number(m.id) !== 254).length;
    const dead = onModes.filter(m => !m.active_maps).length;
    document.getElementById('rules-summary').innerHTML =
        `<b class="text-green">${onModes.length}</b>/${res.modes.length} modos &bull; <b class="text-green">${onMaps}</b>/${res.maps.length - 1} mapas activos` +
        (dead ? ` &bull; <b class="text-red">${dead} modo(s) sin ningún mapa activo</b>` : '');
}

async function rulesSet(kind, ids, enabled) {
    const res = await apiCall('rules_set', 'POST', { kind, ids: ids.join(','), enabled: enabled ? 1 : 0 });
    if (!res.ok) toast(res.error || 'No se pudo guardar.');
    loadRules();
}

function rulesGroup(group, enabled) {
    rulesSet('mode', rulesData.modes.filter(m => m.group === group).map(m => m.code), enabled);
}

function rulesBulk(kind, enabled) {
    const ids = kind === 'mode' ? rulesData.modes.map(m => m.code) : rulesData.maps.map(m => m.id);
    if (!enabled && !confirm('¿Apagar todos los mapas? Encienda después los que quiera en la rotación.')) return;
    rulesSet(kind, ids, enabled);
}

// -------------------------------------------------------------
// CLANES / AUDITORIA
// -------------------------------------------------------------
async function loadClans() {
    const res = await apiCall('clans_list');
    const tbody = document.getElementById('clans-table-body');
    if (!res.ok || !res.clans || !res.clans.length) {
        tbody.innerHTML = '<tr><td colspan="7" class="text-center">No hay clanes registrados en el servidor.</td></tr>';
        return;
    }
    tbody.innerHTML = res.clans.map(c => `
        <tr>
            <td>#${c.id}</td>
            <td><strong>${escapeHtml(c.name)}</strong></td>
            <td>${escapeHtml(c.leader_name || 'Desconocido')}</td>
            <td>${c.members_count || 0}</td>
            <td>Lvl ${c.level}</td>
            <td>${Number(c.exp).toLocaleString()}</td>
            <td>${c.win} V / ${c.lose} D</td>
        </tr>`).join('');
}

async function loadAuditLogs() {
    const search = document.getElementById('audit-search').value.trim();
    const res = await apiCall(`audit_logs&search=${encodeURIComponent(search)}`);
    const tbody = document.getElementById('audit-table-body');
    if (!res.ok || !res.logs || !res.logs.length) {
        tbody.innerHTML = '<tr><td colspan="9" class="text-center">No hay registros de auditoría.</td></tr>';
        return;
    }
    tbody.innerHTML = res.logs.map(l => `
        <tr>
            <td>#${l.id}</td>
            <td>${escapeHtml(l.created_at)}</td>
            <td><strong>${escapeHtml(l.admin_username)}</strong></td>
            <td><span class="role-badge">${escapeHtml(l.action)}</span></td>
            <td>${escapeHtml(l.target_account)}</td>
            <td><code>${escapeHtml(l.old_value || '-')}</code></td>
            <td><code>${escapeHtml(l.new_value || '-')}</code></td>
            <td>${escapeHtml(l.reason)}</td>
            <td>${escapeHtml(l.ip_address || '-')}</td>
        </tr>`).join('');
}

function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

// Safe string literal for an inline onclick="fn(...)" attribute.
function jsArg(str) { return escapeHtml(JSON.stringify(String(str ?? ''))); }

function closeModal() { document.getElementById('generic-modal').style.display = 'none'; }


// -------------------------------------------------------------
// v1.6.29: DISEÑOS PROPIOS (custom skins / backpacks of this server) + give them to an account
// -------------------------------------------------------------
let designGroups = [];
let designUserTimer = null;
let designUsers = [];

async function loadDesigns() {
    const box = document.getElementById('designs-groups');
    const res = await apiCall('designs');
    if (!res.ok) { box.innerHTML = `<div class="section-desc">${escapeHtml(res.error || 'No se pudo cargar la lista.')}</div>`; return; }
    designGroups = res.groups || [];
    box.innerHTML = designGroups.map((g, gi) => `
        <div class="design-group">
            <div class="design-group-head">
                <div>
                    <h4>${escapeHtml(g.name)}</h4>
                    <div class="section-desc" style="margin:2px 0 0 0">${escapeHtml(g.desc || '')}</div>
                </div>
                ${g.items.length > 1 ? `<button class="btn btn-sm btn-primary" onclick="giveDesignGroup(${gi})">Otorgar set completo (${g.items.length})</button>` : ''}
            </div>
            <div class="design-grid">
                ${g.items.map(it => `
                <div class="design-card">
                    <div class="design-img" onclick="${it.image ? `window.open('${it.image}','_blank')` : ''}">
                        ${it.image ? `<img src="${it.image}" alt="" loading="lazy">` : '<span class="section-desc">sin imagen</span>'}
                    </div>
                    <div class="design-info">
                        <b>${escapeHtml(it.name)}</b>
                        <small>${escapeHtml(it.kind || '')} · código ${it.id}${it.game_name ? ' · ' + escapeHtml(it.game_name) : ''}</small>
                        <small class="${it.owners ? 'text-green' : ''}">Lo tienen ${it.owners} cuenta(s)</small>
                    </div>
                    <button class="btn btn-sm btn-secondary" onclick="giveDesigns([${it.id}], ${JSON.stringify(escapeHtml(it.name)).replace(/"/g, '&quot;')})">Otorgar</button>
                </div>`).join('')}
            </div>
        </div>`).join('');
}

function designUserSearch() {
    clearTimeout(designUserTimer);
    designUserTimer = setTimeout(async () => {
        const q = document.getElementById('design-user').value.trim().replace(/^#/, '');
        const info = document.getElementById('design-user-info');
        if (q.length < 1) { info.textContent = ''; return; }
        const m = q.match(/#(\d+)\)?$/);
        const res = await apiCall('accounts_list&search=' + encodeURIComponent(m ? m[1] : q));
        designUsers = res.ok ? res.accounts : [];
        document.getElementById('design-user-list').innerHTML = designUsers.slice(0, 20)
            .map(a => `<option value="${escapeHtml(a.username)} (#${a.id})">${escapeHtml(a.callsign || '')}</option>`).join('');
        const u = designResolveUser();
        info.innerHTML = u ? `Cuenta: <b>${escapeHtml(u.username)}</b> (#${u.id}) · ${escapeHtml(u.callsign || '')}`
                           : (designUsers.length ? `${designUsers.length} coincidencia(s): elija una de la lista` : 'Sin coincidencias');
    }, 250);
}

function designResolveUser() {
    const v = document.getElementById('design-user').value.trim();
    const m = v.match(/#(\d+)\)?$/) || v.match(/^(\d+)$/);
    if (m) return designUsers.find(a => Number(a.id) === Number(m[1])) || { id: Number(m[1]), username: '#' + m[1], callsign: '' };
    const exact = designUsers.filter(a => a.username.toLowerCase() === v.toLowerCase() || (a.callsign || '').toLowerCase() === v.toLowerCase());
    return exact.length === 1 ? exact[0] : null;
}

async function giveDesigns(ids, label) {
    const u = designResolveUser();
    if (!u) return toast('Primero elija la cuenta destino (escriba el usuario y selecciónelo de la lista).');
    const days = Number(document.getElementById('design-duration').value);
    const reason = document.getElementById('design-reason').value.trim() || 'Diseño propio';
    const dur = days ? `${days} día(s)` : 'PERMANENTE';
    if (!confirm(`¿Otorgar "${label}" a ${u.username} (#${u.id}) por ${dur}?`)) return;
    const ok = [], bad = [];
    const nameOf = id => { for (const g of designGroups) for (const it of g.items) if (Number(it.id) === Number(id)) return it.name; return '#' + id; };
    for (const id of ids) {
        const res = await apiCall('give_item', 'POST', { user_id: u.id, item_id: id, duration_days: days, reason: reason + ' (Diseños propios)' });
        if (res.ok) ok.push(nameOf(id)); else bad.push(`${nameOf(id)}: ${res.error || 'error'}`);
    }
    toast((ok.length ? `Entregado a ${u.username}: ${ok.join(', ')}.\nLo verá al reconectar o reabrir el inventario.` : '') +
          (bad.length ? `\nNo se pudo: ${bad.join(' | ')}` : ''));
    loadDesigns();
}

function giveDesignGroup(gi) {
    const g = designGroups[gi];
    giveDesigns(g.items.map(it => it.id), g.name + ' (set completo)');
}
