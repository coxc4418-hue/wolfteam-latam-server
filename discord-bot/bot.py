# WolfBot - bot del Discord de WolfTeam Latam.
#   /setup        arma o repara todo el servidor (roles, canales, permisos, paneles)
#   /anuncio      publica un anuncio con estilo
#   /sorteo       crea un sorteo con boton
#   /cupon        publica un cupon canjeable
#   /evento       publica un evento
# Ademas: verificacion con captcha, roles por menu, tickets, bienvenidas con tarjeta,
# contadores de miembros, votos en sugerencias y registro de todo en #registros.
import asyncio
import datetime as dt
import io
import json
import os
import random
import re
import sys
import unicodedata

import discord
from discord import app_commands
from discord.ext import commands, tasks
from dotenv import load_dotenv

import gfx
import layout as L

try:
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
except Exception:
    pass
BASE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(BASE, "assets")
ESTADO = os.path.join(BASE, "estado.json")
load_dotenv(os.path.join(BASE, ".env"))

TOKEN = os.getenv("DISCORD_TOKEN", "").strip()
DESCARGA_URL = os.getenv("DESCARGA_URL", "").strip()
WEB_URL = os.getenv("WEB_URL", "").strip()
NOMBRE_SERVIDOR = os.getenv("NOMBRE_SERVIDOR", "WolfTeam Latam").strip()

intents = discord.Intents.default()
intents.members = True
intents.presences = True
intents.message_content = True
bot = commands.Bot(command_prefix="!wolf ", intents=intents, help_command=None)


# ---------------------------------------------------------------- estado
def cargar_estado():
    try:
        with open(ESTADO, encoding="utf-8") as f:
            return json.load(f)
    except Exception:
        return {}


estado = cargar_estado()


def guardar_estado():
    tmp = ESTADO + ".tmp"
    with open(tmp, "w", encoding="utf-8") as f:
        json.dump(estado, f, ensure_ascii=False, indent=1)
    os.replace(tmp, ESTADO)


def eg(guild):
    return estado.setdefault(str(guild.id), {"canales": {}, "roles": {}, "mensajes": {}, "sorteos": {}, "tickets": 0})


def canal(guild, key):
    cid = eg(guild)["canales"].get(key)
    return guild.get_channel(cid) if cid else None


def rol(guild, key):
    rid = eg(guild)["roles"].get(key)
    return guild.get_role(rid) if rid else None


def roles_staff(guild):
    return [r for d in L.ROLES if d.get("staff") and (r := rol(guild, d["key"]))]


def es_staff(member):
    if member.guild_permissions.administrator or member.guild_permissions.manage_guild:
        return True
    return any(r in member.roles for r in roles_staff(member.guild))


def slug(texto):
    t = unicodedata.normalize("NFKD", texto.lower())
    return re.sub(r"[^a-z0-9]", "", "".join(c for c in t if not unicodedata.combining(c)))


def embed(titulo=None, desc=None, color=L.MORADO, **kw):
    e = discord.Embed(title=titulo, description=desc, color=color, **kw)
    e.set_footer(text=f"{NOMBRE_SERVIDOR} · La manada nunca caza sola")
    return e


def archivo(nombre):
    ruta = os.path.join(ASSETS, nombre)
    return discord.File(ruta, filename=nombre) if os.path.exists(ruta) else None


async def registrar(guild, titulo, desc, color=L.CELESTE, archivo_adj=None):
    ch = canal(guild, "logs")
    if not ch:
        return
    e = discord.Embed(title=titulo, description=desc, color=color, timestamp=dt.datetime.now(dt.timezone.utc))
    try:
        await ch.send(embed=e, file=archivo_adj) if archivo_adj else await ch.send(embed=e)
    except discord.HTTPException:
        pass


def menciones(guild, texto):
    # <#clave> -> mencion real del canal
    return re.sub(r"<#([a-z_]+)>", lambda m: canal(guild, m.group(1)).mention if canal(guild, m.group(1)) else "#" + m.group(1), texto)


# ---------------------------------------------------------------- verificacion
class CaptchaModal(discord.ui.Modal, title="🐺 Verificación de WolfTeam Latam"):
    def __init__(self):
        super().__init__(timeout=300)
        a, b = random.randint(2, 12), random.randint(2, 12)
        self.resultado = a + b
        self.respuesta = discord.ui.TextInput(label=f"¿Cuánto es {a} + {b}?", placeholder="Escribe solo el número",
                                              max_length=3)
        self.add_item(self.respuesta)

    async def on_submit(self, inter: discord.Interaction):
        if self.respuesta.value.strip() != str(self.resultado):
            await inter.response.send_message("❌ Respuesta incorrecta. Pulsa el botón e inténtalo otra vez.", ephemeral=True)
            await registrar(inter.guild, "❌ Captcha fallado", f"{inter.user.mention} (`{inter.user}`)", L.ROJO)
            return
        await completar_verificacion(inter)


async def completar_verificacion(inter):
    g, m = inter.guild, inter.user
    manada = rol(g, "manada")
    if not manada:
        await inter.response.send_message("⚠️ El servidor aún no está configurado. Avisa al staff.", ephemeral=True)
        return
    await m.add_roles(manada, reason="Verificación completada")
    ch_roles, ch_reglas = canal(g, "roles"), canal(g, "reglas")
    await inter.response.send_message(
        f"✅ **¡Bienvenido a la manada, {m.display_name}!**\n"
        f"📜 Lee {ch_reglas.mention if ch_reglas else 'las reglas'} y luego elige tus roles en "
        f"{ch_roles.mention if ch_roles else 'el canal de roles'}.", ephemeral=True)
    edad = (dt.datetime.now(dt.timezone.utc) - m.created_at).days
    aviso = " ⚠️ **cuenta nueva**" if edad < 7 else ""
    await registrar(g, "✅ Verificado", f"{m.mention} (`{m}`)\nCuenta creada hace **{edad} días**{aviso}", L.VERDE)
    await dar_bienvenida(m)


async def dar_bienvenida(m):
    ch = canal(m.guild, "bienvenidas")
    if not ch:
        return
    try:
        avatar = await m.display_avatar.replace(size=256, format="png").read()
    except Exception:
        avatar = b""
    humanos = sum(1 for x in m.guild.members if not x.bot)
    img = await asyncio.to_thread(gfx.tarjeta_bienvenida, avatar, m.display_name, humanos)
    frases = [
        "acaba de unirse a la manada. ¡Aúllen, lobos! 🐺",
        "llegó con las garras afiladas. ¡Bienvenido! ⚔️",
        "se suma a la cacería. ¡Que empiece la batalla! 🔥",
        "salió de entre las sombras. ¡La manada crece! 🌕",
        "aterrizó en WolfTeam Latam. ¡A darlo todo! 💥",
    ]
    e = embed(None, f"### {m.mention} {random.choice(frases)}\n"
                    f"🎭 Elige tus roles en {canal(m.guild, 'roles').mention if canal(m.guild, 'roles') else '#roles'}"
                    f" · 📥 Descarga el juego en {canal(m.guild, 'descargar').mention if canal(m.guild, 'descargar') else '#descargar'}",
              L.CELESTE)
    e.set_image(url="attachment://bienvenida.png")
    await ch.send(embed=e, file=discord.File(img, "bienvenida.png"))


class VistaVerificar(discord.ui.View):
    def __init__(self):
        super().__init__(timeout=None)

    @discord.ui.button(label="Unirme a la manada", emoji="🐺", style=discord.ButtonStyle.success, custom_id="wolf:verificar")
    async def verificar(self, inter: discord.Interaction, _):
        manada = rol(inter.guild, "manada")
        if manada and manada in inter.user.roles:
            await inter.response.send_message("Ya eres parte de la manada 🐺", ephemeral=True)
            return
        await inter.response.send_modal(CaptchaModal())


# ---------------------------------------------------------------- roles
class SelectorRoles(discord.ui.Select):
    def __init__(self, custom_id, texto, maximo, opciones):
        self.claves = [k for k, _ in opciones]
        nombres = {d["key"]: d["name"] for d in L.ROLES}
        opts = []
        for k, desc in opciones:
            emoji, _, nombre = nombres[k].partition(" ")
            opts.append(discord.SelectOption(label=nombre, value=k, emoji=emoji, description=desc or None))
        super().__init__(custom_id=custom_id, placeholder=texto, min_values=0, max_values=maximo, options=opts)

    async def callback(self, inter: discord.Interaction):
        g, m = inter.guild, inter.user
        elegidos = set(self.values)
        poner = [r for k in self.claves if k in elegidos and (r := rol(g, k)) and r not in m.roles]
        quitar = [r for k in self.claves if k not in elegidos and (r := rol(g, k)) and r in m.roles]
        if poner:
            await m.add_roles(*poner, reason="Elige tus roles")
        if quitar:
            await m.remove_roles(*quitar, reason="Elige tus roles")
        actuales = [rol(g, k).name for k in self.claves if k in elegidos and rol(g, k)]
        await inter.response.send_message(
            "✅ Listo. " + (f"Ahora tienes: **{', '.join(actuales)}**" if actuales else "Quitaste los roles de este grupo."),
            ephemeral=True)


class VistaRoles(discord.ui.View):
    def __init__(self):
        super().__init__(timeout=None)
        for cid, texto, maximo, opciones in L.GRUPOS_ROLES:
            self.add_item(SelectorRoles(cid, texto, maximo, opciones))


# ---------------------------------------------------------------- tickets
TIPOS_TICKET = {
    "soporte": ("🛠️", "Soporte general", "Problemas para entrar, instalar o jugar"),
    "bug": ("🐞", "Reportar bug", "Algo del juego no funciona como debería"),
    "jugador": ("🚨", "Reportar jugador", "Hacks, insultos o comportamiento tóxico"),
    "compras": ("💎", "Compras y cupones", "Oro, Wolf Coins, items o cupones"),
    "apelacion": ("⚖️", "Apelar sanción", "Crees que tu ban o mute fue injusto"),
}


class VistaAbrirTicket(discord.ui.View):
    def __init__(self):
        super().__init__(timeout=None)
        for clave, (emoji, nombre, _) in TIPOS_TICKET.items():
            b = discord.ui.Button(label=nombre, emoji=emoji, custom_id=f"wolf:ticket:{clave}",
                                  style=discord.ButtonStyle.danger if clave == "jugador" else discord.ButtonStyle.secondary)
            b.callback = self._crear(clave)
            self.add_item(b)

    def _crear(self, clave):
        async def cb(inter: discord.Interaction):
            await abrir_ticket(inter, clave)
        return cb


async def abrir_ticket(inter, clave):
    g, m = inter.guild, inter.user
    cat = canal(g, "cat_tickets")
    if not cat:
        await inter.response.send_message("⚠️ Los tickets no están configurados.", ephemeral=True)
        return
    for ch in cat.text_channels:
        if ch.topic and ch.topic.endswith(f"uid:{m.id}"):
            await inter.response.send_message(f"Ya tienes un ticket abierto: {ch.mention}", ephemeral=True)
            return
    await inter.response.defer(ephemeral=True, thinking=True)
    d = eg(g)
    d["tickets"] = d.get("tickets", 0) + 1
    guardar_estado()
    emoji, nombre, _ = TIPOS_TICKET[clave]
    ow = {g.default_role: discord.PermissionOverwrite(view_channel=False),
          m: discord.PermissionOverwrite(view_channel=True, send_messages=True, attach_files=True, read_message_history=True),
          g.me: discord.PermissionOverwrite(view_channel=True, send_messages=True, manage_channels=True)}
    for r in roles_staff(g):
        ow[r] = discord.PermissionOverwrite(view_channel=True, send_messages=True, read_message_history=True)
    ch = await g.create_text_channel(f"{emoji}{L.SEP}{d['tickets']:04d}-{slug(m.name)[:14] or 'lobo'}", category=cat,
                                     overwrites=ow, topic=f"{nombre} · abierto por {m} · uid:{m.id}")
    staff = " ".join(r.mention for r in roles_staff(g) if r.name.startswith(("⚔️", "🧰")))
    e = embed(f"{emoji} Ticket #{d['tickets']:04d} · {nombre}",
              f"Hola {m.mention}, gracias por escribir.\n\n"
              "**Cuéntanos con detalle:**\n"
              "• Tu nombre en el juego\n• Qué pasó y cuándo\n• Capturas o video si tienes\n\n"
              "Un miembro del staff te responderá pronto. 🐺", L.CELESTE)
    await ch.send(content=f"{m.mention} {staff}", embed=e, view=VistaTicket(),
                  allowed_mentions=discord.AllowedMentions(users=True, roles=True))
    await inter.followup.send(f"✅ Tu ticket está listo: {ch.mention}", ephemeral=True)
    await registrar(g, "🎫 Ticket abierto", f"{ch.mention} · {nombre} · {m.mention}", L.CELESTE)


class VistaTicket(discord.ui.View):
    def __init__(self):
        super().__init__(timeout=None)

    @discord.ui.button(label="Cerrar ticket", emoji="🔒", style=discord.ButtonStyle.danger, custom_id="wolf:ticket_cerrar")
    async def cerrar(self, inter: discord.Interaction, _):
        await inter.response.send_message("¿Seguro que quieres cerrar el ticket?", view=ConfirmarCierre(), ephemeral=True)

    @discord.ui.button(label="Atender", emoji="🙋", style=discord.ButtonStyle.primary, custom_id="wolf:ticket_atender")
    async def atender(self, inter: discord.Interaction, _):
        if not es_staff(inter.user):
            await inter.response.send_message("Solo el staff puede atender tickets.", ephemeral=True)
            return
        await inter.response.send_message(embed=embed(None, f"🙋 {inter.user.mention} está atendiendo este ticket.", L.VERDE))


class ConfirmarCierre(discord.ui.View):
    def __init__(self):
        super().__init__(timeout=60)

    @discord.ui.button(label="Sí, cerrar", emoji="🔒", style=discord.ButtonStyle.danger)
    async def si(self, inter: discord.Interaction, _):
        ch = inter.channel
        await inter.response.edit_message(content="Cerrando el ticket en 5 segundos…", view=None)
        lineas = []
        async for msg in ch.history(limit=500, oldest_first=True):
            txt = msg.content or ""
            if msg.embeds:
                txt += " " + " ".join((e.title or "") + " " + (e.description or "") for e in msg.embeds)
            if msg.attachments:
                txt += " " + " ".join(a.url for a in msg.attachments)
            lineas.append(f"[{msg.created_at:%Y-%m-%d %H:%M}] {msg.author}: {txt.strip()}")
        transcripcion = discord.File(io.BytesIO("\n".join(lineas).encode("utf-8")), filename=f"{ch.name}.txt")
        await registrar(inter.guild, "🔒 Ticket cerrado", f"`{ch.name}` cerrado por {inter.user.mention}", L.ROJO, transcripcion)
        await asyncio.sleep(5)
        await ch.delete(reason=f"Ticket cerrado por {inter.user}")


# ---------------------------------------------------------------- sorteos
def embed_sorteo(s):
    fin = int(s["fin"])
    e = embed(f"🎁 SORTEO · {s['premio']}",
              f"Pulsa **🎉 Participar** para entrar.\n\n"
              f"⏰ Termina: <t:{fin}:R> (<t:{fin}:f>)\n"
              f"🏆 Ganadores: **{s['ganadores']}**\n"
              f"👥 Participantes: **{len(s['participantes'])}**\n"
              f"🎙️ Organiza: <@{s['autor']}>", L.DORADO)
    if s.get("terminado"):
        g = ", ".join(f"<@{u}>" for u in s.get("ganadores_ids", [])) or "nadie participó 😢"
        e.title = f"🎊 SORTEO TERMINADO · {s['premio']}"
        e.description = f"🏆 **Ganador(es):** {g}\n👥 Participaron: **{len(s['participantes'])}**"
    return e


class VistaSorteo(discord.ui.View):
    def __init__(self):
        super().__init__(timeout=None)

    @discord.ui.button(label="Participar", emoji="🎉", style=discord.ButtonStyle.success, custom_id="wolf:sorteo")
    async def participar(self, inter: discord.Interaction, _):
        s = eg(inter.guild)["sorteos"].get(str(inter.message.id))
        if not s or s.get("terminado"):
            await inter.response.send_message("Este sorteo ya terminó.", ephemeral=True)
            return
        uid = inter.user.id
        if uid in s["participantes"]:
            s["participantes"].remove(uid)
            txt = "Saliste del sorteo."
        else:
            s["participantes"].append(uid)
            txt = "🎉 ¡Estás participando! Suerte, lobo."
        guardar_estado()
        await inter.response.edit_message(embed=embed_sorteo(s))
        await inter.followup.send(txt, ephemeral=True)


@tasks.loop(seconds=30)
async def revisar_sorteos():
    ahora = dt.datetime.now(dt.timezone.utc).timestamp()
    for g in bot.guilds:
        for mid, s in list(eg(g)["sorteos"].items()):
            if s.get("terminado") or s["fin"] > ahora:
                continue
            s["terminado"] = True
            s["ganadores_ids"] = random.sample(s["participantes"], min(s["ganadores"], len(s["participantes"])))
            guardar_estado()
            ch = g.get_channel(s["canal"])
            if not ch:
                continue
            try:
                msg = await ch.fetch_message(int(mid))
                await msg.edit(embed=embed_sorteo(s), view=None)
                if s["ganadores_ids"]:
                    await msg.reply(f"🎊 ¡Felicidades {', '.join(f'<@{u}>' for u in s['ganadores_ids'])}! "
                                    f"Ganaste **{s['premio']}**. Abre un ticket para reclamarlo.")
            except discord.HTTPException:
                pass


# ---------------------------------------------------------------- contadores
@tasks.loop(minutes=10)
async def contadores():
    for g in bot.guilds:
        manada = rol(g, "manada")
        humanos = [m for m in g.members if not m.bot]
        datos = {"st_miembros": f"👥 Miembros: {len(humanos)}",
                 "st_manada": f"🐺 Manada: {sum(1 for m in humanos if manada in m.roles) if manada else 0}",
                 "st_online": f"🟢 En línea: {sum(1 for m in humanos if m.status != discord.Status.offline)}"}
        for k, nombre in datos.items():
            ch = canal(g, k)
            if ch and ch.name != nombre:
                try:
                    await ch.edit(name=nombre)
                except discord.HTTPException:
                    pass


# ---------------------------------------------------------------- setup
def overwrites_categoria(g, vis):
    staff = roles_staff(g)
    manada = rol(g, "manada")
    no = discord.PermissionOverwrite(view_channel=False)
    ow = {g.me: discord.PermissionOverwrite(view_channel=True, send_messages=True, manage_channels=True,
                                            manage_messages=True, embed_links=True, attach_files=True, connect=True)}
    if vis == "stats":
        ow[g.default_role] = discord.PermissionOverwrite(view_channel=True, connect=False)
    elif vis == "verify":
        ow[g.default_role] = discord.PermissionOverwrite(view_channel=True, send_messages=False, add_reactions=False)
        if manada:
            ow[manada] = no
        for r in staff:
            ow[r] = discord.PermissionOverwrite(view_channel=True)
    elif vis == "public":
        ow[g.default_role] = no
        if manada:
            ow[manada] = discord.PermissionOverwrite(view_channel=True)
        for r in staff:
            ow[r] = discord.PermissionOverwrite(view_channel=True)
    elif vis == "staff":
        ow[g.default_role] = no
        if manada:
            ow[manada] = no
        for r in staff:
            ow[r] = discord.PermissionOverwrite(view_channel=True, send_messages=True, connect=True)
    return ow


def overwrites_canal(g, cat_ow, info):
    ow = {k: discord.PermissionOverwrite(**dict(v)) for k, v in cat_ow.items()}
    if info.get("readonly"):
        for objetivo in [g.default_role, rol(g, "manada")]:
            if objetivo and objetivo in ow:
                ow[objetivo].update(send_messages=False, create_public_threads=False, create_private_threads=False,
                                    send_messages_in_threads=False, add_reactions=True)
        for r in roles_staff(g):
            ow.setdefault(r, discord.PermissionOverwrite()).update(send_messages=True, mention_everyone=True)
    return ow


async def preparar_roles(g, log):
    d = eg(g)
    por_slug = {slug(r.name): r for r in g.roles if not r.managed and r != g.default_role}
    alias = {"admin": ["admin", "administradores", "administrator"], "mod": ["moderador", "mod", "moderadores"],
             "manada": ["verificado", "miembro", "miembros", "manada", "member"], "fundador": ["fundador", "owner", "dueno"]}
    for info in L.ROLES:
        r = rol(g, info["key"])
        if not r:
            for a in [slug(info["name"])] + alias.get(info["key"], []):
                if a in por_slug and por_slug[a].position < g.me.top_role.position:
                    r = por_slug[a]
                    break
        perms = discord.Permissions.none()
        if info.get("admin"):
            perms = discord.Permissions.all()
        elif info["key"] in ("mod", "gm"):
            perms = discord.Permissions(kick_members=True, moderate_members=True, manage_messages=True,
                                        mute_members=True, move_members=True, deafen_members=True,
                                        manage_nicknames=True, view_audit_log=True, manage_threads=True)
        kw = dict(name=info["name"], colour=discord.Colour(info["color"]), hoist=info.get("hoist", False),
                  mentionable=info.get("mentionable", False))
        if info.get("staff") or info.get("admin"):
            kw["permissions"] = perms
        if r:
            if r.position < g.me.top_role.position:
                await r.edit(**kw, reason="WolfBot setup")
        else:
            r = await g.create_role(**kw, reason="WolfBot setup")
            log.append(f"➕ rol {info['name']}")
        d["roles"][info["key"]] = r.id
    guardar_estado()
    # Orden: los roles del bot quedan justo debajo del rol del bot, en el orden de layout
    tope = g.me.top_role.position
    orden = [rol(g, i["key"]) for i in L.ROLES]
    orden = [r for r in orden if r and r.position < tope]
    try:
        posiciones = {r: tope - 1 - i for i, r in enumerate(orden)}
        await g.edit_role_positions(positions={r: max(1, p) for r, p in posiciones.items()})
    except discord.HTTPException as e:
        log.append(f"⚠️ no pude ordenar roles: {e}")
    # Permisos base de @everyone: sin menciones masivas ni invitaciones raras
    base = g.default_role.permissions
    base.update(mention_everyone=False, create_instant_invite=True, change_nickname=True, use_application_commands=True)
    await g.default_role.edit(permissions=base)


async def preparar_canales(g, log):
    d = eg(g)
    existentes = {}
    for ch in g.channels:
        existentes.setdefault(slug(ch.name), ch)
    usados = set()

    def buscar(info, tipo):
        ch = canal(g, info["key"])
        if ch:
            return ch
        for a in [slug(info["name"])] + info.get("alias", []):
            c = existentes.get(a)
            if c and c.id not in usados and c.type == tipo:
                return c
        return None

    pos_cat = 0
    for cat_info in L.CATEGORIAS:
        cat_ow = overwrites_categoria(g, cat_info["vis"])
        cat = buscar(cat_info, discord.ChannelType.category)
        if cat:
            await cat.edit(name=cat_info["name"], overwrites=cat_ow, position=pos_cat)
        else:
            cat = await g.create_category(cat_info["name"], overwrites=cat_ow, position=pos_cat)
            log.append(f"➕ categoría {cat_info['name']}")
        pos_cat += 1
        usados.add(cat.id)
        d["canales"][cat_info["key"]] = cat.id
        for i, info in enumerate(cat_info["channels"]):
            voz = info.get("type") == "voice"
            tipo = discord.ChannelType.voice if voz else discord.ChannelType.text
            ow = overwrites_canal(g, cat_ow, info)
            ch = buscar(info, tipo)
            if ch is None and not voz and info.get("news"):
                ch = buscar(info, discord.ChannelType.news)
            kw = dict(name=info["name"], category=cat, overwrites=ow, position=i)
            if voz:
                kw["user_limit"] = info.get("limit", 0)
            else:
                kw["topic"] = info.get("topic", "")
                kw["slowmode_delay"] = info.get("slowmode", 0)
            if ch:
                if info["key"].startswith("st_"):
                    kw.pop("name")
                await ch.edit(**kw)
            else:
                ch = await (g.create_voice_channel(**kw) if voz else g.create_text_channel(**kw))
                log.append(f"➕ canal {info['name']}")
            usados.add(ch.id)
            d["canales"][info["key"]] = ch.id
        guardar_estado()
    # Lo que ya existia y no esta en el layout se deja en una categoria aparte, oculta a la comunidad
    if canal(g, "cat_archivo"):
        usados.add(d["canales"]["cat_archivo"])
    sobrantes = [c for c in g.channels if c.id not in usados and not isinstance(c, discord.CategoryChannel)
                 and (c.category is None or c.category.id not in usados)]
    sobrantes = [c for c in sobrantes if not (c.category and c.category.id == d["canales"].get("cat_tickets"))]
    if sobrantes:
        arch = canal(g, "cat_archivo")
        if not arch:
            arch = await g.create_category("📦 ━━ ARCHIVO (staff) ━━", overwrites=overwrites_categoria(g, "staff"))
            d["canales"]["cat_archivo"] = arch.id
        for c in sobrantes:
            await c.edit(category=arch, sync_permissions=True)
            log.append(f"📦 archivado {c.name}")
    for cat in [c for c in g.categories if c.id not in usados and c.id != d["canales"].get("cat_archivo") and not c.channels]:
        await cat.delete(reason="Categoría vacía tras reorganizar")
        log.append(f"🗑️ categoría vacía {cat.name}")
    guardar_estado()


async def publicar(g, key_canal, key_msg, enviar, limpiar=True):
    """Publica (o republica) un panel. Borra la version anterior del bot."""
    ch = canal(g, key_canal)
    if not ch:
        return
    d = eg(g)["mensajes"]
    if limpiar:
        try:
            await ch.purge(limit=50, check=lambda m: m.author == g.me)
        except discord.HTTPException:
            pass
    msgs = await enviar(ch)
    d[key_msg] = [m.id for m in msgs]
    guardar_estado()


async def enviar_banner(ch, clave):
    f = archivo(f"banner_{clave}.png")
    return await ch.send(file=f) if f else None


async def publicar_paneles(g):
    async def verificacion(ch):
        b = await enviar_banner(ch, "verificate")
        e = embed("🐺 Bienvenido a WolfTeam Latam",
                  "El servidor privado de **WolfTeam en español** para toda Latinoamérica.\n\n"
                  "**Para ver todos los canales:**\n"
                  "> 1️⃣ Pulsa **🐺 Unirme a la manada**\n"
                  "> 2️⃣ Resuelve la suma (es para frenar a los bots)\n"
                  "> 3️⃣ ¡Listo! Se abren todos los canales\n\n"
                  "Al verificarte aceptas las reglas del servidor.", L.CELESTE)
        e.set_thumbnail(url="attachment://icono.png")
        m = await ch.send(embed=e, view=VistaVerificar(), file=archivo("icono.png"))
        return [x for x in (b, m) if x]

    async def reglas(ch):
        b = await enviar_banner(ch, "reglas")
        e = embed("📜 Reglas de la manada", "Romper una regla puede costarte un aviso, un mute o el **ban** "
                  "en Discord y en el juego.", L.ROJO)
        for i, (t, desc) in enumerate(L.REGLAS, 1):
            e.add_field(name=f"`{i:02d}` {t}", value=desc, inline=False)
        sanciones = embed("⚖️ Escala de sanciones",
                          "🟡 **1ª falta** → aviso\n🟠 **2ª falta** → mute de 24 h\n"
                          "🔴 **3ª falta** → ban temporal de 7 días\n⛔ **Trampas o falta grave** → ban permanente", L.DORADO)
        m1 = await ch.send(embed=e)
        m2 = await ch.send(embed=sanciones)
        return [x for x in (b, m1, m2) if x]

    async def roles(ch):
        b = await enviar_banner(ch, "roles")
        e = embed("🎭 Elige tus roles",
                  "Usa los menús de abajo. Puedes cambiarlos cuando quieras: lo que dejes sin marcar se quita.\n\n"
                  "🌎 **País** → para encontrar gente con buen ping\n"
                  "🔫 **Estilo de juego** → muestra cómo cazas\n"
                  "🔔 **Avisos** → solo te etiquetamos para lo que elijas", L.DORADO)
        m = await ch.send(embed=e, view=VistaRoles())
        return [x for x in (b, m) if x]

    async def tickets(ch):
        b = await enviar_banner(ch, "tickets")
        e = embed("🎫 Centro de soporte",
                  "¿Problemas? Elige el tipo de ayuda y se abrirá un **canal privado** solo para ti y el staff.\n\n" +
                  "\n".join(f"{em} **{n}** — {d}" for em, n, d in TIPOS_TICKET.values()) +
                  "\n\n⏱️ Respondemos lo antes posible. No abras varios tickets por lo mismo.", L.CELESTE)
        m = await ch.send(embed=e, view=VistaAbrirTicket())
        return [x for x in (b, m) if x]

    async def descargar(ch):
        b = await enviar_banner(ch, "descargar")
        e = embed("📥 Descarga WolfTeam Latam",
                  "**1.** Descarga el instalador **WolfTeam_Latam_Instalador.exe**\n"
                  "**2.** Ejecútalo (si Windows avisa: *Más información → Ejecutar de todas formas*)\n"
                  "**3.** Abre **WolfTeam Latam** desde el acceso directo del escritorio\n"
                  "**4.** Acepta el permiso de administrador la primera vez (abre el Firewall para jugar con amigos)\n"
                  "**5.** Pulsa **Registrarse**, crea tu cuenta y ¡a cazar! 🐺\n\n"
                  "💻 **Requisitos:** Windows 10/11 · 4 GB RAM · cualquier gráfica de los últimos 10 años", L.CELESTE)
        vista = discord.ui.View()
        if DESCARGA_URL:
            vista.add_item(discord.ui.Button(label="Descargar instalador", emoji="📥", url=DESCARGA_URL))
        if WEB_URL:
            vista.add_item(discord.ui.Button(label="Página oficial", emoji="🌐", url=WEB_URL))
        if not DESCARGA_URL:
            e.add_field(name="🔗 Enlace", value="El enlace de descarga se publica aquí muy pronto.", inline=False)
        m = await ch.send(embed=e, view=vista if vista.children else discord.utils.MISSING)
        return [x for x in (b, m) if x]

    async def faq(ch):
        b = await enviar_banner(ch, "faq")
        e = embed("❓ Preguntas frecuentes", None, L.MORADO)
        for p, r in L.FAQ:
            e.add_field(name=f"🔹 {p}", value=menciones(g, r), inline=False)
        m = await ch.send(embed=e)
        return [x for x in (b, m) if x]

    async def solo_banner(clave, texto):
        async def f(ch):
            b = await enviar_banner(ch, clave)
            m = await ch.send(embed=embed(None, texto, L.DORADO))
            return [x for x in (b, m) if x]
        return f

    await publicar(g, "verificate", "verificacion", verificacion)
    await publicar(g, "reglas", "reglas", reglas)
    await publicar(g, "roles", "roles", roles)
    await publicar(g, "tickets", "tickets", tickets)
    await publicar(g, "descargar", "descargar", descargar)
    await publicar(g, "faq", "faq", faq)
    cab = eg(g).setdefault("cabeceras", {})
    for clave, texto in [("bienvenidas", "Aquí aparece cada lobo nuevo que se une a la manada. 🐺"),
                         ("cupones", "🎟️ Aquí se publican los **cupones** de oro, Wolf Coins y GP. Canjéalos rápido: tienen usos limitados."),
                         ("sorteos", "🎁 Aquí se hacen los **sorteos**. Pulsa 🎉 en cada sorteo para participar. Activa 🎁 Avisos de Sorteos en los roles."),
                         ("eventos", "🎉 Eventos dentro del juego: doble oro, doble GP, horas felices y más."),
                         ("torneos", "🏆 Torneos oficiales de WolfTeam Latam: inscripciones, brackets y resultados.")]:
        if cab.get(clave):
            continue  # la cabecera solo se pone una vez para no borrar sorteos ni anuncios
        await publicar(g, clave, f"cab_{clave}", await solo_banner(clave, texto), limpiar=False)
        cab[clave] = True
        guardar_estado()


async def configurar_servidor(g, log):
    kw = dict(name=NOMBRE_SERVIDOR, verification_level=discord.VerificationLevel.low,
              explicit_content_filter=discord.ContentFilter.all_members,
              default_notifications=discord.NotificationLevel.only_mentions,
              afk_channel=canal(g, "v_afk"), afk_timeout=900, system_channel=None)
    ruta = os.path.join(ASSETS, "icono.png")
    if os.path.exists(ruta):
        with open(ruta, "rb") as f:
            kw["icon"] = f.read()
    await g.edit(**kw, reason="WolfBot setup")
    if "COMMUNITY" not in g.features:
        try:
            await g.edit(community=True, rules_channel=canal(g, "reglas"),
                         public_updates_channel=canal(g, "avisos_discord"), preferred_locale=discord.Locale.spain_spanish)
            log.append("🌐 Comunidad activada")
        except discord.HTTPException as e:
            log.append(f"⚠️ no pude activar Comunidad: {e}")
    else:
        await g.edit(rules_channel=canal(g, "reglas"), public_updates_channel=canal(g, "avisos_discord"))
    # Banner (pantalla de invitacion) solo si el servidor tiene nivel de mejoras
    if "BANNER" in g.features or "INVITE_SPLASH" in g.features:
        with open(os.path.join(ASSETS, "banner_servidor.png"), "rb") as f:
            datos = f.read()
        try:
            await g.edit(banner=datos) if "BANNER" in g.features else await g.edit(splash=datos)
        except discord.HTTPException:
            pass
    try:
        await g.edit(description="Servidor privado de WolfTeam en español para toda Latinoamérica. ¡Únete a la manada! 🐺")
    except discord.HTTPException:
        pass


async def onboarding(g, log):
    # Guia "Comenzar" del servidor: canales por defecto y preguntas de bienvenida
    try:
        ids = [canal(g, k).id for k in ("bienvenidas", "reglas", "anuncios", "descargar", "roles", "general", "eventos", "sorteos") if canal(g, k)]
        prompts = []
        sid = iter(discord.utils.time_snowflake(dt.datetime.now(dt.timezone.utc)) + i for i in range(1000))
        for cid, texto, maximo, opciones in L.GRUPOS_ROLES:
            nombres = {d["key"]: d["name"] for d in L.ROLES}
            prompts.append({
                "id": str(next(sid)), "type": 0, "title": texto, "single_select": maximo == 1, "required": False, "in_onboarding": True,
                "options": [{"id": str(next(sid)), "title": nombres[k].partition(" ")[2], **({"description": desc} if desc else {}),
                             "emoji": {"name": nombres[k].partition(" ")[0]},
                             "role_ids": [rol(g, k).id], "channel_ids": []} for k, desc in opciones if rol(g, k)],
            })
        await bot.http.request(discord.http.Route("PUT", "/guilds/{guild_id}/onboarding", guild_id=g.id),
                               json={"prompts": prompts, "default_channel_ids": ids, "enabled": True, "mode": 0})
        log.append("🧭 Guía 'Comenzar' configurada")
    except Exception as e:
        log.append(f"⚠️ guía Comenzar no configurada: {str(e)[:150]}")


async def setup_completo(g):
    log = []
    await preparar_roles(g, log)
    await preparar_canales(g, log)
    await configurar_servidor(g, log)
    anuncios = canal(g, "anuncios")
    if "COMMUNITY" in g.features and anuncios and anuncios.type == discord.ChannelType.text:
        try:
            await anuncios.edit(type=discord.ChannelType.news)
        except discord.HTTPException:
            pass
    d = eg(g)
    if not d.get("migrados"):
        # Los que ya estaban en el servidor entran directo a la manada, sin captcha
        manada = rol(g, "manada")
        n = 0
        for m in g.members:
            if not m.bot and manada and manada not in m.roles:
                try:
                    await m.add_roles(manada, reason="Miembro previo al setup")
                    n += 1
                except discord.HTTPException:
                    pass
        d["migrados"] = True
        guardar_estado()
        log.append(f"🐺 {n} miembros existentes pasados a la Manada")
    await publicar_paneles(g)
    # La guia 'Comenzar' (onboarding) exige canales visibles para @everyone y choca con la verificacion
    await contadores()
    await registrar(g, "🛠️ Setup completado", "\n".join(log[-40:]) or "Todo estaba en orden.", L.VERDE)
    return log


# ---------------------------------------------------------------- comandos
@bot.tree.command(name="setup", description="Arma o repara todo el servidor (roles, canales, paneles)")
@app_commands.default_permissions(administrator=True)
async def cmd_setup(inter: discord.Interaction):
    await inter.response.defer(ephemeral=True, thinking=True)
    log = await setup_completo(inter.guild)
    await inter.followup.send(f"✅ Servidor listo. {len(log)} cambios.\n" + "\n".join(log[:25]), ephemeral=True)


MENCION = [app_commands.Choice(name="Sin mención", value="no"),
           app_commands.Choice(name="🔔 Avisos de Anuncios", value="n_anuncios"),
           app_commands.Choice(name="🎉 Avisos de Eventos", value="n_eventos"),
           app_commands.Choice(name="🏆 Avisos de Torneos", value="n_torneos"),
           app_commands.Choice(name="@everyone", value="everyone")]


def texto_mencion(g, valor):
    if valor == "everyone":
        return "@everyone"
    r = rol(g, valor) if valor and valor != "no" else None
    return r.mention if r else None


class ModalPublicar(discord.ui.Modal):
    def __init__(self, tipo, destino, mencion, color, emoji):
        super().__init__(title=f"{emoji} Nuevo {tipo}")
        self.destino, self.mencion, self.color, self.emoji = destino, mencion, color, emoji
        self.titulo = discord.ui.TextInput(label="Título", max_length=200)
        self.cuerpo = discord.ui.TextInput(label="Mensaje", style=discord.TextStyle.paragraph, max_length=4000)
        self.imagen = discord.ui.TextInput(label="Imagen (enlace, opcional)", required=False)
        for x in (self.titulo, self.cuerpo, self.imagen):
            self.add_item(x)

    async def on_submit(self, inter: discord.Interaction):
        e = embed(f"{self.emoji} {self.titulo.value}", self.cuerpo.value, self.color)
        e.set_author(name=inter.user.display_name, icon_url=inter.user.display_avatar.url)
        if self.imagen.value.startswith("http"):
            e.set_image(url=self.imagen.value)
        ment = texto_mencion(inter.guild, self.mencion)
        msg = await self.destino.send(content=ment, embed=e,
                                      allowed_mentions=discord.AllowedMentions(everyone=True, roles=True))
        if self.destino.type == discord.ChannelType.news:
            try:
                await msg.publish()
            except discord.HTTPException:
                pass
        await inter.response.send_message(f"✅ Publicado en {self.destino.mention}", ephemeral=True)


def comando_publicar(nombre, desc, tipo, clave_canal, color, emoji):
    @bot.tree.command(name=nombre, description=desc)
    @app_commands.default_permissions(manage_messages=True)
    @app_commands.describe(mencion="A quién avisar", canal_destino="Otro canal (opcional)")
    @app_commands.choices(mencion=MENCION)
    async def cmd(inter: discord.Interaction, mencion: app_commands.Choice[str] = None,
                  canal_destino: discord.TextChannel = None):
        destino = canal_destino or canal(inter.guild, clave_canal) or inter.channel
        await inter.response.send_modal(ModalPublicar(tipo, destino, mencion.value if mencion else "no", color, emoji))
    return cmd


comando_publicar("anuncio", "Publica un anuncio oficial", "anuncio", "anuncios", L.CELESTE, "📢")
comando_publicar("evento", "Publica un evento", "evento", "eventos", L.ROJO, "🎉")
comando_publicar("actualizacion", "Publica una actualización o parche", "parche", "actualizaciones", L.VERDE, "🔄")


@bot.tree.command(name="cupon", description="Publica un cupón canjeable en #cupones")
@app_commands.default_permissions(manage_messages=True)
@app_commands.describe(codigo="El código", premio="Ej: 50.000 de oro", usos="Cuántas personas pueden canjearlo")
async def cmd_cupon(inter: discord.Interaction, codigo: str, premio: str, usos: int = 0):
    ch = canal(inter.guild, "cupones") or inter.channel
    e = embed("🎟️ ¡NUEVO CUPÓN!", f"## `{codigo}`\n🎁 **Premio:** {premio}\n" +
              (f"👥 **Usos:** {usos}\n" if usos else "") +
              "\nCanjéalo dentro del juego antes de que se agote. 🐺", L.DORADO)
    r = rol(inter.guild, "n_eventos")
    await ch.send(content=r.mention if r else None, embed=e, allowed_mentions=discord.AllowedMentions(roles=True))
    await inter.response.send_message(f"✅ Cupón publicado en {ch.mention}", ephemeral=True)


@bot.tree.command(name="sorteo", description="Crea un sorteo con botón para participar")
@app_commands.default_permissions(manage_messages=True)
@app_commands.describe(premio="Qué se sortea", minutos="Duración en minutos", ganadores="Cuántos ganan")
async def cmd_sorteo(inter: discord.Interaction, premio: str, minutos: app_commands.Range[int, 1, 43200],
                     ganadores: app_commands.Range[int, 1, 20] = 1):
    ch = canal(inter.guild, "sorteos") or inter.channel
    s = {"premio": premio, "fin": dt.datetime.now(dt.timezone.utc).timestamp() + minutos * 60, "ganadores": ganadores,
         "participantes": [], "autor": inter.user.id, "canal": ch.id}
    r = rol(inter.guild, "n_sorteos")
    msg = await ch.send(content=r.mention if r else None, embed=embed_sorteo(s), view=VistaSorteo(),
                        allowed_mentions=discord.AllowedMentions(roles=True))
    eg(inter.guild)["sorteos"][str(msg.id)] = s
    guardar_estado()
    await inter.response.send_message(f"✅ Sorteo creado en {ch.mention}", ephemeral=True)


@bot.tree.command(name="info", description="Información del servidor WolfTeam Latam")
async def cmd_info(inter: discord.Interaction):
    g = inter.guild
    humanos = [m for m in g.members if not m.bot]
    e = embed(f"🐺 {g.name}", g.description or "", L.CELESTE)
    e.add_field(name="👥 Miembros", value=str(len(humanos)))
    e.add_field(name="🟢 En línea", value=str(sum(1 for m in humanos if m.status != discord.Status.offline)))
    e.add_field(name="📅 Creado", value=discord.utils.format_dt(g.created_at, "D"))
    if g.icon:
        e.set_thumbnail(url=g.icon.url)
    await inter.response.send_message(embed=e)


@bot.tree.command(name="perfil", description="Mira el perfil de un lobo")
async def cmd_perfil(inter: discord.Interaction, miembro: discord.Member = None):
    m = miembro or inter.user
    e = embed(f"🐺 {m.display_name}", None, m.colour.value or L.CELESTE)
    e.set_thumbnail(url=m.display_avatar.url)
    e.add_field(name="📅 En la manada desde", value=discord.utils.format_dt(m.joined_at, "R") if m.joined_at else "—")
    e.add_field(name="🎂 Cuenta creada", value=discord.utils.format_dt(m.created_at, "R"))
    roles = [r.mention for r in reversed(m.roles) if r != inter.guild.default_role]
    e.add_field(name=f"🎭 Roles ({len(roles)})", value=" ".join(roles[:20]) or "—", inline=False)
    await inter.response.send_message(embed=e)


# ---------------------------------------------------------------- eventos
@bot.event
async def on_member_join(m):
    if m.bot:
        r = rol(m.guild, "bots")
        if r:
            await m.add_roles(r)
        return
    edad = (dt.datetime.now(dt.timezone.utc) - m.created_at).days
    await registrar(m.guild, "📥 Entró", f"{m.mention} (`{m}`) · cuenta de **{edad} días**", L.CELESTE)


@bot.event
async def on_member_remove(m):
    await registrar(m.guild, "📤 Salió", f"`{m}` · estuvo desde {discord.utils.format_dt(m.joined_at, 'R') if m.joined_at else '—'}", L.ROJO)


@bot.event
async def on_message(msg):
    if msg.author.bot or not msg.guild:
        return
    if msg.channel.id == eg(msg.guild)["canales"].get("sugerencias"):
        try:
            await msg.add_reaction("✅")
            await msg.add_reaction("❌")
            await msg.create_thread(name=f"💬 {msg.content[:60] or 'Sugerencia'}")
        except discord.HTTPException:
            pass
    await bot.process_commands(msg)


@bot.event
async def on_message_delete(msg):
    if msg.author.bot or not msg.guild or msg.channel.id == eg(msg.guild)["canales"].get("logs"):
        return
    await registrar(msg.guild, "🗑️ Mensaje borrado",
                    f"**Autor:** {msg.author.mention}\n**Canal:** {msg.channel.mention}\n{(msg.content or '*sin texto*')[:1500]}", L.ROJO)


@bot.event
async def on_message_edit(antes, despues):
    if antes.author.bot or not antes.guild or antes.content == despues.content:
        return
    await registrar(antes.guild, "✏️ Mensaje editado",
                    f"**Autor:** {antes.author.mention} · {despues.jump_url}\n**Antes:** {antes.content[:700]}\n**Después:** {despues.content[:700]}",
                    L.DORADO)


@bot.event
async def on_member_update(antes, despues):
    # Quien mejora el servidor recibe el rol Booster
    if antes.premium_since is None and despues.premium_since is not None:
        r = rol(despues.guild, "booster")
        if r:
            await despues.add_roles(r)
        ch = canal(despues.guild, "general")
        if ch:
            await ch.send(embed=embed("🚀 ¡Nuevo Booster!", f"{despues.mention} acaba de mejorar el servidor. ¡Gracias, lobo! 💜", 0xFF73FA))


@bot.event
async def setup_hook():
    bot.add_view(VistaVerificar())
    bot.add_view(VistaRoles())
    bot.add_view(VistaAbrirTicket())
    bot.add_view(VistaTicket())
    bot.add_view(VistaSorteo())


@bot.event
async def on_ready():
    print(f"Conectado como {bot.user} en {len(bot.guilds)} servidor(es)")
    for g in bot.guilds:
        bot.tree.copy_global_to(guild=g)
        await bot.tree.sync(guild=g)
        print(f" - {g.name} ({g.id}) · {g.member_count} miembros")
    await bot.change_presence(activity=discord.Activity(type=discord.ActivityType.watching, name="a la manada 🐺 | /info"))
    if not revisar_sorteos.is_running():
        revisar_sorteos.start()
    if not contadores.is_running():
        contadores.start()
    if "--setup" in sys.argv:
        for g in bot.guilds:
            print(f"Armando {g.name}…")
            log = await setup_completo(g)
            print("\n".join(log))
        print("SETUP TERMINADO")
        if "--salir" in sys.argv:
            await bot.close()


if __name__ == "__main__":
    if not TOKEN:
        print("Falta DISCORD_TOKEN en el archivo .env")
        sys.exit(1)
    bot.run(TOKEN)
