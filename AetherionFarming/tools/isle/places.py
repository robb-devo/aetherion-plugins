"""The Farming plugin's places on the new isle, written from the generated isle itself.

  python places.py <out dir>      reads <out dir>/isle.json and <out dir>/dump, writes <out dir>/config/

  config/farming-config.yml    sections for AetherionFarming/config.yml: each replaces the section of the same name
                               (bird-scare, farm-isle-footprint, farm-island, farm-isle-plots, isle-cast) or is new
                               (farm-terraces, farm-isle-scarecrows). Put in with the Mining Isle's apply_config.py:
                               python ../../../AetherionMining/tools/isle/apply_config.py <config.yml> <this file>
  config/places.md             the same as a table to read

Nothing here is measured by hand: every number comes from a mark the generator set or from the blocks it wrote.
The sections that exist today keep all their other keys (they are read from the jar's config.yml and only the
isle's numbers are changed). Not applied to the jar's config yet: the Java side of the terraces comes first.

Yaw as in the game: 0 = south (+z), 90 = west, 180 = north, -90 = east.
"""
import json
import os
import re
import sys

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
JAR_CONFIG = os.path.normpath(os.path.join(HERE, "..", "..", "src", "main", "resources", "config.yml"))

# role in the plugin (IsleRole, isle-cast.presets) -> mark of the isle
CAST = {"warden": "elsie", "clerk": "hattie", "baker": "bram", "granary": "gus", "beekeeper": "old_wren",
        "pip": "pip", "marta": "marta", "tobias": "tobias"}
NEW_CAST = {"miller": "miller", "cellar_keeper": "cellar_keeper"}      # IsleRole MILLER, CELLAR_KEEPER
# Stamp of this isle's layout. The plugin puts the cast on their presets again and forgets discovered places when the
# stamp it saved differs (pre-beta: no migration of old places, Robb 2026-12-04).
LAYOUT = "brightwater-1"
# Marks the plugin may point at (FarmAccess.farmIsleSpot "mark_<id>"): x y z of each.
SPOT_MARKS = ("landing", "lesson_field", "featured_board", "seed_stall", "mill_sails", "water_wheel", "spring",
              "bee_meadow", "glasshouse_site", "cellar_stair", "well")
# plots: id, name, blurb, mark, radius. The ids the code and saved discoveries name are kept.
MAJOR = ("harvest_hall", "the_mill")              # the big title on a first visit; every other place a short line
LANDMARKS = [
    ("harvest_hall", "Harvest Hall", "Arrivals · Elsie, Field Warden", "harvest_hall", 13),
    ("market_barn", "Market Barn", "Hattie · Harvest Orders · Seed Stall", "market_barn", 13),
    ("oven_house", "Oven House", "Bram bakes farming food · the water wheel", "oven_house", 12),
    ("hive_lodge", "Hive Lodge", "Old Wren · isle events", "hive_lodge", 12),
    ("old_granary", "Old Granary", "Gus · Crop Mastery · the wart cellar", "old_granary", 13),
    ("the_mill", "The Mill", "The top of the valley", "mill", 13),
    ("tinkers_shed", "Tinker's Shed", "Tobias and his scarecrows", "tinker_shed", 9),
    ("the_well", "The Well", "Marta draws water", "well", 8),
    ("blossom_row", "Blossom Row", "The cherry orchard on the west flank", "orchard", 26),
    ("bee_meadow", "Bee Meadow", "Flowers and skeps", "bee_meadow", 15),
    ("glasshouse_plot", "The Walled Plot", "Kept for later", "glasshouse_site", 10),
]
WATERS = [("the_spring", "The Spring", "Where the Brightwater rises", "spring", 12),
         ("landing_pool", "Landing Pool", "The stream's last rest before the edge", "landing_pool", 9)]
CROP_NAME = {"wheat": "Wheat", "carrot": "Carrots", "potato": "Potatoes", "beetroot": "Beetroot", "cane": "Sugar Cane",
             "pumpkin": "Pumpkins", "melon": "Melons", "wart": "Nether Wart"}
CROP_KEY = {"cane": "sugar_cane", "wart": "nether_wart"}


def section(text, key):
    """The lines of one top-level section of the jar's config (with the comment lines right above it)."""
    lines = text.split("\n")
    start = next(i for i, ln in enumerate(lines) if ln.startswith(key + ":"))
    end = next((i for i in range(start + 1, len(lines)) if re.match(r"^[A-Za-z0-9_-]+:", lines[i])), len(lines))
    while end > start and (lines[end - 1].startswith("#") or not lines[end - 1].strip()):
        end -= 1
    while start > 0 and lines[start - 1].startswith("#"):
        start -= 1
    return lines[start:end]


def build(out):
    isle = json.load(open(os.path.join(out, "isle.json"), encoding="utf-8"))
    meta = json.load(open(os.path.join(out, "dump", "meta.json"), encoding="utf-8"))
    blocks = np.fromfile(os.path.join(out, "dump", "blocks.u16"), dtype=np.uint16).reshape(
        meta["sy"], meta["sz"], meta["sx"])
    marks = isle["marks"]
    jar = open(JAR_CONFIG, encoding="utf-8").read()
    cols = blocks.any(axis=0)
    zs, xs = np.nonzero(cols)
    foot = (int(xs.min()) + meta["x0"], int(xs.max()) + meta["x0"], int(zs.min()) + meta["z0"], int(zs.max()) + meta["z0"])
    mid = ((foot[0] + foot[1]) / 2.0, (foot[2] + foot[3]) / 2.0)
    reach = int(max(foot[1] - foot[0], foot[3] - foot[2]) / 2.0 + 12)
    lx, ly, lz = isle["landing"]
    o = []
    w = o.append
    w("# Farming Isle (Brightwater Steps): written by AetherionFarming/tools/isle/places.py from the generated isle.")
    w("# Do not edit by hand: change the isle (or places.py) and write it again.")
    w("")
    # bird-scare: the hub farm's zone stays, the isle's zone moves to the new isle
    bs = section(jar, "bird-scare")
    i = next(k for k, ln in enumerate(bs) if "Eldervale" in ln or "Brightwater" in ln)
    bs[i] = "    # the Farming Isle (Brightwater Steps), the whole isle"
    bs[i + 2] = "      x: %.1f" % mid[0]
    bs[i + 3] = "      z: %.1f" % mid[1]
    bs[i + 4] = "      radius: %d" % reach
    o.extend(bs)
    w("")
    w("# Everything of the isle lies inside this box (Isle Harvest, featured crop, ambience, the seeder).")
    w("farm-isle-footprint:")
    w("  enabled: true")
    w("  world: world")
    for k, v in zip(("min-x", "max-x", "min-z", "max-z"), foot):
        w("  %s: %d" % (k, v))
    w("  # the isle hangs over the mainland: below its lowest rock is not the isle")
    w("  min-y: %d" % 66)
    w("")
    fi = section(jar, "farm-island")
    i = next(k for k, ln in enumerate(fi) if ln.strip() == "island-exit:")
    fi[i + 2:i + 6] = ["    x: %.1f" % (lx + 0.5), "    y: %.1f" % ly, "    z: %.1f" % (lz + 0.5), "    yaw: 180.0"]
    o.extend(fi)
    w("")
    w("# The isle's places, for the place plate and plot discovery. Fields are grouped by terrace and crop.")
    w("farm-isle-plots:")
    w("  enabled: true")
    w("  plots:")
    rows = []
    plots = []

    def plot(pid, name, kind, blurb, circles, ground):
        plots.append((pid, kind, circles))
        w("    %s:" % pid)
        w("      name: %s" % name)
        w("      kind: %s" % kind)
        w("      blurb: %s" % blurb)
        # where one stands in it: the terraces overlap on the map, so a place holds from a little below this
        # height to a storey above it (IslePlots), never a terrace higher up
        w("      ground: %d" % ground)
        if pid in MAJOR:
            w("      major: true")
        w("      circles: [%s]" % ", ".join('"%d %d %d"' % c for c in circles))
        rows.append((name, kind, " ".join("(%d %d r%d)" % c for c in circles[:3])
                     + (" ... %d circles" % len(circles) if len(circles) > 3 else "")))

    for (pid, name, blurb, mark, r) in LANDMARKS:
        m = marks[mark]
        circles = [(m["x"], m["z"], r)]
        if pid == "harvest_hall":
            circles.append((lx, lz, 9))             # the landing: the first step on the isle is a discovery
        plot(pid, name, "landmark", blurb, circles, m["y"])
    for (pid, name, blurb, mark, r) in WATERS:
        plot(pid, name, "water", blurb, [(marks[mark]["x"], marks[mark]["z"], r)], marks[mark]["y"])
    tname = {t["id"]: t["name"].replace("The ", "") for t in isle["terraces"]}
    groups = {}
    for f in isle["fields"]:
        groups.setdefault((f["terrace"], f["crop"]), []).append(f)
    for (tid, crop), fs in groups.items():
        if crop == "wart":
            continue        # under the Old Granary: a plot is a circle on the map and knows no height, so the cellar
            #                 is part of the granary's place; farm-terraces.cellar has its box
        fs = sorted(fs, key=lambda f: -f["plants"])
        plot("%s_%s" % (tid, crop), "%s %s" % (tname[tid], CROP_NAME[crop]), "field",
             "%s · %s" % (CROP_NAME[crop], tname[tid]), [tuple(c) for f in fs for c in f["circles"]],
             min(f["y"] for f in fs))
    w("")
    w("# Where each of the cast stands (door fronts and work places, from the isle's marks).")
    w("isle-cast:")
    w("  layout: %s" % LAYOUT)
    w("  presets:")
    for role, mark in list(CAST.items()) + list(NEW_CAST.items()):
        m = marks[mark]
        if role == "miller":
            w("    # the two new people: the miller at the top, the keeper of the wart cellar")
        w("    %s: {world: world, x: %.1f, y: %.1f, z: %.1f, yaw: %.1f}" % (
            role, m["x"] + 0.5, m["y"], m["z"] + 0.5, m.get("yaw", 0.0)))
        rows.append((role, "cast", "%d %d %d" % (m["x"], m["y"], m["z"])))
    w("")
    w("# New. The terraces, bottom to top. A terrace is a height band: a crop's y says which terrace it grows on")
    w("# (crop-y). gate: the head of the road's flight; flight: the box of that flight (hold it and the terrace is")
    w("# closed, check.py proves it); sluice: where the player stands to open it, water: the cell the gate stands in.")
    w("# level, crops and every number here are proposals, tuned in this one table.")
    w("farm-terraces:")
    w("  world: world")
    w("  layout: %s" % LAYOUT)
    w("  marks:")
    for k in SPOT_MARKS:
        m = marks[k]
        w("    %s: \"%d %d %d\"" % (k, m["x"], m["y"], m["z"]))
    lesson = marks["lesson_field"]
    w("  lesson: {field: %s, x: %d, y: %d, z: %d, radius: %.1f}" % (
        lesson["field"], lesson["x"], lesson["y"], lesson["z"], lesson["radius"]))
    cm = marks["wart_cellar"]
    w("  cellar: {terrace: canewater, crop: nether_wart, box: \"%s\", stair: \"%d %d %d\"}" % (
        " ".join(str(v) for v in cm["box"]), marks["cellar_stair"]["x"], marks["cellar_stair"]["y"], marks["cellar_stair"]["z"]))
    w("  terraces:")
    benches = isle["benches"]
    bt = (0, 1, 1, 2, 2, 3, 3, 4)
    for t in isle["terraces"]:
        ys = [benches[i] for i in range(len(benches)) if bt[i] == t["n"]]
        fs = [f for f in isle["fields"] if f["terrace"] == t["id"] and f["crop"] != "wart"]
        crops = sorted({CROP_KEY.get(f["crop"], f["crop"]) for f in fs})
        w("    %s:" % t["id"])
        w("      name: %s" % t["name"])
        w("      level: %d" % t["level"])
        w("      crops: [%s]" % ", ".join(crops))
        w("      crop-y: [%s]" % ", ".join(str(y + 1) for y in ys))
        w("      min-y: %d" % (ys[0] + 1))
        w("      max-y: %d" % (ys[-1] + 5 if t["n"] < 4 else ys[-1] + 40))
        w("      box: \"%d %d %d %d\"" % tuple(isle["terrace_boxes"][t["id"]]))
        w("      plants: %d" % sum(f["plants"] for f in fs))
        g = marks.get("t%d_gate" % t["n"])
        if g:
            fl = next(f for f in isle["flights"] if f["gate"] == t["n"])
            s = marks["t%d_sluice" % t["n"]]
            w("      gate: \"%d %d %d\"" % (g["x"], g["y"], g["z"]))
            w("      foot: \"%d %d %d\"" % tuple(marks["t%d_foot" % t["n"]][k] for k in "xyz"))
            w("      flight: \"%d %d %d %d %d %d\"" % (fl["x"] - 2, fl["low"] + 1, fl["z0"], fl["x"] + 2, fl["high"] + 4,
                                                    fl["z0"] + fl["run"] - 1))
            w("      sluice: \"%d %d %d\"" % (s["x"], s["y"], s["z"]))
            w("      water: \"%d %d %d\"" % tuple(s["water"]))
            rows.append(("gate %d · %s · Farming %d" % (t["n"], t["name"], t["level"]), "gate",
                         "%d %d %d" % (g["x"], g["y"], g["z"])))
        w("      fields:")
        for f in fs:
            w("        %s: {crop: %s, y: %d, box: \"%d %d %d %d\", plants: %d}" % (
                f["id"], CROP_KEY.get(f["crop"], f["crop"]), f["y"], *f["box"], f["plants"]))
    w("")
    w("# New. Where a scarecrow prop stands (the scarecrow minigame used DEV anchors before).")
    w("farm-isle-scarecrows:")
    w("  spots:")
    for k in sorted((k for k in marks if k.startswith("scarecrow_")), key=lambda k: int(k.split("_")[1])):
        m = marks[k]
        w("    - {x: %d, y: %d, z: %d, field: %s}" % (m["x"], m["y"], m["z"], m["field"]))
    # The isle comes planted from the generator: the seeder of the bought isle must not plant cane on every sand bank
    # or a random crop mix into the terraces' fields (it would mix the crops the gates are about).
    for key in ("farm-isle-cane", "farm-isle-fields"):
        w("")
        for ln in section(jar, key):
            w(ln.replace("auto-seed: true", "auto-seed: false").replace("seeded: false", "seeded: true"))
    cfg = os.path.join(out, "config")
    os.makedirs(cfg, exist_ok=True)
    with open(os.path.join(cfg, "farming-config.yml"), "w", encoding="utf-8", newline="\n") as fh:
        fh.write("\n".join(o) + "\n")
    with open(os.path.join(cfg, "places.md"), "w", encoding="utf-8", newline="\n") as fh:
        fh.write("# Farming Isle: places (written by places.py)\n\n")
        fh.write("Footprint x %d..%d, z %d..%d. Landing %.1f %d %.1f, yaw 180. Bird-scare zone %.1f / %.1f r %d.\n\n" % (
            *foot, lx + 0.5, ly, lz + 0.5, mid[0], mid[1], reach))
        fh.write("| Place | Kind | Where |\n|---|---|---|\n")
        for r in rows:
            fh.write("| %s | %s | %s |\n" % r)
    print("wrote", cfg, "plots", len(plots), "circles", sum(len(p[2]) for p in plots), "footprint", foot)
    named(blocks, meta, plots)


GROWS = {"wheat": "wheat", "carrots": "carrot", "potatoes": "potato", "beetroots": "beetroot", "sugar_cane": "cane",
         "pumpkin": "pumpkin", "pumpkin_stem": "pumpkin", "attached_pumpkin_stem": "pumpkin", "melon": "melon",
         "melon_stem": "melon", "attached_melon_stem": "melon"}


def named(blocks, meta, plots):
    """The plugin's own lookup (IslePlots.first: landmarks, water, fields; smaller circles first) run over every
    plant above ground: how many stand in a field place of their own crop."""
    order = sorted(plots, key=lambda p: (("landmark", "water", "field").index(p[1]), min(c[2] for c in p[2])))
    base = [n.split("[")[0].replace("minecraft:", "") for n in meta["palette"]]
    ids = {i: GROWS[n] for i, n in enumerate(base) if n in GROWS}
    crop = np.full(blocks.shape[1:], "", dtype=object)
    for i, name in ids.items():
        hit = (blocks == i).any(axis=0)
        crop[hit] = name
    zs, xs = np.nonzero(crop != "")
    wx, wz = xs + meta["x0"], zs + meta["z0"]
    got = np.full(len(xs), "", dtype=object)
    free = np.ones(len(xs), dtype=bool)
    for (pid, kind, circles) in order:
        inside = np.zeros(len(xs), dtype=bool)
        for (cx, cz, r) in circles:
            inside |= (wx - cx) ** 2 + (wz - cz) ** 2 <= r * r
        got[inside & free] = pid if kind == "field" else "+"
        free &= ~inside
    want = crop[zs, xs]
    right = sum(1 for g, c in zip(got, want) if g.endswith("_" + c))
    place = int((got == "+").sum())
    none = int((got == "").sum())
    print("plants %d: in their crop's field %d, in a landmark's circle %d, in another crop's field %d, in no place %d" % (
        len(xs), right, place, len(xs) - right - place - none, none))
    if none or (len(xs) - right - place - none) > 0.05 * len(xs):
        raise SystemExit("the field circles do not fit the fields")


if __name__ == "__main__":
    build(sys.argv[1])
