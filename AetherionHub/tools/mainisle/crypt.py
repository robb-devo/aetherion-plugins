"""The Crypt of the Kings, under the Sinkhole.

The kings before the last one lie under the waste. Their crypt was closed and forgotten behind the wall, until its
dome fell in: the Sinkhole. What is there:

  the Descent    a stair-way that winds once round the hall, from two standing stones at the Sinkhole's rim: an
                 open cut at first, then a vaulted way with three barred windows into the hall;
  the Rotunda    the round hall under the hole, thirty across, daylight on the heap of its fallen crown, tombs in
                 the wall;
  the King's Nave  east of it: the last king's tomb, open and empty, before three lancets cut through the island's
                 cliff, looking out towards the Veil;
  the Galleries  north and south, tomb bays on both sides, a bone chapel at each end;
  the Long Rows  two plain passages that join the chapels to the nave, so nothing here is a dead end.

Every hall's floor is one level (FLOOR) and everything lies under CEILING, the y the server's Crypt zone ends at
(WildlifeLooks.CRYPT_CEILING_Y); the waste above never comes that low. Lamps are marks (dress.py); the tombs are
masonry, not furniture.
"""
import math

import numpy as np
from scipy import ndimage

import kit
import land
import plan as P
import rockwork
from build import Canvas, stair, slab
from noise import hash01, value

CX, CZ, SR = P.SINKHOLE
FLOOR = 36                                       # the floor block of every hall
ROT_R = 15.0
SPRING, CROWN = 43, 52                           # the dome springs and closes
HEL_R = 20.0                                     # the Descent's middle line
A0, SWEEP = 150.0, 330.0                         # it starts south-west and turns against the clock to the west door
GN, GS = CZ - 46, CZ + 40                        # where the galleries end
NAVE_E = CX + 33                                 # the nave's last cell before the window wall
LOOP_X = CX + 17                                 # the Long Rows' north-south legs
BOX = (CX - 26, 30, GN - 14, CX + 52, 72, GS + 14)
CEILING = 55
RIM_Y = 66                                       # the ground round the Sinkhole
NICHES = (60, 120, 150, -60, -120, -150)         # tomb recesses in the Rotunda's wall, by angle
BAYS = [CZ - 21, CZ - 27, CZ - 33, CZ - 39, CZ + 21, CZ + 27, CZ + 33]
WINDOWS = (0.70, 0.79, 0.865)                    # along the Descent: barred windows into the hall

WALL = [("deepslate_bricks", 6), ("cracked_deepslate_bricks", 1.2), ("deepslate_tiles", 0.9),
        ("cobbled_deepslate", 0.8)]
VAULT = [("deepslate_tiles", 4), ("deepslate_bricks", 3), ("cracked_deepslate_tiles", 1)]
PAVING = [("deepslate_tiles", 6), ("cracked_deepslate_tiles", 1.3), ("cobbled_deepslate", 0.9), ("tuff", 0.5)]
STAIRWALL = [("deepslate_bricks", 5), ("tuff_bricks", 2), ("cracked_deepslate_bricks", 1), ("cobbled_deepslate", 0.8)]
CUTWALL = [("tuff_bricks", 4), ("cobblestone", 2), ("mossy_cobblestone", 1.5), ("tuff", 1.5), ("andesite", 1)]
TREAD = [("tuff_bricks", 5), ("polished_tuff", 1.2), ("cobbled_deepslate", 1.0)]
HEAP = [("cobbled_deepslate", 4), ("deepslate_bricks", 2), ("tuff", 2), ("gravel", 1.6), ("coarse_dirt", 1.6),
        ("cracked_deepslate_bricks", 1)]
KERB = ("cobblestone_wall", "andesite_wall", "mossy_cobblestone_wall", "cobblestone_wall")


def plan(g):
    """Level, bare ground round the hole. The nave runs east until three blocks of the cliff are left."""
    global NAVE_E
    XI, ZI = land.XI, land.ZI
    rim = min(int(np.nonzero(~g.land[z - P.Z0, CX - P.X0:])[0][0]) + CX for z in range(CZ - 6, CZ + 7))
    NAVE_E = min(rim - 4, CX + 44)
    g.crypt_rim = rim
    d = np.hypot(XI - CX, ZI - CZ)
    wgt = 1 - land.smooth(d, 25, 33)
    road = g.h2 >= 0
    g.Hf[:] = np.where(road, g.Hf, g.Hf * (1 - wgt) + RIM_Y * wgt)
    g.use[(d < 26) & (g.use == land.FREE)] = land.SITE


def _pick(w, pairs, X, Y, Z, scale, seed):
    import fill
    n = np.clip((value(X + Y * 0.71, Z - Y * 0.53, scale, seed) - 0.16) / 0.68 * 0.8 + hash01(X, Y, Z, seed + 1) * 0.2,
                0, 0.999)
    return fill.pick(w, pairs, n)


def _adiff(a, b):
    return np.abs(((a - b + 180.0) % 360.0) - 180.0)


def volumes(g):
    """The Crypt's air, as boolean volumes over BOX (y, z, x)."""
    x1, y1, z1, x2, y2, z2 = BOX
    Y, Z, X = np.meshgrid(np.arange(y1, y2 + 1), np.arange(z1, z2 + 1), np.arange(x1, x2 + 1), indexing="ij")
    d = np.hypot(X - CX, Z - CZ)
    ang = np.degrees(np.arctan2(Z - CZ, X - CX))
    dx, dz = np.abs(X - CX), np.abs(Z - CZ)
    Hs = g.H[z1 - P.Z0:z2 + 1 - P.Z0, x1 - P.X0:x2 + 1 - P.X0][None, :, :]
    v = {}
    # the Rotunda and the hole over it
    rr = np.where(Y <= SPRING, ROT_R,
                  np.sqrt(np.clip(ROT_R ** 2 - ((Y - SPRING) * ROT_R / (CROWN - SPRING)) ** 2, 0, None)))
    v["rot"] = (Y > FLOOR) & (Y <= CROWN) & (d < rr)
    n3 = value(X + Y * 0.37, Z - Y * 0.31, 4.0, 1601)
    rs = SR - 1.8 + (n3 - 0.5) * 2.6 + np.clip((Y - 59) * 0.5, 0, None)
    v["shaft"] = (Y >= SPRING + 4) & (d < rs)
    # the nave
    hw = np.where(Y <= FLOOR + 6, 4.5, 4.5 * np.sqrt(np.clip(1 - ((Y - FLOOR - 6) / 4.6) ** 2, 0, 1)))
    v["nave"] = (X >= CX + 14) & (X <= NAVE_E) & (dz < hw) & (Y > FLOOR) & (Y <= FLOOR + 10)
    # the galleries, their bays and chapels
    hwg = np.where(Y <= FLOOR + 4, 2.5, 2.5 * np.sqrt(np.clip(1 - ((Y - FLOOR - 4) / 2.6) ** 2, 0, 1)))
    v["gal"] = (dx < hwg) & (Y > FLOOR) & (Y <= FLOOR + 6) & (((Z >= GN) & (Z <= CZ - 14)) | ((Z <= GS) & (Z >= CZ + 14)))
    bay = np.zeros(X.shape, bool)
    for zc in BAYS:
        bay |= (np.abs(Z - zc) <= 1) & (dx >= 2.5) & (dx < 4.5) & (Y > FLOOR) & (Y <= FLOOR + 3)
    v["bay"] = bay
    chap = np.zeros(X.shape, bool)
    for zc in (GN - 6, GS + 6):
        dc = np.hypot(X - CX, Z - zc)
        rc = np.where(Y <= FLOOR + 4, 5.6, np.sqrt(np.clip(5.6 ** 2 - ((Y - FLOOR - 4) * 5.6 / 3.4) ** 2, 0, None)))
        chap |= (Y > FLOOR) & (Y <= FLOOR + 7) & (dc < rc)
    v["chap"] = chap
    # the Long Rows
    low = (Y > FLOOR) & (Y <= FLOOR + 4)
    loop = low & (np.abs(Z - (GN - 6)) <= 1) & (X >= CX + 5) & (X <= LOOP_X + 1)
    loop |= low & (np.abs(X - LOOP_X) <= 1) & (Z >= GN - 7) & (Z <= CZ - 4)
    loop |= low & (np.abs(Z - (GS + 6)) <= 1) & (X >= CX + 5) & (X <= LOOP_X + 1)
    loop |= low & (np.abs(X - LOOP_X) <= 1) & (Z <= GS + 7) & (Z >= CZ + 4)
    v["loop"] = loop
    # the Descent: a helix in half steps, open to the sky while it is shallow
    ta = ((A0 - ang) % 360.0) / SWEEP
    top0 = RIM_Y
    fy2 = np.round(2 * top0 - (2 * top0 - 2 * FLOOR) * np.clip(ta, 0, 1)).astype(np.int32)
    fl = fy2 // 2
    inh = (np.abs(d - HEL_R) < 1.5) & (ta <= 1.0)
    hgt = 4 + (np.abs(d - HEL_R) < 0.5)
    hel = inh & (Y > fl) & (Y <= fl + hgt)
    cut = inh & (fl + hgt + 3 > Hs) & (Y > fl)
    v["hel"] = hel | cut
    v["cut"] = cut
    v["half"] = inh & (fy2 % 2 == 1) & (Y == fl + 1)
    v["helfloor"] = fl
    v["inh"] = inh
    # the west door, the tomb niches, the windows
    door = (X >= CX - 19) & (X <= CX - 14) & (dz <= 1) & (Y > FLOOR) & (Y <= FLOOR + 3 + (Z == CZ))
    v["door"] = door
    niche = np.zeros(X.shape, bool)
    for a in NICHES:
        niche |= (d >= 14.5) & (d < 17.3) & (np.radians(_adiff(ang, a)) * d < 1.6) & (Y > FLOOR) & (Y <= FLOOR + 3)
    v["niche"] = niche
    win = np.zeros(X.shape, bool)
    for t in WINDOWS:
        a = A0 - SWEEP * t
        f = int(round(2 * top0 - (2 * top0 - 2 * FLOOR) * t)) // 2
        win |= (d >= 12.5) & (d <= 18.6) & (np.radians(_adiff(ang, a)) * d < 0.75) & (Y >= f + 2) & (Y <= f + 3)
    v["win"] = win
    # the three lancets: through the wall and whatever rock is left, to the open air
    lan = np.zeros(X.shape, bool)
    for off, top in ((-3, FLOOR + 6), (0, FLOOR + 8), (3, FLOOR + 6)):
        lan |= (X > NAVE_E) & (Z == CZ + off) & (Y >= FLOOR + 2) & (Y <= top)
    v["lan"] = lan
    v["grids"] = (X, Y, Z, d, ang)
    return v


def build(w, g, log=print):
    x1, y1, z1, x2, y2, z2 = BOX
    wx1, wz1, wx2, wz2 = g.window
    if not (wx1 <= x1 and x2 <= wx2 and wz1 <= z1 and z2 <= wz2):
        return
    c = Canvas(w, 0, 0, 0)
    v = volumes(g)
    X, Y, Z, d, ang = v["grids"]
    sub = w.blocks[y1 - w.y0:y2 + 1 - w.y0, z1 - w.z0:z2 + 1 - w.z0, x1 - w.x0:x2 + 1 - w.x0]
    rock = sub != w.id("air")
    built = v["rot"] | v["nave"] | v["gal"] | v["bay"] | v["chap"] | v["loop"] | v["hel"] | v["door"] | v["niche"] \
        | v["win"]
    air = built | v["shaft"] | v["lan"]
    # how much of it hangs in the open (it should be none but the lancets)
    Us = g.U[z1 - P.Z0:z2 + 1 - P.Z0, x1 - P.X0:x2 + 1 - P.X0][None, :, :]
    thin = built & (Y - 3 < Us)
    # ---- the lining: every rock cell that touches built air
    shell = ndimage.binary_dilation(built, structure=np.ones((3, 3, 3), bool)) & ~air & rock
    up = np.zeros(air.shape, bool)
    up[:-1] = air[1:]                                              # the cell above is air
    dn = np.zeros(air.shape, bool)
    dn[1:] = air[:-1]
    floor = shell & up
    ceil = shell & dn & ~floor
    wall = shell & ~floor & ~ceil
    near_hel = ndimage.binary_dilation(v["hel"], structure=np.ones((3, 3, 3), bool))
    near_hall = ndimage.binary_dilation(built & ~v["hel"], structure=np.ones((3, 3, 3), bool))
    stairs = near_hel & ~near_hall
    ids = np.zeros(air.shape, np.uint16)
    wall_ids = _pick(w, WALL, X, Y, Z, 2.6, 1611)
    ids[wall] = wall_ids[wall]
    m = wall & (Y == FLOOR + 1) & ~stairs
    ids[m] = w.id("polished_deepslate")                            # the skirting
    m = wall & (Y == FLOOR + 5) & ~stairs
    ids[m] = w.id("polished_tuff")                                 # the pale course that runs through every hall
    ceil_ids = _pick(w, VAULT, X, Y, Z, 3.0, 1613)
    ids[ceil] = ceil_ids[ceil]
    pave = _pick(w, PAVING, X, Y, Z, 3.4, 1615)
    ids[floor] = pave[floor]
    # the floors' drawing: rings and rays in the Rotunda, an aisle in the nave, a spine in the galleries
    a12 = np.abs(((ang + 15.0) % 30.0) - 15.0)
    rotf = floor & (Y == FLOOR) & (d < ROT_R)
    ids[rotf & ((np.abs(d - 7.5) < 0.6) | (np.abs(d - 12.0) < 0.6) | ((np.radians(a12) * d < 0.6) & (d > 7.5)))] = \
        w.id("polished_deepslate")
    navef = floor & (Y == FLOOR) & (X >= CX + 15) & (np.abs(Z - CZ) <= 4) & (X <= NAVE_E)
    ids[navef & (np.abs(Z - CZ) == 2)] = w.id("polished_tuff")
    ids[navef & (np.abs(Z - CZ) > 2)] = w.id("deepslate_bricks")
    galf = floor & (Y == FLOOR) & (X == CX) & (np.abs(Z - CZ) > ROT_R)
    ids[galf] = w.id("polished_deepslate")
    # the Descent's own stone: weathered near the top, the crypt's below
    sw = _pick(w, STAIRWALL, X, Y, Z, 2.6, 1617)
    cw = _pick(w, CUTWALL, X, Y, Z, 2.4, 1619)
    tr = _pick(w, TREAD, X, Y, Z, 3.0, 1621)
    m = stairs & (wall | ceil)
    ids[m] = np.where(Y + (hash01(X, Y, Z, 1623) - 0.5) * 4 > 57, cw, sw)[m]
    m = stairs & floor
    ids[m] = tr[m]
    sub[air & rock] = w.id("air")
    sub[shell] = ids[shell]
    half = v["half"] & air
    sub[half] = w.id("tuff_brick_slab[type=bottom]")
    # bars in the windows and the lancets
    bars = (v["win"] & (d >= 15.6) & (d < 16.7)) | (v["lan"] & (X == NAVE_E + 2))
    sub[bars] = w.id("iron_bars")
    n_air = int((air & rock).sum())

    def put(x, y, z, state):
        w.set(x, y, z, state)

    # ---- the heap under the hole: what fell, and what has grown in the light since
    hx, hz = CX + 1, CZ - 1
    for x in range(hx - 8, hx + 9):
        for z in range(hz - 8, hz + 9):
            dd = max(0.0, math.hypot(x - hx, z - hz) + (value(x, z, 3.0, 1631) - 0.5) * 2.4)
            if dd > 7.2:
                continue
            h = 4.2 * (1 - (dd / 7.2) ** 1.2) + (value(x, z, 2.0, 1633) - 0.5) * 1.2
            top = FLOOR + int(round(h))
            for yy in range(FLOOR + 1, top + 1):
                r = hash01(x, yy, z, 1635)
                acc, tot = 0.0, sum(p[1] for p in HEAP)
                for name, wt in HEAP:
                    acc += wt / tot
                    if r < acc:
                        put(x, yy, z, name)
                        break
            if top > FLOOR:
                r = hash01(x, 3, z, 1637)
                if dd < 4.5 and r < 0.45:
                    put(x, top, z, "moss_block")
                    if r < 0.14:
                        put(x, top + 1, z, "fern")
                elif r > 0.9:
                    put(x, top + 1, z, slab("deepslate_brick"))
    for (qx, qz, hh) in ((hx - 9, hz + 4, 2), (hx + 7, hz + 7, 1), (hx + 9, hz - 5, 2), (hx - 4, hz - 9, 1)):
        for yy in range(FLOOR + 1, FLOOR + 1 + hh):                # blocks of the crown, thrown wide
            put(qx, yy, qz, "deepslate_tiles" if yy % 2 else "polished_deepslate")
        put(qx + 1, FLOOR + 1, qz, slab("deepslate_tile"))
    # ---- the Rotunda's columns: twelve, from the floor into the dome
    for k in range(12):
        a = math.radians(15 + 30 * k)
        x, z = int(round(CX + 13.0 * math.cos(a))), int(round(CZ + 13.0 * math.sin(a)))
        y = FLOOR + 1
        while w.name(x, y, z) == "air" and y < CROWN:
            put(x, y, z, "chiseled_deepslate" if y in (FLOOR + 1, SPRING) else "polished_deepslate")
            y += 1
        if k % 2 == 0:
            if abs(CX - x) >= abs(CZ - z):                             # on the pier's face toward the middle
                ix, iz, back = x + (1 if CX > x else -1), z, ("west" if CX > x else "east")
            else:
                ix, iz, back = x, z + (1 if CZ > z else -1), ("north" if CZ > z else "south")
            kit.lamp(c, ix, FLOOR + 4, iz, "wall", back=back)
    # ---- tombs: in the Rotunda's niches and the galleries' bays
    tombs = 0
    for a_deg in NICHES:
        a = math.radians(a_deg)
        for t in (-0.5, 0.5):
            x = int(round(CX + 16.0 * math.cos(a) - t * 1.4 * math.sin(a)))
            z = int(round(CZ + 16.0 * math.sin(a) + t * 1.4 * math.cos(a)))
            if w.name(x, FLOOR + 1, z) == "air":
                put(x, FLOOR + 1, z, "polished_tuff")
                put(x, FLOOR + 2, z, slab("polished_tuff"))
        tombs += 1
    for zc in BAYS:
        for side in (-1, 1):
            x = CX + side * 4
            broken = hash01(zc, side + 5, 0, 1641) < 0.3
            for z in (zc - 1, zc, zc + 1):
                put(x, FLOOR + 1, z, "tuff_bricks" if z != zc else "chiseled_tuff_bricks")
                if not (broken and z == zc + 1):
                    put(x, FLOOR + 2, z, slab("tuff_brick"))
            if broken:
                put(x - side, FLOOR + 1, zc + 1, slab("tuff_brick"))    # the lid's end, on the floor
            tombs += 1
        for side in (-1, 1):                                       # a pier between the bays
            for yy in range(FLOOR + 1, FLOOR + 5):
                for z in (zc - 3, zc + 3):
                    if w.name(CX + side * 3, yy, z) != "air" and yy in (FLOOR + 1, FLOOR + 4):
                        put(CX + side * 3, yy, z, "chiseled_deepslate")
    # ---- the bone chapels: the wall is stacked bones between eight stone ribs, long bones as a band on top
    for zc in (GN - 6, GS + 6):
        for x in range(CX - 8, CX + 9):
            for z in range(zc - 8, zc + 9):
                dc = math.hypot(x - CX, z - zc)
                if not 5.6 <= dc < 7.2:
                    continue
                a = math.degrees(math.atan2(z - zc, x - CX)) % 45.0
                rib = min(a, 45.0 - a) * math.radians(1) * dc < 0.75
                inward = "x" if abs(x - CX) > abs(z - zc) else "z"
                along = "z" if inward == "x" else "x"
                for yy in range(FLOOR + 1, FLOOR + 6):
                    if w.name(x, yy, z) == "air":
                        continue
                    if rib:
                        put(x, yy, z, "chiseled_deepslate" if yy in (FLOOR + 1, FLOOR + 5) else "polished_deepslate")
                    elif yy == FLOOR + 1:
                        put(x, yy, z, "polished_deepslate")
                    elif yy == FLOOR + 5:
                        put(x, yy, z, "polished_tuff")
                    elif yy == FLOOR + 4:
                        put(x, yy, z, "bone_block[axis=%s]" % along)
                    else:
                        put(x, yy, z, "bone_block[axis=%s]" % inward)
        for x in range(CX - 5, CX + 6):                              # the floor: a wheel round the middle stone
            for z in range(zc - 5, zc + 6):
                dc = math.hypot(x - CX, z - zc)
                if w.name(x, FLOOR, z) == "air" or dc > 5.4:
                    continue
                if abs(dc - 3.0) < 0.5:
                    put(x, FLOOR, z, "polished_tuff")
                elif dc < 1.5:
                    put(x, FLOOR, z, "polished_deepslate")
        put(CX, FLOOR, zc, "chiseled_deepslate")
        kit.lamp(c, CX, FLOOR + 6, zc, "hang")
        kit.note(c, "ossuary", CX, FLOOR + 1, zc + (-4 if zc < CZ else 4), face="south" if zc < CZ else "north")
    # ---- the nave: piers, the dais, the empty tomb, the window wall
    for x in range(CX + 17, NAVE_E - 9, 4):
        for side in (-1, 1):
            z = CZ + side * 4
            for yy in range(FLOOR + 1, FLOOR + 7):
                put(x, yy, z, "chiseled_deepslate" if yy in (FLOOR + 1, FLOOR + 6) else "polished_deepslate")
            if (x - CX - 17) % 8 == 0:
                kit.lamp(c, x, FLOOR + 4, z - side, "wall", back="south" if side > 0 else "north")
    for x in range(CX + 17, NAVE_E - 9, 4):                          # a rib over every pair of piers
        for z in range(CZ - 4, CZ + 5):
            top = FLOOR + 6
            while top < FLOOR + 11 and w.name(x, top + 1, z) == "air":
                top += 1
            if top <= FLOOR + 6:
                continue
            for yy in range(FLOOR + 7 if abs(z - CZ) == 4 else top, top + 1):
                put(x, yy, z, "polished_deepslate")
    dx1, dx2 = NAVE_E - 9, NAVE_E - 1
    for x in range(dx1, dx2 + 1):
        for z in range(CZ - 3, CZ + 4):
            put(x, FLOOR + 1, z, stair("deepslate_tile", "east") if x == dx1 else
                "polished_deepslate" if (x + z) % 2 else "deepslate_tiles")
            if dx1 + 2 <= x <= dx2 - 1 and abs(z - CZ) <= 2:
                put(x, FLOOR + 2, z, stair("deepslate_tile", "east") if x == dx1 + 2 else "polished_deepslate")
    tx1, tx2 = dx1 + 3, dx1 + 7                                     # the tomb, long axis east-west
    for x in range(tx1, tx2 + 1):
        for z in (CZ - 1, CZ, CZ + 1):
            ends = x in (tx1, tx2)
            hollow = z == CZ and not ends
            for yy in (FLOOR + 3, FLOOR + 4):
                if hollow and yy == FLOOR + 4:
                    continue
                put(x, yy, z, "chiseled_tuff" if (ends and z == CZ and yy == FLOOR + 4) else
                    "chiseled_tuff_bricks" if (x == (tx1 + tx2) // 2 and z != CZ and yy == FLOOR + 4) else "polished_tuff")
            if x >= tx1 + 2:                                        # the lid, pushed east: the west end stands open
                put(x, FLOOR + 5, z, slab("polished_tuff"))
    put(tx2 + 1, FLOOR + 3, CZ - 1, slab("polished_tuff"))
    put(tx2 + 1, FLOOR + 3, CZ, slab("polished_tuff"))
    for z in (CZ - 3, CZ, CZ + 3):                                  # the lancets' dressed jambs, inside
        for yy in range(FLOOR + 1, FLOOR + 10):
            for zz in (z - 1, z + 1):
                if w.name(NAVE_E + 1, yy, zz) not in ("air", "iron_bars"):
                    put(NAVE_E + 1, yy, zz, "polished_deepslate")
        if w.name(NAVE_E + 1, FLOOR + 1, z) != "air":
            put(NAVE_E + 1, FLOOR + 1, z, "chiseled_deepslate")
    kit.note(c, "kings_tomb", (tx1 + tx2) // 2, FLOOR + 3, CZ)
    # ---- lamps along the galleries, the Long Rows and the Descent
    for z in list(range(GN + 3, CZ - 16, 9)) + list(range(CZ + 18, GS - 1, 9)):
        side = 1 if (z // 9) % 2 else -1
        if w.name(CX + side * 2, FLOOR + 3, z) == "air" and w.name(CX + side * 3, FLOOR + 3, z) != "air":
            kit.lamp(c, CX + side * 2, FLOOR + 3, z, "wall", back="east" if side > 0 else "west")
    for z in list(range(GN - 2, CZ - 8, 12)) + list(range(CZ + 10, GS + 4, 12)):
        kit.lamp(c, LOOP_X + 1, FLOOR + 3, z, "wall", back="east")
    for x in (CX + 9, CX + 14):
        kit.lamp(c, x, FLOOR + 3, GN - 7, "wall", back="north")
        kit.lamp(c, x, FLOOR + 3, GS + 7, "wall", back="south")
    hel_lamps = 0
    for k in range(2, 28, 2):                                        # one every nine steps or so, on the outer wall
        t = k / 28.0
        a = math.radians(A0 - SWEEP * t)
        f = int(round(2 * RIM_Y - (2 * RIM_Y - 2 * FLOOR) * t)) // 2
        x, z = int(round(CX + 21.0 * math.cos(a))), int(round(CZ + 21.0 * math.sin(a)))
        back = ("east" if math.cos(a) > 0 else "west") if abs(math.cos(a)) > abs(math.sin(a)) else (
            "south" if math.sin(a) > 0 else "north")
        if w.name(x, f + 3, z) == "air":
            kit.lamp(c, x, f + 3, z, "wall", back=back)
            hel_lamps += 1
    # ---- at the surface: the kerb of the open cut, the two stones, the broken ground round the hole
    Hs = g.H
    cutcol = (v["cut"].any(axis=0))
    depth = np.where(cutcol, Hs[z1 - P.Z0:z2 + 1 - P.Z0, x1 - P.X0:x2 + 1 - P.X0] - v["helfloor"][0], 0)
    deep = cutcol & (depth >= 2)
    edge = ndimage.binary_dilation(deep, structure=np.ones((3, 3), bool)) & ~cutcol
    kerb = 0
    for iz, ix in zip(*np.nonzero(edge)):
        x, z = x1 + int(ix), z1 + int(iz)
        gy = int(Hs[z - P.Z0, x - P.X0])
        r = hash01(x, 1, z, 1651)
        if r < 0.1 or w.name(x, gy + 1, z) != "air":
            continue
        put(x, gy, z, "cobblestone" if r < 0.6 else "mossy_cobblestone")
        put(x, gy + 1, z, KERB[int(r * 41) % 4])
        kerb += 1
    a = math.radians(A0 - 5)
    for rad, seed in ((17.0, 1661), (23.0, 1663)):
        x, z = int(round(CX + rad * math.cos(a))), int(round(CZ + rad * math.sin(a)))
        rockwork.monolith(w, x, int(Hs[z - P.Z0, x - P.X0]) + 1, z, 7.5, "x", 2, seed, "waste",
                          soft=("air", "short_grass", "dead_bush", "cobblestone_wall", "andesite_wall",
                                "mossy_cobblestone_wall"))
    for x in range(CX - 17, CX + 18):
        for z in range(CZ - 17, CZ + 18):
            dd = math.hypot(x - CX, z - CZ)
            gy = int(Hs[z - P.Z0, x - P.X0])
            if 10.5 < dd < 16.5 and w.name(x, gy, z) in ("coarse_dirt", "rooted_dirt", "grass_block", "packed_mud",
                                                         "podzol", "gravel", "tuff") and w.name(x, gy + 1, z) == "air":
                r = hash01(x, 2, z, 1653)
                if r < (16.5 - dd) / 5.0:
                    put(x, gy, z, ("tuff", "cobbled_deepslate", "gravel", "coarse_dirt")[int(r * 53) % 4])
    sx, sz = int(round(CX + 20 * math.cos(math.radians(A0)))), int(round(CZ + 20 * math.sin(math.radians(A0))))
    w.marks["sinkhole"] = [sx - 2.5, RIM_Y + 1, sz + 1.5]
    w.marks["crypt_gate"] = [sx + 0.5, RIM_Y + 1, sz + 0.5]
    w.marks["crypt"] = [CX - 9.5, FLOOR + 1, CZ + 0.5]
    w.marks["kings_tomb"] = [(tx1 + tx2) / 2.0 + 0.5, FLOOR + 3, CZ + 0.5]
    w.marks["veil_window"] = [NAVE_E + 0.5, FLOOR + 1, CZ + 0.5]
    w.marks["crypt_zone"] = [x1, z1, x2, z2, CEILING]
    rim = [int(np.nonzero(~g.land[z - P.Z0, CX - P.X0:])[0][0]) + CX for z in (CZ - 3, CZ, CZ + 3)]
    log("crypt: %d cells dug, %d lined, %d thin, %d tombs, kerb %d, stair lamps %d, cliff at x %s (lancets from %d)"
        % (n_air, int(shell.sum()), int(thin.sum()), tombs, kerb, hel_lamps, rim, NAVE_E + 1))
