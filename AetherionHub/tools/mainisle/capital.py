"""Lullvane, the capital: a walled town on its terrace above Anker Harbour.

The plan: the High Street comes up from the harbour through the Harbour Gate, runs to Ledger's Court (the heart:
Miss Ledger's desk before Ledger Hall and its bell tower) and leaves by the South Gate; the Farm Road and the Timber
Road leave the court west and east through their gates. A ring of four streets lies half way to the wall, lanes cut
the blocks, the market opens inside the Harbour Gate. Special buildings take their plots first; every other street
front is set with houses by town.frontage().
"""
import math
import os

import numpy as np
from scipy import ndimage

import kit
import land
import plan as P
import civic
import ramparts
import town as T
from build import Canvas, Mix, mix_set, stair, slab
from noise import Rng

Y = P.TOWN_Y
BOX = (-96, -272, 127, -49)

MAIN = [
    ("High Street", [(32, -243), (32, -173)], 7),
    ("South Street", [(20, -135), (20, -76)], 7),
    ("Farm Road", [(13, -139), (-67, -139)], 5),
    ("Timber Road", [(51, -159), (100, -159)], 5),
]
STREETS = [
    ("Chandlers' Row", [(-44, -214), (28, -214)], 5),
    ("Coopers' Lane", [(-44, -214), (-44, -102)], 5),
    ("Lantern Walk", [(-44, -102), (72, -102)], 5),
    ("Guild Street", [(72, -102), (72, -214)], 5),
]
LANES = [
    ("Bell Lane", [(-42, -190), (28, -190)], 3),
    ("Scribes' Lane", [(36, -190), (69, -190)], 3),
    ("Hall Lane", [(-20, -188), (-20, -142)], 3),
    ("Smith Lane", [(24, -120), (69, -120)], 3),
    ("Tanners' Lane", [(-42, -120), (16, -120)], 3),
]
COURT = P.COURT
MARKET = (36, -240, 74, -216)

# plots of the special buildings: name -> (x1, z1, x2, z2, the way its front looks)
PLOTS = {
    "hall": (-16, -176, 12, -144, "east"),
    "exchange": (14, -186, 28, -173, "south"),
    "counting": (36, -186, 50, -173, "south"),
    "casino": (24, -135, 50, -122, "north"),
    "library": (51, -156, 69, -136, "west"),
    "store": (1, -136, 16, -123, "east"),
    "inn": (9, -241, 28, -223, "east"),
    "forge": (26, -99, 44, -79, "west"),
}

PAVE = {
    "main": Mix([("stone_bricks", 4), ("andesite", 3), ("polished_andesite", 1.2), ("cobblestone", 1.6),
                 ("cracked_stone_bricks", 0.5)], scale=2.4, seed=401),
    "kerb": Mix([("cobblestone", 4), ("andesite", 1.5), ("mossy_cobblestone", 0.8)], scale=2.0, seed=403),
    "street": Mix([("cobblestone", 3.5), ("andesite", 3), ("stone_bricks", 1.5), ("mossy_cobblestone", 0.4)], scale=2.2,
                  seed=405),
    # inside the walls nothing is bare earth: lanes and the strips before the houses are set stone as well
    "lane": Mix([("cobblestone", 3), ("andesite", 2), ("stone_bricks", 0.7), ("mossy_cobblestone", 0.5)], scale=2.0,
                seed=407),
    "square": Mix([("stone_bricks", 5), ("polished_andesite", 2.2), ("andesite", 2), ("cracked_stone_bricks", 0.4)],
                  scale=2.8, seed=409),
    "edge": Mix([("polished_andesite", 3), ("stone_bricks", 2)], scale=2.0, seed=411),
    "fore": Mix([("cobblestone", 3), ("andesite", 2), ("stone_bricks", 1), ("polished_andesite", 0.5)], scale=2.0,
                seed=413),
    "yard": Mix([("grass_block", 1)], seed=415),
}

S = kit.STYLES
PALETTE = [
    (S["redwood"], 3.0),                                                  # stone, cream, red tile
    (S["merchant"], 2.0),                                                 # brick, cream, red tile
    (S["burgher"].but(roof=kit.REDTILE), 1.6),                            # stone, white, red tile
    (S["burgher"], 2.2),                                                  # stone, white, slate
    (S["redwood"].but(roof=kit.SLATE, plaster=kit.SAND), 0.8),            # ochre under slate
    (S["craft"], 1.4),                                                    # fieldstone, white, shingle
    (S["merchant"].but(plaster=kit.WHITE, roof=kit.SHINGLE), 0.8),
]


FOUNTAIN = (32, -154)
ORCHARD = (-70, -240, -46, -222)
MARKET_CROSS = (55, -225)

LIGHT = Mix([("smooth_stone", 3), ("polished_andesite", 2.4), ("polished_diorite", 0.9)], scale=1.6, seed=421)
DARK = Mix([("polished_deepslate", 3), ("deepslate_tiles", 1.4), ("cobbled_deepslate", 0.5)], scale=1.5, seed=423)
FIELD_A = Mix([("stone_bricks", 5), ("andesite", 2), ("cracked_stone_bricks", 0.5), ("cobblestone", 0.8)],
              scale=2.2, seed=425)
FIELD_B = Mix([("andesite", 4), ("polished_andesite", 2.5), ("stone_bricks", 1.2), ("cobblestone", 0.8)],
              scale=2.2, seed=427)
BASIN = Mix([("polished_tuff", 3), ("tuff_bricks", 2), ("chiseled_tuff_bricks", 0.3)], scale=1.5, seed=429)


def court(w, t):
    """Ledger's Court: a compass of dark lines in the paving round the Bellwater Fountain: a wide basin on a
    step, a chalice above it that overflows on four sides."""
    x1, z1, x2, z2 = COURT
    fx, fz = FOUNTAIN
    y = t.y
    c = Canvas(w, 0, 0, 0)
    R1, R2 = 9.5, 15.5
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            dx, dz = x - fx, z - fz
            d = math.hypot(dx, dz)
            e = min(x - x1, x2 - x, z - z1, z2 - z)                     # cells from the square's edge
            a = math.degrees(math.atan2(dz, dx)) % 45.0
            off = min(a, 45.0 - a)                                      # degrees from the nearest spoke
            lat = d * math.sin(math.radians(off))                       # blocks from the spoke's line
            if d <= R1 - 0.5:
                m = LIGHT
            elif abs(d - R1) <= 0.5 or abs(d - R2) <= 0.5:
                m = DARK
            elif d < R2 and lat <= 0.5:
                m = DARK
            elif d < R2:
                m = FIELD_A if int((math.degrees(math.atan2(dz, dx)) % 360.0) // 45) % 2 else FIELD_B
            elif e == 2:
                m = DARK
            elif e < 2:
                m = PAVE["edge"]
            else:
                m = PAVE["square"]
            mix_set(c, x, y, z, m)
    # the basin
    for dx in range(-7, 8):
        for dz in range(-7, 8):
            d = math.hypot(dx, dz)
            x, z = fx + dx, fz + dz
            if d <= 4.6:
                mix_set(c, x, y, z, BASIN)
                w.set(x, y + 1, z, "water")
            elif d <= 5.7:
                w.set(x, y, z, "polished_tuff")
                w.set(x, y + 1, z, "polished_tuff")
            elif d <= 6.6:
                w.set(x, y, z, "polished_andesite")
                if abs(abs(dx) - abs(dz)) >= 2:
                    face = ("east" if dx < 0 else "west") if abs(dx) > abs(dz) else ("south" if dz < 0 else "north")
                    w.set(x, y + 1, z, stair("stone_brick", face))
                else:
                    w.set(x, y + 1, z, slab("stone_brick"))
    # the chalice: a stem, a bowl that flares, the spindle above it
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            if abs(dx) + abs(dz) <= 1:
                for yy in (1, 2, 3):
                    w.set(fx + dx, y + yy, fz + dz, "chiseled_tuff_bricks" if (yy == 2 and (dx or dz)) else
                          "polished_tuff")
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            x, z = fx + dx, fz + dz
            m = max(abs(dx), abs(dz))
            if abs(dx) == 2 and abs(dz) == 2:
                continue
            if m <= 1:
                w.set(x, y + 4, z, "polished_tuff")
                if dx or dz:
                    w.set(x, y + 5, z, "water")
            else:
                face = ("west" if dx > 0 else "east") if abs(dx) == 2 else ("north" if dz > 0 else "south")
                w.set(x, y + 4, z, stair("polished_tuff", face, top=True))
                w.set(x, y + 5, z, stair("polished_tuff", face))
    for d, (dx, dz) in kit.DIRS.items():                                # four lips: the bowl runs over
        w.set(fx + 2 * dx, y + 5, fz + 2 * dz, "water[level=1]")
        w.set(fx + 3 * dx, y + 5, fz + 3 * dz, "water[level=2]")
        for yy in (2, 3, 4):
            w.set(fx + 3 * dx, y + yy, fz + 3 * dz, "water[level=8]")
    for yy in (5, 6, 7):
        w.set(fx, y + yy, fz, "polished_tuff" if yy < 7 else "chiseled_tuff_bricks")
    for d, (dx, dz) in kit.DIRS.items():
        w.set(fx + dx, y + 7, fz + dz, stair("polished_tuff", kit.OPP[d], top=True))
    w.set(fx, y + 8, fz, "tuff_brick_wall")
    w.set(fx, y + 9, fz, "tuff_brick_wall")
    kit.lamp(c, fx, y + 10, fz, "post")
    # four lamp posts stand on the rim's corners, benches between them (props)
    for sx in (-1, 1):
        for sz in (-1, 1):
            x, z = fx + 4 * sx, fz + 4 * sz
            w.set(x, y + 1, z, "polished_tuff")
            w.set(x, y + 2, z, "tuff_brick_wall")
            kit.lamp(c, x, y + 3, z, "post")
    for d, (dx, dz) in kit.DIRS.items():
        kit.note(c, "bench", fx + 8 * dx, y + 1, fz + 8 * dz, facing=d)


def market(w, t):
    """Anchor Market: the market cross on its steps; the stalls are props (their places are noted)."""
    mx, mz = MARKET_CROSS
    y = t.y
    for r, yy in ((2, 1), (1, 2)):
        for dx in range(-r, r + 1):
            for dz in range(-r, r + 1):
                edge = max(abs(dx), abs(dz)) == r
                if edge and abs(dx) == abs(dz):
                    w.set(mx + dx, y + yy, mz + dz, slab("stone_brick"))
                elif edge:
                    face = ("east" if dx < 0 else "west") if abs(dx) == r else ("south" if dz < 0 else "north")
                    w.set(mx + dx, y + yy, mz + dz, stair("stone_brick", face))
                else:
                    w.set(mx + dx, y + yy, mz + dz, "stone_bricks")
    for yy in range(y + 3, y + 8):
        w.set(mx, yy, mz, "polished_tuff" if yy < y + 7 else "chiseled_tuff_bricks")
    w.set(mx, y + 8, mz, "stone_brick_wall")
    for dx in (-1, 1):
        w.set(mx + dx, y + 7, mz, stair("stone_brick", "west" if dx > 0 else "east", top=True))
    c = Canvas(w, 0, 0, 0)
    x1, z1, x2, z2 = MARKET
    import flora
    rng = Rng(7711)
    for tx in (41, 55, 69):                                             # three limes in the market's north row
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                w.set(tx + dx, y, -237 + dz, "coarse_dirt" if (dx == 0 and dz == 0) else
                      ("polished_andesite" if dx == 0 or dz == 0 else "stone_bricks"))
        flora.small_tree(w, tx, y + 1, -237, rng, "plum", size=1.25)
    keeper = {(48, -230): "trader", (62, -230): "gear_trader"}          # two stalls have their trader before them
    for i, (sx, sz) in enumerate([(42, -230), (48, -221), (62, -221), (68, -230), (42, -221), (68, -221),
                                  (48, -230), (62, -230)]):
        kit.note(c, "stall", sx, y + 1, sz, n=i, facing="south" if sz < mz else "north",
                 npc=keeper.get((sx, sz)))


# the people of the town who have no house of their own: npc id, x, z, the way they look, what stands with them
CAST = [
    ("bench_cynic", 32, -162, "north", [("sit", 0, 0)]),                    # his bench: the fountain's north one
    ("liquidator", 15, -148, "east", [("crystaldesk", -2, 0)]),             # the Crystal Desk at the bell tower's foot
    ("isle_clerk", -5, -150, "south", [("registrydesk", 0, -2), ("noticeboard", 4, -2)]),   # the hall's south yard
    ("trader", 48, -228, "south", []),
    ("gear_trader", 62, -228, "south", []),
    ("lost_tourist", 55, -218, "north", []),                                # under the market cross, map in hand
    ("bookie", 30, -121, "south", [("oddsboard", -4, 0)]),                  # behind the casino, in Smith Lane
    ("fence", -26, -123, "south", [("fencecrates", 4, 0)]),                 # a back door in Tanners' Lane
]


def cast(w, t):
    c = Canvas(w, 0, 0, 0)
    y = t.y
    for name, x, z, face, things in CAST:
        kit.note(c, "stage", x, y + 1, z, name=name, facing=face)
        for key, dx, dz in things:
            if key != "sit":
                kit.note(c, key, x + dx, y + 1, z + dz, facing=face)
    w.marks["spawn_capital"] = list(P.SPAWN)
    w.marks["market_cross"] = [MARKET_CROSS[0] + 0.5, y + 1.0, MARKET_CROSS[1] + 3.5]
    w.marks["fountain"] = [FOUNTAIN[0] + 0.5, y + 1.0, FOUNTAIN[1] + 0.5]
    # the hall's bell is one of the island's seven
    for yy in range(y + 20, y + 60):
        if w.name(8, yy, -148) == "bell":
            w.marks["bell_hall"] = [8.5, yy, -147.5]
            break


BLOSSOM = {k: "cherry_leaves" for k in ("pink_wool", "magenta_wool", "white_wool", "pink_terracotta",
                                         "magenta_terracotta", "pink_stained_glass")}


def yards(w, t, rng, log=print):
    """Behind the houses: walls to the street, a gate, garden trees where there is room, flowers."""
    import flora
    from scipy import ndimage
    lib = flora.Library()
    flora.prepare(w)
    flora.guard(w)
    y = t.y
    yard = t.use == T.YARD
    street = np.isin(t.use, (T.STREET, T.SQUARE, T.FORE))
    edge = yard & ndimage.binary_dilation(street, structure=ndimage.generate_binary_structure(2, 1))
    c = Canvas(w, 0, 0, 0)
    # a wall only where a real garden lies behind it: strips are verges
    depth = ndimage.maximum_filter(ndimage.distance_transform_edt(yard), size=9)
    edge &= depth >= 3.5
    lab, n = ndimage.label(edge, structure=np.ones((3, 3), bool))
    for i in range(1, n + 1):
        zs, xs = np.nonzero(lab == i)
        cells = sorted(zip(xs.tolist(), zs.tolist()))
        gate = cells[len(cells) // 2] if len(cells) >= 4 else None
        for (ix, iz) in cells:
            x, z = t.x0 + ix, t.z0 + iz
            if (ix, iz) == gate:
                continue
            mix_set(c, x, y + 1, z, kit.ROUGH)
            w.set(x, y + 2, z, "cobblestone_wall" if (x + z) % 5 else "mossy_cobblestone_wall")
    dist = ndimage.distance_transform_edt(yard)
    placed = []
    trees = 0

    def clear(ix, iz, gap):
        return all(abs(ix - px) + abs(iz - pz) >= gap for px, pz in placed)

    # the orchard in the north-west corner: apples and pears in rows
    ox1, oz1, ox2, oz2 = ORCHARD
    for x in range(ox1, ox2 + 1, 6):
        for z in range(oz1, oz2 + 1, 6):
            ix, iz = x - t.x0 + (1 if ((z - oz1) // 6) % 2 else 0), z - t.z0
            if not (0 <= ix < t.sx and 0 <= iz < t.sz) or dist[iz, ix] < 4.2:
                continue
            flora.small_tree(w, t.x0 + ix, y + 1, t.z0 + iz, rng, "apple" if rng.next() < 0.7 else "pear")
            placed.append((ix, iz))
            trees += 1
    # the gardens: where there is room a grown tree from the packs, else a fruit tree
    cand = np.argwhere(dist >= 4.2)
    order = sorted(cand.tolist(), key=lambda p: -dist[p[0], p[1]] + 2.0 * rng.next())
    for iz, ix in order:
        d = dist[iz, ix]
        big = d >= 7.0 and rng.next() < 0.55
        if not clear(ix, iz, 11 if big else 8):
            continue
        x, z = t.x0 + ix, t.z0 + iz
        if big:
            kind = rng.weighted([("oak", 3), ("birch", 2)])
            tr = lib.pick(kind, rng, 7, 13 if d >= 10 else 10)
            if tr is None or tr.radius + 3.5 > d:
                big = False
            else:
                flora.stamp(w, tr, x, y + 1, z, r=rng.int(0, 3))
        if not big:
            if rng.next() < 0.35:
                continue
            flora.small_tree(w, x, y + 1, z, rng, rng.weighted([("apple", 3), ("pear", 1.5), ("plum", 1.5),
                                                                ("cherry", 1.2), ("bay", 0.8)]),
                             size=1.0 if d >= 5.2 else 0.8)
        placed.append((ix, iz))
        trees += 1
    # flowers in drifts, shrubs by the walls
    gx, gz = np.meshgrid(np.arange(t.x0, t.x0 + yard.shape[1]), np.arange(t.z0, t.z0 + yard.shape[0]))
    drift = land.fbm01(gx, gz, 9, 2, 771)
    zs, xs = np.nonzero(yard & ~edge)
    for iz, ix in zip(zs.tolist(), xs.tolist()):
        x, z = t.x0 + ix, t.z0 + iz
        if not w.is_air(x, y + 1, z) or w.name(x, y, z) != "grass_block":
            continue
        v = drift[iz, ix]
        r = rng.next()
        if v > 0.6 and r < 0.34:
            w.set(x, y + 1, z, rng.pick(["oxeye_daisy", "cornflower", "poppy", "dandelion", "azure_bluet",
                                         "allium", "pink_tulip", "white_tulip"]))
        elif r < 0.10:
            w.set(x, y + 1, z, "short_grass")
        elif r < 0.115 and dist[iz, ix] >= 2:
            w.set(x, y + 1, z, rng.pick(["azalea", "flowering_azalea", "fern"]))
    log("lullvane: %d garden trees" % trees)


def dressing(w, t):
    """The squares' own dress (all of it props): the town's standards before the hall, its long banner on the bell
    tower, clipped trees in tubs where the court's outer ring crosses its diagonals, stores beside the market's
    stalls."""
    c = Canvas(w, 0, 0, 0)
    y = t.y
    fx, fz = FOUNTAIN
    for z in (-158, -170):                                              # either side of the hall's steps
        kit.note(c, "banner_pole", 15, y + 1, z, text="town", face="east")
    kit.note(c, "banner", 13, y + 10, -147, face="east", text="town", kind="tall")
    for sx in (-1, 1):
        for sz in (-1, 1):
            kit.note(c, "tubtree", fx + 11 * sx, y + 1, fz + 11 * sz, face="south", optional=True)
    mx, mz = MARKET_CROSS
    goods = ("sacks", "case", "pots", "cask", "crate", "case", "sacks", "pots")
    for i, (sx, sz) in enumerate([(42, -230), (48, -221), (62, -221), (68, -230), (42, -221), (68, -221),
                                  (48, -230), (62, -230)]):
        back = -1 if sz < mz else 1                                     # behind the stall, away from its buyers
        side = 2 if i % 2 else -2
        kit.note(c, goods[i], sx + side, y + 1, sz + back, face="south" if sz < mz else "north", optional=True)
        if i % 3 == 0:
            kit.note(c, goods[(i + 3) % 8], sx - side, y + 1, sz + back, face="south" if sz < mz else "north",
                     optional=True)


def plan(g):
    """The terrace inside the wall (and a few cells beyond) is level and no wood grows on it."""
    inside = g.capital_sd > -3
    g.Hf[inside] = Y
    free = np.isin(g.use, (land.FREE, land.ROAD, land.STREET, land.PATH))
    g.use[inside & free] = land.SITE
    g.h2[inside] = -1


def layout(log=print):
    t = T.Town("lullvane", BOX, Y, seed=77)
    return t


def build(w, g, log=print):
    t = T.Town("lullvane", BOX, Y, seed=77)
    rng = Rng(7701)
    # the wall, its towers and gates first: they bound everything else
    ramparts.wall(w, t, P.CAPITAL_WALL)
    for i, (x, z) in enumerate(P.CAPITAL_WALL):
        if any(abs(x - gx) + abs(z - gz) < 26 for (gx, gz, _) in P.GATES.values()):
            continue
        ramparts.tower(w, t, x, z, size=7, floors=3, seed=i)
    for name, (gx, gz, side) in P.GATES.items():
        ramparts.gatehouse(w, t, gx, gz, side, name=name, seed=len(name))
    for name, pts, wd in MAIN:
        t.street(pts, wd, rank=3)
    t.square(*COURT)
    t.square(*MARKET)
    for name, pts, wd in STREETS:
        t.street(pts, wd, rank=2)
    for name, pts, wd in LANES:
        t.street(pts, wd, rank=1)
    plots = {}
    for name, (x1, z1, x2, z2, face) in PLOTS.items():
        plots[name] = t.reserve(x1, z1, x2, z2, kind=name, face=face)
    t.frontage((4, 3), {7: 3, 9: 3, 11: 2.2, 13: 1}, {11: 3, 13: 2, 9: 2}, pg=0.75)
    t.frontage((2,), {5: 0.8, 7: 3, 9: 3, 11: 1.5}, {9: 3, 11: 2, 7: 1}, pg=0.6)
    t.frontage((1,), {5: 2, 7: 3, 9: 2}, {7: 2, 9: 3}, pg=0.5)
    t.open_sides()
    # the wall walk: a lane along the wall's foot, all the way round
    ring = np.isin(t.use, (T.WALL, T.KEEP))
    dw = ndimage.distance_transform_cdt(~ring, metric="chessboard")
    t.use[(t.use == T.FREE) & (dw >= 1) & (dw <= 3)] = T.FORE
    t.yards()
    t.pave(w, PAVE)
    c0 = Canvas(w, 0, 0, 0)
    for name, lot in plots.items():                                     # a plot's own ground: yard paving
        for x in range(lot.x1, lot.x2 + 1):
            for z in range(lot.z1, lot.z2 + 1):
                mix_set(c0, x, Y, z, PAVE["square" if name in ("hall", "library") else "fore"])
    court(w, t)
    market(w, t)
    n = 0
    for lot in t.lots:
        if lot.kind != "house":
            continue
        T.house(w, t, lot, PALETTE, rng, tall=0.5 if lot.rank >= 3 else 0.28)
        n += 1
    log("lullvane: %d houses" % n)
    civic.hall(w, t, plots["hall"])
    civic.exchange(w, t, plots["exchange"], seed=21)
    civic.exchange(w, t, plots["counting"], seed=22, roof=kit.REDTILE.but(eave=True, ridge="dark_oak"), eaves=True)
    civic.casino(w, t, plots["casino"])
    civic.library(w, t, plots["library"])
    civic.storehouse(w, t, plots["store"])
    civic.inn(w, t, plots["inn"])
    civic.forge(w, t, plots["forge"])
    cast(w, t)
    yards(w, t, rng, log)
    # the gates' passages are street
    for name, gt in t.gates.items():
        c, p0 = gt["canvas"], gt["p0"]
        for lx in range(p0, p0 + gt["passage"]):
            for lz in range(-2, gt["depth"] + 2):
                wx, wy, wz = c.at(lx, 0, lz)
                if w.inside(wx, wy, wz) and 0 <= g.h2[wz - P.Z0, wx - P.X0] < 2 * Y:
                    continue                                            # the road outside already falls away
                w.set(wx, wy, wz, PAVE["main"].at(wx, wy, wz))
    dressing(w, t)
    # the life of the streets, once everything stands: pennants over the High Street, washing over the lanes
    import streetlife
    runs = [("bunting", MAIN[0][1], 12, 6)] + [("laundry", pts, 15, 6) for (_, pts, _) in LANES]
    streetlife.dress(w, BOX, Y, runs=runs, log=log, name="lullvane")
    out = os.environ.get("MAINISLE_PLANS")
    if out:
        t.picture(os.path.join(out, "lullvane_plan.png"))
    g.towns = getattr(g, "towns", {})
    g.towns["lullvane"] = t
    return t
