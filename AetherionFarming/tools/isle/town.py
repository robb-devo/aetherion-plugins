"""The houses of the Farming Isle, bottom to top: Harvest Hall, a cottage, the Market Barn, the well and its
cottage, the Oven House with its wheel, the Hive Lodge, a hay barn, Tobias's shed, the Old Granary, the Mill and
the walled plot kept for the glasshouse. All drawn from farmkit.py; every door hangs on the Steps Road by a way.

plan(g) runs before the fields are laid (it takes the ways), build(w, g) after the ground exists.
"""
import math

import farmkit as fk
from farmkit import BOARDS, BRICK, CREAM, FIELDSTONE, FLAGS, PLANKS, SHINGLE, THATCH, TILE, YARD, Hall
from build import Canvas, mix_set, slab, stair
from isle import BENCH_Y, SITES, WAY, SITE, road_x, site_box, way  # noqa: F401

# name -> index of the door along the front wall (None: the building has its own way in)
DOOR = {"harvest_hall": 6, "cottage_low": 4, "market_barn": 6, "cottage_well": 4, "oven_house": 6, "hive_lodge": 4,
        "hay_barn": 6, "tinker_shed": 3, "old_granary": 7, "mill": 5, "glasshouse_site": 7}


def canvas(w, name):
    cx, cz, wd, dp, facing, bench = SITES[name]
    return fk.place(w, cx, cz, wd, dp, facing, BENCH_Y[bench] + 1)


def front(name, out=2, along=None):
    """World (x, z) of the spot `out` blocks in front of a building's door."""
    c = canvas(None, name)
    dp = SITES[name][3]
    x, _, z = c.at(DOOR[name] if along is None else along, 0, dp - 1 + out)
    return x, z


def plan(g):
    """A way from every door to the Steps Road, and the foot way to the Landing Pool."""
    for name in SITES:                                     # the ground in front of every door stays free of fields
        c = canvas(None, name)
        wd, dp = SITES[name][2], SITES[name][3]
        (xa, _, za), (xb, _, zb) = c.at(0, 0, dp), c.at(wd - 1, 0, dp + 5)
        g.take(xa, za, xb, zb)
    for name in SITES:
        x, z = front(name, 1)
        side = 2 if x > road_x(z) else -3
        way(g, [(x, z), (road_x(z) + side, z)])
    way(g, [(road_x(514) + 2, 514), (-272, 514), (-268, 497)])
    g.pool_way_end = (-268, 497)


def person(c, key, x, z, yaw_to=None, **extra):
    """A mark for one of the cast, standing on the local cell (x, 0, z)."""
    wx, wy, wz = c.at(x, 0, z)
    c.w.mark(key, wx, wy, wz, **extra)


def hall(w, name, **kw):
    cx, cz, wd, dp, facing, bench = SITES[name]
    c = canvas(w, name)
    h = Hall(c, wd, dp, **kw)
    h.build()
    wx, wy, wz = c.at(wd // 2, 0, dp // 2)
    w.mark(name, wx, wy, wz)
    return c, h


def door_lamps(c, x, zf, width=1, y=3):
    """Lanterns on hooks either side of a doorway in the front wall."""
    for xx in (x - 1, x + width):
        c.set(xx, y, zf + 1, "lantern[hanging=true]")
        c.set(xx, y + 1, zf + 1, "oak_fence")


def forecourt(c, x1, x2, z1, z2, mix=FLAGS):
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            if c.name(x, -1, z) in ("grass_block", "dirt", "dirt_path", "coarse_dirt", "gravel"):
                mix_set(c, x, -1, z, mix)
                if c.name(x, 0, z) != "air":
                    c.set(x, 0, z, "air")


def harvest_hall(w, g):
    """The first house after the landing: a long hall of fieldstone and cream plaster under red tile, an open
    arch to the road. Elsie waits between it and the landing; the featured crop's board stands in its forecourt."""
    c, h = hall(w, "harvest_hall", ground=5, upper=4, jetty=1, ridge="x", roof=TILE, steep=False, infill=CREAM,
                ground_mix=FIELDSTONE, floor_mix=FLAGS, doors=[("south", 6, "arch")], seed=3)
    d = h.d
    forecourt(c, 2, 12, d, d + 3)
    door_lamps(c, 6, d - 1, 3, y=3)
    fk.chimney(c, 1, 2, h.eave, h.eave + 7, mix=BRICK, wide=True)
    for x in (2, 12):                                     # sheaves either side of the arch
        c.set(x, 0, d, "hay_block[axis=y]")
    c.mark("featured_board", 10, 0, d + 2)
    fk.prop(w, "farm_crates", *_at(c, 3, d + 1), yaw=fk.YAW[SITES["harvest_hall"][4]])
    w.mark("elsie", -300, BENCH_Y[0] + 1, 491, yaw=160)


def _at(c, x, z, y=0):
    wx, wy, wz = c.at(x, y, z)
    return wx + 0.5, wy, wz + 0.5


def cottage(w, name, seed):
    """A farmhand's cottage: one low storey of plaster on a stone foot, a steep thatch, a brick stack."""
    c, h = hall(w, name, ground=4, upper=0, ridge="x", roof=THATCH, steep=True, infill=CREAM, ground_mix=CREAM,
                floor_mix=PLANKS, doors=[("south", DOOR[name], "door")], seed=seed, gable="timber")
    fk.chimney(c, 1, 1, h.eave, h.eave + 6, mix=BRICK)
    c.set(DOOR[name] + 1, 2, h.d, "lantern[hanging=true]")
    for x in (1, 2, h.w - 2):                              # a strip of garden flowers under the windows
        if c.name(x, -1, h.d) == "grass_block" and c.is_air(x, 0, h.d):
            c.set(x, 0, h.d, ("poppy", "cornflower", "oxeye_daisy")[(x + seed) % 3])
    return c, h


def market_barn(w, g):
    """Hattie's barn: boards on a stone foot, a wide gate, a lean-to stall on the south end for the Seed Stall."""
    c, h = hall(w, "market_barn", ground=5, upper=0, ridge="x", roof=SHINGLE, steep=False, ground_mix=BOARDS,
                floor_mix=YARD, doors=[("south", 6, "gate")], seed=5, gable="timber", gable_window=False,
                blind=("north",))
    wd, d = h.w, h.d
    forecourt(c, 3, 13, d, d + 3, YARD)
    door_lamps(c, 6, d - 1, 5, y=4)
    for (x, z, y) in ((1, 1, 0), (2, 1, 0), (1, 2, 0), (1, 1, 1), (wd - 2, 1, 0), (wd - 2, 2, 0), (wd - 3, 1, 0),
                      (wd - 2, 1, 1), (2, 1, 1), (wd - 2, 3, 0)):
        c.set(x, y, z, "hay_block[axis=%s]" % ("x" if (x + z + y) % 2 else "y"))
    c.set(wd // 2, 4, d // 2, "lantern[hanging=true]")
    # the stall: a lean-to roof on two posts against the front, left of the gate
    for x in range(0, 5):
        c.set(x, 3, d + 1, slab("spruce", top=True))
        c.set(x, 3, d, stair("spruce", "south", top=False) if False else slab("spruce", top=True))
    for x in (0, 4):
        for y in (0, 1, 2):
            c.set(x, y, d + 1, "oak_fence")
    for x in (1, 2, 3):
        c.set(x, 0, d + 1, "stripped_spruce_wood[axis=x]")
    c.mark("seed_stall", 2, 0, d + 3)
    person(c, "hattie", 9, d + 3, yaw=fk.YAW["west"])
    fk.prop(w, "hand_cart", *_at(c, 14, d + 2), yaw=fk.YAW["west"])


def oven_house(w, g):
    """Bram's bakehouse on the stream: stone below, plaster above, red tile, a great brick stack that smokes, and
    the water wheel on its back wall in the race."""
    c, h = hall(w, "oven_house", ground=4, upper=3, jetty=1, ridge="x", roof=TILE, steep=False, infill=CREAM,
                ground_mix=FIELDSTONE, floor_mix=FLAGS, doors=[("south", 6, "door")], seed=7, blind=("north",))
    wd, d = h.w, h.d
    forecourt(c, 4, 9, d, d + 2)
    fk.chimney(c, wd - 3, 1, h.eave, h.eave + 8, mix=BRICK, wide=True)
    c.set(7, 2, d + 1, "lantern[hanging=true]")
    c.set(7, 3, d + 1, "oak_fence")
    # the wheel hangs behind the back wall (local z = -2), its axle through the wall
    wx, wy, wz = c.at(wd // 2, 3, -2)
    fk.prop(w, "water_wheel", wx + 0.5, wy, wz + 0.5, yaw=fk.YAW["north"], scale=3.0, raise_by=0.5 - 0.5 * 3.0)
    w.mark("water_wheel", wx, wy, wz, radius=4.1)
    c.set(wd // 2, 3, 0, fk.log("z"))
    c.set(wd // 2, 3, -1, fk.log("z"))
    person(c, "bram", 6, d + 3, yaw=fk.YAW["west"])
    for x in (2, 3):                                       # bread cooling on a board by the door
        c.set(x, 0, d, "oak_fence")
        c.set(x, 1, d, "oak_pressure_plate")


def hive_lodge(w, g):
    c, h = cottage(w, "hive_lodge", 11)
    person(c, "old_wren", DOOR["hive_lodge"], h.d + 2, yaw=fk.YAW["west"])


def pole_barn(w, g):
    """The hay barn: a thatch on oak posts, open all round, ricks under it."""
    name = "hay_barn"
    cx, cz, wd, dp, facing, bench = SITES[name]
    c = canvas(w, name)
    for x in range(-1, wd + 1):
        for z in range(-1, dp + 1):
            for y in range(0, 12):
                if c.name(x, y, z) != "air":
                    c.set(x, y, z, "air")
            if 0 <= x < wd and 0 <= z < dp:
                mix_set(c, x, -1, z, YARD)
    for x in (0, 4, 8, wd - 1):
        for z in (0, dp - 1):
            for y in range(0, 4):
                c.set(x, y, z, fk.log("y"))
    from build import gable_roof
    gable_roof(c, 0, 0, wd - 1, dp - 1, 4, THATCH, ridge_axis="x", overhang=1, steep=False,
               gable_fill=lambda x, y, z: None)
    for x in range(0, wd):
        c.set(x, 4, 0, fk.log("x"))
        c.set(x, 4, dp - 1, fk.log("x"))
    for (x, z, y) in [(a, b, 0) for a in range(1, 7) for b in range(2, 7)] + \
                     [(a, b, 1) for a in range(1, 6) for b in range(3, 6)] + [(a, 4, 2) for a in range(2, 5)]:
        c.set(x, y, z, "hay_block[axis=%s]" % ("x" if (x + z) % 3 else "z"))
    c.set(9, 3, dp // 2, "lantern[hanging=true]")
    c.mark(name, wd // 2, 0, dp // 2)
    fk.prop(w, "hand_cart", *_at(c, 10, dp // 2), yaw=fk.YAW["west"])


def tinker_shed(w, g):
    """Tobias's lean-to by the pumpkin patch: three board walls, a shingle that falls to the back, his poles and
    straw. Tobias stands in front of it."""
    name = "tinker_shed"
    cx, cz, wd, dp, facing, bench = SITES[name]
    c = canvas(w, name)
    for x in range(0, wd):
        for z in range(0, dp):
            mix_set(c, x, -1, z, YARD)
            wall = x in (0, wd - 1) or z == 0
            for y in range(0, 3):
                c.set(x, y, z, BOARDS.at(*c.at(x, y, z)) if wall and z < dp - 1 else "air")
            c.set(x, 3 if z >= 2 else 2, z, slab("spruce", top=z < 2) if z != 2 else slab("spruce", top=False))
    for x in (0, wd - 1):
        for y in range(0, 3):
            c.set(x, y, dp - 1, fk.log("y"))
    c.set(wd // 2, 2, dp - 2, "lantern[hanging=true]")
    c.set(1, 0, 1, "hay_block[axis=y]")
    c.set(2, 0, 1, "hay_block[axis=x]")
    c.set(wd - 2, 0, 1, "oak_fence")
    c.set(wd - 2, 1, 1, "oak_fence")
    c.mark(name, wd // 2, 0, dp // 2)
    person(c, "tobias", 3, dp + 2, yaw=fk.YAW["east"])
    fk.prop(w, "scarecrow", *_at(c, 6, dp + 1), yaw=fk.YAW["east"])


def old_granary(w, g):
    """Gus's granary: two tall storeys, stone and timber, under a steep dark shingle; the wart cellar lies under
    it (works.cellar)."""
    c, h = hall(w, "old_granary", ground=5, upper=5, jetty=1, ridge="x", roof=SHINGLE, steep=True, infill=CREAM,
                ground_mix=FIELDSTONE, floor_mix=PLANKS, doors=[("south", 7, "double")], seed=9)
    d = h.d
    forecourt(c, 4, 11, d, d + 3)
    door_lamps(c, 7, d - 1, 2, y=2)
    # the hoist: a beam out of the gable with a chain and a sack hook
    for z in range(d, d + 3):
        c.set(8, h.eave + 3, z, fk.log("z"))
    c.set(8, h.eave + 2, d + 2, "chain[axis=y]")
    c.set(8, h.eave + 1, d + 2, "chain[axis=y]")
    person(c, "gus", 11, d + 3, yaw=fk.YAW["west"])
    fk.prop(w, "farm_crates", *_at(c, 3, d + 1), yaw=fk.YAW["west"])


def mill(w, g):
    """The windmill at the top: a round tower, stone to the gallery, cream above, under a dark cap. The sails are a
    prop on its north face (they look down the whole valley); the plugin turns them."""
    cx, cz, wd, dp, facing, bench = SITES["mill"]
    y0 = BENCH_Y[bench] + 1
    high = 21

    def radius(dy):
        return 6.4 - dy * 0.105

    for dy in range(-1, high + 6):
        for dx in range(-8, 9):
            for dz in range(-8, 9):
                d = math.hypot(dx, dz)
                x, y, z = cx + dx, y0 + dy, cz + dz
                if dy < high:
                    r = radius(max(dy, 0))
                    if d > r + (1.2 if dy == 7 else 0):
                        if d <= r + 3 and dy >= 0 and w.name(x, y, z) != "air":
                            w.set(x, y, z, "air")
                        continue
                    if d > r:                                       # the gallery round the tower
                        w.set(x, y, z, "spruce_slab[type=top]")
                        continue
                    shell = d > r - 1.2
                    if dy == -1:
                        w.set(x, y, z, FLAGS.at(x, y, z))
                    elif shell:
                        band = dy in (7, 14)
                        w.set(x, y, z, fk.log("y", "stripped_oak") if band else
                              (FIELDSTONE.at(x, y, z) if dy < 7 else "white_terracotta"))
                    else:
                        w.set(x, y, z, "spruce_planks" if dy in (7, 14) else "air")
                else:                                               # the cap: a cone of dark boards
                    r = (radius(high) + 1.0) * (1.0 - (dy - high) / 5.5)
                    if d <= r:
                        w.set(x, y, z, "dark_oak_planks" if d > r - 1.3 or dy == high else "air")
                    elif d <= r + 0.8:
                        w.set(x, y, z, "dark_oak_slab[type=bottom]")
    for (dx, dz, face) in ((-1, 0, "west"), (1, 0, "east"), (0, 1, "south")):     # windows; the door is west
        for dy in (10, 17):
            r = int(radius(dy))
            w.set(cx + dx * r, y0 + dy, cz + dz * r, "glass_pane")
    r0 = int(radius(0))
    for dy in (0, 1):
        for dx in (-r0 - 1, -r0, -r0 + 1):
            w.set(cx + dx, y0 + dy, cz, "air")
    fk.door(Canvas(w, cx - r0, y0, cz, 0), 0, 0, 0, "west", wood="oak")
    w.set(cx - r0 - 1, y0 + 3, cz - 1, "lantern[hanging=true]")
    w.set(cx - r0 - 1, y0 + 4, cz - 1, "oak_fence")
    for dx in range(-7, -4):
        for dz in range(-2, 3):
            if w.name(cx + dx, y0 - 1, cz + dz) in ("grass_block", "dirt_path"):
                w.set(cx + dx, y0 - 1, cz + dz, FLAGS.at(cx + dx, y0, cz + dz))
    hub = y0 + 16
    out = 8                                                # the sails turn this far north of the tower's axis
    for dz in range(int(radius(16)), out):
        w.set(cx, hub, cz - dz, fk.log("z", "stripped_oak"))
    e = fk.prop(w, "mill_sails", cx + 0.5, hub, cz - out + 0.5, yaw=fk.YAW["north"], scale=6.5,
                raise_by=0.5 - 0.5 * 6.5)
    w.mark("mill_sails", cx, hub, cz - out, radius=round(1.45 * e["scale"], 1))
    w.mark("mill", cx, y0, cz)
    w.mark("miller", cx - r0 - 4, y0, cz + 2, yaw=fk.YAW["west"])


def glasshouse_site(w, g):
    """The plot kept for the endgame: a low wall round an empty lawn, one gap, nothing inside."""
    x1, z1, x2, z2 = site_box("glasshouse_site")
    y = BENCH_Y[SITES["glasshouse_site"][5]] + 1
    gx, gz = front("glasshouse_site", 0)
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            if x in (x1, x2) or z in (z1, z2):
                if abs(z - gz) <= 1 and x == x2:
                    continue
                w.set(x, y, z, FIELDSTONE.at(x, y, z))
                if (x + z) % 4 == 0:
                    w.set(x, y + 1, z, "cobblestone_wall")
    w.mark("glasshouse_site", (x1 + x2) // 2, y, (z1 + z2) // 2, box=[x1, z1, x2, z2])


def build(w, g):
    harvest_hall(w, g)
    c, h = cottage(w, "cottage_low", 1)
    market_barn(w, g)
    c, h = cottage(w, "cottage_well", 2)
    oven_house(w, g)
    hive_lodge(w, g)
    pole_barn(w, g)
    tinker_shed(w, g)
    old_granary(w, g)
    mill(w, g)
    glasshouse_site(w, g)
