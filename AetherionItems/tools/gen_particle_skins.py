#!/usr/bin/env python3
"""Our own look for the few vanilla particles the client draws by itself (2026-12-13).

    python gen_particle_skins.py     # writes ../resourcepack/assets/minecraft/textures/particle/*.png

The server sends no vanilla particle any more (Core ParticleDiet, Vfx.particle draws our own art). A handful the
game still draws on its own, without a packet: the stars of the own critical hits, torch flames and smoke, real
campfire smoke. The pack can only repaint those sprites, so they are painted in the same pixel language as our vfx
glyphs: flat alpha steps, soft lobed puffs, a four-point twinkle. 8 x 8 like the game's own particle sprites.

    critical_hit, enchanted_hit   the own crit stars (the game tints them)
    generic_0..7                  smoke and poof puffs, big to small over their life (the game tints them)
    big_smoke_0..11               campfire smoke: twelve lobed puffs, one picked at random per puff
    flame                         a torch's flame tongue
"""
import math
import os
import random

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.normpath(os.path.join(HERE, '..', 'resourcepack', 'assets', 'minecraft', 'textures', 'particle'))
N = 8


def blank():
    return Image.new('RGBA', (N, N), (255, 255, 255, 0))


def step(t):
    """0..1 -> one of the flat alpha steps of the vfx glyphs"""
    return 255 if t > 0.62 else 200 if t > 0.42 else 140 if t > 0.24 else 80 if t > 0.1 else 0


def twinkle(diagonal):
    im = blank()
    c = 3.5
    for y in range(N):
        for x in range(N):
            dx, dy = abs(x - c), abs(y - c)
            arm = max(0.0, 1.0 - dx / 4.0) if dy < 0.6 else max(0.0, 1.0 - dy / 4.0) if dx < 0.6 else 0.0
            if diagonal and abs(dx - dy) < 0.6 and dx < 2.6:
                arm = max(arm, 0.45 - dx * 0.1)
            if dx < 1 and dy < 1:
                arm = 1.0
            a = step(arm)
            if a:
                im.putpixel((x, y), (255, 255, 255, a))
    return im


def puff(scale, rnd, grey=255, lobes=3):
    im = blank()
    blobs = [(3.5 + rnd.uniform(-0.6, 0.6), 4.0 + rnd.uniform(-0.4, 0.6), 3.4 * scale)]
    for _ in range(lobes - 1):
        a = rnd.uniform(math.pi * 1.0, math.pi * 2.0)       # lobes sit on the upper half
        r = 1.6 * scale
        blobs.append((3.5 + math.cos(a) * r, 3.8 + math.sin(a) * r, 2.3 * scale))
    for y in range(N):
        for x in range(N):
            best = 0.0
            for cx, cy, r in blobs:
                if r <= 0:
                    continue
                d = math.hypot(x + 0.5 - cx - 0.5, y + 0.5 - cy - 0.5) / r
                best = max(best, 1.0 - d)
            a = step(best * 1.4)
            if a:
                # lit from above, a step darker at the foot
                shade = grey if y < 4 else int(grey * 0.86)
                im.putpixel((x, y), (shade, shade, shade, a))
    return im


FLAME = (
    '........',
    '...o....',
    '...oo...',
    '..oOOo..',
    '..oOOo..',
    '.oOYYOo.',
    '.oOYYOo.',
    '..oYYo..',
)
FLAME_INK = {'o': (226, 96, 42, 200), 'O': (255, 156, 64, 255), 'Y': (255, 236, 158, 255)}


def flame():
    """a tongue drawn by hand: a leaning tip, an orange body, a pale core in the belly"""
    im = blank()
    for y, row in enumerate(FLAME):
        for x, ch in enumerate(row):
            if ch in FLAME_INK:
                im.putpixel((x, y), FLAME_INK[ch])
    return im


def main():
    os.makedirs(OUT, exist_ok=True)
    twinkle(False).save(os.path.join(OUT, 'critical_hit.png'))
    twinkle(True).save(os.path.join(OUT, 'enchanted_hit.png'))
    rnd = random.Random(13)
    for k in range(8):
        puff(1.0 - k * 0.1, rnd, lobes=3 if k < 5 else 1).save(os.path.join(OUT, 'generic_%d.png' % k))
    rnd = random.Random(31)
    for k in range(12):
        puff(rnd.uniform(0.85, 1.05), rnd, grey=214, lobes=rnd.choice((3, 4))).save(os.path.join(OUT, 'big_smoke_%d.png' % k))
    flame().save(os.path.join(OUT, 'flame.png'))
    print('particle skins: 23 sprites')


if __name__ == '__main__':
    main()
