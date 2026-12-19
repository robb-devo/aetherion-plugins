"""The building kit of the main island: Lullvane's houses, from the stone up.

One grammar, many houses. A Building is a set of wings (rectangles with storeys) on one floor level. The ground
storey is masonry on the wing's outer line; the storeys above are timber framed: the frame (sole beam, posts,
braces, wall plate) stands on that outer line and the plaster sits one block behind it, so every wall has depth and
shadow. A storey can step out over the street on brackets (jetty). Roofs are laid per wing from a profile in half
blocks (slab tips, plain courses, steep courses), with a dark barge board on the gables that is two blocks thick,
a truss in the gable (rafters, tie, king post) and valleys where wings meet. Wall dormers, oriels and chimneys are
features. Styles hold the materials, so a street keeps one family of colours while no two houses are alike.

Local frame: x to the right, z to the front (the front looks "south"), y up; y = 0 is the ground storey's floor,
level with the street. A Canvas turns the building to its street.

Rules of the world the kit keeps (docs/mainisland/DESIGN.md): no furniture from blocks (props do that), no vanilla
lamps (lamp() leaves a mark, dress.py sets the lamp prop and its light), no containers or work blocks as scenery,
no leaves on or beside the frame timber (a log that touches leaves is a tree the Foraging plugin fells), nothing
that burns, grows or falls.
"""
import numpy as np

from build import Mix, mix_set, stair, slab, turn_dir, SOFT
from noise import value, hash01, Rng

# what a window may look through (or past): open air, plants, a pot, a pane, water
SEE = {"air", "cave_air", "light", "barrier", "flower_pot", "snow", "rail", "torch", "water"}


def in_the_way(n):
    """Is a block of this name a wall before a window: a neighbour's wall, eave or post, the ground of a slope?
    (Air, plants, pots, glass and water are not.)"""
    if n in SEE or n in SOFT or n.startswith("potted_"):
        return False
    if n.endswith(("_carpet", "_leaves", "_pane", "_stained_glass")) or n in ("glass", "tinted_glass"):
        return False
    return True


DIRS = {"north": (0, -1), "south": (0, 1), "west": (-1, 0), "east": (1, 0)}
OPP = {"north": "south", "south": "north", "west": "east", "east": "west"}
RIGHT = {"south": "east", "north": "west", "west": "south", "east": "north"}    # to the right, seen from outside
LEFT = {f: OPP[d] for f, d in RIGHT.items()}
CCW = {"north": (-1, 0), "south": (1, 0), "east": (0, -1), "west": (0, 1)}  # a door facing f: the cell on its counterclockwise side
FACES = ("south", "north", "west", "east")

FULL = {"spruce": "spruce_planks", "dark_oak": "dark_oak_planks", "oak": "oak_planks", "birch": "birch_planks",
        "mangrove": "mangrove_planks", "warped": "warped_planks", "crimson": "crimson_planks",
        "acacia": "acacia_planks", "jungle": "jungle_planks", "cherry": "cherry_planks",
        "deepslate_tile": "deepslate_tiles", "deepslate_brick": "deepslate_bricks", "brick": "bricks",
        "mud_brick": "mud_bricks", "stone_brick": "stone_bricks", "mossy_stone_brick": "mossy_stone_bricks",
        "polished_blackstone_brick": "polished_blackstone_bricks", "prismarine_brick": "prismarine_bricks",
        "nether_brick": "nether_bricks", "red_nether_brick": "red_nether_bricks", "tuff_brick": "tuff_bricks",
        "quartz": "quartz_block", "purpur": "purpur_block"}


def full(mat):
    return FULL.get(mat, mat)


def line(rect, face):
    """The cells of one side of a rectangle, from the left as seen from outside."""
    x1, z1, x2, z2 = rect
    if face == "south":
        return [(x, z2) for x in range(x1, x2 + 1)]
    if face == "north":
        return [(x, z1) for x in range(x2, x1 - 1, -1)]
    if face == "west":
        return [(x1, z) for z in range(z1, z2 + 1)]
    return [(x2, z) for z in range(z2, z1 - 1, -1)]


def inside(rect, x, z):
    return rect[0] <= x <= rect[2] and rect[1] <= z <= rect[3]


def split(m):
    """A wall of m cells between its corner posts as bays with one post between each two: the bay widths.
    Bays of three and four read best (a window with its shutters, a pair of windows); two is a cage."""
    if m <= 6:
        return [m]
    best = None
    for k in range(2, m):
        free = m - (k - 1)
        if free < 2 * k:
            break
        base, r = divmod(free, k)
        if base > 4 or (base == 4 and r):
            continue
        bays = [base] * k
        if k == 2 and r == 1:
            bays = [base, base + 1]
            r = 0
        if r % 2:
            if k % 2 == 0:
                continue
            bays[k // 2] += 1
            r -= 1
        i = (k - 1) // 2 - (1 if k % 2 else 0)
        while r > 0 and i >= 0:
            bays[i] += 1
            bays[k - 1 - i] += 1
            r -= 2
            i -= 1
        if r:
            continue
        score = sum(abs(b - 3.4) + (0.6 if b <= 2 else 0.0) for b in bays) / k + (0.3 if k % 2 == 0 else 0.0)
        if best is None or score < best[0]:
            best = (score, bays)
    return best[1] if best else [m]


def bay_posts(n):
    """Posts along a wall line of n cells (both corners are posts): (post indices, [(first cell, width)] of bays)."""
    if n < 3:
        return list(range(n)), []
    posts, bays, i = [0], [], 1
    for b in split(n - 2):
        bays.append((i, b))
        i += b
        posts.append(i)
        i += 1
    return posts, bays


# ----------------------------------------------------------------------------------------------- materials
class Roofing:
    """A roof's covering: a main material in patches with one or two others (weathering), and the rim's timber."""

    def __init__(self, main, others=(), trim="dark_oak", ridge=None, seed=0, scale=1.7, eave=False, runs=True,
                 bands=()):
        self.main = main
        self.others = list(others)              # [(material, share)]
        self.trim = trim
        self.ridge = ridge or main
        self.seed = seed
        self.scale = scale
        self.eave = eave                        # the lowest course in the rim's timber
        self.runs = runs                        # False: single tiles only (for coverings of strong contrast)
        self.bands = tuple(bands)               # courses (k, counted up from the wall's line) laid in the trim

    def at(self, wx, wy, wz, k=None):
        """The tile of a cell. A roof is laid in courses, so its weathering runs along them: a few tiles in a row
        that were replaced or have gone dark, a single one here and there, more of them in the two courses over
        the eaves where the wet stands (k: the course, counted up from the wall's line). No blots."""
        if not self.others:
            return self.main
        if not self.runs:
            v = float(hash01(wx, wy, wz, self.seed + 3))
            acc = 0.0
            for mat, share in self.others:
                acc += share
                if v < acc:
                    return mat
            return self.main
        run = float(value(wx + wz, wy * 7.31 + 0.5, self.scale * 1.25, self.seed))
        v = 0.72 * run + 0.28 * float(hash01(wx, wy, wz, self.seed + 3))
        q = self._quantiles()
        boost = 1.9 if (k is not None and k <= 1) else 1.0
        acc = 0.0
        for mat, share in self.others:
            acc += share * boost
            if v < float(np.interp(min(acc, 0.95), q[0], q[1])):
                return mat
        return self.main

    def _quantiles(self):
        """What value of the weathering noise lies under a given share of the cells (measured once)."""
        q = getattr(self, "_q", None)
        if q is None:
            xs = np.arange(4000)
            v = np.array([0.72 * float(value(x * 3 + 1, (x % 61) * 7.31 + 0.5, self.scale * 1.25, self.seed))
                          + 0.28 * float(hash01(x, x % 61, x * 7, self.seed + 3)) for x in xs.tolist()])
            shares = np.linspace(0.0, 1.0, 41)
            q = self._q = (shares, np.quantile(v, shares))
        return q

    def but(self, **kw):
        r = Roofing.__new__(Roofing)
        r.__dict__.update(self.__dict__)
        r.__dict__.update(kw)
        r.__dict__.pop("_q", None)
        return r


class Style:
    """The materials of a house."""

    def __init__(self, name, base, quoin, frame, plaster, roof, base2=None, glass="glass_pane", floor=None,
                 door=None, shutter=None, plaster2=None, wood=None):
        self.name = name
        self.base = base                        # Mix: the masonry
        self.base2 = base2 or base              # Mix: its lowest course and the footing (rougher)
        self.quoin = quoin                      # block: corners, string courses
        self.frame = frame                      # the frame's log without _log: "stripped_dark_oak"
        self.wood = wood or frame.replace("stripped_", "")      # the wood of braces and brackets (stairs)
        self.plaster = plaster                  # Mix: the infill between the timbers
        self.plaster2 = plaster2 or plaster     # Mix: the gables' infill
        self.roof = roof                        # Roofing
        self.glass = glass
        self.floor = floor or Mix([(FULL[self.wood], 1)])
        self.door = door or self.wood
        self.shutter = shutter or self.wood

    def log(self, axis="y"):
        return "%s_log[axis=%s]" % (self.frame, axis)

    def but(self, **kw):
        s = Style.__new__(Style)
        s.__dict__.update(self.__dict__)
        s.__dict__.update(kw)
        return s


STANDS_IN = ("air", "light", "short_grass", "tall_grass", "fern", "large_fern", "dead_bush", "pink_petals",
             "dandelion", "poppy", "blue_orchid", "allium", "azure_bluet", "red_tulip", "orange_tulip", "white_tulip",
             "pink_tulip", "oxeye_daisy", "cornflower", "lily_of_the_valley", "moss_carpet")


def feet(w, x, z, top, down=14):
    """Where one stands in the column (x, z): the first free cell over the highest block at or under `top`."""
    y = top
    while y > top - down and w.name(x, y, z) in STANDS_IN:
        y -= 1
    return y + 1


def stand(w, x, z, top, down=14):
    """The height to stand at in the column (x, z), as a float: half a block lower on a slab or a stair."""
    y = feet(w, x, z, top, down)
    s = w.get(x, y - 1, z)
    n = s.split("[")[0]
    if (n.endswith("_slab") and "type=bottom" in s) or (n.endswith("_stairs") and "half=bottom" in s):
        return y - 0.5
    return float(y)


def lamp(c, x, y, z, kind="wall", back=None):
    """A lamp belongs here: for now a mark; dress.py turns the marks into lamp props with their light blocks."""
    wx, wy, wz = c.at(x, y, z)
    if not hasattr(c.w, "lamps"):
        c.w.lamps = []
    c.w.lamps.append(dict(x=wx, y=wy, z=wz, kind=kind, back=turn_dir(back, c.rot) if back else None))


def note(c, key, x, y, z, **extra):
    """A point other passes need (a door, a sign's bracket, a stage)."""
    wx, wy, wz = c.at(x, y, z)
    if not hasattr(c.w, "notes"):
        c.w.notes = []
    d = dict(key=key, x=wx, y=wy, z=wz)
    for k, v in extra.items():
        d[k] = turn_dir(v, c.rot) if k in ("face", "facing") else v
    c.w.notes.append(d)


# ----------------------------------------------------------------------------------------------- the record
# Every Building that is built leaves one entry in w.buildings (Building._record), in world cells:
#   id, role (what it is for: 'home', 'shop:baker', 'tavern' ...; None where its builder set none: interiors.py
#   then reads made_by), made_by (the builders' functions, innermost first: ['town.house', 'capital.build']),
#   district (plan.DISTRICTS' nearest), lit, box [x1, y1, z1, x2, y2, z2] (y1 the ground floor's block, y2 the roof),
#   ground and storey (heights), storeys [{f, floor (the floor block's y), ceiling (the y of the floor or loft over
#   it), rooms [[x1, z1, x2, z2] rectangles of the room cells: inside the walls]}], wings [{rect, floors, stone,
#   storeys [{f, floor, ceiling, outer (the frame's line), body (the walls' line)}]}], doors [{cells [the lower
#   halves], face (the way it looks out), outside (the cell before it), wide}], windows [{cells (the glass), face,
#   f, closed (walled up by a house built later)}], lights (the kit's light blocks), stairs (none: the kit builds
#   no stair, so the storeys over the ground storey are closed rooms), reach (the storeys a player walks into:
#   [0] with a door) and building (the Building itself; not written to isle.json). A builder that cuts its own
#   openings after build() (an arcade, a porch) is read from the blocks by interiors.py.
def rects(cells):
    """Cells (x, z) as a short list of rectangles [x1, z1, x2, z2] that cover exactly them (rows merged)."""
    rows = {}
    for (x, z) in cells:
        rows.setdefault(z, []).append(x)
    runs = []
    for z in sorted(rows):
        xs = sorted(rows[z])
        a = xs[0]
        for i in range(1, len(xs) + 1):
            if i == len(xs) or xs[i] != xs[i - 1] + 1:
                runs.append((a, xs[i - 1], z))
                if i < len(xs):
                    a = xs[i]
    out, open_ = [], {}
    for (a, b, z) in runs:
        r = open_.pop((a, b), None)
        if r is not None and r[3] == z - 1:
            r[3] = z
        else:
            if r is not None:
                out.append(r)
            r = [a, z, b, z]
        open_[(a, b)] = r
    out.extend(open_.values())
    return sorted(out, key=lambda r: (r[1], r[0]))


def made_by(skip=("kit",), most=3):
    """The functions that built a thing, innermost first, as 'module.function' (outside this module)."""
    import sys
    f, out = sys._getframe(1), []
    while f is not None and len(out) < most:
        mod = f.f_globals.get("__name__", "?")
        if mod not in skip and mod != __name__:
            out.append("%s.%s" % (mod, f.f_code.co_name))
        f = f.f_back
    return out


def district(x, z):
    """The name of the district a point lies in (plan.DISTRICTS, the nearest by its own radius), or None."""
    import math
    import plan
    best, name = 1e9, None
    for (n, dx, dz, r) in plan.DISTRICTS:
        d = math.hypot(x - dx, z - dz) / (r * 1.1)
        if d <= 1.0 and d < best:
            best, name = d, n
    return name


def record(c, role, rect, floor, ceiling, doors=(), lit=True):
    """A building no kit.Building built (a cabin of lying logs, a hut laid by hand) in w.buildings like the kit's
    own (see 'the record' above), so interiors.py furnishes it and check.py tests it: one storey whose room is the
    local rect (x1, z1, x2, z2) of the canvas c, its floor blocks at local y `floor`, its ceiling at `ceiling`;
    doors: the (x, y, z, face) of each door block at its foot, face the way out."""
    reg = getattr(c.w, "buildings", None)
    if reg is None:
        reg = c.w.buildings = []
    a, b = c.at(rect[0], floor, rect[1]), c.at(rect[2], ceiling, rect[3])
    x1, z1, x2, z2 = min(a[0], b[0]), min(a[2], b[2]), max(a[0], b[0]), max(a[2], b[2])
    ds = []
    for (x, y, z, face) in doors:
        dx, dz = DIRS[face]
        ds.append(dict(cells=[list(c.at(x, y, z))], face=turn_dir(face, c.rot), outside=list(c.at(x + dx, y, z + dz)),
                       wide=1))
    rec = dict(id=len(reg), role=role, made_by=made_by(), district=district((x1 + x2) / 2.0, (z1 + z2) / 2.0),
               lit=lit, box=[x1 - 1, a[1], z1 - 1, x2 + 1, b[1], z2 + 1], ground=ceiling - floor, storey=0,
               storeys=[dict(f=0, floor=a[1], ceiling=b[1], rooms=[[x1, z1, x2, z2]])], wings=[], doors=ds,
               windows=[], lights=[], stairs=[], reach=[0] if ds else [], building=None)
    reg.append(rec)
    return rec

# ----------------------------------------------------------------------------------------------- roofs
# profile: (half blocks per cell outside the wall plate, rises in half blocks per cell from the plate inwards)
PROFILES = {
    "plain": (2, [2]),              # 45 degrees
    "flare": (1, [2, 2, 4]),        # a slab tip, two plain courses, then steep: the bell-cast roof of the town
    "tall": (2, [2, 4]),            # one plain course, then steep
    "steep": (2, [4]),              # two up per one in
    "low": (1, [1]),                # slabs: one up per two in
    "soft": (1, [1, 1, 2]),         # two slab courses, then plain: wide sheds and barns
    "spire": (2, [4, 6, 8]),        # a tower's spire
    "needle": (2, [6, 8, 10]),
}


# a tower's cap (a hip roof: every wall carries an eave): the blocks each ring of the cap rises over the ring outside
# it, from the ring over the wall inward (the last number repeats). The eave ring stands out over the wall on the
# plate's level and is carried on corbels; the cap rises slowly over the eave and steepens to the top (bell-cast);
# a finial stands on the top.
CAPS = {
    "steep": (1, 2, 2, 2),
    "spire": (1, 2, 2, 2, 3),
    "needle": (1, 2, 3, 3, 4),
    "pavilion": (1, 1, 1, 2, 2, 2),
}


def cap_tops(prof, n):
    """The y of each ring's top block over the wall plate, for rings k = -1 (the eave) .. n - 1 (the top)."""
    steps = CAPS.get(prof, (1, 1, 2, 2))
    t, out = 0, {-1: 0}
    for k in range(n):
        t += steps[min(k, len(steps) - 1)]
        out[k] = t
    return out


def profile(name):
    out, rises = PROFILES[name]

    def h2(k):
        if k <= 0:
            return k * out
        h = 0
        for i in range(k):
            h += rises[min(i, len(rises) - 1)]
        return h
    return h2


class Part:
    """One roof over a rectangle (the wall plate's line). P: the plate's y."""

    def __init__(self, rect, axis, P, prof="plain", over=None, kind="gable", hh=2, low=None, wing=None, m=None):
        self.rect, self.axis, self.P, self.prof, self.kind = rect, axis, P, prof, kind
        self.over = dict(north=1, south=1, west=1, east=1)
        self.over.update(over or {})
        self.hh, self.low, self.wing, self.m = hh, low, wing, m
        self.light = False                      # a thin rim (dormers)
        self._cells = None

    def cells(self):
        """(x, z) -> (H2: the element's underside in half blocks, rise, up-slope direction, kind, ridge, k)."""
        if self._cells is not None:
            return self._cells
        x1, z1, x2, z2 = self.rect
        o = self.over
        h2 = profile(self.prof) if self.kind != "hip" else None
        if self.kind == "hip":
            kc = min(x2 - x1, z2 - z1) // 2                 # the top ring (one cell, or a short ridge)
            tops = cap_tops(self.prof, kc + 1)
            if (x2 - x1) % 2 or (z2 - z1) % 2 or x2 - x1 != z2 - z1:
                tops[kc] = tops[kc - 1] + 1 if kc >= 1 else tops[kc]   # a ridge, not a point: it stays low
        out = {}
        for x in range(x1 - o["west"], x2 + o["east"] + 1):
            for z in range(z1 - o["north"], z2 + o["south"] + 1):
                kn, ks, kw, ke = z - z1, z2 - z, x - x1, x2 - x
                ridge = False
                kind = "roof"
                if self.kind == "lean":
                    k = {"north": kn, "south": ks, "west": kw, "east": ke}[self.low]
                    d = OPP[self.low]
                    if (x < x1 or x > x2) if self.low in ("north", "south") else (z < z1 or z > z2):
                        kind = "rim"
                else:
                    if self.axis == "x":
                        cand, ends = [(kn, "south"), (ks, "north")], [(kw, "east"), (ke, "west")]
                    else:
                        cand, ends = [(kw, "east"), (ke, "west")], [(kn, "south"), (ks, "north")]
                    k, d = min(cand, key=lambda t: t[0])
                    ridge = cand[0][0] == cand[1][0]
                    ek, ed = min(ends, key=lambda t: t[0])
                    if self.kind == "hip":
                        if ek < k:
                            k, d, ridge = ek, ed, False
                        k = max(k, -1)
                        ridge = k == kc
                        lo = self.P + (tops[k - 1] + 1 if k >= 0 else 0)
                        out[(x, z)] = (2 * lo, 2 * (self.P + tops[k] - lo + 1), d, kind, ridge, k)
                        continue
                    elif self.kind == "half":
                        if ek + self.hh < k:
                            k, d, ridge = ek + self.hh, ed, False
                        elif ek < 0:
                            kind = "rim"
                    elif ek < 0:
                        kind = "rim"
                out[(x, z)] = (2 * (self.P + 1) + h2(k), h2(k + 1) - h2(k), d, kind, ridge, k)
        self._cells = out
        return out

    def y(self, x, z):
        """The y of the roof's lowest block in this column (None outside)."""
        v = self.cells().get((x, z))
        return v[0] // 2 if v else None

    def top(self, x, z):
        v = self.cells().get((x, z))
        if not v:
            return None
        if self.kind == "hip":
            return v[0] // 2 + v[1] // 2 - 1
        return v[0] // 2 + (v[1] // 2 - 1 if v[1] >= 4 and not v[4] else 0)


# ----------------------------------------------------------------------------------------------- wings
class Wing:
    def __init__(self, b, x1, z1, x2, z2, floors, stone, axis, jetty, party, roof, prof, over, proud, style, hh,
                 low, plain, cap, crow=False):
        self.b = b
        self.r0 = (x1, z1, x2, z2)
        self.floors, self.stone, self.axis = floors, stone, axis
        self.jetty = dict(jetty or {})
        self.party = set(party)
        self.roof, self.prof, self.over, self.proud = roof, prof, over, proud
        self.s = style
        self.hh, self.low = hh, low
        self.plain = set(plain)
        self.cap = cap
        self.crow = crow                # stepped stone gables that rise above the roof
        self.hidden = set()
        self.part = None

    def framed(self, f):
        return f >= self.stone

    def rect(self, f):
        """The outer line of storey f (the masonry's face, the frame's face)."""
        x1, z1, x2, z2 = self.r0
        if f < 1 or not self.framed(f):
            return self.r0
        n = min(f - max(1, self.stone) + 1, self.cap)
        j = lambda face: self.jetty.get(face, 0) * n
        return (x1 - j("west"), z1 - j("north"), x2 + j("east"), z2 + j("south"))

    def body(self, f):
        """The storey's walls and rooms: behind the frame where the frame stands proud."""
        x1, z1, x2, z2 = self.rect(f)
        if self.framed(f) and self.proud:
            p = self.party
            return (x1 + (0 if "west" in p else 1), z1 + (0 if "north" in p else 1),
                    x2 - (0 if "east" in p else 1), z2 - (0 if "south" in p else 1))
        return (x1, z1, x2, z2)

    def P(self):
        return self.b.fy(self.floors)

    def gables(self):
        if self.roof in ("hip", "flat"):
            return ()
        if self.roof == "lean":
            return tuple(f for f in FACES if f not in (self.low, OPP[self.low]))
        return ("west", "east") if self.axis == "x" else ("north", "south")


class Building:
    def __init__(self, c, style, seed=0, ground=5, storey=4, front="south", lit=True):
        self.c, self.s = c, style
        self.seed = seed
        self.rng = Rng(seed * 7919 + 13)
        self.ground, self.storey, self.front = ground, storey, front
        self.wings, self.doors, self.feats, self.parts = [], [], [], []
        self.lit = lit
        self.open = {}              # (x, y, z) -> state: windows and doors in the walls
        self.dress = {}             # (x, y, z) -> state: cut stone in the wall around them (sills, heads)
        self.front_set = []         # (x, y, z, state, group, need): shutters, sills, pots before the walls
        self.reserved = set()       # frame-plane cells taken by them (no brace there)
        self.windows = {}           # (wing index, storey, face) -> list of facade indices with a window
        self.placed = []            # every window: its glass, cut stone, groups before the wall (to wall it up)
        self.role = None            # what the building is for (interiors.py furnishes by it): 'home', 'shop:baker', 'warehouse' ...

    # ------------------------------------------------------------------ description
    def fy(self, f):
        return 0 if f == 0 else self.ground + self.storey * (f - 1)

    def fh(self, f):
        return self.ground if f == 0 else self.storey

    def wing(self, x1, z1, x2, z2, floors=2, stone=1, axis="x", jetty=None, party=(), roof="gable", prof="plain",
             over=1, proud=True, style=None, hh=2, low=None, plain=(), cap=1, crow=False):
        w = Wing(self, x1, z1, x2, z2, floors, stone, axis, jetty, party, roof, prof, over, proud, style or self.s,
                 hh, low, plain, cap, crow)
        self.wings.append(w)
        return w

    def door(self, wing=0, face=None, at=None, wide=1, arch=False, lamp_side=None):
        self.doors.append(dict(wing=wing, face=face or self.front, at=at, wide=wide, arch=arch, lamp=lamp_side))
        return self

    def dormer(self, wing=0, face=None, at=None, width=3, height=3, prof="plain"):
        self.feats.append(dict(kind="dormer", wing=wing, face=face or self.front, at=at, width=width,
                               height=height, prof=prof))
        return self

    def oriel(self, wing=0, face=None, storey=1, at=None):
        self.feats.append(dict(kind="oriel", wing=wing, face=face or self.front, storey=storey, at=at))
        return self

    def chimney(self, x, z, rise=2, wide=1, axis="x"):
        self.feats.append(dict(kind="chimney", x=x, z=z, rise=rise, wide=wide, axis=axis))
        return self

    # ------------------------------------------------------------------ plan
    def _plan(self):
        # a tower stands clear of the roofs it adjoins: where a neighbour's roof would bury its cap, it rises
        # a storey or two (a turret on a house's corner, a gate tower before a hall)
        for w in self.wings:
            if w.roof != "hip":
                continue
            for o in self.wings:
                if o is w or o.roof in ("hip", "flat"):
                    continue
                a, b = w.rect(w.floors - 1), o.rect(o.floors - 1)
                if a[0] > b[2] + 1 or b[0] > a[2] + 1 or a[1] > b[3] + 1 or b[1] > a[3] + 1:
                    continue
                ridge = max(v[0] // 2 + v[1] // 2 for v in Part(b, o.axis, o.P(), o.prof, None, o.roof, o.hh,
                                                                  o.low).cells().values())
                n = 0
                while w.P() < ridge + 1 and n < 3:
                    w.floors += 1
                    w.stone += 1 if w.stone >= w.floors - 1 else 0
                    n += 1
        self.nf = max(w.floors for w in self.wings)
        self.U = []
        for f in range(self.nf):
            u = {}
            for w in self.wings:
                if w.floors > f:
                    x1, z1, x2, z2 = w.body(f)
                    for x in range(x1, x2 + 1):
                        for z in range(z1, z2 + 1):
                            u.setdefault((x, z), w)
            self.U.append(u)
        for w in self.wings:
            for face in FACES:
                cells = line(w.r0, face)[1:-1]
                for o in self.wings:
                    if o is not w and o.floors >= w.floors and all(
                            inside((o.r0[0] + 1, o.r0[1] + 1, o.r0[2] - 1, o.r0[3] - 1), x, z) for x, z in cells):
                        w.hidden.add(face)
        # each wing's roof is known before the openings are cut: a window never looks into a neighbour's roof
        for w in self.wings:
            if w.roof == "flat":
                continue
            top = w.floors - 1
            over = {}
            gab = w.gables()
            for face in FACES:
                over[face] = 0 if (face in w.party or face in w.hidden or (w.crow and face in gab)) else w.over
            w.part = Part(w.rect(top), w.axis, w.P(), w.prof, over, w.roof, w.hh, w.low, w, w.s.roof)

    def _edge(self, f, x, z):
        u = self.U[f]
        if (x, z) not in u:
            return False
        return any((x + a, z + b) not in u for a in (-1, 0, 1) for b in (-1, 0, 1))

    def _corner(self, f, x, z):
        u = self.U[f]
        ns = ((x, z - 1) not in u) or ((x, z + 1) not in u)
        we = ((x - 1, z) not in u) or ((x + 1, z) not in u)
        return ns and we

    def _solid(self, x, y, z, but=None):
        """Inside a wing's walls (its envelope up to the wall plate)?"""
        for w in self.wings:
            if w is but or y > w.P():
                continue
            f = 0
            while f + 1 < w.floors and y >= self.fy(f + 1):
                f += 1
            if inside(w.rect(f), x, z):
                return True
        return False

    def _facade(self, w, f, face):
        """One wall of a storey as (cells of its outer line, wall cell behind each, posts, bays)."""
        cells = line(w.rect(f), face)
        proud = w.framed(f) and w.proud
        dx, dz = DIRS[face]
        wall = [(x - dx, z - dz) for (x, z) in cells] if proud else cells
        posts, bays = bay_posts(len(cells))
        return cells, wall, posts, bays, proud

    def _exposed(self, f, face, cells, wall, proud, i):
        """Is this wall cell an outside wall with free air in front of it?"""
        if i <= 0 or i >= len(cells) - 1:
            return False
        dx, dz = DIRS[face]
        u = self.U[f]
        wx, wz = wall[i]
        if (wx, wz) not in u or not self._edge(f, wx, wz):
            return False
        return (wx + dx, wz + dz) not in u and (wx + 2 * dx, wz + 2 * dz) not in u

    def _frame_line(self, w, f, face):
        """Where the frame stands on one wall of a framed storey: (free, posts). free[i]: the frame stands on the
        line's cell i (it is not inside another wing); posts: the bays' posts and both ends of every free run."""
        cells, wall, posts, bays, proud = self._facade(w, f, face)
        fy = self.fy(f)
        u = self.U[f]
        n = len(cells)
        if proud:
            free = [(xz not in u) and not self._solid(xz[0], fy + 1, xz[1], but=w) for xz in cells]
        else:
            free = [(xz in u) and self._edge(f, xz[0], xz[1]) for xz in cells]
        pset = set(posts)
        for i in range(n):
            if free[i] and ((i > 0 and not free[i - 1]) or (i < n - 1 and not free[i + 1])):
                pset.add(i)
        return free, pset

    def _flush(self, w, f, face, cells):
        """Where w's proud frame line runs on the frame line of another wing that stands flush with it on this
        side (the outer lines of both storeys meet there): neither frame is drawn on such a stretch, the plaster
        shows between the posts that end it. own[i]: no wing's walls are on cell i, only flush frame lines, and w
        is the first of those wings: the stretch's window is w's (one window, not one of each wing side by side).
        """
        u = self.U[f]
        wi = self.wings.index(w)
        own = []
        for xz in cells:
            ok, seen = xz not in u, False
            for oi, o in enumerate(self.wings):
                if not ok:
                    break
                if o is w or f >= o.floors or not inside(o.rect(f), xz[0], xz[1]):
                    continue
                if o.framed(f) and o.proud and face not in o.party and xz in line(o.rect(f), face):
                    seen = True
                    ok = wi < oi
                else:
                    ok = False
            own.append(ok and seen)
        return own

    def _clear_view(self, w, f, face, cells, wall, proud, idx, rows, free, pset, blocked, own=None):
        """May a window stand in these cells of a facade? A window is whole: no post of its own frame or of
        another wing's before it (where two wings meet the frame line breaks and a post ends each run), no
        corner of the walls in it (glass round a corner is no window), and nothing of another opening touches
        it (two wings on one line would put their windows side by side). Nor does it look into what stands
        already: a neighbour's wall, eave or stair one block beyond its frame."""
        c = self.c
        dx, dz = DIRS[face]
        u = self.U[f]
        for i in idx:
            wx, wz = wall[i]
            if self._corner(f, wx, wz):
                return False
            for k in (1, 2):
                for y in rows:
                    if in_the_way(c.name(wx + k * dx, y, wz + k * dz)):
                        return False
            flush = own is not None and own[i]
            if free is not None and not flush and (not free[i] or i in pset):
                return False
            fx, fz = (cells[i][0], cells[i][1]) if proud else (wx + dx, wz + dz)
            for y in rows:
                if (not flush and self._solid(fx, y, fz, but=w)) or self._solid(fx + dx, y, fz + dz, but=w):
                    return False
            for o in self.wings:
                if o is w or o.part is None:
                    continue
                # a wing flush with w here has its eave over the window, as w's own: only below the head it is
                # in the way; any other roof is, down to the frame's head
                over = 0 if flush and f < o.floors and inside(o.rect(f), fx, fz) else 1
                for (ox, oz) in ((fx, fz), (fx + dx, fz + dz)):
                    v = o.part.cells().get((ox, oz))
                    if v and v[0] // 2 <= max(rows) + over and o.part.top(ox, oz) >= min(rows) - 1:
                        return False
        lo, hi = min(idx) - 1, max(idx) + 1
        for i in range(max(lo, 0), min(hi, len(wall) - 1) + 1):
            for y in range(min(rows) - 1, max(rows) + 2):
                if (wall[i][0], y, wall[i][1]) in blocked or (wall[i][0], y, wall[i][1], face) in blocked:
                    return False
        return True

    # ------------------------------------------------------------------ openings
    def _openings(self):
        c, rng = self.c, self.rng
        doors = {}
        # no window touches the cells of a door (and its jambs), of another window or (on that side) of a shutter
        blocked = set()
        glass = set()               # the cells of every window so far
        for d in self.doors:
            w = self.wings[d["wing"]]
            cells, wall, posts, bays, proud = self._facade(w, 0, d["face"])
            at = d["at"]
            if at is None:
                # the bay nearest the middle; in it, the cell nearest the middle
                mid = (len(cells) - 1) / 2.0
                s, b = min(bays, key=lambda t: abs(t[0] + (t[1] - 1) / 2.0 - mid) + 0.01 * t[0])
                at = s + (b - d["wide"]) // 2
            d["at"] = at
            doors[(d["wing"], d["face"])] = d
            for i in range(at - 1, at + d["wide"] + 1):
                if 0 <= i < len(wall):
                    for y in range(1, 5):
                        blocked.add((wall[i][0], y, wall[i][1]))
        for wi, w in enumerate(self.wings):
            s = w.s
            for f in range(w.floors):
                fy, fh = self.fy(f), self.fh(f)
                for face in FACES:
                    if face in w.party or face in w.hidden:
                        continue
                    cells, wall, posts, bays, proud = self._facade(w, f, face)
                    dx, dz = DIRS[face]
                    framed = w.framed(f)
                    front = face == self.front
                    door = doors.get((wi, face)) if f == 0 else None
                    taken = set()
                    if door:
                        self._door(w, door, cells, wall, proud, face)
                        taken = set(range(door["at"] - 1, door["at"] + door["wide"] + 1))
                    if f >= 1 and front and w.floors >= 3 and w.stone >= w.floors and face in w.gables():
                        # a warehouse's gable of stone keeps its middle for the loading doors and the hoist
                        mx = (len(cells) - 1) // 2
                        taken |= {mx - 1, mx, mx + 1}
                    for ft in self.feats:
                        if ft["kind"] == "oriel" and ft["wing"] == wi and ft["storey"] == f and ft["face"] == face:
                            # the oriel is that storey's window here: no other glass in or beside it
                            at = ft["at"] if ft["at"] is not None else (len(cells) - 1) // 2
                            taken |= set(range(at - 3, at + 4))
                    if face in w.plain:
                        continue
                    done = []
                    free, pset = self._frame_line(w, f, face) if framed else (None, set())
                    own = self._flush(w, f, face, cells) if framed and proud else None
                    if framed:
                        # the bays one sees: the runs between the posts that stand (where another wing's walls cut
                        # the frame line, a post ends it; on a flush stretch the posts of both lines end it)
                        see = [(free[i] and i not in pset) or (own is not None and own[i]) for i in range(len(cells))]
                        bays, i = [], 0
                        while i < len(see):
                            j = i
                            while j < len(see) and see[j]:
                                j += 1
                            if j > i:
                                bays.append((i, j - i))
                            i = j + 1
                    tmax = 1 if fh < 4 else (2 if fh <= 5 else 3)
                    for (b0, b) in bays:
                        if not front and not rng.chance(0.78 if face != OPP[self.front] else 0.6):
                            continue
                        ww = {1: 1, 2: 1, 3: 1, 4: 2, 5: 1, 6: 2}.get(b, 2)
                        if b == 2 and framed and rng.chance(0.35):
                            ww = 2
                        if b == 5 and rng.chance(0.4):
                            ww = 3
                        i0 = b0 + (b - ww) // 2
                        if b == 2 and ww == 1 and rng.chance(0.5):
                            i0 += 1
                        # the window the dice chose; where it cannot be whole, a narrower one in the bay's middle
                        tries = [(i0, ww)]
                        for nw in range(ww - 1, 0, -1):
                            m = b0 + (b - nw) // 2
                            tries += [(m, nw)] + ([(m + 1, nw)] if (b - nw) % 2 else [])
                        for n_try, (i0, ww) in enumerate(tries):
                            idx = list(range(i0, i0 + ww))
                            if any(i in taken for i in idx):
                                continue
                            if not all(self._exposed(f, face, cells, wall, proud, i) for i in idx):
                                continue
                            if n_try and free is None and not (self._exposed(f, face, cells, wall, proud, i0 - 1) and
                                                               self._exposed(f, face, cells, wall, proud, i0 + ww)):
                                continue    # a narrower one keeps a cell of open wall on either side
                            if self._clear_view(w, f, face, cells, wall, proud, idx, range(fy + 2, fy + 2 + tmax),
                                                free, pset, blocked, own):
                                break
                        else:
                            continue
                        y0 = fy + 2
                        tall = 1 if fh < 4 else (2 if fh <= 5 else 3)
                        if f == 0 and not front and rng.chance(0.3):
                            tall = 1
                            y0 = fy + 2
                        for i in idx:
                            for y in range(y0, y0 + tall):
                                self.open[(wall[i][0], y, wall[i][1])] = s.glass
                                blocked.add((wall[i][0], y, wall[i][1]))
                                glass.add((wall[i][0], y, wall[i][1]))
                        done.extend(idx)
                        rec = {"glass": [(wall[i][0], y, wall[i][1]) for i in idx for y in range(y0, y0 + tall)],
                               "dress": [], "groups": [], "wing": w, "f": f, "face": face}
                        self.placed.append(rec)
                        if not framed:
                            # a window in masonry has depth: its head is chamfered and, at the street, its sill
                            # slopes outward; both are cut from the quoins' stone and stay inside the wall
                            cut = s.quoin.replace("_bricks", "_brick")
                            for i in idx:
                                if y0 + tall < fy + fh:
                                    self.dress[(wall[i][0], y0 + tall, wall[i][1])] = stair(cut, OPP[face], top=True)
                                    rec["dress"].append((wall[i][0], y0 + tall, wall[i][1]))
                                if f == 0 and y0 - 1 > fy:
                                    self.dress[(wall[i][0], y0 - 1, wall[i][1])] = stair(cut, OPP[face])
                                    rec["dress"].append((wall[i][0], y0 - 1, wall[i][1]))
                        # in front of the wall: shutters, a sill, flowers
                        fr = (lambda i: cells[i]) if proud else (lambda i: (cells[i][0] + dx, cells[i][1] + dz))
                        hang = lambda i: free is None or (free[i] and i not in pset) or (own is not None and own[i])
                        room_l = i0 - 1 >= b0 and (i0 - 1) not in taken and hang(i0 - 1)
                        room_r = i0 + ww <= b0 + b - 1 and (i0 + ww) not in taken and hang(i0 + ww)
                        shut = framed and room_l and room_r and rng.chance(0.85 if front else 0.6)
                        if not framed and f >= 1 and room_l and room_r:
                            shut = rng.chance(0.5)
                        if not framed and f == 0 and not proud and room_l and room_r:
                            # at the street they lie flat on the wall (its own dice: the houses stay as they were)
                            shut = float(hash01(wall[i0][0] * 3 + 1, y0, wall[i0][1] * 5 + 2, self.seed + 91)) < (
                                0.55 if front else 0.3)
                        if shut:
                            # a shutter between two windows one cell apart would hang beside both: one of them
                            # would have it on one side only
                            for a, b2 in ((wall[i0 - 1], wall[i0]), (wall[i0 + ww], wall[i0 + ww - 1])):
                                bx, bz = 2 * a[0] - b2[0], 2 * a[1] - b2[1]
                                if any((bx, y, bz) in glass for y in range(y0, y0 + tall)):
                                    shut = False
                        if shut:
                            pair = self._group()
                            rec["groups"].append(pair)
                            for i in (i0 - 1, i0 + ww):
                                x, z = fr(i)
                                for y in range(y0, y0 + tall):
                                    self._front(x, y, z, "%s_trapdoor[facing=%s,open=true,half=bottom]"
                                                % (s.shutter, face), pair)
                                    blocked.add((wall[i][0], y, wall[i][1], face))   # no window next to it
                        if f >= 1 or proud:
                            sill = rng.chance(0.75 if front else 0.35)
                            if sill:
                                row = self._group()
                                rec["groups"].append(row)
                                for i in idx:
                                    x, z = fr(i)
                                    if framed:
                                        self._front(x, y0 - 1, z, "%s_trapdoor[facing=%s,open=false,half=top]"
                                                    % (s.shutter, face), row)
                                    else:
                                        self._front(x, y0 - 1, z, stair("stone_brick", OPP[face], top=True), row)
                                    if rng.chance(0.6 if front else 0.3):
                                        self._front(x, y0, z, rng.pick(POTS), row, need=False)
                    self.windows[(wi, f, face)] = done

    def _group(self):
        """A new set of things before the wall that stand together or not at all (a window's two shutters, the
        boards of its sill): one of them that finds its cell taken takes the others with it."""
        self.groups = getattr(self, "groups", 0) + 1
        return self.groups

    def _front(self, x, y, z, state, group=None, need=True):
        """Something before the wall (need=False: it goes with its group but does not hold it up: a pot)."""
        self.front_set.append((x, y, z, state, group, need))
        self.reserved.add((x, y, z))

    def _door(self, w, d, cells, wall, proud, face):
        c, s = self.c, w.s
        dx, dz = DIRS[face]
        i0, wide = d["at"], d["wide"]
        for k in range(wide):
            x, z = wall[i0 + k]
            if wide == 2:
                # a pair hinges on its outer jambs, so both leaves swing back to the walls and the whole frame is
                # open (Robb 2026-12-19: both used to swing into the middle). Vanilla's own pairing: a leaf whose
                # partner stands on its counterclockwise side hangs on its right hinge.
                ox, oz = wall[i0 + 1 - k]
                ccw = CCW[face]
                hinge = "right" if (ox - x, oz - z) == ccw else "left"
            else:
                hinge = "left" if self.rng.chance(0.5) else "right"
            self.open[(x, 1, z)] = "%s_door[facing=%s,half=lower,hinge=%s,open=false]" % (s.door, face, hinge)
            self.open[(x, 2, z)] = "%s_door[facing=%s,half=upper,hinge=%s,open=false]" % (s.door, face, hinge)
            if self.ground >= 5 and wide == 2 and d["arch"]:
                self.open[(x, 3, z)] = stair(s.quoin.replace("_bricks", "_brick"), LEFT[face] if k == 0
                                             else RIGHT[face], top=True)
        x, z = wall[i0]
        side = d["lamp"] or ("left" if self.rng.chance(0.5) else "right")
        li = i0 - 1 if side == "left" else i0 + wide
        lx, lz = wall[li][0] + dx, wall[li][1] + dz
        if proud:
            lx, lz = lx + dx, lz + dz
        lamp(c, lx, 2, lz, "wall", back=OPP[face])
        note(c, "door", wall[i0][0] + dx * (2 if proud else 1), 1, wall[i0][1] + dz * (2 if proud else 1), face=face)

    # ------------------------------------------------------------------ walls and floors
    def _walls(self):
        c = self.c
        for f in range(self.nf):
            fy, fh = self.fy(f), self.fh(f)
            for (x, z), w in self.U[f].items():
                s = w.s
                framed = w.framed(f)
                edge = self._edge(f, x, z)
                top = f == w.floors - 1
                if not edge:
                    # a room: floor, air, and the attic's floor above the last storey
                    if f == 0:
                        mix_set(c, x, 0, z, s.floor)
                        c.column_down(x, -1, z, "cobblestone", limit=12)
                    else:
                        mix_set(c, x, fy, z, s.floor)
                    for y in range(fy + 1, fy + fh):
                        c.set(x, y, z, "air")
                    if top:
                        mix_set(c, x, fy + fh, z, s.floor)
                    continue
                corner = self._corner(f, x, z)
                if f == 0:
                    wx, wy, wz = c.at(x, 0, z)
                    c.set(x, 0, z, s.base2.at(wx, wy, wz))
                    c.column_down(x, -1, z, s.base2.at(wx, wy - 1, wz), limit=12)
                elif framed:
                    mix_set(c, x, fy, z, s.floor)
                else:
                    c.set(x, fy, z, s.quoin)                    # a string course between masonry storeys
                for y in range(fy + 1, fy + fh):
                    st = self.open.get((x, y, z)) or self.dress.get((x, y, z))
                    if st:
                        c.set(x, y, z, st)
                    elif framed:
                        mix_set(c, x, y, z, s.plaster)
                    elif corner:
                        c.set(x, y, z, s.quoin)
                    else:
                        mix_set(c, x, y, z, s.base2 if (f == 0 and y == 1) else s.base)
                if top:
                    if framed:
                        mix_set(c, x, fy + fh, z, s.floor)
                    else:
                        c.set(x, fy + fh, z, s.quoin)           # the cornice
        # a door's lintel and jambs in masonry
        for d in self.doors:
            w = self.wings[d["wing"]]
            if w.framed(0):
                continue
            cells, wall, posts, bays, proud = self._facade(w, 0, d["face"])
            for k in range(d["wide"]):
                x, z = wall[d["at"] + k]
                if not d["arch"]:
                    c.set(x, 3, z, w.s.log("x" if d["face"] in ("north", "south") else "z"))
                elif self.ground >= 5:
                    c.set(x, 4, z, w.s.quoin)

    # ------------------------------------------------------------------ the frame
    def _frames(self):
        c, rng = self.c, self.rng
        for wi, w in enumerate(self.wings):
            s = w.s
            for f in range(w.floors):
                if not w.framed(f):
                    continue
                fy, fh = self.fy(f), self.fh(f)
                u = self.U[f]
                for face in FACES:
                    if face in w.party or face in w.hidden:
                        continue
                    cells, wall, posts, bays, proud = self._facade(w, f, face)
                    n = len(cells)
                    ax = "x" if face in ("north", "south") else "z"
                    free, pset = self._frame_line(w, f, face)
                    for i, (x, z) in enumerate(cells):
                        if not free[i]:
                            continue
                        end = i in (0, n - 1)
                        if f >= 1:
                            c.set(x, fy, z, s.log("y" if end else ax))
                        c.set(x, fy + fh, z, s.log("y" if end else ax))
                        if i in pset:
                            for y in range(fy + 1, fy + fh):
                                if (x, y, z) not in self.open:
                                    c.set(x, y, z, s.log("y"))
                    # brackets under a storey that steps out
                    if f >= 1 and cells != line(w.rect(f - 1), face):
                        for i in pset:
                            if free[i]:
                                x, z = cells[i]
                                if c.name(x, fy - 1, z) == "air":
                                    c.set(x, fy - 1, z, stair(s.wood, OPP[face], top=True))
                    if not proud:
                        continue
                    # braces in the bays: knees under the plate, struts on the sole, where no window is in the way
                    wins = set(self.windows.get((wi, f, face), ()))
                    for (b0, b) in bays:
                        if b < 2 or not all(free[i] for i in range(b0, b0 + b)):
                            continue
                        blank = not any(i in wins for i in range(b0, b0 + b))
                        yt = fy + fh - 1
                        for i, toward in ((b0, LEFT[face]), (b0 + b - 1, RIGHT[face])):
                            x, z = cells[i]
                            dx, dz = DIRS[face]
                            behind_glass = (x - dx, yt, z - dz) in self.open
                            if blank and (x, yt, z) not in self.reserved and not behind_glass:
                                c.set(x, yt, z, stair(s.wood, toward, top=True))
        ok = {}
        for (x, y, z, st, g, need) in self.front_set:
            if g is not None and need:
                ok[g] = ok.get(g, True) and c.name(x, y, z) == "air"
        for (x, y, z, st, g, need) in self.front_set:
            if (g is None or ok.get(g, True)) and c.name(x, y, z) == "air":
                c.set(x, y, z, st)

    # ------------------------------------------------------------------ roofs
    def _roofs(self):
        c = self.c
        for w in self.wings:
            if w.part is not None:
                self.parts.append(w.part)
        for ft in self.feats:
            if ft["kind"] == "dormer":
                self._dormer_part(ft)
        under = []
        corbels = []
        self.roof_top = {}
        for p in self.parts:
            m = p.m
            for (x, z), (H2, rise, d, kind, ridge, k) in p.cells().items():
                y = H2 // 2
                if self._dropped(p, x, y, z, H2):
                    continue
                wx, wy, wz = c.at(x, y, z)
                if p.kind == "hip":
                    mat = m.at(wx, wy, wz, k)               # a cap is one covering down to its flared eave
                else:
                    mat = m.trim if kind == "rim" or (m.eave and k < 0) or k in m.bands else m.at(wx, wy, wz, k)
                thick = kind == "rim" and not p.light
                hi = y
                if p.kind == "hip":
                    hi = cap_cell(c, x, y, z, mat, rise, d, ridge)
                    if k < 0:
                        corbels.append((p, x, y - 1, z, d))
                elif ridge:
                    c.set(x, y, z, slab(m.trim if kind == "rim" else m.ridge, top=bool(H2 % 2)))
                    if thick and H2 % 2 == 0:
                        under.append((x, y - 1, z, full(m.trim)))
                elif rise == 1:
                    c.set(x, y, z, slab(mat, top=bool(H2 % 2)))
                elif rise == 2:
                    c.set(x, y, z, stair(mat, d))
                    if thick and k > -p.over[OPP[d]]:
                        under.append((x, y - 1, z, stair(m.trim, OPP[d], top=True)))
                else:
                    nfull = rise // 2 - 1
                    for j in range(nfull):
                        c.set(x, y + j, z, full(mat))
                    c.set(x, y + nfull, z, stair(mat, d))
                    hi = y + nfull
                    if thick:
                        under.append((x, y - 1, z, stair(m.trim, OPP[d], top=True)))
                if hi > self.roof_top.get((x, z), -99):
                    self.roof_top[(x, z)] = hi
        for (x, y, z, st) in under:
            if c.name(x, y, z) == "air" and not self._solid(x, y, z):
                c.set(x, y, z, st)
        # a cap's eave rests on corbels, cut stone under a masonry storey, timber under a framed one
        for (p, x, y, z, d) in corbels:
            w = p.wing
            cut = w.s.wood if w.framed(w.floors - 1) else w.s.quoin.replace("_bricks", "_brick")
            if c.name(x, y, z) == "air" and not self._solid(x, y, z):
                c.set(x, y, z, stair(cut, d, top=True))
        for p in self.parts:
            if p.kind == "hip":
                self._finial(p)
            elif not p.light and p.kind in ("gable", "half"):
                self._apex(p)
        for w in self.wings:
            if w.part:
                self._gables(w)
        for ft in self.feats:
            if ft["kind"] == "dormer":
                self._dormer_walls(ft)

    def _finial(self, p):
        finial(self.c, p, self.roof_top)

    def _apex(self, p):
        """The gable's peak: where the barge boards meet over the ridge a short post of their timber stands up."""
        c = self.c
        cells = p.cells()
        ends = {}
        for (x, z), v in cells.items():
            if v[3] == "rim" and v[4]:
                key = (x < p.rect[0]) if p.axis == "x" else (z < p.rect[1])
                far = -x if p.axis == "x" and key else (x if p.axis == "x" else (-z if key else z))
                if key not in ends or far > ends[key][0]:
                    ends[key] = (far, x, z)
        for (_, x, z) in ends.values():
            H2 = cells[(x, z)][0]
            y = self.roof_top.get((x, z))
            if y is None or y != H2 // 2 or c.name(x, y + 1, z) != "air":
                continue
            # on a top slab the post stands on it; a bottom slab it replaces (it stands on the board's block)
            yy = y + 1 if H2 % 2 else y
            c.set(x, yy, z, "%s_fence" % p.m.trim)
            self.roof_top[(x, z)] = yy

    def _dropped(self, p, x, y, z, H2):
        for q in self.parts:
            if q is p:
                continue
            if inside(q.rect, x, z):
                v = q.cells().get((x, z))
                if v and v[0] > H2:
                    return True
        return self._solid(x, y, z, but=p.wing)

    def _gables(self, w):
        c, s, p = self.c, w.s, w.part
        P = w.P()
        top = w.floors - 1
        framed = w.framed(top)
        proud = framed and w.proud
        for face in w.gables():
            if face in w.hidden:
                continue
            cells = line(w.rect(top), face)
            n = len(cells)
            dx, dz = DIRS[face]
            ax = "x" if face in ("north", "south") else "z"
            party = face in w.party
            deep = proud and not party
            wallc = [(x - dx, z - dz) for (x, z) in cells] if deep else cells
            mid = (n - 1) / 2.0
            ci = int(mid)
            odd = n % 2 == 1
            ys = [p.y(x, z) for (x, z) in cells]            # the roof's lowest block above each cell
            apex = max(ys) - 1 - P                          # free rows above the plate in the middle
            win = odd and apex >= 3 and not party and face not in w.plain
            tie = P + 3 if apex >= 4 else None
            # the gable window's shutters hang in the truss only where the rafters leave both its rows free:
            # under a low roof a rafter would cut the upper half of each shutter off
            shut_ok = win and 0 < ci < n - 1 and all(ys[k] >= P + 4 for k in (ci - 1, ci + 1))
            for i, (x, z) in enumerate(cells):
                yr = ys[i]
                wx, wz = wallc[i]
                other = any(o is not w and o.part and inside(o.r0, wx, wz) and (o.part.y(wx, wz) or -99) > P + 1
                            and o.P() >= P for o in self.wings)
                if other:
                    continue
                if self._solid(x, P + 1, z, but=w) or self._solid(wx, P + 1, wz, but=w):
                    continue
                for y in range(P + 1, yr):
                    if win and i == ci and y in (P + 1, P + 2):
                        c.set(wx, y, wz, s.glass)
                    elif framed:
                        mix_set(c, wx, y, wz, s.plaster2)
                    elif i in (0, n - 1):
                        c.set(wx, y, wz, s.quoin)
                    else:
                        mix_set(c, wx, y, wz, s.base)
                if w.crow and not framed and not party:
                    # the stepped gable: two cells to a step, a block above the roof, a cap stone on each step
                    j = min(i, n - 1 - i)
                    pair = [ys[k] for k in (2 * (j // 2), min(2 * (j // 2) + 1, ci)) if 0 <= k < n]
                    topy = max(pair) + 1 + (1 if odd and i == ci else 0)
                    for y in range(yr, topy + 1):
                        c.set(wx, y, wz, s.quoin if (i in (0, n - 1) or y == topy) else s.base.at(*c.at(wx, y, wz)))
                    if j % 2 == 0 or (odd and i == ci):
                        c.set(wx, topy + 1, wz, slab(s.quoin.replace("_bricks", "_brick")))
                if not deep:
                    if framed and not party:
                        # a flush gable: the truss lies in the wall
                        for y in range(P + 1, yr):
                            if (odd and i == ci and not (win and y <= P + 2)) or (tie and y == tie):
                                c.set(x, y, z, s.log("y" if y != tie else ax))
                    continue
                # the truss stands in front of the plaster: rafters under the roof's edge, tie, king post
                v = p.cells()[(x, z)]
                if yr - 1 > P and v[1] >= 2 and not v[4]:
                    c.set(x, yr - 1, z, stair(s.wood, OPP[v[2]], top=True))
                for y in range(P + 1, yr - 1):
                    if tie and y == tie:
                        c.set(x, y, z, s.log(ax))
                    elif odd and i == ci and (not win or y > P + 2):
                        c.set(x, y, z, s.log("y"))
                    elif shut_ok and odd and abs(i - ci) == 1 and y <= P + 2:
                        c.set(x, y, z, "%s_trapdoor[facing=%s,open=true,half=bottom]" % (s.shutter, face))
                if odd and i == ci and ys[i] - 1 > P and v[4]:
                    c.set(x, yr - 1, z, s.log("y") if (not win or yr - 1 > P + 2) else "air")

    # ------------------------------------------------------------------ features
    def _dormer_part(self, ft):
        w = self.wings[ft["wing"]]
        face = ft["face"]
        top = w.floors - 1
        cells = line(w.rect(top), face)
        n = len(cells)
        at = ft["at"] if ft["at"] is not None else (n - 1) // 2
        half = ft["width"] // 2
        ft["at"] = at
        a, b = cells[at - half], cells[at + half]
        dx, dz = DIRS[face]
        # back to the ridge, measured across the wing (the face's own axis): the longer side ran the dormer's roof
        # through the ridge and opened the back slope with no wall under it (Robb 2026-12-19, the inn by the north
        # wall: "hier fehlt einfach die haelfte")
        across = w.r0[3] - w.r0[1] if face in ("north", "south") else w.r0[2] - w.r0[0]
        depth = across // 2 + 1
        xs = sorted((a[0], b[0], a[0] - dx * depth, b[0] - dx * depth))
        zs = sorted((a[1], b[1], a[1] - dz * depth, b[1] - dz * depth))
        rect = (xs[0], zs[0], xs[-1], zs[-1])
        over = dict(north=1, south=1, west=1, east=1)
        over[OPP[face]] = 0
        ft["part"] = Part(rect, "z" if face in ("north", "south") else "x", w.P() + ft["height"], ft["prof"], over,
                          "gable", wing=w, m=w.s.roof)
        ft["part"].light = ft["width"] < 7
        self.parts.append(ft["part"])

    def _dormer_walls(self, ft):
        """A dormer's front stands on the facade's line: a small framed wall with its own posts, windows and gable;
        its cheeks close the gap down to the main roof."""
        c = self.c
        w = self.wings[ft["wing"]]
        s, face, p, main = w.s, ft["face"], ft["part"], w.part
        top = w.floors - 1
        cells = line(w.rect(top), face)
        at, half, P = ft["at"], ft["width"] // 2, w.P()
        Pd = P + ft["height"]
        dx, dz = DIRS[face]
        ax = "x" if face in ("north", "south") else "z"
        width = 2 * half + 1
        posts, bays = bay_posts(width)
        glass = set()
        for (b0, bw) in bays:
            ww = {1: 1, 2: 2, 3: 1, 4: 2, 5: 3}.get(bw, 2)
            for k in range(ww):
                glass.add(b0 + (bw - ww) // 2 + k)
        y_w = P + 1 if ft["height"] <= 3 else P + 2
        for n_i, i in enumerate(range(at - half, at + half + 1)):
            x, z = cells[i]
            edge = abs(i - at) == half
            for y in range(P + 1, Pd):
                if n_i in posts:
                    c.set(x, y, z, s.log("y"))
                elif n_i in glass and y_w <= y < min(y_w + 3, Pd):
                    c.set(x, y, z, s.glass)
                else:
                    mix_set(c, x, y, z, s.plaster2)
            c.set(x, Pd, z, s.log("y" if edge else ax))
            yr = p.y(x, z)
            mid = n_i == half
            for y in range(Pd + 1, yr):
                if mid and width >= 7 and y <= Pd + 2 and yr - Pd >= 4:
                    c.set(x, y, z, s.glass)
                elif mid and width >= 5:
                    c.set(x, y, z, s.log("y"))
                elif width >= 7 and y == Pd + 3 and yr - Pd >= 5:
                    c.set(x, y, z, s.log(ax))
                else:
                    mix_set(c, x, y, z, s.plaster2)
            # the cheeks: from the main roof up to the dormer's plate
            if edge:
                bx, bz = x - dx, z - dz
                while inside(p.rect, bx, bz):
                    ym = main.y(bx, bz)
                    if ym is None or ym > Pd:
                        break
                    for y in range(ym, Pd + 1):
                        if y < Pd:
                            mix_set(c, bx, y, bz, s.plaster2)
                        else:
                            c.set(bx, y, bz, s.log("z" if ax == "x" else "x"))
                    bx, bz = bx - dx, bz - dz

    def _oriel(self, ft):
        """A bay window on brackets: three panes between two posts, one block before the frame, under a roof of
        its own; the room behind opens into it, the frame closes its sides."""
        c = self.c
        w = self.wings[ft["wing"]]
        s, face, f = w.s, ft["face"], ft["storey"]
        cells, wall, posts, bays, proud = self._facade(w, f, face)
        n = len(cells)
        at = ft["at"] if ft["at"] is not None else (n - 1) // 2
        if at - 2 < 1 or at + 2 > n - 2:
            return
        dx, dz = DIRS[face]
        fy, fh = self.fy(f), self.fh(f)
        ax = "x" if face in ("north", "south") else "z"
        for k in range(-2, 3):
            x, z = cells[at + k]
            ox, oz = x + dx, z + dz
            end = abs(k) == 2
            c.set(ox, fy, oz, s.log(ax))
            c.set(ox, fy - 1, oz, stair(s.wood, OPP[face], top=True))
            for y in range(fy + 1, fy + fh - 1):
                if end:
                    c.set(ox, y, oz, s.log("y"))
                    if proud:
                        c.set(x, y, z, s.log("y"))
                    continue
                c.set(ox, y, oz, s.glass)
                if proud:
                    c.set(x, y, z, "air")
                wx, wz = wall[at + k]
                c.set(wx, y, wz, "air")
            wx, wy, wz = c.at(ox, fy + fh - 1, oz)
            c.set(ox, fy + fh - 1, oz, stair(s.roof.at(wx, wy, wz), OPP[face]))
        x, z = cells[at]
        c.set(x + dx, fy - 2, z + dz, stair(s.wood, OPP[face], top=True))

    def _chimney(self, ft):
        c = self.c
        cols = [(ft["x"], ft["z"])]
        if ft["wide"] == 2:
            cols.append((ft["x"] + 1, ft["z"]) if ft["axis"] == "x" else (ft["x"], ft["z"] + 1))
        ys = [self.roof_top.get(xz) for xz in cols]
        if any(y is None for y in ys):
            return
        top = max(ys) + ft["rise"]
        for (x, z), y0 in zip(cols, ys):
            for y in range(y0 - 1, top + 1):
                mix_set(c, x, y, z, CHIMNEY)
            c.set(x, top + 1, z, "cobblestone_wall")
        if ft["wide"] == 2:
            c.set(cols[1][0], top + 1, cols[1][1], slab("stone_brick"))

    def _lights(self):
        """A room's glow behind the windows at night: one light per wing and storey (no block shows)."""
        c = self.c
        for w in self.wings:
            for f in range(w.floors):
                x1, z1, x2, z2 = w.body(f)
                c.set((x1 + x2) // 2, self.fy(f) + 2, (z1 + z2) // 2, "light[level=11]")

    # ------------------------------------------------------------------ the whole
    def build(self):
        self._plan()
        self._openings()
        self._walls()
        self._frames()
        self._roofs()
        for ft in self.feats:
            if ft["kind"] == "oriel":
                self._oriel(ft)
            elif ft["kind"] == "chimney":
                self._chimney(ft)
        if self.lit:
            self._lights()
        self._neighbours()
        self._record()
        return self

    # ------------------------------------------------------------------ the record
    def _wrect(self, rect):
        """A local rectangle (x1, z1, x2, z2) in world cells."""
        a, b = self.c.at(rect[0], 0, rect[1]), self.c.at(rect[2], 0, rect[3])
        return (min(a[0], b[0]), min(a[2], b[2]), max(a[0], b[0]), max(a[2], b[2]))

    def _record(self):
        """The building as the passes after it need it (interiors.py furnishes by it, check.py tests by it, the
        life of the town walks by it): one entry in w.buildings, all in world cells (see 'the record' above
        record())."""
        c = self.c
        oy = c.at(0, 0, 0)[1]
        reg = getattr(c.w, "buildings", None)
        if reg is None:
            reg = c.w.buildings = []
        storeys = []
        for f in range(self.nf):
            rooms = rects(sorted(self._wcell(x, z) for (x, z) in self.U[f] if not self._edge(f, x, z)))
            storeys.append(dict(f=f, floor=oy + self.fy(f), ceiling=oy + self.fy(f) + self.fh(f), rooms=rooms))
        wings = []
        for w in self.wings:
            wings.append(dict(rect=self._wrect(w.r0), floors=w.floors, stone=w.stone,
                              storeys=[dict(f=f, floor=oy + self.fy(f), ceiling=oy + self.fy(f) + self.fh(f),
                                            outer=self._wrect(w.rect(f)), body=self._wrect(w.body(f)))
                                       for f in range(w.floors)]))
        doors = []
        for d in self.doors:
            w = self.wings[d["wing"]]
            cells, wall, posts, bays, proud = self._facade(w, 0, d["face"])
            dx, dz = DIRS[d["face"]]
            out = c.at(wall[d["at"]][0] + dx * (2 if proud else 1), 1, wall[d["at"]][1] + dz * (2 if proud else 1))
            doors.append(dict(cells=[list(c.at(wall[d["at"] + k][0], 1, wall[d["at"] + k][1]))
                                     for k in range(d["wide"])],
                              face=turn_dir(d["face"], c.rot), outside=list(out), wide=d["wide"]))
        windows = []
        for rec in self.placed:
            e = dict(cells=[list(c.at(*g)) for g in rec["glass"]], face=turn_dir(rec["face"], c.rot), f=rec["f"],
                     closed=bool(rec.get("closed")))
            rec["entry"] = e                                # a house built later may wall it up (_close)
            windows.append(e)
        cols = set()
        for f in range(self.nf):
            cols.update(self.U[f])
        top = max(list(self.roof_top.values()) + [self.fy(self.nf)])
        xs = [self._wcell(x, z) for (x, z) in cols] or [self._wcell(0, 0)]
        lights = []
        if self.lit:
            for w in self.wings:
                for f in range(w.floors):
                    x1, z1, x2, z2 = w.body(f)
                    lights.append(list(c.at((x1 + x2) // 2, self.fy(f) + 2, (z1 + z2) // 2)))
        mx = sum(p[0] for p in xs) / float(len(xs))
        mz = sum(p[1] for p in xs) / float(len(xs))
        reg.append(dict(
            id=len(reg), role=self.role, made_by=made_by(), district=district(mx, mz), lit=self.lit,
            box=[min(p[0] for p in xs), oy, min(p[1] for p in xs), max(p[0] for p in xs), oy + top,
                 max(p[1] for p in xs)],
            ground=self.ground, storey=self.storey, storeys=storeys, wings=wings, doors=doors, windows=windows,
            lights=lights, stairs=[], reach=[0] if doors else [], building=self))

    def _wcell(self, x, z):
        wx, _, wz = self.c.at(x, 0, z)
        return (wx, wz)

    # ------------------------------------------------------------------ neighbours
    def _close(self, rec):
        """Wall a window up again: the glass and its cut stone become the wall, its shutters and sill go."""
        c = self.c
        w, f = rec["wing"], rec["f"]
        rec["closed"] = True
        if "entry" in rec:
            rec["entry"]["closed"] = True
        s = w.s
        for (x, y, z) in rec["glass"] + rec["dress"]:
            self.open.pop((x, y, z), None)
            self.dress.pop((x, y, z), None)
            if w.framed(f):
                mix_set(c, x, y, z, s.plaster)
            else:
                mix_set(c, x, y, z, s.base2 if (f == 0 and y == 1) else s.base)
        gs = set(rec["groups"])
        for (x, y, z, st, g, need) in self.front_set:
            if g in gs and c.name(x, y, z) == st.split("[")[0]:
                c.set(x, y, z, "air")

    def _neighbours(self):
        """A window of a house built before this one that now looks into it (this house stands one block beyond
        its frame, or right before its glass) is walled up; then this house's windows join the world's list
        (World.kit_windows), so a house built after it does the same for them."""
        c = self.c
        reg = getattr(c.w, "kit_windows", None)
        if reg is None:
            reg = c.w.kit_windows = []
        cols = set()
        for f in range(self.nf):
            cols.update(self.U[f])
        for p in self.parts:
            cols.update(p.cells())
        if cols:
            pts = [c.at(x, 0, z) for (x, z) in cols]
            bx1, bx2 = min(q[0] for q in pts) - 1, max(q[0] for q in pts) + 1
            bz1, bz2 = min(q[2] for q in pts) - 1, max(q[2] for q in pts) + 1
            keep = []
            for e in reg:
                (x1, z1, x2, z2) = e["box"]
                if e["b"] is not self and x1 <= bx2 and bx1 <= x2 and z1 <= bz2 and bz1 <= z2 and any(
                        in_the_way(c.w.name(x + k * e["d"][0], y, z + k * e["d"][1]))
                        for (x, y, z) in e["cells"] for k in (1, 2)):
                    e["b"]._close(e["rec"])
                    continue
                keep.append(e)
            reg[:] = keep
        for rec in self.placed:
            x, y, z = rec["glass"][0]
            dx, dz = DIRS[rec["face"]]
            a, b = c.at(x, y, z), c.at(x + dx, y, z + dz)
            d = (b[0] - a[0], b[2] - a[2])
            cells = [c.at(*g) for g in rec["glass"]]
            xs = [q[0] + k * d[0] for q in cells for k in (1, 2)]
            zs = [q[2] + k * d[1] for q in cells for k in (1, 2)]
            reg.append({"b": self, "rec": rec, "cells": cells, "d": d, "box": (min(xs), min(zs), max(xs), max(zs))})


FINIAL = {"deepslate_tile": "deepslate_tile_wall", "brick": "brick_wall", "dark_prismarine": "prismarine_wall",
          "mud_brick": "mud_brick_wall"}


def cap_cell(c, x, y, z, mat, rise, d, ridge):
    """One column of a cap: the ring's stair on the blocks it rises by (rise in half blocks), the top ring full.
    Returns the y of its top block."""
    n = rise // 2
    for j in range(n if ridge else n - 1):
        c.set(x, y + j, z, full(mat))
    if not ridge:
        c.set(x, y + n - 1, z, stair(mat, d))
    return y + n - 1


def finial(c, p, top, spike=2):
    """A cap's finial: a post of the cap's stone with an iron spike on it, on the top cell (on both ends of a short
    ridge). top: (x, z) -> the y of the highest roof block there (raised by the finial)."""
    tops = sorted((x, z) for (x, z), v in p.cells().items() if v[4] and top.get((x, z)) == p.top(x, z))
    if not tops:
        return
    post = FINIAL.get(p.m.main, "stone_brick_wall")
    tall = 3 if p.prof == "needle" else 1                  # a needle runs out in a slender post
    for (x, z) in ([tops[0]] if len(tops) == 1 else [tops[0], tops[-1]]):
        y = top[(x, z)]
        for j in range(tall):
            c.set(x, y + 1 + j, z, post)
        for j in range(spike):
            c.set(x, y + 1 + tall + j, z, "iron_bars")
        top[(x, z)] = y + tall + spike


def cap(c, x1, z1, x2, z2, P, roofing, prof="steep", over=1, corbel=None, spike=2):
    """A tower's cap for a tower that is not a Building (border.py): the cap a hip wing gets, over the rectangle
    x1..x2, z1..z2 whose wall plate lies at y = P; its eave ring `over` cells out, on corbels of `corbel` (a
    stair's material, None: none); a finial with an iron spike of `spike` bars (None: no finial). Returns the y
    of the cap's top block (under the finial)."""
    p = Part((x1, z1, x2, z2), "x", P, prof, {f: over for f in FACES}, "hip", 2, None, None, roofing)
    top = {}
    for (x, z), (H2, rise, d, kind, ridge, k) in p.cells().items():
        y = H2 // 2
        wx, wy, wz = c.at(x, y, z)
        top[(x, z)] = cap_cell(c, x, y, z, roofing.at(wx, wy, wz, k), rise, d, ridge)
        if k < 0 and corbel and c.name(x, y - 1, z) == "air":
            c.set(x, y - 1, z, stair(corbel, d, top=True))
    hi = max(top.values())
    if spike is not None:
        finial(c, p, top, spike)
    return hi

POTS = ["potted_red_tulip", "potted_cornflower", "potted_oxeye_daisy", "potted_allium", "potted_azure_bluet",
        "potted_pink_tulip", "potted_fern", "potted_dandelion", "potted_poppy", "potted_orange_tulip",
        "potted_white_tulip", "potted_blue_orchid"]

# ----------------------------------------------------------------------------------------------- materials
STONE = Mix([("stone_bricks", 5), ("andesite", 2.0), ("cobblestone", 1.4), ("cracked_stone_bricks", 0.7),
             ("mossy_stone_bricks", 0.4)], scale=2.6, seed=101)
ROUGH = Mix([("cobblestone", 5), ("andesite", 2.2), ("mossy_cobblestone", 1.4), ("stone_bricks", 1.2)], scale=2.4,
            seed=103)
FIELDSTONE = Mix([("cobblestone", 4), ("andesite", 3), ("stone_bricks", 1.5), ("mossy_cobblestone", 0.8)],
                 scale=2.2, seed=105)
BRICK = Mix([("bricks", 6), ("granite", 1.0), ("mud_bricks", 0.7)], scale=2.2, seed=107)
TUFFSTONE = Mix([("tuff_bricks", 5), ("polished_tuff", 1.5), ("tuff", 1.2), ("stone_bricks", 1.0)], scale=2.6,
                seed=109)
WHITE = Mix([("calcite", 1)], seed=111)
CREAM = Mix([("white_terracotta", 1)], seed=113)
SAND = Mix([("smooth_sandstone", 1)], seed=115)
STEM = Mix([("mushroom_stem", 1)], seed=119)
DAUB = Mix([("packed_mud", 1)], seed=120)
BOARDS = Mix([("spruce_planks", 5), ("dark_oak_planks", 1.3)], scale=1.8, seed=121)
CHIMNEY = Mix([("bricks", 4), ("granite", 1.0), ("cobblestone", 1.5), ("andesite", 1.0)], scale=2.0, seed=123)

# every roof is framed in its timber: barge boards on the gables, the lowest course along the eaves
SLATE = Roofing("deepslate_tile", [("deepslate_brick", 0.14), ("cobbled_deepslate", 0.06)], trim="dark_oak", seed=201,
                eave=True)
REDTILE = Roofing("brick", [("granite", 0.07), ("mud_brick", 0.06)], trim="dark_oak", seed=203, eave=True)
# boards are one wood: a darker board here and there reads as a hole from any distance (tried twice)
# (shingles are laid in tiers: a course of dark boards every third, and the ridge in them)
SHINGLE = Roofing("spruce", [], trim="dark_oak", ridge="dark_oak", seed=205, runs=False, eave=True, bands=(2, 5))
REDWOOD = Roofing("mangrove", [("crimson", 0.07)], trim="dark_oak", seed=207, eave=True)
TEAL = Roofing("dark_prismarine", [("warped", 0.07)], trim="dark_oak", seed=209, eave=True)

STYLES = {
    # the burgher's house: dressed stone below, black frame and white plaster above, slate
    "burgher": Style("burgher", STONE, "stone_bricks", "stripped_dark_oak", WHITE, SLATE, base2=ROUGH),
    # the merchant's: brick below, spruce frame, cream plaster, red tile
    "merchant": Style("merchant", BRICK, "stone_bricks", "spruce", CREAM, REDTILE, base2=ROUGH, wood="dark_oak",
                      shutter="spruce", door="spruce"),
    # the craftsman's: fieldstone, spruce frame, white plaster, shingles
    "craft": Style("craft", FIELDSTONE, "stone_bricks", "spruce", WHITE, SHINGLE, base2=ROUGH, wood="dark_oak",
                   shutter="spruce", door="spruce"),
    # red roofs of the high street
    "redwood": Style("redwood", STONE, "polished_andesite", "stripped_dark_oak", CREAM, REDTILE, base2=ROUGH),
    # the guild houses: tuff ashlar, dark frame, teal roofs
    "guild": Style("guild", TUFFSTONE, "polished_tuff", "stripped_dark_oak", WHITE, TEAL, base2=ROUGH),
    # the harbour's board houses
    "boards": Style("boards", FIELDSTONE, "cobblestone", "stripped_spruce", BOARDS, SHINGLE, base2=ROUGH),
}
