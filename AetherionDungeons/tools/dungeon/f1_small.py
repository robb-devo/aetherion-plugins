"""Floor 1, the Warden's Prison: the small rooms, the lobby (The Intake) and the exit (The Strongroom). The floor's story and look: floor1.py."""
import math

import numpy as np

import core
import kit
from kit import F1, stair, slab

ROOMS = {}


def room(fn):
    ROOMS[fn.__name__] = fn
    return fn

T = F1
GRATE = "iron_trapdoor[facing=north,half=top,open=false]"


# ------------------------------------------------------------------------------------------------- helpers
def disc(r, cx, cz, rad):
    """The cells of a column round (cx, cz), every height: a mask to cut with a height range."""
    return np.hypot(r.X - cx, r.Z - cz) < rad


def dome_ribs(r, ceil, cx, cz, n, width=0.16, y0=0):
    """Ribs of a dome: n meridians in the rib stone, from the springing to the eye."""
    ang = np.arctan2(r.Z - cz, r.X - cx)
    m = ceil & (r.Y >= y0) & (np.abs(np.sin(ang * n / 2.0)) < width) & (np.hypot(r.X - cx, r.Z - cz) > 1.5)
    kit.paint(r, m, T["rib"])
    return m


def flood(r, mask):
    """Still water in the cells of a mask (cut out of the floor before the lining)."""
    ys, zs, xs = np.nonzero(mask)
    for y, z, x in zip(ys.tolist(), zs.tolist(), xs.tolist()):
        r.set(x, y - r.D, z, "water")


def wall_lamp(r, x, y, z, side, level=11, scale=1.1):
    return r.on_wall("dgn_lamp_wall", x, y, z, side, scale=scale, level=level, dy=0.2)


def candle(r, x, y, z, side, level=9):
    return r.on_wall("dgn_candle_wall", x, y, z, side, scale=1.2, level=level, dy=0.1)


# ---------------------------------------------------------------------------------------------------- LOBBY
@room
def f1_intake():
    """The Intake: where the Nameless were brought down. The stair they came by is shut behind the party. Below
    the landing the counting hall: on the left the pen where they waited, made fast to the rail; on the right the
    counter where everything they owned was taken and written down; ahead, on its dais, the desk where the name
    was struck. The Gate Warden's shade still stands at it."""
    r = core.Room("f1_intake", 31, 14, depth=1, cls="LOBBY", title="The Intake")
    ribs = (8, 14, 19, 25)
    arches = ((10, 13), (15, 18), (20, 23))
    r.carve(kit.hall(r, 9, 2, 21, 7, spring=6, rise=5, axis="z", y0=3))                 # the landing, two up
    r.carve(kit.hall(r, 9, 8, 21, 28, spring=6, rise=5, axis="z", y0=1, ribs=ribs))     # the counting hall
    r.carve(r.box(13, 3, 1, 17, 6, 1))                                                  # the stair's shut door
    for x1, x2, b in ((3, 7, 8), (23, 27, 22)):
        r.carve(kit.hall(r, x1, 10, x2, 23, spring=3, rise=2, axis="z", y0=1))          # the aisles
        for a1, a2 in arches:
            r.carve(kit.arch_opening(r, "x", a1, a2, b, 1, spring=3))
    r.door("MAXZ")
    r.door("MAXX", deep=3)
    floor, wall, ceil = r.line(T)
    kit.frame(r, T)
    kit.dado(r, T, wall & (r.X >= 8) & (r.X <= 22), 1, 2)
    kit.band(r, wall & (r.X >= 8) & (r.X <= 22), 6, T["band"])
    kit.paint(r, np.isin(r.Z, ribs) & (ceil | wall) & (r.Y >= 6) & (r.X >= 8) & (r.X <= 22), T["rib"])
    kit.paint(r, floor & (r.Y == 0) & (r.X >= 13) & (r.X <= 17) & (r.Z >= 9), T["aisle"], 4.0)
    kit.paint(r, floor & (r.Y == 2) & (r.Z <= 7), T["aisle"], 4.0)
    kit.steps(r, 13, 1, 9, "north", 2, T["stair"], width=5)                              # the stair down, between
    for x in (12, 18):                                                                   # two cheeks with fire on them
        r.fill(x, 1, 8, x, 2, 8, "polished_deepslate")
        r.set(x, 1, 9, "polished_deepslate")
        r.set(x, 2, 9, slab("polished_deepslate"))
    for x in list(range(9, 12)) + list(range(19, 22)):                                   # the landing's parapet
        r.set(x, 3, 7, "tuff_brick_wall")
    for x in (8, 22):                                                                    # arcade piers
        for z in (9, 14, 19, 24):
            for y in (1, 2, 3):
                r.set(x, y, z, "polished_deepslate" if y in (1, 3) else "deepslate_bricks")
    # the Warden's dais
    r.fill(12, 1, 19, 18, 1, 22, "polished_tuff")
    for x in range(12, 19):
        r.set(x, 1, 18, stair("polished_tuff", "south"))
    for x in (12, 18):
        r.set(x, 1, 19, "chiseled_tuff_bricks")
        r.set(x, 1, 22, "chiseled_tuff_bricks")
    # the pen: bars in the west arcade, its gate forced
    for a1, a2 in arches:
        kit.bars_air(r, 8, 1, a1, 8, 5, a2, gap=(8, 1, 16, 8, 3, 17))
    kit.damp(r, T, floor, wall, [(5, 21, 3.0), (4, 12, 2.0), (10, 26, 2.5)])
    # --- light
    for z in ribs[1:]:
        r.pendant("dgn_lamp_hang", 15, z, drop=3, scale=1.7, level=15, y=3)
    r.pendant("dgn_lamp_hang", 15, 4, drop=1, scale=1.5, level=14, y=3)
    for x in (12, 18):
        r.lamp("dgn_brazier", x + 0.5, 3, 8.5, 0.0, 13, 0.9)
    for z in (14, 19):
        wall_lamp(r, 10, 2, z, "west", 11, 1.2)
        wall_lamp(r, 20, 2, z, "east", 11, 1.2)
    wall_lamp(r, 3, 2, 16, "west", 10)
    wall_lamp(r, 27, 2, 21, "east", 11)
    wall_lamp(r, 27, 2, 11, "east", 10)
    wall_lamp(r, 10, 2, 28, "south", 11)
    wall_lamp(r, 20, 2, 28, "south", 11)
    # --- the landing: the door that will not open again, the crown's cloth
    r.prop("dgn_door", 15.5, 3, 1.5, 0.0, 5.0 / 3.0)
    r.on_wall("dgn_crown_banner", 9, 4, 4, "west", 1.5)
    r.on_wall("dgn_crown_banner", 21, 4, 4, "east", 1.5)
    r.on_wall("dgn_notice", 11, 4, 2, "north", scale=1.2)
    r.stand("dgn_crates", 20, 3, y=3, yaw=20.0, scale=1.1)
    # --- the pen
    r.on_wall("dgn_manacle_rail", 3, 1, 12, "west")
    r.on_wall("dgn_manacle_rail", 3, 1, 21, "west")
    r.stand("dgn_bench", 6, 12, yaw=90.0, dx=0.2)
    r.stand("dgn_bench", 6, 20, yaw=90.0, dx=0.2)
    r.stand("dgn_straw", 4, 17, yaw=30.0, scale=1.2)
    r.stand("dgn_straw", 5, 22, yaw=200.0)
    r.stand("dgn_bucket", 7, 23, yaw=40.0, scale=0.9)
    r.stand("dgn_skeleton", 3, 15, yaw=270.0, dx=-0.1)
    r.stand("dgn_bones", 5, 10, yaw=110.0)
    r.on_wall("dgn_shackles", 5, 1, 23, "south")
    # --- the counter and what was taken
    for z in (12, 22):
        r.prop("dgn_intake_counter", 22.5, 1, float(z), 270.0, 1.0)
        for zz in (z - 1, z):
            r.block_prop(22, 1, zz)
    r.stand("dgn_effects_heap", 25, 11, yaw=30.0, scale=1.5)
    r.stand("dgn_effects_heap", 26, 21, yaw=200.0, scale=1.3)
    r.stand("dgn_effects_heap", 24, 23, yaw=100.0, scale=1.1)
    r.stand("dgn_sacks", 26, 19, yaw=70.0)
    r.stand("dgn_crates", 24, 20, yaw=10.0)
    r.on_wall("dgn_keyboard", 25, 2, 23, "south", scale=1.2)
    r.stand("dgn_effects_heap", 20, 17, yaw=320.0, scale=0.8)                           # dropped where it fell
    # --- the hall and the dais
    r.on_wall("dgn_roll_board", 10, 3, 28, "south")
    r.on_wall("dgn_roll_board", 20, 3, 28, "south")
    r.stand("dgn_desk", 13, 21, y=2, yaw=180.0)
    r.lamp("dgn_candles", 17.5, 2, 21.5, 30.0, 10, 1.0)
    r.stand("dgn_stool", 17, 20, y=2, yaw=15.0)
    r.stand("dgn_stocks", 11, 14, yaw=90.0)
    r.stand("dgn_bones", 19, 26, yaw=40.0)
    r.pendant("dgn_chains_hang", 12, 11, drop=1, scale=1.5)
    r.pendant("dgn_chains_hang", 18, 23, drop=1, scale=1.5, yaw=90.0)
    r.mark("spawn", 15.5, 3, 4.5, 0.0)
    r.mark("warden", 15.5, 2, 20.5, 180.0)
    r.views = [((15.5, 5.6, 3.0), (15.5, 2.0, 22.0)), ((15.5, 2.6, 26.5), (15.5, 4.0, 4.0))]
    return r.finish()


# ----------------------------------------------------------------------------------------------------- EXIT
@room
def f1_strongroom():
    """The Strongroom: what was worth keeping of what was taken. A round vault under a dome, the dais in its
    middle where the party's reliquaries stand, each on its own stone; the coffers behind bars in the wall, the
    plate and the arms in the corner niches; and beyond the dais the stair up to the lit arch: the way on."""
    r = core.Room("f1_strongroom", 25, 16, depth=1, cls="EXIT", title="The Strongroom")
    cx, cz = 12, 11
    STONES = ((12, 11), (8, 9), (16, 9), (8, 13), (16, 13))
    r.carve(kit.dome(r, cx, cz, 9.3, spring=6, rise=8))
    r.carve(kit.arch_opening(r, "x", 10, 12, 2, -2, spring=2))                            # the barred niches
    r.carve(kit.arch_opening(r, "x", 10, 12, 22, 2, spring=2))
    diag = [(cx + sx * 6.7, cz + sz * 6.7) for sx in (-1, 1) for sz in (-1, 1)]
    for nx, nz in diag:
        r.carve(disc(r, nx, nz, 1.9) & (r.Y >= 1) & (r.Y <= 3))
    dais = (disc(r, cx, cz, 6.2) | r.box(9, 1, 16, 15, 1, 19)) & (r.Y == 1)
    r.air &= ~dais                                                                        # the dais, one up
    r.carve(r.box(9, 3, 19, 15, 8, 19) | r.box(9, 4, 20, 15, 8, 20) | r.box(9, 5, 21, 15, 8, 23))
    r.carve(kit.hall(r, 9, 19, 15, 23, spring=8, rise=3, axis="z", y0=5))                # the stair's tunnel
    r.door("MINZ", deep=3)
    floor, wall, ceil = r.line(T)
    kit.frame(r, T)
    kit.dado(r, T, wall, 1, 2)
    kit.band(r, wall & (r.Z <= 18), 6, T["band"])
    dome_ribs(r, (ceil | wall) & (r.Z <= 18), cx, cz, 8, y0=7)
    d = np.hypot(r.X - cx, r.Z - cz)
    top = floor & (r.Y == 1)
    kit.paint(r, top & (d < 5.2), T["aisle"], 4.0)
    r.put(top & (d >= 5.2) & (r.Z <= 15), T["trim"])
    r.put(top & (d >= 2.6) & (d < 3.5), T["trim"])                                        # the inner ring
    kit.paint(r, top & (r.Z >= 16), T["aisle"], 4.0)
    for x, z in STONES:                                                                   # a stone for each reliquary
        r.set(x, 1, z, T["cap"])
    for x in (11, 12, 13):                                                               # up onto the dais
        r.set(x, 1, 4, stair("polished_deepslate", "south"))
    kit.steps(r, 15, 2, 19, "south", 3, T["stair"], width=7)
    kit.paint(r, (wall | ceil) & (r.Z == 19) & (r.X >= 8) & (r.X <= 16) & (r.Y >= 2), T["trim"])   # the arch
    r.set(12, 11, 19, T["cap"])
    for x in (2, 22):                                                                     # the grilles
        kit.bars_air(r, x, 1, 10, x, 4, 12)
    # --- light
    r.pendant("dgn_lamp_hang", cx, cz, drop=4, scale=2.4, level=15, y=3)
    for x, y, z in ((8, 1, 4), (16, 1, 4), (9, 2, 17), (15, 2, 17), (5, 1, 11), (19, 1, 11)):
        r.lamp("dgn_brazier", x + 0.5, y, z + 0.5, 0.0, 13, 1.0)
    candle(r, 1, 2, 11, "west", 10)
    candle(r, 23, 2, 11, "east", 10)
    wall_lamp(r, 9, 6, 22, "west", 13)
    wall_lamp(r, 15, 6, 22, "east", 13)
    wall_lamp(r, 12, 8, 23, "south", 14, 1.4)
    for (x, z, side) in ((6, 5, "north"), (18, 5, "north"), (6, 17, "west"), (18, 17, "east")):
        ex, ez = x, z
        dx, dz = kit.VEC[side]
        while r.is_air(ex + dx, 4, ez + dz):
            ex, ez = ex + dx, ez + dz
        wall_lamp(r, ex, 4, ez, side, 11)
    # --- what is kept here
    r.stand("dgn_coffer", 1, 11, yaw=90.0, dx=0.1)
    r.stand("dgn_coffer", 23, 11, yaw=270.0, dx=-0.1)
    yaws = {(-1, -1): 315.0, (1, -1): 45.0, (-1, 1): 225.0, (1, 1): 135.0}
    for (nx, nz), (sx, sz) in zip(diag, [(sx, sz) for sx in (-1, 1) for sz in (-1, 1)]):
        name = "dgn_armour_stand" if sz > 0 else "dgn_crates"
        r.prop(name, nx + 0.5 + sx * 0.3, 1, nz + 0.5 + sz * 0.3, yaws[(sx, sz)], 1.0)
    r.on_wall("dgn_crown_banner", 10, 5, 23, "south", 1.4)
    r.on_wall("dgn_crown_banner", 14, 5, 23, "south", 1.4)
    r.on_wall("dgn_guard_shield", 9, 6, 20, "west")
    r.on_wall("dgn_guard_shield", 15, 6, 20, "east")
    r.stand("dgn_effects_heap", 5, 15, yaw=40.0, scale=1.2)
    r.stand("dgn_effects_heap", 19, 7, yaw=220.0, scale=1.0)
    r.stand("dgn_bones", 18, 5, yaw=130.0)
    r.stand("dgn_sacks", 6, 6, yaw=60.0)
    r.stand("dgn_crates", 19, 16, yaw=20.0, scale=0.9)
    r.mark("reliquary", STONES[0][0] + 0.5, 2, STONES[0][1] + 0.5, 180.0)
    for x, z in STONES[1:]:
        r.mark("reliquary", x + 0.5, 2, z + 0.5, 180.0)
    r.mark("exit", 9, 5, 22, 15, 8, 23)
    r.views = [((12.5, 2.7, 2.6), (12.5, 4.0, 20.0)), ((12.5, 6.7, 22.5), (12.5, 2.0, 7.0))]
    return r.finish()


# ---------------------------------------------------------------------------------------------------- SMALL
@room
def f1_guard_post():
    """Guard Post: the gate between two blocks. The passage runs straight through under its vault and is shut by
    a portcullis, raised and jammed. West, a storey up, the watch gallery with the winch and the arms; east the
    low guardroom with its hatch on the outer bay. The watch held the gate from the inside; they are still here."""
    r = core.Room("f1_guard_post", 25, 12, depth=1, cls="SMALL", title="Guard Post")
    bays = ((4, 8), (10, 14), (16, 20))
    r.carve(kit.hall(r, 8, 2, 16, 22, spring=5, rise=4, axis="z", ribs=(9, 15)))          # the passage
    r.carve(kit.hall(r, 2, 3, 6, 21, spring=6, rise=2, axis="z", y0=4))                   # the gallery, a storey up
    r.carve(kit.hall(r, 18, 3, 22, 21, spring=3, rise=2, axis="z", ribs=(9, 15)))         # the guardroom
    for a1, a2 in bays:
        r.carve(kit.arch_opening(r, "x", a1, a2, 7, 1, spring=4, y0=4))
        r.carve(kit.arch_opening(r, "x", a1, a2, 17, 1, spring=2))
    r.door("MINZ")
    r.door("MAXZ")
    r.door("MAXX")
    floor, wall, ceil = r.line(T)
    kit.frame(r, T)
    kit.dado(r, T, wall & (r.X >= 7), 1, 2)
    kit.band(r, wall & (r.X >= 7) & (r.X <= 17), 3, T["band"])
    kit.paint(r, np.isin(r.Z, (9, 15)) & (ceil | wall) & (r.X >= 8) & (r.X <= 16), T["rib"])
    kit.paint(r, np.isin(r.Z, (9, 15)) & (ceil | wall) & (r.X >= 18) & (r.X <= 22) & (r.Y >= 1), T["rib"])
    kit.paint(r, floor & (r.Y == 0) & (r.X >= 11) & (r.X <= 13), T["aisle"], 4.0)
    kit.steps(r, 10, 1, 19, "west", 3, T["stair"], width=2)                               # up to the gallery
    for a1, a2 in bays:                                                                   # its rail
        kit.bars_air(r, 7, 4, a1, 7, 4, a2, gap=(7, 4, 18, 7, 4, 19))
    kit.bars_air(r, 17, 1, 4, 17, 5, 8)                                                       # the guardroom's hatch
    # the gate under the first rib: bars to both sides, the portcullis jammed half up
    for x in range(8, 17):
        for y in range(1, 10):
            if not r.is_air(x, y, 9):
                continue
            if y >= 6:
                r.set(x, y, 9, T["trim"])
            elif x <= 10 or x >= 14:
                r.set(x, y, 9, "iron_bars")
    r.set(12, 6, 9, T["cap"])
    kit.damp(r, T, floor, wall, [(12, 4, 2.5), (20, 19, 2.0)])
    # --- light
    for z in (5, 12, 19):
        r.pendant("dgn_lamp_hang", 12, z, drop=2, scale=1.5, level=15)
    for z in (6, 18):
        wall_lamp(r, 2, 5, z, "west", 12)
        wall_lamp(r, 22, 2, z, "east", 12)
    wall_lamp(r, 2, 5, 12, "west", 11)
    r.lamp("dgn_candles", 20.5, 1, 13.5, 20.0, 9, 0.9)
    r.prop("dgn_portcullis", 12.5, 2.8, 9.5, 0.0, 1.0)                                   # jammed half up: duck under
    r.pendant("dgn_chains_hang", 12, 8, drop=0, scale=1.2)
    # --- the gallery: the winch over the gate, the arms, the last of the watch
    r.stand("dgn_winch", 5, 9, y=4, yaw=90.0)
    r.stand("dgn_rack", 2, 15, y=4, yaw=270.0, dx=-0.1)
    r.stand("dgn_armour_stand", 3, 3, y=4, yaw=20.0)
    r.stand("dgn_crates", 3, 20, y=4, yaw=200.0)
    r.stand("dgn_skeleton", 2, 9, y=4, yaw=270.0, dx=-0.1)
    r.on_wall("dgn_guard_shield", 2, 5, 9, "west", dy=0.6)
    r.stand("dgn_barricade", 5, 4, y=4, yaw=90.0)
    r.on_wall("dgn_guard_shield", 4, 5, 3, "north")
    r.stand("dgn_bones", 5, 13, y=4, yaw=70.0)
    # --- the guardroom
    r.stand("dgn_table", 20, 12, yaw=0.0)
    r.stand("dgn_stool", 19, 11, yaw=30.0)
    r.stand("dgn_stool", 21, 14, yaw=200.0, scale=0.95)
    r.stand("dgn_bench", 22, 16, yaw=270.0, dx=0.1)
    r.on_wall("dgn_keyboard", 20, 2, 21, "south", scale=1.2)
    r.stand("dgn_casks", 21, 20, yaw=250.0)
    r.stand("dgn_bunk", 21, 4, yaw=0.0)
    r.stand("dgn_bucket", 18, 20, yaw=0.0, scale=0.9)
    r.on_wall("dgn_notice", 22, 2, 8, "east", scale=1.1)
    r.on_wall("dgn_crown_banner", 20, 2, 3, "north", 1.2)
    r.stand("dgn_sacks", 18, 5, yaw=120.0)
    # --- the passage
    r.stand("dgn_barricade", 10, 11, yaw=10.0, scale=1.2)
    r.stand("dgn_barricade", 14, 11, yaw=350.0, scale=1.2)
    r.stand("dgn_bones", 13, 6, yaw=210.0)
    r.stand("dgn_skeleton", 8, 13, yaw=270.0, dx=-0.1)
    r.on_wall("dgn_shackles", 8, 1, 6, "west")
    r.on_wall("dgn_notice", 8, 2, 4, "west", scale=1.1)
    r.stand("dgn_bench", 8, 6, yaw=90.0, dx=-0.15)
    r.stand("dgn_cell_door_fallen", 14, 4, yaw=20.0)
    r.stand("dgn_crates", 15, 21, yaw=30.0)
    r.stand("dgn_effects_heap", 9, 21, yaw=80.0)
    for x, z, *dy in ((10, 6), (14, 7), (10, 13), (14, 15), (12, 17), (20, 6), (20, 18), (19, 10),
                      (4, 6, 3), (4, 17, 3)):
        r.pad(x, z, *dy)
    r.loot = (20, 4)
    r.views = [((12.5, 2.62, 3.0), (12.5, 3.2, 20.0)), ((20.5, 2.6, 19.5), (12.0, 3.0, 8.0)),
               ((4.5, 5.6, 4.5), (13.0, 1.5, 15.0))]
    return r.finish()


@room
def f1_solitary():
    """Solitary Row: a slot of stone as high as it is long, the doors of the dark cells in two tiers along both
    sides, the upper tier on a ledge no stair leads to any more. Down the middle a sunk lane, two steps deep,
    where the slops ran; in the lane the Hole, a bottle pit under a grate. Three cells stand open: one emptied,
    one with its man still in it, one whose man dug at the back wall for years. The rest are still shut."""
    r = core.Room("f1_solitary", 25, 14, depth=6, cls="SMALL", title="Solitary Row")
    UPPER = ((6, 7), (18, 7), (5, 17), (12, 17), (19, 17))                                # the upper tier's doors
    r.carve(kit.hall(r, 3, 8, 21, 16, spring=8, rise=4, axis="x", ribs=(9, 15)))          # the row
    for dx, dz in UPPER:
        r.carve(r.box(dx, 6, dz, dx, 7, dz))
    r.carve(r.box(8, -1, 11, 16, 0, 13) | r.box(7, 0, 11, 7, 0, 13) | r.box(17, 0, 11, 17, 0, 13))   # the sunk lane
    r.carve(kit.hall(r, 10, 2, 14, 7, spring=3, rise=2, axis="z"))                        # the way in from the north
    cells = {"nw": (4, 3, 7, 6, (6, 7)), "ne": (17, 3, 20, 6, (18, 7)), "s1": (4, 18, 6, 21, (5, 17)),
             "s2": (11, 18, 13, 21, (12, 17)), "s3": (18, 18, 20, 21, (19, 17))}
    shut = ("nw", "s2")
    for key, (x1, z1, x2, z2, (dx, dz)) in cells.items():
        r.carve(r.box(dx, 1, dz, dx, 2, dz))
        if key not in shut:
            r.carve(r.box(x1, 1, z1, x2, 3, z2))
    r.carve(r.box(18, 1, 23, 20, 2, 23))                                                  # what he dug towards
    r.door("MINX", deep=3)
    r.door("MAXX", deep=3)
    r.door("MINZ")
    floor, wall, ceil = r.line(T)
    kit.frame(r, T)
    kit.dado(r, T, wall, 1, 2)
    kit.paint(r, np.isin(r.X, (9, 15)) & (ceil | wall) & (r.Z >= 8) & (r.Z <= 16), T["rib"])
    kit.paint(r, floor & (r.Y == -2), T["aisle"], 4.0)
    r.put(floor & (r.Y == 0) & np.isin(r.Z, (10, 14)) & (r.X >= 6) & (r.X <= 18), T["trim"])
    kit.band(r, wall & (r.Z >= 7) & (r.Z <= 17), 9, T["band"])
    for z, face in ((8, "north"), (16, "south")):                                         # the ledge of the upper tier
        for x in range(3, 22):
            if r.is_air(x, 5, z):
                r.set(x, 5, z, T["trim"])
                if not 10 <= x <= 14 or z == 16:
                    r.set(x, 4, z, stair("deepslate_brick", face, top=True))
            elif x in (9, 15):
                r.open(x, 6, z, x, 7, z)                                                  # it runs through the piers
    for dx, dz in UPPER:
        for x in (dx - 1, dx + 1):
            r.fill(x, 6, dz, x, 7, dz, T["trim"])
        r.fill(dx - 1, 8, dz, dx + 1, 8, dz, T["trim"])
        r.set(dx, 8, dz, T["cap"])
    kit.steps(r, 7, -1, 13, "west", 2, T["stair"], width=3)
    kit.steps(r, 17, -1, 11, "east", 2, T["stair"], width=3)
    for key, (x1, z1, x2, z2, (dx, dz)) in cells.items():                                 # the door frames
        for x in (dx - 1, dx + 1):
            r.fill(x, 1, dz, x, 2, dz, T["trim"])
        r.set(dx, 3, dz, T["cap"])
        r.set(dx - 1, 3, dz, T["trim"])
        r.set(dx + 1, 3, dz, T["trim"])
    kit.grate(r, 11, 11, 13, 13, y=-2, pit=3)                                             # the Hole
    for x in (10, 14):
        for z in (11, 12, 13):
            r.set(x, -2, z, T["trim"])
    for (x, y, z) in ((19, 1, 22), (18, 2, 22), (19, 2, 22)):                             # the dug wall
        r.set(x, y, z, "cracked_deepslate_bricks")
    kit.damp(r, T, floor, wall, [(5, 20, 2.0), (16, 14, 2.5), (12, 12, 2.0)])
    # --- light: little of it
    for x in (8, 16):
        wall_lamp(r, x, 2, 8, "north", 11)
        wall_lamp(r, x, 2, 16, "south", 11)
    for x, drop in ((6, 3), (12, 4), (18, 3)):
        r.pendant("dgn_lamp_hang", x, 12, drop=drop, scale=1.6, level=15)
    for dx, dz in UPPER:
        candle(r, dx + (2 if dx < 12 else -2), 7, 8 if dz == 7 else 16, "north" if dz == 7 else "south", 10)
    wall_lamp(r, 10, 2, 4, "west", 10)
    candle(r, 20, 2, 5, "east", 8)
    candle(r, 4, 2, 21, "south", 8)
    candle(r, 20, 2, 19, "east", 8)
    # --- the doors
    for key, (x1, z1, x2, z2, (dx, dz)) in cells.items():
        if key in shut:
            r.prop("dgn_cell_door", dx + 0.5, 1, dz + 0.5, 0.0, 1.0)
            r.block_prop(dx, 1, dz)
            r.block_prop(dx, 2, dz)
    for dx, dz in UPPER:
        r.prop("dgn_cell_door", dx + 0.5, 6, dz + 0.5, 0.0, 1.0)
    r.prop("dgn_cell_door", 6.0, 1, 16.4, 90.0, 1.0)                                      # s1 stands open
    r.prop("dgn_cell_door", 20.0, 1, 16.4, 270.0, 1.0)                                    # s3 too
    r.stand("dgn_cell_door_fallen", 18, 9, yaw=160.0)                                     # ne was broken out
    # --- the cells
    r.stand("dgn_straw", 19, 4, yaw=40.0)
    r.stand("dgn_bucket", 17, 3, yaw=0.0, scale=0.9)
    r.on_wall("dgn_shackles", 18, 1, 3, "north")
    r.stand("dgn_skeleton", 4, 20, yaw=270.0, dx=-0.1)
    r.stand("dgn_straw", 5, 21, yaw=120.0)
    r.stand("dgn_bucket", 6, 18, yaw=0.0, scale=0.9)
    r.on_wall("dgn_shackles", 4, 1, 19, "west")
    r.stand("dgn_bunk_torn", 18, 19, yaw=0.0)
    r.stand("dgn_bones", 20, 21, yaw=300.0)
    r.stand("dgn_effects_heap", 19, 21, yaw=10.0, scale=0.8, dz=0.2)
    # --- the row
    r.stand("dgn_stool", 15, 9, yaw=30.0)
    r.stand("dgn_bucket", 8, 15, yaw=0.0)
    r.stand("dgn_bucket", 14, 15, yaw=50.0, scale=0.9)
    r.stand("dgn_stocks", 4, 15, yaw=0.0)
    r.stand("dgn_bones", 12, 12, y=-5, yaw=80.0)
    r.stand("dgn_bones", 15, 13, y=-1, yaw=200.0)
    r.stand("dgn_bucket", 9, 11, y=-1, yaw=0.0, scale=0.9)
    r.prop("dgn_skeleton", 11.4, -5, 12.5, 270.0, 1.0)
    r.on_wall("dgn_keyboard", 14, 2, 4, "east", scale=1.2)
    r.on_wall("dgn_notice", 14, 2, 6, "east")
    r.pendant("dgn_chains_hang", 20, 14, drop=2, scale=1.4)
    r.pendant("dgn_chains_hang", 4, 10, drop=3, scale=1.4, yaw=90.0)
    r.stand("dgn_winch", 9, 10, yaw=0.0, scale=0.9)                                       # what let them down
    for x, z, *dy in ((6, 9), (6, 15), (18, 9), (18, 15), (12, 9), (12, 15), (9, 12, -2), (15, 12, -2), (5, 20),
                      (19, 5)):
        r.pad(x, z, *dy)
    r.loot = (18, 4)
    r.mark("secret", 19, 1, 22, cache=[19, 1, 23])
    r.views = [((4.5, 2.6, 12.5), (20.0, 5.5, 12.5)), ((12.5, 2.6, 8.8), (15.0, 3.0, 16.0)),
               ((19.5, 2.6, 18.6), (19.5, 1.5, 22.0))]
    return r.finish()


@room
def f1_oubliette():
    """The Oubliette: a round vault over the mouth of the pit they were let down into and forgotten in. The grate
    still lies over it, the cage still hangs over the grate from the shaft in the crown, the winch stands beside
    it. You walk round the pit, and across it."""
    r = core.Room("f1_oubliette", 25, 16, depth=6, cls="SMALL", title="The Oubliette")
    cx = cz = 12
    r.carve(kit.dome(r, cx, cz, 9.4, spring=5, rise=7))
    r.carve(disc(r, cx, cz, 1.8) & (r.Y >= 12) & (r.Y <= 14))                             # the shaft in the crown
    r.carve(disc(r, cx, cz, 3.7) & (r.Y >= -5) & (r.Y <= 0))                              # the pit
    r.carve(kit.arch_opening(r, "x", 10, 14, 22, 2, spring=2))                            # the turnkey's alcove
    diag = [(sx, sz) for sx in (-1, 1) for sz in (-1, 1)]
    for sx, sz in diag:
        r.carve(disc(r, cx + sx * 6.8, cz + sz * 6.8, 1.9) & (r.Y >= 1) & (r.Y <= 3))     # the waiting niches
    r.door("MINZ", deep=3)
    r.door("MAXZ", deep=3)
    r.door("MINX", deep=3)
    floor, wall, ceil = r.line(T)
    kit.frame(r, T)
    d = np.hypot(r.X - cx, r.Z - cz)
    kit.dado(r, T, wall & (r.Y >= 1), 1, 2)
    kit.band(r, wall & (d > 8), 5, T["band"])
    dome_ribs(r, (ceil | wall) & (d < 9.6), cx, cz, 8, y0=6)
    r.put(floor & (r.Y == 0) & (d < 4.8), T["trim"])                                      # the kerb
    kit.paint(r, floor & (r.Y == 0) & (d >= 4.8) & (d < 6.2), T["aisle"], 4.0)
    kit.paint(r, wall & (r.Y <= -1) & (d < 5), [("cobbled_deepslate", 4), ("deepslate", 2), ("mossy_cobblestone", 1)], 2.5)
    for z in range(cz - 4, cz + 5):
        for x in range(cx - 4, cx + 5):
            if math.hypot(x - cx, z - cz) < 3.7:
                r.set(x, -1, z, GRATE)                                                    # one step down, the grate
    kit.damp(r, T, floor, wall, [(7, 16, 2.5), (17, 7, 2.0), (12, 19, 2.0)])
    # --- light
    for sx, sz in diag:
        r.pendant("dgn_lamp_hang", cx + sx * 5, cz + sz * 5, drop=4, scale=1.5, level=15)
    for a in (8, 16):                                                                     # a ring of lamps on the wall
        wall_lamp(r, a, 3, 4, "north", 11)
        wall_lamp(r, a, 3, 20, "south", 11)
        wall_lamp(r, 4, 3, a, "west", 11)
        wall_lamp(r, 20, 3, a, "east", 11)
    candle(r, 23, 2, 11, "north", 10)
    r.glow(cx, -4, cz, 7)
    # --- the cage over the pit, the winch
    r.pendant("dgn_cage", cx, cz, drop=8, scale=1.3)
    r.hang("dgn_lamp_hang", cx + 0.5, 3.75, cz + 0.5, scale=1.0, level=14)                # the lamp that went down with it
    r.stand("dgn_winch", 17, 12, yaw=270.0, scale=1.2)
    r.pendant("dgn_chains_hang", 14, 9, drop=1, scale=1.4)
    r.pendant("dgn_chains_hang", 9, 14, drop=1, scale=1.4, yaw=90.0)
    r.stand("dgn_bucket", 9, 8, yaw=30.0)
    r.stand("dgn_sacks", 16, 17, yaw=140.0, scale=0.9)
    # --- the alcove
    r.stand("dgn_stool", 22, 13, yaw=40.0)
    r.stand("dgn_table", 23, 12, yaw=90.0, scale=0.9)
    r.on_wall("dgn_keyboard", 22, 2, 14, "south", scale=1.1)
    # --- those who waited their turn
    for (sx, sz), what in zip(diag, ("dgn_skeleton", "dgn_straw", "dgn_bones", "dgn_skeleton")):
        yaw = math.degrees(math.atan2(-sx, sz)) % 360.0
        r.prop(what, cx + 0.5 + sx * 7.3, 1, cz + 0.5 + sz * 7.3, (yaw + 180.0) % 360.0, 1.0)
        r.prop("dgn_straw" if what != "dgn_straw" else "dgn_bucket", cx + 0.5 + sx * 6.0, 1, cz + 0.5 + sz * 6.9,
               yaw + 40.0, 0.9)
    # --- and those who went down
    for x, z, yaw, what in ((11, 12, 270.0, "dgn_skeleton"), (13, 10, 0.0, "dgn_skeleton"), (12, 14, 120.0, "dgn_bones"),
                            (14, 13, 40.0, "dgn_bones"), (10, 10, 200.0, "dgn_bones"), (13, 12, 0.0, "dgn_straw")):
        r.stand(what, x, z, y=-5, yaw=yaw)
    for x, z in ((17, 8), (17, 16), (7, 7), (7, 17), (12, 6), (12, 18), (6, 12)):
        r.pad(x, z)
    r.pad(10, 10, -1)
    r.pad(14, 14, -1)
    r.loot = (22, 12)
    r.views = [((12.5, 2.6, 4.2), (12.5, 3.5, 14.0)), ((21.5, 2.6, 12.5), (10.0, 3.0, 12.5))]
    return r.finish()


@room
def f1_records():
    """Records Vault: every Nameless had a roll, and the rolls were kept. A court between two spines of presses,
    a gallery round three sides of it under the vault, presses along every wall on both floors. When the block
    rose the clerks began to burn them; one spine came down. Behind a press on the gallery something was walled
    up."""
    r = core.Room("f1_records", 25, 16, depth=1, cls="SMALL", title="Records Vault")
    ribs = (8, 16)
    r.carve(kit.hall(r, 3, 3, 21, 21, spring=7, rise=7, axis="z", y0=6, ribs=ribs))       # the vault over all
    r.carve(r.box(7, 1, 7, 17, 5, 21))                                                    # the court
    r.carve(r.box(3, 1, 3, 6, 4, 21) | r.box(3, 1, 3, 21, 4, 6) | r.box(18, 1, 3, 21, 4, 21))   # under the galleries
    r.carve(r.box(18, 1, 17, 21, 5, 21))                                                  # the stair's well
    r.carve(r.box(11, 6, 1, 13, 7, 1))                                                    # the walled-up niche
    r.door("MAXZ", deep=3)
    r.door("MINX", deep=3)
    floor, wall, ceil = r.line(T)
    kit.frame(r, T)
    kit.dado(r, T, wall, 1, 2)
    kit.band(r, wall, 5, T["band"])
    kit.paint(r, np.isin(r.Z, ribs) & (ceil | wall) & (r.Y >= 6), T["rib"])
    edge = (r.Y == 5) & (((r.X == 6) & (r.Z >= 6) & (r.Z <= 21)) | ((r.Z == 6) & (r.X >= 6) & (r.X <= 18))
                         | ((r.X == 18) & (r.Z >= 6) & (r.Z <= 16)))
    r.put(edge & ~r.air, T["trim"])
    kit.paint(r, floor & (r.Y == 0) & (r.X >= 11) & (r.X <= 13) & (r.Z >= 7), T["aisle"], 4.0)
    kit.steps(r, 19, 1, 21, "north", 5, T["stair"], width=3)                              # up to the gallery
    for x, z in ((6, 8), (6, 16), (6, 6), (10, 6), (14, 6), (18, 6), (18, 8), (18, 16), (6, 21)):
        kit.pier(r, x, z, 1, 4, T)
    kit.bars_air(r, 6, 6, 7, 6, 6, 21)                                                        # the gallery's rail
    kit.bars_air(r, 6, 6, 6, 18, 6, 6)
    kit.bars_air(r, 18, 6, 7, 18, 6, 16)
    for z in range(9, 14):                                                                # the spines
        kit.pier(r, 10, z, 1, 3, T)
    for z, top in ((9, 3), (10, 3), (11, 3), (12, 2), (13, 1)):
        kit.pier(r, 14, z, 1, top, T)
    for x, y, z in ((15, 1, 13), (13, 1, 13), (14, 1, 14)):
        r.set(x, y, z, "cobbled_deepslate")
    for (x, y, z) in ((12, 6, 2), (12, 7, 2), (11, 6, 2)):                                # the wall that is newer
        r.set(x, y, z, "cracked_deepslate_bricks")
    # --- light
    for z in ribs:
        r.pendant("dgn_lamp_hang", 12, z, drop=5, scale=1.7, level=15)
    for x in (8, 12, 16):
        candle(r, x, 2, 3, "north", 10)
    for z in (7, 15):
        candle(r, 21, 2, z, "east", 10)
    candle(r, 3, 2, 8, "west", 10)
    candle(r, 3, 2, 16, "west", 10)
    for z in ribs:
        wall_lamp(r, 4, 7, z, "west", 12)
        wall_lamp(r, 20, 7, z, "east", 12)
    wall_lamp(r, 10, 7, 3, "north", 11)
    wall_lamp(r, 14, 7, 3, "north", 11)
    wall_lamp(r, 8, 3, 21, "south", 12)
    for z in ribs:                                                                        # on the piers of the court
        wall_lamp(r, 7, 3, z, "west", 12)
        wall_lamp(r, 17, 3, z, "east", 12)
    r.lamp("dgn_brazier", 16.5, 1, 17.5, 0.0, 12, 1.0)                                    # where they burnt them
    r.lamp("dgn_candles", 12.5, 1, 9.5, 0.0, 10, 0.9)
    # --- the presses
    press = "dgn_shelf_rolls"
    for z in (6, 17, 20):
        r.on_wall(press, 3, 1, z, "west")
    for x in (6, 10, 14, 18):
        r.on_wall(press, x, 1, 3, "north")
    for z in (5, 9, 13):
        r.on_wall(press, 21, 1, z, "east")
    for z in (5, 12, 19):
        r.on_wall(press, 3, 6, z, "west")
    for z in (5, 12):
        r.on_wall(press, 21, 6, z, "east")
    for x in (7, 17):
        r.on_wall(press, x, 6, 3, "north")
    r.on_wall(press, 9, 1, 11, "east")
    r.on_wall(press, 11, 1, 11, "west")
    r.on_wall(press, 13, 1, 10, "east")
    r.on_wall(press, 15, 1, 10, "west")
    # --- what is left of the work
    r.stand("dgn_shelf_fallen", 15, 15, yaw=20.0)
    r.stand("dgn_rolls_heap", 16, 13, yaw=70.0, scale=1.2)
    r.stand("dgn_rolls_heap", 15, 18, yaw=200.0)
    r.stand("dgn_rolls_heap", 8, 17, yaw=140.0, scale=0.9)
    r.stand("dgn_desk", 12, 8, yaw=0.0)
    r.stand("dgn_stool", 13, 7, yaw=20.0)
    r.stand("dgn_crates", 8, 20, yaw=10.0)
    r.stand("dgn_sacks", 19, 4, yaw=40.0)
    r.stand("dgn_shelf_fallen", 12, 4, y=6, yaw=95.0)                                     # pulled away from the wall
    r.stand("dgn_rolls_heap", 14, 5, y=6, yaw=10.0)
    r.stand("dgn_skeleton", 21, 15, y=6, yaw=90.0, dx=0.1)
    r.on_wall("dgn_roll_board", 16, 2, 21, "south")
    for x, z, *dy in ((8, 9), (8, 15), (12, 16), (16, 14), (9, 19), (4, 18), (20, 8), (4, 8, 5), (10, 4, 5),
                      (20, 10, 5)):
        r.pad(x, z, *dy)
    r.loot = (4, 4)
    r.mark("secret", 12, 6, 2, cache=[12, 6, 1])
    r.views = [((4.5, 7.6, 4.5), (14.0, 2.0, 16.0)), ((12.5, 2.6, 19.5), (12.5, 6.0, 3.0))]
    return r.finish()


@room
def f1_sump():
    """The Sump: the lowest place of the block, where everything that ran off it ran to. A cross vault over a
    flooded basin, a walk round it, a stone island in the middle with the drain in it, and over the island the
    shaft the water came down. A causeway and a grating bridge lead across; the rest is wading."""
    r = core.Room("f1_sump", 25, 16, depth=4, cls="SMALL", title="The Sump")
    r.carve(kit.hall(r, 3, 3, 21, 21, spring=4, rise=5, axis="z") | kit.hall(r, 3, 3, 21, 21, spring=4, rise=5, axis="x"))
    r.carve(r.box(9, 8, 9, 15, 14, 15))                                                   # the shaft
    basin = r.box(6, 0, 6, 18, 0, 18) & ~r.box(10, 0, 10, 14, 0, 14) & ~r.box(11, 0, 6, 13, 0, 9)
    r.carve(basin | r.box(15, -1, 11, 18, -1, 13))
    r.door("MINZ", deep=3)
    r.door("MAXX", deep=3)
    floor, wall, ceil = r.line(T)
    kit.frame(r, T)
    kit.dado(r, T, wall & (r.Y >= 1), 1, 2)
    kit.band(r, wall & (r.Y >= 9), 9, T["trim"])
    kit.band(r, wall & (r.Y >= 9), 12, T["band"])
    kit.paint(r, floor & (r.Y <= -1), [("cobbled_deepslate", 3), ("mossy_cobblestone", 2), ("tuff", 1)], 2.5)
    kit.paint(r, wall & (r.Y == 0), [("mossy_cobblestone", 3), ("cobbled_deepslate", 2), ("mossy_stone_bricks", 2)], 2.5)
    ring = floor & (r.Y == 0) & ((r.X == 5) | (r.X == 19) | (r.Z == 5) | (r.Z == 19)) & (r.X >= 5) & (r.X <= 19) \
        & (r.Z >= 5) & (r.Z <= 19)
    r.put(ring, T["trim"])                                                                # the kerb of the walk
    kit.paint(r, floor & (r.Y == 0) & (r.X >= 10) & (r.X <= 14) & (r.Z >= 6) & (r.Z <= 14), T["aisle"], 4.0)
    for x, z in ((8, 8), (16, 8), (8, 16), (16, 16)):                                     # the piers in the water
        kit.pier(r, x, z, 0, r.roof(x, z, 1) - 1, T)
    flood(r, basin & r.air & ~r.box(15, 0, 11, 18, 0, 13))
    flood(r, r.box(15, -1, 11, 18, -1, 13))
    for x in range(15, 19):                                                               # the grating bridge
        for z in (11, 12, 13):
            r.set(x, 0, z, GRATE)
    kit.grate(r, 11, 11, 13, 13, pit=3, water=True)                                       # the drain
    for x, y, z, n in ((10, 14, 10, 4), (14, 14, 14, 6), (14, 14, 10, 3), (10, 14, 14, 5)):
        kit.chain(r, x, y, z, n)
    kit.damp(r, T, floor, wall, [(4, 4, 3.0), (20, 20, 3.0), (4, 19, 2.5), (12, 20, 2.5), (20, 8, 2.0), (12, 8, 2.0)])
    # --- light
    r.pendant("dgn_lamp_hang", 12, 12, drop=5, scale=2.2, level=15)
    for x in (6, 18):
        wall_lamp(r, x, 3, 3, "north", 12)
        wall_lamp(r, x, 3, 21, "south", 12)
    for z in (7, 17):
        wall_lamp(r, 3, 3, z, "west", 12)
    wall_lamp(r, 21, 3, 6, "east", 12)
    wall_lamp(r, 21, 3, 18, "east", 12)
    wall_lamp(r, 12, 3, 21, "south", 11)
    wall_lamp(r, 3, 3, 12, "west", 11)
    for z in (8, 16):                                                                     # on the piers, over the water
        wall_lamp(r, 9, 3, z, "west", 12)
        wall_lamp(r, 15, 3, z, "east", 12)
    # --- what ran down here
    r.on_wall("dgn_drain_mouth", 3, 2, 10, "west")
    r.on_wall("dgn_drain_mouth", 9, 2, 21, "south")
    r.on_wall("dgn_drain_mouth", 15, 2, 21, "south")
    r.on_wall("dgn_drain_mouth", 9, 10, 12, "west", scale=1.3)
    r.on_wall("dgn_drain_mouth", 12, 11, 9, "north", scale=1.3)
    r.on_wall("dgn_drain_mouth", 15, 10, 13, "east", scale=1.3)
    r.stand("dgn_winch", 10, 14, yaw=180.0)
    r.stand("dgn_bucket", 14, 10, yaw=20.0)
    r.stand("dgn_casks", 4, 4, yaw=30.0)
    r.stand("dgn_casks", 20, 20, yaw=210.0, scale=1.1)
    r.stand("dgn_crates", 20, 4, yaw=100.0)
    r.stand("dgn_sacks", 4, 14, yaw=60.0)
    r.stand("dgn_skeleton", 3, 19, yaw=270.0, dx=-0.1)
    r.stand("dgn_effects_heap", 5, 20, yaw=120.0)
    r.stand("dgn_bones", 16, 4, yaw=0.0)
    r.stand("dgn_bones", 9, 13, y=0, yaw=50.0)
    r.stand("dgn_cell_door_fallen", 16, 17, y=0, yaw=30.0)
    r.stand("dgn_barricade", 20, 15, yaw=0.0, scale=0.9)
    r.on_wall("dgn_shackles", 21, 1, 9, "east")
    for x, z in ((4, 8), (4, 17), (8, 20), (16, 20), (20, 17), (8, 4), (17, 4), (20, 6), (10, 12), (14, 14)):
        r.pad(x, z)
    r.loot = (4, 20)
    r.views = [((12.5, 2.6, 4.2), (12.5, 4.5, 20.0)), ((4.5, 2.6, 20.5), (14.0, 2.0, 9.0))]
    return r.finish()


@room
def f1_unstruck():
    """The Unstruck Name: one name the Warden's chisel would not take. The Nameless made the store behind its
    wall their chapel: a nave, low aisles behind two arches a side, three steps and an apse with the slab in it,
    candles before it and what little they had to give. Some of them never left it. It is quiet here."""
    r = core.Room("f1_unstruck", 25, 13, depth=1, cls="SMALL", title="The Unstruck Name")
    ribs = (10, 15, 20)
    arches = ((11, 14), (16, 19))
    r.carve(kit.hall(r, 8, 8, 16, 21, spring=5, rise=4, axis="z", ribs=ribs))   # the nave
    r.carve(kit.dome(r, 12, 7, 4.6, spring=5, rise=4, y0=2) & (r.Z <= 7))                 # the apse, a step up
    for x1, x2, b in ((3, 6, 7), (18, 21, 17)):
        r.carve(kit.hall(r, x1, 10, x2, 20, spring=3, rise=2, axis="z"))                   # the aisles
        for a1, a2 in arches:
            r.carve(kit.arch_opening(r, "x", a1, a2, b, 1, spring=3))
    r.door("MAXZ", deep=3)
    r.door("MAXX", deep=3)
    floor, wall, ceil = r.line(T)
    kit.frame(r, T)
    kit.dado(r, T, wall & (r.Z >= 8), 1, 2)
    kit.band(r, wall & (r.X >= 8) & (r.X <= 16) & (r.Z >= 8), 5, T["band"])
    kit.band(r, wall & (r.Z <= 7), 5, T["cap"])
    kit.paint(r, np.isin(r.Z, ribs) & (ceil | wall) & (r.X >= 8) & (r.X <= 16) & (r.Y >= 3), T["rib"])
    kit.paint(r, (ceil | wall) & (r.Z == 8) & (r.Y >= 6), T["rib"])                        # the chancel arch
    dome_ribs(r, ceil & (r.Z <= 7), 12, 7, 8, y0=6)
    kit.paint(r, floor & (r.Y == 1) & (r.Z <= 7), T["aisle"], 4.0)
    kit.paint(r, floor & (r.Y == 0) & (r.X >= 11) & (r.X <= 13) & (r.Z >= 9), T["aisle"], 4.0)
    for x in range(8, 17):                                                                # the step up to it
        r.set(x, 1, 8, stair("polished_tuff", "north"))
    kit.damp(r, T, floor, wall, [(4, 19, 2.0), (20, 11, 1.5)])
    # --- light: candles, nothing else
    r.on_wall("dgn_name_slab", 12, 2, 3, "north", 1.8, level=13, dy=0.1)
    for x, y, z, lv, sc in ((10, 2, 4, 11, 1.1), (14, 2, 4, 11, 1.1), (9, 2, 7, 10, 0.9), (15, 2, 7, 10, 0.9),
                            (9, 1, 13, 10, 0.9), (15, 1, 18, 10, 0.9), (19, 1, 16, 10, 1.0), (5, 1, 15, 9, 0.8)):
        r.lamp("dgn_candles", x + 0.5, y, z + 0.5, float((x * 37 + z * 11) % 360), lv, sc)
    for z in ribs:
        candle(r, 9, 3, z, "west", 10)
        candle(r, 15, 3, z, "east", 10)
    candle(r, 3, 2, 12, "west", 9)
    candle(r, 3, 2, 18, "west", 9)
    candle(r, 21, 2, 18, "east", 9)
    # --- before the slab
    r.stand("dgn_kneeler", 12, 6, y=2, yaw=0.0)
    r.stand("dgn_effects_heap", 11, 4, y=2, yaw=40.0, scale=0.7)
    r.stand("dgn_effects_heap", 13, 4, y=2, yaw=250.0, scale=0.6, dx=0.2)
    r.stand("dgn_skeleton", 8, 6, y=2, yaw=270.0, dx=-0.1)
    r.stand("dgn_bones", 15, 5, y=2, yaw=100.0)
    # --- the nave
    for x in (10, 14):
        for z in (13, 18):
            r.stand("dgn_bench", x, z, yaw=0.0, dx=-0.5 if x == 10 else 0.5)
    r.stand("dgn_stool", 9, 20, yaw=30.0)
    # --- the west aisle: where they lived, while it lasted
    r.stand("dgn_bunk_torn", 4, 11, yaw=0.0)
    r.stand("dgn_straw", 5, 13, yaw=80.0, scale=1.1)
    r.stand("dgn_straw", 4, 19, yaw=200.0)
    r.stand("dgn_skeleton", 3, 16, yaw=270.0, dx=-0.1)
    r.stand("dgn_skeleton", 3, 17, yaw=270.0, dx=-0.1, scale=0.9)
    r.stand("dgn_bucket", 6, 20, yaw=0.0, scale=0.9)
    r.stand("dgn_sacks", 5, 10, yaw=120.0, scale=0.9)
    # --- the east aisle: the door they barred
    r.stand("dgn_barricade", 20, 11, yaw=90.0)
    r.stand("dgn_barricade", 20, 13, yaw=80.0, scale=0.9)
    r.stand("dgn_crates", 19, 19, yaw=20.0)
    r.stand("dgn_effects_heap", 20, 17, yaw=300.0, scale=0.9)
    r.stand("dgn_cell_door_fallen", 19, 14, yaw=70.0)
    for x, z in ((10, 12), (14, 12), (10, 17), (14, 17), (12, 14), (4, 12), (5, 18), (19, 18)):
        r.pad(x, z)
    r.loot = (4, 16)
    r.mark("shrine", 12, 2, 4)
    r.views = [((12.5, 2.6, 11.5), (12.5, 3.6, 3.0)), ((4.5, 2.6, 19.5), (12.0, 3.0, 8.0))]
    return r.finish()
