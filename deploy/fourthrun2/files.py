#!/usr/bin/env python3
"""The one file patch of the fourth run's round 2 (2026-12-06): it edits a live file in place while its server is
down, changes nothing else in it, and says what it did. Standard library only.

  python3 files.py map <world/decor.json> [--check]   the wall map moves to Vince's 7 x 7 lantern wall

Robb 2026-12-06: the map is not where he meant ("die freie Fläche bei Vincent, neben dem Casino"). The free place is
a wall of 49 sea lanterns at x 5..11, y 58..64, z 77, facing the plaza (north). The map's one entry in decor.json
(cmd 8463, round fourthrun put it at 5 62 81.9) gets the new place and size: the model is a square board now.

Last line of the output: "map TODO ..." (with --check), "map DONE ...", "map ALREADY ..." or "map SKIP ..." (the
file is not as surveyed: nothing written). Exit code 0 except for SKIP (1).
"""
import json
import os
import sys

OLD = {"x": 5.0, "y": 62, "z": 81.9}
NEW = {"item": "minecraft:turtle_scute", "cmd": 8463, "x": 8.5, "y": 58, "z": 76.8, "yaw": 180.0, "scale": 3.5,
       "lift": 3.5, "view": 2.5}


def write(path, text):
    tmp = path + ".fourthrun2-tmp"
    with open(tmp, "w", encoding="utf-8", newline="\n") as fh:
        fh.write(text)
    st = os.stat(path)
    try:
        os.chown(tmp, st.st_uid, st.st_gid)
    except OSError:
        pass
    os.chmod(tmp, st.st_mode & 0o7777)
    os.replace(tmp, path)


def near(p, q, tol=0.3):
    return all(abs(float(p.get(k, 999)) - float(q[k])) < tol for k in ("x", "y", "z"))


def wall_map(path, check):
    doc = json.load(open(path, encoding="utf-8"))
    props = doc.setdefault("props", [])
    there = [p for p in props if p.get("cmd") == NEW["cmd"]]
    if any(near(p, NEW) and abs(float(p.get("scale", 0)) - NEW["scale"]) < 0.01 for p in there):
        if len(there) == 1:
            return "ALREADY at %s %s %s" % (NEW["x"], NEW["y"], NEW["z"]), 0
    if len(there) > 1:
        return "SKIP %d wall maps in the file" % len(there), 1
    if len(there) == 1 and not near(there[0], OLD):
        return "SKIP the map is at %s %s %s, not where round fourthrun put it" % (
            there[0].get("x"), there[0].get("y"), there[0].get("z")), 1
    if check:
        return "TODO %s map -> %s %s %s scale %s (%d props)" % (
            "move the" if there else "add the", NEW["x"], NEW["y"], NEW["z"], NEW["scale"], len(props)), 0
    if there:
        i = props.index(there[0])
        props[i] = dict(NEW)
    else:
        props.append(dict(NEW))
    write(path, json.dumps(doc, indent=1) + "\n")
    return "DONE map at %s %s %s scale %s (%d props)" % (NEW["x"], NEW["y"], NEW["z"], NEW["scale"], len(props)), 0


def main():
    args = [a for a in sys.argv[1:] if a != "--check"]
    check = "--check" in sys.argv
    if len(args) != 2 or args[0] != "map":
        print(__doc__)
        return 2
    try:
        msg, code = wall_map(args[1], check)
    except (OSError, ValueError) as ex:
        msg, code = "SKIP %s" % ex, 1
    print("map " + msg)
    return code


if __name__ == "__main__":
    sys.exit(main())
