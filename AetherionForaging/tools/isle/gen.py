"""Trees the packs do not have, grown from a seed: jungle, acacia, cherry, mangrove, dark oak, oak and birch, each in
a plain size and as a Titan (40..96 logs, the two-stage fell: Foraging `tuning.titan-logs`).

exsilit's pack (old block ids) has no cherry and no mangrove, one acacia, few jungle and dark oaks small enough for
the fell; these fill the gaps. Every tree comes out as the main island's `flora.Shape`, so `flora.stamp` places it
(quarter turns, the guard against a building's timber, roots down a slope, the tree's wood recorded for the check).

Every tree here passes the fell as the plugin does it (`ForagingListener`), checked cell by cell in `fit`:
  - at most 96 logs (`MAX_LOGS`); the axe's search from the stump and from every log a player standing at the foot
    can hit reaches all of them (over faces, the eight cells round a log on its own level and the nine above it,
    within 8 across and 28 up of the log that was hit: `collectLogs`, `MAX_HORIZONTAL`, `MAX_VERTICAL`);
  - every leaf belongs to the crown the fell takes along (joined by faces to the leaves round the logs, within 5
    across and 7 up of a log: `collectConnectedCanopy`, `nearAnyLog`), so nothing hangs in the air after the fall,
    and the crown stays under the canopy's cap of 384 leaves (`CANOPY_CAP` keeps room for a neighbour's leaves).
Limbs are solid (each cell shares a face with the one before), in bark on all sides; leaves are persistent; nothing
that grows (no vines, no cocoa, no propagules).
"""
import math

import numpy as np

import noise
from flora import Shape

MAX_LOGS = 96            # ForagingListener.MAX_LOGS
SPAN = 8                 # MAX_HORIZONTAL: logs the search takes, across from the log that was hit
RISE = 28                # MAX_VERTICAL
LEAF_ACROSS, LEAF_UP = 5, 7      # nearAnyLog: MAX_LEAF_RADIUS + 2, + 4
CANOPY_CAP = 360         # the canopy search stops at 384 leaves; a neighbour's touching crown takes some of that
REACH_Y = 6              # logs a player standing at the foot can hit (eye 1.6 + reach 4.5)
TITAN = 40               # Foraging tuning.titan-logs
TITAN_MAX = 88           # roots down a slope add a few logs when a Titan is stamped: keep room under 96
CANOPY = ("_leaves", "mangrove_roots", "muddy_mangrove_roots")

FACES = ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))
SEARCH = FACES + tuple((dx, dy, dz) for dy in (0, 1) for dx in (-1, 0, 1) for dz in (-1, 0, 1)
                       if (dx, dz) != (0, 0))


def is_wood(state):
    return state is not None and state.split("[")[0].endswith(("_log", "_wood"))


def is_canopy(state):
    return state is not None and state.split("[")[0].endswith(CANOPY)


class Tree:
    """Cells of one tree round its foot (0, 0, 0 = the trunk's lowest log; a mangrove's roots go below it)."""

    def __init__(self, wood, leaf, seed, scale=1.0):
        self.wood, self.leaf = wood, leaf
        self.rng = noise.Rng(seed)
        self.seed = seed
        self.scale = scale            # crowns shrink by this when a draw came out over the canopy's cap
        self.cells = {}

    # ------------------------------------------------------------------ wood
    def log(self, x, y, z):
        self.cells[(x, y, z)] = "%s_log[axis=y]" % self.wood

    def bark(self, x, y, z):
        if not is_wood(self.cells.get((x, y, z))):
            self.cells[(x, y, z)] = self.wood + "_wood"

    def column(self, x, z, y0, y1, thick=1):
        """An upright run of logs (thick 2: four logs side by side, from x, z to x+1, z+1)."""
        for y in range(y0, y1 + 1):
            for a in range(thick):
                for b in range(thick):
                    self.log(x + a, y, z + b)

    def branch(self, p0, p1, thick=1, solid=True):
        """Bark from p0 to p1 (points may be fractional), each cell sharing a face with the one before. Returns
        the cells in order. solid False: a rising limb may step across a corner, the way an acacia's does, but only
        above what a player at the foot can hit (the fell's search follows a step up or level across a corner, never
        one down: a hit low on a thin limb would take only the limb)."""
        x0, y0, z0 = p0
        x1, y1, z1 = p1
        n = int(max(abs(x1 - x0), abs(y1 - y0), abs(z1 - z0)) * 3) + 1
        out = []
        for i in range(n + 1):
            t = i / float(n)
            c = (int(math.floor(x0 + (x1 - x0) * t + 0.5)), int(math.floor(y0 + (y1 - y0) * t + 0.5)),
                 int(math.floor(z0 + (z1 - z0) * t + 0.5)))
            if out and c == out[-1]:
                continue
            if out and not solid and c[1] >= out[-1][1] and out[-1][1] > REACH_Y:
                out.append(c)
                continue
            if out:
                cx, cy, cz = out[-1]
                order = [1, 0, 2] if (i // 2) % 2 else [0, 2, 1]          # alternate the steps: a twist, not a stair
                while (cx, cy, cz) != c:
                    for ax in order:
                        if ax == 0 and cx != c[0]:
                            cx += 1 if c[0] > cx else -1
                            break
                        if ax == 1 and cy != c[1]:
                            cy += 1 if c[1] > cy else -1
                            break
                        if ax == 2 and cz != c[2]:
                            cz += 1 if c[2] > cz else -1
                            break
                    out.append((cx, cy, cz))
            else:
                out.append(c)
        for (x, y, z) in out:
            self.bark(x, y, z)
            if thick > 1:
                self.bark(x + 1, y, z)
                self.bark(x, y, z + 1)
        return out

    # ------------------------------------------------------------------ leaves
    def leaves(self, x, y, z, name=None):
        if (x, y, z) not in self.cells:
            self.cells[(x, y, z)] = "%s[persistent=true]" % (name or self.leaf)

    def blob(self, c, r, squash=0.65, rough=0.32, droop=0.0, lumps=3, name=None, hang=2):
        """A lump of leaves round c: a few overlapping, noisy ellipsoids (r across, r * squash up), so a crown
        has bulges and dents. droop: the share of its underside that hangs a leaf (or two) lower."""
        r *= self.scale
        rng = self.rng
        cx, cy, cz = c
        parts = [(cx, cy, cz, r)]
        for _ in range(lumps):
            a = rng.next() * 2 * math.pi
            d = r * (0.3 + 0.3 * rng.next())
            parts.append((cx + math.cos(a) * d, cy + r * squash * (rng.next() * 0.5 - 0.2),
                          cz + math.sin(a) * d, r * (0.55 + 0.25 * rng.next())))
        R = int(math.ceil(r * 1.6)) + 1
        Y = int(math.ceil(r * squash * 1.6)) + 1
        seed = rng.int(0, 99999)
        ix, iy, iz = int(math.floor(cx)), int(math.floor(cy)), int(math.floor(cz))
        inside = set()
        for dy in range(-Y, Y + 1):
            for dx in range(-R, R + 1):
                for dz in range(-R, R + 1):
                    x, y, z = ix + dx, iy + dy, iz + dz
                    jit = rough * (noise.hash01(x, y, z, seed) - 0.5)
                    for (px, py, pz, pr) in parts:
                        q = ((x + 0.5 - px) / pr) ** 2 + ((y + 0.5 - py) / (pr * squash)) ** 2 + \
                            ((z + 0.5 - pz) / pr) ** 2
                        if q + jit <= 1.0:
                            inside.add((x, y, z))
                            break
        for p in inside:
            self.leaves(*p, name=name)
        if droop > 0:
            for (x, y, z) in inside:
                if (x, y - 1, z) in inside:
                    continue
                h = noise.hash01(x, y, z, seed + 7)
                if h < droop:
                    for k in range(1, hang + 1):
                        if k > 1 and h > droop * 0.4:
                            break
                        self.leaves(x, y - k, z, name=name)
        return inside

    def table(self, c, r, rough=0.45, name=None):
        """One flat layer of leaves (an acacia's table), its corners worn round."""
        r *= self.scale
        cx, cy, cz = c
        R = int(math.ceil(r)) + 1
        seed = self.rng.int(0, 99999)
        for dx in range(-R, R + 1):
            for dz in range(-R, R + 1):
                q = math.hypot(dx, dz) / r + rough * (noise.hash01(cx + dx, cy, cz + dz, seed) - 0.5)
                if q <= 1.0:
                    self.leaves(cx + dx, cy, cz + dz, name=name)

    # ------------------------------------------------------------------ the fell's view
    def wood_cells(self):
        return [p for p, s in self.cells.items() if is_wood(s)]

    def settle(self):
        """Take off every leaf the fell would leave hanging in the air: what the canopy search does not reach
        (not joined by faces to the leaves round the logs, or more than 5 across / 7 up from every log)."""
        logs = np.array(self.wood_cells())
        can = {p for p, s in self.cells.items() if is_canopy(s)}

        def near(p):
            d = np.abs(logs - np.array(p))
            return bool(((np.maximum(d[:, 0], d[:, 2]) <= LEAF_ACROSS) & (d[:, 1] <= LEAF_UP)).any())

        seen = set()
        queue = []
        for (x, y, z) in logs.tolist():
            for dx in (-1, 0, 1):
                for dy in (-1, 0, 1):
                    for dz in (-1, 0, 1):
                        p = (x + dx, y + dy, z + dz)
                        if p in can and p not in seen:
                            seen.add(p)
                            queue.append(p)
        while queue:
            x, y, z = queue.pop()
            for dx, dy, dz in FACES:
                p = (x + dx, y + dy, z + dz)
                if p in can and p not in seen and near(p):
                    seen.add(p)
                    queue.append(p)
        for p in can - seen:
            del self.cells[p]
        return len(seen)

    def fit(self, titan):
        """None when the fell takes this tree whole, else why not."""
        logs = self.wood_cells()
        n = len(logs)
        if titan and not (TITAN <= n <= TITAN_MAX):
            return "%d logs for a Titan" % n
        if not titan and not (6 <= n < TITAN - 4):
            return "%d logs" % n
        crown = sum(1 for s in self.cells.values() if is_canopy(s))
        if crown > CANOPY_CAP:
            return "%d leaves" % crown
        if crown < (60 if titan else 25):
            return "a bare crown (%d leaves)" % crown
        stump_y = min(p[1] for p in logs)
        starts = [p for p in logs if p[1] <= stump_y + REACH_Y]
        return search_all(set(logs), starts)

    def shape(self, name):
        xs = [p[0] for p in self.cells]
        ys = [p[1] for p in self.cells]
        zs = [p[2] for p in self.cells]
        x0, y0, z0 = min(xs), min(ys), min(zs)
        pal = ["minecraft:air"]
        index = {}
        ids = np.zeros((max(xs) - x0 + 1, max(ys) - y0 + 1, max(zs) - z0 + 1), np.uint16)
        for (x, y, z), s in self.cells.items():
            k = index.get(s)
            if k is None:
                k = index[s] = len(pal)
                pal.append("minecraft:" + s)
            ids[x - x0, y - y0, z - z0] = k
        sh = Shape(name, ids, pal)
        sh.logs = len(self.wood_cells())
        sh.titan = sh.logs >= TITAN
        sh.lift = min(p[1] for p in self.wood_cells()) - y0    # a mangrove stands this high on its roots
        sh.crown = sum(1 for s in self.cells.values() if is_canopy(s))
        return sh


def search_all(logs, starts):
    """The axe's search (collectLogs) from each start must take every log of the tree: None, else why not."""
    for s in starts:
        found = set()
        seen = {s}
        queue = [s]
        while queue and len(found) < MAX_LOGS:
            p = queue.pop(0)
            if p not in logs:
                continue
            if max(abs(p[0] - s[0]), abs(p[2] - s[2])) > SPAN or abs(p[1] - s[1]) > RISE:
                continue
            found.add(p)
            for d in SEARCH:
                q = (p[0] + d[0], p[1] + d[1], p[2] + d[2])
                if q not in seen:
                    seen.add(q)
                    queue.append(q)
        if len(found) < len(logs):
            return "a hit at %s takes %d of %d logs" % (s, len(found), len(logs))
    return None


def fit_shape(sh):
    """The same test for a pack tree (a Shape): None when the fell takes it whole, else why not."""
    xs, ys, zs, pid = sh.rots[0]
    names = [n for n in sh.names]
    wood = sh.is_wood[pid]
    canopy = np.array([n.endswith(CANOPY) for n in names])[pid]
    logs = list(zip(xs[wood].tolist(), ys[wood].tolist(), zs[wood].tolist()))
    if not logs:
        return "no wood"
    if len(logs) > TITAN_MAX:
        return "%d logs" % len(logs)
    leaves = list(zip(xs[canopy].tolist(), ys[canopy].tolist(), zs[canopy].tolist()))
    if not leaves:
        return "no leaves"
    t = Tree("oak", "oak_leaves", 0)
    for p in logs:
        t.cells[p] = "oak_wood"
    for p in leaves:
        t.cells[p] = "oak_leaves"
    if t.settle() < len(leaves):
        return "%d leaves would stay hanging" % (len(leaves) - sum(1 for s in t.cells.values() if is_canopy(s)))
    if len(leaves) > CANOPY_CAP:
        return "%d leaves" % len(leaves)
    stump_y = min(p[1] for p in logs)
    return search_all(set(logs), [p for p in logs if p[1] <= stump_y + REACH_Y])


def settled(sh, most=0.12):
    """A pack tree made fit for the fell: the leaves its fall would leave hanging taken off (at most `most` of its
    crown, or it looks plucked: None), then the same test as a generated tree. Returns a new Shape or None."""
    xs, ys, zs, pid = sh.rots[0]
    t = Tree("oak", "oak_leaves", 0)
    for x, y, z, k in zip(xs.tolist(), ys.tolist(), zs.tolist(), pid.tolist()):
        t.cells[(x, y, z)] = sh.palette[k].replace("minecraft:", "")
    before = sum(1 for v in t.cells.values() if is_canopy(v))
    if not before or not t.wood_cells():
        return None
    after = t.settle()
    if after < before * (1 - most):
        return None
    logs = len(t.wood_cells())
    if t.fit(logs >= TITAN) is not None:
        return None
    out = t.shape(sh.name)
    out.lift = 0
    return out


def _ring(rng, n, jitter=0.5):
    a0 = rng.next() * 2 * math.pi
    out = []
    for i in range(n):
        a = a0 + 2 * math.pi * i / n + (rng.next() - 0.5) * jitter
        out.append((math.cos(a), math.sin(a)))
    return out


def _flare(t, thick, n, tall=1):
    """Roots of bark at the foot: one or two cells out from the trunk's sides, a little up the trunk."""
    r = t.rng
    sides = [((thick, 0), (1, 0)), ((-1, 0), (-1, 0)), ((0, thick), (0, 1)), ((0, -1), (0, -1))]
    for (ox, oz), (ux, uz) in sides:
        if r.next() > n:
            continue
        along = r.int(0, thick - 1)
        x = ox if ux else along
        z = oz if uz else along
        t.bark(x, 0, z)
        if tall and r.next() < 0.6:
            t.bark(x, 1, z)
        if thick > 1 and r.next() < 0.55:
            t.bark(x + ux, 0, z + uz)


# ------------------------------------------------------------------------------------------------- jungle
def jungle(seed, titan=False, scale=1.0):
    """A jungle tree: a tall bole with roots flaring at its foot, limbs in its upper third that carry round lumps
    of leaves, the biggest lump on top; a Titan stands on four logs that taper to one two thirds of the way up."""
    t = Tree("jungle", "jungle_leaves", seed, scale)
    r = t.rng
    thick = 2 if titan else 1
    h = r.int(14, 17) if titan else r.int(10, 13)
    k = int(h * 0.66) if titan else -1
    if titan:
        t.column(0, 0, 0, k, 2)
        t.column(0, 0, k + 1, h, 1)
    else:
        t.column(0, 0, 0, h, 1)
    _flare(t, thick, 0.85 if titan else 0.4)
    n = r.int(3, 4) if titan else r.int(2, 3)
    for i, (ux, uz) in enumerate(_ring(r, n, 0.8)):
        y0 = int(h * (0.55 + 0.35 * (i / max(1, n - 1)))) - r.int(0, 1)
        c = 0.5 if y0 <= k else 0.0                       # the middle of the bole at that height
        L = (3.2 + 1.3 * r.next()) if titan else (2.2 + 1.2 * r.next())
        tip = (c + ux * (L + 0.5), y0 + 1 + L * 0.55, c + uz * (L + 0.5))
        t.branch((c + ux * 0.4, y0, c + uz * 0.4), tip)
        rr = (2.6 + 0.5 * r.next()) if titan else (2.2 + 0.5 * r.next())
        t.blob((tip[0], tip[1] + 1.3, tip[2]), rr, squash=0.74, lumps=2)
    t.blob((0.0, h + 1.8, 0.0), (3.6 + 0.5 * r.next()) if titan else (2.8 + 0.5 * r.next()), squash=0.74, lumps=3)
    return t


# ------------------------------------------------------------------------------------------------- acacia
def acacia(seed, titan=False, scale=1.0):
    """An acacia, the umbrella thorn of a dry plain: a bole to above head height (with a lean), then thin limbs
    spreading up and out, each holding up a flat table of leaves with a smaller table on it; a Titan stands on four
    logs and its limbs fork again."""
    t = Tree("acacia", "acacia_leaves", seed, scale)
    r = t.rng
    thick = 2 if titan else 1
    base = r.int(4, 5) if titan else r.int(3, 5)              # the fork above head height: the limbs can be thin
    lean = r.pick([(1, 0), (-1, 0), (0, 1), (0, -1), (0, 0), (0, 0)])
    k = base // 2
    t.column(0, 0, 0, k, thick)
    if lean != (0, 0):
        t.branch((0, k, 0), (lean[0], k + 1, lean[1]), thick=thick)
    t.column(lean[0], lean[1], k + 1, base, thick)
    if titan:
        _flare(t, thick, 0.6, tall=0)
    c = 0.5 * (thick - 1)
    bx, bz = lean
    n = r.int(3, 4) if titan else r.pick([2, 2, 3, 3, 4])
    tips = []
    for (ux, uz) in _ring(r, n, 0.6):
        L = (3.6 + 1.0 * r.next()) if titan else (2.4 + 1.5 * r.next())
        rise = L * (0.8 + 0.3 * r.next())
        p0 = (bx + c + ux * 0.5 * thick, base, bz + c + uz * 0.5 * thick)
        tip = (bx + c + ux * L, base + rise, bz + c + uz * L)
        t.branch(p0, tip, solid=False)
        top = (tip[0], tip[1] + 1, tip[2])
        t.branch(tip, top)
        tips.append(top)
        if titan and r.next() < 0.7:                               # a fork two thirds of the way out
            m = (bx + c + ux * L * 0.6, base + rise * 0.6, bz + c + uz * L * 0.6)
            a = math.atan2(uz, ux) + (0.9 if r.next() < 0.5 else -0.9)
            f = (m[0] + math.cos(a) * 2.2, m[1] + 2.6, m[2] + math.sin(a) * 2.2)
            t.branch(m, f, solid=False)
            tips.append(f)
    for (x, y, z) in tips:
        cx, cy, cz = int(round(x)), int(round(y)), int(round(z))
        R = (3.3 + 0.7 * r.next()) if titan else (2.9 + 0.9 * r.next())
        if len(tips) > 3:
            R *= 0.9
        t.table((cx, cy + 1, cz), R)
        t.table((cx, cy + 2, cz), R - 1.1 - 0.3 * r.next())
    return t


# ------------------------------------------------------------------------------------------------- cherry
def cherry(seed, titan=False, scale=1.0):
    """A cherry: a leaning bole that opens into arching limbs, wide soft crowns whose undersides hang (the blossom
    falls in curtains); a Titan stands on four logs with longer limbs."""
    t = Tree("cherry", "cherry_leaves", seed, scale)
    r = t.rng
    thick = 2 if titan else 1
    h = r.int(3, 5) if titan else r.int(2, 4)
    lx, lz = r.int(-1, 1), r.int(-1, 1)
    k = h // 2
    t.column(0, 0, 0, k, thick)
    if lx or lz:                                                    # the lean: a step aside, in bark
        t.branch((0, k, 0), (lx, k + 1, lz), thick=thick)
    t.column(lx, lz, k + 1, h, thick)
    c = 0.5 * (thick - 1)
    n = r.int(3, 4) if titan else r.int(2, 3)
    for (ux, uz) in _ring(r, n, 0.8):
        L = (4.2 + 1.2 * r.next()) if titan else (2.6 + 1.4 * r.next())
        p0 = (lx + c + ux * 0.5 * thick, h, lz + c + uz * 0.5 * thick)
        mid = (lx + c + ux * L * 0.65, h + 1.2, lz + c + uz * L * 0.65)       # out first, nearly level
        tip = (lx + c + ux * L, h + 2.6 + 1.2 * r.next(), lz + c + uz * L)    # then up: the arch
        t.branch(p0, mid)
        t.branch(mid, tip)
        R = (3.1 + 0.6 * r.next()) if titan else (2.6 + 0.6 * r.next())
        t.blob((tip[0], tip[1] + 1.4, tip[2]), R, squash=0.62, lumps=4, droop=0.6, hang=3 if titan else 2)
    if r.next() < 0.6 or titan:
        t.blob((lx + c, h + 3.2, lz + c), 2.3 if titan else 1.9, squash=0.6, lumps=1, droop=0.3)
    return t


# ------------------------------------------------------------------------------------------------- mangrove
def mangrove(seed, titan=False, scale=1.0):
    """A mangrove: the bole stands on arching prop roots over the mud, short crooked limbs, a low crown that hangs
    a little; a Titan stands on four logs over a wider skirt of roots. The roots go with the crown in a fell."""
    t = Tree("mangrove", "mangrove_leaves", seed, scale)
    r = t.rng
    thick = 2 if titan else 1
    lift = r.int(4, 5) if titan else r.int(3, 4)
    h = r.int(8, 10) if titan else r.int(5, 8)
    t.column(0, 0, lift, lift + h, thick)
    c = 0.5 * (thick - 1)
    roots = set()
    nroot = r.int(6, 8) if titan else r.int(4, 6)
    for (ux, uz) in _ring(r, nroot, 0.6):
        L = (3.0 + 1.2 * r.next()) if titan else (2.0 + 1.0 * r.next())
        steps = 10
        prev = None
        for k in range(steps + 1):
            f = k / float(steps)
            d = 0.5 * thick + 0.3 + L * f
            x = int(math.floor(c + ux * d + 0.5))
            z = int(math.floor(c + uz * d + 0.5))
            y = int(round((lift - 1) * (1.0 - f ** 2.2)))               # an arch: out first, then down
            if prev is not None and prev[1] - y > 1:
                for yy in range(y + 1, prev[1]):
                    roots.add((prev[0], yy, prev[2]))
            if prev is not None and prev[0] != x and prev[2] != z:
                roots.add((x, prev[1], prev[2]))
            if prev is not None and prev[1] != y and (prev[0] != x or prev[2] != z):
                roots.add((x, prev[1], z))
            roots.add((x, y, z))
            prev = (x, y, z)
        t.cells[prev] = "muddy_mangrove_roots[axis=y]"
    for a in range(thick):
        for b in range(thick):
            for yy in range(0, lift):
                roots.add((a, yy, b))
    for p in roots:
        if p not in t.cells:
            t.cells[p] = "mangrove_roots[waterlogged=false]"
    n = r.int(3, 4) if titan else r.int(2, 3)
    tips = []
    for (ux, uz) in _ring(r, n, 0.9):
        y0 = lift + h - r.int(1, 3)
        L = (2.6 + 1.2 * r.next()) if titan else (1.8 + 1.0 * r.next())
        tip = (c + ux * (L + 0.5 * thick), y0 + 1 + 0.6 * L, c + uz * (L + 0.5 * thick))
        t.branch((c + ux * 0.5 * thick, y0, c + uz * 0.5 * thick), tip)
        tips.append(tip)
    for (x, y, z) in tips:
        t.blob((x, y + 1.0, z), (2.5 + 0.6 * r.next()) if titan else (2.1 + 0.5 * r.next()), squash=0.6, lumps=2,
               droop=0.22)
    t.blob((c, lift + h + 1.4, c), (3.1 + 0.5 * r.next()) if titan else (2.5 + 0.5 * r.next()), squash=0.6, lumps=2,
           droop=0.15)
    return t


# ------------------------------------------------------------------------------------------------- dark oak
def dark_oak(seed, titan=False, scale=1.0):
    """A dark oak: a crooked bole of four logs, thick short limbs out near the top, a low, broad, dense crown of
    flat lumps that shades everything under it; a Titan is taller, with roots of bark at its foot."""
    t = Tree("dark_oak", "dark_oak_leaves", seed, scale)
    r = t.rng
    h = r.int(6, 8) if titan else r.int(3, 4)
    kx, kz = r.pick([(1, 0), (-1, 0), (0, 1), (0, -1), (0, 0)])
    bend = r.int(2, h - 1)
    for y in range(0, h + 1):
        ox, oz = (kx, kz) if y >= bend else (0, 0)
        for a in range(2):
            for b in range(2):
                t.log(ox + a, y, oz + b)
    _flare(t, 2, 0.9 if titan else 0.45, tall=1 if titan else 0)
    cx, cz = 0.5 + kx, 0.5 + kz
    n = 4 if titan else r.int(2, 3)
    for (ux, uz) in _ring(r, n, 0.6):
        y0 = h - r.int(0, 2)
        L = (2.4 + 1.0 * r.next()) if titan else (1.2 + 0.9 * r.next())
        p0 = (cx + ux * 0.9, y0, cz + uz * 0.9)
        tip = (cx + ux * (L + 1.0), y0 + 1 + L * 0.5, cz + uz * (L + 1.0))
        t.branch(p0, tip, thick=2 if titan and r.next() < 0.5 else 1)
        t.blob((tip[0], tip[1] + 1.1, tip[2]), (2.7 + 0.5 * r.next()) if titan else (2.5 + 0.5 * r.next()),
               squash=0.6, rough=0.26, lumps=2)
    t.blob((cx, h + 2.2, cz), (4.2 + 0.5 * r.next()) if titan else (3.6 + 0.5 * r.next()), squash=0.62, rough=0.26,
           lumps=4)
    return t


# ------------------------------------------------------------------------------------------------- oak, birch
def oak(seed, titan=False, scale=1.0):
    """An oak of the Vale (the pack's oaks are mostly too big for the fell): a short bole, limbs out and up from
    its top half, round lumps of leaves on them; a Titan stands on four logs to half its height."""
    t = Tree("oak", "oak_leaves", seed, scale)
    r = t.rng
    h = r.int(7, 10) if titan else r.int(4, 7)
    k = int(h * 0.55) if titan else -1
    if titan:
        t.column(0, 0, 0, k, 2)
        t.column(0, 0, k + 1, h, 1)
        _flare(t, 2, 0.8, tall=1)
    else:
        t.column(0, 0, 0, h, 1)
        _flare(t, 1, 0.25, tall=0)
    n = r.int(4, 5) if titan else r.int(2, 4)
    for i, (ux, uz) in enumerate(_ring(r, n, 0.7)):
        y0 = int(h * (0.45 + 0.45 * (i / max(1, n - 1)))) + r.int(0, 1)
        c = 0.5 if y0 <= k else 0.0
        L = (3.0 + 1.4 * r.next()) if titan else (1.8 + 1.4 * r.next())
        tip = (c + ux * (L + 0.5), y0 + 1 + L * 0.6, c + uz * (L + 0.5))
        t.branch((c + ux * 0.4, y0, c + uz * 0.4), tip)
        t.blob((tip[0], tip[1] + 1.0, tip[2]), (2.7 + 0.5 * r.next()) if titan else (2.3 + 0.5 * r.next()),
               squash=0.72, lumps=2)
    t.blob((0.0, h + 1.4, 0.0), (3.3 + 0.5 * r.next()) if titan else (2.6 + 0.6 * r.next()), squash=0.75, lumps=3)
    return t


def birch(seed, titan=False, scale=1.0):
    """A birch: a slender white bole, a few short twigs of wood high up, a narrow crown taller than wide; a Titan
    is a great birch on four logs."""
    t = Tree("birch", "birch_leaves", seed, scale)
    r = t.rng
    h = r.int(11, 13) if titan else r.int(7, 11)
    t.column(0, 0, 0, h, 2 if titan else 1)
    c = 0.5 if titan else 0.0
    for (ux, uz) in _ring(r, r.int(2, 3) if not titan else 4, 0.9):
        y0 = h - r.int(2, 5)
        L = 1.6 + 1.2 * r.next() + (1.0 if titan else 0.0)
        tip = (c + ux * (L + 0.5 * (1 + titan)), y0 + 1 + L * 0.7, c + uz * (L + 0.5 * (1 + titan)))
        t.branch((c + ux * 0.4 * (1 + titan), y0, c + uz * 0.4 * (1 + titan)), tip)
        t.blob((tip[0], tip[1] + 0.6, tip[2]), 1.8 + 0.4 * r.next() + (0.5 if titan else 0), squash=1.0, lumps=1)
    t.blob((c, h - 0.5, c), (2.9 if titan else 2.2) + 0.4 * r.next(), squash=1.35, lumps=2)
    return t


GENERATORS = {"jungle": jungle, "acacia": acacia, "cherry": cherry, "mangrove": mangrove, "dark_oak": dark_oak,
              "oak": oak, "birch": birch}


def grow(kind, seed, titan):
    """One tree of a kind that passes the fell (`fit`), or None after a few tries: an over-full crown is drawn
    again a little smaller."""
    fn = GENERATORS[kind]
    scale = 1.0
    for k in range(8):
        t = fn(seed + 7919 * k, titan=titan, scale=scale)
        t.settle()
        why = t.fit(titan)
        if why is None:
            return t
        if "leaves" in why and "bare" not in why:
            scale *= 0.92
    return None


def library(kinds=None, n=18, titans=8, seed=4100):
    """Generated shapes per kind: {kind: [Shape ...]} with `logs`, `titan`, `lift` and `crown` set; every one
    passes the fell (`fit`)."""
    out = {}
    for k in GENERATORS:
        if kinds and k not in kinds:
            continue
        shapes = []
        for i in range(n + titans):
            titan = i >= n
            t = grow(k, seed + 97 * i + 13 * len(k), titan)
            if t is None:
                continue
            shapes.append(t.shape("%s_%s%02d" % (k, "titan" if titan else "tree", i)))
        out[k] = shapes
    return out
