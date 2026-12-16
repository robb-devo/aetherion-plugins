"""Anker Harbour: the lower town on the bay, under Lullvane's north wall.

A stone quay along the bay's south shore, the long pier where the ferry lands (the arrival lane, x 40), a row of
warehouses with their gables to the water, the Great Crane on the quay's edge, the harbourmaster's house and the
tavern on Anker Square, the fish hall and its jetty in the west, the shipwright's yard in the east; behind the row
the Ropewalk with small houses under the scarp. The High Street climbs from the square to the Harbour Gate.
The ships are thebigbaron's (ships.py); everything else is built here.
"""
import os

import numpy as np
from scipy import ndimage

import kit
import land
import plan as P
import ships
import town as T
from build import Canvas, Mix, mix_set, stair, slab
from noise import Rng, hash01

Y = P.HARBOUR_Y
SEA = P.SEA
BOX = (-64, -304, 150, -256)
EDGE_Z = -302                                   # the quay's last row of land; the water begins at -303
QUAY = (-46, EDGE_Z, 128, -295)
SQUARE = (28, -294, 52, -280)                   # Anker Square, where pier and High Street meet
CRANE_YARD = (78, -294, 92, -280)
ROPEWALK = [(-44, -277), (126, -277)]
PIER = (36, -336, 44, -303)                     # over the water: x1, z1, x2, z2
FISH_JETTY = (-40, -318, -38, -303)
BELV = (42, -259, 51, -251)                     # the Gate Belvedere: a bastion on the scarp east of the ramp's head
BELV_WALK = (35, -253, 41, -251)                # its walk along the gate tower's foot, from the landing
BELV_LINK = (34, 35)                            # the road cells of the landing's last row that lead onto it

# the front row and what stands on the quay: name -> (x1, z1, x2, z2, kind)
PLOTS = {
    "fishhall": (-44, -294, -30, -284, "fishhall"),
    "wh_a": (-26, -294, -16, -280, "brick"),
    "wh_b": (-13, -294, -5, -280, "boards"),
    "wh_c": (-4, -294, 6, -280, "brick"),
    "wh_d": (8, -294, 16, -280, "stone"),
    "master": (18, -294, 27, -280, "master"),
    "tavern": (53, -294, 66, -280, "tavern"),
    "wh_e": (68, -294, 76, -280, "boards"),
    "wh_f": (94, -294, 104, -280, "brick"),
    "shed": (108, -294, 120, -282, "shed"),
    "crane": (80, EDGE_Z, 90, -295, "crane"),
}
PARTY = [("wh_b", "wh_c")]                      # neighbours that share a wall (west one first)

PAVE = {
    "main": Mix([("stone_bricks", 4), ("andesite", 3), ("cobblestone", 2), ("polished_andesite", 1)], scale=2.4,
                seed=501),
    "kerb": Mix([("cobblestone", 4), ("andesite", 1.5), ("mossy_cobblestone", 1.0)], scale=2.0, seed=503),
    # a quay is set stone from wall to water: no gravel and no bare earth between the houses either
    "street": Mix([("cobblestone", 4), ("andesite", 2.5), ("stone_bricks", 1.2), ("mossy_cobblestone", 0.6)], scale=2.2,
                  seed=505),
    "lane": Mix([("cobblestone", 3), ("andesite", 2), ("mossy_cobblestone", 0.8), ("stone_bricks", 0.5)], scale=2.0,
                seed=507),
    "square": Mix([("andesite", 4), ("stone_bricks", 3), ("cobblestone", 2.2), ("polished_andesite", 1.2),
                   ("mossy_cobblestone", 0.4)], scale=2.6, seed=509),
    "edge": Mix([("polished_andesite", 2), ("stone_bricks", 3), ("andesite", 1)], scale=2.0, seed=511),
    "fore": Mix([("cobblestone", 3), ("andesite", 1.6), ("mossy_cobblestone", 0.7), ("stone_bricks", 0.6)], scale=2.0,
                seed=513),
    "yard": Mix([("grass_block", 3), ("coarse_dirt", 1.2), ("podzol", 0.4)], scale=3.0, seed=515),
}
QUAYWALL = Mix([("stone_bricks", 4), ("cobblestone", 2), ("andesite", 2), ("mossy_stone_bricks", 1.4),
                ("mossy_cobblestone", 1.0), ("cracked_stone_bricks", 0.5)], scale=2.0, seed=521)
DECK = Mix([("spruce_planks", 5), ("dark_oak_planks", 1.2)], scale=1.4, seed=523)

HANSA = kit.Style("hansa", kit.BRICK, "stone_bricks", "stripped_dark_oak", kit.CREAM, kit.REDTILE, base2=kit.ROUGH,
                  shutter="spruce", door="spruce")
HANSA2 = HANSA.but(roof=kit.SLATE)
GREY = kit.Style("grey", kit.STONE, "polished_andesite", "stripped_dark_oak", kit.WHITE, kit.SLATE, base2=kit.ROUGH,
                 shutter="dark_oak", door="dark_oak")
BOARD = kit.STYLES["boards"]
TAR = kit.Style("tar", kit.FIELDSTONE, "cobblestone", "dark_oak", Mix([("dark_oak_planks", 4), ("spruce_planks", 1)],
                scale=1.8, seed=531), kit.SHINGLE, base2=kit.ROUGH, wood="dark_oak", shutter="spruce", door="spruce")
MASTER = kit.Style("master", kit.STONE, "polished_andesite", "stripped_dark_oak", kit.WHITE,
                   kit.TEAL.but(eave=True), base2=kit.ROUGH)
TAVERN = kit.STYLES["redwood"].but(roof=kit.REDTILE.but(eave=True, ridge="dark_oak"), plaster=kit.SAND)
PALETTE = [
    (BOARD, 3.0),
    (kit.STYLES["craft"], 2.5),
    (TAR, 1.6),
    (kit.STYLES["merchant"].but(roof=kit.SHINGLE), 1.2),
    (kit.STYLES["burgher"], 1.0),
]


def plan(g):
    """The flat between quay and scarp is level; the High Street's ramp to the gate keeps its own grade; under the
    town's north wall the ground stands as a rock scarp, not as a bank."""
    XI, ZI = land.XI, land.ZI
    road = ndimage.binary_dilation((g.h2 >= 0) & (np.abs(XI - 36) < 13) & (ZI > -275) & (ZI < -240),
                                   structure=np.ones((5, 5), bool))
    near = land.smooth(g.harbour_sd, -18, -8) * (ZI < -236) * (g.water < -900)
    cliff = Y + (P.TOWN_Y - Y) * land.smooth(g.capital_sd, -7.5, -3.0)
    band = (g.capital_sd < -3.0) & (g.capital_sd > -22) & ~road & (near > 0)
    g.Hf[band] = (g.Hf * (1 - near) + cliff * near)[band]
    flat = (g.harbour_sd > 0) & (g.water < -900)
    lvl = flat & ~road & (g.capital_sd < -7.5)
    g.Hf[lvl] = Y
    free = np.isin(g.use, (land.FREE, land.ROAD, land.STREET, land.PATH))
    g.use[lvl & free & ~((g.h2 >= 0) & (ZI > -275))] = land.SITE
    g.h2[lvl & (XI >= BOX[0]) & (XI <= QUAY[2] + 1) & (ZI <= -275)] = -1
    for (x1, z1, x2, z2) in (BELV, BELV_WALK):                          # the belvedere stands as high as the town
        s = g.sl(x1, z1, x2, z2)
        own = g.h2[s] < 0
        g.Hf[s] = np.where(own, float(P.TOWN_Y), g.Hf[s])
        g.use[s] = np.where(own, land.SITE, g.use[s])
    g.belv_pier = []
    for x in BELV_LINK:                                                 # the landing reaches the walk level
        if g.h2[BELV_WALK[3] - P.Z0, x - P.X0] >= 0:
            g.h2[BELV_WALK[3] - P.Z0, x - P.X0] = 2 * P.TOWN_Y
    for x in range(BELV_LINK[0], BELV_WALK[0] + 3):                     # the row below it: a pier, no road
        iz, ix = BELV_WALK[3] - 1 - P.Z0, x - P.X0
        if 0 <= g.h2[iz, ix] < 2 * P.TOWN_Y - 1:
            g.belv_pier.append((x, BELV_WALK[3] - 1, int(g.h2[iz, ix]) // 2))
            g.h2[iz, ix] = -1
            g.use[iz, ix] = land.SITE
            g.Hf[iz, ix] = P.TOWN_Y


def _sub(g, a):
    return a[BOX[1] - P.Z0:BOX[3] + 1 - P.Z0, BOX[0] - P.X0:BOX[2] + 1 - P.X0]


# ------------------------------------------------------------------------------------------------ buildings
def _hatch(c, b, style, floors):
    """Loading doors up the middle of a masonry gable, one to a storey."""
    wg = b.wings[0]
    x1, z1, x2, z2 = wg.r0
    mx = (x1 + x2) // 2
    for f in range(1, floors):
        y = b.fy(f)
        for x in (mx - 1, mx + 1):
            for yy in range(y + 1, y + 4):
                mix_set(c, x, yy, z2, style.base)
        for x in (mx - 1, mx, mx + 1):
            for yy in range(y, y + 4):
                c.set(x, yy, z2 + 1, "air")
        c.set(mx, y + 1, z2, "%s_door[facing=south,half=lower,hinge=left,open=false]" % style.door)
        c.set(mx, y + 2, z2, "%s_door[facing=south,half=upper,hinge=left,open=false]" % style.door)
        c.set(mx, y + 3, z2, style.quoin)
        c.set(mx, y, z2 + 1, slab("spruce", top=True))


def _hoist(c, b, floors, name=None, rise=4):
    wg = b.wings[0]
    x1, z1, x2, z2 = wg.rect(floors - 1)
    mx = (x1 + x2) // 2
    y = b.fy(floors) + rise
    for z in range(z2 - 1, z2 + 3):
        c.set(mx, y, z, "stripped_dark_oak_log[axis=z]")
    c.set(mx, y - 1, z2 + 2, "chain[axis=y]")
    c.set(mx, y - 2, z2 + 2, "chain[axis=y]")
    kit.note(c, "hoist", mx, y - 3, z2 + 2, name=name)


def warehouse(w, t, lot, seed, kind):
    """A warehouse with its gable to the quay: brick with a stepped gable and loading doors, grey stone, or boards
    on fieldstone with a jettied loft. A double door below, the hoist's beam out of the gable."""
    c = lot.canvas(w, t.y)
    W, D = lot.w, lot.d
    party = lot.local(lot.party)
    if kind == "brick":
        st = HANSA if seed % 2 else HANSA2
        b = kit.Building(c, st, seed=seed, ground=5, storey=4)
        floors = 4 if W >= 11 else 3
        b.wing(0, 0, W - 1, D - 2, floors=floors, stone=floors, axis="z", prof="steep", crow=True, party=party)
    elif kind == "stone":
        st = GREY
        b = kit.Building(c, st, seed=seed, ground=5, storey=4)
        floors = 3
        b.wing(0, 0, W - 1, D - 2, floors=floors, stone=floors, axis="z", prof="tall", party=party)
    else:
        st = TAR if seed % 2 else BOARD
        b = kit.Building(c, st, seed=seed, ground=5, storey=4)
        floors = 3
        b.wing(0, 0, W - 1, D - 2, floors=floors, stone=1, axis="z", prof="tall", jetty={"south": 1}, party=party)
    b.door(wide=2, arch=kind != "boards")
    b.build()
    if kind != "boards":
        _hatch(c, b, st, floors)
    _hoist(c, b, floors, rise=4 if kind != "stone" else 3)
    return b


def fishhall(w, t, lot):
    """The fish hall: a roof on posts, open on all sides, its eaves low to the quay."""
    c = lot.canvas(w, t.y)
    W, D = lot.w, lot.d                     # 15 x 11
    st = BOARD.but(roof=kit.SHINGLE)
    b = kit.Building(c, st, seed=81, ground=5, storey=4, lit=False)
    b.wing(0, 1, W - 1, D - 2, floors=1, stone=1, axis="x", prof="soft", over=2)
    b.build()
    x1, z1, x2, z2 = 0, 1, W - 1, D - 2
    posts = set()
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            edge = x in (x1, x2) or z in (z1, z2)
            mix_set(c, x, 0, z, PAVE["square"])
            if not edge:
                for y in range(1, 5):
                    c.set(x, y, z, "air")
                continue
            post = ((x - x1) % 4 == 0 or x == x2) if z in (z1, z2) else ((z - z1) % 4 == 0 or z == z2)
            if (x in (x1, x2)) and (z in (z1, z2)):
                post = True
            for y in range(1, 5):
                c.set(x, y, z, "air")
            if post:
                posts.add((x, z))
                c.set(x, 1, z, "stone_bricks")
                for y in (2, 3, 4):
                    c.set(x, y, z, "spruce_log[axis=y]")
            c.set(x, 5, z, "spruce_log[axis=%s]" % ("x" if z in (z1, z2) else "z"))
    for (x, z) in posts:                                                # knees under the plate
        if z in (z1, z2):
            for dx, f in ((-1, "east"), (1, "west")):
                if x1 <= x + dx <= x2 and (x + dx, z) not in posts:
                    c.set(x + dx, 4, z, stair("dark_oak", f, top=True))
        else:
            for dz, f in ((-1, "south"), (1, "north")):
                if z1 <= z + dz <= z2 and (x, z + dz) not in posts:
                    c.set(x, 4, z + dz, stair("dark_oak", f, top=True))
    for i, x in enumerate(range(x1 + 3, x2 - 1, 4)):
        kit.note(c, "fishtable", x, 1, (z1 + z2) // 2, n=i)
    kit.lamp(c, (x1 + x2) // 2, 4, (z1 + z2) // 2, "hang")
    kit.note(c, "stage", (x1 + x2) // 2, 1, D + 1, name="fishmonger", facing="south")
    return b


def master(w, t, lot):
    """The harbourmaster's house on the corner of quay and square: stone below, two framed storeys, a lookout
    turret on the corner that sees every sail in the bay."""
    c = lot.canvas(w, t.y)
    W, D = lot.w, lot.d                     # 10 x 15; local west is the square's side (the lot looks north)
    b = kit.Building(c, MASTER, seed=83, ground=6, storey=5)
    b.wing(0, 0, W - 1, D - 3, floors=3, stone=1, axis="x", prof="tall", jetty={"south": 1})
    b.wing(0, D - 7, 4, D - 2, floors=4, stone=4, roof="hip", prof="spire", plain=())
    b.door(at=6)
    b.dormer(at=6, width=3, height=3)
    b.chimney(W - 3, 4, wide=2, rise=3)
    b.build()
    # the Wharf Tower's bells: one at its foot to pull, one high in the lantern storey that only an arrow reaches
    fy = b.fy(3)
    for y in (fy + 2, fy + 3):
        c.set(2, y, D - 2, "air")
    c.set(2, fy + 3, D - 2, "bell[attachment=ceiling,facing=north]")
    c.set(2, 3, D - 1, "bell[attachment=single_wall,facing=north]")
    w.marks["bell_tower"] = [float(v) + (0.5 if i != 1 else 0) for i, v in enumerate(c.at(2, 3, D - 1))]
    w.marks["bell_high"] = [float(v) + (0.5 if i != 1 else 0) for i, v in enumerate(c.at(2, fy + 3, D - 2))]
    kit.note(c, "stage", -3, 1, D - 4, name="harbourmaster", facing="west")
    kit.note(c, "sign", 6, 4, D - 1, facing="south", text="Harbourmaster")
    return b


def tavern(w, t, lot):
    """The Tarred Gull: the sailors' tavern on the square's east side."""
    c = lot.canvas(w, t.y)
    W, D = lot.w, lot.d                     # 14 x 15
    b = kit.Building(c, TAVERN, seed=85, ground=6, storey=5)
    b.wing(0, 0, W - 1, D - 3, floors=3, stone=1, axis="x", prof="tall", jetty={"south": 1}, cap=2)
    b.door(wide=2, arch=True)
    b.dormer(at=3, width=3, height=3).dormer(at=W - 4, width=3, height=3)
    b.chimney(3, 5, wide=2, rise=3).chimney(W - 4, 4, rise=3)
    b.build()
    kit.note(c, "sign", (W - 1) // 2 + 3, 4, D - 1, facing="south", text="The Tarred Gull")
    kit.note(c, "stage", W + 2, 1, D + 1, name="shanty_busker", facing="south")
    return b


def shed(w, t, lot):
    """The shipwright's shed: a long roof of boards, its whole front open to the yard and the slip."""
    c = lot.canvas(w, t.y)
    W, D = lot.w, lot.d                     # 13 x 13
    b = kit.Building(c, TAR, seed=87, ground=6, storey=4, lit=False)
    b.wing(0, 0, W - 1, D - 2, floors=1, stone=0, axis="z", prof="soft", over=2)
    b.build()
    zf = D - 2
    for x in range(1, W - 1):                                           # the open front: posts and a beam
        for y in range(1, 6):
            c.set(x, y, zf, "air")
        c.set(x, 6, zf, "dark_oak_log[axis=x]")
    for x in (0, (W - 1) // 2, W - 1):
        for y in range(1, 6):
            c.set(x, y, zf, "dark_oak_log[axis=y]")
    for x in ((W - 1) // 2 - 1, (W - 1) // 2 + 1, 1, W - 2):
        c.set(x, 5, zf, stair("dark_oak", "west" if x in ((W - 1) // 2 + 1, 1) else "east", top=True))
    for x in range(1, W - 1):
        for z in range(1, zf):
            mix_set(c, x, 0, z, PAVE["fore"])
            for y in range(1, 6):
                c.set(x, y, z, "air")
    kit.note(c, "workbench", 3, 1, 3)
    kit.note(c, "timberstack", W - 4, 1, 3)
    kit.lamp(c, (W - 1) // 2, 5, zf - 3, "hang")
    return b


def crane(w, t, lot):
    """The Great Crane: a gate of stone across the quay, a timber house above it that steps out over the water,
    the jib under its gable. Carts pass through; the load goes up from the lighter below."""
    c = lot.canvas(w, t.y)
    W, D = lot.w, lot.d                     # 11 x 8: local z = D - 1 is the quay's edge, beyond it the water
    G, ST = 7, 5
    st = HANSA.but(roof=kit.SLATE, plaster=kit.BOARDS, frame="dark_oak", wood="dark_oak")
    b = kit.Building(c, st, seed=89, ground=G, storey=ST, lit=False)
    b.wing(1, 0, W - 2, D - 1, floors=4, stone=2, axis="z", prof="steep", jetty={"south": 1}, cap=2,
           plain=("west", "east"))
    b.build()
    # the passage along the quay: five wide, five clear
    for x in range(1, W - 1):
        for z in range(2, D - 1):
            for y in range(1, 7):
                c.set(x, y, z, "air")
            mix_set(c, x, 0, z, PAVE["main"])
    for x in (1, W - 2):
        for z in (2, D - 2):
            c.set(x, 6, z, stair("stone_brick", "north" if z == 2 else "south", top=True))
            c.set(x, 5, z, "air")
        for z in (3, D - 3):
            c.set(x, 6, z, slab("stone_brick", top=True))
    # the jib: two beams out of the gable, tied and strutted, the chain and its hook over the water
    top = b.fy(4)
    mx = W // 2
    zf = D - 1 + 2                                                      # the jettied gable's face
    for x in (mx - 1, mx + 1):
        for z in range(zf - 2, zf + 7):
            c.set(x, top + 2, z, "dark_oak_log[axis=z]")
        c.set(x, top + 1, zf + 1, stair("dark_oak", "north", top=True))
        c.set(x, top + 1, zf + 2, slab("dark_oak", top=True))
    for z in (zf + 3, zf + 6):
        c.set(mx, top + 2, z, "dark_oak_log[axis=x]")
    for z in range(zf + 1, zf + 6):                                     # a little roof over the wheel's rope
        c.set(mx, top + 3, z, slab("deepslate_tile"))
        for x in (mx - 1, mx + 1):
            c.set(x, top + 3, z, slab("deepslate_tile")) if z < zf + 4 else None
    for y in range(top + 1, 6, -1):
        c.set(mx, y, zf + 5, "chain[axis=y]")
    kit.note(c, "cargo", mx, 6, zf + 5)
    kit.note(c, "stage", -3, 1, 3, name="crane_hand", facing="west")
    kit.lamp(c, 0, 4, 1, "wall", back="east")
    kit.lamp(c, W - 1, 4, 1, "wall", back="west")
    return b


# ------------------------------------------------------------------------------------------------ quay and piers
def bed_y(w, x, z):
    y = SEA
    while y > w.y0 + 1 and w.name(x, y, z) in ("water", "air", "seagrass", "tall_seagrass", "kelp", "kelp_plant"):
        y -= 1
    return y


def quay(w, t):
    c = Canvas(w, 0, 0, 0)
    x1, _, x2, _ = QUAY
    for x in range(x1 - 8, x2 + 8):
        if w.name(x, Y, EDGE_Z) in ("air", "water") or w.name(x, SEA, EDGE_Z - 1) != "water":
            continue
        low = bed_y(w, x, EDGE_Z - 1)
        for y in range(low - 1, Y):
            mix_set(c, x, y, EDGE_Z, QUAYWALL)
        w.set(x, Y, EDGE_Z, "polished_andesite" if x % 6 else "stone_bricks")
        if x % 7 == 0 and not (PIER[0] - 1 <= x <= PIER[2] + 1) and not (FISH_JETTY[0] - 1 <= x <= FISH_JETTY[2] + 1):
            for y in range(low, Y + 1):                                 # a fender pile against the wall
                w.set(x, y, EDGE_Z - 1, "dark_oak_log[axis=y]")
            if x % 14 == 0:
                kit.note(c, "bollard", x, Y + 1, EDGE_Z)
    for x in (10, 60, 110):                                             # ladders down to the boats
        for y in range(SEA - 1, Y + 1):
            w.set(x, y, EDGE_Z - 1, "ladder[facing=north]")
    for x in range(x1 + 4, x2, 13):
        if not (SQUARE[0] <= x <= SQUARE[2]) and not (PLOTS["crane"][0] - 2 <= x <= PLOTS["crane"][2] + 2):
            kit.lamp(c, x, Y + 1, EDGE_Z + 2, "post")


def pier(w, box, deck_y, rail=True, posts=4):
    """A timber pier on piles: box x1, z1, x2, z2 over the water (the quay at its high-z end)."""
    c = Canvas(w, 0, 0, 0)
    x1, z1, x2, z2 = box
    for z in range(z1, z2 + 1):
        for x in range(x1, x2 + 1):
            side = x in (x1, x2)
            if side and x2 - x1 >= 4:
                w.set(x, deck_y, z, "dark_oak_log[axis=z]")
            else:
                mix_set(c, x, deck_y, z, DECK)
            for y in range(deck_y + 1, deck_y + 4):
                if w.name(x, y, z) != "air":
                    w.set(x, y, z, "air")
        if (z - z1) % posts == 0:
            for x in sorted({x1, x2, (x1 + x2) // 2} if x2 - x1 >= 6 else {x1, x2}):
                low = bed_y(w, x, z)
                for y in range(low, deck_y):
                    w.set(x, y, z, "dark_oak_log[axis=y]")
                if x in (x1, x2) and (z - z1) % (posts * 2) == 0:
                    w.set(x, deck_y + 1, z, "dark_oak_log[axis=y]")     # a mooring post
                    if not hasattr(w, "mooring_posts"):
                        w.mooring_posts = []
                    w.mooring_posts.append((x, deck_y + 1, z))
            for x in range(x1 + 1, x2):
                if w.name(x, deck_y - 1, z) in ("air", "water"):
                    w.set(x, deck_y - 1, z, "spruce_log[axis=x]")
    for x in range(x1, x2 + 1):
        w.set(x, deck_y, z1, "dark_oak_log[axis=x]")
    if x2 - x1 >= 6:                                                    # the landing pier is lit: a lamp every
        for k, z in enumerate(range(z1 + 4, z2 - 2, 8)):                # eighth plank, on alternate sides
            kit.lamp(c, x1 if k % 2 == 0 else x2, deck_y + 1, z, "post")


def lighter(w, x1, z1, x2, z2):
    """A flat lighter under the crane: a hull of dark boards, open, a few planks across."""
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            end = x in (x1, x2)
            side = z in (z1, z2)
            if end and side:
                continue
            w.blocks[SEA - w.y0, z - w.z0, x - w.x0] = w.id("minecraft:dark_oak_planks" if not (end or side)
                                                           else "minecraft:air")
            if end or side:
                w.blocks[SEA - w.y0, z - w.z0, x - w.x0] = w.id("minecraft:dark_oak_planks")
                f = ("east" if x == x1 else "west") if end else ("south" if z == z1 else "north")
                w.blocks[SEA + 1 - w.y0, z - w.z0, x - w.x0] = w.id(
                    "minecraft:dark_oak_stairs[facing=%s,half=bottom,shape=straight,waterlogged=false]" % f)
            else:
                w.blocks[SEA - 1 - w.y0, z - w.z0, x - w.x0] = w.id("minecraft:dark_oak_planks")
                w.blocks[SEA - w.y0, z - w.z0, x - w.x0] = w.id("minecraft:air")
    c = Canvas(w, 0, 0, 0)
    kit.note(c, "cargo", (x1 + x2) // 2, SEA, (z1 + z2) // 2)


def hull_on_stocks(w, x1, x2, z0, y):
    """A ship in frame on the yard: keel on blocks, ribs, the first strakes, props under her bilge."""
    L = x2 - x1
    for x in range(x1, x2 + 1):
        u = (x - x1) / float(L)
        half = int(round(3.4 * (1 - (2 * u - 1) ** 4) ** 0.6))
        w.set(x, y + 1, z0, "dark_oak_log[axis=x]")
        if (x - x1) % 4 == 0:
            w.set(x, y, z0, "spruce_log[axis=z]")
            for dz in (-1, 1):
                w.set(x, y, z0 + dz, "spruce_log[axis=z]")
        else:
            w.set(x, y, z0, "air") if w.name(x, y, z0) != "air" else None
        if x in (x1, x2):
            for yy in range(y + 2, y + 6):
                w.set(x, yy, z0, "dark_oak_log[axis=y]")                # stem and stern post
            continue
        rib = (x - x1) % 2 == 0
        planked = u < 0.55
        for k in range(1, half + 1):
            for s in (-1, 1):
                z = z0 + s * k
                yy = y + 1 + (k if k < 3 else k + (1 if k == half else 0))
                inward = "south" if s < 0 else "north"
                if rib or (planked and k <= 2):
                    w.set(z=z, x=x, y=yy, state=stair("dark_oak" if rib else "spruce", inward, top=True))
                if rib and k == half:
                    if k >= 3:                                          # the futtock: the frame turns up at the bilge
                        w.set(x, yy - 1, z, "dark_oak_fence")           # in one piece (the head hung a block over it)
                    w.set(x, yy + 1, z, "dark_oak_fence")
                    if (x - x1) % 4 == 0:
                        w.set(x, yy + 2, z, "dark_oak_fence")
    for x in (x1 + 5, x1 + 11, x2 - 6):                                 # shores under the bilge, a staging plank
        for s in (-1, 1):
            for yy in (y, y + 1, y + 2):
                w.set(x, yy, z0 + s * 5, "spruce_fence")
            w.set(x, y + 3, z0 + s * 5, slab("spruce", top=False))
            w.set(x, y + 3, z0 + s * 4, slab("spruce", top=False))


def ramp_walls(w, g):
    """The High Street's ramp from the square to the Harbour Gate runs on a causeway: retaining walls with a
    parapet on both sides."""
    c = Canvas(w, 0, 0, 0)
    XI, ZI = land.XI, land.ZI
    road = (g.h2 >= 0) & (np.abs(XI - 36) < 13) & (ZI > -276) & (ZI < -248) & (g.h2 > 2 * Y)
    side = ndimage.binary_dilation(road, structure=np.ones((3, 3), bool)) & ~road & (g.h2 < 0)
    top2 = ndimage.maximum_filter(np.where(road, g.h2, -1), size=3)
    cap = getattr(g, "towns", {}).get("lullvane")
    whole = (g.h2 >= 0) & (np.abs(XI - 36) < 13) & (ZI > -276) & (ZI < -246)
    for iz, ix in np.argwhere(whole):                                   # the ramp's own paving: dressed stone
        x, z = int(ix) + P.X0, int(iz) + P.Z0
        if not w.inside(x, Y, z) or (cap is not None and cap.get(x, z) in (T.KEEP, T.WALL)):
            continue
        h2 = int(g.h2[iz, ix])
        y = h2 // 2
        mix_set(c, x, y, z, PAVE["main"])
        if h2 % 2:
            w.set(x, y + 1, z, "stone_brick_slab[type=bottom]" if hash01(x, 0, z, 77) < 0.6 else
                  "andesite_slab[type=bottom]")
    for iz, ix in np.argwhere(side):
        x, z = int(ix) + P.X0, int(iz) + P.Z0
        if not w.inside(x, Y, z) or (cap is not None and cap.get(x, z) in (T.KEEP, T.WALL)):
            continue
        top = (int(top2[iz, ix]) + 1) // 2
        if top <= Y:
            continue
        for y in range(Y - 1, top + 1):
            mix_set(c, x, y, z, QUAYWALL)
        post = z % 4 == 0                                               # piers in step on both sides
        if w.is_air(x, top + 1, z):
            w.set(x, top + 1, z, "stone_bricks" if post else "stone_brick_wall")
            if post and w.is_air(x, top + 2, z):
                if z % 8 == 0:                                          # every second pier carries a lamp
                    w.set(x, top + 2, z, "stone_brick_wall")
                    kit.lamp(c, x, top + 3, z, "post")
                else:
                    w.set(x, top + 2, z, "stone_brick_slab[type=bottom]")


def belvedere(w, g, log=print):
    """The Gate Belvedere: a bastion on the scarp beside the Harbour Gate, reached from the ramp's landing along
    the gate tower's foot. The whole bay lies below it; the painter works here."""
    TY = P.TOWN_Y
    c = Canvas(w, 0, 0, 0)
    cap = getattr(g, "towns", {}).get("lullvane")
    cells = set()
    for (x1, z1, x2, z2) in (BELV, BELV_WALK):
        for x in range(x1, x2 + 1):
            for z in range(z1, z2 + 1):
                iz, ix = z - P.Z0, x - P.X0
                if g.h2[iz, ix] >= 0 or (cap is not None and cap.get(x, z) in (T.KEEP, T.WALL)):
                    continue
                cells.add((x, z))
    if not cells or not all(w.inside(x, TY, z) for (x, z) in cells):
        return

    def outside(x, z):
        """Open ground beyond the bastion (not the road, not the town's wall)."""
        if (x, z) in cells:
            return False
        iz, ix = z - P.Z0, x - P.X0
        if g.h2[iz, ix] >= 0 or (cap is not None and cap.get(x, z) in (T.KEEP, T.WALL)):
            return False
        return int(g.H[iz, ix]) < TY - 1

    rim = {}
    for (x, z) in cells:
        low = [int(g.H[z + dz - P.Z0, x + dx - P.X0]) for dx in (-1, 0, 1) for dz in (-1, 0, 1)
               if outside(x + dx, z + dz)]
        if low:
            rim[(x, z)] = min(low)
    for (x, z) in cells:
        for y in range(TY + 1, TY + 6):                                 # nothing of the ramp's parapet stays on it
            if not w.is_air(x, y, z):
                w.set(x, y, z, "air")
        mix_set(c, x, TY, z, PAVE["edge"] if (x, z) in rim else PAVE["square"])
    for (x, z), low in rim.items():                                     # the bastion's face, down into the scarp
        for y in range(low - 2, TY):
            mix_set(c, x, y, z, QUAYWALL)
        w.set(x, TY - 1, z, "polished_andesite")                        # a string course under the parapet
        ortho = [d for d, (dx, dz) in kit.DIRS.items() if outside(x + dx, z + dz)]
        corner = len(ortho) >= 2 or not ortho
        post = corner or (x + 2 * z) % 4 == 0
        w.set(x, TY + 1, z, "stone_bricks" if post else "stone_brick_wall")
        if post:
            w.set(x, TY + 2, z, "stone_brick_slab[type=bottom]")
        for d in ortho:                                                 # a battered foot, a third of the way up
            dx, dz = kit.DIRS[d]
            ox, oz = x + dx, z + dz
            g0 = int(g.H[oz - P.Z0, ox - P.X0])
            top = g0 + max(1, (TY - g0) // 3)
            if top >= TY - 1 or not w.inside(ox, top, oz):
                continue
            for y in range(g0 - 1, top):
                mix_set(c, ox, y, oz, QUAYWALL)
            w.set(ox, top, oz, stair("stone_brick", kit.OPP[d]))
    # the landing's last row leads onto the walk: no parapet across it, a pier under its seaward side
    zl = BELV_WALK[3]
    for x in BELV_LINK + (BELV_WALK[0], BELV_WALK[0] + 1):
        for y in (TY + 1, TY + 2):
            if w.name(x, y, zl) in ("stone_brick_wall", "stone_bricks", "stone_brick_slab"):
                w.set(x, y, zl, "air")
    for (x, z, y0) in getattr(g, "belv_pier", ()):
        for y in range(y0 - 1, TY + 1):
            mix_set(c, x, y, z, QUAYWALL)
        w.set(x, TY + 1, z, "stone_brick_wall")
    x1, z1, x2, z2 = BELV
    for (x, z) in ((x1, z1), (x2, z1)):                                 # lamps on the seaward corners
        w.set(x, TY + 2, z, "stone_brick_wall")
        kit.lamp(c, x, TY + 3, z, "post")
    mx = (x1 + x2) // 2
    kit.note(c, "stage", mx, TY + 1, z1 + 2, name="painter", facing="south")
    kit.note(c, "easel", mx + 2, TY + 1, z1 + 1, facing="south")
    kit.note(c, "paintbox", mx - 2, TY + 1, z1 + 1)
    kit.note(c, "bench", x1 + 2, TY + 1, z2 - 1, facing="north")
    kit.note(c, "spyglass", x2 - 1, TY + 1, z1 + 1, face="north")
    kit.note(c, "nest", x2, TY + 3, z1 + 4)                             # the gull's hoard on a pier's cap
    w.set(x2, TY + 1, z1 + 4, "stone_bricks")
    w.set(x2, TY + 2, z1 + 4, "stone_brick_slab[type=bottom]")
    w.marks["belvedere"] = [mx + 0.5, TY + 1.0, z1 + 4.5]
    w.marks["vista_harbour"] = [mx + 0.5, TY + 1.0, z1 + 1.5, 180.0]
    log("the Gate Belvedere: %d cells on the scarp, its face down to y %d" % (len(cells), min(rim.values()) - 2))


def wharf_bell(w):
    """The low bell of the wharf: a ship's bell on a stone at the pier's head. With the two in the Wharf Tower it
    makes the three the busker's song wants."""
    x, z = PIER[2] + 2, EDGE_Z + 1
    w.set(x, Y + 1, z, "chiseled_stone_bricks")
    w.set(x, Y + 2, z, "bell[attachment=floor,facing=north]")
    w.marks["bell_wharf"] = [x + 0.5, Y + 2, z + 0.5]


def lamp_round(w):
    """The lamplighter's round: four of the quay's own lamps, by name."""
    spots = {"square": (40, -287), "pier": (40, PIER[1] + 4), "fish": (-37, -296), "yard": (112, -296)}
    lamps = getattr(w, "lamps", [])
    for name, (x, z) in spots.items():
        best = min(lamps, key=lambda l: (l["x"] - x) ** 2 + (l["z"] - z) ** 2, default=None)
        if best is not None and (best["x"] - x) ** 2 + (best["z"] - z) ** 2 < 24 ** 2:
            w.marks["lamp_round_" + name] = [best["x"], best["y"], best["z"]]


def dressing(w, c0, log=print):
    """Anker Square and the quay, dressed (all props but the anchor's plinth): the old bower anchor of the first
    ship set up as the square's monument, the town's standards where the square meets the quay, what was landed
    today along the quay's edge, and before the houses what a harbour keeps out of doors."""
    import streetlife
    ax, az = 40, -291
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            ring = max(abs(dx), abs(dz))
            x, z = ax + dx, az + dz
            if ring == 2:                                                 # the lowest step: a ring of slabs
                w.set(x, Y + 1, z, slab("andesite" if abs(dx) == abs(dz) else "stone_brick"))
            elif ring == 1:
                w.set(x, Y + 1, z, "stone_bricks" if (dx + dz) % 2 else "polished_andesite")
                if dx and dz:
                    w.set(x, Y + 2, z, slab("stone_brick"))
                else:
                    face = ("east" if dx < 0 else "west") if dx else ("south" if dz < 0 else "north")
                    w.set(x, Y + 2, z, stair("stone_brick", face))
            else:
                w.set(x, Y + 1, z, "polished_andesite")
                w.set(x, Y + 2, z, "polished_andesite")
                w.set(x, Y + 3, z, "chiseled_stone_bricks")
    kit.note(c0, "anchor", ax, Y + 4, az, scale=2.6, facing="north")
    for x in (30, 50):
        kit.note(c0, "banner_pole", x, Y + 1, -294, text="town", face="north")
    # the square: the fish market's two stalls and the day's catch on its east side, nets and racks drying along
    # the west wall, two benches that look past the anchor out to sea
    for (key, x, z, kw) in (
            ("stall", 50, -289, dict(facing="west", kind="stall_fish")),
            ("stall", 50, -284, dict(facing="west", kind="stall_produce")),
            ("baskets", 51, -292, dict(face="west")), ("cask", 52, -287, dict(face="west")),
            ("baskets", 51, -286, dict(face="west")), ("barrels", 51, -281, dict(face="north")),
            ("case", 48, -281, dict(face="north")),
            ("netrack", 28, -287, dict(face="east")), ("fishrack", 28, -284, dict(face="east")),
            ("cask", 28, -282, dict(face="east")), ("ropecoil", 29, -281, dict(face="east")),
            ("bench", 35, -287, dict(face="north")), ("bench", 45, -287, dict(face="north"))):
        kit.note(c0, key, x, Y + 1, z, optional=True, **kw)
    # what was landed today, in heaps along the quay's edge (behind the bollards, clear of the houses' side)
    heaps = ((("crates", 0, 0), ("cask", 3, 0), ("ropecoil", -2, -1)),
             (("barrels", 0, 0), ("case", 3, -1)),
             (("netrack", 0, 0), ("cask", 3, 0), ("baskets", -2, 0)),
             (("sacks", 0, 0), ("sacks", 1, -1), ("case", -2, 0)),
             (("crates", 0, 0), ("barrels", 3, -1), ("ropecoil", -2, 0)),
             (("fishrack", 0, 0), ("baskets", 2, -1), ("cask", -2, 0)))
    k = 0
    for x in range(QUAY[0] + 6, QUAY[2] - 4, 9):
        x += int(hash01(x, 3, 7, 9133) * 3) - 1
        if 32 <= x <= 48:                                                 # the pier's mouth stays open
            continue
        for (key, dx, dz) in heaps[k % len(heaps)]:
            if streetlife.apart(w, x + dx, -300 + dz, 1):
                kit.note(c0, key, x + dx, Y + 1, -300 + dz, face="north", optional=True)
        k += 1
    streetlife.dress(w, BOX, Y, share=0.10, log=log, name="anker", table="harbour", trades=0.3, busy=True)


# ------------------------------------------------------------------------------------------------ the build
def build(w, g, log=print):
    t = T.Town("anker", BOX, Y, seed=91)
    rng = Rng(9101)
    XI, ZI = _sub(g, land.XI), _sub(g, land.ZI)
    flat = (_sub(g, g.harbour_sd) > 1.5) & (_sub(g, g.water) < -900) & (_sub(g, g.capital_sd) < -9.5)
    ramp = (np.abs(XI - 36) < 13) & (ZI > -275)
    t.use[~flat | ramp] = T.OUT
    t.square(*QUAY)
    t.square(*SQUARE)
    t.square(*CRANE_YARD)
    t.street(ROPEWALK, 4, rank=2)
    t.use[(t.use == T.STREET) & (~flat | ramp)] = T.OUT
    plots = {}
    for name, (x1, z1, x2, z2, kind) in PLOTS.items():
        plots[name] = t.reserve(x1, z1, x2, z2, kind=kind, face="north")
    for a, b in PARTY:
        plots[a].party.add("east")
        plots[b].party.add("west")
    t.frontage((2,), {7: 3, 9: 3, 5: 1}, {9: 3, 10: 2, 8: 1.5}, pg=0.5, faces=("north",))
    t.frontage((4,), {7: 2, 9: 3}, {11: 2, 13: 1}, pg=0.5, faces=("north",))
    t.open_sides()
    t.yards()
    t.pave(w, PAVE)
    c0 = Canvas(w, 0, 0, 0)
    for name, lot in plots.items():
        for x in range(lot.x1, lot.x2 + 1):
            for z in range(lot.z1, lot.z2 + 1):
                mix_set(c0, x, Y, z, PAVE["fore"])
    n = 0
    for lot in t.lots:
        if lot.kind == "house":
            T.house(w, t, lot, PALETTE, rng, tall=0.2)
            n += 1
        elif lot.kind in ("brick", "stone", "boards"):
            warehouse(w, t, lot, seed=100 + lot.id, kind=lot.kind)
    log("anker: %d houses" % n)
    fishhall(w, t, plots["fishhall"])
    master(w, t, plots["master"])
    tavern(w, t, plots["tavern"])
    shed(w, t, plots["shed"])
    crane(w, t, plots["crane"])
    quay(w, t)
    pier(w, PIER, Y)
    pier(w, FISH_JETTY, Y - 1, posts=5)
    for x in range(FISH_JETTY[0], FISH_JETTY[2] + 1):                   # one step down from the quay to the jetty
        w.set(x, Y, EDGE_Z, stair("stone_brick", "south"))
    lighter(w, 81, -311, 89, -306)
    hull_on_stocks(w, 104, 126, -298, Y + 1)
    ramp_walls(w, g)
    belvedere(w, g, log)
    wharf_bell(w)
    # ships: the cog at the pier's west side, a caravel east of it, the carrack at anchor, the other caravel
    # under sail in the bay, the longboat by the fish jetty
    fleet = [("cog", None, 17, -341, 0), ("caravels", 0, 47, -352, 0), ("carrack", None, 84, -412, 0),
             ("caravels", 1, -8, -420, 2), ("longboat", None, -36, -344, 0)]
    for name, part, x, z, rot in fleet:
        b = ships.load(name, part)
        if b is None:
            log("anker: ship %s is not in the assets, left out" % name)
            continue
        if b.waterline is None:
            ships.set_waterline(b, 5)
        box = ships.moor(w, b, x, z, rot)
        w.marks.setdefault("ships", []).append(dict(name=name, part=part, box=[int(v) for v in box]))
    # stages on the quay and the square
    kit.note(c0, "stage", 42, Y + 1, -284, name="town_crier", facing="north")
    kit.note(c0, "stage", 10, Y + 1, -298, name="dockhand", facing="north")
    kit.note(c0, "stage", -4, Y + 1, -297, name="merchant", facing="north")
    kit.note(c0, "stage", -25, Y + 1, -298, name="dock_scaler", facing="north")
    kit.note(c0, "stage", -48, Y + 1, -290, name="fry_gossip", facing="east")
    kit.note(c0, "stage", 112, Y + 1, -295, name="rivet", facing="south")
    kit.note(c0, "stage", 70, Y + 1, -298, name="street_sweeper", facing="north")
    kit.note(c0, "stage", 22, Y + 1, -276, name="lamp_lighter", facing="north")
    kit.note(c0, "stage", 40, Y + 1, -332, name="egon", facing="south")
    dressing(w, c0, log)
    w.marks["arrival_pier"] = [40.5, Y + 1.0, PIER[1] + 1.5]
    lamp_round(w)
    w.marks["fish_hall"] = [-37.5, Y + 1.0, -296.5]
    w.marks["shipwright"] = [112.5, Y + 1.0, -294.5]
    w.marks["spawn_harbour"] = [40.5, Y + 1.0, -297.5, 180.0]
    out = os.environ.get("MAINISLE_PLANS")
    if out:
        t.picture(os.path.join(out, "anker_plan.png"))
    g.towns = getattr(g, "towns", {})
    g.towns["anker"] = t
    return t
