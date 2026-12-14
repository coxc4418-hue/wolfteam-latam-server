<?php
// Prevent page caching
header('Cache-Control: no-store, no-cache, must-revalidate, max-age=0');
header('Pragma: no-cache');
header('Expires: Thu, 01 Jan 1970 00:00:00 GMT');
$v = filemtime(__DIR__ . '/app.js') ?: time();
$vc = filemtime(__DIR__ . '/style.css') ?: time();
?>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <meta http-equiv="Cache-Control" content="no-cache, no-store, must-revalidate">
    <meta http-equiv="Pragma" content="no-cache">
    <meta http-equiv="Expires" content="0">
    <title>WolfTeam LATAM | Panel de Control Administrativo</title>
    <link rel="preconnect" href="https://fonts.googleapis.com">
    <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
    <link href="https://fonts.googleapis.com/css2?family=Orbitron:wght@600;800;900&family=Rajdhani:wght@500;600;700&family=Inter:wght@400;500;600;700&display=swap" rel="stylesheet">
    <link rel="stylesheet" href="style.css?v=<?php echo $vc; ?>">
</head>
<body>
    <!-- App Container -->
    <div id="app">
        <!-- Auth Overlay (shown when not logged in) -->
        <div id="auth-modal" class="auth-overlay">
            <div class="auth-card">
                <div class="auth-header">
                    <div class="auth-logo-wrap">
                        <img src="logo.png" alt="WolfTeam LATAM" class="auth-logo" onerror="this.style.display='none'">
                    </div>
                    <div class="brand-badge">WOLFTEAM LATAM &bull; SERVIDOR PRIVADO</div>
                    <h1 class="auth-title">PANEL DE CONTROL</h1>
                    <p class="auth-subtitle">Acceso Administrativo Seguro &amp; Autoritativo</p>
                </div>
                <form id="login-form" onsubmit="handleLogin(event)">
                    <div class="form-group">
                        <label>OPERADOR / USUARIO</label>
                        <input type="text" id="login-username" placeholder="superadmin" required autocomplete="username">
                    </div>
                    <div class="form-group">
                        <label>CLAVE DE SEGURIDAD</label>
                        <input type="password" id="login-password" placeholder="••••••••••••" required autocomplete="current-password">
                    </div>
                    <div id="login-alert" class="alert-box" style="display:none;"></div>
                    <button type="submit" class="btn btn-primary btn-block">ACCEDER AL SISTEMA</button>
                    <div class="auth-footer">
                        <span>ROLES: SUPERADMIN &bull; ADMIN &bull; MODERATOR</span>
                    </div>
                </form>
            </div>
        </div>

        <!-- Main Layout -->
        <div id="main-layout" class="layout-container" style="display:none;">
            <!-- Sidebar -->
            <aside class="sidebar">
                <div class="sidebar-header">
                    <div class="brand-logo">
                        <img src="logo.png" alt="WT" class="sidebar-logo" onerror="this.style.display='none'">
                        <div class="brand-text">
                            <span class="brand-title">WOLFTEAM</span>
                            <span class="brand-edition">LATAM &bull; CLÁSICO</span>
                        </div>
                    </div>
                    <div class="admin-pill">
                        <span id="nav-user-role" class="role-badge role-superadmin">---</span>
                        <span id="nav-username" class="operator-name">---</span>
                    </div>
                </div>

                <nav class="sidebar-nav">
                    <div class="nav-section">SUPERVISIÓN</div>
                    <a href="#dashboard" class="nav-item active" onclick="switchTab('dashboard')">
                        <span class="nav-icon">📊</span> Dashboard
                    </a>
                    <a href="#server" class="nav-item" onclick="switchTab('server')">
                        <span class="nav-icon">📡</span> Monitor de Servidor
                    </a>

                    <div class="nav-section">GESTIÓN DE JUGADORES</div>
                    <a href="#accounts" class="nav-item" onclick="switchTab('accounts')">
                        <span class="nav-icon">👥</span> Cuentas
                    </a>
                    <a href="#characters" class="nav-item" onclick="switchTab('characters')">
                        <span class="nav-icon">🎖️</span> Personajes & Loadout
                    </a>
                    <a href="#inventory" class="nav-item" onclick="switchTab('inventory')">
                        <span class="nav-icon">🎒</span> Inventario
                    </a>
                    <a href="#progression" class="nav-item" onclick="switchTab('progression')">
                        <span class="nav-icon">📈</span> Progresión & EXP
                    </a>

                    <div class="nav-section">ECONOMÍA & DIVISAS</div>
                    <a href="#currency" class="nav-item" onclick="switchTab('currency')">
                        <span class="nav-icon">💰</span> Gestión GP & Cash
                    </a>

                    <div class="nav-section">JUEGO</div>
                    <a href="#shop" class="nav-item" onclick="switchTab('shop')">
                        <span class="nav-icon">🛒</span> Tienda (activar ítems)
                    </a>
                    <a href="#channels" class="nav-item" onclick="switchTab('channels')">
                        <span class="nav-icon">🌐</span> Canales
                    </a>
                    <a href="#rules" class="nav-item" onclick="switchTab('rules')">
                        <span class="nav-icon">🗺️</span> Modos y Mapas
                    </a>

                    <div class="nav-section">ARSENAL & ELEMENTOS</div>
                    <a href="#weapons" class="nav-item" onclick="switchTab('weapons')">
                        <span class="nav-icon">🔫</span> Armas
                    </a>
                    <a href="#wolves" class="nav-item" onclick="switchTab('wolves')">
                        <span class="nav-icon">🐺</span> Lobos, Mochilas & Poderes
                    </a>
                    <a href="#catalog" class="nav-item" onclick="switchTab('catalog')">
                        <span class="nav-icon">📖</span> Catálogo Real
                    </a>
                    <a href="#designs" class="nav-item" onclick="switchTab('designs')">
                        <span class="nav-icon">🎨</span> Diseños Propios
                    </a>

                    <div class="nav-section">HERRAMIENTAS & COMUNIDAD</div>
                    <a href="#give-item" class="nav-item" onclick="switchTab('give-item')">
                        <span class="nav-icon">🎁</span> Entregar Ítem
                    </a>
                    <a href="#clans" class="nav-item" onclick="switchTab('clans')">
                        <span class="nav-icon">🛡️</span> Clanes / Prides
                    </a>
                    <a href="#audit" class="nav-item" onclick="switchTab('audit')">
                        <span class="nav-icon">📜</span> Registro de Auditoría
                    </a>
                </nav>

                <div class="sidebar-footer">
                    <button class="btn btn-secondary btn-block" style="margin-bottom:8px" onclick="changeOwnPassword()">Cambiar mi clave</button>
                    <button class="btn btn-logout" onclick="handleLogout()">Cerrar Sesión</button>
                </div>
            </aside>

            <!-- Main Content Area -->
            <main class="main-content">
                <!-- Topbar -->
                <header class="topbar">
                    <div class="topbar-title-wrap">
                        <h2 id="view-title">Dashboard Operacional</h2>
                        <span class="topbar-meta">Servidor VPS Autónomo &bull; Generación Clásica</span>
                    </div>
                    <div class="topbar-actions">
                        <div class="live-indicator">
                            <span class="status-dot dot-online"></span>
                            <span>PLATAFORMA ACTIVA</span>
                        </div>
                    </div>
                </header>

                <div class="content-body">
                    <!-- SECTION: DASHBOARD -->
                    <div id="tab-dashboard" class="tab-pane active">
                        <div class="stats-grid">
                            <div class="stat-card">
                                <div class="stat-label">CUENTAS REGISTRADAS</div>
                                <div class="stat-val" id="stat-total-users">-</div>
                                <div class="stat-sub">Base de datos de jugadores</div>
                            </div>
                            <div class="stat-card">
                                <div class="stat-label">CUENTAS ACTIVAS</div>
                                <div class="stat-val text-green" id="stat-active-users">-</div>
                                <div class="stat-sub">Sin sanciones vigentes</div>
                            </div>
                            <div class="stat-card">
                                <div class="stat-label">CUENTAS BLOQUEADAS</div>
                                <div class="stat-val text-red" id="stat-banned-users">-</div>
                                <div class="stat-sub">Sancionadas administrativamente</div>
                            </div>
                            <div class="stat-card">
                                <div class="stat-label">TOTAL GP EN CIRCULACIÓN</div>
                                <div class="stat-val text-gold" id="stat-total-gp">-</div>
                                <div class="stat-sub">Economía in-game</div>
                            </div>
                            <div class="stat-card">
                                <div class="stat-label">TOTAL CASH</div>
                                <div class="stat-val text-cyan" id="stat-total-cash">-</div>
                                <div class="stat-sub">Moneda del panel</div>
                            </div>
                            <div class="stat-card">
                                <div class="stat-label">ÍTEMS A LA VENTA</div>
                                <div class="stat-val text-gold" id="stat-shop">-</div>
                                <div class="stat-sub">Tienda del juego</div>
                            </div>
                            <div class="stat-card">
                                <div class="stat-label">CANALES CONFIGURADOS</div>
                                <div class="stat-val" id="stat-channels">-</div>
                                <div class="stat-sub">Lobby Broker Activo</div>
                            </div>
                        </div>

                        <div class="panel-box mt-4">
                            <div class="panel-box-header">
                                <h3>Actividad Administrativa Reciente</h3>
                                <button class="btn btn-sm btn-secondary" onclick="loadDashboard()">Actualizar</button>
                            </div>
                            <div class="table-responsive">
                                <table class="data-table">
                                    <thead>
                                        <tr>
                                            <th>FECHA</th>
                                            <th>OPERADOR</th>
                                            <th>ACCIÓN</th>
                                            <th>OBJETIVO</th>
                                            <th>MOTIVO</th>
                                        </tr>
                                    </thead>
                                    <tbody id="dashboard-recent-logs">
                                        <tr><td colspan="5" class="text-center">Cargando registros...</td></tr>
                                    </tbody>
                                </table>
                            </div>
                        </div>
                    </div>

                    <!-- SECTION: SERVER MONITOR -->
                    <div id="tab-server" class="tab-pane">
                        <div class="panel-box">
                            <div class="panel-box-header">
                                <h3>Estado de Microservicios WolfTeam</h3>
                                <button class="btn btn-sm btn-secondary" onclick="loadServerStatus()">Escanear Puertos</button>
                            </div>
                            <div class="services-grid" id="services-container">
                                <!-- Filled by JS -->
                            </div>
                        </div>
                        <div class="panel-box mt-4">
                            <div class="panel-box-header">
                                <h3>Arquitectura del Servidor</h3>
                            </div>
                            <div class="architecture-flow">
                                <div class="flow-step">1. LAUNCHER (HTTP:80)</div>
                                <div class="flow-arrow">&rarr;</div>
                                <div class="flow-step">2. LOGIN / CCOMM (TCP:8444)</div>
                                <div class="flow-arrow">&rarr;</div>
                                <div class="flow-step">3. BROKER / LOBBY (TCP:40706)</div>
                                <div class="flow-arrow">&rarr;</div>
                                <div class="flow-step">4. GAME SERVER (TCP:40707 &bull; UDP:40707-40709)</div>
                            </div>
                        </div>
                    </div>

                    <!-- SECTION: ACCOUNTS -->
                    <div id="tab-accounts" class="tab-pane">
                        <div class="panel-box">
                            <div class="panel-box-header">
                                <h3>Gestión de Cuentas de Jugador</h3>
                                <div class="header-tools">
                                    <input type="text" id="accounts-search" class="input-search" placeholder="Buscar por usuario o callsign..." onkeyup="if(event.key==='Enter') loadAccounts()">
                                    <button class="btn btn-sm btn-secondary" onclick="loadAccounts()">Buscar</button>
                                    <button class="btn btn-sm btn-primary" onclick="openCreateAccountModal()">+ Nueva Cuenta</button>
                                </div>
                            </div>
                            <div class="table-responsive">
                                <table class="data-table">
                                    <thead>
                                        <tr>
                                            <th>ID</th>
                                            <th>USUARIO</th>
                                            <th>CALLSIGN</th>
                                            <th>NIVEL</th>
                                            <th>GP</th>
                                            <th>ORO</th>
                                            <th>CASH (AP)</th>
                                            <th>WC</th>
                                            <th>K / D</th>
                                            <th>ESTADO</th>
                                            <th>ÚLTIMA CONEXIÓN</th>
                                            <th>ACCIONES</th>
                                        </tr>
                                    </thead>
                                    <tbody id="accounts-table-body">
                                        <tr><td colspan="12" class="text-center">Cargando cuentas...</td></tr>
                                    </tbody>
                                </table>
                            </div>
                        </div>
                    </div>

                    <!-- SECTION: CHARACTERS & LOADOUT -->
                    <div id="tab-characters" class="tab-pane">
                        <div class="panel-box">
                            <div class="panel-box-header">
                                <h3>Gestión de Personajes y Loadout de Combate</h3>
                            </div>
                            <p class="section-desc">Personajes que posee la cuenta, los slots guardados y el personaje activo de cada equipo (rojo / azul). Para dar un personaje use "Entregar Ítem" (los IDs 30000+ son personajes).</p>
                            <div class="search-bar-inline">
                                <input type="number" id="char-user-id" placeholder="ID de Usuario..." class="input-sm" onkeyup="if(event.key==='Enter') loadUserCharacters()">
                                <button class="btn btn-sm btn-primary" onclick="loadUserCharacters()">Ver Personajes</button>
                            </div>
                            <div id="characters-display" class="mt-4">
                                <div class="empty-state">Ingrese el ID de una cuenta para ver y configurar sus personajes.</div>
                            </div>
                        </div>
                    </div>

                    <!-- SECTION: INVENTORY -->
                    <div id="tab-inventory" class="tab-pane">
                        <div class="panel-box">
                            <div class="panel-box-header">
                                <h3>Inventario del Jugador</h3>
                                <div class="header-tools">
                                    <input type="number" id="inv-user-id" placeholder="ID Usuario..." class="input-sm" onkeyup="if(event.key==='Enter') loadUserInventory()">
                                    <button class="btn btn-sm btn-primary" onclick="loadUserInventory()">Cargar Inventario</button>
                                    <button class="btn btn-sm btn-secondary" onclick="giveToInventoryUser()">+ Entregar ítem</button>
                                </div>
                            </div>
                            <div id="inv-owner" class="section-desc"></div>
                            <div class="table-responsive mt-3">
                                <table class="data-table">
                                    <thead>
                                        <tr>
                                            <th>INV ID</th>
                                            <th>ITEM ID</th>
                                            <th>NOMBRE</th>
                                            <th>CATEGORÍA</th>
                                            <th>TIPO</th>
                                            <th>EQUIPADO</th>
                                            <th>DURACIÓN</th>
                                            <th>ACCIONES</th>
                                        </tr>
                                    </thead>
                                    <tbody id="inventory-table-body">
                                        <tr><td colspan="8" class="text-center">Ingrese un ID de usuario para inspeccionar su inventario.</td></tr>
                                    </tbody>
                                </table>
                            </div>
                        </div>
                    </div>

                    <!-- SECTION: CURRENCY (GP & CASH) -->
                    <div id="tab-currency" class="tab-pane">
                        <div class="panel-box">
                            <div class="panel-box-header">
                                <h3>Administración de Divisas (GP, Oro, Cash, WC)</h3>
                            </div>
                            <p class="section-desc">Los cambios se ven en el juego al volver a abrir la tienda o reconectar. Las compras con moneda <b>AP</b> descuentan de <b>Cash</b>.</p>
                            <form onsubmit="handleCurrencySubmit(event)" class="audit-form-grid">
                                <div class="form-group">
                                    <label>ID DE CUENTA OBJETIVO</label>
                                    <input type="number" id="curr-user-id" required placeholder="Ej. 1">
                                </div>
                                <div class="form-group">
                                    <label>DIVISA</label>
                                    <select id="curr-type">
                                        <option value="gold">Oro / Gold (compras con oro)</option>
                                        <option value="cash">AP / Cash (compras premium de la tienda)</option>
                                        <option value="wc">Wolf Coins (WC)</option>
                                        <option value="gp">GP (experiencia del rango)</option>
                                    </select>
                                </div>
                                <div class="form-group">
                                    <label>OPERACIÓN</label>
                                    <select id="curr-op">
                                        <option value="add">Añadir (+)</option>
                                        <option value="remove">Retirar (-)</option>
                                        <option value="set">Establecer Cantidad Fija (=)</option>
                                    </select>
                                </div>
                                <div class="form-group">
                                    <label>CANTIDAD</label>
                                    <input type="number" id="curr-amount" required min="0" max="999999999" placeholder="Ej. 50000">
                                </div>
                                <div class="form-group full-width">
                                    <label>MOTIVO OBLIGATORIO DE AUDITORÍA</label>
                                    <input type="text" id="curr-reason" required placeholder="Ej. Recompensa de evento de apertura / Corrección técnica">
                                </div>
                                <div class="form-group full-width">
                                    <button type="submit" class="btn btn-primary">EJECUTAR MODIFICACIÓN AUDITADA</button>
                                </div>
                            </form>
                        </div>
                    </div>

                    <!-- SECTION: WEAPONS / WOLVES / CATALOG -->
                    <div id="tab-weapons" class="tab-pane">
                        <div class="panel-box">
                            <div class="panel-box-header">
                                <h3>Armas (pistolas, rifles, subfusiles, francotiradores, escopetas, pesadas, cuchillos, granadas)</h3>
                                <button class="btn btn-sm btn-secondary" onclick="filterCatalog('Pistolas,Cuchillos,Rifles,Subfusiles,Francotiradores,Escopetas,Armas pesadas,Granadas','weapons-table-body')">Recargar Armas</button>
                            </div>
                            <div class="table-responsive">
                                <table class="data-table">
                                    <thead>
                                        <tr>
                                            <th>ITEM ID</th>
                                            <th>NOMBRE</th>
                                            <th>CATEGORÍA</th>
                                            <th>ACCIÓN</th>
                                        </tr>
                                    </thead>
                                    <tbody id="weapons-table-body">
                                        <tr><td colspan="4" class="text-center">Cargando arsenal...</td></tr>
                                    </tbody>
                                </table>
                            </div>
                        </div>
                    </div>

                    <div id="tab-wolves" class="tab-pane">
                        <div class="panel-box">
                            <div class="panel-box-header">
                                <h3>Lobos, Mochilas, Poderes (EX-Items) & Slots</h3>
                                <button class="btn btn-sm btn-secondary" onclick="filterCatalog('Lobos,Mochilas,EX-Items (poderes),Slots (poder / armas)','wolves-table-body')">Recargar</button>
                            </div>
                            <div class="table-responsive">
                                <table class="data-table">
                                    <thead>
                                        <tr>
                                            <th>ITEM ID</th>
                                            <th>NOMBRE</th>
                                            <th>CATEGORÍA</th>
                                            <th>ACCIÓN</th>
                                        </tr>
                                    </thead>
                                    <tbody id="wolves-table-body">
                                        <tr><td colspan="4" class="text-center">Cargando lobos...</td></tr>
                                    </tbody>
                                </table>
                            </div>
                        </div>
                    </div>

                    <div id="tab-catalog" class="tab-pane">
                        <div class="panel-box">
                            <div class="panel-box-header">
                                <h3>Catálogo General de Ítems Reales</h3>
                                <div class="header-tools">
                                    <input type="text" id="catalog-search" class="input-search" placeholder="Buscar ítem o ID..." onkeyup="if(event.key==='Enter') searchCatalog(1)">
                                    <button class="btn btn-sm btn-primary" onclick="searchCatalog(1)">Filtrar</button>
                                </div>
                            </div>
                            <div class="table-responsive">
                                <table class="data-table">
                                    <thead>
                                        <tr>
                                            <th class="col-img">IMAGEN</th>
                                            <th>ID</th>
                                            <th>NOMBRE</th>
                                            <th>CATEGORÍA</th>
                                            <th>TIPO</th>
                                            <th>ACCIÓN</th>
                                        </tr>
                                    </thead>
                                    <tbody id="catalog-table-body">
                                        <tr><td colspan="6" class="text-center">Cargando catálogo...</td></tr>
                                    </tbody>
                                </table>
                            </div>
                        </div>
                    </div>

                    <!-- SECTION: CUSTOM DESIGNS (v1.6.29) -->
                    <div id="tab-designs" class="tab-pane">
                        <div class="panel-box">
                            <div class="panel-box-header">
                                <h3>Diseños Propios de WolfTeam Latam</h3>
                            </div>
                            <p class="section-desc">Skins y mochilas creadas para este servidor (no existen en otros servidores). Elija la cuenta una vez y pulse <b>Otorgar</b> en el diseño, u <b>Otorgar set completo</b> en un grupo. El jugador lo verá al reconectar o reabrir el inventario.</p>
                            <div class="design-give-bar">
                                <div class="form-group">
                                    <label>CUENTA DESTINO (usuario, callsign o ID)</label>
                                    <input type="text" id="design-user" list="design-user-list" placeholder="Escriba para buscar..." oninput="designUserSearch()" autocomplete="off">
                                    <datalist id="design-user-list"></datalist>
                                    <small id="design-user-info" class="section-desc" style="margin:4px 0 0 0"></small>
                                </div>
                                <div class="form-group">
                                    <label>DURACIÓN</label>
                                    <select id="design-duration">
                                        <option value="0">Permanente</option>
                                        <option value="1">1 Día</option>
                                        <option value="7">7 Días</option>
                                        <option value="30" selected>30 Días</option>
                                        <option value="90">90 Días</option>
                                        <option value="365">365 Días</option>
                                    </select>
                                </div>
                                <div class="form-group">
                                    <label>MOTIVO</label>
                                    <input type="text" id="design-reason" value="Diseño propio" placeholder="Ej. Premio de evento">
                                </div>
                            </div>
                            <div id="designs-groups"><div class="section-desc">Cargando diseños...</div></div>
                        </div>
                    </div>

                    <!-- SECTION: GIVE ITEM -->
                    <div id="tab-give-item" class="tab-pane">
                        <div class="panel-box">
                            <div class="panel-box-header">
                                <h3>Entregar Ítem a Jugador</h3>
                            </div>
                            <form onsubmit="handleGiveItemSubmit(event)" class="audit-form-grid">
                                <div class="form-group">
                                    <label>ID DE CUENTA DESTINO</label>
                                    <input type="number" id="give-user-id" required placeholder="Ej. 1">
                                </div>
                                <div class="form-group">
                                    <label>ID REAL DEL ÍTEM</label>
                                    <input type="number" id="give-item-id" required placeholder="Ej. 2001" oninput="previewGiveItem()">
                                </div>
                                <div class="form-group">
                                    <label>ÍTEM SELECCIONADO</label>
                                    <input type="text" id="give-item-name" readonly placeholder="Escriba un ID o use Otorgar en el catálogo">
                                </div>
                                <div class="form-group">
                                    <label>DURACIÓN (DÍAS)</label>
                                    <select id="give-duration">
                                        <option value="0">Permanente (Sin Expiración)</option>
                                        <option value="1">1 Día</option>
                                        <option value="7">7 Días</option>
                                        <option value="30">30 Días</option>
                                        <option value="90">90 Días</option>
                                        <option value="365">365 Días</option>
                                    </select>
                                </div>
                                <div class="form-group full-width">
                                    <label>MOTIVO OBLIGATORIO DE ENTREGA</label>
                                    <input type="text" id="give-reason" required placeholder="Ej. Premio de torneo / Kit de bienvenida">
                                </div>
                                <div class="form-group full-width">
                                    <button type="submit" class="btn btn-primary">CONFIRMAR Y ENTREGAR ÍTEM</button>
                                </div>
                            </form>
                        </div>
                    </div>

                    <!-- SECTION: PROGRESSION -->
                    <div id="tab-progression" class="tab-pane">
                        <div class="panel-box">
                            <div class="panel-box-header">
                                <h3>Ajuste de Rango y GP</h3>
                            </div>
                            <form onsubmit="handleProgressionSubmit(event)" class="audit-form-grid">
                                <div class="form-group">
                                    <label>ID DE CUENTA</label>
                                    <input type="number" id="prog-user-id" required placeholder="Ej. 1">
                                </div>
                                <div class="form-group">
                                    <label>RANGO</label>
                                    <label class="switch-label"><input type="checkbox" id="prog-gm"> Cuenta GM (insignia GM)</label>
                                    <small>Si no es GM, el rango sale solo según el GP (61 grados, de Recruit a General).</small>
                                </div>
                                <div class="form-group">
                                    <label>NUEVA EXP (GP)</label>
                                    <input type="number" id="prog-gp" min="0" max="999999999" required placeholder="Ej. 500000">
                                </div>
                                <div class="form-group full-width">
                                    <label>MOTIVO DEL AJUSTE</label>
                                    <input type="text" id="prog-reason" required placeholder="Ej. Corrección por desincronización de rango">
                                </div>
                                <div class="form-group full-width">
                                    <button type="submit" class="btn btn-primary">APLICAR PROGRESIÓN</button>
                                </div>
                            </form>
                        </div>
                    </div>

                    <!-- SECTION: CLANS -->
                    <div id="tab-clans" class="tab-pane">
                        <div class="panel-box">
                            <div class="panel-box-header">
                                <h3>Clanes / Prides Registrados</h3>
                                <button class="btn btn-sm btn-secondary" onclick="loadClans()">Actualizar</button>
                            </div>
                            <div class="table-responsive">
                                <table class="data-table">
                                    <thead>
                                        <tr>
                                            <th>ID</th>
                                            <th>NOMBRE DEL CLAN</th>
                                            <th>LÍDER</th>
                                            <th>MIEMBROS</th>
                                            <th>NIVEL</th>
                                            <th>EXP</th>
                                            <th>VICTORIAS / DERROTAS</th>
                                        </tr>
                                    </thead>
                                    <tbody id="clans-table-body">
                                        <tr><td colspan="7" class="text-center">Cargando clanes...</td></tr>
                                    </tbody>
                                </table>
                            </div>
                        </div>
                    </div>

                    <!-- SECTION: SHOP -->
                    <div id="tab-shop" class="tab-pane">
                        <div class="panel-box">
                            <div class="panel-box-header">
                                <h3>Ítems a la venta en el juego</h3>
                                <div class="header-tools">
                                    <span id="shop-counts" class="section-desc" style="margin:0"></span>
                                </div>
                            </div>
                            <p class="section-desc">
                                <b>Bloqueado</b> = el ítem <b>desaparece de la tienda del juego</b> (los jugadores lo ven al volver a iniciar sesión)
                                y el servidor rechaza cualquier compra. Quien ya lo tiene lo conserva.<br>
                                <b>A la venta</b> = vuelve a la tienda en el siguiente inicio de sesión (los jugadores deben usar el launcher actualizado).<br>
                                Los ítems marcados <i>"el cliente no lo vende"</i> vienen desactivados en los archivos del propio juego
                                (eventos, ediciones especiales): para venderlos póngales una tienda y un precio.<br>
                                <b>Tienda y precio</b>: elija si el ítem sale en la <b>Item Shop</b> (se paga con oro) o en la <b>WC Shop</b> (se paga con WC)
                                y, si quiere, su precio (el de la duración más corta; las demás duraciones se ajustan en proporción). Precio vacío = el original.
                            </p>
                            <div class="shop-mode">
                                <label class="switch-label">
                                    <input type="checkbox" id="shop-default" onchange="setShopDefault(this.checked)">
                                    <span id="shop-default-text">Ítems sin configurar: COMO EL JUEGO ORIGINAL</span>
                                </label>
                                <span class="section-desc" style="margin:0">Desmárquelo para el <b>lanzamiento gradual</b>: todo queda bloqueado salvo lo que active a mano.</span>
                            </div>
                            <div class="search-bar-inline mt-3">
                                <input type="text" id="shop-search" class="input-search" placeholder="Buscar nombre o ID..." onkeyup="if(event.key==='Enter') loadShop(1)">
                                <select id="shop-category" onchange="loadShop(1)">
                                    <option value="">Todas las categorías</option>
                                </select>
                                <select id="shop-filter" onchange="loadShop(1)">
                                    <option value="all">Todos</option>
                                    <option value="on">Solo a la venta</option>
                                    <option value="off">Solo ocultos</option>
                                    <option value="changed">Solo los que cambié a mano</option>
                                    <option value="client">Solo los que el juego vende</option>
                                    <option value="itemshop">Solo Item Shop (oro)</option>
                                    <option value="wc">Solo WC Shop</option>
                                </select>
                                <button class="btn btn-sm btn-secondary" onclick="loadShop(1)">Buscar</button>
                                <button class="btn btn-sm btn-primary" onclick="shopBulk(1)">Poner a la venta los listados</button>
                                <button class="btn btn-sm btn-danger" onclick="shopBulk(0)">Ocultar los listados</button>
                            </div>
                            <div class="table-responsive mt-3">
                                <table class="data-table">
                                    <thead>
                                        <tr>
                                            <th class="col-img">IMAGEN</th>
                                            <th>ID</th>
                                            <th>NOMBRE</th>
                                            <th>CATEGORÍA</th>
                                            <th>ESTADO</th>
                                            <th>TIENDA Y PRECIO</th>
                                            <th>ACCIÓN</th>
                                        </tr>
                                    </thead>
                                    <tbody id="shop-table-body">
                                        <tr><td colspan="7" class="text-center">Cargando tienda...</td></tr>
                                    </tbody>
                                </table>
                            </div>
                        </div>
                    </div>

                    <!-- SECTION: CHANNELS -->
                    <div id="tab-channels" class="tab-pane">
                        <div class="panel-box">
                            <div class="panel-box-header">
                                <h3>Canales del lobby</h3>
                                <div class="header-tools">
                                    <button class="btn btn-sm btn-secondary" onclick="loadChannels()">Actualizar</button>
                                    <button class="btn btn-sm btn-primary" onclick="editChannel(0)">+ Nuevo Canal</button>
                                </div>
                            </div>
                            <p class="section-desc">
                                El juego lee esta lista cada vez que un jugador abre la selección de canal. "Visible" = aparece en la lista;
                                "Abierto" = se puede entrar. Todos los canales usan el mismo servidor de juego, así que el puerto debe ser <b>40707</b>.
                            </p>
                            <div class="table-responsive">
                                <table class="data-table">
                                    <thead>
                                        <tr>
                                            <th>ID</th>
                                            <th>NOMBRE</th>
                                            <th>PUERTO</th>
                                            <th>CAPACIDAD</th>
                                            <th>TIPO</th>
                                            <th>VISIBLE</th>
                                            <th>ABIERTO</th>
                                            <th>ACCIONES</th>
                                        </tr>
                                    </thead>
                                    <tbody id="channels-table-body">
                                        <tr><td colspan="8" class="text-center">Cargando canales...</td></tr>
                                    </tbody>
                                </table>
                            </div>
                        </div>
                    </div>

                    <!-- SECTION: MODOS Y MAPAS -->
                    <div id="tab-rules" class="tab-pane">
                        <div class="panel-box">
                            <div class="panel-box-header">
                                <h3>Rotación de modos y mapas</h3>
                                <div class="header-tools">
                                    <span id="rules-summary" class="section-desc" style="margin:0"></span>
                                    <button class="btn btn-sm btn-secondary" onclick="loadRules()">Actualizar</button>
                                </div>
                            </div>
                            <p class="section-desc">
                                Apague lo que no quiere que se juegue hoy. Si un jugador crea una sala (o cambia las reglas) con un modo o un mapa
                                <b>apagado</b>, el servidor cambia la sala al momento a uno <b>activo</b> y se lo avisa en el chat
                                ("Sala cambiada a…"). Los mapas activos se van <b>rotando</b> en orden, y "Mapa aleatorio" también sale de la rotación.
                                Los cambios valen para las salas nuevas a los pocos segundos, sin reiniciar nada.
                            </p>
                        </div>
                        <div class="panel-box mt-3">
                            <div class="panel-box-header">
                                <h3>Modos de juego</h3>
                                <div class="header-tools">
                                    <button class="btn btn-sm btn-primary" onclick="rulesBulk('mode', 1)">Activar todos</button>
                                </div>
                            </div>
                            <div id="rules-modes" class="rules-groups">Cargando modos...</div>
                        </div>
                        <div class="panel-box mt-3">
                            <div class="panel-box-header">
                                <h3>Mapas</h3>
                                <div class="header-tools">
                                    <button class="btn btn-sm btn-primary" onclick="rulesBulk('map', 1)">Activar todos</button>
                                    <button class="btn btn-sm btn-danger" onclick="rulesBulk('map', 0)">Apagar todos</button>
                                </div>
                            </div>
                            <div id="rules-maps" class="map-grid">Cargando mapas...</div>
                        </div>
                    </div>

                    <!-- SECTION: AUDIT LOGS -->
                    <div id="tab-audit" class="tab-pane">
                        <div class="panel-box">
                            <div class="panel-box-header">
                                <h3>Registro Inmutable de Auditoría</h3>
                                <div class="header-tools">
                                    <input type="text" id="audit-search" class="input-search" placeholder="Filtrar por admin, cuenta o acción..." onkeyup="if(event.key==='Enter') loadAuditLogs()">
                                    <button class="btn btn-sm btn-primary" onclick="loadAuditLogs()">Filtrar</button>
                                </div>
                            </div>
                            <div class="table-responsive">
                                <table class="data-table">
                                    <thead>
                                        <tr>
                                            <th>ID</th>
                                            <th>FECHA</th>
                                            <th>ADMIN</th>
                                            <th>ACCIÓN</th>
                                            <th>OBJETIVO</th>
                                            <th>VALOR ANTERIOR</th>
                                            <th>VALOR NUEVO</th>
                                            <th>MOTIVO</th>
                                            <th>IP</th>
                                        </tr>
                                    </thead>
                                    <tbody id="audit-table-body">
                                        <tr><td colspan="9" class="text-center">Cargando auditoría...</td></tr>
                                    </tbody>
                                </table>
                            </div>
                        </div>
                    </div>
                </div>
            </main>
        </div>
    </div>

    <!-- Modal: Crear Cuenta -->
    <div id="create-account-modal" class="modal-backdrop" style="display:none;" onclick="if(event.target===this) closeCreateModal()">
        <div class="modal-box modal-wide">
            <div class="modal-header">
                <h4>&#10133; Nueva Cuenta de Jugador</h4>
                <button class="modal-close" onclick="closeCreateModal()">&#215;</button>
            </div>
            <div class="modal-body">
                <form id="create-account-form" onsubmit="submitCreateAccount(event)">
                    <div class="audit-form-grid">
                        <div class="form-group">
                            <label>USUARIO (LOGIN) <span style="color:#e63946">*</span></label>
                            <input type="text" id="ca-username" required placeholder="ej. player01 (3-16 letras/n&#250;meros/_)" autocomplete="off" maxlength="16">
                        </div>
                        <div class="form-group">
                            <label>CONTRASE&#209;A <span style="color:#e63946">*</span></label>
                            <input type="password" id="ca-password" required placeholder="M&#237;nimo 4 caracteres" autocomplete="off">
                        </div>
                        <div class="form-group">
                            <label>CALLSIGN / NICKNAME <span style="color:#e63946">*</span></label>
                            <input type="text" id="ca-callsign" required placeholder="ej. xXWolfXx" autocomplete="off" maxlength="16">
                        </div>
                        <div class="form-group">
                            <label>CUENTA GM</label>
                            <label class="switch-label"><input type="checkbox" id="ca-gm"> Insignia GM (si no, rango segun GP; por defecto Sargento Junior)</label>
                        </div>
                        <div class="form-group">
                            <label>&#128081; ORO (GOLD)</label>
                            <input type="number" id="ca-gold" value="50000" min="0" max="999999999">
                        </div>
                        <div class="form-group">
                            <label>&#127981; GP (EXPERIENCIA / EXP)</label>
                            <input type="number" id="ca-gp" value="30000" min="0" max="999999999">
                        </div>
                        <div class="form-group">
                            <label>&#128176; CASH / AP (MONEDA PREMIUM)</label>
                            <input type="number" id="ca-cash" value="30000" min="0" max="999999999">
                        </div>
                        <div class="form-group">
                            <label>&#128310; WOLF COINS (WC)</label>
                            <input type="number" id="ca-wc" value="0" min="0" max="999999999">
                        </div>
                        <div class="form-group full-width">
                            <label>MOTIVO DE CREACI&#211;N</label>
                            <input type="text" id="ca-reason" value="Creaci&#243;n manual desde Panel Administrativo">
                        </div>
                    </div>
                    <div id="ca-alert" class="alert-box" style="display:none;"></div>
                    <div class="modal-actions">
                        <button type="button" class="btn btn-secondary" onclick="closeCreateModal()">Cancelar</button>
                        <button type="submit" class="btn btn-primary" id="ca-submit-btn">&#10004; CREAR CUENTA</button>
                    </div>
                </form>
            </div>
        </div>
    </div>

    <!-- Modal: Canal -->
    <div id="channel-modal" class="modal-backdrop" style="display:none;" onclick="if(event.target===this) closeChannelModal()">
        <div class="modal-box">
            <div class="modal-header">
                <h4 id="channel-modal-title">Canal</h4>
                <button class="modal-close" onclick="closeChannelModal()">&#215;</button>
            </div>
            <div class="modal-body">
                <form onsubmit="saveChannel(event)">
                    <input type="hidden" id="ch-id">
                    <div class="audit-form-grid">
                        <div class="form-group full-width">
                            <label>NOMBRE</label>
                            <input type="text" id="ch-name" required maxlength="40">
                        </div>
                        <div class="form-group">
                            <label>PUERTO</label>
                            <input type="number" id="ch-port" value="40707" min="1" max="65535" required>
                        </div>
                        <div class="form-group">
                            <label>CAPACIDAD</label>
                            <input type="number" id="ch-f2" value="10000" min="0">
                        </div>
                        <div class="form-group">
                            <label>TIPO</label>
                            <select id="ch-f4">
                                <option value="0">Normal</option>
                                <option value="20">Novatos (New Players)</option>
                            </select>
                        </div>
                        <div class="form-group">
                            <label>VISIBLE</label>
                            <select id="ch-enabled"><option value="1">Sí</option><option value="0">No (oculto)</option></select>
                        </div>
                        <div class="form-group">
                            <label>ABIERTO</label>
                            <select id="ch-open"><option value="1">Abierto</option><option value="0">Cerrado</option></select>
                        </div>
                    </div>
                    <div id="ch-alert" class="alert-box" style="display:none;"></div>
                    <div class="modal-actions">
                        <button type="button" class="btn btn-secondary" onclick="closeChannelModal()">Cancelar</button>
                        <button type="submit" class="btn btn-primary">GUARDAR</button>
                    </div>
                </form>
            </div>
        </div>
    </div>

    <!-- Modal genérico -->
    <div id="generic-modal" class="modal-backdrop" style="display:none;">
        <div class="modal-box">
            <div class="modal-header">
                <h4 id="modal-title">Confirmación Requerida</h4>
                <button class="modal-close" onclick="closeModal()">&#215;</button>
            </div>
            <div id="modal-body" class="modal-body"></div>
        </div>
    </div>

    <script src="app.js?v=<?php echo $v; ?>"></script>

    <!-- Vista ampliada de la imagen de un item -->
    <div id="item-image-modal" class="modal-backdrop" style="display:none;" onclick="if(event.target===this) closeItemImage()">
        <div class="modal-box item-image-box">
            <div class="modal-header">
                <h4 id="item-image-title">Ítem</h4>
                <button class="modal-close" onclick="closeItemImage()">&#215;</button>
            </div>
            <div class="modal-body item-image-body">
                <img id="item-image-big" alt="">
                <div id="item-image-info"></div>
            </div>
        </div>
    </div>
</body>
</html>
