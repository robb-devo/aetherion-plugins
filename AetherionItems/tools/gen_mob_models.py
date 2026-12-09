#!/usr/bin/env python3
"""Mob models: the Tiny Ore Troll's own body (2026-12-05), the Kobold of the deep shafts and the rats (2026-12-09).

    python gen_mob_models.py [preview.png]

Robb, second full run: "ore troll, auch evt custom machen. also, eigenes model / evt sounds?" The troll was a bare
baby zombie. It still is one underneath (unseen, silent: its walking, its hits and its hit box stay), and wears
this: a hunched little fellow of mine rock with copper ore growing out of its back, its scalp and its knuckles,
big ears, a big nose, two tusks, amber eyes, and the blueprint page it carries rolled up in its rope belt.

Six parts, each its own model, shown as item displays that ride the zombie and are posed by
de.aetherion.items.mining.OreTrollLook (which mirrors PIVOTS and the codes), plus a chunk of rock for when it
crumbles. Writes assets/aetherion/models/item/mob/*.json and assets/aetherion/textures/item/mob/*.png under
AetherionItems/resourcepack and the CustomModelData entries for minecraft:popped_chorus_fruit into gui_icons.json
(build_served_pack.py merges them into the served pack).

The Kobold (Robb 2026-12-09: "eigene Custom Monster ... mit eigenem Körper, eigenen Sounds") is the mine spirit
of the old miners' tales, the one cobalt is named after: a lean little thief in a red pointed cap with skin the blue
of cobalt ore, long ears, a long nose, pale lit eyes, a sack of stolen ore on its back and a lantern in its right
hand. Same six parts and the same rig as the troll (BipedBody), plus the lantern as a part of its own (it keeps its
light in the dark) and a lump of loot for when the sack bursts. The rats are one small model in two poses (sitting
up, running flat); AetherionMining's MineRats shows them.

Troll space: 16 px = 1 block, the origin on the ground between its feet, +z its front, +x its left, +y up. A part's
model has the part's pivot (a hip, a shoulder, the neck) at the model's middle (8, 8, 8), which is where an item
display draws from: turning the display turns the part about its joint.
"""
import json
import os
import sys

import numpy as np
from PIL import Image

from gen_hub_props import box, face_box
from gen_isle_props import check

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.normpath(os.path.join(HERE, '..', 'resourcepack', 'assets', 'aetherion'))
MODELS = os.path.join(PACK, 'models', 'item', 'mob')
TEX = os.path.join(PACK, 'textures', 'item', 'mob')
MATERIAL = 'popped_chorus_fruit'
NS = 'aetherion:item/mob/'
CODES = {'troll_body': 8701, 'troll_head': 8702, 'troll_arm_l': 8703, 'troll_arm_r': 8704, 'troll_leg_l': 8705,
         'troll_leg_r': 8706, 'troll_chunk': 8707,
         'kobold_body': 8711, 'kobold_head': 8712, 'kobold_arm_l': 8713, 'kobold_arm_r': 8714, 'kobold_leg_l': 8715,
         'kobold_leg_r': 8716, 'kobold_chunk': 8717, 'kobold_lamp': 8718,
         'rat_sit': 8721, 'rat_run': 8722}
# the joints, in troll space (px); OreTrollLook holds the same numbers
PIVOTS = {'troll_body': (0.0, 3.6, 0.0), 'troll_head': (0.0, 9.8, 1.0), 'troll_arm_l': (5.2, 9.2, 0.0),
          'troll_arm_r': (-5.2, 9.2, 0.0), 'troll_leg_l': (2.6, 3.6, 0.0), 'troll_leg_r': (-2.6, 3.6, 0.0),
          'troll_chunk': (0.0, 0.0, 0.0),
          # the Kobold's joints; BipedBody.KOBOLD holds the same numbers. The lantern hangs on the right shoulder's
          # joint, so it swings with the arm that carries it.
          'kobold_body': (0.0, 3.4, 0.0), 'kobold_head': (0.0, 8.8, 0.5), 'kobold_arm_l': (4.2, 8.2, 0.0),
          'kobold_arm_r': (-4.2, 8.2, 0.0), 'kobold_leg_l': (1.9, 3.4, 0.0), 'kobold_leg_r': (-1.9, 3.4, 0.0),
          'kobold_chunk': (0.0, 0.0, 0.0), 'kobold_lamp': (-4.2, 8.2, 0.0),
          # a rat stands on its model's origin
          'rat_sit': (0.0, 0.0, 0.0), 'rat_run': (0.0, 0.0, 0.0)}
FACES = ('north', 'south', 'east', 'west', 'up', 'down')


def hx(s):
    s = s.lstrip('#')
    return tuple(int(s[i:i + 2], 16) for i in (0, 2, 4))


# ----------------------------------------------------------------------------- textures

STONE = [hx(c) for c in ('#3b3733', '#514c46', '#68625a', '#7d766b', '#938b7e')]
BELLY = [hx(c) for c in ('#7d7566', '#91897a', '#a39b8a', '#b3ab99')]
ORE = [hx(c) for c in ('#7a3420', '#b45a2e', '#df8a4a', '#f5b47a', '#ffe0c2')]
PATINA = [hx(c) for c in ('#2f7d6c', '#4fae93', '#86dcc0')]


def image(px):
    return Image.fromarray(px, 'RGBA')


def stone(seed=5, flecks=True):
    """mine rock: mottled warm grey, a few cracks, and where ``flecks`` a little copper showing through"""
    rng = np.random.default_rng(seed)
    px = np.zeros((16, 16, 4), dtype=np.uint8)
    px[..., 3] = 255
    # blotches: a coarse field, then single texels a tone off
    coarse = rng.integers(1, 4, size=(4, 4))
    tone = np.kron(coarse, np.ones((4, 4), dtype=int))
    tone = np.roll(tone, 2, axis=1)
    jitter = rng.random((16, 16))
    tone = np.where(jitter < 0.16, tone - 1, np.where(jitter > 0.86, tone + 1, tone))
    tone = np.clip(tone, 1, 4)
    for y in range(16):
        for x in range(16):
            px[y, x, :3] = STONE[tone[y, x]]
    # cracks: dark, one texel wide, wandering
    for x, y, steps in ((2, 1, 7), (11, 5, 6), (5, 10, 5)):
        for _ in range(steps):
            px[y % 16, x % 16, :3] = STONE[0]
            x += int(rng.integers(0, 2))
            y += int(rng.integers(0, 2))
    if flecks:
        for (x, y), c in (((4, 4), ORE[2]), ((5, 4), ORE[3]), ((4, 5), ORE[1]), ((12, 11), ORE[2]), ((12, 12), ORE[1]),
                          ((8, 13), PATINA[1]), ((13, 3), ORE[3])):
            px[y, x, :3] = c
    return px


def belly():
    rng = np.random.default_rng(9)
    px = np.zeros((16, 16, 4), dtype=np.uint8)
    px[..., 3] = 255
    for y in range(16):
        band = 2 if y % 4 else 1
        for x in range(16):
            t = band + (1 if rng.random() > 0.8 else 0) - (1 if rng.random() > 0.88 else 0)
            px[y, x, :3] = BELLY[max(0, min(3, t))]
    return px


def face():
    """the front of the head, 16 x 12 texels over 8 x 6 px: a heavy brow's shadow, two amber eyes, a wide mouth.
    The nose, the brow ridge and the jaw with its tusks are boxes in front of it."""
    px = stone(seed=21, flecks=False)
    rows = (
        '0000000000000000',
        '1000000000000001',
        '1100000000000011',
        '2oOOOo1111oOOOo2',
        '2OYYOO1221OOYYO2',
        '2OYpOO2222OOpYO2',
        '2oOOOo2222oOOOo2',
        '2322222222222232',
        '3210000000000123',
        '3211000000001123',
        '3322222222222233',
        '3333333333333333',
    )
    key = {'0': STONE[0], '1': STONE[1], '2': STONE[2], '3': STONE[3], 'o': hx('#a8660e'), 'O': hx('#ffc24a'),
           'Y': hx('#fff2a8'), 'p': hx('#2a1406')}
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            px[y, x, :3] = key[ch]
    return px


def ore():
    """raw copper: slanted facets, a bright edge on each, verdigris in the folds"""
    rng = np.random.default_rng(31)
    px = np.zeros((16, 16, 4), dtype=np.uint8)
    px[..., 3] = 255
    for y in range(16):
        for x in range(16):
            d = (x + 2 * y) % 8
            t = (3, 2, 2, 1, 1, 2, 3, 4)[d]
            if rng.random() > 0.9:
                t = max(0, t - 1)
            px[y, x, :3] = ORE[t]
            if d == 4 and rng.random() > 0.55:
                px[y, x, :3] = PATINA[int(rng.integers(0, 3))]
    return px


# 4 x 4 swatches of the bits texture (uv windows of a 16 px texture)
IVORY = [0.5, 0.5, 3.5, 3.5]
BLUEPRINT = [4.5, 0.5, 7.5, 3.5]
ROPE = [8.5, 0.5, 11.5, 3.5]
MOSS = [12.5, 0.5, 15.5, 3.5]
NAIL = [0.5, 4.5, 3.5, 7.5]
PAGE_END = [4.5, 4.5, 7.5, 7.5]
EAR = [8.5, 4.5, 11.5, 7.5]


def bits():
    rng = np.random.default_rng(41)
    px = np.zeros((16, 16, 4), dtype=np.uint8)
    px[..., 3] = 255
    px[..., :3] = STONE[1]
    swatches = (
        (0, 0, ('#d8c9a4', '#efe4c6', '#fff7de')),        # ivory (tusks)
        (4, 0, ('#22407a', '#2f5aa8', '#4a7ad0')),        # the blueprint page
        (8, 0, ('#5a4030', '#7a5a3c', '#96744c')),        # rope
        (12, 0, ('#3d6b2c', '#55883a', '#76a84c')),       # moss
        (0, 4, ('#26221f', '#322d29', '#3f3934')),        # nails
        (4, 4, ('#c9d6ee', '#e6eefc', '#ffffff')),        # the page's white edge
        (8, 4, ('#8a6f66', '#a1857a', '#b79a8e')),        # the inside of an ear
    )
    for x0, y0, tones in swatches:
        for y in range(4):
            for x in range(4):
                px[y0 + y, x0 + x, :3] = hx(tones[int(rng.integers(0, 3))])
    return px


# ----------------------------------------------------------------------------- the Kobold's and the rats' textures

SKIN = [hx(c) for c in ('#1e2633', '#2b3648', '#3a4a61', '#4b5f7a', '#62799a')]
TUNIC = [hx(c) for c in ('#4a3a28', '#5e4a33', '#73603f', '#877451')]
BURLAP = [hx(c) for c in ('#85754f', '#9c8b63', '#b3a279', '#c8b88f')]
FELT = [hx(c) for c in ('#6a1d1a', '#8a2922', '#a6362c', '#c14b3a')]
FUR = [hx(c) for c in ('#2a2420', '#3a322c', '#4a4038', '#5c5046', '#6e6156')]


def mottled(tones, seed, grain=0.2):
    """a field of one material: coarse blotches, single texels a tone off"""
    rng = np.random.default_rng(seed)
    px = np.zeros((16, 16, 4), dtype=np.uint8)
    px[..., 3] = 255
    top = len(tones) - 1
    coarse = rng.integers(1, top, size=(4, 4))
    tone = np.roll(np.kron(coarse, np.ones((4, 4), dtype=int)), 1, axis=0)
    jitter = rng.random((16, 16))
    tone = np.clip(np.where(jitter < grain, tone - 1, np.where(jitter > 1 - grain, tone + 1, tone)), 0, top)
    for y in range(16):
        for x in range(16):
            px[y, x, :3] = tones[tone[y, x]]
    return px


def kobold_skin():
    px = mottled(SKIN, 51, grain=0.14)
    # a few warts of bright cobalt
    for x, y in ((3, 5), (11, 2), (13, 12), (6, 13)):
        px[y, x, :3] = hx('#6fa0ff')
    return px


def kobold_face():
    """the front of the head, 16 x 12 texels: the cap's shadow, two big pale eyes with slit pupils, a wide grin"""
    px = mottled(SKIN, 53, grain=0.08)
    rows = (
        '0000000000000000',
        '1000000000000001',
        '1eEEEe1221eEEEe1',
        '1EWpWE2222EWpWE1',
        '1EWpWE2332EWpWE1',
        '1eEEEe2332eEEEe1',
        '2222223333222222',
        '2322222222222232',
        '31tTtTtTtTtTtT13',
        '3210000000000123',
        '3321111111111233',
        '3333222222223333',
    )
    key = {'0': SKIN[0], '1': SKIN[1], '2': SKIN[2], '3': SKIN[3], 'e': hx('#1d6a8a'), 'E': hx('#7fe3ff'),
           'W': hx('#eaffff'), 'p': hx('#06202c'), 't': hx('#e9e2c8'), 'T': hx('#141a24')}
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            px[y, x, :3] = key[ch]
    return px


def kobold_cloth():
    """the sack's burlap: a weave of two tones, a darker seam"""
    px = mottled(BURLAP, 57, grain=0.1)
    for y in range(16):
        for x in range(16):
            if (x + y) % 2 == 0:
                px[y, x, :3] = [max(0, int(c) - 14) for c in px[y, x, :3]]
    px[7, :, :3] = BURLAP[0]
    return px


def kobold_wear():
    """the top half the cap's red felt, the bottom half the jerkin's worn leather"""
    px = mottled(FELT, 59, grain=0.12)
    lower = mottled(TUNIC, 61, grain=0.16)
    px[8:, :, :] = lower[8:, :, :]
    return px


# 4 x 4 swatches of the Kobold's bits texture
COBALT = [0.5, 0.5, 3.5, 3.5]
GOLD = [4.5, 0.5, 7.5, 3.5]
K_ROPE = [8.5, 0.5, 11.5, 3.5]
LEATHER = [12.5, 0.5, 15.5, 3.5]
BRASS = [0.5, 4.5, 3.5, 7.5]
GLOW = [4.5, 4.5, 7.5, 7.5]
K_EAR = [8.5, 4.5, 11.5, 7.5]
PINK = [12.5, 4.5, 15.5, 7.5]
BEAD = [0.5, 8.5, 3.5, 11.5]
FELT_SW = [0.5, 0.5, 15.5, 7.5]
TUNIC_SW = [0.5, 8.5, 15.5, 15.5]


def kobold_bits():
    rng = np.random.default_rng(63)
    px = np.zeros((16, 16, 4), dtype=np.uint8)
    px[..., 3] = 255
    px[..., :3] = SKIN[1]
    swatches = (
        (0, 0, ('#1b3fae', '#2f62e0', '#6fa0ff')),        # cobalt ore
        (4, 0, ('#b8860b', '#e0b030', '#ffe07a')),        # a gold nugget
        (8, 0, ('#5a4030', '#7a5a3c', '#96744c')),        # rope
        (12, 0, ('#2a1f18', '#3a2b20', '#4b382a')),       # dark leather (belt, boots)
        (0, 4, ('#8a6a20', '#b8923a', '#e2c15e')),        # brass
        (4, 4, ('#ffd36a', '#ffe9a6', '#fff8dc')),        # the lantern's light
        (8, 4, ('#33415a', '#40516f', '#4f6385')),        # the inside of an ear
        (12, 4, ('#b98888', '#cc9c9a', '#dcb0ac')),       # a rat's pink (nose, ears, tail)
        (0, 8, ('#050505', '#0b0b0b', '#141414')),        # bead eyes
    )
    for x0, y0, tones in swatches:
        for y in range(4):
            for x in range(4):
                px[y0 + y, x0 + x, :3] = hx(tones[int(rng.integers(0, 3))])
    return px


def rat_fur():
    px = mottled(FUR, 67, grain=0.22)
    # a paler belly along the bottom rows
    for y in range(13, 16):
        for x in range(16):
            px[y, x, :3] = [min(255, int(c) + 26) for c in px[y, x, :3]]
    return px


TEXTURES = {'troll_stone': stone, 'troll_belly': belly, 'troll_face': face, 'troll_ore': ore, 'troll_bits': bits,
            'kobold_skin': kobold_skin, 'kobold_face': kobold_face, 'kobold_cloth': kobold_cloth,
            'kobold_wear': kobold_wear, 'kobold_bits': kobold_bits, 'rat_fur': rat_fur}
TEX_KEYS = {'s': 'troll_stone', 'b': 'troll_belly', 'f': 'troll_face', 'o': 'troll_ore', 'm': 'troll_bits',
            'k': 'kobold_skin', 'g': 'kobold_face', 'c': 'kobold_cloth', 'w': 'kobold_wear', 'n': 'kobold_bits',
            'r': 'rat_fur'}
# the texture a part's break particles take, by the part's first word
PARTICLE = {'troll': 'troll_stone', 'kobold': 'kobold_skin', 'rat': 'rat_fur'}
S, B, F, O, M = '#s', '#b', '#f', '#o', '#m'
K, G, C, W, N, R = '#k', '#g', '#c', '#w', '#n', '#r'


def swatch(frm, to, uv, rot=None):
    return face_box(frm, to, M, {f: (M, uv) for f in FACES}, rot=rot)


# ----------------------------------------------------------------------------- the parts, in troll space

def body():
    return [
        box([-5, 3.5, -3.5], [5, 9.5, 3.5], S),                                        # the trunk
        box([-4, 3.9, 3.5], [4, 8.3, 4.6], B),                                         # a pale belly
        box([-4.5, 9.5, -4], [4.5, 11, 1.5], S),                                       # the hunch
        box([-3.5, 6, -5], [3.5, 10.5, -3.5], S),                                      # a boulder of a back
        # copper growing out of the hunch
        box([-3.2, 10.6, -3.6], [-1.2, 13.2, -1.6], O, rot={'angle': 22.5, 'axis': 'z', 'origin': [-2.2, 10.6, -2.6]}),
        box([1.0, 10.6, -4.2], [3.2, 14.0, -2.0], O, rot={'angle': -22.5, 'axis': 'x', 'origin': [2.1, 10.6, -3.1]}),
        box([-0.9, 10.4, -4.6], [0.9, 12.6, -2.8], O, rot={'angle': 45, 'axis': 'y', 'origin': [0, 11, -3.7]}),
        box([-2.6, 7.5, -5.8], [-1.0, 9.3, -4.6], O, rot={'angle': -22.5, 'axis': 'z', 'origin': [-1.8, 8.4, -5.2]}),
        # moss on one shoulder
        swatch([2.0, 11.0, -1.8], [4.6, 11.3, 1.2], MOSS),
        swatch([4.5, 9.2, -1.2], [4.8, 11.1, 0.8], MOSS),
        # a rope belt, and the blueprint page rolled up in it behind
        swatch([-5.2, 4.3, -3.7], [5.2, 5.2, 3.7], ROPE),
        swatch([-4.2, 4.3, 3.5], [4.2, 5.2, 4.8], ROPE),
        swatch([-0.7, 3.0, 4.4], [0.7, 4.4, 5.0], ROPE),
        swatch([-3.6, 3.9, -5.3], [3.6, 5.5, -3.7], BLUEPRINT, rot={'angle': 22.5, 'axis': 'z', 'origin': [0, 4.7, -4.5]}),
        swatch([-4.0, 4.1, -5.1], [-3.6, 5.3, -3.9], PAGE_END, rot={'angle': 22.5, 'axis': 'z', 'origin': [0, 4.7, -4.5]}),
        swatch([3.6, 4.1, -5.1], [4.0, 5.3, -3.9], PAGE_END, rot={'angle': 22.5, 'axis': 'z', 'origin': [0, 4.7, -4.5]}),
    ]


def head():
    skull = face_box([-4, 9.5, -2], [4, 15.5, 4.5], S, {'south': (F, [0, 0, 16, 12])})
    return [
        skull,
        box([-4.3, 14.3, 4.1], [4.3, 15.7, 5.4], S),                                   # the brow ridge
        box([-1.2, 11.3, 4.5], [1.2, 13.5, 6.5], B),                                   # the nose
        box([-0.8, 10.9, 5.6], [0.8, 11.7, 6.9], B),                                   # ... and its tip
        box([-3.7, 9.3, 3.4], [3.7, 10.9, 5.4], S),                                    # the jaw, pushed forward
        swatch([-3.6, 10.9, 4.5], [-2.6, 12.0, 5.3], IVORY),                           # two tusks
        swatch([2.6, 10.9, 4.5], [3.6, 12.0, 5.3], IVORY),
        # ears: big, flat, tilted up and out, pale inside
        face_box([4, 11.6, 0.2], [7.6, 14.4, 1.0], S, {'south': (M, EAR)},
                 rot={'angle': 22.5, 'axis': 'z', 'origin': [4, 13, 0.6]}),
        face_box([-7.6, 11.6, 0.2], [-4, 14.4, 1.0], S, {'south': (M, EAR)},
                 rot={'angle': -22.5, 'axis': 'z', 'origin': [-4, 13, 0.6]}),
        # copper for hair
        box([-1.0, 15.3, -1.4], [1.0, 18.0, 0.6], O, rot={'angle': -22.5, 'axis': 'x', 'origin': [0, 15.5, -0.4]}),
        box([-0.9, 15.3, 1.2], [0.9, 17.3, 3.0], O, rot={'angle': 22.5, 'axis': 'x', 'origin': [0, 15.5, 2.1]}),
        box([1.3, 15.2, -0.2], [2.7, 16.8, 1.2], O, rot={'angle': -22.5, 'axis': 'z', 'origin': [2, 15.5, 0.5]}),
        box([-2.9, 15.2, 0.6], [-1.6, 16.5, 1.9], O, rot={'angle': 22.5, 'axis': 'z', 'origin': [-2.2, 15.5, 1.2]}),
    ]


def arm_l():
    return [
        box([5.0, 7.9, -1.7], [7.7, 10.1, 1.7], S),                                    # the shoulder
        box([5.4, 3.6, -1.2], [7.4, 8.0, 1.2], S),                                     # a long arm
        box([4.9, 0.7, -1.9], [8.1, 4.0, 1.9], S),                                     # a fist like a cobble
        box([5.5, 1.3, 1.9], [7.5, 3.3, 2.6], O),                                      # copper knuckles
        box([8.1, 1.6, -0.9], [8.6, 3.0, 0.9], O),
    ]


def leg_l():
    return [
        box([1.1, 1.4, -1.6], [4.1, 4.0, 1.6], S),
        box([0.8, 0.0, -1.8], [4.4, 1.5, 3.0], S),                                     # a flat foot
        swatch([1.0, 0.0, 3.0], [1.9, 0.9, 3.5], NAIL),                                # three toe nails
        swatch([2.15, 0.0, 3.0], [3.05, 0.9, 3.5], NAIL),
        swatch([3.3, 0.0, 3.0], [4.2, 0.9, 3.5], NAIL),
    ]


def chunk():
    """a lump of rock with a little copper in it: what flies when the troll crumbles"""
    return [
        box([-1.6, -1.4, -1.5], [1.6, 1.4, 1.5], S),
        box([-0.9, 0.9, -0.8], [1.1, 2.0, 0.9], S, rot={'angle': 22.5, 'axis': 'z', 'origin': [0, 1, 0]}),
        box([0.9, -0.7, -0.6], [2.1, 0.6, 0.8], O, rot={'angle': 22.5, 'axis': 'y', 'origin': [1.5, 0, 0]}),
    ]


# ----------------------------------------------------------------------------- the Kobold, in its own space

def bit(frm, to, uv, rot=None):
    return face_box(frm, to, N, {f: (N, uv) for f in FACES}, rot=rot)


def wear(frm, to, uv, rot=None):
    return face_box(frm, to, W, {f: (W, uv) for f in FACES}, rot=rot)


def kobold_body():
    return [
        wear([-3.2, 3.4, -2.2], [3.2, 8.6, 2.2], TUNIC_SW),                             # the jerkin
        wear([-3.6, 8.0, -2.6], [3.6, 9.4, 1.6], TUNIC_SW),                             # hunched shoulders
        bit([-3.4, 3.9, -2.4], [3.4, 4.8, 2.4], LEATHER),                               # a belt
        bit([-0.7, 3.8, 2.3], [0.7, 4.9, 2.8], BRASS),                                  # ... and its buckle
        bit([1.6, 4.8, 2.2], [2.5, 8.8, 2.5], K_ROPE),                                  # the sack's straps
        bit([-2.5, 4.8, 2.2], [-1.6, 8.8, 2.5], K_ROPE),
        # the sack of stolen ore on its back, tied at the neck, a lump of cobalt and a nugget looking out
        box([-3.8, 4.4, -7.0], [3.8, 10.4, -2.2], C),
        box([-3.1, 5.2, -7.9], [3.1, 9.4, -7.0], C),
        box([-1.7, 10.4, -5.7], [1.7, 11.8, -3.3], C),
        bit([-2.0, 10.3, -6.0], [2.0, 10.8, -3.0], K_ROPE),
        bit([-1.0, 11.5, -5.3], [0.5, 13.2, -3.8], COBALT, rot={'angle': 22.5, 'axis': 'z', 'origin': [-0.2, 11.6, -4.5]}),
        bit([0.6, 11.5, -4.7], [1.7, 12.6, -3.6], GOLD, rot={'angle': -22.5, 'axis': 'x', 'origin': [1.1, 11.6, -4.1]}),
        bit([-3.95, 6.0, -5.6], [-3.75, 7.6, -4.0], COBALT),                            # a tear, ore showing
    ]


def kobold_head():
    skull = face_box([-3.4, 8.8, -2.4], [3.4, 13.6, 3.2], K, {'south': (G, [0, 0, 16, 12])})
    return [
        skull,
        box([-0.8, 10.3, 3.2], [0.8, 11.7, 5.4], K),                                    # a long nose
        box([-0.5, 10.1, 5.0], [0.5, 10.9, 6.5], K),                                    # ... and its tip
        box([-2.2, 8.5, 2.0], [2.2, 9.5, 3.8], K),                                      # the chin
        # ears: long and pointed, out to the sides, paler inside
        face_box([3.4, 10.6, 0.0], [7.6, 12.4, 0.8], K, {'south': (N, K_EAR)},
                 rot={'angle': 22.5, 'axis': 'z', 'origin': [3.4, 11.5, 0.4]}),
        face_box([6.4, 11.9, 0.1], [9.0, 12.8, 0.7], K, {'south': (N, K_EAR)},
                 rot={'angle': 22.5, 'axis': 'z', 'origin': [3.4, 11.5, 0.4]}),
        face_box([-7.6, 10.6, 0.0], [-3.4, 12.4, 0.8], K, {'south': (N, K_EAR)},
                 rot={'angle': -22.5, 'axis': 'z', 'origin': [-3.4, 11.5, 0.4]}),
        face_box([-9.0, 11.9, 0.1], [-6.4, 12.8, 0.7], K, {'south': (N, K_EAR)},
                 rot={'angle': -22.5, 'axis': 'z', 'origin': [-3.4, 11.5, 0.4]}),
        # the red pointed cap: a brim, the crown, the point bent back
        wear([-3.8, 13.2, -2.8], [3.8, 14.3, 3.6], FELT_SW),
        wear([-2.9, 14.3, -2.5], [2.9, 16.1, 2.3], FELT_SW),
        wear([-1.9, 15.8, -2.9], [1.9, 17.9, 0.7], FELT_SW, rot={'angle': -22.5, 'axis': 'x', 'origin': [0, 16.0, -1.0]}),
        wear([-1.0, 17.0, -4.6], [1.0, 18.6, -1.8], FELT_SW, rot={'angle': -45, 'axis': 'x', 'origin': [0, 17.4, -2.6]}),
        bit([-0.6, 13.3, 3.5], [0.6, 14.2, 3.9], BRASS),                                # a brass badge on the brim
    ]


def kobold_arm_l():
    return [
        wear([3.2, 7.2, -1.3], [5.3, 9.1, 1.3], TUNIC_SW),                              # the sleeve's shoulder
        box([3.6, 4.4, -0.9], [5.0, 7.4, 0.9], K),                                      # a thin arm
        box([3.3, 3.0, -1.1], [5.3, 4.6, 1.1], K),                                      # the hand
        bit([3.2, 4.5, -1.0], [5.4, 5.0, 1.0], K_ROPE),                                 # a cuff of rope
    ]


def kobold_leg_l():
    return [
        box([1.0, 1.2, -1.0], [2.8, 3.6, 1.0], K),
        bit([0.7, 0.0, -1.3], [3.1, 1.3, 2.6], LEATHER),                                # a boot
        bit([1.3, 0.9, 2.1], [2.5, 1.9, 3.1], LEATHER, rot={'angle': -22.5, 'axis': 'x', 'origin': [1.9, 1.0, 2.4]}),
    ]


def kobold_lamp():
    """the lantern in its right hand: brass top and foot, the light between; a part of its own so it stays lit"""
    return [
        bit([-4.45, 2.6, -0.15], [-4.15, 3.2, 0.15], BRASS),                            # the ring it hangs by
        bit([-5.4, 2.3, -1.1], [-3.2, 2.7, 1.1], BRASS),
        face_box([-5.1, 0.9, -0.8], [-3.5, 2.3, 0.8], N, {f: (N, GLOW) for f in FACES}),
        bit([-5.3, 0.5, -1.0], [-3.3, 0.9, 1.0], BRASS),
    ]


def kobold_chunk():
    """what flies when the sack bursts: a lump of cobalt ore with a nugget in it"""
    return [
        bit([-1.4, -1.2, -1.3], [1.4, 1.2, 1.3], COBALT),
        bit([-0.8, 0.8, -0.7], [1.0, 1.9, 0.8], COBALT, rot={'angle': 22.5, 'axis': 'z', 'origin': [0, 1, 0]}),
        bit([0.8, -0.6, -0.5], [1.9, 0.5, 0.7], GOLD, rot={'angle': 22.5, 'axis': 'y', 'origin': [1.4, 0, 0]}),
    ]


# ----------------------------------------------------------------------------- the rats

def rat_sit():
    """sitting up on its haunches, nose in the air"""
    return [
        box([-1.5, 0.0, -2.4], [1.5, 2.4, -0.2], R),                                    # the haunches
        box([-1.2, 0.6, -0.4], [1.2, 2.8, 1.4], R),                                     # the chest, raised
        box([-0.9, 2.0, 0.8], [0.9, 3.5, 2.6], R),                                      # the head
        box([-0.5, 2.2, 2.6], [0.5, 3.0, 3.5], R),                                      # the snout
        bit([-0.25, 2.5, 3.5], [0.25, 2.9, 3.75], PINK),                                # the nose
        bit([0.6, 3.3, 0.9], [1.5, 4.2, 1.2], PINK),                                    # two round ears
        bit([-1.5, 3.3, 0.9], [-0.6, 4.2, 1.2], PINK),
        bit([0.88, 2.8, 1.9], [0.98, 3.1, 2.2], BEAD),                                  # bead eyes
        bit([-0.98, 2.8, 1.9], [-0.88, 3.1, 2.2], BEAD),
        box([0.4, 1.2, 1.2], [0.9, 1.9, 1.9], R),                                       # the forepaws, held up
        box([-0.9, 1.2, 1.2], [-0.4, 1.9, 1.9], R),
        bit([-0.3, 0.0, -5.2], [0.3, 0.5, -2.2], PINK),                                 # the tail, laid in a bend
        bit([-0.3, 0.0, -7.0], [0.3, 0.45, -4.8], PINK, rot={'angle': 45, 'axis': 'y', 'origin': [0, 0.2, -5.0]}),
    ]


def rat_run():
    """running flat: stretched out, the tail straight behind"""
    return [
        box([-1.3, 0.4, -2.6], [1.3, 2.1, 1.6], R),                                     # the body, low
        box([-0.9, 0.7, 1.4], [0.9, 2.1, 3.3], R),                                      # the head, forward
        box([-0.5, 0.8, 3.3], [0.5, 1.6, 4.3], R),
        bit([-0.25, 1.1, 4.3], [0.25, 1.5, 4.55], PINK),
        bit([0.6, 1.9, 1.5], [1.4, 2.7, 1.8], PINK, rot={'angle': -22.5, 'axis': 'x', 'origin': [1.0, 2.0, 1.6]}),
        bit([-1.4, 1.9, 1.5], [-0.6, 2.7, 1.8], PINK, rot={'angle': -22.5, 'axis': 'x', 'origin': [-1.0, 2.0, 1.6]}),
        bit([0.88, 1.4, 2.5], [0.98, 1.7, 2.8], BEAD),
        bit([-0.98, 1.4, 2.5], [-0.88, 1.7, 2.8], BEAD),
        box([0.7, 0.0, 1.6], [1.2, 0.6, 2.8], R),                                       # forelegs reaching
        box([-1.2, 0.0, 1.6], [-0.7, 0.6, 2.8], R),
        box([0.8, 0.0, -3.4], [1.3, 0.6, -2.0], R),                                     # hind legs pushing off
        box([-1.3, 0.0, -3.4], [-0.8, 0.6, -2.0], R),
        bit([-0.3, 1.0, -7.4], [0.3, 1.5, -2.6], PINK),                                 # the tail, straight
    ]


def mirrored(els):
    """the same part for the other side: x flipped"""
    out = []
    for e in els:
        f, t = e['from'], e['to']
        m = {'from': [-t[0], f[1], f[2]], 'to': [-f[0], t[1], t[2]], 'faces': {k: dict(v) for k, v in e['faces'].items()}}
        m['faces']['east'], m['faces']['west'] = m['faces']['west'], m['faces']['east']
        rot = e.get('rotation')
        if rot:
            o = rot['origin']
            m['rotation'] = {'angle': rot['angle'] if rot['axis'] == 'x' else -rot['angle'], 'axis': rot['axis'],
                             'origin': [-o[0], o[1], o[2]]}
        out.append(m)
    return out


PARTS = {'troll_body': body, 'troll_head': head, 'troll_arm_l': arm_l, 'troll_arm_r': lambda: mirrored(arm_l()),
         'troll_leg_l': leg_l, 'troll_leg_r': lambda: mirrored(leg_l()), 'troll_chunk': chunk,
         'kobold_body': kobold_body, 'kobold_head': kobold_head, 'kobold_arm_l': kobold_arm_l,
         'kobold_arm_r': lambda: mirrored(kobold_arm_l()), 'kobold_leg_l': kobold_leg_l,
         'kobold_leg_r': lambda: mirrored(kobold_leg_l()), 'kobold_chunk': kobold_chunk, 'kobold_lamp': kobold_lamp,
         'rat_sit': rat_sit, 'rat_run': rat_run}


def moved(els, pivot):
    """troll space to model space: the pivot goes to (8, 8, 8)"""
    out = []
    for e in els:
        m = dict(e)
        m['from'] = [round(e['from'][i] - pivot[i] + 8, 3) for i in range(3)]
        m['to'] = [round(e['to'][i] - pivot[i] + 8, 3) for i in range(3)]
        if 'rotation' in e:
            r = dict(e['rotation'])
            r['origin'] = [round(r['origin'][i] - pivot[i] + 8, 3) for i in range(3)]
            m['rotation'] = r
        out.append(m)
    return out


def model(name):
    els = moved(PARTS[name](), PIVOTS[name])
    used = sorted({f['texture'][1:] for e in els for f in e['faces'].values()})
    textures = {k: NS + TEX_KEYS[k] for k in used}
    textures['particle'] = NS + PARTICLE[name.split('_')[0]]
    m = {'textures': textures, 'elements': els}
    check(name, m)
    return m


# ----------------------------------------------------------------------------- preview

def render(path, yaw_deg, pitch_deg, images, k=30, size=760, parts=None, mid=8.0):
    """a whole creature standing, every texel a quad, painter's algorithm: for a look at it without a client"""
    import math
    from PIL import ImageDraw
    yaw, pitch = math.radians(yaw_deg), math.radians(pitch_deg)
    shade = {'up': 1.0, 'down': 0.5, 'north': 0.8, 'south': 0.8, 'west': 0.62, 'east': 0.62}

    def turn(p, rot):
        if not rot:
            return p
        a, o, ax = math.radians(rot['angle']), rot['origin'], rot['axis']
        x, y, z = (p[i] - o[i] for i in range(3))
        c, s = math.cos(a), math.sin(a)
        if ax == 'x':
            y, z = y * c - z * s, y * s + z * c
        elif ax == 'y':
            x, z = x * c + z * s, -x * s + z * c
        else:
            x, y = x * c - y * s, x * s + y * c
        return (x + o[0], y + o[1], z + o[2])

    def view(p):
        x, y, z = p[0], p[1] - mid, p[2]
        x, z = x * math.cos(yaw) - z * math.sin(yaw), x * math.sin(yaw) + z * math.cos(yaw)
        y, z = y * math.cos(pitch) + z * math.sin(pitch), -y * math.sin(pitch) + z * math.cos(pitch)
        return x, y, z

    # each face: its origin corner and the two edges that run along u and v of the texture
    def corners(f, t, name):
        x0, y0, z0 = f
        x1, y1, z1 = t
        return {'south': ((x0, y1, z1), (x1, y1, z1), (x0, y0, z1)), 'north': ((x1, y1, z0), (x0, y1, z0), (x1, y0, z0)),
                'east': ((x1, y1, z1), (x1, y1, z0), (x1, y0, z1)), 'west': ((x0, y1, z0), (x0, y1, z1), (x0, y0, z0)),
                'up': ((x0, y1, z0), (x1, y1, z0), (x0, y1, z1)), 'down': ((x0, y0, z1), (x1, y0, z1), (x0, y0, z0))}[name]

    quads = []
    for name in parts or [n for n in PARTS if n.startswith('troll_') and n != 'troll_chunk']:
        for e in PARTS[name]():
            for fname, face_def in e['faces'].items():
                o, u, v = corners(e['from'], e['to'], fname)
                tex = images[TEX_KEYS[face_def['texture'][1:]]]
                u0, v0, u1, v1 = face_def['uv']
                nu, nv = max(1, int(round(abs(u1 - u0)))), max(1, int(round(abs(v1 - v0))))
                for j in range(nv):
                    for i in range(nu):
                        col = tex[min(15, int(v0 + (j + 0.5) * (v1 - v0) / nv)), min(15, int(u0 + (i + 0.5) * (u1 - u0) / nu))]
                        pts = []
                        for a, b in ((i, j), (i + 1, j), (i + 1, j + 1), (i, j + 1)):
                            p = tuple(o[n] + (u[n] - o[n]) * a / nu + (v[n] - o[n]) * b / nv for n in range(3))
                            pts.append(view(turn(p, e.get('rotation'))))
                        depth = sum(p[2] for p in pts) / 4.0
                        quads.append((depth, pts, tuple(int(c * shade[fname]) for c in col[:3])))
    quads.sort(key=lambda q: q[0])
    img = Image.new('RGB', (size, size), (34, 36, 46))
    d = ImageDraw.Draw(img)
    for _, pts, col in quads:
        d.polygon([(size / 2 + p[0] * k, size / 2 - p[1] * k) for p in pts], fill=col)
    img.save(path)


def main(preview=None):
    os.makedirs(MODELS, exist_ok=True)
    os.makedirs(TEX, exist_ok=True)
    images = {}
    for name, fn in TEXTURES.items():
        images[name] = fn()
        image(images[name]).save(os.path.join(TEX, name + '.png'), optimize=True)
    for name in PARTS:
        with open(os.path.join(MODELS, name + '.json'), 'w', encoding='utf-8', newline='\n') as f:
            json.dump(model(name), f, indent=1)
            f.write('\n')
    assert set(PARTS) == set(CODES) == set(PIVOTS)
    icons_path = os.path.join(HERE, 'gui_icons.json')
    with open(icons_path, encoding='utf-8') as f:
        icons = json.load(f)
    icons[MATERIAL] = [[code, NS + name] for name, code in sorted(CODES.items(), key=lambda kv: kv[1])]
    with open(icons_path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(icons, f, indent=2, sort_keys=True)
        f.write('\n')
    if preview:
        stem, ext = os.path.splitext(preview)
        for tag, yaw, pitch in (('front', 25, 14), ('face', 0, 4), ('side', 80, 10), ('back', 205, 18)):
            render('%s_%s%s' % (stem, tag, ext), yaw, pitch, images)
        kobold = [n for n in PARTS if n.startswith('kobold_') and n != 'kobold_chunk']
        for tag, yaw, pitch in (('front', 25, 14), ('face', 0, 4), ('side', 80, 10), ('back', 205, 18)):
            render('%s_kobold_%s%s' % (stem, tag, ext), yaw, pitch, images, parts=kobold)
        for pose in ('rat_sit', 'rat_run'):
            render('%s_%s%s' % (stem, pose, ext), 60, 18, images, k=60, parts=[pose], mid=2.0)
    print('wrote %d mob parts, %d textures, %d codes on %s' % (len(PARTS), len(TEXTURES), len(CODES), MATERIAL))


if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) > 1 else None)
