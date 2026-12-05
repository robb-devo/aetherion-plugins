#!/usr/bin/env python3
"""Quest items and props with their own look (2026-12-04): Temper's Iron Horseshoes, the Surveyor's table.

    python gen_quest_items.py [preview.png]

Writes assets/aetherion/models/item/quest/*.json and assets/aetherion/textures/item/quest/*.png under
AetherionItems/resourcepack, and the CustomModelData entry for minecraft:iron_nugget into gui_icons.json
(build_served_pack.py merges it into the served pack). The code is mirrored in
de.aetherion.quests.listener.MountChain#CMD_SHOES.

The horseshoes are a 32 px sprite: one shoe stands for the set, upright with its opening down, forged iron with
three nail holes a side and heel calks.

The Surveyor's table (2026-12-05, Robb: "bau ihm evt ne eigene kleine prop als art table") is a block model shown
as an item display in front of him (de.aetherion.quests.npc.NpcProps#CMD_SURVEYOR_TABLE mirrors the code): a
trestle table one and a half blocks wide with a tilted drawing board and a survey map on it, a brass level on its
little tripod, rolled plans, ink and quill, and a bundle of marking stakes leaning on its side. Model space as for
the world props: 16 px = 1 block, its foot at y = 0, its front (the side a visitor stands at) is +z.
"""
import json
import os
import sys

import numpy as np
from PIL import Image

from gen_hub_props import box, face_box
from gen_isle_props import check, display_for
from px_art import Px, grow, hx, ramp

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.normpath(os.path.join(HERE, '..', 'resourcepack', 'assets', 'aetherion'))
MODELS = os.path.join(PACK, 'models', 'item', 'quest')
TEX = os.path.join(PACK, 'textures', 'item', 'quest')
MATERIAL = 'iron_nugget'
NS = 'aetherion:item/quest/'
CODES = {'horseshoes': 8611, 'surveyor_table': 8612}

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

# ----------------------------------------------------------------------------- the Surveyor's table

OAK = 'minecraft:block/stripped_dark_oak_log'
PLANK = 'minecraft:block/spruce_planks'
BRASS = 'aetherion:item/world/brass'
DARK = 'minecraft:block/polished_blackstone'
PAPER = hx('#e9dcb4')
INK = hx('#3b2f24')
PARCH = ramp('#8f7a4c', '#bfa76e', '#d9c794', '#e9dcb4', '#f4ecd0')
BLUE = ramp('#16284e', '#22407a', '#2f5aa8', '#4a7ad0')


def survey_map():
    """The sheet on the drawing board: contour lines round two hills, a grid, a traverse in red with its stations
    and a cross where the next stake goes, a north arrow."""
    n = 32
    p = Px(n, n)
    g = p.g
    whole = (g.x >= 0)
    p.put(whole, PARCH[3])
    # age: darker towards the edges, a fold down the middle
    edge = (g.x < 1.5) | (g.x > n - 2.5) | (g.y < 1.5) | (g.y > n - 2.5)
    p.put(edge, PARCH[2])
    p.put((np.abs(g.x - 15.5) < 0.6), PARCH[2])
    # the grid, faint
    p.put(((g.x.astype(int) % 8 == 4) | (g.y.astype(int) % 8 == 4)) & ~edge, PARCH[2])
    # contour lines: rings round two hills
    for cx, cy, radii in ((10.5, 11.0, (2.2, 4.6, 7.2)), (22.5, 21.0, (2.0, 4.2, 6.6, 9.0))):
        d = np.hypot((g.x - cx) * 1.0, (g.y - cy) * 1.25)
        for r in radii:
            p.put((np.abs(d - r) < 0.55) & ~edge, PARCH[0])
    # the traverse: red legs between four stations, a cross at the last
    stations = ((5, 25), (12, 19), (19, 12), (26, 7))
    red = hx('#b03a2a')
    for (x0, y0), (x1, y1) in zip(stations, stations[1:]):
        steps = max(abs(x1 - x0), abs(y1 - y0))
        for k in range(steps + 1):
            p.at(round(x0 + (x1 - x0) * k / steps), round(y0 + (y1 - y0) * k / steps), red)
    for x, y in stations[:-1]:
        p.put((np.abs(g.x - x - 0.5) < 1.2) & (np.abs(g.y - y - 0.5) < 1.2), INK)
    x, y = stations[-1]
    for k in (-2, -1, 0, 1, 2):
        p.at(x + k, y + k, red)
        p.at(x + k, y - k, red)
    # north arrow, bottom right
    for k in range(6):
        p.at(27, 23 + k, INK)
    p.at(26, 24, INK)
    p.at(28, 24, INK)
    p.at(25, 25, INK)
    p.at(29, 25, INK)
    return p.image()


def plan_roll():
    """A rolled plan, blue with white lines: 16 px, the roll's length runs along x."""
    n = 16
    p = Px(n, n)
    g = p.g
    band = g.y.astype(int) % 4
    p.put(g.x >= 0, BLUE[1])
    p.put(band == 0, BLUE[0])
    p.put(band == 2, BLUE[2])
    p.put((g.x.astype(int) % 5 == 2) & (band == 1), hx('#dfe8ff'))
    p.put((g.x < 1.0) | (g.x > n - 2.0), PARCH[3])
    return p.image()


FACES = ('north', 'south', 'east', 'west', 'up', 'down')
# single pixels of the survey map used as plain colours: the red of the traverse's cross, the bare sheet
RED_UV = [13.0, 3.5, 13.5, 4.0]
PAPER_UV = [1.0, 1.0, 1.5, 1.5]


def surveyor_table():
    T, P, B, D, M, R = '#t', '#p', '#b', '#d', '#m', '#r'
    els = []
    # two trestles: splayed legs, a rail between them, a stretcher along the table
    for x in (-2.0, 16.0):
        # (a leg of 13.4 turned by 22.5 degrees stands 12 high: its foot is on the floor, 5 px out)
        els.append(box([x, -1.4, 3.5], [x + 2, 12, 5.5], T, rot={'angle': 22.5, 'axis': 'x', 'origin': [x + 1, 12, 4.5]}))
        els.append(box([x, -1.4, 10.5], [x + 2, 12, 12.5], T, rot={'angle': -22.5, 'axis': 'x', 'origin': [x + 1, 12, 11.5]}))
        els.append(box([x + 0.25, 5.0, 1.5], [x + 1.75, 6.5, 14.5], T))
    els.append(box([-1.0, 5.25, 7.25], [17.0, 6.25, 8.75], T))
    # the top: three planks with a dark rim
    els.append(box([-4.0, 12.0, 1.0], [20.0, 13.5, 15.0], P))
    els.append(box([-4.25, 12.25, 0.75], [20.25, 13.0, 1.0], T))
    els.append(box([-4.25, 12.25, 15.0], [20.25, 13.0, 15.25], T))
    # the drawing board, tilted towards the visitor, on two wedges; the map on it
    rot = {'angle': 22.5, 'axis': 'x', 'origin': [8, 13.5, 13.0]}
    els.append(box([0.0, 13.5, 4.0], [14.0, 14.25, 13.0], T, rot=rot))
    els.append(face_box([0.75, 14.25, 4.6], [13.25, 14.35, 12.4], P, {'up': (M, [0, 0, 16, 16])}, rot=rot))
    els.append(box([1.0, 13.5, 4.5], [2.0, 16.6, 5.5], T))
    els.append(box([12.0, 13.5, 4.5], [13.0, 16.6, 5.5], T))
    # a brass level on its little tripod, on the right of the board
    els.append(box([16.7, 13.5, 6.2], [17.3, 16.5, 6.8], D, rot={'angle': 22.5, 'axis': 'x', 'origin': [17, 16.5, 6.5]}))
    els.append(box([16.7, 13.5, 6.2], [17.3, 16.5, 6.8], D, rot={'angle': -22.5, 'axis': 'x', 'origin': [17, 16.5, 6.5]}))
    els.append(box([16.7, 13.5, 6.2], [17.3, 16.5, 6.8], D, rot={'angle': 22.5, 'axis': 'z', 'origin': [17, 16.5, 6.5]}))
    els.append(box([16.4, 16.5, 5.9], [17.6, 17.1, 7.1], B))
    els.append(box([15.2, 17.1, 6.0], [18.8, 18.1, 7.0], B))
    els.append(box([18.8, 17.25, 6.15], [19.3, 17.95, 6.85], D))
    # rolled plans by the board's foot, one across the other
    els.append(box([14.6, 13.5, 9.6], [19.4, 14.9, 11.0], R))
    els.append(box([15.0, 13.5, 11.6], [19.6, 14.7, 12.8], R, rot={'angle': 22.5, 'axis': 'y', 'origin': [17.3, 14, 12.2]}))
    # ink and quill on the left
    els.append(box([-3.0, 13.5, 4.0], [-1.6, 14.7, 5.4], D))
    els.append(box([-2.5, 14.7, 4.5], [-2.1, 15.0, 4.9], B))
    els.append(face_box([-2.4, 14.6, 4.6], [-2.2, 18.4, 4.8], P, {f: (M, PAPER_UV) for f in FACES},
                        rot={'angle': -22.5, 'axis': 'z', 'origin': [-2.3, 14.6, 4.7]}))
    # a stack of field books at the far left corner
    els.append(box([-3.4, 13.5, 9.0], [-0.4, 14.3, 13.4], D))
    els.append(box([-3.1, 14.3, 9.3], [-0.6, 15.0, 13.2], T))
    # marking stakes leaning on the left side, red heads; a plumb bob on its line under the right edge
    # (turned by -22.5 degrees about z their tops lean 5 px towards the table and rest on its rim)
    for k, z in enumerate((5.0, 7.2, 9.4)):
        tilt = {'angle': -22.5, 'axis': 'z', 'origin': [-9.5, 0, z + 0.5]}
        els.append(box([-10.0, 0, z], [-9.0, 14.4 - k, z + 1.0], P, rot=tilt))
        els.append(face_box([-10.1, 14.4 - k, z - 0.1], [-8.9, 15.8 - k, z + 1.1], P, {f: (M, RED_UV) for f in FACES}, rot=tilt))
    els.append(box([20.0, 8.0, 7.8], [20.25, 12.5, 8.05], D))
    els.append(box([19.6, 6.6, 7.4], [20.65, 8.0, 8.45], B))
    els.append(box([19.9, 5.9, 7.7], [20.35, 6.6, 8.15], B))
    m = {'textures': {'t': OAK, 'p': PLANK, 'b': BRASS, 'd': DARK, 'm': NS + 'survey_map', 'r': NS + 'plan_roll', 'particle': PLANK},
         'elements': els, 'display': display_for(els)}
    check('surveyor_table', m)
    return m


PROP_TEXTURES = {'survey_map': survey_map, 'plan_roll': plan_roll}
PROPS = {'surveyor_table': surveyor_table}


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
    for name, fn in PROP_TEXTURES.items():
        fn().save(os.path.join(TEX, name + '.png'), optimize=True)
    for name, fn in PROPS.items():
        with open(os.path.join(MODELS, name + '.json'), 'w', encoding='utf-8', newline='\n') as f:
            json.dump(fn(), f, indent=1)
            f.write('\n')
    assert set(ITEMS) | set(PROPS) == set(CODES), sorted((set(ITEMS) | set(PROPS)) ^ set(CODES))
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
    print('wrote %d quest items and %d props, %d codes on %s' % (len(images), len(PROPS), len(CODES), MATERIAL))


if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) > 1 else None)
