"""Floor 2, Frostbound: the small rooms (see floor2.py for the floor's story, look and the room list PLAN).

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


# ---------------------------------------------------------------------------------------------------- SMALL
@room
def f2_armoury():
    """Armoury: a tall narrow store. The nave under a steep vault; down the west side the racks stand in low
    arcaded bays, and over them runs the shield gallery, reached by a stair at the south end. The armourer's
    wheel is under the north window. Ice came up through the floor drain and stands in spikes down the nave;
    the armourer is at his wheel, mid-turn."""
    r = fk.new("f2_armoury", 25, 19, depth=3, cls="SMALL", title="Armoury")
    S, c = r.S, r.c
    X, Y, Z = r.X, r.Y, r.Z
    ribs = (8, 13, 18)
    # --- air
    r.carve(kit.hall(r, 8, 3, 16, 21, spring=9, rise=6, axis="z", pointed=True, ribs=ribs))    # the nave
    r.carve(r.box(4, 1, 4, 6, 4, 14))                                                     # the racks' aisle
    r.carve(fk.arcade(r, "x", (5, 10), 3, 7, 1, spring=2, rise=2))                         # its two bays
    r.carve(kit.hall(r, 4, 4, 6, 21, spring=8, rise=2, axis="z", y0=6, pointed=True))      # the gallery over it
    r.carve(fk.arcade(r, "x", (5, 10, 15), 3, 7, 1, spring=8, rise=2, y0=7))               # (its breast stays)
    r.carve(r.box(4, 1, 15, 6, 6, 21))                                                    # the stair's well
    r.carve(fk.pointed(r, "x", 19, 21, 7, 1, spring=3, rise=2))                            # the way to its foot
    r.carve(fk.arcade(r, "x", (5, 15), 3, 17, 1, spring=6, rise=3))                        # niches in the east wall
    r.carve(fk.pointed(r, "x", c - 2, c + 2, S - 3, -7, spring=4, rise=3))                 # in from the doors
    r.carve(fk.pointed(r, "z", c - 2, c + 2, S - 3, -1, spring=4, rise=3))
    r.door("MAXZ")
    r.door("MAXX")
    floor, wall, ceil = r.line(F2)
    fk.frame(r)
    kit.dado(r, F2, wall, 1, 1)
    nave = (X >= 7) & (X <= 17)
    kit.band(r, wall & nave, 9, F2["band"])
    kit.paint(r, (wall | floor) & (X == 7) & (Y == 5), F2["band"])                        # the gallery's edge
    fk.ribs(r, wall & nave, ceil & nave, ribs, y1=6)
    fk.ridge(r, ceil & (Y >= 13))
    kit.paint(r, floor & (Y == 0) & (np.abs(X - c) <= 1) & (Z >= 3), F2["aisle"], 4.0)
    # --- the stair up to the gallery
    kit.steps(r, 4, 1, 19, "north", 5, "stone_brick", width=3)
    for z in (5, 6, 7, 10, 11, 12):                                                       # the breast's coping
        r.set(7, 7, z, slab("polished_diorite")) if (z % 5) != 1 else r.set(7, 7, z, "stone_brick_wall")
    fk.lancet(r, c, 5, 4, "north", height=7, width=3, light=15)
    # --- the cold: up through the drain
    fk.pool(r, 12.0, 12.5, 3.6, 4.4, blue=0.4)
    kit.grate(r, 11, 12, 13, 13, y=0, pit=2)
    for (x, z, h, blue) in ((12, 12, 4, True), (12, 13, 2, True), (11, 12, 2, False), (13, 13, 3, False),
                            (11, 13, 1, False), (13, 12, 1, False), (12, 11, 1, False), (12, 14, 1, False)):
        for y in range(-2, h + 1):
            r.set(x, y, z, "blue_ice" if blue and y < h else "packed_ice")
    fk.sheathe(r, wall | floor, [(8, 1, 10, 2.2, 1.6), (16.5, 1, 15, 2.4, 1.8), (5, 1, 12, 2.4)], seed=3)
    fk.frost(r, wall | ceil, [(12, 3, 12, 8.5), (12, 9, 3, 6.0), (5, 7, 8, 5.0)], amount=0.6)
    fk.frost(r, ceil & (Y > 11), amount=0.45, seed=57, snow=False)
    fk.frost(r, wall & (Y <= 6), amount=0.3, seed=58, snow=False)
    fk.dust(r, ((10, 5), (14, 5), (11, 4), (5, 6, 6), (5, 6, 9), (6, 6, 4)))
    for (x, z, sc, y) in ((12, 12, 1.5, 5), (13, 13, 1.2, 4), (11, 12, 1.1, 3), (12, 13, 1.0, 3), (12, 9, 1.3, 1),
                          (10, 15, 1.1, 1), (14, 17, 0.9, 1), (9, 11, 0.8, 1), (5, 8, 0.9, 1), (15, 13, 0.8, 1)):
        r.stand("dgn2_ice_spikes", x, z, y=y, yaw=x * 47.0 + z * 13.0, scale=sc)
    fk.fang(r, 12, 15, 2, scale=1.0)
    fk.fang(r, 13, 10, 1, scale=0.9)
    for z in (6, 11):                                                                    # under the gallery's edge
        r.hang("dgn2_icicles", 8.3, 5.0, z + 0.5, yaw=90.0, scale=1.2)
    r.hang("dgn2_icicles_wide", 16.6, 9.0, 12.5, yaw=90.0, scale=1.3)
    # --- light
    r.pendant("dgn2_lamp_hang", c, 6, drop=5, scale=2.0, level=15)
    r.pendant("dgn2_lamp_hang", c, 17, drop=5, scale=2.0, level=15)
    for (x, z, side) in ((9, 13, "west"), (15, 8, "east"), (15, 18, "east"), (9, 18, "west")):
        r.on_wall("dgn2_lamp_wall", x, 3, z, side, scale=1.2, level=15, dy=0.3)
    r.on_wall("dgn2_lamp_wall", 5, 2, 4, "north", scale=1.0, level=14, dy=0.2)
    r.on_wall("dgn2_lamp_wall", 5, 7, 4, "north", scale=1.0, level=15, dy=0.2)
    r.on_wall("dgn2_lamp_wall", 4, 7, 13, "west", scale=1.0, level=14, dy=0.2)
    r.lamp("dgn2_brazier_cold", 9.5, 1, 4.5, 30.0, 15, 1.1)
    r.lamp("dgn2_brazier_cold", 15.5, 1, 20.5, 70.0, 15, 1.1)
    r.lamp("dgn2_brazier_cold", 5.5, 1, 20.5, 10.0, 14, 0.9)
    r.on_wall("dgn2_lamp_wall", 20, 2, 10, "north", scale=1.0, level=15, dy=0.4)
    r.on_wall("dgn2_lamp_wall", 9, 3, 8, "west", scale=1.2, level=15, dy=0.3)
    r.lamp("dgn2_brazier_cold", 15.5, 1, 14.5, 55.0, 15, 1.0)
    # --- the armourer at his wheel
    r.stand("dgn2_grindstone", 12, 7, yaw=0.0, scale=1.25, dz=-0.2)
    r.stand("dgn2_frozen_push", 12, 5, yaw=0.0, scale=1.12, dz=0.35)
    r.stand("dgn2_crates_frost", 15, 4, yaw=250.0, scale=1.1)
    # --- the racks, two tiers of them, and the shields over them
    for z in (6, 11):
        r.on_wall("dgn2_rack_arms", 4, 1, z, "west", scale=1.1)
        r.on_wall("dgn2_rack_arms", 4, 6, z, "west", scale=1.0)
    r.on_wall("dgn2_shields", 4, 7, 9, "west", scale=1.2, dy=0.2)
    r.on_wall("dgn2_shields", 5, 7, 21, "south", scale=1.2, dy=0.4)
    r.on_wall("dgn2_shields", 16, 10, 10, "east", scale=1.5)
    r.on_wall("dgn2_shields", 16, 10, 15, "east", scale=1.5)
    r.on_wall("dgn2_shields", 16, 4, 9, "east", scale=1.1)
    r.on_wall("dgn2_banner", 9, 9, 3, "north", scale=1.5)
    r.on_wall("dgn2_banner", 15, 9, 3, "north", scale=1.5)
    r.stand("dgn2_armour_stand", 17, 6, yaw=270.0, scale=1.15)
    r.stand("dgn2_armour_stand", 17, 16, yaw=270.0, scale=1.15)
    r.stand("dgn2_armour_stand", 5, 14, yaw=180.0, scale=1.05, dz=-0.2)
    r.stand("dgn2_armour_stand", 6, 9, y=6, yaw=90.0, scale=1.0, dx=-0.1)
    r.stand("dgn2_spear_stand", 15, 10, yaw=20.0, scale=1.1)
    r.stand("dgn2_spear_stand", 9, 16, yaw=50.0, scale=1.1)
    r.stand("dgn2_locker", 6, 4, yaw=0.0, scale=1.0)
    r.stand("dgn2_locker", 5, 4, y=6, yaw=0.0, scale=1.0, dx=0.4)
    r.stand("dgn2_bench", 10, 20, yaw=95.0, scale=1.0)
    r.loot = (5, 7, 5)
    for p in ((10, 8), (14, 7), (10, 13), (14, 15), (12, 17), (15, 12), (9, 20), (5, 6), (5, 11)):
        r.pad(*p)
    r.pad(5, 10, 5)
    r.views = [((12.5, 2.7, 20.5), (12.5, 6.0, 4.0)), ((5.5, 7.7, 11.5), (15.0, 3.0, 8.0)),
               ((14.5, 2.7, 4.5), (9.0, 5.0, 18.0))]
    return r.finish()


def _turn(theta):
    """The way a stair climbs at angle theta of a tower's wall (degrees clockwise from the south, seen from above)."""
    return ("west", "north", "east", "south")[int(((theta + 45.0) % 360.0) // 90.0)]


@room
def f2_horn_tower():
    """The Horn Tower: the foot of the round signal tower. The stair winds up the wall, over the east door, to
    the loft over the south one. The roof is gone: the shaft is white with sky all the way up, a cone of snow
    lies under it, and on the loft the signaller still has the horn at his lips."""
    r = fk.new("f2_horn_tower", 25, 30, depth=2, cls="SMALL", title="The Horn Tower")
    S, c = r.S, r.c
    X, Y, Z = r.X, r.Y, r.Z
    R, TOP = 8.6, 26
    T0, T1, LOFT, RISE = 112.0, 335.0, 388.0, 11
    d = np.hypot(X - c, Z - c)
    r.carve((d < R) & (Y >= 1) & (Y <= TOP))
    r.carve(fk.pointed(r, "z", c - 2, c + 2, S - 3, -2, spring=4, rise=2))
    r.carve(fk.pointed(r, "x", c - 2, c + 2, 2, 2, spring=4, rise=2))
    r.carve(fk.pointed(r, "x", c - 2, c + 2, S - 3, -2, spring=4, rise=2))
    r.door("MAXZ")
    r.door("MINX")
    r.door("MAXX")
    floor, wall, ceil = r.line(F2)
    fk.frame(r)
    kit.dado(r, F2, wall, 1, 1)
    for y in (6, 13, 20):
        kit.band(r, wall, y, F2["band"])
    kit.paint(r, floor & (Y == 0) & ((np.abs(X - c) <= 1) | (np.abs(Z - c) <= 1)), F2["aisle"], 4.0)
    # --- the open top: the white of the sky where the roof was, the wall's rim broken against it
    n = r.noise(2.6, 7)
    sky = (ceil & (Y >= TOP)) | (wall & (Y > TOP - 6 + n * 7))
    r.sub[sky] = core.pick(r.w, F2["sky"], r.noise(2.0, 8))[sky]
    # --- the stair up the wall, clockwise from beside the west door; the loft at its head
    theta = (np.degrees(np.arctan2(-(X - c), Z - c)) + 360.0) % 360.0
    step = {}
    for z in range(S):
        for x in range(S):
            dd = math.hypot(x - c, z - c)
            th = (math.degrees(math.atan2(-(x - c), z - c)) + 360.0) % 360.0
            if th < LOFT - 360.0:
                th += 360.0
            if dd >= R:
                continue
            if T0 <= th < T1 and dd >= 6.4:
                step[(x, z)] = 1 + int((th - T0) / (T1 - T0) * RISE)
            elif T1 <= th <= LOFT and dd >= 4.7:
                step[(x, z)] = RISE
    for (x, z), s in step.items():
        for y in range(1 if s <= 5 else s - 1, s + 1):
            r.set(x, y, z, "stone_bricks" if (y == s or s <= 5) else F2["trim"])
    for (x, z), s in step.items():                                                      # the treads
        th = (math.degrees(math.atan2(-(x - c), z - c)) + 360.0) % 360.0
        way = _turn(th)
        dx, dz = kit.VEC[way]
        back = step.get((x - dx, z - dz), 0 if s == 1 else None)
        if back is not None and back == s - 1 and r.is_air(x, s + 1, z):
            r.set(x, s, z, stair("stone_brick", way))
    loft = [(x, z) for (x, z), s in step.items() if s == RISE
            and T1 <= ((math.degrees(math.atan2(-(x - c), z - c)) + 360.0) % 360.0 + (360.0 if x <= c else 0.0))
            <= LOFT]
    for (x, z) in loft:                                                                 # its breast, in stretches
        if math.hypot(x - c, z - c) < 5.7 and core.hash01(x // 2, 5, z // 2, r.seed) > 0.25:
            r.set(x, RISE + 1, z, "stone_brick_wall" if (x + z) % 3 else "stone_bricks")
    # --- windows up the shaft, the fall of ice from the rim
    for (x, y, z, side, h, w) in ((c, 9, 4, "north", 6, 3), (4, 15, c, "west", 5, 1), (20, 16, c, "east", 6, 3),
                                  (c, 20, 4, "north", 5, 1), (c, 17, 20, "south", 5, 1)):
        fk.lancet(r, x, y, z, side, height=h, width=w, light=15)
    fk.sheathe(r, wall, [(5.5, 12, 18.5, 3.4, 4.0), (18, 22, 7, 3.0, 2.4), (6, 23, 7, 2.6, 2.0)], seed=3)
    fk.icefall(r, 6, 18, "west", top=19, bottom=1, half=1, seed=4)
    fk.frost(r, wall, [(c, 11, 3, 5.0), (3, 17, c, 4.0), (21, 18, c, 5.0), (6, 8, 18, 5.0)], amount=0.55, seed=52)
    fk.frost(r, wall & (Y > 16), amount=0.3 , seed=53)
    fk.frost(r, wall & (Y > 21), amount=0.7, seed=54)
    # --- the roof that fell, and the snow on it
    kit.heap(r, 14.0, 10.5, 3.2, 2.4, F2, seed=2)
    keep = lambda x, z: (abs(z - c) <= 2 and (x <= 7 or x >= 17)) or (abs(x - c) <= 2 and z >= 17)  # noqa: E731
    fk.drift(r, 12.2, 11.6, 6.3, 4.4, seed=3, keep_out=keep, power=1.1)
    fk.dust(r, ((8, 16), (16, 16), (9, 17), (6, 13), (18, 14), (12, 18), (11, 19, 12), (14, 18, 12), (10, 18, 12)))
    # --- light: the day down the shaft, the keep's lanterns on the wall, braziers the frost lit
    for (x, y, z, lv) in ((c, TOP - 1, c, 15), (8, TOP - 1, c, 15), (16, TOP - 1, c, 15), (c, TOP - 1, 8, 15),
                          (c, TOP - 1, 16, 15), (c, 19, c, 15), (c, 13, c, 15), (c, 7, c, 14)):
        r.glow(x, y, z, lv)
    for (x, y, z, side) in ((9, 3, 20, "south"), (15, 3, 20, "south"), (4, 3, 9, "west"), (20, 3, 9, "east"),
                            (20, 3, 15, "east"), (11, 7, 4, "north"), (4, 9, 13, "west")):
        wx, wz = r.wall_cell(x, y, z, side)
        r.on_wall("dgn2_lamp_wall", wx, y, wz, side, scale=1.2, level=15, dy=0.2)
    r.lamp("dgn2_brazier_cold", 8.5, 1, 17.5, 40.0, 15, 1.1)
    r.lamp("dgn2_brazier_cold", 17.5, 1, 17.5, 10.0, 15, 1.1)
    r.lamp("dgn2_brazier_cold", 9.5, RISE + 1, 19.5, 0.0, 15, 1.0)
    r.lamp("dgn2_brazier_cold", 15.5, RISE + 1, 19.5, 0.0, 15, 1.0)
    r.lamp("dgn2_brazier_cold", 20.5, _feet(r, 20, 12, 6), 12.5, 0.0, 15, 1.0)             # on the stair, over the door
    r.lamp("dgn2_brazier_cold", 17.5, _feet(r, 17, 6, 4), 6.5, 0.0, 15, 1.0)
    r.lamp("dgn2_brazier_cold", 5.5, _feet(r, 5, 8, 1), 8.5, 0.0, 15, 0.9)
    # --- the signaller, and who fell with the roof
    r.stand("dgn2_frozen_horn", 12, 18, y=RISE + 1, yaw=180.0, scale=1.15)
    r.on_wall("dgn2_banner", 12, RISE + 3, 20, "south", scale=1.6)
    r.on_wall("dgn2_shields", 12, 6, 4, "north", scale=1.4)
    fk.on_snow(r, "dgn2_snowed_man", 10, 13, sink=0.15, yaw=70.0, scale=1.25)
    fk.on_snow(r, "dgn2_snowed_man", 15, 14, sink=0.15, yaw=300.0, scale=1.1)
    fk.on_snow(r, "dgn2_ice_spikes", 12, 9, sink=0.2, yaw=40.0, scale=1.1)
    fk.on_snow(r, "dgn2_spear_stand", 9, 9, sink=0.3, yaw=20.0, scale=1.0)
    r.stand("dgn2_crates_frost", 7, 16, yaw=140.0, scale=1.1)
    r.stand("dgn2_brazier_dead", 16, 18, yaw=0.0, scale=1.0)
    r.stand("dgn2_locker", 14, 20, y=RISE + 1, yaw=180.0, scale=0.9)
    fk.fringe(r, ((9, 18), (15, 18), (12, 17)), y=6, scale=1.2)
    r.loot = (14, 19, RISE)
    for p in ((8, 15), (16, 15), (12, 17), (6, 12), (18, 12)):
        _pad(r, *p)
    for p in ((10, 11), (14, 12), (12, 14), (12, 8)):
        _pad(r, *p)
    r.pad(10, 19, RISE)
    r.views = [((12.5, 2.7, 21.5), (12.5, 9.0, 6.0)), ((4.5, 2.7, 12.5), (16.0, 10.0, 15.0)),
               ((9.5, RISE + 2.7, 18.8), (14.0, 4.0, 8.0)), ((16.5, 2.7, 15.5), (10.0, 14.0, 9.0))]
    return r.finish()


@room
def f2_cold_store():
    """Cold Store: the larder cut into the rock, the one low room of the keep: nine squat bays on four piers,
    casks along the walls, the meat on its hooks, the well in the middle. The well overflowed and froze: the
    floor is one sheet of ice from wall to wall, and the casks burst by their own."""
    r = fk.new("f2_cold_store", 25, 10, depth=3, cls="SMALL", title="Cold Store")
    S, c = r.S, r.c
    X, Y, Z = r.X, r.Y, r.Z
    lanes = ((3, 7), (10, 14), (17, 21))
    for (a1, a2) in lanes:
        r.carve(kit.hall(r, a1, 3, a2, 21, spring=3, rise=3, axis="z"))
        r.carve(kit.hall(r, 3, a1, 21, a2, spring=3, rise=3, axis="x"))
    r.carve(fk.pointed(r, "x", c - 2, c + 2, 2, 1, spring=3, rise=2))
    r.carve(fk.pointed(r, "x", c - 2, c + 2, S - 3, 1, spring=3, rise=2))
    r.carve(fk.pointed(r, "z", c - 2, c + 2, S - 3, 1, spring=3, rise=2))
    r.door("MINX")
    r.door("MAXX")
    r.door("MAXZ")
    floor, wall, ceil = r.line(F2)
    gaps = (8, 9, 15, 16)
    piers = np.isin(X, gaps) & np.isin(Z, gaps)
    fk.rock(r, wall & ((X <= 2) | (X >= 22) | (Z <= 2) | (Z >= 22)), ice=0.16)                 # the rock it was cut from
    fk.frame(r)
    kit.dado(r, F2, wall & piers, 1, 1)
    kit.paint(r, wall & piers & (Y == 3), F2["band"])
    kit.paint(r, ceil & (np.isin(X, gaps) | np.isin(Z, gaps)), F2["rib"])                 # the squat arches
    # --- the cold: the well's water over everything
    fk.pool(r, 12.0, 12.0, 10.6, 10.6, blue=0.5)
    fk.sheathe(r, wall | ceil, [(12, 2, 2, 3.4, 1.4), (4, 1, 20, 2.6), (20, 1, 4, 2.8), (9, 1, 15, 1.8)], seed=3)
    fk.icefall(r, 12, 3, "north", top=4, bottom=1, half=1, seed=2)
    fk.frost(r, wall | ceil, amount=0.3, seed=52, snow=False)
    for (x, z, blue) in ((11, 13, False), (13, 11, True), (13, 13, False)):
        r.set(x, 1, z, "blue_ice" if blue else "packed_ice")
    fk.dust(r, ((3, 3), (4, 3), (21, 21), (3, 21), (21, 3), (20, 21)))
    r.stand("dgn2_well", 12, 12, yaw=0.0, scale=1.45)
    r.block_prop(12, 1, 12)
    r.block_prop(12, 2, 12)
    for (x, z, n_) in ((5, 12, 1), (19, 12, 1), (12, 19, 1), (5, 5, 1), (19, 19, 1)):
        fk.fang(r, x, z, n_, scale=0.8)
    fk.fringe(r, ((8, 12), (16, 12), (12, 8), (12, 16), (5, 9), (19, 15)), scale=0.9)
    for (x, z, sc) in ((10, 14, 1.0), (14, 10, 0.8), (6, 18, 0.9), (18, 6, 1.1), (14, 14, 0.7)):
        r.stand("dgn2_ice_spikes", x, z, yaw=x * 31.0 + z * 17.0, scale=sc)
    # --- light: the keep's lanterns on the piers, two braziers the frost lit
    for (x, z, side) in ((7, 8, "east"), (9, 7, "south"), (17, 9, "west"), (15, 7, "south"), (7, 16, "east"),
                         (8, 17, "north"), (17, 15, "west"), (16, 17, "north")):
        r.on_wall("dgn2_lamp_wall", x, 2, z, side, scale=1.0, level=15, dy=0.1)
    r.lamp("dgn2_brazier_cold", 4.5, 1, 14.5, 20.0, 15, 1.0)
    r.lamp("dgn2_brazier_cold", 20.5, 1, 9.5, 60.0, 15, 1.0)
    r.lamp("dgn2_brazier_cold", 14.5, 1, 4.5, 40.0, 14, 0.9)
    # --- the stores
    for (x, z, yaw, sc) in ((4, 3, 0.0, 1.3), (6, 3, 20.0, 1.25), (10, 3, 350.0, 1.3), (14, 3, 10.0, 1.2),
                            (18, 3, 0.0, 1.3), (20, 3, 30.0, 1.25), (3, 5, 90.0, 1.2), (3, 7, 100.0, 1.3),
                            (21, 17, 270.0, 1.3), (21, 19, 250.0, 1.2), (18, 21, 180.0, 1.3), (6, 21, 170.0, 1.25)):
        r.stand("dgn2_cask", x, z, yaw=yaw, scale=sc)
    for (x, z, yaw) in ((5, 6, 0.0), (19, 5, 0.0), (5, 18, 90.0), (19, 18, 90.0)):
        top = r.roof(x, z)
        r.hang("dgn2_hooks", x + 0.5, top, z + 0.5, yaw=yaw, scale=1.15)
    r.stand("dgn2_crates_frost", 3, 20, yaw=120.0, scale=1.2)
    r.stand("dgn2_crates_frost", 21, 4, yaw=300.0, scale=1.2)
    r.stand("dgn2_table", 20, 13, yaw=90.0, scale=1.0)
    r.stand("dgn2_locker", 4, 10, yaw=90.0, scale=0.9)
    r.stand("dgn2_frozen_sit", 3, 17, yaw=90.0, scale=1.1, dx=-0.2)
    r.stand("dgn2_frozen_guard", 13, 14, yaw=200.0, scale=1.1)
    r.loot = (20, 5)
    for p in ((5, 5), (19, 19), (5, 19), (17, 5), (12, 6), (9, 12), (15, 12), (12, 17)):
        r.pad(*p)
    r.views = [((2.6, 2.6, 12.5), (20.0, 2.0, 12.5)), ((19.5, 2.6, 19.5), (6.0, 2.0, 6.0)),
               ((12.5, 2.6, 20.5), (12.5, 2.0, 4.0))]
    return r.finish()


@room
def f2_postern():
    """The Postern: the keep's sally port. The passage in from the north meets the one from the east; off the
    meeting the guard room, where the watch swore in under the colours (the shrine), and off the east passage
    the stair down to the small iron gate in the outer wall. The gate stands open on the white. The drift has
    come in over the sill, and the two men sent to shut it are still at the leaf."""
    r = fk.new("f2_postern", 25, 13, depth=7, cls="SMALL", title="The Postern")
    S, c = r.S, r.c
    X, Y, Z = r.X, r.Y, r.Z
    # --- air
    r.carve(kit.hall(r, 10, 2, 14, 14, spring=4, rise=3, axis="z", pointed=True, ribs=(7,)))     # in from the north
    r.carve(kit.hall(r, 10, 10, 22, 14, spring=4, rise=3, axis="x", pointed=True, ribs=(15, 21)))   # and the east
    r.carve(fk.cross(r, 3, 7, 8, 17, spring=4, rise=4))                                     # the guard room
    r.carve(fk.pointed(r, "x", c - 2, c + 2, 9, 1, spring=3, rise=2))
    r.carve(fk.pointed(r, "x", c - 2, c + 2, 2, 1, spring=4, rise=2))
    for z in range(15, 22):                                                               # the stair down
        f = min(0, 15 - z) if z <= 19 else -5
        r.carve(kit.hall(r, 16, z, 20, z, spring=f + 5, rise=3, axis="z", y0=f + 1, pointed=True))
    r.carve(fk.pointed(r, "z", 17, 19, 22, 1, spring=-2, rise=2, y0=-4))                    # the gate's arch
    r.carve(r.box(16, -4, 23, 20, 0, 23))                                                 # and what is outside
    r.door("MINZ")
    r.door("MAXX")
    r.door("MINX")
    floor, wall, ceil = r.line(F2)
    fk.frame(r)
    kit.dado(r, F2, wall, 1, 1)
    kit.band(r, wall & (Z <= 14), 4, F2["band"])
    fk.ribs(r, wall & (Z < 10), ceil & (Z < 10), (7,))
    fk.ribs(r, wall & (X > 14), ceil & (X > 14), (15, 21), axis="x")
    kit.paint(r, ceil & (X <= 8) & (np.abs(X - 5.5) == np.abs(Z - c) - 2.5) & (Y > 4), F2["rib"])
    kit.paint(r, floor & (Y == 0) & (((np.abs(X - c) <= 1) & (Z <= 13)) | ((np.abs(Z - c) <= 1) & (X >= 3))),
              F2["aisle"], 4.0)
    for z in range(15, 20):
        for x in range(16, 21):
            r.set(x, 15 - z, z, stair("stone_brick", "north"))
    out = (Z >= 23) & (X >= 15) & (X <= 21) & (Y <= 1) & (floor | wall | ceil)
    r.sub[out] = core.pick(r.w, F2["sky"], r.noise(2.0, 8))[out]
    r.sub[out & floor] = r.w.id(core.W.norm("snow_block"))
    for (x, y) in ((16, -2), (18, -1), (20, -2), (18, -3)):
        r.glow(x, y, 23, 15)
    # --- the gate: its leaf swung in, the snow over the sill
    for z in (19, 20, 21):
        for y in range(-4, 0):
            r.set(17, y, z, "iron_bars")
    fk.slope(r, 18.5, 23.0, -1.2, 8.0, 3.0, seed=2, keep_out=lambda x, z: z < 16)
    fk.sheathe(r, wall | ceil, [(21, -2, 20, 2.6, 1.6), (15, 2, 17, 2.0, 1.6)], seed=3)
    fk.frost(r, wall | ceil, [(18, 0, 21, 8.0), (5.5, 4, 7, 4.5)], amount=0.62)
    fk.frost(r, wall | ceil, amount=0.25, seed=58, snow=False)
    fk.dust(r, ((17, 14), (19, 13), (18, 12), (20, 14), (16, 13), (21, 12)))
    fk.fringe(r, ((18, 21), (17, 21), (19, 21)), y=-3, scale=1.0, along="x")
    fk.fang(r, 20, 17, 1, y=-1, scale=0.9)
    fk.on_snow(r, "dgn2_frozen_push", 16, 20, y=-4, sink=0.45, yaw=270.0, scale=1.1)
    fk.on_snow(r, "dgn2_frozen_push", 16, 21, y=-4, sink=0.6, yaw=270.0, scale=1.1, dz=-0.1)
    fk.on_snow(r, "dgn2_snowed_man", 19, 20, y=-4, sink=0.15, yaw=160.0, scale=1.2)
    # --- the oath stone under the colours
    fk.lancet(r, 5, 2, 7, "north", height=5, width=3, light=14)
    r.prop("dgn2_standard", 4.2, 1, 7.6, 20.0, 1.25)
    r.prop("dgn2_standard", 7.8, 1, 7.6, 340.0, 1.25)
    r.lamp("dgn2_brazier_cold", 3.5, 1, 9.5, 0.0, 15, 0.9)
    r.lamp("dgn2_brazier_cold", 8.5, 1, 8.5, 0.0, 15, 0.9)
    r.mark("shrine", 6, 1, 8)
    # --- the guard room and the passages
    r.stand("dgn2_table", 5, 15, yaw=90.0, scale=1.0)
    r.stand("dgn2_bench", 4, 16, yaw=0.0, scale=1.0, dx=0.5, dz=0.3)
    r.stand("dgn2_brazier_dead", 7, 14, yaw=0.0, scale=1.0)
    r.stand("dgn2_frozen_sit", 3, 14, yaw=90.0, scale=1.1, dx=-0.2)
    r.stand("dgn2_spear_stand", 8, 16, yaw=30.0, scale=1.0)
    r.on_wall("dgn2_rack_arms", 6, 1, 17, "south", scale=1.0)
    r.on_wall("dgn2_shields", 12, 3, 14, "south", scale=1.2)
    r.on_wall("dgn2_banner", 10, 3, 5, "west", scale=1.1)
    r.on_wall("dgn2_banner", 14, 3, 5, "east", scale=1.1)
    r.stand("dgn2_crates_frost", 20, 10, yaw=200.0, scale=1.0)
    r.stand("dgn2_frozen_guard", 16, 10, yaw=0.0, scale=1.1, dz=-0.1)
    r.stand("dgn2_locker", 10, 3, yaw=90.0, scale=0.9)
    # --- light
    r.pendant("dgn2_lamp_hang", c, c, drop=1, scale=1.6, level=15)
    r.pendant("dgn2_lamp_hang", 18, 18, drop=1, scale=1.6, level=15, y=-1)
    r.pendant("dgn2_lamp_hang", 5, 13, drop=2, scale=1.6, level=15)
    for (x, y, z, side) in ((10, 2, 4, "west"), (14, 2, 8, "east"), (18, 2, 10, "north"), (20, -2, 20, "east"),
                            (3, 2, 16, "west")):
        r.on_wall("dgn2_lamp_wall", x, y, z, side, scale=1.0, level=15, dy=0.3)
    r.loot = (19, 21, _feet(r, 19, 21, -4) - 1)
    for p in ((12, 7), (12, 12), (17, 12), (5, 11), (6, 15), (7, 12)):
        r.pad(*p)
    for p in ((18, 20), (19, 19)):
        _pad(r, p[0], p[1], -4)
    r.pad(18, 17, -2)
    r.views = [((12.5, 2.7, 3.5), (12.5, 2.0, 14.0)), ((18.5, 2.7, 12.5), (18.5, -3.0, 22.0)),
               ((7.5, 2.7, 15.5), (5.5, 3.0, 7.0)), ((19.5, 0.7, 17.5), (17.5, -3.0, 22.5))]
    return r.finish()


# ----------------------------------------------------------------------------------------------------- EXIT
@room
def f2_treasury():
    """The Treasury: the garrison's strongroom under the anchorage. A short nave; behind bars on both sides the
    pay chests in their bays; the dais in the middle where the party's reliquaries stand, each on its stone; the
    paymaster's table by the door, his chair empty. Untouched: nobody was left to pay. At the far end the stair
    goes down into the cold light: the way on."""
    r = fk.new("f2_treasury", 25, 15, depth=5, cls="EXIT", title="The Treasury")
    S, c = r.S, r.c
    X, Y, Z = r.X, r.Y, r.Z
    ribs = (8, 13)
    bays = (4, 9, 14)
    STONES = ((12, 10), (10, 8), (14, 8), (10, 12), (14, 12))
    r.carve(kit.hall(r, 7, 3, 17, 18, spring=6, rise=5, axis="z", pointed=True, ribs=ribs))
    for z0 in bays:
        r.carve(r.box(3, 1, z0, 5, 4, z0 + 2) | r.box(19, 1, z0, 21, 4, z0 + 2))
    r.carve(fk.arcade(r, "x", bays, 3, 6, 1, spring=3, rise=2))
    r.carve(fk.arcade(r, "x", bays, 3, 18, 1, spring=3, rise=2))
    dais = (np.hypot(X - 12, Z - 10) < 4.4) & (Y == 1)
    r.air &= ~dais
    r.carve(fk.pointed(r, "z", c - 2, c + 2, 19, 1, spring=4, rise=3))                      # the way on
    for z in (20, 21, 22, 23):
        r.carve(r.box(c - 2, min(1, 21 - z), z, c + 2, 5, z))
    r.door("MINZ", deep=3)
    floor, wall, ceil = r.line(F2)
    fk.frame(r)
    kit.dado(r, F2, wall, 1, 1)
    nave = (X >= 6) & (X <= 18) & (Z <= 19)
    kit.band(r, wall & nave, 6, F2["band"])
    fk.ribs(r, wall & nave, ceil & nave, ribs, y1=5)
    fk.ridge(r, ceil & (Y >= 10) & (Z <= 18))
    top = floor & (Y == 1) & (Z <= 18)
    d = np.hypot(X - 12, Z - 10)
    kit.paint(r, top & (d < 4.4), F2["aisle"], 4.0)
    kit.paint(r, top & (d >= 3.3) & (d < 4.4), F2["band"])
    kit.paint(r, floor & (Y == 0) & (np.abs(X - c) <= 1), F2["aisle"], 4.0)
    for x, z in STONES:
        r.set(x, 1, z, F2["cap"])
    for x in (11, 12, 13):
        r.set(x, 1, 5, stair("polished_diorite", "south"))
        r.set(x, 1, 15, stair("polished_diorite", "north"))
    for z in (20, 21, 22):
        for x in range(c - 2, c + 3):
            r.set(x, 20 - z, z, stair("stone_brick", "north"))
    kit.paint(r, (wall | ceil) & (Z == 19) & (np.abs(X - c) <= 3) & (Y >= 1), F2["trim"])
    r.set(c, 8, 19, F2["cap"])
    end = (Z == 24) & (np.abs(X - c) <= 2) & (Y >= -2) & (Y <= 4) & wall                     # the cold light below
    r.sub[end] = core.pick(r.w, [("blue_ice", 3), ("packed_ice", 2), ("white_concrete", 2)], r.noise(1.6, 9))[end]
    for (x, y) in ((c - 1, 0), (c + 1, 2), (c, -1)):
        r.glow(x, y, 23, 15)
    for x in (6, 18):                                                                     # the grilles
        kit.bars_air(r, x, 1, 4, x, 6, 16)
    fk.frost(r, wall | ceil, amount=0.38, seed=52)
    fk.frost(r, wall | ceil, [(12, 3, 21, 6.0)], amount=0.75, seed=53)
    fk.sheathe(r, wall | ceil, [(12, 5, 20, 2.6, 1.4)], seed=3)
    fk.dust(r, ((8, 4), (16, 17), (9, 16), (15, 4), (8, 12)))
    fk.fringe(r, ((11, 19), (13, 19)), scale=1.0, along="x")
    # --- light
    r.pendant("dgn2_lamp_hang", 12, 10, drop=3, scale=2.2, level=15, y=3)
    for z in ribs:
        r.on_wall("dgn2_lamp_wall", 8, 3, z, "west", scale=1.1, level=15, dy=0.3)
        r.on_wall("dgn2_lamp_wall", 16, 3, z, "east", scale=1.1, level=15, dy=0.3)
    for (x, z) in ((7, 4), (17, 4), (7, 17), (17, 17)):
        r.lamp("dgn2_brazier_cold", x + 0.5, 1, z + 0.5, 30.0 * x, 15, 1.0)
    for z0 in bays:
        r.glow(4, 3, z0 + 1, 10)
        r.glow(20, 3, z0 + 1, 10)
    # --- what is kept here
    for i, z0 in enumerate(bays):
        r.stand("dgn2_pay_chest", 4, z0 + 1, yaw=270.0, scale=1.3 if i != 1 else 1.15)
        r.stand("dgn2_pay_chest", 20, z0 + 1, yaw=90.0, scale=1.3 if i != 0 else 1.15)
    r.stand("dgn2_crates_frost", 3, 9, yaw=40.0, scale=0.9)
    r.stand("dgn2_crates_frost", 21, 16, yaw=220.0, scale=0.9)
    r.stand("dgn2_pay_chest", 3, 15, yaw=300.0, scale=0.9)
    r.stand("dgn2_pay_chest", 21, 5, yaw=60.0, scale=0.9)
    r.stand("dgn2_table", 8, 6, yaw=90.0, scale=1.0, dx=0.2)                                # the paymaster's
    r.stand("dgn2_chair", 7, 6, yaw=270.0, scale=1.0, dx=0.1)
    r.stand("dgn2_pay_chest", 8, 4, yaw=20.0, scale=1.0)
    r.stand("dgn2_standard", 9, 18, yaw=160.0, scale=1.3)
    r.stand("dgn2_standard", 15, 18, yaw=200.0, scale=1.3)
    r.on_wall("dgn2_banner", 10, 5, 3, "north", scale=1.4, slide=-1.0)
    r.on_wall("dgn2_banner", 14, 5, 3, "north", scale=1.4, slide=1.0)
    r.on_wall("dgn2_shields", 16, 4, 11, "east", scale=1.2)
    r.stand("dgn2_armour_stand", 16, 15, yaw=250.0, scale=1.1)
    r.stand("dgn2_armour_stand", 16, 6, yaw=290.0, scale=1.1)
    r.mark("reliquary", STONES[0][0] + 0.5, 2, STONES[0][1] + 0.5, 180.0)
    for x, z in STONES[1:]:
        r.mark("reliquary", x + 0.5, 2, z + 0.5, 180.0)
    r.mark("exit", c - 2, -1, 22, c + 2, 2, 23)
    r.views = [((12.5, 2.7, 2.6), (12.5, 3.0, 20.0)), ((12.5, 3.7, 14.5), (12.5, 0.0, 23.0)),
               ((9.5, 3.7, 13.5), (4.0, 2.0, 10.5))]
    return r.finish()
