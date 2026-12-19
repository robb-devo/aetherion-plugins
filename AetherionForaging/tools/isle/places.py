"""The places of the new Foraging Isle, written from the built isle itself: the drafts of every config file and every
table in code that names a spot on the isle.

  python3 places.py <out dir of isle.py> [<config dir>]

Reads <out>/isle.json (marks, notes), <out>/fields.npz, <out>/dump, <out>/decor.json and plan.py. Writes, by default
into AetherionForaging/tools/isle/out/config/ (checked in: drafts for the wiring round, no jar reads them yet):

  places.md                      everything below as tables, and what the Java round has to carry
  forage-isle.yml                AetherionForaging forage-isle.yml, the whole file: the landmarks with their grove
                                 boxes, the updrafts with measured shafts, the cast; the tuning, events and critters
                                 as the jar has them. It must also become the jar's bundled default (ForageConfig
                                 adds every missing default key back, so the old landmarks would return)
  foraging-config.patch.yml      AetherionForaging config.yml (a deep patch): the return platform, the footprint, the
                                 rite table, the isle guide (Miss Canopy); and new tables for the Java round: the
                                 gates, the lift, the Old Heart's no-fell box, the reserve, the landing stage
  forage-districts.bin           the district grid in GroveMap's format (AEFD v1, 8 x 8 x 8 cells), and
  forage-districts.png           a picture of it (one band of heights per row)
  hub-config.patch.yml           AetherionHub config.yml: spawns.forage_isle and the forage pads (the return pad moved)
  quests-npcs.patch.yml          AetherionQuests npcs.yml: canopy_clerk (Hollis Frost) on the Frostpine Lodge's porch
  items-pet-habitats.patch.yml   AetherionItems pet-habitats.yml: the isle's strict areas and painted zones, added to
                                 the main island's (UUID keys, the same isle gives the same keys)
  places.png                     the plan from above: forests, roads, landmarks, vents, gates, habitat disks

Nothing is measured by hand: every number is a mark the generator set, a field it computed or a block it wrote, and
every spot a player is put on is tested here against the dump (a floor, two cells of air). Yaw as in the game:
0 = south (+z), 90 = west, 180 = north, -90 = east. A y is where feet stand unless a line says "block".
"""
import gzip
import importlib.util
import json
import math
import os
import struct
import sys
import uuid

import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage

import check
import land
import plan as P

_spec = importlib.util.spec_from_file_location("mainisle_places", os.path.join(land.MAINISLE, "places.py"))
mp = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(mp)
land.fix_path()
import decor  # noqa: E402

emit, write, loc, xyz, r1 = mp.emit, mp.write, mp.loc, mp.xyz, mp.r1

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.normpath(os.path.join(HERE, "..", "..", ".."))
OUT = os.path.join(HERE, "out", "config")
WORLD = "world"
NS = uuid.UUID("6c756c6c-7661-4e65-8000-666f72616765")          # "forage": the same isle, the same zone keys
YAW = mp.YAW
CELL = 8                                                          # the district grid's cell (GroveMap: 8 x 8 x 8)
GRID_PASTE = (677, 90, -116)        # the live config's forage-isle.paste: baked with it, the grid needs no shift
GRID_ROTATION = 180                 # and its rotate-y (GroveMap turns the grid off when they differ)
MAIN_EDGE_X = 492                   # no strict area of ours reaches west of this (the main island ends at x 489)

# the landmarks: id, display, grove (None: no override of the grid), where, blurb. Where: ("plot", key) a place of
# sites.PLOTS, ("gate", id), ("lift",), ("landing",), ("heart",), ("door",), ("box", box, anchor) for a place built
# without a plot (the stilt house stands in the pool on its stilts: sites.stilt_house)
LANDMARKS = [
    ("landing", "The Landing", "elderwood", ("landing",),
     "Where the pad from Forager's Leap sets you down. Miss Canopy keeps her post by the road."),
    ("sawyers_clearing", "The Sawyers' Clearing", "elderwood", ("plot", "sawyers"),
     "The saw shed, the log pond and the Lumber Board. Pell posts the day's orders."),
    ("woodwrights_yard", "The Woodwright's Yard", "elderwood", ("plot", "woodwright"),
     "Tamsin's workshop under the Ranger's Gate: grove marks, tools, a grindstone."),
    ("wayshrine", "The Wayshrine", "elderwood", ("plot", "wayshrine"),
     "A sapling of the Old Heart in a stone chapel. The rite table stands before it."),
    ("rangers_gate", "The Ranger's Gate", None, ("gate", "rangers_gate"),
     "The gatehouse on the ramp to Frostpine Ridge. Foragers of level 5 pass."),
    ("frostpine_lodge", "The Frostpine Lodge", "frostpine", ("plot", "frost_lodge"),
     "A stone and log lodge under the crag. Hollis Frost takes the deliveries."),
    ("frost_horn", "The Frost Horn", "frostpine", ("plot", "frost_horn"),
     "A look-out on the headland's tip, with the signal horn and a spyglass."),
    ("let_down_bridge", "The Let-Down Bridge", None, ("gate", "gorge_bridge"),
     "The rope bridge over the gorge. It comes down for foragers of level 12."),
    ("bamboo_camp", "The Bamboo Camp", "crown", ("plot", "bamboo_camp"),
     "A hut on stilts on the Crown's shelf, racks of drying cane, a fire pit."),
    ("resin_camp", "The Resin Camp", "sunscar", ("plot", "resin_camp"),
     "The tappers' tent on the Sun Prow, resin pots in the shade of the acacias."),
    ("ember_lift", "The Ember Lift", None, ("lift",),
     "The lift up the sheer face to the Gloamwood. It runs for foragers of level 20."),
    ("ledger_house", "The Ledger House", "gloamwood", ("plot", "ledger"),
     "Juniper's archive of the Forest Ledger, deep in the Gloamwood."),
    ("root_door", "The Root Door", "gloamwood", ("door",),
     "A door between the Old Heart's roots. It stays shut."),
    ("stilt_house", "The Stilt House", "brinefall", ("box", (727, 146, -298, 744, 166, -283), (736.5, 151.0, -287.5)),
     "A mangrove house over the lower pool, at the boardwalk's end."),
    ("root_arch", "The Root Arch", None, ("gate", "root_arch"),
     "The Old Heart's roots arch over the road to the Blossom Shelf. Level 30."),
    ("petal_shrine", "The Petal Shrine", "blossom", ("plot", "petal_shrine"),
     "An open cherry pavilion with a bell and an offering bowl."),
    ("old_heart", "The Old Heart", "blossom", ("heart",),
     "The mother tree on the summit. Nobody fells it."),
    ("hazels_bower", "Old Hazel's Bower", "blossom", ("plot", "wren_bower"),
     "The Heartwarden's lean-to between two boulders, in the Old Heart's shade."),
]
BRIDGE_MARKS = ["Crown Bridge", "Petal Bridge", "Shrine Footbridge", "Chimney Footbridge", "Spill Bridge"]
QUEST_NPC = {"canopy_clerk": "Hollis Frost"}     # the cast members AetherionQuests seats (npcs.yml)
FORAGE_ROLES = ["board_clerk", "woodwright", "archivist", "heart_keeper"]   # forage-isle.yml cast (ForageCast)
COLORS = {0: (60, 60, 66), 1: (205, 225, 235), 2: (240, 160, 205), 3: (210, 120, 60), 4: (110, 170, 80),
          5: (70, 60, 90), 6: (60, 140, 130), 7: (40, 120, 50)}


def yaw_to(x, z, tx, tz):
    """The game's yaw from (x, z) looking at (tx, tz)."""
    return round(-math.degrees(math.atan2(tx - x, tz - z)), 1)


class Isle(mp.Isle):
    """Fable's Isle (marks, notes, stands, near) and what this isle adds: the plots, the decor, the columns."""

    def __init__(self, out):
        super().__init__(out)
        self.out = out
        self.decor = json.load(open(os.path.join(out, "decor.json"), encoding="utf-8"))
        self.cmd_of = {k: v["cmd"] for k, v in decor.WORLD.items() if isinstance(v, dict) and "cmd" in v}
        import sites
        self.plots = sites.PLOTS
        self.isle = self.d.isle
        self._cols = None

    def columns(self):
        """Per column of the frame: the lowest and the highest block that is not air (-999 where none)."""
        if self._cols is None:
            d = self.d
            airy = self._airy
            low = np.full((d.sz, d.sx), 999, np.int32)
            high = np.full((d.sz, d.sx), -999, np.int32)
            for iy in d.layers:
                solid = ~airy[np.asarray(d.bl[iy])]
                y = iy + d.y0
                low = np.where(solid & (low == 999), y, low)
                high = np.where(solid, y, high)
            self._cols = (low, high)
        return self._cols

    def floor_y(self, x, z, near_y):
        """Feet height of the floor nearest near_y in the column (None if the column has none within 6)."""
        bx, bz = int(math.floor(x)), int(math.floor(z))
        d = self.d
        for dy in sorted(range(-6, 7), key=abs):
            y = int(math.floor(near_y)) + dy
            if d.free(bx, y, bz) and d.free(bx, y + 1, bz) and not d.free(bx, y - 1, bz):
                return y
        return None

    def anchor(self, what, x, y, z):
        """A standing spot at (or next to) x, y, z, tested."""
        fy = self.floor_y(x, z, y)
        if fy is not None:
            x, y, z = math.floor(x) + 0.5, float(fy), math.floor(z) + 0.5
        else:
            x, y, z = self.near(x, y, z, reach=4)
        self.stands(what, x, y, z)
        return x, y, z

    def prop(self, name):
        cmd = self.cmd_of[name]
        return [p for p in self.decor["props"] if p["cmd"] == cmd]


# ================================================================================================ forage-isle.yml
def landmark_box(I, where):
    """(anchor x, y, z), (x1, y1, z1, x2, y2, z2) of a landmark from what the generator recorded."""
    kind = where[0]
    if kind == "plot":
        p = I.plots[where[1]]
        (cx, cz), r, y = p["at"], p["r"], p["y"]
        if y is None:
            y = int(np.median(I.f["H"][int(cz) - P.Z0 - 2:int(cz) - P.Z0 + 3, int(cx) - P.X0 - 2:int(cx) - P.X0 + 3]))
        R = int(math.ceil(r)) + 4
        a = I.anchor("landmark " + where[1], cx + 0.5, y + 1, cz + 0.5)
        return a, (int(cx) - R, int(y) - 4, int(cz) - R, int(cx) + R, int(y) + 16, int(cz) + R)
    if kind == "landing":
        m = I.mark("landing")
        x1, y, z1, x2, _, z2 = m["stage"]
        p = I.plots["canopy_post"]
        (cx, cz), r = p["at"], int(math.ceil(p["r"]))
        a = I.anchor("landmark landing", m["x"], m["y"], m["z"])
        return a, (min(x1, cx - r) - 3, y - 4, min(z1, cz - r) - 3, max(x2, cx + r) + 3, y + 14, max(z2, cz + r) + 3)
    if kind == "gate":
        g = next(g for g in I.mark("gates") if g["id"] == where[1])
        x1, y1, z1, x2, y2, z2 = g["box"]
        sx, sy, sz = g["stand"]
        if sy is None:
            sy = I.isle["gate_y"][g["id"]] + 1
        a = I.anchor("landmark " + g["id"], sx, sy, sz)
        return a, (x1 - 4, y1 - 3, z1 - 4, x2 + 4, y2 + 4, z2 + 4)
    if kind == "lift":
        m = I.mark("lift")
        x1, y1, z1, x2, y2, z2 = m["shaft"]
        a = I.anchor("landmark ember_lift", *m["base"])
        return a, (x1 - 4, y1 - 3, z1 - 6, x2 + 4, y2 + 4, z2 + 6)
    if kind == "heart":
        h = I.mark("heart")
        cx, cz = h["x"], h["z"]
        a = I.anchor("landmark old_heart", cx + 8, P.SUMMIT_Y + 1, cz + 14)
        return a, (int(cx) - 34, P.SUMMIT_Y - 8, int(cz) - 34, int(cx) + 34, int(h["top"]) + 12, int(cz) + 34)
    if kind == "box":
        a = I.anchor("landmark box", *where[2])
        return a, tuple(where[1])
    if kind == "door":
        m = I.mark("root_door")
        a = I.anchor("landmark root_door", m["x"] - 2, m["y"], m["z"])
        return a, (int(m["x"]) - 7, int(m["y"]) - 3, int(m["z"]) - 6, int(m["x"]) + 3, int(m["y"]) + 8, int(m["z"]) + 6)
    raise ValueError(where)


def bridge_box(I, b):
    half = b.get("half", 2) + 3
    if b["axis"] == "z":
        x1, x2, z1, z2 = b["line"] - half, b["line"] + half, b["a1"] - 3, b["a2"] + 3
    else:
        x1, x2, z1, z2 = b["a1"] - 3, b["a2"] + 3, b["line"] - half, b["line"] + half
    deck = b["deck"]
    mx, mz = (x1 + x2) / 2.0, (z1 + z2) / 2.0
    a = I.anchor("landmark " + b["name"], mx + 0.5, deck + 1, mz + 0.5)
    return a, (x1, deck - 6, z1, x2, deck + 6, z2)


def glide_clear(I, f, to):
    """The ride as Traversal flies it: straight up over the vent to the top's height + 1.5, then across to the top
    at a height between to.y + 0.8 and to.y + 1.5 (the body is 1.8 tall). Every cell the rider passes must be free:
    the column over the vent from its grate to to.y + 3, and on the way across the cells to.y .. to.y + 3."""
    d = I.d
    fx, fy, fz = f
    tx, ty, tz = to
    bx, bz = int(math.floor(fx)), int(math.floor(fz))
    for y in range(int(fy), int(ty) + 4):
        if not d.free(bx, y, bz):
            return (bx, y, bz)
    n = int(max(abs(tx - fx), abs(tz - fz)) * 3) + 1
    for k in range(1, n):
        t = k / float(n)
        px, pz = int(math.floor(fx + (tx - fx) * t)), int(math.floor(fz + (tz - fz) * t))
        for y in range(int(ty), int(ty) + 4):
            if not d.free(px, y, pz):
                return (px, y, pz)
    return None


def updrafts(I, rows):
    """The three drafts: stand on the grate ("from"), the wind carries you straight up to the top's height and
    then glides you onto it ("to"). The plan names the top roughly; the spot is the nearest dry floor within 12 of
    it (on the plan's forest, off the road, no leaf, no water) that the ride reaches without touching a block."""
    vents = {v["id"]: v for v in I.mark("vents")}
    d = I.d
    forest = I.f["forest"]
    use = I.f["use"]
    H = I.f["H"]
    out = {}
    for u in P.UPDRAFTS:
        v = vents[u["id"]]
        f = (v["x"], float(v["y"]), v["z"])
        I.stands("updraft %s from" % u["id"], *f)
        px, pz = u["top"]
        want = forest[int(math.floor(pz)) - P.Z0, int(math.floor(px)) - P.X0]
        best = None
        for dx in range(-12, 13):
            for dz in range(-12, 13):
                x, z = int(math.floor(px)) + dx, int(math.floor(pz)) + dz
                ix, iz = x - P.X0, z - P.Z0
                if forest[iz, ix] != want or use[iz, ix] in (1, 2, 3, 4, 11):
                    continue
                ty = I.floor_y(x + 0.5, z + 0.5, int(H[iz, ix]) + 1)
                if ty is None or d.name(x, ty - 1, z).endswith("leaves") or d.name(x, ty - 1, z) == "water":
                    continue
                if not all(d.free(x + ax, ty + ay, z + az) for ax in (-1, 0, 1) for az in (-1, 0, 1) for ay in (0, 1)):
                    continue                                            # room to land: a 3 x 3 of air, two high
                to = (x + 0.5, float(ty), z + 0.5)
                if glide_clear(I, f, to) is None:
                    k = (dx * dx + dz * dz, dx, dz)
                    if best is None or k < best[0]:
                        best = (k, to)
        if best is None:
            I.bad.append("updraft %s: no top within 12 of %.0f %.0f that the ride reaches" % (u["id"], px, pz))
            continue
        to = best[1]
        I.stands("updraft %s to" % u["id"], *to)
        out[u["id"]] = {"display": u["name"], "from": "%g %g %g" % f, "to": "%g %g %g" % to, "level": u["level"]}
        rows.append(("updraft", u["id"], "%g %g %g" % f, "to %g %g %g" % to,
                     "%s, level %d, rise %d, %.0f from the plan's top" % (u["name"], u["level"], to[1] - f[1],
                                                                         math.sqrt(best[0][0]))))
    return out


def forage_isle(I, rows):
    lm = {}
    for lid, display, grove, where, blurb in LANDMARKS:
        a, box = landmark_box(I, where)
        e = {"display": display}
        if grove:
            e["grove"] = grove
        e["anchor"] = "%g %g %g" % a
        e["min"] = "%d %d %d" % box[:3]
        e["max"] = "%d %d %d" % box[3:]
        e["blurb"] = blurb
        lm[lid] = e
        rows.append(("landmark", lid, "%g %g %g" % a, "box %d %d %d .. %d %d %d" % box,
                     display + (" (%s)" % grove if grove else "")))
    for b in I.mark("bridges"):
        if b["name"] not in BRIDGE_MARKS:
            continue
        a, box = bridge_box(I, b)
        lid = b["name"].lower().replace("'", "").replace(" ", "_")
        lm[lid] = {"display": b["name"], "anchor": "%g %g %g" % a, "min": "%d %d %d" % box[:3],
                   "max": "%d %d %d" % box[3:], "blurb": "A %s bridge on the %s." % (b["kind"], b["road"].replace("_", " "))}
        rows.append(("landmark", lid, "%g %g %g" % a, "box %d %d %d .. %d %d %d" % box, b["name"]))
    drafts = updrafts(I, rows)
    cast = {"auto-place": True, "visibility-distance": 40}
    for role in FORAGE_ROLES:
        x, y, z, facing = I.mark("stages")[role]
        x, y, z = x + 0.5, float(y), z + 0.5
        I.stands("cast " + role, x, y, z)
        cast[role] = {"anchor": "%g %g %g" % (x, y, z), "yaw": YAW[facing], "skin": "", "placed": False}
        rows.append(("cast", role, "%g %g %g" % (x, y, z), "faces %s (yaw %g)" % (facing, YAW[facing]),
                     P.CAST[role]["name"]))
    head = [
        "AetherionForaging forage-isle.yml for the new isle (\"The Old Heart\"): the whole file, and the jar's",
        "bundled default too (ForageConfig.mergeDefaults adds back every key the live file lacks: with the old",
        "default in the jar, the old landmarks and drafts would come back). The old isle's ids are gone on purpose.",
        "Written by AetherionForaging/tools/isle/places.py from the built isle. Do not edit by hand.",
        "Anchors are standing spots (feet), tested on the built blocks. A landmark with grove: overrides the",
        "district grid inside its box; the smallest box that holds a spot is the place (ForageIsle.landmarkAt).",
        "Updrafts: the shaft above from is clear to to's height + 3, the glide across is clear (places.py proves",
        "both). level: the Foraging level the Java round gates each draft with (DESIGN.md section 9).",
        "cast: heart_keeper (Old Hazel, the Heartwarden) is a new role for ForageCast. placed: false, so the",
        "plugin seats everyone on the new anchors at its first start (auto-place). skin: \"\" = the painted cast skin",
        "in the jar (skins/cast/forage_*.png, docs/npc/skins/paint_skins.py); a name or URL here overrides it.",
    ]
    doc = {"version": 2, "enabled": True, "landmarks": lm, "updrafts": drafts, "cast": cast}
    tail = open(os.path.join(REPO, "AetherionForaging", "src", "main", "resources", "forage-isle.yml"),
                encoding="utf-8").read()
    tail = tail[tail.index("\n# ── Tuning"):] if "\n# ── Tuning" in tail else tail[tail.index("\ntuning:"):]
    return "\n".join("# " + h for h in head) + "\n" + "\n".join(emit(doc)) + "\n" + tail.lstrip("\n")


# ================================================================================================ config.yml
def foraging_config(I, rows):
    low, high = I.columns()
    land_cols = high > -999
    zs, xs = np.nonzero(land_cols)
    # the footprint: every column that holds a block, from the isle's underside (not the falls' lowest drops, which
    # pour off the rim into the void) to its highest leaf + 8
    x1, x2 = int(xs.min()) + P.X0, int(xs.max()) + P.X0
    z1, z2 = int(zs.min()) + P.Z0, int(zs.max()) + P.Z0
    ground_low = int(np.percentile(low[land_cols], 0.5))
    top = int(high.max())
    foot = {"min-x": x1, "max-x": x2, "min-y": max(ground_low - 8, P.Y0), "max-y": min(top + 8, 319),
            "min-z": z1, "max-z": z2}
    rows.append(("footprint", "forage-isle.light", "x %d..%d z %d..%d" % (x1, x2, z1, z2),
                 "y %d..%d" % (foot["min-y"], foot["max-y"]),
                 "lowest block y %d (falls into the void), 0.5 %% of the columns start below %d" % (int(low[land_cols].min()), ground_low)))
    pad = I.mark("leap_return")["pad"]
    for x in range(pad[0], pad[3] + 1):
        for z in range(pad[2], pad[5] + 1):
            if I.d.name(x, pad[1], z) != "slime_block":
                I.bad.append("return pad: %d %d %d is %s" % (x, pad[1], z, I.d.name(x, pad[1], z)))
    rows.append(("pad", "forage-isle.return-platform", "%d %d %d .. %d %d %d" % tuple(pad), "slime",
                 "to %g %g %g (Forager's Leap)" % tuple(I.mark("leap_return")["target"])))
    table = I.prop("fo_rite_table")
    assert len(table) == 1, "one rite table"
    t = table[0]
    tx, ty, tz = int(math.floor(t["x"])), int(t["y"]), int(math.floor(t["z"]))
    if I.d.name(tx, ty, tz) != "barrier":
        I.bad.append("rite table: no barrier in its cell %d %d %d (%s)" % (tx, ty, tz, I.d.name(tx, ty, tz)))
    rite = {"world": WORLD, "x": tx + 0.5, "y": float(ty), "z": tz + 0.5, "reach": 3.5}
    rows.append(("rite table", "rituals.grove", "%g %g %g" % (tx + 0.5, ty, tz + 0.5), "block (the prop's barrier)",
                 "fo_rite_table before the Wayshrine"))
    gx, gy, gz, gf = I.mark("stages")["forage_grove_guide"]
    I.stands("isle guide", gx + 0.5, gy, gz + 0.5)
    guide = {"world": WORLD, "x": gx + 0.5, "y": float(gy), "z": gz + 0.5, "yaw": YAW[gf], "pitch": 0.0,
             "placed": True}
    rows.append(("cast", "isle-guide", "%g %g %g" % (gx + 0.5, gy, gz + 0.5), "faces %s (yaw %g)" % (gf, YAW[gf]),
                 "Miss Canopy"))
    gates = {}
    for g in I.mark("gates"):
        spec = next(s for s in P.GATES if s["id"] == g["id"])
        b = g["box"]
        sx, sy, sz = g["stand"]
        if sy is None:
            sy = I.isle["gate_y"][g["id"]] + 1
        sx, sy, sz = I.anchor("gate %s stand" % g["id"], sx, sy, sz)
        gates[g["id"]] = {"display": g["name"], "level": g["level"], "kind": spec["kind"],
                          "opens": list(spec["opens"]), "min": xyz(b[0], b[1], b[2]), "max": xyz(b[3], b[4], b[5]),
                          "turn-back": xyz(sx, sy, sz)}
        rows.append(("gate", g["id"], "box %d %d %d .. %d %d %d" % tuple(b), "level %d, opens %s" % (
            g["level"], ", ".join(spec["opens"])), "turned back to %g %g %g" % (sx, sy, sz)))
    lift = I.mark("lift")
    for k in ("base", "top"):
        I.stands("lift " + k, *lift[k])
    s = lift["shaft"]
    nf = I.mark("no_fell")
    n_in = len([t for t in I.mark("trees") if nf[0] <= t["x"] <= nf[3] and nf[2] <= t["z"] <= nf[5]])
    res = P.RESERVE["box"]
    door = I.mark("root_door")
    st = I.mark("landing")["stage"]
    forest, H = I.f["forest"], I.f["H"]
    floors = {name: int(np.percentile(H[forest == spec["code"]], 2)) for name, spec in P.FORESTS.items()}
    extra = {
        "gates": gates,
        "floors": floors,
        "lift": {"display": lift["name"], "level": lift["level"], "base": xyz(*lift["base"]),
                 "top": xyz(*lift["top"]), "shaft-min": xyz(s[0], s[1], s[2]), "shaft-max": xyz(s[3], s[4], s[5])},
        "no-fell": {"min": xyz(nf[0], nf[1], nf[2]), "max": xyz(nf[3], nf[4], nf[5])},
        "reserve": {"display": P.RESERVE["name"], "min": xyz(res[0], res[1], res[2]), "max": xyz(res[3], res[4], res[5]),
                    "door": xyz(door["x"], door["y"], door["z"])},
        "landing": {"spot": xyz(*[I.mark("landing")[k] for k in ("x", "y", "z")]),
                    "stage-min": xyz(st[0], st[1], st[2]), "stage-max": xyz(st[3], st[4] + 4, st[5])},
    }
    rows.append(("lift", "ember_lift", "base %g %g %g" % tuple(lift["base"]), "top %g %g %g" % tuple(lift["top"]),
                 "shaft %d %d %d .. %d %d %d, level %d" % (tuple(s) + (lift["level"],))))
    rows.append(("no fell", "old_heart", "%d %d %d .. %d %d %d" % tuple(nf), "block box",
                 "the Old Heart's wood; %d fellable trees stand in the box too: refuse only a walk past 96 logs" % n_in))
    rows.append(("reserve", "heartroot_hollow", "%d %d %d .. %d %d %d" % tuple(res), "sealed",
                 "door %g %g %g" % (door["x"], door["y"], door["z"])))
    head = [
        "AetherionForaging config.yml for the new isle: a deep patch (only the keys named here change).",
        "return-platform: the return pad's slime (556..558 89 -218..-216), aside of the landing spot, never under it.",
        "light: the isle's footprint (every isle check reads it): the columns that hold blocks, from the underside",
        "to the highest leaf. rituals.grove: the rite table is a prop now (fo_rite_table) with a barrier in its cell;",
        "the Java round makes a click on that barrier open the rite (no enchanting table block any more).",
        "isle-guide: Miss Canopy at her post. placed true: IsleGuideNpc spawns only a placed guide and moves her there.",
        "gates, lift, no-fell, reserve, landing: new tables for the Java round (ForageAccess, the Old Heart's",
        "no-fell rule, the lift ride); levels are the central table of DESIGN.md section 4. floors: the lowest",
        "ground of each forest (2nd percentile of its columns); the district check counts a player in a forest",
        "only from one block under that floor up, so nobody at the foot of a higher forest's wall is turned back.",
        "no-fell: the Old Heart's wood (8,000+ blocks, none beside a leaf, so the axe finds no crown). The box also",
        "holds %d fellable trees of the forests round the summit, so the rule is NOT \"nothing in the box falls\":" % n_in,
        "inside the box a fell whose log walk reaches ForagingListener's cap (more than 96 logs) is the Old Heart",
        "and is refused. check.py fell proves that every fellable tree has 96 logs or fewer.",
    ]
    doc = {"forage-isle": {"return-platform": {"min": xyz(pad[0], pad[1], pad[2]), "max": xyz(pad[3], pad[4], pad[5])},
                           "light": foot},
           "rituals": {"grove": rite},
           "isle-guide": guide,
           "isle-layout": extra}
    return "\n".join("# " + h for h in head) + "\n" + "\n".join(emit(doc))


# ================================================================================================ the grid
def district_grid(I, rows, cfg):
    """AEFD v1: per 8 x 8 x 8 cell the forest a player standing there is in. Every column votes for its forest in
    the cells from 24 under its top to 16 over it (where someone on that ground walks, jumps or hangs from a crown);
    a cell takes the forest with most votes. The summit and the spine have none (their landmark names them)."""
    low, high = I.columns()
    forest = I.f["forest"]
    H = I.f["H"]
    land_cols = forest > 0
    y_lo = int(math.floor((int(np.percentile(low[high > -999], 0.5)) - 8) / CELL) * CELL)
    y_hi = int(math.ceil((int(high.max()) + 16) / CELL) * CELL)
    nx, nz = P.SX // CELL, P.SZ // CELL
    ny = (y_hi - y_lo) // CELL
    votes = np.zeros((8, ny, nz, nx), np.int32)
    zz, xx = np.nonzero(land_cols)
    ground = H[zz, xx].astype(np.int64)
    for k in range(-24, 17, 4):
        cy = (ground + k - y_lo) // CELL
        ok = (cy >= 0) & (cy < ny)
        np.add.at(votes, (forest[zz[ok], xx[ok]].astype(np.int64), cy[ok], zz[ok] // CELL, xx[ok] // CELL), 1)
    cells = votes.argmax(axis=0).astype(np.uint8)
    cells[votes.max(axis=0) == 0] = 0
    head = b"AEFD" + bytes([1]) + struct.pack(">iii", P.X0, y_lo, P.Z0) + bytes([CELL, CELL]) \
        + struct.pack(">HHH", nx, ny, nz) + struct.pack(">iii", *GRID_PASTE) + struct.pack(">H", GRID_ROTATION)
    body = np.ascontiguousarray(cells).tobytes()                       # index (cy * nz + cz) * nx + cx
    blob = gzip.compress(head + body, mtime=0)
    with open(os.path.join(cfg, "forage-districts.bin"), "wb") as fh:
        fh.write(blob)
    # prove it: read back as GroveMap does and ask it at every cast spot and landmark anchor
    raw = gzip.decompress(blob)
    x0, y0, z0 = struct.unpack(">iii", raw[5:17])
    gnx, gny, gnz = struct.unpack(">HHH", raw[19:25])
    data = raw[39:]
    assert len(data) == gnx * gny * gnz

    def grid_at(x, y, z):
        cx, cy, cz = (int(math.floor(x)) - x0) // CELL, (int(math.floor(y)) - y0) // CELL, (int(math.floor(z)) - z0) // CELL
        if not (0 <= cx < gnx and 0 <= cy < gny and 0 <= cz < gnz):
            return 0
        return data[(cy * gnz + cz) * gnx + cx]
    name_of = {v["code"]: k for k, v in P.FORESTS.items()}
    for role, (x, y, z, _) in I.mark("stages").items():
        fx = forest[int(z) - P.Z0, int(x) - P.X0]
        got = grid_at(x + 0.5, y, z + 0.5)
        if fx and got != fx:
            I.bad.append("district grid: %s stands in %s, the grid says %s" % (role, name_of.get(int(fx)),
                                                                              name_of.get(int(got))))
    counts = {name_of[c]: int((cells == c).sum()) for c in range(1, 8)}
    rows.append(("district grid", "forage-districts.bin", "origin %d %d %d, %d x %d x %d cells of 8" % (
        P.X0, y_lo, P.Z0, nx, ny, nz), "%d bytes (gzip)" % len(blob),
        ", ".join("%s %d" % kv for kv in counts.items())))
    # the picture: the grid's bands of 8 from above, the highest non-empty cell of each column
    img = np.zeros((nz, nx, 3), np.uint8)
    for cz in range(nz):
        for cx in range(nx):
            col = cells[:, cz, cx]
            nzs = np.nonzero(col)[0]
            img[cz, cx] = COLORS[int(col[nzs[-1]])] if len(nzs) else (24, 22, 28)
    Image.fromarray(img).resize((nx * 8, nz * 8), Image.NEAREST).save(os.path.join(cfg, "forage-districts.png"))
    return cells, (y_lo, ny)


# ================================================================================================ the Hub
def hub_config(I, rows):
    m = I.mark("landing")
    lx, ly, lz = m["x"], m["y"], m["z"]
    I.stands("landing", lx, ly, lz)
    gx, gy, gz, _ = I.mark("stages")["forage_grove_guide"]
    yaw = yaw_to(lx, lz, gx + 0.5, gz + 0.5)
    pad = I.mark("leap_return")["pad"]
    home = I.mark("leap_return")["target"]
    spawns = {"forage_isle": {"description": "The Old Heart's isle. Miss Canopy waits by the landing.",
                              "location": loc(lx, ly, lz, yaw)}}
    pads = {"origin_to_forage": {"target": xyz(*P.PAD_LANDING)},
            "forage_to_origin": {"min": {"x": pad[0], "y": pad[1], "z": pad[2]},
                                 "max": {"x": pad[3], "y": pad[4], "z": pad[5]}, "target": xyz(*home)}}
    rows.append(("camp", "forage_isle", "%g %g %g" % (lx, ly, lz), "yaw %g" % yaw, "the landing, looking at Miss Canopy"))
    rows.append(("pad", "origin_to_forage", "target %g %g %g" % P.PAD_LANDING, "on the return pad", "the landing"))
    rows.append(("pad", "forage_to_origin", "%d %d %d .. %d %d %d" % tuple(pad), "slime",
                 "to %g %g %g (Forager's Leap)" % tuple(home)))
    head = ["AetherionHub config.yml on mmo-r: what the new Foraging Isle changes. A deep patch: only the keys named",
            "here change. The return pad moved off the landing spot (was 558..560 89 -211..-206, right under where",
            "the pad from the Leap sets you down); its target is the main island's Forager's Leap as today.",
            "Written by AetherionForaging/tools/isle/places.py from the built isle. Do not edit by hand."]
    return "\n".join("# " + h for h in head) + "\n" + "\n".join(emit({"spawns": spawns, "island-pads": {"pads": pads}}))


def quests(I, rows):
    npcs = {}
    for nid, name in QUEST_NPC.items():
        x, y, z, facing = I.mark("stages")[nid]
        x, y, z = x + 0.5, float(y), z + 0.5
        I.stands("npc " + nid, x, y, z)
        npcs[nid] = {"world": WORLD, "x": x, "y": y, "z": z, "yaw": YAW[facing], "pitch": 0.0}
        rows.append(("npc", nid, "%g %g %g" % (x, y, z), "faces %s (yaw %g)" % (facing, YAW[facing]),
                     "%s (npcs.yml; the name and skin change in the Java round)" % name))
    head = ["AetherionQuests npcs.yml: the Foraging cast that Quests seats. A deep patch: x, y, z, yaw, pitch change;",
            "name, quest, dialog and service stay (the Canopy Clerk becomes Hollis Frost in the Java round: name, skin,",
            "dialog lines). The ten placeholder NPCs of editor-npcs.yml on the old isle (mod_*) are removed there."]
    return "\n".join("# " + h for h in head) + "\n" + "\n".join(emit({"npcs": npcs}))


# ================================================================================================ pet habitats
def disk_cover(mask, most=60, least=10, reach=2.0, goal=0.97, cap=48):
    """Disks (x, z, r in frame cells) that cover a forest: each the largest disk still inside it (by the distance to
    its edge) plus `reach`, on the cell least covered so far, until `goal` of the forest is covered."""
    dist = ndimage.distance_transform_edt(mask)
    ZI, XI = np.mgrid[0:mask.shape[0], 0:mask.shape[1]]
    covered = np.zeros_like(mask)
    disks = []
    total = mask.sum()
    while covered[mask].sum() < goal * total and len(disks) < cap:
        score = np.where(mask & ~covered, dist, -1)
        iz, ix = np.unravel_index(np.argmax(score), score.shape)
        r = float(min(most, max(least, dist[iz, ix] + reach)))
        disk = (ZI - iz) ** 2 + (XI - ix) ** 2 <= r * r
        covered |= disk
        disks.append((ix, iz, r))
    return disks, covered[mask].sum() / float(total)


def habitats(I, rows):
    forest = I.f["forest"]
    zones = {}
    for key, spec in P.FORESTS.items():
        if spec["habitat"] == "any":
            rows.append(("habitat", key, "not painted", "ANY", "%s: everyday pets from the surface (strict area, "
                         "no zone = ANY; the live pets have no desert kind)" % spec["name"]))
            continue
        disks, share = disk_cover(forest == spec["code"])
        for i, (ix, iz, r) in enumerate(disks):
            x, z = ix + P.X0, iz + P.Z0
            y = int(I.f["H"][iz, ix]) + 1
            k = str(uuid.uuid5(NS, "habitat/%s/%d" % (key, i)))
            zones[k] = {"#": "%s %d: %s" % (spec["name"], i + 1, spec["habitat"]), "habitat": spec["habitat"],
                        "world": WORLD, "x": x + 0.5, "y": float(y), "z": z + 0.5, "radius": int(round(r))}
        rows.append(("habitat", key, "%d disks" % len(disks), spec["habitat"].upper(),
                     "%s: %.0f %% of its ground painted" % (spec["name"], share * 100)))
    # the strict areas: circles that hold every column of the isle and stay off the main island
    low, high = I.columns()
    landm = high > -999
    zz, xx = np.nonzero(landm)
    pts = np.stack([xx + P.X0 + 0.5, zz + P.Z0 + 0.5], axis=1)
    left = np.ones(len(pts), bool)
    strict = {}
    cand = [(cx, cz) for cx in range(560, 1080, 16) for cz in range(-528, 40, 16)]
    while left.any():
        best = None
        for cx, cz in cand:
            r = min(176.0, cx - MAIN_EDGE_X)
            inside = ((pts[:, 0] - cx) ** 2 + (pts[:, 1] - cz) ** 2 <= r * r) & left
            n = int(inside.sum())
            if best is None or n > best[0]:
                best = (n, cx, cz, r, inside)
        n, cx, cz, r, inside = best
        if n == 0:
            I.bad.append("strict areas: %d columns no circle holds" % int(left.sum()))
            break
        left &= ~inside
        strict["forage_%d" % (len(strict) + 1)] = {"world": WORLD, "x": float(cx), "z": float(cz), "radius": float(r)}
        rows.append(("strict area", "forage_%d" % len(strict), "%d %d" % (cx, cz), "r %d" % r, "%d columns" % n))
    head = ["AetherionItems pet-habitats.yml on mmo-r: the Foraging Isle's part, ADDED to the main island's (its",
            "strict areas main_* and zones stay). Inside a strict area everyday pets come only from a painted zone,",
            "where zones overlap the smaller wins; unpainted ground in a strict area is ANY (Sunscar Mesa).",
            "Each forest is covered by disks that stay inside it (by the distance to its edge) and reach 2 past it.",
            "Zone keys are fixed UUIDs (uuid5 of the forest and the disk's number). No strict circle reaches west of",
            "x %d (the main island's own areas end there). Written by places.py." % MAIN_EDGE_X]
    return "\n".join("# " + h for h in head) + "\n" + "\n".join(emit({"strict-areas": strict, "zones": zones})), \
        zones, strict


# ================================================================================================ the picture
def overview(I, cfg, zones, strict, lm_rows):
    S = 2
    forest = I.f["forest"]
    use = I.f["use"]
    H = I.f["H"].astype(np.float32)
    low, high = I.columns()
    img = np.zeros((P.SZ, P.SX, 3), np.float32)
    for c, rgb in COLORS.items():
        img[forest == c] = rgb
    shade = np.clip(0.55 + (H - 80.0) / 220.0, 0.4, 1.0)
    img *= shade[..., None]
    img[high == -999] = (16, 16, 20)
    img[np.isin(use, (1, 2, 3, 4))] = (226, 214, 180)
    img[use == 11] = (250, 240, 160)
    img[I.f["water"] > 0] = (70, 130, 200)
    im = Image.fromarray(img.astype(np.uint8)).resize((P.SX * S, P.SZ * S), Image.NEAREST)
    dr = ImageDraw.Draw(im)

    def px(x, z):
        return ((x - P.X0) * S, (z - P.Z0) * S)
    for k, zdef in zones.items():
        x, z, r = zdef["x"], zdef["z"], zdef["radius"]
        dr.ellipse([px(x - r, z - r), px(x + r, z + r)], outline=(255, 255, 255, 90))
    for k, s in strict.items():
        x, z, r = s["x"], s["z"], s["radius"]
        dr.ellipse([px(x - r, z - r), px(x + r, z + r)], outline=(255, 80, 80))
    for kind, lid, at, box, name in lm_rows:
        if kind != "landmark":
            continue
        b = [int(v) for v in box.replace("box ", "").replace("..", "").split()]
        dr.rectangle([px(b[0], b[2]), px(b[3] + 1, b[5] + 1)], outline=(255, 220, 60))
        dr.text(px(b[0], b[2] - 6), name.split(" (")[0], fill=(255, 255, 255))
    for v in I.mark("vents"):
        x, z = v["x"], v["z"]
        dr.ellipse([px(x - 3, z - 3), px(x + 3, z + 3)], fill=(120, 220, 255))
    for role, (x, y, z, _) in I.mark("stages").items():
        dr.ellipse([px(x - 2, z - 2), px(x + 2, z + 2)], fill=(255, 60, 200))
    im.save(os.path.join(cfg, "places.png"))


# ================================================================================================ places.md
def markdown(rows):
    out = ["# The new Foraging Isle's places", "",
           "Written by `AetherionForaging/tools/isle/places.py` from the built isle; the files beside this one hold",
           "the same numbers in each plugin's own format. A y is where feet stand unless the line says block.", ""]
    kinds = []
    for r in rows:
        if r[0] not in kinds:
            kinds.append(r[0])
    for kind in kinds:
        out += ["## " + kind, "", "| id | at | | |", "|---|---|---|---|"]
        out += ["| %s | %s | %s | %s |" % (r[1], r[2], r[3], r[4]) for r in rows if r[0] == kind]
        out.append("")
    return "\n".join(out)


def build(out_dir, cfg=OUT):
    I = Isle(out_dir)
    os.makedirs(cfg, exist_ok=True)
    rows = []
    write(os.path.join(cfg, "forage-isle.yml"), forage_isle(I, rows))
    write(os.path.join(cfg, "foraging-config.patch.yml"), foraging_config(I, rows))
    district_grid(I, rows, cfg)
    write(os.path.join(cfg, "hub-config.patch.yml"), hub_config(I, rows))
    write(os.path.join(cfg, "quests-npcs.patch.yml"), quests(I, rows))
    text, zones, strict = habitats(I, rows)
    write(os.path.join(cfg, "items-pet-habitats.patch.yml"), text)
    overview(I, cfg, zones, strict, rows)
    write(os.path.join(cfg, "places.md"), markdown(rows))
    print("places: %d lines in %s" % (len(rows), os.path.relpath(cfg, REPO)))
    for b in I.bad:
        print("  BAD  " + b)
    print("places: %s" % ("0 bad" if not I.bad else "%d bad" % len(I.bad)))
    return not I.bad


if __name__ == "__main__":
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    ok = build(os.path.abspath(sys.argv[1]), sys.argv[2] if len(sys.argv) > 2 else OUT)
    sys.exit(0 if ok else 1)
