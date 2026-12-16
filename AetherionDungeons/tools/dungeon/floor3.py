"""Floor 3, the Throne of Ashes: the rooms.

The old court itself, sunk to the island's root with everything in it. It burnt, and it went on burning: the fire
never quite went out, it only ran out of things to eat. Under a void sky the court still holds session, in ash
and ember: the guests at the feast, the council at its table, the kings in their gallery with every face struck
off. Nobody here was spared and nobody left.

Look: wide and burnt. Black court masonry (polished blackstone brick, chiselled bands, what is left of the
gilding), chequered floors under pale ash, flat coffered ceilings on square piers with flared capitals; roofs
that fell, and the void through every breach. No flame anywhere: the light is ember, in gilt bowls, sconces,
chandeliers and the cracks of the floor, warm and low, and black beyond it.

Every room tells what the fire did there. The theme F3 and all helpers are in f3_kit.py; the full room list of
the floor is PLAN below (who builds what, so nothing overlaps).
"""
import math

import numpy as np

import core
import kit
import f3_kit as k3
from f3_kit import F3
from kit import stair, slab

NAME = "The Throne of Ashes"
PAR_SECONDS = 1320
ROOMS = {}


def room(fn):
    ROOMS[fn.__name__] = fn
    return fn


# ---------------------------------------------------------------------------------------------------- LOBBY
@room
def f3_ash_stair():
    """The Ash Stair: the great stair of the court, the way everybody came who ever came before the throne. The
    party arrives on its head; behind them the upper flight is choked with what fell. The west of the roof is
    down and the void stands over the landing; ash has run down the steps like water. Footprints go down through
    it, a dozen pairs, and end at the foot of the stair, where the ones who made them still are."""
    r = k3.room("f3_ash_stair", 31, 23, depth=2, cls="LOBBY", title="The Ash Stair")
    S, c = r.S, r.c
    TOP = 14
    k3.coffered(r, 3, 4, 27, 28, top=TOP, pitch=4, ox=3, oz=6)
    # the stair's own mass stays rock: head (feet 9), upper flight, landing (feet 5), lower flight
    mass = r.box(9, 1, 4, 21, 8, 8) | r.box(9, 1, 13, 21, 4, 16)
    for i, z in enumerate((9, 10, 11, 12)):
        mass |= r.box(10, 1, z, 20, 7 - i, z)
    for i, z in enumerate((17, 18, 19)):
        mass |= r.box(10, 1, z, 20, 3 - i, z)
    r.air &= ~mass
    r.carve(r.box(12, 9, 1, 18, 13, 3))                               # the flight they came down by
    for x, zs in ((2, ((5, 8), (13, 17), (23, 26))), (28, ((5, 8), (23, 26)))):
        for z1, z2 in zs:
            r.carve(r.box(x, 1, z1, x, 7, z2))                        # bays in the side walls
    r.carve(r.box(7, 1, 5, 8, 4, 7) | r.box(22, 1, 5, 23, 4, 7))      # a king under each end of the stair head
    r.air &= ~(r.box(7, 1, 4, 8, 14, 4) | r.box(22, 1, 4, 23, 14, 4))
    drop = k3.fallen_roof(r, 11.0, 13.0, 3.6, TOP + 1, seed=2, rz=4.6, peak=2.6, lean=(-1.0, 0.5), climb=9)
    r.door("MAXZ", deep=3)
    r.door("MAXX", deep=4)
    floor, wall, ceil = k3.shell(r)
    k3.frame(r)
    k3.band(r, wall, 5)
    k3.band(r, wall, 10)
    k3.pilasters(r, wall & ((r.X <= 3) | (r.X >= 27)), zs=(4, 9, 12, 18, 22, 27), y1=1, y2=TOP)
    kit.paint(r, floor & (r.Y == 0) & (r.X >= 13) & (r.X <= 17) & (r.Z >= 21), F3["aisle"], 4.0)
    kit.paint(r, floor & np.isin(r.Y, (4, 8)) & (r.X >= 13) & (r.X <= 17), F3["aisle"], 4.0)
    kit.paint(r, floor & (r.Y == 0) & np.isin(r.X, (12, 18)) & (r.Z >= 21) & (r.Z % 2 == 0), F3["gilt"])
    kit.paint(r, wall & (r.Z == 3) & (r.Y >= 9) & (r.X >= 11) & (r.X <= 19) & ((r.X == 11) | (r.X == 19) | (r.Y == 14)),
              F3["band"])                                               # the arch of the upper flight
    # --- the stair
    k3.steps(r, 11, 1, 20, "north", 4, width=9)
    k3.steps(r, 11, 5, 12, "north", 4, width=9)
    k3.steps(r, 12, 9, 3, "north", 3, width=7)
    k3.steps(r, 13, 1, 20, "north", 4, width=5, mat="polished_deepslate")      # the runner down its middle
    k3.steps(r, 13, 5, 12, "north", 4, width=5, mat="polished_deepslate")
    for x in (10, 20):                                                # the cheeks, stepping down with the flights
        for i, z in enumerate((9, 10, 11, 12)):
            r.set(x, 8 - i, z, "polished_blackstone")
            r.set(x, 9 - i, z, "polished_blackstone_brick_wall")
        for i, z in enumerate((17, 18, 19, 20)):
            r.set(x, 4 - i, z, "polished_blackstone")
            r.set(x, 5 - i, z, "polished_blackstone_brick_wall")
        r.fill(x, 1, 21, x, 2, 21, "polished_blackstone")             # newels at the stair's foot
        r.fill(x, 5, 16, x, 5, 16, "polished_blackstone")
    for x in (9, 21):                                                 # parapets of the head and the landing
        for z in range(5, 9):
            r.set(x, 9, z, "polished_blackstone_brick_wall")
        for z in range(13, 17):
            r.set(x, 5, z, "polished_blackstone_brick_wall")
    for x in (9, 10, 20, 21):
        r.set(x, 9, 8, "polished_blackstone" if x in (10, 20) else "polished_blackstone_brick_wall")
    for x in (9, 21):
        r.set(x, 5, 16, "polished_blackstone_brick_wall")
    # --- piers: the south-west one is whole, the north-west one went with the roof
    k3.pier(r, 7, 20, 1, TOP, w=2, band=True)
    k3.pier(r, 22, 20, 1, TOP, w=2, band=True)
    k3.pier(r, 22, 10, 1, TOP, w=2, band=True)
    k3.pier(r, 7, 10, 1, TOP, w=2, broken=5)
    drop()
    k3.heap(r, 15.0, 1.0, 4.2, 5.2, y0=9, seed=5, climb=4)            # the upper flight, choked
    k3.heap(r, 6.0, 12.5, 3.4, 2.6, seed=6)
    burnt = k3.scorch(r, floor | wall | ceil, 5, 14, 7.0, top=11, seed=3)
    k3.slag(r, 2, 15, 1, 6, seed=1, pool=(4, 16))
    k3.slag(r, 28, 6, 2, 7, seed=2)
    # --- marks
    r.mark("spawn", 15.5, 9, 6.5, 0.0)
    r.mark("warden", 15.5, 1, 26.5, 180.0)
    # --- light: ember bowls on the stair's newels and its head, sconces round the hall, one chandelier still up
    k3.bowl(r, 10, 21, y=3, level=13)
    k3.bowl(r, 20, 21, y=3, level=13)
    k3.bowl(r, 20, 16, y=6, level=12, scale=1.1)
    k3.bowl(r, 11, 5, y=9, level=12)
    k3.bowl(r, 19, 5, y=9, level=12)
    k3.chandelier(r, 19, 14, drop=4, level=14, scale=2.2, y=5)
    r.lamp("dgn3_chandelier_fallen", 5.5, 1, 20.5, 30.0, 9, 1.8)
    for (x, y, z, side, lv) in ((24, 3, 20, "west", 11), (24, 3, 11, "west", 11), (6, 3, 21, "east", 10),
                                (3, 3, 27, "west", 9), (27, 3, 27, "east", 9), (27, 3, 9, "east", 10),
                                (11, 3, 28, "south", 11), (19, 3, 28, "south", 11), (3, 3, 4, "north", 10),
                                (27, 3, 4, "north", 10), (21, 7, 22, "south", 10)):
        k3.sconce(r, x, y, z, side, level=lv)
    k3.seam(r, 4, 9, yaw=70.0, scale=2.4, level=8)
    k3.seam(r, 6, 25, yaw=15.0, scale=2.0, level=8)
    # --- the kings under the stair head, the court's banners, what came down
    r.stand("dgn3_statue_king", 7, 6, yaw=90.0, scale=1.0, dx=0.4)
    r.stand("dgn3_statue_king_b", 23, 6, yaw=270.0, scale=1.0, dx=-0.4)
    r.on_wall("dgn3_banner", 28, 5, 24, "east", scale=1.8)
    r.on_wall("dgn3_banner", 28, 5, 25, "east", scale=1.8, slide=0.5)
    r.on_wall("dgn3_banner", 2, 5, 25, "west", scale=1.8)
    r.on_wall("dgn3_banner", 10, 12, 4, "north", scale=2.2)            # the court's colours over the stair head
    r.on_wall("dgn3_banner", 20, 12, 4, "north", scale=2.2)
    r.stand("dgn3_ash_kneel", 13, 6, y=9, yaw=180.0)                    # one who turned back, too late
    r.stand("dgn3_ash_heap", 12, 15, y=5, yaw=40.0, scale=1.4)
    r.stand("dgn3_ash_heap", 16, 21, yaw=120.0, scale=1.3, dz=-0.3)
    r.stand("dgn3_beam_fallen", 5, 16, yaw=250.0, scale=1.5)
    r.stand("dgn3_beam_fallen", 13, 14, y=5, yaw=20.0, scale=1.3)
    r.stand("dgn3_slag", 4, 17, yaw=40.0, scale=1.3)
    r.stand("dgn3_chips", 24, 7, yaw=120.0)
    # --- those who came before: their steps down the stair, and where the steps end
    for (x, y, z, yaw, dx) in ((16, 9, 7, 0.0, 0.2), (17, 9, 8, 350.0, -0.1), (14, 9, 8, 10.0, 0.0),
                               (17, 5, 13, 0.0, 0.0), (16, 5, 15, 20.0, 0.2), (18, 5, 16, 350.0, -0.2),
                               (17, 1, 21, 10.0, 0.0), (15, 1, 22, 0.0, 0.3), (18, 1, 23, 340.0, 0.0),
                               (14, 1, 21, 20.0, -0.2), (16, 1, 23, 0.0, 0.1)):
        r.stand("dgn3_footprints", x, z, y=y, yaw=yaw, dx=dx)
    r.stand("dgn3_ash_kneel", 15, 24, yaw=0.0, scale=1.1)
    r.stand("dgn3_ash_stand", 17, 24, yaw=340.0, scale=1.05, dx=0.2)
    r.stand("dgn3_ash_kneel", 13, 23, yaw=30.0, scale=1.0)
    r.stand("dgn3_ash_stand", 18, 22, yaw=20.0, scale=1.0, dz=0.3)
    r.stand("dgn3_ash_heap", 14, 25, yaw=70.0, scale=1.2)
    r.stand("dgn3_ash_heap", 12, 22, yaw=200.0, scale=1.0)
    r.stand("dgn3_ash_stand", 25, 14, yaw=90.0, scale=1.0)             # one who turned for the side door
    # --- ash: down the stair from the breach, drifted in the bays, a film on every floor
    k3.ash(r, 12.0, 11.0, 4.5, peak=1.8, seed=7, y0=1, climb=9)
    k3.ash(r, 12.5, 18.5, 3.2, peak=1.3, seed=8, y0=1, climb=5)
    k3.ash(r, 4.0, 6.0, 3.4, peak=2.0, seed=9)
    k3.ash(r, 26.5, 25.5, 2.8, peak=1.5, seed=10)
    k3.ash(r, 15.0, 2.5, 3.5, peak=1.4, seed=11, y0=9)
    k3.ash_film(r, 3, 4, 27, 28, share=0.5, seed=12)
    k3.ash_film(r, 9, 4, 21, 8, share=0.55, seed=13, y0=9)
    k3.ash_film(r, 9, 13, 21, 16, share=0.6, seed=14, y0=5)
    r.views = [((15.5, 3.2, 28.2), (14.0, 7.0, 8.0)), ((15.5, 10.7, 5.2), (15.5, 3.0, 24.0)),
               ((25.5, 2.7, 26.5), (10.0, 8.0, 10.0)), ((4.5, 2.7, 26.0), (16.0, 6.0, 12.0))]
    return r.finish()


# ---------------------------------------------------------------------------------------------------- MEDIUM
@room
def f3_gallery_of_kings():
    """Gallery of Kings: the old line in dark stone down both sides of a nave, the first of them twice life size
    in the apse. In the Year of Silence the council sent masons with chisels: every face is struck off, every
    name plate scored through, the chips still lie where they fell. Then the fire came up the east aisle, the
    crowns' gold ran down the plinths, and the nave's roof let go over the last king's statue: the one they had
    already pulled down."""
    r = k3.room("f3_gallery_of_kings", 31, 20, depth=2, cls="MEDIUM", title="Gallery of Kings")
    S, c = r.S, r.c
    TOP = 11
    piers = (4, 8, 12, 18, 22, 26)
    k3.coffered(r, 10, 3, 20, 28, top=TOP, pitch=4, ox=11, oz=3)        # the nave
    r.carve(kit.dome(r, 15.5, 6.5, 5.6, spring=7, rise=5))              # the apse
    for x1, x2 in ((4, 8), (22, 26)):
        k3.coffered(r, x1, 5, x2, 25, top=5, pitch=4, ox=x1, oz=5)      # the aisles, low
    for x in (9, 21):
        for z1, z2 in ((5, 7), (9, 11), (13, 17), (19, 21), (23, 25)):
            r.carve(r.box(x, 1, z1, x, 5, z2))                          # the colonnades' bays
    for x in (3, 27):
        for z in (6, 10, 20, 24):
            r.carve(r.box(x, 2, z, x, 4, z))                            # a niche for a head in every bay
    drop = k3.fallen_roof(r, 17.5, 21.0, 3.0, TOP + 1, seed=4, rz=3.8, peak=2.0, lean=(1.0, 0.0))
    r.door("MAXZ", deep=3)
    r.door("MINX", deep=4)
    r.door("MAXX", deep=4)
    floor, wall, ceil = k3.shell(r)
    k3.frame(r)
    k3.band(r, wall & (r.X >= 9) & (r.X <= 21), 6)
    k3.band(r, wall & (r.X >= 9) & (r.X <= 21), 7, F3["trim"])
    k3.pilasters(r, wall & ((r.X == 9) | (r.X == 21)), zs=piers, y1=1, y2=TOP)
    kit.paint(r, floor & (r.Y == 0) & (r.X >= 13) & (r.X <= 17) & (r.Z >= 9), F3["aisle"], 4.0)
    kit.paint(r, floor & (r.Y == 0) & np.isin(r.X, (12, 18)) & (r.Z >= 9) & (r.Z % 2 == 1), F3["gilt"])
    for x in (9, 21):                                                   # capitals under the architrave
        for z in piers:
            r.set(x, 5, z, F3["gilt"])
            for dz in (-1, 1):
                if r.is_air(x, 5, z + dz):
                    r.set(x, 5, z + dz, stair(F3["stair"], "north" if dz > 0 else "south", top=True))
    # the first king's dais in the apse
    k3.dais(r, 12, 1, 19, 7, tiers=2, open=("south", "west", "east"), edge=F3["gilt"])
    # --- pads, loot
    r.loot = (15, 10)
    for p in ((12, 12), (18, 12), (15, 15), (12, 17), (19, 15), (14, 24), (6, 8), (6, 22), (24, 8), (24, 22),
              (6, 15), (24, 16)):
        r.pad(*p)
    # --- the fire's work
    k3.free(r, (20, 18), (19, 23), (20, 23), (20, 24), (19, 24), (14, 20), (15, 20), (13, 22), (13, 23), (15, 26),
            (15, 19), (16, 19))
    drop()
    burnt = k3.scorch(r, floor | wall | ceil, 25, 12, 6.5, top=7, seed=5)
    k3.scorch(r, floor | wall | ceil, 17, 21, 5.0, top=12, seed=6)
    for z in (9, 11, 13, 21):
        k3.slag(r, 27, z, 1, 5, seed=z, pool=(26, z) if z in (11, 21) else None)
    # --- light
    k3.bowl(r, 11, 8, level=13)
    k3.bowl(r, 19, 8, level=13)
    k3.bowl(r, 12, 27, level=12)
    k3.bowl(r, 18, 27, level=12)
    k3.bowl(r, 9, 13, level=12, scale=1.1)
    k3.bowl(r, 21, 17, level=12, scale=1.1)
    k3.chandelier(r, 15, 13, drop=3, level=14, scale=2.2)
    r.lamp("dgn3_chandelier_fallen", 14.5, 1, 20.5, 60.0, 9, 1.7)
    for z in (4, 12, 22):
        k3.sconce(r, 10, 4, z, "west", level=11)
    for z in (8, 18, 26):
        k3.sconce(r, 20, 4, z, "east", level=11)
    for (x, z, side) in ((4, 8, "west"), (4, 22, "west"), (26, 8, "east"), (26, 22, "east"), (6, 5, "north"),
                         (24, 25, "south"), (6, 25, "south"), (24, 5, "north")):
        k3.sconce(r, x, 3, z, side, level=10)
    k3.seam(r, 24, 12, yaw=80.0, scale=2.4, level=9)
    k3.seam(r, 23, 18, yaw=10.0, scale=2.0, level=8)
    k3.seam(r, 15, 19, yaw=140.0, scale=2.6, level=9)
    k3.bowl(r, 13, 6, y=3, level=13, scale=1.1)                         # the first king, lit from his feet
    k3.bowl(r, 18, 6, y=3, level=13, scale=1.1)
    # --- the kings: the first in the apse, eight down the nave before the piers, heads in the aisles' niches
    r.stand("dgn3_statue_king", 15, 4, y=3, yaw=0.0, scale=2.3, dx=0.0)
    kings = ((10, 8, "dgn3_statue_king"), (10, 12, "dgn3_statue_king_b"), (10, 18, "dgn3_statue_king"),
             (10, 22, "dgn3_statue_king_b"), (20, 8, "dgn3_statue_king_b"), (20, 12, "dgn3_statue_king"),
             (20, 18, "dgn3_statue_king_b"))
    for x, z, name in kings:
        r.stand(name, x, z, yaw=270.0 if x == 10 else 90.0, scale=1.0)
    r.stand("dgn3_statue_broken", 19, 23, yaw=250.0, scale=1.0)
    for i, (x, z) in enumerate(((3, 6), (3, 10), (3, 20), (3, 24), (27, 6), (27, 10), (27, 20), (27, 24))):
        if i != 5:
            r.stand("dgn3_bust", x, z, y=2, yaw=270.0 if x == 3 else 90.0, scale=0.95,
                    dx=0.2 if x == 3 else -0.2)
    for (x, z, yaw, sc) in ((11, 9, 20.0, 1.0), (11, 18, 200.0, 0.9), (19, 12, 120.0, 1.0), (19, 9, 300.0, 0.9),
                            (14, 9, 40.0, 1.2), (4, 10, 80.0, 0.9), (26, 10, 150.0, 1.0)):
        r.stand("dgn3_chips", x, z, yaw=yaw, scale=sc)
    r.stand("dgn3_ash_kneel", 15, 11, yaw=180.0, scale=1.1)             # one who still knelt to him
    r.stand("dgn3_ash_stand", 25, 14, yaw=300.0)
    r.stand("dgn3_ash_stand", 23, 10, yaw=40.0, scale=0.95)
    r.on_wall("dgn3_banner", 20, 8, 15, "east", scale=1.7)
    r.on_wall("dgn3_banner", 10, 8, 15, "west", scale=1.7)
    r.stand("dgn3_beam_fallen", 13, 22, yaw=290.0, scale=1.5)
    r.stand("dgn3_slag", 25, 11, yaw=30.0, scale=1.2)
    r.stand("dgn3_slag", 25, 21, yaw=110.0, scale=1.1)
    # --- ash
    k3.ash(r, 17.0, 21.0, 4.6, peak=1.5, seed=7)
    k3.ash(r, 25.5, 7.0, 3.0, peak=1.7, seed=8)
    k3.ash(r, 5.0, 24.0, 2.6, peak=1.2, seed=9)
    k3.ash_film(r, 4, 3, 26, 28, share=0.3, seed=10)
    r.views = [((15.5, 2.7, 27.5), (15.5, 5.5, 6.0)), ((12.5, 2.7, 10.5), (20.0, 4.0, 24.0)),
               ((24.5, 2.6, 23.5), (22.0, 3.0, 8.0)), ((15.5, 6.0, 9.0), (16.5, 9.0, 22.0))]
    return r.finish()


# ---------------------------------------------------------------------------------------------------- LARGE
def _yaw_to(x, z, tx, tz):
    """The yaw of something at (x, z) that faces (tx, tz)."""
    return math.degrees(math.atan2(-(tx - x), tz - z)) % 360.0


@room
def f3_banquet():
    """The Banquet: the feast burnt where it stood. Two rows of court tables down a hall of piers, the plate
    still laid, the guests still in their chairs: ash, every one, bowed over what they were eating. The high
    seat on the dais is the only one pushed back and empty. The south end of the roof is down across the tables'
    ends and the void stands over it."""
    r = k3.room("f3_banquet", 41, 22, depth=2, cls="LARGE", title="The Banquet")
    S, c = r.S, r.c
    TOP = 13
    k3.coffered(r, 8, 4, 32, 36, top=TOP, pitch=4, ox=8, oz=4)
    r.carve(r.box(14, 1, 1, 26, 8, 3))                                  # the recess behind the high table
    for x1, x2 in ((3, 7), (33, 37)):
        r.carve(r.box(x1, 1, 16, x2, 6, 24))                            # a vestibule inside each side door
    drop = k3.fallen_roof(r, 14.5, 30.5, 6.0, TOP + 1, seed=3, rz=4.6, peak=3.4, lean=(-0.6, 0.6))
    k3.breach_wall(r, "west", 31, 7, 2, 6, depth=4, seed=9)             # and the wall beside it: the void, level
    r.door("MAXZ", deep=5)
    r.door("MINX", deep=4)
    r.door("MAXX", deep=4)
    floor, wall, ceil = k3.shell(r)
    k3.frame(r)
    k3.band(r, wall, 5)
    k3.band(r, wall & (r.X >= 8) & (r.X <= 32), 9)
    k3.pilasters(r, wall & ((r.X <= 8) | (r.X >= 32) | (r.Z <= 4) | (r.Z >= 36)), xs=(12, 28),
                 zs=(8, 9, 16, 24, 25, 32, 33), y1=1, y2=TOP)
    kit.paint(r, floor & (r.Y == 0) & (r.X >= 18) & (r.X <= 22) & (r.Z >= 9), F3["aisle"], 4.0)
    kit.paint(r, floor & (r.Y == 0) & np.isin(r.X, (14, 18, 22, 26)) & (r.Z >= 9) & (r.Z <= 34) & (r.Z % 2 == 1),
              F3["gilt"])                                               # gilt studs along the tables' rows
    k3.dais(r, 13, 1, 27, 8, tiers=2, open=("south", "west", "east"), edge=F3["gilt"])
    # --- piers: two rows of four; the south-west one went with the roof, its neighbour is a stump
    for z in (8, 16, 24, 32):
        k3.pier(r, 28, z, 1, TOP, w=2, band=True)
        if z < 24:
            k3.pier(r, 11, z, 1, TOP, w=2, band=True)
    k3.pier(r, 11, 24, 1, TOP, w=2, broken=6)
    k3.pier(r, 11, 32, 1, TOP, w=2, broken=2)
    # --- pads, loot
    r.loot = (20, 11)
    for p in ((20, 14), (20, 19), (20, 24), (21, 29), (9, 11), (9, 20), (31, 11), (31, 20), (31, 28), (18, 10),
              (22, 10), (26, 31), (9, 14)):
        r.pad(*p)
    # --- the fire's work
    k3.free(r, *[(x, z) for x in range(18, 23) for z in range(27, 41)])  # the way in from the south stays open
    k3.free(r, *[(x, z) for x in (15, 16, 17, 23, 24, 25) for z in range(9, 31)])
    drop()
    k3.scorch(r, floor | wall | ceil, 14, 30, 8.0, top=14, seed=4)
    k3.scorch(r, floor | wall, 24, 18, 4.5, top=6, seed=5)
    k3.scorch(r, floor | wall | ceil, 20, 3, 5.0, top=9, seed=6)
    for x in (8, 32):
        for z in (12, 20, 28):
            k3.slag(r, x if x == 8 else 32, z, 1, 6, seed=z + x)
    k3.slag(r, 7, 12, 1, 8, seed=1, pool=(8, 12))
    k3.slag(r, 33, 28, 1, 8, seed=2, pool=(32, 28))
    # --- light: two chandeliers still up, one down; bowls at the dais and the doors; sconces on the piers
    k3.chandelier(r, 20, 12, drop=4, level=14, scale=2.4)
    k3.chandelier(r, 20, 21, drop=4, level=14, scale=2.4)
    r.lamp("dgn3_chandelier_fallen", 20.5, 1, 27.5, 20.0, 10, 2.0)
    for (x, z, y) in ((14, 9, 1), (26, 9, 1), (18, 35, 1), (22, 35, 1), (9, 17, 1), (31, 23, 1), (9, 6, 1),
                      (31, 6, 1), (15, 2, 3), (25, 2, 3), (31, 34, 1)):
        k3.bowl(r, x, z, y=y, level=13 if y == 1 else 12)
    for z in (8, 16, 24, 32):
        k3.sconce(r, 27, 4, z, "east", level=11)
        k3.sconce(r, 30, 4, z + 1, "west", level=10)
        if z < 24:
            k3.sconce(r, 13, 4, z + 1, "west", level=11)
            k3.sconce(r, 10, 4, z, "east", level=10)
    for (x, z, side) in ((5, 16, "north"), (5, 24, "south"), (35, 16, "north"), (35, 24, "south")):
        k3.sconce(r, x, 3, z, side, level=11)
    k3.seam(r, 24, 19, yaw=80.0, scale=2.6, level=9)
    k3.seam(r, 16, 26, yaw=30.0, scale=2.4, level=9)
    k3.seam(r, 10, 27, yaw=120.0, scale=2.2, level=8)
    # --- the feast: two rows of tables, the guests still seated
    kinds = ("dgn3_chair_ash", "dgn3_chair_ash", "dgn3_chair", "dgn3_chair_ash", "dgn3_chair_fallen", "dgn3_chair_ash")
    for row, x in enumerate((16, 24)):
        for i, z in enumerate((11, 15, 19, 23, 27)):
            broken = (row == 0 and i >= 3) or (row == 1 and i == 2)
            if row == 0 and i == 4:
                continue                                                # under the roof
            r.stand("dgn3_table_broken" if broken else "dgn3_table_long", x, z, yaw=90.0, scale=1.0)
            for k, (dx, dzs) in enumerate(((-1, (-1, 1)), (1, (-1, 1)))):
                for dz in dzs:
                    h = core.hash01(x + dx, 5, z + dz, r.seed)
                    if h < 0.14:
                        continue
                    kind = kinds[int(h * 97) % len(kinds)]
                    yaw = 270.0 if dx < 0 else 90.0
                    if kind == "dgn3_chair_fallen":
                        r.stand(kind, x + dx, z + dz, yaw=yaw + 180.0 + 40.0 * (h - 0.5), dx=0.35 * dx)
                    else:
                        r.stand(kind, x + dx, z + dz, yaw=yaw + 16.0 * (h - 0.5), dx=-0.12 * dx, dz=-0.2 * dz)
    # the high table: the court's own, and the one seat nobody is in
    for x in (16, 20, 24):
        r.stand("dgn3_table_long", x, 6, y=3, yaw=0.0, scale=1.25, dx=0.5 if x == 24 else (-0.5 if x == 16 else 0.0))
    for x in (15, 17, 23, 25):
        r.stand("dgn3_chair_ash", x, 4, y=3, yaw=0.0, scale=1.1, dz=0.3)
    r.stand("dgn3_chair_fallen", 20, 3, y=3, yaw=180.0, scale=1.35)
    r.stand("dgn3_ash_stand", 22, 4, y=3, yaw=300.0)                    # the one who came to tell him
    for x in (16, 20, 24):
        r.on_wall("dgn3_banner", x, 6, 1, "north", scale=2.0)
    r.stand("dgn3_beam_fallen", 17, 29, yaw=200.0, scale=1.7)
    r.stand("dgn3_beam_fallen", 24, 24, yaw=120.0, scale=1.4)
    r.lamp("dgn3_chandelier_fallen", 24.5, 1, 19.5, 70.0, 9, 1.5)       # the one that came down on the east row
    r.stand("dgn3_ash_kneel", 19, 31, yaw=180.0)                        # two who made for the door
    r.stand("dgn3_ash_stand", 22, 33, yaw=170.0, dx=0.2)
    r.stand("dgn3_ash_stand", 5, 20, yaw=90.0)
    r.stand("dgn3_ash_kneel", 35, 21, yaw=270.0)
    r.stand("dgn3_slag", 9, 12, yaw=40.0, scale=1.4)
    r.stand("dgn3_slag", 31, 29, yaw=200.0, scale=1.3)
    r.stand("dgn3_ash_heap", 26, 14, yaw=10.0, scale=1.2)
    r.stand("dgn3_ash_heap", 14, 21, yaw=100.0, scale=1.3)
    # --- ash
    k3.ash(r, 13.0, 31.0, 7.5, peak=2.2, seed=7, climb=6)
    k3.ash(r, 30.5, 34.5, 3.0, peak=1.6, seed=8)
    k3.ash(r, 9.0, 5.5, 2.6, peak=1.4, seed=9)
    k3.ash_film(r, 8, 4, 32, 36, share=0.4, seed=10)
    k3.ash_film(r, 3, 16, 37, 24, share=0.4, seed=11)
    r.views = [((20.5, 2.8, 33.5), (20.5, 5.0, 8.0)), ((20.5, 4.8, 7.5), (17.0, 3.0, 30.0)),
               ((25.5, 2.7, 21.5), (12.0, 9.0, 32.0)), ((9.5, 2.7, 9.5), (24.0, 3.0, 20.0)),
               ((20.5, 2.6, 25.5), (8.0, 6.0, 31.0))]
    return r.finish()


@room
def f3_council_chamber():
    """The Council Chamber: a drum under a dome, three rings of stone rising round a sunk floor, a councillor's
    stall for every seat on the middle ring. Every stall has its plate and every plate has a stroke through it:
    each time the council struck a name, a seat stayed empty. The last of them still stand at the round table
    with the rolls, as ash. The fire came in through the eye of the dome; the void looks in there now."""
    r = k3.room("f3_council_chamber", 41, 24, depth=2, cls="LARGE", title="The Council Chamber")
    S, c = r.S, r.c
    X, Y, Z = r.X, r.Y, r.Z
    d = np.hypot(X - c, Z - c)
    lane = (np.abs(X - c) <= 2) | (np.abs(Z - c) <= 2)
    chapels = ((9, 9), (31, 9), (9, 31), (31, 31))
    r.carve(kit.dome(r, c, c, 15.6, spring=8, rise=8))
    for cx, cz in chapels:
        r.carve(kit.dome(r, cx, cz, 3.7, spring=7, rise=3, y0=4))
    mass = np.zeros(r.air.shape, bool)
    tiers = ((6.5, 1), (9.5, 2), (12.5, 3))
    for rad, h in tiers:
        mass |= (d >= rad) & (Y >= 1) & (Y <= h) & ~lane
    r.air &= ~mass
    hole = k3.breach_roof(r, c, c, 3.6, 16, seed=2, thick=3, spread=2)
    for side in core.SIDES:
        r.door(side, deep=6)
    floor, wall, ceil = k3.shell(r, chequer=0)
    k3.frame(r)
    # the floor: rings of two stones, a star of pale deepslate under the table
    ring = (np.floor(d / 1.5).astype(int) % 2) == 0
    kit.paint(r, floor & ring, F3["floor_a"], 3.0, 6)
    kit.paint(r, floor & ~ring, F3["floor_b"], 3.0, 7)
    kit.paint(r, floor & (Y == 0) & (d < 6.5) & ((np.abs(X - c) == np.abs(Z - c)) | (X == c) | (Z == c)),
              F3["aisle"], 4.0)
    for rad, h in tiers:                                                # a half step at the lip of every ring
        lip = floor & (Y == h) & (d >= rad) & (d < rad + 1.0) & ~lane
        r.sub[lip] = r.w.id(core.W.norm(slab("polished_blackstone")))
    k3.band(r, wall & (d > 14), 8)
    ribs = ceil & (Y >= 9) & ((np.abs(X - c) == np.abs(Z - c)) | (X == c) | (Z == c))
    kit.paint(r, ceil & (Y >= 9) & (d < 15.6), [("polished_blackstone_bricks", 7),
                                               ("cracked_polished_blackstone_bricks", 1.2)])
    kit.paint(r, ribs, F3["rib"])
    kit.paint(r, floor & (Y == 0) & (d >= 5.2) & (d < 6.5) & ((X + Z) % 2 == 0), F3["gilt"])
    kit.paint(r, ceil & (Y >= 14) & (d >= 4.0) & (d < 5.4), F3["gilt"])
    # --- pads, loot
    r.loot = (20, 16)
    for p in ((17, 17), (23, 17), (17, 23), (23, 23), (20, 11), (20, 29), (11, 20), (29, 20)):
        r.pad(*p)
    for p in ((12, 12), (28, 12), (12, 28), (28, 28)):
        r.pad(p[0], p[1], 2)
    # --- the round table of the rolls (nobody walks through it)
    r.stand("dgn3_round_table", c, c, yaw=20.0, scale=1.5)
    for bx in (-1, 0, 1):
        for bz in (-1, 0, 1):
            r.block_prop(c + bx, 1, c + bz)
    # --- the fire's work
    k3.free(r, *[(x, z) for x in range(17, 24) for z in range(17, 24)])
    k3.heap(r, 23.5, 23.5, 3.0, 2.2, seed=3, lean=(0.5, 0.5))
    k3.scorch(r, floor | wall, c, c, 7.5, top=5, seed=4)
    k3.scorch(r, ceil & (Y >= 10), c, c, 9.0, top=30, y0=20, seed=5)
    k3.slag(r, 36, 15, 4, 9, seed=1)
    k3.slag(r, 4, 24, 4, 9, seed=2)
    # --- light: bowls where the lanes meet the rings, seams in the sunk floor, sconces round the drum
    for (x, z) in ((17, 13), (23, 13), (17, 27), (23, 27), (13, 17), (13, 23), (27, 17), (27, 23)):
        k3.bowl(r, x, z, y=2, level=12, scale=1.15)
    for i, (x, z, yaw) in enumerate(((17, 20, 90.0), (22, 18, 200.0), (21, 23, 320.0), (18, 17, 30.0))):
        k3.seam(r, x, z, yaw=yaw, scale=2.2, level=9, dx=-0.5 if i == 0 else 0.0)
    for a in range(8):
        ang = math.radians(22.5 + 45.0 * a)
        x, z = int(round(c + 14.2 * math.cos(ang))), int(round(c + 14.2 * math.sin(ang)))
        side = ("east" if math.cos(ang) > 0 else "west") if abs(math.cos(ang)) > abs(math.sin(ang)) else \
            ("south" if math.sin(ang) > 0 else "north")
        k3.sconce(r, x, 6, z, side, level=10)
    for side, (x, z) in (("north", (4, 18)), ("south", (4, 22)), ("north", (36, 18)), ("south", (36, 22)),
                         ("west", (18, 4)), ("east", (22, 4)), ("west", (18, 36)), ("east", (22, 36))):
        k3.sconce(r, x, 3, z, side, level=11)                           # the ways in
    # --- the chapels on the diagonals: a king in each, the gilding gone to slag
    for i, (cx, cz) in enumerate(chapels):
        sx, sz = (1 if cx < c else -1), (1 if cz < c else -1)
        r.stand("dgn3_statue_king" if i % 2 else "dgn3_statue_king_b", cx - sx, cz - sz, y=4,
                yaw=_yaw_to(cx - sx, cz - sz, c, c), scale=1.0)
        k3.bowl(r, cx + sx, cz - sz, y=4, level=11, scale=0.95)
        k3.bowl(r, cx - sx, cz + sz, y=4, level=11, scale=0.95)
        r.stand("dgn3_chips", cx, cz, y=4, yaw=70.0 * i)
    # --- the stalls: three to a quarter on the middle ring, every plate struck
    for q in range(4):
        for j, off in enumerate((24.0, 45.0, 66.0)):
            ang = math.radians(q * 90.0 + off)
            x, z = int(math.floor(c + 0.5 + 11.0 * math.cos(ang))), int(math.floor(c + 0.5 + 11.0 * math.sin(ang)))
            r.stand("dgn3_council_seat", x, z, y=3, yaw=_yaw_to(x, z, c, c), scale=1.2)
    # --- the last of the council, at the table; one who knelt; one on the way out
    for (x, z) in ((18, 18), (22, 19), (20, 23)):
        r.stand("dgn3_ash_stand", x, z, yaw=_yaw_to(x, z, c, c), scale=1.05)
    r.stand("dgn3_ash_kneel", 17, 21, yaw=_yaw_to(17, 21, c, c))
    r.stand("dgn3_ash_stand", 20, 31, yaw=0.0)
    r.stand("dgn3_ash_heap", 15, 22, yaw=30.0, scale=1.3)
    r.stand("dgn3_beam_fallen", 16, 24, yaw=140.0, scale=1.4)
    for (x, z, side) in ((20, 6, "north"), (34, 20, "east"), (20, 34, "south"), (6, 20, "west")):
        r.on_wall("dgn3_banner", x, 8, z, side, scale=1.9)
    # --- ash: down through the eye onto the table's east side, a film on the rings
    k3.ash(r, 23.0, 22.0, 4.2, peak=1.6, seed=6, climb=4)
    k3.ash(r, 15.0, 26.0, 3.0, peak=1.2, seed=7, climb=4)
    k3.ash_film(r, 5, 5, 35, 35, share=0.3, seed=8, climb=4)
    r.views = [((20.5, 2.8, 37.0), (20.5, 6.0, 12.0)), ((11.5, 6.6, 11.5), (22.0, 2.0, 22.0)),
               ((20.5, 2.6, 26.5), (20.5, 12.0, 17.0)), ((30.5, 5.6, 24.5), (14.0, 4.0, 17.0))]
    return r.finish()


# ---------------------------------------------------------------------------------------------------- CORRIDORS
def _corridor(rid, title, piers=True):
    """The passage between two rooms: eleven long, a hall seven wide and five high under a coffered ceiling, two
    pairs of piers in its side walls. North to south; the mouths are in the middle."""
    r = k3.room(rid, 11, 10, depth=2, cls="CORRIDOR", title=title)
    k3.coffered(r, 2, 2, 8, 8, top=5, pitch=4, ox=3, oz=3)
    r.door("MINZ")
    r.door("MAXZ")
    return r


def _corridor_dress(r, floor, wall, ceil, piers=((2, 3), (2, 7), (8, 3), (8, 7))):
    k3.frame(r)
    k3.band(r, wall, 4)
    kit.paint(r, floor & (r.Y == 0) & (r.X >= 4) & (r.X <= 6), F3["aisle"], 4.0)
    for (x, z) in piers:
        k3.pier(r, x, z, 1, 5, w=1)


@room
def f3_cor_court():
    """The court's own passage, nearly whole: the banner still hangs, burnt from below."""
    r = _corridor("f3_cor_court", "Court Passage")
    floor, wall, ceil = k3.shell(r)
    _corridor_dress(r, floor, wall, ceil)
    k3.scorch(r, floor | wall, 8, 5, 3.0, top=5, seed=1)
    k3.sconce(r, 2, 2, 5, "west", level=11)
    r.on_wall("dgn3_banner", 8, 3, 5, "east", scale=1.3)
    k3.bowl(r, 8, 8, level=11, scale=1.0)
    r.stand("dgn3_ash_heap", 7, 4, yaw=40.0, scale=1.1)
    k3.ash_film(r, 2, 2, 8, 8, share=0.3, seed=2)
    return r.finish()


@room
def f3_cor_ash():
    """The roof is gone over half of it. Ash came down with it, and a pair of feet walked through after."""
    r = _corridor("f3_cor_ash", "Ash Passage")
    drop = k3.fallen_roof(r, 7.2, 5.0, 2.2, 7, seed=3, peak=2.2, lean=(1.0, 0.0))
    floor, wall, ceil = k3.shell(r)
    _corridor_dress(r, floor, wall, ceil, piers=((2, 3), (2, 7), (8, 3)))
    k3.pier(r, 8, 7, 1, 5, w=1, broken=2)
    drop()
    k3.sconce(r, 2, 2, 5, "west", level=12)
    for z, dx in ((3, -0.2), (5, 0.1), (7, -0.1)):
        r.stand("dgn3_footprints", 4, z, yaw=0.0, dx=dx, lift=0.52)
    r.stand("dgn3_beam_fallen", 4, 6, yaw=60.0, scale=1.0)
    k3.ash(r, 7.0, 5.0, 3.2, peak=1.6, seed=4)
    k3.ash_film(r, 2, 2, 8, 8, share=0.45, seed=5)
    return r.finish()


@room
def f3_cor_kings():
    """Four kings in the bays between the piers. Somebody took a chisel to every face, and took his time."""
    r = _corridor("f3_cor_kings", "Passage of Kings")
    floor, wall, ceil = k3.shell(r)
    _corridor_dress(r, floor, wall, ceil)
    for (x, z, yaw) in ((2, 5, 270.0), (8, 5, 90.0), (2, 2, 270.0), (8, 8, 90.0)):
        r.stand("dgn3_bust", x, z, yaw=yaw, scale=1.15)
    r.stand("dgn3_chips", 3, 5, yaw=30.0)
    r.stand("dgn3_chips", 7, 6, yaw=200.0, scale=0.9)
    k3.sconce(r, 2, 3, 8, "west", level=11)
    k3.sconce(r, 8, 3, 2, "east", level=11)
    k3.ash_film(r, 2, 2, 8, 8, share=0.25, seed=6)
    return r.finish()


@room
def f3_cor_seam():
    """The floor split here and the fire is still under it. The gilding of the east wall ran down and froze."""
    r = _corridor("f3_cor_seam", "Ember Passage")
    floor, wall, ceil = k3.shell(r)
    _corridor_dress(r, floor, wall, ceil)
    k3.scorch(r, floor | wall | ceil, 5, 5, 3.6, top=6, seed=7)
    k3.seam(r, 3, 5, yaw=20.0, scale=2.2, level=9)
    k3.seam(r, 6, 5, yaw=200.0, scale=2.4, level=10, dz=0.3)
    for z in (4, 6):
        k3.slag(r, 9, z, 1, 5, seed=z, pool=(8, z))
    r.stand("dgn3_slag", 7, 4, yaw=50.0, scale=1.2)
    r.stand("dgn3_ash_kneel", 3, 7, yaw=200.0)
    k3.ash_film(r, 2, 2, 8, 8, share=0.2, seed=8)
    return r.finish()


# ---------------------------------------------------------------------------------------------------- the floor's plan
# What run.FLOORS[3] should be (run.py is shared: its owner puts it in). A run of nine rooms: six on the spine,
# three branches; the lobby, the Herald's Court, the arena and the exit come on top as on Floor 1.
FLOOR = {"gap": 11,
         "spine": [("MEDIUM", "LARGE"), ("LARGE",), ("MEDIUM", "LARGE"), ("LARGE", "HUGE"), ("MEDIUM", "LARGE"),
                   ("HUGE",)],
         "branches": 3, "branch": ("MEDIUM",),
         "seal": F3["seal"], "door": F3["door"], "gate": F3["gate"]}

# The pool: 18 rooms (corridors apart). (id, class, size, title, part module, what it is, what the fire did).
# The briefing's count (1 lobby, 6 medium, 5 large, 2 huge, Warden, boss, exit) makes 17: a seventh MEDIUM fills
# the pool, and three branches a run draw on that class. "built" = in floor3.py, check ok.
PLAN = (
    ("f3_ash_stair", "LOBBY", 31, "The Ash Stair", "floor3 (built)",
     "The court's great stair, head to foot; the party arrives on its head, the upper flight choked behind it.",
     "West roof down, void over the landing; ash ran down the steps; footprints end at the foot, by those who made them."),
    ("f3_gallery_of_kings", "MEDIUM", 31, "Gallery of Kings", "floor3 (built)",
     "Nave, two low aisles, apse: the old line in stone, the first king twice life size. Every face struck off.",
     "The fire came up the east aisle (gold ran down the plinths); the nave roof fell on the king they had pulled down."),
    ("f3_robing_room", "MEDIUM", 31, "The Robing Room", "f3_medium",
     "Where the court dressed for the throne: a round dressing floor, alcoves of robe stands, tall glasses, a wardrobe loft.",
     "Robes burnt to their wire, the glasses cracked and run; three of the court as ash, half dressed, one before a glass."),
    ("f3_crown_chapel", "MEDIUM", 31, "Chapel of the Crown", "f3_medium",
     "The palace chapel: short nave, raised choir, the rest where the crown lay on feast days. The rest is empty.",
     "Roof open over the choir, void above the altar; the congregation still kneels in rows, ash, facing an empty rest."),
    ("f3_rolls_office", "MEDIUM", 31, "The Rolls Office", "f3_medium",
     "Where the rolls of names were kept and struck (Floor 1's Nameless began here): presses, desks, a gallery of pigeonholes.",
     "Paper burns best: nothing left but drifts of leaf ash knee deep and the iron of the presses; one clerk at his desk."),
    ("f3_great_kitchen", "MEDIUM", 31, "The Great Kitchen", "f3_medium",
     "The feast's kitchen under a low heavy ceiling: three cold hearth arches, spit racks, block tables, the pass to the hall.",
     "The only fires meant to burn here are out. Cooks as ash at the pass with the next course; fat slag down the hearths."),
    ("f3_petitioners", "MEDIUM", 31, "The Petitioners' Wait", "f3_medium",
     "The antechamber where commoners waited to be heard: rails, benches in ranks, a broad stair up to the usher's door.",
     "The queue never broke: a line of ash figures along the rail to a door that is fused shut. Roof gone over the back ranks."),
    ("f3_tally_hall", "MEDIUM", 31, "The Tally Hall", "f3_medium",
     "The treasury's counting room: counters, scales, a strongroom behind bars at the back, a sunk coin floor.",
     "The gold ran: slag in rivers across the floor and down the steps, the bars sagged open, the counters' ash still counting."),
    ("f3_banquet", "LARGE", 41, "The Banquet", "floor3 (built)",
     "Hall of piers, two rows of tables, the high table on its dais. The guests are still seated, as ash.",
     "South roof and a piece of the west wall gone to the void; a chandelier down on the east row; the high seat empty."),
    ("f3_council_chamber", "LARGE", 41, "The Council Chamber", "floor3 (built)",
     "A drum under a dome: three rings of seats round a sunk floor, the round table of the rolls, four chapels of kings.",
     "The fire came in by the dome's eye (void there now); every stall's name plate struck; the last councillors at the table."),
    ("f3_outer_court", "LARGE", 41, "The Outer Court", "f3_large",
     "A cloister round a sunk garden: colonnade on four sides, a dead fountain, charred trunks of the court's trees.",
     "No roof was ever here and now no sky: the whole garden lies under the void. Gardeners as ash; the fountain full of it."),
    ("f3_long_dance", "LARGE", 41, "The Long Dance", "f3_large",
     "The ballroom: a long floor, a musicians' gallery over one end (pads up there), pier glasses down both sides.",
     "The dancers stand in their figure, ash in pairs; three chandeliers down in a row; the floor split end to end by an ember seam."),
    ("f3_burnt_library", "LARGE", 41, "The Burnt Library", "f3_large",
     "Two storeys of presses round a reading well, galleries on corbels, a stair in each corner, the librarian's desk.",
     "One gallery fell and is the ramp up now; the upper presses still smoulder (seams, no flame); void through the lantern roof."),
    ("f3_hall_of_audience", "HUGE", 51, "The Hall of Audience", "f3_large",
     "The approach to the throne: five aisles of great piers, the long runner, terraces at the sides for the orders of the court.",
     "Half the roof is down in a ridge across it; the court knelt toward the north when it came and kneels there yet, rank on rank."),
    ("f3_processional", "HUGE", 51, "The Broken Processional", "f3_large",
     "The court's processional way: a causeway between two terraces over what was the lower hall.",
     "The lower hall fell out of the island: the void is under the causeway now (a black pocket below, no light). Fights on a bridge."),
    ("f3_heralds_court", "WARDEN", 51, "The Herald's Court", "f3_small",
     "The forecourt of the throne: the herald's rostrum, the stands of the orders, the great doors north (the arena's gate).",
     "The Cinder Herald still calls who comes before the throne. Marks: warden [x, y, z, yaw], a ring of bowls he lights."),
    ("f3_throne", "BOSS", 97, "The Throne of Ashes", "f3_small",
     "The throne hall, one floor 97 across under the void: the throne's platform (41) in the middle, two rings of court floor round it.",
     "The rings break away at 66 % and 33 % (97 -> 65 -> 41), see ARENA; the Sovereign never left the seat the feast kept empty."),
    ("f3_crown_vault", "EXIT", 31, "The Crown Vault", "f3_small",
     "Behind the throne: the vault where the crown lay. Its door held: the one room that did not burn, the gilding still gold.",
     "Marks as Floor 1's exit: reliquary [x, y, z, yaw] rows, exit box. The crown's rest is empty: he was wearing it."),
)

# The arena's plan (for whoever builds f3_throne; CONTRACTS.md section 5: the run owns the blocks, the director asks
# arenaAct(world, "ring", index)). Template 97, middle cell 48. Square rings, so that every mark is a box:
#   platform   |dx|, |dz| <= 20   (41 x 41)  stays; the throne on its north edge, the boss mark before it
#   ring 2     20 < max(|dx|, |dz|) <= 32    (to 65)   breaks away at 33 %  ->  arenaAct "ring" 2
#   ring 1     32 < max(|dx|, |dz|) <= 46    (to 93; two cells of wall to 97)  breaks away at 66 %  -> "ring" 1
#   causeways  x 46..50 from the south door (MAXZ, the Herald's gate) and to the north door (MINZ, the exit straight
#              across): part of neither ring, they stand to the end, five wide, piers under them
# Under both rings a pocket of void, 8 deep, lined black (depth >= 10): when a ring's floor goes, what is under it
# is the void, and the plugin's kill plane lies in it. A ring's floor is one layer (y 0) on piers that go with it.
# Marks: boss [48, 1, 34, 0], boss_from [48, 1, 30]; ring {at: [x1, 0, z1, x2, 0, z2], ring: n} four boxes a
# ring (its sides); ring_seam {at: box, ring: n} the line where it will part (ember seams as props with role
# "ring1" / "ring2", so the run can light them as the telegraph); lamps and props standing on a ring carry the
# same role and fall with it; lance {at: [x, 1, z, yaw]} the eight lanes of the Ember Lances from the platform's
# edge; decree [x, 1, z] the four places the Decree names; pads only on the platform (0..30 for BOSS).
ARENA = {"size": 97, "platform": 41, "rings": (65, 97), "causeway": 5, "void_depth": 8}

# ---------------------------------------------------------------------------------------------------- the rest
import importlib  # noqa: E402

for _part in ("f3_small", "f3_medium", "f3_large"):
    ROOMS.update(importlib.import_module(_part).ROOMS)
