"""The Fishing Isle (Skywater): a crater lake that hangs in the sky, generated from code.

  python isle.py <out dir> [--export]     writes <out dir>/dump (blocks + palette + marks), decor.json, isle.json

You land on the south rim (the pad's side) in the harbour town. The lake lies in the bowl in front of you and gets
deeper and darker towards its middle, where it pours through a hole in the isle (the Sky Eye) and falls into a
hanging pool under it. You fish your way out across the water: the harbour basin, the reed belt, the open lake,
the deep, the Eye; tarns lie up on the rim's crags. Design and decisions: docs/fishing/DESIGN.md.

Coordinates are the main world's. North is -z. The pad's rider comes in from the south.
"""
import json
import math
import os
import sys

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
import fishkit as fk  # noqa: E402  (puts the toolkits on the path, this folder first)
import decor  # noqa: E402
import noise  # noqa: E402
from world import World  # noqa: E402


def mix_set(w, x, y, z, mix):
    """One block of a Mix, in world space."""
    w.set(x, y, z, mix.at(x, y, z))

# ---------------------------------------------------------------------------------------------- frame
# The swap box: chunk-aligned, covers the old Eldervale footprint (x -572..-212, z -1056..-706).
X0, Z0, SX, SZ = -576, -1056, 368, 352
Y0, SY = 40, 136                              # y 40 .. 175
MIN_Y = 46                                    # no rock below this
CXI, CZI, RA, RB = -392.0, -915.0, 150.0, 126.0   # the isle's outline: centre and half axes
EYE = (-392, -928)                            # the Sky Eye, the lake's middle
LAKE_R, LAKE_SQ = 64.0, 1.14                  # the lake's half axis north-south, and how much wider it is east-west
WATER = 88                                    # the lake's top water block (config lake-surface-y 89: its surface)
QUAY = 89                                     # ground block of the town and the shore: you stand on y 90
LANDING = (-380, -816)                        # where the pad drops the player (unchanged: -380.0 90.0 -815.5, yaw 180)
RETURN_PAD = (-381, -805, -379, -803)         # the slime pad home (x1, z1, x2, z2) on the grass south of the landing
BASIN = (-412, -870, -372, -845)              # the harbour basin, cut into the south shore (x1, z1, x2, z2)
FOUNTAIN = (-380, -831)
EYE_R, LIP_R, RING_R = 6.0, 9.0, (11.0, 13.6)  # the hole, its white lip, the last pier ring round it
SEED = 3107

# The waters: the one table of levels (places.py writes it to the plugin's config as fish-waters-gates). Circles
# are (x, z, r). `far`: check.py proves no cast from open ground reaches it; the others need the plugin's rule
# "nothing bites in a water you have not opened".
WATERS = (
    dict(id="lantern_cove", name="Lantern Cove", kind="LAKE", level=0, temper="calm", circles=[(-392, -857, 20)],
         blurb="The harbour basin. Calm water under the quay lamps.", blurb_de="Das Hafenbecken. Ruhiges Wasser unter den Kailampen."),
    dict(id="wishing_fountain", name="Wishing Fountain", kind="FOUNTAIN", level=0, temper="calm",
         circles=[(FOUNTAIN[0], FOUNTAIN[1], 4)], y=90, blurb="A coin in, a wish out.", blurb_de="Eine Münze rein, ein Wunsch raus."),
    dict(id="reedwater", name="Reedwater", kind="LAKE", level=5, temper="nervous", circles=[(-450, -898, 19)],
         gate="gate_reedwater", blurb="The west reed belt. Pike wait between the stalks.", blurb_de="Der Schilfgürtel im Westen. Hechte lauern zwischen den Halmen."),
    dict(id="boathouse_reach", name="Boathouse Reach", kind="LAKE", level=5, temper="nervous",
         circles=[(-334, -898, 19)], gate="gate_boathouse_reach", blurb="The east reeds below the boat shed.", blurb_de="Das Schilf im Osten unter dem Bootsschuppen."),
    dict(id="mirror_reach", name="Mirror Reach", kind="LAKE", level=12, temper="plain", circles=[(-350, -920, 17)],
         gate="gate_mirror_reach", blurb="Open water east of the Long Pier. The sky lies on it.", blurb_de="Offenes Wasser östlich des Langen Stegs. Der Himmel liegt darauf."),
    dict(id="westwater", name="Westwater", kind="LAKE", level=12, temper="plain", circles=[(-434, -924, 17)],
         gate="gate_westwater", blurb="Open water round Heron Rock.", blurb_de="Offenes Wasser rund um den Reiherfels."),
    dict(id="westcliff_pools", name="Westcliff Pools", kind="TARN", level=12, temper="plain",
         circles=[(-495, -938, 5), (-488, -930, 5)], y=99, gate="gate_westcliff_pools",
         blurb="Two rock pools on the west crag.", blurb_de="Zwei Felsbecken auf der Westklippe."),
    dict(id="eastridge_tarns", name="Eastridge Tarns", kind="TARN", level=12, temper="plain",
         circles=[(-290, -948, 5), (-296, -940, 5)], y=97, gate="gate_eastridge_tarns",
         blurb="Cold tarns on the east ridge.", blurb_de="Kalte Bergseen auf dem Ostkamm."),
    dict(id="tower_pools", name="Tower Pools", kind="TARN", level=12, temper="plain", circles=[(-292, -864, 5)],
         y=100, gate="gate_tower_pools", blurb="A pool in the lighthouse's shadow.", blurb_de="Ein Becken im Schatten des Leuchtturms."),
    dict(id="south_deep", name="South Deep", kind="LAKE", level=20, temper="heavy", far=True,
         circles=[(-372, -918, 13)], gate="gate_south_deep", blurb="Dark water under Bell Rock.", blurb_de="Dunkles Wasser unter dem Glockenfels."),
    dict(id="bellwater_cove", name="Bellwater", kind="LAKE", level=20, temper="heavy", far=True,
         circles=[(-411, -942, 13)], gate="gate_bellwater_cove", blurb="The deep off the Old Light.", blurb_de="Die Tiefe vor dem Alten Licht."),
    dict(id="skyfall_tarns", name="Skyfall Tarn", kind="TARN", level=20, temper="plain", circles=[(-392, -1012, 6)],
         y=103, gate="gate_skyfall_tarns", blurb="The high tarn. Its water falls back into the lake.", blurb_de="Der hohe Bergsee. Sein Wasser fällt zurück in den See."),
    dict(id="sky_eye", name="The Sky Eye", kind="LAKE", level=30, temper="wild", far=True,
         circles=[(EYE[0], EYE[1], 17)], gate="gate_sky_eye", blurb="White water at the lip of the fall.", blurb_de="Weißes Wasser am Rand des Falls."),
)
# Islets: name -> (x, z, radius, top block y)
ISLETS = {"gull_rock": (-350, -920, 6.5, 89), "heron_rock": (-434, -924, 6.0, 89),
          "bell_rock": (-372, -918, 5.0, 89), "old_light": (-411, -942, 5.0, 89)}
# Rim pads: name -> (x, z, radius, ground block y). A tarn's water lies one below its pad.
PADS = {"skyfall": (-392, -1012, 9, 104), "westcliff": (-492, -934, 10, 100), "eastridge": (-293, -944, 10, 98),
        "lighthouse": (-298, -856, 11, 101)}
# Building plots: name -> (centre x, centre z, width along the front, depth, the way the front looks, ground block y)
SITES = {
    "harbour_hall": (-405, -829, 15, 11, "east", QUAY),
    "trophy_house": (-355, -829, 13, 11, "west", QUAY),
    "bait_shack": (-426, -852, 9, 7, "east", QUAY),
    "smoke_house": (-358, -852, 9, 7, "west", QUAY),
    "boat_shed": (-336, -874, 9, 9, "north", QUAY),
    "net_loft": (-407, -811, 9, 7, "east", QUAY),          # the three cottages give the harbour its street fronts
    "cottage_east": (-353, -811, 9, 7, "west", QUAY),
    "cottage_west": (-433, -838, 9, 7, "east", QUAY),
}

XI = (X0 + np.arange(SX))[None, :] + np.zeros((SZ, 1), dtype=np.int64)
ZI = (Z0 + np.arange(SZ))[:, None] + np.zeros((1, SX), dtype=np.int64)
FREE, WAY, SITE, WATERUSE = 0, 1, 2, 3
N4 = ((1, 0), (-1, 0), (0, 1), (0, -1))


def fbm01(x, z, scale, octaves, seed):
    return 0.5 + 0.5 * noise.fbm(x, z, scale, octaves, seed)


def shift(a, dz, dx, fill):
    out = np.full_like(a, fill)
    src = a[max(0, -dz):a.shape[0] - max(0, dz), max(0, -dx):a.shape[1] - max(0, dx)]
    out[max(0, dz):max(0, dz) + src.shape[0], max(0, dx):max(0, dx) + src.shape[1]] = src
    return out


def inside(mask, n=110):
    """How many cells a cell lies inside the mask (0 outside it)."""
    d = np.zeros(mask.shape, dtype=np.int32)
    cur = mask.copy()
    for _ in range(n):
        if not cur.any():
            break
        d += cur
        cur = cur & shift(cur, 1, 0, False) & shift(cur, -1, 0, False) & shift(cur, 0, 1, False) & shift(cur, 0, -1, False)
    return d


def sm(v):
    v = np.clip(v, 0.0, 1.0)
    return v * v * (3 - 2 * v)


def site_box(name, margin=0):
    cx, cz, wd, dp, facing, _y = SITES[name]
    hx, hz = (wd // 2, dp // 2) if facing in ("south", "north") else (dp // 2, wd // 2)
    return cx - hx - margin, cz - hz - margin, cx + hx + margin, cz + hz + margin


def line(pts, step=0.5):
    """Points along a polyline: (x, z, share of its length)."""
    segs = [math.hypot(b[0] - a[0], b[1] - a[1]) for a, b in zip(pts, pts[1:])]
    total, done, out = sum(segs), 0.0, []
    for (a, b), ln in zip(zip(pts, pts[1:]), segs):
        n = max(1, int(ln / step))
        for i in range(n + 1):
            t = i / n
            out.append((a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, (done + ln * t) / total))
        done += ln
    return out


def cell(p):
    return int(math.floor(p[0])), int(math.floor(p[1]))


class Geo:
    def h(self, x, z):
        return int(self.H[z - Z0, x - X0])

    def take(self, x1, z1, x2, z2, what=SITE):
        self.use[min(z1, z2) - Z0:max(z1, z2) + 1 - Z0, min(x1, x2) - X0:max(x1, x2) + 1 - X0] = what

    def shore(self, x, z, reach=14):
        """The shore cell (land right at the lake) nearest to (x, z)."""
        best = None
        for dz in range(-reach, reach + 1):
            for dx in range(-reach, reach + 1):
                zi, xi = z + dz - Z0, x + dx - X0
                if 1 <= self.ds[zi, xi] <= 2 and self.land[zi, xi]:
                    d = dx * dx + dz * dz
                    if best is None or d < best[0]:
                        best = (d, x + dx, z + dz)
        return best[1], best[2]


# ---------------------------------------------------------------------------------------------- the ground
def shape():
    g = Geo()
    r = np.hypot((XI + 0.5 - CXI) / RA, (ZI + 0.5 - CZI) / RB)
    land = r < 0.94 + 0.10 * (fbm01(XI, ZI, 44, 3, SEED + 2) - 0.5)
    de = np.hypot(XI + 0.5 - EYE[0], ZI + 0.5 - EYE[1])
    dl = np.hypot((XI + 0.5 - EYE[0]) / LAKE_SQ, ZI + 0.5 - EYE[1])
    lake = dl < LAKE_R + 8.0 * (fbm01(XI, ZI, 30, 2, SEED + 3) - 0.5)
    lake |= (XI >= BASIN[0]) & (XI <= BASIN[2]) & (ZI >= BASIN[1]) & (ZI <= BASIN[3])
    px, pz, _pr, _py = PADS["skyfall"]
    lake |= (np.abs(XI - px) <= 2) & (ZI >= pz + 11) & (ZI <= EYE[1] - LAKE_R + 6)    # the inlet under the Skyfall
    for (ix, iz, ir, _y) in ISLETS.values():
        lake &= ~(np.hypot(XI + 0.5 - ix, ZI + 0.5 - iz) < ir + 1.6 * (fbm01(XI, ZI, 7, 2, SEED + 4) - 0.5))
    for name in SITES:
        x1, z1, x2, z2 = site_box(name, 3)
        lake[z1 - Z0:z2 + 1 - Z0, x1 - X0:x2 + 1 - X0] = False
    lake &= land
    ed, ds, li = inside(land), inside(~lake), inside(lake)
    town = sm((ZI + 904) / 34.0) * sm((104 - np.abs(XI + 388)) / 22.0)
    t = ds / (ds + ed + 1e-6)
    bump = np.sin(np.pi * np.clip(t, 0, 1)) ** 0.75
    north = np.clip((EYE[1] - ZI) / 70.0, -1, 1)
    amp = 8 + 16 * fbm01(XI, ZI, 64, 3, SEED + 5) + 6 * north
    crag = 0.5 + 0.95 * fbm01(XI, ZI, 17, 3, SEED + 6)
    rise = amp * bump * crag * np.clip((ds - 4) / 7.0, 0, 1) * (1 - town)
    lx, lz, _lr, ly = PADS["lighthouse"]
    rise = np.maximum(rise, (ly - QUAY + 1) * np.exp(-((XI - lx) ** 2 + (ZI - lz) ** 2) / (2 * 15.0 ** 2))
                      * np.clip((ds - 3) / 5.0, 0, 1) * np.clip((ed - 2) / 6.0, 0, 1))
    H = (QUAY + np.round(rise)).astype(np.int32)
    for (x, z, rad, y) in PADS.values():
        d = np.hypot(XI - x, ZI - z)
        H = np.where(d < rad, y, H)
        H = np.where((d >= rad) & (d < rad + 6) & (H > y + (d - rad) * 2), (y + (d - rad) * 2).astype(np.int32), H)
    H = np.where(ds <= 3, QUAY, H)
    for (ix, iz, ir, y) in ISLETS.values():
        H = np.where(np.hypot(XI + 0.5 - ix, ZI + 0.5 - iz) < ir + 1.5, y, H)
    # the lake's floor: a shelf at the shore, a drop to the open water, the deep, the white lip of the Eye
    dep = 2 + np.minimum(li, 7) * 0.3 + sm((46 - de) / 12.0) * 3.0 + sm((30 - de) / 9.0) * 7.0 \
        + 1.6 * (fbm01(XI, ZI, 12, 2, SEED + 7) - 0.5)
    inbasin = (XI >= BASIN[0]) & (XI <= BASIN[2]) & (ZI >= BASIN[1] + 6) & (ZI <= BASIN[3])
    dep = np.where(inbasin, 3, dep)
    dep = np.where(de < LIP_R, 1, dep)
    g.floor = (WATER - np.maximum(1, np.round(dep))).astype(np.int32)
    g.land, g.lake, g.de, g.dl, g.ed, g.ds, g.li, g.town = land, lake, de, dl, ed, ds, li, town
    g.hole = de < EYE_R
    g.H = np.where(lake, g.floor, H)
    g.use = np.zeros(land.shape, dtype=np.uint8)
    g.use[lake] = WATERUSE
    g.ramp = {}                  # (x, z) -> exact height of a ramp cell (a slab where it ends on .5)
    g.deck = {}                  # (x, z) -> what the deck cell belongs to (the water it leads to)
    g.gates, g.paths, g.road = [], {}, []
    return g


def ramp(g, name, pts, y0, y1, width=1.6):
    """A way up a crag: three wide, half a block per block or flatter. Its cells are forced to its height."""
    cells = {}
    for (x, z, s) in line(pts, 0.25):
        h = y0 + (y1 - y0) * s
        for dx in (-2, -1, 0, 1, 2):
            for dz in (-2, -1, 0, 1, 2):
                c = (int(math.floor(x)) + dx, int(math.floor(z)) + dz)
                if math.hypot(c[0] + 0.5 - x, c[1] + 0.5 - z) <= width and c not in cells:
                    cells[c] = h
    for (cx, cz), h in cells.items():
        if g.lake[cz - Z0, cx - X0]:
            continue
        hh = math.floor(h * 2 + 0.5) / 2.0
        g.ramp[(cx, cz)] = hh
        g.H[cz - Z0, cx - X0] = int(math.floor(hh))
        g.use[cz - Z0, cx - X0] = WAY
    g.paths[name] = [cell(p) for p in line(pts, 6.0)]


def street(g, pts, width=1.6):
    for (x, z, _s) in line(pts, 0.5):
        for dx in (-3, -2, -1, 0, 1, 2, 3):
            for dz in (-3, -2, -1, 0, 1, 2, 3):
                cx, cz = int(math.floor(x)) + dx, int(math.floor(z)) + dz
                if math.hypot(cx + 0.5 - x, cz + 0.5 - z) <= width and g.use[cz - Z0, cx - X0] == FREE:
                    g.use[cz - Z0, cx - X0] = WAY


def plan(g):
    """Plots, streets, the ways up the crags."""
    for name in SITES:
        g.take(*site_box(name, 2))
    lx, lz = LANDING
    fx, fz = FOUNTAIN
    x1, z1, x2, z2 = BASIN
    street(g, [(lx, lz + 5), (lx, fz + 6)], 2.6)
    street(g, [(fx - 9, fz), (-396, -829)], 2.0)                       # to the Harbourmaster's Hall
    street(g, [(fx + 9, fz), (-363, -829)], 2.0)                       # to the Trophy House
    street(g, [(fx, fz - 6), (fx, z2 + 2)], 2.6)                       # down to the quay
    street(g, [(x1 - 3, z2 + 2), (x2 + 3, z2 + 2)], 2.0)
    street(g, [(x1 - 3, z2 + 2), (x1 - 3, z1 + 3)], 2.0)               # the west quay, to the mole
    street(g, [(x2 + 3, z2 + 2), (x2 + 3, z1 + 3)], 2.0)               # the east quay
    street(g, [(x1 - 3, -852), (-420, -852)], 1.6)                     # Bait Shack
    street(g, [(x2 + 3, -852), (-364, -852)], 1.6)                     # smoke house
    street(g, [(x2 + 3, -848), (-340, -846), (-336, -866)], 1.6)       # to the boat shed
    street(g, [(-400, -811), (-360, -811)], 1.6)                       # the cottages by the landing
    street(g, [(x1 - 3, -843), (-426, -838)], 1.6)
    ramp(g, "to_lighthouse", [(-340, -846), (-324, -838), (-306, -851)], QUAY, PADS["lighthouse"][3])
    ramp(g, "to_skyfall", [g.shore(-350, -983), (-372, -1004), (-385, -1010)], QUAY, PADS["skyfall"][3])
    ramp(g, "to_westcliff", [g.shore(-458, -960), (-476, -948), (-485, -937)], QUAY, PADS["westcliff"][3])
    ramp(g, "to_eastridge", [g.shore(-331, -966), (-312, -956), (-300, -947)], QUAY, PADS["eastridge"][3])
    g.use[(g.ds >= 1) & (g.ds <= 3) & g.land & ~g.lake & (g.use == FREE)] = WAY        # the shore way, all round


STRATA = ("andesite", "tuff", "andesite", "cobblestone", "tuff", "calcite", "andesite", "diorite", "tuff", "andesite")
FLOOR_SHELF = (("sand", 40), ("gravel", 30), ("clay", 14), ("mud", 16))
FLOOR_OPEN = (("gravel", 40), ("mud", 26), ("clay", 18), ("tuff", 16))
FLOOR_DEEP = (("tuff", 30), ("smooth_basalt", 34), ("blackstone", 22), ("gravel", 14))


def pick(w, pairs, r):
    """Per cell one block of `pairs` (name, weight) by the noise r (0..1)."""
    total = float(sum(n for _, n in pairs))
    out = np.full(r.shape, w.id(pairs[-1][0]), dtype=np.uint16)
    acc = 0.0
    for name, n in pairs[:-1]:
        lo, acc = acc, acc + n / total
        out[(r >= lo) & (r < acc)] = w.id(name)
    return out


def ground(g):
    """The isle's body: grass and soil over grey rock in strata, the lake's floor and water, the Eye, the pool."""
    w = World(X0, Z0, SX, SZ, Y0, SY)
    b = w.blocks
    H, land, lake = g.H, g.land, g.lake
    thick = 7 + 26 * (1 - np.exp(-g.ed / 20.0)) + 8 * (fbm01(XI, ZI, 22, 3, SEED + 8) - 0.5) \
        + 14 * np.clip(fbm01(XI, ZI, 9, 2, SEED + 9) - 0.6, 0, 1) * np.clip(g.ed / 12.0, 0, 1)
    bottom = np.maximum(H - thick, MIN_Y)
    bottom = np.maximum(bottom, 62 - np.clip((g.de - 10) / 4.0, 0, 1) * 40).astype(np.int32)   # a recess under the Eye
    g.bottom = bottom
    sn = (fbm01(XI, ZI, 34, 2, SEED + 10) * 7).astype(np.int32)
    strata = np.array([w.id(s) for s in STRATA], dtype=np.uint16)
    slope = np.maximum.reduce([np.abs(H - shift(H, dz, dx, 0)) * shift(land & ~lake, dz, dx, False) for dz, dx in N4])
    crag = ~lake & (slope >= 3) & (g.use != WAY)
    solid = land & ~g.hole
    grass, dirt, water = w.id("grass_block"), w.id("dirt"), w.id("water[level=0]")
    r = noise.value(XI, ZI, 3, SEED + 11)
    shelf, openf, deepf = pick(w, FLOOR_SHELF, r), pick(w, FLOOR_OPEN, r), pick(w, FLOOR_DEEP, r)
    floor_top = np.where(g.de < LIP_R + 0.6, w.id("calcite"), np.where(g.de < 30, deepf, np.where(g.li > 7, openf, shelf)))
    floor_top = np.where((g.de < LIP_R + 3) & (r < 0.45), w.id("diorite"), floor_top)
    for y in range(Y0, Y0 + SY):
        m = solid & (y <= H) & (y >= bottom)
        layer = b[y - Y0]
        if m.any():
            depth = H - y
            layer[m] = strata[((y + sn) // 2) % len(STRATA)][m]
            soil = m & ~lake & ~crag
            layer[soil & (depth <= 3)] = dirt
            layer[soil & (depth == 0)] = grass
            fl = m & lake & (depth <= 1)
            layer[fl] = floor_top[fl]
        wet = solid & lake & (y > H) & (y <= WATER)
        layer[wet] = water
    # the Eye: the lake runs over the white lip and falls down the hole's wall into the hanging pool
    ex, ez = EYE
    pool_floor, pool_water, pool_rim = MIN_Y + 1, MIN_Y + 4, MIN_Y + 5
    for z in range(ez - 12, ez + 13):
        for x in range(ex - 12, ex + 13):
            d = math.hypot(x + 0.5 - ex, z + 0.5 - ez)
            if d < 10.6:                                               # the hanging pool: a rock bowl with still water
                rock = "tuff" if (x * 7 + z * 3) % 5 else "mossy_cobblestone"
                if d < 7.0:
                    w.set(x, MIN_Y, z, rock)
                if d < 8.6:
                    w.set(x, pool_floor, z, rock)
                    for y in range(pool_floor + 1, pool_water + 1):
                        w.set(x, y, z, "water[level=0]")
                else:
                    for y in range(pool_floor, pool_rim + 1):
                        w.set(x, y, z, rock)
            if EYE_R - 1.2 <= d < EYE_R:                               # the fall: a tube of water along the wall
                for y in range(pool_water + 1, WATER):
                    w.set(x, y, z, "water[level=8]")
                w.set(x, WATER, z, "water[level=1]")
    for k in range(6):                                                  # the pool hangs on six rock ribs
        a = math.radians(30 + 60 * k)
        x, z = int(math.floor(ex + 9.6 * math.cos(a))), int(math.floor(ez + 9.6 * math.sin(a)))
        for y in range(pool_rim + 1, int(bottom[z - Z0, x - X0]) + 1):
            w.set(x, y, z, "andesite" if y % 3 else "tuff")
    g.pool = dict(floor=pool_floor, water=pool_water, rim=pool_rim)
    # under the isle: roots and stone teeth
    rr = np.random.default_rng(SEED + 12).random(land.shape)
    zz, xx = np.nonzero(solid & (bottom > MIN_Y + 3) & (rr < 0.08) & (g.de > 13))
    for z, x in zip(zz.tolist(), xx.tolist()):
        y = int(bottom[z, x]) - 1
        if rr[z, x] < 0.04:
            b[y - Y0, z, x] = w.id("hanging_roots")
        else:
            b[y - Y0, z, x] = w.id("pointed_dripstone[vertical_direction=down,thickness=frustum]")
            b[y - 1 - Y0, z, x] = w.id("pointed_dripstone[vertical_direction=down,thickness=tip]")
    return w


def surface(w, g):
    """Paving, the shore way, slabs on the ramps, the tarns, the Skyfall, reeds and lily pads."""
    x1, z1, x2, z2 = BASIN
    for z in range(Z0 + 2, Z0 + SZ - 2):
        for x in range(X0 + 2, X0 + SX - 2):
            zi, xi = z - Z0, x - X0
            if not g.land[zi, xi] or g.lake[zi, xi]:
                continue
            y = int(g.H[zi, xi])
            plaza = math.hypot(x - FOUNTAIN[0], z - FOUNTAIN[1]) < 11.5
            if (x, z) in g.ramp:
                mix_set(w, x, y, z, fk.STREET)
                if g.ramp[(x, z)] - y >= 0.5:
                    w.set(x, y + 1, z, "cobblestone_slab[type=bottom]" if (x + z) % 3 else "andesite_slab[type=bottom]")
            elif g.use[zi, xi] == WAY:
                near_basin = x1 - 5 <= x <= x2 + 5 and z1 - 2 <= z <= z2 + 5
                mix_set(w, x, y, z, fk.QUAY if near_basin or plaza else fk.STREET if g.town[zi, xi] > 0.5 else fk.SHOREWAY)
            elif plaza and g.use[zi, xi] == FREE:
                mix_set(w, x, y, z, fk.QUAY)
    # tarns: rock pools one below their pads, two deep
    for wt in WATERS:
        if wt["kind"] != "TARN":
            continue
        for (cx, cz, r) in wt["circles"]:
            for z in range(cz - r, cz + r + 1):
                for x in range(cx - r, cx + r + 1):
                    d = math.hypot(x - cx, z - cz)
                    if d < r - 0.8:
                        top = wt["y"]
                        for y in range(top + 1, top + 8):
                            w.set(x, y, z, "air")
                        w.set(x, top, z, "water[level=0]")
                        w.set(x, top - 1, z, "water[level=0]")
                        w.set(x, top - 2, z, "gravel" if (x + z) % 3 else "clay")
                        g.use[z - Z0, x - X0] = WATERUSE
                    elif d < r + 0.4 and g.use[z - Z0, x - X0] != WATERUSE:
                        w.set(x, wt["y"] + 1, z, "mossy_cobblestone" if (x * 3 + z) % 4 else "andesite")
                        g.use[z - Z0, x - X0] = SITE
    # the Skyfall: the high tarn runs over its south rim and falls into the lake's inlet
    px, pz, _pr, py = PADS["skyfall"]
    top = py - 1
    for x in (px - 1, px, px + 1):
        for z in range(pz + 4, pz + 11):
            for y in range(top + 1, top + 6):
                w.set(x, y, z, "air")
            w.set(x, top, z, "water[level=0]")
            w.set(x, top - 1, z, "mossy_cobblestone")
            g.use[z - Z0, x - X0] = WATERUSE
        z = pz + 11
        for y in range(WATER + 1, top):
            w.set(x, y, z, "water[level=8]")
        w.set(x, top, z, "water[level=1]")
        for y in range(top + 1, top + 6):
            w.set(x, y, z, "air")
    w.mark("skyfall", px, WATER + 1, pz + 12)
    # reeds: mud hummocks with ferns in the reed belts, lily pads on the shelf, weed on the floor
    rng = np.random.default_rng(SEED + 20)
    reed = [wt["circles"][0] for wt in WATERS if wt["temper"] == "nervous"]
    for z in range(Z0 + 4, Z0 + SZ - 4):
        for x in range(X0 + 4, X0 + SX - 4):
            zi, xi = z - Z0, x - X0
            if not g.lake[zi, xi] or g.hole[zi, xi] or (x, z) in g.deck:
                continue
            roll = rng.random()
            in_reeds = g.li[zi, xi] <= 14 and any(math.hypot(x - cx, z - cz) < r + 3 for (cx, cz, r) in reed)
            floor = int(g.floor[zi, xi])
            if in_reeds and roll < 0.085 and all((x + dx, z + dz) not in g.deck for dx in (-1, 0, 1) for dz in (-1, 0, 1)):
                for y in range(floor + 1, WATER + 1):
                    w.set(x, y, z, "moss_block" if y == WATER and roll < 0.03 else "mud")
                w.set(x, WATER + 1, z, "large_fern[half=lower]" if roll < 0.05 else "fern")
                if roll < 0.05:
                    w.set(x, WATER + 2, z, "large_fern[half=upper]")
            elif (in_reeds and roll < 0.2) or (g.li[zi, xi] <= 5 and roll < 0.04 and g.de[zi, xi] > 40):
                w.set(x, WATER + 1, z, "lily_pad")
            elif WATER - floor >= 2 and roll > 0.93 and g.de[zi, xi] > LIP_R + 2:
                w.set(x, floor + 1, z, "seagrass")


# ---------------------------------------------------------------------------------------------- the harbour
def deck_line(w, g, pts, width, what, y=QUAY):
    """A wooden deck over the water along a polyline, on piles. Returns its cells."""
    cells = []
    for (x, z, _s) in line(pts, 0.3):
        for dx in range(-3, 4):
            for dz in range(-3, 4):
                c = (int(math.floor(x)) + dx, int(math.floor(z)) + dz)
                if math.hypot(c[0] + 0.5 - x, c[1] + 0.5 - z) <= width and c not in g.deck \
                        and g.lake[c[1] - Z0, c[0] - X0] and not g.hole[c[1] - Z0, c[0] - X0]:
                    g.deck[c] = what
                    cells.append(c)
    for (cx, cz) in cells:
        mix_set(w, cx, y, cz, fk.DECK)
        edge = any((cx + dx, cz + dz) not in g.deck and g.lake[cz + dz - Z0, cx + dx - X0] for dx, dz in N4)
        if edge and (cx * 3 + cz * 5) % 7 == 0:
            for yy in range(int(g.floor[cz - Z0, cx - X0]) + 1, y):
                w.set(cx, yy, cz, "spruce_log[axis=y]")
    return cells


def gate(w, g, water, at, toward, box):
    """A gate: the prop across the way at `at`; the plugin holds the cells behind it (box) below the level."""
    x, z = at
    dx, dz = toward
    yaw = fk.YAW["south" if dz > 0 else "north"] if abs(dz) >= abs(dx) else fk.YAW["east" if dx > 0 else "west"]
    y = QUAY + 1 if at in g.deck else g.h(x, z) + 1
    fk.prop(w, "pier_gate", x + 0.5, y, z + 0.5, yaw=yaw, scale=1.5)
    wt = next(t for t in WATERS if t["id"] == water)
    w.mark("gate_" + water, x, y, z, water=water, level=wt["level"], yaw=yaw, box=[int(v) for v in box])
    g.gates.append(dict(water=water, x=x, z=z, y=y, level=wt["level"], across=[int(abs(dz) >= abs(dx)), int(abs(dz) < abs(dx))]))


def harbour(w, g):
    """The basin's quays, the fountain, boardwalks, piers, islets, the ring at the Eye, the gates."""
    x1, z1, x2, z2 = BASIN
    for x in range(x1 - 1, x2 + 2):                                     # the quay wall round the basin
        for z in range(z1 + 4, z2 + 2):
            if not g.lake[z - Z0, x - X0] and any(g.lake[z + dz - Z0, x + dx - X0] for dz, dx in N4):
                for y in range(WATER - 4, QUAY + 1):
                    mix_set(w, x, y, z, fk.QUAY)
    fx, fz = FOUNTAIN                                                   # the Wishing Fountain: a round stone basin
    for z in range(fz - 5, fz + 6):
        for x in range(fx - 5, fx + 6):
            d = math.hypot(x - fx, z - fz)
            if d < 3.6:
                w.set(x, QUAY - 1, z, "prismarine_bricks" if (x + z) % 2 else "dark_prismarine")
                w.set(x, QUAY, z, "water[level=0]")
                w.set(x, QUAY + 1, z, "water[level=0]")
            elif d < 4.7:
                w.set(x, QUAY + 1, z, "stone_bricks")
    for y in range(QUAY, QUAY + 4):
        w.set(fx, y, fz, "chiseled_stone_bricks" if y == QUAY + 3 else "stone_brick_wall")
    w.mark("wishing_fountain", fx, QUAY + 1, fz + 6)
    g.use[fz - 5 - Z0:fz + 6 - Z0, fx - 5 - X0:fx + 6 - X0] = SITE
    for name, (ix, iz, _ir, y) in ISLETS.items():                       # islets: a rock in the lake
        w.mark(name, ix, y + 1, iz)
        w.set(ix + 2, y + 1, iz - 1, "mossy_cobblestone")
        w.set(ix - 2, y + 1, iz + 2, "andesite")
    # ways over the water
    wm, em = (x1 - 3, z1 + 2), (x2 + 3, z1 + 2)                         # the two mole heads at the basin's mouth
    stage_w, stage_e = (-452, -898), (-334, -902)
    reed_w = [g.shore(-424, -873), (-440, -884), stage_w]
    reed_e = [g.shore(-336, -884), (-330, -892), stage_e]
    long_pier = [g.shore(em[0], em[1] - 2), (-366, -890), ISLETS["gull_rock"][:2]]
    west_pier = [stage_w, ISLETS["heron_rock"][:2]]
    to_bell = [ISLETS["gull_rock"][:2], ISLETS["bell_rock"][:2]]
    to_light = [ISLETS["heron_rock"][:2], ISLETS["old_light"][:2]]
    a = math.atan2(ISLETS["bell_rock"][1] - EYE[1], ISLETS["bell_rock"][0] - EYE[0])
    ring_at = (EYE[0] + 12.3 * math.cos(a), EYE[1] + 12.3 * math.sin(a))
    to_ring = [ISLETS["bell_rock"][:2], ring_at]
    deck_line(w, g, reed_w, 1.3, "reedwater")
    deck_line(w, g, reed_e, 1.3, "boathouse_reach")
    for (px, pz), what in ((stage_w, "reedwater"), (stage_e, "boathouse_reach")):   # a fishing stage at each end
        deck_line(w, g, [(px - 2, pz), (px + 2, pz)], 3.0, what)
    deck_line(w, g, long_pier, 1.7, "mirror_reach")
    deck_line(w, g, west_pier, 1.3, "westwater")
    deck_line(w, g, to_bell, 1.1, "south_deep")
    deck_line(w, g, to_light, 1.1, "bellwater_cove")
    deck_line(w, g, to_ring, 1.3, "sky_eye")
    for z in range(EYE[1] - 15, EYE[1] + 16):                           # the last ring, round the lip of the fall
        for x in range(EYE[0] - 15, EYE[0] + 16):
            d = math.hypot(x + 0.5 - EYE[0], z + 0.5 - EYE[1])
            if RING_R[0] <= d < RING_R[1] and g.lake[z - Z0, x - X0]:
                g.deck[(x, z)] = "sky_eye"
                mix_set(w, x, QUAY, z, fk.DECK)
                if (x + z * 2) % 5 == 0 and d > RING_R[1] - 1.0:
                    for yy in range(int(g.floor[z - Z0, x - X0]) + 1, QUAY):
                        w.set(x, yy, z, "spruce_log[axis=y]")
    w.mark("sky_eye", *cell(ring_at)[:1], QUAY + 1, cell(ring_at)[1])
    w.mark("grotto_site", EYE[0], g.pool["rim"] + 1, EYE[1] + 9, note="kept for the endgame: the grotto under the Eye")

    def out(pts, n):                                                    # the n-th block along a way, and its direction
        p = line(pts, 1.0)
        return cell(p[n]), (p[n + 1][0] - p[n][0], p[n + 1][1] - p[n][1])

    def box(pts, pad=4):
        xs, zs = [p[0] for p in pts], [p[1] for p in pts]
        return [min(xs) - pad, min(zs) - pad, max(xs) + pad, max(zs) + pad]

    for water, pts, n, bx in (("reedwater", reed_w, 5, box(reed_w[1:], 6)), ("boathouse_reach", reed_e, 5, box(reed_e[1:], 6)),
                              ("mirror_reach", long_pier, 6, box(long_pier[1:], 8)),
                              ("westwater", west_pier, 7, box(west_pier[1:], 8)),
                              ("south_deep", to_bell, 9, box(to_bell[1:], 6)), ("bellwater_cove", to_light, 9, box(to_light[1:], 6)),
                              ("sky_eye", to_ring, 7, [EYE[0] - 15, EYE[1] - 15, EYE[0] + 15, EYE[1] + 15])):
        at, toward = out(pts, n)
        gate(w, g, water, at, toward, bx)
    for water, name in (("tower_pools", "to_lighthouse"), ("skyfall_tarns", "to_skyfall"),
                        ("westcliff_pools", "to_westcliff"), ("eastridge_tarns", "to_eastridge")):
        pts = g.paths[name]
        pad = PADS[name[3:]]
        gate(w, g, water, pts[1], (pts[2][0] - pts[1][0], pts[2][1] - pts[1][1]),
             [pad[0] - pad[2] - 2, pad[1] - pad[2] - 2, pad[0] + pad[2] + 2, pad[1] + pad[2] + 2])
    # the road for the strand's arrow: landing, fountain, quay, east mole, the Long Pier, Bell Rock, the ring
    road = [LANDING, (fx, fz + 7), (fx + 7, fz), (fx, fz - 7), (fx, z2 + 2), (x2 + 3, z2 + 2)] + long_pier \
        + [ISLETS["bell_rock"][:2], ring_at]
    g.road = [cell(p) for p in line(road, 6.0)]
    for i, (x, z) in enumerate(g.road):
        w.mark("path_%03d" % i, x, QUAY + 1, z)
    w.mark("mole_west", wm[0], QUAY + 1, wm[1])
    w.mark("mole_east", em[0], QUAY + 1, em[1])
    w.mark("lesson_quay", (x1 + x2) // 2, QUAY + 1, z2 + 2, yaw=180)
    w.mark("lesson_water", (x1 + x2) // 2, WATER, (z1 + z2) // 2 + 3)
    g.stages = {"reed_stage_west": stage_w, "reed_stage_east": stage_e}
    for k, (x, z) in g.stages.items():
        w.mark(k, x, QUAY + 1, z)


# ---------------------------------------------------------------------------------------------- the town
def hall(w, name, **kw):
    cx, cz, wd, dp, facing, y = SITES[name]
    c = fk.place(w, cx, cz, wd, dp, facing, y + 1)
    h = fk.Hall(c, wd, dp, **kw)
    h.build()
    w.mark(name, *c.at(wd // 2, 0, dp // 2))
    return c, h


def front(name, along, out=3):
    cx, cz, wd, dp, facing, y = SITES[name]
    return fk.place(None, cx, cz, wd, dp, facing, y + 1).at(along, 0, dp - 1 + out)


def town(w, g):
    """The harbour town: Harbourmaster's Hall, Trophy House, Bait Shack, smoke house, a boat shed, the lighthouse."""
    c, h = hall(w, "harbour_hall", ground=5, upper=4, jetty=1, ridge="x", roof=fk.SLATE, infill=fk.WHITEWASH,
                ground_mix=fk.HARBOUR_STONE, floor_mix=fk.FLAGS, doors=[("south", 7, "arch")], seed=11)
    fk.chimney(c, 2, 2, h.eave, h.eave + 6, mix=fk.BRICK, wide=True)
    hall(w, "trophy_house", ground=4, upper=4, jetty=1, ridge="x", roof=fk.TEAL, steep=False, infill=fk.WHITEWASH,
         ground_mix=fk.HARBOUR_STONE, floor_mix=fk.FLAGS, doors=[("south", 6, "double")], seed=12)
    hall(w, "bait_shack", ground=4, upper=0, ridge="x", roof=fk.SHINGLE, steep=False, ground_mix=fk.TARRED,
         floor_mix=fk.DECK, doors=[("south", 4, "door")], seed=13)
    c, h = hall(w, "smoke_house", ground=4, upper=0, ridge="x", roof=fk.SHINGLE, ground_mix=fk.BRICK,
                floor_mix=fk.FLAGS, doors=[("south", 4, "door")], seed=14)
    fk.chimney(c, 1, 1, h.eave, h.eave + 7, mix=fk.BRICK, wide=True)
    hall(w, "boat_shed", ground=5, upper=0, ridge="z", roof=fk.SHINGLE, steep=False, ground_mix=fk.TARRED,
         floor_mix=fk.DECK, doors=[("south", 4, "arch")], seed=15)
    hall(w, "net_loft", ground=4, upper=3, ridge="x", roof=fk.SHINGLE, infill=fk.WHITEWASH,
         ground_mix=fk.HARBOUR_STONE, floor_mix=fk.FLAGS, doors=[("south", 4, "door")], seed=16)
    hall(w, "cottage_east", ground=4, upper=3, ridge="x", roof=fk.SLATE, steep=False, infill=fk.WHITEWASH,
         ground_mix=fk.HARBOUR_STONE, floor_mix=fk.FLAGS, doors=[("south", 4, "door")], seed=17)
    hall(w, "cottage_west", ground=4, upper=0, ridge="x", roof=fk.TEAL, steep=False, ground_mix=fk.WHITEWASH,
         floor_mix=fk.DECK, doors=[("south", 4, "door")], seed=18)
    # the lighthouse on its crag: white and red, a gallery, the lamp room under a sea-green cap
    lx, lz = -302, -850
    base = PADS["lighthouse"][3] + 1
    for k in range(24):
        y = base + k
        rad = 3.7 if k < 15 else 3.1
        band = "red_terracotta" if (k // 4) % 2 else "calcite"
        for dz in range(-5, 6):
            for dx in range(-5, 6):
                d = math.hypot(dx, dz)
                if rad - 1.0 <= d < rad:
                    w.set(lx + dx, y, lz + dz, band if k < 20 else "glass" if k < 23 else "dark_prismarine")
                elif d < rad - 1.0 and k == 20:
                    w.set(lx + dx, y - 1, lz + dz, "spruce_planks")
                if k == 19 and rad <= d < 5.2:
                    w.set(lx + dx, y, lz + dz, "dark_oak_slab[type=top]")
                if k == 23 and d < rad - 1.0:
                    w.set(lx + dx, y, lz + dz, "dark_prismarine_slab[type=bottom]")
    for k in range(0, 19):                                              # the ladder inside, the door at its foot
        w.set(lx, base + k, lz + 1, "ladder[facing=north]")
    w.set(lx, base + 19, lz + 1, "air")
    for y in (base, base + 1):
        w.set(lx - 3, y, lz, "air")
    w.set(lx, base + 24, lz, "dark_prismarine")
    fk.prop(w, "lighthouse_lamp", lx + 0.5, base + 20, lz + 0.5, scale=2.0, light=15)
    w.mark("lighthouse", lx - 5, base, lz)
    g.use[lz - 6 - Z0:lz + 7 - Z0, lx - 6 - X0:lx + 7 - X0] = SITE
    # people: the four of the lake and the two new ones, each on free ground on a way
    x1, z1, x2, z2 = BASIN
    finn, warden = g.shore(x1 - 4, z1 + 2), g.shore(x2 + 4, z1 + 2)
    people = {"maren": front("harbour_hall", 7) + (-90,), "odile": front("trophy_house", 6) + (90,),
              "tilly": front("bait_shack", 4) + (-90,), "smoker": front("smoke_house", 4) + (90,),
              "old_finn": (finn[0], 0, finn[1], 180), "pier_warden": (warden[0], 0, warden[1], 180)}
    for key, (x, _y, z, yaw) in people.items():
        w.mark(key, x, QUAY + 1, z, yaw=yaw)
    w.mark("landing", LANDING[0], QUAY + 1, LANDING[1], yaw=180)


def dress(w, g):
    """Lamps and props: the quay, the plaza, the piers, the stages."""
    x1, z1, x2, z2 = BASIN
    fx, fz = FOUNTAIN
    lx, lz = LANDING
    for (x, z, to) in ((fx - 9, fz - 7, (1, 0)), (fx + 9, fz - 7, (-1, 0)), (fx - 9, fz + 8, (1, 0)), (fx + 9, fz + 8, (-1, 0)),
                       (x1 - 6, z2 + 4, (1, 0)), (x2 + 6, z2 + 4, (-1, 0)), (x1 - 6, z1 + 9, (1, 0)), (x2 + 6, z1 + 9, (-1, 0)),
                       (lx - 5, lz - 5, (1, 0)), (lx + 5, lz - 5, (-1, 0))):
        if w.is_air(x, QUAY + 1, z) and w.name(x, QUAY, z) != "air":
            fk.lamp_post(w, x, QUAY + 1, z, toward=to)
    for name, (ix, iz, _ir, y) in ISLETS.items():
        fk.lamp_prop(w, ix, y + 1, iz + 2)
    for k, (x, z) in g.stages.items():
        fk.lamp_prop(w, x + 3, QUAY + 1, z + 2)
        fk.prop(w, "net_rack", x - 2.5, QUAY + 1, z + 2.5)
        fk.prop(w, "eel_trap", x + 2.5, QUAY + 1, z - 1.5)
    lit = [(ix, iz) for (ix, iz, _r, _y) in ISLETS.values()] + list(g.stages.values())
    for (x, z) in sorted(g.deck):                                        # a lamp every dozen blocks along the decks
        edge = any((x + dx, z + dz) not in g.deck for dx, dz in N4)
        gated = any(abs(x - q["x"]) <= 3 and abs(z - q["z"]) <= 3 for q in g.gates)
        if edge and not gated and w.is_air(x, QUAY + 1, z) and all(math.hypot(x - a, z - b) >= 12 for a, b in lit):
            fk.lamp_prop(w, x, QUAY + 1, z)
            lit.append((x, z))
    # the quays: boats, racks, pots, bollards, benches, the trophy board, the bait barrel
    fk.prop(w, "rowboat", x1 + 4.5, WATER + 1, z2 - 2.0, yaw=90.0, raise_by=-0.35)
    fk.prop(w, "rowboat", x2 - 5.5, WATER + 1, z2 - 6.0, yaw=-90.0, raise_by=-0.35)
    for x in range(x1 + 4, x2 - 2, 9):
        fk.prop(w, "bollard", x + 0.5, QUAY + 1, z2 + 1.5)
    fk.prop(w, "fish_rack", x2 + 7.5, QUAY + 1, -844.5, yaw=90.0)
    fk.prop(w, "smoke_rack", x2 + 7.5, QUAY + 1, -862.5, yaw=90.0)
    fk.prop(w, "creels", x1 - 6.5, QUAY + 1, -845.5)
    fk.prop(w, "bait_barrel", x1 - 7.5, QUAY + 1, -862.5)
    fk.prop(w, "net_rack", x1 - 6.5, QUAY + 1, -865.5, yaw=90.0)
    fk.prop(w, "trophy_board", -362.5, QUAY + 1, -836.5, yaw=90.0)
    fk.prop(w, "harbour_bench", fx - 7.5, QUAY + 1, fz + 3.5, yaw=-90.0)
    fk.prop(w, "harbour_bench", fx + 8.5, QUAY + 1, fz + 3.5, yaw=90.0)
    fk.prop(w, "harbour_bench", lx + 6.5, QUAY + 1, lz + 0.5, yaw=90.0)
    fk.prop(w, "sacks", -398.5, QUAY + 1, -836.5)
    for (bx, bz) in ((-398, -896), (-372, -896), (-420, -906), (-362, -940), (-424, -950), (-392, -904)):
        if g.lake[bz - Z0, bx - X0] and (bx, bz) not in g.deck:
            fk.prop(w, "buoy", bx + 0.5, WATER + 1, bz + 0.5, raise_by=-0.3)
    # the six bells of the lake events
    bells = [(x1 - 5, z2 + 2), (x2 + 5, z2 + 2), g.stages["reed_stage_west"], g.stages["reed_stage_east"],
             ISLETS["gull_rock"][:2], ISLETS["heron_rock"][:2]]
    for i, (x, z) in enumerate(bells):
        w.mark("bell_%d" % (i + 1), x - 1, QUAY + 1, z - 1)
        fk.prop(w, "harbour_bell", x - 0.5, QUAY + 1, z - 0.5)


# ---------------------------------------------------------------------------------------------- trees
def tree(w, x, y, z, kind, rnd):
    hgt = {"spruce": 7, "birch": 6, "oak": 5}[kind] + int(rnd.integers(0, 3))
    leaf = "%s_leaves[persistent=true]" % kind
    for k in range(hgt):
        w.set(x, y + k, z, "%s_log[axis=y]" % kind)
    for k in range(2 if kind == "spruce" else hgt - 3, hgt + 2):
        if kind == "spruce":
            rad = 0 if k >= hgt else (2 if (hgt - k) % 2 == 0 and k < hgt - 1 else 1)
        else:
            rad = 2 if k < hgt else 1
        for dx in range(-rad, rad + 1):
            for dz in range(-rad, rad + 1):
                if abs(dx) + abs(dz) <= rad + (1 if rad > 1 else 0) or (kind != "spruce" and rnd.random() < 0.4):
                    w.set_if_air(x + dx, y + k, z + dz, leaf)


def flora(w, g):
    rnd = np.random.default_rng(SEED + 30)
    dens = fbm01(XI, ZI, 28, 2, SEED + 31)
    spot = np.zeros(g.land.shape, dtype=bool)
    n = 0
    lx, lz = LANDING
    for _ in range(26000):
        x, z = int(rnd.integers(X0 + 8, X0 + SX - 8)), int(rnd.integers(Z0 + 8, Z0 + SZ - 8))
        zi, xi = z - Z0, x - X0
        if not g.land[zi, xi] or g.lake[zi, xi] or g.ed[zi, xi] < 3 or g.ds[zi, xi] < 6 or dens[zi, xi] < 0.42:
            continue
        if (abs(x + 390) < 62 and z > -884) or (abs(x - lx) < 22 and z > lz - 30):        # the town and the pad's corridor stay open
            continue
        sl = (slice(zi - 3, zi + 4), slice(xi - 3, xi + 4))
        if (g.use[sl] != FREE).any() or spot[zi - 2:zi + 3, xi - 2:xi + 3].any():
            continue
        y = int(g.H[zi, xi])
        if (np.abs(g.H[sl] - y) > 3).any() or w.name(x, y, z) != "grass_block":
            continue
        kind = "spruce" if y > QUAY + 9 or rnd.random() < 0.35 else "birch" if rnd.random() < 0.45 else "oak"
        tree(w, x, y + 1, z, kind, rnd)
        spot[zi, xi] = True
        n += 1
    for _ in range(9000):                                                # grass, ferns, flowers on the rim
        x, z = int(rnd.integers(X0 + 4, X0 + SX - 4)), int(rnd.integers(Z0 + 4, Z0 + SZ - 4))
        zi, xi = z - Z0, x - X0
        if g.land[zi, xi] and not g.lake[zi, xi] and g.use[zi, xi] == FREE and g.town[zi, xi] < 0.5:
            y = int(g.H[zi, xi])
            if w.name(x, y, z) == "grass_block" and w.is_air(x, y + 1, z):
                w.set(x, y + 1, z, ("short_grass", "short_grass", "fern", "oxeye_daisy", "cornflower", "short_grass")[
                    int(rnd.integers(0, 6))])
    return n


# ---------------------------------------------------------------------------------------------- the rules
MINABLE = {"stone", "deepslate", "ancient_debris", "amethyst_cluster", "coal_block", "raw_copper_block",
           "copper_block", "raw_iron_block", "iron_block", "raw_gold_block", "gold_block", "redstone_block",
           "lapis_block", "diamond_block", "emerald_block", "netherite_block", "quartz_block"}
CROPS = {"wheat", "carrots", "potatoes", "beetroots", "nether_wart", "cocoa", "sweet_berry_bush", "sugar_cane",
         "pumpkin", "melon", "cactus", "bamboo", "kelp", "kelp_plant"}
WORK = {"composter", "barrel", "chest", "trapped_chest", "furnace", "smoker", "blast_furnace", "crafting_table",
        "smithing_table", "fletching_table", "cartography_table", "loom", "stonecutter", "grindstone", "anvil",
        "brewing_stand", "cauldron", "lectern", "campfire", "soul_campfire", "torch", "wall_torch", "soul_torch",
        "soul_lantern", "lantern", "glowstone", "sea_lantern", "shroomlight", "jack_o_lantern", "bell"}


def guard(w):
    """Stops the build when the isle holds a block a plugin would pay for, or one of the forbidden scenery blocks."""
    bad = []
    for i, state in enumerate(w.palette):
        name = state.split("[", 1)[0].replace("minecraft:", "")
        if name in MINABLE or name in CROPS or name in WORK or name.endswith("_ore"):
            ys, zs, xs = np.nonzero(w.blocks == i)
            if len(ys):
                bad.append((name, int(xs[0]) + X0, int(ys[0]) + Y0, int(zs[0]) + Z0, len(ys)))
    if bad:
        print("FORBIDDEN BLOCKS (crop, minable rock, vanilla work block or light):", bad)
        sys.exit(1)
    if int(w.blocks[:MIN_Y - Y0].any()):
        print("ROCK BELOW y %d" % MIN_Y)
        sys.exit(1)


def own_lamps(w):
    """Every lantern the pieces wrote becomes one of our lamp props with a light block in its cell."""
    n = 0
    for i, state in enumerate(list(w.palette)):
        if state.split("[", 1)[0].replace("minecraft:", "") in ("campfire", "soul_campfire"):
            w.blocks[w.blocks == i] = w.id("air")              # a chimney's fire: the smoke is the plugin's, not a block
        if state.split("[", 1)[0].replace("minecraft:", "") != "lantern":
            continue
        ys, zs, xs = np.nonzero(w.blocks == i)
        for y, z, x in zip(ys.tolist(), zs.tolist(), xs.tolist()):
            w.set(x + X0, y + Y0, z + Z0, "air")
            fk.lamp_prop(w, x + X0, y + Y0, z + Z0, hanging="hanging=true" in state)
            n += 1
    return n


def water_spots(g):
    """Per lake water: shoal spots (free water, two deep or more); and the Eldermaw's two circuits."""
    def free(x, z):
        return all(g.lake[z + dz - Z0, x + dx - X0] and (x + dx, z + dz) not in g.deck and
                   not g.hole[z + dz - Z0, x + dx - X0] and WATER - g.floor[z + dz - Z0, x + dx - X0] >= 2
                   for dx in (-1, 0, 1) for dz in (-1, 0, 1))
    spots = {}
    for wt in WATERS:
        if wt["kind"] != "LAKE":
            continue
        out = []
        for (cx, cz, r) in wt["circles"]:
            for k in range(8):
                a = math.radians(45 * k + 20)
                f = 0.93 if wt["id"] == "sky_eye" else 0.55          # the Eye's shoals stand outside its ring
                x, z = int(round(cx + f * r * math.cos(a))), int(round(cz + f * r * math.sin(a)))
                if free(x, z) and len(out) < 3 and all(math.hypot(x - ox, z - oz) > 5 for ox, oz in out):
                    out.append((x, z))
        spots[wt["id"]] = out
    circuits = {}
    for name, rad, wide in (("open_lake", 47.0, LAKE_SQ), ("the_deep", 22.0, 1.0)):
        pts = [(int(round(EYE[0] + rad * wide * math.cos(math.radians(22.5 * k)))),
                int(round(EYE[1] + rad * math.sin(math.radians(22.5 * k))))) for k in range(16)]
        circuits[name] = [p for p in pts if g.lake[p[1] - Z0, p[0] - X0]]
    return spots, circuits


def return_pad(w):
    """The pad home: 3 x 3 slime in the ground south of the landing (the Hub's pad box reads these blocks), a kerb
    of polished andesite round it and a path from the cottages' street. Open sky over it, the arc leaves south."""
    x1, z1, x2, z2 = RETURN_PAD
    for x in range(x1 - 1, x2 + 2):
        for z in range(z1 - 1, z2 + 2):
            inner = x1 <= x <= x2 and z1 <= z <= z2
            w.set(x, QUAY, z, "slime_block" if inner else "polished_andesite")
            for y in range(QUAY + 1, QUAY + 4):
                w.set(x, y, z, "air")
    cx = (x1 + x2) // 2
    for z in range(-809, z1 - 1):                       # the path from the street (z -811) down to the kerb
        w.set(cx, QUAY, z, "dirt_path")
        w.set(cx, QUAY + 1, z, "air")
    w.mark("return_pad", cx, QUAY + 1, (z1 + z2) // 2, box=[x1, QUAY, z1, x2, QUAY, z2])


def build(export=False):
    g = shape()
    plan(g)
    w = ground(g)
    harbour(w, g)
    surface(w, g)
    town(w, g)
    print("trees:", flora(w, g))
    dress(w, g)
    return_pad(w)
    w.finalize()
    print("lanterns that became our own lamps:", own_lamps(w))
    guard(w)
    return w, g


if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "out")
    world, geo = build()
    world.dump(os.path.join(out, "dump"))      # the true blocks: check.py, places.py and the export read this one
    placed = [dict(kind=p["kind"], x=p["x"], y=p["y"], z=p["z"]) for p in list(world.props) + list(getattr(world, "ghosts", ()))]
    with open(os.path.join(out, "decor.json"), "w", encoding="utf-8") as fh:      # what WorldDecor shows in the world
        json.dump(decor.listing(world), fh, indent=1)
    spots, circuits = water_spots(geo)
    with open(os.path.join(out, "isle.json"), "w", encoding="utf-8") as fh:
        json.dump({"grid": [X0, Z0, SX, SZ, Y0, SY], "landing": [LANDING[0], QUAY + 1, LANDING[1]], "eye": list(EYE),
                   "water_y": WATER, "min_y": MIN_Y, "basin": list(BASIN), "pool": geo.pool,
                   "waters": [dict(t) for t in WATERS], "islets": {k: list(v) for k, v in ISLETS.items()},
                   "pads": {k: list(v) for k, v in PADS.items()}, "sites": {k: list(v) for k, v in SITES.items()},
                   "gates": geo.gates, "deck": [[x, z, k] for (x, z), k in sorted(geo.deck.items())],
                   "shoals": spots, "circuits": circuits, "props": placed, "paths": geo.paths, "marks": world.marks},
                  fh, indent=1)
    fk.standins(world)                         # preview only: the props as blocks the ray caster can draw
    world.finalize()
    world.dump(os.path.join(out, "view", "dump"))
    print("dumped", world.blocks.shape, "palette", len(world.palette), "deck cells", len(geo.deck),
          "props", len(world.props), "props without a model yet:",
          sorted({p["kind"] for p in getattr(world, "ghosts", ())}))
