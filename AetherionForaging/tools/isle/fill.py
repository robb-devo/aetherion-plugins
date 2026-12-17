"""The ground as blocks: rock in strata, soil, cover, roads, water and its falls (the main island's fill, with
each forest's own rock and ground).

  w = fill.ground(g)                      the whole box
  w = fill.ground(g, (x1, z1, x2, z2))    only a window of it (for a quick look at one forest)

The main world's rules shape the palette (docs/mainisland/DESIGN.md, "What the ground is made of"): stone,
deepslate, every ore and metal block can be mined on mmo-r, so the rock is andesite, tuff, calcite, diorite,
cobblestone, cobbled deepslate, basalt, blackstone and, on Sunscar, terracotta; nothing that changes by itself (no
snow layers, no ice, sand and gravel only on a block); every biome warm enough that nothing freezes or snows.
"""
import numpy as np
from scipy import ndimage

import noise
import plan as P
from land import (XI, ZI, SEED, fbm01, smooth, FREE, ROAD, STREET, PATH, RUINROAD, SITE, WATER, BANK, YARD, FIELD,
                  WALLLINE, BRIDGE, RING1, RING2, SUMMIT, SPINE, GORGE, CLEFT, SHELF, ISLET)
from plan import X0, Z0, SX, SZ, Y0, SY
from world import World

S = SEED + 500

# rock per region: [(block, weight) ...]; band: the strata's thickness (Sunscar's are thin and crisp)
ROCKS = {
    "vale": ([("andesite", 5.0), ("tuff", 2.2), ("cobblestone", 1.6), ("mossy_cobblestone", 0.8)], 4.0),
    "frost": ([("andesite", 4.0), ("calcite", 2.4), ("diorite", 1.6), ("tuff", 1.2)], 4.0),
    "crown": ([("andesite", 3.4), ("mossy_cobblestone", 2.4), ("tuff", 2.0), ("cobblestone", 1.0)], 4.0),
    "sun": ([("terracotta", 4.0), ("red_terracotta", 2.2), ("orange_terracotta", 2.0), ("white_terracotta", 1.0),
             ("light_gray_terracotta", 1.2), ("brown_terracotta", 1.4), ("yellow_terracotta", 0.7)], 2.0),
    "gloam": ([("tuff", 4.0), ("cobbled_deepslate", 2.6), ("andesite", 1.4), ("mossy_cobblestone", 1.2)], 4.0),
    "brine": ([("tuff", 3.0), ("andesite", 3.0), ("packed_mud", 1.2), ("mossy_cobblestone", 1.6)], 4.0),
    "blossom": ([("calcite", 3.0), ("andesite", 3.0), ("diorite", 1.6), ("tuff", 1.0)], 4.0),
    "summit": ([("andesite", 4.0), ("tuff", 2.5), ("mossy_cobblestone", 1.4), ("calcite", 0.6)], 4.0),
    "spine": ([("andesite", 4.0), ("tuff", 2.4), ("calcite", 1.2), ("mossy_cobblestone", 1.0)], 3.0),
    "deep": ([("cobbled_deepslate", 4.5), ("tuff", 2.0), ("smooth_basalt", 2.0), ("blackstone", 1.3)], 5.0),
}
REGION = ["vale", "frost", "crown", "sun", "gloam", "brine", "blossom", "summit", "spine", "deep"]
CODE_REGION = {1: "frost", 2: "blossom", 3: "sun", 4: "vale", 5: "gloam", 6: "brine", 7: "crown"}

ROADMIX = {
    ROAD: ([("cobblestone", 4), ("andesite", 3), ("stone_bricks", 1.4), ("mossy_cobblestone", 1.2),
            ("cracked_stone_bricks", 0.5)],
           [("coarse_dirt", 3), ("gravel", 2.0), ("dirt_path", 2.5), ("cobblestone", 2)]),
    STREET: ([("cobblestone", 4), ("andesite", 2.5), ("mossy_cobblestone", 1.4), ("stone_bricks", 0.8)],
             [("coarse_dirt", 3), ("dirt_path", 3), ("gravel", 1.6), ("cobblestone", 1.5)]),
    PATH: ([("cobblestone", 3), ("mossy_cobblestone", 1.5), ("andesite", 1.5)],
           [("dirt_path", 6), ("coarse_dirt", 2.5), ("gravel", 1.0), ("rooted_dirt", 0.8)]),
    RUINROAD: ([("cobblestone", 4), ("andesite", 2.6), ("mossy_cobblestone", 1.5)],
               [("coarse_dirt", 4), ("gravel", 3), ("rooted_dirt", 1.5)]),
}
# Sunscar's road is laid in its own red stone, Frostpine's in pale stone
ROADMIX_SUN = ([("smooth_red_sandstone", 3), ("red_sandstone", 2.4), ("cut_red_sandstone", 1.2), ("terracotta", 1.0)],
               [("coarse_dirt", 3), ("red_sand", 2), ("terracotta", 1.5)])
SLAB = {"cobblestone": "cobblestone_slab", "andesite": "andesite_slab", "stone_bricks": "stone_brick_slab",
        "mossy_cobblestone": "mossy_cobblestone_slab", "cracked_stone_bricks": "stone_brick_slab",
        "cobbled_deepslate": "cobbled_deepslate_slab", "smooth_red_sandstone": "smooth_red_sandstone_slab",
        "red_sandstone": "red_sandstone_slab", "cut_red_sandstone": "cut_red_sandstone_slab",
        "terracotta": "smooth_red_sandstone_slab", "calcite": "andesite_slab", "diorite": "diorite_slab",
        "polished_andesite": "polished_andesite_slab", "tuff": "tuff_slab", "mud_bricks": "mud_brick_slab"}


def pick(w, weighted, r):
    """Block ids for an array r of numbers in [0, 1): the weighted list as shares of that range."""
    names = [n for n, _ in weighted]
    cum = np.cumsum([wt for _, wt in weighted], dtype=np.float64)
    cum /= cum[-1]
    ids = w.ids(names)
    return ids[np.minimum(np.searchsorted(cum, r, side="right"), len(names) - 1)]


def regions(g):
    """Which rock list every column uses (index into REGION)."""
    reg = np.zeros((SZ, SX), dtype=np.uint8)
    for code, name in CODE_REGION.items():
        reg[g.forest == code] = REGION.index(name)
    reg[g.part == SUMMIT] = REGION.index("summit")
    reg[g.part == SPINE] = REGION.index("spine")
    # the rocks off the rim and the shelves take the forest they hang beside
    near = (g.forest == 0) & np.isin(g.part, (SHELF, ISLET))
    if near.any():
        idx = ndimage.distance_transform_edt(g.forest == 0, return_distances=False, return_indices=True)
        nf = g.forest[idx[0], idx[1]]
        for code, name in CODE_REGION.items():
            reg[near & (nf == code)] = REGION.index(name)
    return reg


def underside(g):
    """The isle's lower face: an upside-down mountain, deepest under the Old Heart, with hanging teeth."""
    ed = g.ed
    T = 4 + 22 * (1 - np.exp(-ed / 6.0)) + 30 * (1 - np.exp(-ed / 60.0)) * (0.55 + 0.9 * fbm01(XI, ZI, 120, 3, S + 70))
    hx, hz = P.HEART
    T += 50 * np.exp(-((XI - hx) ** 2 + (ZI - hz) ** 2) / (2 * 75.0 ** 2))
    teeth = (1 - np.abs(noise.fbm(XI, ZI, 30, 4, S + 71))) ** 3.2 * 38 * smooth(ed, 5, 40)
    small = (1 - np.abs(noise.fbm(XI, ZI, 10, 3, S + 72))) ** 2 * 8 * smooth(ed, 2, 12)
    U = np.minimum(g.H, 92) - T - teeth - small
    # behind each hanging pool the isle's own rock reaches down past the pool's floor: the fall runs down a cliff
    # face into the pool, and the pool's inner side is that face (no gap where the underside turns in)
    for name, m in getattr(g, "shelves", {}).items():
        wy = g.shelf_water[name]
        dist = ndimage.distance_transform_edt(~m)
        floor = wy - 5 - small * 0.3
        U = np.where(g.main & (dist < 14), np.minimum(U, floor + (U - floor).clip(0) * smooth(dist, 3, 13)), U)
    # the shelves and loose rocks: a thin crown of rock each
    thin = np.isin(g.part, (SHELF, ISLET))
    U = np.where(thin, g.H - 3 - 9 * smooth(ed, 0, 4) - teeth * 0.25, U)
    return np.maximum(np.floor(U), Y0 + 2).astype(np.int32)


def cover(w, g):
    """Per column: the top block, the block under it, and how deep that soil goes."""
    H, Hf = g.H, g.Hf
    gz, gx = np.gradient(Hf)
    slope = np.hypot(gx, gz)
    g.slope = slope
    drop = H - ndimage.minimum_filter(H, size=3)
    r1 = noise.hash01(XI, 1, ZI, S + 1)
    r2 = noise.hash01(XI, 2, ZI, S + 2)
    p1 = np.clip((noise.value(XI, ZI, 3.4, S + 6) - 0.16) / 0.68 * 0.82 + r1 * 0.18, 0, 0.999)
    p2 = np.clip((noise.value(XI, ZI, 2.8, S + 7) - 0.16) / 0.68 * 0.82 + r2 * 0.18, 0, 0.999)
    n_big = fbm01(XI, ZI, 40, 3, S + 3)
    n_mid = fbm01(XI, ZI, 11, 3, S + 4)
    n_fine = fbm01(XI, ZI, 4, 2, S + 5)
    f = g.forest
    part = g.part

    def broad(where, scale, seed, jitter):
        """A field for pick() in broad patches (scale) with ragged edges (jitter), ranked over `where` so the
        weights are the shares."""
        v = (1 - jitter) * fbm01(XI, ZI, scale, 3, S + 90 + seed) + jitter * noise.value(XI, ZI, 3.0, S + 110 + seed)
        out = np.zeros(v.shape)
        if where.any():
            order = np.argsort(np.argsort(v[where]))
            out[where] = order / float(max(len(order), 1))
        return np.clip(out, 0, 0.999)

    grass, dirt = w.id("grass_block"), w.id("dirt")
    top = np.full((SZ, SX), grass, dtype=np.uint16)
    sub = np.full((SZ, SX), dirt, dtype=np.uint16)
    depth = (2 + np.floor(n_mid * 3)).astype(np.int32)
    rocky = np.zeros((SZ, SX), dtype=bool)

    # bare rock: steep ground, the spine, the gorge's walls; scree where grass gives way to rock
    steep = slope > (1.2 + (n_mid - 0.5) * 0.5)
    rocky |= steep | (part == SPINE) | (drop >= 5)
    fringe = ~rocky & (slope > 0.8)
    top[fringe & (p1 < 0.36)] = w.id("coarse_dirt")
    top[fringe & (p1 > 0.86)] = w.id("gravel")
    depth[drop >= 4] = 1
    open_ = ~rocky & ~fringe

    # each forest's ground: what its trees stand in and what its pet habitat claims
    def mix(code, weighted, rr=p1, where=None):
        m = (f == code) & open_ if where is None else where
        top[m] = pick(w, weighted, rr)[m]

    vale = (f == 4) & open_
    top[vale & (n_big > 0.66) & (n_fine > 0.6) & (p1 < 0.7)] = w.id("coarse_dirt")
    top[vale & (n_big < 0.3) & (n_fine > 0.58)] = w.id("moss_block")
    mix(1, [("snow_block", 7), ("podzol", 1.2), ("coarse_dirt", 0.8), ("grass_block", 0.6)])
    mix(7, [("grass_block", 5.5), ("moss_block", 2.2), ("podzol", 1.4), ("rooted_dirt", 0.9)])
    # Sunscar: broad drifts of ground, not a speckle: grass in the hollows' band, coarse dirt, then red sand and
    # bare terracotta, ranked over the forest so the shares hold
    sun = (f == 3) & open_
    mix(3, [("grass_block", 2.4), ("coarse_dirt", 3.0), ("rooted_dirt", 0.4), ("red_sand", 1.8), ("terracotta", 0.8)],
        rr=broad(sun, 22, 9, 0.16))
    mix(5, [("podzol", 3.6), ("grass_block", 2.4), ("coarse_dirt", 1.8), ("moss_block", 1.6), ("rooted_dirt", 1.0)])
    mix(6, [("mud", 4.0), ("grass_block", 2.6), ("moss_block", 1.6), ("packed_mud", 0.6), ("clay", 0.4)])
    mix(2, [("grass_block", 7.0), ("moss_block", 0.8), ("podzol", 0.6), ("coarse_dirt", 0.4)])
    summit = (part == SUMMIT) & open_
    top[summit] = pick(w, [("grass_block", 7), ("moss_block", 2.2), ("rooted_dirt", 0.5), ("podzol", 0.3)],
                       broad(summit, 10, 10, 0.12))[summit]
    sub[(f == 3)] = w.id("terracotta")
    sub[(f == 6)] = w.id("mud")
    # snow lies in Frostpine only: a cap on the ground and on the rock where it is not too steep
    snow = (f == 1) & g.land & (slope < 2.2) & ((n_mid > 0.22) | (H > 124))
    g.snow = snow & ~np.isin(g.use, (ROAD, STREET, PATH, RUINROAD, BRIDGE))
    # the gorge's floor: stones and gravel
    gor = (part == GORGE) & ~rocky
    top[gor] = pick(w, [("gravel", 3), ("cobblestone", 2), ("andesite", 2), ("mossy_cobblestone", 1.2)], p2)[gor]

    # banks of rivers and lakes
    bank = g.land & (g.water < -900) & (g.river_d < 2.2 + n_fine * 1.6) & ~rocky
    bk = bank & (n_fine > 0.42)
    top[bk] = pick(w, [("gravel", 3), ("coarse_dirt", 3.4), ("mud", 1.6), ("moss_block", 1.0)], p2)[bk]
    g.use[bank & (g.use == FREE)] = BANK
    open_ground = np.isin(g.use, (FREE, BANK)) & g.land & (g.water < -900)
    shore = g.shore & open_ground
    top[shore] = pick(w, [("grass_block", 2.0), ("coarse_dirt", 2.0), ("gravel", 3.2), ("mud", 1.8), ("clay", 0.6)],
                      p2)[shore]
    sub[shore] = w.id("gravel")
    lv3 = ndimage.maximum_filter(g.water, size=3, mode="nearest")
    lip = open_ground & ~g.shore & (lv3 > -900) & (g.H == lv3 + 1) & ~rocky
    top[lip] = pick(w, [("grass_block", 4.6), ("coarse_dirt", 1.2), ("gravel", 0.8), ("andesite", 1.3),
                        ("mossy_cobblestone", 1.4), ("cobblestone", 0.8)], p1)[lip]
    g.lip = lip

    # under water
    wet = g.water > -900
    bed = pick(w, [("gravel", 4), ("sand", 2), ("clay", 1.6), ("coarse_dirt", 1.2), ("mud", 1.0)], p1)
    mudbed = pick(w, [("mud", 5), ("clay", 1.6), ("gravel", 1.0)], p1)
    top = np.where(wet, np.where(f == 6, mudbed, bed), top)
    sub = np.where(wet, w.id("gravel"), sub)
    depth = np.where(wet, 2, depth)
    rocky &= ~wet

    # roads
    kinds = (ROAD, STREET, PATH, RUINROAD)
    on = np.isin(g.use, kinds)
    if on.any():
        rr = np.clip(n_fine * 0.55 + r1 * 0.45, 0, 0.999)
        for kind in kinds:
            m = g.use == kind
            if not m.any():
                continue
            hard, soft = ROADMIX[kind]
            mid = g.road_e < (0.72 if kind != PATH else 0.2)
            if kind == PATH:
                mid = mid & (r2 < 0.25)
            hard_ids, soft_ids = pick(w, hard, np.clip(p1 * 0.7 + rr * 0.3, 0, 0.999)), pick(w, soft, p2)
            sun_hard, sun_soft = pick(w, ROADMIX_SUN[0], np.clip(p1 * 0.7 + rr * 0.3, 0, 0.999)), pick(w, ROADMIX_SUN[1], p2)
            hard_ids = np.where(f == 3, sun_hard, hard_ids)
            soft_ids = np.where(f == 3, sun_soft, soft_ids)
            use_hard = mid | g.half
            if kind == PATH:
                scree_ids = pick(w, [("andesite", 3), ("cobblestone", 3), ("gravel", 2.2), ("tuff", 1.2)], p2)
                soft_ids = np.where(rocky, scree_ids, soft_ids)
            top = np.where(m, np.where(use_hard, hard_ids, soft_ids), top)
            ragged = m & ~use_hard & (g.road_e > 0.86) & (r1 < 0.35) & (kind != ROAD) & (f != 3) & (f != 1)
            top = np.where(ragged, grass, top)
        sub = np.where(on, w.id("coarse_dirt"), sub)
        depth = np.where(on, 2, depth)
        rocky &= ~on

    g.rocky = rocky
    g.cover_top, g.cover_sub, g.cover_depth = top, sub, depth
    return top, sub, depth


def ground(g, window=None):
    if window is None:
        wx0, wz0, wsx, wsz = X0, Z0, SX, SZ
    else:
        x1, z1, x2, z2 = window
        wx0, wz0 = (x1 // 16) * 16, (z1 // 16) * 16
        wsx, wsz = ((x2 + 16) // 16) * 16 - wx0, ((z2 + 16) // 16) * 16 - wz0
    w = World(wx0, wz0, wsx, wsz, Y0, SY)
    g.window = (wx0, wz0, wx0 + wsx - 1, wz0 + wsz - 1)
    sl = (slice(wz0 - Z0, wz0 - Z0 + wsz), slice(wx0 - X0, wx0 - X0 + wsx))
    g.wsl = sl

    g.U = underside(g)
    top, sub, depth = cover(w, g)
    g.region = regions(g)
    H, U, land, water = g.H[sl], g.U[sl], g.land[sl], g.water[sl]
    top, sub, depth, rocky, snow = top[sl], sub[sl], depth[sl], g.rocky[sl], g.snow[sl]
    reg = g.region[sl]
    xi, zi = XI[sl], ZI[sl]
    warp = 9 * noise.fbm(xi, zi, 70, 3, S + 80) + 2.5 * noise.fbm(xi, zi, 14, 2, S + 81) + xi * 0.04 + zi * 0.03
    flat_warp = 1.6 * noise.fbm(xi, zi, 60, 2, S + 85)                  # Sunscar's bands stay nearly level
    b = w.blocks
    wid = w.id("water")
    snow_id = w.id("snow_block")
    y_lo = max(int(U[land].min()), Y0) if land.any() else Y0
    y_hi = int(max(H[land].max(), water.max())) if land.any() else Y0
    lvl = np.where(g.land, g.H, -999).astype(np.int32)
    pad = np.pad(lvl, 1, mode="edge")
    low4 = np.minimum(np.minimum(pad[:-2, 1:-1], pad[2:, 1:-1]), np.minimum(pad[1:-1, :-2], pad[1:-1, 2:]))[sl]
    regs = [k for k in range(len(REGION)) if (reg[land] == k).any()]
    deep_k = REGION.index("deep")
    sun_k = REGION.index("sun")
    for y in range(y_lo, min(y_hi, Y0 + SY - 1) + 1):
        layer = b[y - Y0]
        solid = land & (y <= H) & (y >= U)
        if solid.any():
            blot = noise.value(xi + y * 0.9, zi - y * 0.6, 3.2, S + 83)
            r_cell = noise.hash01(xi, y, zi, S + 84)
            depth_below = H - y
            k_here = np.where((depth_below > 26 + 10 * r_cell) | (y < 40), deep_k, reg)
            rock = np.zeros(H.shape, dtype=np.uint16)
            for k in set(regs) | {deep_k}:
                m = solid & (k_here == k)
                if not m.any():
                    continue
                lst, band_h = ROCKS[REGION[k]]
                wv = flat_warp if k == sun_k else warp
                band = np.floor((y + wv) / band_h).astype(np.int64)
                r_band = noise.hash01(band, k, 7, S + 82)
                main = pick(w, lst, r_band)
                alt = pick(w, lst, r_cell)
                rock[m] = np.where((blot > 0.7) & (k != sun_k), alt, main)[m]
            d = H - y
            ids = np.where((d >= 1) & (d <= depth) & ~rocky & (y <= low4), sub, rock)
            ids = np.where((d == 0) & ~rocky, top, ids)
            ids = np.where((d <= 1) & snow, snow_id, ids)
            layer[solid] = ids[solid]
        wet = (water > -900) & (y > H) & (y <= water)
        if wet.any():
            layer[wet] = wid
    slabs(w, g)
    steps(w, g)
    falls(w, g)
    biomes(w, g)
    return w


def slabs(w, g):
    """Half steps of the roads: a slab of the block it lies on."""
    sl = g.wsl
    zz, xx = np.nonzero(g.half[sl] & np.isin(g.use[sl], (ROAD, STREET, PATH, RUINROAD)))
    b = w.blocks
    H = g.H[sl]
    names = {}
    for z, x in zip(zz.tolist(), xx.tolist()):
        y = int(H[z, x])
        i = int(b[y - Y0, z, x])
        s = names.get(i)
        if s is None:
            base = w.palette[i].replace("minecraft:", "").split("[")[0]
            s = names[i] = w.id(SLAB.get(base, "cobblestone_slab") + "[type=bottom]")
        b[y + 1 - Y0, z, x] = s


STAIRS = {"cobblestone": "cobblestone", "mossy_cobblestone": "mossy_cobblestone", "andesite": "andesite",
          "stone_bricks": "stone_brick", "mossy_stone_bricks": "mossy_stone_brick", "polished_andesite": "polished_andesite",
          "cobbled_deepslate": "cobbled_deepslate", "tuff_bricks": "tuff_brick", "polished_tuff": "polished_tuff",
          "mud_bricks": "mud_brick", "deepslate_bricks": "deepslate_brick", "bricks": "brick",
          "smooth_red_sandstone": "smooth_red_sandstone", "red_sandstone": "red_sandstone",
          "cut_red_sandstone": "red_sandstone", "diorite": "diorite", "tuff": "tuff"}


def steps(w, g):
    """Where a foot path rises a whole block, the upper cell's top is a stair, facing up the way."""
    from build import stair
    sl = g.wsl
    on = np.isin(g.use[sl], (PATH, RUINROAD))
    H = g.H[sl]
    b = w.blocks
    sz, sx = on.shape
    names = {}
    n = 0
    zz, xx = np.nonzero(on)
    for z, x in zip(zz.tolist(), xx.tolist()):
        h = int(H[z, x])
        cand = []
        for face, (dx, dz) in (("east", (1, 0)), ("west", (-1, 0)), ("south", (0, 1)), ("north", (0, -1))):
            bz, bx, fz, fx = z - dz, x - dx, z + dz, x + dx
            if not (0 <= bz < sz and 0 <= bx < sx and on[bz, bx] and int(H[bz, bx]) == h - 1):
                continue
            ahead = 0 <= fz < sz and 0 <= fx < sx and on[fz, fx] and int(H[fz, fx]) >= h
            cand.append((0 if ahead else 1, face))
        if not cand:
            continue
        faces = {f for _, f in cand}
        if ("east" in faces and "west" in faces) or ("north" in faces and "south" in faces):
            continue
        face = sorted(cand)[0][1]
        i = int(b[h - Y0, z, x])
        mat = names.get(i)
        if mat is None:
            base = w.palette[i].replace("minecraft:", "").split("[")[0]
            mat = names[i] = STAIRS.get(base, "cobblestone")
        b[h - Y0, z, x] = w.id(stair(mat, face))
        n += 1
    g.path_steps = n


def falls(w, g):
    """Where water lies next to lower water it falls: a curtain in the lower column, a thin lip on top of it."""
    sl = g.wsl
    water, H = g.water[sl], g.H[sl]
    fall, lip = w.id("water[level=8]"), w.id("water[level=1]")
    b = w.blocks
    g.falls = []
    seen = {}
    for dz, dx in ((0, 1), (0, -1), (1, 0), (-1, 0)):
        hi = water[max(-dz, 0):water.shape[0] - max(dz, 0), max(-dx, 0):water.shape[1] - max(dx, 0)]
        lo = water[max(dz, 0):water.shape[0] - max(-dz, 0), max(dx, 0):water.shape[1] - max(-dx, 0)]
        zz, xx = np.nonzero((hi > -900) & (lo > -900) & (lo < hi))
        for z, x in zip(zz.tolist(), xx.tolist()):
            z0, x0 = z + max(-dz, 0), x + max(-dx, 0)
            z1, x1 = z0 + dz, x0 + dx
            top_w, low_w = int(water[z0, x0]), int(water[z1, x1])
            b[low_w + 1 - Y0:top_w - Y0, z1, x1] = fall
            b[top_w - Y0, z1, x1] = lip
            hy = int(H[z0, x0])
            if hy < top_w - 1:
                b[hy + 1 - Y0:top_w - Y0, z0, x0] = b[hy - Y0, z0, x0]
            key = (top_w, low_w)
            seen.setdefault(key, []).append((x1 + w.x0, z1 + w.z0))
    for (hi_w, lo_w), cells in sorted(seen.items()):
        g.falls.append(dict(high=hi_w, low=lo_w, cells=len(cells), x=sum(c[0] for c in cells) / len(cells),
                            z=sum(c[1] for c in cells) / len(cells)))
    rim_falls(w, g)


def rim_falls(w, g):
    """Where a river reaches the rim it falls off the isle: a curtain down the cliff to the hanging pool below (or,
    with no pool under it, to the underside's edge, where it ends in the void as the Landing Falls are seen)."""
    sl = g.wsl
    water, land = g.water[sl], g.land[sl]
    b = w.blocks
    fall, lip = w.id("water[level=8]"), w.id("water[level=1]")
    U = g.U[sl]
    n = 0
    for dz, dx in ((0, 1), (0, -1), (1, 0), (-1, 0)):
        src = water[max(-dz, 0):water.shape[0] - max(dz, 0), max(-dx, 0):water.shape[1] - max(dx, 0)]
        off = ~land[max(dz, 0):land.shape[0] - max(-dz, 0), max(dx, 0):land.shape[1] - max(-dx, 0)]
        zz, xx = np.nonzero((src > -900) & off)
        for z, x in zip(zz.tolist(), xx.tolist()):
            z0, x0 = z + max(-dz, 0), x + max(-dx, 0)
            z1, x1 = z0 + dz, x0 + dx
            top_w = int(water[z0, x0])
            # how far down: to the first solid block or water below in that column (a shelf), else 40 blocks
            col = b[:top_w - Y0, z1, x1]
            nz = np.nonzero(col)[0]
            if not nz.size or Y0 + int(nz[-1]) < top_w - 64:
                g.__dict__.setdefault("rim_falls_open", []).append((x1 + w.x0, z1 + w.z0))
                continue                                            # nothing under it: check.py reports it
            bottom = Y0 + int(nz[-1])
            b[bottom + 1 - Y0:top_w - Y0, z1, x1] = fall
            b[top_w - Y0, z1, x1] = lip
            n += 1
    g.rim_fall_cells = n


BIOME = {1: "minecraft:old_growth_pine_taiga", 2: "minecraft:cherry_grove", 3: "minecraft:savanna_plateau",
         4: "minecraft:forest", 5: "minecraft:dark_forest", 6: "minecraft:mangrove_swamp", 7: "minecraft:jungle"}


def biomes(w, g):
    """Each forest's own biome (grass, leaves and water take its tint). All are warm enough at their height that
    nothing freezes or snows (old growth pine taiga, the coldest, stays above 0.15 below y 150)."""
    sl = g.wsl
    q = lambda a: a[sl][::4, ::4]
    w.set_biome("minecraft:forest")
    fo = g.forest.copy()
    zero = fo == 0
    if zero.any():
        idx = ndimage.distance_transform_edt(zero, return_distances=False, return_indices=True)
        fo = fo[idx[0], idx[1]]
    for code, name in BIOME.items():
        w.set_biome(name, q(fo == code))
    w.set_biome("minecraft:flower_forest", q(np.isin(g.part, (SUMMIT,))))
