"""What floats round the Exile: rocks that broke off the island (the big ones planted, some with a length of the
moorings' great chain still hanging under them), small debris between them, and water that pours out of the
cliffs and falls into the sky.

All of it stands outside the built island, off the line the arrival barge rides in on, and none of it can be
reached on foot.
"""
import math

import numpy as np
from scipy import ndimage

import core
import greens
import noise
import terra

# (x, y of the top, z, radius, depth of the root, chain under it)
ISLETS = [
    (168, 121, -158, 13, 24, True),
    (214, 96, -96, 9, 16, False),
    (246, 110, 134, 12, 22, True),
    (118, 88, 208, 10, 18, False),
    (30, 104, 226, 13, 22, False),
    (-82, 112, 208, 11, 20, True),
    (-176, 118, 152, 14, 26, False),
    (-214, 150, 36, 13, 24, True),
    (-208, 126, -62, 9, 16, False),
    (-178, 141, -118, 10, 18, False),
    (-46, 150, -222, 12, 22, True),
    (52, 128, -212, 11, 20, False),
    (118, 146, -206, 8, 15, False),
]
# where water pours out of the cliff: a point near the rim (the nearest fitting piece of cliff is taken)
FALLS = [(40, 176), (-28, 190), (-70, 172), (-172, 14), (22, -168), (-168, -30), (-62, -172)]
# the cog at the moorings: where her waterline's middle hangs, and how she is turned (quarter turns clockwise;
# 3 = bow to the north)
SHIP = (205, 70, 70, 3)
CHAIN = "polished_blackstone"


def chain_down(w, x, y, z, length):
    """A length of the moorings' great chain, hanging from (x, y, z) straight down: the map's own links (five
    wide, a link every four blocks, turned a quarter each time)."""
    i = w.id(CHAIN)
    B = w.blocks
    xi, zi = x - core.X0, z - core.Z0
    n = 0

    def put(dx, dy, dz):
        nonlocal n
        yy = y - dy - core.Y0
        if yy > 0 and B[yy, zi + dz, xi + dx] == 0:
            B[yy, zi + dz, xi + dx] = i
            n += 1
    for k in range(length):
        m = k % 8
        if m in (0, 4):
            for d in (-2, -1, 1, 2):
                put(d, k, 0)
                put(0, k, d)
        elif m in (1, 2, 3):
            put(0, k, -2)
            put(0, k, 2)
            if m != 2:
                for d in (-1, 0, 1):
                    put(d, k, 0)
        else:
            put(-2, k, 0)
            put(2, k, 0)
            if m != 6:
                for d in (-1, 0, 1):
                    put(0, k, d)
    return n


def ship(w, log=print):
    """A cog lies off the heads of the Sixteen Moorings, held by two hawsers and her anchor chains: the one build
    on the island that a builder made by hand (the cog "Frieda" by DieKalteHand, the ferry of Morningbell, read
    from the Tutorial module's ferry_cog.json; see README.md for the credit). Her sail carries the bell in gold.
    Nobody can board her: she lies fifteen blocks off the piers."""
    import json
    import os
    import build                                                # isle toolkit: turns block states
    path = os.path.join(core.TOOLKIT, "..", "..", "src", "main", "resources", "ferry_cog.json")
    with open(path, encoding="utf-8") as fh:
        cog = json.load(fh)
    cx, cy, cz, rot = SHIP
    n = 0
    for b in cog["boxes"]:
        st = build.turn_state(b["b"].replace("red_wool", "yellow_wool"), rot)
        for dx in range(b["sx"]):
            for dy in range(b["sy"]):
                for dz in range(b["sz"]):
                    lx, lz = b["x"] + dx, b["z"] + dz
                    for _ in range(rot):
                        lx, lz = -lz, lx                        # a quarter turn clockwise, seen from above
                    w.set(cx + lx, cy + b["y"] + dy, cz + lz, st)
                    n += 1
    B = w.blocks
    # two hawsers to the piers: from her side west to the nearest pier head, one fore and one aft
    lines = 0
    for zr in (range(cz - 16, cz - 3), range(cz + 3, cz + 16)):
        best = None
        for z in zr:
            for y in range(cy + 1, cy + 5):
                row = B[y - core.Y0, z - core.Z0]
                hull = [x for x in range(cx - 10, cx) if row[x - core.X0] != 0]
                if not hull:
                    continue
                x = min(hull) - 1
                run = []
                while x > cx - 40 and row[x - core.X0] == 0:
                    run.append(x)
                    x -= 1
                if x > cx - 40 and len(run) >= 6 and (best is None or len(run) < len(best[2])):
                    best = (y, z, run)
        if best:
            y, z, run = best
            for x in run:
                w.set(x, y, z, "chain[axis=x,waterlogged=false]")
            lines += 1
    for z in (cz - 9, cz + 8):
        col = B[:, z - core.Z0, cx - core.X0]
        low = int(np.argmax(col != 0))
        chain_down(w, cx, low + core.Y0 - 1, z, 26 + (z % 9))
    log("ship: the cog lies at the moorings (%d blocks, %d hawsers to the piers)" % (n, lines))


def islets(w, log=print):
    B = w.blocks
    free = terra._keep_free(B.shape)
    made = 0
    for idx, (cx, cy, cz, r, depth, chain) in enumerate(ISLETS):
        box = B[w.sl(cx - r - 6, cy - depth - 4, cz - r - 6, cx + r + 6, cy + 14, cz + r + 6)]
        if box.any() or free[w.sl(cx - r - 6, cy - depth - 4, cz - r - 6, cx + r + 6, cy + 14, cz + r + 6)].any():
            log("islet %d at %d %d %d: the place is taken, left out" % (idx, cx, cy, cz))
            continue
        zs, xs, tops = terra.islet(w, cx, cy, cz, r, depth, seed=40 + idx)
        made += 1
        # what grows on it
        rng = noise.Rng(900 + idx)
        want = 1 if r < 10 else 2 if r < 13 else 3
        placed = []
        for _try in range(40):
            if len(placed) >= want:
                break
            k = rng.int(0, len(zs) - 1)
            zi, xi, t = int(zs[k]), int(xs[k]), int(tops[k])
            x, z = xi + core.X0, zi + core.Z0
            if math.hypot(x - cx, z - cz) > r * 0.55 or any(math.hypot(x - p[0], z - p[1]) < 6 for p in placed):
                continue
            if B[t - core.Y0, zi, xi] != w.id("grass_block") or B[t + 1 - core.Y0, zi, xi] != 0:
                continue
            big = r >= 12 and not placed
            greens.tree(w, x, t + 1, z, rng.pick(["oak", "birch", "oak", "blossom"]) if not big else "oak",
                        rng.int(7, 9) if big else rng.int(4, 6), 4.6 if big else 3.0, seed=700 + idx * 7 + len(placed),
                        vines=big)
            placed.append((x, z))
        grass, fern = w.id("short_grass"), w.id("fern")
        flowers = [w.id(f) for f in ("oxeye_daisy", "cornflower", "azure_bluet", "poppy")]
        boulder = [w.id("stone"), w.id("andesite"), w.id("mossy_cobblestone")]
        for zi, xi, t in zip(zs.tolist(), xs.tolist(), tops.tolist()):
            ti = t - core.Y0
            if B[ti, zi, xi] != w.id("grass_block") or B[ti + 1, zi, xi] != 0:
                continue
            h = noise.hash01(xi, t, zi, 33 + idx)
            edge = math.hypot(xi + core.X0 - cx, zi + core.Z0 - cz) / r
            if edge > 0.75 and h < 0.16:
                B[ti + 1, zi, xi] = boulder[int(h * 100) % 3]
            elif h < 0.34:
                B[ti + 1, zi, xi] = grass
            elif h < 0.40:
                B[ti + 1, zi, xi] = fern
            elif h < 0.47:
                B[ti + 1, zi, xi] = flowers[int(h * 1000) % 4]
            elif edge > 0.6 and h > 0.93:
                B[ti + 1, zi, xi] = w.id("azalea_leaves[distance=1,persistent=true,waterlogged=false]")
        if chain:
            # from the lowest rock under the middle
            col = B[:, cz - core.Z0, cx - core.X0]
            low = int(np.argmax(col != 0))
            chain_down(w, cx, low + core.Y0 - 1, cz, 22 + (idx * 7) % 17)
    log("islets: %d rocks float round the island" % made)
    return made


def debris(w, log=print):
    """Small rocks in the air between the island and its islets."""
    B = w.blocks
    solid = (B != 0).any(0)
    near = ndimage.distance_transform_edt(~solid)
    free = terra._keep_free(B.shape).any(0)
    rng = np.random.default_rng(909)
    made = 0
    for _ in range(600):
        if made >= 46:
            break
        x = int(rng.integers(core.X0 + 30, core.X0 + core.SX - 30))
        z = int(rng.integers(core.Z0 + 30, core.Z0 + core.SZ - 30))
        d = near[z - core.Z0, x - core.X0]
        if not 9 <= d <= 44 or free[z - core.Z0 - 8:z - core.Z0 + 9, x - core.X0 - 8:x - core.X0 + 9].any():
            continue
        y = int(rng.integers(60, 150))
        r = float(rng.uniform(1.6, 4.2))
        R = int(r) + 2
        box = B[w.sl(x - R - 3, y - 3 * R - 3, z - R - 3, x + R + 3, y + R + 3, z + R + 3)]
        if box.any():
            continue
        for dy in range(-3 * R, R + 1):
            for dz in range(-R, R + 1):
                for dx in range(-R, R + 1):
                    ry = r * 0.7 if dy >= 0 else r * 2.2                    # a flat head, a long tooth below
                    q = (dx / r) ** 2 + (dz / r) ** 2 + (dy / ry) ** 2
                    if q < 1.0 - 0.3 * noise.hash01(x + dx, y + dy, z + dz, 12):
                        yy, zz, xx = y + dy - core.Y0, z + dz - core.Z0, x + dx - core.X0
                        B[yy, zz, xx] = terra.strata(w, np.array([x + dx]), np.array([y + dy]), np.array([z + dz]))[0]
        # grass on its head
        for dz in range(-R, R + 1):
            for dx in range(-R, R + 1):
                col = B[:, z + dz - core.Z0, x + dx - core.X0]
                top = y + R - core.Y0
                while top > y - core.Y0 - 1 and col[top] == 0:
                    top -= 1
                if col[top] != 0 and top >= y - core.Y0:
                    col[top] = w.id("grass_block")
                    if noise.hash01(x + dx, 5, z + dz, 13) < 0.3:
                        col[top + 1] = w.id("short_grass")
        made += 1
    log("debris: %d small rocks in the air" % made)
    return made


def falls(w, log=print):
    """Water out of the cliff. For each wanted point: the nearest stretch of three cliff columns side by side with
    open sky before them. A spring sits one block under the lip, the water falls from there to the bottom of the
    world; rock the body pass put in its way is cut back (a groove the water made)."""
    B, O = w.blocks, w.orig
    names = w.names()
    natural = np.isin(names, list(terra.ROCK))
    foot = (O != 0).any(0)                                           # the island as surveyed
    lab, _n = ndimage.label(~foot)
    sky = lab == lab[0, 0]                                           # the open sky round it (not the Maw's hole)
    zi_, xi_ = np.mgrid[0:core.SZ, 0:core.SX]
    calm = greens._free_of_arenas(xi_ + core.X0, zi_ + core.Z0)
    yy = np.arange(core.SY)[:, None, None]
    nat = natural[O]
    top_nat = np.where(nat.any(0), (nat * yy).max(0), -1)
    top_any = np.where((O != 0).any(0), ((O != 0) * yy).max(0), -1)
    built = (O != 0) & ~nat & ~np.isin(names, list(terra.HANG | {"short_grass", "fern", "vine"}))[O]
    built_near = ndimage.binary_dilation(built.any(0), iterations=4)
    free = terra._keep_free(B.shape).any(0)
    src, flow, fall = w.id("water[level=0]"), w.id("water[level=1]"), w.id("water[level=8]")
    done = 0
    for (px, pz) in FALLS:
        best = None
        for dz, dx in ((0, 1), (0, -1), (1, 0), (-1, 0)):               # the side the water leaves on
            tz, tx = (1, 0) if dx else (0, 1)                            # along the cliff
            z0, z1 = max(pz - 40 - core.Z0, 4), min(pz + 40 - core.Z0, core.SZ - 5)
            x0, x1 = max(px - 40 - core.X0, 4), min(px + 40 - core.X0, core.SX - 5)
            for zi in range(z0, z1):
                for xi in range(x0, x1):
                    ok = True
                    tops = []
                    for i in (-1, 0, 1):
                        nz, nx = zi + i * tz, xi + i * tx                # the cliff column
                        cz, cx = nz + dz, nx + dx                        # the open column before it
                        if not foot[nz, nx] or not sky[cz, cx] or not sky[cz + dz, cx + dx] or built_near[nz, nx] \
                                or free[cz, cx] or top_nat[nz, nx] != top_any[nz, nx] or not calm[nz, nx]:
                            ok = False
                            break
                        tops.append(int(top_nat[nz, nx]))
                    if not ok or max(tops) - min(tops) > 1 or min(tops) + core.Y0 < 100:
                        continue
                    d = math.hypot(xi + core.X0 - px, zi + core.Z0 - pz)
                    if best is None or d < best[0]:
                        best = (d, zi, xi, dz, dx, tz, tx, min(tops))
        if best is None:
            log("falls: no cliff fits near %d %d" % (px, pz))
            continue
        _d, zi, xi, dz, dx, tz, tx, top = best
        ys = top - 1                                                     # one block of lip stays over the spring
        n = 0
        for i in (-1, 0, 1):
            nz, nx = zi + i * tz, xi + i * tx
            B[ys, nz, nx] = src
            cz, cx = nz + dz, nx + dx
            B[ys, cz, cx] = flow
            for k in range(ys - 1, -1, -1):
                B[k, cz, cx] = fall
                n += 1
            # the cells either side of the fall and before it stay air, so the water has no ledge to spread on
            for (qz, qx) in ((cz + dz, cx + dx),):
                col = B[1:ys + 1, qz, qx]
                col[(col != 0) & (O[1:ys + 1, qz, qx] == 0)] = 0
        for i in (-2, 2):                                                 # and beside the outer two
            qz, qx = zi + i * tz + dz, xi + i * tx + dx
            col = B[1:ys + 1, qz, qx]
            col[(col != 0) & (O[1:ys + 1, qz, qx] == 0)] = 0
        done += 1
        log("falls: water leaves the cliff at %d %d %d and falls %d blocks" %
            (xi + core.X0, ys + core.Y0, zi + core.Z0, n // 3))
    return done
