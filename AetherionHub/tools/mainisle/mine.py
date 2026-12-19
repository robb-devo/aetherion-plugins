"""Southridge: the Shabby Mine in the hills south of Lullvane.

The mine road crosses the mine yard (level 80). East of it a cutting runs into the hill to the adit; a timbered
tunnel with a cart track leads to a gallery over the ore hall under the hilltop, where coal, iron and copper stand
in the walls. A shaft rises from the hall to the headframe on the hill, the district's landmark, and goes on down:
the cage hangs at the second level, the ladderway beside it reaches the third, and a timbered incline winds down
from the hall's south end to each level (see deep()). Level II: the shaft station, a haulage drift west to its face
with the cart track, a crosscut north to another face, the crib where the crew eats, a gallery that looks out over
the stope. Level III: the station, the great stope east (the richest rock of the mine, worked up in benches), the
flooded sump under the shaft, and a drift west that caved in. Around the yard: the Shift House (Shaft Foreman), the
Weigh House (Quarry Broker), the assay office (the Assayer), the sorting shed at the end of the track, the cart
shed, the spoil tip (the Slag Poet sits at its foot). North of the yard, down the road, the miners' row.

The hall's rock and the faces below are stone on purpose: on mmo-r stone and ore are mined and grow back
(AetherionMining), and a mine whose walls cannot be mined is mean. Timber, floor, the linings of the shafts, stations
and drifts and everything outside the mine are not minable. The crew (AetherionMining MineCrew: Treve, Senara,
Kitto, Jago, Bryn) works at the faces; their spots are crew notes, places.py writes them into the mining config patch.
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
L2, L3 = 58, 40                                 # the floor blocks of levels II and III (feet one up)
SUMP = 33                                       # the shaft's foot: black water from SUMP + 1 up to L3
LADDER = (95, 122)                              # the ladderway, its rungs on the timber partition at x 94
STATION = (85, 118, 99, 129)                    # the shaft station at levels II and III: x1, z1, x2, z2, five high
RING = (90, 120, 96, 124)                       # the fence round shaft and ladderway, each level (gap: LADDER's north)
ZONE = ((86, 60, 121), 37)                      # the mine's ball (centre, radius): every level and ore, no wall land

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
    skin &= Yg <= FLOOR + 15                                             # none up the shaft over the hall's dome
    # Robb 2026-12-19: "in der shabby mine etwas vermehren": shares up about 40 % (hall and faces below)
    for name, share, seed, (a, b, c2, d2), scale in (
            ("coal_ore", 0.16, 4431, (0.8, 0.0, 0.0, 0.5), 4.2),
            ("iron_ore", 0.14, 4433, (0.0, 0.9, -0.6, 0.0), 3.8),
            ("copper_ore", 0.115, 4435, (-0.7, 0.3, 0.4, 0.6), 3.6)):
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
    for (x, z) in ((80, 117), (85, 125), (93, 127), (98, 120), (90, 110), (84, 111)):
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
    for (x, z) in ((98, 113), (99, 114), (98, 114), (99, 115), (100, 115), (100, 114)):     # a puddle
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
    for (x, z, k) in ((84, 121, "oreheap"), (93, 116, "oreheap"), (99, 125, "oreheap"), (80, 121, "pickrack"),
                      (86, 116, "barrow")):
        if w.is_air(x, FLOOR + 1, z):
            kit.note(c, k, x, FLOOR + 1, z)
    for (x, z) in ((83, 119), (89, 113), (98, 118), (85, 127)):
        if w.is_air(x, FLOOR + 1, z):
            kit.lamp(c, x, FLOOR + 1, z, "post")
    w.marks["ore_hall"] = [hx + 1.5, FLOOR + 1, hz + 0.5]
    (zx, zy, zz), zr = ZONE
    w.marks["shabby_mine"] = dict(centre=[zx, zy, zz], radius=zr)


# ------------------------------------------------------------------------------------------------ the deep levels
# linings: the rock of the shafts and drifts below the hall, dressed where one sees it (none of it minable)
LINE2 = Mix([("andesite", 4), ("tuff", 2.6), ("cobblestone", 1.1), ("mossy_cobblestone", 0.25)], scale=2.2, seed=731)
LINE3 = Mix([("tuff", 3), ("cobbled_deepslate", 3.2), ("smooth_basalt", 0.9), ("andesite", 1.1)], scale=2.0, seed=733)
FLOOR2 = Mix([("cobblestone", 2.4), ("gravel", 2.2), ("andesite", 1.6), ("coarse_dirt", 1.3), ("tuff", 1)], scale=2.3,
             seed=735)
FLOOR3 = Mix([("gravel", 2.2), ("cobbled_deepslate", 2.4), ("tuff", 2), ("coarse_dirt", 1.0), ("packed_mud", 0.7)],
             scale=2.3, seed=737)
RUBBLE = Mix([("gravel", 3), ("cobblestone", 2), ("tuff", 2), ("cobbled_deepslate", 1.5), ("andesite", 1.5),
              ("coarse_dirt", 1.2)], scale=1.4, seed=739)
FACE_ORES = {                                   # where mining is meant below the hall: share of each ore in the face
    "west": (("coal_ore", 0.17), ("iron_ore", 0.15)),
    "north": (("iron_ore", 0.16), ("copper_ore", 0.16)),
    "stope": (("coal_ore", 0.13), ("iron_ore", 0.12), ("copper_ore", 0.10)),
}
# the crew at work (AetherionMining MineCrew): id -> (x, y, z, facing, how they work, a second spot: where a cart run
# ends, or where a shovel tips). Treve hews in the hall, Senara hauls level II's drift to the cage, Kitto practises on
# its north face, Jago drills the stope's far end on level III, Bryn shovels the broken ore into its cart.
CREW = {
    "treve": (99, FLOOR + 1, 113, "east", "heavy", None),
    "senara": (59, L2 + 1, 122, "east", "cart", (87, L2 + 1, 122)),
    "kitto": (71, L2 + 1, 104, "north", "clumsy", None),
    "jago": (110, L3 + 1, 134, "south", "drill", None),
    "bryn": (106, L3 + 1, 116, "north", "shovel", (104, L3 + 1, 117)),
}


def stope_cells(Xg, Yg, Zg):
    """The great stope east of the third level's station: a slab of air that follows the vein up and to the east,
    eight wide, from the level's floor to 24 over it, its ends drawing in at the top."""
    h = (Yg - L3 - 1).astype(float)
    n1 = (land.fbm01(Zg * 1.0, Yg * 1.3, 6, 2, 4471) - 0.5) * 2.2
    n2 = (land.fbm01(Zg * 1.0 + 40, Yg * 1.3, 6, 2, 4473) - 0.5) * 2.2
    x_lo = 103.2 + 0.24 * h + n1
    x_hi = 112.0 + 0.2 * h + n2
    draw = np.clip(h - 14, 0, None) * 0.75
    n3 = (land.fbm01(Xg * 1.0, Yg * 1.2, 5, 2, 4475) - 0.5) * 2.0
    z_lo = 110 + draw + n3
    z_hi = 134 - draw - n3
    return (Yg > L3) & (Yg <= L3 + 23) & (Xg >= x_lo) & (Xg <= x_hi) & (Zg >= z_lo) & (Zg <= z_hi)


def _flight(v, x1, x2, z0, dz, y0, n, stairs):
    """A flight of n steps down: the first step's block at (z0, y0), each next one a cell on (dz) and one down,
    five cells of air over each (Robb, 2026-12-17: a block more headroom, nobody bumps the head on the way down).
    Round walk2 (Robb 2026-12-19: "die Treppe geht nicht bis ganz nach oben"): the top step stands in the floor it
    leaves (y0 is the floor's own block), no longer a block below it.
    The steps go into `stairs` as (x1, x2, y, z, facing, step)."""
    up = "north" if dz > 0 else "south"                                  # the way one climbs it
    for i in range(n):
        z, y = z0 + dz * i, y0 - i
        v.box(x1, y + 1, z, x2, y + 5, z)
        stairs.append((x1, x2, y, z, up, i))


def deep_cavity():
    """The air below the hall: the shaft down to the sump, the ladderway, two stations, two inclines, the drifts, the
    crib, the gallery, the stope, the sump's chamber. Returns the volume and the faces (the rock that is stone and
    ore on purpose)."""
    v = Vol(48, SUMP - 3, 96, 122, FLOOR + 3, 148)
    sx1, sz1, sx2, sz2 = STATION
    stairs = []
    for L in (L2, L3):
        v.box(sx1, L + 1, sz1, sx2, L + 5, sz2)                           # the stations
    v.box(SHAFT[0] - 1, SUMP + 1, SHAFT[1] - 1, SHAFT[0] + 1, FLOOR, SHAFT[1] + 1)      # the shaft down to the sump
    lx, lz = LADDER
    v.box(lx, L3 + 1, lz, lx, FLOOR, lz)                                  # the ladderway
    # incline A: from the hall's south end down to level II (two flights, a landing between)
    v.box(87, FLOOR + 1, 126, 89, FLOOR + 5, 130)
    _flight(v, 87, 89, 130, 1, FLOOR, 10, stairs)                        # y 76..67, z 130..139 (the top step is at the floor)
    v.box(87, FLOOR - 9, 140, 93, FLOOR - 5, 142)                        # the landing (floor 66)
    _flight(v, 91, 93, 140, -1, FLOOR - 10, 8, stairs)                   # y 66..59, z 140..133
    v.box(91, L2 + 1, 130, 93, L2 + 5, 132)
    # incline B: from the station of level II down to level III
    _flight(v, 91, 93, sz1, -1, L2, 10, stairs)                          # y 58..49, z 118..109
    v.box(87, L2 - 9, 106, 93, L2 - 5, 108)                              # the landing (floor 48)
    _flight(v, 87, 89, 108, 1, L2 - 10, 8, stairs)                       # y 48..41, z 108..115
    v.box(87, L3 + 1, 116, 89, L3 + 5, 117)
    # level II: the haulage drift west, the crosscut north, the crib, the gallery east
    v.box(57, L2 + 1, 120, sx1 - 1, L2 + 4, 124)
    v.box(69, L2 + 1, 104, 73, L2 + 4, 119)
    v.box(74, L2 + 1, 126, 81, L2 + 4, 131)
    v.box(76, L2 + 1, 125, 78, L2 + 3, 125)
    v.box(sx2 + 1, L2 + 1, 121, 109, L2 + 4, 123)
    # level III: the drift east to the stope, the drift west (caved in), the sump's chamber south
    v.box(sx2 + 1, L3 + 1, 120, 104, L3 + 4, 124)
    v.box(66, L3 + 1, 120, sx1 - 1, L3 + 4, 124)
    v.box(90, L3 + 1, sz2 + 1, 94, L3 + 4, sz2 + 1)
    v.box(87, L3 + 1, sz2 + 2, 96, L3 + 4, sz2 + 8)
    Yg, Zg, Xg = v.grids()
    stope = stope_cells(Xg, Yg, Zg)
    v.a |= stope
    # the hewn look: the drifts' walls bulge out a little here and there (never at the floor)
    wob = land.fbm01(Xg * 0.9 + Yg * 0.5, Zg * 0.9 - Yg * 0.3, 3.2, 2, 4477)
    grown = ndimage.binary_dilation(v.a, structure=np.array([[[0, 0, 0], [0, 1, 0], [0, 0, 0]],
                                                             [[0, 1, 0], [1, 1, 1], [0, 1, 0]],
                                                             [[0, 0, 0], [0, 1, 0], [0, 0, 0]]], bool))
    lvl = ((Yg >= L2 + 2) & (Yg <= L2 + 3)) | ((Yg >= L3 + 2) & (Yg <= L3 + 3))
    keep_out = (np.abs(Xg - SHAFT[0]) <= 4) & (np.abs(Zg - SHAFT[1]) <= 4)         # the shaft's timber stays square
    v.a |= grown & lvl & (wob > 0.66) & ~keep_out & (Yg < FLOOR - 4)
    # where mining is meant: the faces at the ends of the drifts and the stope's walls and back
    faces = {"west": (Xg <= 57) & (Yg > L2 - 3) & (Yg < L2 + 8) & (np.abs(Zg - 122) <= 5),
             "north": (Zg <= 104) & (Yg > L2 - 3) & (Yg < L2 + 8) & (np.abs(Xg - 71) <= 5),
             "stope": ndimage.binary_dilation(stope, iterations=3) & (Xg >= 102)}
    v.stairs = stairs
    v.stope = stope
    return v, faces


def deep(w, g, log=print):
    """Levels II and III under the ore hall (see the module's words): the rock, the timber, the water, the track,
    the lamps, the props and the crew's spots."""
    v, faces = deep_cavity()
    Yg, Zg, Xg = v.grids()
    cav = v.a
    top = g.H[np.clip(Zg - P.Z0, 0, P.SZ - 1), np.clip(Xg - P.X0, 0, P.SX - 1)]
    low = cav & (Yg < FLOOR - 1)
    assert int((top - Yg)[low].min()) >= 6, "a level comes too close to the hill's surface"
    sx, sz = SHAFT
    sx1, sz1, sx2, sz2 = STATION
    # the rock round the air: lining two deep, below the hall's own skin
    skin = ndimage.binary_dilation(cav, structure=np.ones((3, 3, 3), bool), iterations=2) & ~cav
    skin &= (Yg <= FLOOR - 2) & (Yg <= top - 3)
    ids = np.zeros(cav.shape, np.uint16)
    rough = land.fbm01(Xg * 1.0 + Zg * 0.3, Yg * 1.0 + Zg * 0.7, 2.6, 2, 4479)
    for (mix, sel) in ((LINE2, Yg >= L2 - 6), (LINE3, Yg < L2 - 6)):
        ys, zs, xs = np.nonzero(skin & sel)
        for yy, zz, xx in zip(ys, zs, xs):
            ids[yy, zz, xx] = w.id(mix.at(int(v.x1 + xx), int(v.y1 + yy), int(v.z1 + zz)))
    ores = {}
    dark = Yg < L3 + 10                                                  # the stope's foot: deepslate and its ores
    for name, sel in faces.items():
        sel = sel & skin
        if not sel.any():
            continue
        ids[sel] = np.where(dark, w.id("deepslate"), w.id("stone")).astype(np.uint16)[sel]
        taken = np.zeros_like(sel)
        for i, (ore, share) in enumerate(FACE_ORES[name]):
            f = land.fbm01(Xg + 0.7 * Yg + 0.15 * Zg, Zg - 0.5 * Yg + 0.2 * Xg, 3.4, 2, 4481 + 7 * i)
            thr = np.quantile(f[sel], 1 - share)
            hit = sel & (f > thr) & ~taken
            ids[hit] = np.where(dark, w.id("deepslate_" + ore), w.id(ore)).astype(np.uint16)[hit]
            taken |= hit
            ores[name + " " + ore.split("_")[0]] = int(hit.sum())
    _put(w, skin, v, ids)
    # the floors under the air
    under = np.zeros_like(cav)
    under[:-1] = cav[1:]
    floor = under & ~cav & (Yg <= FLOOR - 2)
    fl = np.zeros(cav.shape, np.uint16)
    ys, zs, xs = np.nonzero(floor)
    for yy, zz, xx in zip(ys, zs, xs):
        x, y, z = int(v.x1 + xx), int(v.y1 + yy), int(v.z1 + zz)
        mix = FLOOR2 if y >= L2 - 6 else FLOOR3
        if faces["stope"][yy, zz, xx] and y > L3:
            continue                                                     # the stope's benches stay rock
        st = mix.at(x, y, z)
        if st == "gravel" and (yy == 0 or cav[yy - 1, zz, xx]):
            st = "cobblestone"
        fl[yy, zz, xx] = w.id(st)
    _put(w, floor & (fl > 0), v, fl)
    _put(w, cav, v, "air")
    log("mine, below the hall: %d cells of air, the faces' ore %s" % (int(cav.sum()), ores))
    c = Canvas(w, 0, 0, 0)

    # ---- the inclines' steps
    for (xa, xb, y, z, up, i) in v.stairs:
        for x in range(xa, xb + 1):
            w.set(x, y, z, stair("spruce" if hash01(x, y, z, 4483) < 0.8 else "dark_oak", up))
            if w.is_air(x, y - 1, z):
                w.set(x, y - 1, z, "cobblestone")
    for (x1, x2, z1, z2, yf) in ((87, 93, 140, 142, FLOOR - 10), (87, 93, 106, 108, L2 - 10)):
        for x in range(x1, x2 + 1):
            for z in range(z1, z2 + 1):
                w.set(x, yf, z, DECKMIX.at(x, yf, z))
    _incline_timber(w, c, v)
    for x in (86, 90):                                                   # the incline's mouth in the hall
        for y in range(FLOOR + 1, FLOOR + 5):
            w.set(x, y, 130, LOG + "[axis=y]")
    for x in range(86, 91):
        w.set(x, FLOOR + 5, 130, LOG + "[axis=x]")
    kit.note(c, "levelboard", 88, FLOOR + 2, 130, face="north", text="2", way=True)   # II going down, I coming up
    kit.lamp(c, 86, FLOOR + 2, 129, "wall", back="south")
    kit.lamp(c, 90, FLOOR + 2, 129, "wall", back="south")

    # ---- the shaft: the cage's road, the timber partition with the ladder on it, the sump at its foot
    for y in range(SUMP + 1, L3 + 1):
        for x in range(sx - 1, sx + 2):
            for z in range(sz - 1, sz + 2):
                w.set(x, y, z, "water")
    for x in range(sx - 1, sx + 2):
        for z in range(sz - 1, sz + 2):
            w.set(x, SUMP, z, "mud" if hash01(x, 1, z, 4485) < 0.7 else "clay")
    lx, lz = LADDER
    for y in range(SUMP + 1, FLOOR + 2):
        for z in (lz - 1, lz, lz + 1):
            post_cell = z != lz and (y - SUMP) % 6 != 3
            w.set(lx - 1, y, z, LOG + "[axis=y]" if post_cell else DECKMIX.at(lx - 1, y, z))
    for y in range(L3 + 1, FLOOR + 1):
        w.set(lx, y, lz, "ladder[facing=east,waterlogged=false]")
    for y in range(L3 - 1, FLOOR - 1):                                   # the ladderway's walls between the levels
        if L2 < y <= L2 + 5 or L3 < y <= L3 + 5:
            continue
        for z in (lz - 1, lz + 1):
            w.set(lx, y, z, LOG + "[axis=y]" if (y - SUMP) % 6 == 0 else DECKMIX.at(lx, y, z))
        if y > L3 + 5:
            w.set(lx + 1, y, lz, DECKMIX.at(lx + 1, y, lz))
    for y in range(L3 + 6, FLOOR - 1, 4):                                # the shaft's sets: a frame of timber
        for x in range(sx - 2, sx + 2):
            for z in (sz - 2, sz + 2):
                if not w.is_air(x, y, z):
                    w.set(x, y, z, LOG + "[axis=x]")
        for z in range(sz - 2, sz + 3):
            if not w.is_air(sx - 2, y, z):
                w.set(sx - 2, y, z, LOG + "[axis=z]")
    for y in range(L2 + 4, HEAD_Y + 13):
        w.set(sx, y, sz, "chain[axis=y,waterlogged=false]")
    kit.note(c, "cage", sx, L2 + 1, sz)
    # the rings at the hall, level II and level III
    x1, z1, x2, z2 = RING
    for yf in (FLOOR, L2, L3):
        for x in range(x1, x2 + 1):
            for z in range(z1, z2 + 1):
                if x not in (x1, x2) and z not in (z1, z2):
                    continue
                if (x, z) == (lx, z1):
                    continue                                             # the way onto the ladder
                if w.is_air(x, yf + 1, z) and not w.is_air(x, yf, z):
                    if yf == L2 and x == x1 and z1 < z < z2:
                        w.set(x, yf + 1, z, "spruce_fence_gate[facing=east,in_wall=false,open=false,powered=false]")
                    else:
                        w.set(x, yf + 1, z, "spruce_fence")
        for x in range(x1 + 1, x2):                                     # the plat round it: planks
            for z in range(z1 - 1, z2 + 2):
                if w.is_air(x, yf + 1, z) and not w.is_air(x, yf, z) and w.name(x, yf, z) != "ladder" \
                        and not w.name(x, yf, z).endswith("_log"):
                    w.set(x, yf, z, DECKMIX.at(x, yf, z))
        for x in range(x1, x2 + 1):                                     # the collar: timber in the floor
            for z in range(z1, z2 + 1):
                if (x in (x1, x2) or z in (z1, z2)) and not w.is_air(x, yf, z):
                    w.set(x, yf, z, LOG + ("[axis=x]" if z in (z1, z2) else "[axis=z]"))

    # ---- the stations
    for L, lvl in ((L2, "2"), (L3, "3")):
        _station(w, c, L, lvl)

    # ---- level II
    _drift_sets(w, c, "x", 58, sx1 - 1, 120, 124, L2)                     # the haulage drift
    _drift_sets(w, c, "z", 105, 118, 69, 73, L2)                          # the crosscut
    for x in range(58, RING[0] - 1):                                     # the track: face to cage
        if w.is_air(x, L2 + 1, 122) and not w.is_air(x, L2, 122):
            w.set(x, L2 + 1, 122, "rail[shape=east_west,waterlogged=false]")
    kit.note(c, "railbuffer", 57, L2 + 1, 122, face="east")
    kit.note(c, "railbuffer", RING[0] - 1, L2 + 1, 122, face="west")
    kit.note(c, "oreheap", 58, L2 + 1, 120)
    kit.note(c, "pickrack", 60, L2 + 2, 124, face="north")
    kit.note(c, "oreheap", 70, L2 + 1, 106)
    kit.note(c, "barrow", 73, L2 + 1, 109, face="south")
    kit.note(c, "timberstack", 66, L2 + 1, 124, face="north")
    # no cart stands on this track: Senara's (MineCrew, a moving display) runs it from the face to the cage
    _crib(w, c)
    _gallery(w, c)

    # ---- level III
    _drift_sets(w, c, "x", sx2 + 2, 104, 120, 124, L3)
    _collapse(w, c)
    _drift_sets(w, c, "x", 79, sx1 - 1, 120, 124, L3)
    for x in range(RING[2] + 2, 110):                                    # the track: stope to station
        if w.is_air(x, L3 + 1, 122) and not w.is_air(x, L3, 122):
            w.set(x, L3 + 1, 122, "rail[shape=east_west,waterlogged=false]")
    kit.note(c, "railbuffer", RING[2] + 1, L3 + 1, 122, face="east")
    kit.note(c, "minecart", RING[2] + 3, L3 + 1, 122, axis="x", load="ore")
    _stope(w, c, v)
    _sump(w, c)

    # ---- the crew's spots
    for name, (x, y, z, facing, how, run) in CREW.items():
        extra = dict(name=name, facing=facing, style=how)
        if run:
            extra["run"] = list(run)
        kit.note(c, "crew", x, y, z, **extra)
    w.marks["mine_level2"] = [sx1 + 2.5, L2 + 1, sz2 - 1.5]
    w.marks["mine_level3"] = [sx1 + 2.5, L3 + 1, sz2 - 1.5]


def _incline_timber(w, c, v):
    """Sets over the inclines every third step: posts in the walls, a cap across (four blocks over the step: a head
    clears it from the step above), a lamp under every other cap."""
    for (xa, xb, y, z, up, i) in v.stairs:
        if i % 3 != 1:
            continue
        for yy in range(y + 1, y + 5):
            for x in (xa - 1, xb + 1):
                w.set(x, yy, z, LOG + "[axis=y]")
        for x in range(xa - 1, xb + 2):
            w.set(x, y + 5, z, LOG + "[axis=x]")
        if i % 6 == 4:
            kit.lamp(c, (xa + xb) // 2, y + 4, z, "hang")
    for (x1, x2, z1, z2, yf) in ((87, 93, 140, 142, FLOOR - 10), (87, 93, 106, 108, L2 - 10)):
        kit.lamp(c, (x1 + x2) // 2, yf + 1, z2 if z1 > 120 else z1, "post")


def _drift_sets(w, c, axis, a1, a2, b1, b2, L):
    """Timber sets along a drift five wide (b1..b2 across, a1..a2 along): posts at both sides, a cap over them,
    braces under its ends, boards between; a lamp under every other set. No set where a side opens (a crossing)."""
    def at(a, b):
        return (a, b) if axis == "x" else (b, a)

    out1, out2 = at(0, -1), at(0, 1)                                     # the step out through each side
    mid = (b1 + b2) // 2
    k = 0
    for a in range(a1, a2 + 1, 3):
        (xa, za), (xb, zb) = at(a, b1), at(a, b2)
        if w.is_air(xa + out1[0], L + 1, za + out1[1]) or w.is_air(xb + out2[0], L + 1, zb + out2[1]) \
                or any(w.is_air(at(a, b)[0], L, at(a, b)[1]) for b in range(b1, b2 + 1)):
            continue
        for (x, z) in ((xa, za), (xb, zb)):
            for y in range(L + 1, L + 4):
                w.set(x, y, z, LOG + "[axis=y]")
        for b in range(b1, b2 + 1):
            x, z = at(a, b)
            w.set(x, L + 4, z, LOG + ("[axis=z]" if axis == "x" else "[axis=x]"))
        for b, f in ((b1 + 1, "north" if axis == "x" else "west"), (b2 - 1, "south" if axis == "x" else "east")):
            x, z = at(a, b)
            if w.is_air(x, L + 3, z):
                w.set(x, L + 3, z, stair("spruce", f, top=True))
        k += 1
        x, z = at(a, mid)
        if k % 2 == 0 and w.is_air(x, L + 3, z) and w.is_air(x, L + 1, z):
            kit.lamp(c, x, L + 3, z, "hang")
    for a in range(a1, a2 + 1):                                          # boards between the sets
        if (a - a1) % 3 == 0:
            continue
        for b in range(b1 + 1, b2):
            x, z = at(a, b)
            if w.is_air(x, L + 4, z) and not w.is_air(x, L + 5, z) and hash01(x, L, z, 4487) < 0.7:
                w.set(x, L + 4, z, slab("spruce", top=True))


def _station(w, c, L, lvl):
    """The shaft station: beams across under its roof on posts along the walls, the plat round the shaft, the
    level's board, the bell to the winding house, lamps."""
    sx1, sz1, sx2, sz2 = STATION
    beams = (sx1 + 1, sx1 + 5, sx2 - 4, sx2 - 1)
    for x in beams:
        for z in range(sz1, sz2 + 1):
            if w.is_air(x, L + 5, z):
                w.set(x, L + 5, z, LOG + "[axis=z]")
        for z in (sz1, sz2):
            for y in range(L + 1, L + 5):
                if w.is_air(x, y, z):
                    w.set(x, y, z, LOG + "[axis=y]")
    for (x, z) in ((sx1 + 1, sz1 + 3), (sx1 + 1, sz2 - 2), (sx2 - 1, sz1 + 2), (sx2 - 1, sz2 - 3)):
        if w.is_air(x, L + 4, z) and not w.is_air(x, L + 5, z):
            kit.lamp(c, x, L + 4, z, "hang")
    if lvl == "2":                                                       # under a beam, facing who arrives
        kit.note(c, "levelboard", sx2 - 4, L + 4, sz2 - 2, face="south", text=lvl)
    else:
        kit.note(c, "levelboard", sx1 + 1, L + 4, sz1 + 2, face="north", text=lvl)
    kit.note(c, "bell", sx1 + 5, L + 4, RING[1] - 1)
    kit.note(c, "timberstack", sx2 - 1, L + 1, sz2 - 1, face="west")
    if lvl == "2":
        kit.note(c, "orebin", sx1 + 1, L + 1, sz2 - 1, face="north")
        kit.note(c, "barrow", sx1 + 4, L + 1, sz2 - 1, face="east")
        kit.note(c, "levelboard", 92, L + 2, sz1 - 1, face="south", text="3", way=True)  # III down, II up
    else:
        kit.note(c, "pickrack", sx2 - 2, L + 2, sz2, face="north")
        kit.note(c, "bucket", sx1 + 1, L + 1, sz2)


def _crib(w, c):
    """The crib: where the crew eats its bread at the change of the shift. A table, two benches, a cask of water,
    the coats on their pegs, a lamp over the table."""
    x1, z1, x2, z2 = 74, 126, 81, 131
    L = L2
    for (x, z) in ((x1, z1), (x2, z1), (x1, z2), (x2, z2)):
        for y in range(L + 1, L + 4):
            w.set(x, y, z, LOG + "[axis=y]")
    for x in range(x1, x2 + 1):
        for z in (z1, z2):
            w.set(x, L + 4, z, LOG + "[axis=x]")
    for z in range(z1 + 1, z2):
        w.set((x1 + x2) // 2, L + 4, z, LOG + "[axis=z]")
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            if w.is_air(x, L + 1, z):
                w.set(x, L, z, DECKMIX.at(x, L, z))
    kit.note(c, "cribtable", 78, L + 1, 128, face="south")             # two cells long: 77 and 78
    # one bench along each side of the table (a bench is two cells long: two on a side lay one over the other)
    kit.note(c, "bench", 78, L + 1, 127, face="south", dx=-0.5)
    kit.note(c, "bench", 78, L + 1, 129, face="north", dx=-0.5)
    kit.note(c, "cask", 75, L + 1, 130)
    kit.note(c, "coats", 81, L + 2, 128, face="west")
    kit.lamp(c, (x1 + x2) // 2, L + 3, 128, "hang")


def _gallery(w, c):
    """The east gallery of level II and its balcony out over the stope."""
    L = L2
    for x in range(STATION[2] + 2, 108, 3):
        for z in (120, 124):
            for y in range(L + 1, L + 4):
                w.set(x, y, z, LOG + "[axis=y]")
        for z in range(120, 125):
            w.set(x, L + 4, z, LOG + "[axis=z]")
    for x in range(106, 111):                                            # the balcony
        for z in range(120, 125):
            if w.is_air(x, L, z):
                w.set(x, L, z, DECKMIX.at(x, L, z))
    for x in range(106, 111):
        for z in range(120, 125):
            if not w.name(x, L, z).endswith("_planks"):
                continue
            edge = any(w.is_air(x + a, L, z + b) and w.is_air(x + a, L + 1, z + b)
                       for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            if edge and w.is_air(x, L + 1, z):
                w.set(x, L + 1, z, "spruce_fence")
    for x in (107, 110):                                                 # stulls under it
        for z in range(120, 125):
            if w.is_air(x, L - 1, z):
                w.set(x, L - 1, z, LOG + "[axis=z]")
    kit.lamp(c, 104, L + 3, 122, "hang")


def _stope(w, c, v):
    """The great stope: stulls across it at three heights with lamps under them, a staging on cribbed posts with
    its ladder, the muck on the floor, the drill at the south face, the cart at the track's end."""
    st = v.stope
    for k, y in enumerate((L3 + 7, L3 + 13, L3 + 19)):
        for j, z in enumerate(range(112 + 2 * k, 134 - 2 * k, 5)):
            row = np.nonzero(st[y - v.y1, z - v.z1, :])[0]
            if not len(row):
                continue
            xa, xb = int(row.min()) + v.x1, int(row.max()) + v.x1
            if xb - xa < 3:
                continue
            for x in range(xa - 1, xb + 2):
                w.set(x, y, z, LOG + "[axis=x]")
            if (j + k) % 2 == 0 and w.is_air((xa + xb) // 2, y - 1, z):
                kit.lamp(c, (xa + xb) // 2, y - 1, z, "hang")
    # the staging: planks on four posts over the east half, a ladder up its middle post
    ys = L3 + 7
    for x in range(109, 112):
        for z in range(126, 129):
            if w.is_air(x, ys, z):
                w.set(x, ys, z, DECKMIX.at(x, ys, z))
            if (x, z) in ((109, 126), (111, 126), (109, 128), (111, 128), (110, 126)):
                for y in range(L3 + 1, ys):
                    w.set(x, y, z, LOG + "[axis=y]")
            elif x in (109, 111) or z == 128:
                if w.is_air(x, ys + 1, z):
                    w.set(x, ys + 1, z, "spruce_fence")
    for y in range(L3 + 1, ys + 2):
        w.set(110, y, 125, "ladder[facing=north,waterlogged=false]")
    w.set(110, ys, 126, "spruce_planks")
    kit.note(c, "oreheap", 110, ys + 1, 127)
    kit.lamp(c, 109, ys + 2, 128, "post") if w.name(109, ys + 1, 128) == "spruce_fence" else None
    for (x, z, k) in ((104, 127, "coalheap"), (108, 113, "oreheap")):
        kit.note(c, k, x, L3 + 1, z)
    jx, jy, jz = CREW["jago"][:3]
    for dx in (-1, 1, -2, 2):                                            # the drill stands beside its man
        if w.is_air(jx + dx, jy, jz) and w.is_air(jx + dx, jy + 1, jz) and not w.is_air(jx + dx, jy - 1, jz):
            kit.note(c, "rockdrill", jx + dx, jy, jz, face="south")
            break
    bx, by, bz = CREW["bryn"][:3]
    cx_, cy_, cz_ = CREW["bryn"][5]
    kit.note(c, "minecart", cx_, cy_, cz_, axis="z", load="ore")
    kit.note(c, "oreheap", bx, by, bz - 2)
    for (x, z) in ((104, 117), (104, 130)):
        if w.is_air(x, L3 + 1, z):
            kit.lamp(c, x, L3 + 1, z, "post")


def _collapse(w, c):
    """The drift west of level III caved in: the roof came down out of a hollow over it, the rubble lies in a slope
    that climbs westward to that hollow, broken sets lie across it, a barricade with its board stands in front, a
    helmet nobody came back for."""
    L = L3
    rng = range(64, 79)
    # the hollow the roof fell out of: one to three blocks over the drift's roof, ragged
    for x in range(65, 76):
        for z in range(119, 126):
            up = (75 - x) * 0.32 + (land.fbm01(np.array([x * 1.0]), np.array([z * 1.0]), 3.0, 2, 4487)[0] - 0.5) * 2.4
            up -= 0.45 * abs(z - 122)
            for y in range(L + 5, L + 5 + int(max(0, min(3, round(up))))):
                if not w.is_air(x, y, z) and all(not w.is_air(x + dx, y + 1, z + dz) for dx in (-1, 0, 1)
                                                for dz in (-1, 0, 1)):
                    w.set(x, y, z, "air")
    # the slope: whole blocks, and a stair or a slab where a column stops halfway
    for x in rng:
        for z in range(119, 126):
            if not w.is_air(x, L + 1, z) and z in (119, 125):
                continue
            h = (78 - x) * 0.62 + (land.fbm01(np.array([x * 1.0]), np.array([z * 1.0]), 2.5, 2, 4489)[0] - 0.5) * 2.2
            h -= 0.3 * abs(z - 122)
            h = max(0.0, min(7.0, h))
            full, part = int(h), h - int(h)
            y = L + 1
            for k in range(full):
                if not w.is_air(x, y, z):
                    break
                st = RUBBLE.at(x, y, z)
                if st == "gravel" and w.is_air(x, y - 1, z):
                    st = "cobblestone"
                w.set(x, y, z, st)
                y += 1
            if w.is_air(x, y, z) and w.is_air(x, y + 1, z) and part > 0.3 and y <= L + 4:
                mat = ("cobbled_deepslate", "tuff", "cobblestone")[int(hash01(x, y, z, 4497) * 3)]
                if part > 0.62:
                    w.set(x, y, z, stair(mat, "west"))
                else:
                    w.set(x, y, z, slab(mat))
    # the broken set: its cap fallen across the slope, a post snapped short, the other cap hanging from the wall
    for z in range(120, 125):
        yy = L + 1
        while not w.is_air(74, yy, z) and yy < L + 6:
            yy += 1
        if yy < L + 4 and w.is_air(74, yy + 1, z):
            w.set(74, yy, z, LOG + "[axis=z]")
    w.set(76, L + 1, 124, LOG + "[axis=y]")
    w.set(76, L + 2, 124, stair("spruce", "east", top=False))
    w.set(77, L + 4, 120, LOG + "[axis=z]")
    kit.note(c, "barricade", 80, L + 1, 122, face="east")
    kit.note(c, "dangerboard", 81, L + 1, 123, face="east")
    kit.note(c, "helmet", 78, L + 1, 123)
    kit.lamp(c, 82, L + 3, 120, "wall", back="north") if not w.is_air(82, L + 3, 119) else None


def _sump(w, c):
    """The sump south of the third level's station: the water the mine makes, held in a basin of its own with a
    kerb of timber round it, and the pump that keeps it down."""
    L = L3
    x1, z1, x2, z2 = 88, 132, 95, 136
    for x in range(x1 - 1, x2 + 2):                                      # black water: six deep over mud
        for z in range(z1 - 1, z2 + 2):
            rim = x in (x1 - 1, x2 + 1) or z in (z1 - 1, z2 + 1)
            for y in range(L - 6, L + (0 if rim else 1)):
                if rim:
                    w.set(x, y, z, "cobbled_deepslate" if hash01(x, y, z, 4495) < 0.7 else "tuff")
                elif y == L - 6:
                    w.set(x, y, z, "mud" if hash01(x, 2, z, 4493) < 0.75 else "clay")
                else:
                    w.set(x, y, z, "water")
    for x in range(x1 - 1, x2 + 2):                                      # the kerb
        for z in range(z1 - 1, z2 + 2):
            if (x in (x1 - 1, x2 + 1) or z in (z1 - 1, z2 + 1)) and not w.is_air(x, L, z):
                w.set(x, L, z, LOG + ("[axis=x]" if z in (z1 - 1, z2 + 1) else "[axis=z]"))
    for x in (x1 + 1, x2 - 1):                                           # beams over it
        for z in range(z1 - 1, z2 + 2):
            if w.is_air(x, L + 4, z):
                w.set(x, L + 4, z, LOG + "[axis=z]")
    kit.note(c, "pump", 91, L + 1, z1 - 1, face="south")
    kit.note(c, "bucket", 94, L + 1, z1 - 1)
    kit.lamp(c, x1 + 1, L + 3, z1 + 2, "hang")
    kit.lamp(c, x2 - 1, L + 3, z2 - 1, "hang")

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
    c.set(W // 2, 1, 3, "dark_oak_door[facing=north,half=lower,hinge=left,open=false,powered=false]")
    c.set(W // 2, 2, 3, "dark_oak_door[facing=north,half=upper,hinge=left,open=false,powered=false]")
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
    deep(w, g, log)
    headframe(w, g)
    shift_house(w)
    weigh_house(w)
    assay_office(w)
    sorting_shed(w)
    cart_shed(w)
    winch_house(w)
    row(w, g, log)
