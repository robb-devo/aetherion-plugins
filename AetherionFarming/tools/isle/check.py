"""Checks of the dumped Farming Isle. Exit code 1 when one fails.

  python check.py <out dir>

1. Paths: a player walks from the landing to every place, person, gate, sluice and field (a full block, slab or
   stair underfoot, two free blocks above, one block up at most, three down). Every mark must lie within two
   blocks of ground the walk reached (Robb: "jeder Ort hängt an einem Weg").
2. Terraces are closed: without the road's flights nobody gets from one terrace up to the next (the walk is run
   again with each gate's flight blocked; the terrace above must then be out of reach).
3. Water: every farmland block has water within four blocks on its own level.
4. People: no two talking people stand closer than twelve blocks; each has free ground to stand on.
5. The landing: open sky over the stage; nothing of the isle north of it above the landing's height.
"""
import collections
import json
import os
import sys

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
TOOLKIT = os.environ.get("ISLE_TOOLKIT") or os.path.normpath(
    os.path.join(HERE, "..", "..", "..", "AetherionTutorial", "tools", "isle"))
sys.path.insert(0, TOOLKIT)

from world import base_name, is_full, props_of  # noqa: E402

FREE = {"air", "light", "short_grass", "tall_grass", "fern", "large_fern", "dandelion", "poppy", "oxeye_daisy",
        "cornflower", "azure_bluet", "allium", "pink_tulip", "white_tulip", "orange_tulip", "lily_of_the_valley",
        "water", "wheat", "carrots", "potatoes", "beetroots", "sugar_cane", "nether_wart", "pumpkin_stem",
        "melon_stem", "attached_pumpkin_stem", "attached_melon_stem", "hanging_roots"}
PEOPLE = ("elsie", "pip", "hattie", "bram", "marta", "old_wren", "gus", "tobias", "miller", "cellar_keeper")
SKIP = {"mill_sails", "water_wheel", "spring_source", "edge_fall", "hanging_pool", "landing_pool", "spring"}


def classify(palette):
    """Per palette id: free to stand in, and the height of its top in half blocks (0 = no footing)."""
    free = np.zeros(len(palette), dtype=bool)
    top = np.zeros(len(palette), dtype=np.int8)
    for i, state in enumerate(palette):
        n = base_name(state)
        p = props_of(state)
        if n in FREE or n.endswith(("_door", "_sign", "_carpet", "_pressure_plate")) or (
                n.endswith("_trapdoor") and p.get("open") == "true"):
            free[i] = True
        if n.endswith("_slab"):
            top[i] = 2 if p.get("type") in ("top", "double") else 1
        elif n.endswith("_stairs"):
            top[i] = 2 if p.get("half") == "top" else 1
        elif n in ("dirt_path", "farmland", "soul_sand") or (n != "air" and n not in FREE and is_full(n)):
            top[i] = 2
    return free, top


def walk(blocks, free, top, start, blocked=None):
    """Breadth-first over standing places (x, z, height in half blocks above y0)."""
    sy, sz, sx = blocks.shape

    def footing(x, z, h):
        y, half = divmod(h, 2)
        if not (0 <= x < sx and 0 <= z < sz and 1 <= y < sy - 3):
            return False
        if blocked is not None and blocked[z, x]:
            return False
        if half:
            return top[blocks[y, z, x]] == 1 and bool(free[blocks[y + 1, z, x]] and free[blocks[y + 2, z, x]])
        return top[blocks[y - 1, z, x]] == 2 and bool(free[blocks[y, z, x]] and free[blocks[y + 1, z, x]])

    seen = set()
    todo = collections.deque()
    x0, y0, z0 = start
    for h in range(2 * y0 - 4, 2 * y0 + 5):
        if footing(x0, z0, h):
            seen.add((x0, z0, h))
            todo.append((x0, z0, h))
            break
    while todo:
        x, z, h = todo.popleft()
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            nx, nz = x + dx, z + dz
            for nh in range(h + 2, h - 7, -1):
                if footing(nx, nz, nh):
                    if (nx, nz, nh) not in seen:
                        seen.add((nx, nz, nh))
                        todo.append((nx, nz, nh))
                    break
    return seen


def main(out):
    dump = os.path.join(out, "dump")
    meta = json.load(open(os.path.join(dump, "meta.json"), encoding="utf-8"))
    isle = json.load(open(os.path.join(out, "isle.json"), encoding="utf-8"))
    blocks = np.fromfile(os.path.join(dump, "blocks.u16"), dtype=np.uint16).reshape(meta["sy"], meta["sz"], meta["sx"])
    names = [base_name(s) for s in meta["palette"]]
    free, top = classify(meta["palette"])
    marks = dict(meta["marks"])
    for f in isle["fields"]:
        marks["field:" + f["id"]] = {"x": int(round(f["x"])), "y": f["y"], "z": int(round(f["z"]))}
    x0, y0, z0 = meta["x0"], meta["y0"], meta["z0"]
    fails = 0

    def cell(m):
        return m["x"] - x0, m["y"] - y0, m["z"] - z0

    def near(reached, m, r=2):
        x, y, z = cell(m)
        return any((x + dx, z + dz, h) in reached for dx in range(-r, r + 1) for dz in range(-r, r + 1)
                   for h in range(2 * y - 3, 2 * y + 4))

    # 1. paths
    reached = walk(blocks, free, top, cell(marks["landing"]))
    bad = [k for k in sorted(marks) if k not in SKIP and not near(reached, marks[k], 4 if k.startswith("field:") else 2)]
    print("1 paths: %d places to stand, %d marks checked, not on a path: %d %s" % (
        len(reached), len(marks) - len(SKIP & set(marks)), len(bad), bad))
    fails += bool(bad)

    # 2. terraces are closed without their flight
    for f in isle["flights"]:
        if f["gate"] is None:
            continue
        blocked = np.zeros(blocks.shape[1:], dtype=bool)
        blocked[f["z0"] - z0:f["z0"] + f["run"] - z0, f["x"] - 4 - x0:f["x"] + 5 - x0] = True
        part = walk(blocks, free, top, cell(marks["landing"]), blocked)
        gate = marks["t%d_gate" % f["gate"]]
        above = [(x, z, h) for (x, z, h) in part if h >= 2 * (f["high"] + 1 - y0)]
        ok = not near(part, gate) and not above
        print("2 terrace %d without its flight: %s (%d standing places at or above it)" % (
            f["gate"], "closed" if ok else "OPEN", len(above)))
        if not ok:
            print("   e.g.", [(x + x0, h / 2 + y0, z + z0) for (x, z, h) in above[:6]])
        fails += not ok

    # 3. water for every farmland block
    wet = np.array([n == "water" or "waterlogged=true" in s for n, s in zip(names, meta["palette"])])[blocks]
    land = np.array([n == "farmland" for n in names])[blocks]
    reach = wet.copy()
    for _ in range(4):
        grown = reach.copy()
        for dz in (-1, 0, 1):
            for dx in (-1, 0, 1):
                grown[:, max(0, dz):reach.shape[1] + min(0, dz), max(0, dx):reach.shape[2] + min(0, dx)] |= \
                    reach[:, max(0, -dz):reach.shape[1] + min(0, -dz), max(0, -dx):reach.shape[2] + min(0, -dx)]
        reach = grown
    dry = land & ~reach
    print("3 water: %d farmland blocks, dry: %d" % (int(land.sum()), int(dry.sum())))
    if dry.any():
        ys, zs, xs = np.nonzero(dry)
        print("   e.g.", [(int(x) + x0, int(y) + y0, int(z) + z0) for x, y, z in list(zip(xs, ys, zs))[:6]])
    fails += bool(dry.any())

    # 4. people
    close = []
    for i, a in enumerate(PEOPLE):
        for b in PEOPLE[i + 1:]:
            if a in marks and b in marks:
                d = ((marks[a]["x"] - marks[b]["x"]) ** 2 + (marks[a]["z"] - marks[b]["z"]) ** 2) ** 0.5
                if d < 12 and abs(marks[a]["y"] - marks[b]["y"]) < 4:
                    close.append((a, b, round(d, 1)))
    missing = [p for p in PEOPLE if p not in marks]
    buried = []
    for p in PEOPLE:
        if p in marks:
            x, y, z = cell(marks[p])
            if not (top[blocks[y - 1, z, x]] == 2 and free[blocks[y, z, x]] and free[blocks[y + 1, z, x]]):
                buried.append(p)
    print("4 people: %d, missing %s, closer than 12: %s, no room to stand: %s" % (
        len(PEOPLE) - len(missing), missing, close, buried))
    fails += bool(close or missing or buried)

    # 5. the landing
    lx, ly, lz = cell(marks["landing"])
    sky = not blocks[ly:, lz - 6:lz + 7, lx - 6:lx + 7].any()
    north = not blocks[ly + 3:, :lz - 12, :].any()
    print("5 landing: open sky over the stage: %s, nothing higher to the north: %s" % (sky, north))
    fails += not (sky and north)
    print("OK" if not fails else "FAILED: %d checks" % fails)
    return 1 if fails else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1]))
