"""The waste behind the Long Watch: what stands along the King's Road between Vex's Gate and the Last Gate.

In the order a rider meets it: the milestone outside the yard's ring, the Steel Field (earthworks of the watch's
last stand, the patrol's cart), the Rite Ring on its rise (a sunken ring of paving inside standing stones, the powder
altar in its middle), the toll house, the Ribcage (the bones of something vast; the road runs under its neck and
through its ribs), the Sinkhole (crypt.py digs under it), the Black Teeth in the far waste, the Holdout (the stump of
a beacon tower older than the wall), the King's plinth, the wayside shrine.

The eight wrecks of the lost patrol and the eight memories of the King's Road are props with a click box: this file
gives each a flat, bare spot and leaves a mark (x, y, z, yaw) Opus places them on.
"""
import math

import numpy as np

import kit
import land
import plan as P
import rockwork
from border import FOOT, LOWER, MAIN, OLD, WALK, RUBBLE, PAVE, SOFT, stone, H, is_land
from build import Canvas, Mix, stair, slab
from noise import hash01, value

STEEL = (184, 104)                               # the Steel Field's middle
TOLL = (239, 119, 247, 125)                      # the toll house: x1, z1, x2, z2
SPIRES = (190, 198)                              # the Black Teeth
HOLDOUT = (204, 232, 6.5)
PLINTH = (302, 232)
SHRINE = (330, 246)
SKULL = (270, 148)                               # the back of the skull, on the ground
KEEPER = (210, 93, "west")                       # the rite keeper, by the fallen stone at the ring's approach

# name -> (x, z, yaw): wrecks in the patrol's walking order, memories along the road from the gate
SITES = {
    "wreck_0": (190, 99, 150.0),                 # the cart, on the Steel Field
    "wreck_1": (176, 126, 40.0),                 # the shield
    "wreck_2": (157, 153, -60.0),                # the camp with three bedrolls, in the lee of a rock
    "wreck_3": (171, 181, 100.0),                # the tally plank
    "wreck_4": (142, 205, 90.0),                 # the skull on a spear: it looks at the wall
    "wreck_5": (204, 232, 0.0),                  # the half-built field forge, in the Holdout
    "wreck_6": (236, 215, -140.0),               # the trodden banner
    "wreck_7": (283, 167, -60.0),                # the broken blade, at the Sinkhole's lip
    "memory_0": (167, 43, -90.0),                # the milestone
    "memory_1": (194, 80, 30.0),                 # the fallen lamp
    "memory_2": (233, 133, 135.0),               # the toll bar
    "memory_3": (258, 200, 180.0),               # the sealed crate, under the last rib
    "memory_4": (297, 241, 20.0),                # the statue's head
    "memory_5": (330, 246, 0.0),                 # the shrine's bell: on the sill in the niche
    "memory_6": (402, 273, 60.0),                # the grave on the reach
    "memory_7": (478, 316, 110.0),               # the chain link, at the cut moorings
}
MEMORY_KEYS = ["milestone", "toll_bar", "lamp_fallen", "sealed_crate", "statue_head", "shrine", "grave", "chain_link"]

RINGPAVE = Mix([("andesite", 4), ("stone_bricks", 3), ("polished_andesite", 1.6), ("cobblestone", 1.4),
                ("cracked_stone_bricks", 0.9)], scale=2.6, seed=1411)
RINGDARK = Mix([("cobbled_deepslate", 4), ("deepslate_bricks", 2.4), ("polished_deepslate", 1.4),
                ("cracked_deepslate_bricks", 0.8)], scale=2.2, seed=1413)
STEP = Mix([("stone_bricks", 4), ("andesite", 2), ("mossy_stone_bricks", 1.2), ("cracked_stone_bricks", 1.0),
            ("cobblestone", 1.0)], scale=2.0, seed=1415)
SCORCH = Mix([("smooth_basalt", 4), ("blackstone", 3), ("tuff", 2), ("gravel", 1.4), ("cobbled_deepslate", 1.2)],
             scale=2.8, seed=1417)
BONE = ("bone_block", "calcite")


# ------------------------------------------------------------------------------------------------ ground
def _disc(g, x, z, r, y=None, blend=4, what=land.SITE):
    XI, ZI = land.XI, land.ZI
    d = np.hypot(XI - x, ZI - z)
    if y is None:
        y = float(np.round(g.Hf[z - P.Z0, x - P.X0]))
    wgt = 1 - land.smooth(d, r, r + blend)
    road = g.h2 >= 0
    g.Hf[:] = np.where(road, g.Hf, g.Hf * (1 - wgt) + y * wgt)
    m = (d <= r + 0.5) & (g.use == land.FREE)
    g.use[m] = what
    return y


def plan(g):
    XI, ZI = land.XI, land.ZI
    road = g.h2 >= 0
    # ---- the Rite Ring: a rim of level ground, the ring sunk two into it
    ax, az, R = P.ALTAR
    A = float(P.RITE_Y)
    d = np.hypot(XI - ax, ZI - az)
    prof = np.where(d < 11.5, A - 2, np.where(d < 13.0, A - 1, A))
    wgt = 1 - land.smooth(d, 18.5, 26)
    g.Hf[:] = np.where(road, g.Hf, g.Hf * (1 - wgt) + prof * wgt)
    g.use[(d < 19) & (g.use == land.FREE)] = land.SITE
    g.altar_y = int(A)
    kx, kz, _ = KEEPER
    _disc(g, kx, kz, 3, A)
    # ---- the toll house, the Holdout's knoll, the plinth, the shrine
    x1, z1, x2, z2 = TOLL
    g.toll_y = int(round(float(g.Hf[(z1 + z2) // 2 - P.Z0, (x1 + x2) // 2 - P.X0])))
    g.level(x1 - 1, z1 - 1, x2 + 1, z2 + 2, g.toll_y, margin=4)
    hx, hz, hr = HOLDOUT
    g.hold_y = int(_disc(g, hx, hz, hr + 3, float(np.round(g.Hf[hz - P.Z0, hx - P.X0])) + 2, blend=9))
    g.plinth_y = int(_disc(g, PLINTH[0], PLINTH[1], 7))
    _disc(g, PLINTH[0] + 1, PLINTH[1] - 10, 5, g.plinth_y)
    g.wayshrine_y = int(_disc(g, SHRINE[0], SHRINE[1], 3))     # not shrine_y: that is the Whisper Shrine (wilds.py)
    # ---- the Black Teeth: a shallow burnt bowl
    sx, sz = SPIRES
    d = np.hypot(XI - sx, ZI - sz)
    g.Hf[:] = np.where(road, g.Hf, g.Hf - 2.2 * (1 - land.smooth(d, 5, 13)) + 0.9 * np.exp(-((d - 15) / 3.0) ** 2))
    g.use[(d < 24) & (g.use == land.FREE)] = land.SITE
    # ---- the Steel Field and the ground under the bones: nothing grows there
    d = np.hypot(XI - STEEL[0], ZI - STEEL[1])
    g.use[(d < 19) & (g.use == land.FREE)] = land.SITE
    rx, rz1, rz2 = P.RIBCAGE
    bones = (np.abs(XI - rx) < 15) & (ZI > rz1 - 6) & (ZI < rz2 + 14)
    bones |= (XI > rx - 4) & (XI < SKULL[0] + 30) & (ZI > SKULL[1] - 10) & (ZI < rz1)
    g.use[bones & (g.use == land.FREE)] = land.SITE
    sk = (XI > SKULL[0] - 3) & (XI < SKULL[0] + 27) & (ZI > SKULL[1] - 8) & (ZI < SKULL[1] + 8)
    ys = float(np.round(g.Hf[SKULL[1] - P.Z0, SKULL[0] + 10 - P.X0]))
    wg = ndimage_blend(sk, 5)
    g.Hf[:] = np.where(road, g.Hf, g.Hf * (1 - wg) + ys * wg)
    g.skull_y = int(ys)
    # ---- the wrecks and the memories: a flat spot each
    g.waste_sites = {}
    for name, (x, z, yaw) in SITES.items():
        if not is_land(g, x, z):
            continue
        g.waste_sites[name] = (x, z, yaw)
        if name in ("wreck_5", "memory_5"):
            continue                                      # inside the Holdout, on the shrine's step
        _disc(g, x, z, 2, blend=3)


def ndimage_blend(mask, reach):
    from scipy import ndimage
    d = ndimage.distance_transform_edt(~mask)
    return 1 - land.smooth(d, 0, reach)


def _soil(w, x, y, z):
    return w.name(x, y, z) in ("grass_block", "dirt", "coarse_dirt", "rooted_dirt", "podzol", "gravel", "tuff",
                               "packed_mud", "moss_block", "andesite", "cobblestone", "cobbled_deepslate")


def _top(w, g, x, z):
    """The ground block's y as it stands now (a rock or a floor may lie on the field's height)."""
    y = H(g, x, z)
    return y


# ------------------------------------------------------------------------------------------------ the Steel Field
def steel_field(w, g, log=print):
    """Where the watch stood last: a crescent of rampart and ditch thrown up against the waste, its back to the
    gate; trodden ground inside it, the patrol's cart behind."""
    c = Canvas(w, 0, 0, 0)
    sx, sz = STEEL
    n = 0
    for x in range(sx - 20, sx + 21):
        for z in range(sz - 20, sz + 21):
            if not is_land(g, x, z) or g.h2[z - P.Z0, x - P.X0] >= 0:
                continue
            d = math.hypot(x - sx, z - sz)
            ang = math.degrees(math.atan2(z - sz, x - sx)) % 360
            gy = H(g, x, z)
            if not _soil(w, x, gy, z) or w.name(x, gy + 1, z) not in SOFT:
                continue
            arc = 15 <= ang <= 205                                 # open to the north-west, where they came from
            gap = 102 <= ang <= 116                                # the sally gap
            end = min(ang - 15, 205 - ang) / 14.0                  # the horns of the crescent run out
            wob = (value(x, z, 7.0, 1421) - 0.5) * 1.2
            r = d - wob
            if arc and not gap and 10.6 <= r < 14.0:
                core = 11.5 <= r < 13.0
                hgt = 2 if core and end > 1 else 1
                if hash01(x, 2, z, 1425) < 0.12 and hgt == 2:
                    hgt = 1                                        # slumped
                for k in range(1, hgt + 1):
                    w.set(x, gy + k, z, "coarse_dirt" if value(x + k * 3, z, 3.0, 1423) < 0.62 else "rooted_dirt")
                n += 1
            elif arc and not gap and 14.0 <= r < 16.2:
                w.set(x, gy, z, "air")
                w.set(x, gy - 1, z, "packed_mud" if value(x, z, 3.0, 1429) > 0.4 else "gravel")
            elif r < 10.6 or (gap and r < 17):
                w.set(x, gy, z, "packed_mud" if value(x, z, 3.4, 1435) > 0.4 else "coarse_dirt")
    for (dx, dz, face) in ((-3, 2, "east"), (4, 5, "north"), (1, -4, "south"), (7, -1, "west"), (-6, -3, "south")):
        kit.note(c, "lances", sx + dx, H(g, sx + dx, sz + dz) + 1, sz + dz, face=face)
    for k in range(6):                                             # the stakes on the rampart: props, in runs
        a = math.radians(30 + k * 30 + (8 if k >= 3 else 0))
        x, z = int(round(sx + 12.2 * math.cos(a))), int(round(sz + 12.2 * math.sin(a)))
        kit.note(c, "stakes", x, H(g, x, z) + 3, z, face="south" if math.sin(a) > 0.7 else "east" if math.cos(a) > 0 else "west")
    kit.note(c, "banner_pole", sx, H(g, sx, sz) + 1, sz)
    kit.note(c, "shieldheap", sx - 2, H(g, sx - 2, sz - 6) + 1, sz - 6)
    w.marks["steel_field"] = [sx + 0.5, H(g, sx, sz) + 1, sz + 0.5]
    log("steel field: %d cells of rampart" % n)


# ------------------------------------------------------------------------------------------------ the Rite Ring
def rite_ring(w, g, log=print):
    c = Canvas(w, 0, 0, 0)
    ax, az, R = P.ALTAR
    A = g.altar_y
    F = A - 2
    for x in range(ax - 17, ax + 18):
        for z in range(az - 17, az + 18):
            d = math.hypot(x - ax, z - az)
            if d >= 15.7 or not is_land(g, x, z):
                continue
            ang = math.atan2(z - az, x - ax)
            top = F if d < 11.5 else F + 1 if d < 13.0 else A
            for yy in range(top + 1, A + 9):
                if w.name(x, yy, z) != "air":
                    w.set(x, yy, z, "air")
            c.column_down(x, top - 1, z, FOOT.at(x, top - 1, z), limit=6)
            worn = value(x, z, 3.2, 1441) > 0.78
            if d < 11.5:
                spoke = min((ang - k * math.pi / 4 + math.pi) % (math.pi * 2) - math.pi for k in range(8)
                            if True) if False else None
                a8 = (ang + math.pi / 8) % (math.pi / 4) - math.pi / 8        # angle to the nearest of 8 spokes
                on_spoke = abs(a8) * d < 0.62 and 4.6 <= d < 10.3
                if d < 2.2:
                    state = "polished_deepslate"
                elif d < 3.6:
                    state = "polished_andesite"
                elif d < 4.6 or d >= 10.3 or on_spoke:
                    state = RINGDARK.at(x, top, z)
                else:
                    state = RINGPAVE.at(x, top, z)
                    if worn:
                        state = ("cracked_stone_bricks", "gravel", "cobblestone")[int(hash01(x, 7, z, 1443) * 3) % 3]
            elif d < 14.6:
                state = STEP.at(x, top, z)
            else:
                state = RINGDARK.at(x, top, z) if not worn else "cobblestone"
            w.set(x, top, z, state)
    # the altar: the powder in a ring of glass, flush with the floor, a light over it
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            w.set(ax + dx, F - 1, az + dz, "light_gray_concrete")
            w.set(ax + dx, F, az + dz, "light_gray_stained_glass")
    w.set(ax, F, az, "light_gray_concrete_powder")
    w.set(ax, F + 1, az, "light[level=12]")
    # the way in from the west: a flight through both steps
    for z in range(az - 2, az + 3):
        w.set(ax - 12, F + 1, z, stair("stone_brick", "west"))
        w.set(ax - 13, F + 1, z, STEP.at(ax - 13, F + 1, z))
        w.set(ax - 14, F + 2, z, stair("stone_brick", "west"))
        for yy in (F + 2, F + 3):
            for x in (ax - 12, ax - 13):
                if yy > F + 1 and w.name(x, yy, z) != "air" and not (x == ax - 14):
                    w.set(x, yy, z, "air")
    # the standing stones: ten places on the rim, the west one the way in; two are down
    stones = 0
    for k in range(10):
        a = math.radians(36 * k + 18)
        if abs(math.degrees(a) - 180) < 30:
            continue
        x, z = int(round(ax + 17.6 * math.cos(a))), int(round(az + 17.6 * math.sin(a)))
        if not is_land(g, x, z):
            continue
        gy = H(g, x, z)
        r = hash01(k, 1, 0, 1445)
        along = "z" if abs(math.cos(a)) > abs(math.sin(a)) else "x"           # the broad face looks at the altar
        if k in (2, 6):                                             # a stump, the rest of it lying outward
            rockwork.monolith(w, x, gy + 1, z, 2.4, along, 3, 1450 + k, "waste", soft=SOFT)
            dx, dz = (int(round(math.cos(a))), 0) if along == "z" else (0, int(round(math.sin(a))))
            ox, oz = x + dx * 4, z + dz * 4
            if is_land(g, ox + dx * 5, oz + dz * 5):
                rockwork.monolith(w, ox, H(g, ox, oz) + 1, oz, 6, seed=1460 + k, tone="waste", soft=SOFT,
                                  lying=(dx, dz))
        else:
            rockwork.monolith(w, x, gy + 1, z, 7.0 + 3.0 * r, along, 3, 1450 + k, "waste", soft=SOFT)
        stones += 1
    x = ax - 17                                                     # the way in: two stones and their lintel
    cs = set()
    for z0 in (az - 6, az + 4):
        for xx in (x, x + 1):
            for zz in (z0, z0 + 1, z0 + 2):
                for yy in range(A - 1, A + 9 - (1 if (zz == z0 + 1 and xx == x) else 0)):
                    cs.add((xx, yy, zz))
        stones += 1
    for xx in (x, x + 1):
        for zz in range(az - 8, az + 9):
            for yy in (A + 9, A + 10):
                if zz >= az + 7 and yy == A + 10 and xx == x:
                    continue                                            # a corner gone
                cs.add((xx, yy, zz))
    rockwork.lay(w, cs, "waste", 1470, base=A, soft=SOFT)
    kx, kz, kf = KEEPER
    ky = H(g, kx, kz)
    kit.note(c, "stage", kx, ky + 1, kz, name="rite_keeper", facing=kf)
    rockwork.monolith(w, kx - 3, ky + 1, kz - 4, 7, seed=1481, tone="waste", soft=SOFT, lying=(1, 0))
    kit.note(c, "brazier", ax - 16, A + 1, az - 6)
    kit.note(c, "brazier", ax - 16, A + 1, az + 6)
    kit.note(c, "offering", kx + 3, ky + 1, kz - 1, face="south")
    w.marks["altar"] = [ax + 0.5, F + 1, az + 0.5]
    w.marks["rite_floor"] = [ax, F, az, 11.5]
    log("rite ring: floor y %d, rim y %d, %d stones" % (F, A, stones))


# ------------------------------------------------------------------------------------------------ the toll house
def ruin_cut(w, box, y0, y1, cut):
    """Take away everything above cut(x, z) in the box: a building after the roof came down."""
    x1, z1, x2, z2 = box
    n = 0
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            top = cut(x, z)
            for yy in range(y1, y0 - 1, -1):
                if yy > top and w.name(x, yy, z) != "air":
                    w.set(x, yy, z, "air")
                    n += 1
    return n


def toll_house(w, g, log=print):
    """The King's toll: a stone house by the road, its east half fallen in, and the pier the bar swung from."""
    x1, z1, x2, z2 = TOLL
    T = g.toll_y
    c = Canvas(w, x1, T, z1, 0)
    W, D = x2 - x1 + 1, z2 - z1 + 1
    st = kit.STYLES["craft"].but(base=kit.FIELDSTONE, roof=kit.SLATE)
    b = kit.Building(c, st, seed=1491, ground=4, storey=4, lit=False)
    b.wing(0, 0, W - 1, D - 1, floors=1, stone=1, axis="x", prof="plain")
    b.door(at=2)
    b.chimney(1, D // 2, rise=3)
    b.build()

    def cut(x, z):
        s = (x2 - x) / 8.5 + (value(x * 1.3, z * 1.3, 2.6, 1493) - 0.5) * 0.7 + 0.2 * (z1 + D / 2.0 - z) / D
        return T + 1.3 + 11.5 * max(0.0, min(1.0, s)) ** 1.5
    n = ruin_cut(w, (x1 - 2, z1 - 2, x2 + 2, z2 + 2), T + 1, T + 14, cut)
    # what came down lies inside and before the east wall; the floor there is earth again
    for x in range(x1 + 3, x2 + 4):
        for z in range(z1 - 1, z2 + 2):
            inside = x1 < x < x2 and z1 < z < z2
            r = hash01(x, 1, z, 1495)
            if inside and x > x1 + 3 and r < 0.6:
                w.set(x, T, z, "coarse_dirt" if r < 0.4 else "gravel")
            if w.name(x, T + 1, z) != "air":
                continue
            v = value(x, z, 2.2, 1497) + (0.25 if inside else 0.0) - 0.035 * abs(x - (x2 - 1))
            if v > 0.78:
                w.set(x, T + 1, z, RUBBLE.at(x, T + 1, z))
                if v > 0.9:
                    w.set(x, T + 2, z, slab(("cobblestone", "andesite", "deepslate_tile")[int(r * 3) % 3]))
            elif v > 0.66:
                w.set(x, T + 1, z, slab(("cobblestone", "mossy_cobblestone", "deepslate_tile", "andesite")[int(r * 4) % 4]))
    for i, (bx, bz, ln, ax) in enumerate(((x1 + 4, z1 + 2, 4, "x"), (x2 - 1, z1 + 1, 4, "z"))):   # two fallen beams
        for k in range(ln):
            x, z = (bx + k, bz) if ax == "x" else (bx, bz + k)
            if w.name(x, T + 1, z) == "air":
                w.set(x, T + 1, z, "dark_oak_log[axis=%s]" % ax)
    # the bar's pier across the road, and the worn sill of the toll line
    px, pz = x1 - 9, z2 + 13
    wn = Canvas(w, 0, 0, 0)
    for (qx, qz) in ((x1 - 2, z2 + 4), (px, pz)):
        gy = H(g, qx, qz)
        for yy in range(gy, gy + 3):
            w.set(qx, yy, qz, MAIN.at(qx, yy, qz) if yy > gy else FOOT.at(qx, yy, qz))
        w.set(qx, gy + 3, qz, "stone_brick_wall")
    kit.note(wn, "tollboard", x1 + 2, T + 2, z2 + 1, face="south")
    kit.note(wn, "bench", x1 + 5, T + 1, z2 + 1, face="south")
    w.marks["toll_house"] = [x1 + 2.5, T + 1, z2 + 1.5]
    log("toll house: %d cells of roof and wall gone" % n)


# ------------------------------------------------------------------------------------------------ the Ribcage
def _bone(w, x, y, z, axis, r=None, soft=True):
    if soft and w.name(x, y, z) not in SOFT:
        return
    r = hash01(x, y, z, 1501) if r is None else r
    w.set(x, y, z, "calcite" if r < 0.2 else "bone_block[axis=%s]" % axis)


def _curve(w, pts, axis, fat=None):
    """Bone along a curve, face to face (no cell hangs by a corner). fat(i) -> extra offsets to set at point i."""
    prev = None
    for i, (x, y, z) in enumerate(pts):
        c = (int(round(x)), int(round(y)), int(round(z)))
        walk = [c]
        if prev is not None:
            px, py, pz = prev
            walk = []
            while (px, py, pz) != c:
                if px != c[0]:
                    px += 1 if c[0] > px else -1
                elif py != c[1]:
                    py += 1 if c[1] > py else -1
                else:
                    pz += 1 if c[2] > pz else -1
                walk.append((px, py, pz))
        for (qx, qy, qz) in walk:
            _bone(w, qx, qy, qz, axis)
            for (ox, oy, oz) in (fat(i) if fat else ()):
                _bone(w, qx + ox, qy + oy, qz + oz, axis)
        prev = c


def _rib(w, rx, gy, z, side, a, b, thick, upto=1.0, seed=0):
    """One rib: an arc from under the ground at the widest third up to the spine. upto < 1: it is broken off."""
    yc = gy + 0.3 * b
    ry = b - 0.3 * b
    f0 = math.asin(max(-0.95, -(0.3 * b + 2) / ry))
    f1 = math.pi / 2 - 0.13
    steps = int((f1 - f0) * (a + ry) * 2.2)
    last = None
    for i in range(steps + 1):
        t = i / float(steps)
        if t > upto:
            break
        f = f0 + (f1 - f0) * t
        px, py = a * math.cos(f), yc + ry * math.sin(f)
        tx, ty = -a * math.sin(f), ry * math.cos(f)
        axis = "y" if abs(ty) > abs(tx) else "x"
        heavy = t > 0.35
        for dz in range(thick):
            for (ox, oy) in ((0, 0),) + (((-0.9 * math.cos(f), -0.9 * math.sin(f)),) if heavy else ()):
                x, y = int(round(rx + side * (px + ox))), int(round(py + oy))
                _bone(w, x, y, z + dz, axis)
                last = (x, y, z + dz)
    return last


def ribcage(w, g, log=print):
    """Something vast fell here, long before the wall. Its spine is the roof beam of the road for forty blocks, its
    ribs the rafters; the neck turns east to the skull, the tail runs out south-west."""
    c = Canvas(w, 0, 0, 0)
    rx, z1, z2 = P.RIBCAGE
    n = 8
    spine = []                                                    # (z, y): the top of each vertebra
    for i in range(n):
        t = i / float(n - 1)
        z = int(round(z1 + t * (z2 - z1)))
        gy = min(H(g, rx - 8, z), H(g, rx + 8, z), H(g, rx, z))
        swell = math.sin(math.pi * (0.2 + 0.68 * t)) ** 1.3
        a = 6.6 + 4.6 * swell
        b = 8.0 + 5.5 * swell
        sag = 2 if i >= 6 else 0                                  # the back is broken behind the sixth rib
        for side in (-1, 1):
            upto = 1.0
            if (i, side) in ((2, 1), (7, 1)):
                upto = 0.42                                      # snapped: the stump stands
            if (i, side) == (5, -1):
                upto = 0.0                                       # gone: it lies in the field
            if upto > 0:
                _rib(w, rx, gy - sag * 0.4, z, side, a, b - sag, 2, upto, seed=i)
        spine.append((z, int(round(gy + b - sag)), a))
    # the fallen rib, flat on the ground west of the row
    fz = spine[5][0]
    for k in range(15):
        f = -0.5 + k * 0.105
        x, z = int(round(rx - 15 - 7.5 * math.cos(f))), int(round(fz + 2 + 10.5 * math.sin(f)))
        if is_land(g, x, z):
            gy = H(g, x, z)
            _bone(w, x, gy + 1, z, "z")
            if k % 3 == 0:
                _bone(w, x - 1, gy + 1, z, "z")
    # the spine: a vertebra over each pair of ribs, a thinner run between
    for i, (z, y, a) in enumerate(spine):
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1, 2):
                for dy in (0, 1):
                    if abs(dx) == 1 and dz in (-1, 2):
                        continue
                    _bone(w, rx + dx, y + dy, z + dz, "z", soft=False)
        for dx in (-2, 2):                                        # the wings the ribs hang from
            _bone(w, rx + dx, y + 1, z, "x", soft=False)
            _bone(w, rx + dx, y + 1, z + 1, "x", soft=False)
        for k in range(2 if i % 3 else 3):                        # the fin of spikes down the back
            _bone(w, rx, y + 2 + k, z + 1, "y", soft=False)
        _bone(w, rx, y + 2 + (1 if i % 3 else 2), z + 2, "z", soft=False)
        if i + 1 < len(spine):
            zn, yn, _ = spine[i + 1]
            if i == 5:
                continue                                          # the break
            for zz in range(z + 3, zn - 1):
                yy = int(round(y + (yn - y) * (zz - z) / float(zn - z)))
                _bone(w, rx, yy + 1, zz, "z", soft=False)
                _bone(w, rx, yy, zz, "z", soft=False)
    # ---- the neck: from the first vertebra down and east to the skull's back
    kx, kz = SKULL
    ky = g.skull_y
    z0, y0, _ = spine[0]
    pts = []
    for k in range(1, 8):
        t = k / 8.0
        x = rx + (kx - rx) * t ** 1.5
        z = z0 - 3 + (kz - (z0 - 3)) * math.sin(t * math.pi / 2)
        y = y0 + 1 - (y0 - ky - 6.0) * t ** 1.3 + 1.6 * math.sin(t * math.pi)
        pts.append((x, y, z))
    # the cord the vertebrae sit on: one unbroken run from the first vertebra to the skull's back, two bones deep
    # (seven lumps with air between them hung in the sky: a neck is one piece or it lies on the ground)
    run = [(float(rx), float(y0), float(z0 - 1))] + pts + [(float(kx), ky + 7.0, float(kz))]
    for (xa, ya, za), (xb, yb, zb) in zip(run, run[1:]):
        steps = int(max(abs(xb - xa), abs(yb - ya), abs(zb - za)) * 2) + 1
        for q in range(steps + 1):
            f = q / float(steps)
            xi, yi, zi = int(round(xa + (xb - xa) * f)), int(round(ya + (yb - ya) * f)), int(round(za + (zb - za) * f))
            axis = "x" if abs(xb - xa) > abs(zb - za) else "z"
            _bone(w, xi, yi, zi, axis, soft=False)
            _bone(w, xi, yi - 1, zi, axis, soft=False)
    for k, (x, y, z) in enumerate(pts):
        r = 2.0 - 0.05 * k
        cs = rockwork.cells(int(round(x)), int(round(y)), int(round(z)), [(0, 0, 0, r, 1.45, r)], 1510 + k, rough=0.2)
        rockwork.lay(w, cs, "bone", 1510 + k, soft=SOFT)
        xi, zi = int(round(x)), int(round(z))
        top = max([q[1] for q in cs if q[0] == xi and q[2] == zi] or [int(round(y))])
        for yy in (top + 1, top + 2):
            _bone(w, xi, yy, zi, "y")
    # ---- the skull: brain case, the upper jaw lifted off the lower as it dried, eye pits, two horns swept back
    sx = kx + 2
    by = ky + 1                                                   # the first cell over the ground

    def pits(x, y, z):
        if (x - (sx + 6.2)) ** 2 + (y - (by + 6.0)) ** 2 + ((abs(z - kz) - 5.0) * 0.8) ** 2 < 2.3 ** 2:
            return True                                           # the eyes
        if y >= by + 8 and abs(abs(z - kz) - 1.0) < 0.6 and abs(x - (sx + 21)) < 1.1:
            return True                                           # the nostrils
        return False
    parts = [(3.0, 5.0, 0, 5.4, 5.0, 5.0)]
    for k in range(10):                                           # the upper jaw, narrowing, its tip lifted
        t = k / 9.0
        parts.append((7.0 + 17.0 * t, 5.6 + 2.2 * t, 0, 2.9, 2.5 - 1.2 * t, 4.2 - 2.5 * t))
    cs = rockwork.cells(sx, by, kz, parts, 1521, rough=0.18, carve=pits)
    cs = {q for q in cs if q[1] >= by}
    rockwork.lay(w, cs, "bone", 1521, base=by, soft=SOFT)
    under = {}                                                    # the upper jaw's lowest cell per column
    for (x, y, z) in cs:
        if x >= sx + 9 and (x, z) in under:
            under[(x, z)] = min(under[(x, z)], y)
        elif x >= sx + 9:
            under[(x, z)] = y
    for (x, z), y in sorted(under.items()):                       # the teeth: every second cell of its rim
        rim = (x, z + 1) not in under or (x, z - 1) not in under
        if rim and (x - sx) % 2 == 0 and y - 1 > by:
            _bone(w, x, y - 1, z, "y")
            if sx + 19 <= x <= sx + 21:
                _bone(w, x, y - 2, z, "y")                        # the fangs
    for side in (-1, 1):
        horn = []                                                 # a horn: thick at the root, swept back and out
        for k in range(25):
            t = k / 24.0
            horn.append((sx + 2.5 - 11.0 * t, by + 9.0 + 6.5 * math.sin(t * math.pi / 2),
                         kz + side * (3.0 + 4.0 * t ** 1.4)))
        _curve(w, horn, "x", lambda i, side=side: ((0, -1, 0), (0, 0, -side), (0, -1, -side)) if i < 10 else
               ((0, -1, 0),) if i < 18 else ())
        for k in range(47):                                       # the lower jaw's bar, on the ground
            t = k / 46.0
            x = sx + 1 + 22.0 * t
            z = kz + side * (5.6 - 4.4 * t ** 1.5)
            xi, zi = int(round(x)), int(round(z))
            if not is_land(g, xi, zi):
                continue
            gy = H(g, xi, zi)
            _bone(w, xi, gy + 1, zi, "x")
            if t < 0.45:
                _bone(w, xi, gy + 2, zi, "x")
            if t < 0.12:
                for yy in range(gy + 3, gy + 5):
                    _bone(w, xi, yy, zi, "y")                     # the hinge, up to the skull
            if k % 5 == 3 and 0.3 < t < 0.97:
                _bone(w, xi, gy + (3 if t < 0.45 else 2), zi, "y")    # a tooth
    for z in (kz - 1, kz, kz + 1):                                # the chin, where the bars meet
        _bone(w, sx + 23, H(g, sx + 23, z) + 1, z, "z")
    # ---- the tail: lumps going under, south-west
    zt, yt, _ = spine[-1]
    tail = [(rx, zt + 5, 1.9, 2.4), (rx - 1, zt + 10, 1.7, 1.3), (rx - 3, zt + 15, 1.6, 0.6), (rx - 6, zt + 20, 1.5, 0.3),
            (rx - 10, zt + 24, 1.4, 0.1), (rx - 15, zt + 27, 1.3, -0.1), (rx - 20, zt + 29, 1.1, -0.2),
            (rx - 25, zt + 30, 1.0, -0.3)]
    for k, (x, z, r, up) in enumerate(tail):
        if not is_land(g, x, z):
            continue
        gy = H(g, x, z)
        cs = rockwork.cells(x, gy + 1, z, [(0, up, 0, r, r * 0.9, r + 0.3)], 1530 + k, rough=0.25)
        cs = {q for q in cs if q[1] > gy}
        rockwork.lay(w, cs, "bone", 1530 + k, base=gy + 1, soft=SOFT)
        if up > 0.2:
            _bone(w, x, int(gy + 1 + up + r), z, "y")
    # a foot path through the bones keeps its head room (the last rib's stump fell across the sink path)
    for z in range(min(z1, SKULL[1]) - 16, z2 + 40):
        for x in range(rx - 40, SKULL[0] + 40):
            iz, ix = z - P.Z0, x - P.X0
            if 0 <= iz < g.use.shape[0] and 0 <= ix < g.use.shape[1] and g.use[iz, ix] == land.PATH \
                    and g.h2[iz, ix] >= 0:
                for yy in range(int(g.h2[iz, ix]) // 2 + 1, int(g.h2[iz, ix]) // 2 + 4):
                    if w.inside(x, yy, z) and w.name(x, yy, z) in BONE:
                        w.set(x, yy, z, "air")
    w.marks["ribcage"] = [rx + 0.5, H(g, rx, (z1 + z2) // 2) + 1, (z1 + z2) / 2.0]
    w.marks["ribcage_skull"] = [sx + 12.5, ky + 1, kz + 0.5]
    log("ribcage: %d ribs, spine y %d..%d, skull at %d %d %d" % (n * 2 - 3, min(s[1] for s in spine),
                                                                   max(s[1] for s in spine), sx, ky + 1, kz))


# ------------------------------------------------------------------------------------------------ the far waste
def black_teeth(w, g, log=print):
    """The far waste: a burnt bowl, a crown of black spires leaning out from it."""
    sx, sz = SPIRES
    for x in range(sx - 22, sx + 23):
        for z in range(sz - 22, sz + 23):
            if not is_land(g, x, z) or g.h2[z - P.Z0, x - P.X0] >= 0:
                continue
            d = math.hypot(x - sx, z - sz) + (value(x, z, 6.0, 1541) - 0.5) * 7
            gy = H(g, x, z)
            if d < 19 and _soil(w, x, gy, z) and w.name(x, gy + 1, z) in SOFT:
                if d < 12 or hash01(x, 1, z, 1543) < (19 - d) / 7.0:
                    w.set(x, gy, z, SCORCH.at(x, gy, z))
    crown = [(0, 13.5, 21, 3.0), (52, 15, 12, 2.2), (95, 12.5, 16, 2.6), (140, 16, 9, 2.0), (186, 13, 18, 2.8),
             (228, 15.5, 11, 2.1), (265, 12, 14, 2.4), (312, 14.5, 8, 1.8), (20, 7.5, 6, 1.5), (205, 8, 5, 1.4)]
    for k, (deg, r, h, rad) in enumerate(crown):
        a = math.radians(deg)
        x, z = int(round(sx + r * math.cos(a))), int(round(sz + r * math.sin(a)))
        if not is_land(g, x, z):
            continue
        rockwork.spire(w, x, H(g, x, z) + 1, z, h, rad, 1550 + k, "scorch",
                       lean=(0.09 * math.cos(a), 0.09 * math.sin(a)), soft=SOFT)
    w.marks["waste_far"] = [sx + 0.5, H(g, sx, sz) + 1, sz + 0.5]
    log("black teeth: %d spires" % len(crown))


# ------------------------------------------------------------------------------------------------ the Holdout
def holdout(w, g, log=print):
    """The stump of a beacon tower older than the wall: where the patrol tried to build a forge and hold. The
    south-west half stands three storeys; the rest is down to a man's height, the door looks north."""
    c = Canvas(w, 0, 0, 0)
    hx, hz, hr = HOLDOUT
    y = g.hold_y
    hi = math.radians(140)                                               # the standing side
    for x in range(hx - 12, hx + 13):
        for z in range(hz - 12, hz + 13):
            if not is_land(g, x, z):
                continue
            d = math.hypot(x - hx, z - hz)
            ang = math.atan2(z - hz, x - hx)
            gy = H(g, x, z)
            if d < hr - 1.55:
                w.set(x, gy, z, PAVE.at(x, gy, z) if value(x, z, 2.4, 1561) > 0.36 else "coarse_dirt")
                for yy in range(gy + 1, gy + 14):
                    if w.name(x, yy, z) != "air":
                        w.set(x, yy, z, "air")
            elif d < hr + 0.5:
                door = abs(math.degrees(ang) + 90) < 13                       # the door looks north, to the road
                lobe = (0.5 + 0.5 * math.cos(ang - hi)) ** 1.4
                top = 1.6 + 10.5 * lobe + 2.2 * (value(math.cos(ang) * 4 + 9, math.sin(ang) * 4 + 9, 1.0, 1563) - 0.5)
                top = int(round(max(1, min(top, 12))))
                c.column_down(x, gy - 1, z, FOOT.at(x, gy - 1, z), limit=5)
                outer = d >= hr - 0.5
                for yy in range(gy, gy + top + 1):
                    rel = yy - gy
                    if door and 0 < rel <= 3:
                        w.set(x, yy, z, "air")
                        continue
                    if rel in (5, 9) and not outer:
                        continue                                              # the ledge a floor lay on
                    stone(w, x, yy, z, gy, gy + 12, 1.0)
                for rel in (3, 7):                                            # slits, a storey apart
                    if top >= rel + 2 and outer and abs((math.degrees(ang) + 22.5) % 45 - 22.5) < 5 and not door:
                        w.set(x, gy + rel, z, "air")
                if top >= 11 and outer:
                    if int(math.degrees(ang) // 9) % 2 == 0:
                        w.set(x, gy + top + 1, z, MAIN.at(x, gy + top + 1, z))   # what is left of the crown
            elif d < hr + 5 and w.name(x, gy + 1, z) in SOFT:
                away = (0.5 - 0.5 * math.cos(ang - hi))                       # the fallen side's spill
                v = value(x, z, 2.1, 1565) - 0.09 * (d - hr) + 0.22 * away
                if v > 0.7:
                    w.set(x, gy + 1, z, RUBBLE.at(x, gy + 1, z))
                    if v > 0.84:
                        w.set(x, gy + 2, z, slab(("cobblestone", "andesite", "mossy_cobblestone")[(x * 3 + z) % 3]))
                elif v > 0.58:
                    w.set(x, gy + 1, z, slab(("cobblestone", "mossy_cobblestone", "andesite")[(x + z) % 3]))
    for k in range(7):                                                        # what is left of the stair
        a = hi + 0.9 - k * 0.33
        x, z = int(round(hx + (hr - 2.3) * math.cos(a))), int(round(hz + (hr - 2.3) * math.sin(a)))
        for yy in range(y + 1, y + 1 + k):
            w.set(x, yy, z, LOWER.at(x, yy, z))
        w.set(x, y + 1 + k, z, slab("stone_brick"))
    kit.note(c, "fieldforge", hx + 1, y + 1, hz - 1)
    kit.note(c, "coalheap", hx + 2, y + 1, hz + 1)
    kit.note(c, "barricade", hx, y + 1, hz - int(hr) - 3, face="north")
    w.marks["holdout"] = [hx + 0.5, y + 1, hz + 0.5]
    log("holdout: tower stump at %d %d %d" % (hx, y + 1, hz))


# ------------------------------------------------------------------------------------------------ plinth, shrine
def kings_plinth(w, g, log=print):
    """The King's statue stood here to greet whoever came up from the moorings: a robed figure thrice a man's
    height. The legs and the cloak's hem stand; the trunk lies behind the plinth, the head rolled to the road."""
    c = Canvas(w, 0, 0, 0)
    px, pz = PLINTH
    y = g.plinth_y
    for x in range(px - 5, px + 6):
        for z in range(pz - 5, pz + 6):
            m = max(abs(x - px), abs(z - pz))
            for k in range(1, 7):
                yy = y + k
                half = 5 if k == 1 else 4 if k == 2 else 3
                if m > half:
                    continue
                if w.name(x, yy, z) not in SOFT and k > 1:
                    pass
                edge = m == half
                if k == 1:
                    state = FOOT.at(x, yy, z)
                elif k == 2:
                    state = LOWER.at(x, yy, z) if not edge else "cobblestone"
                elif k == 6:
                    if edge:
                        f = "east" if x == px - 3 else "west" if x == px + 3 else "south" if z == pz - 3 else "north"
                        corner = abs(x - px) == 3 and abs(z - pz) == 3
                        state = slab("stone_brick") if corner else stair("stone_brick", f)
                    else:
                        state = "polished_andesite"
                elif edge and k == 4 and (abs(x - px) <= 1 or abs(z - pz) <= 1):
                    state = "chiseled_stone_bricks" if (x == px or z == pz) else "polished_andesite"
                elif edge and abs(x - px) == 3 and abs(z - pz) == 3:
                    state = "polished_tuff"
                else:
                    state = OLD.at(x, yy, z) if hash01(x, yy, z, 1571) < 0.3 else MAIN.at(x, yy, z)
                w.set(x, yy, z, state)
            if m in (4, 5) and hash01(x, 3, z, 1572) < 0.2:                 # the steps are chipped
                w.set(x, y + (2 if m == 4 else 1), z, slab("cobblestone"))
    top = y + 6
    for (lx, hgt) in ((px - 2, 4), (px + 1, 3)):                            # the legs: two by two, snapped
        for x in (lx, lx + 1):
            for z in (pz, pz + 1):
                h = hgt - (1 if (x + z) % 2 and hgt == 4 else 0)
                for k in range(1, h + 1):
                    w.set(x, top + k, z, "polished_andesite" if k > 1 else "andesite")
        w.set(lx, top + 1, pz + 2, stair("andesite", "north"))             # the feet
        w.set(lx + 1, top + 1, pz + 2, stair("andesite", "north"))
    for x in range(px - 3, px + 4):                                         # the cloak's hem, behind
        h = (2, 4, 5, 3, 5, 4, 1)[x - px + 3]
        for k in range(1, h + 1):
            w.set(x, top + k, pz - 2, "andesite" if (x + k) % 3 else "polished_andesite")
        if abs(x - px) == 3:
            w.set(x, top + 1, pz - 1, stair("andesite", "south"))
    # the trunk and an arm, where they fell: north of the plinth, away from the road
    rockwork.rock(w, px + 1, y + 1, pz - 10, [(-3.0, 1.0, 0, 3.6, 2.6, 2.6), (2.0, 0.8, 0.5, 3.2, 2.2, 2.4)], 1573,
                  "statue", rough=0.22, soft=SOFT)
    rockwork.rock(w, px - 7, y + 1, pz - 6, [(0, 0.3, 0, 1.3, 1.2, 3.0)], 1575, "statue", rough=0.22, soft=SOFT)
    rockwork.rock(w, px + 7, y + 1, pz - 5, [(0, 0.2, 0, 1.6, 1.1, 1.4)], 1577, "statue", rough=0.22, soft=SOFT)
    kit.note(c, "inscription", px, y + 4, pz + 4, face="south")
    w.marks["kings_plinth"] = [px + 0.5, y + 1, pz + 6.5]
    log("king's plinth at %d %d %d" % (px, y + 1, pz))


def shrine(w, g, log=print):
    """The wayside shrine before the Last Gate: a niche under a little stone roof, a step to kneel on."""
    c = Canvas(w, 0, 0, 0)
    sx, sz = SHRINE
    y = g.wayshrine_y
    for x in range(sx - 2, sx + 3):
        for z in range(sz - 1, sz + 3):
            w.set(x, y, z, PAVE.at(x, y, z))
    for x in range(sx - 1, sx + 2):
        w.set(x, y + 1, sz + 1, stair("stone_brick", "north"))
        for yy in range(y + 1, y + 5):
            w.set(x, yy, sz - 1, "polished_deepslate" if x == sx and yy > y + 1 else
                  "mossy_stone_bricks" if yy == y + 1 and x != sx else "stone_bricks")
            if x != sx:
                w.set(x, yy, sz, "mossy_stone_bricks" if (yy == y + 1 and x < sx) else
                      "cracked_stone_bricks" if (yy == y + 3 and x > sx) else "stone_bricks")
    w.set(sx, y + 1, sz, "chiseled_stone_bricks")                     # the sill the bell stands on
    w.set(sx - 1, y + 5, sz, stair("deepslate_tile", "east"))
    w.set(sx + 1, y + 5, sz, stair("deepslate_tile", "west"))
    w.set(sx - 1, y + 5, sz - 1, stair("deepslate_tile", "east"))
    w.set(sx + 1, y + 5, sz - 1, stair("deepslate_tile", "west"))
    w.set(sx, y + 5, sz - 1, MAIN.at(sx, y + 5, sz - 1))
    for z in (sz - 1, sz):
        w.set(sx, y + 6, z, slab("deepslate_tile"))
    w.set(sx, y + 5, sz, stair("stone_brick", "north", top=True))
    for x in (sx - 2, sx + 2):
        w.set(x, y + 1, sz - 1, stair("cobblestone", "east" if x < sx else "west"))
    kit.lamp(c, sx, y + 4, sz, "hang")
    kit.note(c, "candles", sx + 1, y + 1, sz + 2)
    w.marks["shrine"] = [sx + 0.5, y + 1, sz + 2.5]
    log("shrine at %d %d %d" % (sx, y + 1, sz))


# ------------------------------------------------------------------------------------------------ sites
def sites(w, g, log=print):
    """A bare, flat spot for each wreck and each memory, and its mark. The lamps of the road: a footing each."""
    c = Canvas(w, 0, 0, 0)
    n = 0
    for name, (x, z, yaw) in sorted(g.waste_sites.items()):
        x1, z1, x2, z2 = g.window
        if not (x1 <= x <= x2 and z1 <= z <= z2):
            continue
        gy = H(g, x, z)
        y = gy
        while w.name(x, y + 1, z) not in SOFT and y < gy + 6:
            y += 1
        if name not in ("wreck_5", "memory_5"):
            for dx in (-1, 0, 1):
                for dz in (-1, 0, 1):
                    q = H(g, x + dx, z + dz)
                    if _soil(w, x + dx, q, z + dz) and w.name(x + dx, q + 1, z + dz) in SOFT:
                        w.set(x + dx, q, z + dz, "coarse_dirt" if (dx + dz) % 2 else "packed_mud")
        w.marks[name] = [x + 0.5, y + 1, z + 0.5, yaw]
        if name.startswith("memory_"):
            kit.note(c, "memory", x, y + 1, z, name=MEMORY_KEYS[int(name[-1])] if False else name)
        n += 1
    # the wreck camp's rock (the third wreck lies in its lee)
    if "wreck_2" in g.waste_sites:
        x, z, _ = g.waste_sites["wreck_2"]
        if g.window[0] <= x <= g.window[2] and g.window[1] <= z <= g.window[3]:
            rockwork.rock(w, x - 5, H(g, x - 5, z + 3) + 1, z + 3, [(0, 1.2, 0, 3.4, 3.0, 4.6), (2, 0.4, -4, 2.2, 1.8, 2.4)],
                          1591, "waste", soft=SOFT)
    # dead lamps of the King's Road: every fourth stands, dark; the others are stumps
    pts = P.catmull(P.ROADS["kings_road"][2], 1.0)
    acc, k = 0.0, 0
    lamps = 0
    for i in range(1, len(pts)):
        (xa, za), (xb, zb) = pts[i - 1][:2], pts[i][:2]
        seg = math.hypot(xb - xa, zb - za)
        acc += seg
        if acc < 30 or seg == 0:
            continue
        acc = 0.0
        k += 1
        nx, nz = -(zb - za) / seg, (xb - xa) / seg
        side = 1 if k % 2 else -1
        x, z = int(round(xb + nx * side * 4.4)), int(round(zb + nz * side * 4.4))
        if not is_land(g, x, z) or g.h2[z - P.Z0, x - P.X0] >= 0 or g.use[z - P.Z0, x - P.X0] in (land.WALLLINE,
                                                                                                  land.YARD):
            continue
        if not (g.window[0] <= x <= g.window[2] and g.window[1] <= z <= g.window[3]):
            continue
        if abs(x - P.RIBCAGE[0]) < 13 and P.RIBCAGE[1] - 4 < z < P.RIBCAGE[2] + 4:
            continue
        gy = H(g, x, z)
        if not _soil(w, x, gy, z) or w.name(x, gy + 1, z) not in SOFT:
            continue
        w.set(x, gy, z, "polished_andesite")
        kit.note(c, "deadlamp" if k % 4 == 0 else "lampstump", x, gy + 1, z)
        lamps += 1
    log("sites: %d marks, %d lamp footings on the King's Road" % (n, lamps))


def build(w, g, log=print):
    x1, z1, x2, z2 = g.window

    def seen(x, z, r):
        return x1 - r <= x <= x2 + r and z1 - r <= z <= z2 + r
    if seen(STEEL[0], STEEL[1], 20):
        steel_field(w, g, log)
    if seen(P.ALTAR[0], P.ALTAR[1], 24):
        rite_ring(w, g, log)
    if seen(TOLL[0], TOLL[1], 24):
        toll_house(w, g, log)
    if seen(P.RIBCAGE[0], (P.RIBCAGE[1] + P.RIBCAGE[2]) // 2, 60):
        ribcage(w, g, log)
    if seen(SPIRES[0], SPIRES[1], 26):
        black_teeth(w, g, log)
    if seen(HOLDOUT[0], HOLDOUT[1], 12):
        holdout(w, g, log)
    if seen(PLINTH[0], PLINTH[1], 12):
        kings_plinth(w, g, log)
    if seen(SHRINE[0], SHRINE[1], 8):
        shrine(w, g, log)
    sites(w, g, log)
