"""Floor 2, Frostbound: the rooms.

The garrison's keep at the island's underside, where the anchor chains were made fast. When the chains were cut
the cold of the open sky came in through every wall the wrench had broken. The watch froze at its posts. Nobody
relieved it, so it never stood down: the Marshal still holds the keep, and the chamber where the last chain
hangs.

Look: tall and narrow. Pointed vaults of grey stone brick on pale diorite ribs, lancets and blind arcades,
deepslate only in the footings. Then the cold: ice grown through the masonry where water ran, drift snow under
every breach, the white of the sky behind the breaches, frozen men where they stood. Cold blue light from the
keep's lanterns and from braziers the frost lit. Bigger and colder than the prison at first sight.

The kit is f2_kit.py (theme F2 and the cold as functions), the props are dungeon_props_f2.py (dgn2_*).
The floor's whole room list is PLAN below; the rooms not in this file are in f2_small, f2_medium, f2_large.
"""
import math

import numpy as np

import core
import kit
import f2_kit as fk
from f2_kit import F2
from kit import stair, slab

NAME = "Frostbound"
PAR_SECONDS = 960
ROOMS = {}

# The floor's eighteen rooms: (id, class, size, title, module, section of the keep, what the cold did there).
# The four marked "floor2" stand in this file and set the bar; the rest are split so three hands do not meet:
# f2_small holds the SMALL rooms and the exit, f2_medium the MEDIUM rooms and the Marshal's hall, f2_large the
# LARGE rooms, the HUGE one and the boss arena. The keep is read from the gate inward and down to the chain:
# outer ward -> inner keep -> the anchor works -> the Marshal -> the Anchor Chamber -> the Treasury.
PLAN = (
    ("f2_frozen_gate", "LOBBY", 31, "The Frozen Gate", "floor2",
     "Gatehouse: bridgehead, gate passage under the winch chamber, gate hall with the watch in its niches.",
     "The portcullis is wound up and frozen in its slot; two sentries still flank it; the east wall is open "
     "to the sky."),
    ("f2_watch_post", "SMALL", 25, "Watch Post", "floor2",
     "Outer ward: an eight-sided guard chamber under a cross vault, a firing gallery with lancets.",
     "The fire went out. Two of the watch sit by it, a third never left his window; the drift comes in by "
     "the east haunch."),
    ("f2_armoury", "SMALL", 25, "Armoury", "f2_small",
     "Inner keep: a tall narrow store, racks in two tiers, a gallery of shields reached by a stair, the grindstone.",
     "Ice came up through the floor drain and stands in spikes between the racks; the armourer is at his "
     "wheel, mid-turn."),
    ("f2_horn_tower", "SMALL", 25, "The Horn Tower", "f2_small",
     "Outer ward: the foot of a round stair tower, the stair winding up the wall to the signal loft.",
     "The roof is gone: the shaft is white with sky and a cone of snow lies under it. The signaller has the "
     "horn at his lips."),
    ("f2_cold_store", "SMALL", 25, "Cold Store", "f2_small",
     "Inner keep: the larder cut into the rock, the one low room of the floor: squat ribs, casks, hooks, a well.",
     "The well overflowed and froze: the floor is one sheet of ice (a fight on glass), the casks burst by "
     "their own ice."),
    ("f2_postern", "SMALL", 25, "The Postern", "f2_small",
     "Outer ward: the sally port, a dog-leg passage down to a small iron gate in the outer wall, a guard room off it.",
     "The gate stands open on the white; the drift has walked in up the stair and the men sent to shut it are in it."),
    ("f2_barracks", "MEDIUM", 31, "Barracks", "floor2",
     "Outer ward: the long dormitory, double bunks in arcaded bays, mess tables in the nave, arms racked at the ends.",
     "The alarm came at night, then the east wall went: half the room is under the drift, bunks and sleepers with it."),
    ("f2_drill_yard", "MEDIUM", 31, "Drill Yard", "f2_medium",
     "Inner keep: the covered yard, a sand floor between two arcades, pells and targets, the sergeant's stand.",
     "The vault fell in along the ridge: a snowfield under a white slot, the recruits still in their two lines."),
    ("f2_wall_walk", "MEDIUM", 31, "The Wall Walk", "f2_medium",
     "Outer ward: a stretch of the curtain wall in section: casemates below, the covered walk above, stairs "
     "at both ends.",
     "The outer face is torn off for half its length: the walk hangs over the white, bridged by ice where "
     "the floor went."),
    ("f2_kitchens", "MEDIUM", 31, "The Kitchens", "f2_medium",
     "Inner keep: two great hearths under hoods, the long preparing tables, the scullery and its cistern pipe.",
     "The pipe burst over the hearths and put them out for good: both chimneys are pillars of ice, the cooks "
     "under them."),
    ("f2_chain_gallery", "MEDIUM", 31, "Chain Gallery", "f2_medium",
     "Anchor works: the gallery one of the anchor chains ran through, wall to wall, on stone saddles (links "
     "of blocks).",
     "The chain went slack when it was cut and lies across the floor, sheathed in ice; its exit hole is a breach now."),
    ("f2_ice_bridge", "LARGE", 41, "The Ice Bridge", "floor2",
     "Anchor works: the rift the keep straddles, under one great vault; a stone bridge, a terrace, the river below.",
     "The south span fell; the cistern's water froze across the gap and made it again. Snow fills one end of "
     "the rift."),
    ("f2_muster_hall", "LARGE", 41, "The Muster Hall", "f2_large",
     "Inner keep: the hall the garrison formed up in, galleries down both sides, the colours at the far end.",
     "They formed up at the alarm and were not dismissed: ranks of frozen men across the floor, the roof "
     "open over them."),
    ("f2_frozen_falls", "LARGE", 41, "The Frozen Falls", "f2_large",
     "Anchor works: the keep's water stair, three tiers of basins stepping down the rock, walks and sluices "
     "beside them.",
     "Every fall froze as it fell: the tiers are joined by ramps of ice now, the sluice-keepers caught at "
     "their wheels."),
    ("f2_windlass", "HUGE", 51, "The Windlass", "f2_large",
     "Anchor works: the round capstan hall, the great capstan in the middle, the chain well under it, galleries above.",
     "The cut chain's whip tore a quarter of the hall out: sky, a drift the height of the gallery, the "
     "capstan crew at the bars."),
    ("f2_marshals_hall", "WARDEN", 41, "The Marshal's Hall", "f2_medium",
     "Inner keep: the Marshal's hall of command, a nave to a dais, the map table, his officers' stalls, the "
     "keep's colours.",
     "He held his last council here and has not closed it: the officers sit frozen at the table, and he "
     "still commands."),
    ("f2_anchor_chamber", "BOSS", 71, "The Anchor Chamber", "f2_large",
     "The keep's heart: the anchorage, a block of masonry in a frozen lake, the last chain rising from it "
     "through the roof.",
     "The roof round the chain is open to the sky; the Marshal fights for the last chain, and the arena "
     "breaks with it."),
    ("f2_treasury", "EXIT", 25, "The Treasury", "f2_small",
     "Under the anchorage: the garrison's strongroom, pay chests in barred bays, the reliquary in the middle.",
     "Untouched: nobody was left to pay. Frost on every coin, the door frozen ajar, quiet after the chamber above."),
)

# What run.FLOORS[2] should hold (run.py is not this file's): a run of eight rooms on the spine with two branches.
# Unused doors are frozen shut: a wall of packed ice behind the shut door's prop.
FLOOR = {"gap": 9, "spine": [("SMALL", "MEDIUM"), ("MEDIUM", "LARGE"), ("MEDIUM", "LARGE"), ("LARGE", "HUGE")],
         "branches": 2, "branch": ("SMALL",), "seal": "packed_ice", "door": "dgn2_door", "gate": "dgn2_gate"}


def room(fn):
    ROOMS[fn.__name__] = fn
    return fn


# ---------------------------------------------------------------------------------------------------- LOBBY
@room
def f2_frozen_gate():
    """The Frozen Gate: the keep's gatehouse. The party stands on the bridgehead with the outer gate frozen shut
    behind it; ahead, between two sentries who never left their posts, the gate passage with its portcullis wound
    up and frozen in the slot; beyond, the gate hall under a tall pointed vault, the watch in its niches, the
    east wall broken open to the sky. Over the passage the winch chamber looks down into the hall."""
    r = fk.new("f2_frozen_gate", 31, 22, depth=2, cls="LOBBY", title="The Frozen Gate")
    S, c = r.S, r.c
    X, Y, Z = r.X, r.Y, r.Z
    ribs = (18, 24)
    # --- air
    r.carve(kit.hall(r, 9, 3, 21, 7, spring=7, rise=6, axis="z", pointed=True))          # the bridgehead
    r.carve(fk.pointed(r, "z", 12, 18, 2, 1, spring=6, rise=4))                          # the outer gate's arch
    r.carve(fk.pointed(r, "z", 12, 18, 8, 4, spring=5, rise=4))                          # the gate passage
    r.carve(r.box(12, 6, 10, 18, 10, 10))                                                # the portcullis slot
    r.carve(r.box(10, 11, 8, 20, 14, 10))                                                # the winch chamber
    r.carve(fk.arcade(r, "z", (10, 14, 18), 3, 11, 1, spring=12, rise=2, y0=11))         # and its arches
    r.carve(kit.hall(r, 8, 12, 22, 28, spring=9, rise=8, axis="z", pointed=True, ribs=ribs))   # the gate hall
    for (z1, z2) in ((14, 16), (20, 22), (25, 27)):
        r.carve(fk.pointed(r, "x", z1, z2, 7, -2, spring=5, rise=3))                     # the west niches
    for (z1, z2) in ((20, 22), (25, 27)):
        r.carve(fk.pointed(r, "x", z1, z2, 23, 2, spring=5, rise=3))
    r.carve(fk.pointed(r, "x", 13, 17, 28, -6, spring=4, rise=3))                        # the way to the east door
    r.door("MAXX")
    r.door("MAXZ")
    floor, wall, ceil = r.line(F2)
    fk.frame(r)
    kit.dado(r, F2, wall & (Y >= 1), 1, 1)
    kit.band(r, wall & (Z >= 12), 9, F2["band"])
    kit.band(r, wall & (Z <= 7), 7, F2["band"])
    fk.ribs(r, wall & (X >= 7) & (X <= 23), ceil, ribs)
    fk.ridge(r, ceil & (Z >= 12) & (Y >= 15))
    ring = (wall | ceil) & np.isin(Z, (7, 8, 11, 12)) & (X >= 11) & (X <= 19) & (Y <= 10) & (Y >= 1)
    kit.paint(r, ring & ((Z == 8) | (Z == 11)), F2["rib"])                               # the passage's arch rings
    kit.paint(r, floor & (Y == 0) & (X >= 13) & (X <= 17), F2["aisle"], 4.0)
    # --- the outer gate: ice in the arch, the day standing in it
    back = (Z == 1) & (X >= 12) & (X <= 18) & (Y >= 1) & (Y <= 10) & (r.sub != 0) & ~r.air
    r.sub[back] = core.pick(r.w, [("blue_ice", 1.5), ("packed_ice", 4), ("snow_block", 0.8)], r.noise(1.6, 5))[back]
    for (x, y) in ((13, 2), (15, 6), (17, 3)):
        r.glow(x, y, 2, 15)
    # --- the winch chamber over the passage: a breast wall in its arches
    for x in range(10, 21):
        if r.is_air(x, 11, 11):
            r.set(x, 11, 11, "stone_brick_wall" if x % 4 != 0 else "stone_bricks")
    # --- the dais the Marshal's herald speaks from
    for x in range(13, 18):
        for z in (25, 26):
            r.set(x, 1, z, F2["trim"] if x in (13, 17) else "smooth_stone")
        r.set(x, 1, 24, stair("stone_brick", "south"))
        r.set(x, 1, 27, stair("stone_brick", "north"))
    for x in (13, 15, 17):                                       # three lancets over the inner door
        fk.lancet(r, x, 8, 28, "south", height=6 if x == 15 else 5, width=1, light=15)
    for z in (15, 21):                                           # a slit behind each sentry: he stands against the day
        fk.lancet(r, 6, 2, z, "west", height=5, width=1, light=15)
    fk.lancet(r, 24, 2, 26, "east", height=5, width=1, light=15)
    for z in (4, 6):
        fk.lancet(r, 9, 3, z, "west", height=5, width=1, light=14)
        fk.lancet(r, 21, 3, z, "east", height=5, width=1, light=14)
    # --- the cold
    fk.breach(r, 25.2, 6.0, 21.0, rad=(2.4, 3.2, 2.6), out=(1, 0.25, 0), light=15, seed=1, deep=2.2)
    fk.sheathe(r, wall | ceil, [(24, 3, 23, 2.6, 2.0), (6, 5, 26, 3.0, 2.4), (22, 12, 13, 3.0, 2.0)], seed=3)
    fk.icefall(r, 7, 26, "west", top=6, half=1, seed=4)
    fk.frost(r, wall | ceil, [(25, 8, 21, 8.0), (15, 6, 2, 7.5), (6, 6, 26, 5.0)], amount=0.62)
    fk.frost(r, ceil & (Y > 12), amount=0.45, seed=57, snow=False)
    fk.drift(r, 22.6, 20.6, 5.4, 3.6, seed=2, lean=(1.0, 0.0),
             keep_out=lambda x, z: z >= 24 and (x <= 19 or x >= 23))
    fk.drift(r, 20.4, 3.8, 3.6, 2.0, seed=6, lean=(1.0, -1.0))
    fk.drift(r, 9.6, 4.2, 2.8, 1.2, seed=7, lean=(-1.0, -1.0))
    fk.pool(r, 11.0, 21.5, 2.6, 2.2)
    fk.dust(r, ((13, 4), (17, 6), (14, 9), (17, 10), (16, 14), (19, 16), (19, 23)))
    fk.fang(r, 20, 20, 2, scale=1.2)
    fk.fang(r, 21, 23, 1, scale=1.0)
    fk.fang(r, 10, 5, 1, scale=0.9)
    fk.fringe(r, ((12, 12), (15, 12), (18, 12)), y=11, scale=1.0, along="x")
    # --- the gate itself: wound up, frozen in its slot
    r.hang("dgn2_gate_raised", 15.5, 10.2, 10.5, scale=7.0 / 3.0)
    r.stand("dgn2_frozen_guard", 10, 7, yaw=180.0, scale=1.25, dz=-0.1)
    r.stand("dgn2_frozen_guard", 20, 7, yaw=180.0, scale=1.25, dz=-0.1)
    r.stand("dgn2_winch", 15, 9, y=11, yaw=180.0, scale=1.5)
    r.stand("dgn2_frozen_sit", 18, 9, y=11, yaw=250.0, scale=1.1)
    # --- the watch in its niches
    r.stand("dgn2_frozen_guard", 6, 15, yaw=90.0, scale=1.2, dx=0.2)
    r.stand("dgn2_frozen_guard", 6, 21, yaw=90.0, scale=1.2, dx=0.2)
    r.stand("dgn2_frozen_guard", 24, 26, yaw=270.0, scale=1.2, dx=-0.2)
    fk.on_snow(r, "dgn2_snowed_man", 20, 22, yaw=240.0, scale=1.25)
    fk.on_snow(r, "dgn2_frozen_guard", 22, 19, sink=0.5, yaw=290.0, scale=1.15)
    # --- light
    for z in (15, 21):                                           # lanterns on long chains from the ridge
        r.pendant("dgn2_lamp_hang", c, z, drop=10, scale=2.2, level=15)
    r.pendant("dgn2_lamp_hang", c, 5, drop=6, scale=1.9, level=15)
    for z in ribs:
        r.on_wall("dgn2_lamp_wall", 9, 2, z, "west", scale=1.3, level=15, dy=0.5)
        r.on_wall("dgn2_lamp_wall", 21, 2, z, "east", scale=1.3, level=15, dy=0.5)
    for (x, z, yaw) in ((11.5, 7.5, 0.0), (19.5, 7.5, 40.0), (12.5, 25.5, 20.0), (18.5, 25.5, 60.0), (10.5, 19.5, 10.0),
                        (20.5, 27.5, 50.0), (13.5, 13.5, 30.0), (17.5, 13.5, 80.0)):
        r.lamp("dgn2_brazier_cold", x, 1, z, yaw, 15, 1.2)
    r.on_wall("dgn2_lamp_wall", 12, 12, 8, "north", scale=1.1, level=14)
    r.on_wall("dgn2_lamp_wall", 26, 2, 13, "north", scale=1.0, level=15, dy=0.4)
    # --- the keep's colours and gear
    for z in (13, 19, 23):
        r.on_wall("dgn2_banner", 8, 6, z, "west", scale=1.6)
    for z in (19, 23):
        r.on_wall("dgn2_banner", 22, 6, z, "east", scale=1.6)
    r.on_wall("dgn2_shields", 13, 3, 28, "south", scale=1.3, slide=-2.5)
    r.on_wall("dgn2_shields", 17, 3, 28, "south", scale=1.3, slide=2.5)
    r.on_wall("dgn2_rack_arms", 10, 1, 12, "north", scale=1.1)
    r.stand("dgn2_spear_stand", 20, 13, yaw=30.0, scale=1.1)
    r.stand("dgn2_crates_frost", 9, 27, yaw=120.0, scale=1.3)
    r.stand("dgn2_brazier_dead", 16, 20, yaw=10.0, scale=1.1)
    r.stand("dgn2_bench", 9, 17, yaw=90.0, scale=1.1)
    r.stand("dgn2_ice_spikes", 10, 24, yaw=70.0, scale=1.0)
    r.stand("dgn2_ice_spikes", 12, 22, yaw=10.0, scale=0.7)
    r.mark("spawn", 15.5, 1, 5.5, 0.0)
    r.mark("warden", 15.5, 2, 25.5, 180.0)
    r.views = [((15.5, 2.7, 4.0), (15.5, 6, 20)), ((15.5, 2.7, 13.5), (15.5, 8, 28)), ((10.5, 2.7, 27.0), (20, 8, 12)),
               ((20.5, 3.7, 24.5), (13, 9, 11))]
    return r.finish()


# ---------------------------------------------------------------------------------------------------- MEDIUM
@room
def f2_barracks():
    """Barracks: the long dormitory of the east watch under a pointed vault, double bunks in arcaded bays down
    both walls, the mess tables in the nave. The alarm came at night. Then the east wall went: the drift lies
    over half the room, bunks and sleepers under it, and the weapons are still in their racks."""
    r = fk.new("f2_barracks", 31, 19, depth=2, cls="MEDIUM", title="Barracks")
    S, c = r.S, r.c
    X, Y, Z = r.X, r.Y, r.Z
    ribs = (7, 12, 18, 23)
    bays = ((3, 6), (8, 11), (19, 22), (24, 27))
    # --- air
    r.carve(kit.hall(r, 8, 3, 22, 27, spring=8, rise=7, axis="z", pointed=True, ribs=ribs))
    for (z1, z2) in bays:
        r.carve(fk.pointed(r, "x", z1, z2, 7, -2, spring=4, rise=3))
        r.carve(fk.pointed(r, "x", z1, z2, 23, 2, spring=4, rise=3))
    r.carve(fk.pointed(r, "x", 13, 17, 2, 6, spring=4, rise=3))
    r.carve(fk.pointed(r, "x", 13, 17, 28, -6, spring=4, rise=3))
    r.door("MINZ", deep=3)
    r.door("MAXZ", deep=3)
    r.door("MINX")
    r.door("MAXX")
    floor, wall, ceil = r.line(F2)
    fk.frame(r)
    kit.dado(r, F2, wall, 1, 1)
    kit.band(r, wall & (X >= 7) & (X <= 23), 8, F2["band"])
    fk.ribs(r, wall & (X >= 7) & (X <= 23), ceil, ribs)
    fk.ridge(r, ceil & (Y >= 13))
    kit.paint(r, floor & (Y == 0) & (X >= 13) & (X <= 17), F2["aisle"], 4.0)
    for x in (13, 15, 17):                                       # lancets over both end doors
        fk.lancet(r, x, 7, 3, "north", height=6 if x == 15 else 5, width=1, light=15)
        fk.lancet(r, x, 7, 27, "south", height=6 if x == 15 else 5, width=1, light=15)
    for (z1, z2) in bays:                                        # a slit between the bunks of every bay
        fk.lancet(r, 6, 3, z1 + 1, "west", height=4, width=1, light=14)
    for (z1, z2) in bays[:2]:
        fk.lancet(r, 24, 3, z1 + 2, "east", height=4, width=1, light=14)
    # --- the cold: the east wall broken out over two bays, the drift across half the floor
    fk.breach(r, 24.6, 7.5, 21.0, rad=(3.0, 3.4, 3.8), out=(1, 0.3, 0), light=15, seed=1, deep=2.4)
    fk.breach(r, 23.4, 11.5, 25.0, rad=(2.0, 2.0, 2.2), out=(1, 0.8, 0.2), light=14, seed=2, deep=1.8)
    fk.sheathe(r, wall | ceil, [(23, 4, 17.5, 2.6, 2.4), (22, 10, 18, 3.0, 1.6), (8, 5, 24, 2.6, 2.0)], seed=3)
    fk.frost(r, wall | ceil, [(24, 9, 22, 10.0), (15, 9, 3, 6.0), (15, 9, 27, 5.0)], amount=0.62)
    fk.frost(r, ceil & (Y > 11), amount=0.45, seed=57, snow=False)
    fk.drift(r, 23.5, 21.5, 10.5, 6.6, seed=2, lean=(1.0, 0.0), power=1.0,
             keep_out=lambda x, z: (abs(z - c) <= 2 and x >= 21) or (z >= 28))
    fk.pool(r, 10.5, 15.5, 2.2, 2.6)
    fk.dust(r, ((12, 20), (13, 23), (11, 25), (14, 12), (17, 11), (19, 10), (12, 17)))
    fk.fang(r, 21, 19, 2, scale=1.2)
    fk.fang(r, 20, 24, 2, scale=1.1)
    fk.fang(r, 18, 21, 1, scale=1.0)
    fk.fringe(r, ((21, 20), (21, 22)), y=8, scale=1.1, along="z")
    # --- the bunks: west side whole, the north-east two bays whole, the rest under the snow
    for (z1, z2) in bays:
        for z in (z1, z2):
            r.stand("dgn2_bunk", 7, z, yaw=0.0, scale=1.0, dz=0.1 if z == z1 else -0.1)
            r.stand("dgn2_locker", 9, z, yaw=90.0, scale=0.8, dx=0.1)
    for (z1, z2) in bays[:2]:
        for z in (z1, z2):
            r.stand("dgn2_bunk", 23, z, yaw=180.0, scale=1.0, dz=0.1 if z == z1 else -0.1)
        r.stand("dgn2_locker", 21, z1, yaw=270.0, scale=0.8, dx=-0.1)
    fk.on_snow(r, "dgn2_bunk_snowed", 19, 19, sink=0.9, yaw=200.0, scale=1.0)
    fk.on_snow(r, "dgn2_bunk_snowed", 18, 24, sink=0.7, yaw=165.0, scale=1.0)
    fk.on_snow(r, "dgn2_bunk_snowed", 20, 26, sink=1.1, yaw=180.0, scale=1.0)
    fk.on_snow(r, "dgn2_snowed_man", 16, 21, yaw=250.0, scale=1.25)
    fk.on_snow(r, "dgn2_snowed_man", 17, 26, yaw=300.0, scale=1.15)
    fk.on_snow(r, "dgn2_frozen_guard", 20, 22, sink=0.6, yaw=280.0, scale=1.15)
    # --- the nave: mess tables, the fire that went out, arms
    r.stand("dgn2_table", 15, 9, yaw=90.0, scale=1.15)
    r.stand("dgn2_bench", 14, 9, yaw=90.0, scale=1.1, dx=-0.3)
    r.stand("dgn2_bench", 16, 9, yaw=90.0, scale=1.1, dx=0.3)
    r.stand("dgn2_table", 15, 21, yaw=84.0, scale=1.15, dx=-0.6)
    r.stand("dgn2_bench", 13, 21, yaw=90.0, scale=1.1)
    r.stand("dgn2_brazier_dead", 15, 15, yaw=0.0, scale=1.25)
    r.stand("dgn2_frozen_sit", 14, 14, yaw=315.0, scale=1.15, dx=-0.2)
    r.stand("dgn2_frozen_sit", 16, 16, yaw=140.0, scale=1.15, dx=0.3)
    r.on_wall("dgn2_rack_arms", 10, 1, 3, "north", scale=1.2)
    r.on_wall("dgn2_rack_arms", 20, 1, 3, "north", scale=1.2)
    r.on_wall("dgn2_rack_arms", 10, 1, 27, "south", scale=1.2)
    r.on_wall("dgn2_shields", 10, 5, 3, "north", scale=1.3)
    r.on_wall("dgn2_shields", 20, 5, 3, "north", scale=1.3)
    r.stand("dgn2_spear_stand", 11, 5, yaw=20.0, scale=1.1)
    r.stand("dgn2_frozen_guard", 20, 5, yaw=170.0, scale=1.15)             # he got as far as the rack
    r.stand("dgn2_crates_frost", 11, 26, yaw=40.0, scale=1.2)
    for z in (7, 12):
        r.on_wall("dgn2_banner", 9, 6, z, "west", scale=1.4)
        r.on_wall("dgn2_banner", 21, 6, z, "east", scale=1.4)
    r.stand("dgn2_ice_spikes", 9, 17, yaw=10.0, scale=0.9)
    # --- light
    for z in (5, 10, 15, 20, 25):                                # lanterns on long chains, low over the tables
        r.pendant("dgn2_lamp_hang", c, z, drop=9, scale=2.0, level=15)
    for z in ribs:
        r.on_wall("dgn2_lamp_wall", 9, 2, z, "west", scale=1.15, level=15, dy=0.4)
    for z in ribs[:2]:
        r.on_wall("dgn2_lamp_wall", 21, 2, z, "east", scale=1.15, level=15, dy=0.4)
    r.on_wall("dgn2_lamp_wall", 21, 6, 18, "east", scale=1.15, level=15)
    r.on_wall("dgn2_lamp_wall", 21, 7, 23, "east", scale=1.15, level=15)
    for (x, z, yaw) in ((12.5, 14.5, 0.0), (12.5, 26.5, 30.0), (18.5, 17.5, 60.0), (11.5, 10.5, 15.0),
                        (18.5, 3.5, 40.0), (12.5, 3.5, 70.0)):
        r.lamp("dgn2_brazier_cold", x, 1, z, yaw, 15, 1.1)
    r.on_wall("dgn2_lamp_wall", 4, 2, 13, "north", scale=1.0, level=15, dy=0.4)
    r.on_wall("dgn2_lamp_wall", 26, 2, 13, "north", scale=1.0, level=15, dy=0.4)
    r.loot = (11, 21)
    for p in ((11, 9), (19, 9), (12, 12), (18, 13), (11, 19), (15, 12), (15, 18), (12, 23), (18, 6), (12, 6), (15, 24)):
        r.pad(*p)
    r.views = [((15.5, 2.7, 4.5), (17, 5, 24)), ((10.5, 2.7, 25.5), (20, 7, 12)), ((11.0, 2.7, 13.0), (22, 5, 22))]
    return r.finish()


# ---------------------------------------------------------------------------------------------------- LARGE
@room
def f2_ice_bridge():
    """The Ice Bridge: the rift the keep was built across, under one great pointed vault. The stone bridge lost its
    south span when the chains were cut; the cistern's water, coming down the west wall, froze across the gap and
    made the span again in ice, on a pillar of its own. The fallen stones lie on the frozen river below. Through
    the breach in the south wall the snow has poured down into the rift: that slope is the way back up for
    whoever goes off the bridge."""
    r = fk.new("f2_ice_bridge", 41, 22, depth=10, cls="LARGE", title="The Ice Bridge")
    S, c = r.S, r.c
    X, Y, Z = r.X, r.Y, r.Z
    ribs = (12, 28)
    n = r.noise(3.0, 17)
    # --- air: the hall, the rift (narrower towards its floor, ragged), the east terrace stays whole
    r.carve(kit.hall(r, 3, 3, 37, 37, spring=9, rise=10, axis="x", pointed=True, ribs=ribs))
    half = 10.4 + Y * 0.3 + (n - 0.5) * 2.2
    r.carve((Y <= 0) & (Y >= -7) & (X >= 3) & (X <= 32) & (np.abs(Z - c) < half))
    for x1 in (5, 11, 25, 31):                                    # blind arcades in the long walls
        r.carve(fk.pointed(r, "z", x1, x1 + 4, 2, 1, spring=5, rise=3))
        r.carve(fk.pointed(r, "z", x1, x1 + 4, 38, 1, spring=5, rise=3))
    r.door("MINZ", deep=3)
    r.door("MAXZ", deep=3)
    r.door("MAXX", deep=3)
    floor, wall, ceil = r.line(F2)
    fk.frame(r)
    kit.dado(r, F2, wall & (Y >= 1), 1, 1)
    kit.band(r, wall & (Y >= 1), 9, F2["band"])
    fk.ribs(r, wall & (Y >= 1), ceil, ribs, axis="x")
    fk.ridge(r, ceil & (Y >= 17), axis="x")
    fk.rock(r, (wall | floor) & (Y < 0), ice=0.2)                 # the rift is the island's own rock
    river = floor & (Y <= -7)
    r.sub[river] = core.pick(r.w, [("blue_ice", 2), ("packed_ice", 5), ("snow_block", 1.0)], r.noise(2.6, 19))[river]
    kit.paint(r, floor & (Y == 0) & (X >= 19) & (X <= 21) & ((Z <= 9) | (Z >= 31)), F2["aisle"], 4.0)
    # --- the bridge: the north span of stone on its pier, the south span grown again in ice
    for z in range(8, 21):
        for x in range(18, 23):
            r.set(x, 0, z, "stone_bricks" if (x + z) % 5 else "cracked_stone_bricks")
        r.set(19, -1, z, "stone_bricks")
        r.set(21, -1, z, "stone_bricks")
        r.set(20, -1, z, F2["trim"])
        for x in (18, 22):
            r.set(x, -1, z, stair("stone_brick", "east" if x == 18 else "west", top=True))
            if 10 <= z <= 19:
                r.set(x, 1, z, "stone_bricks" if z in (10, 13, 16, 19) else "stone_brick_wall")
                if z in (10, 19):
                    r.set(x, 2, z, slab("stone_brick"))
    for z in (9, 10, 11, 12):                                    # the springing at the north bank
        for x in range(18, 23):
            for y in range(-2 - (12 - z), -1):
                r.set(x, y, z, "stone_bricks")
    for y in range(-7, 0):                                       # the pier in mid-rift
        for z in (17, 18, 19, 20):
            for x in range(18, 23):
                if y >= -2 or (19 <= x <= 21 and 18 <= z <= 19) or (y <= -6):
                    r.set(x, y, z, "polished_deepslate" if y == -7 else "polished_andesite" if y == -3 else
                          ("stone_bricks" if core.hash01(x, y, z, r.seed) > 0.2 else "cracked_stone_bricks"))

    def deck(z):
        return 1 if 24 <= z <= 28 else 0
    for z in range(21, 33):                                      # the ice span, a low arch
        for x in range(18, 23):
            side = x in (18, 22)
            h = core.hash01(x, 3, z, r.seed)
            if side and h < 0.3 and 22 <= z <= 30:
                continue                                         # bites out of its sides
            y = deck(z)
            r.set(x, y, z, "blue_ice" if (x == 20 or h > 0.8) else "packed_ice")
            r.set(x, y - 1, z, "packed_ice" if h > 0.3 else "blue_ice")
            if y == 1 and r.is_air(x, 0, z) and not side:
                r.set(x, 0, z, "packed_ice")
            if side and h > 0.66 and z not in (21, 23, 24, 28, 29, 32):
                r.set(x, y + 1, z, "packed_ice")                 # lumps along the edge, the only rail it has
        if z in (21, 22, 31, 32):
            for x in (19, 20, 21):
                r.set(x, -2, z, "packed_ice")
    for y in range(-7, 0):                                       # the pillar the ice made for itself
        w = 2 if y <= -6 else (1 if (y <= -3 or y == -1) else 0)
        for z in range(26 - w, 27 + w + (1 if y <= -6 else 0)):
            for x in range(20 - w, 21 + w):
                if r.is_air(x, y, z):
                    r.set(x, y, z, "blue_ice" if (x == 20 and z == 26) else "packed_ice")
    # the fallen span on the river
    for (x, y, z, b) in ((19, -7, 22, "stone_bricks"), (20, -7, 22, "stone_bricks"),
                         (21, -7, 23, "cracked_stone_bricks"), (17, -7, 22, "stone_brick_wall"),
                         (20, -6, 22, "stone_bricks"), (17, -7, 23, "cobblestone"), (23, -7, 22, "stone_bricks"),
                         (16, -7, 25, "cobblestone"), (23, -6, 22, "stone_brick_wall"),
                         (24, -7, 24, "stone_bricks"), (16, -7, 27, "andesite"), (24, -7, 26, "stone_bricks"),
                         (17, -6, 23, "stone_bricks"), (15, -7, 24, "cracked_stone_bricks")):
        if r.is_air(x, y, z):
            r.set(x, y, z, b)
    for x1 in (5, 11, 25, 31):                                    # the arcades' windows, frozen over
        fk.lancet(r, x1 + 2, 2, 2, "north", height=5, width=3, light=15)
        if x1 != 25:
            fk.lancet(r, x1 + 2, 2, 38, "south", height=5, width=3, light=15)
    for z in (10, 30):
        fk.lancet(r, 37, 3, z, "east", height=5, width=3, light=15)
    # --- breast walls along the rift: standing in stretches, gone in others
    solid0 = ~r.air & (Y == 0)
    air0 = r.air & (Y == 0)
    edge = solid0 & (np.roll(air0, 1, axis=1) | np.roll(air0, -1, axis=1) | np.roll(air0, 1, axis=2))
    ys, zs, xs = np.nonzero(edge)
    for z, x in zip(zs.tolist(), xs.tolist()):
        if 17 <= x <= 23 or (z > c and 23 <= x <= 32):
            continue                                             # the bridge heads; where the drift went over
        if core.hash01(x // 3, 8, z // 9, r.seed) < 0.3:
            continue                                             # a stretch that fell
        if r.is_air(x, 1, z):
            r.set(x, 1, z, "stone_bricks" if (x + z) % 4 == 0 else "stone_brick_wall")
            if (x + z) % 4 == 0 and core.hash01(x, 8, z, r.seed) > 0.3:
                r.set(x, 2, z, slab("stone_brick"))
    for (x, z) in ((17, 8), (23, 8), (17, 32), (23, 32)):         # the bridge heads' posts
        fk.pier(r, x, z, 1, 3)
    # --- the cold: the cistern's fall frozen down the west wall, the south wall broken, the snow in the rift
    for z in range(16, 25):
        top_y = 13 - abs(z - 20)
        fk.icefall(r, 3, z, "west", top=top_y, bottom=-7, half=0, seed=z, foot=False)
        if abs(z - 20) <= 3:
            fk.icefall(r, 4, z, "west", top=top_y - 5, bottom=-7, half=0, seed=z + 9, foot=False)
        if abs(z - 20) <= 2:
            fk.icefall(r, 5, z, "west", top=-1 - 2 * abs(z - 20), bottom=-7, half=0, seed=z + 5, foot=False)
    fk.sheathe(r, wall | ceil | floor, [(2, 8, 20, 7.5, 2.2), (4, -6, 20, 6.0)], seed=3)
    fk.breach(r, 28.0, 10.6, 37.2, rad=(4.4, 3.4, 3.0), out=(0, 0.45, 1), light=15, seed=1, deep=2.6)
    fk.breach(r, 34.5, 13.5, 36.2, rad=(2.4, 2.2, 2.2), out=(0.2, 0.7, 1), light=14, seed=2, deep=2.0)
    fk.sheathe(r, wall | ceil, [(22, 11, 37, 3.4, 1.6), (33, 6, 37.5, 3.0, 2.0)], seed=5)
    fk.frost(r, wall | ceil, [(28, 12, 36, 13.0), (3, 9, 20, 11.0), (20, 18, 20, 7.0)], amount=0.62)
    fk.frost(r, ceil & (Y > 14), amount=0.4, seed=57, snow=False)
    fk.drift(r, 28.0, 36.4, 4.6, 3.0, seed=4, lean=(0.0, 1.0))
    fk.slope(r, 28.0, 32.4, 2.4, 12.0, 9.4, seed=2,
             keep_out=lambda x, z: (x <= 23 and z >= 14) or x >= 33 or z >= 38 or z <= 12)
    fk.pool(r, 10.0, 6.0, 3.0, 1.6)
    fk.pool(r, 13.0, 34.5, 2.6, 1.6)
    fk.dust(r, ((16, 33), (15, 35), (24, 6), (8, 35), (30, 5), (12, 4)))
    for (x, z, n_) in ((14, 20, 3), (9, 15, 2), (26, 21, 3), (30, 16, 2), (15, 26, 2), (25, 14, 2), (8, 25, 2),
                       (12, 11, 1), (29, 11, 1), (11, 29, 1)):
        fk.fang(r, x, z, n_, y=2, scale=1.3 if n_ == 3 else 1.1)
    for (x, z) in ((19, 23), (21, 29), (20, 27), (19, 28)):
        r.hang("dgn2_icicles", x + 0.5, deck(z) - 1.0, z + 0.5, yaw=core.hash01(x, 1, z) * 360.0, scale=1.5)
    r.hang("dgn2_icicle_big", 21.5, -1.0, 23.5, scale=1.0)
    # --- light
    for (x, z, drop) in ((10, 6, 6), (30, 6, 6), (10, 34, 6), (20, 5, 5), (20, 35, 5), (20, 14, 10), (10, 20, 12),
                         (30, 20, 12), (35, 20, 9), (20, 26, 9)):
        r.pendant("dgn2_lamp_hang", x, z, drop=drop, scale=2.3, level=15, y=3)
    for (x, z) in ((17, 6), (23, 6), (17, 34), (23, 34)):
        r.lamp("dgn2_brazier_cold", x + 0.5, 1, z + 0.5, 30.0 * x, 15, 1.2)
    for (x, z) in ((12, 20), (25, 17), (8, 23), (15, 21), (6, 13), (6, 27), (29, 15), (27, 26), (30, 22), (26, 30)):
        r.lamp("dgn2_brazier_cold", x + 0.5, fk.top(r, x, z, -7), z + 0.5, 20.0 * z, 15, 1.2, inset=True)
    r.pendant("dgn2_lamp_hang", 28, 26, drop=12, scale=2.3, level=15, y=3)
    for x in ribs:
        r.on_wall("dgn2_lamp_wall", x, 3, 4, "north", scale=1.3, level=14)
        r.on_wall("dgn2_lamp_wall", x, 3, 36, "south", scale=1.3, level=14)
    for z in (7, 14, 26, 33):
        r.on_wall("dgn2_lamp_wall", 37, 3, z, "east", scale=1.3, level=14)
    for z in (6, 34):
        r.on_wall("dgn2_lamp_wall", 3, 3, z, "west", scale=1.3, level=14)
    r.lamp("dgn2_brazier_cold", 35.5, 1, 4.5, 0.0, 14, 1.15)
    r.lamp("dgn2_brazier_cold", 5.5, 1, 8.5, 50.0, 14, 1.15)
    # --- the watch and its gear
    r.stand("dgn2_frozen_guard", 7, 3, yaw=0.0, scale=1.2, dz=0.1)
    r.stand("dgn2_frozen_guard", 13, 3, yaw=0.0, scale=1.2, dz=0.1)
    r.stand("dgn2_frozen_guard", 33, 3, yaw=0.0, scale=1.2, dz=0.1)
    r.stand("dgn2_frozen_guard", 7, 37, yaw=180.0, scale=1.2, dz=-0.1)
    r.stand("dgn2_frozen_guard", 19, 18, yaw=180.0, scale=1.15, dx=0.1)        # on the bridge, facing the gap
    r.stand("dgn2_frozen_sit", 13, 37, yaw=180.0, scale=1.15, dz=0.2)
    fk.on_snow(r, "dgn2_snowed_man", 14, 24, y=-7, yaw=40.0, scale=1.3)
    fk.on_snow(r, "dgn2_frozen_sit", 11, 21, y=-7, sink=0.0, yaw=120.0, scale=1.15)
    r.on_wall("dgn2_banner", 20, 9, 3, "north", scale=1.8, slide=-4.0)
    r.on_wall("dgn2_banner", 20, 9, 3, "north", scale=1.8, slide=4.0)
    r.on_wall("dgn2_banner", 20, 9, 37, "south", scale=1.8, slide=-4.0)
    r.on_wall("dgn2_shields", 27, 2, 3, "north", scale=1.4)
    r.on_wall("dgn2_rack_arms", 33, 1, 3, "north", scale=1.1, slide=2.0)
    r.stand("dgn2_winch", 35, 10, yaw=270.0, scale=1.4)
    r.stand("dgn2_crates_frost", 36, 30, yaw=200.0, scale=1.3)
    r.stand("dgn2_crates_frost", 5, 5, yaw=20.0, scale=1.3)
    r.stand("dgn2_spear_stand", 25, 4, yaw=0.0, scale=1.1)
    r.stand("dgn2_brazier_dead", 14, 6, yaw=0.0, scale=1.2)
    r.stand("dgn2_bench", 15, 4, yaw=10.0, scale=1.1)
    r.stand("dgn2_ice_spikes", 8, 7, yaw=0.0, scale=1.0)
    for (x, z, sc) in ((7, 19, 1.4), (10, 23, 1.0), (16, 18, 1.1), (23, 16, 0.9), (14, 27, 1.2)):
        r.stand("dgn2_ice_spikes", x, z, y=fk.top(r, x, z, -7), yaw=x * 40.0, scale=sc)
    for (x, y, z) in ((4, 4, 19), (4, -3, 22), (5, -5, 20)):        # the day comes down the cistern's shaft too
        r.glow(x, y, z, 12)
    fk.fill_traps(r)
    r.loot = (9, 20, -8)
    for p in ((10, 5), (28, 6), (7, 7), (13, 35), (9, 34), (35, 14), (35, 26), (27, 4), (6, 36)):
        r.pad(*p)
    for p in ((20, 15), (20, 30)):
        r.pad(p[0], p[1], 0)
    for p in ((12, 22), (16, 20), (7, 21), (24, 15)):
        r.pad(p[0], p[1], -8)
    r.views = [((20.5, 2.7, 9.5), (20.5, 1.0, 32)), ((33.5, 3.4, 12.5), (12, -3, 24)),
               ((12.5, -5.3, 27.5), (21, 0.5, 24)), ((21.3, 2.8, 16.5), (3, 3, 20)), ((27.5, -2.4, 21.5), (19, 2, 27))]
    return r.finish()


# ---------------------------------------------------------------------------------------------------- SMALL
@room
def f2_watch_post():
    """Watch Post: an eight-sided guard chamber under a pointed cross vault, a firing gallery with three lancets
    in its north wall. The fire went out; two of the watch still sit by it, a third never left his window. The
    east haunch broke out and the drift has been coming in since."""
    r = fk.new("f2_watch_post", 25, 18, depth=2, cls="SMALL", title="Watch Post")
    S, c = r.S, r.c
    X, Y, Z = r.X, r.Y, r.Z
    # --- air: the chamber, chamfered to eight sides; the gallery two steps up in the north wall
    r.carve(fk.cross(r, 6, 6, 18, 18, spring=7, rise=7) & (np.abs(X - c) + np.abs(Z - c) <= 10))
    r.carve(fk.pointed(r, "z", 8, 16, 5, -3, spring=7, rise=4, y0=3))
    r.carve(fk.pointed(r, "z", c - 2, c + 2, S - 3, -4, spring=4, rise=3))          # vaulted ways in from the doors
    r.carve(fk.pointed(r, "x", c - 2, c + 2, 2, 4, spring=4, rise=3))
    r.carve(fk.pointed(r, "x", c - 2, c + 2, S - 3, -4, spring=4, rise=3))
    r.door("MAXZ")
    r.door("MINX")
    r.door("MAXX")
    floor, wall, ceil = r.line(F2)
    fk.frame(r)
    kit.dado(r, F2, wall, 1, 1)
    kit.band(r, wall & (Z >= 6), 7, F2["band"])
    # the groins of the cross vault and the gallery's arch in pale stone
    groin = ceil & (np.abs(X - c) == np.abs(Z - c)) & (Y > 7)
    kit.paint(r, groin, F2["rib"])
    kit.paint(r, (ceil | wall) & (Z == 5) & (Y >= 8) & (X >= 7) & (X <= 17), F2["rib"])
    # paving: a cross of smooth stone between the doors
    cross = floor & (Y == 0) & ((np.abs(X - c) <= 1) | (np.abs(Z - c) <= 1)) & (Z >= 6)
    kit.paint(r, cross, F2["aisle"], 4.0)
    # --- the gallery: its breast, the steps, three windows frozen over
    for x in range(8, 17):
        r.set(x, 2, 5, F2["trim"] if x not in (11, 12, 13) else "stone_bricks")
        r.set(x, 1, 5, "polished_deepslate" if x % 4 == 0 else "deepslate_bricks")
    for x in (11, 12, 13):
        r.set(x, 1, 7, stair("stone_brick", "north"))
        r.set(x, 1, 6, "stone_bricks")
        r.set(x, 2, 6, stair("stone_brick", "north"))
    for x in (8, 9, 10, 14, 15, 16):
        r.set(x, 3, 5, "stone_brick_wall" if x not in (8, 16) else "stone_bricks")
    for x in (9, 12, 15):
        fk.lancet(r, x, 4, 3, "north", height=6 if x == 12 else 5, width=3 if x == 12 else 1, light=14)
    # --- the cold: the east haunch broken out, the drift under it, ice down the wall, rime round the windows
    fk.breach(r, 18.6, 9.5, 15.0, rad=(2.2, 2.4, 2.6), out=(1, 0.45, 0.2), light=15, seed=1)
    fk.sheathe(r, wall | ceil, [(18, 6, 16, 2.6, 2.2), (17, 3, 18, 2.2, 1.6)], seed=3)
    fk.frost(r, wall | ceil, [(18, 10, 15, 6.5), (12, 6, 3, 5.5), (6, 9, 6, 4.0)], amount=0.6)
    fk.frost(r, ceil & (Y > 9), amount=0.5, seed=57, snow=False)
    fk.frost(r, wall & (Y <= 5) & ((X <= 5) | (X >= 19) | (Z >= 19)), amount=0.35, seed=58, snow=False)
    tops = fk.drift(r, 17.4, 15.6, 5.2, 3.2, seed=2, lean=(1.0, 0.6),
                    keep_out=lambda x, z: x >= 18 and abs(z - c) <= 2)
    fk.pool(r, 9.5, 14.5, 2.6, 2.0)
    fk.dust(r, ((14, 12), (15, 12), (13, 16), (12, 17), (9, 4, 4), (15, 4, 4)))
    fk.fang(r, 17, 13, 2, scale=1.1)
    fk.fang(r, 16, 17, 1, scale=0.9)
    fk.fringe(r, ((18, 14), (18, 16)), y=8, scale=1.2)
    fk.fringe(r, ((10, 5), (14, 5)), y=3, scale=0.9, along="x")
    # --- light: one lantern from the crown, two on the chamfers, the gallery's windows, a brazier the frost lit
    r.pendant("dgn2_lamp_hang", c, c, drop=8, scale=1.9, level=15)
    r.on_wall("dgn2_lamp_wall", 8, 2, 15, "west", scale=1.25, level=15, dy=0.5)
    r.on_wall("dgn2_lamp_wall", 16, 2, 9, "east", scale=1.25, level=15, dy=0.5)
    r.lamp("dgn2_brazier_cold", 8.5, 1, 9.5, 20.0, 15, 1.1)
    r.lamp("dgn2_brazier_cold", 10.5, 1, 17.5, 70.0, 15, 1.1)
    r.lamp("dgn2_brazier_cold", 15.5, 3, 4.5, 40.0, 15, 1.0)
    r.on_wall("dgn2_lamp_wall", 10, 2, 20, "west", scale=1.0, level=15, dy=0.4)
    r.on_wall("dgn2_lamp_wall", 4, 2, 10, "north", scale=1.0, level=15, dy=0.4)
    r.on_wall("dgn2_lamp_wall", 20, 2, 14, "south", scale=1.0, level=15, dy=0.4)
    # --- the watch
    r.stand("dgn2_brazier_dead", 12, 12, yaw=15.0, scale=1.15)
    r.stand("dgn2_frozen_sit", 11, 11, yaw=315.0, scale=1.15, dx=-0.5, dz=-0.3)
    r.stand("dgn2_frozen_sit", 13, 13, yaw=150.0, scale=1.15, dx=0.5, dz=0.2)
    r.stand("dgn2_frozen_guard", 12, 4, y=3, yaw=180.0, scale=1.12, dz=0.1)
    fk.on_snow(r, "dgn2_frozen_guard", 16, 16, sink=0.3, yaw=250.0, scale=1.1)
    fk.on_snow(r, "dgn2_snowed_man", 15, 14, sink=0.15, yaw=200.0, scale=1.2)
    r.stand("dgn2_spear_stand", 7, 11, yaw=10.0, scale=1.05, dx=0.2)
    r.on_wall("dgn2_shields", 12, 9, 6, "north", scale=1.5)
    r.on_wall("dgn2_banner", 7, 4, 8, "west", scale=1.3)
    r.on_wall("dgn2_banner", 17, 4, 8, "east", scale=1.3)
    r.stand("dgn2_crates_frost", 9, 17, yaw=200.0, scale=1.2)
    r.stand("dgn2_bench", 14, 10, yaw=60.0, scale=1.0)
    r.stand("dgn2_ice_spikes", 10, 15, yaw=40.0, scale=0.8)
    r.loot = (9, 4, 2)
    for p in ((9, 11), (15, 10), (12, 16), (10, 12), (14, 16), (8, 13), (12, 9), (16, 12)):
        r.pad(*p)
    r.views = [((9.5, 2.7, 17.8), (15, 6.5, 7)), ((9.5, 4.7, 4.5), (16, 3, 16)), ((12.5, 2.7, 20.5), (12.5, 7, 6))]
    return r.finish()


# ---------------------------------------------------------------------------------------------------- CORRIDORS
def _corridor(rid, title):
    """The passage between two rooms: nine long, five wide, a steep pointed vault on one pale rib. North to
    south. Taller than the prison's passages and half as warm."""
    r = fk.new(rid, 9, 11, depth=2, cls="CORRIDOR", title=title)
    r.carve(kit.hall(r, 2, 2, 6, 6, spring=4, rise=4, axis="z", y0=1, pointed=True, ribs=(4,), rib_depth=1))
    r.door("MINZ")
    r.door("MAXZ")
    floor, wall, ceil = r.line(F2)
    kit.dado(r, F2, wall, 1, 1)
    fk.ribs(r, wall, ceil, (4,))
    kit.paint(r, floor & (r.Y == 0) & (r.X >= 3) & (r.X <= 5), F2["aisle"], 4.0)
    return r, floor, wall, ceil


@room
def f2_cor_vault():
    """A passage of the keep as it was built: the lantern still on its bracket, a shield on the wall, rime."""
    r, floor, wall, ceil = _corridor("f2_cor_vault", "Passage")
    fk.frost(r, wall | ceil, amount=0.3)
    r.on_wall("dgn2_lamp_wall", 3, 2, 4, "west", scale=1.1, level=15, dy=0.2)
    r.on_wall("dgn2_shields", 6, 2, 2, "east", scale=1.0)
    r.stand("dgn2_locker", 6, 6, yaw=270.0, scale=0.9, dx=0.1)
    fk.fringe(r, ((4, 4),), scale=0.9, along="x")
    return r.finish()


@room
def f2_cor_drift():
    """The east haunch is gone. The sky stands white in the hole and its snow lies across half the passage."""
    r, floor, wall, ceil = _corridor("f2_cor_drift", "Drifted Passage")
    fk.breach(r, 6.6, 5.2, 3.5, rad=(1.5, 1.5, 1.6), out=(1, 0.5, 0), light=13, seed=1, deep=1.6)
    fk.frost(r, wall | ceil, [(7, 5, 3.5, 4.5)], amount=0.7)
    fk.drift(r, 6.6, 3.6, 3.4, 2.4, seed=1, lean=(1.0, 0.0), keep_out=lambda x, z: x <= 3)
    r.on_wall("dgn2_lamp_wall", 3, 2, 5, "west", scale=1.1, level=15, dy=0.2)
    fk.on_snow(r, "dgn2_snowed_man", 5, 5, yaw=250.0, scale=1.0)
    fk.fringe(r, ((5, 3),), y=5, scale=0.8)
    return r.finish()


@room
def f2_cor_icefall():
    """A cistern pipe burst in the west wall when the keep was wrenched: the water froze as it fell, and across
    the floor."""
    r, floor, wall, ceil = _corridor("f2_cor_icefall", "Frozen Passage")
    fk.sheathe(r, wall | ceil, [(1.5, 4, 4, 2.4, 2.0)], seed=2)
    fk.icefall(r, 2, 4, "west", top=5, half=1, seed=2)
    fk.pool(r, 3.6, 4.0, 2.4, 2.8)
    fk.frost(r, wall | ceil, amount=0.3)
    r.on_wall("dgn2_lamp_wall", 5, 2, 3, "east", scale=1.1, level=15, dy=0.2)
    r.stand("dgn2_ice_spikes", 6, 6, yaw=30.0, scale=0.7)
    fk.fringe(r, ((3, 4), (5, 4)), scale=0.9, along="x")
    return r.finish()


@room
def f2_cor_watch():
    """A sentry's niche in the passage. He is in it."""
    r, floor, wall, ceil = _corridor("f2_cor_watch", "Sentry Passage")
    for y in (1, 2, 3):
        r.clear(1, y, 4)
    r.set(1, 4, 4, stair("stone_brick", "west", top=True))
    for (x, y, z) in ((2, 1, 4), (2, 2, 4), (2, 3, 4), (2, 4, 4)):
        r.clear(x, y, z)
    fk.frost(r, wall | ceil, [(1, 3, 4, 3.5)], amount=0.7)
    r.stand("dgn2_frozen_guard", 1, 4, yaw=270.0, scale=1.0, dx=0.35)
    r.on_wall("dgn2_lamp_wall", 5, 2, 4, "east", scale=1.1, level=15, dy=0.2)
    r.on_wall("dgn2_banner", 5, 3, 2, "east", scale=0.9)
    r.stand("dgn2_brazier_dead", 2, 6, yaw=40.0, scale=0.9, dx=0.1)
    return r.finish()


# ---------------------------------------------------------------------------------------------------- the rest
import importlib  # noqa: E402

for _part in ("f2_small", "f2_medium", "f2_large"):
    ROOMS.update(importlib.import_module(_part).ROOMS)
