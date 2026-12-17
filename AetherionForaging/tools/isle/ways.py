"""The built ways of the Foraging Isle: what the strand road needs to be walked from the landing to the summit.

  level(g)       after the roads are graded: the landing's stage and the lift's platforms are plots at one height
  build(w, g)    the pieces, in this order: the landing (stage, return pad, first signpost), the four bridges (Petal
                 Bridge in stone, Crown Bridge and the Shrine Footbridge in timber, the Let-Down Bridge hung from
                 two timber towers over the gorge), the two gates on their steps (the Ranger's Gate, the Root Arch)
                 with their walled ramps, the Ember Lift against its squared cliff, and last the rails along every
                 drop beside a way

Every crossing is written in a frame that runs along its road (Frame: local x along the road, local z across it),
so one builder serves an east-west and a north-south crossing alike; the stone and timber bridges are the main
island's (mainisle/bridges.py), carried over into that frame. Lamps are marks (kit.lamp: dress.py turns them into
lamp props with their light blocks); names, doors and signposts are notes (kit.note); what the server needs
(gate boxes, the lift's two stands, the pads) goes into w.marks for the config step.
"""
import math

import numpy as np

import fill
import kit
import land
import plan as P
from build import Canvas, Mix, RoofMat, gable_roof, mix_set, pyramid_roof, slab, stair
from noise import hash01
from plan import X0, Z0

MASONRY = kit.STONE
ROUGH = kit.ROUGH
WET = Mix([("mossy_stone_bricks", 3), ("mossy_cobblestone", 3), ("stone_bricks", 2), ("cobblestone", 2)], scale=1.6,
          seed=1301)
DECK = Mix([("cobblestone", 4), ("andesite", 3), ("stone_bricks", 2.2), ("mossy_cobblestone", 0.8)], scale=1.7,
           seed=1303)
PLANKS = Mix([("spruce_planks", 5), ("dark_oak_planks", 1.2)], scale=1.4, seed=1305)
FIELD = Mix([("cobblestone", 4), ("andesite", 2.6), ("mossy_cobblestone", 1.4), ("stone_bricks", 1.0),
             ("tuff", 0.6)], scale=2.2, seed=1307)
PAVE = Mix([("stone_bricks", 4), ("andesite", 2.0), ("polished_andesite", 1.4), ("cracked_stone_bricks", 0.6),
            ("mossy_stone_bricks", 0.5)], scale=1.8, seed=1309)
SHINGLES = RoofMat("spruce", "dark_oak", share=0.18, ridge="dark_oak", seed=1311)
# the Old Heart's wood: its roots come up through the ground far from the trunk (the Root Arch is one)
HEARTWOOD = Mix([("dark_oak_wood", 5), ("spruce_wood", 1.6), ("stripped_dark_oak_wood", 0.5)], scale=2.0, seed=1313)
SOFT = {"air", "water", "short_grass", "tall_grass", "fern", "large_fern", "moss_carpet", "snow", "dandelion",
        "poppy", "pink_petals", "dead_bush", "azure_bluet", "oxeye_daisy", "cornflower"}
RAIL = {"sun": "red_sandstone_wall", "gloam": "mossy_cobblestone_wall", "brine": "mossy_cobblestone_wall",
        "crown": "mossy_cobblestone_wall"}


def hip_roof(c, x1, z1, x2, z2, y, mat, overhang=1, steep=True):
    """build.pyramid_roof, with a full block under the top course where it lies two over the last ring (a steep
    roof's peak would otherwise float)."""
    top = pyramid_roof(c, x1, z1, x2, z2, y, mat, overhang=overhang, steep=steep)
    X, Z = x2 - x1 + 1 + 2 * overhang, z2 - z1 + 1 + 2 * overhang
    n = (min(X, Z) + 1) // 2
    xa, xb = x1 - overhang + n - 1, x2 + overhang - (n - 1)
    za, zb = z1 - overhang + n - 1, z2 + overhang - (n - 1)
    if steep and (xa == xb or za == zb):
        for x in range(xa, xb + 1):
            for z in range(za, zb + 1):
                c.set(x, top - 1, z, "dark_oak_planks")
    return top


# ----------------------------------------------------------------------------------------------- the frame
class Frame:
    """A straight stretch of road seen along it: local x runs along the road (world x for an east-west road, world
    z for a north-south one), local z across it (+z is south of an east-west road, west of a north-south one)."""

    def __init__(self, w, axis, line):
        self.w, self.axis, self.line = w, axis, line
        self.c = Canvas(w, 0, 0, line) if axis == "x" else Canvas(w, line, 0, 0, rot=1)

    def xz(self, a, j):
        x, _, z = self.c.at(a, 0, j)
        return x, z

    def cell(self, field, a, j):
        x, z = self.xz(a, j)
        return field[z - Z0, x - X0]

    def inside(self, a, y, j):
        x, yy, z = self.c.at(a, y, j)
        return self.w.inside(x, yy, z)

    def soft(self, a, y, j):
        return self.inside(a, y, j) and self.c.name(a, y, j) in SOFT


def _down(fr, a, y, j, mix, level=-999, limit=16, wet=True):
    """Masonry (or any mix) from y down to the ground, through air, water and plants."""
    n = 0
    while n < limit and fr.soft(a, y, j):
        m = WET if wet and y <= level + 1 and hash01(a, y, j, 1311) < 0.6 else mix
        if isinstance(m, str):
            fr.c.set(a, y, j, m)
        else:
            mix_set(fr.c, a, y, j, m)
        y -= 1
        n += 1
    return n


def _clear(fr, a, y1, y2, j):
    for y in range(y1, y2 + 1):
        if fr.inside(a, y, j) and not fr.c.is_air(a, y, j):
            fr.c.set(a, y, j, "air")


# ----------------------------------------------------------------------------------------------- water bridges
class Crossing:
    """Where a road crosses water on a straight stretch: the run of bridge cells along it, the water's level."""

    def __init__(self, g, w, spec):
        self.g, self.w, self.spec = g, w, spec
        cx, cz = spec["at"]
        self.fr = Frame(w, spec["axis"], cz if spec["axis"] == "x" else cx)
        self.c = self.fr.c
        road = g.roads[spec["road"]]
        self.half = hw = int(math.floor(road["width"] / 2.0 + 1e-6))
        self.lanes = list(range(-hw, hw + 1))
        a0 = int(cx if spec["axis"] == "x" else cz)
        wet = [a for a in range(a0 - 16, a0 + 17)
               if any(self.fr.cell(g.use, a, j) == land.BRIDGE for j in self.lanes)]
        if not wet:
            raise ValueError("no water under %s" % spec["name"])
        mid = min(wet, key=lambda a: abs(a - a0))
        a = b = mid
        while a - 1 in wet:
            a -= 1
        while b + 1 in wet:
            b += 1
        self.x1, self.x2 = a, b
        self.level = int(max(self.fr.cell(g.water, x, j) for x in range(a, b + 1) for j in self.lanes))

    def h2(self, a):
        return int(self.fr.cell(self.g.h2, a, 0))

    def top(self, a):
        return self.h2(a) // 2

    def ground(self, a, j):
        return int(self.fr.cell(self.g.H, a, j))


def _channel(s, reach):
    """The water goes straight under the bridge: the banks between the abutments are cut down to the stream."""
    g, fr, c = s.g, s.fr, s.c
    box = set((a, j) for a in range(s.x1, s.x2 + 1) for j in range(-reach, reach + 1))
    for (a, j) in sorted(box):
        if not fr.inside(a, s.level, j) or fr.cell(g.water, a, j) > -900:
            continue
        ok = True
        for da, dj in ((1, 0), (-1, 0), (0, 1), (0, -1)):              # no water may stand against lower ground
            p = (a + da, j + dj)
            if p in box:
                continue
            wet = fr.cell(g.water, *p)
            if (wet > -900 and wet != s.level) or (wet < -900 and fr.cell(g.H, *p) < s.level):
                ok = False
        if not ok:
            continue
        _clear(fr, a, s.level + 1, s.top(a) + 2, j)
        c.set(a, s.level, j, "water")
        c.set(a, s.level - 1, j, "gravel" if hash01(a, 1, j, 1321) < 0.6 else "cobblestone")
        c.set(a, s.level - 2, j, "cobblestone")


def stone_bridge(s):
    """A humped stone bridge (the main island's): one arch with its ring, abutments with low buttresses, parapets
    with pillars at the springings and the ends, running on as retaining walls where the ramps stand high."""
    c, fr = s.c, s.fr
    hw, lvl = s.half, s.level
    face = hw + 1
    _channel(s, face + 1)
    xc = (s.x1 + s.x2) / 2.0
    ls = (s.x2 - s.x1 + 1) / 2.0 + 0.5
    crown = s.top(int(round(xc)))
    spring = lvl + 1
    for a in range(s.x1 - 2, s.x2 + 3):
        top = s.top(a)
        t = abs(a - xc) / ls
        for j in range(-face, face + 1):
            if not fr.inside(a, top, j):
                continue
            ring = abs(j) == face
            if t < 1.0:
                yi = spring + (crown - spring) * math.sqrt(max(0.0, 1.0 - t * t))
                low = min(top, int(math.ceil(yi - 1e-6)))
                for y in range(low, top + 1):
                    if ring and y == low:
                        c.set(a, y, j, "stone_bricks")
                    else:
                        mix_set(c, a, y, j, MASONRY)
                if low - yi >= 0.4 and low - 1 > lvl and fr.soft(a, low - 1, j):
                    c.set(a, low - 1, j, stair("stone_brick", "east" if a > xc else "west", top=True))
            else:
                _down(fr, a, top, j, MASONRY, lvl)
            if not ring:
                wx, wy, wz = c.at(a, top, j)
                b = DECK.at(wx, wy, wz)
                c.set(a, top, j, b)
                _clear(fr, a, top + 1, top + 3, j)
                if s.h2(a) % 2:
                    c.set(a, top + 1, j, fill.SLAB.get(b, "cobblestone_slab") + "[type=bottom]")
    for a in (s.x1 - 2, s.x2 + 2):                                      # low buttresses at the abutments' corners
        for sj in (-1, 1):
            j = sj * (face + 1)
            if not fr.inside(a, lvl, j) or fr.cell(s.g.h2, a, j) >= 0:
                continue
            high = min(s.top(a) - 1, lvl + 2)
            _down(fr, a, high, j, MASONRY, lvl)
            c.set(a, high + 1, j, stair("stone_brick", "north" if sj > 0 else "south"))
    ends = {}
    for sj in (-1, 1):                                                  # the parapets run on along high ramps
        j = sj * face
        for side in (-1, 1):
            a = s.x1 - 3 if side < 0 else s.x2 + 3
            n = 0
            while n < 12:
                if s.h2(a) < 0 or fr.cell(s.g.h2, a, j) >= 0:
                    break
                if n >= 1 and s.ground(a, j) >= (s.h2(a) + 1) // 2:
                    break
                a += side
                n += 1
            ends[(sj, side)] = a - side
    for sj in (-1, 1):
        j = sj * face
        xa, xb = ends[(sj, -1)], ends[(sj, 1)]
        for a in range(xa, xb + 1):
            if not fr.inside(a, lvl, j):
                continue
            if (a < s.x1 or a > s.x2) and fr.cell(s.g.h2, a, j) >= 0:     # the road bends under the parapet's line
                continue
            base = (s.h2(a) + 1) // 2
            if fr.soft(a, base, j):
                _down(fr, a, base, j, MASONRY, lvl)
            _clear(fr, a, base + 1, base + 3, j)
            if a in (xa, xb, s.x1 - 2, s.x2 + 2):
                c.set(a, base + 1, j, "stone_bricks")
                if a in (s.x1 - 2, s.x2 + 2) and (a < xc) == (sj < 0):
                    c.set(a, base + 2, j, "chiseled_stone_bricks")
                    kit.lamp(c, a, base + 3, j, "post")
                else:
                    c.set(a, base + 2, j, "stone_brick_slab[type=bottom]")
            else:
                c.set(a, base + 1, j, "mossy_stone_brick_wall" if hash01(a, 3, j, 1313) < 0.18 else "stone_brick_wall")
    kit.note(c, "bridgename", int(round(xc)), crown + 2, face, text=s.spec["name"])


def timber_bridge(s):
    """A timber bridge (the main island's): plank deck on stringers and cross beams, piles with knee braces under
    the rails, a fence rail between two-rail posts over the piles, stone under the banks' ends and four tall end
    posts (two carry the lamps)."""
    c, fr = s.c, s.fr
    hw, lvl = s.half, s.level
    rail = hw + 1
    piles = {s.x1, s.x2}
    if s.x2 - s.x1 + 1 > 6:
        piles.add((s.x1 + s.x2) // 2)
    for a in range(s.x1 - 1, s.x2 + 2):
        top = s.top(a)
        over = s.x1 <= a <= s.x2
        if not over and s.h2(a) < 0:                                    # no road past this end: no bank to build
            continue
        for j in range(-hw, hw + 1):
            if not fr.inside(a, top, j):
                continue
            mix_set(c, a, top, j, PLANKS)
            _clear(fr, a, top + 1, top + 3, j)
            if not over:
                _down(fr, a, top - 1, j, WET, lvl, limit=8)
            elif fr.soft(a, top - 1, j):
                if a in piles:
                    c.set(a, top - 1, j, "spruce_log[axis=z]")           # the cross beam on its piles
                elif abs(j) == hw:
                    c.set(a, top - 1, j, "spruce_log[axis=x]")           # the stringers
        for sj in (-1, 1):
            j = sj * rail
            if not fr.inside(a, top, j):
                continue
            if fr.soft(a, top, j):
                if over:
                    c.set(a, top, j, "spruce_log[axis=x]")               # the outrigger the rail stands on
                else:
                    mix_set(c, a, top, j, WET)
                    _down(fr, a, top - 1, j, WET, lvl, limit=8)
            if over and a in piles:
                y = top - 1
                while y > lvl - 8 and fr.soft(a, y, j):
                    c.set(a, y, j, "dark_oak_log[axis=y]")
                    y -= 1
            elif over and fr.soft(a, top - 1, j):
                if a - 1 in piles:
                    c.set(a, top - 1, j, stair("dark_oak", "west", top=True))
                elif a + 1 in piles:
                    c.set(a, top - 1, j, stair("dark_oak", "east", top=True))
            _clear(fr, a, top + 1, top + 3, j)
            if not over:
                c.set(a, top + 1, j, "dark_oak_log[axis=y]")             # the tall posts on the banks
                c.set(a, top + 2, j, "dark_oak_log[axis=y]")
                if (a < s.x1) == (sj < 0):
                    kit.lamp(c, a, top + 3, j, "post")
                else:
                    c.set(a, top + 3, j, slab("spruce"))
            elif a in piles:
                c.set(a, top + 1, j, "spruce_fence")
                c.set(a, top + 2, j, "spruce_fence")
            else:
                c.set(a, top + 1, j, "spruce_fence")
    ps = sorted(piles)
    kit.note(c, "bridgename", (ps[0] + ps[1]) // 2 if ps[1] - ps[0] > 1 else ps[0], s.top(s.x1) + 2, rail,
             text=s.spec["name"])


# ----------------------------------------------------------------------------------------------- the Let-Down Bridge
def let_down(w, g, spec, log):
    """The Let-Down Bridge over the gorge: a timber deck three wide hung from two timber towers on the gorge's
    lips. The deck sags a block in the middle in half steps; stringers carry fence rails all the way (a fall into
    the gorge kills); every third board is a cross beam with an iron hanger up to the rope cable over it; behind
    each tower the cables run down to anchor posts. The Frostpine side is the gate's (level 12)."""
    (ax, az), (bx, bz) = spec["a"], spec["b"]
    fr = Frame(w, "z", ax)
    c = fr.c
    deck = g.gorge_deck
    a1, a2 = min(az, bz), max(az, bz)
    span = [a for a in range(a1, a2 + 1) if fr.cell(g.H, a, 0) < deck - 2]
    s1, s2 = min(span), max(span)
    t1, t2 = s1 - 2, s2 + 2                                             # the towers stand on the lips
    mid, half = (t1 + t2) / 2.0, (t2 - t1) / 2.0
    SAG = 1.0

    def stand(a):
        """Where one stands on the deck: the road's height off the span, sagging between the towers."""
        if a <= t1 or a >= t2:
            return deck + 1.0
        k = 1 - ((a - mid) / half) ** 2
        return deck + 1.0 - round(2 * SAG * k) / 2.0

    def board_y(a):
        S = stand(a)
        return int(S - 1) if S == int(S) else int(S - 0.5)

    road_lo = a1 + 3                                                    # where the two roads' own cells end
    road_hi = a2 - 3
    for a in range(road_lo, road_hi + 1):
        S = stand(a)
        yb = board_y(a)
        beam = (a - t1) % 3 == 0 or a in (t1, t2)
        for j in range(-1, 2):                                          # the boards
            if not fr.inside(a, yb, j):
                continue
            if a <= t1 or a >= t2:                                      # on firm ground: planks on a stone footing
                mix_set(c, a, yb, j, PLANKS) if S == int(S) else c.set(a, yb, j, slab("spruce"))
                _down(fr, a, yb - 1, j, FIELD, limit=6, wet=False)
            elif beam:
                c.set(a, yb, j, "spruce_slab[type=top]" if S == int(S) else "spruce_slab[type=bottom]")
                c.set(a, yb - 1, j, "spruce_log[axis=z]")
            else:
                c.set(a, yb, j, ("spruce_slab[type=top]" if S == int(S) else "spruce_slab[type=bottom]")
                      if hash01(a, 5, j, 1331) < 0.82 else
                      ("dark_oak_slab[type=top]" if S == int(S) else "dark_oak_slab[type=bottom]"))
            _clear(fr, a, yb + 1, int(S) + 3, j)
        for sj in (-1, 1):                                              # stringers and rails, both sides
            j = 2 * sj
            if not fr.inside(a, yb, j):
                continue
            ys = yb - 1
            if a <= t1 or a >= t2:
                _down(fr, a, yb - 1, j, FIELD, limit=6, wet=False)
                if fr.soft(a, yb, j):
                    mix_set(c, a, yb, j, FIELD)
                base = yb + 1
            else:
                c.set(a, ys, j, "spruce_log[axis=x]" if not beam else "spruce_log[axis=z]")
                base = ys + 1
            top = int(math.ceil(S))                                     # 1.5 high over the boards at least
            for y in range(base, top + 1):
                c.set(a, y, j, "spruce_fence")
            _clear(fr, a, top + 1, top + 2, j)
    # the towers: two posts each side of the deck, a cross beam and braces, a cap
    tops = {}
    for t in (t1, t2):
        S = stand(t)
        ytop = int(S) + 7
        for sj in (-1, 1):
            j = 3 * sj
            y = ytop
            while y >= int(S) - 1:
                c.set(t, y, j, "dark_oak_log[axis=y]")
                y -= 1
            _down(fr, t, y, j, "dark_oak_log[axis=y]", limit=12, wet=False)
            c.set(t, ytop - 2, 2 * sj, stair("spruce", "north" if sj > 0 else "south", top=True))
        for j in range(-3, 4):
            c.set(t, ytop + 1, j, "spruce_log[axis=z]")
        for j in range(-4, 5):
            c.set(t, ytop + 2, j, slab("dark_oak"))
        c.set(t, ytop + 1, -4, stair("dark_oak", "north", top=True))
        c.set(t, ytop + 1, 4, stair("dark_oak", "south", top=True))
        for sj in (-1, 1):
            kit.lamp(c, t, int(S) + 3, 4 * sj, "wall", back="north" if sj > 0 else "south")
        tops[t] = ytop
    # the rope cables over the deck (rope props), the iron hangers from the beams up to them, the anchors behind
    import decor
    for sj in (-1, 1):
        xw = ax - 2 * sj + 0.5                                          # world x of the cable (over the rails)
        y_a, y_b = tops[t1] + 1.0, tops[t2] + 1.0                       # under the towers' cross beams
        low = deck + 3.0
        sag = (y_a + y_b) / 2.0 - low
        decor.rope(w, (xw, y_a, t1 + 0.5), (xw, y_b, t2 + 0.5), sag=sag, thick=1.3)
        for a in range(t1 + 1, t2):
            if (a - t1) % 3:
                continue
            k = (a - t1) / float(t2 - t1)
            cy = y_a + (y_b - y_a) * k - sag * 4 * k * (1 - k)
            S = stand(a)
            ytop = int(math.ceil(S))
            for y in range(ytop + 1, int(math.floor(cy))):
                c.set(a, y, 2 * sj, "chain[axis=y]")
        for t, back in ((t1, -5), (t2, 5)):                             # down to an anchor post behind the tower
            S = stand(t)
            aa = t + back
            yg = int(fr.cell(g.H, aa, 3 * sj))
            c.set(aa, yg + 1, 3 * sj, "dark_oak_log[axis=y]")
            mix_set(c, aa, yg, 3 * sj, FIELD)
            decor.rope(w, (ax - 3 * sj + 0.5, tops[t] + 1.0, t + 0.5), (ax - 3 * sj + 0.5, yg + 1.8, aa + 0.5),
                       sag=0.3, thick=1.3)
    # its name hangs under the near tower's cross beam, over the middle of the deck, read from the gate's stand
    kit.note(c, "bridgename", t1, tops[t1], 0, text=spec["name"], face="west")
    x0, z0 = fr.xz(t1, 0)
    w.marks.setdefault("gates", []).append(dict(id="gorge_bridge", name=spec["name"], level=12,
                                                box=[ax - 4, deck - 2, t1 - 3, ax + 4, deck + 12, t1 + 1],
                                                stand=[ax + 0.5, deck + 1.0, t1 - 4 + 0.5]))
    log("let-down bridge: deck %d, span z %d..%d, towers z %d, %d" % (deck, s1, s2, t1, t2))
    return dict(name=spec["name"], road=spec["road"], kind="rope", axis="z", line=ax, a1=road_lo, a2=road_hi,
                deck=deck, towers=[t1, t2])


# ----------------------------------------------------------------------------------------------- the gates
def _gate_frame(w, key):
    gs = P.GATE_STEPS[key]
    return gs, Frame(w, "x", gs["z"])


def _palisade(w, g, gs, fr, y_hi, a_lo, a_hi, skip):
    """Along the step's top edge on both sides of the gate: a timber palisade (stripped spruce posts, a rail of
    logs, spikes), so the step reads as a guarded line, not a hillside."""
    c = fr.c
    n = 0
    for j in list(range(-26, 27)):
        if any(lo <= j <= hi for lo, hi in skip):
            continue
        edge = None
        for a in range(a_lo, a_hi + 1):                                  # the first cell of the high side
            hh, hl = fr.cell(g.H, a, j), fr.cell(g.H, a - 1, j)
            if hh >= y_hi - 2 and hl <= hh - 3:
                edge = a
                break
        if edge is None or fr.cell(g.use, edge, j) != land.FREE:
            continue
        y = int(fr.cell(g.H, edge, j))
        for k in range(1, 4):
            c.set(edge, y + k, j, "stripped_spruce_log[axis=y]")
        c.set(edge, y + 4, j, "spruce_fence" if hash01(edge, 7, j, 1341) < 0.7 else "air")
        if j % 4 == 0:
            c.set(edge + 1, y + 1, j, stair("spruce", "east"))            # a brace behind every fourth post
        n += 1
    return n


def rangers_gate(w, g, log):
    """The Ranger's Gate on the step from Elderwood Vale up to Frostpine (level 5): a gatehouse straddling the road
    at the top of its walled ramp. Two towers of field stone with a timber top storey and steep shingle roofs, the
    passage between them under a stone arch with a timber gallery over it, a palisade along the step's edge."""
    gs, fr = _gate_frame(w, "rangers_gate")
    c = fr.c
    gx = gs["x"]
    y0 = g.gate_y["rangers_gate"]                                       # the road's top block at the gate
    S = y0 + 1                                                          # where one stands in the passage
    a1, a2 = gx, gx + 6                                                 # the gatehouse's depth along the road
    floor_y = {}
    for (j1, j2) in ((-9, -3), (3, 9)):                                 # the two towers
        lowest = min(int(fr.cell(g.H, a, j)) for a in range(a1, a2 + 1) for j in range(j1, j2 + 1))
        for a in range(a1, a2 + 1):
            for j in range(j1, j2 + 1):
                edge_a, edge_j = a in (a1, a2), j in (j1, j2)
                y = lowest - 2
                while y < S + 9:
                    if edge_a or edge_j:
                        if edge_a and edge_j:
                            c.set(a, y, j, "stone_bricks" if (y - S) % 2 == 0 else "chiseled_stone_bricks"
                                  if (y - S) % 6 == 1 else "stone_bricks")
                        else:
                            mix_set(c, a, y, j, FIELD)
                    elif y < S:
                        mix_set(c, a, y, j, FIELD)
                    else:
                        c.set(a, y, j, "air")
                    y += 1
                for y in range(S + 9, S + 13):                              # the timber storey
                    if edge_a and edge_j:
                        c.set(a, y, j, "spruce_log[axis=y]")
                    elif edge_a or edge_j:
                        c.set(a, y, j, "spruce_planks" if (y - S) != 11 else "spruce_log[axis=%s]"
                              % ("z" if edge_a else "x"))
                    else:
                        c.set(a, y, j, "air")
                c.set(a, S + 8, j, "spruce_planks" if not (edge_a or edge_j) else "stone_bricks")
                c.set(a, S - 1, j, "spruce_planks" if not (edge_a or edge_j) else c.get(a, S - 1, j))
        for a in range(a1, a2 + 1):                                     # a jetty: the timber storey overhangs
            for j in (j1 - 1, j2 + 1):
                c.set(a, S + 8, j, stair("spruce", "north" if j < j1 else "south", top=True))
        for j in range(j1, j2 + 1):
            for a in (a1 - 1, a2 + 1):
                c.set(a, S + 8, j, stair("spruce", "east" if a < a1 else "west", top=True))
        for y in (S + 3, S + 6):                                        # arrow slits
            for j in (j1 + 3,):
                c.set(a1, y, j, "air")
                c.set(a1, y + 1, j, "air")
        for y in (S + 10, S + 11):                                      # windows in the timber storey
            for j in range(j1 + 2, j2 - 1, 2):
                c.set(a1, y, j, "spruce_trapdoor[facing=west,half=bottom,open=true]")
        hip_roof(c, a1, j1, a2, j2, S + 13, SHINGLES, overhang=1, steep=True)
        floor_y[(j1, j2)] = lowest
    # the passage: open five high, a round arch of stone brick, the gallery over it
    for a in range(a1, a2 + 1):
        for j in range(-2, 3):
            _clear(fr, a, S, S + 4, j)
        c.set(a, S + 4, -2, stair("stone_brick", "south", top=True))
        c.set(a, S + 4, 2, stair("stone_brick", "north", top=True))
        for j in range(-2, 3):
            c.set(a, S + 5, j, "stone_bricks")
        for j in range(-2, 3):
            for y in range(S + 6, S + 9):
                if a in (a1, a2) or y == S + 8:
                    c.set(a, y, j, "spruce_planks" if y < S + 8 else "spruce_log[axis=z]")
                else:
                    c.set(a, y, j, "air")
        for j in range(-2, 3):
            c.set(a, S + 9, j, "air")
    for j in (-1, 1):                                                   # gallery windows over the road, both faces
        for a in (a1, a2):
            c.set(a, S + 7, j, "spruce_fence")
    gable_roof(c, a1 - 1, -2, a2 + 1, 2, S + 9, SHINGLES, ridge_axis="x", overhang=0)
    for a in range(a1, a2 + 1):                                         # the road through: paved
        for j in range(-2, 3):
            wx, wy, wz = c.at(a, y0, j)
            c.set(a, y0, j, PAVE.at(wx, wy, wz))
    kit.lamp(c, a1 - 1, S + 3, -3, "wall", back="east")
    kit.lamp(c, a1 - 1, S + 3, 3, "wall", back="east")
    kit.lamp(c, a2 + 1, S + 3, -3, "wall", back="west")
    kit.lamp(c, a2 + 1, S + 3, 3, "wall", back="west")
    kit.note(c, "gatename", a1 - 1, S + 5, 0, text="The Ranger's Gate", face="west")
    n = _palisade(w, g, gs, fr, y0, gx - 6, gx + 6, skip=[(-10, 10)])
    w.marks.setdefault("gates", []).append(dict(id="rangers_gate", name="The Ranger's Gate", level=5,
                                                box=[gx - 1, y0 - 2, gs["z"] - 3, gx + 2, y0 + 6, gs["z"] + 3],
                                                stand=[gx - 3 + 0.5, None, gs["z"] + 0.5]))
    log("ranger's gate: road %d, towers on %s, palisade %d posts" % (y0, floor_y, n))


def _spline(pts, step=0.33):
    """Points along a Catmull-Rom curve through pts (3-D), about `step` apart."""
    out = []
    p = [pts[0]] + list(pts) + [pts[-1]]
    for i in range(1, len(p) - 2):
        p0, p1, p2, p3 = p[i - 1], p[i], p[i + 1], p[i + 2]
        n = max(2, int(math.dist(p1, p2) / step))
        for k in range(n):
            t = k / n
            t2, t3 = t * t, t * t * t
            out.append(tuple(0.5 * (2 * p1[a] + (-p0[a] + p2[a]) * t + (2 * p0[a] - 5 * p1[a] + 4 * p2[a] - p3[a]) * t2
                                    + (-p0[a] + 3 * p1[a] - 3 * p2[a] + p3[a]) * t3) for a in range(3)))
    out.append(tuple(pts[-1]))
    return out


def _tube(c, pts, rad, seed, cells=None):
    """A root: a gnarled round tube along a curve through pts, its radius running from rad[0] to rad[-1], with
    knots (bulges) here and there. Returns the cells (local coordinates) it fills."""
    cells = {} if cells is None else cells
    path = _spline(pts)
    L = [0.0]
    for i in range(1, len(path)):
        L.append(L[-1] + math.dist(path[i - 1], path[i]))
    total = max(L[-1], 1e-6)
    for (px, py, pz), l in zip(path, L):
        f = l / total
        r = rad[0] + (rad[-1] - rad[0]) * f
        knot = hash01(int(l), 3, seed, seed + 1)
        if knot > 0.8:
            r += (knot - 0.8) * 4.0 * math.sin(math.pi * ((l % 1.0)))
        r += (hash01(int(l * 2), 5, seed, seed + 2) - 0.5) * 0.35
        ri = int(math.ceil(r)) + 1
        for dx in range(-ri, ri + 1):
            for dy in range(-ri, ri + 1):
                for dz in range(-ri, ri + 1):
                    if dx * dx + dy * dy * 1.15 + dz * dz <= r * r:
                        cells[(int(math.floor(px + dx)), int(math.floor(py + dy)), int(math.floor(pz + dz)))] = 1
    return cells


def root_arch(w, g, log):
    """The Root Arch on the step from Brinefall up to the Blossom Shelf (level 30): one of the Old Heart's roots
    comes up out of the shelf south of the road (the Heart's side), arches high over it and dives back in to the
    north, gnarled, thick where it leaves the ground, with buttress roots splayed at both feet and a surface root
    crawling back towards the trunk. Thin roots climb down the step's face either side. No leaf comes near it
    (wood that touches leaves is a tree)."""
    gs, fr = _gate_frame(w, "root_arch")
    c = fr.c
    gx = gs["x"]
    y0 = g.gate_y["root_arch"]
    S = y0 + 1
    ax = gx + 3                                                          # the arch's line across the road
    main = [(ax + 5.0, y0 - 3.0, 15.0), (ax + 3.5, y0 + 1.5, 12.5), (ax + 2.2, y0 + 6.5, 9.5),
            (ax + 0.8, y0 + 10.5, 5.5), (ax - 0.4, y0 + 12.8, 1.0), (ax - 0.8, y0 + 12.6, -3.0),
            (ax - 0.2, y0 + 10.6, -7.0), (ax + 1.0, y0 + 6.8, -10.5), (ax + 2.2, y0 + 2.0, -13.0),
            (ax + 2.8, y0 - 3.0, -15.0)]
    cells = _tube(c, main, (3.4, 2.1), 1351)
    feet = [[(ax + 4.0, y0 + 0.5, 12.5), (ax + 8.5, y0 - 0.5, 14.0), (ax + 12.0, y0 - 1.5, 17.0)],
            [(ax + 3.0, y0 + 0.5, 13.5), (ax + 1.0, y0 - 0.5, 18.0), (ax + 2.0, y0 - 1.5, 22.0)],
            [(ax + 5.0, y0 + 0.0, 14.0), (ax + 6.0, y0 - 0.6, 20.0), (ax + 4.0, y0 - 0.8, 27.0),
             (ax + 5.0, y0 - 1.2, 33.0)],                                # the surface root back towards the trunk
            [(ax + 2.5, y0 + 0.5, -13.0), (ax + 6.5, y0 - 0.5, -15.5), (ax + 9.0, y0 - 1.5, -19.0)],
            [(ax + 2.0, y0 + 0.5, -13.5), (ax - 0.5, y0 - 0.5, -18.0), (ax - 1.0, y0 - 1.5, -21.0)],
            [(ax - 0.3, y0 + 9.5, -6.0), (ax - 2.5, y0 + 6.0, -8.0), (ax - 3.5, y0 + 1.0, -9.0)]]
    for k, p in enumerate(feet):
        _tube(c, p, (1.6, 0.6), 1361 + k, cells)
    for (x, y, z) in cells:
        if y > y0 - 6:
            wx, wy, wz = c.at(x, y, z)
            c.set(x, y, z, HEARTWOOD.at(wx, wy, wz))
    for j in range(-2, 3):                                              # the road stays clear under it
        for a in range(ax - 6, ax + 7):
            _clear(fr, a, S, S + 5, j)
    for (x, y, z) in list(cells):                                       # moss on its back, a little on the bark
        if (x, y + 1, z) in cells or y < y0 - 1:
            continue
        r = hash01(x, y, z, 1381)
        if fr.soft(x, y + 1, z) and r < 0.5:
            c.set(x, y + 1, z, "moss_carpet")
        elif r > 0.86:
            c.set(x, y, z, "moss_block")
    # roots down the step's face, north and south of the road: thin, crooked, into the low side's ground
    for j0 in (-11, -7, 6, 10, 14):
        x = gx - 1
        top = int(fr.cell(g.H, gx, j0))
        bot = int(fr.cell(g.H, gx - 2, j0))
        y = top
        jj = j0
        while y > bot:
            c.set(x, y, jj, "dark_oak_wood" if hash01(x, y, jj, 1371) < 0.7 else "spruce_wood")
            y -= 1
            if hash01(x, y, jj, 1373) < 0.25:
                jj += 1 if hash01(x, y, jj, 1375) < 0.5 else -1
        c.set(x, bot, jj, "rooted_dirt")
        if fr.soft(x - 1, bot + 1, jj):
            c.set(x - 1, bot + 1, jj, "moss_carpet")
    kit.note(c, "gatename", ax, y0 + 16, 0, text="The Root Arch", face="west")
    w.marks.setdefault("gates", []).append(dict(id="root_arch", name="The Root Arch", level=30,
                                                box=[gx - 1, y0 - 2, gs["z"] - 3, gx + 2, y0 + 6, gs["z"] + 3],
                                                stand=[gx - 3 + 0.5, None, gs["z"] + 0.5]))
    log("root arch: road %d, %d cells of root" % (y0, len(cells)))


def ramp_walls(w, g, log):
    """The walled ramps up to the two gates: a retaining wall beside the road from the ground up to its edge and a
    parapet on top, wherever the ramp stands over the ground beside it."""
    c = Canvas(w, 0, 0, 0)
    n = 0
    for name, r in g.ramps.items():
        road = g.roads[name]
        cells = set()
        for (px, pz) in r["points"]:
            for dx in range(-4, 5):
                for dz in range(-4, 5):
                    x, z = int(round(px)) + dx, int(round(pz)) + dz
                    if g.h2[z - Z0, x - X0] >= 0 and g.use[z - Z0, x - X0] in (land.ROAD, land.STREET):
                        cells.add((x, z))
        g.ramp_cells = getattr(g, "ramp_cells", set()) | cells
        for (x, z) in sorted(cells):
            top = int(g.h2[z - Z0, x - X0]) // 2
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, nz = x + dx, z + dz
                if (nx, nz) in cells or g.h2[nz - Z0, nx - X0] >= 0 or g.water[nz - Z0, nx - X0] > -900:
                    continue
                gy = int(g.H[nz - Z0, nx - X0])
                if gy >= top:
                    continue
                for y in range(gy - 1, top + 1):
                    mix_set(c, nx, y, nz, MASONRY)
                c.set(nx, top + 1, nz, "stone_brick_wall" if hash01(nx, 2, nz, 1391) < 0.8 else
                      "mossy_stone_brick_wall")
                n += 1
    log("ramp walls: %d cells" % n)


# ----------------------------------------------------------------------------------------------- the Ember Lift
def ember_lift(w, g, log):
    """The Ember Lift (level 20): a timber shaft against the squared cliff between Sunscar and the Gloamwood rim.
    Four posts and cross braces, a cage that rides in it, a winch house over the top with its brazier (the ember),
    a gangway onto the rim. The ride itself is the server's (marks: the two stands)."""
    L = P.LIFT
    c = Canvas(w, 0, 0, 0)
    x0 = L["x"]
    zf = int(math.floor(L["face_z"])) - 1                               # the last row of the top terrace
    base_y = int(g.H[int(L["base"][1]) - Z0, x0 - X0])
    top_y = max(int(g.H[z - Z0, x - X0]) for x in range(x0 - 2, x0 + 3) for z in range(zf - 2, zf + 1))
    xa, xb = x0 - 3, x0 + 3                                             # the shaft: 7 wide, 5 deep, its back on the cliff
    za, zb = zf + 1, zf + 5
    hi = top_y + 1                                                      # the gangway's floor level is top_y
    for x in range(xa, xb + 1):
        for z in range(za, zb + 1):
            corner = x in (xa, xb) and z in (za, zb)
            for y in range(base_y - 2, hi + 7):
                if corner:
                    c.set(x, y, z, "dark_oak_log[axis=y]")
                elif y <= base_y:
                    mix_set(c, x, y, z, FIELD)
                elif x in (xa, xb) or z == za:
                    if (y - base_y) % 5 == 0:
                        c.set(x, y, z, "spruce_log[axis=%s]" % ("z" if x in (xa, xb) else "x"))
                    elif x in (xa, xb) and z == (za + zb) // 2 and y > base_y + 3:
                        c.set(x, y, z, "spruce_fence")
                    else:
                        c.set(x, y, z, "air")
                else:
                    c.set(x, y, z, "air")
    for y in range(base_y + 5, hi + 2, 5):                              # diagonal braces on the two sides
        for x in (xa, xb):
            for k in range(1, 4):
                z = za + k
                yy = y - 5 + k
                if yy > base_y:
                    c.set(x, yy, z, stair("spruce", "south" if True else "north", top=False))
    for x in range(xa + 1, xb):                                         # the cage at the bottom
        for z in range(za + 1, zb):
            c.set(x, base_y, z, "spruce_planks" if (x + z) % 2 else "dark_oak_planks")
    for x in (xa + 1, xb - 1):
        for z in (za + 1, zb - 1):
            for y in range(base_y + 1, base_y + 4):
                c.set(x, y, z, "spruce_fence")
    for x in range(xa + 1, xb):
        c.set(x, base_y + 4, za + 1, "spruce_slab[type=bottom]")
        c.set(x, base_y + 4, zb - 1, "spruce_slab[type=bottom]")
        for y in range(base_y + 5, hi):
            c.set(x, y, (za + zb) // 2, "chain[axis=y]") if x == x0 else None
    # the gangway from the shaft's top back onto the rim, the winch house over the shaft
    for x in range(x0 - 2, x0 + 3):
        for z in range(zf - 2, za + 1):
            c.set(x, top_y, z, "spruce_planks" if z >= za else c.get(x, top_y, z))
            _clr = [c.set(x, y, z, "air") for y in range(top_y + 1, top_y + 4) if z >= za - 2]
    for x in range(xa, xb + 1):                                         # the winch house over the shaft
        for z in range(za, zb + 1):
            edge = x in (xa, xb) or z in (za, zb)
            corner = x in (xa, xb) and z in (za, zb)
            c.set(x, hi + 6, z, "spruce_planks" if not edge else "spruce_log[axis=%s]" % ("x" if z in (za, zb)
                                                                                         else "z"))
            for y in range(hi + 7, hi + 11):
                if corner:
                    c.set(x, y, z, "dark_oak_log[axis=y]")
                elif edge:
                    if y == hi + 10:
                        c.set(x, y, z, "spruce_log[axis=%s]" % ("x" if z in (za, zb) else "z"))
                    elif y in (hi + 8, hi + 9) and (x - xa) % 2 == 1 and z in (za, zb):
                        c.set(x, y, z, "spruce_trapdoor[facing=%s,half=bottom,open=true]"
                              % ("north" if z == za else "south"))
                    else:
                        c.set(x, y, z, "spruce_planks")
                else:
                    c.set(x, y, z, "air")
    for x in range(xa - 1, xb + 2):                                     # the jetty under the house
        c.set(x, hi + 6, za - 1, stair("spruce", "south", top=True))
        c.set(x, hi + 6, zb + 1, stair("spruce", "north", top=True))
    hip_roof(c, xa, za, xb, zb, hi + 11, SHINGLES, overhang=1, steep=True)
    kit.lamp(c, xa - 1, base_y + 3, zb, "wall", back="east")
    kit.lamp(c, xb + 1, base_y + 3, zb, "wall", back="west")
    for y in (top_y + 1, top_y + 2):                                    # a lamp post at the gangway's corner
        c.set(x0 + 3, y, zf, "spruce_fence")
    mix_set(c, x0 + 3, top_y, zf, FIELD)
    kit.lamp(c, x0 + 3, top_y + 3, zf, "post")
    kit.note(c, "brazier", x0, hi + 7, (za + zb) // 2, text="the ember")
    kit.lamp(c, x0, hi + 9, zb + 1, "wall", back="north")
    kit.note(c, "liftname", xa - 1, base_y + 1, zb + 2, text=L["name"], face="south")   # beside the way in
    w.marks["lift"] = dict(name=L["name"], level=20, base=[x0 + 0.5, base_y + 1.0, (za + zb) / 2.0 + 0.5],
                           top=[x0 + 0.5, top_y + 1.0, za + 0.5], shaft=[xa, base_y, za, xb, hi + 6, zb])  # the gangway
    w.marks.setdefault("gates", []).append(dict(id="ember_lift", name=L["name"], level=20,
                                                box=[xa, base_y, za, xb, base_y + 4, zb],
                                                stand=[x0 + 0.5, base_y + 1.0, zb + 3 + 0.5]))
    log("ember lift: base %d, top %d (rise %d)" % (base_y, top_y, top_y - base_y))


# ----------------------------------------------------------------------------------------------- the landing
def landing(w, g, log):
    """The landing stage: a round of dressed paving where the pad drops you, nothing standing over it; the return
    pad on the rim to the north-west (slime in a kerb, two lamp posts off its flight line); the first signpost
    where the Vale road leaves the stage."""
    c = Canvas(w, 0, 0, 0)
    lx, ly, lz = P.LANDING
    cx, cz = int(math.floor(lx)), int(math.floor(lz))
    y = int(ly) - 1
    for dx in range(-7, 8):
        for dz in range(-7, 8):
            d = math.hypot(dx, dz)
            if d > 6.6:
                continue
            x, z = cx + dx, cz + dz
            if not g.land[z - Z0, x - X0]:
                continue
            if d > 5.6:
                c.set(x, y, z, "stone_bricks" if (dx + dz) % 2 else "mossy_stone_bricks")
            elif d < 1.2:
                c.set(x, y, z, "chiseled_stone_bricks")
            elif abs(dx) <= 0 or abs(dz) <= 0:
                c.set(x, y, z, "polished_andesite")
            else:
                mix_set(c, x, y, z, PAVE)
            for yy in range(y + 1, y + 8):
                if not c.is_air(x, yy, z):
                    c.set(x, yy, z, "air")
    (pa, py, pc), (pb, _, pe) = P.RETURN_PAD
    for x in range(pa - 1, pb + 2):
        for z in range(pc - 1, pe + 2):
            inner = pa <= x <= pb and pc <= z <= pe
            c.set(x, py, z, "slime_block" if inner else "polished_andesite")
            mix_set(c, x, py - 1, z, FIELD)
            for yy in range(py + 1, py + 6):
                if not c.is_air(x, yy, z):
                    c.set(x, yy, z, "air")
    for (x, z) in ((pb + 2, pc - 1), (pb + 2, pe + 1)):                 # off the flight line (it leaves westward)
        c.set(x, py, z, "stone_bricks")
        c.set(x, py + 1, z, "spruce_fence")
        c.set(x, py + 2, z, "spruce_fence")
        kit.lamp(c, x, py + 3, z, "post")
    kit.note(c, "signpost", cx + 7, y + 1, cz + 3, text="sawyers|wayshrine|rangers_gate")
    # the pad's name on its post east of the lamps (out of their line as seen from the landing), turned to the
    # landing stage
    kit.note(c, "padname", pb + 4, py + 1, pe, text="Back to Forager's Leap", face="south",
             toward=[round(lx, 1), round(lz, 1)])
    w.marks["landing"] = dict(x=lx, y=ly, z=lz, stage=[cx - 6, y, cz - 6, cx + 6, y, cz + 6])
    w.marks["leap_return"] = dict(pad=[pa, py, pc, pb, py, pe], target=list(P.LEAP_HOME), arc=P.PAD_ARC)
    log("landing: stage at %d, return pad %s" % (y, P.RETURN_PAD))


# ----------------------------------------------------------------------------------------------- rails
def rails(w, g, log):
    """Along every drop beside a way: where the ground within two cells of a road's edge lies four or more below
    the road, a wall stands on the road's edge (two high on a half step, so no one hops it). A piece of one or two
    cells is left out: a lone post on a road's edge reads as a stray pillar, not as a rail."""
    c = Canvas(w, 0, 0, 0)
    sl = g.wsl
    use = g.use
    road = (g.h2 >= 0) & np.isin(use, (land.ROAD, land.STREET, land.PATH))
    way = (g.h2 >= 0) | (use == land.SITE) | (use == land.BRIDGE)
    n = 0
    zs, xs = np.nonzero(road[sl])
    z0, x0 = sl[0].start, sl[1].start
    region = fill.REGION
    ramp = getattr(g, "ramp_cells", set())
    cells = {}
    for zi, xi in zip(zs + z0, xs + x0):
        x, z = xi + X0, zi + Z0
        top = int(g.h2[zi, xi]) // 2
        half = int(g.h2[zi, xi]) % 2
        edge = False
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            for k in (1, 2):
                nx, nz = xi + dx * k, zi + dz * k
                if not (0 <= nx < P.SX and 0 <= nz < P.SZ):
                    break
                if way[nz, nx] or g.water[nz, nx] > -900:
                    break
                if not g.land[nz, nx] or g.H[nz, nx] <= top - 4:
                    edge = True
                    break
            if edge:
                break
        if not edge or not w.inside(x, top + 1, z) or (x, z) in ramp:
            continue
        reg = region[int(g.region[zi, xi])] if hasattr(g, "region") else "vale"
        mat = RAIL.get(reg, "cobblestone_wall")
        if hash01(x, 9, z, 1401) < 0.15 and mat == "cobblestone_wall":
            mat = "mossy_cobblestone_wall"
        cells[(int(x), int(z))] = (top, half, mat)
    lone = 0
    seen = set()
    for start in list(cells):
        if start in seen:
            continue
        piece, stack = [], [start]
        seen.add(start)
        while stack:
            p = stack.pop()
            piece.append(p)
            for dx in (-1, 0, 1):
                for dz in (-1, 0, 1):
                    q = (p[0] + dx, p[1] + dz)
                    if q in cells and q not in seen:
                        seen.add(q)
                        stack.append(q)
        if len(piece) <= 2:
            lone += len(piece)
            continue
        for (x, z) in piece:
            top, half, mat = cells[(x, z)]
            c.set(x, top + 1, z, mat)
            if half:
                c.set(x, top + 2, z, mat)
            w.marks.setdefault("rails", []).append([x, z])              # the road check knows them
            n += 1
    log("rails: %d cells along drops (%d in pieces too short to be a rail left out)" % (n, lone))


# ----------------------------------------------------------------------------------------------- boardwalks
MANGROVE = Mix([("mangrove_planks", 6), ("spruce_planks", 0.7)], scale=1.5, seed=1411)


CAUSEWAY_MAX = 16                    # a way that only clips the water's edge gets a bank of mud under it, no boardwalk


def _causeway(c, g, cells):
    """A few cells of road over the water's edge: the bank is carried out under them (mud below, the road's own
    surface on top, copied from the road cell beside it)."""
    for (x, z) in sorted(cells):
        h2 = int(g.h2[z - Z0, x - X0])
        top, half = h2 // 2, h2 % 2
        surf, slab = "packed_mud", None
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (-1, -1), (1, -1), (-1, 1)):
            nx, nz = x + dx, z + dz
            if (nx, nz) in cells or g.h2[nz - Z0, nx - X0] < 0 or g.use[nz - Z0, nx - X0] == land.BRIDGE:
                continue
            ntop = int(g.h2[nz - Z0, nx - X0]) // 2
            if c.name(nx, ntop, nz) not in SOFT:
                surf = c.name(nx, ntop, nz)
                break
        y = top - 1
        while y > top - 14 and c.name(x, y, z) in SOFT:
            c.set(x, y, z, "packed_mud" if y < top - 2 else "mud")
            y -= 1
        c.set(x, top, z, surf)
        for yy in range(top + 1, top + 4):
            if c.name(x, yy, z) in SOFT and c.name(x, yy, z) != "air":
                c.set(x, yy, z, "air")
        if half:
            c.set(x, top + 1, z, fill.SLAB.get(surf, "mud_brick_slab") + "[type=bottom]")


def boardwalks(w, g, made, log):
    """Every stretch of way over Brinefall's water that no planned bridge takes: a mangrove boardwalk at the road's
    own height (land.lay_roads lifts it over the water), posts down into the water at its edges every few cells,
    a fence rail along every edge over the water."""
    from scipy import ndimage
    c = Canvas(w, 0, 0, 0)
    codes = {P.FORESTS[k]["code"] for k in P.BOARDWALK_FORESTS}
    covered = np.zeros(g.use.shape, bool)
    for m in made:
        if m.get("kind") == "rope":
            continue
        fr = Frame(w, m["axis"], m["line"])
        for a in range(m["a1"] - 1, m["a2"] + 2):
            for j in range(-m["half"] - 1, m["half"] + 2):
                x, z = fr.xz(a, j)
                covered[z - Z0, x - X0] = True
    wet = (g.use == land.BRIDGE) & ~covered
    lab, n = ndimage.label(wet, structure=np.ones((3, 3)))
    way = (g.h2 >= 0) | (g.use == land.SITE)
    out = []
    for k in range(1, n + 1):
        zz, xx = np.nonzero(lab == k)
        fc = np.bincount(g.forest[zz, xx], minlength=8)
        if fc.argmax() not in codes:
            continue
        cells = set(zip((xx + X0).tolist(), (zz + Z0).tolist()))
        xs, zs = [p[0] for p in cells], [p[1] for p in cells]
        if len(cells) < CAUSEWAY_MAX:
            _causeway(c, g, cells)
            out.append(dict(name="Brinefall causeway", kind="causeway", box=[min(xs), min(zs), max(xs), max(zs)],
                            cells=len(cells)))
            continue
        posts = 0
        for (x, z) in sorted(cells):
            if not w.inside(x, 100, z):
                continue
            h2 = int(g.h2[z - Z0, x - X0])
            top, half = h2 // 2, h2 % 2
            mix_set(c, x, top, z, MANGROVE)
            if half:
                c.set(x, top + 1, z, "mangrove_slab[type=bottom]")
            for y in range(top + 1 + half, top + 4):
                if not c.is_air(x, y, z):
                    c.set(x, y, z, "air")
            outer = [(dx, dz) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))
                     if (x + dx, z + dz) not in cells and not way[z + dz - Z0, x + dx - X0]
                     and (g.water[z + dz - Z0, x + dx - X0] > -900 or g.H[z + dz - Z0, x + dx - X0] < top - 1)]
            if outer and (x * 3 + z * 5) % 4 == 0:                       # a post down to the bed
                y = top - 1
                while y > top - 12 and c.name(x, y, z) in SOFT:
                    c.set(x, y, z, "mangrove_log[axis=y]")
                    y -= 1
                posts += 1                        # (no roots round the posts: mangrove roots count as a crown)
            elif c.name(x, top - 1, z) in SOFT and (x + z) % 2 == 0:
                c.set(x, top - 1, z, "mangrove_log[axis=x]" if (z % 2) else "mangrove_log[axis=z]")
            if outer:
                c.set(x, top + 1 + half, z, "mangrove_fence")
        out.append(dict(name="Brinefall boardwalk", kind="boardwalk", box=[min(xs), min(zs), max(xs), max(zs)],
                        cells=len(cells), posts=posts))
    log("boardwalks: %d (%s)" % (len(out), ", ".join("%s %d cells" % (b["kind"], b["cells"]) for b in out)))
    return out


# ----------------------------------------------------------------------------------------------- driver
def level(g):
    """Plots at one height (after the roads are graded): the landing's stage."""
    lx, ly, lz = P.LANDING
    g.level_disk(lx, lz, 6.6, int(ly) - 1, margin=4)


def build(w, g, log=print):
    landing(w, g, log)
    made = []
    for spec in P.BRIDGES:
        if spec["kind"] == "rope":
            made.append(let_down(w, g, spec, log))
            continue
        s = Crossing(g, w, spec)
        (stone_bridge if spec["kind"] == "stone" else timber_bridge)(s)
        made.append(dict(name=spec["name"], road=spec["road"], kind=spec["kind"], axis=spec["axis"],
                         line=s.fr.line, a1=s.x1, a2=s.x2, half=s.half, water=s.level, deck=s.top((s.x1 + s.x2) // 2)))
        log("%s: %s over %d..%d (water %d, deck %d)" % (spec["name"], spec["kind"], s.x1, s.x2, s.level,
                                                        s.top((s.x1 + s.x2) // 2)))
    w.marks["bridges"] = made
    w.marks["boardwalks"] = boardwalks(w, g, made, log)
    ramp_walls(w, g, log)
    rangers_gate(w, g, log)
    root_arch(w, g, log)
    ember_lift(w, g, log)
    rails(w, g, log)
