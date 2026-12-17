"""The island's foot paths walked cell by cell: everything a player meets on a path that is not smooth.

  python3 pathscan.py <out dir> [--list n] [--only jump,stray,...] [--near x z r] [--json file]

Reads what isle.py wrote (check.py's Dump: the dump, fields.npz, isle.json) and writes nothing into the out dir
(--json puts the list where it is told). check.py runs it as its 'paths' rules.

A path cell is a cell the plan made a foot path (use PATH, with a height in h2). Roads, streets and bridges climb in
slabs (check.py's 'roads' holds them to that); here they are the ways a path meets. The faults, each listed with its
cell, the way it lies on and the district:

  jump     a whole block between neighbouring path cells with no stair or slab to take it
  cliff    neighbouring path cells two blocks or more apart (whatever stands between them)
  stray    a stair that is no step: its low side is not lower (a stair in a level path, one the wrong way round),
           its high side is not one up (a step where nothing leads up; a road's slab half a block under its top is
           met in half steps), or it faces across the way
  ragged   a step that does not run the path's width: a stair beside a path cell that is not the same stair (where
           the path goes on below that cell too; at the path's ragged edge by a plot or a road it ends)
  tilt     a path not level across: two path cells side by side across the way a block apart (the path climbs
           sideways over the slope instead of along it)
  trench   the ground on both sides of the path two or more over it
  bank     the ground beside a path three or more over it, a wall of earth or rock at the path's edge (the ground
           itself: a boulder, a standing stone or a house beside the way is no bank)
  drop     the ground beside a path two or more under it (a fall off the edge)
  hole     a path cell a block under all its path neighbours, with nothing under it, or under water
  head     something solid in the three cells over a path's surface
  patch    a path cell of a material none of its path neighbours has (a speckle in the middle of the way), or the
           beach's sand on a path

The surface of a cell: the top block that a foot can stand on near the cell's planned height, a slab half a block
lower, a stair half a block lower on its low side. Between two cells a walker steps half a block without a jump.
"""
import json
import math
import os
import sys

import numpy as np
from scipy import ndimage

import land
import plan as P

KINDS = ["jump", "cliff", "stray", "ragged", "tilt", "trench", "bank", "drop", "hole", "head", "patch"]
TEXT = {
    "jump": "a whole block between path cells with no stair or slab to take it",
    "cliff": "path cells two blocks or more above a path neighbour",
    "stray": "stairs that are no step (in a level path, the wrong way round, nothing to step up to, across the way)",
    "ragged": "steps that do not run the path's width",
    "tilt": "path cells a block above or below their neighbour across the way",
    "trench": "path cells in a trench (ground two or more over the path on both sides)",
    "bank": "path cells with a wall of ground three or more high at their edge",
    "drop": "path cells whose edge falls two or more",
    "hole": "holes in a path (a pit, nothing under the surface, water over it)",
    "head": "path cells with something solid within three cells over them",
    "patch": "path cells of a material none of their neighbours has, or of beach sand",
}
FACES = {"north": (0, -1), "east": (1, 0), "south": (0, 1), "west": (-1, 0)}
FACE_NAMES = ["north", "east", "south", "west"]
FACE_VEC = [FACES[f] for f in FACE_NAMES]

OPEN, FULL, SLAB, STAIR, WATER, THING = range(6)
THING_ENDS = ("_leaves", "_log", "_wood", "_stem", "_hyphae", "_fence", "_fence_gate", "_wall", "_door", "_trapdoor",
              "_pane", "_sign", "_button", "_pressure_plate", "_bars", "_banner", "_head", "_skull", "_candle",
              "_bed", "_sapling", "_coral_fan", "lantern")
THING_NAMES = {"chain", "ladder", "barrier", "azalea", "flowering_azalea", "vine", "mangrove_roots", "bamboo",
               "scaffolding", "lily_pad", "bell", "glass", "iron_bars", "cobweb", "big_dripleaf", "small_dripleaf",
               "pointed_dripstone", "hay_block", "lightning_rod", "end_rod", "brown_mushroom_block",
               "red_mushroom_block", "mushroom_stem", "glass_pane", "tinted_glass"}

EARTH = {"dirt_path", "coarse_dirt", "rooted_dirt", "packed_mud", "dirt", "mud", "podzol", "farmland", "mycelium"}
GREEN = {"grass_block", "moss_block"}
SAND = {"sand", "red_sand", "suspicious_sand"}
GRAVEL = {"gravel", "suspicious_gravel"}
# what a cut into the ground shows: earth and the island's rock (a wall of a building is no bank)
TERRAIN = EARTH | GREEN | SAND | GRAVEL | {"andesite", "tuff", "cobblestone", "mossy_cobblestone", "calcite", "diorite",
                                           "granite", "cobbled_deepslate", "smooth_basalt", "blackstone", "basalt",
                                           "snow_block", "clay", "moss_block", "stone", "deepslate"}
CLASS_NAMES = ["earth", "green", "sand", "gravel", "stone", "wood", "snow", "other"]


def kind_of(base, state, open_):
    if open_:
        return OPEN
    if base == "water" or base == "bubble_column":
        return WATER
    if base.endswith("_stairs"):
        return FULL if "half=top" in state else STAIR
    if base.endswith("_slab"):
        return SLAB if "type=bottom" in state else FULL
    if base.endswith(THING_ENDS) or base in THING_NAMES or base.endswith("_glass") or base.endswith("_glass_pane"):
        return THING
    return FULL


def class_of(base):
    b = base
    for suf in ("_stairs", "_slab"):
        if b.endswith(suf):
            b = b[: -len(suf)]
            if b.endswith("brick"):
                b += "s"
            break
    if b in EARTH:
        return 0
    if b in GREEN:
        return 1
    if b in SAND:
        return 2
    if b in GRAVEL:
        return 3
    if b.endswith(("planks",)) or any(b.startswith(wd) for wd in ("oak", "spruce", "birch", "jungle", "acacia",
                                                                    "dark_oak", "mangrove", "cherry", "bamboo")):
        return 5
    if b in ("snow_block", "powder_snow"):
        return 6
    if b in ("cobblestone", "mossy_cobblestone", "andesite", "polished_andesite", "tuff", "polished_tuff", "tuff_bricks",
             "stone_bricks", "mossy_stone_bricks", "cracked_stone_bricks", "calcite", "cobbled_deepslate", "diorite",
             "granite", "smooth_basalt", "blackstone", "basalt", "stone", "deepslate", "cobblestone_wall", "mud_bricks",
             "deepslate_bricks", "deepslate_tiles", "bricks", "chiseled_stone_bricks", "polished_blackstone_bricks"):
        return 4
    return 7


class Tables:
    def __init__(self, d):
        n = len(d.pal)
        self.kind = np.array([kind_of(b, s, bool(d.open[i])) for i, (b, s) in enumerate(zip(d.base, d.pal))], np.int8)
        face = np.full(n, -1, np.int8)
        for i, s in enumerate(d.pal):
            if self.kind[i] == STAIR:
                for k, f in enumerate(FACE_NAMES):
                    if "facing=%s" % f in s:
                        face[i] = k
        self.face = face
        self.cls = np.array([class_of(b) for b in d.base], np.int8)
        self.terrain = np.array([b in TERRAIN for b in d.base], bool)
        self.ground = np.isin(self.kind, (FULL, SLAB, STAIR))


class Cell:
    __slots__ = ("x", "z", "y", "k", "face", "blk", "S", "lo", "hi")


def surface(d, t, x, z, yp, up=5, down=7):
    """The cell a foot stands on near y yp in column (x, z): (y, kind, face, block id) or None."""
    if not d.inside(x, yp, z):
        return None
    a = max(yp - down, d.y0)
    b = min(yp + up + 2, d.y0 + d.sy)
    col = np.asarray(d.bl[a - d.y0:b - d.y0, z - d.z0, x - d.x0])
    gr = t.ground[col]
    i1 = yp + 1 - a
    if 0 <= i1 < len(col) and gr[i1]:                            # the ground stands over the plan: climb to its top
        k = i1
        while k + 1 < len(col) and gr[k + 1]:
            k += 1
    else:
        k = min(i1, len(col) - 1)
        while k >= 0 and not gr[k]:
            k -= 1
        if k < 0:
            return None
    i = int(col[k])
    return (a + k, int(t.kind[i]), int(t.face[i]), i)


def heights(c, d_ix, entering):
    """The heights (half blocks) a walker can have on cell c when leaving it toward direction d_ix (0..3), or when
    entering it moving in that direction."""
    y, k, f = c[0], c[1], c[2]
    if k == SLAB:
        return (2 * y + 1,)
    if k != STAIR:
        return (2 * y + 2,)
    if f == d_ix:                                                # the stair climbs the way the walker goes
        return (2 * y + 1,) if entering else (2 * y + 2,)
    if f == (d_ix + 2) % 4:
        return (2 * y + 2,) if entering else (2 * y + 1,)
    return (2 * y + 1, 2 * y + 2)


def step(a, b, d_ix):
    """The least step in half blocks from cell a to its neighbour b (b lies toward d_ix)."""
    return min(abs(hb - ha) for ha in heights(a, d_ix, False) for hb in heights(b, d_ix, True))


def side_ground(d, t, x, z, ys):
    """The ground of a column beside a path whose surface block is at ys: (rise, fall, block id at the face, wet).
    rise: how far the ground stands over ys (0 if not), fall: how far under (0 if not)."""
    if not d.inside(x, ys, z):
        return 0, 0, 0, False
    a = max(ys - 9, d.y0)
    b = min(ys + 10, d.y0 + d.sy)
    col = np.asarray(d.bl[a - d.y0:b - d.y0, z - d.z0, x - d.x0])
    kk = t.kind[col]
    solid = np.isin(kk, (FULL, SLAB, STAIR))
    i1 = ys + 1 - a
    if solid[i1]:
        k = i1
        while k + 1 < len(col) and solid[k + 1]:
            k += 1
        return k + a - ys, 0, int(col[i1]), False
    k = i1
    while k >= 0 and not solid[k] and kk[k] != WATER:
        k -= 1
    if k < 0:
        return 0, 9, 0, False
    if kk[k] == WATER:
        return 0, ys - (k + a), int(col[k]), True
    return 0, ys - (k + a), int(col[k]), False


def directions(path):
    """Per cell of the path mask: the angle of the way (radians, 0 = along x) and how clearly it runs one way
    (the second moments of the path cells within three)."""
    m = path.astype(np.float64)
    zz, xx = np.mgrid[0:path.shape[0], 0:path.shape[1]].astype(np.float64)
    f = lambda a: ndimage.uniform_filter(a, size=7, mode="constant")
    s0 = f(m) + 1e-9
    sx, sz = f(m * xx) / s0, f(m * zz) / s0
    cxx = f(m * xx * xx) / s0 - sx * sx
    czz = f(m * zz * zz) / s0 - sz * sz
    cxz = f(m * xx * zz) / s0 - sx * sz
    ang = 0.5 * np.arctan2(2 * cxz, cxx - czz)
    tr = cxx + czz
    det = cxx * czz - cxz * cxz
    disc = np.sqrt(np.maximum(tr * tr / 4 - det, 0))
    l1, l2 = tr / 2 + disc, np.maximum(tr / 2 - disc, 1e-6)
    return ang, l1 / l2


def ways(d):
    """Which way of plan.ROADS each cell lies on (index into names, -1 when none within five)."""
    names = list(P.ROADS)
    best = np.full((P.SZ, P.SX), 1e9)
    idx = np.full((P.SZ, P.SX), -1, np.int32)
    for i, (name, (kind, width, raw)) in enumerate(P.ROADS.items()):
        dd, _, _ = land.line_field(P.catmull(raw, 2.0), reach=6)
        better = dd < best
        best[better] = dd[better]
        idx[better] = i
    idx[best > 6] = -1
    return names, idx


def district(x, z):
    best, name = 1e9, "?"
    for (n, dx, dz, r) in P.DISTRICTS:
        q = math.hypot(x - dx, z - dz) / float(r)
        if q < best:
            best, name = q, n
    return name


def scan(d, near=None):
    """Every fault on the paths of a built island: a list of dicts (kind, x, y, z, way, district, what)."""
    t = Tables(d)
    h2, use = d.f["h2"].astype(np.int32), d.f["use"]
    x1, z1, x2, z2 = d.window
    inwin = np.zeros(h2.shape, bool)
    inwin[max(z1 + 1 - P.Z0, 0):z2 - P.Z0, max(x1 + 1 - P.X0, 0):x2 - P.X0] = True
    path = (use == land.PATH) & (h2 >= 0) & inwin
    way = (h2 >= 0) & np.isin(use, (land.PATH, land.ROAD, land.STREET, land.BRIDGE, land.RUINROAD)) & inwin
    if near is not None:
        nx, nz, nr = near
        zz, xx = np.mgrid[0:h2.shape[0], 0:h2.shape[1]]
        path &= (xx + P.X0 - nx) ** 2 + (zz + P.Z0 - nz) ** 2 <= nr * nr
    ang, aniso = directions(path)
    names, wayidx = ways(d)
    cells = {}
    zs, xs = np.nonzero(way & ndimage.binary_dilation(path, structure=np.ones((3, 3), bool)))
    for iz, ix in zip(zs.tolist(), xs.tolist()):
        x, z = ix + P.X0, iz + P.Z0
        yp = int(h2[iz, ix]) // 2 + (int(h2[iz, ix]) & 1)
        cells[(x, z)] = surface(d, t, x, z, yp)
    out = []
    seen = set()

    def add(kind, x, z, y, what):
        key = (kind, x, z)
        if key in seen:
            return
        seen.add(key)
        wi = int(wayidx[z - P.Z0, x - P.X0])
        out.append(dict(kind=kind, x=x, y=int(y), z=z, way=names[wi] if wi >= 0 else "?", district=district(x, z),
                        what=what))

    zs, xs = np.nonzero(path)
    for iz, ix in zip(zs.tolist(), xs.tolist()):
        x, z = ix + P.X0, iz + P.Z0
        c = cells.get((x, z))
        yp = int(h2[iz, ix]) // 2
        if c is None:
            add("hole", x, z, yp, "no surface")
            continue
        y, k, f, blk = c
        # what is over it, what is under it
        over = [int(d.bl[yy - d.y0, z - d.z0, x - d.x0]) for yy in (y + 1, y + 2, y + 3) if d.inside(x, yy, z)]
        wet = [i for i in over[:2] if t.kind[i] == WATER]
        if wet:
            add("hole", x, z, y, "under water")
        else:
            hit = [i for i in over if t.kind[i] != OPEN]
            if hit:
                add("head", x, z, y, d.base[hit[0]])
        if d.inside(x, y - 1, z) and t.kind[int(d.bl[y - 1 - d.y0, z - d.z0, x - d.x0])] in (OPEN, WATER):
            add("hole", x, z, y, "nothing under it")
        # the material
        cl = int(t.cls[blk])
        if cl == 2:
            add("patch", x, z, y, "sand")
        nb = []
        for di, (dx, dz) in enumerate(FACE_VEC):
            q = (x + dx, z + dz)
            if path[q[1] - P.Z0, q[0] - P.X0] and cells.get(q) is not None:
                nb.append((di, q, cells[q]))
        if len(nb) >= 4 and cl != 2 and all(int(t.cls[n[2][3]]) != cl for n in nb):
            add("patch", x, z, y, "%s amid %s" % (d.base[blk], "/".join(sorted(set(CLASS_NAMES[int(t.cls[n[2][3]])]
                                                                             for n in nb)))))
        # a pit
        if len(nb) >= 2:
            me = heights(c, 0, False)[0] if k != STAIR else 2 * y + 1
            if all(max(heights(n[2], 0, False)) - me >= 2 and n[2][1] != STAIR for n in nb):
                add("hole", x, z, y, "a pit a block deep")
        # steps between path cells (and to the roads a path meets)
        for di, (dx, dz) in enumerate(FACE_VEC):
            q = (x + dx, z + dz)
            if not way[q[1] - P.Z0, q[0] - P.X0] or cells.get(q) is None:
                continue
            o = cells[q]
            s = step(c, o, di)
            hi_x, hi_z, hi_y = (x, z, y) if o[0] <= y else (q[0], q[1], o[0])
            if s >= 4:
                add("cliff", hi_x, hi_z, hi_y, "%d half blocks to %d %d" % (s, *(q if hi_x == x and hi_z == z else (x, z))))
            elif s >= 2:
                add("jump", hi_x, hi_z, hi_y, "a block to %d %d" % (q if hi_x == x and hi_z == z else (x, z)))
        # across the way: a neighbour within thirty degrees of square to the way's run
        a = float(ang[iz, ix])
        tx, tz = math.cos(a), math.sin(a)
        clear = aniso[iz, ix] > 2.5
        across = [(dx, dz) for (dx, dz) in FACE_VEC if abs(dx * tx + dz * tz) < 0.5]
        if clear:
            for (dx, dz) in across:
                q = (x + dx, z + dz)
                if path[q[1] - P.Z0, q[0] - P.X0] and cells.get(q) is not None and abs(cells[q][0] - y) >= 1:
                    add("tilt", x, z, y, "%d beside %d" % (y, cells[q][0]))
        # the stair as a step
        if k == STAIR and f >= 0:
            fx, fz = FACE_VEC[f]
            lo, hi = (x - fx, z - fz), (x + fx, z + fz)
            why = []
            for (qq, entering) in ((lo, False), (hi, True)):
                o = cells.get(qq) if way[qq[1] - P.Z0, qq[0] - P.X0] else None
                if o is not None:
                    hs = heights(o, f, entering)
                else:
                    rise, fall, _, _ = side_ground(d, t, qq[0], qq[1], y)
                    hs = (2 * (y + rise - fall) + 2,)
                if not entering and min(hs) > 2 * y + 1:
                    why.append("its low side is not lower")
                # (a road or street half a block under the stair's top is met in half steps: a path's first row of
                # stairs against a road that falls across it)
                road = o is not None and use[qq[1] - P.Z0, qq[0] - P.X0] in (land.ROAD, land.STREET)
                if entering and max(hs) < 2 * y + (1 if road else 2):
                    why.append("nothing to step up to")
            if aniso[iz, ix] > 4 and abs(fx * tx + fz * tz) < 0.5:
                why.append("faces across the way")
            if why:
                add("stray", x, z, y, "%s stair: %s" % (FACE_NAMES[f], ", ".join(why)))
            for (sx, sz) in ((-fz, fx), (fz, -fx)):
                q = (x + sx, z + sz)
                ql = (q[0] - fx, q[1] - fz)                              # the cell below it, on the stair's low side
                if path[q[1] - P.Z0, q[0] - P.X0] and cells.get(q) is not None and \
                        path[ql[1] - P.Z0, ql[0] - P.X0]:                # (where the path goes on: not its edge)
                    o = cells[q]
                    if not (o[1] == STAIR and o[2] == f and o[0] == y):
                        add("ragged", x, z, y, "%s stair beside %s at %d" % (FACE_NAMES[f], d.base[o[3]], o[0]))
                        break
        # the edges: banks, drops, trenches
        side = {}
        for di, (dx, dz) in enumerate(FACE_VEC):
            q = (x + dx, z + dz)
            iq = (q[1] - P.Z0, q[0] - P.X0)
            if way[iq] or not (0 <= iq[0] < h2.shape[0] and 0 <= iq[1] < h2.shape[1]):
                continue
            if not d.inside(q[0], y, q[1]):
                continue
            rise, fall, face_blk, wet = side_ground(d, t, q[0], q[1], y)
            side[di] = (rise, fall)
            ground = int(d.f["H"][iq]) - y                              # the ground's own rise (not a rock on it)
            if rise >= 3 and t.terrain[face_blk] and ground >= 2:
                add("bank", x, z, y, "%d high (%s)" % (rise, d.base[face_blk]))
            if fall >= 2 and not wet and use[iq] != land.BRIDGE:
                add("drop", x, z, y, "%d down" % fall)
        for axis in ((1, 0), (0, 1)):                                   # walls on both sides, along x or z
            walls = 0
            for sgn in (-1, 1):
                dx, dz = axis[0] * sgn, axis[1] * sgn
                xx, zz2, yy = x, z, y
                for _ in range(5):
                    q = (xx + dx, zz2 + dz)
                    if path[q[1] - P.Z0, q[0] - P.X0] and cells.get(q) is not None:
                        xx, zz2, yy = q[0], q[1], cells[q][0]
                        continue
                    if way[q[1] - P.Z0, q[0] - P.X0]:
                        break
                    rise, _, _, _ = side_ground(d, t, q[0], q[1], yy)
                    if rise >= 2:
                        walls += 1
                    break
            if walls == 2:
                add("trench", x, z, y, "walls on both sides")
                break
    return out


def summary(found):
    by = {}
    for f in found:
        by.setdefault(f["district"], {}).setdefault(f["kind"], 0)
        by[f["district"]][f["kind"]] += 1
    return by


def table(found, file=sys.stdout):
    by = summary(found)
    w = max([len(k) for k in by] + [8])
    print("%-*s %s %6s" % (w, "district", " ".join("%6s" % k for k in KINDS), "all"), file=file)
    tot = {k: 0 for k in KINDS}
    for dname in sorted(by, key=lambda n: -sum(by[n].values())):
        row = by[dname]
        for k in KINDS:
            tot[k] += row.get(k, 0)
        print("%-*s %s %6d" % (w, dname, " ".join("%6d" % row.get(k, 0) for k in KINDS), sum(row.values())), file=file)
    print("%-*s %s %6d" % (w, "all", " ".join("%6d" % tot[k] for k in KINDS), sum(tot.values())), file=file)


def main(argv):
    import check
    out = argv[0]
    n = int(argv[argv.index("--list") + 1]) if "--list" in argv else 0
    only = argv[argv.index("--only") + 1].split(",") if "--only" in argv else None
    near = tuple(int(v) for v in argv[argv.index("--near") + 1:argv.index("--near") + 4]) if "--near" in argv else None
    d = check.Dump(out)
    found = scan(d, near)
    if only:
        found = [f for f in found if f["kind"] in only]
    table(found)
    if n:
        for k in KINDS:
            fk = [f for f in found if f["kind"] == k]
            if not fk:
                continue
            print("\n%s: %s (%d)" % (k, TEXT[k], len(fk)))
            for f in fk[:n]:
                print("  %5d %4d %5d  %-16s %-16s %s" % (f["x"], f["y"], f["z"], f["way"], f["district"], f["what"]))
    if "--json" in argv:
        with open(argv[argv.index("--json") + 1], "w", encoding="utf-8") as fh:
            json.dump(found, fh, indent=0)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
