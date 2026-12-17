"""The building kit of the dungeons: the pieces every room is made of.

Volumes (masks over a room's grids) for halls and vaults, and set pieces written straight into the cells:
arches, ribs, piers, columns, bars, steps, galleries, heaps of rubble, grates. The three floors share the kit and
differ in their theme (materials) and in how they use it:

  Floor 1  the Warden's Prison   low and heavy: round barrel vaults on thick ribs, tiers of cells, pits and drains
  Floor 2  Frostbound            tall and narrow: pointed vaults, broken open to drift and ice
  Floor 3  the Throne of Ashes   wide and burnt: flat coffered halls on great piers, fallen roofs, the void beyond
"""
import math

import numpy as np
from scipy import ndimage

import core
from core import W

OPP = {"north": "south", "south": "north", "east": "west", "west": "east"}
VEC = {"north": (0, -1), "south": (0, 1), "west": (-1, 0), "east": (1, 0)}
LEFT = {"north": "west", "west": "south", "south": "east", "east": "north"}
RIGHT = {v: k for k, v in LEFT.items()}

# ------------------------------------------------------------------------------------------------ themes
F1 = {
    "name": "prison",
    "wall": [("tuff_bricks", 6), ("tuff", 1.1), ("chiseled_tuff_bricks", 0.0), ("cobbled_deepslate", 0.9),
             ("deepslate_bricks", 1.4)],
    "dado": [("deepslate_bricks", 6), ("cracked_deepslate_bricks", 1.2), ("cobbled_deepslate", 1.0)],
    "vault": [("tuff_bricks", 5), ("tuff", 1.6), ("polished_tuff", 0.6)],
    "floor": [("deepslate_tiles", 5), ("cracked_deepslate_tiles", 1.2), ("cobbled_deepslate", 1.1),
              ("deepslate_bricks", 0.9)],
    "aisle": [("polished_tuff", 5), ("tuff_bricks", 1.4), ("tuff", 0.8)],
    "rib": "polished_deepslate",
    "pier": [("deepslate_bricks", 5), ("polished_deepslate", 1.2), ("cracked_deepslate_bricks", 0.8)],
    "trim": "polished_deepslate",
    "band": "polished_tuff",
    "cap": "chiseled_tuff_bricks",
    "stair": "deepslate_brick",
    "stair_pale": "tuff_brick",
    "rubble": [("cobbled_deepslate", 4), ("tuff", 2.2), ("deepslate_bricks", 1.6), ("gravel", 1.2),
               ("cracked_deepslate_bricks", 1)],
    "moss": [("mossy_cobblestone", 3), ("moss_block", 1), ("mossy_stone_bricks", 1.4)],
    "timber": "dark_oak",
    "bars": "iron_bars",
    "seal": "deepslate_bricks",
    "courses": {},
}


def stair(mat, facing, top=False, shape=None):
    s = "%s_stairs[facing=%s,half=%s" % (mat, facing, "top" if top else "bottom")
    return s + (",shape=%s]" % shape if shape else "]")


def slab(mat, top=False):
    return "%s_slab[type=%s]" % (mat, "top" if top else "bottom")


# ------------------------------------------------------------------------------------------------ volumes
def hall(r, x1, z1, x2, z2, spring, rise, axis="z", y0=1, pointed=False, ribs=(), rib_depth=1):
    """The air of a vaulted hall: straight walls to `spring`, a barrel (or pointed) vault `rise` high over it.
    `axis` is the way the vault runs. On the planes named in `ribs` (coordinates along the axis) the profile is
    `rib_depth` smaller: that is a transverse arch on its wall piers, cut from the same rock."""
    X, Y, Z = r.X, r.Y, r.Z
    u, v = (X, Z) if axis == "z" else (Z, X)             # u across the vault, v along it
    u1, u2 = (x1, x2) if axis == "z" else (z1, z2)
    v1, v2 = (z1, z2) if axis == "z" else (x1, x2)
    mid = (u1 + u2) / 2.0
    half = (u2 - u1 + 1) / 2.0
    shrink = np.zeros(X.shape)
    for p in ribs:
        shrink = np.where(v == p, rib_depth, shrink)
    hw = half - shrink
    t = np.clip((Y - spring) / (rise - shrink * 0.6), 0, 1)
    if pointed:
        prof = hw * (1 - t ** 1.7)
    else:
        prof = hw * np.sqrt(np.clip(1 - t * t, 0, 1))
    wide = np.where(Y <= spring, hw, prof)
    return (v >= v1) & (v <= v2) & (Y >= y0) & (Y <= spring + rise) & (np.abs(u - mid) < wide)


def arch_opening(r, face, a1, a2, b, depth, spring, y0=1):
    """An arched opening through a wall. `face` "x": the wall runs along z, opening from x = b for `depth` cells
    (negative: towards smaller x); a1..a2 is its width along the wall. A round head springs at `spring`."""
    X, Y, Z = r.X, r.Y, r.Z
    along, through = (Z, X) if face == "x" else (X, Z)
    lo, hi = (b, b + depth - 1) if depth > 0 else (b + depth + 1, b)
    mid = (a1 + a2) / 2.0
    half = (a2 - a1 + 1) / 2.0
    head = half * np.sqrt(np.clip(1 - ((Y - spring) / max(half, 1.0)) ** 2, 0, 1))
    wide = np.where(Y <= spring, half, head)
    top = spring + int(math.ceil(half)) - (1 if half <= 1.6 else 0)
    return (through >= lo) & (through <= hi) & (Y >= y0) & (Y <= top) & (np.abs(along - mid) < wide)


def dome(r, cx, cz, radius, spring, rise, y0=1):
    X, Y, Z = r.X, r.Y, r.Z
    d = np.hypot(X - cx, Z - cz)
    t = np.clip((Y - spring) / float(rise), 0, 1)
    rr = np.where(Y <= spring, radius, radius * np.sqrt(np.clip(1 - t * t, 0, 1)))
    return (Y >= y0) & (Y <= spring + rise) & (d < rr)


# ------------------------------------------------------------------------------------------------ dressing the shell
def dado(r, theme, wall, y1=1, y2=2):
    """The dark foot of the walls."""
    m = wall & (r.Y >= y1) & (r.Y <= y2)
    r.sub[m] = core.pick(r.w, theme["dado"], r.noise(3.0, 21))[m]


def band(r, wall, y, block):
    m = wall & (r.Y == y)
    r.sub[m] = r.w.id(W.norm(block))


def paint(r, mask, pairs, scale=3.0, seed=31):
    """Another mix on cells that are already masonry (an aisle in a floor, ribs in a vault)."""
    r.sub[mask] = core.pick(r.w, pairs, r.noise(scale, seed))[mask] if isinstance(pairs, list) \
        else r.w.id(W.norm(pairs))


def damp(r, theme, floor, wall, spots, seed=41):
    """Moss and wet where water stands: soft patches round the given (x, z, radius) spots, on the floor and the
    first two courses of the wall."""
    n = r.noise(2.6, seed)
    reach = np.zeros(r.X.shape, bool)
    for (x, z, rad) in spots:
        reach |= np.hypot(r.X - x, r.Z - z) + (n - 0.5) * 3.0 < rad
    m = reach & (floor | (wall & (r.Y <= 2))) & (n > 0.34)
    r.sub[m] = core.pick(r.w, theme["moss"], r.noise(2.0, seed + 1))[m]
    return m


def soften(r, mask, mat):
    """Upside-down stairs in the upper corners of openings (within `mask`): the pixel arch reads as a curve."""
    ys, zs, xs = np.nonzero(mask & r.air)
    for y, z, x in zip(ys.tolist(), zs.tolist(), xs.tolist()):
        ly = y - r.D
        if r.is_air(x, ly + 1, z) or not r.inside(x, ly + 1, z):
            continue
        sides = [d for d in ("north", "south", "west", "east")
                 if not r.is_air(x + VEC[d][0], ly, z + VEC[d][1]) and r.inside(x + VEC[d][0], ly, z + VEC[d][1])]
        if len(sides) == 1 and r.is_air(x - VEC[sides[0]][0], ly, z - VEC[sides[0]][1]) \
                and r.is_air(x, ly - 1, z):
            r.set(x, ly, z, stair(mat, sides[0], top=True))


def frame(r, theme, sides=None):
    """The dressed stone of a door: jambs and a lintel with its keystone round the mouth and the gate's niche."""
    c, S, h = r.c, r.S, core.DOOR_HALF
    for side in (sides or r.doors):
        for plane in (0, 1):
            for a in range(c - h - 1, c + h + 2):
                for y in range(1, core.DOOR_H + 2):
                    if abs(a - c) <= h and y <= core.DOOR_H:
                        continue
                    x, z = {"MINZ": (a, plane), "MAXZ": (a, S - 1 - plane), "MINX": (plane, a),
                            "MAXX": (S - 1 - plane, a)}[side]
                    block = theme["trim"]
                    if y == core.DOOR_H + 1 and a == c:
                        block = theme["cap"]
                    r.set(x, y, z, block)


# ------------------------------------------------------------------------------------------------ set pieces
def column(r, x, z, y1, y2, theme, base=True, cap=True, shaft=None):
    """A free pier one block thick: a wall-block shaft reads slender, a full block heavy."""
    shaft = shaft or theme["rib"]
    for y in range(y1, y2 + 1):
        r.set(x, y, z, shaft)
    if base:
        r.set(x, y1, z, theme["trim"])
    if cap:
        r.set(x, y2, z, theme["cap"])


def pier(r, x, z, y1, y2, theme):
    for y in range(y1, y2 + 1):
        r.set(x, y, z, "polished_deepslate" if y in (y1, y2) else
              ("deepslate_bricks" if core.hash01(x, y, z, r.seed) > 0.16 else "cracked_deepslate_bricks"))


def bars(r, x1, y1, z1, x2, y2, z2, gap=None, block="iron_bars", only_air=False):
    """A grille. `gap`: cells left open (a door), as a (x1, y1, z1, x2, y2, z2) box. `only_air`: bars only where
    there is air, so a grille fills an arched opening and leaves the arch's stone alone (see `bars_air`)."""
    for y in range(y1, y2 + 1):
        for z in range(min(z1, z2), max(z1, z2) + 1):
            for x in range(min(x1, x2), max(x1, x2) + 1):
                if gap and gap[0] <= x <= gap[3] and gap[1] <= y <= gap[4] and gap[2] <= z <= gap[5]:
                    continue
                if only_air and not r.is_air(x, y, z):
                    continue
                r.set(x, y, z, block)


def bars_air(r, x1, y1, z1, x2, y2, z2, gap=None, block="iron_bars"):
    """A grille that fills an opening and nothing else: what a barred arch wants."""
    bars(r, x1, y1, z1, x2, y2, z2, gap, block, only_air=True)


def steps(r, x, y, z, facing, n, mat, width=1, fill=None):
    """A flight of n steps climbing towards `facing`, `width` cells wide to the right of the climb."""
    dx, dz = VEC[facing]
    rx, rz = VEC[RIGHT[facing]]
    for i in range(n):
        for k in range(width):
            px, pz = x + dx * i + rx * k, z + dz * i + rz * k
            r.set(px, y + i, pz, stair(mat, facing))
            for yy in range(y, y + i):
                r.set(px, yy, pz, fill or (mat + "s"))


def heap(r, cx, cz, radius, peak, theme, y0=1, seed=0, lean=(0.0, 0.0)):
    """A heap of fallen masonry: a rough cone, taller towards `lean`, in the theme's rubble."""
    for z in range(int(cz - radius - 1), int(cz + radius + 2)):
        for x in range(int(cx - radius - 1), int(cx + radius + 2)):
            d = math.hypot(x - cx - lean[0] * 0.5, z - cz - lean[1] * 0.5)
            n = core.hash01(x, 7, z, r.seed + seed)
            n2 = core.hash01(x // 2, 9, z // 2, r.seed + seed)
            h = peak * (1 - d / radius) + (n - 0.5) * 1.6 + (n2 - 0.5) * 1.2
            for y in range(y0, y0 + int(math.floor(h)) if h > 0 else y0):
                if r.is_air(x, y, z):
                    pick = core.hash01(x, y, z, r.seed + seed + 3)
                    tot = sum(wt for _, wt in theme["rubble"])
                    acc = 0.0
                    for name, wt in theme["rubble"]:
                        acc += wt / tot
                        if pick < acc:
                            r.set(x, y, z, name)
                            break
            top = y0 + (int(math.floor(h)) if h > 0 else 0)
            frac = h - math.floor(h) if h > 0 else h + 0.6
            if frac > 0.45 and r.is_air(x, top, z) and not r.is_air(x, top - 1, z) and d < radius + 0.6:
                r.set(x, top, z, slab("cobbled_deepslate" if n > 0.5 else "tuff"))


def chain(r, x, y_top, z, length):
    for i in range(length):
        r.set(x, y_top - i, z, "chain[axis=y]")


def grate(r, x1, z1, x2, z2, y=0, pit=2, water=False):
    """A drain in the floor: iron trapdoors over a shallow pit."""
    for z in range(z1, z2 + 1):
        for x in range(x1, x2 + 1):
            for d in range(1, pit + 1):
                if r.inside(x, y - d, z):
                    r.clear(x, y - d, z)
            if water and r.inside(x, y - pit, z):
                r.set(x, y - pit, z, "water")
            r.set(x, y, z, "iron_trapdoor[facing=north,half=top,open=false]")
