"""The masterplan of the new Foraging Isle as numbers: frame, outline, terraces, water, road, gates, places.

Everything that says WHERE something is lives here; land.py turns it into ground, the forest and site modules into
trees and buildings, places.py into config. Coordinates are mmo-r's `world`; north is -z. Design and reasons:
docs/foraging/DESIGN.md.

The isle is one ancient mother tree, the Old Heart, on a summit in the middle, and the seven forests on two terraces
that wind round it clockwise and climb: the outer ring (Elderwood Vale at the landing, Frostpine Ridge, the Canopy
Crown, Sunscar Mesa) and the inner ring (Gloamwood Hollow, the Brinefall terraces, the Blossom Shelf), then the
summit. Bearings (phi) are measured round the Heart like a compass: 0 north (-z), 90 east (+x), 180 south, 270 west.
"""
import math

# ------------------------------------------------------------------------------------------------ frame
# The generator's box (chunk-aligned): x 496..1071, z -528..31. The isle's own box is x 500..1070, z -520..20 (the
# main island keeps it free); the old isle's blocks reach z 21, so the swap clears the chunk row to z 31 as well.
X0, Z0, SX, SZ = 496, -528, 576, 560
Y0, SY = -64, 384                               # y -64..319 (the world's top)
SEA = 62                                        # no sea here; kept for the borrowed main island modules
FORAGE_BOX = (500, -520, 1070, 20)
# What the swap replaces (export.py, graft.py): the chunks of the frame from the world's floor to its top; inside it
# the columns of ISLE_BOXES stay as they are: the strips of the frame that belong to the main island's own swap or
# to nobody (x 496..499; the north strip; the corner the main island's frame covers, x 500..575 z 21..31).
CUT = (496, -528, 1071, 31)
ISLE_BOXES = {
    "west_strip": (496, -528, 499, 31),
    "north_strip": (500, -528, 1071, -521),
    "mainisle_corner": (500, 21, 575, 31),
    "east_strip": (1071, -520, 1071, 20),
}
WORLD_MIN_SECTION, WORLD_MAX_SECTION = -16, 19  # the main world's height (y -256..319)
# the main island's box (x -464..575, z -528..335 in its own plan) and its Forager's Leap: the pad that flies here
MAINISLE_BOX = (-464, -528, 575, 335)
LEAP_PAD = ((355, 82, -213), (357, 82, -209))    # origin_to_forage (main island out/config/hub-config.patch.yml)
LEAP_TOP = (356.5, 83.0, -210.5)                  # where the Hub measures the arc from (the pad's top, middle)
LEAP_HOME = (341.5, 84.0, -210.5)                 # forage_to_origin's target on the main island
# Where the Leap's pad lands (unchanged: the pad needs no new aim) and the arc it flies (IslandLaunchPads: a
# parabola `height` over the straight line; the gentle one is min(30, ground * 0.16))
LANDING = (559.5, 90.0, -208.0)
# Robb 2026-12-19: the Leap's pad set you down in the middle of the landing while the return pad lay to the left.
# It lands on the return pad now (its top, middle); IslandLaunchPads' mustLeave keeps a player who just landed from
# flying back until they step off. LANDING stays the isle's camp and Miss Canopy's spot.
PAD_LANDING = (557.5, 90.0, -217.0)
PAD_TARGETS = {"forage": PAD_LANDING}
PAD_ARC = 30.0
# The return pad, a few blocks aside of the landing spot (never under it): slime in this box, its target LEAP_HOME
RETURN_PAD = ((556, 89, -218), (558, 89, -216))

# ------------------------------------------------------------------------------------------------ the heart
HEART = (765, -205)                             # the Old Heart's trunk: the middle of everything
SUMMIT_Y = 172                                  # the summit's ground round the trunk


def polar(x, z):
    """Distance from the Heart and bearing (0 north, 90 east)."""
    dx, dz = x - HEART[0], z - HEART[1]
    return math.hypot(dx, dz), math.degrees(math.atan2(dx, -dz)) % 360.0


def at(phi, r):
    """The point at bearing phi, r blocks from the Heart."""
    a = math.radians(phi)
    return (HEART[0] + r * math.sin(a), HEART[1] - r * math.cos(a))


# ------------------------------------------------------------------------------------------------ outline
# The rim, clockwise from the landing's prow (the narrow tip that points west at the main island). Headlands: the
# Frost Horn (north-north-east), the Crown's lip (east), the Sun Prow with its arch (south); the gorge is cut into
# the north-east rim by land.py.
OUTLINE = [
    (549, -214), (552, -219), (560, -222), (570, -226), (577, -236), (580, -252), (585, -270), (594, -288),
    (607, -304), (620, -322), (638, -338), (660, -351), (686, -362), (714, -369), (744, -372), (770, -373),
    (786, -378), (797, -392), (807, -407), (815, -411), (823, -400), (830, -384), (846, -369), (864, -352),
    (880, -333), (893, -312), (906, -292), (918, -268), (931, -245), (944, -226), (952, -206), (949, -184),
    (940, -164), (929, -143), (915, -121), (899, -101), (880, -84), (860, -69), (840, -57), (821, -47),
    (807, -38), (797, -24), (789, -10), (780, -12), (771, -26), (752, -31), (730, -34), (708, -38), (692, -37),
    (678, -41), (666, -54), (648, -72), (628, -93), (609, -116), (595, -139), (585, -161), (580, -178),
    (572, -188), (560, -192), (551, -197), (548, -205),
]

# Loose rocks off the rim: (name, x, z, radius, ground y). Nobody goes there; they make the silhouette.
ISLETS = [
    ("prow_crumb", 531, -232, 4, 80),
    ("west_stack", 546, -158, 6, 84),
    ("frost_tooth", 838, -414, 6, 112),
    ("north_crumb", 690, -392, 5, 96),
    ("crown_rock", 972, -196, 8, 106),
    ("east_crumb", 960, -150, 4, 100),
    ("sun_rock", 812, 4, 7, 108),
    ("south_crumb", 700, -12, 5, 102),
]

# ------------------------------------------------------------------------------------------------ terraces
# The outer ring lies beyond R2 (its inner cliff's top edge), the inner ring between R3 and R2, the summit inside
# R3. Both rings are given as tables over the unwrapped bearing: theta for the outer ring runs from the Sunscar Wall
# (phi 212) once round clockwise (212..572), u for the inner ring from the Ember Lift (phi 200) round (200..560).
R2 = [(0, 100), (30, 92), (60, 84), (90, 84), (120, 90), (150, 94), (180, 98), (210, 94), (240, 86),
      (270, 82), (300, 90), (330, 102), (360, 100)]
R3 = [(0, 34), (45, 35), (90, 33), (135, 34), (180, 36), (225, 34), (270, 33), (315, 34), (360, 34)]

WALL_PHI = 212.0                                # the Sunscar Wall: where the outer ring's end stands over its start
GORGE_PHI = 54.5                                # the gorge across the outer ring (the second gate's bridge)
GATE1_PHI = 334.0                               # the Ranger's Gate: the step from the Vale to Frostpine
GATE4_PHI = 22.0                                # the Root Arch: the step from Brinefall to the Blossom Shelf
SPINE = (150.0, 195.0)                          # the Heart's Spine: the summit's rock spur, no inner ring there

# ground height of the outer ring along theta (phi 212 -> once round); the steps are the gates
RING1_Y = [(212, 93), (240, 91), (262, 89), (285, 91), (305, 94), (325, 97), (333.4, 98),
           (334.0, 106), (360, 107), (390, 109), (410, 111),
           (420, 112), (450, 114), (490, 116),
           (520, 118), (550, 120), (572, 122)]
# ground height of the inner ring along u (phi 200 -> round); Gloamwood is a bowl (see land.py), Brinefall steps
RING2_Y = [(195, 138), (215, 137), (240, 136), (270, 136), (298, 139),
           (310, 141), (340, 144), (370, 148), (381.5, 150),
           (382.2, 156), (420, 158), (470, 161), (510, 164)]

# Sunscar's buttes: flat-topped towers of banded rock on the mesa (phi, r, radius, height over the mesa)
BUTTES = [(140, 152, 8, 13), (151, 110, 6, 9), (163, 158, 7, 11), (181, 154, 10, 15), (189, 111, 5, 8),
          (199, 150, 6, 10)]
# Frostpine's crags stand on the ridge's outer lip; the Frost Horn is the tallest (phi, r, radius, height)
CRAGS = [(345, 168, 6, 12), (2, 166, 5, 10), (16, 182, 7, 16), (30, 160, 5, 11), (42, 152, 4, 9)]

# ------------------------------------------------------------------------------------------------ forests
# The seven forests of the Foraging plugin (isle/Grove.java codes 1..7), with where they lie on the plan.
#   ring: 1 outer / 2 inner / 3 summit; span: (from, to) in phi, clockwise; gate: the Foraging level that opens it
#   (central table, Java by Opus); tier: the woods' tier; habitat: the pet habitat painted over it
FORESTS = {
    "elderwood": dict(code=4, name="Elderwood Vale", ring=1, span=(212, 334), gate=0, woods=("oak", "birch"),
                      tier="1-2", habitat="forest", biome="minecraft:forest"),
    "frostpine": dict(code=1, name="Frostpine Ridge", ring=1, span=(334, 53), gate=5, woods=("spruce",),
                      tier="2", habitat="snow", biome="minecraft:old_growth_pine_taiga"),
    "crown": dict(code=7, name="Canopy Crown", ring=1, span=(53, 130), gate=12, woods=("jungle", "bamboo"),
                  tier="3", habitat="jungle", biome="minecraft:jungle"),
    "sunscar": dict(code=3, name="Sunscar Mesa", ring=1, span=(130, 212), gate=12, woods=("acacia",),
                    tier="3", habitat="any", biome="minecraft:savanna_plateau"),
    "gloamwood": dict(code=5, name="Gloamwood Hollow", ring=2, span=(195, 298), gate=20, woods=("dark_oak",),
                      tier="4", habitat="dark", biome="minecraft:dark_forest"),
    "brinefall": dict(code=6, name="Brinefall Mangroves", ring=2, span=(298, 22), gate=20, woods=("mangrove",),
                      tier="4", habitat="swamp", biome="minecraft:mangrove_swamp"),
    "blossom": dict(code=2, name="Blossom Shelf", ring=2, span=(22, 150), gate=30, woods=("cherry",),
                    tier="5", habitat="flower", biome="minecraft:cherry_grove"),
}
GATES = [   # the four openings on the road (Java: below the level the player is turned back at the box)
    dict(id="rangers_gate", name="The Ranger's Gate", level=5, opens=("frostpine",), kind="gatehouse", at=(704, -330)),
    dict(id="gorge_bridge", name="The Let-Down Bridge", level=12, opens=("crown", "sunscar"), kind="drawbridge",
         at=(876, -299)),
    dict(id="ember_lift", name="The Ember Lift", level=20, opens=("gloamwood", "brinefall"), kind="lift",
         at=(723, -106)),
    dict(id="root_arch", name="The Root Arch", level=30, opens=("blossom", "heart"), kind="arch", at=(791, -269)),
]
# The two gates on a step between forests: near the gate the step runs north-south along x (so the gate stands
# square on an east-west road), further off it turns back into the bearing's step. The road climbs a walled ramp
# (no slope beside it) on the low side and passes the gate at the top.
GATE_STEPS = {
    "rangers_gate": dict(x=704, z=-330, phi=334.0, ring=1, low="vale_road", high="frost_road"),
    "root_arch": dict(x=791, z=-269, phi=22.0, ring=2, low="brine_road", high="blossom_road"),
}

# ------------------------------------------------------------------------------------------------ water
def ring_pts(pts):
    """(phi, r, y) -> (x, z, y), rounded: water and roads are planned round the Heart."""
    out = []
    for phi, r, y in pts:
        x, z = at(phi, r)
        out.append((int(round(x)), int(round(z)), y))
    return out


# name -> points (x, z, water top y) and width. Water is still; between two points of different height lies a fall.
# Every river ends in a pool or off the rim (then in a hanging pool under it, see SHELVES).
RIVERS = {
    # the Heart Spring on the summit runs north over the summit's lip into the Brinefall terraces
    "heart_rill": dict(width=3, pts=ring_pts([(338, 22, 170), (338, 30, 170), (338, 38, 150), (338, 47, 150)])),
    # Brinefall: the lakes step down outward; the Brinefall Falls drop north into Frostpine
    "brine_falls": dict(width=5, pts=ring_pts([(338, 60, 150), (340, 66, 150), (341, 69, 147), (342, 80, 147),
                                               (342, 85, 144), (342, 98, 144), (343, 106, 105),
                                               (343, 114, 105)])),
    # the Elderbrook: Frostpine's water runs west along the ridge's inner side, falls beside the Ranger's Gate into
    # the Vale, keeps to the Vale's inner side past the Sawyers' pond, takes the Gloam Falls' water at the cleft and
    # leaves over the west rim south of the landing: the Landing Falls (seen from Forager's Leap)
    "elderbrook": dict(width=4, pts=ring_pts([(343, 114, 105), (338, 118, 105), (335, 119, 105),
                                              (332, 119, 95), (322, 120, 94), (310, 122, 94), (300, 122, 93),
                                              (290, 118, 92), (280, 110, 91), (272, 105, 91)])
                       + [(652, -200, 90), (636, -194, 90), (620, -190, 89), (604, -188, 88), (588, -188, 88),
                          (574, -189, 88), (563, -190, 88)]),
    # Gloamwood's mere spills west through the cleft: the Gloam Falls, into the drop pool at the cleft's back
    "gloam_spill": dict(width=4, pts=ring_pts([(277, 64, 131), (272, 76, 131), (270, 83, 131), (270, 86, 94),
                                               (270, 92, 94), (270, 100, 94), (271, 104, 91)])),
    # the Blossom Shelf's Petal Pool spills into the gorge's head; the gorge river leaves over the north-east rim
    "petal_spill": dict(width=3, pts=ring_pts([(45, 74, 157), (50, 88, 157), (52, 95, 157), (53, 99, 97),
                                               (53, 104, 97)])),
    "gorge_river": dict(width=4, pts=[(848, -268, 97), (859, -278, 96), (869, -286, 95), (884, -287, 94),
                                      (899, -293, 92), (917, -302, 92)]),
    # the Blossom Shelf's koi pond falls east into the Canopy Crown; the Crown river leaves over the east rim
    "blossom_falls": dict(width=4, pts=ring_pts([(97, 56, 160), (97, 75, 160), (97, 88, 160), (97, 95, 113),
                                                 (97, 101, 113)])),
    # (it runs east-west for a dozen blocks where the Crown road crosses it on the Crown Bridge, x 902)
    "crown_river": dict(width=5, pts=ring_pts([(97, 101, 113), (99, 112, 112)])
                        + [(888, -195, 112), (896, -199, 112), (908, -199, 112), (916, -195, 111)]
                        + ring_pts([(87, 168, 111), (90, 182, 111)])),
}
# Still water: (name, x, z, radius, water top y). Lakes are held by the ground land.py raises round them.
LAKES = [(name,) + tuple(int(round(v)) for v in at(phi, r)) + (rad, y) for name, phi, r, rad, y in [
    ("heart_spring", 338, 18, 5, 170),
    ("brine_upper", 338, 55, 10, 150),
    ("brine_middle", 342, 74, 11, 147),
    ("brine_lower", 342, 92, 8, 144),
    ("brine_west", 314, 72, 9, 143),
    ("brine_east", 6, 74, 9, 149),
    ("gloam_mere", 281, 51, 9, 131),
    ("gloam_pool", 270, 89, 4, 94),              # the drop pool: deep enough to jump into from the rim
    ("frost_pool", 343, 114, 6, 105),
    ("sawyers_pond", 300, 122, 7, 93),
    ("koi_pond", 97, 54, 7, 160),
    ("petal_pool", 45, 72, 5, 157),
    ("crown_pool", 97, 100, 5, 113),
    ("gorge_pool", 53, 103, 5, 97),
    ("oasis", 174, 112, 5, 118),
]]
# Hanging pools under the rim that take the falls off the isle: a rock lobe on the cliff where the river leaves,
# `drop` blocks under the river's last level, `radius` blocks out (land.py finds the spot from the river)
SHELVES = {
    "landing_shelf": dict(river="elderbrook", drop=30, radius=9),
    "gorge_shelf": dict(river="gorge_river", drop=26, radius=8),
    "crown_shelf": dict(river="crown_river", drop=34, radius=8),
}
# the gorge across the outer ring: centre line (x, z) and half width at each point; its floor follows the river
GORGE = [(842, -263, 5), (858, -276, 6), (868, -286, 7), (884, -287, 7), (899, -293, 8), (921, -303, 10)]
# the cleft in the inner ring's west cliff: the Gloam Falls drop into its pool, the Gloam Chimney rises in it
CLEFT = [(x, z, hw) for (x, z, _), hw in zip(ring_pts([(270, 82, 0), (270, 90, 0), (270, 98, 0), (270, 106, 0)]),
                                             (4, 5, 6, 8))]
# the drop pools: from the rim above a player can jump into these (vanilla: water takes the fall); the way down
DROPS = [
    dict(name="The Gloam Drop", pool="gloam_pool", top=at(270, 80), face=270),
]

# ------------------------------------------------------------------------------------------------ the road
# name -> (kind, width, [(x, z), ...]). kind: "main" (rideable, paved), "street" (narrower), "path" (foot). The
# points are smoothed (Catmull-Rom) by land.py. The heart road runs the whole strand: landing -> Vale -> Ranger's
# Gate -> Frostpine -> the Let-Down Bridge -> Canopy Crown -> Sunscar -> (the Ember Lift) -> Gloamwood ->
# Brinefall -> the Root Arch -> Blossom Shelf -> the summit.
def ring_road(pts):
    return [(x, z) for x, z, _ in ring_pts([(phi, r, 0) for phi, r in pts])]


BRIDGE_ENDS = {"gorge": ((876, -299), (876, -273))}
ROADS = {
    "vale_road": ("main", 5, [(562, -208), (578, -209), (595, -213), (609, -222), (618, -237), (622, -254),
                              (629, -270), (642, -283), (659, -292), (672, -305), (678, -316), (682, -325),
                              (686, -330), (695, -330), (704, -330)]),
    "frost_road": ("main", 5, [(704, -330), (710, -330), (718, -332)] + ring_road([(343, 146), (347, 147),
                                         (355, 144), (3, 138), (11, 134), (19, 137), (27, 142), (35, 141)])
                  + [(845, -323), (858, -314), (869, -306), (876, -299)]),
    "crown_road": ("main", 5, [(876, -273), (878, -265), (885, -252), (889, -241), (896, -223), (902, -211),
                               (902, -205), (902, -194), (902, -188)]
                  + ring_road([(104, 134), (112, 130), (120, 131), (128, 134)])),
    "sun_road": ("main", 5, ring_road([(128, 134), (136, 136), (144, 133), (152, 128), (160, 129), (168, 134),
                                       (176, 137), (184, 134), (191, 128), (197, 122)])
                 + [(722, -96), (724, -99), (724, -102)]),
    "gloam_road": ("street", 4, [(724, -113), (724, -119)] + ring_road([(208, 88), (215, 80), (224, 74),
                                           (234, 73), (245, 76), (256, 74), (266, 69), (277, 66), (289, 68),
                                           (302, 72)])),
    "brine_road": ("street", 4, ring_road([(302, 72), (312, 75), (322, 72), (332, 67), (342, 65), (352, 67),
                                           (2, 71)]) + [(777, -269), (784, -269), (791, -269)]),
    "blossom_road": ("street", 4, [(791, -269), (799, -269), (806, -264)] + ring_road([(42, 63), (54, 64),
                                             (66, 67), (78, 70)])
                     + [(834, -210), (834, -203), (834, -190), (832, -184)]
                     + ring_road([(114, 67), (124, 68), (134, 66)])),
    "summit_road": ("street", 4, ring_road([(134, 66), (139, 59), (143, 51), (146, 43), (148, 36), (150, 28)])),
    # side paths
    "shrine_path": ("path", 3, [(574, -211), (578, -203), (580, -197), (580, -181), (586, -174), (596, -163),
                               (606, -154), (618, -142)]),
    "draft_path": ("path", 3, [(618, -142), (632, -126), (646, -110), (660, -96), (672, -88)]),
    "gloam_path": ("path", 3, [(588, -219), (604, -214), (620, -210), (636, -208), (650, -207), (662, -206)]),
    "pond_path": ("path", 3, [(646, -281), (650, -277), (653, -274)]),
    "lodge_path": ("path", 3, ring_road([(10, 140), (10, 132), (10, 126)])),
    "horn_path": ("path", 3, ring_road([(16, 139), (16, 150), (16, 162), (16, 176)])      # round the crag's
                  + [(810, -379), (808, -384), (809, -388), (810, -391)]),                        # west foot, to the tip
    "camp_path": ("path", 3, ring_road([(84, 138), (84, 128), (84, 120), (86, 112)])),
    "resin_path": ("path", 3, ring_road([(164, 133), (165, 142), (166, 152), (170, 164), (174, 176)])
                   + [(785, -23), (785, -16)]),                     # on through the Sun Prow's arch to the tip
    "ledger_path": ("path", 3, ring_road([(256, 72), (254, 64), (254, 57)])),
    "stilt_path": ("path", 3, ring_road([(342, 66), (342, 76), (342, 84)])),
    "shrine2_path": ("path", 3, ring_road([(66, 66), (62, 58), (58, 52)])),
    "spring_path": ("path", 3, ring_road([(150, 28), (200, 24), (250, 22), (300, 22), (330, 24)])),
    "draft2_path": ("path", 3, [(697, -177), (704, -177), (711, -176)]),    # to the Heart Draft's vent
}
# The order land.py grades them in: side paths first, the strand road last (it wins where they meet)
ROAD_ORDER = ["spring_path", "shrine_path", "draft_path", "gloam_path", "pond_path", "lodge_path", "horn_path",
              "camp_path", "resin_path", "ledger_path", "stilt_path", "shrine2_path", "draft2_path",
              "summit_road", "blossom_road", "brine_road", "gloam_road", "sun_road", "crown_road", "frost_road",
              "vale_road"]
# the gate steps the road climbs in a built flight (the road's grade gives way there): name -> (road, phi)
# (the gates' ramps: GATE_STEPS)

# The bridges: name, kind, the two ends (x, z) of the deck on firm ground beyond the water or the gap
BRIDGES = [  # at: the middle of the crossing; axis: the way the road runs over it (x east-west, z north-south)
    dict(name="The Let-Down Bridge", kind="rope", road="frost_road", at=(876, -286), axis="z",
         a=BRIDGE_ENDS["gorge"][0], b=BRIDGE_ENDS["gorge"][1]),
    dict(name="Crown Bridge", road="crown_road", kind="timber", water="crown_river", at=(902, -199), axis="z"),
    dict(name="Petal Bridge", road="blossom_road", kind="stone", water="blossom_falls", at=(834, -196), axis="z"),
    dict(name="Shrine Footbridge", road="shrine_path", kind="timber", water="elderbrook", at=(580, -189), axis="z"),
    dict(name="Chimney Footbridge", road="gloam_path", kind="timber", water="elderbrook", at=(659, -207), axis="x"),
    dict(name="Spill Bridge", road="gloam_road", kind="stone", water="gloam_spill", at=(699, -212), axis="z"),
]
# Where a way crosses Brinefall's water it goes over on a mangrove boardwalk (ways.boardwalks: every stretch of road
# over water there that no bridge above takes): the swamp's own way of building.
BOARDWALK_FORESTS = ("brinefall",)

# ------------------------------------------------------------------------------------------------ people
# NPC stages: id -> where the NPC stands and the way it faces (yaw: 0 south, 90 west, 180 north, -90 east). The y
# comes from the built ground; the stage's free floor lies before the NPC.
CAST = {
    "forage_grove_guide": dict(name="Miss Canopy", at=(574, -200), yaw=180, who="the isle lesson (FO2)"),
    "board_clerk": dict(name="Pell Ardwin", at=(655, -276), yaw=90, who="the Lumber Board (FO3)"),
    "woodwright": dict(name="Tamsin Holt", at=(671, -317), yaw=-90, who="the Woodwright"),
    "canopy_clerk": dict(name="Hollis Frost (was the Canopy Clerk)", at=(785, -326), yaw=180, who="FO4 delivery"),
    "archivist": dict(name="Juniper Quell", at=(705, -193), yaw=0, who="the Forest Ledger, FO5 signature"),
    "heart_keeper": dict(name="Old Hazel, the Heartwarden", at=(774, -183), yaw=-90, who="FO7, the Old Heart"),
}
WAYSHRINE = (619, -147)                         # the Heart's sapling and the rite table (rituals.grove)
UPDRAFTS = [
    dict(id="sunscar_draft", name="Sunscar Draft", level=12, base=at(216, 150), top=at(206, 145)),
    dict(id="gloam_chimney", name="Gloam Chimney", level=20, base=(663.5, -199.5), top=at(266, 76)),   # on the
    # cleft's floor by the Chimney Footbridge (sites.py sets its vent there)
    dict(id="heart_draft", name="Heart Draft", level=30, base=at(239, 57), top=at(241, 28)),
]
# The Ember Lift stands against one sheer face that runs east-west (land.py squares the cliff there): the
# Sunscar road arrives from the south at its foot, the Gloamwood street leaves north from the top of the rim.
LIFT = dict(name="The Ember Lift", x=724, face_z=-109.0, base=(724.5, -104.5), top=(724.5, -112.5), reach=9)
# the endgame reserve (D6): sealed, nothing built inside; its door is the root-grown cave mouth below the summit
RESERVE = dict(name="Heartroot Hollow", box=(724, 150, -232, 790, 176, -176), door=at(258, 41))
# plots levelled before anything is built: (name, x, z, radius, ground y, strength)
PLATES = [
    ("landing", 563, -208, 9, 89, 1.0),
]

# ------------------------------------------------------------------------------------------------ names
# For the plan picture, the place plate and the habitat map. (name, x, z, radius)
DISTRICTS = [
    ("The Landing", 568, -208, 16),
    ("Elderwood Vale", 620, -220, 70),
    ("Frostpine Ridge", 790, -335, 60),
    ("Canopy Crown", 890, -205, 50),
    ("Sunscar Mesa", 780, -75, 60),
    ("Gloamwood Hollow", 705, -200, 40),
    ("Brinefall", 760, -275, 40),
    ("Blossom Shelf", 825, -215, 40),
    ("The Old Heart", 765, -205, 30),
]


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


def table(tab, v):
    """Linear interpolation in a (key, value) table (keys ascending); clamps at the ends."""
    if v <= tab[0][0]:
        return tab[0][1]
    for (a, ya), (b, yb) in zip(tab, tab[1:]):
        if v <= b:
            return ya + (yb - ya) * (v - a) / (b - a)
    return tab[-1][1]
