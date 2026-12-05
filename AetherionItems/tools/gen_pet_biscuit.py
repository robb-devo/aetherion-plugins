#!/usr/bin/env python3
"""The Pet Biscuit (Aethermobs PetExpTreat#biscuit, cookie CMD 3210), 2026-12-05.

    python gen_pet_biscuit.py [preview.png]

Writes assets/minecraft/textures/item/pet_biscuit.png and assets/minecraft/models/item/pet_biscuit.json under
AetherionItems/resourcepack. build_served_pack.py copies both and adds the cookie override.

Robb 2026-12-04: "pet biscuit, irgendwie auch custom machen". A round biscuit with a scalloped rim, baked golden, with a paw
pressed into the middle, so it reads as pet food at a glance and not as the vanilla cookie.
"""
import json
import math
import os
import sys

from px_art import Px, hx, ramp

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.normpath(os.path.join(HERE, '..', 'resourcepack', 'assets', 'minecraft'))
TEX = os.path.join(PACK, 'textures', 'item', 'pet_biscuit.png')
MODEL = os.path.join(PACK, 'models', 'item', 'pet_biscuit.json')
N = 32
BAKE = ramp('#3a1c0c', '#7a4418', '#b87a2c', '#dba24a', '#f0c878', '#fff0c4')
PAW = hx('#6a3a14')
CRUMB = hx('#8c5a20')


def biscuit():
    p = Px(N, N)
    g = p.g
    # a round biscuit with a scalloped rim, baked golden
    body = g.disc(16.0, 16.0, 11.4)
    for i in range(10):
        a = math.tau * i / 10.0
        body = body | g.disc(16.0 + 11.4 * math.cos(a), 16.0 + 11.4 * math.sin(a), 2.6)
    p.shade(body, BAKE, soft=True)
    p.put(g.ring(16.0, 16.0, 10.4, 9.6), BAKE[2])
    # the paw pressed into the middle: one broad pad, four toes
    pad = g.ellipse(16.0, 19.2, 4.6, 3.6) | g.disc(13.2, 20.6, 2.2) | g.disc(18.8, 20.6, 2.2)
    p.put(pad, PAW)
    for x, y in ((9.8, 15.4), (13.6, 11.8), (18.4, 11.8), (22.2, 15.4)):
        p.put(g.ellipse(x, y, 1.9, 2.3), PAW)
    p.put(g.ellipse(15.4, 18.4, 2.2, 1.2), CRUMB)
    # crumbs of grain and two bright specks where the light sits
    for x, y in ((8, 20), (24, 21), (16, 25), (11, 9), (22, 9)):
        p.at(x, y, CRUMB)
    for x, y in ((9, 11), (12, 7), (7, 14)):
        p.at(x, y, BAKE[5])
    p.outline(body, BAKE[0])
    return p


def main():
    img = biscuit().image()
    os.makedirs(os.path.dirname(TEX), exist_ok=True)
    img.save(TEX)
    os.makedirs(os.path.dirname(MODEL), exist_ok=True)
    with open(MODEL, 'w', encoding='utf-8', newline='\n') as f:
        json.dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': 'minecraft:item/pet_biscuit'}}, f, indent=2)
        f.write('\n')
    if len(sys.argv) > 1:
        img.resize((N * 12, N * 12), 0).save(sys.argv[1])
    print('wrote', TEX, MODEL)


if __name__ == '__main__':
    main()
