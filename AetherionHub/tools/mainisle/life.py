"""The life of the main island's people (2026-12-17): where each NPC is over a Minecraft day, what work they do
there, and the walks between, all read from the built island. Writes, beside places.py's drafts:

  quests-life.json      AetherionQuests bundles it (life/quests-life.json) and drives its NPCs by it (LifeDirector):
                        every NPC's posts, the hours of its day, the work at each post, the walks between them,
                        the ambient cast (keepers and workers who give no quest), the small events, the prop codes
  quests-life-cast.yml  the ambient cast as a draft to read: who, where, what they say (the jar reads the json)
  life.md               the same as tables, for people

Robb, 2026-12-17: "es fühlt sich nie an, als wäre das wirklich DEREN spot", "sie sollen wirklich in ihr leben. Eigene
wirkliche kleine routinen. plätze und orte, sind passend belebt oder leer. kleine interaktive ereignisse", "am harbour
markt stände ... kein händler ?", "Tackle hat auch ein ganzes village, ohne das was passiert ?"

So: every NPC has a main post that is its own (its stage: the stall, desk, bench, workbench, boat or door it stands
at) and, unless it stays put by design (Miss Ledger, the keepers at their counters), one to three more over the day:
a second place of work, a break at a fountain, well or bench, the evening in the tavern or the inn, the night at home
behind its own door, or a night duty (the lamplighter's round, the watch). Each post names the work done there.

Version 2 (round islelife, 2026-12-17; PLAN.md section 6): Robb after his second walk: "jedes Haus eine lebende
Nutzung", "Temper ein Bett in seiner Schmiede", "Lampen an den langen Wegen, Laternenanzünder in der Dämmerung". So the
people's homes come from the roster (roster.py: the owner, the residents and the guests of every building, isle.json):
the nights are spent at home, asleep in its own bed (`"pose": "sleep"`, `"bed": [x, y, z, yaw]`) or by its own fire
(`"pose": "sit"`, `"seat"`); the quest NPCs inside their buildings never leave them (the service desks stay day and
night; Temper sleeps in his forge, his journeyman takes the night shift); every post a quest NPC can be clicked at
has the talk field's room (else the post goes); the new cast (people.py) works at its own counter, bench or gate; the
lamplighters light their lamps at dusk and put them out at dawn (`"lamp"`, `"lamp_on"`); the posts of the scenes'
roles (`<out>/config/scenes-roles.json`, scenes.py) are put into their actors' days.

Every post is a cell a body stands in (floor, two cells of air, off every prop); every walk is a path found on the
real floor, cell by cell (a body's width clear, off the props, through doors, one block up or down at most per step),
then pulled straight where the straight line stays on that floor. Nothing is measured by hand. Computed on the
blocks; the jar walks them only while a player is near enough to see it.

  python3 life.py <abs out dir of isle.py> [<config dir>] [--copy]   (places.py calls build(); --copy also writes
                                                                     the out dir's copy that check.py reads)
"""
import heapq
import itertools
import json
import math
import os
import sys

import numpy as np

import check
import people
import plan as P

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.normpath(os.path.join(HERE, "..", "..", ".."))
OUT = os.path.join(HERE, "out", "config")
ITEMS = os.path.join(REPO, "AetherionItems")
# the copy AetherionQuests bundles (written with the repo's out/config, so the jar always has the last places.py run)
BUNDLE = os.path.join(REPO, "AetherionQuests", "src", "main", "resources", "life")
WORLD = "world"
VERSION = 2

YAW = {"south": 0.0, "west": 90.0, "north": 180.0, "east": -90.0}
DIRS = {"north": (0, -1), "south": (0, 1), "west": (-1, 0), "east": (1, 0)}

NO_FLOOR = ("_fence", "_fence_gate", "_wall", "_pane", "_bars", "_trapdoor", "_door", "_leaves", "_sign", "chain",
            "bell", "barrier", "water", "lantern", "farmland", "slime_block", "_carpet", "campfire", "lava",
            "scaffolding", "cobweb", "sweet_berry_bush", "cactus", "magma_block", "fire")
ENDS = 1.45                       # a post's own furniture (desk, bench) is not in the way this near it
BODY = 0.32                       # half a body's width: its corners stand on floor
PROP_MARGIN = 0.12                # and it keeps this clear of every prop's footprint (a brush past a pot is fine)
OFF_PROP = 0.9                    # and its own centre this far from a prop's centre (places.py's rounds)
OFF_NPC = 1.6                     # a walk never goes through another NPC's spot
AMBIENT_OFF_STAGE = 6.0           # an ambient keeper stands this far from every quest NPC's stage (their talk room)
# whose shift an ambient worker takes: it works at the other's place only at hours the other sleeps (check_life
# verifies the hours never meet)
SHIFTS = {"journeyman": ("booster_tutor",)}
AMBIENT_APART = 4.0
PAD = 22                          # the search box around a walk's two ends
PAD_FAR = 56                      # and the wider one tried when that finds none (a gate off to the side)
FAR_EXPAND = 160000
# a doorway (the cells before, in and behind a door): a bench's end or a hanging sign over the door does not shut it
DOOR_MARGIN, DOOR_HEAD, DOOR_OFF = -0.15, 1.7, 0.6
MAX_PATH = 220                    # cells: a walk longer than this is no walk (the post is dropped)
MAX_EXPAND = 260000

# The day, in ticks (0 = 06:00, 6000 = noon, 12000 = dusk, 18000 = midnight); a slot is [from, to)
SLOTS = [
    ("dawn", 22500, 1000),
    ("morning", 1000, 6000),
    ("noon", 6000, 7200),
    ("afternoon", 7200, 11500),
    ("evening", 11500, 15500),
    ("night", 15500, 22500),
]

# ------------------------------------------------------------------------------------------------ the work
# What each work is, for the jar (LifeWork) and for people. "aux" works walk between the post and a second point.
ACTS = {
    "ledger": "writes in a ledger, head down, a page turned now and then",
    "count": "counts coins on the counter into a purse",
    "serve": "serves over the counter: a mug set down, a coin taken",
    "arrange": "arranges the wares on the counter, one by one",
    "carry": "carries a crate between two points and sets it down (aux)",
    "sack": "carries a sack on the shoulder between two points (aux)",
    "sweep": "sweeps with a broom, a few strokes, a step on",
    "hammer": "hammers at the anvil or the bench, sparks on the strike",
    "saw": "saws a plank on the trestle",
    "mend_sail": "mends a sail with needle and twine",
    "mend_net": "mends a net, knot by knot",
    "haul_net": "hauls a net in, hand over hand",
    "gut_fish": "guts fish on the table, the knife and the gulls",
    "fish_line": "fishes with a line: cast, wait, a bite, the catch into the basket",
    "light_lamp": "lights the lamp with the lighting pole",
    "ring_bell": "rings a hand bell",
    "announce": "reads the island's news from a scroll (the jar fills in what is true on the server)",
    "feed_hens": "scatters feed for the hens",
    "spyglass": "watches the sea through a spyglass",
    "paint": "paints at the easel",
    "chop": "splits logs at the block",
    "weigh": "weighs ore on the scale",
    "smoke_bees": "calms the bees with a smoker",
    "forage": "picks mushrooms into a basket, bending, never kneeling",
    "eat": "eats a bite (bread, a pie)",
    "drink": "drinks from a mug",
    "chat": "talks with the people around: a nod, a gesture",
    "music": "plays the lute",
    "read": "reads (a notice, a book, a letter)",
    "sharpen": "sharpens a blade on the grindstone",
    "polish": "polishes glass and brass",
    "look": "looks about",
    "draw": "draws a bucket of water at the fountain or the well",
    # round islewalk (2026-12-18): the lines man at the cog's berth and the shipwrights at the slip (ship_tools.py)
    "make_fast": "makes a ship fast: heaves on the line, then two turns round the bollard",
    "caulk": "caulks a seam: the iron in the left hand on the seam, three blows of the mallet, a hand along",
    "adze": "dresses a timber with the adze, slow heavy strokes, a chip off each",
    "plane": "smooths a plank with the plane, long even strokes",
    "bore": "bores a trenail hole with the auger",
    "tar": "tars a seam from the pitch pot",
}

# ------------------------------------------------------------------------------------------------ the cast
# A live NPC's life: its trade, the template of its day, the work at its main post, the things it works at nearby
# (note keys or marks, the nearest within reach is its second post), where its evening goes. "stay": never leaves its
# main post (it still works there). Ids that are not here keep their stage and the jar's old beats.
CAST = {
    # ---- Anker Harbour
    "egon": dict(trade="harbour steward", stay=True, main=["look", "ledger", "spyglass"]),
    "harbourmaster": dict(trade="harbourmaster", day="worker", main=["ledger", "spyglass"],
                          work=dict(near=["bollard", "anchor"], acts=["spyglass", "look"]), evening="tavern"),
    "town_crier": dict(trade="town crier", day="crier", main=["ring_bell", "announce"],
                       work=dict(near=["mark:fish_hall", "mark:bell_wharf", "fishtable"], acts=["ring_bell", "announce"]),
                       evening="tavern"),
    "lamp_lighter": dict(trade="lamplighter", day="lamps", main=["polish", "look"], evening="tavern"),
    "street_sweeper": dict(trade="street sweeper", day="sweeper", main=["sweep"], evening="tavern"),
    "crane_hand": dict(trade="crane hand", day="worker", main=["carry", "sack"],
                       work=dict(near=["hoist", "cargo", "crates"], acts=["carry", "look"]), evening="tavern"),
    "dockhand": dict(trade="dock hand", day="worker", main=["carry", "sack"],
                     work=dict(near=["crates", "baskets", "sacks"], acts=["sack", "carry"]), evening="tavern"),
    "dock_scaler": dict(trade="fish scaler", day="worker", main=["gut_fish", "look"],
                        work=dict(near=["fishtable"], acts=["gut_fish"]), evening="tavern"),
    "fishmonger": dict(trade="fishmonger", stay=True, main=["serve", "arrange", "gut_fish"]),
    "fry_gossip": dict(trade="fry cook and gossip", day="worker", main=["chat", "eat"],
                       work=dict(near=["fishtable", "mark:fish_hall"], acts=["chat", "look"]), evening="tavern"),
    "merchant": dict(trade="merchant", stay=True, main=["count", "arrange", "carry"]),
    "shanty_busker": dict(trade="busker", day="busker", main=["music", "look"], evening="tavern"),
    "rivet": dict(trade="shipwright", day="worker", main=["hammer", "saw"],
                  work=dict(near=["workbench", "timberstack", "mark:shipwright"], acts=["saw", "hammer"]),
                  evening="tavern"),
    "lighthouse_keeper": dict(trade="lighthouse keeper", stay=True, main=["polish", "spyglass", "look"]),
    # the harbour market's three stalls: NPCs of their own (QuestNPCRegistry: Crumb, Sela, Tack), IsleCast seats them
    "stall_crumb": dict(trade="baker", day="baker", main=["arrange", "serve", "count"]),
    "stall_brine": dict(trade="salt seller", day="keeper", main=["arrange", "serve", "count"]),
    "stall_tack": dict(trade="seller of odds and ends", day="keeper", main=["arrange", "count", "polish"]),
    # ---- Gullrest
    "fisher": dict(trade="fisherman", day="fisher", main=["mend_net", "look"],
                   work=dict(near=["netrack", "fishrack", "rowboat"], acts=["haul_net", "mend_net"]), evening="home"),
    # ---- Lullvane, the capital
    "ledger": dict(trade="registrar", stay=True, main=["ledger", "count"]),
    "isle_clerk": dict(trade="isle clerk", stay=True, main=["ledger", "read"]),
    "liquidator": dict(trade="crystal liquidator", stay=True, main=["count", "polish"]),
    "auction_house": dict(trade="auctioneer", stay=True, main=["ledger", "look"]),
    "bazaar": dict(trade="bazaar keeper", stay=True, main=["arrange", "count"]),
    "trader": dict(trade="trader", stay=True, main=["arrange", "serve", "count"]),
    "gear_trader": dict(trade="gear trader", stay=True, main=["arrange", "polish"]),
    "fence": dict(trade="fence", stay=True, main=["count", "look"]),
    "quartermaster": dict(trade="quartermaster", stay=True, main=["ledger", "arrange"]),
    "vince": dict(trade="casino host", stay=True, main=["count", "look"]),
    "bench_cynic": dict(trade="bench philosopher", day="idler", main=["read", "look"], evening="inn"),
    "bookie": dict(trade="bookie", day="worker", main=["ledger", "chat"], evening="inn"),
    "rook": dict(trade="chess hustler", day="idler", main=["read", "look"], evening="inn"),
    "larder": dict(trade="innkeeper", day="innkeeper", main=["sack", "carry", "look"], evening="inn"),
    "lost_tourist": dict(trade="tourist", day="tourist", main=["read", "look"], evening="inn",
                         **{"break": ["mark:fountain", "mark:market_cross"]}),
    "painter": dict(trade="painter", day="worker", main=["paint", "look"], evening="inn"),
    "booster_tutor": dict(trade="smith", day="worker", main=["hammer", "sharpen"],
                          work=dict(near=["grindstone", "workbench"], acts=["sharpen", "hammer"]), evening="inn"),
    "dust": dict(trade="road mender", day="worker", main=["sweep", "carry"], evening="home"),
    # ---- Clucksworth
    "chicken_keeper": dict(trade="hen keeper", day="worker", main=["feed_hens", "look"],
                           work=dict(near=["coop", "trough"], acts=["feed_hens", "carry"]), evening="home"),
    "farmer": dict(trade="farmer and stable keeper", day="homebody", main=["sack", "carry", "look"]),
    "lark": dict(trade="pet keeper", stay=True, main=["look", "feed_hens"]),
    "pet_scout": dict(trade="pet scout", day="homebody", main=["look", "read"]),
    # ---- Eastwood, Southridge and the rest
    "lumberjack": dict(trade="woodcutter", day="homebody", main=["chop", "carry"]),
    "timber_clerk": dict(trade="timber clerk", stay=True, main=["ledger", "look"]),
    "beekeeper": dict(trade="beekeeper", day="homebody", main=["smoke_bees", "look"]),
    "hermit": dict(trade="hermit", stay=True, main=["read", "chop"]),
    "mushroom_forager": dict(trade="forager", stay=True, main=["forage", "look"]),
    "foreman": dict(trade="mine foreman", stay=True, main=["ledger", "look"]),
    "ore_ledger": dict(trade="assayer", stay=True, main=["weigh", "ledger"]),
    "quarry_broker": dict(trade="quarry broker", stay=True, main=["weigh", "count"]),
    "slag_poet": dict(trade="slag poet", stay=True, main=["read", "look"]),
    "surveyor": dict(trade="surveyor", stay=True, main=["look", "ledger"]),
    "timber_clerk_": None,
}
CAST.pop("timber_clerk_")

# The days. Each slot names a post kind; the jar walks there when the slot begins (with a small offset of its own per
# NPC, so a street does not empty on one tick). "main" is always there; a kind the NPC has no post for falls back to
# the one after it in FALLBACK.
DAYS = {
    "stay": {"dawn": "main", "morning": "main", "noon": "main", "afternoon": "main", "evening": "main", "night": "main"},
    "worker": {"dawn": "main", "morning": "main", "noon": "break", "afternoon": "work", "evening": "evening",
               "night": "home"},
    "crier": {"dawn": "home", "morning": "main", "noon": "work", "afternoon": "main", "evening": "evening",
              "night": "home"},
    "lamps": {"dawn": "lamps", "morning": "home", "noon": "home", "afternoon": "main", "evening": "lamps",
              "night": "main"},
    "sweeper": {"dawn": "main", "morning": "sweep", "noon": "break", "afternoon": "sweep", "evening": "evening",
                "night": "home"},
    "busker": {"dawn": "home", "morning": "home", "noon": "main", "afternoon": "main", "evening": "evening",
               "night": "home"},
    "fisher": {"dawn": "work", "morning": "work", "noon": "main", "afternoon": "main", "evening": "home",
               "night": "home"},
    "idler": {"dawn": "home", "morning": "main", "noon": "break", "afternoon": "main", "evening": "evening",
              "night": "home"},
    "innkeeper": {"dawn": "main", "morning": "main", "noon": "evening", "afternoon": "main", "evening": "evening",
                  "night": "evening"},
    "tourist": {"dawn": "evening", "morning": "main", "noon": "break", "afternoon": "sights", "evening": "evening",
                "night": "evening"},
    "homebody": {"dawn": "main", "morning": "main", "noon": "main", "afternoon": "main", "evening": "home",
                 "night": "home"},
    "keeper": {"dawn": "home", "morning": "main", "noon": "break", "afternoon": "main", "evening": "evening",
               "night": "home"},
    "baker": {"dawn": "main", "morning": "main", "noon": "main", "afternoon": "break", "evening": "home",
              "night": "home"},
    "watch": {"dawn": "watch", "morning": "home", "noon": "home", "afternoon": "main", "evening": "watch",
              "night": "watch"},
}
DAYS.update({
    # version 2 (round islelife): the nights at home (asleep in its own bed or by its own fire), the quest NPCs inside
    # their buildings, the forge's two shifts, the shops, the watch and its change at dawn, the lamplighters' two
    # rounds, the citizens' errands, the Colosseum's drill
    "inside": {"dawn": "main", "morning": "main", "noon": "main", "afternoon": "main", "evening": "main",
               "night": "home"},
    "smith": {"dawn": "main", "morning": "main", "noon": "main", "afternoon": "main", "evening": "home",
              "night": "home"},
    "nightshift": {"dawn": "home", "morning": "home", "noon": "home", "afternoon": "home", "evening": "main",
                   "night": "work"},
    "shop": {"dawn": "home", "morning": "main", "noon": "main", "afternoon": "main", "evening": "evening",
             "night": "home"},
    "publican": {"dawn": "home", "morning": "home", "noon": "main", "afternoon": "main", "evening": "main",
                 "night": "main"},
    "clerk": {"dawn": "home", "morning": "main", "noon": "break", "afternoon": "main", "evening": "home",
              "night": "home"},
    "guard": {"dawn": "change", "morning": "main", "noon": "main", "afternoon": "main", "evening": "main",
              "night": "home"},
    "watch": {"dawn": "change", "morning": "home", "noon": "home", "afternoon": "home", "evening": "watch",
              "night": "watch"},
    "lamps": {"dawn": "snuff", "morning": "home", "noon": "home", "afternoon": "main", "evening": "lamps",
              "night": "home"},
    "citizen": {"dawn": "home", "morning": "break", "noon": "home", "afternoon": "sights", "evening": "evening",
                "night": "home"},
    "drill": {"dawn": "home", "morning": "main", "noon": "break", "afternoon": "main", "evening": "evening",
              "night": "home"},
})
DAYS["boat"] = {
    # the Gullrest fisherfolk (people.py): their scene (gullrest_boats) takes them from the jetty at first light into
    # the boats and back with the catch to the smokehouse; the rest of the day by their nets, the night at home
    "dawn": "home", "morning": "main", "noon": "main", "afternoon": "main", "evening": "home", "night": "home"}
FALLBACK = {"work": "main", "break": "main", "evening": "home", "home": "main", "sweep": "main", "lamps": "main",
            "sights": "break", "watch": "main", "change": "main", "snuff": "home"}
# The work at the posts every NPC shares (main and work posts carry their own)
COMMON = {"break": ["eat", "look"], "evening": ["drink", "chat"], "home": [], "sights": ["look", "spyglass"],
          "sweep": ["sweep"], "lamps": ["light_lamp"], "watch": ["look", "ring_bell"], "change": ["look", "chat"],
          "snuff": ["light_lamp"]}
# version 2: the service desks stay at their counters day and night (PLAN.md rule 3); the quest NPCs PLAN.md keeps in
# their buildings never leave them; every NPC's posts lie within this of its main post (npc-life.routine-range)
SERVICE = {"ledger", "isle_clerk", "auction_house", "liquidator", "bazaar", "quartermaster", "vince", "fence", "bookie"}
ROUTINE = 96.0
VENUE_CROWD = 10.0                                                      # blocks one guest adds to a venue's way
ROUTINE_HOME = 140.0                                      # a home may lie farther (across the harbour, through a gate)
WAKE_WALK = 24.0                                          # a woken quest NPC walks this far to its desk to talk
NORTH_GATE = (32, -246)                                   # the change of the guard at dawn (event 6)
SIT_ACTS = {"hearth": ["read", "look"], "table": ["eat", "drink"], "desk": ["ledger", "read"]}

# The scenes' roles (scenes.py writes config/scenes-roles.json beside the build): their posts go into their actors'
# days, each a post of its own (kind "scene") with its window of the scene's clock. The jar keeps each NPC's day a
# little late (LifeDirector: lateness, up to LATE ticks, its own share): a role's rows are written that much early,
# so the NPC is where the scene needs it by the world's clock. A post's row starts where the post before it in the
# same role ends (the walk between lies in the gap), or a walk's time before its window when that was long ago.
DAY = 24000
LATE = 400                        # LifePlan.lateness(id, 400)
DIRECTOR_WALK = 0.1               # LifeDirector's walk, blocks a tick (npc-life.routine-pace 1.0; round islewalk: 0.1)
ROLE_GAP = 600                    # posts of one role this near in time: walked from one straight to the next
ROLE_MAIN_LEG = 48.0              # a role's post this near the main post also gets the walk from main
TALK_REACH = 4                    # LifeDirector.TALK_REACH: a quest NPC steps this far to a spot with the room
ROLE_ACTS = {"wait": ["look"], "row": ["look"], "light_fire": ["chop"], "play_tune": ["music"]}
ROLE_WORK = {"cog/crane_hand": ["look"], "cog/lines": ["make_fast"], "gullrest_boats/fisher_rower": ["gut_fish"]}
# a role's own work by the scene's act (round islewalk): the lines man made the cog fast with a net in his hands; the
# shipwrights hammered with a smith's hammer and sawed only: now Rivet adzes the timbers, bores the trenail holes and
# caulks the seams, his apprentice saws, planes and tars (ship_tools.py)
ROLE_ROLE_ACTS = {("slip/shipwright", "hammer"): ["adze", "caulk", "bore"],
                  ("slip/apprentice", "saw"): ["saw", "plane", "tar"]}
# a break's work by where it is taken (round islewalk): on a bench seated with a bite, at a well or a fountain a drink,
# at a notice board the notices; at the market cross it looks about (a chat where somebody else stands then)
BREAK_ACTS = {"bench": ["eat", "look"], "well": ["drink", "look"], "mark:fountain": ["drink", "look"],
              "noticeboard": ["read", "look"], "mark:market_cross": ["look", "chat"]}

# NPCs of the quest plugin's registry that IsleCast seats on their stage notes although no npcs.yml entry names
# them yet (the harbour market's keepers): they are NPCs of their own, never one of the ambient cast
ISLE_SEATED = ("stall_crumb", "stall_brine", "stall_tack")

# ------------------------------------------------------------------------------------------------ the ambient cast
# Keepers and workers who give no quest. A stage note whose name is no live id (stall_fish, gull_netmender,
# stall_baker ...: the districts set them) is one of them; so is a stall no NPC keeps, and the work places of
# Gullrest and the capital that nobody works at. Their trade comes from the name: stall_<trade>, gull_<job>, ...
TRADES = {
    # trade: (title, skin (or one per name), hand prop or item, day, main works, (names), lines en, lines de)
    "fish": ("Fishwife", "life_fishwife", "prop:fish_pair", "baker", ["serve", "gut_fish", "arrange"],
             ("Marla Finn", "Bess Gurnard"),
             ["Fresh off the boats this morning!", "Cod, mackerel, and one very cross crab.",
              "Mind the scales on your boots, love."],
             ["Frisch von den Booten, heute früh!", "Kabeljau, Makrele und ein sehr beleidigter Krebs.",
              "Pass auf die Schuppen an deinen Stiefeln auf."]),
    "produce": ("Greengrocer", "life_grocer", "prop:basket", "keeper", ["arrange", "serve", "carry"],
                ("Hob Turnbull", "Nell Parsley"),
                ["Turnips, leeks, the last of the plums.", "Clucksworth grown, every one of them.",
                 "A cabbage keeps the sea air out. So my gran said."],
                ["Rüben, Lauch, die letzten Pflaumen.", "Alles aus Clucksworth, jedes Stück.",
                 "Ein Kohlkopf hält die Seeluft fern. Sagte meine Oma."]),
    "bread": ("Baker", "life_baker", "prop:bread_tray", "baker", ["arrange", "serve", "carry"],
              ("Dora Crumb", "Tam Loaf"),
              ["Still warm. Up since four, I was.", "Rye, barley, a seed loaf for the sailors.",
               "The crust is the best bit. Don't let anyone tell you different."],
              ["Noch warm. Seit vier Uhr auf den Beinen.", "Roggen, Gerste, ein Saatbrot für die Seeleute.",
               "Die Kruste ist das Beste. Lass dir nichts anderes erzählen."]),
    "cloth": ("Clothier", "life_clothier", "prop:cloth_bolt", "keeper", ["arrange", "count", "serve"],
              ("Wren Weft", "Ida Bolt"),
              ["Wool from the farms, dyed here in town.", "That blue? Mussel shells and patience.",
               "A good coat lasts a lifetime. A cheap one lasts till Tuesday."],
              ["Wolle von den Höfen, hier in der Stadt gefärbt.", "Dieses Blau? Muschelschalen und Geduld.",
               "Ein guter Mantel hält ein Leben lang. Ein billiger bis Dienstag."]),
    "spice": ("Spice Seller", "life_spicer", "prop:spice_jar", "keeper", ["arrange", "serve", "count"],
              ("Saffi Clove", "Amon Pepper"),
              ["Pepper from beyond the reef. Smell that.", "Salt for the fish, sugar for the sweet tooth.",
               "Pinch, not a fistful. Trust me."],
              ["Pfeffer von jenseits des Riffs. Riech mal.", "Salz für den Fisch, Zucker für Naschkatzen.",
               "Eine Prise, keine Handvoll. Glaub mir."]),
    "pots": ("Potter", "life_potter", "prop:jug", "keeper", ["arrange", "serve", "polish"],
             ("Clay Hollin", "Mab Kiln"),
             ["Fired in my own kiln up the lane.", "Jugs, bowls, a pot for every stew.",
              "If it rings when you tap it, it's a good one."],
             ["In meinem eigenen Ofen gebrannt, oben in der Gasse.", "Krüge, Schalen, ein Topf für jeden Eintopf.",
              "Wenn er klingt beim Klopfen, ist er gut."]),
    "herbs": ("Herb Seller", "life_herbalist", "prop:herb_bundle", "keeper", ["arrange", "serve", "read"],
              ("Sorrel Fenn", "Old Yarrow"),
              ["Mint for the belly, sage for the head.", "Picked at dawn, dried by noon.",
               "Nothing here that bites. Mostly."],
              ["Minze für den Bauch, Salbei für den Kopf.", "Im Morgengrauen gepflückt, mittags getrocknet.",
               "Nichts hier, das beißt. Meistens."]),
    "candles": ("Chandler", "life_chandler", "prop:candle_box", "keeper", ["arrange", "count", "polish"],
                ("Wicker Tallow", "Lumi Wax"),
                ["Beeswax from the meadow hives. Burns clean.", "One for the window, one for the way home.",
                 "The lamplighter buys his tapers here, you know."],
                ["Bienenwachs von den Wiesenstöcken. Brennt sauber.", "Eine fürs Fenster, eine für den Heimweg.",
                 "Der Laternenanzünder kauft seine Dochte hier, weißt du."]),
    "netmender": ("Net Mender", "life_netmender", "prop:net", "worker", ["mend_net", "haul_net"],
                  ("Gran Teasel", "Pell Knotley"),
                  ["Every hole's a fish that got away.", "Tackle tears them, I mend them. That's the deal.",
                   "Hold this end. No, the other end."],
                  ["Jedes Loch ist ein Fisch, der entkommen ist.", "Tackle zerreißt sie, ich flicke sie. So läuft das.",
                   "Halt mal das Ende. Nein, das andere."]),
    "angler": ("Angler", "life_fisher", "item:FISHING_ROD", "worker", ["fish_line", "look"],
               ("Sal Brine", "Dobbin Reed"),
               ["Shh. They can hear you, you know.", "Best bite's at first light.",
                "Caught one this long once. Well. This long."],
               ["Psst. Die hören dich, weißt du.", "Am besten beißen sie im ersten Licht.",
                "Hab mal einen so langen gefangen. Na gut. So langen."]),
    "gutter": ("Fish Gutter", "life_gutter", "prop:knife", "worker", ["gut_fish", "carry"],
               ("Rook Haddock", "Tilly Scale"),
               ["Head, tail, the rest's supper.", "The gulls know my schedule better than I do.",
                "Stand back unless you like smelling of herring."],
               ["Kopf, Schwanz, der Rest ist Abendbrot.", "Die Möwen kennen meinen Plan besser als ich.",
                "Tritt zurück, außer du willst nach Hering riechen."]),
    "smoker": ("Smokehouse Hand", "life_smoker", "prop:fish_pair", "worker", ["carry", "gut_fish"],
               ("Ash Kipper", "Moll Cure"),
               ["Oak chips, low fire, three days.", "You'll smell the kippers before you see them.",
                "Don't open that door. The smoke's working."],
               ["Eichenspäne, kleines Feuer, drei Tage.", "Die Bücklinge riechst du, bevor du sie siehst.",
                "Mach die Tür nicht auf. Der Rauch arbeitet."]),
    "porter": ("Porter", ("life_porter", "life_docker"), "prop:sack", "worker", ["sack", "carry"],
               ("Big Ned", "Corra Hale"),
               ["Mind your back! Heavy one, this.", "Market to cellar, cellar to market. All day.",
                "They pay by the sack. I count every one."],
               ["Vorsicht, Rücken! Schwerer Brocken.", "Markt zum Keller, Keller zum Markt. Den ganzen Tag.",
                "Bezahlt wird pro Sack. Ich zähle jeden."]),
    "honey": ("Honey Seller", "life_chandler", "prop:jug", "keeper", ["arrange", "serve", "count"],
              ("Meg Comb", "Hal Hives"),
              ["Honey from the Old Mead House. Taste the clover?", "Dark jars are heather, light ones are blossom.",
               "The bees did the work. I just carry the jars."],
              ["Honig vom Alten Methaus. Schmeckst du den Klee?", "Die dunklen Gläser sind Heide, die hellen Blüte.",
               "Die Bienen haben die Arbeit gemacht. Ich trage nur die Gläser."]),
    "flowers": ("Flower Seller", "life_herbalist", "prop:basket", "keeper", ["arrange", "serve", "polish"],
                ("Rosa Bell", "Daisy Fenn"),
                ["Cut this morning in Bloomfield. Still wet with dew.", "A posy for the house? Or for someone in it?",
                 "Roses for love, marigolds for luck, thistles for your enemies."],
                ["Heute früh in Bloomfield geschnitten. Noch nass vom Tau.", "Ein Strauß fürs Haus? Oder für jemanden darin?",
                 "Rosen für die Liebe, Ringelblumen fürs Glück, Disteln für deine Feinde."]),
    "caulker": ("Boat Caulker", "life_docker", "prop:mallet", "worker", ["caulk", "look"],
                ("Bram Pitch", "Old Oakum"),
                ["Oakum in the seams, pitch on top. Then she floats.", "Tap, tap, tap. A dry boat is a happy boat.",
                 "Mind the pitch pot, it bites."],
                ["Werg in die Fugen, Pech obendrauf. Dann schwimmt sie.", "Tock, tock, tock. Ein trockenes Boot ist ein glückliches Boot.",
                 "Pass auf den Pechtopf auf, der beißt."]),
    "watch": ("Night Watch", "life_watch", "prop:lantern_pole", "watch", ["look", "ring_bell"],
              ("Sergeant Holt", "Warden Brisk"),
              ["All's well. So far.", "Lamps lit, gates shut, nobody drowned.",
               "Go home, friend. The night's for the watch."],
              ["Alles in Ordnung. Bis jetzt.", "Lampen an, Tore zu, niemand ertrunken.",
               "Geh heim, Freund. Die Nacht gehört der Wache."]),
    "water": ("Water Carrier", "life_carrier", "item:BUCKET", "worker", ["draw", "carry", "look"],
              ("Tess Pail", "Jory Well"),
              ["Fountain water's the sweetest in town.", "Forty buckets before breakfast.",
               "Thirsty? There's a cup on the rim."],
              ["Brunnenwasser ist das süßeste der Stadt.", "Vierzig Eimer vor dem Frühstück.",
               "Durst? Auf dem Rand steht ein Becher."]),
}
TRADES["gear"] = (
    # version 2: the market stall the gear trader left when he moved into the armourer's shop (roster.py)
    "Tinker", "life_tinker", "prop:hammer", "keeper", ["arrange", "polish", "count"], ("Tamsin Gimlet", "Odo Ratchet"),
    ["Buckles, hinges, a hook for every coat.", "Mended pots, half the price of new ones.",
     "If it squeaks, oil it. If it still squeaks, bring it here."],
    ["Schnallen, Scharniere, ein Haken für jeden Mantel.", "Geflickte Töpfe, halb so teuer wie neue.",
     "Wenn es quietscht, öl es. Wenn es dann noch quietscht, bring es her."])
# The badge's icon (a vanilla item) and the name's colour of each trade
ICONS = {"fish": "COD", "produce": "CARROT", "bread": "BREAD", "cloth": "WHITE_WOOL", "spice": "SUGAR",
         "pots": "FLOWER_POT", "herbs": "FERN", "candles": "CANDLE", "netmender": "STRING", "angler": "FISHING_ROD",
         "gutter": "SALMON", "smoker": "COOKED_COD", "porter": "WHEAT", "watch": "LANTERN", "water": "WATER_BUCKET",
         "honey": "HONEY_BOTTLE", "flowers": "POPPY", "caulker": "OAK_BOAT", "gear": "IRON_NUGGET"}
COLOURS = {"fish": "DARK_AQUA", "netmender": "DARK_AQUA", "angler": "DARK_AQUA", "gutter": "DARK_AQUA",
           "smoker": "DARK_AQUA", "porter": "GRAY", "watch": "BLUE", "water": "AQUA", "honey": "GOLD",
           "flowers": "LIGHT_PURPLE", "caulker": "DARK_AQUA", "gear": "GRAY"}
VOICE = {"fish": "warm", "produce": "bright", "bread": "warm", "cloth": "bright", "spice": "bright", "pots": "old",
         "herbs": "old", "candles": "warm", "netmender": "old", "angler": "gruff", "gutter": "gruff", "smoker": "gruff",
         "porter": "gruff", "watch": "gruff", "water": "bright", "honey": "warm", "flowers": "bright",
         "caulker": "gruff", "gear": "bright"}
# A stall note with no keeper and no trade of its own gets the next of these (the capital's Anchor Market)
STALL_TRADES = ["bread", "cloth", "spice", "pots", "herbs", "candles"]
# what a name says about the trade (stall_fish -> fish, gull_netmender -> netmender, stall_baker -> bread ...)
ALIASES = {"fishwife": "fish", "fishmonger": "fish", "baker": "bread", "bakery": "bread", "grocer": "produce",
           "greengrocer": "produce", "veg": "produce", "fruit": "produce", "tailor": "cloth", "weaver": "cloth",
           "spices": "spice", "potter": "pots", "pottery": "pots", "herbalist": "herbs", "apothecary": "herbs",
           "chandler": "candles", "candle": "candles", "nets": "netmender", "net": "netmender", "fisher": "angler",
           "fisherman": "angler", "rod": "angler", "gutting": "gutter", "smokehouse": "smoker", "kipper": "smoker",
           "dock": "porter", "carrier": "porter", "guard": "watch", "lantern": "watch", "bees": "honey",
           "mead": "honey", "flower": "flowers", "posy": "flowers", "caulk": "caulker", "pitch": "caulker"}

# The props the jar puts in hands and on the ground (life_props.py's codes, on minecraft:turtle_scute)
HAND = {
    "ledger": "prop:ledger", "count": "prop:coin_purse", "serve": "prop:mug", "arrange": "own", "carry": "prop:crate",
    "sack": "prop:sack", "sweep": "prop:broom", "hammer": "prop:hammer", "saw": "prop:saw", "mend_sail": "prop:needle",
    "mend_net": "prop:net", "haul_net": "prop:net", "gut_fish": "prop:knife", "fish_line": "item:FISHING_ROD",
    "light_lamp": "prop:lighting_pole", "ring_bell": "prop:handbell", "announce": "prop:scroll",
    "feed_hens": "prop:feed_scoop", "spyglass": "item:SPYGLASS", "paint": "prop:brush", "chop": "item:IRON_AXE",
    "weigh": "item:RAW_IRON", "smoke_bees": "prop:smoker", "forage": "prop:basket", "eat": "item:BREAD",
    "drink": "prop:mug", "chat": None, "music": "prop:lute", "read": "item:BOOK", "sharpen": "prop:blade",
    "polish": "prop:rag", "look": None, "draw": "item:BUCKET",
    "make_fast": "prop:rope", "caulk": "prop:mallet", "adze": "prop:adze", "plane": "prop:plane", "bore": "prop:auger",
    "tar": "prop:pitch_pot",
}
# What a quest NPC holds between its works where its profile's item (LivingNpcProfile: its badge's emblem too) is no
# tool of its trade (round islewalk, Robb 2026-12-18 at the slip: "geb denen passende tools. keine pickaxe oder so.";
# the rule since: nobody holds a tool that does not fit its work). The plan carries it ("hand"); the badge keeps its
# emblem.
REST_HAND = {
    "rivet": "prop:mallet",                 # was an iron pickaxe: the shipwright's caulking mallet
    "booster_tutor": "prop:hammer",         # Temper held an anvil block in his hand
    "auction_house": "prop:gavel",          # the auctioneer held a golden helmet
    "egon": "prop:rope",                    # the harbour steward who takes the cog's lines held a chestplate
    "street_sweeper": "prop:broom",         # an archaeologist's brush
    "town_crier": "prop:handbell",          # a whole bell block
    "painter": "prop:brush",                # a framed painting
    "dust": "item:IRON_SHOVEL",             # the road mender held a block of gravel
    "shanty_busker": "prop:lute",           # he plays the lute; a goat horn is no lute
    "timber_clerk": "prop:ledger",          # a clerk with a log in his hand
    "dockhand": "prop:rope",                # an ink sac (his quest's emblem; the badge keeps it)
    "lark": "prop:feed_scoop",              # the pet keeper held a snowball
    "quarry_broker": "prop:ledger",         # a cobblestone in the hand of the man who writes the stone deals
    "isle_clerk": "prop:ledger",            # a sapling
    "rook": "prop:coin_purse",              # the chess hustler's stakes, not a bone
    "slag_poet": "prop:quill",              # a lump of raw iron
    "vince": "prop:coin_purse",             # the casino host held a clock
}
# "own": the NPC's own goods (an ambient keeper's hand, else what its profile holds)
ACTS.update(people.ACTS)                                  # version 2: the new works (the recruits' drill)
HAND.update(people.HANDS)


# ================================================================================================ the floor
def _footprints():
    """Each world prop's footprint from its model (cmd -> x1, x2, z1, z2, y1, y2 in blocks, before scale and yaw)."""
    out = {}
    icons = os.path.join(ITEMS, "tools", "gui_icons.json")
    models = os.path.join(ITEMS, "resourcepack", "assets", "aetherion", "models")
    try:
        rows = json.load(open(icons, encoding="utf-8")).get("turtle_scute", [])
    except (OSError, ValueError):
        return out
    for cmd, path in rows:
        if not path.startswith("aetherion:"):
            continue
        f = os.path.join(models, path[len("aetherion:"):] + ".json")
        try:
            m = json.load(open(f, encoding="utf-8"))
        except (OSError, ValueError):
            continue
        els = m.get("elements") or []
        if not els:
            continue
        xs = [e["from"][0] for e in els] + [e["to"][0] for e in els]
        ys = [e["from"][1] for e in els] + [e["to"][1] for e in els]
        zs = [e["from"][2] for e in els] + [e["to"][2] for e in els]
        out[int(cmd)] = ((min(xs) - 8) / 16.0, (max(xs) - 8) / 16.0, (min(zs) - 8) / 16.0, (max(zs) - 8) / 16.0,
                         (min(ys) - 8) / 16.0, (max(ys) - 8) / 16.0)
    return out


class Floor:
    """Where a body stands and walks on the built island: a floor under the feet, two cells free over it, off every
    prop's footprint (from its model, scaled and turned), off the other NPCs' spots."""

    def __init__(self, d, props, spots):
        self.d = d
        nofloor = d.lut(lambda b, s: b.endswith(NO_FLOOR) or b in NO_FLOOR)
        door = d.lut(lambda b, s: b.endswith("_door"))
        self.door = door
        self.floor = ~d.open & ~nofloor
        self.half = d.lut(lambda b, s: b.endswith("_slab") and "type=bottom" in s)
        badfeet = d.lut(lambda b, s: b in ("water", "lava", "barrier", "powder_snow") or b.startswith(("tall_", "large_"))
                        or b in ("sweet_berry_bush", "cactus", "cobweb"))
        self.feet = (d.open & ~badfeet) | door
        self.head = d.lut(lambda b, s: b in ("air", "light", "cave_air", "void_air")) | door
        self.spots = spots                                              # name -> (x, y, z) of NPCs that stand
        fp = _footprints()
        rects = []                                                      # (cx, cz, ux, uz, hx1, hx2, hz1, hz2, y1, y2)
        for q in props:
            box = fp.get(int(q.get("cmd", 0)))
            s = float(q.get("scale", 1.0))
            yaw = math.radians(float(q.get("yaw", 0.0)))
            y = float(q["y"]) + float(q.get("lift", 0.0))
            if box is None:
                box = (-0.45, 0.45, -0.45, 0.45, -0.5, 1.5)
            x1, x2, z1, z2, y1, y2 = (v * s for v in box)
            # a display with yaw a turns the model's +z to (-sin a, cos a)
            rects.append((float(q["x"]), float(q["z"]), math.cos(yaw), math.sin(yaw), x1, x2, z1, z2, y + y1, y + y2))
        self.props = np.array(rects, float) if rects else np.zeros((0, 10))
        self.centres = self.props[:, [0, 9, 1]] if len(rects) else np.zeros((0, 3))

    # ---------------------------------------------------------------- one cell, one point
    def stand(self, x, fy, z):
        """A body can stand in cell (x, fy, z) (integers): floor under it, the feet's cell and the head's cell free."""
        d = self.d
        if not (d.inside(x, fy - 1, z) and d.inside(x, fy + 1, z)):
            return False
        return bool(self.floor[d.id(x, fy - 1, z)] and self.feet[d.id(x, fy, z)] and self.head[d.id(x, fy + 1, z)])

    def feet_y(self, x, fy, z):
        """Where the feet are in that cell: on a bottom slab half a block lower."""
        return fy - 0.5 if self.half[self.d.id(x, fy - 1, z)] else float(fy)

    def prop_hit(self, x, fy, z, margin=PROP_MARGIN):
        """The prop a body at (x, z) with feet at fy would stand in, or None. In a doorway a little less counts (the
        end of a bench along the wall beside the door, the house's sign hanging over it): a door is always passable."""
        if not len(self.props):
            return None
        hit = self._hit(x, fy, z, margin, 1.9, OFF_PROP)
        if hit is None or not self.doorway(int(math.floor(x)), fy, int(math.floor(z))):
            return hit
        return self._hit(x, fy, z, min(margin, DOOR_MARGIN), DOOR_HEAD, DOOR_OFF)

    def _hit(self, x, fy, z, margin, head, off):
        p = self.props
        near = (np.abs(p[:, 0] - x) < 6) & (np.abs(p[:, 1] - z) < 6) & (p[:, 9] > fy + 0.05) & (p[:, 8] < fy + head)
        for i in np.nonzero(near)[0]:
            cx, cz, c, s, x1, x2, z1, z2 = p[i, :8]
            dx, dz = x - cx, z - cz
            # into the model's frame: undo the yaw (model +x is (c, s), model +z is (-s, c))
            lx = dx * c + dz * s
            lz = -dx * s + dz * c
            if x1 - margin < lx < x2 + margin and z1 - margin < lz < z2 + margin:
                return i
            if math.hypot(dx, dz) < off:
                return i
        return None

    def doorway(self, x, fy, z):
        """The cell is a door's or one beside it (before or behind it) at the door's feet."""
        d = self.d
        for ax, az in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
            if d.inside(x + ax, fy, z + az) and self.door[d.id(x + ax, fy, z + az)]:
                return True
        return False

    def point_ok(self, x, fy, z, me=(), props=True, step=False):
        """A body (feet at cell height fy) at point (x, z): every corner of it on a standable cell, off the props and
        the other NPCs. On a step (`step`) its corners may stand a block higher or lower than its middle."""
        if not self.stand(int(math.floor(x)), fy, int(math.floor(z))):
            return False
        for dx, dz in ((BODY, BODY), (-BODY, BODY), (BODY, -BODY), (-BODY, -BODY)):
            cx, cz = int(math.floor(x + dx)), int(math.floor(z + dz))
            if not (self.stand(cx, fy, cz) or (step and (self.stand(cx, fy + 1, cz) or self.stand(cx, fy - 1, cz)))):
                return False
        if props and self.prop_hit(x, fy, z) is not None:
            return False
        for n, (sx, sy, sz) in self.spots.items():
            if n not in me and abs(sy - fy) <= 2 and math.hypot(sx - x, sz - z) < OFF_NPC:
                return False
        return True

    def cell_ok(self, x, fy, z, me=()):
        return self.point_ok(x + 0.5, fy, z + 0.5, me)

    def segment(self, a, b, me=(), ends=()):
        """Walk from a to b ((x, fy, z), fy the cell height) on a straight line: the feet's cell height at b, or None.
        One block up or down per quarter block at most. Points within ENDS of a post in `ends` (an NPC's own desk,
        bench or stall stands right beside it) skip the props."""
        fy = int(a[1])
        n = int(math.hypot(b[0] - a[0], b[2] - a[2]) / 0.25) + 1
        for k in range(1, n + 1):
            x, z = a[0] + (b[0] - a[0]) * k / n, a[2] + (b[2] - a[2]) * k / n
            loose = any(math.hypot(x - e[0], z - e[2]) < ENDS for e in ends)
            for y, step in ((fy, False), (fy + 1, False), (fy - 1, False), (fy, True), (fy + 1, True), (fy - 1, True)):
                if self.point_ok(x, y, z, me, props=not loose, step=step):
                    fy = y
                    break
            else:
                return None
        return fy

    # ---------------------------------------------------------------- the search
    def _box(self, x0, y0, z0, x1, y1, z1):
        d = self.d
        x0, z0 = max(x0, d.x0), max(z0, d.z0)
        x1, z1 = min(x1, d.x0 + d.sx - 1), min(z1, d.z0 + d.sz - 1)
        y0, y1 = max(y0, d.y0 + 1), min(y1, d.y0 + d.sy - 2)
        sub = np.asarray(d.bl[y0 - 1 - d.y0:y1 + 2 - d.y0, z0 - d.z0:z1 + 1 - d.z0, x0 - d.x0:x1 + 1 - d.x0])
        ok = self.floor[sub[:-2]] & self.feet[sub[1:-1]] & self.head[sub[2:]]
        return ok, (x0, y0, z0)

    def path(self, a, b, me=(), pad=PAD, most=MAX_EXPAND):
        """The cells of a walk from a to b (both (x, fy, z) cells), or None: A* over standable cells, 8 ways round
        (no corner cut), a step of one block up or down allowed; cells hugging a wall cost a little more, so a walk
        keeps to the middle of a street. The search keeps within `pad` blocks of the two ends."""
        ax, ay, az = a
        bx, by, bz = b
        if math.hypot(ax - bx, az - bz) > MAX_PATH:
            return None
        ok, (x0, y0, z0) = self._box(min(ax, bx) - pad, min(ay, by) - 10, min(az, bz) - pad,
                                     max(ax, bx) + pad, max(ay, by) + 10, max(az, bz) + pad)
        ny, nz, nx = ok.shape
        if not (0 <= ay - y0 < ny and 0 <= by - y0 < ny):
            return None
        # the props and the other NPCs' spots off the grid (cells whose centre a body could not stand on)
        cache = {}

        def good(x, y, z):
            key = (x, y, z)
            v = cache.get(key)
            if v is None:
                ix, iy, iz = x - x0, y - y0, z - z0
                v = 0 <= ix < nx and 0 <= iy < ny and 0 <= iz < nz and bool(ok[iy, iz, ix]) \
                    and self.point_ok(x + 0.5, y, z + 0.5, me)
                cache[key] = v
            return v

        start, goal = (ax, ay, az), (bx, by, bz)
        for c in (start, goal):                                         # an end may stand at its desk or bench
            ix, iy, iz = c[0] - x0, c[1] - y0, c[2] - z0
            if not (0 <= ix < nx and 0 <= iy < ny and 0 <= iz < nz and ok[iy, iz, ix]):
                return None
            cache[c] = True

        def h(c):
            dx, dz = abs(c[0] - bx), abs(c[2] - bz)
            return max(dx, dz) + 0.414 * min(dx, dz) + 0.5 * abs(c[1] - by)

        doors = {}

        def at_door(x, y, z):
            v = doors.get((x, y, z))
            if v is None:
                v = doors[(x, y, z)] = self.doorway(x, y, z)
            return v

        def passes(c, nb):
            """A step into or out of a doorway's cell is walked on the line between the two centres (the lenience of
            a doorway's cell stops at its edge: a bench's end or a sign beside the door may still be in the way)."""
            if not (at_door(*c) or at_door(*nb)) or c in (start, goal) and nb in (start, goal):
                return True
            return self.segment((c[0] + 0.5, c[1], c[2] + 0.5), (nb[0] + 0.5, nb[1], nb[2] + 0.5), me,
                                ends=near_ends) is not None

        near_ends = ((ax + 0.5, ay, az + 0.5), (bx + 0.5, by, bz + 0.5))

        openq = [(h(start), 0.0, start)]
        came = {start: None}
        cost = {start: 0.0}
        n = 0
        while openq:
            f, g, c = heapq.heappop(openq)
            if c == goal:
                break
            if g > cost.get(c, 1e18) + 1e-9:
                continue
            n += 1
            if n > most or g > MAX_PATH * 1.6:
                return None
            x, y, z = c
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (1, -1), (-1, 1), (-1, -1)):
                for dy in (0, 1, -1):
                    nb = (x + dx, y + dy, z + dz)
                    if not good(*nb):
                        continue
                    if dy == 1 and not good(x, y + 1, z) and not self._step_up(x, y, z):
                        continue
                    if dx and dz and not (good(x + dx, y + dy, z) and good(x, y + dy, z + dz)):
                        continue
                    if not passes(c, nb):
                        continue
                    step = 1.414 if dx and dz else 1.0
                    step += 0.4 * abs(dy)
                    if not all(good(nb[0] + ex, nb[1], nb[2] + ez) for ex, ez in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                        step += 0.35
                    ng = g + step
                    if ng < cost.get(nb, 1e18) - 1e-9:
                        cost[nb] = ng
                        came[nb] = c
                        heapq.heappush(openq, (ng + h(nb), ng, nb))
                    break
        if goal not in came:
            return None
        out = []
        c = goal
        while c is not None:
            out.append(c)
            c = came[c]
        return out[::-1]

    def _step_up(self, x, y, z):
        """A step up from (x, y, z): the head has room to rise (the cell over the head is free)."""
        d = self.d
        return d.inside(x, y + 2, z) and bool(self.head[d.id(x, y + 2, z)])

    def pull(self, cells, me=()):
        """The walk's cells pulled straight: the fewest points with every leg walkable on a straight line."""
        pts = [(c[0] + 0.5, c[1], c[2] + 0.5) for c in cells]
        ends = (pts[0], pts[-1])
        out = [pts[0]]
        i = 0
        while i < len(pts) - 1:
            j = min(len(pts) - 1, i + 48)
            while j > i + 1:
                y = self.segment(pts[i], pts[j], me, ends)
                if y is not None and y == pts[j][1] and all(abs(pts[k][1] - pts[i][1]) <= 1 for k in range(i, j + 1)):
                    break
                j -= 1
            out.append(pts[j])
            i = j
        return out


# ================================================================================================ the places
class Places:
    """The places the island's people use, read from the built island: buildings (kit's records, where the build
    wrote them) and their doors, the inn and the tavern, fountains and wells, benches, the notes of the trades."""

    def __init__(self, I, fl):
        self.I, self.fl, self.d = I, fl, I.d
        self.notes = I.notes
        self.marks = I.marks
        self.by_key = {}
        for n in self.notes:
            self.by_key.setdefault(n.get("key"), []).append(n)
        self.buildings = [b for b in self.d.isle.get("buildings", []) if isinstance(b, dict)]
        self.used_homes = {}
        self.taken = []                                                 # posts handed out: (x, y, z)

    # ---------------------------------------------------------------- spots
    def point(self, ref):
        """A note key's notes or a mark ('mark:name') as (x, y, z) block cells."""
        if ref.startswith("mark:"):
            m = self.marks.get(ref[5:])
            if isinstance(m, (list, tuple)) and len(m) >= 3 and isinstance(m[0], (int, float)):
                return [(int(math.floor(m[0])), int(math.floor(m[1])), int(math.floor(m[2])))]
            return []
        return [(int(n["x"]), int(n["y"]), int(n["z"])) for n in self.by_key.get(ref, [])]

    def free_post(self, x, y, z, me, ring=(1, 2), face=None, apart=1.6, fits=None):
        """A cell next to the thing at (x, y, z) where a body stands and works at it, facing it: (x, y, z) feet
        point and yaw, or None. Cells already handed out to another NPC are skipped."""
        best = None
        for r in range(ring[0], ring[1] + 1):
            for dx in range(-r, r + 1):
                for dz in range(-r, r + 1):
                    if max(abs(dx), abs(dz)) != r:
                        continue
                    for dy in (0, -1, 1, -2, 2):
                        cx, cy, cz = x + dx, y + dy, z + dz
                        if not self.fl.cell_ok(cx, cy, cz, me):
                            continue
                        px, pz = cx + 0.5, cz + 0.5
                        if any(math.hypot(px - t[0], pz - t[2]) < apart and abs(t[1] - cy) < 3 for t in self.taken):
                            continue
                        if fits is not None and not fits((px, cy, pz)):
                            continue
                        k = (r, abs(dy), abs(dx) + abs(dz), dz, dx)
                        if face is not None:
                            fx, fz = DIRS[face]
                            k = (r, abs(dy), -(dx * fx + dz * fz), abs(dx) + abs(dz), dz, dx)
                        if best is None or k < best[0]:
                            best = (k, (px, cy, pz))
                        break
        if best is None:
            return None
        px, cy, pz = best[1]
        return (px, cy, pz), yaw_to(px, pz, x + 0.5, z + 0.5)

    def take(self, at):
        self.taken.append(at)

    # ---------------------------------------------------------------- buildings
    def doors(self):
        """Every door a body can walk in by: (outside point, inside cell, face, building record or None)."""
        if hasattr(self, "_doors"):
            return self._doors
        out = []
        if self.buildings:
            for b in self.buildings:
                for dr in b.get("doors", []):
                    cells = dr.get("cells") or []
                    if not cells:
                        continue
                    c = cells[0]
                    inside = self._inside_of(c[0], c[1], c[2], dr.get("face"))
                    if inside is not None:
                        out.append((tuple(dr.get("outside") or c), inside, dr.get("face"), b))
        else:
            for n in self.by_key.get("door", []):
                face = n.get("face") or n.get("facing")
                if face not in DIRS:
                    continue
                fx, fz = DIRS[face]
                door = None
                for k in range(0, 4):                                  # the note stands before the door, looking out
                    x, z = n["x"] - fx * k, n["z"] - fz * k
                    for y in (n["y"], n["y"] - 1, n["y"] + 1):
                        if self.d.name(x, y, z).endswith("_door"):
                            door = (x, y if not self.d.name(x, y - 1, z).endswith("_door") else y - 1, z)
                            break
                    if door:
                        break
                if door is None:
                    continue
                inside = self._inside_of(door[0], door[1], door[2], face)
                if inside is not None:
                    out.append(((n["x"], n["y"], n["z"]), inside, face, None))
        self._doors = out
        return out

    def _inside_of(self, x, y, z, face):
        """The first cell inside a door (lower half at x, y, z) where a body stands, a step or two in."""
        if face not in DIRS:
            return None
        fx, fz = DIRS[face]
        for k in (1, 2, 3):
            cx, cz = x - fx * k, z - fz * k
            for cy in (y, y + 1, y - 1):
                if self.fl.cell_ok(cx, cy, cz):
                    return (cx, cy, cz)
        return None

    def room_cells(self, inside, limit=90, within=None):
        """The floor cells of the room behind a door (flood from the cell inside, on one level, through no door)."""
        seen = {inside}
        todo = [inside]
        while todo and len(seen) < limit:
            x, y, z = todo.pop(0)
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nb = (x + dx, y, z + dz)
                if nb in seen or self.d.name(nb[0], y, nb[2]).endswith("_door"):
                    continue
                if within is not None and not (within[0] <= nb[0] <= within[2] and within[1] <= nb[2] <= within[3]):
                    continue
                if self.fl.cell_ok(*nb):
                    seen.add(nb)
                    todo.append(nb)
        return sorted(seen)

    def venue(self, kind):
        """The tavern ('tavern': The Tarred Gull on Anker Square) or the inn ('inn': The Gilded Ladle in Lullvane):
        its door and the cells of its rooms, or None. From kit's records where the build wrote them (role), else from
        the districts' plots."""
        key = "_venue_" + kind
        if hasattr(self, key):
            return getattr(self, key)
        found = None
        plot = None
        for b in self.buildings:
            if b.get("role") == kind:
                box = b.get("box")
                plot = (box[0], box[2], box[3], box[5]) if box else None
                break
        if plot is None:
            try:
                if kind == "tavern":
                    import harbour
                    p = harbour.PLOTS.get("tavern")
                else:
                    import capital
                    p = capital.PLOTS.get("inn")
                plot = (p[0], p[1], p[2], p[3]) if p else None
            except Exception:                                           # noqa: BLE001 (a district may have moved it)
                plot = None
        if plot is not None:
            best = None
            for (out, inside, face, b) in self.doors():
                if plot[0] - 1 <= inside[0] <= plot[2] + 1 and plot[1] - 1 <= inside[2] <= plot[3] + 1:
                    cells = self.room_cells(inside, 160, (plot[0], plot[1], plot[2], plot[3]))
                    if best is None or len(cells) > len(best[1]):
                        best = ((out, inside, face), cells)
            if best is not None and len(best[1]) >= 6:
                found = best
        setattr(self, key, found)
        return found

    def home_for(self, me, near, reach=70, most=2):
        """A house door near a spot for an NPC to live behind (at most `most` NPCs to one door): the inside cell."""
        best = None
        for (out, inside, face, b) in self.doors():
            if b is not None and b.get("role") not in (None, "home", "cottage"):
                continue
            dist = math.hypot(inside[0] - near[0], inside[2] - near[2])
            if dist > reach or abs(inside[1] - near[1]) > 12:
                continue
            if self.used_homes.get(inside, 0) >= most:
                continue
            if self._venue_door(inside):
                continue
            k = (dist, inside)
            if best is None or k < best[0]:
                best = (k, inside, face)
        if best is None:
            return None
        inside, face = best[1], best[2]
        self.used_homes[inside] = self.used_homes.get(inside, 0) + 1
        cells = self.room_cells(inside, 30)
        spot = cells[min(len(cells) - 1, self.used_homes[inside] * 3)] if cells else inside
        fx, fz = DIRS[face]
        return (spot[0] + 0.5, spot[1], spot[2] + 0.5), YAW[face] + 180.0 if face in YAW else 0.0

    def _venue_door(self, inside):
        for kind in ("tavern", "inn"):
            v = self.venue(kind)
            if v is not None and v[0][1] == inside:
                return True
        return False


def yaw_to(x, z, tx, tz):
    """The yaw that looks from (x, z) to (tx, tz): 0 = south (+z), 90 = west, -90 = east, 180 = north."""
    return round(math.degrees(math.atan2(-(tx - x), tz - z)), 1)


def facing_of(yaw):
    """The cardinal facing nearest a yaw."""
    return min(YAW, key=lambda f: abs(((YAW[f] - yaw) + 180.0) % 360.0 - 180.0))


def norm_yaw(y):
    y = (y + 180.0) % 360.0 - 180.0
    return round(y, 1)


def r2(v):
    return round(float(v), 2)


def P3(p):
    return [r2(p[0]), r2(p[1]), r2(p[2])]


# ================================================================================================ the life
class Life:
    def __init__(self, I, out_dir):
        self.I = I
        self.d = I.d
        decor = json.load(open(os.path.join(out_dir, "decor.json"), encoding="utf-8"))
        self.props = decor.get("props", [])
        self.stages = {n["name"]: n for n in I.notes if n.get("key") == "stage" and n.get("name")}
        spots = {n: (v["x"] + 0.5, int(v["y"]), v["z"] + 0.5) for n, v in self.stages.items()}
        self.fl = Floor(self.d, self.props, spots)
        self.pl = Places(I, self.fl)
        self.bad = []
        self.walled = set()                                             # stall keepers walled in behind the counter
        self.npcs = {}
        self.cast = {}
        self.routes = {}
        self.rows = []
        for n, (x, y, z) in spots.items():
            self.pl.take((x, y, z))
        # version 2: the roster (roster.py, in the building records): who lives where, the beds and seats taken
        self.quest = set(check.ROSTER) | set(ISLE_SEATED)
        self.home_of = {}
        for b in self.pl.buildings:                                     # where it sleeps (a resident, a guest)
            for npc in list(b.get("residents") or []) + list(b.get("guests") or []):
                self.home_of.setdefault(npc, b)
        for b in self.pl.buildings:                                     # else what it owns (a workshop)
            if b.get("owner"):
                self.home_of.setdefault(b["owner"], b)
        self.bed_taken, self.seat_taken = set(), set()
        self.night_why = {}                                             # npc -> why its nights are not at home
        self.far_tried = set()                                          # walks looked for in the wider box
        self.door_in = {}                                               # building id -> the cell inside its door
        self.seats = decor.get("seats", [])                             # the benches' seats (bench_night)
        try:
            self.pieces = json.load(open(os.path.join(out_dir, "props.json"), encoding="utf-8")).get("props", [])
        except (OSError, ValueError):
            self.pieces = []
        self.scenes = []                                                # scenes-roles.json's roles taken in
        self.role_of = {}                                               # npc -> its roles (build())

    # ---------------------------------------------------------------- posts
    def main_post(self, name):
        st = self.stages[name]
        x, y, z = st["x"] + 0.5, int(st["y"]), st["z"] + 0.5
        f = st.get("facing") or st.get("face") or "south"
        return (x, y, z), YAW.get(f, 0.0)

    def post(self, at, yaw, acts, kind, **extra):
        p = {"at": [r2(at[0]), r2(self.fl.feet_y(int(math.floor(at[0])), int(at[1]), int(math.floor(at[2])))),
                    r2(at[2])], "yaw": norm_yaw(yaw), "kind": kind, "acts": list(acts)}
        p.update(extra)
        return p

    def reach(self, a, b, me):
        """A walk from point a to point b ((x, fy, z), fy the cell height): the pulled points, or None."""
        ca = (int(math.floor(a[0])), int(a[1]), int(math.floor(a[2])))
        cb = (int(math.floor(b[0])), int(b[1]), int(math.floor(b[2])))
        memo = self.__dict__.setdefault("reach_memo", {})               # the floor and the stages never change
        key = (ca, cb, tuple(me))
        if key not in memo:
            memo[key] = self._reach(ca, cb, me)
        return memo[key]

    def _reach(self, ca, cb, me):
        cells = self.fl.path(ca, cb, me)
        if cells is None and math.hypot(ca[0] - cb[0], ca[2] - cb[2]) > 6:
            key = (ca, cb, tuple(me))
            if key not in self.far_tried:                               # round a wall, by a gate off to the side
                self.far_tried.add(key)
                cells = self.fl.path(ca, cb, me, pad=PAD_FAR, most=FAR_EXPAND)
        if cells is None:
            return None
        pts = self.fl.pull(cells, me)
        doors = []
        for c in cells:
            if self.d.name(c[0], c[1], c[2]).endswith("_door") and [c[0], c[1], c[2]] not in doors:
                doors.append([c[0], c[1], c[2]])
        return pts, doors, len(cells)

    def work_post(self, me, main, refs, reach=18.0):
        """The nearest of the things named (note keys, marks) within reach of the main post that a body can work at
        and walk to: (point, yaw, what) or None."""
        cand = []
        for ref in refs:
            for (x, y, z) in self.pl.point(ref):
                dist = math.hypot(x + 0.5 - main[0], z + 0.5 - main[2])
                if 2.5 <= dist <= reach and abs(y - main[1]) <= 4:
                    cand.append((dist, ref, (x, y, z)))
        for dist, ref, (x, y, z) in sorted(cand):
            got = self.pl.free_post(x, y, z, (me,), ring=(1, 2))
            if got is None:
                continue
            at, yaw = got
            if math.hypot(at[0] - main[0], at[2] - main[2]) < 2.0:
                continue
            if self.reach(main, at, (me,)) is None:
                continue
            return at, yaw, ref
        return None

    def clear_of_stages(self, at, me):
        """An ambient NPC's post stays out of every quest NPC's talk room (AMBIENT_OFF_STAGE round its stage), but for
        the one whose shift it takes (SHIFTS). A quest NPC's own posts are its business."""
        if me in self.stages or me in self.quest:
            return True
        skip = SHIFTS.get(me, ())
        for n, st in self.stages.items():
            if n == me or n in skip:
                continue
            if abs(st["y"] - at[1]) <= 4 and \
                    math.hypot(st["x"] + 0.5 - at[0], st["z"] + 0.5 - at[2]) < AMBIENT_OFF_STAGE:
                return False
        return True

    def gather_post(self, me, main, refs, reach=60.0, ring=(2, 3), ordered=False, accept=None):
        """A place people gather (a fountain, a well, a bench) near the main post, a step off it, reachable. With
        `ordered` the first ref that has one wins (a tourist's sights), else the nearest of all. `accept(at, yaw, ref)`
        may pass a place over (None) or say what it becomes (its answer is returned instead)."""
        cand = []
        for i, ref in enumerate(refs):
            for (x, y, z) in self.pl.point(ref):
                dist = math.hypot(x + 0.5 - main[0], z + 0.5 - main[2])
                if 6.0 <= dist <= reach and abs(y - main[1]) <= 6:
                    cand.append(((i if ordered else 0), dist, ref, (x, y, z)))
        for _, dist, ref, (x, y, z) in sorted(cand)[:10]:
            big = ref.startswith("mark:")
            # a place holds a few, not the whole street (Robb, 2026-12-18: six people stood bunched round the Court
            # Fountain, "nich alle so blöd an 1 spot"): once two others stand within seven blocks of it, the next
            # one takes another place or stays at its post; and those who do gather stand well apart
            if sum(1 for t in self.pl.taken if abs(t[1] - y) < 4 and math.hypot(t[0] - x - 0.5, t[2] - z - 0.5) <= 7.0) >= 2:
                continue
            got = self.pl.free_post(x, y, z, (me,), ring=(2, 6) if big else ring, apart=3.2 if big else 1.6,
                                    fits=lambda at: math.hypot(at[0] - main[0], at[2] - main[2]) >= 5.0
                                    and self.clear_of_stages(at, me))
            if got is None:
                continue
            at, yaw = got
            if self.reach(main, at, (me,)) is None:
                continue
            if accept is not None:
                took = accept(at, yaw, ref)
                if took is None:
                    continue
                return took
            return at, yaw, ref
        return None

    def venue_post(self, me, main, kind, reach=110.0):
        v = self.pl.venue(kind)
        if v is None:
            return None
        (out, inside, face), cells = v
        if math.hypot(inside[0] - main[0], inside[2] - main[2]) > reach:
            return None
        centre = (sum(c[0] for c in cells) / len(cells) + 0.5, sum(c[2] for c in cells) / len(cells) + 0.5)
        # a free cell in the room, a little apart from the others there, not in the doorway
        order = sorted(cells, key=lambda c: (abs(math.hypot(c[0] + 0.5 - centre[0], c[2] + 0.5 - centre[1]) - 2.0),
                                             c[0], c[2]))
        if me in self.quest:                                            # version 2: talked to where it stands
            order = [c for c in order if math.hypot(c[0] - inside[0], c[2] - inside[2]) >= 2.0]
            got = self.room_post(me, order, main, toward=centre)
            return (got[0], got[1], kind) if got else None
        if self.reach(main, (inside[0] + 0.5, inside[1], inside[2] + 0.5), (me,)) is None:
            return None                                                 # the room's cells all hang on its door
        for c in order:
            at = (c[0] + 0.5, c[1], c[2] + 0.5)
            if math.hypot(at[0] - inside[0] - 0.5, at[2] - inside[2] - 0.5) < 2.0:
                continue
            if any(math.hypot(at[0] - t[0], at[2] - t[2]) < 1.6 and abs(t[1] - at[1]) < 3 for t in self.pl.taken):
                continue
            if not self.clear_of_stages(at, me):
                continue
            return at, yaw_to(at[0], at[2], centre[0], centre[1]), kind
        return None

    def home_post(self, me, main):
        got = self.pl.home_for(me, main)
        if got is None:
            return None
        at, yaw = got
        if self.reach(main, at, (me,)) is None:
            return None
        return at, yaw, "home"

    def street_posts(self, me, main, n=2, lo=8.0, hi=16.0):
        """Points along the street near the main post (the sweeper's beat): standable, reachable, apart."""
        out = []
        cx, cy, cz = int(math.floor(main[0])), int(main[1]), int(math.floor(main[2]))
        cand = []
        for dx in range(-int(hi), int(hi) + 1, 2):
            for dz in range(-int(hi), int(hi) + 1, 2):
                dist = math.hypot(dx, dz)
                if lo <= dist <= hi:
                    cand.append((dist, dx, dz))
        cand.sort(key=lambda t: (abs(t[0] - (lo + hi) / 2), t[1], t[2]))
        for dist, dx, dz in cand:
            for dy in (0, 1, -1):
                x, y, z = cx + dx, cy + dy, cz + dz
                if not self.fl.cell_ok(x, y, z, (me,)):
                    continue
                at = (x + 0.5, y, z + 0.5)
                # open ground: the cells round it standable too (a street, not a corner)
                if sum(self.fl.cell_ok(x + ex, y, z + ez, (me,)) for ex, ez in
                       ((1, 0), (-1, 0), (0, 1), (0, -1), (2, 0), (-2, 0), (0, 2), (0, -2))) < 7:
                    continue
                if any(math.hypot(at[0] - p[0], at[2] - p[2]) < lo for p in out):
                    continue
                if any(math.hypot(at[0] - t[0], at[2] - t[2]) < 3.0 and abs(t[1] - y) < 3 for t in self.pl.taken):
                    continue
                if self.reach(main, at, (me,)) is None:
                    continue
                out.append(at)
                break
            if len(out) >= n:
                break
        return out

    def lamp_posts(self, me, main, most=5, reach=40.0):
        """The street lamps near the main post, a cell beside each where the lighter stands, in walking order."""
        lamps = []
        for L in self.d.isle.get("lamps", []):
            if not isinstance(L, dict) or L.get("kind") not in ("post", "wall", "hang"):
                continue
            dist = math.hypot(L["x"] + 0.5 - main[0], L["z"] + 0.5 - main[2])
            if 4.0 <= dist <= reach and -1 <= L["y"] - main[1] <= 6:
                lamps.append((dist, L))
        lamps.sort(key=lambda t: t[0])
        got = []
        for dist, L in lamps:
            gy = main[1]
            post = None
            for y in range(L["y"] - 1, L["y"] - 7, -1):                # the lamp's foot on the street
                if self.fl.stand(L["x"], y, L["z"]) or not self.d.free(L["x"], y - 1, L["z"]):
                    gy = y
                    break
            post = self.pl.free_post(L["x"], gy, L["z"], (me,), ring=(1, 2), apart=1.2)
            if post is None:
                continue
            at, yaw = post
            if any(math.hypot(at[0] - g[0][0], at[2] - g[0][2]) < 6.0 for g in got):
                continue
            if self.reach(main, at, (me,)) is None:
                continue
            light = L.get("light") or [L["x"], L["y"], L["z"]]           # the lamp's light block (LampAccess)
            got.append((at, yaw, [int(v) for v in light]))
            if len(got) >= most:
                break
        # walking order: nearest neighbour from the main post
        order, left, here = [], list(got), main
        while left:
            nxt = min(left, key=lambda g: math.hypot(g[0][0] - here[0], g[0][2] - here[2]))
            order.append(nxt)
            left.remove(nxt)
            here = nxt[0]
        return order

    def water_post(self, me, main, reach=22.0, fits=None, anchor=None):
        """A cell at the water's edge (a jetty, the quay) with open water before it: where a line is cast. `anchor`:
        the NPC whose spot `main` is, when it is not the walker's own (a walk may start at that spot)."""
        cx, cy, cz = int(math.floor(main[0])), int(main[1]), int(math.floor(main[2]))
        mine = (me,) if anchor is None else (me, anchor)
        cand = []
        for dx in range(-int(reach), int(reach) + 1):
            for dz in range(-int(reach), int(reach) + 1):
                dist = math.hypot(dx, dz)
                if dist > reach or dist < 3:
                    continue
                for dy in (0, -1, 1, -2):
                    x, y, z = cx + dx, cy + dy, cz + dz
                    if not self.fl.cell_ok(x, y, z, mine):
                        continue
                    for f, (fx, fz) in DIRS.items():
                        # open water right before the feet and a cell further, a cell or two below them
                        wet = all(self.d.name(x + fx * k, y, z + fz * k) in ("air", "light")
                                  and (self.d.name(x + fx * k, y - 1, z + fz * k) == "water"
                                       or (self.d.name(x + fx * k, y - 1, z + fz * k) in ("air", "light")
                                           and self.d.name(x + fx * k, y - 2, z + fz * k) == "water"))
                                  for k in (1, 2))
                        if not wet:
                            continue
                        cand.append(((dist, abs(dy), x, z), (x + 0.5, y, z + 0.5), YAW[f]))
                    break
        for k, at, yaw in sorted(cand)[:600]:
            if any(math.hypot(at[0] - t[0], at[2] - t[2]) < 2.0 and abs(t[1] - at[1]) < 3 for t in self.pl.taken):
                continue
            if fits is not None and not fits(at):
                continue
            if self.reach(main, at, mine) is None:
                continue
            return at, yaw, "water"
        return None

    def aux_point(self, me, at, refs, reach=11.0):
        """The second point of a carrying work: the nearest crate stack, sack pile, hoist ... within a few steps of
        the post, a cell beside it walkable from the post. [x, y, z] or None."""
        cand = []
        for ref in refs:
            for (x, y, z) in self.pl.point(ref):
                dist = math.hypot(x + 0.5 - at[0], z + 0.5 - at[2])
                if 2.0 <= dist <= reach and abs(y - at[1]) <= 2:
                    cand.append((dist, (x, y, z)))
        for dist, (x, y, z) in sorted(cand):
            got = self.pl.free_post(x, y, z, (me,), ring=(1, 1), apart=0.0)
            if got is None:
                continue
            p, yaw = got
            if math.hypot(p[0] - at[0], p[2] - at[2]) < 2.0:
                continue
            w = self.reach(at, p, (me,))
            if w is None or w[2] > 18:
                continue
            return p, yaw, w
        return None

    # ---------------------------------------------------------------- one life
    def live(self, me, spec, main, main_yaw, ambient=None, main_extra=None):
        posts = {}
        acts = spec.get("main") or ["look"]
        posts["main"] = self.post(main, main_yaw, acts, "main", talk=True)
        st = self.stages.get(me) or {}
        if st.get("desk"):
            posts["main"]["desk"] = True                                # behind its counter or desk (TalkUx)
        if st.get("inside"):
            posts["main"]["inside"] = True
            posts["main"]["building"] = st.get("building")
        if main_extra:
            posts["main"].update({k: v for k, v in main_extra.items() if k not in ("by",)})
            if main_extra.get("by"):
                posts["main"]["by"] = main_extra["by"]
        quest = me in self.quest
        day = "stay" if spec.get("stay") else spec.get("day", "worker")
        if quest and st.get("inside"):                                  # PLAN.md: never leaves its building
            day = "stay" if me in SERVICE else ("smith" if me == "booster_tutor" else "inside")
        elif day == "stay" and me not in SERVICE and self.home_of.get(me) is not None:
            day = "inside"                                              # at its post all day, at home at night
        tmpl = DAYS[day]
        roles = self.role_of.get(me) or []
        if any(p.get("lamp") for r in roles for p in r["posts"]):     # the scene's round replaces its own lamps
            tmpl = {k: ("home" if v in ("lamps", "snuff") else v) for k, v in tmpl.items()}
        need = set(tmpl.values()) - {"main"}
        if quest and st.get("inside"):
            need &= {"home"}
        if "work" in need and spec.get("work_post"):
            at, yaw, wacts, what = spec["work_post"][:4]
            inb = {"building": spec["work_post"][4], "inside": True} if len(spec["work_post"]) > 4 else {}
            posts["work"] = self.post(at, yaw, wacts, "work", by=what, **inb)
            self.pl.take(at)
        if "work" in need and spec.get("work"):
            w = spec["work"]
            got = self.work_post(me, main, w["near"])
            if got:
                at, yaw, what = got
                posts["work"] = self.post(at, yaw, w["acts"], "work", by=what)
                self.pl.take(at)
            elif spec.get("day") == "fisher":
                got = self.water_post(me, main)
                if got:
                    posts["work"] = self.post(got[0], got[1], ["fish_line", "haul_net"], "work", by="water")
                    self.pl.take(got[0])
        if "work" in need and "work" not in posts and day == "fisher":
            got = self.water_post(me, main)
            if got:
                posts["work"] = self.post(got[0], got[1], ["fish_line"], "work", by="water")
                self.pl.take(got[0])
        if "break" in need:
            def seated(at, yaw, what):
                # round islewalk: a bite on the bench is taken seated; a bench with no free seat (or one on a porch
                # whose sitter would stand up outside its rooms) is passed for the next place, never stood before
                if what != "bench":
                    return at, yaw, what, None
                seat = self.bench_seat(me, at, main)
                return None if seat is None else (seat[0], seat[1], what, seat[2])
            got = self.gather_post(me, main, spec.get("break") or ["mark:fountain", "well", "mark:market_cross",
                                                                  "bench", "noticeboard"],
                                   ordered=bool(spec.get("break")), accept=seated)
            if got:
                at, yaw, what, extra = got
                if extra:
                    posts["break"] = self.post(at, yaw, BREAK_ACTS["bench"], "break", by=what, **extra)
                else:
                    posts["break"] = self.post(at, yaw, BREAK_ACTS.get(what, ["look"]), "break", by=what)
                self.pl.take(at)
        if "sights" in need:
            got = self.gather_post(me, main, ["mark:vista_harbour", "mark:belvedere", "mark:fountain",
                                              "mark:market_cross"], reach=80.0, ring=(1, 3), ordered=True)
            if got:
                at, yaw, what = got
                posts["sights"] = self.post(at, yaw, COMMON["sights"], "sights", by=what)
                self.pl.take(at)
        if "change" in need:
            got = self.change_post(me, main)
            if got:
                at, yaw, what = got
                posts["change"] = self.post(at, yaw, COMMON["change"], "change", by=what)
                self.pl.take(at)
        if "evening" in need:
            kind = spec.get("evening", "home")
            got = None
            if kind in ("tavern", "inn") and not quest:
                for bid, vkind in self.evening_venues(main):
                    got = self.venue_seat(me, main, vkind, only=bid) or self.table_post(me, main, vkind, only=bid)
                    if got:
                        self.venue_load[bid] = self.venue_load.get(bid, 0) + 1
                        break
            if got is None and kind in ("tavern", "inn"):
                got = self.venue_post(me, main, kind)
            if got:
                at, yaw, what = got[:3]
                extra = got[3] if len(got) > 3 else {}
                acts = ["music", "drink"] if day == "busker" else (["serve", "drink"] if day == "innkeeper"
                                                                    else COMMON["evening"])
                posts["evening"] = self.post(at, yaw, acts, "evening", by=what, **extra)
                self.pl.take(at)
        if "home" in need or ("evening" in need and "evening" not in posts):
            got = self.night_post(me, main, self.talk_ok(posts["main"]))
            if got is None and me not in SERVICE and not (quest and st.get("inside")):
                got = self.bench_night(me, main, quest=quest)
            if got:
                at, yaw, extra = got
                hacts = extra.pop("acts", [])
                posts["home"] = self.post(at, yaw, hacts, "home", by=extra.pop("by", "home"), inside=True, **extra)
                self.pl.take(at)
        if "sweep" in need:
            for i, at in enumerate(self.street_posts(me, main, 2)):
                posts["sweep%d" % (i + 1)] = self.post(at, main_yaw + 90.0 * (i + 1), ["sweep"], "sweep")
                self.pl.take(at)
        if "lamps" in need or "snuff" in need:
            route = self.lamp_posts(me, main)
            if "lamps" in need:                                         # dusk: lit one after another
                for i, (at, yaw, lamp) in enumerate(route):
                    posts["lamp%d" % (i + 1)] = self.post(at, yaw, ["light_lamp"], "lamps", lamp=lamp, lamp_on=True)
                    self.pl.take(at)
            if "snuff" in need:                                         # dawn: put out the other way round
                for i, (at, yaw, lamp) in enumerate(reversed(route)):
                    posts["snuff%d" % (i + 1)] = self.post(at, yaw, ["light_lamp"], "snuff", lamp=lamp,
                                                           lamp_on=False)
        if "watch" in need:
            for i, at in enumerate(self.street_posts(me, main, 3, 10.0, 22.0)):
                posts["watch%d" % (i + 1)] = self.post(at, main_yaw, COMMON["watch"], "watch")
                self.pl.take(at)
        wins = self.role_posts(me, roles, posts, main) if roles else []
        # the carrying works: a second point beside the post
        for key, p in posts.items():
            if p.get("aux"):
                continue
            if any(a in ("carry", "sack") for a in p["acts"]):
                here = (p["at"][0], int(round(p["at"][1] + 0.49)), p["at"][2])
                got = self.aux_point(me, here, ["crates", "sacks", "barrels", "baskets", "cargo", "hoist", "crate",
                                                "woodpile", "timberstack", "wagon", "handcart", "coop", "cask",
                                                "fishrack", "well"]) or self.aux_point(me, here, ["door"])
                if got is None:
                    p["acts"] = [a for a in p["acts"] if a not in ("carry", "sack")] or ["look"]
                else:
                    pt, yaw, (pts, doors, n) = got
                    p["aux"] = {"at": P3(pt), "yaw": norm_yaw(yaw), "way": [P3(q) for q in pts]}
        if quest and st.get("inside") and "home" in posts and posts["home"].get("pose") != "sleep":
            del posts["home"]                                           # no bed of its own there: it stays put
        # version 2: every post within the routine's range of the main post; may a player talk to it where it
        # stands (the talk field's room)? A quest NPC is talked to where it stands: a post without the room goes
        for k in list(posts):
            if k == "main":
                continue
            p = posts[k]
            if math.hypot(p["at"][0] - main[0], p["at"][2] - main[2]) > (ROUTINE_HOME if p["kind"] == "home"
                                                                         else ROUTINE):
                self.bad.append("%s: post %s lies beyond the routine's range, dropped" % (me, k))
                del posts[k]
                continue
            p["talk"] = self.talk_ok(p)
            if quest and not p["talk"] and p["kind"] != "scene" and p.get("pose") != "sleep" \
                    and not self.talk_near(p):                          # a sleeper's bed: night_post's own rule
                self.bad.append("%s: post %s has no talk room within %d blocks, dropped" % (me, k, TALK_REACH))
                del posts[k]
        for attempt in range(3):
            dayrows = self.hours_of(tmpl, posts)
            if wins:
                dayrows = overlay(dayrows, self.role_rows(me, wins, posts, main, dayrows))
            far = {k for k, p in posts.items() if p["kind"] == "scene"
                   and math.hypot(p["at"][0] - main[0], p["at"][2] - main[2]) > ROLE_MAIN_LEG}
            ways = self.walks_of(me, posts, dayrows, skip_main=far)
            # a post nobody can walk to (and no walk from it) goes; its slots fall back
            gone = False
            for k in list(posts):
                if k == "main":
                    continue
                if not any(k in key.split(">") for key in ways):
                    self.bad.append("%s: post %s has no walk, dropped" % (me, k))
                    del posts[k]
                    gone = True
            if not gone:
                break
        for row in dayrows:
            row[2] = [k for k in row[2] if k in posts] or ["main"]
        entry = {"trade": spec.get("trade"), "day": day, "stay": day == "stay", "posts": posts,
                 "hours": dayrows, "walks": ways}
        if ambient is not None:
            entry["ambient"] = True
        self.npcs[me] = entry
        return entry

    def hours_of(self, tmpl, posts):
        """The day, slot by slot, each slot's post resolved through FALLBACK to one it has."""
        dayrows = []
        for slot, a, b in SLOTS:
            want = tmpl[slot]
            kinds = [k for k in posts if k == want or posts[k]["kind"] == want]
            seen = set()
            while not kinds and want not in seen:
                seen.add(want)
                want = FALLBACK.get(want, "main")
                kinds = [k for k in posts if k == want or posts[k]["kind"] == want]
            dayrows.append([a, b, kinds or ["main"]])
        return dayrows

    def walks_of(self, me, posts, dayrows, skip_main=()):
        """The walks: every post to and from main (a far post of a scene's role where a walk is found: `skip_main`
        is kept for the callers), and from each slot's posts to the next slot's."""
        legs = set()
        for k in posts:                                                 # every post to and from main (a far post of
            if k != "main":                                             # a scene's role too, where a walk is found)
                legs.add(("main", k))
        for i in range(len(dayrows)):
            cur, nxt = dayrows[i][2], dayrows[(i + 1) % len(dayrows)][2]
            for j in range(len(cur) - 1):
                legs.add((cur[j], cur[j + 1]))
            if len(cur) > 1:
                legs.add((cur[-1], cur[0]))
            if cur[-1] != nxt[0]:
                legs.add((cur[-1], nxt[0]))
        ways = {}
        for a, b in sorted(legs):
            if a == b or a not in posts or b not in posts or "%s>%s" % (b, a) in ways:
                continue
            pa, pb = posts[a]["at"], posts[b]["at"]
            fa = (pa[0], int(round(pa[1] + 0.49)), pa[2])
            fb = (pb[0], int(round(pb[1] + 0.49)), pb[2])
            w = self.reach(fa, fb, (me,))
            if w is None:
                continue
            pts, doors, n = w
            ways["%s>%s" % (a, b)] = {"way": [P3((q[0], self.fl.feet_y(int(math.floor(q[0])), int(q[1]),
                                                                        int(math.floor(q[2]))), q[2])) for q in pts],
                                      "doors": doors, "cells": n}
        return ways

    # ---------------------------------------------------------------- version 2: the scenes' roles
    def role_posts(self, me, roles, posts, main):
        """The posts of the NPC's roles in the scenes (scenes-roles.json), put into its posts: each at the role's
        point or, where a body cannot stand there (a prop, another NPC's spot), the nearest cell beside it. A porter
        whose posts go to and fro between two points gets one post with the other point as the place it carries to.
        Returns the windows (key, from, to, role) in ticks of the world's clock."""
        wins = []
        for r in roles:
            rid = "%s/%s" % (r["scene"], r["role"])
            rp = [dict(q) for q in r.get("posts", [])]
            spots = []
            for q in rp:
                if tuple(q["at"]) not in spots:
                    spots.append(tuple(q["at"]))
            carry_to = None
            if len(rp) > 2 and len(spots) == 2 and all(q["acts"] == ["carry"] for q in rp):
                ends = sorted(rp, key=lambda q: ((q["hours"][0] - rp[0]["hours"][0]) % DAY))
                one = dict(ends[0], key=ends[0]["key"].rstrip("_0123456789") or ends[0]["key"],
                           hours=[ends[0]["hours"][0], ends[-1]["hours"][1]])
                carry_to = [q for q in rp if tuple(q["at"]) != tuple(one["at"])][0]
                rp = [one]
            for q in rp:
                x, y, z = q["at"]
                fy = int(round(y + 0.49))
                at = (x, fy, z)
                if not self.fl.point_ok(x, fy, z, (me,)):
                    got = self.pl.free_post(int(math.floor(x)), fy, int(math.floor(z)), (me,), ring=(1, 2), apart=0.0)
                    if got is None:
                        self.bad.append("%s: %s post %s at %s: no cell to stand in, left to the scene" % (
                            me, rid, q["key"], q["at"]))
                        continue
                    at = got[0]
                acts = []
                for act in q.get("acts") or ["look"]:
                    if act == "work":
                        acts += ROLE_WORK.get(rid, ["look"])
                    else:
                        acts += ROLE_ROLE_ACTS.get((rid, act)) or ROLE_ACTS.get(act, [act])
                acts = [a for i, a in enumerate(acts) if a not in acts[:i]]
                key = q["key"] if q["key"] not in posts else "%s_%s" % (r["scene"], q["key"])
                extra = {"by": rid, "scene": r["scene"]}
                yaw = q.get("yaw", 0.0)
                if q.get("ride"):
                    extra["pose"] = "sit"
                    extra["ride"] = dict(q["ride"])
                if q.get("lamp") is not None:
                    extra["lamp"] = [int(v) for v in q["lamp"]]
                    extra["lamp_on"] = bool(q.get("lamp_on"))
                    yaw = yaw_to(at[0], at[2], q["lamp"][0] + 0.5, q["lamp"][2] + 0.5)
                posts[key] = self.post(at, yaw, acts, "scene", **extra)
                if carry_to is not None:
                    tx, ty, tz = carry_to["at"]
                    w = self.reach(at, (tx, int(round(ty + 0.49)), tz), (me,))
                    if w is not None:
                        pts, doors, n = w
                        posts[key]["aux"] = {"at": P3((tx, ty, tz)), "yaw": norm_yaw(carry_to.get("yaw", 0.0)),
                                             "way": [P3(pt) for pt in pts]}
                wins.append((key, int(q["hours"][0]) % DAY, int(q["hours"][1]) % DAY, rid))
        return wins

    def role_rows(self, me, wins, posts, main, base):
        """The roles' windows as rows of the NPC's day: each post's row from where the post before it in the same
        role ends (the walk between lies in the gap), or, after a long gap, a walk's time before its window (from
        where its day has it then); written as early as the jar keeps this NPC late."""
        late = stable(me) % (LATE + 1)

        def where(t):                                                    # the base day's post at real tick t
            st = (t - late) % DAY
            for a, b, keys in base:
                if (a <= st < b) if a < b else (st >= a or st < b):
                    k = keys[0] if keys and keys[0] in posts else "main"
                    return posts[k]["at"]
            return posts["main"]["at"]

        rows = []
        by_role = {}
        for w in wins:
            if w[0] in posts:
                by_role.setdefault(w[3], []).append(w)
        for rid, ws in by_role.items():
            # the role's own day starts after its longest pause
            ring = sorted(ws, key=lambda w: w[1])
            s0, gap = ring[0][1], -1
            for i, w in enumerate(ring):
                prev = ring[i - 1]
                pause = (w[1] - prev[2]) % DAY if len(ring) > 1 else DAY
                if pause > gap:
                    s0, gap = w[1], pause
            un = sorted(((w[1] - s0) % DAY, (w[1] - s0) % DAY + max(20, (w[2] - w[1]) % DAY), w[0]) for w in ws)
            prev_end, prev_at = None, None
            for a, b, key in un:
                at = posts[key]["at"]
                if prev_end is not None and a - prev_end <= ROLE_GAP:
                    start = prev_end
                else:
                    src = prev_at if prev_end is not None and a - prev_end <= 2 * ROLE_GAP else where(a + s0 - 600)
                    lead = math.hypot(at[0] - src[0], at[2] - src[2]) * 1.3 / DIRECTOR_WALK
                    start = a - int(max(60, min(1500, lead)))
                    if prev_end is not None:
                        start = max(start, prev_end)
                rows.append([(start + s0 - late) % DAY, (b + s0 - late) % DAY, [key]])
                prev_end, prev_at = b, at
        return rows

    # ---------------------------------------------------------------- version 2: homes, beds, seats
    def beside(self, me, x, z, fy, prefer=None, b=None):
        """A cell a body stands in next to a bed or a seat at (x, z) on the floor fy, the one along `prefer` (a unit
        vector: beyond a bed's foot, before a chair) first: (x, fy, z) or None. With the building `b` the cell lies in
        one of its rooms (the bunks along the harbour lodging's south wall had their nearest free cell out in the
        lane: four sleepers walked outside and lay down through the wall)."""
        cand = []
        if prefer is not None:
            cand += [(x + prefer[0] * r, z + prefer[1] * r) for r in (1.5, 1.0, 2.0)]
        for ax, az in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (-1, 1), (1, -1), (-1, -1)):
            cand += [(x + ax * 1.0, z + az * 1.0), (x + ax * 1.5, z + az * 1.5)]
        for (cx, cz) in cand:
            ix, iz = int(math.floor(cx)), int(math.floor(cz))
            for dy in (0, 1, -1):
                if self.fl.cell_ok(ix, fy + dy, iz, (me,)):
                    at = (ix + 0.5, fy + dy, iz + 0.5)
                    if any(math.hypot(at[0] - t[0], at[2] - t[2]) < 0.9 and abs(t[1] - at[1]) < 2
                           for t in self.pl.taken):
                        continue
                    if b is not None and not self.in_room(b, at):
                        continue
                    return at
        return None

    def door_cell(self, b, me):
        """The cell inside a building's door where a body stands (its first door that has one), and its facing into
        the room, or None."""
        for (out, inside, face, rec) in self.pl.doors():
            if rec is b and face in DIRS:
                cells = self.pl.room_cells(inside, 40)
                for c in cells[2:] + cells[:2]:
                    at = (c[0] + 0.5, c[1], c[2] + 0.5)
                    if any(math.hypot(at[0] - t[0], at[2] - t[2]) < 1.2 and abs(t[1] - at[1]) < 2
                           for t in self.pl.taken):
                        continue
                    return at, YAW[face] + 180.0
        return None

    def talk_ok(self, p):
        """Has the post the talk field's room (check.py: stage_room where it stands, desk_room behind its counter,
        bed_room asleep)?"""
        x, y, z = int(math.floor(p["at"][0])), int(round(p["at"][1] + 0.49)), int(math.floor(p["at"][2]))
        if p.get("pose") == "sleep":
            return not check.bed_room(self.d, p["bed"])
        if p.get("desk"):
            return not check.desk_room(self.d, x, y, z, facing_of(p["yaw"]))
        return not check.stage_room(self.d, x, y, z, facing_of(p["yaw"]))

    def talk_near(self, p):
        """Can a quest NPC clicked at this post be talked to there or a few steps off (LifeDirector: without the
        room where it stands it steps to the nearest cell within TALK_REACH that has it, on the blocks alone, as
        StageRoom does)? A sitter or sleeper stands up at the post's spot first."""
        x0, y0, z0 = int(math.floor(p["at"][0])), int(round(p["at"][1] + 0.49)), int(math.floor(p["at"][2]))
        cells = sorted(((dx, dz) for dx in range(-TALK_REACH, TALK_REACH + 1) for dz in range(-TALK_REACH, TALK_REACH + 1)
                        if dx * dx + dz * dz <= TALK_REACH * TALK_REACH), key=lambda c: c[0] * c[0] + c[1] * c[1])
        for dx, dz in cells:
            for dy in (0, 1, -1):
                x, y, z = x0 + dx, y0 + dy, z0 + dz
                if not self.fl.stand(x, y, z):
                    continue
                if any(room_fits(self.d, x, y, z, fx, fz) for fx, fz in DIRS.values()) \
                        and self.straight((p["at"][0], y0, p["at"][2]), (x + 0.5, y, z + 0.5)):
                    return True
                break
        return False

    def straight(self, a, b):
        """LifeDirector.straight: a floor under every step of the straight line from a to b (never up or down more
        than a block at a time), ending on b's height."""
        fy = a[1]
        n = max(1, int(math.ceil(math.hypot(b[0] - a[0], b[2] - a[2]) / 0.4)))
        for i in range(1, n + 1):
            x = a[0] + (b[0] - a[0]) * i / n
            z = a[2] + (b[2] - a[2]) * i / n
            cx, cz = int(math.floor(x)), int(math.floor(z))
            for dy in (0, 1, -1):
                if self.fl.stand(cx, fy + dy, cz):
                    fy += dy
                    break
            else:
                return False
        return abs(fy - b[1]) <= 1

    def room_post(self, me, cells, main, toward=None):
        """A cell of a room where a quest NPC can stand and be talked to (stage_room for one of its facings):
        (at, yaw) or None."""
        for c in cells:
            at = (c[0] + 0.5, c[1], c[2] + 0.5)
            if any(math.hypot(at[0] - t[0], at[2] - t[2]) < 1.6 and abs(t[1] - at[1]) < 3 for t in self.pl.taken):
                continue
            faces = list(YAW)
            if toward is not None:
                faces.sort(key=lambda f: abs(((YAW[f] - yaw_to(at[0], at[2], toward[0], toward[1])) + 180.0) % 360.0
                                             - 180.0))
            for f in faces:
                if check.stage_room(self.d, c[0], c[1], c[2], f):
                    continue
                if self.reach(main, at, (me,)) is None:
                    break
                return at, YAW[f]
        return None

    def night_post(self, me, main, main_talk=False):
        """Where an NPC spends its nights (version 2): its own bed in the house the roster gave it (asleep), else a
        seat there (by the fire, at the table), else a cell inside its door. A quest NPC only where it can be talked
        to (a bed with bed_room, a cell with stage_room). (at, yaw, extra) or None."""
        b = self.home_of.get(me)
        why = self.night_why.setdefault(me, [])
        if b is None:
            why.append("no home of its own (roster)")
            return None
        quest = me in self.quest
        it = b.get("interior") or {}
        guest = me in (b.get("guests") or [])
        sleep = b.get("sleep") or {}
        theirs = {bed_key(v["bed"]) for k, v in sleep.items() if v and k != me}
        beds = []
        if sleep.get(me):
            beds.append(list(sleep[me]["bed"][:4]))
        rest = [bd for bd in it.get("beds", []) if bed_key(bd) not in theirs]
        rank = {"bunk": 0, "bunk_up": 1, "bed": 2} if guest else {"bed": 0, "bunk": 1, "bunk_up": 2}
        rest.sort(key=lambda bd: (rank.get(bd[4] if len(bd) > 4 else "bed", 3), bd[0], bd[2], bd[1]))
        beds += [list(bd[:4]) for bd in rest]
        if not beds:
            why.append("#%s has no bed free" % b.get("id"))
        for bed in beds:
            key = bed_key(bed)
            if key in self.bed_taken:
                why.append("bed taken")
                continue
            fy = int(math.floor(bed[1]))
            fx, fz = -math.sin(math.radians(bed[3])), math.cos(math.radians(bed[3]))
            at = self.beside(me, bed[0], bed[2], fy, prefer=(fx, fz), b=b)
            if at is None or math.hypot(at[0] - main[0], at[2] - main[2]) > ROUTINE_HOME:
                why.append("bed: no cell beside" if at is None else "bed beyond the routine's range (%d)"
                           % math.hypot(at[0] - main[0], at[2] - main[2]))
                continue
            if quest and check.bed_room(self.d, bed) and not self.talk_near({"at": at}) \
                    and not self.wake_room(me, at, main, main_talk):
                why.append("bed: no talk room")
                continue
            if self.reach(main, at, (me,)) is None:
                why.append("bed: no way from the main post")
                continue
            self.bed_taken.add(key)
            return at, yaw_to(at[0], at[2], bed[0], bed[2]), {"pose": "sleep", "bed": [r2(v) for v in bed],
                                                              "by": "bed"}
        if not quest:
            for seat in it.get("sits", []):
                key = (round(seat[0], 1), round(seat[2], 1))
                if key in self.seat_taken or (len(seat) > 4 and seat[4] == "desk"):
                    continue
                fy = int(math.floor(seat[1]))
                fx, fz = -math.sin(math.radians(seat[3])), math.cos(math.radians(seat[3]))
                at = self.beside(me, seat[0], seat[2], fy, prefer=(fx, fz), b=b)
                if at is None or math.hypot(at[0] - main[0], at[2] - main[2]) > ROUTINE_HOME:
                    continue
                if self.reach(main, at, (me,)) is None:
                    continue
                self.seat_taken.add(key)
                kind = seat[4] if len(seat) > 4 else "table"
                return at, seat[3], {"pose": "sit", "seat": [r2(v) for v in seat[:4]], "by": kind,
                                     "acts": list(SIT_ACTS.get(kind, ["look"]))}
        for (out, inside, face, rec) in self.pl.doors():
            if rec is not b:
                continue
            if math.hypot(inside[0] - main[0], inside[2] - main[2]) > ROUTINE_HOME:
                why.append("door beyond the routine's range (%d)" % math.hypot(inside[0] - main[0], inside[2] - main[2]))
                continue
            cells = self.pl.room_cells(inside, 60)
            if quest:
                got = self.room_post(me, cells, main)
                if got:
                    return got[0], got[1], {"by": "home"}
                why.append("room: no talk room")
                continue
            for c in cells[2:] + cells[:2]:
                at = (c[0] + 0.5, c[1], c[2] + 0.5)
                if any(math.hypot(at[0] - t[0], at[2] - t[2]) < 1.2 and abs(t[1] - at[1]) < 2 for t in self.pl.taken):
                    continue
                if self.reach(main, at, (me,)) is None:
                    continue
                return at, YAW.get(face, 0.0) + 180.0, {"by": "home"}
        return None

    def wake_room(self, me, at, main, main_talk):
        """A quest NPC woken in its bed where nothing near has the talk field's room: LifeDirector walks it along its
        way to its main post (out of its door, to its desk) to the first spot that has the room, at most WAKE_WALK
        blocks, or to the main post itself when that is near and has its talk room. Is there such a spot?"""
        got = self.reach(at, main, (me,))
        if got is None:                                                 # the plan's walks go both ways
            back = self.reach(main, at, (me,))
            got = (back[0][::-1], back[1], back[2]) if back else None
        if got is None:
            return False
        pts, doors, n = got
        walked = 0.0
        for a, b in zip(pts, pts[1:]):
            seg = math.hypot(b[0] - a[0], b[2] - a[2])
            k = max(1, int(math.ceil(seg)))
            for i in range(1, k + 1):
                walked += seg / k
                if walked > WAKE_WALK:
                    return False
                x = a[0] + (b[0] - a[0]) * i / k
                z = a[2] + (b[2] - a[2]) * i / k
                y = b[1] if i == k else a[1]
                cx, cz = int(math.floor(x)), int(math.floor(z))
                for dy in (0, 1, -1):
                    if self.fl.stand(cx, int(y) + dy, cz):
                        if any(room_fits(self.d, cx, int(y) + dy, cz, fx, fz) for fx, fz in DIRS.values()):
                            return True
                        break
        return main_talk

    def bench_night(self, me, main, reach=24.0, quest=False):
        """No bed of its own (the recruits by the arena, Tackle in his crowded cottage): the bench before its door, else
        one near its post, for the night: (at, yaw, extra) or None. A quest NPC only where it can be talked to."""
        near = [(main, reach)]
        b = self.home_of.get(me)
        if b is not None:
            for (out, inside, face, rec) in self.pl.doors():
                if rec is b:
                    near.insert(0, ((out[0] + 0.5, out[1], out[2] + 0.5), 6.0))
                    break
        for (cx, cy, cz), r in near:
            cand = []
            for s in self.seats:
                key = (round(s["x"], 1), round(s["z"], 1))
                if key in self.seat_taken:
                    continue
                d = math.hypot(s["x"] - cx, s["z"] - cz)
                if d <= r and abs(s["y"] - cy) <= 4:
                    cand.append((d, key, s))
            for d, key, s in sorted(cand, key=lambda c: c[:2]):
                out = s.get("out") or [s["x"], s["y"], s["z"]]
                at = (int(math.floor(out[0])) + 0.5, int(out[1]), int(math.floor(out[2])) + 0.5)
                if not self.fl.cell_ok(int(math.floor(at[0])), at[1], int(math.floor(at[2])), (me,)):
                    at = self.beside(me, s["x"], s["z"], int(math.floor(s["y"])))
                if at is None or math.hypot(at[0] - main[0], at[2] - main[2]) > ROUTINE_HOME:
                    continue
                if quest and not self.talk_near({"at": at}):
                    continue
                if self.reach(main, at, (me,)) is None:
                    continue
                self.seat_taken.add(key)
                return at, s["yaw"], {"pose": "sit", "seat": [r2(s["x"]), r2(s["y"]), r2(s["z"]), r2(s["yaw"])],
                                      "by": "bench", "acts": ["look"]}
        return None

    def bench_seat(self, me, at, main, reach=3.5):
        """A free seat of the bench a break is taken at (round islewalk: nobody eats standing before a bench), near
        the spot gather_post found: (at, yaw, extra) or None."""
        cand = []
        for s in self.seats:
            key = (round(s["x"], 1), round(s["z"], 1))
            d = math.hypot(s["x"] - at[0], s["z"] - at[2])
            if key not in self.seat_taken and d <= reach and abs(s["y"] - at[1]) <= 2:
                cand.append((d, key, s))
        for d, key, s in sorted(cand, key=lambda c: c[:2]):
            out = s.get("out") or [s["x"], s["y"], s["z"]]
            stand = (int(math.floor(out[0])) + 0.5, int(out[1]), int(math.floor(out[2])) + 0.5)
            if not self.fl.cell_ok(int(math.floor(stand[0])), stand[1], int(math.floor(stand[2])), (me,)):
                stand = self.beside(me, s["x"], s["z"], int(math.floor(s["y"])))
            if stand is None or self.reach(main, stand, (me,)) is None:
                continue
            if not self.seat_stand_ok(s, stand):
                continue
            self.seat_taken.add(key)
            return stand, s["yaw"], {"pose": "sit", "seat": [r2(s["x"]), r2(s["y"]), r2(s["z"]), r2(s["yaw"])]}
        return None

    def seat_stand_ok(self, s, stand):
        """A seat inside a building's box (a bench on a porch under its roof) counts as that building's: the body
        that sits there must stand up into one of its rooms, the rule check.py's life_rooms keeps. A bench out in the
        open has no such building and is always fine."""
        for b in self.pl.buildings:
            bx = b.get("box") or [0, 0, 0, -1, -1, -1]
            if bx[0] <= s["x"] < bx[3] + 1 and bx[2] <= s["z"] < bx[5] + 1 and bx[1] <= s["y"] <= bx[4]:
                return Life.in_room(b, stand)
        return True

    @staticmethod
    def in_room(b, at):
        """The cell lies in one of the building's rooms on the storey its feet stand on (a post by a piece stays on the
        piece's side of the wall: the journeyman's forge stands against the forge's north wall, and the nearest free
        cell two steps from it lay out in the lane). A building with no rooms on record (an open shed) lets it be."""
        rooms = [(st, r) for st in (b.get("storeys") or []) for r in (st.get("rooms") or [])]
        if not rooms:
            return True
        x, z, y = int(math.floor(at[0])), int(math.floor(at[2])), at[1]
        return any(st["floor"] < y <= st["ceiling"] and r[0] <= x <= r[2] and r[1] <= z <= r[3] for st, r in rooms)

    def door_reach(self, b, at, me):
        """A body walks from the building's door in to this cell (a piece's post inside a furnished room)."""
        key = b.get("id")
        if key not in self.door_in:
            self.door_in[key] = None
            for (out, inside, face, rec) in self.pl.doors():
                if rec is b:
                    self.door_in[key] = (inside[0] + 0.5, inside[1], inside[2] + 0.5)
                    break
        start = self.door_in[key]
        return start is None or self.reach(start, at, me) is not None

    def table_post(self, me, main, kind, only=None):
        """An evening at a table of the nearest tavern or inn, standing at its corner with a drink (version 2, the
        ambient people): the tables with the fewest guests first, so the evening spreads over the room, and never in
        the host's talk room. A corner counts when the room behind the venue's door reaches it and the door is
        reached from the main post (one walk per NPC; the evening's own walk is made with the day's). (at, yaw, kind)
        or None. `only`: that venue (its building id) and no other."""
        guests = self.__dict__.setdefault("table_guests", {})
        rooms = self.__dict__.setdefault("venue_rooms", {})
        best = None
        for b in self.pl.buildings:
            if b.get("role") != kind and b.get("use") != kind:
                continue
            if only is not None and b.get("id") != only:
                continue
            box = b.get("box") or [0, 0, 0, 0, 0, 0]
            d = math.hypot((box[0] + box[3]) / 2.0 - main[0], (box[2] + box[5]) / 2.0 - main[2])
            if d <= ROUTINE and (best is None or d < best[0]):
                best = (d, b)
        if best is None:
            return None
        b = best[1]
        bid = b.get("id")
        if bid not in rooms:
            box = b.get("box") or [0, 0, 0, 0, 0, 0]
            cells, door = set(), None
            for (out, inside, face, rec) in self.pl.doors():
                if rec is not b and (rec or {}).get("id") != bid:
                    continue
                got = self.pl.room_cells(inside, 600, (box[0], box[2], box[3], box[5]))
                if len(got) > len(cells):
                    cells, door = set(got), inside
            rooms[bid] = (cells, door)
        cells_in, door = rooms[bid]
        if not cells_in or door is None:
            return None
        if self.reach(main, (door[0] + 0.5, door[1], door[2] + 0.5), (me,)) is None:
            return None
        tables = [(i, e) for i, e in enumerate(self.pieces) if e.get("building") == bid
                  and e.get("piece") in ("round_table", "long_table", "table", "card_table")]
        tables.sort(key=lambda t: (guests.get(t[0], 0), t[1]["x"], t[1]["z"]))
        for i, e in tables:
            cells = {(c[0], c[1]) for c in e.get("cells") or []}
            if not cells:
                continue
            cx = sum(c[0] for c in cells) / float(len(cells)) + 0.5
            cz = sum(c[1] for c in cells) / float(len(cells)) + 0.5
            fy = int(math.floor(e["y"] + 0.01))
            ring = sorted({(x + dx, z + dz) for (x, z) in cells for dx in (-1, 0, 1) for dz in (-1, 0, 1)} - cells,
                          key=lambda c: (round(math.hypot(c[0] + 0.5 - cx, c[1] + 0.5 - cz), 2), c))
            for (x, z) in ring:
                if (x, fy, z) not in cells_in or not self.fl.cell_ok(x, fy, z, (me,)):
                    continue
                at = (x + 0.5, fy, z + 0.5)
                if math.hypot(at[0] - main[0], at[2] - main[2]) > ROUTINE:
                    continue
                if any(math.hypot(at[0] - t[0], at[2] - t[2]) < 1.6 and abs(t[1] - at[1]) < 3 for t in self.pl.taken):
                    continue
                if not self.clear_of_stages(at, me):
                    continue
                guests[i] = guests.get(i, 0) + 1
                return at, yaw_to(at[0], at[2], cx, cz), kind
        return None

    def evening_venues(self, main):
        """The taverns and the inn an evening can go to, best first: the nearest, each guest already there counting
        VENUE_CROWD blocks farther (the capital's people all walked down to the harbour inn and the tavern by the forge
        stood empty every evening): [(building id, its use)]."""
        self.__dict__.setdefault("venue_load", {})
        out = []
        for b in self.pl.buildings:
            use = b.get("use") if b.get("use") in ("tavern", "inn") else b.get("role")
            if use not in ("tavern", "inn"):
                continue
            box = b.get("box") or [0, 0, 0, 0, 0, 0]
            d = math.hypot((box[0] + box[3]) / 2.0 - main[0], (box[2] + box[5]) / 2.0 - main[2])
            if d <= ROUTINE:
                out.append((d + VENUE_CROWD * self.venue_load.get(b.get("id"), 0), d, b.get("id"), use))
        return [(bid, use) for (_, _, bid, use) in sorted(out, key=lambda t: (t[0], t[1], str(t[2])))]

    def venue_seat(self, me, main, kind, only=None):
        """An evening at the tavern or the inn on one of its chairs (version 2, not for quest NPCs): (at, yaw, kind,
        extra) or None. `only`: that venue (its building id) and no other."""
        best = None
        for b in self.pl.buildings:
            if b.get("role") != kind and b.get("use") != kind:
                continue
            if only is not None and b.get("id") != only:
                continue
            box = b.get("box") or [0, 0, 0, 0, 0, 0]
            d = math.hypot((box[0] + box[3]) / 2.0 - main[0], (box[2] + box[5]) / 2.0 - main[2])
            if d <= ROUTINE and (best is None or d < best[0]):
                best = (d, b)
        if best is None:
            return None
        b = best[1]
        for seat in (b.get("interior") or {}).get("sits", []):
            key = (round(seat[0], 1), round(seat[2], 1))
            if key in self.seat_taken or (len(seat) > 4 and seat[4] == "desk"):
                continue
            fy = int(math.floor(seat[1]))
            fx, fz = -math.sin(math.radians(seat[3])), math.cos(math.radians(seat[3]))
            at = self.beside(me, seat[0], seat[2], fy, prefer=(fx, fz), b=b)
            if at is None or not self.clear_of_stages(at, me) or self.reach(main, at, (me,)) is None:
                continue
            self.seat_taken.add(key)
            return at, seat[3], kind, {"pose": "sit", "seat": [r2(v) for v in seat[:4]]}
        return None

    def change_post(self, me, main):
        """The change of the guard at dawn (event 6): a cell inside the north gate, looking at it."""
        gx, gz = NORTH_GATE
        y = int(main[1])
        got = None
        for r in range(2, 8):
            for dx in range(-r, r + 1):
                for dz in (r, r - 1):
                    x, z = gx + dx, gz + 4 + dz
                    for dy in (0, 1, -1):
                        if not self.fl.cell_ok(x, y + dy, z, (me,)):
                            continue
                        at = (x + 0.5, y + dy, z + 0.5)
                        if any(math.hypot(at[0] - t[0], at[2] - t[2]) < 1.6 and abs(t[1] - at[1]) < 3
                               for t in self.pl.taken):
                            break
                        if self.reach(main, at, (me,)) is None:
                            break
                        got = (at, yaw_to(at[0], at[2], gx + 0.5, gz + 0.5))
                        break
                    if got:
                        return got[0], got[1], "gate"
        return None

    # ---------------------------------------------------------------- version 2: the new cast's places
    def find_rec(self, role, pt, reach=22.0):
        best = None
        for b in self.pl.buildings:
            if b.get("use") != role and b.get("role") != role:
                continue
            box = b.get("box") or [0, 0, 0, 0, 0, 0]
            d = math.hypot((box[0] + box[3]) / 2.0 - pt[0], (box[2] + box[5]) / 2.0 - pt[1])
            if d <= reach and (best is None or d < best[0]):
                best = (d, b)
        return best[1] if best else None

    def person_post(self, pid, c):
        """Where one of people.py's cast works (its main post): (point, yaw, extra) or None."""
        (role, pt), piece = c["work"]
        if role == "home":
            b = self.home_of.get(pid)
            if b is None:
                return None
            for seat in (b.get("interior") or {}).get("sits", []):     # a seat at home: the noon's bite, a book
                key = (round(seat[0], 1), round(seat[2], 1))
                if key in self.seat_taken or (len(seat) > 4 and seat[4] == "desk"):
                    continue
                fx, fz = -math.sin(math.radians(seat[3])), math.cos(math.radians(seat[3]))
                at = self.beside(pid, seat[0], seat[2], int(math.floor(seat[1])), prefer=(fx, fz), b=b)
                if at is not None:
                    self.seat_taken.add(key)
                    kind = seat[4] if len(seat) > 4 else "table"
                    return at, seat[3], {"pose": "sit", "seat": [r2(v) for v in seat[:4]], "by": kind}
            got = self.door_cell(b, pid)
            return (got[0], got[1], {"by": "home"}) if got else None
        if role in ("gate", "square", "shore"):
            x0, z0 = pt
            y0 = None
            for n in self.stages.values():                               # the level of the place: a stage nearby
                if math.hypot(n["x"] - x0, n["z"] - z0) < 40:
                    y0 = int(n["y"])
                    break
            if y0 is None:
                y0 = int(P.TOWN_Y)
            refs = {"shore": ["rowboat", "netrack", "fishrack"]}.get(role)
            if refs:
                for ref in refs:
                    pts = sorted(self.pl.point(ref), key=lambda q: math.hypot(q[0] - x0, q[2] - z0))
                    for (x, y, z) in pts[:6]:
                        if math.hypot(x - x0, z - z0) > 30:
                            break
                        got = self.pl.free_post(x, y, z, (pid,), ring=(1, 2), fits=self.outdoor)
                        if got:
                            return got[0], got[1], {"by": ref}
            inward = {(32, -246): (0, 1), (20, -71): (0, -1)}.get(tuple(pt), (0, 0))
            cx, cz = x0 + inward[0] * 6, z0 + inward[1] * 6
            for r in range(2, 9):
                for dx in range(-r, r + 1):
                    for dz in range(-r, r + 1):
                        if max(abs(dx), abs(dz)) != r or (role == "gate" and abs(cx + dx - x0) < 4):
                            continue
                        for dy in (0, 1, -1, 2, -2):
                            x, y, z = cx + dx, y0 + dy, cz + dz
                            if not self.fl.cell_ok(x, y, z, (pid,)):
                                continue
                            at = (x + 0.5, y, z + 0.5)
                            if not self.outdoor(at) or any(math.hypot(at[0] - t[0], at[2] - t[2]) < 2.0
                                                           and abs(t[1] - y) < 3 for t in self.pl.taken):
                                break
                            if not all(math.hypot(st["x"] + 0.5 - at[0], st["z"] + 0.5 - at[2]) >= AMBIENT_OFF_STAGE
                                       for st in self.stages.values() if abs(st["y"] - y) <= 4):
                                break
                            return at, yaw_to(at[0], at[2], x0 + 0.5, z0 + 0.5), {"by": role}
            return None
        if role == "arena":                                              # the drill: before the proctor (event 14)
            st = self.stages.get("arena_proctor")
            if st is None:
                return None
            fx, fz = DIRS[st.get("facing") or "west"]
            sx, sz = -fz, fx
            side = 2.5 if pid.endswith("_a") else -2.5
            for ahead in (6.5, 7.5, 6.0, 8.0):
                for s2 in (side, side * 1.4, side * 0.6):
                    x = st["x"] + 0.5 + fx * ahead + sx * s2
                    z = st["z"] + 0.5 + fz * ahead + sz * s2
                    ix, iz = int(math.floor(x)), int(math.floor(z))
                    for dy in (0, 1, -1):
                        if self.fl.cell_ok(ix, st["y"] + dy, iz, (pid,)):
                            at = (ix + 0.5, st["y"] + dy, iz + 0.5)
                            if math.hypot(at[0] - st["x"] - 0.5, at[2] - st["z"] - 0.5) < AMBIENT_OFF_STAGE:
                                break
                            if any(math.hypot(at[0] - t[0], at[2] - t[2]) < 1.6 for t in self.pl.taken):
                                break
                            return at, yaw_to(at[0], at[2], st["x"] + 0.5, st["z"] + 0.5), {"by": "drill"}
            return None
        b = self.find_rec(role, pt)
        if b is None:
            return None
        it = b.get("interior") or {}
        used = {(int(math.floor(v["at"][0])), int(math.floor(v["at"][2]))) for v in (b.get("spots") or {}).values()
                if v and v.get("at")}
        if piece in ("counter", "bar", "desk"):
            for k in it.get("keepers", []):
                if len(k) < 5 or k[4] != piece or (k[0], k[2]) in used:
                    continue
                at = (k[0] + 0.5, k[1], k[2] + 0.5)
                if any(math.hypot(at[0] - t[0], at[2] - t[2]) < 1.2 and abs(t[1] - at[1]) < 2 for t in self.pl.taken):
                    continue
                return at, YAW.get(k[3], 0.0), {"by": piece, "desk": True, "building": b.get("id")}
        if piece == "anvil":
            for v in (b.get("spots") or {}).values():
                if v and v.get("anvil"):
                    ax, ay, az = v["anvil"]
                    got = self.pl.free_post(ax, ay, az, (pid,), ring=(1, 1), apart=0.9,
                                            fits=lambda at: self.in_room(b, at) and self.door_reach(b, at, (pid,))
                                            and self.clear_of_stages(at, pid))
                    if got:
                        return got[0], got[1], {"by": "anvil", "building": b.get("id")}
        for e in self.pieces:
            if e.get("building") != b.get("id") or e.get("piece") != piece:
                continue
            got = self.pl.free_post(int(math.floor(e["x"])), int(math.floor(e["y"] + 0.01)), int(math.floor(e["z"])),
                                    (pid,), ring=(1, 2), fits=lambda at: self.in_room(b, at)
                                    and self.door_reach(b, at, (pid,)) and self.clear_of_stages(at, pid))
            if got:
                return got[0], got[1], {"by": piece, "building": b.get("id")}
        got = self.door_cell(b, pid)
        if got and self.clear_of_stages(got[0], pid):
            return got[0], got[1], {"by": "door", "building": b.get("id")}
        box = b.get("box") or [0, 0, 0, 0, 0, 0]                        # an open shed (no door): under its roof,
        got = self.pl.free_post((box[0] + box[3]) // 2, box[1] + 1, (box[2] + box[5]) // 2, (pid,), ring=(1, 4),
                                fits=lambda at: self.clear_of_stages(at, pid))
        if got is None:                                                 # or in its yard, out of its master's way
            got = self.pl.free_post((box[0] + box[3]) // 2, box[1] + 1, (box[2] + box[5]) // 2, (pid,),
                                    ring=(5, 9), fits=lambda at: self.clear_of_stages(at, pid) and self.outdoor(at))
            return (got[0], got[1], {"by": "yard", "building": b.get("id")}) if got else None
        return (got[0], got[1], {"by": "shed", "building": b.get("id")}) if got else None

    def piece_post(self, me, b, keys, main):
        """A cell before one of a building's pieces (the journeyman's forge and rack), in the piece's own room and
        away from the main post: (at, yaw, key) or None."""
        for key in keys:
            for e in self.pieces:
                if e.get("building") != b.get("id") or e.get("piece") != key:
                    continue
                got = self.pl.free_post(int(math.floor(e["x"])), int(math.floor(e["y"] + 0.01)),
                                        int(math.floor(e["z"])), (me,), ring=(1, 2),
                                        fits=lambda at: self.in_room(b, at)
                                        and math.hypot(at[0] - main[0], at[2] - main[2]) >= 1.5)
                if got and self.reach(main, got[0], (me,)) is not None:
                    return got[0], got[1], key
        return None

    def people_mains(self):
        """people.py's cast keep their work places first (the landlady behind her counter, the journeyman at the
        anvil): the quest NPCs' beds, breaks and evenings come after and step round them, never the other way (a
        sleeper's spot beside its bunk took the cell behind the lodging's counter, the landlady stood before it)."""
        self.person_main = {}
        for pid, c in people.CAST.items():
            got = self.person_post(pid, c)
            self.person_main[pid] = got
            if got is not None:
                self.pl.take(got[0])

    def people(self):
        """people.py's cast: each one's main post (people_mains), its day and its posts (the ambient cast's way, with
        its own name, skin and lines)."""
        for pid, c in people.CAST.items():
            got = self.person_main.get(pid) if hasattr(self, "person_main") else self.person_post(pid, c)
            if got is None:
                self.bad.append("%s: no place to work at (%s)" % (pid, c["work"][0][0]))
                continue
            main, yaw, extra = got
            if not hasattr(self, "person_main"):
                self.pl.take(main)
            spec = {"trade": c["title"].lower(), "day": c["day"], "main": list(c["works"]), "evening": evening_of(main),
                    "work": None, "people": True}
            if c.get("walk_to"):
                spec["break"] = list(c["walk_to"])
            if pid == "journeyman":
                b = self.find_rec("forge", c["work"][0][1])
                w = self.piece_post(pid, b, ["forge", "smith_rack", "workbench"], main) if b else None
                if w:
                    spec["work_post"] = (w[0], w[1], ["sharpen", "hammer"], w[2], b.get("id"))
            entry = self.live(pid, spec, main, yaw, ambient=True, main_extra=extra)
            self.cast[pid] = {"name": c["name"], "title": c["title"], "skin": c["skin"], "hand": c["hand"],
                              "trade": pid, "from": "people.py", "icon": c["icon"], "colour": c["colour"],
                              "voice": c["voice"], "slim": c["skin"] in people.SLIM,
                              "lines": {"en": list(c["en"]), "de": list(c["de"])}}
            entry["ambient"] = True

    # ---------------------------------------------------------------- the ambient cast
    def ambient_specs(self):
        """(id, trade, main point, yaw, where from) for every ambient keeper and worker: stage notes with no live id,
        stalls no NPC keeps, Gullrest's racks and jetties, the capital's watch and porters."""
        live = set(check.ROSTER) | set(ISLE_SEATED)
        out = []
        used_ids = set()

        def far_from_stages(at, extra=()):
            for n, st in self.stages.items():
                if n in extra:
                    continue
                if abs(st["y"] - at[1]) <= 4 and math.hypot(st["x"] + 0.5 - at[0], st["z"] + 0.5 - at[2]) < AMBIENT_OFF_STAGE:
                    return False
            return all(math.hypot(o[2][0] - at[0], o[2][2] - at[2]) >= AMBIENT_APART for o in out)

        # 1. stage notes the districts set for keepers (no live id)
        for name, st in sorted(self.stages.items()):
            if name in live:
                continue
            trade = trade_of(name)
            at, yaw = self.main_post(name)
            out.append((name, trade, at, yaw, "stage note"))
            used_ids.add(name)
        # 2. stalls nobody keeps: a keeper behind the counter
        stalls = sorted(self.pl.by_key.get("stall", []), key=lambda n: (n.get("n", 0), n["x"], n["z"]))
        k = 0
        for n in stalls:
            if n.get("npc"):
                continue
            face = n.get("facing") or n.get("face") or "south"
            if any(math.hypot(st["x"] - n["x"], st["z"] - n["z"]) < 5 and abs(st["y"] - n["y"]) <= 3
                   for st in self.stages.values()):
                continue                                                # a stage note keeps this stall already
            kind = n.get("kind") or n.get("trade")
            trade = trade_of(kind) if kind else None
            if trade is None:
                while k < len(STALL_TRADES) and "stall_" + STALL_TRADES[k] in used_ids:
                    k += 1
                if k >= len(STALL_TRADES):
                    continue
                trade = STALL_TRADES[k]
                k += 1
            sid = "stall_" + trade
            if sid in used_ids or sid in live:
                continue
            got = self.behind_stall(sid, n, face)
            if got is None:
                self.bad.append("%s: no cell behind the stall at %d %d %d" % (sid, n["x"], n["y"], n["z"]))
                continue
            at, yaw, walled = got
            if not far_from_stages(at):
                self.bad.append("%s: behind the stall at %d %d %d, too near a stage" % (sid, n["x"], n["y"], n["z"]))
                continue
            if walled:
                self.walled.add(sid)
            out.append((sid, trade, at, yaw, "stall %s" % (n.get("n", kind))))
            used_ids.add(sid)
        # 3. work places of Gullrest and the harbour that nobody works at; the capital's watch, porter, water carrier
        wanted = [
            ("gull_netmender", "netmender", ["netrack"], (-98, -372, 45)),
            ("gull_gutter", "gutter", ["fishrack", "fishtable"], (-98, -372, 45)),
            ("gull_angler", "angler", ["water"], (-98, -372, 45)),
            ("quay_porter", "porter", ["crates", "sacks"], (96, -296, 24)),      # the crane's quay (scene "cog")
            ("court_water", "water", ["mark:fountain", "well"], (32, -153, 18)),
            ("market_porter", "porter", ["sacks", "crates"], (40, -228, 20)),
        ]
        for sid, trade, refs, (cx, cz, r) in wanted:
            if sid in used_ids or sid in live:
                continue
            if any(t == trade and math.hypot(a[0] - cx, a[2] - cz) <= r for (_, t, a, _, _) in out):
                continue                                                # a district already set one of these here
            got = None
            if refs == ["water"]:
                anchor = self.stages.get("fisher")
                if anchor is not None:
                    w = self.water_post(sid, (anchor["x"] + 0.5, int(anchor["y"]), anchor["z"] + 0.5), reach=34.0,
                                        fits=lambda at: far_from_stages(at) and self.outdoor(at)
                                        and math.hypot(at[0] - anchor["x"], at[2] - anchor["z"]) >= 10.0,
                                        anchor="fisher")
                    if w:
                        got = (w[0], w[1])
            else:
                for ref in refs:
                    pts = sorted(self.pl.point(ref), key=lambda p: math.hypot(p[0] - cx, p[2] - cz))
                    for (x, y, z) in pts:
                        if math.hypot(x - cx, z - cz) > r:
                            continue
                        fp = self.pl.free_post(x, y, z, (sid,), ring=(2, 6) if ref.startswith("mark:") else (1, 2),
                                               fits=lambda at: far_from_stages(at) and self.outdoor(at))
                        if fp:
                            got = fp
                            break
                    if got:
                        break
            if got is None:
                self.bad.append("%s: no place found near %d %d" % (sid, cx, cz))
                continue
            out.append((sid, trade, got[0], got[1], "derived"))
            used_ids.add(sid)
        return out

    def outdoor(self, at, high=10):
        """Open sky over a spot (no roof within `high`): an ambient worker works out where people see them."""
        x, y, z = int(math.floor(at[0])), int(round(at[1] + 0.49)), int(math.floor(at[2]))
        for h in range(2, high):
            nm = self.d.name(x, y + h, z)
            if nm not in ("air", "light", "cave_air") and not nm.endswith(("_leaves", "chain", "lantern")):
                return False
        return True

    def behind_stall(self, me, n, face):
        """The keeper's cell behind a stall's counter (the side away from its customers), facing them, with a walk
        out to the customers' side (a keeper is not walled in by the stall's own crates): (point, yaw, walled). Walled:
        no such walk from any cell behind it; the keeper then stands behind the counter all day (no walks)."""
        fx, fz = DIRS[face]
        sx, sz = -fz, fx
        front = None
        for out in (4, 5, 3, 6):
            for side in (0, 1, -1, 2, -2):
                x, z = n["x"] + fx * out + sx * side, n["z"] + fz * out + sz * side
                for dy in (0, 1, -1):
                    if self.fl.cell_ok(x, n["y"] + dy, z, (me,)):
                        front = (x + 0.5, n["y"] + dy, z + 0.5)
                        break
                if front:
                    break
            if front:
                break
        cand = []
        for back in (1, 2, 3):
            for side in (0, 1, -1):
                x, z = n["x"] - fx * back + sx * side, n["z"] - fz * back + sz * side
                for dy in (0, 1, -1):
                    y = n["y"] + dy
                    if self.fl.cell_ok(x, y, z, (me,)):
                        cand.append(((back, abs(side), abs(dy)), (x + 0.5, y, z + 0.5)))
                        break
        for k, at in sorted(cand):
            if front is None or self.reach(at, front, (me,)) is not None:
                return at, YAW[face], False
        if cand:
            return sorted(cand)[0][1], YAW[face], True
        return None

    def ambient(self):
        for sid, trade, at, yaw, src in self.ambient_specs():
            t = TRADES.get(trade)
            if t is None:
                self.bad.append("%s: no trade %s" % (sid, trade))
                continue
            title, skin, hand, day, works, names, en, de = t
            taken = {c["name"] for c in self.cast.values()}
            free = [nm for nm in names if nm not in taken]
            name = free[stable(sid) % len(free)] if free else "%s %s" % (names[0].split()[0], sid.split("_")[-1].title())
            if isinstance(skin, tuple):                                 # each of the trade's people their own
                skin = skin[names.index(name) % len(skin)] if name in names else skin[0]
            spec = {"trade": title.lower(), "day": day, "main": works, "evening": evening_of(at),
                    "work": None, "stay": sid in self.walled}       # walled in behind its counter: stays there
            self.pl.take(at)
            entry = self.live(sid, spec, at, yaw, ambient=True)
            self.cast[sid] = {"name": name, "title": title, "skin": skin, "hand": hand, "trade": trade, "from": src,
                              "icon": ICONS.get(trade, "PAPER"), "colour": COLOURS.get(trade, "GOLD"),
                              "voice": VOICE.get(trade, "warm"), "slim": skin in SLIM_SKINS,
                              "lines": {"en": en, "de": de}}
            entry["ambient"] = True

    # ---------------------------------------------------------------- the events
    def events(self):
        """The small events: who, where, what the jar needs to stage them (spots read off the floor)."""
        ev = []
        n = self.npcs

        def has(i):
            return i in n

        if has("dockhand"):
            p = n["dockhand"]["posts"]["main"]
            ev.append({"id": "dropped_crate", "actor": "dockhand", "post": "main", "hours": [1000, 11500],
                       "at": p["at"], "every": 6000, "reward": 6,
                       "note": "a crate slips off the dock hand's shoulder; a player who lifts it (clicks it) gets "
                               "his thanks and a few coins; nobody comes: he heaves it up himself"})
        if has("chicken_keeper"):
            ck = n["chicken_keeper"]["posts"]
            base = ck.get("work", ck["main"])
            spots = self.run_spots("chicken_keeper", base["at"], 5.0, 11.0, 4)
            if spots:
                ev.append({"id": "runaway_hen", "actor": "chicken_keeper", "post": "work" if "work" in ck else "main",
                           "hours": [1000, 11500], "at": base["at"], "run": spots, "every": 7200, "reward": 8,
                           "note": "a hen gets out of the coop and runs; a player who catches it (clicks it) brings it "
                                   "back; nobody does: it wanders home"})
        fishwife = next((k for k in n if self.cast.get(k, {}).get("trade") == "fish"), None) or \
            ("fishmonger" if has("fishmonger") else None)
        if fishwife:
            p = n[fishwife]["posts"]["main"]
            tables = [P3((x + 0.5, y + 1.0, z + 0.5)) for (x, y, z) in self.pl.point("fishtable")
                      if math.hypot(x - p["at"][0], z - p["at"][2]) < 40][:4]
            crowd = self.crowd_spots(fishwife, p, 5)
            ev.append({"id": "catch_in", "actor": fishwife, "post": "main", "hours": [22500, 2500], "at": p["at"],
                       "tables": tables, "crowd": crowd, "every": 24000, "reward": 0, "gift": "COOKED_COD",
                       "note": "at first light the catch comes in: a call, fish on the tables, people come to look; "
                               "a player who comes by gets a fish"})
        if has("shanty_busker"):
            p = n["shanty_busker"]["posts"]["main"]
            crowd = self.crowd_spots("shanty_busker", p, 5)
            ev.append({"id": "street_song", "actor": "shanty_busker", "post": "main", "hours": [6000, 11500],
                       "at": p["at"], "crowd": crowd, "every": 3600, "reward": 4,
                       "note": "the busker strikes up a song; the people near come and stand round; a player who "
                               "listened to the end and claps (clicks him) gets a share of the hat and an encore"})
        if has("town_crier"):
            p = n["town_crier"]["posts"]["main"]
            ev.append({"id": "crier_news", "actor": "town_crier", "post": "main", "hours": [1000, 11500],
                       "at": p["at"], "every": 4800, "reward": 0,
                       "note": "the crier rings his bell and cries the island's real news: who came ashore today, "
                               "how many are about, the weather, the hour"})
        return ev

    def run_spots(self, me, at, lo, hi, most):
        out = []
        x0, y0, z0 = int(math.floor(at[0])), int(round(at[1] + 0.49)), int(math.floor(at[2]))
        for ang in range(0, 360, 30):
            for r in (hi, (lo + hi) / 2, lo):
                x = x0 + int(round(math.cos(math.radians(ang)) * r))
                z = z0 + int(round(math.sin(math.radians(ang)) * r))
                for dy in (0, 1, -1):
                    if self.fl.cell_ok(x, y0 + dy, z, (me,)):
                        p = (x + 0.5, y0 + dy, z + 0.5)
                        if all(math.hypot(p[0] - q[0], p[2] - q[2]) >= 4 for q in out):
                            out.append(p)
                        break
                else:
                    continue
                break
            if len(out) >= most:
                break
        return [P3(p) for p in out]

    def crowd_spots(self, me, post, most):
        """Where a small crowd stands before an NPC: a half ring 3 to 4 blocks in front, standable cells."""
        at, yaw = post["at"], post["yaw"]
        fx, fz = -math.sin(math.radians(yaw)), math.cos(math.radians(yaw))
        x0, y0, z0 = at[0], int(round(at[1] + 0.49)), at[2]
        out = []
        for ang in (0, 35, -35, 65, -65, 15, -15, 50, -50):
            a = math.radians(ang)
            dx, dz = fx * math.cos(a) - fz * math.sin(a), fx * math.sin(a) + fz * math.cos(a)
            for r in (3.5, 4.5, 3.0):
                x, z = int(math.floor(x0 + dx * r)), int(math.floor(z0 + dz * r))
                hit = False
                for dy in (0, 1, -1):
                    if self.fl.cell_ok(x, y0 + dy, z, (me,)):
                        p = (x + 0.5, y0 + dy, z + 0.5)
                        if all(math.hypot(p[0] - q[0], p[2] - q[2]) >= 1.4 for q in out):
                            out.append(p)
                            hit = True
                        break
                if hit:
                    break
            if len(out) >= most:
                break
        return [P3(p) + [yaw_to(p[0], p[2], x0, z0)] for p in out]

    # ---------------------------------------------------------------- all of it
    def build(self, roles=None):
        for r in roles or []:
            self.role_of.setdefault(r.get("npc"), []).append(r)
        actors = set(CAST) | set(people.CAST) | {"quay_porter"}
        for npc in sorted(self.role_of):
            if npc not in actors:
                self.bad.append("scene roles for %s: no such NPC (%s)" % (
                    npc, ", ".join("%s/%s" % (r["scene"], r["role"]) for r in self.role_of[npc])))
        self.people_mains()
        for me, spec in CAST.items():
            if me not in self.stages:
                continue
            main, yaw = self.main_post(me)
            self.live(me, spec, main, yaw)
        self.people()
        self.ambient()
        for npc, rs in sorted(self.role_of.items()):
            e = self.npcs.get(npc)
            if e is None:
                continue
            have = {p.get("by") for p in e["posts"].values() if p["kind"] == "scene"}
            for r in rs:
                rid = "%s/%s" % (r["scene"], r["role"])
                self.scenes.append({"npc": npc, "role": rid, "posts": len(r["posts"]), "in": rid in have})
        return self

    def nights(self):
        """Who is where at midnight: {"asleep": [...], "seated": [...], "home": [...], "evening": [...],
        "service": [...], "scene": [...], "away": [(id, why)]}: away is at its post with no home (the reasons)."""
        out = {}
        for me, e in sorted(self.npcs.items()):
            keys = next((ks for a, b, ks in e["hours"] if (a <= 18000 < b if a < b else (18000 >= a or 18000 < b))),
                        ["main"])
            p = e["posts"].get(keys[0]) or e["posts"]["main"]
            if p.get("pose") == "sleep":
                kind = "asleep"
            elif p["kind"] == "home":
                kind = "seated" if p.get("pose") == "sit" else "home"
            elif p["kind"] in ("evening", "watch", "lamps", "snuff", "scene", "work"):
                kind = p["kind"] if p["kind"] in ("evening", "scene") else "at work"
            elif me in SERVICE:
                kind = "service"
            elif e["day"] in ("publican", "innkeeper") or self.home_of.get(me, {}).get("use") in ("inn", "tavern"):
                kind = "at the bar"
            elif e.get("ambient") and e["day"] == "stay":
                kind = "keeper"
            else:
                why = "; ".join(sorted(set(self.night_why.get(me, [])))) or "its day keeps it there (%s)" % e["day"]
                out.setdefault("away", []).append((me, why))
                continue
            out.setdefault(kind, []).append(me)
        return out

    def proof(self):
        """A few blocks the jar checks before it spawns the ambient cast: the floor under some of their posts."""
        out = []
        for sid in sorted(self.cast)[:10]:
            at = self.npcs[sid]["posts"]["main"]["at"]
            x, y, z = int(math.floor(at[0])), int(round(at[1] + 0.49)) - 1, int(math.floor(at[2]))
            out.append([x, y, z, self.d.name(x, y, z)])
        return out


SLIM_SKINS = {"life_fishwife", "life_baker", "life_herbalist", "life_clothier", "life_docker"}


def room_fits(d, x, y, z, fx, fz):
    """StageRoom.fits (AetherionQuests) on the built blocks: the talk field's room at a stage, blocks only (props are
    displays at run time): a floor, SIDE cells each side HIGH high, FRONT cells before it three wide and three high
    with a floor under them."""
    sx, sz = -fz, fx
    if d.free(x, y - 1, z):
        return False
    for k in range(-check.SIDE, check.SIDE + 1):
        for h in range(check.HIGH):
            if not d.free(x + sx * k, y + h, z + sz * k):
                return False
    for j in range(1, check.FRONT + 1):
        for k in (-1, 0, 1):
            for h in range(3):
                if not d.free(x + fx * j + sx * k, y + h, z + fz * j + sz * k):
                    return False
        if d.free(x + fx * j, y - 1, z + fz * j) and d.free(x + fx * j, y - 2, z + fz * j):
            return False
    return True


def overlay(base, extra):
    """The rows of a day ([from, to, posts], from > to wraps past the day's end) with the rows of `extra` laid over
    them (a later row wins where they meet): the day's rows again, in order, equal neighbours joined."""
    day = [None] * DAY
    for rows in (base, extra):
        for a, b, keys in rows:
            a, b, keys = int(a) % DAY, int(b) % DAY, tuple(keys)
            if a < b:
                day[a:b] = [keys] * (b - a)
            elif a > b:
                day[a:] = [keys] * (DAY - a)
                day[:b] = [keys] * b
    out = []
    t = 0
    for keys, run in itertools.groupby(day):
        n = sum(1 for _ in run)
        out.append([t, t + n, list(keys or ("main",))])
        t += n
    if len(out) > 1 and out[0][2] == out[-1][2]:
        out[-1][1] = out[0][1]
        out.pop(0)
    return out


def bed_key(bed):
    """A bed by its place and height (the two berths of a bunk are two beds)."""
    return round(bed[0], 1), round(bed[1], 1), round(bed[2], 1)


def stable(s):
    h = 0
    for ch in s:
        h = (h * 131 + ord(ch)) & 0x7FFFFFFF
    return h


def trade_of(name):
    """What a keeper's name says about the trade: stall_fish -> fish, gull_netmender -> netmender ..."""
    if not name:
        return None
    parts = str(name).lower().replace("-", "_").split("_")
    for p in reversed(parts):
        if p in TRADES:
            return p
        if p in ALIASES:
            return ALIASES[p]
    return "porter"


def evening_of(at):
    """Where the people of a district spend the evening: the harbour's tavern, the capital's inn, else at home."""
    best = None
    for (name, x, z, r) in P.DISTRICTS:
        d = math.hypot(at[0] - x, at[2] - z) / float(r)
        if d <= 1.1 and (best is None or d < best[0]):
            best = (d, name)
    name = best[1] if best else None
    return {"Anker Harbour": "tavern", "Lullvane": "inn"}.get(name, "home")


# ================================================================================================ the props' codes
def prop_codes():
    """life_props.py's codes (the jar reads them from here: nothing to change in Java when they move)."""
    sys.path.insert(0, os.path.join(ITEMS, "tools"))
    try:
        import life_props
        codes = dict(life_props.CODES)
    except Exception:                                                   # noqa: BLE001
        return {}
    try:
        import ship_tools                                               # round islewalk: the shipwrights' tools
        assert not set(codes) & set(ship_tools.CODES), "a ship tool shares a name with a life prop"
        codes.update(ship_tools.CODES)
    except ImportError:
        pass
    return dict(sorted(codes.items(), key=lambda kv: kv[1]))


# ================================================================================================ the seats
def seat_fix(L, reach=1.5):
    """Round walk2 (Robb 2026-12-19: "npcs who go to a bench should sit on it, not stand inside it"): a standing post
    that lies on or beside a free seat (the cynic's main post was the bench's own middle) takes the seat: the body
    stands up into the cell beside it as every seated post does."""
    n = 0
    for me, e in sorted(L.npcs.items()):
        main = e["posts"].get("main")
        for key, p in e["posts"].items():
            if p.get("pose") or p.get("inside") or p.get("kind") not in ("main", "gather", "evening"):
                continue
            got = L.bench_seat(me, tuple(p["at"]), tuple(main["at"]) if main else tuple(p["at"]), reach)
            if got is None:
                continue
            stand, yaw, extra = got
            p["at"] = [r2(stand[0]), r2(stand[1]), r2(stand[2])]
            p["yaw"] = yaw
            p.update(extra)
            for gone in ("work_way", "work_yaw", "work_acts"):
                p.pop(gone, None)
            n += 1
    return n


# ================================================================================================ out
def build(I, rows, out_dir, cfg=OUT, copy=True):
    roles = []
    rpath = os.path.join(out_dir, "config", "scenes-roles.json")
    if os.path.exists(rpath):                                           # scenes.py's roles (places.py runs it first)
        roles = json.load(open(rpath, encoding="utf-8")).get("roles", [])
    L = Life(I, out_dir).build(roles)
    sat = seat_fix(L)
    print("life: %d posts that stood in or by a bench now sit on it" % sat)
    fitted = fit_acts(I, L, out_dir)
    ev = L.events()
    data = {
        "version": VERSION,
        "world": WORLD,
        "note": "Written by AetherionHub/tools/mainisle/life.py from the built island; AetherionQuests bundles it as "
                "life/quests-life.json (a file of this name in the plugin's folder wins). Points [x, y, z]: x and z the "
                "cell's middle, y where the feet stand. Yaw: 0 south, 90 west, 180 north, -90 east. hours: [from, to, "
                "posts] in ticks of the day (0 = 06:00), the posts walked in turn. walks: 'a>b' (walked back the other "
                "way too), every leg on the floor with a body's width clear. Computed on the blocks, never walked.",
        "slots": [[s, a, b] for s, a, b in SLOTS],
        "acts": ACTS,
        "hands": HAND,
        "props": prop_codes(),
        "proof": L.proof(),
        "npcs": L.npcs,
        "cast": L.cast,
        "events": ev,
        "scene_roles": L.scenes,
    }
    for me, e in sorted(L.npcs.items()):
        posts = e["posts"]
        rows.append(("life", me, "%s; %s" % (e["trade"], ", ".join("%s %s" % (k, " ".join(str(v) for v in p["at"]))
                                                                   for k, p in posts.items())),
                     "%d posts, %d walks" % (len(posts), len(e["walks"])), "stays" if e["stay"] else e["day"]))
    os.makedirs(cfg, exist_ok=True)
    folders = [cfg, out_dir] if copy else [cfg]                         # the out dir's copy is what check.py reads
    if os.path.normpath(cfg) == os.path.normpath(OUT) and os.path.isdir(os.path.dirname(BUNDLE)):
        os.makedirs(BUNDLE, exist_ok=True)
        folders.append(BUNDLE)                                          # and the jar's
    for folder in folders:
        with open(os.path.join(folder, "quests-life.json"), "w", encoding="utf-8", newline="\n") as fh:
            json.dump(data, fh, indent=1, ensure_ascii=False)
            fh.write("\n")
    with open(os.path.join(cfg, "quests-life-cast.yml"), "w", encoding="utf-8", newline="\n") as fh:
        fh.write(cast_yaml(L))
    with open(os.path.join(cfg, "life.md"), "w", encoding="utf-8", newline="\n") as fh:
        fh.write(markdown(L, ev))
    for b in L.bad:
        print("  life: " + b)
    walkers = sum(1 for e in L.npcs.values() if len(e["posts"]) > 1)
    print("life: %d NPCs (%d with walks), %d ambient, %d walks, %d events, %d scene roles (%d in a day), %d notes" % (
        len(L.npcs), walkers, len(L.cast), sum(len(e["walks"]) for e in L.npcs.values()), len(ev), len(L.scenes),
        sum(1 for r in L.scenes if r["in"]), len(L.bad)))
    print("life: works %d kept, %d dropped (nothing to act on), %d turned to their thing (work_yaw), %d stepping to "
          "it (work_way), %d posts left to look about, %d rest hands" % fitted)
    nights = L.nights()
    print("life: at midnight %s; at their posts: %s" % (
        ", ".join("%d %s" % (len(v), k) for k, v in sorted(nights.items()) if k != "away"),
        ", ".join("%s (%s)" % kv for kv in nights.get("away", [])) or "none"))
    return data, L


def fit_acts(I, L, out_dir):
    """Round islewalk (Robb, 2026-12-18: "wenn sie schon ne handlung machen, dann soll auch dort die aktion, position
    und alles sinn machen"): every work of every post is kept only where its thing stands in front of the post
    (acts.py). Where the thing stands beside or behind the post within reach (Temper's anvil at his left hand, a stall
    keeper's stall at her back) the post gets a work facing ("work_yaw", "work_acts"): the NPC turns to it for those
    works and back afterwards. Where it stands a few steps off (no door between, at most ten cells: the fishmonger's
    table behind her stage) the post also gets the way there ("work_way", work_spot): LifeWork walks over for those
    works and back. A chat needs somebody near at the same hours. A post left with no work looks about. Also writes
    the plan's rest hands (REST_HAND). Returns (kept, dropped, turned, stepped, calm, hands)."""
    import acts as A
    props = []
    path = os.path.join(out_dir, "props.json")
    if os.path.isfile(path):
        with open(path, encoding="utf-8") as fh:
            props = json.load(fh).get("props", [])
    things = A.Things(I.d, props, I.notes, I.marks)
    kept = dropped = turned = stepped = calm = 0
    for me, e in sorted(L.npcs.items()):
        for key, p in e["posts"].items():
            p.pop("work_yaw", None)
            p.pop("work_acts", None)
            p.pop("work_way", None)
            keep, miss = things.fit(p)
            if miss:
                got = things.turn_to(p, miss)
                if got is not None:
                    yaw, acts = got
                    p["work_yaw"], p["work_acts"] = norm_yaw(yaw), acts
                    keep += acts
                    turned += 1
                else:
                    got = work_spot(L, me, e, p, miss, things)
                    if got is not None:
                        yaw, acts, way = got
                        p["work_yaw"], p["work_acts"], p["work_way"] = norm_yaw(yaw), acts, way
                        keep += acts
                        stepped += 1
            gone = [a for a in p["acts"] if a not in keep]
            dropped += len(gone)
            for a in gone:
                L.bad.append("%s: post %s: work %s has nothing to act on (needs %s), dropped" % (
                    me, key, a, "/".join(A.NEEDS.get(a, ()))))
            p["acts"] = [a for a in p["acts"] if a in keep]
    mates = A.partners({"npcs": L.npcs})
    for me, e in sorted(L.npcs.items()):
        for key, p in e["posts"].items():
            if "chat" in p["acts"] and not mates.get((me, key)):
                p["acts"] = [a for a in p["acts"] if a != "chat"]
                dropped += 1
                L.bad.append("%s: post %s: nobody to chat with at its hours, chat dropped" % (me, key))
            if not p["acts"] and p["kind"] not in ("home",) and p.get("pose") != "sleep":
                p["acts"] = list(A.CALM)
                calm += 1
            kept += len(p["acts"])
    hands = 0
    for me, hand in REST_HAND.items():
        if me in L.npcs:
            L.npcs[me]["hand"] = hand
            hands += 1
    return kept, dropped, turned, stepped, calm, hands


def work_spot(L, me, e, p, acts, things, most=10):
    """Round islewalk: where a post's work has its thing a few steps off (the shipwright's bench three steps from his
    stage, the fishmonger's table behind her), the NPC walks there for that work and back (LifeWork): its facing there,
    the works done there and the way from the post (pulled points, no door on it, at most `most` cells), or None. An
    ambient NPC's spot keeps clear of the quest NPCs' stages like its posts."""
    here = (p["at"][0], int(round(p["at"][1] + 0.49)), p["at"][2])
    ok = lambda x, fy, z: L.fl.cell_ok(x, fy, z, (me,))                  # noqa: E731
    for dist, spot, yaw, got in things.spots(p, acts, ok)[:12]:
        if e.get("ambient") and not L.clear_of_stages(spot, me):
            continue
        path = L.reach(here, (spot[0], here[1], spot[2]), (me,))
        if path is None:
            continue
        pts, doors, n = path
        if doors or n > most or len(pts) < 2:
            continue
        return yaw, got, [P3(q) for q in pts]
    return None


def cast_yaml(L):
    out = ["# The ambient cast of the main island (life.py): keepers and workers who give no quest. A draft to read;",
           "# the jar spawns them from quests-life.json (cast + npcs), never from npcs.yml.", ""]
    for sid in sorted(L.cast):
        c = L.cast[sid]
        p = L.npcs[sid]["posts"]["main"]
        out.append("%s:" % sid)
        out.append("  name: \"%s\"" % c["name"])
        out.append("  title: \"%s\"" % c["title"])
        out.append("  skin: %s" % c["skin"])
        out.append("  from: \"%s\"" % c["from"])
        out.append("  at: [%s]" % ", ".join(str(v) for v in p["at"]))
        out.append("  yaw: %s" % p["yaw"])
        out.append("  posts: [%s]" % ", ".join(L.npcs[sid]["posts"]))
        out.append("  lines:")
        for line in c["lines"]["en"]:
            out.append("    - \"%s\"" % line.replace('"', '\\"'))
    return "\n".join(out) + "\n"


def markdown(L, ev):
    out = ["# The life of the main island", "",
           "Written by `AetherionHub/tools/mainisle/life.py` from the built island. Each NPC's posts (x y z, feet), its",
           "day and its walks; the jar reads `quests-life.json`.", ""]
    out += ["| id | trade | day | posts | walks |", "|---|---|---|---|---|"]
    for me in sorted(L.npcs):
        e = L.npcs[me]
        posts = "; ".join("%s %s (%s)" % (k, " ".join("%g" % v for v in p["at"]), ", ".join(p["acts"]) or "-")
                          for k, p in e["posts"].items())
        out.append("| %s%s | %s | %s | %s | %d |" % (me, " (ambient)" if me in L.cast else "", e["trade"],
                                                     "stays" if e["stay"] else e["day"], posts, len(e["walks"])))
    out += ["", "## Ambient cast", "", "| id | name | title | skin | from |", "|---|---|---|---|---|"]
    for sid in sorted(L.cast):
        c = L.cast[sid]
        out.append("| %s | %s | %s | %s | %s |" % (sid, c["name"], c["title"], c["skin"], c["from"]))
    out += ["", "## Events", "", "| id | actor | hours | note |", "|---|---|---|---|"]
    for e in ev:
        out.append("| %s | %s | %d-%d | %s |" % (e["id"], e["actor"], e["hours"][0], e["hours"][1], e["note"]))
    nights = L.nights()
    out += ["", "## The nights", "", "Where each NPC is at midnight: %s." % ", ".join(
        "%d %s" % (len(v), k) for k, v in sorted(nights.items()) if k != "away"), ""]
    for me, why in nights.get("away", []):
        out.append("- %s: at its post all night (%s)" % (me, why))
    if L.bad:
        out += ["", "## Left out", ""] + ["- " + b for b in L.bad]
    return "\n".join(out) + "\n"


# ================================================================================================ the check
def check_life(d, rep, path):
    """check.py's rule: every post of quests-life.json is a cell a body stands in, off the props; every walk's legs
    walkable on a straight line; the ambient keepers stand clear of every quest NPC's talk room."""
    if not os.path.exists(path):
        rep.add("life", True, "no quests-life.json beside this build (places.py writes it)")
        return
    data = json.load(open(path, encoding="utf-8"))
    decor = json.load(open(os.path.join(d.out, "decor.json"), encoding="utf-8"))
    stages = {n["name"]: n for n in d.isle["notes"] if n.get("key") == "stage" and n.get("name")}
    fl = Floor(d, decor.get("props", []), {})
    bad, posts, legs = [], 0, 0
    for me, e in sorted(data.get("npcs", {}).items()):
        for k, p in e.get("posts", {}).items():
            posts += 1
            x, y, z = p["at"]
            fy = int(round(y + 0.49))
            if not fl.point_ok(x, fy, z, props=(k != "main")):
                bad.append("%s %s at %s: no stand" % (me, k, p["at"]))
            for what, way in (("carry", (p.get("aux") or {}).get("way")), ("work", p.get("work_way"))):
                for a, b in zip(way or [], (way or [])[1:]):
                    legs += 1
                    if fl.segment((a[0], int(round(a[1] + 0.49)), a[2]), (b[0], int(round(b[1] + 0.49)), b[2]),
                                  ends=(way[0], way[-1])) is None:
                        bad.append("%s %s %s leg %s -> %s: not walkable" % (me, k, what, a, b))
        for key, w in e.get("walks", {}).items():
            way = w["way"]
            ends = (way[0], way[-1])
            for a, b in zip(way, way[1:]):
                legs += 1
                fa = (a[0], int(round(a[1] + 0.49)), a[2])
                fb = (b[0], int(round(b[1] + 0.49)), b[2])
                if fl.segment(fa, fb, ends=ends) is None and fl.segment(fb, fa, ends=ends) is None:
                    bad.append("%s %s: leg %s -> %s not walkable" % (me, key, a, b))
    rep.add("life_posts", not any("no stand" in b for b in bad),
            "%d posts of %d NPCs, every one a cell to stand in: %s" % (
                posts, len(data.get("npcs", {})), "; ".join(b for b in bad if "no stand" in b)[:600] or "all"))
    rep.add("life_walks", not any("walkable" in b for b in bad),
            "%d legs of walks, each on the floor with a body's width clear: %s" % (
                legs, "; ".join(b for b in bad if "walkable" in b)[:600] or "all"))
    near, apart = keeper_clashes(data, stages)
    rep.add("life_keepers", not near, "ambient people %d+ blocks from every quest NPC's stage at the hours it stands "
            "there (every post an hour keeps them at; a lamp's moment and a scene's own crew aside): %s" % (
                AMBIENT_OFF_STAGE, "; ".join(near) or "all"))
    rep.add("life_keepers", True, "nearer, but never at the same hours (a shift taken over, a bed): %s"
            % ("; ".join(apart) or "none"), must=False)
    recs = {b.get("id"): b for b in d.isle.get("buildings", [])}

    def holder(pt):                                                     # the building whose box holds a bed or seat
        for b in recs.values():
            bx = b.get("box") or [0, 0, 0, -1, -1, -1]
            if bx[0] <= pt[0] < bx[3] + 1 and bx[2] <= pt[2] < bx[5] + 1 and bx[1] <= pt[1] <= bx[4]:
                return b
        return None

    rooms, out_of = 0, []
    for me, e in sorted(data.get("npcs", {}).items()):
        for k, p in e.get("posts", {}).items():
            b = recs.get(p.get("building"))
            if b is None and (p.get("bed") or p.get("seat")):
                b = holder(p.get("bed") or p.get("seat"))
            if b is None or p.get("by") in ("door", "yard", "shed"):
                continue
            rooms += 1
            if not Life.in_room(b, p["at"]):
                out_of.append("%s %s at %s (by %s) outside building #%s's rooms" % (
                    me, k, p["at"], p.get("by"), b.get("id")))
    rep.add("life_rooms", not out_of, "%d posts in a building (by its pieces, counters, beds, seats), each in one of "
            "its rooms, never beyond its wall: %s" % (rooms, "; ".join(out_of)[:600] or "all"))
    # round islewalk (Robb, 2026-12-18: "wenn sie schon ne handlung machen, dann soll auch dort die aktion, position und
    # alles sinn machen"): every work of every post has the thing it is done at in front of the post (acts.py)
    import acts as A
    things = A.Things.of_build(d)
    bad_acts = A.misfits(data, things)
    works = sum(len(p.get("acts", [])) for e in data["npcs"].values() for p in e["posts"].values())
    rep.add("life_acts", not bad_acts, "%d works at %d posts, each with its thing in front (a bench, an anvil, a counter, "
            "a net, water, a seat, somebody to talk to ...): %s" % (
                works, sum(len(e["posts"]) for e in data["npcs"].values()),
                "; ".join("%s %s %s (needs %s)" % b for b in bad_acts)[:900] or "all"))


def keeper_clashes(data, stages, slack=500):
    """The ambient people standing in a quest NPC's talk room while it is there: for each post an hour keeps one of
    them at (alone in its row), the quest NPCs' stages within AMBIENT_OFF_STAGE (and 4 high), and the ticks of the day
    both are there (the quest NPC is there whenever it is not asleep: business keeps it at its post). A lamp's post
    (a moment's work) and a scene's post near one of the same scene's crew are left out. (clashes, apart)."""
    def spans(rows, pred):
        out = []
        for a, b, keys in rows:
            if pred(keys):
                out += [(a, b)] if a <= b else [(a, DAY), (0, b)]
        return out

    crew = {}
    for r in data.get("scene_roles", []):
        crew.setdefault(r["npc"], set()).add(r["role"].split("/")[0])
    near, apart = [], []
    for sid in sorted(data.get("cast", {})):
        e = data["npcs"].get(sid)
        if e is None or sid in stages:
            continue
        rows = e.get("hours") or [[0, DAY, ["main"]]]
        for k, p in sorted(e.get("posts", {}).items()):
            if p.get("lamp"):
                continue
            mine = spans(rows, lambda keys: keys == [k])
            if not mine:
                continue
            for n, st in sorted(stages.items()):
                if n == sid or abs(st["y"] - p["at"][1]) > 4:
                    continue
                dist = math.hypot(st["x"] + 0.5 - p["at"][0], st["z"] + 0.5 - p["at"][2])
                if dist >= AMBIENT_OFF_STAGE - 0.01:
                    continue
                if p.get("kind") == "scene" and p.get("scene") in crew.get(n, ()):
                    continue
                q = data["npcs"].get(n)
                if q is None:
                    there = [(0, DAY)]
                else:
                    beds = {kk for kk, pp in q.get("posts", {}).items() if pp.get("pose") == "sleep"}
                    there = spans(q.get("hours") or [[0, DAY, ["main"]]],
                                  lambda keys: not (len(keys) == 1 and keys[0] in beds))
                both = sum(max(0, min(b, d) - max(a, c)) for a, b in mine for c, d in there)
                (near if both > slack else apart).append("%s %s %.1f from %s (%d ticks together)" % (
                    sid, k, dist, n, both))
    return near, apart


if __name__ == "__main__":
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    import places
    I = places.Isle(sys.argv[1])
    rows = []
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    data, L = build(I, rows, args[0], args[1] if len(args) > 1 else OUT, copy="--copy" in sys.argv)
