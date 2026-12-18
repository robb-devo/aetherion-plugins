"""A few animals on the main island, where they belong (round islewalk, 2026-12-18).

Robb, after his walk: "auch gern, einzeln, sinnvoll und NICHT übertrieben, ein PAAR tiere, in der welt verteilt
spawnen lassen. nich einfach alles überall. koordiniert und passend. ICH WILL KEIN KAMEL SEHEN XD"

So: a dozen small herds, one or three animals each, every one where a walker would expect it: hens in a cottage
yard at Clucksworth, sheep on the meadow under the windmill, horses grazing on the King's Mead, a cat at the
smokehouse door, one on the quay by the fish hall, a black one at the library, a fox at the edge of Eastwood, rabbits
in Bloomfield's flowers, frogs at Heronmere's pools, two mooshrooms among the great caps of the Capwood, turtles on
the west spit's sand, parrots in the Greenwell's jungle and the timber yard's donkey. Nothing in the Borderlands, nothing in
Clucksworth's pens (AetherionItems' AnimalPens keeps those), nothing on the roads.

Here each herd's home is found on the built island (a disk of ground its kind walks on, off the roads, by its
anchor) and written to w.marks["fauna"]; islandfile.py puts it into island.json, AetherionItems keeps the animals
there while players are near.
"""
import math

import numpy as np

import land  # noqa: F401  (sets the toolkit path)
import plan as P
import hidden

GRASS = ("grass_block", "dirt", "coarse_dirt", "podzol", "moss_block", "rooted_dirt", "mycelium")
SAND = ("sand", "gravel", "suspicious_sand")
MUD = ("mud", "muddy_mangrove_roots", "mangrove_roots", "clay") + GRASS
TOWN = GRASS + ("cobblestone", "mossy_cobblestone", "stone_bricks", "mossy_stone_bricks", "cracked_stone_bricks",
                "andesite", "polished_andesite", "stone", "gravel", "spruce_planks", "oak_planks", "dark_oak_planks",
                "packed_mud", "mud_bricks", "dirt_path", "smooth_stone", "bricks", "polished_granite", "tuff",
                "cobbled_deepslate", "deepslate_bricks", "deepslate_tiles", "sandstone", "granite", "diorite")
BORDER_DISK = (240.5, 140.5, 192.0)                                     # the mob zone's disk (places.py), and a margin

# (id, kind, count, baby, variant, anchor, search radius, home radius, ground, roads ok)
# anchor: a mark, ("door", role, district) for a building's door, or (x, z)
HERDS = [
    ("cluck_hens", "CHICKEN", 3, 1, None, ("door", "cottage", "Clucksworth"), 12, 3.5, GRASS + ("gravel",), True),
    ("mill_sheep", "SHEEP", 3, 1, "WHITE", "windmill", 30, 6.0, GRASS, False),
    ("kingsmead_horses", "HORSE", 2, 0, "CHESTNUT", (100, -40), 40, 7.0, GRASS, False),
    ("smokehouse_cat", "CAT", 1, 0, "CALICO", ("door", "smokehouse", "Gullrest"), 8, 3.0, TOWN, True),
    ("quay_cat", "CAT", 1, 0, "RED", "fish_hall", 14, 3.0, TOWN, True),
    ("library_cat", "CAT", 1, 0, "BLACK", ("door", "library", "Lullvane"), 8, 2.5, TOWN, True),
    ("eastwood_fox", "FOX", 1, 0, "RED", (268, -232), 40, 6.0, GRASS, False),
    ("bloomfield_rabbits", "RABBIT", 3, 1, "BROWN", (226, -386), 50, 5.0, GRASS, False),
    ("heronmere_frogs", "FROG", 3, 0, "TEMPERATE", "sedge", 24, 4.0, MUD, False),
    ("capwood_mooshrooms", "MOOSHROOM", 2, 0, "RED", "capwood", 24, 5.0, GRASS, False),
    ("spit_turtles", "TURTLE", 2, 0, None, (-50, -452), 40, 4.0, SAND, False),
    ("greenwell_parrots", "PARROT", 2, 0, "RED", "greenwell", 16, 4.0, GRASS + ("mud",), False),
    ("timber_donkey", "DONKEY", 1, 0, None, "timber_yard", 26, 4.0, GRASS + ("gravel", "dirt_path"), False),
]


def _anchor(w, a):
    if isinstance(a, str):
        m = w.marks.get(a)
        return None if m is None else (float(m[0]), float(m[2]))
    if a[0] == "door":
        _d, role, district = a
        for b in getattr(w, "buildings", []):
            if b.get("role") == role and b.get("district") == district and b.get("doors"):
                o = b["doors"][0]["outside"]
                return (o[0] + 0.5, o[2] + 0.5)
        return None
    return (float(a[0]), float(a[1]))


def place(w, g, log=print):
    f = hidden.Finder(w, g, log)
    pens = [(p["x"], p["z"]) for p in w.marks.get("pens", [])]
    chests = [(c["cell"][0], c["cell"][2]) for c in w.marks.get("chests", [])]
    rows, missed = [], []
    for (hid, kind, count, baby, variant, anchor, R, rad, ground, roads_ok) in HERDS:
        a = _anchor(w, anchor)
        if a is None:
            missed.append("%s (no anchor %s)" % (hid, anchor))
            continue
        ax, az = a
        best = None
        for x in range(int(ax - R), int(ax + R) + 1):
            for z in range(int(az - R), int(az + R) + 1):
                d = math.hypot(x + 0.5 - ax, z + 0.5 - az)
                if d > R or (x + z) % 2:
                    continue
                if math.hypot(x - BORDER_DISK[0], z - BORDER_DISK[1]) < BORDER_DISK[2] or hidden.borderlands(x, z) \
                        or hidden.forage(x, z):
                    continue
                if any(math.hypot(x - px, z - pz) < 22 for (px, pz) in pens):
                    continue
                if any(math.hypot(x - cx, z - cz) < rad + 4 for (cx, cz) in chests):
                    continue
                y = f.ground(x, z, natural=True)
                if y is None or w.name(x, y - 1, z) not in ground:
                    continue
                if not roads_ok and f.road(x, z) < rad + 2:
                    continue
                good = total = 0
                for ox in range(-int(rad), int(rad) + 1):
                    for oz in range(-int(rad), int(rad) + 1):
                        if ox * ox + oz * oz > rad * rad:
                            continue
                        total += 1
                        cx, cz = x + ox, z + oz
                        yy = f.ground(cx, cz, natural=True)
                        if yy is None or abs(yy - y) > 1 or w.name(cx, yy - 1, cz) not in ground:
                            continue
                        if not (f.soft(cx, yy, cz) and f.soft(cx, yy + 1, cz)):
                            continue
                        if not roads_ok and f.road(cx, cz) < 1.5:
                            continue
                        good += 1
                share = good / float(max(total, 1))
                if share < 0.7:
                    continue
                score = share * 10.0 - 0.12 * d
                if best is None or score > best[0]:
                    best = (score, x, y, z, share)
        if best is None:
            missed.append("%s (no open %s ground by %s)" % (hid, kind.lower(), anchor))
            continue
        _s, x, y, z, share = best
        rows.append({"id": hid, "kind": kind, "count": count, "at": [x + 0.5, float(y), z + 0.5], "radius": rad,
                     "variant": variant, "baby": baby, "share": round(share, 2)})
    w.marks["fauna"] = rows
    log("fauna: %d herds, %d animals (%s)%s" % (
        len(rows), sum(r["count"] for r in rows), ", ".join("%s %d" % (r["kind"].lower(), r["count"]) for r in rows),
        "; no home: " + "; ".join(missed) if missed else ""))
