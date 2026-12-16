"""Floor 2, Frostbound: the medium rooms (see floor2.py for the floor's story, look and the room list PLAN).

Each room: `@room def f2_<id>()` returning a finished core.Room (f2_kit.new(...), ..., r.finish()).
"""
import math

import numpy as np

import core
import kit
import f2_kit as fk
from f2_kit import F2
from kit import stair, slab

ROOMS = {}


def room(fn):
    ROOMS[fn.__name__] = fn
    return fn


def _feet(r, x, z, y=1):
    """Feet level in the column (x, z): the first free cell at or over y (on a drift, on a stair)."""
    while not r.is_air(x, y, z) and y < r.H - 2:
        y += 1
    return y


def _pad(r, x, z, y=1):
    """A monster's pad on whatever lies there."""
    r.pad(x, z, _feet(r, x, z, y) - 1)


# ---------------------------------------------------------------------------------------------------- MEDIUM
@room
def f2_drill_yard():
    """Drill Yard: the covered yard of the inner keep, a sand floor between two arcades, pells and butts, the
    sergeant's stand in the corner. The vault fell in along its ridge: a white slot from end to end, a snowfield
    under it, and the recruits still standing in their two lines."""
    r = fk.new("f2_drill_yard", 31, 23, depth=2, cls="MEDIUM", title="Drill Yard")
    S, c = r.S, r.c
    X, Y, Z = r.X, r.Y, r.Z
    ribs = (7, 12, 18, 23)
    bays = ((3, 6), (8, 11), (13, 17), (19, 22), (24, 27))
    # --- air
    r.carve(kit.hall(r, 8, 3, 22, 27, spring=9, rise=7, axis="z", pointed=True, ribs=ribs))
    for (x1, x2) in ((4, 6), (24, 26)):
        r.carve(kit.hall(r, x1, 3, x2, 27, spring=4, rise=2, axis="z", pointed=True))
    for (z1, z2) in bays:
        r.carve(fk.pointed(r, "x", z1, z2, 7, 1, spring=4, rise=3))
        r.carve(fk.pointed(r, "x", z1, z2, 23, 1, spring=4, rise=3))
    r.carve(fk.pointed(r, "x", 13, 17, 2, 2, spring=4, rise=2))
    r.carve(fk.pointed(r, "x", 13, 17, 28, -2, spring=4, rise=2))
    r.door("MINZ", deep=3)
    r.door("MAXZ", deep=3)
    r.door("MINX")
    r.door("MAXX")
    floor, wall, ceil = r.line(F2)
    fk.frame(r)
    kit.dado(r, F2, wall, 1, 1)
    nave = (X >= 7) & (X <= 23)
    kit.band(r, wall & nave, 9, F2["band"])
    fk.ribs(r, wall & nave, ceil & nave, ribs, y1=6)
    yard = floor & (Y == 0) & (X >= 9) & (X <= 21) & (Z >= 4) & (Z <= 26)
    kit.paint(r, yard, [("sand", 5), ("smooth_sandstone", 1.0), ("sandstone", 0.6)], 3.0)
    r.fill(19, 1, 4, 21, 1, 5, "stone_bricks")                                              # the sergeant's stand
    for z in (4, 5):
        r.set(18, 1, z, stair("stone_brick", "east"))
    for x in (19, 20, 21):
        r.set(x, 1, 6, slab("stone_brick"))
    # --- the cold: the ridge of the vault gone from end to end, and what came through
    for i, z in enumerate((7.5, 12.5, 17.5, 22.5)):
        fk.breach(r, 15.0 + (0.6 if i % 2 else -0.5), 16.4, z, rad=(2.3, 2.2, 3.2), out=(0, 1, 0), light=15,
                  seed=i + 1, deep=2.2)
    kit.heap(r, 14.0, 10.0, 3.0, 2.0, F2, seed=1)
    kit.heap(r, 16.5, 20.5, 3.4, 2.6, F2, seed=2)
    ends = lambda x, z: z <= 4 or z >= 26                                                # noqa: E731
    for i, (cz, peak) in enumerate(((7.0, 2.0), (12.0, 3.0), (17.5, 2.4), (22.5, 3.2))):
        fk.drift(r, 15.0 + (0.8 if i % 2 else -0.8), cz, 6.2, peak, seed=i + 3, keep_out=ends, power=1.15)
    fk.frost(r, wall | ceil, [(15, 15, 8, 7.0), (15, 15, 15, 7.0), (15, 15, 22, 7.0)], amount=0.7)
    fk.frost(r, wall | ceil, amount=0.25, seed=58, snow=False)
    fk.sheathe(r, wall | ceil, [(9, 11, 15, 2.4, 2.4), (21, 12, 9, 2.6, 2.0), (21, 11, 22, 2.4, 2.0)], seed=3)
    for (x, z, n_) in ((12, 9, 2), (18, 14, 2), (13, 19, 1), (17, 24, 2), (12, 24, 1), (18, 6, 1)):
        fk.fang(r, x, z, n_, y=4, scale=1.1)
    fk.dust(r, ((9, 13), (21, 17), (10, 16), (20, 13), (5, 12), (25, 18), (9, 26), (21, 4)))
    # --- the recruits, the sergeant, what they drilled at
    for z in (6, 10, 20, 24):
        fk.on_snow(r, "dgn2_frozen_guard", 10, z, sink=0.15, yaw=270.0, scale=1.1)
        fk.on_snow(r, "dgn2_frozen_guard", 20, z, sink=0.15, yaw=90.0, scale=1.1)
    r.stand("dgn2_frozen_guard", 20, 4, y=2, yaw=200.0, scale=1.18)
    r.stand("dgn2_standard", 21, 5, y=2, yaw=200.0, scale=1.2)
    for (x, z) in ((12, 8), (18, 12), (12, 22), (18, 18)):
        fk.on_snow(r, "dgn2_pell", x, z, sink=0.3, yaw=x * 20.0, scale=1.15)
    r.stand("dgn2_target", 10, 26, yaw=180.0, scale=1.2)
    r.stand("dgn2_target", 12, 26, yaw=180.0, scale=1.2, dx=0.3)
    r.stand("dgn2_target", 20, 26, yaw=180.0, scale=1.2)
    fk.on_snow(r, "dgn2_snowed_man", 15, 14, yaw=30.0, scale=1.3)
    fk.on_snow(r, "dgn2_snowed_man", 14, 21, yaw=210.0, scale=1.2)
    for (z1, z2) in (bays[0], bays[1], bays[3], bays[4]):
        r.on_wall("dgn2_rack_arms", 4, 1, z1 + 1, "west", scale=1.1, slide=0.5)
        r.on_wall("dgn2_shields", 26, 2, z1 + 1, "east", scale=1.1, slide=0.5)
    for (x, z, yaw) in ((5, 9, 0.0), (5, 20, 0.0), (25, 5, 0.0), (25, 25, 0.0)):
        r.stand("dgn2_bench", x, z, yaw=90.0 + yaw, scale=1.0)
    r.stand("dgn2_armour_stand", 25, 9, yaw=90.0, scale=1.1)
    r.stand("dgn2_armour_stand", 25, 21, yaw=90.0, scale=1.1)
    r.stand("dgn2_spear_stand", 5, 5, yaw=0.0, scale=1.0)
    r.stand("dgn2_spear_stand", 5, 25, yaw=40.0, scale=1.0)
    r.stand("dgn2_locker", 4, 11, yaw=90.0, scale=0.9)
    r.stand("dgn2_crates_frost", 26, 19, yaw=250.0, scale=1.1)
    r.stand("dgn2_frozen_sit", 4, 21, yaw=90.0, scale=1.1, dx=-0.2)
    for z in (7, 23):
        r.on_wall("dgn2_banner", 9, 6, z, "west", scale=1.5)
        r.on_wall("dgn2_banner", 21, 6, z, "east", scale=1.5)
    # --- light
    for z in (5, 15, 25):
        r.pendant("dgn2_lamp_hang", 11, z, drop=5, scale=2.0, level=15, y=4)
        r.pendant("dgn2_lamp_hang", 19, z, drop=5, scale=2.0, level=15, y=4)
    for z in ribs:
        r.on_wall("dgn2_lamp_wall", 9, 3, z, "west", scale=1.15, level=15, dy=0.2)
        r.on_wall("dgn2_lamp_wall", 21, 3, z, "east", scale=1.15, level=15, dy=0.2)
    for (x, z, side) in ((5, 3, "north"), (25, 3, "north"), (5, 27, "south"), (25, 27, "south")):
        r.on_wall("dgn2_lamp_wall", x, 2, z, side, scale=1.0, level=15, dy=0.2)
    for (x, z) in ((12, 4), (18, 26), (5, 12), (25, 18)):
        r.lamp("dgn2_brazier_cold", x + 0.5, 1, z + 0.5, 30.0 * x, 15, 1.1)
    r.loot = (20, 5, 1)
    for p in ((5, 7), (25, 7), (5, 23), (25, 23)):
        r.pad(*p)
    for p in ((15, 9), (15, 21), (12, 15), (18, 15), (14, 6), (16, 24), (9, 15), (21, 15)):
        _pad(r, *p)
    r.views = [((15.5, 2.7, 3.5), (15.5, 7.0, 24.0)), ((5.5, 2.7, 15.5), (22.0, 6.0, 12.0)),
               ((20.5, 3.7, 5.2), (11.0, 4.0, 22.0))]
    return r.finish()


@room
def f2_kitchens():
    """The Kitchens: two great hearths under their hoods in the north wall, the long preparing tables, the
    scullery in the corner. The cistern pipe runs over the hearths, and that is where it burst: it put both
    fires out for good. The hoods and the flues are pillars of ice, the cooks are under them, and the floor
    before the hearths is a sheet of it."""
    r = fk.new("f2_kitchens", 31, 20, depth=2, cls="MEDIUM", title="The Kitchens")
    S, c = r.S, r.c
    X, Y, Z = r.X, r.Y, r.Z
    ribs = (10, 20)
    hearths = (7, 23)                                                                     # their middle x
    # --- air
    r.carve(kit.hall(r, 4, 8, 26, 24, spring=6, rise=6, axis="x", pointed=True, ribs=ribs))
    for hx in hearths:
        r.carve(fk.pointed(r, "z", hx - 2, hx + 2, 7, -3, spring=3, rise=2))                # the hearth
        r.carve(r.box(hx - 1, 5, 5, hx + 1, 15, 6))                                       # its flue
    r.carve(r.box(4, 1, 26, 10, 4, 27))                                                   # the scullery
    r.carve(fk.arcade(r, "z", (4, 8), 3, 25, 1, spring=2, rise=2))
    r.carve(fk.pointed(r, "z", 13, 17, 28, -4, spring=4, rise=2))
    r.carve(fk.pointed(r, "x", 13, 17, 2, 2, spring=4, rise=2))
    r.carve(fk.pointed(r, "x", 13, 17, 28, -2, spring=4, rise=2))
    r.door("MAXZ")
    r.door("MINX")
    r.door("MAXX")
    floor, wall, ceil = r.line(F2)
    fk.frame(r)
    kit.dado(r, F2, wall, 1, 1)
    nave = (Z >= 7) & (Z <= 25)
    kit.band(r, wall & nave, 6, F2["band"])
    fk.ribs(r, wall & nave, ceil & nave, ribs, axis="x", y1=5)
    fk.ridge(r, ceil & (Y >= 11), axis="x", at=16)
    kit.paint(r, floor & (Y == 0) & (Z >= 13) & (Z <= 17), F2["aisle"], 4.0)
    for hx in hearths:                                                                    # the hoods
        for x in range(hx - 3, hx + 4):
            edge = abs(x - hx) == 3
            r.set(x, 5, 8, F2["trim"] if edge else "stone_bricks")
            r.set(x, 6, 8, F2["trim"] if edge else "stone_bricks")
            r.set(x, 7, 8, stair("stone_brick", "north"))
            r.set(x, 5, 9, stair("stone_brick", "north", top=True))
            r.set(x, 6, 9, stair("stone_brick", "north"))
        r.set(hx, 6, 8, F2["cap"])
        r.glow(hx, 2, 7, 13)
        r.glow(hx, 4, 8, 12)
        back = (Z <= 6) & (np.abs(X - hx) <= 3) & (wall | floor | ceil) & (Y <= 6)
        kit.paint(r, back, [("deepslate_bricks", 4), ("cobbled_deepslate", 1.5), ("polished_deepslate", 1)])
    for x in range(4, 27):                                                                # the cistern pipe
        if any(abs(x - hx) <= 1 for hx in hearths) or not r.is_air(x, 9, 10):
            continue
        r.set(x, 9, 10, "lightning_rod[facing=east]")
    for x in (5, 6, 7):                                                                   # the scullery's trough
        r.set(x, 1, 27, "blue_ice" if x == 6 else "packed_ice")
        r.set(x, 1, 26, stair("stone_brick", "south"))
    r.set(8, 1, 27, "stone_bricks")
    r.set(4, 1, 27, "stone_bricks")
    for (x, side) in ((6, "south"), (24, "south")):
        fk.lancet(r, x, 4, 24 if x == 24 else 27, side, height=3 if x == 6 else 5, width=1, light=14)
    # --- the cold: the burst over both hearths
    for i, hx in enumerate(hearths):
        for z in (5, 6):
            for x in range(hx - 1, hx + 2):
                for y in range(1, 16):
                    if r.is_air(x, y, z):
                        r.set(x, y, z, "blue_ice" if core.hash01(x, y, z, r.seed) < 0.45 else "packed_ice")
        for (x, top) in ((hx - 2, 2), (hx + 2, 3 - i), (hx - 1, 4), (hx + 1, 4)):
            for y in range(1, top + 1):
                if r.is_air(x, y, 7):
                    r.set(x, y, 7, "packed_ice")
        r.set(hx, 8, 10, "packed_ice")
        r.set(hx, 7, 10, "blue_ice")
        fk.sheathe(r, wall | ceil | floor, [(hx, 6, 8, 3.6, 1.5), (hx, 1, 9, 2.6)], seed=3 + i)
        r.hang("dgn2_icicles_wide", hx + 0.5, 5.0, 8.6, yaw=0.0, scale=1.6)
        r.hang("dgn2_icicle_big", hx + 0.5 + (1.2 if i else -1.2), 7.0, 10.5, yaw=40.0 * i, scale=1.0)
    fk.pool(r, 7.5, 11.0, 4.6, 3.2, blue=0.45)
    fk.pool(r, 22.5, 11.5, 5.0, 3.6, blue=0.45, seed=72)
    fk.pool(r, 15.0, 10.0, 3.6, 1.8, seed=73)
    fk.frost(r, wall | ceil, [(7, 8, 8, 6.5), (23, 8, 8, 6.5), (6, 3, 27, 4.0)], amount=0.62)
    fk.frost(r, wall | ceil, amount=0.25, seed=58, snow=False)
    fk.fringe(r, ((5, 10), (12, 10), (18, 10), (25, 10)), y=8, scale=1.0, along="x")
    for (x, z, sc) in ((9, 10, 1.1), (21, 10, 1.2), (5, 12, 0.8), (25, 13, 0.9), (15, 9, 0.9)):
        r.stand("dgn2_ice_spikes", x, z, yaw=x * 23.0, scale=sc)
    # --- the cooks and their work
    for i, hx in enumerate(hearths):
        r.stand("dgn2_cauldron", hx, 9, yaw=30.0 * i, scale=1.15, dz=0.1)
        r.stand("dgn2_frozen_push", hx, 10, yaw=180.0, scale=1.1, dz=0.45, dx=0.15 if i else -0.1)
        r.block_prop(hx, 1, 9)
    for i, x in enumerate((10.6, 12.9, 17.1, 19.4)):
        r.prop("dgn2_table", x, 1, 20.5, 0.0 if i % 2 else 180.0, 1.1)
    r.prop("dgn2_bench", 11.7, 1, 21.9, 0.0, 1.1)
    r.prop("dgn2_bench", 18.3, 1, 21.9, 0.0, 1.1)
    r.stand("dgn2_cauldron", 15, 20, yaw=70.0, scale=1.0)
    r.on_wall("dgn2_pots", 13, 3, 8, "north", scale=1.2)
    r.on_wall("dgn2_pots", 17, 3, 8, "north", scale=1.2)
    r.on_wall("dgn2_pots", 6, 2, 27, "south", scale=0.9, dy=0.6, slide=2.5)
    for (x, z, yaw) in ((12, 12, 0.0), (18, 12, 0.0), (15, 19, 90.0)):
        r.hang("dgn2_hooks", x + 0.5, r.roof(x, z, 3), z + 0.5, yaw=yaw, scale=1.2)
    for (x, z, yaw, sc) in ((25, 22, 250.0, 1.3), (26, 20, 270.0, 1.2), (24, 23, 200.0, 1.25), (4, 21, 90.0, 1.25),
                            (10, 27, 150.0, 1.0)):
        r.stand("dgn2_cask", x, z, yaw=yaw, scale=sc)
    r.stand("dgn2_crates_frost", 22, 23, yaw=160.0, scale=1.2)
    r.stand("dgn2_crates_frost", 5, 23, yaw=30.0, scale=1.1)
    r.stand("dgn2_frozen_sit", 4, 19, yaw=90.0, scale=1.1, dx=-0.2)
    r.stand("dgn2_frozen_guard", 14, 19, yaw=10.0, scale=1.1, dz=-0.2)
    r.stand("dgn2_locker", 26, 10, yaw=270.0, scale=0.9)
    # --- light
    for x in (7, 15, 23):
        r.pendant("dgn2_lamp_hang", x, 16, drop=4, scale=2.0, level=15)
    for x in ribs:
        r.on_wall("dgn2_lamp_wall", x, 3, 23, "south", scale=1.15, level=15, dy=0.2)
        r.on_wall("dgn2_lamp_wall", x, 3, 9, "north", scale=1.15, level=15, dy=0.2)
    r.on_wall("dgn2_lamp_wall", 9, 2, 27, "south", scale=0.9, level=14, dy=0.3)
    for (x, z) in ((15, 11), (5, 16), (25, 17), (12, 23), (19, 23)):
        r.lamp("dgn2_brazier_cold", x + 0.5, 1, z + 0.5, 25.0 * x, 15, 1.05)
    r.loot = (9, 26)
    for p in ((7, 13), (23, 13), (15, 14), (10, 16), (20, 16), (8, 21), (22, 20), (15, 22), (12, 10), (18, 11)):
        r.pad(*p)
    r.views = [((15.5, 2.7, 23.0), (9.0, 4.0, 8.0)), ((2.6, 2.7, 15.5), (24.0, 4.5, 9.0)),
               ((24.5, 2.7, 21.5), (8.0, 3.0, 10.0))]
    return r.finish()


@room
def f2_wall_walk():
    """The Wall Walk: a stretch of the curtain wall in section. Inside it, low, the casemates' passage; on top,
    under the great roof, the covered walk; on the ward's side the two stairs up to it. The outer face is torn
    off for half the length: the walk hangs open over the white, its floor gone in the middle and bridged by
    ice, and the drift stands against the wall as high as the casemates."""
    r = fk.new("f2_wall_walk", 31, 21, depth=5, cls="MEDIUM", title="The Wall Walk")
    S, c = r.S, r.c
    X, Y, Z = r.X, r.Y, r.Z
    WALK = 7                                                                              # the walk's floor row
    ribs = (9, 15, 21)
    n = r.noise(2.2, 5)
    # --- air
    big = kit.hall(r, 3, 12, 27, 26, spring=11, rise=6, axis="x", pointed=True, ribs=ribs)
    r.carve(big & ((Z >= 19) | (Y >= WALK + 1)))                                           # the ward's lane, the walk
    r.carve(kit.hall(r, 3, 13, 27, 17, spring=3, rise=2, axis="x"))                        # the casemates' passage
    r.carve(fk.pointed(r, "x", 13, 17, 2, 1, spring=3, rise=2))
    r.carve(fk.pointed(r, "x", 13, 17, 28, 1, spring=3, rise=2))
    r.carve(fk.pointed(r, "z", 13, 17, 18, 1, spring=3, rise=2))                           # passage to lane
    r.carve(fk.pointed(r, "z", 13, 17, 28, -3, spring=4, rise=2))                          # (through the rib's pier)
    for x0 in (5, 9):
        r.carve(r.box(x0, 1, 10, x0 + 2, 3, 12))                                          # two casemates
    r.carve(r.box(13, -3, 4, 27, 16, 10))                                                 # what is outside
    r.carve(r.box(14, WALK + 1, 11, 26, 16, 11) & ((n < 0.8) | (Y > WALK + 3)))            # the torn breast
    r.carve(r.box(15, 1, 11, 23, 5, 12) & (n < 0.82))                                     # the torn casemates
    r.carve(r.box(18, 5, 13, 20, WALK, 17))                                               # where the floor went
    r.door("MINX")
    r.door("MAXX")
    r.door("MAXZ")
    floor, wall, ceil = r.line(F2)
    fk.frame(r)
    kit.dado(r, F2, wall & (Z >= 12), 1, 1)
    kit.band(r, wall & (Z >= 18), WALK, F2["band"])
    kit.band(r, wall & (Z >= 11), 11, F2["band"])
    fk.ribs(r, wall & (Z >= 11), ceil & (Z >= 11), ribs, axis="x", y1=WALK + 1)
    fk.ridge(r, ceil & (Y >= 16), axis="x", at=19)
    kit.paint(r, floor & (Y == 0) & (Z >= 13) & (Z <= 17), F2["aisle"], 4.0)
    kit.paint(r, floor & (Y == 0) & (X >= 13) & (X <= 17) & (Z >= 18), F2["aisle"], 4.0)
    out = (floor | wall | ceil) & (Z <= 10) & (X >= 12) & ((Z <= 3) | (X >= 28) | (X == 12) | (Y >= 17))
    r.sub[out] = core.pick(r.w, F2["sky"], r.noise(2.0, 8))[out]
    r.sub[floor & (Z <= 10) & (X >= 13) & (Y <= -4)] = r.w.id(core.W.norm("snow_block"))
    for (x, y, z) in ((20, 13, 6), (15, 6, 6), (25, 6, 6), (20, 0, 7), (20, 14, 9), (25, 11, 8), (15, 11, 8)):
        r.glow(x, y, z, 15)
    # --- the stairs up from the ward, the walk's breast, its windows
    kit.steps(r, 11, 1, 20, "west", 7, "stone_brick", width=2)
    r.fill(3, 1, 19, 4, WALK, 20, "stone_bricks")
    kit.steps(r, 19, 1, 19, "east", 7, "stone_brick", width=2)
    r.fill(26, 1, 19, 27, WALK, 20, "stone_bricks")
    fk.parapet(r, [(x, 18) for x in range(5, 26)], WALK + 1, merlon=3)
    for x in (5, 8, 11):
        fk.lancet(r, x, WALK + 2, 12, "north", height=3, width=1, light=14)
    for x0 in (5, 9):
        fk.lancet(r, x0 + 1, 2, 10, "north", height=2, width=1, light=13)
    for x in (18, 19, 20):                                                                # the bridge of ice
        for z in (14, 15):
            r.set(x, WALK, z, "blue_ice" if (x + z) % 3 == 0 else "packed_ice")
    r.set(18, WALK, 13, "packed_ice")
    r.set(20, WALK, 16, "packed_ice")
    # --- the cold
    fk.slope(r, 19.0, 10.6, 3.0, 9.6, 5.8, seed=2, keep_out=lambda x, z: z >= 17 or x <= 12)
    fk.drift(r, 23.0, 13.2, 3.6, 1.5, y0=WALK + 1, seed=5, lean=(0.0, -1.0))
    fk.sheathe(r, wall | ceil | floor, [(19, 6, 12, 3.0, 1.4), (14, 9, 11, 2.4, 2.0), (26.5, 9, 12, 2.4, 2.0)], seed=3)
    fk.frost(r, wall | ceil, [(20, 10, 11, 10.0), (8, 10, 11, 4.0)], amount=0.62)
    fk.frost(r, wall | ceil, amount=0.25, seed=58, snow=False)
    fk.fringe(r, ((18, 14), (20, 15), (19, 14)), y=3, scale=1.1)
    for (x, z, n_) in ((17, 22, 2), (10, 23, 1), (23, 24, 2), (14, 21, 1)):
        fk.fang(r, x, z, n_, y=2, scale=1.1)
    fk.dust(r, ((14, 14), (22, 16), (16, 15), (24, 14), (16, 19), (18, 20), (13, WALK + 1, 14), (15, WALK + 1, 16),
                (16, WALK + 1, 13)))
    # --- the watch on the wall
    r.stand("dgn2_frozen_guard", 6, 13, y=WALK + 1, yaw=180.0, scale=1.1, dz=-0.1)
    r.stand("dgn2_frozen_guard", 10, 13, y=WALK + 1, yaw=180.0, scale=1.1, dz=-0.1)
    fk.on_snow(r, "dgn2_frozen_guard", 22, 15, y=WALK + 1, sink=0.2, yaw=150.0, scale=1.1)
    fk.on_snow(r, "dgn2_snowed_man", 24, 13, y=WALK + 1, yaw=80.0, scale=1.15)
    r.stand("dgn2_spear_stand", 4, 16, y=WALK + 1, yaw=0.0, scale=1.0)
    r.stand("dgn2_crates_frost", 26, 16, y=WALK + 1, yaw=220.0, scale=1.0)
    r.on_wall("dgn2_shields", 9, WALK + 2, 12, "north", scale=1.1, slide=0.5)
    r.on_wall("dgn2_banner", 15, 7, 19, "north", scale=1.6)
    r.on_wall("dgn2_shields", 12, 3, 19, "north", scale=1.2)
    r.on_wall("dgn2_shields", 18, 3, 19, "north", scale=1.2)
    # --- the casemates and their passage
    r.stand("dgn2_frozen_guard", 6, 11, yaw=180.0, scale=1.05)
    r.stand("dgn2_crates_frost", 10, 11, yaw=30.0, scale=1.0)
    r.stand("dgn2_locker", 5, 17, yaw=180.0, scale=0.9)
    r.stand("dgn2_spear_stand", 12, 17, yaw=0.0, scale=0.9, dz=0.2)
    fk.on_snow(r, "dgn2_snowed_man", 20, 13, sink=0.1, yaw=200.0, scale=1.2)
    fk.on_snow(r, "dgn2_ice_spikes", 17, 8, y=-3, sink=0.2, yaw=10.0, scale=1.3)
    fk.on_snow(r, "dgn2_ice_spikes", 23, 7, y=-3, sink=0.2, yaw=70.0, scale=1.1)
    # --- the ward's lane
    r.on_wall("dgn2_rack_arms", 7, 1, 26, "south", scale=1.1)
    r.on_wall("dgn2_rack_arms", 23, 1, 26, "south", scale=1.1)
    r.on_wall("dgn2_banner", 10, 6, 26, "south", scale=1.5)
    r.on_wall("dgn2_banner", 20, 6, 26, "south", scale=1.5)
    r.stand("dgn2_table", 8, 23, yaw=0.0, scale=1.1)
    r.stand("dgn2_bench", 8, 24, yaw=0.0, scale=1.1, dz=0.3)
    r.stand("dgn2_frozen_sit", 4, 24, yaw=90.0, scale=1.1, dx=-0.2)
    r.stand("dgn2_brazier_dead", 11, 22, yaw=0.0, scale=1.1)
    r.stand("dgn2_crates_frost", 25, 22, yaw=250.0, scale=1.2)
    r.stand("dgn2_cask", 26, 24, yaw=270.0, scale=1.2)
    r.stand("dgn2_armour_stand", 21, 25, yaw=180.0, scale=1.1)
    r.stand("dgn2_frozen_guard", 12, 20, yaw=90.0, scale=1.1, dx=0.1)
    # --- light
    for x in (7, 15, 23):
        r.pendant("dgn2_lamp_hang", x, 22, drop=6, scale=2.0, level=15, y=3)
    for (x, y, z, side) in ((4, 2, 13, "north"), (13, 2, 13, "north"), (26, 2, 17, "south"), (9, 2, 17, "south"),
                            (4, WALK + 2, 12, "north"), (13, WALK + 2, 12, "north"), (3, 3, 23, "west"),
                            (27, 3, 23, "east"), (15, 3, 25, "south")):
        r.on_wall("dgn2_lamp_wall", x, y, z, side, scale=1.1, level=15, dy=0.2)
    for (x, y, z) in ((7, WALK + 1, 16), (16, WALK + 1, 17), (26, WALK + 1, 13), (12, 1, 24), (19, 1, 23), (24, 1, 16)):
        r.lamp("dgn2_brazier_cold", x + 0.5, y, z + 0.5, 30.0 * x, 15, 1.05)
    r.loot = (25, 14, _feet(r, 25, 14, WALK + 1) - 1)
    for p in ((8, 22), (15, 23), (22, 22), (10, 25), (20, 25), (8, 15), (22, 15)):
        _pad(r, *p)
    for p in ((8, 15), (13, 14), (23, 16)):
        r.pad(p[0], p[1], _feet(r, p[0], p[1], WALK + 1) - 1)
    r.pad(19, 7, _feet(r, 19, 7, -3) - 1)
    r.views = [((15.5, 2.7, 27.0), (15.5, 8.0, 12.0)), ((4.5, WALK + 2.7, 15.0), (24.0, WALK + 1.0, 12.0)),
               ((15.5, WALK + 2.7, 16.5), (24.0, 4.0, 6.0)), ((25.5, 2.7, 24.5), (8.0, 9.0, 15.0)),
               ((3.5, 2.6, 15.5), (24.0, 2.0, 14.0))]
    return r.finish()


def _ring(r, x, y, z, upright, block="iron_block"):
    """One link of an anchor chain, three long (along x): a ring lying flat or standing on edge."""
    for i in (-1, 0, 1):
        for j in (-1, 0, 1):
            if i == 0 and j == 0:
                continue
            px, py, pz = (x + i, y + j, z) if upright else (x + i, y, z + j)
            if r.inside(px, py, pz) and (r.is_air(px, py, pz) or py <= 0):
                r.set(px, py, pz, block)


@room
def f2_chain_gallery():
    """Chain Gallery: the tall gallery one of the island's anchor chains ran through, from its port over the
    west door, across three stone saddles, out by the east wall. When it was cut it went slack: it hangs from the
    port, lies over the first saddle and across the floor, sheathed in ice, and the hole it left by is a breach."""
    r = fk.new("f2_chain_gallery", 31, 20, depth=2, cls="MEDIUM", title="Chain Gallery")
    S, c = r.S, r.c
    X, Y, Z = r.X, r.Y, r.Z
    ribs = (9, 15, 21)
    # --- air
    r.carve(kit.hall(r, 4, 6, 26, 24, spring=7, rise=8, axis="x", pointed=True, ribs=ribs))
    r.carve(fk.pointed(r, "z", 13, 17, 2, 5, spring=4, rise=2))                            # (through the rib's pier)
    r.carve(fk.pointed(r, "z", 13, 17, 28, -5, spring=4, rise=2))
    r.carve(fk.pointed(r, "x", 13, 17, 2, 2, spring=3, rise=2))
    r.carve(r.box(2, 7, 14, 3, 9, 16))                                                    # the chain's port
    r.door("MINZ")
    r.door("MAXZ")
    r.door("MINX")
    floor, wall, ceil = r.line(F2)
    fk.frame(r)
    kit.dado(r, F2, wall, 1, 1)
    kit.band(r, wall, 7, F2["band"])
    fk.ribs(r, wall, ceil, ribs, axis="x", y1=5)
    fk.ridge(r, ceil & (Y >= 14), axis="x", at=15)
    kit.paint(r, floor & (Y == 0) & (X >= 13) & (X <= 17), F2["aisle"], 4.0)
    kit.paint(r, (wall | ceil | floor) & (X <= 3) & (Y >= 6) & (Y <= 10) & (np.abs(Z - 15) <= 2), F2["trim"])
    for x in (7, 11, 19, 23):
        fk.lancet(r, x, 4, 6, "north", height=5, width=1, light=15)
        fk.lancet(r, x, 4, 24, "south", height=5, width=1, light=15)
    # --- the saddles the chain ran on
    for x0 in (7, 14, 21):
        for x in (x0, x0 + 1):
            for z in range(13, 18):
                cheek = z in (13, 17)
                for y in range(1, 6 if cheek else 4):
                    r.set(x, y, z, "polished_deepslate" if y == 1 else
                          (F2["cap"] if (cheek and y == 5) else "stone_bricks"))
    # --- the chain: out of the port, over the first saddle, down, across the floor
    links = ((3, 8, 15), (5, 7, 15), (7, 6, 15), (9, 5, 15), (11, 3, 16), (13, 1, 18), (15, 1, 19), (17, 1, 19),
             (19, 1, 18), (21, 1, 19))
    for i, (x, y, z) in enumerate(links):
        _ring(r, x, y, z, upright=(i % 2 == 0))
    r.set(10, 4, 15, "iron_block")
    r.set(10, 4, 16, "iron_block")
    for (x, y, z) in ((5, 6, 15), (6, 4, 15), (9, 4, 15), (9, 3, 15), (11, 1, 16), (12, 1, 17), (14, 1, 17), (16, 1, 20),
                      (18, 1, 17), (20, 1, 18), (22, 1, 20), (12, 2, 16)):
        if r.is_air(x, y, z):
            r.set(x, y, z, "blue_ice" if (x + y) % 3 == 0 else "packed_ice")
    for (x, top, z) in ((4.5, 7.0, 15.5), (6.5, 7.0, 14.5), (5.5, 7.0, 16.5), (9.5, 5.0, 16.5), (10.5, 5.0, 14.5)):
        r.hang("dgn2_icicles", x, top, z, yaw=90.0, scale=1.1)
    # --- the cold: the hole it left by
    fk.breach(r, 26.6, 7.0, 15.0, rad=(3.0, 3.4, 3.8), out=(1, 0.15, 0), light=15, seed=1, deep=2.6)
    fk.breach(r, 25.8, 12.0, 11.0, rad=(1.8, 1.8, 2.0), out=(1, 0.6, -0.2), light=14, seed=2, deep=1.8)
    fk.sheathe(r, wall | ceil, [(26, 5, 20, 3.0, 2.0), (3.5, 8, 15, 2.6, 1.4), (26, 11, 15, 3.0, 1.6)], seed=3)
    fk.frost(r, wall | ceil, [(26, 8, 15, 10.0), (3, 8, 15, 5.0)], amount=0.62)
    fk.frost(r, ceil & (Y > 11), amount=0.4, seed=57, snow=False)
    fk.drift(r, 25.0, 15.0, 7.2, 4.4, seed=2, lean=(1.0, 0.0), power=1.1)
    fk.pool(r, 14.5, 18.5, 5.5, 2.6, blue=0.4)
    fk.pool(r, 9.0, 16.0, 2.6, 2.2, seed=72)
    fk.dust(r, ((16, 13), (17, 11), (18, 22), (15, 9), (12, 12), (19, 21)))
    for (x, z, n_) in ((23, 12, 2), (22, 18, 2), (19, 15, 1), (24, 20, 1), (11, 10, 1), (8, 20, 1)):
        fk.fang(r, x, z, n_, y=6, scale=1.15)
    fk.fringe(r, ((24, 13), (24, 17), (25, 15)), y=9, scale=1.2)
    # --- the anchor crew and their gear
    fk.on_snow(r, "dgn2_anchor_ring", 22, 15, y=4, sink=0.2, yaw=90.0, scale=1.3)
    r.stand("dgn2_anchor_ring", 23, 20, yaw=40.0, scale=1.2) if r.is_air(23, 1, 20) else \
        fk.on_snow(r, "dgn2_anchor_ring", 23, 20, sink=0.3, yaw=40.0, scale=1.2)
    r.stand("dgn2_frozen_push", 21, 21, yaw=200.0, scale=1.1) if r.is_air(21, 1, 21) else \
        fk.on_snow(r, "dgn2_frozen_push", 21, 21, sink=0.3, yaw=200.0, scale=1.1)
    r.stand("dgn2_frozen_push", 12, 20, yaw=160.0, scale=1.1)
    r.stand("dgn2_frozen_guard", 5, 11, yaw=90.0, scale=1.12, dx=-0.1)
    r.stand("dgn2_frozen_guard", 5, 19, yaw=90.0, scale=1.12, dx=-0.1)
    fk.on_snow(r, "dgn2_snowed_man", 20, 12, yaw=130.0, scale=1.25)
    fk.on_snow(r, "dgn2_snowed_man", 23, 17, yaw=250.0, scale=1.15)
    r.stand("dgn2_winch", 7, 21, yaw=0.0, scale=1.3)
    r.stand("dgn2_winch", 7, 9, yaw=180.0, scale=1.3)
    r.stand("dgn2_crates_frost", 5, 22, yaw=60.0, scale=1.2)
    r.stand("dgn2_crates_frost", 11, 7, yaw=200.0, scale=1.1)
    r.stand("dgn2_spear_stand", 19, 8, yaw=30.0, scale=1.0)
    r.stand("dgn2_bench", 10, 23, yaw=0.0, scale=1.0)
    r.stand("dgn2_brazier_dead", 19, 23, yaw=0.0, scale=1.1)
    r.stand("dgn2_ice_spikes", 10, 18, yaw=20.0, scale=1.0)
    r.stand("dgn2_ice_spikes", 16, 21, yaw=80.0, scale=0.9)
    for x in (12, 18):
        r.on_wall("dgn2_banner", x, 9, 7, "north", scale=1.7)
        r.on_wall("dgn2_banner", x, 9, 23, "south", scale=1.7)
    r.on_wall("dgn2_shields", 4, 3, 10, "west", scale=1.3)
    r.on_wall("dgn2_shields", 4, 3, 20, "west", scale=1.3)
    # --- light
    for x in (7, 12, 18):
        r.pendant("dgn2_lamp_hang", x, 11, drop=5, scale=2.0, level=15, y=3)
        r.pendant("dgn2_lamp_hang", x, 19, drop=5, scale=2.0, level=15, y=3)
    for x in ribs:
        r.on_wall("dgn2_lamp_wall", x, 3, 7, "north", scale=1.15, level=15, dy=0.2)
        r.on_wall("dgn2_lamp_wall", x, 3, 23, "south", scale=1.15, level=15, dy=0.2)
    for (x, z) in ((5, 8), (5, 21), (12, 14), (18, 9), (17, 23)):
        r.lamp("dgn2_brazier_cold", x + 0.5, 1, z + 0.5, 30.0 * x, 15, 1.1)
    r.loot = (24, 12, _feet(r, 24, 12, 1) - 1)
    for p in ((8, 11), (8, 19), (15, 9), (15, 22), (11, 13), (19, 11), (12, 22), (18, 21), (11, 9)):
        _pad(r, *p)
    for p in ((23, 11), (20, 19)):
        _pad(r, *p)
    r.views = [((15.5, 2.7, 3.0), (17.0, 4.0, 24.0)), ((2.6, 2.7, 15.5), (26.0, 6.0, 15.0)),
               ((23.5, 5.5, 22.0), (8.0, 5.0, 13.0)), ((10.5, 2.7, 22.5), (20.0, 5.0, 12.0))]
    return r.finish()


# ---------------------------------------------------------------------------------------------------- WARDEN
@room
def f2_marshals_hall():
    """The Marshal's Hall: the keep's hall of command. A nave under the highest vault of the inner keep, the
    officers' stalls in the west aisle, arms in the east; in the middle the map table, and off it, up two steps
    under the great west window, the Marshal's tribune and his seat. He held his last council here and has not
    closed it: the officers sit frozen at the table, and he still commands."""
    r = fk.new("f2_marshals_hall", 41, 24, depth=2, cls="WARDEN", title="The Marshal's Hall")
    S, c = r.S, r.c
    X, Y, Z = r.X, r.Y, r.Z
    ribs = (5, 11, 17, 23, 29, 35)
    bays = (6, 12, 18, 24, 30)
    # --- air
    r.carve(kit.hall(r, 12, 3, 28, 37, spring=10, rise=9, axis="z", pointed=True, ribs=ribs))
    for (x1, x2) in ((5, 10), (30, 35)):
        r.carve(kit.hall(r, x1, 5, x2, 35, spring=5, rise=3, axis="z", pointed=True))
    for z0 in bays:
        r.carve(fk.pointed(r, "x", z0, z0 + 4, 11, 1, spring=5, rise=3))
        r.carve(fk.pointed(r, "x", z0, z0 + 4, 29, 1, spring=5, rise=3))
    r.air &= ~r.box(4, 1, 17, 11, 2, 23)                                                  # the tribune, two up
    r.carve(kit.hall(r, 4, 17, 10, 23, spring=9, rise=4, axis="x", pointed=True, y0=3))
    r.carve(fk.pointed(r, "x", 18, 22, 11, 1, spring=8, rise=4, y0=3))
    r.carve(fk.pointed(r, "x", 18, 22, 38, -3, spring=4, rise=2))
    r.door("MINZ", deep=3)
    r.door("MAXZ", deep=3)
    r.door("MAXX")
    floor, wall, ceil = r.line(F2)
    fk.frame(r)
    kit.dado(r, F2, wall, 1, 1)
    nave = (X >= 11) & (X <= 29)
    kit.band(r, wall & nave, 10, F2["band"])
    kit.band(r, wall & ~nave, 5, F2["band"])
    fk.ribs(r, wall & nave, ceil & nave, ribs, y1=6)
    fk.ridge(r, ceil & (Y >= 17))
    kit.paint(r, floor & (Y == 0) & (np.abs(X - c) <= 2), F2["aisle"], 4.0)
    kit.paint(r, floor & (Y == 0) & (np.abs(Z - c) <= 2) & (X >= 12), F2["aisle"], 4.0)
    trib = floor & (Y == 2) & (X <= 11)
    kit.paint(r, trib, F2["aisle"], 4.0)
    kit.paint(r, trib & ((Z == 17) | (Z == 23) | (X == 4)), F2["band"])
    for z in range(18, 23):                                                               # the two steps up
        r.set(12, 1, z, stair("polished_diorite", "west"))
        r.set(11, 1, z, "stone_bricks")
        r.set(11, 2, z, stair("polished_diorite", "west"))
    kit.paint(r, (wall | ceil) & (X == 11) & (Z >= 17) & (Z <= 23) & (Y >= 3), F2["rib"])   # the tribune's arch
    fk.lancet(r, 4, 5, 20, "west", height=8, width=3, light=15)
    for z in (18, 22):
        fk.lancet(r, 4, 5, z, "west", height=6, width=1, light=15)
    for z0 in (bays[0], bays[1], bays[3], bays[4]):
        fk.lancet(r, 5, 3, z0 + 2, "west", height=3, width=1, light=13)
    for x in (16, 20, 24):
        fk.lancet(r, x, 9, 3, "north", height=7 if x == 20 else 5, width=1, light=15)
        fk.lancet(r, x, 9, 37, "south", height=7 if x == 20 else 5, width=1, light=15)
    # --- the cold: the south-east haunch gone, the drift under it; ice on the tribune's steps
    fk.breach(r, 28.6, 13.0, 31.0, rad=(2.6, 2.8, 3.2), out=(1, 0.6, 0.1), light=15, seed=1, deep=2.4)
    fk.sheathe(r, wall | ceil, [(28, 8, 32, 3.0, 2.6), (4, 6, 20, 3.0, 2.4), (20, 16, 4, 3.0, 1.6)], seed=3)
    fk.frost(r, wall | ceil, [(28, 13, 31, 9.0), (5, 9, 20, 7.0), (20, 12, 3, 6.0), (20, 12, 37, 5.0)], amount=0.62)
    fk.frost(r, ceil & (Y > 14), amount=0.4, seed=57, snow=False)
    fk.drift(r, 27.0, 31.5, 6.0, 3.6, seed=2, lean=(1.0, 0.2),
             keep_out=lambda x, z: abs(x - c) <= 2 and z >= 33)
    fk.pool(r, 14.5, 20.0, 2.4, 3.4, blue=0.45)
    fk.pool(r, 20.0, 27.0, 2.6, 2.0, seed=72)
    fk.dust(r, ((22, 30), (21, 33), (24, 26), (18, 31), (7, 3, 19), (9, 3, 22), (14, 9), (26, 14)))
    for (x, z, n_) in ((26, 29, 3), (24, 33, 2), (22, 28, 2), (16, 9, 1), (25, 8, 1), (15, 31, 1)):
        fk.fang(r, x, z, n_, y=2, scale=1.25 if n_ == 3 else 1.1)
    fk.fringe(r, ((11, 19), (11, 21)), y=4, scale=1.2, along="z")
    # --- the council: the map table, the officers, the Marshal's seat
    r.prop("dgn2_map_table", 20.5, 1, 19.0, 90.0, 1.35)
    r.prop("dgn2_map_table", 20.5, 1, 21.9, 270.0, 1.35)
    for cz in (18, 19, 20, 21, 22):
        r.block_prop(20, 1, cz)
    for i, z in enumerate((18.3, 20.5, 22.7)):
        r.prop("dgn2_frozen_officer", 19.0, 1, z, 270.0, 1.15)
        if i != 1:
            r.prop("dgn2_frozen_officer", 22.0, 1, z, 90.0, 1.15)
    r.prop("dgn2_chair", 22.0, 1, 20.5, 80.0, 1.15)                                         # one never came
    r.prop("dgn2_chair", 20.5, 1, 16.6, 0.0, 1.15)
    r.prop("dgn2_frozen_officer", 20.5, 1, 24.4, 180.0, 1.15)
    r.prop("dgn2_chair", 6.2, 3, 20.5, 270.0, 1.7)                                          # the Marshal's
    r.prop("dgn2_standard", 5.4, 3, 18.3, 250.0, 1.5)
    r.prop("dgn2_standard", 5.4, 3, 22.7, 290.0, 1.5)
    r.lamp("dgn2_brazier_cold", 9.5, 3, 17.6, 0.0, 15, 1.2)
    r.lamp("dgn2_brazier_cold", 9.5, 3, 23.4, 0.0, 15, 1.2)
    r.on_wall("dgn2_shields", 7, 6, 17, "north", scale=1.5)
    r.on_wall("dgn2_shields", 7, 6, 23, "south", scale=1.5)
    r.mark("warden", 9, 3, 20, 270.0)
    # --- the stalls (west), the arms (east)
    for z0 in (bays[0], bays[1], bays[3], bays[4]):
        r.stand("dgn2_chair", 5, z0 + 1, yaw=270.0, scale=1.05, dx=0.1)
        r.stand("dgn2_chair", 5, z0 + 3, yaw=270.0, scale=1.05, dx=0.1)
        r.on_wall("dgn2_banner", 5, 4, z0, "west", scale=1.2)
        r.on_wall("dgn2_banner", 5, 4, z0 + 4, "west", scale=1.2)
        r.on_wall("dgn2_rack_arms", 35, 1, z0 + 2, "east", scale=1.15)
        r.on_wall("dgn2_shields", 35, 4, z0 + 2, "east", scale=1.1, dy=0.3)
    r.prop("dgn2_frozen_officer", 5.6, 1, 13.5, 270.0, 1.05)
    r.prop("dgn2_frozen_officer", 5.6, 1, 31.5, 270.0, 1.05)
    r.stand("dgn2_table", 8, 9, yaw=90.0, scale=1.0)
    r.stand("dgn2_table", 8, 31, yaw=90.0, scale=1.0)
    r.stand("dgn2_locker", 9, 5, yaw=0.0, scale=0.9)
    r.stand("dgn2_locker", 9, 35, yaw=180.0, scale=0.9)
    for (x, z, yaw) in ((33, 7, 270.0), (33, 14, 270.0), (33, 24, 270.0), (31, 5, 0.0)):
        r.stand("dgn2_armour_stand", x, z, yaw=yaw, scale=1.15)
    r.stand("dgn2_spear_stand", 31, 15, yaw=10.0, scale=1.1)
    r.stand("dgn2_spear_stand", 31, 25, yaw=50.0, scale=1.1)
    r.stand("dgn2_crates_frost", 34, 35, yaw=220.0, scale=1.2)
    r.stand("dgn2_frozen_guard", 13, 16, yaw=270.0, scale=1.18, dx=0.2)                    # the tribune's guard
    r.stand("dgn2_frozen_guard", 13, 24, yaw=270.0, scale=1.18, dx=0.2)
    r.stand("dgn2_frozen_guard", 31, 17, yaw=90.0, scale=1.12)
    fk.on_snow(r, "dgn2_snowed_man", 25, 29, yaw=250.0, scale=1.3)
    fk.on_snow(r, "dgn2_frozen_guard", 26, 33, sink=0.4, yaw=300.0, scale=1.12)
    for z in (11, 29):
        r.on_wall("dgn2_banner", 13, 9, z, "west", scale=2.0)
        r.on_wall("dgn2_banner", 27, 9, z, "east", scale=2.0)
    r.on_wall("dgn2_banner", 13, 11, 17, "west", scale=1.6)
    r.on_wall("dgn2_banner", 13, 11, 23, "west", scale=1.6)
    # --- light
    r.pendant("dgn2_lamp_hang", c, 14, drop=9, scale=2.6, level=15, y=3)
    r.pendant("dgn2_lamp_hang", c, 26, drop=9, scale=2.6, level=15, y=3)
    for z in (8, 32):
        r.pendant("dgn2_lamp_hang", c, z, drop=10, scale=2.2, level=15, y=3)
    r.pendant("dgn2_lamp_hang", 7, 20, drop=3, scale=2.0, level=15, y=4)
    for z in ribs:
        r.on_wall("dgn2_lamp_wall", 13, 3, z, "west", scale=1.2, level=15, dy=0.2)
        r.on_wall("dgn2_lamp_wall", 27, 3, z, "east", scale=1.2, level=15, dy=0.2)
    for (x, z, side) in ((7, 5, "north"), (7, 35, "south"), (33, 5, "north"), (33, 35, "south"), (35, 16, "east"),
                         (35, 24, "east"), (5, 15, "west"), (5, 25, "west")):
        r.on_wall("dgn2_lamp_wall", x, 2, z, side, scale=1.05, level=15, dy=0.3)
    for (x, z) in ((15, 6), (25, 6), (15, 34), (24, 15), (16, 26), (25, 23)):
        r.lamp("dgn2_brazier_cold", x + 0.5, 1, z + 0.5, 30.0 * x, 15, 1.15)
    r.loot = (5, 20, 2)
    for p in ((20, 8), (20, 32), (16, 12), (24, 12), (16, 28), (15, 20), (25, 20), (20, 14), (20, 27), (7, 8),
              (7, 32), (33, 10), (32, 20)):
        r.pad(*p)
    _pad(r, 24, 29)
    r.views = [((20.5, 2.7, 4.0), (19.0, 5.0, 30.0)), ((36.5, 2.7, 20.5), (8.0, 5.0, 20.0)),
               ((24.5, 2.7, 26.0), (10.0, 6.0, 17.0)), ((8.5, 4.7, 20.5), (26.0, 2.0, 21.0))]
    return r.finish()
