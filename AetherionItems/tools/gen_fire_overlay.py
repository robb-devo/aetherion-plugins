#!/usr/bin/env python3
"""The flames a burning player sees on the own screen, small and soft (Robb 2026-12-09: "die flammen sind viel zu
nervig ... gern nur unten, leichte smoothe flammen, nicht so penetrant ueber den halben screen").

In 1.21.1 the game draws the burning overlay from `textures/block/fire_1.png` (an animated strip, 16 px wide): two
tilted quads one block wide in front of the camera, shifted down. Only the top ~55 % of the texture (rows 0 to 8 of
16) is ever on screen, and everything in it covers the lower three quarters of the view in vanilla. This strip keeps
the screen part clear above row 5 and puts low, soft tongues in rows 5 to 8, so the flames lie along the bottom edge
of the screen (a tenth to a third of its height, flickering); rows 9 to 15 are off screen in the overlay and stay a
solid warm body, so the same texture still reads as fire where the game draws it elsewhere (burning mobs, the
alternate side of a fire block). The frames loop seamlessly and the .mcmeta interpolates them for a smooth flicker.

  python3 gen_fire_overlay.py     writes resourcepack/assets/minecraft/textures/block/fire_1.png (+ .mcmeta)
"""
import json
import math
import os

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', 'resourcepack', 'assets', 'minecraft', 'textures', 'block')
SIZE = 16
FRAMES = 16
MAX_ALPHA = 0.6


def _mix(a, b, t):
    return tuple(int(round(a[i] * (1 - t) + b[i] * t)) for i in range(3))


def _smooth(t):
    t = max(0.0, min(1.0, t))
    return t * t * (3 - 2 * t)


def paint():
    tip = (232, 96, 34)
    mid = (255, 156, 44)
    base = (255, 214, 92)
    sheet = Image.new('RGBA', (SIZE, SIZE * FRAMES))
    for f in range(FRAMES):
        phase = 2 * math.pi * f / FRAMES
        frame = Image.new('RGBA', (SIZE, SIZE))
        px = frame.load()
        for x in range(SIZE):
            # where this column's flame ends: rows 6.8 to 8.4 (8.8 is the screen's bottom edge in the overlay). Lower
            # and calmer since 2026-12-10 (Robb: "besser, aber cleaner und ein bisschen kleiner"): two slow waves, no
            # third one that made the edge ragged
            top = 7.6 + 0.55 * math.sin(phase + x * 0.8) + 0.25 * math.sin(2 * phase + x * 1.5 + 1.0)
            for y in range(SIZE):
                depth = y + 1.0 - top          # rows of flame between this pixel's lower edge and the tip
                if depth <= 0:
                    continue
                cover = min(1.0, depth)        # the tip pixel is only partly flame
                grow = _smooth(depth / 3.0)
                color = _mix(tip, mid, _smooth(depth / 1.8))
                color = _mix(color, base, _smooth((depth - 1.8) / 3.0))
                alpha = MAX_ALPHA * (0.35 + 0.65 * grow) * cover
                px[x, y] = color + (int(round(255 * alpha)),)
        sheet.paste(frame, (0, f * SIZE))
    return sheet


def main():
    os.makedirs(OUT, exist_ok=True)
    paint().save(os.path.join(OUT, 'fire_1.png'), optimize=True)
    with open(os.path.join(OUT, 'fire_1.png.mcmeta'), 'w', encoding='utf-8', newline='\n') as f:
        json.dump({'animation': {'frametime': 2, 'interpolate': True}}, f, separators=(',', ':'))
    print('wrote', os.path.normpath(os.path.join(OUT, 'fire_1.png')))


if __name__ == '__main__':
    main()
