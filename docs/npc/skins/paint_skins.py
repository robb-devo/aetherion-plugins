#!/usr/bin/env python3
"""
Aetherion NPC skin painter.

Every NPC skin in AetherionQuests/src/main/resources/skins/cast/ is produced by this
script from the specs below. No third-party textures, no player accounts, no
creator skins: each PNG is original pixel art composed from simple layers
(skin tone, face, hair, hat, torso, sleeves, legs, boots, props).

Run:  python3 paint_skins.py <out_dir> [--preview preview.png]
        (the classic Quests cast: every CAST id that is not in MODULE_OUT)
      python3 paint_skins.py --modules [--root <repo>] [--preview sheet.png]
        (the villager replacements: each MODULE_OUT id to <repo>/<its module>/.../skins/cast/)
Needs Pillow. Deterministic (seeded per NPC id), so re-running gives identical files.
"""
import random
import sys
import zlib

from PIL import Image

# ---------------------------------------------------------------------------
# UV layout (64x64 modern skin). Box origin (u, v), size (w, h, d).
# ---------------------------------------------------------------------------
BOXES = {
    # part: (base_uv, overlay_uv, w, h, d)
    "head": ((0, 0), (32, 0), 8, 8, 8),
    "body": ((16, 16), (16, 32), 8, 12, 4),
    "rarm": ((40, 16), (40, 32), 4, 12, 4),
    "larm": ((32, 48), (48, 48), 4, 12, 4),
    "rleg": ((0, 16), (0, 32), 4, 12, 4),
    "lleg": ((16, 48), (0, 48), 4, 12, 4),
}
FACES = ("top", "bottom", "right", "front", "left", "back")
SHADE = {"top": 1.08, "bottom": 0.72, "front": 1.0, "left": 0.9, "right": 0.9, "back": 0.84}


def face_rects(u, v, w, h, d):
    return {
        "top": (u + d, v, w, d),
        "bottom": (u + d + w, v, w, d),
        "right": (u, v + d, d, h),
        "front": (u + d, v + d, w, h),
        "left": (u + d + w, v + d, d, h),
        "back": (u + d + w + d, v + d, w, h),
    }


def hexc(s, a=255):
    s = s.lstrip("#")
    return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), a)


def shade(c, f):
    if c is None:
        return None
    return (max(0, min(255, int(c[0] * f))), max(0, min(255, int(c[1] * f))),
            max(0, min(255, int(c[2] * f))), c[3])


def mix(a, b, t):
    return tuple(int(a[i] * (1 - t) + b[i] * t) for i in range(3)) + (a[3],)


class Painter:
    def __init__(self, npc_id, slim=False):
        self.im = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
        self.rng = random.Random(zlib.crc32(npc_id.encode()))
        self.slim = slim

    def dims(self, part):
        base, over, w, h, d = BOXES[part]
        if self.slim and part in ("rarm", "larm"):
            w = 3
        return base, over, w, h, d

    def jitter(self, c, amt=5):
        if c is None:
            return None
        j = self.rng.randint(-amt, amt)
        return (max(0, min(255, c[0] + j)), max(0, min(255, c[1] + j)),
                max(0, min(255, c[2] + j)), c[3])

    def paint(self, part, fn, overlay=False, faces=FACES, noise=5, shading=True):
        """fn(face, x, y, w, h) -> rgba or None (skip)."""
        base, over, w, h, d = self.dims(part)
        u, v = over if overlay else base
        for face, (fx, fy, fw, fh) in face_rects(u, v, w, h, d).items():
            if face not in faces:
                continue
            for y in range(fh):
                for x in range(fw):
                    c = fn(face, x, y, fw, fh)
                    if c is None:
                        continue
                    if shading:
                        f = SHADE[face]
                        if face not in ("top", "bottom") and fh > 4:
                            # soft vertical light: brighter at the top of a limb
                            f *= 1.04 - 0.08 * (y / (fh - 1))
                        c = shade(c, f)
                    self.im.putpixel((fx + x, fy + y), self.jitter(c, noise))

    def put(self, part, face, x, y, c, overlay=False):
        base, over, w, h, d = self.dims(part)
        u, v = over if overlay else base
        fx, fy, fw, fh = face_rects(u, v, w, h, d)[face]
        if 0 <= x < fw and 0 <= y < fh and c is not None:
            self.im.putpixel((fx + x, fy + y), c)

    def get(self, part, face, x, y, overlay=False):
        base, over, w, h, d = self.dims(part)
        u, v = over if overlay else base
        fx, fy, fw, fh = face_rects(u, v, w, h, d)[face]
        return self.im.getpixel((fx + x, fy + y)) if 0 <= x < fw and 0 <= y < fh else None


# ---------------------------------------------------------------------------
# Palettes
# ---------------------------------------------------------------------------
SKIN = {
    "pale": hexc("f1d2bd"), "light": hexc("e7b996"), "warm": hexc("d49a73"),
    "tan": hexc("b97c55"), "brown": hexc("8d5a3c"), "deep": hexc("5e3a26"),
}
EYES = {
    "brown": hexc("4a2d1a"), "blue": hexc("3a6fb0"), "green": hexc("3f7a45"),
    "grey": hexc("6b7178"), "amber": hexc("b07a22"), "dark": hexc("26201c"),
    "violet": hexc("7a4ab8"), "glow": hexc("7dffb0"),
}
WHITE_EYE = hexc("f4f1ea")


# ---------------------------------------------------------------------------
# Layers
# ---------------------------------------------------------------------------
def layer_skin(p, tone):
    for part in BOXES:
        p.paint(part, lambda f, x, y, w, h: tone, noise=3)


def layer_face(p, s):
    tone = SKIN[s["skin"]]
    eye = EYES[s.get("eyes", "brown")]
    hair = hexc(s["hair"]) if s.get("hair") else None
    brow = shade(hair, 0.8) if hair else shade(tone, 0.6)
    if s.get("brow"):
        brow = hexc(s["brow"])
    # cheeks / nose / mouth
    blush = mix(tone, hexc("d8645a"), 0.28)
    if s.get("rosy"):
        p.put("head", "front", 1, 5, blush)
        p.put("head", "front", 6, 5, blush)
    p.put("head", "front", 3, 5, shade(tone, 0.88))
    p.put("head", "front", 4, 5, shade(tone, 0.84))
    mouth = s.get("mouth", "flat")
    lip = mix(shade(tone, 0.7), hexc("8a3b36"), 0.35)
    if mouth == "flat":
        p.put("head", "front", 3, 6, lip)
        p.put("head", "front", 4, 6, lip)
    elif mouth == "smirk":
        p.put("head", "front", 3, 6, lip)
        p.put("head", "front", 4, 6, lip)
        p.put("head", "front", 5, 6, shade(tone, 0.8))
    elif mouth == "grin":
        for x in (2, 3, 4, 5):
            p.put("head", "front", x, 6, hexc("f0ece2") if x in (3, 4) else lip)
    elif mouth == "gold":
        p.put("head", "front", 3, 6, lip)
        p.put("head", "front", 4, 6, hexc("f2c230"))
        p.put("head", "front", 5, 6, lip)
    # eyes: outer white, inner iris; optional sleepy lid
    ey = s.get("eye_row", 4)
    lx, rx = (1, 2), (5, 6)
    if s.get("eyes_style") == "narrow":
        p.put("head", "front", 2, ey, eye)
        p.put("head", "front", 5, ey, eye)
        p.put("head", "front", 1, ey, shade(tone, 0.85))
        p.put("head", "front", 6, ey, shade(tone, 0.85))
    else:
        p.put("head", "front", lx[0], ey, WHITE_EYE)
        p.put("head", "front", lx[1], ey, eye)
        p.put("head", "front", rx[0], ey, eye)
        p.put("head", "front", rx[1], ey, WHITE_EYE)
    if s.get("brows", True):
        for x in (1, 2, 5, 6):
            p.put("head", "front", x, ey - 1, brow)
        if s.get("frown"):
            p.put("head", "front", 2, ey - 1, shade(brow, 0.8))
            p.put("head", "front", 5, ey - 1, shade(brow, 0.8))
            p.put("head", "front", 1, ey - 1, tone)
            p.put("head", "front", 6, ey - 1, tone)
    if s.get("scar"):
        sc = mix(tone, hexc("a44c4a"), 0.5)
        for (x, y) in ((6, 2), (6, 3), (5, 5)):
            p.put("head", "front", x, y, sc)
    if s.get("freckles"):
        fr = shade(tone, 0.78)
        for (x, y) in ((1, 5), (2, 6), (6, 5), (5, 6)):
            p.put("head", "front", x, y, fr)
    if s.get("soot"):
        so = mix(tone, hexc("2b2622"), 0.45)
        for (x, y) in ((1, 6), (6, 2), (0, 5)):
            p.put("head", "front", x, y, so)
    if s.get("wrinkles"):
        wr = shade(tone, 0.82)
        p.put("head", "front", 0, ey, wr)
        p.put("head", "front", 7, ey, wr)
    # beard / moustache / stubble
    beard = s.get("beard")
    if beard:
        bc = hexc(s.get("beard_color", s.get("hair", "3a2a20")))
        if beard == "full":
            for y in (5, 6, 7):
                for x in range(8):
                    if y == 5 and x in (3, 4):
                        continue
                    p.put("head", "front", x, y, p.jitter(bc if y > 5 or x in (0, 1, 2, 5, 6, 7) else bc, 6))
            p.put("head", "front", 3, 6, shade(bc, 0.55))
            p.put("head", "front", 4, 6, shade(bc, 0.55))
            p.paint("head", lambda f, x, y, w, h: bc if y >= 5 and (x >= 5 if f == "right" else x <= 2) else None,
                    faces=("right", "left"))
            p.paint("head", lambda f, x, y, w, h: bc if y >= 6 else None, faces=("bottom",))
        elif beard == "moustache":
            for x in (2, 3, 4, 5):
                p.put("head", "front", x, 5, bc)
            p.put("head", "front", 1, 6, shade(bc, 0.9))
            p.put("head", "front", 6, 6, shade(bc, 0.9))
        elif beard == "goatee":
            for x in (3, 4):
                p.put("head", "front", x, 7, bc)
            p.put("head", "front", 2, 5, bc)
            p.put("head", "front", 5, 5, bc)
        elif beard == "stubble":
            st = mix(tone, bc, 0.35)
            for y in (6, 7):
                for x in range(1, 7):
                    if not (y == 6 and x in (3, 4)):
                        p.put("head", "front", x, y, st)
        elif beard == "thin_moustache":
            p.put("head", "front", 2, 5, bc)
            p.put("head", "front", 5, 5, bc)
            p.put("head", "front", 3, 5, shade(bc, 1.1))
            p.put("head", "front", 4, 5, shade(bc, 1.1))


def layer_hair(p, s):
    if not s.get("hair"):
        return
    hc = hexc(s["hair"])
    style = s.get("hair_style", "short")
    dark = shade(hc, 0.8)

    def hair_fn(face, x, y, w, h):
        if face == "top":
            if style == "bald":
                return None
            return hc if (x + y) % 5 else dark
        if face == "bottom":
            return None
        if style == "bald":
            # fringe of hair on sides/back only, low
            if face in ("left", "right", "back") and 2 <= y <= 4:
                return hc
            return None
        if face == "front":
            fr = s.get("fringe", 1)
            if y < fr:
                return hc if (x % 3) else dark
            if style in ("long", "bun", "braid") and y < 7 and x in (0, 7):
                return hc
            return None
        if face in ("left", "right"):
            limit = {"short": 3, "messy": 4, "long": 8, "bun": 5, "braid": 6, "crop": 2}.get(style, 3)
            # sideburns near the face edge
            edge = x >= w - 2 if face == "right" else x <= 1
            if y < limit or (style == "short" and edge and y < 5):
                return hc if (x + y) % 4 else dark
            return None
        if face == "back":
            limit = {"short": 5, "messy": 6, "long": 8, "bun": 7, "braid": 8, "crop": 3}.get(style, 5)
            if y < limit:
                return hc if (x + 2 * y) % 5 else dark
            return None
        return None

    p.paint("head", hair_fn, noise=6)
    if style == "messy":
        p.paint("head", lambda f, x, y, w, h: (hc if (x * 7 + y * 3) % 4 == 0 else None)
                if (f == "top" or (f != "bottom" and y < 2)) else None, overlay=True, noise=8)
    if style == "bun":
        # bun on the back of the hat layer
        p.paint("head", lambda f, x, y, w, h: (shade(hc, 1.05) if 2 <= x <= 5 and 1 <= y <= 3 else None)
                if f == "back" else None, overlay=True)
    if style == "braid":
        p.paint("body", lambda f, x, y, w, h: (hc if x in (3, 4) and y < 7 else None) if f == "back" else None,
                overlay=True)
    if style == "ponytail":
        p.paint("head", lambda f, x, y, w, h: (hc if x in (3, 4) and y >= 4 else None) if f == "back" else None,
                overlay=True)


def layer_hat(p, s):
    hat = s.get("hat")
    if not hat:
        return
    kind = hat["kind"]
    c = hexc(hat["color"])
    band = hexc(hat.get("band", "000000")) if hat.get("band") else shade(c, 0.7)
    rows = hat.get("rows", 2)

    def cap(face, x, y, w, h):
        if face == "top":
            return c
        if face == "bottom":
            return None
        if y < rows:
            return c if y < rows - 1 else band
        if face == "front" and kind in ("cap", "flatcap", "visor") and y == rows:
            return shade(c, 0.75)  # brim shadow line
        return None

    def wide(face, x, y, w, h):
        # wide brim approximated: whole top + two rows of sides + band
        if face == "top":
            return c if (x + y) % 3 else shade(c, 0.9)
        if face == "bottom":
            return shade(c, 0.6) if (x in (0, 7) or y in (0, 7)) else None
        if y == 0:
            return c
        if y == 1:
            return band
        if y == 2:
            return shade(c, 0.95)
        return None

    def hood(face, x, y, w, h):
        if face == "top":
            return c
        if face == "bottom":
            return None
        if face == "front":
            if y < 2 or x in (0, 7):
                return c if y < 7 else shade(c, 0.8)
            return None
        return c if (x + y) % 6 else shade(c, 0.85)

    def hardhat(face, x, y, w, h):
        if face == "top":
            return c if (x + y) % 4 else shade(c, 1.1)
        if face == "bottom":
            return None
        if y == 0:
            return shade(c, 1.1)
        if y == 1:
            return c
        if y == 2:
            return shade(c, 0.7)
        return None

    def sou(face, x, y, w, h):  # sou'wester: long back flap
        if face == "top":
            return c
        if face == "bottom":
            return None
        if face == "back":
            return c if y < 7 else shade(c, 0.8)
        if face in ("left", "right"):
            return c if y < 3 or (y < 6 and (x >= 3 if face == "left" else x <= 4)) else None
        return c if y < 2 else None

    def bandana(face, x, y, w, h):
        if face == "top":
            return c if (x + y) % 2 else shade(c, 0.85)
        if face == "bottom":
            return None
        if y < 2:
            return c if (x + y) % 2 else hexc(hat.get("dot", "f2f2f2"))
        if face == "back" and y < 4 and x in (3, 4):
            return c
        return None

    def tophat(face, x, y, w, h):
        if face == "top":
            return c
        if face == "bottom":
            return None
        if y < 2:
            return c
        if y == 2:
            return band
        return None

    def beanie(face, x, y, w, h):
        if face == "top":
            return c if (x // 2 + y) % 2 else shade(c, 0.85)
        if face == "bottom":
            return None
        if y < 2:
            return c if x % 2 else shade(c, 0.88)
        if y == 2:
            return shade(c, 0.75)
        return None

    def headscarf(face, x, y, w, h):
        if face == "top":
            return c
        if face == "bottom":
            return None
        if face == "front":
            return c if y < 2 else None
        return c if y < 4 else (c if face == "back" and y < 6 else None)

    def visor(face, x, y, w, h):
        if face == "front" and y in (1, 2):
            return c
        if face in ("left", "right") and y == 1:
            return band
        if face == "back" and y == 1:
            return band
        return None

    def turban(face, x, y, w, h):
        if face == "top":
            return c if (x + y) % 3 else shade(c, 0.85)
        if face == "bottom":
            return None
        if y < 3:
            return c if (x + y) % 3 else shade(c, 0.8)
        if face == "front" and y == 3 and x in (3, 4):
            return hexc(hat.get("gem", "e0c040"))
        return None

    def miner(face, x, y, w, h):
        # a miner's helmet: a domed shell with a ridge from front to back and a lip all round, lower at the back
        if face == "bottom":
            return None
        if face == "top":
            if x in (3, 4):
                return shade(c, 1.18) if y % 3 else shade(c, 1.06)
            return shade(c, 0.9) if x in (0, 7) or y in (0, 7) else c
        back = face == "back" or (face == "right" and x < 4) or (face == "left" and x >= 4)
        lip = rows if back else rows - 1
        if y < lip:
            return shade(c, 1.1) if y == 0 else c
        if y == lip:
            return shade(c, 0.6)
        return None

    fn = {"cap": cap, "flatcap": cap, "officer": cap, "wide": wide, "hood": hood, "hardhat": hardhat,
          "sou": sou, "bandana": bandana, "tophat": tophat, "fedora": tophat, "beanie": beanie,
          "headscarf": headscarf, "visor": visor, "turban": turban, "miner": miner}[kind]
    p.paint("head", fn, overlay=True, noise=5)
    if kind == "miner":
        miner_gear(p, s, hat, c, rows)
    if kind == "hardhat" and hat.get("lamp"):
        p.put("head", "front", 3, 1, hexc("fff4b0"), overlay=True)
        p.put("head", "front", 4, 1, hexc("ffe070"), overlay=True)
    if kind == "officer":
        p.put("head", "front", 3, 0, hexc(hat.get("badge", "f0c040")), overlay=True)
        p.put("head", "front", 4, 0, hexc(hat.get("badge", "f0c040")), overlay=True)
    if hat.get("feather"):
        fc = hexc(hat["feather"])
        for (x, y) in ((6, 0), (7, 0), (7, 1)):
            p.put("head", "left", x - 4, y, fc, overlay=True)
    if hat.get("goggles"):
        gc = hexc(hat["goggles"])
        for x in range(8):
            p.put("head", "front", x, rows + 1 if kind != "none" else 2, hexc("3a3028"), overlay=True)
        for x in (1, 2, 5, 6):
            p.put("head", "front", x, rows + 1, gc, overlay=True)


def miner_gear(p, s, hat, c, rows):
    """A miner's helmet's extras: the lamp on the front (housing, lens, the bracket on the lip), knocks and scratches
    on an old shell (worn), ear defenders for a driller (ears), the lamp's cable down the back to the battery on the
    belt (lamp.cable)."""
    lip = rows - 1
    for _ in range(hat.get("worn", 0)):
        face = p.rng.choice(("top", "top", "right", "left", "back"))
        x = p.rng.randint(0, 7)
        y = p.rng.randint(0, 7) if face == "top" else p.rng.randint(0, lip - 1)
        if face == "top" and x in (3, 4):
            continue  # the ridge stays whole
        was = p.get("head", face, x, y, overlay=True)
        if was and was[3]:
            p.put("head", face, x, y, shade(was, 0.68) if p.rng.random() < 0.6 else mix(was, hexc("e8e2d4"), 0.3),
                  overlay=True)
    lamp = hat.get("lamp")
    if lamp:
        lamp = lamp if isinstance(lamp, dict) else {}
        housing = hexc(lamp.get("housing", "4a4a4e"))
        lens = hexc(lamp.get("lens", "fff6cc"))
        glow = hexc(lamp.get("glow", "ffd75e"))
        x0 = lamp.get("x", 2)
        ly = max(0, lip - 2)  # the lens sits just above the lip
        for y in range(max(0, ly - 1), lip):
            p.put("head", "front", x0, y, housing, overlay=True)
            p.put("head", "front", x0 + 3, y, shade(housing, 0.82), overlay=True)
        if ly > 0:
            p.put("head", "front", x0 + 1, ly - 1, shade(housing, 1.1), overlay=True)
            p.put("head", "front", x0 + 2, ly - 1, housing, overlay=True)
        p.put("head", "front", x0 + 1, ly, lens, overlay=True)
        p.put("head", "front", x0 + 2, ly, mix(lens, glow, 0.45), overlay=True)
        p.put("head", "front", x0 + 1, ly + 1, mix(lens, glow, 0.6), overlay=True)
        p.put("head", "front", x0 + 2, ly + 1, glow, overlay=True)
        # the bracket on the lip, and the housing seen from above
        p.put("head", "front", x0 + 1, lip, shade(housing, 0.7), overlay=True)
        p.put("head", "front", x0 + 2, lip, shade(housing, 0.7), overlay=True)
        p.put("head", "top", x0 + 1, 7, housing, overlay=True)
        p.put("head", "top", x0 + 2, 7, housing, overlay=True)
    if hat.get("ears"):
        cup = hexc(hat["ears"])
        for face, xs in (("right", (2, 3, 4)), ("left", (3, 4, 5))):
            for y in range(lip + 1, lip + 4):
                for x in xs:
                    edge = y in (lip + 1, lip + 3) or x in (xs[0], xs[2])
                    p.put("head", face, x, y, shade(cup, 0.85) if edge else shade(cup, 1.2), overlay=True)
    if lamp and lamp.get("cable"):
        wire = hexc(lamp.get("wire", "1e1e22"))
        cx = lamp.get("cable_x", 5)  # down the back, a little off the middle
        for y in range(rows + 1, 8):
            p.put("head", "back", cx, y, wire, overlay=True)
        row = s.get("torso", {}).get("belt_row", 9)
        for y in range(0, row - 1):
            p.put("body", "back", cx, y, wire, overlay=True)
        box = hexc(lamp.get("battery", "3a3e42"))
        for y in range(row - 1, row + 2):
            for x in range(cx - 1, cx + 2):
                p.put("body", "back", x, y, shade(box, 1.25) if y == row - 1 else box, overlay=True)


def layer_dust(p, s):
    """Rock dust on a miner's work clothes: flecks all over, thicker low on the legs and on the forearms, dirt on the
    knees; the helmet takes a little of it too (never the face or the lamp). Seeded per NPC like everything else, and
    painted last, so an NPC without dust comes out exactly as before."""
    dust = s.get("dust")
    if not dust:
        return
    amount = dust.get("amount", 0.18)
    grit = hexc(dust.get("color", "a39c8e"))
    soot = hexc(dust.get("soot", "2b2622"))
    knees = hexc(dust["knees"]) if dust.get("knees") else None
    for part in ("body", "rarm", "larm", "rleg", "lleg", "head"):
        base, over, w, h, d = p.dims(part)
        for (u, v) in ((over,) if part == "head" else (base, over)):
            for face, (fx, fy, fw, fh) in face_rects(u, v, w, h, d).items():
                if face == "bottom" or (part == "head" and face == "front"):
                    continue
                for y in range(fh):
                    low = y / max(1, fh - 1)
                    for x in range(fw):
                        c = p.im.getpixel((fx + x, fy + y))
                        if c[3] == 0:
                            continue
                        if part in ("rleg", "lleg"):
                            chance = amount * (0.45 + 0.85 * low)
                        elif part in ("rarm", "larm"):
                            chance = amount * (0.6 + 0.7 * low)
                        elif part == "head":
                            chance = amount * 0.45
                        else:
                            chance = amount * (0.9 if face == "front" else 0.65)
                        r = p.rng.random()
                        if r < chance:
                            c = mix(c, grit, p.rng.uniform(0.2, 0.38))
                        elif r < chance * 1.2:
                            c = mix(c, soot, p.rng.uniform(0.15, 0.25))
                        if knees and part in ("rleg", "lleg") and face == "front" and (u, v) == base and y in (5, 6):
                            c = mix(c, knees, 0.3)
                        p.im.putpixel((fx + x, fy + y), c)


def layer_accessories_head(p, s):
    acc = s.get("face_acc")
    if acc == "glasses":
        fr = hexc(s.get("glasses_color", "2a2a2a"))
        ey = s.get("eye_row", 4)
        for x in (0, 3, 4, 7):
            p.put("head", "front", x, ey, fr, overlay=True)
        for x in (1, 2, 5, 6):
            p.put("head", "front", x, ey - 1, fr, overlay=True)
    elif acc == "monocle":
        fr = hexc(s.get("glasses_color", "d8b040"))
        ey = s.get("eye_row", 4)
        lens = hexc(s.get("lens", "b8e0ff"), 150)
        p.put("head", "front", 5, ey, lens, overlay=True)
        p.put("head", "front", 4, ey, fr, overlay=True)
        p.put("head", "front", 5, ey - 1, fr, overlay=True)
        p.put("head", "front", 5, ey + 1, fr, overlay=True)
        p.put("head", "front", 6, ey + 1, fr, overlay=True)
    elif acc == "eyepatch":
        ey = s.get("eye_row", 4)
        p.put("head", "front", 5, ey, hexc("1c1a18"), overlay=True)
        p.put("head", "front", 6, ey, hexc("1c1a18"), overlay=True)
        for x in range(8):
            if x not in (5, 6):
                p.put("head", "front", x, ey - 2 + (1 if x > 5 else 0), None)
    if s.get("earring"):
        p.put("head", "right", 5, 5, hexc(s["earring"]), overlay=True)
    if s.get("pencil_ear"):
        p.put("head", "left", 1, 3, hexc("f2c230"), overlay=True)
        p.put("head", "left", 2, 3, hexc("f2c230"), overlay=True)
        p.put("head", "left", 3, 3, hexc("e8b0a0"), overlay=True)
    if s.get("pipe"):
        p.put("head", "front", 5, 6, hexc("5a3a22"), overlay=True)
        p.put("head", "front", 6, 6, hexc("5a3a22"), overlay=True)
        p.put("head", "front", 6, 5, hexc("3a2616"), overlay=True)
    if s.get("straw"):
        p.put("head", "front", 5, 6, hexc("e8d070"), overlay=True)
        p.put("head", "front", 6, 7, hexc("e8d070"), overlay=True)


def layer_torso(p, s):
    t = s["torso"]
    shirt = hexc(t["shirt"])
    over = t.get("over")  # apron | vest | coat | overalls | robe | none
    oc = hexc(t["over_color"]) if t.get("over_color") else None
    pattern = t.get("pattern")

    def shirt_fn(face, x, y, w, h):
        c = shirt
        if pattern == "check":
            alt = hexc(t.get("pattern_color", "1d1d1d"))
            if (x // 2 + y // 2) % 2 == 0:
                c = alt
            elif (x + y) % 2 == 0:
                c = mix(shirt, alt, 0.25)
        elif pattern == "stripes":
            if y % 2 == 0:
                c = hexc(t.get("pattern_color", "f2f2f2"))
        elif pattern == "vstripes":
            if x % 3 == 0:
                c = hexc(t.get("pattern_color", "f2f2f2"))
        elif pattern == "pinstripe":
            if x % 2 == 0 and face in ("front", "back"):
                c = mix(shirt, hexc(t.get("pattern_color", "c8c8c8")), 0.35)
        if face == "front" and t.get("collar") and y == 0 and x in (2, 3, 4, 5):
            c = hexc(t["collar"])
        return c

    p.paint("body", shirt_fn)
    # sleeves on arms
    sleeve = hexc(t.get("sleeve", t["shirt"]))
    sleeve_len = t.get("sleeve_len", 12)  # rows of sleeve from shoulder
    glove = hexc(t["gloves"]) if t.get("gloves") else None
    cuff = hexc(t["cuff"]) if t.get("cuff") else None

    def arm_fn(face, x, y, w, h):
        if face == "top":
            return sleeve
        if face == "bottom":
            return glove
        if glove and y >= 9:
            return glove
        if cuff and y == sleeve_len - 1 and sleeve_len < 12:
            return cuff
        if y < sleeve_len:
            c = sleeve
            if pattern == "check" and t.get("check_sleeves", True):
                alt = hexc(t.get("pattern_color", "1d1d1d"))
                if (x // 2 + y // 2) % 2 == 0:
                    c = alt
            if pattern == "stripes" and t.get("stripe_sleeves") and y % 2 == 0:
                c = hexc(t.get("pattern_color", "f2f2f2"))
            return c
        return None

    for arm in ("rarm", "larm"):
        p.paint(arm, arm_fn)

    # overlays on the body
    if over == "apron" and oc:
        top = t.get("apron_top", 4)

        def apron(face, x, y, w, h):
            if face == "front":
                if y >= top:
                    return oc if y < h - 1 else shade(oc, 0.8)
                if x in (1, 6):
                    return shade(oc, 0.85)  # straps
                if y == top - 1 and 1 <= x <= 6:
                    return oc
            if face == "back" and x in (1, 6) and y < top + 1:
                return shade(oc, 0.8)
            if face in ("left", "right") and y == top + 1:
                return shade(oc, 0.7)  # tie string
            return None

        p.paint("body", apron, overlay=True)
        if t.get("apron_pocket"):
            pc = shade(oc, 0.78)
            for x in range(2, 6):
                p.put("body", "front", x, top + 3, pc, overlay=True)
    elif over == "vest" and oc:
        def vest(face, x, y, w, h):
            if face == "front":
                if x in (0, 1, 2, 5, 6, 7) and y < 9:
                    return oc if y < 8 else shade(oc, 0.8)
                return None
            if face in ("left", "right", "back") and y < 9:
                return oc
            if face == "top":
                return oc
            return None
        p.paint("body", vest, overlay=True)
    elif over == "coat" and oc:
        def coat(face, x, y, w, h):
            if face == "front":
                if x in (0, 1, 2, 5, 6, 7):
                    if t.get("lapel") and y < 4 and x in (2, 5):
                        return shade(oc, 0.75)
                    return oc
                return None
            if face == "top":
                return oc
            if face in ("left", "right", "back"):
                return oc
            return None
        p.paint("body", coat, overlay=True)
        # coat sleeves over arms
        if t.get("coat_sleeves", True):
            def csleeve(face, x, y, w, h):
                if face == "bottom":
                    return None
                if face == "top":
                    return oc
                lim = t.get("coat_sleeve_len", 11)
                if y < lim:
                    return oc if y < lim - 1 else hexc(t.get("coat_cuff", t["over_color"]))
                return None
            for arm in ("rarm", "larm"):
                p.paint(arm, csleeve, overlay=True)
        if t.get("coat_tail"):
            for leg in ("rleg", "lleg"):
                p.paint(leg, lambda f, x, y, w, h: (oc if y < t["coat_tail"] else None)
                        if f in ("left", "right", "back", "front") and not (f == "front" and (
                            (leg == "rleg" and x == w - 1) or (leg == "lleg" and x == 0))) else None,
                        overlay=True)
    elif over == "overalls" and oc:
        def bib(face, x, y, w, h):
            if face == "front":
                if y >= 5:
                    return oc
                if x in (1, 6):
                    return shade(oc, 0.9)
                if y == 4 and 2 <= x <= 5:
                    return oc
            if face == "back" and x in (1, 6):
                return shade(oc, 0.85)
            if face in ("left", "right") and y >= 6:
                return oc
            if face == "back" and y >= 6:
                return oc
            return None
        p.paint("body", bib, overlay=True)
        p.put("body", "front", 1, 4, hexc("d8c060"), overlay=True)
        p.put("body", "front", 6, 4, hexc("d8c060"), overlay=True)
    elif over == "robe" and oc:
        def robe(face, x, y, w, h):
            if face == "bottom":
                return None
            if face == "front" and t.get("robe_open") and x in (3, 4) and y < 6:
                return None
            return oc if (x + y) % 7 else shade(oc, 0.88)
        p.paint("body", robe, overlay=True)
        for arm in ("rarm", "larm"):
            p.paint(arm, lambda f, x, y, w, h: None if f == "bottom" else (oc if y < 11 else shade(oc, 0.8)),
                    overlay=True)
        for leg in ("rleg", "lleg"):
            p.paint(leg, lambda f, x, y, w, h: None if f in ("bottom", "top") else (
                oc if y < 10 else shade(oc, 0.75)), overlay=True)

    # details
    if t.get("suspenders"):
        sc = hexc(t["suspenders"])
        for y in range(0, 8):
            p.put("body", "front", 1, y, sc)
            p.put("body", "front", 6, y, sc)
            p.put("body", "back", 2, y, sc)
            p.put("body", "back", 5, y, sc)
    if t.get("tie"):
        tc = hexc(t["tie"])
        for y in range(0, 7):
            p.put("body", "front", 3, y, tc)
            p.put("body", "front", 4, y, tc if y < 6 else None)
        p.put("body", "front", 3, 0, shade(tc, 0.8))
        p.put("body", "front", 4, 0, shade(tc, 0.8))
    if t.get("bowtie"):
        bc = hexc(t["bowtie"])
        for x in (2, 3, 4, 5):
            p.put("body", "front", x, 0, bc if x in (2, 5) else shade(bc, 0.8), overlay=True)
    if t.get("scarf"):
        sc = hexc(t["scarf"])
        p.paint("body", lambda f, x, y, w, h: (sc if y < 2 else None) if f in ("front", "back", "left", "right") else
                (sc if f == "top" else None), overlay=True)
        for y in range(2, 6):
            p.put("body", "front", 5, y, shade(sc, 0.9), overlay=True)
    if t.get("buttons"):
        bc = hexc(t["buttons"])
        for y in (2, 5, 8):
            p.put("body", "front", 3 if over != "coat" else 2, y, bc, overlay=True)
            if over == "coat":
                p.put("body", "front", 5, y, bc, overlay=True)
    if t.get("belt"):
        bl = hexc(t["belt"])
        row = t.get("belt_row", 8)
        p.paint("body", lambda f, x, y, w, h: bl if y == row and f != "top" and f != "bottom" else None,
                overlay=t.get("belt_overlay", False))
        buckle = hexc(t.get("buckle", "d8c060"))
        p.put("body", "front", 3, row, buckle, overlay=t.get("belt_overlay", False))
        p.put("body", "front", 4, row, buckle, overlay=t.get("belt_overlay", False))
    if t.get("sash"):
        sh = hexc(t["sash"])
        for i in range(8):
            y = i + 1
            p.put("body", "front", 7 - i, min(y, 11), sh, overlay=True)
    if t.get("strap"):  # diagonal bag strap
        st = hexc(t["strap"])
        for i in range(10):
            p.put("body", "front", i * 8 // 10, i + 1, st, overlay=True)
    if t.get("badge"):
        p.put("body", "front", 5, 2, hexc(t["badge"]), overlay=True)
    if t.get("epaulettes"):
        ep = hexc(t["epaulettes"])
        p.paint("rarm", lambda f, x, y, w, h: ep if (f == "top" or (y == 0 and f != "bottom")) else None, overlay=True)
        p.paint("larm", lambda f, x, y, w, h: ep if (f == "top" or (y == 0 and f != "bottom")) else None, overlay=True)
    if t.get("crystals"):
        cr = hexc(t["crystals"])
        crl = shade(cr, 1.3)
        for arm in ("rarm", "larm"):
            p.paint(arm, lambda f, x, y, w, h: (crl if (x + y) % 2 else cr) if (f == "top" or (y < 2 and f in ("front", "back"))) and (x + y) % 3 != 1 else None,
                    overlay=True)
    if t.get("necklace"):
        nc = hexc(t["necklace"])
        for (x, y) in ((1, 0), (2, 1), (3, 2), (4, 2), (5, 1), (6, 0)):
            p.put("body", "front", x, y, nc, overlay=True)
        p.put("body", "front", 3, 3, hexc(t.get("pendant", "e8e0c8")), overlay=True)
    if t.get("stains"):
        stc = hexc(t["stains"])
        for (x, y) in t.get("stain_px", ((2, 6), (5, 9), (6, 4))):
            p.put("body", "front", x, y, stc, overlay=True)
    if t.get("bracers"):
        br = hexc(t["bracers"])
        for arm in ("rarm", "larm"):
            p.paint(arm, lambda f, x, y, w, h: (br if 7 <= y <= 9 else None) if f not in ("top", "bottom") else None,
                    overlay=True)


def layer_legs(p, s):
    l = s["legs"]
    pants = hexc(l["pants"])
    boots = hexc(l["boots"]) if l.get("boots") else None
    boot_h = l.get("boot_h", 3)
    patch = hexc(l["patch"]) if l.get("patch") else None

    def leg(face, x, y, w, h):
        if face == "bottom":
            return shade(boots, 0.7) if boots else shade(pants, 0.7)
        if face == "top":
            return pants
        if boots and y >= h - boot_h:
            return boots if y < h - 1 else shade(boots, 0.75)
        if patch and face == "front" and y in (6, 7) and x in (1, 2):
            return patch
        if l.get("stripe") and face in ("left", "right") and x == 1:
            return hexc(l["stripe"])
        return pants

    for part in ("rleg", "lleg"):
        p.paint(part, leg)
    if l.get("boot_cuff") and boots:
        bc = hexc(l["boot_cuff"])
        for part in ("rleg", "lleg"):
            p.paint(part, lambda f, x, y, w, h: bc if y == 12 - boot_h and f not in ("top", "bottom") else None,
                    overlay=True)
    if l.get("dress"):
        dc = hexc(l["dress"])
        for part in ("rleg", "lleg"):
            p.paint(part, lambda f, x, y, w, h: None if f in ("top", "bottom") else (dc if y < l.get("dress_len", 7) else None),
                    overlay=True)


def paint_npc(npc_id, spec):
    p = Painter(npc_id, slim=spec.get("slim", False))
    tone = SKIN[spec["skin"]]
    layer_skin(p, tone)
    layer_torso(p, spec)
    layer_legs(p, spec)
    layer_hair(p, spec)
    layer_face(p, spec)
    layer_hat(p, spec)
    layer_accessories_head(p, spec)
    layer_dust(p, spec)
    return p.im


# ---------------------------------------------------------------------------
# Cast — the placed Aetherion NPCs (+ generic presets for the /npc editor)
# ---------------------------------------------------------------------------
CAST = {
    # Harbour spine
    "egon": dict(skin="warm", eyes="grey", hair="8a8a88", hair_style="short", rosy=True, wrinkles=True,
                 beard="full", beard_color="9a9894", mouth="flat",
                 hat=dict(kind="flatcap", color="2f5a60", rows=2),
                 torso=dict(shirt="e8e0cc", sleeve="e8e0cc", sleeve_len=6, over="apron", over_color="7a4e2c",
                            apron_top=3, apron_pocket=True, cuff="cfc6b0", belt="3a2616", belt_row=7,
                            belt_overlay=True),
                 legs=dict(pants="3d4650", boots="4a3020", boot_h=3)),
    "lumberjack": dict(skin="light", eyes="green", hair="6b3e1f", hair_style="short", beard="full",
                       beard_color="6b3e1f", mouth="grin",
                       hat=dict(kind="beanie", color="4f6b34", rows=2),
                       torso=dict(shirt="a8322a", pattern="check", pattern_color="1e1a18", sleeve="a8322a",
                                  sleeve_len=8, suspenders="4a3020", gloves="8a6a44"),
                       legs=dict(pants="4b5a6e", boots="5a3a22", boot_h=4, boot_cuff="7a5a3a", patch="3f4c5c")),
    "quartermaster": dict(skin="pale", eyes="blue", hair="b8b8b4", hair_style="crop", beard="moustache",
                          beard_color="c8c8c4", face_acc="glasses", glasses_color="3a3228",
                          torso=dict(shirt="e8e8e0", over="coat", over_color="263e66", lapel=True, buttons="d8b040",
                                     collar="f2f2f2", tie="7a2830", coat_cuff="d8b040"),
                          legs=dict(pants="2a2e38", boots="1f1a16", boot_h=2)),
    "craftsman": dict(skin="tan", eyes="dark", hair="2a221c", hair_style="bald", beard="stubble",
                      beard_color="2a221c", soot=True, mouth="smirk",
                      torso=dict(shirt="6e6e70", sleeve="6e6e70", sleeve_len=4, over="apron", over_color="3a2c24",
                                 apron_top=2, bracers="5a4030", stains="1e1c1a"),
                      legs=dict(pants="3a3632", boots="2a1e16", boot_h=3)),
    "foreman": dict(skin="warm", eyes="brown", hair="3a2a20", hair_style="short", beard="moustache",
                    beard_color="4a3424", soot=True, pipe=True, frown=True,
                    hat=dict(kind="hardhat", color="e8b82a", rows=3, lamp=True),
                    torso=dict(shirt="6a6a6a", sleeve="6a6a6a", sleeve_len=6, over="vest", over_color="e0762a",
                               gloves="7a5a3a", belt="2a2016", belt_row=9, stains="3a3430"),
                    legs=dict(pants="4a4a52", boots="3a2a1c", boot_h=4, patch="5a5a62")),
    "booster_tutor": dict(skin="light", eyes="amber", hair="c86a2a", hair_style="messy", freckles=True,
                          mouth="grin",
                          hat=dict(kind="visor", color="3a3028", band="3a3028", rows=2, goggles="7ad0e0"),
                          torso=dict(shirt="d88a30", sleeve="d88a30", sleeve_len=7, over="apron",
                                     over_color="5a4032", apron_top=4, stains="2a2622", gloves="4a3a2e"),
                          legs=dict(pants="3e3a36", boots="4a2e1e", boot_h=3)),
    "ledger": dict(slim=True, skin="pale", eyes="violet", hair="2c1e2a", hair_style="bun", fringe=1,
                   face_acc="glasses", glasses_color="7a5a2a", pencil_ear=True, mouth="flat", brow="231820",
                   torso=dict(shirt="f2f0ea", over="coat", over_color="5c2a40", lapel=True, collar="ffffff",
                              coat_cuff="f2f0ea", buttons="d8c080", badge="d8c080"),
                   legs=dict(pants="2a2228", boots="1e1618", boot_h=2, dress="3a2230", dress_len=6)),
    "farmer": dict(skin="tan", eyes="blue", hair="c8a060", hair_style="short", beard="stubble",
                   beard_color="a88040", rosy=True, straw=True,
                   hat=dict(kind="wide", color="e0c070", band="8a3a2a", rows=2),
                   torso=dict(shirt="c05a3a", pattern="check", pattern_color="e8d8b0", sleeve="c05a3a",
                              sleeve_len=6, over="overalls", over_color="3e5f8a", gloves="a8844e"),
                   legs=dict(pants="3e5f8a", boots="5a3a22", boot_h=3, patch="5a7aa0")),
    "lark": dict(skin="light", eyes="green", hair="d8b070", hair_style="messy", freckles=True, mouth="grin",
                 hat=dict(kind="none", color="000000") if False else None,
                 torso=dict(shirt="e8e0c8", sleeve="e8e0c8", sleeve_len=5, over="vest", over_color="3f7f7a",
                            strap="6a4a2a", buttons="d8c060"),
                 legs=dict(pants="8a7a5a", boots="5a4030", boot_h=4, boot_cuff="7a5a40")),
    "fisher": dict(skin="warm", eyes="blue", hair="d8d8d0", hair_style="short", beard="full",
                   beard_color="e0e0d8", rosy=True, wrinkles=True,
                   hat=dict(kind="sou", color="f0c020", rows=2),
                   torso=dict(shirt="f0c020", sleeve="f0c020", buttons="2a2a2a",
                              pattern=None, belt="7a6a20", belt_row=8),
                   legs=dict(pants="f0c020", boots="2e3e4a", boot_h=6)),
    "fishmonger": dict(skin="brown", eyes="dark", hair="1e1612", hair_style="crop", beard="goatee",
                       beard_color="1e1612", mouth="grin",
                       hat=dict(kind="bandana", color="c8322a", rows=2, dot="f2f2f2"),
                       torso=dict(shirt="f2f2f2", sleeve="f2f2f2", sleeve_len=4, over="apron", over_color="2a5a8a",
                                  apron_top=3, gloves="e0e0e8", stains="8ab0b8"),
                       legs=dict(pants="2a3040", boots="1e2a32", boot_h=5)),
    "vex": dict(skin="warm", eyes="grey", hair="1c1a18", hair_style="crop", scar=True, frown=True,
                eyes_style="narrow", mouth="flat",
                hat=dict(kind="officer", color="7a1e22", band="1c1a18", rows=2, badge="e8c040"),
                torso=dict(shirt="7a1e22", over="coat", over_color="8a2226", buttons="e8c040", belt="1c1a18",
                           belt_row=8, belt_overlay=True, epaulettes="e8c040", coat_cuff="e8c040", gloves="1c1a18"),
                legs=dict(pants="1e1e24", boots="121214", boot_h=5, stripe="8a2226")),
    # Cinder (ash_scout), the scout who ties the grappling hook at her camp in the Borderlands
    "ash_scout": dict(slim=True, skin="light", eyes="amber", hair="8a3a24", hair_style="braid", fringe=1, freckles=True,
                      mouth="smirk", brow="2a2420",
                      hat=dict(kind="bandana", color="6a2a22", rows=2, dot="d8cfc2"),
                      torso=dict(shirt="5a504a", sleeve="5a504a", sleeve_len=9, over="vest", over_color="2e2622",
                                 strap="8a3a22", belt="1e1814", belt_row=8, belt_overlay=True, bracers="3a2c24",
                                 gloves="1e1814", stains="3a3430"),
                      legs=dict(pants="3a3430", boots="241a14", boot_h=5, boot_cuff="6a4a34", patch="4a423c")),
    "rite_keeper": dict(skin="pale", eyes="amber", hair="e8e8e8", hair_style="long", mouth="flat",
                        hat=dict(kind="hood", color="4a1a1e", rows=2),
                        torso=dict(shirt="2a1a1c", over="robe", over_color="5a1e24", necklace="d8d0b8",
                                   pendant="c83a3a", belt="8a7050", belt_row=7, belt_overlay=True),
                        legs=dict(pants="2a1a1c", boots="1a1214", boot_h=2)),
    "arena_proctor": dict(skin="pale", eyes="grey", hair="2a2622", hair_style="short", fringe=1,
                          beard="thin_moustache", beard_color="2a2622", eyes_style="narrow",
                          torso=dict(shirt="f0ece2", over="vest", over_color="5a5e66", bowtie="8a2a2a",
                                     buttons="d8c080", sleeve="f0ece2"),
                          legs=dict(pants="3a3e46", boots="1a1816", boot_h=2, stripe="2a2e36")),
    "farm_isle_guide": dict(skin="light", eyes="brown", hair="7a4a24", hair_style="braid", freckles=True,
                            straw=True, mouth="smirk",
                            hat=dict(kind="flatcap", color="6a4a2a", rows=2),
                            torso=dict(shirt="e8dcc0", sleeve="e8dcc0", sleeve_len=5, over="overalls",
                                       over_color="4f6f3a", gloves="8a6a44"),
                            legs=dict(pants="4f6f3a", boots="4a3020", boot_h=3)),
    "surveyor": dict(skin="tan", eyes="blue", hair="8a6a44", hair_style="short", beard="stubble",
                     beard_color="6a4a2a", face_acc="monocle", lens="c0e8ff",
                     hat=dict(kind="wide", color="c8b080", band="6a4a2a", rows=2),
                     torso=dict(shirt="c8b890", sleeve="c8b890", sleeve_len=6, strap="5a3a22", buttons="6a5030",
                                belt="5a3a22", belt_row=8),
                     legs=dict(pants="8a7a58", boots="5a3a22", boot_h=5, boot_cuff="7a5a3a")),
    "vince": dict(skin="warm", eyes="dark", hair="121010", hair_style="short", fringe=1, beard="thin_moustache",
                  beard_color="121010", mouth="gold", earring="f2c230",
                  hat=dict(kind="fedora", color="1a1618", band="a8242a", rows=2),
                  torso=dict(shirt="f2eee6", over="coat", over_color="221c24", pattern=None, lapel=True,
                             tie="a8242a", coat_cuff="221c24"),
                  legs=dict(pants="221c24", boots="0e0c0c", boot_h=2)),
    "bar_whisper": dict(skin="deep", eyes="glow", hair="e8f0f0", hair_style="long", beard="goatee",
                        beard_color="e8f0f0",
                        torso=dict(shirt="1e3a52", over="robe", over_color="2a5a7a", sash="6ae070",
                                   necklace="6ae070", pendant="a8ffb8", robe_open=True),
                        legs=dict(pants="1e3a52", boots="16202a", boot_h=2)),
    "eldervale_welcome": dict(skin="light", eyes="green", hair="9a4a2a", hair_style="braid", rosy=True,
                              mouth="smirk",
                              torso=dict(shirt="d8d0c0", over="coat", over_color="2e6a70", scarf="c8b890",
                                         coat_cuff="e8e0d0", belt="4a3020", belt_row=8, belt_overlay=True),
                              legs=dict(pants="4a4640", boots="5a3a22", boot_h=4, boot_cuff="e8e0d0")),
    "eldervale_upgrade": dict(skin="deep", eyes="amber", hair="1a1210", hair_style="bald", beard="full",
                              beard_color="1a1210", soot=True, frown=True,
                              hat=dict(kind="visor", color="3a2e24", band="3a2e24", rows=2, goggles="f0a030"),
                              torso=dict(shirt="5a5452", sleeve="5a5452", sleeve_len=2, over="apron",
                                         over_color="4a3020", apron_top=2, gloves="2a1e16", bracers="6a4a30"),
                              legs=dict(pants="36302c", boots="1e1612", boot_h=4)),
    "merchant": dict(skin="brown", eyes="amber", hair="1c1410", hair_style="short", beard="full",
                     beard_color="1c1410", earring="f2c230", mouth="grin",
                     hat=dict(kind="turban", color="1f7a4a", rows=3, gem="e8c040"),
                     torso=dict(shirt="e8dcc0", over="vest", over_color="5a2a6a", sash="e8c040",
                                buttons="e8c040", sleeve="e8dcc0"),
                     legs=dict(pants="3a2a4a", boots="6a4020", boot_h=3, boot_cuff="e8c040")),
    "isle_clerk": dict(skin="light", eyes="brown", hair="5a3a22", hair_style="short", fringe=1,
                       face_acc="glasses", glasses_color="2a2a2a", mouth="flat",
                       hat=dict(kind="visor", color="3a8a4a", band="2a2a2a", rows=2),
                       torso=dict(shirt="e8ecf0", sleeve="e8ecf0", tie="2e5a3a", cuff="9a2a2a",
                                  sleeve_len=12, belt="2a2016", belt_row=9),
                       legs=dict(pants="3a3e4a", boots="1e1a16", boot_h=2)),
    # Corin, the isle hand of every private island (AetherionGuilds IslandGuide): a cheerful handyman in a straw
    # hat, sleeves rolled up, an ochre work vest, the island's teal as hat band and neckerchief, a pencil behind the ear.
    "isle_hand": dict(skin="light", eyes="blue", hair="c0622a", hair_style="messy", freckles=True, rosy=True,
                      mouth="grin", pencil_ear=True,
                      hat=dict(kind="wide", color="e2c668", band="2f8f8a", rows=2),
                      torso=dict(shirt="efe6cf", sleeve="efe6cf", sleeve_len=5, over="vest", over_color="c98a2c",
                                 scarf="2f8f8a", gloves="8a6a44", belt="5a3a22", belt_row=9, belt_overlay=True),
                      legs=dict(pants="6a5440", boots="3a2a1c", boot_h=4, boot_cuff="7a5a3a", patch="7a6450")),
    "forage_pad_guide": dict(skin="light", eyes="green", hair="8a5a2a", hair_style="messy", freckles=True,
                             mouth="grin",
                             hat=dict(kind="hood", color="4f7a3a", rows=2),
                             torso=dict(shirt="6a8a4a", over="coat", over_color="4f7a3a", coat_sleeves=True,
                                        belt="5a3a22", belt_row=8, belt_overlay=True, strap="7a5a3a"),
                             legs=dict(pants="5a4630", boots="3a2a1c", boot_h=4)),
    "liquidator": dict(skin="pale", eyes="violet", hair="eceaf2", hair_style="short", fringe=1,
                       face_acc="monocle", glasses_color="c8a0e8", lens="b070f0", mouth="smirk",
                       torso=dict(shirt="1a1420", over="coat", over_color="46245e", lapel=True, buttons="c8a0e8",
                                  crystals="9a5ae0", gloves="1a1420", coat_cuff="c8a0e8", coat_tail=4),
                       legs=dict(pants="2a1a36", boots="140e1a", boot_h=3)),
    # Hollis Frost (2026-12-17, was the Canopy Clerk): takes the samples at the Frostpine Lodge on the Foraging Isle;
    # a frost-grey knit cap, grey stubble, a spruce-green coat with pale fur cuffs, a pencil for the tally.
    "canopy_clerk": dict(skin="light", eyes="blue", hair="9a9894", hair_style="short", beard="stubble",
                         pencil_ear=True, mouth="flat",
                         hat=dict(kind="beanie", color="aab4bc", rows=2),
                         torso=dict(shirt="c8c0b0", sleeve="2e4a3e", over="coat", over_color="2e4a3e",
                                    coat_cuff="e8e4dc", coat_tail=4, strap="5a4028"),
                         legs=dict(pants="3a3a40", boots="2a2420", boot_h=4)),
    "root_cellar": dict(skin="warm", eyes="brown", hair="8a5030", hair_style="bun", rosy=True, mouth="grin",
                        hat=dict(kind="headscarf", color="e0b030", rows=2),
                        torso=dict(shirt="a86a4a", sleeve="a86a4a", sleeve_len=5, over="apron",
                                   over_color="f0ece0", apron_top=3, stains="e8e2d0", apron_pocket=True),
                        legs=dict(pants="6a4a3a", boots="4a3020", boot_h=2, dress="7a5a44", dress_len=8)),

    # The island's everyday people (mainisle life.py ambient cast, LifeCast): stall keepers, Gullrest's fishers,
    # the porters and the court watch. Working clothes for each trade, nobody in finery.
    "life_fishwife": dict(slim=True, skin="warm", eyes="green", hair="9a3a1e", hair_style="bun", rosy=True,
                          freckles=True, mouth="grin",
                          hat=dict(kind="headscarf", color="3a6a8a", rows=2),
                          torso=dict(shirt="d8d0c0", sleeve="d8d0c0", sleeve_len=5, over="apron",
                                     over_color="7a9aa0", apron_top=2, stains="5a7a80", apron_pocket=True),
                          legs=dict(pants="3a4a5a", boots="2a3a2a", boot_h=5, dress="4a5a6a", dress_len=7)),
    "life_grocer": dict(skin="tan", eyes="brown", hair="3a2a1a", hair_style="short", beard="moustache",
                        beard_color="3a2a1a", rosy=True, mouth="grin",
                        hat=dict(kind="flatcap", color="6a7a3a", rows=2),
                        torso=dict(shirt="e8e0c8", sleeve="e8e0c8", sleeve_len=5, over="apron",
                                   over_color="4f7a3a", apron_top=3, apron_pocket=True),
                        legs=dict(pants="5a4a3a", boots="3a2a1c", boot_h=3)),
    "life_baker": dict(slim=True, skin="light", eyes="blue", hair="c89a5a", hair_style="bun", rosy=True,
                       mouth="grin",
                       hat=dict(kind="headscarf", color="f2eee6", rows=2),
                       torso=dict(shirt="e8c8a0", sleeve="e8c8a0", sleeve_len=4, over="apron", over_color="f4f0e8",
                                  apron_top=3, stains="ddd6c6", apron_pocket=True),
                       legs=dict(pants="6a5a4a", boots="4a3020", boot_h=2, dress="8a6a4a", dress_len=8)),
    "life_clothier": dict(slim=True, skin="pale", eyes="violet", hair="2a1a22", hair_style="ponytail", fringe=1,
                          mouth="smirk",
                          torso=dict(shirt="efe6f0", sleeve="efe6f0", over="vest", over_color="3a2a4a",
                                     buttons="c8a0e8", scarf="a84a6a", belt="2a1e1a", belt_row=9),
                          legs=dict(pants="2e2a3a", boots="1a1416", boot_h=2, dress="4a3a5a", dress_len=8)),
    "life_spicer": dict(skin="brown", eyes="amber", hair="1a120e", hair_style="short", beard="goatee",
                        beard_color="1a120e", mouth="grin", earring="e8c040",
                        hat=dict(kind="beanie", color="c8642a", rows=2),
                        torso=dict(shirt="e8dcc0", sleeve="e8dcc0", sleeve_len=6, over="vest",
                                   over_color="8a3a1e", sash="e8a030", buttons="e8c040"),
                        legs=dict(pants="4a3a2a", boots="5a3a22", boot_h=3)),
    "life_potter": dict(skin="warm", eyes="grey", hair="8a8478", hair_style="messy", beard="stubble",
                        beard_color="6a645a", wrinkles=True, mouth="flat",
                        torso=dict(shirt="b8a890", sleeve="b8a890", sleeve_len=4, over="apron",
                                   over_color="a8643a", apron_top=2, stains="8a5030", gloves="a8643a"),
                        legs=dict(pants="5a4a3a", boots="4a3020", boot_h=3, patch="a8643a")),
    "life_herbalist": dict(slim=True, skin="light", eyes="green", hair="6a4a2a", hair_style="braid", freckles=True,
                           mouth="smirk",
                           hat=dict(kind="wide", color="6a8a4a", band="c8b070", rows=2),
                           torso=dict(shirt="d8dcc0", sleeve="d8dcc0", sleeve_len=6, over="apron",
                                      over_color="4a6a3a", apron_top=2, apron_pocket=True, strap="6a4a2a"),
                           legs=dict(pants="4a5a3a", boots="4a3020", boot_h=4, dress="5a6a4a", dress_len=6)),
    "life_chandler": dict(skin="pale", eyes="blue", hair="e8e4dc", hair_style="short", beard="full",
                          beard_color="ecebe4", face_acc="glasses", glasses_color="8a6a30", wrinkles=True,
                          rosy=True, mouth="flat",
                          hat=dict(kind="cap", color="5a3a22", rows=2),
                          torso=dict(shirt="e8e0c8", over="coat", over_color="5a3a22", buttons="d8b060",
                                     coat_cuff="e8e0c8", stains="f0e8c0"),
                          legs=dict(pants="3a2e24", boots="2a1e16", boot_h=2)),
    "life_netmender": dict(skin="tan", eyes="grey", hair="d8d4cc", hair_style="short", beard="full",
                           beard_color="e0dcd4", wrinkles=True, mouth="flat",
                           hat=dict(kind="beanie", color="2a3a5a", rows=2),
                           torso=dict(shirt="e8e4dc", sleeve="e8e4dc", pattern="stripes", pattern_color="2a3a5a",
                                      stripe_sleeves=True, over="vest", over_color="5a4a3a"),
                           legs=dict(pants="3a3a46", boots="2a2a2a", boot_h=4, boot_cuff="6a6a6a")),
    "life_fisher": dict(skin="warm", eyes="blue", hair="6a4a2a", hair_style="messy", beard="stubble",
                        beard_color="5a3a22", rosy=True, mouth="grin",
                        hat=dict(kind="sou", color="e0a020", rows=2),
                        torso=dict(shirt="5a6a7a", sleeve="5a6a7a", over="overalls", over_color="e0a020",
                                   gloves="3a4a3a"),
                        legs=dict(pants="e0a020", boots="2a3a2a", boot_h=6)),
    "life_porter": dict(skin="brown", eyes="dark", hair="1a1410", hair_style="crop", beard="stubble",
                        beard_color="1a1410", mouth="grin",
                        hat=dict(kind="flatcap", color="4a4038", rows=2),
                        torso=dict(shirt="c8b898", sleeve="c8b898", sleeve_len=4, over="vest", over_color="6a5a44",
                                   gloves="8a6a44", strap="5a3a22", belt="3a2a1c", belt_row=9),
                        legs=dict(pants="4a4a52", boots="3a2a1c", boot_h=4, patch="6a6a72")),
    "life_docker": dict(slim=True, skin="light", eyes="green", hair="5a2a1a", hair_style="ponytail", freckles=True,
                        mouth="smirk",
                        hat=dict(kind="headscarf", color="8a2a2a", rows=2),
                        torso=dict(shirt="d8ccb0", sleeve="d8ccb0", sleeve_len=4, over="overalls",
                                   over_color="3a4a6a", gloves="8a6a44", strap="5a3a22"),
                        legs=dict(pants="3a4a6a", boots="3a2a1c", boot_h=4, patch="5a6a8a")),
    "life_gutter": dict(skin="deep", eyes="brown", hair="1a1410", hair_style="bald", beard="full",
                        beard_color="2a2018", mouth="grin",
                        torso=dict(shirt="8a9aa8", sleeve="8a9aa8", sleeve_len=4, over="apron",
                                   over_color="c8ccc8", apron_top=3, stains="9a4a3a", gloves="c8ccc8"),
                        legs=dict(pants="3a3a42", boots="2a3a2a", boot_h=6)),
    "life_carrier": dict(skin="tan", eyes="blue", hair="c8a060", hair_style="messy", freckles=True, rosy=True,
                         mouth="grin",
                         torso=dict(shirt="7aa8c8", sleeve="7aa8c8", sleeve_len=5, over="vest", over_color="4a6a8a",
                                    belt="5a3a22", belt_row=9, strap="6a4a2a"),
                         legs=dict(pants="5a5a4a", boots="4a3020", boot_h=3, boot_cuff="7aa8c8")),
    "life_smoker": dict(skin="light", eyes="amber", hair="3a2a22", hair_style="crop", beard="moustache",
                        beard_color="3a2a22", soot=True, mouth="flat",
                        hat=dict(kind="beanie", color="5a2a1a", rows=2),
                        torso=dict(shirt="7a6a5a", sleeve="7a6a5a", sleeve_len=5, over="apron",
                                   over_color="3a2a22", apron_top=2, stains="1a1410", gloves="2a1e16"),
                        legs=dict(pants="3a302a", boots="1e1612", boot_h=4)),
    "life_watch": dict(skin="light", eyes="brown", hair="6a4a2a", hair_style="short", beard="moustache",
                       beard_color="6a4a2a", frown=True, mouth="flat",
                       hat=dict(kind="officer", color="2a3a5a", band="c8a040", rows=2, badge="e0c050"),
                       torso=dict(shirt="e8e4dc", over="coat", over_color="2a3a5a", lapel=True, buttons="c8a040",
                                  coat_cuff="c8a040", belt="1e1a16", belt_row=8, belt_overlay=True),
                       legs=dict(pants="2a3040", boots="14100e", boot_h=4)),

    # Idea NPCs (not placed — /questnpc extras hands out anchors)
    "town_crier": dict(skin="warm", eyes="blue", hair="c8c8c0", hair_style="short", beard="moustache",
                       beard_color="d0d0c8", rosy=True, mouth="grin",
                       hat=dict(kind="tophat", color="2a2440", band="c8a040", rows=3, feather="c83a3a"),
                       torso=dict(shirt="f0ece2", over="coat", over_color="7a2430", lapel=True, buttons="e8c040",
                                  coat_cuff="e8c040", sash="e8c040", coat_tail=5),
                       legs=dict(pants="2a2440", boots="1a1414", boot_h=4, boot_cuff="c8a040")),
    "street_sweeper": dict(skin="tan", eyes="green", hair="5a4030", hair_style="messy", beard="stubble",
                           beard_color="4a3424", mouth="smirk",
                           hat=dict(kind="flatcap", color="4a4a52", rows=2),
                           torso=dict(shirt="7a8a6a", sleeve="7a8a6a", sleeve_len=7, over="apron",
                                      over_color="8a7a5a", apron_top=5, gloves="6a5a44", stains="a89a78",
                                      scarf="c86a2a"),
                           legs=dict(pants="4a4a52", boots="3a2a1c", boot_h=3, patch="5a5a62")),
    "lamp_lighter": dict(skin="light", eyes="amber", hair="2a2a30", hair_style="ponytail", mouth="flat",
                         eyes_style="narrow",
                         hat=dict(kind="cap", color="1e2a3a", rows=2),
                         torso=dict(shirt="d8c890", sleeve="d8c890", over="coat", over_color="1e2a3a",
                                    buttons="f0c040", coat_cuff="f0c040", belt="3a2a1a", belt_row=8,
                                    belt_overlay=True, strap="6a4a2a"),
                         legs=dict(pants="2a2a30", boots="1e1a16", boot_h=4)),

    # Origin island cast (SAITAMA pass) — placed by isle.IsleCast
    "harbourmaster": dict(skin="warm", eyes="grey", hair="9a9a96", hair_style="short", beard="thin_moustache",
                          beard_color="b0b0aa", pipe=True, wrinkles=True, mouth="flat",
                          hat=dict(kind="officer", color="1e2a4a", band="c8a040", rows=2, badge="e0c050"),
                          torso=dict(shirt="e8e4d8", over="coat", over_color="1e2a4a", lapel=True, buttons="e0c050",
                                     coat_cuff="c8a040", epaulettes="e0c050", belt="2a1e14", belt_row=8, belt_overlay=True),
                          legs=dict(pants="1a2238", boots="141210", boot_h=4)),
    "crane_hand": dict(skin="tan", eyes="brown", hair="3a2a1e", hair_style="short", beard="stubble",
                       beard_color="3a2a1e", mouth="grin",
                       hat=dict(kind="flatcap", color="5a5a62", rows=2),
                       torso=dict(shirt="b84a2a", sleeve="b84a2a", sleeve_len=4, over="overalls", over_color="3e5a7a",
                                  gloves="7a5a3a", stains="2e3e52"),
                       legs=dict(pants="3e5a7a", boots="3a2a1c", boot_h=3)),
    "lighthouse_keeper": dict(slim=True, skin="light", eyes="blue", hair="d8d8d0", hair_style="braid", face_acc="glasses",
                              glasses_color="b08a3a", wrinkles=True, rosy=True,
                              hat=dict(kind="sou", color="e8c030", rows=2),
                              torso=dict(shirt="2a3a5a", sleeve="e8c030", over="coat", over_color="e8c030", buttons="2a2a2a",
                                         coat_cuff="c8a020"),
                              legs=dict(pants="2a3a5a", boots="1e1a16", boot_h=4)),
    "shanty_busker": dict(skin="warm", eyes="green", hair="b0582a", hair_style="messy", beard="full", beard_color="b0582a",
                          mouth="grin", rosy=True, earring="e0c050",
                          hat=dict(kind="beanie", color="b82a2a", rows=2),
                          torso=dict(shirt="f2f2f2", pattern="stripes", pattern_color="1e3a6a", sleeve="f2f2f2",
                                     stripe_sleeves=True, sleeve_len=8, scarf="c83a3a", over="vest", over_color="5a3a22"),
                          legs=dict(pants="2a3a5a", boots="3a2a1c", boot_h=3)),
    "beekeeper": dict(slim=True, skin="light", eyes="amber", hair="a87a40", hair_style="bun", rosy=True, freckles=True,
                      mouth="grin",
                      hat=dict(kind="wide", color="e8d890", band="c8a040", rows=2),
                      torso=dict(shirt="f0e8c8", sleeve="f0e8c8", sleeve_len=6, over="apron", over_color="e8c060", apron_top=4,
                                 stains="c89a30", apron_pocket=True, gloves="e8e0c8"),
                      legs=dict(pants="8a6a3a", boots="5a3a20", boot_h=3, dress="b08a4a", dress_len=8)),
    "painter": dict(slim=True, skin="pale", eyes="violet", hair="2a1e2a", hair_style="short", fringe=2, freckles=True,
                    hat=dict(kind="flatcap", color="6a2a5a", rows=2),
                    torso=dict(shirt="2a2a3a", sleeve="2a2a3a", sleeve_len=7, over="apron", over_color="e8e2d6", apron_top=3,
                               stains="c83a3a", scarf="e0b030"),
                    legs=dict(pants="3a3a4a", boots="2a2220", boot_h=2)),
    "hermit": dict(skin="tan", eyes="green", hair="d0d0c8", hair_style="messy", beard="full", beard_color="d0d0c8",
                   wrinkles=True,
                   hat=dict(kind="hood", color="4a6a3a", rows=2),
                   torso=dict(shirt="5a4a32", over="robe", over_color="4a5a32", belt="3a2a1a", belt_row=8, belt_overlay=True,
                              necklace="8a6a3a", pendant="5aa04a"),
                   legs=dict(pants="3a3a2a", boots="2a2016", boot_h=2)),
    "bookie": dict(skin="light", eyes="dark", hair="1a1a1a", hair_style="short", beard="thin_moustache", beard_color="1a1a1a",
                   mouth="gold", eyes_style="narrow",
                   hat=dict(kind="fedora", color="3a2e24", band="1a1410", rows=3),
                   torso=dict(shirt="e8e4d8", over="vest", over_color="2a2a32", pattern="pinstripe", pattern_color="8a8a92",
                              tie="b82a2a", buttons="c8a040"),
                   legs=dict(pants="2a2a32", boots="141210", boot_h=2, stripe="4a4a52")),
    "mushroom_forager": dict(skin="brown", eyes="amber", hair="2a1e14", hair_style="messy", mouth="smirk",
                             hat=dict(kind="bandana", color="c82a2a", rows=2, dot="f2f2f2"),
                             torso=dict(shirt="5a7a3a", sleeve="5a7a3a", sleeve_len=7, over="vest", over_color="6a4a2a",
                                        strap="4a3420", belt="3a2a1a", belt_row=8),
                             legs=dict(pants="4a4a32", boots="3a2a1c", boot_h=4)),
    "lost_tourist": dict(skin="pale", eyes="blue", hair="c89a5a", hair_style="short", rosy=True, face_acc="glasses", mouth="grin",
                         hat=dict(kind="wide", color="d8c8a0", band="7a9ac8", rows=2),
                         torso=dict(shirt="f0c8c8", pattern="check", pattern_color="7a9ac8", sleeve="f0c8c8", sleeve_len=4,
                                    strap="6a4a2a"),
                         legs=dict(pants="d8c8a0", boots="8a6a4a", boot_h=1)),

    # Generic presets for moderator-made NPCs (/npc editor)
    "preset_worker": dict(skin="tan", eyes="brown", hair="3a2a1e", hair_style="short", beard="stubble",
                          beard_color="3a2a1e",
                          hat=dict(kind="cap", color="7a5a2a", rows=2),
                          torso=dict(shirt="8a6a4a", sleeve="8a6a4a", sleeve_len=6, suspenders="3a2a1e",
                                     gloves="6a4a2e"),
                          legs=dict(pants="4a4640", boots="3a2a1c", boot_h=3)),
    "preset_sailor": dict(skin="warm", eyes="blue", hair="2a1e14", hair_style="short", beard="full",
                          beard_color="2a1e14",
                          hat=dict(kind="beanie", color="1e3a5a", rows=2),
                          torso=dict(shirt="f2f2f2", pattern="stripes", pattern_color="1e3a6a", sleeve="f2f2f2",
                                     stripe_sleeves=True, sleeve_len=8),
                          legs=dict(pants="1e2a3e", boots="1a1a1e", boot_h=3)),
    "preset_farmer": dict(skin="light", eyes="brown", hair="a87a40", hair_style="messy", rosy=True,
                          hat=dict(kind="wide", color="d8b860", band="4a6a2a", rows=2),
                          torso=dict(shirt="6a8a4a", sleeve="6a8a4a", sleeve_len=5, over="overalls",
                                     over_color="6a4a2e"),
                          legs=dict(pants="6a4a2e", boots="4a3020", boot_h=3)),
    "preset_guard": dict(skin="brown", eyes="dark", hair="1a1410", hair_style="crop", frown=True,
                         hat=dict(kind="officer", color="2a3a5a", band="1a1a1e", rows=2, badge="c0c0c8"),
                         torso=dict(shirt="2a3a5a", over="coat", over_color="2e4266", buttons="c0c0c8",
                                    belt="1a1a1e", belt_row=8, belt_overlay=True, gloves="1a1a1e"),
                         legs=dict(pants="1e2230", boots="121214", boot_h=4)),
    "preset_scholar": dict(skin="pale", eyes="grey", hair="a0a0a0", hair_style="short", beard="goatee",
                           beard_color="a0a0a0", face_acc="glasses",
                           torso=dict(shirt="e8e4d8", over="coat", over_color="4a3a5a", lapel=True,
                                      coat_cuff="e8e4d8", buttons="c8b070"),
                           legs=dict(pants="3a3440", boots="1e1a1e", boot_h=2)),
    "preset_mystic": dict(slim=True, skin="deep", eyes="violet", hair="e8e0f0", hair_style="long",
                          hat=dict(kind="hood", color="2a1a3e", rows=2),
                          torso=dict(shirt="1e1428", over="robe", over_color="3a2456", necklace="c8a0e8",
                                     pendant="9a5ae0"),
                          legs=dict(pants="1e1428", boots="120c18", boot_h=2)),
    "preset_scout": dict(skin="tan", eyes="green", hair="5a3a1e", hair_style="messy",
                         hat=dict(kind="bandana", color="4a6a3a", rows=2, dot="6a8a4a"),
                         torso=dict(shirt="6a5a3a", sleeve="6a5a3a", sleeve_len=9, strap="3a2a1a",
                                    belt="3a2a1a", belt_row=8, bracers="4a3a2a"),
                         legs=dict(pants="4a4a3a", boots="3a2a1c", boot_h=5)),
    "preset_rogue": dict(skin="light", eyes="amber", hair="1a1a1a", hair_style="short", fringe=2,
                         face_acc="eyepatch", beard="stubble", beard_color="1a1a1a", mouth="smirk",
                         hat=dict(kind="hood", color="2a2a30", rows=2),
                         torso=dict(shirt="3a2a2a", over="vest", over_color="1e1e24", belt="5a3a22",
                                    belt_row=8, strap="5a3a22", sleeve="3a2a2a"),
                         legs=dict(pants="2a2a30", boots="1a1414", boot_h=5)),
    "preset_miner": dict(skin="warm", eyes="brown", hair="2a1e14", hair_style="short", beard="full",
                         beard_color="2a1e14", soot=True,
                         hat=dict(kind="hardhat", color="c89a2a", rows=3, lamp=True),
                         torso=dict(shirt="5a5a5e", sleeve="5a5a5e", sleeve_len=7, suspenders="3a2a1a",
                                    gloves="6a4a2e", stains="2a2624"),
                         legs=dict(pants="3e3e46", boots="2a2016", boot_h=4)),
    "preset_townsfolk": dict(slim=True, skin="light", eyes="blue", hair="c8903a", hair_style="ponytail",
                             rosy=True, mouth="grin",
                             torso=dict(shirt="7a9ac8", sleeve="7a9ac8", sleeve_len=5, over="apron",
                                        over_color="f2eee4", apron_top=5),
                             legs=dict(pants="4a4a6a", boots="4a3020", boot_h=2, dress="5a6a9a", dress_len=8)),

    # -----------------------------------------------------------------------
    # Villager replacements: every former villager body is a fancy NPC now.
    # These ids are written to their own module's skins/cast/ folder (see MODULE_OUT, --modules).
    # -----------------------------------------------------------------------

    # Economy desks (AetherionItems services, skins bundled in AetherionQuests)
    # The resource buyer: a stout tallyman with a sack strap, a pencil for the weights, a canvas apron.
    "trader": dict(skin="tan", eyes="brown", hair="5a3a22", hair_style="short", beard="moustache",
                   beard_color="4a3020", rosy=True, mouth="grin", pencil_ear=True,
                   hat=dict(kind="flatcap", color="6a5a3a", rows=2),
                   torso=dict(shirt="d8cfb8", sleeve="d8cfb8", sleeve_len=7, cuff="b8ae98", over="apron",
                              over_color="8a6a44", apron_top=4, apron_pocket=True, strap="5a3a22"),
                   legs=dict(pants="4a4038", boots="3a2a1c", boot_h=3)),
    # Gear Trader: starter tools and armour; steel bracers, leather vest, red beard, sleeves rolled.
    "gear_trader": dict(skin="light", eyes="blue", hair="b8582a", hair_style="crop", beard="full",
                        beard_color="a84a22", mouth="grin", rosy=True,
                        torso=dict(shirt="7a7e86", sleeve="7a7e86", sleeve_len=6, over="vest", over_color="5a4030",
                                   bracers="a8acb4", gloves="3a2a1e", belt="2a1e14", belt_row=9, buckle="c8ccd4"),
                        legs=dict(pants="3e3a36", boots="2a1e16", boot_h=4, boot_cuff="a8acb4")),
    # Silas Markup, the fence: battered top hat, loud mustard check, long brown coat, teal scarf, a goatee and a smirk.
    "fence": dict(skin="warm", eyes="amber", hair="1e1614", hair_style="short", fringe=2, beard="goatee",
                  beard_color="1e1614", eyes_style="narrow", mouth="smirk",
                  hat=dict(kind="tophat", color="3a3230", band="8a6a2a", rows=3),
                  torso=dict(shirt="e8dcc0", pattern="check", pattern_color="b08a3a", over="coat",
                             over_color="5a3a24", lapel=True, coat_tail=5, scarf="2a7a6a", buttons="d8b040",
                             coat_cuff="4a2e1c"),
                  legs=dict(pants="3a3230", boots="1e1614", boot_h=3, stripe="5a4a2a")),
    # Bazaar clerk: market stall stripes, an orange headscarf, a green stall vest with a coin-bag strap.
    "bazaar": dict(skin="brown", eyes="amber", hair="1a1410", hair_style="short", beard="goatee",
                   beard_color="1a1410", earring="c8ccd4", mouth="grin",
                   hat=dict(kind="bandana", color="e0902a", rows=2, dot="f2e0b0"),
                   torso=dict(shirt="e8dcc0", pattern="stripes", pattern_color="c84a2a", sleeve="e8dcc0",
                              sleeve_len=6, over="vest", over_color="2a5a4a", strap="6a4a2a", buttons="e0b040"),
                   legs=dict(pants="6a4a3a", boots="3a2a1c", boot_h=3)),
    # Auctioneer: white moustache, gold spectacles and bow tie, dark teal tailcoat.
    "auction_house": dict(skin="pale", eyes="grey", hair="e0e0dc", hair_style="short", beard="moustache",
                          beard_color="ecece8", face_acc="glasses", glasses_color="c8a040", rosy=True, mouth="grin",
                          torso=dict(shirt="f2f0ea", collar="ffffff", over="coat", over_color="1e3a3a", lapel=True,
                                     bowtie="d8b040", buttons="d8b040", coat_cuff="d8b040", coat_tail=5),
                          legs=dict(pants="222a2e", boots="141210", boot_h=2, stripe="3a4a4a")),

    # Origin island (AetherionHub OriginRole / OriginBay)
    # Orla Vane, cartographer: auburn braid, feathered brim, leather vest, map-case strap, tall boots.
    "origin_guide": dict(slim=True, skin="light", eyes="green", hair="b8502a", hair_style="braid", freckles=True,
                         mouth="smirk",
                         hat=dict(kind="wide", color="6a4a2a", band="c8a040", rows=2, feather="e0c050"),
                         torso=dict(shirt="e8e0c8", sleeve="e8e0c8", sleeve_len=8, over="vest", over_color="7a5a2a",
                                    scarf="d86a2a", strap="4a3020", belt="3a2616", belt_row=9, belt_overlay=True),
                         legs=dict(pants="5a5a4a", boots="4a3020", boot_h=5, boot_cuff="7a5a3a")),
    # Cobb Kettleby, Skyway Ledger: flying cap with goggles, leather flight jacket, white silk scarf.
    "origin_keeper": dict(skin="warm", eyes="blue", hair="8a5a30", hair_style="short", beard="moustache",
                          beard_color="9a6234", rosy=True, mouth="grin", pencil_ear=True,
                          hat=dict(kind="cap", color="3a6a8a", rows=2, goggles="a8d8f0"),
                          torso=dict(shirt="d8d0c0", over="coat", over_color="6a4a2e", scarf="eeeae0",
                                     buttons="d8b040", coat_cuff="4a3220", gloves="3a2a1c"),
                          legs=dict(pants="4a4a40", boots="2a2016", boot_h=4)),
    # Sister Aurel, Keeper of the Seven Bells: cream hood and robe, rope belt, golden bell pendant.
    "origin_bellkeeper": dict(slim=True, skin="pale", eyes="blue", hair="d8c890", hair_style="long", rosy=True,
                              mouth="flat",
                              hat=dict(kind="hood", color="f2eee4", rows=2),
                              torso=dict(shirt="d8d0c0", over="robe", over_color="ece6d6", belt="c8a040", belt_row=7,
                                         belt_overlay=True, necklace="c8a040", pendant="f0d050"),
                              legs=dict(pants="d8d0c0", boots="8a6a4a", boot_h=2)),
    # Fen Glowmoor, Glowcap Tender: blue mushroom-cap brim, glow-spattered apron, tall wading boots.
    "origin_tender": dict(skin="tan", eyes="green", hair="4a3a2a", hair_style="messy", beard="stubble",
                          beard_color="3a2a1e", mouth="grin",
                          hat=dict(kind="wide", color="3a6ab0", band="8ae0ff", rows=2),
                          torso=dict(shirt="4a6a5a", sleeve="4a6a5a", sleeve_len=8, over="apron", over_color="6a5a3a",
                                     apron_top=3, apron_pocket=True, stains="7ad8ff",
                                     stain_px=((2, 6), (5, 9), (6, 4), (3, 10)), gloves="5a4a30"),
                          legs=dict(pants="3a4a3a", boots="2a3a2a", boot_h=6)),
    # Stellan Voss, Summit Stargazer: midnight tailcoat and tall hat, starlight buttons, violet sash.
    "origin_stargazer": dict(skin="deep", eyes="violet", hair="e0e0e8", hair_style="long", beard="goatee",
                             beard_color="e8e8f0", face_acc="glasses", glasses_color="c8b070", mouth="flat",
                             hat=dict(kind="tophat", color="26285a", band="e8e0a0", rows=3),
                             torso=dict(shirt="1e1e3a", over="coat", over_color="26285a", lapel=True, coat_tail=6,
                                        sash="d8a0e8", buttons="e8e0a0", coat_cuff="e8e0a0"),
                             legs=dict(pants="1e1e3a", boots="141428", boot_h=3)),
    # Bay rower: fishing-skiff boatman in a yellow oilskin bib, denim sleeves rolled, red neckerchief.
    "bay_rower": dict(skin="brown", eyes="dark", hair="1e1612", hair_style="crop", beard="stubble",
                      beard_color="1e1612", mouth="smirk",
                      hat=dict(kind="cap", color="2a3a4a", rows=2),
                      torso=dict(shirt="4a6a8a", sleeve="4a6a8a", sleeve_len=5, over="overalls", over_color="e0a020",
                                 scarf="c83a3a"),
                      legs=dict(pants="e0a020", boots="2a3a3a", boot_h=6)),
    # Bay lighterman: poles the cargo punt; moss beanie, coat-brown work vest, heavy gloves.
    "bay_lighterman": dict(skin="light", eyes="grey", hair="6a4a2a", hair_style="short", beard="moustache",
                           beard_color="5a3a22", frown=True,
                           hat=dict(kind="beanie", color="5a6a5a", rows=2),
                           torso=dict(shirt="c8b8a0", sleeve="c8b8a0", sleeve_len=7, over="vest", over_color="966e3c",
                                      gloves="6a4a2e", belt="3a2a1c", belt_row=9, belt_overlay=True),
                           legs=dict(pants="4a463a", boots="342820", boot_h=4, patch="5a5648")),

    # Mining Eldervale (AetherionMining MineRole)
    # Old Wick, Lampwarden: white beard, brass spectacles, long lamp-black coat, amber scarf.
    "mine_wick": dict(skin="pale", eyes="grey", hair="e0e0d8", hair_style="messy", beard="full", beard_color="e8e8e0",
                      wrinkles=True, face_acc="glasses", glasses_color="8a6a3a", mouth="flat",
                      hat=dict(kind="wide", color="4a3a2a", band="e8b030", rows=2),
                      torso=dict(shirt="8a7a5a", over="coat", over_color="4a3e2a", coat_tail=4, scarf="e8b030",
                                 strap="2a1e14", coat_cuff="3a3020"),
                      legs=dict(pants="4a3e30", boots="2a2016", boot_h=4)),
    # Otto Brassbuckle, Contract Office: balding, round brass glasses, mustard waistcoat, the big brass buckle.
    "mine_otto": dict(skin="warm", eyes="brown", hair="5a4030", hair_style="bald", beard="moustache",
                      beard_color="5a4030", face_acc="glasses", glasses_color="c8a040", mouth="flat", rosy=True,
                      hat=dict(kind="visor", color="8a5a2a", band="5a3a1e", rows=2),
                      torso=dict(shirt="e8e4d8", sleeve="e8e4d8", collar="ffffff", tie="a8642a", over="vest",
                                 over_color="b8862a", buttons="f0d060", belt="2a1e14", belt_row=9, buckle="f0d060"),
                      legs=dict(pants="3a3a40", boots="1e1a16", boot_h=2)),
    # Nan Coalbright, The Hearth: grey bun, red neckerchief, charcoal cook's apron dusted with flour.
    "mine_nan": dict(slim=True, skin="warm", eyes="brown", hair="b8b8b0", hair_style="bun", rosy=True, wrinkles=True,
                     mouth="grin", soot=True,
                     torso=dict(shirt="c84a3a", sleeve="c84a3a", sleeve_len=5, over="apron", over_color="3a3632",
                                apron_top=3, apron_pocket=True, stains="e8e0d0", scarf="c83a2a"),
                     legs=dict(pants="4a3a34", boots="2a2016", boot_h=2, dress="5a4a44", dress_len=8)),
    # Ilse Veyne, Assay Office: black ponytail, silver loupe, white assay coat with amethyst buttons.
    "mine_ilse": dict(slim=True, skin="pale", eyes="violet", hair="1a1420", hair_style="ponytail", fringe=2,
                      face_acc="monocle", glasses_color="c8c8d0", lens="c8a0f0", mouth="smirk",
                      torso=dict(shirt="d8d4e0", collar="f2f0f6", over="coat", over_color="e8e6ee", buttons="9a5ae0",
                                 badge="9a5ae0", coat_cuff="c8c4d4", gloves="5a4a7a"),
                      legs=dict(pants="3a3448", boots="1e1a24", boot_h=3)),
    # Brann Emberlock, The Deep Forge: red braided beard, bare forearms, leather apron, copper ember bracers.
    "mine_brann": dict(skin="tan", eyes="amber", hair="8a2a1a", hair_style="crop", beard="full", beard_color="a83a1a",
                       scar=True, soot=True, mouth="grin",
                       torso=dict(shirt="3a3634", sleeve="3a3634", sleeve_len=3, over="apron", over_color="6a3a1a",
                                  apron_top=2, bracers="c86a2a", gloves="2a1e16", stains="1e1a18"),
                       legs=dict(pants="3a2e28", boots="1e1612", boot_h=4, boot_cuff="c86a2a")),
    # Hollis Underhill, Last Lamp: pale from the dark, slate hood, ragged long coat, soul-lamp pendant.
    "mine_hollis": dict(skin="pale", eyes="grey", eyes_style="narrow", hair="6a6a6a", hair_style="long", beard="full",
                        beard_color="7a7a74", wrinkles=True,
                        hat=dict(kind="hood", color="3a4a4a", rows=2),
                        torso=dict(shirt="4a4a44", over="coat", over_color="3a4248", coat_tail=6, strap="2a2a26",
                                   necklace="5a5a54", pendant="6af0f0", coat_cuff="2e363a"),
                        legs=dict(pants="3a3a36", boots="22201c", boot_h=4, patch="4a4a44")),
    # Mining Eldervale scenes (MineScenes): Kip the haulier on the ore line, the crew at the faces.
    # Kip Rattlecart: ginger, freckled, brass hardhat with lamp, blue shirt, brown overalls, red neckerchief.
    "mine_kip": dict(skin="light", eyes="blue", hair="c8642a", hair_style="messy", freckles=True, rosy=True,
                     mouth="grin", soot=True,
                     hat=dict(kind="hardhat", color="d8a030", rows=3, lamp=True),
                     torso=dict(shirt="5a7a9a", sleeve="5a7a9a", sleeve_len=5, over="overalls", over_color="6a4e34",
                                scarf="c83a2a", gloves="6a4a2e"),
                     legs=dict(pants="6a4e34", boots="2a2016", boot_h=4, patch="7a5e44")),
    # Bors Hammerlane: big and calm, black beard, steel-grey hardhat, rust shirt with rolled sleeves, dark vest.
    "mine_bors": dict(skin="brown", eyes="dark", hair="1e1a18", hair_style="short", beard="full", beard_color="2a221c",
                      mouth="flat", soot=True,
                      hat=dict(kind="hardhat", color="8a8a84", rows=3, lamp=True),
                      torso=dict(shirt="9a3e2a", sleeve="9a3e2a", sleeve_len=3, over="vest", over_color="3a3632",
                                 gloves="4a3424", belt="2a1e14", belt_row=9, buckle="b8a060"),
                      legs=dict(pants="3a3a44", boots="1e1a16", boot_h=4)),
    # Edda Quickpick: blonde braid, red hardhat with lamp, sharp smirk, canvas shirt, leather vest, tally on a strap.
    "mine_edda": dict(slim=True, skin="light", eyes="green", hair="d8b860", hair_style="braid", mouth="smirk",
                      soot=True,
                      hat=dict(kind="hardhat", color="c8442a", rows=3, lamp=True),
                      torso=dict(shirt="d8cfb8", sleeve="d8cfb8", sleeve_len=7, over="vest", over_color="7a5634",
                                 strap="3a2a1c", gloves="5a3e28", belt="2a1e14", belt_row=9),
                      legs=dict(pants="4a4438", boots="2a2016", boot_h=4)),
    # Jory, the apprentice: messy brown hair, a hardhat a size too big (pale), green shirt, patched overalls.
    "mine_jory": dict(skin="warm", eyes="brown", hair="6a4a2a", hair_style="messy", fringe=2, rosy=True, mouth="grin",
                      hat=dict(kind="hardhat", color="e0d8b8", rows=3),
                      torso=dict(shirt="5a8a4a", sleeve="5a8a4a", sleeve_len=6, over="overalls", over_color="8a7a5a",
                                 suspenders="5a4a34"),
                      legs=dict(pants="8a7a5a", boots="3a2a1c", boot_h=3, patch="a08a62")),
    # Three more hands at work on the isle (MineCrew, 2026-12-04).
    # Pip, Brann's bellows boy: sooty, dark messy hair under a red bandana, rolled sleeves, a leather apron.
    "mine_pip": dict(skin="warm", eyes="brown", hair="3a2a1e", hair_style="messy", fringe=2, rosy=True, mouth="grin",
                     soot=True,
                     hat=dict(kind="bandana", color="b83a2a", rows=2),
                     torso=dict(shirt="b8a888", sleeve="b8a888", sleeve_len=3, over="apron", over_color="5a3e28",
                                gloves="4a3424"),
                     legs=dict(pants="4a4438", boots="2a2016", boot_h=3, patch="5a5446")),
    # Marta Windlass keeps the chain of Kalle's shaft: greying braid under a blue headscarf, dark vest, oily gloves.
    "mine_marta": dict(slim=True, skin="light", eyes="grey", hair="6a625a", hair_style="braid", mouth="flat",
                       hat=dict(kind="headscarf", color="3a5a7a", rows=2),
                       torso=dict(shirt="8a7a66", sleeve="8a7a66", sleeve_len=7, over="vest", over_color="2e363a",
                                  gloves="2a2420", belt="2a1e14", belt_row=9, buckle="9a8a60"),
                       legs=dict(pants="3a3a36", boots="22201c", boot_h=4)),
    # Hanne washes ore at the basin in Lantern Row: straw hat, teal shirt with rolled sleeves, a pale apron, high boots.
    "mine_hanne": dict(slim=True, skin="tan", eyes="green", hair="8a4a2a", hair_style="ponytail", freckles=True,
                       mouth="smirk",
                       hat=dict(kind="wide", color="d8c078", band="3a6a6a", rows=2),
                       torso=dict(shirt="4a8a8a", sleeve="4a8a8a", sleeve_len=3, over="apron", over_color="d8cfb8"),
                       legs=dict(pants="5a4a3a", boots="2e3a3a", boot_h=5)),
    # The tunnelling crew (TunnelCrew, 2026-12-09): three who drive the new heading at Station 1.
    # Varek, the driller: grey stubble, a dented brown hardhat with lamp, a dark blue shirt under a leather vest.
    "mine_varek": dict(skin="tan", eyes="grey", hair="5a5650", hair_style="short", beard="stubble", beard_color="6a665e",
                       mouth="flat", soot=True,
                       hat=dict(kind="hardhat", color="6a4a2a", rows=3, lamp=True),
                       torso=dict(shirt="2e4a66", sleeve="2e4a66", sleeve_len=4, over="vest", over_color="5a4630",
                                  gloves="3a2a1c", belt="2a1e14", belt_row=9, buckle="b8a060"),
                       legs=dict(pants="3a3a36", boots="1e1a16", boot_h=4)),
    # Lisbet sets the timber: red braid under a green hardhat, a buff shirt, overalls with a carpenter's strap.
    "mine_lisbet": dict(slim=True, skin="light", eyes="green", hair="a8502a", hair_style="braid", freckles=True,
                        mouth="smirk",
                        hat=dict(kind="hardhat", color="4a7a4a", rows=3),
                        torso=dict(shirt="c8b890", sleeve="c8b890", sleeve_len=6, over="overalls", over_color="5a5446",
                                   suspenders="3a2a1c", gloves="5a3e28"),
                        legs=dict(pants="5a5446", boots="2a2016", boot_h=4)),
    # Odo mucks out: a big man, black beard, a yellow hardhat, a grey shirt with rolled sleeves, patched trousers.
    "mine_odo": dict(skin="brown", eyes="dark", hair="1e1a18", hair_style="short", beard="full", beard_color="1e1a18",
                     mouth="grin", soot=True,
                     hat=dict(kind="hardhat", color="d8b040", rows=3),
                     torso=dict(shirt="8a8a84", sleeve="8a8a84", sleeve_len=3, gloves="4a3424", belt="2a1e14",
                                belt_row=9, buckle="9a8a60"),
                     legs=dict(pants="4a4438", boots="2a2016", boot_h=4, patch="6a6252")),
    # The Shabby Mine's crew (MineCrew, 2026-12-17): five at work on the main island's mine in Southridge. Since the
    # round islelife (Robb: the NPCs there should really look like miners) each wears a miner's helmet (kind "miner":
    # a domed shell with a ridge, a lip all round, the lamp on the front) and work clothes grey with rock dust.
    # Treve, the old hewer in the ore hall: white beard, a battered brown helmet with an old brass lamp, a faded red
    # shirt under a leather vest, the dirtiest knees in the hill.
    "mine_treve": dict(skin="tan", eyes="grey", hair="c8c4bc", hair_style="short", beard="full", beard_color="d8d4cc",
                       mouth="flat", soot=True,
                       hat=dict(kind="miner", color="5a3e26", rows=3, worn=9,
                                lamp=dict(housing="8a6a34", lens="fbe7a8", glow="e8b04a")),
                       torso=dict(shirt="8a4a3a", sleeve="8a4a3a", sleeve_len=4, over="vest", over_color="3a3026",
                                  gloves="4a3424", belt="2a1e14", belt_row=9, buckle="a89060"),
                       legs=dict(pants="4a4438", boots="1e1a16", boot_h=4, patch="5a5446"),
                       dust=dict(amount=0.26, knees="3a3026")),
    # Senara hauls the cart on level II: black hair in a low ponytail under a mustard helmet, the lamp's cable down
    # her back to the battery on her belt, a blue shirt, a leather apron, dust up to the knees from the track.
    "mine_senara": dict(slim=True, skin="brown", eyes="dark", hair="1e1a18", hair_style="ponytail", mouth="smirk",
                        soot=True,
                        hat=dict(kind="miner", color="c8a038", rows=3, lamp=dict(cable=True)),
                        torso=dict(shirt="3a5a8a", sleeve="3a5a8a", sleeve_len=4, over="apron", over_color="6a4a30",
                                   gloves="3a2a1c"),
                        legs=dict(pants="3a3632", boots="22201c", boot_h=4),
                        dust=dict(amount=0.16)),
    # Kitto, the apprentice on level II's north face: red messy hair, freckles, a white helmet a size too big (it sits
    # on his brows, the lamp a little crooked), clean but for the knees: he falls over a lot.
    "mine_kitto": dict(skin="pale", eyes="blue", hair="b8542a", hair_style="messy", fringe=2, freckles=True, rosy=True,
                       mouth="grin",
                       hat=dict(kind="miner", color="d8d4c8", rows=4, lamp=dict(x=3)),
                       torso=dict(shirt="7a8a96", sleeve="7a8a96", sleeve_len=6, over="overalls", over_color="4a5a6a",
                                  suspenders="3a2a1c"),
                       legs=dict(pants="4a5a6a", boots="3a2a1c", boot_h=3, patch="6a7a8a"),
                       dust=dict(amount=0.09, knees="4a3a2a")),
    # Jago runs the rock drill in the stope: black stubble, an orange helmet with a bright lamp and red ear defenders,
    # the lamp's cable down his back to the battery on his belt, a dark shirt, grey with drill dust from head to boots.
    "mine_jago": dict(skin="warm", eyes="brown", hair="1e1a18", hair_style="short", beard="stubble", beard_color="26201c",
                      mouth="flat", soot=True,
                      hat=dict(kind="miner", color="d8762a", rows=3, ears="b8302a",
                               lamp=dict(housing="2a2a2e", lens="ffffff", glow="e8f0ff", cable=True)),
                      torso=dict(shirt="2e2e34", sleeve="2e2e34", sleeve_len=3, over="vest", over_color="6a4e34",
                                 gloves="2a2016", belt="2a1e14", belt_row=9, buckle="b8a060"),
                      legs=dict(pants="3a3a36", boots="1e1a16", boot_h=4),
                      dust=dict(amount=0.34, color="b4b0a6")),
    # Bryn shovels ore into the cart: a brown braid, a yellow helmet with a lamp and its cable, a rust kerchief, a buff
    # shirt with rolled sleeves, overalls dusty from the heap.
    "mine_bryn": dict(slim=True, skin="light", eyes="green", hair="6a4426", hair_style="braid", mouth="smirk",
                      soot=True,
                      hat=dict(kind="miner", color="e0b83a", rows=3, lamp=dict(cable=True)),
                      torso=dict(shirt="c8b890", sleeve="c8b890", sleeve_len=3, over="overalls", over_color="5a4e3e",
                                 suspenders="3a2a1c", gloves="5a3e28", scarf="a8402e"),
                      legs=dict(pants="5a4e3e", boots="2a2016", boot_h=4),
                      dust=dict(amount=0.22, knees="3a3026")),
    # Hale, the banksman at the Headframe's lift gate: grey moustache, a flat dark cap, a long brown coat over a
    # buff shirt, a brass whistle on the belt.
    "mine_hale": dict(skin="light", eyes="grey", hair="8a857c", hair_style="short", beard="moustache", beard_color="8a857c",
                      mouth="flat",
                      hat=dict(kind="cap", color="2e2a26", rows=2),
                      torso=dict(shirt="c8b890", sleeve="5a4630", sleeve_len=8, over="coat", over_color="5a4630",
                                 belt="2a1e14", belt_row=9, buckle="c8a850"),
                      legs=dict(pants="3a3632", boots="1e1a16", boot_h=4)),

    # Farming Eldervale (AetherionFarming IsleRole)
    # Elsie Thatch, Field Warden: copper braid, straw brim, green warden's coat with a brass badge.
    "farm_elsie": dict(slim=True, skin="light", eyes="green", hair="c87a3a", hair_style="braid", freckles=True,
                       rosy=True, mouth="grin",
                       hat=dict(kind="wide", color="d8b860", band="4a8a3a", rows=2),
                       torso=dict(shirt="e8e0c8", over="coat", over_color="4a7a3a", coat_cuff="e8d8b0",
                                  badge="f0d060", belt="5a3a22", belt_row=8, belt_overlay=True),
                       legs=dict(pants="6a5a3a", boots="4a3020", boot_h=4, boot_cuff="e8d8b0")),
    # Hattie Sowerby, Harvest Orders: dark bun, glasses, pencil, mustard blouse, brown waistcoat, long skirt.
    "farm_hattie": dict(slim=True, skin="brown", eyes="dark", hair="1a1410", hair_style="bun", face_acc="glasses",
                        glasses_color="8a5a2a", pencil_ear=True, mouth="grin",
                        torso=dict(shirt="e8c870", sleeve="e8c870", over="vest", over_color="8a4a2a",
                                   buttons="e8d8a0", strap="5a3a22"),
                        legs=dict(pants="6a4a3a", boots="3a2a1c", boot_h=2, dress="8a5a3a", dress_len=8)),
    # Bram Loafwright, Oven House Baker: soft white cap, blond moustache, red shirt, flour-dusted apron.
    "farm_bram": dict(skin="warm", eyes="blue", hair="d8b070", hair_style="short", beard="moustache",
                      beard_color="c8a060", rosy=True, mouth="grin",
                      hat=dict(kind="beanie", color="f2f0ea", rows=2),
                      torso=dict(shirt="c86a3a", sleeve="c86a3a", sleeve_len=5, over="apron", over_color="f2eee4",
                                 apron_top=3, apron_pocket=True, stains="d8b070"),
                      legs=dict(pants="5a4a3a", boots="3a2a1c", boot_h=2)),
    # Gus Tallybarrel, Granary Keeper: bald, grey beard, glasses, pencil, suspenders and a blue bow tie.
    "farm_gus": dict(skin="tan", eyes="brown", hair="8a7a6a", hair_style="bald", beard="full", beard_color="9a8a7a",
                     face_acc="glasses", glasses_color="3a2a1a", wrinkles=True, pencil_ear=True, mouth="flat",
                     torso=dict(shirt="d8c8a0", sleeve="d8c8a0", cuff="b8a880", sleeve_len=9, suspenders="6a3a2a",
                                bowtie="4a6a8a"),
                     legs=dict(pants="6a5a44", boots="3a2a1c", boot_h=2)),
    # Old Wren, Beekeeper: white bee suit, black-banded veil hat, mustard gloves.
    "farm_wren": dict(slim=True, skin="light", eyes="amber", hair="e0e0d8", hair_style="long", wrinkles=True,
                      rosy=True, mouth="smirk",
                      hat=dict(kind="wide", color="f0ece0", band="2a2a2a", rows=2),
                      torso=dict(shirt="f2eee4", over="coat", over_color="e8e2cc", coat_cuff="e0b030",
                                 gloves="e0b030", belt="6a4a2a", belt_row=8, belt_overlay=True),
                      legs=dict(pants="e8e2cc", boots="6a4a2a", boot_h=4)),
    # Pip, Farmhand: young, freckled, red cap, light denim overalls with a knee patch.
    "farm_pip": dict(skin="light", eyes="blue", hair="d8a050", hair_style="messy", freckles=True, mouth="grin",
                     straw=True,
                     hat=dict(kind="cap", color="c83a2a", rows=2),
                     torso=dict(shirt="e8dcc0", sleeve="e8dcc0", sleeve_len=5, over="overalls", over_color="6a8ab0"),
                     legs=dict(pants="6a8ab0", boots="5a3a22", boot_h=3, patch="8aa4c4")),
    # Marta, Farmhand: dark ponytail, teal headscarf, red check shirt, work apron and gloves.
    "farm_marta": dict(slim=True, skin="tan", eyes="brown", hair="3a2a1e", hair_style="ponytail", mouth="flat",
                       hat=dict(kind="headscarf", color="4a7a8a", rows=2),
                       torso=dict(shirt="8a3a2a", pattern="check", pattern_color="2a1e18", sleeve="8a3a2a",
                                  sleeve_len=6, over="apron", over_color="8a7a5a", apron_top=5, gloves="8a6a44"),
                       legs=dict(pants="4a4a3a", boots="3a2a1c", boot_h=4)),
    # Tobias, Scarecrow Tinker: battered straw brim, burlap shirt with straw bits, patched trousers.
    "farm_tobias": dict(skin="light", eyes="green", hair="c8a060", hair_style="messy", beard="stubble",
                        beard_color="a88040", mouth="smirk",
                        hat=dict(kind="wide", color="a88a50", band="6a4a2a", rows=2),
                        torso=dict(shirt="b8a070", sleeve="b8a070", sleeve_len=8, over="vest", over_color="5a4a3a",
                                   stains="e0c050", stain_px=((0, 3), (7, 6), (1, 8), (6, 2)), strap="3a2a1a",
                                   gloves="7a5a3a"),
                        legs=dict(pants="5a5a6a", boots="3a2a1c", boot_h=3, patch="8a5a3a")),
    # Ansel Grist, Miller (Brightwater Steps, 2026-12-12): flour-white cap, grey stubble, dusted blue smock, sacking apron.
    "farm_miller": dict(skin="warm", eyes="blue", hair="9a8a7a", hair_style="short", beard="stubble",
                        beard_color="b0a090", wrinkles=True, mouth="flat",
                        hat=dict(kind="cap", color="ece6d8", rows=2),
                        torso=dict(shirt="5a7a9a", sleeve="5a7a9a", sleeve_len=7, over="apron", over_color="c8b48a",
                                   apron_top=4, apron_pocket=True, stains="f2eee4"),
                        legs=dict(pants="6a5a44", boots="3a2a1c", boot_h=3, patch="8a7a5a")),
    # Morwen Cask, Cellar Keeper: dark hood, pale face, deep red shawl over a black dress, a brass key on her belt.
    "farm_cellar": dict(slim=True, skin="light", eyes="amber", hair="2a1e1a", hair_style="long", mouth="smirk",
                        hat=dict(kind="hood", color="3a2a2e", rows=2),
                        torso=dict(shirt="2a2228", sleeve="2a2228", over="coat", over_color="7a2a2a",
                                   coat_cuff="4a1a1a", belt="5a3a22", belt_row=8, belt_overlay=True, badge="d8b050"),
                        legs=dict(pants="2a2228", boots="1e1612", boot_h=3, dress="3a2a2e", dress_len=9)),

    # Foraging Eldervale (AetherionForaging ForageCast, the new isle 2026-12-17)
    # Pell Ardwin, Lumber Board: green flat cap, cream shirt, a waistcoat with brass buttons, pencil behind the ear.
    "forage_pell": dict(skin="light", eyes="brown", hair="6a4a2a", hair_style="short", pencil_ear=True, mouth="smirk",
                        hat=dict(kind="flatcap", color="3a5a2a", rows=2),
                        torso=dict(shirt="e8dcc0", sleeve="e8dcc0", cuff="c8b890", sleeve_len=9, over="vest",
                                   over_color="5a4a2e", buttons="d8b040", belt="4a3a22", belt_row=8),
                        legs=dict(pants="4a4032", boots="2e2218", boot_h=3)),
    # Tamsin Holt, Woodwright: copper hair in a bun, leather apron over a moss shirt, sawdust on the cuffs, gloves.
    "forage_tamsin": dict(slim=True, skin="tan", eyes="green", hair="b0562a", hair_style="bun", freckles=True,
                          mouth="grin",
                          torso=dict(shirt="4a6a3a", sleeve="4a6a3a", sleeve_len=6, over="apron", over_color="7a5232",
                                     apron_top=3, apron_pocket=True, stains="c8a878", gloves="8a6a42"),
                          legs=dict(pants="3e3a2e", boots="3a2a1c", boot_h=5)),
    # Juniper Quell, Forest Ledger: dark braid, round glasses, a long plum robe with a gold belt, ink-blue cuffs.
    "forage_juniper": dict(slim=True, skin="pale", eyes="blue", hair="2a1e1a", hair_style="braid", face_acc="glasses",
                           glasses_color="c8a040", mouth="flat",
                           torso=dict(shirt="d8d0c0", sleeve="5a2e4a", cuff="2a3a6a", over="robe",
                                      over_color="5a2e4a", belt="c8a040", belt_row=8, belt_overlay=True),
                           legs=dict(pants="4a2a3e", boots="2a1e1a", boot_h=2, dress="4a2a3e", dress_len=10)),
    # Old Hazel, the Heartwarden: white hair under a moss hood, a bark-brown cloak with a leaf clasp, a walking staff.
    "forage_hazel": dict(slim=True, skin="light", eyes="amber", hair="e8e4d8", hair_style="long", wrinkles=True,
                         rosy=True, mouth="smirk",
                         hat=dict(kind="hood", color="4a6a32", rows=3),
                         torso=dict(shirt="c8b890", sleeve="5a3e26", over="coat", over_color="5a3e26",
                                    coat_cuff="3a2a1a", coat_tail=6, badge="8fd16a", strap="3a2a1a"),
                         legs=dict(pants="4a3a28", boots="2e2218", boot_h=3, dress="5a3e26", dress_len=8)),
    # Miss Canopy, the isle's teacher at the Landing: a ranger's wide hat, honey ponytail, a moss vest over cream.
    "forage_canopy": dict(slim=True, skin="light", eyes="green", hair="c89a4a", hair_style="ponytail", freckles=True,
                          mouth="smirk",
                          hat=dict(kind="wide", color="6a7a3a", band="3a4a22"),
                          torso=dict(shirt="e8dcc0", sleeve="4a6a3a", sleeve_len=7, over="vest", over_color="5a6a32",
                                     buttons="c8a040", belt="4a3a22", belt_row=8),
                          legs=dict(pants="4a4032", boots="3a2a1c", boot_h=4)),

    # Fishing Eldervale (AetherionFishing LakeRole)
    # Maren Hollowtide, Harbourmaster: white captain's cap, teal pea coat, red scarf.
    "lake_maren": dict(slim=True, skin="warm", eyes="blue", hair="1e1612", hair_style="braid", mouth="smirk",
                       hat=dict(kind="officer", color="f0ece2", band="1e2a3a", rows=2, badge="d8b040"),
                       torso=dict(shirt="1e3a5a", over="coat", over_color="2a5a6a", buttons="d8b040",
                                  scarf="c83a3a", coat_cuff="1e3a4a"),
                       legs=dict(pants="2a3040", boots="1a1a1e", boot_h=4)),
    # Tilly Brinewater, Bait Shack: green bandana, waxed apron with bait stains, rubber gloves, wading boots.
    "lake_tilly": dict(slim=True, skin="tan", eyes="green", hair="d8a040", hair_style="ponytail", freckles=True,
                       mouth="grin",
                       hat=dict(kind="bandana", color="2a8a6a", rows=2, dot="f2e0a0"),
                       torso=dict(shirt="e8d8b0", sleeve="e8d8b0", sleeve_len=5, over="apron", over_color="5a6a3a",
                                  apron_top=3, stains="8a6a3a", gloves="e0b030"),
                       legs=dict(pants="4a5a6a", boots="2a3a2a", boot_h=6)),
    # Odile Marsh, Taxidermist: auburn bun, glasses, leather apron, a green bow tie.
    "lake_odile": dict(slim=True, skin="pale", eyes="green", hair="6a2a1e", hair_style="bun", face_acc="glasses",
                       glasses_color="5a3a22", mouth="smirk",
                       torso=dict(shirt="e8e0d0", sleeve="e8e0d0", cuff="8a2a2a", sleeve_len=10, over="apron",
                                  over_color="6a3a22", apron_top=3, apron_pocket=True, bowtie="3a5a4a"),
                       legs=dict(pants="3a3a2a", boots="2a1e16", boot_h=2, dress="3a3a2a", dress_len=8)),
    # Old Finn, Lakewatcher: squinting, bald with a grey moustache, oilskin coat, spyglass-case strap.
    "lake_finn": dict(skin="tan", eyes="grey", eyes_style="narrow", hair="a8a8a0", hair_style="bald",
                      beard="moustache", beard_color="b8b8b0", wrinkles=True, mouth="flat",
                      hat=dict(kind="wide", color="3a4a3a", band="6a8a6a", rows=2),
                      torso=dict(shirt="5a6a5a", over="coat", over_color="4a5a4a", coat_tail=5, scarf="8a7a5a",
                                 strap="4a3a2a", coat_cuff="3a4a3a"),
                      legs=dict(pants="3a3a32", boots="2a2a22", boot_h=6)),
    # Brannoc Vell, Pier Warden: navy cap, full brown beard, navy coat with pale buttons, a rope coil on a strap.
    "lake_warden": dict(skin="warm", eyes="blue", hair="5a3a22", hair_style="short", beard="full",
                        beard_color="5a3a22", frown=True, mouth="flat",
                        hat=dict(kind="cap", color="2a3a5a", rows=2),
                        torso=dict(shirt="d8d0c0", over="coat", over_color="2a3a6a", buttons="c8c8d0",
                                   belt="3a2a1e", belt_row=8, strap="8a7a4a", coat_cuff="1e2a4a"),
                        legs=dict(pants="2a2a32", boots="1a1a1e", boot_h=6)),
    # Hesk Tarrow, Smoke House: rust kerchief, stubble, rolled sleeves, sooty leather apron, smoke-dark gloves.
    "lake_smoker": dict(skin="tan", eyes="brown", hair="1e1612", hair_style="crop", beard="stubble",
                        beard_color="2a1e16", mouth="grin",
                        hat=dict(kind="bandana", color="a84a22", rows=2, dot="e0b070"),
                        torso=dict(shirt="c8b89a", sleeve="c8b89a", sleeve_len=5, over="apron", over_color="3a2e26",
                                   apron_top=3, stains="1a1612", gloves="4a3a2e"),
                        legs=dict(pants="4a3a2a", boots="2a1e16", boot_h=4)),

    # Dungeons (AetherionDungeons)
    # Dungeon Scribe: grey crop, spectacles, quill, ink-stained long coat, satchel strap.
    "dungeon_scribe": dict(skin="pale", eyes="grey", hair="5a5a5a", hair_style="crop", face_acc="glasses",
                           glasses_color="8a7a5a", pencil_ear=True, mouth="flat",
                           torso=dict(shirt="d8d0c0", over="coat", over_color="3a3a5a", lapel=True, coat_tail=6,
                                      stains="1a1a2a", strap="5a3a22", coat_cuff="2a2a44"),
                           legs=dict(pants="2a2a3a", boots="1a1a22", boot_h=3)),
    # Dungeon Keeper: void-touched; black hood, deep violet coat, lilac sash, silver beard.
    "dungeon_keeper": dict(skin="deep", eyes="violet", hair="1a1420", hair_style="crop", beard="full",
                           beard_color="b8b0c8", scar=True, mouth="flat",
                           hat=dict(kind="hood", color="1e1a26", rows=2),
                           torso=dict(shirt="1e1a26", over="coat", over_color="3a1e4a", epaulettes="6a3a8a",
                                      sash="c8a0e8", gloves="1a1420", coat_cuff="6a3a8a"),
                           legs=dict(pants="1e1a26", boots="120e16", boot_h=5)),
    # Gate Warden: steel cap, mail shirt under a yellow tabard, steel bracers.
    "dungeon_gate_warden": dict(skin="warm", eyes="brown", hair="3a2a1e", hair_style="short", beard="stubble",
                                beard_color="3a2a1e", frown=True, mouth="flat",
                                hat=dict(kind="cap", color="8a8e96", rows=3),
                                torso=dict(shirt="6a6e76", pattern="check", pattern_color="8a8e96", over="vest",
                                           over_color="c8a030", epaulettes="a8acb4", bracers="a8acb4",
                                           gloves="4a4a52", belt="3a2a1c", belt_row=9, belt_overlay=True),
                                legs=dict(pants="4a4e56", boots="3a3a40", boot_h=5)),
    # The Undercroft's smith at the gear station: a prison armourer who never left. Soot, a scar, a full dark beard,
    # rag sleeves, a burnt leather apron, cell-door iron for bracers.
    "dungeon_smith": dict(skin="warm", eyes="grey", hair="2a2422", hair_style="crop", beard="full",
                          beard_color="3a3230", scar=True, mouth="flat",
                          torso=dict(shirt="57534a", sleeve="57534a", sleeve_len=4, over="apron",
                                     over_color="3b291c", apron_top=2, bracers="7a7f89", stains="1a1612",
                                     gloves="2b2d33", belt="2b2d33", belt_row=9),
                          legs=dict(pants="2b2d33", boots="1a1612", boot_h=5)),

    # Beta (AetherionBeta)
    # Patch Courier: magenta cap, plum jacket, pink scarf, mail-bag strap and a golden seal.
    "beta_courier": dict(slim=True, skin="light", eyes="blue", hair="3a2a3a", hair_style="short", fringe=2,
                         freckles=True, mouth="grin",
                         hat=dict(kind="cap", color="c84a9a", rows=2),
                         torso=dict(shirt="f0e8f0", over="coat", over_color="6a2a5a", coat_sleeve_len=9,
                                    coat_cuff="c84a9a", strap="6a4a2a", badge="f0c040", scarf="e8a0d0"),
                         legs=dict(pants="3a3448", boots="2a1e1e", boot_h=4, boot_cuff="c84a9a")),

    # Lobby stations (AetherionPit)
    # Modpack & Shader station: a tinkerer-librarian; purple beanie, glasses, slate vest, shader-teal scarf.
    "hub_modpack": dict(skin="light", eyes="brown", hair="4a3a2a", hair_style="messy", face_acc="glasses",
                        glasses_color="2a2a2a", mouth="smirk", pencil_ear=True,
                        hat=dict(kind="beanie", color="4a3a6a", rows=2),
                        torso=dict(shirt="e8e4d8", sleeve="e8e4d8", sleeve_len=7, over="vest", over_color="3a4a6a",
                                   buttons="7ad0c0", scarf="7ad0c0", strap="5a3a22"),
                        legs=dict(pants="3a3a44", boots="2a2220", boot_h=2)),
    # Pit Shop weaponsmith: black bandana, dark leather apron, steel bracers, a scar and a goatee.
    "hub_shop": dict(skin="brown", eyes="dark", hair="141010", hair_style="crop", beard="goatee", beard_color="141010",
                     scar=True, mouth="smirk",
                     hat=dict(kind="bandana", color="2a2a2a", rows=2, dot="c83a2a"),
                     torso=dict(shirt="4a4a4a", sleeve="4a4a4a", sleeve_len=4, over="apron", over_color="2a2422",
                                apron_top=2, bracers="a8acb4", gloves="3a2a1e", belt="c83a2a", belt_row=10,
                                belt_overlay=True, buckle="a8acb4"),
                     legs=dict(pants="3a3030", boots="1a1414", boot_h=4)),
    # ── Lullveins (mining endgame, Kernring) ──
    # Ysolde, the Heart's keeper: silver hair, violet eyes, deep violet robe, lilac sash and a crystal pendant.
    "lull_ysolde": dict(slim=True, skin="pale", eyes="violet", hair="e8e4f4", hair_style="long", fringe=2, mouth="flat",
                        torso=dict(shirt="2a2440", over="robe", over_color="3e2e6a", sash="b88ae8", necklace="c8a0f0"),
                        legs=dict(pants="2a2440", boots="1a1624", boot_h=3)),
    # Master Gorm, Core Forge: bald, big white beard, soot, dark apron, amethyst bracers and boot cuffs.
    "lull_gorm": dict(skin="deep", eyes="amber", hair="d8d4cc", hair_style="bald", beard="full", beard_color="e0dcd4",
                      wrinkles=True, soot=True, mouth="grin",
                      torso=dict(shirt="3a2a24", sleeve="3a2a24", sleeve_len=3, over="apron", over_color="2a2a30",
                                 apron_top=2, bracers="9a5ae0", gloves="1e1a16", stains="4a3a5a"),
                      legs=dict(pants="2e2a28", boots="16120e", boot_h=4, boot_cuff="9a5ae0")),
    # Kurbel-Kalle, the lift's crank man: grey moustache, flat cap, red scarf, blue overalls, work gloves.
    "lull_kalle": dict(skin="warm", eyes="brown", hair="8a8a88", hair_style="short", beard="moustache",
                       beard_color="b0b0aa", rosy=True, wrinkles=True, mouth="grin",
                       hat=dict(kind="flatcap", color="4a3a2a", rows=2),
                       torso=dict(shirt="c8b890", sleeve="c8b890", sleeve_len=5, over="overalls", over_color="2e4a6a",
                                  scarf="c83a3a", gloves="6a4a2e"),
                       legs=dict(pants="2e4a6a", boots="2a1e16", boot_h=3)),
    # ---- round islelife (2026-12-17): the new people of the main island (AetherionHub/tools/mainisle/people.py), each
    # dressed for the trade the badge names: the shops, the craftsmen, the public houses, the watch, the citizens, the
    # harbour's trades, the farm and wood, the Colosseum's recruits and the Gullrest boats' crews
    "life_apothecary": dict(slim=True, skin="pale", eyes="grey", hair="b8b4ac", hair_style="bun", wrinkles=True,
                            face_acc="glasses", glasses_color="5a4a2a", mouth="flat",
                            torso=dict(shirt="e8e4d8", sleeve="e8e4d8", sleeve_len=7, over="apron",
                                       over_color="2e4a3a", apron_top=3, apron_pocket=True, stains="6a8a5a",
                                       stain_px=((2, 7), (5, 10)), necklace="6a6a5a", pendant="8ac0a0"),
                            legs=dict(pants="2a3a30", boots="2a1e16", boot_h=2, dress="2e4a3a", dress_len=8)),
    "life_town_baker": dict(slim=True, skin="warm", eyes="brown", hair="8a4a24", hair_style="ponytail", rosy=True,
                            freckles=True, mouth="grin",
                            hat=dict(kind="cap", color="f4f0e8", rows=2),
                            torso=dict(shirt="7a9ac0", sleeve="7a9ac0", sleeve_len=4, pattern="stripes",
                                       pattern_color="e8eef4", over="apron", over_color="f4f0e8", apron_top=3,
                                       stains="e0d8c8", apron_pocket=True),
                            legs=dict(pants="5a4a3a", boots="4a3020", boot_h=2, dress="6a7a8a", dress_len=8)),
    "life_bookseller": dict(skin="light", eyes="blue", hair="a8a49c", hair_style="short", beard="thin_moustache",
                            beard_color="b0aca4", face_acc="glasses", glasses_color="3a3228", wrinkles=True,
                            pencil_ear=True, mouth="smirk",
                            torso=dict(shirt="ece6d6", sleeve="ece6d6", over="vest", over_color="5a3a2a",
                                       buttons="c8a050", collar="f4f0e6", tie="2a3a5a"),
                            legs=dict(pants="3a3430", boots="241a14", boot_h=2)),
    "life_clockmaker": dict(slim=True, skin="light", eyes="green", hair="5a3a24", hair_style="braid", mouth="smirk",
                            hat=dict(kind="visor", color="5a4030", band="5a4030", rows=2, goggles="e0c060"),
                            torso=dict(shirt="e8dcc8", sleeve="e8dcc8", sleeve_len=6, over="apron",
                                       over_color="6a4a30", apron_top=4, apron_pocket=True, buttons="d8b040",
                                       strap="4a3020"),
                            legs=dict(pants="3a3230", boots="2a1e16", boot_h=2, dress="4a3a34", dress_len=7)),
    "life_cobbler": dict(skin="tan", eyes="brown", hair="4a3424", hair_style="messy", beard="moustache",
                         beard_color="4a3424", mouth="flat",
                         hat=dict(kind="flatcap", color="5a5048", rows=2),
                         torso=dict(shirt="b8a888", sleeve="b8a888", sleeve_len=4, over="apron", over_color="7a5030",
                                    apron_top=2, gloves="6a4428", stains="4a3020"),
                         legs=dict(pants="4a4440", boots="6a4428", boot_h=4, patch="5a5450")),
    "life_jeweller": dict(slim=True, skin="brown", eyes="amber", hair="1a1210", hair_style="long", earring="e8c040",
                          mouth="smirk",
                          torso=dict(shirt="f0e8f0", over="coat", over_color="4a2a5a", lapel=True, buttons="e8c040",
                                     coat_cuff="e8c040", necklace="e8c040", pendant="5ad0e0"),
                          legs=dict(pants="2a1e2a", boots="1a1416", boot_h=2, dress="3a2448", dress_len=8)),
    "life_town_potter": dict(skin="warm", eyes="dark", hair="2a1e16", hair_style="crop", beard="goatee",
                             beard_color="2a1e16", mouth="grin",
                             hat=dict(kind="bandana", color="b8643a", rows=2),
                             torso=dict(shirt="d8ccb4", sleeve="d8ccb4", sleeve_len=3, over="apron",
                                        over_color="8a5a3a", apron_top=2, stains="b87a54", gloves="a8643a"),
                             legs=dict(pants="5a4a3a", boots="4a3020", boot_h=3, patch="a8643a")),
    "life_saddler": dict(skin="light", eyes="blue", hair="7a5a3a", hair_style="short", beard="full",
                         beard_color="7a5a3a", mouth="flat",
                         hat=dict(kind="wide", color="6a4428", band="3a2616", rows=2),
                         torso=dict(shirt="c8b898", sleeve="c8b898", sleeve_len=6, over="vest", over_color="8a5a30",
                                    belt="3a2616", belt_row=9, buckle="c8c8c0", strap="5a3a20"),
                         legs=dict(pants="4a3a2e", boots="6a4428", boot_h=5, boot_cuff="8a5a30")),
    "life_tailor": dict(skin="pale", eyes="violet", hair="2a2228", hair_style="short", beard="thin_moustache",
                        beard_color="2a2228", mouth="smirk",
                        hat=dict(kind="fedora", color="3a3448", band="a84a6a", rows=2),
                        torso=dict(shirt="f2eee8", sleeve="f2eee8", pattern="pinstripe", pattern_color="c8c4d8",
                                   over="vest", over_color="3a3448", bowtie="a84a6a", scarf="e8c860"),
                        legs=dict(pants="2e2a3a", boots="1a1416", boot_h=2)),
    # the tinker at the market's gear stall (life.py TRADES["gear"]): flat cap with brass goggles, a leather apron
    # with a tool pocket, rolled sleeves, oiled gloves, a satchel strap, patched trousers
    "life_tinker": dict(skin="tan", eyes="grey", hair="6a4a30", hair_style="crop", mouth="grin",
                        hat=dict(kind="flatcap", color="4a5058", rows=2, goggles="d0a040"),
                        torso=dict(shirt="7a8a98", sleeve="7a8a98", sleeve_len=4, over="apron", over_color="5a3a24",
                                   apron_top=3, apron_pocket=True, strap="3a2616", gloves="4a3a2e", stains="2e2a26"),
                        legs=dict(pants="4a4440", boots="3a2a1e", boot_h=3, patch="6a5a48")),
    "life_butcher": dict(slim=True, skin="light", eyes="blue", hair="c8a060", hair_style="bun", rosy=True, mouth="grin",
                         hat=dict(kind="headscarf", color="a8322a", rows=2),
                         torso=dict(shirt="d8d4cc", sleeve="d8d4cc", sleeve_len=3, pattern="vstripes",
                                    pattern_color="a8b8c8", over="apron", over_color="f0ece4", apron_top=3,
                                    stains="9a2a24", stain_px=((2, 6), (5, 8), (3, 10), (6, 5))),
                         legs=dict(pants="3a3a40", boots="2a2a2a", boot_h=4, dress="4a4a52", dress_len=6)),
    "life_carpenter": dict(skin="tan", eyes="green", hair="9a6a3a", hair_style="messy", beard="stubble",
                           beard_color="8a5a2a", pencil_ear=True, mouth="grin",
                           torso=dict(shirt="7a8a6a", sleeve="7a8a6a", sleeve_len=4, over="overalls",
                                      over_color="b89a6a", gloves="8a6a44", strap="5a3a20", stains="d8c8a0"),
                           legs=dict(pants="b89a6a", boots="4a3020", boot_h=4, patch="9a7a4a")),
    "life_cooper": dict(slim=True, skin="warm", eyes="brown", hair="6a3a1e", hair_style="braid", freckles=True,
                        mouth="flat",
                        hat=dict(kind="bandana", color="3a5a4a", rows=2),
                        torso=dict(shirt="c8b8a0", sleeve="c8b8a0", sleeve_len=4, over="apron", over_color="5a3a22",
                                   apron_top=2, bracers="4a3020", gloves="6a4a2e"),
                        legs=dict(pants="4a3e34", boots="3a2a1c", boot_h=4, dress="5a4a3a", dress_len=5)),
    "life_tavern_keeper": dict(skin="light", eyes="blue", hair="a8482a", hair_style="bald", beard="full",
                               beard_color="a8482a", rosy=True, mouth="grin",
                               torso=dict(shirt="e8e0cc", sleeve="e8e0cc", sleeve_len=4, over="apron",
                                          over_color="ece6d8", apron_top=3, stains="c8a070", suspenders="5a3a22",
                                          apron_pocket=True),
                               legs=dict(pants="3e3a36", boots="2a1e16", boot_h=3)),
    "life_librarian": dict(slim=True, skin="pale", eyes="blue", hair="5a4a5a", hair_style="bun", fringe=1,
                           face_acc="glasses", glasses_color="c8a050", mouth="flat",
                           torso=dict(shirt="f2eee6", over="robe", over_color="2a3450", collar="f4f0ea",
                                      buttons="c8a050", necklace="8a7a5a", pendant="c8a050"),
                           legs=dict(pants="1e2438", boots="1a1416", boot_h=2, dress="2a3450", dress_len=8)),
    "life_stable_hand": dict(skin="light", eyes="brown", hair="c8903a", hair_style="messy", freckles=True, straw=True,
                             mouth="grin",
                             hat=dict(kind="flatcap", color="7a6a4a", rows=2),
                             torso=dict(shirt="5a7a9a", sleeve="5a7a9a", sleeve_len=5, pattern="check",
                                        pattern_color="d8d0b8", suspenders="4a3020", gloves="7a5a3a"),
                             legs=dict(pants="5a4a34", boots="3a2a1c", boot_h=5, patch="6a5a44", boot_cuff="5a4430")),
    "life_journeyman": dict(skin="tan", eyes="grey", hair="1e1a16", hair_style="crop", beard="stubble",
                            beard_color="1e1a16", soot=True, scar=True, mouth="flat",
                            torso=dict(shirt="5a5450", sleeve="5a5450", sleeve_len=3, over="apron",
                                       over_color="4a3022", apron_top=2, bracers="3a2a1c", gloves="2e2420",
                                       stains="1e1c1a"),
                            legs=dict(pants="34302c", boots="1e1610", boot_h=4)),
    "life_watch_brisk": dict(skin="pale", eyes="grey", hair="8a6a4a", hair_style="crop", beard="moustache",
                             beard_color="8a6a4a", mouth="flat", frown=True,
                             hat=dict(kind="officer", color="23304a", band="c8a040", rows=2, badge="c8a040"),
                             torso=dict(shirt="d8d4c8", over="coat", over_color="23304a", lapel=True,
                                        buttons="c8a040", coat_cuff="c8a040", epaulettes="c8a040", belt="1e1610",
                                        belt_row=8, buckle="c8a040", badge="c8a040"),
                             legs=dict(pants="1e2638", boots="16120e", boot_h=4)),
    "life_watch_holt": dict(skin="warm", eyes="brown", hair="9a9690", hair_style="short", beard="full",
                            beard_color="a8a49c", wrinkles=True, scar=True, mouth="smirk",
                            hat=dict(kind="officer", color="23304a", band="a8322a", rows=2, badge="c8a040"),
                            torso=dict(shirt="d8d4c8", over="coat", over_color="23304a", lapel=True,
                                       buttons="c8a040", coat_cuff="a8322a", epaulettes="a8322a", belt="1e1610",
                                       belt_row=8, scarf="a8322a"),
                            legs=dict(pants="1e2638", boots="16120e", boot_h=4)),
    "life_gate_guard": dict(skin="light", eyes="blue", hair="c8a060", hair_style="short", beard="stubble",
                            beard_color="b08848", mouth="flat",
                            hat=dict(kind="wide", color="8a8c90", band="5a5c60", rows=2),
                            torso=dict(shirt="7a7c80", sleeve="7a7c80", sleeve_len=8, over="vest",
                                       over_color="2a4a7a", sash="e8e4d8", belt="2a1e16", belt_row=9,
                                       bracers="5a5c60", gloves="3a2a1c"),
                            legs=dict(pants="2e3440", boots="2a1e16", boot_h=5, boot_cuff="5a5c60")),
    "life_lamplighter": dict(slim=True, skin="light", eyes="amber", hair="3a2418", hair_style="ponytail",
                             freckles=True, mouth="grin",
                             hat=dict(kind="tophat", color="2a2a30", band="e8b040", rows=2),
                             torso=dict(shirt="d8ccb0", over="coat", over_color="3a3a44", buttons="e8b040",
                                        coat_cuff="e8b040", scarf="e8b040", gloves="2a2420", stains="f0d890"),
                             legs=dict(pants="2a2a30", boots="1a1416", boot_h=3, dress="34343c", dress_len=6)),
    "life_captain": dict(skin="tan", eyes="blue", hair="ecebe4", hair_style="short", beard="full",
                         beard_color="f0eee8", wrinkles=True, pipe=True, mouth="flat",
                         hat=dict(kind="officer", color="1e2a44", band="e8c040", rows=2, badge="e8c040"),
                         torso=dict(shirt="f0ece0", over="coat", over_color="1e2a44", lapel=True, buttons="e8c040",
                                    coat_cuff="e8c040", epaulettes="e8c040", coat_tail=5),
                         legs=dict(pants="1e2a44", boots="16120e", boot_h=4)),
    "life_widow": dict(slim=True, skin="pale", eyes="grey", hair="c8c4bc", hair_style="bun", wrinkles=True,
                       mouth="flat",
                       hat=dict(kind="hood", color="2a2628", rows=2),
                       torso=dict(shirt="2a2628", sleeve="2a2628", sleeve_len=8, scarf="5a5458", necklace="8a8a88",
                                  pendant="c8c8c0", buttons="5a5458"),
                       legs=dict(pants="1e1a1c", boots="16120e", boot_h=2, dress="2a2628", dress_len=9)),
    "life_scribe": dict(skin="pale", eyes="brown", hair="6a5a4a", hair_style="short", face_acc="glasses",
                        glasses_color="3a3228", pencil_ear=True, mouth="smirk",
                        torso=dict(shirt="e8e2d0", over="robe", over_color="6a4a30", collar="f4f0e6", sash="2a3a6a",
                                   stains="1e2a5a", stain_px=((1, 9), (2, 10))),
                        legs=dict(pants="3a2e24", boots="241a14", boot_h=2)),
    "life_gardener": dict(slim=True, skin="warm", eyes="green", hair="a8643a", hair_style="braid", freckles=True,
                          rosy=True, mouth="grin",
                          hat=dict(kind="wide", color="e0c878", band="c84a6a", rows=2, feather="c84a6a"),
                          torso=dict(shirt="f0e8d8", sleeve="f0e8d8", sleeve_len=4, over="apron",
                                     over_color="5a7a3a", apron_top=2, apron_pocket=True, gloves="7a8a4a",
                                     stains="6a5a3a"),
                          legs=dict(pants="5a6a3a", boots="4a3020", boot_h=4, dress="6a7a4a", dress_len=6)),
    "life_mason": dict(skin="brown", eyes="dark", hair="2a221c", hair_style="bald", beard="goatee",
                       beard_color="2a221c", mouth="grin",
                       hat=dict(kind="cap", color="8a8478", rows=2),
                       torso=dict(shirt="9a948a", sleeve="9a948a", sleeve_len=3, over="apron", over_color="5a5650",
                                  apron_top=2, gloves="7a6a5a", stains="d8d4cc"),
                       legs=dict(pants="6a6660", boots="3a342e", boot_h=4, patch="8a8478")),
    "life_customs": dict(skin="light", eyes="brown", hair="5a4a3a", hair_style="short", beard="moustache",
                         beard_color="5a4a3a", face_acc="glasses", glasses_color="c8a050", mouth="flat",
                         hat=dict(kind="officer", color="6a1e24", band="d8b040", rows=2, badge="d8b040"),
                         torso=dict(shirt="f2eee6", over="coat", over_color="6a1e24", lapel=True, collar="ffffff",
                                    buttons="d8b040", coat_cuff="d8b040", badge="d8b040"),
                         legs=dict(pants="2a2228", boots="1a1416", boot_h=3)),
    "life_warehouse": dict(slim=True, skin="light", eyes="blue", hair="d8b878", hair_style="ponytail",
                           pencil_ear=True, mouth="smirk",
                           hat=dict(kind="headscarf", color="6a5040", rows=2),
                           torso=dict(shirt="d8d0c0", sleeve="d8d0c0", sleeve_len=4, over="vest", over_color="4a5a6a",
                                      buttons="c8c8c0", belt="3a2a1c", belt_row=9, strap="5a3a20"),
                           legs=dict(pants="3e4650", boots="2a2a2a", boot_h=4, dress="4a5460", dress_len=5)),
    "life_ship_chandler": dict(slim=True, skin="tan", eyes="grey", hair="2a1e1a", hair_style="long",
                               earring="c8c8c0", mouth="grin",
                               hat=dict(kind="beanie", color="2a6a6a", rows=2),
                               torso=dict(shirt="e8e4dc", sleeve="e8e4dc", sleeve_len=6, pattern="stripes",
                                          pattern_color="a8322a", stripe_sleeves=True, over="vest",
                                          over_color="3a4a3a", strap="c8b080"),
                               legs=dict(pants="2e3440", boots="2a2a2a", boot_h=5, dress="3a4450", dress_len=5)),
    "life_net_maker": dict(skin="warm", eyes="blue", hair="9a948a", hair_style="bald", beard="moustache",
                           beard_color="b0aca4", wrinkles=True, mouth="flat",
                           hat=dict(kind="flatcap", color="3a4a5a", rows=2),
                           torso=dict(shirt="5a6a7a", sleeve="5a6a7a", sleeve_len=7, pattern="check",
                                      pattern_color="3a4a5a", over="vest", over_color="d8a830", gloves="6a5a44"),
                           legs=dict(pants="3a3a46", boots="2a2a2a", boot_h=5, boot_cuff="d8a830")),
    "life_sailmaker": dict(slim=True, skin="pale", eyes="green", hair="b86a3a", hair_style="braid", freckles=True,
                           mouth="smirk",
                           hat=dict(kind="headscarf", color="2a4a7a", rows=2),
                           torso=dict(shirt="f0ece0", sleeve="f0ece0", sleeve_len=4, over="apron",
                                      over_color="d8ccb0", apron_top=3, apron_pocket=True, bracers="8a7a5a",
                                      stains="b8ac90"),
                           legs=dict(pants="4a4a52", boots="3a2a1c", boot_h=3, dress="5a5a64", dress_len=6)),
    "life_harbour_cooper": dict(skin="light", eyes="blue", hair="c8642a", hair_style="short", beard="full",
                                beard_color="c8642a", rosy=True, mouth="grin",
                                hat=dict(kind="beanie", color="6a6a6a", rows=2),
                                torso=dict(shirt="d8d0c0", sleeve="d8d0c0", sleeve_len=3, over="apron",
                                           over_color="6a4428", apron_top=2, gloves="5a3a20", bracers="4a3020"),
                                legs=dict(pants="4a4440", boots="3a2a1c", boot_h=4)),
    "life_harbour_publican": dict(skin="tan", eyes="grey", hair="8a8680", hair_style="bald", beard="moustache",
                                  beard_color="b0aca4", wrinkles=True, scar=True, face_acc="eyepatch", mouth="gold",
                                  torso=dict(shirt="e8e4dc", sleeve="e8e4dc", sleeve_len=4, pattern="stripes",
                                             pattern_color="2a3a5a", over="apron", over_color="3a3430", apron_top=3,
                                             stains="7a5a3a"),
                                  legs=dict(pants="2e3440", boots="2a1e16", boot_h=4)),
    "life_landlady": dict(slim=True, skin="light", eyes="brown", hair="b8b0a4", hair_style="bun", rosy=True,
                          wrinkles=True, mouth="grin",
                          hat=dict(kind="headscarf", color="f2eee6", rows=2),
                          torso=dict(shirt="8a4a5a", sleeve="8a4a5a", sleeve_len=6, over="apron", over_color="f2eee6",
                                     apron_top=3, apron_pocket=True, stains="d8ccb8", scarf="c8b088"),
                          legs=dict(pants="4a3440", boots="2a1e16", boot_h=2, dress="6a3a4a", dress_len=9)),
    # round islewalk (Robb, 2026-12-18, at the slip: "textur hier, is auch buggy"): Rivet had no cast skin, so he
    # wore the leather placeholder over a stock worker skin; the master shipwright gets his own: a weathered face, a
    # grey-shot beard, a knitted cap, rolled sleeves, a leather apron with a tool belt, tar on the apron and the boots
    "rivet": dict(skin="tan", eyes="grey", hair="5a4a3a", hair_style="short", beard="full", beard_color="7a6e62",
                  wrinkles=True, mouth="flat",
                  hat=dict(kind="beanie", color="7a3a2a", rows=2),
                  torso=dict(shirt="c8bca0", sleeve="c8bca0", sleeve_len=3, pattern="stripes", pattern_color="8a7e66",
                             over="apron", over_color="5a3a22", apron_top=2, apron_pocket=True, belt="2a1e14",
                             belt_row=9, belt_overlay=True, bracers="4a3020", stains="2a2420"),
                  legs=dict(pants="4a4238", boots="2a1e16", boot_h=4, patch="6a5e4e")),
    "life_apprentice": dict(skin="warm", eyes="green", hair="6a4a2a", hair_style="messy", freckles=True, mouth="grin",
                            hat=dict(kind="cap", color="7a5a3a", rows=2),
                            torso=dict(shirt="c8c0a8", sleeve="c8c0a8", sleeve_len=4, over="overalls",
                                       over_color="3a5a7a", stains="d8c8a0", strap="5a3a20"),
                            legs=dict(pants="3a5a7a", boots="4a3020", boot_h=4, patch="5a7a9a")),
    "life_miller": dict(skin="light", eyes="blue", hair="c8c0b0", hair_style="short", beard="moustache",
                        beard_color="d8d0c0", rosy=True, mouth="grin",
                        hat=dict(kind="flatcap", color="d8d0c0", rows=2),
                        torso=dict(shirt="ece8dc", sleeve="ece8dc", sleeve_len=5, over="vest", over_color="a89a80",
                                   stains="f4f0e8", stain_px=((1, 4), (5, 6), (2, 9), (6, 10)), belt="5a4a3a",
                                   belt_row=9),
                        legs=dict(pants="8a8270", boots="4a3a2a", boot_h=3, patch="d8d0c0")),
    "life_farmhand": dict(slim=True, skin="tan", eyes="brown", hair="c88a3a", hair_style="braid", freckles=True,
                          rosy=True, mouth="grin",
                          hat=dict(kind="wide", color="e0c070", band="5a7a3a", rows=2),
                          torso=dict(shirt="c84a3a", sleeve="c84a3a", sleeve_len=4, pattern="check",
                                     pattern_color="f0e0c0", over="overalls", over_color="5a6a7a", gloves="8a6a44"),
                          legs=dict(pants="5a6a7a", boots="4a3020", boot_h=5, patch="7a8a9a")),
    "life_sawyer": dict(skin="light", eyes="blue", hair="d8b060", hair_style="crop", beard="full",
                        beard_color="d8b060", mouth="flat",
                        torso=dict(shirt="3a5a7a", sleeve="3a5a7a", sleeve_len=5, pattern="check",
                                   pattern_color="d8d0b8", over="vest", over_color="6a4428", gloves="7a5a3a",
                                   stains="d8c8a0"),
                        legs=dict(pants="4a4a52", boots="3a2a1c", boot_h=5, boot_cuff="6a4428")),
    "life_recruit_dace": dict(skin="brown", eyes="dark", hair="1a1410", hair_style="crop", mouth="grin",
                              torso=dict(shirt="c8b890", sleeve="c8b890", sleeve_len=8, over="vest",
                                         over_color="b8a070", sash="a8322a", belt="3a2a1c", belt_row=9,
                                         bracers="6a4a2e", stains="8a7a5a"),
                              legs=dict(pants="5a4a3a", boots="3a2a1c", boot_h=5, patch="7a6a50")),
    "life_recruit_wyn": dict(slim=True, skin="pale", eyes="blue", hair="e8d090", hair_style="ponytail", freckles=True,
                             mouth="smirk",
                             hat=dict(kind="bandana", color="a8322a", rows=1),
                             torso=dict(shirt="c8b890", sleeve="c8b890", sleeve_len=8, over="vest",
                                        over_color="b8a070", sash="a8322a", belt="3a2a1c", belt_row=9,
                                        bracers="6a4a2e"),
                             legs=dict(pants="5a4a3a", boots="3a2a1c", boot_h=5)),
    "life_rower_ivo": dict(skin="tan", eyes="grey", hair="1e1a16", hair_style="short", beard="stubble",
                           beard_color="1e1a16", mouth="flat",
                           hat=dict(kind="beanie", color="23304a", rows=2),
                           torso=dict(shirt="e8e4dc", sleeve="e8e4dc", sleeve_len=8, pattern="stripes",
                                      pattern_color="23304a", stripe_sleeves=True, over="overalls",
                                      over_color="3a5a3a", gloves="4a3a2e"),
                           legs=dict(pants="3a5a3a", boots="2a2a2a", boot_h=6)),
    "life_rower_kerra": dict(slim=True, skin="light", eyes="green", hair="a8442a", hair_style="braid", freckles=True,
                             rosy=True, mouth="grin",
                             hat=dict(kind="headscarf", color="2a6a6a", rows=2),
                             torso=dict(shirt="d8d0c0", sleeve="d8d0c0", sleeve_len=4, over="apron",
                                        over_color="d8a830", apron_top=3, stains="b88a20"),
                             legs=dict(pants="3a3a46", boots="2a3a2a", boot_h=6)),
}

# Ids that belong to another module: --modules writes each to <repo>/<folder>/<id>.png.
# Everything in CAST that is not listed here is the classic Quests cast (positional out_dir, as before).
_QUESTS = "AetherionQuests/src/main/resources/skins/cast"
_HUB = "AetherionHub/src/main/resources/skins/cast"
_MINING = "AetherionMining/src/main/resources/skins/cast"
_FARMING = "AetherionFarming/src/main/resources/skins/cast"
_FISHING = "AetherionFishing/src/main/resources/skins/cast"
_FORAGING = "AetherionForaging/src/main/resources/skins/cast"
_DUNGEONS = "AetherionDungeons/src/main/resources/skins/cast"
_BETA = "AetherionBeta/src/main/resources/skins/cast"
_PIT = "AetherionPit/src/main/resources/skins/cast"
MODULE_OUT = {
    "trader": _QUESTS, "gear_trader": _QUESTS, "fence": _QUESTS, "bazaar": _QUESTS, "auction_house": _QUESTS,
    "origin_guide": _HUB, "origin_keeper": _HUB, "origin_bellkeeper": _HUB, "origin_tender": _HUB,
    "origin_stargazer": _HUB, "bay_rower": _HUB, "bay_lighterman": _HUB,
    "mine_wick": _MINING, "mine_otto": _MINING, "mine_nan": _MINING, "mine_ilse": _MINING, "mine_brann": _MINING,
    "mine_hollis": _MINING,
    "mine_kip": _MINING, "mine_bors": _MINING, "mine_edda": _MINING, "mine_jory": _MINING,
    "mine_pip": _MINING, "mine_marta": _MINING, "mine_hanne": _MINING, "mine_hale": _MINING,
    "mine_varek": _MINING, "mine_lisbet": _MINING, "mine_odo": _MINING,
    "mine_treve": _MINING, "mine_senara": _MINING, "mine_kitto": _MINING, "mine_jago": _MINING, "mine_bryn": _MINING,
    "farm_elsie": _FARMING, "farm_hattie": _FARMING, "farm_bram": _FARMING, "farm_gus": _FARMING,
    "farm_wren": _FARMING, "farm_pip": _FARMING, "farm_marta": _FARMING, "farm_tobias": _FARMING,
    "farm_miller": _FARMING, "farm_cellar": _FARMING,
    "lake_maren": _FISHING, "lake_tilly": _FISHING, "lake_odile": _FISHING, "lake_finn": _FISHING,
    "lake_warden": _FISHING, "lake_smoker": _FISHING,
    "dungeon_scribe": _DUNGEONS, "dungeon_keeper": _DUNGEONS, "dungeon_gate_warden": _DUNGEONS,
    "dungeon_smith": _DUNGEONS,
    "beta_courier": _BETA,
    "hub_modpack": _PIT, "hub_shop": _PIT,
}
# Lullveins cast (AetherionMining).
MODULE_OUT.update({"lull_ysolde": _MINING, "lull_gorm": _MINING, "lull_kalle": _MINING})
# Foraging Eldervale cast (AetherionForaging, 2026-12-17).
MODULE_OUT.update({"forage_pell": _FORAGING, "forage_tamsin": _FORAGING, "forage_juniper": _FORAGING,
                   "forage_hazel": _FORAGING, "forage_canopy": _FORAGING})


def front_preview(skin, slim=False, scale=6):
    """Flat front + back render with overlays for review."""
    def crop(x, y, w, h):
        return skin.crop((x, y, x + w, y + h))
    aw = 3 if slim else 4
    canvas = Image.new("RGBA", (2 * (8 + 2 * aw) + 6, 34), (54, 58, 64, 255))
    for i, side in enumerate(("front", "back")):
        ox = i * (8 + 2 * aw + 6)
        def face(part, overlay=False):
            base, over, w, h, d = BOXES[part]
            if part in ("rarm", "larm"):
                w = aw
            u, v = over if overlay else base
            return face_rects(u, v, w, h, d)[side]
        parts = [("head", aw, 1), ("body", aw, 9), ("rarm", 0, 9), ("larm", aw + 8, 9),
                 ("rleg", aw, 21), ("lleg", aw + 4, 21)]
        if side == "back":
            parts = [("head", aw, 1), ("body", aw, 9), ("larm", 0, 9), ("rarm", aw + 8, 9),
                     ("lleg", aw, 21), ("rleg", aw + 4, 21)]
        for part, px, py in parts:
            for ov in (False, True):
                r = crop(*face(part, ov))
                canvas.alpha_composite(r, (ox + px, py))
    return canvas.resize((canvas.width * scale, canvas.height * scale), Image.NEAREST)


def main():
    import os
    args = sys.argv[1:]
    preview = None
    if "--preview" in args:
        i = args.index("--preview")
        preview = args[i + 1]
        del args[i:i + 2]
    modules = "--modules" in args
    if modules:
        args.remove("--modules")
    root = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", ".."))
    if "--root" in args:
        i = args.index("--root")
        root = args[i + 1]
        del args[i:i + 2]
    tiles = []
    if modules:
        # Module cast: each id goes to its own module's skins/cast/ folder under the repo root.
        jobs = [(npc_id, os.path.join(root, MODULE_OUT[npc_id])) for npc_id in CAST if npc_id in MODULE_OUT]
        out_dir = root + " (module folders)"
    else:
        # Classic Quests cast, exactly as before: python3 paint_skins.py <out_dir> [--preview preview.png]
        out_dir = args[0] if args else "."
        jobs = [(npc_id, out_dir) for npc_id in CAST if npc_id not in MODULE_OUT]
    for npc_id, folder in jobs:
        os.makedirs(folder, exist_ok=True)
        spec = {k: v for k, v in CAST[npc_id].items() if v is not None}
        img = paint_npc(npc_id, spec)
        img.save(os.path.join(folder, npc_id + ".png"))
        label = npc_id + (" (s)" if spec.get("slim") else "")
        tiles.append((label, front_preview(img, spec.get("slim", False), scale=5)))
    if preview:
        cols = 6
        tw = max(t.width for _, t in tiles)
        th = max(t.height for _, t in tiles) + 14
        rows = (len(tiles) + cols - 1) // cols
        sheet = Image.new("RGBA", (cols * tw, rows * th), (30, 32, 36, 255))
        from PIL import ImageDraw
        d = ImageDraw.Draw(sheet)
        for i, (name, t) in enumerate(tiles):
            x, y = (i % cols) * tw, (i // cols) * th
            sheet.alpha_composite(t, (x, y))
            d.text((x + 4, y + t.height + 1), name, fill=(230, 230, 230, 255))
        sheet.save(preview)
    print("painted", len(tiles), "skins ->", out_dir)


if __name__ == "__main__":
    main()
