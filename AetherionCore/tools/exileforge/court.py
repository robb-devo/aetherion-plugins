"""The great octagon north of the castle becomes the Sun Court: the web of the floor stays, the loose blocks
that lay on it go, and in its middle stands the court's armillary: a dais of three steps round the lodestone, four
white pylons that carry the horizon ring, the meridian and the tilted ring of the sun's road inside it, the sun
itself hanging in the middle. Round it sixteen standing stones, one for each realm (three of them broken), and
eight planted beds with a seat round each.

Nothing of the plugins stands on the octagon (no rift ground, no Faded, no book), so only the map changes here.
"""
import math

import numpy as np
from scipy import ndimage

import core
import greens
import noise

CX, CZ = -22, -108                     # the lodestone's column
FLOOR = 142                            # the paving; one stands at 143
SPHERE_Y = 162                         # the middle of the rings
RING = 13.0


def _cells(w, x1, y1, z1, x2, y2, z2):
    return w.blocks[w.sl(x1, y1, z1, x2, y2, z2)]


def clear_old(w, log=print):
    """The blocks that lay on the paving (seven big ones and the old plinth) go; the paving under them is closed."""
    names = w.names()
    B = w.blocks
    zi, xi = np.mgrid[0:core.SZ, 0:core.SX]
    r = np.sqrt((xi + core.X0 - CX) ** 2 + (zi + core.Z0 - CZ) ** 2)
    y1 = FLOOR + 1 - core.Y0
    sub = B[y1:y1 + 12]
    ours = np.isin(names, ["smooth_sandstone", "chiseled_sandstone", "polished_tuff", "smooth_quartz",
                           "smooth_quartz_slab", "polished_blackstone", "polished_blackstone_bricks",
                           "polished_blackstone_brick_stairs", "gilded_blackstone", "lodestone", "cut_sandstone",
                           "smooth_sandstone_slab", "cracked_stone_bricks", "smooth_sandstone_stairs"])[sub]
    solid = ours & (r < 46)[None]
    lab, n = ndimage.label(solid, structure=np.ones((3, 3, 3)))
    gone = 0
    for i, sl in enumerate(ndimage.find_objects(lab), 1):
        part = lab[sl] == i
        if part.sum() < 70:
            continue                                     # the small rubble near the south rim stays
        sub[sl][part] = 0
        gone += int(part.sum())
    hole = (B[FLOOR - core.Y0] == 0) & (r < 46)
    B[FLOOR - core.Y0][hole] = w.id("polished_tuff")
    log("sun court: %d blocks of the old loose stones and plinth taken away" % gone)


def _ring(w, normal, radius, thick, pick, cy=SPHERE_Y):
    """A ring round the sphere's middle in the plane with this normal. pick(angle) names the block."""
    n = np.array(normal, float)
    n /= np.linalg.norm(n)
    a = np.array([0.0, 1.0, 0.0]) if abs(n[1]) < 0.9 else np.array([1.0, 0.0, 0.0])
    u = np.cross(n, a)
    u /= np.linalg.norm(u)
    v = np.cross(n, u)
    R = int(radius + thick + 2)
    count = 0
    for dy in range(-R, R + 1):
        for dz in range(-R, R + 1):
            for dx in range(-R, R + 1):
                d = np.array([dx, dy, dz], float)
                h = d @ n
                q = d - h * n
                ql = math.sqrt(q @ q)
                if (ql - radius) ** 2 + h * h < thick * thick:
                    ang = math.atan2(q @ v, q @ u)
                    w.set(CX + dx, cy + dy, CZ + dz, pick(ang, (dx, dy, dz)))
                    count += 1
    return count


def _accent(ang, n, width=0.07):
    """True on n evenly spaced marks of a ring."""
    t = (ang / (2 * math.pi) * n) % 1.0
    return min(t, 1 - t) < width * n / 16.0


def armillary(w, log=print):
    R1, R2, R3 = RING + 0.6, RING - 4.6, RING - 8.6          # the three steps of the dais
    D = int(RING) + 3
    # ---- the dais: three round steps
    for dz in range(-D, D + 1):
        for dx in range(-D, D + 1):
            r = math.hypot(dx, dz)
            x, z = CX + dx, CZ + dz
            if r <= R1 + 1.2:
                w.set(x, FLOOR, z, "smooth_quartz")
            if r <= R1:
                mark = abs(r - (RING - 2.0)) < 0.5
                w.set(x, FLOOR + 1, z, ("gilded_blackstone" if _accent(math.atan2(dz, dx), 16, 0.11) else
                                        "polished_blackstone") if mark else "smooth_quartz")
            elif r <= R1 + 1.2:
                w.set(x, FLOOR + 1, z, "smooth_quartz_slab[type=bottom,waterlogged=false]")
            if r <= R2:
                w.set(x, FLOOR + 2, z, "polished_blackstone" if abs(r - (R2 - 1.2)) < 0.55 else "smooth_quartz")
            elif r <= R2 + 1.0:
                w.set(x, FLOOR + 2, z, "smooth_quartz_slab[type=bottom,waterlogged=false]")
            if r <= R3:
                w.set(x, FLOOR + 3, z, "polished_blackstone_bricks" if r > R3 - 1.1 else "polished_blackstone")
            elif r <= R3 + 1.0:
                w.set(x, FLOOR + 3, z, "polished_blackstone_brick_slab[type=bottom,waterlogged=false]")
    # the heart: the lodestone the old plinth carried, a short column on it up to the rings
    w.set(CX, FLOOR + 3, CZ, "polished_blackstone")
    w.set(CX, FLOOR + 4, CZ, "lodestone")
    for dx, dz, f in ((1, 0, "west"), (-1, 0, "east"), (0, 1, "north"), (0, -1, "south")):
        w.set(CX + dx, FLOOR + 4, CZ + dz,
              "polished_blackstone_brick_stairs[facing=%s,half=bottom,shape=straight,waterlogged=false]" % f)
    w.set(CX, FLOOR + 5, CZ, "gilded_blackstone")
    w.set(CX, FLOOR + 6, CZ, "quartz_pillar[axis=y]")
    w.set(CX, FLOOR + 7, CZ, "chiseled_quartz_block")
    # ---- four pylons under the horizon ring
    off = int(round(RING / math.sqrt(2)))
    top = SPHERE_Y - 1
    for sx in (-1, 1):
        for sz in (-1, 1):
            for ox in (off, off + 1):
                for oz in (off, off + 1):
                    x, z = CX + sx * ox, CZ + sz * oz
                    for y in range(FLOOR + 2, top + 1):
                        k = y - FLOOR
                        st = "polished_blackstone_bricks" if k <= 3 else "chiseled_quartz_block" if k == 4 \
                            or y == top - 1 else "gold_block" if y == top else "quartz_pillar[axis=y]"
                        w.set(x, y, z, st)
            # a plinth step round each pylon's foot
            for ox in range(off - 1, off + 3):
                for oz in range(off - 1, off + 3):
                    x, z = CX + sx * ox, CZ + sz * oz
                    if w.get_id(x, FLOOR + 2, z) == 0:
                        w.set(x, FLOOR + 2, z, "polished_blackstone_brick_slab[type=bottom,waterlogged=false]")
    # ---- the rings
    def horizon(ang, d):
        return "gold_block" if _accent(ang, 16) else "waxed_oxidized_cut_copper"

    def meridian(ang, d):
        return "gold_block" if _accent(ang, 8, 0.05) else "waxed_weathered_cut_copper"

    def road(ang, d):
        return "gold_block" if _accent(ang, 12, 0.06) else "waxed_cut_copper"
    n = _ring(w, (0, 1, 0), RING, 1.0, horizon)
    n += _ring(w, (1, 0, 0), RING, 0.85, meridian)
    tilt = math.radians(34)
    n += _ring(w, (0, math.cos(tilt), math.sin(tilt)), RING - 2.6, 0.8, road)
    # ---- the sun, hanging on the axis
    sun = 3.3
    for dy in range(-4, 5):
        for dz in range(-4, 5):
            for dx in range(-4, 5):
                d = math.sqrt(dx * dx + dy * dy + dz * dz)
                if d <= sun:
                    gold = d > sun - 1.0 and noise.hash01(dx + 50, dy + 50, dz + 50, 7) < 0.28
                    w.set(CX + dx, SPHERE_Y + dy, CZ + dz, "gold_block" if gold else "ochre_froglight[axis=y]")
    for y in range(FLOOR + 8, SPHERE_Y + int(RING)):
        if w.get_id(CX, y, CZ) == 0:
            w.set(CX, y, CZ, "chain[axis=y,waterlogged=false]")
    w.set(CX, SPHERE_Y + int(RING) + 1, CZ, "gold_block")
    w.set(CX, SPHERE_Y + int(RING) + 2, CZ, "lightning_rod[facing=up,powered=false,waterlogged=false]")
    log("sun court: the armillary stands (%d ring blocks, the sun at y %d)" % (n, SPHERE_Y))


def stones(w, log=print):
    """Sixteen standing stones on a ring, each turned to the middle; three are broken and their heads lie by."""
    R = 31.0
    broken = {3, 9, 14}
    for i in range(16):
        ang = (i + 0.5) / 16 * 2 * math.pi
        x, z = int(round(CX + R * math.cos(ang))), int(round(CZ + R * math.sin(ang)))
        along_x = abs(math.sin(ang)) > abs(math.cos(ang))             # the long side lies across the ray
        cells = [(x, z), (x + 1, z)] if along_x else [(x, z), (x, z + 1)]
        tall = 3 if i in broken else 6 + (i % 3 == 0)
        for (px, pz) in cells:
            if w.get_id(px, FLOOR + 1, pz) != 0:
                continue
            w.set(px, FLOOR + 1, pz, "chiseled_sandstone")
            for k in range(2, tall + 1):
                w.set(px, FLOOR + k, pz, "cut_sandstone" if k == tall - 1 and i not in broken else "smooth_sandstone")
            if i not in broken:
                w.set(px, FLOOR + tall + 1, pz, "smooth_sandstone_slab[type=bottom,waterlogged=false]")
        if i in broken:
            w.set(cells[0][0], FLOOR + tall + 1, cells[0][1], "smooth_sandstone_slab[type=bottom,waterlogged=false]")
            # the head lies outward of the stone
            ox, oz = int(round(2.6 * math.cos(ang))), int(round(2.6 * math.sin(ang)))
            for j, (px, pz) in enumerate(cells):
                for k in range(3):
                    qx, qz = px + ox + (k if not along_x else 0) * (1 if ox >= 0 else -1), \
                        pz + oz + (k if along_x else 0) * (1 if oz >= 0 else -1)
                    if w.get_id(qx, FLOOR + 1, qz) == 0:
                        w.set(qx, FLOOR + 1, qz, "cut_sandstone" if k == 1 else "smooth_sandstone")
        else:
            # a gold mark in the paving before each stone
            gx, gz = int(round(CX + (R - 2.5) * math.cos(ang))), int(round(CZ + (R - 2.5) * math.sin(ang)))
            w.set(gx, FLOOR, gz, "gilded_blackstone")
    log("sun court: sixteen standing stones on a ring of %d, three broken" % R)


def beds(w, log=print):
    """Eight round beds between the rays, a seat round each, a tree in each. Returns the lamp posts set between
    them: [x, y, z, key, yaw, size]."""
    R = 41.0
    made = 0
    for i in range(8):
        ang = (i + 0.5) / 8 * 2 * math.pi
        bx, bz = int(round(CX + R * math.cos(ang))), int(round(CZ + R * math.sin(ang)))
        box = _cells(w, bx - 4, FLOOR + 1, bz - 4, bx + 4, FLOOR + 9, bz + 4)
        if box.any() or (_cells(w, bx - 4, FLOOR, bz - 4, bx + 4, FLOOR, bz + 4) == 0).any():
            continue                                     # a way in, a wall or the rim is here: no bed
        for dz in range(-3, 4):
            for dx in range(-3, 4):
                r = math.hypot(dx, dz)
                x, z = bx + dx, bz + dz
                if r <= 2.3:
                    w.set(x, FLOOR + 1, z, "grass_block[snowy=false]")
                elif r <= 3.3:
                    f = ("east" if dx > 0 else "west") if abs(dx) >= abs(dz) else ("south" if dz > 0 else "north")
                    opp = {"east": "west", "west": "east", "south": "north", "north": "south"}[f]
                    w.set(x, FLOOR + 1, z, "smooth_sandstone_stairs[facing=%s,half=bottom,waterlogged=false]" % opp)
        w.set(bx, FLOOR, bz, "dirt")
        greens.tree(w, bx, FLOOR + 2, bz, "blossom" if i % 2 == 0 else "birch", 6, 3.4, seed=300 + i)
        for dx, dz in ((1, 1), (-1, 1), (1, -1), (-1, -1), (2, 0), (-2, 0), (0, 2), (0, -2)):
            h = noise.hash01(bx + dx, 3, bz + dz, 11)
            if w.get_id(bx + dx, FLOOR + 2, bz + dz) == 0:
                w.set(bx + dx, FLOOR + 2, bz + dz, ["oxeye_daisy", "white_tulip", "cornflower", "short_grass",
                                                     "short_grass", "fern"][int(h * 6)])
        made += 1
    posts = []
    for i in range(8):
        ang = i / 8 * 2 * math.pi + math.pi / 8 * 0.0
        px, pz = int(round(CX + 22.0 * math.cos(ang + math.pi / 8))), int(round(CZ + 22.0 * math.sin(ang + math.pi / 8)))
        if w.get_id(px, FLOOR + 1, pz) != 0 or w.get_id(px, FLOOR, pz) == 0:
            continue
        w.set(px, FLOOR + 1, pz, "barrier[waterlogged=false]")
        w.set(px, FLOOR + 2, pz, "barrier[waterlogged=false]")
        w.set(px, FLOOR + 4, pz, "light[level=14,waterlogged=false]")
        posts.append([px + 0.5, float(FLOOR + 1), pz + 0.5, "lamps/post", 0.0, 1.6])
    log("sun court: %d planted beds with a seat, %d lamp posts" % (made, len(posts)))
    return posts


def build(w, log=print):
    clear_old(w, log)
    armillary(w, log)
    stones(w, log)
    return beds(w, log)
