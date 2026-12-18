"""The main island's hidden chests (round islewalk, 2026-12-18).

Robb, after his walk: "ich glaube, es sind auch keinerlei hidden chests verteilt? die hatten wir doch extra dafür
gebaut. die dürfen auch gern in kleinen gebäuden sein. bzw darfst du auch gern, quasi kleine art höhle, versteckter
busch/baum/whatever oder so machen. nur aufpassen, das auch immer das hologramm von denen wirklich sauber sichtbar ist.
damit erkunden, belohnt wird."

Each spot is a detour that pays: an empty house, a lean-to up on the hill, the dry bank under a bridge, behind a
cairn, a hummock in the reeds, a crack in a hillside behind a curtain of vines that opens into a little cave. Here
the spot is found on the built island (the rule, not a coordinate: it holds when the island moves a block), made
where it needs making (the grottos are carved), and the chest's cell is reserved with a barrier, which is what such a
chest stands on anyway: AetherionQuests seeds one of the network's exploration chests there (ExploreChestService:
look, loot, label, once in twelve hours per player) from island.json "chests" (islandfile.py).

Every chest has its two cells above it free (the label floats at +1.65 and must be seen, never in leaves or rock),
a floor, a way to it on foot, and lies off the roads, outside the Borderlands and the Foraging Isle's box. Its kind
follows how hard it is to find: mostly common and uncommon, a few rare, an epic or two.

  python3 hidden.py <out dir>        lists where the chests of a built island are (from its island.json)
"""
import json
import math
import os
import sys

import numpy as np
from scipy import ndimage

import land  # noqa: F401  (sets the toolkit path)
import plan as P

DIRS = {"north": (0, -1), "south": (0, 1), "west": (-1, 0), "east": (1, 0)}
# what a chest may stand on, and what a grotto may be cut into
FLOOR_OK = ("stone", "cobblestone", "mossy_cobblestone", "granite", "diorite", "andesite", "tuff", "deepslate",
            "dirt", "coarse_dirt", "rooted_dirt", "grass_block", "podzol", "moss_block", "mud", "packed_mud", "gravel",
            "sand", "sandstone", "calcite", "dripstone_block", "clay", "snow_block", "mycelium", "terracotta",
            "stone_bricks", "mossy_stone_bricks", "cracked_stone_bricks", "spruce_planks", "oak_planks",
            "dark_oak_planks", "birch_planks", "jungle_planks", "mangrove_planks", "cobbled_deepslate", "polished_andesite",
            "polished_granite", "polished_diorite", "smooth_stone", "bricks", "mud_bricks", "muddy_mangrove_roots",
            "mangrove_roots")
ROCK = ("stone", "granite", "diorite", "andesite", "tuff", "deepslate", "dirt", "coarse_dirt", "rooted_dirt",
        "grass_block", "podzol", "moss_block", "gravel", "calcite", "dripstone_block", "clay", "cobblestone",
        "mossy_cobblestone", "snow_block", "packed_ice", "mud", "terracotta", "sandstone", "cobbled_deepslate")
# what may stand in a chest's cell or over it and is simply taken away (a tuft, a flower, snow)
SOFT = ("air", "short_grass", "tall_grass", "fern", "large_fern", "dead_bush", "dandelion", "poppy", "cornflower",
        "oxeye_daisy", "azure_bluet", "allium", "blue_orchid", "lily_of_the_valley", "pink_petals", "snow",
        "moss_carpet", "red_tulip", "white_tulip", "orange_tulip", "pink_tulip", "sweet_berry_bush", "brown_mushroom",
        "red_mushroom", "light", "leaf_litter", "bush", "firefly_bush", "short_dry_grass", "tall_dry_grass")
LEAVES = ("_leaves",)
TREE = ("_log", "_wood", "_leaves", "_stem", "mushroom_block", "bamboo", "vine", "glow_lichen")
MADE = ("_planks", "_slab", "_stairs", "_wall", "_fence", "_fence_gate", "_door", "_trapdoor", "glass", "_pane",
        "lantern", "torch", "barrier", "_bricks", "chain", "ladder", "_carpet", "_sign", "_button", "bars")
ROADISH = None                                                          # filled by _roads(): the land.py use codes
FORAGE = P.ISLE_BOXES.get("forage")
MIN_APART = 36                                                          # blocks between two chests


# The spots: (id, kind, why, how, args). Kinds by how hidden the spot is. The order is the order they are looked for
# (a later spot keeps MIN_APART from the earlier ones).
SPOTS = [
    ("empty_house", "COMMON", "an empty house in Lullvane: nobody lives in #30, a chest stands left behind in its "
     "corner", "room", dict(building=30)),
    ("smokehouse", "COMMON", "Gullrest's smokehouse, in the corner behind the racks of fish", "room",
     dict(building=81)),
    ("hill_shed", "UNCOMMON", "the lonely lean-to with the winch high on the hill above the Shabby Mine", "room",
     dict(building=88, walls=0, near=1)),
    ("bellwater", "UNCOMMON", "a niche in Bellwater Bridge's abutment under the arch, a step over the brook (wade "
     "in under the bridge)", "bridge", dict(name="Bellwater Bridge")),
    ("sawyers", "COMMON", "a niche under Sawyer's Bridge, where the timber road crosses the brook", "bridge",
     dict(name="Sawyer's Bridge")),
    ("summit", "RARE", "the top of Mount Skyreach, behind the summit cairn", "behind",
     dict(mark="summit_cairn", r=(2, 5))),
    ("greenwell", "UNCOMMON", "the warm spring's hollow: behind the old well-head, in the jungle's green", "behind",
     dict(mark="greenwell", r=(4, 11))),
    ("heronmere", "UNCOMMON", "out in Heronmere's reeds, on a hummock among the mangroves past the Heron Stand",
     "thicket", dict(mark="heron_stand", r=(7, 26), leaves=6)),
    ("whisper_grotto", "RARE", "a crack behind a curtain of vines in the rocky slope where the Whisperwood climbs "
     "toward Skyreach: a little cave", "grotto", dict(mark="moss_glade", r=(10, 90))),
    ("cape", "EPIC", "Whisper Cape: a dark slot in the ground between the bushes, steps down into a little cave",
     "pit", dict(mark="vista_cape", r=(4, 50))),
    ("toadstools", "COMMON", "the Toadstool Ring: behind the great caps at its edge", "behind",
     dict(mark="toadstool_ring", r=(6, 13))),
    ("ridge_grotto", "UNCOMMON", "a crack behind vines in the hills west of the Shabby Mine", "grotto",
     dict(at=(-30, 120), r=(0, 80))),
    ("kingswood", "UNCOMMON", "deep in the Kingswood's thicket, south of the mine road", "thicket",
     dict(at=(-18, 200), r=(0, 40), leaves=10)),
    ("mead_hives", "COMMON", "behind the beekeeper's hives at the Old Mead House", "behind",
     dict(mark="hive_yard", r=(3, 9))),
    ("shoulder", "EPIC", "the shoulder of Skyreach: a crack in the rock under the cairn, behind vines", "grotto",
     dict(mark="shoulder_cairn", r=(4, 34))),
]


def borderlands(x, z):
    """Inside the Long Watch (the mob zone's ground) or close to its wall."""
    return x >= P.WALL_X - 4 and z >= P.WALL_Z - 4


def forage(x, z):
    return FORAGE is not None and FORAGE[0] - 8 <= x <= FORAGE[2] + 8 and FORAGE[1] - 8 <= z <= FORAGE[3] + 8


class Finder:
    """Reads the built island (w: the world being built, or check.Dump through Live) and the fields (g)."""

    def __init__(self, w, g, log=print):
        self.w, self.g, self.log = w, g, log
        import land as L
        road = np.isin(g.use, (L.ROAD, L.STREET, L.PATH, L.RUINROAD, L.BRIDGE))
        if getattr(g, "h2", None) is not None:
            road |= g.h2 >= 0
        self.road_d = ndimage.distance_transform_edt(~road)
        self.wet = g.water > -900
        self.taken = []
        self._ground = {}
        self.notes = [(n["x"], n["y"], n["z"]) for n in getattr(w, "notes", []) if "x" in n]

    # ---- what the world holds
    def name(self, x, y, z):
        return self.w.name(x, y, z)

    def road(self, x, z):
        i, j = z - P.Z0, x - P.X0
        if not (0 <= i < self.road_d.shape[0] and 0 <= j < self.road_d.shape[1]):
            return 0.0
        return float(self.road_d[i, j])

    def soft(self, x, y, z):
        n = self.name(x, y, z)
        return n in SOFT

    def floor_ok(self, x, y, z):
        n = self.name(x, y, z)
        return n in FLOOR_OK or n.endswith(("_planks", "_bricks", "_tiles"))

    def cell_ok(self, x, y, z, roads=4.0, near=2):
        """A chest may stand here: soft cell, a floor under it, two soft cells over it, off the roads and the
        Borderlands, not on another chest's doorstep."""
        if borderlands(x, z) or forage(x, z) or not self.w.inside(x, y + 3, z):
            return False
        if not (self.soft(x, y, z) and self.soft(x, y + 1, z) and self.soft(x, y + 2, z)):
            return False
        if not self.floor_ok(x, y - 1, z):
            return False
        if roads and self.road(x, z) < roads:
            return False
        if any(math.hypot(x - a, z - b) < MIN_APART for (a, _y, b) in self.taken):
            return False
        if any(abs(int(math.floor(nx)) - x) < near and abs(int(math.floor(nz)) - z) < near and abs(ny - y) < 3
               for (nx, ny, nz) in self.notes):
            return False                                                # a piece of furniture, a prop's note
        return True

    def noted(self, x, y, z):
        """A note (a prop to come, a stage) stands in this cell."""
        return any(int(math.floor(nx)) == x and int(math.floor(nz)) == z and abs(ny - y) < 2
                   for (nx, ny, nz) in self.notes)

    def ground(self, x, z, top=None, natural=False):
        """The feet cell over the highest floor of the column (below `top`), or None over water. natural: the
        land's own ground (a tree's trunk and crown are no floor). Remembered until a cut changes the land."""
        key = (x, z, top, natural)
        if key not in self._ground:
            self._ground[key] = self._ground_of(x, z, top, natural)
        return self._ground[key]

    def _ground_of(self, x, z, top, natural):
        y = (top if top is not None else self.w.y0 + self.w.sy - 2)
        while y > self.w.y0 + 1:
            n = self.name(x, y, z)
            if n not in SOFT and not n.endswith(LEAVES) and n not in ("vine", "glow_lichen") and \
                    not (natural and n.endswith(TREE)):
                return y + 1 if n not in ("water", "lava") else None
            y -= 1
        return None

    def shell(self, x, y, z):
        """A cell that may stand round a cut: solid, no liquid, nobody's building."""
        n = self.name(x, y, z)
        return n not in SOFT and n not in ("water", "lava") and not n.endswith(MADE)

    def walk_in(self, x, y, z):
        """The side a player stands on to take the chest (two cells clear, a floor or shallow water under them),
        the one farthest from the roads: the way the chest looks."""
        best = None
        for face, (dx, dz) in DIRS.items():
            nx, nz = x + dx, z + dz
            if not (self.soft(nx, y, nz) and self.soft(nx, y + 1, nz)):
                continue
            if not (self.floor_ok(nx, y - 1, nz) or self.name(nx, y - 1, nz) in ("water", "mangrove_roots")):
                continue
            score = self.road(nx, nz)
            if best is None or score > best[0]:
                best = (score, face)
        return best[1] if best else None

    def leaves_round(self, x, y, z, r=2):
        n = 0
        for dx in range(-r, r + 1):
            for dz in range(-r, r + 1):
                for dy in range(0, 4):
                    if self.name(x + dx, y + dy, z + dz).endswith(LEAVES) or \
                            self.name(x + dx, y + dy, z + dz) in ("mangrove_roots", "azalea", "flowering_azalea"):
                        n += 1
        return n

    # ---- the ways to find a spot
    def room(self, building=None, walls=2, near=2, **_):
        """A corner of the ground storey of a building, away from its door (an open shed: under its roof)."""
        b = next((b for b in getattr(self.w, "buildings", []) if b.get("id") == building), None)
        if b is None:
            return None, "no building #%s" % building
        doors = [tuple(c) for d in b.get("doors", []) for c in d.get("cells", [])] + \
                [tuple(d["outside"]) for d in b.get("doors", []) if d.get("outside")]
        best = None
        for st in b.get("storeys", [])[:1]:                             # the ground storey: the one you walk into
            y = st["floor"] + 1
            for (x1, z1, x2, z2) in st.get("rooms", []):
                cx, cz = (x1 + x2) / 2.0, (z1 + z2) / 2.0
                for x in range(x1, x2 + 1):
                    for z in range(z1, z2 + 1):
                        if not self.cell_ok(x, y, z, roads=0, near=near):
                            continue
                        n_walls = sum(1 for (dx, dz) in DIRS.values() if not self.soft(x + dx, y, z + dz))
                        roof = any(not self.soft(x, yy, z) for yy in range(y + 3, y + 9))
                        face = self.walk_in(x, y, z)
                        if n_walls < walls or not roof or face is None:
                            continue
                        dd = min([math.hypot(x - a, z - c) for (a, _b, c) in doors] or [9.0])
                        if dd < 3:
                            continue
                        score = dd + 2 * n_walls - 0.3 * math.hypot(x - cx, z - cz) * (walls == 0)
                        if best is None or score > best[0]:
                            if abs(cx - x) >= abs(cz - z):
                                want = "east" if cx > x else "west"
                            else:
                                want = "south" if cz > z else "north"
                            dx, dz = DIRS[want]
                            if self.soft(x + dx, y, z + dz) and self.soft(x + dx, y + 1, z + dz) and \
                                    not self.noted(x + dx, y, z + dz):
                                face = want
                            fx, fz = DIRS[face]
                            if self.noted(x + fx, y, z + fz):           # a prop will stand there: no way in
                                continue
                            best = (score, (x, y, z), face)
        if best is None:
            return None, "building #%s: no free corner off its door" % building
        return (best[1], best[2]), None

    def bridge(self, name, **_):
        """A niche in the bridge's abutment under its arch, a step over the water: a player wading the brook under
        the bridge finds it (the arch spans the water only, so there is no dry bank to put a chest on)."""
        br = next((b for b in self.w.marks.get("bridges", []) if b["name"] == name), None)
        if br is None:
            return None, "no bridge %s" % name
        z0, deck, half, water = int(br["z"]), int(br["y"]), int(br["half"]), int(br["water"])
        best = None
        for z in range(z0 - half + 1, z0 + half):                       # under the deck, not at its edge
            for x in range(br["x1"] - 3, br["x2"] + 4):
                for into, step in (("west", -1), ("east", 1)):          # the abutment lies this way of the arch
                    open_x = x - step                                   # the arch's air over the water
                    y = water + 1
                    if self.name(open_x, water, z) != "water" or not self.soft(open_x, y, z) or \
                            not self.soft(open_x, y + 1, z):
                        continue
                    if any(self.name(x, yy, z) not in ROCK + ("stone_bricks", "mossy_stone_bricks",
                                                               "cracked_stone_bricks", "andesite")
                           for yy in (y, y + 1, y + 2)):
                        continue
                    if self.soft(x, y + 3, z) or self.soft(x, y - 1, z) or deck - (y + 3) < 0:
                        continue                                        # a roof over the niche, a floor under it
                    if any(self.name(x + dx, yy, z + dz) in ("water", "lava") for dx, dz in DIRS.values()
                           for yy in (y, y + 1, y + 2) if (dx, dz) != (-step, 0)):
                        continue
                    face = "east" if step == -1 else "west"             # the chest looks out under the arch
                    score = -abs(z - z0)
                    if best is None or score > best[0]:
                        best = (score, (x, y, z), face)
        if best is None:
            return None, "%s: no abutment to cut a niche into" % name
        (x, y, z), face = best[1], best[2]
        cut = [(x, y, z), (x, y + 1, z), (x, y + 2, z)]
        return ((x, y, z), face, dict(cut=cut, mouth=None, inward=None)), None

    def _around(self, ax, az, r):
        lo, hi = r
        for x in range(int(ax - hi), int(ax + hi) + 1):
            for z in range(int(az - hi), int(az + hi) + 1):
                d = math.hypot(x + 0.5 - ax, z + 0.5 - az)
                if lo <= d <= hi:
                    yield x, z, d

    def _anchor(self, mark=None, at=None):
        if at is not None:
            return at[0], None, at[1]
        m = self.w.marks.get(mark)
        if m is None:
            return None
        return m[0], m[1], m[2]

    def behind(self, mark, r, **_):
        a = self._anchor(mark)
        if a is None:
            return None, "no mark %s" % mark
        ax, ay, az = a
        best = None
        for x, z, d in self._around(ax, az, r):
            y = self.ground(x, z, top=int(ay) + 12 if ay is not None else None)
            if y is None or (ay is not None and abs(y - ay) > 6) or not self.cell_ok(x, y, z, roads=5):
                continue
            face = self.walk_in(x, y, z)
            if face is None:
                continue
            score = self.road(x, z) - 0.3 * d
            if best is None or score > best[0]:
                best = (score, (x, y, z), face)
        if best is None:
            return None, "%s: no hidden ground behind it" % mark
        return (best[1], best[2]), None

    def thicket(self, r, leaves=8, mark=None, at=None, **_):
        a = self._anchor(mark, at)
        if a is None:
            return None, "no mark %s" % mark
        ax, ay, az = a
        best = None
        for x, z, d in self._around(ax, az, r):
            if (x + z) % 2:
                continue                                                # every other column is plenty
            y = self.ground(x, z)
            if y is None or not self.cell_ok(x, y, z, roads=8):
                continue
            n = self.leaves_round(x, y, z)
            if n < leaves:
                continue
            face = self.walk_in(x, y, z)
            if face is None:
                continue
            score = n + 0.2 * min(self.road(x, z), 30)
            if best is None or score > best[0]:
                best = (score, (x, y, z), face)
        if best is None:
            return None, "no thicket round %s" % (mark or at,)
        return (best[1], best[2]), None

    def grotto(self, r, mark=None, at=None, toward=None, dry=True, **_):
        """A cliff face near the anchor: open ground at its foot, rock in front for six blocks and five blocks over
        the floor; the grotto's plan (cells to cut) and the chest at its back."""
        a = self._anchor(mark, at)
        if a is None:
            return None, "no mark %s" % mark
        ax, ay, az = a
        if toward is not None:                                          # look round another point of the anchor
            ax, az = toward
        best = None
        for x, z, d in self._around(ax, az, r):
            if (x * 7 + z * 3) % 3:
                continue
            y = self.ground(x, z, natural=True)
            if y is None or not self.cell_ok(x, y, z, roads=6) or self.wet[z - P.Z0, x - P.X0]:
                continue
            for face, (dx, dz) in DIRS.items():
                px, pz = -dz, dx                                        # across the grotto
                cut = [(1, 0, (0, 1)), (2, 0, (0, 1))] + [(k, s, (0, 1, 2)) for k in (3, 4, 5) for s in (-1, 0, 1)]
                ok = all(self.name(x + dx * k + px * s, y + o, z + dz * k + pz * s) in ROCK
                         for (k, s, offs) in cut for o in offs)
                if ok:                                                  # the shell: floor, jambs, lintel, walls, roof
                    hull = [(1, 0, (-1, 2)), (1, -1, (0, 1, 2)), (1, 1, (0, 1, 2)), (2, 0, (-1, 2)),
                            (2, -1, (0, 1, 2)), (2, 1, (0, 1, 2))]
                    hull += [(k, s, (-1, 3)) for k in (3, 4, 5) for s in (-1, 0, 1)]
                    hull += [(k, s, (0, 1, 2)) for k in (3, 4, 5) for s in (-2, 2)]
                    hull += [(6, s, (0, 1, 2)) for s in (-1, 0, 1)]
                    ok = all(self.shell(x + dx * k + px * s, y + o, z + dz * k + pz * s)
                             for (k, s, offs) in hull for o in offs)
                if not ok:
                    continue
                # no water near the cut, the rock over the room at least two thick
                wet = any(self.name(x + dx * k + px * s, yy, z + dz * k + pz * s) in ("water", "lava")
                          for k in range(1, 7) for s in (-2, -1, 0, 1, 2) for yy in range(y - 1, y + 4))
                wet = wet or self.leaves_round(x + dx, y, z + dz, 1) > 8          # not into a tree's crown
                if wet:
                    continue
                score = self.road(x, z) - 0.5 * abs(d - (r[0] + r[1]) / 2.0) * 0.2
                if best is None or score > best[0]:
                    best = (score, (x, y, z), face)
        if best is None:
            return None, "no cliff for a grotto round %s" % (mark or at,)
        (x, y, z), face = best[1], best[2]
        dx, dz = DIRS[face]
        px, pz = -dz, dx
        cut = [(x + dx, y, z + dz), (x + dx, y + 1, z + dz), (x + 2 * dx, y, z + 2 * dz), (x + 2 * dx, y + 1, z + 2 * dz)]
        for k in (3, 4, 5):
            for s in (-1, 0, 1):
                for yy in (y, y + 1, y + 2):
                    if k == 5 and s != 0 and yy == y + 2:
                        continue                                        # the back corners stay round
                    cut.append((x + dx * k + px * s, yy, z + dz * k + pz * s))
        chest = (x + dx * 5, y, z + dz * 5)
        back = {"north": "south", "south": "north", "east": "west", "west": "east"}[face]
        return (chest, back, dict(mouth=(x + dx, y, z + dz), cut=cut, inward=face)), None

    def pit(self, r, mark=None, at=None, depth=5, **_):
        """A dark slot in the ground between bushes, steps down `depth` blocks into a little cave (the land is too
        gentle there for a crack in a cliff). Whoever falls in lands on a step; the steps lead out again."""
        a = self._anchor(mark, at)
        if a is None:
            return None, "no mark %s" % mark
        ax, ay, az = a
        best = None
        for x, z, d in self._around(ax, az, r):
            if (x * 5 + z * 3) % 2:
                continue
            y = self.ground(x, z, natural=True)
            if y is None or not self.cell_ok(x, y, z, roads=10) or self.wet[z - P.Z0, x - P.X0]:
                continue
            for face, (dx, dz) in DIRS.items():
                px, pz = -dz, dx
                cut, ok = [], True
                for k in range(1, depth + 1):                           # the steps
                    cx, cz = x + dx * k, z + dz * k
                    g = self.ground(cx, cz, natural=True)
                    if g is None or abs(g - y) > 2:
                        ok = False
                        break
                    f = y - k
                    for yy in (f, f + 1, f + 2):
                        n = self.name(cx, yy, cz)
                        if yy < g and n not in ROCK or yy >= g and not self.soft(cx, yy, cz):
                            ok = False
                        cut.append((cx, yy, cz))
                    if not self.shell(cx, f - 1, cz) or (k >= 3 and not self.shell(cx, f + 3, cz)):
                        ok = False
                    if not ok:
                        break
                if not ok:
                    continue
                f = y - depth                                           # the little cave at the stair's foot
                room = [(x + dx * k + px * s, yy, z + dz * k + pz * s) for k in (depth + 1, depth + 2, depth + 3)
                        for s in (-1, 0, 1) for yy in (f, f + 1, f + 2)]
                if not all(self.name(*c) in ROCK for c in room):
                    continue
                every = set(cut + room)
                hull = set()
                for (cx, cy, cz) in every:
                    for (ox, oy, oz) in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
                        c = (cx + ox, cy + oy, cz + oz)
                        if c not in every:
                            hull.add(c)
                top_open = set((x + dx * k, yy, z + dz * k) for k in (0, 1, 2, 3) for yy in range(y - 2, y + 4))
                if not all(self.shell(*c) for c in hull if c not in top_open and c[1] < y):
                    continue
                if any(self.name(*c) in ("water", "lava") for c in hull):
                    continue
                n = self.leaves_round(x + dx, y, z + dz, 3)
                score = n + 0.3 * min(self.road(x, z), 40)
                if best is None or score > best[0]:
                    chest = (x + dx * (depth + 3), f, z + dz * (depth + 3))
                    back = {"north": "south", "south": "north", "east": "west", "west": "east"}[face]
                    best = (score, chest, back, dict(mouth=None, cut=sorted(every), inward=face, slot=(x, y, z)))
        if best is None:
            return None, "no ground for a hidden pit round %s" % (mark or at,)
        return (best[1], best[2], best[3]), None


def place(w, g, log=print):
    """Find, make and reserve every chest; their list goes to w.marks["chests"] (islandfile.py writes it)."""
    f = Finder(w, g, log)
    rows, missed = [], []
    for (cid, kind, why, how, args) in SPOTS:
        got, err = getattr(f, how)(**args)
        if got is None:
            missed.append("%s (%s)" % (cid, err))
            continue
        cell, face = got[0], got[1]
        x, y, z = cell
        if len(got) > 2:
            carve(w, got[2], cell)
            f._ground.clear()
        for yy in (y, y + 1, y + 2):                                    # the tuft, the flower, the snow go
            if w.name(x, yy, z) != "air" and w.name(x, yy, z) in SOFT:
                w.set(x, yy, z, "air")
        w.set(x, y, z, "barrier")
        f.taken.append(cell)
        row = {"id": cid, "cell": [x, y, z], "kind": kind, "facing": face, "how": how, "why": why}
        if len(got) > 2:                                                # where one comes in (for the pictures)
            plan = got[2]
            door = plan.get("slot") or plan.get("mouth")
            if door is not None:
                row["door"] = list(door)
                row["inward"] = plan["inward"]
        rows.append(row)
    w.marks["chests"] = rows
    kinds = {}
    for r in rows:
        kinds[r["kind"]] = kinds.get(r["kind"], 0) + 1
    log("hidden chests: %d of %d placed (%s)%s" % (
        len(rows), len(SPOTS), ", ".join("%s %d" % (k.lower(), v) for k, v in sorted(kinds.items())),
        "; not placed: " + "; ".join(missed) if missed else ""))


def carve(w, plan, cell):
    """Cut a grotto: the crack, the neck, the little room; moss on its floor, vines over the crack (a player walks
    through vines; from outside it is a crack in a mossy rock), no light: whoever comes needs a torch or the day."""
    for (x, y, z) in plan["cut"]:
        w.set(x, y, z, "air")
    if plan.get("slot") is not None:                                    # a pit: bushes round its slot, moss below
        sx, sy, sz = plan["slot"]
        dx, dz = DIRS[plan["inward"]]
        px, pz = -dz, dx
        cut = set(plan["cut"])
        for k in (0, 1, 2, 3):
            for s in (-1, 1):
                x, z = sx + dx * k + px * s, sz + dz * k + pz * s
                if (x, sy, z) not in cut and w.name(x, sy, z) in SOFT and w.name(x, sy - 1, z) not in ("air", "water"):
                    w.set(x, sy, z, "azalea_leaves[persistent=true]" if (k + s) % 3 else "oak_leaves[persistent=true]")
        floor = min(c[1] for c in plan["cut"])
        for (x, y, z) in plan["cut"]:
            if y == floor and (x, z) != (cell[0], cell[2]) and (x * 31 + z * 17) % 2 == 0:
                w.set(x, y - 1, z, "moss_block")
        return
    if plan.get("mouth") is None:
        return
    mx, my, mz = plan["mouth"]
    dx, dz = DIRS[plan["inward"]]
    px, pz = -dz, dx
    side = {(1, 0): "east", (-1, 0): "west", (0, 1): "south", (0, -1): "north"}
    for yy in (my, my + 1):                                             # the curtain: vines on the crack's side
        for s in (1, -1):
            if w.name(mx + px * s, yy, mz + pz * s) not in ("air",):
                w.set(mx, yy, mz, "vine[%s=true]" % side[(px * s, pz * s)])
                break
    for (x, y, z) in plan["cut"]:
        if y == my and (x, z) != (cell[0], cell[2]) and (x * 31 + z * 17) % 3 == 0:
            if w.name(x, y - 1, z) not in ("air", "water"):
                w.set(x, y - 1, z, "moss_block")
                if (x + z) % 2 == 0 and w.name(x, y, z) == "air":
                    w.set(x, y, z, "moss_carpet")


if __name__ == "__main__":
    out = sys.argv[1]
    doc = json.load(open(os.path.join(out, "island.json"), encoding="utf-8"))
    for r in doc["chests"]:
        print("%-16s %-9s %5d %4d %5d  %s" % (r["id"], r["kind"], r["cell"][0], r["cell"][1], r["cell"][2], r["facing"]))
