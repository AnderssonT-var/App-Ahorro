"""Genera el ícono 512×512 y el gráfico destacado 1024×500 de Google Play (diseño original de Tovel)."""
import os
from PIL import Image, ImageDraw, ImageFont

OUT = os.path.join(os.path.dirname(__file__), "..", "entrega", "imagenes")
FONT_DIR = "/usr/share/fonts/opentype/inter/"
S = 4  # supermuestreo para bordes suaves


def gradient(w, h, c1, c2):
    img = Image.new("RGB", (w, h))
    px = img.load()
    for y in range(h):
        for x in range(w):
            t = (x / w + y / h) / 2
            px[x, y] = tuple(round(a + (b - a) * t) for a, b in zip(c1, c2))
    return img


def grid(draw, x0, y0, cell, gap, radius, filled, stroke, color=(255, 255, 255)):
    for r in range(3):
        for c in range(3):
            x = x0 + c * (cell + gap)
            y = y0 + r * (cell + gap)
            box = [x, y, x + cell, y + cell]
            if r * 3 + c < filled:
                draw.rounded_rectangle(box, radius, fill=color)
            else:
                inset = stroke / 2
                draw.rounded_rectangle([box[0] + inset, box[1] + inset, box[2] - inset, box[3] - inset], radius, outline=color, width=stroke)


def icon():
    size = 512 * S
    img = gradient(512, 512, (110, 130, 101), (63, 82, 57)).resize((size, size))
    d = ImageDraw.Draw(img)
    # Mismo dibujo que el ícono adaptativo (tabla de 3×3), más grande: Play no recorta zona segura.
    cell, gap = 0.18 * size, 0.03 * size
    total = 3 * cell + 2 * gap
    x0 = (size - total) / 2
    grid(d, x0, x0, cell, gap, 0.045 * size, 6, round(0.026 * size))
    img.resize((512, 512), Image.LANCZOS).save(os.path.join(OUT, "icono-512.png"))


def feature():
    w, h = 1024 * S, 500 * S
    img = gradient(1024, 500, (110, 130, 101), (52, 70, 47)).resize((w, h))
    d = ImageDraw.Draw(img)
    # Tabla grande de casillas a la derecha, como en la app.
    cell, gap = 92 * S, 14 * S
    grid(d, 690 * S, 82 * S, cell, gap, 20 * S, 6, 7 * S)
    title = ImageFont.truetype(FONT_DIR + "Inter-Bold.otf", 108 * S)
    sub = ImageFont.truetype(FONT_DIR + "Inter-Medium.otf", 38 * S)
    small = ImageFont.truetype(FONT_DIR + "Inter-Regular.otf", 27 * S)
    d.text((72 * S, 120 * S), "Ahorro", font=title, fill=(255, 255, 255))
    d.text((76 * S, 262 * S), "Ahorra una casilla a la vez", font=sub, fill=(255, 255, 255))
    d.text((76 * S, 322 * S), "Reto de 52 semanas · 100 sobres · 365 días", font=small, fill=(232, 238, 228))
    img.resize((1024, 500), Image.LANCZOS).save(os.path.join(OUT, "grafico-destacado-1024x500.png"))


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    icon()
    feature()
    print("listo")


# --- Diseño 1.0.1 (oscuro + lima) ---
JAKARTA = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res", "font", "plus_jakarta_sans.ttf")
INK, LIME, ON_LIME = (244, 241, 234), (216, 184, 120), (30, 36, 32)
ABETO = (35, 68, 58)


def jakarta(size, weight):
    f = ImageFont.truetype(JAKARTA, size)
    f.set_variation_by_axes([weight])
    return f


def feature_v2(lang):
    w, h = 1024 * S, 500 * S
    img = Image.new("RGB", (w, h), INK)
    # Brillo lima suave detrás de las casillas.
    glow = Image.new("L", (w, h), 0)
    gd = ImageDraw.Draw(glow)
    for r in range(60, 0, -1):
        a = int(55 * (1 - r / 60) ** 2)
        gd.ellipse([760 * S - r * 7 * S, 250 * S - r * 6 * S, 760 * S + r * 7 * S, 250 * S + r * 6 * S], fill=a)
    img.paste(Image.new("RGB", (w, h), LIME), (0, 0), glow)
    d = ImageDraw.Draw(img)
    # Casillas como en la app: 4 × 3, las primeras marcadas.
    num = jakarta(28 * S, 800)
    cw, ch, gx, gy = 100 * S, 64 * S, 16 * S, 18 * S
    x0, y0 = 536 * S, 130 * S
    for i in range(12):
        r, c = divmod(i, 4)
        x, y = x0 + c * (cw + gx), y0 + r * (ch + gy)
        box = [x, y, x + cw, y + ch]
        label = f"${i + 1}"
        if i < 7:
            d.rounded_rectangle(box, ch // 2, fill=LIME)
            color = ON_LIME
        else:
            d.rounded_rectangle(box, ch // 2, outline=ABETO, width=4 * S)
            color = ABETO
        tw = d.textlength(label, font=num)
        d.text((x + (cw - tw) / 2, y + ch / 2), label, font=num, fill=color, anchor="lm")
    texts = {
        "es": ("Ahorra una casilla a la vez", "52 semanas · 100 sobres · 365 días"),
        "en": ("Save one box at a time", "52 weeks · 100 envelopes · 365 days"),
    }[lang]
    d.text((70 * S, 120 * S), "Ahorro", font=jakarta(104 * S, 800), fill=ABETO)
    d.text((74 * S, 262 * S), texts[0], font=jakarta(34 * S, 700), fill=(133, 101, 42))
    d.text((74 * S, 318 * S), texts[1], font=jakarta(24 * S, 500), fill=(102, 107, 99))
    d.text((74 * S, 420 * S), "Desarrollado por A.T.", font=jakarta(18 * S, 500), fill=(102, 107, 99))
    img.resize((1024, 500), Image.LANCZOS).save(os.path.join(OUT, f"grafico-destacado-1024x500-{lang}.png"))


if __name__ == "__main__":
    feature_v2("es")
    feature_v2("en")
    print("gráficos v2 listos")
