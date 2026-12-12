"""The Farming Isle (Brightwater Steps): a floating terraced valley, generated from code.

  python isle.py <out dir> [--export]     writes <out dir>/dump (blocks + palette + marks) and <out dir>/isle.json

The valley is a horseshoe that opens north, towards the pad from Clucksworth. You land at its mouth on the lowest
ground; the fields climb south in four big steps (terraces), each of two benches, and wrap round the flanks. One
stream comes out of the rock at the top, runs down the middle, falls over every step and leaves the isle beside
the landing. Design and decisions: docs/farming/DESIGN.md.

This file makes the ground: outline and underside, benches and their dry-stone walls, the stream, the Steps Road
with its flights, the field bands with their ditches and crops, trees and meadows. The houses are town.py, gates,
cellar and small things works.py; both draw from farmkit.py. check.py walks the result.

Coordinates are the main world's. North is -z. "u" is the terrace coordinate: blocks up the valley, plus a share
for the distance from the axis, so a line of equal u is a horseshoe.
"""
import json
import math
import os
import sys

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
TOOLKIT = os.environ.get("ISLE_TOOLKIT") or os.path.normpath(
    os.path.join(HERE, "..", "..", "..", "AetherionTutorial", "tools", "isle"))
MINING = os.path.normpath(os.path.join(HERE, "..", "..", "..", "AetherionMining", "tools", "isle"))
for p in (MINING, TOOLKIT, HERE):          # this folder first: the Mining Isle has a town.py and a works.py too
    if p in sys.path:
        sys.path.remove(p)
    sys.path.insert(0, p)

import noise  # noqa: E402
from world import World  # noqa: E402

# ---------------------------------------------------------------------------------------------- frame
# The swap box: chunk-aligned, covers the old Eldervale footprint (x -481..-107, z 420..782) and ends west of
# the Mining Isle's chunks (those begin at x -112).
X0, Z0, SX, SZ = -496, 416, 384, 368
Y0, SY = 56, 144                              # y 56 .. 199
MIN_Y = 66                                    # no rock below this: the swap can cut the chunks at y 64
CXI, CZI, RA, RB = -300.0, 620.0, 142.0, 152.0   # the isle's outline: centre and half axes
AX = -300                                     # the valley's axis
ZN = 470.0                                    # u = 0 on the axis
LANDING = (-303, 485)                         # where the pad drops the player (unchanged), standing on y 107
FLANK, FLANK_W, FLANK_P = 117.0, 140.0, 2.2   # how much u the flanks add: FLANK at FLANK_W blocks off the axis
SEED = 2611

# The benches, bottom to top: where each begins (u) and its ground block. A terrace is two benches.
BENCH_U = (62, 90, 118, 146, 174, 202, 230)
BENCH_Y = (106, 113, 115, 122, 124, 131, 133, 140)
BENCH_T = (0, 1, 1, 2, 2, 3, 3, 4)
CROWN_U = 272                                 # beyond: the Crown, natural ground rising to the rim
G0, G4 = BENCH_Y[0], BENCH_Y[-1]

# Terraces: the one table of levels and crops (places.py writes it to the plugin's config as farm-terraces).
TERRACES = (
    dict(n=0, id="landing", name="The Landing", level=0, crops=("wheat",)),
    dict(n=1, id="goldacre", name="Goldacre", level=5, crops=("wheat", "wheat", "carrot")),
    dict(n=2, id="rootsteps", name="Rootsteps", level=12, crops=("potato", "beetroot")),
    dict(n=3, id="canewater", name="Canewater", level=20, crops=("pumpkin", "melon")),
    dict(n=4, id="springhead", name="Springhead", level=30, crops=("wheat", "carrot", "potato", "beetroot")),
)
FIELD_HALF = 92                               # fields lie within this many blocks of the axis; beyond: meadow, wood
SECTOR, SECTOR_WAY = 26, 2                    # a field is 24 long, then a field way of 2
BAND = 11                                     # across a band: 4 rows, ditch, 4 rows, a way of 2
CROP = {"wheat": "wheat[age=7]", "carrot": "carrots[age=7]", "potato": "potatoes[age=7]",
        "beetroot": "beetroots[age=3]", "wart": "nether_wart[age=3]"}

# Building plots: name -> (centre x, centre z, width along the front, depth, the way the front looks, bench).
# The ground under each is forced to its bench, two blocks beyond the walls.
SITES = {
    "harvest_hall": (-292, 502, 15, 11, "west", 0),
    "cottage_low": (-314, 545, 9, 7, "east", 1),
    "market_barn": (-286, 574, 17, 11, "west", 2),
    "cottage_well": (-275, 600, 9, 7, "west", 3),
    "oven_house": (-286, 631, 13, 9, "west", 4),
    "hive_lodge": (-248, 626, 9, 7, "west", 4),
    "hay_barn": (-272, 656, 13, 9, "west", 5),
    "tinker_shed": (-336, 657, 7, 5, "east", 5),
    "old_granary": (-287, 685, 15, 11, "west", 6),
    "mill": (-284, 718, 11, 11, "west", 7),
    "glasshouse_site": (-341, 716, 15, 11, "east", 7),
}
SPRING = (-310, 731)                          # the spring pond
POOL = (-258, 491)                            # the Landing Pool, before the stream leaves the isle
BEE_MEADOW = (-224, 612, 15)                  # x, z, radius: flowers and skeps, no fields

XI = (X0 + np.arange(SX))[None, :] + np.zeros((SZ, 1), dtype=np.int64)
ZI = (Z0 + np.arange(SZ))[:, None] + np.zeros((1, SX), dtype=np.int64)

# what a cell of the ground is used for
FREE, ROAD, WAY, SITE, STREAM, BANK, FIELD, DITCH, WALL = range(9)


def road_x(z):
    """The Steps Road's middle at this z: nearly straight, from the landing up the valley."""
    return int(round(LANDING[0] + 3.0 * (1.0 - math.cos((z - LANDING[1]) / 40.0))))


ROAD_Z = (LANDING[1] - 5, 716)                # the road's first and last row


def stream_x(z):
    """The stream's middle between the top step (z 700) and the bottom step (z 532): it swings across the road."""
    return AX - 22.0 * math.sin((z - 548.0) * math.pi / 56.0)


def stream_points():
    """The stream from the spring pond to beyond the isle's edge, a point every half block."""
    pts = []
    x_top = stream_x(700.0)
    for i in range(53):
        t = i / 52.0
        pts.append((SPRING[0] + (x_top - SPRING[0]) * t * t, SPRING[1] - 5 - (SPRING[1] - 5 - 700.0) * t))
    z = 700.0
    while z > 532.0:
        z -= 0.5
        pts.append((stream_x(z), z))
    p0, p1, p2 = (stream_x(532.0), 532.0), (-268.0, 512.0), (POOL[0] + 1.0, POOL[1] - 3.0)
    for i in range(1, 121):
        t = i / 120.0
        pts.append(((1 - t) ** 2 * p0[0] + 2 * t * (1 - t) * p1[0] + t * t * p2[0],
                    (1 - t) ** 2 * p0[1] + 2 * t * (1 - t) * p1[1] + t * t * p2[1]))
    dx, dz = p2[0] - p1[0], p2[1] - p1[1]
    n = math.hypot(dx, dz)
    for i in range(1, 80):
        pts.append((p2[0] + dx / n * i * 0.5, p2[1] + dz / n * i * 0.5))
    return pts


def fbm01(x, z, scale, octaves, seed):
    """The toolkit's fbm (which runs -1 .. 1) as 0 .. 1."""
    return 0.5 + 0.5 * noise.fbm(x, z, scale, octaves, seed)


def shift(a, dz, dx, fill):
    """a moved by (dz, dx) cells: out[z, x] = a[z - dz, x - dx]."""
    out = np.full_like(a, fill)
    src = a[max(0, -dz):a.shape[0] - max(0, dz), max(0, -dx):a.shape[1] - max(0, dx)]
    out[max(0, dz):max(0, dz) + src.shape[0], max(0, dx):max(0, dx) + src.shape[1]] = src
    return out


N4 = ((1, 0), (-1, 0), (0, 1), (0, -1))
N8 = N4 + ((1, 1), (1, -1), (-1, 1), (-1, -1))
FACING = {(1, 0): "south", (-1, 0): "north", (0, 1): "east", (0, -1): "west"}      # (dz, dx) -> compass


def spread(seed, level, steps=60):
    """Distance (in cells, octagonal) from the seed cells through cells of the same level."""
    d = np.where(seed, 0, 999).astype(np.int32)
    for i in range(1, steps + 1):
        near = np.zeros(seed.shape, dtype=bool)
        for (dz, dx) in (N8 if i % 2 == 0 else N4):
            near |= (shift(d, dz, dx, 999) == i - 1) & (shift(level, dz, dx, -1) == level)
        d[near & (d == 999)] = i
    return d


class Geo:
    """Everything the pieces need to know about the ground."""

    def h(self, x, z):
        return int(self.H[z - Z0, x - X0])

    def is_land(self, x, z):
        return bool(self.land[z - Z0, x - X0])

    def take(self, x1, z1, x2, z2, what=SITE):
        self.use[min(z1, z2) - Z0:max(z1, z2) + 1 - Z0, min(x1, x2) - X0:max(x1, x2) + 1 - X0] = what


def site_box(name, margin=0):
    """World box (x1, z1, x2, z2) of a building plot."""
    cx, cz, wd, dp, facing, _bench = SITES[name]
    hx, hz = (wd // 2, dp // 2) if facing in ("south", "north") else (dp // 2, wd // 2)
    return cx - hx - margin, cz - hz - margin, cx + hx + margin, cz + hz + margin


# ---------------------------------------------------------------------------------------------- the ground
def shape():
    """Outline, benches, heights, and the distance fields the field bands are laid along."""
    g = Geo()
    dx = XI + 0.5 - AX
    wob = (fbm01(XI, ZI, 60, 2, SEED + 1) - 0.5) * 14.0
    u = (ZI + 0.5 - ZN) + FLANK * (np.abs(dx) / FLANK_W) ** FLANK_P + wob
    r = np.hypot((XI + 0.5 - CXI) / RA, (ZI + 0.5 - CZI) / RB)
    land = r < 0.94 + 0.12 * (fbm01(XI, ZI, 44, 3, SEED + 2) - 0.5)
    land |= np.hypot(XI - LANDING[0], ZI - (LANDING[1] - 2)) < 12.5           # the landing's prow
    bench = np.searchsorted(np.array(BENCH_U), u, side="right")
    for name, (cx, cz, wd, dp, facing, b) in SITES.items():
        x1, z1, x2, z2 = site_box(name, 3)
        bench[z1 - Z0:z2 + 1 - Z0, x1 - X0:x2 + 1 - X0] = b
        u[z1 - Z0:z2 + 1 - Z0, x1 - X0:x2 + 1 - X0] = np.minimum(u[z1 - Z0:z2 + 1 - Z0, x1 - X0:x2 + 1 - X0],
                                                                  CROWN_U - 1)
    crown = (u >= CROWN_U) & (bench == len(BENCH_U))
    rough = (fbm01(XI, ZI, 14, 3, SEED + 3) - 0.5) * 6.0 * np.clip((u - CROWN_U) / 10.0, 0, 1)
    rise = np.clip((u - CROWN_U) * 0.55, 0, 15) + rough
    H0 = np.where(crown, G4 + np.round(rise), np.array(BENCH_Y)[bench]).astype(np.int32)
    # distance from the isle's edge, in cells
    ed = np.zeros(land.shape, dtype=np.int32)
    cur = land.copy()
    for _ in range(80):
        ed += cur
        cur = cur & shift(cur, 1, 0, False) & shift(cur, -1, 0, False) & shift(cur, 0, 1, False) & shift(cur, 0, -1, False)
    level = np.where(land & ~crown, H0, -1)
    low = np.minimum.reduce([np.where(shift(level, dz, dx, -1) >= 0, shift(level, dz, dx, 999), 999) for dz, dx in N4])
    high = np.maximum.reduce([shift(level, dz, dx, -1) for dz, dx in N4])
    g.dist_low = spread((level >= 0) & (level - low >= 2), level)      # from the wall a bench ends on
    g.dist_up = spread((level >= 0) & (high - level >= 2), level)      # from the foot of the wall above it
    g.u, g.land, g.bench, g.crown, g.ed, g.H0 = u, land, bench, crown, ed, H0
    g.H = H0.copy()
    g.use = np.zeros(land.shape, dtype=np.uint8)
    g.slabs = []                 # (x, y, z): the half steps of the flights
    g.flights = []               # the road's flights: dict(z0, run, low, high, x, gate)
    g.fields = []
    g.crop_cells = set()         # every (x, y, z) that carries a crop the Farming plugin harvests
    return g


def plan_road(g):
    """The Steps Road: three wide, half a block per block up every wall. Flights are cut into the upper bench."""
    cur = G0
    z = ROAD_Z[0]
    g.road = []                  # (x, z) of the middle, bottom to top
    while z <= ROAD_Z[1]:
        x = road_x(z)
        want = int(g.H0[z - Z0, x - X0])
        if want > cur:
            rise, run = want - cur, 2 * (want - cur)
            g.flights.append(dict(z0=z, run=run, low=cur, high=want, x=x, gate=BENCH_T[BENCH_Y.index(want)]
                                  if rise >= 5 else None))
            for k in range(1, run + 1):
                zz = z + k - 1
                xx = road_x(zz)
                for ox in (-1, 0, 1):
                    g.H[zz - Z0, xx + ox - X0] = cur + k // 2
                    g.use[zz - Z0, xx + ox - X0] = ROAD
                    if k % 2:
                        g.slabs.append((xx + ox, cur + k // 2 + 1, zz))
                g.road.append((xx, zz))
            for zz in range(z + run, z + run + 3):          # a level head to the flight
                for ox in (-1, 0, 1):
                    g.H[zz - Z0, road_x(zz) + ox - X0] = want
            cur = want
            z += run
            continue
        for ox in (-1, 0, 1):
            g.H[z - Z0, x + ox - X0] = cur
            g.use[z - Z0, x + ox - X0] = ROAD
        g.road.append((x, z))
        z += 1
    g.rx = np.array([road_x(int(z)) for z in ZI[:, 0]])[:, None] + np.zeros((1, SX), dtype=np.int64)


def way(g, pts, width=2, what=WAY):
    """A foot way along a line of points (x, z): marks its cells, on whatever bench they lie."""
    for (xa, za), (xb, zb) in zip(pts, pts[1:]):
        n = int(max(abs(xb - xa), abs(zb - za))) or 1
        for i in range(n + 1):
            x, z = int(round(xa + (xb - xa) * i / n)), int(round(za + (zb - za) * i / n))
            for ox in range(width):
                for oz in range(width):
                    if g.land[z + oz - Z0, x + ox - X0] and g.use[z + oz - Z0, x + ox - X0] in (FREE, FIELD, DITCH, SITE):
                        g.use[z + oz - Z0, x + ox - X0] = what


def plan_stream(g):
    """The stream's cells, its pools, and how far every cell is from its middle."""
    sd = np.full(g.land.shape, 99.0)
    g.stream_pts = stream_points()
    last_land = None
    for (px, pz) in g.stream_pts:
        cx, cz = int(math.floor(px)), int(math.floor(pz))
        if not (X0 + 8 <= cx < X0 + SX - 8 and Z0 + 8 <= cz < Z0 + SZ - 8):
            break
        if g.land[cz - Z0, cx - X0]:
            last_land = (cx, cz)
        elif last_land:
            g.lip = last_land
            # three more blocks of water in the air, so the fall stands clear of the cliff
            px, pz = px, pz
        zs, xs = slice(cz - 7 - Z0, cz + 8 - Z0), slice(cx - 7 - X0, cx + 8 - X0)
        sd[zs, xs] = np.minimum(sd[zs, xs], np.hypot(XI[zs, xs] + 0.5 - px, ZI[zs, xs] + 0.5 - pz))
        if last_land and not g.land[cz - Z0, cx - X0] and math.hypot(cx - last_land[0], cz - last_land[1]) > 3.5:
            break
    edge = noise.value(XI, ZI, 5, SEED + 7)
    for (px, pz, r) in ((SPRING[0], SPRING[1], 7.0), (POOL[0], POOL[1], 5.5)):
        sd = np.minimum(sd, np.maximum(np.hypot(XI + 0.5 - px, ZI + 0.5 - pz) - r - 1.5 * edge + 1.6, 0.0))
    g.sd = sd
    g.water = sd < 1.6


def plan_fields(g):
    """Field bands along the benches: 4 rows, a ditch, 4 rows, a way. Cut into fields by ways every 26 blocks."""
    t0 = g.bench == 0
    d = np.where(t0, g.dist_up, g.dist_low)                  # from the wall the band is laid along
    room = np.where(t0, g.ed - 4, g.dist_up)                 # what is left on the other side
    k, pos = (d - 2) // BAND, (d - 2) % BAND
    off = XI - g.rx
    sector = np.sign(off) * ((np.abs(off) - 4) // SECTOR)
    within = (np.abs(off) - 4) % SECTOR
    ok = g.land & ~g.crown & (d >= 2) & (d < 900) & (g.ed >= 6) & (np.abs(XI - AX) <= FIELD_HALF)
    ok &= (pos <= 8) & (room >= (8 - pos) + 2) & (np.abs(off) >= 4)
    ok &= np.where(g.bench == len(BENCH_U), k == 0, k <= 1)   # the top terrace keeps room for the mill and the spring
    ok &= np.hypot(XI - BEE_MEADOW[0], ZI - BEE_MEADOW[1]) > BEE_MEADOW[2] + 3
    free = (g.use == FREE) & (g.sd >= 3.6)
    field = ok & free & (within < SECTOR - SECTOR_WAY)
    ditch = ok & (pos == 4) & (g.use == FREE) & (g.sd >= 1.6)
    key = np.where(field, g.bench * 100000 + k * 1000 + (sector + 500), -1)
    for kk in np.unique(key[key >= 0]):
        cells = key == kk
        if int(cells.sum()) < 40:
            key[cells] = -1
    g.use[(key >= 0)] = FIELD
    g.use[ditch & (g.use != ROAD)] = DITCH
    g.use[(key >= 0) & (pos == 4)] = DITCH
    # the ways between the bands and between the fields
    lane = ok & (g.use == FREE) & (within >= SECTOR - SECTOR_WAY) & (pos != 4)
    g.use[lane] = WAY
    g.key, g.pos = key, pos
    g.band_way = g.land & ~g.crown & (d >= 2) & (d < 900) & (pos >= 9) & (k == 0) & (g.use == FREE) & \
        (np.abs(XI - AX) <= FIELD_HALF) & (room >= 12) & (g.sd >= 3.6) & (g.bench != len(BENCH_U))
    g.use[g.band_way] = WAY


STRATA = ("terracotta", "terracotta", "brown_terracotta", "granite", "terracotta", "packed_mud", "andesite",
          "light_gray_terracotta", "terracotta", "dripstone_block", "tuff", "brown_terracotta")
WALLING = (("cobblestone", 38), ("andesite", 22), ("mossy_cobblestone", 17), ("stone_bricks", 12),
           ("mossy_stone_bricks", 7), ("tuff", 4))
PLINTH = (("mossy_cobblestone", 40), ("cobblestone", 30), ("tuff", 18), ("mossy_stone_bricks", 12))
COPING = (("stone_bricks", 5), ("polished_andesite", 3), ("mossy_stone_bricks", 2), ("andesite", 2))


def pick(w, pairs, r):
    """Palette ids chosen by the random field r (0..1) with these weights."""
    total = float(sum(wt for _, wt in pairs))
    out = np.zeros(r.shape, dtype=np.uint16)
    acc = 0.0
    for name, wt in reversed(pairs):
        out[:] = np.where(r < 1.0 - acc / total, w.id(name), out)
        acc += wt
    return out


def ground(g):
    """The isle's body: grass, soil, warm rock in strata; the dry-stone walls of the benches."""
    w = World(X0, Z0, SX, SZ, Y0, SY)
    b = w.blocks
    H, land = g.H, g.land
    thick = 6 + 34 * (1 - np.exp(-g.ed / 20.0)) + 9 * (fbm01(XI, ZI, 22, 3, SEED + 4) - 0.5) \
        + 30 * np.clip(fbm01(XI, ZI, 9, 2, SEED + 5) - 0.58, 0, 1) * np.clip(g.ed / 12.0, 0, 1) \
        + 0.5 * (H - G0)
    bottom = np.maximum(H - thick, MIN_Y).astype(np.int32)
    g.bottom = bottom
    sn = (fbm01(XI, ZI, 34, 2, SEED + 6) * 7).astype(np.int32)
    strata = np.array([w.id(s) for s in STRATA], dtype=np.uint16)
    soil = pick(w, (("dirt", 5), ("coarse_dirt", 3), ("rooted_dirt", 2), ("packed_mud", 1)),
                noise.value(XI, ZI, 3, SEED + 8))
    slope = np.maximum.reduce([np.abs(H - shift(H, dz, dx, 0)) * shift(land, dz, dx, False) for dz, dx in N4])
    crag = g.crown & (slope >= 2)
    rim = land & (g.ed <= 2) & (noise.value(XI, ZI, 4, SEED + 9) < 0.55)
    grass, dirt = w.id("grass_block"), w.id("dirt")
    for y in range(Y0, Y0 + SY):
        m = land & (y <= H) & (y >= bottom)
        if not m.any():
            continue
        depth = H - y
        layer = b[y - Y0]
        layer[m] = strata[((y + sn) // 2) % len(STRATA)][m]
        rocky = crag | rim
        layer[m & (depth <= 6) & (depth >= 4) & ~rocky] = soil[m & (depth <= 6) & (depth >= 4) & ~rocky]
        layer[m & (depth <= 3) & ~rocky] = dirt
        layer[m & (depth == 0) & ~rocky] = grass
        layer[m & (depth == 0) & rim & ~crag] = w.id("coarse_dirt")
    # the walls: every bench ends on a dry-stone wall, coped with dressed stone
    level = np.where(land, H, 999)
    low = np.minimum.reduce([shift(level, dz, dx, 999) for dz, dx in N4])
    drop = np.where(land & ~g.crown, H - low, 0)
    zz, xx = np.nonzero(drop >= 2)
    for k in range(0, 10):
        sel = drop[zz, xx] > k
        if not sel.any():
            break
        z1, x1 = zz[sel], xx[sel]
        y1 = H[z1, x1] - k
        r = noise.value(XI[z1, x1] * 1.0 + y1 * 0.4, ZI[z1, x1] * 1.0 - y1 * 0.7, 2.3, SEED + 10)
        foot = (drop[z1, x1] >= 5) & (drop[z1, x1] - k <= 2)           # a big wall stands on a darker, mossy foot
        b[y1 - Y0, z1, x1] = pick(w, COPING, r) if k == 0 else np.where(foot, pick(w, PLINTH, r), pick(w, WALLING, r))
    g.use[(drop >= 2) & (g.use == FREE)] = WALL
    # under the isle: roots and stone teeth
    r = np.random.default_rng(SEED + 11).random(land.shape)
    zz, xx = np.nonzero(land & (bottom > MIN_Y + 3) & (r < 0.09))
    for z, x in zip(zz.tolist(), xx.tolist()):
        y = int(bottom[z, x]) - 1
        if r[z, x] < 0.05:
            b[y - Y0, z, x] = w.id("hanging_roots")
        else:
            b[y - Y0, z, x] = w.id("pointed_dripstone[vertical_direction=down,thickness=frustum]")
            b[y - 1 - Y0, z, x] = w.id("pointed_dripstone[vertical_direction=down,thickness=tip]")
    return w


PAVE = (("dirt_path", 52), ("gravel", 16), ("coarse_dirt", 12), ("cobblestone", 12), ("mossy_cobblestone", 8))
PAVE_STONE = (("stone_bricks", 40), ("cobblestone", 26), ("andesite", 16), ("mossy_stone_bricks", 10),
              ("polished_andesite", 8))
WAYMIX = (("dirt_path", 70), ("coarse_dirt", 18), ("gravel", 12))
STEP = {"stone_bricks": "stone_brick", "cobblestone": "cobblestone", "andesite": "andesite",
        "mossy_stone_bricks": "mossy_stone_brick", "polished_andesite": "polished_andesite"}


def name_of(w, i):
    return w.palette[int(i)].replace("minecraft:", "")


def surface(w, g):
    """Road, ways, water, fields: everything that lies in or on the ground."""
    b = w.blocks
    H = g.H
    air = w.id("air")
    rnd = np.random.default_rng(SEED + 20)
    r1 = noise.value(XI, ZI, 2.4, SEED + 21)
    stone = pick(w, PAVE_STONE, r1)
    road = pick(w, PAVE, r1)
    lane = pick(w, WAYMIX, r1)
    flight = np.zeros(g.land.shape, dtype=bool)
    for f in g.flights:
        for zz in range(f["z0"] - 3, f["z0"] + f["run"] + 4):
            flight[zz - Z0, road_x(zz) - 2 - X0:road_x(zz) + 3 - X0] = True
    near_landing = np.hypot(XI - LANDING[0], ZI - LANDING[1]) < 13
    paved = (g.use == ROAD) & (flight | near_landing)
    zz, xx = np.nonzero(g.use == ROAD)
    b[H[zz, xx] - Y0, zz, xx] = np.where(paved[zz, xx], stone[zz, xx], road[zz, xx])
    for (x, y, z) in g.slabs:
        base = STEP[name_of(w, stone[z - Z0, x - X0])]
        w.set(x, y, z, "%s_slab[type=bottom]" % base)
    zz, xx = np.nonzero((g.use == WAY) & g.land)
    b[H[zz, xx] - Y0, zz, xx] = lane[zz, xx]

    # ---- the stream
    src, fall = w.id("water[level=0]"), w.id("water[level=8]")
    bed = pick(w, (("gravel", 4), ("sand", 3), ("clay", 2), ("coarse_dirt", 1)), noise.value(XI, ZI, 3.1, SEED + 22))
    wat = g.water & g.land
    zz, xx = np.nonzero(wat)
    b[H[zz, xx] - Y0, zz, xx] = src
    b[H[zz, xx] - 1 - Y0, zz, xx] = bed[zz, xx]
    deep = wat & (g.sd < 0.75)
    zz, xx = np.nonzero(deep)
    b[H[zz, xx] - 1 - Y0, zz, xx] = src
    b[H[zz, xx] - 2 - Y0, zz, xx] = bed[zz, xx]
    g.falls = []
    lipsum = {}
    for z, x in zip(*[a.tolist() for a in np.nonzero(wat)]):
        for (dz, dx) in N4:
            nz, nx = z + dz, x + dx
            if wat[nz, nx] and H[nz, nx] < H[z, x]:
                for y in range(int(H[nz, nx]) + 1, int(H[z, x])):
                    b[y - Y0, nz, nx] = fall
                b[int(H[z, x]) - Y0, nz, nx] = w.id("water[level=1]")
                b[int(H[z, x]) - 1 - Y0, z, x] = b[int(H[z, x]) - 2 - Y0, z, x]      # a lip never has deep water
                lipsum.setdefault((int(H[z, x]), int(H[nz, nx])), []).append((x + X0, z + Z0, dx, dz))
    for (hi, lo), cells in sorted(lipsum.items()):
        g.falls.append(dict(high=hi, low=lo, x=sum(c[0] for c in cells) / len(cells),
                            z=sum(c[1] for c in cells) / len(cells), dx=cells[0][2], dz=cells[0][3]))
    # the banks: sand and gravel; bridges where a road or way crosses
    bank = g.land & ~wat & (g.sd < 2.7) & (g.use == FREE)
    zz, xx = np.nonzero(bank & (noise.value(XI, ZI, 2.2, SEED + 23) < 0.6))
    b[H[zz, xx] - Y0, zz, xx] = pick(w, (("sand", 3), ("gravel", 2), ("coarse_dirt", 2)), r1)[zz, xx]
    g.use[bank] = BANK
    for z, x in zip(*[a.tolist() for a in np.nonzero(wat & ((g.use == ROAD) | (g.use == WAY)))]):
        wx, wz, y = x + X0, z + Z0, int(H[z, x])
        w.set(wx, y, wz, "stone_brick_slab[type=top]" if g.use[z, x] == ROAD else "spruce_slab[type=top]")
    for z, x in zip(*[a.tolist() for a in np.nonzero(wat & (g.use == ROAD))]):
        for ox in (-2, 2):                                     # parapets where the bridge's side is over water
            cx = int(g.rx[z, 0]) + ox
            if wat[z, cx - X0] and g.use[z, cx - X0] != ROAD:
                w.set(cx, int(H[z, x]), z + Z0, "stone_brick_slab[type=top]")
                w.set(cx, int(H[z, x]) + 1, z + Z0, "cobblestone_wall")
    g.use[wat & (g.use == FREE)] = STREAM

    # ---- the edge fall and the hanging pool that takes it
    lx, lz = g.lip
    out = [(x + X0, z + Z0) for z, x in zip(*[a.tolist() for a in np.nonzero(g.water & ~g.land)])
           if any(wat[z + dz, x + dx] for dz, dx in N4)]
    by = 82
    if out:
        cx, cz = sum(p[0] for p in out) / len(out), sum(p[1] for p in out) / len(out)
        basin(w, g, cx + (cx - lx) * 0.3, cz + (cz - lz) * 0.3, by)
        for (x, z) in out:
            for y in range(by + 1, G0):
                w.set(x, y, z, "water[level=8]")
            w.set(x, G0, z, "water[level=1]")
        w.mark("edge_fall", int(round(cx)), G0 + 1, int(round(cz)))
        w.mark("hanging_pool", int(round(cx)), by + 1, int(round(cz)))

    # ---- ditches (covered where a way crosses), then the crops
    for z, x in zip(*[a.tolist() for a in np.nonzero((g.use == DITCH) | ((g.pos == 4) & (g.use == WAY) &
                                                                           ~g.band_way & (g.sd >= 1.6)))]):
        wx, wz, y = x + X0, z + Z0, int(H[z, x])
        if b[y + 1 - Y0, z, x] != air:
            continue
        w.set(wx, y, wz, "water[level=0]")
        w.set(wx, y - 1, wz, "clay" if (wx + wz) % 3 else "gravel")
        if g.use[z, x] == WAY:
            w.set(wx, y, wz, "spruce_slab[type=top]")
    crops(w, g, rnd)
    print("farmland too far from water, turned back to grass:", drain(w, g))
    field_steps(w, g)


def drain(w, g):
    """Farmland needs water within four blocks on its own level. Where a ditch was cut short (a house, a way), the
    rows it no longer reaches go back to grass, and their crop goes with them."""
    b = w.blocks
    wet_ids = [i for i, s in enumerate(w.palette) if s.split("[")[0].endswith(":water") or "waterlogged=true" in s]
    farm_ids = [i for i, s in enumerate(w.palette) if s.split("[")[0].endswith(":farmland")]
    grass, air = w.id("grass_block"), w.id("air")
    n = 0
    for y in sorted(set(BENCH_Y)):
        layer = b[y - Y0]
        reach = np.isin(layer, wet_ids)
        for _ in range(4):
            reach = np.logical_or.reduce([shift(reach, dz, dx, False) for dz in (-1, 0, 1) for dx in (-1, 0, 1)])
        dry = np.isin(layer, farm_ids) & ~reach
        for z, x in zip(*[a.tolist() for a in np.nonzero(dry)]):
            layer[z, x] = grass
            b[y + 1 - Y0, z, x] = air
            g.crop_cells.discard((x + X0, y + 1, z + Z0))
            g.use[z, x] = FREE
            n += 1
    return n


def basin(w, g, cx, cz, top):
    """A hanging pool under the isle's edge: the edge fall lands in still water and goes no further."""
    for x in range(int(cx) - 10, int(cx) + 11):
        for z in range(int(cz) - 10, int(cz) + 11):
            d = math.hypot(x + 0.5 - cx, z + 0.5 - cz) + 1.5 * (float(noise.value(x, z, 4, SEED + 30)) - 0.5)
            if d > 8.6:
                continue
            under = top - int((8.6 - d) * 1.9) - 2
            for y in range(max(under, MIN_Y), top + 1):
                w.set(x, y, z, STRATA[(y // 2) % len(STRATA)] if y < top - 1 else "andesite")
            if d < 5.6:
                w.set(x, top, z, "water[level=0]")
                w.set(x, top - 1, z, "gravel")
            elif d < 7.0:
                w.set(x, top + 1, z, "mossy_cobblestone" if (x + z) % 2 else "andesite")
            else:
                w.set(x, top, z, "grass_block")


def crops(w, g, rnd):
    """Every field gets one crop of its terrace; each crop block is noted, so the guard can tell it from scenery."""
    H = g.H
    keys = [int(k) for k in np.unique(g.key[g.key >= 0])]
    count = {}
    for kk in keys:
        cells = np.nonzero(g.key == kk)
        zs, xs = cells[0] + Z0, cells[1] + X0
        bench = kk // 100000
        t = TERRACES[BENCH_T[bench]]
        sector = kk % 1000 - 500
        band = (kk // 1000) % 100
        pick_from = t["crops"]
        crop = pick_from[(abs(sector) * 2 + (1 if sector < 0 else 0) + band + bench) % len(pick_from)]
        cxm, czm = float(xs.mean()), float(zs.mean())
        if t["n"] == 3 and math.hypot(cxm - stream_x(czm), 0) < 22:
            crop = "cane"
        n = count[(t["id"], crop)] = count.get((t["id"], crop), 0) + 1
        fid = "%s_%s_%d" % (t["id"], crop, n)
        y = int(H[cells[0][0], cells[1][0]])
        put = 0
        for z, x in zip(zs.tolist(), xs.tolist()):
            if g.use[z - Z0, x - X0] != FIELD:
                continue
            pos = int(g.pos[z - Z0, x - X0])
            if crop == "cane":
                if pos in (1, 7):
                    w.set(x, y, z, "water[level=0]")
                    w.set(x, y - 1, z, "clay")
                    continue
                w.set(x, y, z, "sand")
                continue                                           # the cane itself is set once all water lies
            if crop in ("pumpkin", "melon"):
                fruit = pos in (0, 3, 5, 8)
                w.set(x, y, z, "farmland[moisture=7]")
                if fruit:
                    if rnd.random() < 0.62:
                        w.set(x, y + 1, z, crop)
                        g.crop_cells.add((x, y + 1, z))
                        put += 1
                else:
                    w.set(x, y + 1, z, "%s_stem[age=7]" % crop)
                continue
            w.set(x, y, z, "farmland[moisture=7]")
            w.set(x, y + 1, z, CROP[crop])
            g.crop_cells.add((x, y + 1, z))
            put += 1
        if crop == "cane":
            for z, x in zip(zs.tolist(), xs.tolist()):
                if w.name(x, y, z) in ("sand", "dirt") and any(
                        w.name(x + dx, y, z + dz) == "water" for dz, dx in N4):
                    for k in (1, 2, 3):
                        w.set(x, y + k, z, "sugar_cane[age=0]")
                        g.crop_cells.add((x, y + k, z))
                    put += 1
        if crop in ("pumpkin", "melon"):                        # stems lean to a fruit beside them
            for z, x in zip(zs.tolist(), xs.tolist()):
                if w.name(x, y + 1, z) != "%s_stem" % crop:
                    continue
                for (dz, dx) in N4:
                    if w.name(x + dx, y + 1, z + dz) == crop:
                        w.set(x, y + 1, z, "attached_%s_stem[facing=%s]" % (crop, FACING[(dz, dx)]))
                        break
        r = float(np.max(np.hypot(xs - cxm, zs - czm)))
        g.fields.append(dict(id=fid, terrace=t["id"], crop=crop, x=round(cxm, 1), y=y + 1, z=round(czm, 1),
                             radius=round(r, 1), plants=put, circles=cover(xs, zs),
                             box=[int(xs.min()), int(zs.min()), int(xs.max()), int(zs.max())]))
    # cane on the stream's banks of the Canewater terrace
    put = 0
    spots = []
    for z, x in zip(*[a.tolist() for a in np.nonzero((g.use == BANK) & (g.bench >= 5) & (g.bench <= 6))]):
        wx, wz, y = x + X0, z + Z0, int(H[z, x])
        if any(w.name(wx + dx, y, wz + dz) == "water" for dz, dx in N4) and w.is_air(wx, y + 1, wz) \
                and float(noise.value(wx, wz, 5, SEED + 31)) < 0.62:
            w.set(wx, y, wz, "sand")
            for k in (1, 2, 3):
                w.set(wx, y + k, wz, "sugar_cane[age=0]")
                g.crop_cells.add((wx, y + k, wz))
            put += 1
            spots.append((wx, wz))
    if spots:
        g.fields.append(dict(id="canewater_banks", terrace="canewater", crop="cane", x=AX, y=BENCH_Y[5] + 1, z=672.0,
                             radius=40.0, plants=put, circles=cover([s[0] for s in spots], [s[1] for s in spots], 4),
                             box=[min(s[0] for s in spots), min(s[1] for s in spots),
                                                           max(s[0] for s in spots), max(s[1] for s in spots)]))


def cover(xs, zs, r=6):
    """Circles (x, z, r) that together cover the cells and little else: the plugin knows a place by circles, and a
    field here is a curved band, not a round patch. The first circle covers the most cells (the compass points there)."""
    p = np.stack([np.asarray(xs, dtype=np.float64), np.asarray(zs, dtype=np.float64)], axis=1)
    near = ((p[:, None, :] - p[None, :, :]) ** 2).sum(axis=2) <= (r - 0.5) ** 2
    left = np.ones(len(p), dtype=bool)
    out = []
    while left.any():
        i = int(np.argmax((near & left[None, :]).sum(axis=1)))
        out.append([int(p[i, 0]), int(p[i, 1]), r])
        left &= ~near[i]
    return out


def field_steps(w, g):
    """Two stone steps where a field way meets the low wall between the two benches of a terrace."""
    H = g.H
    n = 0
    for z, x in zip(*[a.tolist() for a in np.nonzero((g.use == WAY) & ~g.band_way)]):
        for (dz, dx) in N4:
            lz, lx = z - dz, x - dx
            if H[lz, lx] == H[z, x] - 2 and g.use[lz, lx] in (WAY, FREE, WALL) and g.land[lz, lx]:
                face = FACING[(dz, dx)]
                w.set(x + X0, int(H[z, x]), z + Z0, "cobblestone_stairs[facing=%s,half=bottom]" % face)
                w.set(lx + X0, int(H[lz, lx]) + 1, lz + Z0, "cobblestone_stairs[facing=%s,half=bottom]" % face)
                g.use[lz, lx] = WAY
                n += 1
    return n


# ---------------------------------------------------------------------------------------------- green things
def flora(w, g):
    """Woods on the Crown and the rim, groves and a blossom orchard on the flanks, meadows, flowers on the verges."""
    from flora import Forest
    from noise import Rng
    forest = Forest(w, None)
    rng = Rng(SEED + 40)
    H = g.H
    taken = (g.use != FREE) | ~g.land
    spot = np.zeros(g.land.shape, dtype=bool)                 # where a tree already stands

    def clear_for_tree(x, z, y, reach=3):
        zs, xs = slice(z - reach - Z0, z + reach + 1 - Z0), slice(x - reach - X0, x + reach + 1 - X0)
        if taken[zs, xs].any() or spot[zs, xs].any() or (np.abs(H[zs, xs] - y) > 2).any():
            return False
        return w.name(x, y, z) in ("grass_block", "dirt", "coarse_dirt") and w.is_air(x, y + 1, z)

    planted = {"oak": 0, "big oak": 0, "birch": 0, "spruce": 0, "cherry": 0}
    dens = fbm01(XI, ZI, 26, 2, SEED + 41)
    for _ in range(20000):
        x, z = rng.int(X0 + 12, X0 + SX - 13), rng.int(Z0 + 12, Z0 + SZ - 13)
        zi, xi = z - Z0, x - X0
        if not g.land[zi, xi] or g.ed[zi, xi] < 3:
            continue
        off = abs(x - AX)
        wild = g.crown[zi, xi] or off > FIELD_HALF + 4
        if not wild and not (g.ed[zi, xi] < 14 or rng.chance(0.05)):
            continue
        if dens[zi, xi] < (0.3 if g.crown[zi, xi] else 0.4):
            continue
        y = int(H[zi, xi])
        if not clear_for_tree(x, z, y, 2 if wild else 3):
            continue
        kind = rng.weighted([("oak", 5), ("big oak", 2), ("birch", 3), ("spruce", 2 if g.crown[zi, xi] else 0.3)])
        if kind == "oak":
            forest.oak(x, y, z, rng)
        elif kind == "big oak":
            forest.oak(x, y, z, rng, big=True)
        elif kind == "birch":
            forest.birch(x, y, z, rng)
        else:
            forest.spruce(x, y, z, rng)
        planted[kind] += 1
        spot[zi - 2:zi + 3, xi - 2:xi + 3] = True
    # Blossom Row: an orchard of cherry trees in rows on the west flank
    for x in range(AX - 128, AX - 96, 6):
        for z in range(548, 650, 6):
            zi, xi = z - Z0, x - X0
            if not g.land[zi, xi] or g.crown[zi, xi] or g.ed[zi, xi] < 5:
                continue
            y = int(H[zi, xi])
            if not clear_for_tree(x, z, y, 2):
                continue
            tx, top, tz = forest.trunk(x, y, z, rng.int(3, 4), "cherry", rng, kink=0.0)
            forest.blob(tx, top + 1, tz, 2.6, 1.9, 2.6, "cherry_leaves", rng)
            forest.settle(x, y, z, "cherry")
            planted["cherry"] += 1
            spot[zi - 1:zi + 2, xi - 1:xi + 2] = True
    w.mark("orchard", AX - 112, int(H[600 - Z0, AX - 112 - X0]) + 1, 600, radius=30)
    # ground cover: grass, ferns and flowers on free turf; thick on the meadows, thin between the fields
    air = w.id("air")
    grass = w.id("grass_block")
    b = w.blocks
    r = np.random.default_rng(SEED + 42).random(g.land.shape)
    patch = fbm01(XI, ZI, 9, 2, SEED + 43)
    meadow = np.hypot(XI - BEE_MEADOW[0], ZI - BEE_MEADOW[1]) < BEE_MEADOW[2]
    flowers = ("dandelion", "poppy", "cornflower", "oxeye_daisy", "azure_bluet", "allium", "pink_tulip",
               "white_tulip", "orange_tulip", "lily_of_the_valley")
    for z, x in zip(*[a.tolist() for a in np.nonzero(g.land & ((g.use == FREE) | (g.use == BANK)))]):
        y = int(H[z, x])
        if b[y - Y0, z, x] != grass or b[y + 1 - Y0, z, x] != air:
            continue
        v, p = float(r[z, x]), float(patch[z, x])
        wild = abs(x + X0 - AX) > FIELD_HALF or g.crown[z, x]
        if meadow[z, x]:
            if v < 0.5:
                w.set(x + X0, y + 1, z + Z0, flowers[int(v * 2 * 997 + x * 3 + z) % len(flowers)])
            elif v < 0.8:
                w.set(x + X0, y + 1, z + Z0, "short_grass")
            continue
        if v < (0.34 if wild else 0.16) + 0.25 * (p - 0.5):
            w.set(x + X0, y + 1, z + Z0, "fern" if (wild and v < 0.03) else "short_grass")
        elif v > (0.955 if wild else 0.975) - 0.1 * max(0.0, p - 0.55):
            kind = flowers[int(p * 9.99) % 5 if not wild else int(v * 1e4) % len(flowers)]
            w.set(x + X0, y + 1, z + Z0, kind)
    g.forest = forest
    return planted


# ---------------------------------------------------------------------------------------------- rules
# Blocks the Farming plugin harvests anywhere in the main world (Crops.TYPES and the stems): scenery uses none.
CROP_BLOCKS = {"wheat", "carrots", "potatoes", "beetroots", "nether_wart", "cocoa", "sweet_berry_bush",
               "torchflower_crop", "pitcher_crop", "melon", "pumpkin", "sugar_cane"}
# Blocks the Mining plugin mines anywhere in the main world (MiningBlocks.TYPES).
MINABLE = {"stone", "deepslate", "ancient_debris", "amethyst_cluster", "coal_block", "raw_copper_block",
           "copper_block", "raw_iron_block", "iron_block", "raw_gold_block", "gold_block", "redstone_block",
           "lapis_block", "diamond_block", "emerald_block", "netherite_block", "quartz_block"}
# Vanilla work blocks and lights that may not stand as scenery (handoff, rule 9).
WORK = {"composter", "barrel", "chest", "trapped_chest", "furnace", "smoker", "blast_furnace", "crafting_table",
        "anvil", "chipped_anvil", "damaged_anvil", "cauldron", "water_cauldron", "loom", "stonecutter", "grindstone",
        "smithing_table", "fletching_table", "cartography_table", "brewing_stand", "lectern", "torch",
        "wall_torch", "soul_torch", "soul_wall_torch", "lantern", "soul_lantern", "bee_nest", "beehive", "hopper"}


def guard(w, g):
    """Stops the build when the isle holds a block a plugin would pay for, or one of the forbidden scenery blocks."""
    bad = []
    seen = 0
    for i, state in enumerate(w.palette):
        name = state.split("[", 1)[0].replace("minecraft:", "")
        ore = name.endswith("_ore")
        if not (name in CROP_BLOCKS or name in MINABLE or name in WORK or ore):
            continue
        ys, zs, xs = np.nonzero(w.blocks == i)
        for y, z, x in zip(ys.tolist(), zs.tolist(), xs.tolist()):
            p = (x + X0, y + Y0, z + Z0)
            if name in CROP_BLOCKS and p in g.crop_cells:
                seen += 1
                continue
            bad.append((name,) + p)
    if bad:
        print("FORBIDDEN BLOCKS (crop outside a field, minable rock, vanilla work block or light):", bad[:16], len(bad))
        sys.exit(1)
    if int(w.blocks[:MIN_Y - Y0].any()):
        print("ROCK BELOW y %d" % MIN_Y)
        sys.exit(1)
    return seen


def own_lamps(w):
    """Every lantern the pieces wrote becomes one of our lamp props with a light block in its cell: no vanilla
    lantern stands on the isle (Robb 2026-12-05)."""
    import farmkit
    n = 0
    for i, state in enumerate(list(w.palette)):
        if state.split("[", 1)[0].replace("minecraft:", "") != "lantern":
            continue
        ys, zs, xs = np.nonzero(w.blocks == i)
        for y, z, x in zip(ys.tolist(), zs.tolist(), xs.tolist()):
            w.set(x + X0, y + Y0, z + Z0, "air")
            farmkit.lamp_prop(w, x + X0, y + Y0, z + Z0, hanging="hanging=true" in state)
            n += 1
    return n


def path_marks(w, g):
    """A mark every six blocks of the Steps Road, bottom to top, for the strand's arrow."""
    for i, (x, z) in enumerate(g.road[::6]):
        w.mark("path_%03d" % i, x, g.h(x, z) + 1, z)


def terrace_boxes(g):
    """Per terrace: the box (x1, z1, x2, z2) round all its ground. Terraces are horseshoes, so the boxes overlap;
    the height band tells them apart."""
    out = {}
    for t in TERRACES:
        m = g.land & ~g.crown & (np.array(BENCH_T)[g.bench] == t["n"])
        zs, xs = np.nonzero(m)
        out[t["id"]] = [int(xs.min()) + X0, int(zs.min()) + Z0, int(xs.max()) + X0, int(zs.max()) + Z0]
    return out


def build(export=False):
    g = shape()
    plan_road(g)
    import town
    import works
    for name in SITES:
        g.take(*site_box(name, 2))
    plan_stream(g)
    town.plan(g)
    works.plan(g)
    plan_fields(g)
    w = ground(g)
    w.places = {}
    surface(w, g)
    w.mark("landing", LANDING[0], G0 + 1, LANDING[1], yaw=180)
    path_marks(w, g)
    town.build(w, g)
    works.build(w, g)
    print("trees:", flora(w, g))
    works.dress(w, g)
    w.finalize()
    print("lanterns that became our own lamps:", own_lamps(w))
    print("crop blocks, all inside fields:", guard(w, g))
    return w, g


if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "out")
    world, geo = build()
    if "--export" not in sys.argv:
        import farmkit
        farmkit.standins(world)                # the props, as blocks the preview can draw
        world.finalize()
    world.dump(os.path.join(out, "dump"))
    import decor
    with open(os.path.join(out, "decor.json"), "w", encoding="utf-8") as fh:      # what WorldDecor shows in the world
        json.dump(decor.listing(world), fh, indent=1)
    with open(os.path.join(out, "isle.json"), "w", encoding="utf-8") as fh:
        json.dump({"grid": [X0, Z0, SX, SZ, Y0, SY], "axis": AX, "landing": [LANDING[0], G0 + 1, LANDING[1]],
                   "benches": list(BENCH_Y), "terraces": [dict(t, crops=sorted(set(t["crops"]))) for t in TERRACES],
                   "sites": {k: list(v) for k, v in SITES.items()}, "fields": geo.fields,
                   "flights": geo.flights, "falls": geo.falls, "terrace_boxes": terrace_boxes(geo), "places": world.places, "marks": world.marks},
                  fh, indent=1)
    print("dumped", world.blocks.shape, "palette", len(world.palette), "fields", len(geo.fields),
          "plants", sum(f["plants"] for f in geo.fields), "props", len(world.props),
          "props without a model yet:", sorted({p["kind"] for p in getattr(world, "ghosts", ())}))
