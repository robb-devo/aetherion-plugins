#!/usr/bin/env python3
"""The Pocket Press charm (AccessoryItems#pressCharm, piston CMD 3203), 2026-12-04.

    python gen_charm_press.py [preview.png]

Writes assets/minecraft/textures/item/charm_press.png and assets/minecraft/models/item/charm_press.json under
AetherionItems/resourcepack. build_served_pack.py copies both, adds the piston override and gives the model the
small charm hand transform like every other charm_* model.

House style of the charm medallions: a round copper medallion with a dark rim, the motif in steel on it. Here a
little screw press: two posts, a cross beam with the crank on top, the plate pressing a block of ore.
"""
import json
import os
import sys

from px_art import COPPER, STEEL, Px, hx, ramp

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.normpath(os.path.join(HERE, '..', 'resourcepack', 'assets', 'minecraft'))
TEX = os.path.join(PACK, 'textures', 'item', 'charm_press.png')
MODEL = os.path.join(PACK, 'models', 'item', 'charm_press.json')
N = 32
ORE = ramp('#1c1a20', '#3a3640', '#5e5866', '#857d8c', '#b0a8b6', '#d8d2dc')
FLECK = hx('#e08a4a')


def press():
    p = Px(N, N)
    g = p.g
    medal = g.disc(16.0, 16.0, 14.6)
    p.shade(medal, COPPER)
    face = g.disc(16.0, 16.0, 12.2)
    p.put(face, COPPER[2])
    p.put(face & g.disc(14.6, 14.6, 11.0), COPPER[3])
    p.put(g.ring(16.0, 16.0, 12.6, 12.0), COPPER[1])
    # frame: two posts and the cross beam
    posts = g.rect(8, 9, 10, 25) | g.rect(22, 9, 24, 25)
    beam = g.rect(8, 8, 24, 11)
    base = g.rect(7, 24, 25, 26)
    p.shade(posts | beam | base, STEEL, soft=True)
    # the screw down the middle and the crank on top
    screw = g.rect(15, 4, 17, 15)
    p.shade(screw, STEEL, soft=True)
    for y in range(11, 15, 2):
        p.at(15, y, STEEL[1])
    crank = g.rect(11, 4, 21, 6)
    p.shade(crank, STEEL, soft=True)
    p.put(g.rect(19, 2, 21, 4), STEEL[4])
    # the plate pressing down
    plate = g.rect(11, 15, 21, 17)
    p.shade(plate, STEEL)
    # the ore block being pressed, a few copper flecks
    block = g.rect(12, 18, 20, 24)
    p.shade(block, ORE)
    for x, y in ((13, 19), (17, 20), (14, 22), (18, 22)):
        p.at(x, y, FLECK)
    p.outline(medal, COPPER[0])
    return p


def main():
    img = press().image()
    os.makedirs(os.path.dirname(TEX), exist_ok=True)
    img.save(TEX)
    os.makedirs(os.path.dirname(MODEL), exist_ok=True)
    with open(MODEL, 'w', encoding='utf-8', newline='\n') as f:
        json.dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': 'minecraft:item/charm_press'}}, f, indent=2)
        f.write('\n')
    if len(sys.argv) > 1:
        img.resize((N * 12, N * 12), 0).save(sys.argv[1])
    print('wrote', TEX, MODEL)


if __name__ == '__main__':
    main()
