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


def _ring(r, x, y, z, upright, block="iron_block"):
    """One link of an anchor chain, three long (along x): a ring lying flat or standing on edge."""
    for i in (-1, 0, 1):
        for j in (-1, 0, 1):
            if i == 0 and j == 0:
                continue
            px, py, pz = (x + i, y + j, z) if upright else (x + i, y, z + j)
            if r.inside(px, py, pz) and (r.is_air(px, py, pz) or py <= 0):
                r.set(px, py, pz, block)


# ---------------------------------------------------------------------------------------------------- HUGE
@room
def f2_windlass():
    """The Windlass: the round capstan hall of the anchor works under a dome. In the middle the great capstan
    over the chain well, its bars out like the spokes of a wheel; round it the ambulatory, and over that the
    gallery, reached by two stairs. When the chain was cut its whip tore the south-east quarter of the hall out:
    sky where the wall was, a drift as high as the gallery, the cut chain across the floor, and the capstan crew
    still at the bars."""
    r = fk.new("f2_windlass", 51, 27, depth=3, cls="HUGE", title="The Windlass")
    S, c = r.S, r.c
    X, Y, Z = r.X, r.Y, r.Z
    R, IN, GAL = 21.0, 16.5, 9                                                            # wall, gallery edge, feet
    d = np.hypot(X - c, Z - c)
    ang = (np.degrees(np.arctan2(Z - c, X - c)) + 360.0) % 360.0                          # 0 east, 90 south
    # --- air
    r.carve(kit.dome(r, c, c, R, spring=12, rise=12))
    r.air &= ~((d >= IN) & (Y >= GAL - 2) & (Y <= GAL - 1))                               # the gallery's floor
    r.carve(r.box(17, GAL - 2, 7, 24, GAL - 1, 8) | r.box(26, GAL - 2, 42, 33, GAL - 1, 43))   # the stair wells
    for (face, b, dep) in (("x", 2, 3), ("x", 48, -3)):
        r.carve(fk.pointed(r, face, c - 2, c + 2, b, dep, spring=4, rise=2))
    for (face, b, dep) in (("z", 2, 3), ("z", 48, -3)):
        r.carve(fk.pointed(r, face, c - 2, c + 2, b, dep, spring=4, rise=2))
    for a0 in (30, 60, 120, 150, 210, 240, 300, 330):                                      # niches in the gallery wall
        nx, nz = c + math.cos(math.radians(a0)) * (R + 0.6), c + math.sin(math.radians(a0)) * (R + 0.6)
        r.carve((np.hypot(X - nx, Z - nz) < 1.6) & (Y >= GAL) & (Y <= GAL + 3))
    r.door("MINZ")
    r.door("MAXZ")
    r.door("MINX")
    r.door("MAXX")
    floor, wall, ceil = r.line(F2)
    fk.frame(r)
    kit.dado(r, F2, wall & (Y <= 2), 1, 1)
    kit.band(r, wall, GAL - 1, F2["band"])
    kit.band(r, wall, 12, F2["band"])
    for k in range(12):                                                                   # the dome's ribs
        a = math.radians(k * 30.0 + 15.0)
        kit.paint(r, ceil & (np.abs((X - c) * math.sin(a) - (Z - c) * math.cos(a)) < 0.6)
                  & (((X - c) * math.cos(a) + (Z - c) * math.sin(a)) > 0), F2["rib"])
    kit.paint(r, ceil & (d < 3.5) & (Y >= 21), F2["cap"])
    kit.paint(r, floor & (Y == 0) & (d >= 3.5) & (d < 8.5), F2["aisle"], 4.0)
    kit.paint(r, floor & (Y == 0) & (np.abs(d - 8.5) < 0.6), F2["band"])
    kit.paint(r, floor & (Y == GAL - 1) & (d < IN + 1.0), F2["band"])                      # the gallery's edge
    # --- piers under the gallery's edge, its breast
    for k in range(12):
        a = math.radians(k * 30.0 + 15.0)
        px, pz = int(round(c + math.cos(a) * (IN + 0.6))), int(round(c + math.sin(a) * (IN + 0.6)))
        fk.pier(r, px, pz, 1, GAL - 3)
    torn = lambda a: 10.0 <= a <= 80.0                                                      # noqa: E731
    for z in range(S):
        for x in range(S):
            dd = math.hypot(x - c, z - c)
            aa = (math.degrees(math.atan2(z - c, x - c)) + 360.0) % 360.0
            if IN <= dd < IN + 1.0 and not r.is_air(x, GAL - 1, z) and r.is_air(x, GAL, z) and not torn(aa):
                r.set(x, GAL, z, "stone_bricks" if (x + z) % 4 == 0 else "stone_brick_wall")
    kit.steps(r, 17, 1, 7, "east", 8, "stone_brick", width=2)
    kit.steps(r, 33, 1, 43, "west", 8, "stone_brick", width=2)
    # --- the capstan over the chain well
    for y in range(1, 8):
        for z in range(c - 4, c + 5):
            for x in range(c - 4, c + 5):
                dd = math.hypot(x - c, z - c)
                if dd < 3.0 + (0.5 if y in (1, 7) else 0.0):
                    r.set(x, y, z, "iron_block" if y in (2, 5) else ("polished_deepslate" if y in (1, 7) else
                                                                    "stripped_spruce_log[axis=y]"))
                elif dd < 4.2 and y == 1:
                    r.set(x, y, z, slab("polished_deepslate"))
    for z in range(c - 3, c + 4):
        for x in range(c - 3, c + 4):
            if math.hypot(x - c, z - c) < 2.6:
                r.set(x, 8, z, F2["cap"] if (x, z) == (c, c) else slab("polished_diorite"))
    for (gx, gz) in ((c - 8, c - 1), (c + 6, c - 1), (c - 1, c - 8), (c - 1, c + 6)):
        kit.grate(r, gx, gz, gx + 2, gz + 2, y=0, pit=2)
    for y in range(9, 21):                                                                # the chain up into the crown
        r.set(c, y, c, "chain[axis=y,waterlogged=false]")
    bars = []
    for k in range(8):
        a = k * 45.0 + 22.5
        bx, bz = c + 0.5 + math.cos(math.radians(a)) * 5.6, c + 0.5 + math.sin(math.radians(a)) * 5.6
        bars.append(r.prop("dgn2_capstan_bar", bx, 1, bz, a % 360.0, 1.6))   # model x = radial
    for k in (0, 1, 3, 4, 5, 7):                                                          # the crew, pushing round
        a = math.radians(k * 45.0 + 22.5 - 10.0)                                          # behind his bar
        px, pz = c + 0.5 + math.cos(a) * 7.0, c + 0.5 + math.sin(a) * 7.0
        yaw = (math.degrees(a) + 0.0) % 360.0                                             # facing along the turn
        r.prop("dgn2_frozen_push", px, 1, pz, yaw, 1.12)
    # --- the cold: the south-east quarter torn out, the drift to the gallery, the chain across the floor
    fk.breach(r, c + 14.2, 10.0, c + 14.2, rad=(5.2, 6.0, 5.2), out=(1, 0.25, 1), light=15, seed=1, deep=3.0)
    fk.breach(r, c + 18.2, 14.5, c + 6.0, rad=(3.0, 3.4, 3.2), out=(1, 0.5, 0.25), light=15, seed=2, deep=2.4)
    fk.breach(r, c + 6.0, 15.0, c + 18.2, rad=(3.0, 3.4, 3.2), out=(0.25, 0.5, 1), light=15, seed=3, deep=2.4)
    fk.breach(r, c + 9.0, 21.0, c + 9.0, rad=(3.4, 2.6, 3.4), out=(0.6, 1, 0.6), light=15, seed=4, deep=2.2)
    lanes = lambda x, z: (abs(z - c) <= 3 and x >= 36) or (abs(x - c) <= 3 and z >= 36)  # noqa: E731
    fk.slope(r, c + 13.0, c + 13.0, GAL - 0.4, 11.0, GAL - 1.2, seed=5, keep_out=lanes, power=1.1)
    fk.sheathe(r, wall | ceil, [(c + 15, 8, c + 15, 6.0, 1.6), (c - 18, 6, c, 3.0, 2.0)], seed=3)
    fk.frost(r, wall | ceil, [(c + 14, 12, c + 14, 14.0), (c + 9, 20, c + 9, 8.0)], amount=0.68)
    fk.frost(r, wall | ceil, amount=0.28, seed=58, snow=False)
    links = ((c + 3, 1, c + 3), (c + 5, 1, c + 4), (c + 7, 1, c + 6), (c + 9, 1, c + 7), (c + 11, 1, c + 9))
    for i, (x, y, z) in enumerate(links):
        _ring(r, x, int(math.ceil(fk.top(r, x, z))) if i > 2 else y, z, upright=(i % 2 == 0))
    fk.pool(r, c - 9.0, c + 7.0, 3.4, 2.8)
    fk.pool(r, c - 4.0, c - 10.0, 2.8, 2.0, seed=72)
    fk.dust(r, ((c + 2, c + 8), (c + 8, c + 2), (c - 3, c + 6), (c + 6, c - 4), (c, c + 12), (c + 12, c)))
    for (x, z, n_) in ((c + 7, c + 3, 2), (c + 3, c + 9, 2), (c - 6, c + 5, 1), (c + 5, c - 7, 1), (c - 8, c - 6, 1)):
        fk.fang(r, x, z, n_, y=GAL, scale=1.2)
    # --- the hall's gear and its men
    fk.on_snow(r, "dgn2_snowed_man", c + 10, c + 6, yaw=40.0, scale=1.3)
    fk.on_snow(r, "dgn2_snowed_man", c + 6, c + 11, yaw=210.0, scale=1.25)
    fk.on_snow(r, "dgn2_frozen_push", c + 12, c + 3, sink=0.4, yaw=300.0, scale=1.1)
    fk.on_snow(r, "dgn2_anchor_ring", c + 13, c + 10, sink=0.3, yaw=45.0, scale=1.5)
    for (x, z, yaw) in ((c - 13, c - 9, 30.0), (c - 9, c + 13, 140.0), (c + 9, c - 13, 220.0)):
        r.stand("dgn2_winch", x, z, yaw=yaw, scale=1.35)
    for (x, z, yaw) in ((c - 15, c + 5, 80.0), (c + 3, c - 16, 200.0), (c - 5, c - 15, 160.0)):
        r.stand("dgn2_crates_frost", x, z, yaw=yaw, scale=1.25)
    for (x, z, yaw) in ((c - 16, c - 3, 90.0), (c - 2, c + 16, 180.0)):
        r.stand("dgn2_cask", x, z, yaw=yaw, scale=1.3)
    r.stand("dgn2_anchor_ring", c - 12, c + 10, yaw=120.0, scale=1.3)
    r.stand("dgn2_frozen_guard", c - 17, c + 3, yaw=90.0, scale=1.12)
    r.stand("dgn2_frozen_guard", c + 3, c - 17, yaw=0.0, scale=1.12)
    r.stand("dgn2_brazier_dead", c - 11, c - 2, yaw=0.0, scale=1.2)
    r.stand("dgn2_spear_stand", c + 13, c - 9, yaw=20.0, scale=1.1)
    for (x, z) in ((c - 7, c + 9), (c + 9, c - 6), (c - 9, c - 9)):
        r.stand("dgn2_ice_spikes", x, z, yaw=x * 17.0, scale=1.1)
    # --- the gallery
    for k, a0 in enumerate((120, 150, 210, 240, 300, 330)):
        a = math.radians(a0)
        gx, gz = int(round(c + math.cos(a) * 19.0)), int(round(c + math.sin(a) * 19.0))
        name = ("dgn2_frozen_guard", "dgn2_crates_frost", "dgn2_winch", "dgn2_frozen_sit", "dgn2_cask",
                "dgn2_armour_stand")[k]
        r.stand(name, gx, gz, y=GAL, yaw=(a0 + 90.0) % 360.0, scale=1.1)
    for a0 in (30, 60, 120, 150, 210, 240, 300, 330):
        a = math.radians(a0)
        wx, wz = r.wall_cell(int(round(c + math.cos(a) * 20.0)), GAL + 3, int(round(c + math.sin(a) * 20.0)),
                             "east" if math.cos(a) > 0.5 else "west" if math.cos(a) < -0.5 else
                             "south" if math.sin(a) > 0 else "north")
        if r.is_air(wx, GAL + 3, wz) and not torn(a0):
            r.on_wall("dgn2_banner", wx, GAL + 3, wz, "east" if math.cos(a) > 0.5 else "west" if math.cos(a) < -0.5
                      else "south" if math.sin(a) > 0 else "north", scale=1.5)
    # --- light
    r.pendant("dgn2_lamp_hang", c + 4, c + 4, drop=10, scale=2.6, level=15, y=7)
    r.pendant("dgn2_lamp_hang", c - 4, c - 4, drop=10, scale=2.6, level=15, y=7)
    r.pendant("dgn2_lamp_hang", c - 4, c + 4, drop=10, scale=2.6, level=15, y=7)
    r.pendant("dgn2_lamp_hang", c + 4, c - 4, drop=10, scale=2.6, level=15, y=7)
    for k in range(12):
        a = math.radians(k * 30.0)
        if torn(k * 30.0):
            continue
        ix, iz = int(round(c + math.cos(a) * 13.0)), int(round(c + math.sin(a) * 13.0))
        r.lamp("dgn2_brazier_cold", ix + 0.5, _feet(r, ix, iz), iz + 0.5, k * 30.0, 15, 1.15)
    for a0 in (0, 45, 90, 135, 180, 225, 270, 315):
        if torn(a0):
            continue
        a = math.radians(a0 + 22.5)
        ox, oz = int(round(c + math.cos(a) * 19.5)), int(round(c + math.sin(a) * 19.5))
        side = "east" if math.cos(a) > 0.6 else "west" if math.cos(a) < -0.6 else "south" if math.sin(a) > 0 \
            else "north"
        wx, wz = r.wall_cell(ox, 3, oz, side)
        if r.is_air(wx, 3, wz):
            r.on_wall("dgn2_lamp_wall", wx, 3, wz, side, scale=1.15, level=15, dy=0.2)
        gx, gz = r.wall_cell(ox, GAL + 2, oz, side)
        if r.is_air(gx, GAL + 2, gz):
            r.on_wall("dgn2_lamp_wall", gx, GAL + 2, gz, side, scale=1.15, level=15, dy=0.2)
    for (x, z) in ((c + 8, c + 8), (c + 12, c + 5), (c + 5, c + 12), (c + 10, c + 13), (c + 13, c + 10)):
        r.lamp("dgn2_brazier_cold", x + 0.5, fk.top(r, x, z) - 0.1, z + 0.5, 20.0 * x, 15, 1.1, inset=True)
    for a0 in (135, 225, 315):
        a = math.radians(a0)
        gx, gz = int(round(c + math.cos(a) * 18.6)), int(round(c + math.sin(a) * 18.6))
        r.lamp("dgn2_brazier_cold", gx + 0.5, GAL, gz + 0.5, float(a0), 15, 1.1)
    for (x, z, side) in ((3, c - 2, "north"), (S - 4, c + 2, "south"), (c + 2, 3, "east"), (c - 2, S - 4, "west")):
        r.on_wall("dgn2_lamp_wall", x, 2, z, side, scale=1.0, level=15, dy=0.3)
    r.loot = (c - 19, c - 4, GAL - 1)
    for p in ((c - 9, c), (c + 9, c - 2), (c, c - 9), (c - 2, c + 9), (c - 7, c - 7), (c + 7, c - 7), (c - 7, c + 7),
              (c - 14, c + 6), (c - 14, c - 6), (c + 6, c - 14), (c - 6, c - 14), (c + 14, c - 6), (c - 6, c + 14)):
        _pad(r, *p)
    for p in ((c + 9, c + 9), (c + 12, c + 6)):
        _pad(r, *p)
    for p in ((c - 19, c + 6), (c + 6, c - 19), (c - 6, c + 19)):
        r.pad(p[0], p[1], GAL - 1)
    r.views = [((c + 0.5, 2.7, 3.0), (c + 6.0, 6.0, c + 14.0)), ((c - 18.5, GAL + 1.7, c + 0.5), (c + 14.0, 6.0, c + 12.0)),
               ((c + 14.5, 2.7, c - 10.5), (c - 6.0, 4.0, c + 6.0)), ((c - 9.5, 2.7, c + 9.5), (c + 14.0, 10.0, c + 14.0)),
               ((c + 0.5, 4.5, c - 11.5), (c + 0.5, 2.0, c + 0.5)), ((c - 9.5, 3.5, c - 13.5), (c + 15.0, 8.0, c + 15.0))]
    return r.finish()


def _link(r, x, y, z, plane, block="iron_block"):
    """One link of a hanging chain, standing on end: a ring three wide and five tall in the x-y plane or the z-y
    plane, its corners cut. Links three apart in turned planes interlock: each one's end sits in the next one's eye."""
    for (i, j) in ((-1, -1), (-1, 0), (-1, 1), (1, -1), (1, 0), (1, 1), (0, -2), (0, 2)):
        px, pz = (x + i, z) if plane == "x" else (x, z + i)
        if r.inside(px, y + j, pz):
            r.set(px, y + j, pz, block)


# ---------------------------------------------------------------------------------------------------- BOSS
@room
def f2_anchor_chamber():
    """The Anchor Chamber: the Frostbound's arena, the keep's heart. Under the highest vault of the keep lies a
    frozen lake; in its middle the anchorage, a block of masonry the last of the island's chains is made fast to,
    rising through the open roof into the white. At the far end, on the south quay, a block of ice as high as the
    vault's springing: inside it, half seen, the colossus who stood guard over the chain when the cold came. The
    watch stands along both quays, a guard of honour. The party crosses the ice to him; the ice cracks from
    inside. In the last phase the lake breaks along its seams into floes over black water.

    Director's marks: `boss` (where he stands out of the ice), `boss_from` (inside it), `tomb_box` (the ice block
    the act `tomb_break` clears), `seam` (boxes of the lake's ice row, y 0, that `floe_break` turns to water, in the
    order they go), `icicle` (hooks under the vault for Icicle Rain), `anchor` (the top of the anchorage), `gate`
    and `gate_box` (the inner gate before the exit, as on Floor 1)."""
    r = fk.new("f2_anchor_chamber", 71, 35, depth=6, cls="BOSS", title="The Anchor Chamber")
    S, c = r.S, r.c
    X, Y, Z = r.X, r.Y, r.Z
    RIBS = (11, 19, 27, 43, 51, 59)
    LAKE = (11, 9, 59, 52)                                                                # x1, z1, x2, z2
    TOMB = (30, 54, 40, 60)
    # --- air: the hall, the lake's basin, the ways in and out
    r.carve(kit.hall(r, 6, 3, 64, 67, spring=14, rise=15, axis="z", pointed=True, ribs=RIBS))
    r.carve(r.box(LAKE[0], -3, LAKE[1], LAKE[2], 0, LAKE[3]))
    r.carve(fk.pointed(r, "z", c - 2, c + 2, 2, 1, spring=4, rise=2))
    r.carve(fk.pointed(r, "z", c - 2, c + 2, 68, -1, spring=4, rise=2))
    for x1 in (9, 17, 49, 57):                                                            # blind arcades, end walls
        r.carve(fk.pointed(r, "z", x1, x1 + 4, 2, 1, spring=6, rise=4))
        r.carve(fk.pointed(r, "z", x1, x1 + 4, 68, -1, spring=6, rise=4))
    r.door("MINZ", deep=2)
    r.door("MAXZ", deep=3)
    floor, wall, ceil = r.line(F2)
    fk.frame(r)
    kit.dado(r, F2, wall & (Y >= 1), 1, 2)
    kit.band(r, wall & (Y >= 1), 7, F2["band"])
    kit.band(r, wall & (Y >= 1), 14, F2["band"])
    fk.ribs(r, wall & (Y >= 1), ceil, RIBS, y1=8)
    fk.ridge(r, ceil & (Y >= 26))
    for xr in (20, 50):                                                                   # two ribs the long way
        kit.paint(r, ceil & (X == xr) & (Y >= 18), F2["rib"])
    quay = floor & (Y == 0)
    kit.paint(r, quay & ((X == 8) | (X == 62) | (Z == 6) | (Z == 64)), F2["aisle"], 4.0)
    kit.paint(r, quay & (np.abs(X - c) <= 2) & ((Z <= 8) | (Z >= 53)), F2["aisle"], 4.0)
    basin = floor & (Y == -4)
    r.sub[basin] = core.pick(r.w, [("deepslate_tiles", 4), ("polished_deepslate", 2), ("deepslate", 2)],
                             r.noise(2.4, 7))[basin]
    lake = (X >= LAKE[0]) & (X <= LAKE[2]) & (Z >= LAKE[1]) & (Z <= LAKE[3])
    r.put(lake & (Y >= -3) & (Y <= -1), "water")
    ice = lake & (Y == 0)
    r.put_mix(ice, [("packed_ice", 5), ("blue_ice", 1.8), ("ice", 0.0)], 2.6, seed=9)
    r.sub[ice & (r.noise(1.6, 10) > 0.82)] = r.w.id(core.W.norm("blue_ice"))
    # the quay's kerb along the lake
    for z in range(LAKE[1] - 1, LAKE[3] + 2):
        for x in (LAKE[0] - 1, LAKE[2] + 1):
            r.set(x, 0, z, F2["trim"])
    for x in range(LAKE[0] - 1, LAKE[2] + 2):
        r.set(x, 0, LAKE[1] - 1, F2["trim"])
        r.set(x, 0, LAKE[3] + 1, F2["trim"])
    # --- the anchorage: a block in the lake, steps up on two sides, the last chain from it into the white
    for y in range(-3, 4):
        for z in range(31, 40):
            for x in range(31, 40):
                edge = x in (31, 39) or z in (31, 39)
                r.set(x, y, z, "polished_deepslate" if y in (-3, 3) and edge else
                      F2["cap"] if (y == 3 and (x, z) == (35, 35)) else
                      "deepslate_bricks" if y < 1 else ("stone_bricks" if not edge else "polished_andesite"))
    kit.steps(r, 34, 1, 28, "south", 3, "stone_brick", width=3)
    kit.steps(r, 42, 1, 36, "west", 3, "stone_brick", width=3)
    for (x, z) in ((32, 32), (38, 32), (32, 38), (38, 38)):                               # the shackle posts
        r.set(x, 4, z, "iron_block")
        r.set(x, 5, z, "polished_deepslate_wall")
    for k, y in enumerate(range(6, 31, 3)):
        _link(r, 35, y, 35, "x" if k % 2 == 0 else "z")
    fk.breach(r, 35.0, 29.4, 35.0, rad=(4.2, 2.6, 4.2), out=(0, 1, 0), light=15, seed=1, deep=3.0)
    fk.breach(r, 31.0, 27.4, 40.0, rad=(2.4, 2.0, 2.6), out=(-0.3, 1, 0.4), light=15, seed=2, deep=2.2)
    r.mark("anchor", 35, 4, 35)
    # --- the tomb of ice on the south quay, the figure in it
    t0x, t0z, t1x, t1z = TOMB
    n = r.noise(1.8, 21)
    for y in range(1, 14):
        for z in range(t0z, t1z + 1):
            for x in range(t0x, t1x + 1):
                dx, dz = (x - (t0x + t1x) / 2.0) / 5.6, (z - (t0z + t1z) / 2.0) / 3.9
                taper = 1.0 - max(0, y - 9) * 0.13
                if dx * dx + dz * dz + (n[y + r.D, z, x] - 0.5) * 0.4 < taper * taper:
                    r.set(x, y, z, "blue_ice" if (abs(dx) < 0.55 and abs(dz) < 0.6) else "packed_ice")
    for y in range(1, 10):
        for z in range(56, 59):
            for x in range(33, 38):
                r.clear(x, y, z)
    for y in range(2, 9):                                    # the face toward the lake is clear ice: he is seen
        for z in (54, 55):
            for x in range(33, 38):
                if r.name(x, y, z) in ("packed_ice", "blue_ice"):
                    r.set(x, y, z, "ice")
    r.glow(35, 3, 56, 9)                                     # (below 12: clear ice next to it would melt)
    r.prop("dgn2_frozen_guard", 35.5, 1.0, 57.5, 180.0, 3.1, role="tomb_figure", inset=True)
    r.mark("tomb_box", t0x, 1, t0z, t1x, 13, t1z)
    r.mark("boss_from", 35, 1, 57)
    r.mark("boss", 35, 1, 50, 180.0)
    for (x, z) in ((t0x - 1, t0z + 2), (t1x + 1, t0z + 2), (t0x + 2, t0z - 1), (t1x - 2, t0z - 1)):
        for y in range(1, 3 + int(core.hash01(x, 3, z, r.seed) * 3)):
            r.soft(x, y, z, "packed_ice")
    # --- the inner gate before the exit
    r.prop("dgn2_gate", 35.5, 1, 68.5, 0.0, 5.0 / 3.0, role="arena_gate")
    r.mark("gate", 35, 1, 68)
    r.mark("gate_box", 33, 1, 68, 37, 4, 68)
    r.enter = "MINZ"
    # --- the seams the lake breaks along (phase 3), in the order they go
    for (x1, z1, x2, z2) in ((LAKE[0], 22, LAKE[2], 22), (23, LAKE[1], 23, LAKE[3]), (47, LAKE[1], 47, LAKE[3]),
                             (LAKE[0], 43, LAKE[2], 43), (LAKE[0], 14, 30, 14), (40, 14, LAKE[2], 14)):
        r.mark("seam", x1, 0, z1, x2, 0, z2)
    # --- the cold: the roof open round the chain, the snow on the anchorage and the ice, rime everywhere
    fk.drift(r, 35.0, 35.0, 4.2, 1.4, y0=4, seed=3)
    fk.drift(r, 35.0, 41.5, 5.0, 1.2, seed=4, keep_out=lambda x, z: 31 <= x <= 39 and 31 <= z <= 39)
    fk.drift(r, 29.0, 37.0, 3.4, 1.0, seed=5, keep_out=lambda x, z: 31 <= x <= 39 and 31 <= z <= 39)
    fk.sheathe(r, wall | ceil, [(35, 26, 35, 6.0, 1.4), (6, 8, 35, 4.0, 3.0), (64, 9, 20, 3.6, 3.0),
                                (35, 10, 67, 5.0, 2.2)], seed=3)
    fk.frost(r, wall | ceil, [(35, 26, 35, 12.0), (35, 10, 66, 10.0), (35, 10, 3, 8.0)], amount=0.66)
    fk.frost(r, wall | ceil, amount=0.3, seed=58, snow=False)
    for (x, z, n_) in ((17, 16, 3), (53, 16, 3), (26, 26, 2), (44, 26, 2), (17, 44, 3), (53, 44, 3), (26, 46, 2),
                       (44, 46, 2), (14, 30, 2), (56, 30, 2), (35, 18, 3), (35, 47, 2)):
        fk.fang(r, x, z, n_, y=2, scale=1.5 if n_ == 3 else 1.25)
    for (x, z) in ((17, 16), (53, 16), (17, 44), (53, 44), (26, 26), (44, 26), (26, 46), (44, 46)):
        r.mark("icicle", x, r.roof(x, z, 2) - 1, z)
    fk.dust(r, ((8, 12), (62, 20), (8, 48), (62, 56), (20, 6), (50, 6), (14, 64), (56, 64)))
    # --- the guard of honour along both quays, facing the lake; the colours by the tomb
    for z in (13, 21, 29, 37, 45):
        r.stand("dgn2_frozen_guard", 8, z, yaw=90.0, scale=1.25, dx=0.2)
        r.stand("dgn2_frozen_guard", 62, z, yaw=270.0, scale=1.25, dx=-0.2)
    r.stand("dgn2_standard", 28, 57, yaw=90.0, scale=1.8)
    r.stand("dgn2_standard", 42, 57, yaw=270.0, scale=1.8)
    r.stand("dgn2_frozen_horn", 25, 62, yaw=180.0, scale=1.2)
    r.stand("dgn2_frozen_guard", 45, 62, yaw=180.0, scale=1.2)
    for (x, z, yaw) in ((29, 30, 0.0), (41, 30, 90.0), (29, 40, 200.0), (40, 41, 300.0)):
        r.prop("dgn2_anchor_ring", x + 0.5, 1, z + 0.5, yaw, 1.6)
    r.prop("dgn2_anchor_ring", 33.5, 4, 37.0, 30.0, 1.4)
    r.prop("dgn2_anchor_ring", 37.5, 4, 33.0, 210.0, 1.4)
    for (x, z) in ((14, 5), (56, 5), (10, 64), (60, 64)):
        r.stand("dgn2_winch", x, z, yaw=0.0 if z < c else 180.0, scale=1.4)
    for (x, z, yaw) in ((9, 57, 60.0), (61, 58, 250.0), (7, 8, 30.0), (63, 9, 200.0)):
        r.stand("dgn2_crates_frost", x, z, yaw=yaw, scale=1.3)
    fk.on_snow(r, "dgn2_snowed_man", 31, 47, yaw=40.0, scale=1.4)
    fk.on_snow(r, "dgn2_snowed_man", 28, 36, yaw=240.0, scale=1.3)
    # never on a seam (check.py): what stands there would hang over the water once the lake breaks
    for (x, z, sc) in ((18, 20, 1.3), (52, 24, 1.1), (20, 40, 1.2), (49, 38, 1.4), (26, 50, 1.0), (44, 11, 1.0)):
        r.stand("dgn2_ice_spikes", x, z, yaw=x * 23.0 + z, scale=sc)
    for z in RIBS:
        r.on_wall("dgn2_banner", 7, 9, z, "west", scale=2.2)
        r.on_wall("dgn2_banner", 63, 9, z, "east", scale=2.2)
    for x in (12, 58):
        r.on_wall("dgn2_shields", x, 4, 3, "north", scale=1.6)
        r.on_wall("dgn2_shields", x, 4, 67, "south", scale=1.6)
    # --- light: lanterns on long chains over the ice (their feet at y 9: he passes under them), the ribs' lamps,
    #     braziers on the quays, and the watch's vigil fires set out on the ice round the anchorage (each a post
    #     he must walk round; none on a seam, so each rides its floe when the lake breaks)
    def lantern(x, z, low=9):
        r.pendant("dgn2_lamp_hang", x, z, drop=r.roof(x, z, 3) - low - 3, scale=2.6, level=15, y=3)
    for z in (11, 19, 27, 35, 43, 51):
        lantern(20, z)
        lantern(50, z)
    for z in (15, 51):
        lantern(28, z)
        lantern(42, z)
    for (x, z) in ((26, 25), (44, 25), (26, 45), (44, 45), (35, 25), (25, 35), (45, 35), (29, 51), (41, 51),
                   (16, 16), (54, 16)):
        r.lamp("dgn2_brazier_cold", x + 0.5, 1, z + 0.5, 30.0 * x + z, 15, 1.3)
        r.block_prop(x, 1, z)
    for z in RIBS:
        r.on_wall("dgn2_lamp_wall", 7, 3, z, "west", scale=1.3, level=15, dy=0.2)
        r.on_wall("dgn2_lamp_wall", 63, 3, z, "east", scale=1.3, level=15, dy=0.2)
    for z in (15, 31, 47):
        r.on_wall("dgn2_lamp_wall", 6, 12, z, "west", scale=1.8, level=15)
        r.on_wall("dgn2_lamp_wall", 64, 12, z, "east", scale=1.8, level=15)
    for (x, z) in ((9, 9), (61, 9), (9, 25), (61, 25), (9, 41), (61, 41), (9, 52), (61, 52), (27, 64), (43, 64),
                   (30, 5), (40, 5), (16, 59), (54, 59)):
        r.lamp("dgn2_brazier_cold", x + 0.5, 1, z + 0.5, 30.0 * x, 15, 1.3)
    for (x, z) in ((32, 34), (38, 36)):
        r.lamp("dgn2_brazier_cold", x + 0.5, fk.top(r, x, z, 4), z + 0.5, 0.0, 15, 1.2, inset=True)
    for (x, z) in ((35, 20), (35, 46), (22, 33), (48, 33)):
        r.glow(x, 4, z, 11)
    r.views = [((35.5, 2.7, 5.5), (35.0, 8.0, 56.0)), ((33.5, 6.2, 38.5), (35.0, 5.0, 57.0)),
               ((35.5, 2.7, 51.5), (35.0, 6.0, 8.0)), ((9.5, 2.7, 60.5), (40.0, 8.0, 30.0)),
               ((31.5, 5.7, 38.5), (35.0, 30.0, 35.0)), ((35.5, 3.2, 47.5), (35.0, 5.0, 57.0)),
               ((21.5, 9.0, 29.5), (35.0, 16.0, 35.0))]
    return r.finish()
