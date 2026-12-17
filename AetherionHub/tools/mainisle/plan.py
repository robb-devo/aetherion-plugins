"""The masterplan of the new main island as numbers: frame, outline, water, roads, districts, sites.

Everything that says WHERE something is lives here; land.py turns it into ground, the district files into buildings,
places.py into config. Coordinates are the main world's; north is -z. Design and reasons: docs/mainisland/DESIGN.md.
"""
import math

# ------------------------------------------------------------------------------------------------ frame
# The generator's box (chunk-aligned). The island's core is about 787 x 758; the box also holds the King's Reach
# and its causeway to the Veil Quay (whose islet starts at x 557 and is not ours to touch).
X0, Z0, SX, SZ = -464, -528, 1040, 864          # x -464..575, z -528..335
Y0, SY = -112, 352                              # y -112..239
SEA = 62                                        # the bay's top water block
CENTRE = (-30, -105)

# Boxes that must stay free (other isles; air between them and us is checked in check.py)
ISLE_BOXES = {
    "mining": (-112, 400, 207, 719),
    "farming": (-496, 416, -113, 783),
    "fishing": (-576, -1056, -209, -705),
    "forage": (500, -520, 1070, 20),
    "veil_quay": (557, 300, 660, 345),
}
# What the swap replaces (export.py, graft.py): the old island's whole box (the survey: its blocks lie in
# x -526..511, z -616..364, with the small black platform off its east side) and our frame, as whole chunks,
# from the world's floor to its top. Inside it only the columns of ISLE_BOXES stay as they are.
CUT = (-528, -624, 575, 367)                    # x1, z1, x2, z2: chunks -33..35 by -39..22
WORLD_MIN_SECTION, WORLD_MAX_SECTION = -16, 19  # the main world's height since the deep-world data pack (y -256..319)
# Where each pad must land (the isles' landing spots, unchanged)
PAD_TARGETS = {
    "mining": (53.5, 91.0, 482.5),
    "farming": (-303.5, 107.0, 483.0),
    "fishing": (-380.0, 90.0, -815.5),
    "forage": (559.5, 90.0, -208.0),
}
VEIL_QUAY_LANDING = (557, 48, 321)              # the islet's west edge (x, its top block, z): the causeway meets it

# ------------------------------------------------------------------------------------------------ outline
# The island's rim, clockwise from the north-west. The bay's mouth is the stretch (5,-484)..(80,-488).
OUTLINE = [
    (-352, -372), (-338, -410), (-318, -436), (-290, -446), (-262, -440), (-238, -452), (-216, -472), (-204, -478),
    (-190, -468), (-168, -452), (-140, -446), (-110, -456), (-80, -462), (-52, -470), (-24, -484), (2, -486),
    (82, -490), (98, -496), (114, -494), (124, -480), (150, -470), (182, -466), (210, -450), (236, -446),
    (262, -426), (284, -396), (300, -364), (322, -340), (334, -300), (330, -262), (338, -232), (352, -216),
    (354, -208), (340, -194), (326, -170), (322, -130), (332, -96), (346, -60), (338, -24), (346, 10), (350, 60),
    (344, 110), (350, 160), (346, 206), (360, 236), (392, 258), (432, 280), (462, 296), (482, 310), (489, 321),
    (484, 330), (466, 330), (440, 318), (398, 302), (352, 284), (310, 270), (262, 262), (220, 268), (176, 258), (132, 252), (96, 262), (62, 268), (42, 272),
    (18, 266), (-12, 254), (-48, 250), (-90, 256), (-130, 250), (-170, 256), (-204, 262), (-238, 270),
    (-266, 260), (-290, 262), (-302, 268), (-318, 254), (-344, 232), (-368, 198), (-386, 156), (-396, 104),
    (-400, 48), (-392, 0), (-398, -48), (-402, -100), (-400, -150), (-394, -200), (-384, -252), (-374, -300),
    (-362, -340),
]

# Anker Bay: still water at SEA, open to the sky sea at the mouth. The south shore is the harbour's quay line.
QUAY_Z = -303
BAY = [
    (8, -487), (-20, -464), (-48, -428), (-66, -388), (-72, -348), (-66, -320), (-50, -308), (-44, QUAY_Z),
    (126, QUAY_Z), (146, -310), (160, -338), (162, -378), (148, -418), (118, -452), (92, -474), (78, -491),
]
LANE_X = 40                                     # the arrival lane: the cog sails south along this x to the quay

# Hanging pools: rock shelves under the rim that take a fall. poly: the shelf's ground, water: its top water block.
# The Brim: the bay runs over its sill between the two heads and falls into the Brimpool.
SHELVES = {
    "brimpool": dict(poly=[(-10, -485), (94, -489), (92, -506), (74, -518), (44, -523), (14, -520), (-6, -508)],
                     water=34),
    "farfall": dict(poly=[(-252, 268), (-226, 268), (-222, 286), (-232, 298), (-246, 298), (-256, 286)], water=40),
}

# Loose rocks off the rim: (name, x, z, radius, ground y). Nobody lives on them: none is near enough for a bridge.
ISLETS = [
    ("gull_rock", -8, -512, 7, 58),
    ("the_tooth", 134, -512, 6, 74),
    ("wester_rock", -436, -238, 13, 86),
    ("west_crumb", -440, -196, 5, 78),
    ("fir_rock", -404, -420, 9, 80),
    ("north_crumb", -330, -468, 6, 72),
    ("lantern_rock", 392, -108, 10, 78),
    ("east_crumb", 384, -72, 5, 70),
    ("bloom_rock", 316, -402, 9, 76),
    ("south_rock", -70, 300, 9, 68),
    ("farm_crumb", -372, 262, 6, 66),
    ("watch_rock", 406, 46, 8, 62),
    ("grave_rock", 322, 312, 7, 54),
]

# ------------------------------------------------------------------------------------------------ rivers
# name -> list of (x, z, water top y). Water is still; between two points of different height lies a fall.
# Width in blocks per river. The last point is the mouth (the bay at SEA) or the rim (a fall off the island).
RIVERS = {
    # Bellwater: from the tarn on Skyreach's north-east flank through the valley west of the capital to the bay
    "bellwater": dict(width=5, pts=[
        (-212, -208, 108), (-196, -226, 108), (-182, -240, 92), (-168, -252, 80), (-150, -262, 73),
        (-128, -270, 70), (-108, -282, 67), (-92, -298, 64), (-78, -312, 62), (-66, -322, 62)]),
    # Millrace: from the spring on the south flank through Clucksworth to the rim (falls towards Brightwater)
    "millrace": dict(width=4, pts=[
        (-238, 2, 100), (-243, 22, 90), (-236, 44, 80), (-246, 68, 74), (-252, 92, 71), (-240, 112, 70),
        (-232, 138, 69), (-242, 160, 68), (-254, 184, 68), (-246, 208, 67), (-234, 228, 67), (-240, 250, 66),
        (-238, 268, 66), (-238, 284, 66)]),
    # Eastbrook: out of Mirror Mere past the timber yard to the bay
    "eastbrook": dict(width=4, pts=[
        (224, -122, 70), (206, -140, 70), (198, -164, 69), (180, -182, 68), (182, -206, 67), (168, -228, 66),
        (172, -252, 65), (158, -274, 63), (156, -296, 62), (150, -312, 62)]),
}
TARN = (-214, -206, 13, 108)                    # x, z, radius, water top
MERE = (236, -100, 27, 70)                      # Mirror Mere
SPRING = (-240, -2, 5, 100)

# ------------------------------------------------------------------------------------------------ heights
HARBOUR_Y = 64                                  # ground block of quay and lower town (stand one higher)
TOWN_Y = 77                                     # ground block of the upper town (Ledger's Court)
PEAK = (-262, -104, 204)                        # Mount Skyreach: x, z, summit ground block

# District plates: (name, x, z, radius, ground block, strength). The ground is pulled to the plate's height inside
# the radius and blends out over the next blocks; roads and sites refine it.
PLATES = [
    ("harbour", 40, -282, 0, HARBOUR_Y, 1.0),               # a band, see land.py (between quay and scarp)
    ("capital", 14, -158, 88, TOWN_Y, 1.0),
    ("clucksworth", -206, 122, 66, 70, 0.9),
    ("timber", 216, -182, 34, 70, 0.9),
    ("gullrest", -98, -372, 26, 65, 0.9),
    ("tarn_shelf", -188, -229, 13, 109.3, 1.0),            # the rock shelf the Tarn's outflow crosses to its fall
    ("mine_yard", 30, 96, 20, 80, 1.0),
    ("colosseum", 89, 196, 37, 84, 1.0),
    ("arena_court", 50, 196, 17, 84, 1.0),
    ("vex_gate", 162, 16, 30, 70, 1.0),
    ("rite_ring", 228, 98, 21, 69, 1.0),
    ("last_gate", 352, 256, 12, 68, 1.0),
]

# ------------------------------------------------------------------------------------------------ the capital
# Lullvane's town wall (its centre line, clockwise from the north-west) and the four gates in it.
CAPITAL_WALL = [(-58, -240), (-10, -246), (20, -247), (44, -247), (84, -240), (100, -206), (104, -170), (104, -148),
                (98, -112), (72, -80), (36, -72), (4, -72), (-36, -80), (-66, -112), (-71, -128), (-71, -150),
                (-74, -170), (-70, -212)]
GATES = {                                       # name: (x, z, the side of the town it is on)
    "harbour": (32, -247, "north"),
    "south": (20, -72, "south"),
    "farm": (-71, -139, "west"),
    "timber": (104, -159, "east"),
}
COURT = (14, -172, 50, -136)                    # Ledger's Court: x1, z1, x2, z2
SPAWN = (19.5, 78.0, -163.5, 90.0)              # x, y, z, yaw: facing Miss Ledger at her desk before the hall

# ------------------------------------------------------------------------------------------------ roads
# name -> (kind, width, [(x, z), ...]). kind: "main" (rideable, paved), "street", "path" (foot), "ruin" (the
# King's Road: broken paving). The points are smoothed (Catmull-Rom) by land.py.
ROADS = {
    # the high street's lower half: from the quay up the ramp to the Harbour Gate (inside the wall the town lays
    # its own streets, see capital.py)
    "high_street": ("main", 7, [(40, -296), (40, -288), (32, -279), (32, -262), (32, -247)]),
    "gate_road": ("main", 7, [(20, -72), (20, -64), (20, -56)]),
    "mine_road": ("main", 5, [(20, -56), (24, -24), (14, 14), (10, 48), (22, 82), (30, 96), (42, 128), (50, 168),
                              (50, 210), (44, 240), (40, 262)]),
    "farm_road": ("main", 5, [(-71, -139), (-78, -136), (-88, -128), (-116, -92), (-142, -44), (-162, 6),
        (-180, 56), (-196, 100), (-206, 124), (-222, 160), (-234, 187), (-241, 196), (-245, 196), (-258, 196),
        (-262, 196), (-270, 206), (-280, 232), (-298, 254)]),
    "timber_road": ("main", 5, [(104, -159), (112, -159), (122, -161), (152, -172), (164, -180), (171, -183),
        (176, -183), (184, -183), (189, -183), (216, -182), (262, -192), (310, -206), (344, -211)]),
    "border_road": ("main", 5, [(20, -56), (56, -50), (94, -38), (128, -28), (150, -20), (162, -10), (162, -4),
                                (162, 4)]),
    # the King's Road: through Vex's Gate, under the Ribcage (the straight north-south stretch on x 254), through
    # the Last Gate (the straight stretch on z 256), down the reach to the causeway (the straight stretch on z 322)
    "kings_road": ("ruin", 5, [(162, 4), (162, 10), (162, 22), (166, 38), (176, 60), (190, 82), (204, 100),
        (220, 118), (238, 134), (250, 146), (254, 152), (254, 160), (254, 196), (254, 204), (264, 220), (288, 234),
        (318, 248), (332, 254), (340, 256), (346, 256), (352, 256), (358, 256), (364, 256), (376, 262), (400, 278),
        (432, 298), (452, 312), (466, 319), (474, 321), (480, 321), (488, 321)]),
    "camp_path": ("path", 3, [(162, 22), (154, 36), (146, 50), (141, 62)]),
    "altar_path": ("path", 3, [(204, 100), (208, 100), (212, 99)]),
    "sink_path": ("path", 3, [(254, 204), (262, 198), (269, 192), (274, 187)]),
    "fish_road": ("street", 4, [(-44, -297), (-62, -298), (-71, -305), (-75, -308), (-90, -308), (-94, -308),
        (-98, -322), (-96, -338), (-100, -372), (-112, -402), (-136, -424), (-166, -440), (-190, -452), (-203, -466)]),
    # the shore walk keeps to the top of the bank at its end and comes to the Seawatch Light's door level
    "shore_walk": ("path", 3, [(126, -297), (140, -294), (148, -293), (153, -293), (160, -293), (165, -293),
        (172, -306), (180, -344), (176, -392), (160, -430), (128, -458), (118, -467), (112, -474)]),
    "bloom_path": ("path", 3, [(118, -160), (140, -206), (152, -250), (150, -276), (148, -293)]),
    "bloomfield_way": ("path", 3, [(165, -293), (178, -301), (196, -340), (190, -392), (160, -430)]),
    "south_ring": ("street", 4, [(-196, 100), (-150, 96), (-104, 84), (-58, 72), (-20, 60), (10, 48)]),
    # the summit path: up the pilgrims' ridge, then once round the summit crag to the High Bell's plinth
    "summit_path": ("path", 3, [(-116, -92), (-150, -100), (-176, -124), (-196, -108), (-216, -84), (-232, -100),
                                (-244, -122), (-254, -112), (-260, -106), (-263, -98), (-271, -97), (-279, -102),
                                (-282, -110), (-280, -118), (-274, -122), (-269, -121), (-269, -117)]),
    "valley_path": ("path", 3, [(-84, -128), (-104, -176), (-112, -226), (-126, -262), (-158, -250),
                                (-172, -243), (-170, -236), (-173, -228), (-180, -220), (-189, -214), (-197, -207)]),
    "whisper_path": ("path", 3, [(-166, -440), (-206, -412), (-246, -352), (-238, -300), (-210, -262),
        (-213, -240), (-212, -228), (-210, -221), (-206, -221), (-195, -221), (-191, -221), (-189, -216)]),
    "cape_path": ("path", 3, [(-246, -352), (-286, -384), (-312, -420)]),
    "mere_path": ("path", 3, [(216, -182), (232, -150), (246, -128)]),
    "mill_lane": ("street", 3, [(-199, 107), (-212, 108), (-224, 108), (-227, 106)]),
    "windmill_path": ("path", 3, [(-227, 106), (-229, 100), (-237, 98), (-241, 99), (-245, 99), (-253, 99),
        (-257, 99), (-268, 104), (-281, 107)]),
    "headframe_path": ("path", 3, [(46, 140), (56, 146), (68, 142), (78, 134), (84, 128)]),
    # the wild places (wilds.py)
    "hermit_path": ("path", 3, [(-238, -300), (-256, -306), (-274, -310), (-284, -311)]),
    "shrine_path": ("path", 3, [(-286, -384), (-292, -378), (-298, -373)]),
    "greenwell_path": ("path", 3, [(-281, 107), (-281, 101), (-287, 96), (-300, 93), (-316, 86), (-328, 75)]),
    "sedge_path": ("path", 3, [(-233, 186), (-229, 198), (-223, 207)]),
}

# ------------------------------------------------------------------------------------------------ districts
# For names on the place plate, the plan picture and the habitat map. (name, x, z, radius)
DISTRICTS = [
    ("Lullvane", 14, -158, 90),                  # the capital (upper town)
    ("Anker Harbour", 40, -282, 90),
    ("Gullrest", -98, -372, 45),                 # the fishing quarter on the bay's west shore
    ("Angler's Leap", -204, -469, 22),
    ("Whisperwood", -246, -352, 90),
    ("Mount Skyreach", -262, -104, 130),
    ("Clucksworth", -206, 122, 80),
    ("Farmer's Leap", -299, 257, 22),
    ("Southridge", 30, 110, 70),                 # the mine in the hills
    ("Miner's Leap", 40, 262, 22),
    ("The Colosseum", 89, 196, 40),
    ("The Borderlands", 240, 130, 130),
    ("King's Reach", 420, 290, 45),
    ("Eastwood", 240, -200, 90),
    ("Forager's Leap", 346, -211, 22),
    ("Mirror Mere", 236, -100, 40),
    ("Bloomfield", 196, -340, 60),
    ("Seawatch Head", 104, -470, 30),
]

# The Borderlands' wall (the Long Watch): two straight runs that meet in the north-west corner tower, the north
# run on z WALL_Z from the corner to the east rim, the west run on x WALL_X down to the south rim. The rim closes
# east and south; the Last Gate's wall closes the neck of the reach on x LAST_X.
WALL_X, WALL_Z, LAST_X = 128, 4, 352
VEX_GATE = (162, WALL_Z)                        # the one gate, in the north run: the road passes it north to south
LAST_GATE = (LAST_X, 256)                       # the ruined gate to the reach: the road passes it west to east
SINKHOLE = (296, 176, 11)                       # x, z, radius: the collapse down into the Crypt
ALTAR = (228, 98, 11.5)
RITE_Y = 69                                    # the Rite Ring's rim; its floor lies two lower
RIBCAGE = (254, 160, 196)                       # x, z1, z2: the King's Road runs under the giant's ribs
CAUSEWAY = (489, 557, 321)                      # x1, x2, z: the bridge from the reach's tip to the Veil Quay
COLOSSEUM = (89, 196)                           # the pad, in the middle of the sand
SUMMIT = (PEAK[0], PEAK[1])

# Pet habitats (plugins/AetherionItems/pet-habitats.yml). Inside a strict area wild pets come only from painted
# disks, and where disks overlap the smaller one wins, so every kind is painted on ground that is what it claims and
# the special places are small disks inside the big ones. (kind, name, x, z, radius). No desert: the island has none.
# The Borderlands are not painted: their pets come from areas.yml (type borderlands).
HABITATS = [
    ("village", "lullvane", 15, -160, 94),
    ("village", "anker_harbour", 40, -282, 46),
    ("village", "gullrest", -98, -372, 36),
    ("village", "clucksworth", -206, 128, 34),
    ("village", "southridge", 30, 104, 34),
    ("farm", "clucksworth_fields", -190, 122, 86),
    ("forest", "eastwood", 252, -204, 102),
    ("forest", "kingswood", -18, 200, 64),            # the copses south of the mine road
    ("forest", "crossways_copse", -8, -12, 44),
    ("forest", "westmead_copse", -92, -112, 36),
    ("forest", "bellwater_copse", -88, -262, 30),
    ("dark", "whisperwood", -262, -366, 106),
    ("mountain", "skyreach", -272, -105, 120),
    ("snow", "skyreach_summit", -276, -110, 50),
    ("shore", "west_strand", -70, -372, 28),
    ("shore", "west_spit", -50, -452, 30),
    ("shore", "east_strand", 152, -372, 28),
    ("shore", "east_spit", 118, -452, 30),
    ("shore", "mirror_mere", 236, -100, 34),
    ("swamp", "the_sedge", -203, 227, 33),
    ("jungle", "the_greenwell", -338, 78, 46),
    ("mushroom", "capwood", 305, -195, 24),            # the great mushrooms round the Forager's hollow
    ("mushroom", "toadstool_ring", -264, -293, 15),    # the ring in the Whisperwood, beside the hermit's path
    ("flower", "bloomfield", 226, -386, 82),
    ("flower", "kingsmead", 100, -40, 48),             # the open meadow between the capital and the Long Watch
    ("flower", "longmead", 232, -42, 42),              # the meadow under the Long Watch, south of the mere
    ("flower", "westmead", -112, 0, 52),               # the meadow between the mountain's foot and the Crossways
    ("lush", "the_veil", -176, -246, 16),
]

# The strict areas: circles that together cover every cell of land in the box and keep twelve blocks off every other
# isle's box (found by a greedy cover; check.py tests both). Inside them wild pets come only from the disks above.
STRICT = [
    (-179, -93, 200), (151, 57, 200), (106, -303, 200), (-209, 117, 200), (-224, -318, 200), (166, 177, 200),
    (196, -183, 200), (331, 207, 200), (-464, -123, 200), (-164, -483, 200), (-209, 192, 200), (151, -93, 200),
    (86, -508, 63), (-404, -420, 17), (316, -402, 17), (390, -94, 34),          # the stacks and skerries off the rim
]

PADS = {                                        # where each pad stands on the rim (the Leap), facing its isle
    "mining": (40, 262),
    "farming": (-299, 257),
    "fishing": (-204, -469),
    "forage": (346, -211),
}


def catmull(points, step=1.0):
    """The polyline smoothed through its points: a point about every `step` blocks."""
    pts = [points[0]] + list(points) + [points[-1]]
    out = []
    for i in range(1, len(pts) - 2):
        p0, p1, p2, p3 = pts[i - 1], pts[i], pts[i + 1], pts[i + 2]
        n = max(2, int(math.hypot(p2[0] - p1[0], p2[1] - p1[1]) / step))
        for k in range(n):
            t = k / n
            t2, t3 = t * t, t * t * t
            out.append(tuple(
                0.5 * (2 * p1[a] + (-p0[a] + p2[a]) * t + (2 * p0[a] - 5 * p1[a] + 4 * p2[a] - p3[a]) * t2
                       + (-p0[a] + 3 * p1[a] - 3 * p2[a] + p3[a]) * t3) for a in range(len(p1))))
    out.append(tuple(points[-1]))
    return out


# The bridges: each road crosses its water on a straight east-west stretch (four points in a line), so the bridge is
# a clean piece of work. road, the line's z, stone or timber.
BRIDGES = [
    dict(name="Bellwater Bridge", road="fish_road", z=-308, kind="stone"),
    dict(name="Sawyer's Bridge", road="timber_road", z=-183, kind="stone"),
    dict(name="Millrace Bridge", road="farm_road", z=196, kind="stone"),
    dict(name="Eastbrook Footbridge", road="shore_walk", z=-293, kind="timber"),
    dict(name="Tarn Bridge", road="whisper_path", z=-221, kind="timber"),
    dict(name="Miller's Bridge", road="windmill_path", z=99, kind="timber"),
]
