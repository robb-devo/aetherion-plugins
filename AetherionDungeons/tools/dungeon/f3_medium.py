"""Floor 3, the Throne of Ashes: rooms, part medium. See floor3.py (the floor's story, look and the room list PLAN)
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


def _round_floor(r, cx, cz, rad, y=1, ring=None):
    """A round platform one step high: slab at its rim, polished deepslate inside, a gilt ring at `ring`."""
    for z in range(int(cz - rad - 1), int(cz + rad + 2)):
        for x in range(int(cx - rad - 1), int(cx + rad + 2)):
            d = math.hypot(x - cx, z - cz)
            if d < rad - 0.9:
                b = "polished_deepslate"
                if ring and abs(d - ring) < 0.55:
                    b = F3["gilt"]
                elif d < 1.0 or (abs(x - cx) == abs(z - cz) and d < ring - 0.6 if ring else False):
                    b = "chiseled_polished_blackstone"
                r.set(x, y, z, b)
            elif d < rad + 0.1:
                r.set(x, y, z, slab("polished_blackstone"))


# ---------------------------------------------------------------------------------------------------- MEDIUM
@room
def f3_robing_room():
    """The Robing Room: where the court dressed for the throne. A round dressing floor under a dome with the tall
    glasses standing round it, so that whoever stood there saw himself from every side; alcoves of robe stands; up
    a stair, the wardrobe loft with its presses. The robes burnt on their stands down to the wire they were shaped
    on, the glasses cracked and their silver ran, the loft burnt hottest. Three of the court are still here, half
    dressed, as ash: one of them before a glass."""
    r = k3.room("f3_robing_room", 31, 18, depth=2, cls="MEDIUM", title="The Robing Room")
    TOP, LOFT = 9, 5
    cx, cz = 18, 15
    k3.coffered(r, 2, 3, 27, 27, top=TOP, pitch=4, ox=2, oz=3)
    r.carve(kit.dome(r, cx + 0.5, cz + 0.5, 7.6, spring=TOP, rise=5))
    r.air &= ~r.box(2, 1, 4, 7, LOFT, 26)                               # the loft: a raised floor along the west
    for (x1, z1, x2, z2) in ((20, 1, 22, 2), (20, 28, 22, 29), (28, 5, 29, 7), (28, 23, 29, 25)):
        r.carve(r.box(x1, 1, z1, x2, 6, z2))                            # the alcoves of the robe stands
    for z in (8, 13, 18, 23):
        r.carve(r.box(1, LOFT + 1, z - 1, 1, LOFT + 3, z))              # bays for the presses in the loft's wall
    r.door("MINZ", deep=3)
    r.door("MAXZ", deep=3)
    r.door("MAXX", deep=3)
    floor, wall, ceil = k3.shell(r)
    k3.frame(r)
    k3.band(r, wall & (r.X >= 8), 6)
    k3.band(r, wall & (r.X <= 8) & (r.Y > LOFT), LOFT + 4)
    k3.pilasters(r, wall & (r.X >= 9), xs=(19, 23), zs=(4, 8, 22, 26), y1=1, y2=TOP)
    for (x1, z1, x2, z2) in ((20, 1, 22, 2), (20, 28, 22, 29), (28, 5, 29, 7), (28, 23, 29, 25)):
        for a in range(x1 - 1, x2 + 2) if z1 < 3 or z1 > 27 else range(z1 - 1, z2 + 2):
            for y in range(1, 8):
                xx, zz = (a, z1 - 1 if z1 > 27 else z2 + 1) if (z1 < 3 or z1 > 27) else (x1 - 1, a)
                if not r.is_air(xx, y, zz) and (y == 7 or a in (x1 - 1, x2 + 1, z1 - 1, z2 + 1)):
                    r.set(xx, y, zz, F3["band"] if y == 7 else F3["trim"])
    # the loft: its edge a balustrade, the stair up to it from the south
    for z in range(4, 27):
        if z not in (24, 25, 26) and r.is_air(7, LOFT + 1, z):
            r.set(7, LOFT + 1, z, "polished_blackstone_brick_wall")
    for z in (4, 10, 16, 22):
        r.set(7, LOFT + 1, z, "polished_blackstone")
        r.set(7, LOFT + 2, z, F3["gilt"])
    k3.steps(r, 12, 1, 26, "west", 5, width=3)
    for x in range(8, 13):
        r.set(x, 2 + (12 - x), 24, "polished_blackstone_brick_wall")
    # the dressing floor
    _round_floor(r, cx, cz, 4.4, ring=2.9)
    kit.paint(r, floor & (r.Y == 0) & (np.hypot(r.X - cx, r.Z - cz) >= 4.4) & (np.hypot(r.X - cx, r.Z - cz) < 5.5),
              F3["aisle"], 4.0)
    kit.paint(r, ceil & (r.Y >= TOP + 3) & (np.abs(np.hypot(r.X - cx - 0.5, r.Z - cz - 0.5) - 4.0) < 0.6), F3["gilt"])
    # --- pads, loot
    r.loot = (cx, 8)
    for p in ((12, 9), (24, 9), (12, 21), (24, 21), (24, 15), (11, 15), (16, 25)):
        r.pad(*p)
    r.pad(cx, cz, 1)
    for p in ((4, 9), (4, 18)):
        r.pad(p[0], p[1], LOFT)
    # --- the fire's work: the loft burnt hottest
    k3.free(r, *[(x, z) for x in range(8, 13) for z in range(23, 28)])
    k3.scorch(r, floor | wall | ceil, 4, 12, 7.5, top=11, seed=3)
    k3.scorch(r, floor | wall, 27, 24, 3.6, top=6, seed=4)
    for (x, z) in ((19, 3), (23, 3), (19, 27), (23, 27)):
        k3.slag(r, x, z - 1 if z < 15 else z + 1, 1, 6, seed=x + z)
    # --- light: the chandelier in the dome, bowls round the dressing floor, sconces, the loft's own
    k3.chandelier(r, cx, cz, drop=3, level=14, scale=2.2)
    for (x, z) in ((12, 11), (24, 11), (12, 19), (24, 19)):
        k3.bowl(r, x, z, level=12, scale=1.1)
    k3.bowl(r, 26, 4, level=11)
    k3.bowl(r, 26, 26, level=11)
    for (x, y, z, side, lv) in ((9, 3, 4, "north", 10), (10, 5, 27, "south", 10), (27, 3, 11, "east", 11),
                                (27, 3, 19, "east", 11), (15, 3, 27, "south", 10), (12, 3, 3, "north", 10),
                                (2, LOFT + 2, 6, "west", 11), (2, LOFT + 2, 25, "west", 10), (5, LOFT + 2, 4, "north", 10),
                                (2, LOFT + 2, 19, "west", 11)):
        k3.sconce(r, x, y, z, side, level=lv)
    k3.seam(r, 4, 12, y=LOFT + 1, yaw=80.0, scale=2.0, level=9)
    k3.seam(r, 14, 23, yaw=30.0, scale=1.8, level=8)
    # --- the glasses round the dressing floor, facing in; the robe stands in their alcoves and in the loft
    for i, a in enumerate((25.0, 90.0, 155.0, 205.0, 270.0, 335.0)):
        if i == 4:
            continue                                                    # the one that fell
        ang = math.radians(a)
        x, z = cx + 6.2 * math.cos(ang), cz + 6.2 * math.sin(ang)
        r.prop("dgn3_glass", x + 0.5, 1, z + 0.5, _yaw_to(x, z, cx, cz), 1.15)
    r.stand("dgn3_glass", 11, 14, yaw=200.0, scale=1.0, dx=0.2)        # down on its face? no: leaning, cracked
    for (x, z, yaw) in ((21, 1, 0.0), (21, 29, 180.0), (29, 6, 270.0), (29, 24, 270.0)):
        r.stand("dgn3_robe_stand", x, z, yaw=yaw, scale=1.15)
    for (x, z) in ((10, 5), (14, 5), (25, 7), (25, 23)):
        r.stand("dgn3_robe_stand", x, z, yaw=_yaw_to(x, z, cx, cz), scale=1.1)
    for z in (8, 13, 18, 23):
        r.on_wall("dgn3_press", 1, LOFT + 1, z, "west", scale=1.0, slide=-0.5)
    for (x, z) in ((5, 6), (5, 11), (5, 20)):
        r.stand("dgn3_robe_stand", x, z, y=LOFT + 1, yaw=270.0, scale=1.05)
    r.on_wall("dgn3_glass", 27, 1, 10, "east", scale=1.2)
    r.on_wall("dgn3_glass", 27, 1, 20, "east", scale=1.2)
    # --- the three of the court: before a glass, waiting in a chair, fallen on the dressing floor
    g = math.radians(335.0)
    r.stand("dgn3_ash_stand", 22, 12, yaw=_yaw_to(22, 12, cx + 6.2 * math.cos(g), cz + 6.2 * math.sin(g)), scale=1.0)
    r.stand("dgn3_chair_ash", 25, 13, yaw=110.0, scale=1.0)
    r.stand("dgn3_ash_kneel", 17, 13, y=2, yaw=330.0, scale=1.0)
    r.stand("dgn3_ash_heap", 19, 17, y=2, yaw=40.0, scale=0.9)
    r.stand("dgn3_ash_heap", 4, 14, y=LOFT + 1, yaw=120.0, scale=1.3)
    r.stand("dgn3_beam_fallen", 5, 16, y=LOFT + 1, yaw=80.0, scale=1.2)
    r.stand("dgn3_slag", 19, 5, yaw=20.0, scale=1.1)
    r.stand("dgn3_chips", 11, 13, yaw=60.0, scale=0.9)
    r.on_wall("dgn3_banner", 27, 6, 9, "east", scale=1.6)
    r.on_wall("dgn3_banner", 27, 6, 21, "east", scale=1.6)
    # --- ash: deep in the loft, a film on the floors
    k3.ash(r, 4.5, 13.0, 4.2, peak=1.3, seed=5, y0=LOFT + 1)
    k3.ash(r, 4.0, 22.0, 2.6, peak=1.2, seed=6, y0=LOFT + 1)
    k3.ash(r, 26.0, 25.0, 2.0, peak=1.1, seed=7)
    k3.ash_film(r, 2, 4, 7, 26, share=0.5, seed=8, y0=LOFT + 1)
    k3.ash_film(r, 8, 3, 27, 27, share=0.3, seed=9)
    r.views = [((cx + 0.5, 2.7, 27.5), (cx + 0.5, 4.0, 6.0)), ((4.5, LOFT + 2.7, 25.0), (20.0, 4.0, 10.0)),
               ((26.0, 2.7, 15.5), (8.0, 5.0, 15.5)), ((cx + 0.5, 2.8, 12.0), (cx + 0.5, 12.0, 15.5))]
    return r.finish()


@room
def f3_crown_chapel():
    """Chapel of the Crown: the palace chapel. A short nave under a pointed vault between two low aisles, a choir
    two steps up, and in it, before the altar, the rest where the crown lay on feast days. The roof over the choir
    went and the void stands over the altar; what fell lies to one side. The congregation still kneels in its pews,
    rank behind rank, as ash, towards a rest that is empty."""
    r = k3.room("f3_crown_chapel", 31, 20, depth=2, cls="MEDIUM", title="Chapel of the Crown")
    SPR, RISE = 7, 6
    r.carve(kit.hall(r, 10, 3, 20, 27, spring=SPR, rise=RISE, axis="z", pointed=True, ribs=(8, 12, 16, 20, 24)))
    for x1, x2 in ((4, 8), (22, 26)):
        k3.coffered(r, x1, 10, x2, 27, top=5, pitch=4, ox=x1, oz=11)    # the aisles, low
    for x in (9, 21):
        for z1, z2 in ((10, 11), (13, 15), (17, 19), (21, 23), (25, 27)):
            r.carve(r.box(x, 1, z1, x, 5, z2))
    hole = k3.fallen_roof(r, 16.0, 5.0, 3.6, SPR + RISE - 2, seed=5, rz=3.2, peak=1.6, lean=(2.4, 0.6), floor_y=3)
    r.door("MAXZ", deep=3)
    r.door("MINX", deep=4)
    r.door("MAXX", deep=4)
    floor, wall, ceil = k3.shell(r)
    k3.frame(r)
    k3.band(r, wall & (r.X >= 9) & (r.X <= 21), SPR)
    k3.band(r, wall & ((r.X <= 9) | (r.X >= 21)), 4)
    lit = ceil & (r.sub != r.w.id(core.W.norm(F3["void"])))            # the void's black lining stays black
    kit.paint(r, lit & np.isin(r.Z, (8, 12, 16, 20, 24)) & (r.X >= 10) & (r.X <= 20), F3["rib"])
    kit.paint(r, lit & (r.X == 15) & (r.Y >= SPR + RISE - 1), F3["band"])
    kit.paint(r, floor & (r.Y == 0) & (r.X >= 14) & (r.X <= 16) & (r.Z >= 9), F3["aisle"], 4.0)
    for x in (9, 21):                                                   # the arcade's capitals
        for z in (9, 12, 16, 20, 24):
            if not r.is_air(x, 5, z):
                r.set(x, 5, z, F3["gilt"])
    # the choir: two steps up, the altar against the north wall, the retable over it
    k3.dais(r, 10, 3, 20, 8, tiers=2, open=("south",), edge=F3["gilt"])
    for x in range(13, 18):
        r.set(x, 3, 3, F3["gilt"] if x == 15 else "polished_blackstone")
        r.set(x, 4, 3, slab("polished_blackstone") if x not in (13, 17) else "chiseled_polished_blackstone")
    for x in range(13, 18):
        for y in range(5, 9):
            if not r.is_air(x, y, 2) and (x in (13, 17) or y == 8):
                r.set(x, y, 2, F3["gilt"] if y == 8 and x == 15 else F3["band"])
    # --- pads, loot
    r.loot = (15, 9)
    for p in ((15, 13), (15, 19), (15, 24), (6, 11), (6, 23), (24, 11), (24, 23), (6, 17), (24, 18)):
        r.pad(*p)
    for p in ((13, 6), (17, 6)):
        r.pad(p[0], p[1], 2)
    # --- the crown's rest before the altar (nothing on it), the two kings who guard it
    r.stand("dgn3_crown_rest", 15, 5, y=3, yaw=0.0, scale=1.6)
    r.block_prop(15, 3, 5)
    r.stand("dgn3_statue_king", 11, 5, y=3, yaw=150.0, scale=1.0)
    r.stand("dgn3_statue_king_b", 19, 5, y=3, yaw=210.0, scale=1.0)
    k3.free(r, (15, 5), (15, 6), (14, 6), (16, 6), (15, 7), (12, 3), (18, 3), (19, 5), (19, 4))
    r.stand("dgn3_beam_fallen", 18, 6, y=3, yaw=100.0, scale=1.2)
    r.mark("shrine", 15, 3, 7)                                          # the oaths are sworn before the empty rest
    drop = hole
    drop()
    k3.scorch(r, floor | wall | ceil, 17, 5, 6.0, top=12, seed=6)
    k3.scorch(r, floor | wall, 24, 25, 3.4, top=5, seed=7)
    for (x, z) in ((13, 2), (17, 2)):
        k3.slag(r, x, z, 4, 8, seed=x)
    # --- the pews: three ranks a side in two blocks, the front pew of each empty, the congregation behind it
    for x in (12, 18):
        for block in ((12, 13, 14), (18, 19, 20), (24, 25)):
            for i, z in enumerate(block):
                h = core.hash01(x, 3, z, r.seed)
                name = "dgn3_pew" if i == 0 or h < 0.2 else "dgn3_pew_ash"
                r.stand(name, x, z, yaw=180.0, scale=1.0, dx=(-0.3 if x < 15 else 0.3))
    # --- light: bowls by the altar and at the choir steps, sconces down the arcade, two chandeliers in the nave
    k3.bowl(r, 12, 3, y=3, level=13, scale=1.0)
    k3.bowl(r, 18, 3, y=3, level=13, scale=1.0)
    k3.bowl(r, 10, 9, level=12, scale=1.1)
    k3.bowl(r, 20, 9, level=12, scale=1.1)
    k3.chandelier(r, 15, 15, drop=4, level=14, scale=2.0)
    k3.chandelier(r, 15, 22, drop=4, level=14, scale=2.0)
    k3.bowl(r, 7, 19, level=12, scale=1.0)
    k3.bowl(r, 23, 20, level=12, scale=1.0)
    k3.bowl(r, 7, 13, level=11, scale=1.0)
    k3.bowl(r, 23, 13, level=11, scale=1.0)
    for z in (13, 21):
        k3.sconce(r, 10, 4, z, "west", level=10)
        k3.sconce(r, 20, 4, z, "east", level=10)
    for (x, z, side) in ((4, 11, "west"), (4, 23, "west"), (26, 11, "east"), (26, 23, "east"), (6, 27, "south"),
                         (24, 27, "south"), (6, 10, "north"), (24, 10, "north")):
        k3.sconce(r, x, 3, z, side, level=10)
    k3.seam(r, 18, 10, yaw=60.0, scale=1.8, level=9)
    k3.seam(r, 24, 25, yaw=10.0, scale=2.0, level=8)
    # --- the rest of the congregation: in the aisles, one at the choir steps
    r.stand("dgn3_ash_kneel", 15, 10, yaw=0.0, scale=1.1)               # nearest the rest, facing it
    r.stand("dgn3_ash_kneel", 6, 14, yaw=0.0, scale=1.0)
    r.stand("dgn3_ash_kneel", 24, 15, yaw=10.0, scale=1.0)
    r.stand("dgn3_ash_stand", 25, 20, yaw=200.0, scale=1.0)
    r.stand("dgn3_ash_heap", 5, 20, yaw=30.0, scale=1.1)
    r.stand("dgn3_ash_heap", 23, 26, yaw=160.0, scale=1.2)
    r.stand("dgn3_chandelier_fallen", 7, 25, yaw=30.0, scale=1.3)
    r.on_wall("dgn3_banner", 10, 6, 5, "west", scale=1.6)
    r.on_wall("dgn3_banner", 20, 6, 5, "east", scale=1.6)
    # --- ash: under the hole, a film on the floors
    k3.ash(r, 19.0, 6.0, 1.8, peak=0.9, seed=8, y0=3)
    k3.ash(r, 24.0, 25.0, 2.4, peak=1.1, seed=9)
    k3.ash_film(r, 4, 9, 26, 27, share=0.3, seed=10)
    k3.ash_film(r, 10, 3, 20, 6, share=0.3, seed=11, y0=3)
    r.views = [((15.5, 2.8, 27.5), (15.5, 5.0, 4.0)), ((15.5, 4.8, 7.5), (15.5, 3.0, 24.0)),
               ((24.5, 2.6, 26.0), (12.0, 4.0, 10.0)), ((15.5, 3.4, 9.5), (15.5, 16.0, 4.0)),
               ((14.0, 2.9, 11.5), (15.5, 4.2, 3.0))]
    return r.finish()


@room
def f3_rolls_office():
    """The Rolls Office: where the rolls of names were kept, and struck (the Nameless of the prison began here).
    Two storeys: the clerks' desks in ranks on the floor, presses round the walls, and on a gallery round three
    sides the pigeonholes where every roll had its place. Paper burns best. Nothing is left of the rolls but the
    leaf ash, knee deep, and the iron of the presses; the gallery burnt through in its corner. One clerk is still at
    his desk."""
    r = k3.room("f3_rolls_office", 31, 18, depth=2, cls="MEDIUM", title="The Rolls Office")
    TOP, G = 11, 6
    k3.coffered(r, 2, 2, 28, 28, top=TOP, pitch=4, ox=3, oz=3)
    gallery = (r.box(2, G, 2, 5, G, 20) | r.box(25, G, 2, 28, G, 20) | r.box(2, G, 2, 28, G, 5)) \
        & ~r.box(23, G, 2, 26, G, 5)                                    # the corner that burnt through
    r.air &= ~gallery
    r.door("MINX", deep=3)
    r.door("MAXX", deep=3)
    r.door("MAXZ", deep=3)
    floor, wall, ceil = k3.shell(r)
    k3.frame(r)
    k3.band(r, wall, G - 1)
    k3.band(r, wall & (r.Y > G), G + 4)
    k3.pilasters(r, wall & (r.Y > G), xs=(7, 11, 19, 23), zs=(7, 11, 19), y1=G + 1, y2=TOP)
    kit.paint(r, floor & (r.Y == 0) & (r.X >= 14) & (r.X <= 16) & (r.Z >= 6), F3["aisle"], 4.0)
    # the gallery's edge: corbels under it, a balustrade on it, the stairs up at the south ends
    for z in range(2, 21):
        for x, face, inward in ((5, "west", 1), (25, "east", -1)):
            if r.is_air(x + inward, G, z) and not r.is_air(x, G, z):
                if z % 3 == 0 and r.is_air(x, G - 1, z):
                    r.set(x, G - 1, z, stair(F3["stair"], face, top=True))
                if r.is_air(x, G + 1, z):
                    r.set(x, G + 1, z, "polished_blackstone_brick_wall" if z % 4 else "polished_blackstone")
    for x in range(6, 25):
        if not r.is_air(x, G, 5) and r.is_air(x, G, 6):
            if x % 3 == 0 and r.is_air(x, G - 1, 5):
                r.set(x, G - 1, 5, stair(F3["stair"], "north", top=True))
            if r.is_air(x, G + 1, 5):
                r.set(x, G + 1, 5, "polished_blackstone_brick_wall" if x % 4 else "polished_blackstone")
    k3.steps(r, 2, 1, 26, "north", 6, width=3)
    k3.steps(r, 26, 1, 26, "north", 6, width=3)
    for z in range(21, 27):
        for x in (5, 25):
            r.set(x, 1 + (26 - z) + 1, z, "polished_blackstone_brick_wall")
    # --- pads, loot
    r.loot = (15, 9)
    for p in ((10, 12), (20, 12), (15, 17), (10, 22), (20, 22), (15, 24), (9, 8)):
        r.pad(*p)
    for p in ((4, 9), (27, 13), (12, 3), (18, 4)):
        r.pad(p[0], p[1], G)
    # --- the desks in three ranks facing north (the head clerk's before them), one clerk still at his
    desks = [(x, z) for z in (10, 15, 20) for x in (11, 15, 19)]
    for i, (x, z) in enumerate(desks):
        if (x, z) == (15, 15):
            continue
        h = core.hash01(x, 2, z, r.seed)
        r.stand("dgn3_desk", x, z, yaw=180.0 + (h - 0.5) * 14.0, scale=1.0, dx=(h - 0.5) * 0.3)
    r.stand("dgn3_desk", 15, 7, yaw=0.0, scale=1.25)                    # the head clerk's, facing the ranks
    r.stand("dgn3_desk", 15, 15, yaw=180.0, scale=1.0)
    r.stand("dgn3_clerk", 15, 16, yaw=180.0, scale=1.0)                 # the one who stayed
    # --- presses round the floor's walls, pigeonholes up on the gallery
    for z in (4, 8, 20):
        r.on_wall("dgn3_press", 2, 1, z, "west", scale=1.0)
        r.on_wall("dgn3_press", 28, 1, z, "east", scale=1.0)
    for x in (8, 12, 18):
        r.on_wall("dgn3_press", x, 1, 2, "north", scale=1.0)
    for z in (5, 8, 11, 14, 17):
        r.on_wall("dgn3_pigeonholes", 2, G + 1, z, "west", scale=1.0)
    for z in (8, 11, 14, 17):
        r.on_wall("dgn3_pigeonholes", 28, G + 1, z, "east", scale=1.0)
    for x in (6, 9, 12, 15, 18, 21):
        r.on_wall("dgn3_pigeonholes", x, G + 1, 2, "north", scale=1.0)
    # --- the fire's work: everything burnt; the gallery's corner went through
    k3.scorch(r, floor | wall | ceil, 24, 4, 7.0, top=14, seed=3)
    k3.scorch(r, floor | wall | ceil, 6, 12, 6.0, top=12, seed=4)
    k3.scorch(r, ceil, 15, 15, 9.0, top=30, y0=8, seed=5)
    k3.heap(r, 24.5, 4.0, 3.0, 2.0, seed=6)
    # --- light
    k3.chandelier(r, 13, 13, drop=2, level=14, scale=2.0)
    k3.chandelier(r, 17, 19, drop=2, level=14, scale=2.0)
    for (x, z) in ((8, 13), (22, 17), (8, 24), (22, 24), (13, 5), (17, 5)):
        k3.bowl(r, x, z, level=12, scale=1.0)
    for (x, z, side) in ((2, 11, "west"), (28, 4, "east"), (28, 18, "east"), (2, 2, "north"), (28, 2, "north")):
        k3.sconce(r, x, 3, z, side, level=10)
    for (x, z, side) in ((2, 19, "west"), (28, 19, "east"), (9, 2, "north"), (20, 2, "north"), (4, 2, "north"),
                         (2, 9, "west"), (28, 12, "east")):
        k3.sconce(r, x, G + 3, z, side, level=11)
    k3.bowl(r, 4, 15, y=G + 1, level=11, scale=1.0)
    k3.bowl(r, 26, 9, y=G + 1, level=11, scale=1.0)
    k3.seam(r, 12, 18, yaw=30.0, scale=2.0, level=8)
    k3.seam(r, 24, 9, yaw=110.0, scale=1.8, level=8)
    # --- the leaves, the ash: knee deep
    for (x, z, yaw) in ((12, 11, 20.0), (18, 18, 140.0), (9, 16, 250.0), (21, 10, 80.0), (16, 22, 300.0),
                        (4, 14, 30.0)):
        r.stand("dgn3_papers", x, z, y=1 if x > 5 else G + 1, yaw=yaw, scale=1.1)
    r.stand("dgn3_ash_kneel", 21, 7, yaw=40.0, scale=1.0)               # one who tried to save them
    r.stand("dgn3_ash_heap", 9, 20, yaw=10.0, scale=1.2)
    r.stand("dgn3_beam_fallen", 23, 8, yaw=200.0, scale=1.3)
    k3.ash(r, 23.5, 5.0, 3.6, peak=1.8, seed=7)
    k3.ash(r, 8.5, 18.0, 3.4, peak=1.5, seed=8)
    k3.ash(r, 21.0, 22.0, 3.0, peak=1.4, seed=9)
    k3.ash(r, 4.0, 12.0, 2.8, peak=1.3, seed=10, y0=G + 1)
    k3.ash(r, 15.0, 3.5, 3.0, peak=1.2, seed=11, y0=G + 1)
    k3.ash_film(r, 6, 6, 24, 26, share=0.55, seed=12)
    k3.ash_film(r, 2, 2, 28, 20, share=0.55, seed=13, y0=G + 1)
    r.views = [((15.5, 2.8, 27.5), (15.5, 4.0, 5.0)), ((4.0, G + 2.7, 19.0), (22.0, 3.0, 10.0)),
               ((27.0, 2.7, 15.5), (8.0, 4.0, 12.0)), ((15.5, 2.6, 18.5), (15.5, 2.0, 15.0))]
    return r.finish()


@room
def f3_great_kitchen():
    """The Great Kitchen: where the feast was cooked, under a low heavy ceiling on four squat piers. Three great
    hearths along the north wall with their spits, the block tables down the middle, kettles, and to the south the
    pass to the hall. The only fires that were meant to burn here are out: the hearths are cold, the fat ran out of
    them and froze down their fronts. The cooks are still at the pass with the next course, as ash, waiting to be
    called."""
    r = k3.room("f3_great_kitchen", 31, 16, depth=2, cls="MEDIUM", title="The Great Kitchen")
    TOP = 6
    k3.coffered(r, 2, 3, 28, 27, top=TOP, pitch=3, ox=2, oz=3)
    hearths = (5, 13, 21)
    for x1 in hearths:
        r.carve(r.box(x1, 1, 1, x1 + 4, 4, 2))                         # the hearth's mouth
        r.carve(r.box(x1 + 1, 5, 1, x1 + 3, TOP + 3, 1))               # its throat, up into the flue
    r.door("MINX", deep=3)
    r.door("MAXX", deep=3)
    r.door("MAXZ", deep=3)
    floor, wall, ceil = k3.shell(r)
    k3.frame(r)
    k3.band(r, wall & (r.Z >= 3), 4)
    soot = (floor | wall | ceil) & (r.Z <= 2)
    kit.paint(r, soot & (r.Y >= 1), F3["char"], 2.0, 11)                # the hearths, black inside
    kit.paint(r, floor & (r.Z <= 2) & (r.Y == 0), [("coal_block", 3), ("blackstone", 2), ("basalt", 1)])
    for x1 in hearths:                                                  # lintel, jambs and the hood over each
        for x in range(x1 - 1, x1 + 6):
            r.set(x, 5, 3 - 1, "polished_blackstone" if x in (x1 - 1, x1 + 5) else "chiseled_polished_blackstone")
            if r.is_air(x, 5, 3):
                r.set(x, 5, 3, stair(F3["stair"], "north", top=True))
        for y in range(1, 5):
            r.set(x1 - 1, y, 2, "polished_blackstone")
            r.set(x1 + 5, y, 2, "polished_blackstone")
    kit.paint(r, floor & (r.Y == 0) & (r.Z >= 4) & (r.Z <= 5), F3["aisle"], 4.0)
    # four squat piers under the heavy ceiling
    for (x, z) in ((10, 10), (19, 10), (10, 17), (19, 17)):
        k3.pier(r, x, z, 1, TOP, w=2, band=False, gilt=False)
    # the pass: a long counter across the south with the gap in the middle where the dishes went out
    for x in list(range(4, 12)) + list(range(19, 27)):
        r.set(x, 1, 22, "polished_blackstone")
        r.set(x, 2, 22, slab("polished_blackstone_brick"))
    for x in (4, 26):
        r.set(x, 2, 22, "polished_blackstone")
    # --- pads, loot
    r.loot = (15, 15)
    for p in ((7, 8), (23, 8), (15, 9), (6, 18), (24, 18), (15, 20), (14, 13), (16, 25), (7, 26), (23, 26)):
        r.pad(*p)
    # --- the hearths: a spit in each, kettles, the fat run down their fronts
    for i, x1 in enumerate(hearths):
        r.stand("dgn3_spit_rack", x1 + 2, 1, yaw=0.0, scale=1.6, dz=0.4)
        k3.slag(r, x1 + 1, 2, 5, 5, seed=i)
        k3.slag(r, x1 - 1, 2, 2, 5, seed=i + 5)
    for (x, z, yaw) in ((4, 4, 30.0), (11, 4, 200.0), (20, 4, 120.0), (26, 5, 300.0)):
        r.stand("dgn3_kettle", x, z, yaw=yaw, scale=1.3)
    # --- the block tables down the middle, and what was being made on them
    for (x, z, yaw) in ((7, 12, 90.0), (23, 12, 270.0), (14, 17, 0.0), (7, 16, 80.0), (23, 16, 100.0)):
        r.stand("dgn3_block_table", x, z, yaw=yaw, scale=1.0)
    r.stand("dgn3_kettle", 15, 11, yaw=60.0, scale=1.1)
    # --- the pass: the cooks with the next course, in a line; one tray down
    for (x, z, yaw) in ((15, 21, 180.0), (14, 19, 185.0), (16, 17, 170.0)):
        r.stand("dgn3_ash_bearer", x, z, yaw=yaw + 180.0, scale=1.0)
    r.stand("dgn3_ash_kneel", 9, 20, yaw=0.0, scale=1.0)
    r.stand("dgn3_ash_stand", 22, 6, yaw=0.0, scale=1.0)               # the one who watched the spits
    r.stand("dgn3_ash_heap", 18, 6, yaw=200.0, scale=1.0)
    r.stand("dgn3_beam_fallen", 21, 20, yaw=10.0, scale=1.1)
    # --- the fire's work: the ceiling scorched over the hearths, the east hearth's hood split
    k3.scorch(r, ceil | wall, 15, 3, 9.0, top=10, seed=3)
    k3.scorch(r, floor | wall | ceil, 24, 20, 3.8, top=6, seed=4)
    # --- light: the court's bowls on the counter ends and by the piers, sconces on the piers, seams
    for (x, z, y) in ((4, 21, 1), (26, 21, 1), (12, 13, 1), (18, 14, 1), (12, 20, 1), (18, 20, 1)):
        k3.bowl(r, x, z, y=y, level=12, scale=1.0)
    for (x, z, side, lv) in ((9, 10, "east", 10), (21, 11, "west", 10), (9, 18, "east", 10), (21, 17, "west", 10),
                             (3, 8, "west", 12), (27, 8, "east", 12), (3, 25, "west", 12), (27, 25, "east", 12)):
        k3.sconce(r, x, 3, z, side, level=lv)
    for (x, z) in ((9, 7), (21, 7), (10, 25), (20, 25)):
        k3.bowl(r, x, z, level=12, scale=1.0)
    for x in (3, 11, 19, 27):                                           # the hearths' fronts, lit from beside
        k3.sconce(r, x, 3, 3, "north", level=11)
    k3.seam(r, 15, 6, yaw=90.0, scale=2.0, level=9)
    k3.seam(r, 6, 14, yaw=20.0, scale=1.8, level=8)
    k3.seam(r, 24, 14, yaw=160.0, scale=1.8, level=8)
    # --- ash: cold, out of the hearths and over the floor
    for i, x1 in enumerate(hearths):
        k3.ash(r, x1 + 2.0, 3.5, 2.2, peak=1.1, seed=5 + i)
    k3.ash(r, 24.0, 21.0, 2.6, peak=1.0, seed=9)
    k3.ash_film(r, 3, 3, 27, 27, share=0.35, seed=10)
    r.views = [((15.5, 2.6, 27.5), (15.5, 2.5, 3.0)), ((3.5, 2.6, 26.0), (20.0, 2.0, 5.0)),
               ((15.5, 2.6, 7.5), (15.5, 2.5, 21.0)), ((26.0, 2.6, 9.0), (6.0, 2.0, 3.0))]
    return r.finish()


@room
def f3_petitioners():
    """The Petitioners' Wait: the antechamber where the commons waited to be heard. Benches in ranks either side, a
    railed lane up the middle to a broad stair, and at its head the usher's door. The line never broke: they stand
    in it still, as ash, along the rail, up the stair and before the door, and the fire has welded the door shut.
    Over the back ranks the roof is gone."""
    r = k3.room("f3_petitioners", 31, 18, depth=2, cls="MEDIUM", title="The Petitioners' Wait")
    TOP, L = 10, 4
    k3.coffered(r, 3, 3, 27, 27, top=TOP, pitch=4, ox=3, oz=3)
    r.air &= ~r.box(9, 1, 3, 21, L, 7)                                  # the landing at the stair's head
    r.carve(r.box(13, L + 1, 2, 17, L + 4, 2))                          # the usher's door, in its niche
    hole = k3.fallen_roof(r, 8.0, 24.0, 4.0, TOP + 1, seed=7, rz=3.6, peak=2.4, lean=(-0.6, 0.8))
    r.door("MINX", deep=3)
    r.door("MAXX", deep=3)
    r.door("MAXZ", deep=3)
    floor, wall, ceil = k3.shell(r)
    k3.frame(r)
    k3.band(r, wall, 5)
    k3.band(r, wall & (r.Z <= 3), L + 6)
    k3.pilasters(r, wall, xs=(7, 11, 19, 23), zs=(11, 15, 19, 23), y1=1, y2=TOP)
    kit.paint(r, floor & (r.Y == 0) & (r.X >= 13) & (r.X <= 17) & (r.Z >= 12), F3["aisle"], 4.0)
    # the stair and its landing, the balustrade round the landing, the frame of the usher's door
    k3.steps(r, 9, 1, 11, "north", L, width=13)
    k3.steps(r, 13, 1, 11, "north", L, width=5, mat="polished_deepslate")
    for z in range(3, 8):
        for x in (9, 21):
            r.set(x, L + 1, z, "polished_blackstone_brick_wall" if z not in (3, 7) else "polished_blackstone")
    for x in (10, 11, 19, 20):
        r.set(x, L + 1, 7, "polished_blackstone_brick_wall")
    for i, z in enumerate((11, 10, 9, 8)):
        for x in (9, 21):
            r.set(x, 2 + i, z, "polished_blackstone_brick_wall")
    for y in range(L + 1, L + 6):
        for x in (12, 18):
            r.set(x, y, 2, "polished_blackstone" if y < L + 5 else F3["band"])
    for x in range(12, 19):
        r.set(x, L + 5, 2, F3["band"] if x != 15 else F3["cap"])
    # the rails of the lane: walls on posts, a gap halfway to cross
    for z in range(13, 26):
        if z in (18, 19):
            continue
        for x in (12, 18):
            post = z in (13, 17, 20, 25)
            r.set(x, 1, z, "polished_blackstone" if post else "polished_blackstone_brick_wall")
            if post:
                r.set(x, 2, z, F3["band"])
    # --- pads, loot
    r.loot = (14, 4, L)
    for p in ((15, 14), (15, 21), (8, 17), (22, 17), (5, 11), (25, 11), (24, 24), (5, 5), (25, 5)):
        r.pad(*p)
    for p in ((11, 5), (19, 5)):
        r.pad(p[0], p[1], L)
    # --- the benches in ranks; under the fallen roof only what it left
    for x in (7, 10, 20, 23):
        for z in (14, 17, 20, 23):
            if x < 12 and z >= 20 and core.hash01(x, 1, z, r.seed) < 0.75:
                continue
            h = core.hash01(x, 2, z, r.seed)
            r.stand("dgn3_bench", x, z, yaw=180.0 + (h - 0.5) * 10.0, scale=1.0, dz=(h - 0.5) * 0.3)
    # --- the line: along the lane, up the stair, before the door
    line = ((15, 24, 1), (15, 22, 1), (16, 20, 1), (15, 17, 1), (14, 15, 1), (15, 13, 1), (15, 10, 3), (16, 8, 5),
            (16, 5, L + 1))
    for i, (x, z, y) in enumerate(line):
        h = core.hash01(x, 4, z, r.seed)
        r.stand("dgn3_ash_wait", x, z, y=y, yaw=180.0 + (h - 0.5) * 24.0, scale=0.95 + 0.1 * h,
                dx=(h - 0.5) * 0.3)
    r.stand("dgn3_ash_kneel", 17, 14, yaw=200.0, scale=0.95)            # one who could not stand any more
    r.stand("dgn3_ash_heap", 13, 23, yaw=50.0, scale=0.9)
    r.prop("dgn3_door", 15.5, L + 1, 2.5, 0.0, 5.0 / 3.0)                # welded shut
    k3.free(r, *[(x, z) for x in range(13, 18) for z in range(8, 26)])
    drop = hole
    drop()
    k3.scorch(r, floor | wall | ceil, 8, 24, 7.0, top=12, seed=3)
    k3.scorch(r, wall | floor, 15, 3, 4.0, top=8, seed=4)
    for x in (12, 18):
        k3.slag(r, x, 2, L + 1, L + 4, seed=x, pool=None)
    # --- light
    k3.bowl(r, 11, 3, y=L + 1, level=13, scale=1.0)
    k3.bowl(r, 19, 3, y=L + 1, level=13, scale=1.0)
    k3.bowl(r, 8, 12, level=12, scale=1.1)
    k3.bowl(r, 22, 12, level=12, scale=1.1)
    k3.bowl(r, 25, 22, level=12, scale=1.0)
    for (x, z) in ((12, 13), (18, 13), (12, 20), (18, 20), (18, 25)):
        k3.bowl(r, x, z, y=3, level=11, scale=0.8)                      # lamps on the rail's posts
    k3.chandelier(r, 9, 18, drop=3, level=14, scale=2.0)
    k3.chandelier(r, 21, 20, drop=3, level=14, scale=2.0)
    for (x, z, side) in ((3, 9, "west"), (27, 9, "east"), (3, 21, "west"), (27, 21, "east"), (5, 3, "north"),
                         (25, 3, "north"), (21, 27, "south"), (11, 27, "south")):
        k3.sconce(r, x, 3, z, side, level=10)
    k3.seam(r, 15, 19, yaw=0.0, scale=2.0, level=8)
    k3.seam(r, 24, 15, yaw=110.0, scale=1.8, level=8)
    r.on_wall("dgn3_banner", 10, 8, 3, "north", scale=1.8)
    r.on_wall("dgn3_banner", 20, 8, 3, "north", scale=1.8)
    # --- ash
    k3.ash(r, 7.5, 24.0, 4.2, peak=1.4, seed=5)
    k3.ash(r, 25.0, 25.0, 2.2, peak=1.0, seed=6)
    k3.ash_film(r, 3, 8, 27, 27, share=0.35, seed=7)
    k3.ash_film(r, 9, 3, 21, 7, share=0.3, seed=8, y0=L + 1)
    r.views = [((15.5, 2.7, 27.5), (15.5, 5.0, 3.0)), ((15.5, L + 2.6, 6.5), (15.5, 2.0, 24.0)),
               ((25.0, 2.6, 25.0), (8.0, 4.0, 14.0)), ((5.0, 2.6, 12.0), (20.0, 4.0, 22.0))]
    return r.finish()


@room
def f3_tally_hall():
    """The Tally Hall: the treasury's counting room. Counters down both sides with their tellers, the great scales,
    a coin floor sunk in the middle where it was poured and counted, and at the back the strongroom behind its
    bars. The gold ran: it came out of the strongroom in rivers, through the bars (they sagged open in the heat),
    across the floor and down into the sunk floor, and froze there. The tellers' ash is still at the counters,
    counting."""
    r = k3.room("f3_tally_hall", 31, 16, depth=2, cls="MEDIUM", title="The Tally Hall")
    TOP = 9
    k3.coffered(r, 3, 8, 27, 27, top=TOP, pitch=4, ox=3, oz=8)
    r.carve(r.box(8, 1, 2, 22, 5, 6))                                   # the strongroom
    r.carve(r.box(13, 1, 7, 17, 5, 7))                                  # its barred mouth
    r.carve(r.box(10, 0, 13, 20, 0, 21))                                # the sunk coin floor
    r.door("MINX", deep=3)
    r.door("MAXX", deep=3)
    r.door("MAXZ", deep=3)
    floor, wall, ceil = k3.shell(r)
    k3.frame(r)
    k3.band(r, wall & (r.Z >= 8), 5)
    k3.pilasters(r, wall & (r.Z >= 8), xs=(7, 11, 19, 23), zs=(12, 20, 24), y1=1, y2=TOP)
    kit.paint(r, floor & (r.Z <= 6), [("polished_blackstone", 5), ("polished_blackstone_bricks", 2)])
    kit.paint(r, wall & (r.Z <= 7) & (r.Y >= 1), [("polished_blackstone_bricks", 6), ("chiseled_polished_blackstone", 0.6),
                                                  ("gilded_blackstone", 0.4)])
    for y in range(1, 6):                                               # the strongroom's iron-bound jambs
        for x in (12, 18):
            r.set(x, y, 7, "polished_blackstone")
    for x in range(12, 19):
        r.set(x, 6, 7, F3["band"] if x != 15 else F3["cap"])
    # the sunk floor: a step down all round, its floor of the treasury's pale stone with the gilt circle
    for x in range(10, 21):
        for z in range(13, 22):
            edge = x in (10, 20) or z in (13, 21)
            if edge:
                face = "south" if z == 13 else "north" if z == 21 else "east" if x == 10 else "west"
                r.set(x, 0, z, stair(F3["stair"], face))
            else:
                d = math.hypot(x - 15, z - 17)
                r.set(x, -1, z, F3["gilt"] if abs(d - 2.6) < 0.5 else "polished_deepslate")
    # the rivers of gold: out of the strongroom, through the bars, across the floor and down into the sunk floor
    path = []
    for z in range(3, 27):
        x = 15 + int(round(2.2 * math.sin(z * 0.45) + (1.5 if z > 21 else 0.0)))
        path += [(x, z), (x + (1 if z % 3 else -1), z)]
    path += [(x, z) for z in range(15, 20) for x in (8, 9) if core.hash01(x, 6, z, 1) < 0.6]
    for (x, z) in path:
        for y in (0, -1):
            n = r.name(x, y, z)
            if r.is_air(x, y + 1, z) and n not in ("air", "light") and "stairs" not in n:
                h = core.hash01(x, y, z, r.seed + 9)
                r.set(x, y, z, "raw_gold_block" if h < 0.35 else F3["gilt"])
                break
    # --- pads, loot
    r.loot = (15, 10)
    for p in ((8, 10), (22, 10), (8, 25), (22, 25), (15, 24), (12, 11), (18, 11), (6, 18), (24, 18)):
        r.pad(*p)
    r.pad(15, 17, -1)
    for p in ((10, 4), (20, 4)):
        r.pad(*p)
    # --- the strongroom's bars, sagged open; the gold inside, run together
    r.prop("dgn3_bars_sagged", 15.5, 1, 7.5, 0.0, 2.5)
    for (x, z, yaw, sc) in ((10, 3, 20.0, 1.3), (20, 3, 200.0, 1.2), (13, 5, 90.0, 1.0), (18, 2, 300.0, 1.1),
                            (16, 4, 150.0, 0.9)):
        r.stand("dgn3_coins", x, z, yaw=yaw, scale=sc)
    r.stand("dgn3_slag", 15, 3, yaw=40.0, scale=1.4)
    r.stand("dgn3_slag", 21, 5, yaw=120.0, scale=1.1)
    # --- the counters down both sides, a teller at each; the scales at the sunk floor's head
    for (x, z, yaw, tx) in ((6, 11, 270.0, 5), (6, 22, 270.0, 5), (24, 11, 90.0, 25), (24, 22, 90.0, 25)):
        r.stand("dgn3_counter", x, z, yaw=yaw, scale=1.0)
        r.stand("dgn3_clerk", tx, z, yaw=yaw, scale=1.0)
    r.stand("dgn3_scales", 10, 12, yaw=200.0, scale=1.25)
    r.stand("dgn3_scales", 20, 12, yaw=160.0, scale=1.25)
    for (x, z, yaw, sc) in ((12, 15, 0.0, 1.2), (17, 19, 120.0, 1.3), (18, 15, 240.0, 1.0), (13, 19, 60.0, 1.1)):
        r.stand("dgn3_coins", x, z, y=0, yaw=yaw, scale=sc)
    r.stand("dgn3_coins", 7, 13, yaw=30.0, scale=0.9)
    r.stand("dgn3_coins", 23, 20, yaw=200.0, scale=0.8)
    r.stand("dgn3_ash_kneel", 16, 9, yaw=0.0, scale=1.0)                # one at the bars, reaching in
    r.stand("dgn3_ash_stand", 9, 21, yaw=60.0, scale=1.0)
    r.stand("dgn3_ash_heap", 21, 24, yaw=110.0, scale=1.1)
    # --- the fire's work
    k3.scorch(r, floor | wall | ceil, 15, 5, 6.0, top=8, seed=3)
    k3.scorch(r, wall | ceil, 5, 16, 4.0, top=9, seed=4)
    k3.scorch(r, wall | ceil, 26, 16, 4.0, top=9, seed=5)
    for x in (9, 21):
        k3.slag(r, x, 1, 1, 5, seed=x)
    # --- light
    k3.chandelier(r, 15, 17, drop=2, level=14, scale=2.2)
    for (x, z) in ((10, 22), (20, 22), (9, 9), (21, 9)):
        k3.bowl(r, x, z, level=12, scale=1.0)
    k3.bowl(r, 12, 3, level=12, scale=1.0)
    k3.bowl(r, 18, 5, level=11, scale=1.0)
    for (x, z, side) in ((3, 10, "west"), (27, 10, "east"), (3, 24, "west"), (27, 24, "east"), (5, 27, "south"),
                         (25, 27, "south"), (8, 4, "west"), (22, 4, "east")):
        k3.sconce(r, x, 3, z, side, level=10)
    k3.seam(r, 6, 15, yaw=90.0, scale=1.8, level=8)
    k3.seam(r, 24, 16, yaw=70.0, scale=1.8, level=8)
    # --- ash
    k3.ash(r, 5.0, 25.0, 2.6, peak=1.1, seed=6)
    k3.ash(r, 25.5, 14.0, 2.0, peak=0.9, seed=7)
    k3.ash_film(r, 3, 8, 27, 27, share=0.3, seed=8)
    r.views = [((15.5, 2.7, 27.5), (15.5, 2.5, 4.0)), ((15.5, 2.6, 10.0), (15.5, 0.5, 18.0)),
               ((24.5, 2.6, 25.5), (8.0, 3.0, 10.0)), ((15.5, 2.6, 9.0), (15.5, 2.5, 2.0))]
    return r.finish()
