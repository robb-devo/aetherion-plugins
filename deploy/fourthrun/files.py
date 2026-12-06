#!/usr/bin/env python3
"""The small file patches of the fourth-run round (2026-12-06). Each one edits a live file in place while its
server is down, changes nothing else in it, and says what it did. Standard library only.

  python3 files.py rope <morningbell/decor.json> [--check]     the ferry's first mooring line reaches the hull
  python3 files.py map  <world/decor.json> [--check]           the wall map on the casino's front wall
  python3 files.py npc  <AetherionQuests/npcs.yml> [--check]   the gear trader stands on the ground, at his stall
  python3 files.py lift <AetherionMining/config.yml> [--check] the cage's rope hangs from the wheel's axle
  python3 files.py skin <AetherionTutorial/skins-signed.yml> <dobb.skin> [--check]    Dobb's signed skin

Last line of the output: "<what> TODO ..." (with --check), "<what> DONE ...", "<what> ALREADY ..." or
"<what> SKIP ..." (the file is not as surveyed: nothing written). Exit code 0 except for SKIP (1).
"""
import json
import os
import re
import sys

ROPE_FROM = (27.688, 65.35, 90.5)
ROPE_TO = [32.0, 65.9, 90.5]
MAP = {"item": "minecraft:turtle_scute", "cmd": 8463, "x": 5.0, "y": 62, "z": 81.9, "yaw": 180.0, "scale": 1.84,
       "lift": 2.55, "view": 2.0}
TRADER = "gear_trader"
TRADER_OLD = (-16.5, 9.5)
TRADER_NEW = {"x": "-21.5", "y": "58.0", "z": "10.5", "yaw": "-90.0"}
ROPE_TOP = "116.5"
DOBB_PNG = "588b546d"          # Skins' own hash of skins/dobb.png (Arrays.hashCode of its bytes, hex)


def write(path, text):
    tmp = path + ".fourthrun-tmp"
    with open(tmp, "w", encoding="utf-8", newline="\n") as fh:
        fh.write(text)
    st = os.stat(path)
    try:
        os.chown(tmp, st.st_uid, st.st_gid)
    except OSError:
        pass
    os.chmod(tmp, st.st_mode & 0o7777)
    os.replace(tmp, path)


def write_json(path, doc):
    write(path, json.dumps(doc, indent=1) + "\n")


def rope(path, check):
    doc = json.load(open(path, encoding="utf-8"))
    ropes = doc.get("ropes", [])
    mine = [r for r in ropes if all(abs(a - b) < 0.06 for a, b in zip(r.get("from", (0, 0, 0)), ROPE_FROM))]
    if len(mine) != 1:
        return "SKIP %d ropes start at the first bollard (%d ropes in all)" % (len(mine), len(ropes)), 1
    r = mine[0]
    if r["to"][0] >= ROPE_TO[0] - 0.05:
        return "ALREADY ends at %s" % r["to"], 0
    if not 29.0 <= r["to"][0] <= 31.6:
        return "SKIP its end %s is not the surveyed one" % r["to"], 1
    was = list(r["to"])
    if check:
        return "TODO end %s -> %s" % (was, ROPE_TO), 0
    r["to"] = list(ROPE_TO)
    write_json(path, doc)
    return "DONE end %s -> %s (%d props, %d ropes in the file)" % (was, ROPE_TO, len(doc.get("props", [])), len(ropes)), 0


def wall_map(path, check):
    doc = json.load(open(path, encoding="utf-8"))
    props = doc.setdefault("props", [])
    there = [p for p in props if p.get("cmd") == MAP["cmd"]]
    if there:
        return "ALREADY at %s %s %s" % (there[0].get("x"), there[0].get("y"), there[0].get("z")), 0
    near = [p for p in props if abs(p.get("x", 999) - MAP["x"]) < 2.5 and abs(p.get("z", 999) - MAP["z"]) < 1.0
            and 61 <= p.get("y", 0) <= 67]
    if near:
        return "SKIP %d props hang at that wall already (cmd %s)" % (len(near), near[0].get("cmd")), 1
    if check:
        return "TODO one prop to add to %d" % len(props), 0
    props.append(dict(MAP))
    write_json(path, doc)
    return "DONE %d props now" % len(props), 0


def block_of(lines, head_re, indent):
    """(start, end) of the lines under the first line that matches head_re, as long as they are indented deeper."""
    for i, line in enumerate(lines):
        if re.match(head_re, line):
            j = i + 1
            while j < len(lines) and (not lines[j].strip() or len(lines[j]) - len(lines[j].lstrip(" ")) > indent):
                j += 1
            return i, j
    return None


def npc(path, check):
    lines = open(path, encoding="utf-8").read().split("\n")
    top = block_of(lines, r"^npcs:\s*$", 0)
    if not top:
        return "SKIP no npcs: section", 1
    found = None
    for i in range(top[0] + 1, top[1]):
        if re.match(r"^  %s:\s*$" % re.escape(TRADER), lines[i]):
            j = i + 1
            while j < top[1] and (not lines[j].strip() or len(lines[j]) - len(lines[j].lstrip(" ")) > 2):
                j += 1
            found = (i, j)
            break
    if not found:
        return "SKIP no %s in the file" % TRADER, 1
    at = {}
    for i in range(found[0] + 1, found[1]):
        m = re.match(r"^    (x|y|z|yaw|world):\s*(\S+)\s*$", lines[i])
        if m:
            at[m.group(1)] = (i, m.group(2).strip("'\""))
    if not all(k in at for k in ("x", "y", "z", "yaw")):
        return "SKIP %s has no x, y, z and yaw lines" % TRADER, 1
    x, z = float(at["x"][1]), float(at["z"][1])
    was = "%s %s %s yaw %s" % tuple(at[k][1] for k in ("x", "y", "z", "yaw"))
    if abs(x - float(TRADER_NEW["x"])) < 0.01 and abs(z - float(TRADER_NEW["z"])) < 0.01:
        return "ALREADY at %s" % was, 0
    if abs(x - TRADER_OLD[0]) > 0.6 or abs(z - TRADER_OLD[1]) > 0.6:
        return "SKIP he stands at %s, not where he was surveyed" % was, 1
    now = "%s %s %s yaw %s" % tuple(TRADER_NEW[k] for k in ("x", "y", "z", "yaw"))
    if check:
        return "TODO %s -> %s" % (was, now), 0
    for k, v in TRADER_NEW.items():
        lines[at[k][0]] = "    %s: %s" % (k, v)
    write(path, "\n".join(lines))
    return "DONE %s -> %s" % (was, now), 0


def lift(path, check):
    lines = open(path, encoding="utf-8").read().split("\n")
    blk = block_of(lines, r"^mine-lift:\s*$", 0)
    if not blk:
        return "SKIP no mine-lift section", 1
    body = lines[blk[0] + 1:blk[1]]
    if not any(re.match(r"^  enabled:\s*true\s*$", b) for b in body):
        return "SKIP the lift is not switched on here (not the isle's host)", 1
    for b in body:
        m = re.match(r"^  rope-top:\s*(\S+)", b)
        if m:
            return "ALREADY rope-top %s" % m.group(1), 0
    zs = [i for i in range(blk[0] + 1, blk[1]) if re.match(r"^  z:\s*540\.5\s*$", lines[i])]
    if len(zs) != 1:
        return "SKIP the lift's line is not at z 540.5", 1
    if check:
        return "TODO rope-top %s to add" % ROPE_TOP, 0
    lines[zs[0] + 1:zs[0] + 1] = ["  # the height the cage's rope hangs from: the axle of the Headframe's wheel",
                                  "  rope-top: %s" % ROPE_TOP]
    write(path, "\n".join(lines))
    return "DONE rope-top %s" % ROPE_TOP, 0


def skin(path, given, check):
    rows = [l.strip() for l in open(given, encoding="utf-8").read().split("\n") if l.strip()]
    if len(rows) != 2 or not all(re.match(r"^[A-Za-z0-9+/=]{80,}$", r) for r in rows):
        return "SKIP dobb.skin does not hold a value line and a signature line", 1
    value, signature = rows
    lines = open(path, encoding="utf-8").read().split("\n")
    top = block_of(lines, r"^skins:\s*$", 0)
    if not top:
        return "SKIP no skins: section", 1
    old = None
    for i in range(top[0] + 1, top[1]):
        if re.match(r"^  dobb:\s*$", lines[i]):
            j = i + 1
            while j < top[1] and (not lines[j].strip() or len(lines[j]) - len(lines[j].lstrip(" ")) > 2):
                j += 1
            old = (i, j)
            break
    if old and any(re.match(r"^    value:\s*\S", l) for l in lines[old[0]:old[1]]) \
            and any(re.match(r"^    signature:\s*\S", l) for l in lines[old[0]:old[1]]):
        return "ALREADY signed", 0
    if check:
        return "TODO Dobb's entry to write (%s)" % ("his line without a texture is replaced" if old else "new"), 0
    if old:
        del lines[old[0]:old[1]]
    lines[top[0] + 1:top[0] + 1] = ["  dobb:", "    png: %s" % DOBB_PNG, "    value: %s" % value,
                                    "    signature: %s" % signature]
    write(path, "\n".join(lines))
    return "DONE Dobb's entry written", 0


def main(argv):
    check = "--check" in argv
    args = [a for a in argv if a != "--check"]
    if len(args) < 2:
        raise SystemExit(__doc__)
    what, path = args[0], args[1]
    try:
        if what == "rope":
            out, code = rope(path, check)
        elif what == "map":
            out, code = wall_map(path, check)
        elif what == "npc":
            out, code = npc(path, check)
        elif what == "lift":
            out, code = lift(path, check)
        elif what == "skin" and len(args) == 3:
            out, code = skin(path, args[2], check)
        else:
            raise SystemExit(__doc__)
    except (OSError, ValueError, KeyError, TypeError) as e:
        out, code = "SKIP the file could not be read: %s" % str(e)[:120], 1
    print("%s %s" % (what, out))
    return code


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
