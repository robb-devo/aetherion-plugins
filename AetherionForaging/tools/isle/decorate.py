"""The isle's props: the main island's placer with the Foraging Isle's own family.

Every lamp mark and every note of the builders becomes a model of the one resource pack, as on the main island.
The placer, its rules (no prop in an NPC's talk room, none with its foot, post or body on a road, none in a block,
what breaks a rule moves aside by the least that will do) and its report are Fable's (AetherionHub/tools/mainisle/
props.py). This module hands it the isle's own tables, the pieces of AetherionItems/tools/forage_props.py (the
firefly lamps, the split-log bench, the burnt name boards, the signposts' boards, the trade signs, the camps'
things), and the few placements the main island has no case for:

  gatename     the gates' names: a board on the wall over the Ranger's Gate's passage (its foot on the lintel); a
               board hung under the Root Arch's root (down from the note, through the root, to the air under it)
  bridgename   on the rail between two posts (timber), on the parapet's inner face (stone), under the tower's
               cross beam (the Let-Down, the rope bridge)
  liftname, padname, ventsign, forestname   a name on a T-post, on firm ground beside the way
  dryingrack   hung under the bamboo camp's beam, in the middle of the span that holds it
  shrinebell   hung under the shrine's roof
  rootseal     the seal in the mouth of Heartroot Hollow, as wide as the mouth
  firepit      a camp fire with its light at the embers

sites.dress runs it after the forests; check.py's `props` holds the result to the main island's rules.
"""
import json
import math
import os

import land  # noqa: F401  (sets the import path)
import decor
import kit
import plan as P
import props as PR

HERE = os.path.dirname(os.path.abspath(__file__))
MODELS = os.path.normpath(os.path.join(HERE, "..", "..", "..", "AetherionItems", "resourcepack", "assets",
                                       "aetherion", "models", "item", "world"))
DIRS = kit.DIRS
# a snow layer is ground cover as grass is: a thing stands in its cell (the main island has none)
PR.FREE.add("snow")
PR.WEEDS.add("snow")

# ------------------------------------------------------------------------------------------------ the family
# one family for the whole isle: the firefly jars (a staff with its jar on a hook where a post stands, a jar on a
# log slice where it stands low, on a bark bracket on a wall, on its cord under a beam) and the split-log bench
FAMILY = "forage"
PR.TALL[FAMILY] = ("fo_lamp", 1.2, True)          # armed: the jar's hook reaches out over the way
PR.LOW[FAMILY] = "fo_lamp_stand"
PR.WALL[FAMILY] = "fo_lamp_wall"
PR.HANG[FAMILY] = "fo_lamp_hang"
PR.BENCH[FAMILY] = "fo_bench"
decor.SEATS["fo_bench"] = ((-0.47, 0.0), (0.47, 0.0))


def family(g, x, y, z):
    return FAMILY


PR.family = family

# the signposts' boards (board_<model>) and where each place lies: the arms point along the roads that lead there
DEST = {
    "sawyers": ("fo_sawyers", (650, -273)),          # Pell's Sawyers' Clearing, the Lumber Board
    "wayshrine": ("fo_wayshrine", P.WAYSHRINE),
    "rangers_gate": ("fo_gate", (P.GATE_STEPS["rangers_gate"]["x"], P.GATE_STEPS["rangers_gate"]["z"])),
    "vale": ("fo_vale", (590, -214)),                 # back down into Elderwood Vale
    "leap": ("fo_leap", (557, -217)),                 # the return pad by the landing
    "woodwright": ("fo_woodwright", (665, -318)),
    "frost_lodge": ("fo_lodge", (785, -320)),
    "frost_horn": ("fo_horn", (810, -395)),
    "sun_prow": ("fo_prow", (785, -16)),
    "sunscar_road": ("fo_lift", (int(P.LIFT["base"][0]), int(P.LIFT["base"][1]))),
    # the forks' boards (wayside.py)
    "chimney": ("fo_draft", (663, -200)),             # the Gloam Chimney's vent
    "draft": ("fo_draft", (676, -86)),                # the Sunscar Draft's vent
    "ledger": ("fo_ledger", (705, -196)),
    "camp": ("fo_camp", (872, -211)),                 # the bamboo camp
    "stilts": ("fo_stilts", (739, -285)),
    "shrine": ("fo_shrine", (802, -233)),             # the Petal shrine
    "heart": ("fo_heart", (769, -186)),               # the summit, Old Hazel's bower
    "arch": ("fo_arch", (791, -269)),                 # the Root Arch
    "letdown": ("fo_letdown", (876, -299)),           # the Let-Down Bridge
}
PR.DEST.clear()
PR.DEST.update(DEST)

# the trade signs on the houses (sign_<model>)
PR.TRADES.clear()
PR.TRADES.update({"woodwright": "fo_woodwright", "ledger": "fo_ledger", "stilthouse": "fo_stilthouse",
                  "lumber": "fo_lumber"})

# the names (fo_name_<key>; the plate's mount comes from the model: hang, wall, rail or post)
NAME_KEY = {
    "The Ranger's Gate": "rangers_gate", "The Root Arch": "root_arch", "The Let-Down Bridge": "let_down",
    "Crown Bridge": "crown_bridge", "Petal Bridge": "petal_bridge", "Shrine Footbridge": "shrine_footbridge",
    "Chimney Footbridge": "chimney_footbridge", "Spill Bridge": "spill_bridge", "The Ember Lift": "ember_lift",
    "Back to Forager's Leap": "leap", "Sunscar Draft": "sunscar_draft", "Gloam Chimney": "gloam_chimney",
    "Heart Draft": "heart_draft",
}
FOREST_KEY = {"elderwood": "elderwood", "frostpine": "frostpine", "crown": "crown", "sunscar": "sunscar",
              "gloamwood": "gloamwood", "brinefall": "brinefall", "blossom": "blossom", "heart": "old_heart"}
GATE_SCALE = 2.5                                  # a gate's or a rope bridge's name: read from twenty blocks off
POST_SCALE = {"liftname": 1.5, "padname": 1.5, "ventsign": 1.35, "forestname": 1.5}

# the plain cases (Fable's table: model, scale, how, extra)
PR.SIMPLE.update({
    "cot": ("fo_cot", 1.0, "floor", {}),
    "staffstand": ("fo_staff_stand", 1.0, "floor", {}),
    "heartsapling": ("fo_heart_sapling", 1.3, "grid", dict(body=((0, 0, 0), (0, 1, 0)))),
    "ritetable": ("fo_rite_table", 1.1, "floor", dict(body=((0, 0, 0),))),
    "logsledge": ("fo_log_sledge", 1.1, "floor", dict(body=((0, 0, 0), (0, 0, 1)))),
    "lumberboard": ("fo_lumber_board", 1.0, "wall", {}),
    "nets": ("fo_nets", 1.1, "floor", {}),
    "resinpots": ("fo_resin_pots", 1.0, "floor", {}),
    "signalhorn": ("fo_signal_horn", 1.1, "floor", dict(body=((0, 0, 0),))),
    "tappingbench": ("fo_tapping_bench", 1.0, "floor", dict(body=((0, 0, 0),))),
    # the wayside (wayside.py): what foresters leave by a road
    "axestump": ("fo_axe_stump", 1.0, "floor", {}),
    "sawhorse": ("fo_sawhorse", 1.0, "floor", {}),
    "cutlengths": ("fo_cut_lengths", 1.0, "floor", {}),
    "mushroombasket": ("fo_mushroom_basket", 1.0, "floor", {}),
    "cairn": ("fo_trail_cairn", 1.1, "floor", {}),
    "birdbox": ("fo_bird_box", 1.0, "wall", {}),
})
PR.WALL_KEYS.update({"lumberboard", "rootseal", "gatename", "birdbox"})
PR.ROAD_THINGS.update({"gatename"})               # a gate's name hangs over its road, as a bridge's does


_styles = {}


def plate(key):
    """The mount of a name's board (hang, wall, rail, post): the base model its model is a child of."""
    if key not in _styles:
        with open(os.path.join(MODELS, "fo_name_%s.json" % key), encoding="utf-8") as fh:
            _styles[key] = json.load(fh)["parent"].split("/")[-1].replace("fo_plate_", "")
    return _styles[key]


SOFT = ("_leaves", "_fence", "_fence_gate", "_wall", "_log", "_wood", "_trapdoor", "_door", "_pane", "_bars",
        "_carpet")


def standing(w, x, y, z, reach=2):
    """The free cell over firm ground (never water, leaves, a fence or a log) nearest the note, with a free cell
    over it: (x, y, z, up), up = -0.5 on a bottom slab; None where there is none within reach."""
    for r in range(0, reach + 1):
        ring = [(ax, az) for ax in range(-r, r + 1) for az in range(-r, r + 1) if max(abs(ax), abs(az)) == r]
        for (ax, az) in sorted(ring, key=lambda t: (t[0] * t[0] + t[1] * t[1], t)):
            cx, cz = x + ax, z + az
            cy = y + 3
            if not PR.free(w, cx, cy, cz):
                continue
            while cy > y - 8 and PR.free(w, cx, cy - 1, cz):
                cy -= 1
            below = w.name(cx, cy - 1, cz)
            if cy <= y - 8 or not PR.solid(w, cx, cy - 1, cz) or below.endswith(SOFT) or below == "water":
                continue
            if not PR.free(w, cx, cy + 1, cz):
                continue
            st = w.get(cx, cy - 1, cz)
            up = -0.5 if below.endswith("_slab") and "type=bottom" in st else 0.0
            return cx, cy, cz, up
    return None


class ForagePlacer(PR.Placer):
    """Fable's placer with the isle's own cases."""

    def place(self, n):
        k = n["key"]
        if k == "bridgename":
            return self.bridgename(n)
        if k == "gatename":
            key = NAME_KEY[n["text"]]
            if plate(key) == "hang":
                return self.hung_name(n, key, GATE_SCALE, "gatename")
            return self.wall_name(n, key, GATE_SCALE)
        if k in POST_SCALE:
            return self.post_name(n)
        if k == "dryingrack":
            return self.rack(n)
        if k == "shrinebell":
            return self.hung(n, "fo_shrine_bell", 1.2)
        if k == "rootseal":
            return self.seal(n)
        if k == "firepit":
            return self.fire(n, "fo_fire_pit", 1.1, 14)
        return super().place(n)

    # ------------------------------------------------------------------------------------------ the names
    def bridgename(self, n):
        """On the rail between two posts (timber), on the parapet's inner face (stone), under the beam (rope)."""
        w = self.w
        key = NAME_KEY[n["text"]]
        if plate(key) == "hang":
            return self.hung_name(n, key, GATE_SCALE, "bridgename")
        name = "fo_name_" + key
        x, y, z = n["x"], n["y"], n["z"]
        if w.name(x, y - 1, z).endswith("_fence"):                        # a board on the rail, between two posts
            ax, az = (1, 0) if w.name(x + 1, y - 1, z).endswith("_fence") or w.name(x - 1, y - 1, z).endswith(
                "_fence") else (0, 1)
            posts = [k for k in range(-5, 6) if w.name(x + ax * k, y, z + az * k).endswith("_fence")]
            lo = max([k for k in posts if k <= 0], default=None)
            hi = min([k for k in posts if k > 0], default=None)
            if lo is None or hi is None or (lo == 0 and hi > 4):
                lo2 = max([k for k in posts if k < 0], default=None)
                if lo == 0 and lo2 is not None:
                    lo, hi = lo2, 0
            if lo is None or hi is None:
                mid, gap = 0.0, 3.0
            else:
                mid, gap = (lo + hi) / 2.0, hi - lo - 0.25
            s = min(1.5, (gap - 0.12) / 1.04)
            PR.put(w, name, x + 0.5 + ax * mid, y, z + 0.5 + az * mid, yaw=0.0 if ax else 90.0, scale=s,
                   src="bridgename")
            return self.done("bridgename")
        for d, (dx, dz) in DIRS.items():                                  # on the parapet, facing the deck
            if PR.free(w, x + dx, y, z + dz) and PR.solid(w, x + dx, y - 1, z + dz) \
                    and not PR.solid(w, x - dx, y - 1, z - dz):
                s = 1.0
                off = 0.255 + 0.5 * s
                PR.put(w, name, x + 0.5 + dx * off, y, z + 0.5 + dz * off, yaw=PR.yaw_of(d), scale=s,
                       src="bridgename")
                return self.done("bridgename")
        self.miss(n, "no deck beside the parapet")

    def hung_name(self, n, key, s, src):
        """A board on two cords under what is over it. From a note over the thing (the Root Arch's note lies on
        its root) the way goes down through it to the first free cell under it. The cords need wood over both."""
        w = self.w
        x, y, z = n["x"], n["y"], n["z"]
        face = n.get("face") or "south"
        if not (PR.free(w, x, y, z) and PR.solid(w, x, y + 1, z)):
            k = 0
            while k < 12 and PR.free(w, x, y, z):
                y -= 1
                k += 1
            while k < 28 and not PR.free(w, x, y, z):
                y -= 1
                k += 1
        sx, sz = abs(DIRS[face][1]), abs(DIRS[face][0])                  # the board's own axis
        reach = max(1, int(round(5.4 / 16.0 * s)))                    # the cords: 5.4 px off the middle
        for (ox, oz) in ((0, 0), (DIRS[face][0], DIRS[face][1]), (-DIRS[face][0], -DIRS[face][1])):
            cx, cz = x + ox, z + oz
            if PR.free(w, cx, y, cz) and all(PR.solid(w, cx + sx * k, y + 1, cz + sz * k)
                                             for k in range(-reach, reach + 1)):
                PR.put(w, "fo_name_" + key, cx + 0.5, y, cz + 0.5, yaw=PR.yaw_of(face), scale=s, up=1.0 - s,
                       src=src)
                return self.done(src)
        self.miss(n, "nothing to hang the board from")

    def wall_name(self, n, key, s):
        """On the wall behind, looking along `face`; over an opening its foot stands on the lintel."""
        w = self.w
        face = n.get("face") or "south"
        seat = PR.wall_seat(w, n["x"], n["y"], n["z"], face)
        if seat is None:
            return self.miss(n, "no wall")
        x, y, z, behind = seat
        dx, dz = DIRS[face]
        up = 0.5 * (1.0 - s)                                              # the board's middle in the cell's
        if PR.free(w, x - dx, y - 1, z - dz):
            up = 0.05 - 4.0 / 16.0 * s                                    # its foot a hair over the lintel's
        PR.on_wall(w, "fo_name_" + key, x, y, z, face, scale=s, behind=behind, up=up, src="gatename")
        self.done("gatename")

    def post_name(self, n):
        """A name on its T-post, on firm ground at the note (or the nearest such cell), lettered on both faces."""
        w = self.w
        key = NAME_KEY.get(n.get("text")) if n["key"] != "forestname" else FOREST_KEY[n["name"]]
        seat = standing(w, n["x"], n["y"], n["z"])
        if seat is None:
            return self.miss(n, "no firm ground")
        x, y, z, up = seat
        yaw = PR.yaw_of(n.get("face") or "south")
        if n.get("toward"):                                               # turned to where it is read from
            tx, tz = n["toward"]
            yaw = round(decor.yaw_toward(tx - x - 0.5, tz - z - 0.5, "front") / 22.5) * 22.5
        PR.put(w, "fo_name_" + key, x + 0.5, y, z + 0.5, yaw=yaw, scale=POST_SCALE[n["key"]], up=up, src=n["key"])
        PR.post(w, x, y, z, 1)
        self.done(n["key"])

    # ------------------------------------------------------------------------------------------ the camps
    def rack(self, n):
        """The drying rack under its beam: in the middle of the free span under it, as wide as that span."""
        w = self.w
        x, y, z = n["x"], n["y"], n["z"]
        face = n.get("face") or "north"
        while y < n["y"] + 4 and not PR.solid(w, x, y + 1, z):
            y += 1
        if not (PR.free(w, x, y, z) and PR.solid(w, x, y + 1, z)):
            return self.miss(n, "no beam")
        ax, az = abs(DIRS[face][1]), abs(DIRS[face][0])

        def open_(k):
            return PR.free(w, x + ax * k, y, z + az * k) and PR.solid(w, x + ax * k, y + 1, z + az * k)
        lo = hi = 0
        while hi < 4 and open_(hi + 1):
            hi += 1
        while lo > -4 and open_(lo - 1):
            lo -= 1
        s = min(1.3, (hi - lo + 1) / 2.75)
        mid = (lo + hi) / 2.0
        PR.put(w, "fo_drying_rack", x + 0.5 + ax * mid, y, z + 0.5 + az * mid, yaw=PR.yaw_of(face), scale=s,
               up=1.0 - s, src="dryingrack")
        self.done("dryingrack")

    def hung(self, n, name, s):
        """A thing on its cord under the first block over the note."""
        w = self.w
        x, y, z = n["x"], n["y"], n["z"]
        for k in range(0, 5):
            if PR.free(w, x, y + k, z) and PR.solid(w, x, y + k + 1, z):
                y += k
                break
        else:
            return self.miss(n, "nothing to hang from")
        face = n.get("face")
        PR.put(w, name, x + 0.5, y, z + 0.5, yaw=PR.yaw_of(face) if face else 0.0, scale=s, up=1.0 - s,
               src=n["key"])
        self.done(n["key"])

    def seal(self, n):
        """The root seal in the mouth of Heartroot Hollow: as wide as the mouth, its middle at the mouth's."""
        w = self.w
        face = n.get("face") or "west"
        seat = PR.wall_seat(w, n["x"], n["y"], n["z"], face)
        if seat is None:
            return self.miss(n, "no wall")
        x, y, z, behind = seat
        ax, az = abs(DIRS[face][1]), abs(DIRS[face][0])
        wide = 1 + sum(1 for sgn in (1, -1) for k in range(1, 3)
                       if all(PR.free(w, x + ax * sgn * j, y, z + az * sgn * j) for j in range(1, k + 1)))
        s = min(1.8, max(1.0, (wide + 0.1) / 2.16))
        PR.on_wall(w, "fo_root_seal", x, y, z, face, scale=s, behind=behind, up=0.5 * (1.0 - s) + 0.5,
                   src="rootseal")
        self.done("rootseal")


PR.Placer = ForagePlacer


def dress(w, g, log=print):
    """Every lamp mark and every note gets its prop (Fable's props.dress with the tables above)."""
    return PR.dress(w, g, log)
