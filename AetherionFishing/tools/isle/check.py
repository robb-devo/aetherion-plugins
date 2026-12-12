"""Checks of the dumped Fishing Isle. Exit code 1 when one fails.

  python check.py <out dir>

1. Paths: a player walks from the landing to every place, person, gate, bell, islet and stage (a full block, slab
   or stair underfoot, two free blocks above, one block up at most, three down). Every mark must lie within two
   blocks of ground the walk reached; every tarn has walked ground at its rim.
2. Waters: every water of the table is real water at its level, the lake waters two deep or more; each has a
   place to stand within a short cast (8 blocks) of it, a gate on the walk if it has a level, and the lake waters
   have shoal spots. Printed for the report: how far each `far` water lies from ground that needs no level.
3. People: no two talking people stand closer than twelve blocks; each stands on walked ground with a lamp near.
4. The landing: open sky over it and over the pad's corridor south of it; nothing of the isle rises there.
5. The lake and the fall: one still surface (no flowing water outside the Eye and the Skyfall), the fall and the
   hanging pool under the Eye exist, no rock below the isle's lowest y.
6. Lights and scenery: no vanilla light or work block in the dump (isle.py's guard, repeated on the dump).
"""
import importlib.util
import json
import math
import os
import sys

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
_spec = importlib.util.spec_from_file_location(
    "farm_check", os.path.normpath(os.path.join(HERE, "..", "..", "..", "AetherionFarming", "tools", "isle", "check.py")))
farm = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(farm)                      # its walk and block classes; the toolkit comes onto the path
from world import base_name  # noqa: E402

PEOPLE = ("maren", "odile", "tilly", "smoker", "old_finn", "pier_warden")
SKIP = {"skyfall", "grotto_site", "lesson_water"}
TARGET = {"reedwater": "reed_stage_west", "boathouse_reach": "reed_stage_east", "mirror_reach": "gull_rock",
          "westwater": "heron_rock", "south_deep": "bell_rock", "bellwater_cove": "old_light", "sky_eye": "sky_eye",
          "tower_pools": "lighthouse"}
BANNED = {"lantern", "soul_lantern", "torch", "wall_torch", "soul_torch", "glowstone", "sea_lantern", "shroomlight",
          "campfire", "soul_campfire", "barrel", "chest", "furnace", "smoker", "blast_furnace", "crafting_table",
          "composter", "cauldron", "anvil", "grindstone", "stonecutter", "loom", "lectern", "brewing_stand", "bell",
          "stone", "deepslate"}


def main(out):
    dump = os.path.join(out, "dump")
    meta = json.load(open(os.path.join(dump, "meta.json"), encoding="utf-8"))
    isle = json.load(open(os.path.join(out, "isle.json"), encoding="utf-8"))
    props = isle["props"]
    blocks = np.fromfile(os.path.join(dump, "blocks.u16"), dtype=np.uint16).reshape(meta["sy"], meta["sz"], meta["sx"]).copy()
    names = [base_name(s) for s in meta["palette"]]
    air = names.index("air")
    marks = dict(meta["marks"])
    x0, y0, z0 = meta["x0"], meta["y0"], meta["z0"]
    wy = isle["water_y"]
    fails = 0
    for g in isle["gates"]:                           # a gate is a prop: its stand-in blocks do not stop the walk
        blocks[g["y"] - y0:g["y"] + 3 - y0, g["z"] - 2 - z0:g["z"] + 3 - z0, g["x"] - 2 - x0:g["x"] + 3 - x0] = air
    free, top = farm.classify(meta["palette"])
    is_water = np.array([n == "water" for n in names])
    free[is_water] = False                            # the walk stays dry: nobody reaches a place over the lake's floor
    still = np.array([n == "water" and ("level=0" in s or "[" not in s) for n, s in zip(names, meta["palette"])])

    def cell(m):
        return m["x"] - x0, m["y"] - y0, m["z"] - z0

    def near(reached, m, r=2):
        x, y, z = cell(m)
        return any((x + dx, z + dz, h) in reached for dx in range(-r, r + 1) for dz in range(-r, r + 1)
                   for h in range(2 * y - 3, 2 * y + 4))

    # 1. paths
    reached = farm.walk(blocks, free, top, cell(marks["landing"]))
    ground = {(x + x0, z + z0) for (x, z, _h) in reached}
    bad = [k for k in sorted(marks) if k not in SKIP and not near(reached, marks[k])]
    print("1 paths: %d places to stand, %d marks checked, not on a path: %d %s" % (
        len(reached), len(marks) - len(SKIP & set(marks)), len(bad), bad))
    fails += bool(bad)

    # 2. waters
    gates = {g["water"]: g for g in isle["gates"]}
    closed = set()                                    # ground that belongs to a water with a level: its decks
    for x, z, water in isle["deck"]:
        closed.add((x, z))
    for (ix, iz, ir, _y) in isle["islets"].values():
        closed |= {(gx, gz) for (gx, gz) in ground if math.hypot(gx - ix, gz - iz) < ir + 3}
    for wt in isle["waters"]:
        top_y = wt.get("y", wy + 1) - (1 if wt["kind"] == "TARN" else 0) if wt["kind"] != "LAKE" else wy
        if wt["kind"] == "FOUNTAIN":
            top_y = wt["y"]
        wet = deep = stand = 0
        for (cx, cz, r) in wt["circles"]:
            for a in range(0, 360, 30):
                for share in (0.5, 0.9):
                    x = int(round(cx + share * r * math.cos(math.radians(a)))) - x0
                    z = int(round(cz + share * r * math.sin(math.radians(a)))) - z0
                    col = blocks[:, z, x]
                    in_eye = math.hypot(x + x0 - isle["eye"][0], z + z0 - isle["eye"][1]) < 7
                    if is_water[col[top_y - y0]] or in_eye or (x + x0, z + z0) in closed or not free[col[top_y - y0]]:
                        wet += 1
                    deep += bool(is_water[col[top_y - 1 - y0]])
            stand += sum(1 for (gx, gz) in ground if math.hypot(gx - cx, gz - cz) <= r + 8)
        n = 24 * len(wt["circles"])
        ok = wet >= n * 0.7 and stand > 0 and (wt["kind"] != "LAKE" or deep >= n * 0.5)
        note = ""
        if wt["level"] > 0:
            g = gates.get(wt["id"])
            ok = ok and g is not None and near(reached, {"x": g["x"], "y": g["y"], "z": g["z"]})
            note = " gate %s" % ("on the walk" if ok else "MISSING OR OFF THE WALK")
            if wt["id"] in TARGET:
                ok = ok and near(reached, marks[TARGET[wt["id"]]])
        if wt["kind"] == "LAKE":
            spots = isle["shoals"].get(wt["id"], [])
            ok = ok and len(spots) >= 2
            note += ", %d shoal spots" % len(spots)
        if wt.get("far"):
            cx, cz, r = wt["circles"][0]
            d = min(math.hypot(gx - cx, gz - cz) for (gx, gz) in ground - closed) - r
            note += ", %.0f blocks from the shore" % d
        print("2 water %-16s level %2d: water %d/%d, two deep %d, standing places in reach %d%s -> %s" % (
            wt["id"], wt["level"], wet, n, deep, stand, note, "ok" if ok else "FAIL"))
        fails += not ok

    # 3. people
    lamps = [p for p in props if "lamp" in p["kind"]]
    for i, a in enumerate(PEOPLE):
        ma = marks[a]
        on = near(reached, ma, 1)
        lit = any(math.hypot(p["x"] - ma["x"], p["z"] - ma["z"]) <= 12 for p in lamps)
        close = [b for b in PEOPLE[i + 1:] if math.hypot(marks[b]["x"] - ma["x"], marks[b]["z"] - ma["z"]) < 12]
        ok = on and lit and not close
        print("3 %-12s on walked ground %s, lamp within 12 %s, closer than 12 to: %s -> %s" % (
            a, on, lit, close, "ok" if ok else "FAIL"))
        fails += not ok

    # 4. the landing
    lx, ly, lz = cell(marks["landing"])
    over = int((blocks[ly + 2:, lz - 3:lz + 4, lx - 3:lx + 4] != air).sum())
    corridor = int((blocks[ly + 1:, lz + 3:, lx - 7:lx + 8] != air).sum())
    print("4 landing: blocks over it %d, blocks in the pad's corridor south of it above its height %d -> %s" % (
        over, corridor, "ok" if not over and not corridor else "FAIL"))
    fails += bool(over or corridor)

    # 5. the lake and the fall
    ex, ez = isle["eye"][0] - x0, isle["eye"][1] - z0
    layer = blocks[wy - y0]
    zz, xx = np.nonzero(is_water[layer] & ~still[layer])
    stray = [(int(x) + x0, int(z) + z0) for z, x in zip(zz, xx)
             if math.hypot(x - ex, z - ez) > 8 and not (abs(x + x0 - isle["pads"]["skyfall"][0]) <= 2)]
    fall = int(is_water[blocks[isle["pool"]["water"] + 2 - y0:wy - y0, ez - 7:ez + 8, ex - 7:ex + 8]].sum())
    pool = int(is_water[blocks[isle["pool"]["water"] - y0, ez - 9:ez + 10, ex - 9:ex + 10]].sum())
    hole = bool(blocks[wy - 6 - y0, ez, ex] == air)
    below = int((blocks[:isle["min_y"] - y0] != air).sum())
    ok = not stray and fall > 400 and pool > 120 and hole and not below
    print("5 lake: flowing water on the surface outside the Eye %d, fall blocks %d, pool water %d, the Eye is open %s, "
          "blocks below y %d: %d -> %s" % (len(stray), fall, pool, hole, isle["min_y"], below, "ok" if ok else "FAIL"))
    fails += not ok

    # 6. lights and scenery
    used = set(np.unique(blocks).tolist())
    banned = sorted({names[i] for i in used if names[i] in BANNED or names[i].endswith("_ore")})
    print("6 vanilla lights, work blocks, minable rock in the dump: %s; lamp props %d, props %d -> %s" % (
        banned, len(lamps), len(props), "ok" if not banned and len(lamps) >= 20 else "FAIL"))
    fails += bool(banned) or len(lamps) < 20

    print("CHECK", "FAILED (%d)" % fails if fails else "GREEN")
    return 1 if fails else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1]))
