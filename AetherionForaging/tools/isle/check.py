"""Checks a built Foraging Isle against the rules of docs/foraging/HANDOFF.md, the main island's checks borrowed
where the rule is the same one (mainisle/check.py: the dump reader, the report, loose pieces, the felling rule,
water, lamps, marks, stages).

  python check.py <out dir of isle.py> [--only boxes,blocks,...] [--list]

Every check prints one line per finding group and the run ends with a count; exit code 1 when a check that must be
green is not. The checks:

  boxes    everything stands inside the Foraging box, nothing in the main island's frame or the other isles' strips
  blocks   nothing that does not belong (vanilla lights, containers, work blocks, odd blocks, minable blocks); sand
           and gravel lie on something; leaves never decay; slime only as the return pad
  pads     the two flights as the Hub flies them (IslandLaunchPads.measure: a parabola, gentle height first) are
           clear inside our box, and both set the rider down on a floor with room
  loose    nothing hangs in the air (the main island's)
  water    every water cell is held apart from the falls (the main island's); every river ends where it was planned
  roads    no step between road cells, a surface and head room over every road cell, every stretch over water is
           a bridge of the plan
  ways     the gates, the lift and the bridges are built and marked; the walk from the landing: what a player on
           foot reaches with the gates closed, and with each opened in its turn; once on the ground, once hopping
           from crown to crown (leaves and trunks carry a player in the game)
  trees    the felling rule (the main island's): no building timber in a tree, nothing wooden that a falling tree
           would take along
  fell     every tree as the plugin fells it (ForagingListener): at most 96 logs, every log falls wherever the axe
           hits low, the whole crown goes with it (canopy reach and cap), room to fall (FellLane, two clear lanes);
           per forest at least 60 fellable trees within 60 of the road, Titans 40..96 logs; the Old Heart has no
           leaf beside its wood
  stages   every NPC of the Foraging cast has a stage with its room, twelve blocks apart (the main island's test)
  lamps    every lamp hangs free and has something to hang on (the main island's)
  marks    every mark lies in the world (the main island's)
  props    every note has its prop and every lamp its light; nothing in a block, in a talk space or on a road
           with a barrier or a post; every barrier belongs to a prop; no chunk over the main island's limit
"""
import importlib.util
import json
import math
import os
import sys
from collections import deque

import numpy as np

import land
import plan as P

_spec = importlib.util.spec_from_file_location("mainisle_check", os.path.join(land.MAINISLE, "check.py"))
mc = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(mc)
land.fix_path()

Dump, Report, groups = mc.Dump, mc.Report, mc.groups
OURS = {"hanging_roots"}                     # natural here, not on the main island: the roots under the Old Heart
ROSTER = list(P.CAST)


# ------------------------------------------------------------------------------------------------- boxes
def check_boxes(d, rep):
    bx1, bz1, bx2, bz2 = P.FORAGE_BOX
    mx1, mz1, mx2, mz2 = P.MAINISLE_BOX
    air = d.lut(lambda b, s: b == "air")
    out, main = 0, 0
    xs = np.arange(d.sx) + d.x0
    zs = np.arange(d.sz) + d.z0
    inx = (xs >= bx1) & (xs <= bx2)
    inz = (zs >= bz1) & (zs <= bz2)
    mx = (xs >= mx1) & (xs <= mx2)
    mz = (zs >= mz1) & (zs <= mz2)
    where_out = []
    for iy in d.layers:
        full = ~air[np.asarray(d.bl[iy])]
        bad = full & ~(inz[:, None] & inx[None, :])
        if bad.any():
            out += int(bad.sum())
            zz, xx = np.nonzero(bad)
            where_out.append(np.stack([xx + d.x0, np.full(len(xx), iy + d.y0), zz + d.z0], axis=1)[:50])
        main += int((full & (mz[:, None] & mx[None, :])).sum())
    cells = np.concatenate(where_out) if where_out else np.zeros((0, 3), int)
    rep.add("boxes", out == 0, "blocks outside the Foraging box %s: %d%s" % (P.FORAGE_BOX, out,
                                                                           " at " + groups(cells) if out else ""))
    rep.add("boxes", True, "blocks where the main island's frame overlaps the Foraging box (x 500..575; its swap "
            "keeps the Foraging box byte for byte): %d" % main, must=False)


# ------------------------------------------------------------------------------------------------- blocks
def check_blocks(d, rep):
    seen = sorted(set(b for b, u in zip(d.base, d.used) if u))
    for label, pred in (("lights", lambda b: b in mc.LIGHTS),
                        ("containers and work blocks", lambda b: b in mc.WORK),
                        ("blocks that do not belong", lambda b: mc.is_odd(b) and b not in OURS),
                        ("minable blocks", lambda b: b in mc.MINABLE or b.endswith("_ore"))):
        bad = [b for b in seen if pred(b)]
        for b in bad:
            cells = d.where(d.lut(lambda bb, s, b=b: bb == b))
            rep.add("blocks", False, "%s: %s x%d at %s" % (label, b, len(cells), groups(cells)))
        if not bad:
            rep.add("blocks", True, "%s: none" % label)
    lit = [s for s, u in zip(d.pal, d.used) if u and "lit=true" in s]
    rep.add("blocks", not lit, "lit blocks: %s" % (", ".join(lit) or "none"))
    slime = d.where(d.lut(lambda b, s: b == "slime_block"))
    have = {tuple(int(v) for v in c) for c in slime}
    want = set()
    pad = d.isle["marks"].get("leap_return")
    if pad:
        a, y, c, b, _, e = pad["pad"]
        want = {(x, y, z) for x in range(a, b + 1) for z in range(c, e + 1)}
    capped = [c for c in sorted(want & have) if not (d.free(c[0], c[1] + 1, c[2]) and d.free(c[0], c[1] + 2, c[2]))]
    rep.add("blocks", have == want and not capped and bool(want),
            "slime: %d cells, the return pad's %d; elsewhere %d, missing %d, under something %d"
            % (len(have), len(want), len(have - want), len(want - have), len(capped)))
    cells = d.where(d.lut(lambda b, s: b in mc.GRAVITY or b.endswith("_concrete_powder")))
    hold = ~d.lut(lambda b, s: b in mc.OPEN or b == "water" or b.endswith("_carpet"))
    loose = np.zeros(len(cells), bool)
    if len(cells):
        iy = np.clip(cells[:, 1] - 1 - d.y0, 0, d.sy - 1)
        under = np.array([d.bl[y, z - d.z0, x - d.x0] for (x, _, z), y in zip(cells, iy)])
        loose = ~hold[under]
    rep.add("blocks", not loose.any(), "sand and gravel with nothing under them: %d of %d%s"
            % (int(loose.sum()), len(cells), " at " + groups(cells[loose]) if loose.any() else ""))
    drift = [s for s, u in zip(d.pal, d.used) if u and s.split("[")[0].endswith("_leaves") and "persistent=true" not in s]
    rep.add("blocks", not drift, "leaves that could decay: %s" % (", ".join(drift) or "none"))


# ------------------------------------------------------------------------------------------------- pads
ARC_LOWEST, ARC_STEP = 6.0, 3.0
PASS = {"air", "cave_air", "void_air", "light", "water", "short_grass", "tall_grass", "fern", "large_fern",
        "dead_bush", "dandelion", "poppy", "blue_orchid", "allium", "azure_bluet", "oxeye_daisy", "cornflower",
        "lily_of_the_valley", "sunflower", "lilac", "rose_bush", "peony", "torchflower", "pink_petals",
        "brown_mushroom", "red_mushroom", "moss_carpet", "snow"}


def _passable(name):
    return name in PASS or name.endswith(("_tulip", "_carpet"))


def _fits(d, x, y, z):
    for dy in (0.2, 1.5):
        for dx, dz in ((0, 0), (0.45, 0), (-0.45, 0), (0, 0.45), (0, -0.45)):
            if not _passable(d.name(int(math.floor(x + dx)), int(math.floor(y + dy)), int(math.floor(z + dz)))):
                return False
    return True


def _blocked(d, a, b, h):
    way = math.hypot(b[0] - a[0], b[2] - a[2])
    steps = max(8, int(math.ceil(way / 0.7)))
    hits = []
    x1, z1, x2, z2 = d.window
    for i in range(1, steps):
        u = i / float(steps)
        if u * way < 2.5 or (1.0 - u) * way < 2.0:
            continue
        p = (a[0] + (b[0] - a[0]) * u, a[1] + (b[1] - a[1]) * u + 4.0 * h * u * (1.0 - u), a[2] + (b[2] - a[2]) * u)
        if not (x1 <= p[0] <= x2 + 1 and z1 <= p[2] <= z2 + 1):
            continue                                                     # (the main island's part is its own check)
        if not _fits(d, *p):
            hits.append(p)
    return hits


def _measure(d, a, b):
    way = math.hypot(b[0] - a[0], b[2] - a[2])
    gentle = max(ARC_LOWEST, min(30.0, way * 0.16))
    for i in range(65):
        h = gentle + (-ARC_STEP if i % 2 == 1 else ARC_STEP) * ((i + 1) // 2)
        if h < ARC_LOWEST:
            continue
        hits = _blocked(d, a, b, h)
        if not hits:
            return h, [], gentle
    return gentle, _blocked(d, a, b, gentle), gentle


def check_pads(d, rep):
    flights = [("Forager's Leap -> landing", (P.LEAP_TOP[0], P.LEAP_TOP[1], P.LEAP_TOP[2]), P.PAD_LANDING)]
    pad = d.isle["marks"].get("leap_return")
    if pad:
        a, y, c, b, _, e = pad["pad"]
        flights.append(("return pad -> Forager's Leap", ((a + b) / 2.0 + 0.5, y + 1.0, (c + e) / 2.0 + 0.5),
                        tuple(P.LEAP_HOME)))
    else:
        rep.add("pads", False, "no return pad marked")
    for name, a, b in flights:
        h, hits, gentle = _measure(d, a, b)
        rep.add("pads", not hits and h == gentle, "%s: arc %d (the gentle one is %d)%s" % (
            name, round(h), round(gentle), "" if not hits else ", touches at %d points, first %.0f %.0f %.0f"
            % ((len(hits),) + hits[0])))
    lx, ly, lz = P.LANDING
    land_ok = _fits(d, lx, ly, lz) and not _passable(d.name(int(math.floor(lx)), int(math.floor(ly)) - 1,
                                                           int(math.floor(lz))))
    stage = d.isle["marks"].get("landing", {}).get("stage")
    blocked = 0
    if stage:
        x1, y, z1, x2, _, z2 = stage
        for x in range(x1, x2 + 1):
            for z in range(z1, z2 + 1):
                if math.hypot(x + 0.5 - lx, z + 0.5 - lz) > 6.2:
                    continue
                if not all(_passable(d.name(x, yy, z)) for yy in range(y + 1, y + 5)):
                    blocked += 1
    rep.add("pads", land_ok and blocked == 0, "the landing: floor under the target %s, %d cells of its stage not "
            "free to four high" % ("yes" if land_ok else "NO", blocked))


# ------------------------------------------------------------------------------------------------- water
def check_rivers(d, rep):
    left = d.isle.get("rim_falls_open") or []
    rep.add("water", not left, "rivers that leave the isle without a planned fall: %s" % (left or "none"))


# ------------------------------------------------------------------------------------------------- roads
def check_roads(d, rep):
    h2, use = d.f["h2"].astype(np.int32), d.f["use"]
    road = (h2 >= 0) & (use != land.BRIDGE)
    hard = road & ((use == land.ROAD) | (use == land.STREET))
    worst = []
    for axis in (0, 1):
        a = [slice(None)] * 2
        b = [slice(None)] * 2
        a[axis], b[axis] = slice(1, None), slice(None, -1)
        both = road[tuple(a)] & road[tuple(b)]
        dh = np.abs(h2[tuple(a)] - h2[tuple(b)])
        lim = np.where(hard[tuple(a)] & hard[tuple(b)], 1, 2)
        zz, xx = np.nonzero(both & (dh > lim))
        for z, x in zip(zz, xx):
            worst.append((int(x) + P.X0, int(z) + P.Z0, int(dh[z, x])))
    cells = np.array([[x, 0, z] for (x, z, _) in worst]) if worst else np.zeros((0, 3), int)
    rep.add("roads", not worst, "steps between neighbouring road cells (half a block on roads and streets, one "
            "block on paths): %d%s" % (len(worst), " at " + groups(cells) if worst else ""))
    x1, z1, x2, z2 = d.window
    low, off, bare = [], [], []
    solid = ~d.open
    rails = {(int(a), int(b)) for a, b in d.isle["marks"].get("rails") or []}   # a wall on the road's edge
    zs, xs = np.nonzero(road)
    for z, x in zip(zs, xs):
        wx, wz = int(x) + P.X0, int(z) + P.Z0
        if not (x1 <= wx <= x2 and z1 <= wz <= z2) or (wx, wz) in rails:
            continue
        y = int(h2[z, x]) // 2
        col = np.asarray(d.bl[y - 2 - d.y0:y + 8 - d.y0, wz - d.z0, wx - d.x0])
        s = solid[col]
        top = None
        for k in range(4, -1, -1):
            if s[k]:
                top = k
                break
        if top is None:
            bare.append((wx, y, wz))
            continue
        if abs(top - 2) > 1:
            off.append((wx, y, wz))
        need = 4 if hard[z, x] else 3
        if s[top + 1:top + 1 + need].any():
            low.append((wx, y, wz))
    n = int(road.sum())
    rep.add("roads", not bare, "road cells without a surface: %d of %d%s" % (len(bare), n, " at " + groups(np.array(bare))
                                                                           if bare else ""))
    rep.add("roads", not off, "road cells whose surface is more than a block off its height: %d%s"
            % (len(off), " at " + groups(np.array(off)) if off else ""))
    rep.add("roads", not low, "road cells with too little head room (4 on roads and streets, 3 on paths): %d%s"
            % (len(low), " at " + groups(np.array(low), 8, 14) if low else ""))
    # every stretch of road over water belongs to a bridge
    from scipy import ndimage
    marks = d.isle["marks"].get("bridges") or []
    walks = d.isle["marks"].get("boardwalks") or []
    lab, nb = ndimage.label(use == land.BRIDGE, structure=np.ones((3, 3)))
    stray = []
    for i in range(1, nb + 1):
        zz, xx = np.nonzero(lab == i)
        cx, cz = xx.mean() + P.X0, zz.mean() + P.Z0
        ok = False
        for m in marks:
            along, across = (cx, cz) if m["axis"] == "x" else (cz, cx)
            if m.get("kind") == "rope":
                continue
            if m["a1"] - 1 <= along <= m["a2"] + 1 and abs(across - m["line"]) <= m.get("half", 2) + 1:
                ok = True
        for b in walks:
            bx1, bz1, bx2, bz2 = b["box"]
            if bx1 <= cx <= bx2 and bz1 <= cz <= bz2:
                ok = True
        if not ok:
            stray.append((round(float(cx)), round(float(cz)), len(zz)))
    rep.add("roads", not stray, "road over water that is no bridge of the plan: %s (%d bridges, %d boardwalks)"
            % (stray or "none", len(marks), len(walks)))


# ------------------------------------------------------------------------------------------------- ways
FENCES = ("_fence", "_wall", "_fence_gate", "iron_bars", "chain")


def walk_floors(d, K=4):
    """Per column the K topmost floors one can stand on (two cells of air over a solid block or water), in blocks:
    a bottom slab half a block lower, a fence or a wall a block and a half high (nobody hops that); -999 for none.
    Several floors per column: a road under an arch or over a bridge is a floor of its own."""
    ya, yb = min(d.layers), max(d.layers) + 1
    F = np.full((K, d.sz, d.sx), -999.0)
    cnt = np.zeros((d.sz, d.sx), np.int8)
    water = d.lut(lambda b, s: b == "water")
    free_w = d.open & ~water
    half = d.lut(lambda b, s: (b.endswith("_slab") and "type=bottom" in s))
    tall = d.lut(lambda b, s: b.endswith(FENCES))
    above1 = np.ones((d.sz, d.sx), bool)
    above2 = np.ones((d.sz, d.sx), bool)
    for iy in range(yb - 1, ya - 1, -1):
        cur = np.asarray(d.bl[iy])
        f = free_w[cur]
        stand = ~f & above1 & above2 & (cnt < K)
        if stand.any():
            y = iy + d.y0
            h = np.where(half[cur], y + 0.5, np.where(tall[cur], y + 1.5, y + 1.0))
            zz, xx = np.nonzero(stand)
            F[cnt[zz, xx], zz, xx] = h[zz, xx]
            cnt[zz, xx] += 1
        above2 = above1
        above1 = f
    return F


def _reach(F, seeds, blocked, links=(), up=1.25, down=12.0):
    """The floors a player reaches on foot from the seeds (columns: their topmost floor): a step up of at most
    `up`, a drop of at most `down`; links (z, x, feet y) join the floors nearest two marks (a lift's stops)."""
    K, sz, sx = F.shape
    seen = np.zeros((K, sz, sx), bool)
    q = deque()
    for (z, x) in seeds:
        if F[0, z, x] > -900 and not blocked[z, x]:
            seen[0, z, x] = True
            q.append((0, z, x))
    link = {}

    def floor_at(z, x, y):                                               # the floor nearest a mark's feet
        return int(np.argmin(np.abs(np.where(F[:, z, x] > -900, F[:, z, x], 1e9) - y)))
    for (za, xa, ya), (zb, xb, yb) in links:
        ka, kb = floor_at(za, xa, ya), floor_at(zb, xb, yb)
        link.setdefault((ka, za, xa), []).append((kb, zb, xb))
        link.setdefault((kb, zb, xb), []).append((ka, za, xa))
    while q:
        k, z, x = q.popleft()
        h = F[k, z, x]
        for dz, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            nz, nx = z + dz, x + dx
            if not (0 <= nz < sz and 0 <= nx < sx) or blocked[nz, nx]:
                continue
            for kn in range(K):
                hn = F[kn, nz, nx]
                if hn < -900 or seen[kn, nz, nx] or hn - h > up or h - hn > down:
                    continue
                seen[kn, nz, nx] = True
                q.append((kn, nz, nx))
                break                                                    # the highest floor one can get to
        for (kn, nz, nx) in link.get((k, z, x), ()):
            if not seen[kn, nz, nx]:
                seen[kn, nz, nx] = True
                q.append((kn, nz, nx))
    return seen.any(axis=0)


ORDER = [("rangers_gate", ("frostpine",)), ("gorge_bridge", ("crown", "sunscar")),
         ("ember_lift", ("gloamwood", "brinefall")), ("root_arch", ("blossom",))]


def check_ways(d, rep):
    marks = d.isle["marks"]
    gates = {g["id"]: g for g in marks.get("gates", [])}
    missing = [k for k, _ in ORDER if k not in gates]
    rep.add("ways", not missing, "gates built and marked: %d of 4%s" % (4 - len(missing),
                                                                       " (missing %s)" % missing if missing else ""))
    names = sorted(b["name"] for b in marks.get("bridges", []))
    want = sorted(b["name"] for b in P.BRIDGES)
    rep.add("ways", names == want, "bridges built: %s" % (", ".join(names) or "none"))
    lift = marks.get("lift")
    rep.add("ways", bool(lift), "the Ember Lift: %s" % ("base %s, top %s" % (lift["base"], lift["top"]) if lift
                                                         else "not built"))
    if missing or not lift:
        return
    x1, z1, x2, z2 = d.window
    if (x2 - x1) < P.SX - 20:
        rep.add("ways", True, "the walk is only checked on the whole isle", must=False)
        return
    S_climb = walk_floors(d)
    keep_open = d.open
    d.open = d.open | d.lut(lambda b, s: b.endswith(("_leaves", "_log", "_wood")) or
                            b in ("mangrove_roots", "muddy_mangrove_roots"))
    S_ground = walk_floors(d)
    d.open = keep_open
    off_z, off_x = d.z0 - P.Z0, d.x0 - P.X0
    forest = d.f["forest"][off_z:off_z + d.sz, off_x:off_x + d.sx]
    part = d.f["part"][off_z:off_z + d.sz, off_x:off_x + d.sx]
    land_ = d.f["land"][off_z:off_z + d.sz, off_x:off_x + d.sx]
    code = {k: v["code"] for k, v in P.FORESTS.items()}
    total = {k: int(((forest == c) & land_).sum()) for k, c in code.items()}
    total["summit"] = int((part == land.SUMMIT).sum())
    lx, _, lz = P.LANDING
    seeds = [(int(math.floor(lz)) - d.z0, int(math.floor(lx)) - d.x0)]
    lb = lift["base"]
    lt = lift["top"]
    lift_link = ((int(math.floor(lb[2])) - d.z0, int(math.floor(lb[0])) - d.x0, lb[1]),
                 (int(math.floor(lt[2])) - d.z0, int(math.floor(lt[0])) - d.x0, lt[1]))
    for how, S in (("on foot", S_ground), ("climbing the crowns", S_climb)):
        _walk_stages(d, rep, how, S, gates, seeds, lift_link, forest, part, code, total)


def _walk_stages(d, rep, how, S, gates, seeds, lift_link, forest, part, code, total):
    """The walk with the gates shut, then opened one after the other in their order."""
    opened = []
    allowed = {"elderwood"}
    for stage in range(len(ORDER) + 1):
        blocked = np.zeros(S.shape[1:], bool)
        for gid, _ in ORDER:
            if gid in opened:
                continue
            bx1, _, bz1, bx2, _, bz2 = gates[gid]["box"]
            blocked[max(bz1 - d.z0, 0):bz2 - d.z0 + 1, max(bx1 - d.x0, 0):bx2 - d.x0 + 1] = True
        links = [lift_link] if "ember_lift" in opened else []
        seen = _reach(S, seeds, blocked, links)
        got = {k: int((seen & (forest == c)).sum()) for k, c in code.items()}
        got["summit"] = int((seen & (part == land.SUMMIT)).sum())
        leak = {k: v for k, v in got.items() if k not in allowed and v > 40}
        lacking = {k: "%d of %d" % (got[k], total[k]) for k in allowed if got[k] < 0.35 * total[k]}
        label = "with every gate shut" if stage == 0 else "after %s" % ", ".join(opened)
        rep.add("ways", not leak, "%s %s: reached %s%s" % (
            how, label, ", ".join("%s %d%%" % (k, 100 * got[k] // max(total[k], 1)) for k in sorted(got) if got[k]),
            "; LEAKS into %s" % ", ".join("%s (%d cells)" % kv for kv in sorted(leak.items())) if leak else ""))
        if lacking:
            rep.add("ways", False, "%s: too little of %s reached" % (label, lacking), must=False)
        if stage < len(ORDER):
            gid, forests = ORDER[stage]
            opened.append(gid)
            allowed |= set(forests)
            if gid == "root_arch":
                allowed.add("summit")


# ------------------------------------------------------------------------------------------------- loose
NATURAL_ENDS = ("_terracotta", "_leaves", "_log", "_wood", "_carpet", "_sapling")
NATURAL = {"terracotta", "red_sandstone", "smooth_basalt", "blackstone", "packed_mud", "mud", "red_sand", "sand",
           "short_grass", "tall_grass", "fern", "large_fern", "moss_carpet", "dead_bush", "sweet_berry_bush",
           "mangrove_roots", "muddy_mangrove_roots", "water"}


def check_loose(d, rep):
    """Everything is one piece with the isle, apart from the planned rocks off the rim (plan.ISLETS) and the hanging
    pools' rock (plan.SHELVES): a piece counts as one of those when it lies on a planned rock and is all rock, soil
    and what grows (Sunscar's are terracotta, which the main island's rule does not know)."""
    import dress
    ya, yb = min(d.layers), max(d.layers) + 1
    blocks = np.asarray(d.bl[ya:yb])
    lab, loose = dress.pieces(blocks, d.base)
    nat = np.array([b in dress.ROCKY or b in NATURAL or b.endswith(NATURAL_ENDS) for b in d.base], bool)
    rocks, bad = 0, []
    for size, sl, k, rocky in loose:
        mine = lab[sl] == k
        cx, cz = (sl[2].start + sl[2].stop) / 2.0 + d.x0, (sl[1].start + sl[1].stop) / 2.0 + d.z0
        share = float(nat[blocks[sl][mine]].mean())
        planned = any(math.hypot(cx - ix, cz - iz) <= ir + 4 for (_, ix, iz, ir, _) in P.ISLETS)
        if (planned and share > 0.9) or (size >= 600 and rocky > 0.85):
            rocks += 1
            continue
        ids, n = np.unique(blocks[sl][mine], return_counts=True)
        what = d.base[int(ids[n.argmax()])]
        bad.append("%d of %s at %d %d %d" % (size, what, cx, sl[0].start + ya + d.y0, cz))
    rep.add("loose", not bad, "pieces hanging in the air: %d%s" % (len(bad), ": " + "; ".join(bad[:12]) if bad else ""))
    rep.add("loose", True, "%d rocks of their own off the rim (%d planned)" % (rocks, len(P.ISLETS)), must=False)


# ------------------------------------------------------------------------------------------------- stages
def check_stages(d, rep):
    """The main island's stage rule (7 x 4 open air, floor before, 12 blocks apart) over the isle's own cast."""
    mc.ROSTER = ROSTER
    mc.check_stages(d, rep, listing=1)


# ------------------------------------------------------------------------------------------------- run

# ------------------------------------------------------------------------------------------------- fell
TITAN = (40, 96)                                   # HANDOFF 2b: a Titan has 40 to 96 logs
LEAST_NEAR_ROAD = 60                               # HANDOFF 2b: fellable trees within 60 blocks of the road
FULL = np.ones((3, 3, 3), bool)


def check_fell(d, rep):
    """Every tree falls whole the way the plugin fells it, has room to fall, and the forests hold what the plan
    promised; the Old Heart cannot be felled."""
    from scipy import ndimage
    import fell
    import forests
    logl = d.lut(lambda b, s: mc.is_log(b))
    canl = d.lut(lambda b, s: mc.is_canopy(b))
    ys = [iy for iy in d.layers if (logl | canl)[np.unique(d.bl[iy])].any()]
    ya, yb = max(min(ys) - 1, 0), min(max(ys) + 2, d.sy)
    blocks = np.asarray(d.bl[ya:yb])
    LOG, CAN = logl[blocks], canl[blocks]
    lab, n = ndimage.label(LOG, structure=FULL)
    touch = ndimage.binary_dilation(CAN, structure=FULL) & LOG
    live = np.zeros(n + 1, bool)
    live[np.unique(lab[touch])] = True
    live[0] = False
    del touch
    nf = d.isle["marks"].get("no_fell")
    stops = forests.stop_lut(d.base)
    use, forest = d.f["use"], d.f["forest"]
    road = ndimage.distance_transform_edt(~np.isin(use, (land.ROAD, land.STREET, land.PATH, land.RUINROAD,
                                                           land.BRIDGE)))
    names = {P.FORESTS[k]["code"]: k for k in P.FORESTS}
    big, split, capped, slices = [], [], [], ndimage.find_objects(lab)
    per = {}
    taken_all = np.zeros(LOG.shape, bool)
    LIVE = live[lab]
    size = fell.NEAR
    my, mz = 2 * fell.LEAF_UP + 2, 2 * fell.LEAF_ACROSS + 2
    for k in np.flatnonzero(live):
        sl = slices[k - 1]
        # a box round the cluster wide enough for its crown and for the neighbours that reach into it
        y0, y1 = max(sl[0].start - my, 0), min(sl[0].stop + my, LOG.shape[0])
        z0, z1 = max(sl[1].start - mz, 0), min(sl[1].stop + mz, LOG.shape[1])
        x0, x1 = max(sl[2].start - mz, 0), min(sl[2].stop + mz, LOG.shape[2])
        box = (slice(y0, y1), slice(z0, z1), slice(x0, x1))
        mine = lab[box] == k
        cells = {(int(x) + x0, int(y) + y0, int(z) + z0) for (y, z, x) in np.argwhere(mine)}
        if len(cells) > fell.MAX_LOGS:
            big.append((min(cells, key=lambda c: c[1]), len(cells)))
        stump = fell.stump(cells)
        for st in fell.starts(cells):
            got = fell.logs_from(cells, st)
            if len(got) < len(cells):
                split.append((st, len(got), len(cells)))
                break
        # the crown the fell takes: canopy linked by faces to the leaves beside the wood, near a log; the plugin
        # stops at 384, so a crown that runs into its neighbours' is followed in the plugin's own order
        near = ndimage.maximum_filter(mine.view(np.uint8), size=size).astype(bool)
        can = CAN[box] & near
        comp, nc = ndimage.label(can)
        seed = ndimage.binary_dilation(mine, structure=FULL) & can
        ids = np.unique(comp[seed])
        crown = np.isin(comp, ids[ids > 0])
        nleaf = int(crown.sum())
        felled = crown
        if nleaf > fell.CANOPY_MAX:
            order = fell.logs_from(cells, stump)
            felled = fell.canopy(order, CAN[box], near, (x0, y0, z0))
            others = ndimage.maximum_filter((LIVE[box] & ~mine).view(np.uint8), size=size).astype(bool)
            hang = crown & ~felled & ~others
            if hang.any():
                capped.append((stump, int(hang.sum()), nleaf))
        taken_all[box] |= crown
        # its fall: FellLane.sweep from the stump over the reach of what is felled (TreeJob.reach)
        fy = np.argwhere(felled)
        top = max(max(c[1] for c in cells), int(fy[:, 0].max()) + y0 if len(fy) else 0)
        own = cells | {(int(x) + x0, int(y) + y0, int(z) + z0) for (y, z, x) in fy}
        wx, wy, wz = stump[0] + d.x0, stump[1] + d.y0 + ya, stump[2] + d.z0
        lanes = forests.lanes(blocks, d.x0, d.y0 + ya, d.z0, stops, (wx, wy, wz), top - stump[1] + 1,
                              {(c[0] + d.x0, c[1] + d.y0 + ya, c[2] + d.z0) for c in own})
        i, j = wz - land.Z0, wx - land.X0
        f = names.get(int(forest[i, j]), "other")
        q = per.setdefault(f, dict(trees=0, titans=0, fellable=0, low=0, logs=[]))
        q["trees"] += 1
        q["titans"] += int(len(cells) >= TITAN[0])
        q["fellable"] += int(lanes >= 2 and road[i, j] <= 60)
        q["low"] += int(lanes < 2)
        q["logs"].append(len(cells))
    def at(c):
        return "%d %d %d" % (c[0] + d.x0, c[1] + d.y0 + ya, c[2] + d.z0)
    ntrees = int(live.sum())
    rep.add("fell", not big, "%d trees; %s" % (ntrees, "none has more than 96 logs" if not big else
            "%d with more than 96 logs (the fell would leave the rest standing): %s" %
            (len(big), ", ".join("%s (%d)" % (at(c), m) for c, m in big[:12]))))
    rep.add("fell", not split, "every log of a tree falls with it, wherever the axe hits up to %d over the stump"
            % fell.HIT_UP if not split else "%d trees the axe would split: %s" % (
                len(split), ", ".join("%s takes %d of %d" % (at(c), a, b) for c, a, b in split[:12])))
    rep.add("fell", not capped, "every crown falls whole (the plugin takes at most %d canopy blocks; where crowns "
            "run together, what it leaves belongs to a neighbour)" % fell.CANOPY_MAX if not capped
            else "%d crowns the fell leaves partly hanging (its cap of %d): %s" % (
                len(capped), fell.CANOPY_MAX, ", ".join("%s (%d of %d)" % (at(c), h, m) for c, h, m in capped[:12])))
    # leaves the fell never takes and that would hang in the air once the crown round them is gone
    rest = CAN & ~taken_all
    comp, nc = ndimage.label(rest)
    hit = np.unique(comp[ndimage.binary_dilation(taken_all) & rest])
    hit = hit[hit > 0]
    deco = ndimage.binary_dilation(LOG & ~live[lab], structure=FULL)
    held = np.unique(comp[deco & rest])
    under = np.zeros_like(rest)
    under[1:] = stops[blocks[:-1]] & rest[1:]                             # something solid under it
    held = np.union1d(held, np.unique(comp[under]))
    hang = np.setdiff1d(hit, held)
    nh = int(np.isin(comp, hang).sum()) if len(hang) else 0
    rep.add("fell", nh == 0, "no leaf hangs in the air once its tree is felled" if nh == 0 else
            "%d leaves (%d pieces) would hang in the air after a fell" % (nh, len(hang)), must=False)
    # the Old Heart: the biggest wood in the no-fell box, and no canopy beside it
    if nf:
        x1, y1, z1, x2, y2, z2 = nf
        sl = (slice(max(y1 - d.y0 - ya, 0), max(y2 - d.y0 - ya + 1, 0)), slice(z1 - d.z0, z2 - d.z0 + 1),
              slice(x1 - d.x0, x2 - d.x0 + 1))
        ids, cnt = np.unique(lab[sl][lab[sl] > 0], return_counts=True)
        if len(ids):
            hk = int(ids[np.argmax(cnt)])
            size = int((lab == hk).sum())
            rep.add("fell", not live[hk], "the Old Heart (%d logs) has no leaf beside its wood: the axe finds no "
                    "crown and leaves it (and the no-fell box holds it in Java)" % size if not live[hk] else
                    "the Old Heart's wood touches canopy: the fell would take 96 of its logs")
        else:
            rep.add("fell", False, "no Old Heart in the no-fell box")
    else:
        rep.add("fell", False, "no no-fell mark for the Old Heart")
    # the forests: what the plan promised
    short = []
    for f in P.FORESTS:
        q = per.get(f)
        if not q:
            short.append("%s has no trees" % f)
            continue
        lg = q["logs"]
        ti = [m for m in lg if m >= TITAN[0]]
        rep.add("fell", True, "%-10s %4d trees, %3d Titans (1 in %.1f, %d..%d logs), %4d fellable within 60 of the "
                "road, %d with fewer than two clear lanes" % (f, q["trees"], q["titans"], q["trees"] / max(1, q["titans"]),
                                                             min(ti) if ti else 0, max(ti) if ti else 0,
                                                             q["fellable"], q["low"]), must=False)
        if q["fellable"] < LEAST_NEAR_ROAD:
            short.append("%s %d" % (f, q["fellable"]))
    rep.add("fell", not short, "every forest has at least %d fellable trees within 60 of the road" % LEAST_NEAR_ROAD
            if not short else "forests short of %d fellable trees near the road: %s" % (LEAST_NEAR_ROAD,
                                                                                       ", ".join(short)))


# ------------------------------------------------------------------------------------------------- props
CHUNK_MOST = mc.CHUNK_MOST                         # props in one chunk (the main island's limit)


def check_props(d, rep):
    """The props of decor.json (decorate.py, the main island's placer): every note has its thing, every lamp its
    light, nothing stands in a wall, in an NPC's talk space or with a barrier or post on a road, every barrier
    belongs to a prop, and no chunk is crowded (the main island's check without its capital's streets)."""
    import decorate  # noqa: F401  (the isle's tables in the placer)
    import props as PR
    path = os.path.join(d.out, "props.json")
    if not os.path.isfile(path):
        rep.add("props", False, "no props.json: the build ran without its props")
        return
    with open(path, encoding="utf-8") as fh:
        doc = json.load(fh)
    plist, report = doc["props"], doc["report"]
    notes = [n for n in d.isle["notes"] if d.inside(n["x"], n["y"], n["z"])]
    things = [n for n in notes if n["key"] not in PR.MARKERS]
    rep.add("props", not report["missed"], "notes without their prop: %d of %d (%d more are places, not things)%s" % (
        len(report["missed"]), len(things), len(notes) - len(things),
        "".join("\n         %s at %d %d %d: %s" % tuple(m) for m in report["missed"])))
    rep.add("props", not report["crowded"], "notes that found no clean place: %d%s" % (
        len(report["crowded"]), "".join("\n         %s at %d %d %d: %s" % tuple(m) for m in report["crowded"])))
    rep.add("props", True, "notes rightly left out: %s" % (
        ", ".join("%s at %d %d %d (%s)" % tuple(m) for m in report["skipped"]) or "none"), must=False)
    rep.add("props", not report["lamps_lost"], "lamp marks without a lamp: %d" % len(report["lamps_lost"]))
    dark = []
    light = d.lut(lambda b, s: b == "light")
    for l in d.isle["lamps"]:
        x, y, z = l["x"], l["y"], l["z"]
        if not d.inside(x, y, z):
            continue
        box = d.bl[max(0, y - d.y0):y + 6 - d.y0, max(0, z - 2 - d.z0):z + 3 - d.z0, max(0, x - 2 - d.x0):x + 3 - d.x0]
        if not light[np.asarray(box)].any():
            dark.append((x, y, z))
    rep.add("props", not dark, "lamps without a light block: %d of %d%s" % (
        len(dark), len(d.isle["lamps"]), " at " + groups(np.array(dark)) if dark else ""))
    full = d.lut(lambda b, s: not (b in PR.NOT_FULL or b.endswith(PR.THIN_ENDS)))
    buried = []
    for e in plist:
        if e.get("src") in PR.IN_BLOCKS:
            continue
        pts = PR.samples(e)
        hit = 0
        for (px, py, pz) in pts:
            c = (int(math.floor(px)), int(math.floor(py)), int(math.floor(pz)))
            if d.inside(*c) and full[d.id(*c)]:
                hit += 1
        if hit * 3 >= len(pts):
            buried.append("%s (%s) at %.1f %d %.1f: %d of %d points in blocks" % (
                e["kind"], e.get("src"), e["x"], e["y"], e["z"], hit, len(pts)))
    rep.add("props", not buried, "props standing in blocks: %d of %d%s" % (
        len(buried), len(plist), "".join("\n         " + b for b in buried[:40])))
    crowd = []
    zones = PR.Stages(notes)
    for e in plist:
        who = zones.hit(PR.world_box(e, 0.1), e)
        if who:
            crowd.append("%s: %s (%s) at %.1f %d %.1f" % (who, e["kind"], e.get("src"), e["x"], e["y"], e["z"]))
    rep.add("props", not crowd, "props in an NPC's talk space: %d%s" % (
        len(crowd), "".join("\n         " + c for c in crowd[:60])))
    h2, use = d.f["h2"], d.f["use"]
    block = d.where(d.lut(lambda b, s: b in ("barrier", "chain")))
    onroad = []
    for (x, y, z) in block.tolist():
        ix, iz = x - P.X0, z - P.Z0
        if 0 <= iz < h2.shape[0] and 0 <= ix < h2.shape[1] and h2[iz, ix] >= 0 and 0 < y - int(h2[iz, ix]) // 2 <= 3 \
                and use[iz, ix] != land.BRIDGE:
            onroad.append((x, y, z))
    rep.add("props", not onroad, "barrier or post cells on a road: %d%s" % (
        len(onroad), " at " + groups(np.array(onroad), 16, 30) if onroad else ""))
    bar = d.where(d.lut(lambda b, s: b == "barrier"))
    stray = 0
    if len(bar):
        pos = np.array([[e["x"], e["y"] + e["lift"], e["z"]] for e in plist]) if plist else np.zeros((0, 3))
        for i0 in range(0, len(bar), 2000):
            b = bar[i0:i0 + 2000] + 0.5
            dist = np.abs(b[:, None, :] - pos[None, :, :]).max(axis=2).min(axis=1) if len(pos) else np.full(len(b), 99.0)
            stray += int((dist > 3.6).sum())
    rep.add("props", stray == 0, "barriers no prop accounts for: %d of %d" % (stray, len(bar)))
    rep.add("props", True, "wayside things left out where they would have broken a rule: %d" % report.get(
        "dropped", 0), must=False)
    chunks = {}
    for e in plist:
        c = (int(math.floor(e["x"])) >> 4, int(math.floor(e["z"])) >> 4)
        chunks[c] = chunks.get(c, 0) + 1
    most = max(chunks.items(), key=lambda t: t[1]) if chunks else ((0, 0), 0)
    rep.add("props", most[1] <= CHUNK_MOST, "%d props in %d chunks, the fullest (%d, %d) holds %d (limit %d)" % (
        len(plist), len(chunks), most[0][0], most[0][1], most[1], CHUNK_MOST))
    kinds = sorted({e["kind"] for e in plist})
    alien = [k for k in kinds if not (k.startswith(("fo_", "board_fo_", "sign_fo_")) or k in OTHERS_OK)]
    rep.add("props", True, "%d kinds of prop; from the other families: %s" % (len(kinds), ", ".join(alien) or "none"),
            must=False)
    with open(os.path.join(d.out, "decor.json"), encoding="utf-8") as fh:
        seats = json.load(fh).get("seats", [])
    rep.add("props", True, "%d seats on %d benches" % (len(seats), len([e for e in plist if e.get("src") in (
        "bench", "stonebench", "treebench", "seat")])), must=False)


OTHERS_OK = set()                                  # filled as other families' pieces are taken on purpose


CHECKS = [("boxes", check_boxes), ("blocks", check_blocks), ("pads", check_pads), ("loose", check_loose),
          ("water", mc.check_water), ("water", check_rivers), ("roads", check_roads), ("ways", check_ways),
          ("trees", mc.check_trees), ("fell", check_fell), ("lamps", mc.check_lamps), ("marks", mc.check_marks),
          ("stages", check_stages), ("props", check_props)]


def main(argv):
    out = argv[0]
    only = argv[argv.index("--only") + 1].split(",") if "--only" in argv else None
    d = Dump(out)
    rep = Report()
    for name, fn in CHECKS:
        if only and name not in only:
            continue
        print(name)
        fn(d, rep)
    bad = rep.failed()
    print("\n%d checks, %d green, %d red" % (len([r for r in rep.rows if r[3]]),
                                             len([r for r in rep.rows if r[3] and r[1]]), len(bad)))
    with open(os.path.join(out, "check.json"), "w", encoding="utf-8") as fh:
        json.dump([{"check": c, "ok": ok, "text": t, "must": m} for (c, ok, t, m) in rep.rows], fh, indent=1)
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
