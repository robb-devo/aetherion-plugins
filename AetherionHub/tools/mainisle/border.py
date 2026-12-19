"""The Borderlands: the land behind the Long Watch.

The King's Road once ran from Lullvane to the royal moorings on the reach. When the King went over the Veil the
Council shut it: the Long Watch, a wall in two straight runs from the rim in the east round the north-west corner to
the rim in the south, with one gate. Behind it the land went bad. What stands there, along the road:

  Vex's Gate and the Mustering Yard (clear ground inside the gate, a line of stakes round it), Cinder's camp in the
  lee of the west wall, the Steel Field with the patrol's first wreck, the Rite Ring (the powder altar in its sunken
  arena), the toll house, the Ribcage (the road runs under a giant's ribs), the Sinkhole down into the Crypt
  (crypt.py), the far waste, the King's statue, the wayside shrine, the Last Gate, and beyond it the reach with the
  cut moorings and the causeway to the Veil Quay.

The wall's merlons look into the waste: what it keeps out is inside. Its top follows the ground in steps, so the
wall-walk can be walked from the east rim to the Colosseum's bastion. Monsters live only inside (places.py writes the
ground table from wall_mask); the eight wrecks of the lost patrol and the eight memories of the King's Road are props
Opus places on the marks this file leaves.
"""
import math

import numpy as np
from scipy import ndimage

import kit
import land
import plan as P
import rockwork
from build import Canvas, Mix, RoofMat, mix_set, stair, slab, pyramid_roof, gable_roof
from noise import Rng, hash01, value

WX, WZ, LX = P.WALL_X, P.WALL_Z, P.LAST_X
GX = P.VEX_GATE[0]
Y = 70                                           # the ground block at the gate and in the yard
RISE = 8                                         # the wall-walk lies this far over the ground
T_HALF = 4                                       # towers are nine square
VEX = (169, 22, "west")                          # Vex stands here; the safe yard is the 28 blocks round him
YARD_R = 26.5                                    # the yard's dry-stone ring
BARRACKS = (136, 8, 147, 11)                     # the watch house, leaning on the wall west of the gate
POST = (171, 19, 175, 25)                        # the guard post behind Vex
WELL = (154, 25)
GRAVES = (133, 16, 141, 38)                      # the watch's graveyard, in the corner the ring leaves
CAMP = (141, 66)                                 # Cinder's camp, in the lee of the west wall

# The masonry is graded, not speckled: dark footing, tuff and cobble below, dressed stone above; `age` (0 at the
# gate, 1 at the far ends) lets moss and cracks in.
FOOT = Mix([("cobbled_deepslate", 4), ("deepslate_bricks", 1.6), ("cobblestone", 1.6), ("mossy_cobblestone", 1.4),
            ("tuff", 1.0)], scale=1.8, seed=1303)
LOWER = Mix([("tuff_bricks", 4), ("cobblestone", 2.2), ("tuff", 1.4), ("andesite", 1.4), ("cobbled_deepslate", 1.0),
             ("mossy_cobblestone", 0.7)], scale=1.8, seed=1301)
MAIN = Mix([("stone_bricks", 7), ("andesite", 1.5), ("cobblestone", 0.9), ("tuff_bricks", 0.8),
            ("cracked_stone_bricks", 0.6)], scale=1.6, seed=1302)
OLD = Mix([("stone_bricks", 3), ("cobblestone", 2.4), ("mossy_stone_bricks", 1.8), ("cracked_stone_bricks", 1.6),
           ("andesite", 1.6), ("mossy_cobblestone", 1.4), ("tuff", 0.8)], scale=1.8, seed=1304)
WALK = Mix([("stone_bricks", 4), ("andesite", 2.2), ("cobblestone", 1.6), ("cracked_stone_bricks", 0.6)],
           scale=2.2, seed=1305)
RUBBLE = Mix([("cobblestone", 3), ("andesite", 2), ("mossy_cobblestone", 1.6), ("cobbled_deepslate", 1.4),
              ("gravel", 1.2), ("tuff", 1.0)], scale=1.7, seed=1307)
PAVE = Mix([("stone_bricks", 3), ("andesite", 3), ("cobblestone", 2.4), ("polished_andesite", 1.0),
            ("cracked_stone_bricks", 0.7)], scale=2.4, seed=1309)
ROOF = RoofMat("deepslate_tile", "deepslate_brick", share=0.18, ridge="deepslate_tile", seed=1311)
# the towers' caps (kit.cap: bell-cast, on a timber plate, a finial on the top), in the same slate
CAP = kit.SLATE.but(others=[("deepslate_brick", 0.18), ("cobbled_deepslate", 0.04)], seed=1311)
# the border's caps are not all slate: patched with what the watch could get
CAPMATS = (CAP, kit.SHINGLE.but(seed=1312), kit.REDWOOD.but(seed=1313), CAP.but(seed=1314), kit.REDTILE.but(seed=1315))
QUOIN = ("deepslate_bricks", "polished_tuff")
PARAPET = ("andesite_wall", "cobblestone_wall", "mossy_cobblestone_wall", "stone_brick_wall")
SOFT = ("air", "short_grass", "tall_grass", "fern", "large_fern", "dead_bush", "water")
YARDMIX = Mix([("packed_mud", 6), ("coarse_dirt", 2.2), ("gravel", 0.9), ("rooted_dirt", 0.5)],
              scale=3.4, seed=1361)
SODMIX = Mix([("grass_block", 5), ("moss_block", 1.6), ("podzol", 0.8), ("coarse_dirt", 0.8)], scale=2.6, seed=1363)
DRYWALL = ("cobblestone_wall", "mossy_cobblestone_wall", "andesite_wall", "cobblestone_wall")
TILES = ("deepslate_tile", "deepslate_tile", "deepslate_tile", "cobbled_deepslate")


def stone_at(x, y, z, base, top, age=0.0):
    """The wall's block at a cell: `base` the ground it stands on, `top` where it ends."""
    rel = y - base
    n = float(value(x * 0.9 + y * 0.35, z * 0.9 - y * 0.35, 4.0, 1331))
    if rel <= 1 or (rel == 2 and n > 0.55):
        return FOOT.at(x, y, z)
    if rel <= 2 + 0.26 * (top - base) + (n - 0.5) * 3.4:
        return LOWER.at(x, y, z)
    if hash01(x, y, z, 1333) < age * 0.75:
        return OLD.at(x, y, z)
    return MAIN.at(x, y, z)


def stone(w, x, y, z, base, top, age=0.0):
    w.set(x, y, z, stone_at(x, y, z, base, top, age))


def H(g, x, z):
    return int(g.H[z - P.Z0, x - P.X0])


def is_land(g, x, z):
    return 0 <= x - P.X0 < P.SX and 0 <= z - P.Z0 < P.SZ and bool(g.land[z - P.Z0, x - P.X0])


# ------------------------------------------------------------------------------------------------ the wall's runs
class Run:
    """A straight stretch of wall. t runs along it; o across it, 0 and 1 the wall-walk, 2 the breast towards the
    waste, -1 the low parapet on the safe side. flip: the waste lies on the negative side (the Last Gate's wall)."""

    def __init__(self, name, axis, fixed, a, b, flip=False):
        self.name, self.axis, self.fixed, self.a, self.b, self.flip = name, axis, fixed, a, b, flip
        if axis == "x":
            self.waste, self.safe = ("north", "south") if flip else ("south", "north")
            self.fwd, self.back = "east", "west"
        else:
            self.waste, self.safe = ("west", "east") if flip else ("east", "west")
            self.fwd, self.back = "south", "north"
        self.towers = []                         # (t, kind)
        self.skip = []                           # (t1, t2): a gatehouse stands there

    def at(self, t, o):
        o = -o if self.flip else o
        return (t, self.fixed + o) if self.axis == "x" else (self.fixed + o, t)

    def ts(self):
        return range(self.a, self.b + 1)

    def blocked(self, t):
        return any(abs(t - c) <= T_HALF for c, _ in self.towers) or any(t1 <= t <= t2 for t1, t2 in self.skip)

    def profile(self, g):
        """The wall-walk's height per cell: RISE over the ground, level through every tower and the gatehouse,
        never more than one step from cell to cell."""
        n = self.b - self.a + 1
        gmax = np.array([max(H(g, *self.at(t, o)) for o in (-1, 0, 1, 2, 3) if is_land(g, *self.at(t, o)))
                         if any(is_land(g, *self.at(t, o)) for o in (-1, 0, 1, 2, 3)) else 0 for t in self.ts()])
        wy = ndimage.maximum_filter1d(gmax, 9) + RISE
        flats = [(c - T_HALF - 1, c + T_HALF + 1) for c, _ in self.towers] + [(t1 - 1, t2 + 1) for t1, t2 in self.skip]
        for _ in range(6):
            for t1, t2 in flats:
                i1, i2 = max(t1 - self.a, 0), min(t2 - self.a, n - 1)
                wy[i1:i2 + 1] = wy[i1:i2 + 1].max()
            for i in range(1, n):
                wy[i] = max(wy[i], wy[i - 1] - 1)
            for i in range(n - 2, -1, -1):
                wy[i] = max(wy[i], wy[i + 1] - 1)
        self.wy = {t: int(wy[t - self.a]) for t in self.ts()}
        return self.wy


def runs(g):
    """The Long Watch's two runs and the Last Gate's wall, each from rim to rim or to the corner."""
    def last(axis, fixed, a, step):
        t = a
        while is_land(g, *((t + step, fixed) if axis == "x" else (fixed, t + step))) and abs(t - a) < 400:
            t += step
        return t
    north_end = min(last("x", z, GX, 1) for z in range(WZ - 1, WZ + 3)) - 6
    west_end = min(last("z", x, 100, 1) for x in range(WX - 1, WX + 3)) - 6
    north = Run("north", "x", WZ, WX + 6, north_end)
    west = Run("west", "z", WX, WZ + 6, west_end)
    north.towers = [(192, "open"), (236, "roof"), (280, "open"), (north_end, "broken")]
    if north_end - 280 > 64:
        north.towers.insert(3, ((280 + north_end) // 2, "broken"))
    north.skip = [(GX - 13, GX + 13)]
    west.towers = [(48, "open"), (92, "roof"), (136, "open"), (180, "roof"), (224, "roof"), (west_end, "open")]
    lz = P.LAST_GATE[1]
    la = lz - last("z", LX, lz, -1)
    lb = last("z", LX, lz, 1) - lz
    lastw = Run("last", "z", LX, lz - la, lz + lb, flip=True)             # to the rim: its ends went with the ground
    lastw.towers = [(lz - 9, "broken"), (lz + 9, "broken")]
    lastw.skip = [(lz - 4, lz + 4)]
    return north, west, lastw


def wall_mask(g):
    """Every column the wall, its towers and its gates stand on (the ground table's 1, and nothing grows there)."""
    m = np.zeros((P.SZ, P.SX), bool)

    def box(x1, z1, x2, z2):
        m[max(z1 - P.Z0, 0):z2 - P.Z0 + 1, max(x1 - P.X0, 0):x2 - P.X0 + 1] = True
    north, west, lastw = runs(g)
    for r in (north, west, lastw):
        for t in r.ts():
            for o in (-2, -1, 0, 1, 2, 3):
                x, z = r.at(t, o)
                box(x, z, x, z)
        for c, _ in r.towers:
            x, z = r.at(c, 1)
            box(x - T_HALF - 1, z - T_HALF - 1, x + T_HALF + 1, z + T_HALF + 1)
    box(WX - 5, WZ - 5, WX + 7, WZ + 7)                      # the corner tower
    box(GX - 15, WZ - 5, GX + 15, WZ + 8)                    # Vex's Gate
    box(LX - 5, P.LAST_GATE[1] - 9, LX + 5, P.LAST_GATE[1] + 9)
    return m & g.land


# ------------------------------------------------------------------------------------------------ ground
def plan(g):
    XI, ZI = land.XI, land.ZI
    # the Colosseum's hill ends in a scarp under the wall: the bastion stands over the waste
    east = (XI > WX + 3) & (XI < WX + 36) & (ZI > 140) & (ZI < 250) & g.land
    cap = np.maximum(84.0 - 2.7 * (XI - (WX + 3)), 68.5 + (land.fbm01(XI, ZI, 9, 2, 1320) - 0.5) * 3)
    cap = cap + 24 * land.smooth(XI, WX + 20, WX + 36) + 24 * (1 - land.smooth(ZI, 140, 158))
    g.Hf[:] = np.where(east, np.minimum(g.Hf, cap), g.Hf)
    m = wall_mask(g)
    g.use[m & (g.use == land.FREE)] = land.WALLLINE
    g.border_wall = m
    # the Mustering Yard: level ground round Vex, the graveyard's corner with it
    vx, vz, _ = VEX
    d = np.hypot(XI - vx, ZI - vz)
    inside = (XI > WX + 3) & (ZI > WZ + 3) & g.land
    wgt = (1 - land.smooth(d, YARD_R, YARD_R + 9)) * inside
    gx1, gz1, gx2, gz2 = GRAVES
    wgt = np.maximum(wgt, ((XI >= gx1 - 1) & (XI <= gx2 + 4) & (ZI >= gz1 - 8) & (ZI <= gz2 + 1)) * 1.0)
    road = g.h2 >= 0
    g.Hf[:] = np.where(road, g.Hf, g.Hf * (1 - wgt) + Y * wgt)
    yard = (d < YARD_R + 1) & inside
    yard |= (XI >= gx1 - 1) & (XI <= gx2 + 1) & (ZI >= WZ + 4) & (ZI <= gz2 + 1) & inside
    g.use[yard & (g.use == land.FREE)] = land.YARD
    g.border_yard = yard
    # Cinder's camp: a shelf at the ground's own height
    cx, cz = CAMP
    cy = int(round(float(g.Hf[cz - P.Z0, cx - P.X0])))
    g.level(cx - 8, cz - 7, cx + 8, cz + 10, cy, margin=4, what=land.YARD)
    g.camp_y = cy


# ------------------------------------------------------------------------------------------------ the curtain
def curtain(w, g, r, gate_xz, log=print):
    """One run of the curtain wall: four thick, the walk two wide behind a breast with merlons on the waste side,
    a low parapet on the safe side, a plinth at both feet, pilasters every eleven cells."""
    wy = r.profile(g)
    gx, gz = gate_xz
    n = 0
    for t in r.ts():
        if r.blocked(t):
            continue
        y = wy[t]
        x0, z0 = r.at(t, 0)
        age = min(1.0, math.hypot(x0 - gx, z0 - gz) / 190.0) ** 1.5 if r.name != "last" else 1.0
        up = wy.get(t + 1, y) > y
        down = wy.get(t - 1, y) > y
        step = up or down
        for o in (-1, 0, 1, 2):
            x, z = r.at(t, o)
            if not is_land(g, x, z):
                continue
            gy = H(g, x, z)
            for yy in range(gy, y + 1):
                stone(w, x, yy, z, gy, y, age)
            n += y - gy
        for o in (0, 1):                                              # the walk, with a stair where it steps
            x, z = r.at(t, o)
            w.set(x, y, z, WALK.at(x, y, z))
            if up and down:
                w.set(x, y + 1, z, WALK.at(x, y + 1, z))
            elif up:
                w.set(x, y + 1, z, stair("stone_brick", r.fwd))
            elif down:
                w.set(x, y + 1, z, stair("stone_brick", r.back))
        # the breast and its merlons, towards the waste
        x, z = r.at(t, 2)
        gy = H(g, x, z)
        gone = hash01(t, 3, r.fixed, 1333) < 0.30 * age * age
        stone(w, x, y + 1, z, gy, y + 2, age)
        if step:
            stone(w, x, y + 2, z, gy, y + 2, age)
        if t % 4 in (0, 1) and not gone:
            stone(w, x, y + 2 + (1 if step else 0), z, gy, y + 2, age)
        elif gone and hash01(t, 5, r.fixed, 1335) < 0.5:
            w.set(x, y + 1, z, stair("cobblestone", r.fwd if hash01(t, 6, r.fixed, 1) < 0.5 else r.back))
        # the low parapet on the safe side
        x, z = r.at(t, -1)
        if hash01(t, 7, r.fixed, 1337) > 0.22 * age:
            if step:
                w.set(x, y + 1, z, MAIN.at(x, y + 1, z))
                w.set(x, y + 2, z, PARAPET[0])
            else:
                w.set(x, y + 1, z, PARAPET[int(hash01(x, 8, z, 1339) * (1 + 3 * age)) % 4])
        # mouldings under both parapets, plinths at both feet, pilasters on the safe side
        for o, back in ((3, r.safe), (-2, r.waste)):
            x, z = r.at(t, o)
            if not is_land(g, x, z):
                continue
            gy = H(g, x, z)
            mossy = hash01(x, 9, z, 1341) < 0.3 * age
            pil = o == -2 and t % 11 == 5
            w.set(x, y, z, stair("mossy_stone_brick" if mossy else "stone_brick", back, top=True))
            w.set(x, gy, z, FOOT.at(x, gy, z))
            if pil:
                for yy in range(gy + 1, y):
                    stone(w, x, yy, z, gy, y, age)
                x3, z3 = r.at(t, -3)
                if is_land(g, x3, z3):
                    g3 = H(g, x3, z3)
                    for yy in range(g3, g3 + 3):
                        w.set(x3, yy, z3, FOOT.at(x3, yy, z3))
                    w.set(x3, g3 + 3, z3, stair("cobblestone", back))
            elif gy + 3 < y:
                w.set(x, gy + 1, z, FOOT.at(x, gy + 1, z))
                w.set(x, gy + 2, z, stair("mossy_cobblestone" if hash01(x, 10, z, 1343) < 0.3 + 0.3 * age
                                          else "cobblestone", back))
    return n


# ------------------------------------------------------------------------------------------------ towers
def _ring(x1, z1, x2, z2):
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            if x in (x1, x2) or z in (z1, z2):
                yield x, z


def _inward(x, z, x1, z1, x2, z2):
    """The face a ring cell turns to the box it runs round."""
    return "east" if x < x1 else "west" if x > x2 else "south" if z < z1 else "north"


def tower(w, g, cx, cz, wy, kind="open", doors=(), rooms=1, age=0.0, seed=0, lamp_face=None, hoods=(), cut=None):
    """A square tower of the Long Watch round (cx, cz): solid to the wall-walk, guard rooms on it, a deck over
    them. kind: "open" (a corbelled stone parapet), "roof" (the same under a slate pyramid on posts), "hoard" (a
    timber gallery all round under a steep spire: the gate's towers) or "broken". doors: the faces the wall-walk
    enters by; hoods: faces whose slits get a sill and a hood. Returns the deck's y."""
    c = Canvas(w, 0, 0, 0)
    x1, z1, x2, z2 = cx - T_HALF, cz - T_HALF, cx + T_HALF, cz + T_HALF
    ty = wy + 5 * rooms                                               # the deck
    cells = [(x, z) for x in range(x1, x2 + 1) for z in range(z1, z2 + 1)]
    low = min(H(g, x, z) for x, z in cells if is_land(g, x, z))

    def gone(x, y, z):
        if kind != "broken":
            return False
        if cut is not None:
            return y > cut(x, z)
        lim = wy + 2.5 + 5.5 * value(x * 0.9 + 3, z * 0.9 - 2, 3.1, 1351 + seed) + 0.35 * (x - x1) - 0.2 * (z - z1)
        return y > lim

    for x, z in cells:
        edge = x in (x1, x2) or z in (z1, z2)
        corner = x in (x1, x2) and z in (z1, z2)
        gy = H(g, x, z) if is_land(g, x, z) else low
        if edge:
            c.column_down(x, gy, z, FOOT.at(x, gy - 2, z), limit=30)
        for yy in range(gy if edge else gy + 1, ty + 1):
            if gone(x, yy, z):
                continue
            room = wy < yy < ty and (yy - wy) % 5 != 0
            if not edge and room:
                w.set(x, yy, z, "air")
            elif corner and yy > gy + 1:
                w.set(x, yy, z, QUOIN[(yy // 2) % 2])
            elif edge:
                stone(w, x, yy, z, gy, ty, age)
            elif yy >= wy and (yy - wy) % 5 == 0:
                w.set(x, yy, z, WALK.at(x, yy, z))
            else:
                w.set(x, yy, z, RUBBLE.at(x, yy, z) if yy > gy + 1 else FOOT.at(x, yy, z))
    # the skirt at the foot, the string course at the wall-walk's level
    for x, z in _ring(x1 - 1, z1 - 1, x2 + 1, z2 + 1):
        if not is_land(g, x, z):
            continue
        gy = H(g, x, z)
        if w.name(x, gy + 1, z) in SOFT and w.name(x, gy + 3, z) in SOFT:
            w.set(x, gy, z, FOOT.at(x, gy, z))
            w.set(x, gy + 1, z, FOOT.at(x, gy + 1, z))
            w.set(x, gy + 2, z, stair("mossy_cobblestone" if hash01(x, 11, z, 1345) < 0.3 + 0.3 * age
                                      else "cobblestone", _inward(x, z, x1, z1, x2, z2)))
        if w.name(x, wy, z) in SOFT and not gone(x, wy, z):
            cornr = x in (x1 - 1, x2 + 1) and z in (z1 - 1, z2 + 1)
            w.set(x, wy, z, slab("stone_brick", top=True) if cornr
                  else stair("stone_brick", _inward(x, z, x1, z1, x2, z2), top=True))
    # slits in every room, a sill and a hood where the face is shown
    for f in range(rooms):
        yy = wy + 2 + 5 * f
        spots = {"north": [(cx, z1)], "south": [(cx - 2, z2), (cx + 2, z2)] if f else [(cx, z2)],
                 "west": [(x1, cz)], "east": [(x2, cz - 2), (x2, cz + 2)] if f else [(x2, cz)]}
        for face, pts in spots.items():
            if face in doors and f == 0:
                continue
            dx, dz = kit.DIRS[face]
            for (x, z) in pts:
                if gone(x, yy + 1, z):
                    continue
                w.set(x, yy, z, "air")
                w.set(x, yy + 1, z, "air")
                if face in hoods and w.name(x + dx, yy, z + dz) == "air":
                    w.set(x + dx, yy - 1, z + dz, stair("stone_brick", kit.OPP[face], top=True))
                    w.set(x + dx, yy + 2, z + dz, stair("stone_brick", kit.OPP[face]))
    # the doors from the wall-walk
    for face in doors:
        for k in (0, 1):
            if face in ("west", "east"):
                x, z = (x1 if face == "west" else x2), cz - 1 + k
            else:
                x, z = cx - 1 + k, (z1 if face == "north" else z2)
            for yy in range(wy + 1, wy + 4):
                w.set(x, yy, z, "air")
            w.set(x, wy, z, WALK.at(x, wy, z))
    if kind == "broken":
        # what fell lies at the foot
        rng = Rng(1353 + seed)
        for _ in range(60):
            x, z = cx + rng.int(-7, 8), cz + rng.int(-7, 8)
            if x1 <= x <= x2 and z1 <= z <= z2 or not is_land(g, x, z):
                continue
            d = max(abs(x - cx), abs(z - cz))
            gy = H(g, x, z)
            if w.name(x, gy + 1, z) not in SOFT:
                continue
            for yy in range(gy + 1, gy + 1 + max(1, 3 - (d - 5))):
                w.set(x, yy, z, RUBBLE.at(x, yy, z))
        return ty
    # the way up: a ladder inside, a hatch in every floor
    for yy in range(wy + 1, ty + 1):
        w.set(cx + 2, yy, z1 + 1, "ladder[facing=south]")
    ring = list(_ring(x1 - 1, z1 - 1, x2 + 1, z2 + 1))
    if kind == "hoard":
        # a timber gallery on brackets, all round
        for x, z in ring:
            cornr = x in (x1 - 1, x2 + 1) and z in (z1 - 1, z2 + 1)
            k = (x - x1 + 1) if z in (z1 - 1, z2 + 1) else (z - z1 + 1)
            axis = "x" if z in (z1 - 1, z2 + 1) else "z"
            w.set(x, ty, z, "dark_oak_planks" if cornr
                  else stair("dark_oak", _inward(x, z, x1, z1, x2, z2), top=True))
            post = cornr or k % 5 == 0
            w.set(x, ty + 1, z, "dark_oak_log[axis=y]" if post else "spruce_planks")
            w.set(x, ty + 2, z, "dark_oak_log[axis=y]" if post else
                  ("air" if k % 5 in (2, 3) else "spruce_planks"))
            w.set(x, ty + 3, z, "dark_oak_log[axis=y]" if cornr else "dark_oak_log[axis=%s]" % axis)
        # a spire on the gallery's plate, its eave kicked out over the timber
        top = kit.cap(c, x1 - 1, z1 - 1, x2 + 1, z2 + 1, ty + 3, CAPMATS[seed % len(CAPMATS)], prof="spire", spike=None)
        w.set(cx, top + 1, cz, "deepslate_tile_wall")
        w.set(cx, top + 2, cz, "iron_bars")
        kit.lamp(c, cx, ty + 3, cz, "hang")
        kit.note(c, "banner_pole", cx, top + 3, cz, text="watch")
    else:
        # the stone parapet: a ring one cell out, on corbels
        for x, z in ring:
            cornr = x in (x1 - 1, x2 + 1) and z in (z1 - 1, z2 + 1)
            w.set(x, ty, z, slab("stone_brick", top=True) if cornr
                  else stair("stone_brick", _inward(x, z, x1, z1, x2, z2), top=True))
            stone(w, x, ty + 1, z, ty - 20, ty + 2, age)
            k = (x - x1 + 1) if z in (z1 - 1, z2 + 1) else (z - z1 + 1)
            if cornr or k % 3 == 2:
                stone(w, x, ty + 2, z, ty - 20, ty + 2, age)
        if kind == "roof":
            for x, z in ((x1 - 1, z1 - 1), (x1 - 1, z2 + 1), (x2 + 1, z1 - 1), (x2 + 1, z2 + 1)):
                w.set(x, ty + 3, z, "dark_oak_log[axis=y]")
            for x, z in ring:
                w.set(x, ty + 4, z, "dark_oak_log[axis=%s]" % ("x" if z in (z1 - 1, z2 + 1) else "z"))
            # a pavilion's cap on the ring beam: low over the eave, steeper to the finial
            kit.cap(c, x1 - 1, z1 - 1, x2 + 1, z2 + 1, ty + 4, CAPMATS[(seed + 2) % len(CAPMATS)], prof="pavilion", spike=1)
            kit.lamp(c, cx, ty + 3, cz, "hang")
        else:
            kit.note(c, "brazier", cx, ty + 1, cz)
            kit.note(c, "banner_pole", x1, ty + 3, z1, text="watch")
            _cap_house(w, c, cx, z1, ty)
    if lamp_face:
        dx, dz = kit.DIRS[lamp_face]
        kit.lamp(c, cx + dx * (T_HALF + 1), wy + 3, cz + dz * (T_HALF + 1), "wall", back=kit.OPP[lamp_face])
    return ty


def _cap_house(w, c, cx, z1, ty):
    """The hatch of an open tower's deck under a cap house: three square, a doorway to the deck, a slate spire
    with its finial; the tower's skyline gets its point."""
    xa, xb, za, zb = cx + 1, cx + 3, z1, z1 + 2
    for x in range(xa, xb + 1):
        for z in range(za, zb + 1):
            if x in (xa, xb) or z in (za, zb):
                for yy in range(ty + 1, ty + 4):
                    corner = x in (xa, xb) and z in (za, zb)
                    w.set(x, yy, z, QUOIN[(yy // 2) % 2] if corner else WALK.at(x, yy, z))
    for yy in (ty + 1, ty + 2):                                    # the doorway, toward the deck's middle
        w.set(xa + 1, yy, zb, "air")
    w.set(xa + 1, ty + 3, zb, "polished_tuff")
    kit.cap(c, xa, za, xb, zb, ty + 3, CAP, prof="steep", corbel="stone_brick", spike=2)


# ------------------------------------------------------------------------------------------------ Vex's Gate
def _arch_open(dx, h):
    """The gate's opening: five wide, six high at the crown."""
    return (abs(dx) <= 2 and 1 <= h <= 5) or (abs(dx) <= 1 and h == 6)


def gatehouse(w, g, wy):
    """Vex's Gate: two tall towers with timber hoardings, the gate between them under its own roof, a stone box
    over the outer arch, a timber gallery over the inner one. The road passes north to south."""
    c = Canvas(w, 0, 0, 0)
    cz = WZ + 1
    for side in (-1, 1):
        tower(w, g, GX + 9 * side, cz, wy, "hoard", doors=("west", "east"), rooms=2, seed=11 + side,
              hoods=("north", "south"))
    x1, x2, z1, z2 = GX - 4, GX + 4, cz - 3, cz + 3
    top = wy + 5                                                   # the gate room's ceiling
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            dx = x - GX
            w.set(x, Y, z, PAVE.at(x, Y, z) if abs(dx) <= 2 else FOOT.at(x, Y, z))
            for yy in range(Y + 1, top + 1):
                room = wy < yy < top and x1 < x < x2 and z1 < z < z2
                if _arch_open(dx, yy - Y) or room:
                    w.set(x, yy, z, "air")
                elif yy == wy and x1 < x < x2 and z1 < z < z2:
                    w.set(x, yy, z, WALK.at(x, yy, z))
                else:
                    stone(w, x, yy, z, Y, top, 0.0)
            # the barrel vault's haunches
            if abs(dx) == 2:
                w.set(x, Y + 5, z, stair("stone_brick", "west" if dx < 0 else "east", top=True))
            if abs(dx) == 1:
                w.set(x, Y + 6, z, stair("stone_brick", "west" if dx < 0 else "east", top=True))
    for z in (z1, z2):                                             # the arch's ring of dressed stone on both faces
        for dx, h in [(-3, k) for k in range(1, 7)] + [(3, k) for k in range(1, 7)] + \
                     [(-2, 6), (2, 6), (-2, 7), (-1, 7), (0, 7), (1, 7), (2, 7)]:
            w.set(GX + dx, Y + h, z, "chiseled_stone_bricks" if (dx, h) == (0, 7)
                  else "polished_andesite" if (dx + h) % 2 == 0 else "stone_bricks")
    for dx in (-1, 0, 1):                                          # the portcullis hangs raised in the outer arch
        w.set(GX + dx, Y + 5, z1 + 1, "iron_bars")
    w.set(GX, Y + 6, z1 + 1, "iron_bars")
    for x in (x1, x2):                                             # doors from the towers' rooms
        for z in (cz - 1, cz):
            for yy in range(wy + 1, wy + 4):
                w.set(x, yy, z, "air")
            w.set(x, wy, z, WALK.at(x, wy, z))
    # the roof between the towers: the ridge runs east to west
    for k in range(0, 5):
        za, zb = z1 - 1 + k, z2 + 1 - k
        yy = top + k
        for x in range(x1, x2 + 1):
            if za == zb:
                w.set(x, yy, za, slab(ROOF.ridge))
                w.set(x, yy - 1, za, "deepslate_tiles")
            else:
                w.set(x, yy, za, stair(ROOF.pick(x, yy, za), "south"))
                w.set(x, yy, zb, stair(ROOF.pick(x, yy, zb), "north"))
    # the stone box over the outer arch (stones were dropped from it once), three slits
    zb = z1 - 1
    for x in range(GX - 3, GX + 4):
        w.set(x, wy, zb, stair("stone_brick", "south", top=True))
        for yy in range(wy + 1, wy + 4):
            stone(w, x, yy, zb, Y, top, 0.0)
        w.set(x, wy + 4, zb, stair("deepslate_tile", "south"))
        if abs(x - GX) <= 2:
            for yy in range(wy + 1, wy + 4):
                w.set(x, yy, z1, "air")
    for x in (GX - 2, GX, GX + 2):
        w.set(x, wy + 2, zb, "air")
    # the timber gallery over the inner arch
    for x in range(x1, x2 + 1):
        w.set(x, wy - 1, z2 + 1, stair("dark_oak", "north", top=True))
        w.set(x, wy, z2 + 1, "spruce_planks")
        w.set(x, wy - 1, z2 + 2, stair("dark_oak", "north", top=True))
        w.set(x, wy, z2 + 2, slab("spruce", top=True))
        post = x in (x1, GX - 2, GX + 2, x2)
        w.set(x, wy + 1, z2 + 2, "dark_oak_fence")
        if post:
            w.set(x, wy + 2, z2 + 2, "dark_oak_fence")
        w.set(x, wy + 3, z2 + 2, stair("spruce", "north"))
        w.set(x, wy + 4, z2 + 1, stair("spruce", "north"))
    for yy in (wy + 1, wy + 2):                                    # the door out to it
        w.set(GX, yy, z2, "air")
    for x in (GX - 2, GX + 2):                                     # the gate room's windows over the gallery
        w.set(x, wy + 2, z2, "air")
    # lamps, the crest, banners
    for z, back in ((z1 - 1, "south"), (z2 + 1, "north")):
        kit.lamp(c, GX - 4, Y + 4, z, "wall", back=back)
        kit.lamp(c, GX + 4, Y + 4, z, "wall", back=back)
    kit.lamp(c, GX, Y + 6, cz, "hang")
    kit.note(c, "crest", GX, Y + 7, z1 - 1, face="north", text="watch")
    for side in (-1, 1):
        kit.note(c, "banner", GX + 9 * side, wy + 6, cz - T_HALF - 1, face="north", text="watch")
    w.marks["vex_gate"] = [GX + 0.5, Y + 1, cz + 0.5]


def wall_stair(w, g, r, t0, wy, toward=1):
    """A stone stair up the wall's waste side from the ground to the wall-walk, landing at t0."""
    for k in (0, 1):                                               # the gap in the breast, the landing
        x, z = r.at(t0 + k * toward, 2)
        w.set(x, wy + 1, z, "air")
        w.set(x, wy + 2, z, "air")
        for o in (3, 4):
            x, z = r.at(t0 + k * toward, o)
            gy = H(g, x, z)
            for yy in range(gy, wy + 1):
                stone(w, x, yy, z, gy, wy, 0.0)
    t, y = t0 + 2 * toward, wy
    while True:
        gy = max(H(g, *r.at(t, 3)), H(g, *r.at(t, 4)))
        if y <= gy:
            break
        for o in (3, 4):
            x, z = r.at(t, o)
            g0 = H(g, x, z)
            for yy in range(g0, y):
                stone(w, x, yy, z, g0, wy, 0.0)
            w.set(x, y, z, stair("stone_brick", r.back if toward > 0 else r.fwd))
            for yy in range(y + 1, y + 4):
                if w.name(x, yy, z) != "air":
                    w.set(x, yy, z, "air")
        t += toward
        y -= 1
    return t


# ------------------------------------------------------------------------------------------------ the whole wall
def long_watch(w, g, log=print):
    north, west, lastw = runs(g)
    gate = (GX, WZ)
    n = 0
    for r in (north, west):
        n += curtain(w, g, r, gate, log)
    # the corner tower and the towers along the runs
    cwy = max(north.wy[north.a], west.wy[west.a])
    tower(w, g, WX + 1, WZ + 1, cwy, "open", doors=("east", "south"), seed=1, lamp_face="south")
    count = 1
    for r in (north, west):
        for i, (t, kind) in enumerate(r.towers):
            x, z = r.at(t, 1)
            end = i == len(r.towers) - 1
            doors = (r.back,) if end else (r.back, r.fwd)
            age = min(1.0, math.hypot(x - GX, z - WZ) / 190.0) ** 1.5
            tower(w, g, x, z, r.wy[t], kind, doors=doors, age=age, seed=20 + count,
                  lamp_face=None if kind == "broken" else r.waste)
            count += 1
    gatehouse(w, g, north.wy[GX])
    wall_stair(w, g, north, GX + 15, north.wy[GX + 15], toward=1)
    log("long watch: %d blocks of curtain, %d towers, north run to x %d, west run to z %d"
        % (n, count + 2, north.b, west.b))
    return north, west, lastw


# ------------------------------------------------------------------------------------------------ the yard
def _soil(w, x, y, z):
    return w.name(x, y, z) in ("grass_block", "dirt", "coarse_dirt", "rooted_dirt", "podzol", "gravel", "tuff",
                               "packed_mud", "moss_block", "andesite", "cobblestone")


def _roadcell(g, x, z, margin=0):
    i, j = z - P.Z0, x - P.X0
    return bool((g.h2[i - margin:i + margin + 1, j - margin:j + margin + 1] >= 0).any())


def drywall(w, g, cells, seed=0, gap=0.1):
    """A low dry-stone wall over the given cells, on a footing let into the ground."""
    for (x, z) in cells:
        gy = H(g, x, z)
        if w.name(x, gy + 1, z) not in SOFT:
            continue
        w.set(x, gy, z, FOOT.at(x, gy, z))
        r = hash01(x, 13 + seed, z, 1365)
        if r < gap:
            continue
        w.set(x, gy + 1, z, "mossy_cobblestone" if r > 0.93 else DRYWALL[int(r * 37) % 4])


def boulder(w, g, x, z, klass, seed, sink=0.3):
    """One rock of the library at a chosen spot, in the waste's dark tone."""
    import flora
    lib = flora.Library()
    flora.prepare(w)
    rng = Rng(seed)
    rk = lib.rock(klass, rng, False)
    if rk is None or not is_land(g, x, z):
        return None
    k = int(max(1, rk.radius * 0.7))
    lo = min(H(g, a, b) for a in range(x - k, x + k + 1) for b in range(z - k, z + k + 1) if is_land(g, a, b))
    y = lo + 1 - int(rk.height * sink)
    swap = dict(flora.ROCK_TONES["dark"])
    swap.update({"grass_block": "coarse_dirt", "short_grass": "air", "tall_grass": "air", "sunflower": "air",
                 "dandelion": "air", "azure_bluet": "air", "oxeye_daisy": "air", "poppy": "air", "cornflower": "air"})
    flora.stamp(w, rk, x, y, z, rng.int(0, 3), swap, roots=False)
    return rk


def yard(w, g, log=print):
    """The Mustering Yard: clear ground inside the gate, a dry-stone ring round it where Vex's word ends."""
    c = Canvas(w, 0, 0, 0)
    vx, vz, vface = VEX
    gx1, gz1, gx2, gz2 = GRAVES
    bx1, bz1, bx2, bz2 = BARRACKS
    # ---- the floor: trodden earth, paved before the gate and round Vex's post
    for x in range(vx - 28, vx + 29):
        for z in range(WZ + 3, vz + 29):
            d = math.hypot(x - vx, z - vz)
            if d > YARD_R or not is_land(g, x, z) or _roadcell(g, x, z):
                continue
            gy = H(g, x, z)
            if not _soil(w, x, gy, z) or w.name(x, gy + 1, z) not in SOFT:
                continue
            apron = (abs(x - GX) <= 7 - max(0, z - 12) and z <= 19) or (abs(x - vx - 1) <= 4 and abs(z - vz) <= 5)
            frayed = hash01(x, 15, z, 1367) < 0.22
            w.set(x, gy, z, PAVE.at(x, gy, z) if apron and not frayed else YARDMIX.at(x, gy, z))
    # ---- the ring: a breastwork of field stone, a course of blocks with a ragged coping
    ring = []
    for x in range(vx - 29, vx + 30):
        for z in range(WZ + 4, vz + 30):
            d = math.hypot(x - vx, z - vz)
            if not (YARD_R <= d < YARD_R + 1.45) or not is_land(g, x, z) or _roadcell(g, x, z, 1):
                continue
            if bx1 - 1 <= x <= bx2 + 1 and z <= bz2 + 1:
                continue
            if gx1 <= x <= gx2 and gz1 <= z <= gz2:
                continue
            ring.append((x, z))
    for (x, z) in ring:
        gy = H(g, x, z)
        if w.name(x, gy + 1, z) not in SOFT:
            continue
        d = math.hypot(x - vx, z - vz)
        ang = math.atan2(z - vz, x - vx)
        fallen = value(ang * 9.0, 0.0, 1.0, 1373) > 0.74                 # a stretch that has come down
        w.set(x, gy, z, FOOT.at(x, gy, z))
        if fallen:
            if hash01(x, 21, z, 1374) < 0.55:
                w.set(x, gy + 1, z, slab(("cobblestone", "mossy_cobblestone", "andesite")[(x + z) % 3]))
            continue
        w.set(x, gy + 1, z, LOWER.at(x, gy + 1, z))
        if d < YARD_R + 0.75:
            continue                                                     # the inner cells are the step behind it
        r = hash01(x, 13, z, 1365)
        if r < 0.62:
            w.set(x, gy + 2, z, "mossy_cobblestone_wall" if r < 0.08 else DRYWALL[int(r * 37) % 4])
        elif r < 0.8:
            w.set(x, gy + 2, z, slab("cobblestone" if r < 0.72 else "andesite"))
    for (x, z) in ring:                                               # piers where a road leaves
        if _roadcell(g, x, z, 2) and math.hypot(x - vx, z - vz) >= YARD_R + 0.75:
            gy = H(g, x, z)
            for yy in (gy + 1, gy + 2):
                w.set(x, yy, z, MAIN.at(x, yy, z))
            w.set(x, gy + 3, z, "stone_brick_wall")
            kit.lamp(c, x, gy + 4, z, "post")
    # ---- the watch house: stone below a slate lean-to, its back the wall itself
    for x in range(bx1, bx2 + 1):
        for z in range(bz1, bz2 + 1):
            wallc = x in (bx1, bx2) or z == bz2
            w.set(x, Y, z, FOOT.at(x, Y, z) if wallc else "spruce_planks")
            for yy in range(Y + 1, Y + 7):
                w.set(x, yy, z, "air")
            if wallc:
                for yy in range(Y + 1, Y + 5):
                    stone(w, x, yy, z, Y, Y + 8, 0.0)
    for x in range(bx1 - 1, bx2 + 2):                                # the roof: slabs, a half step per cell
        endw = x in (bx1, bx2)
        for k, z in enumerate(range(bz2 + 1, bz1 - 1, -1)):
            yy = Y + 4 + (k + 1) // 2
            mat = TILES[int(hash01(x, 17, z, 1369) * 4)]
            if endw and z <= bz2:
                for y2 in range(Y + 5, yy + 1):
                    w.set(x, y2, z, "deepslate_tiles" if y2 == yy else MAIN.at(x, y2, z))
            else:
                w.set(x, yy, z, slab(mat, top=(k % 2 == 0)))
    dxr = (bx1 + bx2) // 2
    for yy in (Y + 1, Y + 2):
        w.set(dxr, yy, bz2, "air")
    w.set(dxr, Y + 1, bz2, "dark_oak_door[facing=south,half=lower,hinge=left,open=false]")
    w.set(dxr, Y + 2, bz2, "dark_oak_door[facing=south,half=upper,hinge=left,open=false]")
    for x in (bx1 + 2, bx2 - 2):
        w.set(x, Y + 2, bz2, "glass_pane")
        w.set(x - 1, Y + 2, bz2 + 1, "spruce_trapdoor[facing=south,open=true,half=bottom]")
        w.set(x + 1, Y + 2, bz2 + 1, "spruce_trapdoor[facing=south,open=true,half=bottom]")
    for yy in range(Y + 1, Y + 12):                                  # the stack, up the wall's face
        w.set(bx2, yy, bz1, kit.CHIMNEY.at(bx2, yy, bz1))
    w.set(bx2, Y + 12, bz1, "cobblestone_wall")
    kit.lamp(c, dxr + 1, Y + 3, bz2 + 1, "wall", back="north")
    kit.note(c, "bunks", bx1 + 2, Y + 1, bz1 + 1, face="south")
    kit.note(c, "armsrack", bx2 - 3, Y + 1, bz1, face="south")
    kit.note(c, "bench", dxr + 3, Y + 1, bz2 + 1, face="south")
    # ---- Vex's post: three walls and a roof at his back
    px1, pz1, px2, pz2 = POST
    for x in range(px1, px2 + 1):
        for z in range(pz1, pz2 + 1):
            w.set(x, Y, z, PAVE.at(x, Y, z))
            wallc = x == px2 or z in (pz1, pz2)
            if wallc and not (x == px1 and z in (pz1, pz2)):
                for yy in range(Y + 1, Y + 5):
                    stone(w, x, yy, z, Y, Y + 8, 0.0)
    for z in (pz1, pz2):
        for yy in range(Y + 1, Y + 5):
            w.set(px1, yy, z, "dark_oak_log[axis=y]")
        w.set(px2 - 2, Y + 2, z, "air")
    for z in range(pz1, pz2 + 1):
        w.set(px1, Y + 4, z, "dark_oak_log[axis=z]")
    w.set(px1, Y + 3, pz1 + 1, stair("dark_oak", "north", top=True))
    w.set(px1, Y + 3, pz2 - 1, stair("dark_oak", "south", top=True))
    pyramid_roof(c, px1, pz1, px2, pz2, Y + 5, ROOF, overhang=1, steep=False)
    kit.note(c, "stage", vx, Y + 1, vz, name="vex", facing=vface)
    kit.note(c, "armsrack", px2 - 1, Y + 1, vz - 2, face="west")
    kit.note(c, "maptable", px2 - 2, Y + 1, vz + 1, face="west")
    kit.note(c, "brazier", px1 - 1, Y + 1, pz1 - 1)
    kit.note(c, "brazier", px1 - 1, Y + 1, pz2 + 1)
    kit.lamp(c, px1 + 2, Y + 4, vz, "hang")
    # ---- the well
    wx, wz = WELL
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            w.set(wx + dx, Y, wz + dz, PAVE.at(wx + dx, Y, wz + dz))
            if dx or dz:
                w.set(wx + dx, Y + 1, wz + dz, "andesite_wall" if (dx + dz) % 2 else "stone_brick_wall")
    w.set(wx, Y - 1, wz, "cobblestone")
    w.set(wx, Y, wz, "water")
    for dz in (-1, 1):
        w.set(wx, Y + 2, wz + dz, "dark_oak_fence")
        w.set(wx, Y + 3, wz + dz, "dark_oak_fence")
    for dz in (-1, 0, 1):
        w.set(wx, Y + 4, wz + dz, "dark_oak_log[axis=z]")
        for dx in (-1, 1):
            w.set(wx + dx, Y + 4, wz + dz, slab("spruce"))
    for dz in (-1, 0, 1):
        w.set(wx, Y + 5, wz + dz, slab("spruce"))
    kit.note(c, "bucket", wx + 1, Y + 2, wz)
    # ---- the drill ground and what stands about
    for (x, z) in ((150, 16), (153, 19), (149, 21)):
        kit.note(c, "dummy", x, Y + 1, z, face="east")
    kit.note(c, "armsrack", 147, Y + 1, 17, face="east")
    kit.note(c, "hitchrail", 176, Y + 1, 13, face="south")
    kit.note(c, "cargo", 157, Y + 1, 11)
    kit.note(c, "handcart", 181, Y + 1, 15, face="west")
    w.marks["spawn_borderlands"] = [GX + 0.5, Y + 1, WZ + 10.5, 0.0]
    # ---- the graveyard of the watch: the one green corner behind the wall
    edge = [(x, z) for x in range(gx1, gx2 + 1) for z in range(gz1, gz2 + 1)
            if (x in (gx1, gx2) or z in (gz1, gz2)) and not (z == gz1 and x in (gx1 + 4, gx1 + 5))]
    for x in range(gx1, gx2 + 1):
        for z in range(gz1, gz2 + 1):
            gy = H(g, x, z)
            if _soil(w, x, gy, z):
                w.set(x, gy, z, SODMIX.at(x, gy, z))
    drywall(w, g, edge, seed=2, gap=0.04)
    for z in (gz1,):
        for x in (gx1 + 3, gx1 + 6):
            gy = H(g, x, z)
            w.set(x, gy + 1, z, "mossy_cobblestone")
            w.set(x, gy + 2, z, "cobblestone_wall")
    graves = 0
    for gx in (gx1 + 1, gx1 + 5):
        for gz in range(gz1 + 3, gz2 - 1, 3):
            gy = H(g, gx, gz)
            r = hash01(gx, 19, gz, 1371)
            if r < 0.1:
                continue
            head = ("stone_brick_wall", "mossy_stone_brick_wall", "andesite_wall", "cobblestone_wall",
                    "mossy_cobblestone_wall")[int(r * 97) % 5]
            w.set(gx, gy + 1, gz, head)
            for k in (1, 2):
                w.set(gx + k, gy, gz, "rooted_dirt" if r < 0.7 else "coarse_dirt")
                if r > 0.8:
                    w.set(gx + k, gy + 1, gz, slab("mossy_stone_brick" if r > 0.9 else "stone_brick"))
            graves += 1
    kit.note(c, "helmet", gx1 + 2, H(g, gx1 + 2, gz1 + 6) + 1, gz1 + 6)
    kit.lamp(c, gx1 + 3, H(g, gx1 + 3, gz1) + 3, gz1, "post")
    w.marks["watch_graves"] = [gx1 + 4.5, Y + 1, (gz1 + gz2) // 2 + 0.5]
    log("mustering yard: ring of %d stones, watch house, Vex's post, well, %d graves" % (len(ring), graves))


def camp(w, g, log=print):
    """Cinder's camp: a scout's hide under an overhanging rock, a cold fire before it. Safe ground (16 blocks, in
    code). The rock's hollow looks north, to the path from the yard; the wall is at her back to the west."""
    c = Canvas(w, 0, 0, 0)
    cx, cz = CAMP
    y = g.camp_y
    for x in range(cx - 8, cx + 9):
        for z in range(cz - 7, cz + 5):
            if math.hypot((x - cx) / 8.0, (z - cz + 1) / 6.0) > 1.0 or _roadcell(g, x, z):
                continue
            gy = H(g, x, z)
            if _soil(w, x, gy, z) and w.name(x, gy + 1, z) in SOFT:
                w.set(x, gy, z, YARDMIX.at(x, gy, z))

    def hollow(x, yy, z):
        # a low cave mouth: widest at the floor, its lip ragged
        a = abs(x - cx + 1)
        roof = y + 3 - (1 if a >= 3 else 0) - (1 if hash01(x, 5, 0, 1387) < 0.3 and a >= 2 else 0)
        back = cz + 5 - (1 if a >= 3 else 0) + (1 if yy == y + 1 and a <= 2 else 0) - (1 if yy == roof and a >= 1 else 0)
        return a <= 4 - (1 if yy > y + 1 else 0) and y + 1 <= yy <= roof and cz + 2 <= z <= back
    parts = [(-1, 3, 8, 8.0, 5.6, 4.6), (-7, 1.5, 5, 3.6, 4.2, 3.4), (6, 1, 7, 3.4, 3.0, 3.2),
             (2, 6.5, 9, 4.0, 3.2, 3.0)]
    cs = rockwork.rock(w, cx, y, cz, parts, 1381, "waste", rough=0.55, lean=(0.0, -0.1), carve=hollow, base=y - 1)
    for x in range(cx - 4, cx + 3):                                   # the hollow's floor: dry, swept
        for z in range(cz + 2, cz + 7):
            if w.name(x, y + 1, z) == "air" and w.name(x, y, z) != "air":
                w.set(x, y, z, "packed_mud" if (x + z) % 3 else "coarse_dirt")
    rockwork.rock(w, cx + 9, y, cz - 3, [(0, 0.4, 0, 2.4, 1.8, 2.0)], 1383, "waste", base=y - 1)
    rockwork.rock(w, cx - 9, y, cz - 4, [(0, 0.6, 0, 2.0, 2.4, 2.6), (1, 0.2, 2, 1.6, 1.4, 1.6)], 1385, "waste",
                  base=y - 1)
    kit.note(c, "stage", cx + 1, y + 1, cz - 1, name="ash_scout", facing="north")
    kit.note(c, "bedroll", cx - 2, y + 1, cz + 4, face="north")
    kit.note(c, "cargo", cx + 1, y + 1, cz + 4)
    kit.note(c, "tarp", cx - 1, y + 4, cz + 2, face="north")
    kit.note(c, "coldfire", cx - 2, y + 1, cz)
    kit.note(c, "hookbench", cx + 5, y + 1, cz + 1, face="west")
    kit.note(c, "stakes", cx + 6, y + 1, cz - 5, face="east")
    kit.note(c, "stakes", cx - 5, y + 1, cz - 6, face="north")
    kit.lamp(c, cx + 3, y + 3, cz + 2, "wall", back="south")
    w.marks["cinder_camp"] = [cx + 0.5, y + 1, cz + 0.5]
    log("cinder's camp at %d %d %d, a rock of %d cells" % (cx, y + 1, cz, len(cs)))


def build(w, g, log=print):
    long_watch(w, g, log)
    yard(w, g, log)
    camp(w, g, log)
