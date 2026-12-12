"""The Fishing Isle's places as the plugin's config sections, written from what isle.py dumped.

  python places.py <out dir>      reads <out>/isle.json and <out>/dump, writes AetherionFishing/tools/isle/out/config/

One file per section of AetherionFishing's config.yml, ready to patch in (never overwrite the live YAML):
  fish-isle.yml, waters.yml, shoals-spots.yml, lake-events.yml, isle-cast.yml, fish-waters-gates.yml (new section),
plus decor.json (the props for Core's WorldDecor, with seats) and species-homes.md (every species' home waters
against the new table). Exit code 1 when a species lives in a water the isle does not have, or when one of the
Eldermaw's swim circles is not open water.
"""
import json
import math
import os
import re
import shutil
import sys

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
SPECIES = os.path.normpath(os.path.join(HERE, "..", "..", "src", "main", "java", "de", "aetherion", "fishing", "isle",
                                        "Species.java"))
WORLD = "world"
# the cast: the plugin's preset key -> the isle's mark (the last two are new people)
CAST = (("harbourmaster", "maren"), ("bait", "tilly"), ("taxidermist", "odile"), ("lakewatcher", "old_finn"),
        ("pier_warden", "pier_warden"), ("smoker", "smoker"))
# the Eldermaw's swim circles (x, z, radius): proven open water below
CIRCUITS = ((-392, -960, 10), (-366, -948, 10), (-412, -906, 10))
MAJOR = ("wishing_fountain", "mirror_reach", "south_deep", "sky_eye")      # a big first-visit moment
SWIM_Y = 85.4


def at(m, dy=0.0):
    return "%.1f %g %.1f" % (m["x"] + 0.5, m["y"] + dy, m["z"] + 0.5)


def main(out):
    isle = json.load(open(os.path.join(out, "isle.json"), encoding="utf-8"))
    meta = json.load(open(os.path.join(out, "dump", "meta.json"), encoding="utf-8"))
    blocks = np.fromfile(os.path.join(out, "dump", "blocks.u16"), dtype=np.uint16).reshape(meta["sy"], meta["sz"], meta["sx"])
    water = np.array([s.replace("minecraft:", "").startswith("water") for s in meta["palette"]])
    marks = isle["marks"]
    x0, z0, sx, sz, y0, sy = isle["grid"]
    surface = isle["water_y"] + 1                      # the plugin's lake-surface-y
    dest = os.path.join(HERE, "out", "config")
    os.makedirs(dest, exist_ok=True)
    fails = 0

    def write(name, text):
        with open(os.path.join(dest, name), "w", encoding="utf-8", newline="\n") as fh:
            fh.write(text)
        print("wrote", os.path.join("out", "config", name))

    lx, ly, lz = isle["landing"]
    write("fish-isle.yml", """fish-isle:
  enabled: true
  footprint:
    world: %s
    min-x: %d
    max-x: %d
    min-z: %d
    max-z: %d
  # The plaza south of the Wishing Fountain (unchanged). The hub pad's spawn points here.
  landing: {world: %s, x: %.1f, y: %.1f, z: %.1f, yaw: 180.0}
  lake-surface-y: %d
""" % (WORLD, x0, x0 + sx - 1, z0, z0 + sz - 1, WORLD, lx + 0.0, ly, lz + 0.5, surface))

    waters = sorted(isle["waters"], key=lambda t: -t["level"])          # deepest first: the higher level wins an overlap
    text = ["# Named waters. circles: \"x z radius\" (world). kind: lake (lake level only), tarn (above it), fountain.",
            "# Written deepest first: where two circles overlap, the water with the higher level is meant.", "waters:"]
    for t in waters:
        text += ["  %s:" % t["id"], "    name: %s" % t["name"], "    kind: %s" % t["kind"].lower(),
                 "    blurb: \"%s\"" % t["blurb"].rstrip(".")]
        if t["id"] in MAJOR:
            text.append("    major: true")
        text.append("    circles: [%s]" % ", ".join('"%.1f %.1f %d"' % (c[0] + 0.5, c[1] + 0.5, c[2]) for c in t["circles"]))
    write("waters.yml", "\n".join(text) + "\n")

    text = ["# Under shoals: in the config. Free water, two deep or more, clear of decks.", "spots:"]
    for t in isle["waters"]:
        spots = isle["shoals"].get(t["id"])
        if spots:
            text.append("  %s: [%s]" % (t["id"], ", ".join('"%.1f %d %.1f"' % (x + 0.5, surface, z + 0.5) for x, z in spots)))
    write("shoals-spots.yml", "\n".join(text) + "\n")

    deck = {(x, z) for x, z, _k in isle["deck"]}
    for (cx, cz, r) in CIRCUITS:                        # the Eldermaw swims at y 85.4: water from 85 up, no deck over it
        bad = 0
        for a in range(0, 360, 6):
            x, z = int(math.floor(cx + r * math.cos(math.radians(a)))), int(math.floor(cz + r * math.sin(math.radians(a))))
            col = blocks[:, z - z0, x - x0]
            if not (water[col[85 - y0]] and water[col[86 - y0]] and water[col[isle["water_y"] - y0]]) or (x, z) in deck:
                bad += 1
        print("eldermaw circle %s: cells that are not open water %d" % ((cx, cz, r), bad))
        fails += bool(bad)
    bells = [marks["bell_%d" % i] for i in range(1, 7)]
    write("lake-events.yml", """# Under lake-events: in the config (the timings stay as they are).
eldermaw:
  # "x z radius" swim circles, proven open water at y 85-88 by places.py.
  circuits: [%s]
  swim-y: %s
# The isle's six bells (the harbour_bell props; they "ring" before each event).
bells: [%s]
""" % (", ".join('"%.1f %.1f %d"' % (c[0] + 0.5, c[1] + 0.5, c[2]) for c in CIRCUITS), SWIM_Y,
       ", ".join('"%s"' % at(b, 1.0) for b in bells)))

    text = ["# NPC presets: each stands on a way, twelve blocks or more from the next (check.py).", "isle-cast:",
            "  presets:"]
    for key, mark in CAST:
        m = marks[mark]
        text.append("    %s: {world: %s, x: %.1f, y: %.1f, z: %.1f, yaw: %.1f}" % (
            key, WORLD, m["x"] + 0.5, float(m["y"]), m["z"] + 0.5, float(m.get("yaw", 0.0))))
    write("isle-cast.yml", "\n".join(text) + "\n")

    text = ["# NEW section. The one table of the waters' levels: nothing bites in a water below its level, and its gate",
            "# (prop pier_gate, swapped for pier_gate_open) stands closed. temper: see minigame.tempers.",
            "fish-waters-gates:"]
    for t in sorted(isle["waters"], key=lambda t: (t["level"], t["id"])):
        g = marks.get("gate_" + t["id"])
        line = "  %s: {level: %d, temper: %s" % (t["id"], t["level"], t["temper"])
        if g:
            line += ", gate: \"%s\", yaw: %.1f" % (at(g), g["yaw"])
        text.append(line + "}")
    write("fish-waters-gates.yml", "\n".join(text) + "\n")

    shutil.copyfile(os.path.join(out, "decor.json"), os.path.join(dest, "decor.json"))
    print("wrote", os.path.join("out", "config", "decor.json"))

    # every species' homes against the isle's waters
    level = {t["id"]: t["level"] for t in isle["waters"]}
    name = {t["id"]: t["name"] for t in isle["waters"]}
    src = open(SPECIES, encoding="utf-8").read()
    rows, missing, lived = [], [], set()
    for m in re.finditer(r'"((?:[a-z_]+:[0-9.]+)(?:,[a-z_]+:[0-9.]+)*)"', src):
        before = src[:m.start()]
        const = re.findall(r'\n\s+([A-Z][A-Z0-9_]+)\(', before)
        homes = [h.split(":") for h in m.group(1).split(",")]
        for h, _w in homes:
            lived.add(h)
            if h not in level:
                missing.append((const[-1] if const else "?", h))
        known = [level[h] for h, _w in homes if h in level]
        rows.append("| %s | %s | %s |" % (const[-1] if const else "?",
                                         ", ".join("%s (%s)" % (name.get(h, "MISSING " + h), w) for h, w in homes),
                                         min(known) if known else "-"))
    empty = [t["id"] for t in isle["waters"] if t["id"] not in lived]
    write("species-homes.md", "\n".join(
        ["# Species homes against the isle's waters", "",
         "From `Species.java` (weights in brackets). Earliest level: the lowest level among the species' homes.", "",
         "| Species | Homes | Earliest level |", "| --- | --- | --- |"] + rows +
        ["", "Homes that the isle does not have: %s" % (missing or "none"), "",
         "Waters no species calls home yet: %s" % (", ".join(empty) or "none"), ""]))
    print("species %d, homes missing on the isle: %s, waters without a species: %s" % (len(rows), missing, empty))
    fails += bool(missing) or not rows
    print("PLACES", "FAILED" if fails else "OK")
    return 1 if fails else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1]))
