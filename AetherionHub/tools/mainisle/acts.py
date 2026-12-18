"""What the island's people act on (round islewalk, 2026-12-18): every work of the life plan names the thing it is done
at, and a post's work is only kept where that thing stands in front of the post, within the reach of the arms.

Robb, 2026-12-18, after his walk: "genau so, darf der ablauf eines npc's nich random stattfinden. bsp laufen sie
aktuell zwar rum, stehen aber manchmal einfach irgendwo, machen random irgendwo ne handlung, dann gehts weiter, etc.
wenn sie schon ne handlung machen, dann soll auch dort die aktion, position und alles sinn machen."

So a ledger is written on a desk, a counter, a table or a crate stack; a net is mended at the net rack or in a boat;
the hammer falls on an anvil, a bench or the hull on the stocks; fish are gutted on a table; the spyglass is raised
only where the view is open; the bell is rung under the open sky; nobody eats standing in the middle of a street (a
seat, a table, a counter, a stall); a chat needs somebody to chat with. "look" (stands and looks about) needs
nothing: it is what a person does at a place with no work.

life.py asks `Things.fit(post)` while it writes the plan (acts with nothing to act on go, a post left with none looks
about) and check.py's `life_acts` asks `misfits(plan)` of the plan it ships (a post whose work has nothing to act on
fails the build). Read from the built island: its blocks (the dump), its props (props.json: interiors, benches,
racks, stalls, wells ...), the notes the districts left (isle.json) and its marks.
"""
import json
import math
import os

# ------------------------------------------------------------------------------------------- what each work needs
# Any one of the things named is enough. Specials: "any" (nothing needed), "aux" (the carrying works' second point),
# "seat" (it sits), "lamp" (the post's own lamp), "sky" (out under the open sky: a square, a gate, a wall walk),
# "floor" (open floor in front to sweep), "view" (a long free line of sight), "water" (open water in front),
# "partner" (another person within a few steps at the same hours), "hull" (the boat on the slip: the slip scene),
# "inn" (an evening in the inn: a mug in hand among the others is what one does there, seated or not), "gate" (the
# watch's own posts at the gate and on the wall: the hand bell calls the hour there, under the gate's roof too).
NEEDS = {
    "ledger": ("desk", "counter", "table", "crates", "seat"),
    "count": ("counter", "table", "desk", "seat"),
    "serve": ("counter",),
    "arrange": ("counter", "table", "shelf"),
    "carry": ("aux",),
    "sack": ("aux",),
    "sweep": ("floor",),
    "hammer": ("anvil", "workbench", "hull", "table"),
    "saw": ("workbench", "logs", "hull"),
    "mend_sail": ("sail", "table"),
    "mend_net": ("net", "boat"),
    "haul_net": ("water", "boat"),
    "gut_fish": ("fishtable", "table", "counter"),
    "fish_line": ("water",),
    "light_lamp": ("lamp",),
    "ring_bell": ("sky", "gate"),
    "announce": ("sky",),
    "feed_hens": ("hens",),
    "spyglass": ("view",),
    "paint": ("easel", "hull"),
    "chop": ("chop", "logs"),
    "weigh": ("scale", "table", "counter"),
    "smoke_bees": ("hive",),
    "forage": ("plants",),
    "eat": ("seat", "table", "counter"),
    "drink": ("seat", "table", "counter", "well", "inn"),
    "chat": ("partner",),
    "music": ("any",),
    "read": ("notice", "shelf", "desk", "seat", "table"),
    "sharpen": ("grindstone", "anvil", "workbench"),
    "polish": ("counter", "table", "shelf"),
    "look": ("any",),
    "draw": ("well", "water"),
    "drill": ("drill", "sky"),
    # round islewalk: the lines man at the cog's berth, the shipwrights at the slip
    "make_fast": ("mooring",),
    "caulk": ("hull", "boat"),
    "adze": ("hull", "logs", "workbench"),
    "plane": ("hull", "workbench", "logs"),
    "bore": ("hull", "workbench"),
    "tar": ("hull",),
}
CALM = ("look",)                    # what a post whose works all went does instead

# How far in front of the post a thing may stand (blocks from the post's middle along its facing)
REACH = {"water": 4.5, "view": 40.0, "hens": 5.0, "floor": 2.5, "mooring": 3.0, "well": 2.6, "notice": 2.6}
REACH_ARMS = 2.3

# ------------------------------------------------------------------------------------------- the things
# props.json kinds (prefix match on the kind) to what they are
KINDS = [
    ("in_counter", "counter"), ("in_bar", "counter"), ("in_stall", "counter"), ("stall_", "counter"),
    ("in_wares_", "shelf"), ("ware_", "counter"), ("in_kitchen", "counter"), ("ale_table", "table"),
    ("in_table", "table"), ("in_long_table", "table"), ("in_round_table", "table"), ("in_card_table", "table"),
    ("in_study_table", "desk"), ("in_clerk_desk", "desk"), ("in_lectern", "desk"), ("table_work", "workbench"),
    ("table_sort", "table"), ("table_fish", "fishtable"), ("in_workbench", "workbench"), ("in_forge", "anvil"),
    ("in_smith_rack", "anvil"), ("in_bookcase", "shelf"), ("book_stack", "shelf"), ("in_cabinet", "shelf"),
    ("in_dresser", "shelf"), ("in_cargo", "crates"), ("cargo", "crates"), ("sacks", "crates"), ("barrels", "crates"),
    ("cask", "crates"), ("baskets", "crates"), ("farm_crates", "crates"), ("in_barrel_rack", "crates"),
    ("in_flour", "crates"), ("in_strongbox", "crates"), ("hand_cart", "crates"), ("in_hand_cart", "crates"),
    ("sling_load", "crates"), ("cart_load", "crates"),
    ("timber_stack", "logs"), ("wood_pile", "logs"), ("in_lumber", "logs"), ("log_carriage", "logs"),
    ("wagon_timber", "logs"), ("sawdust_heap", "logs"), ("chopping_block", "chop"),
    ("net_rack", "net"), ("in_nets", "net"), ("net_poles", "net"), ("fish_rack", "net"), ("eel_trap", "net"),
    ("in_smoke_rack", "fishtable"), ("boat_moored", "boat"), ("oar_rack", "boat"),
    ("grindstone", "grindstone"), ("scale", "scale"), ("tally_post", "scale"), ("bee_skep", "hive"),
    ("farm_trough", "hens"), ("well", "well"), ("notice_board", "notice"), ("board_", "notice"),
    ("world_map", "notice"), ("town_bench", "bench"), ("farm_bench", "bench"), ("harbour_bench", "bench"),
    ("stone_bench", "bench"), ("mine_bench", "bench"), ("dummy", "drill"), ("weapon_rack", "drill"),
    ("lances", "drill"), ("bollard", "mooring"), ("rope_stake", "mooring"), ("rope_coil", "mooring"),
    ("telescope", "view"), ("in_hearth", "hearth"), ("brazier", "hearth"),
]
# the outdoor props carry no footprint: about this far round their middle
RADIUS = {"well": 1.6, "stall_": 1.6, "boat_moored": 2.2, "hand_cart": 1.2, "wagon": 1.8, "cart": 1.2,
          "timber_stack": 1.4, "wood_pile": 1.2, "net_rack": 1.3, "fish_rack": 1.3, "table_fish": 1.2,
          "table_work": 1.2, "table_sort": 1.2, "town_bench": 1.1, "farm_bench": 1.1, "harbour_bench": 1.1}
# the districts' notes (isle.json) to what they are
NOTES = {
    "netrack": "net", "fishrack": "net", "eeltraps": "net", "netpoles": "net", "mooredboat": "boat",
    "beachedboat": "hull", "trestleboat": "hull", "oarrack": "boat", "workbench": "workbench",
    "cooperwork": "workbench", "bootbench": "workbench", "longclock": "workbench", "assaybench": "table",
    "sorttable": "table", "cribtable": "table", "aletable": "table", "dressform": "table", "fishtable": "fishtable",
    "choppingblock": "chop", "axeblock": "chop", "woodpile": "logs", "timberstack": "logs", "sawdust": "logs",
    "logcarriage": "logs", "sawframe": "logs", "pitsaw": "logs", "timberwagon": "logs", "grindstone": "grindstone",
    "scale": "scale", "tallypost": "scale", "hive": "hive", "coop": "hens", "trough": "hens", "nest": "hens",
    "easel": "easel", "paintbox": "easel", "noticeboard": "notice", "wallmap": "notice", "well": "well",
    "pump": "well", "birdbath": "well", "bench": "bench", "stonebench": "bench", "treebench": "bench",
    "stall": "counter", "jewelcase": "counter", "case": "counter", "meatrack": "counter", "breadwares": "counter",
    "brinewares": "counter", "tackwares": "counter", "crates": "crates", "crate": "crates", "sacks": "crates",
    "barrels": "crates", "baskets": "crates", "cargo": "crates", "cask": "crates", "handcart": "crates",
    "mushroombaskets": "crates", "sailspread": "sail", "bollard": "mooring", "ropecoil": "mooring",
    "ropestake": "mooring", "anchor": "mooring", "ropejack": "mooring", "spyglass": "view", "theodolite": "view",
    "dummy": "drill", "weaponrack": "drill", "armsrack": "drill", "lances": "drill", "firepit": "hearth",
    "brazier": "hearth", "bookstack": "shelf",
}
MARKS = {"fountain": "well", "notice_board": "notice", "forge_anvil": "anvil", "market_cross": "monument",
         "belvedere": "view", "vista_harbour": "view"}
# blocks (base names, prefix or suffix match) to what they are
BLOCKS = [
    ("anvil", "anvil"), ("chipped_anvil", "anvil"), ("damaged_anvil", "anvil"), ("smithing_table", "anvil"),
    ("crafting_table", "workbench"), ("fletching_table", "workbench"), ("cartography_table", "desk"),
    ("loom", "workbench"), ("stonecutter", "workbench"), ("grindstone", "grindstone"), ("lectern", "desk"),
    ("barrel", "crates"), ("chest", "crates"), ("hay_block", "crates"), ("composter", "crates"),
    ("cauldron", "well"), ("water_cauldron", "well"), ("beehive", "hive"), ("bee_nest", "hive"),
    ("bookshelf", "shelf"), ("chiseled_bookshelf", "shelf"), ("bell", "sky_bell"),
]
PLANTS = ("mushroom", "fern", "short_grass", "tall_grass", "flower", "bush", "berry", "moss_carpet", "dandelion",
          "poppy", "tulip", "orchid", "allium", "azure", "daisy", "cornflower", "lily", "peony", "rose", "lilac")


def _cats_of_kind(kind):
    out = set()
    for pre, cat in KINDS:
        if kind == pre or kind.startswith(pre):
            out.add(cat)
    return out


def _radius(kind):
    for pre, r in RADIUS.items():
        if kind == pre or kind.startswith(pre):
            return r
    return 0.8


class Things:
    """The island's things by cell: cats[(x, z)] = [(cat, y lo, y hi)]."""

    def __init__(self, d, props, notes, marks):
        self.d = d
        self.cells = {}
        for p in props:
            cats = _cats_of_kind(p.get("kind", ""))
            if not cats:
                continue
            y = int(math.floor(p.get("y", 0)))
            cells = p.get("cells")
            if not cells:
                r = _radius(p["kind"])
                cx, cz = p["x"], p["z"]
                cells = [(x, z) for x in range(int(math.floor(cx - r)), int(math.floor(cx + r)) + 1)
                         for z in range(int(math.floor(cz - r)), int(math.floor(cz + r)) + 1)
                         if math.hypot(x + 0.5 - cx, z + 0.5 - cz) <= r + 0.35]
            for c in cells:
                for cat in cats:
                    self.cells.setdefault((int(c[0]), int(c[1])), []).append((cat, y - 1, y + 2))
        for n in notes:
            cat = NOTES.get(n.get("key"))
            if cat:
                self.cells.setdefault((int(n["x"]), int(n["z"])), []).append((cat, int(n["y"]) - 2, int(n["y"]) + 2))
        for name, m in (marks or {}).items():
            cat = MARKS.get(name)
            if cat and isinstance(m, (list, tuple)) and len(m) >= 3 and isinstance(m[0], (int, float)):
                x, y, z = (int(math.floor(v)) for v in m[:3])
                for dx in range(-1, 2):
                    for dz in range(-1, 2):
                        self.cells.setdefault((x + dx, z + dz), []).append((cat, y - 2, y + 3))

    @classmethod
    def of_build(cls, d, out_dir=None):
        """From a built island's folder (isle.py's out dir: dump, isle.json, props.json)."""
        out_dir = out_dir or d.out
        props = []
        path = os.path.join(out_dir, "props.json")
        if os.path.isfile(path):
            with open(path, encoding="utf-8") as fh:
                props = json.load(fh).get("props", [])
        return cls(d, props, d.isle.get("notes", []), d.isle.get("marks", {}))

    # ---------------------------------------------------------------- what stands in front
    def front(self, at, yaw, reach=REACH_ARMS):
        """The cells in front of a body standing at `at` facing `yaw`: a cone a little wider than the body, out to
        `reach` blocks (its own cell not counted)."""
        r = math.radians(yaw)
        fx, fz = -math.sin(r), math.cos(r)
        sx, sz = fz, -fx
        own = (int(math.floor(at[0])), int(math.floor(at[2])))
        out = []
        seen = set()
        k = 0.55
        while k <= reach + 1e-6:
            half = 0.35 + 0.3 * k
            s = -half
            while s <= half + 1e-6:
                c = (int(math.floor(at[0] + fx * k + sx * s)), int(math.floor(at[2] + fz * k + sz * s)))
                if c != own and c not in seen:
                    seen.add(c)
                    out.append((k, c))
                s += 0.25
            k += 0.25
        return out

    def around(self, post):
        """What the post's body has in front of it (and what it is: seated, with a lamp, under the sky ...)."""
        at, yaw = post["at"], post.get("yaw", 0.0)
        fy = int(math.floor(at[1] + 0.01))
        cats = {"any"}
        if post.get("pose") == "sit" or post.get("seat"):
            cats.add("seat")
        if post.get("lamp"):
            cats.add("lamp")
        if post.get("aux"):
            cats.add("aux")
        by = str(post.get("by", ""))
        if post.get("scene") == "slip" or by.startswith("slip/"):
            cats.add("hull")                                  # the boat on the stocks (the slip scene's display)
        if by == "cog/lines":
            cats.add("mooring")                               # the cog's lines come to him at her berth
        if by.startswith("cog/"):
            cats.add("crates")                                # her cargo on the quay (the harbourmaster's tally)
        if post.get("ride"):
            cats.update(("boat", "water"))
        if by == "inn":
            cats.add("inn")
        if by == "gate" or post.get("kind") == "watch":
            cats.add("gate")
        reach = max(REACH.values())
        for k, (x, z) in self.front(at, yaw, reach):
            for cat, lo, hi in self.cells.get((x, z), ()):
                if lo <= fy <= hi and k <= REACH.get(cat, REACH_ARMS):
                    cats.add(cat)
            if k <= REACH_ARMS:
                for y in (fy - 1, fy, fy + 1):
                    name = self.d.name(x, y, z)
                    for pre, cat in BLOCKS:
                        if name == pre:
                            cats.add("sky" if cat == "sky_bell" else cat)
                    if y >= fy and any(p in name for p in PLANTS):
                        cats.add("plants")
                # a waist-high top in front (a counter or a table of blocks): solid at the feet, free above
                if not self.d.free(x, fy, z) and self.d.free(x, fy + 1, z) and not _floorish(self.d.name(x, fy, z)):
                    cats.add("counter_block")
            if k <= REACH["water"] and any(self.d.name(x, y, z) == "water" for y in (fy - 2, fy - 1, fy)):
                cats.add("water")
        sky = self._sky(at)
        if "counter_block" in cats and not sky:
            # a waist-high top of blocks is a counter or a table under a roof; out under the open sky it is a wall, a
            # parapet, a fountain's rim (round islewalk: no work in the street): a stall or an outdoor table is a prop
            cats.update(("counter", "table"))
        if sky:
            cats.add("sky")
        if self._floor(at, yaw):
            cats.add("floor")
        if self._view(at, yaw):
            cats.add("view")
        return cats

    def _sky(self, at):
        x, y, z = int(math.floor(at[0])), int(math.floor(at[1] + 0.01)), int(math.floor(at[2]))
        return all(self.d.free(x, yy, z) for yy in range(y + 2, y + 24))

    def _floor(self, at, yaw):
        r = math.radians(yaw)
        fy = int(math.floor(at[1] + 0.01))
        for k in (1.0, 2.0):
            x = int(math.floor(at[0] - math.sin(r) * k))
            z = int(math.floor(at[2] + math.cos(r) * k))
            if not (self.d.free(x, fy, z) and self.d.free(x, fy + 1, z) and not self.d.free(x, fy - 1, z)):
                return False
        return True

    def _view(self, at, yaw, need=24):
        """A long free line of sight at eye height straight ahead (the sea, a valley): spyglass work."""
        r = math.radians(yaw)
        ey = int(math.floor(at[1] + 1.6))
        for k in range(2, need + 1):
            x = int(math.floor(at[0] - math.sin(r) * k))
            z = int(math.floor(at[2] + math.cos(r) * k))
            if not (self.d.free(x, ey, z) and self.d.free(x, ey + 1, z)):
                return False
        return True

    # ---------------------------------------------------------------- the rule
    @staticmethod
    def needs(act):
        return NEEDS.get(act, ("any",))

    def fits(self, act, cats):
        return any(n in cats for n in self.needs(act))

    def turn_to(self, post, acts, radius=2.4):
        """A work facing toward a thing beside or behind the post (within `radius` blocks) at which some of `acts` are
        done: (yaw, the acts done facing it) or None; the nearest such thing wins. A sitter, a sleeper and a rider keep
        the way their seat faces."""
        if post.get("pose") in ("sit", "sleep") or post.get("seat") or post.get("ride"):
            return None
        at = post["at"]
        fy = int(math.floor(at[1] + 0.01))
        cx, cz = at[0], at[2]
        bx, bz = int(math.floor(cx)), int(math.floor(cz))
        r = int(math.ceil(radius))
        cand = []
        for dx in range(-r, r + 1):
            for dz in range(-r, r + 1):
                if (dx, dz) == (0, 0):
                    continue
                x, z = bx + dx, bz + dz
                dist = math.hypot(x + 0.5 - cx, z + 0.5 - cz)
                if dist > radius:
                    continue
                cats = {cat for cat, lo, hi in self.cells.get((x, z), ()) if lo <= fy <= hi}
                for y in (fy - 1, fy, fy + 1):
                    name = self.d.name(x, y, z)
                    cats.update(cat for pre, cat in BLOCKS if name == pre)
                if not self.d.free(x, fy, z) and self.d.free(x, fy + 1, z) and not _floorish(self.d.name(x, fy, z)) \
                        and not self._sky(at):
                    cats.update(("counter", "table"))
                if any(self.fits(a, cats) for a in acts):
                    cand.append((dist, x, z))
        for dist, x, z in sorted(cand):
            yaw = math.degrees(math.atan2(-(x + 0.5 - cx), (z + 0.5 - cz)))
            cats = self.around(dict(post, yaw=yaw))
            got = [a for a in acts if self.fits(a, cats)]
            if got:
                return yaw, got
        return None

    def spots(self, post, acts, ok, radius=5.0):
        """Work spots a few steps off the post (round islewalk: the fishmonger's table behind her stage, the
        shipwright's bench three steps off): standable cells within `radius` blocks from which some of `acts` have
        their thing right in front, within arms' reach. `ok(x, fy, z)` says a body may stand in the cell (the floor,
        no prop). [(dist, (x, y, z), yaw, the acts done there)], nearest first; the walk there is life.py's to find."""
        if post.get("pose") in ("sit", "sleep") or post.get("seat") or post.get("ride"):
            return []
        at = post["at"]
        fy = int(math.floor(at[1] + 0.01))
        bx, bz = int(math.floor(at[0])), int(math.floor(at[2]))
        r = int(math.ceil(radius))
        out = []
        for dx in range(-r, r + 1):
            for dz in range(-r, r + 1):
                x, z = bx + dx, bz + dz
                dist = math.hypot(x + 0.5 - at[0], z + 0.5 - at[2])
                if dist < 0.9 or dist > radius or not ok(x, fy, z):
                    continue
                spot = [x + 0.5, at[1], z + 0.5]
                got = self.turn_to(dict(post, at=spot, yaw=0.0), acts, radius=1.6)
                if got is not None:
                    out.append((dist, spot, got[0], got[1]))
        return sorted(out, key=lambda c: (c[0], c[1]))

    def fit(self, post, partner=None):
        """(kept acts, dropped acts) of a post; `partner` (bool) says whether somebody else stands near at its hours
        (None: not known yet, a chat is kept for the plan's second pass)."""
        cats = self.around(post)
        if partner:
            cats.add("partner")
        keep, drop = [], []
        for act in post.get("acts", []):
            if act == "chat" and partner is None:
                keep.append(act)
            elif self.fits(act, cats):
                keep.append(act)
            else:
                drop.append(act)
        return keep, drop


def _floorish(name):
    """Blocks one stands on or walks through, never a counter top (carpets, paths, rails, snow)."""
    return name.endswith("_carpet") or name in ("dirt_path", "farmland", "snow", "rail", "light", "air")


# ------------------------------------------------------------------------------------------- the whole plan
def hours_of(npc, key):
    """The spans of the day (from, to, wrapping at 24000) in which the NPC is at post `key`."""
    return [(r[0], r[1]) for r in npc.get("hours", []) if key in r[2]]


def _overlap(a, b):
    def parts(span):
        f, t = span
        return [(f, t)] if f < t else [(f, 24000), (0, t)]
    for x in a:
        for y in b:
            for p in parts(x):
                for q in parts(y):
                    if min(p[1], q[1]) - max(p[0], q[0]) > 0:
                        return True
    return False


def partners(plan, near=4.5):
    """{(npc, post): True} where another NPC's post lies within `near` blocks at overlapping hours (LifeWork's chat
    looks for somebody within 4.5 blocks)."""
    spots = []
    for nid, n in plan["npcs"].items():
        for key, p in n["posts"].items():
            spots.append((nid, key, p["at"], hours_of(n, key)))
    out = {}
    for i, (nid, key, at, hrs) in enumerate(spots):
        for oid, okey, oat, ohrs in spots:
            if oid == nid or abs(oat[1] - at[1]) > 2 or math.hypot(oat[0] - at[0], oat[2] - at[2]) > near:
                continue
            if _overlap(hrs, ohrs):
                out[(nid, key)] = True
                break
    return out


def misfits(plan, things):
    """Every work of the plan whose thing is not in front of its post: [(npc, post, act, what it needs)]."""
    mates = partners(plan)
    bad = []
    for nid, n in sorted(plan["npcs"].items()):
        for key, p in sorted(n["posts"].items()):
            cats = things.around(p)
            if mates.get((nid, key)):
                cats.add("partner")
            turned = None
            if p.get("work_yaw") is not None:
                spot = p["work_way"][-1] if p.get("work_way") else p["at"]     # turned on the post, or a few steps off
                turned = things.around(dict(p, at=spot, yaw=p["work_yaw"]))
            for act in p.get("acts", []):
                if act in (p.get("work_acts") or ()) and turned is not None:
                    ok = things.fits(act, turned)
                else:
                    ok = things.fits(act, cats)
                if not ok:
                    bad.append((nid, key, act, "/".join(NEEDS.get(act, ()))))
    return bad
