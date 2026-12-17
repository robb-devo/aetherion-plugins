"""Writes a floor's pool into the plugin: templates, prop lists and pool.yml (version 3).

  python export.py floor1            checks every room first; a room with errors stops the export

Target: AetherionDungeons/src/main/resources/structures/floor<N>/ (emptied first: the pool is the generator's).
The format is written down in docs/dungeons/CONTRACTS.md.
"""
import importlib
import json
import os
import sys

import check
import core
import run

OUT = os.path.join(core.REPO, "AetherionDungeons", "src", "main", "resources", "structures")


def q(s):
    return '"%s"' % str(s).replace('"', '\\"')


def flow(v):
    return json.dumps(v, separators=(", ", ": "))


def export(modname):
    mod = importlib.import_module(modname)
    rooms = {rid: fn() for rid, fn in sorted(mod.ROOMS.items())}
    floor = next(iter(rooms.values())).floor
    bad = 0
    for rid, r in rooms.items():
        err, _ = check.check(r)
        for e in err:
            print("%s: %s" % (rid, e))
        bad += bool(err)
    if bad:
        raise SystemExit("%d rooms fail their checks: nothing written" % bad)
    thin = getattr(mod, "THIN", None)
    if thin:
        gone = sum(r.thin(thin) for r in rooms.values())
        print("floor %d: %d repeated props thinned out" % (floor, gone))
    cfg = run.FLOORS[floor]
    meta = core.props_meta()
    folder = os.path.join(OUT, "floor%d" % floor)
    os.makedirs(folder, exist_ok=True)
    for old in os.listdir(folder):
        os.remove(os.path.join(folder, old))
    lines = ["# The pool of Floor %d. Written by AetherionDungeons/tools/dungeon/export.py: do not edit by hand." % floor,
             "version: 3", "floor: %d" % floor, "name: %s" % q(mod.NAME), "gap: %d" % cfg["gap"],
             "seal: minecraft:%s" % cfg["seal"]]
    for key in ("door", "gate"):
        m = meta[cfg[key]]
        scale = 5.0 / 3.0
        extra = ", rise: 3.7, ticks: 24" if key == "gate" else ""
        lines.append("%s: {cmd: %d, scale: %.3f, lift: %.3f%s}" % (key, m["cmd"], scale,
                                                                 (8.0 - m["foot"]) / 16.0 * scale, extra))
    lines.append("par-seconds: %d" % mod.PAR_SECONDS)
    lines.append("spine: %s" % flow([list(c) for c in cfg["spine"]]))
    lines.append("branches: %d" % cfg["branches"])
    lines.append("branch: %s" % flow(list(cfg["branch"])))
    lines.append("rooms:")
    props_total = 0
    for rid, r in rooms.items():
        with open(os.path.join(folder, rid + ".nbt"), "wb") as f:
            f.write(r.structure())
        e = r.entry()
        if r.props:
            with open(os.path.join(folder, rid + ".props.json"), "w", encoding="utf-8", newline="\n") as f:
                json.dump({"props": r.prop_list()}, f, separators=(",", ":"))
                f.write("\n")
            props_total += len(r.props)
        lines.append("  %s:" % rid)
        for key in ("file", "title", "class", "size", "height", "base", "weight", "doors", "enter", "loot", "pads", "props",
                    "marks"):
            if key in e:
                v = e[key]
                lines.append("    %s: %s" % (key, q(v) if isinstance(v, str) and key in ("title", "enter") else
                                             (flow(v) if isinstance(v, (list, dict)) else v)))
    with open(os.path.join(folder, "pool.yml"), "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(lines) + "\n")
    print("floor %d: %d rooms, %d props -> %s" % (floor, len(rooms), props_total, folder))


def export_hub(modname="hub"):
    """The hub is one room of class HUB with its marks: the same files, a pool of one."""
    mod = importlib.import_module(modname)
    rooms = {rid: fn() for rid, fn in sorted(mod.ROOMS.items())}
    for rid, r in rooms.items():
        err, _ = check.check(r)
        if err:
            raise SystemExit("%s: %s" % (rid, "; ".join(err)))
    folder = os.path.join(OUT, "hub")
    os.makedirs(folder, exist_ok=True)
    for old in os.listdir(folder):
        os.remove(os.path.join(folder, old))
    lines = ["# The hub. Written by AetherionDungeons/tools/dungeon/export.py: do not edit by hand.",
             "version: 3", "floor: 0", "name: %s" % q(mod.NAME)]
    gates = getattr(mod, "GATES", None)
    if gates:
        meta = core.props_meta()
        lines.append("gates:")
        for floor, name in sorted(gates.items()):
            m = meta[name]
            scale = 5.0 / 3.0
            lines.append("  %s: {cmd: %d, scale: %.3f, lift: %.3f, rise: 3.7, ticks: 24}"
                         % (floor, m["cmd"], scale, (8.0 - m["foot"]) / 16.0 * scale))
    lines.append("rooms:")
    for rid, r in rooms.items():
        with open(os.path.join(folder, rid + ".nbt"), "wb") as f:
            f.write(r.structure())
        with open(os.path.join(folder, rid + ".props.json"), "w", encoding="utf-8", newline="\n") as f:
            json.dump({"props": r.prop_list()}, f, separators=(",", ":"))
            f.write("\n")
        e = r.entry()
        lines.append("  %s:" % rid)
        for key in ("file", "title", "class", "size", "height", "base", "props", "marks"):
            if key in e:
                v = e[key]
                lines.append("    %s: %s" % (key, q(v) if key == "title" else (flow(v) if isinstance(v, (list, dict)) else v)))
    with open(os.path.join(folder, "pool.yml"), "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(lines) + "\n")
    print("hub: %d props -> %s" % (sum(len(r.props) for r in rooms.values()), folder))


if __name__ == "__main__":
    if sys.argv[1] == "hub":
        export_hub()
    else:
        export(sys.argv[1])
