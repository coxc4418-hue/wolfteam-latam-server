# Estructura del servidor WolfTeam Latam: roles, categorias y canales.
# El bot la crea con /setup. Si un canal o rol ya existe con un nombre parecido,
# lo reutiliza (lo renombra y lo mueve) en vez de duplicarlo.

SEP = "・"

# Colores de la marca
MORADO = 0x7B5CFF
DORADO = 0xF5C542
ROJO = 0xE0454B
VERDE = 0x3DDC97
CELESTE = 0x4FC3F7

# Roles de arriba hacia abajo. "staff" = ve el canal de staff y los tickets.
ROLES = [
    {"key": "fundador", "name": "👑 Fundador", "color": 0xF5C542, "hoist": True, "staff": True, "admin": True},
    {"key": "admin", "name": "🛡️ Administrador", "color": 0xE0454B, "hoist": True, "staff": True, "admin": True},
    {"key": "mod", "name": "⚔️ Moderador", "color": 0xFF8A3D, "hoist": True, "staff": True},
    {"key": "gm", "name": "🎮 Game Master", "color": 0xB05CFF, "hoist": True, "staff": True},
    {"key": "soporte", "name": "🧰 Soporte", "color": 0x4FC3F7, "hoist": True, "staff": True},
    {"key": "booster", "name": "🚀 Booster", "color": 0xFF73FA, "hoist": True},
    {"key": "pu", "name": "💎 Power User", "color": 0x00E5FF, "hoist": True},
    {"key": "campeon", "name": "🏆 Campeón de Torneo", "color": 0xFFD54F, "hoist": True},
    {"key": "alfa", "name": "🌕 Lobo Alfa", "color": 0xC9B8FF, "hoist": True},
    {"key": "manada", "name": "🐺 Manada", "color": 0x8E9AAF, "hoist": False},
    {"key": "bots", "name": "🤖 Bots", "color": 0x5865F2, "hoist": True},
    # Avisos
    {"key": "n_anuncios", "name": "🔔 Avisos de Anuncios", "color": 0, "mentionable": True},
    {"key": "n_eventos", "name": "🎉 Avisos de Eventos", "color": 0, "mentionable": True},
    {"key": "n_torneos", "name": "🏆 Avisos de Torneos", "color": 0, "mentionable": True},
    {"key": "n_sorteos", "name": "🎁 Avisos de Sorteos", "color": 0, "mentionable": True},
    {"key": "n_partida", "name": "🤝 Busco Partida", "color": 0, "mentionable": True},
    # Estilo de juego
    {"key": "w_rifle", "name": "🔫 Rifle", "color": 0},
    {"key": "w_sniper", "name": "🎯 Sniper", "color": 0},
    {"key": "w_escopeta", "name": "💥 Escopeta", "color": 0},
    {"key": "w_ametra", "name": "⚡ Ametralladora", "color": 0},
    {"key": "w_lobo", "name": "🐾 Main Lobo", "color": 0},
    # Paises
    {"key": "p_mx", "name": "🇲🇽 México", "color": 0},
    {"key": "p_pe", "name": "🇵🇪 Perú", "color": 0},
    {"key": "p_co", "name": "🇨🇴 Colombia", "color": 0},
    {"key": "p_ar", "name": "🇦🇷 Argentina", "color": 0},
    {"key": "p_cl", "name": "🇨🇱 Chile", "color": 0},
    {"key": "p_ve", "name": "🇻🇪 Venezuela", "color": 0},
    {"key": "p_ec", "name": "🇪🇨 Ecuador", "color": 0},
    {"key": "p_bo", "name": "🇧🇴 Bolivia", "color": 0},
    {"key": "p_otro", "name": "🌎 Otro país", "color": 0},
]

# Grupos que se eligen en #elige-tus-roles: (custom_id, texto, max elegibles, [(rol, descripcion)])
GRUPOS_ROLES = [
    ("roles:pais", "🌎 ¿De dónde eres?", 1, [
        ("p_mx", ""), ("p_pe", ""), ("p_co", ""), ("p_ar", ""), ("p_cl", ""),
        ("p_ve", ""), ("p_ec", ""), ("p_bo", ""), ("p_otro", ""),
    ]),
    ("roles:arma", "🔫 ¿Cuál es tu estilo de juego?", 5, [
        ("w_rifle", "Asalto a media distancia"),
        ("w_sniper", "Un tiro, una baja"),
        ("w_escopeta", "Cuerpo a cuerpo"),
        ("w_ametra", "Lluvia de balas"),
        ("w_lobo", "Garras y mordidas"),
    ]),
    ("roles:avisos", "🔔 ¿Qué avisos quieres recibir?", 5, [
        ("n_anuncios", "Novedades y mantenimientos"),
        ("n_eventos", "Eventos con premios"),
        ("n_torneos", "Inscripciones a torneos"),
        ("n_sorteos", "Sorteos de oro, WC e items"),
        ("n_partida", "Te etiquetan cuando buscan gente"),
    ]),
]

# Visibilidad de cada categoria:
#   stats      -> todos ven, nadie entra (contadores)
#   verify     -> solo los NO verificados
#   public     -> la manada (verificados)
#   staff      -> solo staff
CATEGORIAS = [
    {"key": "cat_stats", "name": "📊 ━━ WOLFTEAM LATAM ━━", "vis": "stats", "channels": [
        {"key": "st_miembros", "type": "voice", "name": "👥 Miembros: 0"},
        {"key": "st_manada", "type": "voice", "name": "🐺 Manada: 0"},
        {"key": "st_online", "type": "voice", "name": "🟢 En línea: 0"},
    ]},
    {"key": "cat_verify", "name": "🔐 ━━ ENTRADA ━━", "vis": "verify", "channels": [
        {"key": "verificate", "name": f"✅{SEP}verificate", "readonly": True,
         "topic": "Pulsa el botón para entrar a la manada de WolfTeam Latam.",
         "alias": ["verificacion", "verificar", "verify"]},
    ]},
    {"key": "cat_info", "name": "🌕 ━━ INFORMACIÓN ━━", "vis": "public", "channels": [
        {"key": "bienvenidas", "name": f"🐺{SEP}bienvenidas", "readonly": True,
         "topic": "Cada nuevo lobo que se une a la manada.", "alias": ["bienvenida", "bienvenidos", "welcome"]},
        {"key": "reglas", "name": f"📜{SEP}reglas", "readonly": True,
         "topic": "Lee las reglas antes de jugar. No saberlas no te salva del ban.",
         "alias": ["bienvenidoreglas", "normas", "rules"]},
        {"key": "anuncios", "name": f"📢{SEP}anuncios", "readonly": True, "news": True,
         "topic": "Noticias oficiales de WolfTeam Latam.", "alias": ["announcements", "noticias"]},
        {"key": "actualizaciones", "name": f"🔄{SEP}actualizaciones", "readonly": True,
         "topic": "Parches, versiones del launcher y cambios del juego.", "alias": ["updates", "parches"]},
        {"key": "descargar", "name": f"📥{SEP}descargar-juego", "readonly": True,
         "topic": "Descarga el instalador y crea tu cuenta.",
         "alias": ["descargarjuegoregistro", "descargas", "descargar", "download"]},
        {"key": "roles", "name": f"🎭{SEP}elige-tus-roles", "readonly": True,
         "topic": "Elige tu país, tu estilo y los avisos que quieres recibir.",
         "alias": ["roles", "autoroles", "eligetusroles"]},
        {"key": "faq", "name": f"❓{SEP}preguntas-frecuentes", "readonly": True,
         "topic": "Las dudas más comunes resueltas.", "alias": ["faq", "preguntas"]},
    ]},
    {"key": "cat_eventos", "name": "🔥 ━━ EVENTOS ━━", "vis": "public", "channels": [
        {"key": "eventos", "name": f"🎉{SEP}eventos", "readonly": True,
         "topic": "Eventos dentro del juego: doble oro, doble GP y más.", "alias": ["eventos", "events"]},
        {"key": "torneos", "name": f"🏆{SEP}torneos", "readonly": True,
         "topic": "Torneos oficiales, brackets y resultados.", "alias": ["torneos", "torneo"]},
        {"key": "sorteos", "name": f"🎁{SEP}sorteos", "readonly": True,
         "topic": "Sorteos de oro, Wolf Coins e items. Pulsa el botón para participar.",
         "alias": ["sorteos", "giveaways", "itemsparaforrartucuenta"]},
        {"key": "cupones", "name": f"🎟️{SEP}cupones", "readonly": True,
         "topic": "Códigos canjeables de oro, WC y GP. ¡Corre que se acaban!", "alias": ["cupones", "codigos"]},
        {"key": "hall", "name": f"⭐{SEP}salón-de-la-fama", "readonly": True,
         "topic": "Campeones, mejores jugadores y clanes legendarios.", "alias": ["salondelafama", "hall"]},
    ]},
    {"key": "cat_manada", "name": "💬 ━━ LA MANADA ━━", "vis": "public", "channels": [
        {"key": "general", "name": f"💬{SEP}general", "topic": "Charla libre de la manada. ¡Respeto ante todo!",
         "alias": ["general", "chat"]},
        {"key": "buscar", "name": f"🤝{SEP}buscar-partida", "slowmode": 30,
         "topic": "¿Buscas gente para jugar? Menciona @🤝 Busco Partida.", "alias": ["buscarpartida", "lfg"]},
        {"key": "clips", "name": f"📸{SEP}clips-y-capturas",
         "topic": "Tus mejores jugadas, capturas y clips.", "alias": ["clipsycapturas", "clips", "capturas"]},
        {"key": "clanes", "name": f"🛡️{SEP}clanes",
         "topic": "Recluta para tu clan o busca uno.", "alias": ["clanes", "clan", "prides"]},
        {"key": "memes", "name": f"😂{SEP}memes", "topic": "Memes de WolfTeam y de la vida.", "alias": ["memes"]},
        {"key": "sugerencias", "name": f"💡{SEP}sugerencias", "slowmode": 60,
         "topic": "Propón mejoras. El bot añade votos ✅ / ❌ automáticamente.", "alias": ["sugerencias", "ideas"]},
        {"key": "comandos", "name": f"🤖{SEP}comandos-bot", "topic": "Usa aquí los comandos del bot.",
         "alias": ["comandos", "bots", "comandosbot"]},
    ]},
    {"key": "cat_soporte", "name": "🛠️ ━━ SOPORTE ━━", "vis": "public", "channels": [
        {"key": "tickets", "name": f"🎫{SEP}abrir-ticket", "readonly": True,
         "topic": "Abre un ticket privado con el staff.", "alias": ["abrirticket", "ticket", "tickets", "soporte"]},
        {"key": "bugs", "name": f"🐞{SEP}reportar-bugs", "slowmode": 60,
         "topic": "Describe el bug, cómo pasó y adjunta captura.", "alias": ["reportarbugs", "bugs"]},
    ]},
    {"key": "cat_voz", "name": "🔊 ━━ SALAS DE VOZ ━━", "vis": "public", "channels": [
        {"key": "v_lobby", "type": "voice", "name": "🏕️ Lobby de la Manada"},
        {"key": "v_p1", "type": "voice", "name": "🎮 Partida I", "limit": 8},
        {"key": "v_p2", "type": "voice", "name": "🎮 Partida II", "limit": 8},
        {"key": "v_p3", "type": "voice", "name": "🎮 Partida III", "limit": 8},
        {"key": "v_clan", "type": "voice", "name": "🛡️ Guerra de Clanes", "limit": 16},
        {"key": "v_torneo", "type": "voice", "name": "🏆 Torneo"},
        {"key": "v_chill", "type": "voice", "name": "🎵 Chill & Música"},
        {"key": "v_afk", "type": "voice", "name": "💤 AFK"},
    ]},
    {"key": "cat_staff", "name": "🔒 ━━ STAFF ━━", "vis": "staff", "channels": [
        {"key": "staff_chat", "name": f"🛡️{SEP}staff-chat", "topic": "Coordinación del staff.", "alias": ["staffchat", "staff", "moderadores"]},
        {"key": "logs", "name": f"📋{SEP}registros", "topic": "Entradas, salidas, verificaciones, tickets y mensajes borrados.", "alias": ["registros", "logs"]},
        {"key": "avisos_discord", "name": f"📡{SEP}avisos-discord", "topic": "Avisos de Discord para la comunidad.", "alias": ["avisosdiscord", "moderatoronly", "modonly"]},
        {"key": "v_staff", "type": "voice", "name": "🎙️ Reunión Staff"},
    ]},
    {"key": "cat_tickets", "name": "🎫 ━━ TICKETS ━━", "vis": "staff", "channels": []},
]

REGLAS = [
    ("🤝 Respeto ante todo", "Nada de insultos, racismo, acoso, amenazas ni discriminación. Las bromas pesadas también cuentan."),
    ("🚫 Cero trampas", "Hacks, cheats, macros o abusar de bugs = **ban permanente** en el juego y en Discord. Si encuentras un bug, repórtalo."),
    ("📵 Sin spam ni publicidad", "No inundes los chats, no hagas flood de menciones y no promociones otros servidores."),
    ("💸 Nada de ventas externas", "Prohibido vender o comprar cuentas, oro o items por dinero real fuera de los canales oficiales."),
    ("🔞 Contenido apropiado", "Nada de contenido +18, gore o perturbador. Aplica a mensajes, imágenes, nombres y avatares."),
    ("📂 Cada cosa en su canal", "Usa los canales para lo que son. Los reportes van por ticket, no en el general."),
    ("🔑 Cuida tu cuenta", "El staff **nunca** te pedirá tu contraseña. No compartas tus datos con nadie."),
    ("⚖️ La palabra del staff", "Las decisiones del staff son finales. Si no estás de acuerdo, apela con un ticket y con calma."),
]

FAQ = [
    ("¿Cómo descargo el juego?", "Ve a <#descargar>, baja el instalador, ejecútalo y abre **WolfTeam Latam** desde el acceso directo."),
    ("¿Cómo creo mi cuenta?", "Desde el mismo launcher: botón **Registrarse**. Máximo 3 cuentas por conexión al día."),
    ("Windows dice que el archivo es peligroso", "Es normal en juegos privados sin firma. Pulsa **Más información → Ejecutar de todas formas**."),
    ("Mis amigos no me ven en la sala", "Al abrir el launcher la primera vez acepta el permiso de administrador: crea la regla del Firewall que el juego necesita."),
    ("¿Cómo consigo Wolf Coins?", "Con eventos, sorteos, cupones del canal <#cupones> y en la tienda del juego."),
    ("Perdí mi cuenta o tengo un problema", "Abre un ticket en <#tickets> y un miembro del staff te ayuda."),
]
