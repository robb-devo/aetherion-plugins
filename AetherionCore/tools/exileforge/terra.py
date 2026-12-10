"""The island's body: a deep root under the plate, rough cliffs instead of a cut edge, islets that broke off.

Everything here only adds rock where there was air, outside and below the map: no cell of the built island is
taken away, so cellars, the lift's shaft and the hidden ways inside the rock stay as they are.
"""
import numpy as np
from scipy import ndimage

import core
import scan

sys_path_done = True
import noise  # noqa: E402  (isle toolkit, on the path through core)

ROCK = {"stone", "deepslate", "tuff", "andesite", "calcite", "smooth_sandstone", "sandstone", "dirt", "rooted_dirt",
        "coarse_dirt", "grass_block", "cobbled_deepslate", "smooth_basalt", "blackstone", "cobblestone", "gravel",
        "moss_block", "podzol", "mossy_cobblestone", "packed_mud", "magma_block", "basalt", "gilded_blackstone"}
MASONRY = {"smooth_sandstone", "sandstone", "calcite"}
HANG = {"pointed_dripstone", "hanging_roots", "glow_lichen", "vine", "mangrove_roots"}
# kept free of new rock: the line the arrival barge rides in on with the dock, the Maw's hole,
KEEP_FREE = [(146, 36, -14, 400, 400, 44), (-146, 40, 70, -108, 140, 104),
             (122, -64, 118, 204, 320, 208)]       # and the air over the far platform in the south-east


def noise3(x, y, z, scale, seed=0):
    """Smooth value noise in [0, 1] over a 3-D lattice (trilinear). x, y, z broadcastable arrays."""
    fx, fy, fz = np.asarray(x, np.float64) / scale[0], np.asarray(y, np.float64) / scale[1], \
        np.asarray(z, np.float64) / scale[2]
    x0, y0, z0 = np.floor(fx), np.floor(fy), np.floor(fz)
    tx, ty, tz = fx - x0, fy - y0, fz - z0
    tx, ty, tz = (t * t * (3 - 2 * t) for t in (tx, ty, tz))

    def c(dx, dy, dz):
        return noise.hash01(x0 + dx, y0 + dy, z0 + dz, seed)
    a = (c(0, 0, 0) * (1 - tx) + c(1, 0, 0) * tx) * (1 - tz) + (c(0, 0, 1) * (1 - tx) + c(1, 0, 1) * tx) * tz
    b = (c(0, 1, 0) * (1 - tx) + c(1, 1, 0) * tx) * (1 - tz) + (c(0, 1, 1) * (1 - tx) + c(1, 1, 1) * tx) * tz
    return a * (1 - ty) + b * ty


def strata(w, x, y, z):
    """The rock of the island by height, with wandering beds: ids for arrays of world coordinates."""
    wob = y + 5.0 * noise.fbm(x, z, 46, 3, seed=11) + 1.5 * noise.fbm(x, z, 9, 2, seed=12)
    h = noise.hash01(x, y, z, 21)
    out = np.full(np.broadcast(x, y, z).shape, w.id("stone"), np.uint16)

    def lay(mask, pairs):
        acc = 0.0
        for name, share in pairs:
            m = mask & (h >= acc) & (h < acc + share)
            out[m] = w.id(name)
            acc += share
    lay(wob >= 96, [("stone", 0.72), ("andesite", 0.22), ("cobblestone", 0.06)])
    band = ((wob % 23) < 2.2) & (wob >= 70)
    lay(band, [("calcite", 0.8), ("smooth_sandstone", 0.2)])
    lay((wob < 96) & (wob >= 58) & ~band, [("stone", 0.6), ("andesite", 0.14), ("tuff", 0.26)])
    t = np.clip((58 - wob) / 22.0, 0, 1)                                  # tuff gives way to deepslate
    mid = (wob < 58) & (wob >= 18)
    lay(mid & (h > t), [("tuff", 0.75), ("stone", 0.25)])
    lay(mid & (h <= t), [("deepslate", 0.8), ("cobbled_deepslate", 0.2)])
    seam = ((wob % 17) < 1.6) & (wob < 40)
    lay(seam, [("smooth_basalt", 0.7), ("tuff", 0.3)])
    low = wob < 18
    t2 = np.clip((18 - wob) / 30.0, 0, 1)
    lay(low & (h > t2 * 0.8), [("deepslate", 0.78), ("cobbled_deepslate", 0.22)])
    lay(low & (h <= t2 * 0.8), [("blackstone", 0.6), ("smooth_basalt", 0.4)])
    return out


def _keep_free(shape):
    m = np.zeros(shape, bool)
    for x1, y1, z1, x2, y2, z2 in KEEP_FREE:
        m[max(y1 - core.Y0, 0):y2 - core.Y0 + 1, max(z1 - core.Z0, 0):z2 - core.Z0 + 1,
          max(x1 - core.X0, 0):x2 - core.X0 + 1] = True
    return m


def survey(w):
    """What the body pass needs to know about the island as it stands."""
    names = w.names()
    B = w.blocks
    rock_t = np.isin(names, list(ROCK))
    hang_t = np.isin(names, list(HANG))
    solid = B != 0
    yy = np.arange(core.SY)[:, None, None]
    any_col = solid.any(0)
    low = np.where(any_col, np.argmax(solid, 0), -1)                    # lowest block of the column
    zz, xx = np.nonzero(any_col)
    low_id = B[low[zz, xx], zz, xx]
    natural_low = np.zeros(any_col.shape, bool)
    natural_low[zz, xx] = rock_t[low_id] | hang_t[low_id]
    rock = rock_t[B]
    foot = ndimage.binary_opening(natural_low, iterations=2)
    lab, n = ndimage.label(foot)
    if n:
        sizes = np.bincount(lab.ravel())
        keepers = [i for i in range(1, n + 1) if sizes[i] >= 300]
        foot = np.isin(lab, keepers)
    man = solid & ~rock & ~hang_t[B]
    bot = np.where(rock.any(0), np.argmax(rock, 0), -1)                  # lowest rock of the column
    top = np.where(rock.any(0), (rock * yy).max(0), -1)                  # highest rock of the column
    return dict(rock=rock, man=man, foot=foot, bot=bot, top=top, solid=solid)


def root(w, s, log=print):
    """A deep root under the plate: the old underside was a shallow cone; this one drops in a thick collar under
    the rim and goes down in keels and hanging spires."""
    foot, bot, top = s["foot"], s["bot"], s["top"]
    E = ndimage.distance_transform_edt(foot)
    zi, xi = np.mgrid[0:core.SZ, 0:core.SX]
    X, Z = xi + core.X0, zi + core.Z0
    plane = ndimage.gaussian_filter(np.where(foot, top, 0).astype(np.float64), 22)
    weight = ndimage.gaussian_filter(foot.astype(np.float64), 22)
    plane = plane / np.maximum(weight, 1e-3)                              # smooth height of the plate, in index
    n1 = noise.fbm(X, Z, 60, 4, seed=3)
    n2 = noise.fbm(X, Z, 18, 3, seed=4)
    depth = 15 + 9 * n2 + 36 * (1 - np.exp(-E / 17.0)) + 0.44 * E * (1.0 + 0.35 * n1)
    for kx, kz, kr, kd in ((-60, 0, 55, 30), (60, 50, 45, 20), (96, -112, 40, 16), (-30, -100, 50, 22),
                           (-95, 80, 38, 16), (-114, -166, 18, 10)):
        depth += kd * np.exp(-((X - kx) ** 2 + (Z - kz) ** 2) / (2.0 * kr * kr))
    target = plane - depth
    # hanging spires: cones under random points, longer towards the middle
    rng = np.random.default_rng(77)
    pts = []
    cand_z, cand_x = np.nonzero(foot & (E > 3))
    order = rng.permutation(len(cand_z))
    taken = np.zeros(foot.shape, bool)
    for k in order:
        z, x = int(cand_z[k]), int(cand_x[k])
        if taken[z, x]:
            continue
        gap = int(rng.integers(6, 13))
        taken[max(z - gap, 0):z + gap + 1, max(x - gap, 0):x + gap + 1] = True
        pts.append((z, x))
        if len(pts) >= 420:
            break
    spire = np.zeros(foot.shape)
    for z, x in pts:
        e = E[z, x]
        h = float(rng.uniform(5, 12) + min(e, 80) * rng.uniform(0.12, 0.42))
        if rng.random() < 0.12:
            h *= 1.7
        r = max(2.2, h / rng.uniform(3.2, 5.0))
        R = int(r) + 1
        z1, z2, x1, x2 = max(z - R, 0), min(z + R + 1, core.SZ), max(x - R, 0), min(x + R + 1, core.SX)
        dz, dx = np.mgrid[z1:z2, x1:x2]
        d = np.sqrt((dz - z) ** 2 + (dx - x) ** 2) / r
        spire[z1:z2, x1:x2] = np.maximum(spire[z1:z2, x1:x2], h * np.clip(1 - d, 0, 1) ** 1.35)
    # the world has a floor: what would reach below it is pressed together instead of being cut off flat
    room = np.maximum(plane - 9.0, 1.0)
    drop = depth + spire
    knee = 0.72 * room
    drop = np.where(drop > knee, knee + (room - knee) * np.tanh((drop - knee) / np.maximum(room - knee, 1e-3)), drop)
    target = plane - drop
    new_bot = np.where(foot, np.minimum(bot, np.floor(target).astype(np.int64)), bot)
    new_bot = np.clip(new_bot, 6, None)
    free = _keep_free(w.blocks.shape)
    # near anything built that hangs below the plate (chains, the Maw's pod) the old underside stays
    man_low = s["man"].copy()
    man_low &= (np.arange(core.SY)[:, None, None] < bot[None] + 2)
    blocked = ndimage.binary_dilation(man_low.any(0), iterations=4)
    added = 0
    zs, xs = np.nonzero(foot & (new_bot < bot) & ~blocked)
    for z, x in zip(zs.tolist(), xs.tolist()):
        a, b = int(new_bot[z, x]), int(bot[z, x])
        col = w.blocks[a:b, z, x]
        ok = (col == 0) & ~free[a:b, z, x]
        if not ok.any():
            continue
        ys = np.nonzero(ok)[0] + a
        col[ok] = strata(w, np.full(ys.shape, x + core.X0), ys + core.Y0, np.full(ys.shape, z + core.Z0))
        added += int(ok.sum())
    log("root: %d blocks under the plate, %d spires, lowest y %d" % (added, len(pts), int(new_bot[foot].min()) + core.Y0))
    return added


def cliffs(w, s, log=print):
    """Rough faces where the plate was cut straight: rock bulges out of the side walls in beds and ledges."""
    names = w.names()
    # sandstone and calcite are beds of the island's rock, and they are what the court built its walls of: above
    # the natural ground of their column they are masonry, and no rock grows out of masonry
    core_rock = np.isin(names, list(ROCK - MASONRY))[w.blocks]
    yy = np.arange(core.SY)[:, None, None]
    ground = np.where(core_rock.any(0), (core_rock * yy).max(0), -1)
    masonry = np.isin(names, list(MASONRY))[w.blocks] & (yy > ground[None])
    rock = w.where(lambda n: n in ROCK) & ~masonry
    y1, y2 = 20 - core.Y0, 150 - core.Y0
    sub = rock[y1:y2]
    dist = ndimage.distance_transform_edt(~sub, sampling=(1.35, 1.0, 1.0))
    yi, zi, xi = np.mgrid[y1:y2, 0:core.SZ, 0:core.SX].astype(np.int32)
    n = noise3(xi, yi, zi, (11.0, 4.5, 11.0), seed=31)
    beds = noise3(xi * 0, yi, zi * 0, (1.0, 3.0, 1.0), seed=32)              # some beds stand out along the whole face
    reach = 4.6 * np.clip(n - 0.42, 0, 1) * (0.55 + 0.9 * beds) + 0.9 * (n > 0.52)
    grow = (dist > 0) & (dist <= reach)
    # only on the island's side and underside: never above the rim, never against anything built, never where
    # somebody walks
    rim = ndimage.grey_dilation(ground, size=(9, 9))
    grow &= yi <= (rim[None] - 2)
    op_t = w.is_name(scan.is_open)
    B = w.blocks[y1:y2]
    built = ((B != 0) & ~np.isin(names, list(ROCK | HANG))[B]) | masonry[y1:y2]
    keep = ndimage.binary_dilation(built, iterations=3)
    op = op_t[B]
    stand = np.zeros_like(op)
    stand[1:-1] = op[1:-1] & op[2:] & ~op[:-2]
    walk = stand.copy()
    walk[1:] |= stand[:-1]
    walk[2:] |= stand[:-2]
    keep |= ndimage.binary_dilation(walk, iterations=2)
    grow &= ~keep & (B == 0) & ~_keep_free(w.blocks.shape)[y1:y2]
    # the crater's bowl and the Maw's throat keep their own walls
    for cx, cz, r in ((96, -112, 47), (-128, 100, 24)):
        grow &= ((xi + core.X0 - cx) ** 2 + (zi + core.Z0 - cz) ** 2 > r * r)
    # a bulge must hang on rock, not float: keep what connects to the old body
    lab, _n = ndimage.label(grow | sub)
    body_labels = np.unique(lab[sub])
    grow &= np.isin(lab, body_labels)
    ys, zs, xs = np.nonzero(grow)
    B[ys, zs, xs] = strata(w, xs + core.X0, ys + y1 + core.Y0, zs + core.Z0)
    log("cliffs: %d blocks of rock on the island's faces" % len(ys))
    return len(ys)


def islet(w, cx, cy, cz, r, depth, seed, flat=None):
    """A rock that broke off: a wandering outline, a flat or domed top at cy, a root below. Returns the top mask
    (z, x index arrays) for whoever plants it."""
    R = int(r * 1.5) + 3
    z1, x1 = cz - R - core.Z0, cx - R - core.X0
    zi, xi = np.mgrid[z1:z1 + 2 * R + 1, x1:x1 + 2 * R + 1]
    X, Z = xi + core.X0, zi + core.Z0
    ang = np.arctan2(Z - cz, X - cx)
    rad = np.sqrt((X - cx) ** 2 + (Z - cz) ** 2)
    edge = r * (1.0 + 0.28 * np.sin(ang * 2 + seed) + 0.16 * np.sin(ang * 3 + seed * 1.7)
                + 0.12 * np.sin(ang * 5 + seed * 0.6)) + 1.8 * noise.fbm(X, Z, 7, 2, seed=seed)
    inside = rad < edge
    t = np.clip(rad / np.maximum(edge, 1e-3), 0, 1)
    dome = (0 if flat else 2.2) * (1 - t ** 2) + 0.8 * noise.fbm(X, Z, 9, 2, seed=seed + 5)
    topy = np.round(cy + dome).astype(np.int64)
    under = depth * (1 - t ** 1.6) * (0.7 + 0.5 * noise.value(X, Z, 6, seed + 9)) + 2
    boty = np.round(cy - under).astype(np.int64)
    zs, xs = np.nonzero(inside)
    for z, x in zip(zs.tolist(), xs.tolist()):
        a, b = int(boty[z, x]) - core.Y0, int(topy[z, x]) - core.Y0
        gz, gx = z + z1, x + x1
        if not (0 <= gz < core.SZ and 0 <= gx < core.SX) or a < 1:
            continue
        col = w.blocks[a:b + 1, gz, gx]
        ys = np.arange(a, b + 1)
        mat = strata(w, np.full(ys.shape, gx + core.X0), ys + core.Y0, np.full(ys.shape, gz + core.Z0))
        ok = col == 0
        col[ok] = mat[ok]
        if w.blocks[b + 1, gz, gx] == 0:
            w.blocks[b, gz, gx] = w.id("grass_block")
            if b - 1 >= a:
                w.blocks[b - 1, gz, gx] = w.id("dirt")
    return zs + z1, xs + x1, topy[zs, xs]


def hangings(w, log=print):
    """Under every overhang of new rock: dripstone, hanging roots, a little glow lichen, and vines over the lips."""
    ch = w.changed()
    rock = w.where(lambda n: n in ROCK)
    new_rock = ch & rock
    under = np.zeros_like(new_rock)
    under[:-1] = new_rock[1:] & (w.blocks[:-1] == 0)
    ys, zs, xs = np.nonzero(under)
    h = noise.hash01(xs, ys, zs, 55)
    drip_tip = w.id("pointed_dripstone[thickness=tip,vertical_direction=down,waterlogged=false]")
    drip_fr = w.id("pointed_dripstone[thickness=frustum,vertical_direction=down,waterlogged=false]")
    drip_base = w.id("pointed_dripstone[thickness=base,vertical_direction=down,waterlogged=false]")
    roots = w.id("hanging_roots[waterlogged=false]")
    count = 0
    for x, y, z, r in zip(xs.tolist(), ys.tolist(), zs.tolist(), h.tolist()):
        if r < 0.05 and y >= 3 and not w.blocks[y - 2:y, z, x].any():
            w.blocks[y, z, x] = drip_base
            w.blocks[y - 1, z, x] = drip_fr
            w.blocks[y - 2, z, x] = drip_tip
            count += 1
        elif r < 0.11 and y >= 2 and w.blocks[y - 1, z, x] == 0:
            w.blocks[y, z, x] = drip_fr
            w.blocks[y - 1, z, x] = drip_tip
            count += 1
        elif r < 0.16:
            w.blocks[y, z, x] = drip_tip
            count += 1
        elif r < 0.22:
            w.blocks[y, z, x] = roots
            count += 1
    log("hangings: %d under the new rock" % count)
    return count
