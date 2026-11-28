#!/usr/bin/env python3
"""Hub props for the sky-isle hub (2026-11-26): item models shown by AetherionPit through item displays.

    python gen_hub_props.py

Writes assets/aetherion/models/item/hub/*.json and assets/aetherion/textures/item/hub/*.png under
AetherionItems/resourcepack, and the CustomModelData entries for minecraft:disc_fragment_5 into gui_icons.json
(build_served_pack.py merges them into the served pack). The codes are mirrored in de.aetherion.pit.hub.HubModels.

Models are drawn in model space (16 px = 1 block) and shown with ItemDisplayTransform.NONE, so the plugin
scales and places them freely. Most faces reuse vanilla block textures; only the scroll paper is painted here.
"""
import json
import math
import os
import random

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.normpath(os.path.join(HERE, '..', 'resourcepack', 'assets', 'aetherion'))
MODELS = os.path.join(PACK, 'models', 'item', 'hub')
TEX = os.path.join(PACK, 'textures', 'item', 'hub')
MATERIAL = 'disc_fragment_5'

CODES = {
    'scroll_paper': 8101,
    'scroll_roller': 8102,
    'lamp_post': 8103,
    'sign_board': 8104,
    'duckling': 8105,
    'crystal': 8106,
    'sign_post': 8107,
    'rune_ring': 8108,
    'scroll_paper_dark': 8109,
    # round 4 (2026-11-27): the Discord owl post, the tinkerer's chest (modpack), the storm orb (Sky Brawl)
    'owl_body': 8110,
    'owl_head': 8111,
    'owl_head_blink': 8112,
    'owl_wing': 8113,
    'envelope': 8114,
    'owl_perch': 8115,
    'chest_base': 8116,
    'chest_lid': 8117,
    'storm_orb': 8118,
    # round 5 (2026-11-28): benches, the scroll stand, name plaques, lanterns, the wind bell, the telescope,
    # the cloud of the Sky Path, and the sky events (the sky ship and the dragon)
    'bench': 8119,
    'scroll_post': 8120,
    'scroll_bar': 8121,
    'scroll_roller_top': 8122,
    'plaque': 8123,
    'paper_lantern': 8124,
    'stone_lantern': 8125,
    'wind_bell': 8126,
    'telescope': 8127,
    'ship_hull': 8128,
    'ship_sail': 8129,
    'ship_fin': 8130,
    'dragon_head': 8131,
    'dragon_body': 8132,
    'dragon_legs': 8133,
    'dragon_tail': 8134,
    'cloud_puff': 8135,
}


def face_all(tex, uv=None, cull=False):
    f = {'texture': tex}
    if uv:
        f['uv'] = uv
    return {d: dict(f) for d in ('north', 'south', 'east', 'west', 'up', 'down')}


def _uv(frm, to, face):
    """a uv window inside 0..16 of the face's size, so elements outside the unit cube never sample the atlas"""
    sx, sy, sz = (abs(to[i] - frm[i]) for i in range(3))
    w, h = {'north': (sx, sy), 'south': (sx, sy), 'east': (sz, sy), 'west': (sz, sy),
            'up': (sx, sz), 'down': (sx, sz)}[face]
    w, h = min(16.0, max(0.25, w)), min(16.0, max(0.25, h))
    u0, v0 = (16 - w) / 2, (16 - h) / 2
    return [round(u0, 3), round(v0, 3), round(u0 + w, 3), round(v0 + h, 3)]


def box(frm, to, tex, rot=None, uv=None, shade=True):
    faces = {}
    for d in ('north', 'south', 'east', 'west', 'up', 'down'):
        faces[d] = {'texture': tex, 'uv': list(uv) if uv else _uv(frm, to, d)}
    e = {'from': frm, 'to': to, 'faces': faces}
    if rot:
        e['rotation'] = rot
    if not shade:
        e['shade'] = False
    return e


def model(textures, elements, particle=None):
    tx = dict(textures)
    tx['particle'] = particle or next(iter(textures.values()))
    return {'textures': tx, 'elements': elements,
            'display': {'fixed': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [1, 1, 1]}}}


# ----------------------------------------------------------------------------- textures

def parchment(path, dark=False, size=64, seed=7):
    rng = random.Random(seed)
    img = Image.new('RGBA', (size, size))
    px = img.load()
    base = (236, 222, 184) if not dark else (58, 44, 66)
    edge = (205, 176, 120) if not dark else (36, 26, 44)
    for y in range(size):
        streak = rng.uniform(-6, 6)
        for x in range(size):
            dx = min(x, size - 1 - x) / (size / 2)
            dy = min(y, size - 1 - y) / (size / 2)
            d = min(dx, dy)
            t = max(0.0, 1.0 - d * 3.2) ** 1.6
            n = rng.uniform(-7, 7) + streak * 0.6
            c = [base[i] * (1 - t) + edge[i] * t + n for i in range(3)]
            px[x, y] = tuple(int(max(0, min(255, v))) for v in c) + (255,)
    ink = (128, 92, 48) if not dark else (176, 140, 230)
    gold = (196, 150, 58) if not dark else (232, 196, 110)
    m = 5
    for x in range(m, size - m):
        for y in (m, size - 1 - m):
            px[x, y] = ink + (255,)
    for y in range(m, size - m):
        for x in (m, size - 1 - m):
            px[x, y] = ink + (255,)
    for (cx, cy) in ((m, m), (size - 1 - m, m), (m, size - 1 - m), (size - 1 - m, size - 1 - m)):
        for dx in range(-2, 3):
            for dy in range(-2, 3):
                if abs(dx) + abs(dy) <= 2:
                    px[cx + dx, cy + dy] = gold + (255,)
    # burnt rim: ragged outermost pixels
    for i in range(size):
        for (x, y) in ((i, 0), (i, size - 1), (0, i), (size - 1, i)):
            if rng.random() < 0.55:
                r, g, b, a = px[x, y]
                px[x, y] = (int(r * 0.62), int(g * 0.55), int(b * 0.45), 255)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)


# ----------------------------------------------------------------------------- models

def scroll_paper(dark=False):
    t = 'aetherion:item/hub/parchment_dark' if dark else 'aetherion:item/hub/parchment'
    e = box([0, 0, 7.9], [16, 16, 8.1], '#p', uv=[0, 0, 16, 16], shade=False)
    return model({'p': t}, [e])


def scroll_roller():
    wood = 'minecraft:block/stripped_dark_oak_log'
    gold = 'minecraft:block/gold_block'
    els = [
        box([-0.5, 7.2, 7.2], [16.5, 8.8, 8.8], '#w', uv=[0, 6, 16, 10]),
        box([-1.8, 6.6, 6.6], [-0.5, 9.4, 9.4], '#g'),
        box([16.5, 6.6, 6.6], [17.8, 9.4, 9.4], '#g'),
        box([-2.6, 7.3, 7.3], [-1.8, 8.7, 8.7], '#g'),
        box([17.8, 7.3, 7.3], [18.6, 8.7, 8.7], '#g'),
    ]
    return model({'w': wood, 'g': gold}, els)


def lamp_post():
    """slim elven lamp post with a swan-neck arm; the lantern itself is a separate glowing block display"""
    pole = 'minecraft:block/stripped_dark_oak_log'
    base = 'minecraft:block/polished_deepslate'
    gold = 'minecraft:block/gold_block'
    leaf = 'minecraft:block/flowering_azalea_leaves'
    els = [
        box([5, 0, 5], [11, 1.5, 11], '#b'),
        box([6, 1.5, 6], [10, 3, 10], '#b'),
        box([6.8, 3, 6.8], [9.2, 4, 9.2], '#g'),
        box([7.3, 4, 7.3], [8.7, 29, 8.7], '#p', uv=[6, 0, 8, 16]),
        box([7, 11, 7], [9, 11.8, 9], '#g'),
        box([7, 21, 7], [9, 21.8, 9], '#g'),
        box([7, 29, 7], [9, 30, 9], '#g'),
        box([7.5, 30, 7.5], [8.5, 31.5, 8.5], '#g'),
        # swan neck: a rising brace and the horizontal arm
        box([8.2, 22.5, 7.55], [9.2, 28.5, 8.45], '#p', rot={'angle': -45, 'axis': 'z', 'origin': [8.7, 25, 8]}),
        box([8.7, 27.6, 7.5], [14.2, 28.6, 8.5], '#p', uv=[0, 7, 16, 9]),
        box([13.6, 26.8, 7.3], [14.8, 29.2, 8.7], '#g'),
        box([13.85, 25.2, 7.85], [14.55, 26.8, 8.15], '#g'),
        # a little leaf tuft where the arm meets the pole
        box([6.6, 26.2, 6.6], [9.4, 27.8, 9.4], '#l', rot={'angle': 22.5, 'axis': 'y', 'origin': [8, 27, 8]}),
    ]
    return model({'p': pole, 'b': base, 'g': gold, 'l': leaf}, els, particle=pole)


def sign_post():
    pole = 'minecraft:block/stripped_spruce_log'
    gold = 'minecraft:block/gold_block'
    els = [
        box([6.5, 0, 6.5], [9.5, 1, 9.5], '#p'),
        box([7.2, 0, 7.2], [8.8, 30, 8.8], '#p', uv=[6, 0, 9, 16]),
        box([7, 30, 7], [9, 31, 9], '#g'),
        box([7.4, 31, 7.4], [8.6, 32, 8.6], '#g'),
    ]
    return model({'p': pole, 'g': gold}, els, particle=pole)


def sign_board():
    """arrow board, 16 px long, pointing towards +x; text displays sit on both faces"""
    wood = 'minecraft:block/spruce_planks'
    dark = 'minecraft:block/dark_oak_planks'
    els = [
        box([0, 0, 7.4], [13, 4.5, 8.6], '#w', uv=[0, 4, 13, 8.5]),
        box([12.2, 0.75, 7.45], [15.2, 3.75, 8.55], '#w', rot={'angle': 45, 'axis': 'z', 'origin': [13.2, 2.25, 8]}),
        box([-0.3, -0.3, 7.3], [13, 0.3, 8.7], '#d'),
        box([-0.3, 4.2, 7.3], [13, 4.8, 8.7], '#d'),
        box([-0.6, -0.3, 7.3], [0, 4.8, 8.7], '#d'),
    ]
    return model({'w': wood, 'd': dark}, els, particle=wood)


def duckling():
    y = 'minecraft:block/yellow_concrete'
    o = 'minecraft:block/orange_concrete'
    k = 'minecraft:block/black_concrete'
    els = [
        box([5, 0, 5], [11, 4, 10.5], '#y'),
        box([10.5, 2.5, 6.5], [12.5, 5, 9], '#y', rot={'angle': 22.5, 'axis': 'z', 'origin': [11, 3, 7.75]}),
        box([4, 4, 5.75], [8.5, 8.5, 9.75], '#y'),
        box([2, 5.2, 6.75], [4, 6.4, 8.75], '#o'),
        box([4.6, 6.6, 5.55], [5.6, 7.6, 5.75], '#k'),
        box([4.6, 6.6, 9.75], [5.6, 7.6, 9.95], '#k'),
        box([6.2, 1.2, 4.6], [9.8, 3.4, 5], '#y'),
        box([6.2, 1.2, 10.5], [9.8, 3.4, 10.9], '#y'),
    ]
    return model({'y': y, 'o': o, 'k': k}, els, particle=y)


def crystal():
    a = 'minecraft:block/amethyst_block'
    c = 'minecraft:block/calcite'
    els = [
        box([6.2, 2, 6.2], [9.8, 13, 9.8], '#a', rot={'angle': 45, 'axis': 'y', 'origin': [8, 8, 8]}),
        box([6.9, 13, 6.9], [9.1, 16, 9.1], '#a', rot={'angle': 45, 'axis': 'y', 'origin': [8, 8, 8]}),
        box([7.4, 0, 7.4], [8.6, 2, 8.6], '#a', rot={'angle': 45, 'axis': 'y', 'origin': [8, 8, 8]}),
        box([9.2, 4, 7.2], [11, 9, 8.8], '#a', rot={'angle': -22.5, 'axis': 'z', 'origin': [9.5, 5, 8]}),
        box([5, 3, 7.2], [6.8, 7, 8.8], '#a', rot={'angle': 22.5, 'axis': 'z', 'origin': [6.5, 4, 8]}),
    ]
    return model({'a': a, 'c': c}, els, particle=a)


def rune_ring():
    """flat ring of 12 small glowing tiles, drawn around the y axis (spun by the plugin)"""
    g = 'minecraft:block/prismarine'
    s = 'minecraft:block/sea_lantern'
    els = []
    import math
    for k in range(12):
        ang = 2 * math.pi * k / 12
        cx, cz = 8 + 7 * math.cos(ang), 8 + 7 * math.sin(ang)
        els.append(box([round(cx - 0.6, 2), 7.6, round(cz - 0.6, 2)], [round(cx + 0.6, 2), 8.4, round(cz + 0.6, 2)],
                       '#s' if k % 3 == 0 else '#g'))
    return model({'g': g, 's': s}, els, particle=g)


# ----------------------------------------------------------------------------- round 4 textures (painted, 16 px)

BLURPLE = (88, 101, 242)
BLURPLE_D = (61, 70, 178)
BLURPLE_DD = (42, 47, 128)
BLURPLE_L = (138, 148, 250)
LAVENDER = (206, 210, 252)


def _img(size=16, fill=(0, 0, 0, 0)):
    img = Image.new('RGBA', (size, size), fill)
    return img, img.load()


def _save(img, name):
    os.makedirs(TEX, exist_ok=True)
    img.save(os.path.join(TEX, name + '.png'))


def owl_feather(seed=21):
    """blurple plumage: scalloped feather rows, darker tips, a few light flecks"""
    rng = random.Random(seed)
    img, px = _img()
    for y in range(16):
        row = y // 3
        for x in range(16):
            off = (row % 2) * 2
            u = (x + off) % 4
            tip = (y % 3 == 2) and u in (1, 2)
            edge = (y % 3 == 2)
            c = BLURPLE_D if edge else BLURPLE
            if tip:
                c = BLURPLE_DD
            if (y % 3 == 0) and u == 1:
                c = BLURPLE_L
            n = rng.randint(-6, 6)
            px[x, y] = tuple(max(0, min(255, v + n)) for v in c) + (255,)
    for _ in range(5):
        x, y = rng.randrange(16), rng.randrange(16)
        px[x, y] = LAVENDER + (255,)
    _save(img, 'owl_feather')


def owl_belly(seed=22):
    """pale chest with small dark chevrons"""
    rng = random.Random(seed)
    img, px = _img()
    for y in range(16):
        for x in range(16):
            n = rng.randint(-5, 5)
            px[x, y] = tuple(max(0, min(255, v + n)) for v in LAVENDER) + (255,)
    for cy in range(2, 16, 4):
        for cx in range((cy // 4) % 2 * 2 + 1, 16, 4):
            for dx, dy in ((-1, 0), (0, 1), (1, 0)):
                x, y = cx + dx, cy + dy
                if 0 <= x < 16 and 0 <= y < 16:
                    px[x, y] = BLURPLE_D + (255,)
    _save(img, 'owl_belly')


def owl_face(blink=False):
    """facial disk with two big golden eyes (or closed lids), a dark rim, beak space in the middle"""
    img, px = _img()
    for y in range(16):
        for x in range(16):
            # heart-shaped disk: two circles side by side
            d = min(((x - 4.5) ** 2 + (y - 7.5) ** 2) ** 0.5, ((x - 11.5) ** 2 + (y - 7.5) ** 2) ** 0.5)
            if d < 4.4:
                c = (244, 244, 255)
            elif d < 5.6:
                c = (190, 196, 248)
            else:
                c = BLURPLE
            px[x, y] = c + (255,)
    for ex in (4.5, 11.5):
        xs = range(int(ex - 3.5), int(ex + 4.5))
        if blink:
            for x in range(int(ex - 2), int(ex + 3)):
                px[x, 8] = (40, 34, 60, 255)
            px[int(ex - 2.5), 7] = (40, 34, 60, 255)
            px[int(ex + 2.5), 7] = (40, 34, 60, 255)
            continue
        for y in range(4, 12):
            for x in xs:
                if not 0 <= x < 16:
                    continue
                d = ((x + 0.5 - (ex + 0.5)) ** 2 + (y + 0.5 - 8.0) ** 2) ** 0.5
                if d < 1.2:
                    px[x, y] = (18, 14, 26, 255)
                elif d < 2.5:
                    px[x, y] = (255, 190, 44, 255)
                elif d < 3.2:
                    px[x, y] = (150, 84, 18, 255)
        px[int(ex) - 1, 6] = (255, 255, 255, 255)
    _save(img, 'owl_face_blink' if blink else 'owl_face')


def owl_misc():
    """left half beak/claw horn, right half the blurple wax and a darker feather for tufts"""
    img, px = _img()
    for y in range(16):
        for x in range(16):
            if x < 8:
                c = (232, 168, 58) if y < 8 else (64, 54, 70)
            else:
                c = BLURPLE_DD if y < 8 else (120, 130, 248)
            px[x, y] = c + (255,)
    _save(img, 'owl_misc')


def envelope_tex():
    img, px = _img()
    for y in range(16):
        for x in range(16):
            c = (246, 236, 212)
            if y in (0, 15) or x in (0, 15):
                c = (214, 196, 158)
            # flap lines from the top corners to the middle
            if abs((y - 1) - abs(x - 7.5) * 0.9) < 0.6 and y < 9:
                c = (200, 180, 140)
            px[x, y] = c + (255,)
    for y in range(7, 12):
        for x in range(6, 10):
            d = ((x - 7.5) ** 2 + (y - 9) ** 2) ** 0.5
            if d < 2.3:
                px[x, y] = (BLURPLE if d < 1.5 else BLURPLE_D) + (255,)
    _save(img, 'envelope')


def chest_tex():
    """warm planks with dark seams, gold bands and corner studs; the lid gets a lock plate"""
    rng = random.Random(31)
    for name, lock in (('chest_wood', False), ('chest_lid', True)):
        img, px = _img()
        for y in range(16):
            for x in range(16):
                plank = y // 4
                base = (150, 96, 52) if plank % 2 == 0 else (138, 86, 46)
                n = rng.randint(-8, 8)
                c = tuple(max(0, min(255, v + n)) for v in base)
                if y % 4 == 3:
                    c = (84, 50, 26)
                if x in (0, 15) or y in (0, 15):
                    c = (212, 164, 64)
                if (x in (1, 14)) and (y in (1, 14)):
                    c = (255, 226, 130)
                px[x, y] = c + (255,)
        if lock:
            for y in range(10, 16):
                for x in range(6, 10):
                    px[x, y] = (226, 182, 80, 255) if (x in (6, 9) or y in (10, 15)) else (196, 150, 58, 255)
            px[7, 12] = px[8, 12] = (40, 26, 16, 255)
            px[7, 13] = (40, 26, 16, 255)
        _save(img, name)


def storm_tex():
    rng = random.Random(41)
    img, px = _img()
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            swirl = (x * 3 + y * 5 + int(d * 4)) % 7
            c = (120, 236, 255) if swirl < 2 else ((60, 160, 220) if swirl < 5 else (210, 252, 255))
            n = rng.randint(-10, 10)
            px[x, y] = tuple(max(0, min(255, v + n)) for v in c) + (255,)
    _save(img, 'storm')


# ----------------------------------------------------------------------------- round 4 models

def face_box(frm, to, tex_all, faces_override=None, rot=None):
    """box with per-face textures: faces_override maps face -> (texture, uv or None)"""
    e = box(frm, to, tex_all, rot=rot)
    for face, (tex, uv) in (faces_override or {}).items():
        e['faces'][face] = {'texture': tex, 'uv': list(uv) if uv else _uv(frm, to, face)}
    return e


def owl_body():
    """the body around the model centre; front = south (+z). Feet grip at y=0."""
    F, B, M = '#f', '#b', '#m'
    els = [
        face_box([4, 1, 5], [12, 10, 11], F, {'south': (B, [2, 1, 14, 15])}),
        face_box([4.6, 9.5, 5.4], [11.4, 11.5, 10.6], F),
        # tail fan behind
        face_box([5.5, 0, 3.6], [10.5, 4.5, 5], F, rot={'angle': -22.5, 'axis': 'x', 'origin': [8, 4, 5]}),
        # talons gripping the perch
        face_box([5, 0, 8.6], [7, 1, 11.4], M, {f: (M, [1, 9, 7, 15]) for f in ('north', 'south', 'east', 'west', 'up', 'down')}),
        face_box([9, 0, 8.6], [11, 1, 11.4], M, {f: (M, [1, 9, 7, 15]) for f in ('north', 'south', 'east', 'west', 'up', 'down')}),
    ]
    return model({'f': 'aetherion:item/hub/owl_feather', 'b': 'aetherion:item/hub/owl_belly',
                  'm': 'aetherion:item/hub/owl_misc'}, els, particle='aetherion:item/hub/owl_feather')


def owl_head(blink=False):
    """pivot at the neck = model centre (8, 8, 8); the face looks south (+z)"""
    F, K, M = '#f', '#k', '#m'
    els = [
        face_box([3.5, 8, 4.5], [12.5, 15, 11.5], F, {'south': (K, [0, 1, 16, 15])}),
        # ear tufts
        face_box([3.6, 14.5, 7], [5.6, 17.5, 9], F, {f: ('#m', [9, 1, 15, 7]) for f in ('north', 'south', 'east', 'west', 'up')},
                 rot={'angle': 22.5, 'axis': 'z', 'origin': [4.6, 15, 8]}),
        face_box([10.4, 14.5, 7], [12.4, 17.5, 9], F, {f: ('#m', [9, 1, 15, 7]) for f in ('north', 'south', 'east', 'west', 'up')},
                 rot={'angle': -22.5, 'axis': 'z', 'origin': [11.4, 15, 8]}),
        # beak
        face_box([7.3, 9.6, 11.4], [8.7, 11.4, 12.4], M, {f: (M, [1, 1, 7, 7]) for f in ('north', 'south', 'east', 'west', 'up', 'down')}),
    ]
    face = 'aetherion:item/hub/owl_face_blink' if blink else 'aetherion:item/hub/owl_face'
    return model({'f': 'aetherion:item/hub/owl_feather', 'k': face, 'm': 'aetherion:item/hub/owl_misc'}, els,
                 particle='aetherion:item/hub/owl_feather')


def owl_wing():
    """one wing hanging from the shoulder at the model centre; flapping rotates it about z"""
    els = [
        face_box([7.4, 1.5, 5.4], [8.6, 8.4, 10.6], '#f', {'east': ('#b', [3, 2, 13, 14])}),
        face_box([7.5, 0, 6.2], [8.5, 1.6, 9.6], '#f'),
    ]
    return model({'f': 'aetherion:item/hub/owl_feather', 'b': 'aetherion:item/hub/owl_belly'}, els,
                 particle='aetherion:item/hub/owl_feather')


def envelope():
    e = box([3, 4.5, 7.8], [13, 11.5, 8.2], '#e', uv=[0, 0, 16, 16], shade=False)
    return model({'e': 'aetherion:item/hub/envelope'}, [e])


def owl_perch():
    """falconer's perch: stone foot, dark post, birch cross bar wrapped in rope, a little letter box"""
    st, po, bar, rope, gold = '#s', '#p', '#c', '#r', '#g'
    els = [
        box([3, 0, 3], [13, 2, 13], st),
        box([4.5, 2, 4.5], [11.5, 3, 11.5], st),
        box([7, 3, 7], [9, 26, 9], po, uv=[6, 0, 8, 16]),
        box([6.6, 12, 6.6], [9.4, 13, 9.4], gold),
        box([0, 26, 7.1], [16, 27.8, 8.9], bar, uv=[0, 6, 16, 8]),
        box([3.6, 25.8, 6.9], [5.0, 28.0, 9.1], rope),
        box([11.0, 25.8, 6.9], [12.4, 28.0, 9.1], rope),
        box([6.8, 25.6, 6.8], [9.2, 28.2, 9.2], gold),
        # letter box hanging on the post, letters peeking out
        box([5.2, 15, 9], [10.8, 20, 12.4], po),
        box([5.0, 19.8, 8.8], [11.0, 20.6, 12.6], gold),
        face_box([6.2, 20.6, 10.0], [7.8, 22.6, 10.4], '#e', {f: ('#e', [2, 2, 14, 14]) for f in ('north', 'south')}),
        face_box([8.4, 20.6, 10.6], [9.8, 22.0, 11.0], '#e', {f: ('#e', [2, 2, 14, 14]) for f in ('north', 'south')}),
    ]
    return model({'s': 'minecraft:block/polished_deepslate', 'p': 'minecraft:block/stripped_dark_oak_log',
                  'c': 'minecraft:block/stripped_birch_log', 'r': 'minecraft:block/stripped_bamboo_block',
                  'g': 'minecraft:block/gold_block', 'e': 'aetherion:item/hub/envelope'}, els,
                 particle='minecraft:block/stripped_dark_oak_log')


def chest_base():
    """chest body, open at the top: the treasure inside glows (gold, a gem or two) and shows when the lid lifts"""
    W, T = '#w', '#t'
    body = box([1, 0, 3], [15, 9, 13], W, uv=[0, 3, 16, 16])
    del body['faces']['up']
    els = [
        body,
        box([0.6, 0, 2.6], [1.6, 9.2, 3.6], T),
        box([14.4, 0, 2.6], [15.4, 9.2, 3.6], T),
        box([0.6, 0, 12.4], [1.6, 9.2, 13.4], T),
        box([14.4, 0, 12.4], [15.4, 9.2, 13.4], T),
        box([1.6, 9, 3], [14.4, 9.4, 3.6], T),
        box([1.6, 9, 12.4], [14.4, 9.4, 13], T),
        box([1.2, 7.6, 3.4], [14.8, 8.5, 12.6], '#i'),
        box([3.5, 8.5, 5], [5.3, 10.2, 6.8], '#a', rot={'angle': 22.5, 'axis': 'y', 'origin': [4.4, 9, 5.9]}),
        box([10.2, 8.5, 8.6], [11.8, 9.8, 10.2], '#e', rot={'angle': -22.5, 'axis': 'y', 'origin': [11, 9, 9.4]}),
        box([7, 8.5, 6], [9.4, 9.1, 8.4], T),
    ]
    return model({'w': 'aetherion:item/hub/chest_wood', 't': 'minecraft:block/gold_block',
                  'i': 'minecraft:block/glowstone', 'a': 'minecraft:block/amethyst_block',
                  'e': 'minecraft:block/emerald_block'}, els, particle='aetherion:item/hub/chest_wood')


def chest_lid():
    """the lid hinged at the back edge = model centre (8, 8, 8); closed it covers z 3..13 towards +z"""
    L = '#l'
    els = [
        face_box([1, 8, 8], [15, 12, 18], L, {'south': (L, [0, 4, 16, 16]), 'up': (L, [0, 0, 16, 16])}),
        box([0.6, 7.8, 7.6], [1.6, 12.4, 18.4], '#t'),
        box([14.4, 7.8, 7.6], [15.4, 12.4, 18.4], '#t'),
    ]
    return model({'l': 'aetherion:item/hub/chest_lid', 't': 'minecraft:block/gold_block'}, els,
                 particle='aetherion:item/hub/chest_lid')


def storm_orb():
    s = '#s'
    els = [
        box([4, 4, 4], [12, 12, 12], s, rot={'angle': 45, 'axis': 'y', 'origin': [8, 8, 8]}),
        box([5, 5, 5], [11, 11, 11], s, rot={'angle': 45, 'axis': 'x', 'origin': [8, 8, 8]}),
        box([6.5, 1, 6.5], [9.5, 15, 9.5], '#c', rot={'angle': 45, 'axis': 'y', 'origin': [8, 8, 8]}),
    ]
    return model({'s': 'aetherion:item/hub/storm', 'c': 'minecraft:block/sea_lantern'}, els,
                 particle='aetherion:item/hub/storm')


# ============================================================================= round 5 (2026-11-28)

def tiled(frm, to, tex, rot=None, shade=True, step=16.0):
    """a long box cut into pieces of at most `step` px, so a 16 px texture keeps its grain on big props"""
    out = []
    cuts = []
    for i in range(3):
        a, b = frm[i], to[i]
        n = max(1, int(math.ceil((b - a) / step - 1e-6)))
        cuts.append([(a + (b - a) * k / n, a + (b - a) * (k + 1) / n) for k in range(n)])
    for (x0, x1) in cuts[0]:
        for (y0, y1) in cuts[1]:
            for (z0, z1) in cuts[2]:
                out.append(box([round(x0, 3), round(y0, 3), round(z0, 3)], [round(x1, 3), round(y1, 3), round(z1, 3)], tex,
                               rot=rot, shade=shade))
    return out


def _paint(name, seed, vary, fn):
    rng = random.Random(seed)
    img, px = _img()
    for y in range(16):
        for x in range(16):
            c = fn(x, y)
            n = rng.randint(-vary, vary)
            px[x, y] = tuple(max(0, min(255, v + n)) for v in c[:3]) + (255,)
    _save(img, name)


def round5_textures():
    def lantern(x, y):
        """paper lantern: warm glow, darker ribs and rims"""
        if y in (0, 15):
            return (120, 62, 40)
        if x % 5 == 0:
            return (226, 150, 70)
        d = abs(y - 7.5) / 8.0
        return (255, int(214 - 40 * d), int(120 - 50 * d))
    _paint('lantern_paper', 51, 5, lantern)

    def toro(x, y):
        """stone lantern window: a glowing pane behind a stone cross"""
        if x in (0, 15) or y in (0, 15) or x in (7, 8) or y in (7, 8):
            return (112, 112, 116)
        return (255, 214, 120)
    _paint('toro_light', 52, 6, toro)

    def ship(x, y):
        """sky ship: pale elven planks, dark seams, a gold line near the top"""
        if y == 2:
            return (232, 190, 96)
        if y % 5 == 4:
            return (150, 118, 92)
        if (x + (y // 5) * 5) % 8 == 0:
            return (176, 146, 116)
        return (222, 198, 168)
    _paint('ship_wood', 53, 6, ship)

    def sail(x, y):
        """sail: cream cloth, two rose stripes, a gold star in the middle"""
        c = (246, 236, 220)
        if y in (2, 3, 12, 13):
            c = (226, 138, 170)
        if (abs(x - 7.5) + abs(y - 7.5) < 2.2 or (abs(x - 7.5) < 0.6 and abs(y - 7.5) < 3.6)
                or (abs(y - 7.5) < 0.6 and abs(x - 7.5) < 3.6)):
            c = (196, 150, 58)
        return c
    _paint('ship_sail', 54, 4, sail)

    def scale(x, y):
        """the dragon: violet scales in rows"""
        u = (x + ((y // 4) % 2) * 2) % 4
        c = (98, 72, 190)
        if y % 4 == 3:
            c = (62, 44, 138)
        if y % 4 == 3 and u in (1, 2):
            c = (44, 30, 104)
        if y % 4 == 0 and u == 1:
            c = (150, 126, 236)
        return c
    _paint('dragon_scale', 55, 7, scale)

    def belly(x, y):
        return (196, 168, 120) if x % 4 == 3 else (244, 226, 180)
    _paint('dragon_belly', 56, 5, belly)

    def mane(x, y):
        """the dragon's mane and ridge: rose gold, lighter strands, darker tips"""
        c = (244, 176, 160)
        if x % 3 == 1:
            c = (255, 216, 176)
        if y > 12:
            c = (214, 124, 146)
        return c
    _paint('dragon_mane', 57, 5, mane)

    def cloud(x, y):
        t = (x * 5 + y * 3 + (x * y) % 3) % 11
        return (232, 238, 250) if t < 2 else (252, 253, 255)
    _paint('cloud', 58, 3, cloud)


W_DARK = 'minecraft:block/stripped_dark_oak_log'
W_CHERRY = 'minecraft:block/cherry_planks'
GOLD = 'minecraft:block/gold_block'
DEEP = 'minecraft:block/polished_deepslate'


def bench():
    """elven garden bench, about two blocks wide, front = south (+z); the seat is 7 px up"""
    els = []
    for x0 in (-7.0, 21.5):
        els += [
            box([x0, 0, 10.6], [x0 + 1.5, 10, 12.1], '#d'),                      # front leg up to the armrest
            box([x0, 0, 3.6], [x0 + 1.5, 15.2, 5.1], '#d'),                      # back post
            box([x0 - 0.25, 10, 3.4], [x0 + 1.75, 11.1, 12.6], '#d'),            # armrest
            box([x0 + 0.2, 1.2, 5.1], [x0 + 1.3, 2.3, 10.6], '#d'),              # foot rail
            box([x0 - 0.15, 15.2, 3.45], [x0 + 1.65, 16.1, 5.25], '#g'),         # gold cap
        ]
    for (z0, z1) in ((5.0, 7.3), (7.7, 10.0), (10.4, 12.6)):
        els += tiled([-5.6, 6, z0], [21.6, 7, z1], '#c')
    for (y0, y1) in ((8.6, 10.0), (11.0, 12.4)):
        els += tiled([-5.6, y0, 3.9], [21.6, y1, 4.7], '#c')
    els += tiled([-5.6, 13.6, 3.7], [21.6, 15.0, 4.9], '#d')
    els += tiled([-5.5, 3.0, 8.0], [21.5, 3.9, 9.0], '#d')                       # stretcher under the seat
    return model({'c': W_CHERRY, 'd': W_DARK, 'g': GOLD}, els, particle=W_CHERRY)


def scroll_post():
    """one post of the scroll stand: stone foot, slim dark shaft, gold bands, a leaf-and-ball finial; 31 px tall"""
    els = [
        box([5.6, 0, 5.6], [10.4, 1.3, 10.4], '#b'),
        box([6.5, 1.3, 6.5], [9.5, 2.6, 9.5], '#b'),
        box([7.0, 2.6, 7.0], [9.0, 3.4, 9.0], '#g'),
        box([7.35, 3.4, 7.35], [8.65, 28.6, 8.65], '#p', uv=[6, 0, 8, 16]),
        box([7.1, 12, 7.1], [8.9, 12.7, 8.9], '#g'),
        box([7.0, 28.6, 7.0], [9.0, 29.5, 9.0], '#g'),
        box([7.4, 29.5, 7.4], [8.6, 31.2, 8.6], '#g'),
        box([6.4, 27.0, 6.4], [9.6, 28.4, 9.6], '#l', rot={'angle': 22.5, 'axis': 'y', 'origin': [8, 27.7, 8]}),
    ]
    return model({'p': W_DARK, 'b': DEEP, 'g': GOLD, 'l': 'minecraft:block/flowering_azalea_leaves'}, els, particle=W_DARK)


def scroll_bar():
    """the cross bar between the two posts: 16 px long (the plugin stretches it to the scroll's width)"""
    els = [box([0, 7.35, 7.35], [16, 8.65, 8.65], '#p', uv=[0, 7, 16, 9])]
    return model({'p': W_DARK}, els, particle=W_DARK)


def scroll_roller5(top):
    """a slim roller with small brass knobs; the top one hangs on two cords from the bar"""
    els = [
        box([-0.4, 7.25, 7.25], [16.4, 8.75, 8.75], '#w', uv=[0, 6, 16, 10]),
        box([-1.1, 6.9, 6.9], [-0.4, 9.1, 9.1], '#g'),
        box([16.4, 6.9, 6.9], [17.1, 9.1, 9.1], '#g'),
    ]
    if top:
        els += [box([2.2, 8.75, 7.75], [2.7, 11.6, 8.25], '#r'), box([13.3, 8.75, 7.75], [13.8, 11.6, 8.25], '#r')]
    return model({'w': W_DARK, 'g': GOLD, 'r': 'minecraft:block/stripped_bamboo_block'}, els, particle=W_DARK)


def plaque():
    """a small name board on a stake (the owl, the chest): the board is 20 x 8 px, its middle 17 px up"""
    els = [
        box([6.6, 0, 6.6], [9.4, 1, 9.4], '#b'),
        box([7.3, 1, 7.3], [8.7, 13, 8.7], '#p', uv=[6, 0, 8, 16]),
    ]
    els += tiled([-2, 13, 7.4], [18, 21, 8.6], '#w')
    els += tiled([-2.5, 12.5, 7.25], [18.5, 13.2, 8.75], '#p')
    els += tiled([-2.5, 20.8, 7.25], [18.5, 21.5, 8.75], '#p')
    els += [
        box([-2.5, 13.2, 7.25], [-1.8, 20.8, 8.75], '#p'),
        box([17.8, 13.2, 7.25], [18.5, 20.8, 8.75], '#p'),
        box([7.2, 21.5, 7.2], [8.8, 22.6, 8.8], '#g'),
    ]
    return model({'w': 'minecraft:block/spruce_planks', 'p': W_DARK, 'b': DEEP, 'g': GOLD}, els,
                 particle='minecraft:block/spruce_planks')


def paper_lantern():
    """a paper lantern, centred on the model centre so it can float, spin and hang"""
    L = '#l'
    els = [
        face_box([5.2, 4.5, 5.2], [10.8, 11.5, 10.8], L, {f: (L, [3, 0, 13, 16]) for f in ('north', 'south', 'east', 'west')}),
        box([6, 11.5, 6], [10, 12.4, 10], '#d'),
        box([6, 3.6, 6], [10, 4.5, 10], '#d'),
        box([7.4, 12.4, 7.4], [8.6, 13.6, 8.6], '#g'),
        box([7.6, 2.2, 7.6], [8.4, 3.6, 8.4], '#g'),
    ]
    return model({'l': 'aetherion:item/hub/lantern_paper', 'd': W_DARK, 'g': GOLD}, els,
                 particle='aetherion:item/hub/lantern_paper')


def stone_lantern():
    """a garden lantern of stone: foot, post, light box with glowing panes, a wide roof"""
    S, T = '#s', '#t'
    els = [
        box([3.5, 0, 3.5], [12.5, 1.6, 12.5], S),
        box([5, 1.6, 5], [11, 2.8, 11], S),
        box([6.4, 2.8, 6.4], [9.6, 8.6, 9.6], '#a'),
        box([3.6, 8.6, 3.6], [12.4, 10, 12.4], S),
        face_box([5, 10, 5], [11, 14.4, 11], T, {f: (T, [0, 0, 16, 16]) for f in ('north', 'south', 'east', 'west')}),
        box([2.4, 14.4, 2.4], [13.6, 15.8, 13.6], S),
        box([4.2, 15.8, 4.2], [11.8, 17, 11.8], S),
        box([6.2, 17, 6.2], [9.8, 18, 9.8], '#a'),
        box([7.2, 18, 7.2], [8.8, 19.6, 8.8], '#a'),
    ]
    return model({'s': 'minecraft:block/polished_andesite', 'a': 'minecraft:block/andesite',
                  't': 'aetherion:item/hub/toro_light'}, els, particle='minecraft:block/polished_andesite')


def wind_bell():
    """the bell at the end of the Sky Path; it hangs from (8, 16, 8) and swings about that point"""
    G = '#g'
    els = [
        box([7.4, 14.4, 7.4], [8.6, 16, 8.6], '#d'),
        box([6.8, 13.4, 6.8], [9.2, 14.4, 9.2], G),            # crown
        box([5.9, 12.0, 5.9], [10.1, 13.4, 10.1], G),          # shoulder
        box([5.3, 6.2, 5.3], [10.7, 12.0, 10.7], G),           # waist
        box([5.1, 8.7, 5.1], [10.9, 9.4, 10.9], '#c'),         # a copper band around it
        box([4.5, 4.6, 4.5], [11.5, 6.2, 11.5], G),            # lip
        box([3.8, 3.8, 3.8], [12.2, 4.6, 12.2], '#c'),         # rim
        box([7.5, 2.6, 7.5], [8.5, 6.0, 8.5], '#d'),
        box([7.0, 1.2, 7.0], [9.0, 2.6, 9.0], '#c'),
        # a strip of cloth under the clapper that catches the wind
        face_box([7.9, -5.5, 6.6], [8.1, 1.2, 9.4], '#r', {f: ('#r', [5, 0, 11, 14]) for f in ('east', 'west')}),
    ]
    return model({'g': GOLD, 'c': 'minecraft:block/copper_block', 'd': W_DARK,
                  'r': 'minecraft:block/pink_wool'}, els, particle=GOLD)


def telescope():
    """a brass telescope on a tripod, the tube tilted up towards +x"""
    B, D = '#b', '#d'
    tilt = {'angle': 22.5, 'axis': 'z', 'origin': [8, 17.8, 8]}
    els = [
        box([7.2, 0, 7.2], [8.8, 15, 8.8], D, uv=[6, 0, 8, 16]),
        box([4.2, 0, 7.4], [5.4, 9, 8.6], D, rot={'angle': -22.5, 'axis': 'z', 'origin': [8, 9, 8]}),
        box([10.6, 0, 7.4], [11.8, 9, 8.6], D, rot={'angle': 22.5, 'axis': 'z', 'origin': [8, 9, 8]}),
        box([7.4, 0, 4.2], [8.6, 9, 5.4], D, rot={'angle': 22.5, 'axis': 'x', 'origin': [8, 9, 8]}),
        box([7.4, 0, 10.6], [8.6, 9, 11.8], D, rot={'angle': -22.5, 'axis': 'x', 'origin': [8, 9, 8]}),
        box([6.6, 15, 6.6], [9.4, 16.4, 9.4], B),
        box([1.5, 16.2, 6.4], [13, 19.4, 9.6], B, rot=dict(tilt)),
        box([13, 15.8, 6.0], [15.4, 19.8, 10.0], '#g', rot=dict(tilt)),
        box([-1.2, 16.7, 6.9], [1.5, 18.9, 9.1], '#g', rot=dict(tilt)),
        box([15.4, 16.4, 6.6], [15.8, 19.2, 9.4], '#l', rot=dict(tilt)),
    ]
    return model({'b': 'minecraft:block/copper_block', 'd': W_DARK, 'g': GOLD,
                  'l': 'minecraft:block/light_blue_stained_glass'}, els, particle='minecraft:block/copper_block')


def ship_hull():
    """the sky ship's hull, bow towards +x, 48 px long; the deck is at y = 8, the mast foot at x = 8"""
    W, G = '#w', '#g'
    els = []
    els += tiled([-8, 0, 6], [24, 2, 10], W)
    els += tiled([-12, 2, 4.6], [28, 5, 11.4], W)
    els += tiled([-14, 5, 3.6], [30, 8, 12.4], W)
    els += tiled([-13.5, 8, 3.6], [29.5, 9.4, 4.4], W)                       # rails
    els += tiled([-13.5, 8, 11.6], [29.5, 9.4, 12.4], W)
    els += tiled([-13.8, 9.4, 3.4], [29.8, 9.9, 4.6], G)
    els += tiled([-13.8, 9.4, 11.4], [29.8, 9.9, 12.6], G)
    els += [
        # the swan bow
        box([28, 5, 6.2], [31, 12, 9.8], W),
        box([29.6, 10, 6.8], [32, 16.5, 9.2], W, rot={'angle': -22.5, 'axis': 'z', 'origin': [30.5, 12, 8]}),
        box([28.4, 16, 6.9], [31.6, 18.4, 9.1], G),
        box([31.6, 16.6, 7.4], [32, 17.6, 8.6], G),
        # the raised stern deck with its post and the rudder fin
        box([-14, 8, 4.2], [-6, 10.2, 11.8], W),
        box([-16, 6, 6.8], [-14, 15, 9.2], W),
        box([-16, 15, 6.6], [-13, 17.4, 9.4], G),
        box([-16, -3, 7.6], [-11, 4, 8.4], W, rot={'angle': 22.5, 'axis': 'z', 'origin': [-13, 2, 8]}),
        # the mast with a small top
        box([7.3, 8, 7.3], [8.7, 32, 8.7], '#d', uv=[6, 0, 8, 16]),
        box([6.4, 28, 6.4], [9.6, 29, 9.6], '#d'),
        # two glowing deck lanterns
        box([24.5, 9.4, 7.2], [26.1, 12, 8.8], '#l'),
        box([-9, 10.2, 7.2], [-7.4, 12.8, 8.8], '#l'),
    ]
    els += tiled([-8.5, -0.5, 7.4], [24.5, 0, 8.6], G)                        # the keel line in gold
    return model({'w': 'aetherion:item/hub/ship_wood', 'g': GOLD, 'd': W_DARK,
                  'l': 'minecraft:block/shroomlight'}, els, particle='aetherion:item/hub/ship_wood')


def ship_sail():
    """a battened sail set fore and aft beside the mast (the model centre (8, 8, 8) sits on the mast): four cloth
    strips, each a little further out, so the sail bellies; a ship that sails past shows it broadside.
    Nothing may reach above y = 32: the game refuses a model with a coordinate outside -16..32 and shows the
    black and pink cube instead."""
    S = '#s'
    els = []
    strips = [(-9, 23, 10.0, 14.6, 8.9), (-8, 22.5, 14.6, 19.2, 9.4), (-6, 21.5, 19.2, 23.8, 9.5),
              (-3, 19.5, 23.8, 28.4, 9.0)]
    for k, (x0, x1, y0, y1, z) in enumerate(strips):
        for (xa, xb) in ((x0, (x0 + x1) / 2.0), ((x0 + x1) / 2.0, x1)):
            e = box([xa, y0, z], [xb, y1, z + 0.6], S)
            left = xa == x0
            for face in ('north', 'south'):
                e['faces'][face] = {'texture': S, 'uv': [0 if left else 8, 16 - 4 * (k + 1), 8 if left else 16, 16 - 4 * k]}
            els.append(e)
    for (x0, x1, y, z) in ((-9.6, 23.6, 9.4, 8.6), (-8.6, 23.1, 14.3, 9.1), (-6.6, 22.1, 18.9, 9.3), (-3.6, 20.1, 23.5, 9.0),
                           (-3.6, 20.1, 28.4, 8.7)):
        els += tiled([x0, y, z], [x1, y + 0.6, z + 1.0], '#d')
    # a long pennant from the mast head, flying aft
    els.append(face_box([-4, 29.6, 7.8], [7.4, 31.9, 8.2], '#p', {f: ('#p', [0, 5, 16, 11]) for f in ('north', 'south')}))
    return model({'s': 'aetherion:item/hub/ship_sail', 'd': W_DARK, 'p': 'minecraft:block/pink_wool'}, els,
                 particle='aetherion:item/hub/ship_sail')


def ship_fin():
    """one side fin (an air oar): hinged at the model centre, reaching out along +z, three feathers long"""
    els = [
        box([2, 7.4, 8], [14, 8.6, 20], '#s'),
        box([3.5, 7.5, 20], [12.5, 8.5, 28], '#s'),
        box([5.5, 7.6, 28], [10.5, 8.4, 32], '#s'),
        box([7.3, 7.2, 6], [8.7, 8.8, 30], '#d'),
    ]
    for e in els[:3]:
        for face in ('up', 'down'):
            e['faces'][face] = {'texture': '#s', 'uv': [0, 0, 16, 16]}
    return model({'s': 'aetherion:item/hub/ship_sail', 'd': W_DARK}, els, particle='aetherion:item/hub/ship_sail')


def dragon_head():
    """the dragon's head, nose towards +z (south), its neck joint at the model centre"""
    S, B, M, G = '#s', '#b', '#m', '#g'
    els = [
        face_box([4, 4.5, 4], [12, 12, 14], S, {'down': (B, None)}),                    # skull
        face_box([5, 4.5, 14], [11, 9.5, 21], S, {'down': (B, None)}),                  # snout
        face_box([5.4, 3, 9], [10.6, 4.5, 20], B),                                      # jaw
        box([5.2, 9.5, 19], [6.4, 10.6, 20.4], M),                                      # nostril ridges
        box([9.6, 9.5, 19], [10.8, 10.6, 20.4], M),
        box([3.7, 8.6, 11], [4.3, 10.8, 13.4], '#e'),                                   # eyes
        box([11.7, 8.6, 11], [12.3, 10.8, 13.4], '#e'),
        # antlers
        box([4.2, 12, 5], [5.6, 19, 6.4], G, rot={'angle': 22.5, 'axis': 'x', 'origin': [5, 12, 5.7]}),
        box([10.4, 12, 5], [11.8, 19, 6.4], G, rot={'angle': 22.5, 'axis': 'x', 'origin': [11, 12, 5.7]}),
        box([4.3, 15.5, 2.2], [5.5, 16.7, 5.4], G),
        box([10.5, 15.5, 2.2], [11.7, 16.7, 5.4], G),
        # whiskers
        box([2, 6.4, 17.5], [5, 7, 18.1], G, rot={'angle': -22.5, 'axis': 'y', 'origin': [5, 6.7, 17.8]}),
        box([11, 6.4, 17.5], [14, 7, 18.1], G, rot={'angle': 22.5, 'axis': 'y', 'origin': [11, 6.7, 17.8]}),
        box([-2.4, 5.2, 16.1], [2.2, 5.8, 16.7], G),
        box([13.8, 5.2, 16.1], [18.4, 5.8, 16.7], G),
        # mane behind the skull
        box([3, 5, 1], [13, 13.5, 4], M),
        box([4.5, 13, 0], [11.5, 15.5, 3.4], M),
        box([2.4, 6.5, 2.4], [3.6, 11.5, 7], M),
        box([12.4, 6.5, 2.4], [13.6, 11.5, 7], M),
    ]
    return model({'s': 'aetherion:item/hub/dragon_scale', 'b': 'aetherion:item/hub/dragon_belly',
                  'm': 'aetherion:item/hub/dragon_mane', 'g': GOLD, 'e': 'minecraft:block/ochre_froglight_top'},
                 els, particle='aetherion:item/hub/dragon_scale')


def dragon_body(legs=False):
    """one body segment, 16 px long along z, centred; a low dorsal ridge on top, the pale belly below"""
    S, B, M, G = '#s', '#b', '#m', '#g'
    els = [
        face_box([4.5, 4.5, 0], [11.5, 11.5, 16], S, {'down': (B, None)}),
        box([7.2, 11.5, 1.5], [8.8, 13.8, 6.5], M),
        box([7.3, 11.5, 9], [8.7, 13.2, 14], M),
    ]
    if legs:
        for x0, x1 in ((1.5, 4.5), (11.5, 14.5)):
            els += [
                box([x0, 3, 5], [x1, 7, 9], S),
                box([x0 + 0.2, -1, 6], [x1 - 0.2, 3, 8.6], S),
                box([x0 - 0.2, -2.2, 5.4], [x1 + 0.2, -1, 10.4], G),
            ]
    return model({'s': 'aetherion:item/hub/dragon_scale', 'b': 'aetherion:item/hub/dragon_belly',
                  'm': 'aetherion:item/hub/dragon_mane', 'g': GOLD}, els, particle='aetherion:item/hub/dragon_scale')


def dragon_tail():
    """the tail: tapering towards -z, a tuft of mane at the tip"""
    S, B, M = '#s', '#b', '#m'
    els = [
        face_box([5.2, 5.2, 8], [10.8, 10.8, 16], S, {'down': (B, None)}),
        face_box([6, 6, 0], [10, 10, 8], S, {'down': (B, None)}),
        face_box([6.8, 6.8, -8], [9.2, 9.2, 0], S, {'down': (B, None)}),
        box([7.3, 10.8, 10], [8.7, 12.6, 15], M),
        box([5.4, 5.4, -14], [10.6, 10.6, -8], M),
        box([6.6, 6.6, -16], [9.4, 9.4, -14], M),
        box([7.6, 3.6, -13], [8.4, 12.4, -9], M),
    ]
    return model({'s': 'aetherion:item/hub/dragon_scale', 'b': 'aetherion:item/hub/dragon_belly',
                  'm': 'aetherion:item/hub/dragon_mane'}, els, particle='aetherion:item/hub/dragon_scale')


def cloud_puff():
    """a little cloud (the bounce clouds of the Sky Path get a fluffy top): overlapping lumps"""
    C = '#c'
    els = [
        box([1, 3, 3], [15, 9, 13], C),
        box([3.5, 7, 4.5], [10.5, 12.5, 11.5], C),
        box([8, 6, 2], [14.5, 11, 9.5], C),
        box([-1.5, 2.5, 5], [4, 7, 11], C),
        box([12, 2.5, 6], [17.5, 6.5, 12], C),
    ]
    return model({'c': 'aetherion:item/hub/cloud'}, els, particle='aetherion:item/hub/cloud')


def main():
    os.makedirs(MODELS, exist_ok=True)
    os.makedirs(TEX, exist_ok=True)
    parchment(os.path.join(TEX, 'parchment.png'))
    parchment(os.path.join(TEX, 'parchment_dark.png'), dark=True, seed=11)
    owl_feather()
    owl_belly()
    owl_face()
    owl_face(blink=True)
    owl_misc()
    envelope_tex()
    chest_tex()
    storm_tex()
    round5_textures()
    models = {
        'scroll_paper': scroll_paper(),
        'scroll_paper_dark': scroll_paper(dark=True),
        'scroll_roller': scroll_roller5(False),
        'lamp_post': lamp_post(),
        'sign_board': sign_board(),
        'sign_post': sign_post(),
        'duckling': duckling(),
        'crystal': crystal(),
        'rune_ring': rune_ring(),
        'owl_body': owl_body(),
        'owl_head': owl_head(),
        'owl_head_blink': owl_head(blink=True),
        'owl_wing': owl_wing(),
        'envelope': envelope(),
        'owl_perch': owl_perch(),
        'chest_base': chest_base(),
        'chest_lid': chest_lid(),
        'storm_orb': storm_orb(),
        'bench': bench(),
        'scroll_post': scroll_post(),
        'scroll_bar': scroll_bar(),
        'scroll_roller_top': scroll_roller5(True),
        'plaque': plaque(),
        'paper_lantern': paper_lantern(),
        'stone_lantern': stone_lantern(),
        'wind_bell': wind_bell(),
        'telescope': telescope(),
        'ship_hull': ship_hull(),
        'ship_sail': ship_sail(),
        'ship_fin': ship_fin(),
        'dragon_head': dragon_head(),
        'dragon_body': dragon_body(),
        'dragon_legs': dragon_body(legs=True),
        'dragon_tail': dragon_tail(),
        'cloud_puff': cloud_puff(),
    }
    for name, m in models.items():
        # the game refuses a whole model for one coordinate outside -16..32 (it then shows the black and pink cube)
        for e in m['elements']:
            if min(e['from'] + e['to']) < -16 or max(e['from'] + e['to']) > 32:
                raise SystemExit('%s: element %s .. %s is outside -16..32' % (name, e['from'], e['to']))
            if e.get('rotation') and e['rotation'].get('angle') not in (-45, -22.5, 0, 22.5, 45):
                raise SystemExit('%s: rotation angle %s is not allowed' % (name, e['rotation'].get('angle')))
    for name, m in models.items():
        with open(os.path.join(MODELS, name + '.json'), 'w', encoding='utf-8', newline='\n') as f:
            json.dump(m, f, indent=1)
            f.write('\n')
    icons_path = os.path.join(HERE, 'gui_icons.json')
    with open(icons_path, encoding='utf-8') as f:
        icons = json.load(f)
    icons[MATERIAL] = [[code, 'aetherion:item/hub/' + name] for name, code in sorted(CODES.items(), key=lambda kv: kv[1])]
    with open(icons_path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(icons, f, indent=2, sort_keys=True)
        f.write('\n')
    print('wrote %d models, %d codes on %s' % (len(models), len(CODES), MATERIAL))


if __name__ == '__main__':
    main()
