"""The old graveyard under the Old Watch (2026-12-04, Robb: "evt kann ja auch neben ihm ne art kleiner friedhof
sein ... und dann sagt er, man solle bei echten monstern testen").

A small walled churchyard on the lawn below the tower's north slope, where the lane to the lighthouse passes: a
lychgate onto the lane, four graves in the grass, a tomb chest under the spruce at the far end. Hilde sends her
recruits down here after the straw dummy: the dead in these graves do not rest, and they are the first real
monsters anybody fights (the plugin lets them rise from the marks grave_1..4).

Everything is done in after_flora, on the finished ground: the place is so small that it needs no terrain of its
own, and the island's trees and scatter stay exactly where they were (the plants draw their numbers in order: one
reserved patch would move every tree after it). graves_cells.py turns the same build into the cells a live isle
is patched with.
"""
import layout as L
from build import Canvas, Mix, slab, stair
from noise import hash01

G = 66                           # the lawn: the block the graves lie in
X1, X2 = 81, 90                  # the wall, outside edge
Z1, Z2 = -1, 8
GATE = (83, 84)                  # the opening in the north wall, onto the lane
CENTRE = (85, 3)
# head stone and the two cells of the bed, head first
GRAVES = [
    ((86, 1), (86, 2), (86, 3), "stone_brick_wall"),
    ((88, 1), (88, 2), (88, 3), "mossy_cobblestone_wall"),
    ((86, 6), (86, 5), (86, 4), "andesite_wall"),
    ((88, 6), (88, 5), (88, 4), "mossy_stone_brick_wall"),
]

MASONRY = Mix([("cobblestone", 4), ("andesite", 2.5), ("stone_bricks", 2.5), ("mossy_cobblestone", 2.0),
               ("mossy_stone_bricks", 1.0), ("cracked_stone_bricks", 0.8)], scale=2.0, seed=1801)
WALLS = Mix([("cobblestone_wall", 4), ("mossy_cobblestone_wall", 2.2), ("stone_brick_wall", 2.0),
             ("andesite_wall", 1.6), ("mossy_stone_brick_wall", 1.0)], scale=1.8, seed=1803)
WAY = Mix([("dirt_path", 3), ("gravel", 2), ("coarse_dirt", 2)], scale=1.6, seed=1805)
BED = Mix([("coarse_dirt", 3), ("rooted_dirt", 2), ("podzol", 1.5)], scale=1.3, seed=1807)
PLANTS = {"short_grass", "tall_grass", "fern", "large_fern", "dandelion", "poppy", "cornflower", "oxeye_daisy",
          "azure_bluet", "allium", "lily_of_the_valley", "dead_bush", "moss_carpet", "pink_petals", "sweet_berry_bush"}
# where the old wall has come down: a slab or two lie there
GAPS = {(87, Z2): "mossy_cobblestone_slab[type=bottom]", (88, Z1): "cobblestone_slab[type=bottom]",
        (X2, 5): "mossy_stone_brick_slab[type=bottom]"}
PILLARS = {(X1, Z1), (X2, Z1), (X1, Z2), (X2, Z2), (X2, 3), (86, Z2), (X1, 4)}
LAMPS = {(X2, Z1), (X2, Z2)}


def prepare(t):
    pass


def build(w, t):
    pass


def _ground(c, x, z):
    """The highest cell of the column that is ground (not air, not a plant, not a leaf)."""
    for y in range(G + 6, G - 12, -1):
        n = c.name(x, y, z)
        if n != "air" and n not in PLANTS and not n.endswith("_leaves"):
            return y
    return G - 12


def _wall(x, z):
    return x in (X1, X2) or z in (Z1, Z2)


def after_flora(w, t, forest):
    lay(Canvas(w, 0, 0, 0))


def lay(c):
    heights = {(x, z): _ground(c, x, z) for x in range(X1, X2 + 1) for z in range(Z1, Z2 + 1)}
    # the lawn: level at G inside the wall (cut on the tower's side, filled towards the shore)
    for x in range(X1, X2 + 1):
        for z in range(Z1, Z2 + 1):
            h = heights[(x, z)]
            for y in range(G + 1, G + 6):
                n = c.name(x, y, z)
                if n != "air" and not n.endswith("_leaves") and not n.endswith("_log"):
                    c.set(x, y, z, "air")
            if _wall(x, z):
                continue
            for y in range(min(h, G) + 1, G):
                c.set(x, y, z, "dirt")
            if h < G and c.name(x, h, z) == "grass_block":
                c.set(x, h, z, "dirt")
            c.set(x, G, z, "grass_block")
    # the wall: masonry down to the ground it stands on (a low retaining wall towards the shore) and up to the
    # ground behind it (the tower's slope), a course of wall on top
    for x in range(X1, X2 + 1):
        for z in range(Z1, Z2 + 1):
            if not _wall(x, z) or (z == Z1 and GATE[0] <= x <= GATE[1]):
                continue
            h = heights[(x, z)]
            top = max(G, h)
            for y in range(min(h, G) + 1, top + 1):
                c.set(x, y, z, MASONRY.at(x, y, z))
            if c.name(x, top, z) in ("grass_block", "dirt", "sand", "coarse_dirt", "dirt_path"):
                c.set(x, top, z, MASONRY.at(x, top, z))
            if (x, z) in PILLARS:
                c.set(x, top + 1, z, MASONRY.at(x, top + 1, z))
                if (x, z) in LAMPS:
                    c.set(x, top + 2, z, MASONRY.at(x, top + 2, z))
                    c.set(x, top + 3, z, "lantern[hanging=false]")
                else:
                    c.set(x, top + 2, z, slab("stone_brick" if (x + z) % 2 else "cobblestone"))
            elif (x, z) in GAPS:
                c.set(x, top + 1, z, GAPS[(x, z)])
            else:
                c.set(x, top + 1, z, WALLS.at(x, top + 1, z))
    # the lychgate: two posts, a beam, a little roof over the way in
    y = G + 1
    for x in (GATE[0] - 1, GATE[1] + 1):
        for yy in range(y, y + 3):
            c.set(x, yy, Z1, "spruce_log[axis=y]")
    for x in range(GATE[0] - 1, GATE[1] + 2):
        c.set(x, y + 3, Z1, "spruce_log[axis=x]")
    for x in range(GATE[0] - 2, GATE[1] + 3):
        c.set(x, y + 3, Z1 - 1, stair("dark_oak", "south"))
        c.set(x, y + 3, Z1 + 1, stair("dark_oak", "north"))
        c.set(x, y + 4, Z1, slab("dark_oak"))
    c.set(GATE[0], y + 2, Z1, "lantern[hanging=true]")
    for x in GATE:
        c.set(x, G, Z1, "dirt_path")
        c.set(x, G, Z1 - 1, "dirt_path")
    c.set(GATE[1], G, Z1 - 2, "coarse_dirt")
    # the way from the gate to the tomb
    for z in range(0, 6):
        for x in GATE:
            c.set(x, G, z, WAY.at(x, G, z))
    # the tomb chest at its end, candles on the lid
    for x in GATE:
        c.set(x, y, 6, "chiseled_stone_bricks" if x == GATE[0] else "stone_bricks")
        c.set(x, y + 1, 6, slab("stone_brick"))
    c.set(GATE[0], y, 7, "mossy_stone_bricks")
    c.set(GATE[1], y, 7, "stone_bricks")
    c.set(GATE[0], y + 1, 7, "candle[candles=3,lit=true]")
    c.set(GATE[1], y + 1, 7, "mossy_stone_brick_slab[type=bottom]")
    # the graves
    for i, (head, a, b, stone) in enumerate(GRAVES):
        c.set(head[0], y, head[1], stone)
        for (x, z) in (a, b):
            c.set(x, G, z, BED.at(x, G, z))
        c.mark("grave_%d" % (i + 1), a[0], y, a[1])
    c.set(87, y, 1, "candle[candles=2,lit=true]")
    c.set(89, y, 6, "candle[candles=1,lit=true]")
    c.set(85, y, 6, "poppy")
    c.set(89, y, 1, "lily_of_the_valley")
    # what grows where nobody mows: corners and the foot of the wall
    for (x, z, plant) in ((82, 0, "fern"), (82, 7, "fern"), (82, 5, "short_grass"), (89, 0, "short_grass"),
                          (89, 7, "fern"), (85, 0, "short_grass"), (87, 7, "short_grass"), (82, 2, "moss_carpet"),
                          (89, 4, "moss_carpet"), (85, 7, "moss_carpet")):
        if c.name(x, y, z) == "air" and c.name(x, G, z) == "grass_block":
            c.set(x, y, z, plant)
    c.mark("graveyard", CENTRE[0], y, CENTRE[1], radius=6)
    c.mark("graveyard_gate", GATE[0], y, Z1 - 1)
