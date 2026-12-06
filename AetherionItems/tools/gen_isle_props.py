#!/usr/bin/env python3
"""Island props and the delivery airship (2026-11-29): item models shown by AetherionGuilds through item displays.

    python gen_isle_props.py

Writes assets/aetherion/models/item/isle/*.json and assets/aetherion/textures/item/isle/*.png under
AetherionItems/resourcepack, and the CustomModelData entries for minecraft:armadillo_scute into gui_icons.json
(build_served_pack.py merges them into the served pack). The codes are mirrored in
de.aetherion.guilds.island.IsleModels.

- Decorations sold for Dock Marks (and three the broker gives away at the Grand Hub). A placed one is an item
  display of its model; the item in the bag is the same model, so the icon in the shop and in the hand is the
  prop itself (each model carries its own gui / hand / ground transforms; the display uses none of them).
- The airship that collects a full contract: an envelope in seven paints, the gondola below it in the same model
  space (both displays share one transformation) and a propeller that spins about its own centre.

Models are drawn in model space (16 px = 1 block). The game refuses a model with a coordinate outside -16..32 and
a rotation other than -45/-22.5/0/22.5/45 (then it shows the black and pink cube): main() checks both.
Several props reuse the hub's models (gen_hub_props.py) through "parent" and only add their own transforms.
"""
import json
import math
import os
import random

from PIL import Image

import gen_hub_props as hub
from gen_hub_props import box, face_box, tiled

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.normpath(os.path.join(HERE, '..', 'resourcepack', 'assets', 'aetherion'))
MODELS = os.path.join(PACK, 'models', 'item', 'isle')
TEX = os.path.join(PACK, 'textures', 'item', 'isle')
MATERIAL = 'armadillo_scute'
NS = 'aetherion:item/isle/'

CODES = {
    # decorations (IslandDecor)
    'lamp_post': 8301,
    'stone_lantern': 8302,
    'paper_lantern': 8303,
    'bench': 8304,
    'telescope': 8305,
    'bell_post': 8306,
    'bell': 8307,
    'anchor': 8308,
    'crates': 8309,
    'net_barrel': 8310,
    'bollard': 8311,
    'planter': 8312,
    'wheel_stand': 8313,
    'wheel': 8314,
    'flag_pole': 8315,
    'flag': 8316,
    'buoy': 8317,
    'golden_anchor': 8318,
    'globe_stand': 8319,
    'globe': 8320,
    'model_stand': 8321,
    # market stalls (2026-11-30, Morningbell first; any world can list them in its decor.json, Core WorldDecor)
    'stall_produce': 8322,
    'stall_fish': 8323,
    'stall_bakery': 8324,
    'stall_cloth': 8325,
    # 2026-12-06 (Robb: the gear trader on the capital's square "mit eigenem stand, gern prop"): arms and tools
    'stall_gear': 8326,
    # the airship (DockService.Airship): envelope per paint, gondola, propeller
    'envelope_white': 8330,
    'envelope_crimson': 8331,
    'envelope_azure': 8332,
    'envelope_emerald': 8333,
    'envelope_gold': 8334,
    'envelope_night': 8335,
    'envelope_gilded': 8336,
    'gondola': 8340,
    'propeller': 8341,
}

WOOD_DARK = 'minecraft:block/stripped_dark_oak_log'
GOLD = 'minecraft:block/gold_block'
IRON = 'minecraft:block/polished_blackstone'
ROPE = 'minecraft:block/stripped_bamboo_block'
STONE = 'minecraft:block/polished_deepslate'
GLOW = 'minecraft:block/shroomlight'


# ----------------------------------------------------------------------------- textures

def _img(size=16):
    img = Image.new('RGBA', (size, size))
    return img, img.load()


def _save(img, name):
    os.makedirs(TEX, exist_ok=True)
    img.save(os.path.join(TEX, name + '.png'))


def _paint(name, seed, vary, fn, size=16):
    rng = random.Random(seed)
    img, px = _img(size)
    for y in range(size):
        for x in range(size):
            c = fn(x, y)
            if c is None:
                px[x, y] = (0, 0, 0, 0)
                continue
            n = rng.randint(-vary, vary)
            px[x, y] = tuple(max(0, min(255, v + n)) for v in c[:3]) + (c[3] if len(c) > 3 else 255,)
    _save(img, name)


def _mix(a, b, t):
    return tuple(int(a[i] * (1 - t) + b[i] * t) for i in range(3))


PAINTS = {
    #           canvas           seam             fin              trim
    'white': ((238, 232, 216), (198, 188, 168), (178, 64, 56), (214, 170, 72)),
    'crimson': ((184, 42, 50), (128, 24, 32), (240, 222, 192), (226, 182, 82)),
    'azure': ((92, 170, 228), (56, 114, 172), (240, 222, 192), (226, 182, 82)),
    'emerald': ((62, 176, 106), (36, 120, 72), (240, 222, 192), (226, 182, 82)),
    'gold': ((232, 184, 64), (176, 126, 36), (122, 62, 42), (250, 234, 180)),
    'night': ((38, 42, 76), (92, 102, 152), (206, 174, 92), (206, 174, 92)),
    'gilded': ((246, 204, 90), (196, 144, 46), (252, 244, 224), (255, 250, 230)),
}


STALL_STRIPES = {
    #            stripe a          stripe b
    'produce': ((92, 156, 72), (236, 226, 196)),
    'fish': ((58, 112, 176), (236, 236, 228)),
    'bakery': ((182, 52, 46), (240, 230, 206)),
    'cloth': ((214, 164, 52), (112, 62, 132)),
    'gear': ((66, 82, 104), (214, 206, 188)),
}


def paint_textures():
    for paint, (canvas, seam, fin, trim) in PAINTS.items():
        def envelope(x, y, canvas=canvas, seam=seam, paint=paint):
            # gores: a seam every 4 px, a soft highlight in the upper rows (the sun on the canvas)
            if x % 4 == 0:
                return seam
            light = max(0.0, 1.0 - abs(y - 4) / 5.0) * 0.16
            base = _mix(canvas, (255, 255, 255), light)
            if paint == 'gilded' and (x + y) % 8 == 0:
                return (255, 246, 210)
            return base
        _paint('canvas_' + paint, 300 + len(paint), 4, envelope)

        def fins(x, y, fin=fin, seam=seam):
            if (x + y) % 6 in (0, 1):
                return _mix(fin, seam, 0.35)
            return fin
        _paint('fin_' + paint, 400 + len(paint), 5, fins)

    def crate(x, y):
        """a crate side: planks with a dark frame and a cross brace"""
        frame = (92, 62, 38)
        if x in (0, 15) or y in (0, 15):
            return frame
        if x in (1, 14) or y in (1, 14):
            return (120, 84, 52)
        if abs(x - y) <= 1 or abs(x - (15 - y)) <= 1:
            return (128, 90, 56)
        plank = (172, 128, 82) if (y // 4) % 2 == 0 else (160, 118, 74)
        return plank
    _paint('crate', 501, 7, crate)

    def window(x, y):
        """the gondola's cabin wall: dark boards, two glowing panes"""
        if 3 <= y <= 9 and (2 <= x <= 6 or 9 <= x <= 13):
            if x in (4, 11) or y == 6:
                return (70, 46, 30)
            return (255, 206, 120)
        return (96, 66, 44) if (y // 3) % 2 == 0 else (86, 58, 38)
    _paint('cabin', 502, 5, window)

    def flag(x, y):
        """the island flag: teal field, a gold star, a white hem on the pole side"""
        if x <= 1:
            return (236, 236, 228)
        cx, cy = 8.5, 7.5
        dx, dy = x - cx, y - cy
        r = math.hypot(dx, dy)
        ang = math.atan2(dy, dx)
        star = 2.2 + 2.6 * (0.5 + 0.5 * math.cos(5 * ang))
        if r <= star:
            return (246, 202, 84)
        return (38, 150, 156) if y % 4 != 3 else (32, 132, 138)
    _paint('flag', 503, 4, flag)

    rng = random.Random(77)
    blobs = [(rng.uniform(0, 16), rng.uniform(0, 16), rng.uniform(1.8, 3.4)) for _ in range(7)]

    def globe(x, y):
        """a small world: blue sea, green and sand-brown land, a gold meridian line"""
        if x == 0:
            return (214, 170, 72)
        land = 0.0
        for (bx, by, br) in blobs:
            for ox in (-16, 0, 16):
                d = math.hypot(x - bx - ox, y - by)
                land = max(land, 1.0 - d / br)
        if land > 0.25:
            return (96, 156, 76) if land > 0.55 else (184, 160, 104)
        return (52, 112, 186) if (x + y) % 5 else (60, 124, 198)
    _paint('globe', 504, 3, globe)

    for name, (a, b) in STALL_STRIPES.items():
        def awning(x, y, a=a, b=b):
            # four stripes running front to back, a darker seam between them, the weave in every other row
            col = a if (x // 4) % 2 == 0 else b
            if x % 4 == 3:
                col = _mix(col, (40, 30, 24), 0.18)
            if y % 2 == 1:
                col = _mix(col, (0, 0, 0), 0.04)
            return col
        _paint('awning_' + name, 600 + len(name), 4, awning)

        def valance(x, y, a=a, b=b):
            # the scalloped flap at the front: the stripes, a hem, and a round tongue under every stripe
            col = a if (x // 4) % 2 == 0 else b
            if y <= 1:
                return _mix(col, (40, 30, 24), 0.3)
            if y <= 8:
                return col
            cx = (x // 4) * 4 + 1.5
            if (x - cx) ** 2 / 4.0 + (y - 8.0) ** 2 / 9.0 <= 1.0:
                return _mix(col, (0, 0, 0), 0.08) if y >= 10 else col
            return None
        _paint('valance_' + name, 700 + len(name), 3, valance)

    def brass(x, y):
        """a polished plate: warm brass with a lighter rim"""
        if x in (0, 15) or y in (0, 15):
            return (236, 206, 132)
        return (196, 152, 76) if (x + y) % 7 else (212, 170, 92)
    _paint('brass', 505, 4, brass)


# ----------------------------------------------------------------------------- transforms

def _rot_matrix(rx, ry, rz):
    """the rotation a model's display transform applies: rotationXYZ(x, y, z) on column vectors"""
    def rmx(a):
        c, s = math.cos(a), math.sin(a)
        return [[1, 0, 0], [0, c, -s], [0, s, c]]

    def rmy(a):
        c, s = math.cos(a), math.sin(a)
        return [[c, 0, s], [0, 1, 0], [-s, 0, c]]

    def rmz(a):
        c, s = math.cos(a), math.sin(a)
        return [[c, -s, 0], [s, c, 0], [0, 0, 1]]

    def mul(a, b):
        return [[sum(a[i][k] * b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]
    return mul(mul(rmx(math.radians(rx)), rmy(math.radians(ry))), rmz(math.radians(rz)))


def _apply(m, v):
    return [sum(m[i][k] * v[k] for k in range(3)) for i in range(3)]


def bounds(elements):
    lo = [min(min(e['from'][i], e['to'][i]) for e in elements) for i in range(3)]
    hi = [max(max(e['from'][i], e['to'][i]) for e in elements) for i in range(3)]
    return lo, hi


def display_for(elements, gui_fill=13.0, hand=0.34, ground=0.28):
    """gui / hand / ground transforms that show the whole prop, centred; 'fixed' stays the identity"""
    lo, hi = bounds(elements)
    centre = [(lo[i] + hi[i]) / 2.0 - 8.0 for i in range(3)]
    size = max(hi[i] - lo[i] for i in range(3))
    out = {'fixed': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [1, 1, 1]}}

    def view(rot, scale, extra=(0.0, 0.0, 0.0)):
        m = _rot_matrix(*rot)
        moved = _apply(m, [c * scale for c in centre])
        t = [round(max(-80.0, min(80.0, -moved[i] + extra[i])), 3) for i in range(3)]
        return {'rotation': list(rot), 'translation': t, 'scale': [round(scale, 4)] * 3}
    s = min(1.6, gui_fill / max(1.0, size * 1.12))
    out['gui'] = view((30, 225, 0), s)
    hs = min(0.8, hand * 16.0 / max(8.0, size))
    out['firstperson_righthand'] = view((0, 45, 0), hs, (0.0, 2.0, 0.0))
    out['firstperson_lefthand'] = view((0, 45, 0), hs, (0.0, 2.0, 0.0))
    out['thirdperson_righthand'] = view((75, 45, 0), hs * 0.9, (0.0, 2.5, 0.0))
    out['thirdperson_lefthand'] = view((75, 45, 0), hs * 0.9, (0.0, 2.5, 0.0))
    out['ground'] = view((0, 0, 0), min(0.6, ground * 16.0 / max(8.0, size)), (0.0, 2.0, 0.0))
    out['head'] = view((0, 180, 0), min(1.0, 14.0 / max(8.0, size)), (0.0, 13.0, 7.0))
    return out


def model(textures, elements, particle=None):
    tx = dict(textures)
    tx['particle'] = particle or next(iter(textures.values()))
    return {'textures': tx, 'elements': elements, 'display': display_for(elements)}


def child(parent_elements, parent_ref, textures=None):
    """a prop that borrows another model's shape (the hub's, or one of ours) with its own transforms"""
    out = {'parent': parent_ref, 'display': display_for(parent_elements)}
    if textures:
        out['textures'] = dict(textures)
    return out


# ----------------------------------------------------------------------------- decorations

def lamp_post():
    """a harbour lamp: stone foot, dark post with gold bands, an arm with a hanging glass lantern (it glows)"""
    els = [
        box([4.5, 0, 4.5], [11.5, 1.6, 11.5], '#s'),
        box([5.5, 1.6, 5.5], [10.5, 3.0, 10.5], '#s'),
        box([7.0, 3.0, 7.0], [9.0, 30.0, 9.0], '#w', uv=[6, 0, 8, 16]),
        box([6.6, 3.0, 6.6], [9.4, 4.0, 9.4], '#g'),
        box([6.7, 14.0, 6.7], [9.3, 14.8, 9.3], '#g'),
        box([6.6, 29.0, 6.6], [9.4, 30.0, 9.4], '#g'),
        box([7.4, 30.0, 7.4], [8.6, 31.6, 8.6], '#g'),
        # the arm and its brace
        box([9.0, 27.2, 7.4], [16.6, 28.4, 8.6], '#w', uv=[0, 7, 16, 9]),
        box([8.6, 22.6, 7.55], [9.6, 27.6, 8.45], '#w', rot={'angle': -45, 'axis': 'z', 'origin': [9.1, 25.0, 8.0]}),
        # chain and lantern
        box([15.6, 24.6, 7.7], [16.4, 27.2, 8.3], '#i'),
        box([13.6, 23.6, 5.9], [18.4, 24.6, 10.1], '#i'),
        box([14.2, 18.2, 6.5], [17.8, 23.6, 9.5], '#l'),
        box([13.8, 17.4, 6.1], [18.2, 18.2, 9.9], '#i'),
        box([13.8, 18.2, 6.1], [14.3, 23.6, 6.6], '#i'),
        box([17.7, 18.2, 6.1], [18.2, 23.6, 6.6], '#i'),
        box([13.8, 18.2, 9.4], [14.3, 23.6, 9.9], '#i'),
        box([17.7, 18.2, 9.4], [18.2, 23.6, 9.9], '#i'),
        box([15.4, 24.6, 7.5], [16.6, 25.2, 8.5], '#g'),
    ]
    return model({'s': STONE, 'w': WOOD_DARK, 'g': GOLD, 'i': IRON, 'l': GLOW}, els, particle=WOOD_DARK)


def bell_post():
    """a post with a cross arm; the bell (the hub's wind bell, its own display) hangs from (8, 30, 12)"""
    els = [
        box([5.0, 0, 5.0], [11.0, 1.4, 11.0], '#s'),
        box([7.0, 1.4, 7.0], [9.0, 31.0, 9.0], '#w', uv=[6, 0, 8, 16]),
        box([6.6, 1.4, 6.6], [9.4, 2.4, 9.4], '#g'),
        box([7.2, 29.0, 7.0], [8.8, 30.4, 16.0], '#w', uv=[0, 7, 16, 9]),
        box([7.0, 23.0, 7.6], [9.0, 29.2, 8.6], '#w', rot={'angle': 45, 'axis': 'x', 'origin': [8, 26, 8.1]}),
        box([7.4, 31.0, 7.4], [8.6, 32.0, 8.6], '#g'),
        box([7.6, 27.4, 11.4], [8.4, 29.0, 12.6], '#i'),
    ]
    return model({'s': STONE, 'w': WOOD_DARK, 'g': GOLD, 'i': IRON}, els, particle=WOOD_DARK)


def anchor(gold=False):
    """a ship's anchor standing on its crown, the stock across the top, a coil of rope at its foot"""
    els = [
        box([7.0, 4.0, 7.0], [9.0, 25.0, 9.0], '#a'),                                       # shank
        box([2.0, 21.0, 7.2], [14.0, 22.6, 8.8], '#w'),                                     # stock
        box([1.2, 20.6, 6.9], [2.4, 23.0, 9.1], '#a'),
        box([13.6, 20.6, 6.9], [14.8, 23.0, 9.1], '#a'),
        box([5.6, 25.0, 7.3], [10.4, 26.0, 8.7], '#a'),                                     # ring
        box([5.6, 29.0, 7.3], [10.4, 30.0, 8.7], '#a'),
        box([5.6, 26.0, 7.3], [6.6, 29.0, 8.7], '#a'),
        box([9.4, 26.0, 7.3], [10.4, 29.0, 8.7], '#a'),
        box([6.4, 1.0, 6.8], [9.6, 4.6, 9.2], '#a'),                                        # crown
        # the arms curve up from the crown, a fluke at each tip
        box([0.6, 4.2, 7.1], [9.4, 6.0, 8.9], '#a', rot={'angle': -45, 'axis': 'z', 'origin': [5.0, 5.1, 8]}),
        box([6.6, 4.2, 7.1], [15.4, 6.0, 8.9], '#a', rot={'angle': 45, 'axis': 'z', 'origin': [11.0, 5.1, 8]}),
        box([0.4, 6.6, 6.7], [3.6, 11.0, 9.3], '#a', rot={'angle': -22.5, 'axis': 'z', 'origin': [2.0, 8.8, 8]}),
        box([12.4, 6.6, 6.7], [15.6, 11.0, 9.3], '#a', rot={'angle': 22.5, 'axis': 'z', 'origin': [14.0, 8.8, 8]}),
    ]
    # the rope coil, two turns, beside the crown
    for (y0, r) in ((0.0, 4.2), (0.9, 3.4)):
        els += [
            box([8 - r, y0, 8 + r - 1.0], [8 + r, y0 + 1.0, 8 + r], '#r'),
            box([8 - r, y0, 8 - r], [8 + r, y0 + 1.0, 8 - r + 1.0], '#r'),
            box([8 - r, y0, 8 - r + 1.0], [8 - r + 1.0, y0 + 1.0, 8 + r - 1.0], '#r'),
            box([8 + r - 1.0, y0, 8 - r + 1.0], [8 + r, y0 + 1.0, 8 + r - 1.0], '#r'),
        ]
    tex = {'a': GOLD if gold else 'minecraft:block/anvil', 'w': 'minecraft:block/raw_gold_block' if gold else WOOD_DARK,
           'r': ROPE}
    return model(tex, els, particle=tex['a'])


def crates():
    """two crates and a small one beside them, the top one set a little askew, a strap of rope over the lower"""
    C = '#c'
    els = [
        box([0.0, 0.0, 1.0], [13.0, 12.0, 14.0], C, uv=[0, 0, 16, 16]),
        box([2.5, 12.0, 3.5], [11.5, 20.0, 12.5], C, uv=[0, 0, 16, 16],
            rot={'angle': 22.5, 'axis': 'y', 'origin': [7, 16, 8]}),
        box([13.6, 0.0, 4.0], [21.6, 8.0, 12.0], C, uv=[0, 0, 16, 16]),
        box([5.6, 0.0, 0.6], [7.4, 12.4, 14.4], '#r'),
        box([5.6, 12.0, 0.6], [7.4, 12.4, 14.4], '#r'),
    ]
    for e in els[:3]:
        for f in e['faces']:
            e['faces'][f]['uv'] = [0, 0, 16, 16]
    return model({'c': NS + 'crate', 'r': ROPE}, els, particle=NS + 'crate')


def net_barrel():
    """a barrel with a fishing net over it and a fish on the lid"""
    els = [
        face_box([3.0, 0.0, 3.0], [13.0, 14.0, 13.0], '#b', {'up': ('#t', [0, 0, 16, 16]), 'down': ('#t', [0, 0, 16, 16])}),
        box([2.6, 2.0, 2.6], [13.4, 3.0, 13.4], '#i'),
        box([2.6, 11.0, 2.6], [13.4, 12.0, 13.4], '#i'),
        # the net: a sheet over the lid and down the front
        face_box([2.2, 14.05, 2.2], [13.8, 14.3, 13.8], '#n', {f: ('#n', [0, 0, 16, 16]) for f in ('up', 'down')}),
        face_box([2.2, 5.0, 13.75], [13.8, 14.3, 14.0], '#n', {f: ('#n', [0, 0, 16, 10]) for f in ('north', 'south')}),
        # a fish
        face_box([4.0, 14.4, 7.5], [12.0, 14.6, 11.5], '#f', {f: ('#f', [0, 0, 16, 16]) for f in ('up', 'down')}),
    ]
    for e in els[3:]:
        e['shade'] = False
    return model({'b': 'minecraft:block/barrel_side', 't': 'minecraft:block/barrel_top', 'i': IRON,
                  'n': 'minecraft:block/cobweb', 'f': 'minecraft:item/cod'}, els, particle='minecraft:block/barrel_side')


def bollard():
    """a cast-iron mooring post with a loop of rope round its neck"""
    els = [
        box([4.0, 0.0, 4.0], [12.0, 2.0, 12.0], '#i'),
        box([5.5, 2.0, 5.5], [10.5, 10.0, 10.5], '#i'),
        box([4.6, 10.0, 4.6], [11.4, 12.0, 11.4], '#i'),
        box([5.2, 12.0, 5.2], [10.8, 13.0, 10.8], '#i'),
        box([5.0, 6.0, 5.0], [11.0, 7.4, 5.6], '#r'),
        box([5.0, 6.0, 10.4], [11.0, 7.4, 11.0], '#r'),
        box([5.0, 6.0, 5.6], [5.6, 7.4, 10.4], '#r'),
        box([10.4, 6.0, 5.6], [11.0, 7.4, 10.4], '#r'),
        box([10.4, 0.0, 7.4], [16.0, 1.0, 8.6], '#r', rot={'angle': -22.5, 'axis': 'z', 'origin': [10.6, 6.0, 8.0]}),
    ]
    return model({'i': IRON, 'r': ROPE}, els, particle=IRON)


def _flower(x, z, tex, h=5.0, y0=6.0):
    """two crossed planes of a vanilla flower"""
    out = []
    for angle in (45, -45):
        e = face_box([x - 2.0, y0, z], [x + 2.0, y0 + h, z], tex, {f: (tex, [0, 16 - h * 16 / 5.0 * 0 - 16, 16, 16])
                                                                     for f in ('north', 'south')})
        for f in ('east', 'west', 'up', 'down'):
            del e['faces'][f]
        e['faces']['north']['uv'] = [0, 0, 16, 16]
        e['faces']['south']['uv'] = [0, 0, 16, 16]
        e['rotation'] = {'angle': angle, 'axis': 'y', 'origin': [x, y0, z]}
        e['shade'] = False
        out.append(e)
    return out


def planter():
    """a long wooden flower box with poppies, cornflowers and daisies"""
    els = [
        box([0.5, 0.0, 4.0], [15.5, 5.0, 12.0], '#p'),
        box([0.0, 4.4, 3.5], [16.0, 5.4, 12.5], '#w'),
        face_box([1.4, 5.0, 4.9], [14.6, 5.6, 11.1], '#d', {'up': ('#d', [0, 0, 16, 16])}),
        box([1.0, 0.0, 3.6], [2.4, 1.2, 12.4], '#w'),
        box([13.6, 0.0, 3.6], [15.0, 1.2, 12.4], '#w'),
    ]
    for (x, z, t) in ((3.5, 6.5, '#a'), (6.2, 9.5, '#b'), (8.8, 6.6, '#c'), (11.4, 9.2, '#a'), (13.0, 6.2, '#b')):
        els += _flower(x, z, t, y0=5.4)
    return model({'p': 'minecraft:block/spruce_planks', 'w': WOOD_DARK, 'd': 'minecraft:block/rooted_dirt',
                  'a': 'minecraft:block/poppy', 'b': 'minecraft:block/cornflower', 'c': 'minecraft:block/oxeye_daisy'},
                 els, particle='minecraft:block/spruce_planks')


def wheel_stand():
    """the pedestal of the ship's wheel; the wheel (its own display) turns on the bearing at (8, 18, 10)"""
    els = [
        box([4.5, 0.0, 4.5], [11.5, 1.4, 11.5], '#w'),
        box([6.6, 1.4, 6.6], [9.4, 16.0, 9.4], '#w', uv=[5, 0, 9, 16]),
        box([6.2, 6.0, 6.2], [9.8, 7.0, 9.8], '#g'),
        box([6.6, 16.0, 6.4], [9.4, 19.4, 10.6], '#w'),
        box([7.2, 17.0, 10.6], [8.8, 18.8, 11.4], '#g'),
    ]
    return model({'w': WOOD_DARK, 'g': GOLD}, els, particle=WOOD_DARK)


def wheel():
    """the ship's wheel round the model centre in the x-y plane: a rim of eight pieces, eight spokes with handles"""
    els = [box([6.6, 6.6, 7.0], [9.4, 9.4, 9.0], '#g')]
    r = 6.0
    for k in range(8):
        a = k * 45
        # rim piece: a short bar tangent to the circle, turned to its place in steps the model format allows
        if k % 2 == 0:
            cx, cy = 8 + r * math.cos(math.radians(a)), 8 + r * math.sin(math.radians(a))
            if k in (0, 4):
                els.append(box([cx - 0.7, cy - 2.6, 7.3], [cx + 0.7, cy + 2.6, 8.7], '#w'))
            else:
                els.append(box([cx - 2.6, cy - 0.7, 7.3], [cx + 2.6, cy + 0.7, 8.7], '#w'))
        else:
            cx, cy = 8 + r * 0.98 * math.cos(math.radians(a)), 8 + r * 0.98 * math.sin(math.radians(a))
            els.append(box([cx - 2.0, cy - 0.7, 7.3], [cx + 2.0, cy + 0.7, 8.7], '#w',
                           rot={'angle': 45 if k in (1, 5) else -45, 'axis': 'z', 'origin': [cx, cy, 8]}))
    for k in range(4):
        a = k * 45
        if k == 0:
            els.append(box([-1.5, 7.4, 7.6], [17.5, 8.6, 8.4], '#w'))
        elif k == 2:
            els.append(box([7.4, -1.5, 7.6], [8.6, 17.5, 8.4], '#w'))
        else:
            els.append(box([-0.8, 7.4, 7.6], [16.8, 8.6, 8.4], '#w',
                           rot={'angle': 45 if k == 1 else -45, 'axis': 'z', 'origin': [8, 8, 8]}))
    for (x, y) in ((-1.5, 8.0), (17.5, 8.0), (8.0, -1.5), (8.0, 17.5)):
        els.append(box([x - 0.9, y - 0.9, 7.4], [x + 0.9, y + 0.9, 8.6], '#g'))
    return model({'w': WOOD_DARK, 'g': GOLD}, els, particle=WOOD_DARK)


def flag_pole():
    els = [
        box([5.0, 0.0, 5.0], [11.0, 1.6, 11.0], '#s'),
        box([7.3, 1.6, 7.3], [8.7, 31.0, 8.7], '#p', uv=[6, 0, 8, 16]),
        box([7.0, 31.0, 7.0], [9.0, 32.0, 9.0], '#g'),
        box([8.7, 29.6, 7.8], [9.4, 30.2, 8.2], '#g'),
        box([8.7, 21.6, 7.8], [9.4, 22.2, 8.2], '#g'),
    ]
    return model({'s': STONE, 'p': 'minecraft:block/stripped_birch_log', 'g': GOLD}, els,
                 particle='minecraft:block/stripped_birch_log')


def flag():
    """the cloth, hinged on its left edge at the model centre so it can sway about the pole"""
    e = face_box([8.0, 4.0, 7.9], [22.0, 12.0, 8.1], '#f', {f: ('#f', [0, 0, 16, 16]) for f in ('north', 'south')})
    e['faces']['north']['uv'] = [16, 0, 0, 16]
    e['shade'] = False
    return model({'f': NS + 'flag'}, [e], particle=NS + 'flag')


def buoy():
    """a red and white channel buoy with a lamp on its cage (it glows)"""
    R, W = 'minecraft:block/red_concrete', 'minecraft:block/white_concrete'
    els = [
        box([3.0, 0.0, 3.0], [13.0, 3.6, 13.0], '#r'),
        box([3.6, 3.6, 3.6], [12.4, 7.0, 12.4], '#w'),
        box([4.4, 7.0, 4.4], [11.6, 10.2, 11.6], '#r'),
        box([5.4, 10.2, 5.4], [10.6, 11.0, 10.6], '#i'),
        box([5.6, 11.0, 5.6], [6.4, 15.0, 6.4], '#i'),
        box([9.6, 11.0, 5.6], [10.4, 15.0, 6.4], '#i'),
        box([5.6, 11.0, 9.6], [6.4, 15.0, 10.4], '#i'),
        box([9.6, 11.0, 9.6], [10.4, 15.0, 10.4], '#i'),
        box([6.6, 11.6, 6.6], [9.4, 14.4, 9.4], '#l'),
        box([5.4, 15.0, 5.4], [10.6, 15.8, 10.6], '#i'),
        box([7.4, 15.8, 7.4], [8.6, 17.4, 8.6], '#i'),
    ]
    return model({'r': R, 'w': W, 'i': IRON, 'l': 'minecraft:block/redstone_lamp_on'}, els, particle=R)


def globe_stand():
    """the globe's stand: a wooden foot, a brass stem and the half ring it turns in (round (8, 14, 8))"""
    els = [
        box([4.5, 0.0, 4.5], [11.5, 1.6, 11.5], '#w'),
        box([7.2, 1.6, 7.2], [8.8, 6.0, 8.8], '#b'),
        box([7.4, 6.0, 2.4], [8.6, 7.0, 13.6], '#b'),
        box([7.4, 7.0, 2.0], [8.6, 16.0, 3.0], '#b'),
        box([7.4, 7.0, 13.0], [8.6, 16.0, 14.0], '#b'),
        box([7.4, 16.0, 2.0], [8.6, 17.0, 5.0], '#b'),
        box([7.4, 16.0, 11.0], [8.6, 17.0, 14.0], '#b'),
    ]
    return model({'w': WOOD_DARK, 'b': NS + 'brass'}, els, particle=WOOD_DARK)


def globe():
    """a small world, round about the model centre: a cube and its two 45-degree twins"""
    G = '#g'
    h = 3.4
    els = [
        face_box([8 - h, 8 - h, 8 - h], [8 + h, 8 + h, 8 + h], G, {f: (G, [0, 0, 16, 16]) for f in
                                                                  ('north', 'south', 'east', 'west', 'up', 'down')}),
        face_box([8 - h, 8 - h, 8 - h], [8 + h, 8 + h, 8 + h], G, {f: (G, [0, 0, 16, 16]) for f in
                                                                  ('north', 'south', 'east', 'west', 'up', 'down')},
                 rot={'angle': 45, 'axis': 'y', 'origin': [8, 8, 8]}),
        face_box([8 - h * 0.9, 8 - h * 1.02, 8 - h * 0.9], [8 + h * 0.9, 8 + h * 1.02, 8 + h * 0.9], G,
                 {f: (G, [0, 0, 16, 16]) for f in ('north', 'south', 'east', 'west', 'up', 'down')},
                 rot={'angle': 45, 'axis': 'x', 'origin': [8, 8, 8]}),
        box([7.6, 3.4, 7.6], [8.4, 12.6, 8.4], '#b'),
    ]
    return model({'g': NS + 'globe', 'b': NS + 'brass'}, els, particle=NS + 'globe')


def model_stand():
    """a pedestal with a brass plate; a small copy of the airship floats above it"""
    els = [
        box([4.0, 0.0, 4.0], [12.0, 2.0, 12.0], '#s'),
        box([5.0, 2.0, 5.0], [11.0, 9.0, 11.0], '#w'),
        box([4.4, 9.0, 4.4], [11.6, 10.4, 11.6], '#s'),
        face_box([5.6, 4.0, 10.95], [10.4, 7.0, 11.2], '#b', {'south': ('#b', [0, 0, 16, 16])}),
        box([7.6, 10.4, 7.6], [8.4, 13.0, 8.4], '#b'),
    ]
    return model({'s': STONE, 'w': 'minecraft:block/dark_oak_planks', 'b': NS + 'brass'}, els, particle=STONE)


# ----------------------------------------------------------------------------- the airship

ENV_A = 24.0       # half length (x from -16 to 32)
ENV_B = 9.0        # radius at the middle
ENV_C = 8.0        # centre on y and z


def _radius(x):
    u = (x - 8.0) / ENV_A
    return ENV_B * math.sqrt(max(0.0, 1.0 - u * u))


def envelope(paint):
    """a cigar of eight slabs, each a square and its 45-degree twin (an octagon), gold bands, four tail fins"""
    E, F, T = '#e', '#f', '#t'
    els = []
    for k in range(12):
        x0, x1 = -16.0 + 4.0 * k, -12.0 + 4.0 * k
        r = max(_radius(x0 + 0.01), _radius(x1 - 0.01)) * 0.5 + _radius((x0 + x1) / 2) * 0.5
        h = round(r * 0.93, 3)
        a = [x0, ENV_C - h, ENV_C - h]
        b = [x1, ENV_C + h, ENV_C + h]
        els.append(face_box(a, b, E, {f: (E, [0, 0, 16, 16]) for f in ('north', 'south', 'up', 'down')}))
        els.append(face_box(a, b, E, {f: (E, [0, 0, 16, 16]) for f in ('north', 'south', 'up', 'down')},
                            rot={'angle': 45, 'axis': 'x', 'origin': [(x0 + x1) / 2, ENV_C, ENV_C]}))
    # gold bands where the gores meet
    for xb in (-4.0, 20.0):
        h = round(_radius(xb) * 0.93 + 0.35, 3)
        a = [xb - 0.45, ENV_C - h, ENV_C - h]
        b = [xb + 0.45, ENV_C + h, ENV_C + h]
        els.append(box(a, b, T))
        els.append(box(a, b, T, rot={'angle': 45, 'axis': 'x', 'origin': [xb, ENV_C, ENV_C]}))
    # the nose cap
    els.append(box([30.6, ENV_C - 1.6, ENV_C - 1.6], [32.0, ENV_C + 1.6, ENV_C + 1.6], T))
    # tail fins: top, bottom, both sides
    els.append(face_box([-16.0, ENV_C + 2.5, ENV_C - 0.5], [-7.0, ENV_C + 12.0, ENV_C + 0.5], F,
                        {f: (F, [0, 0, 16, 16]) for f in ('north', 'south')}))
    els.append(face_box([-16.0, ENV_C - 12.0, ENV_C - 0.5], [-7.0, ENV_C - 2.5, ENV_C + 0.5], F,
                        {f: (F, [0, 0, 16, 16]) for f in ('north', 'south')}))
    els.append(face_box([-16.0, ENV_C - 0.5, ENV_C + 2.5], [-7.0, ENV_C + 0.5, ENV_C + 12.0], F,
                        {f: (F, [0, 0, 16, 16]) for f in ('up', 'down')}))
    els.append(face_box([-16.0, ENV_C - 0.5, ENV_C - 12.0], [-7.0, ENV_C + 0.5, ENV_C - 2.5], F,
                        {f: (F, [0, 0, 16, 16]) for f in ('up', 'down')}))
    for (y0, y1, z0, z1) in ((ENV_C + 11.4, ENV_C + 12.4, ENV_C - 0.7, ENV_C + 0.7),
                             (ENV_C - 12.4, ENV_C - 11.4, ENV_C - 0.7, ENV_C + 0.7),
                             (ENV_C - 0.7, ENV_C + 0.7, ENV_C + 11.4, ENV_C + 12.4),
                             (ENV_C - 0.7, ENV_C + 0.7, ENV_C - 12.4, ENV_C - 11.4)):
        els.append(box([-16.0, y0, z0], [-7.0, y1, z1], T))
    return model({'e': NS + 'canvas_' + paint, 'f': NS + 'fin_' + paint, 't': GOLD}, els, particle=NS + 'canvas_' + paint)


def gondola():
    """the gondola under the envelope (the same model space: one transformation moves both): a boat with rails,
    a cabin with glowing windows, a bow lantern, ropes up into the envelope and the shaft of the propeller"""
    W, D, C = '#w', '#d', '#c'
    els = []
    els += tiled([-6.0, -12.0, 4.0], [22.0, -7.0, 12.0], W)
    els += tiled([-3.0, -13.6, 5.6], [19.0, -12.0, 10.4], W)
    els.append(box([22.0, -11.4, 5.4], [25.0, -7.0, 10.6], W))
    els.append(box([24.6, -10.0, 6.6], [27.0, -6.0, 9.4], W, rot={'angle': -22.5, 'axis': 'z', 'origin': [25, -8, 8]}))
    els.append(box([-8.4, -11.4, 5.0], [-6.0, -6.0, 11.0], W))
    els += tiled([-6.0, -7.0, 3.6], [22.0, -6.0, 4.4], D)
    els += tiled([-6.0, -7.0, 11.6], [22.0, -6.0, 12.4], D)
    els.append(box([-6.4, -7.0, 3.6], [-5.6, -6.0, 12.4], D))
    els.append(box([21.6, -7.0, 3.6], [22.4, -6.0, 12.4], D))
    # the cabin: windows on both long sides
    els.append(face_box([2.0, -7.0, 5.0], [12.0, -2.4, 11.0], C, {f: (C, [0, 0, 16, 16]) for f in ('north', 'south')}))
    els += tiled([1.0, -2.4, 4.4], [13.0, -1.4, 11.6], D)
    # ropes up into the envelope
    for x in (-1.0, 17.0):
        for z in (4.0, 12.0):
            els.append(box([x - 0.25, -6.0, z - 0.25], [x + 0.25, 1.6, z + 0.25], '#r'))
    # lanterns at bow and stern
    els.append(box([22.6, -6.0, 7.2], [24.2, -3.8, 8.8], '#l'))
    els.append(box([22.4, -3.8, 7.0], [24.4, -3.2, 9.0], D))
    els.append(box([-8.2, -6.0, 7.3], [-6.8, -4.2, 8.7], '#l'))
    # the propeller shaft (the propeller itself is its own display at (-11, -9, 8))
    els.append(box([-11.0, -9.5, 7.5], [-8.4, -8.5, 8.5], D))
    return model({'w': 'aetherion:item/hub/ship_wood', 'd': WOOD_DARK, 'c': NS + 'cabin', 'r': ROPE, 'l': GLOW}, els,
                 particle='aetherion:item/hub/ship_wood')


def propeller():
    """two blades crossing about the model centre; it spins about x (the ship's long axis)"""
    els = [
        box([7.5, 1.0, 7.3], [8.5, 15.0, 8.7], '#w'),
        box([7.5, 7.3, 1.0], [8.5, 8.7, 15.0], '#w'),
        box([7.0, 7.0, 7.0], [9.0, 9.0, 9.0], '#g'),
        box([8.6, 7.4, 7.4], [9.6, 8.6, 8.6], '#g'),
    ]
    for e in els[:2]:
        e['rotation'] = {'angle': 22.5, 'axis': 'x', 'origin': [8, 8, 8]}
    return model({'w': WOOD_DARK, 'g': GOLD}, els, particle=WOOD_DARK)


# ----------------------------------------------------------------------------- market stalls

STALL_GOODS = {
    #            three crates on the counter                                       drape stripe
    'produce': ('minecraft:item/apple', 'minecraft:item/carrot', 'minecraft:item/potato'),
    'fish': ('minecraft:item/cod', 'minecraft:item/salmon', 'minecraft:item/tropical_fish'),
    'bakery': ('minecraft:item/bread', 'minecraft:item/cookie', 'minecraft:item/pumpkin_pie'),
    'cloth': ('minecraft:block/red_wool', 'minecraft:block/light_blue_wool', 'minecraft:block/yellow_wool'),
    'gear': ('minecraft:item/iron_sword', 'minecraft:item/iron_chestplate', 'minecraft:item/iron_pickaxe'),
}


def _pile(x0, z0, x1, z1, y, tex, rng):
    """a heap of goods on a crate: small flat sprites at a few heights, so it reads as a mound"""
    out = []
    cols, rows = 3, 3
    w, d = (x1 - x0) / cols, (z1 - z0) / rows
    for i in range(cols):
        for j in range(rows):
            cx = x0 + (i + 0.5) * w + rng.uniform(-0.6, 0.6)
            cz = z0 + (j + 0.5) * d + rng.uniform(-0.6, 0.6)
            lift = 1.6 - 0.9 * (abs(i - 1) + abs(j - 1)) / 2.0 + rng.uniform(-0.2, 0.2)
            h = y + max(0.15, lift)
            e = face_box([round(cx - w * 0.62, 3), round(h - 0.1, 3), round(cz - d * 0.62, 3)],
                         [round(cx + w * 0.62, 3), round(h, 3), round(cz + d * 0.62, 3)], tex,
                         {'up': (tex, [0, 0, 16, 16])})
            for f in ('north', 'south', 'east', 'west', 'down'):
                del e['faces'][f]
            e['shade'] = False
            out.append(e)
    return out


def _rolls(x0, z0, x1, z1, y, tex):
    """bolts of cloth lying side by side on a crate"""
    out = []
    n = 3
    w = (x1 - x0) / n
    for i in range(n):
        a = x0 + i * w + 0.3
        out.append(box([round(a, 3), y, z0 + 0.5], [round(a + w - 0.6, 3), y + 3.2, z1 - 0.5], tex))
    return out


def stall():
    """A market stall over three by three blocks (front = south, +z): a plank counter along the front row with three
    crates of goods, a striped awning sloping down to the front with a scalloped flap, four posts, a lantern under the
    awning, crates and a barrel at the back. Model y = -16 is the ground (the display lifts it by 1.5 blocks), and
    the counter fills exactly the front row of cells, so the world can put barriers under it.
    Textures by name: #aw awning, #va valance, #g1..#g3 the goods; the variants (stall_*) only change those."""
    W, P, T, L = '#w', '#p', '#t', '#l'
    els = []
    # counter in the front row (z 16..32): a plinth, a planked body, a top board with a little overhang
    els.append(box([-15.5, -16.0, 17.0], [31.5, -14.0, 31.5], W))
    els += tiled([-15.0, -14.0, 17.5], [31.0, -1.5, 31.0], P)
    els += tiled([-16.0, -1.5, 16.5], [32.0, 0.5, 32.0], T)
    # the striped drape over the front of the counter
    drape = tiled([-12.0, -11.0, 31.0], [28.0, -1.5, 31.4], '#va')
    for e in drape:
        e['faces']['south']['uv'] = [0, 0, 16, 9]
        e['faces']['north']['uv'] = [0, 0, 16, 9]
    els += drape
    # three crates of goods on the counter, and the goods heaped on them
    rng = random.Random(9)
    for i, (x0, x1) in enumerate(((-13.0, -2.0), (2.5, 13.5), (18.0, 29.0))):
        crate = box([x0, 0.5, 18.5], [x1, 5.5, 29.5], '#c')
        for f in crate['faces']:
            crate['faces'][f]['uv'] = [0, 0, 16, 16]
        els.append(crate)
        g = '#g%d' % (i + 1)
        els += _pile(x0 + 0.6, 19.0, x1 - 0.6, 29.0, 5.5, g, rng)
    # posts: front corners up to the awning, back corners to the top
    for x in (-16.0, 30.0):
        els.append(box([x, -16.0, 29.5], [x + 2.0, 18.0, 31.5], W))
        els.append(box([x, -16.0, -15.0], [x + 2.0, 32.0, -13.0], W))
        # a side rail at counter height and a brace under the awning
        els.append(box([x + 0.3, -3.0, -13.0], [x + 1.7, -1.5, 29.5], W))
    # the awning: one striped sheet sloping down to the front, and the flap hanging from its front edge
    roof = tiled([-16.0, 27.0, -16.0], [32.0, 28.0, 32.0], '#aw',
                 rot={'angle': 22.5, 'axis': 'x', 'origin': [8, 27, 8]})
    els += roof
    flap = tiled([-16.0, 11.0, 29.9], [32.0, 17.6, 30.3], '#va')
    for e in flap:
        e['faces']['south']['uv'] = [0, 0, 16, 16]
        e['faces']['north']['uv'] = [0, 0, 16, 16]
        e['shade'] = False
    els += flap
    # a lantern on a short chain under the middle of the awning
    els += [
        box([7.6, 22.0, 9.6], [8.4, 26.4, 10.4], '#i'),
        box([5.6, 21.0, 7.6], [10.4, 22.0, 12.4], '#i'),
        box([6.2, 16.0, 8.2], [9.8, 21.0, 11.8], L),
        box([5.8, 15.2, 7.8], [10.2, 16.0, 12.2], '#i'),
    ]
    # the stallholder's stock at the back: a barrel and stacked crates
    els.append(face_box([18.0, -16.0, -10.0], [29.0, -3.0, 1.0], '#b',
                        {'up': ('#bt', [0, 0, 16, 16]), 'down': ('#bt', [0, 0, 16, 16])}))
    for frm, to in (([-13.0, -16.0, -11.0], [-2.0, -5.0, 0.0]), ([-11.5, -5.0, -9.5], [-3.5, 3.0, -1.5]),
                    ([0.0, -16.0, -12.0], [8.0, -8.0, -4.0])):
        c = box(frm, to, '#c')
        for f in c['faces']:
            c['faces'][f]['uv'] = [0, 0, 16, 16]
        els.append(c)
    tex = {'w': WOOD_DARK, 'p': 'minecraft:block/spruce_planks', 't': 'minecraft:block/stripped_spruce_log',
           'c': NS + 'crate', 'i': IRON, 'l': GLOW, 'b': 'minecraft:block/barrel_side',
           'bt': 'minecraft:block/barrel_top', 'aw': NS + 'awning_produce', 'va': NS + 'valance_produce',
           'g1': 'minecraft:item/apple', 'g2': 'minecraft:item/carrot', 'g3': 'minecraft:item/potato'}
    return model(tex, els, particle='minecraft:block/spruce_planks')


def stall_variant(kind, base):
    g1, g2, g3 = STALL_GOODS[kind]
    out = child(base['elements'], NS + 'stall', {'aw': NS + 'awning_' + kind, 'va': NS + 'valance_' + kind,
                                                 'g1': g1, 'g2': g2, 'g3': g3})
    return out


# ----------------------------------------------------------------------------- main

def check(name, m):
    els = m.get('elements', [])
    for e in els:
        if min(e['from'] + e['to']) < -16 or max(e['from'] + e['to']) > 32:
            raise SystemExit('%s: element %s .. %s is outside -16..32' % (name, e['from'], e['to']))
        rot = e.get('rotation')
        if rot and rot.get('angle') not in (-45, -22.5, 0, 22.5, 45):
            raise SystemExit('%s: rotation angle %s is not allowed' % (name, rot.get('angle')))
    for view, t in m.get('display', {}).items():
        if any(abs(v) > 80 for v in t['translation']) or any(v > 4 for v in t['scale']):
            raise SystemExit('%s: %s transform out of range %s' % (name, view, t))


def main():
    os.makedirs(MODELS, exist_ok=True)
    paint_textures()
    hub_bench = hub.bench()
    models = {
        'lamp_post': lamp_post(),
        'stone_lantern': child(hub.stone_lantern()['elements'], 'aetherion:item/hub/stone_lantern'),
        'paper_lantern': child(hub.paper_lantern()['elements'], 'aetherion:item/hub/paper_lantern'),
        'bench': child(hub_bench['elements'], 'aetherion:item/hub/bench'),
        'telescope': child(hub.telescope()['elements'], 'aetherion:item/hub/telescope'),
        'bell_post': bell_post(),
        'bell': child(hub.wind_bell()['elements'], 'aetherion:item/hub/wind_bell'),
        'anchor': anchor(),
        'crates': crates(),
        'net_barrel': net_barrel(),
        'bollard': bollard(),
        'planter': planter(),
        'wheel_stand': wheel_stand(),
        'wheel': wheel(),
        'flag_pole': flag_pole(),
        'flag': flag(),
        'buoy': buoy(),
        'golden_anchor': anchor(gold=True),
        'globe_stand': globe_stand(),
        'globe': globe(),
        'model_stand': model_stand(),
        'gondola': gondola(),
        'propeller': propeller(),
    }
    for paint in PAINTS:
        models['envelope_' + paint] = envelope(paint)
    # parents that are never shown on their own (no code): the variants point at them
    bases = {'stall': stall()}
    for kind in STALL_GOODS:
        models['stall_' + kind] = stall_variant(kind, bases['stall'])
    for name, m in list(models.items()) + list(bases.items()):
        check(name, m)
    assert set(models) == set(CODES), sorted(set(models) ^ set(CODES))
    models.update(bases)
    for name, m in models.items():
        with open(os.path.join(MODELS, name + '.json'), 'w', encoding='utf-8', newline='\n') as f:
            json.dump(m, f, indent=1)
            f.write('\n')
    icons_path = os.path.join(HERE, 'gui_icons.json')
    with open(icons_path, encoding='utf-8') as f:
        icons = json.load(f)
    icons[MATERIAL] = [[code, NS + name] for name, code in sorted(CODES.items(), key=lambda kv: kv[1])]
    with open(icons_path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(icons, f, indent=2, sort_keys=True)
        f.write('\n')
    print('wrote %d models (%d bases), %d codes on %s' % (len(models), len(bases), len(CODES), MATERIAL))


if __name__ == '__main__':
    main()
