#!/usr/bin/env python3
"""Lullveins items with their own look (2026-12-04): the Lull Drill.

    python gen_lull_items.py [preview.png]

Writes assets/aetherion/models/item/lull/*.json and assets/aetherion/textures/item/lull/*.png under
AetherionItems/resourcepack, and the CustomModelData entry for minecraft:netherite_pickaxe into gui_icons.json
(build_served_pack.py merges it into the served pack). The code is mirrored in
de.aetherion.mining.lullveins.LullItems#CMD_DRILL.

The drill is a 32 px sprite held like a pickaxe (grip bottom left, bit top right): grip, copper collar, a steel
motor housing with a violet resonance window, the tank under it, and a spiral bit with a pale tip. Head, motor and
tank are the three parts Gorm upgrades, so all three can be seen.
"""
import json
import os
import sys

import numpy as np
from PIL import Image

from px_art import COPPER, STEEL, TEAL, VIOLET, Px, grow, hx, mix, ramp

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.normpath(os.path.join(HERE, '..', 'resourcepack', 'assets', 'aetherion'))
MODELS = os.path.join(PACK, 'models', 'item', 'lull')
TEX = os.path.join(PACK, 'textures', 'item', 'lull')
MATERIAL = 'netherite_pickaxe'
NS = 'aetherion:item/lull/'
CODES = {'drill': 8601}

GRIP = ramp('#120c12', '#24181e', '#3a2a2c', '#54403a', '#77604e', '#a08a6c')
BIT = ramp('#151424', '#34364e', '#5a6482', '#93a2c0', '#cfdcee', '#ffffff')
OUT = hx('#0a090e')
N = 32


def drill():
    p = Px(N, N)
    g = p.g
    # t runs along the tool from the pommel (0) to the tip (~25), u across it (0 on the axis, + = lower right)
    t = ((g.x - 4.0) + (28.0 - g.y)) / 2.0
    u = (g.x + g.y - 32.0) / 2.0

    def part(t0, t1, half, off=0.0):
        return (t >= t0) & (t < t1) & (np.abs(u - off) <= half)

    grip = part(1.2, 6.2, 1.5)
    p.shade(grip, GRIP)
    p.put(grip & (np.mod(np.floor(t * 1.2), 2) == 0) & (np.abs(u) < 1.2), GRIP[2])
    p.shade(part(0.0, 1.4, 2.1), COPPER, soft=True)

    tank = part(8.6, 12.6, 1.5, 4.9)
    p.shade(tank, TEAL)
    p.put(tank & (t > 9.4) & (t < 11.8) & (np.abs(u - 4.6) < 0.6), TEAL[5])
    p.put(part(12.2, 13.4, 0.8, 4.2), STEEL[2])

    body = part(7.4, 13.6, 3.6)
    p.shade(body, STEEL)
    p.put(body & (u < -2.2) & (t > 8.2) & (t < 12.8), STEEL[4])
    window = (t - 10.5) ** 2 + (u + 0.2) ** 2 <= 2.3 ** 2
    p.put(window, VIOLET[1])
    core = (t - 10.5) ** 2 + (u + 0.2) ** 2 <= 1.6 ** 2
    p.put(core, VIOLET[3])
    p.put(core & (u < -0.2) & (t > 10.2), VIOLET[4])
    p.put((t - 11.0) ** 2 + (u + 0.9) ** 2 <= 0.5, VIOLET[5])

    p.shade(part(6.2, 7.4, 3.0), COPPER)
    p.shade(part(13.6, 14.9, 4.1), COPPER)

    half = np.clip(3.5 * (24.8 - t) / 9.9, 0.0, 3.5)
    bit = (t >= 14.9) & (t < 24.8) & (np.abs(u) <= half + 0.25)
    p.put(bit, BIT[3])
    p.put(bit & (u < -half * 0.35), BIT[4])
    p.put(bit & (u > half * 0.45), BIT[2])
    groove = bit & (np.mod(t * 1.15 + u * 0.95, 2.6) < 0.95)
    p.put(groove, BIT[1])
    p.put(groove & (u < -half * 0.35), BIT[2])
    tip = bit & (t > 22.2)
    p.put(tip, mix(VIOLET[4], BIT[5], 0.45))
    p.put(bit & (t > 23.6), BIT[5])

    solid = p.solid()
    p.put(grow(solid) & ~solid, mix(VIOLET[0], OUT, 0.45))
    return p.image()


ITEMS = {'drill': drill}


def main(preview=None):
    os.makedirs(MODELS, exist_ok=True)
    os.makedirs(TEX, exist_ok=True)
    images = {}
    for name, fn in ITEMS.items():
        im = fn()
        images[name] = im
        im.save(os.path.join(TEX, name + '.png'), optimize=True)
        with open(os.path.join(MODELS, name + '.json'), 'w', encoding='utf-8', newline='\n') as f:
            json.dump({'parent': 'minecraft:item/handheld', 'textures': {'layer0': NS + name}}, f, indent=2)
            f.write('\n')
    icons_path = os.path.join(HERE, 'gui_icons.json')
    with open(icons_path, encoding='utf-8') as f:
        icons = json.load(f)
    icons[MATERIAL] = [[code, NS + name] for name, code in sorted(CODES.items(), key=lambda kv: kv[1])]
    with open(icons_path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(icons, f, indent=2, sort_keys=True)
        f.write('\n')
    if preview:
        k = 12
        sheet = Image.new('RGBA', (len(images) * N * k * 2, N * k), (44, 42, 55, 255))
        for i, im in enumerate(images.values()):
            sheet.alpha_composite(im.resize((N * k, N * k), Image.NEAREST), (i * 2 * N * k, 0))
            light = Image.new('RGBA', (N * k, N * k), (139, 139, 139, 255))
            light.alpha_composite(im.resize((N * k, N * k), Image.NEAREST))
            sheet.alpha_composite(light, (i * 2 * N * k + N * k, 0))
        sheet.save(preview)
    print('wrote %d lull items, %d codes on %s' % (len(images), len(CODES), MATERIAL))


if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) > 1 else None)
