"""Lullvane, the capital: a walled town on its terrace above Anker Harbour.

The plan: the High Street comes up from the harbour through the Harbour Gate, runs to Ledger's Court (the heart:
Miss Ledger's desk before Ledger Hall and its bell tower) and leaves by the South Gate; the Farm Road and the Timber
Road leave the court west and east through their gates. A ring of four streets lies half way to the wall, lanes cut
the blocks, the market opens inside the Harbour Gate. Special buildings take their plots first; every other street
front is set with houses by town.frontage().
"""
import os

import numpy as np

import kit
import land
import plan as P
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
    ("Chandlers' Row", [(-44, -214), (28, -214)], 4),
    ("Coopers' Lane", [(-44, -214), (-44, -102)], 4),
    ("Lantern Walk", [(-44, -102), (72, -102)], 4),
    ("Guild Street", [(72, -102), (72, -214)], 4),
]
LANES = [
    ("Bell Lane", [(-42, -190), (28, -190)], 3),
    ("Scribes' Lane", [(36, -190), (69, -190)], 3),
    ("Hall Lane", [(-20, -188), (-20, -142)], 3),
    ("Smith Lane", [(24, -120), (69, -120)], 3),
    ("Tanners' Lane", [(-42, -120), (16, -120)], 3),
]
COURT = P.COURT
MARKET = (36, -234, 74, -216)

# plots of the special buildings: name -> (x1, z1, x2, z2, the way its front looks)
PLOTS = {
    "hall": (-16, -172, 12, -144, "east"),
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
    "street": Mix([("cobblestone", 3.5), ("andesite", 3), ("stone_bricks", 1.5), ("gravel", 0.8)], scale=2.2,
                  seed=405),
    "lane": Mix([("cobblestone", 3), ("andesite", 2), ("gravel", 1.6), ("coarse_dirt", 0.8)], scale=2.0, seed=407),
    "square": Mix([("stone_bricks", 5), ("polished_andesite", 2.2), ("andesite", 2), ("cracked_stone_bricks", 0.4)],
                  scale=2.8, seed=409),
    "edge": Mix([("polished_andesite", 3), ("stone_bricks", 2)], scale=2.0, seed=411),
    "fore": Mix([("cobblestone", 3), ("gravel", 2), ("andesite", 1.5), ("coarse_dirt", 1)], scale=2.0, seed=413),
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
    t.yards()
    t.pave(w, PAVE)
    n = 0
    for lot in t.lots:
        if lot.kind != "house":
            continue
        T.house(w, t, lot, PALETTE, rng, tall=0.5 if lot.rank >= 3 else 0.28)
        n += 1
    log("lullvane: %d houses" % n)
    # the gates' passages are street
    for name, gt in t.gates.items():
        c, p0 = gt["canvas"], gt["p0"]
        for lx in range(p0, p0 + gt["passage"]):
            for lz in range(-2, gt["depth"] + 2):
                wx, wy, wz = c.at(lx, 0, lz)
                w.set(wx, wy, wz, PAVE["main"].at(wx, wy, wz))
    out = os.environ.get("MAINISLE_PLANS")
    if out:
        t.picture(os.path.join(out, "lullvane_plan.png"))
    g.towns = getattr(g, "towns", {})
    g.towns["lullvane"] = t
    return t
