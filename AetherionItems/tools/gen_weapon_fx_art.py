#!/usr/bin/env python3
"""Effect art of the boss weapons for the pack font aetherion:vfx (WeaponVfx draws it on text displays).

    python gen_vfx_art.py                  # writes these too (it imports WEAPON from here)
    python gen_weapon_fx_art.py <dir>      # one preview sheet, nothing written to the pack

The same pixel language as gen_vfx_art.py: white art in a few flat alpha bands, tinted by the text colour, every
glyph height 32 / ascent 18 (0.8 blocks tall at scale 1, the width follows the image).

    E520 cleave   the wake of a heavy swing: a crescent that is thick and bright at its leading end and thins
                  to nothing behind it. Its centre is the pivot of the swing; turning the glyph swings it.  256x256
    E521 gash     a cut: a lens with a hot core, pointed at both ends, splinters off its sides              256x64
    E522 shock    an impact ring: a crisp thin ring with short ticks thrown outward                         128x128
    E523 crack    cracks running out of one point (the ground under a heavy landing)                        128x128
    E524 coin     the Bridge Troll's toll coin                                                              32x32
    E525 shard    a sliver (metal, bone, glass)                                                             32x32
    E526 spore    a hollow fungus spore                                                                     32x32
    E527 parity   the twin mark of the Parity Gauntlets: two half rings facing each other                   128x128
    E528 verdict  the Judgment seal: a ring of ticks round a blade pointing down                            128x128
    E529 swirl    an accretion swirl: three arms winding into a bright rim round an empty middle            256x256
    E52A ember    a small tongue of fire                                                                    32x32
    E52B pop      a ring of small dots thrown out of a point (a spore pod bursting)                         64x64
    E52C cleave, mirrored (the back of E520)                                                                256x256
"""
import math
import os
import sys

import numpy as np
from PIL import Image

STEPS = (255, 200, 140, 80, 36)


def bands(t):
    """Intensity 0..1 (array) -> the flat alpha bands of the vfx glyphs."""
    t = np.clip(t, 0.0, 1.0)
    out = np.zeros(t.shape, dtype=np.uint8)
    n = len(STEPS)
    for i in range(n - 1, -1, -1):
        out[t >= 1.0 - (i + 1) / n] = STEPS[i]
    out[t <= 0.0] = 0
    return out


def image(alpha):
    """The game takes a bitmap glyph's width from its last column that is not empty and centres the text by it, so
    art that stops short of the right edge would sit off centre. One texel of alpha 1 in the last column (the text
    shader drops anything below a tenth) pins the width to the whole image."""
    h, w = alpha.shape
    px = np.zeros((h, w, 4), dtype=np.uint8)
    px[..., :3] = 255
    px[..., 3] = alpha
    px[h // 2, w - 1, 3] = max(1, int(px[h // 2, w - 1, 3]))
    return Image.fromarray(px, 'RGBA')


def mirrored(draw):
    """The same art seen from behind (text is drawn on one side only: the back of a flat effect is a second display
    turned round, and for art that is not symmetric it needs the mirror image to lie on the same spot)."""
    return lambda: image(np.array(draw())[:, ::-1, 3])


def grid(w, h):
    """Pixel centres as coordinates -1..1 (x right, y up), keeping the aspect: the short side spans -1..1."""
    k = min(w, h) / 2.0
    xs = (np.arange(w) + 0.5 - w / 2.0) / k
    ys = -(np.arange(h) + 0.5 - h / 2.0) / k
    return np.meshgrid(xs, ys)


def seg(x, y, ax, ay, bx, by):
    """Distance to the segment a-b and the position along it (0 at a, 1 at b)."""
    dx, dy = bx - ax, by - ay
    t = np.clip(((x - ax) * dx + (y - ay) * dy) / (dx * dx + dy * dy), 0.0, 1.0)
    return np.hypot(x - (ax + t * dx), y - (ay + t * dy)), t


# ------------------------------------------------------------------------------------------------ the glyphs
def cleave():
    """Leading end at the top right going clockwise is not needed: the arc runs counter-clockwise from -75 degrees
    (the thin tail) to +75 degrees (the head), so a swing turns the display counter-clockwise in its own plane."""
    x, y = grid(256, 256)
    r = np.hypot(x, y)
    a = np.degrees(np.arctan2(y, x))
    u = (a + 75.0) / 150.0                              # 0 tail .. 1 head
    inside = (u >= 0.0) & (u <= 1.0)
    u = np.clip(u, 0.0, 1.0)
    outer = 0.94
    thick = 0.03 + 0.30 * u ** 1.7                     # the blade's wake widens toward the head
    depth = (outer - r) / thick                        # 0 at the cutting edge, 1 at the inner rim
    body = (depth >= 0.0) & (depth <= 1.0) & inside
    glow = (0.25 + 0.75 * u ** 0.8) * (1.0 - depth * 0.85)
    edge = (depth >= 0.0) & (depth <= 0.16 + 0.10 * u) & inside
    t = np.where(body, glow, 0.0)
    t = np.where(edge, np.maximum(t, 0.55 + 0.45 * u), t)
    # round the head off and let the wake tear into streaks at the tail
    head = np.hypot(x - outer * math.cos(math.radians(75)) * 0.84, y - outer * math.sin(math.radians(75)) * 0.84)
    t = np.where((a > 75.0) & (head < 0.155) & (r <= outer), 0.8, t)
    streaks = (np.sin(r * 95.0) > 0.25) | (u > 0.45)
    t = np.where(streaks, t, t * 0.35)
    # two after-images further in
    for rad, lo, k in ((0.56, 0.35, 0.5), (0.44, 0.55, 0.32)):
        ring = (np.abs(r - rad) < 0.012 + 0.012 * u) & inside & (u > lo)
        t = np.where(ring, np.maximum(t, k * (u - lo) / (1.0 - lo) + 0.22), t)
    return image(bands(t))


def gash():
    x, y = grid(256, 64)                                # x spans -4..4, y -1..1
    x = x / 4.0                                         # -1..1 along the cut
    half = 0.62 * (1.0 - np.abs(x) ** 1.6)              # the lens
    half = np.clip(half, 0.0, None)
    d = np.abs(y) / np.maximum(half, 1e-6)
    t = np.where((d <= 1.0) & (half > 0.0), (1.0 - d * 0.9) * (0.55 + 0.45 * (1.0 - np.abs(x))), 0.0)
    core = np.abs(y) <= 0.10 * (1.0 - np.abs(x) ** 2.2)
    t = np.where(core & (np.abs(x) < 0.98), 1.0, t)
    # splinters leaving the cut at a slant
    rng = np.random.default_rng(521)
    for _ in range(9):
        sx = rng.uniform(-0.7, 0.7)
        side = rng.choice((-1.0, 1.0))
        length = rng.uniform(0.25, 0.55)
        ax, ay = sx * 4.0, side * 0.25
        bx, by = ax + rng.uniform(0.25, 0.6) * (1 if sx > 0 else -1), side * (0.25 + length)
        dist, along = seg(x * 4.0, y, ax, ay, bx, by)
        t = np.where(dist < 0.035 * (1.0 - along) + 0.012, np.maximum(t, 0.75 - 0.5 * along), t)
    return image(bands(t))


def shock():
    x, y = grid(128, 128)
    r = np.hypot(x, y)
    a = np.arctan2(y, x)
    t = np.where(np.abs(r - 0.70) < 0.035, 1.0, 0.0)
    t = np.where((r < 0.70) & (r > 0.52), np.maximum(t, (r - 0.52) / 0.18 * 0.5), t)      # pressure inside the ring
    spokes = 14
    k = np.abs(((a / (2 * math.pi) * spokes) % 1.0) - 0.5) * 2.0                          # 1 on a spoke line
    tick = (k > 0.86) & (r > 0.76) & (r < 0.97)
    t = np.where(tick, np.maximum(t, (0.97 - r) / 0.21 * 0.9 + 0.2), t)
    return image(bands(t))


def crack():
    x, y = grid(128, 128)
    t = np.zeros(x.shape)
    rng = np.random.default_rng(523)

    def run(px, py, ang, length, width, depth):
        nonlocal t
        steps = max(2, int(length / 0.09))
        for i in range(steps):
            ang2 = ang + rng.uniform(-0.55, 0.55)
            qx, qy = px + math.cos(ang2) * length / steps, py + math.sin(ang2) * length / steps
            f = i / steps
            dist, _ = seg(x, y, px, py, qx, qy)
            w = width * (1.0 - f * 0.8)
            t = np.where(dist < w, np.maximum(t, 1.0 - f * 0.55), t)
            t = np.where((dist >= w) & (dist < w * 2.4), np.maximum(t, 0.38 - f * 0.2), t)
            if depth > 0 and rng.random() < 0.34:
                run(qx, qy, ang2 + rng.choice((-1, 1)) * rng.uniform(0.5, 1.0), length * (1 - f) * 0.55, w * 0.7, depth - 1)
            px, py = qx, qy

    n = 7
    for i in range(n):
        run(0.0, 0.0, 2 * math.pi * i / n + rng.uniform(-0.25, 0.25), rng.uniform(0.62, 0.92), 0.04, 2)
    r = np.hypot(x, y)
    t = np.where(r < 0.10, 1.0, t)
    t = np.where(r > 0.98, 0.0, t)
    return image(bands(t))


def coin():
    x, y = grid(32, 32)
    r = np.hypot(x, y)
    t = np.where(r <= 0.86, 0.62, 0.0)
    t = np.where((r <= 0.86) & (r > 0.66), 1.0, t)                       # the rim
    arch = (np.abs(np.hypot(x, y + 0.18) - 0.36) < 0.09) & (y > -0.18)     # a bridge arch, struck into the face
    t = np.where(arch, 1.0, t)
    t = np.where((np.abs(y + 0.25) < 0.07) & (np.abs(x) < 0.46), 1.0, t)
    return image(bands(t))


def shard():
    x, y = grid(32, 32)
    # a kite: long point up right, short point down left
    u = (x + y) / math.sqrt(2)          # along
    v = (x - y) / math.sqrt(2)          # across
    half = np.where(u > -0.2, 0.26 * (1.0 - (u + 0.2) / 1.25), 0.26 * (1.0 + (u + 0.2) / 0.55))
    ok = (np.abs(v) <= half) & (half > 0)
    t = np.where(ok, 0.62, 0.0)
    t = np.where(ok & (v > 0.02), 1.0, t)                                 # one lit face
    return image(bands(t))


def spore():
    x, y = grid(32, 32)
    r = np.hypot(x, y)
    t = np.where(np.abs(r - 0.56) < 0.17, 1.0, 0.0)
    t = np.where(r < 0.2, 0.75, t)
    t = np.where((r >= 0.73) & (r < 0.95), 0.3, t)
    return image(bands(t))


def parity():
    x, y = grid(128, 128)
    t = np.zeros(x.shape)
    for side in (-1.0, 1.0):
        cx = side * 0.10
        r = np.hypot(x - cx, y)
        half = (x - cx) * side > 0.10                       # each half ring opens toward the other
        ring = (np.abs(r - 0.66) < 0.055) & half
        t = np.where(ring, 1.0, t)
        halo = (np.abs(r - 0.66) < 0.12) & half
        t = np.where(halo & ~ring, np.maximum(t, 0.42), t)
        inner = (np.abs(r - 0.42) < 0.03) & half
        t = np.where(inner, np.maximum(t, 0.7), t)
        dot = np.hypot(x - side * 0.26, y) < 0.085
        t = np.where(dot, 1.0, t)
    bar = (np.abs(x) < 0.022) & (np.abs(y) < 0.86)
    t = np.where(bar, np.maximum(t, 0.55), t)
    return image(bands(t))


def verdict():
    x, y = grid(128, 128)
    r = np.hypot(x, y)
    a = np.arctan2(y, x)
    t = np.where(np.abs(r - 0.90) < 0.03, 1.0, 0.0)
    t = np.where(np.abs(r - 0.74) < 0.018, np.maximum(t, 0.7), t)
    n = 24
    k = np.abs(((a / (2 * math.pi) * n) % 1.0) - 0.5) * 2.0
    t = np.where((k > 0.8) & (r > 0.76) & (r < 0.88), 1.0, t)
    # the blade: a long point down, a guard, a short grip up
    blade = (np.abs(x) <= 0.085 * np.clip((y + 0.62) / 0.5, 0.0, 1.0)) & (y > -0.62) & (y < 0.22)
    t = np.where(blade, 1.0, t)
    t = np.where((np.abs(y - 0.24) < 0.045) & (np.abs(x) < 0.30), 1.0, t)
    t = np.where((np.abs(x) < 0.04) & (y >= 0.24) & (y < 0.50), 1.0, t)
    t = np.where(np.hypot(x, y - 0.55) < 0.07, 1.0, t)
    # the two pans of the scales
    for side in (-1.0, 1.0):
        pan = (np.abs(np.hypot(x - side * 0.42, y + 0.02) - 0.16) < 0.028) & (y < -0.02)
        t = np.where(pan, np.maximum(t, 0.85), t)
        dist, _ = seg(x, y, side * 0.30, 0.24, side * 0.42, -0.02)
        t = np.where(dist < 0.016, np.maximum(t, 0.6), t)
    return image(bands(t))


def swirl():
    x, y = grid(256, 256)
    r = np.hypot(x, y)
    a = np.arctan2(y, x)
    t = np.zeros(x.shape)
    arms = 3
    wind = 2.6                                              # how far an arm winds on its way in
    phase = a + wind * np.log(np.maximum(r, 1e-3) / 0.98)
    k = np.abs(((phase / (2 * math.pi) * arms) % 1.0) - 0.5) * 2.0      # 1 on an arm's ridge
    width = 0.30 + 0.45 * (1.0 - r)
    arm = np.clip((k - (1.0 - width)) / width, 0.0, 1.0)
    fall = np.clip((0.98 - r) / 0.78, 0.0, 1.0)
    t = arm * (0.25 + 0.75 * fall)
    t = np.where((r > 0.98) | (r < 0.20), 0.0, t)
    t = np.where(np.abs(r - 0.215) < 0.02, 1.0, t)          # the bright rim round the empty middle
    t = np.where((r >= 0.235) & (r < 0.30), np.maximum(t, 0.7 * (0.30 - r) / 0.065 + 0.2), t)
    return image(bands(t))


def ember():
    x, y = grid(32, 32)
    # a teardrop: round below, pointed above, leaning a little
    xx = x - 0.12 * (y + 0.2)
    half = np.where(y < -0.2, np.sqrt(np.clip(0.36 - (y + 0.2) ** 2, 0.0, None)),
                    0.6 * np.clip(1.0 - (y + 0.2) / 1.1, 0.0, 1.0) ** 1.3)
    ok = (np.abs(xx) <= half) & (y > -0.82)
    t = np.where(ok, 0.62, 0.0)
    t = np.where(ok & (np.abs(xx) <= half * 0.45) & (y < 0.35), 1.0, t)
    return image(bands(t))


def pop():
    x, y = grid(64, 64)
    r = np.hypot(x, y)
    t = np.where(r < 0.13, 1.0, 0.0)
    for i in range(8):
        ang = 2 * math.pi * i / 8 + 0.2
        rad = 0.62 if i % 2 == 0 else 0.80
        size = 0.11 if i % 2 == 0 else 0.075
        d = np.hypot(x - math.cos(ang) * rad, y - math.sin(ang) * rad)
        t = np.where(d < size, 1.0, t)
        t = np.where((d >= size) & (d < size * 1.7), np.maximum(t, 0.4), t)
        dist, along = seg(x, y, math.cos(ang) * 0.2, math.sin(ang) * 0.2, math.cos(ang) * (rad - size), math.sin(ang) * (rad - size))
        t = np.where(dist < 0.022, np.maximum(t, 0.3 + 0.3 * along), t)
    return image(bands(t))


WEAPON = [
    ('\ue520', 'w_cleave', cleave),
    ('\ue521', 'w_gash', gash),
    ('\ue522', 'w_shock', shock),
    ('\ue523', 'w_crack', crack),
    ('\ue524', 'w_coin', coin),
    ('\ue525', 'w_shard', shard),
    ('\ue526', 'w_spore', spore),
    ('\ue527', 'w_parity', parity),
    ('\ue528', 'w_verdict', verdict),
    ('\ue529', 'w_swirl', swirl),
    ('\ue52a', 'w_ember', ember),
    ('\ue52b', 'w_pop', pop),
    ('\ue52c', 'w_cleave_m', mirrored(cleave)),
]


def preview(out):
    os.makedirs(out, exist_ok=True)
    tints = [(255, 196, 70), (255, 196, 70), (255, 236, 190), (150, 105, 35), (255, 196, 70), (220, 220, 230),
             (20, 210, 190), (111, 231, 255), (255, 205, 90), (170, 110, 255), (255, 122, 46), (150, 255, 230),
             (255, 196, 70)]
    cell = 264
    cols = 4
    rows = (len(WEAPON) + cols - 1) // cols
    sheet = Image.new('RGBA', (cell * cols, cell * rows), (24, 26, 36, 255))
    for i, (_ch, _name, draw) in enumerate(WEAPON):
        im = draw()
        k = min(248 / im.width, 248 / im.height)
        im = im.resize((max(1, int(im.width * k)), max(1, int(im.height * k))), Image.NEAREST)
        px = np.array(im)
        px[..., 0], px[..., 1], px[..., 2] = tints[i]
        im = Image.fromarray(px, 'RGBA')
        x = (i % cols) * cell + (cell - im.width) // 2
        y = (i // cols) * cell + (cell - im.height) // 2
        sheet.alpha_composite(im, (x, y))
    path = os.path.join(out, 'weapon_fx.png')
    sheet.save(path)
    print(path, sheet.size)


if __name__ == '__main__':
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    preview(sys.argv[1])
