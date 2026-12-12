"""Building kit of the Fishing Isle: the harbour's materials, its lamps and props, and the preview's stand-ins.

The houses use the Mining Isle's Hall (AetherionMining/tools/isle/kit.py) with the harbour's own materials: grey
harbour stone, whitewash in a spruce frame, tarred boards, blue slate and sea-green tile. Nothing is pasted from a
download; no vanilla work block and no vanilla lantern stands as scenery.

Props are item-display models (AetherionItems/tools/gen_world_props.py, the fishing family in fish_props.py). A prop
whose model does not exist yet is kept as a "ghost": the preview still draws its stand-in, decor.json leaves it out.
"""
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
TOOLKIT = os.environ.get("ISLE_TOOLKIT") or os.path.normpath(
    os.path.join(HERE, "..", "..", "..", "AetherionTutorial", "tools", "isle"))
MINING = os.path.normpath(os.path.join(HERE, "..", "..", "..", "AetherionMining", "tools", "isle"))
for p in (MINING, TOOLKIT, HERE):          # this folder first: the Mining and Farming Isles have a town.py / works.py too
    if p in sys.path:
        sys.path.remove(p)
    sys.path.insert(0, p)

import decor  # noqa: E402
import kit  # noqa: E402
from build import Mix, RoofMat, mix_set, slab, stair  # noqa: E402,F401
from kit import Hall, chimney, place  # noqa: E402,F401

WOOD = "spruce"


def log(axis="y", wood=WOOD):
    return "%s_log[axis=%s]" % (wood, axis)


kit.TIMBER = "spruce"
kit.log = log

HARBOUR_STONE = Mix([("cobblestone", 4), ("andesite", 3), ("stone_bricks", 1.6), ("mossy_cobblestone", 1.2),
                     ("tuff", 1.0)], scale=2.4, seed=801)
WHITEWASH = Mix([("calcite", 5), ("white_terracotta", 1.2)], scale=2.2, seed=803)
TARRED = Mix([("dark_oak_planks", 4), ("spruce_planks", 1.3)], scale=1.7, seed=805)
BRICK = Mix([("bricks", 5), ("granite", 1.1), ("mud_bricks", 0.8)], scale=2.0, seed=807)
FLAGS = Mix([("stone_bricks", 3), ("andesite", 2), ("polished_andesite", 1.6), ("cobblestone", 1.6)], scale=1.8, seed=809)
QUAY = Mix([("stone_bricks", 4), ("polished_andesite", 2), ("andesite", 2), ("mossy_stone_bricks", 1.2),
            ("cobblestone", 1.4)], scale=2.0, seed=811)
STREET = Mix([("cobblestone", 3), ("gravel", 2.4), ("andesite", 2), ("dirt_path", 1.6), ("stone_bricks", 1.2)],
             scale=2.2, seed=813)
SHOREWAY = Mix([("gravel", 3), ("dirt_path", 3), ("coarse_dirt", 2), ("sand", 1.4)], scale=2.6, seed=815)
DECK = Mix([("spruce_planks", 5), ("dark_oak_planks", 1.2)], scale=1.6, seed=817)
SLATE = kit.SLATE
TEAL = RoofMat("dark_prismarine", None, 0.0, ridge="dark_prismarine", seed=821)
SHINGLE = RoofMat("dark_oak", "spruce", 0.3, ridge="dark_oak", seed=823)
YAW = {"south": 0.0, "west": 90.0, "north": 180.0, "east": -90.0}

# our lamp props, and what stands in for them until their models exist (step 4 of the handoff)
LAMP_HANG = "harbour_lamp_hang" if "harbour_lamp_hang" in decor.WORLD else "pit_lamp_hang"
LAMP_STAND = "harbour_lamp_stand" if "harbour_lamp_stand" in decor.WORLD else "pit_lamp_stand"
LAMP_POST = "harbour_lamp" if "harbour_lamp" in decor.WORLD else "lamp_quay"


def lamp_prop(w, x, y, z, hanging=False):
    """One of the isle's lamps in the cell (x, y, z), with its light block."""
    if hanging:
        return decor.lamp_hang(w, x, y, z, kind=LAMP_HANG)
    return decor.lamp_stand(w, x, y, z, kind=LAMP_STAND)


def lamp_post(w, x, y, z, toward=(1, 0)):
    """A harbour lamp on the cell (x, y, z), its lantern reaching out `toward` (dx, dz)."""
    return decor.lamp(w, x, y, z, toward=toward, kind=LAMP_POST)


def prop(w, name, fx, y, fz, yaw=0.0, scale=None, raise_by=0.0, body=(), light=0):
    """A world prop on the floor of the cell row y at (fx, fz). body: cells (dx, dy, dz) that get a barrier."""
    if name in decor.WORLD:
        entry = decor.put(w, name, fx, y, fz, yaw=yaw, scale=scale, raise_by=raise_by, light=light, posts=False)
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
        elif kind in ("harbour_lamp", "lamp_quay"):
            for k, s in enumerate(("cobblestone_wall", "spruce_fence", "spruce_fence", "lantern[hanging=false]")):
                put(x, y + k, z, s)
        elif kind in ("pier_gate", "pier_gate_open"):
            for k in (-2, 2):
                for dy in (0, 1, 2):
                    put(x + ax[0] * k, y + dy, z + ax[1] * k, "stripped_spruce_log[axis=y]")
            for k in range(-2, 3):
                put(x + ax[0] * k, y + 3, z + ax[1] * k, "stripped_dark_oak_log[axis=%s]" % ("x" if ns else "z"))
            if kind == "pier_gate":
                for k in (-1, 0, 1):
                    put(x + ax[0] * k, y, z + ax[1] * k, "spruce_fence")
                    put(x + ax[0] * k, y + 1, z + ax[1] * k, "spruce_trapdoor[facing=north,half=bottom,open=false]")
        elif kind == "buoy":
            put(x, y, z, "red_terracotta")
            put(x, y + 1, z, "white_terracotta")
            put(x, y + 2, z, "spruce_fence")
        elif kind in ("net_rack", "smoke_rack", "fish_rack", "trophy_board"):
            for k in (-1, 1):
                put(x + ax[0] * k, y, z + ax[1] * k, "spruce_fence")
                put(x + ax[0] * k, y + 1, z + ax[1] * k, "spruce_fence")
            put(x, y + 1, z, "white_wool" if kind == "net_rack" else "spruce_trapdoor[facing=north,half=top,open=false]")
        elif kind in ("eel_trap", "creels", "crab_pots", "bait_barrel", "sacks"):
            put(x, y, z, "stripped_spruce_wood[axis=y]")
        elif kind == "harbour_bench":
            back = {0: "north", 90: "east", 180: "south", -180: "south", -90: "west"}[int(round(p["yaw"] / 90.0)) * 90]
            put(x, y, z, "spruce_stairs[facing=%s,half=bottom]" % back)
            put(x - ax[0], y, z - ax[1], "spruce_stairs[facing=%s,half=bottom]" % back)
        elif kind == "rowboat":
            for k in (-1, 0, 1):
                put(x + ax[1] * k, y, z + ax[0] * k, "spruce_slab[type=bottom]")
        elif kind == "bollard":
            put(x, y, z, "polished_blackstone_wall")
        elif kind == "lighthouse_lamp":
            put(x, y, z, "ochre_froglight[axis=y]")
        elif kind in ("harbour_bell", "bell_frame"):
            put(x, y, z, "spruce_fence")
            put(x, y + 1, z, "spruce_fence")
            put(x, y + 2, z, "gold_block" if False else "yellow_terracotta")
        elif kind == "signpost":
            put(x, y, z, "spruce_fence")
            put(x, y + 1, z, "spruce_fence")


decor.SEATS.setdefault("harbour_bench", decor.SEATS["mine_bench"])     # two sit on the quay's bench
# the harbour lamp has the farm lamp's size and reach: it takes that lamp's entries in the toolkit's tables
for _table in list(vars(decor).values()):
    if isinstance(_table, dict) and "farm_lamp" in _table and "harbour_lamp" not in _table:
        _table["harbour_lamp"] = _table["farm_lamp"]
if "harbour_lamp" not in decor.ARMED:
    decor.ARMED = tuple(decor.ARMED) + ("harbour_lamp",)
