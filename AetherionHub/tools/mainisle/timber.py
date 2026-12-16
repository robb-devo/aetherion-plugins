"""The timber yard in the Eastwood: where the capital's beams come from.

The timber road crosses the Eastbrook on its bridge and runs along the yard's south side before it climbs through the
wood to Forager's Leap. On the brook stands the sawmill: the wheel house (stone below, boards above, the wheel in a
walled race on its brook side) and the open saw hall north of it, where the logs come in over the slip. Behind them
the log decks, sorted by wood, and the sawpit of the days before the wheel. The Timber Clerk keeps the tally in the
office by the gate; the Lumberjack lives in the log lodge at the wood's edge. Up the road lies the Cut, this year's
felling, and beyond it the Forager's hollow under its great mushrooms.

Logs here are scenery made of real logs. None of them touches a leaf (the felling rule: a log that touches leaves
is a tree), and flora.guard keeps the wood's crowns two blocks off them.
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
WHEEL = (187, -199, 198, -192, "east")          # the wheel house
HALL = (187, -211, 197, -200, "east")           # the saw hall
OFFICE = (205, -200, 213, -193, "south")
LODGE = (224, -207, 236, -198, "south")
STORE = (232, -179, 242, -173, "north")        # south of the road, on the drying yard
SOUTH = (227, -182, 246, -170)                  # the drying yard
SY = 71
BOX = (186, -222, 251, -187)                    # the yard lies in here, as far as the ground is low
RACE = (-200, -191, 186)                        # the wheel's race: z1, z2, its mill-side column
DECKS = [                                       # x, z, axis, length, width, wood, height
    (201, -219, "x", 9, 4, "spruce", 3),
    (201, -213, "x", 8, 3, "dark_oak", 3),
    (214, -219, "x", 8, 4, "oak", 3),
    (214, -213, "x", 6, 3, "oak", 2),
    (225, -217, "z", 6, 3, "spruce", 2),
]
PIT = (213, -206, 218, -204)                    # the sawpit
GATE = (216, 222)                               # its posts' x
CUT = (282, -210, 11.0, 7.0)                    # this year's felling: centre, radii
HOLLOW = (305, -195, 6.0)                       # the Forager's hollow
STAGES = {                                      # NPC id -> (x, z, facing)
    "timber_clerk": (209, -191, "south"),
    "lumberjack": (235, -196, "south"),
}

SOIL = ("grass_block", "dirt", "coarse_dirt", "moss_block", "podzol", "rooted_dirt")
YARDMIX = Mix([("coarse_dirt", 5), ("podzol", 1.8), ("rooted_dirt", 1.6), ("packed_mud", 1.0), ("gravel", 0.7)],
              scale=3.4, seed=1101)
CHIPS = Mix([("podzol", 3), ("coarse_dirt", 2), ("rooted_dirt", 2), ("packed_mud", 1)], scale=1.3, seed=1103)
CUTMIX = Mix([("podzol", 3), ("coarse_dirt", 2.4), ("grass_block", 2.2), ("rooted_dirt", 1.4), ("moss_block", 0.6)],
             scale=2.2, seed=1105)
DECKMIX = mine.DECKMIX
MILLSTYLE = kit.Style("sawmill", kit.FIELDSTONE, "cobblestone", "dark_oak", Mix([("spruce_planks", 5),
                      ("dark_oak_planks", 1.3)], scale=1.8, seed=1107), kit.SHINGLE, base2=kit.ROUGH, wood="dark_oak",
                      shutter="spruce", door="spruce")
OFFICESTYLE = kit.STYLES["craft"].but(roof=kit.SHINGLE, plaster=kit.CREAM)
LODGESTYLE = kit.Style("lodge", kit.FIELDSTONE, "cobblestone", "dark_oak", kit.STEM, kit.SHINGLE.but(eave=True),
                       base2=kit.ROUGH, plaster2=kit.BOARDS, wood="spruce", shutter="spruce", door="spruce")


def _lot(spec, kind="civic"):
    return T.Lot(spec[0], spec[1], spec[2], spec[3], spec[4], 2, kind)


# ------------------------------------------------------------------------------------------------ ground
def plan(g):
    XI, ZI = land.XI, land.ZI
    road = g.h2 >= 0
    dry = g.water < -900
    x1, z1, x2, z2 = BOX
    box = (XI >= x1) & (XI <= x2) & (ZI >= z1) & (ZI <= z2)
    low = box & dry & ~road & (g.Hf < 72.6)
    for (a, b, c, d, _) in (WHEEL, HALL, OFFICE, LODGE):
        low |= (XI >= a - 1) & (XI <= c + 1) & (ZI >= b - 1) & (ZI <= d + 1) & dry & ~road
    low = ndimage.binary_closing(low, structure=np.ones((5, 5), bool)) & box & dry & ~road
    low = ndimage.binary_opening(low, structure=np.ones((3, 3), bool))
    lab, n = ndimage.label(low)
    if n > 1:
        sizes = ndimage.sum(low, lab, range(1, n + 1))
        low = lab == (1 + int(np.argmax(sizes)))
    # the race: the bank between the brook and the wheel house becomes water, at the brook's level
    rz1, rz2, rx = RACE
    race = np.zeros_like(low)
    for z in range(rz1, rz2 + 1):
        row = g.water[z - P.Z0]
        wet = [x for x in range(170, rx + 1) if row[x - P.X0] > -900]
        if not wet:
            continue
        for x in range(max(wet) + 1, rx + 1):
            race[z - P.Z0, x - P.X0] = True
    level = int(np.max(g.water[rz1 - P.Z0:rz2 + 1 - P.Z0, 170 - P.X0:rx - P.X0]))
    g.water[race] = level
    g.bed[race] = level - 1.4
    g.use[race] = land.WATER
    low &= ~race
    d = ndimage.distance_transform_edt(~low)
    t = land.smooth(d, 0.0, 11.0)
    blend = (d > 0) & (d < 11.0) & dry & ~road & ~race & g.land & (g.Hf > Y)
    g.Hf[blend] = Y * (1 - t[blend]) + g.Hf[blend] * t[blend]
    g.Hf[low] = Y
    g.use[low & np.isin(g.use, (land.FREE, land.BANK, land.PATH))] = land.SITE
    g.timber_yard = low
    g.timber_race = race
    # the drying yard across the road
    a, b, c, d = SOUTH
    south = (XI >= a) & (XI <= c) & (ZI >= b) & (ZI <= d) & dry & ~road & np.isin(g.use, (land.FREE, land.BANK))
    south = ndimage.binary_opening(south, structure=np.ones((3, 3), bool))
    ds = ndimage.distance_transform_edt(~south)
    ts = land.smooth(ds, 0.0, 4.0)
    near = (ds > 0) & (ds < 4.0) & dry & ~road & g.land
    g.Hf[near] = SY * (1 - ts[near]) + g.Hf[near] * ts[near]
    g.Hf[south] = SY
    g.use[south] = land.SITE
    g.timber_south = south
    # the Cut, on the hill beside the road
    cx, cz, rx_, rz_ = CUT
    e = ((XI - cx) / rx_) ** 2 + ((ZI - cz) / rz_) ** 2
    cut = (e <= 1.0 + 0.25 * (land.fbm01(XI, ZI, 9, 2, 1111) - 0.5)) & dry & ~road
    g.use[cut & (g.use == land.FREE)] = land.YARD
    g.timber_cut = cut
    # the Forager's hollow: a small level floor under the trees
    hx, hz, hr = HOLLOW
    dh = np.hypot(XI - hx, ZI - hz)
    hy = float(np.median(g.Hf[dh <= 3]))
    wgt = 1 - land.smooth(dh, hr - 2.0, hr + 4.0)
    keep = road | ~dry
    g.Hf[:] = np.where(keep, g.Hf, g.Hf * (1 - wgt) + hy * wgt)
    g.use[(dh <= hr) & (g.use == land.FREE)] = land.YARD
    g.timber_hollow = (dh <= hr) & ~road
    g.timber_hollow_y = int(math.floor(hy + 0.5))


def floor(w, g):
    for mask, y in ((g.timber_yard, Y), (g.timber_south, SY)):
        zs, xs = np.nonzero(mask)
        dist = ndimage.distance_transform_edt(mask | (g.h2 >= 0))
        for iz, ix in zip(zs.tolist(), xs.tolist()):
            x, z = ix + P.X0, iz + P.Z0
            if not w.inside(x, y, z) or w.name(x, y, z) not in SOIL:
                continue
            d = dist[iz, ix]
            if d < 1.6 and hash01(x, 1, z, 1121) < 0.55:
                continue                                                 # a ragged edge: the grass comes in
            w.set(x, y, z, YARDMIX.at(x, y, z))
            for yy in (y + 1, y + 2):
                if not w.is_air(x, yy, z):
                    w.set(x, yy, z, "air")


# ------------------------------------------------------------------------------------------------ the sawmill
def sawmill(w, g):
    """The wheel house and the saw hall on the Eastbrook."""
    # the race's wall under the mill, and its bed
    rz1, rz2, rx = RACE
    c0 = Canvas(w, 0, 0, 0)
    level = int(np.max(g.water[rz1 - P.Z0:rz2 + 1 - P.Z0, 170 - P.X0:rx + 1 - P.X0]))
    for z in range(rz1 - 2, rz2 + 3):
        for y in range(level - 3, Y + 1):
            mix_set(c0, rx + 1, y, z, kit.ROUGH)
    zs, xs = np.nonzero(g.timber_race)
    for iz, ix in zip(zs.tolist(), xs.tolist()):
        x, z = ix + P.X0, iz + P.Z0
        if w.inside(x, level, z):
            w.set(x, level - 1, z, "gravel" if hash01(x, 2, z, 1123) < 0.6 else "cobblestone")
            w.set(x, level - 2, z, "cobblestone")
    for z in (rz1 - 1, rz2 + 1):                                         # the race's ends: a low wall to the bank
        for x in range(rx - 1, rx + 1):
            if w.inside(x, Y, z) and w.name(x, level, z) != "water":
                for y in range(level - 1, Y):
                    mix_set(c0, x, y, z, kit.ROUGH)

    lot = _lot(WHEEL)
    c = lot.canvas(w, Y)
    W, D = lot.w, lot.d                                                  # 8 x 12
    b = kit.Building(c, MILLSTYLE, seed=1131, ground=5, storey=4)
    b.wing(0, 0, W - 1, D - 2, floors=2, stone=1, axis="z", prof="tall", party=lot.local(("north",)))
    b.door(at=2)
    b.build()
    kit.note(c, "waterwheel", W // 2, 1, -2, face="north", size=5)
    for z in (-1,):                                                      # the axle through the wall
        c.set(W // 2, 1, z, "dark_oak_log[axis=z]")
    kit.note(c, "hoist", W // 2, 9, D - 1, face="south")
    kit.note(c, "sign", 5, 4, D - 1, face="south", text="sawmill")
    kit.lamp(c, 0, 3, D - 1, "wall", back="north")
    kit.note(c, "sacks", W - 2, 1, D - 1)

    hall = _lot(HALL)
    h, HW, HD, zf = mine.open_shed(w, hall, Y, MILLSTYLE, 1133, axis="x", high=5, floor=DECKMIX)
    for z in range(2, 7):                                                # the north end is open: the logs come in
        for yy in range(1, 5):
            h.set(HW - 1, yy, z, "air")
        h.set(HW - 1, 5, z, "dark_oak_log[axis=z]")
    for z in (1, 7):
        for yy in range(1, 5):
            h.set(HW - 1, yy, z, "dark_oak_log[axis=y]")
    for yy in (1, 2):                                                    # a door between hall and wheel house
        h.set(0, yy, 7, "air")
        h.set(-1, yy, 7, "air")
    for x in range(1, HW + 6):                                           # the carriage's track, and the slip outside
        for z in (3, 5):
            if x < HW:
                h.set(x, 0, z, "stripped_spruce_log[axis=x]")
            else:
                h.set(x, 1, z, "spruce_log[axis=x]")
                wx, wy, wz = h.at(x, 0, z)
                if w.name(wx, wy, wz) in SOIL:
                    w.set(wx, wy, wz, CHIPS.at(wx, wy, wz))
    for x, wood in ((HW + 2, "oak"), (HW + 4, "spruce")):                # logs waiting on the slip
        for z in range(2, 7):
            h.set(x, 2, z, "%s_log[axis=z]" % wood)
    for x in range(0, 6):                                                # the shaft from the wheel
        h.set(x, 4, 1, "dark_oak_log[axis=x]")
    h.set(5, 3, 1, "dark_oak_fence")
    h.set(5, 2, 1, "dark_oak_fence")
    kit.note(h, "sawframe", 5, 1, 4, face="east")
    kit.note(h, "logcarriage", 8, 1, 4, face="east")
    kit.note(h, "timberstack", 2, 1, 7, face="east")
    kit.note(h, "sawdust", 3, 1, 2)
    kit.note(h, "timberstack", 3, 1, HD + 1, face="east")
    kit.note(h, "timberstack", 8, 1, HD + 1, face="east")
    kit.note(h, "canthook", HW + 3, 1, 7)
    kit.lamp(h, HW // 2, 5, 4, "hang")
    kit.lamp(h, 0, 4, zf + 1, "wall", back="north")
    kit.lamp(h, HW - 1, 4, zf + 1, "wall", back="north")
    return b


# ------------------------------------------------------------------------------------------------ office, lodge
def office(w):
    """The Timber Clerk's office: a small framed house, a veranda under its jetty."""
    lot = _lot(OFFICE)
    c = lot.canvas(w, Y)
    W, D = lot.w, lot.d                                                  # 9 x 8
    b = kit.Building(c, OFFICESTYLE, seed=1141, ground=5, storey=4)
    b.wing(0, 0, W - 1, D - 3, floors=2, stone=1, axis="x", jetty={"south": 1}, prof="tall")
    b.door(at=2)
    b.chimney(W - 3, 2, rise=3)
    b.build()
    for x in (0, 4, W - 1):                                              # the veranda's posts and its lean-to roof
        for yy in range(1, 5):
            c.set(x, yy, D - 1, "spruce_fence" if yy < 4 else "spruce_log[axis=y]")
    for x in range(-1, W + 1):
        c.set(x, 5, D - 1, stair("spruce", "north"))
        if 0 <= x < W:
            mix_set(c, x, 0, D - 1, DECKMIX)
            mix_set(c, x, 0, D - 2, DECKMIX)
    for x in range(0, W):
        if x not in (0, 4, W - 1) and c.is_air(x, 4, D - 1):
            pass
    kit.note(c, "sign", 2, 4, D, face="south", text="timber")
    kit.note(c, "tallydesk", 6, 1, D - 2, face="south")
    kit.note(c, "bench", 7, 1, D - 1, face="south")
    kit.lamp(c, 4, 3, D, "wall", back="north")
    return b


def lodge(w):
    """The Lumberjack's lodge: a cabin of lying logs crossed at the corners, a porch under the long front roof,
    a stone stack on the west gable."""
    lot = _lot(LODGE)
    c = lot.canvas(w, Y)
    W, D = lot.w, lot.d                                                  # 13 x 10: the body 8 deep, the porch 2
    BZ = D - 3

    def roof_y(z):
        return 4 + min(z + 1, D - z)

    for x in range(0, W):                                                # the footing and the floor
        for z in range(0, BZ + 1):
            edge = x in (0, W - 1) or z in (0, BZ)
            if edge:
                mix_set(c, x, 0, z, kit.FIELDSTONE)
            else:
                c.set(x, 0, z, "spruce_planks")
            for yy in range(1, 11):
                c.set(x, yy, z, "air")
    for y in range(1, 7):                                                # the courses
        odd = y % 2 == 1
        for z in (0, BZ):
            if y > 4 and z == 0:
                continue
            for x in (range(-1, W + 1) if odd else range(1, W - 1)):
                if y > 4 and not 0 < x < W - 1:
                    continue
                c.set(x, y, z, "spruce_log[axis=x]")
        if y <= 4:
            for x in (0, W - 1):
                for z in (range(1, BZ) if odd else range(-1, BZ + 2)):
                    c.set(x, y, z, "spruce_log[axis=z]")
    for x in (0, W - 1):                                                 # the gables: boards up to the roof
        for z in range(0, BZ + 1):
            for y in range(5, roof_y(z)):
                mix_set(c, x, y, z, kit.BOARDS)
    for x in range(-1, W + 1):                                           # the roof, down over the porch
        for z in range(-1, D + 1):
            y = roof_y(z)
            wx, wy, wz = c.at(x, y, z)
            mat = "dark_oak" if x in (-1, W) else kit.SHINGLE.at(wx, wy, wz)
            c.set(x, y, z, stair(mat, "south" if z <= (D - 1) // 2 else "north"))
    for (x1, x2, z) in ((2, 3, BZ), (9, 10, BZ), (3, 4, 0), (8, 9, 0)):  # windows, shutters outside
        out = 1 if z == BZ else -1
        face = "south" if z == BZ else "north"
        for y in (2, 3):
            for x in (x1, x2):
                c.set(x, y, z, "glass_pane")
            c.set(x1 - 1, y, z + out, "spruce_trapdoor[facing=%s,open=true,half=bottom]" % face)
            c.set(x2 + 1, y, z + out, "spruce_trapdoor[facing=%s,open=true,half=bottom]" % face)
    for z in (3, 4):                                                     # the east gable's windows
        c.set(W - 1, 2, z, "glass_pane")
        c.set(W - 1, 3, z, "glass_pane")
        c.set(W - 1, 6, z, "glass_pane")
    c.set(6, 1, BZ, "spruce_door[facing=south,half=lower,hinge=left,open=false]")
    c.set(6, 2, BZ, "spruce_door[facing=south,half=upper,hinge=left,open=false]")
    kit.note(c, "door", 6, 1, BZ + 1, face="south")
    for x in range(0, W):                                                # the porch
        for z in (BZ + 1, BZ + 2):
            mix_set(c, x, 0, z, DECKMIX)
    posts = (0, 4, 8, W - 1)
    for x in range(-1, W + 1):
        c.set(x, 4, D - 1, "spruce_log[axis=x]")
    for x in posts:
        for y in range(1, 4):
            c.set(x, y, D - 1, "spruce_log[axis=y]")
    for x in posts:
        if x + 1 < W and x + 1 not in posts:
            c.set(x + 1, 3, D - 1, stair("spruce", "west", top=True))
        if x - 1 >= 0 and x - 1 not in posts:
            c.set(x - 1, 3, D - 1, stair("spruce", "east", top=True))
    for x in list(range(1, 4)) + list(range(9, W - 1)):
        c.set(x, 1, D - 1, "spruce_fence")
    for z in (3, 4):                                                     # the stack
        for y in range(0, 12):
            mix_set(c, -1, y, z, kit.FIELDSTONE)
            if y < 6:
                mix_set(c, -2, y, z, kit.FIELDSTONE)
        c.set(-2, 6, z, stair("cobblestone", "east"))
        c.set(-1, 12, z, "cobblestone_wall")
    kit.note(c, "woodpile", 10, 1, BZ + 1, face="south")
    kit.note(c, "bench", 2, 1, BZ + 1, face="south")
    kit.note(c, "antlers", 6, 4, BZ + 1, face="south")
    kit.note(c, "choppingblock", W + 2, 1, D - 3)
    kit.note(c, "woodpile", W + 1, 1, 2, face="east")
    kit.note(c, "sign", 8, 3, D, face="south", text="lodge")
    kit.lamp(c, 5, 3, BZ + 1, "wall", back="north")
    kit.lamp(c, 6, 3, 4, "hang")


def store(w):
    """The seasoning shed: sawn timber under a roof, open to the yard."""
    lot = _lot(STORE)
    c, W, D, zf = mine.open_shed(w, lot, SY, MILLSTYLE, 1161, axis="x", high=4, floor=YARDMIX)
    for x in (2, 5, 8):
        kit.note(c, "timberstack", x, 1, 2, face="south")
    kit.lamp(c, W // 2, 4, zf - 1, "hang")
    c0 = Canvas(w, 0, 0, 0)
    for (x, z, face) in ((229, -176, "south"), (229, -172, "south"), (244, -177, "east"), (237, -171, "east")):
        kit.note(c0, "timberstack", x, SY + 1, z, face=face, open=True)
    kit.note(c0, "timberwagon", 240, SY + 1, -181, face="west")
    kit.lamp(c0, 230, SY + 1, -180, "post")
    kit.lamp(c0, 244, SY + 1, -180, "post")
    return c


# ------------------------------------------------------------------------------------------------ the yard's things
def deck(w, x, z, axis, length, width, wood, high, seed):
    """A deck of logs lying side by side, held by stakes; the top rows thin out."""
    rng = Rng(seed)

    def cell(i, j):
        return (x + i, z + j) if axis == "x" else (x + j, z + i)
    for i in (1, length - 2):                                            # the bearers the deck lies on
        for j in range(-1, width + 1):
            px, pz = cell(i, j)
            if w.name(px, Y, pz) in SOIL or w.name(px, Y, pz) in ("gravel", "packed_mud"):
                w.set(px, Y, pz, "stripped_%s_log[axis=%s]" % ("spruce", "z" if axis == "x" else "x"))
    for layer in range(high):
        y = Y + 1 + layer
        lo, hi = (layer + 1) // 2, width - 1 - layer // 2
        for j in range(lo, hi + 1):
            if layer == high - 1 and layer > 0 and rng.chance(0.3):
                continue
            a = rng.int(0, 1) if layer else 0
            bnd = length - 1 - (rng.int(0, 1) if layer else 0)
            kind = wood if not rng.chance(0.1) else "stripped_" + wood
            for i in range(a, bnd + 1):
                px, pz = cell(i, j)
                if layer and w.is_air(px, y - 1, pz):
                    continue
                w.set(px, y, pz, "%s_log[axis=%s]" % (kind, axis))
    for i in (1, length - 2):                                            # the stakes
        for j in (-1, width):
            px, pz = cell(i, j)
            for yy in range(Y + 1, Y + 1 + min(high, 2)):
                w.set(px, yy, pz, "spruce_fence")
    c = Canvas(w, 0, 0, 0)
    px, pz = cell(length // 2, -2)
    kit.note(c, "tallypost", px, Y + 1, pz, wood=wood)


def sawpit(w):
    """The old sawpit: a log on trestles over a lined pit, the long saw still in the cut."""
    x1, z1, x2, z2 = PIT
    c = Canvas(w, 0, 0, 0)
    for x in range(x1 - 1, x2 + 2):
        for z in range(z1 - 1, z2 + 2):
            rim = x in (x1 - 1, x2 + 1) or z in (z1 - 1, z2 + 1)
            if rim:
                w.set(x, Y, z, "spruce_planks" if (x + z) % 3 else "dark_oak_planks")
                for yy in (Y - 1, Y - 2):
                    mix_set(c, x, yy, z, kit.ROUGH)
            else:
                w.set(x, Y, z, "air")
                w.set(x, Y - 1, z, "air")
                w.set(x, Y - 2, z, CHIPS.at(x, Y - 2, z))
                w.set(x, Y - 3, z, "cobblestone")
    zc = (z1 + z2) // 2
    for x in (x1, x2):                                                   # the trestles
        for z in range(z1 - 1, z2 + 2):
            w.set(x, Y + 1, z, "dark_oak_log[axis=z]")
    for x in range(x1 - 2, x2 + 3):                                      # the log in work
        w.set(x, Y + 2, zc, "oak_log[axis=x]" if x < x2 - 1 else "stripped_oak_log[axis=x]")
    w.set(x1 + 1, Y, z1, "ladder[facing=south,waterlogged=false]")
    w.set(x1 + 1, Y - 1, z1, "ladder[facing=south,waterlogged=false]")
    kit.note(c, "pitsaw", (x1 + x2) // 2, Y + 2, zc, face="east")
    kit.note(c, "sawdust", x2 - 1, Y - 1, z2)


def gate(w, g):
    """The yard's fence along the road and its gate: two trunks and a cross log, room for a loaded wagon."""
    c = Canvas(w, 0, 0, 0)
    road = g.h2 >= 0
    gx1, gx2 = GATE
    line = {}
    for x in range(200, 240):
        col = [z for z in range(-196, -178) if road[z - P.Z0, x - P.X0]]
        if col:
            line[x] = min(col) - 2
    zg = line.get((gx1 + gx2) // 2, -189)
    for x in sorted(line):
        z = line[x]
        if gx1 <= x <= gx2 or 206 <= x <= 208 or not g.timber_yard[z - P.Z0, x - P.X0]:
            continue
        if w.is_air(x, Y + 1, z) and w.name(x, Y, z) != "air":
            w.set(x, Y + 1, z, "spruce_fence")
    for x in (gx1, gx2):
        for yy in range(Y + 1, Y + 7):
            w.set(x, yy, zg, "spruce_log[axis=y]")
        w.set(x, Y, zg, "cobblestone")
    for x in range(gx1 - 1, gx2 + 2):
        w.set(x, Y + 7, zg, "spruce_log[axis=x]")
    w.set(gx1 + 1, Y + 6, zg, stair("spruce", "west", top=True))
    w.set(gx2 - 1, Y + 6, zg, stair("spruce", "east", top=True))
    kit.note(c, "sign", (gx1 + gx2) // 2, Y + 6, zg, face="south", text="eastwood timber", hang=True)
    kit.lamp(c, gx1, Y + 5, zg + 1, "wall", back="north")
    kit.lamp(c, gx2, Y + 5, zg + 1, "wall", back="north")
    for x in (206, 208):                                                 # the office's wicket
        z = line.get(x, zg)
        for yy in (Y + 1, Y + 2):
            w.set(x, yy, z, "spruce_fence")
    return zg


def stump(w, x, y, z, wood, rng, high=1):
    if w.name(x, y - 1, z) not in SOIL:
        return False
    w.set(x, y - 1, z, "rooted_dirt")
    for k in range(high):
        w.set(x, y + k, z, "%s_log[axis=y]" % wood)
    return True


def trunk(w, g, x, z, axis, length, wood):
    """A felled trunk: it lies where the ground lets it, limbed, the butt end stripped."""
    n = 0
    for i in range(length):
        px, pz = (x + i, z) if axis == "x" else (x, z + i)
        if not w.inside(px, 0, pz):
            continue
        y = int(g.H[pz - P.Z0, px - P.X0])
        if g.h2[pz - P.Z0, px - P.X0] >= 0 or w.name(px, y, pz) == "air":
            continue
        kind = ("stripped_" + wood) if i == 0 else wood
        w.set(px, y + 1, pz, "%s_log[axis=%s]" % (kind, axis))
        if not w.is_air(px, y + 2, pz) and w.name(px, y + 2, pz) not in SOIL:
            w.set(px, y + 2, pz, "air")
        n += 1
    return n


def the_cut(w, g):
    """This year's felling: stumps, trunks waiting for the wagon, the ground torn up."""
    rng = Rng(1171)
    c = Canvas(w, 0, 0, 0)
    zs, xs = np.nonzero(g.timber_cut)
    cells = [(ix + P.X0, iz + P.Z0) for iz, ix in zip(zs.tolist(), xs.tolist())]
    for (x, z) in cells:
        if not w.inside(x, 0, z):
            continue
        y = int(g.H[z - P.Z0, x - P.X0])
        if w.name(x, y, z) in SOIL:
            w.set(x, y, z, CUTMIX.at(x, y, z))
    cx, cz, rx, rz = CUT
    taken = set()
    trunks = [(cx - 7, cz - 2, "x", 8, "oak"), (cx + 1, cz + 2, "x", 7, "birch"), (cx - 2, cz - 5, "z", 6, "dark_oak")]
    for (x, z, axis, length, wood) in trunks:
        trunk(w, g, x, z, axis, length, wood)
        for i in range(-1, length + 1):
            for k in (-1, 0, 1):
                taken.add((x + i, z + k) if axis == "x" else (x + k, z + i))
    n = 0
    order = sorted(cells, key=lambda p: hash01(p[0], 5, p[1], 1173))
    stumps = []
    for (x, z) in order:
        if n >= 22:
            break
        if (x, z) in taken or any(abs(x - sx) < 3 and abs(z - sz) < 3 for sx, sz in stumps):
            continue
        if not w.inside(x, 0, z):
            continue
        y = int(g.H[z - P.Z0, x - P.X0])
        wood = rng.weighted([("oak", 5), ("birch", 0.8), ("dark_oak", 1.5)])
        if stump(w, x, y + 1, z, wood, rng, high=1 if rng.chance(0.8) else 2):
            stumps.append((x, z))
            n += 1
    for (x, z) in cells:                                                 # what grows back first
        if (x, z) in taken or not w.inside(x, 0, z):
            continue
        y = int(g.H[z - P.Z0, x - P.X0])
        if w.name(x, y, z) in ("grass_block", "podzol", "moss_block") and w.is_air(x, y + 1, z):
            r = hash01(x, 7, z, 1175)
            if r < 0.16:
                w.set(x, y + 1, z, "fern")
            elif r < 0.3:
                w.set(x, y + 1, z, "short_grass")
    y0 = int(g.H[cz - P.Z0, cx - P.X0])
    kit.note(c, "timberwagon", cx - 3, y0 + 1, cz + 5, face="west")
    kit.note(c, "axeblock", cx + 4, y0 + 1, cz - 1)
    w.marks["the_cut"] = [cx, y0 + 1, cz, max(rx, rz)]
    return n


def shroom(w, x, y, z, kind, h):
    """A great mushroom: the stem h high, the cap over it."""
    for k in range(h):
        w.set(x, y + k, z, "mushroom_stem")
    top = y + h
    if kind == "red":
        for dx in range(-2, 3):
            for dz in range(-2, 3):
                m = max(abs(dx), abs(dz))
                if m <= 1:
                    w.set(x + dx, top, z + dz, "red_mushroom_block")
                elif abs(dx) != abs(dz) or m < 2:
                    for k in (1, 2):
                        if abs(dx) + abs(dz) <= 3:
                            w.set(x + dx, top - k, z + dz, "red_mushroom_block")
    else:
        r = 2 if h < 6 else 3
        for dx in range(-r, r + 1):
            for dz in range(-r, r + 1):
                if abs(dx) == r and abs(dz) == r:
                    continue
                w.set(x + dx, top, z + dz, "brown_mushroom_block")


def hollow(w, g):
    """The Forager's hollow: a mossy floor, a fallen trunk, three great mushrooms."""
    c = Canvas(w, 0, 0, 0)
    hx, hz, hr = HOLLOW
    y = g.timber_hollow_y
    zs, xs = np.nonzero(g.timber_hollow)
    for iz, ix in zip(zs.tolist(), xs.tolist()):
        x, z = ix + P.X0, iz + P.Z0
        if not w.inside(x, 0, z):
            continue
        yy = int(g.H[iz, ix])
        if w.name(x, yy, z) in SOIL:
            r = hash01(x, 3, z, 1181)
            w.set(x, yy, z, "moss_block" if r < 0.45 else "podzol" if r < 0.8 else "rooted_dirt")
            if w.is_air(x, yy + 1, z):
                r2 = hash01(x, 4, z, 1183)
                if r2 < 0.1:
                    w.set(x, yy + 1, z, "fern")
                elif r2 < 0.2:
                    w.set(x, yy + 1, z, "moss_carpet")
    for (dx, dz, kind, h) in ((-4, 2, "red", 6), (4, 3, "brown", 5), (3, -3, "brown", 8), (-3, -4, "red", 4)):
        x, z = hx + dx, hz + dz
        if g.h2[z - P.Z0, x - P.X0] >= 0:
            continue
        shroom(w, x, int(g.H[z - P.Z0, x - P.X0]) + 1, z, kind, h)
    trunk(w, g, hx - 2, hz + 5, "x", 6, "oak")
    kit.note(c, "stage", hx, y + 1, hz - 1, name="mushroom_forager", facing="north")
    kit.note(c, "mushroombaskets", hx + 2, y + 1, hz)
    kit.note(c, "foragerpack", hx - 2, y + 1, hz + 1)
    kit.lamp(c, hx - 2, y + 1, hz - 3, "post")
    w.marks["foragers_hollow"] = [hx, y + 1, hz]


def yard(w, g):
    c = Canvas(w, 0, 0, 0)
    for name, (x, z, facing) in STAGES.items():
        kit.note(c, "stage", x, Y + 1, z, name=name, facing=facing)
    kit.note(c, "logcrane", 212, Y + 1, -216, face="south")
    kit.note(c, "timberwagon", 221, Y + 1, -209, face="west")
    kit.note(c, "handcart", 201, Y + 1, -203, face="south")
    kit.note(c, "grindstone", 221, Y + 1, -200)
    for (x, z) in ((200, -190), (211, -208), (222, -193), (238, -196), (199, -215), (229, -212)):
        kit.lamp(c, x, Y + 1, z, "post")
    rng = Rng(1191)
    n = 0
    road = g.h2 >= 0
    for k in range(400):                                                 # stumps round the yard: the wood was here
        x, z = rng.int(184, 268), rng.int(-240, -186)
        iz, ix = z - P.Z0, x - P.X0
        if g.timber_yard[iz, ix] or road[iz, ix] or g.water[iz, ix] > -900 or g.use[iz, ix] != land.FREE:
            continue
        d = ndimage_dist(g)[iz, ix]
        if not (3.0 <= d <= 9.0) or not w.inside(x, 0, z):
            continue
        if hash01(x // 4, 9, z // 4, 1193) < 0.55:
            continue
        y = int(g.H[iz, ix])
        if stump(w, x, y + 1, z, rng.weighted([("oak", 4), ("spruce", 1.5), ("dark_oak", 1.5)]), rng):
            n += 1
        if n >= 16:
            break
    return n


_DIST = {}


def ndimage_dist(g):
    if "d" not in _DIST:
        _DIST["d"] = ndimage.distance_transform_edt(~g.timber_yard)
    return _DIST["d"]


def build(w, g, log=print):
    _DIST.clear()
    floor(w, g)
    sawmill(w, g)
    office(w)
    lodge(w)
    store(w)
    for i, (x, z, axis, length, width, wood, high) in enumerate(DECKS):
        deck(w, x, z, axis, length, width, wood, high, 1200 + i)
    sawpit(w)
    gate(w, g)
    s = yard(w, g)
    n = the_cut(w, g)
    hollow(w, g)
    w.marks["timber_yard"] = [217, Y + 1, -204, 34]
    log("timber yard: sawmill, office, lodge, %d log decks, %d stumps round the yard, %d in the Cut" %
        (len(DECKS), s, n))
