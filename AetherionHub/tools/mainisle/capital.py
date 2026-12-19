"""Lullvane, the capital: a walled town on its terrace above Anker Harbour.

The plan: the High Street comes up from the harbour through the Harbour Gate, runs to Ledger's Court (the heart:
Miss Ledger's desk before Ledger Hall and its bell tower) and leaves by the South Gate; the Farm Road and the Timber
Road leave the court west and east through their gates. A ring of four streets lies half way to the wall, the market
opens inside the Harbour Gate. Special buildings take their plots first.

Fewer houses, each one drawn for its place (Robb, 2026-12-17: "weniger haeuser, dafuer extrem krass"): about forty
fine houses (town.fine) set by hand in HOUSES, every one with its role; one shop for each trade, the food by the
market, the luxuries on the High Street, the crafts round the Well Square; turrets and tall gables where a street
turns or ends; gardens between them; three small squares where rows of houses stood (the Hall Garden, the Well
Square, the Guild Square).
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
LANES = [                                         # (Bell Lane and Hall Lane went with the rows they carried)
    ("Scribes' Lane", [(36, -188), (69, -188)], 3),                   # the High Street to the Guild Square
    ("Garden Walk", [(-18, -142), (-18, -183), (-13, -183)], 3),      # the Farm Road to the Hall Garden
    ("Smith Lane", [(24, -120), (69, -120)], 3),
    ("Tanners' Lane", [(-42, -120), (16, -120)], 3),
]
COURT = P.COURT
MARKET = (36, -240, 74, -216)
GARDEN = (-14, -209, 11, -180)                    # the Hall Garden behind Ledger Hall: lawns, a walk, trees
WELL_SQUARE = (-41, -158, -29, -142)              # the crafts' square where Coopers' Lane meets the Farm Road
GUILD_SQUARE = (51, -186, 69, -174)               # before the Guild Hall, beside the Counting House
GUILD_GATE = (51, -173, 54, -162)                 # the passage from the court's corner up to the Guild Square
WELL = (-35, -150)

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
# the fine houses' materials by name (the old weighted PALETTE went with the old rows)
LOOKS = {
    "redwood": S["redwood"],                                              # stone, cream, red tile
    "ochre": S["redwood"].but(roof=kit.SLATE, plaster=kit.SAND),          # ochre under slate
    "merchant": S["merchant"],                                            # brick, cream, red tile
    "merchant_white": S["merchant"].but(plaster=kit.WHITE, roof=kit.SHINGLE),
    "burgher": S["burgher"],                                              # stone, white, slate
    "burgher_red": S["burgher"].but(roof=kit.REDTILE),
    "craft": S["craft"],                                                  # fieldstone, white, shingle
    "craft_daub": S["craft"].but(plaster=kit.DAUB),
    "guild": S["guild"],                                                  # tuff, white, teal
    "guild_brick": S["guild"].but(base=kit.BRICK, quoin="stone_bricks"),  # brick ashlar under teal
    "brick": S["merchant"].but(base=kit.BRICK, roof=kit.SLATE),           # brick, cream, slate
}

# the houses, each drawn for its place: name, (x1, z1, x2, z2), the way its front looks, role, looks, spec (town.fine)
HOUSES = [
    # the High Street: the luxuries
    ("jeweller", (15, -211, 27, -199), "east", "shop:jeweller", "redwood",
     dict(form="corner", tower="right", floors=3, cap="needle", prof="tall", chimneys=[(3, 4)])),
    ("clockmaker", (17, -197, 27, -189), "east", "shop:clock", "merchant",
     dict(form="gable", floors=4, prof="steep", chimneys=[(4, 3)])),
    ("apothecary", (36, -215, 48, -205), "north", "shop:apothecary", "guild",
     dict(form="corner", tower="right", floors=3, cap="spire", prof="tall", chimneys=[(4, 4)],
          plain=("east",))),
    ("bookseller", (37, -202, 49, -190), "west", "shop:books", "burgher",
     dict(form="eaves", floors=3, prof="tall", wide=2, arch=True, chimneys=[(2, 5), (10, 5)])),
    # the market: the food
    ("baker", (55, -215, 67, -205), "north", "shop:baker", "craft",
     dict(form="eaves", floors=2, prof="tall", oriel=False, door="mid", wide=2, chimneys=[(9, 4)],
          chimney_wide=2, rise=3)),
    ("butcher", (76, -232, 84, -220), "west", "shop:butcher", "merchant_white",
     dict(form="eaves", floors=2, prof="flare", gable_width=5, chimneys=[(3, 3)])),
    # the Guild Square
    ("guildhall", (53, -201, 69, -190), "south", "office", "guild",
     dict(form="hall", floors=2, stone=1, roof="gable", prof="tall", oriel=True, oriel_at=12, door=4,
          dormer_at=(3, 8, 13), chimneys=[(8, 5)])),
    ("timber_corner", (56, -172, 68, -163), "south", "home", "burgher",
     dict(form="corner", tower="left", floors=3, cap="needle", prof="tall", chimneys=[(8, 3)])),
    # the Timber Road and Guild Street
    ("carpenter", (77, -173, 89, -163), "south", "workshop:carpenter", "craft",
     dict(form="workshop", side="right", floors=2, prof="flare", sw=5, chimneys=[(3, 4)])),
    ("timber_south", (77, -154, 89, -144), "north", "home", "merchant_white",
     dict(form="cross", floors=3, at="mid", chimneys=[(2, 3)])),
    ("guild_east", (77, -205, 87, -193), "west", "home", "ochre",
     dict(form="eaves", floors=3, prof="tall", chimneys=[(3, 4), (10, 4)])),
    ("guild_lower", (77, -133, 87, -121), "west", "home", "burgher_red",
     dict(form="gable", floors=3, prof="flare", chimneys=[(5, 3)])),
    ("walk_end", (76, -110, 84, -100), "west", "home", "guild_brick",
     dict(form="stone", floors=2, storey=5, ground=6, prof="steep")),
    # the south: the forge's quarter
    ("armourer", (47, -99, 59, -89), "north", "shop:armourer", "brick",
     dict(form="stone", floors=2, storey=5, ground=6, prof="steep", dormers=[(5, 3, 3, "plain")],
          dormer_face="east")),
    ("forge_row", (62, -99, 70, -90), "north", "home", "craft",
     dict(form="gable", floors=2, prof="flare", oriel=False, chimneys=[(4, 3)])),
    ("tavern", (3, -98, 14, -86), "east", "tavern", "merchant",
     dict(form="cross", floors=2, at="right", gw=7, chimneys=[(3, 3), (9, 3)])),
    ("lantern_west", (-31, -99, -19, -89), "north", "home", "burgher",
     dict(form="eaves", floors=3, prof="plain", chimneys=[(3, 4)])),
    ("lantern_tower", (26, -117, 38, -106), "south", "home", "burgher_red",
     dict(form="tower", side="right", floors=5, tw=7, cap="spire", prof="flare")),
    ("smith_row", (48, -117, 58, -106), "south", "home", "redwood",
     dict(form="gable", floors=3, prof="tall", chimneys=[(5, 4)])),
    ("library_back", (54, -133, 66, -124), "south", "home", "craft_daub",
     dict(form="hall", floors=2, stone=1, roof="half", prof="plain", wide=1, arch=False, chimneys=[(6, 4)])),
    # the Farm Road and the crafts' quarter round the Well Square
    ("tailor", (-27, -135, -15, -124), "north", "shop:tailor", "merchant_white",
     dict(form="cross", floors=3, at="left", chimneys=[(9, 3)])),
    ("farm_road", (-12, -135, -2, -125), "north", "home", "craft",
     dict(form="gable", floors=2, prof="flare", chimneys=[(5, 3)])),
    ("walk_west", (-38, -117, -26, -106), "south", "home", "redwood",
     dict(form="eaves", floors=2, prof="tall", chimneys=[(3, 4), (9, 4)])),
    ("walk_mid", (-14, -117, -2, -106), "south", "home", "ochre",
     dict(form="cross", floors=2, at="left", chimneys=[(9, 3)])),
    ("south_street", (3, -117, 14, -106), "east", "home", "merchant",
     dict(form="gable", floors=3, prof="flare", chimneys=[(5, 3)])),
    ("cobbler", (-40, -172, -29, -161), "south", "shop:cobbler", "burgher_red",
     dict(form="gable", floors=3, prof="flare", chimneys=[(5, 4)])),
    ("potter", (-28, -157, -20, -145), "west", "shop:potter", "craft",
     dict(form="workshop", side="left", floors=2, prof="flare", sw=5, axis="x", chimneys=[(8, 3)])),
    ("cooper", (-40, -198, -30, -186), "west", "workshop:cooper", "craft_daub",
     dict(form="workshop", side="right", floors=2, prof="flare", sw=5, chimneys=[(3, 4)])),
    ("chandlers_corner", (-40, -211, -29, -201), "north", "home", "merchant",
     dict(form="eaves", floors=3, prof="tall", gable_width=5, chimneys=[(3, 4)])),
    ("garden_house", (-26, -204, -16, -192), "east", "home", "guild",
     dict(form="eaves", floors=2, prof="tall", gable_width=5, chimneys=[(3, 4), (9, 4)])),
    # Chandlers' Row, north side
    ("chandler", (-24, -229, -12, -218), "south", "shop:chandler", "merchant",
     dict(form="cross", floors=3, at="right", chimneys=[(3, 3)])),
    ("row_house", (-6, -230, 5, -218), "south", "home", "burgher",
     dict(form="eaves", floors=3, prof="tall", gable_width=5, chimneys=[(3, 5), (8, 5)])),
    ("orchard_house", (-42, -230, -32, -219), "south", "home", "craft",
     dict(form="gable", floors=2, prof="flare", chimneys=[(5, 4)])),
    # between Coopers' Lane and the wall
    ("tower_house", (-60, -220, -48, -208), "east", "home", "burgher_red",
     dict(form="tower", side="left", floors=5, tw=7, cap="spire", prof="flare")),
    ("coopers_west", (-62, -194, -50, -182), "east", "home", "redwood",
     dict(form="eaves", floors=3, prof="tall", chimneys=[(3, 4), (9, 4)])),
    ("saddler", (-60, -156, -48, -144), "south", "shop:saddler", "craft",
     dict(form="corner", tower="right", floors=2, cap="steep", prof="flare", chimneys=[(3, 4)])),
    ("farm_gate", (-62, -134, -52, -123), "north", "home", "burgher_red",
     dict(form="gable", floors=3, prof="tall", chimneys=[(5, 4)])),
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
    # two benches look at the fountain from its far sides (the spawn's side stays open: the first view is calm)
    for d in ("south", "east"):
        dx, dz = kit.DIRS[d]
        kit.note(c, "bench", fx + 8 * dx, y + 1, fz + 8 * dz, facing=kit.OPP[d])


def market(w, t):
    """Anchor Market: the market cross on its steps; five stalls, each selling one thing that lies on its counter,
    each with its keeper before it (the trader's produce and the gear trader's arms in the middle; the draper, the
    bee-keeper and the flower-seller at the edges); two limes give shade on the side toward the inn."""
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
    import flora
    rng = Rng(7711)
    for (tx, tz) in LIMES:
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                w.set(tx + dx, y, tz + dz, "coarse_dirt" if (dx == 0 and dz == 0) else
                      ("polished_andesite" if dx == 0 or dz == 0 else "stone_bricks"))
        flora.small_tree(w, tx, y + 1, tz, rng, "plum", size=1.25)
    for i, (who, kind, (kx, kz), face, goods) in enumerate(STALLS):
        dx, dz = kit.DIRS[face]
        sx, sz = kx - 2 * dx, kz - 2 * dz                               # the stall behind its keeper
        kit.note(c, "stall", sx, y + 1, sz, n=i, facing=face, kind=kind,
                 npc=who if who in ("trader", "gear_trader") else None)
        for key, (gx, gz) in goods:                                     # its wares beside it, never before the keeper
            kit.note(c, key, gx, y + 1, gz, face=face)


# the market's stalls: keeper (a live id or the stall's stage name), the stall's model, the keeper's feet, the way they
# look (the stall stands two cells behind them), the wares set out beside the stall
STALLS = [
    ("trader", "stall_produce", (48, -228), "south", [("sacks", (45, -230)), ("baskets", (51, -231))]),
    ("gear_trader", "stall_gear", (62, -228), "south", [("weaponrack", (65, -230))]),
    ("stall_cloth", "stall_cloth", (70, -237), "south", []),
    ("stall_honey", "stall_honey", (38, -221), "north", [("hive", (41, -218))]),
    ("stall_flowers", "stall_flowers", (71, -220), "north", [("flowerbox", (68, -218)), ("tubbush", (74, -218))]),
]
LIMES = [(41, -237), (55, -237)]


# the people of the town who have no house of their own: npc id, x, z, the way they look, what stands with them
# (Robb, 2026-12-17: the spawn was crowded and nobody stood where they belong. Miss Ledger alone keeps the court
# before her hall, at her desk; each of the others has a place of their own, away from the first view.)
CAST = [
    ("ledger", None, None, "east", [("writingdesk", -2, 0)]),              # her desk behind her (her stage: civic.hall)
    ("bench_cynic", 17, -147, "east", [("sit", 0, 0)]),                     # his own bench in the bell tower's
                                                                            # afternoon shade, the fountain before him
    ("liquidator", 53, -180, "east", [("crystaldesk", -2, 0)]),             # the Crystal Desk against the Counting
                                                                            # House, on the Guild Square
    ("isle_clerk", 64, -187, "south", [("registrydesk", 0, -2)]),           # the island registry before the Guild Hall
    ("auction_house", 29, -180, "east", [("tallydesk", 0, -5)]),            # the Exchange's corner on the High Street
                                                                            # (the stage civic.exchange left is moved)
    ("lost_tourist", 55, -218, "north", []),                                # under the market cross, map in hand
    ("bookie", 30, -121, "south", [("oddsboard", -4, 0)]),                  # behind the casino, in Smith Lane
    ("fence", -23, -123, "south", [("fencecrates", 5, 0)]),                 # the tailor's back door in Tanners' Lane
]
NOTICE_BOARD = (68, -189, "south")                                         # the Guild Hall's board (contracts, later)


def cast(w, t):
    c = Canvas(w, 0, 0, 0)
    y = t.y
    stages = {n.get("name"): n for n in getattr(w, "notes", []) if n["key"] == "stage"}
    for name, x, z, face, things in CAST:
        if x is None:                                                   # a stage a building left: only its things
            s = stages[name]
            x, z, yy = s["x"], s["z"], s["y"]
        elif name in stages:                                            # a stage a building left, moved here
            s = stages[name]
            s["x"], s["z"], s["facing"], yy = x, z, face, y + 1
        else:
            yy = y + 1
            kit.note(c, "stage", x, yy, z, name=name, facing=face)
        for key, dx, dz in things:
            if key == "sit":
                kit.note(c, "bench", x, yy, z, facing=face)               # the bench the NPC sits on: its own cell
            else:
                kit.note(c, key, x + dx, yy, z + dz, facing=face)
    for (who, kind, (kx, kz), face, goods) in STALLS:                   # the market's keepers
        kit.note(c, "stage", kx, y + 1, kz, name=who, facing=face)
    bx, bz, bf = NOTICE_BOARD
    kit.note(c, "noticeboard", bx, y + 1, bz, facing=bf)
    w.marks["notice_board"] = [bx + 0.5, y + 1.0, bz + 0.5]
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
    """The squares' own dress (all of it props): the town's standards either side of the hall's steps and its long
    banner on the bell tower; benches where one would sit (the Hall Garden, the Well Square's well, the Guild
    Square); nothing else stands on the court."""
    c = Canvas(w, 0, 0, 0)
    y = t.y
    for z in (-158, -170):                                              # either side of the hall's steps
        kit.note(c, "banner_pole", 15, y + 1, z, text="town", face="east")
    kit.note(c, "banner", 13, y + 10, -147, face="east", text="town", kind="tall")
    wx, wz = WELL
    kit.note(c, "well", wx, y + 1, wz)
    kit.note(c, "bench", wx + 4, y + 1, wz - 5, facing="south", optional=True)
    import flora                                                        # the Guild Square: a lime with a seat
    lx, lz = 63, -179
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            w.set(lx + dx, y, lz + dz, "coarse_dirt" if (dx == 0 and dz == 0) else
                  ("polished_andesite" if dx == 0 or dz == 0 else "stone_bricks"))
    flora.small_tree(w, lx, y + 1, lz, Rng(7731), "plum", size=1.25)
    kit.note(c, "bench", lx - 1, y + 1, lz + 3, facing="north", optional=True)


WALK = Mix([("gravel", 4), ("andesite", 1.4), ("coarse_dirt", 0.8), ("tuff", 0.4)], scale=1.8, seed=431)
RIM = Mix([("polished_andesite", 3), ("stone_bricks", 1.2)], scale=1.5, seed=433)
BEDS = ("poppy", "cornflower", "oxeye_daisy", "allium", "azure_bluet", "white_tulip", "pink_tulip", "red_tulip")


def garden(w, t, rng):
    """The Hall Garden behind Ledger Hall, where a row of houses and Bell Lane stood: a cross of gravel walks with
    a round pool where they meet, four lawns inside low box hedges, a tree in each, flower beds along the walks,
    benches round the pool. Open to Chandlers' Row and, by the Garden Walk, to the Farm Road."""
    import flora
    x1, z1, x2, z2 = GARDEN
    y = t.y
    cx, cz = (x1 + x2) // 2, (z1 + z2) // 2
    c = Canvas(w, 0, 0, 0)
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            d = math.hypot(x - cx, z - cz)
            walk = abs(x - cx) <= 1 or abs(z - cz) <= 1 or 3.6 <= d <= 5.4
            edge = x in (x1, x2) or z in (z1, z2)
            for yy in range(y + 1, y + 4):
                if not w.is_air(x, yy, z):
                    w.set(x, yy, z, "air")
            if d < 2.6:                                                 # the pool
                w.set(x, y - 1, z, "stone_bricks")
                w.set(x, y, z, "water")
            elif d < 3.6:                                               # its rim
                mix_set(c, x, y, z, RIM)
                w.set(x, y + 1, z, slab("stone_brick"))
            elif walk:
                mix_set(c, x, y, z, WALK)
            else:
                w.set(x, y, z, "grass_block")
                near = min(abs(x - cx) - 2, abs(z - cz) - 2, d - 5.4)    # cells from the walks
                if edge or near <= 1.0:
                    if edge and (abs(x - cx) <= 3 or abs(z - cz) <= 3):
                        continue                                        # the walks come in through the hedge
                    if near <= 1.0 and not edge:
                        w.set(x, y + 1, z, BEDS[int((x * 7 + z * 13) % len(BEDS))] if (x + z) % 3 else "short_grass")
                    else:
                        w.set(x, y + 1, z, "azalea_leaves[persistent=true]")
    for sx in (-1, 1):                                                  # a tree in each lawn
        for sz in (-1, 1):
            tx, tz = cx + sx * (x2 - x1 + 2) // 4, cz + sz * (z2 - z1 + 2) // 4
            kind = ("cherry", "pear", "apple", "plum")[(sx + 1) + (sz + 1) // 2]
            flora.small_tree(w, tx, y + 1, tz, rng, kind, size=1.25)
    for sx, sz in ((-1, -1), (1, 1)):                                   # two benches on the ring look at the pool
        kit.note(c, "bench", cx + 4 * sx, y + 1, cz + 3 * sz, facing="east" if sx < 0 else "west", optional=True)


def plan(g):
    """The terrace inside the wall (and a few cells beyond) is level and no wood grows on it."""
    inside = g.capital_sd > -3
    g.Hf[inside] = Y
    free = np.isin(g.use, (land.FREE, land.ROAD, land.STREET, land.PATH))
    g.use[inside & free] = land.SITE
    g.h2[inside] = -1


def layout(t):
    """Streets, squares, the special buildings' plots and the house lots on the town's grid (the wall, its towers
    and gates already marked). Returns the plots by name."""
    for name, pts, wd in MAIN:
        t.street(pts, wd, rank=3)
    t.square(*COURT)
    t.square(*MARKET)
    for name, pts, wd in STREETS:
        t.street(pts, wd, rank=2)
    for name, pts, wd in LANES:
        t.street(pts, wd, rank=1)
    t.square(*WELL_SQUARE, rank=3)
    t.square(*GUILD_SQUARE, rank=3)
    t.square(*GUILD_GATE, rank=3)
    gx1, gz1, gx2, gz2 = GARDEN
    t.use[t.sl(gx1, gz1, gx2, gz2)] = T.GREEN
    plots = {}
    for name, (x1, z1, x2, z2, face) in PLOTS.items():
        plots[name] = t.reserve(x1, z1, x2, z2, kind=name, face=face)
    for name, (x1, z1, x2, z2), face, role, looks, spec in HOUSES:
        s = t.sl(x1, z1, x2, z2)
        if not (t.use[s] == T.FREE).all():
            raise ValueError("house %s: its lot is not free (%s)" % (name, sorted(set(t.use[s].ravel().tolist()))))
        lot = T.Lot(x1, z1, x2, z2, face, 3, "house")
        lot.role, lot.name = role, name
        t._add(lot)
        dx, dz = T.DIRS[face]
        fx, fz = ((x1 + x2) // 2 + dx * ((x2 - x1) // 2 + 2), (z1 + z2) // 2 + dz * ((z2 - z1) // 2 + 2))
        lot.rank = int(t.rank[fz - t.z0, fx - t.x0]) if t.get(fx, fz) in (T.STREET, T.SQUARE) else 2
    t.open_sides()
    return plots


def build(w, g, log=print):
    t = T.Town("lullvane", BOX, Y, seed=77)
    rng = Rng(7701)
    # the wall, its towers and gates first: they bound everything else
    ramparts.wall(w, t, P.CAPITAL_WALL)
    for i, (x, z) in enumerate(P.CAPITAL_WALL):
        if any(abs(x - gx) + abs(z - gz) < 26 for (gx, gz, _) in P.GATES.values()):
            continue
        # no two neighbouring towers wear the same cap: roofing, cap profile and height change round the wall
        v = (i * 5 + 2) % 6
        rf = (kit.SLATE, kit.REDTILE, kit.SHINGLE, kit.SLATE, kit.REDWOOD, kit.TEAL)[v]
        pr = ("steep", "pavilion", "spire", "needle", "pavilion", "steep")[v]
        ramparts.tower(w, t, x, z, size=7, floors=(3, 3, 4, 3, 3, 4)[v], prof=pr,
                       style=ramparts.TOWER.but(roof=rf), seed=i)
    for name, (gx, gz, side) in P.GATES.items():
        ramparts.gatehouse(w, t, gx, gz, side, name=name, seed=len(name))
    plots = layout(t)
    # the wall walk: a lane along the wall's foot, all the way round
    ring = np.isin(t.use, (T.WALL, T.KEEP))
    dw = ndimage.distance_transform_cdt(~ring, metric="chessboard")
    t.use[(t.use == T.FREE) & (dw >= 1) & (dw <= 3)] = T.FORE
    t.yards()
    t.pave(w, PAVE)
    c0 = Canvas(w, 0, 0, 0)
    for lot in t.lots:                                                  # a house's own lot: set stone where it
        if lot.kind == "house":                                         # stands back (a turret's corner, a porch)
            for x in range(lot.x1, lot.x2 + 1):
                for z in range(lot.z1, lot.z2 + 1):
                    mix_set(c0, x, Y, z, PAVE["fore"])
    for name, lot in plots.items():                                     # a plot's own ground: yard paving
        for x in range(lot.x1, lot.x2 + 1):
            for z in range(lot.z1, lot.z2 + 1):
                mix_set(c0, x, Y, z, PAVE["square" if name in ("hall", "library") else "fore"])
    court(w, t)
    market(w, t)
    n = 0
    spec_of = {h[0]: h for h in HOUSES}
    for lot in t.lots:
        if lot.kind != "house":
            continue
        name, _, _, role, looks, spec = spec_of[lot.name]
        T.fine(w, t, lot, LOOKS[looks], dict(spec, seed=lot.id * 31 + 77))
        n += 1
    log("lullvane: %d houses (%s)" % (n, ", ".join(sorted(h[3] for h in HOUSES if h[3].startswith("shop:")))))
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
    garden(w, t, rng)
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
    runs = [("bunting", MAIN[0][1], 12, 6)] + [("laundry", pts, 15, 6) for (name, pts, _) in LANES
                                                 if name in ("Tanners' Lane", "Smith Lane")]
    streetlife.dress(w, BOX, Y, runs=runs, log=log, name="lullvane", calm=True, share=0.0, nooks=0.0)
    out = os.environ.get("MAINISLE_PLANS")
    if out:
        t.picture(os.path.join(out, "lullvane_plan.png"))
    g.towns = getattr(g, "towns", {})
    g.towns["lullvane"] = t
    return t
