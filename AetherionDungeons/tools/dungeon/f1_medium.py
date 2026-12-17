"""Floor 1, the Warden's Prison: the medium rooms. The floor's story and look: floor1.py."""
import math

import numpy as np
from scipy import ndimage

import core
import kit
from kit import F1, stair, slab

ROOMS = {}


def room(fn):
    ROOMS[fn.__name__] = fn
    return fn


# ------------------------------------------------------------------------------------------------------ helpers
AWAY = {"north": (0, 1), "south": (0, -1), "west": (1, 0), "east": (-1, 0)}       # from a wall into the room


def shell(r, theme=F1, dado=(1, 2), dado_where=None):
    """Lining, door frames and the dark foot of the walls. Returns (floor, wall, ceil)."""
    floor, wall, ceil = r.line(theme)
    kit.frame(r, theme)
    if dado:
        kit.dado(r, theme, wall if dado_where is None else wall & dado_where, *dado)
    return floor, wall, ceil


def rubble(r, x, y, z, seed=0):
    """One cell of fallen masonry in the theme's mix."""
    pick = core.hash01(x, y, z, r.seed + seed + 3)
    tot = sum(wt for _, wt in F1["rubble"])
    acc = 0.0
    for name, wt in F1["rubble"]:
        acc += wt / tot
        if pick < acc:
            r.set(x, y, z, name if name != "gravel" or not r.is_air(x, y - 1, z) else "cobbled_deepslate")
            return


def groin(r, lines, lo, hi, spring, rise, y0=1):
    """The air under groin vaults on a grid of piers: `lines` are the pier lines (in x and in z alike) between
    lo and hi. Every bay is two crossing tunnels, the arches between the piers stay as low ribs."""
    def prof(c):
        f = np.zeros(c.shape)
        edges = [lo - 1] + list(lines) + [hi + 1]
        for a, b in zip(edges[:-1], edges[1:]):
            f = np.where((c > a) & (c < b), 1 - ((c - (a + b) / 2.0) / ((b - a) / 2.0)) ** 2, f)
        return f
    top = np.floor(spring + rise * np.maximum(prof(r.X), prof(r.Z)) + 0.001)
    pier = np.isin(r.X, lines) & np.isin(r.Z, lines)
    return ((r.X >= lo) & (r.X <= hi) & (r.Z >= lo) & (r.Z <= hi) & (r.Y >= y0) & (r.Y <= top) & ~pier)


# ------------------------------------------------------------------------------------------------- Chain Forge
@room
def f1_chain_forge():
    """Chain Forge: where the shackles were made. A hall under a barrel vault, three hearth alcoves with their
    flues in the north wall, the smiths' benches on a raised aisle behind an arcade. The last shift: one hearth
    never quite went out, a chain lies half made on the anvil, the quench water has gone black."""
    r = core.Room("f1_chain_forge", 31, 15, depth=2, cls="MEDIUM", title="Chain Forge")
    T = F1
    ribs = (9, 21)
    hearths = (6, 15, 24)
    r.carve(kit.hall(r, 3, 8, 27, 22, spring=5, rise=4, axis="x", y0=1, ribs=ribs))
    for ax in hearths:
        r.carve(kit.arch_opening(r, "z", ax - 2, ax + 2, 7, -4, spring=3))
        r.carve(r.box(ax - 1, 6, 4, ax + 1, 12, 6))                               # the flue: dark above the fire
    r.carve(r.box(3, 2, 23, 11, 5, 27))                                           # the bench aisle, one step up
    r.carve(r.box(19, 2, 23, 27, 5, 27))
    r.carve(r.box(12, 1, 23, 18, 5, 28))                                          # the south door's bay
    r.door("MINX", deep=3)
    r.door("MAXX", deep=3)
    r.door("MAXZ", deep=2)
    floor, wall, ceil = shell(r, dado_where=(r.Z >= 8))
    kit.paint(r, wall & (r.Z <= 7) & (r.Y <= 7), "polished_deepslate")            # the hearth wall, soot dark
    kit.paint(r, (wall | ceil) & (r.Z <= 6) & (r.Y >= 6), [("deepslate_bricks", 3), ("cobbled_deepslate", 2),
                                                           ("blackstone", 1.5)])
    kit.band(r, wall & (r.Z >= 8), 5, T["band"])
    kit.paint(r, np.isin(r.X, ribs) & (ceil | wall) & (r.Y >= 1) & (r.Z >= 8) & (r.Z <= 22), T["rib"])
    kit.paint(r, floor & (r.Y == 0) & (r.Z >= 13) & (r.Z <= 17), T["aisle"], 4.0)
    kit.paint(r, floor & (r.Y == 0) & (r.Z <= 9), [("cobbled_deepslate", 3), ("deepslate_tiles", 2),
                                                    ("blackstone", 1.2)], 2.0)
    kit.damp(r, T, floor, wall, [(15, 15, 3.0)])
    # the arcade of the bench aisle and its steps
    for x in (3, 9, 21, 27):
        kit.pier(r, x, 23, 1, 5, T)
    for x in (11, 19):
        kit.pier(r, x, 23, 2, 5, T)
    for x in (5, 6, 7, 23, 24, 25):
        r.set(x, 1, 23, stair(T["stair"], "south"))
    for z in (24, 25, 26):
        r.set(11, 1, z, stair(T["stair"], "west"))
        r.set(19, 1, z, stair(T["stair"], "east"))
    for ax in hearths:                                                            # the lip of each hood
        for x in range(ax - 3, ax + 4):
            r.set(x, 6, 8, stair("deepslate_brick", "north", top=True))
    # --- the hearths
    for i, ax in enumerate(hearths):
        warm = i == 1
        e = r.prop("dgn_hearth_warm" if warm else "dgn_hearth", ax + 0.5, 1, 5.0, 0.0, 2.0)
        if warm:
            r.glow(ax, 3, 5, 9)
            r.lamps.append(((ax, 3, 5), 9, "dgn_hearth_warm"))
        r.stand("dgn_bellows", ax - 2 if i else ax + 2, 6, yaw=180.0 if i else 0.0, scale=1.1)
        r.stand("dgn_anvil", ax + (1 if i != 1 else -1), 10, yaw=(20.0, 200.0, -30.0)[i], scale=1.15)
    r.stand("dgn_chain_pile", 23, 9, yaw=40.0, scale=1.2)
    r.stand("dgn_coal_heap", 10, 5 + 4, yaw=20.0, scale=1.3)
    r.stand("dgn_coal_heap", 19, 9, yaw=200.0, scale=1.2)
    r.stand("dgn_bucket", 8, 9, yaw=10.0, scale=0.9)
    r.on_wall("dgn_forge_tools", 10, 2, 8, "north", scale=1.4)
    r.on_wall("dgn_forge_tools", 20, 2, 8, "north", scale=1.4)
    # --- the nave: the trough, the hoists on the ribs
    r.prop("dgn_trough", 15.5, 1, 15.5, 0.0, 1.6)
    for x in (14, 15, 16):
        r.block_prop(x, 1, 15)
    r.pendant("dgn_hoist", 9, 13, scale=1.5, yaw=0.0)
    r.pendant("dgn_hoist", 21, 17, scale=1.5, yaw=90.0)
    r.pendant("dgn_hoist", 15, 11, scale=1.6, yaw=45.0)
    r.pendant("dgn_chains_hang", 9, 18, scale=1.5)
    r.pendant("dgn_chains_hang", 21, 12, scale=1.5, yaw=90.0)
    r.stand("dgn_chain_pile", 6, 19, yaw=200.0, scale=1.3)
    r.stand("dgn_crates", 26, 20, yaw=10.0, scale=1.2)
    r.stand("dgn_casks", 4, 10, yaw=60.0, scale=1.1)
    # --- the bench aisle
    for x, side in ((5, 27), (8, 27), (22, 27), (25, 27)):
        r.on_wall("dgn_chain_rack", x, 2, 27, "south", scale=1.0 if x in (5, 25) else 1.0)
    r.stand("dgn_table", 6, 25, y=2, yaw=0.0, scale=1.1)
    r.stand("dgn_stool", 4, 26, y=2, yaw=30.0)
    r.stand("dgn_anvil", 24, 25, y=2, yaw=180.0, scale=1.1)
    r.stand("dgn_chain_pile", 26, 24, y=2, yaw=120.0)
    r.stand("dgn_sacks", 9, 26, y=2, yaw=200.0)
    r.on_wall("dgn_shackles", 3, 2, 25, "west", scale=1.1)
    r.on_wall("dgn_shackles", 27, 2, 26, "east", scale=1.1)
    # --- light
    for x, z in ((6, 16), (12, 12), (18, 18), (24, 14)):
        r.pendant("dgn_lamp_hang", x, z, drop=3, scale=1.5, level=15)
    for x in (9, 21):
        r.on_wall("dgn_lamp_wall", x, 3, 21, "south", scale=1.2, level=13)
    r.on_wall("dgn_lamp_wall", 6, 4, 27, "south", scale=1.1, level=11, slide=0.5)
    r.on_wall("dgn_lamp_wall", 24, 4, 27, "south", scale=1.1, level=11, slide=-0.5)
    r.on_wall("dgn_lamp_wall", 12, 3, 26, "west", scale=1.1, level=11)
    for z in (9, 21):
        r.on_wall("dgn_lamp_wall", 3, 3, z, "west", scale=1.2, level=11)
        r.on_wall("dgn_lamp_wall", 27, 3, z, "east", scale=1.2, level=11)
    r.loot = (15, 20)
    for p in ((7, 13), (12, 11), (18, 11), (23, 13), (9, 19), (21, 19), (12, 18), (18, 18), (15, 9)):
        r.pad(*p)
    for p in ((7, 25), (23, 25), (8, 24)):
        r.pad(p[0], p[1], 1)
    r.views = [((5.5, 2.6, 20.5), (22, 3, 8)), ((24.5, 3.6, 25.5), (8, 3, 9))]
    return r.finish()


# --------------------------------------------------------------------------------------------------- Mess Hall
@room
def f1_mess_hall():
    """Mess Hall: the long room where the turnkeys ate, under a high barrel vault. West a low aisle with the
    watch's gallery over it (they ate under guard as well), east the kitchen behind its serving hatch. The last
    meal: bowls still on the north tables, the south benches kicked over towards the south door, which is the
    way everybody ran."""
    r = core.Room("f1_mess_hall", 31, 14, depth=2, cls="MEDIUM", title="Mess Hall")
    T = F1
    ribs = (6, 12, 18, 24)
    bays = ((7, 11), (13, 17), (19, 23))
    r.carve(kit.hall(r, 8, 2, 22, 28, spring=7, rise=4, axis="z", y0=1, ribs=ribs))
    r.carve(r.box(3, 1, 2, 6, 4, 22))                                             # the aisle under the gallery
    r.carve(r.box(3, 6, 2, 6, 9, 22))                                             # the watch's gallery
    r.carve(r.box(3, 1, 23, 6, 9, 28))                                            # the stair to it
    for z1, z2 in bays:
        r.carve(r.box(7, 1, z1, 7, 3, z2) | r.box(7, 4, z1 + 1, 7, 4, z2 - 1))    # the arcade: low flat arches
        r.carve(r.box(7, 6, z1, 7, 8, z2))                                        # and the gallery's openings
        r.carve(r.box(23, 6, z1 + 1, 23, 8, z2 - 1))                              # blind ones opposite
    r.carve(r.box(7, 6, 3, 7, 8, 5))
    r.carve(r.box(7, 1, 25, 7, 3, 27) | r.box(7, 4, 26, 7, 4, 26))
    r.carve(r.box(24, 1, 8, 28, 4, 22))                                           # the kitchen
    r.carve(r.box(23, 2, 13, 23, 3, 17))                                          # its hatch
    r.carve(r.box(23, 1, 20, 23, 3, 21))                                          # and its door
    r.door("MINZ", deep=2)
    r.door("MAXZ", deep=2)
    r.door("MINX", deep=4)
    floor, wall, ceil = shell(r)
    in_hall = (r.X >= 8) & (r.X <= 22)
    kit.paint(r, np.isin(r.Z, ribs) & (ceil | wall) & in_hall, T["rib"])
    kit.band(r, wall & (r.X >= 7) & (r.X <= 23), 5, T["band"])
    kit.paint(r, wall & (r.X == 24) & (r.Y >= 6), "deepslate_bricks")             # the back of the blind arches
    kit.paint(r, floor & (r.Y == 0) & in_hall & (np.abs(r.X - 15) <= 1), T["aisle"], 4.0)
    kit.paint(r, floor & (r.Y == 0) & (r.X >= 3) & (r.X <= 22) & (np.abs(r.Z - 15) <= 1), T["aisle"], 4.0)
    kit.paint(r, floor & (r.Y == 0) & (r.X >= 24), [("cobbled_deepslate", 3), ("deepslate_tiles", 2),
                                                     ("blackstone", 1.0)], 2.0)
    kit.paint(r, (wall | ceil) & (r.X >= 26) & (r.Z <= 12) & (r.Y >= 3), [("deepslate_bricks", 3),
                                                                          ("blackstone", 2)], 2.0)
    kit.damp(r, T, floor, wall, [(27, 20, 2.5), (4, 3, 2.5)])
    kit.steps(r, 3, 1, 27, "north", 5, T["stair"], width=2)
    for z1, z2 in bays:                                                           # the rail
        kit.bars(r, 7, 6, z1, 7, 6, z2)
    kit.bars(r, 7, 6, 3, 7, 6, 5)
    kit.bars(r, 5, 6, 22, 6, 6, 22)
    for z1, z2 in bays:
        for z in (z1, z2):
            r.set(7, 8, z, stair(T["stair"], "south" if z == z1 else "north", top=True))
            r.set(7, 3, z, stair(T["stair"], "south" if z == z1 else "north", top=True))
    for z in range(13, 18):
        for y in (2, 3):
            r.block_prop(23, y, z)
    # --- the tables: the north pair as they were left, the south pair after the rush
    for x in (11.0, 20.0):
        r.prop("dgn_table_long", x, 1, 9.5, 90.0, 1.5)
        for dx in (-1.15, 1.15):
            for z in (8.4, 10.6):
                r.prop("dgn_bench", x + dx, 1, z, 90.0, 1.4)
    r.prop("dgn_table_long", 10.8, 1, 21.3, 82.0, 1.5)
    r.prop("dgn_table_long", 19.6, 1, 21.6, 104.0, 1.5)
    r.prop("dgn_bench", 9.6, 1, 20.4, 84.0, 1.4)
    r.prop("dgn_bench_over", 12.4, 1, 22.6, 60.0, 1.4)
    r.prop("dgn_bench_over", 13.2, 1, 19.6, 110.0, 1.4)
    r.prop("dgn_bench_over", 17.6, 1, 22.9, 130.0, 1.4)
    r.prop("dgn_bench_over", 18.2, 1, 19.8, 75.0, 1.4)
    r.prop("dgn_bench", 21.0, 1, 20.6, 100.0, 1.4)
    r.prop("dgn_bench_over", 14.4, 1, 25.6, 20.0, 1.4)                            # carried along to the door
    r.stand("dgn_stool", 16, 26, yaw=40.0, scale=1.1)
    r.stand("dgn_bucket", 13, 27, yaw=80.0)
    # --- the hatch and the kitchen
    r.prop("dgn_counter", 23.5, 2, 14.3, 90.0, 1.2)
    r.prop("dgn_counter", 23.5, 2, 16.7, 270.0, 1.2)
    r.prop("dgn_hearth", 26.5, 1, 9.0, 0.0, 1.6)
    r.stand("dgn_kettle", 26, 11, yaw=20.0, scale=1.5)
    r.stand("dgn_kettle", 25, 15, yaw=200.0, scale=1.3, dx=0.3)
    r.stand("dgn_table", 27, 15, yaw=90.0, scale=1.2)
    r.stand("dgn_sacks", 28, 18, yaw=30.0, scale=1.2)
    r.stand("dgn_casks", 28, 21, yaw=200.0, scale=1.2)
    r.stand("dgn_crates", 25, 22, yaw=10.0, scale=1.1)
    r.stand("dgn_bucket", 24, 18, yaw=0.0)
    r.stand("dgn_coal_heap", 24, 9, yaw=90.0, scale=1.1)
    # --- the ends of the hall, the aisle
    r.stand("dgn_casks", 9, 3, yaw=30.0, scale=1.4)
    r.stand("dgn_casks", 21, 3, yaw=250.0, scale=1.3)
    r.stand("dgn_crates", 20, 27, yaw=120.0, scale=1.2)
    r.on_wall("dgn_notice", 19, 2, 2, "north", scale=1.2)
    r.stand("dgn_sacks", 4, 4, yaw=100.0, scale=1.2)
    r.stand("dgn_crates", 3, 9, yaw=0.0, scale=1.2)
    r.stand("dgn_bench", 3, 20, yaw=90.0, scale=1.3)
    r.on_wall("dgn_keyboard", 3, 2, 19, "west", scale=1.1)
    # --- the gallery: where the watch sat over them
    r.stand("dgn_bench", 4, 9, y=6, yaw=90.0, scale=1.3)
    r.stand("dgn_stool", 5, 15, y=6, yaw=20.0)
    r.stand("dgn_table", 4, 16, y=6, yaw=90.0, scale=1.0)
    r.stand("dgn_crates", 3, 3, y=6, yaw=40.0, scale=1.1)
    r.on_wall("dgn_shackles", 3, 7, 12, "west", scale=1.1)
    # --- light: three wheels down the hall, cage lamps on the rib piers
    for z in (9, 15, 21):
        r.pendant("dgn_chandelier", 15, z, drop=3, scale=1.8, level=15)
    for z in ribs:
        r.on_wall("dgn_lamp_wall", 9, 3, z, "west", scale=1.2, level=12)
        r.on_wall("dgn_lamp_wall", 21, 3, z, "east", scale=1.2, level=12)
    r.on_wall("dgn_lamp_wall", 3, 3, 12, "west", scale=1.0, level=11)
    r.on_wall("dgn_lamp_wall", 3, 3, 5, "west", scale=1.0, level=10)
    r.on_wall("dgn_lamp_wall", 6, 3, 28, "south", scale=1.0, level=11)
    r.on_wall("dgn_lamp_wall", 3, 7, 10, "west", scale=1.0, level=12)
    r.on_wall("dgn_lamp_wall", 3, 7, 18, "west", scale=1.0, level=12)
    r.on_wall("dgn_lamp_wall", 28, 3, 13, "east", scale=1.0, level=12)
    r.on_wall("dgn_lamp_wall", 26, 3, 22, "south", scale=1.0, level=11)
    r.pendant("dgn_lamp_hang", 26, 18, level=13)
    r.loot = (26, 17)
    for p in ((15, 8), (15, 15), (15, 22), (10, 15), (20, 15), (12, 5), (18, 5), (9, 26), (18, 26)):
        r.pad(*p)
    r.pad(5, 10, 5)
    r.pad(5, 18, 5)
    r.pad(26, 19)
    r.views = [((15.5, 2.6, 3.5), (15, 3, 24)), ((5.5, 7.6, 4.5), (18, 2, 20)), ((9.5, 2.6, 14.5), (23, 3, 15.5))]
    return r.finish()


# --------------------------------------------------------------------------------------------- Drowned Cistern
@room
def f1_cistern():
    """Drowned Cistern: the prison's water, under low groin vaults on sixteen piers. The sluice stuck open long
    ago and the water came up to the walks: a cross of causeways and a walk round the walls are all that is dry,
    the south-west corner has gone under with a piece of the vault. On the platform between four piers a keeper
    sits where the punt left him. The water is shallow at every edge: whatever goes in walks out."""
    r = core.Room("f1_cistern", 31, 10, depth=4, cls="MEDIUM", title="Drowned Cistern")
    T = F1
    lines = (7, 12, 18, 23)
    lo, hi = 2, 28
    r.carve(groin(r, lines, lo, hi, spring=3, rise=3))
    r.carve(kit.dome(r, 4.0, 26.0, 3.2, spring=5, rise=3, y0=5) & (r.X >= 2) & (r.Z <= 28))   # the fallen bay
    xs, zs = np.meshgrid(np.arange(r.S), np.arange(r.S))                          # the plan, [z][x]
    inside = (xs >= lo) & (xs <= hi) & (zs >= lo) & (zs <= hi)
    pier = np.isin(xs, lines) & np.isin(zs, lines)
    walk = (xs <= 4) | (xs >= 26) | (zs <= 4) | (zs >= 26) | (np.abs(xs - 15) <= 1) | (np.abs(zs - 15) <= 1)
    walk |= (np.abs(xs - 15) <= 2) & (np.abs(zs - 15) <= 2)                       # the crossing
    walk |= (xs >= 19) & (xs <= 22) & (zs >= 19) & (zs <= 22)                     # the platform
    sunk = (xs <= 6) & (zs >= 24) & inside
    wet = inside & ~pier & (~walk | sunk)
    depth = np.clip(ndimage.distance_transform_cdt(wet, metric="chessboard"), 0, 3)
    depth = np.where(sunk & wet, 1, depth)
    for k in (1, 2, 3):
        r.carve(np.broadcast_to(wet & (depth >= k), r.X.shape) & (r.Y == 1 - k))
    for side in core.SIDES:
        r.door(side, deep=2)
    floor, wall, ceil = shell(r)
    wet3 = np.broadcast_to(wet, r.X.shape)
    kit.paint(r, (floor | wall) & (r.Y <= -1), [("deepslate_tiles", 3), ("blackstone", 2.5),
                                                ("cobbled_deepslate", 1.5)], 2.0)
    kerb = np.broadcast_to(ndimage.binary_dilation(wet, structure=np.ones((3, 3), bool)) & ~wet & ~pier, r.X.shape)
    kit.paint(r, floor & (r.Y == 0) & ~kerb & ((np.abs(r.X - 15) <= 1) | (np.abs(r.Z - 15) <= 1)), T["aisle"], 4.0)
    kit.paint(r, floor & (r.Y == 0) & kerb, T["trim"])
    kit.paint(r, ceil & (np.isin(r.X, lines) | np.isin(r.Z, lines)), T["rib"])
    kit.paint(r, (wall | ceil) & (r.Y >= 5) & (r.X <= 8) & (r.Z >= 22) & (np.hypot(r.X - 4, r.Z - 26) < 4.4),
              [("cobbled_deepslate", 3), ("tuff", 2), ("deepslate", 2)], 1.6)
    kit.damp(r, T, floor, wall, [(9, 2, 3.0), (21, 2, 3.0), (3, 25, 4.0), (28, 9, 2.5), (20, 28, 2.5)])
    r.put(wet3 & (r.Y <= 0) & r.air, "water")
    for x in lines:
        for z in lines:
            kit.pier(r, x, z, 0, 3, T)
            r.set(x, 4, z, T["cap"])
    kit.grate(r, 14, 14, 16, 16, y=0, pit=2, water=True)                          # the overflow under the crossing
    for x in range(2, 8):                                                         # what came down in the corner
        for z in range(22, 29):
            d = math.hypot(x - 2.6, z - 27.4)
            h = 4.4 - 0.85 * d + (core.hash01(x, 5, z, r.seed) - 0.5) * 1.3
            for y in range(0, int(math.floor(h))):
                rubble(r, x, y, z)
            top = max(0, int(math.floor(h)))
            if h > 0.5 and h - math.floor(h) > 0.5 and r.name(x, top, z) in ("air", "water"):
                r.set(x, top, z, slab("cobbled_deepslate" if (x + z) % 2 else "tuff") if top > 0 else
                      "cobbled_deepslate_slab[type=bottom,waterlogged=true]")
    for z in (20, 21):                                                            # two planks of a bridge
        r.set(17, 0, z, "dark_oak_slab[type=top,waterlogged=true]")
    # --- the keepers' things
    r.prop("dgn_sluice", 17.5, 1, 13.5, 0.0, 1.5)
    r.block_prop(17, 1, 13)
    r.prop("dgn_punt", 24.3, 0.62, 23.6, 35.0, 1.5)                               # adrift, nosed into the corner
    r.stand("dgn_skeleton", 21, 22, yaw=180.0, scale=1.1)
    r.stand("dgn_bucket", 20, 19, yaw=40.0)
    r.stand("dgn_crates", 22, 19, yaw=100.0, scale=1.1)
    r.on_wall("dgn_keyboard", 22, 2, 22, "east", scale=1.0)
    for x, z, side in ((9, 2, "north"), (21, 2, "north"), (28, 9, "east"), (20, 28, "south")):
        r.on_wall("dgn_pipe", x, 3, z, side, scale=1.4)
    r.prop("dgn_crates", 10.4, 0.5, 9.6, 25.0, 1.2)                               # stores that floated off
    r.prop("dgn_casks", 9.3, 0.45, 20.2, 70.0, 1.1)
    r.prop("dgn_casks", 20.7, 0.45, 8.4, 200.0, 1.0)
    r.stand("dgn_casks", 27, 3, yaw=20.0, scale=1.2)
    r.stand("dgn_crates", 27, 27, yaw=60.0, scale=1.2)
    r.stand("dgn_winch", 3, 3, yaw=135.0, scale=1.2)
    r.stand("dgn_chain_pile", 4, 4, yaw=30.0)
    r.stand("dgn_sacks", 3, 20, yaw=300.0, scale=1.1)
    r.prop("dgn_beam_fallen", 5.6, 1.0, 24.6, 215.0, 1.5)
    r.prop("dgn_shore", 3.5, 1, 22.5, 0.0, 1.0)
    r.stand("dgn_barrow", 26, 20, yaw=80.0, scale=1.1)
    for x, z in ((9, 9), (21, 21), (9, 20), (21, 10)):
        r.pendant("dgn_chains_hang", x, z, scale=1.3, yaw=45.0 * (x + z))
    # --- light: over the causeways, on the piers over the water, on the walls of the walk
    for x, z in ((15, 9), (15, 21), (9, 15), (21, 15)):
        r.pendant("dgn_lamp_hang", x, z, scale=1.3, level=15)
    for x, z, side in ((13, 12, "west"), (17, 18, "east"), (12, 17, "north"), (18, 13, "south"),
                       (8, 7, "west"), (22, 7, "east"), (23, 22, "south"), (7, 19, "north"),
                       (19, 23, "west")):
        r.on_wall("dgn_lamp_wall", x, 2, z, side, scale=1.0, level=13)
    for a in (9, 21):
        r.on_wall("dgn_lamp_wall", 2, 3, a, "west", scale=1.1, level=12)
        r.on_wall("dgn_lamp_wall", 28, 3, a, "east", scale=1.1, level=12)
        r.on_wall("dgn_lamp_wall", a, 3, 28, "south", scale=1.1, level=12, slide=1.0)
    r.on_wall("dgn_lamp_wall", 8, 3, 2, "north", scale=1.1, level=12, slide=-1.0)
    r.on_wall("dgn_lamp_wall", 22, 3, 2, "north", scale=1.1, level=12, slide=1.0)
    r.loot = (21, 20)
    for p in ((15, 8), (15, 22), (8, 15), (22, 15), (3, 7), (27, 7), (27, 23), (7, 3), (23, 27), (20, 21),
              (17, 17), (13, 13)):
        r.pad(*p)
    r.views = [((3.5, 2.6, 3.5), (20, 1.5, 19)), ((15.5, 2.6, 16.5), (23, 1.5, 23)), ((9.5, 2.6, 21.5), (3, 2.2, 27))]
    return r.finish()


# ---------------------------------------------------------------------------------------------- Collapsed Wing
@room
def f1_collapsed_wing():
    """Collapsed Wing: a passage with a tier of cells over it. The floor between gave way: the upper tier lies in
    the passage as a hill of broken vault, and the way from door to door is over the top of it, past the cells
    that are left hanging on their ledges. Somebody started to clear it and to shore the ends, and stopped."""
    r = core.Room("f1_collapsed_wing", 31, 16, depth=2, cls="MEDIUM", title="Collapsed Wing")
    T = F1
    cells = ((8, 10), (12, 14), (16, 18), (20, 22))
    r.carve(kit.hall(r, 9, 2, 21, 28, spring=4, rise=3, axis="z", y0=1, ribs=(6, 24)))      # the passage
    r.carve(kit.hall(r, 6, 7, 24, 23, spring=11, rise=4, axis="z", y0=9, ribs=(11, 19)))    # the tier over it
    r.carve(r.box(9, 5, 10, 21, 8, 20))                                           # where the floor went
    for z1, z2 in cells:
        r.carve(kit.arch_opening(r, "x", z1, z2, 5, -3, spring=10, y0=9))
        r.carve(kit.arch_opening(r, "x", z1, z2, 25, 3, spring=10, y0=9))
    r.carve(kit.arch_opening(r, "z", 13, 17, 6, -2, spring=10, y0=9))             # the tier went on: choked
    r.carve(kit.arch_opening(r, "z", 13, 17, 24, 2, spring=10, y0=9))
    r.door("MINZ", deep=2)
    r.door("MAXZ", deep=2)
    floor, wall, ceil = shell(r)
    kit.dado(r, T, wall, 9, 10)
    kit.paint(r, np.isin(r.Z, (6, 24)) & (ceil | wall) & (r.Y <= 8) & (r.X >= 9) & (r.X <= 21), T["rib"])
    kit.paint(r, np.isin(r.Z, (11, 19)) & (ceil | wall) & (r.Y >= 9) & (r.X >= 6) & (r.X <= 24), T["rib"])
    kit.paint(r, wall & (r.Y >= 5) & (r.Y <= 8) & (r.Z >= 9) & (r.Z <= 21),       # the torn edge of the floor
              [("cobbled_deepslate", 3), ("cracked_deepslate_bricks", 2), ("tuff", 2), ("deepslate_bricks", 1)], 1.5)
    kit.paint(r, floor & (r.Y == 8), [("deepslate_tiles", 4), ("cracked_deepslate_tiles", 2.5),
                                      ("cobbled_deepslate", 1.5)], 2.0)
    kit.paint(r, floor & (r.Y == 0) & (np.abs(r.X - 15) <= 1), T["aisle"], 4.0)
    for x in range(9, 22):                                                        # the edge, bitten
        for z in (9, 21):
            if core.hash01(x, 3, z, r.seed) > 0.5:
                r.clear(x, 8, z)
                if abs(x - 15) <= 5 and core.hash01(x, 4, z, r.seed) > 0.4:
                    r.set(x, 8, z, slab("deepslate_tile", top=True))
    # --- the hill: a ridge under the tier's middle, running out under what is left of the passage vault
    top = {}
    clear = ((12, 11), (19, 12), (11, 18), (18, 19), (16, 13), (13, 3), (19, 3), (19, 27), (11, 27), (10, 4), (20, 4),
             (10, 26))                  # where things lie on it
    for x in range(9, 22):
        for z in range(3, 28):
            d = abs(z - (15 + 1.2 * math.sin(x * 0.9)))
            away = min(1.0, max(0.0, (d - 2.0) / 3.0))
            h = 8.0 if d <= 1.5 else 8.0 - (d - 1.5) * 0.95
            h -= 0.9 * max(0, abs(x - 15) - 4) * away
            h += (core.value(np.array(float(x)), np.array(float(z)), 2.6, r.seed + 9) - 0.5) * 2.2 * away
            h = min(h, 7.0 if abs(x - 15) <= 3 else 8.0)                      # a saddle between the ledges
            if h < 0.5:
                continue
            full = int(math.floor(h))
            for y in range(1, full + 1):
                if r.is_air(x, y, z):
                    rubble(r, x, y, z)
            n = core.hash01(x, 11, z, r.seed)
            if full >= 1 and n < 0.22 and not r.is_air(x, full, z):
                r.set(x, full, z, "cracked_deepslate_tiles" if n < 0.1 else "deepslate_tiles")    # floor, fallen
            half = h - full >= 0.5 and full < 7 and (x, z) not in clear and r.is_air(x, full + 1, z)
            if half:
                r.set(x, full + 1, z, slab(("cobbled_deepslate", "tuff", "deepslate_tile")[int(n * 3)]))
            top[(x, z)] = full + (1 if half else 0)
    for (x, z, n, face) in ((11, 13, 2, "east"), (19, 17, 3, "west"), (12, 22, 2, "north"), (18, 8, 2, "south"),
                            (10, 9, 1, "east"), (20, 21, 1, "west")):         # stumps of the ribs that held the floor
        y0 = top.get((x, z), 0) + 1
        for y in range(y0, y0 + n):
            if r.is_air(x, y, z):
                r.set(x, y, z, "polished_deepslate")
        if r.is_air(x, y0 + n, z):
            r.set(x, y0 + n, z, stair("deepslate_brick", face))
        top[(x, z)] = y0 + n
    for (x, z, face) in ((13, 9, "north"), (14, 9, "north"), (16, 21, "south"), (17, 21, "south"), (17, 12, "west")):
        y0 = top.get((x, z), 0) + 1                                           # slabs of the floor, tilted where they fell
        if r.is_air(x, y0, z):
            r.set(x, y0, z, stair("deepslate_tile", face))
            top[(x, z)] = y0
    kit.heap(r, 15, 5.2, 3.0, 3.2, T, y0=9, seed=5)
    kit.heap(r, 15, 24.8, 3.0, 3.2, T, y0=9, seed=6)
    # --- the cells that are left
    for i, (z1, z2) in enumerate(cells):
        for side in (0, 1):
            bx = 5 if side == 0 else 25
            inner = 3 if side == 0 else 27
            is_open = (i + side) % 3 == 0
            kit.bars(r, bx, 9, z1, bx, 11, z2, gap=(bx, 9, z1 + 1, bx, 10, z1 + 1) if is_open else None)
            kind = (i * 2 + side) % 4
            if kind == 0:
                r.stand("dgn_bunk", inner, z1 + 1, y=9, yaw=0.0)
                r.stand("dgn_bucket", inner + (1 if side == 0 else -1), z2, y=9, yaw=30.0, scale=0.9)
            elif kind == 1:
                r.stand("dgn_bunk_torn", inner, z1 + 1, y=9, yaw=180.0)
                r.stand("dgn_straw", inner + (1 if side == 0 else -1), z1, y=9, yaw=70.0)
            elif kind == 2:
                r.stand("dgn_straw", inner, z2, y=9, yaw=20.0)
                r.on_wall("dgn_shackles", inner, 10, z1 + 1, "west" if side == 0 else "east")
            else:
                r.stand("dgn_skeleton", inner, z1 + 1, y=9, yaw=90.0 if side == 0 else 270.0)
                r.stand("dgn_straw", inner, z2, y=9, yaw=200.0)
    # --- what lies on the hill, what was done about it
    r.prop("dgn_beam_fallen", 12.5, top[(12, 11)] + 1, 11.5, 70.0, 1.7)
    r.prop("dgn_beam_fallen", 18.6, top[(18, 19)] + 1, 19.4, 250.0, 1.7)
    r.prop("dgn_beam_fallen", 16.5, top[(16, 13)] + 1, 12.6, 20.0, 1.4)
    r.prop("dgn_bunk_torn", 19.5, top[(19, 12)] + 1, 12.5, 35.0, 1.0)
    r.prop("dgn_chain_pile", 11.5, top[(11, 18)] + 1, 18.5, 110.0, 1.1)
    on = lambda x, z: top.get((x, z), 0) + 1                                      # feet level on the hill
    r.prop("dgn_shore", 10.5, on(10, 4), 4.5, 90.0, 1.0)
    r.prop("dgn_shore", 20.5, on(20, 4), 4.5, 90.0, 1.0)
    r.prop("dgn_shore", 10.5, on(10, 26), 26.5, 90.0, 1.0)
    r.stand("dgn_barrow", 13, 3, y=on(13, 3), yaw=200.0, scale=1.1)
    r.stand("dgn_crates", 19, 3, y=on(19, 3), yaw=20.0, scale=1.2)
    r.stand("dgn_sacks", 20, 2, yaw=120.0)
    r.stand("dgn_barricade", 19, 27, y=on(19, 27), yaw=80.0, scale=1.1)
    r.stand("dgn_bucket", 11, 27, y=on(11, 27), yaw=0.0)
    r.stand("dgn_barrow", 7, 9, y=9, yaw=100.0)
    r.stand("dgn_crates", 23, 23, y=9, yaw=40.0, scale=1.1)
    r.on_wall("dgn_keyboard", 6, 10, 15, "west")
    r.on_wall("dgn_notice", 24, 10, 15, "east", scale=1.1)
    # --- light
    for x, z, drop in ((15, 9, 3), (15, 21, 3), (15, 15, 2)):
        r.pendant("dgn_lamp_hang", x, z, drop=drop, scale=1.3, level=15, y=10)
    for z in (11, 19):
        r.on_wall("dgn_lamp_wall", 7, 10, z, "west", scale=1.1, level=13)
        r.on_wall("dgn_lamp_wall", 23, 10, z, "east", scale=1.1, level=13)
    for z in (4, 26):
        r.on_wall("dgn_lamp_wall", 9, 3, z, "west", scale=1.1, level=13)
        r.on_wall("dgn_lamp_wall", 21, 3, z, "east", scale=1.1, level=13)
    for z in (4, 26):
        r.pendant("dgn_lamp_hang", 15, z, scale=1.2, level=14)
    for z in (10, 20):
        r.on_wall("dgn_lamp_wall", 9, 7, z, "west", scale=1.0, level=12)
        r.on_wall("dgn_lamp_wall", 21, 7, z, "east", scale=1.0, level=12)
    r.loot = (12, 27)        # better: (7, 21, 8) on the west ledge, once views.py draws a loot anchor with a dy
    for p in ((15, 6), (12, 4), (18, 4), (15, 24), (12, 26), (18, 26), (15, 10), (15, 20)):
        r.pad(p[0], p[1], top.get(p, 0))
    r.pad(15, 15, top[(15, 15)])
    for p in ((7, 15), (23, 15), (7, 8), (23, 22)):
        r.pad(p[0], p[1], 8)
    r.views = [((15.5, 2.6, 2.6), (15, 7, 15)), ((7.5, 10.6, 8.5), (20, 6, 20)), ((15.5, 9.6, 14.5), (15, 3, 28))]
    return r.finish()


# ------------------------------------------------------------------------------------------- The Question Room
@room
def f1_question_room():
    """The Question Room: a round room under a dome. The floor in the middle is sunk three steps of a man, and
    the chair stands down there alone under the one lamp. Round the rim, behind a parapet, the desks of the
    council's clerks: every answer was written down, rolled, tied and shelved in the alcove. Everything is in
    its place. The cloth on the tray table is clean. That is the worst of it."""
    r = core.Room("f1_question_room", 31, 13, depth=5, cls="MEDIUM", title="The Question Room")
    T = F1
    c = 15
    d = np.hypot(r.X - c, r.Z - c)
    r.carve(kit.dome(r, c, c, 11.5, spring=5, rise=5))
    r.carve((d < 6.5) & (r.Y >= -2) & (r.Y <= 0))                                 # the floor of the question
    r.carve(kit.arch_opening(r, "x", 12, 18, 27, 2, spring=2))                    # the records
    r.carve(r.box(5, -2, 14, 8, -1, 16))                                          # where the next one waited
    r.carve(r.box(15, -2, 23, 15, -2, 23))                                        # the cache
    r.door("MINZ", deep=4)
    r.door("MINX", deep=4)
    r.door("MAXZ", deep=4)
    floor, wall, ceil = shell(r)
    kit.dado(r, T, wall, -2, 0)
    kit.band(r, wall & (d > 10), 5, T["band"])
    kit.paint(r, (ceil | wall) & (r.Y >= 6) & ((r.X == c) | (r.Z == c)), T["rib"])
    kit.paint(r, ceil & (d < 1.5), T["cap"])
    kit.paint(r, floor & (r.Y == 0) & (d >= 6.5) & (d < 7.5), T["trim"])
    kit.paint(r, wall & (r.Y == 0) & (d < 8), T["trim"])
    kit.paint(r, floor & (r.Y == 0) & (d >= 7.5) & ((np.abs(r.X - c) <= 1) | (np.abs(r.Z - c) <= 1)), T["aisle"], 4.0)
    kit.paint(r, floor & (r.Y == -3), [("deepslate_tiles", 5), ("polished_deepslate", 1.5)], 2.0)
    kit.paint(r, floor & (r.Y == -3) & (d < 2.5), T["aisle"], 5.0)
    kit.paint(r, floor & (r.Y == -3) & (d >= 3.5) & (d < 4.5), T["trim"])
    for z in range(7, 24):                                                        # the rail, stone posts in it
        for x in range(7, 24):
            dd = math.hypot(x - c, z - c)
            if 6.5 <= dd < 7.5 and not (x >= 21 and 14 <= z <= 16):
                post = abs(x - c) == abs(z - c) or abs(x - c) == 3 or abs(z - c) == 3
                r.set(x, 1, z, "polished_deepslate_wall" if post else "iron_bars")
    kit.steps(r, 19, -2, 14, "east", 3, T["stair"], width=3)
    kit.bars(r, 8, -2, 14, 8, -1, 16)
    r.fill(14, -2, 14, 16, -2, 16, "polished_deepslate")                           # the block the chair is bolted to
    kit.grate(r, 15, 17, 15, 17, y=-3, pit=1)
    r.set(15, -2, 22, "cracked_deepslate_bricks")
    r.mark("secret", 15, -2, 22, cache=[15, -2, 23])
    # --- the floor of the question
    r.prop("dgn_chair", 15.5, -1, 15.5, 0.0, 1.3)
    r.block_prop(15, -1, 15)
    r.block_prop(15, 0, 15)
    r.prop("dgn_tray_table", 17.8, -2, 15.6, 100.0, 1.1)
    r.prop("dgn_stool", 15.5, -2, 19.2, 0.0, 1.0)                                 # where the one who asked sat
    r.stand("dgn_bucket", 12, 16, y=-2, yaw=50.0, scale=0.9)
    r.pendant("dgn_lamp_hang", 15, 15, drop=7, scale=1.6, level=15)
    r.stand("dgn_straw", 6, 15, y=-2, yaw=30.0)
    r.stand("dgn_bucket", 7, 16, y=-2, yaw=0.0, scale=0.8)
    r.on_wall("dgn_shackles", 5, -2, 14, "west", scale=0.9)
    for x in (5, 6, 7):                                                           # nobody gets in there (and check.py
        for z in (14, 15, 16):                                                    # would drop through the floor above)
            r.block_prop(x, -1, z)
    # --- the clerks
    for i, a in enumerate((30, 60, 120, 150, 210, 240, 300, 330)):
        ca, sa = math.cos(math.radians(a)), math.sin(math.radians(a))
        r.prop("dgn_desk", c + 0.5 + 9.0 * ca, 1, c + 0.5 + 9.0 * sa, a + 90.0, 1.2)
        if i != 5:
            r.prop("dgn_stool", c + 0.5 + 10.2 * ca, 1, c + 0.5 + 10.2 * sa, a + 90.0, 1.0)
        if i in (0, 3, 4, 7):
            b = a + (17 if i in (0, 4) else -17)
            lx, lz = c + 0.5 + 9.4 * math.cos(math.radians(b)), c + 0.5 + 9.4 * math.sin(math.radians(b))
            r.lamp("dgn_lamp_stand", lx, 1, lz, a + 90.0, 13, 1.0, cell=(int(lx), 2, int(lz)))
    for x, z in ((21, 21), (9, 21), (9, 9), (21, 9)):
        r.pendant("dgn_lamp_hang", x, z, drop=1, scale=1.2, level=13)
    for x, z in ((15, 23), (7, 15), (15, 7)):
        r.pendant("dgn_lamp_hang", x, z, drop=1, scale=1.0, level=12)
    # --- the wall behind the clerks: the rolls of the day, the council's cloth
    for (x, z, side, name, sc, y) in ((9, 8, "north", "dgn_roll_board", 1.5, 2), (21, 8, "north", "dgn_roll_board", 1.5, 2),
                                      (9, 22, "south", "dgn_roll_board", 1.5, 2), (21, 22, "south", "dgn_notice", 1.4, 2),
                                      (8, 9, "west", "dgn_banner", 1.6, 3), (8, 21, "west", "dgn_banner", 1.6, 3),
                                      (22, 9, "east", "dgn_crown_banner", 1.6, 3), (22, 21, "east", "dgn_crown_banner", 1.6, 3)):
        wx, wz = r.wall_cell(x, y, z, side)
        r.on_wall(name, wx, y, wz, side, scale=sc)
    # --- the records
    for z in (13, 15, 17):
        r.on_wall("dgn_shelves", 28, 1, z, "east", scale=1.5)
    r.stand("dgn_crates", 27, 12, yaw=10.0, scale=1.0)
    r.stand("dgn_desk", 25, 18, yaw=270.0, scale=1.1)
    r.stand("dgn_candles", 27, 18, yaw=0.0)
    r.pendant("dgn_lamp_hang", 27, 15, scale=1.0, level=12)
    r.loot = (27, 15)
    for p in ((21, 21), (9, 21), (9, 9), (21, 9), (15, 6), (6, 15), (15, 24), (24, 15)):
        r.pad(*p)
    for p in ((12, 12), (18, 12), (15, 19)):
        r.pad(p[0], p[1], -3)
    r.views = [((15.5, 2.7, 25.5), (15, -0.5, 15)), ((22.5, 2.7, 9.5), (13, -2, 17)), ((15.5, -0.4, 20.4), (15.5, 0.6, 14))]
    return r.finish()


# -------------------------------------------------------------------------------------------- Turnkeys' Chapel
@room
def f1_chapel():
    """Turnkeys' Chapel: the keepers' own, cut as a cross. A short nave under a barrel vault, an apse one step up
    with the altar and the first Warden's key, low arms to the side doors. No turnkey ever left the prison: the
    niches down the walls are filled to their heads with them, the keys hang by the piers, and somebody still
    lights the candles. One of them lies by the last pew."""
    r = core.Room("f1_chapel", 31, 15, depth=2, cls="MEDIUM", title="Turnkeys' Chapel")
    T = F1
    ribs = (11, 19, 23, 27)
    r.carve(kit.hall(r, 10, 10, 20, 28, spring=6, rise=5, axis="z", y0=1, ribs=ribs))
    r.carve(kit.dome(r, 15, 9, 5.5, spring=6, rise=5, y0=1) & (r.Z >= 10))
    r.carve(kit.dome(r, 15, 9, 5.5, spring=6, rise=5, y0=2) & (r.Z <= 9))        # the apse, a step up
    r.carve(kit.hall(r, 2, 12, 9, 18, spring=3, rise=3, axis="x", y0=1))          # the arms
    r.carve(kit.hall(r, 21, 12, 28, 18, spring=3, rise=3, axis="x", y0=1))
    niches = []
    for z1 in (20, 24):                                                           # the niches of the nave
        niches += [("x", z1, 9, -1, "west"), ("x", z1, 21, 1, "east")]
    for x1 in (4, 24):                                                            # and of the arms
        niches += [("z", x1, 11, -1, "north"), ("z", x1, 19, 1, "south")]
    for face, a1, b, depth, side in niches:
        r.carve(kit.arch_opening(r, face, a1, a1 + 2, b, depth, spring=2))
    r.carve(r.box(15, 2, 2, 15, 2, 2))                                            # the cache behind the altar
    for x in (13, 15, 17):                                                        # three lights over it
        r.carve(r.box(x, 4, 3, x, 5, 3))
    r.door("MAXZ", deep=2)
    r.door("MINX", deep=2)
    r.door("MAXX", deep=2)
    floor, wall, ceil = shell(r)
    in_nave = (r.X >= 10) & (r.X <= 20)
    apse = (r.Z <= 9)
    kit.dado(r, T, wall & apse, 2, 3)
    kit.paint(r, np.isin(r.Z, ribs) & (ceil | wall) & in_nave & (r.Z >= 10), T["rib"])
    kit.band(r, wall & in_nave, 6, T["cap"])
    kit.paint(r, ceil & apse, [("deepslate_bricks", 3), ("tuff_bricks", 2), ("polished_deepslate", 1)], 2.0)
    kit.paint(r, floor & apse & (r.Y == 1), [("polished_deepslate", 3), ("deepslate_tiles", 1)], 3.0)
    kit.paint(r, floor & (r.Y == 0) & in_nave & (np.abs(r.X - 15) <= 1), T["aisle"], 4.0)
    kit.paint(r, floor & (r.Y == 0) & (np.abs(r.Z - 15) <= 1), T["aisle"], 4.0)
    for face, a1, b, depth, side in niches:                                       # the back of a niche: dark
        back = b + depth
        m = (r.X == back) & (r.Z >= a1) & (r.Z <= a1 + 2) if face == "x" else \
            (r.Z == back) & (r.X >= a1) & (r.X <= a1 + 2)
        kit.paint(r, wall & m, "deepslate_bricks")
    for x in range(10, 21):                                                       # the step
        if r.is_air(x, 1, 10) and not r.is_air(x, 1, 9):
            r.set(x, 1, 10, stair(T["stair"], "north"))
    r.set(15, 2, 3, "cracked_deepslate_bricks")
    r.mark("secret", 15, 2, 3, cache=[15, 2, 2])
    # --- the dead
    for face, a1, b, depth, side in niches:
        if face == "x":
            r.on_wall("dgn_bone_wall", b, 1, a1 + 1, side)
        else:
            r.on_wall("dgn_bone_wall", a1 + 1, 1, b, side)
    for x, side in ((11, "west"), (19, "east")):
        r.on_wall("dgn_keyboard", x, 2, 23, side, scale=1.1)
        r.on_wall("dgn_keyboard", x, 2, 19, side, scale=1.1)
    # --- the apse
    r.lamp("dgn_altar", 15.5, 2, 6.2, 0.0, 13, 1.4, cell=(15, 4, 6))
    r.block_prop(15, 2, 6)
    r.block_prop(14, 2, 6)
    r.block_prop(16, 2, 6)
    for x in (12, 18):
        r.lamp("dgn_candle_stand", x + 0.5, 2, 7.5, 0.0, 13, 1.2, cell=(x, 4, 7))
    r.prop("dgn_bookstand", 13.4, 2, 9.4, 0.0, 1.1)
    for x in (13, 15, 17):
        r.lamp("dgn_candles", x + 0.5, 4, 3.5, 30.0 * x, 10, 1.0, cell=(x, 4, 3))
    # --- the nave
    for i, z in enumerate((20.5, 22.5, 24.5, 26.5)):
        for x in (12.7, 18.3):
            if (i, x) != (2, 18.3):
                r.prop("dgn_pew", x - 0.5, 1, z, 0.0 if (i, x) != (3, 12.7) else 8.0, 1.0)
    r.prop("dgn_skeleton", 18.4, 1, 26.9, 180.0, 1.0)
    r.prop("dgn_bones", 18.6, 1, 24.6, 40.0, 1.0)
    for x, z in ((11, 27), (19, 27), (11, 12), (19, 12)):
        r.lamp("dgn_candle_stand", x + 0.5, 1, z + 0.5, 45.0, 12, 1.1, cell=(x, 3, z))
    for z, drop, lvl in ((15, 3, 15), (23, 3, 14)):
        r.pendant("dgn_chandelier", 15, z, drop=drop, scale=1.6, level=lvl)
    # --- the arms
    for x, z in ((8, 12), (3, 18), (22, 18), (27, 12)):
        r.lamp("dgn_candle_stand", x + 0.5, 1, z + 0.5, 0.0, 12, 1.0, cell=(x, 2, z))
    r.stand("dgn_pew", 7, 17, yaw=90.0)
    r.stand("dgn_bench", 23, 13, yaw=0.0, scale=1.2)
    r.stand("dgn_bones", 26, 17, yaw=100.0)
    r.loot = (15, 11)
    for p in ((15, 24), (15, 20), (15, 15), (12, 14), (18, 16), (7, 15), (23, 15), (5, 16), (25, 14)):
        r.pad(*p)
    r.pad(13, 8, 1)
    r.pad(17, 8, 1)
    r.views = [((15.5, 2.6, 27.5), (15.5, 4, 6)), ((4.5, 2.6, 15.5), (22, 3, 16)), ((17.5, 3.6, 8.5), (13, 2.5, 24))]
    return r.finish()
