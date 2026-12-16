"""Floor 3's own kit: the Throne of Ashes.

The old court itself, sunk to the island's root. It burnt and went on burning. What the kit builds is a palace and
what the fire did to it:

  the palace   black court masonry (polished blackstone brick on a polished plinth, chiselled bands, what is left
               of the gilding), chequered floors, flat coffered ceilings on square piers with flared capitals,
               daises, door frames with a gold keystone
  the fire     ash (drifts of pale powder, a film of it on every floor), scorch up the walls from where it burnt
               hottest, slag where the gilding ran, roofs that fell and the void behind every breach

A room is written like a Floor 1 room: carve air (`coffered`, `void`, `breach_roof` are volumes of this floor),
then `shell(r)` instead of `r.line(theme)`: it lines the room, lays the chequer, paints the coffers' beams and
turns the lining of every void pocket black. Set pieces and lamps after that; ash last (`ash`, `ash_film` leave
pads, the loot anchor, marks, door mouths and the cells props stand in free).

Light is never a block that burns: ember bowls, sconces, chandeliers and floor seams are props with a light block.
"""
import math

import numpy as np
from scipy import ndimage

import core
import kit
from core import W
from kit import stair, slab, VEC, RIGHT, LEFT, OPP

F3 = {
    "name": "throne",
    "wall": [("polished_blackstone_bricks", 7), ("cracked_polished_blackstone_bricks", 1.3), ("blackstone", 0.9),
             ("polished_blackstone", 0.6), ("gilded_blackstone", 0.12)],
    "dado": [("polished_blackstone", 6), ("blackstone", 0.8)],
    "vault": [("polished_blackstone", 4), ("smooth_basalt", 2.2), ("blackstone", 1.0)],
    "floor": [("smooth_basalt", 5), ("polished_blackstone", 2.2), ("blackstone", 0.9), ("basalt", 0.5)],
    "floor_a": [("polished_blackstone", 6), ("blackstone", 0.9), ("polished_blackstone_bricks", 0.6)],
    "floor_b": [("smooth_basalt", 6), ("basalt", 0.5), ("cobbled_deepslate", 0.5)],
    "aisle": [("polished_deepslate", 5), ("deepslate_tiles", 1.5), ("cracked_deepslate_tiles", 0.8)],
    "rib": "polished_blackstone",
    "beam": [("polished_blackstone", 5), ("polished_blackstone_bricks", 1.2), ("blackstone", 0.6)],
    "coffer": "polished_basalt[axis=y]",
    "boss": "gilded_blackstone",
    "pier": [("polished_blackstone_bricks", 6), ("cracked_polished_blackstone_bricks", 1.2), ("blackstone", 0.5)],
    "trim": "polished_blackstone",
    "band": "chiseled_polished_blackstone",
    "cap": "raw_gold_block",
    "gilt": "gilded_blackstone",
    "stair": "polished_blackstone",
    "stair_brick": "polished_blackstone_brick",
    "rubble": [("blackstone", 4), ("cobbled_deepslate", 1.4), ("basalt", 1.4), ("smooth_basalt", 1.2),
               ("coal_block", 1.1), ("polished_blackstone_bricks", 1.2), ("gilded_blackstone", 0.25)],
    "char": [("coal_block", 4), ("blackstone", 1.6), ("basalt", 0.8)],
    "sear": [("cracked_polished_blackstone_bricks", 3), ("blackstone", 2.4), ("cobbled_deepslate", 1.0),
             ("polished_blackstone_bricks", 0.8)],
    "ash": [("light_gray_concrete_powder", 5), ("gray_concrete_powder", 0.7)],
    "ash_film": [("light_gray_carpet", 6), ("gray_carpet", 0.8)],
    "void": "black_concrete",
    "seal": "polished_blackstone_bricks",
    "door": "dgn3_door",
    "gate": "dgn3_gate",
    "courses": {1: "polished_blackstone"},
}
SIX = ndimage.generate_binary_structure(3, 1)


def room(rid, size, height, depth=2, cls="MEDIUM", title=None, seed=0):
    r = core.Room(rid, size, height, depth=depth, cls=cls, title=title, floor=3, seed=seed)
    r.backing = "blackstone"
    return r


def _st(r):
    if not hasattr(r, "f3"):
        r.f3 = {"void": np.zeros(r.air.shape, bool), "beam": np.zeros(r.air.shape, bool),
                "coffer": np.zeros(r.air.shape, bool), "boss": np.zeros(r.air.shape, bool), "free": set()}
    return r.f3


# ------------------------------------------------------------------------------------------------ volumes
def coffered(r, x1, z1, x2, z2, top, y0=1, pitch=4, ox=None, oz=None, deep=1):
    """The air of a flat-roofed hall with a coffered ceiling: a box to `top`, and over it the coffers, `deep` high,
    between beams every `pitch` cells (beam lines at ox + k * pitch and oz + k * pitch; by default set so that
    the grid sits in the middle of the box). Carves it, and remembers beams and panels for `shell`."""
    s = _st(r)
    ox = x1 + ((x2 - x1) % pitch) // 2 if ox is None else ox
    oz = z1 + ((z2 - z1) % pitch) // 2 if oz is None else oz
    X, Y, Z = r.X, r.Y, r.Z
    foot = (X >= x1) & (X <= x2) & (Z >= z1) & (Z <= z2)
    onbeam = (((X - ox) % pitch) == 0) | (((Z - oz) % pitch) == 0)
    m = foot & (Y >= y0) & (Y <= top)
    m |= foot & ~onbeam & (Y > top) & (Y <= top + deep)
    r.carve(m)
    s["beam"] |= foot & onbeam & (Y == top + 1)
    s["coffer"] |= foot & ~onbeam & (Y == top + deep + 1)
    mid = (((X - ox) % pitch) == pitch // 2) & (((Z - oz) % pitch) == pitch // 2)
    s["boss"] |= foot & mid & (Y == top + deep + 1)
    return m


def blob(r, cx, cy, cz, rx, ry, rz, seed=0, rough=0.35):
    """A rough ellipsoid: the shape of a breach."""
    n = r.noise(2.2, 60 + seed)
    d = np.sqrt(((r.X - cx) / float(rx)) ** 2 + ((r.Y - cy) / float(ry)) ** 2 + ((r.Z - cz) / float(rz)) ** 2)
    return d + (n - 0.5) * 2 * rough < 1.0


def void(r, mask):
    """Air that is the void: a closed pocket behind a breach. Its lining turns black in `shell`; keep lamps away
    from it. Kept one cell inside the template so that the hull stays closed."""
    S = r.S
    m = mask & (r.X >= 1) & (r.X <= S - 2) & (r.Z >= 1) & (r.Z <= S - 2) & (r.Y <= r.H - 2) & (r.Y >= -r.D + 1)
    r.carve(m)
    _st(r)["void"] |= m
    return m


def breach_roof(r, cx, cz, rad, ceil_y, seed=0, thick=2, spread=3, rz=None):
    """The roof fell here: a ragged hole through a ceiling whose underside is at `ceil_y`, and the void over it (a
    black pocket up to the template's top, wider than the hole so that its sides stay out of sight). Returns the
    hole's plan as a [z][x] mask: what lies under it is where the roof came down."""
    n = r.noise(2.4, 70 + seed)[0]
    X, Z = r.X[0], r.Z[0]
    rz = rz or rad
    d = np.sqrt(((X - cx) / float(rad)) ** 2 + ((Z - cz) / float(rz)) ** 2) + (n - 0.5) * 0.7
    hole = d < 1.0
    wide = ndimage.binary_dilation(hole, iterations=spread)
    throat = hole[None] & (r.Y >= ceil_y - 1) & (r.Y < ceil_y + thick)
    r.carve(throat & (r.X >= 1) & (r.X <= r.S - 2) & (r.Z >= 1) & (r.Z <= r.S - 2))
    void(r, wide[None] & (r.Y >= ceil_y + thick))
    return hole


def breach_wall(r, side, a, y, half, high, depth=4, seed=0):
    """The wall is gone here and the void stands in it. `side`: the wall's own side ("north" = towards -z), `a`
    the breach's middle along the wall, `y` its middle height; the wall's inner face is found from the room's
    air. Call it after the room's air is carved."""
    dx, dz = VEC[side]
    S = r.S
    # the wall's face: the last air cell walking outward from the room's middle line at (a, y)
    x, z = (a, r.c) if dz else (r.c, a)
    px, pz = (a, None) if dz else (None, a)
    face = None
    for i in range(S):
        cx_, cz_ = (a, r.c + dz * i) if dz else (r.c + dx * i, a)
        if not (0 <= cx_ < S and 0 <= cz_ < S):
            break
        if r.air[y + r.D, cz_, cx_]:
            face = (cx_, cz_)
    if face is None:
        return None
    fx, fz = face
    if dz:
        hole = blob(r, a, y, fz + dz, half, high / 2.0, 1.6, seed) & ((r.Z - fz) * dz >= 0) & ((r.Z - fz) * dz <= 2)
        pocket = (np.abs(r.X - a) <= half + 3) & (r.Y >= y - high / 2.0 - 3) & (r.Y <= y + high / 2.0 + 4) \
            & ((r.Z - fz) * dz >= 3) & ((r.Z - fz) * dz <= 2 + depth)
    else:
        hole = blob(r, fx + dx, y, a, 1.6, high / 2.0, half, seed) & ((r.X - fx) * dx >= 0) & ((r.X - fx) * dx <= 2)
        pocket = (np.abs(r.Z - a) <= half + 3) & (r.Y >= y - high / 2.0 - 3) & (r.Y <= y + high / 2.0 + 4) \
            & ((r.X - fx) * dx >= 3) & ((r.X - fx) * dx <= 2 + depth)
    inside = (r.X >= 1) & (r.X <= S - 2) & (r.Z >= 1) & (r.Z <= S - 2)
    r.carve(hole & inside & (r.Y >= 2))
    void(r, pocket & (r.Y >= 1))
    return face


# ------------------------------------------------------------------------------------------------ the shell
def shell(r, theme=F3, chequer=2, bosses=True):
    """Lines the room (floor, wall, ceil as `r.line`), then: the chequered floor, the coffers' beams, panels and
    gilt bosses, and black on every cell that lines a void pocket."""
    s = _st(r)
    floor, wall, ceil = r.line(theme)
    if chequer:
        a = ((r.X // chequer + r.Z // chequer) % 2) == 0
        worn = r.noise(2.6, 5) > 0.83
        kit.paint(r, floor & a & ~worn, theme["floor_a"], 3.0, 6)
        kit.paint(r, floor & ~a & ~worn, theme["floor_b"], 3.0, 7)
    lined = floor | wall | ceil
    kit.paint(r, lined & s["beam"], theme["beam"], 3.0, 8)
    kit.paint(r, lined & s["coffer"], theme["coffer"])
    if bosses:
        kit.paint(r, lined & s["boss"], theme["boss"])
    if s["void"].any():
        black = ndimage.binary_dilation(s["void"], structure=SIX) & ~r.air & lined
        r.sub[black] = r.w.id(W.norm(theme["void"]))
    return floor, wall, ceil


def frame(r, theme=F3, sides=None):
    """A court door: polished jambs on a plinth, a chiselled lintel with gilt ends and the gold keystone, round the
    mouth and the gate's niche (planes 0 and 1)."""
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
                    if y == core.DOOR_H + 1:
                        block = theme["band"]
                        if a == c:
                            block = theme["cap"]
                        elif abs(a - c) == h + 1:
                            block = theme["gilt"]
                    r.set(x, y, z, block)


def band(r, wall, y, block=None):
    kit.band(r, wall, y, block or F3["band"])


def pilasters(r, wall, xs=(), zs=(), y1=1, y2=99):
    """Flat piers in a wall: its cells on the given lines, polished, between a plinth and a chiselled head."""
    m = wall & (np.isin(r.X, xs) | np.isin(r.Z, zs)) & (r.Y >= y1) & (r.Y <= y2)
    r.sub[m] = r.w.id(W.norm(F3["trim"]))
    return m


# ------------------------------------------------------------------------------------------------ set pieces
def pier(r, x, z, y1, y2, w=2, cap=True, gilt=True, broken=None, theme=F3, band=False):
    """A square court pier, w by w from its north-west corner (x, z): a polished plinth, a chiselled course, a
    brick shaft, a gilt necking and a flared capital of upturned stairs under the beam. `broken`: it stands only
    that many cells high, with a ragged head."""
    top = y2 if broken is None else min(y2, y1 + broken - 1)
    for yy in range(y1, top + 1):
        for dz in range(w):
            for dx in range(w):
                if yy == y1:
                    b = theme["trim"]
                elif band and yy == y1 + 1 and top - y1 >= 4:
                    b = theme["band"]
                elif broken is None and yy == y2:
                    b = theme["trim"]
                elif broken is None and yy == y2 - 1 and gilt and top - y1 >= 4:
                    b = theme["gilt"]
                else:
                    h = core.hash01(x + dx, yy, z + dz, r.seed + 3)
                    b = "cracked_polished_blackstone_bricks" if h < 0.17 else \
                        ("blackstone" if h < 0.24 else "polished_blackstone_bricks")
                if broken is not None and yy == top and core.hash01(x + dx, 3, z + dz, r.seed) < 0.5:
                    b = slab("blackstone") if core.hash01(x + dx, 4, z + dz, r.seed) < 0.6 else None
                if b:
                    r.set(x + dx, yy, z + dz, b)
    if cap and broken is None:
        for k in range(w):
            for (px, pz, f) in ((x + k, z - 1, "south"), (x + k, z + w, "north"), (x - 1, z + k, "east"),
                                (x + w, z + k, "west")):
                if r.is_air(px, y2, pz):
                    r.set(px, y2, pz, stair(theme["stair"], f, top=True))


def beam(r, x1, z1, x2, z2, y, theme=F3, block=None):
    """An architrave from pier to pier: polished stone with a chiselled block every fourth cell."""
    n = 0
    for z in range(min(z1, z2), max(z1, z2) + 1):
        for x in range(min(x1, x2), max(x1, x2) + 1):
            r.set(x, y, z, block or (theme["band"] if n % 4 == 2 else theme["trim"]))
            n += 1


def dais(r, x1, z1, x2, z2, y=1, tiers=2, open=("north", "south", "west", "east"), top=None, edge=None,
         theme=F3):
    """A stepped platform: `tiers` steps of polished stone, stairs on the sides named in `open` (the others stand
    against a wall and do not step back). Its top is at y + tiers - 1 (feet at y + tiers)."""
    for k in range(tiers):
        a = x1 + (k if "west" in open else 0)
        b = x2 - (k if "east" in open else 0)
        c = z1 + (k if "north" in open else 0)
        d = z2 - (k if "south" in open else 0)
        for z in range(c, d + 1):
            for x in range(a, b + 1):
                last = k == tiers - 1
                r.set(x, y + k, z, (top or theme["trim"]) if last else theme["trim"])
        for x in range(a, b + 1):
            if "north" in open:
                r.set(x, y + k, c, stair(theme["stair"], "south"))
            if "south" in open:
                r.set(x, y + k, d, stair(theme["stair"], "north"))
        for z in range(c, d + 1):
            if "west" in open:
                r.set(a, y + k, z, stair(theme["stair"], "east"))
            if "east" in open:
                r.set(b, y + k, z, stair(theme["stair"], "west"))
        if k == tiers - 1 and edge:
            for z in range(c + 1, d):
                for x in range(a + 1, b):
                    if x in (a + 1, b - 1) or z in (c + 1, d - 1):
                        r.set(x, y + k, z, edge)
    return y + tiers


def steps(r, x, y, z, facing, n, width=1, mat=None, fill=None):
    kit.steps(r, x, y, z, facing, n, mat or F3["stair"], width=width, fill=fill or "polished_blackstone_bricks")


def heap(r, cx, cz, radius, peak, y0=1, seed=0, lean=(0.0, 0.0), theme=F3, mask=None, climb=3):
    """Fallen masonry: a rough cone of the floor's rubble with broken slabs on its flanks. `mask` ([z][x]): only
    there (the plan of the roof that fell)."""
    slabs = ("blackstone", "cobbled_deepslate", "polished_blackstone_brick", "blackstone")
    tot = sum(wt for _, wt in theme["rubble"])
    reserved = _taken(r)
    for z in range(int(cz - radius - 1), int(cz + radius + 2)):
        for x in range(int(cx - radius - 1), int(cx + radius + 2)):
            if not (1 <= x < r.S - 1 and 1 <= z < r.S - 1):
                continue
            if mask is not None and not mask[z, x]:
                continue
            if (x, z) in reserved:
                continue
            d = math.hypot(x - cx - lean[0] * 0.5, z - cz - lean[1] * 0.5)
            n = core.hash01(x, 7, z, r.seed + seed)
            n2 = core.hash01(x // 2, 9, z // 2, r.seed + seed)
            h = peak * (1 - d / radius) + (n - 0.5) * 1.5 + (n2 - 0.5) * 1.2
            base = y0
            while base < r.H - 2 and not r.is_air(x, base, z):
                base += 1
            if base > y0 + climb:
                continue
            full = int(math.floor(h)) if h > 0 else 0
            for y in range(base, base + full):
                if r.is_air(x, y, z):
                    pick = core.hash01(x, y, z, r.seed + seed + 3) * tot
                    acc = 0.0
                    for name, wt in theme["rubble"]:
                        acc += wt
                        if pick < acc:
                            r.set(x, y, z, name)
                            break
            top = base + full
            frac = h - math.floor(h) if h > 0 else h + 0.55
            if frac > 0.45 and r.is_air(x, top, z) and not r.is_air(x, top - 1, z) and d < radius + 0.6:
                r.set(x, top, z, slab(slabs[int(n * 3.99)]))


# ------------------------------------------------------------------------------------------------ the fire's work
def scorch(r, mask, cx, cz, rad, top=8, y0=1, seed=0):
    """Where it burnt hottest: masonry in `mask` (walls, floor, ceiling as `shell` returns them) charred black at
    the seat of the fire, cracked and spalled round it, higher than it is wide (flames climb)."""
    n = r.noise(2.4, 80 + seed)
    t = np.hypot(r.X - cx, r.Z - cz) / float(rad) + np.clip(r.Y - y0, 0, None) / float(top) * 0.75 + (n - 0.5) * 0.7
    keepers = np.isin(r.sub, [r.w.id(W.norm(b)) for b in (F3["void"], F3["cap"], "air")])
    char = mask & (t < 0.5) & ~keepers
    sear = mask & (t >= 0.5) & (t < 0.95) & ~keepers & (n > 0.3)
    r.sub[char] = core.pick(r.w, F3["char"], r.noise(2.0, 81 + seed))[char]
    r.sub[sear] = core.pick(r.w, F3["sear"], r.noise(2.0, 82 + seed))[sear]
    return char | sear


def slag(r, x, z, y1, y2, seed=0, pool=None):
    """Where the gilding ran: a streak of blackened gold down the wall cells (x, y1..y2, z), thicker at its foot,
    and (pool = (x, z)) a puddle of it frozen on the floor in front."""
    for y in range(y1, y2 + 1):
        if not r.is_air(x, y, z) and r.name(x, y, z) not in ("void", "black_concrete") \
                and core.hash01(x, y, z, r.seed + seed) > 0.16:
            r.set(x, y, z, F3["gilt"])
    if pool:
        px, pz = pool
        if not r.is_air(px, 0, pz):
            r.set(px, 0, pz, "raw_gold_block")
        for (ax, az) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            if not r.is_air(px + ax, 0, pz + az) and r.is_air(px + ax, 1, pz + az) \
                    and core.hash01(px + ax, 2, pz + az, r.seed + seed) > 0.4:
                r.set(px + ax, 0, pz + az, F3["gilt"])


def free(r, *cells):
    """Cells (x, z) that heaps and ash must leave free: where a prop will stand, a way that must stay open."""
    _st(r)["free"].update((int(x), int(z)) for x, z in cells)


def _taken(r):
    """Cells (x, z) ash must leave free: pads, loot, marks, door mouths and their approach, props."""
    out = set(_st(r)["free"])
    for p in r.pads:
        out.add((p[0], p[1]))
    if r.loot:
        out.add((r.loot[0], r.loot[1]))
    for vals in r.marks.values():
        for v in vals:
            at = v["at"] if isinstance(v, dict) else v
            if len(at) >= 3:
                out.add((int(at[0]), int(at[2])))
    c, S, h = r.c, r.S, core.DOOR_HALF
    for side in r.doors:
        for a in range(c - h, c + h + 1):
            for p in range(0, 4):
                out.add({"MINZ": (a, p), "MAXZ": (a, S - 1 - p), "MINX": (p, a), "MAXX": (S - 1 - p, a)}[side])
    for e in r.props:
        out.add((int(math.floor(e["x"])), int(math.floor(e["z"]))))
    return out


def _ground(r, x, z, y0, climb=4):
    """The first free cell at or above y0 over (x, z) that has something to lie on, or None."""
    y = y0
    while y < r.H - 2 and not r.is_air(x, y, z):
        y += 1
        if y > y0 + climb:
            return None
    if not r.is_air(x, y, z) or r.is_air(x, y - 1, z) or r.name(x, y, z) == "light":
        return None
    below = r.name(x, y - 1, z)
    if below in ("chain", "iron_bars", "barrier", "light") or "carpet" in below or "slab" in below \
            or "stairs" in below or "wall" in below:
        return None
    return y


def ash(r, cx, cz, rad, peak=1.4, seed=0, y0=1, lean=(0.0, 0.0), climb=4):
    """An ash drift: pale powder heaped to `peak`, thinning to a film at its edge. Lies on whatever is there (the
    floor, a step, a heap). Call it after pads, loot, marks and props are set: it leaves their cells free."""
    taken = _taken(r)
    for z in range(int(cz - rad - 2), int(cz + rad + 3)):
        for x in range(int(cx - rad - 2), int(cx + rad + 3)):
            if not (1 <= x < r.S - 1 and 1 <= z < r.S - 1) or (x, z) in taken:
                continue
            d = math.hypot(x - cx - lean[0] * 0.5, z - cz - lean[1] * 0.5)
            n = core.hash01(x, 11, z, r.seed + seed)
            n2 = core.hash01(x // 2, 13, z // 2, r.seed + seed)
            h = peak * (1 - d / rad) + (n - 0.5) * 0.7 + (n2 - 0.5) * 0.6
            if h < -0.45:
                continue
            y = _ground(r, x, z, y0, climb)
            if y is None:
                continue
            full = min(3, int(math.floor(h))) if h > 0 else 0
            for k in range(full):
                if r.is_air(x, y + k, z):
                    r.set(x, y + k, z, "gray_concrete_powder" if core.hash01(x, y + k, z, r.seed + seed) < 0.12
                          else "light_gray_concrete_powder")
            frac = h - full
            if r.is_air(x, y + full, z) and (frac > 0.3 or (h <= 0 and n > 0.45)):
                r.set(x, y + full, z, "gray_carpet" if n2 < 0.14 else "light_gray_carpet")


def ash_film(r, x1, z1, x2, z2, share=0.4, seed=0, y0=1, climb=0):
    """Ash to the ankles: a broken film of it over a stretch of floor, in soft patches."""
    taken = _taken(r)
    n = r.noise(2.8, 90 + seed)[0]
    for z in range(max(1, z1), min(r.S - 2, z2) + 1):
        for x in range(max(1, x1), min(r.S - 2, x2) + 1):
            if (x, z) in taken or n[z, x] > share:
                continue
            y = _ground(r, x, z, y0, climb)
            if y is not None:
                r.set(x, y, z, "gray_carpet" if core.hash01(x, 17, z, r.seed + seed) < 0.12 else "light_gray_carpet")


def fallen_roof(r, cx, cz, rad, ceil_y, seed=0, peak=None, rz=None, lean=(0.0, 0.0), floor_y=1, climb=3):
    """A roof that came down, in one call: the breach and its void (before `shell`). Returns a function to call
    after `shell` that drops the heap under the hole."""
    hole = breach_roof(r, cx, cz, rad, ceil_y, seed=seed, rz=rz)
    reach = ndimage.binary_dilation(hole, iterations=2)

    def drop():
        heap(r, cx, cz, max(rad, rz or rad) + 1.5, peak or max(2.0, rad * 0.55), y0=floor_y, seed=seed, lean=lean,
             mask=reach, climb=climb)
    return drop


# ------------------------------------------------------------------------------------------------ light
def bowl(r, x, z, y=1, level=12, scale=1.25, yaw=0.0, dx=0.0, dz=0.0, **extra):
    """An ember bowl standing in cell (x, z)."""
    return r.lamp("dgn3_ember_bowl", x + 0.5 + dx, y, z + 0.5 + dz, yaw, level, scale, cell=(x, y, z), **extra)


def sconce(r, x, y, z, side, level=10, scale=1.2, dy=0.2, **extra):
    return r.on_wall("dgn3_lamp_wall", x, y, z, side, scale=scale, level=level, dy=dy, **extra)


def chandelier(r, x, z, drop=2, level=14, scale=2.0, y=1):
    return r.pendant("dgn3_chandelier", x, z, drop=drop, scale=scale, level=level, y=y)


def seam(r, x, z, yaw=0.0, scale=2.0, level=7, y=1, dx=0.0, dz=0.0, **extra):
    """A crack in the floor with the ember still in it."""
    return r.lamp("dgn3_ember_seam", x + 0.5 + dx, y, z + 0.5 + dz, yaw, level, scale, cell=(x, y, z), **extra)
