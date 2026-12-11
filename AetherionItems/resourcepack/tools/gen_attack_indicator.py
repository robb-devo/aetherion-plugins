#!/usr/bin/env python3
"""The game's own attack indicator, redrawn in the HUD's hand (Robb 2026-12-10: "können wir den vanilla pfeil, der
quasi den refresh angibt ... um texturieren, quasi, bissl nicer machen, und dann unseren kreis weg").

The client still draws it where and when it always does (under the crosshair, or beside the hotbar when the player
chose that in the options): a slim bar that fills while the swing recharges, and a small gilded star once a full
swing would land. Only the pictures are ours; the sizes are the game's.

    python gen_attack_indicator.py
"""
import os

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.normpath(os.path.join(HERE, '..', 'assets', 'minecraft', 'textures', 'gui', 'sprites', 'hud'))

RIM = (18, 12, 28, 215)          # the plates' dark violet rim
GLASS = (46, 34, 70, 150)        # their violet glass
GOLD_LO = (196, 140, 62, 255)
GOLD_HI = (255, 226, 150, 255)
SHINE = (255, 248, 222, 255)


def mix(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(4))


def bar(fill):
    """16 x 4: a pill with a rim; `fill` paints the inside gold (the progress sprite) or glass (the background)."""
    im = Image.new('RGBA', (16, 4), (0, 0, 0, 0))
    px = im.load()
    for x in range(16):
        for y in range(4):
            corner = (x in (0, 15)) and (y in (0, 3))
            if corner:
                continue
            edge = x in (0, 15) or y in (0, 3)
            if edge:
                px[x, y] = RIM
            elif fill:
                px[x, y] = mix(GOLD_LO, GOLD_HI, x / 15.0) if y == 2 else mix(GOLD_HI, SHINE, x / 15.0)
            else:
                px[x, y] = GLASS
    return im


def star():
    """16 x 16: a small four-pointed gilded star with a dark rim, the sign that a full swing lands."""
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    px = im.load()
    c = 7.5
    inside = set()
    for x in range(16):
        for y in range(16):
            dx, dy = abs(x - c), abs(y - c)
            # four tapered points (6.5 long) round a small diamond
            arm_v = dy <= 7.0 and dx <= 1.6 * (1.0 - dy / 7.6) + 0.5
            arm_h = dx <= 7.0 and dy <= 1.6 * (1.0 - dx / 7.6) + 0.5
            if arm_v or arm_h or dx + dy <= 3.0:
                inside.add((x, y))
    for x, y in inside:
        d = (abs(x - c) + abs(y - c)) / 7.5
        px[x, y] = mix(SHINE, GOLD_LO, min(1.0, d * 1.1))
    for x in range(16):
        for y in range(16):
            if (x, y) in inside:
                continue
            if any((x + ox, y + oy) in inside for ox, oy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                px[x, y] = RIM
    return im


def hotbar(fill):
    """18 x 18 beside the hotbar: a framed tile; the progress sprite is drawn from the bottom up by the game."""
    im = Image.new('RGBA', (18, 18), (0, 0, 0, 0))
    px = im.load()
    for x in range(1, 17):
        for y in range(1, 17):
            corner = (x in (1, 16)) and (y in (1, 16))
            if corner:
                continue
            edge = x in (1, 16) or y in (1, 16)
            if edge:
                px[x, y] = RIM
            elif fill:
                px[x, y] = mix(GOLD_HI, GOLD_LO, (y - 2) / 13.0)
            else:
                px[x, y] = GLASS
    return im


def main():
    os.makedirs(OUT, exist_ok=True)
    bar(False).save(os.path.join(OUT, 'crosshair_attack_indicator_background.png'))
    bar(True).save(os.path.join(OUT, 'crosshair_attack_indicator_progress.png'))
    star().save(os.path.join(OUT, 'crosshair_attack_indicator_full.png'))
    hotbar(False).save(os.path.join(OUT, 'hotbar_attack_indicator_background.png'))
    hotbar(True).save(os.path.join(OUT, 'hotbar_attack_indicator_progress.png'))
    print('wrote the attack indicator: 5 sprites')


if __name__ == '__main__':
    main()
