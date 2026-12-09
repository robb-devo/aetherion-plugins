"""The plugin's places on the new isle, written from the generated isle itself.

  python places.py <out dir>      reads <out dir>/isle.json and <out dir>/dump, writes <out dir>/config/

The Mining plugin keeps every fixed place of the isle in config (AetherionMining config.yml: mine-isle,
mine-isle-footprint, mine-isle-districts, mine-cast, props, mine-scenes; lullveins.yml: shaft-isle). On the old
isle those numbers were measured by hand from the bought schematic. Here the generator knows where everything is:
the marks it sets (isle.json) and the blocks it wrote (dump). This file turns them into the config sections, so a
change to the isle never leaves an NPC standing in a wall.

  config/mining-config.yml     the sections for AetherionMining/config.yml (replace them whole)
  config/lullveins.yml         shaft-isle for AetherionMining/lullveins.yml
  config/quests-forge-site.yml, config/mine-cast.yml
                               what two state files on the server have to hold after the swap (they are not config)
  config/places.md             the same as a table to read

Yaw as in the game: 0 = south (+z), 90 = west, 180 = north, -90 = east.
"""
import json
import math
import os
import sys

import numpy as np

import check
import pillar as P

YAW = {"south": 0, "west": 90, "north": 180, "east": -90}
DIRS = {(0, 1): 0, (-1, 0): 90, (0, -1): 180, (1, 0): -90}
ROCK = {"stone", "andesite", "tuff", "deepslate", "cobbled_deepslate", "blackstone", "smooth_basalt", "basalt"}

# who stands where: role in the plugin -> mark of the isle
CAST = {"lampwarden": "old_wick", "clerk": "otto", "cook": "nan", "assayer": "ilse", "forgemaster": "brann",
        "hermit": "last_lamp"}

DISTRICTS = [
    # id, name, kind, blurb, anchor mark, major
    ("landing", "The Landing", "hall", "Where the pad drops you. Old Wick keeps the lamps.", "landing", True),
    ("wicks_bench", "Wick's Bench", "quarry", "A lump of rock by the landing. First coal, first copper.", "wicks_bench", False),
    ("headframe", "The Headframe", "hall", "The winding house and the lift. Every way down starts here.", "lift_top", True),
    ("contract_office", "The Contract Office", "hall", "Otto stamps. The Foreman shouts.", "contract_office", False),
    ("the_forge", "The Forge", "hall", "Brann's fire and the drop hammer. Pip keeps it breathing.", "forge", False),
    ("assay_office", "The Assay Office", "hall", "Ilse's scales, the Specimen Cabinet, the record board.", "assay_office", False),
    ("the_hearth", "The Hearth", "hall", "Nan's kitchen. Payment in ore.", "hearth", False),
    ("ore_yard", "The Ore Yard", "hall", "Where the day's ore is tipped, sorted and weighed.", "ore_yard", False),
    ("lantern_row", "Lantern Row", "hall", "The ring street round the pit. Every house looks down the shaft.", "gate", False),
    ("terraces", "The Terraces", "quarry", "The open pit. Three benches of coal and copper under the sky.", "bench_1", True),
    ("kips_siding", "Kip's Siding", "hall", "Kip, his tub Grumble and the points. Mind the rails.", "kips_siding", False),
    ("terrace_station", "Terrace Station", "hall", "First stop of the lift. Ring the bell and the cage knows you.", "s1_lift", False),
    ("galleries_station", "Galleries Station", "hall", "Second stop. Two halls open off the ring.", "s2_lift", False),
    ("long_cut", "The Long Cut", "quarry", "A broad cut somebody started and nobody finished.", "long_cut", False),
    ("needle_gallery", "Needle Gallery", "shaft", "Stone needles from floor to roof. Iron and redstone between them.", "needle_gallery", False),
    ("deep_works_station", "Deep Works Station", "hall", "Third stop. The big hall and the cut to daylight.", "s3_lift", False),
    ("great_works", "The Great Works", "shaft", "The old central hall. Columns as thick as houses.", "great_works", True),
    ("sunder_cut", "Sunder Cut", "quarry", "A slot through the whole wall. Daylight at the far end.", "sunder_cut", False),
    ("undercroft", "The Undercroft", "hall", "The plaza at the bottom of the walk. Below it only the lift goes on.", "s4_lift", True),
    ("rootdeep", "Rootdeep Grotto", "shaft", "A wide low grotto. Gold, lapis and the first emeralds.", "rootdeep", True),
    ("emberseam", "The Emberseam", "shaft", "Lava runs in the floor here. It gets hot. Fast.", "emberseam", False),
    ("last_lamp", "Last Lamp", "hall", "Hollis's camp on the floor of the cavern. Kalle's chain shaft goes on from here.", "last_lamp", True),
]


def load(out):
    isle = json.load(open(os.path.join(out, "isle.json"), encoding="utf-8"))
    dump = os.path.join(out, "dump")
    meta = json.load(open(os.path.join(dump, "meta.json"), encoding="utf-8"))
    blocks = np.fromfile(os.path.join(dump, "blocks.u16"), dtype=np.uint16).reshape(meta["sy"], meta["sz"], meta["sx"])
    return isle, meta, blocks


class Isle:
    def __init__(self, out):
        self.isle, self.meta, self.b = load(out)
        self.marks = self.isle["marks"]
        self.names = [s.replace("minecraft:", "").split("[", 1)[0] for s in self.meta["palette"]]
        self.free, self.top = check.classify(self.meta["palette"])
        m = self.meta
        self.x0, self.y0, self.z0 = m["x0"], m["y0"], m["z0"]

        def cell(name):
            k = self.marks[name]
            return k["x"] - self.x0, k["y"] - self.y0, k["z"] - self.z0
        self.stand = set()
        for start in ("landing", "floor_lift"):
            for (x, z, h) in check.walk(self.b, m, self.free, self.top, cell(start)):
                if h % 2 == 0:                      # full blocks only: nobody is put on a slab
                    self.stand.add((x + self.x0, h // 2 + self.y0, z + self.z0))

    def name(self, x, y, z):
        return self.names[self.b[y - self.y0, z - self.z0, x - self.x0]]

    def is_free(self, x, y, z):
        return bool(self.free[self.b[y - self.y0, z - self.z0, x - self.x0]])

    def mark(self, name):
        k = self.marks[name]
        return k["x"], k["y"], k["z"]

    def nearest_stand(self, x, y, z, reach=6, dy=2, ok=None):
        best = None
        for sx in range(x - reach, x + reach + 1):
            for sz in range(z - reach, z + reach + 1):
                for sy in range(y - dy, y + dy + 1):
                    if (sx, sy, sz) in self.stand and (ok is None or ok(sx, sy, sz)):
                        d = (sx - x) ** 2 + (sz - z) ** 2 + 4 * (sy - y) ** 2
                        if best is None or d < best[0]:
                            best = (d, sx, sy, sz)
        return None if best is None else best[1:]

    def rock_face(self, x, y, z):
        """Direction (dx, dz) of a rock wall right beside this standing place (rock at chest and head), else None."""
        for (dx, dz) in DIRS:
            if all(self.name(x + dx, y + k, z + dz) in ROCK or self.name(x + dx, y + k, z + dz).endswith("_ore")
                   for k in (0, 1)) and all(not self.is_free(x + dx + ox, y + 1, z + dz + oz)
                                           for ox, oz in ((dz, dx), (-dz, -dx))):
                return dx, dz
        return None


def spot(x, y, z, yaw=None):
    s = "%.1f %d %.1f" % (x + 0.5, y, z + 0.5)
    return s if yaw is None else "%s %d" % (s, yaw)


def facing_yaw(isle, name, toward=None):
    k = isle.marks[name]
    if "facing" in k:
        return YAW[k["facing"]]
    if toward:
        tx, _, tz = isle.mark(toward)
        dx, dz = tx - k["x"], tz - k["z"]
        return int(round(math.degrees(math.atan2(-dx, dz)) / 45.0) * 45)
    return 0


def work_spot(isle, who):
    """A hand of the crew works a rock face a few steps from their hut: the nearest standing place that has rock
    beside it, three to ten blocks from the hut's door."""
    x, y, z = isle.mark(who)

    def ok(sx, sy, sz):
        return 3 <= math.hypot(sx - x, sz - z) <= 10 and isle.rock_face(sx, sy, sz) is not None
    at = isle.nearest_stand(x, y, z, reach=10, dy=0, ok=ok)
    if at is None:
        raise SystemExit("no rock face near " + who)
    return spot(*at, yaw=DIRS[isle.rock_face(*at)]), at


def hall_circles(h):
    """Circles that cover a hall (an arc of a ring): "x z r" strings along its middle radius."""
    rm, half = (h["r1"] + h["r2"]) / 2.0, (h["r2"] - h["r1"]) / 2.0 + 4
    n = max(1, int(math.ceil(math.radians(2 * h["hw"]) * rm / half)))
    out = []
    for i in range(n + 1):
        a = math.radians(h["th"] - h["hw"] + i * 2 * h["hw"] / n)
        out.append("%d %d %d" % (round(P.CX + rm * math.cos(a)), round(P.CZ + rm * math.sin(a)), round(half + 1)))
    return out


def districts(isle):
    cx, cz = round(P.CX), round(P.CZ)
    ring = lambda depth: round(P.funnel(depth) + P.LEDGE_W + 2)    # noqa: E731
    shape = {
        "landing": (["53 484 14"], 84, 120),
        "wicks_bench": (["%d %d 10" % (isle.mark("wicks_bench")[0] + 8, isle.mark("wicks_bench")[2])], 88, 102),
        "headframe": (["53 524 17"], 84, 125),
        "contract_office": (["%d %d 13" % isle.mark("contract_office")[::2]], 84, 120),
        "the_forge": (["%d %d 14" % isle.mark("forge")[::2]], 84, 120),
        "assay_office": (["%d %d 14" % isle.mark("assay_office")[::2]], 84, 125),
        "the_hearth": (["%d %d 14" % isle.mark("hearth")[::2]], 84, 120),
        "ore_yard": (["%d %d 14" % isle.mark("ore_yard")[::2]], 84, 120),
        "lantern_row": (["%d %d 100" % (cx, cz)], 84, 140),
        "terraces": (["%d %d 53" % (cx, cz)], P.F1 + 8, P.RIM - 1),
        "kips_siding": (["14 547 11"], P.F1, P.F1 + 7),
        "terrace_station": (["%d %d %d" % (cx, cz, ring(35))], P.F1, P.F1 + 7),
        "galleries_station": (["%d %d %d" % (cx, cz, ring(80))], P.F2, P.F2 + 7),
        "deep_works_station": (["%d %d %d" % (cx, cz, ring(125))], P.F3, P.F3 + 7),
        "undercroft": (["%d %d 37" % (cx, cz)], P.F4, P.F4 + 8),
        "sunder_cut": (["53 %d 9" % z for z in range(520, 440, -12)], P.F3, P.F3 + 42),
        "last_lamp": (["%d %d 50" % (cx, cz)], P.FLOOR - 2, P.FLOOR + 60),
    }
    for name, h in P.HALLS.items():
        shape[name] = (hall_circles(h), h["f"], h["f"] + h["h"] + 4)
    out = []
    for did, name, kind, blurb, anchor, major in DISTRICTS:
        circles, lo, hi = shape[did]
        ax, ay, az = isle.mark(anchor)
        out.append((did, name, kind, blurb, circles, lo, hi, (ax + 0.5, ay, az + 0.5), major))
    return out


def lost_lamps(isle):
    """Old Wick's seven lost lamps: quiet corners, one for every part of the mine, each on ground one can reach."""
    def far_end(hall, side):
        h = P.HALLS[hall]
        a = math.radians(h["th"] + side * 0.8 * h["hw"])
        return int(P.CX + (h["r2"] - 4) * math.cos(a)), h["f"] + 1, int(P.CZ + (h["r2"] - 4) * math.sin(a))
    want = [
        ("behind Wick's Bench", (isle.mark("wicks_bench")[0] + 14, P.RIM + 1, isle.mark("wicks_bench")[2] - 3)),
        ("far side of the second bench", (int(P.CX + 42 * math.cos(math.radians(120))), P.RIM - 17,
                                          int(P.CZ + 42 * math.sin(math.radians(120))))),
        ("back of the Long Cut", far_end("long_cut", 1)),
        ("among the needles", far_end("needle_gallery", -1)),
        ("behind a column of the Great Works", far_end("great_works", 1)),
        ("at Sunder Cut's window", isle.mark("sunder_window")),
        ("the far end of Rootdeep", far_end("rootdeep", -1)),
    ]
    out = []
    for label, (x, y, z) in want:
        at = isle.nearest_stand(x, y, z, reach=8, dy=3)
        if at is None:
            raise SystemExit("no ground for the lost lamp " + label)
        out.append((label, at))
    return out


def ambience(isle):
    def at(name, up=1):
        x, y, z = isle.mark(name)
        return "%.1f %d %.1f" % (x + 0.5, y + up, z + 0.5)
    return [
        at("forge_hammer") + " minecraft:block.furnace.fire_crackle 0.8 14 4",
        at("emberseam") + " minecraft:block.lava.pop 0.5 18 7",
        at("emberseam") + " minecraft:block.lava.ambient 0.6 22 6",
        at("needle_gallery", 3) + " minecraft:block.pointed_dripstone.drip_water 0.6 24 2",
        at("fall_top") + " minecraft:block.water.ambient 0.5 26 7",
        at("rootdeep", 3) + " minecraft:ambient.cave 0.6 34 30",
        at("last_lamp", 3) + " minecraft:ambient.cave 0.6 40 30",
        at("great_works", 3) + " minecraft:block.stone.hit 0.25 34 4 0.6",
    ]


def build(out):
    isle = Isle(out)
    pl = isle.isle["places"]
    rows = []                                           # (what, where) for places.md

    cast = {}
    for role, mark in CAST.items():
        x, y, z = isle.mark(mark)
        if role == "hermit":                            # Hollis sits by his lamp, looking to where the lift lands
            x, y, z = isle.nearest_stand(x + 2, y, z - 2, reach=3, dy=1)
            yaw = 180
        else:
            if (x, y, z) not in isle.stand:
                x, y, z = isle.nearest_stand(x, y, z, reach=2, dy=1)
            yaw = facing_yaw(isle, mark)
        cast[role] = spot(x, y, z, yaw)
        rows.append(("cast " + role, cast[role]))

    crew = {}
    for who in ("bors", "edda", "jory"):
        crew[who], _ = work_spot(isle, who)
    for who, toward in (("pip", "forge_hammer"), ("marta", "kalle_shaft"), ("hanne", "assay_office"),
                        ("hale", "lift_top")):
        x, y, z = isle.mark(who)
        if (x, y, z) not in isle.stand:
            x, y, z = isle.nearest_stand(x, y, z, reach=2, dy=1)
        crew[who] = spot(x, y, z, facing_yaw(isle, who, toward))
    for who, at in crew.items():
        rows.append(("crew " + who, at))

    # nobody stands on top of somebody else: twelve blocks between any two (Robb's test, 2026-12-04)
    people = dict(cast)
    people.update(crew)
    people["kip"] = pl["kip"]["dig"]
    pts = {k: [float(v) for v in s.split()[:3]] for k, s in people.items()}
    close = [(a, b, round(math.dist(pts[a], pts[b]), 1)) for a in pts for b in pts
             if a < b and math.dist(pts[a], pts[b]) < 12 and not {a, b} <= {"forgemaster", "pip"}
             and not {a, b} <= {"assayer", "hanne"}]

    lamps = lost_lamps(isle)
    dist = districts(isle)
    rb = isle.marks["records_board"]
    back = {"south": (0, -1), "north": (0, 1), "west": (1, 0), "east": (-1, 0)}[rb["facing"]]
    board = "%.2f %.2f %.2f %d" % (rb["x"] + 0.5 + 0.42 * back[0], rb["y"] + 1.1, rb["z"] + 0.5 + 0.42 * back[1],
                                   YAW[rb["facing"]])
    rows.append(("record board", board))

    L = []
    w = L.append
    w("# Mining Eldervale, the new isle: every place of the plugin on it.")
    w("# Written by AetherionMining/tools/isle/places.py from the generated isle. Do not edit by hand: change the")
    w("# isle (or places.py) and write it again. These sections replace the ones of the same name in config.yml.")
    w("mine-isle:")
    w("  enabled: true")
    w("  shift-blocks: 250")
    w("  landing:")
    w("    world: world")
    w("    x: 53.5")
    w("    y: %.1f" % (P.RIM + 1))
    w("    z: 486.5")
    w("    yaw: 0")
    w("  # Depth bands: the open pit is the surface, each station begins a band (rim %d, floor %d)." % (P.RIM + 1, P.FLOOR + 1))
    w("  depth:")
    w("    galleries-below-y: %d" % (P.F1 + 8))
    w("    deep-works-below-y: %d" % (P.F2 - 1))
    w("    undercroft-below-y: %d" % (P.F3 - 14))
    w("")
    w("mine-isle-footprint:")
    w("  enabled: true")
    w("  world: world")
    w("  min-x: -104")
    w("  max-x: 198")
    w("  min-z: 410")
    w("  max-z: 710")
    w("  min-y: -256")
    w("  max-y: 200")
    w("")
    w("mine-isle-districts:")
    w("  enabled: true")
    w("  districts:")
    for did, name, kind, blurb, circles, lo, hi, anchor, major in dist:
        w("    %s:" % did)
        w("      name: %s" % json.dumps(name))
        w("      kind: %s" % kind)
        w("      blurb: %s" % json.dumps(blurb))
        w("      circles: [%s]" % ", ".join(json.dumps(c) for c in circles))
        w("      min-y: %d" % lo)
        w("      max-y: %d" % hi)
        w("      major: %s" % ("true" if major else "false"))
        w("      anchor: {world: world, x: %.1f, y: %d, z: %.1f}" % anchor)
        rows.append(("district " + did, "%s  y %d..%d" % (circles[0], lo, hi)))
    w("")
    w("mine-cast:")
    w("  auto-place: true")
    w("  presets:")
    for role, at in cast.items():
        w("    %s: %s" % (role, json.dumps(at)))
    w("")
    w("# No display forge any more: Brann's forge is built in blocks, the Deep Forge is gone with the old isle.")
    w("forge-prop: {}")
    w("props:")
    w("  records-board: %s" % json.dumps(board))
    w("")
    w("mine-scenes:")
    w("  enabled: true")
    w("  kip:")
    w("    enabled: true")
    k = pl["kip"]
    w("    dig: %s" % json.dumps(k["dig"]))
    for key in ("main", "ore", "spoil"):
        w("    %s: [%s]" % (key, ", ".join(json.dumps(p) for p in k[key])))
    for key in ("lever", "heap", "rack", "barrow"):
        w("    %s: %s" % (key, json.dumps(k[key])))
    w("    thanks-coins: 25")
    w("    job-coins: 40")
    w("  crew:")
    for who, at in crew.items():
        w("    %s: %s" % (who, json.dumps(at)))
    w("  ambience:")
    for line in ambience(isle):
        w("    - %s" % json.dumps(line))
    w("  lamps:")
    w("    reward-coins: 150")
    w("    spots:")
    for label, (x, y, z) in lamps:
        w("      - %s   # %s" % (json.dumps("%d %d %d" % (x, y, z)), label))
        rows.append(("lost lamp: " + label, "%d %d %d" % (x, y, z)))
    w("  cast-idle: true")
    w("")
    w("# The lift: one cage line, the stops from the top down. A stop below the top opens for a player once they")
    w("# have rung that station's bell (the floor opens with the Undercroft's bell).")
    w("mine-lift:")
    w("  enabled: true")
    w("  x: %.1f" % pl["lift"]["x"])
    w("  z: %.1f" % pl["lift"]["z"])
    if pl["lift"].get("rope_top"):
        w("  # the height the cage's rope hangs from: the axle of the Headframe's wheel")
        w("  rope-top: %.1f" % pl["lift"]["rope_top"])
    w("  stops:")
    names = {"top": "The Headframe", "s1": "Terrace Station", "s2": "Galleries Station", "s3": "Deep Works Station",
             "s4": "The Undercroft", "floor": "Last Lamp"}
    for s in pl["lift"]["stops"]:
        bell = ""
        if s["bell"]:
            bx, by, bz = isle.mark(s["bell"])
            bell = ", bell: %s" % json.dumps("%.1f %d %.1f" % (bx + 0.5, by, bz + 0.5))
        if s.get("opens_with"):
            bell = ", opens-with: %s" % s["opens_with"]
        w("    %s: {name: %s, y: %d, exit: %s%s}" % (s["id"], json.dumps(names[s["id"]]), s["y"], json.dumps(s["exit"]), bell))
        rows.append(("lift stop " + s["id"], "y %d, off at %s" % (s["y"], s["exit"])))

    if "crew_heading" in isle.marks:
        ch = isle.marks["crew_heading"]
        w("")
        w("# The tunnelling crew (TunnelCrew): three miners and their rock drill drive a new heading from the mouth the")
        w("# isle has in the wall of Station 1's ring towards a closed pocket of better ore, in real time. mouth: the")
        w("# first open cell (\"x y z\", feet height); facing: the way the heading runs; length: blocks from the mouth's")
        w("# three to the pocket. The crew only works where that mouth really stands (a server without the isle digs")
        w("# nothing). Helping: help-amount logs or coal in the hand, right-click the driller.")
        w("tunnel-crew:")
        w("  enabled: true")
        w("  mouth: %s" % json.dumps("%d %d %d" % (ch["x"], ch["y"], ch["z"])))
        w("  facing: %s" % ch["facing"])
        w("  length: %d" % ch["length"])
        w("  minutes-per-block: 120")
        w("  help-amount: 8")
        w("  help-blocks: 0.25")
        w("  help-per-day: 3")
        w("  help-coins: 30")
        w("  help-xp: 40")
        rows.append(("tunnel crew: mouth of the heading", "%d %d %d, %s, %d blocks" % (ch["x"], ch["y"], ch["z"], ch["facing"], ch["length"])))

    cfg = os.path.join(out, "config")
    os.makedirs(cfg, exist_ok=True)
    with open(os.path.join(cfg, "mining-config.yml"), "w", encoding="utf-8") as fh:
        fh.write("\n".join(L) + "\n")
    with open(os.path.join(cfg, "lullveins.yml"), "w", encoding="utf-8") as fh:
        fh.write("# Kalle's chain shaft, the way down from the Mining Isle: \"x y z yaw\" in the isle's world (yaw = the way out of the\n"
                 "# cage, 180 = north). The default stands on the floor of the isle's cavern, twenty blocks from where the lift\n"
                 "# lands (written by tools/isle/places.py). It counts only on the server that hosts the Lullveins and carries the\n"
                 "# isle. /lullveins admin shaft moves it (that writes a shaft: section, which wins); /lullveins admin shaft remove\n"
                 "# empties this line.\n")
        fh.write("shaft-isle: %s\n" % json.dumps(pl["kalle_shaft"]))
    rows.append(("Kalle's chain shaft", pl["kalle_shaft"]))
    # State files a server keeps outside its config: what they have to say once the isle is swapped.
    fh_mark = isle.marks["forge_hammer"]
    with open(os.path.join(cfg, "quests-forge-site.yml"), "w", encoding="utf-8") as fh:
        fh.write("# plugins/AetherionQuests/forge-site.yml: where the forge's anvil stands (Items finds the anvil near it)\n"
                 "site:\n  world: world\n  x: %.1f\n  y: %.1f\n  z: %.1f\n  yaw: 0.0\n" % (
                     fh_mark["x"] + 0.5, fh_mark["y"], fh_mark["z"] + 0.5))
    with open(os.path.join(cfg, "mine-cast.yml"), "w", encoding="utf-8") as fh:
        fh.write("# plugins/AetherionMining/mine-cast.yml: nobody placed by hand, so every role stands on its preset of the\n"
                 "# new isle on the next start. The two moves of the old isle (Brann up to the anvil, Wick to the landing)\n"
                 "# count as done: the presets already are those places.\n"
                 "seeded: false\nforge-up: true\nwick-landing: true\n")
    rows.append(("forge anvil (Quests forge-site.yml)", "%d %d %d" % (fh_mark["x"], fh_mark["y"], fh_mark["z"])))
    with open(os.path.join(cfg, "places.md"), "w", encoding="utf-8") as fh:
        fh.write("| what | where |\n|---|---|\n")
        for a, b in rows:
            fh.write("| %s | %s |\n" % (a, b))
    print("places: %d cast, %d crew, %d districts, %d lost lamps, %d lift stops" % (
        len(cast), len(crew), len(dist), len(lamps), len(pl["lift"]["stops"])))
    if close:
        print("TOO CLOSE (under 12 blocks):", close)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(build(sys.argv[1]))
