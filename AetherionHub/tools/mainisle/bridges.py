"""The bridges (plan.BRIDGES): each road crosses its water on a straight east-west stretch, and there a bridge is built.

Roads and streets get a humped stone bridge: one arch over the water with its ring of dressed stone, abutments with
low buttresses, a parapet with pillars at the springings and the ends; where the ramps stand above the ground beside
them the parapet runs on as a retaining wall. Paths get a timber bridge: planks on stringers and piles, a rail on
outriggers, stout posts on the banks.

The deck's height is the road's own (land.lay_roads lifts a road over water and ramps up to it), so a horse walks
over without a jump. Under a stone bridge the water is led straight through the arch.
"""
import math

import numpy as np

import fill
import kit
import land
import plan as P
from build import Canvas, Mix, mix_set, slab, stair
from noise import hash01

MASONRY = kit.STONE
WET = Mix([("mossy_stone_bricks", 3), ("mossy_cobblestone", 3), ("stone_bricks", 2), ("cobblestone", 2)], scale=1.6,
          seed=1301)
DECK = Mix([("cobblestone", 4), ("andesite", 3), ("stone_bricks", 2.2), ("mossy_cobblestone", 0.8)], scale=1.7,
           seed=1303)
PLANKS = Mix([("spruce_planks", 5), ("dark_oak_planks", 1.2)], scale=1.4, seed=1305)
SOFT = ("air", "water", "short_grass", "tall_grass", "fern", "large_fern", "seagrass", "tall_seagrass", "moss_carpet")


class Site:
    """Where a bridge stands: its line, the lanes of the road, the water under them."""

    def __init__(self, g, spec):
        self.spec = spec
        self.z = z0 = spec["z"]
        road = g.roads[spec["road"]]
        self.half = hw = int(math.floor(road["width"] / 2.0 + 1e-6))
        self.lanes = list(range(-hw, hw + 1))
        pts = np.array(road["points"])
        on = np.abs(pts[:, 1] - z0) < 0.6                                # the straight stretch
        xs = np.round(pts[on, 0]).astype(int)
        wet = []
        for x in range(int(xs.min()), int(xs.max()) + 1):
            if any(g.use[z0 + j - P.Z0, x - P.X0] == land.BRIDGE for j in self.lanes):
                wet.append(x)
        if not wet:
            raise ValueError("no water under %s" % spec["name"])
        mid = wet[len(wet) // 2]                                         # one run of water: the one round the middle
        a = b = mid
        while a - 1 in wet:
            a -= 1
        while b + 1 in wet:
            b += 1
        self.x1, self.x2 = a, b
        self.level = int(max(g.water[z0 + j - P.Z0, x - P.X0] for x in range(a, b + 1) for j in self.lanes))
        self.g = g

    def h2(self, x):
        return int(self.g.h2[self.z - P.Z0, x - P.X0])

    def top(self, x):
        return self.h2(x) // 2

    def ground(self, x, j):
        return int(self.g.H[self.z + j - P.Z0, x - P.X0])


def _down(w, c, x, y, z, mix, level, limit=16):
    """Masonry from y down to the ground (through air, water and plants)."""
    n = 0
    while n < limit and w.inside(x, y, z) and w.name(x, y, z) in SOFT:
        mix_set(c, x, y, z, WET if y <= level + 1 and hash01(x, y, z, 1311) < 0.6 else mix)
        y -= 1
        n += 1
    return n


def _channel(w, s, reach):
    """The water goes straight under the bridge: the banks between the abutments are cut down to the stream."""
    g = s.g
    box = set((x, s.z + j) for x in range(s.x1, s.x2 + 1) for j in range(-reach, reach + 1))
    for (x, z) in sorted(box):
        if not w.inside(x, s.level, z) or g.water[z - P.Z0, x - P.X0] > -900:
            continue
        ok = True
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):                # no water may stand against lower ground
            p = (x + dx, z + dz)
            if p in box:
                continue
            wet = g.water[p[1] - P.Z0, p[0] - P.X0]
            if (wet > -900 and wet != s.level) or (wet < -900 and g.H[p[1] - P.Z0, p[0] - P.X0] < s.level):
                ok = False
        if not ok:
            continue
        for y in range(s.level + 1, s.top(x) + 3):
            if w.name(x, y, z) != "air":
                w.set(x, y, z, "air")
        w.set(x, s.level, z, "water")
        w.set(x, s.level - 1, z, "gravel" if hash01(x, 1, z, 1321) < 0.6 else "cobblestone")
        w.set(x, s.level - 2, z, "cobblestone")


def stone(w, s):
    c = Canvas(w, 0, 0, 0)
    hw, lvl, z0 = s.half, s.level, s.z
    face = hw + 1                                                        # the parapets' lines
    _channel(w, s, face + 1)
    xc = (s.x1 + s.x2) / 2.0
    ls = (s.x2 - s.x1 + 1) / 2.0 + 0.5                                   # the arch springs half a block into the abutments
    crown = s.top(int(round(xc)))
    spring = lvl + 1
    # the arch and the deck over the water, the abutments at its ends
    for x in range(s.x1 - 2, s.x2 + 3):
        top = s.top(x)
        a = abs(x - xc) / ls
        for j in range(-face, face + 1):
            z = z0 + j
            if not w.inside(x, top, z):
                continue
            ring = abs(j) == face
            if a < 1.0:
                yi = spring + (crown - spring) * math.sqrt(max(0.0, 1.0 - a * a))
                low = min(top, int(math.ceil(yi - 1e-6)))
                for y in range(low, top + 1):
                    if ring and y == low:
                        w.set(x, y, z, "stone_bricks")
                    else:
                        mix_set(c, x, y, z, MASONRY)
                if low - yi >= 0.4 and low - 1 > lvl and w.name(x, low - 1, z) in SOFT:
                    w.set(x, low - 1, z, stair("stone_brick", "east" if x > xc else "west", top=True))
            else:
                _down(w, c, x, top, z, MASONRY, lvl)
            if not ring:
                b = DECK.at(x, top, z)
                w.set(x, top, z, b)
                for y in (top + 1, top + 2, top + 3):
                    if not w.is_air(x, y, z):
                        w.set(x, y, z, "air")
                if s.h2(x) % 2:
                    w.set(x, top + 1, z, fill.SLAB.get(b, "cobblestone_slab") + "[type=bottom]")
    for x in (s.x1 - 2, s.x2 + 2):                                       # low buttresses at the abutments' corners
        for sj in (-1, 1):
            z = z0 + sj * (face + 1)
            if not w.inside(x, lvl, z):
                continue
            high = min(s.top(x) - 1, lvl + 2)
            _down(w, c, x, high, z, MASONRY, lvl)
            w.set(x, high + 1, z, stair("stone_brick", "north" if sj > 0 else "south"))
    # the parapets, and the retaining walls along the ramps
    ends = {}
    for sj in (-1, 1):
        z = z0 + sj * face
        for side in (-1, 1):
            x = s.x1 - 3 if side < 0 else s.x2 + 3
            n = 0
            while n < 12:                                                # as far as the ramp stands above the ground
                if s.h2(x) < 0 or s.g.h2[z - P.Z0, x - P.X0] >= 0:
                    break
                if n >= 1 and s.ground(x, sj * face) >= (s.h2(x) + 1) // 2:
                    break
                x += side
                n += 1
            ends[(sj, side)] = x - side
    for sj in (-1, 1):
        z = z0 + sj * face
        xa, xb = ends[(sj, -1)], ends[(sj, 1)]
        for x in range(xa, xb + 1):
            if not w.inside(x, lvl, z):
                continue
            base = (s.h2(x) + 1) // 2
            if w.name(x, base, z) in SOFT:
                _down(w, c, x, base, z, MASONRY, lvl)
            for y in range(base + 1, base + 4):
                if not w.is_air(x, y, z):
                    w.set(x, y, z, "air")
            pillar = x in (xa, xb, s.x1 - 2, s.x2 + 2)
            if pillar:
                w.set(x, base + 1, z, "stone_bricks")
                lit = x in (s.x1 - 2, s.x2 + 2) and (x < xc) == (sj < 0)
                if lit:
                    w.set(x, base + 2, z, "chiseled_stone_bricks")
                    kit.lamp(c, x, base + 3, z, "post")
                else:
                    w.set(x, base + 2, z, "stone_brick_slab[type=bottom]")
            else:
                w.set(x, base + 1, z, "mossy_stone_brick_wall" if hash01(x, 3, z, 1313) < 0.18 else "stone_brick_wall")
    kit.note(c, "bridgename", int(round(xc)), crown + 2, z0 + face, text=s.spec["name"])


def timber(w, s):
    """A timber bridge: plank deck on stringers and cross beams, piles with knee braces under the rails, a fence
    rail between two-rail posts over the piles, stone under the banks' ends and four tall end posts (two of them
    carry the lamps)."""
    c = Canvas(w, 0, 0, 0)
    hw, lvl, z0 = s.half, s.level, s.z
    rail = hw + 1
    long = s.x2 - s.x1 + 1
    piles = {s.x1, s.x2}
    if long > 6:
        piles.add((s.x1 + s.x2) // 2)
    for x in range(s.x1 - 1, s.x2 + 2):
        top = s.top(x)
        over = s.x1 <= x <= s.x2
        for j in range(-hw, hw + 1):
            z = z0 + j
            if not w.inside(x, top, z):
                continue
            mix_set(c, x, top, z, PLANKS)
            for y in (top + 1, top + 2, top + 3):
                if not w.is_air(x, y, z):
                    w.set(x, y, z, "air")
            if not over:
                _down(w, c, x, top - 1, z, WET, lvl, limit=8)            # the abutment under the deck's end
            elif w.name(x, top - 1, z) in SOFT:
                if x in piles:
                    w.set(x, top - 1, z, "spruce_log[axis=z]")           # the cross beam on its piles
                elif abs(j) == hw:
                    w.set(x, top - 1, z, "spruce_log[axis=x]")           # the stringers
        for sj in (-1, 1):
            z = z0 + sj * rail
            if not w.inside(x, top, z):
                continue
            if w.name(x, top, z) in SOFT:
                if over:
                    w.set(x, top, z, "spruce_log[axis=x]")               # the outrigger the rail stands on
                else:
                    mix_set(c, x, top, z, WET)                           # the abutment's wing
                    _down(w, c, x, top - 1, z, WET, lvl, limit=8)
            if over and x in piles:
                y = top - 1
                while y > lvl - 8 and w.name(x, y, z) in SOFT:
                    w.set(x, y, z, "dark_oak_log[axis=y]")
                    y -= 1
            elif over and w.name(x, top - 1, z) in SOFT:
                if x - 1 in piles:                                       # knee braces either side of a pile
                    w.set(x, top - 1, z, stair("dark_oak", "west", top=True))
                elif x + 1 in piles:
                    w.set(x, top - 1, z, stair("dark_oak", "east", top=True))
            for y in (top + 1, top + 2, top + 3):
                if not w.is_air(x, y, z):
                    w.set(x, y, z, "air")
            if not over:
                w.set(x, top + 1, z, "dark_oak_log[axis=y]")             # the tall posts on the banks
                w.set(x, top + 2, z, "dark_oak_log[axis=y]")
                if (x < s.x1) == (sj < 0):
                    kit.lamp(c, x, top + 3, z, "post")
                else:
                    w.set(x, top + 3, z, slab("spruce"))
            elif x in piles:
                w.set(x, top + 1, z, "spruce_fence")
                w.set(x, top + 2, z, "spruce_fence")
            else:
                w.set(x, top + 1, z, "spruce_fence")
    # the name's board hangs on the rail between two posts
    ps = sorted(piles)
    kit.note(c, "bridgename", (ps[0] + ps[1]) // 2 if ps[1] - ps[0] > 1 else ps[0], s.top(s.x1) + 2, z0 + rail,
             text=s.spec["name"])


def plan(g):
    """Under and beside a bridge the water lies at one level: a step of the stream moves upstream of it."""
    for spec in P.BRIDGES:
        s = Site(g, spec)
        reach = s.half + 4
        sl = (slice(s.z - reach - P.Z0, s.z + reach + 1 - P.Z0), slice(s.x1 - 2 - P.X0, s.x2 + 3 - P.X0))
        wat = g.water[sl]
        wet = wat > -900
        if not wet.any():
            continue
        low = int(wat[wet].min())
        g.water[sl] = np.where(wet, low, wat)
        g.bed[sl] = np.where(wet, np.minimum(g.bed[sl], low - 1.4), g.bed[sl])


def build(w, g, log=print):
    made, marks = [], []
    for spec in P.BRIDGES:
        s = Site(g, spec)
        if not w.inside((s.x1 + s.x2) // 2, s.level, s.z):
            continue
        (stone if spec["kind"] == "stone" else timber)(w, s)
        made.append(spec["name"])
        marks.append(dict(name=spec["name"], road=spec["road"], x=(s.x1 + s.x2) / 2.0, z=s.z,
                          y=s.top((s.x1 + s.x2) // 2) + 1, water=s.level, kind=spec["kind"],
                          x1=s.x1, x2=s.x2, half=s.half))
    w.marks["bridges"] = marks
    log("bridges: %d: %s" % (len(made), ", ".join(made)))


def check(use, marks):
    """Every stretch of road over water must belong to a bridge of the plan (marks: what build() left in
    isle.json for each bridge it made)."""
    from scipy import ndimage
    lab, n = ndimage.label(use == land.BRIDGE, structure=np.ones((3, 3)))
    loose = []
    for i in range(1, n + 1):
        zs, xs = np.nonzero(lab == i)
        cx, cz = xs.mean() + P.X0, zs.mean() + P.Z0
        if not any(abs(cz - m["z"]) <= m["half"] + 1 and m["x1"] - 1 <= cx <= m["x2"] + 1 for m in marks):
            loose.append((round(float(cx)), round(float(cz)), len(zs)))
    return loose
