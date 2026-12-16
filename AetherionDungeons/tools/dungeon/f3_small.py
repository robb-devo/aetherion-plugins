"""Floor 3, the Throne of Ashes: rooms, part small (the floor has no SMALL class: here go the Herald's Court, the arena and the Crown Vault). See floor3.py (the floor's story, look and the room list PLAN)
and f3_kit.py (the theme F3 and every helper)."""
import math

import numpy as np

import core
import kit
import f3_kit as k3
from f3_kit import F3
from kit import stair, slab

ROOMS = {}


def room(fn):
    ROOMS[fn.__name__] = fn
    return fn


def _yaw_to(x, z, tx, tz):
    """The yaw of something at (x, z) that faces (tx, tz)."""
    return math.degrees(math.atan2(-(tx - x), tz - z)) % 360.0


# ---------------------------------------------------------------------------------------------------- WARDEN
@room
def f3_heralds_court():
    """The Herald's Court: the forecourt of the throne, where whoever came before the Sovereign waited to be
    called. Stands for the orders of the court down both sides under their colonnades, the herald's rostrum on its
    round dais in the middle with a ring of ember bowls about it, and to the north the great doors. The court is
    still in its places, as ash, and the Cinder Herald still stands at the rostrum and calls who comes next."""
    r = k3.room("f3_heralds_court", 51, 24, depth=2, cls="WARDEN", title="The Herald's Court")
    S, c = r.S, r.c
    TOP = 16
    DZ = 21                                                             # the rostrum's dais, its middle (c, DZ)
    k3.coffered(r, 11, 4, 39, 46, top=TOP, pitch=4, ox=13, oz=5)         # the court
    for (x1, x2) in ((4, 10), (40, 46)):
        k3.coffered(r, x1, 6, x2, 44, top=9, pitch=4, ox=x1, oz=6)       # the colonnades over the stands
    hole = k3.fallen_roof(r, 34.0, 38.0, 4.0, TOP + 2, seed=5, rz=3.4, peak=2.0, lean=(0.8, 0.6))
    r.door("MINZ", deep=4)
    r.door("MAXZ", deep=4)
    r.door("MAXX", deep=4)
    floor, wall, ceil = k3.shell(r)
    k3.frame(r)
    k3.band(r, wall, 6)
    k3.band(r, wall & (r.X >= 11) & (r.X <= 39), TOP - 1)
    # the court's floor: rays of pale stone from the dais, a gilt ring, the way from the south doors to the north
    d = np.hypot(r.X - c, r.Z - DZ)
    ang = (np.degrees(np.arctan2(r.Z - DZ, r.X - c)) + 360.0) % 360.0
    court = floor & (r.Y == 0) & (r.X >= 11) & (r.X <= 39)
    kit.paint(r, court & (d > 5) & (d < 16) & ((ang % 30.0) < 3.0), F3["aisle"], 4.0)
    kit.paint(r, court & (np.abs(d - 9.0) < 0.5), F3["gilt"])
    kit.paint(r, court & (np.abs(r.X - c) <= 2) & ((r.Z >= DZ + 5) | (r.Z <= DZ - 5)), F3["aisle"], 4.0)
    # --- the colonnades: piers between the court and the stands
    for x in (10, 39):
        for z in (6, 12, 18, 30, 36, 42):
            k3.pier(r, x, z, 1, 9, w=2 if x == 39 else 1, band=True)
        k3.beam(r, x, 6, x, 44, 10)
    # --- the stands of the orders, three tiers up under the colonnades (the east ones cut for the side doors)
    for (z1, z2) in ((7, 43),):
        k3.dais(r, 4, z1, 9, z2, tiers=3, open=("east", "north", "south"))
    for (z1, z2) in ((7, 20), (30, 43)):
        k3.dais(r, 41, z1, 46, z2, tiers=3, open=("west", "north", "south"))
    # --- the rostrum's dais, the great doors
    k3.dais(r, c - 4, DZ - 4, c + 4, DZ + 4, tiers=1, edge=F3["gilt"])
    for z in range(DZ - 4, DZ + 5):
        for x in range(c - 4, c + 5):
            if math.hypot(x - c, z - DZ) > 4.6 and r.name(x, 1, z) != "air":
                r.clear(x, 1, z)                                        # round off its corners
    for (x, y) in [(c + dx, y) for dx in (-4, 4) for y in range(1, 11)] + [(c + dx, 11) for dx in range(-4, 5)]:
        if not r.is_air(x, y, 3):
            r.set(x, y, 3, F3["gilt"] if y == 11 and abs(x - c) in (0, 4) else F3["trim"])
    for x in range(c - 3, c + 4):
        for y in range(6, 11):
            if not r.is_air(x, y, 3):
                r.set(x, y, 3, F3["band"] if y in (6, 10) else "polished_blackstone_bricks")
    # the portal stands proud of the wall: two piers, the architrave over them, a stepped head with the gold boss
    for x in (c - 5, c + 4):
        k3.pier(r, x, 4, 1, 12, w=2, band=True)
    k3.beam(r, c - 5, 4, c + 5, 4, 13)
    k3.beam(r, c - 5, 5, c + 5, 5, 13)
    for x in range(c - 4, c + 5):
        r.set(x, 14, 4, stair(F3["stair_brick"], "south") if abs(x - c) > 1 else F3["band"])
    r.set(c, 15, 4, F3["cap"])
    for dx in (-1, 1):
        r.set(c + dx, 15, 4, stair(F3["stair"], "east" if dx < 0 else "west"))
    # --- marks, pads, loot
    r.mark("warden", c + 0.5, 2, DZ - 1 + 0.5, 0.0)
    for i in range(8):
        a = math.radians(22.5 + 45.0 * i)
        r.mark("herald_bowl", int(round(c + 7.0 * math.cos(a))), 1, int(round(DZ + 7.0 * math.sin(a))))
    r.loot = (c, DZ + 7)
    for p in ((17, 31), (33, 31), (20, 37), (16, 13), (34, 13), (c, 10), (16, 23), (34, 21)):
        r.pad(*p)
    for p in ((6, 14), (6, 34), (44, 14), (44, 36)):
        r.pad(p[0], p[1], 3)
    # --- the rostrum and the herald's place; the bowls round it
    r.stand("dgn3_rostrum", c, DZ, y=2, yaw=0.0, scale=1.6)
    r.block_prop(c, 2, DZ)
    for i in range(8):
        a = math.radians(22.5 + 45.0 * i)
        x, z = int(round(c + 7.0 * math.cos(a))), int(round(DZ + 7.0 * math.sin(a)))
        k3.bowl(r, x, z, level=13, scale=1.3)
    # --- the great doors' guardians, the court's banners
    r.stand("dgn3_statue_king", c - 8, 5, yaw=15.0, scale=1.4)
    r.stand("dgn3_statue_king_b", c + 8, 5, yaw=345.0, scale=1.4)
    for (x, z, side) in ((11, 3, "north"), (39, 3, "north"), (11, 47, "south"), (39, 47, "south")):
        r.on_wall("dgn3_banner", x, 7, z if z == 3 else 46, side, scale=2.2)
    for z in (12, 24, 36):
        r.on_wall("dgn3_banner", 4, 6, z, "west", scale=1.8)
    # --- the orders in their places on the stands; those waiting to be called, before the dais
    for (x, z, y) in ((5, 10, 4), (5, 16, 4), (5, 26, 4), (5, 38, 4), (8, 21, 3), (8, 32, 3), (45, 11, 4),
                      (45, 17, 4), (45, 34, 4), (45, 40, 4), (42, 14, 3), (42, 37, 3)):
        h = core.hash01(x, 5, z, r.seed)
        name = "dgn3_ash_stand" if h < 0.6 else ("dgn3_ash_kneel" if h < 0.85 else "dgn3_ash_heap")
        r.stand(name, x, z, y=y, yaw=_yaw_to(x, z, c, DZ), scale=1.0)
    for i, z in enumerate((33, 35, 37, 39, 41)):
        r.stand("dgn3_ash_wait", c - 1 + (i % 2), z, yaw=180.0, scale=1.0)   # the line to the dais
    r.stand("dgn3_bench", 15, 40, yaw=90.0, scale=1.0)
    r.stand("dgn3_bench", 35, 9, yaw=270.0, scale=1.0)
    r.stand("dgn3_beam_fallen", 31, 36, yaw=40.0, scale=1.6)
    # --- light: chandeliers over the court, sconces on the colonnades' piers, the stands' own bowls
    for (x, z) in ((18, 10), (32, 10), (18, 32), (c, 42)):
        k3.chandelier(r, x, z, drop=6, level=14, scale=2.4)
    for z in (9, 15, 33, 39):
        k3.sconce(r, 11, 4, z, "west", level=11)
        k3.sconce(r, 38, 4, z, "east", level=11)
    for (x, z) in ((8, 8), (8, 42), (42, 8), (42, 42), (8, 24), (44, 27), (35, 29), (21, 34), (29, 34), (c - 3, 6),
                   (c + 3, 6)):
        k3.bowl(r, x, z, y=r.ground(x, z, 8) or 1, level=12, scale=1.0)
    for (x, z, side) in ((4, 30, "west"), (46, 30, "east"), (46, 14, "east"), (46, 36, "east"), (14, 46, "south"),
                         (36, 46, "south"), (14, 4, "north"), (36, 4, "north")):
        k3.sconce(r, x, 3 if x not in (4, 46) else 6, z, side, level=11)
    k3.seam(r, 20, 30, yaw=30.0, scale=2.2, level=9)
    k3.seam(r, 31, 14, yaw=120.0, scale=2.2, level=9)
    # --- the fire's work, the ash
    drop = hole
    drop()
    k3.scorch(r, floor | wall | ceil, 34, 38, 8.0, top=16, seed=3)
    k3.scorch(r, floor | wall | ceil, c, DZ, 6.0, top=8, seed=4)
    k3.slag(r, c - 4, 2, 2, 10, seed=1)
    k3.slag(r, c + 4, 2, 2, 10, seed=2)
    k3.ash(r, 34.0, 38.0, 4.0, peak=1.4, seed=6, climb=3)
    k3.ash(r, 6.0, 44.0, 2.4, peak=1.2, seed=7, y0=4, climb=0)
    k3.ash_film(r, 11, 4, 39, 46, share=0.35, seed=8)
    k3.ash_film(r, 4, 6, 46, 44, share=0.4, seed=9, y0=2, climb=2)
    r.views = [((c + 0.5, 2.8, 47.0), (c + 0.5, 4.0, 8.0)), ((c + 0.5, 3.6, DZ - 2.5), (c + 0.5, 2.0, 46.0)),
               ((44.5, 5.7, 40.5), (18.0, 2.0, 14.0)), ((c + 0.5, 2.7, 6.5), (c + 0.5, 5.0, 40.0)),
               ((15.5, 2.7, 28.5), (c + 0.5, 6.0, 3.0))]
    return r.finish()
