"""<world folder>/island.json: what the main island tells the plugins beside its blocks and props (round islewalk,
2026-12-18). isle.py writes it into the out dir; export.py puts it on the stage, graft.py into the world folder
(replaced whole, like scenes.json: it is the main island's alone), delta.py carries it along.

  {"version": 1,
   "boards": [{"id", "name", "pool", "at": [x, y, z], "yaw", "w", "h"}]               AetherionQuests: the jobs board
   "casino": [{"id", "kind": "slots" | "roulette", "cell": [x, y, z], "facing"}]     AetherionItems: Vince's machines
   "fauna":  [{"id", "kind", "count", "at": [x, y, z], "radius", "variant", "baby"}] AetherionItems: the herds
   "chests": [{"id", "cell": [x, y, z], "kind", "facing"}]}                           AetherionQuests: hidden chests

World coordinates throughout. A board's "at" is the middle of its face, "yaw" the way the face looks (the game's yaw:
0 south, 90 west, 180 north, -90 east), "w" and "h" the face's width and height in blocks. A cell is a block. A
herd's "at" is the middle of its home where the animals' feet stand, "radius" how far they may go from it, "kind" a
Bukkit EntityType name, "variant" the kind's own variant (sheep colour, cat type, fox type ...) or null for the
game's own pick, "baby" how many of the count are young. A chest's cell holds a barrier the generator reserved
(ExploreChestService.seed puts the chest on it: barrier, prop and label), "facing" the way the chest looks: toward
whoever comes to it. A plugin that finds no file, or no section, has nothing to do; unknown keys are ignored.
"""
import json
import math
import os

import kit

VERSION = 1
FACINGS = ("north", "south", "east", "west")
CHEST_KINDS = ("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC")
CASINO_KINDS = ("slots", "roulette")
# the herds' kinds (Bukkit EntityType names) and the variants each knows (1.21.1); no camel, ever (Robb, 2026-12-18:
# "ICH WILL KEIN KAMEL SEHEN")
FAUNA = {
    "CHICKEN": (), "COW": (), "PIG": (), "MOOSHROOM": ("RED", "BROWN"), "DONKEY": (), "TURTLE": (),
    "SHEEP": ("WHITE", "LIGHT_GRAY", "GRAY", "BLACK", "BROWN"),
    "CAT": ("TABBY", "BLACK", "RED", "SIAMESE", "BRITISH_SHORTHAIR", "CALICO", "PERSIAN", "RAGDOLL", "WHITE",
            "JELLIE", "ALL_BLACK"),
    "FOX": ("RED", "SNOW"),
    "RABBIT": ("BROWN", "WHITE", "BLACK", "BLACK_AND_WHITE", "GOLD", "SALT_AND_PEPPER"),
    "FROG": ("TEMPERATE", "WARM", "COLD"),
    "HORSE": ("WHITE", "CREAMY", "CHESTNUT", "BROWN", "BLACK", "GRAY", "DARK_BROWN"),
    "PARROT": ("RED", "BLUE", "GREEN", "CYAN", "GRAY"),
}
NEVER = {"CAMEL"}
# the boards: where a board model's face is (its middle, in blocks from the display's middle in the model's own
# frame: x across, y up, z out of the face), and the face's size at scale 1 (main_props.notice_board: the boarded
# panel x -4.6..20.6, y 8..24, the notes pinned on at z 9)
BOARDS = {"notice_board": dict(face=(0.0, 0.5, 0.0625), w=1.575, h=1.0)}


def _yaw_dir(yaw):
    a = math.radians(yaw)
    return -math.sin(a), math.cos(a)


def boards(w):
    out = []
    for p in getattr(w, "props", []):
        spec = BOARDS.get(p.get("kind"))
        if spec is None:
            continue
        s = float(p.get("scale", 1.0))
        fx, fz = _yaw_dir(p["yaw"])
        rx, rz = -fz, fx                                                # the model's +x, as the world sees it
        ox, oy, oz = spec["face"]
        x = p["x"] + (rx * ox + fx * oz) * s
        z = p["z"] + (rz * ox + fz * oz) * s
        y = p["y"] + p.get("lift", 0.0) + oy * s
        town = kit.district(int(math.floor(p["x"])), int(math.floor(p["z"]))) or "Island"
        bid = "".join(ch if ch.isalnum() else "_" for ch in town.lower()).strip("_")
        n, k = bid, 2
        while any(b["id"] == n for b in out):
            n, k = "%s_%d" % (bid, k), k + 1
        out.append({"id": n, "name": "%s Notice Board" % town, "pool": bid,
                    "at": [round(x, 4), round(y, 4), round(z, 4)], "yaw": round(float(p["yaw"]), 2),
                    "w": round(spec["w"] * s, 3), "h": round(spec["h"] * s, 3)})
    return out


def compose(w):
    """The file's content from the built world: the boards from the props, the rest from the marks the island's
    makers left (casino: civic.py, fauna: fauna.py, chests: hidden.py)."""
    def rows(key):
        return [dict(r) for r in w.marks.get(key, []) if isinstance(r, dict)]
    doc = {"version": VERSION, "boards": boards(w), "casino": [], "fauna": [], "chests": []}
    for r in rows("casino"):
        doc["casino"].append({"id": r["id"], "kind": r["kind"], "cell": [int(v) for v in r["cell"]],
                              "facing": r["facing"]})
    for r in rows("fauna"):
        doc["fauna"].append({"id": r["id"], "kind": r["kind"], "count": int(r["count"]),
                             "at": [round(float(v), 2) for v in r["at"]], "radius": round(float(r["radius"]), 1),
                             "variant": r.get("variant"), "baby": int(r.get("baby", 0))})
    for r in rows("chests"):
        doc["chests"].append({"id": r["id"], "cell": [int(v) for v in r["cell"]], "kind": r["kind"],
                              "facing": r["facing"]})
    return doc


def problems(doc):
    """What is wrong with the file on its own (check.py adds what the blocks say)."""
    bad = []
    if doc.get("version") != VERSION:
        bad.append("version %r" % doc.get("version"))
    for sec in ("boards", "casino", "fauna", "chests"):
        ids = [r.get("id") for r in doc.get(sec, [])]
        dup = sorted(set(i for i in ids if ids.count(i) > 1))
        if dup or not all(isinstance(i, str) and i for i in ids):
            bad.append("%s: ids not unique or empty (%s)" % (sec, ", ".join(map(str, dup))))
    for r in doc.get("casino", []):
        if r["kind"] not in CASINO_KINDS or r["facing"] not in FACINGS:
            bad.append("casino %s: kind %s facing %s" % (r["id"], r["kind"], r["facing"]))
    for r in doc.get("fauna", []):
        if r["kind"] in NEVER or r["kind"] not in FAUNA:
            bad.append("fauna %s: kind %s" % (r["id"], r["kind"]))
        elif r.get("variant") is not None and r["variant"] not in FAUNA[r["kind"]]:
            bad.append("fauna %s: %s has no variant %s" % (r["id"], r["kind"], r["variant"]))
        if not (1 <= r["count"] <= 5) or not (0 <= r.get("baby", 0) < r["count"] or r["count"] == 0):
            bad.append("fauna %s: count %d, baby %d" % (r["id"], r["count"], r.get("baby", 0)))
        if not (1.5 <= r["radius"] <= 16):
            bad.append("fauna %s: radius %.1f" % (r["id"], r["radius"]))
    for r in doc.get("chests", []):
        if r["kind"] not in CHEST_KINDS or r["facing"] not in FACINGS:
            bad.append("chest %s: kind %s facing %s" % (r["id"], r["kind"], r["facing"]))
    for r in doc.get("boards", []):
        if not (0.5 <= r["w"] <= 4 and 0.5 <= r["h"] <= 4):
            bad.append("board %s: %.2f x %.2f" % (r["id"], r["w"], r["h"]))
    return bad


def summary(doc):
    animals = sum(r["count"] for r in doc["fauna"])
    kinds = {}
    for r in doc["chests"]:
        kinds[r["kind"]] = kinds.get(r["kind"], 0) + 1
    return ("island.json: %d board%s, %d casino machine%s (%s), %d herds (%d animals), %d hidden chests (%s)"
            % (len(doc["boards"]), "" if len(doc["boards"]) == 1 else "s", len(doc["casino"]),
               "" if len(doc["casino"]) == 1 else "s",
               ", ".join("%s %d" % (k, sum(1 for r in doc["casino"] if r["kind"] == k)) for k in CASINO_KINDS),
               len(doc["fauna"]), animals, len(doc["chests"]),
               ", ".join("%s %d" % (k.lower(), kinds[k]) for k in CHEST_KINDS if k in kinds) or "none"))


def write(w, out, log=print):
    doc = compose(w)
    bad = problems(doc)
    for b in bad:
        log("island.json: " + b)
    with open(os.path.join(out, "island.json"), "w", encoding="utf-8") as fh:
        json.dump(doc, fh, indent=1)
    log(summary(doc))
    return doc
