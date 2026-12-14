# Imagenes del servidor: banners de cada canal, icono y tarjeta de bienvenida.
# Usan el arte de la web (assets/fondo_*.jpg) y el logo oficial de WolfTeam Latam.
import io
import os

from PIL import Image, ImageDraw, ImageEnhance, ImageFilter, ImageFont

BASE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(BASE, "assets")
TITULO = os.path.join(ASSETS, "fonts", "RussoOne-Regular.ttf")
TEXTO = os.path.join(ASSETS, "fonts", "Montserrat.ttf")

NEON = (64, 170, 255)
ROJO = (235, 60, 70)
DORADO = (245, 197, 66)


def fuente(ruta, size, peso=None):
    f = ImageFont.truetype(ruta, size)
    if peso:
        try:
            f.set_variation_by_axes([peso])
        except Exception:
            pass
    return f


def _abrir(nombre):
    return Image.open(os.path.join(ASSETS, nombre)).convert("RGBA")


def _cubrir(img, w, h, foco_x=0.5, foco_y=0.4):
    # Recorta la imagen para llenar w x h sin deformarla
    escala = max(w / img.width, h / img.height)
    img = img.resize((int(img.width * escala + 1), int(img.height * escala + 1)), Image.LANCZOS)
    x = int((img.width - w) * foco_x)
    y = int((img.height - h) * foco_y)
    return img.crop((x, y, x + w, y + h))


def _degradado(w, h, desde_izq=True, fuerza=245):
    # Sombra oscura que cae de izquierda (opaca) a derecha (transparente) para que el texto se lea
    col = Image.new("L", (w, 1))
    for x in range(w):
        t = x / max(w - 1, 1)
        a = fuerza * max(0.0, 1 - t * 1.35) if desde_izq else fuerza * max(0.0, t * 1.35 - 0.35)
        col.putpixel((x, 0), int(a))
    capa = Image.new("RGBA", (w, h), (4, 6, 16, 255))
    capa.putalpha(col.resize((w, h)))
    return capa


def _fondo(nombre, w, h, foco_x=0.5, foco_y=0.4):
    img = _cubrir(_abrir(nombre), w, h, foco_x, foco_y)
    img = ImageEnhance.Brightness(img).enhance(0.8)
    img.alpha_composite(_degradado(w, h))
    abajo = Image.new("L", (1, h))
    for y in range(h):
        abajo.putpixel((0, y), int(200 * max(0.0, (y / h - 0.65) / 0.35)))
    sombra = Image.new("RGBA", (w, h), (4, 6, 16, 255))
    sombra.putalpha(abajo.resize((w, h)))
    img.alpha_composite(sombra)
    return img


def _texto_glow(img, xy, texto, f, fill, glow=NEON, anchor="lm", radio=12):
    capa = Image.new("RGBA", img.size, (0, 0, 0, 0))
    ImageDraw.Draw(capa).text(xy, texto, font=f, fill=glow + (255,), anchor=anchor)
    capa = capa.filter(ImageFilter.GaussianBlur(radio))
    img.alpha_composite(capa)
    img.alpha_composite(capa)
    ImageDraw.Draw(img).text(xy, texto, font=f, fill=fill, anchor=anchor)


def _pegar_logo(img, nombre, alto, xy, anchor="rm"):
    logo = _abrir(nombre)
    logo = logo.resize((int(logo.width * alto / logo.height), alto), Image.LANCZOS)
    x, y = xy
    if anchor[0] == "r":
        x -= logo.width
    elif anchor[0] == "m":
        x -= logo.width // 2
    y -= logo.height // 2
    sombra = Image.new("RGBA", img.size, (0, 0, 0, 0))
    sombra.paste((0, 0, 0, 200), (x + 6, y + 8), logo)
    img.alpha_composite(sombra.filter(ImageFilter.GaussianBlur(10)))
    img.alpha_composite(logo, (x, y))


def _linea_neon(img, x1, y1, x2, y2, color=NEON, ancho=6):
    capa = Image.new("RGBA", img.size, (0, 0, 0, 0))
    ImageDraw.Draw(capa).rectangle([x1, y1, x2, y2], fill=color + (255,))
    img.alpha_composite(capa.filter(ImageFilter.GaussianBlur(8)))
    ImageDraw.Draw(img).rectangle([x1, y1, x1 + ancho, y2], fill=(235, 245, 255))


def banner(titulo, subtitulo, fondo="fondo_lobo.jpg", color=NEON, foco_x=0.6, foco_y=0.35):
    w, h = 1200, 360
    img = _fondo(fondo, w, h, foco_x, foco_y)
    _linea_neon(img, 60, 112, 66, 248, color)
    _texto_glow(img, (92, 158), titulo, fuente(TITULO, 78), (255, 255, 255), glow=color)
    ImageDraw.Draw(img).text((94, 222), subtitulo, font=fuente(TEXTO, 30, 600), fill=(215, 225, 245), anchor="lm")
    _pegar_logo(img, "logo_texto.png", 64, (94, 305), anchor="lm")
    return img.convert("RGB")


def icono():
    s = 1024
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    halo = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    ImageDraw.Draw(halo).ellipse([40, 40, s - 40, s - 40], fill=(10, 14, 30, 255))
    img.alpha_composite(halo)
    _pegar_logo(img, "logo_emblema.png", 930, (s // 2, s // 2), anchor="mm")
    return img


def banner_servidor():
    w, h = 1920, 1080
    img = _fondo("fondo_lobo.jpg", w, h, 0.75, 0.3)
    _pegar_logo(img, "logo_texto.png", 330, (110, 430), anchor="lm")
    _texto_glow(img, (130, 700), "SERVIDOR PRIVADO  ·  ESPAÑOL", fuente(TITULO, 54), (255, 255, 255))
    ImageDraw.Draw(img).text((132, 780), "Únete a la manada", font=fuente(TEXTO, 44, 600), fill=(205, 220, 245), anchor="lm")
    return img.convert("RGB")


def tarjeta_bienvenida(avatar_bytes, nombre, numero):
    w, h = 1100, 420
    fondos = ["fondo_lobo.jpg", "fondo_hero_bg.jpg", "fondo_tactical_arena.jpg", "fondo_fortress_hero.jpg"]
    img = _fondo(fondos[numero % len(fondos)], w, h, 0.7, 0.35)
    cx, cy, r = 190, 210, 125
    halo = Image.new("RGBA", img.size, (0, 0, 0, 0))
    ImageDraw.Draw(halo).ellipse([cx - r - 22, cy - r - 22, cx + r + 22, cy + r + 22], fill=NEON + (230,))
    img.alpha_composite(halo.filter(ImageFilter.GaussianBlur(16)))
    ImageDraw.Draw(img).ellipse([cx - r - 6, cy - r - 6, cx + r + 6, cy + r + 6], fill=(235, 245, 255))
    try:
        av = Image.open(io.BytesIO(avatar_bytes)).convert("RGBA").resize((r * 2, r * 2), Image.LANCZOS)
    except Exception:
        av = _cubrir(_abrir("logo_emblema.png"), r * 2, r * 2)
        fondo_av = Image.new("RGBA", av.size, (14, 18, 36, 255))
        fondo_av.alpha_composite(av)
        av = fondo_av
    m = Image.new("L", (r * 2, r * 2), 0)
    ImageDraw.Draw(m).ellipse([0, 0, r * 2, r * 2], fill=255)
    img.paste(av, (cx - r, cy - r), m)
    d = ImageDraw.Draw(img)
    d.text((360, 118), "BIENVENIDO A LA MANADA", font=fuente(TEXTO, 30, 800), fill=DORADO, anchor="lm")
    nombre = nombre if len(nombre) <= 16 else nombre[:15] + "…"
    _texto_glow(img, (356, 198), nombre, fuente(TITULO, 74), (255, 255, 255))
    d.text((360, 280), f"Eres el lobo #{numero} de WolfTeam Latam", font=fuente(TEXTO, 30, 600),
           fill=(220, 230, 250), anchor="lm")
    d.text((360, 328), "Aúlla fuerte, juega limpio.", font=fuente(TEXTO, 24, 500),
           fill=(165, 180, 210), anchor="lm")
    buf = io.BytesIO()
    img.convert("RGB").save(buf, "PNG")
    buf.seek(0)
    return buf


# clave del canal -> (titulo, subtitulo, fondo, color, foco_x, foco_y)
BANNERS = {
    "verificate": ("VERIFICACIÓN", "Un clic y entras a la manada", "fondo_lobo.jpg", NEON, 0.65, 0.3),
    "bienvenidas": ("BIENVENIDOS", "Nuevos lobos en la manada", "fondo_hero_bg.jpg", NEON, 0.6, 0.4),
    "reglas": ("REGLAS", "Juega limpio, aúlla fuerte", "fondo_fortress_hero.jpg", ROJO, 0.6, 0.4),
    "roles": ("TUS ROLES", "País, estilo de juego y avisos", "fondo_human_soldier.jpg", DORADO, 0.6, 0.3),
    "descargar": ("DESCARGA", "Instala y entra a la batalla", "fondo_tactical_arena.jpg", NEON, 0.6, 0.4),
    "faq": ("PREGUNTAS", "Las dudas más comunes", "fondo_hero_bg.jpg", NEON, 0.3, 0.5),
    "tickets": ("SOPORTE", "El staff te atiende en privado", "fondo_human_soldier.jpg", NEON, 0.4, 0.4),
    "cupones": ("CUPONES", "Códigos de oro, WC y GP", "fondo_lobo.jpg", DORADO, 0.3, 0.6),
    "sorteos": ("SORTEOS", "Premios para la manada", "fondo_tactical_arena.jpg", DORADO, 0.3, 0.5),
    "eventos": ("EVENTOS", "Doble oro, doble GP y más", "fondo_fortress_hero.jpg", ROJO, 0.3, 0.5),
    "torneos": ("TORNEOS", "Demuestra quién manda", "fondo_lobo.jpg", ROJO, 0.9, 0.5),
}


def generar_assets():
    for k, (t, s, fondo, color, fx, fy) in BANNERS.items():
        banner(t, s, fondo, color, fx, fy).save(os.path.join(ASSETS, f"banner_{k}.png"))
    icono().save(os.path.join(ASSETS, "icono.png"))
    banner_servidor().save(os.path.join(ASSETS, "banner_servidor.png"))


if __name__ == "__main__":
    generar_assets()
    with open(os.path.join(ASSETS, "prueba_bienvenida.png"), "wb") as f:
        f.write(tarjeta_bienvenida(b"", "LoboPrueba", 128).read())
    print("ok")
