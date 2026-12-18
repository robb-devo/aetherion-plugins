"""Anker Harbour: the lower town on the bay, under Lullvane's north wall.

A stone quay along the bay's south shore, the long pier where the ferry lands (the arrival lane, x 40), a row of
working houses with their gables to the water (the fish hall, the chandlery, the merchant's store, the harbour
market where two warehouses stood, the harbourmaster's, the Tarred Gull on Anker Square, the Customs House, the
Great Crane with its lighter, a warehouse and the boathouse before it on the water, the shipwright's yard); behind
the row the Ropewalk street with the trades that need room under the scarp: the net loft and its drying green, the
sail loft, the sailors' lodging, the ropewalk itself and the cooperage, and greens between them. The High Street
climbs from the square to the Harbour Gate. The ships are thebigbaron's (ships.py); everything else is built here.

2026-12-17 (Robb: "eine massive reihe häuser, die faktisch keinen sinn und 0 inszenierung haben"; the market's
stalls without a trader; the houses by the water without a use): the back row's seventeen houses gave way to five
working buildings and greens, every building says what it is for (b.role) and shows it before its door, the market
has its three keepers (Crumb, Sela and Tack), the boats are props.
"""
import os

import numpy as np
from scipy import ndimage

import flora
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
SLIP_X = (104, 126)                             # the shipwright's slip on the quay (scenes.py "slip" builds a boat)
QUAY = (-46, EDGE_Z, 128, -295)
SQUARE = (28, -294, 52, -280)                   # Anker Square, where pier and High Street meet
CRANE_YARD = (78, -294, 92, -280)
ROPEWALK = [(-44, -277), (126, -277)]
PIER = (36, -336, 44, -303)                     # over the water: x1, z1, x2, z2
FISH_JETTY = (-40, -318, -38, -303)
BELV = (42, -259, 51, -251)                     # the Gate Belvedere: a bastion on the scarp east of the ramp's head
BELV_WALK = (35, -253, 41, -251)                # its walk along the gate tower's foot, from the landing
BELV_LINK = (34, 35)                            # the road cells of the landing's last row that lead onto it

# the front row, what stands on the quay, and behind the Ropewalk the trades that need room:
# name -> (x1, z1, x2, z2, kind)
PLOTS = {
    "fishhall": (-44, -294, -30, -284, "fishhall"),
    "chandlery": (-26, -294, -16, -280, "brick"),
    "store": (-13, -294, -5, -280, "boards"),
    "master": (18, -294, 27, -280, "master"),
    "tavern": (53, -294, 66, -280, "tavern"),
    "customs": (68, -294, 76, -280, "customs"),
    "warehouse": (94, -294, 104, -280, "brick"),
    "shed": (108, -294, 120, -282, "shed"),
    "crane": (80, EDGE_Z, 90, -295, "crane"),
    "netloft": (-31, -275, -21, -267, "netloft"),
    "sailloft": (-17, -275, -7, -267, "sailloft"),
    "lodging": (63, -275, 75, -267, "lodging"),
    "ropewalk": (78, -275, 109, -271, "ropewalk"),
    "cooperage": (112, -275, 122, -268, "cooperage"),
}
PARTY = []                                      # neighbours that share a wall (west one first)
MARKET = (-4, -294, 17, -270)                   # the harbour market, where two warehouses and their yards stood
BOATHOUSE = (95, -312, 103, -303)               # on piles over the water before the warehouse
CRANE_HOLD_DZ = -7.0                            # the crane's hook takes the cog's crates this far out from the gable
CRANE_LANDING = (72, 91)                        # the quay's x where the crane sets them down and its passage: no heaps
# the market's three keepers (their live NPCs: QuestNPCRegistry), each two cells before her stall, facing as it does;
# the stalls stand round the well in a U open to the quay: (npc, stall kind, stall x, z, facing, wares note, x, z)
STALLS = (("stall_crumb", "stall_bakery", -2, -285, "east", "breadwares", -2, -288),
          ("stall_brine", "stall_fish", 14, -285, "west", "brinewares", 14, -288),
          ("stall_tack", "stall_gear", 6, -272, "north", "tackwares", 9, -272))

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


def plan(g):
    """The flat between quay and scarp is level; the High Street's ramp to the gate keeps its own grade; under the
    town's north wall the ground stands as a rock scarp, not as a bank."""
    XI, ZI = land.XI, land.ZI
    road = ndimage.binary_dilation((g.h2 >= 0) & (np.abs(XI - 36) < 13) & (ZI > -275) & (ZI < -240),
                                   structure=np.ones((5, 5), bool))
    near = land.smooth(g.harbour_sd, -18, -8) * (ZI < -236) * (g.water < -900)
    cliff = Y + (P.TOWN_Y - Y) * land.smooth(g.capital_sd, -7.5, -3.0)
    band = (g.capital_sd < -3.0) & (g.capital_sd > -22) & ~road & (near > 0)
    # (round islewalk, Robb at the harbour's west end toward Gullrest: "diese unebenheit smooth gemacht werden. auch
    # die art treppe") the band ended at its outer line, and west of the fish hall the hill stood there over it in a
    # wall of rock four blocks high: there it fades out over its last ten blocks
    near = near * np.where(XI < -40, land.smooth(g.capital_sd, -22.0, -12.0), 1.0)
    g.Hf[band] = (g.Hf * (1 - near) + cliff * near)[band]
    # and no cell there stands more than a block over its neighbours (a ledge of two drew a stair of rock)
    edge = (XI < -40) & (ZI > -282) & (ZI < -244) & (g.harbour_sd > -18) & (g.harbour_sd <= 0) & \
        (g.water < -900) & (g.use == land.FREE)
    for _ in range(6):
        low = ndimage.grey_erosion(g.Hf, size=(3, 3)) + 0.9
        g.Hf = np.where(edge, np.minimum(g.Hf, low), g.Hf)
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


def _open(c, b):
    """The building's doors stand open: goods go in and out, and one sees what is inside."""
    for (x, y, z), st in list(b.open.items()):
        if "_door[" in st and "open=false" in st:
            c.set(x, y, z, st.replace("open=false", "open=true"))


def warehouse(w, t, lot, seed, kind, role="warehouse", sign=None):
    """A warehouse with its gable to the quay: brick with a stepped gable and loading doors, grey stone, or boards
    on fieldstone with a jettied loft. A double door below, standing open, the hoist's beam out of the gable."""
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
    b.role = role
    b.door(wide=2, arch=kind != "boards")
    b.build()
    _open(c, b)
    if kind != "boards":
        _hatch(c, b, st, floors)
    _hoist(c, b, floors, rise=4 if kind != "stone" else 3)
    if sign:
        kit.note(c, "sign", W - 3, 4, D - 1, facing="south", text=sign)
    return b


def customs(w, t, lot):
    """The Customs House: grey ashlar under a tall gabled roof, its gable to the quay, an arched double door standing
    open under the King's crest; before it on the quay the dutiable goods wait by the beam scale."""
    c = lot.canvas(w, t.y)
    W, D = lot.w, lot.d                     # 9 x 15
    b = kit.Building(c, GREY, seed=95, ground=6, storey=5)
    b.role = "customs"
    b.wing(0, 0, W - 1, D - 2, floors=3, stone=3, axis="z", prof="tall")
    b.door(wide=2, arch=True)
    b.build()
    _open(c, b)
    kit.note(c, "crest", (W - 1) // 2, 5, D - 1, face="south", text="king")
    kit.note(c, "sign", W - 2, 4, D - 1, facing="south", text="toll")
    return b


def netloft(w, t, lot):
    """The net loft: a tall store of tarred boards where the fishermen's nets are mended and kept, its loft door
    in the gable under the hoist's beam; the drying green beside it."""
    c = lot.canvas(w, t.y)
    W, D = lot.w, lot.d                     # 11 x 9
    b = kit.Building(c, TAR, seed=93, ground=5, storey=4)
    b.role = "net_loft"
    b.wing(0, 0, W - 1, D - 2, floors=3, stone=1, axis="z", prof="steep", jetty={"south": 1})
    b.door(wide=2)
    b.build()
    _open(c, b)
    _hoist(c, b, 3, rise=3)
    return b


def sailloft(w, t, lot):
    """The sail loft: a long light-boarded loft over a stone ground floor, big enough to lay a sail out on its
    floor; the sail in hand lies spread on the green beside it."""
    c = lot.canvas(w, t.y)
    W, D = lot.w, lot.d                     # 11 x 9
    b = kit.Building(c, BOARD.but(roof=kit.SLATE), seed=94, ground=5, storey=4)
    b.role = "workshop:sailmaker"
    b.wing(0, 0, W - 1, D - 2, floors=3, stone=1, axis="x", prof="tall")
    b.door(wide=2)
    b.dormer(at=(W - 1) // 2, width=3, height=3)
    b.build()
    _open(c, b)
    return b


def lodging(w, t, lot):
    """The sailors' lodging: beds by the week for crews ashore, three storeys over the Ropewalk, its benches
    before the door."""
    c = lot.canvas(w, t.y)
    W, D = lot.w, lot.d                     # 13 x 9
    b = kit.Building(c, kit.STYLES["merchant"].but(roof=kit.SHINGLE), seed=96, ground=5, storey=4)
    b.role = "inn"
    b.wing(0, 0, W - 1, D - 2, floors=3, stone=1, axis="x", prof="tall", jetty={"south": 1})
    b.door()
    b.dormer(at=3).dormer(at=W - 4)
    b.chimney(2, 3, rise=3).chimney(W - 3, 3, rise=3)
    b.build()
    return b


def cooperage(w, t, lot):
    """The cooperage: a low workshop of fieldstone and boards whose wide door stands open on its yard, where the
    casks are raised, hooped and stacked."""
    c = lot.canvas(w, t.y)
    W, D = lot.w, lot.d                     # 11 x 8
    b = kit.Building(c, kit.STYLES["craft"], seed=97, ground=5, storey=4)
    b.role = "workshop:cooper"
    b.wing(0, 0, W - 1, D - 2, floors=2, stone=1, axis="x", prof="plain")
    b.door(wide=2)
    b.chimney(2, 2, rise=2)
    b.build()
    _open(c, b)
    return b


def ropewalk(w, lot):
    """The ropewalk that named the street: a long open shed under the scarp, boarded at its back and its ends,
    open to the street between posts; the jack at its west end turns the strands that run over the stakes the
    whole length of the walk."""
    x1, z1, x2, z2 = lot.x1, lot.z1, lot.x2, lot.z2                     # 78..109 x -275..-271: z1 the street side
    c = Canvas(w, 0, 0, 0)
    walk = Mix([("coarse_dirt", 3), ("packed_mud", 1.5), ("gravel", 1)], scale=2.0, seed=541)
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            mix_set(c, x, Y, z, walk)
            for y in range(Y + 1, Y + 9):
                w.set(x, y, z, "air")
    for x in range(x1, x2 + 1):
        post = (x - x1) % 3 == 0 or x == x2
        w.set(x, Y + 1, z2, "cobblestone" if x % 4 else "mossy_cobblestone")
        for y in (Y + 2, Y + 3):
            w.set(x, y, z2, "dark_oak_log[axis=y]" if post else "spruce_planks")
        w.set(x, Y + 4, z2, "dark_oak_log[axis=x]")
        if (x - x1) % 6 == 0 or x == x2:
            for y in range(Y + 1, Y + 4):
                w.set(x, y, z1, "dark_oak_log[axis=y]")
        w.set(x, Y + 4, z1, "dark_oak_log[axis=x]")
    for x in (x1, x2):                                                  # the ends: boarded
        for z in range(z1 + 1, z2):
            w.set(x, Y + 1, z, "cobblestone")
            for y in (Y + 2, Y + 3):
                w.set(x, y, z, "spruce_planks")
            w.set(x, Y + 4, z, "dark_oak_log[axis=z]")
    # the roof: a gable along the walk, shingles, the eaves over the street's last row and the scarp's foot
    rows = ((z1 - 1, Y + 4, "south"), (z1, Y + 5, "south"), (z1 + 1, Y + 6, "south"), (z1 + 2, Y + 7, None),
            (z1 + 3, Y + 6, "north"), (z1 + 4, Y + 5, "north"), (z1 + 5, Y + 4, "north"))
    for x in range(x1 - 1, x2 + 2):
        for (z, y, f) in rows:
            if f is None:
                w.set(x, y - 1, z, "spruce_planks")
                w.set(x, y, z, slab("spruce"))
            elif w.is_air(x, y, z) or w.name(x, y, z) in ("short_grass", "tall_grass"):
                w.set(x, y, z, stair("spruce", f))
        if x in (x1, x2):                                               # the gable ends, boarded
            for (z, y, f) in rows[1:-1]:
                for yy in range(Y + 5, y):
                    w.set(x, yy, z, "spruce_planks")
    zm = z1 + 2
    kit.note(c, "ropejack", x1 + 2, Y + 1, zm, face="east")
    for x in range(x1 + 4, x2 - 2, 3):
        kit.note(c, "ropestake", x, Y + 1, zm, face="east")
    kit.lamp(c, x1 + 9, Y + 3, z2 - 1, "wall", back="south")
    kit.lamp(c, x2 - 9, Y + 3, z2 - 1, "wall", back="south")


def boathouse(w, box):
    """The boathouse on piles over the water before the warehouse: a slip of open water between two landing
    stages, boarded sides, a shingled roof, its water gate to the bay; a boat lies inside, her oars in the rack."""
    x1, z1, x2, z2 = box                                                # z2: the quay's side, z1: the water gate
    c = Canvas(w, 0, 0, 0)
    mx = (x1 + x2) // 2
    for z in range(z1, z2 + 1):
        for x in range(x1, x2 + 1):
            for y in range(Y + 1, Y + 11):
                if not w.is_air(x, y, z):
                    w.set(x, y, z, "air")
            if x <= x1 + 1 or x >= x2 - 1:                              # the landing stages
                mix_set(c, x, Y, z, DECK)
                if x in (x1, x2) and ((z - z1) % 3 == 0 or z == z2):
                    for y in range(bed_y(w, x, z), Y):
                        w.set(x, y, z, "dark_oak_log[axis=y]")
                elif w.name(x, Y - 1, z) in ("air", "water"):
                    w.set(x, Y - 1, z, "spruce_log[axis=z]")
            else:
                for y in range(SEA + 1, Y + 1):
                    w.set(x, y, z, "air")
    for z in range(z1, z2 + 1):                                         # the sides: posts and boards
        post = (z - z1) % 3 == 0 or z == z2
        for x in (x1, x2):
            for y in range(Y + 1, Y + 5):
                w.set(x, y, z, "dark_oak_log[axis=y]" if post else
                      ("spruce_planks" if y != Y + 3 or (z - z1) % 3 != 2 else "spruce_trapdoor[facing=%s,half=top,open=true]" % ("west" if x == x1 else "east")))
            w.set(x, Y + 5, z, "dark_oak_log[axis=z]")
    for x in range(x1, x2 + 1):                                         # the water gate and the quay's opening
        for z in (z1, z2):
            w.set(x, Y + 5, z, "dark_oak_log[axis=x]")
    for k in range(0, (x2 - x1) // 2 + 2):                              # the roof: a gable along the slip
        xl, xr, y = x1 - 1 + k, x2 + 1 - k, Y + 5 + k
        for z in range(z1 - 1, z2 + 1):
            if xl < xr:
                w.set(xl, y, z, stair("spruce", "east"))
                w.set(xr, y, z, stair("spruce", "west"))
            elif xl == xr:
                w.set(xl, y, z, slab("spruce"))
                w.set(xl, y - 1, z, "spruce_planks")
        for z in (z1, z2):                                              # the gables, boarded
            for x in range(xl + 1, xr):
                if x1 <= x <= x2:
                    w.set(x, y, z, "spruce_planks")
    kit.note(c, "mooredboat", mx, SEA + 1, (z1 + z2) // 2, face="north")
    kit.note(c, "oarrack", x1 + 1, Y + 1, z2 - 2, face="east")
    kit.lamp(c, x2 - 1, Y + 3, (z1 + z2) // 2, "wall", back="east")
    w.marks["boathouse"] = [mx + 0.5, Y + 1.0, z2 + 0.5]


def fishhall(w, t, lot):
    """The fish hall: a roof on posts, open on all sides, its eaves low to the quay."""
    c = lot.canvas(w, t.y)
    W, D = lot.w, lot.d                     # 15 x 11
    st = BOARD.but(roof=kit.SHINGLE)
    b = kit.Building(c, st, seed=81, ground=5, storey=4, lit=False)
    b.role = "fish_hall"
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
    b.role = "office"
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
    b.role = "tavern"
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
    b.role = "shipwright"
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
    its crane's slewing head on the north gable's peak. Carts pass through; the load goes up from the lighter below
    and the cog's hold and comes down on the quay west of the house (scenes.py "cog")."""
    c = lot.canvas(w, t.y)
    W, D = lot.w, lot.d                     # 11 x 8: local z = D - 1 is the quay's edge, beyond it the water
    G, ST = 7, 5
    st = HANSA.but(roof=kit.SLATE, plaster=kit.BOARDS, frame="dark_oak", wood="dark_oak")
    b = kit.Building(c, st, seed=89, ground=G, storey=ST, lit=False)
    b.role = "crane"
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
    # the crane's head (round islewalk; Robb, 2026-12-18: the rope swung sideways "by magic", he wants a crane that
    # really turns, on the house's roof or its ledge): the fixed jib under the gable is gone. A slewing head stands on
    # the north gable's peak, a prop (walk_props.crane_head) the scene "cog" turns between the cog's hold and the
    # quay; its hook hangs straight down from the sheave (scenes.py, SCENES.md). At rest it looks over the berth.
    mx, gz = W // 2, D                                                  # the ridge's line; the gable wall's row
    ry = b.fy(4)
    while c.name(mx, ry + 1, gz) != "air" and ry < b.fy(4) + 24:
        ry += 1
    kit.note(c, "cranehead", mx, ry, gz, hold_dz=CRANE_HOLD_DZ)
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
        if x % 7 == 0 and not (PIER[0] - 1 <= x <= PIER[2] + 1) and not (FISH_JETTY[0] - 1 <= x <= FISH_JETTY[2] + 1) \
                and not (BOATHOUSE[0] - 1 <= x <= BOATHOUSE[2] + 1):
            for y in range(low, Y + 1):                                 # a fender pile against the wall
                w.set(x, y, EDGE_Z - 1, "dark_oak_log[axis=y]")
            if x % 14 == 0 and not (PLOTS["crane"][0] <= x <= PLOTS["crane"][2]):     # not in the crane house's wall
                kit.note(c, "bollard", x, Y + 1, EDGE_Z)
    for x in (10, 60, 110):                                             # ladders down to the boats
        for y in range(SEA - 1, Y + 1):
            w.set(x, y, EDGE_Z - 1, "ladder[facing=north]")
    for x in range(x1 + 4, x2, 13):
        if not (SQUARE[0] <= x <= SQUARE[2]) and not (PLOTS["crane"][0] - 2 <= x <= PLOTS["crane"][2] + 2) \
                and not (SLIP_X[0] <= x <= SLIP_X[1]):                    # the slip stays clear (the scene's boat)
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
    # the ramp's foot (round islelife): its first row stood one and a half blocks above Anker Square, a wall for
    # anyone walking up from the quay; it now runs out onto the square in half steps between the last piers
    for ix in np.flatnonzero(road.any(axis=0)):
        iz = int(np.flatnonzero(road[:, ix]).min())                     # the row nearest the quay
        h2, x, z = int(g.h2[iz, ix]), int(ix) + P.X0, iz + P.Z0
        for k in range(1, h2 - 2 * Y):                                  # down to half a step above the quay
            zz, hh = z - k, h2 - k
            if not w.inside(x, Y, zz) or w.is_air(x, Y, zz) or not all(w.is_air(x, y, zz) for y in range(Y + 1, Y + 4)):
                break
            if cap is not None and cap.get(x, zz) in (T.KEEP, T.WALL):
                break
            y = hh // 2
            mix_set(c, x, y, zz, PAVE["main"])
            if hh % 2:
                w.set(x, y + 1, zz, "stone_brick_slab[type=bottom]" if hash01(x, 0, zz, 77) < 0.6 else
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
    """The lamplighter's round: four of the quay's own lamps, by name; a lamp one lights by hand from the cobbles (a
    post or a wall lamp: the hanging one under the shipwright's shed roof is no street lamp)."""
    spots = {"square": (40, -287), "pier": (40, PIER[1] + 4), "fish": (-37, -296), "yard": (112, -296)}
    lamps = getattr(w, "lamps", [])
    for name, (x, z) in spots.items():
        best = min(lamps, key=lambda l: (l.get("kind") == "hang", (l["x"] - x) ** 2 + (l["z"] - z) ** 2),
                   default=None)
        if best is not None and (best["x"] - x) ** 2 + (best["z"] - z) ** 2 < 24 ** 2:
            w.marks["lamp_round_" + name] = [best["x"], best["y"], best["z"]]


def dressing(w, c0, log=print):
    """Anker Square and the quay, dressed (all props but the anchor's plinth): the old bower anchor of the first
    ship set up as the square's monument, the town's standards where the square meets the quay, the Tarred Gull's
    tables out under its west wall, what was landed today along the quay's edge, and before every working house
    what it works with."""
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
    for x in (30, 50):                                                  # (the west one clear of the harbourmaster's talk)
        kit.note(c0, "banner_pole", x, Y + 1, -295 if x == 30 else -294, text="town", face="north")
    # the square: the tavern's two tables and its casks on the east side, nets and racks drying along the west
    # wall, two benches that look past the anchor out to sea
    for (key, x, z, kw) in (
            ("aletable", 49, -290, dict(face="west")), ("aletable", 49, -285, dict(face="west")),
            ("cask", 52, -292, dict(face="west")), ("barrels", 51, -281, dict(face="north")),
            ("netrack", 28, -287, dict(face="east")), ("fishrack", 28, -284, dict(face="east")),
            ("cask", 28, -282, dict(face="east")), ("ropecoil", 29, -281, dict(face="east")),
            ("bench", 35, -287, dict(face="north")), ("bench", 45, -287, dict(face="north"))):
        kit.note(c0, key, x, Y + 1, z, **kw)
    # before the working houses of the front row: the chandler's oars and line, the merchant's sacks on their
    # cart, the dutiable goods at the Customs House's scale, the warehouse's cases
    for (key, x, z, kw) in (
            ("oarrack", -18, -294, dict(face="north")), ("ropecoil", -23, -295, dict(face="north")),
            ("cask", -20, -295, dict(face="north")),
            ("handcart", -12, -296, dict(face="north")), ("sacks", -14, -294, dict(face="north")),
            ("scale", 69, -296, dict(face="north")), ("crates", 73, -295, dict(face="north")),
            ("sacks", 75, -296, dict(face="north")),
            ("crates", 99, -295, dict(face="north")), ("sacks", 102, -296, dict(face="north"))):
        kit.note(c0, key, x, Y + 1, z, **kw)
    # what was landed today, in heaps on the quay (Robb, 2026-12-18, "wieso sind alle props so unrealistisch clean in
    # 1 linie ? wir haben nen ganzen pier"): not one row at the edge but clusters of unequal size and gaps, lying
    # across the quay's depth (its edge to the houses' fronts), each piece turned its own way, with bare stretches
    # between, and the arrival pier carrying its own goods where the ferry lands
    kinds = ("crates", "barrels", "cask", "sacks", "ropecoil", "baskets", "case", "netrack", "fishrack")
    faces = ("north", "south", "east", "west")
    x = QUAY[0] + 4
    k = 0
    while x < QUAY[2] - 4:
        x += 4 + int(hash01(x, 3, 7, 9133) * 8)                          # gaps of four to eleven blocks
        if 32 <= x <= 48 or BOATHOUSE[0] - 2 <= x <= BOATHOUSE[2] + 2:  # the pier's mouth, the boathouse's door
            continue
        if SLIP_X[0] - 3 <= x <= SLIP_X[1] + 2:                          # the slip (the scene's boat slides off it)
            continue
        if CRANE_LANDING[0] - 2 <= x <= CRANE_LANDING[1]:                # the crane's landing and its gate's passage
            continue
        k += 1
        if hash01(x, k, 5, 9134) < 0.15:                                 # a bare stretch
            continue
        count = 2 + int(hash01(x, k, 6, 9135) * 3.0)                     # two to four pieces
        edge = hash01(x, k, 7, 9136) < 0.45                              # by the edge, else further in
        for j in range(count):
            key = kinds[int(hash01(x, k + j, 8, 9137) * len(kinds)) % len(kinds)]
            px = x + int(hash01(x, k + j, 9, 9138) * 5) - 2 + j
            pz = (-301 if edge else -299) + int(hash01(x, k + j, 10, 9139) * 4) - (1 if j % 2 else 0)
            pz = max(-301, min(-297, pz))
            face = faces[int(hash01(x, k + j, 11, 9140) * 4) % 4]
            if streetlife.apart(w, px, pz, 1):
                kit.note(c0, key, px, Y + 1, pz, face=face, optional=True)
    # the arrival pier: goods along its two sides in groups, the middle three planks kept free for whoever lands
    z = PIER[1] + 5
    side = 0
    while z < PIER[3] - 4:
        side += 1
        x0 = PIER[0] + 1 if side % 2 == 0 else PIER[2] - 1                # the first or the last inner plank
        count = 2 + int(hash01(z, side, 12, 9141) * 2.0)
        for j in range(count):
            key = kinds[int(hash01(z, side + j, 13, 9142) * len(kinds)) % len(kinds)]
            px = x0 + (int(hash01(z, side + j, 14, 9143) * 2) if side % 2 == 0 else -int(hash01(z, side + j, 14, 9143) * 2))
            pz = z + j * (1 + int(hash01(z, j, 15, 9144) * 2))
            if pz >= PIER[3] - 2:
                continue
            face = ("east" if px < 40 else "west") if hash01(z, side + j, 16, 9145) < 0.6 else faces[int(hash01(z, j, 17, 9146) * 4) % 4]
            if streetlife.apart(w, px, pz, 1):
                kit.note(c0, key, px, Y + 1, pz, face=face, optional=True)
        z += 3 + int(hash01(z, side, 18, 9147) * 4)                      # three to six planks to the next group
    streetlife.dress(w, BOX, Y, share=0.06, log=log, name="anker", table="harbour", trades=0.3, busy=True)


def market(w, c0):
    """The harbour market where two warehouses stood: a U of stalls round the well, open to the quay. Crumb's bread
    on the west side and Sela's brine and salt on the east face each other across it, Tack's ship's gear closes it
    at the far end by the sail loft; each keeper stands two cells before her stall and faces as it does, her wares
    beside it, so that the trade reads from the quay."""
    for i, (npc, kind, x, z, face, wares, wx, wz) in enumerate(STALLS):
        dx, dz = kit.DIRS[face]
        kit.note(c0, "stall", x, Y + 1, z, n=i, facing=face, kind=kind)
        kit.note(c0, "stage", x + 2 * dx, Y + 1, z + 2 * dz, name=npc, facing=face)
        kit.note(c0, wares, wx, Y + 1, wz, face=face)
    kit.note(c0, "well", 6, Y + 1, -281)
    for (key, x, z, kw) in (("handcart", 3, -291, dict(face="east")), ("crates", -2, -282, dict(face="east")),
                            ("baskets", 15, -282, dict(face="west")), ("sacks", 16, -290, dict(face="west")),
                            ("barrels", 2, -272, dict(face="north"))):
        kit.note(c0, key, x, Y + 1, z, optional=True, **kw)
    kit.lamp(c0, 0, Y + 1, -292, "post")                                # two at the market's mouth, one at its end
    kit.lamp(c0, 12, Y + 1, -292, "post")
    kit.lamp(c0, -3, Y + 1, -276, "post")
    w.marks["harbour_market"] = [6.5, Y + 1.0, -284.5]


def greens(w, c0):
    """The greens where houses stood: the drying green by the net loft, the green under the Belvedere that keeps
    its view open, the cooper's yard, the shipwright's timber yard; a fruit tree and a bench or two."""
    rng = Rng(9131)
    for (key, x, z, kw) in (
            ("netpoles", -40, -271, dict(face="north")), ("netrack", -34, -267, dict(face="north")),
            ("fishrack", -44, -267, dict(face="east")), ("baskets", -37, -265, dict(face="north")),
            ("sailspread", -1, -271, dict(face="north")),
            ("bench", 15, -272, dict(face="north")),
            ("bench", 55, -271, dict(face="north")), ("bench", 59, -271, dict(face="north")),
            ("cooperwork", 125, -271, dict(face="west")), ("barrels", 126, -274, dict(face="west")),
            ("cask", 124, -268, dict(face="west")),
            ("ropecoil", 81, -272, dict(face="east")), ("sacks", 106, -274, dict(face="east")),
            # the shipwright's yard beside his shed: the planking stacked, a log for the keel on its carriage
            ("timberstack", 126, -290, dict(face="east")), ("timberstack", 126, -286, dict(face="east")),
            ("logcarriage", 132, -288, dict(face="north")), ("workbench", 124, -282, dict(face="north")),
            ("sawdust", 129, -283, dict(face="north"))):
        kit.note(c0, key, x, Y + 1, z, **kw)
    for (x, z, kind) in ((15, -268, "apple"), (57, -266, "pear"), (-44, -263, "plum")):
        flora.small_tree(w, x, Y + 1, z, rng, kind)


def boats(w, c0):
    """Boats lying at the quay's steps and by the fish jetty; the lighter under the Great Crane's hook."""
    for (x, z, face, turn) in ((10, -305, "east", 4), (60, -305, "west", -6), (110, -305, "east", 8),
                               (-43, -309, "north", 6), (-35, -308, "south", -4)):
        kit.note(c0, "mooredboat", x, SEA + 1, z, face=face, turn=turn)
    kit.note(c0, "lighter", 83, SEA + 1, -310, face="east")              # under the crane's hook at rest


# ------------------------------------------------------------------------------------------------ the build
def build(w, g, log=print):
    t = T.Town("anker", BOX, Y, seed=91)
    XI, ZI = _sub(g, land.XI), _sub(g, land.ZI)
    flat = (_sub(g, g.harbour_sd) > 1.5) & (_sub(g, g.water) < -900) & (_sub(g, g.capital_sd) < -9.5)
    ramp = (np.abs(XI - 36) < 13) & (ZI > -275)
    t.use[~flat | ramp] = T.OUT
    t.square(*QUAY)
    t.square(*SQUARE)
    t.square(*CRANE_YARD)
    t.square(*MARKET)
    t.street(ROPEWALK, 4, rank=2)
    t.use[(t.use == T.STREET) & (~flat | ramp)] = T.OUT
    plots = {}
    for name, (x1, z1, x2, z2, kind) in PLOTS.items():
        plots[name] = t.reserve(x1, z1, x2, z2, kind=kind, face="north")
    for a, b in PARTY:
        plots[a].party.add("east")
        plots[b].party.add("west")
    t.open_sides()
    t.yards()
    t.pave(w, PAVE)
    c0 = Canvas(w, 0, 0, 0)
    for name, lot in plots.items():
        for x in range(lot.x1, lot.x2 + 1):
            for z in range(lot.z1, lot.z2 + 1):
                mix_set(c0, x, Y, z, PAVE["fore"])
    # every house of the harbour is for something, and says so (kit.Building.role; interiors.py furnishes by it)
    built = [warehouse(w, t, plots["chandlery"], seed=101, kind="brick", role="chandlery", sign="chandler"),
             warehouse(w, t, plots["store"], seed=103, kind="boards"),
             warehouse(w, t, plots["warehouse"], seed=104, kind="brick"),
             fishhall(w, t, plots["fishhall"]), master(w, t, plots["master"]), tavern(w, t, plots["tavern"]),
             customs(w, t, plots["customs"]), shed(w, t, plots["shed"]), crane(w, t, plots["crane"]),
             netloft(w, t, plots["netloft"]), sailloft(w, t, plots["sailloft"]), lodging(w, t, plots["lodging"]),
             cooperage(w, t, plots["cooperage"])]
    ropewalk(w, plots["ropewalk"])
    quay(w, t)
    pier(w, PIER, Y)
    pier(w, FISH_JETTY, Y - 1, posts=5)
    for x in range(FISH_JETTY[0], FISH_JETTY[2] + 1):                   # one step down from the quay to the jetty
        w.set(x, Y, EDGE_Z, stair("stone_brick", "south"))
    boathouse(w, BOATHOUSE)
    log("anker: %d buildings (%s), the ropewalk and the boathouse" % (
        len(built), ", ".join(b.role for b in built)))
    # the slip stays clear (round islelife): the scene "slip" builds a smack on it over six days and launches her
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
    market(w, c0)
    greens(w, c0)
    boats(w, c0)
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
