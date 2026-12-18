"""Clucksworth: the farmland in the south-west, on the plain the Millrace waters.

The farm road comes down from Lullvane's Farm Gate, meets the ring road at Clucksworth Green and runs on to the
bridge and Farmer's Leap. East of it stands the great barn with its yard, the stable (the Farmer hands out the first
horse there) and the stock pens; the farmhouse looks at the ring road. Lark's house and paddock lie north of the
green, the water mill west of it on the Millrace, the windmill on the foothill beyond. Round all of it the fields:
strips of wheat, roots and fallow between ditches, hedges and dry stone walls, an orchard on the eastern slope.

The fields are real farmland with grown crops: AetherionFarming keeps it from being trampled and replants.
"""
import math

import numpy as np
from scipy import ndimage

import kit
import land
import mine
import plan as P
import town as T
from build import Canvas, Mix, mix_set, stair, slab
from noise import Rng, hash01

Y = 70
BARN = (-197, 116, -178, 140, "west")
HOUSE = (-192, 103, -182, 111, "north")
STABLE = (-209, 143, -197, 149, "north")
LARK = (-205, 78, -197, 86, "east")
PADDOCK = (-216, 82, 8)
MILL = (-237, 103, -229, 113, "east")
WINDMILL = (-288, 108)
WIND_Y = 79
PENS = (-172, 114)                              # the stock yard's low corner
GREEN = (-214, 94, -201, 103)
ORCHARD = (-147, 102, -134, 150)
# fields: (x1, z1, x2, z2, the strips' axis, what bounds it)
FIELDS = [
    (-230, 50, -194, 72, "x", "hedge"),
    (-172, 46, -150, 64, "z", "hedge"),
    (-178, 68, -150, 92, "x", "wall"),
    (-172, 134, -150, 148, "z", "fence"),
    (-208, 152, -182, 192, "z", "hedge"),
    (-178, 152, -150, 172, "x", "hedge"),
    (-178, 176, -152, 194, "x", "fence"),
    (-236, 116, -224, 128, "z", "wall"),
]
STAGES = {
    "farmer": (-199, 121, "west"),
    "lark": (-194, 82, "east"),
    "pet_scout": (-170, 93, "south"),
    "chicken_keeper": (-175, 110, "north"),
}

BARNSTYLE = kit.Style("barn", kit.FIELDSTONE, "cobblestone", "dark_oak", Mix([("spruce_planks", 5),
                      ("dark_oak_planks", 1.4)], scale=1.8, seed=901), kit.SHINGLE, base2=kit.ROUGH, wood="dark_oak",
                      shutter="spruce", door="spruce")
FARMPAL = [
    (kit.STYLES["craft"], 3.0),
    (kit.STYLES["craft"].but(plaster=kit.DAUB), 2.0),
    (kit.STYLES["boards"], 1.6),
    (kit.STYLES["merchant"].but(roof=kit.SHINGLE), 1.2),
]
MILLSTYLE = kit.Style("mill", kit.STONE, "stone_bricks", "stripped_dark_oak", kit.WHITE, kit.SHINGLE.but(eave=True),
                      base2=kit.ROUGH)
YARDMIX = mine.YARDMIX
PATHMIX = Mix([("coarse_dirt", 4), ("dirt_path", 3), ("gravel", 1.5)], scale=1.6, seed=903)
CROPS = [("wheat[age=7]", 6.0), ("wheat[age=5]", 1.2), ("carrots[age=7]", 1.4), ("potatoes[age=7]", 1.4),
         ("beetroots[age=3]", 1.0), ("fallow", 1.3)]
SOIL = ("grass_block", "dirt", "coarse_dirt", "moss_block", "podzol")


def _lot(spec, kind="civic"):
    return T.Lot(spec[0], spec[1], spec[2], spec[3], spec[4], 2, kind)


def _cottages(g):
    """The cottages along the farm road: two at the north entry, one by the stable. The two that stood west of the
    road between the farm yard and the Millrace (z 114 and z 127, lots 60 and 61) went in December 2026: they hid
    the water mill from the yard and the south road and crowded the green. The others keep their lot ids."""
    lots = []
    road = g.h2 >= 0
    for i, (za, side) in [(2, (67, 1)), (3, (79, 1)), (4, (152, 1))]:
        zm = za + 3
        xs = np.nonzero(road[zm - P.Z0, -260 - P.X0:-150 - P.X0])[0]
        if not xs.size:
            continue
        lo, hi = int(xs.min()) - 260, int(xs.max()) - 260
        lot = T.Lot(lo - 12, za, lo - 5, za + 6, "east", 2) if side < 0 else T.Lot(hi + 5, za, hi + 12, za + 6,
                                                                                  "west", 2)
        lot.id = 60 + i
        lot.role = "cottage"
        lots.append(lot)
    return lots


def plan(g):
    XI, ZI = land.XI, land.ZI
    dry = g.water < -900
    road = g.h2 >= 0
    road_d = ndimage.distance_transform_edt(~road)
    water_d = ndimage.distance_transform_edt(dry)
    g.farm_cottages = _cottages(g)
    plots = [BARN, HOUSE, STABLE, LARK, MILL] + [(l.x1, l.z1, l.x2, l.z2, l.face) for l in g.farm_cottages]
    for (x1, z1, x2, z2, _) in plots:
        g.level(x1, z1, x2, z2, Y, margin=2)
    g.level(PENS[0], PENS[1], PENS[0] + 25, PENS[1] + 16, Y, margin=3)
    # the mill's race: the bank between the Millrace and the wheel's wall becomes water, at the river's level
    mx, mz = MILL[0], MILL[1] + (MILL[3] - MILL[1] + 1) // 2
    race = np.zeros_like(road)
    level = None
    for z in range(mz - 3, mz + 4):
        row = g.water[z - P.Z0]
        wet = [x for x in range(mx - 16, mx) if row[x - P.X0] > -900]
        if not wet:
            continue
        race[z - P.Z0, max(wet) + 1 - P.X0:mx - P.X0] = True
        level = max(level or -999, int(row[max(wet) - P.X0]))
    if level is not None:
        g.water[race] = level
        g.bed[race] = level - 1.4
        g.use[race] = land.WATER
    g.mill_race, g.mill_race_level = race, level
    yard = (XI >= -214) & (XI <= -195) & (ZI >= 112) & (ZI <= 150) & ~road & dry
    g.Hf[yard] = Y
    g.use[yard & (g.use == land.FREE)] = land.SITE
    g.farm_yard = yard
    px, pz, pr = PADDOCK
    pad = np.hypot(XI - px, ZI - pz) <= pr + 1
    g.Hf[pad] = Y
    g.use[pad & (g.use == land.FREE)] = land.YARD
    gx1, gz1, gx2, gz2 = GREEN
    green = (XI >= gx1) & (XI <= gx2) & (ZI >= gz1) & (ZI <= gz2) & ~road
    g.use[green & (g.use == land.FREE)] = land.YARD
    # the windmill's knoll
    wx, wz = WINDMILL
    d = np.hypot(XI - wx, ZI - wz)
    wgt = 1 - land.smooth(d, 5, 26)
    g.Hf[:] = g.Hf * (1 - wgt) + WIND_Y * wgt
    g.use[(d < 7) & (g.use == land.FREE)] = land.SITE
    # the fields: level ground off the road and the water
    g.farm_fields = []
    taken = np.zeros_like(road)
    for (x1, z1, x2, z2, _) in plots:
        taken[z1 - 3 - P.Z0:z2 + 4 - P.Z0, x1 - 3 - P.X0:x2 + 4 - P.X0] = True
    taken[PENS[1] - 2 - P.Z0:PENS[1] + 19 - P.Z0, PENS[0] - 2 - P.X0:PENS[0] + 28 - P.X0] = True
    for i, (x1, z1, x2, z2, axis, bound) in enumerate(FIELDS):
        box = (XI >= x1) & (XI <= x2) & (ZI >= z1) & (ZI <= z2)
        ok = box & dry & (road_d > 4.2) & (water_d > 3.2) & (np.abs(g.Hf - Y) < 0.75) & ~taken & \
            np.isin(g.use, (land.FREE, land.BANK))
        lab, n = ndimage.label(ok)
        if n > 1:                                                        # one piece: the biggest
            sizes = ndimage.sum(ok, lab, range(1, n + 1))
            ok = lab == (1 + int(np.argmax(sizes)))
        ok = ndimage.binary_opening(ok, structure=np.ones((3, 3), bool))
        g.Hf[ok] = Y
        g.use[ok] = land.FIELD
        g.farm_fields.append((ok, axis, bound, 9100 + i))
    ox1, oz1, ox2, oz2 = ORCHARD
    orch = (XI >= ox1) & (XI <= ox2) & (ZI >= oz1) & (ZI <= oz2) & dry & (road_d > 4) & (g.use == land.FREE)
    g.use[orch] = land.YARD
    g.farm_orchard = orch


# ------------------------------------------------------------------------------------------------ fields
def field(w, g, mask, axis, bound, seed):
    """One field: strips of crops between balks and ditches, a hedge, wall or fence round it."""
    rng = Rng(seed)
    zs, xs = np.nonzero(mask)
    if not zs.size:
        return 0
    inner = ndimage.binary_erosion(mask, structure=np.ones((3, 3), bool))
    rim = mask & ~inner
    z0, z1, x0, x1 = int(zs.min()), int(zs.max()), int(xs.min()), int(xs.max())
    lines = range(z0, z1 + 1) if axis == "x" else range(x0, x1 + 1)
    plan_of = {}
    pos, k = (z0 if axis == "x" else x0) + 1, 0
    end = z1 if axis == "x" else x1
    while pos < end:
        wd = rng.int(4, 7)
        crop = rng.weighted(CROPS)
        for i in range(wd):
            plan_of[pos + i] = crop
        pos += wd
        plan_of[pos] = "ditch" if k % 2 == 0 else "balk"
        pos += 1
        k += 1
    farmland = w.id("farmland[moisture=7]")
    n = 0
    for iz, ix in zip(zs.tolist(), xs.tolist()):
        x, z = ix + P.X0, iz + P.Z0
        if not w.inside(x, Y, z) or rim[iz, ix]:
            continue
        what = plan_of.get(iz if axis == "x" else ix, "balk")
        if what == "ditch":
            if all(inner[iz + a, ix + b] or mask[iz + a, ix + b] for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))) \
                    and inner[iz, ix]:
                w.set(x, Y, z, "water")
                w.set(x, Y - 1, z, "clay" if hash01(x, 1, z, seed) < 0.5 else "gravel")
            else:
                w.set(x, Y, z, "coarse_dirt")
        elif what == "balk":
            w.set(x, Y, z, "grass_block" if hash01(x, 2, z, seed) < 0.7 else "coarse_dirt")
            if hash01(x, 3, z, seed) < 0.3:
                w.set(x, Y + 1, z, "short_grass")
        elif what == "fallow":
            w.set(x, Y, z, "coarse_dirt" if hash01(x, 4, z, seed) < 0.6 else "grass_block")
            r = hash01(x, 5, z, seed)
            if r < 0.035:
                w.set(x, Y + 1, z, "hay_block[axis=%s]" % ("x" if axis == "x" else "z"))
            elif r < 0.2 and w.name(x, Y, z) == "grass_block":
                w.set(x, Y + 1, z, "short_grass")
        else:
            w.blocks[Y - w.y0, z - w.z0, x - w.x0] = farmland
            w.set(x, Y + 1, z, what)
            n += 1
    # the bound: a hedge with a few gaps, a dry stone wall, or a fence
    for iz, ix in zip(*[a.tolist() for a in np.nonzero(rim)]):
        x, z = ix + P.X0, iz + P.Z0
        if not w.inside(x, Y, z):
            continue
        gap = hash01(x // 3, 6, z // 3, seed) < 0.06
        if bound == "hedge":
            w.set(x, Y, z, "grass_block")
            if not gap:
                leaf = "oak_leaves" if hash01(x // 5, 7, z // 5, seed) < 0.75 else "azalea_leaves"
                w.set(x, Y + 1, z, leaf + "[persistent=true]")
                if hash01(x, 8, z, seed) < 0.3:
                    w.set(x, Y + 2, z, leaf + "[persistent=true]")
        elif bound == "wall":
            w.set(x, Y, z, "coarse_dirt" if hash01(x, 9, z, seed) < 0.4 else "grass_block")
            if not gap:
                w.set(x, Y + 1, z, "mossy_cobblestone_wall" if hash01(x, 10, z, seed) < 0.3 else "cobblestone_wall")
        else:
            w.set(x, Y, z, "grass_block")
            if not gap:
                w.set(x, Y + 1, z, "spruce_fence")
    c = Canvas(w, 0, 0, 0)
    cz, cx = int(zs.mean()), int(xs.mean())
    if inner[cz, cx]:
        kit.note(c, "scarecrow", cx + P.X0, Y + 1, cz + P.Z0)
    return n


# ------------------------------------------------------------------------------------------------ buildings
def barn(w):
    """The great barn: stone below, boards above, a porch for the wagons in the middle of its long side."""
    lot = _lot(BARN)
    c = lot.canvas(w, Y)
    W, D = lot.w, lot.d                                                  # 25 x 20
    b = kit.Building(c, BARNSTYLE, seed=911, ground=5, storey=5, lit=False)
    b.role = "barn"
    b.wing(0, 0, W - 1, D - 4, floors=2, stone=1, axis="x", prof="plain", roof="half")
    b.wing(W // 2 - 3, D - 8, W // 2 + 3, D - 1, floors=2, stone=1, axis="z", prof="plain")
    b.door(wing=1, wide=3)
    b.door(wing=0, face="north", wide=1)
    b.build()
    mx = W // 2
    for x in range(mx - 1, mx + 2):                                      # the wagon door: three wide, four high
        for yy in range(1, 5):
            c.set(x, yy, D - 1, "air")
        c.set(x, 5, D - 1, "dark_oak_log[axis=x]")
    for x in range(mx - 2, mx + 3):                                      # the porch is one room with the barn
        for z in range(D - 8, D - 1):
            for yy in range(1, 5):
                if c.name(x, yy, z) not in ("air",) and abs(x - mx) <= 2 and z < D - 1:
                    c.set(x, yy, z, "air")
    kit.note(c, "wagon", mx, 1, D - 4, face="south")
    kit.note(c, "haystack", 3, 1, 3)
    kit.note(c, "haystack", W - 4, 1, 3)
    kit.note(c, "sacks", 3, 1, D - 7)
    kit.note(c, "sign", mx + 3, 4, D, face="south", text="barn")
    kit.lamp(c, mx - 2, 4, D, "wall", back="north")
    kit.lamp(c, mx + 2, 4, D, "wall", back="north")
    kit.lamp(c, mx, 4, D - 5, "hang")
    return b


def farmhouse(w):
    lot = _lot(HOUSE)
    c = lot.canvas(w, Y)
    W, D = lot.w, lot.d                                                  # 11 x 9
    b = kit.Building(c, kit.STYLES["craft"].but(roof=kit.REDTILE), seed=913, ground=5, storey=4)
    b.role = "home"
    b.wing(0, 0, W - 1, D - 3, floors=2, stone=1, axis="x", prof="tall")
    b.wing(0, 2, 5, D - 1, floors=2, stone=1, axis="z", jetty={"south": 1}, prof="flare")
    b.door(wing=0, at=W - 3)
    b.chimney(W - 3, 2, rise=3)
    b.build()
    kit.note(c, "bench", W - 2, 1, D - 1, face="south")
    return b


def stable(w):
    lot = _lot(STABLE)
    c, W, D, zf = mine.open_shed(w, lot, Y, BARNSTYLE, 915, axis="x", high=4)
    for x in (4, 8):                                                     # three boxes
        for z in range(1, zf):
            c.set(x, 1, z, "spruce_fence")
    kit.note(c, "stable", 2, 1, 2, face="south")
    kit.note(c, "stable", 6, 1, 2, face="south")
    kit.note(c, "haystack", 10, 1, 2)
    kit.note(c, "trough", 6, 1, zf + 2, face="south")
    kit.note(c, "horse", 6, 1, zf + 4)
    kit.lamp(c, W // 2, 4, zf - 2, "hang")
    return c


def pens(w, g):
    """The stock yard: eight pens in two rows on an alley, each five by five inside its fence."""
    c = Canvas(w, 0, 0, 0)
    x0, z0 = PENS
    kinds = [("chickens_n", "CHICKEN", 4), ("chickens_s", "CHICKEN", 3), ("sheep_n", "SHEEP", 3),
             ("sheep_s", "SHEEP", 3), ("pigs_n", "PIG", 2), ("pigs_s", "PIG", 2), ("cows_n", "COW", 2),
             ("cows_s", "COW", 2)]
    floor = {"CHICKEN": Mix([("coarse_dirt", 3), ("grass_block", 2), ("podzol", 1)], scale=1.5, seed=921),
             "SHEEP": Mix([("grass_block", 5), ("coarse_dirt", 1)], scale=1.8, seed=923),
             "PIG": Mix([("mud", 3), ("coarse_dirt", 2), ("packed_mud", 1)], scale=1.6, seed=925),
             "COW": Mix([("grass_block", 3), ("coarse_dirt", 2), ("podzol", 0.6)], scale=1.8, seed=927)}
    marks = []
    for x in range(x0, x0 + 25):
        for z in range(z0, z0 + 17):
            w.set(x, Y, z, PATHMIX.at(x, Y, z))
            for yy in range(Y + 1, Y + 5):
                if not w.is_air(x, yy, z):
                    w.set(x, yy, z, "air")
    for i, (name, animal, count) in enumerate(kinds):
        col, rw = i // 2, i % 2
        x1, z1 = x0 + col * 6, z0 + rw * 10
        for x in range(x1, x1 + 7):
            for z in range(z1, z1 + 7):
                ring = x in (x1, x1 + 6) or z in (z1, z1 + 6)
                if ring:
                    w.set(x, Y + 1, z, "spruce_fence")
                else:
                    w.set(x, Y, z, floor[animal].at(x, Y, z))
        gz = z1 + 6 if rw == 0 else z1
        w.set(x1 + 3, Y + 1, gz, "spruce_fence_gate[facing=south,in_wall=false,open=false,powered=false]")
        for (px, pz) in ((x1, z1), (x1 + 6, z1), (x1, z1 + 6), (x1 + 6, z1 + 6)):
            w.set(px, Y + 2, pz, "spruce_fence")
        bz = z1 + 1 if rw == 0 else z1 + 5                               # a shelter on the far side: a roof on posts
        for x in range(x1 + 1, x1 + 6):
            w.set(x, Y + 3, bz, slab("spruce"))
            w.set(x, Y + 3, bz + (1 if rw == 0 else -1), slab("spruce", top=False) if x % 2 else slab("dark_oak"))
        for px in (x1 + 1, x1 + 5):
            for yy in (Y + 1, Y + 2):
                w.set(px, yy, bz + (1 if rw == 0 else -1), "spruce_fence")
        kit.note(c, "trough", x1 + 2, Y + 1, z1 + 3, kind=animal.lower())
        marks.append(dict(name=name, animal=animal, count=count, x=x1 + 3.5, y=Y + 1, z=z1 + 3.5, radius=2.5))
    w.marks["pens"] = marks
    kit.lamp(c, x0 - 1, Y + 1, z0 + 8, "post")
    kit.lamp(c, x0 + 25, Y + 1, z0 + 8, "post")
    kit.note(c, "coop", x0 - 3, Y + 1, z0 + 2, face="south")


def larks(w, g):
    """Lark's house and the paddock where his pets run."""
    lot = _lot(LARK)
    c = lot.canvas(w, Y)
    W, D = lot.w, lot.d                                                  # 9 x 9
    b = kit.Building(c, kit.STYLES["merchant"].but(roof=kit.TEAL, plaster=kit.CREAM), seed=931, ground=5, storey=4)
    b.role = "home"                                                      # Lark lives here; the pets live outside
    b.wing(0, 0, W - 1, D - 2, floors=2, stone=1, axis="z", jetty={"south": 1}, prof="flare")
    b.door(at=2)
    b.dormer(face="east", at=3) if False else None
    b.chimney(2, 3, rise=3)
    b.build()
    kit.note(c, "sign", 2, 4, D, face="south", text="pets")
    kit.note(c, "birdcage", W - 2, 1, D, face="south")
    c0 = Canvas(w, 0, 0, 0)
    px, pz, pr = PADDOCK
    for dx in range(-pr - 1, pr + 2):
        for dz in range(-pr - 1, pr + 2):
            d = math.hypot(dx, dz)
            x, z = px + dx, pz + dz
            if d <= pr + 0.5 and w.name(x, Y, z) in SOIL:
                w.set(x, Y, z, "grass_block" if hash01(x, 1, z, 933) < 0.8 else "coarse_dirt")
            if pr - 0.5 < d <= pr + 0.5 and w.is_air(x, Y + 1, z):
                if dx == pr and abs(dz) <= 0:
                    w.set(x, Y + 1, z, "spruce_fence_gate[facing=east,in_wall=false,open=false,powered=false]")
                else:
                    w.set(x, Y + 1, z, "spruce_fence")
    for (dx, dz) in ((-1, -2), (0, -1), (1, -2), (0, -3), (-1, -3)):     # a small pond
        w.set(px + dx, Y, pz + dz, "water")
        w.set(px + dx, Y - 1, pz + dz, "clay")
    for k, (dx, dz) in (("petperch", (3, 3)), ("petperch", (-4, 2)), ("kennel", (-3, -4)), ("kennel", (4, -3)),
                        ("birdbath", (0, 4))):
        kit.note(c0, k, px + dx, Y + 1, pz + dz)
    return b


def watermill(w, g):
    """The mill on the Millrace: stone below, a white frame above, the wheel on its river side."""
    lot = _lot(MILL)
    c = lot.canvas(w, Y)
    W, D = lot.w, lot.d                                                  # 11 x 9
    b = kit.Building(c, MILLSTYLE, seed=941, ground=5, storey=4)
    b.role = "mill"
    b.wing(0, 0, W - 1, D - 2, floors=2, stone=1, axis="x", prof="tall")
    b.door(at=3)
    b.dormer(at=W - 4)
    b.build()
    # the wheel: an undershot one in the race, its hub three over the ground so its rim dips into the water
    hub = (g.mill_race_level or Y + 1) - Y + 2
    # (round islewalk) turned half round: the race runs south here, and at yaw 90 (face "north") the wheel's foot
    # moved north, against the water; the timber mill's stream runs north and keeps its wheel as it was
    kit.note(c, "waterwheel", W // 2, hub, -2, face="south", size=5)
    kit.note(c, "millstone", W - 2, 1, D, face="south")
    kit.note(c, "sacks", W - 4, 1, D)
    kit.note(c, "sign", 3, 4, D - 1, face="south", text="mill")
    kit.lamp(c, 2, 3, D - 1, "wall", back="north")
    c.set(W // 2, hub, -1, "dark_oak_log[axis=z]")                       # the axle into the wall
    return b


def windmill(w, g):
    """The windmill on the foothill: a round tower of fieldstone, whitewashed above its gallery, a boarded cap."""
    cx, cz = WINDMILL
    y0 = WIND_Y
    c = Canvas(w, 0, 0, 0)
    H = 20
    r0, r1 = 4.4, 2.9

    def rad(k):
        return r0 - (r0 - r1) * min(1.0, k / float(H))
    for dx in range(-7, 8):
        for dz in range(-7, 8):
            d = math.hypot(dx, dz)
            x, z = cx + dx, cz + dz
            if d <= 6.3 and w.name(x, y0, z) in SOIL:
                w.set(x, y0, z, YARDMIX.at(x, y0, z))
            if d <= r0 + 0.4:
                for y in range(y0 - 3, y0 + 1):
                    mix_set(c, x, y, z, kit.ROUGH)
    for k in range(1, H + 1):
        r = rad(k)
        for dx in range(-6, 7):
            for dz in range(-6, 7):
                d = math.hypot(dx, dz)
                if d > r + 0.35:
                    continue
                x, y, z = cx + dx, y0 + k, cz + dz
                if d > r - 0.95:
                    mix_set(c, x, y, z, kit.FIELDSTONE if k <= 5 else kit.WHITE)
                elif k in (7, 13):
                    w.set(x, y, z, "spruce_planks")
                else:
                    w.set(x, y, z, "air")
    for y in (y0 + 1, y0 + 2):                                           # the door, east
        w.set(cx + int(r0), y, cz, "air")
        w.set(cx + int(r0) - 1, y, cz, "air")
    w.set(cx + int(r0), y0 + 1, cz, "spruce_door[facing=west,half=lower,hinge=left,open=false,powered=false]")
    w.set(cx + int(r0), y0 + 2, cz, "spruce_door[facing=west,half=upper,hinge=left,open=false,powered=false]")
    for k in (10, 16):                                                   # windows to the four winds
        r = int(round(rad(k)))
        for (dx, dz) in ((r, 0), (-r, 0), (0, r), (0, -r)):
            if (dx, dz) == (r, 0) and k == 16:
                continue
            w.set(cx + dx, y0 + k, cz + dz, "glass_pane")
    g_y = y0 + 7                                                         # the gallery on brackets
    rg = rad(7)
    for dx in range(-8, 9):
        for dz in range(-8, 9):
            d = math.hypot(dx, dz)
            x, z = cx + dx, cz + dz
            if rg + 0.35 < d <= rg + 2.3:
                w.set(x, g_y, z, "spruce_planks" if (dx + dz) % 4 else "dark_oak_planks")
                if d > rg + 1.3:
                    w.set(x, g_y + 1, z, "spruce_fence")
                if rg + 0.35 < d <= rg + 1.35 and (abs(dx) == abs(dz) or dx == 0 or dz == 0):
                    f = ("east" if dx < 0 else "west") if abs(dx) >= abs(dz) else ("south" if dz < 0 else "north")
                    w.set(x, g_y - 1, z, stair("dark_oak", f, top=True))
    for y in (g_y + 1, g_y + 2):                                         # a door onto the gallery, south
        w.set(cx, y, cz + int(round(rg)), "air")
    top = y0 + H                                                         # the cap: boards, a low dome
    for i, r in enumerate((r1 + 0.9, r1 + 0.5, r1 + 0.1, r1 - 0.8, r1 - 1.9)):
        for dx in range(-6, 7):
            for dz in range(-6, 7):
                d = math.hypot(dx, dz)
                if d <= r + 0.3:
                    x, y, z = cx + dx, top + 1 + i, cz + dz
                    edge = d > r - 0.8
                    if i == 0:
                        w.set(x, y, z, "dark_oak_planks" if edge else "spruce_planks")
                    elif edge or i >= 3:
                        w.set(x, y, z, "spruce_planks" if hash01(x, y, z, 951) < 0.75 else "dark_oak_planks")
                    else:
                        w.set(x, y, z, "air")
    for dx in range(int(r1), int(r1) + 4):                               # the windshaft, east
        w.set(cx + dx, top + 2, cz, "dark_oak_log[axis=x]")
    kit.note(c, "windsails", cx + int(r1) + 4, top + 2, cz, face="east")
    for dx in range(-int(r1) - 3, -int(r1) + 1):                         # the tail pole, west
        w.set(cx + dx, top + 2, cz, "spruce_fence")
    kit.lamp(c, cx + int(r0) + 1, y0 + 3, cz + 1, "wall", back="west")
    w.marks["windmill"] = [cx, y0 + 1, cz]


def green(w, g, lib, rng):
    """Clucksworth Green: grass, the well, the old oak with a bench round it."""
    import flora
    c = Canvas(w, 0, 0, 0)
    x1, z1, x2, z2 = GREEN
    kit.note(c, "well", x2 - 3, Y + 1, z2 - 2)
    kit.note(c, "signpost", x2 + 1, Y + 1, z1 + 4, text="lullvane|mill|leap")
    tr = lib.pick("oak", rng, 11, 16) if lib else None
    if tr is not None:
        flora.stamp(w, tr, x1 + 5, Y + 1, z1 + 4, r=rng.int(0, 3))
    kit.note(c, "treebench", x1 + 5, Y + 1, z1 + 6)
    kit.lamp(c, x2, Y + 1, z2, "post")


def orchard(w, g, rng):
    import flora
    zs, xs = np.nonzero(g.farm_orchard)
    cells = set(zip(xs.tolist(), zs.tolist()))
    n = 0
    x1, z1, x2, z2 = ORCHARD
    for x in range(x1 + 2, x2 - 1, 6):
        for z in range(z1 + 2, z2 - 1, 6):
            xx = x + (2 if ((z - z1) // 6) % 2 else 0)
            if (xx - P.X0, z - P.Z0) not in cells or not w.inside(xx, Y, z):
                continue
            y = int(g.H[z - P.Z0, xx - P.X0])
            if w.name(xx, y, z) not in SOIL:
                continue
            if flora.small_tree(w, xx, y + 1, z, rng, rng.weighted([("apple", 3), ("pear", 1.5), ("plum", 1.2)]),
                                size=1.15):
                n += 1
    return n


def yard(w, g):
    c = Canvas(w, 0, 0, 0)
    zs, xs = np.nonzero(g.farm_yard)
    for iz, ix in zip(zs.tolist(), xs.tolist()):
        x, z = ix + P.X0, iz + P.Z0
        if w.inside(x, Y, z) and w.name(x, Y, z) in SOIL and hash01(x, 2, z, 961) < 0.9:
            w.set(x, Y, z, YARDMIX.at(x, Y, z))
    for name, (x, z, facing) in STAGES.items():
        kit.note(c, "stage", x, Y + 1, z, name=name, facing=facing)
    kit.note(c, "wagon", -203, Y + 1, 136, face="north")
    kit.note(c, "haycart", -168, Y + 1, 96, face="east")
    kit.note(c, "dungheap", -200, Y + 1, 141)
    for (x, z) in ((-200, 114), (-196, 141), (-178, 112), (-196, 90), (-184, 100)):
        kit.lamp(c, x, Y + 1, z, "post")


def build(w, g, log=print):
    import flora
    rng = Rng(9001)
    yard(w, g)
    n = 0
    for (mask, axis, bound, seed) in g.farm_fields:
        n += field(w, g, mask, axis, bound, seed)
    barn(w)
    farmhouse(w)
    stable(w)
    pens(w, g)
    larks(w, g)
    watermill(w, g)
    windmill(w, g)
    k = 0
    for lot in g.farm_cottages:
        T.house(w, mine.Spot(Y, 91), lot, FARMPAL, rng, tall=0.0, ground=4)
        k += 1
    lib = None
    try:
        lib = flora.Library()
    except Exception:
        lib = None
    flora.prepare(w)
    flora.guard(w)
    green(w, g, lib, rng)
    t = orchard(w, g, rng)
    log("clucksworth: %d cells of crops in %d fields, %d cottages, %d orchard trees" % (n, len(g.farm_fields), k, t))
