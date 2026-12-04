#!/usr/bin/env python3
"""Quest items with their own look (2026-12-04): Temper's Iron Horseshoes.

    python gen_quest_items.py [preview.png]

Writes assets/aetherion/models/item/quest/*.json and assets/aetherion/textures/item/quest/*.png under
AetherionItems/resourcepack, and the CustomModelData entry for minecraft:iron_nugget into gui_icons.json
(build_served_pack.py merges it into the served pack). The code is mirrored in
de.aetherion.quests.listener.MountChain#CMD_SHOES.

The horseshoes are a 32 px sprite: one shoe stands for the set, upright with its opening down, forged iron with
three nail holes a side and heel calks.
"""
import json
import os
import sys

import numpy as np
from PIL import Image

from px_art import Px, grow, hx, ramp

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.normpath(os.path.join(HERE, '..', 'resourcepack', 'assets', 'aetherion'))
MODELS = os.path.join(PACK, 'models', 'item', 'quest')
TEX = os.path.join(PACK, 'textures', 'item', 'quest')
MATERIAL = 'iron_nugget'
NS = 'aetherion:item/quest/'
CODES = {'horseshoes': 8611}

IRON = ramp('#16141c', '#33323e', '#575866', '#8a8c9a', '#bfc3cf', '#f2f4fa')
OUT = hx('#0a090e')
N = 32


def horseshoes():
    """One shoe stands for the set: arch up, opening down, three nail holes a side, heel calks."""
    p = Px(N, N)
    g = p.g
    x = g.x - 16.0
    y = g.y - 14.6
    # the band: an arch over y < 0, two branches that close in a little towards the heels
    rx_out, ry_out, rx_in, ry_in = 11.4, 11.4, 7.0, 7.3
    arch = (y <= 0) & ((x / rx_out) ** 2 + (y / ry_out) ** 2 <= 1.0) & ((x / rx_in) ** 2 + (y / ry_in) ** 2 > 1.0)
    pinch = np.clip(y, 0.0, 11.0) * 0.2
    legs = (y > 0) & (y <= 9.6) & (np.abs(x) <= rx_out - pinch) & (np.abs(x) > rx_in - pinch * 0.45)
    # heel calks: the ends a touch wider and squared off
    calk = (y > 8.0) & (y <= 11.2) & (np.abs(x) <= rx_out - pinch + 0.9) & (np.abs(x) > rx_in - pinch * 0.45 - 0.7)
    whole = arch | legs | calk
    p.shade(whole, IRON)
    # the inner edge of the band catches no light
    inner = whole & ~calk & (((x / (rx_in + 1.1)) ** 2 + (np.minimum(y, 0.0) / (ry_in + 1.1)) ** 2) <= 1.0)
    p.put(inner & (x > 0), IRON[1])
    p.put(inner & (x <= 0), IRON[2])
    # nail holes down the middle of the band, three a side
    mx, my = (rx_out + rx_in) / 2.0 + 0.2, (ry_out + ry_in) / 2.0 + 0.2
    holes = [(mx * np.sin(np.radians(d)), -my * np.cos(np.radians(d))) for d in (34.0, 66.0)] + [(mx - 0.7, 3.4)]
    for hx_, hy_ in holes:
        for side in (-1.0, 1.0):
            p.put(whole & ((x - side * hx_) ** 2 + (y - hy_) ** 2 <= 0.5), IRON[0])
    solid = p.solid()
    p.put(grow(solid) & ~solid, OUT)
    return p.image()


ITEMS = {'horseshoes': horseshoes}


def main(preview=None):
    os.makedirs(MODELS, exist_ok=True)
    os.makedirs(TEX, exist_ok=True)
    images = {}
    for name, fn in ITEMS.items():
        im = fn()
        images[name] = im
        im.save(os.path.join(TEX, name + '.png'), optimize=True)
        with open(os.path.join(MODELS, name + '.json'), 'w', encoding='utf-8', newline='\n') as f:
            json.dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': NS + name}}, f, indent=2)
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
    print('wrote %d quest items, %d codes on %s' % (len(images), len(CODES), MATERIAL))


if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) > 1 else None)
