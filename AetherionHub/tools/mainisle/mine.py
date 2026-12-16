"""Southridge: the Shabby Mine in the hills south of Lullvane.

The mine road crosses the mine yard (level 80). East of it a cutting runs into the hill to the adit; a timbered
tunnel with a cart track leads to a gallery over the ore hall under the hilltop, where coal, iron and copper stand
in the walls. A shaft rises from the hall to the headframe on the hill, the district's landmark. Around the yard:
the Shift House (Shaft Foreman), the Weigh House (Quarry Broker), the assay office (the Assayer), the sorting shed
at the end of the track, the cart shed, the spoil tip (the Slag Poet sits at its foot). North of the yard, down
the road, the miners' row.

The hall's rock is stone on purpose: on mmo-r stone and ore are mined and grow back (AetherionMining), and a mine
whose walls cannot be mined is mean. Timber, floor and everything outside the mine are not minable.
"""
import math

import numpy as np
from scipy import ndimage

import kit
import land
import plan as P
import town as T
from build import Canvas, Mix, mix_set, stair, slab
from noise import Rng, hash01

Y = 80                                          # the yard's ground block
CUT = (53, 109, 63, 115)                        # the cutting into the hill: x1, z1, x2, z2 (floor at Y)
PORTAL_X = 64                                   # the adit: the first column of the tunnel
TZ1, TZ2 = 110, 114                             # the tunnel's width
RAIL_Z = 113
HALL = (88, 118, 13.0, 12.0)                    # the ore hall: centre x, z, radii
FLOOR = 76                                      # its floor block
PILLARS = [(82, 124, 2.3), (95, 112, 2.0)]      # rock left standing: x, z, radius
SHAFT = (92, 122)
HEAD_Y = 99                                     # the hilltop's ground block at the headframe
SPOIL = (67, 88, 11.0, 7.0)                     # the tip: x, z, radius, height
DECK = (77, 109, 84, 115)                       # the gallery at the tunnel's end

# plots: name -> (x1, z1, x2, z2, the side its front looks to)
PLOTS = {
    "shift": (9, 83, 17, 93, "east"),
    "weigh": (12, 101, 22, 109, "east"),
    "assay": (41, 85, 48, 93, "west"),
    "sorting": (42, 104, 51, 110, "south"),
    "carts": (13, 113, 21, 121, "east"),
    "winch": (79, 119, 85, 125, "east"),
}
STAGES = {                                      # NPC id -> (x, z, facing): feet on the yard's ground
    "foreman": (20, 88, "east"),
    "quarry_broker": (26, 105, "east"),
    "ore_ledger": (38, 89, "west"),
    "slag_poet": (53, 96, "west"),
}

# the yard is beaten grey: gravel with the stone the carts lose, earth only in the odd hollow (and at its ragged rim)
YARDMIX = Mix([("coarse_dirt", 0.55), ("gravel", 5), ("cobblestone", 2.2), ("andesite", 1.5), ("tuff", 0.7)], scale=1.6,
              seed=701)
APRON = Mix([("cobblestone", 4), ("andesite", 2.2), ("gravel", 1.4), ("stone_bricks", 0.8)], scale=1.9, seed=702)
MINEFLOOR = Mix([("cobblestone", 3), ("gravel", 2), ("andesite", 2), ("coarse_dirt", 1.2), ("tuff", 1)], scale=2.4,
                seed=703)
SPOILMIX = Mix([("tuff", 3), ("cobbled_deepslate", 2.4), ("andesite", 2), ("cobblestone", 2), ("gravel", 1.5),
                ("coarse_dirt", 0.8)], scale=2.2, seed=705)
DECKMIX = Mix([("spruce_planks", 5), ("dark_oak_planks", 1.2)], scale=1.4, seed=707)
LOG = "spruce_log"

PIT = kit.Style("pit", kit.FIELDSTONE, "cobblestone", "spruce", kit.DAUB, kit.SLATE, base2=kit.ROUGH, wood="dark_oak",
                shutter="spruce", door="spruce")
PITBOARD = kit.STYLES["boards"].but(roof=kit.SLATE)
ASSAY = kit.Style("assay", kit.STONE, "stone_bricks", "stripped_dark_oak", kit.WHITE, kit.SLATE, base2=kit.ROUGH)
ROWPAL = [
    (PIT, 3.0),
    (kit.STYLES["boards"], 2.0),
    (kit.STYLES["craft"], 1.5),
    (PIT.but(roof=kit.SHINGLE), 1.5),
]


class Spot:
    """What town.house needs to know of a town, for a house that stands alone."""

    def __init__(self, y, seed):
        self.y, self.seed = y, seed


def _lot(name, kind="civic"):
    x1, z1, x2, z2, face = PLOTS[name]
    return T.Lot(x1, z1, x2, z2, face, 2, kind)


# ------------------------------------------------------------------------------------------------ the ground
def _row_lots(g):
    """The miners' row: cottages on both sides of the mine road north of the yard, each on its own level."""
    lots = []
    road = (g.h2 >= 0) & (g.use == land.ROAD)
    for i, (za, side) in enumerate([(39, -1), (53, 1), (61, -1), (63, 1), (71, -1)]):
        zm = za + 3
        xs = np.nonzero(road[zm - P.Z0, 0 - P.X0:40 - P.X0])[0]
        if not xs.size:
            continue
        lo, hi = int(xs.min()), int(xs.max())
        y = int(g.h2[zm - P.Z0, lo - P.X0] // 2)
        if side < 0:
            lot = T.Lot(lo - 11, za, lo - 4, za + 6, "east", 2)
        else:
            lot = T.Lot(hi + 4, za, hi + 11, za + 6, "west", 2)
        if (g.h2[g.sl(lot.x1 - 1, lot.z1 - 1, lot.x2 + 1, lot.z2 + 1)] >= 0).any():
            continue                                                    # a street runs here
        lot.id = 40 + i
        lot.y = y
        lots.append(lot)
    return lots


def plan(g):
    XI, ZI = land.XI, land.ZI
    road = g.h2 >= 0
    dry = g.water < -900
    # the yard: level, and what the mine needs beside the road
    d = np.hypot(XI - 30, ZI - 98)
    yard = (d < 31) & (np.abs(g.Hf - Y) < 1.0) & ~road & dry
    yard |= (XI >= 40) & (XI <= 52) & (ZI >= 102) & (ZI <= 116) & ~road
    g.Hf[yard] = Y
    g.use[yard & np.isin(g.use, (land.FREE, land.PATH))] = land.SITE
    g.mine_yard = yard
    # the cutting, and the face it ends on
    x1, z1, x2, z2 = CUT
    cut = (XI >= x1) & (XI <= x2) & (ZI >= z1) & (ZI <= z2)
    g.Hf[cut] = Y
    g.use[cut] = land.SITE
    g.mine_yard = g.mine_yard | cut
    back = (XI > x2) & (XI <= x2 + 9) & (ZI >= z1 - 4) & (ZI <= z2 + 4)
    g.Hf[back] = np.maximum(g.Hf[back], Y + 9.4)
    side = (XI >= x1 + 3) & (XI <= x2) & ((ZI == z1 - 1) | (ZI == z2 + 1))
    g.Hf[side] = np.maximum(g.Hf[side], Y + 4 + (XI[side] - x1 - 3) * 0.7)
    # the hilltop under the headframe
    sx, sz = SHAFT
    d = np.hypot(XI - (sx - 3), ZI - sz)
    wgt = 1 - land.smooth(d, 9, 24)
    g.Hf[:] = g.Hf * (1 - wgt) + HEAD_Y * wgt
    g.use[(d < 10) & (g.use == land.FREE)] = land.SITE
    # the spoil tip: waste rock at its angle of rest, flat on top
    px, pz, pr, ph = SPOIL
    d = np.hypot(XI - px, ZI - pz) + (land.fbm01(XI, ZI, 7, 2, 4411) - 0.5) * 3.5
    tip = np.clip((pr - d) * 0.85, 0, ph) * dry * ~road
    g.Hf[:] = g.Hf + tip
    g.spoil = tip > 0.4
    g.use[g.spoil & (g.use == land.FREE)] = land.SITE
    # the miners' row
    g.mine_row = _row_lots(g)
    for lot in g.mine_row:
        g.level(lot.x1 - 1, lot.z1 - 1, lot.x2 + 1, lot.z2 + 1, lot.y, margin=3)
        if lot.face == "east":
            g.level(lot.x2 + 1, lot.z1 + 1, lot.x2 + 3, lot.z2 - 1, lot.y, margin=1)
        else:
            g.level(lot.x1 - 3, lot.z1 + 1, lot.x1 - 1, lot.z2 - 1, lot.y, margin=1)


# ------------------------------------------------------------------------------------------------ underground
class Vol:
    """A boolean volume in world coordinates."""

    def __init__(self, x1, y1, z1, x2, y2, z2):
        self.x1, self.y1, self.z1 = x1, y1, z1
        self.a = np.zeros((y2 - y1 + 1, z2 - z1 + 1, x2 - x1 + 1), bool)

    def box(self, x1, y1, z1, x2, y2, z2, v=True):
        self.a[y1 - self.y1:y2 - self.y1 + 1, z1 - self.z1:z2 - self.z1 + 1, x1 - self.x1:x2 - self.x1 + 1] = v

    def grids(self):
        ny, nz, nx = self.a.shape
        return np.meshgrid(self.y1 + np.arange(ny), self.z1 + np.arange(nz), self.x1 + np.arange(nx), indexing="ij")


def _put(w, mask, vol, state_or_ids):
    """Set the masked cells of the volume into the world (ids: one state, or an array shaped like the volume)."""
    Yg, Zg, Xg = vol.grids()
    ok = mask & (Xg >= w.x0) & (Xg < w.x0 + w.sx) & (Zg >= w.z0) & (Zg < w.z0 + w.sz) & (Yg >= w.y0) & (Yg < w.y0 + w.sy)
    if not ok.any():
        return 0
    iy, iz, ix = Yg[ok] - w.y0, Zg[ok] - w.z0, Xg[ok] - w.x0
    w.blocks[iy, iz, ix] = w.id(state_or_ids) if isinstance(state_or_ids, str) else state_or_ids[ok]
    return int(ok.sum())


def cavity():
    """The mine's air: tunnel, hall, shaft."""
    hx, hz, rx, rz = HALL
    v = Vol(PORTAL_X, FLOOR - 4, 100, 108, HEAD_Y + 2, 138)
    Yg, Zg, Xg = v.grids()
    rho = np.hypot((Xg - hx) / rx, (Zg - hz) / rz) + (land.fbm01(Xg, Zg, 8, 2, 4421) - 0.5) * 0.24
    dome = np.clip(1 - rho ** 2, 0, 1) ** 0.55
    ceil = FLOOR + 3.4 + 9.6 * dome + (land.fbm01(Xg, Zg, 5, 2, 4423) - 0.5) * 2.6
    hall = (rho < 1.0) & (Yg > FLOOR) & (Yg <= ceil)
    wob = (land.fbm01(Xg + Yg * 0.6, Zg - Yg * 0.4, 3, 1, 4425) - 0.5) * 1.6
    for (px, pz, pr) in PILLARS:
        hall &= (np.hypot(Xg - px, Zg - pz) + wob) > pr + 0.9 * np.clip((Yg - FLOOR - 5) / 5.0, -0.6, 1) ** 2
    v.a |= hall
    v.box(PORTAL_X, Y + 1, TZ1, DECK[0] + 4, Y + 4, TZ2)                                  # the tunnel
    sx, sz = SHAFT
    v.box(sx - 1, FLOOR + 6, sz - 1, sx + 1, HEAD_Y + 2, sz + 1)                           # the shaft
    v.hall = hall
    return v


def underground(w, g, log=print):
    v = cavity()
    Yg, Zg, Xg = v.grids()
    cav = v.a
    air = w.id("air")
    top = g.H[np.clip(Zg - P.Z0, 0, P.SZ - 1), np.clip(Xg - P.X0, 0, P.SX - 1)]
    assert int((top - Yg)[v.hall].min()) >= 5, "the ore hall comes too close to the hill's surface"
    # the rock around the air: stone, with veins that dip through it
    near = ndimage.binary_dilation(cav, structure=np.ones((3, 3, 3), bool), iterations=3) & ~cav
    near &= (Yg <= top - 3) & (Yg > FLOOR)
    skin = ndimage.binary_dilation(cav, structure=np.ones((3, 3, 3), bool), iterations=2) & near
    ids = np.full(cav.shape, w.id("stone"), np.uint16)
    hallside = (Xg >= DECK[0] - 1)
    for name, share, seed, (a, b, c2, d2), scale in (
            ("coal_ore", 0.12, 4431, (0.8, 0.0, 0.0, 0.5), 4.2),
            ("iron_ore", 0.095, 4433, (0.0, 0.9, -0.6, 0.0), 3.8),
            ("copper_ore", 0.075, 4435, (-0.7, 0.3, 0.4, 0.6), 3.6)):
        f = land.fbm01(Xg + a * Yg + b * Zg * 0.2, Zg + c2 * Yg + d2 * Xg * 0.2, scale, 2, seed)
        sel = skin & hallside if name != "coal_ore" else skin
        thr = np.quantile(f[sel], 1 - share)
        ids[skin & (f > thr) & (hallside | (name == "coal_ore"))] = w.id(name)
    n = _put(w, near, v, ids)
    ores = {k: int((ids[skin] == w.id(k)).sum()) for k in ("coal_ore", "iron_ore", "copper_ore")}
    # the floor under the air
    under = np.zeros_like(cav)
    under[:-1] = cav[1:]
    floor = under & ~cav
    fl = np.zeros(cav.shape, np.uint16)
    ys, zs, xs = np.nonzero(floor)
    for yy, zz, xx in zip(ys, zs, xs):
        fl[yy, zz, xx] = w.id(MINEFLOOR.at(int(v.x1 + xx), int(v.y1 + yy), int(v.z1 + zz)))
    _put(w, floor & (Yg <= top - 2), v, fl)
    _put(w, cav, v, "air")
    log("mine: %d cells of air, %d of stone around it, ore %s" % (int(cav.sum()), n, ores))
    c = Canvas(w, 0, 0, 0)
    hx, hz, rx, rz = HALL

    # ---- the adit: a timber frame proud of the face, masonry around the mouth
    px = PORTAL_X
    for z in range(TZ1 - 2, TZ2 + 3):
        for y in range(Y + 1, Y + 8):
            if not (TZ1 <= z <= TZ2 and y <= Y + 4) and not w.is_air(px, y, z):
                mix_set(c, px, y, z, kit.ROUGH)
    for x in (px - 1, px):
        for z in (TZ1 - 1, TZ2 + 1):
            for y in range(Y + 1, Y + 5):
                w.set(x, y, z, LOG + "[axis=y]")
        for z in range(TZ1 - 1, TZ2 + 2):
            w.set(x, Y + 5, z, LOG + "[axis=z]")
    for z in range(TZ1, TZ2 + 1):
        w.set(px - 1, Y + 6, z, "spruce_planks")
        if z in (TZ1, TZ2):
            w.set(px - 1, Y + 4, z, stair("spruce", "north" if z == TZ1 else "south", top=True))
    kit.note(c, "sign", px - 2, Y + 6, (TZ1 + TZ2) // 2, face="west", text="mine")
    kit.lamp(c, px - 2, Y + 4, TZ1 - 1, "wall", back="east")
    kit.lamp(c, px - 2, Y + 4, TZ2 + 1, "wall", back="east")
    w.marks["mine_mouth"] = [px - 3 + 0.5, Y + 1, (TZ1 + TZ2) // 2 + 0.5]

    # ---- the tunnel: sets of posts and caps, boards between them
    x_end = DECK[0] - 1
    for x in range(px + 2, x_end + 1, 3):
        for z in (TZ1, TZ2):
            for y in range(Y + 1, Y + 4):
                w.set(x, y, z, LOG + "[axis=y]")
        for z in range(TZ1, TZ2 + 1):
            w.set(x, Y + 4, z, LOG + "[axis=z]")
        w.set(x, Y + 3, TZ1 + 1, stair("spruce", "north", top=True))
        w.set(x, Y + 3, TZ2 - 1, stair("spruce", "south", top=True))
    for x in range(px + 1, x_end + 1):
        if (x - px - 2) % 3:
            for z in range(TZ1 + 1, TZ2):
                if hash01(x, 7, z, 4441) < 0.72:
                    w.set(x, Y + 4, z, slab("spruce", top=True))
        if (x - px - 2) % 6 == 3:
            kit.lamp(c, x, Y + 3, TZ1 + 1, "hang")

    # ---- the gallery over the hall, its stair down, the hoist
    dx1, dz1, dx2, dz2 = DECK
    for x in range(dx1, dx2 + 1):
        for z in range(dz1, dz2 + 1):
            if w.is_air(x, Y, z):
                w.set(x, Y, z, DECKMIX.at(x, Y, z))
    for x in range(dx1, dx2 + 1):                                        # joists under the deck, posts to the floor
        for z in (dz1, dz2):
            if w.name(x, Y, z).endswith("_planks") and w.is_air(x, Y - 1, z):
                w.set(x, Y - 1, z, LOG + "[axis=x]")
    for (x, z) in ((dx2, dz1), (dx2, dz2), (dx2 - 4, dz1), (dx2 - 4, dz2)):
        y = Y - 1
        while y > FLOOR and (w.is_air(x, y, z) or w.name(x, y, z).endswith("_log")):
            w.set(x, y, z, LOG + "[axis=y]")
            y -= 1
    sz1 = TZ1                                                            # the stair: three wide, down to the east
    for i in range(4):
        for z in range(sz1, sz1 + 3):
            w.set(dx2 + 1 + i, Y - i, z, stair("spruce", "west"))
            if w.is_air(dx2 + 1 + i, Y - i - 1, z) and Y - i - 1 > FLOOR:
                w.set(dx2 + 1 + i, Y - i - 1, z, stair("spruce", "east", top=True))
    rail = "spruce_fence"
    for x in range(dx1, dx2 + 1):
        for z in (dz1, dz2):
            if w.name(x, Y, z).endswith("_planks") and w.is_air(x, Y + 1, z):
                w.set(x, Y + 1, z, rail)
    for z in range(dz1, dz2 + 1):
        if not (sz1 <= z < sz1 + 3) and w.name(dx2, Y, z).endswith("_planks"):
            w.set(dx2, Y + 1, z, rail)
    kit.note(c, "hoist", dx2 - 2, Y + 1, dz2, face="south")
    kit.lamp(c, dx2, Y + 2, dz1, "post")
    kit.lamp(c, dx2, Y + 2, dz2, "post")

    # ---- the cart track from the gallery through the tunnel and the cutting to the sorting shed
    for x in range(45, dx2 - 1):
        if w.is_air(x, Y + 1, RAIL_Z) and not w.is_air(x, Y, RAIL_Z):
            if w.name(x, Y, RAIL_Z) in ("gravel", "coarse_dirt", "packed_mud"):
                w.set(x, Y, RAIL_Z, "cobblestone")
            w.set(x, Y + 1, RAIL_Z, "rail[shape=east_west,waterlogged=false]")
    w.set(44, Y + 1, RAIL_Z, LOG + "[axis=z]")
    w.set(dx2 - 1, Y + 1, RAIL_Z, LOG + "[axis=z]")
    kit.note(c, "minecart", 47, Y + 1, RAIL_Z, axis="x", load="ore")
    kit.note(c, "minecart", 59, Y + 1, RAIL_Z, axis="x", load="ore")
    kit.note(c, "minecart", dx2 - 3, Y + 1, RAIL_Z, axis="x", load="empty")

    # ---- the hall: props of timber under the roof, a working stage on the south wall, the sump, the shaft's foot
    for (x, z) in ((80, 117), (86, 126), (93, 127), (97, 119), (90, 110), (84, 111)):
        if not w.is_air(x, FLOOR + 1, z):
            continue
        y = FLOOR + 1
        while y < HEAD_Y and w.is_air(x, y, z):
            w.set(x, y, z, LOG + "[axis=y]")
            y += 1
        if y - FLOOR > 4:
            for (ddx, ddz, f) in ((1, 0, "west"), (-1, 0, "east"), (0, 1, "north"), (0, -1, "south")):
                if w.is_air(x + ddx, y - 1, z + ddz) and hash01(x + ddx, y, z + ddz, 4443) < 0.6:
                    w.set(x + ddx, y - 1, z + ddz, stair("spruce", f, top=True))
        kit.lamp(c, x, FLOOR + 3, z + 1 if w.is_air(x, FLOOR + 3, z + 1) else z - 1, "wall",
                 back="north" if w.is_air(x, FLOOR + 3, z + 1) else "south")
    for x in range(85, 92):                                              # the working stage: a deck four up
        for z in range(127, 131):
            if w.is_air(x, FLOOR + 4, z) and w.is_air(x, FLOOR + 5, z) and w.is_air(x, FLOOR + 6, z):
                w.set(x, FLOOR + 4, z, DECKMIX.at(x, FLOOR + 4, z))
    for (x, z) in ((85, 127), (91, 127), (88, 127)):
        if w.name(x, FLOOR + 4, z).endswith("_planks"):
            for y in range(FLOOR + 1, FLOOR + 4):
                w.set(x, y, z, LOG + "[axis=y]")
    for y in range(FLOOR + 1, FLOOR + 5):
        if w.name(88, FLOOR + 4, 127).endswith("_planks"):
            w.set(88, y, 126, "ladder[facing=north,waterlogged=false]")
    for (x, z) in ((98, 113), (99, 114), (98, 114), (99, 115), (100, 115), (100, 114)):     # the sump
        if w.is_air(x, FLOOR + 1, z) and all(not w.is_air(x + a, FLOOR, z + b) for a, b in
                                             ((1, 0), (-1, 0), (0, 1), (0, -1))):
            w.set(x, FLOOR, z, "water")
            w.set(x, FLOOR - 1, z, "clay")
    sx, sz = SHAFT
    for x in range(sx - 2, sx + 3):                                      # the shaft: timbered where it meets the day
        for z in range(sz - 2, sz + 3):
            ring = max(abs(x - sx), abs(z - sz)) == 2
            if not ring:
                continue
            for y in range(HEAD_Y - 6, HEAD_Y + 1):
                corner = abs(x - sx) == 2 and abs(z - sz) == 2
                w.set(x, y, z, LOG + "[axis=y]" if corner else DECKMIX.at(x, y, z))
    for y in range(FLOOR + 4, HEAD_Y + 13):
        w.set(sx, y, sz, "chain[axis=y,waterlogged=false]")
    kit.note(c, "kibble", sx, FLOOR + 3, sz)
    for x in range(sx - 1, sx + 2):
        for z in range(sz - 1, sz + 2):
            w.set(x, FLOOR, z, DECKMIX.at(x, FLOOR, z))
    for (x, z, k) in ((84, 121, "oreheap"), (93, 116, "oreheap"), (96, 124, "oreheap"), (80, 121, "pickrack"),
                      (90, 125, "barrow"), (86, 114, "barrow")):
        if w.is_air(x, FLOOR + 1, z):
            kit.note(c, k, x, FLOOR + 1, z)
    for (x, z) in ((83, 119), (94, 120), (89, 113), (97, 116)):
        if w.is_air(x, FLOOR + 1, z):
            kit.lamp(c, x, FLOOR + 1, z, "post")
    w.marks["ore_hall"] = [hx + 1.5, FLOOR + 1, hz + 0.5]
    w.marks["shabby_mine"] = dict(centre=[hx - 6, Y, hz - 2], radius=26)


# ------------------------------------------------------------------------------------------------ on the hill
def headframe(w, g):
    """The headframe over the shaft: four legs of spruce, two decks, the sheave under a small roof."""
    sx, sz = SHAFT
    c = Canvas(w, sx, HEAD_Y, sz)
    for dx in range(-6, 7):
        for dz in range(-6, 7):
            d = math.hypot(dx, dz)
            m = max(abs(dx), abs(dz))
            if m <= 1:
                continue
            if d <= 5.6 and not c.is_air(dx, 0, dz):
                mix_set(c, dx, 0, dz, kit.ROUGH if m == 2 else YARDMIX)
            if m == 2:
                c.set(dx, 1, dz, "spruce_fence")
    for lx in (-3, 3):
        for lz in (-3, 3):
            for y in range(1, 13):
                c.set(lx, y, lz, LOG + "[axis=y]")
            c.set(lx, 0, lz, "cobblestone")
    for y in (4, 8, 12):                                                 # girts
        for i in range(-2, 3):
            for s in (-3, 3):
                c.set(i, y, s, LOG + "[axis=x]")
                c.set(s, y, i, LOG + "[axis=z]")
    for y in (3, 7, 11):                                                 # braces under them
        for s in (-3, 3):
            c.set(-2, y, s, stair("spruce", "west", top=True))
            c.set(2, y, s, stair("spruce", "east", top=True))
            c.set(s, y, -2, stair("spruce", "north", top=True))
            c.set(s, y, 2, stair("spruce", "south", top=True))
    for dx in range(-3, 4):                                              # the upper deck with its rail
        for dz in range(-3, 4):
            m = max(abs(dx), abs(dz))
            if m <= 1 or (abs(dx) == 3 and abs(dz) == 3):
                continue
            if m == 2:
                wx, wy, wz = c.at(dx, 8, dz)
                c.set(dx, 8, dz, DECKMIX.at(wx, wy, wz))
            elif m == 3:
                c.set(dx, 9, dz, "spruce_fence")
    for y in range(1, 9):                                                # the ladder up the north-west leg
        c.set(-3, y, -2, "ladder[facing=south,waterlogged=false]")
    c.set(-3, 9, -2, "air")
    c.set(-3, 8, -2, "air")
    for i in range(-3, 4):                                               # the plates and the sheave's beam
        c.set(i, 13, 0, LOG + "[axis=x]")
        c.set(i, 13, -3, LOG + "[axis=x]")
        c.set(i, 13, 3, LOG + "[axis=x]")
    kit.note(c, "sheave", 0, 14, 0, axis="x")
    for i, dz in enumerate(range(-4, 0)):                                # the roof: shingles, ridge east-west
        for dx in range(-4, 5):
            wx, wy, wz = c.at(dx, 13 + i, dz)
            mat = "dark_oak" if hash01(wx, wy, wz, 4451) < 0.22 else "spruce"
            c.set(dx, 13 + i, dz, stair(mat, "south"))
            c.set(dx, 13 + i, -dz, stair(mat, "north"))
    for dx in range(-4, 5):
        c.set(dx, 17, 0, slab("spruce"))
        c.set(dx, 16, 0, "spruce_planks")
    for s in (-3, 3):
        for dz in range(-2, 3):
            for y in range(14, 14 + 2 - abs(dz) + 1):
                c.set(s, y, dz, "spruce_planks" if (dz + y) % 3 else "dark_oak_planks")
    kit.lamp(c, 0, 12, -2, "hang")
    kit.lamp(c, 4, 2, 3, "wall", back="west")
    kit.note(c, "flag", 0, 18, 0)
    w.marks["headframe"] = [sx, HEAD_Y + 1, sz]


# ------------------------------------------------------------------------------------------------ buildings
def open_shed(w, lot, y, style, seed, axis="x", high=5, floor=YARDMIX):
    """A roof on posts with three boarded walls, the front open. Returns (canvas, W, D, the front's z)."""
    c = lot.canvas(w, y)
    W, D = lot.w, lot.d
    b = kit.Building(c, style, seed=seed, ground=high + 1, storey=4, lit=False)
    b.wing(0, 0, W - 1, D - 2, floors=1, stone=0, axis=axis, prof="soft" if axis == "z" else "plain", over=1)
    b.build()
    zf = D - 2
    frame = style.frame
    posts = sorted(set([0, W - 1] + [round(i * (W - 1) / max(1, round((W - 1) / 4.0))) for i in
                                      range(1, max(1, round((W - 1) / 4.0)))]))
    for x in range(1, W - 1):
        for yy in range(1, high + 1):
            c.set(x, yy, zf, "air")
        c.set(x, high + 1, zf, "%s_log[axis=x]" % frame)
    for x in posts:
        for yy in range(1, high + 1):
            c.set(x, yy, zf, "%s_log[axis=y]" % frame)
    for x in posts:
        if x + 1 < W - 1 and x + 1 not in posts:
            c.set(x + 1, high, zf, stair(style.wood, "west", top=True))
        if x - 1 > 0 and x - 1 not in posts:
            c.set(x - 1, high, zf, stair(style.wood, "east", top=True))
    for x in range(1, W - 1):
        for z in range(1, zf):
            mix_set(c, x, 0, z, floor)
            for yy in range(1, high + 1):
                c.set(x, yy, z, "air")
    return c, W, D, zf


def shift_house(w):
    """The Shift House: the Foreman's office, the bell that calls the shift on its gable."""
    lot = _lot("shift")
    c = lot.canvas(w, Y)
    W, D = lot.w, lot.d                                                  # 11 x 9
    b = kit.Building(c, PIT, seed=711, ground=5, storey=4)
    b.wing(0, 0, W - 1, D - 3, floors=2, stone=1, axis="x", prof="tall")
    b.wing(W - 6, 2, W - 1, D - 1, floors=2, stone=1, axis="z", jetty={"south": 1}, prof="flare")
    b.door(wing=0, at=2)
    b.chimney(2, 2, rise=3)
    b.build()
    kit.note(c, "bell", W - 4, b.fy(1) + 5, D, face="south")
    kit.note(c, "sign", 2, 4, D - 2, face="south", text="shift")
    kit.note(c, "bench", 0, 1, D - 1, face="south")
    return b


def weigh_house(w):
    """The Weigh House: the Quarry Broker's scale under an open gable, his counting room behind."""
    lot = _lot("weigh")
    c, W, D, zf = open_shed(w, lot, Y, PITBOARD, 713, axis="z", high=5,
                            floor=Mix([("cobblestone", 3), ("andesite", 2), ("stone_bricks", 1)], seed=709))
    for x in range(1, W - 1):                                            # the counting room: a boarded back third
        for yy in range(1, 6):
            wx, wy, wz = c.at(x, yy, 3)
            c.set(x, yy, 3, kit.BOARDS.at(wx, wy, wz))
    for yy in (1, 2):
        c.set(W // 2, yy, 3, "air")
    c.set(W // 2, 1, 3, "spruce_door[facing=north,half=lower,hinge=left,open=false,powered=false]")
    c.set(W // 2, 2, 3, "spruce_door[facing=north,half=upper,hinge=left,open=false,powered=false]")
    c.set(2, 3, 3, "glass_pane"), c.set(W - 3, 3, 3, "glass_pane")
    kit.note(c, "scale", W // 2, 1, zf - 2, face="south")
    kit.note(c, "oreheap", 2, 1, zf - 1)
    kit.note(c, "sign", W // 2, 6, zf + 1, face="south", text="weigh")
    kit.lamp(c, W // 2, 5, zf - 2, "hang")
    return c


def assay_office(w):
    """The assay office: a small house all of stone, its furnace's chimney bigger than it needs."""
    lot = _lot("assay")
    c = lot.canvas(w, Y)
    W, D = lot.w, lot.d                                                  # 9 x 8
    b = kit.Building(c, ASSAY, seed=717, ground=5, storey=4)
    b.wing(0, 0, W - 1, D - 2, floors=2, stone=1, axis="x", jetty={"south": 1}, prof="tall")
    b.door(at=W - 3)
    b.chimney(2, 3, rise=4, wide=2)
    b.build()
    kit.note(c, "sign", W - 3, 4, D - 1, face="south", text="assay")
    kit.note(c, "assaybench", 2, 1, D)
    return b


def sorting_shed(w):
    """The sorting shed at the end of the track: the ore is tipped, picked over and loaded on the wagons."""
    lot = _lot("sorting")
    c, W, D, zf = open_shed(w, lot, Y, PITBOARD.but(roof=kit.SHINGLE), 719, axis="x", high=4)
    kit.note(c, "sorttable", 2, 1, 2, face="south")
    kit.note(c, "sorttable", W - 4, 1, 2, face="south")
    kit.note(c, "oreheap", W // 2, 1, 1)
    kit.note(c, "oreheap", 1, 1, zf + 2)
    kit.note(c, "wagon", W - 3, 1, zf + 5, face="west")
    kit.lamp(c, W // 2, 4, zf - 2, "hang")
    return c


def cart_shed(w):
    lot = _lot("carts")
    c, W, D, zf = open_shed(w, lot, Y, PITBOARD.but(roof=kit.SHINGLE), 723, axis="x", high=4)
    kit.note(c, "wagon", 2, 1, 3, face="south")
    kit.note(c, "stable", W - 3, 1, 3, face="south")
    kit.note(c, "haystack", W - 2, 1, 1)
    kit.lamp(c, W // 2, 4, zf - 2, "hang")
    return c


def winch_house(w):
    """The winding house beside the headframe: the drum's shed, open to the shaft."""
    lot = _lot("winch")
    c, W, D, zf = open_shed(w, lot, HEAD_Y, PITBOARD, 727, axis="z", high=4)
    kit.note(c, "winch", W // 2, 1, zf - 2, face="south")
    kit.lamp(c, W // 2, 4, zf - 1, "hang")
    return c


def yard(w, g):
    """The yard's trodden ground, the cutting's walls, the tip."""
    c = Canvas(w, 0, 0, 0)
    edge = ndimage.distance_transform_edt(g.mine_yard | ndimage.binary_dilation(g.h2 >= 0, iterations=2))
    apron = np.zeros_like(g.mine_yard)
    for (px1, pz1, px2, pz2, _) in PLOTS.values():
        apron[pz1 - 2 - P.Z0:pz2 + 3 - P.Z0, px1 - 2 - P.X0:px2 + 3 - P.X0] = True
    apron[RAIL_Z - 1 - P.Z0:RAIL_Z + 2 - P.Z0, 43 - P.X0:CUT[2] + 1 - P.X0] = True
    rough = land.fbm01(land.XI, land.ZI, 5, 2, 4463)
    ys, xs = np.nonzero(g.mine_yard)
    for zz, xx in zip(ys, xs):
        x, z = int(xx) + P.X0, int(zz) + P.Z0
        if not w.inside(x, Y, z) or w.name(x, Y, z) not in ("grass_block", "dirt", "coarse_dirt", "moss_block",
                                                           "podzol"):
            continue
        if apron[zz, xx]:
            w.set(x, Y, z, APRON.at(x, Y, z))
        elif edge[zz, xx] > 1.5 + 3.5 * rough[zz, xx]:
            w.set(x, Y, z, YARDMIX.at(x, Y, z))
        elif hash01(x, 3, z, 4461) < 0.45:
            w.set(x, Y, z, "coarse_dirt")
    x1, z1, x2, z2 = CUT
    for x in range(x1, x2 + 1):                                          # the cutting's sides: dry stone below
        for z in (z1 - 1, z2 + 1):
            for y in range(Y + 1, Y + 4):
                if not w.is_air(x, y, z):
                    mix_set(c, x, y, z, kit.ROUGH)
        for z in range(z1, z2 + 1):
            if w.name(x, Y, z) in ("grass_block", "dirt", "andesite", "tuff"):
                w.set(x, Y, z, YARDMIX.at(x, Y, z))
    for x in range(x1 + 3, x2 + 1, 4):                                   # props against the cutting's walls
        for z in (z1, z2):
            zz = z1 - 1 if z == z1 else z2 + 1
            if not w.is_air(x, Y + 4, zz):
                for y in range(Y + 1, Y + 5):
                    w.set(x, y, z, LOG + "[axis=y]")
    ys, xs = np.nonzero(g.spoil)                                         # the tip: waste rock
    for zz, xx in zip(ys, xs):
        x, z = int(xx) + P.X0, int(zz) + P.Z0
        t = w.top(x, z)
        if t < Y or not w.inside(x, t, z):
            continue
        for y in range(max(Y, t - 2), t + 1):
            if w.name(x, y, z) in ("grass_block", "dirt", "coarse_dirt", "moss_block", "podzol", "andesite", "tuff",
                                   "cobblestone", "gravel", "mossy_cobblestone"):
                w.set(x, y, z, SPOILMIX.at(x, y, z))
    px, pz, pr, ph = SPOIL
    kit.note(c, "tipcart", int(px), int(Y + ph + 1), int(pz), axis="x")
    for name, (x, z, facing) in STAGES.items():
        kit.note(c, "stage", x, Y + 1, z, name=name, facing=facing)
    kit.note(c, "signpost", 31, Y + 1, 99, text="mine|leap|lullvane")
    kit.note(c, "well", 30, Y + 1, 112)
    for (x, z) in ((24, 84), (33, 93), (29, 108), (40, 100), (36, 118), (52, 108), (52, 116)):
        kit.lamp(c, x, Y + 1, z, "post")


def row(w, g, log=print):
    rng = Rng(7301)
    n = 0
    for lot in g.mine_row:
        T.house(w, Spot(lot.y, 73), lot, ROWPAL, rng, tall=0.0, ground=4)
        c = Canvas(w, 0, 0, 0)
        fx = lot.x2 + 2 if lot.face == "east" else lot.x1 - 2
        kit.lamp(c, fx, lot.y + 1, lot.z1, "post")
        n += 1
    log("southridge: %d cottages in the miners' row" % n)


def build(w, g, log=print):
    yard(w, g)
    underground(w, g, log)
    headframe(w, g)
    shift_house(w)
    weigh_house(w)
    assay_office(w)
    sorting_shed(w)
    cart_shed(w)
    winch_house(w)
    row(w, g, log)
