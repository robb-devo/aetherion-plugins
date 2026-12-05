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
    # round 6 (2026-11-29): the dragon's pearl (the sky ship and the dragon got new models under their old codes)
    'dragon_pearl': 8136,
    'ship_fin_r': 8137,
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
    def cushion(x, y):
        """the bench cushion: dusty rose weave, a paler diamond every few threads"""
        if (x + y) % 8 == 0 or (x - y) % 8 == 0:
            return (226, 176, 178)
        return (196, 122, 136) if (x + y) % 2 else (186, 112, 128)
    _paint('bench_cushion', 57, 4, cushion)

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


def round6_textures():
    """the sky ship and the dragon, redrawn (2026-11-29): darker hull planks so the ship stands out against the
    sunset, feathered wings, a sail with a sun, the dragon's scales with a sheen, its fins, its pearl"""
    def hull(x, y):
        """deep cherry planks: a seam every fourth row, staggered butt joints, a little grain"""
        c = (118, 58, 48)
        if y % 4 == 3:
            c = (70, 34, 30)
        elif (x + (y // 4) * 6) % 11 == 0:
            c = (82, 40, 34)
        elif (x * 3 + y) % 7 == 0:
            c = (132, 68, 56)
        return c
    _paint('sky_hull', 61, 5, hull)

    def deck(x, y):
        """pale elven deck and cabin boards"""
        c = (226, 204, 170)
        if x % 4 == 3:
            c = (176, 148, 118)
        elif (y + (x // 4) * 5) % 9 == 0:
            c = (198, 172, 140)
        return c
    _paint('sky_deck', 62, 5, deck)

    def sail(x, y):
        """cream canvas with seams, rose bands top and bottom, a gold sun in the middle"""
        c = (248, 240, 226)
        if x % 4 == 0:
            c = (232, 222, 206)
        if y in (0, 1, 14, 15):
            c = (214, 112, 150)
        if y in (2, 13):
            c = (236, 190, 90)
        d = math.hypot(x - 7.5, y - 7.5)
        if d < 2.3:
            c = (236, 176, 64)
        elif d < 3.6 and (int(math.degrees(math.atan2(y - 7.5, x - 7.5)) + 360) // 30) % 2 == 0:
            c = (226, 164, 70)
        return c
    _paint('sky_sail', 63, 3, sail)

    def feather(x, y):
        """a wing feather, long side along x: white, rose towards the tip, a gold quill"""
        c = (250, 246, 240)
        if x > 10:
            c = (240, 170, 196)
        if x > 13:
            c = (214, 112, 150)
        if y in (7, 8):
            c = (232, 186, 92)
        elif y in (0, 15):
            c = (206, 196, 190)
        return c
    _paint('sky_feather', 64, 4, feather)

    def glow(x, y):
        """a warm window: bright in the middle, a dark frame"""
        if x in (0, 15) or y in (0, 15):
            return (90, 50, 30)
        d = max(abs(x - 7.5), abs(y - 7.5)) / 7.5
        return (255, int(236 - 40 * d), int(150 - 70 * d))
    _paint('sky_glow', 65, 3, glow)

    def scales(x, y):
        """the dragon's flank: violet scales in offset rows, each with a light rim on top and a dark edge below"""
        row = y // 3
        u = (x + (row % 2) * 2) % 4
        c = (104, 78, 200)
        if y % 3 == 2:
            c = (66, 46, 146)
        if y % 3 == 0 and u in (1, 2):
            c = (156, 132, 240)
        if y % 3 == 2 and u in (1, 2):
            c = (48, 32, 110)
        return c
    _paint('dragon_scale', 55, 6, scales)

    def back(x, y):
        """the dragon's back: deeper violet, a gold fleck down the spine"""
        row = y // 3
        u = (x + (row % 2) * 2) % 4
        c = (70, 48, 150)
        if y % 3 == 2:
            c = (46, 30, 108)
        if y % 3 == 0 and u in (1, 2):
            c = (112, 88, 206)
        if x in (7, 8) and y % 4 == 1:
            c = (232, 190, 96)
        return c
    _paint('dragon_back', 66, 5, back)

    def belly(x, y):
        """belly plates: cream bands, a darker gap between them"""
        c = (246, 228, 184)
        if y % 4 == 3:
            c = (196, 164, 118)
        elif x in (0, 15):
            c = (222, 198, 150)
        return c
    _paint('dragon_belly', 56, 4, belly)

    def fin(x, y):
        """fins, mane and the tail's fan: gold at the root (bottom row), rose, a burning orange at the tips (top)"""
        t = (15 - y) / 15.0
        a, b, c3 = (250, 214, 120), (246, 150, 170), (240, 104, 82)
        if t < 0.5:
            k = t / 0.5
            c = tuple(int(a[i] + (b[i] - a[i]) * k) for i in range(3))
        else:
            k = (t - 0.5) / 0.5
            c = tuple(int(b[i] + (c3[i] - b[i]) * k) for i in range(3))
        if x % 4 == 1:
            c = tuple(max(0, v - 34) for v in c)       # veins
        elif x % 4 == 3:
            c = tuple(min(255, v + 14) for v in c)
        return c
    _paint('dragon_fin', 67, 4, fin)

    def pearl(x, y):
        """an iridescent pearl: bright white in the middle, lavender and rose at the rim, a highlight, a blue sheen"""
        d = min(1.0, math.hypot(x - 7.5, y - 7.5) / 9.5)
        base, edge = (255, 252, 248), (226, 186, 236)
        c = tuple(int(base[i] + (edge[i] - base[i]) * d) for i in range(3))
        if 3 <= x <= 5 and 3 <= y <= 5:
            c = (255, 255, 255)
        elif d > 0.55 and (x + y) % 7 == 0:
            c = (204, 222, 255)
        return c
    _paint('dragon_pearl', 68, 3, pearl)



W_DARK = 'minecraft:block/stripped_dark_oak_log'
W_CHERRY = 'minecraft:block/cherry_planks'
GOLD = 'minecraft:block/gold_block'
DEEP = 'minecraft:block/polished_deepslate'


def bench():
    """Elven garden bench, about two blocks wide, front = south (+z); the seat is 7 px up (HubSeats sits riders on
    it). Reworked 2026-12-05 (Robb: "die bänke etwas nicer machen"): carved end pieces that sweep back into a
    leaning back rest, turned spindles under an arched crest with a gold leaf, scrolled armrests, a rose cushion
    on the cherry slats, gold shoes on the legs."""
    els = []
    lean = {'angle': -22.5, 'axis': 'x', 'origin': [8.0, 7.0, 4.6]}
    for x0 in (-7.0, 21.5):
        x1 = x0 + 1.5
        els += [
            box([x0, 0.8, 10.8], [x1, 9.6, 12.2], '#d'),                          # front leg
            box([x0 - 0.1, 0, 10.7], [x1 + 0.1, 0.8, 12.3], '#g'),                # its gold shoe
            box([x0, 0.8, 3.8], [x1, 7.0, 5.2], '#d'),                            # back leg
            box([x0 - 0.1, 0, 3.7], [x1 + 0.1, 0.8, 5.3], '#g'),
            box([x0, 7.0, 3.8], [x1, 16.4, 5.2], '#d', rot=dict(lean)),           # the back post, leaning
            box([x0 - 0.2, 16.4, 3.6], [x1 + 0.2, 17.4, 5.4], '#g', rot=dict(lean)),   # gold cap
            box([x0 - 0.25, 9.6, 4.6], [x1 + 0.25, 10.7, 12.4], '#d'),            # armrest
            box([x0 - 0.35, 9.2, 12.0], [x1 + 0.35, 11.1, 13.4], '#d'),           # its scroll
            box([x0 - 0.45, 9.7, 12.5], [x1 + 0.45, 10.6, 13.0], '#g'),           # a gold eye in the scroll
            box([x0 + 0.2, 2.2, 5.2], [x1 - 0.2, 3.2, 10.8], '#d'),               # foot rail
            box([x0 + 0.3, 3.2, 6.4], [x1 - 0.3, 9.6, 7.4], '#d'),                # two slats in the end piece
            box([x0 + 0.3, 3.2, 8.6], [x1 - 0.3, 9.6, 9.6], '#d'),
        ]
    # the seat: a frame, cherry slats, a cushion whose top is the 7 px the riders sit on
    els += tiled([-5.6, 4.6, 4.8], [21.6, 5.4, 12.6], '#d')
    for (z0, z1) in ((4.9, 7.3), (7.6, 10.0), (10.3, 12.9)):
        els += tiled([-5.5, 5.4, z0], [21.5, 6.2, z1], '#c')
    els += tiled([-4.9, 6.2, 5.6], [20.9, 7.0, 12.3], '#u')
    els += tiled([-5.1, 6.1, 12.2], [21.1, 6.7, 12.7], '#g')                     # a gold piping along the front
    # the back: bottom rail, spindles, crest (three steps make the arch), all leaning with the posts
    els += tiled([-5.6, 8.2, 4.0], [21.6, 9.2, 5.0], '#d', rot=dict(lean))
    for i in range(9):
        x = -4.2 + i * 3.05
        els.append(box([x, 9.2, 4.2], [x + 0.9, 14.0, 4.8], '#c', rot=dict(lean)))
    els += tiled([-5.6, 14.0, 3.9], [21.6, 15.2, 5.1], '#d', rot=dict(lean))
    els += tiled([0.0, 15.2, 3.9], [16.0, 16.0, 5.1], '#d', rot=dict(lean))
    els.append(box([4.0, 16.0, 3.9], [12.0, 16.7, 5.1], '#d', rot=dict(lean)))
    # the leaf on the crest
    els += [
        box([7.0, 14.6, 5.1], [9.0, 16.2, 5.4], '#g', rot=dict(lean)),
        box([6.2, 15.0, 5.1], [9.8, 15.8, 5.35], '#g', rot=dict(lean)),
    ]
    els += tiled([-5.5, 2.4, 8.0], [21.5, 3.3, 9.0], '#d')                       # stretcher under the seat
    return model({'c': W_CHERRY, 'd': W_DARK, 'g': GOLD, 'u': 'aetherion:item/hub/bench_cushion'}, els,
                 particle=W_CHERRY)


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


# --- the sky ship (round 6, 2026-11-29): a long hull built from two-pixel slices so it curves from the raised
# stern to the pointed bow; dark planks so it stands out against the sunset, gold rails and keel, lit windows,
# a stern cabin, a swan figurehead on a bowsprit, levitation crystals and lanterns under the keel. Bow = +x, the
# main mast at x = 8 (the model centre, where the sail model's mast sits too).

def _hull(t):
    """half beam, keel bottom and deck top at t (0 = stern, 1 = bow)"""
    if t <= 0.42:
        w = 4.4 + 2.4 * math.sin(t / 0.42 * math.pi / 2)
    else:
        w = 1.0 + 5.8 * max(0.0, math.cos((t - 0.42) / 0.58 * math.pi / 2)) ** 0.75
    kb = 5.0 - 7.0 * max(0.0, math.sin(math.pi * min(1.0, t * 1.05))) ** 0.8 + 3.0 * t ** 4
    dt = 9.0 + 2.6 * (1 - t) ** 5 + 3.2 * t ** 5
    return w, kb, dt


HULL_X0, HULL_X1 = -14.0, 26.0


def _hull_at(x):
    return _hull((x - HULL_X0) / (HULL_X1 - HULL_X0))


def hull_slice(x0, x1, y0, y1, z0, z1, side, top, bottom):
    """one slice of the hull; the planks run on across the slices (uv from the model coordinates)"""
    ua = (x0 - HULL_X0) % 16.0
    ub = ua + (x1 - x0)
    if ub > 16.0:
        ua, ub = 16.0 - (x1 - x0), 16.0
    va, vb = max(0.0, min(16.0, 14.0 - y1)), max(0.0, min(16.0, 14.0 - y0))
    za, zb = max(0.0, min(16.0, z0)), max(0.0, min(16.0, z1))

    def r(v):
        return round(v, 3)

    frm, to = [r(x0), r(y0), r(z0)], [r(x1), r(y1), r(z1)]
    faces = {
        'north': {'texture': side, 'uv': [r(ub), r(va), r(ua), r(vb)]},
        'south': {'texture': side, 'uv': [r(ua), r(va), r(ub), r(vb)]},
        'up': {'texture': top, 'uv': [r(ua), r(za), r(ub), r(zb)]},
        'down': {'texture': bottom, 'uv': [r(ua), r(za), r(ub), r(zb)]},
        'east': {'texture': side, 'uv': _uv(frm, to, 'east')},
        'west': {'texture': side, 'uv': _uv(frm, to, 'west')},
    }
    return {'from': frm, 'to': to, 'faces': faces}


def ship_hull():
    """the sky ship's hull, bow towards +x; deck about y 9..12, the main mast at x = 8"""
    H, D, G, W, L, C = '#h', '#d', '#g', '#w', '#l', '#c'
    els = []
    x = HULL_X0
    while x < HULL_X1 - 1e-6:
        x1 = x + 2.0
        w, kb, dt = _hull_at(x + 1.0)
        top = dt - 0.6
        els.append(hull_slice(x, x1, kb, top, 8 - w, 8 + w, H, D, H))
        # gold rails along both sides of the deck
        els.append(box([x, round(top, 3), round(8 - w - 0.2, 3)], [x1, round(dt + 0.7, 3), round(8 - w + 0.3, 3)], G))
        els.append(box([x, round(top, 3), round(8 + w - 0.3, 3)], [x1, round(dt + 0.7, 3), round(8 + w + 0.2, 3)], G))
        if dt - kb > 4.0:
            # a gold strake along the side
            ym = kb + 0.6 * (dt - kb)
            els.append(box([x, round(ym, 3), round(8 - w - 0.12, 3)], [x1, round(ym + 0.45, 3), round(8 + w + 0.12, 3)], G))
            # the keel, gold, under the middle
            els.append(box([x, round(kb - 0.9, 3), 7.5], [x1, round(kb, 3), 8.5], G))
        x = x1
    # lit windows along both sides
    for px in (-7.0, -1.0, 5.0, 11.0, 17.0):
        w, kb, dt = _hull_at(px)
        y = kb + 0.78 * (dt - kb)
        for side in (-1, 1):
            z0 = 8 + side * w - (0.15 if side > 0 else 0.25)
            els.append(box([px - 0.8, round(y - 0.75, 3), round(z0, 3)], [px + 0.8, round(y + 0.75, 3), round(z0 + 0.4, 3)], L))
    # the stern cabin: pale walls, lit windows, a dark roof with a gold rim, a lantern on a post
    ws, kbs, dts = _hull_at(-10.0)
    floor = round(dts - 0.6, 3)
    els += [
        box([-14, floor, 4.2], [-5, 16.0, 11.8], D),
        box([-14.6, 16.0, 3.7], [-4.4, 16.8, 12.3], H),
        box([-14.8, 15.6, 3.5], [-4.2, 16.0, 12.5], G),
        box([-14.25, 12.6, 5.1], [-14.0, 14.8, 6.9], L),
        box([-14.25, 12.6, 9.1], [-14.0, 14.8, 10.9], L),
        box([-12.2, 12.8, 3.95], [-10.4, 14.6, 4.2], L),
        box([-8.6, 12.8, 3.95], [-6.8, 14.6, 4.2], L),
        box([-12.2, 12.8, 11.8], [-10.4, 14.6, 12.05], L),
        box([-8.6, 12.8, 11.8], [-6.8, 14.6, 12.05], L),
        box([-15.6, 13.0, 7.6], [-14.6, 18.6, 8.4], W),
        box([-16.0, 18.4, 7.2], [-14.2, 20.6, 8.8], L),
        box([-16.0, 20.6, 7.0], [-14.0, 21.1, 9.0], G),
    ]
    # the swan figurehead and the bowsprit
    wb, kbb, dtb = _hull_at(25.0)
    els += [
        box([24.0, round(dtb - 1.5, 3), 7.1], [26.6, round(dtb + 2.4, 3), 8.9], G),
        box([25.4, round(dtb + 2.0, 3), 7.4], [28.4, round(dtb + 3.5, 3), 8.6], G),
        box([28.4, round(dtb + 2.4, 3), 7.7], [29.6, round(dtb + 3.1, 3), 8.3], '#o'),
        box([24.0, round(dtb - 0.4, 3), 7.55], [32.0, round(dtb + 0.5, 3), 8.45], W,
            rot={'angle': 22.5, 'axis': 'z', 'origin': [25.0, round(dtb, 3), 8.0]}),
    ]
    # the masts: the main mast with a crow's nest, the fore mast
    els += [
        box([7.3, 9.0, 7.3], [8.7, 32.0, 8.7], W, uv=[6, 0, 8, 16]),
        box([6.0, 25.2, 6.0], [10.0, 26.4, 10.0], W),
        box([5.8, 26.4, 5.8], [10.2, 26.9, 10.2], G),
        box([18.5, 9.4, 7.45], [19.7, 29.0, 8.65], W, uv=[6, 0, 8, 16]),
    ]
    # under the keel: three levitation crystals and two lanterns on chains
    for cx in (0.0, 8.0, 15.0):
        w, kb, dt = _hull_at(cx)
        els.append(box([cx - 0.9, round(kb - 4.6, 3), 7.1], [cx + 0.9, round(kb - 0.6, 3), 8.9], C,
                       rot={'angle': 45, 'axis': 'y', 'origin': [cx, round(kb - 2.6, 3), 8.0]}))
    for lx in (-6.0, 21.0):
        w, kb, dt = _hull_at(lx)
        els += [
            box([lx - 0.25, round(kb - 3.0, 3), 7.75], [lx + 0.25, round(kb, 3), 8.25], W),
            box([lx - 1.0, round(kb - 5.2, 3), 7.0], [lx + 1.0, round(kb - 3.0, 3), 9.0], L),
            box([lx - 1.2, round(kb - 3.2, 3), 6.8], [lx + 1.2, round(kb - 2.8, 3), 9.2], G),
        ]
    return model({'h': 'aetherion:item/hub/sky_hull', 'd': 'aetherion:item/hub/sky_deck', 'g': GOLD, 'w': W_DARK,
                  'l': 'aetherion:item/hub/sky_glow', 'c': 'minecraft:block/amethyst_block',
                  'o': 'minecraft:block/orange_terracotta'}, els, particle='aetherion:item/hub/sky_hull')


def _sail_strips(x0, x1, rows, tex, v_from=0.0, v_to=16.0):
    """a sail of horizontal strips (y0, y1, z) side by side in x, each strip a slice of the texture's height"""
    out = []
    n = len(rows)
    for k, (y0, y1, z) in enumerate(rows):
        va = v_from + (v_to - v_from) * (n - 1 - k) / n
        vb = v_from + (v_to - v_from) * (n - k) / n
        e = box([x0, y0, z], [x1, y1, round(z + 0.5, 3)], tex)
        e['faces']['north'] = {'texture': tex, 'uv': [16, round(va, 3), 0, round(vb, 3)]}
        e['faces']['south'] = {'texture': tex, 'uv': [0, round(va, 3), 16, round(vb, 3)]}
        out.append(e)
    return out


def ship_sail():
    """the sails, bellying out to +z (the plugin breathes them by scaling z): a course and a topsail on the main
    mast (x = 8), a fore sail, a jib to the bowsprit, two pennants. Nothing may reach outside -16..32: the game
    refuses a model with a coordinate outside it and shows the black and pink cube instead."""
    S, Y, P = '#s', '#d', '#p'
    els = []
    els += _sail_strips(-0.5, 16.5, [(12.0, 15.0, 8.9), (15.0, 18.0, 9.6), (18.0, 21.0, 9.3)], S)
    els += _sail_strips(1.5, 14.5, [(22.0, 25.5, 9.1), (25.5, 29.0, 8.8)], S, 2.0, 14.0)
    els += _sail_strips(16.9, 22.3, [(13.0, 17.4, 9.0), (17.4, 21.8, 9.5), (21.8, 26.2, 9.15)], S)
    # the jib, stepped towards the bowsprit
    els += _sail_strips(20.2, 30.4, [(13.6, 16.2, 8.5)], S, 0.0, 6.0)
    els += _sail_strips(20.2, 27.2, [(16.2, 19.6, 8.4)], S, 6.0, 11.0)
    els += _sail_strips(20.2, 23.8, [(19.6, 23.4, 8.3)], S, 11.0, 16.0)
    # yards
    for (x0, x1, y, z) in ((-1.0, 17.0, 11.5, 8.8), (-0.8, 16.8, 21.2, 9.0), (1.0, 15.0, 29.2, 8.7),
                           (16.4, 22.8, 12.6, 8.9), (16.4, 22.8, 26.4, 9.0)):
        els += tiled([x0, y, z], [x1, round(y + 0.6, 3), round(z + 0.9, 3)], Y)
    # pennants flying aft from the mast heads
    els.append(face_box([-4.0, 30.3, 7.8], [7.4, 31.9, 8.2], P, {f: (P, [0, 5, 16, 11]) for f in ('north', 'south')}))
    els.append(face_box([10.5, 28.8, 7.8], [18.6, 29.9, 8.2], '#g', {f: ('#g', [0, 5, 16, 9]) for f in ('north', 'south')}))
    return model({'s': 'aetherion:item/hub/sky_sail', 'd': W_DARK, 'p': 'minecraft:block/pink_wool', 'g': GOLD}, els,
                 particle='aetherion:item/hub/sky_sail')


def ship_fin(mirror=False):
    """one wing (it beats slowly): hinged at the model centre, a gold spar reaching out along +z, five feathers
    trailing aft (-x), white with rose tips"""
    F, G = '#f', '#g'
    els = [box([7.3, 7.35, 7.0], [8.7, 8.65, 31.5], G)]
    for k in range(5):
        z0 = 9.0 + k * 4.4
        length = 15.0 - k * 1.8
        x0, x1 = 8.4 - length, 8.6
        if mirror:
            x0, x1 = 16.0 - x1, 16.0 - x0
        e = box([round(x0, 3), 7.55, round(z0, 3)], [round(x1, 3), 8.45, round(z0 + 4.6, 3)], F)
        for face in ('up', 'down'):
            e['faces'][face] = {'texture': F, 'uv': [0, 0, 16, 16] if mirror else [16, 0, 0, 16]}
        els.append(e)
    return model({'f': 'aetherion:item/hub/sky_feather', 'g': GOLD}, els, particle='aetherion:item/hub/sky_feather')


# --- the dragon (round 6): a rounder body (three overlapping boxes), a darker back with a flame-like dorsal fin,
# belly plates, clawed legs, a head with an open jaw, fangs, brows, branching horns, long whiskers and a flowing
# mane, a fanned tail, and its pearl. Every segment: nose / head side towards +z.

def fin_box(frm, to, rot=None, tex='#f'):
    """a fin, a tuft of mane or a feather: every face shows the whole texture, so the gold root and the orange
    tip are there however small the piece is"""
    e = box(frm, to, tex, rot=rot, uv=[0, 0, 16, 16])
    return e


DRAGON_TEX = {'s': 'aetherion:item/hub/dragon_scale', 'k': 'aetherion:item/hub/dragon_back',
              'b': 'aetherion:item/hub/dragon_belly', 'f': 'aetherion:item/hub/dragon_fin', 'g': GOLD,
              'e': 'minecraft:block/ochre_froglight_top', 't': 'minecraft:block/quartz_block_top', 'n': DEEP,
              'm': 'minecraft:block/red_terracotta'}


def _round(x0, y0, z0, x1, y1, z1):
    """a long rounded body piece: a core box and two flatter ones across it"""
    S, K, B = '#s', '#k', '#b'
    dx, dy = (x1 - x0) * 0.11, (y1 - y0) * 0.11

    def r(v):
        return round(v, 3)

    return [
        face_box([x0, y0, z0], [x1, y1, z1], S, {'up': (K, None), 'down': (B, None)}),
        face_box([r(x0 - dx), r(y0 + 2 * dy), r(z0 + 0.3)], [r(x1 + dx), r(y1 - 2 * dy), r(z1 - 0.3)], S,
                 {'up': (K, None), 'down': (B, None)}),
        face_box([r(x0 + 2 * dx), r(y0 - dy), r(z0 + 0.3)], [r(x1 - 2 * dx), r(y1 + dy), r(z1 - 0.3)], S,
                 {'up': (K, None), 'down': (B, None)}),
    ]


def dragon_head():
    """the dragon's head, nose towards +z (south), its neck joint at the model centre"""
    K, B, F, G = '#k', '#b', '#f', '#g'
    els = []
    els += _round(4.0, 5.0, 3.0, 12.0, 12.0, 13.0)                                   # skull
    els += _round(5.0, 5.0, 13.0, 11.0, 9.6, 21.5)                                   # snout
    els += [
        box([5.6, 7.4, 21.5], [10.4, 9.4, 22.6], K),                                  # nose
        box([6.2, 8.2, 22.6], [7.2, 9.0, 22.85], '#n'),                               # nostrils
        box([8.8, 8.2, 22.6], [9.8, 9.0, 22.85], '#n'),
        box([3.4, 10.6, 9.4], [6.3, 12.7, 13.6], K),                                  # brows
        box([9.7, 10.6, 9.4], [12.6, 12.7, 13.6], K),
        box([3.7, 9.0, 11.0], [4.25, 10.6, 13.2], '#e'),                              # eyes
        box([11.75, 9.0, 11.0], [12.3, 10.6, 13.2], '#e'),
        # the jaw, a little open, with a row of teeth and two fangs above it
        face_box([5.7, 3.0, 9.6], [10.3, 4.8, 19.6], '#s', {'up': ('#m', None), 'down': (B, None)},
                 rot={'angle': 22.5, 'axis': 'x', 'origin': [8.0, 4.8, 10.0]}),
        box([6.4, 4.3, 14.5], [9.6, 5.0, 19.8], '#t'),
        box([5.7, 3.7, 19.4], [6.5, 5.0, 20.4], '#t'),
        box([9.5, 3.7, 19.4], [10.3, 5.0, 20.4], '#t'),
        # a beard under the jaw
        fin_box([6.8, 0.2, 8.6], [9.2, 2.8, 12.6]),
    ]
    # horns: a beam back and up from each brow, two tines
    for hx in (4.6, 10.2):
        els += [
            box([hx, 12.0, 4.6], [hx + 1.2, 21.0, 5.8], G, rot={'angle': -22.5, 'axis': 'x', 'origin': [hx + 0.6, 12.0, 5.2]}),
            box([hx + 0.1, 15.6, 3.0], [hx + 1.1, 16.6, 6.6], G),
            box([hx + 0.15, 18.4, 1.2], [hx + 1.05, 19.3, 4.0], G),
        ]
    # long whiskers: out from the snout, then trailing back along the neck
    els += [
        box([1.6, 6.3, 18.6], [5.2, 6.9, 19.2], G, rot={'angle': -45, 'axis': 'y', 'origin': [5.2, 6.6, 18.9]}),
        box([10.8, 6.3, 18.6], [14.4, 6.9, 19.2], G, rot={'angle': 45, 'axis': 'y', 'origin': [10.8, 6.6, 18.9]}),
        box([1.0, 5.7, 1.0], [1.6, 6.3, 16.6], G),
        box([14.4, 5.7, 1.0], [15.0, 6.3, 16.6], G),
    ]
    # the mane, flowing back from the skull
    els += [
        fin_box([3.4, 5.0, -1.2], [12.6, 13.0, 3.2]),
        fin_box([4.2, 12.4, -5.6], [11.8, 14.6, 1.6]),
        fin_box([5.4, 14.6, -8.4], [10.6, 16.0, -0.4]),
        fin_box([2.2, 6.0, -3.6], [3.2, 12.0, 6.0]),
        fin_box([12.8, 6.0, -3.6], [13.8, 12.0, 6.0]),
        fin_box([1.2, 7.4, -6.8], [2.2, 11.0, 1.0]),
        fin_box([13.8, 7.4, -6.8], [14.8, 11.0, 1.0]),
    ]
    return model(DRAGON_TEX, els, particle='aetherion:item/hub/dragon_scale')


def dragon_body(legs=False):
    """one body segment, 16 px long along z, centred: round, a darker back, a flame fin, belly plates"""
    F, G = '#f', '#g'
    els = _round(4.5, 4.6, 0.0, 11.5, 11.4, 16.0)
    els += [
        fin_box([7.5, 12.1, 0.6], [8.5, 13.6, 15.4]),
        fin_box([7.55, 13.6, 0.6], [8.45, 15.2, 9.8]),
        fin_box([7.6, 15.2, 0.6], [8.4, 17.0, 4.6]),
    ]
    if legs:
        for x0, x1, out in ((1.6, 4.4, -1), (11.6, 14.4, 1)):
            mid = (x0 + x1) / 2.0
            els += [
                box([x0, 4.6, 5.5], [x1, 8.4, 10.0], '#s'),
                box([x0 + 0.3, 0.4, 6.6], [x1 - 0.3, 4.8, 9.4], '#s',
                    rot={'angle': 22.5, 'axis': 'x', 'origin': [mid, 4.6, 8.0]}),
                box([x0 - 0.1, -0.9, 6.2], [x1 + 0.1, 0.6, 10.6], '#s'),
            ]
            for k in range(3):
                tx = x0 + 0.1 + k * 0.95
                els.append(box([round(tx, 3), -1.0, 10.4], [round(tx + 0.6, 3), -0.2, 12.2], G))
            fx = (x0 - 0.9, x0) if out < 0 else (x1, x1 + 0.9)
            els.append(fin_box([round(fx[0], 3), 3.4, 2.4], [round(fx[1], 3), 6.2, 7.6]))
    return model(DRAGON_TEX, els, particle='aetherion:item/hub/dragon_scale')


def dragon_tail():
    """the tail: tapering towards -z, a fin on top, a fan of fire at the tip"""
    F = '#f'
    els = []
    els += _round(5.2, 5.2, 8.0, 10.8, 10.8, 16.0)
    els += _round(6.0, 6.0, 0.0, 10.0, 10.0, 8.0)
    els += _round(6.8, 6.8, -8.0, 9.2, 9.2, 0.0)
    els += [
        fin_box([7.5, 10.8, 8.6], [8.5, 12.6, 15.4]),
        fin_box([7.55, 12.6, 8.6], [8.45, 14.0, 12.0]),
        fin_box([7.6, 10.0, 0.6], [8.4, 12.2, 7.4]),
        fin_box([7.6, 9.2, -7.6], [8.4, 10.8, -0.6]),
        fin_box([7.6, 2.0, -16.0], [8.4, 14.0, -7.4]),
        fin_box([2.0, 7.6, -15.0], [14.0, 8.4, -7.4]),
        fin_box([5.4, 5.4, -10.0], [10.6, 10.6, -7.6]),
    ]
    return model(DRAGON_TEX, els, particle='aetherion:item/hub/dragon_scale')


def dragon_pearl():
    """the pearl the dragon chases: a round, glowing orb with little flames around it"""
    P, F = '#p', '#f'
    full = [0, 0, 16, 16]
    els = [
        box([5.0, 5.0, 5.0], [11.0, 11.0, 11.0], P, uv=full),
        box([4.3, 5.8, 5.8], [11.7, 10.2, 10.2], P, uv=full),
        box([5.8, 4.3, 5.8], [10.2, 11.7, 10.2], P, uv=full),
        box([5.8, 5.8, 4.3], [10.2, 10.2, 11.7], P, uv=full),
    ]
    for ang, (x0, z0, x1, z1) in ((45, (7.4, 1.6, 8.6, 4.2)), (-45, (7.4, 11.8, 8.6, 14.4)),
                                  (45, (1.6, 7.4, 4.2, 8.6)), (-45, (11.8, 7.4, 14.4, 8.6))):
        els.append(fin_box([x0, 6.4, z0], [x1, 12.8, z1], rot={'angle': ang, 'axis': 'y', 'origin': [8, 8, 8]}))
    return model({'p': 'aetherion:item/hub/dragon_pearl', 'f': 'aetherion:item/hub/dragon_fin'}, els,
                 particle='aetherion:item/hub/dragon_pearl')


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
    round6_textures()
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
        'dragon_pearl': dragon_pearl(),
        'ship_fin_r': ship_fin(mirror=True),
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
