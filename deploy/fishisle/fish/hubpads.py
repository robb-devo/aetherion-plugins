#!/usr/bin/env python3
"""Round fishisle: the Hub's pads and teleport for the new Fishing Isle, patched into mmo-r's live Hub config.

  python3 hubpads.py <plugins/AetherionHub/config.yml> [--dry]

The pads are live config only (never in the repo). This edits the file as text, only these entries, and leaves every
other line as it is ("never overwrite live plugin YAMLs, patch them"):

  island-pads.pads.fishing_to_origin   its box becomes the slime pad the isle has baked in (RETURN_PAD below, on the
                                       grass south of the landing); its target stays where it is when it lies within
                                       6 blocks of the Origin pad's middle, else it becomes that middle (2 over the
                                       pad, as every pad pair in the repo's defaults). Missing: written new, with the
                                       Origin pad's arc numbers.
  island-pads.pads.origin_to_fishing   only its target, and only when it is off the landing (more than 3 blocks
                                       aside, or not 0..3 over the landing's ground): then the landing, 2 over ground.
  spawns.fishing_eldervale             the Teleports entry: the landing (yaw 180, looking north over the lake), the
                                       name "Fishing Isle" and a line on Skywater.

It prints what it found and what it changed, and two lines for go.sh:
  FISHPAD x1 y1 z1 x2 y2 z2     the isle's return pad (slime, from the stage)
  FARMPAD x1 y1 z1 x2 y2 z2     the box of farming_to_origin as the live config has it (or "FARMPAD none")
Exit 1 (nothing written) when the file has no island-pads.pads.origin_to_fishing or does not read. Standard library.
"""
import re
import sys

LANDING = (-380.0, 89, -815.5)            # x, the landing's ground block y, z (isle.py LANDING; stand on y 90)
RETURN_PAD = (-381, 89, -805, -379, 89, -803)   # isle.py RETURN_PAD at the isle's ground y 89 (export manifest)
SPAWN = {"world": "world", "x": -380.0, "y": 90.0, "z": -815.5, "yaw": 180.0, "pitch": 0.0}
SPAWN_NAME = "Fishing Isle"
SPAWN_TEXT = "Skywater: the crater lake ring by ring, its gates and the Angler's Log. Unlocks with the pad / stamp."
KEYLINE = re.compile(r"^( *)(['\"]?)([^'\"#:\s][^'\":#]*?)\2:(?:\s+(.*?))?\s*$")


def indent_of(line):
    return len(line) - len(line.lstrip(" "))


def meaningful(line):
    s = line.strip()
    return bool(s) and not s.startswith("#")


def find(lines, path, start=0, end=None, want=0):
    """(key line, block end, child indent) of the nested key path, or None."""
    end = len(lines) if end is None else end
    i = start
    while i < end:
        m = KEYLINE.match(lines[i])
        if m and len(m.group(1)) == want and m.group(3).strip() == path[0]:
            j = i + 1
            while j < end and (not meaningful(lines[j]) or indent_of(lines[j]) > want):
                j += 1
            while j > i + 1 and not meaningful(lines[j - 1]):
                j -= 1
            child = next((indent_of(lines[k]) for k in range(i + 1, j) if meaningful(lines[k])), want + 2)
            if len(path) == 1:
                return i, j, child
            return find(lines, path[1:], i + 1, j, child)
        i += 1
    return None


def scalar(text):
    t = (text or "").strip()
    if len(t) >= 2 and t[0] == t[-1] and t[0] in "'\"":
        return t[1:-1]
    return t


def flow(text):
    """{a: 1, b: 2} -> dict (flat flow mappings only)."""
    t = text.strip()[1:-1]
    out = {}
    for part in t.split(","):
        if ":" in part:
            k, v = part.split(":", 1)
            out[k.strip()] = scalar(v)
    return out


def read_map(lines, i, j, child):
    """A block's mapping: scalars as strings, nested blocks as dicts, flow mappings as dicts."""
    out = {}
    k = i + 1
    while k < j:
        m = KEYLINE.match(lines[k])
        if not m or len(m.group(1)) != child:
            k += 1
            continue
        key, val = m.group(3).strip(), m.group(4)
        e = k + 1
        while e < j and (not meaningful(lines[e]) or indent_of(lines[e]) > child):
            e += 1
        if val and val.startswith("{") and val.endswith("}"):
            out[key] = flow(val)
        elif val:
            out[key] = scalar(val)
        else:
            sub = next((indent_of(lines[q]) for q in range(k + 1, e) if meaningful(lines[q])), child + 2)
            out[key] = read_map(lines, k, e, sub)
        k = e
    return out


def num(d, *keys):
    for key in keys:
        if not isinstance(d, dict) or key not in d:
            return None
        d = d[key]
    try:
        return float(d)
    except (TypeError, ValueError):
        return None


def fmt(v):
    if isinstance(v, float):
        return ("%.1f" % v) if abs(v - round(v, 1)) < 1e-9 else repr(v)
    return str(v)


def block(pad, ind):
    """YAML lines of a mapping at indent ind (nested dicts as blocks)."""
    out = []
    for k, v in pad.items():
        if isinstance(v, dict):
            out.append(" " * ind + "%s:" % k)
            out += block(v, ind + 2)
        else:
            out.append(" " * ind + "%s: %s" % (k, fmt(v)))
    return out


def box_of(pad):
    vals = [num(pad, "min", "x"), num(pad, "min", "y"), num(pad, "min", "z"),
            num(pad, "max", "x"), num(pad, "max", "y"), num(pad, "max", "z")]
    if any(v is None for v in vals):
        return None
    x1, y1, z1, x2, y2, z2 = (int(v) for v in vals)
    return min(x1, x2), min(y1, y2), min(z1, z2), max(x1, x2), max(y1, y2), max(z1, z2)


def replace(lines, at, new):
    i, j = at
    lines[i:j] = new


def main(path, dry):
    text = open(path, encoding="utf-8-sig").read()
    lines = text.splitlines()
    changes = []
    pads = find(lines, ["island-pads", "pads"])
    origin = find(lines, ["island-pads", "pads", "origin_to_fishing"])
    if not pads or not origin:
        print("!! hubpads: no island-pads.pads.origin_to_fishing in the Hub config - nothing written")
        return 1
    o = read_map(lines, *origin)
    obox = box_of(o)
    if obox is None:
        print("!! hubpads: origin_to_fishing has no full min/max box - nothing written")
        return 1
    print("hubpads: origin_to_fishing box %s..%s, target %s" % (obox[:3], obox[3:], o.get("target")))

    # 1. origin_to_fishing: its target onto the landing, only when it is off
    tx, ty, tz = num(o, "target", "x"), num(o, "target", "y"), num(o, "target", "z")
    ok = None not in (tx, ty, tz) and abs(tx - LANDING[0]) <= 3 and abs(tz - LANDING[2]) <= 3 \
        and LANDING[1] <= ty <= LANDING[1] + 3
    if ok:
        print("hubpads: origin_to_fishing lands on the landing already (%.1f %.1f %.1f) - kept" % (tx, ty, tz))
    else:
        want = {"x": LANDING[0], "y": float(LANDING[1] + 2), "z": LANDING[2]}
        t = find(lines, ["target"], origin[0] + 1, origin[1], origin[2])
        new = [" " * origin[2] + "target:"] + block(want, origin[2] + 2)
        if t:
            replace(lines, (t[0], t[1]), new)
        else:
            lines[origin[0] + 1:origin[0] + 1] = new
        changes.append("origin_to_fishing target %s -> %s" % ((tx, ty, tz), tuple(want.values())))

    # 2. fishing_to_origin: the isle's baked slime pad, home to the Origin pad
    home = {"x": (obox[0] + obox[3] + 1) / 2.0, "y": float(obox[4] + 2), "z": (obox[2] + obox[5] + 1) / 2.0}
    pads = find(lines, ["island-pads", "pads"])
    back = find(lines, ["island-pads", "pads", "fishing_to_origin"])
    x1, y1, z1, x2, y2, z2 = RETURN_PAD
    if back:
        b = read_map(lines, *back)
        bbox = box_of(b)
        print("hubpads: fishing_to_origin box %s, target %s" % (bbox, b.get("target")))
        hx, hy, hz = num(b, "target", "x"), num(b, "target", "y"), num(b, "target", "z")
        keep = None not in (hx, hy, hz) and abs(hx - home["x"]) <= 6 and abs(hz - home["z"]) <= 6 \
            and abs(hy - home["y"]) <= 6
        bi, bj, bc = back
        m_at = find(lines, ["min"], bi + 1, bj, bc)
        new_min = [" " * bc + "min:"] + block({"x": x1, "y": y1, "z": z1}, bc + 2)
        if m_at:
            replace(lines, (m_at[0], m_at[1]), new_min)
        else:
            lines[bi + 1:bi + 1] = new_min
        back = find(lines, ["island-pads", "pads", "fishing_to_origin"])
        bi, bj, bc = back
        x_at = find(lines, ["max"], bi + 1, bj, bc)
        new_max = [" " * bc + "max:"] + block({"x": x2, "y": y2, "z": z2}, bc + 2)
        if x_at:
            replace(lines, (x_at[0], x_at[1]), new_max)
        else:
            lines[bi + 1:bi + 1] = new_max
        if bbox != (x1, y1, z1, x2, y2, z2):
            changes.append("fishing_to_origin box %s -> %s" % (bbox, RETURN_PAD))
        if not keep:
            back = find(lines, ["island-pads", "pads", "fishing_to_origin"])
            bi, bj, bc = back
            t = find(lines, ["target"], bi + 1, bj, bc)
            new = [" " * bc + "target:"] + block(home, bc + 2)
            if t:
                replace(lines, (t[0], t[1]), new)
            else:
                lines[bi + 1:bi + 1] = new
            changes.append("fishing_to_origin target %s -> %s" % ((hx, hy, hz), tuple(home.values())))
        else:
            print("hubpads: fishing_to_origin flies home to the Origin pad already - target kept")
    else:
        pad = {"world": o.get("world", "world") if isinstance(o.get("world"), str) else "world",
               "min": {"x": x1, "y": y1, "z": z1}, "max": {"x": x2, "y": y2, "z": z2}, "target": home}
        for key in ("arc-height", "horiz-speed", "boost-ticks", "cooldown-ms"):
            if isinstance(o.get(key), str) and o.get(key):
                pad[key] = o[key]
        pad["require-stamped-blueprint"] = "false"
        pi, pj, pc = pads
        lines[pj:pj] = [" " * pc + "fishing_to_origin:"] + block(pad, pc + 2)
        changes.append("fishing_to_origin written new: box %s, target %s" % (RETURN_PAD, tuple(home.values())))

    # 3. the Teleports entry
    spawn = find(lines, ["spawns", "fishing_eldervale"])
    if spawn:
        s = read_map(lines, *spawn)
        si, sj, sc = spawn
        loc = find(lines, ["location"], si + 1, sj, sc)
        new = [" " * sc + "location:"] + block(SPAWN, sc + 2)
        before = s.get("location")
        if loc:
            replace(lines, (loc[0], loc[1]), new)
        else:
            lines[sj:sj] = new
        if before != {k: fmt(v) for k, v in SPAWN.items()}:
            changes.append("spawns.fishing_eldervale location %s -> the landing, yaw 180" % (before,))
        for key, value in (("display-name", SPAWN_NAME), ("description", SPAWN_TEXT)):
            spawn = find(lines, ["spawns", "fishing_eldervale"])
            si, sj, sc = spawn
            at = find(lines, [key], si + 1, sj, sc)
            line = " " * sc + '%s: "%s"' % (key, value)
            if at:
                if scalar(KEYLINE.match(lines[at[0]]).group(4)) != value:
                    replace(lines, (at[0], at[1]), [line])
                    changes.append("spawns.fishing_eldervale %s -> %s" % (key, value))
            else:
                lines[si + 1:si + 1] = [line]
                changes.append("spawns.fishing_eldervale %s -> %s" % (key, value))
    else:
        print("note hubpads: no spawns.fishing_eldervale in this Hub config - the Teleports entry left alone")

    # read back what was meant
    o2 = read_map(lines, *find(lines, ["island-pads", "pads", "origin_to_fishing"]))
    b2 = read_map(lines, *find(lines, ["island-pads", "pads", "fishing_to_origin"]))
    if box_of(b2) != RETURN_PAD or box_of(o2) != obox or None in (num(b2, "target", "x"), num(o2, "target", "x")):
        print("!! hubpads: the patched text does not read back as meant - nothing written")
        return 1
    try:
        import yaml  # optional: a full parse when the host has PyYAML
        yaml.safe_load("\n".join(lines))
        print("hubpads: the whole file parses (PyYAML)")
    except ImportError:
        pass
    except Exception as e:  # noqa: BLE001
        print("!! hubpads: the patched file does not parse: %s - nothing written" % e)
        return 1
    farm = find(lines, ["island-pads", "pads", "farming_to_origin"])
    fbox = box_of(read_map(lines, *farm)) if farm else None
    print("FISHPAD %d %d %d %d %d %d" % RETURN_PAD)
    print("FARMPAD " + (" ".join(str(v) for v in fbox) if fbox else "none"))
    for c in changes:
        print("hubpads: change: " + c)
    if not changes:
        print("hubpads: nothing to change")
    if dry:
        print("hubpads: dry run, nothing written")
        return 0
    if changes:
        with open(path, "w", encoding="utf-8", newline="\n") as f:
            f.write("\n".join(lines) + "\n")
        print("hubpads: written (%d changes)" % len(changes))
    return 0


if __name__ == "__main__":
    args = [a for a in sys.argv[1:] if a != "--dry"]
    if len(args) != 1:
        print(__doc__)
        sys.exit(2)
    sys.exit(main(args[0], "--dry" in sys.argv[1:]))
