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


@room
def f2_frozen_falls():
    """The Frozen Falls: the keep's water stair. Out of the rock of the north wall the cistern's water came down
    into the first basin and stepped down from there, over two weirs, into the second and the third; the walks
    of the sluice-keepers run down both sides. Every fall froze as it fell. The north wall is one fall of ice, the
    weirs are hung with it, the spillways are ramps of ice from basin to basin, and the keepers are still at
    their wheels."""
    r = fk.new("f2_frozen_falls", 41, 22, depth=10, cls="LARGE", title="The Frozen Falls")
    S, c = r.S, r.c
    X, Y, Z = r.X, r.Y, r.Z
    ribs = (9, 15, 26, 32)
    A, B, C = -2, -5, -8                                                                  # the basins' floor rows
    # --- air: the hall, three basins stepping down, the ways in
    r.carve(kit.hall(r, 3, 3, 37, 37, spring=10, rise=9, axis="z", pointed=True, ribs=ribs))
    r.carve(r.box(8, A + 1, 3, 32, 0, 14))
    r.carve(r.box(8, B + 1, 16, 32, 0, 25))
    r.carve(r.box(8, C + 1, 27, 32, 0, 35))
    r.carve(r.box(18, A + 1, 15, 22, 0, 15))                                              # spillways
    r.carve(r.box(12, B + 1, 26, 16, 0, 26))
    r.carve(fk.pointed(r, "x", c - 2, c + 2, 2, 1, spring=4, rise=2))
    r.carve(fk.pointed(r, "x", c - 2, c + 2, 38, 1, spring=4, rise=2))
    r.carve(fk.pointed(r, "z", c - 2, c + 2, 38, 1, spring=4, rise=2))
    r.carve(fk.pointed(r, "z", 17, 23, 2, 1, spring=11, rise=4, y0=8))                     # the culvert the water left by
    r.door("MINX")
    r.door("MAXX")
    r.door("MAXZ")
    floor, wall, ceil = r.line(F2)
    fk.frame(r)
    fk.rock(r, (wall | floor | ceil) & (Z <= 3) & (Y <= 9), ice=0.25)                     # the keep's rock
    fk.rock(r, (wall | floor) & (Y < 0) & (X >= 7) & (X <= 33) & ((X == 7) | (X == 33)), ice=0.1)
    kit.dado(r, F2, wall & (Y >= 1) & (Z > 3), 1, 1)
    kit.band(r, wall & (Y >= 1), 10, F2["band"])
    fk.ribs(r, wall & (Y >= 1), ceil, ribs, y1=5)
    fk.ridge(r, ceil & (Y >= 17))
    walk = floor & (Y == 0) & ((X <= 7) | (X >= 33) | (Z >= 36))
    kit.paint(r, walk & ((X == 5) | (X == 35) | (Z == 37)), F2["aisle"], 4.0)
    for z in (15, 26):                                                                    # the weirs' copings
        for x in range(8, 33):
            if not r.is_air(x, 0, z):
                r.set(x, 0, z, F2["trim"])
    # the basins' floors: ice, blue at the heart
    for (cz, z1, z2, y) in ((8.5, 3, 14, A), (20.5, 16, 25, B), (31.0, 27, 35, C)):
        m = floor & (Y == y) & (Z >= z1) & (Z <= z2) & (X >= 8) & (X <= 32)
        r.sub[m] = core.pick(r.w, [("packed_ice", 5), ("blue_ice", 1.6), ("snow_block", 0.5)], r.noise(2.2, 70 + y))[m]
    # --- the ways down: stairs from the walks, ramps of ice over the spillways
    kit.steps(r, 9, A + 1, 6, "west", 2, "stone_brick", width=2)
    kit.steps(r, 31, A + 1, 7, "east", 2, "stone_brick", width=2)
    kit.steps(r, 12, B + 1, 20, "west", 5, "stone_brick", width=2)
    kit.steps(r, 28, B + 1, 21, "east", 5, "stone_brick", width=2)
    kit.steps(r, 25, C + 1, 33, "east", 8, "stone_brick", width=2)
    for (x1, x2, z0, top0) in ((18, 22, 16, A), (12, 16, 27, B)):
        for i in range(2):
            for x in range(x1, x2 + 1):
                for y in range(top0 - 3 - (2 if top0 == B else 0), top0 - i):
                    if r.is_air(x, y, z0 + i):
                        r.set(x, y, z0 + i, "blue_ice" if core.hash01(x, y, z0 + i, r.seed) < 0.4 else "packed_ice")
    # --- the cold: the north wall one fall of ice, the weirs hung with it
    for x in range(10, 31):
        top = 13 - int(abs(x - c) * 0.45) - int(core.hash01(x, 1, 3, r.seed) * 3)
        if abs(x - c) <= 3:
            top = 16
        if core.hash01(x, 2, 3, r.seed) < 0.75 or abs(x - c) <= 3:
            fk.icefall(r, x, 3, "north", top=top, bottom=A + 1, half=0, seed=x, foot=False)
    for (x, z) in ((14, 4), (17, 4), (24, 4), (26, 4), (20, 4), (21, 5), (19, 5)):
        for y in range(A + 1, A + 2 + int(core.hash01(x, 4, z, r.seed) * 2)):
            if r.is_air(x, y, z):
                r.set(x, y, z, "packed_ice")
    for (z, side, top, bottom, skip) in ((16, "north", 0, B + 1, (18, 22)), (27, "north", 0, C + 1, (12, 16))):
        for x in range(9, 32):
            if skip[0] - 1 <= x <= skip[1] + 1 or x in (8, 9, 10, 11, 12, 28, 29, 30, 31, 32) and z == 16:
                continue
            if z == 27 and x >= 24:
                continue
            if core.hash01(x, 5, z, r.seed) < 0.55:
                fk.icefall(r, x, z, side, top=top - int(core.hash01(x, 6, z, r.seed) * 2), bottom=bottom, half=0,
                           seed=x + z, foot=False)
    fk.sheathe(r, wall | ceil | floor, [(20, 6, 2, 7.0, 1.6), (20, 12, 3, 4.0, 1.2)], seed=3)
    fk.breach(r, 37.4, 13.0, 20.0, rad=(2.4, 2.8, 3.2), out=(1, 0.5, 0), light=15, seed=1, deep=2.2)
    fk.frost(r, wall | ceil, [(20, 10, 3, 10.0), (36, 13, 20, 7.0)], amount=0.65)
    fk.frost(r, wall | ceil, amount=0.25, seed=58, snow=False)
    fk.drift(r, 35.0, 20.0, 3.0, 1.4, seed=2, lean=(1.0, 0.0), keep_out=lambda x, z: abs(z - c) <= 2)
    fk.dust(r, ((4, 6), (5, 12), (36, 9), (34, 28), (5, 31), (25, 37), (14, 36)))
    for (x, z, n_) in ((12, 9, 2), (27, 11, 2), (15, 22, 3), (26, 19, 2), (19, 31, 3), (28, 29, 2), (10, 33, 2)):
        fk.fang(r, x, z, n_, y=A + 1, scale=1.25 if n_ == 3 else 1.1)
    for (x, z, y, sc) in ((11, 12, A + 1, 1.2), (29, 5, A + 1, 1.0), (24, 23, B + 1, 1.3), (9, 18, B + 1, 1.0),
                          (22, 34, C + 1, 1.3), (11, 29, C + 1, 1.1), (30, 28, C + 1, 0.9)):
        r.stand("dgn2_ice_spikes", x, z, y=y, yaw=x * 29.0 + z * 7.0, scale=sc)
    # --- the sluice-keepers at their wheels, the walks
    for (x, z, yaw) in ((6, 15, 90.0), (34, 15, 270.0), (6, 26, 90.0), (34, 26, 270.0)):
        r.stand("dgn2_sluice_wheel", x + (1 if x < c else -1), z, yaw=yaw, scale=1.2)
        r.stand("dgn2_frozen_push", x, z, yaw=yaw, scale=1.1, dx=-0.2 if x < c else 0.2)
    fk.on_snow(r, "dgn2_frozen_push", 13, 30, y=C + 1, sink=0.0, yaw=0.0, scale=1.1)
    r.stand("dgn2_snowed_man", 23, 9, y=A + 1, yaw=60.0, scale=1.2)
    r.stand("dgn2_snowed_man", 17, 20, y=B + 1, yaw=200.0, scale=1.2)
    r.stand("dgn2_frozen_guard", 4, 9, yaw=90.0, scale=1.1, dx=-0.2)
    r.stand("dgn2_frozen_sit", 36, 33, yaw=270.0, scale=1.1, dx=0.2)
    for (x, z, yaw, sc) in ((4, 33, 90.0, 1.2), (5, 35, 120.0, 1.15), (36, 5, 270.0, 1.2)):
        r.stand("dgn2_cask", x, z, yaw=yaw, scale=sc)
    r.stand("dgn2_crates_frost", 4, 23, yaw=60.0, scale=1.1)
    r.stand("dgn2_crates_frost", 36, 12, yaw=250.0, scale=1.1)
    r.stand("dgn2_winch", 4, 28, yaw=90.0, scale=1.2)
    r.stand("dgn2_locker", 36, 30, yaw=270.0, scale=0.9)
    r.on_wall("dgn2_banner", 4, 6, 15, "west", scale=1.6)
    r.on_wall("dgn2_banner", 4, 6, 26, "west", scale=1.6)
    r.on_wall("dgn2_shields", 36, 4, 26, "east", scale=1.2)
    r.on_wall("dgn2_rack_arms", 3, 1, 12, "west", scale=1.0)
    # --- light
    for (z, drop) in ((9, 9), (20, 11), (31, 13)):
        r.pendant("dgn2_lamp_hang", 14, z, drop=drop, scale=2.2, level=15, y=3)
        r.pendant("dgn2_lamp_hang", 26, z, drop=drop, scale=2.2, level=15, y=3)
    for z in ribs:
        r.on_wall("dgn2_lamp_wall", 4, 3, z, "west", scale=1.15, level=15, dy=0.2)
        r.on_wall("dgn2_lamp_wall", 36, 3, z, "east", scale=1.15, level=15, dy=0.2)
    for (x, y, z, side) in ((8, A + 2, 11, "west"), (32, A + 2, 11, "east"), (8, B + 2, 24, "west"),
                            (32, B + 2, 17, "east"), (8, C + 2, 32, "west"), (32, C + 2, 29, "east"),
                            (20, C + 2, 35, "south"), (27, B + 2, 25, "south")):
        r.on_wall("dgn2_lamp_wall", x, y, z, side, scale=1.05, level=15, dy=0.3)
    for (x, y, z) in ((10, A + 1, 4), (30, A + 1, 4), (10, B + 1, 24), (30, B + 1, 16), (18, C + 1, 34),
                      (31, C + 1, 35), (9, C + 1, 35), (5, 1, 18), (35, 1, 23), (26, 1, 37)):
        r.lamp("dgn2_brazier_cold", x + 0.5, y, z + 0.5, 30.0 * x, 15, 1.1)
    r.pendant("dgn2_lamp_hang", 20, 10, drop=12, scale=2.2, level=15, y=3)
    r.pendant("dgn2_lamp_hang", 20, 31, drop=12, scale=2.2, level=15, y=3)
    for (x, y, z) in ((17, A + 1, 13), (23, A + 1, 6), (21, B + 1, 16), (25, C + 1, 27)):
        r.lamp("dgn2_brazier_cold", x + 0.5, _feet(r, x, z, y), z + 0.5, 40.0 * x, 15, 1.05)
    r.glow(20, 10, 3, 15)
    r.glow(20, 13, 2, 15)
    r.loot = (35, 34)
    for p in ((5, 8), (35, 8), (5, 28), (35, 28), (15, 36)):
        _pad(r, *p)
    for p in ((14, 8), (26, 9), (20, 11)):
        r.pad(p[0], p[1], A)
    for p in ((16, 22), (24, 19), (20, 24)):
        r.pad(p[0], p[1], B)
    for p in ((15, 32), (21, 30), (24, 31)):
        r.pad(p[0], p[1], C)
    r.views = [((8.5, 2.7, 37.0), (22.0, -2.0, 6.0)), ((20.5, A + 2.7, 13.5), (20.0, C + 1.0, 33.0)),
               ((35.5, 2.7, 20.5), (12.0, -2.0, 6.0)), ((20.5, C + 2.7, 34.0), (20.0, 4.0, 4.0))]
    return r.finish()
