"""The ground as blocks: rock in strata, soil, cover, roads, water and its falls.

  w = fill.ground(g)                  the whole box
  w = fill.ground(g, (x1, z1, x2, z2))    only a window of it (for a quick look at one district)

Rules of the main world that shape the palette (docs/mainisland/DESIGN.md, "What the ground is made of"):
- stone, deepslate, every ore and metal block can be mined on mmo-r (AetherionMining MiningBlocks), so the rock here
  is andesite, tuff, cobblestone, cobbled deepslate, basalt and blackstone. Ore only where the Shabby Mine shows it.
- nothing that changes by itself: no flowing water but the falls' own cells, sand and gravel only on a block,
  no ice or snow layers that a lamp could melt.
"""
import numpy as np
from scipy import ndimage

import noise
import plan as P
from land import (XI, ZI, SEED, fbm01, smooth, FREE, ROAD, STREET, PATH, RUINROAD, SITE, WATER, BANK, YARD, FIELD,
                  WALLLINE, BRIDGE)
from plan import X0, Z0, SX, SZ, Y0, SY, SEA
from world import World

S = SEED + 500

# rock by height: (from y, [(block, weight) ...]); the strata are warped and tilted, so the zones blend
ROCK = [
    (150, [("andesite", 5.0), ("tuff", 2.2), ("cobblestone", 1.5), ("calcite", 0.35)]),
    (40, [("andesite", 5.5), ("tuff", 2.4), ("cobblestone", 1.7), ("mossy_cobblestone", 0.4)]),
    (8, [("tuff", 4.5), ("andesite", 3.0), ("cobbled_deepslate", 2.4)]),
    (-999, [("cobbled_deepslate", 4.5), ("tuff", 2.0), ("smooth_basalt", 2.0), ("blackstone", 1.3)]),
]

# what a road is made of: (blocks that have a slab, soft blocks for the ragged edge)
ROADMIX = {
    ROAD: ([("cobblestone", 4), ("andesite", 3), ("stone_bricks", 1.6), ("mossy_cobblestone", 1.0),
            ("cracked_stone_bricks", 0.5)],
           [("coarse_dirt", 3), ("gravel", 2.5), ("dirt_path", 2), ("cobblestone", 2)]),
    STREET: ([("cobblestone", 4), ("andesite", 2.5), ("mossy_cobblestone", 1.2), ("stone_bricks", 0.8)],
             [("coarse_dirt", 3), ("dirt_path", 3), ("gravel", 2), ("cobblestone", 1.5)]),
    PATH: ([("cobblestone", 3), ("mossy_cobblestone", 1.5), ("andesite", 1.5)],
           [("dirt_path", 6), ("coarse_dirt", 2.5), ("gravel", 1.2), ("rooted_dirt", 0.8)]),
    RUINROAD: ([("cobblestone", 4), ("andesite", 2.6), ("mossy_cobblestone", 1.5), ("cracked_stone_bricks", 1.3),
                ("cobbled_deepslate", 0.8)],
               [("coarse_dirt", 4), ("gravel", 3), ("rooted_dirt", 1.5), ("cobbled_deepslate", 1.5)]),
}
SLAB = {"cobblestone": "cobblestone_slab", "andesite": "andesite_slab", "stone_bricks": "stone_brick_slab",
        "mossy_cobblestone": "mossy_cobblestone_slab", "cracked_stone_bricks": "stone_brick_slab",
        "cobbled_deepslate": "cobbled_deepslate_slab"}


def pick(w, weighted, r):
    """Block ids for an array r of numbers in [0, 1): the weighted list as shares of that range."""
    names = [n for n, _ in weighted]
    cum = np.cumsum([wt for _, wt in weighted], dtype=np.float64)
    cum /= cum[-1]
    ids = w.ids(names)
    return ids[np.minimum(np.searchsorted(cum, r, side="right"), len(names) - 1)]


def underside(g):
    """The island's lower face: an upside-down mountain range, deepest under Skyreach, with hanging teeth."""
    ed = g.ed
    T = 4 + 24 * (1 - np.exp(-ed / 6.0)) + 34 * (1 - np.exp(-ed / 70.0)) * (0.55 + 0.9 * fbm01(XI, ZI, 150, 3, S + 70))
    px, pz, _ = P.PEAK
    T += 58 * np.exp(-((XI - px) ** 2 + (ZI - pz) ** 2) / (2 * 95.0 ** 2))
    T += 22 * np.exp(-((XI - 12) ** 2 + (ZI + 150) ** 2) / (2 * 120.0 ** 2))
    sx, sz, _ = P.SINKHOLE
    T += 26 * np.exp(-((XI - sx) ** 2 + (ZI - sz) ** 2) / (2 * 60.0 ** 2))
    # a keel of rock under the Crypt's nave, so its window stands in a cliff and not over a hollow
    T += 16 * np.exp(-(((XI - sx - 30) / 11.0) ** 2 + ((ZI - sz - 1) / 9.0) ** 2) / 2)
    teeth = (1 - np.abs(noise.fbm(XI, ZI, 38, 4, S + 71))) ** 3.2 * 46 * smooth(ed, 5, 45)
    small = (1 - np.abs(noise.fbm(XI, ZI, 12, 3, S + 72))) ** 2 * 9 * smooth(ed, 2, 14)
    U = np.minimum(g.H, 66) - T - teeth - small
    return np.maximum(np.floor(U), Y0 + 2).astype(np.int32)


def cover(w, g):
    """Per column: the top block, the block under it, and how deep that soil goes."""
    H, Hf = g.H, g.Hf
    gz, gx = np.gradient(Hf)
    slope = np.hypot(gx, gz)
    g.slope = slope
    from scipy import ndimage
    drop = H - ndimage.minimum_filter(H, size=3)
    r1 = noise.hash01(XI, 1, ZI, S + 1)
    r2 = noise.hash01(XI, 2, ZI, S + 2)
    # patches, not salt and pepper: a small noise with a little dither decides what a cell of a mix is
    p1 = np.clip((noise.value(XI, ZI, 3.4, S + 6) - 0.16) / 0.68 * 0.82 + r1 * 0.18, 0, 0.999)
    p2 = np.clip((noise.value(XI, ZI, 2.8, S + 7) - 0.16) / 0.68 * 0.82 + r2 * 0.18, 0, 0.999)
    n_big = fbm01(XI, ZI, 40, 3, S + 3)
    n_mid = fbm01(XI, ZI, 11, 3, S + 4)
    n_fine = fbm01(XI, ZI, 4, 2, S + 5)

    grass, dirt = w.id("grass_block"), w.id("dirt")
    top = np.full((SZ, SX), grass, dtype=np.uint16)
    sub = np.full((SZ, SX), dirt, dtype=np.uint16)
    depth = (2 + np.floor(n_mid * 3)).astype(np.int32)
    rocky = np.zeros((SZ, SX), dtype=bool)

    # bare rock: steep ground, and the mountain above the tree line (patchy at first, then all of it)
    alpine = smooth(Hf, 128, 168)
    steep = slope > (1.15 - 0.35 * alpine + (n_mid - 0.5) * 0.5)
    rocky |= steep | (alpine > 0.25 + n_mid * 0.75)
    # scree: coarse dirt and gravel where grass gives way to rock
    fringe = ~rocky & ((slope > 0.8) | (alpine > 0.05 + n_mid * 0.5))
    top[fringe & (p1 < 0.36)] = w.id("coarse_dirt")
    top[fringe & (p1 > 0.86)] = w.id("gravel")
    depth[drop >= 4] = 1
    # trodden and mossy patches in the lowland, so no meadow is one flat green
    low = ~rocky & ~fringe
    top[low & (n_big > 0.66) & (n_fine > 0.6) & (p1 < 0.7)] = w.id("coarse_dirt")
    top[low & (n_big < 0.3) & (n_fine > 0.58)] = w.id("moss_block")

    # snow on Skyreach: the cap above 176, tongues down the gullies
    snow = (Hf > 170 + (n_mid - 0.5) * 22) & (slope < 2.4)
    g.snow = snow & g.land

    # the Borderlands: dead ground, in three broad kinds that fray into each other (never a speckle of seven
    # blocks): bare earth, ash and grit on the swells, and the last sick grass in the hollows and along the wall
    b = g.border & ~rocky
    zone = fbm01(XI, ZI, 52, 3, S + 8) + (r1 - 0.5) * 0.07
    earth = pick(w, [("coarse_dirt", 7), ("rooted_dirt", 2.2), ("packed_mud", 0.8)], p1)
    ash = pick(w, [("tuff", 4), ("gravel", 3.4), ("coarse_dirt", 1.6), ("cobbled_deepslate", 0.9)], p2)
    sick = pick(w, [("grass_block", 3.4), ("coarse_dirt", 3.4), ("podzol", 1.1), ("moss_block", 0.3)], p1)
    wall_near = 1 - smooth(g.border_sd, 3, 22)
    waste = np.where(zone > 0.6, ash, np.where(zone < 0.3 + 0.16 * wall_near, sick, earth))
    # beyond the Last Gate the ground comes back: wind-shorn heath down the reach
    heath = pick(w, [("grass_block", 6.5), ("coarse_dirt", 1.5), ("moss_block", 1.0), ("podzol", 0.8)], p1)
    out = smooth(XI, P.LAST_X + 5, P.LAST_X + 30)
    waste = np.where(r1 * 0.55 + n_fine * 0.45 < out * 1.1, heath, waste)
    edge_in = smooth(g.border_sd, 0, 10)
    top = np.where(b & (r2 < edge_in), waste, top)
    g.waste_zone = zone

    # the bay's beach
    shore = -g.bay_sd
    beach = g.main & ~g.bay & (shore < 7.5 + (n_mid - 0.5) * 5) & (Hf < SEA + 2.4) & (g.harbour_sd < -3)
    top[beach] = pick(w, [("sand", 7), ("gravel", 1.6), ("coarse_dirt", 0.6)], p1)[beach]
    sub[beach] = w.id("sand")
    depth[beach] = 2
    g.beach = beach

    # banks of rivers and lakes
    bank = g.land & (g.water < -900) & (g.river_d < 2.2 + n_fine * 1.6) & ~rocky
    bk = bank & (n_fine > 0.42)
    top[bk] = pick(w, [("gravel", 3), ("coarse_dirt", 3.4), ("sand", 0.5), ("mud", 1.4)], p2)[bk]
    g.use[bank & (g.use == FREE)] = BANK
    # the water's edge itself: the shelves are gravel, mud and sand, the lips part grass and part stone
    open_ground = np.isin(g.use, (FREE, BANK)) & g.land & (g.water < -900) & ~beach
    shelf = g.shelf & open_ground
    top[shelf] = pick(w, [("grass_block", 2.0), ("coarse_dirt", 2.0), ("gravel", 3.2), ("sand", 1.0), ("mud", 1.5),
                          ("clay", 0.5)], p2)[shelf]
    sub[shelf] = w.id("gravel")
    lv3 = ndimage.maximum_filter(g.water, size=3, mode="nearest")
    lip = open_ground & ~g.shelf & (lv3 > -900) & (g.H == lv3 + 1) & ~rocky
    top[lip] = pick(w, [("grass_block", 4.6), ("coarse_dirt", 1.2), ("gravel", 0.8), ("andesite", 1.3),
                        ("mossy_cobblestone", 1.4), ("cobblestone", 0.8)], p1)[lip]
    g.lip = lip

    # under water
    wet = g.water > -900
    bed = pick(w, [("gravel", 4), ("sand", 3), ("clay", 1.6), ("coarse_dirt", 1.2)], p1)
    seabed = pick(w, [("sand", 5), ("gravel", 2.2), ("clay", 1.0), ("andesite", 0.9)], np.clip(n_fine * 0.6 + r1 * 0.4, 0, 0.999))
    top = np.where(wet, np.where(g.bay, seabed, bed), top)
    sub = np.where(wet, np.where(g.bay, w.id("sand"), w.id("gravel")), sub)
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
            if kind == PATH:                                                  # trodden earth in patches
                top = np.where(m, path_top(w, g, rocky, Hf), top)
                continue
            hard, soft = ROADMIX[kind]
            mid = g.road_e < 0.72                                             # 0 on the centre line, 1 at the edge
            if kind == RUINROAD:
                mid = mid & (n_mid > 0.24)
            hard_ids, soft_ids = pick(w, hard, np.clip(p1 * 0.7 + rr * 0.3, 0, 0.999)), pick(w, soft, p2)
            use_hard = mid | g.half                                           # a slab needs a block it is made of
            top = np.where(m, np.where(use_hard, hard_ids, soft_ids), top)
            ragged = m & ~use_hard & (g.road_e > 0.86) & (r1 < 0.35) & (kind != ROAD) & ~g.border
            top = np.where(ragged, grass, top)
        sub = np.where(on, w.id("coarse_dirt"), sub)
        depth = np.where(on, 2, depth)
        rocky &= ~on

    g.rocky = rocky
    g.cover_top, g.cover_sub, g.cover_depth = top, sub, depth
    return top, sub, depth


def path_top(w, g, rocky, Hf):
    """A foot path's top block, for every cell: trodden earth (dirt path) with coarse earth in long patches toward
    its edges, a little gravel in patches and grass nibbling at the very edge in clumps; behind the wall packed mud
    and coarse earth (the paths there are trodden, not made); on bare rock coarse earth with gravel, and high on the
    mountain, among the snow, grey scree with a little coarse earth. Patches, never a speckle: a cell none of whose
    path neighbours has its block takes theirs."""
    e = g.road_e
    a = fbm01(XI, ZI, 6, 2, S + 21)
    c = fbm01(XI, ZI, 9, 2, S + 22)
    dp, cd, gv, gr, pm = (w.id(n) for n in ("dirt_path", "coarse_dirt", "gravel", "grass_block", "packed_mud"))
    low = np.where((e > 0.45) & (a > 0.6), cd, dp)
    low = np.where(c > 0.8, gv, low)
    low = np.where((e > 0.86) & (a < 0.24), gr, low)
    waste = np.where(c > 0.82, gv, np.where(a > 0.56, cd, pm))
    rock = np.where(c > 0.6, gv, cd)
    scree = np.where(c < 0.3, cd, gv)
    out = np.where(g.border, waste, np.where(Hf > 150, scree, np.where(rocky, rock, low))).astype(np.uint16)
    on = g.use == PATH
    for _ in range(3):
        pad = np.pad(np.where(on, out, 0).astype(np.int64), 1, constant_values=-1)
        nb = np.stack([pad[1:-1, 2:], pad[1:-1, :-2], pad[2:, 1:-1], pad[:-2, 1:-1]])
        mine = np.pad(on, 1, constant_values=False)
        pn = np.stack([mine[1:-1, 2:], mine[1:-1, :-2], mine[2:, 1:-1], mine[:-2, 1:-1]])
        alone = on & (pn.sum(axis=0) >= 3) & ~((nb == out[None].astype(np.int64)) & pn).any(axis=0)
        if not alone.any():
            break
        take = np.where(pn[0], nb[0], np.where(pn[1], nb[1], np.where(pn[2], nb[2], nb[3])))
        out = np.where(alone, take, out).astype(np.uint16)
    return out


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
    H, U, land, water = g.H[sl], g.U[sl], g.land[sl], g.water[sl]
    top, sub, depth, rocky, snow = top[sl], sub[sl], depth[sl], g.rocky[sl], g.snow[sl]
    snow = snow & ~np.isin(g.use[sl], (ROAD, STREET, PATH, RUINROAD))      # a path through the snow is trodden clear
    xi, zi = XI[sl], ZI[sl]
    warp = 9 * noise.fbm(xi, zi, 70, 3, S + 80) + 2.5 * noise.fbm(xi, zi, 14, 2, S + 81) + xi * 0.05 + zi * 0.03
    b = w.blocks
    wid = w.id("water")
    snow_id = w.id("snow_block")
    bounds = np.array([z[0] for z in ROCK])            # descending
    y_lo = max(int(U[land].min()), Y0) if land.any() else Y0
    y_hi = int(max(H[land].max(), water.max())) if land.any() else Y0
    # No raw earth walls: soil that would show its side (a neighbour's ground, or its bed, lies lower) is rock.
    # A bank, a ledge, a road's cutting then reads as stone with a cap of grass, as a builder would face it.
    # Under water too: a bank is rock down to the bed, the water is clear enough to see it.
    lvl = np.where(g.land, g.H, -999).astype(np.int32)
    pad = np.pad(lvl, 1, mode="edge")
    low4 = np.minimum(np.minimum(pad[:-2, 1:-1], pad[2:, 1:-1]), np.minimum(pad[1:-1, :-2], pad[1:-1, 2:]))[sl]
    for y in range(y_lo, min(y_hi, Y0 + SY - 1) + 1):
        layer = b[y - Y0]
        solid = land & (y <= H) & (y >= U)
        if solid.any():
            band = np.floor((y + warp) / 4.0).astype(np.int64)
            r_band = noise.hash01(band, 0, 7, S + 82)
            blot = noise.value(xi + y * 0.9, zi - y * 0.6, 3.2, S + 83)
            r_cell = noise.hash01(xi, y, zi, S + 84)
            ye = y + warp * 0.6 + (r_cell - 0.5) * 5
            zone = np.searchsorted(-bounds, -ye, side="left")            # index of the zone this cell lies in
            zone = np.minimum(zone, len(ROCK) - 1)
            rock = np.zeros(H.shape, dtype=np.uint16)
            for k in np.unique(zone[solid]):
                m = zone == k
                main = pick(w, ROCK[k][1], r_band)
                alt = pick(w, ROCK[k][1], r_cell)
                rock[m] = np.where(blot > 0.68, alt, main)[m]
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
          "mud_bricks": "mud_brick", "deepslate_bricks": "deepslate_brick", "bricks": "brick"}


# the stone of a path's steps: one for the whole path (cobblestone where none is named)
STEP_STONE = {"whisper_path": "mossy_cobblestone", "hermit_path": "mossy_cobblestone", "cape_path": "mossy_cobblestone",
              "shrine_path": "mossy_cobblestone"}


def steps(w, g):
    """Where a foot path or the King's Road rises a whole block, the upper cell's top is a stair, facing up the way:
    nobody has to jump on a made path. A foot path's steps stand in rows straight across it (land.grade_paths): each
    stair faces along the axis its stretch runs on, and a path's steps are all one stone. The King's Road lies
    broken, its steps are found cell by cell. (Main roads and streets rise in half steps: slabs.)"""
    from build import stair
    sl = g.wsl
    H = g.H[sl]
    b = w.blocks
    n = 0
    axis = getattr(g, "path_axis", None)
    if axis is not None:
        axis, pid = axis[sl], g.path_id[sl]
        dry = (g.water[sl] < -900) & g.land[sl]
        slab = g.half[sl]                                                # a slab on a block a block lower: half a step
        sz, sx = H.shape
        zz, xx = np.nonzero((g.use[sl] == PATH) & (axis >= 0))
        ids = {}
        for z, x in zip(zz.tolist(), xx.tolist()):
            h = int(H[z, x])
            dx, dz = (1, 0) if axis[z, x] == 0 else (0, 1)
            low = []
            for sgn in (-1, 1):
                qz, qx = z + sgn * dz, x + sgn * dx
                low.append(0 <= qz < sz and 0 <= qx < sx and bool(dry[qz, qx]) and int(H[qz, qx]) == h - 1
                           and not slab[qz, qx])
            if low[0] == low[1]:                                          # level, or a hump one cell wide
                continue
            face = ("east" if dx else "south") if low[0] else ("west" if dx else "north")
            key = (int(pid[z, x]), face)
            if key not in ids:
                mat = STEP_STONE.get(g.path_names[key[0]], "cobblestone") if key[0] >= 0 else "cobblestone"
                ids[key] = w.id(stair(mat, face))
            b[h - Y0, z, x] = ids[key]
            n += 1
        on = (g.use[sl] == RUINROAD) | ((g.use[sl] == PATH) & (axis < 0))
    else:
        on = np.isin(g.use[sl], (PATH, RUINROAD))
    sz, sx = on.shape
    names = {}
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
            continue                                          # a hump one cell wide: leave the block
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
            z0, x0 = z + max(-dz, 0), x + max(-dx, 0)          # the upper cell
            z1, x1 = z0 + dz, x0 + dx                          # the lower one
            top_w, low_w = int(water[z0, x0]), int(water[z1, x1])
            b[low_w + 1 - Y0:top_w - Y0, z1, x1] = fall
            b[top_w - Y0, z1, x1] = lip
            # the upper cell is a sill: no deep water right at the edge
            hy = int(H[z0, x0])
            if hy < top_w - 1:
                b[hy + 1 - Y0:top_w - Y0, z0, x0] = b[hy - Y0, z0, x0]
            key = (top_w, low_w)
            seen.setdefault(key, []).append((x1 + w.x0, z1 + w.z0))
    for (hi_w, lo_w), cells in sorted(seen.items()):
        g.falls.append(dict(high=hi_w, low=lo_w, cells=len(cells), x=sum(c[0] for c in cells) / len(cells),
                            z=sum(c[1] for c in cells) / len(cells)))


def biomes(w, g):
    """Biomes only tint grass, leaves and water here. All of them are warm enough that nothing freezes or snows."""
    sl = g.wsl
    q = lambda a: a[sl][::4, ::4]
    w.set_biome("minecraft:plains")
    w.set_biome("minecraft:forest", q(XI > 150) & q(ZI < -110))
    w.set_biome("minecraft:old_growth_spruce_taiga", (q(XI) < -150) & (q(ZI) < -250))
    w.set_biome("minecraft:meadow", (q(XI) > 110) & (q(ZI) < -300))
    w.set_biome("minecraft:savanna", q(g.border))
    w.set_biome("minecraft:warm_ocean", q(g.bay))
