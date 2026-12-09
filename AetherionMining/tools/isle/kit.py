"""Building kit of the Mining Isle: one family of materials and a few pieces every house is made from.

The town on the rim is a mining town: masonry ground floors, frames of dark oak, cladding of spruce boards or
plaster, steep roofs of slate, a little copper gone green. Everything stands on the Morningbell toolkit
(AetherionTutorial/tools/isle): its Canvas turns a building in quarter turns, its decor module keeps the list of
model props (lamps and the like) and puts their light blocks.

Local frame of a building: x runs along the front (0..w-1), z into the depth (0 = back wall, d-1 = front wall),
the front faces +z. y = 0 is the first course above the ground; the floor replaces the ground block at y = -1.

House rules that come from Robb's test of 2026-12-04: no vanilla work blocks as scenery (no anvils, furnaces,
barrels, chests, crafting tables), nothing that glows through a wall, every door on a path.
"""
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
TOOLKIT = os.environ.get("ISLE_TOOLKIT") or os.path.normpath(
    os.path.join(HERE, "..", "..", "..", "AetherionTutorial", "tools", "isle"))
if TOOLKIT not in sys.path:
    sys.path.insert(0, TOOLKIT)

from build import Canvas, Mix, RoofMat, gable_roof, pyramid_roof, mix_set, stair, slab, turn_dir  # noqa: E402,F401
from noise import hash01  # noqa: E402
import decor  # noqa: E402

STONE = Mix([("stone_bricks", 5), ("andesite", 2.2), ("cobblestone", 2.4), ("cracked_stone_bricks", 0.8),
             ("mossy_stone_bricks", 0.5)], scale=2.6, seed=501)
# no plain stone in masonry: the Mining plugin treats stone as minable rock
ROUGH = Mix([("cobblestone", 4), ("andesite", 3.4), ("stone_bricks", 0.6), ("mossy_cobblestone", 0.9)], scale=2.4, seed=503)
BRICK = Mix([("bricks", 5), ("granite", 1.0), ("mud_bricks", 1.4)], scale=2.0, seed=505)
PLASTER = Mix([("calcite", 1)], seed=507)
BOARDS = Mix([("spruce_planks", 1)], seed=509)
TILE_FLOOR = Mix([("polished_andesite", 3), ("stone_bricks", 3), ("andesite", 1.5)], scale=1.6, seed=511)
PLANK_FLOOR = Mix([("spruce_planks", 4), ("dark_oak_planks", 1.2)], scale=1.8, seed=513)
YARD = Mix([("gravel", 3), ("coarse_dirt", 3), ("cobblestone", 2), ("andesite", 1)], scale=2.2, seed=515)

SLATE = RoofMat("deepslate_tile", "deepslate_brick", 0.2, ridge="deepslate_tile", seed=521)
SHINGLE = RoofMat("dark_oak", "spruce", 0.22, ridge="dark_oak", seed=523)
COPPER = RoofMat("waxed_oxidized_cut_copper", "waxed_weathered_cut_copper", 0.28, ridge="waxed_oxidized_cut_copper",
                 seed=525)

TIMBER = "dark_oak"
OUT = {"south": (0, 1), "north": (0, -1), "east": (1, 0), "west": (-1, 0)}


def log(axis="y", wood=TIMBER):
    return "%s_log[axis=%s]" % (wood, axis)


def posts_along(n):
    """Indices of the posts along a wall of n blocks: both ends and bays of about three and a half between."""
    if n <= 5:
        return {0, n - 1}
    m = max(1, int(round((n - 1) / 3.5)))
    return {int(round(k * (n - 1) / m)) for k in range(m + 1)}


def foundation(c, x1, z1, x2, z2, y=-2, state="cobblestone", limit=40):
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            c.column_down(x, y, z, state, limit)


def floor(c, x1, z1, x2, z2, mix, y=-1):
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            mix_set(c, x, y, z, mix)


def door(c, x, y, z, face, wood="spruce", hinge="left"):
    """A door in the wall cell (x, y, z) of a wall that looks `face`."""
    back = {"south": "north", "north": "south", "east": "west", "west": "east"}[face]
    c.set(x, y, z, "%s_door[facing=%s,half=lower,hinge=%s,open=false]" % (wood, back, hinge))
    c.set(x, y + 1, z, "%s_door[facing=%s,half=upper,hinge=%s,open=false]" % (wood, back, hinge))


def shutter(c, x, y, z, face, wood="spruce"):
    """An open shutter in the air cell (x, y, z) in front of a wall that looks `face`."""
    c.set(x, y, z, "%s_trapdoor[facing=%s,open=true,half=bottom]" % (wood, face))


def lamp(c, x, y, z, toward="south", kind="lamp"):
    """One of the network's lamp props on the local cell (x, y, z), its arm towards a local direction."""
    wx, wy, wz = c.at(x, y, z)
    return decor.lamp(c.w, wx, wy, wz, toward=turn_dir(toward, c.rot), kind=kind)


def wall_lamp(c, x, y, z, back):
    """The wall lantern on its bracket in the air cell (x, y, z); `back` is the local direction of the wall."""
    wx, wy, wz = c.at(x, y, z)
    # in the town a house lantern on its wrought bracket, down the mine a miner's lamp on a spike
    kind = "lamp_wall" if wy >= 85 else "pit_lamp_wall"
    return decor.lamp_wall(c.w, wx, wy, wz, back=turn_dir(back, c.rot), kind=kind)


YAW = {"south": 0.0, "west": 90.0, "north": 180.0, "east": -90.0}


def prop(c, name, x, y, z, face="south", off=(0.0, 0.0), turn=0.0, scale=None, raise_by=0.0, body=()):
    """One of the world props (gen_world_props.py) standing on the floor of the local cell (x, y, z), its front
    towards the local direction `face`, turned on by `turn` degrees, shifted by `off` (local x, local z, in blocks).
    `body`: local cells (dx, dy, dz) from that cell that get a barrier, so nobody walks through it."""
    wx, wy, wz = c.at(x, y, z)
    ax, _, az = c.at(x + 1, y, z)
    bx, _, bz = c.at(x, y, z + 1)
    fx = wx + 0.5 + off[0] * (ax - wx) + off[1] * (bx - wx)
    fz = wz + 0.5 + off[0] * (az - wz) + off[1] * (bz - wz)
    entry = decor.put(c.w, name, fx, wy, fz, yaw=YAW[turn_dir(face, c.rot)] + turn, scale=scale, raise_by=raise_by,
                      light=0, posts=False)
    for (dx, dy, dz) in body:
        if c.name(x + dx, y + dy, z + dz) in ("air", "short_grass", "fern"):
            c.set(x + dx, y + dy, z + dz, "barrier")
    if name in decor.SEATS:
        decor.seat(c.w, entry)
    return entry


def hang(c, x, y, z, soul=False):
    c.set(x, y, z, "%slantern[hanging=true]" % ("soul_" if soul else ""))


def chimney(c, x, z, y0, y1, mix=BRICK, wide=False, smoke=True):
    """A stack from y0 to y1 (1x1, or 2x2 from (x, z) when wide), stepped at the top, with smoke out of a hidden
    campfire as on Morningbell's houses."""
    cells = [(x, z)] if not wide else [(x, z), (x + 1, z), (x, z + 1), (x + 1, z + 1)]
    for (cx, cz) in cells:
        for y in range(y0, y1 + 1):
            mix_set(c, cx, y, cz, mix)
    if wide:
        for (cx, cz) in cells:
            c.set(cx, y1 + 1, cz, "stone_brick_wall")
        c.set(x, y1 + 1, z, "campfire[lit=true]" if smoke else "stone_brick_wall")
        return y1 + 1
    if smoke:
        c.set(x, y1 + 1, z, "campfire[lit=true]")
        for (dx, dz, f) in ((1, 0, "east"), (-1, 0, "west"), (0, 1, "south"), (0, -1, "north")):
            if c.name(x + dx, y1 + 1, z + dz) == "air":
                c.set(x + dx, y1 + 1, z + dz, "dark_oak_trapdoor[facing=%s,open=true,half=bottom]" % f)
    return y1 + 1


class Hall:
    """A masonry ground storey, optionally a timber storey over it (jettied to the front), a steep roof.

    doors: list of (face, index along that wall, kind) with kind "door", "double" (two wide) or "arch" (three wide,
    three high, open). The index counts along x for the front and back wall, along z for the side walls.
    """

    def __init__(self, c, w, d, ground=4, upper=4, jetty=1, ridge="x", roof=SLATE, steep=True, infill=PLASTER,
                 ground_mix=STONE, floor_mix=PLANK_FLOOR, doors=(), blind=(), seed=0, windows_up=True,
                 gable_window=True, upper_stone=False, gable=None):
        self.c, self.w, self.d = c, w, d
        self.g, self.u = ground, upper
        self.j = jetty if upper else 0
        self.ridge, self.roof, self.steep = ridge, roof, steep
        self.infill, self.ground_mix, self.floor_mix = infill, ground_mix, floor_mix
        self.doors = list(doors)
        self.blind = set(blind)                 # faces without windows
        self.seed = seed
        self.windows_up = windows_up
        self.gable_window = gable_window
        self.upper_stone = upper_stone
        self.gable = gable or ("timber" if upper and not upper_stone else "stone")
        self.zf = d - 1
        self.zu = d - 1 + self.j
        self.eave = ground + upper + (1 if upper else 0)       # the course the roof sits on

    # ---------------------------------------------------------------- walls
    def cells(self, face, upper=False):
        w, d = self.w, self.d
        zu = self.zu if upper else self.zf
        if face == "south":
            return [(x, zu) for x in range(w)]
        if face == "north":
            return [(x, 0) for x in range(w)]
        if face == "west":
            return [(0, z) for z in range(zu + 1)]
        return [(w - 1, z) for z in range(zu + 1)]

    def _door_cells(self, face):
        out = {}
        for (f, i, kind) in self.doors:
            if f != face:
                continue
            width = {"door": 1, "double": 2, "arch": 3, "gate": 5}[kind]
            for k in range(width):
                out[i + k] = (kind, k, width)
        return out

    def _ground_wall(self, face):
        c, g = self.c, self.g
        cells = self.cells(face)
        n = len(cells)
        posts = posts_along(n)
        doors = self._door_cells(face)
        ox, oz = OUT[face]
        for i, (x, z) in enumerate(cells):
            for y in range(0, g):
                if i in (0, n - 1):
                    c.set(x, y, z, "stone_bricks" if y % 2 == 0 else "polished_andesite")
                elif y == 0:
                    mix_set(c, x, y, z, ROUGH)
                else:
                    mix_set(c, x, y, z, self.ground_mix)
        for i, (kind, k, width) in doors.items():
            x, z = cells[i]
            high = {"door": 2, "double": 2, "arch": 3, "gate": 4}[kind]
            for y in range(0, high):
                c.set(x, y, z, "air")
            if kind in ("door", "double"):
                door(c, x, 0, z, face, hinge="left" if k == 0 else "right")
                c.set(x, 2, z, "chiseled_stone_bricks")
            else:
                side = None
                if k == 0:
                    side = {"south": "east", "north": "east", "west": "south", "east": "south"}[face]
                elif k == width - 1:
                    side = {"south": "west", "north": "west", "west": "north", "east": "north"}[face]
                if side:
                    c.set(x, high - 1, z, "stone_brick_stairs[facing=%s,half=top]" % turn_opposite(side))
                c.set(x, high, z, "stone_bricks")
        if face in self.blind:
            return
        last = None
        k = 0
        for i in sorted(posts):
            if last is not None and i - last > 1:
                a, b = last + 1, i - 1
                span = [a + (b - a + 1) // 2 - 1, a + (b - a + 1) // 2] if b - a + 1 >= 4 else [a + (b - a + 1) // 2]
                if not any(j in doors or j - 1 in doors or j + 1 in doors for j in span):
                    for j in span:
                        x, z = cells[j]
                        for y in range(1, min(3, g - 1)):
                            c.set(x, y, z, "glass_pane")
                        c.set(x + ox, 0, z + oz, "stone_brick_stairs[facing=%s,half=top]" % opposite(face))
                    if (self.seed + k + n) % 3 != 0:
                        for j in (span[0] - 1, span[-1] + 1):
                            if 0 < j < n - 1 and j not in doors:
                                x, z = cells[j]
                                shutter(c, x + ox, 1, z + oz, face)
                                if g >= 4:
                                    shutter(c, x + ox, 2, z + oz, face)
                k += 1
            last = i

    def _upper_wall(self, face):
        c, g, u = self.c, self.g, self.u
        cells = self.cells(face, upper=True)
        n = len(cells)
        posts = posts_along(n)
        ox, oz = OUT[face]
        axis = "x" if face in ("south", "north") else "z"
        for i, (x, z) in enumerate(cells):
            c.set(x, g, z, log(axis))                              # the beam the storey stands on
            for y in range(g + 1, g + u + 1):
                if self.upper_stone:
                    if i in (0, n - 1):
                        c.set(x, y, z, "stone_bricks" if y % 2 == 0 else "polished_andesite")
                    else:
                        mix_set(c, x, y, z, self.ground_mix)
                elif i in posts:
                    c.set(x, y, z, log("y"))
                elif y == g + u:
                    c.set(x, y, z, log(axis))                      # the wall plate
                else:
                    mix_set(c, x, y, z, self.infill)
        if face in self.blind or not self.windows_up:
            return
        last = None
        for i in sorted(posts):
            if last is not None and i - last > 1:
                a, b = last + 1, i - 1
                span = [a + (b - a + 1) // 2 - 1, a + (b - a + 1) // 2] if b - a + 1 >= 4 else [a + (b - a + 1) // 2]
                for j in span:
                    x, z = cells[j]
                    for y in range(g + 2, min(g + 4, g + u)):
                        c.set(x, y, z, "glass_pane")
                    if c.name(x + ox, g + 1, z + oz) == "air":
                        c.set(x + ox, g + 1, z + oz, "spruce_trapdoor[facing=%s,open=false,half=top]" % face)
            last = i

    # ---------------------------------------------------------------- build
    def build(self):
        c, w, d, g, u = self.c, self.w, self.d, self.g, self.u
        zf, zu = self.zf, self.zu
        top = self.eave + (max(w, d) if self.steep else max(w, d) // 2) + 3
        for x in range(-1, w + 1):
            for z in range(-1, zu + 2):
                for y in range(0, top):
                    if c.name(x, y, z) != "air":
                        c.set(x, y, z, "air")
        floor(c, 0, 0, w - 1, zf, self.floor_mix)
        foundation(c, 0, 0, w - 1, zf)
        for face in ("north", "west", "east", "south"):
            self._ground_wall(face)
        if u:
            for x in range(1, w - 1):
                for z in range(1, zu):
                    c.set(x, g, z, "spruce_planks")
            for face in ("north", "west", "east", "south"):
                self._upper_wall(face)
            for x in range(1, w - 1):                             # a ceiling closes the roof space
                for z in range(1, zu):
                    c.set(x, g + u, z, "spruce_planks")
            for (x, z) in ((0, 0), (w - 1, 0), (0, zu), (w - 1, zu)):
                for y in range(g + 1, g + u + 1):
                    c.set(x, y, z, "stone_bricks" if self.upper_stone and y % 2 == 0 else
                          ("polished_andesite" if self.upper_stone else log("y")))
            if self.j:
                for x in sorted(posts_along(w)):
                    c.set(x, g - 1, zu, stair(TIMBER, "north", top=True))
        return self.roof_on()

    def roof_on(self):
        c, w = self.c, self.w
        y = self.eave
        zu = self.zu if self.u else self.zf

        def gable(x, yy, z):
            if self.ridge == "x":
                pos, lo, hi = z, 0, zu
            else:
                pos, lo, hi = x, 0, w - 1
            mid = (lo + hi) / 2.0
            if self.gable_window and abs(pos - mid) < 1.1 and yy in (y + 1, y + 2) and hi - lo >= 6:
                return "glass_pane"
            if self.gable == "stone":
                wx, wy, wz = c.at(x, yy, z)
                return self.ground_mix.at(wx, wy, wz)
            if yy == y:
                return log("z" if self.ridge == "x" else "x")
            if abs(pos - mid) < 0.6 or int(round(abs(pos - mid))) % 3 == 0:
                return log("y")
            wx, wy, wz = c.at(x, yy, z)
            return self.infill.at(wx, wy, wz)

        self.top = gable_roof(c, 0, 0, w - 1, zu, y, self.roof, ridge_axis=self.ridge, overhang=1, steep=self.steep,
                              gable_fill=gable)
        return self.top


def opposite(face):
    return {"south": "north", "north": "south", "east": "west", "west": "east"}[face]


def turn_opposite(face):
    return opposite(face)


def table(c, x, y, z, length=1, axis="x", wood="spruce"):
    """A table: fence legs, a top of pressure-plate-thin boards (trapdoors)."""
    for i in range(length):
        px, pz = (x + i, z) if axis == "x" else (x, z + i)
        c.set(px, y, pz, "%s_fence" % wood)
        c.set(px, y + 1, pz, "%s_pressure_plate" % wood)


def crate(c, x, y, z, seed=0):
    """A packing case made of blocks nobody can open: a stripped log on end or a boarded cube."""
    k = int(hash01(x, y + seed, z, 531) * 97) % 4
    c.set(x, y, z, ("spruce_planks", "stripped_spruce_wood", "dark_oak_planks", "stripped_dark_oak_wood")[k])
    for (dx, dz, f) in ((1, 0, "east"), (-1, 0, "west"), (0, 1, "south"), (0, -1, "north")):
        if k < 2 and c.name(x + dx, y, z + dz) == "air" and hash01(x + dx, y, z + dz, 533) < 0.5:
            c.set(x + dx, y, z + dz, "spruce_trapdoor[facing=%s,open=true,half=bottom]" % f)


def heap(c, x, y, z, blocks, r=2.2, h=2, seed=0):
    """A small heap of loose material (ore, coal, spoil) round the local cell (x, y, z)."""
    ri = int(math.ceil(r))
    for dx in range(-ri, ri + 1):
        for dz in range(-ri, ri + 1):
            dist = math.hypot(dx, dz) / r
            top = int(round(h * (1 - dist * dist) + 0.4 * (hash01(x + dx, seed, z + dz, 535) - 0.5)))
            for yy in range(y, y + max(0, top)):
                if c.name(x + dx, yy, z + dz) == "air":
                    k = int(hash01(x + dx, yy, z + dz, 537 + seed) * len(blocks))
                    c.set(x + dx, yy, z + dz, blocks[k])


def standins(w):
    """Preview only: the lamp props are item displays the ray caster cannot draw, so a post and a lantern stand
    in for each of them in the dump. Never call this before an export."""
    for p in list(w.props):
        kind = p["kind"]
        x, y, z = int(math.floor(p["x"])), int(p["y"]), int(math.floor(p["z"]))
        if kind in ("lamp", "lamp_twin", "lamp_quay", "pit_lamp", "pit_lamp_twin"):
            for yy in range(y, y + 3):
                w.set(x, yy, z, "cobblestone_wall" if yy < y + 2 else "dark_oak_fence")
            if w.is_air(x, y + 3, z) or w.name(x, y + 3, z) == "light":
                w.set(x, y + 3, z, "lantern[hanging=false]")
        elif kind == "lamp_low":
            w.set(x, y, z, "stone_brick_wall")
            if w.is_air(x, y + 1, z) or w.name(x, y + 1, z) == "light":
                w.set(x, y + 1, z, "lantern[hanging=false]")
        elif kind == "station_bell":
            if w.is_air(x, y, z):
                w.set(x, y, z, "bell[attachment=ceiling,facing=north]")
        elif kind in ("lamp_wall", "pit_lamp_wall", "pit_lamp_hang"):
            if w.is_air(x, y, z) or w.name(x, y, z) == "light":
                w.set(x, y, z, "lantern[hanging=true]")
        elif kind in ("pit_lamp_stand", "pit_lamp_stand_soul"):
            if w.is_air(x, y, z) or w.name(x, y, z) == "light":
                w.set(x, y, z, "%slantern[hanging=false]" % ("soul_" if kind.endswith("soul") else ""))
        elif kind in ("mine_bench", "mine_chair", "mine_table", "timber_stack", "rock_drill", "cart", "cart_tipped",
                      "wheelbarrow", "tool_rack", "sacks"):
            # the furniture and plant of the yards, roughly, so the pictures show where they stand
            face = {0: "south", 90: "west", 180: "north", -180: "north", -90: "east"}[int(round(p["yaw"] / 90.0)) * 90]
            ax = (1, 0) if face in ("south", "north") else (0, 1)
            back = opposite(face)

            def put(dx, dy, dz, state):
                if w.is_air(x + dx, y + dy, z + dz) or w.name(x + dx, y + dy, z + dz) in ("barrier", "light"):
                    w.set(x + dx, y + dy, z + dz, state)
            if kind == "mine_bench":
                for i in (-1, 0):
                    put(ax[0] * i, 0, ax[1] * i, "spruce_stairs[facing=%s,half=bottom]" % back)
            elif kind == "mine_chair":
                put(0, 0, 0, "dark_oak_stairs[facing=%s,half=bottom]" % back)
            elif kind == "mine_table":
                put(0, 0, 0, "stripped_spruce_log[axis=y]")
            elif kind == "timber_stack":
                for i in (-1, 0, 1):
                    put(ax[0] * i, 0, ax[1] * i, "spruce_log[axis=%s]" % ("x" if ax[0] else "z"))
                put(0, 1, 0, "spruce_log[axis=%s]" % ("x" if ax[0] else "z"))
            elif kind == "rock_drill":
                put(0, 0, 0, "anvil[facing=%s]" % ("east" if ax[0] else "south"))
                put(0, 1, 0, "polished_blackstone_wall")
            elif kind in ("cart", "cart_tipped"):
                put(0, 0, 0, "dark_oak_trapdoor[facing=north,half=top,open=false]")
            else:
                put(0, 0, 0, "spruce_trapdoor[facing=north,half=bottom,open=false]")
        elif kind == "sheave_wheel":
            r = 1.375 * p["scale"]
            cy, cz = p["y"] + p.get("lift", 0.0), p["z"]
            for dy in range(-4, 5):
                for dz in range(-4, 5):
                    yy, zz = int(math.floor(cy)) + dy, int(math.floor(cz)) + dz
                    d = math.hypot(yy + 0.5 - cy, zz + 0.5 - cz)
                    if abs(d - r + 0.4) <= 0.55 and w.is_air(x, yy, zz):
                        w.set(x, yy, zz, "polished_blackstone")
                    elif d < r - 0.9 and (abs(yy + 0.5 - cy) < 0.6 or abs(zz + 0.5 - cz) < 0.6) and w.is_air(x, yy, zz):
                        w.set(x, yy, zz, "dark_oak_fence")
        elif kind == "hoist_rope":
            n = int(round(2.1213 * p["scale"]))
            cy, cz = p["y"] + p.get("lift", 0.0), p["z"]
            for k in range(-n // 2, n // 2 + 1):
                yy, zz = int(math.floor(cy + k)), int(math.floor(cz + k))
                if w.is_air(x, yy, zz):
                    w.set(x, yy, zz, "chain[axis=z]")


class OnlyAir:
    """A canvas that only writes into air: for a roof that runs into another roof."""

    def __init__(self, c):
        self.c = c
        self.w, self.rot, self.mirror = c.w, c.rot, c.mirror

    def at(self, x, y, z):
        return self.c.at(x, y, z)

    def st(self, s):
        return self.c.st(s)

    def name(self, x, y, z):
        return self.c.name(x, y, z)

    def set(self, x, y, z, s):
        if self.c.name(x, y, z) == "air":
            self.c.set(x, y, z, s)


def place(w, cx, cz, wd, dp, facing, y):
    """A canvas for a building wd wide and dp deep whose footprint is centred on (cx, cz) and whose front looks
    `facing`."""
    if facing == "south":
        return Canvas(w, cx - wd // 2, y, cz - dp // 2, 0)
    if facing == "west":
        return Canvas(w, cx + dp // 2, y, cz - wd // 2, 1)
    if facing == "north":
        return Canvas(w, cx + wd // 2, y, cz + dp // 2, 2)
    return Canvas(w, cx - dp // 2, y, cz + wd // 2, 3)


def trough(c, x, y, z, length=2, axis="x"):
    """A quench trough: still water held between boards."""
    cells = [((x + i, z) if axis == "x" else (x, z + i)) for i in range(length)]
    for (px, pz) in cells:
        c.set(px, y, pz, "water[level=0]")
    for (px, pz) in cells:
        for (dx, dz, f) in ((1, 0, "east"), (-1, 0, "west"), (0, 1, "south"), (0, -1, "north")):
            if (px + dx, pz + dz) not in cells and c.name(px + dx, y, pz + dz) == "air":
                c.set(px + dx, y, pz + dz, "dark_oak_trapdoor[facing=%s,open=true,half=bottom]" % f)
