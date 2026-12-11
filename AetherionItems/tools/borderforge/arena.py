"""The little arena round the Borderlands powder altar on mmo-r (world `world`, altar 237.5 60 231.5), made clean.

Robb's combat test (2026-12-10): the altar and its light column are "mega cool", the arena round it feels cramped
and only its blocks want polish. What stood there: a stone plinth at y 60 speckled with ores, bedrock and
terracotta, a cobblestone colonnade with a three-deep roof five blocks south of the altar, a two-high slab bench
four blocks north of it, loose stairs and slab stubs. What this pass makes of it, and nothing else:

  - the altar (the 3x3 glass with the powder in its middle) and everything under it stay as they are;
  - a round paved floor at y 60, radius 11.5 round the altar: a pale ring round the altar, a dark inlaid ring,
    stone bricks (some cracked, some mossy) with eight pale spokes, a dark deepslate-tile border;
  - everything that stood on the old plinth inside radius 12.5 is cleared up to y 72 (colonnade, roof, bench),
    and so is the floating arch stub and its stair piles at the north mouth, where the road from Vex comes in;
  - two rings of stone-brick steps down to the ground where the ground lies lower;
  - seven broken pillars on the border (none to the north, where the road comes in), of different heights;
  - the invisible light blocks that lit the plinth are set again one above the new floor.

It reads the mmo-r survey (region files), writes a patch for exileforge's swap.py (which is world-agnostic: it
lays the named cells into the live chunks, keeps every other cell as the server has it now, backs up first, and
rolls back). Run:

  python3 arena.py <survey world folder> <stage folder> [--dump <folder>]
"""
import argparse
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
FORGE = os.path.normpath(os.path.join(HERE, "..", "..", "..", "AetherionCore", "tools", "exileforge"))
sys.path.insert(0, FORGE)

import core  # noqa: E402

AX, AY, AZ = 237, 60, 231            # the powder block; the altar is the 3x3 round it
R_FLOOR, R_CLEAR, R_STEP1, R_STEP2 = 11.5, 12.5, 12.5, 13.5
TOP = 72
NORTH_MOUTH = (226, 213, 249, 221)    # x1, z1, x2, z2: debris over the ground (y 57) in front of the arena's north side
SOFT = ("air", "cave_air", "void_air", "light", "dead_bush", "fern", "short_grass", "tall_grass", "cobweb")


def h(x, z, salt=0):
    """A fixed pseudo-random number in [0, 1) per cell (the same on every run)."""
    v = (x * 73856093) ^ (z * 19349663) ^ (salt * 83492791)
    v = (v ^ (v >> 13)) * 1274126177
    return ((v ^ (v >> 16)) & 0xFFFF) / 65536.0


def altar(x, z):
    return abs(x - AX) <= 1 and abs(z - AZ) <= 1


def ground(w, x, z):
    """The top cell of the column below y 61 that is not air, light or a plant."""
    for y in range(AY, AY - 20, -1):
        if w.name(x, y, z) not in SOFT:
            return y
    return AY - 20


def floor_state(x, z, d):
    ang = math.degrees(math.atan2(z - AZ, x - AX)) % 45.0
    spoke = min(ang, 45.0 - ang) * math.pi / 180.0 * d < 0.55
    if d <= 3.2:
        return "minecraft:polished_andesite"
    if d <= 4.3:
        return "minecraft:polished_deepslate"
    if d <= 9.6:
        if spoke:
            return "minecraft:polished_andesite"
        r = h(x, z, 1)
        if r < 0.14:
            return "minecraft:cracked_stone_bricks"
        if r < 0.22:
            return "minecraft:mossy_stone_bricks"
        return "minecraft:stone_bricks"
    return "minecraft:cracked_deepslate_tiles" if h(x, z, 2) < 0.18 else "minecraft:deepslate_tiles"


def facing_in(x, z):
    """A step faces the way one walks up it: towards the altar."""
    dx, dz = AX - x, AZ - z
    if abs(dx) >= abs(dz):
        return "east" if dx > 0 else "west"
    return "south" if dz > 0 else "north"


def build(w):
    n = dict(floor=0, cleared=0, steps=0, pillars=0, lights=0)
    x1, z1, x2, z2 = NORTH_MOUTH
    for z in range(z1, z2 + 1):
        for x in range(x1, x2 + 1):
            for y in range(58, TOP + 1):
                if w.name(x, y, z) not in ("air", "cave_air", "void_air", "light"):
                    w.set(x, y, z, "air")
                    n["cleared"] += 1
    span = int(R_STEP2) + 1
    for z in range(AZ - span, AZ + span + 1):
        for x in range(AX - span, AX + span + 1):
            d = math.hypot(x - AX, z - AZ)
            if altar(x, z) or d > R_STEP2:
                continue
            g = ground(w, x, z)
            if d <= R_CLEAR:
                for y in range(AY + 1, TOP + 1):
                    if w.name(x, y, z) not in ("air", "cave_air", "void_air"):
                        w.set(x, y, z, "air")
                        n["cleared"] += 1
            if d <= R_FLOOR:
                for y in range(min(g + 1, AY), AY):
                    w.set(x, y, z, "minecraft:stone")
                w.set(x, AY, z, floor_state(x, z, d))
                n["floor"] += 1
                if (x - AX) % 4 == 0 and (z - AZ) % 4 == 0 and d > 2.5:
                    w.set(x, AY + 1, z, "minecraft:light[level=12,waterlogged=false]")
                    n["lights"] += 1
                continue
            # the steps: only where the ground lies below them (never into a wall or a ruin that stands there)
            top = AY - 1 if d <= R_STEP1 else AY - 2
            if g >= top:
                continue
            if any(w.name(x, y, z) not in SOFT for y in range(g + 1, AY + 1)):
                continue
            for y in range(g + 1, top):
                w.set(x, y, z, "minecraft:stone_bricks")
            w.set(x, top, z, "minecraft:stone_brick_stairs[facing=%s,half=bottom,waterlogged=false]" % facing_in(x, z))
            for y in range(top + 1, AY + 1):
                w.set(x, y, z, "air")
            n["steps"] += 1
    # the pillars: on the border, every 45 degrees, none in the north (the road from Vex comes in there)
    heights = {0: 5, 45: 3, 90: 4, 135: 2, 180: 5, 225: 3, 315: 2}
    for deg, tall in heights.items():
        a = math.radians(deg)
        x, z = AX + round(10.6 * math.cos(a)), AZ + round(10.6 * math.sin(a))
        for i in range(tall):
            y = AY + 1 + i
            r = h(x, y, 3)
            st = "minecraft:mossy_stone_bricks" if r < 0.3 else (
                "minecraft:cracked_stone_bricks" if r < 0.55 else "minecraft:stone_bricks")
            w.set(x, y, z, st)
        cap = "minecraft:chiseled_stone_bricks" if tall >= 4 else "minecraft:stone_brick_slab[type=bottom,waterlogged=false]"
        w.set(x, AY + 1 + tall, z, cap)
        n["pillars"] += 1
    return n


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("survey")
    ap.add_argument("stage")
    ap.add_argument("--dump")
    a = ap.parse_args()
    w = core.Exile.read(a.survey)
    n = build(w)
    w.thaw_changed()
    w.finalize()
    m = w.export(a.stage)
    m["world"] = "world"
    import json
    with open(os.path.join(a.stage, "manifest.json"), "w", encoding="utf-8") as fh:
        json.dump(m, fh)
    print("arena: %(floor)d floor cells, %(cleared)d cleared, %(steps)d steps, %(pillars)d pillars, "
          "%(lights)d lights" % n)
    print("patch: %d cells in %d chunks (%s)" % (m["cells_changed"], m["chunks"], ", ".join(m["regions"])))
    if a.dump:
        w.dump(a.dump)


if __name__ == "__main__":
    main()
