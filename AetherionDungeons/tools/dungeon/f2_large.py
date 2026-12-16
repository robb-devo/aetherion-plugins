"""Floor 2, Frostbound: the large rooms (see floor2.py for the floor's story, look and the room list PLAN).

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


# ---------------------------------------------------------------------------------------------------- LARGE
@room
def f2_muster_hall():
    """The Muster Hall: where the garrison formed up. A nave under a tall pointed vault, low aisles behind five
    arches a side and over them the galleries, reached by stairs at the south end; at the north end the dais and
    the keep's colours. They formed up at the alarm and were never dismissed: ranks of frozen men across the
    floor, facing the colours, their captain before them. The crown of the vault is broken open in three places
    and the snow has come down on the ranks."""
    r = fk.new("f2_muster_hall", 41, 25, depth=2, cls="LARGE", title="The Muster Hall")
    S, c = r.S, r.c
    X, Y, Z = r.X, r.Y, r.Z
    ribs = (9, 16, 24, 31)
    bays = (4, 10, 18, 26, 32)
    GAL = 8                                                                               # feet on the galleries
    # --- air
    r.carve(kit.hall(r, 11, 3, 29, 37, spring=12, rise=9, axis="z", pointed=True, ribs=ribs))
    for (x1, x2) in ((4, 8), (32, 36)):
        r.carve(r.box(x1, 1, 4, x2, 5, 36))                                               # the aisle
        r.carve(kit.hall(r, x1, 4, x2, 36, spring=11, rise=3, axis="z", pointed=True, y0=GAL))   # the gallery
        r.carve(r.box(x1, 1, 30, x1 + 2, 10, 37) if x1 == 4 else r.box(x2 - 2, 1, 30, x2, 10, 37))  # stair well
    for z0 in bays:
        r.carve(fk.pointed(r, "x", z0, z0 + 4, 9, 2, spring=4, rise=2))
        r.carve(fk.pointed(r, "x", z0, z0 + 4, 30, 2, spring=4, rise=2))
        r.carve(fk.pointed(r, "x", z0, z0 + 4, 9, 2, spring=11, rise=2, y0=GAL + 1))
        r.carve(fk.pointed(r, "x", z0, z0 + 4, 30, 2, spring=11, rise=2, y0=GAL + 1))
    r.air &= ~r.box(13, 1, 3, 27, 1, 7)                                                   # the dais, one up
    r.carve(fk.pointed(r, "x", c - 2, c + 2, 2, 2, spring=4, rise=2))
    r.carve(fk.pointed(r, "x", c - 2, c + 2, S - 3, -2, spring=4, rise=2))
    r.carve(fk.pointed(r, "z", c - 2, c + 2, S - 3, -1, spring=4, rise=2))
    r.door("MAXZ")
    r.door("MINX")
    r.door("MAXX")
    floor, wall, ceil = r.line(F2)
    fk.frame(r)
    kit.dado(r, F2, wall, 1, 1)
    nave = (X >= 10) & (X <= 30)
    kit.band(r, wall & nave, 12, F2["band"])
    kit.paint(r, (wall | floor) & ((X == 9) | (X == 31)) & (Y == GAL - 1), F2["band"])    # the galleries' edge
    fk.ribs(r, wall & nave, ceil & nave, ribs, y1=6)
    fk.ridge(r, ceil & (Y >= 19))
    kit.paint(r, floor & (Y == 0) & (np.abs(X - c) <= 2) & (Z >= 8), F2["aisle"], 4.0)
    kit.paint(r, floor & (Y == 1) & (X >= 13) & (X <= 27) & (Z <= 7), F2["aisle"], 4.0)
    kit.paint(r, floor & (Y == 1) & (Z == 7) & (X >= 13) & (X <= 27), F2["band"])
    for x in range(13, 28):
        r.set(x, 1, 8, stair("polished_diorite", "north"))
    kit.steps(r, 4, 1, 36, "north", 7, "stone_brick", width=3)
    kit.steps(r, 34, 1, 36, "north", 7, "stone_brick", width=3)
    for x in (16, 20, 24):
        fk.lancet(r, x, 6, 3, "north", height=9 if x == 20 else 7, width=3 if x == 20 else 1, light=15)
    for x in (15, 20, 25):
        fk.lancet(r, x, 8, 37, "south", height=6, width=1, light=15)
    for z0 in (bays[0], bays[1], bays[3]):
        fk.lancet(r, 4, 2, z0 + 2, "west", height=3, width=1, light=13)
        fk.lancet(r, 36, 2, z0 + 2, "east", height=3, width=1, light=13)
    # --- the cold: the crown broken open in three places, the snow on the ranks
    for i, (z, dx) in enumerate(((12.5, -0.6), (20.5, 0.8), (29.0, -0.4))):
        fk.breach(r, c + dx, 19.6, z, rad=(2.6, 2.4, 2.8), out=(0, 1, 0), light=15, seed=i + 1, deep=2.2)
    keep = lambda x, z: (abs(z - c) <= 2 and (x <= 12 or x >= 28)) or z >= 36 or z <= 8      # noqa: E731
    fk.drift(r, c - 0.5, 12.5, 4.6, 2.4, seed=3, keep_out=keep)
    fk.drift(r, c + 1.0, 20.5, 5.2, 3.2, seed=4, keep_out=keep)
    fk.drift(r, c - 0.4, 29.0, 4.4, 2.2, seed=5, keep_out=keep)
    fk.frost(r, wall | ceil, [(c, 18, 12, 6.0), (c, 18, 20, 7.0), (c, 18, 29, 6.0), (c, 10, 3, 6.0)], amount=0.66)
    fk.frost(r, wall | ceil, amount=0.25, seed=58, snow=False)
    fk.sheathe(r, wall | ceil, [(10, 12, 20, 2.6, 2.4), (30, 11, 13, 2.4, 2.4), (20, 10, 3, 2.4, 1.6)], seed=3)
    for (x, z, n_) in ((17, 15, 2), (23, 17, 3), (18, 24, 2), (23, 27, 2), (17, 31, 1), (24, 11, 1)):
        fk.fang(r, x, z, n_, y=6, scale=1.25 if n_ == 3 else 1.1)
    fk.fringe(r, ((9, 12), (9, 28), (31, 12), (31, 28)), y=GAL + 3, scale=1.1, along="z")
    fk.dust(r, ((14, 10), (26, 11), (13, 33), (27, 33), (6, GAL, 15), (34, GAL, 22), (6, GAL, 8), (34, GAL, 9)))
    # --- the ranks, facing the colours; the captain before them
    for z in (14, 18, 22, 26, 30):
        for x in (13, 16, 24, 27):
            h = core.hash01(x, 3, z, r.seed)
            if not r.is_air(x, 1, z) and fk.top(r, x, z) > 2.6:
                fk.on_snow(r, "dgn2_snowed_man", x, z, sink=0.1, yaw=180.0 + h * 40.0, scale=1.2)
            else:
                fk.on_snow(r, "dgn2_frozen_guard", x, z, sink=0.15, yaw=180.0 + (h - 0.5) * 10.0, scale=1.1)
    fk.on_snow(r, "dgn2_frozen_guard", c, 10, sink=0.15, yaw=0.0, scale=1.3)
    r.stand("dgn2_frozen_horn", 17, 10, yaw=0.0, scale=1.12)
    r.stand("dgn2_frozen_guard", 23, 10, yaw=0.0, scale=1.12)
    # --- the dais and the colours
    for (x, sc) in ((c, 1.7), (15, 1.4), (25, 1.4)):
        r.stand("dgn2_standard", x, 5, y=2, yaw=180.0 + (x - c) * 4.0, scale=sc)
    r.on_wall("dgn2_banner", 14, 6, 3, "north", scale=2.0)
    r.on_wall("dgn2_banner", 26, 6, 3, "north", scale=2.0)
    r.on_wall("dgn2_shields", 18, 4, 3, "north", scale=1.4, slide=-0.5)
    r.on_wall("dgn2_shields", 22, 4, 3, "north", scale=1.4, slide=0.5)
    r.stand("dgn2_frozen_guard", 13, 4, y=2, yaw=0.0, scale=1.15)
    r.stand("dgn2_frozen_guard", 27, 4, y=2, yaw=0.0, scale=1.15)
    # --- the aisles: arms, the men who never made it to the ranks
    for z0 in (bays[0], bays[1], bays[3]):
        r.on_wall("dgn2_rack_arms", 4, 1, z0 + 1, "west", scale=1.1, slide=0.5)
        r.on_wall("dgn2_rack_arms", 36, 1, z0 + 1, "east", scale=1.1, slide=0.5)
    r.stand("dgn2_frozen_push", 5, 17, yaw=90.0, scale=1.1, dx=-0.2)
    r.stand("dgn2_frozen_sit", 35, 13, yaw=270.0, scale=1.1, dx=0.2)
    r.stand("dgn2_locker", 7, 4, yaw=0.0, scale=0.9)
    r.stand("dgn2_locker", 33, 4, yaw=0.0, scale=0.9)
    r.stand("dgn2_spear_stand", 7, 25, yaw=20.0, scale=1.0)
    r.stand("dgn2_spear_stand", 33, 25, yaw=60.0, scale=1.0)
    r.stand("dgn2_crates_frost", 34, 28, yaw=210.0, scale=1.1)
    r.stand("dgn2_armour_stand", 5, 28, yaw=90.0, scale=1.05)
    # --- the galleries: the watch over the floor
    for (x, z, yaw) in ((8, 12, 90.0), (8, 22, 90.0), (32, 14, 270.0), (32, 26, 270.0)):
        r.stand("dgn2_frozen_guard", x, z, y=GAL, yaw=yaw, scale=1.05, dx=-0.15 if x == 8 else 0.15)
    for z0 in (bays[0], bays[2]):
        r.on_wall("dgn2_shields", 4, GAL + 1, z0 + 2, "west", scale=1.2)
        r.on_wall("dgn2_shields", 36, GAL + 1, z0 + 2, "east", scale=1.2)
    r.stand("dgn2_crates_frost", 5, 5, y=GAL, yaw=30.0, scale=1.0)
    r.stand("dgn2_crates_frost", 35, 5, y=GAL, yaw=250.0, scale=1.0)
    for z in (9, 31):
        r.on_wall("dgn2_banner", 12, 10, z, "west", scale=1.8)
        r.on_wall("dgn2_banner", 28, 10, z, "east", scale=1.8)
    # --- light
    for z in (6, 16, 24, 33):
        r.pendant("dgn2_lamp_hang", c, z, drop=13, scale=2.4, level=15, y=3)
    for z in ribs:
        r.on_wall("dgn2_lamp_wall", 12, 3, z, "west", scale=1.2, level=15, dy=0.2)
        r.on_wall("dgn2_lamp_wall", 28, 3, z, "east", scale=1.2, level=15, dy=0.2)
    for (x, z, side) in ((4, 14, "west"), (4, 24, "west"), (36, 14, "west"), (36, 24, "west")):
        side = "west" if x == 4 else "east"
        r.on_wall("dgn2_lamp_wall", x, 2, z, side, scale=1.05, level=15, dy=0.3)
        r.on_wall("dgn2_lamp_wall", x, GAL + 1, z + 2, side, scale=1.05, level=15, dy=0.2)
    for (x, z) in ((12, 12), (28, 12), (12, 28), (28, 28), (15, 34), (25, 34)):
        r.lamp("dgn2_brazier_cold", x + 0.5, _feet(r, x, z), z + 0.5, 30.0 * x, 15, 1.15)
    for (x, y, z, side) in ((5, 2, 36, "south"), (35, 2, 36, "south"), (4, GAL + 1, 33, "west"),
                            (36, GAL + 1, 33, "east")):
        r.on_wall("dgn2_lamp_wall", x, y, z, side, scale=1.0, level=15, dy=0.3)
    for (x, z) in ((14, 6), (26, 6)):
        r.lamp("dgn2_brazier_cold", x + 0.5, 2, z + 0.5, 0.0, 15, 1.2)
    r.loot = (6, 6, GAL - 1)
    for p in ((15, 12), (25, 12), (15, 20), (25, 20), (15, 28), (25, 28), (20, 16), (20, 24), (20, 33), (6, 10),
              (34, 10), (6, 24), (34, 24)):
        _pad(r, *p)
    r.pad(6, 16, GAL - 1)
    r.pad(34, 18, GAL - 1)
    r.views = [((20.5, 2.7, 36.5), (20.0, 5.0, 5.0)), ((17.5, 3.7, 7.2), (22.0, 3.0, 30.0)),
               ((8.6, GAL + 1.9, 20.5), (28.0, 2.0, 16.0)), ((34.5, 2.7, 8.5), (14.0, 5.0, 28.0))]
    return r.finish()
