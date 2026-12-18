"""The places of the Foraging Isle: where people work, keep the books and wait for the forager.

Every place stands on its own levelled plot at the end of its path (plan.ROADS' side paths lead to them): one
building of the main island's kit or a small build of its own, its yard, the furniture as notes (props.py gives
them their models later), the lamps as marks (dress.py makes them lamp props with their light), and the NPC's stage
(plan.CAST: 7 x 4 open air, three cells of floor in front, twelve blocks between two talkers).

The places, in strand order:
  The Landing      Canopy's Post: Miss Canopy's open shelter facing the pad (the isle lesson, FO2)
  Elderwood Vale   the Sawyers' Clearing (Pell Ardwin, the Lumber Board, FO3) with the shed and the log pond;
                   the Woodwright's yard (Tamsin Holt) under the Ranger's Gate; the Wayshrine with the Heart's
                   sapling and the rite table; the Sunscar Draft's vent at the foot of the Sunscar Wall
  Frostpine        the Frostpine Lodge (Hollis Frost, FO4); the Frost Horn look-out
  Canopy Crown     the bamboo camp
  Sunscar          the Resin Camp, the oasis rest, the Sun Prow's arch
  Gloamwood        Juniper Quell's Ledger House (FO5), the Root Door of the sealed Heartroot Hollow, the Gloam
                   Chimney's vent in the cleft, the Heart Draft's vent
  Brinefall        the stilt house at the end of the stilt path
  Blossom          the Petal Shrine
  The summit       Old Hazel's bower under the Old Heart (FO7)

Rules (docs/mainisland/DESIGN.md, HANDOFF section 7): no furniture of blocks (notes), no vanilla lamps (marks), no
containers or work blocks, building timber never beside a tree's leaves (forests.py keeps the crowns off), nothing
that burns, grows or falls.
"""
import math

import numpy as np

import kit
import land
import plan as P
import town as T
from build import Canvas, Mix, RoofMat, mix_set, slab, stair
from noise import hash01
from plan import X0, Z0
from world import base_name

# ----------------------------------------------------------------------------------------------- the plots
# name -> centre (x, z), radius, top block y of the levelled ground (None: the ground's median there), margin
PLOTS = {
    "canopy_post": dict(at=(573, -197), r=6.0, y=90, margin=4),
    "sawyers": dict(at=(650, -273), r=8.5, y=95, margin=5),
    "woodwright": dict(at=(665, -318), r=8.0, y=96, margin=5),
    "wayshrine": dict(at=(621, -144), r=6.0, y=89, margin=4),
    "sunscar_draft": dict(at=(677, -86), r=4.0, y=None, margin=3),
    "frost_lodge": dict(at=(785, -320), r=8.5, y=115, margin=5),
    "frost_horn": dict(at=(810, -395), r=4.5, y=118, margin=3),
    "bamboo_camp": dict(at=(872, -211), r=6.5, y=121, margin=4),
    "resin_camp": dict(at=(783, -26), r=8.5, y=119, margin=4),
    "ledger": dict(at=(705, -196), r=7.5, y=131, margin=5),
    "petal_shrine": dict(at=(802, -233), r=6.5, y=159, margin=4),
    "wren_bower": dict(at=(769, -186), r=7.0, y=173, margin=3),
    "heart_draft": dict(at=(716, -176), r=4.5, y=132, margin=3),
}

# the cast's stages: where each one stands, facing (the stage check's four ways), filled in by the builders
STAGES = {}

VALE = kit.STYLES["craft"]
SHED = kit.Style("sawyers", kit.FIELDSTONE, "cobblestone", "dark_oak", Mix([("spruce_planks", 5),
                 ("dark_oak_planks", 1.3)], scale=1.8, seed=1501), kit.SHINGLE, base2=kit.ROUGH, wood="dark_oak",
                 shutter="spruce", door="spruce")
YARD = Mix([("coarse_dirt", 5), ("podzol", 1.6), ("rooted_dirt", 1.4), ("packed_mud", 0.9), ("gravel", 0.6)],
           scale=3.2, seed=1503)
CHIPS = Mix([("podzol", 3), ("coarse_dirt", 2), ("rooted_dirt", 2), ("packed_mud", 1)], scale=1.3, seed=1505)
SHRINE = Mix([("mossy_stone_bricks", 3), ("stone_bricks", 4), ("cracked_stone_bricks", 1), ("mossy_cobblestone", 1)],
             scale=1.7, seed=1507)
SHINGLES = RoofMat("spruce", "dark_oak", share=0.18, ridge="dark_oak", seed=1509)
FROSTSTONE = Mix([("cobblestone", 4), ("andesite", 3), ("diorite", 1.4), ("calcite", 0.6), ("mossy_cobblestone", 0.5)],
                 scale=2.2, seed=1511)
LODGE = kit.Style("lodge", FROSTSTONE, "stone_bricks", "spruce", Mix([("spruce_planks", 4),
                  ("stripped_spruce_wood", 1.2)], scale=1.6, seed=1513), kit.SLATE, base2=kit.ROUGH, wood="spruce",
                  shutter="dark_oak", door="dark_oak")
SNOWYARD = Mix([("snow_block", 4), ("packed_mud", 1.0), ("coarse_dirt", 1.4), ("gravel", 0.8)], scale=2.6, seed=1515)
SOIL = ("grass_block", "dirt", "coarse_dirt", "moss_block", "podzol", "rooted_dirt", "snow_block", "mud")
SOFT = set(kit.STANDS_IN) | {"water", "snow"}


def _lot(x1, z1, x2, z2, face):
    return T.Lot(x1, z1, x2, z2, face, 2, "civic")


def top_y(w, x, z, start=200, down=160):
    """The top solid block's y in the column (x, z)."""
    y = start
    while y > start - down and w.name(x, y, z) in SOFT:
        y -= 1
    return y


def stage(c, npc, x, y, z, facing):
    """The NPC's stage: its feet at (x, y, z), looking `facing` (north, south, west, east)."""
    kit.note(c, "stage", x, y, z, name=npc, facing=facing)
    wx, wy, wz = c.at(x, y, z)
    STAGES[npc] = (wx, wy, wz, facing)


def yard(w, g, key, mix=YARD, ragged=1.6, rough=0.55):
    """The plot's floor: the yard's own ground over the levelled soil, the grass coming in at a ragged edge."""
    p = PLOTS[key]
    cx, cz = p["at"]
    y = p["y"]
    r = p["r"]
    for z in range(int(cz - r) - 1, int(cz + r) + 2):
        for x in range(int(cx - r) - 1, int(cx + r) + 2):
            d = math.hypot(x + 0.5 - cx, z + 0.5 - cz)
            if d > r or not w.inside(x, y, z) or w.name(x, y, z) not in SOIL:
                continue
            if r - d < ragged and hash01(x, 1, z, 1521) < rough:
                continue
            w.set(x, y, z, mix.at(x, y, z))
            for yy in (y + 1, y + 2):
                if not w.is_air(x, yy, z) and w.name(x, yy, z) in SOFT:
                    w.set(x, yy, z, "air")


def lamp_post(c, x, y, z, wood="spruce", high=2, cap=True, staff=True):
    """A lamp where a way needs one. On open ground it is the isle's own: the lamp mark on the ground, where
    decorate.py stands the crooked staff with its firefly jar on a hook over the way (the ground is found down
    or up from y: a lamp never floats). staff=False: a post of fence on a log foot with the jar on top."""
    if staff:
        w = c.w
        wx, wy, wz = c.at(x, y, z)
        cover = set(kit.STANDS_IN) | {"snow"}
        k = 0
        while k < 8 and w.inside(wx, wy - 1, wz) and w.name(wx, wy - 1, wz) in cover:
            wy, k = wy - 1, k + 1
        while k < 12 and w.inside(wx, wy, wz) and w.name(wx, wy, wz) not in cover:
            wy, k = wy + 1, k + 1
        kit.lamp(c, x, y + wy - c.at(x, y, z)[1], z, "post")
        return
    c.set(x, y, z, "stripped_bamboo_block[axis=y]" if wood == "bamboo" else "stripped_%s_log[axis=y]" % wood)
    for k in range(1, high):
        c.set(x, y + k, z, "%s_fence" % wood)
    kit.lamp(c, x, y + high, z, "post")


def clear(c, x1, y1, z1, x2, y2, z2):
    for x in range(min(x1, x2), max(x1, x2) + 1):
        for z in range(min(z1, z2), max(z1, z2) + 1):
            for y in range(y1, y2 + 1):
                wx, wy, wz = c.at(x, y, z)
                if c.w.inside(wx, wy, wz) and not c.w.is_air(wx, wy, wz) and c.w.name(wx, wy, wz) in SOFT:
                    c.set(x, y, z, "air")


def footing(c, x, y, z, mix=kit.ROUGH, down=10):
    """Fill under (x, y, z) down to the ground: a building's plinth where the plot falls away at its edge."""
    for k in range(1, down):
        wx, wy, wz = c.at(x, y - k, z)
        if not c.w.inside(wx, wy, wz) or c.w.name(wx, wy, wz) not in SOFT:
            break
        mix_set(c, x, y - k, z, mix)


def pitched(c, x1, z1, x2, z2, y, mat, axis="x", over=1, steep=False):
    """A gable roof from the toolkit with its gables closed in boards."""
    from build import gable_roof
    return gable_roof(c, x1, z1, x2, z2, y, mat, ridge_axis=axis, overhang=over, steep=steep,
                      gable_fill=lambda x, yy, z: "spruce_planks")


# ----------------------------------------------------------------------------------------------- the landing
def canopy_post(w, g, log):
    """Miss Canopy's post: an open shelter on four posts beside the landing, its open side to the Vale road, a
    notice board and a bench under the roof; she stands before it facing the road, where every new forager comes
    off the landing."""
    y = PLOTS["canopy_post"]["y"]
    c = Canvas(w, 0, 0, 0)
    yard(w, g, "canopy_post", mix=Mix([("coarse_dirt", 3), ("packed_mud", 1.2), ("gravel", 1.0), ("rooted_dirt", 1.0)],
                                      scale=2.4, seed=1531), rough=0.65)
    x1, z1, x2, z2 = 570, -197, 576, -193                             # the shelter: open to the north
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            mix_set(c, x, y, z, Mix([("spruce_planks", 5), ("dark_oak_planks", 1)], scale=1.6, seed=1533))
            footing(c, x, y, z)
            clear(c, x, y + 1, z, x, y + 5, z)
    for (x, z) in ((x1, z1), (x1, z2), (x2, z1), (x2, z2)):
        c.set(x, y, z, "stripped_dark_oak_log[axis=y]")
        for k in range(1, 4):
            c.set(x, y + k, z, "dark_oak_log[axis=y]")
    for x in range(x1, x2 + 1):                                        # the plates under the roof
        for z in (z1, z2):
            c.set(x, y + 4, z, "dark_oak_log[axis=x]")
    for z in range(z1 + 1, z2):
        for x in (x1, x2):
            c.set(x, y + 4, z, "dark_oak_log[axis=z]")
    for z in range(z1 + 1, z2):                                        # the tie beam the lamp hangs from
        c.set(573, y + 4, z, "dark_oak_log[axis=z]")
    for x in range(x1 + 1, x2):                                        # the back wall: boards to shoulder height
        for k in range(1, 3):
            c.set(x, y + k, z2, "spruce_planks")
        c.set(x, y + 3, z2, "spruce_trapdoor[facing=north,half=bottom,open=true]")
    for x in (x1, x2):                                                 # low rails at the sides
        for z in (z1 + 1, z2 - 1):
            c.set(x, y + 1, z, "spruce_fence")
    from ways import hip_roof
    hip_roof(c, x1, z1, x2, z2, y + 5, SHINGLES, overhang=1, steep=False)
    kit.note(c, "noticeboard", 573, y + 1, z2 - 1, face="north")
    kit.note(c, "bench", x2 - 1, y + 1, z1 + 1, face="west")
    kit.lamp(c, 573, y + 3, -195, "hang")
    stage(c, "forage_grove_guide", 574, y + 1, -200, "north")
    lamp_post(c, 568, y + 1, -199, wood="spruce", high=2)
    log("canopy's post: shelter %d..%d, %d..%d, floor %d" % (x1, x2, z1, z2, y))


# ----------------------------------------------------------------------------------------------- the Vale
def fits(w, g, cells, y, margin=1, log=None, what="it"):
    """True when the ground's top is y under every cell and no way (road, path, bridge) or water lies within
    `margin` cells round them: a deck or a pile is never set into a slope or onto a path."""
    bad = []
    for (x, z) in cells:
        if top_y(w, x, z, start=y + 12) != y:
            bad.append((x, z, "ground %d" % top_y(w, x, z, start=y + 12)))
            continue
        zi, xi = z - Z0, x - X0
        win = (slice(max(0, zi - margin), zi + margin + 1), slice(max(0, xi - margin), xi + margin + 1))
        if (g.h2[win] >= 0).any() or (g.water[zi, xi] > -900):
            bad.append((x, z, "way or water"))
    if bad and log:
        log("WARNING: %s does not fit: %s" % (what, bad[:4]))
    return not bad


def log_deck(c, w, g, x0, z0, axis, n, rows, wood, y, log):
    """A deck of real logs two high on sleeper slabs: n logs long along `axis`, `rows` wide, the top row one
    shorter and one narrower (a pile, not a box)."""
    cells = [(x0 + i, z0 + j) if axis == "x" else (x0 + j, z0 + i) for i in range(n) for j in range(rows)]
    if not fits(w, g, cells, y, margin=0, log=log, what="log deck at %d %d" % (x0, z0)):
        return False
    ax = "x" if axis == "x" else "z"
    for i in range(n):
        for j in range(rows):
            x, z = (x0 + i, z0 + j) if axis == "x" else (x0 + j, z0 + i)
            c.set(x, y + 1, z, "%s_log[axis=%s]" % (wood, ax))
            if j < rows - 1 and 0 < i < n - 1:
                c.set(x, y + 2, z, "%s_log[axis=%s]" % (wood, ax))
    return True


def sawyers(w, g, log):
    """The Sawyers' Clearing: the open saw shed with the log carriage on the west side of the pond path, a deck of
    birch between its open front and the pond (the logs come up out of the water there), the oak deck by the
    south shore, Pell Ardwin at the Lumber Board where the pond path comes in, and the log pond with its jetty off
    the north bank and the rafts of logs waiting in the water."""
    y = PLOTS["sawyers"]["y"]
    c = Canvas(w, 0, 0, 0)
    yard(w, g, "sawyers")
    # the shed: front open to the east, the logs come in at its north end
    import mine
    lot = _lot(642, -277, 648, -267, "east")
    h, HW, HD, zf = mine.open_shed(w, lot, y, SHED, 1541, axis="x", high=4, floor=YARD)
    for x in range(-1, HW + 1):                                        # the plinth where the plot falls away
        for z in range(-1, HD):
            wx, wy, wz = h.at(x, 0, z)
            footing(c, wx, wy, wz)
    kit.note(h, "sawframe", HW // 2, 1, 3, face="east")
    kit.note(h, "logcarriage", HW // 2 - 2, 1, 3, face="east")
    kit.note(h, "sawdust", 2, 1, 2)
    kit.note(h, "timberstack", HW - 2, 1, 2, face="east")
    kit.note(h, "canthook", 1, 1, zf - 1)
    kit.lamp(h, HW // 2, 4, zf - 1, "hang")
    # the log decks: real logs on the plot's level ground (forests.py keeps every leaf off them)
    decks = 0
    decks += log_deck(c, w, g, 651, -271, "z", 4, 2, "birch", y, log)   # between the shed's front and the pond
    decks += log_deck(c, w, g, 647, -264, "x", 5, 2, "oak", y, log)     # by the south shore
    # the Lumber Board: Pell's notice board of orders under its own little roof, his stage before it
    bx, bz = 657, -276
    for z in (bz - 2, bz + 2):
        c.set(bx, y + 1, z, "stripped_dark_oak_log[axis=y]")
        for k in range(2, 5):
            c.set(bx, y + k, z, "dark_oak_fence" if k < 4 else "dark_oak_log[axis=y]")
    for z in range(bz - 3, bz + 4):
        c.set(bx, y + 5, z, stair("dark_oak", "east"))
        c.set(bx + 1, y + 5, z, stair("dark_oak", "west"))
    for z in range(bz - 2, bz + 3):
        c.set(bx, y + 4, z, "dark_oak_log[axis=z]")
    for z in range(bz - 1, bz + 2):                                    # the boards the notices are pinned to
        for k in range(1, 4):
            c.set(bx + 1, y + k, z, "spruce_planks")
    kit.note(c, "lumberboard", bx, y + 2, bz, face="west")
    stage(c, "board_clerk", bx - 2, y + 1, bz, "west")
    # his tally desk beside him under the board's south post (round islewalk: four cells south it stood on the pond's
    # water, a block low: Robb, 2026-12-18, "ne custom prop werkbank, voll komisch im wasser platziert")
    kit.note(c, "tallydesk", bx - 1, y + 1, bz + 2, face="west")
    lamp_post(c, bx, y + 1, bz - 4, wood="dark_oak", high=2)
    # the yard's tools
    kit.note(c, "choppingblock", 650, y + 1, -266)
    kit.note(c, "woodpile", 645, y + 1, -266, face="south")
    kit.note(c, "tallypost", 646, y + 1, -263)
    kit.note(c, "barrow", 653, y + 1, -280, face="west")
    lamp_post(c, 647, y + 1, -283, high=2)
    lamp_post(c, 652, y + 1, -267, high=2)
    # the log pond: a jetty of planks on posts off the north bank, the log crane at its foot, rafts afloat
    pond = next(l for l in P.LAKES if l[0] == "sawyers_pond")
    px, pz, pr, py = pond[1], pond[2], pond[3], pond[4]
    jx, j1, j2 = 659, -273, -268                                       # two planks wide, along z into the water
    for z in range(j1 - 1, j2 + 1):
        for dx in (0, 1):
            x = jx + dx
            c.set(x, y, z, "spruce_planks" if (x + z) % 3 else "stripped_spruce_log[axis=z]")
            clear(c, x, y + 1, z, x, y + 3, z)
        if (z - j1) % 2 == 1 or z == j2:
            for dx in (-1, 2):
                for yy in range(py - 3, y + 1):
                    c.set(jx + dx, yy, z, "stripped_spruce_log[axis=y]")
    for dx in (-1, 2):                                                 # the head's posts carry a rail
        c.set(jx + dx, y + 1, j2, "spruce_fence")
    kit.note(c, "logcrane", jx + 2, y + 1, j1 - 2, face="south")
    rafts = [(654, -266, "x", 4, 2, "oak"), (661, -265, "z", 3, 2, "birch"), (655, -262, "x", 3, 1, "oak")]
    for (x0, z0, axis, n, rows, wood) in rafts:
        for i in range(n):
            for j in range(rows):
                x, z = (x0 + i, z0 + j) if axis == "x" else (x0 + j, z0 + i)
                if math.hypot(x - px, z - pz) < pr - 1.5 and w.name(x, py, z) == "water":
                    c.set(x, py, z, "stripped_%s_log[axis=%s]" % (wood, axis))
    log("sawyers' clearing: shed, %d decks, lumber board at %d %d, jetty into the pond (%d)" % (decks, bx, bz, py))


def woodwright(w, g, log):
    """Tamsin Holt's yard under the Ranger's Gate: the workshop (stone below, boards and frame above, a jetty over
    its front), an open lean-to with the lathe and the bench, timber racks; Tamsin stands where the Vale road passes
    the yard's gate."""
    y = PLOTS["woodwright"]["y"]
    c = Canvas(w, 0, 0, 0)
    yard(w, g, "woodwright", mix=CHIPS)
    lot = _lot(656, -327, 663, -319, "east")
    hc = lot.canvas(w, y)
    W, D = lot.w, lot.d
    for x in range(-1, W + 1):
        for z in range(-1, D + 1):
            wx, wy, wz = hc.at(x, 0, z)
            footing(c, wx, wy, wz)
    b = kit.Building(hc, VALE.but(roof=kit.SHINGLE), seed=1551, ground=5, storey=4)
    b.wing(0, 0, W - 1, D - 2, floors=2, stone=1, axis="x", jetty={"south": 1}, prof="tall")
    b.door(at=2)
    b.chimney(W - 3, 2, rise=3)
    b.build()
    kit.note(hc, "sign", W - 3, 4, D - 1, face="south", text="woodwright")
    kit.lamp(hc, 1, 3, D - 1, "wall", back="north")
    # the lean-to on the north side, open to the east
    import mine
    shed = _lot(656, -317, 662, -312, "east")
    s, SW, SD, sf = mine.open_shed(w, shed, y, VALE.but(roof=kit.SHINGLE), 1553, axis="x", high=4, floor=CHIPS)
    kit.note(s, "workbench", 2, 1, 2, face="east")
    kit.note(s, "grindstone", SW - 2, 1, 1, face="east")
    kit.note(s, "woodpile", 1, 1, sf - 1, face="east")
    kit.lamp(s, SW // 2, 4, sf - 1, "hang")
    # timber racks: real boards stacked on log sleepers along the yard's south edge
    for i in range(5):
        for k in (1, 2):
            c.set(666 + i, y + k, -326, "stripped_spruce_log[axis=x]" if k == 1 else "spruce_slab[type=bottom]")
    kit.note(c, "crates", 669, y + 1, -312, face="south")
    kit.note(c, "choppingblock", 667, y + 1, -321)
    stage(c, "woodwright", 671, y + 1, -317, "east")
    lamp_post(c, 672, y + 1, -323, high=2)
    log("woodwright's yard: workshop %s, lean-to, stage at 671 %d -317" % (str(lot.__dict__)[:0], y + 1))


def wayshrine(w, g, log):
    """The Wayshrine: a small stone chapel over the Heart's sapling (grown from the Old Heart's seed), its gable
    and arched mouth to the path, a slate roof, buttressed corners; the rite table before it where the path turns,
    stone lanterns at the step and a bench."""
    y = PLOTS["wayshrine"]["y"]
    c = Canvas(w, 0, 0, 0)
    yard(w, g, "wayshrine", mix=Mix([("moss_block", 2), ("coarse_dirt", 2), ("rooted_dirt", 1.2), ("gravel", 1.0)],
                                    scale=2.0, seed=1561), rough=0.5)
    x1, z1, x2, z2 = 622, -149, 627, -145                              # the shrine: its gable to the west
    zm = (z1 + z2) // 2
    for x in range(x1 - 1, x2 + 2):
        for z in range(z1 - 1, z2 + 2):
            mix_set(c, x, y, z, SHRINE)
            footing(c, x, y, z, SHRINE)
            clear(c, x, y + 1, z, x, y + 9, z)
    for x in range(x1, x2 + 1):                                        # the floor, a course above the plinth
        for z in range(z1, z2 + 1):
            c.set(x, y + 1, z, "polished_andesite" if (x + z) % 2 else "andesite")
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            if not (x in (x1, x2) or z in (z1, z2)):
                continue
            for k in range(2, 6):
                if x == x1 and z1 < z < z2 and k < 5:                  # the open mouth
                    continue
                corner = x in (x1, x2) and z in (z1, z2)
                c.set(x, y + k, z, "chiseled_stone_bricks" if corner and k == 5 else SHRINE.at(x, y + k, z))
    for z in (z1 + 1, z2 - 1):                                         # the arch over the mouth, its keystone
        c.set(x1, y + 4, z, stair("stone_brick", "north" if z < zm else "south", top=True))
    c.set(x1, y + 5, zm, "chiseled_stone_bricks")
    for (x, z, f) in ((x1, z1 - 1, "south"), (x1, z2 + 1, "north"), (x2, z1 - 1, "south"), (x2, z2 + 1, "north")):
        c.set(x, y + 2, z, SHRINE.at(x, y + 2, z))                     # the buttresses: two courses and a weathering
        c.set(x, y + 3, z, stair("stone_brick", f))
    for x in (x1 + 2, x2 - 1):                                         # slit windows in the long walls
        for z in (z1, z2):
            c.set(x, y + 3, z, "iron_bars")
    roof = RoofMat("deepslate_tile", "deepslate_brick", share=0.2, ridge="deepslate_tile", seed=1563)
    top = pitched(c, x1, z1, x2, z2, y + 6, roof, axis="x", over=1)
    for x in (x1, x2):                                                 # the gables in stone, not boards
        for z in range(z1 + 1, z2):
            for k in range(6, top - y):
                if abs(z - zm) <= top - y - 1 - k:
                    c.set(x, y + k, z, SHRINE.at(x, y + k, z))
    c.set(x1, top, zm, "chiseled_stone_bricks")                        # the finial over the mouth
    c.set(x1, top + 1, zm, "stone_brick_wall")
    c.set(x1 - 1, y + 1, zm, "stone_brick_slab[type=bottom]")          # the step
    for z in (z1 + 1, z2 - 1):
        c.set(x1 - 1, y + 1, z, stair("stone_brick", "east"))
    kit.note(c, "heartsapling", x1 + 3, y + 2, zm, face="west")
    kit.note(c, "ritetable", x1 - 3, y + 1, zm, face="east")
    for z in (z1 - 1, z2 + 1):                                         # the stone lanterns beside the step
        c.set(x1 - 2, y + 1, z, "stone_brick_wall")
        c.set(x1 - 2, y + 2, z, "chiseled_stone_bricks")
        kit.lamp(c, x1 - 2, y + 3, z, "post")
    kit.note(c, "stonebench", x1 - 4, y + 1, -142, face="north")
    log("wayshrine: shrine %d..%d, %d..%d, ridge %d, rite table at %d %d %d" % (x1, x2, z1, z2, top, x1 - 3, y + 1, zm))


# ----------------------------------------------------------------------------------------------- Frostpine
def frost_lodge(w, g, log):
    """The Frostpine Lodge, where Hollis Frost takes the ridge's spruce: a stone ground floor and a log-framed
    storey under a steep slate roof, set into the slope under the crag; a porch on posts over the door where the
    lodge path ends, a woodshed against the east gable, the spruce decked in the yard for the count."""
    y = PLOTS["frost_lodge"]["y"]
    c = Canvas(w, 0, 0, 0)
    yard(w, g, "frost_lodge", mix=SNOWYARD, rough=0.6)
    lot = _lot(779, -321, 791, -313, "north")
    hc = lot.canvas(w, y)
    W, D = lot.w, lot.d
    for x in range(0, W):
        for z in range(0, D):
            wx, wy, wz = hc.at(x, 0, z)
            footing(c, wx, wy, wz, FROSTSTONE)
            clear(c, wx, wy + 1, wz, wx, wy + 14, wz)
    b = kit.Building(hc, LODGE, seed=1571, ground=5, storey=4, front="south")
    b.wing(1, 2, W - 2, D - 1, floors=2, stone=1, axis="x", prof="tall")
    b.door(at=5)
    b.dormer(face="south", at=2, width=3, height=3)
    b.dormer(face="south", at=8, width=3, height=3)
    b.chimney(W - 3, 4, rise=4, wide=1)
    b.build()
    # the porch: a lean-to of slate on three posts over the door, its floor of planks
    for x in range(782, 789):
        for k, z in enumerate((-322, -323, -324)):
            c.set(x, y, z, "spruce_planks" if (x + k) % 4 else "stripped_spruce_log[axis=x]")
            c.set(x, y + 5 if k < 2 else y + 4, z, slab("deepslate_tile", top=(k % 2 == 0)))
    for x in (782, 785, 788):
        for k in range(1, 4):
            c.set(x, y + k, -324, "spruce_log[axis=y]")
    for x in range(782, 789):
        if x not in (782, 785, 788):
            c.set(x, y + 3, -324, "spruce_log[axis=x]")
    for x in (782, 788):
        c.set(x, y + 1, -323, "spruce_fence")
    kit.lamp(c, 785, y + 4, -323, "hang")
    kit.note(c, "bench", 783, y + 1, -322, face="north")
    stage(c, "canopy_clerk", 785, y + 1, -326, "north")
    # the woodshed on the east gable: a lean-to of boards, open to the yard, the split wood stacked inside
    for z in range(-320, -315):
        for x in (791, 792):
            c.set(x, y, z, "spruce_planks")
        c.set(793, y, z, "spruce_planks")
        for k in range(1, 4):
            c.set(793, y + k, z, "spruce_planks" if z not in (-320, -316) else "spruce_log[axis=y]")
        c.set(791, y + 4, z, slab("spruce", top=True))
        c.set(792, y + 4, z, slab("spruce", top=False))
        c.set(793, y + 4, z, slab("spruce", top=False))
    for k in range(1, 4):
        c.set(791, y + k, -320, "spruce_log[axis=y]")
    kit.note(c, "woodpile", 792, y + 1, -318, face="west")
    # the yard: the spruce decked for the count, the sledge they came on, the lamp at the path's end
    log_deck(c, w, g, 777, -327, "z", 4, 2, "spruce", y, log)
    kit.note(c, "logsledge", 781, y + 1, -328, face="north")
    kit.note(c, "tallydesk", 789, y + 1, -326, face="north")
    lamp_post(c, 783, y + 1, -329, high=2)
    log("frostpine lodge: lodge %d..%d, %d..%d, porch, stage at 785 %d -326" % (lot.x1, lot.x2, lot.z1, lot.z2, y + 1))


def frost_horn(w, g, log):
    """The look-out at the tip of the Frost Horn: a deck of spruce on log stilts under a little hipped roof, rails
    round it, steps up from the path; the signal horn on its post at the rail, a spyglass on a stand, a bench."""
    y = PLOTS["frost_horn"]["y"]
    c = Canvas(w, 0, 0, 0)
    yard(w, g, "frost_horn", mix=SNOWYARD, rough=0.7)
    x1, z1, x2, z2 = 808, -398, 812, -394                              # the deck, two above the ground
    dy = y + 2
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            clear(c, x, y + 1, z, x, y + 8, z)
            c.set(x, dy, z, "spruce_planks" if (x + z) % 3 else "stripped_spruce_log[axis=x]")
    for (x, z) in ((x1, z1), (x1, z2), (x2, z1), (x2, z2)):          # the stilts run up to the plates
        footing(c, x, y + 1, z, FROSTSTONE)
        for yy in range(y + 1, dy + 4):
            c.set(x, yy, z, "spruce_log[axis=y]")
    for x in range(x1, x2 + 1):                                        # the rails, open where the steps come up
        for z in range(z1, z2 + 1):
            edge = x in (x1, x2) or z in (z1, z2)
            corner = x in (x1, x2) and z in (z1, z2)
            if edge and not corner and not (z == z2 and x1 < x < x2):
                c.set(x, dy + 1, z, "spruce_fence")
    for x in range(x1 + 1, x2):                                        # the steps up from the path
        c.set(x, y + 1, z2 + 1, stair("spruce", "north"))
        footing(c, x, y + 1, z2 + 1, FROSTSTONE)
    for x in range(x1, x2 + 1):                                        # the plates and the roof
        for z in (z1, z2):
            c.set(x, dy + 4, z, "spruce_log[axis=x]")
    for z in range(z1 + 1, z2):
        for x in (x1, x2):
            c.set(x, dy + 4, z, "spruce_log[axis=z]")
    for x in range(x1 + 1, x2):                                        # the tie beam the lamp hangs from
        c.set(x, dy + 4, (z1 + z2) // 2, "spruce_log[axis=x]")
    from ways import hip_roof
    hip_roof(c, x1, z1, x2, z2, dy + 5, RoofMat("deepslate_tile", "deepslate_brick", share=0.15,
                                                 ridge="deepslate_tile", seed=1581), overhang=1, steep=False)
    kit.lamp(c, (x1 + x2) // 2, dy + 3, (z1 + z2) // 2, "hang")
    kit.note(c, "signalhorn", (x1 + x2) // 2, dy + 1, z1 + 1, face="north")
    kit.note(c, "spyglass", x2 - 1, dy + 1, z1 + 1, face="north")
    kit.note(c, "bench", x1 + 1, dy + 1, z2 - 1, face="north")
    kit.note(c, "signpost", x1 - 1, y + 1, z2 + 2, text="frost_lodge|rangers_gate")
    lamp_post(c, x2 + 1, y + 1, z2 + 2, high=2)
    log("frost horn look-out: deck %d..%d, %d..%d at %d" % (x1, x2, z1, z2, dy))


# ----------------------------------------------------------------------------------------------- the Crown
def bamboo_camp(w, g, log):
    """The bamboo cutters' camp on the shelf under the inner cliff: a hut of bamboo on stilts with a steep roof of
    weathered jungle boards (bamboo yellow only in the cane: posts, rails, the dado), a deck before its door where the camp path ends, drying racks and the cut cane bundled by the
    hut; a fire pit (a prop with its light, no vanilla fire) and a bench."""
    y = PLOTS["bamboo_camp"]["y"]
    c = Canvas(w, 0, 0, 0)
    yard(w, g, "bamboo_camp", mix=Mix([("coarse_dirt", 3), ("rooted_dirt", 2), ("moss_block", 1.4), ("podzol", 1.2)],
                                      scale=2.0, seed=1591), rough=0.6)
    x1, z1, x2, z2 = 866, -214, 871, -209                              # the hut, its floor two above the ground
    fy = y + 2
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            clear(c, x, y + 1, z, x, y + 12, z)
            c.set(x, fy, z, "jungle_planks" if (x + z) % 4 else "bamboo_mosaic")
    posts = [(x, z) for x in (x1, x2) for z in (z1, z2)] + [(x1, -212), (x2, -212)]
    for (x, z) in posts:
        footing(c, x, y + 1, z, kit.ROUGH)
        for yy in range(y + 1, fy + 4):
            c.set(x, yy, z, "bamboo_block[axis=y]")
    for x in range(x1, x2 + 1):                                        # the walls: a dado of planks, open above
        for z in range(z1, z2 + 1):
            if (x, z) in posts or not (x in (x1, x2) or z in (z1, z2)):
                continue
            door = x == x2 and z in (-212, -211)
            if not door:
                c.set(x, fy + 1, z, "bamboo_planks")
                c.set(x, fy + 2, z, "bamboo_fence")
            c.set(x, fy + 3, z, "stripped_bamboo_block[axis=%s]" % ("x" if z in (z1, z2) else "z"))
    for z in range(z1 + 1, z2):                                        # the tie beam the lamp hangs from
        c.set((x1 + x2) // 2, fy + 4, z, "stripped_bamboo_block[axis=z]")
    roof = RoofMat("jungle", "spruce", share=0.3, ridge="dark_oak", seed=1593)
    from build import gable_roof
    top = gable_roof(c, x1, z1, x2, z2, fy + 4, roof, ridge_axis="x", overhang=1, steep=True,
                     gable_fill=lambda x, yy, z: "stripped_jungle_log[axis=y]" if z % 2 else "jungle_planks")
    for x in range(x2 + 1, x2 + 4):                                    # the deck before the door, steps down
        for z in range(-213, -209):
            c.set(x, fy, z, "jungle_planks")
            clear(c, x, fy + 1, z, x, fy + 4, z)
        footing(c, x, fy, -213, kit.ROUGH)
        footing(c, x, fy, -210, kit.ROUGH)
    for (x, z) in ((x2 + 3, -213), (x2 + 3, -210)):
        c.set(x, fy, z, "bamboo_block[axis=y]")
        c.set(x, fy + 1, z, "bamboo_fence")
    for x in range(x2 + 1, x2 + 3):
        c.set(x, fy + 1, -213, "bamboo_fence")
        c.set(x, fy + 1, -210, "bamboo_fence")
    for z in (-212, -211):
        c.set(x2 + 4, y + 1, z, stair("bamboo", "west"))
    kit.lamp(c, x2 + 1, fy + 2, -213, "post")
    kit.note(c, "baskets", x2 + 2, fy + 1, -212, face="east")
    kit.lamp(c, (x1 + x2) // 2, fy + 3, -212, "hang")
    # drying racks south of the hut, the cane bundled north of it
    for x in range(866, 872):
        for k in (1, 2):
            if x in (866, 871):
                c.set(x, y + k, -206, "bamboo_fence")
        c.set(x, y + 3, -206, "stripped_bamboo_block[axis=x]")
    kit.note(c, "dryingrack", 868, y + 1, -206, face="north")
    for x in range(866, 871):
        for k, z in enumerate((-217, -216)):
            c.set(x, y + 1, z, "bamboo_block[axis=x]")
            if k == 0 and 866 < x < 870:
                c.set(x, y + 2, z, "bamboo_block[axis=x]")
    kit.note(c, "firepit", 875, y + 1, -206)
    kit.note(c, "bench", 877, y + 1, -206, face="west")
    lamp_post(c, 879, y + 1, -210, wood="bamboo", high=2)
    log("bamboo camp: hut %d..%d, %d..%d, floor %d, ridge %d" % (x1, x2, z1, z2, fy, top))


# ----------------------------------------------------------------------------------------------- Sunscar
SUNMIX = Mix([("smooth_sandstone", 4), ("cut_sandstone", 1.4), ("sandstone", 1.0)], scale=1.8, seed=1601)


def resin_camp(w, g, log):
    """The resin tappers' camp on the Sun Prow: an A-frame tent of sandstone, a shade of acacia over the tapping
    bench and the resin pots, acacia decked by the tent; the path runs on through the Sun Prow's arch to the tip."""
    y = PLOTS["resin_camp"]["y"]
    c = Canvas(w, 0, 0, 0)
    yard(w, g, "resin_camp", mix=Mix([("coarse_dirt", 3), ("red_sand", 1.0), ("packed_mud", 1.2), ("terracotta", 0.9)],
                                     scale=2.4, seed=1603), rough=0.6)
    # the tent west of the path: a ridge pole on two posts, the cloth in sandstone stairs down to the ground
    tx1, tx2, tz = 776, 779, -26
    for x in range(tx1 - 1, tx2 + 2):
        for z in range(tz - 3, tz + 4):
            clear(c, x, y + 1, z, x, y + 6, z)
    for x in range(tx1, tx2 + 1):
        for k in range(0, 3):
            for sgn, face in ((-1, "south"), (1, "north")):
                z = tz + sgn * (3 - k)
                c.set(x, y + 1 + k, z, stair("smooth_sandstone", face))
        c.set(x, y + 4, tz, "smooth_sandstone_slab[type=bottom]")
    for x in (tx1 - 1, tx2 + 1):                                        # the poles at the ends
        for k in range(1, 5):
            c.set(x, y + k, tz, "stripped_acacia_log[axis=y]")
    for z in range(tz - 2, tz + 3):                                    # its back closed, its front open to the east
        for k in range(1, 4 - abs(z - tz)):
            c.set(tx1, y + k, z, "smooth_sandstone")
    kit.note(c, "bedroll", tx2 - 1, y + 1, tz, face="east")
    # the shade east of the path: four acacia posts, a roof of slabs, the tapping bench under it
    sx1, sz1, sx2, sz2 = 786, -30, 790, -26
    for x in range(sx1, sx2 + 1):
        for z in range(sz1, sz2 + 1):
            clear(c, x, y + 1, z, x, y + 5, z)
            c.set(x, y + 4, z, "acacia_slab[type=top]" if (x + z) % 2 else "cut_red_sandstone_slab[type=top]")
    for (x, z) in ((sx1, sz1), (sx1, sz2), (sx2, sz1), (sx2, sz2)):
        for k in range(1, 4):
            c.set(x, y + k, z, "acacia_log[axis=y]")
        c.set(x, y + 4, z, "stripped_acacia_log[axis=y]")
    kit.note(c, "tappingbench", sx1 + 2, y + 1, sz1 + 1, face="west")
    kit.note(c, "resinpots", sx2 - 1, y + 1, sz2 - 1, face="west")
    kit.lamp(c, sx1 + 2, y + 3, sz1 + 3, "hang")
    log_deck(c, w, g, 778, -21, "x", 5, 2, "acacia", y, log)
    kit.note(c, "crates", 780, y + 1, -31, face="east")
    lamp_post(c, 788, y + 1, -34, wood="acacia", high=2)
    kit.note(c, "signpost", 780, y + 1, -36, text="sun_prow|sunscar_road")
    sun_arch(w, g, log)
    log("resin camp: tent %d..%d, shade %d..%d, %d..%d" % (tx1, tx2, sx1, sx2, sz1, sz2))


def sun_arch(w, g, log):
    """The Sun Prow's arch: a span of banded rock over the path a stride before the tip, its legs in the ground
    (the mesa's strata run through it), worn and uneven like the buttes."""
    import fill
    y0 = PLOTS["resin_camp"]["y"]
    cx, cz = 785.0, -16.0
    rocks = fill.ROCKS["sun"][0]
    names = [b for b, _ in rocks]
    weights = np.array([wt for _, wt in rocks])
    cum = np.cumsum(weights) / weights.sum()
    c = Canvas(w, 0, 0, 0)
    n = 0
    for x in range(int(cx) - 8, int(cx) + 9):
        for z in range(int(cz) - 4, int(cz) + 4):
            for yy in range(y0 - 3, y0 + 14):
                dx = x + 0.5 - cx
                dy = yy - y0 + 0.5
                wob = (hash01(x // 2, yy // 2, z, 1611) - 0.5) * 0.9
                lean = 0.10 * dx
                out = (dx / (7.0 + wob)) ** 2 + ((dy + lean) / (12.0 + wob)) ** 2 < 1.0
                inn = (dx / (3.4 + wob * 0.4)) ** 2 + (dy / (8.2 + wob * 0.4)) ** 2 < 1.0
                if not out or inn:
                    continue
                thick = 1.6 + 1.6 * max(0.0, 1.0 - dy / 6.0) + (hash01(x, 3, z, 1613) - 0.5) * 0.6
                if abs(z + 0.5 - cz) > thick:
                    continue
                if yy <= y0 and not w.is_air(x, yy, z) and w.name(x, yy, z) not in SOFT:
                    continue
                band = hash01(0, yy // 2, 0, 1617) * 0.85 + hash01(x // 3, yy, z // 3, 1619) * 0.15
                c.set(x, yy, z, names[int(np.searchsorted(cum, band))])
                n += 1
    log("sun prow arch: %d blocks over the path at z %d" % (n, cz))


# ----------------------------------------------------------------------------------------------- Gloamwood
LEDGER = kit.STYLES["guild"].but(roof=kit.SLATE)
DEEP = Mix([("cobbled_deepslate", 4), ("tuff", 2.2), ("deepslate_bricks", 1.0), ("mossy_cobblestone", 0.8)],
           scale=2.0, seed=1623)


def ledger_house(w, g, log):
    """Juniper Quell's Ledger House: a tall archive of tuff and dark frame under slate, three storeys over the
    path's end, the slope cut behind it; Juniper stands at the door with the forest's ledger, the trail climbs on
    past the house to the Root Door in the summit's cliff."""
    y = PLOTS["ledger"]["y"]
    c = Canvas(w, 0, 0, 0)
    yard(w, g, "ledger", mix=Mix([("moss_block", 2), ("podzol", 2), ("coarse_dirt", 1.5), ("tuff", 0.6)],
                                 scale=2.2, seed=1625), rough=0.5)
    lot = _lot(701, -201, 709, -194, "south")
    hc = lot.canvas(w, y)
    W, D = lot.w, lot.d
    for x in range(0, W):
        for z in range(0, D):
            wx, wy, wz = hc.at(x, 0, z)
            footing(c, wx, wy, wz, DEEP)
            clear(c, wx, wy + 1, wz, wx, wy + 18, wz)
    b = kit.Building(hc, LEDGER, seed=1627, ground=5, storey=4)
    b.wing(0, 0, W - 1, D - 2, floors=3, stone=1, axis="x", jetty={"south": 1}, prof="tall")
    b.door(at=4)
    b.chimney(1, 2, rise=3)
    b.build()
    kit.note(hc, "sign", 2, 4, D - 1, face="south", text="ledger")
    stage(c, "archivist", 705, y + 1, -193, "south")
    kit.note(c, "writingdesk", 710, y + 1, -193, face="west")
    kit.note(c, "bookstack", 710, y + 1, -195, face="west")
    kit.note(c, "bench", 700, y + 1, -192, face="south")
    lamp_post(c, 711, y + 1, -191, wood="dark_oak", high=2)
    lamp_post(c, 699, y + 1, -193, wood="dark_oak", high=2)
    root_door(w, g, log)
    log("ledger house: %d..%d, %d..%d, stage at 705 %d -192" % (lot.x1, lot.x2, lot.z1, lot.z2, y + 1))


def root_door(w, g, log):
    """The Root Door of the sealed Heartroot Hollow (the endgame reserve): a door of dark planks deep in a niche at
    the foot of the summit's cliff, the Old Heart's roots grown round it as its frame; a trail of stone steps
    climbs to it from the Ledger House. Nothing opens it (the hollow is not built)."""
    c = Canvas(w, 0, 0, 0)
    dz = -196                                                           # the door's middle; it looks west
    face = 725
    y = top_y(w, face - 1, dz)
    # the niche: two deep, three wide, five high with a rounded head
    for z in range(dz - 1, dz + 2):
        for x in range(face, face + 2):
            for k in range(1, 6):
                if k == 5 and z != dz:
                    continue
                c.set(x, y + k, z, "air")
            mix_set(c, x, y, z, DEEP)
    for z in range(dz - 1, dz + 2):                                    # the door itself, its seal a prop
        for k in range(1, 6):
            c.set(face + 2, y + k, z, "dark_oak_planks" if (k + z) % 3 else "stripped_dark_oak_log[axis=y]")
    kit.note(c, "rootseal", face + 1, y + 2, dz, face="west")
    # the roots round the niche: dark wood, thick at the foot, thinning over the head, a few strays down the rock
    for k in range(0, 7):
        for z in (dz - 2, dz + 2):
            c.set(face, y + k, z, "dark_oak_wood" if k < 5 else "stripped_dark_oak_wood")
        if k < 3:
            c.set(face - 1, y + k + 1 if k else y + 1, dz - 3 if k % 2 else dz + 3, "dark_oak_wood")
    for z in range(dz - 2, dz + 3):
        c.set(face, y + 6, z, "dark_oak_wood")
        if abs(z - dz) <= 1:
            c.set(face - 1, y + 6, z, "dark_oak_log[axis=z]")
    for (x, yy, z) in ((face - 1, y + 1, dz - 2), (face - 1, y + 1, dz + 2), (face - 2, y + 1, dz - 3),
                       (face, y + 7, dz - 1), (face, y + 7, dz + 1), (face, y + 8, dz)):
        c.set(x, yy, z, "dark_oak_wood")
    for z in (dz - 3, dz + 3):
        lamp_post(c, face - 3, y + 1, z, wood="dark_oak", high=2)
    w.marks["root_door"] = dict(x=face - 1 + 0.5, y=y + 1, z=dz + 0.5, facing="west")
    # the trail up from the Ledger House: stone steps on the slope, two wide
    pts = [(712, -192), (716, -193), (720, -195), (face - 2, dz)]
    trail = []
    for (ax, az), (bx, bz) in zip(pts, pts[1:]):
        n = int(max(abs(bx - ax), abs(bz - az)))
        for i in range(n):
            t = i / float(n)
            trail.append((int(round(ax + (bx - ax) * t)), int(round(az + (bz - az) * t))))
    trail.append((face - 2, dz))
    done = set()
    for i, (x, z) in enumerate(trail):
        for (sx, sz) in ((0, 0), (0, 1)):
            cx, cz = x + sx, z + sz
            if (cx, cz) in done:
                continue
            done.add((cx, cz))
            ty = top_y(w, cx, cz)
            nx, nz = trail[min(i + 1, len(trail) - 1)]
            ny = top_y(w, nx + sx, nz + sz)
            for k in range(1, 4):
                if not w.is_air(cx, ty + k, cz) and w.name(cx, ty + k, cz) in SOFT:
                    c.set(cx, ty + k, cz, "air")
            if ny > ty:
                c.set(cx, ty + 1, cz, stair("cobbled_deepslate", "east"))
                c.set(cx, ty, cz, DEEP.at(cx, ty, cz))
            else:
                c.set(cx, ty, cz, DEEP.at(cx, ty, cz))
    log("root door: niche at %d %d %d, trail of %d steps" % (face, y + 1, dz, len(done)))


# ----------------------------------------------------------------------------------------------- Brinefall
def stilt_house(w, g, log):
    """The stilt house at the end of the Brinefall boardwalk: mangrove planks on a frame of stripped mangrove,
    standing on stilts in the lower pool, a deck round two sides, a steep red roof; nets and baskets on the deck."""
    c = Canvas(w, 0, 0, 0)
    fy = 150                                                            # the boardwalk's deck
    x1, z1, x2, z2 = 732, -294, 739, -289                              # the house
    for x in range(x1 - 1, x2 + 2):
        for z in range(z1 - 1, z2 + 4):
            clear(c, x, fy + 1, z, x, fy + 12, z)
    for x in range(x1 - 1, x2 + 2):                                    # the deck: the house and round its front
        for z in range(z1, z2 + 4):
            if z > z2 and x < x1 + 2:
                continue
            c.set(x, fy, z, "mangrove_planks" if (x + 2 * z) % 5 else "stripped_mangrove_log[axis=x]")
    stilts = [(x, z) for x in (x1 - 1, x1 + 3, x2 + 1) for z in (z1, z2, z2 + 3)]
    for (x, z) in stilts:
        if z > z2 and x < x1 + 2:
            continue
        c.set(x, fy, z, "stripped_mangrove_log[axis=y]")
        footing(c, x, fy, z, Mix([("stripped_mangrove_log[axis=y]", 1)]), down=14)
    for x in range(x1, x2 + 1):                                        # the walls: frame and planks
        for z in range(z1, z2 + 1):
            if not (x in (x1, x2) or z in (z1, z2)):
                continue
            corner = x in (x1, x2) and z in (z1, z2)
            door = z == z2 and x in (x2 - 2,)
            win = (z in (z1, z2) and x in (x1 + 2, x2 - 3)) or (x in (x1, x2) and z == z1 + 2)
            for k in range(1, 5):
                if door and k < 3:
                    c.set(x, fy + k, z, "air")
                    continue
                if corner or k == 4:
                    c.set(x, fy + k, z, "stripped_mangrove_log[axis=y]" if corner else
                          "stripped_mangrove_log[axis=%s]" % ("x" if z in (z1, z2) else "z"))
                elif win and k == 2:
                    c.set(x, fy + k, z, "glass_pane" if False else "mangrove_trapdoor[facing=%s,half=top,open=true]"
                          % ("south" if z == z2 else "north" if z == z1 else "east" if x == x2 else "west"))
                else:
                    c.set(x, fy + k, z, "mangrove_planks")
    from build import gable_roof
    roof = RoofMat("mangrove", "dark_oak", share=0.15, ridge="dark_oak", seed=1631)
    top = gable_roof(c, x1, z1, x2, z2, fy + 5, roof, ridge_axis="x", overhang=1, steep=True,
                     gable_fill=lambda x, yy, z: "mangrove_planks")
    for x in range(x1 + 2, x2 - 2):                                    # the deck's rail (the boardwalk comes
        c.set(x, fy + 1, z2 + 3, "mangrove_fence")                     # in at its north-east corner)
    for z in range(z2 + 1, z2 + 3):
        c.set(x1 + 2, fy + 1, z, "mangrove_fence")
    kit.lamp(c, x2 - 1, fy + 2, z2 + 1, "wall", back="north")
    kit.note(c, "nets", x2, fy + 1, z2 + 2, face="south")
    kit.note(c, "baskets", x1 + 3, fy + 1, z2 + 1, face="south")
    kit.note(c, "sign", x2 - 4, fy + 3, z2 + 1, face="north", text="stilthouse")
    log("stilt house: %d..%d, %d..%d on stilts, deck %d, ridge %d" % (x1, x2, z1, z2, fy, top))


# ----------------------------------------------------------------------------------------------- Blossom
PETALSTONE = Mix([("calcite", 3), ("polished_diorite", 2), ("smooth_quartz", 0.8)], scale=1.6, seed=1641)


def petal_shrine(w, g, log):
    """The Petal Shrine where the second path ends on the Blossom Shelf: an open pavilion of cherry on a pale
    stone platform, a flared roof of cherry, the bell and the offering bowl inside, stone lanterns at the steps."""
    y = PLOTS["petal_shrine"]["y"]
    c = Canvas(w, 0, 0, 0)
    yard(w, g, "petal_shrine", mix=Mix([("moss_block", 2), ("grass_block", 3), ("rooted_dirt", 0.8)], scale=2.0,
                                       seed=1643), rough=0.7)
    x1, z1, x2, z2 = 799, -236, 803, -230                              # the platform under the pavilion
    for x in range(x1 - 1, x2 + 2):
        for z in range(z1 - 1, z2 + 2):
            clear(c, x, y + 1, z, x, y + 10, z)
            mix_set(c, x, y + 1, z, PETALSTONE)
            footing(c, x, y + 1, z, PETALSTONE)
    for z in range(z1, z2 + 1):                                        # the steps on the path's side
        c.set(x2 + 2, y + 1, z, stair("polished_diorite", "west"))
    for (x, z) in ((x1, z1), (x1, z2), (x2, z1), (x2, z2)):
        for k in range(2, 6):
            c.set(x, y + k, z, "cherry_log[axis=y]")
        c.set(x, y + 2, z, "stripped_cherry_log[axis=y]")
    for x in range(x1, x2 + 1):
        for z in (z1, z2):
            c.set(x, y + 6, z, "stripped_cherry_log[axis=x]")
    for z in range(z1 + 1, z2):
        for x in (x1, x2):
            c.set(x, y + 6, z, "stripped_cherry_log[axis=z]")
        c.set((x1 + x2) // 2, y + 6, z, "stripped_cherry_log[axis=z]")
    for x in range(x1 + 1, x2):                                        # brackets under the plates, both long sides
        for z, f in ((z1, "south"), (z2, "north")):
            if x in (x1 + 1, x2 - 1):
                c.set(x, y + 5, z, stair("cherry", f, top=True))
    from ways import hip_roof
    hip_roof(c, x1, z1, x2, z2, y + 7, RoofMat("cherry", "dark_oak", share=0.12, ridge="dark_oak", seed=1645),
             overhang=1, steep=False)
    for x in range(x1 - 1, x2 + 2):                                    # the flare: slabs at the eaves' corners
        for z in (z1 - 2, z2 + 2):
            if x in (x1 - 1, x2 + 1):
                c.set(x, y + 6, z, "cherry_slab[type=top]")
    kit.note(c, "shrinebell", (x1 + x2) // 2, y + 5, (z1 + z2) // 2)
    kit.note(c, "offeringbowl", (x1 + x2) // 2 - 1, y + 2, (z1 + z2) // 2, face="east")
    for z in (z1 - 1, z2 + 1):
        c.set(x2 + 2, y + 1, z, "polished_diorite")
        c.set(x2 + 2, y + 2, z, "diorite_wall")
        kit.lamp(c, x2 + 2, y + 3, z, "post")
    kit.note(c, "stonebench", x1 - 3, y + 1, z1 + 1, face="east")
    log("petal shrine: %d..%d, %d..%d, floor %d" % (x1, x2, z1, z2, y + 1))


# ----------------------------------------------------------------------------------------------- the summit
def wren_bower(w, g, log):
    """Old Hazel's bower on the summit, at the foot of the Old Heart's crown: a lean-to of dark wood against two
    boulders under a roof of moss, a cot and a stand for the warden's staff under it, her seat by the door, her bed
    of herbs before it and her split wood stacked against the east boulder; she stands where the summit road ends,
    looking down it."""
    y = PLOTS["wren_bower"]["y"]
    c = Canvas(w, 0, 0, 0)
    yard(w, g, "wren_bower", mix=Mix([("moss_block", 4), ("grass_block", 3), ("rooted_dirt", 0.6), ("podzol", 0.5)],
                                     scale=4.0, seed=1651), rough=0.6)
    x1, z1, x2, z2 = 764, -190, 770, -187                              # the lean-to, open to the south
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            clear(c, x, y + 1, z, x, y + 7, z)
            c.set(x, y, z, "spruce_planks" if (x + z) % 3 else "stripped_dark_oak_log[axis=x]")
    for x in range(x1, x2 + 1):
        for k in range(1, 5):
            c.set(x, y + k, z1, "stripped_dark_oak_log[axis=y]" if x in (x1, x2) else
                  ("dark_oak_planks" if k < 4 else "stripped_dark_oak_log[axis=x]"))
        c.set(x, y + 5, z1, slab("dark_oak", top=False))
    for x in (x1, x2):
        for k in range(1, 4):
            c.set(x, y + k, z2, "dark_oak_log[axis=y]")
        for z in range(z1 + 1, z2):
            c.set(x, y + 1, z, "dark_oak_fence")
    for x in range(x1, x2 + 1):                                        # the roof falls to the open side
        c.set(x, y + 4, z1 + 1, stair("dark_oak", "south"))
        c.set(x, y + 4, z2 - 1, slab("dark_oak", top=True))
        c.set(x, y + 4, z2, stair("dark_oak", "south", top=False))
    for (bx, bz, r) in ((x1 - 2, z1 + 1, 2.2), (x2 + 2, z1, 1.8)):    # the boulders it leans between
        for dx in range(-3, 4):
            for dzz in range(-3, 4):
                for k in range(0, 4):
                    if math.hypot(dx, dzz) + k * 0.7 < r + hash01(bx + dx, k, bz + dzz, 1653) * 0.6:
                        c.set(bx + dx, y + 1 + k, bz + dzz, "mossy_cobblestone" if k % 2 else "andesite")
    for x in range(x1, x2 + 1):                                        # the roof grows moss: a sod ridge, a mat
        c.set(x, y + 5, z1, "moss_block")                              # (no carpet on a bottom slab: it would float)
        c.set(x, y + 5, z2 - 1, "moss_carpet")                         # on the top slab: flush
    herbs = ("lily_of_the_valley", "azure_bluet", "cornflower", "oxeye_daisy", "allium")
    for x in range(x1, x1 + 4):                                        # her herbs, two rows before the door
        for k, z in enumerate((z2 + 2, z2 + 3)):
            c.set(x, y, z, "rooted_dirt")
            clear(c, x, y + 1, z, x, y + 3, z)
            c.set(x, y + 1, z, herbs[(x * 3 + k * 2) % len(herbs)])
    for x in range(x2 + 2, x2 + 5):                                    # split wood against the east boulder
        c.set(x, y + 1, z2, "stripped_spruce_log[axis=x]")
        if x < x2 + 4:
            c.set(x, y + 2, z2, "spruce_log[axis=x]")
    kit.note(c, "cot", x1 + 1, y + 1, z1 + 1, face="east")
    kit.note(c, "staffstand", x2 - 1, y + 1, z1 + 1, face="south")
    kit.lamp(c, (x1 + x2) // 2, y + 3, z1 + 2, "hang")
    kit.note(c, "bench", x2 + 1, y + 1, z2 + 2, face="south")
    stage(c, "heart_keeper", 774, y + 1, -183, "east")
    lamp_post(c, 776, y + 1, -187, wood="dark_oak", high=2)
    log("wren's bower: %d..%d, %d..%d, stage at 774 %d -183" % (x1, x2, z1, z2, y + 1))


def vent(w, g, key, log, rock=SHRINE, wood="spruce", r=3.2, lamps="ew"):
    """An updraft's vent: a ring of stone round a grate of bars over the draft, two lamp posts, the draft's name
    on a little sign. The draft itself is the game's (Java)."""
    spec = next(u for u in P.UPDRAFTS if u["id"] == key)
    bx, bz = int(math.floor(spec["base"][0])), int(math.floor(spec["base"][1]))
    y = top_y(w, bx, bz, start=200)
    c = Canvas(w, 0, 0, 0)
    for dx in range(-3, 4):
        for dz in range(-3, 4):
            d = math.hypot(dx, dz)
            if d > r:
                continue
            x, z = bx + dx, bz + dz
            clear(c, x, y + 1, z, x, y + 4, z)
            if d > r - 1.0:
                mix_set(c, x, y + 1, z, rock)
                footing(c, x, y + 1, z, rock)
                c.set(x, y + 2, z, "stone_brick_slab[type=bottom]" if (dx + dz) % 2 else "mossy_stone_brick_slab[type=bottom]")
            elif d > r - 2.0:
                mix_set(c, x, y, z, rock)
                c.set(x, y + 1, z, "iron_bars")
            else:
                c.set(x, y, z, "air")
                c.set(x, y - 1, z, "air")
                mix_set(c, x, y - 2, z, rock)
                c.set(x, y + 1, z, "iron_bars")
    k = int(math.ceil(r)) + 1
    ex, ez = (0, 1) if lamps == "ns" else (1, 0)                       # the lamps across the way in
    for sgn in (-1, 1):
        lx, lz = bx + sgn * k * ex, bz + sgn * k * ez
        if g.h2[lz - Z0, lx - X0] >= 0:
            continue
        lamp_post(c, lx, top_y(w, lx, lz) + 1, lz, wood=wood, high=2)
    # the name on its post on dry ground off the way: the side away from the lamps first, then the others
    sides = [(bx - k, bz), (bx + k, bz), (bx, bz - k), (bx, bz + k)] if lamps == "ns" else \
        [(bx, bz - k), (bx, bz + k), (bx - k, bz), (bx + k, bz)]
    for (sx, sz) in sides:
        if g.h2[sz - Z0, sx - X0] < 0 and w.name(sx, top_y(w, sx, sz), sz) != "water":
            break
    else:
        sx, sz = sides[0]
    kit.note(c, "ventsign", sx, top_y(w, sx, sz) + 1, sz, face="east" if sx != bx else "south",
             text=spec["name"])
    w.marks.setdefault("vents", []).append(dict(id=key, name=spec["name"], x=bx + 0.5, y=y + 2, z=bz + 0.5))
    log("vent %s at %d %d %d" % (key, bx, y + 1, bz))


def gloam_chimney(w, g, log):
    """The Gloam Chimney's vent in the cleft, and the way onto it: the Gloam path crosses the Chimney Footbridge,
    whose east end hangs over the spill's pool; the south rail opens over a step down (a slab on a filled corner of
    the pool) onto the vent's shelf, so the path does not end in the air over water."""
    vent(w, g, "gloam_chimney", log, rock=DEEP, wood="dark_oak", r=2.2)
    br = next(b for b in P.BRIDGES if b["name"] == "Chimney Footbridge")
    c = Canvas(w, 0, 0, 0)
    deck = 96                                     # the footbridge's deck (ways.py: the path's level over the brook)
    for x in (661, 662):
        c.set(x, deck + 1, -205, "air")                                # the rail opens
        for yy in range(deck - 4, deck):                               # a corner of the pool filled
            if base_name(w.get(x, yy, -204)) in ("water", "air"):
                mix_set(c, x, yy, -204, DEEP)
        c.set(x, deck, -204, "mossy_cobblestone_slab[type=bottom]")    # the step down, half a block each way
        if base_name(w.get(x, deck - 1, -203)) in ("air", "water"):
            mix_set(c, x, deck - 1, -203, DEEP)
    log("gloam chimney: the %s's south rail opens onto the vent's shelf (x 661..662, z -204)" % br["name"])


# ----------------------------------------------------------------------------------------------- the driver
BUILDERS = [("canopy_post", canopy_post), ("sawyers", sawyers), ("woodwright", woodwright),
            ("wayshrine", wayshrine), ("sunscar_draft", lambda w, g, log: vent(w, g, "sunscar_draft", log)),
            ("frost_lodge", frost_lodge), ("frost_horn", frost_horn), ("bamboo_camp", bamboo_camp),
            ("resin_camp", resin_camp), ("ledger", ledger_house),
            ("gloam_chimney", gloam_chimney),
            ("heart_draft", lambda w, g, log: vent(w, g, "heart_draft", log, rock=DEEP, wood="dark_oak", lamps="ns")),
            ("stilt_house", stilt_house), ("petal_shrine", petal_shrine), ("wren_bower", wren_bower)]


def plan(g, only=None, log=print):
    """Before the roads are graded: nothing to reserve yet (every plot lies at its path's end)."""
    return None


def level(g, only=None, log=print):
    """The plots at one height, after the roads: each blends out into the ground round it."""
    for key, p in PLOTS.items():
        if only and key not in only:
            continue
        x, z = p["at"]
        y = p["y"]
        if y is None:
            s = g.sl(int(x - 2), int(z - 2), int(x + 2), int(z + 2))
            y = p["y"] = int(round(float(np.median(g.Hf[s]))))
        g.level_disk(x + 0.5, z + 0.5, p["r"], y, margin=p["margin"])


def build(w, g, only=None, log=print):
    STAGES.clear()
    for key, fn in BUILDERS:
        if only and key not in only:
            continue
        fn(w, g, log)
    w.marks["stages"] = {k: list(v) for k, v in STAGES.items()}


def dress(w, g, only=None, log=print):
    """The last pass, as on the main island (mainisle/isle.py): Fable's dress passes (loose sand made firm,
    shutters off the roads and out of the talk rooms, every lamp mark on its seat, arrival marks on real floor,
    loose crumbs swept away), then every lamp mark and note becomes its prop (decorate.py). The water is held
    by land.finish already (the main island's hold_water would plug the open falls on the rim)."""
    import dress as D
    D.settle_loose(w, log)
    D.clear_shutters(w, g, log)
    D.settle_lamps(w, log)
    D.settle_marks(w)
    D.sweep(w, log)
    import wayside
    wayside.place(w, g, log)
    import decorate
    decorate.dress(w, g, log)
