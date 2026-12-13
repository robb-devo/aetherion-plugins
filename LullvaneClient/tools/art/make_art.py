"""Draws the Lullvane client's art from fonts only (no AI artwork, so the mod can ship on Modrinth):
the small UI sprites. The LULLVANE wordmark and the mod icon are the network's hand-set pixel mark since 2026-12-13
(AetherionItems/tools/gen_brand.py: wordmark direction a at one texel per pixel, the vane icon b at 4x); this copies
them when that tool is there and keeps the committed files otherwise.

    python3 make_art.py <out-dir>      (out-dir = src/main/resources/assets/lullvane/textures/gui)

The static Cinzel Bold used for headings (assets/lullvane/font/cinzel_bold.ttf) is the variable font pinned to
wght 700 with fontTools: instantiateVariableFont(TTFont("Cinzel-Variable.ttf"), {"wght": 700}).

Fonts: Cinzel (SIL OFL 1.1, tools/art/OFL-Cinzel.txt). Colours follow lullvane.com: ink #10183a, arcane #8e6be0,
gold #efbe4a, parchment #f7ecd2.
"""
import os
import sys

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
CINZEL = os.path.join(HERE, "Cinzel-Variable.ttf")

ARCANE = (142, 107, 224)
ARCANE_DEEP = (42, 26, 107)
GOLD = (239, 190, 74)
GOLD_HI = (255, 220, 133)


def cinzel(size, weight="Black"):
    f = ImageFont.truetype(CINZEL, size)
    f.set_variation_by_name(weight)
    return f


def vertical_gradient(w, h, stops):
    """stops: [(t, (r, g, b)), ...] with t in 0..1 from top to bottom."""
    img = Image.new("RGB", (w, h))
    px = img.load()
    for y in range(h):
        t = y / max(1, h - 1)
        for i in range(len(stops) - 1):
            t0, c0 = stops[i]
            t1, c1 = stops[i + 1]
            if t0 <= t <= t1:
                k = (t - t0) / max(1e-6, t1 - t0)
                c = tuple(int(c0[j] + (c1[j] - c0[j]) * k) for j in range(3))
                break
        else:
            c = stops[-1][1]
        for x in range(w):
            px[x, y] = c
    return img


def text_mask(text, font, tracking, pad):
    """Mask of the text with extra letter spacing; returns (mask, glyph boxes)."""
    widths = [font.getbbox(ch)[2] - font.getbbox(ch)[0] for ch in text]
    asc, desc = font.getmetrics()
    total = sum(widths) + tracking * (len(text) - 1)
    w, h = total + 2 * pad, asc + desc + 2 * pad
    mask = Image.new("L", (w, h), 0)
    d = ImageDraw.Draw(mask)
    x = pad
    for ch, cw in zip(text, widths):
        bx = font.getbbox(ch)
        d.text((x - bx[0], pad), ch, font=font, fill=255)
        x += cw + tracking
    return mask.crop(mask.getbbox())


def wordmark(out):
    """LULLVANE in silver with a violet glow and a gold rule with a diamond, transparent, 2048 wide."""
    font = cinzel(420, "Black")
    letters = text_mask("LULLVANE", font, 46, 40)
    lw, lh = letters.size
    pad_x, pad_top, rule_h = 120, 110, 150
    W, H = lw + 2 * pad_x, lh + pad_top + rule_h + 90
    canvas = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ox, oy = pad_x, pad_top
    # glow: two blurred layers of the letter shape in arcane violet
    glow_mask = Image.new("L", (W, H), 0)
    glow_mask.paste(letters, (ox, oy))
    for radius, alpha in ((60, 120), (22, 150)):
        g = glow_mask.filter(ImageFilter.GaussianBlur(radius))
        g = g.point(lambda v, a=alpha: v * a // 255)
        layer = Image.new("RGBA", (W, H), ARCANE + (0,))
        layer.putalpha(g)
        canvas = Image.alpha_composite(canvas, layer)
    # dark outline under the fill
    outline = glow_mask.filter(ImageFilter.MaxFilter(13))
    ol = Image.new("RGBA", (W, H), ARCANE_DEEP + (0,))
    ol.putalpha(outline.point(lambda v: v * 235 // 255))
    canvas = Image.alpha_composite(canvas, ol)
    # silver fill with a bright band and a lavender foot
    fill = vertical_gradient(lw, lh, [(0.0, (255, 255, 255)), (0.42, (236, 232, 246)), (0.55, (205, 196, 230)),
                                      (0.56, (240, 236, 250)), (1.0, (172, 156, 214))]).convert("RGBA")
    fill.putalpha(letters)
    canvas.alpha_composite(fill, (ox, oy))
    # a thin inner shine at the top edge of each letter
    shine = letters.filter(ImageFilter.MinFilter(9))
    shine = ImageChops.subtract(letters, shine.transform(shine.size, Image.AFFINE, (1, 0, 0, 0, 1, 6)))
    shine_l = Image.new("RGBA", (lw, lh), (255, 255, 255, 0))
    shine_l.putalpha(shine.point(lambda v: v * 120 // 255))
    canvas.alpha_composite(shine_l, (ox, oy))
    # gold rule with a diamond in the middle
    d = ImageDraw.Draw(canvas)
    cy = oy + lh + 70
    cx = W // 2
    for side in (-1, 1):
        x0, x1 = cx + side * 70, cx + side * (lw // 2 - 30)
        for k in range(6):
            a = 255 - k * 38
            d.line([(min(x0, x1), cy - 3 + k), (max(x0, x1), cy - 3 + k)], fill=GOLD + (max(0, a),), width=1)
        # tapering end
        d.polygon([(x1, cy - 4), (x1 + side * 46, cy), (x1, cy + 4)], fill=GOLD + (255,))
    s = 34
    d.polygon([(cx, cy - s), (cx + s * 0.62, cy), (cx, cy + s), (cx - s * 0.62, cy)], fill=GOLD_HI + (255,))
    d.polygon([(cx, cy - s + 10), (cx + s * 0.62 - 7, cy), (cx, cy + s - 10), (cx - s * 0.62 + 7, cy)], fill=GOLD + (255,))
    rule_glow = Image.new("L", (W, H), 0)
    ImageDraw.Draw(rule_glow).rectangle([cx - lw // 2, cy - 10, cx + lw // 2, cy + 10], fill=150)
    rg = Image.new("RGBA", (W, H), GOLD + (0,))
    rg.putalpha(rule_glow.filter(ImageFilter.GaussianBlur(18)).point(lambda v: v * 90 // 255))
    canvas = Image.alpha_composite(rg, canvas)
    canvas = canvas.crop(canvas.getbbox())
    scale = 2048 / canvas.width
    canvas = canvas.resize((2048, round(canvas.height * scale)), Image.LANCZOS)
    canvas.save(os.path.join(out, "wordmark.png"), optimize=True)
    return canvas.size


def icon(path, size=256):
    """The mod icon: a silver Cinzel L on a deep ink disc with a violet ring."""
    S = size * 4
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.ellipse([S * 0.04, S * 0.04, S * 0.96, S * 0.96], fill=(16, 24, 58, 255))
    ring = Image.new("L", (S, S), 0)
    ImageDraw.Draw(ring).ellipse([S * 0.07, S * 0.07, S * 0.93, S * 0.93], outline=255, width=int(S * 0.022))
    rl = Image.new("RGBA", (S, S), ARCANE + (0,))
    rl.putalpha(ring.filter(ImageFilter.GaussianBlur(S * 0.012)))
    img = Image.alpha_composite(img, rl)
    rl2 = Image.new("RGBA", (S, S), (200, 180, 255, 0))
    rl2.putalpha(ring.point(lambda v: v * 200 // 255))
    img = Image.alpha_composite(img, rl2)
    font = cinzel(int(S * 0.66), "Black")
    m = Image.new("L", (S, S), 0)
    bb = font.getbbox("L")
    ImageDraw.Draw(m).text(((S - (bb[2] - bb[0])) / 2 - bb[0], (S - (bb[3] - bb[1])) / 2 - bb[1] - S * 0.01), "L",
                           font=font, fill=255)
    glow = Image.new("RGBA", (S, S), ARCANE + (0,))
    glow.putalpha(m.filter(ImageFilter.GaussianBlur(S * 0.03)).point(lambda v: v * 200 // 255))
    img = Image.alpha_composite(img, glow)
    fill = vertical_gradient(S, S, [(0.0, (255, 255, 255)), (0.5, (230, 224, 246)), (1.0, (170, 152, 214))]).convert("RGBA")
    fill.putalpha(m)
    img = Image.alpha_composite(img, fill)
    img.resize((size, size), Image.LANCZOS).save(path, optimize=True)


def _icon_canvas(S):
    img = Image.new("L", (S, S), 0)
    return img, ImageDraw.Draw(img)


def icons(out, size=96):
    """White UI icons on transparent, one strip: play, person, people, sliders, gear, cube, power, globe, chat, home,
    check, back. Drawn at 4x and scaled down so the edges are smooth."""
    import math
    names = ["play", "person", "people", "sliders", "gear", "cube", "power", "globe", "chat", "home", "check", "back"]
    S = size * 4
    strip = Image.new("RGBA", (size * len(names), size), (255, 255, 255, 0))
    w = int(S * 0.075)  # stroke width
    for k, name in enumerate(names):
        m, d = _icon_canvas(S)
        c = S / 2
        if name == "play":
            d.polygon([(S * 0.32, S * 0.2), (S * 0.32, S * 0.8), (S * 0.8, S * 0.5)], fill=255)
        elif name == "person":
            d.ellipse([c - S * 0.15, S * 0.14, c + S * 0.15, S * 0.44], fill=255)
            d.pieslice([c - S * 0.3, S * 0.52, c + S * 0.3, S * 1.12], 180, 360, fill=255)
        elif name == "people":
            for ox, r, top in ((-0.16, 0.12, 0.2), (0.16, 0.12, 0.2)):
                d.ellipse([c + S * ox - S * r, S * top, c + S * ox + S * r, S * top + 2 * S * r], fill=255)
                d.pieslice([c + S * ox - S * 0.22, S * 0.5, c + S * ox + S * 0.22, S * 0.98], 180, 360, fill=255)
        elif name == "sliders":
            for i, kx in enumerate((0.35, 0.65, 0.45)):
                y = S * (0.27 + 0.23 * i)
                d.rounded_rectangle([S * 0.16, y - w / 2, S * 0.84, y + w / 2], radius=w / 2, fill=255)
                d.ellipse([S * kx - S * 0.075, y - S * 0.075, S * kx + S * 0.075, y + S * 0.075], fill=255)
        elif name == "gear":
            teeth = 8
            pts = []
            for i in range(teeth * 2):
                a = math.pi * 2 * i / (teeth * 2)
                r = S * (0.4 if i % 2 == 0 else 0.31)
                for da in (-0.17, 0.17):
                    pts.append((c + r * math.cos(a + da), c + r * math.sin(a + da)))
            d.polygon(pts, fill=255)
            d.ellipse([c - S * 0.12, c - S * 0.12, c + S * 0.12, c + S * 0.12], fill=0)
        elif name == "cube":
            top = [(c, S * 0.14), (S * 0.84, S * 0.32), (c, S * 0.5), (S * 0.16, S * 0.32)]
            d.line(top + [top[0]], fill=255, width=w, joint="curve")
            d.line([(S * 0.16, S * 0.32), (S * 0.16, S * 0.7), (c, S * 0.88), (S * 0.84, S * 0.7), (S * 0.84, S * 0.32)], fill=255, width=w, joint="curve")
            d.line([(c, S * 0.5), (c, S * 0.88)], fill=255, width=w)
        elif name == "power":
            d.arc([S * 0.18, S * 0.2, S * 0.82, S * 0.84], 300, 240, fill=255, width=w)
            d.rounded_rectangle([c - w / 2, S * 0.1, c + w / 2, S * 0.48], radius=w / 2, fill=255)
        elif name == "globe":
            d.ellipse([S * 0.14, S * 0.14, S * 0.86, S * 0.86], outline=255, width=w)
            d.ellipse([c - S * 0.16, S * 0.14, c + S * 0.16, S * 0.86], outline=255, width=w)
            d.line([(S * 0.16, c), (S * 0.84, c)], fill=255, width=w)
        elif name == "chat":
            d.rounded_rectangle([S * 0.12, S * 0.18, S * 0.88, S * 0.7], radius=S * 0.14, fill=255)
            d.polygon([(S * 0.28, S * 0.66), (S * 0.26, S * 0.88), (S * 0.48, S * 0.68)], fill=255)
            for x in (0.33, 0.5, 0.67):
                d.ellipse([S * x - S * 0.05, S * 0.44 - S * 0.05, S * x + S * 0.05, S * 0.44 + S * 0.05], fill=0)
        elif name == "home":
            d.polygon([(c, S * 0.12), (S * 0.9, S * 0.5), (S * 0.78, S * 0.5), (S * 0.78, S * 0.86), (S * 0.22, S * 0.86),
                       (S * 0.22, S * 0.5), (S * 0.1, S * 0.5)], fill=255)
            d.rectangle([c - S * 0.09, S * 0.6, c + S * 0.09, S * 0.86], fill=0)
        elif name == "check":
            d.line([(S * 0.2, S * 0.52), (S * 0.42, S * 0.74), (S * 0.82, S * 0.28)], fill=255, width=int(w * 1.3), joint="curve")
        elif name == "back":
            d.line([(S * 0.6, S * 0.2), (S * 0.3, S * 0.5), (S * 0.6, S * 0.8)], fill=255, width=int(w * 1.2), joint="curve")
        m = m.resize((size, size), Image.LANCZOS)
        tile = Image.new("RGBA", (size, size), (255, 255, 255, 0))
        tile.putalpha(m)
        strip.paste(tile, (k * size, 0))
    strip.save(os.path.join(out, "icons.png"), optimize=True)
    return names


def round_mask(out, size=128):
    """An anti-aliased white disc: its quarters are the corners of rounded panels, the whole of it a status dot."""
    S = size * 4
    m = Image.new("L", (S, S), 0)
    ImageDraw.Draw(m).ellipse([0, 0, S - 1, S - 1], fill=255)
    m = m.resize((size, size), Image.LANCZOS)
    img = Image.new("RGBA", (size, size), (255, 255, 255, 0))
    img.putalpha(m)
    img.save(os.path.join(out, "round.png"), optimize=True)


def sprites(out):
    """Small UI pieces drawn at 4x and kept as textures the screens scale freely."""
    # soft round glow used for fireflies and the online dot
    S = 64
    g = Image.new("L", (S, S), 0)
    ImageDraw.Draw(g).ellipse([S * 0.3, S * 0.3, S * 0.7, S * 0.7], fill=255)
    g = g.filter(ImageFilter.GaussianBlur(7))
    dot = Image.new("RGBA", (S, S), (255, 255, 255, 0))
    dot.putalpha(g)
    dot.save(os.path.join(out, "glow.png"), optimize=True)
    # vignette for the title screen (black edges, clear middle), stretched over the screen
    W, H = 512, 288
    v = Image.new("L", (W, H), 0)
    px = v.load()
    for y in range(H):
        for x in range(W):
            dx, dy = (x - W / 2) / (W / 2), (y - H / 2) / (H / 2)
            r = (dx * dx * 0.9 + dy * dy * 1.1) ** 0.5
            px[x, y] = int(max(0, min(255, (r - 0.55) / 0.6 * 255)))
    vig = Image.new("RGBA", (W, H), (11, 8, 6, 0))  # the ink of the brand (gen_carrier OUT)
    vig.putalpha(v.filter(ImageFilter.GaussianBlur(8)))
    vig.save(os.path.join(out, "vignette.png"), optimize=True)


if __name__ == "__main__":
    out = sys.argv[1]
    os.makedirs(out, exist_ok=True)
    brand = os.path.normpath(os.path.join(HERE, "..", "..", "..", "AetherionItems", "tools"))
    if os.path.isfile(os.path.join(brand, "gen_brand.py")):
        sys.path.insert(0, brand)
        import gen_brand
        gen_brand.wordmark("a").save(os.path.join(out, "wordmark.png"), optimize=True)
        gen_brand.up(gen_brand.icon(), 4).save(
            os.path.join(os.path.dirname(os.path.dirname(out)), "icon.png"), optimize=True)
        print("wordmark + icon from gen_brand.py")
    else:
        print("gen_brand.py not here: wordmark.png and icon.png stay as committed")
    sprites(out)
    print("icons", icons(out))
    round_mask(out)
    print("done")
