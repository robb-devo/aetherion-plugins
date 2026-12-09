"""Path check of the dumped isle: can a player walk from the landing to every place, without the lift?

  python check.py <out dir>

A player stands on a full block, a slab or a stair, needs two free blocks above, steps up at most one block and
drops at most three. The walk starts at the landing; the floor of the cavern is only reached by the lift, so it
is walked from the lift's landing there. Every mark that names a place or a person must be within two blocks of
ground the walk reached. Exit code 1 when a place hangs in the air (Robb: "jeder Ort hängt an einem Weg").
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
        "cornflower", "azure_bluet", "rail", "water", "structure_void", "glow_lichen"}
FLOOR_ONLY = {"last_lamp", "kalle_shaft", "kalle", "marta", "floor_pool", "floor_lift"}
SKIP = {"sheave", "winding_drum", "pond", "outer_fall", "fall_top", "sunder_window", "throat", "forge_hammer",
        "kip_spoil", "pump_house",
        "crew_pocket"}                 # closed in the rock until the tunnelling crew breaks through (TunnelCrew)


def classify(palette):
    """Per palette id: free to stand in (0/1), and the height of its top in half blocks (0 = no footing)."""
    free = np.zeros(len(palette), dtype=bool)
    top = np.zeros(len(palette), dtype=np.int8)
    for i, state in enumerate(palette):
        n = base_name(state)
        p = props_of(state)
        if n in FREE or n.endswith(("_door", "_sign", "_carpet", "_pressure_plate", "_trapdoor")) and (
                not n.endswith("_trapdoor") or p.get("open") == "true"):
            free[i] = True
        if n.endswith("_trapdoor") and p.get("open") != "true":
            top[i] = 2 if p.get("half") == "top" else 0
            free[i] = p.get("half") == "top" and False
        elif n.endswith("_slab"):
            top[i] = 2 if p.get("type") in ("top", "double") else 1
        elif n.endswith("_stairs"):
            top[i] = 2 if p.get("half") == "top" else 1
        elif n in ("dirt_path", "farmland", "slime_block", "honey_block") or (n != "air" and is_full(n)):
            top[i] = 2
    return free, top


def walk(blocks, meta, free, top, start):
    """Breadth-first over standing places (x, z, height in half blocks above y0). Returns the set reached."""
    sy, sz, sx = blocks.shape

    def footing(x, z, h):
        """Is there footing with its top at half-height h in this column, and head room over it?"""
        y, half = divmod(h, 2)
        if not (0 <= x < sx and 0 <= z < sz and 1 <= y < sy - 3):
            return False
        if half:                                           # the top of a low slab or a stair in cell y
            if top[blocks[y, z, x]] != 1:
                return False
            return bool(free[blocks[y + 1, z, x]] and free[blocks[y + 2, z, x]])
        if top[blocks[y - 1, z, x]] != 2:                  # the top of a full block in cell y - 1
            return False
        return bool(free[blocks[y, z, x]] and free[blocks[y + 1, z, x]])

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
    blocks = np.fromfile(os.path.join(dump, "blocks.u16"), dtype=np.uint16).reshape(meta["sy"], meta["sz"], meta["sx"])
    free, top = classify(meta["palette"])
    marks = meta["marks"]

    def cell(name):
        m = marks[name]
        return m["x"] - meta["x0"], m["y"] - meta["y0"], m["z"] - meta["z0"]

    upper = walk(blocks, meta, free, top, cell("landing"))
    lower = walk(blocks, meta, free, top, cell("floor_lift"))
    bad = []
    for name in sorted(marks):
        if name in SKIP:
            continue
        x, y, z = cell(name)
        reached = lower if name in FLOOR_ONLY else upper
        ok = any((x + dx, z + dz, h) in reached for dx in range(-2, 3) for dz in range(-2, 3)
                 for h in range(2 * y - 3, 2 * y + 4))
        if not ok:
            bad.append(name)
    print("walk from the landing: %d places to stand; from the lift on the floor: %d" % (len(upper), len(lower)))
    print("marks checked: %d, not on a path: %d %s" % (len(marks) - len(SKIP & set(marks)), len(bad), bad))
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1]))
