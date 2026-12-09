#!/usr/bin/env python3
"""The beam of a real beacon, in our own look (Robb 2026-12-09: "die Strahlen von den Beacons durch was eigenes").

The game draws a beacon's beam itself, from `textures/entity/beacon_beam.png`: a solid inner beam (0.4 blocks wide,
the texture once round each side and repeated every 0.4 blocks up, running upwards, tinted by the glass over the
beacon) and a faint outer glow from the same texture. A server cannot draw it another way, but the pack can paint
it: pale moon light with fine threads winding up it, so the four sides together read as a slow helix. The texture
stays fully solid like the vanilla one, so shaders that draw the beam themselves treat it the same.

  python3 gen_beacon_beam.py            writes resourcepack/assets/minecraft/textures/entity/beacon_beam.png
"""
import math
import os

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', 'resourcepack', 'assets', 'minecraft', 'textures', 'entity', 'beacon_beam.png')
SIZE = 32


def _mix(a, b, t):
    return tuple(int(round(a[i] * (1 - t) + b[i] * t)) for i in range(3))


def paint():
    img = Image.new('RGBA', (SIZE, SIZE))
    px = img.load()
    body = (214, 232, 248)          # moon light; white glass leaves it as painted, coloured glass tints it
    core = (255, 255, 255)
    deep = (150, 186, 226)
    for y in range(SIZE):
        for x in range(SIZE):
            # three steep threads (three texture heights per width): they meet their own ends on every side
            t = 0.0
            for shift, width, strength in ((0, 5.0, 0.62), (11, 3.0, 0.36), (21, 2.4, 0.26)):
                d = (3 * x + y + shift) % SIZE
                d = min(d, SIZE - d)
                t = max(t, strength * max(0.0, 1.0 - d / width))
            # the sides' edges a touch deeper, so the square beam reads round
            edge = abs((x + 0.5) / SIZE * 2.0 - 1.0) ** 3
            c = _mix(body, deep, 0.55 * edge)
            c = _mix(c, core, t)
            # a slow breath along the height (two soft bands per repeat)
            breath = 0.5 + 0.5 * math.sin(2.0 * math.pi * (y / SIZE) * 2.0)
            c = _mix(c, deep, 0.10 * breath * (1.0 - t))
            px[x, y] = c + (255,)
    return img


def main():
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    paint().save(OUT)
    print('wrote', os.path.normpath(OUT))


if __name__ == '__main__':
    main()
