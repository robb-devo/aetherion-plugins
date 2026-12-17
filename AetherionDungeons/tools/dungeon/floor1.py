"""Floor 1, the Warden's Prison: the rooms.

The old crown's prison under Lullvane. In the Year of Silence the council locked away everyone who still spoke the
king's name, and struck theirs from the rolls: the Nameless. Nobody ever unlocked the doors. The Warden still
keeps the count.

Look: low and heavy. Round barrel vaults of grey-green tuff brick on dark deepslate ribs, a dark dado, pale
bands; tiers of cells behind iron; drains and pits under the floor; warm light from iron cage lamps.
"""
import math

import numpy as np

import core
import kit
from kit import F1, stair, slab

NAME = "The Warden's Prison"
PAR_SECONDS = 720
ROOMS = {}

# Robb's second run (2026-12-17), the floor ran slow: where a room holds one of these more than six times, no two
# copies stand nearer than this many blocks (core.Room.thin, at export). Lamps keep their light where they stood.
_SCATTER = ("dgn_straw", "dgn_bones", "dgn_skeleton", "dgn_bucket", "dgn_shackles", "dgn_stool", "dgn_chains_hang",
            "dgn_crates", "dgn_sacks", "dgn_casks", "dgn_barricade", "dgn_effects_heap", "dgn_key_heap",
            "dgn_chain_pile")
THIN = dict({"dgn_lamp_wall": 8.0, "dgn_lamp_hang": 8.0, "dgn_candle_wall": 7.0, "dgn_candles": 6.0},
            **{name: 6.0 for name in _SCATTER})


def room(fn):
    ROOMS[fn.__name__] = fn
    return fn


def mirror_x(S, x):
    return S - 1 - x


# ---------------------------------------------------------------------------------------------------- MEDIUM
@room
def f1_cell_block():
    """Cell Block D: a nave under a ribbed barrel vault, two tiers of cells on both sides, galleries on corbels.
    The night of the breakout: grilles bent open, a barricade of bunks across the nave."""
    r = core.Room("f1_cell_block", 31, 16, depth=2, cls="MEDIUM", title="Cell Block D")
    T = F1
    S, c = r.S, r.c
    ribs = (6, 12, 18, 24)
    bays = (3, 9, 15, 21, 27)
    # --- air
    r.carve(kit.hall(r, 9, 1, 21, 29, spring=9, rise=5, axis="z", y0=6, ribs=ribs))
    r.carve(r.box(10, 1, 1, 20, 5, 29))
    for side in (0, 1):
        fx = (lambda x: x) if side == 0 else (lambda x: mirror_x(S, x))
        stair_bay = 3 if side == 0 else 27
        for bz in bays:
            if bz == 15:
                continue
            a, b = sorted((fx(4), fx(8)))
            if bz != stair_bay:
                r.carve(r.box(a, 1, bz - 2, b, 3, bz + 2))                      # lower cell
                r.carve(r.box(fx(9), 1, bz - 1, fx(9), 3, bz + 1))              # its front
            a, b = sorted((fx(3), fx(6)))
            r.carve(r.box(a, 6, bz - 2, b, 8, bz + 2))                          # upper cell
            r.carve(r.box(fx(7), 6, bz - 1, fx(7), 8, bz + 1))
        a, b = sorted((fx(3), fx(6)))
        r.carve(r.box(a, 6, 13, b, 8, 17))                                      # the cell over the side passage
        r.carve(r.box(fx(7), 6, 14, fx(7), 8, 16))
        a, b = sorted((fx(8), fx(8)))
        r.carve(r.box(a, 6, 1, b, 9, 29))                                       # the gallery's inner cell row
    r.door("MINZ")
    r.door("MAXZ")
    r.door("MINX", deep=10)
    r.door("MAXX", deep=10)
    floor, wall, ceil = r.line(T)
    kit.frame(r, T)
    kit.dado(r, T, wall & (r.X >= 9) & (r.X <= 21), 1, 2)
    kit.band(r, wall & (r.X >= 8) & (r.X <= 22), 5, T["band"])
    kit.band(r, wall, 9, T["band"])
    # ribs: the arches' own stone
    ribm = np.isin(r.Z, ribs) & (ceil | wall) & (r.Y >= 6) & (r.X >= 8) & (r.X <= 22)
    kit.paint(r, ribm, T["rib"])
    # the aisle
    aisle = floor & (r.Y == 0) & (r.X >= 13) & (r.X <= 17)
    kit.paint(r, aisle, T["aisle"], 4.0)
    edge = floor & (r.Y == 0) & ((r.X == 12) | (r.X == 18))
    kit.paint(r, edge, T["trim"])
    kit.damp(r, T, floor, wall, [(11, 26, 3.5), (20, 5, 3.0), (5, 21, 2.5)])
    # --- galleries on corbels, rails, piers under the ribs
    for side in (0, 1):
        fx = (lambda x: x) if side == 0 else (lambda x: mirror_x(S, x))
        out = "east" if side == 0 else "west"
        z_stair = range(1, 6) if side == 0 else range(25, 30)
        for z in range(1, 30):
            if z in z_stair:
                continue
            r.set(fx(10), 5, z, slab("polished_tuff", top=True) if z not in ribs else "polished_deepslate")
            r.set(fx(10), 6, z, "iron_bars")
        for z in ribs:
            for y in range(1, 5):
                r.set(fx(10), y, z, "polished_deepslate" if y in (1, 4) else "deepslate_bricks")
            r.set(fx(11), 4, z, stair("deepslate_brick", "west" if side == 0 else "east", top=True))
            r.set(fx(11), 5, z, slab("polished_deepslate", top=True))
            r.set(fx(11), 6, z, "polished_deepslate_wall")
        # stairs up to the gallery
        if side == 0:
            kit.steps(r, 10, 1, 5, "north", 5, "deepslate_brick")
        else:
            kit.steps(r, 20, 1, 25, "south", 5, "deepslate_brick")
        # grilles
        for bz in bays:
            lower = bz != 15 and bz != (3 if side == 0 else 27)
            if lower:
                kit.bars(r, fx(9), 1, bz - 1, fx(9), 3, bz + 1)
            kit.bars(r, fx(7), 6, bz - 1, fx(7), 8, bz + 1)
    # the breakout: three grilles forced
    for (x, y, z) in ((9, 1, 21), (9, 2, 21), (9, 1, 22), (21, 1, 9), (21, 2, 9), (21, 1, 8), (7, 6, 9), (7, 7, 9),
                      (23, 6, 21), (23, 7, 21)):
        r.clear(x, y, z)
    kit.grate(r, 14, 14, 16, 16, pit=1)
    r.loot = (15, 20)
    for p in ((12, 8), (18, 8), (12, 22), (18, 23), (15, 7), (15, 24), (11, 15), (19, 15)):
        r.pad(*p)
    for p in ((8, 9), (22, 21), (8, 21), (22, 9)):
        r.pad(p[0], p[1], 5)
    # --- light: cage lamps on chains from the ribs, bracket lamps on the piers and in the side passages
    for z in ribs:
        r.pendant("dgn_lamp_hang", 15, z, drop=4, scale=1.6, level=15)
    for z in ribs:
        for x in (10, 20):
            r.on_wall("dgn_lamp_wall", x + (1 if x == 10 else -1), 2, z, "west" if x == 10 else "east", scale=1.3,
                      level=12 if (z // 6 + x // 10) % 2 else 10, dy=0.2)
    for x, z, side in ((5, 13, "north"), (25, 17, "south")):
        r.on_wall("dgn_lamp_wall", x, 2, z, side, scale=1.2, level=11, dy=0.3)
    for z in ribs:
        r.on_wall("dgn_lamp_wall", 8, 7, z, "west", scale=1.1, level=10)
        r.on_wall("dgn_lamp_wall", 22, 7, z, "east", scale=1.1, level=10)
    # --- the cells: what was left behind
    for side in (0, 1):
        fx = (lambda x: x) if side == 0 else (lambda x: mirror_x(S, x))
        back = "west" if side == 0 else "east"
        turn = 90.0 if side == 0 else 270.0
        for i, bz in enumerate(bays):
            lower = bz != 15 and bz != (3 if side == 0 else 27)
            kind = int(core.hash01(bz, side, 5, r.seed) * 5)
            if lower:
                cell_things(r, fx, back, turn, 4, 8, 1, bz, kind)
            cell_things(r, fx, back, turn, 3, 6, 6, bz, (kind + 2 + i) % 5, small=True)
    # --- the nave: the night of the breakout
    for x, yaw in ((12, 8.0), (15, -14.0), (18, 6.0)):
        r.stand("dgn_barricade", x, 11, yaw=yaw, scale=1.25, dz=0.2 * (x - 15))
    r.stand("dgn_bunk_torn", 13, 10, yaw=200.0, scale=1.0)
    r.stand("dgn_table", 18, 26, yaw=90.0, scale=1.1, dx=0.3)
    r.stand("dgn_bench", 17, 26, yaw=90.0, scale=1.1, dx=-0.1)
    r.stand("dgn_stool", 19, 25, yaw=30.0, scale=1.1, dx=0.4)
    r.on_wall("dgn_keyboard", 19, 2, 29, "south", scale=1.3)
    r.on_wall("dgn_notice", 19, 2, 1, "north", scale=1.3)
    r.on_wall("dgn_rack", 11, 1, 29, "south", scale=1.0)
    r.stand("dgn_crates", 11, 3, yaw=20.0, scale=1.2)
    r.stand("dgn_casks", 11, 5, yaw=75.0, scale=1.1)
    r.stand("dgn_sacks", 19, 27, yaw=250.0, dz=0.3)
    r.stand("dgn_bones", 16, 13, yaw=140.0)
    r.stand("dgn_skeleton", 20, 16, yaw=80.0, dx=0.2)
    r.pendant("dgn_cage", 13, 21, drop=2, scale=1.5)
    r.pendant("dgn_chains_hang", 17, 9, drop=1, scale=1.6)
    r.pendant("dgn_chains_hang", 13, 15, drop=1, scale=1.6, yaw=70.0)
    r.views = [((8.5, 8.6, 27.5), (20, 3, 6)), ((15.5, 2.6, 19.5), (9, 3, 9))]
    return r.finish()


def cell_things(r, fx, back, turn, x_back, x_front, y, bz, kind, small=False):
    """What one cell holds. Five kinds, so no two neighbours look alike."""
    xb, xf = fx(x_back), fx(x_front)
    inward = 1 if xf > xb else -1
    if kind in (0, 1, 3):
        r.stand("dgn_bunk" if kind != 1 else "dgn_bunk_torn", xb, bz, y, yaw=turn, dx=0.05 * inward,
                dz=0.5 if kind != 3 else -0.5)
    if kind in (0, 2, 4):
        r.stand("dgn_straw", xb + inward * (1 if kind == 0 else 0), bz - 2 if kind != 4 else bz + 1, y,
                yaw=turn + 40.0 * kind, scale=1.15)
    if kind in (0, 3):
        r.stand("dgn_bucket", xf - inward * (0 if small else 1), bz + 2, y, yaw=30.0 * kind, scale=0.9, dz=0.1)
    if kind in (2, 4):
        r.on_wall("dgn_shackles", xb, y, bz, back, scale=1.15)
    if kind == 2:
        r.stand("dgn_skeleton", xb, bz, y, yaw=turn + 180.0, dx=0.15 * inward)
    if kind == 4:
        r.stand("dgn_bones", xb + inward, bz - 1, y, yaw=turn + 60.0)
    if kind == 1:
        r.stand("dgn_stool", xf - inward, bz - 1, y, yaw=20.0, scale=0.95)
    if kind in (1, 3, 4) and not small:                             # a stub of tallow somebody left burning
        r.lamp("dgn_candles", xf - inward * (0 if small else 1) + 0.5, y, bz - 1.5, 15.0 * kind, 9, 0.8)


# ---------------------------------------------------------------------------------------------------- CORRIDORS
def _corridor(rid, title):
    """The passage between two rooms: nine long, five wide, a low barrel vault on one rib. North to south."""
    r = core.Room(rid, 9, 8, depth=2, cls="CORRIDOR", title=title)
    r.carve(kit.hall(r, 2, 2, 6, 6, spring=3, rise=2, axis="z", y0=1, ribs=(4,), rib_depth=1))
    r.door("MINZ")
    r.door("MAXZ")
    floor, wall, ceil = r.line(F1)
    kit.dado(r, F1, wall, 1, 1)
    kit.paint(r, np.isin(r.Z, (4,)) & (ceil | wall) & (r.Y >= 1), F1["rib"])
    kit.paint(r, floor & (r.Y == 0) & (r.X >= 3) & (r.X <= 5), F1["aisle"], 4.0)
    return r, floor, wall, ceil


@room
def f1_cor_vault():
    r, floor, wall, ceil = _corridor("f1_cor_vault", "Passage")
    r.on_wall("dgn_lamp_wall", 3, 2, 4, "west", scale=1.1, level=12, dy=0.2)
    r.on_wall("dgn_shackles", 6, 1, 2, "east")
    r.stand("dgn_bucket", 6, 6, yaw=40.0, scale=0.9, dx=0.1)
    return r.finish()


@room
def f1_cor_drain():
    """The drain runs under the passage here: a grate down the middle, black water under it, moss up the walls."""
    r, floor, wall, ceil = _corridor("f1_cor_drain", "Drain Passage")
    kit.damp(r, F1, floor, wall, [(2, 3, 2.5), (6, 6, 2.5)])
    kit.grate(r, 4, 2, 4, 6, pit=1, water=True)
    r.on_wall("dgn_lamp_wall", 5, 2, 4, "east", scale=1.1, level=12, dy=0.2)
    r.stand("dgn_bones", 2, 6, yaw=70.0, scale=0.9)
    return r.finish()


@room
def f1_cor_fallen():
    """Part of the vault came down. Somebody stacked the stones to one side and never came back for them."""
    r, floor, wall, ceil = _corridor("f1_cor_fallen", "Broken Passage")
    kit.heap(r, 6.4, 3.5, 2.3, 2.6, F1, seed=3, lean=(1.0, 0.0))
    for (x, y, z) in ((6, 5, 3), (5, 5, 3), (6, 5, 4), (6, 4, 3)):
        r.clear(x, y, z)
    r.on_wall("dgn_lamp_wall", 3, 2, 5, "west", scale=1.1, level=12, dy=0.2)
    r.stand("dgn_crates", 2, 2, yaw=15.0, scale=0.9)
    r.stand("dgn_winch", 6, 6, yaw=270.0, scale=0.8)
    return r.finish()


@room
def f1_cor_chains():
    """Where they were held on the way in: rings in the wall, chains from the rib, one who was forgotten here."""
    r, floor, wall, ceil = _corridor("f1_cor_chains", "Chain Passage")
    r.on_wall("dgn_lamp_wall", 5, 2, 4, "east", scale=1.1, level=12, dy=0.2)
    r.on_wall("dgn_shackles", 2, 1, 2, "west", scale=1.1)
    r.on_wall("dgn_shackles", 2, 1, 6, "west", scale=1.1)
    r.stand("dgn_skeleton", 2, 3, yaw=270.0, dx=-0.1)
    r.pendant("dgn_chains_hang", 4, 4, scale=1.0)
    r.stand("dgn_straw", 6, 2, yaw=30.0)
    return r.finish()


# ---------------------------------------------------------------------------------------------------- the rest
import importlib  # noqa: E402

for _part in ("f1_small", "f1_medium", "f1_large"):
    ROOMS.update(importlib.import_module(_part).ROOMS)
