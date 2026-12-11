"""The way up to the Iron Ring (third round, 2026-12-10 night).

Robb walked the second round to the Hollow Sun's gate: "der weg zum gate, is echt nicht clean. aufräumen." One came
from the street through the green lane behind the corner house, found a retaining wall and a heap with a broken
colonnade on it, and either climbed the heap or went all the way round by the old steps in the east; on the rim the
walk was one paved cell wide between the crater wall and a ridge of rubble, with holes under it.

Now the lane behind the house is paved from the street to a straight stair of seven treads between cheeks (the
Iron Ring's own stair: blackstone bricks under stone bricks under a slab) that comes up through the cleared heap
onto the rim walk; the walk is three wide, level at the stair's head, filled under and cleared over, with a curb
on the town side, from the Iron Ring's stair head to the old steps in the east. Two dark lamp posts stand at the
new stair's head, one more along the walk.
"""
import random

import kit
from kit import st, slab

from ironring import PAVE

LANE_X = (88, 90)                   # the green lane behind the corner house, and the new stair's width
LANE_Z = (-54, -41)                 # from the stair's foot to the street
LANE_Y = 114                        # the lane's ground: one stands at 115
STAIR_Z0 = -55                      # first tread; the treads rise towards the north (towards the crater)
TREADS = 7
WALK_Y = 122                        # the rim walk's paving (Iron Ring's WALK_Y); one stands at 123
WALK_X = (85, 107)
WALK_Z = (-65, -63)
CURB_Z = -62
OPEN_EAST = 101                     # from here the walk stays open to the town side: the old steps go down there

PLANTS = ("short_grass", "tall_grass", "fern", "large_fern", "poppy", "dandelion", "dead_bush", "azure_bluet",
          "oxeye_daisy", "cornflower", "moss_carpet", "pink_petals", "sweet_berry_bush", "flowering_azalea", "azalea")


def build(w, log=print):
    rng = random.Random(7311)
    x1, x2 = LANE_X
    top_z = STAIR_Z0 - TREADS + 1               # the last tread
    head_z = top_z - 1                          # the landing cell row, at the walk's height (the curb line)
    # what the round rebuilds: the story's lamps and fixtures in it go (nothing is listed there but the box is kept
    # so a later run sees the same story)
    kit.drop(w, x1 - 1, LANE_Y + 1, head_z, x2 + 1, WALK_Y + 8, STAIR_Z0 + 2)
    kit.drop(w, WALK_X[0] + 1, WALK_Y + 1, WALK_Z[0], WALK_X[1], WALK_Y + 8, CURB_Z)

    # the lane: paved three wide from the street to the stair's foot, nothing growing on the paving
    paved = 0
    for z in range(LANE_Z[0], LANE_Z[1] + 1):
        for x in range(x1, x2 + 1):
            for y in range(LANE_Y + 1, LANE_Y + 5):
                if w.name(x, y, z) in PLANTS:
                    w.set(x, y, z, "air")
            w.set(x, LANE_Y, z, "polished_andesite" if x in (x1, x2) and z % 4 == 0 else kit.pick(rng, PAVE))
            paved += 1
    # the stair's foot is free of the leftovers that lay about there
    kit.air(w, x1 - 1, LANE_Y + 1, STAIR_Z0 + 1, x2 + 1, LANE_Y + 9, LANE_Z[0])

    # the heap and its broken colonnade go where the stair runs
    kit.air(w, x1 - 2, WALK_Y - 1, head_z, x2 + 3, WALK_Y + 6, STAIR_Z0 - 2)
    # the stair, between cheeks
    for k in range(TREADS):
        z = STAIR_Z0 - k
        h = LANE_Y + 1 + k
        for x in range(x1 - 1, x2 + 2):
            kit.air(w, x, h + 1, z, x, WALK_Y + 6, z)
            kit.box(w, x, LANE_Y - 2, z, x, h - 1, z, "stone_bricks")
            if x1 <= x <= x2:
                w.set(x, h, z, st("stone_brick_stairs", "north"))
            else:
                w.set(x, h, z, "polished_blackstone_bricks")
                w.set(x, h + 1, z, "stone_bricks")
                w.set(x, h + 2, z, slab("stone_brick_slab"))
    # the landing: the curb's gap, at the walk's height
    for x in range(x1, x2 + 1):
        kit.box(w, x, LANE_Y - 2, head_z, x, WALK_Y - 1, head_z, "stone_bricks")
        w.set(x, WALK_Y, head_z, kit.pick(rng, PAVE))
        kit.air(w, x, WALK_Y + 1, head_z, x, WALK_Y + 6, head_z)

    # the rim walk: three wide and level, filled under, cleared over, between the crater wall and a curb
    walk = 0
    for x in range(WALK_X[0], WALK_X[1] + 1):
        for z in range(WALK_Z[0], WALK_Z[1] + 1):
            for y in range(WALK_Y - 6, WALK_Y):
                if w.is_air(x, y, z) or w.name(x, y, z) in PLANTS or w.name(x, y, z) in ("light",):
                    w.set(x, y, z, "stone")
            w.set(x, WALK_Y, z, kit.pick(rng, PAVE))
            kit.air(w, x, WALK_Y + 1, z, x, WALK_Y + 7, z)
            walk += 1
        z = CURB_Z
        if x1 <= x <= x2 or x >= OPEN_EAST:
            continue
        if x in (x1 - 1, x2 + 1):
            continue                                # the stair head's posts stand here
        for y in range(WALK_Y - 6, WALK_Y + 1):
            if w.is_air(x, y, z) or w.name(x, y, z) in PLANTS:
                w.set(x, y, z, "stone")
        w.set(x, WALK_Y, z, "stone_bricks")
        w.set(x, WALK_Y + 1, z, slab("stone_brick_slab"))
        kit.air(w, x, WALK_Y + 2, z, x, WALK_Y + 7, z)
    # lamps: dark posts at the new stair's head (like the Iron Ring's), one more halfway along the walk
    for x in (x1 - 1, x2 + 1):
        kit.box(w, x, LANE_Y - 2, head_z, x, WALK_Y - 1, head_z, "stone_bricks")
        w.set(x, WALK_Y, head_z, "polished_blackstone")
        kit.air(w, x, WALK_Y + 1, head_z, x, WALK_Y + 7, head_z)
        kit.post(w, x, WALK_Y + 1, head_z, 1.24, "lamps/post_dark")
    w.set(98, WALK_Y + 1, CURB_Z, "air")
    w.set(98, WALK_Y, CURB_Z, "polished_blackstone")
    kit.post(w, 98, WALK_Y + 1, CURB_Z, 1.24, "lamps/post_dark")
    log("ring way: %d cells of the lane paved, a stair of %d treads up the heap, %d cells of the rim walk level at "
        "%d" % (paved, TREADS, walk, WALK_Y))
