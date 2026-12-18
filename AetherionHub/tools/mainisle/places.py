"""The places of the new main island, written from the built island itself: the drafts of every config file and
every table in code that names a spot on the main world.

  python3 places.py <out dir of isle.py> [<config dir>]

Reads <out>/isle.json (marks, stage notes), <out>/fields.npz, <out>/dump and plan.py. Writes, by default into
AetherionHub/tools/mainisle/out/config/ (checked in: drafts for the rewiring round, nothing here is read by a jar):

  places.md                        everything below as tables to read, and the constants that live in Java code
  hub-config.patch.yml             AetherionHub config.yml: spawns.<id>.location and island-pads.pads.<id> (a deep
                                   patch: only the keys named change, every other key of the live file stays)
  hub-origin.draft.yml             what the Origin layer keeps on the new island (districts, landmarks, vistas,
                                   bells, the summit glide, the fountain); a draft of origin.yml's map-bound parts
  hub-mainland-names.json          Hub MainlandNames.PLACES
  quests-road-spots.yml            AetherionQuests config.yml, section road-spots (QuestHint spots, MineWay)
  quests-npcs.patch.yml            AetherionQuests npcs.yml: x, y, z, yaw of every NPC that stands on the island
  quests-cast.json                 the same spots as a table with facing and group (IsleCast.SEATS), the side
                                   quests' spots (IsleErrands), the lamplighter's lamps
  quests-rounds.json               IsleRounds.ROUTES: a short walk for every NPC that had one, on the real floor
  quests-life.json                 the people's days (life.py): posts, hours, work, walks, the ambient cast, the
                                   small events; AetherionQuests bundles it (life/quests-life.json). Also
                                   quests-life-cast.yml and life.md, and a copy in the out dir for check.py
  items-places.yml                 AetherionItems places.yml: the names on the place plate (drawn places)
  items-pet-habitats.yml           AetherionItems pet-habitats.yml (strict areas + painted zones), the whole file
  items-areas.yml                  AetherionItems areas.yml (Colosseum, Borderlands, Shabby Mine), the whole file
  items-mob-zones.patch.yml        AetherionItems mob-zones.yml: the Borderlands disk
  items-animal-pens.yml            AetherionItems animal-pens.yml, the whole file
  items-crypt-holograms.yml        AetherionItems crypt-holograms.yml: the sign at the Crypt's gate
  items-borderlands-ground.bin     the ground table (jar resource of AetherionItems), with a picture beside it
  items-story-sites.json           the jar's story-sites.json with the eight King's Road sites on the new road
  items-constants.json             the numbers that are constants in Java (arena, altar, yard, camp, wrecks ...)
  dungeons-config.patch.yml        AetherionDungeons config.yml: hub-portal at the Deepgate
  mining-config.patch.yml          AetherionMining config.yml: the Shabby Mine's crew (mine-scenes.crew, crew-run)
  tutorial-config.patch.yml        AetherionTutorial config.yml: main.ferry (the arrival film's lane)

Nothing is measured by hand: every number is a mark the generator set, a field it computed or a block it wrote, and
every spot a player is put on is tested here against the dump (floor, two of air). Yaw as in the game: 0 = south
(+z), 90 = west, 180 = north, -90 = east. A y is where feet stand unless a line says "block".
"""
import json
import math
import os
import re
import struct
import sys
import uuid

import numpy as np
from scipy import ndimage

import check
import land
import plan as P

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.normpath(os.path.join(HERE, "..", "..", ".."))
OUT = os.path.join(HERE, "out", "config")
WORLD = "world"
NS = uuid.UUID("6c756c6c-7661-4e65-8000-6d61696e6973")           # for the zone keys: the same island, the same keys
YAW = {"south": 0.0, "west": 90.0, "north": 180.0, "east": -90.0}

# ---------------------------------------------------------------------------------------------- what the Hub keeps
# camp id (Hub config spawns.<id>) -> mark. The isles' camps (forage_isle, farm_isle, eldervale, fishing_eldervale)
# are not ours and stay as they are.
CAMPS = [
    ("capital", "spawn_capital", None, None),
    ("harbour", "spawn_harbour", None, None),
    ("mines", "spawn_mines", "Southridge", "The mine yard under the headframe. The Shaft Foreman runs the first shift."),
    ("ore_ridge", "spawn_ore_ridge", None, None),
    ("farm", "spawn_farm", None, None),
    ("borderlands", "spawn_borderlands", None, None),
    ("colosseum", "spawn_colosseum", None, None),
    ("summit", "spawn_summit", "The High Bell",
     "The top of Mount Skyreach. The summit path winds once round the crag. Walk in to unlock."),
    ("whisperwood", "spawn_whisperwood", "Whisper Shrine", "Seven stones and a bell under the oldest trees. Walk in to unlock."),
]
NEW_CAMPS = [("timber_yard", "spawn_timber", "Timber Yard", "The sawmill in the Eastwood. Walk in to unlock.",
              "OAK_LOG")]
PADS = {"mining": ("origin_to_mining", "mining_to_origin", "mine_pad"),
        "farming": ("origin_to_farming", "farming_to_origin", "farm_pad"),
        "fishing": ("origin_to_fishing", "fishing_to_origin", "fish_pad"),
        "forage": ("origin_to_forage", "forage_to_origin", "forage_pad")}

# ---------------------------------------------------------------------------------------------- the Origin layer
# district id, name (plan.DISTRICTS), colour, icon, soundscape, anchor mark, tagline
DISTRICTS = [
    ("capital", "Lullvane", "6", "BELL", "capital", "spawn_capital",
     "The walled town on its terrace: Ledger's Court, the Anchor Market, the bell tower over the hall."),
    ("anker_harbour", "Anker Harbour", "b", "OAK_BOAT", "harbour", "spawn_harbour",
     "The quay under the town: the landing pier, the Great Crane, five ships at their moorings."),
    ("gullrest", "Gullrest", "3", "COD", "harbour", None,
     "The fishers' hamlet on the bay's west shore. Nets, racks and a smokehouse."),
    ("seawatch", "Seawatch Head", "3", "SPYGLASS", "harbour", "seawatch_light",
     "The headland that closes the bay, and the light on it."),
    ("whisperwood", "Whisperwood", "2", "MOSSY_COBBLESTONE", "wilds", "spawn_whisperwood",
     "Dark old wood in the north-west: the Tarn, the Veil, Moss's glade, the shrine of seven stones."),
    ("skyreach", "Mount Skyreach", "f", "SPYGLASS", "mountain", "summit",
     "The mountain over the west. One path, one bell at the top."),
    ("clucksworth", "Clucksworth", "a", "HAY_BLOCK", "farm", "spawn_farm",
     "Fields between hedges, the great barn, two mills on the Millrace."),
    ("southridge", "Southridge", "7", "IRON_PICKAXE", "ridge", "spawn_mines",
     "The mine in the hills: the yard, the adit, the headframe over the shaft."),
    ("colosseum", "The Colosseum", "e", "SANDSTONE", "arena", "colosseum_spawn",
     "Eight walls of pale stone round the sand. The Proctor decides who walks in."),
    ("borderlands", "The Borderlands", "c", "BONE_BLOCK", "wastes", "spawn_borderlands",
     "Behind the Long Watch: the King's Road, the Rite Ring, the bones, the hole in the ground."),
    ("kings_reach", "King's Reach", "8", "CHAIN", "wastes", "moorings",
     "Past the Last Gate the road runs out on a spit of heath, to the causeway and the Veil."),
    ("eastwood", "Eastwood", "2", "OAK_LOG", "forest", "spawn_timber",
     "Tall timber, the sawmill on the Eastbrook, the Capwood's great mushrooms."),
    ("meres", "Mirror Mere", "5", "LILY_PAD", "wilds", "mere_jetty",
     "Still water under the Old Mead House. Bees, lilies, a jetty."),
    ("bloomfield", "Bloomfield", "d", "PINK_TULIP", "meadow", None,
     "Flower meadows and cherry trees between the Eastwood and the bay."),
]
DISTRICT_OF = {"Lullvane": "capital", "Anker Harbour": "anker_harbour", "Gullrest": "gullrest",
               "Seawatch Head": "seawatch", "Whisperwood": "whisperwood", "Mount Skyreach": "skyreach",
               "Clucksworth": "clucksworth", "Southridge": "southridge", "The Colosseum": "colosseum",
               "The Borderlands": "borderlands", "King's Reach": "kings_reach", "Eastwood": "eastwood",
               "Mirror Mere": "meres", "Bloomfield": "bloomfield", "Angler's Leap": "whisperwood",
               "Farmer's Leap": "clucksworth", "Miner's Leap": "southridge", "Forager's Leap": "eastwood"}
# landmark id, name, district, mark, radius, icon, blurb
LANDMARKS = [
    ("ledgers_court", "Ledger's Court", "capital", "spawn_capital", 16, "WRITABLE_BOOK",
     "Miss Ledger's desk before the hall. Every road on the island starts here."),
    ("court_fountain", "The Court Fountain", "capital", "fountain", 7, "HEART_OF_THE_SEA", "Coins go in. Wishes rarely come out."),
    ("anchor_market", "The Anchor Market", "capital", "market_cross", 14, "EMERALD", "Stalls round the old market cross."),
    ("bell_tower", "The Bell Tower", "capital", "bell_hall", 9, "BELL", "Ledger Hall's tower. Its bell is the town's clock."),
    ("gate_belvedere", "The Gate Belvedere", "capital", "belvedere", 8, "SPYGLASS",
     "A bastion over the Harbour Gate. The whole bay at your feet."),
    ("landing_pier", "The Landing Pier", "anker_harbour", "arrival_pier", 12, "OAK_BOAT", "Where every newcomer first steps ashore."),
    ("fish_hall", "The Fish Hall", "anker_harbour", "fish_hall", 10, "COD", "The morning's catch, sold before noon."),
    ("shipyard", "The Shipwright's Yard", "anker_harbour", "shipwright", 12, "OAK_PLANKS", "A new boat grows on the slip, a little more each night."),
    ("seawatch_light", "The Seawatch Light", "seawatch", "seawatch_light", 12, "LANTERN", "The light on the headland."),
    ("shabby_mine", "The Shabby Mine", "southridge", "mine_mouth", 14, "IRON_PICKAXE", "The adit into the hill. Ore, and what crawls out of it."),
    ("headframe", "The Headframe", "southridge", "headframe", 10, "CHAIN", "The winding gear over the shaft, seen from half the island."),
    ("miners_leap", "Miner's Leap", "southridge", "leap_mining", 14, "SLIME_BLOCK", "The pad to the Mining Isle."),
    ("windmill", "The Windmill", "clucksworth", "windmill", 12, "WHITE_WOOL", "On the foothill, where the wind comes down off Skyreach."),
    ("farmers_leap", "Farmer's Leap", "clucksworth", "leap_farming", 14, "SLIME_BLOCK", "The pad to the Farming Isle."),
    ("the_sedge", "Heronmere", "clucksworth", "heron_stand", 16, "MANGROVE_ROOTS", "Reed pools and mangroves behind Clucksworth's fields. The boardwalk ends at the Heron Stand."),
    ("greenwell", "The Greenwell", "clucksworth", "greenwell", 12, "BAMBOO", "A warm spring in a green hollow, under an old well-head."),
    ("timber_yard", "The Timber Yard", "eastwood", "timber_yard", 30, "OAK_LOG", "The sawmill, the log decks, the Lumberjack's lodge."),
    ("the_cut", "The Cut", "eastwood", "the_cut", 11, "IRON_AXE", "Stumps and felled trunks where the yard takes its timber."),
    ("capwood", "The Capwood", "eastwood", "capwood", 23, "RED_MUSHROOM", "Great mushrooms round the Forager's hollow. Three of them glow after dark."),
    ("foragers_leap", "Forager's Leap", "eastwood", "leap_forage", 14, "SLIME_BLOCK", "The pad to the Foraging Isle."),
    ("mead_house", "The Old Mead House", "meres", "mead_house", 12, "HONEY_BOTTLE", "Hives in a walled garden over the mere."),
    ("hive_yard", "The Hive Yard", "meres", "hive_yard", 8, "BEEHIVE", "The beekeeper's out-yard on the mere path."),
    ("mere_jetty", "The Mere Jetty", "meres", "mere_jetty", 8, "LILY_PAD", "Boards out over still water."),
    ("vex_gate", "Vex's Gate", "borderlands", "vex_gate", 12, "IRON_BARS", "The one gate in the Long Watch."),
    ("watch_graves", "The Watch's Graves", "borderlands", "watch_graves", 9, "STONE_BRICK_WALL", "Those who held the wall, inside the wall."),
    ("steel_field", "The Steel Field", "borderlands", "steel_field", 20, "IRON_SWORD", "Open ground behind the yard. First blood is drawn here."),
    ("rite_ring", "The Rite Ring", "borderlands", "altar", 14, "LIGHT_GRAY_CONCRETE_POWDER", "Standing stones round a sunken floor, and the powder altar."),
    ("toll_house", "The King's Toll", "borderlands", "toll_house", 9, "OAK_FENCE_GATE", "A toll house on a road nobody pays for any more."),
    ("ribcage", "The Ribcage", "borderlands", "ribcage", 22, "BONE_BLOCK", "The road runs under the ribs of something vast."),
    ("black_teeth", "The Black Teeth", "borderlands", "waste_far", 18, "BLACKSTONE", "Burnt spires in a shallow bowl. The far waste."),
    ("holdout", "The Holdout", "borderlands", "holdout", 12, "CAMPFIRE", "A patrol meant to hold here. The forge was never finished."),
    ("kings_plinth", "The King's Plinth", "borderlands", "kings_plinth", 10, "CHISELED_STONE_BRICKS", "A plinth without its king."),
    ("sinkhole", "The Sinkhole", "borderlands", "sinkhole", 14, "COBBLED_DEEPSLATE", "The ground fell in. A stair goes down the rim, into the Crypt."),
    ("last_gate", "The Last Gate", "kings_reach", "last_gate", 12, "CRACKED_STONE_BRICKS", "The wall's far gate, in ruin."),
    ("moorings", "The Cut Moorings", "kings_reach", "moorings", 12, "CHAIN", "Five bollards, five cut chains."),
    ("kings_causeway", "The King's Causeway", "kings_reach", "causeway_west", 14, "STONE_BRICKS", "Five arches over nothing, to the Veil Quay."),
    ("high_bell", "The High Bell", "skyreach", "summit", 10, "BELL", "The island's highest point. Ring it."),
    ("shoulder_cairn", "The Shoulder Cairn", "skyreach", "shoulder_cairn", 8, "COBBLESTONE", "Halfway up. Most people add a stone and turn back."),
    ("tarn_toll", "The Tarn Toll", "whisperwood", "tarn_toll", 10, "OAK_SIGN", "A keeper's hut at the bridge above the falls."),
    ("the_veil", "The Veil", "whisperwood", "veil_dell", 13, "MOSS_BLOCK", "The dell at the foot of the Tarn's falls. Look behind the water."),
    ("moss_glade", "Moss's Glade", "whisperwood", "moss_glade", 10, "FERN", "A cabin, a herb bed and a great deal of quiet."),
    ("toadstool_ring", "The Toadstool Ring", "whisperwood", "toadstool_ring", 9, "BROWN_MUSHROOM", "A ring of caps beside the hermit's path."),
    ("whisper_shrine", "The Whisper Shrine", "whisperwood", "whisper_shrine", 12, "MOSSY_COBBLESTONE", "Seven stones, a stone canopy, a bell."),
    ("anglers_leap", "Angler's Leap", "whisperwood", "leap_fishing", 14, "SLIME_BLOCK", "The pad to the Fishing Isle."),
    ("crossways", "The Crossways", "capital", "crossways", 10, "OAK_SIGN", "Where the south road splits: the mine, the farms, the wall."),
]
VISTAS = [("gate_belvedere", "Gate Belvedere", "vista_harbour"), ("high_bell", "The High Bell", "vista_summit"),
          ("shoulder", "The Shoulder", "vista_shoulder"), ("heron_stand", "Heron Stand", "vista_sedge"),
          ("mere_jetty", "Mere Jetty", "vista_mere"), ("whisper_cape", "Whisper Cape", "vista_cape")]
BELLS = [("hall_bell", "The Hall Bell", "bell_hall"), ("wharf_bell", "Wharf Bell", "bell_wharf"),
         ("tower_low", "Tower Bell", "bell_tower"), ("tower_high", "High Tower Bell", "bell_high"),
         ("high_bell", "The High Bell", "bell_summit"), ("shrine_bell", "Shrine Bell", "bell_shrine")]

# ---------------------------------------------------------------------------------------------- Quests
# The side quests of IsleErrands: errand, spot -> (mark or note, what it is on the new island). None: nothing built
# for it, the note says what comes closest; the texts name old places either way and are Opus's to rewrite.
ERRANDS = [
    ("skyward_manifest", "moll", "stage:lighthouse_keeper", "the keeper at the foot of the Seawatch Light"),
    ("skyward_manifest", "forge", "mark:shipwright", "no forge on the quay: the shipwright's yard (or Temper's forge in Lullvane)"),
    ("skyward_manifest", "wharf", "mark:bell_wharf", "the wharf bell on the quay beside the pier"),
    ("lantern_round", "market", "mark:lamp_round_square", "a lamp on Anker Square"),
    ("lantern_round", "pier", "mark:lamp_round_pier", "a lamp on the landing pier"),
    ("lantern_round", "fish", "mark:lamp_round_fish", "the lamp at the Fish Hall"),
    ("lantern_round", "west", "mark:lamp_round_yard", "the lamp at the shipwright's yard (east end of the quay)"),
    ("gull_thief", "fishmarket", "mark:fish_hall", "the Fish Hall"),
    ("gull_thief", "rocks", "mark:arrival_pier", "no lookout rocks: 'where the wind is' is the windy end of the landing pier"),
    ("gull_thief", "hill", "mark:belvedere", "the Gate Belvedere (a nest of rope lies there: note `nest`)"),
    ("high_notes", "wharf", "mark:bell_wharf", "real bell block"),
    ("high_notes", "low", "mark:bell_tower", "real bell block at the foot of the harbourmaster's turret"),
    ("high_notes", "high", "mark:bell_high", "real bell block up the turret (out of reach: an arrow)"),
    ("missing_view", "bridge", "bridge:Tarn Bridge", "the timber bridge over the Tarn's outflow"),
    ("missing_view", "lilies", "mark:veil_dell", "no lily lake in the west: the Veil's dell under the falls (lilies are on Mirror Mere, east)"),
    ("missing_view", "shrine", "mark:paint_stone", "the Whisper Shrine; the stone with the green smudge"),
    ("swarm_season", "flowers", "crown:mead_house", "no giant flowers: the swarm hangs in the tallest crown in sight of the Old Mead House (stand at the house, look up; the last three numbers are the crown)"),
    ("swarm_season", "north", "mark:hive_yard", "the hive yard on the mere path"),
    ("swarm_season", "south", "mark:mead_house", "the walled bee garden of the Old Mead House (one hive stands empty)"),
    ("summit_souvenir", "summit", "mark:summit", "the High Bell's plinth"),
    ("summit_souvenir", "willows", "mark:shoulder_cairn", "no golden willows: the cairn on the mountain's shoulder"),
    ("hermits_minute", "sit", "stage:hermit", "Moss's glade"),
    ("hermits_minute", "night", "stage:hermit", "Moss's glade"),
    ("night_light", "west_cap", "mark:glowcap_0", "a great cap of the Capwood (the mark carries the cap's top for the glow)"),
    ("night_light", "north_cap", "mark:glowcap_1", "a great cap of the Capwood"),
    ("night_light", "south_cap", "mark:glowcap_2", "a great cap of the Capwood"),
    ("long_shot", "gate", "gate:farm", "no Mountain Gate: Lullvane's west gate, toward the mountain (the bookie stands in Smith Lane)"),
]
# road-spots key -> where the arrow points
SPOTS = ["mine_mouth", "ore_hall", "steel_field", "waste_far", "sinkhole"]
# story-sites.json border.memories id -> mark (the order of the old road: milestone first, the chain link last)
MEMORIES = {"milestone": "memory_0", "lamp_fallen": "memory_1", "toll_bar": "memory_2", "sealed_crate": "memory_3",
            "statue_head": "memory_4", "shrine": "memory_5", "grave": "memory_6", "chain_link": "memory_7"}
WRECK_KINDS = ["CART", "SHIELD", "CAMP", "TALLY", "SKULL", "FORGE", "BANNER", "BLADE"]


# ================================================================================================ small tools
def r1(v):
    return round(float(v), 1)


def emit(obj, ind=0, out=None):
    """A small YAML writer: nested dicts, lists of scalars, scalars. Keys keep their order."""
    out = [] if out is None else out
    pad = " " * ind
    for k, v in obj.items():
        if isinstance(k, str) and k.startswith("#"):
            for line in (v if isinstance(v, list) else [v]):
                out.append(pad + "# " + line)
        elif isinstance(v, dict):
            out.append("%s%s:" % (pad, k))
            emit(v, ind + 2, out)
        elif isinstance(v, (list, tuple)):
            out.append("%s%s:" % (pad, k))
            for item in v:
                out.append("%s- %s" % (pad, scalar(item)))
        else:
            out.append("%s%s: %s" % (pad, k, scalar(v)))
    return out


def scalar(v):
    if isinstance(v, bool):
        return "true" if v else "false"
    if isinstance(v, (int, np.integer)):
        return str(int(v))
    if isinstance(v, (float, np.floating)):
        return repr(round(float(v), 3))
    s = str(v)
    if s == "" or re.search(r"[:#'\"\[\]{},&*!|>%@`]", s) or s != s.strip() or re.fullmatch(r"-?[0-9.]+|true|false|null|~", s):
        return '"%s"' % s.replace("\\", "\\\\").replace('"', '\\"')
    return s


def write(path, text):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as fh:
        fh.write(text if text.endswith("\n") else text + "\n")


def loc(x, y, z, yaw=None):
    d = {"world": WORLD, "x": r1(x), "y": r1(y), "z": r1(z)}
    if yaw is not None:
        d["yaw"] = r1(yaw)
        d["pitch"] = 0.0
    return d


def xyz(x, y, z):
    return {"x": r1(x), "y": r1(y), "z": r1(z)}


class Isle:
    """The built island: marks, notes, fields and blocks, and the tests a spot must pass."""

    def __init__(self, out):
        self.d = check.Dump(out)
        self.marks = self.d.isle["marks"]
        self.notes = self.d.isle["notes"]
        self.lamps = self.d.isle["lamps"]
        self.f = self.d.f
        self.stages = {n["name"]: n for n in self.notes if n["key"] == "stage"}
        self.bad = []

    def mark(self, name):
        return self.marks[name]

    def land(self, x, z):
        ix, iz = int(math.floor(x)) - P.X0, int(math.floor(z)) - P.Z0
        return 0 <= ix < P.SX and 0 <= iz < P.SZ and bool(self.f["land"][iz, ix])

    def top(self, x, z):
        """The highest block of a column that is not air, light or a barrier (None over the void)."""
        d = self.d
        x, z = int(math.floor(x)), int(math.floor(z))
        col = np.asarray(d.bl[:, z - d.z0, x - d.x0])
        solid = ~self._airy[col]
        ys = np.nonzero(solid)[0]
        return int(ys[-1]) + d.y0 if len(ys) else None

    @property
    def _airy(self):
        if not hasattr(self, "_airy_lut"):
            self._airy_lut = self.d.lut(lambda b, s: b in ("air", "cave_air", "void_air", "light", "barrier"))
        return self._airy_lut

    def stands(self, what, x, y, z):
        """A player can be put here: a floor under the feet (a slab or a stair counts), two cells free."""
        d = self.d
        bx, bz = int(math.floor(x)), int(math.floor(z))
        by = int(math.floor(y))
        on_slab = y != by                                               # feet at .5: the slab shares the feet's cell
        feet = by + 1 if on_slab else by
        floor = d.name(bx, feet - 1, bz)
        ok = d.inside(bx, feet, bz) and d.free(bx, feet, bz) and d.free(bx, feet + 1, bz) \
            and not d.free(bx, feet - 1, bz)
        if not ok:
            self.bad.append("%s at %.1f %.1f %.1f: %s over %s" % (what, x, y, z, d.name(bx, feet, bz), floor))
        return ok

    def crown(self, x, y, z, lo=24.0, hi=80.0):
        """The top of the tallest tree that can be seen from a spot (eyes at 1.6): where a swarm would hang."""
        t = self.f["trees"]
        d2 = (t[:, 0] + 0.5 - x) ** 2 + (t[:, 2] + 0.5 - z) ** 2
        near = t[(d2 >= lo * lo) & (d2 <= hi * hi)]
        tops = {}
        for tx, ty, tz in near:
            if ty > tops.get((int(tx), int(tz)), -999):
                tops[(int(tx), int(tz))] = int(ty)
        d = self.d
        for (tx, tz), ty in sorted(tops.items(), key=lambda kv: (-kv[1], kv[0])):
            top = self.top(tx, tz)
            goal = (tx + 0.5, top + 1.5, tz + 0.5)
            eye = (x, y + 1.6, z)
            n = int(max(abs(goal[i] - eye[i]) for i in range(3)) * 2) + 1
            if all(d.free(*[int(math.floor(eye[i] + (goal[i] - eye[i]) * k / float(n))) for i in range(3)])
                   for k in range(1, n)):
                return [goal[0], goal[1], goal[2]]
        self.bad.append("no tree crown in sight of %.0f %.0f %.0f" % (x, y, z))
        return None

    def near(self, x, y, z, reach=3):
        """The spot itself if a player can stand there, else the nearest cell on the same floor that takes one
        (a quest's arrow must not end inside a banner pole)."""
        bx, by, bz = int(math.floor(x)), int(math.floor(y)), int(math.floor(z))
        d = self.d
        best = None
        for dx in range(-reach, reach + 1):
            for dz in range(-reach, reach + 1):
                for dy in (0, 1, -1):
                    c = (bx + dx, by + dy, bz + dz)
                    if d.inside(*c) and d.free(*c) and d.free(c[0], c[1] + 1, c[2]) and not d.free(c[0], c[1] - 1, c[2]):
                        k = (dx * dx + dz * dz + abs(dy) * 0.5, dx, dz)
                        if best is None or k < best[0]:
                            best = (k, c)
                        break
        if best is None:
            return x, y, z
        c = best[1]
        return c[0] + 0.5, float(c[1]), c[2] + 0.5


def name_of(d, x, y, z):
    return d.name(int(math.floor(x)), int(math.floor(y)), int(math.floor(z)))


# ================================================================================================ the Hub
def hub_config(I, rows):
    spawns = {}
    for cid, mark, name, text in CAMPS:
        x, y, z, yaw = I.mark(mark)
        I.stands("camp " + cid, x, y, z)
        spawns[cid] = {"location": loc(x, y, z, yaw)}
        if name:
            spawns[cid]["display-name"] = name
            spawns[cid]["description"] = text
        rows.append(("camp", cid, "%.1f %.1f %.1f" % (x, y, z), "yaw %.0f" % yaw, name or ""))
    for cid, mark, name, text, icon in NEW_CAMPS:
        x, y, z, yaw = I.mark(mark)
        I.stands("camp " + cid, x, y, z)
        spawns[cid] = {"display-name": name, "description": text, "icon": icon, "slot": 25,
                       "unlocked-by-default": False, "discover-radius": 30.0, "location": loc(x, y, z, yaw)}
        rows.append(("camp (new)", cid, "%.1f %.1f %.1f" % (x, y, z), "yaw %.0f" % yaw, name))
    pads = {}
    for isle, (out_id, home_id, _) in PADS.items():
        m = I.mark("leap_" + isle)
        x1, y, z1, x2, _, z2 = m["pad"]
        for x in range(x1, x2 + 1):
            for z in range(z1, z2 + 1):
                if I.d.name(x, y, z) != "slime_block":
                    I.bad.append("pad %s: %d %d %d is %s, not slime" % (out_id, x, y, z, I.d.name(x, y, z)))
        lx, ly, lz = m["landing"]
        I.stands("landing " + home_id, lx, ly, lz)
        tx, ty, tz = m["target"]
        pads[out_id] = {"min": {"x": x1, "y": y, "z": z1}, "max": {"x": x2, "y": y, "z": z2},
                        "target": xyz(tx, ty, tz)}
        # the way home lands in the court behind the Leap's gate; a target is one above where feet come down
        pads[home_id] = {"target": xyz(lx, ly + 1.0, lz)}
        rows.append(("pad", out_id, "%d %d %d .. %d %d %d" % (x1, y, z1, x2, y, z2), "slime; to %.1f %.1f %.1f" % (tx, ty, tz),
                     m["title"]))
        rows.append(("pad home", home_id, "%.1f %.1f %.1f" % (lx, ly + 1.0, lz), "target (feet land at y %d)" % ly, m["title"]))
    head = [
        "AetherionHub config.yml on mmo-r: what the new main island changes. A deep patch: only the keys named here",
        "change; every other key of the live file (icons, slots, speeds, cooldowns, the isles' own camps) stays.",
        "Written by AetherionHub/tools/mainisle/places.py from the built island. Do not edit by hand.",
        "ore_ridge: the Assayer and the Slag Poet stand in Southridge now, 16 blocks from the `mines` camp. Keep one",
        "camp there (retire ore_ridge) unless Robb wants both. timber_yard is a new camp (a proposal).",
        "A pad's box is its slime (IslandLaunchPads reads the slime under the feet). arc-height is searched at boot.",
    ]
    text = "\n".join("# " + h for h in head) + "\n" + "\n".join(emit({"start-spawn": "capital", "spawns": spawns,
                                                                     "island-pads": {"pads": pads}}))
    return text


def mainland_names(I, rows):
    """MainlandNames.PLACES: the fallback names of the plate. The drawn places of items-places.yml come first; these
    are the same circles, so the plate is right even on a server without that file."""
    out = []
    summit = I.mark("summit")
    out.append({"name": "The High Bell", "x": r1(summit[0]), "z": r1(summit[2]), "radius": 26, "minY": 180})
    for name, x, z, r in P.DISTRICTS:
        if name.endswith("Leap"):
            continue                                                    # the pads name themselves (padName)
        out.append({"name": name, "x": x, "z": z, "radius": r, "minY": -1000})
    return out


def origin(I, rows):
    sx, sy, sz, _ = I.mark("spawn_capital")
    circles = {}
    for name, x, z, r in P.DISTRICTS:
        circles.setdefault(DISTRICT_OF[name], []).append("%d %d %d" % (x, z, r))
    districts = {}
    for did, name, colour, icon, sound, anchor, tagline in DISTRICTS:
        if anchor:
            m = I.mark(anchor)
            m = m["landing"] if isinstance(m, dict) else m
            at = "%.1f %d %.1f" % (m[0], m[1], m[2])
        else:
            x, z = [int(v) for v in circles[did][0].split()[:2]]
            at = "%.1f %d %.1f" % (x + 0.5, I.top(x, z) + 1, z + 0.5)
        districts[did] = {"name": name, "color": "§" + colour, "icon": icon, "tagline": tagline,
                          "circles": circles[did], "anchor": at, "soundscape": sound}
    landmarks = {}
    for lid, name, district, mark, radius, icon, blurb in LANDMARKS:
        m = I.mark(mark)
        if isinstance(m, dict):
            m = m["landing"] if "landing" in m else m["centre"]
        landmarks[lid] = {"name": name, "district": district, "at": "%.1f %d %.1f" % (m[0], m[1], m[2]),
                          "radius": radius, "icon": icon, "blurb": blurb}
        rows.append(("landmark", lid, "%.1f %d %.1f" % (m[0], m[1], m[2]), "r %d, %s" % (radius, district), name))
    for b in I.mark("bridges"):
        lid = re.sub(r"[^a-z]+", "_", b["name"].lower()).strip("_")
        landmarks[lid] = {"name": b["name"], "district": "", "at": "%.1f %d %.1f" % (b["x"], b["y"] + 1, b["z"] + 0.5),
                          "radius": 8, "icon": "STONE_BRICK_STAIRS" if b["kind"] == "stone" else "SPRUCE_FENCE",
                          "blurb": ""}
        rows.append(("bridge", lid, "%.1f %d %.1f" % (b["x"], b["y"] + 1, b["z"] + 0.5), b["kind"], b["name"]))
    vistas = {}
    for vid, name, mark in VISTAS:
        x, y, z, yaw = I.mark(mark)
        I.stands("vista " + vid, x, y, z)
        vistas[vid] = {"name": name, "at": "%.1f %s %.1f" % (x, ("%g" % y), z), "radius": 4.0, "look-yaw": yaw}
        rows.append(("vista", vid, "%.1f %g %.1f" % (x, y, z), "looks yaw %.0f" % yaw, name))
    bells = {}
    for bid, name, mark in BELLS:
        x, y, z = [int(math.floor(v)) for v in I.mark(mark)[:3]]
        if I.d.name(x, y, z) != "bell":
            I.bad.append("bell %s: %d %d %d is %s" % (bid, x, y, z, I.d.name(x, y, z)))
        bells[bid] = {"name": name, "at": "%d %d %d" % (x, y, z)}
        rows.append(("bell", bid, "%d %d %d" % (x, y, z), "block", name))
    gx, gy, gz, tx, ty, tz = I.mark("summit_glide")
    path = glide_path(I, (gx, gy, gz), (tx, ty, tz), (sx, sy, sz))
    fx, fy, fz = I.mark("fountain")
    hx, hy, hz, hyaw = I.mark("spawn_summit")
    wx, wy, wz, wyaw = I.mark("spawn_whisperwood")
    doc = {
        "enabled": True, "world": WORLD,
        "footprint": {"min-x": P.X0 - 8, "max-x": P.X0 + P.SX + 7, "min-z": P.Z0 - 8, "max-z": P.Z0 + P.SZ + 7},
        "quiet-until-spawn": "capital",
        "#rescue": "the edge rescue contradicts the vanilla-fall rule (a fall off the island kills): off",
        "rescue": {"enabled": False},
        "districts": districts, "landmarks": landmarks,
        "#waystones": ["none: the camps and the four pads are the island's fast travel (nine camps on 750 blocks).",
                       "The three glowcap_* marks in the Capwood belong to the side quest Night Light."],
        "waystones": {},
        "vistas": vistas, "bells": bells,
        "#updrafts": "none: the summit is walked (summit_path); the glide is the way down",
        "updrafts": {},
        "flights": {"summit_glide": {"name": "Summit Glide", "to": "Lullvane", "trigger": "rift",
                                     "at": "%.1f %g %.1f" % (gx, gy, gz), "radius": 1.4, "speed": 2.2,
                                     "path": ["%.1f %.1f %.1f" % p for p in path]}},
        "spawns": {"summit": {"at": "%.1f %g %.1f %g 0" % (hx, hy, hz, hyaw), "discover-radius": 18},
                   "whisperwood": {"at": "%.1f %g %.1f %g 0" % (wx, wy, wz, wyaw), "discover-radius": 30}},
        "fountain": {"center": "%.1f %g %.1f" % (fx, fy, fz), "radius": 7},
        "events": {"lantern-festival": {"center": "%.1f %g %.1f" % (fx, fy + 4, fz), "radius": 30},
                   "aurora": {"center": "%d %d %d" % (P.PEAK[0], 236, P.PEAK[1])},
                   "starfall": {"center": "%d 215 %d" % (int(sx), int(sz))},
                   "petal-storm": {"centers": ["%.1f %g %.1f" % (sx, sy + 2, sz), "196.5 80 -340.5"]},
                   "harbour-fog": {"center": "40.5 %d -330.5" % (P.SEA + 3), "radius": 60},
                   "rainbow": {"center": "%.1f %g %.1f" % (sx, sy, sz)}},
        "#bay": "the living bay (airship, cranes, skiffs) was bound to the old harbour: off until it is redone",
        "bay": {"enabled": False},
        "softlight": {"exclude": ["borderlands", "kings_reach"]},
    }
    head = ["What the Origin layer keeps on the new main island (decision D4: fewer, placed on purpose). A draft of the",
            "map-bound parts of AetherionHub origin.yml; emitters, the cast's presets and the curiosities are not here",
            "(they belong to the layer's rebuild). Written by places.py from the built island.",
            "Kept: 14 districts, %d landmarks, %d vistas, %d real bells, the Summit Glide, the Court Fountain, two camps."
            % (len(landmarks), len(vistas), len(bells)),
            "Gone: glowcap waystones, updrafts, the skyways, the Crag Glide, the edge rescue, tale chests, the bay."]
    return "\n".join("# " + h for h in head) + "\n" + "\n".join(emit(doc))


def glide_path(I, start, over, spawn):
    """The Summit Glide: off the plinth, out over the lowland, down onto the court. Every leg is tested for air."""
    gx, gy, gz = start
    tx, ty, tz = over
    sx, sy, sz = spawn
    # up over the parapet first (the wall is a block and a half), then out
    pts = [(gx, gy + 0.3, gz), (gx, gy + 1.8, gz), (gx + 6.0, gy + 3.5, gz - 1.0),
           ((gx + tx) / 2, max(gy, ty) + 6.0, (gz + tz) / 2),
           (tx, ty, tz), (sx, sy + 12.0, sz), (sx, sy + 1.0, sz), (sx, sy, sz)]
    d = I.d
    for a, b in zip(pts, pts[1:]):
        n = int(max(abs(b[i] - a[i]) for i in range(3)) * 2) + 1
        for k in range(n + 1):
            p = [a[i] + (b[i] - a[i]) * k / float(n) for i in range(3)]
            for dy in (0, 1):
                c = (int(math.floor(p[0])), int(math.floor(p[1])) + dy, int(math.floor(p[2])))
                if d.inside(*c) and not d.free(*c):
                    I.bad.append("summit glide: %s in the way at %d %d %d" % ((d.name(*c),) + c))
                    break
            else:
                continue
            break
    return [(r1(x), r1(y), r1(z)) for x, y, z in pts]


# ================================================================================================ Quests
def cast_groups():
    """id -> group of IsleCast.SEATS (the ids Quests seats by itself; every other id is an npcs.yml placement)."""
    path = os.path.join(REPO, "AetherionQuests", "src", "main", "java", "de", "aetherion", "quests", "isle", "IsleCast.java")
    text = open(path, encoding="utf-8").read()
    return {m.group(1): m.group(2) for m in re.finditer(r'seat\("([a-z_]+)",[^)]*?"([a-z]+)"\)', text)}


def quests(I, rows):
    groups = cast_groups()
    npcs, table = {}, []
    for name in check.ROSTER:
        n = I.stages.get(name)
        if n is None:
            I.bad.append("no stage for " + name)
            continue
        x, y, z, yaw = n["x"] + 0.5, float(n["y"]), n["z"] + 0.5, YAW[n.get("facing") or "south"]
        I.stands("npc " + name, x, y, z)
        npcs[name] = {"world": WORLD, "x": x, "y": y, "z": z, "yaw": yaw, "pitch": 0.0}
        table.append({"id": name, "x": x, "y": y, "z": z, "yaw": yaw, "facing": n.get("facing") or "south",
                      "seated_by": "IsleCast" if name in groups else "npcs.yml", "group": groups.get(name, "")})
        rows.append(("npc", name, "%.1f %g %.1f" % (x, y, z), "faces %s (yaw %.0f)" % (n.get("facing"), yaw),
                     "IsleCast " + groups[name] if name in groups else "npcs.yml"))
    extra = sorted(set(I.stages) - set(check.ROSTER))
    old = sorted(set(groups) - set(I.stages))
    spots = {}
    for isle, (_, _, key) in PADS.items():
        x1, y, z1, x2, _, z2 = I.mark("leap_" + isle)["pad"]
        spots[key] = {"world": WORLD, "x": (x1 + x2 + 1) / 2.0, "y": y + 1.0, "z": (z1 + z2 + 1) / 2.0}
    for key in SPOTS:
        x, y, z = I.near(*I.mark(key)[:3])
        I.stands("spot " + key, x, y, z)
        spots[key] = {"world": WORLD, "x": x, "y": float(y), "z": z}
    for key, s in spots.items():
        rows.append(("road spot", key, "%.1f %g %.1f" % (s["x"], s["y"], s["z"]), "", ""))
    errands = []
    bridges = {b["name"]: b for b in I.mark("bridges")}
    for errand, spot, ref, what in ERRANDS:
        at = None
        if ref:
            kind, _, name = ref.partition(":")
            if kind == "mark" and name in I.marks:
                m = I.marks[name]
                at = [r1(v) for v in m[:3]] + ([m[3]] if len(m) > 3 and isinstance(m[3], list) else [])
            elif kind == "stage" and name in I.stages:
                n = I.stages[name]
                at = [n["x"] + 0.5, n["y"], n["z"] + 0.5]
            elif kind == "bridge":
                b = bridges[name]
                at = [r1(b["x"]), b["y"] + 1, b["z"] + 0.5]
            elif kind == "gate":                                        # under the arch, on the road
                gx, gz, _ = P.GATES[name]
                at = list(I.near(gx + 0.5, float(I.f["H"][gz - P.Z0, gx - P.X0]) + 1.0, gz + 0.5))
                I.stands("errand %s.%s" % (errand, spot), *at)
            elif kind == "crown":
                m = I.marks[name]
                at = [r1(v) for v in m[:3]] + [I.crown(m[0], m[1], m[2])]
        errands.append({"errand": errand, "spot": spot, "at": at, "from": ref, "note": what})
        rows.append(("errand", errand + "." + spot, " ".join("%g" % v for v in at[:3]) if at else "nothing built",
                     ref or "", what))
    rounds = [{"name": k[len("lamp_round_"):], "at": I.marks[k]} for k in sorted(I.marks) if k.startswith("lamp_round_")]
    head = ["AetherionQuests config.yml: the section road-spots (new: today the spots are QuestHint.SPOT_DEFAULTS in",
            "code). The soft arrows of the strands and MineWay read it. Put in with AetherionMining/tools/isle/apply_config.py."]
    road = "\n".join("# " + h for h in head) + "\n" + "\n".join(emit({"road-spots": spots}))
    head = ["AetherionQuests npcs.yml: where every NPC of the island stands now. A deep patch: x, y, z, yaw, pitch of",
            "each id change, its name, quest, dialog and service stay. Ids that IsleCast seats by itself are in here",
            "too (quests-cast.json says which): its SEATS table and its FINGERPRINT blocks must follow, or it seats",
            "them on the old coordinates again. Each spot is a stage: about 7 wide and 4 high of open air, floor before it."]
    npc_text = "\n".join("# " + h for h in head) + "\n" + "\n".join(emit({"npcs": npcs}))
    cast = {"npcs": table, "stages_without_a_live_id": extra, "isle_cast_ids_without_a_stage": old,
            "errands": errands, "lamp_round": rounds,
            "note": "isle_cast_ids_without_a_stage are seats of IsleCast.SEATS that have no place on the new island "
                    "(they are not in the live game's roster any more): drop them from SEATS."}
    return road, npc_text, cast


# ------------------------------------------------------------------------------------------------ walking rounds
NO_FLOOR = ("_fence", "_fence_gate", "_wall", "_pane", "_bars", "_trapdoor", "_door", "_leaves", "_sign", "chain",
            "bell", "barrier", "water", "lantern", "farmland", "slime_block", "_carpet", "campfire")
ROUND_LEG = (4.0, 9.0)            # how far a round's next point lies
ROUND_OFF_NPC = 5.0               # a walker keeps this far from every other NPC's spot
ROUND_OFF_PROP = 0.9


def merchant_chest(I, rows, out_dir):
    """Where the merchant's sample chest goes (quest open_up: 'Open the merchant's sample chest'; today it stands
    two blocks beside him). The cell the chest itself takes: level with his feet on a whole block, open above, at
    his side and never before him (the talker stands there), clear of props. The chest is a real block with a tag,
    so it is not in the stage: a staff member sets it with the sample-chest placer on the block under this cell."""
    d = I.d
    st = I.stages["merchant"]
    hx, fy, hz = st["x"] + 0.5, int(st["y"]), st["z"] + 0.5
    fx, fz = {"south": (0, 1), "north": (0, -1), "east": (1, 0), "west": (-1, 0)}[st.get("facing") or "south"]
    pa = np.array([(q["x"], q["y"] + q.get("lift", 0.0), q["z"]) for q in
                   json.load(open(os.path.join(out_dir, "decor.json"), encoding="utf-8"))["props"]], float)
    best = None
    for dx in range(-4, 5):
        for dz in range(-4, 5):
            bx, bz = st["x"] + dx, st["z"] + dz
            x, z = bx + 0.5, bz + 0.5
            way = math.hypot(x - hx, z - hz)
            if not 1.9 <= way <= 3.7 or ((x - hx) * fx + (z - hz) * fz) / way > 0.3:
                continue
            floor = d.name(bx, fy - 1, bz)
            if d.free(bx, fy - 1, bz) or floor.endswith(NO_FLOOR + ("_slab", "_stairs")) or floor in NO_FLOOR:
                continue
            if d.name(bx, fy, bz) != "air" or d.name(bx, fy + 1, bz) not in ("air", "light"):
                continue
            if (np.hypot(pa[:, 0] - x, pa[:, 2] - z) < 1.3)[(pa[:, 1] > fy - 1.0) & (pa[:, 1] < fy + 2.5)].any():
                continue
            if any(n != "merchant" and math.hypot(v["x"] + 0.5 - x, v["z"] + 0.5 - z) < 4.0 for n, v in I.stages.items()):
                continue
            back = sum(not d.free(bx + ax, fy, bz + az) for ax, az in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            score = (abs(way - 2.2), -back)                             # two blocks off, as today
            if best is None or score < best[0]:
                best = (score, bx, bz)
    if best is None:
        I.bad.append("merchant: no cell for the sample chest beside him")
        return None
    _, bx, bz = best
    rows.append(("chest", "merchant_chest", "%d %d %d" % (bx, fy, bz), "%.1f from the merchant" %
                 math.hypot(bx + 0.5 - hx, bz + 0.5 - hz), "quest open_up; set by hand with the sample-chest placer"))
    return {"world": WORLD, "x": bx, "y": fy, "z": bz, "on": d.name(bx, fy - 1, bz),
            "note": "the cell of the chest block. MerchantChestService keeps its own file (merchant-chest.yml): "
                    "take the old row out (world|248|64|-355), then right-click the block under this cell with "
                    "the sample-chest placer. Chest blocks are not in the stage: the tag sits in the block's own data."}


def round_ids():
    """The ids IsleRounds.ROUTES gives a round today, in its order."""
    path = os.path.join(REPO, "AetherionQuests", "src", "main", "java", "de", "aetherion", "quests", "isle", "IsleRounds.java")
    return re.findall(r'Map\.entry\("([a-z_]+)"', open(path, encoding="utf-8").read())


def rounds(I, rows, out_dir):
    """A short walk for every NPC that had one on the old island: its stage, then two or three points on the same
    floor. IsleRounds' own rule, measured here: every leg standable the whole way and level, no water, a body's
    width clear of blocks and props, away from the other NPCs. Walked out and back."""
    d = I.d
    props = [(q["x"], q["y"] + q.get("lift", 0.0), q["z"]) for q in
             json.load(open(os.path.join(out_dir, "decor.json"), encoding="utf-8"))["props"]]
    pa = np.array(props, float) if props else np.zeros((0, 3))
    spots = {n: (v["x"] + 0.5, float(v["y"]), v["z"] + 0.5) for n, v in I.stages.items()}

    def cell_ok(bx, fy, bz):
        if not d.inside(bx, fy, bz):
            return False
        floor = d.name(bx, fy - 1, bz)
        if d.free(bx, fy - 1, bz) or floor.endswith(NO_FLOOR) or floor in NO_FLOOR:
            return False
        feet = d.name(bx, fy, bz)                                       # flowers and grass are walked through
        if not d.free(bx, fy, bz) or feet in ("water", "barrier") or feet.startswith(("tall_", "large_")):
            return False
        return d.name(bx, fy + 1, bz) in ("air", "light")

    def point_ok(x, fy, z, me):
        for dx, dz in ((0, 0), (0.3, 0.3), (-0.3, 0.3), (0.3, -0.3), (-0.3, -0.3)):
            if not cell_ok(int(math.floor(x + dx)), fy, int(math.floor(z + dz))):
                return False
        if len(pa):
            near = (np.hypot(pa[:, 0] - x, pa[:, 2] - z) < ROUND_OFF_PROP) & (pa[:, 1] > fy - 1.0) & (pa[:, 1] < fy + 2.2)
            if near.any():
                return False
        return all(n == me or math.hypot(sx - x, sz - z) >= ROUND_OFF_NPC or abs(sy - fy) > 4
                   for n, (sx, sy, sz) in spots.items())

    def leg(a, b, fy, me, climb):
        """The feet's height at b after walking there from a (at fy), or None: level, or on open ground one block
        up or down in a step where `climb` allows it."""
        n = int(math.hypot(b[0] - a[0], b[1] - a[1]) / 0.25) + 1
        for k in range(1, n + 1):
            x, z = a[0] + (b[0] - a[0]) * k / n, a[1] + (b[1] - a[1]) * k / n
            for y in ((fy, fy + 1, fy - 1) if climb else (fy,)):
                if point_ok(x, y, z, me):
                    fy = y
                    break
            else:
                return None
        return fy

    def walk(name, climb):
        st = I.stages[name]
        home = (st["x"] + 0.5, st["z"] + 0.5)
        fx, fz = {"south": (0, 1), "north": (0, -1), "east": (1, 0), "west": (-1, 0)}[st.get("facing") or "south"]
        pts, ys = [home], [int(st["y"])]
        for _ in range(3):
            a = pts[-1]
            best = None
            for dx in range(-9, 10):
                for dz in range(-9, 10):
                    b = (math.floor(a[0]) + dx + 0.5, math.floor(a[1]) + dz + 0.5)
                    way = math.hypot(b[0] - a[0], b[1] - a[1])
                    if not ROUND_LEG[0] <= way <= ROUND_LEG[1]:
                        continue
                    if any(math.hypot(b[0] - q[0], b[1] - q[1]) < 3.5 for q in pts):
                        continue
                    if math.hypot(b[0] - home[0], b[1] - home[1]) > 12.0:
                        continue
                    ux, uz = (b[0] - a[0]) / way, (b[1] - a[1]) / way
                    # the first leg runs along the front (the talker stands before the NPC, not beside it); a later
                    # leg turns off the one before it
                    if len(pts) == 1:
                        turn = 1.0 - abs(ux * fx + uz * fz)
                    else:
                        px, pz = pts[-1][0] - pts[-2][0], pts[-1][1] - pts[-2][1]
                        pl = math.hypot(px, pz)
                        turn = 1.0 - abs(ux * px + uz * pz) / pl
                    if turn < 0.35:
                        continue
                    k = (round(-turn - 0.04 * abs(way - 6.0), 3), b[1], b[0])
                    if best is not None and k >= best[0]:
                        continue
                    y = leg(a, b, ys[-1], name, climb)
                    if y is not None and abs(y - ys[0]) <= 2:
                        best = (k, b, y)
            if best is None:
                break
            pts.append(best[1])
            ys.append(best[2])
        return pts, ys

    out, none, climbs = {}, [], []
    for name in round_ids():
        if name not in I.stages:
            continue
        pts, ys = walk(name, False)
        if len(pts) < 2:                                                # a slope: steps of one block are a walk too
            pts, ys = walk(name, True)
            if len(pts) >= 2:
                climbs.append(name)
        if len(pts) < 2:
            none.append(name)
            continue
        out[name] = [[x, float(y), z] for (x, z), y in zip(pts, ys)]
        rows.append(("round", name, " -> ".join("%.1f %d %.1f" % (q[0], y, q[1]) for q, y in zip(pts, ys)),
                     "%d legs" % (len(pts) - 1), "over steps" if name in climbs else "level"))
    return {"routes": out, "over_steps": climbs, "no_walk_found": none,
            "note": "IsleRounds.ROUTES for the new island: the first point is the NPC's stage (a round is only walked "
                    "while the NPC stands within 3 blocks of it). Every leg is standable the whole way with a body's "
                    "width free, %.1f clear of every prop and %.0f of every other NPC's spot; level, except the ids "
                    "in over_steps, who stand on a slope and take single steps of one block. Ids of the old table "
                    "that are not in here have no stage any more (stall_crumb, stall_tack, stall_brine, bait_theory, "
                    "gate_warden) or are listed under no_walk_found. Computed on the blocks, never seen walked."
                    % (ROUND_OFF_PROP, ROUND_OFF_NPC)}


# ================================================================================================ Items
def habitats(I, rows):
    strict = {}
    for i, (x, z, r) in enumerate(P.STRICT, 1):
        strict["main_%d" % i] = {"world": WORLD, "x": float(x), "z": float(z), "radius": float(r)}
    zones = {}
    for kind, name, x, z, r in P.HABITATS:
        key = str(uuid.uuid5(NS, "habitat/" + name))
        y = I.top(x, z)
        if y is None:                                                   # a disk centred off the rim: the nearest ground
            y = P.SEA
        zones[key] = {"#": "%s: %s" % (kind, name), "habitat": kind, "world": WORLD, "x": x + 0.5, "y": float(y + 1),
                      "z": z + 0.5, "radius": int(r)}
        rows.append(("habitat", name, "%.1f %d %.1f" % (x + 0.5, y + 1, z + 0.5), "r %d" % r, kind))
    head = ["AetherionItems pet-habitats.yml for the new main island: the whole file (the old island's 31 zones go).",
            "Inside a strict area everyday pets come only from a painted zone; where zones overlap the smaller wins.",
            "Zone keys are fixed UUIDs (the service keeps only UUID keys); no marker: the service sets its own stands.",
            "The Borderlands are not painted (their pets come from areas.yml). No desert: the island has none.",
            "The Mining Isle's own zone (eldervale, if it is in the live file) is not ours: carry it over.",
            "Written by places.py from plan.HABITATS and plan.STRICT; check.py measures every disk's ground."]
    return "\n".join("# " + h for h in head) + "\n" + "\n".join(emit({"strict-areas": strict, "zones": zones}))


def enclosing(points):
    """A small circle round the points (Ritter, then shrunk by walking the centre): x, z, radius."""
    pts = np.asarray(points, float)
    c = pts.mean(axis=0)
    for _ in range(400):
        d = np.hypot(*(pts - c).T)
        far = pts[d.argmax()]
        c = c + (far - c) * 0.02
    return float(c[0]), float(c[1]), float(np.hypot(*(pts - c).T).max())


def ground_table(I):
    """The Borderlands' ground: 0 outside, 1 the wall, the Mustering Yard and the graveyard (on the land, nothing
    spawns, nobody is hunted), 2.. inside, the value minus 1 being the blocks to the nearest column that is not
    inside. The reach beyond the Last Gate is outside. Not a flood: the wall's line is the plan's."""
    f = I.f
    use, landm = f["use"], f["land"]
    ZI, XI = np.mgrid[P.Z0:P.Z0 + P.SZ, P.X0:P.X0 + P.SX]
    wall = (use == land.WALLLINE) & (XI >= P.WALL_X - 12) & (ZI >= P.WALL_Z - 12)
    # the plan's lines close what the gates leave open
    line = ((np.abs(ZI - P.WALL_Z) <= 1) & (XI >= P.WALL_X - 1)) | ((np.abs(XI - P.WALL_X) <= 1) & (ZI >= P.WALL_Z - 1)) \
        | ((np.abs(XI - P.LAST_X) <= 1) & (ZI >= P.WALL_Z))
    barrier = (wall | line) & landm
    inside = landm & ~barrier & (XI > P.WALL_X) & (ZI > P.WALL_Z) & (XI < P.LAST_X)
    lab, n = ndimage.label(inside)
    cx, cy, cz = I.mark("cinder_camp")
    k = lab[int(cz) - P.Z0, int(cx) - P.X0]
    assert k > 0, "Cinder's camp is not inside the wall"
    inside = lab == k
    # the yard and the graveyard: the level ground the watch keeps (use YARD), but not Cinder's camp
    yard = (use == land.YARD) & inside
    ylab, _ = ndimage.label(yard)
    camp = ylab[int(cz) - P.Z0, int(cx) - P.X0]
    yard &= ylab != camp if camp else True
    vx, vz = I.stages["vex"]["x"] + 0.5, I.stages["vex"]["z"] + 0.5
    yard |= inside & (np.hypot(XI + 0.5 - vx, ZI + 0.5 - vz) <= 27.5)
    inside &= ~yard
    one = (barrier | yard) & landm
    dist = ndimage.distance_transform_edt(inside)
    code = np.zeros(inside.shape, np.uint8)
    code[one] = 1
    code[inside] = np.minimum(255, 1 + np.maximum(1, np.round(dist[inside]))).astype(np.uint8)
    zs, xs = np.nonzero(code)
    x0, x1, z0, z1 = int(xs.min()) - 8, int(xs.max()) + 8, int(zs.min()) - 8, int(zs.max()) + 8
    x0, z0 = max(x0, 0), max(z0, 0)
    x1, z1 = min(x1, P.SX - 1), min(z1, P.SZ - 1)
    table = code[z0:z1 + 1, x0:x1 + 1]
    head = b"BLG1" + struct.pack(">iiii", x0 + P.X0, z0 + P.Z0, table.shape[1], table.shape[0])
    return head + table.tobytes(), (x0 + P.X0, z0 + P.Z0, table), inside, code


def items(I, rows, out):
    d = I.d
    blob, (gx0, gz0, table), inside, code = ground_table(I)
    with open(os.path.join(out, "items-borderlands-ground.bin"), "wb") as fh:
        fh.write(blob)
    from PIL import Image
    img = np.zeros(table.shape + (3,), np.uint8)
    img[table == 0] = (20, 60, 30)
    img[table == 1] = (150, 40, 40)
    img[(table >= 2) & (table - 1 < 6)] = (200, 140, 60)
    img[table - 1 >= 6] = (255, 230, 150)
    Image.fromarray(img).resize((table.shape[1] * 2, table.shape[0] * 2), Image.NEAREST).save(
        os.path.join(out, "items-borderlands-ground.png"))

    def at(x, z):
        i, j = int(math.floor(x)) - gx0, int(math.floor(z)) - gz0
        return int(table[j, i]) if 0 <= i < table.shape[1] and 0 <= j < table.shape[0] else 0

    # ---- what must lie inside, on the land, outside
    for name in ["cinder_camp", "steel_field", "altar", "toll_house", "ribcage", "waste_far", "holdout",
                 "kings_plinth", "sinkhole", "crypt_gate"] + ["wreck_%d" % i for i in range(8)] + \
            ["memory_%d" % i for i in range(1, 6)]:
        m = I.mark(name)
        if at(m[0], m[2]) < 2:
            I.bad.append("ground table: %s (%.0f %.0f) is not inside (code %d)" % (name, m[0], m[2], at(m[0], m[2])))
    for name in ["crypt", "kings_tomb", "veil_window"]:
        m = I.mark(name)
        if at(m[0], m[2]) == 0:
            I.bad.append("ground table: the Crypt's %s lies under outside ground" % name)
    x1, z1, x2, z2, _ = I.mark("crypt_zone")
    under = sum(1 for x in range(x1, x2 + 1) for z in range(z1, z2 + 1) if at(x, z) == 0 and crypt_air(d, x, z))
    if under:
        I.bad.append("ground table: %d columns of the Crypt's rooms lie under outside ground" % under)
    vex = I.stages["vex"]
    for name, m in (("vex", (vex["x"], 0, vex["z"])), ("watch_graves", I.mark("watch_graves"))):
        if at(m[0], m[2]) != 1:
            I.bad.append("ground table: %s is not yard (code %d)" % (name, at(m[0], m[2])))
    for name in ["memory_6", "memory_7", "moorings", "colosseum_pad", "spawn_mines", "leap_mining", "spawn_capital"]:
        m = I.mark(name)
        m = m["landing"] if isinstance(m, dict) else m
        if at(m[0], m[2]) != 0:
            I.bad.append("ground table: %s is not outside (code %d)" % (name, at(m[0], m[2])))
    probe = I.mark("wreck_0")
    # ---- the disk of the mob zone and of the area: round everything inside the wall
    zs, xs = np.nonzero(code >= 1)
    edge = ndimage.binary_erosion(code >= 1) ^ (code >= 1)
    ez, ex = np.nonzero(edge)
    cx, cz, cr = enclosing(np.stack([ex + P.X0 + 0.5, ez + P.Z0 + 0.5], axis=1))
    cx, cz, cr = round(cx) + 0.5, round(cz) + 0.5, int(math.ceil(cr)) + 2
    ys = I.f["H"][inside]
    low_out = []
    for name in ("moorings", "memory_7", "causeway_west"):
        m = I.mark(name)
        if math.hypot(m[0] - cx, m[2] - cz) <= cr:
            low_out.append(name)
    if low_out:
        I.bad.append("the Borderlands disk covers the low reach (%s): y <= 55 there would count as Crypt" % ", ".join(low_out))
    # what the one disk takes in that is not Borderlands (a circle cannot follow a wall): Opus must know
    reach = []
    for name, x, z, r in P.DISTRICTS:
        gap = math.hypot(x - cx, z - cz) - cr
        if name != "The Borderlands" and gap < r and at(x, z) == 0:
            reach.append("%s (%d blocks of its circle)" % (name, min(2 * r, int(r - gap))))
    npcs_in = sorted(n for n, st in I.stages.items()
                     if math.hypot(st["x"] + 0.5 - cx, st["z"] + 0.5 - cz) <= cr and at(st["x"], st["z"]) == 0)
    west = int(round(cx - cr))
    surface_max = int(np.percentile(ys, 99.5)) + 1
    zone = {"world": WORLD, "x": cx, "y": float(int(np.median(ys)) + 1), "z": cz, "radius": cr}
    rows.append(("mob zone", "borderlands", "%.1f %g %.1f" % (zone["x"], zone["y"], zone["z"]), "r %d" % cr,
                 "ground inside the wall y %d..%d (99.5%% <= %d)" % (int(ys.min()), int(ys.max()), surface_max - 1)))
    # ---- areas.yml
    ZI0, XI0 = np.mgrid[P.Z0:P.Z0 + P.SZ, P.X0:P.X0 + P.SX]
    px, py, pz = I.mark("colosseum_pad")
    areas = {"zones": {
        str(uuid.uuid5(NS, "area/colosseum")): {"type": "colosseum", "world": WORLD, "x": px, "y": float(py), "z": pz,
                                                "radius": 33},
        "b2c3d4e5-f6a7-4890-b123-456789abcdef": dict(type="borderlands", **zone)}}
    # the Shabby Mine: a ball (this type is no flat disk) round the adit, the galleries and the ore hall. Ore
    # trolls crawl from any ore inside it, ShabbyMineGuard keeps hostiles out of it, the Surveyor's tip fires in it
    sm = I.mark("shabby_mine")
    (mx, my, mz), mr = sm["centre"], int(sm["radius"])
    areas["zones"][str(uuid.uuid5(NS, "area/shabby_mine"))] = {
        "type": "shabby_mine", "world": WORLD, "x": mx + 0.5, "y": float(my), "z": mz + 0.5, "radius": mr}
    ore = d.lut(lambda b, s: b.endswith("_ore"))
    cells = d.where(ore)
    ox, oy, oz = cells[:, 0], cells[:, 1], cells[:, 2]
    far = np.hypot(np.hypot(ox - mx, oz - mz), oy + 0.5 - my) > mr
    if len(ox) == 0 or far.any():
        I.bad.append("shabby_mine zone: %d of %d ore blocks lie outside the ball" % (int(far.sum()), len(ox)))
    for name in ("mine_mouth", "ore_hall"):
        m = I.mark(name)
        if math.dist((m[0], m[1], m[2]), (mx + 0.5, my, mz + 0.5)) > mr - 2:
            I.bad.append("shabby_mine zone: %s is not inside the ball" % name)
    ring = np.hypot(XI0 + 0.5 - mx - 0.5, ZI0 + 0.5 - mz - 0.5) <= mr + 2
    if (ring & (code >= 1)).any():
        I.bad.append("shabby_mine zone: the ball reaches Borderlands ground (its guard would clear the monsters)")
    rows.append(("area", "shabby_mine", "%.1f %g %.1f" % (mx + 0.5, my, mz + 0.5), "r %d (ball)" % mr,
                 "%d ore blocks, all inside" % len(ox)))
    head = ["AetherionItems areas.yml for the new main island: the whole file.",
            "colosseum: ColosseumArena writes this zone itself from its constants (PAD, RADIUS) at boot; listed so the",
            "file is right from the first start. borderlands: today's live file has none. With it the nether pets",
            "(Aethermobs PetBorderlands), the Borderlands' ambience bed and the plate's fallback name get the land;",
            "MobZoneService pulls the mob disk onto it. One disk round everything inside the Long Watch, ending",
            "short of the low reach. A circle cannot follow a wall: it reaches west to x %d and takes in %s." % (
                west, ", ".join(reach) or "nothing else"),
            "Monsters are safe (the ground table decides), but everything that asks only the disk is not: see",
            "items-constants.json, BorderlandsDisk. No marker ids: the service sets its own label stands.",
            "shabby_mine: today's live file has none either (so the mine's guard, the Surveyor's tip and the trolls",
            "from the rarer ores are asleep). A ball, not a disk: adit, galleries and ore hall, no Borderlands ground."]
    areas_text = "\n".join("# " + h for h in head) + "\n" + "\n".join(emit(areas))
    head = ["AetherionItems mob-zones.yml: the Borderlands disk on the new land (a deep patch: the zone keeps its key",
            "and profile, drop its old marker id). The Mining Isle's zone (eldervale) is not touched."]
    mob_text = "\n".join("# " + h for h in head) + "\n" + "\n".join(emit(
        {"zones": {"a1b2c3d4-e5f6-4789-a012-3456789abcde": dict(zone, profile="borderlands")}}))
    # ---- pens
    pens = {}
    for p in I.mark("pens"):
        I.stands("pen " + p["name"], p["x"], p["y"], p["z"])
        pens["barn_" + p["name"]] = {"world": WORLD, "x": p["x"], "y": float(p["y"]), "z": p["z"],
                                    "radius": p["radius"], "animal": p["animal"], "count": p["count"]}
        rows.append(("pen", "barn_" + p["name"], "%.1f %g %.1f" % (p["x"], p["y"], p["z"]), "r %g" % p["radius"],
                     "%d %s" % (p["count"], p["animal"])))
    pens_text = "# AetherionItems animal-pens.yml: Clucksworth's eight stock pens. The whole file.\n" + \
        "\n".join(emit({"pens": pens}))
    # ---- the plate's names: every block of the island has one
    places = {}
    for pid, name, mask in lands(I, border_waters(I, code >= 1)):
        places[pid] = {"name": name, "world": WORLD, "points": outline(mask, 7)}
    ZI, XI = np.mgrid[P.Z0:P.Z0 + P.SZ, P.X0:P.X0 + P.SX]
    for name, x, z, r in P.DISTRICTS:                                   # the small places lie on top as circles
        if name not in SPOT_NAMES:
            continue
        pid = re.sub(r"[^a-z]+", "_", name.lower()).strip("_")
        if name == "The Colosseum":                                     # with its forecourt, and cut off at the wall
            r = COLOSSEUM_NAME_R
            disk = (np.hypot(XI + 0.5 - x, ZI + 0.5 - z) <= r) & ~(code >= 1)
            places[pid] = {"name": name, "world": WORLD, "points": outline(disk, 4)}
            continue
        places[pid] = {"name": name, "world": WORLD, "radius": float(r), "points": ["%.1f %.1f" % (x, z)]}
    for name, x, z, rx, rz in PLATE_SPOTS:
        pid = re.sub(r"[^a-z]+", "_", name.lower()).strip("_")
        places[pid] = {"name": name, "world": WORLD,
                       "points": ["%.1f %.1f" % (x + rx * math.cos(a * math.pi / 12.0), z + rz * math.sin(a * math.pi / 12.0))
                                  for a in range(24)]}
    # with its own shore water, and two blocks over the wall's outer face: the lands outside meet it without a seam
    places["the_borderlands"] = {"name": "The Borderlands", "world": WORLD,
                                 "points": outline(ndimage.binary_dilation(border_waters(I, code >= 1), iterations=2), 5)}
    summit = I.mark("summit")
    places["the_high_bell"] = {"name": "The High Bell", "world": WORLD, "radius": 26.0,
                               "points": ["%.1f %.1f" % (summit[0], summit[2])], "min-y": 180.0}
    x1, z1, x2, z2, top = I.mark("crypt_zone")
    places["the_crypt"] = {"name": "The Crypt", "world": WORLD,
                           "points": ["%d %d" % p for p in ((x1, z1), (x2, z1), (x2, z2), (x1, z2))],
                           "max-y": float(top)}
    head = ["AetherionItems places.yml (the place plate, top right): the new island as drawn places. The whole file",
            "(mmo-r has no drawn places today). A drawn place comes before every other name and the smaller one wins.",
            "The lands are outlines that share the whole island between them (each grows from its district's circle",
            "until it meets its neighbour; a town reaches half as far as a wood), with %d blocks of sea round the" % SEA_REACH,
            "shore, so no block of the island reads Wilderness. On top: the four Leaps and the Colosseum as circles,",
            "Heronmere (the marsh pond behind Clucksworth) as an ellipse,",
            "the Borderlands as an outline along the Long Watch and the rim, the Crypt as a box under y %d, the" % top,
            "summit as a circle from y 180 up. names_at() in places.py redraws the plate's own rule to prove it."]
    places_text = "\n".join("# " + h for h in head) + "\n" + "\n".join(emit({"places": places}))
    grid, names = names_at(places)
    bare = I.f["land"] & (grid < 0)
    if bare.any():
        zs, xs = np.nonzero(bare)
        I.bad.append("%d blocks of land have no name on the plate (first at %d %d)" % (
            bare.sum(), xs[0] + P.X0, zs[0] + P.Z0))
    for st_name, st in I.stages.items():                                # an NPC's plate must say where it lives
        g = grid[st["z"] - P.Z0, st["x"] - P.X0]
        rows.append(("npc's plate", st_name, "%d %d" % (st["x"], st["z"]), "", names[g] if g >= 0 else "NONE"))
    for k, nm in enumerate(names):
        n = int((I.f["land"] & (grid == k)).sum())
        rows.append(("plate", nm, "", "%d blocks of land" % n, ""))
    I.name_grid = (grid, names)
    # ---- Crypt sign
    gx, gy, gz = I.mark("crypt_gate")
    holo = "# AetherionItems crypt-holograms.yml: the sign over the Crypt's gate at the Sinkhole's rim (one, as today).\n" \
           "holograms:\n- x: %.1f\n  y: %.2f\n  world: %s\n  z: %.1f\n  id: %s" % (
               gx, gy + 1.85, WORLD, gz, uuid.uuid5(NS, "crypt/hologram"))
    # ---- story sites
    src = os.path.join(REPO, "AetherionItems", "src", "main", "resources", "story-sites.json")
    story = json.load(open(src, encoding="utf-8"))
    for mem in story["border"]["memories"]:
        x, y, z, yaw = I.mark(MEMORIES[mem["id"]])
        mem["x"], mem["y"], mem["z"], mem["yaw"] = x, float(y), z, yaw
        rows.append(("king's road", mem["id"], "%.1f %g %.1f" % (x, y, z), "yaw %.0f" % yaw, "code %d" % at(x, z)))
    # ---- constants
    wrecks = []
    for i, kind in enumerate(WRECK_KINDS):
        x, y, z, yaw = I.mark("wreck_%d" % i)
        bx, bz = int(math.floor(x)), int(math.floor(z))
        wrecks.append({"id": i, "x": bx, "y": int(y) - 1, "z": bz, "yaw": yaw, "kind": kind,
                       "java": "new Site(%d, %d, %d, %d, %gf, Kind.%s, ...)" % (i, bx, int(y) - 1, bz, yaw, kind)})
        rows.append(("wreck", "%d %s" % (i, kind), "%d %d %d" % (bx, int(y) - 1, bz), "ground block, yaw %.0f" % yaw,
                     "code %d" % at(x, z)))
    ax, ay, az = I.mark("altar")
    fx, fy, fz, fr = I.mark("rite_floor")
    if d.name(int(fx), int(fy), int(fz)) != "light_gray_concrete_powder":
        I.bad.append("the altar's block at %d %d %d is %s" % (fx, fy, fz, d.name(int(fx), int(fy), int(fz))))
    ccx, ccy, ccz = I.mark("cinder_camp")
    const = {
        "ColosseumArena": {"PAD_X": px, "PAD_Y": float(py), "PAD_Z": pz, "SPAWN_Y": float(py), "RADIUS": 33,
                           "note": "the sand is level at y %d (feet) for 24 blocks round the pad; RADIUS is an int: 33 "
                                   "holds the whole building (its wall stands 32.5 out) and puts whoever is set back "
                                   "at 35.5, on the apron's level paving (checked 34 to 36 out all round)" % py},
        "BorderlandsRiteService": {"ALTAR_X": ax, "ALTAR_Y": float(fy), "ALTAR_Z": az,
                                   "note": "ALTAR_Y is the powder block's own y; the floor of the Rite Ring is level "
                                           "with it, radius %.1f" % fr},
        "BorderlandsGround": {"vex": [vex["x"] + 0.5, vex["y"], vex["z"] + 0.5], "YARD_RADIUS": 28.0,
                              "CAMP_X": ccx, "CAMP_Z": ccz, "CAMP_RADIUS": 16.0,
                              "LAND_PROBE_X": int(math.floor(probe[0])), "LAND_PROBE_Z": int(math.floor(probe[2])),
                              "table": "items-borderlands-ground.bin -> AetherionItems/src/main/resources/"
                                       "borderlands-ground.bin (%d x %d from %d %d, %d columns inside)"
                                       % (table.shape[1], table.shape[0], gx0, gz0, int((table >= 2).sum())),
                              "note": "the yard's breastwork runs 26.5 from Vex; the table marks the yard and the "
                                      "graveyard 1, so nothing spawns there whatever the radius; "
                                      "BorderlandsGroundTest names old coordinates and must be rewritten"},
        "MobZoneService": {"SURFACE_MAX_Y": surface_max, "CRYPT_CEILING_Y": 55,
                           "note": "surface monsters need a top block above 55 and at most SURFACE_MAX_Y: inside the "
                                   "wall the ground block lies at y %d..%d. The Crypt's rooms are all below y %d "
                                   "(floor 36), so CRYPT_CEILING_Y stays." % (int(ys.min()), int(ys.max()), top)},
        "WildlifeLooks": tiers(I),
        "BossGrounds.FIXED": {"world": [ax, float(fy), az, 30.0, 30.0],
                              "note": "Core BossGrounds: the first fixed ground is the powder altar's round (no animals "
                                      "or pets where a boss is fought); it names the old altar 237.5 60 231.5"},
        "BorderlandsDisk": {
            "x": cx, "z": cz, "radius": cr, "west_reach_x": west, "takes_in": reach, "npcs_inside_it": npcs_in,
            "must": "ask the ground table as well as the disk: MobZoneService.containsBorderlands and AreaService's "
                    "BORDERLANDS zone should hold only where BorderlandsGround's table is not 0 (wall, yard, land "
                    "and the Crypt under it). Otherwise, outside the wall but inside the disk: BorderlandsLightPass "
                    "sets LIGHT 12 into every dim roofed cell at boot (the Colosseum's vaults, the Shabby Mine, "
                    "houses of Southridge), the ambience bed amb.borderlands plays wherever no nearer area zone "
                    "lies, NaturalSpawnGuard treats the ground as Borderlands, and below y 55 the plate would say "
                    "Crypt where no drawn place names the spot."},
        "PatrolWrecks.SITES": wrecks,
        "QuestHint.SPOT_DEFAULTS": "see quests-road-spots.yml (the same keys)",
        "MainlandNames.PLACES": "see hub-mainland-names.json",
        "IsleCast.SEATS": "see quests-cast.json",
    }
    return {"items-pet-habitats.yml": habitats(I, rows), "items-areas.yml": areas_text,
            "items-mob-zones.patch.yml": mob_text, "items-animal-pens.yml": pens_text,
            "items-places.yml": places_text, "items-crypt-holograms.yml": holo}, story, const


# the districts that are a spot, not a land: circles on top of the lands
SPOT_NAMES = {"Angler's Leap", "Farmer's Leap", "Miner's Leap", "Forager's Leap", "The Colosseum"}
# small places that are no district and still have their name on the plate, drawn as an ellipse over the land round
# them: (name, x, z, x radius, z radius). Heronmere: the marsh pond behind Clucksworth (wilds.SEDGE, round islewalk:
# Robb, 2026-12-18, "der Teich hinter Clucksworth braucht einen schoenen Gebietsnamen")
PLATE_SPOTS = [("Heronmere", -204, 226, 33.0, 22.0)]
TOWNS = {"Lullvane", "Anker Harbour", "Gullrest", "Seawatch Head", "Mirror Mere", "King's Reach"}
SEA_REACH = 24
REACH_Z = 232                                                       # the Last Gate stands at z 256
COLOSSEUM_NAME_R = 48                                               # the building is 32.5, the forecourt reaches 46


def reach(XI, ZI):
    """King's Reach: what lies beyond the Last Gate, south-east of it."""
    return (XI >= P.LAST_X) & (ZI >= REACH_Z)


def border_waters(I, border):
    """The Borderlands with the sea at their own shore: water whose nearest land is theirs, west of the Last Gate."""
    landm = I.f["land"]
    _, (iz, ix) = ndimage.distance_transform_edt(~landm, return_indices=True)
    ZI, XI = np.mgrid[P.Z0:P.Z0 + P.SZ, P.X0:P.X0 + P.SX]
    sea = ~landm & ndimage.binary_dilation(landm, iterations=SEA_REACH) & border[iz, ix] & ~reach(XI, ZI)
    return border | sea


def lands(I, border):
    """Share the island out between its districts: a block belongs to the district whose circle it lies in, or
    else to the one whose rim is nearest; a town's rim counts double, so the open country goes to the woods, the
    farms and the mountain. The Borderlands (the ground table) are not shared. Yields id, name, mask; a land the
    wall or the sea cuts in two comes as two."""
    ZI, XI = np.mgrid[P.Z0:P.Z0 + P.SZ, P.X0:P.X0 + P.SX]
    seeds = [d for d in P.DISTRICTS if d[0] not in SPOT_NAMES and d[0] != "The Borderlands"]
    score = np.full((len(seeds),) + ZI.shape, 1e9)
    for k, (name, x, z, r) in enumerate(seeds):
        out = np.hypot(XI + 0.5 - x, ZI + 0.5 - z) - r
        if name == "Lullvane":                                          # the town is what its wall holds
            out = -I.f["capital_sd"]
            r = 0.01
        # inside a circle the smaller place wins (as on the plate), of two alike the deeper
        score[k] = np.where(out <= 0, -1000.0 + r + out / max(r, 1.0) * 0.01,
                            out * (2.0 if name in TOWNS else 1.0))
        if name == "King's Reach":                                      # the reach is what lies beyond the Last Gate
            score[k][~reach(XI, ZI)] = 1e9
    own = score.argmin(axis=0)
    shore = ndimage.binary_dilation(I.f["land"], iterations=SEA_REACH)
    for k, (name, x, z, r) in enumerate(seeds):
        mask = (own == k) & shore & ~border
        lab, n = ndimage.label(mask)
        sizes = ndimage.sum(mask, lab, range(1, n + 1)) if n else []
        part = 0
        for j in np.argsort(sizes)[::-1]:
            if sizes[j] < 60:
                continue
            part += 1
            pid = re.sub(r"[^a-z]+", "_", name.lower()).strip("_") + ("" if part == 1 else "_%d" % part)
            # three blocks over the line: neighbours overlap (the smaller wins) and never leave a seam between them
            yield pid, name, ndimage.binary_dilation(lab == j + 1, iterations=3) & ~border


def names_at(places):
    """The plate's own rule (PlaceMap.at) on the island's grid: of the drawn places that hold a block's middle the
    one with the smallest ground wins. Height bands are left out (the High Bell, the Crypt). -1: no name."""
    from PIL import Image, ImageDraw
    todo = []
    for pid, pl in places.items():
        if "min-y" in pl or "max-y" in pl:
            continue
        pts = [tuple(float(v) for v in q.split()) for q in pl["points"]]
        if pl.get("radius"):
            area = math.pi * pl["radius"] ** 2
        else:
            area = abs(sum((pts[i - 1][0] + pts[i][0]) * (pts[i - 1][1] - pts[i][1]) for i in range(len(pts)))) / 2.0
        todo.append((area, pl["name"], pts, pl.get("radius")))
    names = sorted({t[1] for t in todo})
    grid = np.full((P.SZ, P.SX), -1, np.int16)
    ZI, XI = np.mgrid[P.Z0:P.Z0 + P.SZ, P.X0:P.X0 + P.SX]
    for area, name, pts, radius in sorted(todo, key=lambda t: -t[0]):   # the biggest first, the smaller over it
        if radius:
            hit = np.hypot(XI + 0.5 - pts[0][0], ZI + 0.5 - pts[0][1]) <= radius
        else:
            S = 4                                                      # four samples a block, the middle decides
            im = Image.new("1", (P.SX * S, P.SZ * S), 0)
            ImageDraw.Draw(im).polygon([((x - P.X0) * S, (z - P.Z0) * S) for x, z in pts], fill=1)
            hit = np.asarray(im, bool)[S // 2::S, S // 2::S]
        grid[hit] = names.index(name)
    return grid, names


def tiers(I):
    """Items WildlifeLooks splits the Borderlands' surface along one line: from Vex towards a far landmark
    (SERAPHINE_X/Z, today a spot of the old waste). Up to the altar's foot on that line (+10) is the first tier,
    past it the waste's second and third. The new land must fall the same way: camp, field and altar first tier,
    the toll house, the far waste and the Sinkhole not."""
    vex = I.stages["vex"]
    vx, vz = vex["x"] + 0.5, vex["z"] + 0.5
    far = I.mark("last_gate")
    al = I.mark("altar")
    ax, az = far[0] - vx, far[2] - vz
    n = math.hypot(ax, az)
    ux, uz = ax / n, az / n
    foot = (al[0] - vx) * ux + (al[2] - vz) * uz + 10.0
    side = {}
    for name, first in (("cinder_camp", True), ("steel_field", True), ("altar", True), ("toll_house", False),
                        ("waste_far", False), ("ribcage", False), ("holdout", False), ("sinkhole", False),
                        ("kings_plinth", False)):
        m = I.mark(name)
        along = (m[0] - vx) * ux + (m[2] - vz) * uz
        side[name] = "T1" if along <= foot else "T2/T3"
        if (along <= foot) != first:
            I.bad.append("tiers: %s falls on the wrong side of the altar's line (%.0f against %.0f)" % (name, along, foot))
    gate = I.mark("vex_gate")
    if (gate[0] - vx) * (al[0] - vx) + (gate[2] - vz) * (al[2] - vz) >= 0:
        I.bad.append("tiers: Vex's Gate does not lie behind Vex on the line to the altar (behindVexGate)")
    return {"SERAPHINE_X": far[0], "SERAPHINE_Z": far[2], "falls": side,
            "note": "the far end of the tier line: the Last Gate (today 495.5 322.5, a spot of the old waste that "
                    "now lies on the King's Causeway; the split would still fall right with it, the name would "
                    "not). The fallback Vex centre in this class (161.5 58 73.5) is only used until the NPC is "
                    "found; set it to the new stage. behindVexGate (Vex to altar line) holds: the gate lies behind him."}


def crypt_air(d, x, z):
    """This column holds a room of the Crypt (air between y 36 and 50)."""
    return any(d.free(x, y, z) for y in range(37, 46)) and not d.free(x, 60, z)


def outline(mask, step=9):
    """The outer line of a region as a list of 'x z' points, thinned to corners a few blocks apart."""
    filled = ndimage.binary_fill_holes(ndimage.binary_closing(mask, iterations=2))
    lab, n = ndimage.label(filled)
    if n > 1:
        sizes = ndimage.sum(filled, lab, range(1, n + 1))
        filled = lab == (int(np.argmax(sizes)) + 1)
    # walk the boundary (Moore neighbourhood)
    zs, xs = np.nonzero(filled)
    start = (int(zs[0]), int(xs[zs == zs[0]].min()))
    dirs = [(0, 1), (1, 1), (1, 0), (1, -1), (0, -1), (-1, -1), (-1, 0), (-1, 1)]
    path, cur, back = [start], start, 6
    for _ in range(40000):
        for k in range(8):
            dz, dx = dirs[(back + 1 + k) % 8]
            nz, nx = cur[0] + dz, cur[1] + dx
            if 0 <= nz < filled.shape[0] and 0 <= nx < filled.shape[1] and filled[nz, nx]:
                back = (back + 1 + k + 4) % 8
                cur = (nz, nx)
                break
        if cur == start:
            break
        path.append(cur)
    keep = [path[0]]
    for i, p in enumerate(path[1:-1], 1):
        if math.hypot(p[0] - keep[-1][0], p[1] - keep[-1][1]) >= step:
            keep.append(p)
    return ["%.1f %.1f" % (x + P.X0 + 0.5, z + P.Z0 + 0.5) for z, x in keep]


# ================================================================================================ others
def dungeons(I, rows):
    n = next(n for n in I.notes if n["key"] == "deepgate")
    rook = I.stages["rook"]
    px, py, pz = n["x"] + 0.5, n["y"] + 1.0, n["z"] + 0.5              # the note is the last stair; feet go on it
    I.stands("the Deepgate's foot", px, py, pz)
    # back from the dungeons: at the head of the stair, between Rook and the gate, looking out past him
    ax, ay, az = (rook["x"] + n["x"]) // 2 + 0.5, float(rook["y"]), rook["z"] + 0.5
    I.stands("arrival from the dungeons", ax, ay, az)
    yaw = YAW[rook.get("facing") or "south"]
    doc = {"hub-portal": {"enabled": True, "world": WORLD, "x": px, "y": py, "z": pz, "radius": 2.5,
                          "arrival": dict(loc(ax, ay, az, yaw))}}
    rows.append(("dungeon gate", "hub-portal", "%.1f %g %.1f" % (px, py, pz), "r 2.5 (the stair's foot, in the dark)", "the Deepgate"))
    rows.append(("dungeon gate", "arrival", "%.1f %g %.1f" % (ax, ay, az), "yaw %.0f" % yaw, "behind Rook, at the stair's head"))
    head = ["AetherionDungeons config.yml on mmo-r: the hub portal moves to the Deepgate under Lullvane's library",
            "(a deep patch). Today it is a sphere of 12 at -1 67 -204: on the new island that spot lies under the",
            "town's north quarter, so the old numbers must not stay. Rook stands before the gate (stage `rook`); the",
            "portal is the foot of the stair behind him, five steps down, where the gate goes dark.",
            "On mmo-d the return portal's arrival (return-portal.arrival) is read on mmo-r too: the same spot as here."]
    return "\n".join("# " + h for h in head) + "\n" + "\n".join(emit(doc)) + "\n" + "\n".join(emit(
        {"return-portal": {"arrival": dict(loc(ax, ay, az, yaw))}}))


def mining(I, rows):
    """AetherionMining's MineCrew in the Shabby Mine: the crew notes of mine.py (spot, facing, and for the hauler and
    the shoveller a second spot) as mine-scenes.crew.<id> and mine-scenes.crew-run.<id>."""
    crew, runs = {}, {}
    for n in sorted((n for n in I.notes if n["key"] == "crew"), key=lambda n: n["name"]):
        x, y, z = n["x"] + 0.5, float(n["y"]), n["z"] + 0.5
        I.stands("crew " + n["name"], x, y, z)
        yaw = YAW[n.get("facing") or "south"]
        crew[n["name"]] = "%g %g %g %g" % (x, y, z, yaw)
        what = "%s, facing %s" % (n.get("style"), n.get("facing"))
        if n.get("run"):
            rx, ry, rz = n["run"]
            runs[n["name"]] = "%g %g %g" % (rx + 0.5, float(ry), rz + 0.5)
            what += ", %s %s" % ("run to" if n.get("style") == "cart" else "tips into", runs[n["name"]])
        rows.append(("mine crew", n["name"], "%.1f %g %.1f" % (x, y, z), "yaw %.0f" % yaw, what))
    if not crew:
        I.bad.append("mine crew: no crew notes (mine.py CREW)")
    head = ["AetherionMining config.yml on mmo-r: the Shabby Mine's crew (MineCrew, 2026-12-17), a deep patch: only",
            "these keys are added, the Mining Isle's crew (bors, edda, jory, pip, marta, hanne, hale) stays as it is.",
            "Spots are \"x y z yaw\" in the isle world (mine-isle-footprint.world, `world` on mmo-r): feet on the",
            "floor, cell centres. crew-run: the far end of the hauler's run (the cart rolls there and back along",
            "level II's track), the cart the shoveller fills. The jar ships no default for these five: put this in",
            "when the island with the deep levels is live, then /mineisle dev scene:reload (or a restart). A spot",
            "that is not free in the world (floor, feet, head) is left empty and logged once."]
    doc = {"mine-scenes": {"crew": crew, "crew-run": runs}}
    return "\n".join("# " + h for h in head) + "\n" + "\n".join(emit(doc))


def ferry(I, rows):
    """The arrival film: the cog comes in from the north on the pier's axis. The lane must be open water for the
    whole hull (13 behind her anchor) the whole sail, and end well short of the pier and the moored ships."""
    water = I.f["water"]
    px, py, pz = I.mark("arrival_pier")
    lane_x = px
    sail = 30.0

    def wet(x, z, half=6):
        ix, iz = int(math.floor(x)) - P.X0, int(math.floor(z)) - P.Z0
        if not (half <= ix < P.SX - half and 0 <= iz < P.SZ):
            return False
        return bool((water[iz, ix - half:ix + half + 1] > 0).all()) and \
            all(I.d.name(int(x) + k, P.SEA, int(z)) == "water" and I.d.free(int(x) + k, P.SEA + 1, int(z))
                and I.d.free(int(x) + k, P.SEA + 6, int(z)) for k in range(-half, half + 1))

    # every start from which 13 behind her anchor and the whole sail are open water
    open_z = [z for z in range(P.Z0 + 20, int(pz) - 40)
              if all(wet(lane_x, zz) for zz in range(z - 14, z + int(sail) + 14))]
    if not open_z:
        I.bad.append("no open lane for the arrival film north of the pier")
        return ""
    # as the old film had it: she stops about 85 short of the quay (there: z -486 before a quay at -400.5), the
    # town in the picture; never nearer than the lane allows
    want = P.QUAY_Z - 85.5 - sail
    from_z = float(min(open_z, key=lambda z: abs(z - want)))
    bx, by, bz = I.mark("bell_wharf")
    doc = {"main": {"ferry": {"lane-x": lane_x, "from-z": from_z, "sea-y": float(P.SEA), "sail-blocks": sail,
                              "quay-z": P.QUAY_Z + 0.5, "harbour-x": bx, "harbour-y": float(by), "harbour-z": bz}}}
    rows.append(("arrival film", "lane", "%.1f %d %.1f" % (lane_x, P.SEA, from_z),
                 "sails %d south, stops %d short of the quay, %d short of the pier's head; open starts z %d..%d" % (
                     sail, int(P.QUAY_Z - (from_z + sail)), int(pz - 2 - (from_z + sail)), open_z[0], open_z[-1]),
                 "open water checked 13 wide"))
    rows.append(("arrival film", "bell", "%.1f %g %.1f" % (bx, by, bz), "harbour-x/y/z: the wharf bell tolls from here",
                 "quay-z %.1f: chunks up to the quay are sent before the mist lifts" % (P.QUAY_Z + 0.5)))
    # the film's second shot, as FerryArrival.spiralFrame flies it: a quarter turn down onto the capital spawn
    # (radius 58, height 72). Its whole path must be open air, a block to spare on every side
    sx, sy, sz, syaw = I.mark("spawn_capital")
    fx, fz = -math.sin(math.radians(syaw)), math.cos(math.radians(syaw))
    behind = math.atan2(-fz, -fx)
    hit = 0
    for i in range(421):
        u = i / 420.0
        k = 1.0 - (0.5 - 0.5 * math.cos(math.pi * u))
        th = behind - 0.25 * 2.0 * math.pi * k
        r, h = 58.0 * k ** 1.4, 1.62 + 72.0 * k ** 1.15
        x, y, z = sx + r * math.cos(th), sy + h, sz + r * math.sin(th)
        hit += any(I.d.inside(int(math.floor(x + a)), int(math.floor(y + b)), int(math.floor(z + c)))
                   and not I.d.free(int(math.floor(x + a)), int(math.floor(y + b)), int(math.floor(z + c)))
                   for a in (-1, 0, 1) for b in (-1, 0, 1) for c in (-1, 0, 1))
    if hit:
        I.bad.append("arrival film: the spiral onto the capital spawn passes through blocks (%d of 421 frames)" % hit)
    rows.append(("arrival film", "spiral", "%.1f %g %.1f" % (sx, sy, sz), "from %.0f above, 58 out to the %s" % (
        72.0, "north" if abs(math.sin(behind - 0.5 * math.pi) + 1) < 0.01 else "side"),
        "all 421 frames in open air, a block to spare" if not hit else "%d frames in blocks" % hit))
    head = ["AetherionTutorial config.yml on mmo-r, main.ferry: the arrival film in Anker Bay (a deep patch). The live",
            "file has no main.ferry keys today, so every value is the code's default, and every default is a spot of",
            "the old bay (lane 310, from -516, sea 60, harbour 301 66 -412, quay -400.5): all of them must be set.",
            "The cog comes in on the landing pier's axis and stops as far short of the quay as the old film did; the",
            "film then spirals onto the capital spawn (the Hub's `capital` camp; capital-x/y/z are only the fallback",
            "without a Hub). The lane is open water 13 wide the whole way. The picture itself was tuned on the old",
            "bay (lens offsets, spiral-radius 58, spiral-height 72): look at it once in a client."]
    return "\n".join("# " + h for h in head) + "\n" + "\n".join(emit(doc))


# ================================================================================================ the table to read
def overview(I, cfg):
    """places.png: the drafts drawn on the island, two blocks to three pixels. Left the plate's names as the plate
    decides them, the area disks, camps, pads and NPCs; right the pets' map (strict areas, painted zones)."""
    from PIL import Image, ImageDraw, ImageFont
    import yaml
    f = I.f
    H, water, landm = f["H"].astype(float), f["water"], f["land"]
    gz, gx = np.gradient(H)
    shade = np.clip(0.78 + (gx + gz) * 0.09, 0.45, 1.1)
    base = np.zeros(H.shape + (3,), float)
    base[...] = (34, 52, 74)
    tone = np.clip((H - 60) / 130.0, 0, 1)[..., None]
    ground = (118, 132, 96) * (1 - tone) + (176, 172, 160) * tone
    base[landm] = (ground * shade[..., None])[landm]
    base[(water > 0) & landm] = (62, 104, 140)
    use = f["use"]
    base[(use == land.ROAD) | (use == land.STREET) | (use == land.BRIDGE)] = (214, 200, 168)
    base[use == land.WALLLINE] = (70, 66, 66)
    S = 1.5
    img0 = Image.fromarray(np.clip(base, 0, 255).astype(np.uint8)).resize((int(P.SX * S), int(P.SZ * S)), Image.BILINEAR)
    try:
        font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 13)
        small = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 10)
    except OSError:
        font = small = ImageFont.load_default()

    def px(x, z):
        return (x - P.X0) * S, (z - P.Z0) * S

    def ring(dr, x, z, r, colour, width=2):
        (cx, cz), rr = px(x, z), r * S
        dr.ellipse([cx - rr, cz - rr, cx + rr, cz + rr], outline=colour, width=width)

    def label(dr, x, z, text, colour, fnt=None, dy=0):
        cx, cz = px(x, z)
        w = dr.textlength(text, font=fnt or font)
        dr.text((cx - w / 2 + 1, cz + dy + 1), text, fill=(0, 0, 0), font=fnt or font)
        dr.text((cx - w / 2, cz + dy), text, fill=colour, font=fnt or font)

    def load(name):
        return yaml.safe_load(open(os.path.join(cfg, name), encoding="utf-8"))

    # the plate's names as the plate decides them: one tint a name, the name at the middle of its biggest piece
    grid, names = I.name_grid
    tint = np.array([(250, 210, 90), (120, 220, 130), (110, 190, 250), (240, 140, 200), (250, 150, 90), (190, 160, 250),
                     (150, 240, 230), (235, 235, 235), (200, 240, 110), (250, 120, 120), (160, 200, 160), (230, 190, 150),
                     (140, 160, 250), (250, 230, 160), (170, 250, 170), (250, 170, 170), (200, 200, 120), (180, 220, 250)])
    lay = base.copy()
    for k in range(len(names)):
        m = grid == k
        lay[m] = lay[m] * 0.62 + tint[k % len(tint)] * 0.38
    edge = np.zeros(grid.shape, bool)
    edge[:-1] |= grid[:-1] != grid[1:]
    edge[:, :-1] |= grid[:, :-1] != grid[:, 1:]
    lay[edge] = (250, 250, 245)
    left = Image.fromarray(np.clip(lay, 0, 255).astype(np.uint8)).resize(img0.size, Image.BILINEAR)
    dr = ImageDraw.Draw(left)
    for k, nm in enumerate(names):
        lab, n = ndimage.label(grid == k)
        if not n:
            continue
        big = int(np.argmax(ndimage.sum(grid == k, lab, range(1, n + 1)))) + 1
        cz, cx = ndimage.center_of_mass(lab == big)
        label(dr, cx + P.X0, cz + P.Z0, nm, (255, 255, 255))
    for zid, z in load("items-areas.yml")["zones"].items():
        ring(dr, z["x"], z["z"], z["radius"], (255, 200, 60), 1)
        label(dr, z["x"], z["z"] + z["radius"] - 12, "area: " + z["type"], (255, 200, 60), small)
    hub = load("hub-config.patch.yml")
    for cid, c in hub["spawns"].items():
        x, z = c["location"]["x"], c["location"]["z"]
        cx, cz = px(x, z)
        dr.polygon([(cx, cz - 6), (cx + 5, cz + 4), (cx - 5, cz + 4)], fill=(240, 90, 200), outline=(0, 0, 0))
        label(dr, x, z, cid, (250, 170, 230), small, dy=5)
    for pid, pd in hub["island-pads"]["pads"].items():
        if "min" in pd:
            x, z = (pd["min"]["x"] + pd["max"]["x"] + 1) / 2.0, (pd["min"]["z"] + pd["max"]["z"] + 1) / 2.0
            cx, cz = px(x, z)
            dr.rectangle([cx - 5, cz - 5, cx + 5, cz + 5], fill=(90, 230, 120), outline=(0, 0, 0))
            tx, tz = pd["target"]["x"], pd["target"]["z"]
            n = math.hypot(tx - x, tz - z)
            dr.line([px(x, z), px(x + (tx - x) / n * 40, z + (tz - z) / n * 40)], fill=(90, 230, 120), width=2)
    for name, st in I.stages.items():
        cx, cz = px(st["x"] + 0.5, st["z"] + 0.5)
        dr.ellipse([cx - 2.5, cz - 2.5, cx + 2.5, cz + 2.5], fill=(255, 235, 90), outline=(0, 0, 0))
    dr.text((8, 6), "the plate's names as drawn in items-places.yml; the Borderlands' one disk and the Colosseum's "
            "(amber), camps (pink), pads (green), NPCs (yellow)", fill=(255, 255, 255), font=font)
    right = img0.copy()
    dr = ImageDraw.Draw(right)
    hab = load("items-pet-habitats.yml")
    for sid, z in hab["strict-areas"].items():
        ring(dr, z["x"], z["z"], z["radius"], (120, 130, 150), 1)
    tints = {}
    for zid, z in hab["zones"].items():
        kind = z["habitat"]
        if kind not in tints:
            k = len(tints)
            tints[kind] = tuple(int(c) for c in np.array(
                [(250, 210, 90), (120, 220, 130), (110, 190, 250), (240, 140, 200), (250, 150, 90), (190, 160, 250),
                 (150, 240, 230), (230, 230, 230), (200, 240, 110), (250, 120, 120), (160, 200, 160), (230, 190, 150)])[k % 12])
        ring(dr, z["x"], z["z"], z["radius"], tints[kind], 2)
        label(dr, z["x"], z["z"], kind, tints[kind], small)
    dr.text((8, 6), "pet habitats: strict areas (grey), painted zones by kind", fill=(255, 255, 255), font=font)
    both = Image.new("RGB", (left.width * 2 + 6, left.height), (0, 0, 0))
    both.paste(left, (0, 0))
    both.paste(right, (left.width + 6, 0))
    both.quantize(192).save(os.path.join(cfg, "places.png"), optimize=True)


def markdown(rows, const, I):
    out = ["# The new main island's places", "",
           "Written by `AetherionHub/tools/mainisle/places.py` from the built island; the files beside this one hold",
           "the same numbers in each plugin's own format. A y is where feet stand unless the line says block.", ""]
    kinds = []
    for r in rows:
        if r[0] not in kinds:
            kinds.append(r[0])
    for kind in kinds:
        out += ["## " + kind, "", "| id | at | | |", "|---|---|---|---|"]
        out += ["| %s | %s | %s | %s |" % (r[1], r[2], r[3], r[4]) for r in rows if r[0] == kind]
        out.append("")
    out += ["## Constants in Java", "", "```json", json.dumps(const, indent=1), "```", ""]
    return "\n".join(out)


def build(out_dir, cfg=OUT):
    I = Isle(out_dir)
    os.makedirs(cfg, exist_ok=True)
    rows = []
    write(os.path.join(cfg, "hub-config.patch.yml"), hub_config(I, rows))
    write(os.path.join(cfg, "hub-origin.draft.yml"), origin(I, rows))
    write(os.path.join(cfg, "hub-mainland-names.json"), json.dumps(mainland_names(I, rows), indent=1))
    road, npcs, cast = quests(I, rows)
    write(os.path.join(cfg, "quests-road-spots.yml"), road)
    write(os.path.join(cfg, "quests-npcs.patch.yml"), npcs)
    cast["merchant_chest"] = merchant_chest(I, rows, out_dir)
    write(os.path.join(cfg, "quests-cast.json"), json.dumps(cast, indent=1))
    write(os.path.join(cfg, "quests-rounds.json"), json.dumps(rounds(I, rows, out_dir), indent=1))
    import scenes                                                       # the scenes (scenes.json beside decor.json)
    book = scenes.build(out_dir, out_dir)                               # and the roles' posts life.py puts in days
    for wline in book.isle.warnings:
        I.bad.append("scenes: " + wline)
    import life                                                         # the people's days, posts and walks
    life.build(I, rows, out_dir, cfg)
    files, story, const = items(I, rows, cfg)
    for name, text in files.items():
        write(os.path.join(cfg, name), text)
    write(os.path.join(cfg, "items-story-sites.json"), json.dumps(story, indent=1, ensure_ascii=False))
    write(os.path.join(cfg, "items-constants.json"), json.dumps(const, indent=1))
    write(os.path.join(cfg, "dungeons-config.patch.yml"), dungeons(I, rows))
    write(os.path.join(cfg, "mining-config.patch.yml"), mining(I, rows))
    write(os.path.join(cfg, "tutorial-config.patch.yml"), ferry(I, rows))
    write(os.path.join(cfg, "places.md"), markdown(rows, const, I))
    overview(I, cfg)
    print("places: %d lines in %s" % (len(rows), os.path.relpath(cfg, REPO)))
    for b in I.bad:
        print("  BAD  " + b)
    print("places: %s" % ("0 bad" if not I.bad else "%d bad" % len(I.bad)))
    return not I.bad


if __name__ == "__main__":
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    ok = build(sys.argv[1], sys.argv[2] if len(sys.argv) > 2 else OUT)
    sys.exit(0 if ok else 1)
