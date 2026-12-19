"""Where the Hollow is, for the place plate (2026-12-18, Robb in the tunnel: "Highlands discovered" came up; the tunnel
and its room get a place of their own whose name is cryptic glyphs that flicker).

Reads a built island (an out dir with dump/ and isle.json) and walks the Hollow from its white room through every
open cell that has no sky straight above it (the mouth's hole and the gallery's slits stay outside: whoever stands in
daylight there is still on the slope). Writes, per block column (x, z), the lowest and highest cell the walk reached:
AetherionItems/src/main/resources/hollow.cols, one "x z lo hi" a line, which AetherionItems' HollowPlace reads.

    python3 hollow_cols.py <out dir> [<target file>]
"""
import collections
import math
import json
import os
import sys

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
TARGET = os.path.normpath(os.path.join(HERE, "..", "..", "..", "AetherionItems", "src", "main", "resources",
                                       "hollow.cols"))
OPEN = ("air", "cave_air", "light", "short_grass", "fern", "tall_grass", "vine", "glow_lichen", "torch", "wall_torch",
        "lantern", "chain", "cobweb", "rail", "snow")
OPEN_PARTS = ("_carpet", "pressure_plate", "button", "sign", "slab", "stairs", "trapdoor", "door")


def passable(name):
    return name in OPEN or any(p in name for p in OPEN_PARTS)


def walk(out):
    with open(os.path.join(out, "dump", "meta.json"), encoding="utf-8") as fh:
        m = json.load(fh)
    x0, y0, z0, sx, sy, sz = (m[k] for k in ("x0", "y0", "z0", "sx", "sy", "sz"))
    blocks = np.memmap(os.path.join(out, "dump", "blocks.u16"), dtype=np.uint16, mode="r", shape=(sy, sz, sx))
    ok = np.array([passable(p.replace("minecraft:", "").split("[")[0]) for p in m["palette"]])
    with open(os.path.join(out, "isle.json"), encoding="utf-8") as fh:
        secret = json.load(fh)["marks"]["secret"]
    bx = secret["box"]                                                   # x1, y1, z1, x2, y2, z2
    cols = np.array(blocks[:, bx[2] - z0:bx[5] - z0 + 1, bx[0] - x0:bx[3] - x0 + 1])
    open_ = ok[cols]
    sky = np.zeros_like(open_)
    sky[-1] = open_[-1]
    for iy in range(sy - 2, -1, -1):
        sky[iy] = sky[iy + 1] & open_[iy]
    lo, hi = bx[1] - y0, bx[4] - y0 + 1
    walkable = open_[lo:hi] & ~sky[lo:hi]
    room = secret["room"]
    start = (int(room[1]) - bx[1], int(room[2] // 1) - bx[2], int(room[0] // 1) - bx[0])
    if not walkable[start]:
        raise SystemExit("the room's door cell is not open: %s" % (room,))
    seen = np.zeros_like(walkable)
    seen[start] = True
    todo = collections.deque([start])
    while todo:
        y, z, x = todo.popleft()
        for dy, dz, dx in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
            c = (y + dy, z + dz, x + dx)
            if all(0 <= c[i] < walkable.shape[i] for i in range(3)) and walkable[c] and not seen[c]:
                seen[c] = True
                todo.append(c)
    levels = {}
    for i, p in enumerate(m["palette"]):
        base = p.replace("minecraft:", "")
        if base.startswith("light["):
            levels[i] = int(base.split("level=")[1].split(",")[0].rstrip("]"))
    lights = []
    ids = cols[lo:hi]
    for y, z, x in zip(*np.nonzero(seen)):
        pid = int(ids[y, z, x])
        if pid in levels and int(x) + bx[0] > secret["room"][0] + 2:      # the tunnel's lights: east of the white room
            lights.append((int(x) + bx[0], int(y) + bx[1], int(z) + bx[2], levels[pid]))
    walk.lights, walk.marks = sorted(lights), secret
    out_cols = {}
    for y, z, x in zip(*np.nonzero(seen)):
        key = (int(x) + bx[0], int(z) + bx[2])
        wy = int(y) + bx[1]
        a, b = out_cols.get(key, (wy, wy))
        out_cols[key] = (min(a, wy), max(b, wy))
    return out_cols, int(seen.sum())


def main():
    out = sys.argv[1]
    target = sys.argv[2] if len(sys.argv) > 2 else TARGET
    cols, cells = walk(out)
    with open(target, "w", encoding="utf-8", newline="\n") as fh:
        fh.write("# the Hollow's cells per column: x z lowest highest (AetherionHub/tools/mainisle/hollow_cols.py)\n")
        for (x, z), (a, b) in sorted(cols.items()):
            fh.write("%d %d %d %d\n" % (x, z, a, b))
    print("the Hollow: %d cells in %d columns -> %s" % (cells, len(cols), target))
    marks = os.path.join(os.path.dirname(target), "hollow.marks")
    sec = walk.marks
    with open(marks, "w", encoding="utf-8", newline="\n") as fh:
        fh.write("# the Hollow's marks (hollow_cols.py): terminal x y z, core x y z, mouth x y z yaw, flicker x y z level\n")
        fh.write("terminal %d %d %d\n" % tuple(int(v) for v in sec["terminal"]))
        fh.write("core %.2f %.2f %.2f\n" % tuple(sec["core"]))
        # /scifi (Items ScifiCommand): the rim by the hole, looking at it
        mx, my, mz = sec["mouth"]
        hx, hz = (sec["gully"][0] + sec["gully"][2]) / 2.0, (sec["gully"][1] + sec["gully"][3]) / 2.0
        fh.write("mouth %.1f %.1f %.1f %.0f\n" % (mx, my, mz, math.degrees(math.atan2(-(hx - mx), hz - mz))))
        for (x, y, z, lv) in walk.lights:
            fh.write("flicker %d %d %d %d\n" % (x, y, z, lv))
    print("the Hollow: %d flickering lights -> %s" % (len(walk.lights), marks))


if __name__ == "__main__":
    main()
