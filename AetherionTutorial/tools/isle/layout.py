"""Where everything on Morningbell stands. One place, so terrain, builds, paths and the plugin agree.

x grows east, z grows south (Minecraft). Heights are the y of the ground block; feet stand one above.
"""

X0, Z0, SX, SZ = -160, -160, 320, 320
Y0, SY = 24, 136
SEA = 62            # highest water block
SEED = 1127

# The coast, clockwise from the west cliffs. Smoothed and roughened by terrain.py.
COAST = [
    (-93, -38), (-90, -60), (-78, -78), (-56, -87), (-36, -82),      # bell headland: sea cliffs
    (-24, -72), (-10, -80), (8, -91), (30, -93), (50, -86),          # north cove, wooded north shore
    (66, -72), (82, -56), (98, -46), (114, -38), (128, -30),         # north-east, the lighthouse point
    (133, -21), (126, -12), (108, -8), (93, -3), (88, 8), (91, 24), (96, 40), (90, 58),   # east bight, tower coast
    (92, 72), (99, 86), (95, 102), (78, 110), (60, 106), (48, 96),   # the tidal flat (sand spit)
    (44, 86), (36, 80), (26, 79), (14, 81), (2, 88),                 # the harbour bay
    (-20, 93), (-44, 89), (-64, 77), (-79, 58), (-87, 36),           # south-west downs
    (-91, 14), (-84, -4), (-90, -20),                                # west bite
]

# ground heights of the sites (the y of the block you stand on)
BELL = (-58, -50)
BELL_Y = 101
BURR = (24, -62)
BURR_Y = 80
QUARRY = (-27, -19)
QUARRY_Y = 70
FORGE = (21, 14)
FORGE_Y = 68
VILLAGE = (36, 46)
VILLAGE_Y = 66
YARD = (74, 26)
YARD_Y = 75
LIGHT = (119, -22)
LIGHT_Y = 67
JETTY = (26, 80)        # where the pier leaves the shore; it runs south
JETTY_Y = 63
FLAT = (72, 92)         # the tidal flat (boss)
FLAT_Y = 62

# the stream: control points (x, z, water level), smoothed into a curve. The fall is between FALL_INDEX and +1.
STREAM = [
    (-25, -57, 79), (-11, -52, 79), (1, -47, 79), (5, -39, 78), (2, -30, 78),
    (3, -20, 70), (8, -9, 69), (4, 1, 69), (13, 6, 68), (14, 12, 68), (14, 23, 68), (14, 29, 67), (16, 35, 66),
    (12, 43, 66), (14, 50, 66), (17, 57, 65), (20, 64, 64), (16, 73, 63), (12, 83, 62),
]
FALL_INDEX = 4          # STREAM[4] is the lip, STREAM[5] the plunge pool

# the escarpment: north of this line the island is a plateau about 8 blocks higher (z of the edge at a given x)
SCARP_Z = -29
SCARP_RISE = 8.0
# where it may wander (east of the falls, below the church): (x, blocks south, half width), + a rock nose, - a bay
SCARP_NOSES = [(-74, 3.5, 4.0), (-64, -3.0, 4.5), (27, 5.0, 3.5), (39, -4.0, 5.0), (52, 5.5, 4.0), (66, -3.5, 5.0),
               (80, 4.5, 3.5)]

# rock islets out at sea, so the view from the summit does not end in open water: (x, z, radius, top y)
ISLETS = [(-123, -14, 6.5, 71), (-131, -1, 3.6, 66), (-110, -104, 5.0, 75), (-34, -119, 4.2, 67), (133, 27, 5.0, 69),
          (-76, 112, 4.0, 66)]

# Ways. kind: trail (earth, 3 wide), road (cobble, 3 wide), lane (earth, 2 wide). Points are centre lines.
PATHS = [
    ("bell_down", "trail", [(-21, -50), (-18, -49), (-16, -49)]),         # the foot of the steps to the Spring Bridge
    ("to_burr", "trail", [(-16, -62), (-12, -64), (-4, -64), (4, -63), (9, -62)]),
    ("to_falls", "trail", [(16, -52), (13, -46), (10, -40), (8, -34), (6, -30)]),     # to the Fall Bridge
    ("to_quarry", "trail", [(-9, -20), (-11, -19), (-14, -18), (-17, -17)]),           # from the foot of its stair
    ("to_forge", "trail", [(-15, -14), (-10, -7), (-5, 2), (-1, 11), (3, 18), (8, 22)]),
    ("forge_village", "road", [(18, 22), (24, 26), (29, 33), (33, 40)]),
    ("village_harbour", "road", [(33, 54), (31, 62), (28, 70), (26, 77)]),
    ("to_meadow", "trail", [(43, 42), (47, 39), (51, 36)]),              # out of the village, up to the fork
    ("to_fold", "lane", [(51, 36), (52, 31), (52, 26), (51, 23)]),       # the spur up to Wren's fold
    ("to_yard", "trail", [(51, 36), (59, 31), (66, 28)]),
    ("to_flat", "trail", [(77, 33), (82, 44), (85, 56), (84, 68), (80, 77), (75, 82)]),
    ("shore", "lane", [(60, 84), (52, 83), (44, 81), (36, 78), (29, 77)]),
    ("to_light", "lane", [(60, 28), (66, 12), (78, 0), (92, -9), (106, -17), (114, -21)]),
    ("village_west", "lane", [(28, 47), (23, 47), (17, 47)]),
    ("to_farms", "lane", [(9, 47), (-4, 47), (-18, 46), (-28, 49), (-30, 54)]),
    ("to_mill", "lane", [(-8, 46), (-9, 42), (-9, 36), (-8, 32), (-4, 30)]),      # round to the foot of its steps
]

# The Bell Steps: three stone flights from the summit down east to the plateau (see site_bell.py).
STEPS_Z = -50

# The ways the lessons follow, in order. They get lantern posts; side ways (lighthouse, farm, mill) do not.
ROUTE = ["bell_down", "to_burr", "to_falls", "to_quarry", "to_forge", "forge_village", "village_west", "to_farms",
         "to_meadow", "to_fold", "to_yard", "to_flat", "village_harbour", "shore"]

# Hob's lesson field (the wheat by the lane). Wren's fold and where the first wild pet waits: on the Tower Meadow
# under the Old Watch since 2026-12-01 (site_fold.py), a walk through the village away from Hob.
HOB = (-9, 49)
WHEAT = (-7, 57)                    # the middle of the lesson field (x -16..2, z 50..64 since 2026-11-30)
WREN = (51, 21)
PET_BENCH = (53, 21)
PET_MEADOW = (40, 16)

# From the ring to the old graveyard under the Old Watch (site_graves.py): out the yard gate, down the lane to the
# lighthouse as far as the lychgate, and in. The lesson trail walks it out and back from the ring (GRAVES_AFTER).
GRAVES_AFTER = (74, 30)
GRAVES_SPUR = [(70, 28), (66, 28), (60.2, 27.5), (61.3, 24.5), (62.4, 21.5), (63.6, 18.5), (64.9, 15.7),
               (66.5, 12.9), (68.2, 10.3), (70.2, 7.9), (72.4, 5.6), (74.7, 3.4), (77.0, 1.4), (79.5, -0.6),
               (82.0, -2.5), (83.5, -2.0), (83.5, 0.0), (84.0, 2.5)]

# The lesson trail: one line from the Landing to the ferry, in the order the lessons are walked. Names are ways
# from PATHS (walked start to end, or end to start with a leading '-'), pairs are single points in between (the
# places where a lesson happens, bridges, stairs). The plugin draws a glowing trail along it and points its arrow
# along it, so nobody has to read a word to find the next teacher.
TRAIL = [
    (-50, -50), (-46, -50), (-22, -50),                 # the Landing, down the Bell Steps
    "bell_down",
    (-16, -50), (-16, -57), (-16, -61),                 # up onto the Spring Bridge, over it and down its stair
    "to_burr",
    (15, -61), (21, -61), (22, -57),                    # Burr's camp: Burr, his workbench
    "to_falls",
    (5, -30), (-1, -30),                                # over the Fall Bridge, right above the lip
    (-6, -30), (-9, -30),                               # over the Overlook to the head of its stair
    (-9, -21),                                          # down the stair
    "to_quarry",
    (-17, -13),                                         # Grett, at the mouth of the quarry
    "to_forge",
    (11, 22), (14, 22),                                 # the forge bridge
    "forge_village",
    (35, 43),                                           # the village square
    "village_west", (13, 47),                           # out the west lane, over the plank bridge
    (9, 47), (-4, 47), (-8, 47),                        # the Downs lane
    (-9, 48),                                           # Hob, by the gate of his wheat field
    (-8, 47), (-4, 47), (9, 47), (13, 47),              # and back along the same lane
    "-village_west",
    (35, 43), (39, 43),                                 # across the village square
    "to_meadow",                                        # out of the village, up to the fork
    "to_fold", (51, 22),                                # the spur to Wren, by the gate of her fold
    "-to_fold",
    "to_yard",
    (70, 28), GRAVES_AFTER,                             # the Old Watch: the yard gate, the ring
    *GRAVES_SPUR, *reversed(GRAVES_SPUR), GRAVES_AFTER, # down to the old graveyard and back up to the ring
    "to_flat",
    (74, 85), (72, 91), (66, 88),                       # the Flat: the gate, the bell, the west gate
    "shore",
    (26, 77), (26, 84), (26, 91),                       # the harbour, the pier, the gangway
]

# Ways that join the trail where it does not run (2026-12-13, Morningbell v2: the lessons are no longer walked in
# trail order, so the arrows find the shortest way over the trail and these links). Each: points and way names as
# in TRAIL; its ends meet the trail. The village square straight down the harbour road to the pier.
LINKS = [
    [(35, 43), (32, 46), (32, 50), "village_harbour"],
]

# The island's own biome (a data pack inside the world folder): its colours are the mood of the place. One
# biome for land and sea, so the stream and the bay share one clear water. No rain, no natural spawns.
BIOME = "morningbell:isle"
BIOME_LOOK = {
    "sky_color": 0x8CC4F0,          # a pale early sky
    "fog_color": 0xE8E4D8,          # warm haze at the horizon
    "water_color": 0x58BDE6,        # clear, a little green
    "water_fog_color": 0x2A7C9C,
    "grass_color": 0x8CC65E,        # fresh
    "foliage_color": 0x74B552,
}
