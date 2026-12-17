"""The dungeon generator's ground floor: one room as a block of rock that air is cut out of.

A room is a square template (side S), H cells high above its floor and D cells deep below it. Local coordinates:
x east, z south, y up, the floor block at y 0 (a player stands at y 1). Rooms are written as vanilla structure
NBT files the plugin pastes and turns in quarter turns; what the plugin needs to know about a room (doors, pads,
loot, marks, props) goes into the floor's pool file (pool.py).

How a room is built (the Crypt of the main island works the same way):
  1. `carve(mask)`  boolean volumes of air (vaults, halls, niches, pits) over the grids `r.X, r.Y, r.Z`;
  2. `line(theme)`  every rock cell that touches air becomes masonry: floor, wall, vault, each a patchy mix,
                    with a skirting and string courses; rock that touches no air is left out of the file;
  3. set pieces     piers, arches, ribs, bars, steps (kit.py), written straight into the cells;
  4. dressing       lamps and furniture are props (`prop`, `lamp`): never blocks. A lamp sets a `light` block.

The Morningbell toolkit (AetherionTutorial/tools/isle) carries the block array, the connection states, the NBT
codec and the preview caster.
"""
import gzip
import json
import math
import os
import sys

import numpy as np
from scipy import ndimage

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.normpath(os.path.join(HERE, "..", "..", ".."))
TOOLKIT = os.environ.get("ISLE_TOOLKIT") or os.path.join(REPO, "AetherionTutorial", "tools", "isle")
ITEM_TOOLS = os.path.join(REPO, "AetherionItems", "tools")
for p in (TOOLKIT, ITEM_TOOLS):
    if p not in sys.path:
        sys.path.insert(0, p)

import nbt  # noqa: E402
import world as W  # noqa: E402
from build import turn_state  # noqa: E402
from noise import hash01, value  # noqa: E402

DATA_VERSION = 3955                       # 1.21.1
DOOR_HALF, DOOR_H = 2, 4                  # a door mouth: 5 wide, 4 high above the floor
SIDES = ("MINZ", "MAXX", "MAXZ", "MINX")  # north, east, south, west: the plugin's order, clockwise
PROP_ITEM = "minecraft:turtle_scute"
WALL_YAW = {"north": 0.0, "east": 90.0, "south": 180.0, "west": 270.0}   # the side the back of a wall prop is on
NEIGH = np.ones((3, 3, 3), bool)
NOT_ROCK = ("air", "light", "barrier", "water", "chain", "iron_bars")

_props_meta = None


def props_meta():
    """name -> {cmd, foot, lights} of every world prop (written by AetherionItems/tools/gen_world_props.py)."""
    global _props_meta
    if _props_meta is None:
        with open(os.path.join(ITEM_TOOLS, "world_props.json"), encoding="utf-8") as f:
            _props_meta = json.load(f)
    return _props_meta


_boxes = {}


def model_box(name):
    """(lowest, highest) pixel row of a prop's model: where its foot and its top are."""
    if name not in _boxes:
        path = os.path.join(REPO, "AetherionItems", "resourcepack", "assets", "aetherion", "models", "item", "world",
                            name + ".json")
        with open(path, encoding="utf-8") as f:
            m = json.load(f)
        if "elements" not in m:
            return model_box(m["parent"].split("/")[-1])
        _boxes[name] = (min(e["from"][1] for e in m["elements"]), max(e["to"][1] for e in m["elements"]))
    return _boxes[name]


_extents = {}


def model_extent(name):
    """The largest of a prop model's three sizes, in pixels (16 = one block)."""
    if name not in _extents:
        path = os.path.join(REPO, "AetherionItems", "resourcepack", "assets", "aetherion", "models", "item", "world",
                            name + ".json")
        with open(path, encoding="utf-8") as f:
            m = json.load(f)
        if "elements" not in m:
            return model_extent(m["parent"].split("/")[-1])
        _extents[name] = max(max(e["to"][a] for e in m["elements"]) - min(e["from"][a] for e in m["elements"])
                             for a in range(3))
    return _extents[name]


# How far a prop is drawn (Robb's second run, 2026-12-17: "die Performance ist allein schon am ersten Floor extrem
# gering"). Every prop used to carry the plugin's default view of 1.5 (96 blocks at the game's default entity
# distance), and the game does not hide entities behind stone: from anywhere in a Floor 1 run about 400 props were
# drawn at once. Now a prop is drawn as far as the farthest corner of its own room and a few blocks more (so from
# anywhere in the room and from the door of the next): a big one (or a lamp) that far, furniture three quarters of
# it, small things half of it.
VIEW_NEAR = 32.0                 # blocks: nothing is drawn closer in than this
VIEW_FAR = 96.0                  # blocks: the old default, never more
VIEW_MARGIN = 6.0                # blocks beyond the room's farthest corner


def prop_reach(size, x, z):
    """Blocks a prop at (x, z) of a room must be seen from: its farthest corner, and a little more."""
    far = max(math.hypot(x - cx, z - cz) for cx in (0, size) for cz in (0, size))
    return min(VIEW_FAR, max(VIEW_NEAR, far + VIEW_MARGIN))


def view_range(size, x, z, name, scale, lamp=False):
    """A prop's view range for the display entity (times 64 blocks), from where it stands in its room and its size."""
    reach = prop_reach(size, x, z)
    big = model_extent(name) / 16.0 * scale
    if lamp or big >= 2.0:
        blocks = reach
    elif big >= 1.0:
        blocks = max(VIEW_NEAR, 0.75 * reach)
    else:
        blocks = max(VIEW_NEAR, 0.5 * reach)
    return round(min(reach, blocks) / 64.0, 2)


def ceil16(n):
    return (n + 15) // 16 * 16


def pick(w, weighted, r):
    """Block ids for an array r in [0, 1): the weighted list as shares of that range."""
    names = [n for n, _ in weighted]
    cum = np.cumsum([wt for _, wt in weighted], dtype=np.float64)
    cum /= cum[-1]
    ids = np.array([w.id(W.norm(n)) for n in names], dtype=np.uint16)
    return ids[np.minimum(np.searchsorted(cum, r, side="right"), len(names) - 1)]


class Room:
    def __init__(self, rid, size, height, depth=0, cls="SMALL", title=None, floor=1, seed=0):
        assert size % 2 == 1, "a room's side is odd: its doors sit on the middle cell"
        self.id, self.S, self.H, self.D = rid, size, height, depth
        self.cls, self.title, self.floor = cls, title or rid, floor
        self.seed = seed or (sum(ord(c) * (i + 7) for i, c in enumerate(rid)) % 9973 + 11)
        side = ceil16(size)
        self.w = W.World(0, 0, side, side, 0, ceil16(height + depth))
        self.c = size // 2
        shape = (height + depth, size, size)
        self.Y, self.Z, self.X = np.meshgrid(np.arange(-depth, height), np.arange(size), np.arange(size),
                                             indexing="ij")
        self.air = np.zeros(shape, bool)
        self.keep = np.zeros(shape, bool)        # cells a later `line` must not touch (set pieces)
        self.doors = []
        self.pads = []
        self.loot = None
        self.marks = {}
        self.props = []
        self.lamps = []
        self.weight = 3
        self.backing = "cobbled_deepslate"       # what closes the hull behind a cut made after the lining
        self.enter = None                        # the one door a run may come in by (an arena's front door)
        self.abyss = None                        # [z][x]: where the template's lowest layer is open to the void
                                                 # (a player who falls is set back by the run, see CONTRACTS)
        self.views = []                          # extra pictures: (eye, target) pairs, local coordinates
        self.notes = []                          # what the room tells (for the design doc and the check)

    # ---------------------------------------------------------------- cells
    @property
    def sub(self):
        """The room's own cells in the world array, [y][z][x], y from -D."""
        return self.w.blocks[:self.H + self.D, :self.S, :self.S]

    def wy(self, y):
        return y + self.D

    def inside(self, x, y, z):
        return 0 <= x < self.S and 0 <= z < self.S and -self.D <= y < self.H

    def set(self, x, y, z, state):
        if self.inside(x, y, z):
            self.w.set(x, y + self.D, z, W.norm(state))
            self.air[y + self.D, z, x] = False
            self.keep[y + self.D, z, x] = True

    def soft(self, x, y, z, state):
        """Set only where nothing is yet."""
        if self.inside(x, y, z) and self.w.is_air(x, y + self.D, z):
            self.set(x, y, z, state)

    def clear(self, x, y, z):
        if self.inside(x, y, z):
            self.w.set(x, y + self.D, z, "minecraft:air")
            self.air[y + self.D, z, x] = True
            self.keep[y + self.D, z, x] = True

    def name(self, x, y, z):
        if not self.inside(x, y, z):
            return "void"
        return self.w.name(x, y + self.D, z)

    def is_air(self, x, y, z):
        return self.inside(x, y, z) and self.name(x, y, z) in ("air", "light")

    def fill(self, x1, y1, z1, x2, y2, z2, state):
        for y in range(min(y1, y2), max(y1, y2) + 1):
            for z in range(min(z1, z2), max(z1, z2) + 1):
                for x in range(min(x1, x2), max(x1, x2) + 1):
                    self.set(x, y, z, state)

    def open(self, x1, y1, z1, x2, y2, z2):
        for y in range(min(y1, y2), max(y1, y2) + 1):
            for z in range(min(z1, z2), max(z1, z2) + 1):
                for x in range(min(x1, x2), max(x1, x2) + 1):
                    self.clear(x, y, z)

    def put(self, mask, state):
        """A whole boolean volume at once (over the room's grids)."""
        i = self.w.id(W.norm(state))
        self.sub[mask] = i
        self.air[mask] = i == 0
        self.keep[mask] = True

    def put_mix(self, mask, pairs, scale=3.0, seed=0):
        n = self.noise(scale, seed)
        self.sub[mask] = pick(self.w, pairs, n)[mask]
        self.air[mask] = False
        self.keep[mask] = True

    def noise(self, scale=3.0, seed=0):
        """Patchy numbers in [0, 1) over the room's grids: big soft patches with a little grain."""
        s = self.seed + seed
        n = value(self.X + self.Y * 0.71, self.Z - self.Y * 0.53, scale, s)
        n = (n - 0.16) / 0.68 * 0.82 + hash01(self.X, self.Y, self.Z, s + 1) * 0.18
        return np.clip(n, 0, 0.999)

    # ---------------------------------------------------------------- air and masonry
    def carve(self, mask):
        self.air |= mask & ~self.keep

    def box(self, x1, y1, z1, x2, y2, z2):
        """The cells of a box as a mask (inclusive)."""
        return ((self.X >= x1) & (self.X <= x2) & (self.Y >= y1) & (self.Y <= y2) & (self.Z >= z1)
                & (self.Z <= z2))

    def door(self, side, deep=2):
        """Opens a door mouth (5 x 4 at the middle of a side), `deep` cells into the room. Two at least: the outer
        cell is the mouth itself (walled up by the plugin when no corridor leaves here), the second is the niche
        the gate or the shut door stands in."""
        deep = max(2, deep)
        c, S = self.c, self.S
        h = DOOR_HALF
        if side == "MINZ":
            m = self.box(c - h, 1, 0, c + h, DOOR_H, deep - 1)
        elif side == "MAXZ":
            m = self.box(c - h, 1, S - deep, c + h, DOOR_H, S - 1)
        elif side == "MINX":
            m = self.box(0, 1, c - h, deep - 1, DOOR_H, c + h)
        else:
            m = self.box(S - deep, 1, c - h, S - 1, DOOR_H, c + h)
        self.air |= m
        if side not in self.doors:
            self.doors.append(side)
        return m

    def mouth(self, side, plane=0):
        """(cells of the mouth in the given plane counted inward, the unit step inward)."""
        c, S, h = self.c, self.S, DOOR_HALF
        out = []
        for a in range(c - h, c + h + 1):
            for y in range(1, DOOR_H + 1):
                out.append({"MINZ": (a, y, plane), "MAXZ": (a, y, S - 1 - plane), "MINX": (plane, y, a),
                            "MAXX": (S - 1 - plane, y, a)}[side])
        return out, {"MINZ": (0, 1), "MAXZ": (0, -1), "MINX": (1, 0), "MAXX": (-1, 0)}[side]

    def line(self, theme, air=None):
        """Masonry on every rock cell that touches the air. Returns the masks (floor, wall, ceil)."""
        air = self.air if air is None else air
        rock = ~air
        shell = ndimage.binary_dilation(air, structure=NEIGH) & rock & ~self.keep
        up = np.zeros_like(air)
        up[:-1] = air[1:]
        dn = np.zeros_like(air)
        dn[1:] = air[:-1]
        floor = shell & up
        ceil = shell & dn & ~floor
        wall = shell & ~floor & ~ceil
        sub = self.sub
        sub[wall] = pick(self.w, theme["wall"], self.noise(theme.get("wall_scale", 3.0), 1))[wall]
        sub[ceil] = pick(self.w, theme["vault"], self.noise(3.4, 2))[ceil]
        sub[floor] = pick(self.w, theme["floor"], self.noise(theme.get("floor_scale", 3.6), 3))[floor]
        # courses: what makes a wall read as built and not as poured
        side_air = ndimage.binary_dilation(air, structure=ndimage.generate_binary_structure(3, 1)) & wall
        for dy, block in theme.get("courses", {}).items():
            m = side_air & (self.Y == dy)
            sub[m] = self.w.id(W.norm(block))
        self.air = air.copy()
        sub[air & ~self.keep] = 0
        return floor, wall, ceil

    # ---------------------------------------------------------------- props, lamps, marks
    def prop(self, name, x, y, z, yaw=0.0, scale=1.0, lift=None, **extra):
        """A model of the pack at a point (local, y in blocks above the floor block's top = feet level 1.0)."""
        e = {"name": name, "x": round(float(x), 3), "y": round(float(y), 3), "z": round(float(z), 3),
             "yaw": round(float(yaw) % 360.0, 1), "scale": round(float(scale), 3)}
        if lift is not None:
            e["lift"] = lift
        e.update(extra)
        self.props.append(e)
        return e

    def lamp(self, name, x, y, z, yaw=0.0, level=13, scale=1.0, cell=None, **extra):
        """A lamp prop and the light block that makes it shine. (x, y, z) is the prop's foot or hook."""
        e = self.prop(name, x, y, z, yaw, scale, lamp=True, **extra)
        lx, ly, lz = cell if cell else (int(math.floor(x)), int(math.floor(y)), int(math.floor(z)))
        for cand in ((lx, ly, lz), (lx, ly + 1, lz), (lx, ly - 1, lz)):
            if self.inside(*cand) and self.name(*cand) == "air":
                self.w.set(cand[0], cand[1] + self.D, cand[2], "minecraft:light[level=%d,waterlogged=false]" % level)
                self.keep[cand[1] + self.D, cand[2], cand[0]] = True
                self.lamps.append((cand, level, name))
                return e
        raise ValueError("%s: no free cell for the lamp %s at %s" % (self.id, name, (x, y, z)))

    def hang(self, name, x, top, z, yaw=0.0, scale=1.0, level=0, **extra):
        """A prop hung so that its highest point meets `top` (the underside of what it hangs from). With a level it
        is a lamp: the light block sits in the cell of its flame."""
        foot = props_meta()[name].get("foot", 0)
        lo, hi = model_box(name)
        y = top - (hi - foot) / 16.0 * scale
        if not level:
            return self.prop(name, x, y, z, yaw, scale, **extra)
        glow = props_meta()[name].get("lights") or [[8, (lo + hi) / 2.0, 8]]
        gy = y + (glow[0][1] - foot) / 16.0 * scale
        return self.lamp(name, x, y, z, yaw, level, scale, cell=(int(math.floor(x)), int(math.floor(gy)),
                                                                 int(math.floor(z))), **extra)

    def roof(self, x, z, y=1):
        """The lowest solid cell over (x, y, z): what a thing hung there hangs from. Where the floor is raised
        (a dais, a gallery) and (x, y, z) lies in it, the search starts on that floor."""
        y0 = y
        while y < self.H and not self.is_air(x, y, z) and y - y0 < 12:
            y += 1
        if y >= self.H or not self.is_air(x, y, z):
            return y0
        while y < self.H and self.is_air(x, y, z):
            y += 1
        return y

    def ground(self, x, z, y=None):
        """Feet level in a column: the lowest air cell with stone under it, searched downward from y (default: the
        top of the room). None where the column has no floor."""
        y = self.H - 1 if y is None else y
        while y > -self.D and not self.is_air(x, y, z):
            y -= 1
        while y > -self.D and self.is_air(x, y - 1, z):
            y -= 1
        return y if self.is_air(x, y, z) and y > -self.D else None

    def stand(self, name, x, z, y=1, yaw=0.0, scale=1.0, dx=0.0, dz=0.0, **extra):
        """A prop standing on the floor of a cell, at its middle (dx, dz move it within the cell)."""
        return self.prop(name, x + 0.5 + dx, y, z + 0.5 + dz, yaw, scale, **extra)

    def on_wall(self, name, x, y, z, side, scale=1.0, level=0, dy=0.0, slide=0.0, **extra):
        """A wall prop (its back plate is the model's north face) in cell (x, y, z), on the cell's `side` wall.
        A model grows about its middle, so a prop of scale s is set (s - 1) / 2 out from the wall: its back plate
        stays on the wall's face at any scale. `slide` moves it along the wall (towards +x or +z)."""
        yaw = WALL_YAW[side]
        out = (scale - 1.0) / 2.0
        ox, oz = {"north": (0, 1), "south": (0, -1), "west": (1, 0), "east": (-1, 0)}[side]
        px = x + 0.5 + ox * out + (slide if oz else 0.0)
        pz = z + 0.5 + oz * out + (slide if ox else 0.0)
        if level:
            return self.lamp(name, px, y + dy, pz, yaw, level, scale, cell=(x, y, z), **extra)
        return self.prop(name, px, y + dy, pz, yaw, scale, **extra)

    def wall_cell(self, x, y, z, side, reach=12):
        """Walks from an air cell towards a side until the next cell is masonry: the cell a wall prop hangs in."""
        ox, oz = {"north": (0, -1), "south": (0, 1), "west": (-1, 0), "east": (1, 0)}[side]
        for _ in range(reach):
            if not self.is_air(x + ox, y, z + oz):
                break
            x, z = x + ox, z + oz
        return x, z

    def pendant(self, name, x, z, drop=0, scale=1.0, level=0, y=1, chain=True, **extra):
        """A prop hung over cell (x, z) from the vault, `drop` cells of chain between."""
        top = self.roof(x, z, y)
        if chain:
            for i in range(drop):
                self.set(x, top - 1 - i, z, "chain[axis=y,waterlogged=false]")
        return self.hang(name, x + 0.5, top - drop, z + 0.5, scale=scale, level=level, **extra)

    def glow(self, x, y, z, level=7):
        """A plain light block: a little fill light where a fight must stay readable (never a lamp's stand-in)."""
        if self.inside(x, y, z) and self.name(x, y, z) == "air":
            self.w.set(x, y + self.D, z, "minecraft:light[level=%d,waterlogged=false]" % level)
            self.keep[y + self.D, z, x] = True

    def block_prop(self, x, y, z):
        """An unseen barrier where a prop must stop a player or a monster."""
        if self.inside(x, y, z) and self.name(x, y, z) == "air":
            self.w.set(x, y + self.D, z, "minecraft:barrier")
            self.keep[y + self.D, z, x] = True

    def pad(self, x, z, dy=0):
        self.pads.append([int(x), int(z)] + ([int(dy)] if dy else []))

    def mark(self, key, *v, **extra):
        self.marks.setdefault(key, []).append(list(v) if not extra else {"at": list(v), **extra})

    # ---------------------------------------------------------------- out
    def finish(self):
        """Closes what later cuts opened (a pit dug after the lining) with the backing stone, then lets the
        toolkit work out the connection states (bars, walls, stairs)."""
        hole = (self.sub == 0) & ~self.air & ndimage.binary_dilation(self.air, structure=NEIGH)
        self.sub[hole] = self.w.id(W.norm(self.backing))
        self.w.finalize()
        return self

    def structure(self):
        """The template as a vanilla structure NBT (gzip). Air is left out: the instance world is empty."""
        sub = self.sub
        used = np.unique(sub)
        remap = {}
        palette = []
        for i in used:
            if i == 0:
                continue
            remap[int(i)] = len(palette)
            palette.append(nbt.state_tag(self.w.palette[int(i)]))
        ys, zs, xs = np.nonzero(sub)
        blocks = []
        for y, z, x in zip(ys.tolist(), zs.tolist(), xs.tolist()):
            blocks.append(nbt.Compound({"pos": nbt.List(3, [nbt.Int(x), nbt.Int(y), nbt.Int(z)]),
                                        "state": nbt.Int(remap[int(sub[y, z, x])])}))
        root = nbt.Compound({
            "DataVersion": nbt.Int(DATA_VERSION),
            "size": nbt.List(3, [nbt.Int(self.S), nbt.Int(self.H + self.D), nbt.Int(self.S)]),
            "palette": nbt.List(10, palette),
            "blocks": nbt.List(10, blocks),
            "entities": nbt.List(10, []),
        })
        return gzip.compress(nbt.dumps(root), mtime=0)

    def thin(self, spacing, more_than=6):
        """Fewer of the same thing in one room (Robb's second run, 2026-12-17: "wenn jetzt irgendwie der gleiche
        Prop 10-mal drin ist oder so, dass wir den halt ein paar Mal rausnehmen einfach"). For every model named in
        `spacing` (name -> blocks) that stands more than `more_than` times in the room, a copy nearer than that to
        one already kept goes; bigger copies are kept first, then in the order they were set. A lamp's light block
        stays where it was, so the room is as bright as before. A prop with a role or a spin is never taken.
        Returns how many went."""
        count = {}
        for e in self.props:
            count[e["name"]] = count.get(e["name"], 0) + 1
        kept = {}
        drop = set()
        for i in sorted(range(len(self.props)), key=lambda i: (-self.props[i]["scale"], i)):
            e = self.props[i]
            d = spacing.get(e["name"])
            if d is None or count[e["name"]] <= more_than or "role" in e or "spin" in e:
                continue
            at = (e["x"], e["y"], e["z"])
            near = kept.setdefault(e["name"], [])
            if any(math.dist(at, p) < d for p in near):
                drop.add(i)
            else:
                near.append(at)
        self.props = [e for i, e in enumerate(self.props) if i not in drop]
        return len(drop)

    def prop_list(self):
        """The props as the plugin reads them: WorldDecor's fields in template-local coordinates."""
        meta = props_meta()
        out = []
        for e in self.props:
            m = meta[e["name"]]
            lift = e.get("lift", (8.0 - m.get("foot", 0)) / 16.0 * e["scale"])
            row = {"item": PROP_ITEM, "cmd": m["cmd"], "x": e["x"], "y": e["y"],
                   "z": e["z"], "yaw": e["yaw"], "scale": e["scale"], "lift": round(lift, 3)}
            for k in ("view", "spin", "role"):
                if k in e:
                    row[k] = e[k]
            if "view" not in row:
                row["view"] = view_range(self.S, e["x"], e["z"], e["name"], e["scale"], bool(e.get("lamp")))
            out.append(row)
        return out

    def entry(self):
        """The room's row in the floor's pool file (version 3)."""
        e = {"file": self.id + ".nbt", "title": self.title, "class": self.cls, "size": self.S,
             "height": self.H + self.D, "base": self.D, "weight": self.weight,
             "doors": [s for s in SIDES if s in self.doors]}
        if self.enter:
            e["enter"] = self.enter
        if self.loot:
            e["loot"] = list(self.loot)
        if self.pads:
            e["pads"] = self.pads
        if self.props:
            e["props"] = self.id + ".props.json"
        if self.marks:
            e["marks"] = self.marks
        return e

    def dump(self, folder):
        self.w.dump(folder)
        doc = {"props": [dict(p, y=p["y"] + self.D) for p in self.prop_list()]}
        with open(os.path.join(folder, "decor.json"), "w", encoding="utf-8") as f:
            json.dump(doc, f)
        return folder


# -------------------------------------------------------------------- reading a template back
def read_structure(path):
    """(size (x, y, z), palette of state strings, int array [y][z][x] of palette ids + 1, 0 = nothing)."""
    _, root = nbt.read(path)
    doc = nbt.plain(root)
    sx, sy, sz = doc["size"]
    pal = []
    for p in doc["palette"]:
        props = p.get("Properties") or {}
        pal.append(W.canon(p["Name"], props))
    arr = np.zeros((sy, sz, sx), np.uint16)
    for b in doc["blocks"]:
        x, y, z = b["pos"]
        arr[y, z, x] = b["state"] + 1
    return (sx, sy, sz), pal, arr


def structure_world(path, pad=0):
    """A template as a toolkit world (for pictures and checks)."""
    (sx, sy, sz), pal, arr = read_structure(path)
    side = ceil16(max(sx, sz) + 2 * pad)
    w = W.World(0, 0, side, side, 0, ceil16(sy))
    ids = np.array([0] + [w.id(W.norm(s)) for s in pal], dtype=np.uint16)
    w.blocks[:sy, pad:pad + sz, pad:pad + sx] = ids[arr]
    return w, (sx, sy, sz)


def turn_cells(arr, r):
    """A [y][z][x] array turned r quarter turns clockwise seen from above (north -> east), as the plugin turns."""
    return np.rot90(arr, k=-r, axes=(1, 2)) if r % 4 else arr


def turn_palette(w_from, r):
    return [turn_state(s, r) for s in w_from.palette]
