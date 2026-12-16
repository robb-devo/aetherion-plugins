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
    quay = (ZI >= P.QUAY_Z - 1) & (XI >= -50) & (XI <= 132)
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
PINNED_AT = {"summit_path": ("end", 203)}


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
