"""Hub round 5 (2026-11-28, "110 %"): edit the LIVE hub world instead of rebuilding it.

  python gen_hub5.py <live world region dir> <outdir> <dir with tower.bin>

Reads the hub world as it is (anvil.py), changes it in the generator volume and writes only the difference:
``hub5_delta.nbt`` (a sparse structure template: place it at its corner on a copy of the live world, every block
that is not listed stays as it is) and ``hub5.json`` (the place command and every coordinate AetherionPit needs;
``patch_hub5.py`` writes them into the config).

What changes:
- Sky Brawl is gone: the storm gate at the east end and the arena island with its cloud.
- The Sky Path left the tower: the old stones around it are removed, the new course starts under a blossom arch
  at the east rim and runs over floating stones, a wind gust, three bounce clouds and a landing deck to the wind
  bell on the north-east islet (every hop is checked by skypath.py).
- The empty lawns get places: a sunset balcony over the west rim, a rune circle (north-west), a round garden
  (south-west), a lantern grove (north-east), with paths around the shrine that link them; petals under the
  cherries, a few boulders. The four stair benches of the plaza make room for bench props, the outfitter's stall
  grows to five barrels.
"""
import json
import math
import os
import sys

import numpy as np

import anvil
import gen_skyisle as G
import gen_hub2 as H
import skypath
from gen_skyisle import V, rnd, choose, disc_iter, fbm
from nbtio import write_structure

GROUND = 64
STAND = GROUND + 1
INFO = {}
LIGHTS = []
BENCHES = []
TOROS = []
PERSIST_LEAF = "[distance=1,persistent=true,waterlogged=false]"


# ----------------------------------------------------------------------------- small helpers

def name(x, y, z):
    return V.get(x, y, z).split("[")[0]


def soft(x, y, z):
    n = name(x, y, z)
    return n == "air" or n in G.SOFT or n == "light"


def is_lawn(x, z):
    return name(x, GROUND, z) in ("grass_block", "moss_block", "coarse_dirt", "dirt_path", "rooted_dirt", "dirt",
                                  "packed_mud", "mud_bricks", "granite", "dripstone_block", "podzol") and soft(x, STAND, z)


def clear_soft(x, z, y0=STAND, y1=STAND + 2):
    for y in range(y0, y1 + 1):
        if name(x, y, z) in G.SOFT:
            V.set(x, y, z, "air")


def light(x, y, z, level=14):
    if soft(x, y, z):
        V.set(x, y, z, "light[level=%d,waterlogged=false]" % level)


def free_box(x0, y0, z0, x1, y1, z1):
    for x in range(x0, x1 + 1):
        for y in range(y0, y1 + 1):
            for z in range(z0, z1 + 1):
                if not soft(x, y, z):
                    return False
    return True


def bench(x, z, yaw, y=STAND):
    """a bench prop: keep its footprint free"""
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            clear_soft(math.floor(x) + dx, math.floor(z) + dz, y, y + 1)
    BENCHES.append({"x": round(x, 2), "y": float(y), "z": round(z, 2), "yaw": float(yaw)})


def toro(x, z, yaw=0.0, y=STAND):
    """a stone lantern prop with a light block beside it"""
    clear_soft(x, z, y, y + 2)
    light(x, y + 1, z, 13)
    TOROS.append({"type": "model", "code": 8125, "x": x + 0.5, "y": float(y), "z": z + 0.5, "yaw": float(yaw),
                  "scale": 1.25, "glow": True})


def yaw_to(x, z, tx, tz):
    """Minecraft yaw looking from (x, z) to (tx, tz)"""
    return round(math.degrees(math.atan2(-(tx - x), tz - z)), 1)


# ----------------------------------------------------------------------------- 1. Sky Brawl goes

def remove_brawl():
    a = V.a
    x0, x1 = 117 - G.X0, a.shape[0]
    y0, y1 = 20 - G.Y0, 100 - G.Y0
    z0, z1 = -32 - G.Z0, 32 - G.Z0 + 1
    a[x0:x1, y0:y1, z0:z1] = V.p("air")


def remove_storm_gate():
    kinds = ("deepslate", "copper", "lightning_rod", "end_gateway", "wall_banner", "soul")
    for x in range(40, 45):
        for z in range(-6, 7):
            for y in range(STAND, STAND + 14):
                n = name(x, y, z)
                if any(k in n for k in kinds) or n == "light":
                    V.set(x, y, z, "air")
            n = name(x, GROUND, z)
            if any(k in n for k in kinds):
                V.set(x, GROUND, z, "grass_block[snowy=false]")
    H.path([(38, 0), (45, 0)], 2, 13)


def remove_old_path(tower_cells):
    """the stones that spiralled around the tower: every block there that is not the tower's and looks like the course"""
    cfg = INFO["old_parkour"]
    cx, cz = 6.5, -30.5
    stone = {"mossy_stone_bricks", "calcite", "chiseled_stone_bricks", "polished_andesite", "moss_block",
             "chiseled_sandstone", "amethyst_block", "smooth_sandstone", "heavy_weighted_pressure_plate",
             "light_weighted_pressure_plate", "hanging_roots", "pointed_dripstone", "cave_vines", "cave_vines_plant",
             "cherry_planks", "stripped_cherry_wood", "cherry_fence", "cherry_stairs", "potted_flowering_azalea_bush"}
    removed = 0
    for x in range(-12, 27):
        for z in range(-52, -11):
            if math.hypot(x + 0.5 - cx, z + 0.5 - cz) > 17.5:
                continue
            for y in range(65, 100):
                if (x, y, z) in tower_cells:
                    continue
                s = V.get(x, y, z)
                n = s.split("[")[0]
                if y == 65 and n in ("hanging_roots", "moss_block", "cherry_planks", "cherry_fence", "cherry_stairs"):
                    continue
                if n in stone or (n == "cherry_leaves" and "persistent=true" in s):
                    V.set(x, y, z, "air")
                    removed += 1
    # the finish terrace: lanterns, a leaf or two
    fx, fy, fz = cfg["finish"]
    for x in range(fx - 3, fx + 4):
        for z in range(fz - 3, fz + 4):
            for y in range(fy - 4, fy + 3):
                if (x, y, z) in tower_cells:
                    continue
                n = name(x, y, z)
                if n in ("lantern", "flowering_azalea_leaves", "cherry_leaves", "light") or n in stone:
                    V.set(x, y, z, "air")
                    removed += 1
    # the start plate on the lawn
    sx, sy, sz = cfg["start"]
    V.set(sx, sy, sz, "air")
    for dx in range(-1, 2):
        for dz in range(-1, 2):
            if name(sx + dx, GROUND, sz + dz) in ("chiseled_sandstone", "smooth_sandstone"):
                V.set(sx + dx, GROUND, sz + dz, "grass_block[snowy=false]")
    return removed


# ----------------------------------------------------------------------------- 2. the plaza and the stall

def plaza_benches():
    for x in range(12, 29):
        for z in range(-8, 9):
            if name(x, STAND, z) in ("spruce_stairs", "spruce_trapdoor"):
                V.set(x, STAND, z, "air")
    for (x, z) in ((16.5, -3.5), (24.5, -3.5), (24.5, 4.5), (16.5, 4.5)):
        bench(x, z, yaw_to(x, z, 20.5, 0.5))


def stall():
    """the outfitter's counter grows from three barrels to five: six wares need the room"""
    z = 18
    post = V.get(26, STAND, z)
    slab = V.get(27, STAND + 3, z)
    trap = V.get(27, STAND + 3, z - 1)
    barrel = V.get(27, STAND, z)
    ok = (name(26, STAND, z) == "cherry_fence" and name(27, STAND, z) == "barrel"
          and free_box(25, STAND, z, 25, STAND + 3, z) and free_box(31, STAND, z, 31, STAND + 3, z)
          and not soft(25, GROUND, z) and not soft(31, GROUND, z))
    x0, x1 = (25, 31) if ok else (26, 30)
    if ok:
        for y in range(STAND, STAND + 3):
            V.set(26, y, z, "air")
            V.set(30, y, z, "air")
            V.set(x0, y, z, post)
            V.set(x1, y, z, post)
        for x in range(x0 + 1, x1):
            V.set(x, STAND, z, barrel)
        for x in range(x0, x1 + 1):
            V.set(x, STAND + 3, z, slab)
            if soft(x, STAND + 3, z - 1) or name(x, STAND + 3, z - 1) == "cherry_trapdoor":
                V.set(x, STAND + 3, z - 1, trap)
    if name(28, STAND + 1, z) == "flower_pot" or name(28, STAND + 1, z).startswith("potted"):
        V.set(28, STAND + 1, z, "air")
    for x in range(x0, x1 + 1):
        clear_soft(x, z - 1)
        clear_soft(x, z - 2)
    n = 6
    left, right = x0 + 1 + 0.45, x1 - 0.45
    wares = [[round(left + (right - left) * i / (n - 1), 2), float(STAND + 1), z + 0.5] for i in range(n)]
    light(x0 + 3, STAND + 2, z - 1, 14)
    INFO["stall"] = {"yaw": 180.0, "wares": wares}
    INFO["plaque_shop"] = {"x": x0 - 0.9, "y": float(STAND), "z": z - 0.9, "yaw": 180.0}
    clear_soft(x0 - 1, z - 1)


# ----------------------------------------------------------------------------- 3. the Sky Path

STONE_MATS = ["calcite", "mossy_stone_bricks", "chiseled_stone_bricks", "polished_andesite", "moss_block",
              "chiseled_sandstone", "amethyst_block", "cherry_leaves" + PERSIST_LEAF, "smooth_quartz"]


def stone(cells, y, k):
    """a stepping stone: one or two blocks with something hanging below"""
    for (x, z) in cells:
        V.set(x, y, z, STONE_MATS[k % len(STONE_MATS)])
        for yy in range(y + 1, y + 4):
            V.set(x, yy, z, "air")
    x, z = cells[0]
    if k % 3 == 0:
        V.set(x, y - 1, z, "pointed_dripstone[thickness=tip,vertical_direction=down,waterlogged=false]")
    elif k % 3 == 1:
        V.set(x, y - 1, z, "cave_vines[age=25,berries=true]")
    else:
        V.set(x, y - 1, z, "hanging_roots[waterlogged=false]")


def sky_rock(cx, cz, top_y, r, depth, seed, grass=True):
    """a small floating rock that tapers to a point underneath; its top is flat"""
    cells = []
    for x, z, d in disc_iter(cx, cz, r + 0.5):
        edge = r + 0.5 * float(fbm(x, 0, z, 2.5, 2, seed))
        if d > edge:
            continue
        k = max(0.0, 1.0 - d / max(edge, 0.5))
        dd = max(1, int(round(1 + depth * k ** 1.6 + 1.2 * float(fbm(x, 9, z, 4, 2, seed + 1)))))
        for j in range(dd + 1):
            y = top_y - j
            rr = float(rnd(x, y, z, seed))
            if j == 0:
                s = "grass_block[snowy=false]" if grass else "calcite"
            elif j <= 2:
                s = "dirt" if grass else "calcite"
            elif rr < 0.12:
                s = "calcite"
            elif rr < 0.5:
                s = "andesite"
            elif rr < 0.6:
                s = "tuff"
            else:
                s = "stone"
            V.set(x, y, z, s)
        for y in range(top_y + 1, top_y + 6):
            V.set(x, y, z, "air")
        if float(rnd(x, 3, z, seed)) < 0.14:
            V.set(x, top_y - dd - 1, z, "cave_vines[age=25,berries=%s]" % ("true" if rnd(x, 4, z, seed) < 0.5 else "false"))
        elif float(rnd(x, 5, z, seed)) < 0.1:
            V.set(x, top_y - dd - 1, z, "pointed_dripstone[thickness=tip,vertical_direction=down,waterlogged=false]")
        cells.append((x, z))
    return cells


def little_cloud(x0, z0, floor_y, seed, n=5):
    """a bounce cloud: a flat n x n top of wool with a fluffy body under and around it"""
    cx, cz = x0 + n / 2.0, z0 + n / 2.0
    G.blob(cx, floor_y - 1.0, cz, n / 2.0 + 1.3, 1.7, n / 2.0 + 1.3, lambda X, Y, Z: (
        "white_wool" if rnd(X, Y, Z, seed) < 0.8 else "snow_block"), seed, 0.25, only_air=True)
    for x in range(x0 - 4, x0 + n + 4):
        for z in range(z0 - 4, z0 + n + 4):
            for y in range(floor_y + 1, floor_y + 6):
                if name(x, y, z) in ("white_wool", "snow_block"):
                    V.set(x, y, z, "air")
    for x in range(x0, x0 + n):
        for z in range(z0, z0 + n):
            V.set(x, floor_y, z, "white_wool")
    # a few lumps on the rim, outside the landing square
    for x in range(x0 - 2, x0 + n + 2):
        for z in range(z0 - 2, z0 + n + 2):
            if x0 <= x < x0 + n and z0 <= z < z0 + n:
                continue
            if name(x, floor_y, z) in ("white_wool", "snow_block") and rnd(x, 11, z, seed) < 0.45:
                V.set(x, floor_y + 1, z, "white_wool" if rnd(x, 12, z, seed) < 0.7 else "snow_block")


def sky_path():
    P = []          # (label, (x0, x1, z0, z1), floor y)

    def plat(label, x0, x1, z0, z1, y):
        P.append((label, (x0, x1, z0, z1), y))

    # --- the blossom arch and the start
    for x in range(45, 51):
        for z in range(-2, 3):
            if name(x, GROUND, z) != "air":
                V.set(x, GROUND, z, G.paver(x, z, 51))
                clear_soft(x, z)
    for x in range(45, 51):
        V.set(x, GROUND, 0, "smooth_quartz")
    V.set(48, GROUND, 0, "chiseled_quartz_block")
    V.set(48, STAND, 0, "light_weighted_pressure_plate[power=0]")
    for z in (-3, 3):
        for y in range(STAND, STAND + 4):
            V.set(46, y, z, "stripped_cherry_log[axis=y]")
        V.set(46, GROUND, z, "polished_diorite")
    for z in range(-3, 4):
        V.set(46, STAND + 4, z, "stripped_cherry_log[axis=z]")
    leaf = "cherry_leaves" + PERSIST_LEAF
    for z in range(-4, 5):
        if abs(z) != 2:
            V.set(46, STAND + 5, z, leaf)
    for (dx, y, z) in ((1, 4, -3), (-1, 4, 3), (0, 4, -4), (0, 4, 4), (0, 3, -4), (0, 3, 4), (1, 5, 0), (-1, 5, -1),
                       (-1, 5, 2), (1, 5, 3), (0, 6, -1), (0, 6, 1), (0, 6, 0)):
        V.set(46 + dx, STAND + y, z, leaf)
    for z in (-2, 2):
        V.set(46, STAND + 3, z, "lantern[hanging=true,waterlogged=false]")
        light(47, STAND + 2, z, 14)
    for (x, z) in ((45, -4), (47, 4), (48, -3), (49, 3), (44, 3)):
        if is_lawn(x, z) and name(x, GROUND, z) == "grass_block":
            V.set(x, STAND, z, "pink_petals[facing=north,flower_amount=%d]" % (2 + (x + z) % 3))
    plat("start", 45, 50, -2, 2, GROUND)

    # --- leg A: the blossom steps
    k = 0
    for (label, cells, y) in (("A1", [(53, 0)], 64), ("A2", [(56, -1)], 65), ("A3", [(59, -3), (59, -4)], 65),
                              ("A4", [(60, -7)], 66), ("A5", [(61, -10)], 66)):
        stone(cells, y, k)
        k += 1
        xs = [c[0] for c in cells]
        zs = [c[1] for c in cells]
        plat(label, min(xs), max(xs), min(zs), max(zs), y)

    # --- the wind pulpit: a small rock with two posts, the gust blows from its north half
    sky_rock(61, -14, 66, 2.6, 5, 701)
    for x in range(59, 64):
        for z in range(-16, -11):
            if name(x, 66, z) == "air" and abs(x - 61) + abs(z + 14) <= 3:
                V.set(x, 65, z, "stone")
            if name(x, 66, z) != "air" or abs(x - 61) + abs(z + 14) <= 3:
                V.set(x, 66, z, "calcite" if (x + z) % 2 else "smooth_quartz")
    for x in (59, 63):
        if name(x, 66, -15) != "air":
            V.set(x, 67, -15, "quartz_pillar[axis=y]")
            V.set(x, 68, -15, "white_stained_glass")
            V.set(x, 69, -15, "sea_lantern")
    plat("W1", 60, 62, -16, -12, 66)
    gust_src = (61.5, 67.0, -14.6)
    # --- the first rest: a grassy rock with a little tree and the checkpoint
    sky_rock(67, -30, 69, 4.2, 9, 702)
    for x in range(64, 71):
        for z in range(-34, -26):
            if name(x, 69, z) == "air":
                V.set(x, 69, z, "grass_block[snowy=false]")
                V.set(x, 68, z, "dirt")
    V.set(67, 69, -30, "chiseled_sandstone")
    V.set(67, 70, -30, "heavy_weighted_pressure_plate[power=0]")
    G.azalea_bush(70, 69, -31, 703, 1.3)
    V.set(65, 70, -28, "lantern[hanging=false,waterlogged=false]")
    V.set(64, 70, -31, "pink_petals[facing=east,flower_amount=3]")
    light(66, 71, -29, 13)
    plat("CP1", 64, 70, -34, -27, 69)
    gust_dst = (67.0, 70.0, -30.0)

    # --- leg B: the star stones
    for (label, cells, y) in (("B1", [(66, -37)], 70), ("B2", [(64, -40)], 70), ("B3", [(62, -42)], 71),
                              ("B4", [(62, -45), (62, -46)], 71), ("B5", [(60, -48)], 72), ("B6", [(57, -49)], 72)):
        stone(cells, y, k)
        k += 1
        xs = [c[0] for c in cells]
        zs = [c[1] for c in cells]
        plat(label, min(xs), max(xs), min(zs), max(zs), y)
    # the second checkpoint sits on the two-block stone
    V.set(62, 71, -45, "chiseled_sandstone")
    V.set(62, 71, -46, "smooth_sandstone")
    V.set(62, 72, -45, "heavy_weighted_pressure_plate[power=0]")

    # --- the cloud stairs
    # (x0, z0 of the 5x5 top, floor y): north-west and up, then a hook east towards the deck. They stand far
    # enough apart that no cloud hangs over the landing square of the one before it (a thrown player first goes
    # straight up).
    clouds = [(51, -54, 71), (43, -58, 77), (35, -62, 82), (42, -69, 87)]
    for i, (x0, z0, y) in enumerate(clouds):
        little_cloud(x0, z0, y, 710 + i)
        plat("C%d" % (i + 1), x0, x0 + 4, z0, z0 + 4, y)

    # --- the landing deck at the bell islet. The last throw comes in from the west-south-west: the deck is wide,
    # nothing stands on it, and the way from it to the bell is level.
    DX0, DX1, DZ0, DZ1 = 53, 59, -63, -57
    for x in range(DX0, DX1 + 1):
        for z in range(DZ0, DZ1 + 1):
            if x == DX0 or z in (DZ0, DZ1):
                # a frame of logs on the three open sides
                s = "stripped_cherry_log[axis=%s]" % ("z" if x == DX0 and z not in (DZ0, DZ1) else "x")
            elif abs(x - 57) <= 1 and abs(z + 60) <= 1:
                # the landing mark in the middle
                s = "chiseled_quartz_block" if (x, z) == (57, -60) else "smooth_quartz"
            else:
                s = "cherry_planks"
            V.set(x, 92, z, s)
            for y in range(93, 99):
                if name(x, y, z) != "air":
                    V.set(x, y, z, "air")
    for (x, z) in ((DX0, DZ0), (DX0, DZ1), (DX0 + 3, DZ0), (DX0 + 3, DZ1)):
        V.set(x, 91, z, "stripped_cherry_log[axis=y]")
        V.set(x, 90, z, "cherry_fence")
    for z in (DZ0, DZ1):
        for x in range(DX0 + 1, DX1 + 1):
            if name(x, 91, z) == "air":
                V.set(x, 91, z, "cherry_slab[type=top,waterlogged=false]")
    for (x, z) in ((DX0, DZ0), (DX0, DZ1), (DX1, DZ0), (DX1, DZ1), (56, -60)):
        light(x, 94, z, 14)
    plat("deck", DX0, DX1, DZ0, DZ1, 92)

    # --- the bell beam on the islet's west lawn
    for x in range(59, 65):
        for z in range(-63, -56):
            for y in range(93, 98):
                n = name(x, y, z)
                if n in G.SOFT and n != "pink_petals":
                    V.set(x, y, z, "air")
    # the islet's lawn: whole between deck and bell, and level everywhere (it had small bumps; the cloud that
    # takes players home glides low over it)
    for x in range(60, 73):
        for z in range(-68, -55):
            for y in (93, 94):
                if name(x, y, z) in ("grass_block", "dirt", "coarse_dirt", "moss_block", "podzol", "rooted_dirt"):
                    V.set(x, y, z, "air")
            if z in range(-62, -57) and name(x, 92, z) == "air":
                V.set(x, 92, z, "grass_block[snowy=false]")
            if name(x, 92, z) in ("dirt", "coarse_dirt", "rooted_dirt") and name(x, 93, z) == "air":
                V.set(x, 92, z, "grass_block[snowy=false]")
    for z in (-62, -57):
        if name(62, 92, z) == "air":
            V.set(62, 92, z, "grass_block[snowy=false]")
        for y in range(93, 96):
            V.set(62, y, z, "stripped_cherry_log[axis=y]")
    for z in range(-63, -55):
        V.set(62, 96, z, "stripped_cherry_log[axis=z]")
    V.set(62, 97, -62, "cherry_leaves" + PERSIST_LEAF)
    V.set(62, 97, -57, "cherry_leaves" + PERSIST_LEAF)
    V.set(62, 97, -63, "cherry_leaves" + PERSIST_LEAF)
    for z in (-61, -58):
        V.set(62, 95, z, "lantern[hanging=true,waterlogged=false]")
    light(61, 94, -60, 14)
    bell = [62.5, 96.0, -59.5, 90.0]

    # --- check every hop
    report = []
    order = ["start", "A1", "A2", "A3", "A4", "A5", "W1"]
    order2 = ["CP1", "B1", "B2", "B3", "B4", "B5", "B6", "C1"]
    byname = {p[0]: p for p in P}
    worst = 9.0
    for seq in (order, order2):
        for a, b in zip(seq, seq[1:]):
            m, gap = skypath.hop_margin(byname[a][1], byname[a][2], byname[b][1], byname[b][2])
            report.append("%-5s -> %-5s gap %.2f dy %+d margin %.2f" % (a, b, gap, byname[b][2] - byname[a][2], m))
            worst = min(worst, m)
    if worst < 0.6:
        raise SystemExit("Sky Path: a hop is too hard\n" + "\n".join(report))

    # --- the throws (wind, little clouds): the plugin aims each one at its landing spot, see skypath.throw
    def solid(x, y, z):
        n = name(math.floor(x), math.floor(y), math.floor(z))
        return not (n in ("air", "light", "pink_petals", "cave_vines", "cave_vines_plant", "hanging_roots", "vine")
                    or n in G.SOFT or n.endswith("pressure_plate"))

    def check_throw(label, box, to, ticks, inside):
        """Every start in the box (x0, x1, z0, z1, floor y), standing or in mid-jump, on a fast or a slow
        connection, with a server that keeps time or hangs. Hands off or holding W towards the landing spot, the
        flight has to end inside the landing
        square (`inside(x, z)`). Holding W to one side or backwards all the way may end on the rim of the cloud
        (one block up or down), but never in the void."""
        x0, x1, z0, z1, y = box
        cases = clean = rim = 0
        far = 0.0
        bad = []
        for sx in (x0 + 0.3, (x0 + x1) / 2.0, x1 - 0.3):
            for sz in (z0 + 0.3, (z0 + z1) / 2.0, z1 - 0.3):
                d = math.hypot(to[0] - sx, to[2] - sz)
                ux, uz = (to[0] - sx) / d, (to[2] - sz) / d
                for grounded, sy in ((True, y), (False, y + 0.5), (False, y + 1.2)):
                    for fwd, steer in ((None, "hands off"), ((ux, uz), "W ahead"), ((-uz, ux), "W left"),
                                       ((uz, -ux), "W right"), ((-ux, -uz), "W back")):
                        # (ticks the server is behind, what the plugin takes that for, ticks its steps come late)
                        for lag, late, slow in ((0, 0, 0), (3, 3, 0), (4, 2, 0), (1, 3, 0), (0, 4, 0), (6, 4, 0),
                                                (0, 0, 3), (2, 2, 6), (0, 0, 9)):
                            land, t, why = skypath.throw((sx, sy, sz), to, ticks, solid, fwd, grounded, lag, late,
                                                         slow=slow)
                            cases += 1
                            what = "%s from (%.1f, %.1f, %.1f) %s, %s, lag %d/%d, slow %d" % (
                                label, sx, sy, sz, "standing" if grounded else "in a jump", steer, lag, late, slow)
                            if land is None:
                                bad.append(what + ": " + why)
                                continue
                            far = max(far, math.hypot(land[0] - to[0], land[2] - to[2]))
                            level = abs(land[1] - to[1]) < 0.01
                            if level and inside(land[0], land[2]):
                                clean += 1
                            elif steer in ("W left", "W right", "W back") and abs(land[1] - to[1]) <= 1.01:
                                rim += 1
                            else:
                                bad.append(what + ": lands at (%.1f, %.1f, %.1f)" % land)
        report.append("%-7s %d starts: %d land in the square, %d on its rim; furthest %.1f from the middle" % (
            label, cases, clean, rim, far))
        if bad:
            raise SystemExit("\n".join(report) + "\nSky Path, %d throws go wrong:\n  " % len(bad) + "\n  ".join(bad[:25]))

    FLIGHT = 22
    gust_box = (60.0, 63.0, -16.4, -14.2, 67.0)
    gust_to = (67.5, 70.0, -30.0)
    check_throw("gust", gust_box, gust_to, FLIGHT, lambda x, z: 64.0 <= x <= 71.0 and -34.0 <= z <= -26.0)
    bouncers = []
    tops = [(c[0] + 2.5, c[2] + 1.0, c[1] + 2.5) for c in clouds]
    targets = tops[1:] + [(57.5, 93.0, -59.5)]
    for i, (x0, z0, y) in enumerate(clouds):
        to = targets[i]
        if i + 1 < len(clouds):
            nx0, nz0 = clouds[i + 1][0], clouds[i + 1][1]
            inside = (lambda x, z, nx0=nx0, nz0=nz0: nx0 - 0.2 <= x <= nx0 + 5.2 and nz0 - 0.2 <= z <= nz0 + 5.2)
        else:
            inside = (lambda x, z: 53.0 <= x <= 61.7 and -63.0 <= z <= -56.0)
        check_throw("cloud %d" % (i + 1), (float(x0), x0 + 5.0, float(z0), z0 + 5.0, y + 1.0), to, FLIGHT, inside)
        bouncers.append({"min": [x0 - 0.2, y + 0.9, z0 - 0.2], "max": [x0 + 5.2, y + 1.6, z0 + 5.2],
                         "to": [round(c, 2) for c in to], "ticks": FLIGHT})
    print("\n".join(report))

    # the cloud's way home. It first glides low to the deck, then up and over the island to the plaza. The bell
    # beam, its posts and the islet's tree stand between some places and the deck: the plugin flies the first of
    # these ways out that is free (HubParkour.wayHome), and every place a player can stand on is checked here.
    ride = [[57.0, 94.3, -59.8], [53.0, 97.2, -55.0], [48.0, 96.0, -40.0], [38.0, 88.0, -26.0], [30.0, 78.0, -12.0],
            [25.5, 70.0, -3.0], [23.5, 65.6, 0.5]]
    ride_vias = [[],
                 [[62.5, 93.6, -57.9]],
                 [[65.0, 93.6, -59.2], [62.5, 93.6, -57.9]],
                 [[63.5, 93.6, -64.2]],
                 [[67.5, 93.6, -58.4], [64.5, 93.6, -58.3], [62.5, 93.6, -57.9]],
                 [[69.0, 93.6, -59.0], [66.5, 93.6, -58.2], [62.5, 93.6, -57.9]]]

    def spline(pts, t):
        n = len(pts) - 1
        f = max(0.0, min(1.0, t)) * n
        k = min(n - 1, int(math.floor(f)))
        u = f - k
        p0, p1, p2, p3 = pts[max(0, k - 1)], pts[k], pts[k + 1], pts[min(n, k + 2)]
        return [0.5 * ((2 * p1[c]) + (-p0[c] + p2[c]) * u + (2 * p0[c] - 5 * p1[c] + 4 * p2[c] - p3[c]) * u * u
                       + (-p0[c] + 3 * p1[c] - 3 * p2[c] + p3[c]) * u ** 3) for c in range(3)]

    def rider_hits(pos):
        for dy in (0.15, 1.15):
            for dx in (-0.35, 0.0, 0.35):
                for dz in (-0.35, 0.0, 0.35):
                    if solid(pos[0] + dx, pos[1] + dy, pos[2] + dz):
                        return (math.floor(pos[0] + dx), math.floor(pos[1] + dy), math.floor(pos[2] + dz))
        return None

    def free_air(pts, legs):
        n = len(pts) - 1
        for i in range(0, legs * 24 + 1):
            if rider_hits(spline(pts, i / 24.0 / n)):
                return False
        return True

    def way_home(start):
        first = None
        for via in ride_vias:
            pts = [start] + via + ride
            if first is None:
                first = pts
            if free_air(pts, min(len(pts) - 1, len(via) + 2)):
                return pts, True
        return first, False

    # the common part of every way (from the deck point on) is free
    tail = [ride[0]] + ride
    for i in range(0, 3001):
        t = i / 3000.0
        if t * (len(tail) - 1) > len(tail) - 1 - 0.12:
            break           # the last bit is the landing on the plaza floor
        hit = rider_hits(spline(tail, t))
        if hit:
            raise SystemExit("Sky Path: the cloud home flies through %s %s" % (hit, name(*hit)))
    # from every place on the islet and the deck
    stuck = []
    cells = 0
    for x in range(52, 74):
        for z in range(-70, -54):
            if solid(x + 0.5, 92.5, z + 0.5) and not solid(x + 0.5, 93.5, z + 0.5) and not solid(x + 0.5, 94.5, z + 0.5):
                for (ox, oz) in ((0.5, 0.5), (0.31, 0.31), (0.69, 0.31), (0.31, 0.69), (0.69, 0.69)):
                    start = [x + ox, 93.0, z + oz]
                    if rider_hits(start):
                        continue        # cannot stand there (a block beside it)
                    cells += 1
                    if not way_home(start)[1]:
                        stuck.append((round(start[0], 2), round(start[2], 2)))
    if stuck:
        raise SystemExit("Sky Path: no free way home for the cloud from %d places: %s" % (len(stuck), stuck[:40]))
    print("ride home: a free way out from each of %d places on the islet" % cells)

    INFO["parkour"] = {
        "start": [48, STAND, 0],
        "checkpoints": [[67, 70, -30], [62, 72, -45]],
        "bell": bell,
        "board": [43.6, float(STAND), -3.6, 62.0],
        "gusts": [{"min": [gust_box[0], 66.9, gust_box[2]], "max": [gust_box[1], 69.6, gust_box[3]],
                   "to": list(gust_to), "ticks": FLIGHT}],
        "bouncers": bouncers,
        "ride": ride,
        "ride-vias": ride_vias,
    }
    for (x, z) in ((43, -4), (44, -4), (43, -3), (44, -3), (45, -4)):
        clear_soft(x, z)
    bench(47.6, 5.2, -90.0)
    return P


# ----------------------------------------------------------------------------- 4. places on the empty lawns

def path(points, hw=1, seed=31):
    H.path(points, hw, seed)


def petals_under_cherries(seed=41):
    """a carpet of fallen petals under every cherry canopy (natural leaves only), thinning out towards its edge"""
    n = 0
    for x in range(-58, 56):
        for z in range(-62, 52):
            if not (name(x, GROUND, z) == "grass_block" and V.get(x, STAND, z) == "air"):
                continue
            cover = 0
            for y in range(STAND + 2, STAND + 12):
                if name(x, y, z) == "cherry_leaves":
                    cover = 1
                    break
            if not cover:
                continue
            r = float(rnd(x, 2, z, seed))
            if r < 0.34:
                V.set(x, STAND, z, "pink_petals[facing=%s,flower_amount=%d]" % (
                    ("north", "east", "south", "west")[int(r * 97) % 4], 1 + int(r * 31) % 4))
                n += 1
    return n


def boulder(x, z, seed, big=False):
    if not is_lawn(x, z):
        return
    mats = [("mossy_cobblestone", 2), ("andesite", 2), ("stone", 2), ("cobblestone", 1), ("tuff", 1)]
    cells = [(0, 0, 0), (1, 0, 0), (0, 0, 1)] + ([(0, 1, 0), (1, 0, 1), (-1, 0, 0)] if big else [])
    for i, (dx, dy, dz) in enumerate(cells):
        if dy == 0 and not is_lawn(x + dx, z + dz):
            continue
        V.set(x + dx, STAND + dy, z + dz, choose(mats, float(rnd(x + dx, dy, z + dz, seed))))
    for (dx, dz) in ((-1, 1), (2, 0), (0, -1), (1, 2)):
        if is_lawn(x + dx, z + dz) and name(x + dx, GROUND, z + dz) == "grass_block" and rnd(x + dx, 7, z + dz, seed) < 0.6:
            V.set(x + dx, STAND, z + dz, "fern" if rnd(x + dx, 8, z + dz, seed) < 0.5 else "short_grass")
    if big and soft(x, STAND + 2, z):
        V.set(x, STAND + 2, z, "moss_carpet")


def flower(x, z, kind):
    if name(x, GROUND, z) == "grass_block" and V.get(x, STAND, z) == "air":
        V.set(x, STAND, z, kind)
        return True
    return False


def balcony():
    """the sunset balcony: a half-round terrace that reaches out over the west rim, a rail, two benches, a telescope"""
    cx, cz, r = -52, 0, 6.3
    floor = GROUND
    cells = []
    for x, z, d in disc_iter(cx, cz, r):
        if x > -47:
            continue
        cells.append((x, z, d))
    for (x, z, d) in cells:
        had = name(x, floor, z) != "air"
        ring = d > r - 1.2
        s = "polished_diorite" if ring else G.paver(x, z, 61)
        if abs(z) <= 0 and not ring:
            s = "smooth_quartz"
        V.set(x, floor, z, s)
        for y in range(floor + 1, floor + 6):
            if name(x, y, z) != "air":
                V.set(x, y, z, "air")
        if not had:
            # the part over the void: a tapering stone belly under it
            k = max(0.0, 1.0 - d / r)
            depth = 1 + int(round(3.5 * k ** 0.8 + 1.0 * float(fbm(x, 3, z, 3, 2, 62))))
            for j in range(1, depth + 1):
                rr = float(rnd(x, floor - j, z, 62))
                V.set(x, floor - j, z, "calcite" if rr < 0.2 else ("andesite" if rr < 0.6 else "stone"))
            if float(rnd(x, 1, z, 63)) < 0.2:
                V.set(x, floor - depth - 1, z, "cave_vines[age=25,berries=true]")
    V.set(cx, floor, cz, "chiseled_quartz_block")
    # the rail along the outer edge, open towards the island
    inside = {(x, z) for (x, z, d) in cells}
    for (x, z, d) in cells:
        if x > -52:
            continue
        edge = any((x + dx, z + dz) not in inside for dx in (-1, 0, 1) for dz in (-1, 0, 1))
        if edge:
            V.set(x, floor + 1, z, "diorite_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]")
    for z in (-6, 6):
        V.set(-52, floor + 1, z, "chiseled_quartz_block")
        V.set(-52, floor + 2, z, "lantern[hanging=false,waterlogged=false]")
        light(-51, floor + 2, z, 14)
    # the walls connect themselves when the game places them: give them their neighbours now
    connect_walls(-60, -45, floor + 1, -8, 8)
    bench(-50.0, -3.0, 90.0)
    bench(-50.0, 4.0, 90.0)
    INFO["telescope"] = {"type": "model", "code": 8127, "x": -55.5, "y": float(floor + 1), "z": 0.5, "yaw": 180.0, "scale": 1.3}
    for (x, z) in ((-47, -5), (-47, 6)):
        if is_lawn(x, z):
            toro(x, z, 90.0)
    INFO["balcony"] = [cx + 0.5, float(floor + 1), cz + 0.5]


def connect_walls(x0, x1, y, z0, z1):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if name(x, y, z) != "diorite_wall":
                continue
            side = {}
            for face, (dx, dz) in (("east", (1, 0)), ("west", (-1, 0)), ("south", (0, 1)), ("north", (0, -1))):
                n = name(x + dx, y, z + dz)
                side[face] = "low" if n in ("diorite_wall", "chiseled_quartz_block") else "none"
            straight = (side["east"] != "none" and side["west"] != "none" and side["north"] == "none" and side["south"] == "none") or \
                       (side["north"] != "none" and side["south"] != "none" and side["east"] == "none" and side["west"] == "none")
            V.set(x, y, z, "diorite_wall[east=%s,north=%s,south=%s,up=%s,waterlogged=false,west=%s]" % (
                side["east"], side["north"], side["south"], "false" if straight else "true", side["west"]))


def rune_circle():
    """seven old stones around a round floor with a rune ring in it; the plugin lets it glow"""
    cx, cz = -27, -39
    for x, z, d in disc_iter(cx, cz, 8.2):
        if not is_lawn(x, z):
            continue
        clear_soft(x, z)
        r = float(rnd(x, 1, z, 71))
        if d < 2.6:
            V.set(x, GROUND, z, "polished_andesite" if (x + z) % 2 else "chiseled_stone_bricks")
        elif d < 3.6:
            V.set(x, GROUND, z, "amethyst_block" if int(math.degrees(math.atan2(z - cz, x - cx)) // 30) % 2 == 0 else "calcite")
        elif d < 5.2:
            if r < 0.5:
                V.set(x, GROUND, z, choose([("coarse_dirt", 2), ("moss_block", 2), ("stone_bricks", 1), ("mossy_stone_bricks", 1)], r * 2))
        elif 6.0 <= d <= 7.3 and r < 0.3:
            V.set(x, GROUND, z, "moss_block")
    V.set(cx, GROUND, cz, "amethyst_block")
    stones = []
    for k in range(7):
        a = math.radians(k * 360 / 7 + 12)
        x, z = round(cx + math.cos(a) * 6.4), round(cz + math.sin(a) * 6.4)
        if not is_lawn(x, z):
            continue
        h = 2 + (k * 5) % 3
        if k == 4:
            # one has fallen over
            dx, dz = round(math.cos(a)), round(math.sin(a))
            for j in range(3):
                if is_lawn(x + dx * j, z + dz * j):
                    V.set(x + dx * j, STAND, z + dz * j, "mossy_cobblestone" if j % 2 else "stone")
            continue
        for j in range(h):
            rr = float(rnd(x, j, z, 72))
            s = "mossy_cobblestone" if rr < 0.3 else ("andesite" if rr < 0.55 else ("stone" if rr < 0.85 else "cobblestone"))
            if j == h - 2 and h >= 3:
                s = "chiseled_stone_bricks"
            V.set(x, STAND + j, z, s)
        V.set(x, STAND + h, z, "stone_slab[type=bottom,waterlogged=false]" if k % 2 else "mossy_cobblestone_slab[type=bottom,waterlogged=false]")
        if k % 3 == 0:
            V.set(x, STAND + h - 1, z, "amethyst_block")
        stones.append((x, z))
    light(cx, STAND + 2, cz, 11)
    for (x, z) in ((cx - 3, cz + 5), (cx + 4, cz - 4), (cx + 5, cz + 3)):
        flower(x, z, "allium")
    # 2026-11-28: straight south of the circle, looking in between two stones (the old spot faced a stone)
    bench(cx + 0.5, cz + 9.4, 180.0)
    INFO["rune_circle"] = {"x": cx + 0.5, "y": float(STAND) + 0.04, "z": cz + 0.5, "r": 3.4}
    INFO["floater_circle"] = {"type": "model", "code": 8106, "x": cx + 0.5, "y": float(STAND) + 2.3, "z": cz + 0.5,
                              "scale": 1.1, "bob": 0.25, "spin": 40, "tilt": 0}


def garden():
    """a round garden: a low hedge with four gates, rings of flowers by colour, a bird bath in the middle"""
    cx, cz = -24, 33
    hedge = "flowering_azalea_leaves" + PERSIST_LEAF
    hedge2 = "azalea_leaves" + PERSIST_LEAF
    rings = [(5.4, 6.4, None), (4.2, 5.2, ("pink_tulip", "peony")), (3.0, 4.0, ("allium", "cornflower")),
             (1.8, 2.8, ("oxeye_daisy", "white_tulip", "lily_of_the_valley"))]
    for x, z, d in disc_iter(cx, cz, 7.0):
        if not is_lawn(x, z):
            continue
        clear_soft(x, z)
        on_cross = abs(x - cx) <= 0 or abs(z - cz) <= 0
        if on_cross and d > 1.2:
            V.set(x, GROUND, z, "calcite" if (x + z) % 2 else "polished_diorite")
            continue
        if 5.4 <= d <= 6.5:
            if abs(x - cx) <= 1 or abs(z - cz) <= 1:
                continue
            V.set(x, STAND, z, hedge if rnd(x, 2, z, 81) < 0.45 else hedge2)
            continue
        for (r0, r1, kinds) in rings[1:]:
            if r0 <= d <= r1 and kinds:
                kind = kinds[int(rnd(x, 3, z, 82) * len(kinds)) % len(kinds)]
                if kind == "peony":
                    V.set(x, STAND, z, "peony[half=lower]")
                    V.set(x, STAND + 1, z, "peony[half=upper]")
                else:
                    V.set(x, STAND, z, kind)
                V.set(x, GROUND, z, "grass_block[snowy=false]")
    # the bird bath
    for (dx, dz) in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
        V.set(cx + dx, GROUND, cz + dz, "smooth_quartz")
        clear_soft(cx + dx, cz + dz)
    V.set(cx, STAND, cz, "quartz_pillar[axis=y]")
    V.set(cx, STAND + 1, cz, "water_cauldron[level=3]")
    for (x, z, yw) in ((cx - 2, cz - 8, 0.0), (cx + 2, cz - 8, 0.0)):
        if is_lawn(x, z):
            toro(x, z, yw)
    light(cx, STAND + 3, cz, 12)
    # 2026-11-28: at the end of the south path, looking at the bird bath (the old spot faced the hedge)
    bench(cx + 0.5, cz + 7.3, 180.0)
    INFO["garden"] = {"x": cx + 0.5, "y": STAND + 0.6, "z": cz + 0.5, "r": 4.6, "n": 5}


def grove():
    """the north-east: stone lanterns under the cherries, a look-out bench towards the bell islet"""
    for (x, z) in ((27, -19), (35, -25), (42, -30)):
        if is_lawn(x, z):
            toro(x, z, 0.0)
    path([(21, -9), (26, -17), (34, -24), (41, -30), (45, -32)], 1, 91)
    if is_lawn(46, -33) and is_lawn(47, -33):
        bench(46.6, -33.0, yaw_to(46.6, -33.0, 62, -59))
    for (x, z, big) in ((30, -31, True), (38, -35, False), (48, -24, False), (23, -27, False)):
        boulder(x, z, 92, big)
    for (x, z, kind) in ((32, -29, "cornflower"), (33, -30, "oxeye_daisy"), (36, -33, "pink_tulip"), (40, -27, "allium"),
                         (44, -28, "lily_of_the_valley"), (29, -23, "azure_bluet")):
        flower(x, z, kind)


def lawn_paths():
    """two paths around the shrine link the west balcony with the plaza; the new places hang on them"""
    north = [(-2, -5), (-6, -14), (-8, -23), (-16, -30), (-24, -33), (-34, -30), (-42, -24), (-48, -14), (-50, -7)]
    south = [(-2, 5), (-5, 14), (-8, 23), (-15, 27), (-24, 26), (-35, 27), (-43, 22), (-48, 12), (-50, 6)]
    path(north, 1, 33)
    path(south, 1, 34)
    for (x, z) in ((-6, -19), (-21, -29), (-39, -27), (-46, -18), (-6, 19), (-12, 26), (-39, 25), (-46, 16)):
        if is_lawn(x, z) and name(x, GROUND, z) == "grass_block":
            toro(x, z, 0.0)
    for (x, z, big) in ((-14, -47, True), (-38, -44, False), (-45, -36, False), (-14, 40, True), (-40, 37, False),
                        (-52, -17, False), (-20, -22, False), (6, 28, False)):
        boulder(x, z, 35, big)
    for i, (x, z) in enumerate(((-18, -45), (-10, -36), (-33, -50), (-40, -35), (-33, 40), (-45, 30), (0, 24),
                                (9, 40), (-17, 43), (-53, 8), (-53, -11))):
        if is_lawn(x, z):
            G.azalea_bush(x, GROUND, z, 36 + i, 1.2 + (i % 2) * 0.3)
    kinds = ("cornflower", "oxeye_daisy", "pink_tulip", "allium", "azure_bluet", "lily_of_the_valley", "white_tulip", "poppy")
    for x in range(-56, 10):
        for z in range(-54, 46):
            if not (name(x, GROUND, z) == "grass_block" and V.get(x, STAND, z) == "air"):
                continue
            # flowers gather in a few drifts along the paths, the open lawn stays clean
            near = any(name(x + dx, GROUND, z + dz) in ("dirt_path", "packed_mud") for dx in (-2, -1, 0, 1, 2) for dz in (-2, -1, 0, 1, 2))
            drift = float(fbm(x, 0, z, 9, 2, 37))
            r = float(rnd(x, 6, z, 37))
            if near and drift > 0.25 and r < 0.3:
                V.set(x, STAND, z, kinds[int(drift * 40 + (x // 6)) % len(kinds)])
            elif near and r < 0.08:
                V.set(x, STAND, z, "short_grass")


def zen_garden():
    """the north meadow: a dry garden of raked sand with three stones, bamboo at both ends, a bench in front"""
    cx, cz = 2, -47
    stones = [(cx - 4, cz + 1, True), (cx + 1, cz - 1, False), (cx + 5, cz + 1, True)]
    for x in range(cx - 11, cx + 12):
        for z in range(cz - 7, cz + 8):
            if not is_lawn(x, z):
                continue
            d = math.hypot((x - cx) / 8.0, (z - cz) / 4.6)
            if d > 1.22:
                continue
            clear_soft(x, z, STAND, STAND + 2)
            if d > 1.0:
                V.set(x, GROUND, z, "polished_andesite" if (x + z) % 3 else "mossy_cobblestone")
                continue
            # raked lines: rings around the stones, straight lines between them
            near = min(math.hypot(x - sx, z - sz) for (sx, sz, _) in stones)
            line = (int(round(near)) % 2 == 0) if near < 3.4 else ((z - cz) % 2 == 0)
            V.set(x, GROUND, z, "smooth_sandstone" if line else "sand")
    mats = [("mossy_cobblestone", 2), ("andesite", 2), ("stone", 1), ("tuff", 1)]
    for (sx, sz, big) in stones:
        V.set(sx, STAND, sz, choose(mats, float(rnd(sx, 1, sz, 121))))
        if big:
            V.set(sx + 1, STAND, sz, choose(mats, float(rnd(sx + 1, 1, sz, 121))))
            V.set(sx, STAND + 1, sz, choose(mats, float(rnd(sx, 2, sz, 121))))
            V.set(sx, STAND + 2, sz, "moss_carpet")
            V.set(sx + 1, STAND + 1, sz, "moss_carpet")
        else:
            V.set(sx, STAND + 1, sz, "moss_carpet")
    # bamboo at both ends (stage 1: it never grows on)
    for (bx, bz, n, seed) in ((cx - 11, cz - 1, 9, 122), (cx + 12, cz, 9, 123)):
        placed = 0
        for k in range(40):
            x = bx + int(round((rnd(k, 1, bz, seed) - 0.5) * 4.4))
            z = bz + int(round((rnd(k, 2, bx, seed) - 0.5) * 6.4))
            if placed >= n or not is_lawn(x, z) or name(x, GROUND, z) != "grass_block" or name(x, STAND, z) == "bamboo":
                continue
            clear_soft(x, z, STAND, STAND + 9)
            h = 5 + int(rnd(x, 3, z, seed) * 4)
            if not all(soft(x, STAND + j, z) for j in range(h)):
                continue
            for j in range(h):
                leaves = "large" if j >= h - 2 else ("small" if j == h - 3 else "none")
                V.set(x, STAND + j, z, "bamboo[age=%d,leaves=%s,stage=1]" % (1 if h > 6 else 0, leaves))
            placed += 1
    for (x, z) in ((cx - 7, cz + 5), (cx + 8, cz + 5)):
        if is_lawn(x, z):
            toro(x, z, 0.0)
    if is_lawn(cx, cz + 7):
        bench(cx + 0.5, cz + 7.4, 180.0)
    light(cx, STAND + 3, cz, 11)
    # it hangs on a loop: from the rune circle's path, behind the tower, to the lantern grove
    path([(-16, -30), (-14, -38), (-11, -43), (cx - 9, cz + 3)], 1, 124)
    path([(cx + 9, cz + 3), (17, -42), (22, -35), (26, -27), (26, -17)], 1, 125)
    INFO.setdefault("fireflies", []).append({"x": cx + 0.5, "y": STAND + 0.2, "z": cz + 0.5, "r": 9.0, "n": 5})


def hanami_hill():
    """the south lawn: one big old cherry with lanterns in its branches, blankets and benches under it"""
    tx, tz = -3, 36
    for x in range(tx - 2, tx + 3):
        for z in range(tz - 2, tz + 3):
            clear_soft(x, z, STAND, STAND + 2)
    G.cherry_tree(tx, GROUND, tz, 131, h=9, spread=1.45)
    # lanterns hang from the canopy
    hung = 0
    for k in range(60):
        x = tx + int(round((rnd(k, 1, tz, 132) - 0.5) * 16))
        z = tz + int(round((rnd(k, 2, tx, 132) - 0.5) * 16))
        if hung >= 7 or math.hypot(x - tx, z - tz) < 2.5:
            continue
        for y in range(STAND + 9, STAND + 3, -1):
            if name(x, y, z) == "cherry_leaves" and V.get(x, y - 1, z) == "air" and V.get(x, y - 2, z) == "air":
                V.set(x, y - 1, z, "lantern[hanging=true,waterlogged=false]")
                hung += 1
                break
    # two blankets and two benches, all looking west to the gate
    for (bx, bz, a, b) in ((tx - 5, tz - 2, "red_carpet", "white_carpet"), (tx + 3, tz + 4, "light_blue_carpet", "white_carpet")):
        for dx in range(3):
            for dz in range(2):
                x, z = bx + dx, bz + dz
                if is_lawn(x, z) and name(x, GROUND, z) == "grass_block":
                    clear_soft(x, z)
                    V.set(x, STAND, z, a if (dx + dz) % 2 == 0 else b)
    for (x, z) in ((tx - 4.5, tz + 3.5), (tx + 2.5, tz - 4.5)):
        if is_lawn(math.floor(x), math.floor(z)):
            bench(x, z, yaw_to(x, z, -20, 0))
    for (x, z) in ((tx - 7, tz + 2), (tx + 6, tz - 2)):
        if is_lawn(x, z) and name(x, GROUND, z) == "grass_block":
            toro(x, z, 0.0)
    light(tx + 1, STAND + 3, tz + 1, 12)
    path([(-8, 23), (-7, 28), (-6, 32)], 1, 133)
    INFO.setdefault("fireflies", []).append({"x": tx + 0.5, "y": STAND + 0.2, "z": tz + 0.5, "r": 10.0, "n": 6})


def wild_patch(cx, cz, r, seed, density=0.5):
    """a patch of meadow: tall grass, ferns and wild flowers, thick in the middle and loose at the rim"""
    kinds = ("poppy", "dandelion", "azure_bluet", "oxeye_daisy", "cornflower", "allium", "white_tulip", "pink_tulip")
    for x, z, d in disc_iter(cx, cz, r):
        if not (is_lawn(x, z) and name(x, GROUND, z) == "grass_block" and V.get(x, STAND, z) == "air"):
            continue
        edge = r * (0.75 + 0.35 * float(fbm(x, 0, z, 5, 2, seed)))
        if d > edge:
            continue
        k = float(rnd(x, 1, z, seed))
        if k > density * (1.0 - 0.55 * d / max(edge, 1.0)):
            continue
        q = float(rnd(x, 2, z, seed))
        if q < 0.36:
            V.set(x, STAND, z, "short_grass")
        elif q < 0.50:
            V.set(x, STAND, z, "fern")
        elif q < 0.60 and V.get(x, STAND + 1, z) == "air":
            V.set(x, STAND, z, "tall_grass[half=lower]")
            V.set(x, STAND + 1, z, "tall_grass[half=upper]")
        elif q < 0.66 and V.get(x, STAND + 1, z) == "air":
            V.set(x, STAND, z, "large_fern[half=lower]")
            V.set(x, STAND + 1, z, "large_fern[half=upper]")
        else:
            # flowers of one or two kinds per patch
            V.set(x, STAND, z, kinds[(seed + int(q * 100) % 2 * 3) % len(kinds)])


def meadows():
    """the corners that were only grass: patches of wild meadow, a few more stones, lanterns along the north-east rim"""
    for i, (x, z, r) in enumerate(((38, -44, 6.5), (20, -50, 5.0), (-14, -52, 4.5), (-46, 22, 5.5), (-40, -22, 4.5),
                                   (44, -14, 5.0), (10, 42, 4.5), (-28, 44, 4.5), (46, 20, 4.0), (-52, -28, 4.0))):
        wild_patch(x, z, r, 141 + i)
    for (x, z, big) in ((36, -41, True), (41, -47, False), (22, -52, False), (-48, 25, False), (12, 44, False)):
        boulder(x, z, 151, big)
    for (x, z) in ((33, -49), (44, -40)):
        if is_lawn(x, z) and name(x, GROUND, z) == "grass_block":
            toro(x, z, 0.0)
    for (x, z, r, n) in ((38.5, -44.5, 7.0, 4), (-45.5, 22.5, 6.0, 3), (44.5, -14.5, 6.0, 3)):
        INFO.setdefault("fireflies", []).append({"x": x, "y": STAND + 0.2, "z": z, "r": r, "n": n})


def duck_and_pond():
    # 2026-11-28: on the east shore, looking across the water at the duck (the old one sat inside the azalea)
    bench(42.5, 11.5, 90.0)


# ----------------------------------------------------------------------------- main

def main(region_dir, outdir, srcdir):
    os.makedirs(outdir, exist_ok=True)
    n = anvil.load_world(region_dir, V, G.X0, G.Y0, G.Z0)
    before = V.a.copy()
    pal_before = len(V.pal)
    print("loaded", n, "sections,", pal_before, "states")

    tower = H.Schem("tower", os.path.join(srcdir, "tower.bin"))
    tower_cells = set()
    for lx, ly, lz, s, wx, wy, wz in tower.cells():
        tower_cells.add((wx, wy, wz))
    INFO["old_parkour"] = {"start": [16, 65, -23], "finish": [7, 92, -48]}

    remove_brawl()
    remove_storm_gate()
    print("old Sky Path blocks removed:", remove_old_path(tower_cells))
    plaza_benches()
    stall()
    plats = sky_path()
    lawn_paths()
    balcony()
    rune_circle()
    garden()
    grove()
    zen_garden()
    hanami_hill()
    meadows()
    duck_and_pond()
    print("petals:", petals_under_cherries())

    # ---------------------------------------------------------------- export the difference
    diff = np.argwhere(V.a != before)
    if len(diff) == 0:
        raise SystemExit("nothing changed")
    mn = diff.min(axis=0)
    mx = diff.max(axis=0)
    size = (mx - mn + 1).tolist()
    used = {}
    pal = []
    blocks = []
    for (ix, iy, iz) in diff:
        s = V.pal[V.a[ix, iy, iz]]
        if s not in used:
            used[s] = len(pal)
            pal.append(s)
        blocks.append((int(ix - mn[0]), int(iy - mn[1]), int(iz - mn[2]), used[s]))
    corner = [int(mn[0] + G.X0), int(mn[1] + G.Y0), int(mn[2] + G.Z0)]
    write_structure(os.path.join(outdir, "hub5_delta.nbt"), size, pal, blocks, {})
    np.savez_compressed(os.path.join(outdir, "hub5_vol.npz"), a=V.a, pal=np.array(V.pal, dtype=object))
    INFO["corner"] = corner
    INFO["size"] = size
    INFO["blocks"] = len(blocks)
    INFO["place"] = "place template minecraft:hub5_delta %d %d %d" % tuple(corner)
    INFO["forceload"] = "forceload add %d %d %d %d" % (corner[0], corner[2], corner[0] + size[0], corner[2] + size[2])
    INFO["benches"] = BENCHES
    INFO["toros"] = TOROS
    INFO.pop("old_parkour", None)
    INFO["scrolls"] = {
        "welcome": {"x": 20.5, "y": float(STAND), "z": -6.2, "yaw": -35.0},
        "aetherion": {"x": -3.5, "y": float(STAND), "z": -5.4, "yaw": -66.0},
        "duck": {"x": 36.5, "y": float(STAND), "z": 5.3, "yaw": 180.0},
    }
    INFO["plaques"] = {
        "discord": {"x": 21.7, "y": float(STAND), "z": -10.8, "yaw": 10.0},
        "modpack": {"x": 11.4, "y": float(STAND), "z": -15.5, "yaw": -20.0},
        "shop": INFO.pop("plaque_shop"),
    }
    for sc in list(INFO["scrolls"].values()) + list(INFO["plaques"].values()):
        clear_soft(math.floor(sc["x"]), math.floor(sc["z"]))
    INFO["guide_path"] = [[25.5, 65.0, 0.5], [18.0, 65.0, 0.5], [11.0, 65.0, 0.5], [4.0, 65.0, 0.5], [-3.0, 65.0, 0.5],
                          [-7.0, 67.0, 0.0], [-12.0, 68.0, 0.0], [-17.0, 68.0, 0.0], [-20.0, 68.0, 0.0]]
    INFO["butterflies"] = [INFO.pop("garden"),
                           {"x": 31.5, "y": 65.6, "z": -29.5, "r": 4.0, "n": 3},
                           {"x": -20.5, "y": 65.6, "z": -32.0, "r": 3.5, "n": 2},
                           {"x": -9.5, "y": 65.6, "z": 25.5, "r": 3.5, "n": 3}]
    INFO["platforms"] = [[p[0], list(p[1]), p[2]] for p in plats]
    with open(os.path.join(outdir, "hub5.json"), "w") as f:
        json.dump(INFO, f, indent=1)
    print("delta:", len(blocks), "blocks, corner", corner, "size", size, "states", len(pal))


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2], sys.argv[3])
