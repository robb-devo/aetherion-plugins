"""The ore of the isle: veins in the rock faces of the dig places, better the deeper you go.

The plugin needs nothing but the blocks: every ore and every plain stone / deepslate block in the main world is
minable, turns to bedrock when broken and grows back (MiningListener, MiningBlocks). A broken block never opens
the rock behind it, so only what a player can reach from a path counts: a vein is ore in the face of a wall, a
column or a quarry floor, next to ground the path check reaches, from the feet up to three blocks over them.

Which ore lies where follows the isle's depth rule (Robb 2026-12-03: deeper = better, no diamond, no netherite,
emerald only at the very bottom):

  The Terraces (open pit)        coal, copper, a little iron
  the S2 halls                   iron, copper, coal, redstone
  the S3 hall and Sunder Cut     iron, redstone, gold, lapis
  the S4 halls                   gold, lapis, redstone, a little emerald

The town, the Haul Road and the station rings carry no ore: mining happens in the mine. On the floor of the cavern
only the ring round the Last Lamp does (Robb 2026-12-19), clear of the lamp, the lift and Kalle's pad.
One slow noise field decides which ore a stretch of rock carries (so a face is "the copper face", not confetti),
a faster one cuts the veins out of it. The heart of a vein is a dense block of the same ore.
"""
import math

import numpy as np

import check

# zone -> (share of the reachable face that is ore, [(ore, weight)])
TABLE = {
    "terraces":       (0.20, [("coal", 45), ("copper", 35), ("iron", 20)]),
    "long_cut":       (0.26, [("iron", 35), ("copper", 25), ("coal", 20), ("redstone", 20)]),
    "needle_gallery": (0.26, [("iron", 30), ("redstone", 30), ("copper", 20), ("coal", 20)]),
    "great_works":    (0.26, [("iron", 30), ("redstone", 25), ("gold", 25), ("lapis", 20)]),
    "sunder_cut":     (0.24, [("gold", 35), ("lapis", 35), ("iron", 30)]),
    "rootdeep":       (0.26, [("gold", 30), ("lapis", 30), ("redstone", 25), ("emerald", 15)]),
    "emberseam":      (0.26, [("gold", 40), ("redstone", 35), ("lapis", 15), ("emerald", 10)]),
    # Robb 2026-12-19: "unten, bei last lamp, paar erze adden": a few veins round Hollis' camp on the cavern floor
    "last_lamp":      (0.16, [("gold", 30), ("lapis", 25), ("redstone", 25), ("iron", 12), ("emerald", 8)]),
}
FLOOR_SHARE = 0.35            # a quarry floor carries this much of the ore a wall does
HEART = 0.04                  # share of a zone's ore that is a dense block
DENSE = {"coal": "coal_block", "copper": "raw_copper_block", "iron": "raw_iron_block", "redstone": "redstone_block",
         "gold": "raw_gold_block", "lapis": "lapis_block"}
LAMP = (39.5, 574.5)          # the Last Lamp's post (pillar.floor)
LIFT = (53.5, 543.5)          # where the lift sets down (pillar.lift, mark floor_lift)
ROCK = ("stone", "andesite", "tuff", "deepslate", "cobbled_deepslate", "blackstone", "smooth_basalt", "basalt")
DARK = ("deepslate", "cobbled_deepslate", "blackstone", "smooth_basalt", "basalt")


def _spread(a, axis, n):
    """Logical or of a with itself shifted by -n..n along an axis."""
    out = a.copy()
    for k in range(1, n + 1):
        lo = [slice(None)] * 3
        hi = [slice(None)] * 3
        lo[axis], hi[axis] = slice(k, None), slice(None, -k)
        out[tuple(lo)] |= a[tuple(hi)]
        out[tuple(hi)] |= a[tuple(lo)]
    return out


def _zones(P, sy):
    """zone -> function(y) -> 2D mask of the columns that belong to it at that height (None: not at this height)."""
    F1, F2, F3, F4 = P.F1, P.F2, P.F3, P.F4
    pier = (np.abs(P.DX) <= 9.5) & (P.UN >= 21.0)

    def terraces(y):
        if not (F1 + 8 <= y <= P.RIM + 3):
            return None
        return (P.R < 51.5) & ~pier

    def hall(name):
        h = P.HALLS[name]

        def at(y):
            if not (h["f"] <= y <= h["f"] + 5):
                return None
            return (np.abs(P.adiff(P.TH, h["th"])) < h["hw"] + 4) & (P.R > h["r1"] - 1) & (P.R < h["r2"] + 3)
        return at

    def sunder(y):
        if not (F3 <= y <= F3 + 5):
            return None
        line = P.CX - 2.2 * np.sin(P.UN / 15.0)
        return (np.abs(P.XI + 0.5 - line) < 9.0) & (P.UN > P.funnel(125) + P.LEDGE_W + 1) & (P.UN < 112)

    def last_lamp(y):
        if not (P.FLOOR <= y <= P.FLOOR + 5):
            return None
        d = np.hypot(P.XI + 0.5 - LAMP[0], P.ZI + 0.5 - LAMP[1])
        lift = np.hypot(P.XI + 0.5 - LIFT[0], P.ZI + 0.5 - LIFT[1])
        return (d > 6.0) & (d < 26.0) & (P.R > 9.0) & (lift > 8.0)

    zones = {"terraces": terraces, "sunder_cut": sunder, "last_lamp": last_lamp}
    for name in P.HALLS:
        zones[name] = hall(name)
    return zones


def build(w, P):
    """Put the ore in. Returns {zone: {ore: blocks}}; the same goes into w.ore for isle.json."""
    b = w.blocks
    sy, sz, sx = b.shape
    free, top = check.classify(w.palette)

    def cell(name):
        m = w.marks[name]
        return m["x"] - w.x0, m["y"] - w.y0, m["z"] - w.z0

    stand = np.zeros(b.shape, dtype=bool)
    for start in ("landing", "floor_lift"):
        for (x, z, h) in check.walk(b, None, free, top, cell(start)):
            stand[h // 2, z, x] = True
    base = _spread(_spread(stand, 2, 2), 1, 2)             # two blocks to every side
    near = base.copy()
    for k in (1, 2, 3):                                    # from the feet up to three blocks over them
        near[k:] |= base[:-k]
    is_free = free[b]
    openair = is_free & near
    rock_ids = np.array([w.id(n) for n in ROCK], dtype=np.uint16)
    rock = np.isin(b, rock_ids)
    side = np.zeros(b.shape, dtype=bool)                   # rock with reachable air beside or under it
    side[:, :, 1:] |= openair[:, :, :-1]
    side[:, :, :-1] |= openair[:, :, 1:]
    side[:, 1:, :] |= openair[:, :-1, :]
    side[:, :-1, :] |= openair[:, 1:, :]
    side[1:] |= openair[:-1]
    above = np.zeros(b.shape, dtype=bool)                  # rock one stands on or beside one's feet
    above[:-1] |= openair[1:]
    wall = rock & side
    floor = rock & above & ~side

    # Ore that is already there: only the lesson ore in the face of Wick's Bench may be. Anything else the plugin
    # would pay for (an ore, a dense block, an amethyst cluster used as decoration) is a mistake of the dressing.
    minable = np.isin(b, np.array([i for i, s in enumerate(w.palette) if _pays(s)], dtype=np.uint16))
    ys_, zs_, xs_ = np.nonzero(minable)
    bx, _, bz = cell("wicks_bench")
    lesson = np.hypot(xs_ - bx, zs_ - bz) < 20
    pocket = np.zeros(len(xs_), dtype=bool)
    if "crew_pocket" in w.marks:                           # and the pocket the tunnelling crew is driving at
        cx, _, cz = cell("crew_pocket")
        pocket = np.hypot(xs_ - cx, zs_ - cz) < 9
    stray = [(w.palette[b[y, z, x]], int(x + w.x0), int(y + w.y0), int(z + w.z0))
             for y, z, x in zip(ys_[~lesson & ~pocket], zs_[~lesson & ~pocket], xs_[~lesson & ~pocket])]

    vein = P.Noise3(P.SEED + 301, 5, 4)
    kind = P.Noise3(P.SEED + 302, 14, 9)
    dark_ids = np.array([w.id(n) for n in DARK], dtype=np.uint16)
    zones = _zones(P, sy)
    report = {}
    taken = np.zeros(b.shape, dtype=bool)
    for name, (share, table) in TABLE.items():
        ys, zs, xs, vv, kk, fl = [], [], [], [], [], []
        for yi in range(1, sy - 1):
            m = zones[name](yi + w.y0)
            if m is None:
                continue
            for layer, is_floor in ((wall[yi], False), (floor[yi], True)):
                sel = layer & m & ~taken[yi]
                zi, xi = np.nonzero(sel)
                if not len(zi):
                    continue
                ys.append(np.full(len(zi), yi))
                zs.append(zi)
                xs.append(xi)
                vv.append(vein.layer(yi)[zi, xi])
                kk.append(kind.layer(yi)[zi, xi])
                fl.append(np.full(len(zi), is_floor))
        if not ys:
            report[name] = {}
            continue
        ys, zs, xs = np.concatenate(ys), np.concatenate(zs), np.concatenate(xs)
        vv, kk, fl = np.concatenate(vv), np.concatenate(kk), np.concatenate(fl)
        cut_wall = np.quantile(vv[~fl], 1.0 - share) if (~fl).any() else 9.0
        cut_floor = np.quantile(vv[fl], 1.0 - share * FLOOR_SHARE) if fl.any() else 9.0
        ore = np.where(fl, vv > cut_floor, vv > cut_wall)
        ys, zs, xs, vv, kk = ys[ore], zs[ore], xs[ore], vv[ore], kk[ore]
        heart = np.quantile(vv, 1.0 - HEART) if len(vv) else 9.0
        total = float(sum(wgt for _, wgt in table))
        edges = np.quantile(kk, np.cumsum([wgt / total for _, wgt in table])[:-1]) if len(kk) else []
        which = np.searchsorted(edges, kk)
        counts = {}
        for i, (oname, _) in enumerate(table):
            pick = which == i
            if not pick.any():
                continue
            y_, z_, x_, v_ = ys[pick], zs[pick], xs[pick], vv[pick]
            dark = np.isin(b[y_, z_, x_], dark_ids)
            dense = (v_ > heart) & (oname in DENSE)
            plain, deep = w.id(oname + "_ore"), w.id("deepslate_" + oname + "_ore")
            ids = np.where(dark, deep, plain).astype(np.uint16)
            if oname in DENSE:
                ids = np.where(dense, w.id(DENSE[oname]), ids).astype(np.uint16)
            b[y_, z_, x_] = ids
            taken[y_, z_, x_] = True
            counts[oname] = int(pick.sum())
        report[name] = counts
    report["wicks_bench"] = {"lesson": int(lesson.sum())}
    report["crew_pocket"] = {"pocket": int(pocket.sum())}
    w.ore = report
    w.ore_stray = stray
    return report


def _pays(state):
    """Is this block ore for the Mining plugin (MiningBlocks.TYPES), plain stone and deepslate aside?"""
    n = state.split("[", 1)[0].replace("minecraft:", "")
    return n.endswith("_ore") or n in PAYS


PAYS = {"ancient_debris", "amethyst_cluster", "coal_block", "raw_copper_block", "copper_block", "raw_iron_block",
        "iron_block", "raw_gold_block", "gold_block", "redstone_block", "lapis_block", "diamond_block",
        "emerald_block", "netherite_block", "quartz_block"}

