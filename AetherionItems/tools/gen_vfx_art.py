#!/usr/bin/env python3
"""Display-effect art for the pack font aetherion:vfx (DisplayVfx draws them on text displays).

    python gen_vfx_art.py            # writes ../resourcepack/assets/aetherion/{textures/font/vfx,font/vfx.json}

White art with stepped alpha (the text colour tints it), the same pixel language as the slash / ring / rune
glyphs drawn before. Every glyph is height 32, ascent 18: a text display draws it 0.8 blocks tall with its centre
0.1 blocks above the entity, whatever the image width (DisplayVfx counts on that).

Glyphs (char: what it is, image size):
    E500 slash  E501 ring  E502 rune  E503 tele_edge  E504 tele_fill    (hand-drawn earlier, kept as they are)
    E505 streak     comet / shooting star: round head on the right, tapering tail     256x32
    E506 burst      eight-point star flash with a halo                                 128x128
    E507 orb        soft glowing disc                                                  128x128
    E508 spark      four-point twinkle                                                 128x128
    E509 flame      flame tongue, outer body                                           128x128
    E50A flame_core flame tongue, hot core (drawn over E509 in a lighter tint)          128x128
    E50B pillar     column of light, fading upward                                     64x256
    E50C bolt       jagged lightning bolt                                              256x32
    E50D ribbon     aurora curtain, bright foot fading upward                          256x64
    E50E mote       small soft dot (embers, fireflies, glints)                         32x32
    E50F wave       thick shockwave band                                               128x128
    E510 beam       straight bar with a bright core                                    256x16
    E511 arc        upper half of a ring (rainbows, halos over a horizon)              256x128
    E512 petal      a blossom petal (hub: cherry drift, trails)                         32x32
    E513 feather    a small feather (hub: the owl, Sky Path rewards)                    32x32
    E514 note       an eighth note (hub: the duck, bells)                               32x32
    E515 heart      a heart (hub: ducklings)                                            32x32
    E516 leaf       a pointed leaf                                                      32x32
    E517 butterfly  wings open       E518 butterfly, wings half shut (flap = swap)      32x32
    E519 star       a five-point star                                                   32x32
    E51A smoke      a soft puff of smoke, three lobes (chimneys, campfires, dust)      32x32
    E51B drop       a water droplet with a glint (splashes, drips, a fish biting)       32x32
    E51C bubble     a hollow bubble with a glint (under water, fizz)                     32x32
    E520..E52C      the boss weapons' effect art: see gen_weapon_fx_art.py

No glyph may be larger than 256 x 256 texels: that is one page of the client's glyph atlas (1.21.1), a larger glyph
cannot be placed on it and the client draws its small "missing glyph" box instead. The long ones (streak, pillar,
bolt, ribbon, beam) are drawn at twice that and halved by fit(); their shape on a display is the same, because it
only follows height 32 and the image's proportions.
"""
import json
import math
import os

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.normpath(os.path.join(HERE, '..', 'resourcepack', 'assets', 'aetherion'))
TEX = os.path.join(PACK, 'textures', 'font', 'vfx')
FONT = os.path.join(PACK, 'font', 'vfx.json')

# alpha steps: the hand-drawn glyphs use a few flat bands, not smooth ramps
STEPS = (255, 200, 140, 80, 36)


def band(t):
    """0..1 intensity -> a stepped alpha (0 below the last step)."""
    if t <= 0.0:
        return 0
    for i, a in enumerate(STEPS):
        if t >= 1.0 - (i + 1) / len(STEPS):
            return a
    return 0


# one page of the client's glyph atlas: a glyph larger than this is never drawn
ATLAS = 256


def fit(im):
    """Halves an image until it fits a page of the glyph atlas. A texel takes the strongest alpha of the block it
    stands for, so thin lines stay and the alpha keeps its flat bands."""
    import numpy
    while im.width > ATLAS or im.height > ATLAS:
        w, h = im.width // 2, im.height // 2
        alpha = numpy.asarray(im.getchannel('A'))[:h * 2, :w * 2].reshape(h, 2, w, 2).max(axis=(1, 3))
        out = numpy.zeros((h, w, 4), dtype=numpy.uint8)
        out[..., :3] = 255
        out[..., 3] = alpha
        im = Image.fromarray(out, 'RGBA')
    return im


def canvas(w, h):
    return Image.new('RGBA', (w, h), (255, 255, 255, 0))


def put(im, x, y, a):
    if 0 <= x < im.width and 0 <= y < im.height and a > 0:
        r, g, b, old = im.getpixel((x, y))
        if a > old:
            im.putpixel((x, y), (255, 255, 255, a))


def radial(im, cx, cy, r, core=0.35):
    """Soft disc: full inside core*r, stepping out to r."""
    for y in range(int(cy - r - 1), int(cy + r + 2)):
        for x in range(int(cx - r - 1), int(cx + r + 2)):
            d = math.hypot(x + 0.5 - cx, y + 0.5 - cy) / r
            if d <= core:
                put(im, x, y, 255)
            elif d <= 1.0:
                put(im, x, y, band(1.0 - (d - core) / (1.0 - core)))


def streak():
    im = canvas(512, 64)
    hx, cy = 476, 32
    # tail: thickness and brightness fall off toward the left
    for x in range(0, hx):
        t = x / hx                       # 0 at the far tail, 1 at the head
        half = 1.5 + 13.0 * t ** 1.6
        for y in range(64):
            d = abs(y + 0.5 - cy) / half
            if d <= 1.0:
                put(im, x, y, band(t ** 0.9 * (1.0 - d * 0.55)))
        put(im, x, cy - 1, band(min(1.0, t * 1.4)))      # bright spine
        put(im, x, cy, band(min(1.0, t * 1.4)))
    radial(im, hx, cy, 26, core=0.30)
    return im


def burst():
    im = canvas(128, 128)
    c = 64
    radial(im, c, c, 30, core=0.25)
    for k in range(8):
        ang = k * math.pi / 4
        length = 62 if k % 2 == 0 else 40
        width = 7.0 if k % 2 == 0 else 5.0
        for s in range(0, length):
            t = s / length
            w = width * (1.0 - t)
            px = c + math.cos(ang) * s
            py = c + math.sin(ang) * s
            nx, ny = -math.sin(ang), math.cos(ang)
            for o in range(-int(w) - 1, int(w) + 2):
                a = band((1.0 - t) * (1.0 - abs(o) / max(w, 0.6)))
                put(im, int(round(px + nx * o)), int(round(py + ny * o)), a)
    return im


def orb():
    im = canvas(128, 128)
    radial(im, 64, 64, 60, core=0.28)
    return im


def spark():
    im = canvas(128, 128)
    c = 64
    for axis in ((1, 0), (0, 1)):
        for s in range(-60, 61):
            t = 1.0 - abs(s) / 60.0
            w = 1 + 7 * t ** 2.2
            for o in range(-int(w) - 1, int(w) + 2):
                a = band(t * (1.0 - abs(o) / w))
                x = c + (s if axis[0] else o)
                y = c + (o if axis[0] else s)
                put(im, x, y, a)
    radial(im, c, c, 12, core=0.4)
    return im


def flame(core):
    """Teardrop pointing up; the core is a smaller, brighter tongue inside it."""
    im = canvas(128, 128)
    cx = 64
    base_y, tip_y = 118, 8 if not core else 40
    max_w = 46 if not core else 24
    for y in range(128):
        if y < tip_y or y > base_y:
            continue
        t = (y - tip_y) / (base_y - tip_y)          # 0 at the tip, 1 at the base
        w = max_w * t ** 1.35                        # a tongue: needle tip, widest low down
        if t > 0.8:
            w *= math.sqrt(max(0.0, 1.0 - ((t - 0.8) / 0.2) ** 2))   # round foot
        sway = math.sin(t * 5.0) * 3.0 * (1.0 - t)
        for x in range(128):
            d = abs(x + 0.5 - cx - sway) / max(w, 0.5)
            if d <= 1.0:
                put(im, x, y, band((1.0 - d) * (0.55 + 0.45 * t) + (0.25 if core else 0.0)))
    return im


def pillar():
    im = canvas(128, 512)
    cx = 64
    for y in range(512):
        t = 1.0 - y / 511.0            # 1 at the top, 0 at the foot
        fade = (1.0 - t) ** 0.7
        w = 30 + 14 * (1.0 - t) ** 3   # flares at the foot
        for x in range(128):
            d = abs(x + 0.5 - cx) / w
            if d <= 1.0:
                put(im, x, y, band(fade * (1.0 - d ** 1.5)))
    return im


def bolt():
    im = canvas(512, 64)
    import random
    rnd = random.Random(7)
    pts = [(0, 32)]
    x = 0
    while x < 512:
        x = min(512, x + rnd.randint(28, 52))
        pts.append((x, 32 + rnd.randint(-20, 20) if x < 512 else 32))
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        n = max(abs(x1 - x0), abs(y1 - y0))
        for i in range(n + 1):
            px = x0 + (x1 - x0) * i / n
            py = y0 + (y1 - y0) * i / n
            for o in range(-6, 7):
                put(im, int(px), int(py) + o, band(1.0 - abs(o) / 6.5))
    return im


def ribbon():
    im = canvas(512, 128)
    for x in range(512):
        foot = 96 + 10 * math.sin(x / 512 * math.pi * 3.0) + 4 * math.sin(x / 512 * math.pi * 11.0)
        stria = 0.75 + 0.25 * math.sin(x * 0.21) * math.sin(x * 0.047)
        for y in range(128):
            if y > foot + 3:
                continue
            t = y / max(foot, 1.0)          # 0 top .. 1 at the foot
            put(im, x, y, band(t ** 2.2 * stria))
    return im


def mote():
    im = canvas(32, 32)
    radial(im, 16, 16, 14, core=0.30)
    return im


def wave():
    im = canvas(128, 128)
    for y in range(128):
        for x in range(128):
            d = math.hypot(x + 0.5 - 64, y + 0.5 - 64)
            if 40 <= d <= 63:
                t = (d - 40) / 23.0
                put(im, x, y, band(math.sin(t * math.pi) ** 0.8 * (0.5 + 0.5 * t)))
    return im


def arc():
    im = canvas(256, 128)
    for y in range(128):
        for x in range(256):
            d = math.hypot(x + 0.5 - 128, 128 - (y + 0.5))
            if 112 <= d <= 126:
                put(im, x, y, band(math.sin((d - 112) / 14.0 * math.pi) ** 0.7))
    return im


def beam():
    im = canvas(512, 32)
    for x in range(512):
        for y in range(32):
            d = abs(y + 0.5 - 16) / 15.0
            put(im, x, y, band(1.0 - d ** 1.4))
    return im


# ----------------------------------------------------------------------------- small silhouettes (hub, 2026-11-28)

def _poly(size, polys, holes=(), lines=(), ss=8):
    """Silhouette from polygons in 0..1 space: coverage -> stepped alpha; lines are cut in at a weaker step."""
    from PIL import ImageDraw
    big = Image.new('L', (size * ss, size * ss), 0)
    d = ImageDraw.Draw(big)
    for pts in polys:
        d.polygon([(x * size * ss, y * size * ss) for x, y in pts], fill=255)
    for pts in holes:
        d.polygon([(x * size * ss, y * size * ss) for x, y in pts], fill=0)
    cover = big.resize((size, size), Image.LANCZOS)
    cut = Image.new('L', (size * ss, size * ss), 0)
    dc = ImageDraw.Draw(cut)
    for pts, w in lines:
        dc.line([(x * size * ss, y * size * ss) for x, y in pts], fill=255, width=max(1, int(w * size * ss)))
    cut = cut.resize((size, size), Image.LANCZOS)
    im = canvas(size, size)
    for y in range(size):
        for x in range(size):
            c = cover.getpixel((x, y)) / 255.0
            if c <= 0.08:
                continue
            a = 255 if c > 0.75 else (200 if c > 0.5 else (140 if c > 0.3 else 80))
            if cut.getpixel((x, y)) > 110 and a == 255:
                a = 140
            im.putpixel((x, y), (255, 255, 255, a))
    # width pin: bitmap glyphs are trimmed to their last filled column; this keeps every sprite centred
    im.putpixel((size - 1, size - 1), (255, 255, 255, 3))
    return im


def _curve(fn, n=40, t0=0.0, t1=1.0):
    return [fn(t0 + (t1 - t0) * i / (n - 1)) for i in range(n)]


def petal():
    # a cherry petal: pointed at the stem, broad and round at the tip with a small notch
    def half(sign):
        return _curve(lambda t: (0.10 + 0.80 * t, 0.5 + sign * 0.30 * (math.sin(math.pi * t ** 1.7) ** 0.75)))
    up = half(-1)
    dn = half(1)[::-1]
    notch = [(0.93, 0.44), (0.80, 0.5), (0.93, 0.56), (1.0, 0.5)]
    return _poly(32, [up + dn], holes=[notch], lines=[([(0.14, 0.5), (0.6, 0.5)], 0.03)])


def leaf():
    up = _curve(lambda t: (0.08 + 0.84 * t, 0.5 - 0.26 * math.sin(math.pi * t) ** 0.8))
    dn = _curve(lambda t: (0.92 - 0.84 * t, 0.5 + 0.26 * math.sin(math.pi * t) ** 0.8))
    return _poly(32, [up + dn], lines=[([(0.1, 0.5), (0.9, 0.5)], 0.035)])


def feather():
    # a quill lying on the diagonal: broad vane, pointed tip, bare shaft at the foot
    def rot(x, y):
        c, s = math.cos(-0.7), math.sin(-0.7)
        x, y = x - 0.5, y - 0.5
        return 0.5 + x * c - y * s, 0.5 + x * s + y * c
    up = _curve(lambda t: rot(0.2 + 0.74 * t, 0.5 - 0.17 * math.sin(math.pi * t ** 0.8) ** 0.7))
    dn = _curve(lambda t: rot(0.94 - 0.74 * t, 0.5 + 0.15 * math.sin(math.pi * (1 - t) ** 0.8) ** 0.7))
    shaft = [rot(0.04, 0.5), rot(0.9, 0.5)]
    stem = [rot(0.03, 0.48), rot(0.24, 0.48), rot(0.24, 0.52), rot(0.03, 0.52)]
    barbs = [([rot(0.42, 0.36), rot(0.5, 0.5)], 0.03), ([rot(0.62, 0.62), rot(0.7, 0.5)], 0.03)]
    return _poly(32, [up + dn, stem], lines=[(shaft, 0.03)] + barbs)


def note():
    head = [(0.30 + 0.17 * math.cos(a), 0.74 + 0.12 * math.sin(a)) for a in [2 * math.pi * i / 30 for i in range(30)]]
    stem = [(0.41, 0.16), (0.48, 0.16), (0.48, 0.74), (0.41, 0.74)]
    flag = [(0.48, 0.16), (0.60, 0.22), (0.74, 0.36), (0.74, 0.50), (0.66, 0.40), (0.48, 0.34)]
    return _poly(32, [head, stem, flag])


def heart():
    pts = []
    for i in range(80):
        a = 2 * math.pi * i / 80
        x = 16 * math.sin(a) ** 3
        y = 13 * math.cos(a) - 5 * math.cos(2 * a) - 2 * math.cos(3 * a) - math.cos(4 * a)
        pts.append((0.5 + x / 40.0, 0.47 - y / 40.0))
    return _poly(32, [pts])


def star():
    pts = []
    for i in range(10):
        a = -math.pi / 2 + i * math.pi / 5
        r = 0.46 if i % 2 == 0 else 0.20
        pts.append((0.5 + r * math.cos(a), 0.52 + r * math.sin(a)))
    return _poly(32, [pts])


def butterfly(shut):
    k = 0.42 if shut else 1.0
    polys = []
    for side in (-1, 1):
        upper = [(0.5 + side * 0.03, 0.46)] + [(0.5 + side * k * (0.06 + 0.38 * math.sin(a)), 0.44 - 0.34 * math.sin(a * 1.15) * math.cos(a * 0.55))
                                              for a in [math.pi * i / 18 for i in range(19)]] + [(0.5 + side * 0.03, 0.50)]
        lower = [(0.5 + side * 0.03, 0.52), (0.5 + side * k * 0.30, 0.56), (0.5 + side * k * 0.34, 0.70),
                 (0.5 + side * k * 0.22, 0.84), (0.5 + side * k * 0.10, 0.78), (0.5 + side * 0.03, 0.62)]
        polys.append(upper)
        polys.append(lower)
    body = [(0.475, 0.30), (0.525, 0.30), (0.535, 0.74), (0.465, 0.74)]
    polys.append(body)
    return _poly(32, polys)



def _pin(im):
    # width pin: bitmap glyphs are trimmed to their last filled column; this keeps every sprite centred
    im.putpixel((im.width - 1, im.height - 1), (255, 255, 255, 3))
    return im


def smoke():
    # three soft lobes over a flat-ish foot: the same flat alpha bands as the other sprites, a brighter crown
    im = canvas(32, 32)
    lobes = ((16.0, 20.5, 11.0), (8.5, 17.0, 7.5), (23.5, 16.5, 7.5), (11.5, 10.5, 7.5), (20.0, 9.5, 8.0))
    for y in range(32):
        for x in range(32):
            best = 0.0
            for cx, cy, r in lobes:
                d = math.hypot(x + 0.5 - cx, y + 0.5 - cy) / r
                if d < 1.0:
                    best = max(best, 1.0 - d)
            if best <= 0.0:
                continue
            a = 200 if best > 0.42 else (140 if best > 0.22 else (80 if best > 0.08 else 36))
            # light from above: the upper half of the puff one step brighter, the foot one step darker
            if a == 200 and y < 14:
                a = 255
            elif a == 200 and y > 24:
                a = 140
            put(im, x, y, a)
    return _pin(im)


def drop():
    im = canvas(32, 32)
    pts = []
    for i in range(60):
        t = i / 59.0
        a = math.pi * 2 * t
        # a round belly at the bottom, pulled to a point at the top
        r = 0.27
        x = 0.5 + r * math.sin(a) * (0.35 + 0.65 * (1 - math.cos(a)) / 2) ** 0.9
        y = 0.62 - 0.52 * math.cos(a) * (1.0 if math.cos(a) > 0 else 0.52)
        pts.append((x, y))
    im = _poly(32, [pts])
    # shade the right flank one step: the light comes from the upper left like on every other sprite
    for y in range(32):
        for x in range(17, 32):
            r, g, bl, al = im.getpixel((x, y))
            if al == 255 and (x >= 32 - 1 or im.getpixel((x + 1, y))[3] < 255 or x > 19 and y > 18):
                im.putpixel((x, y), (255, 255, 255, 200))
    return im


def bubble():
    im = canvas(32, 32)
    for y in range(32):
        for x in range(32):
            d = math.hypot(x + 0.5 - 16, y + 0.5 - 16)
            if d <= 13.5:
                if d >= 11.0:
                    put(im, x, y, 200 if 11.6 <= d <= 13.0 else 140)
                else:
                    put(im, x, y, 36)
    radial(im, 11.5, 11.0, 3.2, core=0.5)
    return _pin(im)


NEW = [
    ('', 'streak', streak),
    ('', 'burst', burst),
    ('', 'orb', orb),
    ('', 'spark', spark),
    ('', 'flame', lambda: flame(False)),
    ('', 'flame_core', lambda: flame(True)),
    ('', 'pillar', pillar),
    ('', 'bolt', bolt),
    ('', 'ribbon', ribbon),
    ('', 'mote', mote),
    ('', 'wave', wave),
    ('', 'beam', beam),
    ('', 'arc', arc),
    ('', 'petal', petal),
    ('', 'feather', feather),
    ('', 'note', note),
    ('', 'heart', heart),
    ('', 'leaf', leaf),
    ('', 'butterfly', lambda: butterfly(False)),
    ('', 'butterfly_shut', lambda: butterfly(True)),
    ('', 'star', star),
    ('', 'smoke', smoke),
    ('', 'drop', drop),
    ('', 'bubble', bubble),
]
OLD = [('', 'slash'), ('', 'ring'), ('', 'rune'), ('', 'tele_edge'), ('', 'tele_fill')]


def main():
    os.makedirs(TEX, exist_ok=True)
    providers = []
    for ch, name in OLD:
        providers.append({'type': 'bitmap', 'file': 'aetherion:font/vfx/%s.png' % name, 'ascent': 18, 'height': 32,
                          'chars': [ch]})
    for ch, name, draw in NEW:
        fit(draw()).save(os.path.join(TEX, name + '.png'), optimize=True)
        providers.append({'type': 'bitmap', 'file': 'aetherion:font/vfx/%s.png' % name, 'ascent': 18, 'height': 32,
                          'chars': [ch]})
    # the boss weapons' effect art (gen_weapon_fx_art.py; E520 and up, drawn by WeaponVfx)
    from gen_weapon_fx_art import WEAPON
    for ch, name, draw in WEAPON:
        fit(draw()).save(os.path.join(TEX, name + '.png'), optimize=True)
        providers.append({'type': 'bitmap', 'file': 'aetherion:font/vfx/%s.png' % name, 'ascent': 18, 'height': 32,
                          'chars': [ch]})
    with open(FONT, 'w', encoding='utf-8') as f:
        json.dump({'providers': providers}, f, indent=1)
    print('vfx: %d glyphs' % len(providers))


if __name__ == '__main__':
    main()
