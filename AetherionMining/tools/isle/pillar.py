"""Raw shape of the new Mining Isle: one rock pillar with one shaft, generated from code.

  python pillar.py <out dir>            writes <out dir>/dump (blocks.u16 + meta.json) and <out dir>/isle.json

The isle replaces the old Mining Eldervale in place (main world, same footprint, same landing spot).
The rim sits at today's height; the pillar goes 300 blocks down from there, so the main world needs
its floor at y -256 (see docs). Everything a player walks is in the upper 170 blocks: the open pit
(The Terraces), three stations on ring ledges and the Undercroft plaza. Below the plaza the lift drops
through The Throat into a dark raw cavern down to the floor with the Last Lamp and Kalle's Chain Shaft.

This file makes the rock, the Haul Road, the water and the floors. The town on the rim is town.py, what stands
at the stations and on the floor is works.py; both draw from kit.py. Small things are our own prop models (same
pipeline as Morningbell: AetherionTutorial/tools/isle). check.py walks the result: every place hangs on a path.

Angles: degrees, 0 = east (+x), 90 = south (+z), 180 = west, -90 = north. "d" is depth below the rim.
"""
import json
import math
import os
import sys

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
TOOLKIT = os.environ.get("ISLE_TOOLKIT") or os.path.normpath(
    os.path.join(HERE, "..", "..", "..", "AetherionTutorial", "tools", "isle"))
sys.path.insert(0, TOOLKIT)

import noise  # noqa: E402
from world import World  # noqa: E402

# ---------------------------------------------------------------------------------------------- frame
X0, Z0, SX, SZ = -112, 400, 320, 320          # block grid (multiples of 16), covers the old footprint
Y0, SY = -256, 400                            # y -256 .. 143
CX, CZ = 53.5, 560.5                          # pillar axis; x is the landing's x, so the town is axial
RIM = 89                                      # ground block of the rim town: players stand on y 90
ST_D = (35, 80, 125, 170)                     # station depths (lift stops) below the rim
FLOOR_D = 300
F1, F2, F3, F4 = (RIM - d for d in ST_D)      # floor block of each station
FLOOR = RIM - FLOOR_D                         # floor block of the cavern
LANDING = (53, 482)                           # arrival spot of the Origin pad (unchanged)
LIFT_U = 20.0                                 # the cage hangs 20 blocks north of the axis
WF_U = 21.0                                   # the waterfall falls 21 blocks east of the axis
LEDGE_W = 9
OUTER_FALL = -50.0                            # angle of the waterfall off the outer edge (seen on approach)
SEED = 4127

xs = X0 + np.arange(SX) + 0.5
zs = Z0 + np.arange(SZ) + 0.5
DX = (xs[None, :] - CX) + np.zeros((SZ, 1))
DZ = (zs[:, None] - CZ) + np.zeros((1, SX))
R = np.hypot(DX, DZ)
TH = np.degrees(np.arctan2(DZ, DX))
UN = -DZ                                      # distance north of the axis
XI = (X0 + np.arange(SX))[None, :] + np.zeros((SZ, 1), dtype=np.int64)
ZI = (Z0 + np.arange(SZ))[:, None] + np.zeros((1, SX), dtype=np.int64)


def adiff(a, b):
    return (a - b + 180.0) % 360.0 - 180.0


def smooth(x, a, b):
    t = np.clip((x - a) / (b - a), 0.0, 1.0)
    return t * t * (3 - 2 * t)


class Noise3:
    """Value noise on a lattice, sampled one y layer at a time. Range -1 .. 1."""

    def __init__(self, seed, scale, yscale=None):
        self.ys = yscale or scale
        rng = np.random.default_rng(seed)
        self.L = (rng.random((SY // self.ys + 3, SZ // scale + 3, SX // scale + 3)) * 2 - 1).astype(np.float32)
        fx, fz = np.arange(SX) / scale, np.arange(SZ) / scale
        self.ix, self.iz = fx.astype(int), fz.astype(int)
        tx, tz = fx - self.ix, fz - self.iz
        self.tx = (tx * tx * (3 - 2 * tx)).astype(np.float32)[None, :]
        self.tz = (tz * tz * (3 - 2 * tz)).astype(np.float32)[:, None]

    def _plane(self, P):
        a, b = P[np.ix_(self.iz, self.ix)], P[np.ix_(self.iz, self.ix + 1)]
        c, d = P[np.ix_(self.iz + 1, self.ix)], P[np.ix_(self.iz + 1, self.ix + 1)]
        top = a + (b - a) * self.tx
        bot = c + (d - c) * self.tx
        return top + (bot - top) * self.tz

    def layer(self, yi):
        fy = yi / self.ys
        iy = int(fy)
        t = fy - iy
        t = t * t * (3 - 2 * t)
        return self._plane(self.L[iy]) * (1 - t) + self._plane(self.L[iy + 1]) * t


# ---------------------------------------------------------------------------------------------- shape
def funnel(d):
    """Nominal shaft radius at depth d: the open pit steps in, then one shaft narrowing slowly."""
    if d < 9:
        return 50.0
    if d < 18:
        return 45.0
    if d < 27:
        return 40.0
    if d < 35:
        return 35.0
    return 27.0 - 3.0 * min(1.0, (d - 35) / 135.0)


def outer_base(d):
    """Outer radius. The wall is straight with a slight batter: in the game, sky light only falls straight
    down, so anything under an overhang is black. A pillar that tapers downwards would be a dark silhouette."""
    return float(np.interp(d, [-60, 0, 345], [118, 118, 127]))


def cavern_radius(y):
    return float(np.interp(y, [FLOOR, FLOOR + 14, FLOOR + 80, F4 - 15, F4 - 7], [37, 35, 28, 25, 22]))


# dig halls: centre angle, half width (degrees), r1, r2, floor block, height, style
HALLS = {
    "long_cut":       dict(th=65,   hw=45, r1=45, r2=61, f=F2, h=12, style="plain"),
    "needle_gallery": dict(th=-162, hw=37, r1=44, r2=67, f=F2, h=22, style="needles"),
    "great_works":    dict(th=148,  hw=52, r1=42, r2=76, f=F3, h=28, style="columns"),
    "rootdeep":       dict(th=-170, hw=38, r1=40, r2=71, f=F4, h=16, style="blobby"),
    "emberseam":      dict(th=20,   hw=40, r1=40, r2=69, f=F4, h=8,  style="seam"),
}
PIT = ((0, 9, 50.0), (9, 18, 45.0), (18, 27, 40.0), (27, 35, 35.0))    # the pit's steps: top depth, foot depth, radius
ROCKFALLS = ((0, 62.0), (1, 128.0), (0, -52.0), (2, 70.0))   # (pit step whose face broke out, angle)
OLD_ADITS = ((1, "south", 8), (2, "south", -9), (1, "west", 7))   # (bench, side of the pit, offset along the face)
PORTALS = {  # radial doorways from a station's ring into its halls: hall -> angles
    "long_cut": (40, 88), "needle_gallery": (-180, -140), "great_works": (150, 185),
    "rootdeep": (170, -162), "emberseam": (0, 38),
}
PLOTS = {  # rim town, clockwise from the landing: name -> (angle, who)
    "contract_office": (-40, "Otto"),
    "forge": (40, "Brann, Pip"),
    "assay_office": (90, "Ilse, Hanne"),
    "hearth": (140, "Nan"),
    "ore_yard": (190, "Kips Erzlinie"),
}
PLOT_R, PLOT_HALF = 80, 12


def hall_columns(name, h, rng):
    """Centres (dx, dz, radius) of the rock left standing inside a hall."""
    pts = []
    if h["style"] == "columns":
        step, rad = 15, (2.6, 4.2)
    elif h["style"] == "needles":
        step, rad = 7, (0.8, 1.7)
    elif h["style"] == "blobby":
        step, rad = 13, (1.6, 3.2)
    else:
        return pts
    rr = h["r1"] + step * 0.7
    while rr < h["r2"] - 3:
        arc = math.radians(2 * h["hw"]) * rr
        n = max(1, int(arc / step))
        for i in range(n):
            a = h["th"] - h["hw"] + (i + 0.5 + rng.uniform(-0.3, 0.3)) * 2 * h["hw"] / n
            r2 = rr + rng.uniform(-0.25, 0.25) * step
            if any(abs(adiff(a, p)) * math.pi / 180 * r2 < 5 for p in PORTALS[name]):
                continue                       # keep the doorways' sight lines free
            pts.append((r2 * math.cos(math.radians(a)), r2 * math.sin(math.radians(a)), rng.uniform(*rad)))
        rr += step
    return pts


def build():
    w = World(X0, Z0, SX, SZ, Y0, SY)
    rng = np.random.default_rng(SEED)
    B = w.blocks
    I = w.id
    STONE, ANDESITE, TUFF, COBBLE = I("stone"), I("andesite"), I("tuff"), I("cobblestone")
    DEEP, CDEEP, BASALT, BLACK = I("deepslate"), I("cobbled_deepslate"), I("smooth_basalt"), I("blackstone")
    CRYSTAL = I("pearlescent_froglight")

    nA = Noise3(SEED + 1, 40, 64)              # big, tall features: flutes and bulges
    nB = Noise3(SEED + 2, 12)                  # small roughness
    nC = Noise3(SEED + 3, 24, 16)              # material warps
    flute = noise.fbm(XI, ZI, 30, 3, SEED + 5)             # vertical ribs on the outer wall
    ridge = (1.0 - np.abs(noise.fbm(XI, ZI, 34, 3, SEED + 9))) ** 3   # a few strong buttresses
    flute = 4.0 * flute + 9.0 * (ridge - 0.45)
    col01 = noise.value(XI, ZI, 9, SEED + 6)               # fingers of the root, stalactites
    crag01 = noise.value(XI, ZI, 20, SEED + 7) * 0.65 + noise.value(XI, ZI, 7, SEED + 8) * 0.35

    # strata: the outer radius jumps a little every few blocks, which reads as layered rock
    strata = np.zeros(SY)
    yi, off = SY - 1, 0.0
    while yi >= 0:
        hgt = int(rng.integers(5, 15))
        off = float(np.clip(off + rng.uniform(-3.5, 3.5), -4, 5))
        strata[max(0, yi - hgt + 1):yi + 1] = off
        yi -= hgt

    # rim: flat town ground, crags on the outer ring, open towards the landing in the north
    sector = smooth(np.abs(adiff(TH, -90.0)), 22.0, 40.0)
    crag = np.clip((R - 101.0) / 20.0, 0, 1) ** 0.7 * (9 + 24 * crag01) * sector
    crag = crag * smooth(np.abs(adiff(TH, OUTER_FALL)), 4.0, 11.0)     # a notch for the outer waterfall
    global H
    H = RIM + np.floor(crag)

    # the pit is no lathe work: every bench face stands in or out of its circle by a few blocks (one slow field
    # all benches share, so a bench keeps its width, and a little of its own), its crest is broken back and its
    # foot leans in where the rock slumped. Calm where the plan needs exact faces: the stream's steps in the east
    # and the lift's rib in the north.
    nD = Noise3(SEED + 4, 9, 9)                # mid-size lumps: breaks the tall flutes of nA
    calm = np.where(DX > 0, smooth(np.abs(DZ), 5.0, 13.0), 1.0) * np.where(UN > 0, smooth(np.abs(DX), 15.0, 27.0), 1.0)
    wob_all = 2.4 * noise.fbm(XI, ZI, 30, 2, SEED + 21)
    wob = [(wob_all + 1.1 * noise.fbm(XI, ZI, 17, 2, SEED + 22 + k)) * calm for k in range(4)]
    crest_n = np.clip(noise.fbm(XI, ZI, 8, 2, SEED + 27) * 1.6 + 0.35, 0, 1) * calm
    toe_n = np.clip(noise.fbm(XI, ZI, 10, 2, SEED + 28) * 1.8 + 0.25, 0, 1) * calm
    for k, ang in ROCKFALLS:                   # where a face broke out: a scar in it (the heap lies below, pit_dress)
        arc = np.radians(np.abs(adiff(TH, ang))) * PIT[k][2]
        wob[k] = wob[k] + 3.4 * np.exp(-(arc / 5.5) ** 2)

    def pit_radius(d, a_, b_, m_):
        k = min(3, d // 9)
        top, foot, base = PIT[k]
        t = (d - top) / float(foot - top - 1)                      # 0 at the crest, 1 at the foot
        lean = 1.7 * max(0.0, 1.0 - 3.0 * t) * crest_n - 2.3 * max(0.0, (t - 0.55) / 0.45) * toe_n
        return base + wob[k] + lean + np.clip(0.9 * b_ + 0.8 * m_, -0.8, 1.2) * np.maximum(calm, 0.35)

    # the rib of the lift and the pier of the headframe on top of it: its tip (where the cage runs) is one plane,
    # its flanks are rock like the pit's: a ledge wherever a bench meets it, lumps, a batter
    def pier_at(d, b_, m_):
        if d <= 35:
            half = 8.0 + 1.5 * ((d >= 9) + (d >= 18) + (d >= 27))
        else:
            half = float(np.interp(d, [35, 60, 170], [12.5, 9.5, 8.5]))
        flank = half + (1.3 * b_ + 1.1 * m_ if d > 1 else 0.0)
        near_stop = any(-2 <= d - sd <= 8 for sd in ST_D)
        if d < 15 or near_stop:                     # the masonry head, the stages: as drawn
            wide = 8.0 + (flank - 8.0) * smooth(UN, 24.5, 29.5)
            back = 23.5
        else:                                       # raw rock: the tip's corners and its face in relief; the lane
            wide = 8.0 + (flank - 8.0) * smooth(UN, 22.5, 26.5)        # behind the cage stays flat for the buntons
            relief = np.clip(np.round(2.6 * m_ + 1.6 * b_), -1.0, 2.0)
            back = 23.5 + np.where(np.abs(DX) > 3.4, relief, 0.0)
        return (np.abs(DX) <= wide) & (UN >= back)
    stal = 5.0 * np.clip((col01 - 0.70) / 0.30, 0, 1)
    shelf_bottom = F4 - 9 - 6 * (R / 26.0) ** 2 - stal
    lift_line = np.hypot(DX, UN - LIFT_U)
    fall_line = np.hypot(DX - WF_U, DZ)

    cols = {}
    hrng = np.random.default_rng(SEED + 11)
    for name, h in HALLS.items():
        m = np.zeros((SZ, SX), dtype=np.float32) + 99.0
        for (px, pz, rad) in hall_columns(name, h, hrng):
            m = np.minimum(m, np.hypot(DX - px, DZ - pz) - rad)
        cols[name] = m
    portal_v, portal_u = {}, {}
    for name, angles in PORTALS.items():
        for a in angles:
            ca, sa = math.cos(math.radians(a)), math.sin(math.radians(a))
            portal_u[(name, a)] = DX * ca + DZ * sa
            portal_v[(name, a)] = np.abs(-DX * sa + DZ * ca)
    sunder_v = np.abs(DX + 2.2 * np.sin(UN / 15.0))

    for yi in range(SY):
        y = Y0 + yi
        d = RIM - y
        a_, b_, c_, m_ = nA.layer(yi), nB.layer(yi), nC.layer(yi), nD.layer(yi)
        ro = np.minimum(outer_base(d) + strata[yi] + 8.0 * a_ + 2.5 * b_ + flute, 143.0)
        if y > RIM:
            solid = (y <= H) & (R < ro - 0.45 * (y - RIM))
        else:                                  # straight down to the floor of the world
            solid = R < ro

        # rock by depth: light stone above, deepslate below, a few darker bands near the bottom
        t = d + 7.0 * c_
        band = np.floor((t + 2.0 * b_) / 4.0).astype(np.int64)
        hsh = noise.hash01(band, 7, 11, SEED)
        ids = np.where(hsh < 0.17, ANDESITE, np.where(hsh < 0.27, TUFF, STONE))
        deep = (b_ * 0.5 + 0.5) < smooth(t, 62.0, 96.0)
        ids = np.where(deep, np.where(hsh < 0.12, TUFF, np.where(hsh < 0.26, CDEEP, DEEP)), ids)
        dark = (t > 185) & (hsh > 0.86)
        ids = np.where(dark, np.where(hsh > 0.93, BASALT, BLACK), ids)
        ids = np.where(solid, ids, 0).astype(np.uint16)

        air = np.zeros((SZ, SX), dtype=bool)
        if F4 < y <= RIM:                      # the shaft, with the pit steps at the top
            if d > 36:                         # raw rock, never tighter than the lift needs: lumps, flutes, and
                rough = 2.2 * b_ + 2.5 * a_ + 2.4 * m_ + 1.1 * strata[yi]      # a ledge where the strata change
                rs = funnel(d) + np.maximum(rough, -1.0)
            elif d >= 35:                      # the floor of station 1 and the course under it: as drawn
                rs = funnel(d) + np.clip(0.5 * (2.2 * b_ + 2.5 * a_ + 0.6 * strata[yi]), -0.5, 1.0)
            else:
                rs = pit_radius(d, a_, b_, m_)
            air |= (R < rs) & ~pier_at(d, b_, m_)
        if FLOOR < y <= F4:                    # the shelf of the Undercroft plaza, the cavern under it
            rc = cavern_radius(y) + 3.5 * a_ + 1.5 * b_
            air |= (y < shelf_bottom) & (R < rc)
            # crystal veins in the cavern wall, more of them towards the floor: the Lullveins' light seeping up.
            # Placeholder block; the real thing is our own crystal prop.
            deepness = (F4 - y) / float(F4 - FLOOR)
            vein = (R < rc + 2.5) & (R >= rc - 0.5) & (c_ > 0.70 - 0.22 * deepness) & (b_ > 0.22) & (y < F4 - 24)
            ids[vein & (ids != 0)] = CRYSTAL
            air |= (lift_line < 5.2) | (fall_line < 1.6)
            if y < shelf_bottom.min() + 30:
                air |= (lift_line < 4.0) | (fall_line < 2.5)

        for f, depth in ((F1, 35), (F2, 80), (F3, 125), (F4, 170)):   # station rings
            if f < y <= f + 7:
                r0 = funnel(depth)
                width = LEDGE_W - 2 * max(0, y - f - 5)           # the ceiling comes down towards the back
                air |= (R >= r0 - 1.5) & (R < r0 + width + 0.8 * b_)
                if (y - f) <= 4 and f != F4:                      # doorway to the lift stage, through the rib
                    air |= (np.abs(DX) <= 2.2) & (UN > 22.0) & (UN < r0 + 2)

        for name, h in HALLS.items():
            f = h["f"]
            if not (f < y <= f + h["h"] + 3):
                continue
            an = adiff(TH, h["th"]) / h["hw"] + 0.10 * b_
            rc_, half = (h["r1"] + h["r2"]) / 2.0, (h["r2"] - h["r1"]) / 2.0
            rn = (R - rc_) / half + 0.14 * b_
            rough = 0.35 * a_ if h["style"] == "blobby" else 0.0
            ceil = h["h"] * np.minimum(1.0, 1.7 * (1 - np.abs(an) ** 3)) * np.minimum(1.0, 0.45 + 2.0 * (1 - np.abs(rn)))
            ceil = ceil * (1 + rough) + 1.5 * b_
            inside = (np.abs(an) < 1) & (np.abs(rn) < 1) & ((y - f) <= np.maximum(ceil, 3.0))
            flare = 1.6 * max(0.0, 1 - (y - f) / 3.0) + 1.6 * max(0.0, 1 - (f + h["h"] - y) / 4.0)
            inside &= cols[name] > flare
            air |= inside
            for a in PORTALS[name]:
                if (y - f) <= 5:
                    r0 = funnel(RIM - f)
                    wdt = 2.2 if (y - f) <= 4 else 1.2
                    air |= (portal_v[(name, a)] <= wdt) & (portal_u[(name, a)] > r0 + LEDGE_W - 2) \
                        & (portal_u[(name, a)] < h["r1"] + 4)

        if F3 < y <= F3 + 40:                  # Sunder Cut: one tall slot out through the north wall
            hgt = (y - F3) / 40.0
            wdt = (4.6 + 1.3 * b_ + 0.8 * a_) * (1.0 - 0.75 * hgt ** 2)
            air |= (sunder_v < wdt) & (UN > funnel(125) + LEDGE_W - 2)

        ids[air] = 0
        B[yi] = ids

    return w


# ---------------------------------------------------------------------------------------------- dressing
def mixed(w, f, mask, mix, seed):
    """Set the floor layer f to a weighted mix of states where mask holds and there is a floor to pave."""
    layer = w.blocks[f - Y0]
    h = noise.hash01(XI, np.zeros_like(XI) + f, ZI, SEED + seed)
    total = float(sum(wt for _, wt in mix))
    acc = 0.0
    todo = mask & (layer != 0)
    for state, wt in mix:
        lo, acc = acc, acc + wt / total
        if state is not None:
            layer[todo & (h >= lo) & (h < acc)] = w.id(state)


def rails(w, f, region, wall):
    """A wall on every floor cell of the region that has a drop of three or more next to it."""
    b = w.blocks
    flo, above = b[f - Y0], b[f + 1 - Y0]
    drop = (flo == 0) & (b[f - 1 - Y0] == 0) & (b[f - 2 - Y0] == 0)
    near = np.zeros_like(drop)
    near[1:, :] |= drop[:-1, :]
    near[:-1, :] |= drop[1:, :]
    near[:, 1:] |= drop[:, :-1]
    near[:, :-1] |= drop[:, 1:]
    edge = region & (flo != 0) & (above == 0) & near
    above[edge] = w.id(wall)
    return edge


PAVE_TOWN = [("stone_bricks", 46), ("cobblestone", 24), ("andesite", 14), ("gravel", 8), ("cracked_stone_bricks", 8)]
PAVE_FINE = [("stone_bricks", 60), ("polished_andesite", 22), ("cracked_stone_bricks", 10), ("cobblestone", 8)]
PAVE_DEEP = [("deepslate_bricks", 44), ("cobbled_deepslate", 28), ("deepslate_tiles", 16), ("tuff", 6),
             ("cracked_deepslate_bricks", 6)]


def shallow(d):
    return d < 70


def road_points():
    """The Haul Road as a list of (depth, radius, angle, zone): down the pit, then a gallery in the shaft wall.
    It drops half a block per block walked and is level on each station ring."""
    pts = []
    th = math.radians(-103.0)                 # starts on the rim next to the headframe pier, runs west
    step = 0.25

    def run(length, depth_of, rho_of, zone):
        nonlocal th
        for i in range(int(round(length / step))):
            s = i * step
            rho = rho_of(s)
            pts.append((depth_of(s), rho, th, zone))
            th -= step / rho

    run(70, lambda s: s / 2, lambda s: 52.5 - 0.25 * s, "pit")
    run(18, lambda s: 35.0, lambda s: 35.0 - 5.5 * float(smooth(s, 0, 18)), "flat")
    for d0 in (35, 80, 125):
        run(90, lambda s, d0=d0: d0 + s / 2, lambda s, d0=d0: funnel(d0 + s / 2) + 2.5, "notch")
        # level stretch on the ring; at station 2 it is long enough to pass the lift door before it dips again
        run({35: 30, 80: 16, 125: 6}[d0], lambda s, d0=d0: d0 + 45.0, lambda s, d0=d0: funnel(d0 + 45) + 2.5, "flat")
    return pts


def haul_road(w):
    pts = road_points()
    # The road winds round the shaft more than twice, so below station 2 it runs under its own upper turn: a cell
    # of the plan belongs to a lap, and each lap of it is built (until 2026-12-05 only the first one was, and the
    # road ended in the rock at depth 104).
    cells, para, opening = {}, {}, {}
    arrive, hangs = {}, []

    def claim(book, xz, s, value):
        lap = 0
        while (xz, lap) in book and abs(book[(xz, lap)][1] - s) > 60.0:
            lap += 1
        book.setdefault((xz, lap), value)

    for i, (d, rho, th, zone) in enumerate(pts):
        s = i * 0.25
        h2 = 2 * (RIM + 1) - int(2 * d + 0.5)
        ca, sa = math.cos(th), math.sin(th)
        if zone == "flat":
            arrive.setdefault(int(d), math.degrees(th))

        def cell(wv):
            return (int(math.floor(CX + (rho + wv) * ca)), int(math.floor(CZ + (rho + wv) * sa)))

        for k in range(-5, 6):
            claim(cells, cell(k * 0.5), s, (h2, s, zone, abs(k * 0.5), d))
        if zone == "notch":
            if i % 40 == 0:                                   # a lamp under the gallery's roof every ten blocks
                hangs.append((cell(1.5), h2))
            for wv in (-3.0, -3.5):
                claim(para, cell(wv), s, (h2, s, d))
            for wv in (-4.0, -4.5, -5.0, -5.5):
                claim(opening, cell(wv), s, (h2, s, d))

    def same_lap(book, xz, s):
        return any(k[0] == xz and abs(v[1] - s) <= 60.0 for k, v in ((kk, book[kk]) for kk in ((xz, 0), (xz, 1), (xz, 2))
                                                                      if kk in book))

    para = {k: v for k, v in para.items() if not same_lap(cells, k[0], v[1])}
    opening = {k: v for k, v in opening.items()
               if not same_lap(cells, k[0], v[1]) and not same_lap(para, k[0], v[1])}
    plan = {k[0] for k in cells}
    cells = [(k[0], v) for k, v in cells.items()]
    w.road_plan = [(xz, v[0], v[1], v[2]) for xz, v in cells]
    para = [(k[0], v) for k, v in para.items()]
    opening = [(k[0], v) for k, v in opening.items()]

    def mats(d, x, z):
        r = noise.hash01(x, 3, z, SEED + 41)
        if shallow(d):
            return ("stone_bricks" if r < 0.6 else "cobblestone", "stone_brick_slab" if r < 0.6 else "cobblestone_slab",
                    "cobblestone_wall", "stone")
        return ("deepslate_bricks" if r < 0.6 else "cobbled_deepslate",
                "deepslate_brick_slab" if r < 0.6 else "cobbled_deepslate_slab", "cobbled_deepslate_wall", "deepslate")

    for (x, z), (h2, s, zone, aw, d) in cells:
        n, odd = h2 // 2, h2 % 2
        full, slab, _, rock = mats(d, x, z)
        w.set(x, n - 1, z, full)
        if odd:
            w.set(x, n, z, slab + "[type=bottom]")
        for y in range(n + odd, n + (6 if aw < 1.6 else 5)):
            w.set(x, y, z, "air")
        for y in range(n - 2, n - 2 - (10 if zone == "pit" else 8), -1):
            if not w.is_air(x, y, z):
                break
            w.set(x, y, z, rock)
    posts = []
    for (x, z), (h2, s, d) in para:
        n, odd = h2 // 2, h2 % 2
        full, _, wall, rock = mats(d, x, z)
        top = n + odd                           # the parapet stands on a full block
        for y in range(top - 3, top):
            w.set(x, y, z, full if y == top - 1 else rock)
        if int(s) % 8 < 2:
            for y in range(top, n + 6):
                w.set(x, y, z, rock)
            continue
        w.set(x, top, z, wall)
        for y in range(top + 1, n + 5):
            w.set(x, y, z, "air")
        if int(s) % 8 == 5 and int(s * 4) % 4 == 0:
            posts.append((x, top + 1, z))
    for (x, z), (h2, s, d) in opening:
        if int(s) % 8 < 2:
            continue
        n = h2 // 2
        for y in range(n + 1, n + 5):
            w.set(x, y, z, "air")
    for (x, z), (h2, s, zone, aw, d) in cells:       # railing where the pit ramp has a drop beside it
        if zone != "pit":
            continue
        n, odd = h2 // 2, h2 % 2
        full, _, wall, _ = mats(d, x, z)
        for ox, oz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            if (x + ox, z + oz) in plan:
                continue
            if all(w.is_air(x + ox, y, z + oz) for y in range(n - 3, n + 2)):
                if odd:
                    w.set(x, n, z, full)
                w.set(x, n + odd, z, wall)
                if int(s) % 10 == 0 and int(s * 4) % 4 == 0:
                    posts.append((x, n + odd + 1, z))
                break
    for (x, y, z) in posts:
        if w.is_air(x, y, z):
            w.set(x, y, z, "lantern[hanging=false]")
    for (x, z), h2 in hangs:
        for y in range(h2 // 2 + 5, h2 // 2 + 2, -1):
            if w.is_air(x, y, z) and not w.is_air(x, y + 1, z):
                w.set(x, y, z, "lantern[hanging=true]")
                break
    d0, rho0, th0, _ = pts[0]
    w.mark("haul_road_top", int(CX + rho0 * math.cos(th0)), RIM + 1, int(CZ + rho0 * math.sin(th0)))
    # a mark on the road every five blocks of depth: check.py then proves the road is there all the way down
    for dd in range(5, int(pts[-1][0]) + 1, 5):
        d, rho, th, _ = min(pts, key=lambda q: abs(q[0] - dd))
        w.mark("road_%03d" % dd, int(math.floor(CX + rho * math.cos(th))), RIM + 1 - int(d + 0.5),
               int(math.floor(CZ + rho * math.sin(th))))
    return arrive


def road_proof(w):
    """The Haul Road as it stands after every later step: each cell of its plan must still carry the footing the
    road gave it (a railing or a lamp on it is fine) and, where it climbs, three clear blocks above. Anything else
    is a thing built into the road, and the build stops with the list."""
    wrong = []
    for (x, z), h2, s, zone in w.road_plan:
        n, odd = h2 // 2, h2 % 2
        if "_wall" in w.get(x, n + odd, z) or "_wall" in w.get(x, n + 1, z):
            continue                                    # a railing post stands on this cell
        foot = w.get(x, n, z) if odd else w.get(x, n - 1, z)
        if odd and not ("_slab" in foot and "type=bottom" in foot):
            wrong.append((round(s, 1), x, n, z, "footing", foot))
            continue
        if not odd and (w.is_air(x, n - 1, z) or "_slab" in foot and "type=bottom" in foot):
            wrong.append((round(s, 1), x, n - 1, z, "footing", foot))
            continue
        if zone == "flat":
            continue                                    # on a ring the road is the ledge: posts and frames stand there
        for y in range(n + odd, n + odd + 3):
            name = w.name(x, y, z)
            if not (w.is_air(x, y, z) or name in ("light", "rail") or "lantern" in name):
                wrong.append((round(s, 1), x, y, z, "in the way", w.get(x, y, z)))
                break
    if wrong:
        wrong.sort()
        print("BUILT INTO THE HAUL ROAD (%d cells):" % len(wrong))
        for row in wrong[:40]:
            print("  s %6.1f  %d %d %d  %s: %s" % row)
        sys.exit(1)
    return len(w.road_plan)


def lift(w):
    """The lift's line below the rim: two guide chains down the whole shaft (the cage, a prop of the plugin, runs
    between them), a stage at every stop, its lamps in the dark. The Headframe and the deck at the top are part of
    the town (town.py)."""
    for x in (51, 55):
        w.fill(x, FLOOR + 5, 540, x, RIM - 1, 540, "chain[axis=y]")
    for name, f in (("s1", F1), ("s2", F2), ("s3", F3), ("s4", F4)):
        w.fill(51, f, 537, 55, f, 538, "spruce_planks")
        w.mark(name + "_lift", 53, f + 1, 537)
    for y in range(FLOOR + 8, F4 - 14, 7):                                  # the lift's own lamps, as light on its line
        w.set(53, y, 542, "light[level=11]")
    # buntons: every eight blocks a beam across the rib's face that holds the two guides, a lamp under every
    # second one, so the eye can count the depth on the way down
    n = 0
    for y in range(RIM - 18, F4 + 5, -8):
        if any(-4 <= y - f <= 6 for f in (F1, F2, F3, F4)):
            continue
        if sum(not w.is_air(x, y, 536) for x in range(50, 57)) < 5:
            continue
        for x in range(50, 57):
            if w.is_air(x, y, 536):
                w.set(x, y, 536, "dark_oak_log[axis=z]")
            w.set(x, y, 537, "dark_oak_log[axis=x]")
        for x in (51, 55):
            w.fill(x, y, 538, x, y, 539, "dark_oak_log[axis=z]")
        if n % 2 == 0:
            w.set(53, y - 1, 537, "lantern[hanging=true]")
        n += 1
    w.mark("floor_lift", 53, FLOOR + 1, 543)


def water(w):
    """Pond on the rim, the stream over the pit steps, one thin fall down the shaft, through the plaza, to the floor."""
    src, fall = "water[level=0]", "water[level=8]"
    air = w.id("air")
    b = w.blocks
    edge = noise.value(XI, ZI, 6, SEED + 51)
    pond = np.hypot(DX - 84.0, DZ * 1.15) < 7.5 + 2.5 * edge
    b[RIM - Y0][pond] = w.id(src)
    b[RIM + 1 - Y0][pond] = air
    b[RIM - 1 - Y0][pond] = w.id("gravel")

    def put(x, y, z, state):
        b[y - Y0, z - Z0, x - X0] = w.id(state)

    for dx in range(76, 49, -1):                                             # the stream to the pit
        zc = 0 if dx < 58 else int(round(1.7 * math.sin(dx / 6.5)))
        for z in range(560 + zc - 1, 560 + zc + 2):
            put(53 + dx, RIM, z, src)
            put(53 + dx, RIM + 1, z, "air")
            put(53 + dx, RIM - 1, z, "gravel")
    steps = [(49, RIM, RIM - 9), (44, RIM - 9, RIM - 18), (39, RIM - 18, RIM - 27), (34, RIM - 27, F1)]
    for dx, y_top, y_floor in steps:                                         # falls and channels on the benches
        last = dx - 5 if y_floor != F1 else 27
        for z in (559, 560, 561):
            for y in range(y_floor + 1, y_top + 1):
                put(53 + dx, y, z, fall)
            for dxx in range(dx, last - 1, -1):
                put(53 + dxx, y_floor, z, src)
                put(53 + dxx, y_floor + 1, z, "air")
    for dx in range(26, 21, -1):                                             # the wooden flume out over the shaft
        for z in (559, 560, 561):
            put(53 + dx, F1 - 1, z, "spruce_planks")
        put(53 + dx, F1, 559, "spruce_planks")
        put(53 + dx, F1, 561, "spruce_planks")
        put(53 + dx, F1, 560, src)
        put(53 + dx, F1 + 1, 559, "air")
        put(53 + dx, F1 + 1, 561, "air")
    for y in range(F4 + 1, F1 + 1):
        put(74, y, 560, fall)
    pool = (np.hypot(DX - WF_U, DZ) < 4.6) & (np.hypot(DX - WF_U, DZ) >= 1.6)   # basin on the plaza
    b[F4 - Y0][pool] = w.id(src)
    b[F4 + 1 - Y0][np.hypot(DX - WF_U, DZ) < 5.6] = air
    for y in range(FLOOR + 1, F4 + 1):
        put(74, y, 560, fall)
    b[FLOOR - Y0][np.hypot(DX - WF_U, DZ) < 6.2 + 1.5 * edge] = w.id(src)     # pool on the floor
    # the outer fall: a spring in the crags, a short run to the edge, then down the outer wall in stages
    ca, sa = math.cos(math.radians(OUTER_FALL)), math.sin(math.radians(OUTER_FALL))
    spring = np.hypot(DX - 106 * ca, DZ - 106 * sa) < 4.5 + 1.5 * edge
    b[RIM - Y0][spring & (b[RIM - 1 - Y0] != 0)] = w.id(src)
    for y in range(RIM + 1, RIM + 14):
        b[y - Y0][np.hypot(DX - 106 * ca, DZ - 106 * sa) < 6.5] = air

    def run_at(rr):
        return [(int(math.floor(CX + rr * ca - k * sa)), int(math.floor(CZ + rr * sa + k * ca))) for k in (-1, 0, 1)]

    seen = {}

    def free(cells, y, depth):
        """Nothing under these cells for `depth` blocks, judged before this stream built anything there."""
        for x, z in cells:
            if (x, y, z) not in seen:
                seen[(x, y, z)] = not b[max(0, y - depth - Y0):y - Y0, z - Z0, x - X0].any()
        return all(seen[(x, y, z)] for x, z in cells)

    rr, level, first = 108.0, RIM, True
    for _ in range(40):
        while rr < 158 and not free(run_at(rr), level, 2):          # run outwards in a channel until the edge
            for x, z in run_at(rr):
                if b[level - 1 - Y0, z - Z0, x - X0] == 0:
                    put(x, level - 1, z, "andesite" if level > 20 else "cobbled_deepslate")
                put(x, level, z, src)
                b[level + 1 - Y0:level + 4 - Y0, z - Z0, x - X0] = air
            rr += 0.5
        cells = run_at(rr)
        if first:
            w.mark("outer_fall", cells[1][0], RIM + 1, cells[1][1])
            first = False
        y = level
        while y >= Y0 and all(b[y - Y0, z - Z0, x - X0] == 0 or (x, z) in cells and y == level for x, z in cells):
            for x, z in cells:
                put(x, y, z, fall)
            y -= 1
        if y < Y0 + 2:
            break
        level = y                                                    # landed on a bulge of the wall: go on from there
    w.mark("pond", 137, RIM + 1, 560)
    w.mark("fall_top", 80, F1 + 1, 560)
    w.mark("floor_pool", 74, FLOOR + 1, 560)


def lamp_post(w, x, y, z, wall, lamp="lantern[hanging=false]", height=2, glow=0):
    """A lamp on a post. glow > 0 adds invisible light blocks around it, the way our lamp props carry their light:
    a single lantern only reaches a few blocks, a hall needs more."""
    for i in range(height):
        w.set(x, y + i, z, wall)
    w.set(x, y + height, z, lamp)
    for ox, oz in ((glow, 0), (-glow, 0), (0, glow), (0, -glow)) if glow else ():
        if w.is_air(x + ox, y + height, z + oz):
            w.set(x + ox, y + height, z + oz, "light[level=14]")


RUBBLE = [("gravel", 34), ("cobblestone", 30), ("andesite", 20), ("tuff", 10), ("mossy_cobblestone", 6)]


def pit_dress(w):
    """What a worked pit leaves behind: the soil under the town shows in the top of the first face, rubble lies at
    the foot of the faces (heaps of it under the scars), and three old adits somebody gave up are still open."""
    b = w.blocks
    air = 0
    calm = np.where(DX > 0, smooth(np.abs(DZ), 6.0, 14.0), 1.0) * np.where(UN > 0, smooth(np.abs(DX), 16.0, 28.0), 1.0)

    def grow(m, n):
        out = m.copy()
        for _ in range(n):
            g = out.copy()
            g[1:, :] |= out[:-1, :]
            g[:-1, :] |= out[1:, :]
            g[:, 1:] |= out[:, :-1]
            g[:, :-1] |= out[:, 1:]
            out = g
        return out

    def mix_at(y, mask, mix, seed):
        layer = b[y - Y0]
        h = noise.hash01(XI, np.zeros_like(XI) + y, ZI, SEED + seed)
        total = float(sum(wt for _, wt in mix))
        acc = 0.0
        for state, wt in mix:
            lo, acc = acc, acc + wt / total
            layer[mask & (h >= lo) & (h < acc)] = w.id(state)

    # the soil band: three courses under the paving, where the pit cut through the ground the town stands on
    for k, y in enumerate((RIM - 1, RIM - 2, RIM - 3)):
        open_ = (b[y - Y0] == air) & (R < 56)
        band = (b[y - Y0] != air) & grow(open_, 2 if k < 2 else 1) & (R > 40) & (calm > 0.4)
        mix_at(y, band, [("coarse_dirt", 40), ("dirt", 22), ("gravel", 20), ("rooted_dirt", 8), ("cobblestone", 10)], 131 + k)

    # rubble at the foot of the faces: highest against the rock, running out over the bench
    lump = noise.fbm(XI, ZI, 7, 2, SEED + 141)
    patch = noise.fbm(XI, ZI, 19, 2, SEED + 142)
    for k, d in enumerate((9, 18, 27)):
        f = RIM - d
        floor = (b[f - Y0] != air) & (b[f + 1 - Y0] == air) & (R < PIT[k][2] + 9) & (R > PIT[k][2] - 9)
        face = (b[f + 1 - Y0] != air) & (b[f + 2 - Y0] != air) & (b[f + 3 - Y0] != air)
        dist = np.full(R.shape, 9.0)
        reach = face.copy()
        for n in range(1, 6):
            nxt = grow(reach, 1)
            dist[nxt & ~reach] = n
            reach = nxt
        amount = np.clip(patch * 2.2 + 0.15, 0, 1) * 3.4 + 0.9 * lump
        for kk, ang in ROCKFALLS:               # the heap under a scar
            if kk == k:
                arc = np.radians(np.abs(adiff(TH, ang))) * PIT[k][2]
                amount = np.maximum(amount, 5.6 * np.exp(-(arc / 6.5) ** 2) + 0.9 * lump)
        high = np.floor(np.clip(amount - 1.05 * (dist - 1), 0, 5) * (calm > 0.5)).astype(int)
        high[~floor] = 0
        for n in range(1, 6):
            mix_at(f + n, (high >= n) & (b[f + n - Y0] == air), RUBBLE, 150 + 7 * k + n)

    # old adits: a few blocks into the face, a timber set at the mouth (works.py lights them)
    w.old_adits = []
    for bench, side, off in OLD_ADITS:
        f = RIM - 9 * bench
        dx, dz = {"south": (0, 1), "west": (-1, 0)}[side]
        px, pz = (int(CX) + off, int(CZ)) if dz else (int(CX), int(CZ) + off)
        for _ in range(70):                     # walk out from the axis to the face of this bench
            if b[f + 1 - Y0, pz - Z0, px - X0] != air and b[f + 2 - Y0, pz - Z0, px - X0] != air \
                    and math.hypot(px - CX, pz - CZ) > PIT[bench][2] - 4:
                break
            px, pz = px + dx, pz + dz
        length = 6 + (bench + off) % 3
        for i in range(-1, length):
            for s in (-1, 0, 1):
                x, z = px + dx * i + (s if dz else 0), pz + dz * i + (s if dx else 0)
                rough = noise.hash01(x, f, z, SEED + 171)
                for y in range(f + 1, f + (4 if s == 0 or rough < 0.6 or i < 1 else 3)):
                    b[y - Y0, z - Z0, x - X0] = air
                if b[f - Y0, z - Z0, x - X0] != air:
                    b[f - Y0, z - Z0, x - X0] = w.id("gravel" if rough < 0.35 else ("cobblestone" if rough < 0.6 else "andesite"))
        w.old_adits.append((px, f, pz, dx, dz, length))


def town(w):
    """The ground of the rim: grass, gravel and rock, the paving of the ring street, the pier and the landing,
    and the small rock of Wick's Bench. What stands on it is town.py."""
    b = w.blocks
    top = b[RIM - Y0]
    flat = (top != 0) & (b[RIM + 1 - Y0] == 0)
    pier = (np.abs(DX) <= 8.0) & (UN >= 23.5) & (UN < 51)
    spoke = (np.abs(DX) <= 2.6) & (UN > 50) & (UN < 73)
    plaza = np.hypot(XI - LANDING[0], ZI - LANDING[1]) < 7.6
    ring = (R < 58.6)
    g = noise.fbm(XI, ZI, 18, 3, SEED + 61)
    ground = flat & ~ring & ~pier & ~spoke & ~plaza
    mixed(w, RIM, ground & (g > -0.14), [("grass_block", 1)], 62)
    mixed(w, RIM, ground & (g <= -0.14) & (g > -0.24), [("grass_block", 45), ("gravel", 35), ("coarse_dirt", 20)], 63)
    mixed(w, RIM, ground & (g <= -0.24), [("gravel", 55), ("stone", 25), ("andesite", 20)], 64)
    soft = ground & (g > -0.24)
    for y in (RIM - 1, RIM - 2):
        b[y - Y0][soft & (b[y - Y0] != 0)] = w.id("dirt")
    mixed(w, RIM, flat & ring & ~pier, PAVE_TOWN, 65)
    mixed(w, RIM, flat & (pier | spoke | plaza), PAVE_FINE, 66)
    # crag tops: some grass, so the rim is not one grey wall
    hh = (H.astype(np.int64) - Y0)
    zi, xi = np.nonzero((H > RIM) & (g > 0.05))
    sel = b[hh[zi, xi], zi, xi] != 0
    b[hh[zi, xi][sel], zi[sel], xi[sel]] = w.id("grass_block")

    # the pad where the Origin pad sets you down (the pad plugin knows this block)
    w.fill(52, RIM, 481, 55, RIM, 483, "slime_block")

    # Wick's Bench: an outcrop with the lesson ore in its face, twenty blocks from Old Wick
    bx, bz = 77, 486
    lump = noise.fbm(XI, ZI, 5, 2, SEED + 67)
    dist = np.hypot((XI - bx) / 7.5, (ZI - bz) / 6.0)
    knob = np.round(6.0 * np.clip(1.0 - dist ** 2.4, 0, 1) * (0.75 + 0.9 * lump) + 0.2)
    for (z_, x_) in zip(*np.nonzero(knob > 0)):
        for y in range(RIM + 1, RIM + 1 + int(knob[z_, x_])):
            r = noise.hash01(int(x_), y, int(z_), SEED)
            b[y - Y0, z_, x_] = w.id("stone" if r < 0.62 else ("andesite" if r < 0.9 else "cobblestone"))
    ore = 0
    for (z_, x_) in zip(*np.nonzero((knob > 0) & (XI < bx - 1))):
        for y in (RIM + 1, RIM + 2, RIM + 3):
            if b[y - Y0, z_, x_] != 0 and b[y - Y0, z_, x_ - 1] == 0 and ore < 12 \
                    and noise.hash01(int(x_), y, int(z_), SEED + 5) < 0.55:
                b[y - Y0, z_, x_] = w.id("coal_ore" if ore % 3 else "copper_ore")
                ore += 1
    w.mark("wicks_bench", bx - 8, RIM + 1, bz)


def stations(w):
    """Paving, railings and lamps of the pit steps, the three ring ledges and the Undercroft plaza."""
    b = w.blocks

    def floor_mask(f):
        return (b[f - Y0] != 0) & (b[f + 1 - Y0] == 0)

    for d in (9, 18, 27):                                                     # the working benches of The Terraces
        f = RIM - d
        mixed(w, f, floor_mask(f) & (R < funnel(d - 1) + 5.5), [(None, 60), ("gravel", 22), ("cobblestone", 18)], 70 + d)
    for name, f, depth in (("s1", F1, 35), ("s2", F2, 80), ("s3", F3, 125)):
        r0 = funnel(depth)
        mixed(w, f, floor_mask(f) & (R < r0 + LEDGE_W + 1.5), PAVE_TOWN if depth < 70 else PAVE_DEEP, 80 + depth)
        wall = "cobblestone_wall" if depth < 70 else "cobbled_deepslate_wall"
        rails(w, f, R < r0 + 3.5, wall)
        for k in range(12):
            a = math.radians(k * 30 + depth)
            x, z = int(math.floor(CX + (r0 + 0.5) * math.cos(a))), int(math.floor(CZ + (r0 + 0.5) * math.sin(a)))
            for ox, oz in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
                if "_wall" in w.get(x + ox, f + 1, z + oz):
                    w.set(x + ox, f + 2, z + oz, wall)
                    w.set(x + ox, f + 3, z + oz, "lantern[hanging=false]")
                    break
        a = math.radians(-60.0)
        w.mark(name + "_bell", int(CX + (r0 + 5) * math.cos(a)), f + 1, int(CZ + (r0 + 5) * math.sin(a)))
    # the Undercroft plaza: the shaft seems to end here, the lift goes on through the hole
    ring = (np.floor(R).astype(int) % 6 == 0) | (R > 23.0) & (R < 24.5)
    plaza = floor_mask(F4) & (R < 34.5)
    mixed(w, F4, plaza & ~ring, [("tuff_bricks", 50), ("polished_tuff", 28), ("deepslate_bricks", 14), ("tuff", 8)], 91)
    mixed(w, F4, plaza & ring, [("polished_deepslate", 1)], 92)
    rails(w, F4, R < 27, "cobbled_deepslate_wall")
    w.mark("s4_bell", 53, F4 + 1, 566)
    w.mark("throat", 53, F4 + 1, 546)
    # rim: railing around the pit and along the pier
    rails(w, RIM, (R < 53) | ((np.abs(DX) <= 8.0) & (UN >= 23.5) & (UN < 51)), "cobblestone_wall")
    rim1 = b[RIM + 1 - Y0]
    rim1[(np.abs(DX) <= 4.6) & (UN > 22) & (UN < 25) & (rim1 == w.id("cobblestone_wall"))] = 0


def halls(w):
    """Raw floors, lamps and names of the dig places; the lava cracks of the Emberseam; Sunder Cut's window."""
    b = w.blocks
    crack = np.abs(noise.fbm(XI, ZI, 11, 2, SEED + 71))
    for name, h in HALLS.items():
        f = h["f"]
        inside = (np.abs(adiff(TH, h["th"])) < h["hw"] + 3) & (R > h["r1"] - 2) & (R < h["r2"] + 2)
        floor = inside & (b[f - Y0] != 0) & (b[f + 1 - Y0] == 0)
        if h["style"] == "seam":
            lava = floor & (crack < 0.045) & (R > h["r1"] + 4)
            hot = floor & (crack < 0.13) & ~lava
            b[f - Y0][lava] = w.id("lava[level=0]")
            b[f - 1 - Y0][lava] = w.id("smooth_basalt")
            mixed(w, f, hot, [("smooth_basalt", 45), ("magma_block", 25), ("blackstone", 30)], 72)
            mixed(w, f, floor & ~lava & ~hot, [(None, 50), ("smooth_basalt", 25), ("blackstone", 25)], 73)
        else:
            mixed(w, f, floor, [(None, 62), ("gravel", 20), ("tuff", 10), ("cobbled_deepslate", 8)], 74)
        rr = h["r1"] + 6
        n = 0
        while rr < h["r2"] - 3:
            steps = max(1, int(math.radians(2 * h["hw"]) * rr / 10))
            for i in range(steps):
                a = math.radians(h["th"] - h["hw"] + (i + 0.5) * 2 * h["hw"] / steps)
                x, z = int(math.floor(CX + rr * math.cos(a))), int(math.floor(CZ + rr * math.sin(a)))
                if w.get_id(x, f, z) != 0 and all(w.is_air(x, f + j, z) for j in (1, 2, 3, 4)) \
                        and "lava" not in w.get(x, f, z):
                    import works
                    works.pit_lamp(w, x, f + 1, z, (1, 0) if n % 2 else (0, 1), glow=4)
                    n += 1
            rr += 9
        a = math.radians(h["th"])
        rm = (h["r1"] + h["r2"]) / 2
        w.mark(name, int(CX + rm * math.cos(a)), f + 1, int(CZ + rm * math.sin(a)))
    for k, un in enumerate(range(38, 104, 6)):                                # Sunder Cut: lamps on both walls in turn
        x = int(math.floor(CX - 2.2 * math.sin(un / 15.0)))
        z = int(math.floor(CZ - un))
        for ox in ((3, 2, 1, 0) if k % 2 else (-3, -2, -1, 0)):
            if w.get_id(x + ox, F3, z) != 0 and w.is_air(x + ox, F3 + 1, z) and w.is_air(x + ox, F3 + 2, z):
                w.set(x + ox, F3 + 1, z, "cobbled_deepslate_wall")
                w.set(x + ox, F3 + 2, z, "lantern[hanging=false]")
                break
    w.mark("sunder_cut", 53, F3 + 1, int(CZ - 55))
    for un in range(120, 60, -1):
        if w.get_id(53, F3, int(CZ - un)) != 0:
            w.mark("sunder_window", 53, F3 + 1, int(CZ - un))
            break


def floor(w):
    """The floor of the cavern: Last Lamp, Kalle's Chain Shaft, where the lift sets down."""
    b = w.blocks
    fl = (b[FLOOR - Y0] != 0) & (b[FLOOR + 1 - Y0] == 0) & (R < 44)
    mixed(w, FLOOR, fl, [("cobbled_deepslate", 34), ("deepslate", 30), ("gravel", 16), ("tuff", 12), ("smooth_basalt", 8)], 95)
    # the Last Lamp: one tall lamp, the only warm light down here
    lx, lz = 39, 574
    w.fill(lx, FLOOR + 1, lz, lx, FLOOR + 6, lz, "polished_deepslate_wall")
    for ox, oz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        w.set(lx + ox, FLOOR + 6, lz + oz, "dark_oak_fence")
        w.set(lx + ox, FLOOR + 5, lz + oz, "lantern[hanging=true]")
    w.set(lx, FLOOR + 7, lz, "lantern[hanging=false]")
    for ox, oz in ((4, 0), (-4, 0), (0, 4), (0, -4), (3, 3), (-3, 3), (3, -3), (-3, -3), (8, 0), (-8, 0), (0, 8), (0, -8)):
        if w.is_air(lx + ox, FLOOR + 4, lz + oz):
            w.set(lx + ox, FLOOR + 4, lz + oz, "light[level=14]")
    w.mark("last_lamp", lx, FLOOR + 1, lz + 2)


def own_lamps(w):
    """Every lantern on the isle is one of our lamp props (Robb 2026-12-05: "alles soll custom props haben"): the
    pieces above put a lantern block where a lamp belongs; here each becomes a miner's lamp (on a hook, or standing;
    blue by Kalle's shaft) with a light block in its cell."""
    import decor
    b = w.blocks
    n = 0
    for i, state in enumerate(list(w.palette)):
        name = state.split("[", 1)[0].replace("minecraft:", "")
        if name not in ("lantern", "soul_lantern"):
            continue
        hanging = "hanging=true" in state
        ys, zs, xs = np.nonzero(b == i)
        for y, z, x in zip(ys.tolist(), zs.tolist(), xs.tolist()):
            wx, wy, wz = x + X0, y + Y0, z + Z0
            w.set(wx, wy, wz, "air")
            if name == "soul_lantern":
                decor.lamp_stand(w, wx, wy, wz, kind="pit_lamp_stand_soul", light=11)
            elif hanging:
                decor.lamp_hang(w, wx, wy, wz)
            else:
                decor.lamp_stand(w, wx, wy, wz)
            n += 1
    return n


def dress(w):
    # exact spots for the plugin's config (see places.py); the lift's stops from the top down
    w.places = {"lift": {"x": 53.5, "z": 540.5, "stops": [
        {"id": "top", "y": RIM + 1, "exit": "53.5 %d 537.5 180" % (RIM + 1), "bell": None}]}}
    stations(w)
    town(w)
    pit_dress(w)
    arrive = haul_road(w)
    lift(w)
    water(w)
    halls(w)
    floor(w)
    import works
    works.build(w, {"RIM": RIM, "F": (F1, F2, F3, F4), "FLOOR": FLOOR, "funnel": funnel, "HALLS": HALLS,
                    "PORTALS": PORTALS, "LEDGE_W": LEDGE_W})
    import town as rim_town
    rim_town.build(w)
    import ores
    for zone, counts in ores.build(w, sys.modules[__name__]).items():
        print("ore %-15s %5d  %s" % (zone, sum(counts.values()), counts))
    if w.ore_stray:
        print("MINABLE DECORATION (the plugin would pay for these):", w.ore_stray[:20], len(w.ore_stray))
        sys.exit(1)
    print("lanterns that became our own lamps:", own_lamps(w))
    print("haul road proven clear, cells:", road_proof(w))
    return arrive



if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "out")
    world = build()
    arrive = dress(world)
    world.finalize()
    if "--export" not in sys.argv:
        import kit
        kit.standins(world)                    # the lamp props, as blocks the preview can draw
        world.finalize()
    world.dump(os.path.join(out, "dump"))
    with open(os.path.join(out, "isle.json"), "w", encoding="utf-8") as fh:
        json.dump({"axis": [CX, CZ], "rim": RIM, "stations": [F1, F2, F3, F4], "floor": FLOOR,
                   "road_arrives_at_angle": arrive, "ore": world.ore, "places": world.places,
                   "marks": world.marks}, fh, indent=1)
    print("dumped", world.blocks.shape, "palette", len(world.palette), "road arrives at", arrive)
