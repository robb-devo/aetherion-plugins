"""What grows on the Exile: grown trees instead of the map's few, lawns that are not speckled, flower drifts,
shrubs along the walls, ivy on the great walls, rocks and brush along the island's rim.

Nothing here takes a block of a building or a path away, and nothing is planted where somebody walks or where a
boss district keeps its floor free for the rifts (ARENAS).
"""
import math

import numpy as np
from scipy import ndimage

import core
import scan
import noise  # noqa: E402

SOIL = {"grass_block", "dirt", "coarse_dirt", "rooted_dirt", "moss_block", "podzol"}
LEAFY = ("_leaves",)
# floor the rifts open on, and the fights' ground: nothing new stands there (centre x, z, radius)
ARENAS = [(-124, 44, 42), (96, -112, 52), (-114, -166, 30)]
THEATRE = (-55, 43, 9, 95)
FLOWERS_COURT = ["oxeye_daisy", "white_tulip", "cornflower", "azure_bluet", "lily_of_the_valley"]
FLOWERS_GARDEN = ["oxeye_daisy", "cornflower", "allium", "poppy", "azure_bluet", "pink_tulip", "lily_of_the_valley",
                  "orange_tulip", "blue_orchid"]


_QUIET = None


def quiet():
    """Columns [z, x] the greens may work in: not a fight's ground, not the Maw's rim, not one of the places the
    plugins count on (check.ANCHORS), each with a little room round it."""
    global _QUIET
    if _QUIET is None:
        import check
        zi, xi = np.mgrid[0:core.SZ, 0:core.SX]
        X, Z = xi + core.X0, zi + core.Z0
        ok = np.ones(X.shape, bool)
        for cx, cz, r in ARENAS + [(-128, 87, 26)]:
            ok &= (X - cx) ** 2 + (Z - cz) ** 2 > r * r
        x1, z1, x2, z2 = THEATRE
        ok &= ~((X >= x1) & (X <= x2) & (Z >= z1) & (Z <= z2))
        for (x1, _y1, z1, x2, _y2, z2) in check.ANCHORS.values():
            ok &= ~((X >= x1 - 3) & (X <= x2 + 3) & (Z >= z1 - 3) & (Z <= z2 + 3))
        _QUIET = ok
    return _QUIET


def _free_of_arenas(X, Z):
    q = quiet()
    xi = np.clip(np.asarray(X) - core.X0, 0, core.SX - 1)
    zi = np.clip(np.asarray(Z) - core.Z0, 0, core.SZ - 1)
    return q[zi, xi]


class Ground:
    """The island's open ground: per column the highest block, whether it is soil under open sky."""

    def __init__(self, w):
        names = w.names()
        self.w = w
        B = w.blocks
        op = w.is_name(scan.is_open)[B]
        leaf = w.is_name(lambda n: n.endswith(LEAFY))[B]
        hard = ~op & ~leaf
        yy = np.arange(core.SY)[:, None, None]
        self.top = np.where(hard.any(0), (hard * yy).max(0), -1)                 # index of the highest hard block
        zz, xx = np.nonzero(self.top >= 0)
        tn = np.full(self.top.shape, "", dtype=object)
        tn[zz, xx] = names[B[self.top[zz, xx], zz, xx]]
        self.top_name = tn
        self.soil = np.isin(tn, list(SOIL))
        zi, xi = np.mgrid[0:core.SZ, 0:core.SX]
        self.X, self.Z = xi + core.X0, zi + core.Z0
        # how far a soil cell is from anything that is not soil at about its own height
        level = ndimage.grey_dilation(self.top, size=(3, 3)) - ndimage.grey_erosion(self.top, size=(3, 3))
        self.flat = self.soil & (level <= 1)
        self.edge = ndimage.distance_transform_edt(self.flat)
        self.outer = ndimage.distance_transform_edt(self.top >= 0)             # distance to the island's edge

    def above_free(self, z, x, h):
        t = self.top[z, x]
        return not self.w.blocks[t + 1:t + 1 + h, z, x].any()


PATHS = ("gravel", "cobblestone", "mossy_cobblestone", "dirt_path", "packed_mud", "mud", "podzol")


def lawns(w, g, log=print):
    """One calm lawn: a bare speckle in the middle of grass goes (a worn path keeps its earth), moss gathers
    along walls. The fights' ground is left as it is."""
    B = w.blocks
    grass, moss = w.id("grass_block[snowy=false]"), w.id("moss_block")
    is_grass = (g.top_name == "grass_block") | (g.top_name == "moss_block")
    share = ndimage.uniform_filter(is_grass.astype(np.float64), 7)
    path = np.isin(g.top_name, list(PATHS))
    near_path = ndimage.binary_dilation(path, iterations=2)
    free = _free_of_arenas(g.X, g.Z)
    op_t = w.is_name(scan.is_open)
    zs, xs = np.nonzero(g.soil & free)
    ys = g.top[zs, xs]
    names = g.top_name[zs, xs]
    plant_above = op_t[B[ys + 1, zs, xs]]
    speck = np.isin(names, ["coarse_dirt", "rooted_dirt", "dirt"]) & plant_above & (share[zs, xs] >= 0.5) & \
        ~near_path[zs, xs]
    B[ys[speck], zs[speck], xs[speck]] = grass
    n = noise.value(xs + core.X0, zs + core.Z0, 8, seed=61)
    near = g.edge[zs, xs] < 2.5
    mossy = (names == "grass_block") & plant_above & near & (n > 0.62) & ~near_path[zs, xs]
    B[ys[mossy], zs[mossy], xs[mossy]] = moss
    log("lawns: %d bare spots turned to grass, %d cells of moss" % (int(speck.sum()), int(mossy.sum())))


def _leaf(w, kind):
    return w.id("%s_leaves[distance=1,persistent=true,waterlogged=false]" % kind)


def _log(w, kind, axis="y"):
    return w.id("%s_log[axis=%s]" % (kind, axis))


def _line(a, b):
    """Cells of a run from a to b (both included) in which every cell shares a face with the next."""
    a = [int(round(v)) for v in a]
    b = [int(round(v)) for v in b]
    cells = [tuple(a)]
    cur = list(a)
    d = [b[i] - a[i] for i in range(3)]
    n = max(abs(v) for v in d)
    for t in range(1, n + 1):
        want = [int(round(a[i] + d[i] * t / n)) for i in range(3)]
        for i in (0, 2, 1):
            while cur[i] != want[i]:
                cur[i] += 1 if want[i] > cur[i] else -1
                cells.append(tuple(cur))
    return cells


# what a tree is made of: (trunk, crown leaves as (state name, share) pairs)
WOODS = {
    "oak": ("oak", [("oak", 1.0)]),
    "dark_oak": ("dark_oak", [("dark_oak", 0.8), ("oak", 0.2)]),
    "birch": ("birch", [("birch", 1.0)]),
    "blossom": ("oak", [("flowering_azalea", 0.55), ("azalea", 0.45)]),     # no cherry: its leaves shed particles
    "azalea": ("oak", [("azalea", 0.8), ("flowering_azalea", 0.2)]),
}


def tree(w, x, y, z, kind="oak", height=7, spread=3.0, seed=0, vines=False, protect=None):
    """One grown tree with its foot at (x, y, z) world coordinates.

    height is the trunk up to the fork, spread the reach of the crown. From 7 up it is a grand tree: a foot with
    root flares, limbs that leave the trunk at different heights and carry a pad of leaves each, a crown above
    them. Below that a slender one: a trunk that leans once, two or three short limbs, a crown of a few lobes.
    Wood and leaves only go into free cells (and never into `protect`)."""
    rng = noise.Rng(seed * 7919 + x * 31 + z * 17 + 5)
    B = w.blocks
    wood, crown = WOODS[kind]
    leaf_ids = [(w.id("%s_leaves[distance=1,persistent=true,waterlogged=false]" % n), share) for n, share in crown]
    all_leaves = {i for i, _ in leaf_ids}
    xi, yi, zi = x - core.X0, y - core.Y0, z - core.Z0
    grand = height >= 7
    placed = []

    def put(px, py, pz, i, over_leaf=False):
        if not (1 <= px < core.SX - 1 and 1 <= pz < core.SZ - 1 and 1 <= py < core.SY - 1):
            return False
        if protect is not None and protect[py, pz, px]:
            return False
        cur = B[py, pz, px]
        if cur == 0 or (over_leaf and cur in all_leaves):
            B[py, pz, px] = i
            placed.append((px, py, pz))
            return True
        return False

    def limb(a, b):
        bark = w.id("%s_wood[axis=y]" % wood)                   # bark on every side: no rings look out of a limb
        cells = _line(a, b)
        for c in cells:
            put(c[0], c[1], c[2], bark, over_leaf=True)
        return cells[-1]

    def pad(c, r, flat=0.55, sink=0.45):
        """A pad of leaves round c: a low dome, flatter below than above."""
        R = int(math.ceil(r)) + 1
        up, down = max(1.4, r * flat), max(1.0, r * flat * sink)
        for dy in range(-int(math.ceil(down)), int(math.ceil(up)) + 1):
            ry = up if dy >= 0 else down
            for dz in range(-R, R + 1):
                for dx in range(-R, R + 1):
                    d = (dx / r) ** 2 + (dz / r) ** 2 + (dy / ry) ** 2
                    if d < 1.0 - 0.38 * noise.hash01(c[0] + dx, c[1] + dy, c[2] + dz, seed + 3):
                        h = noise.hash01(c[0] + dx, c[1] + dy, c[2] + dz, seed + 4)
                        acc = 0.0
                        for i, share in leaf_ids:
                            acc += share
                            if h < acc:
                                break
                        put(c[0] + dx, c[1] + dy, c[2] + dz, i)

    # ---- the trunk
    lean = rng.pick([(1, 0), (-1, 0), (0, 1), (0, -1)])
    bend = [int(height * rng.range(0.4, 0.6)) if rng.chance(0.7) else 99]
    tx, tz = xi, zi
    trunk = []
    for k in range(height):
        if k in bend and k >= 2:
            put(tx, yi + k, tz, w.id("%s_wood[axis=y]" % wood), over_leaf=True)
            if lean[0] and lean[1]:
                put(tx + lean[0], yi + k, tz, w.id("%s_wood[axis=y]" % wood), over_leaf=True)
            tx, tz = tx + lean[0], tz + lean[1]
        put(tx, yi + k, tz, w.id("%s_log[axis=y]" % wood), over_leaf=True)
        trunk.append((tx, yi + k, tz))
    if grand:
        # the foot: flares that run out into roots
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            if B[yi - 1, zi + dz, xi + dx] == 0:
                continue
            hgt = rng.pick([1, 2, 2, 3]) if height >= 9 else rng.pick([0, 1, 1, 2])
            for k in range(hgt):
                put(xi + dx, yi + k, zi + dz, w.id("%s_wood[axis=y]" % wood))
            if hgt >= 2 and rng.chance(0.5) and B[yi - 1, zi + 2 * dz, xi + 2 * dx] != 0:
                put(xi + 2 * dx, yi, zi + 2 * dz, w.id("%s_wood[axis=%s]" % (wood, "x" if dx else "z")))
    # ---- limbs and their pads
    top = trunk[-1]
    pads = []
    n = (rng.int(4, 6) if height >= 9 else rng.int(3, 4)) if grand else rng.int(2, 3)
    a0 = rng.range(0, 2 * math.pi)
    for b in range(n):
        ang = a0 + b / n * 2 * math.pi + rng.range(-0.35, 0.35)
        if grand:
            start = trunk[min(len(trunk) - 1, int(height * (0.5 + 0.45 * b / max(n - 1, 1))))]
            reach = spread * rng.range(0.75, 1.15)
            rise = reach * rng.range(0.35, 0.7)
        else:
            start = trunk[min(len(trunk) - 1, int(height * rng.range(0.6, 0.95)))]
            reach = spread * rng.range(0.5, 0.8)
            rise = rng.range(0.8, 1.8)
        end = (start[0] + math.cos(ang) * reach, start[1] + rise, start[2] + math.sin(ang) * reach)
        mid = (start[0] + math.cos(ang) * reach * 0.55, start[1] + rise * 0.3, start[2] + math.sin(ang) * reach * 0.55)
        m = limb(start, mid)
        e = limb(m, end)
        pads.append((e, spread * (rng.range(0.62, 0.85) if grand else rng.range(0.62, 0.8))))
        if grand:
            pads.append((m, spread * rng.range(0.36, 0.46)))    # leaves along the limb, not only at its end
        if grand and rng.chance(0.6):                          # a twig off the limb, with a small pad of its own
            ang2 = ang + rng.pick([-1, 1]) * rng.range(0.7, 1.2)
            t = limb(m, (m[0] + math.cos(ang2) * 2.6, m[1] + 1.6, m[2] + math.sin(ang2) * 2.6))
            pads.append((t, spread * rng.range(0.42, 0.52)))
    # the crown above the trunk
    if grand:
        tip = limb(top, (top[0], top[1] + rng.int(2, 3), top[2]))
        pads.append(((tip[0], tip[1], tip[2]), spread * rng.range(0.85, 1.0)))
    else:
        pads.append(((top[0], top[1], top[2]), spread * rng.range(0.9, 1.05)))
    for c, r in pads:
        pad((c[0], c[1] + 1, c[2]), max(1.9, r), flat=0.66 if grand else 0.78)
        put(c[0], c[1] + 1, c[2], leaf_ids[0][0])               # no bare end of a limb looks out of its pad
    if vines:
        for px, py, pz in placed:
            if B[py, pz, px] not in all_leaves or B[py - 1, pz, px] != 0:
                continue
            if noise.hash01(px, py, pz, seed + 9) < 0.035:
                for dx, dz, side in ((1, 0, "west"), (-1, 0, "east"), (0, 1, "north"), (0, -1, "south")):
                    qx, qz = px + dx, pz + dz
                    if B[py, qz, qx] == 0 and (protect is None or not protect[py, qz, qx]):
                        m = 1 + int(noise.hash01(qx, py, qz, seed + 10) * 4)
                        for k in range(m):
                            if py - k < 2 or B[py - k, qz, qx] != 0 or \
                                    (protect is not None and protect[py - k, qz, qx]):
                                break
                            B[py - k, qz, qx] = w.id("vine[%s=true]" % side)
                        break
    return len(placed)


def fell(w, log=print, max_logs=8):
    """Take out the map's little ball trees (a trunk of a few logs on soil, with its crown). Returns their feet:
    (x, y, z, kind, height) in world coordinates."""
    names = w.names()
    B = w.blocks
    logs_t = w.is_name(lambda n: (n.endswith("_log") or n.endswith("_wood")) and not n.startswith("stripped"))
    leaf_t = w.is_name(lambda n: n.endswith(LEAFY))
    soil_t = np.isin(names, list(SOIL))
    same = B == w.orig                                     # only what the map itself brought
    logs, leaves = logs_t[B] & same, leaf_t[B] & same
    lab, n = ndimage.label(logs | leaves, structure=np.ones((3, 3, 3)))
    if n == 0:
        return []
    objs = ndimage.find_objects(lab)
    feet = []
    gone = 0
    for i, sl in enumerate(objs, 1):
        part = lab[sl] == i
        lg = part & logs[sl]
        lv = part & leaves[sl]
        if lv.sum() < 6 or lg.sum() < 2 or lg.sum() > max_logs:
            continue                                       # the garden's big trees are sculpted and stay
        ys, zs, xs = np.nonzero(lg)
        ys, zs, xs = ys + sl[0].start, zs + sl[1].start, xs + sl[2].start
        base = soil_t[B[ys - 1, zs, xs]]
        if not base.any():
            continue                                       # timber of a building that touches a crown
        kinds = names[B[ys, zs, xs]]
        kind = max(set(kinds.tolist()), key=kinds.tolist().count).replace("_log", "").replace("_wood", "")
        height = int(ys.max() - ys[base].min() + 1)
        for x, y, z in zip(xs[base].tolist(), ys[base].tolist(), zs[base].tolist()):
            if not any(abs(x - f[0]) <= 1 and abs(z - f[2]) <= 1 for f in feet):
                feet.append((x, y, z, kind, height))
        py, pz, px = np.nonzero(part)
        B[py + sl[0].start, pz + sl[1].start, px + sl[2].start] = 0
        gone += int(part.sum())
    # vines and hives that hung on what is gone
    vine_t = w.is_name(lambda n: n in ("vine", "bee_nest", "cocoa"))
    v = vine_t[B]
    vy, vz, vx = np.nonzero(v)
    was_tree = (lab[vy + 1, vz, vx] > 0) | (lab[vy, vz, np.clip(vx + 1, 0, core.SX - 1)] > 0) | \
        (lab[vy, vz, vx - 1] > 0) | (lab[vy, np.clip(vz + 1, 0, core.SZ - 1), vx] > 0) | (lab[vy, vz - 1, vx] > 0)
    for _ in range(12):                                    # and what hung on those
        B[vy[was_tree], vz[was_tree], vx[was_tree]] = 0
        v = vine_t[B]
        ny, nz, nx = np.nonzero(v)
        hang = v[np.clip(ny + 1, 0, core.SY - 1), nz, nx]
        solid_side = (B[ny, nz, np.clip(nx + 1, 0, core.SX - 1)] != 0) | (B[ny, nz, nx - 1] != 0) | \
            (B[ny, np.clip(nz + 1, 0, core.SZ - 1), nx] != 0) | (B[ny, nz - 1, nx] != 0) | \
            (B[np.clip(ny + 1, 0, core.SY - 1), nz, nx] != 0)
        loose = ~hang & ~solid_side & (names[B[ny, nz, nx]] == "vine")
        if not loose.any():
            break
        vy, vz, vx, was_tree = ny, nz, nx, loose
    log("fell: %d of the map's trees taken out (%d blocks), %d feet" % (len(feet), gone, len(feet)))
    return [(x + core.X0, y + core.Y0, z + core.Z0, k, h) for x, y, z, k, h in feet]


def walk_space(w):
    """Cells that must stay free: where somebody can stand on anything built (a floor, a step, a paved way), and
    three cells of head room above. A lawn is not kept free, a tree may stand on it."""
    names = w.names()
    op = w.is_name(scan.is_open)[w.blocks]
    soil = np.isin(names, list(SOIL))[w.blocks]
    stand = np.zeros_like(op)
    stand[1:-1] = op[1:-1] & op[2:] & ~op[:-2] & ~soil[:-2]
    keep = stand.copy()
    keep[1:] |= stand[:-1]
    keep[2:] |= stand[:-2]
    keep[3:] |= stand[:-3]
    import terra
    keep |= terra._keep_free(w.blocks.shape)
    return keep


def plant_trees(w, g, feet, log=print):
    """Grown trees: one where each of the map's ball trees stood, groves along the garden's edges, single trees
    on the court's lawns."""
    B = w.blocks
    paved = ~g.soil & (g.top >= 0)
    near_paved = ndimage.distance_transform_edt(~paved)
    protect = walk_space(w)
    leafy = w.is_name(lambda n: n.endswith(LEAFY) or n.endswith(("_log", "_wood")))[B].any(0)
    taken = ndimage.binary_dilation(leafy, iterations=5)                  # room round the trees that stand
    count = 0
    for i, (x, y, z, kind, h) in enumerate(feet):
        zi, xi = z - core.Z0, x - core.X0
        k = "birch" if kind == "birch" else "blossom"
        tree(w, x, y, z, k, 5 + (i % 2), 3.1 + 0.3 * (i % 3), seed=i, protect=protect)
        taken[max(zi - 6, 0):zi + 7, max(xi - 6, 0):xi + 7] = True
        count += 1
    rng = np.random.default_rng(404)
    ok = g.flat & (g.edge >= 2.5) & (near_paved >= 2.5) & ndimage.binary_erosion(quiet(), iterations=7)
    cand_z, cand_x = np.nonzero(ok)
    order = rng.permutation(len(cand_z))
    new = big_n = 0
    for k in order:
        zi, xi = int(cand_z[k]), int(cand_x[k])
        if taken[zi, xi]:
            continue
        x, z = xi + core.X0, zi + core.Z0
        garden = x < -55
        t = int(g.top[zi, xi])
        dens = noise.value(x, z, 30, seed=70)
        if garden:
            # groves towards the rim and the walls, the middle of a lawn stays open
            rimward = g.outer[zi, xi] < 22 or g.edge[zi, xi] < 6
            if dens < (0.38 if rimward else 0.66):
                continue
            big = g.edge[zi, xi] >= 4.5 and rng.random() < 0.7
            hh = int(rng.integers(7, 11)) if big else int(rng.integers(5, 7))
            sp = float(rng.uniform(4.6, 5.8)) if big else float(rng.uniform(3.0, 3.6))
            kind = str(rng.choice(["oak", "dark_oak", "birch"], p=[0.55, 0.25, 0.2])) if big else \
                str(rng.choice(["birch", "blossom", "oak"]))
            gap = 10 if big else 6
        else:
            if dens < 0.25:
                continue
            hh = int(rng.integers(4, 7))
            sp = float(rng.uniform(2.7, 3.4))
            kind = str(rng.choice(["blossom", "birch", "oak"], p=[0.45, 0.25, 0.3]))
            gap = 7
        foot = B[t + 1:t + 3, zi, xi]
        if not w.is_name(scan.is_open)[foot].all() or B[t + 3:t + 2 + hh, zi, xi].any():
            continue
        B[t + 1:t + 3, zi, xi] = 0                          # grass and flowers at the foot give way
        if B[t, zi, xi] == w.id("moss_block"):
            B[t, zi, xi] = w.id("grass_block[snowy=false]")
        tree(w, x, t + 1 + core.Y0, z, kind, hh, sp, seed=1000 + new, vines=garden and hh >= 8, protect=protect)
        taken[max(zi - gap, 0):zi + gap + 1, max(xi - gap, 0):xi + gap + 1] = True
        new += 1
        big_n += hh >= 7
    log("trees: %d regrown where a ball tree stood, %d new on the lawns (%d of them grand)" % (count, new, big_n))
    return count + new


def planting(w, g, log=print):
    """Grass, ferns and flower drifts on the lawns; shrubs along walls."""
    B = w.blocks
    names = w.names()
    op_t = w.is_name(scan.is_open)
    zs, xs = np.nonzero(g.soil)
    ys = g.top[zs, xs]
    free = B[ys + 1, zs, xs] == 0
    zs, xs, ys = zs[free], xs[free], ys[free]
    X, Z = xs + core.X0, zs + core.Z0
    h = noise.hash01(X, ys, Z, 81)
    drift = noise.value(X, Z, 13, seed=82)
    which = noise.value(X, Z, 21, seed=83)
    garden = X < -55
    arena_free = _free_of_arenas(X, Z)
    shrub = np.zeros(len(xs), bool)
    # shrubs: against a wall (a hard block beside, two high), not beside a way in
    for dz, dx in ((0, 1), (0, -1), (1, 0), (-1, 0)):
        nz, nx = zs + dz, xs + dx
        wall = ~op_t[B[ys + 1, nz, nx]] & ~op_t[B[ys + 2, nz, nx]]
        leafy = w.is_name(lambda n: n.endswith(LEAFY))[B[ys + 1, nz, nx]]
        shrub |= wall & ~leafy
    door_t = w.is_name(lambda n: n.endswith(("_door", "_fence_gate", "_sign", "_banner")) or n in ("ladder", "lever"))
    for dz in (-1, 0, 1):
        for dx in (-1, 0, 1):
            nz, nx = zs + dz, xs + dx
            shrub &= ~door_t[B[ys + 1, nz, nx]] & ~door_t[B[ys + 2, nz, nx]]
    shrub &= (noise.value(X, Z, 6, seed=84) > 0.45) & (h < 0.55) & arena_free
    kinds = [w.id("azalea_leaves[distance=1,persistent=true,waterlogged=false]"),
             w.id("flowering_azalea_leaves[distance=1,persistent=true,waterlogged=false]"),
             w.id("oak_leaves[distance=1,persistent=true,waterlogged=false]")]
    pick = (noise.hash01(X, ys, Z, 85) * 10).astype(int)
    lut = np.array([kinds[0]] * 5 + [kinds[1]] * 2 + [kinds[2]] * 3, np.uint16)
    B[ys[shrub] + 1, zs[shrub], xs[shrub]] = lut[pick[shrub]]
    tall = shrub & (noise.hash01(X, ys, Z, 86) < 0.22) & (B[ys + 2, zs, xs] == 0)
    B[ys[tall] + 2, zs[tall], xs[tall]] = lut[pick[tall]]
    rest = ~shrub
    flower = rest & (drift > 0.6) & (h < 0.42) & arena_free
    fl_c = np.array([w.id(f) for f in FLOWERS_COURT], np.uint16)
    fl_g = np.array([w.id(f) for f in FLOWERS_GARDEN], np.uint16)
    idx = (which * 0.999 * 3 + noise.hash01(X, ys, Z, 87) * 1.2).astype(int)
    B[ys[flower & garden] + 1, zs[flower & garden], xs[flower & garden]] = fl_g[idx[flower & garden] % len(fl_g)]
    B[ys[flower & ~garden] + 1, zs[flower & ~garden], xs[flower & ~garden]] = fl_c[idx[flower & ~garden] % len(fl_c)]
    blade = rest & ~flower & (h < 0.30) & arena_free
    B[ys[blade] + 1, zs[blade], xs[blade]] = w.id("short_grass")
    fern = rest & ~flower & ~blade & (h < 0.34) & (g.edge[zs, xs] < 3) & arena_free
    B[ys[fern] + 1, zs[fern], xs[fern]] = w.id("fern")
    log("planting: %d shrubs, %d flowers, %d grass and fern" % (int(shrub.sum()), int(flower.sum()),
                                                                 int(blade.sum() + fern.sum())))


def ivy(w, g, log=print):
    """Ivy climbs the plain faces of the great walls from the lawns at their feet."""
    B = w.blocks
    full_t = w.is_name(lambda n: n in ("smooth_sandstone", "sandstone", "cut_sandstone", "stone_bricks", "tuff_bricks",
                                       "cracked_stone_bricks", "mossy_stone_bricks", "polished_tuff", "calcite",
                                       "andesite", "stone", "deepslate_bricks", "bricks", "tuff"))
    zs, xs = np.nonzero(g.soil)
    ys = g.top[zs, xs]
    X, Z = xs + core.X0, zs + core.Z0
    seedn = noise.value(X, Z, 10, seed=91)
    h = noise.hash01(X, ys, Z, 92)
    count = 0
    for dz, dx, side in ((0, 1, "east"), (0, -1, "west"), (1, 0, "south"), (-1, 0, "north")):
        nz, nx = zs + dz, xs + dx
        wall = full_t[B[ys + 1, nz, nx]] & full_t[B[ys + 2, nz, nx]] & full_t[B[ys + 3, nz, nx]]
        start = wall & (seedn > 0.5) & (h < 0.5) & _free_of_arenas(X, Z)
        for z, x, y, r in zip(zs[start].tolist(), xs[start].tolist(), ys[start].tolist(), seedn[start].tolist()):
            climb = 2 + int((r - 0.5) * 22 * noise.hash01(x, y, z, 93)) + int(noise.hash01(x, z, y, 94) * 3)
            for k in range(1, climb + 1):
                yy = y + k
                if yy >= core.SY - 1 or not full_t[B[yy, z + dz, x + dx]]:
                    break
                cur = B[yy, z, x]
                if cur != 0 and w.names()[cur] not in ("short_grass", "fern"):
                    break
                B[yy, z, x] = w.id("vine[%s=true]" % side)
                count += 1
    log("ivy: %d blocks on the walls" % count)


def rim(w, g, log=print):
    """The island's edge: boulders and brush where a lawn ends in the sky."""
    B = w.blocks
    edge = g.soil & (g.outer <= 3.2) & (g.outer >= 1) & _free_of_arenas(g.X, g.Z)
    zs, xs = np.nonzero(edge)
    ys = g.top[zs, xs]
    X, Z = xs + core.X0, zs + core.Z0
    n = noise.value(X, Z, 5, seed=95)
    h = noise.hash01(X, ys, Z, 96)
    free = (B[ys + 1, zs, xs] == 0) | w.is_name(scan.is_open)[B[ys + 1, zs, xs]]
    rock = free & (n > 0.62) & (h < 0.7)
    mats = np.array([w.id("andesite"), w.id("stone"), w.id("mossy_cobblestone"), w.id("cobblestone"),
                     w.id("moss_block")], np.uint16)
    pick = (noise.hash01(X, Z, ys, 97) * len(mats)).astype(int)
    B[ys[rock] + 1, zs[rock], xs[rock]] = mats[pick[rock]]
    high = rock & (n > 0.74) & (h < 0.35) & (B[ys + 2, zs, xs] == 0)
    B[ys[high] + 2, zs[high], xs[high]] = mats[pick[high]]
    brush = free & ~rock & (n < 0.4) & (h < 0.3)
    B[ys[brush] + 1, zs[brush], xs[brush]] = w.id("azalea_leaves[distance=1,persistent=true,waterlogged=false]")
    log("rim: %d boulder blocks, %d brush along the edge" % (int(rock.sum() + high.sum()), int(brush.sum())))


def hedge_ring(w, g, cx, cz, r, gaps=8, log=print):
    """A clipped hedge round a lawn, with ways through."""
    B = w.blocks
    leaf = w.id("oak_leaves[distance=1,persistent=true,waterlogged=false]")
    n = 0
    for a in range(0, 3600):
        ang = a / 3600 * 2 * math.pi
        if abs(((ang / (2 * math.pi) * gaps) % 1) - 0.5) > 0.42:
            continue                                         # a way through
        for rr in (r, r + 1):
            x, z = int(round(cx + rr * math.cos(ang))), int(round(cz + rr * math.sin(ang)))
            zi, xi = z - core.Z0, x - core.X0
            if not g.soil[zi, xi] or not quiet()[zi, xi]:
                continue
            t = int(g.top[zi, xi])
            if B[t + 1, zi, xi] == 0 or w.is_name(scan.is_open)[B[t + 1, zi, xi]]:
                B[t + 1, zi, xi] = leaf
                n += 1
    log("hedge: %d blocks round %d %d" % (n, cx, cz))
