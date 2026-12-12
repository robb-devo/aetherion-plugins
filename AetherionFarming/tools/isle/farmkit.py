"""Building kit of the Farming Isle: the farm's materials, its lamps and props, and the preview's stand-ins.

The houses use the Mining Isle's Hall (AetherionMining/tools/isle/kit.py: a masonry ground storey, a timber storey,
a roof) with the farm's own materials: fieldstone, cream plaster in an oak frame, thatch, red tile, board barns.
Nothing is pasted from a download; no vanilla work block stands as scenery.

Props are item-display models (AetherionItems/tools/gen_world_props.py, the farm family from code 8481). A prop
whose model does not exist yet is kept as a "ghost": the preview still draws its stand-in, decor.json leaves it out.
"""
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
TOOLKIT = os.environ.get("ISLE_TOOLKIT") or os.path.normpath(
    os.path.join(HERE, "..", "..", "..", "AetherionTutorial", "tools", "isle"))
MINING = os.path.normpath(os.path.join(HERE, "..", "..", "..", "AetherionMining", "tools", "isle"))
for p in (MINING, TOOLKIT, HERE):          # this folder first: the Mining Isle has a town.py and a works.py too
    if p in sys.path:
        sys.path.remove(p)
    sys.path.insert(0, p)

import decor  # noqa: E402
import kit  # noqa: E402
from build import Mix, RoofMat, mix_set, slab, stair  # noqa: E402,F401
from kit import Hall, chimney, door, place  # noqa: E402,F401

WOOD = "oak"


def log(axis="y", wood=WOOD):
    return "%s_log[axis=%s]" % (wood, axis)


# the farm's frames are oak, not the mining town's dark oak: the Hall asks its module for both
kit.TIMBER = "spruce"
kit.log = log

FIELDSTONE = Mix([("cobblestone", 4), ("andesite", 2.6), ("mossy_cobblestone", 1.6), ("stone_bricks", 1.2),
                  ("mossy_stone_bricks", 0.6)], scale=2.4, seed=701)
CREAM = Mix([("white_terracotta", 1)], seed=703)
BOARDS = Mix([("spruce_planks", 5), ("dark_oak_planks", 1.2)], scale=1.7, seed=705)
BRICK = Mix([("bricks", 5), ("granite", 1.2), ("mud_bricks", 1.0)], scale=2.0, seed=707)
PLANKS = Mix([("oak_planks", 4), ("spruce_planks", 1.4)], scale=1.8, seed=709)
FLAGS = Mix([("stone_bricks", 3), ("andesite", 2), ("cobblestone", 2), ("polished_andesite", 1.5)], scale=1.8, seed=711)
YARD = Mix([("coarse_dirt", 4), ("dirt_path", 3), ("gravel", 2), ("cobblestone", 1.2)], scale=2.4, seed=713)

THATCH = RoofMat("bamboo_mosaic", "bamboo", 0.3, ridge="bamboo", seed=721)
TILE = RoofMat("brick", "granite", 0.16, ridge="brick", seed=723)
SHINGLE = RoofMat("spruce", "dark_oak", 0.3, ridge="dark_oak", seed=725)

YAW = {"south": 0.0, "west": 90.0, "north": 180.0, "east": -90.0}

# our lamp props, and what stands in for them until their models exist (step 4 of the handoff)
LAMP_HANG = "farm_lamp_hang" if "farm_lamp_hang" in decor.WORLD else "pit_lamp_hang"
LAMP_STAND = "farm_lamp_stand" if "farm_lamp_stand" in decor.WORLD else "pit_lamp_stand"


def lamp_prop(w, x, y, z, hanging=False):
    """One of the isle's lamps in the cell (x, y, z), with its light block."""
    if hanging:
        return decor.lamp_hang(w, x, y, z, kind=LAMP_HANG)
    return decor.lamp_stand(w, x, y, z, kind=LAMP_STAND)


def lamp_post(w, x, y, z, toward=(1, 0)):
    """A road lamp on the cell (x, y, z): the isle's crook lamp, its lantern reaching out `toward` (dx, dz). Before
    that model existed it was a post of blocks with a lantern on top (which own_lamps turns into a lamp prop)."""
    if "farm_lamp" in decor.WORLD:
        return decor.lamp(w, x, y, z, toward=toward, kind="farm_lamp")
    w.set(x, y, z, "cobblestone_wall")
    w.set(x, y + 1, z, "oak_fence")
    w.set(x, y + 2, z, "oak_fence")
    w.set(x, y + 3, z, "lantern[hanging=false]")


def prop(w, name, fx, y, fz, yaw=0.0, scale=None, raise_by=0.0, body=()):
    """A world prop on the floor of the cell row y at (fx, fz). body: cells (dx, dy, dz) that get a barrier."""
    if name in decor.WORLD:
        entry = decor.put(w, name, fx, y, fz, yaw=yaw, scale=scale, raise_by=raise_by, light=0, posts=False)
        if name in decor.SEATS:
            decor.seat(w, entry)
    else:
        entry = {"kind": name, "x": round(fx, 3), "y": y, "z": round(fz, 3), "yaw": yaw, "scale": scale or 1.0}
        if not hasattr(w, "ghosts"):
            w.ghosts = []
        w.ghosts.append(entry)
    bx, bz = int(math.floor(fx)), int(math.floor(fz))
    for (dx, dy, dz) in body:
        if w.name(bx + dx, y + dy, bz + dz) in decor.SOFT:
            w.set(bx + dx, y + dy, bz + dz, "barrier")
    return entry


def standins(w):
    """Preview only: props are item displays the ray caster cannot draw, so blocks stand in for them in the dump.
    Never call this before an export."""
    def put(x, y, z, state):
        if w.name(x, y, z) in ("air", "barrier", "light", "short_grass"):
            w.set(x, y, z, state)

    for p in list(w.props) + list(getattr(w, "ghosts", ())):
        kind = p["kind"]
        x, y, z = int(math.floor(p["x"])), int(p["y"]), int(math.floor(p["z"]))
        ns = abs(abs(p["yaw"]) - 90.0) > 45.0                 # the prop's front looks north or south
        ax = (1, 0) if ns else (0, 1)                         # its width runs along this (dx, dz)
        if kind.endswith(("lamp_hang", "lamp_wall")):
            put(x, y, z, "lantern[hanging=true]")
        elif kind.endswith("lamp_stand"):
            put(x, y, z, "lantern[hanging=false]")
        elif kind == "farm_lamp":
            for k, s in enumerate(("cobblestone_wall", "oak_fence", "oak_fence", "lantern[hanging=false]")):
                put(x, y + k, z, s)
        elif kind == "scarecrow":
            put(x, y, z, "oak_fence")
            put(x, y + 1, z, "hay_block[axis=y]")
            put(x - ax[0], y + 1, z - ax[1], "oak_fence")
            put(x + ax[0], y + 1, z + ax[1], "oak_fence")
            put(x, y + 2, z, "carved_pumpkin[facing=%s]" % ("south" if ns else "east"))
        elif kind == "hay_bale":
            put(x, y, z, "hay_block[axis=%s]" % ("x" if ns else "z"))
        elif kind == "hay_rick":
            for dx in (-1, 0, 1):
                for dz in (-1, 0, 1):
                    put(x + dx, y, z + dz, "hay_block[axis=y]")
            for dx, dz in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
                put(x + dx, y + 1, z + dz, "hay_block[axis=y]")
            put(x, y + 2, z, "hay_block[axis=y]")
        elif kind == "farm_crates":
            put(x, y, z, "stripped_spruce_wood[axis=y]")
            put(x + ax[0], y, z + ax[1], "spruce_planks")
        elif kind == "bee_skep":
            put(x, y, z, "oak_fence")
            put(x, y + 1, z, "honeycomb_block")
        elif kind in ("farm_bench", "farm_table"):
            back = {0: "north", 90: "east", 180: "south", -180: "south", -90: "west"}[int(round(p["yaw"] / 90.0)) * 90]
            put(x, y, z, "oak_stairs[facing=%s,half=bottom]" % back if kind == "farm_bench" else "oak_fence")
            if kind == "farm_bench":
                put(x - ax[0], y, z - ax[1], "oak_stairs[facing=%s,half=bottom]" % back)
            else:
                put(x, y + 1, z, "oak_pressure_plate")
        elif kind == "farm_trough":
            put(x, y, z, "spruce_trapdoor[facing=north,half=bottom,open=false]")
            put(x + ax[0], y, z + ax[1], "spruce_trapdoor[facing=north,half=bottom,open=false]")
        elif kind == "hand_cart":
            put(x, y, z, "spruce_slab[type=top]")
            put(x + ax[0], y, z + ax[1], "spruce_slab[type=top]")
            put(x, y + 1, z, "hay_block[axis=x]")
        elif kind.startswith("field_sign"):
            put(x, y, z, "oak_fence")
            put(x, y + 1, z, "spruce_trapdoor[facing=%s,half=bottom,open=true]" % ("south" if ns else "east"))
        elif kind == "sluice_gate":
            for k in (-2, 2):
                for dy in (0, 1, 2):
                    put(x + ax[0] * k, y + dy, z + ax[1] * k, "stripped_spruce_log[axis=y]")
            for k in range(-2, 3):
                put(x + ax[0] * k, y + 3, z + ax[1] * k, "stripped_spruce_log[axis=%s]" % ("x" if ns else "z"))
            for k in (-1, 0, 1):
                put(x + ax[0] * k, y + 1, z + ax[1] * k, "spruce_planks")
            put(x, y + 2, z, "chain[axis=y]")
        elif kind in ("mill_sails", "water_wheel"):
            # a wheel or four sails in the plane across the prop's front
            r = 1.45 * p["scale"]
            cy = p["y"] + r if kind == "water_wheel" and p.get("on_floor") else p["y"]
            n = int(math.ceil(r))
            for a in range(-n, n + 1):
                for dy in range(-n, n + 1):
                    d = math.hypot(a, dy)
                    xx, yy, zz = x + ax[0] * a, int(math.floor(cy)) + dy, z + ax[1] * a
                    if kind == "water_wheel":
                        if abs(d - r + 0.5) <= 0.6:
                            put(xx, yy, zz, "dark_oak_planks")
                        elif d < r - 1 and (a == 0 or dy == 0 or abs(a) == abs(dy)):
                            put(xx, yy, zz, "spruce_fence")
                    elif d <= r and abs(a) == abs(dy):
                        put(xx, yy, zz, "spruce_fence" if d < 2 else "white_wool")
                        if d >= 2:                            # the sail's cloth beside its whip
                            put(xx + ax[0] * (1 if a * dy > 0 else -1), yy, zz + ax[1] * (1 if a * dy > 0 else -1),
                                "white_wool")
