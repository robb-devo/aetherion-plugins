"""The seven forests (step 4): their trees, floors, rocks and the small things between the trees.

  forests.grow(w, g, log)     after the sites: the Old Heart, then everything that grows

Order: the Old Heart (heart.py) first; the forests' floors; rocks, fallen logs and great mushrooms (all of it
building timber for the guard, so no tree's wood comes within two blocks); the trees forest by forest (a thin forest
filled in); the head room over the ways; every crown settled again (what browsing cut loose comes off); bamboo, leaf
bushes and plants; the gates held against crown climbing (`hold_gates`); the crowns the plugin's canopy walk would not
finish trimmed (`cap_crowns`); last the fell lanes of every tree for the counts in isle.json (`marks.trees`,
`marks.forests`).

Every tree a player can fell passes the fell as the plugin does it (`gen.fit` on the shape, `fell.py` again in the
world): at most 96 logs and none beside another tree's wood, the axe's search takes it whole from any log a player can
hit, its whole crown falls with it. Pack trees (exsilit) are trimmed to the fell's reach and tested the same way.
Nothing that grows is planted: no saplings, vines, cocoa, berries, small mushrooms, cactus, sugar cane or propagules;
bamboo stands fully grown (stage 1).
"""
import math

import numpy as np
from scipy import ndimage

import fell
import flora
import gen
import land
import noise
import plan as P
from land import (X0, Z0, XI, ZI, ROAD, STREET, PATH, RUINROAD, SITE, YARD, FIELD, WALLLINE, BRIDGE, fbm01,
                  smooth)
from world import base_name

S = land.SEED + 4100
WAYS = (ROAD, STREET, PATH, RUINROAD, BRIDGE)
BUILT = (SITE, YARD, FIELD, WALLLINE)

# forest -> how it is planted: grid step, density, the trees [(source, kind, weight, titan)], the rocks' tone
RECIPES = {
    "elderwood": dict(step=4, dens=0.8, rocks="grey",
                      trees=[("pack", "oak", 2.6, False), ("gen", "oak", 2.4, False), ("pack", "birch", 1.2, False),
                             ("gen", "birch", 1.4, False), ("pack", "oak", 0.08, True), ("gen", "oak", 0.2, True),
                             ("pack", "birch", 0.06, True), ("gen", "birch", 0.06, True)]),
    "frostpine": dict(step=4, dens=0.86, rocks="snow",
                      trees=[("pack", "spruce", 8.0, False), ("pack", "spruce", 0.95, True)]),
    "crown": dict(step=4, dens=0.88, rocks="moss",
                  trees=[("gen", "jungle", 6.0, False), ("gen", "jungle", 0.9, True)]),
    "sunscar": dict(step=5, dens=0.86, near=0.46, glade=0.5, rocks="mesa",
                    trees=[("gen", "acacia", 6.0, False), ("gen", "acacia", 1.5, True)]),
    "gloamwood": dict(step=3, dens=1.0, near=0.36, glade=0.1, rocks="dark", least=84,
                      trees=[("gen", "dark_oak", 6.0, False), ("gen", "dark_oak", 0.55, True),
                             ("pack", "dark_oak", 0.2, True)]),
    "brinefall": dict(step=3, dens=0.95, near=0.44, glade=0.3, rocks="moss", least=76,
                      trees=[("gen", "mangrove", 6.0, False), ("gen", "mangrove", 1.9, True)]),
    "blossom": dict(step=3, dens=0.9, near=0.44, glade=0.4, rocks="pale", least=74,
                    trees=[("gen", "cherry", 6.0, False), ("gen", "cherry", 2.8, True)]),
}
CODE = {k: P.FORESTS[k]["code"] for k in RECIPES}
NAME_OF = {v: k for k, v in CODE.items()}

PLANTS = ("short_grass", "tall_grass", "fern", "large_fern", "dandelion", "poppy", "oxeye_daisy", "cornflower",
          "azure_bluet", "allium", "sunflower", "blue_orchid", "lily_of_the_valley")
TONES = dict(flora.ROCK_TONES)
TONES["snow"] = dict(flora.ROCK_TONES["grey"], grass_block="snow_block", **{p: "air" for p in PLANTS})
TONES["moss"] = {"stone": "andesite", "tuff": "tuff", "cyan_terracotta": "mossy_cobblestone",
                 "deepslate": "cobbled_deepslate", "andesite": "andesite", "grass_block": "moss_block",
                 "sunflower": "air"}
TONES["mesa"] = dict({"stone": "terracotta", "tuff": "brown_terracotta", "cyan_terracotta": "red_terracotta",
                      "deepslate": "brown_terracotta", "andesite": "orange_terracotta", "grass_block": "coarse_dirt"},
                     **{p: "air" for p in PLANTS})
TONES["pale"] = dict(flora.ROCK_TONES["pale"], sunflower="air")
TONES["grey"] = dict(flora.ROCK_TONES["grey"], sunflower="air")
TONES["dark"] = dict(flora.ROCK_TONES["dark"], grass_block="moss_block", sunflower="air")

# the rocks per forest: grid step, density, [(class, weight)]
ROCKS = {
    "elderwood": (12, 0.20, [("tiny_boulder", 3), ("extra_small_boulder", 2), ("small_rock", 3), ("medium_rock", 2),
                             ("tiny_rock", 2), ("small_boulder", 0.5)]),
    "frostpine": (10, 0.34, [("medium_rock", 3), ("small_rock", 3), ("large_rock", 1.4), ("small_boulder", 1.2),
                             ("extra_small_boulder", 2), ("tiny_boulder", 2)]),
    "crown": (11, 0.28, [("tiny_boulder", 3), ("extra_small_boulder", 2), ("small_rock", 2), ("medium_rock", 1.5)]),
    "sunscar": (10, 0.36, [("medium_rock", 3), ("small_rock", 3), ("large_rock", 1.2), ("tiny_rock", 2),
                           ("extra_small_boulder", 1.5), ("small_boulder", 0.8)]),
    "gloamwood": (12, 0.16, [("medium_rock", 2), ("small_rock", 3), ("tiny_boulder", 2), ("extra_small_boulder", 1.5),
                             ("large_rock", 0.6)]),
    "brinefall": (10, 0.3, [("tiny_boulder", 3), ("small_rock", 2), ("tiny_rock", 2)]),
    "blossom": (10, 0.3, [("tiny_boulder", 3), ("small_rock", 2), ("extra_small_boulder", 1.5), ("tiny_rock", 2)]),
}
FALLEN = {"elderwood": ("oak", 9), "frostpine": ("spruce", 8), "crown": ("jungle", 6), "sunscar": ("acacia", 5),
          "gloamwood": ("dark_oak", 5), "brinefall": ("mangrove", 4), "blossom": ("cherry", 5)}


# ------------------------------------------------------------------------------------------------- the driver
def grow(w, g, log=print):
    import heart
    lib = library(log)
    flora.prepare(w)
    keep = keep_out(w, g)
    heart.build(w, g, keep, log)
    floor(w, g)
    flora.prepare(w)
    rocks(w, g, lib, keep, log)
    fallen(w, g, keep, log)
    caps(w, g, keep, log)
    flora.guard(w)                                       # building timber, the Heart, fallen logs, mushroom stems
    trees = plant(w, g, lib, keep, log)
    flora.browse(w, g, log)
    clear_boxes(w, keep["boxes"], log)
    settle(w, trees, log)
    bamboo(w, g, keep, trees, log)
    bushes(w, g, keep, log)
    cover(w, g, log)
    if tuple(g.window) == (P.X0, P.Z0, P.X0 + P.SX - 1, P.Z0 + P.SZ - 1):
        trees = hold_gates(w, g, trees, log)
    else:
        log("a window: the gates' walk is not held here (it needs the whole isle)")
    cap_crowns(w, trees, log)
    count(w, g, trees, log)


# ------------------------------------------------------------------------------------------------- the trees
def library(log=print):
    """Every tree that may be planted, by (kind, titan): exsilit's that pass the fell, and the generated ones."""
    pack = flora.Library()
    out = {}
    bad = 0
    for kind in ("oak", "birch", "spruce", "dark_oak"):
        for sh in pack.kinds.get(kind, ()):
            fit = gen.settled(sh)
            if fit is None:
                bad += 1
                continue
            out.setdefault(("pack", kind, fit.titan), []).append(fit)
    made = gen.library(n=24, titans=10)
    for kind, shapes in made.items():
        for sh in shapes:
            out.setdefault(("gen", kind, sh.titan), []).append(sh)
    log("trees to plant: %s (%d pack trees left out: too big for the fell)" % (
        ", ".join("%s %s%s %d" % (s, k, " Titan" if t else "", len(v)) for (s, k, t), v in sorted(out.items())), bad))
    return out


# the way up to a gate kept free of trunks: (blocks of road before the gate, clear radius); the Ranger's Gate is
# the first thing the Vale road shows, so its stretch is longer (Elderwood has trees to spare)
SIGHT = {"rangers_gate": (48.0, 11.0)}


def keep_out(w, g):
    """Where no tree, rock or bush may stand: the ways and what is built, plots, stages, gates, the lift, vents and
    updraft shafts, the landing and the return pad. Returns a 2-D mask (trunks) and 3-D boxes (no wood, no leaves)."""
    m = np.isin(g.use, WAYS + BUILT) | (g.water > -900) | ~g.land
    boxes = []

    def disk(x, z, r):
        i0, i1 = int(z - r - Z0), int(z + r - Z0) + 1
        j0, j1 = int(x - r - X0), int(x + r - X0) + 1
        sub = (XI[i0:i1, j0:j1] - x) ** 2 + (ZI[i0:i1, j0:j1] - z) ** 2 <= r * r
        m[i0:i1, j0:j1] |= sub

    import sites
    for name, p in sites.PLOTS.items():                    # the plot itself (built_dist keeps trunks off its houses)
        disk(p["at"][0], p["at"][1], p["r"] + 1.5)
    marks = w.marks
    for key, st in (marks.get("stages") or {}).items():
        x, y, z = st[0], st[1], st[2]
        disk(x, z, 6)
        boxes.append((x - 5, y - 1, z - 5, x + 5, y + 5, z + 5))
    for gt in marks.get("gates") or []:
        x1, y1, z1, x2, y2, z2 = gt["box"]
        disk((x1 + x2) / 2.0, (z1 + z2) / 2.0, max(x2 - x1, z2 - z1) / 2.0 + 4)
        boxes.append((x1 - 2, y1 - 1, z1 - 2, x2 + 2, y2 + 3, z2 + 2))
    lift = marks.get("lift")
    if lift:
        x1, y1, z1, x2, y2, z2 = lift["shaft"]
        disk((x1 + x2) / 2.0, (z1 + z2) / 2.0, 7)
        boxes.append((x1 - 3, y1 - 1, z1 - 3, x2 + 3, y2 + 4, z2 + 3))
    for v in marks.get("vents") or []:
        disk(v["x"], v["z"], 5)
    for u in P.UPDRAFTS:            # the ride (Traversal): up the shaft over the vent, then a glide at the top's height
        (bx, bz), (tx, tz) = u["base"], u["top"]
        y0 = int(g.H[int(bz - Z0), int(bx - X0)])
        ty = int(g.H[int(tz - Z0), int(tx - X0)]) + 1
        disk(bx, bz, 5)
        disk(tx, tz, 5)
        boxes.append((bx - 3, y0, bz - 3, bx + 3, ty + 5, bz + 3))
        n = int(math.hypot(tx - bx, tz - bz) / 2) + 1
        for k in range(n + 1):
            f = k / float(n)
            cx, cz = bx + (tx - bx) * f, bz + (tz - bz) * f
            boxes.append((cx - 3, ty - 2, cz - 3, cx + 3, ty + 5, cz + 3))
    ld = marks.get("landing")
    if ld:
        x1, y1, z1, x2, y2, z2 = ld["stage"]
        disk((x1 + x2) / 2.0, (z1 + z2) / 2.0, max(x2 - x1, z2 - z1) / 2.0 + 5)
        boxes.append((x1 - 3, y1, z1 - 3, x2 + 3, y1 + 40, z2 + 3))
    lr = marks.get("leap_return")
    if lr:
        x1, y1, z1, x2, y2, z2 = lr["pad"]
        disk((x1 + x2) / 2.0, (z1 + z2) / 2.0, 6)
        boxes.append((x1 - 3, y1, z1 - 3, x2 + 3, y1 + 40, z2 + 3))
    rd = marks.get("root_door")
    if rd:
        disk(rd["x"], rd["z"], 6)
    for lp in getattr(w, "lamps", []):                  # a lamp's light and the prop round it stay clear
        boxes.append((lp["x"] - 1, lp["y"] - 1, lp["z"] - 1, lp["x"] + 1, lp["y"] + 2, lp["z"] + 1))
    # every gate stays in sight: no trunk within 9 of the last 30 blocks of the road up to it (so no crown hangs
    # over that stretch; a kept box would cut the crowns flat along the road instead). Only the way up to a gate:
    # the forest behind it keeps its trees by the road (each forest needs 60 fellable trees near its road)
    for gt in P.GATES:
        gx, gz = gt["at"]
        reach, clear_r = SIGHT.get(gt["id"], (30.0, 9.0))
        for kind, wd, pts in P.ROADS.values():
            for seq in (pts[::-1],):
                if math.hypot(seq[0][0] - gx, seq[0][1] - gz) > 14:
                    continue
                run, k = 0.0, 0
                while k + 1 < len(seq) and run < reach:
                    (x0, z0), (x1, z1) = seq[k], seq[k + 1]
                    seg = math.hypot(x1 - x0, z1 - z0)
                    for q in range(int(seg / 2) + 1):
                        f = min(1.0, q * 2.0 / max(seg, 0.01))
                        cx, cz = x0 + (x1 - x0) * f, z0 + (z1 - z0) * f
                        disk(cx, cz, clear_r)
                    run += seg
                    k += 1
    # the pad's flight comes in from the west over the prow: nothing tall in its last 60 blocks
    lx, lz = P.LANDING[0], P.LANDING[2]
    for k in range(0, 60, 2):
        disk(lx + k, lz, 6)
    g.keep = m
    g.keep_boxes = boxes
    g.built_dist = ndimage.distance_transform_edt(~np.isin(g.use, BUILT))
    g.road_dist = ndimage.distance_transform_edt(~np.isin(g.use, WAYS))
    return dict(mask=m, boxes=boxes)


def _in_boxes(boxes, x, y, z):
    out = np.zeros(np.shape(x), bool)
    for (x1, y1, z1, x2, y2, z2) in boxes:
        out |= (x >= x1) & (x <= x2) & (y >= y1) & (y <= y2) & (z >= z1) & (z <= z2)
    return out


def headroom(w, g):
    """Per column (window cells) the first y that may hold a tree's wood above a way: its walking level + 5."""
    h2, use = g.h2[g.wsl], g.use[g.wsl]
    top = np.where((h2 >= 0) & np.isin(use, WAYS), h2 // 2 + 1 + (h2 & 1) + 5, -10 ** 6)
    return top


def plant(w, g, lib, keep, log=print):
    """The trees, forest by forest, on a jittered grid. A tree is planted whole or not at all: its wood never
    stands in a way's head room, a kept box or within two blocks of building timber, and every log finds room."""
    x1, z1, x2, z2 = g.window
    soft = w._soft
    water = w.id("water")
    room = headroom(w, g)
    placed = []
    grid = {}
    counts = {}

    def near(x, z, r, k):
        cx, cz = x // 16, z // 16
        for ax in (cx - 1, cx, cx + 1):
            for az in (cz - 1, cz, cz + 1):
                for (px, pz, pr) in grid.get((ax, az), ()):
                    if (px - x) ** 2 + (pz - z) ** 2 < ((r + pr) * k) ** 2:
                        return True
        return False

    n_glade = fbm01(XI, ZI, 38, 3, S + 3)
    n_thick = fbm01(XI, ZI, 17, 2, S + 4)
    for key, rc in RECIPES.items():
        code = CODE[key]
        rng = noise.Rng(S + 101 * code)
        step = rc["step"]
        here = (g.forest == code) & g.land
        dens = np.where(here, rc["dens"] * (0.6 + 0.6 * n_thick) *
                        (1 - rc.get("glade", 0.85) * smooth(n_glade, 0.66, 0.78)), 0.0)
        mix = [((s, k, t), wt) for (s, k, wt, t) in rc["trees"] if lib.get((s, k, t))]
        why = {}
        tally = [0, 0]

        def attempt(x, z, which, sh, rot, k_near):
            """One tree at (x, z), or the reason it can't stand there."""
            if not (x1 + 2 <= x <= x2 - 2 and z1 + 2 <= z <= z2 - 2):
                return "window"
            i, j = z - Z0, x - X0
            wet = g.water[i, j] > -900
            if keep["mask"][i, j] and not (wet and key == "brinefall" and g.water[i, j] - g.H[i, j] <= 2 and
                                             not np.isin(g.use[i, j], WAYS + BUILT)):
                return "kept"
            r = min(sh.radius, 9.0)
            big = sh.titan
            if g.built_dist[i, j] < (r + 3.0 if big else min(r, 6.0) + 1.5):
                return "built"
            if g.road_dist[i, j] < (min(2.0 + r * 0.25, 4.5) if big else 2.5):
                return "road"
            if g.slope[i, j] > (1.1 if big else 2.0):
                return "slope"
            if g.ed[i, j] < 2.5 + r * 0.3:
                return "rim"
            if near(x, z, r, k_near):
                return "near"
            y = int(g.H[i, j]) + 1 + getattr(sh, "lift", 0)
            got = put_tree(w, g, sh, x, y, z, rot, room, keep["boxes"], soft, water)
            if isinstance(got, str):
                return got
            grid.setdefault((x // 16, z // 16), []).append((x, z, r))
            got.update(kind=which[1], titan=bool(got["logs"] >= gen.TITAN), forest=key, x=x, z=z, name=sh.name)
            placed.append(got)
            tally[0] += 1
            tally[1] += got["titan"]
            return None

        for gz in range(z1 - (z1 % step), z2 + 1, step):
            for gx in range(x1 - (x1 % step), x2 + 1, step):
                x = gx + rng.int(0, step - 1)
                z = gz + rng.int(0, step - 1)
                pick = rng.next()
                which = rng.weighted(mix)
                sh = rng.pick(lib[which])
                rot = rng.int(0, 3)
                if not (x1 + 2 <= x <= x2 - 2 and z1 + 2 <= z <= z2 - 2):
                    continue
                if pick > dens[z - Z0, x - X0]:
                    continue
                why["tried"] = why.get("tried", 0) + 1
                fail = attempt(x, z, which, sh, rot, rc.get("near", 0.48))
                if fail:
                    why[fail] = why.get(fail, 0) + 1
        # a small forest the grid leaves thin: fill in at random spots, a little closer together
        least = rc.get("least", 0)
        if tally[0] < least:
            ok = here & ~keep["mask"] & (g.road_dist >= 2.5) & (g.built_dist >= 3.0) & (g.slope <= 2.0)
            spots = np.argwhere(ok)
            order = [rng.int(0, len(spots) - 1) for _ in range(min(4 * len(spots), 6000))]
            filled = 0
            for q in order:
                if tally[0] >= least:
                    break
                i, j = spots[q]
                which = rng.weighted(mix)
                sh = rng.pick(lib[which])
                if attempt(int(j + X0), int(i + Z0), which, sh, rng.int(0, 3), rc.get("near", 0.48) * 0.85) is None:
                    filled += 1
            why["infill"] = filled
        counts[key] = tuple(tally)
        log("  %s: %s" % (key, ", ".join("%s %d" % kv for kv in sorted(why.items()))))
    g.trees_planted = placed
    log("trees: %s" % ", ".join("%s %d (%d Titans)" % (k, a, b) for k, (a, b) in counts.items()))
    return placed


_LOGS = {}


def _touches_wood(w, ix, iy, iz):
    """Is any wood (a log, a stem, wood blocks) in the 26 cells round these window cells?"""
    n = len(w.palette)
    got = _LOGS.get(id(w))
    if got is None or got[0] != n:
        lut = np.array([base_name(s).endswith(("_log", "_wood", "_stem", "_hyphae")) for s in w.palette], bool)
        got = _LOGS[id(w)] = (n, lut)
    lut = got[1]
    for dy in (-1, 0, 1):
        for dz in (-1, 0, 1):
            for dx in (-1, 0, 1):
                y, z, x = iy + dy, iz + dz, ix + dx
                ok = (y >= 0) & (y < w.sy) & (z >= 0) & (z < w.sz) & (x >= 0) & (x < w.sx)
                if lut[w.blocks[y[ok], z[ok], x[ok]]].any():
                    return True
    return False


def put_tree(w, g, sh, x, y, z, rot, room, boxes, soft, water):
    """Stamp one tree whole (or nothing): see `plant`. Returns its record: stump, logs, wood and canopy cells."""
    xs, ys, zs, pid = sh.rots[rot % 4]
    ax, ay, az = xs + x, ys + y, zs + z
    wx, wy, wz = ax - w.x0, ay - w.y0, az - w.z0
    if not ((wx >= 0) & (wx < w.sx) & (wz >= 0) & (wz < w.sz) & (wy >= 0) & (wy < w.sy)).all():
        return "window"
    ids = sh.world_ids(w, rot)[pid]
    here = w.blocks[wy, wz, wx]
    wood = sh.is_wood[pid]
    canopy = np.array([n.endswith(gen.CANOPY) for n in sh.names])[pid]
    roots = np.array([n in ("mangrove_roots", "muddy_mangrove_roots") for n in sh.names])[pid]
    # no wood (nor a mangrove's prop roots) in a way's head room or a kept box
    if ((wood | roots) & (ay < room[wz, wx]) & (room[wz, wx] > -10 ** 5)).any():
        return "headroom"
    if _in_boxes(boxes, ax[wood], ay[wood], az[wood]).any():
        return "box"
    free = np.isin(here, soft)
    free |= wood & np.isin(here, w._leaf_ids())
    wet = roots & (here == water)
    free |= wet
    near = flora._guarded(w, wx, wy, wz)
    if near is not None:
        if (near & wood).any():
            return "guard"
        free &= ~near
    # every log finds room: only the foot's lowest layer may sink into the ground
    low = ys <= 1
    if (wood & ~free & ~low).any():
        return "no room"
    # a pack tree's foot down a slope: its trunk goes on to the ground (as the main island's stamp does)
    extra = []
    if getattr(sh, "lift", 0) == 0 and sh.feet:
        k = rot % 4
        for fx, fz in sh.feet:
            for _ in range(k):
                fx, fz = -fz, fx
            cx, cz = x + fx, z + fz
            for yy in range(y - 1, y - 6, -1):
                if not w.inside(cx, yy, cz) or int(w.blocks[yy - w.y0, cz - w.z0, cx - w.x0]) not in w._soft_set:
                    break
                extra.append((cx, yy, cz))
    # no log beside another tree's log (or any wood): the axe would take both as one
    tx, ty, tz = wx[wood], wy[wood], wz[wood]
    if extra:
        e = np.array(extra)
        tx, ty, tz = np.r_[tx, e[:, 0] - w.x0], np.r_[ty, e[:, 1] - w.y0], np.r_[tz, e[:, 2] - w.z0]
    if _touches_wood(w, tx, ty, tz):
        return "touch"
    w.blocks[wy[free], wz[free], wx[free]] = ids[free]
    if wet.any():                                                       # roots standing in water hold it
        for k in np.nonzero(wet & free)[0]:
            s = w.palette[int(ids[k])].replace("waterlogged=false", "waterlogged=true")
            w.blocks[wy[k], wz[k], wx[k]] = w.id(s)
    put = free & wood
    cells = [np.stack([ax[put], ay[put], az[put]], axis=1)]
    was = []
    if extra:
        foot = sh.world_ids(w, rot)[int(flora.shape_foot_id(sh))]
        for (cx, yy, cz) in extra:
            was.append(int(w.blocks[yy - w.y0, cz - w.z0, cx - w.x0]))
            w.blocks[yy - w.y0, cz - w.z0, cx - w.x0] = foot
        cells.append(np.array(extra))
    wood_set = {tuple(int(v) for v in c) for c in np.concatenate(cells).tolist()}

    def undo():
        for (cx, yy, cz), b in zip(extra, was):
            w.blocks[yy - w.y0, cz - w.z0, cx - w.x0] = b
        w.blocks[wy[free], wz[free], wx[free]] = here[free]
    # the plugin's axe, hitting low: a log that only a step down and across joins (a root's end sunk on a slope)
    # would be left standing; such ends turn to rooted dirt (or go), a tree with more of them is not planted
    bad = fell.split(wood_set)
    if bad:
        low = min(c[1] for c in wood_set)
        if len(bad) > 4 or any(c[1] > low + fell.HIT_UP + 2 for c in bad):
            undo()
            return "split"
        for (cx, yy, cz) in bad:
            under = yy <= int(g.H[cz - Z0, cx - X0])
            w.blocks[yy - w.y0, cz - w.z0, cx - w.x0] = w.id("rooted_dirt" if under else "air")
        wood_set -= bad
        if fell.split(wood_set):
            undo()
            return "split"
    wood_cells = np.array(sorted(wood_set))
    flora.grown(w, wood_cells[:, 0], wood_cells[:, 1], wood_cells[:, 2])
    can = free & canopy
    stump = fell.stump(wood_set)
    return dict(stump=[int(v) for v in stump], logs=int(len(wood_cells)), wood=wood_cells,
                canopy=np.stack([ax[can], ay[can], az[can]], axis=1), top=int(ay.max()))


def clear_boxes(w, boxes, log=print):
    """Leaves that grew into a kept box (a stage's room, a gate, the lift, an updraft's shaft and glide) come out."""
    leaf = np.zeros(len(w.palette), bool)
    for i, s in enumerate(w.palette):
        leaf[i] = base_name(s).endswith("_leaves")
    cut = 0
    for (x1, y1, z1, x2, y2, z2) in boxes:
        a = [int(math.floor(x1)) - w.x0, int(y1) - w.y0, int(math.floor(z1)) - w.z0]
        b = [int(math.ceil(x2)) - w.x0 + 1, int(y2) - w.y0 + 1, int(math.ceil(z2)) - w.z0 + 1]
        a = [max(0, v) for v in a]
        b = [min(b[0], w.sx), min(b[1], w.sy), min(b[2], w.sz)]
        if a[0] >= b[0] or a[1] >= b[1] or a[2] >= b[2]:
            continue
        sub = w.blocks[a[1]:b[1], a[2]:b[2], a[0]:b[0]]
        m = leaf[sub]
        cut += int(m.sum())
        sub[m] = 0
    log("kept boxes: %d leaves taken out" % cut)


def cap_crowns(w, trees, log=print):
    """The plugin's canopy walk stops at 384 blocks. Where crowns run together it can stop before a tree's own crown
    is done: what it would leave hanging in the air (no other tree's log near enough to hold it) comes off now."""
    names = [base_name(s) for s in w.palette]
    canl = np.array([fell.is_canopy(n) for n in names], bool)
    air = w.id("air")
    my, mz = 2 * fell.LEAF_UP + 2, 2 * fell.LEAF_ACROSS + 2
    full = np.ones((3, 3, 3), bool)
    cut = trimmed = 0
    held = np.zeros(w.blocks.shape, bool)                  # every tree's wood: what holds a neighbour's leaves
    for t in trees:
        c = t["wood"]
        held[c[:, 1] - w.y0, c[:, 2] - w.z0, c[:, 0] - w.x0] = True
    for t in trees:
        cells = {tuple(int(v) for v in c) for c in t["wood"].tolist()}
        xs, ys, zs = (np.array([c[k] for c in cells]) for k in (0, 1, 2))
        y0, y1 = max(ys.min() - w.y0 - my, 0), min(ys.max() - w.y0 + my + 1, w.sy)
        z0, z1 = max(zs.min() - w.z0 - mz, 0), min(zs.max() - w.z0 + mz + 1, w.sz)
        x0, x1 = max(xs.min() - w.x0 - mz, 0), min(xs.max() - w.x0 + mz + 1, w.sx)
        B = w.blocks[y0:y1, z0:z1, x0:x1]
        CAN = canl[B]
        mine = np.zeros(B.shape, bool)
        mine[ys - w.y0 - y0, zs - w.z0 - z0, xs - w.x0 - x0] = True
        near = ndimage.maximum_filter(mine.view(np.uint8), size=fell.NEAR).astype(bool)
        can = CAN & near
        comp, _ = ndimage.label(can)
        ids = np.unique(comp[ndimage.binary_dilation(mine, structure=full) & can])
        crown = np.isin(comp, ids[ids > 0])
        if int(crown.sum()) <= fell.CANOPY_MAX:
            continue
        felled = fell.canopy(fell.logs_from(cells, fell.stump(cells)), CAN, near,
                             (x0 + w.x0, y0 + w.y0, z0 + w.z0))
        others = ndimage.maximum_filter((held[y0:y1, z0:z1, x0:x1] & ~mine).view(np.uint8),
                                        size=fell.NEAR).astype(bool)
        hang = crown & ~felled & ~others
        if hang.any():
            B[hang] = air
            cut += int(hang.sum())
            trimmed += 1
    log("crowns capped: %d leaves off %d crowns the plugin's canopy walk (384) would not finish" % (cut, trimmed))


def settle(w, trees, log=print):
    """After the head room was cut: what of a crown the fell would no longer reach comes off (as gen.settle does
    on a tree alone, here in the world with its neighbours)."""
    leaf = np.zeros(len(w.palette), bool)
    for i, s in enumerate(w.palette):
        leaf[i] = base_name(s).endswith(gen.CANOPY)
    cut = 0
    for t in trees:
        can = t["canopy"]
        if not len(can):
            continue
        logs = t["wood"]
        mine = {tuple(p) for p in can.tolist()}
        alive = {p for p in mine if leaf[w.blocks[p[1] - w.y0, p[2] - w.z0, p[0] - w.x0]]}
        if len(alive) == len(mine):
            continue
        lx, ly, lz = logs[:, 0], logs[:, 1], logs[:, 2]

        def near(p):
            return bool(((np.maximum(np.abs(lx - p[0]), np.abs(lz - p[2])) <= gen.LEAF_ACROSS) &
                         (np.abs(ly - p[1]) <= gen.LEAF_UP)).any())
        seen = set()
        queue = []
        for (x, y, z) in logs.tolist():
            for dx in (-1, 0, 1):
                for dy in (-1, 0, 1):
                    for dz in (-1, 0, 1):
                        p = (x + dx, y + dy, z + dz)
                        if p in alive and p not in seen:
                            seen.add(p)
                            queue.append(p)
        while queue:
            x, y, z = queue.pop()
            for dx, dy, dz in gen.FACES:
                p = (x + dx, y + dy, z + dz)
                if p in alive and p not in seen and near(p):
                    seen.add(p)
                    queue.append(p)
        for p in alive - seen:
            w.blocks[p[1] - w.y0, p[2] - w.z0, p[0] - w.x0] = 0
            cut += 1
        t["canopy"] = np.array(sorted(seen)) if seen else np.zeros((0, 3), int)
    log("crowns settled: %d leaves cut loose by the head room taken off" % cut)


# ------------------------------------------------------------------------------------------------- the gates hold
class _View:
    """The world as check.walk_floors reads a dump; `climb` False: crowns and trunks are no floor (on the ground)."""
    def __init__(self, w, climb=True):
        import check as C
        self.bl, self.x0, self.y0, self.z0, self.sx, self.sy, self.sz = w.blocks, w.x0, w.y0, w.z0, w.sx, w.sy, w.sz
        self.pal = [s.replace("minecraft:", "") for s in w.palette]
        self.base = [p.split("[")[0] for p in self.pal]
        air = self.lut(lambda b, s: b == "air")
        self.layers = [iy for iy in range(w.sy) if not air[np.unique(w.blocks[iy])].all()]
        self.open = self.lut(lambda b, s: b in C.mc.OPEN or b.endswith("_carpet") or b in ("snow", "rail", "torch"))
        if not climb:
            self.open = self.open | self.lut(lambda b, s: _tree_block(b))

    def lut(self, pred):
        return np.array([bool(pred(b, s)) for b, s in zip(self.base, self.pal)], bool)


def _tree_block(b):
    return b.endswith(("_leaves", "_log", "_wood")) or b in ("mangrove_roots", "muddy_mangrove_roots")


def _walk(F, seeds, blocked, links, parents=False):
    """check._reach, with the step each floor was first reached from (to follow a climb back)."""
    K, sz, sx = F.shape
    seen = np.zeros((K, sz, sx), bool)
    par = {} if parents else None
    q = []
    for (z, x) in seeds:
        if F[0, z, x] > -900 and not blocked[z, x]:
            seen[0, z, x] = True
            q.append((0, z, x))
    head = 0
    while head < len(q):
        k, z, x = q[head]
        head += 1
        h = F[k, z, x]
        for dz, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            nz, nx = z + dz, x + dx
            if not (0 <= nz < sz and 0 <= nx < sx) or blocked[nz, nx]:
                continue
            col = F[:, nz, nx]
            for kn in range(K):
                hn = col[kn]
                if hn < -900 or seen[kn, nz, nx] or hn - h > 1.25 or h - hn > 12.0:
                    continue
                seen[kn, nz, nx] = True
                q.append((kn, nz, nx))
                if parents:
                    par[(kn, nz, nx)] = (k, z, x)
                break
        for nb in links.get((k, z, x), ()):
            if not seen[nb]:
                seen[nb] = True
                q.append(nb)
                if parents:
                    par[nb] = (k, z, x)
    return seen, par


def hold_gates(w, g, trees, log=print, rounds=16):
    """A gate holds a walker on the ground (step 2 sealed every border); over the crowns a climber could hop from
    tree to tree up a cliff and round a gate. Follow every such climb back to where it left the ground and take
    the trees it used away, until no climb gets into a district before its gate."""
    import check as C
    marks = w.marks
    gates = {gt["id"]: gt for gt in marks.get("gates", [])}
    lift = marks.get("lift")
    if len(gates) < 4 or not lift:
        return trees
    code = {k: v["code"] for k, v in P.FORESTS.items()}
    sl = g.wsl
    forest = g.forest[sl]
    part = g.part[sl]
    lx, _, lz = P.LANDING
    seeds = [(int(math.floor(lz)) - w.z0, int(math.floor(lx)) - w.x0)]
    owner = {}
    for n_, t in enumerate(trees):
        for c in np.concatenate([t["wood"], t["canopy"]]).tolist():
            owner[tuple(c)] = n_
    gone = set()
    for rnd in range(rounds):
        F1 = C.walk_floors(_View(w, climb=True))
        F0 = C.walk_floors(_View(w, climb=False))

        def link_for(F):
            def at(z, x, y):
                return int(np.argmin(np.abs(np.where(F[:, z, x] > -900, F[:, z, x], 1e9) - y)))
            a = (int(math.floor(lift["base"][2])) - w.z0, int(math.floor(lift["base"][0])) - w.x0, lift["base"][1])
            b = (int(math.floor(lift["top"][2])) - w.z0, int(math.floor(lift["top"][0])) - w.x0, lift["top"][1])
            ka, kb = at(*a), at(*b)
            return {(ka, a[0], a[1]): [(kb, b[0], b[1])], (kb, b[0], b[1]): [(ka, a[0], a[1])]}
        culprits = set()
        opened = set()
        allowed = {"elderwood"}
        for stage in range(len(C.ORDER)):
            blocked = np.zeros(F1.shape[1:], bool)
            for gid, _ in C.ORDER:
                if gid not in opened:
                    bx1, _, bz1, bx2, _, bz2 = gates[gid]["box"]
                    blocked[max(bz1 - w.z0, 0):bz2 - w.z0 + 1, max(bx1 - w.x0, 0):bx2 - w.x0 + 1] = True
            links1 = link_for(F1) if "ember_lift" in opened else {}
            links0 = link_for(F0) if "ember_lift" in opened else {}
            R0, _ = _walk(F0, seeds, blocked, links0)
            ground = np.where(R0, F0, np.nan)                  # the floors reached on the ground, by height
            R1, par = _walk(F1, seeds, blocked, links1, parents=True)
            bad = np.zeros(F1.shape[1:], bool)
            for k_, c in code.items():
                if k_ not in allowed:
                    bad |= forest == c
            if "summit" not in allowed:
                bad |= part == land.SUMMIT
            done = set()
            for st in map(tuple, np.argwhere(R1 & bad[None])):
                cur, chain = st, []
                while cur is not None and cur not in done:
                    done.add(cur)
                    k, z, x = cur
                    y = int(math.ceil(F1[cur])) - 1
                    b = w.blocks[y - w.y0, z, x] if 0 <= y - w.y0 < w.sy else 0
                    tree_floor = _tree_block(base_name(w.palette[int(b)]))
                    if not tree_floor and (np.abs(ground[:, z, x] - F1[cur]) < 0.01).any():
                        break
                    if tree_floor:
                        chain.append((x + w.x0, y, z + w.z0))
                    cur = par.get(cur)
                for c in chain:
                    if c in owner:
                        culprits.add(owner[c])
            if stage < len(C.ORDER):
                gid, fs = C.ORDER[stage]
                opened.add(gid)
                allowed |= set(fs)
                if gid == "root_arch":
                    allowed.add("summit")
        culprits -= gone
        if not culprits:
            break
        for n_ in culprits:
            _fell_for_good(w, g, trees[n_])
        gone |= culprits
        log("gates: round %d, %d trees carried a climb round a gate and are gone" % (rnd + 1, len(culprits)))
    kept = [t for n_, t in enumerate(trees) if n_ not in gone]
    log("gates: %d trees taken away in all, %d stand" % (len(gone), len(kept)))
    return kept


def _fell_for_good(w, g, t):
    """Take a tree out of the world: its wood and crown go; wood under the ground turns back to earth."""
    air = w.id("air")
    dirt = w.id("dirt")
    for (x, y, z) in t["canopy"].tolist():
        if fell.is_canopy(base_name(w.palette[int(w.blocks[y - w.y0, z - w.z0, x - w.x0])])):
            w.blocks[y - w.y0, z - w.z0, x - w.x0] = air
    for (x, y, z) in t["wood"].tolist():
        if fell.is_log(base_name(w.palette[int(w.blocks[y - w.y0, z - w.z0, x - w.x0])])):
            under = y <= int(g.H[z - Z0, x - X0])
            w.blocks[y - w.y0, z - w.z0, x - w.x0] = dirt if under else air


# ------------------------------------------------------------------------------------------------- the floors
def floor(w, g):
    """The forests' floors under the trees (the top block; fill.py laid the ground of each forest): needles under
    the spruce, leaf mould and moss in the dark wood, mud in the mangroves, petals come later as plants."""
    sl = g.wsl
    b = w.blocks
    H = g.H[sl]
    zz, xx = np.indices(H.shape)
    xi, zi = XI[sl], ZI[sl]
    f = g.forest[sl]
    ok = (H - w.y0 >= 0) & (H - w.y0 < w.sy) & g.land[sl] & (g.water[sl] < -900) & ~np.isin(g.use[sl], WAYS + BUILT)
    Hc = np.clip(H - w.y0, 0, w.sy - 1)
    top = b[Hc, zz, xx]
    soil = np.isin(top, w.ids(["grass_block", "podzol", "coarse_dirt", "moss_block", "rooted_dirt", "dirt"]))
    n_a = fbm01(xi, zi, 7, 3, S + 90)
    r = np.clip((noise.value(xi, zi, 2.9, S + 91) - 0.16) / 0.68 * 0.84 + noise.hash01(xi, 9, zi, S + 91) * 0.16, 0,
                0.999)

    def put(mask, name):
        m = mask & ok & soil
        b[Hc[m], zz[m], xx[m]] = w.id(name)

    fr, el, cr, gl, br, bl, su = (f == CODE[k] for k in ("frostpine", "elderwood", "crown", "gloamwood", "brinefall",
                                                         "blossom", "sunscar"))
    put(el & (n_a > 0.62) & (r < 0.45), "podzol")
    put(el & (n_a < 0.24) & (r < 0.4), "coarse_dirt")
    put(fr & ~g.snow[sl] & (n_a > 0.5) & (r < 0.7), "podzol")
    put(cr & (n_a > 0.55) & (r < 0.55), "moss_block")
    put(cr & (n_a < 0.25) & (r < 0.5), "podzol")
    put(gl & (n_a > 0.44) & (r < 0.7), "podzol")
    put(gl & (n_a > 0.66) & (r < 0.6), "moss_block")
    put(gl & (n_a < 0.24) & (r < 0.5), "rooted_dirt")
    put(br & (n_a > 0.5) & (r < 0.6), "mud")
    put(br & (n_a < 0.22) & (r < 0.5), "moss_block")
    put(bl & (n_a > 0.7) & (r < 0.35), "moss_block")
    put(su & (n_a > 0.68) & (r < 0.4), "coarse_dirt")


# ------------------------------------------------------------------------------------------------- rocks
def rocks(w, g, lib, keep, log=print):
    """Boulders and stones per forest, in the forest's own tone, sunk into the ground; their footprints are kept
    free of trees."""
    x1, z1, x2, z2 = g.window
    pack = flora.Library()
    H = g.H
    count = {}
    grid = {}

    def near(x, z, r):
        cx, cz = x // 24, z // 24
        for ax in (cx - 1, cx, cx + 1):
            for az in (cz - 1, cz, cz + 1):
                for (px, pz, pr) in grid.get((ax, az), ()):
                    if (px - x) ** 2 + (pz - z) ** 2 < ((r + pr) * 0.85) ** 2:
                        return True
        return False

    n_mid = fbm01(XI, ZI, 30, 3, S + 40)
    for key, (step, dens, recipe) in ROCKS.items():
        code = CODE[key]
        rng = noise.Rng(S + 31 * code + 7)
        tone = TONES[RECIPES[key]["rocks"]]
        d = np.where((g.forest == code) & g.land, dens * (0.5 + n_mid), 0.0)
        n = 0
        for gz in range(z1 - (z1 % step), z2 + 1, step):
            for gx in range(x1 - (x1 % step), x2 + 1, step):
                x = gx + rng.int(0, step - 1)
                z = gz + rng.int(0, step - 1)
                pick = rng.next()
                klass = rng.weighted(recipe)
                grassy = RECIPES[key]["rocks"] not in ("mesa",)
                rk = pack.rock(klass, rng, grassy)
                rot = rng.int(0, 3)
                sink_f = rng.range(0.18, 0.36)
                if rk is None or not (x1 + 2 <= x <= x2 - 2 and z1 + 2 <= z <= z2 - 2):
                    continue
                i, j = z - Z0, x - X0
                if pick > d[i, j] or keep["mask"][i, j]:
                    continue
                rad = rk.radius
                if g.built_dist[i, j] < rad + 3 or g.road_dist[i, j] < rad * 0.6 + 2 or near(x, z, rad):
                    continue
                if g.ed[i, j] < rad + 2:
                    continue
                k = int(max(1, rad * 0.7))
                sub = H[max(i - k, 0):i + k + 1, max(j - k, 0):j + k + 1]
                lo = int(sub.min())
                if int(H[i, j]) - lo > rk.height * 0.6:
                    lo = int(H[i, j]) - int(rk.height * 0.6)
                y = lo + 1 - int(rk.height * sink_f)
                xs, ys, zs, pid = rk.rots[rot]
                if _in_boxes(keep["boxes"], xs + x, ys + y, zs + z).any():
                    continue
                flora.stamp(w, rk, x, y, z, rot, TONES[RECIPES[key]["rocks"]] if tone else None, roots=False)
                grid.setdefault((x // 24, z // 24), []).append((x, z, rad))
                # the rock's own footprint (stone above the ground, one cell round it) is no place for a trunk
                stone = ~np.isin(np.array(rk.names), ("air",) + PLANTS + ("grass_block", "dirt"))[pid]
                fx, fz = xs[stone] + x - X0, zs[stone] + z - Z0
                okc = (fz >= 1) & (fz < keep["mask"].shape[0] - 1) & (fx >= 1) & (fx < keep["mask"].shape[1] - 1)
                for ddx in (-1, 0, 1):
                    for ddz in (-1, 0, 1):
                        keep["mask"][fz[okc] + ddz, fx[okc] + ddx] = True
                n += 1
        count[key] = n
    log("rocks: %s" % ", ".join("%s %d" % kv for kv in count.items()))


def _flat(g, x, z, axis, n):
    """The ground under a run of n cells from (x, z) along axis is level (and free): its height, else None."""
    hs = []
    for k in range(n):
        xx, zz = (x + k, z) if axis == "x" else (x, z + k)
        i, j = zz - Z0, xx - X0
        if not (0 <= i < g.H.shape[0] and 0 <= j < g.H.shape[1]) or g.keep[i, j]:
            return None
        hs.append(int(g.H[i, j]))
    return hs[0] if max(hs) == min(hs) else None


def fallen(w, g, keep, log=print):
    """Fallen trunks lying in the woods, moss on them, and here and there a stump: dead wood, never touching leaves
    (the fell leaves them be). Building timber for the guard."""
    x1, z1, x2, z2 = g.window
    n = 0
    for key, (wood, want) in FALLEN.items():
        code = CODE[key]
        rng = noise.Rng(S + 59 * code)
        zs, xs = np.nonzero((g.forest == code) & g.land & ~keep["mask"] & (g.slope < 0.7) & (g.ed > 6) &
                            (g.road_dist > 4) & (g.road_dist < 40) & (g.built_dist > 6))
        if not len(xs):
            continue
        got = 0
        tries = 0
        while got < want and tries < want * 30:
            tries += 1
            k = rng.int(0, len(xs) - 1)
            x, z = int(xs[k] + X0), int(zs[k] + Z0)
            if not (x1 + 8 <= x <= x2 - 8 and z1 + 8 <= z <= z2 - 8):
                continue
            axis = rng.pick(["x", "z"])
            L = rng.int(4, 7)
            y0 = _flat(g, x, z, axis, L)
            if y0 is None:
                continue
            y = y0 + 1
            cells = [((x + i, y, z) if axis == "x" else (x, y, z + i)) for i in range(L)]
            if any(not w.inside(*c) or w.get(*c) not in ("minecraft:air",) and base_name(w.get(*c)) not in flora.SOFT
                   for c in cells):
                continue
            if _leafy_near(w, cells, 2):
                continue
            for i, c in enumerate(cells):
                w.set(c[0], c[1], c[2], "%s_log[axis=%s]" % (wood, axis))
                if rng.next() < 0.5 and key not in ("sunscar",):
                    w.set(c[0], c[1] + 1, c[2], "moss_carpet")
            if rng.next() < 0.5:                                         # the stump it broke from
                sx, sz = (x - 2, z) if axis == "x" else (x, z - 2)
                i, j = sz - Z0, sx - X0
                if not keep["mask"][i, j] and int(g.H[i, j]) + 1 == y:
                    w.set(sx, y, sz, "%s_log[axis=y]" % wood)
                    if rng.next() < 0.5:
                        w.set(sx, y + 1, sz, "%s_log[axis=y]" % wood)
            got += 1
            n += 1
            for c in cells:
                keep["mask"][c[2] - Z0, c[0] - X0] = True
    log("fallen trunks: %d" % n)


def _leafy_near(w, cells, r):
    for (x, y, z) in cells:
        for dx in range(-r, r + 1):
            for dy in range(-r, r + 1):
                for dz in range(-r, r + 1):
                    if w.inside(x + dx, y + dy, z + dz):
                        n = base_name(w.get(x + dx, y + dy, z + dz))
                        if n.endswith(gen.CANOPY) or n.endswith(("_log", "_wood")):
                            return True
    return False


def caps(w, g, keep, log=print):
    """A few great mushrooms in the Gloamwood's hollows (the main island's Capwood caps): stems and caps, no
    leaves, so the fell leaves them be."""
    code = CODE["gloamwood"]
    rng = noise.Rng(S + 77)
    zs, xs = np.nonzero((g.forest == code) & g.land & ~keep["mask"] & (g.slope < 0.9) & (g.ed > 8) &
                        (g.road_dist > 5) & (g.road_dist < 30) & (g.built_dist > 8))
    n = 0
    spots = []
    tries = 0
    while n < 4 and tries < 300 and len(xs):
        tries += 1
        k = rng.int(0, len(xs) - 1)
        x, z = int(xs[k] + X0), int(zs[k] + Z0)
        if any((x - a) ** 2 + (z - b) ** 2 < 22 ** 2 for a, b in spots):
            continue
        y = int(g.H[z - Z0, x - X0]) + 1
        kind = rng.pick(["red", "brown", "brown"])
        h = rng.int(6, 10)
        rad = rng.int(3, 5)
        flora.great_cap(w, x, y, z, kind, h, rad)
        spots.append((x, z))
        i, j = z - Z0, x - X0
        keep["mask"][max(i - rad, 0):i + rad + 1, max(j - rad, 0):j + rad + 1] = True
        n += 1
    log("great mushrooms: %d" % n)


# ------------------------------------------------------------------------------------------------- undergrowth
def bamboo(w, g, keep, trees, log=print):
    """Stands of bamboo in the Canopy Crown, grown and done growing (stage 1): in the open between the trees, so no
    tree's fall lane runs through a stand."""
    code = CODE["crown"]
    rng = noise.Rng(S + 88)
    trunks = np.array([t["stump"][::2] for t in trees if t["forest"] == "crown"] or [[0, 0]])
    ok_top = set(w.ids(["grass_block", "podzol", "coarse_dirt", "moss_block", "rooted_dirt", "dirt", "mud"]))
    zs, xs = np.nonzero((g.forest == code) & g.land & ~keep["mask"] & (g.slope < 1.0) & (g.road_dist > 3) &
                        (g.built_dist > 4))
    stands = 0
    stalks = 0
    tries = 0
    centres = []
    while stands < 22 and tries < 900 and len(xs):
        tries += 1
        k = rng.int(0, len(xs) - 1)
        cx, cz = int(xs[k] + X0), int(zs[k] + Z0)
        d = np.min(np.hypot(trunks[:, 0] - cx, trunks[:, 1] - cz))
        if d < 9 or any((cx - a) ** 2 + (cz - b) ** 2 < 16 ** 2 for a, b in centres):
            continue
        r = rng.range(1.8, 3.4)
        made = 0
        for dx in range(-4, 5):
            for dz in range(-4, 5):
                if dx * dx + dz * dz > r * r or rng.next() < 0.35:
                    continue
                x, z = cx + dx, cz + dz
                i, j = z - Z0, x - X0
                if keep["mask"][i, j] or g.road_dist[i, j] < 3:
                    continue
                if np.min(np.hypot(trunks[:, 0] - x, trunks[:, 1] - z)) < 7:
                    continue
                y = int(g.H[i, j]) + 1
                if not w.inside(x, y + 16, z) or int(w.blocks[y - 1 - w.y0, z - w.z0, x - w.x0]) not in ok_top:
                    continue
                h = rng.int(7, 14) - int(math.hypot(dx, dz))
                if h < 4 or any(w.get(x, y + k, z) != "minecraft:air" for k in range(h)):
                    continue
                for k in range(h):
                    leaves = "none" if k < h - 3 else ("small" if k < h - 1 else "large")
                    w.set(x, y + k, z, "bamboo[age=1,leaves=%s,stage=1]" % leaves)
                made += 1
        if made:
            centres.append((cx, cz))
            stands += 1
            stalks += made
    log("bamboo: %d stands, %d stalks" % (stands, stalks))


BUSH = {"elderwood": ["oak_leaves", "azalea_leaves"], "frostpine": ["spruce_leaves"],
        "crown": ["jungle_leaves", "jungle_leaves", "azalea_leaves"], "sunscar": ["acacia_leaves"],
        "gloamwood": ["dark_oak_leaves", "azalea_leaves"], "brinefall": ["mangrove_leaves", "azalea_leaves"],
        "blossom": ["flowering_azalea_leaves", "azalea_leaves"]}


def bushes(w, g, keep, log=print):
    """Low bushes of leaves alone (no wood in them, so nothing to fell), two blocks off any tree's wood so they
    never join its crown."""
    wood = np.zeros(len(w.palette) + 256, bool)
    for i, s in enumerate(w.palette):
        wood[i] = base_name(s).endswith(("_log", "_wood", "_stem"))
    n = 0
    for key, kinds in BUSH.items():
        code = CODE[key]
        rng = noise.Rng(S + 13 * code + 5)
        dens = {"crown": 0.016, "brinefall": 0.010, "gloamwood": 0.008, "elderwood": 0.006, "blossom": 0.008,
                "frostpine": 0.004, "sunscar": 0.004}[key]
        zs, xs = np.nonzero((g.forest == code) & g.land & ~keep["mask"] & (g.slope < 1.2) & (g.road_dist > 2.5) &
                            (g.built_dist > 3) & (g.water < -900))
        m = int(len(xs) * dens)
        for _ in range(m):
            k = rng.int(0, len(xs) - 1)
            x, z = int(xs[k] + X0), int(zs[k] + Z0)
            y = int(g.H[z - Z0, x - X0]) + 1
            leaf = rng.pick(kinds)
            r = rng.range(1.0, 2.2)
            cells = []
            for dx in range(-2, 3):
                for dz in range(-2, 3):
                    for dy in range(0, 2):
                        q = (dx * dx + dz * dz) / (r * r) + (dy / 1.6) ** 2 + 0.4 * (rng.next() - 0.5)
                        if q <= 1.0:
                            cells.append((x + dx, y + dy, z + dz))
            if not cells or not all(w.inside(*c) for c in cells):
                continue
            ok = True
            for (cx, cy, cz) in cells:
                for ex in (-2, -1, 0, 1, 2):
                    for ey in (-2, -1, 0, 1, 2):
                        for ez in (-2, -1, 0, 1, 2):
                            if w.inside(cx + ex, cy + ey, cz + ez) and \
                                    wood[w.blocks[cy + ey - w.y0, cz + ez - w.z0, cx + ex - w.x0]]:
                                ok = False
                                break
                        if not ok:
                            break
                    if not ok:
                        break
                if not ok:
                    break
            if not ok:
                continue
            for c in cells:
                if int(w.blocks[c[1] - w.y0, c[2] - w.z0, c[0] - w.x0]) in w._soft_set:
                    w.set(c[0], c[1], c[2], "%s[persistent=true]" % leaf)
            n += 1
    log("bushes: %d" % n)


def cover(w, g, log=print):
    """Plants on the forests' floors, in drifts: what each forest's ground grows (and nothing that spreads)."""
    flora.prepare(w)
    sl = g.wsl
    b = w.blocks
    sy = w.sy
    solid = b != 0
    top = sy - 1 - np.argmax(solid[::-1], axis=0)
    zz, xx = np.indices(top.shape)
    top_id = b[top, zz, xx]
    xi, zi = XI[sl], ZI[sl]
    f = g.forest[sl]
    soil = np.isin(top_id, w.ids(["grass_block", "podzol", "coarse_dirt", "moss_block", "rooted_dirt", "mud"]))
    grassy = top_id == w.id("grass_block")
    on_ground = (top == np.clip(g.H[sl] - w.y0, 0, sy - 1)) & ~np.isin(g.use[sl], WAYS + BUILT) & g.land[sl]
    can = soil & on_ground & (top < sy - 3) & (g.forest[sl] > 0)
    n_a = fbm01(xi, zi, 9, 3, S + 60)
    n_b = fbm01(xi, zi, 22, 3, S + 61)
    r = noise.hash01(xi, 5, zi, S + 63)
    place = np.zeros(top.shape, np.uint16)
    tall = np.zeros(top.shape, np.uint16)

    def put(mask, state, on_grass=False):
        m = mask & can & (place == 0)
        if on_grass:
            m &= grassy
        place[m] = w.id(state)

    def put2(mask, name):
        m = mask & can & (place == 0) & (top < sy - 4)
        place[m] = w.id("%s[half=lower]" % name)
        tall[m] = w.id("%s[half=upper]" % name)

    el, fr, cr, su, gl, br, bl = (f == CODE[k] for k in ("elderwood", "frostpine", "crown", "sunscar", "gloamwood",
                                                         "brinefall", "blossom"))
    # Elderwood: ferns in the shade, grass, flowers in drifts in the glades
    for name, seed, lim in (("dandelion", 71, 0.78), ("poppy", 72, 0.80), ("oxeye_daisy", 73, 0.79),
                            ("azure_bluet", 74, 0.81), ("lily_of_the_valley", 75, 0.80)):
        put(el & (fbm01(xi, zi, 15, 2, S + seed) > lim) & (r < 0.36), name, True)
    put2(el & (n_a > 0.64) & (r < 0.2), "large_fern")
    put(el & (n_a > 0.52) & (r < 0.3), "fern")
    put2(el & (n_a > 0.6) & (n_b > 0.5) & (r < 0.16), "tall_grass")
    put(el & (r < 0.34), "short_grass", True)
    # Frostpine: little on the snow, ferns on the needles
    put(fr & (n_a > 0.55) & (r < 0.28), "fern")
    put2(fr & (n_a > 0.68) & (r < 0.12), "large_fern")
    put(fr & (r < 0.1), "short_grass", True)
    # Canopy Crown: ferns everywhere, tall grass
    put2(cr & (n_a > 0.48) & (r < 0.3), "large_fern")
    put(cr & (r < 0.45), "fern")
    put2(cr & (n_b > 0.55) & (r < 0.2), "tall_grass")
    put(cr & (r < 0.25), "short_grass", True)
    # Sunscar: dry, sparse
    put(su & (r < 0.05), "dead_bush")
    put(su & (n_a > 0.6) & (r < 0.22), "short_grass", True)
    put2(su & (n_a > 0.72) & (r < 0.08), "tall_grass")
    # Gloamwood: ferns and moss in the dark
    put2(gl & (n_a > 0.52) & (r < 0.26), "large_fern")
    put(gl & (n_a > 0.4) & (r < 0.36), "fern")
    put(gl & (top_id == w.id("moss_block")) & (r < 0.5), "moss_carpet")
    put(gl & (fbm01(xi, zi, 12, 2, S + 79) > 0.8) & (r < 0.3), "lily_of_the_valley")
    # Brinefall: orchids, ferns, reeds of tall grass
    put(br & (fbm01(xi, zi, 12, 2, S + 80) > 0.72) & (r < 0.4), "blue_orchid")
    put2(br & (n_a > 0.5) & (r < 0.24), "tall_grass")
    put(br & (n_a > 0.42) & (r < 0.3), "fern")
    put(br & (top_id == w.id("moss_block")) & (r < 0.4), "moss_carpet")
    # Blossom: petals under the cherries, flowers
    for k in (1, 2, 3, 4):
        put(bl & (n_a > 0.36 + 0.08 * k) & (r < 0.62), "pink_petals[facing=%s,flower_amount=%d]" % (
            ("north", "east", "south", "west")[k - 1], k))
    put(bl & (fbm01(xi, zi, 13, 2, S + 82) > 0.74) & (r < 0.4), "allium", True)
    put2(bl & (fbm01(xi, zi, 14, 2, S + 83) > 0.76) & (r < 0.25), "lilac")
    put(bl & (r < 0.3), "short_grass", True)
    ii, jj = np.nonzero(place)
    ok = b[top[ii, jj] + 1, ii, jj] == 0
    b[top[ii, jj][ok] + 1, ii[ok], jj[ok]] = place[ii, jj][ok]
    ii, jj = np.nonzero(tall)
    ok = (b[top[ii, jj] + 2, ii, jj] == 0) & (b[top[ii, jj] + 1, ii, jj] == place[ii, jj])
    b[top[ii, jj][ok] + 2, ii[ok], jj[ok]] = tall[ii, jj][ok]
    # lily pads on the still water of the mangroves and the koi pond
    wet = (g.water[sl] > -900) & np.isin(f, (CODE["brinefall"], CODE["blossom"]))
    wl = g.water[sl]
    pad = wet & (fbm01(xi, zi, 8, 2, S + 84) > 0.6) & (r < 0.3) & (wl + 1 - w.y0 < sy)
    ii, jj = np.nonzero(pad)
    yy = (wl[ii, jj] + 1 - w.y0).astype(int)
    water = w.id("water")
    under = b[yy - 1, ii, jj] == water
    free = b[yy, ii, jj] == 0
    m = under & free
    b[yy[m], ii[m], jj[m]] = w.id("lily_pad")
    log("plants: %d, lily pads %d" % (int((place != 0).sum()), int(m.sum())))


# ------------------------------------------------------------------------------------------------- the fell lanes
SWEEP = (10, 20, 30, 40, 50, 60, 70, 80, 90)
REST = 75.0


def passable_lut(w):
    """Per palette id: does it stop a falling trunk (FellLane.blocks)? Leaves, plants, carpets, snow do not."""
    return stop_lut([base_name(s) for s in w.palette])


def stop_lut(names):
    """The same table from plain block names (the checks read a dump)."""
    out = np.zeros(len(names), bool)
    for i, n in enumerate(names):
        if n == "air" or n in flora.SOFT or n.endswith(("_leaves", "_carpet", "_petals", "_sapling")) or \
                n in ("vine", "snow", "cobweb", "moss_carpet", "azalea", "flowering_azalea", "lily_pad",
                      "light", "water", "bamboo", "hanging_roots", "glow_lichen", "pink_petals", "seagrass"):
            out[i] = False
        elif n.endswith("_wart_block") or n == "shroomlight":
            out[i] = False
        else:
            out[i] = True
    return out


def lanes(blocks, x0, y0, z0, stops, stump, reach, own, dirs=12):
    """FellLane.sweep from the stump in `dirs` directions: the number of directions the tree can fall clear."""
    bx, by, bz = stump[0] + 0.5, stump[1], stump[2] + 0.5
    sy, sz, sx = blocks.shape
    clear = 0
    reach = max(4, min(30, reach))
    for k in range(dirs):
        a = 2 * math.pi * k / dirs
        dx, dz = math.cos(a), math.sin(a)
        hit = None
        for deg in SWEEP:
            s, c = math.sin(math.radians(deg)), math.cos(math.radians(deg))
            for h in range(2, reach + 1):
                x = int(math.floor(bx + dx * h * s))
                y = int(math.floor(by + 0.5 + h * c))
                z = int(math.floor(bz + dz * h * s))
                if (x, y, z) in own:
                    continue
                ix, iy, iz = x - x0, y - y0, z - z0
                if not (0 <= ix < sx and 0 <= iy < sy and 0 <= iz < sz):
                    continue
                if stops[blocks[iy, iz, ix]]:
                    hit = deg
                    break
            if hit is not None:
                break
        if hit is None or hit - 5 >= REST:
            clear += 1
    return clear


def count(w, g, trees, log=print):
    """The fell lanes of every tree, then per forest: trees, Titans, those with two or more clear lanes, and those
    within 60 blocks of the road. Into isle.json (marks.trees, marks.forests)."""
    stops = passable_lut(w)
    road = ndimage.distance_transform_edt(~np.isin(g.use, (ROAD, STREET, PATH, RUINROAD, BRIDGE)))
    out = []
    per = {}
    for t in trees:
        own = {tuple(p) for p in t["wood"].tolist()}
        own |= {tuple(p) for p in t["canopy"].tolist()}
        reach = t["top"] - t["stump"][1] + 1
        n = lanes(w.blocks, w.x0, w.y0, w.z0, stops, t["stump"], reach, own)
        x, y, z = t["stump"]
        near_road = bool(road[z - Z0, x - X0] <= 60)
        out.append(dict(x=x, y=y, z=z, kind=t["kind"], forest=t["forest"], logs=t["logs"], titan=t["titan"],
                        lanes=n, road=near_road))
        p = per.setdefault(t["forest"], dict(trees=0, titans=0, lanes2=0, fellable_near_road=0))
        p["trees"] += 1
        p["titans"] += int(t["titan"])
        p["lanes2"] += int(n >= 2)
        p["fellable_near_road"] += int(n >= 2 and near_road)
    w.marks["trees"] = out
    w.marks["forests"] = per
    g.trees = [(t["x"], t["y"], t["z"], t["kind"], t["forest"]) for t in out]
    for k, p in per.items():
        log("  %-10s %4d trees, %3d Titans (1 in %.1f), %4d with two clear lanes, %4d of them within 60 of the road" % (
            k, p["trees"], p["titans"], p["trees"] / max(1, p["titans"]), p["lanes2"], p["fellable_near_road"]))


# ------------------------------------------------------------------------------------------------- snow drifts
DRIFT = (5, 3, 1)          # snow layers in the first, second and third cell from a rise


def drifts(w, g, log=print):
    """Snow drifts on Frostpine's terraces, the last pass: where the snow cap rises a whole block, the cells below
    the rise take snow layers (5, then 3, then 1 eighths), so the slope reads as snow and not as steps, and walks
    without a jump (a step of 5 layers is half a block). Never beside a rise of two or more (the walk past the gates
    stays as checked), never within four cells of a lamp (snow melts at block light 12), never under a prop, a note,
    a stage or a tree, never on a way."""
    sl = g.wsl
    H = g.H[sl]
    snow = g.snow[sl] & g.land[sl]
    b = w.blocks
    snow_block = w.id("snow_block")
    air = w.id("air")
    sz, sx = H.shape
    zi = np.clip(H + 1 - w.y0, 0, w.sy - 1)
    iz, ix = np.indices(H.shape)
    top = b[np.clip(H - w.y0, 0, w.sy - 1), iz, ix]
    above = b[zi, iz, ix]
    can = snow & (top == snow_block) & (above == air)
    lvl = np.where(g.land[sl], H, -999).astype(np.int32)
    pad = np.pad(lvl, 1, mode="constant", constant_values=-999)
    rise8 = np.full(H.shape, -999, np.int32)
    rise4 = np.full(H.shape, -999, np.int32)
    for dz in (-1, 0, 1):
        for dx in (-1, 0, 1):
            if dz == 0 and dx == 0:
                continue
            nb = pad[1 + dz:1 + dz + sz, 1 + dx:1 + dx + sx] - lvl
            rise8 = np.maximum(rise8, nb)
            if dz == 0 or dx == 0:
                rise4 = np.maximum(rise4, nb)
    can &= rise8 <= 1
    # nothing that stands on the ground: props, notes, stages, lamps' reach
    near = np.zeros(H.shape, bool)

    def clear(x, z, r):
        j0, j1 = int(math.floor(x - r)) - w.x0, int(math.ceil(x + r)) - w.x0 + 1
        i0, i1 = int(math.floor(z - r)) - w.z0, int(math.ceil(z + r)) - w.z0 + 1
        near[max(i0, 0):max(i1, 0), max(j0, 0):max(j1, 0)] = True
    for p in getattr(w, "props", []):
        clear(p["x"], p["z"], 2)
    for n_ in getattr(w, "notes", []):
        clear(n_["x"], n_["z"], 2)
    for st in (w.marks.get("stages") or {}).values():
        clear(st[0], st[2], 4)
    lamps = [(l["x"], l["y"], l["z"]) for l in getattr(w, "lamps", [])]
    can &= ~near
    if lamps:
        L = np.array(lamps)
        cz, cx = np.nonzero(can)
        X, Y, Z = cx + w.x0, H[cz, cx] + 1, cz + w.z0
        bad = np.zeros(len(cz), bool)
        for lx, ly, lz in L:
            bad |= (np.abs(X - lx) + np.abs(Y - ly) + np.abs(Z - lz)) <= 4
        can[cz[bad], cx[bad]] = False
    ways = np.isin(g.use[sl], WAYS + BUILT)
    can &= ~ways
    # the rings: first cell below a whole-block rise (faces), then outwards over level snow
    ring = np.zeros(H.shape, np.int8)
    ring[can & (rise4 == 1)] = 1
    for k in (2, 3):
        prev = ring == k - 1
        pp = np.pad(prev, 1)
        ph = np.pad(lvl, 1, mode="constant", constant_values=-999)
        nxt = np.zeros(H.shape, bool)
        for dz, dx in ((0, 1), (0, -1), (1, 0), (-1, 0)):
            nxt |= pp[1 + dz:1 + dz + sz, 1 + dx:1 + dx + sx] & (ph[1 + dz:1 + dz + sz, 1 + dx:1 + dx + sx] == lvl)
        ring[can & nxt & (ring == 0) & (rise4 <= 0)] = k
    ring[can & (ring == 0) & (rise8 == 1) & (rise4 <= 0)] = 2       # a rise only across a corner: a lesser drift
    n = 0
    ids = {k: w.id("snow[layers=%d]" % DRIFT[k - 1]) for k in (1, 2, 3)}
    for k in (1, 2, 3):
        cz, cx = np.nonzero(ring == k)
        b[H[cz, cx] + 1 - w.y0, cz, cx] = ids[k]
        n += len(cz)
    log("snow drifts: %d cells (%s)" % (n, ", ".join("%d x %d layers" % (int((ring == k).sum()), DRIFT[k - 1])
                                                       for k in (1, 2, 3))))
