"""Trees, rocks and what grows on the ground.

The trees are exsilit's (370 hand-built trees) and the rocks Dannypan's boulder pack: shapes by people who build
them for a living, used under their licences (BUILDS.md beside this file). This module sorts them into kinds, plants
them by zone and sinks the rocks into the ground. A tree is a real tree for the Foraging plugin: wood touching
leaves. Without the packs (assets not fetched) the island is built bare and the log says so.

  lib = flora.Library()            loads and sorts the packs (cached per process)
  flora.rocks(w, g, lib)           outcrops on the mountain and the slopes, erratics, rocks on the rim
  flora.trees(w, g, lib)           the woods, copses, lone trees
  flora.cover(w, g)                grass, ferns, flowers
"""
import glob
import os

import numpy as np
from scipy import ndimage

import math

import noise
import plan as P
from build import turn_state
from land import (XI, ZI, SEED, fbm01, smooth, FREE, ROAD, STREET, PATH, RUINROAD, SITE, WATER, BANK, YARD, FIELD,
                  WALLLINE, BRIDGE)
from plan import X0, Z0, SX, SZ, Y0, SY, SEA
from world import base_name, props_of, canon

S = SEED + 900
TREES_DIR = os.environ.get("MAINISLE_TREES", "/home/user/dl/exsilits-tree-repository/exsilit's tree repository/"
                                             "individual schematics")
ROCKS_DIR = os.environ.get("MAINISLE_ROCKS", "/home/user/dl/huge-boulder-pack-26-2-no-bp-dannypan/"
                                             "Huge Boulder Pack 26.2 (No bp) - Dannypan/Stone")

LEAFY = ("pink_wool", "magenta_wool", "white_wool", "pink_terracotta", "magenta_terracotta", "pink_stained_glass")
# blocks a tree of the pack may carry that have no place on the island: those trees are left out
ODD = {"glowstone", "melon", "carved_pumpkin", "cobweb", "cut_red_sandstone", "red_sandstone_slab", "cobblestone",
       "green_wool", "brown_wool", "orange_terracotta", "white_terracotta", "gray_terracotta", "red_mushroom",
       "green_stained_glass", "green_stained_glass_pane", "yellow_stained_glass", "magenta_stained_glass",
       "spruce_planks", "dark_oak_planks", "dark_oak_stairs", "dark_oak_slab", "acacia_slab", "oak_slab", "cocoa",
       "nether_brick_fence"}
# the rocks' four tones -> the island's rock (nothing that can be mined, see fill.py)
ROCK_TONES = {
    "grey": {"stone": "andesite", "tuff": "tuff", "cyan_terracotta": "cobblestone", "deepslate": "cobbled_deepslate",
             "andesite": "andesite"},
    "dark": {"stone": "tuff", "tuff": "cobbled_deepslate", "cyan_terracotta": "smooth_basalt",
             "deepslate": "blackstone", "andesite": "tuff"},
    "pale": {"stone": "andesite", "tuff": "calcite", "cyan_terracotta": "tuff", "deepslate": "cobblestone",
             "andesite": "andesite"},
}
SOFT = ("air", "short_grass", "tall_grass", "fern", "large_fern", "dandelion", "poppy", "oxeye_daisy", "cornflower",
        "azure_bluet", "allium", "red_tulip", "white_tulip", "pink_tulip", "orange_tulip", "lily_of_the_valley",
        "pink_petals", "dead_bush", "snow", "moss_carpet", "blue_orchid", "sunflower", "lilac", "peony", "rose_bush")


WOODS = ("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "bamboo", "crimson",
         "warped", "pale")


def is_decor(n):
    """What the felling clears along with a tree (Foraging, ForagingListener.isTreeDecor): wooden fences, gates,
    slabs, stairs, trapdoors, buttons, plates, every sign, ladders."""
    if n == "ladder" or "sign" in n:
        return True
    return any(k in n for k in WOODS) and n.endswith(("_fence", "_fence_gate", "_slab", "_stairs", "_trapdoor",
                                                      "_button", "_pressure_plate"))


class Shape:
    """One tree or rock, ready to stamp: its cells relative to the anchor, per quarter turn."""

    def __init__(self, name, ids, palette):
        self.name = name
        self.palette = palette
        self.size = ids.shape
        names = [base_name(s) for s in palette]
        self.names = names
        air = np.array([n == "air" for n in names])
        self.is_wood = np.array([n.endswith(("_wood", "_log")) for n in names])
        self.is_leaf = np.array([n.endswith("_leaves") or n in LEAFY for n in names])
        self.is_twig = np.array([is_decor(n) for n in names])
        solid = ~air[ids]
        ys = np.nonzero(solid.any(axis=(0, 2)))[0]
        wood = self.is_wood[ids]
        if wood.any():
            y0 = int(np.nonzero(wood.any(axis=(0, 2)))[0][0])
            bx, bz = np.nonzero(wood[:, y0, :])
        else:
            y0 = int(ys[0])
            bx, bz = np.nonzero(solid[:, y0, :])
        self.ax, self.az, self.ay = int(round(bx.mean())), int(round(bz.mean())), y0
        self.rots = []
        a = ids
        ax, az = self.ax, self.az
        for r in range(4):
            xs, yy, zs = np.nonzero(~air[a])
            self.rots.append((xs - ax, yy - self.ay, zs - az, a[xs, yy, zs]))
            # next quarter turn: (x, y, z) -> (sz-1-z, y, x)
            ax, az = a.shape[2] - 1 - az, ax
            a = np.flip(np.transpose(a, (2, 1, 0)), axis=0)
        xs, yy, zs, _ = self.rots[0]
        self.height = int(yy.max()) + 1
        self.radius = float(max(np.abs(xs).max(), np.abs(zs).max()))
        cnt = np.bincount(ids.ravel(), minlength=len(palette))
        self.n_leaf = int(cnt[self.is_leaf].sum())
        self.n_wood = int(cnt[self.is_wood].sum())
        leafs = [(int(cnt[i]), names[i]) for i in range(len(names)) if self.is_leaf[i]]
        woods = [(int(cnt[i]), names[i]) for i in range(len(names)) if self.is_wood[i]]
        self.leaf = max(leafs)[1] if leafs else None
        self.wood = max(woods)[1] if woods else None
        self.odd = sorted({n for n in names if n in ODD})
        # trunk cells of the lowest layer: they get roots down to the ground on a slope
        self.feet = [(int(x - self.ax), int(z - self.az)) for x, z in zip(bx.tolist(), bz.tolist())]
        self._ids = {}

    def world_ids(self, w, r, swap=None):
        """Palette of this shape as ids of the world w, turned by r, with blocks swapped (name -> name)."""
        key = (id(w), r, tuple(sorted(swap.items())) if swap else None)
        out = self._ids.get(key)
        if out is None:
            ids = []
            for s in self.palette:
                n = base_name(s)
                if swap and n in swap:
                    p = props_of(s)
                    t = swap[n]
                    if not t.endswith(("_wood", "_log")):
                        p.pop("axis", None)
                    if t.endswith("_leaves"):
                        p = {"persistent": "true", "distance": "1", "waterlogged": "false"}
                    elif n.endswith("_leaves") or n in LEAFY:
                        p = {}
                    s = canon(t, p)
                elif n.endswith("_leaves"):
                    s = canon(n, {"persistent": "true", "distance": "1", "waterlogged": "false"})
                ids.append(w.id(turn_state(s, r)))
            out = self._ids[key] = np.array(ids, dtype=np.uint16)
        return out


class Library:
    _cache = None

    def __new__(cls):
        if Library._cache is None:
            Library._cache = object.__new__(cls)
            Library._cache._load()
        return Library._cache

    def _load(self):
        import assets
        self.trees, self.rocks = {}, {}
        for p in sorted(glob.glob(os.path.join(TREES_DIR, "t*.schematic"))):
            b = assets.load(p)
            b.trim()
            t = Shape(os.path.basename(p)[:4], b.ids, b.palette)
            if not t.odd:
                self.trees[t.name] = t
        for p in sorted(glob.glob(os.path.join(ROCKS_DIR, "Grassy", "*.schem")) +
                        glob.glob(os.path.join(ROCKS_DIR, "Plain", "*.schem"))):
            b = assets.load(p)
            b.trim()
            name = os.path.basename(p)[:-6]
            r = Shape(name, b.ids, b.palette)
            r.grassy = "grassy" in name
            r.klass = name.split("_grassy")[0].split("_plain")[0]           # e.g. large_rock
            self.rocks[name] = r
        self.kinds = self._sort_trees()
        self.rock_sizes = {}
        for r in self.rocks.values():
            self.rock_sizes.setdefault((r.klass, r.grassy), []).append(r)

    def _sort_trees(self):
        kinds = {}
        for t in self.trees.values():
            if t.leaf is None:
                k = "dead"
            elif t.leaf in LEAFY:
                k = "blossom"
            else:
                k = t.leaf.replace("_leaves", "")
            kinds.setdefault(k, []).append(t)
        for v in kinds.values():
            v.sort(key=lambda t: (t.height, t.name))
        return kinds

    def pick(self, kind, rng, lo=0, hi=999):
        pool = [t for t in self.kinds.get(kind, ()) if lo <= t.height <= hi]
        return rng.pick(pool) if pool else None

    def rock(self, klass, rng, grassy=True):
        pool = self.rock_sizes.get((klass, grassy)) or self.rock_sizes.get((klass, not grassy))
        return rng.pick(pool) if pool else None


def soft_ids(w):
    return w.ids(list(SOFT))


def stamp(w, shape, x, y, z, r=0, swap=None, into=None, roots=True, sink_only=False):
    """Put a shape with its anchor at (x, y, z). Writes only into air and soft plants (and, for wood, leaves);
    `into`: more ids that may be replaced (water for rocks in a stream). Returns the number of blocks set."""
    xs, ys, zs, pid = shape.rots[r % 4]
    wx, wy, wz = xs + (x - w.x0), ys + (y - w.y0), zs + (z - w.z0)
    ok = (wx >= 0) & (wx < w.sx) & (wz >= 0) & (wz < w.sz) & (wy >= 0) & (wy < w.sy)
    if not ok.any():
        return 0
    wx, wy, wz, pid = wx[ok], wy[ok], wz[ok], pid[ok]
    ids = shape.world_ids(w, r, swap)[pid]
    here = w.blocks[wy, wz, wx]
    free = np.isin(here, w._soft if into is None else np.concatenate([w._soft, into]))
    wood = shape.is_wood[pid]
    if wood.any():
        free |= wood & np.isin(here, w._leaf_ids())
    near = _guarded(w, wx, wy, wz)
    if near is not None:
        if (near & wood).any():
            return 0                                                    # its wood would join a building's timber
        free &= ~near                                                   # its leaves keep two blocks off
    w.blocks[wy[free], wz[free], wx[free]] = ids[free]
    grew = free & (wood | shape.is_twig[pid])                           # its wood, and the twigs made of fences
    if grew.any():
        grown(w, wx[grew] + w.x0, wy[grew] + w.y0, wz[grew] + w.z0)
    if roots and shape.feet:
        k = r % 4
        for fx, fz in shape.feet:
            for _ in range(k):
                fx, fz = -fz, fx
            cx, cz = x + fx, z + fz
            foot = shape.world_ids(w, r, swap)[int(shape_foot_id(shape))]
            for yy in range(y - 1, y - 9, -1):
                if not w.inside(cx, yy, cz):
                    break
                if int(w.blocks[yy - w.y0, cz - w.z0, cx - w.x0]) not in w._soft_set:
                    break
                w.blocks[yy - w.y0, cz - w.z0, cx - w.x0] = foot
                grown(w, cx, yy, cz)
    return int(free.sum())


def grown(w, xs, ys, zs):
    """Remember wood that belongs to a tree (world coordinates). check.py tells it from a building's timber: only
    a tree's wood may stand in a cluster that leaves touch."""
    a = np.stack([np.atleast_1d(np.asarray(xs)), np.atleast_1d(np.asarray(ys)), np.atleast_1d(np.asarray(zs))], axis=1)
    w.__dict__.setdefault("_treewood", []).append(a.astype(np.int32))


def tree_wood(w):
    """Every cell of tree wood set so far, (n, 3) of x, y, z."""
    parts = getattr(w, "_treewood", None)
    return np.concatenate(parts) if parts else np.zeros((0, 3), np.int32)


def shape_foot_id(shape):
    """Palette index of the trunk's wood (upright)."""
    v = getattr(shape, "_foot", None)
    if v is None:
        best, v = -1, 0
        for i, n in enumerate(shape.names):
            if shape.is_wood[i] and ("axis=y" in shape.palette[i] or "axis" not in shape.palette[i]):
                c = 1 + (n == shape.wood)
                if c > best:
                    best, v = c, i
        shape._foot = v
    return v


def guard(w, reach=2):
    """Remember where a building's timber stands (logs and wood set so far), with `reach` blocks around it: a
    tree's wood never comes that close (it would make the house part of a fellable tree), its leaves neither.
    The same, one block around, for what a falling tree clears along with itself: wooden fences, stairs, slabs,
    trapdoors, signs, ladders (a crown on a board roof would take the roof with it)."""
    lut = np.zeros(len(w.palette), np.uint8)
    for i, s in enumerate(w.palette):
        n = base_name(s)
        if n.endswith(("_log", "_wood", "_stem", "_hyphae")):
            lut[i] = 1
        elif is_decor(n):
            lut[i] = 2
    ys = [iy for iy in range(w.blocks.shape[0]) if lut[w.blocks[iy]].any()]
    if not ys:
        w._nowood = None
        return
    a, b = max(min(ys) - reach, 0), min(max(ys) + reach + 1, w.blocks.shape[0])
    kind = lut[w.blocks[a:b]]
    full = np.ones((3, 3, 3), bool)
    sub = ndimage.binary_dilation(kind == 1, structure=full, iterations=reach)
    sub |= ndimage.binary_dilation(kind == 2, structure=full)
    w._nowood = (a, b, sub)


def _guarded(w, wx, wy, wz):
    g = getattr(w, "_nowood", None)
    if g is None:
        return None
    a, b, sub = g
    ok = (wy >= a) & (wy < b)
    out = np.zeros(wy.shape, bool)
    out[ok] = sub[wy[ok] - a, wz[ok], wx[ok]]
    return out


def guarded_at(w, x, y, z):
    g = getattr(w, "_nowood", None)
    if g is None:
        return False
    a, b, sub = g
    iy = y - w.y0
    return a <= iy < b and bool(sub[iy - a, z - w.z0, x - w.x0])


def prepare(w):
    """What stamping needs to know about the world's palette (call once, and again after new blocks appeared)."""
    w._soft = soft_ids(w)
    w._soft_set = set(int(i) for i in w._soft)
    cache = {}

    def leaf_ids():
        n = len(w.palette)
        if cache.get("n") != n:
            cache["ids"] = np.array([i for i, s in enumerate(w.palette) if base_name(s).endswith("_leaves")],
                                    dtype=np.uint16)
            cache["n"] = n
        return cache["ids"]
    w._leaf_ids = leaf_ids


# ------------------------------------------------------------------------------------------------- garden trees
# The packs have no small fruit trees, and a town garden cannot take a forest oak. These are made here: a short
# trunk, one bough, a crown that is a little lopsided. kind: apple (oak with blossom), pear (birch), cherry, plum.
GARDEN = {
    "apple": ("oak_log", "oak_leaves", "flowering_azalea_leaves", 0.16),
    "pear": ("birch_log", "birch_leaves", "azalea_leaves", 0.10),
    "cherry": ("cherry_log", "cherry_leaves", "cherry_leaves", 0.0),
    "plum": ("dark_oak_log", "dark_oak_leaves", "azalea_leaves", 0.08),
    "bay": ("spruce_log", "azalea_leaves", "flowering_azalea_leaves", 0.10),
}


def small_tree(w, x, y, z, rng, kind="apple", size=1.0):
    """A garden tree with its trunk's foot at (x, y, z). Returns its crown's radius."""
    log, leaf, bloom, share = GARDEN[kind]
    h = rng.int(2, 3) + (1 if size > 1.15 else 0)
    rx = (2.1 + 0.7 * rng.next()) * size
    rz = (2.1 + 0.7 * rng.next()) * size
    ry = (1.7 + 0.5 * rng.next()) * size
    ox, oz = rng.pick([(0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)]) if size >= 1.0 else (0, 0)
    cy = y + h + int(ry) - 1
    seed = rng.int(0, 9999)
    R = int(max(rx, rz)) + 1
    if any(guarded_at(w, x, yy, z) for yy in range(y, cy + 1) if w.inside(x, yy, z)):
        return 0
    for dy in range(-int(ry) - 1, int(ry) + 2):
        for dx in range(-R, R + 1):
            for dz in range(-R, R + 1):
                q = (dx / rx) ** 2 + (dz / rz) ** 2 + (dy / (ry if dy >= 0 else ry * 0.8)) ** 2
                q += 0.42 * (noise.hash01(x + dx, cy + dy, z + dz, seed) - 0.5)
                if q > 1.0:
                    continue
                px, py, pz = x + ox + dx, cy + dy, z + oz + dz
                if not w.inside(px, py, pz) or not w.is_air(px, py, pz) or guarded_at(w, px, py, pz):
                    continue
                name = bloom if noise.hash01(px, py, pz, seed + 5) < share else leaf
                w.set(px, py, pz, name + "[persistent=true]")
    for yy in range(y, cy + 1):
        w.set(x, yy, z, log + "[axis=y]")
        grown(w, x, yy, z)
    if ox or oz:                                                        # the bough that carries the lopsided side
        w.set(x + ox, cy, z + oz, log + ("[axis=x]" if ox else "[axis=z]"))
        grown(w, x + ox, cy, z + oz)
    return max(rx, rz) + 1


# ------------------------------------------------------------------------------------------------- great mushrooms
def cap_cells(kind, r):
    """The cells of a great mushroom's cap round its middle (0, 0, 0 = the cell on the stem's top): a shell one
    block thick, round in plan. Red: a dome whose rim hangs; brown: a low table with its edge a step down."""
    cells = set()
    if r <= 1:
        cells = {(dx, 0, dz) for dx in (-1, 0, 1) for dz in (-1, 0, 1) if not (dx and dz) or kind == "red"}
        if kind == "red":
            cells = {(dx, -1 if dx or dz else 0, dz) for (dx, _, dz) in cells if not (dx and dz)} | {(0, 0, 0)}
        return cells
    lim = r + 0.35
    if kind == "red":
        hc = 1 if r == 2 else int(round(r * 0.75))

        def top(d):
            u = d / (r + 0.5)
            return int(math.floor(hc * math.sqrt(max(0.0, 1.0 - u * u)) + 0.35)) if u < 1 else -9
        for dx in range(-r - 1, r + 2):
            for dz in range(-r - 1, r + 2):
                d = math.hypot(dx, dz)
                if d > lim:
                    continue
                t = top(d)
                out = top(d + 1.0) if d + 1.0 <= lim else None           # the next ring out, or the rim
                low = (t - 1 if r >= 3 else t) if out is None else min(t, out + 1)
                for yy in range(low, t + 1):
                    cells.add((dx, yy, dz))
    else:
        for dx in range(-r - 1, r + 2):
            for dz in range(-r - 1, r + 2):
                d = math.hypot(dx, dz)
                if d > lim:
                    continue
                cells.add((dx, 1 if d <= r - 0.5 else 0, dz))
                if r >= 4 and d > r - 0.65:                              # an old one's edge droops
                    cells.add((dx, -1, dz))
    return cells


def great_cap(w, x, y, z, kind, h, r, lean=None, foot=True):
    """A great mushroom. (x, y, z): the stem's foot; h: the stem's height; r: the cap's radius (1..4); kind "red"
    (a dome with a hanging rim) or "brown" (a low table); lean: (dx, dz) to bend the stem once on its way up.
    The cap's skin is outside and on top; underneath and inside it shows its pores. An old one stands on a
    swollen foot. Returns the cap's middle."""
    tx, tz = x, z
    cells = cap_cells(kind, r)
    crown = max(dy for (dx, dy, dz) in cells if dx == 0 and dz == 0)
    for k in range(h + crown):
        if lean and h >= 5 and k == (h * 3) // 5:
            w.set(tx, y + k, tz, "mushroom_stem")
            tx, tz = tx + lean[0], tz + lean[1]
        w.set(tx, y + k, tz, "mushroom_stem")
    if foot and h >= 7 and r >= 3:
        for (ax, az) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            if w.is_air(x + ax, y, z + az) or w.name(x + ax, y, z + az) in ("fern", "short_grass", "tall_grass"):
                w.set(x + ax, y, z + az, "mushroom_stem")
    top = y + h
    name = "red_mushroom_block" if kind == "red" else "brown_mushroom_block"
    for (dx, dy, dz) in cells:
        if not w.inside(tx + dx, top + dy, tz + dz):
            continue
        out = {"up": (dx, dy + 1, dz) not in cells, "down": False,
               "east": (dx + 1, dy, dz) not in cells and dx >= 0, "west": (dx - 1, dy, dz) not in cells and dx <= 0,
               "south": (dx, dy, dz + 1) not in cells and dz >= 0, "north": (dx, dy, dz - 1) not in cells and dz <= 0}
        cur = w.name(tx + dx, top + dy, tz + dz)
        if w.is_air(tx + dx, top + dy, tz + dz) or cur.endswith("_leaves") or cur in ("fern", "short_grass"):
            w.set(tx + dx, top + dy, tz + dz, "%s[%s]" % (name, ",".join("%s=%s" % (k, "true" if v else "false")
                                                                         for k, v in sorted(out.items()))))
    return tx, top + crown, tz


# ------------------------------------------------------------------------------------------------- zones
def zones(g):
    """Where what grows: fields in [0, 1] per kind of wood, and the mask where nothing may be planted."""
    from scipy import ndimage
    H = g.Hf
    land = g.main | (g.islet > 0)
    blocked = ~land | (g.water > -900) | np.isin(g.use, (ROAD, STREET, PATH, RUINROAD, SITE, YARD, FIELD, WALLLINE,
                                                         BRIDGE)) | g.beach | g.snow
    town = (g.capital_sd > -22) | (g.harbour_sd > -8)
    blocked |= town
    g.plant_blocked = blocked
    g.built_dist = ndimage.distance_transform_edt(~(np.isin(g.use, (SITE, YARD, WALLLINE)) | town))
    g.road_dist = ndimage.distance_transform_edt(~np.isin(g.use, (ROAD, STREET, PATH, RUINROAD, BRIDGE)))
    n1 = fbm01(XI, ZI, 90, 3, S + 1)
    n2 = fbm01(XI, ZI, 34, 3, S + 2)
    z = {}
    # Whisperwood: the dark spruce wood of the north-west
    ww = smooth(-XI, 120, 170) * smooth(-ZI, 235, 280) * (1 - smooth(H, 120, 150))
    z["whisper"] = np.clip(ww * (0.75 + 0.5 * n2), 0, 1)
    # Eastwood: the timber forest, oak with birch and dark oak
    ew = smooth(XI, 150, 190) * smooth(-ZI, 70, 110) * smooth(ZI, -330, -290)
    z["east"] = np.clip(ew * (0.7 + 0.5 * n2), 0, 1)
    # the mountain's skirt: spruce up to the tree line, thinning
    mt = smooth(g.mountain, 78, 92) * (1 - smooth(H, 122, 150)) * (1 - z["whisper"])
    z["skirt"] = np.clip(mt * (0.45 + 0.7 * n2), 0, 1)
    # the Borderlands: dead wood
    z["dead"] = np.where(g.border & ~g.heath, smooth(g.border_sd, 4, 20) * (0.25 + 0.6 * n2), 0.0)
    # Bloomfield: blossom trees over flower meadows
    bl = smooth(XI, 120, 160) * smooth(-ZI, 300, 330) * (1 - z["east"])
    z["bloom"] = np.clip(bl * (0.35 + 0.5 * n2), 0, 1)
    # the warm hollow south-west of the mountain: jungle
    jx, jz = -338, 78
    z["jungle"] = np.clip((1 - smooth(np.hypot(XI - jx, ZI - jz), 26, 48)) * 1.0, 0, 1)
    # riverside willows
    z["river"] = np.where((g.river_d > 2.5) & (g.river_d < 9), 0.5, 0.0) * (1 - z["whisper"]) * (H < 96)
    # copses and lone trees in the open lowland
    rest = 1 - np.clip(z["whisper"] + z["east"] + z["skirt"] + z["bloom"] + z["jungle"], 0, 1)
    rest = np.where(g.border, 0.0, rest)
    z["copse"] = rest * smooth(n1 * 0.6 + n2 * 0.4, 0.57, 0.66)
    z["lone"] = rest * 0.05
    g.zones = z
    return z


# ------------------------------------------------------------------------------------------------- trees
# zone -> (grid step, [(kind, weight, min height, max height, swap) ...])
RECIPES = {
    "whisper": (5, [("spruce", 7, 14, 40, None), ("spruce", 1.2, 41, 70, None), ("spruce", 2, 6, 13, None),
                    ("dark_oak", 1.0, 8, 30, None)]),
    "east": (5, [("oak", 6, 10, 26, None), ("oak", 1.2, 27, 40, None), ("birch", 2.2, 8, 30, None),
                 ("dark_oak", 1.2, 8, 30, None), ("oak", 1.5, 6, 9, None)]),
    "skirt": (7, [("spruce", 6, 8, 26, None), ("spruce", 1, 27, 42, None), ("birch", 0.8, 8, 20, None)]),
    "dead": (15, [("dead", 1, 4, 30, None)]),
    "bloom": (11, [("blossom", 5, 5, 30, {"pink_wool": "cherry_leaves", "magenta_wool": "cherry_leaves",
                                          "white_wool": "cherry_leaves", "pink_terracotta": "cherry_leaves",
                                          "magenta_terracotta": "cherry_leaves", "pink_stained_glass": "cherry_leaves",
                                          # Robb 2026-12-19: the harbour's "cherry trees" stood on acacia trunks
                                          "acacia_log": "cherry_log", "acacia_wood": "cherry_wood",
                                          "stripped_acacia_log": "stripped_cherry_log",
                                          "stripped_acacia_wood": "stripped_cherry_wood",
                                          "acacia_leaves": "cherry_leaves"}),
                   ("birch", 1.5, 8, 22, None)]),
    "jungle": (6, [("jungle", 5, 6, 40, None)]),
    "river": (12, [("oak", 2, 8, 20, None), ("birch", 1, 8, 20, None)]),
    "copse": (7, [("oak", 6, 9, 24, None), ("birch", 2, 8, 24, None), ("oak", 1, 25, 34, None)]),
    "lone": (9, [("oak", 5, 10, 26, None), ("birch", 1, 8, 22, None)]),
}


def trees(w, g, lib, log=print):
    prepare(w)
    z = g.zones if hasattr(g, "zones") else zones(g)
    x1, z1, x2, z2 = g.window
    placed = []                                   # (x, z, radius)
    grid = {}
    count = {}

    def near(x, zz, r):
        cx, cz = x // 16, zz // 16
        for ax in (cx - 1, cx, cx + 1):
            for az in (cz - 1, cz, cz + 1):
                for (px, pz, pr) in grid.get((ax, az), ()):
                    if (px - x) ** 2 + (pz - zz) ** 2 < ((r + pr) * 0.56) ** 2:
                        return True
        return False

    for zone, (step, recipe) in RECIPES.items():
        dens = z[zone]
        rng = noise.Rng(S + 17 * (1 + list(RECIPES).index(zone)))
        n = 0
        for gz in range(z1 - (z1 % step), z2 + 1, step):
            for gx in range(x1 - (x1 % step), x2 + 1, step):
                x = gx + rng.int(0, step - 1)
                zz = gz + rng.int(0, step - 1)
                if not (x1 + 2 <= x <= x2 - 2 and z1 + 2 <= zz <= z2 - 2):
                    continue
                i, j = zz - Z0, x - X0
                if rng.next() > dens[i, j] or g.plant_blocked[i, j]:
                    continue
                kind, _, lo, hi, swap = rng.weighted([(rc, rc[1]) for rc in recipe])
                t = lib.pick(kind, rng, lo, hi)
                if t is None:
                    continue
                r = min(t.radius, 9.0)
                if g.built_dist[i, j] < t.radius + 2.5 or g.road_dist[i, j] < min(2.0 + t.radius * 0.25, 4.5):
                    continue
                if g.slope[i, j] > 1.6 or near(x, zz, r):
                    continue
                y = int(g.H[i, j]) + 1
                if g.ed[i, j] < 2.5 + r * 0.3:              # not on the very rim: its roots would hang down the cliff
                    rng.int(0, 3)                           # (the draw is spent all the same: the woods stay as they are)
                    continue
                stamp(w, t, x, y, zz, rng.int(0, 3), swap)
                grid.setdefault((x // 16, zz // 16), []).append((x, zz, r))
                placed.append((x, y, zz, t.name, zone))
                n += 1
        count[zone] = n
    g.trees = placed
    log("trees: %s" % ", ".join("%s %d" % kv for kv in count.items()))
    return placed


# ------------------------------------------------------------------------------------------------- rocks
def browse(w, g, log=print):
    """No branch hangs into a road and no root lies on it: four cells stay clear over roads and streets, three
    over paths (a rider's and a walker's head room)."""
    import land
    h2, use = g.h2, g.use
    zs, xs = np.nonzero((h2 >= 0) & (use != land.BRIDGE))
    wx, wz = xs + P.X0 - w.x0, zs + P.Z0 - w.z0
    ok = (wx >= 0) & (wx < w.sx) & (wz >= 0) & (wz < w.sz)
    zs, xs, wx, wz = zs[ok], xs[ok], wx[ok], wz[ok]
    base = h2[zs, xs] // 2 + 1 + (h2[zs, xs] & 1) - w.y0
    need = np.where(np.isin(use[zs, xs], (land.ROAD, land.STREET)), 4, 3)
    if not len(need):                                                   # (a window with no way in it)
        log("roads: 0 cells of branch and root cut out of their head room")
        return
    lut = np.zeros(len(w.palette), bool)
    for i, s in enumerate(w.palette):
        lut[i] = base_name(s).endswith("_leaves")
    grew = np.zeros((int(need.max()) + 1, w.sz, w.sx), bool)             # tree wood in the head room, by height
    t = tree_wood(w)
    floor = np.full((w.sz, w.sx), 10 ** 6, np.int64)
    floor[wz, wx] = base
    if len(t):
        tx, ty, tz = t[:, 0] - w.x0, t[:, 1] - w.y0, t[:, 2] - w.z0
        inside = (tx >= 0) & (tx < w.sx) & (tz >= 0) & (tz < w.sz)          # (a window's edge: a crown beyond it)
        tx, ty, tz = tx[inside], ty[inside], tz[inside]
        k = ty - floor[tz, tx]
        hit = (k >= 0) & (k < grew.shape[0])
        grew[k[hit], tz[hit], tx[hit]] = True
    cut = 0
    for k in range(int(need.max())):
        sel = k < need
        yy, zz, xx = base[sel] + k, wz[sel], wx[sel]
        hit = lut[w.blocks[yy, zz, xx]] | grew[k, zz, xx]
        w.blocks[yy[hit], zz[hit], xx[hit]] = 0
        cut += int(hit.sum())
    log("roads: %d cells of branch and root cut out of their head room" % cut)


def rocks(w, g, lib, log=print):
    """Outcrops and boulders. A rock is sunk into the ground so it grows out of it."""
    prepare(w)
    if not hasattr(g, "zones"):
        zones(g)
    x1, z1, x2, z2 = g.window
    H = g.H
    n_mid = fbm01(XI, ZI, 30, 3, S + 40)
    alpine = smooth(g.Hf, 86, 120) * (1 - smooth(g.Hf, 176, 196))
    steep = smooth(g.slope, 0.7, 1.4)
    town = (g.capital_sd > -14) | (g.harbour_sd > -6)
    base_block = ~g.land | (g.water > -900) | np.isin(g.use, (ROAD, STREET, RUINROAD, SITE, YARD, FIELD, WALLLINE,
                                                              BRIDGE, PATH)) | town
    # density per class of place
    dens = {
        "crag": np.clip(alpine * (0.25 + 0.6 * steep) * (0.5 + n_mid), 0, 1),           # the mountain's outcrops
        "slope": np.clip(steep * (1 - alpine) * 0.5, 0, 1) * ~g.border,                 # steep ground anywhere
        "erratic": np.where(g.main & ~g.border, smooth(n_mid, 0.6, 0.75) * 0.10, 0.0),   # a few in the meadows
        "waste": np.where(g.border, 0.16 + 0.3 * smooth(n_mid, 0.5, 0.7), 0.0) * np.where(g.heath, 0.45, 1.0),
        "rim": np.where(g.main & (g.ed > 3) & (g.ed < 11), 0.22, 0.0),                   # along the edge
        "islet": np.where(g.islet > 0, 0.5, 0.0),
        # stones at the water's edge of the lakes and rivers (not the bay's beach)
        "shore": np.where(g.main & ~g.border & (g.water < -900) & (ndimage.distance_transform_edt(
            (g.water < -900) | g.bay) < 3.2), 0.34, 0.0),
    }
    sizes = {
        "crag": (9, [("large_rock", 3), ("extra_large_rock", 1.4), ("medium_rock", 3), ("large_boulder", 2),
                     ("extra_large_boulder", 0.6), ("small_rock", 2)], "grey"),
        "slope": (9, [("medium_rock", 3), ("small_rock", 3), ("medium_boulder", 2), ("large_rock", 1),
                      ("small_boulder", 2)], "grey"),
        "erratic": (10, [("tiny_boulder", 3), ("extra_small_boulder", 3), ("small_boulder", 2), ("tiny_rock", 2),
                         ("medium_boulder", 0.6)], "grey"),
        "waste": (11, [("medium_rock", 3), ("small_rock", 3), ("large_rock", 0.8), ("extra_small_rock", 2),
                       ("small_boulder", 2), ("tiny_rock", 2)], "dark"),
        "rim": (12, [("medium_rock", 2), ("small_rock", 3), ("large_rock", 1), ("small_boulder", 2),
                     ("extra_small_rock", 2)], "grey"),
        "islet": (7, [("small_rock", 2), ("medium_rock", 1), ("extra_small_boulder", 2)], "grey"),
        "shore": (7, [("tiny_boulder", 3), ("extra_small_boulder", 3), ("tiny_rock", 2), ("extra_small_rock", 2),
                      ("small_boulder", 1.2)], "grey"),
    }
    placed = []
    grid = {}

    def near(x, zz, r):
        cx, cz = x // 24, zz // 24
        for ax in (cx - 1, cx, cx + 1):
            for az in (cz - 1, cz, cz + 1):
                for (px, pz, pr) in grid.get((ax, az), ()):
                    if (px - x) ** 2 + (pz - zz) ** 2 < ((r + pr) * 0.8) ** 2:
                        return True
        return False

    count = {}
    for zone, (step, recipe, tone) in sizes.items():
        rng = noise.Rng(S + 31 * (3 + list(sizes).index(zone)))
        d = dens[zone]
        n = 0
        for gz in range(z1 - (z1 % step), z2 + 1, step):
            for gx in range(x1 - (x1 % step), x2 + 1, step):
                x = gx + rng.int(0, step - 1)
                zz = gz + rng.int(0, step - 1)
                if not (x1 + 2 <= x <= x2 - 2 and z1 + 2 <= zz <= z2 - 2):
                    continue
                i, j = zz - Z0, x - X0
                if rng.next() > d[i, j] or base_block[i, j]:
                    continue
                klass = rng.weighted(recipe)
                grassy = zone in ("slope", "erratic", "rim", "islet", "shore") or (zone == "crag" and g.Hf[i, j] < 132)
                rk = lib.rock(klass, rng, grassy)
                if rk is None:
                    continue
                rad = rk.radius
                if g.built_dist[i, j] < rad + 3 or g.road_dist[i, j] < rad * 0.6 + 2 or near(x, zz, rad):
                    continue
                if zone != "islet" and g.ed[i, j] < rad + 2:            # no rock hangs over the rim
                    continue
                # the ground under the rock: it sits on the lowest ground of its footprint, and a share deeper
                k = int(max(1, rad * 0.7))
                sub = H[max(i - k, 0):i + k + 1, max(j - k, 0):j + k + 1]
                lo = int(sub.min())
                if int(H[i, j]) - lo > rk.height * 0.6:
                    lo = int(H[i, j]) - int(rk.height * 0.6)
                sink = int(rk.height * rng.range(0.18, 0.38))
                y = lo + 1 - sink
                swap = dict(ROCK_TONES[tone])
                if zone == "waste":
                    swap.update({"grass_block": "coarse_dirt", "short_grass": "air", "tall_grass": "air",
                                 "sunflower": "air", "dandelion": "air", "azure_bluet": "air", "oxeye_daisy": "air",
                                 "poppy": "air", "cornflower": "air"})
                else:
                    swap.update({"sunflower": "air"})
                stamp(w, rk, x, y, zz, rng.int(0, 3), swap, roots=False)
                grid.setdefault((x // 24, zz // 24), []).append((x, zz, rad))
                placed.append((x, y, zz, rk.name, zone))
                n += 1
        count[zone] = n
    g.rocks = placed
    # a rock is no place for a tree: block the cells
    for (x, y, zz, name, zone) in placed:
        rk = lib.rocks[name]
        r = int(rk.radius * 0.8)
        g.plant_blocked[max(zz - r - Z0, 0):zz + r + 1 - Z0, max(x - r - X0, 0):x + r + 1 - X0] = True
    log("rocks: %s" % ", ".join("%s %d" % kv for kv in count.items()))
    return placed


# ------------------------------------------------------------------------------------------------- the water's edge
def shore(w, g, log=print):
    """The water's edge of the lakes and rivers: lily pads in drifts off the banks of the lakes, small dripleaf
    standing in the shallows, fern and long grass on the bank. Nothing in the bay (salt), nothing behind the Long
    Watch, nothing at a fall or under a bridge. (No seagrass, no reeds of sugar cane: see the block rules.)"""
    prepare(w)
    sl = g.wsl
    b = w.blocks
    H, water, use = g.H[sl], g.water[sl], g.use[sl]
    xi, zi = XI[sl], ZI[sl]
    zz, xx = np.indices(H.shape)
    fresh_all = (g.water > -900) & ~g.bay
    was = np.where(g.water > -900, g.water, 9999)
    calm = (ndimage.minimum_filter(was, size=7, mode="nearest") == ndimage.maximum_filter(g.water, size=7,
                                                                                         mode="nearest"))[sl]
    off = ndimage.distance_transform_edt(g.water > -900)[sl]              # a water cell's distance to the bank
    out = ndimage.distance_transform_edt(~fresh_all)[sl]                  # a dry cell's distance to fresh water
    fresh = fresh_all[sl] & (use == WATER) & calm & ~g.border[sl]
    lake = np.zeros(H.shape, dtype=bool)
    high = np.zeros(H.shape, dtype=bool)
    for (lx, lz, lr, ly) in (P.TARN, P.MERE, P.SPRING):
        m = np.hypot(xi - lx, zi - lz) < lr + 3
        lake |= m
        if ly > 100:
            high |= m
    air = w.id("air")
    top_y = np.clip(water + 1 - Y0, 0, w.sy - 2)
    clear = (b[top_y, zz, xx] == air) & (b[top_y + 1, zz, xx] == air) & (b[np.clip(water - Y0, 0, w.sy - 1), zz, xx]
                                                                         == w.id("water"))
    n1 = fbm01(xi, zi, 9, 2, S + 120)
    n2 = fbm01(xi, zi, 6, 2, S + 122)
    r = noise.hash01(xi, 3, zi, S + 121)
    r2 = noise.hash01(xi, 4, zi, S + 123)
    count = {}

    # lily pads: drifts a little off the bank, thinning outward; a few only on the Tarn
    pads = fresh & lake & clear & (off >= 1.5) & (off <= 6) & (n1 > 0.55) & (r < np.where(high, 0.16, 0.5) - 0.05 * off)
    b[top_y[pads], zz[pads], xx[pads]] = w.id("lily_pad")
    count["lily pads"] = int(pads.sum())

    # small dripleaf: clumps standing in the one-deep rim, on clay
    rim = fresh & clear & ~high & ~pads & (water - H == 1) & (off < 1.6) & (n2 > 0.6) & (r2 < 0.55) & (water < 100)
    clay = w.id("clay")
    faces = ("north", "east", "south", "west")
    for z_, x_ in zip(*np.nonzero(rim)):
        f = faces[int(r[z_, x_] * 4) % 4]
        y = int(water[z_, x_])
        b[H[z_, x_] - Y0, z_, x_] = clay
        b[y - Y0, z_, x_] = w.id("small_dripleaf[facing=%s,half=lower,waterlogged=true]" % f)
        b[y + 1 - Y0, z_, x_] = w.id("small_dripleaf[facing=%s,half=upper,waterlogged=false]" % f)
    count["dripleaf"] = int(rim.sum())

    # the bank: fern and long grass in tufts where the ground can carry them
    soil_ids = [w.id(n) for n in ("grass_block", "coarse_dirt", "mud", "moss_block", "podzol", "rooted_dirt", "dirt")]
    plant_ids = [w.id(n) for n in ("large_fern[half=lower]", "large_fern[half=upper]", "tall_grass[half=lower]",
                                   "tall_grass[half=upper]", "fern", "short_grass")]
    soil = np.zeros(len(w.palette), dtype=bool)
    soil[soil_ids] = True
    gy = np.clip(H - Y0, 0, w.sy - 3)
    bank = (g.land[sl] & (water < -900) & np.isin(use, (FREE, BANK)) & ~g.border[sl] & ~g.snow[sl] & (out < 2.9)
            & soil[b[gy, zz, xx]] & (b[gy + 1, zz, xx] == air) & (b[gy + 2, zz, xx] == air))
    tuft = bank & (n2 > 0.44) & (r < 0.62)
    kind = r2
    two = tuft & (kind < 0.42)
    fern = tuft & (kind < 0.2)
    lo = np.where(fern, w.id("large_fern[half=lower]"), w.id("tall_grass[half=lower]"))
    hi = np.where(fern, w.id("large_fern[half=upper]"), w.id("tall_grass[half=upper]"))
    b[gy[two] + 1, zz[two], xx[two]] = lo[two]
    b[gy[two] + 2, zz[two], xx[two]] = hi[two]
    one = tuft & ~two
    ids = np.where(kind < 0.7, w.id("fern"), w.id("short_grass"))
    b[gy[one] + 1, zz[one], xx[one]] = ids[one]
    count["tufts on the bank"] = int(tuft.sum())
    log("shore: %s" % ", ".join("%d %s" % (v, k) for k, v in count.items()))


# ------------------------------------------------------------------------------------------------- ground cover
def cover(w, g, log=print):
    """Grass, ferns and flowers on the top grass blocks that are still bare. Drifts, not sprinkles."""
    prepare(w)
    sl = g.wsl
    b = w.blocks
    sy = w.sy
    grass = w.id("grass_block")
    podzol, moss = w.id("podzol"), w.id("moss_block")
    # the real top of every column (rocks and trees have changed it)
    solid = b != 0
    top = sy - 1 - np.argmax(solid[::-1], axis=0)
    zz, xx = np.indices(top.shape)
    top_id = b[top, zz, xx]
    xi, zi = XI[sl], ZI[sl]
    can = (top_id == grass) & (top < sy - 2) & ~g.snow[sl]
    n_a = fbm01(xi, zi, 9, 3, S + 60)
    n_b = fbm01(xi, zi, 22, 3, S + 61)
    n_c = fbm01(xi, zi, 5, 2, S + 62)
    r = noise.hash01(xi, 5, zi, S + 63)
    z = g.zones
    forest = np.clip(z["whisper"] + z["east"] + z["skirt"] + z["jungle"], 0, 1)[sl]
    bloom = z["bloom"][sl] > 0.05
    mead = np.zeros(xi.shape, dtype=bool)                # the painted flower meadows (plan.HABITATS): thick with flowers
    for (kind, name, hx, hz, hr) in P.HABITATS:
        if kind == "flower" and name != "bloomfield":
            mead |= np.hypot(xi - hx, zi - hz) <= hr - 3
    heath = g.heath[sl]
    border = g.border[sl] & ~heath
    place = np.zeros(top.shape, dtype=np.uint16)
    tall = np.zeros(top.shape, dtype=np.uint16)          # the upper half of a two-block plant

    def put(mask, state):
        place[mask & can & (place == 0)] = w.id(state)

    def put2(mask, name):
        m = mask & can & (place == 0)
        place[m] = w.id("%s[half=lower]" % name)
        tall[m] = w.id("%s[half=upper]" % name)

    # flowers in drifts: each kind has its own patches
    kinds = [("poppy", 71, 0.80), ("dandelion", 72, 0.80), ("oxeye_daisy", 73, 0.80), ("cornflower", 74, 0.81),
             ("azure_bluet", 75, 0.81), ("allium", 76, 0.83)]
    for name, seed, lim in kinds:
        patch = fbm01(xi, zi, 16, 2, S + seed)
        put((patch > (lim - 0.10 * bloom - 0.13 * mead)) & (r < 0.34 + 0.25 * bloom + 0.2 * mead) & ~border & ~heath &
            (forest < 0.3), name)
    for name, seed in (("pink_tulip", 81), ("white_tulip", 82), ("red_tulip", 83), ("orange_tulip", 84),
                       ("lily_of_the_valley", 85)):
        patch = fbm01(xi, zi, 13, 2, S + seed)
        put(bloom & (patch > 0.70) & (r < 0.5), name)
    put2(bloom & (fbm01(xi, zi, 14, 2, S + 86) > 0.74) & (r < 0.2), "peony")
    put2(bloom & (fbm01(xi, zi, 14, 2, S + 87) > 0.74) & (r < 0.2), "lilac")
    # ferns in the woods, grass in the open: thick in places, bare in others
    put2((forest > 0.3) & (n_a > 0.62) & (r < 0.25), "large_fern")
    put((forest > 0.3) & (n_a > 0.5) & (r < 0.34), "fern")
    put2(~border & (n_a > 0.66) & (n_c > 0.5) & (r < 0.22), "tall_grass")
    put(~border & (n_a > 0.46) & (r < 0.30 + 0.2 * (n_b > 0.55)), "short_grass")
    put(~border & (r < 0.035), "short_grass")
    put(border & (r < 0.05), "dead_bush")
    # the reach: wind-shorn heath, low and thin, nothing in bloom
    put(heath & (n_a > 0.58) & (r > 0.93), "fern")
    put(heath & (r < 0.03), "dead_bush")
    put(border & (n_a > 0.6) & (r > 0.9), "short_grass")
    ii, jj = np.nonzero(place)
    b[top[ii, jj] + 1, ii, jj] = place[ii, jj]
    ii, jj = np.nonzero(tall)
    b[top[ii, jj] + 2, ii, jj] = tall[ii, jj]
    log("ground cover: %d plants" % int((place != 0).sum()))


def floor(w, g):
    """The woods' floor before anything is planted: podzol, rooted and coarse dirt, moss. (Changes the top block.)"""
    sl = g.wsl
    z = g.zones if hasattr(g, "zones") else zones(g)
    b = w.blocks
    H = g.H[sl]
    zz, xx = np.indices(H.shape)
    xi, zi = XI[sl], ZI[sl]
    grass = w.id("grass_block")
    is_grass = b[H - Y0, zz, xx] == grass
    n_a = fbm01(xi, zi, 7, 3, S + 90)
    # patches, not salt and pepper: a small noise with a little dither decides
    r = np.clip((noise.value(xi, zi, 2.9, S + 91) - 0.16) / 0.68 * 0.84 + noise.hash01(xi, 9, zi, S + 91) * 0.16, 0, 0.999)
    dark = np.clip(z["whisper"], 0, 1)[sl]
    wood = np.clip(z["east"] + z["skirt"] + z["jungle"], 0, 1)[sl]

    def put(mask, name):
        m = mask & is_grass
        b[H[m] - Y0, zz[m], xx[m]] = w.id(name)

    put((dark > 0.3) & (n_a > 0.42) & (r < 0.75), "podzol")
    put((dark > 0.3) & (n_a < 0.3) & (r < 0.5), "coarse_dirt")
    put((dark > 0.3) & (n_a > 0.68) & (r < 0.5), "moss_block")
    put((wood > 0.3) & (n_a > 0.58) & (r < 0.5), "podzol")
    put((wood > 0.3) & (n_a < 0.26) & (r < 0.45), "coarse_dirt")
    put((wood > 0.3) & (n_a > 0.5) & (n_a < 0.56), "rooted_dirt")
    put((z["jungle"][sl] > 0.3) & (n_a > 0.45) & (r < 0.6), "moss_block")
