"""The Undercroft: the hub of the Deep.

The old intake vestibule of the crown's prison, at the foot of the stair behind the Deepgate. Nobody was brought
down here for a lifetime; now the delvers camp in it. Floor 1's masonry, but kept: swept, lit, lived in.

Plan (x east, z south; the stair comes down from the south, everything lies on one axis):

    stair hall      a stair three wide, as the Deepgate's, between stepped walls; at its top the dark arch and the
                    raised grille one came through (walking back up into it is the way home)
    vestibule       a round room under a dome at the stair's foot: the arrival. West of it the Keeper's bay with
                    the map table and the floors' chart, east the Scribe's bay with the records wall at its end
    nave            a short vaulted hall between two transverse arches: the waiting place round two fire
                    baskets. West the Reliquary Bench (the gear station), east the delvers' camp
    the Three Doors a cross hall at the nave's end, its north wall three arches between piers. On the axis the
                    Warden's Prison (deepslate and iron), left Frostbound (an arch of ice in pale stone, frost
                    and snow creeping out over the floor), right the Throne of Ashes (blackened stone, ember
                    bowls, soot and ash drifting out). All three are seen together from the nave.

The gates stand on the door marks and are the plugin's (it raises them); HUB_GATES=1 puts them into the props for
the pictures.

Marks as in docs/dungeons/CONTRACTS.md section 1b.
"""
import math
import os

import numpy as np
from scipy import ndimage

import core
import kit
from kit import F1, stair, slab

NAME = "The Undercroft"
ROOMS = {}


def room(fn):
    ROOMS[fn.__name__] = fn
    return fn


# the hub's own stone: the prison's tuff, but the kept kind (few broken bricks, a pale swept floor, a dark foot)
HUB = dict(F1)
HUB.update({
    "name": "undercroft",
    "wall": [("tuff_bricks", 7), ("polished_tuff", 0.9), ("tuff", 0.45), ("chiseled_tuff_bricks", 0.12)],
    "vault": [("tuff_bricks", 6), ("polished_tuff", 0.8), ("tuff", 0.6)],
    "floor": [("polished_tuff", 5), ("tuff_bricks", 2.4), ("tuff", 0.5)],
    "aisle": [("deepslate_tiles", 5), ("polished_deepslate", 1.4), ("cracked_deepslate_tiles", 0.35)],
    "courses": {1: "polished_deepslate"},
})

DOORS = {1: 29, 2: 18, 3: 40}            # floor -> the middle of its door on the north wall (x)
GATES = {1: "dgn_portcullis", 2: "dgn_gate_frost", 3: "dgn_gate_ember"}
# The plugin stands each door's gate on its mark (CONTRACTS 1b), so the gates are not in the props file. For the
# pictures (HUB_GATES=1) they are put in, shut, as a player finds them.
SHOW_GATES = os.environ.get("HUB_GATES", "") not in ("", "0")
LOOK = {
    1: {"ring": "polished_deepslate", "key": "chiseled_deepslate", "jamb": "polished_deepslate",
        "stair": "deepslate_brick",
        "wall": [("deepslate_bricks", 6), ("cracked_deepslate_bricks", 0.7), ("deepslate_tiles", 0.8)],
        "dark": [("deepslate_tiles", 3), ("cobbled_deepslate", 1)],
        "apron": [("deepslate_tiles", 5), ("cracked_deepslate_tiles", 1), ("polished_deepslate", 1)]},
    2: {"ring": "packed_ice", "key": "blue_ice", "jamb": "polished_diorite", "stair": "polished_diorite",
        "wall": [("calcite", 6), ("diorite", 1.2)],
        "dark": [("packed_ice", 3), ("blue_ice", 1.2), ("calcite", 1.2)],
        "apron": [("calcite", 4), ("polished_diorite", 2), ("snow_block", 2)]},
    3: {"ring": "polished_blackstone", "key": "gilded_blackstone", "jamb": "polished_blackstone",
        "stair": "polished_blackstone_brick",
        "wall": [("polished_blackstone_bricks", 6), ("cracked_polished_blackstone_bricks", 1.0), ("blackstone", 1.0)],
        "dark": [("blackstone", 3), ("smooth_basalt", 1.5)],
        "apron": [("smooth_basalt", 3), ("blackstone", 2), ("polished_blackstone", 1.6)]},
}
IN_PLANE = np.ones((3, 1, 3), bool)      # a cell's neighbours in an x-y plane (the grids are [y, z, x])


def creep(r, mask, cx, cz, rad, pairs, seed, power=1.25):
    """What a door breathes out over the stone round it (frost, soot): thick at the door, thinning to single
    stones, never a patch."""
    rng = np.random.RandomState(1000 + seed)
    d = np.hypot(r.X - cx, r.Z - cz) + np.maximum(r.Y - 4, 0) * 0.6
    p = np.clip(1.0 - d / rad, 0, 1) ** power
    kit.paint(r, mask & (rng.rand(*r.X.shape) < p), pairs, 1.6, seed)


def standing_lamp(r, x, z, level=15, scale=1.0, yaw=0.0):
    """The camp's lamp on its pole: the prop, its light in the cell of the flame, a barrier in its foot."""
    r.lamp("hub_lamp_stand", x + 0.5, 1, z + 0.5, yaw, level, scale, cell=(x, 3, z))
    r.block_prop(x, 1, z)
    r.block_prop(x, 2, z)


def solid(r, *cells):
    """Barriers in the cells a big prop fills, so nobody walks through a table."""
    for (x, z) in cells:
        r.block_prop(x, 1, z)


def pilaster(r, x, z, y1, y2):
    for y in range(y1, y2 + 1):
        r.set(x, y, z, "polished_deepslate" if y == y1 else "chiseled_tuff_bricks" if y == y2 else "polished_tuff")


def portal_air(r, cx):
    r.carve(kit.arch_opening(r, "z", cx - 3, cx + 3, 6, -2, spring=4))       # the recess (z 5..6)
    r.carve(r.box(cx - 2, 1, 1, cx + 2, 4, 4))                               # niche (z 4), mouth, dark passage


def portal(r, floor, cx, floor_m, wall_m, ceil_m):
    """One of the three doors, after the lining: a round arch of the floor's own stone in the hall's wall, the
    recess behind it lined in that stone, jambs and a lintel round the mouth, the passage beyond, an apron."""
    look = LOOK[floor]
    X, Y, Z = r.X, r.Y, r.Z
    by = np.abs(X - cx)
    kit.paint(r, (wall_m | ceil_m) & (by <= 5) & (Z <= 5) & (Y >= 1), look["wall"], 2.4, 50 + floor)
    kit.paint(r, (wall_m | ceil_m | floor_m) & (by <= 3) & (Z <= 3), look["dark"], 2.0, 60 + floor)
    kit.paint(r, floor_m & (by <= 3) & (Z >= 4) & (Z <= 6), look["apron"], 2.0, 70 + floor)
    opening = kit.arch_opening(r, "z", cx - 3, cx + 3, 6, -1, spring=4)
    ring = ndimage.binary_dilation(opening, structure=IN_PLANE) & ~opening & (Z == 6) & (Y >= 1)
    r.put(ring, look["ring"])
    r.set(cx, 8, 6, look["key"])
    for x in (cx - 3, cx + 3):                                       # jambs and lintel round the gate's niche
        for y in range(1, 5):
            r.set(x, y, 4, look["jamb"])
    for x in range(cx - 3, cx + 4):
        r.set(x, 5, 4, look["jamb"])
    kit.soften(r, r.box(cx - 3, 5, 5, cx + 3, 7, 6), look["stair"])
    r.mark("door_f%d" % floor, cx + 0.5, 1, 4.5, 180.0)
    if SHOW_GATES:
        r.prop(GATES[floor], cx + 0.5, 1, 4.5, 0.0, 5.0 / 3.0)


@room
def undercroft():
    r = core.Room("undercroft", 59, 20, depth=2, cls="HUB", title="The Undercroft")
    T = HUB
    X, Y, Z = r.X, r.Y, r.Z
    # ------------------------------------------------------------------------------------------------ air
    r.carve(kit.hall(r, 13, 7, 45, 18, spring=8, rise=5, axis="x"))                           # the Three Doors
    r.carve(kit.hall(r, 22, 19, 36, 33, spring=7, rise=6, axis="z", ribs=(19, 20, 30, 31)))   # the nave
    r.carve(kit.dome(r, 29, 39, 7.5, spring=6, rise=5))                                       # the vestibule
    r.carve(kit.hall(r, 26, 46, 32, 56, spring=11, rise=3, axis="z", ribs=(49, 53)))          # the stair hall
    r.carve(r.box(28, 9, 57, 30, 12, 57))                                                     # the dark behind
    for (x1, z1, x2, z2, wall_x, depth) in ((13, 21, 19, 29, 20, 2), (39, 21, 45, 29, 37, 2),     # bench, camp
                                           (13, 35, 19, 43, 20, 3), (39, 35, 45, 43, 36, 3)):    # Keeper, Scribe
        r.carve(kit.hall(r, x1, z1, x2, z2, spring=5, rise=3, axis="x"))
        mid = (z1 + z2) // 2
        r.carve(kit.arch_opening(r, "x", mid - 3, mid + 3, wall_x, depth, spring=3))
    for cx in DOORS.values():
        portal_air(r, cx)
    floor, wall, ceil = r.line(T)
    # ------------------------------------------------------------------------------------- the dressed stone
    nave = (Z >= 19) & (Z <= 33) & (X >= 21) & (X <= 37)
    kit.band(r, wall & nave, 7, "polished_tuff")
    kit.band(r, wall & (Z <= 18) & (Z >= 6), 8, "polished_tuff")
    kit.band(r, wall & (np.hypot(X - 29, Z - 39) < 9) & (Z > 33), 6, "polished_tuff")
    bays = (((X >= 12) & (X <= 20)) | ((X >= 38) & (X <= 46))) & (((Z >= 20) & (Z <= 30)) | ((Z >= 34) & (Z <= 44)))
    kit.dado(r, F1, wall & bays & ~nave, 1, 2)                       # the four bays: a dark foot, a course at the
    kit.band(r, wall & bays & ~nave, 5, "polished_tuff")             # springing, a rib over the middle
    for zc in (25, 39):
        kit.paint(r, (ceil | wall) & bays & (Z == zc) & (Y >= 5) & ((X <= 19) | (X >= 39)), T["rib"])
    kit.paint(r, (ceil | wall) & np.isin(Z, (49, 53)) & (X >= 25) & (X <= 33), T["rib"])      # the stair hall's ribs
    ribs = np.isin(Z, (19, 20, 30, 31)) & nave
    kit.paint(r, ribs & (ceil | wall) & (Y >= 1), T["rib"])
    kit.soften(r, ribs & (Y >= 4), "polished_deepslate")
    kit.soften(r, (Y >= 4) & (Z >= 7), "tuff_brick")                 # every vault's steps read as a curve
    # the floor: a dark way from the stair's foot to the Prison's door, branching before the three doors; a ring
    # under the dome
    lane = floor & (Y == 0) & (X >= 28) & (X <= 30) & (Z >= 7) & (Z <= 46)
    cross = floor & (Y == 0) & (Z >= 12) & (Z <= 13) & (X >= 17) & (X <= 41)
    twigs = floor & (Y == 0) & (Z >= 7) & (Z <= 12) & (((X >= 17) & (X <= 19)) | ((X >= 39) & (X <= 41)))
    kit.paint(r, lane | cross | twigs, T["aisle"], 3.0)
    kit.paint(r, floor & (Y == 0) & ((X == 27) | (X == 31)) & (Z >= 19) & (Z <= 33), "polished_deepslate")
    d = np.hypot(X - 29, Z - 39)
    kit.paint(r, floor & (Y == 0) & (d >= 5.0) & (d < 6.1), "polished_deepslate")
    kit.paint(r, floor & (Y == 0) & (d < 1.6), "chiseled_tuff_bricks")
    # frost creeping out of Floor 2's door, soot and ash out of Floor 3's
    hallface = wall & (Z >= 6) & (Z <= 8) & (Y <= 8)
    cx = DOORS[2]
    creep(r, floor & (Y == 0) & (Z >= 7), cx, 5.5, 9.0,
          [("calcite", 3), ("snow_block", 2.2), ("polished_diorite", 1.2), ("diorite", 1)], 82)
    creep(r, hallface, cx, 6.0, 8.0, [("calcite", 3), ("diorite", 1.2)], 84)
    rng = np.random.RandomState(85)
    for z in range(7, 14):
        for x in range(cx - 8, cx + 9):
            dd = math.hypot(x - cx, z - 5.5)
            if dd < 7.0 and r.is_air(x, 1, z) and not r.is_air(x, 0, z) and abs(x - cx) > 1:
                layers = int(round((1.0 - dd / 7.0) * 3.4 + rng.rand() * 1.6 - 0.9))
                if layers >= 1:
                    r.set(x, 1, z, "snow[layers=%d]" % min(3, layers))
    cx = DOORS[3]
    creep(r, floor & (Y == 0) & (Z >= 7), cx, 5.5, 9.0,
          [("smooth_basalt", 3), ("blackstone", 2), ("tuff", 1.2), ("polished_blackstone", 0.8)], 92)
    creep(r, hallface, cx, 6.0, 8.0,
          [("blackstone", 2.4), ("deepslate_bricks", 2), ("polished_blackstone_bricks", 1.6),
           ("cobbled_deepslate", 1)], 94)
    for fl, cx in DOORS.items():
        portal(r, fl, cx, floor, wall, ceil)
    for x in (13, 23, 24, 34, 35, 45):                                # the piers between the doors
        pilaster(r, x, 7, 1, 8)
    # ------------------------------------------------------------------------------------------- the stair
    kit.steps(r, 30, 1, 47, "south", 8, "polished_deepslate", width=3, fill="deepslate_bricks")
    for i in range(8):
        z, h = 47 + i, 1 + i
        for x in (26, 27, 31, 32):
            for y in range(1, h + 1):
                r.set(x, y, z, "deepslate_bricks")
            r.set(x, h + 1, z, "polished_deepslate" if x in (27, 31) else "polished_tuff")
    for z in (55, 56):
        for x in range(26, 33):
            for y in range(1, 8):
                r.set(x, y, z, "deepslate_bricks")
            r.set(x, 8, z, "polished_deepslate" if 28 <= x <= 30 else "polished_tuff")
    for x in (26, 27, 31, 32):                                        # the landing's parapet ends
        r.set(x, 9, 55, "polished_tuff")
    # the arch one came through: polished tuff with its keystone, as the Deepgate; black beyond; the grille raised
    for y in range(9, 14):
        for x in (27, 31):
            r.set(x, y, 57, "polished_tuff")
    for x in range(27, 32):
        r.set(x, 13, 57, "chiseled_tuff_bricks" if x == 29 else "polished_tuff")
    for x in (28, 29, 30):
        r.set(x, 8, 57, "deepslate_bricks")
        r.set(x, 9, 57, stair("polished_deepslate", "south"))
        for y in range(9, 13):
            r.set(x, y, 58, "black_concrete")
        r.set(x, 13, 58, "black_concrete")
        r.set(x, 12, 56, "iron_bars")
    r.mark("return_box", 28, 9, 56, 30, 12, 57)
    r.mark("arrival", 29.5, 1, 44.5, 180.0)
    # --------------------------------------------------------------------------------------------- light
    r.pendant("hub_chandelier", 29, 26, drop=2, scale=1.9, level=15)                 # the nave
    r.pendant("hub_chandelier", 29, 39, drop=1, scale=1.6, level=15)                 # the vestibule
    for x in (23, 35):                                                               # between the doors
        r.pendant("hub_chandelier", x, 13, drop=2, scale=1.5, level=15)
    for z in (20, 30):                                               # on the nave's piers
        r.on_wall("dgn_lamp_wall", 23, 3, z, "west", scale=1.3, level=15, dy=0.2, slide=-0.5 if z == 20 else 0.5)
        r.on_wall("dgn_lamp_wall", 35, 3, z, "east", scale=1.3, level=15, dy=0.2, slide=-0.5 if z == 20 else 0.5)
    for (x, z, side) in ((24, 34, "west"), (34, 34, "east"), (24, 44, "west"), (34, 44, "east")):
        r.on_wall("dgn_lamp_wall", x, 3, z, side, scale=1.3, level=15, dy=0.2)   # the vestibule's four
    for z in (48, 51, 54):                                           # up the stair
        y = 4 + (z - 47)
        r.on_wall("dgn_lamp_wall", 26, y, z, "west", scale=1.2, level=15)
        r.on_wall("dgn_lamp_wall", 32, y, z, "east", scale=1.2, level=15)
    r.on_wall("hub_banner_iron", 26, 9, 50, "west", scale=1.6)       # the stair hall: the Deepgate's cloth
    r.on_wall("hub_banner_iron", 32, 9, 50, "east", scale=1.6)
    r.pendant("hub_chandelier", 29, 51, drop=1, scale=1.3, level=15, y=6)
    for (x, side) in ((13, "west"), (45, "east")):                   # the cross hall's ends and its south wall
        r.on_wall("dgn_lamp_wall", x, 3, 13, side, scale=1.4, level=15, dy=0.2)
    for x in (16, 42):
        r.on_wall("dgn_lamp_wall", x, 3, 18, "south", scale=1.3, level=15, dy=0.2)
    # ------------------------------------------------------------------------------ the three doors' own things
    cx = DOORS[1]                                                    # the Warden's Prison
    r.on_wall("hub_sign_f1", cx, 5, 5, "north", scale=1.7, dy=0.25)
    r.on_wall("hub_banner_iron", 23, 5, 8, "north", scale=1.4, slide=0.5)
    r.on_wall("hub_banner_iron", 34, 5, 8, "north", scale=1.4, slide=0.5)
    r.on_wall("dgn_lamp_wall", cx - 4, 3, 7, "north", scale=1.3, level=15)
    r.on_wall("dgn_lamp_wall", cx + 4, 3, 7, "north", scale=1.3, level=15)
    r.on_wall("dgn_shackles", cx - 3, 1, 5, "west", scale=1.2)
    r.on_wall("dgn_shackles", cx + 3, 1, 5, "east", scale=1.2)
    r.pendant("dgn_chains_hang", cx - 2, 6, scale=1.3, yaw=20.0)
    r.pendant("dgn_chains_hang", cx + 2, 6, scale=1.3, yaw=200.0)
    r.on_wall("dgn_lamp_wall", cx, 3, 1, "north", scale=1.1, level=9)             # deep in the passage
    cx = DOORS[2]                                                    # Frostbound
    r.on_wall("hub_sign_f2", cx, 5, 5, "north", scale=1.7, dy=0.25)
    r.on_wall("hub_banner_frost", 13, 5, 8, "north", scale=1.4)
    r.on_wall("hub_ice_lantern", cx - 4, 3, 7, "north", scale=1.3, level=15)
    r.on_wall("hub_ice_lantern", cx + 4, 3, 7, "north", scale=1.3, level=15)
    r.on_wall("hub_ice_lantern", cx - 2, 2, 2, "west", scale=1.1, level=13)       # cold light behind the gate
    r.on_wall("hub_ice_lantern", cx + 2, 2, 2, "east", scale=1.1, level=13)
    for (x, z, s, yaw) in ((cx - 3, 6, 1.2, 0.0), (cx - 2, 6, 1.4, 90.0), (cx + 2, 6, 1.3, 180.0), (cx + 3, 6, 1.1, 270.0),
                           (cx - 3, 5, 1.0, 40.0), (cx + 3, 5, 1.2, 130.0), (cx - 2, 5, 0.9, 200.0)):
        r.pendant("hub_icicles", x, z, scale=s, yaw=yaw, chain=False)
    cx = DOORS[3]                                                    # the Throne of Ashes
    r.on_wall("hub_sign_f3", cx, 5, 5, "north", scale=1.7, dy=0.25)
    r.on_wall("hub_banner_ember", 45, 5, 8, "north", scale=1.4)
    for x in (cx - 4, cx + 4):
        r.set(x, 1, 8, "polished_blackstone")
        r.lamp("hub_ember_bowl", x + 0.5, 2, 8.5, 0.0, 15, 1.3, cell=(x, 3, 8))
    r.lamp("hub_ember_bowl", cx - 1.5, 1, 1.6, 0.0, 13, 1.1, cell=(cx - 2, 2, 1))    # the glow behind the gate
    r.lamp("hub_ember_bowl", cx + 2.5, 1, 1.6, 0.0, 13, 1.1, cell=(cx + 2, 2, 1))
    for (x, z, s, yaw) in ((cx - 2, 7, 1.3, 30.0), (cx + 3, 8, 1.5, 200.0), (cx + 1, 6, 1.1, 120.0), (cx - 5, 9, 1.0, 300.0),
                           (cx + 5, 10, 0.9, 80.0), (cx - 1, 9, 0.9, 160.0)):
        r.stand("hub_ash_heap", x, z, yaw=yaw, scale=s)
    # ----------------------------------------------------------------------------------- the Keeper's bay (west)
    # Robb 2026-12-18: "den keeper of the deep etwas nicer platzieren und inszenieren". He stands on the bay's axis,
    # in line with the way in from the vestibule, on a dais of the aisle's stone in his own light: the chart
    # of the floors behind him, the Watch's cloth either side, two candles at the dais' front; his map table beside him.
    for x in range(14, 17):
        for z in range(38, 41):
            r.set(x, 1, z, "polished_deepslate")
    for z in range(38, 41):                                          # the step up to it
        r.set(17, 1, z, "polished_deepslate_slab[type=bottom,waterlogged=false]")
    r.mark("keeper", 15.5, 2, 39.5, 270.0)
    r.on_wall("hub_chart", 13, 3, 39, "west", scale=1.7)
    r.on_wall("hub_banner_iron", 13, 3, 37, "west", scale=1.25, dy=0.3)
    r.on_wall("hub_banner_iron", 13, 3, 41, "west", scale=1.25, dy=0.3)
    r.lamp("dgn_candles", 16.7, 2, 38.25, 30.0, 11, 0.95, cell=(16, 3, 38))
    r.lamp("dgn_candles", 16.7, 2, 40.75, 200.0, 11, 0.95, cell=(16, 3, 40))
    r.glow(15, 5, 39, level=12)                                      # his own light, from above
    r.on_wall("dgn_lamp_wall", 13, 4, 36, "west", scale=1.2, level=15)
    r.on_wall("dgn_lamp_wall", 13, 4, 42, "west", scale=1.2, level=15)
    r.lamp("hub_map_table", 16.0, 1, 36.75, 0.0, 13, 1.5, cell=(17, 2, 36))
    solid(r, (15, 36), (16, 36), (17, 36))
    r.on_wall("dgn_keyboard", 16, 3, 35, "north", scale=1.4, dy=0.2)
    r.on_wall("hub_shelf", 15, 2, 43, "south", scale=1.4, dy=0.4)
    r.on_wall("dgn_notice", 18, 2, 43, "south", scale=1.3, dy=0.2)
    r.stand("hub_rug", 18, 39, yaw=90.0, scale=1.2, dz=0.0)
    r.stand("dgn_stool", 18, 37, yaw=40.0, scale=1.15)
    r.stand("dgn_crates", 13, 43, yaw=15.0, scale=1.25)
    r.stand("dgn_casks", 13, 41, yaw=70.0, scale=1.1, dz=0.3)
    solid(r, (13, 43), (13, 41))
    standing_lamp(r, 19, 35, scale=1.15)
    r.stand("hub_packs", 19, 43, yaw=200.0, scale=1.15)
    # ----------------------------------------------------------------------------------- the Scribe's bay (east)
    r.mark("scribe", 44.5, 1, 39.5, 90.0)
    r.mark("records_wall", 46.0, 5.0, 39.5, 90.0)
    for z in range(35, 44):                                          # the wall the records stand on: one clean stone
        for y in range(2, 8):
            if r.is_air(46, y, z):
                continue
            inside = 36 <= z <= 42 and 3 <= y <= 6
            r.set(46, y, z, "polished_tuff" if inside else "polished_deepslate")
    r.on_wall("dgn_lamp_wall", 45, 4, 35, "east", scale=1.2, level=15)
    r.on_wall("dgn_lamp_wall", 45, 4, 43, "east", scale=1.2, level=15)
    r.stand("dgn_desk", 44, 41, yaw=90.0, scale=1.3)
    solid(r, (44, 41))
    r.lamp("dgn_candles", 45.4, 1, 37.5, 30.0, 12, 1.1, cell=(45, 2, 37))
    r.on_wall("hub_bookcase", 41, 1, 35, "north", scale=1.3)
    r.on_wall("hub_bookcase", 43, 1, 35, "north", scale=1.3, slide=-0.6)
    solid(r, (41, 35), (42, 35))
    r.on_wall("hub_bookcase", 44, 1, 43, "south", scale=1.3)
    solid(r, (44, 43))
    r.on_wall("hub_chart", 41, 2, 43, "south", scale=1.4, dy=0.6, slide=0.3)
    r.stand("hub_rug", 42, 39, yaw=90.0, scale=1.2)
    r.stand("dgn_bench", 41, 42, yaw=180.0, scale=1.15, dx=0.3, dz=0.25)
    r.stand("dgn_crates", 39, 43, yaw=100.0, scale=1.15)
    solid(r, (39, 43))
    standing_lamp(r, 39, 35, scale=1.15)
    # ------------------------------------------------------------------- the Reliquary Bench (west of the nave)
    r.mark("station", 15.5, 1, 25.5, 270.0)
    r.lamp("hub_forge_bench", 13.72, 1, 25.5, 270.0, 12, 1.7, cell=(13, 3, 25))
    solid(r, (13, 24), (13, 25), (13, 26), (14, 24), (14, 25), (14, 26))
    r.on_wall("dgn_lamp_wall", 13, 4, 22, "west", scale=1.2, level=15)
    r.on_wall("dgn_lamp_wall", 13, 4, 28, "west", scale=1.2, level=15)
    for z in (24, 25, 26):                                           # the hood over the bench, and its cheeks
        r.set(13, 4, z, stair("polished_deepslate", "west", top=True))
        for y in range(5, 12):
            if r.is_air(13, y, z):
                r.set(13, y, z, "deepslate_bricks" if y > 5 else "polished_deepslate")
        if r.is_air(14, 5, z):
            r.set(14, 5, z, stair("deepslate_brick", "west", top=True))
    for z in (23, 27):
        for y in range(1, 5):
            r.set(13, y, z, "polished_deepslate" if y in (1, 4) else "deepslate_bricks")
    r.on_wall("hub_toolrack", 16, 2, 21, "north", scale=1.5, dy=0.5)
    r.on_wall("hub_shelf", 18, 2, 21, "north", scale=1.4, dy=0.4)
    r.on_wall("hub_banner_iron", 14, 5, 21, "north", scale=1.3)
    r.on_wall("hub_banner_iron", 14, 5, 29, "south", scale=1.3)
    r.prop("dgn_casket", 16.6, 1, 28.7, 160.0, 1.2)
    r.prop("dgn_casket_lid", 16.6, 1, 28.7, 160.0, 1.2)
    r.stand("hub_anvil", 17, 23, yaw=20.0, scale=1.4)
    solid(r, (17, 23))
    r.lamp("dgn_brazier", 13.6, 1, 21.6, 0.0, 15, 1.3, cell=(13, 2, 21))
    solid(r, (13, 21))
    r.stand("dgn_bucket", 15, 21, yaw=60.0, scale=1.1, dz=0.1)
    r.prop("dgn_reliquary", 15.0, 1, 28.7, 180.0, 1.25)               # one of the Deep's caskets, waiting to be opened
    r.prop("dgn_reliquary_lid", 15.0, 1, 28.7, 180.0, 1.25)
    solid(r, (14, 28), (15, 28))
    r.stand("hub_grindstone", 18, 27, yaw=250.0, scale=1.3)
    solid(r, (18, 27))
    r.stand("dgn_casks", 13, 29, yaw=10.0, scale=1.15, dz=-0.1)
    r.stand("dgn_crates", 19, 29, yaw=200.0, scale=1.2)
    r.stand("dgn_sacks", 17, 29, yaw=160.0, scale=1.1)
    solid(r, (13, 29), (19, 29))
    standing_lamp(r, 19, 21, scale=1.15)
    # ---------------------------------------------------------------------------- the delvers' camp (east of it)
    r.stand("hub_rug", 40, 25, yaw=90.0, scale=1.2, dx=0.5)
    for (z, yaw) in ((22, 182.0), (25, 176.0), (28, 190.0)):
        r.stand("hub_bedroll", 44, z, yaw=yaw, scale=1.5, dx=-0.3, dz=0.1)
    r.on_wall("dgn_lamp_wall", 45, 4, 23, "east", scale=1.2, level=15, slide=0.5)
    r.on_wall("dgn_lamp_wall", 45, 4, 26, "east", scale=1.2, level=15, slide=0.5)
    r.stand("hub_packs", 42, 23, yaw=100.0, scale=1.2, dz=0.6)
    r.stand("hub_packs", 42, 26, yaw=250.0, scale=1.1, dz=0.7)
    r.stand("hub_weapon_stand", 41, 21, yaw=0.0, scale=1.3, dx=0.5)
    solid(r, (41, 21), (42, 21))
    r.stand("dgn_casks", 44, 20 + 1, yaw=40.0, scale=1.0, dx=0.4, dz=-0.2)
    r.stand("dgn_table", 40, 28, yaw=0.0, scale=1.3, dx=0.4, dz=0.2)
    solid(r, (40, 28), (41, 28))
    r.stand("dgn_stool", 39, 27, yaw=70.0, scale=1.15, dz=-0.3)
    r.stand("dgn_stool", 41, 27, yaw=20.0, scale=1.15, dz=-0.4)
    r.stand("dgn_stool", 42, 28, yaw=120.0, scale=1.15, dx=0.3)
    standing_lamp(r, 39, 21, scale=1.15)
    # ------------------------------------------------------------------------------- the nave: the waiting place
    r.mark("gather", 29.5, 1, 25.5)
    for x in (25, 33):
        r.lamp("dgn_brazier", x + 0.5, 1, 25.5, 0.0, 15, 1.5, cell=(x, 2, 25))
        solid(r, (x, 25))
    r.stand("dgn_bench", 25, 23, yaw=0.0, scale=1.15, dz=0.2)
    r.stand("dgn_bench", 25, 27, yaw=180.0, scale=1.15, dz=-0.2)
    r.stand("dgn_bench", 23, 25, yaw=90.0, scale=1.15)
    r.stand("dgn_bench", 33, 23, yaw=8.0, scale=1.15, dz=0.2)
    r.stand("dgn_crates", 35, 27, yaw=30.0, scale=1.2)
    r.stand("dgn_casks", 33, 27, yaw=120.0, scale=1.1, dz=0.2)
    solid(r, (35, 27), (33, 27))
    r.stand("hub_packs", 35, 24, yaw=250.0, scale=1.0)
    r.on_wall("dgn_notice", 36, 2, 21, "east", scale=1.4, dy=0.4)                 # the delvers' rules
    r.on_wall("hub_banner_iron", 25, 5, 45, "south", scale=1.3)                   # beside the stair's foot
    r.on_wall("hub_banner_iron", 33, 5, 45, "south", scale=1.3)
    r.stand("dgn_crates", 24, 43, yaw=40.0, scale=1.1)
    solid(r, (24, 43))
    standing_lamp(r, 25, 33, scale=1.3)                              # where the vestibule opens to the nave
    standing_lamp(r, 33, 33, scale=1.3)
    r.views = [
        ((29.5, 2.62, 45.2), (29.5, 4.2, 6.0)),          # 0 arriving
        ((29.5, 10.62, 55.5), (29.5, 3.0, 34.0)),        # 1 from the top of the stair
        ((29.5, 3.0, 31.0), (29.5, 4.6, 6.0)),           # 2 the three doors down the nave
        ((29.5, 2.62, 17.8), (29.5, 4.4, 5.0)),          # 3 before the three doors
        ((21.5, 2.62, 14.5), (18.5, 4.0, 5.0)),          # 4 Frostbound's door
        ((37.5, 2.62, 14.5), (40.5, 4.0, 5.0)),          # 5 the Throne's door
        ((29.5, 2.62, 13.5), (29.5, 4.2, 5.0)),          # 6 the Prison's door
        ((14.5, 2.62, 16.5), (36.0, 4.4, 6.0)),          # 7 along the three doors
        ((22.5, 2.62, 39.5), (13.0, 2.6, 39.0)),         # 8 the Keeper's bay
        ((36.5, 2.62, 39.5), (46.0, 3.4, 39.5)),         # 9 the Scribe and the records wall
        ((22.5, 2.62, 25.5), (13.0, 2.3, 25.5)),         # 10 the Reliquary Bench
        ((36.5, 2.62, 25.5), (45.0, 1.9, 25.5)),         # 11 the camp
        ((29.5, 2.62, 17.0), (29.5, 3.4, 44.0)),         # 12 back down the nave to the stair
    ]
    return r.finish()
