"""The ground of the main island as 2-D fields: outline, heights, water, roads. No blocks yet (fill.py makes them).

  g = land.shape()        everything the districts and the fill need to know about the ground

Fields are arrays [z - Z0, x - X0] over the plan's box. Heights are the ground block's y (a player stands one higher).
Roads keep their height in half blocks (h2), so a rideable road climbs in slabs, never in whole steps.
"""
import math
import os
import sys

import numpy as np
from scipy import ndimage

HERE = os.path.dirname(os.path.abspath(__file__))
TOOLKIT = os.environ.get("ISLE_TOOLKIT") or os.path.normpath(
    os.path.join(HERE, "..", "..", "..", "AetherionTutorial", "tools", "isle"))
for p in (TOOLKIT, HERE):
    if p in sys.path:
        sys.path.remove(p)
    sys.path.insert(0, p)

import noise  # noqa: E402
import plan as P  # noqa: E402
from plan import X0, Z0, SX, SZ, SEA  # noqa: E402

SEED = 7741
XI = (X0 + np.arange(SX))[None, :] + np.zeros((SZ, 1), dtype=np.int64)
ZI = (Z0 + np.arange(SZ))[:, None] + np.zeros((1, SX), dtype=np.int64)

# what a cell of the ground is used for
FREE, ROAD, STREET, PATH, RUINROAD, SITE, WATER, BANK, YARD, FIELD, WALLLINE, BRIDGE = range(12)
ROAD_KIND = {"main": ROAD, "street": STREET, "path": PATH, "ruin": RUINROAD}


def fbm01(x, z, scale, octaves, seed):
    return 0.5 + 0.5 * noise.fbm(x, z, scale, octaves, seed)


def smooth(x, a, b):
    return noise.smoothstep(x, a, b)


def raster(poly, closed=True):
    """Boolean mask of the cells inside a polygon given in world coordinates."""
    from PIL import Image, ImageDraw
    im = Image.new("1", (SX, SZ), 0)
    ImageDraw.Draw(im).polygon([(x - X0, z - Z0) for x, z in poly], fill=1)
    return np.array(im, dtype=bool)


def sdist(mask):
    """Signed distance to the mask's border: positive inside."""
    from scipy import ndimage
    return ndimage.distance_transform_edt(mask) - ndimage.distance_transform_edt(~mask)


def closed_smooth(poly, step=4.0):
    pts = list(poly)
    n = len(pts)
    out = []
    for i in range(n):
        p0, p1, p2, p3 = pts[(i - 1) % n], pts[i], pts[(i + 1) % n], pts[(i + 2) % n]
        k = max(2, int(math.hypot(p2[0] - p1[0], p2[1] - p1[1]) / step))
        for j in range(k):
            t = j / k
            t2, t3 = t * t, t * t * t
            out.append(tuple(0.5 * (2 * p1[a] + (-p0[a] + p2[a]) * t + (2 * p0[a] - 5 * p1[a] + 4 * p2[a] - p3[a]) * t2
                                    + (-p0[a] + 3 * p1[a] - 3 * p2[a] + p3[a]) * t3) for a in (0, 1)))
    return out


def seg_dist(px, pz, a, b):
    """Distance of every cell to the segment a-b, and the position 0..1 along it."""
    ax, az = a[0], a[1]
    bx, bz = b[0], b[1]
    vx, vz = bx - ax, bz - az
    L2 = vx * vx + vz * vz
    t = np.clip(((px - ax) * vx + (pz - az) * vz) / L2, 0.0, 1.0) if L2 > 0 else np.zeros_like(px, dtype=np.float64)
    return np.hypot(px - (ax + t * vx), pz - (az + t * vz)), t


def line_field(points, values=None, reach=40):
    """Distance to a polyline for every cell (within `reach`, else a large number), the nearest point's index
    and, if given, the value interpolated along the line."""
    d = np.full((SZ, SX), 1e9)
    idx = np.zeros((SZ, SX), dtype=np.int32)
    val = np.zeros((SZ, SX)) if values is not None else None
    for i in range(len(points) - 1):
        a, b = points[i], points[i + 1]
        x1 = int(max(min(a[0], b[0]) - reach - X0, 0))
        x2 = int(min(max(a[0], b[0]) + reach + 1 - X0, SX))
        z1 = int(max(min(a[1], b[1]) - reach - Z0, 0))
        z2 = int(min(max(a[1], b[1]) + reach + 1 - Z0, SZ))
        if x1 >= x2 or z1 >= z2:
            continue
        px, pz = XI[z1:z2, x1:x2] + 0.5, ZI[z1:z2, x1:x2] + 0.5
        dd, t = seg_dist(px, pz, (a[0] + 0.5, a[1] + 0.5), (b[0] + 0.5, b[1] + 0.5))
        sub = d[z1:z2, x1:x2]
        better = dd < sub
        sub[better] = dd[better]
        idx[z1:z2, x1:x2][better] = i
        if values is not None:
            v = values[i] + (values[i + 1] - values[i]) * t
            val[z1:z2, x1:x2][better] = v[better]
    return d, idx, val


class Geo:
    """Everything the pieces need to know about the ground."""

    def h(self, x, z):
        return int(self.H[z - Z0, x - X0])

    def is_land(self, x, z):
        return bool(self.land[z - Z0, x - X0])

    def sl(self, x1, z1, x2, z2):
        return (slice(max(min(z1, z2) - Z0, 0), min(max(z1, z2) + 1 - Z0, SZ)),
                slice(max(min(x1, x2) - X0, 0), min(max(x1, x2) + 1 - X0, SX)))

    def take(self, x1, z1, x2, z2, what=SITE):
        self.use[self.sl(x1, z1, x2, z2)] = what

    def level(self, x1, z1, x2, z2, y, margin=3, what=SITE):
        """A building plot: the ground inside the box becomes y, and blends out over `margin` blocks."""
        s = self.sl(x1 - margin, z1 - margin, x2 + margin, z2 + margin)
        xs, zs = XI[s], ZI[s]
        dx = np.maximum(np.maximum(min(x1, x2) - xs, xs - max(x1, x2)), 0)
        dz = np.maximum(np.maximum(min(z1, z2) - zs, zs - max(z1, z2)), 0)
        d = np.maximum(dx, dz)
        w = np.clip(1.0 - d / (margin + 1.0), 0, 1)
        keep = (self.use[s] == ROAD) | (self.use[s] == STREET) | (self.water[s] > -900)
        new = self.Hf[s] * (1 - w) + y * w
        self.Hf[s] = np.where(keep, self.Hf[s], new)
        inner = self.sl(x1, z1, x2, z2)
        self.use[inner] = np.where((self.use[inner] == FREE) | (self.use[inner] == PATH), what, self.use[inner])


# ---------------------------------------------------------------------------------------------- the mountain
RIDGES = [
    [(-262, -104, 204), (-250, -150, 170), (-236, -190, 140), (-228, -232, 114)],          # north
    [(-262, -104, 204), (-216, -130, 162), (-182, -160, 130), (-160, -196, 106)],          # north-east (the tarn's)
    [(-262, -104, 204), (-216, -98, 166), (-172, -104, 130), (-136, -98, 100)],            # east (the pilgrims' ridge)
    [(-262, -104, 204), (-262, -60, 172), (-250, -20, 140), (-246, 20, 114), (-250, 50, 94)],   # south
    [(-262, -104, 204), (-300, -70, 172), (-335, -40, 142), (-365, -10, 120), (-385, 30, 102)],  # south-west
    [(-262, -104, 204), (-310, -120, 174), (-355, -140, 148), (-395, -150, 130)],          # west, to the rim
    [(-262, -104, 204), (-300, -150, 166), (-330, -200, 136), (-350, -250, 114), (-362, -300, 96)],  # north-west
]
MOUNTAIN_SLOPE = 1.12

# gentle hills: (x, z, height above the lowland, sigma)
HILLS = [
    (78, 138, 32, 34), (-46, 150, 30, 40), (-112, 176, 20, 36), (20, 220, 10, 30),          # Southridge
    (272, -252, 18, 44), (304, -150, 14, 40), (196, -262, 7, 30), (300, -330, 10, 40),      # Eastwood
    (196, -372, 9, 50), (108, -462, 10, 22),                                               # Bloomfield, Seawatch
    (-150, -380, 9, 40), (-270, -400, 14, 46), (-330, -360, 10, 36),                       # Whisperwood
    (-330, 130, 16, 40), (-120, 20, 6, 40), (-60, -10, 4, 30),                             # west of the farms
    (150, -90, 6, 30),
]
CAPITAL_POLY = P.CAPITAL_WALL
HARBOUR_POLY = [(-56, P.QUAY_Z), (134, P.QUAY_Z), (142, -262), (96, -258), (-30, -258), (-60, -268)]
BORDER_POLY = None      # filled in shape(): the land inside the Long Watch


def mountain(xs, zs):
    m = np.full(xs.shape, -1e9)
    warp_x = (fbm01(xs, zs, 70, 3, SEED + 31) - 0.5) * 34
    warp_z = (fbm01(xs, zs, 70, 3, SEED + 32) - 0.5) * 34
    px, pz = xs + 0.5 + warp_x, zs + 0.5 + warp_z
    for ridge in RIDGES:
        for i in range(len(ridge) - 1):
            a, b = ridge[i], ridge[i + 1]
            d, t = seg_dist(px, pz, a, b)
            h = a[2] + (b[2] - a[2]) * t
            m = np.maximum(m, h - MOUNTAIN_SLOPE * d)
    return m


def shape():
    g = Geo()
    # ---- outline
    body = raster(closed_smooth(P.OUTLINE))
    sd = sdist(body)
    coast = (fbm01(XI, ZI, 46, 3, SEED + 1) - 0.5) * 22 + (fbm01(XI, ZI, 13, 2, SEED + 2) - 0.5) * 7
    # the leaps and the reach keep their designed shape: less noise near them
    calm = np.zeros((SZ, SX))
    for (px, pz) in list(P.PADS.values()) + [(446, 300), (476, 320), (106, -488), (42, -486), (-318, -436), (320, 160), (322, 196),
                                               (166, 232), (198, 232), (106, 238), (78, 240)]:    # the last two: the Colosseum's rim
        calm = np.maximum(calm, 1 - smooth(np.hypot(XI - px, ZI - pz), 20, 60))
    for name, (kind, width, pts) in P.ROADS.items():                  # no cove bites a road off the island
        d, _, _ = line_field(P.catmull(pts, 4.0), reach=44)
        calm = np.maximum(calm, 1 - smooth(d, 12, 40))
    edge = sd + coast * (1 - 0.8 * calm)
    land = edge > 0
    bay = raster(closed_smooth(P.BAY[:8], 3)[:0] + P.BAY)            # the quay line stays straight
    bay_sd = sdist(bay)
    land |= bay & (ZI > -492)                                        # the bay's water lies on the island's rock
    # no loose crumbs: keep the largest piece
    from scipy import ndimage
    lab, n = ndimage.label(land)
    if n > 1:
        sizes = ndimage.sum(land, lab, range(1, n + 1))
        land = lab == (1 + int(np.argmax(sizes)))
    main = land.copy()
    # coves: narrow bites out of the rim, where a ridged noise runs across it (never near a leap or the bay)
    bite = (1 - np.abs(noise.fbm(XI, ZI, 64, 3, SEED + 40))) ** 5 * 34 * (1 - calm) * smooth(-bay_sd, 30, 60)
    land = (edge - bite > 0) | (bay & (ZI > -492))
    lab, n = ndimage.label(land)
    if n > 1:
        sizes = ndimage.sum(land, lab, range(1, n + 1))
        land = lab == (1 + int(np.argmax(sizes)))
    g.main = land.copy()
    # hanging pools under the rim, and the loose rocks
    g.shelf = np.zeros((SZ, SX), dtype=bool)
    g.shelves = {}
    for name, sh in P.SHELVES.items():
        m = raster(closed_smooth(sh["poly"], 3)) & ~land
        g.shelves[name] = m
        g.shelf |= m
    g.islet = np.zeros((SZ, SX), dtype=np.int16)
    for i, (name, ix, iz, ir, iy) in enumerate(P.ISLETS):
        d = np.hypot(XI - ix, ZI - iz) + (fbm01(XI, ZI, 7, 2, SEED + 50 + i) - 0.5) * ir * 0.7
        g.islet[(d < ir) & ~land & ~g.shelf] = i + 1
    land = land | g.shelf | (g.islet > 0)
    g.land = land
    g.ed = np.where(land, ndimage.distance_transform_edt(land), 0.0)    # distance to the rim, inside
    g.bay = bay & g.main
    g.bay_sd = bay_sd

    # ---- the lowland
    H = 68.0 + (fbm01(XI, ZI, 110, 3, SEED + 3) - 0.5) * 11 + (fbm01(XI, ZI, 26, 3, SEED + 4) - 0.5) * 3.6
    for (hx, hz, hh, hs) in HILLS:
        d2 = (XI - hx) ** 2 + (ZI - hz) ** 2
        rough = 1 + 0.35 * (fbm01(XI, ZI, 30, 3, SEED + 5) - 0.5)
        H = H + hh * np.exp(-d2 / (2.0 * hs * hs)) * rough
    # ---- Mount Skyreach
    m = mountain(XI, ZI)
    crag = (1 - np.abs(noise.fbm(XI, ZI, 26, 4, SEED + 6))) ** 2                       # ridged
    elev = np.clip((m - 80) / 110.0, 0, 1)
    m = m + (crag - 0.55) * 16 * elev + (fbm01(XI, ZI, 9, 2, SEED + 7) - 0.5) * 5 * elev
    k = 10.0                                                                           # smooth maximum
    H = np.log(np.exp(np.clip(H / k, None, 40)) + np.exp(np.clip(m / k, None, 40))) * k
    g.mountain = m

    # ---- the Borderlands: sunk and broken
    inside = [(P.WALL_X, 400), (P.WALL_X, P.WALL_Z), (700, P.WALL_Z), (700, 400)]
    border = raster(inside) & land
    g.border = border
    g.heath = border & (XI > P.LAST_X + 14)                 # beyond the Last Gate: the reach, where grass grows again
    bsd = sdist(raster(inside))
    sink = smooth(bsd, 0, 14)
    # long low swells, no pocks: the waste's own marks (the ring, the ribs, the sinkhole, the spires) are built
    H = H - 3.0 * sink + sink * ((1 - np.abs(noise.fbm(XI, ZI, 44, 2, SEED + 8))) - 0.6) * 3.4
    g.border_sd = bsd

    # ---- plates: the capital's terrace and the harbour's flat
    cap = sdist(raster(closed_smooth(CAPITAL_POLY, 3)))
    w = smooth(cap, -16, 0)
    H = H * (1 - w) + P.TOWN_Y * w
    g.capital_sd = cap
    har = sdist(raster(HARBOUR_POLY))
    w = smooth(har, -4, 0)
    # (round islewalk) west of the fish hall the flat met the hill toward Gullrest in a bank four blocks wide, a
    # staircase of grass and stone faces; there the ground now rises from the quay's level over sixteen blocks
    west = (1 - smooth(XI, -52, -40)) * (1 - smooth(ZI, -272, -262))
    w = np.maximum(w, smooth(har, -16, 0) * west)
    H = H * (1 - w) + P.HARBOUR_Y * w
    g.harbour_sd = har
    for (name, px, pz, pr, py, ps) in P.PLATES:
        if name in ("harbour", "capital"):
            continue
        d = np.hypot(XI - px, ZI - pz)
        if name == "tarn_shelf":                # a rock shelf: its edge is ragged, and it falls in ledges, not in one wall
            d = d + (fbm01(XI, ZI, 7, 3, SEED + 71) - 0.5) * 7
            w = 1 - smooth(d, pr, pr + 11)
            steps = 4.0
            f = w * steps
            k = np.floor(f)
            w = (k + smooth(f - k, 0.55 + (fbm01(XI, ZI, 5, 2, SEED + 72) - 0.5) * 0.3, 1.0)) / steps
            H = np.where(H < py, H * (1 - w) + py * w, H * (1 - w * 0.6) + py * w * 0.6)
            continue
        w = (1 - smooth(d, pr, pr + {"clucksworth": 36, "timber": 34}.get(name, 18))) * ps
        H = H * (1 - w) + py * w
    # the leaps: a level head of rock at each pad, a little above the land behind
    for name, (px, pz) in P.PADS.items():
        w = 1 - smooth(np.hypot(XI - px, ZI - pz), 9, 26)
        H = H * (1 - w) + LEAP_Y[name] * w
    # the reach falls to the Veil Quay's level
    reach = smooth(XI, 366, 466) * smooth(ZI, 238, 262)
    H = H * (1 - reach) + (P.VEIL_QUAY_LANDING[1] + 0.2) * reach
    g.reach = reach

    # ---- the shore of the bay: a beach, except along the quay
    shore = (-bay_sd)                                                   # distance to the bay, outside it
    # the quay's rows keep the plate's level, the row over the bay's line only along the quay wall (round islewalk:
    # beyond the wall's ends that row stood a block proud of the beach, a ridge at the fish jetty and the boathouse)
    quay = ((ZI >= P.QUAY_Z + 1) & (XI >= -50) & (XI <= 132)) | ((ZI >= P.QUAY_Z - 1) & (XI >= -44) & (XI <= 126))
    w = (1 - smooth(shore, 1, 15)) * (~quay)
    H = np.where(bay_sd < 0, H * (1 - w) + (SEA + 0.6) * w, H)

    # ---- water: bay, lakes, rivers
    water = np.full((SZ, SX), -999, dtype=np.int32)
    bed = np.zeros((SZ, SX))
    inbay = g.bay
    water[inbay] = SEA
    depth = np.clip(bay_sd / 5.0, 0, 1) * 9 + 2.2 + (fbm01(XI, ZI, 21, 2, SEED + 9) - 0.5) * 3
    lane = np.abs(XI - P.LANE_X) < 12                                    # dredged for the cog
    depth = np.where(lane & inbay & (bay_sd > 6), np.maximum(depth, 9), depth)
    bed = np.where(inbay, SEA - depth, bed)
    for (lx, lz, lr, ly) in (P.TARN, P.MERE, P.SPRING):
        d = np.hypot(XI - lx, ZI - lz) + (fbm01(XI, ZI, 9, 2, SEED + 10 + lr) - 0.5) * lr * 0.5
        lake = d < lr
        ring = smooth(d, lr, lr + 12)                                   # a hollow where the land is higher,
        up = smooth(d, lr + 2, lr + 44)                                 # a long gentle rise where it is lower
        H = np.where(H >= ly + 1.2, np.where(d < lr + 12, (ly + 1.2) * (1 - ring) + H * ring, H),
                     (ly + 1.2) * (1 - up) + H * up)
        water[lake & land] = ly
        # a wading shelf round the rim (one deep, two or three wide), then the bowl
        bed = np.where(lake, ly - 1.0 - 4.0 * np.clip((lr - d - 2.6) / (lr * 0.6), 0, 1), bed)
    g.rivers = {}
    river_d = np.full((SZ, SX), 1e9)
    for name, rv in P.RIVERS.items():
        pts = P.catmull([(x, z, y) for x, z, y in rv["pts"]], 1.0)
        raw = rv["pts"]
        # the water level between two given points is the upstream point's: a fall where the next point is passed
        seg = 0
        levels = []
        for p in pts:
            if seg + 1 < len(raw) and _passed(p, raw[seg], raw[seg + 1]):
                seg += 1
            levels.append(raw[min(seg, len(raw) - 1)][2])
        d, idx, _ = line_field([(p[0], p[1]) for p in pts], reach=30)
        lev = np.array(levels, dtype=np.float64)[np.clip(idx, 0, len(levels) - 1)]
        half = rv["width"] / 2.0 + (fbm01(XI, ZI, 11, 2, SEED + 12) - 0.5) * 1.6
        wet = (d < half) & g.main & ~inbay
        # banks and the valley: the ground meets the water one above it, then rises to the land's own height
        t = smooth(d, half + 1.5, half + 13)
        near = d < half + 13
        # beside a fall the banks do not jump with the water: they step down over a few cells, raggedly
        soft = ndimage.uniform_filter(lev, size=9, mode="nearest")
        jag = (fbm01(XI, ZI, 4, 2, SEED + 13) - 0.5) * 5
        levb = np.where(np.abs(soft - lev) > 0.4, np.clip(soft + jag, np.minimum(lev, soft), np.maximum(lev, soft)), lev)
        bank = (levb + 1.3) * (1 - t) + H * t                      # a valley where the land is higher,
        H = np.where(near & ~inbay, np.where(H > levb + 1.3, bank, np.maximum(H, bank)), H)  # a levee where lower
        newer = wet & ((water < -900) | (lev < water))
        water[newer] = lev[newer].astype(np.int32)
        bed = np.where(newer, lev - 1.0 - 1.2 * np.clip(1 - d / np.maximum(half, 0.1), 0, 1), bed)
        river_d = np.minimum(river_d, d - half)
        g.rivers[name] = dict(points=pts, levels=levels, width=rv["width"])
    g.river_d = river_d

    # ---- the land never dips under the bay's level away from water
    H = np.where(land & (water < -900) & (g.reach < 0.02), np.maximum(H, SEA + 1.2), H)
    # ---- the hanging pools: a rock bowl, its rim a block over the water
    for name, sh in P.SHELVES.items():
        m = g.shelves[name]
        wy = sh["water"]
        rim = g.ed < 2.6 + (fbm01(XI, ZI, 5, 2, SEED + 60) - 0.5) * 1.6
        H = np.where(m, np.where(rim, wy + 1.0 + fbm01(XI, ZI, 4, 2, SEED + 61) * 1.8, wy - 1.0), H)
        pool = m & ~rim
        water[m] = -999
        water[pool] = wy
        bed = np.where(pool, wy - 1.4 - 2.6 * smooth(g.ed, 3, 9), bed)
    # ---- the loose rocks: a small crown each
    for i, (name, ix, iz, ir, iy) in enumerate(P.ISLETS):
        m = g.islet == i + 1
        d = np.hypot(XI - ix, ZI - iz)
        H = np.where(m, iy + 2.2 * (1 - (d / ir) ** 2) + (fbm01(XI, ZI, 5, 2, SEED + 62) - 0.5) * 2.0, H)
    g.water = water
    g.bed = bed
    g.Hf = H
    g.use = np.zeros((SZ, SX), dtype=np.uint8)
    g.use[water > -900] = WATER
    g.h2 = None
    g.roads = {}
    return g


LEAP_Y = {"mining": 80, "farming": 72, "fishing": 76, "forage": 82}


def _passed(p, a, b):
    """True when point p has gone past b on the way from a."""
    vx, vz = b[0] - a[0], b[1] - a[1]
    return (p[0] - b[0]) * vx + (p[1] - b[1]) * vz >= -0.5


# roads that end at one of Lullvane's gates: which end
PINNED = {"high_street": ("end",), "gate_road": ("start",), "farm_road": ("start",), "timber_road": ("start",)}
# paths that must arrive at a built height: name -> (which end, the ground block there)
PINNED_AT = {"summit_path": ("end", 203), "shore_walk": ("end", 74)}      # 74: the Seawatch Light's apron (shore.py)


def lay_roads(g):
    """Grade every road: heights in half blocks, at most half a block per block; lays them into the ground."""
    H = g.Hf
    h2 = np.full((SZ, SX), -1, dtype=np.int32)             # road surface in half blocks (-1: no road)
    g.road_e = np.ones((SZ, SX))                           # 0 on a road's centre line, 1 at its edge
    order = ["shrine_path", "hermit_path", "greenwell_path", "sedge_path", "windmill_path", "mill_lane", "headframe_path", "camp_path", "altar_path", "sink_path", "kings_road", "mere_path", "cape_path", "whisper_path", "valley_path", "summit_path",
             "south_ring", "bloom_path", "bloomfield_way", "shore_walk", "fish_road", "border_road", "timber_road", "farm_road",
             "mine_road", "gate_road", "high_street"]
    for name in order:
        kind, width, raw = P.ROADS[name]
        pts = P.catmull(raw, 1.0)
        ys = np.array([H[int(round(p[1])) - Z0, int(round(p[0])) - X0] for p in pts])
        wide = ndimage.maximum_filter(g.water, size=2 * int(np.ceil(width / 2.0)) + 1)   # water under any lane
        wet = np.array([wide[int(round(p[1])) - Z0, int(round(p[0])) - X0] for p in pts])
        lift = 3.6 if kind in ("main", "street") else 2.6               # a stone bridge is humped
        ys = np.where(wet > -900, wet + lift, ys)                       # a bridge's deck clears the water
        k = 9 if kind != "path" else 5
        pad = np.concatenate([np.full(k, ys[0]), ys, np.full(k, ys[-1])])
        ys = np.convolve(pad, np.ones(2 * k + 1) / (2 * k + 1), mode="valid")
        ys = np.where(wet > -900, np.maximum(ys, wet + lift - 0.1), ys)
        grade = 0.5 if kind in ("main", "street") else 1.0
        for i in range(1, len(ys)):                                     # limit the slope, both ways
            ys[i] = min(max(ys[i], ys[i - 1] - grade), ys[i - 1] + grade)
        for i in range(len(ys) - 2, -1, -1):
            ys[i] = min(max(ys[i], ys[i + 1] - grade), ys[i + 1] + grade)
        need = np.where(wet > -900, wet + lift - 0.1, -1e9)             # the deck keeps its height over the water;
        ys = np.maximum(ys, need)                                       # the road climbs to it on ramps
        for i in range(1, len(ys)):
            ys[i] = max(ys[i], ys[i - 1] - grade)
        for i in range(len(ys) - 2, -1, -1):
            ys[i] = max(ys[i], ys[i + 1] - grade)
        for end in PINNED.get(name, ()):                                # a gate's sill is where the road must arrive:
            ys[0 if end == "start" else -1] = P.TOWN_Y                  # the road rises to it on a ramp
            for i, p in enumerate(pts):                                 # and it is up before the gate's apron
                if g.capital_sd[int(round(p[1])) - Z0, int(round(p[0])) - X0] > -3.6:
                    ys[i] = P.TOWN_Y
        if name in PINNED_AT:
            ys[0 if PINNED_AT[name][0] == "start" else -1] = PINNED_AT[name][1]
        if name in PINNED or name in PINNED_AT:
            for i in range(1, len(ys)):
                ys[i] = max(ys[i], ys[i - 1] - grade)
            for i in range(len(ys) - 2, -1, -1):
                ys[i] = max(ys[i], ys[i + 1] - grade)
        q = np.round(ys * 2).astype(np.int32) if kind in ("main", "street") else np.round(ys).astype(np.int32) * 2
        d, idx, _ = line_field([(p[0], p[1]) for p in pts], reach=14)
        rh = q[np.clip(idx, 0, len(q) - 1)]
        half = width / 2.0
        on = (d <= half) & g.land
        code = ROAD_KIND[kind]
        bridge = on & (g.water > -900)
        dry = on & ~bridge
        h2[on] = rh[on]
        g.road_e[on] = np.clip(d[on] / half, 0, 1)
        g.use[dry] = code
        g.use[bridge] = BRIDGE
        # the ground under and beside the road follows it
        sh = 4.0 if kind != "path" else 2.5
        t = smooth(d, half, half + sh)
        near = (d < half + sh) & (g.water < -900) & g.land
        H[:] = np.where(near, (rh / 2.0) * (1 - t) + H * t, H)
        g.roads[name] = dict(kind=kind, width=width, points=pts, h2=q)
    g.h2 = h2
    settle_roads(g)
    return g


def _nb(a, fill):
    """The four neighbours of every cell of a (z, x) field, as a (4, SZ, SX) stack."""
    p = np.pad(a, 1, constant_values=fill)
    return np.stack([p[1:-1, 2:], p[1:-1, :-2], p[2:, 1:-1], p[:-2, 1:-1]])


def settle_roads(g):
    """Where ways meet they meet level. Roads were graded one by one, so at a junction (and where two bends of a
    path touch) neighbouring cells can stand apart. Roads and streets: never more than half a block between
    neighbours (the lower one comes up). Paths: never more than one block to a road beside them (the path
    gives way, up or down) and to each other (the lower comes up). Bridges stay as they are. The ground beside
    a changed cell moves with it."""
    h = g.h2.astype(np.int32)
    before = h.copy()
    on = h >= 0
    soft = on & (g.use == PATH)
    fixed = on & (g.use == BRIDGE)
    hard = on & ~soft
    BIG = 10 ** 6
    for _ in range(60):                                                  # roads among themselves
        top = _nb(np.where(hard, h, -BIG), -BIG).max(axis=0)
        m = hard & ~fixed & (h < top - 1)
        if not m.any():
            break
        h[m] = (top - 1)[m]
    up = np.where(hard, h, BIG).astype(np.int64)                         # paths between the roads they touch
    lo = np.where(hard, h, -BIG).astype(np.int64)
    for _ in range(80):
        u2 = np.minimum(up, _nb(np.where(on, up, BIG), BIG).min(axis=0) + 2)
        l2 = np.maximum(lo, _nb(np.where(on, lo, -BIG), -BIG).max(axis=0) - 2)
        u2, l2 = np.where(soft, u2, up), np.where(soft, l2, lo)
        if (u2 == up).all() and (l2 == lo).all():
            break
        up, lo = u2, l2
    upe = np.where(up < BIG // 2, up - (up % 2), up)                     # a path stands on whole blocks
    loe = np.where(lo > -BIG // 2, lo + (lo % 2), lo)
    h = np.where(soft, np.clip(h, np.minimum(loe, upe), upe), h).astype(np.int32)
    for _ in range(80):                                                  # paths among themselves
        top = _nb(np.where(soft, h, -BIG), -BIG).max(axis=0)
        want = np.minimum(top - 2, upe)
        m = soft & (h < want)
        if not m.any():
            break
        h[m] = want[m]
    h = np.where(soft, h - (h % 2), h).astype(np.int32)
    g.h2 = np.where(on, h, g.h2)
    delta = np.where(on, (h - before) / 2.0, 0.0)
    g.roads_settled = int((delta != 0).sum())
    if g.roads_settled:
        rise = ndimage.grey_dilation(np.maximum(delta, 0), size=(7, 7))
        fall = ndimage.grey_erosion(np.minimum(delta, 0), size=(7, 7))
        d = ndimage.distance_transform_edt(delta == 0)
        wgt = np.clip(1.0 - d / 4.0, 0, 1)
        beside = ~on & g.land & (g.water < -900)
        g.Hf[:] = np.where(beside, g.Hf + (rise + fall) * wgt, g.Hf)
        g.Hf[:] = np.where(on & (delta != 0), g.h2 / 2.0, g.Hf)


# ---------------------------------------------------------------------------------------------- foot paths
# lay_roads grades the foot paths with the roads, before the districts shape their ground: a knoll raised round the
# windmill or the light afterwards left its path in a trench. So the paths are graded again on the ground the
# districts leave (isle.build: grade_paths between districts.plan and finish), trunks before the paths that leave
# them. A path then follows the ground in whole blocks, and every step is a row of stairs straight across the way:
# where a stretch runs along x its steps stand on lines of one x (along z on lines of one z), so a slanting path
# climbs in clean flights too, and wherever it turns from the one to the other, meets a way or ends it lies level.
PATH_ORDER = ["shore_walk", "bloom_path", "bloomfield_way", "summit_path", "valley_path", "whisper_path",
              "cape_path", "hermit_path", "shrine_path", "mere_path", "windmill_path", "greenwell_path", "sedge_path",
              "headframe_path", "camp_path", "altar_path", "sink_path"]
STEP_COST = 0.45          # a step, against a block of cut or fill under one point of the line
FLIGHT_COST = 0.2         # a step right after another (a flight) costs a little more than one after a tread
TURN_GAP = 4              # no step down within this many points of a step up, and back (no hump, no pit)
SHOULDER = 4.0            # the ground beside a path comes to it over this many blocks, the first one level


def _path_axes(pts, hold=1.35, least=7):
    """For each point of a centre line: the axis its steps stand across (0: the way runs along x, a step is a line
    of one x; 1: along z) and its region (a run of one axis and one sense). A short wiggle joins the run before."""
    p = np.array([(q[0], q[1]) for q in pts], np.float64)
    n = len(p)
    ii = np.arange(n)
    t = p[np.minimum(ii + 3, n - 1)] - p[np.maximum(ii - 3, 0)]
    head = t[:min(n, 6)].sum(axis=0)
    cur = 0 if abs(head[0]) >= abs(head[1]) else 1
    ax = np.zeros(n, np.int8)
    for i in range(n):
        tx, tz = abs(t[i, 0]), abs(t[i, 1])
        if cur == 0 and tz > tx * hold:
            cur = 1
        elif cur == 1 and tx > tz * hold:
            cur = 0
        ax[i] = cur
    key = ax * 2 + (t[ii, ax] >= 0)
    runs = []
    s = 0
    for i in range(1, n + 1):
        if i == n or key[i] != key[s]:
            runs.append([s, i, int(key[s])])
            s = i
    while len(runs) > 1:
        short = [k for k, r in enumerate(runs) if r[1] - r[0] < least]
        if not short:
            break
        k = short[0]
        if k > 0:
            runs[k - 1][1] = runs[k][1]
        else:
            runs[1][0] = runs[0][0]
        runs.pop(k)
        merged = [runs[0]]
        for r in runs[1:]:
            if r[2] == merged[-1][2]:
                merged[-1][1] = r[1]
            else:
                merged.append(r)
        runs = merged
    region = np.zeros(n, np.int32)
    for k, (a, b, kk) in enumerate(runs):
        region[a:b] = k
        ax[a:b] = kk // 2
    return ax, region


def _grade(T, fixed, can, gap=TURN_GAP):
    """Whole-block heights along a centre line, as near the ground T as the steps allow: at most one block between
    two points, a step only where `can` allows it, no step down within `gap` points of a step up (and back), a
    height wherever `fixed` gives one (else -1e9). None when that cannot be met."""
    n = len(T)
    fx = fixed > -1e8
    lo = int(np.floor(min(T.min(), fixed[fx].min() if fx.any() else 1e9))) - 8
    hi = int(np.ceil(max(T.max(), fixed[fx].max() if fx.any() else -1e9))) + 8
    qs = np.arange(lo, hi + 1)
    Q, G, INF = len(qs), gap + 1, 1e18
    C = np.full((3, G, Q), INF)                     # (the last step: 0 none, 1 up, 2 down; points since; height)
    C[0, gap] = np.abs(qs - T[0])
    if fx[0]:
        C[:, :, qs != int(round(fixed[0]))] = INF
    back = np.zeros((n, 3, G, Q), np.int16)
    for i in range(1, n):
        N = np.full((3, G, Q), INF)
        B = np.zeros((3, G, Q), np.int16)
        for d in range(3):
            for k in range(G):
                nk = min(k + 1, gap)
                better = C[d, k] < N[d, nk]
                N[d, nk] = np.where(better, C[d, k], N[d, nk])
                B[d, nk] = np.where(better, (d * G + k) * 3, B[d, nk])
        if can[i]:
            for move in (1, 2):
                for d in range(3):
                    for k in range(G):
                        if d not in (0, move) and k < gap:
                            continue
                        v = C[d, k]
                        src = np.concatenate([[INF], v[:-1]]) if move == 1 else np.concatenate([v[1:], [INF]])
                        cost = src + STEP_COST + (FLIGHT_COST if (d == move and k <= 1) else 0.0)
                        better = cost < N[move, 0]
                        N[move, 0] = np.where(better, cost, N[move, 0])
                        B[move, 0] = np.where(better, (d * G + k) * 3 + move, B[move, 0])
        N += np.abs(qs - T[i])[None, None, :]
        if fx[i]:
            N[:, :, qs != int(round(fixed[i]))] = INF
        C, back[i] = N, B
    d, k, qi = np.unravel_index(int(np.argmin(C)), C.shape)
    if C[d, k, qi] >= INF / 2:
        return None
    q = np.zeros(n, np.int32)
    for i in range(n - 1, -1, -1):
        q[i] = lo + qi
        if i == 0:
            break
        code = int(back[i, d, k, qi])
        move, prev = code % 3, code // 3
        d, k = prev // G, prev % G
        qi += -1 if move == 1 else (1 if move == 2 else 0)
    return q


def _meet(hs, t):
    """The whole-block height for a row of path that touches way cells of the half-block heights hs (h2 values):
    the least worst step to any of them (half a block is no step), then the least in all, then nearest the ground t."""
    best = None
    for q in range(min(hs) // 2 - 1, (max(hs) + 1) // 2 + 2):
        dd = [abs(2 * q - v) for v in hs]
        key = (max(max(x - 1, 0) for x in dd), sum(dd), abs(q - t))
        if best is None or key < best[0]:
            best = (key, q)
    return best[1]


def _decks(g):
    """A footbridge's deck lies level from bank to bank (bridges.timber lays its planks at the heights of the bridge's
    middle row): its cells take one height, two over the water, and the path keeps it to a landing past either end.
    Returns (z, x1, x2, height, road) per footbridge."""
    out = []
    for spec in P.BRIDGES:
        r = g.roads.get(spec["road"])
        if r is None or r["kind"] != "path":
            continue
        z0 = spec["z"]
        hw = int(math.floor(r["width"] / 2.0 + 1e-6))
        pts = np.array([(p[0], p[1]) for p in r["points"]])
        on = np.abs(pts[:, 1] - z0) < 0.6
        if not on.any():
            continue
        xs = np.round(pts[on, 0]).astype(int)
        wet = [x for x in range(int(xs.min()), int(xs.max()) + 1)
               if any(g.use[z0 + j - Z0, x - X0] == BRIDGE for j in range(-hw, hw + 1))]
        if not wet:
            continue
        x1 = x2 = wet[len(wet) // 2]
        while x1 - 1 in wet:
            x1 -= 1
        while x2 + 1 in wet:
            x2 += 1
        cells = [(z0 + j - Z0, x - X0) for x in range(x1, x2 + 1) for j in range(-hw, hw + 1)
                 if g.use[z0 + j - Z0, x - X0] == BRIDGE and g.h2[z0 + j - Z0, x - X0] >= 0]
        if not cells:
            continue
        top = max(level + 2 for level in (int(g.water[c]) for c in cells))
        D = max(top, min(int(g.h2[c]) for c in cells) // 2)
        for c in cells:
            g.h2[c] = 2 * D
        out.append((z0, x1, x2, D, spec["road"]))
    return out


def grade_paths(g, log=print):
    """The foot paths graded again on the ground the districts left (see the note over PATH_ORDER). Sets h2 on the
    paths' cells, brings the free ground beside them to them, and leaves per cell the axis its steps stand across
    (g.path_axis, for fill.steps) and which path it is (g.path_id, an index into g.path_names)."""
    names = [n for n in PATH_ORDER if n in g.roads] + sorted(n for n, r in g.roads.items()
                                                             if r["kind"] == "path" and n not in PATH_ORDER)
    g.path_names = names
    g.decks = _decks(g)
    done = (g.h2 >= 0) & (g.use != PATH)                                 # roads, streets, bridges: they stay
    isplot = np.isin(g.use, (SITE, YARD, FIELD))                         # the plots a path may end at
    g.path_axis = np.full((SZ, SX), -1, np.int8)
    g.path_id = np.full((SZ, SX), -1, np.int8)
    lines = {n: (np.array([(p[0], p[1]) for p in r["points"]], np.float64), r["width"] / 2.0)
             for n, r in g.roads.items()}
    relaxed = []
    for pid, name in enumerate(names):
        r = g.roads[name]
        pts = [(p[0], p[1]) for p in r["points"]]
        n = len(pts)
        half = r["width"] / 2.0
        P2 = np.array(pts, np.float64)
        d, _, val = line_field(pts, values=np.arange(n, dtype=np.float64), reach=int(half + SHOULDER) + 3)
        own = (d <= half) & (g.use == PATH) & (g.h2 >= 0) & ~done & g.land
        band = (d <= half + SHOULDER) & g.land
        near = np.clip(np.round(val), 0, n - 1).astype(np.int32)
        ax, region = _path_axes(pts)
        station = np.round(np.where(ax == 0, P2[:, 0], P2[:, 1])).astype(np.int64)
        pz, px = np.round(P2[:, 1]).astype(int) - Z0, np.round(P2[:, 0]).astype(int) - X0
        # the ground along the line: the mean of the path's own cells nearest each point, a little smoothed
        T = g.Hf[pz, px].astype(np.float64)
        zz, xx = np.nonzero(own)
        if len(zz):
            k = near[zz, xx]
            s, c = np.bincount(k, weights=g.Hf[zz, xx], minlength=n), np.bincount(k, minlength=n)
            T = np.where(c > 0, s / np.maximum(c, 1), T)
        T = np.convolve(np.concatenate([np.full(2, T[0]), T, np.full(2, T[-1])]), np.ones(5) / 5.0, mode="valid")
        fixed = np.full(n, -1e9)
        L = int(math.ceil(half)) + 1
        # each point's row: the path's own cells on its line, the cells a step there runs across
        zo, xo = np.nonzero(own)
        io = near[zo, xo]
        so = np.where(ax[io] == 0, xo + X0, zo + Z0)
        rows = {}
        for iz, ix, i, s_ in zip(zo.tolist(), xo.tolist(), io.tolist(), so.tolist()):
            rows.setdefault((int(region[i]), int(s_)), []).append((iz, ix))

        def touching(i, what):
            """The cells of `what` beside point i's row (face to face)."""
            out = []
            for (iz, ix) in rows.get((int(region[i]), int(station[i])), ()):
                for (dz, dx) in ((0, 1), (0, -1), (1, 0), (-1, 0)):
                    qz, qx = iz + dz, ix + dx
                    if 0 <= qz < SZ and 0 <= qx < SX and what[qz, qx] and not own[qz, qx]:
                        out.append((qz, qx))
            return out
        # a bridge's deck keeps its height, from the landing before it to the landing after it
        for (bz0, bx1, bx2, bD, broad) in getattr(g, "decks", ()):
            if broad != name:
                continue
            for i in range(n):
                if abs(P2[i, 1] - bz0) < 0.6 and bx1 - 2 <= int(round(P2[i, 0])) <= bx2 + 2:
                    fixed[i] = bD
        wet = g.use[pz, px] == BRIDGE
        if wet.any():
            wi = np.nonzero(wet)[0]
            for i in range(n):
                j = wi[np.argmin(np.abs(wi - i))]
                if abs(j - i) <= 2 and fixed[i] < -1e8:
                    fixed[i] = int(g.h2[pz[j], px[j]]) // 2
        # where a row of the path meets a way already settled (a road it leaves, a path it joins), it meets it level:
        # within half a block of every cell of that way it touches, as near as the way allows
        for i in range(n):
            if fixed[i] > -1e8:
                continue
            hs = [int(g.h2[qz, qx]) for (qz, qx) in touching(i, done)]
            if hs:
                fixed[i] = _meet(hs, T[i])
        # an end: as pinned, else as the way it meets, else as the plot it comes to, else as the ground left it
        for i in (0, n - 1):
            pin = PINNED_AT.get(name)
            if pin is not None and (i == 0) == (pin[0] == "start"):
                fixed[i] = pin[1]
                continue
            if fixed[i] > -1e8:
                continue
            ends = range(0, L + 3) if i == 0 else range(n - L - 2, n)
            if any(fixed[j] > -1e8 for j in ends if 0 <= j < n):           # its rows meet a way already
                continue
            R = int(math.ceil(half + 2))
            hs = []
            for dz in range(-R, R + 1):
                for dx in range(-R, R + 1):
                    iz, ix = pz[i] + dz, px[i] + dx
                    if 0 <= iz < SZ and 0 <= ix < SX and done[iz, ix] and math.hypot(dx, dz) <= half + 2:
                        hs.append(int(g.h2[iz, ix]))
            if hs:
                fixed[i] = _meet(hs, T[i])
                continue
            plot = touching(i, isplot) or [(pz[i] + dz, px[i] + dx) for dz in range(-R, R + 1) for dx in range(-R, R + 1)
                                           if 0 <= pz[i] + dz < SZ and 0 <= px[i] + dx < SX and
                                           isplot[pz[i] + dz, px[i] + dx] and math.hypot(dx, dz) <= half + 2]
            if plot:
                fixed[i] = int(round(float(np.median([g.Hf[qz, qx] for (qz, qx) in plot]))))
                continue
            hf, h2e = float(g.Hf[pz[i], px[i]]), int(g.h2[pz[i], px[i]])
            fixed[i] = h2e // 2 if (h2e >= 0 and abs(hf - h2e / 2.0) <= 1.5) else int(round(hf))
        # where no step may come: between points of one station, near the ends, a turn, beside another way
        can = np.ones(n, bool)
        can[0] = False
        can[1:] = (station[1:] != station[:-1]) & (region[1:] == region[:-1])
        can[:L + 3] = False
        can[n - L - 2:] = False
        for i in range(1, n):
            if region[i] != region[i - 1]:
                can[max(i - L, 0):i + L + 1] = False
        for other, (line, oh) in lines.items():
            if other == name:
                continue
            dd = np.sqrt(((P2[:, None, :] - line[None, :, :]) ** 2).sum(axis=2)).min(axis=1)
            can &= dd > half + oh + 1.5
        # two fixed heights too close for the steps between them: those steps may come wherever the line changes
        fx = np.nonzero(fixed > -1e8)[0]
        for a_, b_ in zip(fx[:-1], fx[1:]):
            need = abs(int(fixed[b_]) - int(fixed[a_]))
            if need and int(can[a_ + 1:b_ + 1].sum()) < need:
                seg = np.arange(a_ + 1, b_ + 1)
                ok = seg[(station[seg] != station[seg - 1]) & (region[seg] == region[seg - 1])]
                can[ok if len(ok) >= need else seg] = True
        q = _grade(T, fixed, can)
        if q is None:                                                    # too steep for its landings: steps anywhere
            relaxed.append(name)
            can2 = np.ones(n, bool)
            can2[0] = False
            q = _grade(T, fixed, can2)
        if q is None:
            q = np.round(T).astype(np.int32)
        # the cells: a cell takes the height of the point of its region that stands on its own line (its x where the
        # region runs along x), so each step is a straight row across the way
        lookup = {}
        for i in range(n):
            lookup.setdefault((int(region[i]), int(station[i])), []).append(i)
        bz, bx = np.nonzero(band)
        i0 = near[bz, bx]
        F = q[i0].astype(np.float64)
        cc = np.where(ax[i0] == 0, bx + X0, bz + Z0)
        for m in range(len(bz)):
            reg, c, i = int(region[i0[m]]), int(cc[m]), int(i0[m])
            lst = [j for j in lookup.get((reg, c), ()) if abs(j - i) <= 8]
            if lst:
                F[m] = q[min(lst, key=lambda j: abs(j - i))]
                continue
            # no point stands on this cell's line (the points lie more than a block apart where the way runs
            # aslant): the higher of the lines on either side, the same for every cell of the line
            for k in (1, 2):
                lst = [j for s in (c - k, c + k) for j in lookup.get((reg, s), ()) if abs(j - i) <= 8]
                if lst:
                    F[m] = max(q[j] for j in lst)
                    break
        o = own[bz, bx]
        g.h2[bz[o], bx[o]] = (2 * F[o]).astype(np.int32)
        g.Hf[bz[o], bx[o]] = F[o]
        g.path_axis[bz[o], bx[o]] = ax[i0[o]]
        g.path_id[bz[o], bx[o]] = pid
        free = (g.use[bz, bx] == FREE) & (g.water[bz, bx] < -900) & ~o
        t = smooth(d[bz, bx], half + 0.5, half + SHOULDER)
        g.Hf[bz[free], bx[free]] = F[free] * (1 - t[free]) + g.Hf[bz[free], bx[free]] * t[free]
        done |= own
        r["h2"] = 2 * q
    if relaxed:
        log("paths graded with steps at the turns (too steep for a landing): %s" % ", ".join(relaxed))
    return g


def finish(g):
    """Integer heights. Call after the districts have levelled their plots."""
    H = np.floor(g.Hf + 0.5).astype(np.int32)
    road = g.h2 >= 0
    H = np.where(road, g.h2 // 2, H)
    wet = g.water > -900
    bedi = np.floor(g.bed).astype(np.int32)
    H = np.where(wet & (g.use != BRIDGE), np.minimum(bedi, g.water - 1), H)
    H = np.where(wet & (g.use == BRIDGE), np.minimum(bedi, g.water - 1), H)
    # water is held: every dry cell that touches water stands at least as high as that water's top block, and the
    # ground two and three cells out steps down from it: a rock lip beside every fall, never an open side of water
    dry = ~wet & g.land
    g.held = {}
    for size, drop in ((3, 0), (5, 3), (7, 8)):
        lv = ndimage.maximum_filter(g.water, size=size, mode="nearest")
        up = dry & (lv > -900) & (H < lv - drop) & (~road | (size == 3))
        g.held[size] = np.argwhere(up)
        H = np.where(up, lv - drop, H)
        g.Hf = np.where(up, np.maximum(g.Hf, lv - drop), g.Hf)
    # the shore: stretches of open bank lie level with the water (a shelf of gravel and mud to wade in from), the
    # rest stands one above it as a low lip. Never beside a fall, never within two cells of anything built or paved.
    was = np.where(wet, g.water, 9999)
    calm = ndimage.minimum_filter(was, size=7, mode="nearest") == ndimage.maximum_filter(g.water, size=7, mode="nearest")
    clear = ndimage.minimum_filter(((g.use == FREE) | wet).astype(np.uint8), size=5, mode="nearest") > 0
    stretch = fbm01(XI, ZI, 13, 2, SEED + 90)
    sea = ndimage.maximum_filter(g.bay.astype(np.uint8), size=5, mode="nearest") > 0
    shelf = np.zeros(H.shape, dtype=bool)
    for size, more in ((3, 0.0), (5, 0.13)):
        lv = ndimage.maximum_filter(g.water, size=size, mode="nearest")
        m = dry & (g.use == FREE) & clear & calm & (lv > -900) & (H == lv + 1) & (stretch > np.where(sea, 0.24, 0.43) + more)
        if size == 5:
            m &= ndimage.maximum_filter(shelf.astype(np.uint8), size=3, mode="nearest") > 0
        H = np.where(m, lv, H)
        g.Hf = np.where(m, np.minimum(g.Hf, lv + 0.3), g.Hf)
        shelf |= m
    g.shelf = shelf
    g.H = H
    g.half = road & (g.h2 % 2 == 1) & (g.use != BRIDGE)                 # a slab lies on the ground block
    return g
