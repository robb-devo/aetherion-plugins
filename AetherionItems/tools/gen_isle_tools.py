#!/usr/bin/env python3
"""The Build Tool's Belt and Pick up parts get their own look (2026-12-05): a conveyor tile and a demolition pick.

    python gen_isle_tools.py [preview.png]

Writes assets/aetherion/models/item/isle/tool_belt.json / tool_pickup.json and their textures under
AetherionItems/resourcepack, and the CustomModelData entries for minecraft:string (belt) and minecraft:flint
(pick up) into gui_icons.json (build_served_pack.py merges them into the served pack). The codes are mirrored in
de.aetherion.guilds.structure.PlacementService (CMD_BELT, CMD_PICKUP).
"""
import json
import os
import sys

import numpy as np
from PIL import Image

from px_art import CRIMSON, EMBER, STEEL, SLATE, Px, grow, hx, mix, ramp

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.normpath(os.path.join(HERE, '..', 'resourcepack', 'assets', 'aetherion'))
MODELS = os.path.join(PACK, 'models', 'item', 'isle')
TEX = os.path.join(PACK, 'textures', 'item', 'isle')
NS = 'aetherion:item/isle/'
ITEMS = {'tool_belt': ('string', 8801), 'tool_pickup': ('flint', 8802)}
GRIP = ramp('#120c12', '#24181e', '#3a2a2c', '#54403a', '#77604e', '#a08a6c')
OUT = hx('#0a090e')
N = 32


def seg(g, x0, y0, x1, y1, half):
    """Texels within ``half`` of the segment (x0, y0)-(x1, y1)."""
    dx, dy = x1 - x0, y1 - y0
    t = np.clip(((g.x - x0) * dx + (g.y - y0) * dy) / (dx * dx + dy * dy), 0.0, 1.0)
    return np.hypot(g.x - (x0 + t * dx), g.y - (y0 + t * dy)) <= half


def belt():
    """A conveyor tile seen from above, running to the right: steel rails, a dark band, three orange chevrons."""
    p = Px(N, N)
    g = p.g
    body = (g.x >= 3) & (g.x < 29) & (g.y >= 9) & (g.y < 23)
    p.shade(body, STEEL)
    band = (g.x >= 4) & (g.x < 28) & (g.y >= 12) & (g.y < 20)
    p.put(band, SLATE[1])
    p.put(band & (g.y < 13.5), SLATE[2])
    # rollers peeking out at both ends
    for x in (5.5, 26.5):
        p.put((np.abs(g.x - x) < 1.5) & (g.y >= 12) & (g.y < 20), STEEL[3])
    for cx in (10.0, 16.0, 22.0):
        along = cx - g.x
        arrow = (np.abs(along - np.abs(g.y - 16.0) * 0.95) < 1.1) & (np.abs(g.y - 16.0) < 3.8)
        p.put(arrow, EMBER[4])
        p.put(arrow & (g.y < 16.0), EMBER[5])
    # rail studs
    for x in (6.5, 12.5, 18.5, 24.5):
        p.put((np.abs(g.x - x) < 0.9) & (np.abs(g.y - 10.5) < 0.9), STEEL[5])
        p.put((np.abs(g.x - x) < 0.9) & (np.abs(g.y - 21.5) < 0.9), STEEL[2])
    # a shadow under it
    solid = p.solid()
    shadow = np.zeros_like(solid)
    shadow[1:, :] = solid[:-1, :]
    p.put(shadow & ~solid & (g.y < 27), mix(OUT, SLATE[2], 0.4), 140)
    solid = p.solid()
    p.put(grow(solid) & ~solid, mix(SLATE[0], OUT, 0.5))
    return p.image()


def pickup():
    """A short pick: wooden handle bottom left, steel head with two red tips top right (take it down)."""
    p = Px(N, N)
    g = p.g
    handle = seg(g, 5.0, 27.0, 22.0, 10.0, 1.7)
    p.shade(handle, GRIP)
    head = seg(g, 10.0, 4.0, 28.0, 22.0, 2.4)
    p.shade(head, STEEL)
    p.put(head & (g.x + 0.0 * g.y < 17.0) & (g.y < 12.0), CRIMSON[3])
    p.put(head & (g.y > 16.5) & (g.x > 23.0), CRIMSON[3])
    collar = seg(g, 19.0, 13.0, 23.0, 9.0, 3.0) & ~head
    p.shade(collar, STEEL, soft=True)
    solid = p.solid()
    p.put(grow(solid) & ~solid, mix(CRIMSON[0], OUT, 0.45))
    return p.image()


DRAW = {'tool_belt': belt, 'tool_pickup': pickup}


def main(preview=None):
    os.makedirs(MODELS, exist_ok=True)
    os.makedirs(TEX, exist_ok=True)
    images = {}
    for name, fn in DRAW.items():
        im = fn()
        images[name] = im
        im.save(os.path.join(TEX, name + '.png'), optimize=True)
        with open(os.path.join(MODELS, name + '.json'), 'w', encoding='utf-8', newline='\n') as f:
            json.dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': NS + name}}, f, indent=2)
            f.write('\n')
    icons_path = os.path.join(HERE, 'gui_icons.json')
    with open(icons_path, encoding='utf-8') as f:
        icons = json.load(f)
    for name, (material, code) in ITEMS.items():
        icons[material] = [[code, NS + name]]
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
    print('wrote %d tool icons' % len(images))


if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) > 1 else None)
