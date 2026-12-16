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


def _unpit(r, x1, z1, x2, z2, top, fill="blackstone"):
    """Rubble must not leave a pit one can drop into and not climb out of: raises every cell of the box that lies
    more than one below all of its neighbours (feet levels as the walk check sees them) until none does."""
    for _ in range(12):
        changed = False
        for z in range(z1, z2 + 1):
            for x in range(x1, x2 + 1):
                f = r.ground(x, z, top)
                if f is None:
                    continue
                nb = [r.ground(x + dx, z + dz, top) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))]
                nb = [v for v in nb if v is not None]
                if nb and min(nb) > f + 1 and r.is_air(x, f, z):
                    r.set(x, f, z, fill)
                    changed = True
        if not changed:
            return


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


@room
def f3_burnt_library():
    """The Burnt Library: two storeys of presses round a reading well. The upper storey is a gallery on corbels
    the whole way round, a stair went up in each corner, and over the well stood the lantern that lit the readers'
    tables. Paper burns best. The north gallery fell into the well and its wreck is the way up now; the stair in
    the north-east went with it. The presses upstairs still smoulder in their books (the ember, never a flame), and
    the lantern's roof is open to the void. The librarian is still at the desk in the well."""
    r = k3.room("f3_burnt_library", 41, 26, depth=2, cls="LARGE", title="The Burnt Library")
    S, c = r.S, r.c
    G, TOPG, LAN = 7, 14, 18                                            # gallery floor, its ceiling, the lantern's
    r.carve(r.box(3, 1, 3, 37, G - 1, 37))                              # the ground storey
    k3.coffered(r, 3, 3, 37, 37, top=TOPG, pitch=4, ox=4, oz=4, y0=G + 1)   # the gallery storey
    k3.coffered(r, 13, 13, 27, 27, top=LAN, pitch=4, ox=13, oz=13)      # the well, up into the lantern
    r.carve(r.box(12, G, 5, 28, G, 12))                                 # the north gallery: fallen
    for (x1, z1, x2, z2) in ((3, 5, 4, 10), (5, 36, 11, 37), (29, 36, 35, 37)):
        r.carve(r.box(x1, G, z1, x2, G, z2))                            # the stair wells
    # (side, the wall's cell, where along it): presses in niches, two cells wide
    niches_lo = [("west", 2, z) for z in (24, 28, 32)] + [("east", 38, z) for z in (24, 28, 32, 14)] + \
                [("south", 38, x) for x in (14, 24)] + [("north", 2, x) for x in (7, 32)]
    niches_hi = [("west", 2, z) for z in (9, 13, 17, 23, 27, 31, 35)] + \
                [("east", 38, z) for z in (9, 13, 17, 23, 27, 31, 35)] + \
                [("south", 38, x) for x in (13, 17, 23, 27)] + [("north", 2, x) for x in (7, 12, 16, 24, 28, 33)]
    for (side, a, b) in niches_lo:
        x1, z1 = (a, b) if side in ("west", "east") else (b, a)
        r.carve(r.box(x1, 1, z1, x1 + (1 if side in ("north", "south") else 0), 4,
                      z1 + (1 if side in ("west", "east") else 0)))
    for (side, a, b) in niches_hi:
        x1, z1 = (a, b) if side in ("west", "east") else (b, a)
        r.carve(r.box(x1, G + 1, z1, x1 + (1 if side in ("north", "south") else 0), G + 3,
                      z1 + (1 if side in ("west", "east") else 0)))
    for (a, b) in ((12, 16), (12, 24), (28, 16), (28, 24), (16, 28), (24, 28)):
        r.carve(r.box(a, TOPG + 2, b, a, LAN - 1, b) if a in (12, 28) else r.box(a, TOPG + 2, b, a, LAN - 1, b))
    drop = k3.fallen_roof(r, 23.0, 17.0, 3.4, LAN + 2, seed=3, rz=3.0, peak=2.2, lean=(0.6, -0.4))
    r.door("MINX", deep=3)
    r.door("MAXX", deep=3)
    r.door("MAXZ", deep=3)
    floor, wall, ceil = k3.shell(r)
    k3.frame(r)
    k3.band(r, wall, G + 1)
    k3.band(r, wall & (r.Y > G), TOPG)
    k3.band(r, wall & (r.Y > TOPG), LAN)
    well = (r.X >= 13) & (r.X <= 27) & (r.Z >= 13) & (r.Z <= 27)
    k3.pilasters(r, wall & (r.Y > TOPG), xs=(13, 20, 27), zs=(13, 20, 27), y1=TOPG + 1, y2=LAN)
    kit.paint(r, ceil & (r.Y == G) & ((r.X % 4 == 0) | (r.Z % 4 == 0)), F3["beam"], 3.0, 24)   # the joists
    d = np.hypot(r.X - c, r.Z - c)
    kit.paint(r, floor & (r.Y == 0) & well & ((np.abs(r.X - c) == np.abs(r.Z - c)) | (r.X == c) | (r.Z == c)),
              F3["aisle"], 4.0)
    kit.paint(r, floor & (r.Y == 0) & (np.abs(d - 5.5) < 0.5), F3["gilt"])
    # --- the gallery's edge round the well: corbels under it, a balustrade on it
    for k in range(12, 29):
        for (x, z, face) in ((12, k, "west"), (28, k, "east"), (k, 28, "south"), (k, 12, "north")):
            if r.is_air(x, G, z) or not r.is_air(x, G - 1, z):
                continue
            inner = {"west": (x + 1, z), "east": (x - 1, z), "south": (x, z - 1), "north": (x, z + 1)}[face]
            if not r.is_air(inner[0], G, inner[1]):
                continue
            if k % 3 == 0:
                r.set(x, G - 1, z, stair(F3["stair"], face, top=True))
            if r.is_air(x, G + 1, z):
                r.set(x, G + 1, z, "polished_blackstone_brick_wall" if k % 4 else "polished_blackstone")
    for (x1, z1, x2, z2) in ((5, 35, 11, 35), (29, 35, 35, 35), (5, 5, 5, 10)):
        for z in range(z1, z2 + 1):
            for x in range(x1, x2 + 1):
                if not r.is_air(x, G, z) and r.is_air(x, G + 1, z):
                    r.set(x, G + 1, z, "polished_blackstone_brick_wall")   # round the stair wells
    # --- the stairs: south-west, south-east and north-west whole; the north-east went with the gallery
    k3.steps(r, 11, 1, 37, "west", G, width=2)
    k3.steps(r, 29, 1, 36, "east", G, width=2)
    k3.steps(r, 3, 1, 11, "north", G, width=2)
    k3.steps(r, 36, 1, 11, "north", 3, width=2)
    # --- the wreck of the north gallery: the way up now, rough steps of rubble to the ledge along the wall
    tot = sum(wt for _, wt in F3["rubble"])
    tilt = ("north", "south", "east", "west")
    hf, way = {}, {}
    for z in range(5, 14):
        way[z] = c + int(round(2.6 * math.sin(z * 0.85)))              # the way up winds through the wreck
        for x in range(12, 29):
            n = core.hash01(x, 31, z, r.seed)
            n2 = core.hash01(x // 2, 33, z // 2, r.seed)
            base = max(0, min(G, 13 - z))
            if abs(x - way[z]) <= 1:
                hf[x, z] = base
            else:
                h = base + int(round((n - 0.62) * 3.2 + (n2 - 0.5) * 1.6)) - (abs(x - c) > 7)
                hf[x, z] = max(0, min(G + 1, h))
    for _ in range(4):                                                  # no pit in it that one cannot climb out of
        for (x, z), h in list(hf.items()):
            if abs(x - way[z]) <= 1:
                continue
            nb = [hf.get((x + dx, z + dz), 0 if (x + dx, z + dz) not in hf and z + dz > 13 else G)
                  for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))]
            if min(nb) > h + 1:
                hf[x, z] = min(nb) - 1
    for z in range(5, 14):
        for x in range(12, 29):
            h = hf[x, z]
            for y in range(1, h + 1):
                if r.is_air(x, y, z):
                    pick = core.hash01(x, y, z, r.seed + 5) * tot
                    acc = 0.0
                    for name, wt in F3["rubble"]:
                        acc += wt
                        if pick < acc:
                            r.set(x, y, z, name)
                            break
            if abs(x - way[z]) > 1 and r.is_air(x, h + 1, z) and h + 1 < G + 2:
                m = core.hash01(x, 35, z, r.seed)
                if m < 0.22:
                    r.set(x, h + 1, z, slab("polished_blackstone_brick" if m < 0.1 else "blackstone"))
                elif m < 0.34:
                    r.set(x, h + 1, z, stair(F3["stair"], tilt[int(m * 97) % 4], top=m < 0.28))
                elif m < 0.4:
                    r.set(x, h + 1, z, "polished_blackstone_bricks")   # a piece of the gallery's floor
    _unpit(r, 12, 5, 28, 13, G + 2)
    # --- pads, loot
    r.loot = (17, 21)
    for p in ((16, 16), (16, 24), (24, 24), (7, 15), (7, 26), (33, 16), (33, 26), (14, 32), (26, 32)):
        r.pad(*p)
    for p in ((7, 8), (33, 8), (7, 30), (33, 30), (c, 33), (8, c), (32, c)):
        r.pad(p[0], p[1], G)
    # --- the reading well: the librarian at the desk, the readers' tables round it
    r.stand("dgn3_desk", c, 21, yaw=180.0, scale=1.3)
    r.stand("dgn3_clerk", c, 22, yaw=180.0, scale=1.05)
    for (x, z, yaw) in ((c - 1, 21, 40.0), (c + 1, 20, 200.0)):
        r.stand("dgn3_papers", x, z, yaw=yaw, scale=1.0)
    for (x, z) in ((15, 19), (25, 26)):
        r.stand("dgn3_table_long", x, z, yaw=90.0, scale=1.0)
        r.stand("dgn3_chair_ash" if x < c else "dgn3_chair", x - 1, z, yaw=270.0, scale=1.0, dx=0.1)
        r.stand("dgn3_chair_fallen", x + 1, z + 1, yaw=130.0, scale=1.0)
    # --- the bands of the ground storey: tables, presses in their niches, those who tried to save the books
    for (x, z, yaw) in ((7, 33, 0.0), (33, 33, 0.0), (33, 7, 90.0)):
        r.stand("dgn3_table_long", x, z, yaw=yaw, scale=1.0)
    r.stand("dgn3_chair_ash", 6, 32, yaw=180.0, scale=1.0)
    r.stand("dgn3_chair_ash", 34, 34, yaw=0.0, scale=1.0)
    r.stand("dgn3_chair_fallen", 32, 8, yaw=250.0, scale=1.0)
    for (side, a, b) in niches_lo:
        x, z = (a, b) if side in ("west", "east") else (b, a)
        name = "dgn3_shelves" if core.hash01(a, 7, b, r.seed) < 0.75 else "dgn3_press"
        r.on_wall(name, x, 1, z, side, scale=2.0, slide=0.5)
    for i, (side, a, b) in enumerate(niches_hi):
        x, z = (a, b) if side in ("west", "east") else (b, a)
        if i % 2 == 0:
            r.on_wall("dgn3_shelves_ember", x, G + 1, z, side, scale=1.5, level=10, slide=0.5)
        else:
            r.on_wall("dgn3_shelves", x, G + 1, z, side, scale=1.5, slide=0.5)
    r.stand("dgn3_ash_kneel", 31, 14, yaw=270.0, scale=1.0)            # arms full, by the presses
    r.stand("dgn3_ash_stand", 9, 27, yaw=_yaw_to(9, 27, 2, 28), scale=1.0)
    r.stand("dgn3_ash_stand", 30, 30, y=G + 1, yaw=_yaw_to(30, 30, 38, 27), scale=1.0)   # upstairs, at a press
    r.stand("dgn3_ash_heap", 9, 31, y=G + 1, yaw=120.0, scale=1.2)
    # --- the wreck: the gallery's beams across it, chips, the north-east stair choked
    k3.free(r, (17, 21), (c, 21), (c, 22))
    for (x, z, yaw, sc) in ((13, 10, 60.0, 1.6), (27, 11, 120.0, 1.5), (21, 10, 15.0, 1.4)):
        r.stand("dgn3_beam_fallen", x, z, y=r.ground(x, z, G + 2), yaw=yaw, scale=sc)
    r.stand("dgn3_chips", 21, 14, yaw=30.0, scale=1.1)
    drop()
    k3.heap(r, 35.5, 9.0, 3.0, 3.6, seed=6, climb=3)
    # --- light: the chandelier in the lantern, bowls in the well and the bands, sconces, seams
    k3.chandelier(r, 17, 23, drop=9, level=14, scale=2.6)
    for (x, z) in ((14, 14), (26, 26), (14, 26), (7, 12), (7, 21), (33, 21), (33, 12), (12, 33), (28, 33),
                   (17, 33), (23, 33)):
        k3.bowl(r, x, z, level=12, scale=1.1)
    for (x, z) in ((10, 10), (30, 10), (10, 30), (30, 30), (c, 30), (10, c), (30, c)):
        k3.bowl(r, x, z, y=G + 1, level=11, scale=1.0)
    for (x, z, side) in ((3, 16, "west"), (37, 18, "east"), (37, 26, "east"), (12, 37, "south"), (28, 37, "south"),
                         (3, 14, "west"), (3, 26, "west"), (3, 30, "west"), (37, 30, "east"), (10, 3, "north"),
                         (31, 3, "north"), (37, 4, "east")):
        k3.sconce(r, x, 3, z, side, level=10)
    for x in (14, 26):
        k3.sconce(r, x, G + 3, 3, "north", level=11)                    # over the ledge the wreck climbs to
    for x in (17, 23):
        k3.bowl(r, x, 4, y=G + 1, level=11, scale=1.0)
    for (x, z) in ((18, 26), (16, 14), (10, 17)):
        k3.seam(r, x, z, yaw=30.0 * x, scale=2.0, level=8)
    # --- the fire's work: the upper storey burnt hottest, the lantern's drum black, the gilding run
    k3.scorch(r, (floor | wall | ceil) & (r.Y > G), c, c, 16.0, top=14, y0=G, seed=3)
    k3.scorch(r, floor | wall | ceil, 20, 8, 7.0, top=16, seed=4)
    for (x, z) in ((12, 16), (28, 24)):
        k3.slag(r, x, z, TOPG + 1, LAN, seed=x)
    for (side, a, b) in niches_lo[:3]:
        k3.slag(r, a - 1 if side == "west" else a, b - 1, 1, 5, seed=b)
    # --- ash: leaf ash, deep in the corners and on the wreck, a film on both floors
    for (x, z, yaw) in ((9, 18, 20.0), (31, 25, 140.0), (13, 31, 250.0), (24, 30, 80.0)):
        r.stand("dgn3_papers", x, z, yaw=yaw, scale=1.1)
    for (x, z, yaw) in ((6, 24, 60.0), (34, 15, 300.0)):
        r.stand("dgn3_papers", x, z, y=G + 1, yaw=yaw, scale=1.1)
    k3.ash(r, 5.0, 34.0, 2.8, peak=1.4, seed=9)
    k3.ash(r, 35.0, 34.5, 2.6, peak=1.3, seed=10)
    k3.ash(r, 20.0, 9.0, 5.0, peak=1.2, seed=11, climb=G)
    k3.ash(r, 34.0, 33.0, 3.0, peak=1.3, seed=12, y0=G + 1)
    k3.ash(r, 6.0, 6.0, 2.6, peak=1.4, seed=13, y0=G + 1)
    k3.ash_film(r, 3, 3, 37, 37, share=0.4, seed=14)
    k3.ash_film(r, 3, 3, 37, 37, share=0.45, seed=15, y0=G + 1)
    _unpit(r, 12, 5, 28, 13, G + 3)
    r.views = [((c + 0.5, 2.8, 36.0), (c + 0.5, 6.0, 12.0)), ((7.5, G + 2.7, 32.5), (24.0, 8.0, 14.0)),
               ((c + 0.5, 2.6, 15.5), (c + 0.5, 6.0, 4.0)), ((16.5, 2.6, 25.5), (22.0, 20.0, 17.0)),
               ((35.5, 2.7, c + 0.5), (8.0, 6.0, c + 0.5)), ((33.5, G + 2.7, 33.5), (8.0, 9.0, 8.0))]
    return r.finish()


# ---------------------------------------------------------------------------------------------------- HUGE
@room
def f3_hall_of_audience():
    """The Hall of Audience: the approach to the throne. Five aisles between four rows of great piers, the long
    runner up the nave from the south doors to the north, stands at the sides where the orders of the court were
    ranged. The court was here, kneeling towards the north, when the roof came down: half of it lies in a ridge
    right across the hall, the piers under it snapped, the void over the gap. The court kneels there yet, rank on
    rank, on both sides of the ridge."""
    r = k3.room("f3_hall_of_audience", 51, 24, depth=2, cls="HUGE", title="The Hall of Audience")
    S, c = r.S, r.c
    TOP = 14
    rows = ((8, 10), (16, 18), (32, 34), (40, 42))                     # the pier rows (x from, to)
    pz = (8, 16, 24, 32, 40)                                            # the piers along them (z from; 3 x 3)
    RZ = 17                                                             # where the ridge lies
    k3.coffered(r, 3, 3, 47, 47, top=TOP, pitch=4, ox=3, oz=3)
    hole = k3.breach_roof(r, c, RZ, 20.0, TOP + 2, seed=4, rz=3.2, spread=3)
    for side in core.SIDES:
        r.door(side, deep=3)
    floor, wall, ceil = k3.shell(r)
    k3.frame(r)
    k3.band(r, wall, 6)
    k3.band(r, wall, TOP - 1)
    k3.pilasters(r, wall & ((r.X <= 2) | (r.X >= 48)), zs=pz + (12, 20, 28, 36, 44), y1=1, y2=TOP)
    k3.pilasters(r, wall & ((r.Z <= 2) | (r.Z >= 48)), xs=(9, 17, 33, 41), y1=1, y2=TOP)
    # --- the stands of the orders, two steps up along both side walls (cut where the side doors come in)
    for (z1, z2) in ((3, 21), (29, 47)):
        k3.dais(r, 3, z1, 7, z2, tiers=2, open=("east", "north", "south") if z1 > 3 else ("east", "south"),
                edge=None)
        k3.dais(r, 43, z1, 47, z2, tiers=2, open=("west", "north", "south") if z1 > 3 else ("west", "south"),
                edge=None)
    # --- the great piers; under the ridge they snapped
    for (x1, x2) in rows:
        for z in pz:
            under = abs(z + 1 - RZ) <= 2
            k3.pier(r, x1, z, 1, TOP, w=3, band=True, broken=(4 + (x1 % 3)) if under else None)
        k3.beam(r, x1 + 1, 3, x1 + 1, 47, TOP)
    # --- the ridge of the fallen roof across the hall; a saddle over it up the nave
    tot = sum(wt for _, wt in F3["rubble"])
    for z in range(RZ - 5, RZ + 6):
        for x in range(3, 48):
            n = core.hash01(x, 41, z, r.seed)
            n2 = core.hash01(x // 3, 43, z // 2, r.seed)
            saddle = abs(x - c) <= 2
            peak = 3.0 if saddle else 4.6 + 2.4 * n2 + (1.2 if abs(x - c) > 14 else 0.0)
            prof = 1.0 - abs(z - RZ) / 5.4
            h = int(math.floor(peak * prof)) if saddle else int(math.floor(peak * prof + (n - 0.5) * 1.6))
            for y in range(1, max(0, h) + 1):
                if r.is_air(x, y, z):
                    pick = core.hash01(x, y, z, r.seed + 7) * tot
                    acc = 0.0
                    for name, wt in F3["rubble"]:
                        acc += wt
                        if pick < acc:
                            r.set(x, y, z, name)
                            break
            top = max(0, h) + 1
            m = core.hash01(x, 45, z, r.seed)
            if not saddle and h > 0 and r.is_air(x, top, z):
                if m < 0.18:
                    r.set(x, top, z, slab("polished_blackstone_brick" if m < 0.08 else "blackstone"))
                elif m < 0.26:
                    r.set(x, top, z, stair(F3["stair"], ("north", "east", "south", "west")[int(m * 89) % 4],
                                           top=m < 0.22))
    # --- the runner up the nave: crimson cloth, burnt through in places, gilt studs either side
    kit.paint(r, floor & (r.Y == 0) & ((r.X == c - 3) | (r.X == c + 3)) & (r.Z % 2 == 0), F3["gilt"])
    kit.paint(r, floor & (r.Y == 0) & (np.abs(r.X - c) <= 2), F3["aisle"], 4.0)
    # --- pads, loot
    r.loot = (c, 44)
    for p in ((20, 31), (30, 31), (20, 39), (30, 39), (13, 31), (37, 35), (13, 39), (37, 43), (c, 8), (19, 10),
              (31, 10), (13, 6), (37, 6)):
        r.pad(*p)
    for p in ((5, 9), (45, 9), (5, 40), (45, 40)):
        r.pad(p[0], p[1], 2)
    # --- the court, kneeling toward the north, rank on rank; behind the ridge too, and some under it
    ranks = [(x, z) for z in (29, 33, 37, 41) for x in (13, 20, 30, 37)] + [(13, 10), (37, 10), (20, 6), (30, 6),
                                                                            (13, 4), (37, 4)]
    for i, (x, z) in enumerate(ranks):
        h = core.hash01(x, 47, z, r.seed)
        if h < 0.1 and z > RZ:
            r.stand("dgn3_ash_heap", x, z, yaw=h * 3600.0, scale=1.3)
            continue
        r.stand("dgn3_ash_rank", x, z, yaw=(h - 0.5) * 8.0, scale=1.1, dx=(h - 0.5) * 0.4)
    for (x, z, y) in ((5, 33, 3), (5, 37, 3), (45, 33, 3), (45, 37, 3), (4, 12, 3), (46, 6, 3)):
        r.stand("dgn3_ash_stand", x, z, y=y, yaw=_yaw_to(x, z, c, 2), scale=1.0)   # the orders on their stands
    # --- the north end: the doors to the throne between two of the old line, banners down the side walls
    r.stand("dgn3_statue_king", 19, 4, yaw=20.0, scale=1.2)
    r.stand("dgn3_statue_king_b", 31, 4, yaw=340.0, scale=1.2)
    for z in (12, 36, 44):
        r.on_wall("dgn3_banner", 3, 8, z, "west", scale=2.0)
        r.on_wall("dgn3_banner", 47, 8, z, "east", scale=2.0)
    for x in (13, 37):
        r.on_wall("dgn3_banner", x, 8, 3, "north", scale=2.2)
    # --- the wreck of the roof: beams on it, chips, ember in the cracks; then the runner on what floor is left
    for (x, z, yaw, sc) in ((14, RZ - 1, 80.0, 2.0), (36, RZ + 1, 100.0, 2.0), (c - 6, RZ + 3, 20.0, 1.6),
                            (c + 7, RZ - 3, 160.0, 1.7)):
        g = r.ground(x, z, TOP)
        r.stand("dgn3_beam_fallen", x, z, y=g if g is not None else 1, yaw=yaw, scale=sc)
    taken = k3._taken(r)
    for z in range(3, 48):
        for x in range(c - 2, c + 3):
            if (x, z) in taken or not r.is_air(x, 1, z) or r.is_air(x, 0, z):
                continue
            h = core.hash01(x, 49, z, r.seed)
            n = core.hash01(x // 2, 50, z // 3, r.seed)
            edge = abs(x - c) == 2
            if n < 0.16 or h < 0.07 or (edge and h < 0.3):
                continue                                                # burnt through
            if edge or h < 0.24 or n < 0.28:
                block = "black_carpet" if h < 0.6 else "brown_carpet"   # scorched, its hem gone first
            else:
                block = "red_carpet" if h < 0.82 else "brown_carpet"
            r.set(x, 1, z, block)
    # --- light: chandeliers down the nave and the aisles, bowls along the runner and at the stands, sconces
    for z in (8, 32, 42):
        k3.chandelier(r, c, z, drop=4, level=14, scale=2.6)
    for (x, z) in ((13, 26), (37, 26), (13, 44), (37, 44), (13, 8), (37, 8)):
        k3.chandelier(r, x, z, drop=4, level=13, scale=2.0)
    for (x, z) in ((13, 35), (37, 39), (11, 6), (39, 6)):
        k3.bowl(r, x, z, level=12, scale=1.1)                           # among the ranks in the aisles
    for z in (27, 35, 45, 5, 11):
        k3.bowl(r, c - 4, z, level=12, scale=1.2)
        k3.bowl(r, c + 4, z, level=12, scale=1.2)
    for (x, z) in ((7, 30), (43, 30), (7, 46), (43, 46), (7, 4), (43, 4)):
        k3.bowl(r, x, z, y=2 if x in (7, 43) else 1, level=12, scale=1.1)
    for (x1, x2) in rows:
        for z in (24, 32, 40, 8):
            for (x, side) in ((x1 - 1, "east"), (x2 + 1, "west")):
                if r.is_air(x, 4, z + 1):
                    k3.sconce(r, x, 4, z + 1, side, level=11)
    for (x, z) in ((10, 20), (24, 14), (40, 15), (30, 21)):
        g = r.ground(x, z, TOP)
        if g is not None and r.is_air(x, g, z):
            k3.seam(r, x, z, y=g, yaw=x * 25.0, scale=2.0, level=9)
    # --- the fire's work
    k3.scorch(r, floor | wall | ceil, c, RZ, 16.0, top=18, seed=3)
    k3.scorch(r, floor | wall, 8, 40, 5.0, top=8, seed=5)
    for x in (9, 17, 33, 41):
        k3.slag(r, x, 48, 2, 9, seed=x)
    # --- ash: down the ridge's flanks, in the corners, a film everywhere
    k3.ash(r, 14.0, RZ + 5, 4.0, peak=1.2, seed=6, climb=3)
    k3.ash(r, 36.0, RZ - 5, 4.0, peak=1.2, seed=7, climb=3)
    k3.ash(r, 46.0, 46.0, 2.6, peak=1.4, seed=8, y0=3)
    k3.ash_film(r, 3, 3, 47, 47, share=0.3, seed=9, climb=2)
    _unpit(r, 3, RZ - 7, 47, RZ + 7, TOP)
    r.views = [((c + 0.5, 2.8, 46.5), (c + 0.5, 6.0, 4.0)), ((c + 0.5, 5.7, RZ + 0.5), (c + 0.5, 3.0, 47.0)),
               ((5.5, 4.7, 44.5), (30.0, 3.0, 20.0)), ((c + 0.5, 2.7, 4.5), (c + 0.5, 6.0, 40.0)),
               ((13.5, 2.6, 34.5), (30.0, 14.0, RZ)), ((46.5, 2.7, 25.5), (24.0, 3.0, 38.0))]
    return r.finish()


@room
def f3_processional():
    """The Broken Processional: the court's processional way, a causeway between two terraces over the lower hall,
    with bridges off it to the side doors. The lower hall is gone. It fell out of the island with everything in
    it, and under the causeway there is nothing now: the piers hang into the dark, broken off, and below them the
    void (whoever falls is lost to it and wakes at the door he came in by). The procession was crossing when it
    happened. Half of it is still on the causeway, as ash; the rest went down with the balustrade."""
    D = 12
    r = k3.room("f3_processional", 51, 24, depth=D, cls="HUGE", title="The Broken Processional")
    S, c = r.S, r.c
    TOP = 14
    Z1, Z2 = 13, 37                                                     # the abyss, between the terraces
    k3.coffered(r, 3, 3, 47, 47, top=TOP, pitch=4, ox=5, oz=5)
    # the structures that still span it: causeway, the two bridges, the piers under them
    deck = r.box(22, -1, Z1, 28, 0, Z2) | r.box(29, -1, 23, 42, 0, 27) | r.box(8, -1, 24, 21, 0, 26)
    land = r.box(3, -1, 19, 7, 0, 31) | r.box(43, -1, 19, 47, 0, 31)
    piers = np.zeros(r.air.shape, bool)
    for z in (17, 25, 33):
        for (x1, x2) in ((22, 23), (27, 28)):
            foot = -6 - int(core.hash01(x1, 3, z, r.seed) * 4)
            piers |= r.box(x1, foot, z, x2, -2, z + 1)
    for x in (14, 35):
        piers |= r.box(x, -5 - int(core.hash01(x, 5, 1, r.seed) * 3), 24 if x < c else 23, x + 1, -2,
                       26 if x < c else 27)
    keep = deck | land | piers
    abyss = r.box(3, -D, Z1, 47, 0, Z2) & ~keep
    r.carve(abyss)
    k3.void(r, abyss & (r.Y < 0) & ~r.box(3, -D, Z1 - 1, 47, -D, Z2 + 1))
    r.abyss = np.zeros((S, S), bool)
    r.abyss[Z1:Z2 + 1, 3:48] = ~keep[0, Z1:Z2 + 1, 3:48]
    hole = k3.breach_roof(r, c, c, 9.0, TOP + 2, seed=6, rz=7.0, spread=3)
    for side in core.SIDES:
        r.door(side, deep=3)
    floor, wall, ceil = k3.shell(r)
    k3.frame(r)
    k3.band(r, wall & (r.Y > 0), 6)
    k3.band(r, wall & (r.Y > 0), TOP - 1)
    k3.pilasters(r, wall & (r.Y > 0), xs=(9, 17, 33, 41), zs=(9, 17, 33, 41), y1=1, y2=TOP)
    # the lower hall's broken edge: a little masonry before the dark, the springing of its lost vault
    kit.paint(r, wall & (r.Y >= -3) & (r.Y <= -1) & ~piers, [("polished_blackstone_bricks", 4),
                                                             ("cracked_polished_blackstone_bricks", 2),
                                                             ("blackstone", 1.5)], 2.0, 52)
    kit.paint(r, (floor | wall | ceil) & piers, F3["pier"], 3.0, 53)
    kit.paint(r, floor & (r.Y == 0) & r.box(23, 0, Z1, 27, 0, Z2), F3["aisle"], 4.0)
    kit.paint(r, floor & (r.Y == 0) & r.box(23, 0, 3, 27, 0, 47), F3["aisle"], 4.0)
    kit.paint(r, floor & (r.Y == 0) & ((r.X == 22) | (r.X == 28)) & (r.Z % 2 == 0), F3["gilt"])
    # --- balustrades: the causeway's, the bridges', the terraces' edges; gaps where it went down
    def rail(x, z, k):
        if not r.is_air(x, 1, z) or r.is_air(x, 0, z):
            return
        h = core.hash01(x, 7, z, r.seed)
        if h < 0.16:
            return                                                      # gone
        r.set(x, 1, z, "polished_blackstone" if k % 4 == 0 else "polished_blackstone_brick_wall")
    for z in range(Z1, Z2 + 1):
        if not 23 <= z <= 27:
            rail(22, z, z)
            rail(28, z, z)
    for x in list(range(29, 43)):
        rail(x, 23, x)
        rail(x, 27, x)
    for x in range(8, 22):
        rail(x, 24, x)
        rail(x, 26, x)
    for x in range(3, 48):
        if not 22 <= x <= 28:
            rail(x, Z1 - 1, x)
            rail(x, Z2 + 1, x)
    for z in range(19, 32):
        if not 24 <= z <= 26:
            rail(8, z, z)
        if not 23 <= z <= 27:
            rail(42, z, z)
    # --- pads, loot
    r.loot = (c, 44)
    for p in ((c, 16), (c, 21), (c, 29), (c, 34), (c, c), (10, 8), (40, 8), (18, 6), (32, 6), (10, 42), (40, 42),
              (18, 44), (32, 44), (5, 22), (45, 28), (14, c), (36, c)):
        r.pad(*p)
    # --- the procession, half of it still crossing; the heads of the causeway between the old line
    walkers = ((24, 31, "dgn3_ash_stand"), (26, 30, "dgn3_ash_stand"), (24, 27, "dgn3_ash_kneel"),
               (26, 22, "dgn3_ash_stand"), (24, 19, "dgn3_ash_heap"), (26, 18, "dgn3_ash_stand"),
               (24, 14, "dgn3_ash_stand"), (27, 35, "dgn3_ash_heap"))
    for (x, z, name) in walkers:
        h = core.hash01(x, 9, z, r.seed)
        r.stand(name, x, z, yaw=180.0 + (h - 0.5) * 30.0, scale=1.0 if name != "dgn3_ash_heap" else 1.2)
    r.stand("dgn3_ash_kneel", 27, 24, yaw=90.0, scale=1.0)              # looking over the edge for the others
    for (x, z, yaw) in ((20, 11, 160.0), (30, 11, 200.0), (20, 39, 20.0), (30, 39, 340.0)):
        r.stand("dgn3_statue_king" if x < c else "dgn3_statue_king_b", x, z, yaw=yaw, scale=1.15)
    r.stand("dgn3_beam_fallen", 23, 33, yaw=170.0, scale=1.6)
    for (x, z) in ((23, 20), (27, 31), (35, 26)):
        r.stand("dgn3_chips", x, z, yaw=x * 40.0, scale=1.0)
    for x in (9, 17, 33, 41):
        r.on_wall("dgn3_banner", x, 6, 3, "north", scale=2.2)
        r.on_wall("dgn3_banner", x, 6, 47, "south", scale=2.2)
    # --- light: ember on the causeway's posts, chandeliers over the terraces, sconces; the abyss has none
    for z in range(Z1 - 1, Z2 + 2):
        for x in (22, 28):
            if z % 4 == 0 and r.name(x, 1, z) == "polished_blackstone":
                k3.bowl(r, x, z, y=2, level=13, scale=1.0)
    for x in range(32, 43, 4):
        for z in (23, 27):
            if r.name(x, 1, z) == "polished_blackstone":
                k3.bowl(r, x, z, y=2, level=12, scale=1.0)
    for x in range(8, 22, 4):
        for z in (24, 26):
            if r.name(x, 1, z) == "polished_blackstone":
                k3.bowl(r, x, z, y=2, level=12, scale=1.0)
    for (x, z) in ((12, 7), (38, 7), (12, 43), (38, 43), (c, 7), (c, 43)):
        k3.chandelier(r, x, z, drop=7, level=14, scale=2.2)
    for (x, z, side) in ((3, 6, "west"), (3, 44, "west"), (47, 6, "east"), (47, 44, "east"), (3, 22, "west"),
                         (3, 28, "west"), (47, 22, "east"), (47, 28, "east"), (18, 3, "north"), (32, 3, "north"),
                         (18, 47, "south"), (32, 47, "south"), (6, 3, "north"), (44, 3, "north"), (6, 47, "south"),
                         (44, 47, "south")):
        k3.sconce(r, x, 3, z, side, level=11)
    for (x, z) in ((18, 9), (32, 9), (18, 41), (32, 41), (8, 5), (42, 5), (8, 45), (42, 45)):
        k3.bowl(r, x, z, level=12, scale=1.1)
    for (x, z) in ((c - 2, 25), (c + 2, 25)):
        k3.bowl(r, x, z, level=12, scale=1.1)                            # at the crossing
    k3.bowl(r, 6, 30, level=12)
    k3.bowl(r, 44, 20, level=12)
    # --- the fire's work, the ash
    k3.scorch(r, floor | wall | ceil, c, c, 14.0, top=16, seed=3)
    for x in (9, 41):
        k3.slag(r, x, 2, 2, 8, seed=x)
    k3.ash(r, 10.0, 44.0, 3.0, peak=1.3, seed=7)
    k3.ash(r, 42.0, 5.0, 3.0, peak=1.3, seed=8)
    k3.ash_film(r, 3, 3, 47, 47, share=0.35, seed=9)
    r.views = [((c + 0.5, 2.8, 46.0), (c + 0.5, 1.0, 6.0)), ((c + 0.5, 2.7, 25.5), (8.0, -6.0, 18.0)),
               ((45.5, 2.7, 25.5), (8.0, 2.0, 25.5)), ((10.5, 2.7, 10.5), (32.0, -4.0, 30.0)),
               ((c + 0.5, 2.7, 12.0), (c + 0.5, 14.0, 26.0)), ((c + 3.0, 2.6, 30.5), (40.0, -10.0, 34.0))]
    return r.finish()
