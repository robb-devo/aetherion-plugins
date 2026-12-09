"""The town on the rim of the Mining Isle: the landing and its gate, the Headframe with its winding house, the
five houses of the ring street, the cottages between them, the yard, the bridge and the paths that tie them.

Everything is drawn in code from the kit (kit.py). World coordinates as in pillar.py: the pillar axis is the
cell x 53 / z 560, north is -z, the landing lies north of the pit and the Headframe pier runs from it to the cage.
"""
import math

import numpy as np

import kit
from kit import decor  # noqa: E402
from kit import (Canvas, Hall, STONE, ROUGH, BRICK, PLASTER, BOARDS, TILE_FLOOR, PLANK_FLOOR, YARD, SLATE, SHINGLE,
                 COPPER, TIMBER, log, mix_set, stair, slab, gable_roof, pyramid_roof, hash01)

RIM = 89
G = RIM + 1                                   # the first air course over the town's ground
AX, AZ = 53, 560                              # the axis cell
CAGE = (53, 540)                              # the chain of the lift


def line(w, x1, y1, z1, x2, y2, z2, state=None, wood=TIMBER):
    """A straight timber from one cell to another; the logs lie along its longest direction."""
    dx, dy, dz = x2 - x1, y2 - y1, z2 - z1
    n = max(abs(dx), abs(dy), abs(dz), 1)
    axis = "y" if abs(dy) >= max(abs(dx), abs(dz)) else ("x" if abs(dx) >= abs(dz) else "z")
    for i in range(n + 1):
        t = i / n
        w.set(int(round(x1 + dx * t)), int(round(y1 + dy * t)), int(round(z1 + dz * t)), state or log(axis, wood))


def ground_at(w, x, z, y=RIM):
    return w.get_id(x, y, z) != 0


# ------------------------------------------------------------------------------------------- the Headframe
def winding_house(w):
    """The hall the way to the cage runs through: the winding drum on one side, the banksman's desk on the other."""
    c = Canvas(w, 46, G, 512)
    h = Hall(c, 15, 12, ground=6, upper=0, ridge="z", steep=False, floor_mix=TILE_FLOOR, gable="timber",
             doors=[("north", 5, "gate"), ("south", 5, "gate")], seed=1)
    top = h.build()
    # the way through, in finer stone, between two low rails
    for z in range(-1, 13):
        for x in range(5, 10):
            c.set(x, -1, z, "polished_andesite" if x in (5, 9) else ("stone_bricks" if (x + z) % 2 else "andesite"))
    for z in range(2, 10):
        for x in (4, 10):
            if not (x == 10 and z in (6, 7)):
                c.set(x, 0, z, "dark_oak_fence")
    # roof trusses on the wall heads
    for z in (3, 8):
        for x in range(1, 14):
            c.set(x, 6, z, log("x"))
        for y in range(7, 11):
            c.set(7, y, z, log("y"))
        for i in range(1, 4):
            c.set(7 - i, 10 - i, z, stair(TIMBER, "east", top=True))
            c.set(7 + i, 10 - i, z, stair(TIMBER, "west", top=True))
        kit.hang(c, 7, 5, z)
        c.set(7, 5, z, "chain[axis=y]")
        kit.hang(c, 7, 4, z)
    # the winding drum, west of the way: a wheel of dark boards on stone bearings, the rope round it
    for z in range(3, 10):
        for y in range(0, 6):
            dist = math.hypot(z - 6, y - 2.5)
            for x in (2, 3):
                if dist <= 2.9:
                    c.set(x, y, z, "stripped_dark_oak_wood" if dist > 1.9 else "dark_oak_planks")
    for x in (1, 4):
        c.set(x, 0, 6, "polished_andesite")
        c.set(x, 1, 6, "polished_andesite")
        c.set(x, 2, 6, log("x"))
    c.set(4, 0, 6, "polished_andesite")
    c.mark("winding_drum", 3, 0, 6)
    # the banksman's side, east of the way: a desk, a board of tallies, shelves of lamps
    kit.table(c, 12, 0, 3, length=2, axis="z")
    c.set(13, 0, 3, stair("spruce", "west"))
    for z in (8, 9, 10):
        c.set(13, 0, z, "spruce_planks" if z != 9 else "stripped_spruce_wood")
        c.set(13, 1, z, "spruce_slab[type=top]")
        c.set(13, 2, z, "lantern[hanging=false]" if z == 9 else "flower_pot")
    c.set(13, 2, 9, "air")
    c.set(13, 2, 8, "decorated_pot")
    c.set(13, 2, 10, "decorated_pot")
    for z in (5, 6):
        c.set(13, 2, z, "dark_oak_wall_sign[facing=west]")
    c.mark("banksman", 12, 0, 6, facing="west")
    # outside: wall lanterns beside both arches, a stack on the east wall
    for z, back in ((-1, "south"), (12, "north")):
        for x in (4, 10):
            kit.wall_lamp(c, x, 3, z, back)
    kit.chimney(c, 15, 4, -1, top + 3, wide=False)
    c.set(14, 0, 4, "campfire[lit=true]")
    c.set(13, 0, 4, "iron_bars")
    c.set(14, 1, 4, "bricks")
    # a round window in each gable is the hall's sign; the name hangs from a beam over the north arch
    for x in range(4, 11):
        c.set(x, 5, -1, stair(TIMBER, "south", top=True) if x in (4, 10) else slab(TIMBER, top=True))
    w.mark("headframe", 53, G, 508)
    return top


HEAD = G + 23                                 # the sheave deck of the Headframe
GIRTS = (G + 7, G + 15, HEAD)                 # its three rings of girts: three bays of seven between them
LEG_X, LEG_Z = (49, 57), (536, 544)           # its four legs, square round the cage
WHEEL = (116.5, 538.0, 2.5)                   # the sheave: height and z of its axle, its radius
BRACE = "spruce"
TURN = {"east": (1, 0), "west": (-1, 0), "south": (0, 1), "north": (0, -1)}
BACK = {"east": "west", "west": "east", "south": "north", "north": "south"}


def rake(w, x, y, z, n, toward, wood=BRACE):
    """A raking brace at 45 degrees, n blocks along and up from (x, y, z) towards a direction: a stair on every
    step and one upside down under the next, so it reads as one straight timber."""
    dx, dz = TURN[toward]
    for i in range(n):
        w.set(x + dx * i, y + i, z + dz * i, stair(wood, toward))
        if i < n - 1:
            w.set(x + dx * (i + 1), y + i, z + dz * (i + 1), stair(wood, BACK[toward], top=True))


def pier_head(w):
    """The head of the rib under the Headframe, dressed: thirteen courses of ashlar round its tip that fray into the
    raw rock to the north and below, a string course under them, a corbel under every strut of the deck."""
    top, foot = RIM - 1, RIM - 13
    for y in range(foot - 2, top + 1):
        for z in range(522, 537):
            for x in range(40, 67):
                if w.is_air(x, y, z):
                    continue
                if not (w.is_air(x - 1, y, z) or w.is_air(x + 1, y, z) or w.is_air(x, y, z + 1)):
                    continue
                # whole at the tip, patchy where the masonry runs out
                fray = max(0.0, (528 - z) / 6.0) + max(0.0, (foot - y) / 2.0)
                if fray and hash01(x, y, z, 881) < fray:
                    continue
                w.set(x, y, z, STONE.at(x, y, z))
    for x in range(45, 62):                                               # the string course on the tip's face
        if not w.is_air(x, foot, 536) and w.is_air(x, foot, 537):
            w.set(x, foot, 537, stair("stone_brick", "north", top=True))
    for x in (45, 49, 57, 61):                                            # pilasters: the corners, under the legs
        for y in range(foot + 1, top + 1):
            if w.is_air(x, y, 537) and not w.is_air(x, y, 536):
                w.set(x, y, 537, "stone_bricks" if (y - foot) % 4 else "polished_andesite")
        w.set(x, foot, 537, "polished_andesite")
        w.set(x, foot - 1, 537, stair("stone_brick", "north", top=True))


def lift_deck(w):
    """The stage at the cage: a timber deck out from the rib's tip on joists, two heavy struts under the tower's
    front legs, a rail, the mouth of the shaft with its gate."""
    for x in range(46, 61):
        for z in range(537, 546):
            w.set(x, RIM, z, "spruce_planks" if (x * 3 + z) % 5 else "dark_oak_planks")
    for x in (46, 49, 50, 56, 57, 60):                                    # joists, the two trimmers beside the cage
        line(w, x, RIM - 1, 537, x, RIM - 1, 545)
    for z in (538, 542):
        line(w, 50, RIM - 1, z, 56, RIM - 1, z)
    line(w, 46, RIM - 1, 545, 60, RIM - 1, 545)
    for x in LEG_X:                                                       # the struts that carry the front legs
        rake(w, x, RIM - 8, 538, 7, "south", wood=TIMBER)
        w.set(x, RIM - 1, 544, log("y"))
    for x in (46, 60):
        rake(w, x, RIM - 4, 538, 3, "south", wood=TIMBER)
        w.set(x, RIM - 5, 537, stair("stone_brick", "north", top=True))
    for z in range(537, 546):
        for x in (46, 60):
            w.set(x, G, z, "dark_oak_fence")
    for x in range(46, 61):
        w.set(x, G, 545, "dark_oak_fence")
    for x in (46, 60):
        w.set(x, G, 545, log("y"))
        w.set(x, G + 1, 545, "lantern[hanging=false]")
    # the mouth of the shaft in the deck: a hole the size of the cage (the plugin hangs it there), a rail round
    # it, a gate towards the winding house
    w.fill(52, RIM, 539, 54, RIM, 541, "air")
    for x in range(51, 56):
        for z in range(538, 543):
            if x in (51, 55) or z in (538, 542):
                w.set(x, G, z, "dark_oak_fence")
    w.set(53, G, 538, "dark_oak_fence_gate[facing=south,open=false]")
    w.mark("lift_top", 53, G, 537)
    w.mark("lift_call", 56, G, 538)
    w.mark("hale", 50, G, 534, facing="east")                             # the banksman, beside the way to the gate


def tower(w):
    """The Headframe: four legs square over the cage, three bays of girts and raking braces, two backstays leaning
    towards the winding house against the pull of the rope, the sheave under a small copper hood at the top."""
    wy, wz, wr = WHEEL
    for x in LEG_X:
        for z in LEG_Z:
            for y in range(G, HEAD + 1):
                w.set(x, y, z, log("y"))
        w.set(x, RIM, LEG_Z[0], "polished_andesite")
    for y in GIRTS:
        for z in LEG_Z:
            line(w, LEG_X[0], y, z, LEG_X[1], y, z)
        for x in LEG_X:
            line(w, x, y, LEG_Z[0], x, y, LEG_Z[1])
    # bracing. The lowest bay stays open to walk and look through: knee braces only. Above it one raking brace
    # per face and bay, turning from bay to bay.
    lo = G
    for k, hi in enumerate(GIRTS):
        if k == 0:
            for z in LEG_Z:
                rake(w, LEG_X[0] + 1, hi - 3, z, 3, "east")
                rake(w, LEG_X[1] - 1, hi - 3, z, 3, "west")
            for x in LEG_X:
                rake(w, x, hi - 3, LEG_Z[0] + 1, 3, "south")
                rake(w, x, hi - 3, LEG_Z[1] - 1, 3, "north")
        else:
            for x in LEG_X:
                if k % 2:
                    rake(w, x, lo + 1, LEG_Z[0] + 1, 7, "south")
                else:
                    rake(w, x, lo + 1, LEG_Z[1] - 1, 7, "north")
            for z in LEG_Z:
                if k % 2:
                    rake(w, LEG_X[1] - 1, lo + 1, z, 7, "west")
                else:
                    rake(w, LEG_X[0] + 1, lo + 1, z, 7, "east")
        lo = hi
    # the backstays: two heavy timbers from under the head down to stone shoes before the winding house, tied to
    # the legs at each ring
    for x in LEG_X:
        line(w, x, HEAD - 1, LEG_Z[0] - 1, x, G, 524)
        w.set(x, RIM, 524, "polished_andesite")
        for y in GIRTS[:2]:
            z0 = LEG_Z[0] - 1 - int((HEAD - 1 - y) / 2.0)
            line(w, x, y, z0, x, y, LEG_Z[0] - 1)
    # the sheave deck with its rail
    for x in range(LEG_X[0] - 1, LEG_X[1] + 2):
        for z in range(LEG_Z[0] - 1, LEG_Z[1] + 2):
            edge = x in (LEG_X[0] - 1, LEG_X[1] + 1) or z in (LEG_Z[0] - 1, LEG_Z[1] + 1)
            if w.is_air(x, HEAD, z) and (x, z) != CAGE:
                w.set(x, HEAD, z, "dark_oak_slab[type=top]")
            if edge:
                w.set(x, HEAD + 1, z, "dark_oak_fence")
    # the sheave: our own wheel (an iron rim on timber spokes), its axle in two bearing blocks
    s = wr / 1.38
    wheel = decor.put(w, "sheave_wheel", 53.5, int(wy) - 1, wz, scale=s, raise_by=wy - (int(wy) - 1) - 0.5 * s,
                      light=0, posts=False)
    wheel["view"] = 4.0
    for x in (52, 54):
        for y in range(HEAD + 1, int(wy)):
            w.set(x, y, int(wz), log("y"))
        w.set(x, int(wy), int(wz), log("x"))
    # its hood: four posts and a small copper roof, no wider than the wheel needs
    z1, z2 = LEG_Z[0] - 1, int(wz) + 3
    top = HEAD + 7
    for x in (51, 55):
        for z in (z1, z2):
            for y in range(HEAD + 1, top):
                w.set(x, y, z, log("y"))
        line(w, x, top, z1, x, top, z2)
    for z in (z1, z2):
        line(w, 51, top, z, 55, top, z)
    c = Canvas(w, 51, top + 1, z1)
    gable_roof(c, 0, 0, 4, z2 - z1, 0, COPPER, ridge_axis="z", overhang=1, steep=False)
    # the rope: from the wheel's back at 45 degrees to the winding house. The fall down to the cage is the lift's
    # own rope (MineLift draws it from the cage up to `rope-top`, the wheel's axle height), so no chain hangs here.
    w.places["lift"]["rope_top"] = wy
    k = wr * math.sqrt(0.5)
    ry, rz = wy + k, wz - k                                               # where the rope leaves the wheel
    end = ROPE_HOLE[0] + 0.5                                              # the height it enters the roof at
    n = max(1, int(round((ry - end) / (2.1213 * 2.0))))
    rs = (ry - end) / (n * 2.1213)
    for i in range(n):
        cy = ry - (i + 0.5) * 2.1213 * rs
        cz = rz - (i + 0.5) * 2.1213 * rs
        y0 = int(math.floor(cy - 0.5 * rs))
        rope = decor.put(w, "hoist_rope", 53.5, y0, cz, scale=rs, raise_by=cy - y0 - 0.5 * rs, light=0, posts=False)
        rope["view"] = 4.0
    # lamps: one under each ring on the way's axis, one under the head
    for y in GIRTS[:2]:
        for z in LEG_Z:
            w.set(53, y - 1, z, "lantern[hanging=true]")
    w.set(51, HEAD - 1, LEG_Z[0], "lantern[hanging=true]")
    w.set(55, HEAD - 1, LEG_Z[1], "lantern[hanging=true]")
    w.mark("sheave", 53, int(wy), int(wz))


def rope_dormer(w, ridge):
    """Where the hoist rope comes into the winding house: a slot in the ridge inside a low dormer. Two timber
    cheeks lie on the roof beside the slot, a slate hood covers its back and rises one step towards the rope, the
    side the rope comes in by stays open. (Until 2026-12-06 the hood's timbers hung a block over the roof with
    nothing under them.)"""
    wy, wz, wr = WHEEL
    k = wr * math.sqrt(0.5)
    z = int(math.floor(wz - k - (wy + k - (ridge + 0.5))))           # the ridge cell the rope ends in
    for zz in range(z - 2, z + 2):
        for x in (52, 54):
            w.set(x, ridge, zz, log("z"))                              # the cheeks, on the roof's top course
    for zz in (z - 1, z, z + 1):
        w.set(53, ridge, zz, "air")
    w.set(53, ridge, z - 2, "dark_oak_planks")                         # the back of the dormer
    for zz in (z - 2, z - 1, z):
        for x in (52, 53, 54):
            w.set(x, ridge + 1, zz, slab("deepslate_tile", top=(zz == z)))


ROPE_HOLE = [0]


def headworks(w):
    ROPE_HOLE[0] = G + winding_house(w)
    pier_head(w)
    lift_deck(w)
    tower(w)
    rope_dormer(w, ROPE_HOLE[0])


# ------------------------------------------------------------------------------------------- the landing
def gate(w):
    """The gate between the landing and the town: two stone piers, a timber walk across with a slate roof."""
    c = Canvas(w, 46, G, 494)
    for x0 in (0, 11):
        for x in range(x0, x0 + 4):
            for z in range(0, 4):
                for y in range(-1, 7):
                    edge = (x in (x0, x0 + 3)) and (z in (0, 3))
                    if edge:
                        c.set(x, y, z, "stone_bricks" if y % 2 else "polished_andesite")
                    else:
                        mix_set(c, x, y, z, ROUGH if y < 1 else STONE)
        kit.foundation(c, x0, 0, x0 + 3, 3)
    for x in range(4, 11):                                                # the arch
        for z in (1, 2):
            c.set(x, 6, z, "stone_bricks")
            c.set(x, -1, z, "polished_andesite" if x in (4, 10) else "stone_bricks")
        for z in (1, 2):
            if x in (4, 10):
                c.set(x, 5, z, "stone_brick_stairs[facing=%s,half=top]" % ("west" if x == 4 else "east"))
    for x in range(-1, 16):                                               # the walk on top
        for z in range(0, 4):
            c.set(x, 7, z, log("x") if z in (0, 3) else "spruce_planks")
    for x in range(0, 15):
        for z in (0, 3):
            if x % 3 == 1 or x in (0, 14):
                for y in range(8, 11):
                    c.set(x, y, z, log("y"))
            else:
                c.set(x, 8, z, "dark_oak_fence")
            c.set(x, 10, z, log("x"))
    gable_roof(c, 0, 0, 14, 3, 11, SLATE, ridge_axis="x", overhang=1, steep=False,
               gable_fill=lambda x, y, z: "dark_oak_planks")
    for x in (5, 9):
        c.set(x, 6, 0, "chain[axis=y]")
        c.set(x, 5, 0, "lantern[hanging=true]")
        c.set(x, 6, 3, "chain[axis=y]")
        c.set(x, 5, 3, "lantern[hanging=true]")
    for x in (3, 11):
        kit.wall_lamp(c, x, 3, -1, "south")
        kit.wall_lamp(c, x, 3, 4, "north")
    # low walls run out from the piers and end in a lamp
    for x in list(range(-6, 0)) + list(range(15, 21)):
        for z in (1, 2):
            if ground_at(w, *c.at(x, -1, z)[::2]):
                mix_set(c, x, 0, z, ROUGH)
        if ground_at(w, *c.at(x, -1, 1)[::2]):
            c.set(x, 1, 1, "stone_brick_wall")
    w.mark("gate", 53, G, 496)


def landing(w):
    """Where the pad from Origin sets you down: a paved round, the pad in a stone kerb, Old Wick's shelter."""
    # the kerb of the pad (the pad itself stays the slime block the pad plugin knows)
    for x in range(51, 57):
        for z in range(480, 485):
            if not (52 <= x <= 55 and 481 <= z <= 483):
                w.set(x, RIM, z, "polished_andesite")
    for (x, z) in ((51, 480), (56, 480), (51, 484), (56, 484)):
        w.set(x, G, z, "stone_brick_wall")
        w.set(x, G + 1, z, "lantern[hanging=false]")
    # Old Wick's shelter east of the pad: three walls of boards, a lean-to roof, a bench; he stands before it
    c = Canvas(w, 60, G, 486, rot=1)           # front faces west, towards the pad
    for x in range(0, 5):
        for z in range(0, 3):
            c.set(x, -1, z, "spruce_planks")
    kit.foundation(c, 0, 0, 4, 2)
    for x in range(0, 5):
        for y in range(0, 3):
            c.set(x, y, 0, log("y") if x in (0, 4) else "spruce_planks")
    for z in (1, 2):
        for y in range(0, 3):
            c.set(0, y, z, log("y") if z == 2 else "spruce_planks")
            c.set(4, y, z, log("y") if z == 2 else "spruce_planks")
    for x in range(-1, 6):
        c.set(x, 3, 0, slab("deepslate_tile", top=True))
        c.set(x, 3, 1, slab("deepslate_tile", top=True))
        c.set(x, 3, 2, slab("deepslate_tile"))
        c.set(x, 3, 3, slab("deepslate_tile"))
    c.set(1, 0, 1, stair("spruce", "north"))
    c.set(2, 0, 1, stair("spruce", "north"))
    kit.crate(c, 3, 0, 1)
    kit.hang(c, 2, 2, 2)
    c.mark("old_wick", 2, 0, 4, facing="south")
    w.mark("landing", 53, G, 482)


# ------------------------------------------------------------------------------------------- the houses
def timber_gable(c, hall_infill=PLASTER):
    def fill(x, y, z):
        return None
    return fill


def cross_gable(c, x1, x2, z_back, z_front, eave, infill=PLASTER, roof=SLATE):
    """A gabled bay that stands out of a front wall: its roof (ridge along z) runs back into the main roof."""
    mid = (x1 + x2) / 2.0

    def fill(x, y, z):
        if y == eave:
            return log("x")
        if abs(x - mid) < 0.6:
            return log("y")
        wx, wy, wz = c.at(x, y, z)
        return infill.at(wx, wy, wz)

    def front_only(x, y, z):
        return fill(x, y, z) if z == z_front else None

    gable_roof(c, x1, z_front - 1, x2, z_front, eave, roof, ridge_axis="z", overhang=1, steep=True,
               gable_fill=front_only)
    gable_roof(kit.OnlyAir(c), x1, z_back, x2, z_front - 2, eave, roof, ridge_axis="z", overhang=0, steep=True)


def contract_office(w, c):
    """Otto's house: the first on the ring street. A stone ground floor, a plastered frame over it, and a gabled
    bay on posts over the door: under it Otto stands, the boards with the contracts behind him."""
    W, D = 15, 9
    h = Hall(c, W, D, ground=4, upper=4, jetty=1, ridge="x", roof=SLATE, steep=True, infill=PLASTER,
             floor_mix=PLANK_FLOOR, doors=[("south", 7, "door")], seed=3)
    top = h.build()
    zf = D - 1
    # the bay: x 4..10, three deep before the jetty
    x1, x2, z1, z2 = 4, 10, D + 1, D + 3
    for x in range(x1, x2 + 1):
        for z in range(zf + 1, z2 + 1):
            mix_set(c, x, -1, z, TILE_FLOOR)
            for y in range(0, 4):
                c.set(x, y, z, "air")
    kit.foundation(c, x1, zf + 1, x2, z2)
    for x in (x1, x2):
        for y in range(0, 4):
            c.set(x, y, z2, "stone_bricks" if y % 2 == 0 else "polished_andesite")
            c.set(x, y, z1, log("y"))
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            edge = x in (x1, x2) or z == z2
            c.set(x, 4, z, log("x" if z == z2 else "z") if edge else "spruce_planks")
            for y in range(5, 9):
                if not edge:
                    continue
                if (x in (x1, x2) and z in (z1, z2)) or (z == z2 and x == 7):
                    c.set(x, y, z, log("y"))
                elif y == 8:
                    c.set(x, y, z, log("x" if z == z2 else "z"))
                else:
                    mix_set(c, x, y, z, PLASTER)
    for x in (5, 6, 8, 9):
        c.set(x, 6, z2, "glass_pane")
        c.set(x, 7, z2, "glass_pane")
    for x in range(x1 + 1, x2):
        for z in range(z1, z2):
            c.set(x, 8, z, "spruce_planks")
    for x in (x1 + 1, x2 - 1):                                           # braces under the bay
        c.set(x, 3, z2, stair(TIMBER, "west" if x == x1 + 1 else "east", top=True))
    cross_gable(c, x1, x2, 5, z2, 9)
    # the boards, the lamps, Otto's place
    for x in (5, 9):
        for y in (1, 2):
            c.set(x, y, zf + 1, "dark_oak_wall_sign[facing=south]")
        c.set(x, 0, zf + 1, "spruce_trapdoor[facing=south,open=true,half=bottom]")
    kit.hang(c, 7, 3, D + 1)
    kit.wall_lamp(c, x1 - 1, 2, zf + 1, "north")
    kit.wall_lamp(c, x2 + 1, 2, zf + 1, "north")
    c.mark("otto", 7, 0, D + 1, facing="south")
    c.mark("contract_office", 7, 0, D + 5)
    # inside: a counter across the room, shelves of ledgers, a stove
    for x in range(2, 13):
        if x != 7:
            c.set(x, 0, 4, "spruce_planks" if x % 3 else "stripped_spruce_wood")
            c.set(x, 1, 4, "spruce_slab[type=bottom]") if False else None
    for x in (1, 2, 3, 11, 12, 13):
        c.set(x, 0, 1, "bookshelf")
        c.set(x, 1, 1, "bookshelf" if x % 2 else "chiseled_bookshelf")
        c.set(x, 2, 1, "bookshelf")
    kit.table(c, 6, 0, 2, length=3)
    for x in (4, 10):
        kit.hang(c, x, 3, 4)
    kit.chimney(c, -1, 4, -1, top + 1)
    return h


def forge(w, c):
    """Brann's forge: an open smithy under a broad slate roof, the hearth and its stack at the back, and Pip's
    store beside it. The drop hammer stands in the middle (a model prop, see the mark)."""
    # the smithy: x 0..11, z 0..10
    for x in range(-1, 13):
        for z in range(-1, 13):
            for y in range(0, 16):
                if c.name(x, y, z) != "air":
                    c.set(x, y, z, "air")
    kit.floor(c, 0, 0, 11, 10, YARD)
    kit.foundation(c, 0, 0, 11, 10)
    for x in range(0, 12):
        for y in range(0, 5):
            mix_set(c, x, y, 0, ROUGH if y == 0 else STONE)
    for z in range(0, 11):
        for y in range(0, 5):
            if z in (0, 10) or y < 1 or z in (5,):
                mix_set(c, 0, y, z, ROUGH if y == 0 else STONE)
    for (x, z) in ((0, 0), (11, 0), (0, 10), (11, 10), (0, 5), (6, 10)):
        for y in range(0, 5):
            c.set(x, y, z, "stone_bricks" if y % 2 == 0 else "polished_andesite")
    for z in range(1, 10):
        c.set(0, 4, z, log("z"))
    for x in range(0, 12):
        c.set(x, 4, 10, log("x"))
        c.set(x, 4, 0, log("x"))
    for x in (1, 5, 7, 10):                                              # braces on the open front
        c.set(x, 3, 10, stair(TIMBER, "west" if x in (1, 7) else "east", top=True))
    for z in (3, 7):                                                     # tie beams
        for x in range(1, 11):
            c.set(x, 5, z, log("x"))
        for y in (6, 7):
            c.set(5, y, z, log("y"))
    gable_roof(c, 0, 0, 11, 10, 5, SLATE, ridge_axis="x", overhang=1, steep=False,
               gable_fill=lambda x, y, z: "spruce_planks" if x == 0 else None)
    # the hearth: a fire bed under a brick hood, the stack through the roof
    for x in range(4, 8):
        for y in range(0, 4):
            mix_set(c, x, y, 1, BRICK)
        c.set(x, 0, 2, "stone_bricks")
        c.set(x, 3, 2, "bricks")
        c.set(x, 3, 3, "brick_stairs[facing=north,half=top]")
    for x in (4, 7):
        c.set(x, 1, 2, "bricks")
        c.set(x, 2, 2, "bricks")
        c.set(x, 0, 3, "stone_brick_stairs[facing=%s,half=bottom]" % ("east" if x == 4 else "west"))
    for x in (5, 6):
        c.set(x, 1, 2, "campfire[lit=true,signal_fire=false]")
        c.set(x, 0, 3, "stone_brick_slab[type=bottom]")
    kit.chimney(c, 5, 1, 4, 13, wide=True)
    c.set(8, 0, 2, "spruce_planks")                                      # the bellows
    c.set(8, 1, 2, stair("dark_oak", "west"))
    c.set(9, 0, 2, stair("dark_oak", "west", top=True))
    kit.trough(c, 2, 0, 3, length=2, axis="z")
    for x in range(7, 10):                                               # the hammer's bed
        for z in range(5, 8):
            c.set(x, -1, z, "polished_andesite" if (x, z) != (8, 6) else "chiseled_stone_bricks")
    # The anvil is not scenery: Items' blueprint forge finds it (BlueprintForgeStation looks for an anvil near the
    # forge site) and its drop hammer strikes on it. The chain hangs from the first solid block two to four over
    # the anvil, so the hammer gets a timber gallows of its own: two posts and a beam.
    c.set(8, 0, 6, "anvil[facing=east]")
    for z in (5, 7):
        for y in range(0, 4):
            c.set(8, y, z, log("y"))
    for z in (5, 6, 7):
        c.set(8, 4, z, log("z"))
    c.mark("forge_hammer", 8, 0, 6, facing="south")
    c.mark("brann", 5, 0, 6, facing="south")
    for z in (2, 8):
        kit.hang(c, 3, 4, z + 1)
        kit.hang(c, 9, 4, z + 1)
    kit.crate(c, 1, 0, 8)
    kit.crate(c, 1, 0, 9, seed=3)
    c.set(1, 1, 9, "spruce_slab[type=bottom]")
    # the store: x 12..18, z 1..9
    sc = c.sub(12, 0, 1)
    st = Hall(sc, 7, 9, ground=4, upper=3, jetty=0, ridge="z", roof=SLATE, steep=True, infill=BOARDS,
              floor_mix=PLANK_FLOOR, doors=[("south", 3, "door")], blind=("west",), seed=5)
    st.build()
    kit.wall_lamp(sc, 2, 2, 9, "north")
    for x in (1, 5):
        for z in (1, 2, 3):
            kit.crate(sc, x, 0, z, seed=x)
        kit.crate(sc, x, 1, 1, seed=9)
    kit.hang(sc, 3, 3, 4)
    # coal and iron in the yard beside the store
    kit.heap(c, 21, 0, 4, COAL_HEAP, r=2.6, h=2, seed=1)
    kit.heap(c, 21, 0, 9, IRON_HEAP, r=2.0, h=2, seed=2)
    c.mark("pip", 15, 0, 13, facing="south")
    c.mark("forge", 6, 0, 13)


def round_tower(c, cx, cz, r, height, floor_mix=TILE_FLOOR):
    """A round stone tower with a green copper cone. Returns the y of the tip."""
    cells = {(dx, dz) for dx in range(-5, 6) for dz in range(-5, 6) if dx * dx + dz * dz <= r * r}
    ring = {p for p in cells if any((p[0] + a, p[1] + b) not in cells for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))}
    for (dx, dz) in cells:
        mix_set(c, cx + dx, -1, cz + dz, floor_mix)
        c.column_down(cx + dx, -2, cz + dz, "cobblestone", 30)
        for y in range(0, height):
            if (dx, dz) in ring:
                mix_set(c, cx + dx, y, cz + dz, ROUGH if y == 0 else STONE)
            else:
                c.set(cx + dx, y, cz + dz, "air")
        if (dx, dz) not in ring:
            for y in range(5, height, 5):
                c.set(cx + dx, y, cz + dz, "spruce_planks")
    for (dx, dz) in ring:                                                # a corbel course under the roof
        c.set(cx + dx, height - 1, cz + dz, "stone_bricks")
        c.set(cx + dx, height, cz + dz, "polished_andesite")
    tall = int(round(2.6 * (r + 1.0)))
    for i in range(tall):
        rr = (r + 1.1) * (1.0 - i / float(tall)) ** 0.85
        for dx in range(-6, 7):
            for dz in range(-6, 7):
                if dx * dx + dz * dz <= rr * rr + 0.2:
                    wx, wy, wz = c.at(cx + dx, height + 1 + i, cz + dz)
                    c.set(cx + dx, height + 1 + i, cz + dz, COPPER.pick(wx, wy, wz))
    y = height + tall
    c.set(cx, y + 1, cz, "lightning_rod[facing=up]")
    return y + 1


def assay_office(w, c):
    """The Assay Office: all stone, two storeys, a round tower with a copper cone at its corner. Ilse serves
    through the open counter in the front wall, Hanne sorts samples under the lean-to at the side."""
    W, D = 13, 10
    h = Hall(c, W, D, ground=4, upper=4, jetty=0, ridge="x", roof=SLATE, steep=True, upper_stone=True,
             floor_mix=TILE_FLOOR, doors=[("south", 10, "door")], seed=7)
    top = h.build()
    zf = D - 1
    # the counter: three open bays in the front wall, a stone sill, a slate awning
    for x in (4, 5, 6):
        c.set(x, 0, zf, "polished_andesite")
        for y in (1, 2):
            c.set(x, y, zf, "air")
        c.set(x, 3, zf, "chiseled_stone_bricks")
        c.set(x, 0, zf + 1, "air")
        c.set(x, 1, zf + 1, "air")
        c.set(x, 2, zf + 1, "air")
    for x in range(3, 8):
        c.set(x, 3, zf + 1, stair("deepslate_tile", "north"))
        c.set(x, 3, zf + 2, slab("deepslate_tile"))
    for x in (3, 7):
        c.set(x, 2, zf + 1, stair(TIMBER, "north", top=True))
        for y in (1, 2):
            c.set(x, y, zf + 1, "air")
    for x in (4, 6):
        c.set(x, 1, zf - 1, "air")
    c.set(4, 1, zf, "flower_pot")
    c.set(6, 1, zf, "lantern[hanging=false]")
    c.mark("ilse", 5, 0, zf - 1, facing="south")
    c.mark("assay_office", 5, 0, zf + 4)
    kit.wall_lamp(c, 9, 2, zf + 1, "north")
    # inside: shelves of samples along the back, the balance table
    for x in range(1, 12):
        c.set(x, 0, 1, "stripped_spruce_wood" if x % 4 == 0 else "spruce_planks")
        c.set(x, 1, 1, "spruce_slab[type=top]")
        if x % 2:
            c.set(x, 2, 1, "decorated_pot")
    kit.table(c, 8, 0, 5, length=2)
    for x in (3, 9):
        kit.hang(c, x, 3, 5)
    # the tower on the west front corner
    tip = round_tower(c, -1, zf, 3.3, 15)
    for y in (2, 3, 7, 8, 12):
        c.set(-1, y, zf + 3, "glass_pane")
        c.set(-4, y, zf, "glass_pane")
    for y in (0, 1):                                                     # a way from the hall into the tower
        c.set(1, y, zf - 1, "air")
        c.set(0, y, zf - 1, "air")
    kit.hang(c, -1, 4, zf)
    # Hanne's lean-to on the east wall: posts, a slate roof falling away from the house, the sorting tables
    for z in range(1, 9):
        for k in (1, 2, 3, 4):
            x = W - 1 + k
            mix_set(c, x, -1, z, YARD)
            c.set(x, 4 - (k + 1) // 2, z, slab("deepslate_tile", top=(k % 2 == 1)))
    for z in (1, 4, 8):
        for y in range(0, 2):
            c.set(W + 3, y, z, "dark_oak_fence")
    kit.table(c, W + 1, 0, 2, length=2, axis="z")
    kit.table(c, W + 1, 0, 6, length=2, axis="z")
    for z in (2, 6):
        c.set(W + 1, 2, z, "flower_pot")
    kit.hang(c, W + 2, 2, 4)
    kit.heap(c, W + 7, 0, 3, COPPER_HEAP, r=1.8, h=2, seed=4)
    kit.heap(c, W + 7, 0, 8, IRON_HEAP, r=1.8, h=2, seed=5)
    c.mark("hanne", W + 6, 0, 5, facing="south")
    kit.chimney(c, W - 4, 1, 4, top + 1)
    # the record board in the yard before the lean-to: a timber frame with a dark back; the plugin writes the
    # heaviest specimen of every ore on it (a text display, MineProps RECORDS)
    bz = zf + 2
    for x in (W - 1, W + 3):
        for y in range(0, 5):
            c.set(x, y, bz, log("y"))
    for x in range(W - 1, W + 4):
        c.set(x, 5, bz, log("x"))
        mix_set(c, x, -1, bz, YARD)
        mix_set(c, x, -1, bz + 1, YARD)
    for x in range(W, W + 3):
        for y in range(1, 5):
            c.set(x, y, bz, "dark_oak_planks")
        c.set(x, 0, bz, "spruce_planks")
    kit.wall_lamp(c, W - 1, 3, bz + 1, "north")
    kit.wall_lamp(c, W + 3, 3, bz + 1, "north")
    c.mark("records_board", W + 1, 0, bz + 1, facing="south")
    return h


def hearth(w, c):
    """The Hearth, Nan's kitchen: a broad plastered house under a shingle roof, a great stack in its middle, a
    terrace with tables under a timber arbour before it. Nan serves through the hatch."""
    W, D = 17, 10
    h = Hall(c, W, D, ground=4, upper=4, jetty=1, ridge="x", roof=SHINGLE, steep=True, infill=PLASTER,
             floor_mix=PLANK_FLOOR, doors=[("south", 3, "door")], seed=9)
    top = h.build()
    zf = D - 1
    kit.chimney(c, 8, 4, 0, top + 2, wide=True)
    for x in (8, 9):                                                     # the fire, open to the room
        c.set(x, 0, 6, "campfire[lit=true]")
        c.set(x, 1, 6, "iron_bars")
        c.set(x, 2, 6, "bricks")
        c.set(x, 0, 5, "bricks")
    # the hatch
    for x in (11, 12, 13):
        c.set(x, 0, zf, "spruce_planks")
        for y in (1, 2):
            c.set(x, y, zf, "air")
        c.set(x, 3, zf, log("x"))
        c.set(x, 0, zf + 1, "air")
    c.set(11, 1, zf, "flower_pot")
    c.set(13, 1, zf, "lantern[hanging=false]")
    c.set(12, 1, zf - 1, "air")
    c.mark("nan", 12, 0, zf - 1, facing="south")
    c.mark("hearth", 8, 0, zf + 9)
    # the terrace: paved, an arbour of posts and beams, three tables
    for x in range(0, W):
        for z in range(zf + 1, zf + 8):
            mix_set(c, x, -1, z, TILE_FLOOR)
            for y in range(0, 4):
                if c.name(x, y, z) not in ("air",) and z > zf + 1:
                    c.set(x, y, z, "air")
    kit.foundation(c, 0, zf + 1, W - 1, zf + 7)
    for x in (0, 4, 8, 12, 16):
        for y in range(0, 3):
            c.set(x, y, zf + 7, log("y"))
        for z in range(zf + 2, zf + 8):
            c.set(x, 3, z, log("z"))
    for x in range(0, W):
        c.set(x, 3, zf + 7, log("x"))
        if x % 4:
            c.set(x, 3, zf + 4, slab(TIMBER, top=True))
    for x in (2, 6, 14):
        kit.table(c, x, 0, zf + 4, length=1)
        c.set(x - 1, 0, zf + 4, stair("spruce", "west"))
        c.set(x + 1, 0, zf + 4, stair("spruce", "east"))
        c.set(x, 2, zf + 4, "air")
    for x in (2, 10, 14):
        kit.hang(c, x, 2, zf + 7 - 1) if False else None
    for x in (4, 12):
        c.set(x, 2, zf + 6, "lantern[hanging=true]")
    kit.wall_lamp(c, 5, 2, zf + 2, "north")
    # inside: benches and a long table
    for x in (2, 3, 4, 5):
        kit.table(c, x, 0, 3)
        c.set(x, 0, 2, stair("spruce", "north"))
    for x in (3, 13):
        kit.hang(c, x, 3, 4)
    for x in (11, 12, 13, 14):
        c.set(x, 0, 2, "spruce_planks")
        c.set(x, 1, 2, "decorated_pot" if x % 2 else "flower_pot")
    return h


def derrick(c, x, z, height=9, reach=6):
    """A timber crane: a mast with a stay, a jib out to the front (+z), a chain and a block."""
    for y in range(0, height + 1):
        c.set(x, y, z, log("y"))
    c.set(x, -1, z, "polished_andesite")
    for i in range(0, reach + 1):
        c.set(x, height - 2 + (i + 1) // 3, z + i, log("z"))
    for i in range(1, 4):
        c.set(x, height - 2 - i, z + i, stair(TIMBER, "south", top=True))
    for i in range(1, 5):
        c.set(x, height - i, z - i, "dark_oak_fence")
    top = height - 2 + (reach + 1) // 3
    for y in range(3, top):
        c.set(x, y, z + reach, "chain[axis=y]")
    c.set(x, 2, z + reach, "dark_oak_fence")
    return top


def ore_yard(w, c):
    """The ore yard: an open shed on posts, heaps of what came up, a crane, a fence round it. The upper end of
    Kip's ore line."""
    W, D = 23, 17
    for x in range(-1, W + 1):
        for z in range(-1, D + 1):
            for y in range(0, 14):
                if c.name(x, y, z) != "air":
                    c.set(x, y, z, "air")
            mix_set(c, x, -1, z, YARD)
    # the shed along the back: x 1..15, z 1..6
    for x in (1, 8, 15):
        for z in (1, 6):
            for y in range(0, 5):
                c.set(x, y, z, log("y"))
            c.set(x, -1, z, "polished_andesite")
    for x in range(1, 16):
        for z in (1, 6):
            c.set(x, 4, z, log("x"))
    for x in (1, 8, 15):
        for z in range(1, 7):
            c.set(x, 4, z, log("z"))
        c.set(x, 3, 2, stair(TIMBER, "north", top=True))
        c.set(x, 3, 5, stair(TIMBER, "south", top=True))
    for x in range(1, 16):
        for y in range(0, 4):
            if x not in (1, 8, 15):
                c.set(x, y, 1, "spruce_planks" if (x + y) % 5 else "dark_oak_planks")
    gable_roof(c, 1, 1, 15, 6, 5, SHINGLE, ridge_axis="x", overhang=1, steep=False)
    kit.heap(c, 4, 0, 4, IRON_HEAP, r=2.4, h=3, seed=11)
    kit.heap(c, 11, 0, 4, COPPER_HEAP, r=2.4, h=3, seed=12)
    for x in (5, 12):
        kit.hang(c, x, 3, 6)
    # the open yard: coal, spoil, the crane, sawn props
    kit.heap(c, 19, 0, 4, COAL_HEAP, r=2.8, h=3, seed=13)
    kit.heap(c, 19, 0, 12, ["gravel", "cobblestone", "andesite", "tuff"], r=3.0, h=3, seed=14)
    derrick(c, 9, 9)
    for i in range(0, 5):                                               # a stack of pit props
        for k in range(0, 3 - (i // 2) * 0):
            c.set(2 + i, 0, 10 + k, log("x", "spruce"))
        if i < 4:
            c.set(2 + i, 1, 11, log("x", "spruce"))
    # the fence, with the gate to the front
    for x in range(0, W):
        for z in (0, D - 1):
            if z == D - 1 and 9 <= x <= 13:
                continue
            c.set(x, 0, z, "dark_oak_fence" if x % 4 else "stone_brick_wall")
    for z in range(0, D):
        for x in (0, W - 1):
            c.set(x, 0, z, "dark_oak_fence" if z % 4 else "stone_brick_wall")
    for x in (8, 14):
        for y in (0, 1, 2):
            c.set(x, y, D - 1, log("y"))
    for x in range(8, 15):
        c.set(x, 3, D - 1, log("x"))
    c.set(11, 2, D - 1, "lantern[hanging=true]")
    c.mark("ore_yard", 11, 0, D + 2)
    c.mark("ore_line_top", 11, 0, D - 3)


def cottage(w, cx, cz, facing, wd=8, dp=6, floors=2, seed=0, roof="slate", chimney_side="left"):
    """A miner's cottage from Morningbell's house kit, in this town's materials."""
    from houses import House, dress_front, PLASTER_WARM
    c = kit.place(w, cx, cz, wd, dp, facing, G)
    h = House(c, wd, dp, floors=floors, jetty=(floors == 2), ridge="x", roof=roof, timber="dark_oak",
              plaster=PLASTER_WARM, wood="spruce", seed=seed, chimney=(chimney_side, 2), stone_ground="full",
              fit_out=False)
    h.build()
    dress_front(c, wd, dp, h, seed=seed)
    kit.hang(c, wd // 2, 3, dp // 2)
    return c, h


def pump_house(w):
    """Where the stream leaves the pond: a small wheel house astride the water, its wheel in the stream."""
    c = Canvas(w, 119, G, 554)
    for x in range(0, 7):
        for z in range(0, 4):
            mix_set(c, x, -1, z, TILE_FLOOR)
    h = Hall(c, 7, 4, ground=4, upper=0, ridge="x", roof=SLATE, steep=True, floor_mix=TILE_FLOOR,
             doors=[("west", 1, "door")], blind=("south",), seed=13)
    h.build()
    # the wheel, in the plane of the stream, on the south wall
    cy, cz = 2, 5
    for dx in range(-3, 4):
        for dy in range(-3, 4):
            d = math.hypot(dx, dy)
            if 2.5 <= d < 3.5:
                c.set(3 + dx, cy + dy, cz, "spruce_planks")
            elif d > 0 and (dx == 0 or dy == 0) and d < 2.5:
                c.set(3 + dx, cy + dy, cz, "spruce_fence")
    c.set(3, cy, cz, log("z"))
    c.set(3, cy, cz - 1, log("z"))
    w.mark("pump_house", 122, G, 552)


# ------------------------------------------------------------------------------------------- streets
SOFT_GROUND = {"grass_block", "dirt", "coarse_dirt", "gravel", "stone", "andesite", "cobblestone", "tuff"}
PAVE = ["stone_bricks", "stone_bricks", "cobblestone", "andesite", "stone_bricks", "gravel", "cracked_stone_bricks",
        "cobblestone"]


def pave(w, pts, width=3):
    """Pave a way along a polyline of (x, z) points, where the ground is open."""
    half = (width - 1) / 2.0
    for (xa, za), (xb, zb) in zip(pts, pts[1:]):
        n = int(max(abs(xb - xa), abs(zb - za)) * 2) + 1
        for i in range(n + 1):
            t = i / n
            px, pz = xa + (xb - xa) * t, za + (zb - za) * t
            for ox in range(-int(half) - 1, int(half) + 2):
                for oz in range(-int(half) - 1, int(half) + 2):
                    x, z = int(math.floor(px)) + ox, int(math.floor(pz)) + oz
                    if math.hypot(x + 0.5 - px, z + 0.5 - pz) > half + 0.55:
                        continue
                    if w.name(x, RIM, z) in SOFT_GROUND and w.name(x, G, z) in ("air", "short_grass", "fern"):
                        w.set(x, G, z, "air")
                        w.set(x, RIM, z, PAVE[int(hash01(x, 7, z, 541) * len(PAVE))])


def ring_point(angle, r=57.0):
    a = math.radians(angle)
    return (AX + 0.5 + r * math.cos(a), AZ + 0.5 + r * math.sin(a))


def spur(w, cmark, width=3):
    """A way from a place's mark to the ring street."""
    m = w.marks[cmark]
    ang = math.degrees(math.atan2(m["z"] - AZ, m["x"] - AX))
    pave(w, [(m["x"] + 0.5, m["z"] + 0.5), ring_point(ang)], width)


def bridge(w):
    """Where the ring street crosses the stream: a deck of stone slabs with a parapet either side."""
    for x in range(103, 114):
        zs = [z for z in range(555, 566) if "water" in w.get(x, RIM, z)]
        if not zs:
            continue
        for z in range(min(zs) - 1, max(zs) + 2):
            r = math.hypot(x - AX, z - AZ)
            if 51.5 < r < 58.6:
                w.set(x, G, z, "stone_brick_slab[type=bottom]")
    for z in range(556, 565):
        for x in range(103, 114):
            r = math.hypot(x - AX, z - AZ)
            if w.name(x, G, z) == "stone_brick_slab" and (
                    w.name(x - 1, G, z) != "stone_brick_slab" or w.name(x + 1, G, z) != "stone_brick_slab"):
                if "water" in w.get(x, RIM, z):
                    w.set(x, G, z, "stone_bricks")
                    w.set(x, G + 1, z, "stone_brick_wall")


def street_lamps(w):
    import decor
    for k in range(18):
        ang = k * 20
        a = math.radians(ang)
        x, z = int(math.floor(AX + 0.5 + 58.5 * math.cos(a))), int(math.floor(AZ + 0.5 + 58.5 * math.sin(a)))
        if w.name(x, RIM, z) != "air" and "water" not in w.get(x, RIM, z) and w.is_air(x, G, z):
            decor.lamp(w, x, G, z, toward=(-round(math.cos(a)), -round(math.sin(a))) if abs(math.cos(a)) != abs(
                math.sin(a)) else (-1, 0))


def benches(w):
    """Benches on the outer edge of the ring street, between the lamps, looking into the pit: the mine's own bench
    (prop mine_bench, two seats each; Robb 2026-12-09: "die Bänke dort durch echte Bänke ersetzen ... passend zu ner
    Mine")."""
    n = 0
    for k in range(18):
        ang = k * 20 + 10
        a = math.radians(ang)
        if abs(math.cos(a)) > abs(math.sin(a)):
            face, along = ("west" if math.cos(a) > 0 else "east"), (0, 1)
        else:
            face, along = ("north" if math.sin(a) > 0 else "south"), (1, 0)
        x, z = int(math.floor(AX + 0.5 + 57.6 * math.cos(a))), int(math.floor(AZ + 0.5 + 57.6 * math.sin(a)))
        cells = [(x + along[0] * i, z + along[1] * i) for i in (-1, 0, 1)]
        if not all(w.name(cx, RIM, cz) in ("stone_bricks", "cobblestone", "andesite", "gravel", "cracked_stone_bricks")
                   and w.is_air(cx, G, cz) and w.is_air(cx, G + 1, cz) for cx, cz in cells):
            continue
        if any(x1 - 1 <= x <= x2 + 1 and z1 - 1 <= z <= z2 + 1 for (x1, z1, x2, z2) in _taken):
            continue
        entry = decor.put(w, "mine_bench", x + 0.5, G, z + 0.5, yaw=kit.YAW[face], light=0, posts=False)
        decor.seat(w, entry)
        n += 1
    return n


# ----------------------------------------------------------------------------------------------- the working yards
# Last polish (2026-12-09, Robb: "nich teilweise etwas ZU viele Häuser ... evt etwas ausdünnen, nur da lassen, was
# wir auch wirklich nutzen und brauchen"): of sixteen cottages three stay, as the Miners' Row beside the Hearth.
# Where the others stood the mine works in the open: a timber yard, two cribs (where the men eat: a cable drum for
# a table, benches and stools one can sit on), the spoil tip with its crane, the drill shed. All furniture and
# plant are our own props.

def yard_ground(c, wd, dp, mix=YARD):
    """Open working ground: the plot cleared, a floor of the yard's mix with a ragged edge."""
    for x in range(-1, wd + 1):
        for z in range(-1, dp + 1):
            edge = x in (-1, wd) or z in (-1, dp)
            wx, _, wz = c.at(x, 0, z)
            if edge and hash01(wx, 3, wz, 561) < 0.55:
                continue
            if c.name(x, -1, z) in ("air", "water"):
                continue
            for y in range(0, 3):
                if c.name(x, y, z) in ("short_grass", "fern", "dandelion", "oxeye_daisy", "cornflower", "azure_bluet"):
                    c.set(x, y, z, "air")
            mix_set(c, x, -1, z, mix)


def shelter(c, x1, z1, x2, z2, height=3):
    """A roof on four posts, open all round: boards on a frame, low towards the back (local -z)."""
    for (x, z) in ((x1, z1), (x2, z1), (x1, z2), (x2, z2)):
        for y in range(0, height):
            c.set(x, y, z, log("y"))
        c.set(x, -1, z, "polished_andesite")
    for x in range(x1, x2 + 1):
        for z in (z1, z2):
            c.set(x, height, z, log("x"))
    for z in range(z1, z2 + 1):
        for x in (x1, x2):
            c.set(x, height, z, log("z"))
    for x in range(x1 - 1, x2 + 2):
        for z in range(z1 - 1, z2 + 2):
            if c.name(x, height + 1, z) == "air":
                c.set(x, height + 1, z, slab("spruce" if (x + z) % 4 else "dark_oak"))
    for (x, z, f) in ((x1, z1 + 1, "north"), (x2, z1 + 1, "north"), (x1, z2 - 1, "south"), (x2, z2 - 1, "south")):
        c.set(x, height - 1, z, stair(TIMBER, f, top=True))


def crib(w, c, name):
    """A crib: where a shift eats. A cable drum for a table under a board roof, a bench each side, a stool at each
    end, a miner's lamp on the table. 9 wide, 7 deep, open to the street (+z)."""
    yard_ground(c, 9, 7)
    shelter(c, 1, 1, 7, 5)
    kit.prop(c, "mine_table", 4, 0, 3, body=((0, 0, 0),))
    kit.prop(c, "pit_lamp_stand", 4, 0, 3, raise_by=12.2 / 16.0)
    c.set(4, 1, 3, "light[level=13]")
    kit.prop(c, "mine_bench", 4, 0, 2, face="south", off=(0.0, -0.25))
    kit.prop(c, "mine_bench", 4, 0, 4, face="north", off=(0.0, 0.25))
    kit.prop(c, "mine_chair", 2, 0, 3, face="east", off=(0.3, 0.0))
    kit.prop(c, "mine_chair", 6, 0, 3, face="west", off=(-0.3, 0.0))
    kit.prop(c, "sacks", 2, 0, 1, face="south")
    kit.hang(c, 2, 2, 3)
    kit.hang(c, 6, 2, 3)
    c.mark(name, 4, 0, 8)


def timber_yard(w, c):
    """The timber yard: pit props sawn and stacked for the sets below, a saw trestle, a barrow. 11 wide, 8 deep."""
    yard_ground(c, 11, 8)
    for (x, z) in ((2, 1), (5, 1), (8, 1)):
        kit.prop(c, "timber_stack", x, 0, z, face="south", body=((0, 0, 0),))
    kit.prop(c, "timber_stack", 2, 0, 4, face="east", turn=8.0, body=((0, 0, 0),))
    # the saw trestle: a log across two trestles, half cut through
    for x in (5, 8):
        c.set(x, 0, 4, "dark_oak_fence")
    for x in range(4, 10):
        c.set(x, 1, 4, log("x", "spruce"))
    c.set(9, 0, 5, log("y", "spruce"))                               # the off-cut
    kit.prop(c, "wheelbarrow", 7, 0, 6, face="east", turn=-20.0)
    kit.prop(c, "tool_rack", 10, 0, 2, face="west")
    kit.lamp(c, 0, 0, 6, toward="east", kind="pit_lamp")
    c.mark("timber_yard", 5, 0, 9)


def spoil_tip(w, c):
    """The spoil tip: the rock that is no ore, tipped in a heap behind a short length of track; the crane that
    lifts the tubs, one tub that left the rails. 13 wide, 10 deep."""
    yard_ground(c, 13, 10)
    kit.heap(c, 8, 0, 3, ["gravel", "cobblestone", "andesite", "tuff"], r=4.2, h=4, seed=31)
    kit.heap(c, 3, 0, 2, ["gravel", "andesite", "cobblestone"], r=2.2, h=2, seed=32)
    derrick(c, 1, 5, height=8, reach=5)
    for z in range(5, 10):
        kit.prop(c, "rail", 6, 0, z, face="south")
    kit.prop(c, "rail_buffer", 6, 0, 4, face="north")
    kit.prop(c, "cart", 6, 0, 8, face="south")
    kit.prop(c, "cart_load", 6, 0, 8, face="south")
    c.set(6, 0, 8, "barrier")
    kit.prop(c, "cart_tipped", 9, 0, 7, face="south", turn=25.0, body=((0, 0, 0),))
    kit.prop(c, "wheelbarrow", 11, 0, 5, face="north", turn=30.0)
    kit.lamp(c, 12, 0, 9, toward="west", kind="pit_lamp")
    c.mark("spoil_tip", 6, 0, 11)


def drill_shed(w, c):
    """The drill shed: a spare rock drill under a roof, the smith's rack, timber for its skids. 9 wide, 7 deep."""
    yard_ground(c, 9, 7)
    shelter(c, 1, 1, 7, 4)
    for x in range(1, 8):                                             # boarded at the back
        for y in range(0, 3):
            if c.name(x, y, 1) == "air":
                c.set(x, y, 1, "spruce_planks" if (x + y) % 5 else "dark_oak_planks")
    kit.prop(c, "rock_drill", 4, 0, 3, face="south", body=((0, 0, 0), (0, 0, -1)))
    kit.prop(c, "tool_rack", 2, 0, 2, face="south")
    kit.prop(c, "timber_stack", 6, 0, 5, face="east", off=(0.0, 0.3), body=((0, 0, 0),))
    kit.prop(c, "mine_chair", 2, 0, 4, face="east")
    kit.hang(c, 4, 2, 2)
    c.mark("drill_shed", 4, 0, 8)


def ilses_square(w, c):
    """Before Ilse's counter (the Assay Office's canvas): a table and seats beside the way, where one waits for a
    sample to be weighed."""
    zf = 9
    kit.prop(c, "mine_table", 12, 0, zf + 4, body=((0, 0, 0),))
    kit.prop(c, "mine_chair", 12, 0, zf + 3, face="south", off=(0.0, -0.1))
    kit.prop(c, "mine_chair", 14, 0, zf + 4, face="west", off=(-0.4, 0.0))
    kit.prop(c, "mine_chair", 10, 0, zf + 4, face="east", off=(0.4, 0.0))
    kit.prop(c, "mine_bench", 12, 0, zf + 6, face="north", off=(0.0, -0.2))


def greens(w):
    """Grass, ferns and a few flowers on the open ground; nothing next to timber."""
    b = w.blocks
    y0 = w.y0
    grass = w.id("grass_block")
    top, above = b[RIM - y0], b[G - y0]
    zi, xi = np.nonzero((top == grass) & (above == 0))
    for z_, x_ in zip(zi, xi):
        x, z = int(x_) + w.x0, int(z_) + w.z0
        r = hash01(x, 11, z, 551)
        if r < 0.22:
            w.set(x, G, z, "short_grass")
        elif r < 0.26:
            w.set(x, G, z, "fern")
        elif r < 0.275:
            w.set(x, G, z, ("dandelion", "oxeye_daisy", "cornflower", "azure_bluet")[int(r * 4000) % 4])


RING_R = 58.6
# Heaps of ore in the town are scenery, so they are built from blocks the Mining plugin does not treat as ore
# (raw ore and coal blocks would be minable and pay out in the middle of the ore yard).
COAL_HEAP = ["blackstone", "smooth_basalt", "blackstone", "polished_blackstone"]
IRON_HEAP = ["dripstone_block", "dripstone_block", "tuff", "granite"]
COPPER_HEAP = ["granite", "terracotta", "granite", "andesite"]                                 # outer edge of the ring street
_taken = []                                   # world boxes (x1, z1, x2, z2) of what stands already


def box_of(c, x1, z1, x2, z2):
    ax, _, az = c.at(x1, 0, z1)
    bx, _, bz = c.at(x2, 0, z2)
    return (min(ax, bx), min(az, bz), max(ax, bx), max(az, bz))


def seat(w, angle, facing, wd, dp, gap=3.0, pad=(0, 0, 0, 0), r0=60.0, r_max=96.0):
    """The canvas of a building at this angle of the ring, as close to the street as it fits: its footprint
    (local x -pad[0]..wd-1+pad[1], z -pad[2]..dp-1+pad[3]) clear of the street by `gap` and of everything
    seated before. None when there is no room."""
    r = r0
    while r <= r_max:
        cx, cz = centre(angle, r)
        c = kit.place(w, cx, cz, wd, dp, facing, G)
        x1, z1, x2, z2 = box_of(c, -pad[0], -pad[2], wd - 1 + pad[1], dp - 1 + pad[3])
        near = min(math.hypot(x + 0.5 - (AX + 0.5), z + 0.5 - (AZ + 0.5))
                   for x in range(x1, x2 + 1) for z in range(z1, z2 + 1) if x in (x1, x2) or z in (z1, z2))
        far = max(math.hypot(x - AX, z - AZ) for x in (x1, x2) for z in (z1, z2))
        clash = any(not (x2 + 2 < bx1 or bx2 + 2 < x1 or z2 + 2 < bz1 or bz2 + 2 < z1)
                    for (bx1, bz1, bx2, bz2) in _taken)
        if near >= RING_R + gap and not clash and far < 99:
            if all(w.name(x, RIM, z) not in ("air", "water") for x in range(x1, x2 + 1) for z in range(z1, z2 + 1)):
                _taken.append((x1, z1, x2, z2))
                return c
        r += 1.0
    return None


def forecourt(w, c, xa, xb, z0, mix=None):
    """Pave the ground between a front and the ring street: every cell in front of local x xa..xb, from z0 on."""
    for x in range(xa, xb + 1):
        for k in range(z0, z0 + 40):
            wx, _, wz = c.at(x, 0, k)
            if math.hypot(wx - AX, wz - AZ) < RING_R - 0.5:
                break
            if w.name(wx, RIM, wz) in SOFT_GROUND and w.name(wx, G, wz) in ("air", "short_grass", "fern"):
                w.set(wx, G, wz, "air")
                w.set(wx, RIM, wz, PAVE[int(hash01(wx, 7, wz, 541) * len(PAVE))])


def centre(angle, r):
    a = math.radians(angle)
    return int(round(AX + r * math.cos(a))), int(round(AZ + r * math.sin(a)))


def trees(w):
    """Spruces on the outer ground and on the crags, in loose groups, well clear of every roof and way."""
    from flora import Forest
    from noise import Rng, fbm
    forest = Forest(w, None)
    rng = Rng(7741)
    grass = ("grass_block",)
    n = 0
    for _ in range(5200):
        ang, r = rng.range(-180, 180), rng.range(66, 150)
        x, z = centre(ang, r)
        if float(fbm(x, z, 26, 2, 771)) < (0.1 if r < 100 else -0.08):
            continue
        y = None
        for yy in range(RIM + 34, RIM - 1, -1):
            if not w.is_air(x, yy, z):
                y = yy
                break
        if y is None or w.name(x, y, z) not in grass:
            continue
        if any(x1 - 5 <= x <= x2 + 5 and z1 - 5 <= z <= z2 + 5 for (x1, z1, x2, z2) in _taken):
            continue
        if not all(w.name(x + dx, y + dy, z + dz) in ("air", "short_grass", "fern") for dx in range(-3, 4)
                   for dz in range(-3, 4) for dy in range(1, 14)):
            continue
        if not all(w.name(x + dx, y, z + dz) in ("grass_block", "dirt", "stone", "andesite", "gravel", "coarse_dirt")
                   for dx in (-2, 0, 2) for dz in (-2, 0, 2)):
            continue
        for dx in range(-1, 2):
            for dz in range(-1, 2):
                if w.name(x + dx, y + 1, z + dz) != "air":
                    w.set(x + dx, y + 1, z + dz, "air")
        forest.spruce(x, y, z, rng, tall=rng.chance(0.35))
        n += 1
    return n


def build(w):
    del _taken[:]
    _taken.extend([(44, 478, 62, 500), (40, 505, 66, 545)])              # the landing with its gate, the pier
    _taken.append((66, 476, 88, 496))                                    # Wick's Bench
    _taken.append((100, 552, 150, 568))                                  # the stream and the pond
    landing(w)
    gate(w)
    headworks(w)

    c = seat(w, -38, "west", 15, 13, pad=(2, 1, 0, 0))
    contract_office(w, c)
    forecourt(w, c, -1, 15, 9)
    c = seat(w, 38, "west", 19, 11, pad=(1, 5, 1, 3))
    forge(w, c)
    forecourt(w, c, -1, 24, 11)
    c = c_assay = seat(w, 90, "north", 13, 10, pad=(5, 9, 0, 4))
    assay_office(w, c)
    forecourt(w, c, -5, 21, 10)
    c = seat(w, 141, "east", 17, 17, pad=(2, 1, 0, 0))
    hearth(w, c)
    forecourt(w, c, -1, 17, 17)
    c = seat(w, 188, "east", 23, 17, gap=2.0)
    ore_yard(w, c)
    forecourt(w, c, 7, 15, 17)
    pump_house(w)

    ilses_square(w, c_assay)
    # the Miners' Row: three cottages beside the Hearth (of sixteen; see "the working yards" above)
    n = 0
    for (ang, facing, wd, dp, floors) in ((152, "east", 7, 6, 1), (163, "east", 8, 6, 2), (175, "east", 7, 6, 2)):
        c = seat(w, ang, facing, wd, dp, gap=2.5, pad=(2, 2, 1, 2), r_max=84.0)
        if c is None:
            continue
        n += 1
        from houses import House, dress_front, PLASTER_WARM
        h = House(c, wd, dp, floors=floors, jetty=(floors == 2), ridge="x", roof="slate" if n % 3 else "shingle",
                  timber="dark_oak", plaster=PLASTER_WARM, wood="spruce", seed=20 + n,
                  chimney=("left" if n % 2 else "right", 2), stone_ground="full", fit_out=False)
        h.build()
        dress_front(c, wd, dp, h, seed=n)
        kit.hang(c, wd // 2, 3, dp // 2)
        forecourt(w, c, h.door - 1, h.door + 1, dp)
        c.mark("cottage_%d" % n, h.door, 0, dp + 1)
    # the working yards where cottages stood
    for (ang, facing, wd, dp, make) in (
            (16, "west", 11, 8, timber_yard),
            (62, "north", 9, 7, lambda w_, c_: crib(w_, c_, "crib_south")),
            (114, "north", 13, 10, spoil_tip),
            (226, "east", 9, 7, drill_shed),
            (-63, "south", 9, 7, lambda w_, c_: crib(w_, c_, "crib_landing"))):
        c = None
        for da in (0, 3, -3, 6, -6, 9, -9):
            c = seat(w, ang + da, facing, wd, dp, gap=2.5, pad=(1, 1, 1, 1), r_max=84.0)
            if c is not None:
                break
        if c is None:
            print("no room for the yard at", ang)
            continue
        make(w, c)
        forecourt(w, c, wd // 2 - 1, wd // 2 + 1, dp)
    bridge(w)
    pave(w, [(56.5, 488.5), (66, 487), (70.5, 486.5)], 2)                 # to Wick's Bench
    pave(w, [(118.5, 555.5), (112, 552), ring_point(-8)], 2)              # to the pump house
    street_lamps(w)
    benches(w)
    trees(w)
    greens(w)
