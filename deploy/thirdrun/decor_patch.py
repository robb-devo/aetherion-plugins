#!/usr/bin/env python3
"""Morningbell's ferry gets its mooring lines as props (third-run round, 2026-12-05).

  python3 decor_patch.py <world folder> <moorings.txt> [--check]

moorings.txt has one line "z x_hull" per mooring line (written by lib.sh's moor_probe from the live blocks). For
each, decor.json of the world gets a bollard on the pier's edge (cell 27 65 z, facing the water) and a rope from
the bollard to the ship's side at x_hull, unless it is there already. With --check nothing is written.
The same numbers as AetherionTutorial/tools/isle/decor.py (mooring) and AetherionItems/tools/world_props.json.
"""
import json
import os
import sys

ITEM = "minecraft:turtle_scute"
BOLLARD, ROPE = 8460, 8461
PIER_X, Y = 27, 65
EYE = (8.0, 5.6, 11.0)      # where the line leaves the bollard (px of its model: right, up, front)


def main(world, moorings, check):
    path = os.path.join(world, "decor.json")
    with open(path, encoding="utf-8") as f:
        doc = json.load(f)
    props = doc.setdefault("props", [])
    ropes = doc.setdefault("ropes", [])
    added = 0
    with open(moorings, encoding="utf-8") as f:
        rows = [l.split() for l in f if l.strip()]
    for z, xh in rows:
        z, xh = int(z), int(xh)
        bx, bz = PIER_X + 0.5, z + 0.5
        if not any(p.get("cmd") == BOLLARD and abs(p.get("x", 0) - bx) < 0.01 and abs(p.get("z", 0) - bz) < 0.01
                   for p in props):
            props.append({"item": ITEM, "cmd": BOLLARD, "x": bx, "y": Y, "z": bz, "yaw": -90.0, "scale": 1.0,
                          "lift": 0.5})
            added += 1
        start = [round(bx + (EYE[2] - 8.0) / 16.0, 3), round(Y + EYE[1] / 16.0, 3), bz]
        end = [float(xh), Y + 0.55, bz]
        if not any(r.get("from") == start for r in ropes):
            ropes.append({"item": ITEM, "cmd": ROPE, "from": start, "to": end, "sag": 0.22, "thick": 1.0})
            added += 1
    print("decor.json: %d props, %d ropes, %d entries %s" % (len(props), len(ropes), added,
                                                             "would be added" if check else "added"))
    if check or not added:
        return 0
    tmp = path + ".thirdrun-tmp"
    with open(tmp, "w", encoding="utf-8", newline="\n") as f:
        json.dump(doc, f, indent=1)
        f.write("\n")
    os.replace(tmp, path)
    return 0


if __name__ == "__main__":
    if len(sys.argv) < 3:
        raise SystemExit(__doc__)
    sys.exit(main(sys.argv[1], sys.argv[2], "--check" in sys.argv[3:]))
