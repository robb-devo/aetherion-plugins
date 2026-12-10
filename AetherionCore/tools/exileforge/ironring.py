"""The way to the Iron Ring, the Hollow Sun's crater (second round).

One comes along the rim from the east and went down to the bars over a heap: grass, moss, blackstone and three
kinds of stone in steps of whatever lay there. Now the rim walk is paved, a stair of six treads between cheeks
goes down into a sunken court before the bars, and the bars hang between two pylons under a lintel that carries
the ring the place is named for. The court's paving is scorched towards the crater.

The bars and the cells before and behind them (ExileDoors' gate "crater": 71..75 / 117..121 / -72, one stands
outside at 73.5 117 -69.5) are not touched.
"""
import random

import kit
from kit import st, slab

FLOOR = 116                         # the court's paving; one stands at 117
COURT = (69, -71, 77, -64)          # x1, z1, x2, z2
BARS_Z = -72
STAIR = (78, 83)                    # the treads' columns, rising to the east
STAIR_Z = (-67, -65)
WALK_Y = 122                        # the rim walk's paving where the stair comes up

PAVE = (("stone_bricks", 6), ("cracked_stone_bricks", 2), ("polished_andesite", 2), ("andesite", 1))
SCORCH = (("polished_blackstone_bricks", 5), ("cracked_polished_blackstone_bricks", 3), ("blackstone", 2),
          ("stone_bricks", 2))


def pylon(w, x1, x2, z1, z2, top):
    kit.box(w, x1, FLOOR + 1, z1, x2, FLOOR + 1, z2, "polished_blackstone")
    kit.box(w, x1, FLOOR + 2, z1, x2, top, z2, "smooth_sandstone")
    for x in (x1, x2):
        for z in (z1, z2):
            kit.box(w, x, FLOOR + 2, z, x, top - 2, z, "cut_sandstone")
    kit.box(w, x1, top - 1, z1, x2, top - 1, z2, "chiseled_sandstone")
    kit.box(w, x1, top, z1, x2, top, z2, "smooth_sandstone")
    for x in range(x1 - 1, x2 + 2):
        for z in range(z1 - 1, z2 + 2):
            edge = x in (x1 - 1, x2 + 1) or z == z2 + 1
            if edge and z >= z1 and w.is_air(x, top + 1, z):
                w.set(x, top + 1, z, slab("smooth_quartz_slab"))
    kit.box(w, x1, top + 1, z1, x2, top + 1, z2, "smooth_quartz")
    cx, cz = (x1 + x2) // 2, (z1 + z2) // 2
    w.set(cx, top + 2, cz, "polished_blackstone")
    w.set(cx, top + 3, cz, "gold_block")


def build(w, log=print):
    rng = random.Random(7306)
    x1, z1, x2, z2 = COURT
    kit.drop(w, 66, FLOOR + 1, -74, 84, FLOOR + 14, -62)
    # the court: cut out of the heap, paved, scorched towards the bars
    kit.air(w, x1, FLOOR + 1, z1, x2, FLOOR + 14, z2)
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            for y in (FLOOR - 2, FLOOR - 1):          # only where the heap left a hole under the paving
                if w.is_air(x, y, z):
                    w.set(x, y, z, "stone")
            near = (z - z1) / float(z2 - z1)
            rim = x in (x1, x2) or z == z2
            w.set(x, FLOOR, z, "polished_blackstone" if rim else
                  kit.pick(rng, SCORCH if rng.random() > near * 1.25 else PAVE))
    # a ring in the paving before the bars
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            r = dx * dx + dz * dz
            if 3 <= r <= 5:
                w.set(73 + dx, FLOOR, -68 + dz, "gilded_blackstone" if (dx + dz) % 2 == 0 else "polished_blackstone")
    # the walls round the court: where the heap stands higher than the paving it is faced
    for x in range(x1 - 1, x2 + 2):
        for z in range(z1 + 1, z2 + 2):
            if x1 <= x <= x2 and z <= z2:
                continue
            if STAIR_Z[0] - 1 <= z <= STAIR_Z[1] + 1 and x > x2:
                continue
            kit.air(w, x, FLOOR + 5, z, x, FLOOR + 14, z)
            kit.box(w, x, FLOOR - 1, z, x, FLOOR, z, "polished_blackstone_bricks")
            kit.box(w, x, FLOOR + 1, z, x, FLOOR + 3, z, "stone_bricks")
            w.set(x, FLOOR + 2, z, "cracked_stone_bricks" if rng.random() < 0.25 else "stone_bricks")
            w.set(x, FLOOR + 4, z, slab("stone_brick_slab"))
    # the pylons and the lintel with the ring
    top = FLOOR + 10
    pylon(w, 68, 70, BARS_Z, BARS_Z + 1, top)
    pylon(w, 76, 78, BARS_Z, BARS_Z + 1, top)
    for x in range(71, 76):
        w.set(x, FLOOR + 6, BARS_Z, "cut_sandstone")
        w.set(x, FLOOR + 7, BARS_Z, "gilded_blackstone" if x == 73 else "chiseled_sandstone")
        w.set(x, FLOOR + 8, BARS_Z, "smooth_sandstone")
        w.set(x, FLOOR + 9, BARS_Z, "smooth_quartz")
        for y in range(FLOOR + 10, FLOOR + 15):
            w.set(x, y, BARS_Z, "air")
    ring_y = FLOOR + 10
    for i, x in enumerate(range(71, 76)):
        for j in range(5):
            edge_x, edge_y = i in (0, 4), j in (0, 4)
            if edge_x and edge_y:
                continue
            elif edge_x:
                w.set(x, ring_y + j, BARS_Z, "chain[axis=y,waterlogged=false]")
            elif edge_y:
                w.set(x, ring_y + j, BARS_Z, "chain[axis=x,waterlogged=false]")
    # the stair down from the rim walk, between cheeks
    sx1, sx2 = STAIR
    for x in range(sx1, sx2 + 1):
        h = FLOOR + 1 + (x - sx1)
        for z in range(STAIR_Z[0] - 1, STAIR_Z[1] + 2):
            kit.air(w, x, h + 1, z, x, FLOOR + 14, z)
            kit.box(w, x, FLOOR - 1, z, x, h - 1, z, "stone_bricks")
            if STAIR_Z[0] <= z <= STAIR_Z[1]:
                w.set(x, h, z, st("stone_brick_stairs", "east"))
            else:
                w.set(x, h, z, "polished_blackstone_bricks")
                w.set(x, h + 1, z, "stone_bricks")
                w.set(x, h + 2, z, slab("stone_brick_slab"))
    for z in range(STAIR_Z[0] - 1, STAIR_Z[1] + 2):
        kit.air(w, sx2 + 1, WALK_Y + 1, z, sx2 + 2, FLOOR + 14, z)
        for x in (sx2 + 1, sx2 + 2):
            kit.box(w, x, FLOOR + 2, z, x, WALK_Y - 1, z, "stone_bricks")
            w.set(x, WALK_Y, z, kit.pick(rng, PAVE))
    # lamps: two dark posts at the stair's head, two standing lamps before the bars
    for z in (STAIR_Z[0] - 1, STAIR_Z[1] + 1):
        w.set(sx2 + 1, WALK_Y, z, "polished_blackstone")
        kit.post(w, sx2 + 1, WALK_Y + 1, z, 1.24, "lamps/post_dark")
    for x in (70, 76):
        w.set(x, FLOOR + 1, -70, "polished_blackstone")
        w.set(x, FLOOR + 2, -70, slab("polished_blackstone_slab"))
        kit.stand(w, x, FLOOR + 2, -70, soul=True)
    paved = walk(w, rng)
    log("iron ring: the court before the bars, pylons, lintel and ring, a stair of %d treads, %d cells of the "
        "rim walk paved" % (sx2 - sx1 + 1, paved))


SOFT_TOP = ("grass_block", "dirt", "coarse_dirt", "podzol", "moss_block", "stone", "andesite", "tuff", "gravel",
            "cobblestone", "mossy_cobblestone", "blackstone", "smooth_basalt", "stone_bricks",
            "cracked_stone_bricks", "mossy_stone_bricks", "calcite", "deepslate")
PLANTS = ("short_grass", "tall_grass", "fern", "large_fern", "poppy", "dandelion", "dead_bush", "azure_bluet",
          "oxeye_daisy", "cornflower", "moss_carpet")


def walk(w, rng):
    """The rim walk east of the stair, to where the old steps go down to the town: a paved lane three wide on the
    ground that is there."""
    n = 0
    for x in range(STAIR[1] + 3, 107):
        for z in (-66, -65, -64):
            y = w.top(x, z)
            while y > 110 and w.name(x, y, z) in PLANTS:
                w.set(x, y, z, "air")
                y -= 1
            if not 118 <= y <= 126 or w.name(x, y, z) not in SOFT_TOP:
                continue
            w.set(x, y, z, kit.pick(rng, PAVE))
            n += 1
    return n
