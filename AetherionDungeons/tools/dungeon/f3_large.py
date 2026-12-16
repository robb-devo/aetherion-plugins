"""Floor 3, the Throne of Ashes: rooms, part large (LARGE 41 and HUGE 51). See floor3.py (the floor's story, look and the room list PLAN)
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


# ---------------------------------------------------------------------------------------------------- LARGE
@room
def f3_outer_court():
    """The Outer Court: the cloister of the court. Four covered walks on slender columns round a sunk garden,
    gravel paths in a cross, a fountain where they meet, a tree in each bed. No roof was ever over the garden and
    now there is no sky over it either: the walls rise to their cornice and above that is the void. The trees
    burnt where they stood, the hedges to their roots; the fountain is full of ash to its rim. The gardeners are
    still at their beds."""
    r = k3.room("f3_outer_court", 41, 22, depth=3, cls="LARGE", title="The Outer Court")
    S, c = r.S, r.c
    TOP, RIM, G = 6, 13, -1                                             # walks' ceiling, garden walls' top, garden feet
    cols = (8, 32)                                                      # the colonnades' lines
    piers = (8, 12, 16, 24, 28, 32)                                     # along them (20 is the axis: the steps)
    # --- the walks: corner bays and four strips between them, coffered
    for (x1, z1) in ((3, 3), (33, 3), (3, 33), (33, 33)):
        k3.coffered(r, x1, z1, x1 + 4, z1 + 4, top=TOP, pitch=4, ox=x1, oz=z1)
    for (x1, z1, x2, z2, ox, oz) in ((3, 8, 7, 32, 3, 2), (33, 8, 37, 32, 33, 2), (8, 3, 32, 7, 2, 3),
                                     (8, 33, 32, 37, 2, 33)):
        k3.coffered(r, x1, z1, x2, z2, top=TOP, pitch=4, ox=ox, oz=oz)
    # --- the garden, two steps down, open to the void over its cornice
    r.carve(r.box(9, G, 9, 31, RIM, 31))
    for a in cols:                                                      # the colonnades' openings
        for b in range(9, 32):
            if b not in piers:
                r.carve(r.box(a, 1, b, a, TOP - 1, b) | r.box(b, 1, a, b, TOP - 1, a))
    for a in cols:                                                      # blind niches high in the garden's walls
        for b in (10, 14, 26, 30):
            r.carve(r.box(a, TOP + 3, b, a, TOP + 5, b) | r.box(b, TOP + 3, a, b, TOP + 5, a))
        r.carve(r.box(a, TOP + 3, c - 1, a, TOP + 6, c + 1) | r.box(c - 1, TOP + 3, a, c + 1, TOP + 6, a))
    k3.void(r, r.box(6, RIM + 1, 6, 34, r.H - 2, 34))
    for side in core.SIDES:
        r.door(side, deep=3)
    floor, wall, ceil = k3.shell(r)
    k3.frame(r)
    outer = (r.X <= 2) | (r.X >= 38) | (r.Z <= 2) | (r.Z >= 38)
    k3.band(r, wall & outer, TOP)
    k3.pilasters(r, wall & outer, xs=(10, 14, 26, 30), zs=(10, 14, 26, 30), y1=1, y2=TOP)
    face = wall & (r.X >= 8) & (r.X <= 32) & (r.Z >= 8) & (r.Z <= 32) & (r.Y > TOP)   # the garden's walls
    k3.pilasters(r, face, xs=piers, zs=piers, y1=TOP + 1, y2=RIM)
    k3.band(r, face, TOP + 1)
    k3.band(r, face, RIM - 1)
    kit.paint(r, face & (r.Y == RIM), F3["trim"])
    # --- the colonnades: columns with gilt necks, architraves over them, a low wall between, steps at the axes
    for a in cols:
        for b in piers:
            for (x, z) in ((a, b), (b, a)):
                k3.pier(r, x, z, 1, TOP - 1, w=1, cap=True, gilt=True)
        k3.beam(r, a, 8, a, 32, TOP)
        k3.beam(r, 8, a, 32, a, TOP)
        for b in range(9, 32):
            if b in piers or 18 <= b <= 22:
                continue
            for (x, z) in ((a, b), (b, a)):
                r.set(x, 1, z, "polished_blackstone_brick_wall")
    for (x, z, facing) in ((10, 22, "west"), (30, 18, "east"), (18, 10, "north"), (22, 30, "south")):
        k3.steps(r, x, G, z, facing, 2, width=5)
    for (x1, z1, x2, z2) in ((9, 17, 10, 17), (9, 23, 10, 23), (30, 17, 31, 17), (30, 23, 31, 23),
                             (17, 9, 17, 10), (23, 9, 23, 10), (17, 30, 17, 31), (23, 30, 23, 31)):
        r.fill(x1, G, z1, x2, 0, z2, F3["trim"])                        # the steps' cheeks
        r.fill(x1, 1, z1, x2, 1, z2, "polished_blackstone_brick_wall")
    # --- the garden: paths in a cross and round the edge, four beds, the fountain's basin where the paths meet
    X, Z = r.X, r.Z
    gfloor = floor & (r.Y == G - 1) & (X >= 9) & (X <= 31) & (Z >= 9) & (Z <= 31)
    path = gfloor & ((np.abs(X - c) <= 1) | (np.abs(Z - c) <= 1) | (X <= 10) | (X >= 30) | (Z <= 10) | (Z >= 30))
    kit.paint(r, gfloor & ~path, [("coarse_dirt", 4), ("rooted_dirt", 2.2), ("dirt", 1.0), ("coal_block", 0.4)],
              2.0, 21)
    kit.paint(r, path, [("polished_deepslate", 4), ("deepslate_tiles", 1.4), ("cracked_deepslate_tiles", 0.9),
                        ("tuff", 0.6)], 3.0, 22)
    kit.paint(r, path & ((np.abs(X - c) == 2) | (np.abs(Z - c) == 2)) & ~((np.abs(X - c) <= 2) & (np.abs(Z - c) <= 2)),
              "polished_blackstone")                                    # kerbs along the cross
    d = np.hypot(X - c, Z - c)
    for z in range(c - 5, c + 6):
        for x in range(c - 5, c + 6):
            dd = math.hypot(x - c, z - c)
            if dd < 3.6:
                r.set(x, G, z, "light_gray_concrete_powder")            # ash to the rim
            elif dd < 4.6:
                r.set(x, G, z, F3["trim"])
                r.set(x, G + 1, z, slab("polished_blackstone"))
            elif dd < 5.6:
                r.set(x, G - 1, z, "polished_blackstone" if (x + z) % 2 else F3["gilt"])
    beds = ((11, 11), (23, 11), (11, 23), (23, 23))                     # north-west corners, 7 x 7
    for (bx, bz) in beds:
        for z in range(bz, bz + 7):
            for x in range(bx, bx + 7):
                rim = x in (bx, bx + 6) or z in (bz, bz + 6)
                gap = x == bx + 3 or z == bz + 3
                if rim and not gap:
                    r.set(x, G, z, slab("polished_blackstone_brick"))  # the beds' kerbs
    # --- the fire's work: one column of the south-east colonnade went and took its architrave
    for x in (28, 29, 30, 31):
        r.clear(x, TOP, 32)
    r.clear(28, 1, 32)
    for y in range(2, TOP):
        r.clear(28, y, 32)
    k3.pier(r, 28, 32, 1, TOP - 1, w=1, broken=2, gilt=False, cap=False)
    # --- pads, loot
    r.loot = (c, 15, G - 1)
    for p in ((5, 12), (5, 28), (35, 12), (35, 28), (12, 5), (28, 5), (12, 35), (28, 35)):
        r.pad(*p)
    for p in ((c, 12), (c, 28), (12, c), (28, c), (10, 10), (30, 10), (10, 30), (30, 30)):
        r.pad(p[0], p[1], G - 1)
    # --- the fountain: dry, full of ash; the trees in their beds; the gardeners
    r.stand("dgn3_fountain", c, c, y=G + 1, yaw=20.0, scale=2.4)
    for bx in (-1, 0, 1):
        for bz in (-1, 0, 1):
            r.block_prop(c + bx, G + 1, c + bz)
    r.block_prop(c, G + 2, c)
    for i, (bx, bz) in enumerate(beds):
        x, z = bx + 3, bz + 3
        r.lamp("dgn3_tree_dead", x + 0.5, G, z + 0.5, 90.0 * i + 25.0, 8, 2.6, cell=(x, G + 3, z))
        r.block_prop(x, G, z)
        r.block_prop(x, G + 1, z)
    k3.free(r, *[(bx + 3, bz + 3) for bx, bz in beds])
    r.stand("dgn3_ash_kneel", 14, 18, y=G, yaw=180.0, scale=1.0)       # weeding the bed's south edge
    r.stand("dgn3_ash_kneel", 26, 22, y=G + 1, yaw=0.0, scale=0.95)
    r.stand("dgn3_ash_stand", 29, 14, y=G, yaw=240.0, scale=1.0)       # the one with the shears, by the hedge
    r.stand("dgn3_ash_heap", 16, 27, y=G + 1, yaw=70.0, scale=1.1)
    r.stand("dgn3_ash_stand", 15, 21, y=G, yaw=280.0, scale=1.0)       # at the basin, looking in
    for (x, z, yaw) in ((21, 29, 180.0), (19, 27, 175.0), (21, 26, 185.0)):
        r.stand("dgn3_footprints", x, z, y=G, yaw=yaw)                  # someone went to look
    r.stand("dgn3_ash_stand", 24, 7, yaw=0.0, scale=1.0)                # on the north walk, looking out
    r.stand("dgn3_ash_kneel", 36, 5, yaw=_yaw_to(36, 5, 37, 3), scale=0.95)   # before a bust of the old line
    # --- the fallen column: its drum and the architrave across the walk's corner
    r.stand("dgn3_beam_fallen", 28, 34, yaw=80.0, scale=1.5)
    r.stand("dgn3_chips", 29, 30, y=G, yaw=10.0, scale=1.1)
    k3.free(r, (28, 34), (29, 30))
    k3.heap(r, 29.0, 34.5, 2.6, 1.6, seed=4)
    # --- the walks: benches against the outer walls, busts of the old line in the corner bays, banners
    for (x, z, yaw) in ((3, 12, 270.0), (3, 28, 270.0), (37, 12, 90.0), (37, 28, 90.0), (12, 3, 0.0),
                        (28, 3, 0.0), (12, 37, 180.0), (28, 37, 180.0)):
        r.stand("dgn3_bench", x, z, yaw=yaw + 180.0, scale=1.0, dx=(0.2 if x == 3 else -0.2 if x == 37 else 0),
                dz=(0.2 if z == 3 else -0.2 if z == 37 else 0))
    for (x, z) in ((3, 3), (37, 3), (3, 37), (37, 37)):
        r.stand("dgn3_bust", x, z, yaw=_yaw_to(x, z, c, c), scale=1.2)
    for (x, z, side) in ((3, 16, "west"), (3, 24, "west"), (37, 16, "east"), (37, 24, "east")):
        r.on_wall("dgn3_banner", x, 3, z, side, scale=1.7)
    # --- light: sconces round the walks, a small chandelier in every corner bay, bowls at the steps and the
    # basin, the trees' ember, seams in the paths
    for (x, z, side) in ((2, 6, "west"), (2, 34, "west"), (38, 6, "east"), (38, 34, "east"), (6, 2, "north"),
                         (34, 2, "north"), (6, 38, "south"), (34, 38, "south"), (2, 11, "west"), (2, 29, "west"),
                         (38, 11, "east"), (38, 29, "east"), (11, 2, "north"), (29, 2, "north"), (11, 38, "south"),
                         (29, 38, "south")):
        k3.sconce(r, x if x not in (2, 38) else (3 if x == 2 else 37), 3, z if z not in (2, 38) else
                  (3 if z == 2 else 37), side, level=11)
    for (x, z) in ((5, 5), (35, 5), (5, 35), (35, 35)):
        k3.chandelier(r, x, z, drop=1, level=13, scale=1.5)
    for (x, z) in ((11, 18), (11, 22), (29, 18), (29, 22), (18, 11), (22, 11), (18, 29), (22, 29)):
        k3.bowl(r, x, z, y=G, level=12, scale=1.1)                      # at the steps' feet
    for (x, z) in ((c - 4, c - 4), (c + 4, c - 4), (c - 4, c + 4), (c + 4, c + 4)):
        k3.bowl(r, x, z, y=G, level=12, scale=1.0)
    for (x, z, yaw) in ((c, 25, 0.0), (15, c, 90.0), (c, 13, 180.0), (26, c, 270.0)):
        k3.seam(r, x, z, yaw=yaw, scale=2.0, level=8, y=G)
    for a in cols:
        for (x, z) in ((a, c), (c, a)):
            k3.bowl(r, x, z, y=TOP + 3, level=12, scale=1.1)            # the ember in the axis niches
        for b in (10, 30):
            for (x, z, side) in (((a + 1, b, "west") if a == 8 else (a - 1, b, "east")),
                                 ((b, a + 1, "north") if a == 8 else (b, a - 1, "south"))):
                k3.sconce(r, x, 3, z, side, level=10)
    # --- the fire's work
    k3.scorch(r, floor | wall | ceil, 26, 26, 7.0, top=14, y0=G, seed=3)
    k3.scorch(r, floor | wall, 14, 14, 5.0, top=10, y0=G, seed=4)
    k3.scorch(r, wall | ceil, 33, 33, 5.0, top=8, seed=5)
    for (x, z) in ((8, 14), (32, 26), (14, 8), (26, 32)):
        k3.slag(r, x, z, TOP + 1, RIM, seed=x * 3 + z)
    # --- ash: in the basin, drifted in the beds and the walks' corners, a film everywhere
    k3.ash(r, 27.0, 26.0, 3.4, peak=1.2, seed=6, y0=G)
    k3.ash(r, 13.5, 13.0, 2.8, peak=1.0, seed=7, y0=G)
    k3.ash(r, 35.5, 35.0, 2.6, peak=1.4, seed=8)
    k3.ash(r, 4.5, 4.5, 2.2, peak=1.2, seed=9)
    k3.ash(r, c, c, 3.4, peak=0.9, seed=10, y0=G + 1)
    k3.ash_film(r, 3, 3, 37, 37, share=0.35, seed=11)
    k3.ash_film(r, 9, 9, 31, 31, share=0.45, seed=12, y0=G)
    taken = k3._taken(r)
    for (bx, bz) in beds:                                               # the hedges inside the kerbs, burnt to twigs
        for z in range(bz + 1, bz + 6):
            for x in range(bx + 1, bx + 6):
                edge = x in (bx + 1, bx + 5) or z in (bz + 1, bz + 5)
                h = core.hash01(x, 6, z, r.seed)
                if (x, z) not in taken and r.name(x, G, z) == "air" and (h < 0.7 if edge else h < 0.12):
                    r.set(x, G, z, "dead_bush")
    r.views = [((c + 0.5, 2.7, 4.5), (c + 0.5, 1.0, 30.0)), ((10.5, G + 1.7, 30.0), (24.0, 6.0, 14.0)),
               ((5.5, 2.7, 34.5), (5.5, 2.5, 5.0)), ((14.5, G + 1.7, 26.0), (c + 0.5, 17.0, 18.0)),
               ((34.5, 2.7, 26.0), (16.0, 1.0, 16.0))]
    return r.finish()


@room
def f3_long_dance():
    """The Long Dance: the ballroom. A long floor under a tall coffered ceiling, pier glasses down both sides so
    that the sets went on for ever, and over the west end the musicians' gallery. The dancers stand in their
    figure, ash in pairs, hands still joined. Three of the great chandeliers came down in a row on the middle of
    the floor and split it end to end; the ember is still in the crack. Up in the gallery the band sat on."""
    r = k3.room("f3_long_dance", 41, 20, depth=2, cls="LARGE", title="The Long Dance")
    S, c = r.S, r.c
    TOP, GAL = 12, 6                                                    # the ceiling, the gallery's floor
    k3.coffered(r, 3, 7, 37, 33, top=TOP, pitch=4, ox=3, oz=8)
    for (z1, z2) in ((3, 6), (34, 37)):
        k3.coffered(r, 17, z1, 23, z2, top=6, pitch=3, ox=17, oz=z1)    # the vestibules off the long sides
    r.air &= ~r.box(3, GAL, 7, 9, GAL, 33)                              # the musicians' gallery over the west end
    crack = set()
    for x in range(10, 36):
        z = c + int(round(math.sin(x * 0.47) * 0.9 + (core.hash01(x, 1, 3, r.seed) - 0.5) * 0.8))
        crack.add((x, z))
        if core.hash01(x, 2, 3, r.seed) < 0.35:
            crack.add((x, z + (1 if core.hash01(x, 4, 3, r.seed) < 0.5 else -1)))
    for (x, z) in crack:
        r.carve(r.box(x, 0, z, x, 0, z))
    for side in core.SIDES:
        r.door(side, deep=3)
    floor, wall, ceil = k3.shell(r)
    k3.frame(r)
    hall = (r.X >= 3) & (r.X <= 37) & (r.Z >= 7) & (r.Z <= 33)
    k3.band(r, wall & hall, GAL)
    k3.band(r, wall & hall, TOP - 1)
    long_walls = wall & hall & ((r.Z <= 7) | (r.Z >= 33))
    k3.pilasters(r, wall & ((r.Z <= 6) | (r.Z >= 34)), xs=(10, 14, 26, 30, 34), y1=1, y2=TOP)
    k3.pilasters(r, wall & (r.X >= 37), zs=(11, 15, 25, 29), y1=1, y2=TOP)
    groove = np.zeros(r.air.shape, bool)
    for (x, z) in crack:
        groove |= r.box(x, -1, z, x, -1, z)
    kit.paint(r, floor & groove, F3["char"], 2.0, 23)
    kit.paint(r, floor & (r.Y == 0) & hall & (r.X >= 10) & ((r.Z == 9) | (r.Z == 31)), F3["gilt"])   # the floor's border
    kit.paint(r, floor & (r.Y == 0) & hall & (r.X >= 10) & ((r.Z == 10) | (r.Z == 30)), "polished_blackstone")
    # --- the gallery: a balustrade on its front, piers under it, two stairs up along the long walls
    for z in range(7, 34):
        if 9 <= z <= 31:
            r.set(9, GAL + 1, z, "polished_blackstone_brick_wall" if z % 4 != 3 else F3["gilt"])
    k3.beam(r, 9, 7, 9, 33, GAL)
    for z in (11, 15, 25, 29):
        k3.pier(r, 9, z, 1, GAL - 1, w=1, cap=False, gilt=False)
        for (x, f) in ((8, "east"), ):
            r.set(x, GAL - 1, z, stair(F3["stair"], f, top=True))       # its capital, on the gallery's side only
    k3.steps(r, 15, 1, 8, "west", GAL, width=2)
    k3.steps(r, 15, 1, 33, "west", GAL, width=2)
    for x in range(10, 16):
        for z in (9, 31):
            r.set(x, 2 + (15 - x), z, "polished_blackstone_brick_wall")
    # --- pads, loot
    r.loot = (c, 26)
    for p in ((14, 12), (14, 28), (20, 12), (26, 12), (26, 28), (32, 12), (32, 28), (32, 20), (17, 20), (24, 20)):
        r.pad(*p)
    for p in ((6, 12), (6, 20), (6, 28)):
        r.pad(p[0], p[1], GAL)
    k3.free(r, *[(x + dx, z + dz) for (x, z) in crack for dx in (-1, 0, 1) for dz in (-1, 0, 1)])
    # --- the chandeliers that came down in a row, their chains still hanging; the two that held at the ends
    for (x, z, yaw) in ((15, c - 2, 30.0), (21, c + 2, 200.0), (27, c - 2, 110.0)):
        r.lamp("dgn3_chandelier_fallen", x + 0.5, 1, z + 0.5, yaw, 10, 2.4)
        top = r.roof(x, c, 1)
        for i in range(2 + (x % 3)):
            r.set(x, top - 1 - i, c, "chain[axis=y,waterlogged=false]")
    k3.chandelier(r, 12, c, drop=2, level=14, scale=2.2)
    k3.chandelier(r, 33, c, drop=2, level=14, scale=2.2)
    # --- the dancers: two longways sets, partners facing across; where the chandeliers fell, only ash
    for z, yaw in ((14, 0.0), (26, 180.0)):
        for i, x in enumerate((13, 16, 19, 22, 25, 28, 31)):
            h = core.hash01(x, 3, z, r.seed)
            hit = (z == 14 and x in (16, 28)) or (z == 26 and x == 22)
            if hit:
                r.stand("dgn3_ash_heap", x, z, yaw=h * 360.0, scale=1.2)
                continue
            r.stand("dgn3_ash_pair", x, z, yaw=yaw + (h - 0.5) * 16.0, scale=1.15, dx=(h - 0.5) * 0.4)
    r.stand("dgn3_ash_stand", 35, 13, yaw=60.0, scale=1.0)               # one who sat it out, by the glasses
    r.stand("dgn3_ash_kneel", 22, 18, yaw=0.0, scale=1.0)                # by the one that fell, too late
    # --- the pier glasses down both long walls and either side of the east door; benches between
    for x in (16, 24, 28, 32, 36):
        r.on_wall("dgn3_glass", x, 1, 7, "north", scale=1.4)
        r.on_wall("dgn3_glass", x, 1, 33, "south", scale=1.4)
    for z in (13, 27):
        r.on_wall("dgn3_glass", 37, 1, z, "east", scale=1.4)
    for (x, z, yaw) in ((26, 7, 0.0), (34, 7, 0.0), (26, 33, 180.0), (34, 33, 180.0)):
        r.stand("dgn3_bench", x, z, yaw=yaw, scale=1.0, dz=0.2 if z == 7 else -0.2)
    # --- the band in the gallery: harps, the players as ash in their chairs, the music scattered
    for (z, yaw) in ((13, 90.0), (27, 90.0)):
        r.stand("dgn3_harp", 6, z, y=GAL + 1, yaw=yaw, scale=1.1)
    for (x, z) in ((5, 16), (7, 18), (5, 22), (7, 24)):
        r.stand("dgn3_chair_ash", x, z, y=GAL + 1, yaw=270.0 + (z - 20) * 4.0, scale=1.0)
    r.stand("dgn3_chair_fallen", 4, 10, y=GAL + 1, yaw=200.0, scale=1.0)
    for (x, z, yaw) in ((7, 20, 30.0), (4, 25, 140.0), (8, 15, 260.0)):
        r.stand("dgn3_papers", x, z, y=GAL + 1, yaw=yaw, scale=1.0)
    for (z, side) in ((7, "north"), (33, "south")):
        r.on_wall("dgn3_banner", 5, GAL + 3, z, side, scale=1.6)
    # --- light: bowls down the long walls, sconces on the pilasters, the seam's ember, the gallery's own
    for x in (16, 24, 28, 32):                                          # an ember before every glass
        k3.bowl(r, x, 9, level=12, scale=1.1)
        k3.bowl(r, x, 31, level=12, scale=1.1)
    for x in (16, 26):
        k3.sconce(r, x, 4, 7, "north", level=11)
        k3.sconce(r, x, 4, 33, "south", level=11)
    for z in (11, 29):
        k3.sconce(r, 37, 4, z, "east", level=11)
    for (z, side) in ((9, "north"), (31, "south")):
        k3.sconce(r, 3, GAL + 2, z, side, level=11)
    for z in (12, 20, 28):
        k3.sconce(r, 3, GAL + 3, z, "west", level=11)
    for z in (9, 31, 14, 26):
        k3.sconce(r, 3, 3, z, "west", level=11)                         # under the gallery
    seams = sorted(crack)[::3]
    for i, (x, z) in enumerate(seams):
        k3.seam(r, x, z, yaw=90.0 + (i % 3 - 1) * 20.0, scale=1.8, level=9, y=0)
    # --- the fire's work: the ceiling scorched over where they fell, slag down the glasses' frames
    k3.scorch(r, ceil, 21, c, 9.0, top=20, y0=TOP, seed=3)
    k3.scorch(r, floor, 21, c, 7.0, top=4, y0=0, seed=4)
    k3.scorch(r, wall | ceil, 4, 30, 5.0, top=12, y0=GAL, seed=5)
    for x in (20, 30):
        k3.slag(r, x, 6, 2, 8, seed=x)
        k3.slag(r, x, 34, 2, 8, seed=x + 1)
    # --- ash: where the chandeliers came down, in the gallery, a film over the whole floor
    k3.ash(r, 21.0, c, 4.0, peak=1.0, seed=6)
    k3.ash(r, 5.0, 29.0, 2.6, peak=1.2, seed=7, y0=GAL + 1)
    k3.ash(r, 35.0, 31.0, 2.4, peak=1.2, seed=8)
    k3.ash_film(r, 3, 7, 37, 33, share=0.32, seed=9)
    k3.ash_film(r, 3, 7, 9, 33, share=0.4, seed=10, y0=GAL + 1)
    r.views = [((36.5, 2.8, c + 0.5), (8.0, 6.0, c + 0.5)), ((7.5, GAL + 2.9, 17.5), (34.0, 1.0, c + 0.5)),
               ((c + 0.5, 2.8, 4.5), (c + 0.5, 3.0, 32.0)), ((24.5, 2.6, 30.5), (12.0, 3.0, 12.0)),
               ((30.0, 1.8, c + 0.5), (14.0, 0.5, c + 0.5))]
    return r.finish()
