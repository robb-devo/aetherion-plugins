"""Frostbound's kit: the theme of Floor 2 and what the cold did to it, as functions.

The garrison's keep at the island's underside. Fortress masonry, grey and exact: stone brick on andesite, pale
diorite ribs and bands, deepslate only in the footings. Tall and narrow: pointed vaults, lancets, blind arcades.
Then the cold, which is what every helper below the theme is for:

  frost      rime on wall courses and vaults (near a breach, high in a vault, round a window)
  sheathe    ice grown over masonry where water ran; blue ice at its heart
  icefall    a frozen fall of water standing against a wall
  pool       a packed-ice floor over a frozen pool
  drift      snow in a heap under a breach, graded in layers so it can be walked (the check's step rule)
  slope      snow poured over a ledge into a pit: one walkable slope from the pit's floor to the ledge
  breach     a hole broken out of the wall or the vault: behind it the white of the open sky (a closed, lit
             pocket of pale blocks, so the hull holds)
  lancet     a narrow window frozen over: a recess with ice for its glass, cold daylight in it
  pointed, arcade   pointed openings and rows of them
  cross      a pointed cross vault (two pointed tunnels through each other)
  fang, fringe      great icicles as ice blocks with a prop for the point; rows of icicle props
  frame      the dressed stone of a Floor 2 door, ice under its lintel
  pier, parapet, ribs, ridge   piers, breast walls, the vault's arches and its ridge rib in pale stone
  rock       natural rock in place of masonry (a rift, a cave), ice in its seams
  top, on_snow      where a prop stands on a drift, and standing it there
  fill_traps        fills the ledges of a ragged pit the check would call traps
  new        a room of this floor (core.Room with floor=2 and ice as its backing stone)

Light it hard. The game's block light is white only from level 13 up and tallow-yellow below 10, so Frostbound's
cold needs strong lamps and many: lanterns and frost braziers at 14 and 15, lancets with the day in them (15),
the breaches' own light. A room whose walkable floor has a mean under 10 reads warm, whatever it is built of.

Rules of the dungeons hold here too: lamps and furniture are props (dungeon_props_f2.py, names dgn2_*); no ice
that melts (packed and blue ice only), no powder snow, no dripstone. Snow layers melt beside a strong light in
the game: the run world must not let blocks fade (see the note at `drift`).
"""
import math

import numpy as np
from scipy import ndimage

import core
import kit
from core import W
from kit import LEFT, OPP, RIGHT, VEC, slab, stair

F2 = {
    "name": "frostbound",
    # the mixes are bands of one patchy noise, the rare ends first and last: ice sits at the low end of the walls'
    # and the vaults' bands, so every lined wall carries islands of ice with a rim of frozen stone round them
    "wall": [("packed_ice", 1.5), ("clay", 0.7), ("andesite", 1.3), ("stone_bricks", 6),
             ("cracked_stone_bricks", 1.0), ("polished_andesite", 0.9)],
    "dado": [("deepslate_bricks", 5), ("cobbled_deepslate", 1.3), ("polished_deepslate", 1.0)],
    "vault": [("packed_ice", 1.1), ("calcite", 1.5), ("andesite", 1.4), ("stone_bricks", 5),
              ("polished_andesite", 0.9)],
    "floor": [("polished_andesite", 4), ("andesite", 1.7), ("stone_bricks", 1.5), ("cracked_stone_bricks", 0.8),
              ("cobblestone", 0.6)],
    "aisle": [("smooth_stone", 5), ("polished_andesite", 1.5), ("andesite", 0.6)],
    "rib": "polished_diorite",
    "pier": [("stone_bricks", 5), ("polished_andesite", 1.4), ("cracked_stone_bricks", 0.8)],
    "trim": "polished_andesite",
    "band": "polished_diorite",
    "cap": "chiseled_stone_bricks",
    "stair": "stone_brick",
    "stair_pale": "polished_diorite",
    "rubble": [("cobblestone", 4), ("andesite", 2.2), ("stone_bricks", 1.6), ("gravel", 0.9),
               ("cracked_stone_bricks", 1), ("snow_block", 1.6)],
    "moss": [("calcite", 3), ("diorite", 2), ("snow_block", 1)],      # kit.damp's patches: here they are frost
    "rime": [("calcite", 4), ("diorite", 2.4), ("snow_block", 2.2), ("polished_diorite", 0.8)],
    "ice": [("packed_ice", 5), ("blue_ice", 1.4)],
    "rock": [("stone", 4), ("andesite", 2.4), ("cobblestone", 1.0), ("deepslate", 1.4), ("tuff", 0.6)],
    "sky": [("white_concrete", 5), ("snow_block", 1.6), ("light_blue_stained_glass", 0.0)],
    "timber": "spruce",
    "bars": "iron_bars",
    "seal": "packed_ice",
    "courses": {},
}
T = F2
SIDE = {"north": "MINZ", "east": "MAXX", "south": "MAXZ", "west": "MINX"}


def new(rid, size, height, depth=2, cls="SMALL", title=None):
    """A room of Floor 2. What a late cut lays bare is ice."""
    r = core.Room(rid, size, height, depth=depth, cls=cls, title=title, floor=2)
    r.backing = "packed_ice"
    return r


def _ids(r, names):
    return [r.w.id(W.norm(n)) for n in names]


def _masonry(r):
    """Cells that hold a block (not air, not unlined rock)."""
    return (r.sub != 0) & ~r.air


def _reach(r, spots, seed, wobble=3.0, scale=2.6):
    """A soft-edged union of balls: spots are (x, y, z, radius) or (x, y, z, radius, tall) with `tall` stretching
    the ball upward and downward."""
    n = r.noise(scale, seed)
    m = np.zeros(r.X.shape, bool)
    for s in spots:
        x, y, z, rad = s[:4]
        tall = s[4] if len(s) > 4 else 1.0
        d = np.sqrt((r.X - x) ** 2 + ((r.Y - y) / tall) ** 2 + (r.Z - z) ** 2)
        m |= d + (n - 0.5) * wobble < rad
    return m


# ------------------------------------------------------------------------------------------------ volumes
def pointed(r, face, a1, a2, b, depth, spring, rise, y0=1):
    """A pointed opening through a wall (kit.arch_opening's kin). `face` "x": the wall runs along z, the opening
    from x = b for `depth` cells (negative: towards smaller x); a1..a2 its width along the wall. Straight jambs
    to `spring`, two arcs meeting `rise` above it."""
    X, Y, Z = r.X, r.Y, r.Z
    along, through = (Z, X) if face == "x" else (X, Z)
    lo, hi = (b, b + depth - 1) if depth > 0 else (b + depth + 1, b)
    mid = (a1 + a2) / 2.0
    half = (a2 - a1 + 1) / 2.0
    t = np.clip((Y - spring) / float(rise), 0, 1)
    wide = np.where(Y <= spring, half, half * (1 - t ** 1.6))
    return (through >= lo) & (through <= hi) & (Y >= y0) & (Y <= spring + rise) & (np.abs(along - mid) < wide)


def arcade(r, face, starts, width, b, depth, spring, rise, y0=1):
    """A row of pointed openings of one width, each from one of `starts` along the wall."""
    m = np.zeros(r.X.shape, bool)
    for a in starts:
        m |= pointed(r, face, a, a + width - 1, b, depth, spring, rise, y0)
    return m


def cross(r, x1, z1, x2, z2, spring, rise, y0=1):
    """A pointed cross vault over a rectangle: two pointed tunnels through each other."""
    return (kit.hall(r, x1, z1, x2, z2, spring, rise, axis="z", y0=y0, pointed=True)
            | kit.hall(r, x1, z1, x2, z2, spring, rise, axis="x", y0=y0, pointed=True))


# ------------------------------------------------------------------------------------------------ the cold on stone
def frost(r, mask, spots=None, amount=0.55, seed=51, snow=True):
    """Rime on masonry: the cells of `mask` (walls, a vault) turn to the theme's pale stone in soft patches, all
    of them or, with spots (x, y, z, radius[, tall]), those the cold reaches. Ledges under air get snow."""
    m = mask & _masonry(r) & (r.noise(2.4, seed) < amount)
    if spots is not None:
        m &= _reach(r, spots, seed + 1)
    pairs = T["rime"] if snow else [p for p in T["rime"] if p[0] != "snow_block"]
    r.sub[m] = core.pick(r.w, pairs, r.noise(1.8, seed + 2))[m]
    return m


def sheathe(r, mask, spots, seed=61, heart=0.55):
    """Ice grown over masonry where water ran: the cells of `mask` the spots reach become packed ice, and blue
    ice where the ice is thickest (within `heart` of a spot's radius)."""
    m = mask & _masonry(r) & _reach(r, spots, seed, wobble=2.2)
    r.sub[m] = r.w.id(W.norm("packed_ice"))
    inner = mask & _masonry(r) & _reach(r, [tuple(s[:3]) + (s[3] * heart,) + tuple(s[4:]) for s in spots], seed,
                                        wobble=1.4)
    r.sub[inner] = r.w.id(W.norm("blue_ice"))
    return m


def icefall(r, x, z, side, top, bottom=1, half=1, seed=0, foot=True):
    """A frozen fall of water standing in the air against the `side` wall of the cell column (x, z), from `top`
    down to `bottom`: the middle strand its whole height, the strands beside it shorter, a foot that spreads on
    the floor. The wall behind should be sheathed (see `sheathe`). Blocks, so it stops a player: keep it out of
    walking lines."""
    ax, az = VEC[LEFT[side]]
    ox, oz = VEC[OPP[side]]
    for k in range(-half, half + 1):
        h = core.hash01(x + k * 3, 5, z - k * 5, r.seed + seed)
        lo = bottom if (k == 0 or h > 0.35) else bottom + 1 + int(h * 6)
        hi = top - (0 if k == 0 else int(h * 3))
        for y in range(lo, hi + 1):
            px, pz = x + ax * k, z + az * k
            if r.is_air(px, y, pz):
                r.set(px, y, pz, "blue_ice" if (k == 0 and core.hash01(px, y, pz, r.seed + seed + 1) < 0.6)
                      else "packed_ice")
    if foot:
        for k in range(-half - 1, half + 2):
            h = core.hash01(x + k * 7, 9, z + k * 3, r.seed + seed + 2)
            px, pz = x + ax * k + ox, z + az * k + oz
            if abs(k) <= half and h > 0.3 and r.is_air(px, bottom, pz):
                r.set(px, bottom, pz, "packed_ice")
                if k == 0 and h > 0.6 and r.is_air(px, bottom + 1, pz):
                    r.set(px, bottom + 1, pz, "packed_ice")


def pool(r, cx, cz, rx, rz=None, y=0, seed=71, blue=0.5):
    """A frozen pool: the floor row `y` inside a soft-edged oval becomes packed ice, its middle blue ice. Packed
    ice is slippery in the game: a pool is a hazard to fight on, so keep pads off its middle."""
    rz = rz or rx
    n = r.noise(2.2, seed)
    d = np.sqrt(((r.X - cx) / rx) ** 2 + ((r.Z - cz) / rz) ** 2) + (n - 0.5) * 0.5
    up = np.zeros_like(r.air)
    up[:-1] = r.air[1:]
    m = (r.Y == y) & _masonry(r) & up & (d < 1.0)
    r.sub[m] = r.w.id(W.norm("packed_ice"))
    r.sub[m & (d < blue)] = r.w.id(W.norm("blue_ice"))
    return m


def drift(r, cx, cz, radius, peak, y0=1, seed=0, lean=(0.0, 0.0), power=1.25, keep_out=None):
    """A drift of snow: a soft cone of snow blocks topped with snow layers, so its slope is steps of an eighth
    and the check's walk rule (step up one) holds anywhere on it. Higher towards `lean` (a wall it lies
    against). Only fills air; `keep_out`: a function (x, z) -> True where no snow may lie (a door's way).
    Returns {(x, z): height of the snow's top above y0} for standing props on it.

    Snow layers melt in the game at block light 12 and more: the run's world must cancel BlockFadeEvent (or run
    with randomTickSpeed 0), or the drifts shrink round the lamps."""
    tops = {}
    hs = {}
    for z in range(int(cz - radius - 2), int(cz + radius + 3)):
        for x in range(int(cx - radius - 2), int(cx + radius + 3)):
            if keep_out and keep_out(x, z):
                continue
            d = math.hypot(x - cx - lean[0] * radius * 0.35, z - cz - lean[1] * radius * 0.35)
            if d >= radius:
                continue
            n = core.hash01(x // 2, 3, z // 2, r.seed + seed) * 0.5 + core.hash01(x, 4, z, r.seed + seed) * 0.25
            h = peak * (1 - (d / radius) ** power) + (n - 0.4) * 0.5 * min(1.0, peak / 2.0)
            if h > 0.07:
                hs[(x, z)] = h
    for _ in range(8):                                   # no step higher than seven eighths between neighbours
        for (x, z), h in list(hs.items()):                   # (a wall beside the snow is no neighbour)
            lows = [hs.get((x + dx, z + dz), 0.0) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))
                    if (x + dx, z + dz) in hs or r.is_air(x + dx, y0, z + dz)]
            if lows and h - min(lows) > 0.875:
                hs[(x, z)] = min(lows) + 0.875
    for (x, z), h in hs.items():
        if not r.is_air(x, y0, z) or r.is_air(x, y0 - 1, z):
            continue
        full = int(math.floor(h))
        layers = int(round((h - full) * 8))
        if layers == 8:
            full, layers = full + 1, 0
        y = y0
        for y in range(y0, y0 + full):
            if not r.is_air(x, y, z):
                break
            r.set(x, y, z, "snow_block")
        else:
            y = y0 + full
            if layers and r.is_air(x, y, z):
                r.set(x, y, z, "snow[layers=%d]" % layers)
            tops[(x, z)] = full + layers / 8.0
    return tops


def slope(r, cx, cz, top, radius, drop, seed=0, power=1.0, keep_out=None):
    """Snow poured over an edge and down: a cone whose surface (feet level) is `top` at (cx, cz) and `drop`
    lower at `radius`; every free column under that surface is filled from its own ground up, so the snow lies
    on a ledge and in the pit below it as one slope. Graded in layers like `drift`: it can be walked up and
    down (it is the way back out of a pit). Returns {(x, z): the snow's top}."""
    def ground(x, z, s):
        y = int(math.floor(s)) + 1
        if not r.is_air(x, y, z):
            return None
        while y > -r.D and r.is_air(x, y - 1, z):
            y -= 1
        return y if y > -r.D else None

    surf, base = {}, {}
    for z in range(int(cz - radius - 1), int(cz + radius + 2)):
        for x in range(int(cx - radius - 1), int(cx + radius + 2)):
            if not r.inside(x, 0, z) or (keep_out and keep_out(x, z)):
                continue
            d = math.hypot(x - cx, z - cz)
            if d >= radius:
                continue
            n = core.hash01(x // 2, 3, z // 2, r.seed + seed) * 0.5 + core.hash01(x, 4, z, r.seed + seed) * 0.25
            s = top - drop * (d / radius) ** power + (n - 0.4) * 0.5
            g = ground(x, z, s)
            if g is not None and s - g > 0.07:
                surf[(x, z)], base[(x, z)] = s, g
    for _ in range(12):
        for (x, z), s in list(surf.items()):
            lows = []
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                k = (x + dx, z + dz)
                if k in surf:
                    lows.append(surf[k])
                else:
                    g = ground(k[0], k[1], s)
                    if g is not None:
                        lows.append(float(g))
            if lows and s - min(lows) > 0.875:
                surf[(x, z)] = max(base[(x, z)], min(lows) + 0.875)
    tops = {}
    for (x, z), s in surf.items():
        g = base[(x, z)]
        if s - g <= 0.07:
            continue
        full = int(math.floor(s - g))
        layers = int(round((s - g - full) * 8))
        if layers == 8:
            full, layers = full + 1, 0
        for y in range(g, g + full):
            r.set(x, y, z, "snow_block")
        if layers and r.is_air(x, g + full, z):
            r.set(x, g + full, z, "snow[layers=%d]" % layers)
        tops[(x, z)] = g + full + layers / 8.0
    return tops


def dust(r, cells, seed=0):
    """A skin of snow (one or two layers) on single floor cells: (x, z) or (x, y, z)."""
    for c in cells:
        x, y, z = (c[0], 1, c[1]) if len(c) == 2 else c
        if r.is_air(x, y, z) and not r.is_air(x, y - 1, z):
            r.set(x, y, z, "snow[layers=%d]" % (1 + int(core.hash01(x, y, z, r.seed + seed) * 2)))


def breach(r, cx, cy, cz, rad=(2.4, 2.0, 2.4), out=(1, 0, 0), light=14, seed=0, deep=2.0, rim=True):
    """A hole broken out of the masonry at (cx, cy, cz), a point ON the wall or the vault, opening towards `out`
    (a rough direction, e.g. (1, 0, 0) east, (1, 1, 0) up through the east haunch). Behind the ragged hole lies a
    closed pocket whose far side is the white of the open sky, lit from inside: daylight without a way out. The
    hull stays whole: every side of the pocket is written (pale stone, ice, sky), nothing is left to the void.
    Call it after `line`. The hole can be climbed into only if the floor reaches it: keep it above head height
    or put an icefall or bars in it."""
    S, H, D = r.S, r.H, r.D
    on = math.sqrt(sum(v * v for v in out)) or 1.0
    ox, oy, oz = (v / on for v in out)
    n = r.noise(1.9, 90 + seed)
    dx, dy, dz = r.X - cx, r.Y - cy, r.Z - cz
    along = dx * ox + dy * oy + dz * oz                        # how far out of the room
    # across the hole: the part of the offset that is not along `out`
    px, py, pz = dx - along * ox, dy - along * oy, dz - along * oz
    ax = np.sqrt((px / rad[0]) ** 2 + (py / rad[1]) ** 2 + (pz / rad[2]) ** 2)
    margin = (r.X >= 1) & (r.X <= S - 2) & (r.Z >= 1) & (r.Z <= S - 2) & (r.Y >= -D + 1) & (r.Y <= H - 2)
    hole = (ax + (n - 0.5) * 0.7 < 1.0) & (along > -1.2) & (along < deep + 0.2) & ~r.air & margin
    widen = (ax + (n - 0.5) * 0.5 < 1.25) & (along > 0.6) & (along < deep + 0.2) & ~r.air & margin
    cut = hole | widen
    if not cut.any():
        return cut
    was_air = r.air.copy()
    r.sub[cut] = 0
    r.air |= cut
    r.keep |= cut
    shell = ndimage.binary_dilation(cut, structure=core.NEIGH) & ~r.air
    raw = shell & (r.sub == 0)
    sky = raw & (along > deep * 0.55)
    side = raw & ~sky
    r.sub[sky] = core.pick(r.w, T["sky"], r.noise(2.0, 91 + seed))[sky]
    r.sub[side] = core.pick(r.w, [("packed_ice", 3), ("snow_block", 2.4), ("calcite", 1.4)],
                            r.noise(1.6, 92 + seed))[side]
    r.keep |= raw
    if rim:                                                    # the broken edge: cracked stone, ice in the joints
        edge = shell & ~raw & ndimage.binary_dilation(cut & ~widen | hole, structure=core.NEIGH)
        e1 = edge & (n < 0.42)
        e2 = edge & (n > 0.72)
        r.sub[e1] = r.w.id(W.norm("cracked_stone_bricks"))
        r.sub[e2] = r.w.id(W.norm("packed_ice"))
    if light:
        ys, zs, xs = np.nonzero(cut & (along > deep * 0.45))
        if len(ys):
            order = np.argsort(-along[ys, zs, xs])
            placed = 0
            for i in order.tolist()[::max(1, len(order) // 3)]:
                r.glow(int(xs[i]), int(ys[i]) - D, int(zs[i]), light)
                placed += 1
                if placed >= 3:
                    break
    return cut


def lancet(r, x, y, z, side, height=4, width=1, light=9):
    """A narrow window frozen over, in the `side` wall of the air cell (x, y, z): a recess one cell deep,
    `width` (1 or 3) wide and `height` high from y, ice for its glass, a sill and a pointed head. With `light`
    the cold day stands in it (a plain light block in the recess). Call it after `line`."""
    ox, oz = VEC[side]
    ax, az = VEC[LEFT[side]]
    half = width // 2
    wx, wz = x + ox, z + oz
    cells = []
    for k in range(-half, half + 1):
        for yy in range(y, y + height - (1 if (k and width > 1) else 0)):
            cells.append((wx + ax * k, yy, wz + az * k))
    for (px, py, pz) in cells:
        if not (0 <= px + ox <= r.S - 1 and 0 <= pz + oz <= r.S - 1) or px in (0, r.S - 1) or pz in (0, r.S - 1):
            raise ValueError("%s: a lancet at %s has no room for its glass" % (r.id, (x, y, z)))
        r.clear(px, py, pz)
    for (px, py, pz) in cells:
        r.set(px + ox, py, pz + oz, "blue_ice" if core.hash01(px, py, pz, r.seed) < 0.3 else "packed_ice")
        for (qx, qy, qz) in ((px + ax, py, pz + az), (px - ax, py, pz - az), (px, py + 1, pz), (px, py - 1, pz)):
            if (qx, qy, qz) not in cells and r.inside(qx, qy, qz) and r.name(qx, qy, qz) == "air" \
                    and not r.air[qy + r.D, qz, qx]:
                r.set(qx, qy, qz, T["trim"])
    if width > 1:                                              # the head: the shoulders lean in to a point
        top = y + height - 1
        r.set(wx + ax * half, top, wz + az * half, stair("stone_brick", LEFT[side], top=True))
        r.set(wx - ax * half, top, wz - az * half, stair("stone_brick", RIGHT[side], top=True))
        for (px, pz) in ((wx + ax * half, wz + az * half), (wx - ax * half, wz - az * half)):
            r.set(px + ox, top, pz + oz, "packed_ice")
    r.set(wx, y - 1, wz, T["band"]) if not r.is_air(wx, y - 1, wz) else None
    if light:
        r.glow(wx, y + height // 2, wz, light)
    return cells


# ------------------------------------------------------------------------------------------------ ice that hangs
def fang(r, x, z, length=2, y=1, scale=1.0, yaw=None):
    """A great icicle from the roof over (x, z): `length` blocks of ice and a prop for its point."""
    top = r.roof(x, z, y)
    for i in range(length):
        r.set(x, top - 1 - i, z, "packed_ice" if i < length - 1 or length == 1 else "blue_ice")
    yaw = core.hash01(x, 2, z, r.seed) * 360.0 if yaw is None else yaw
    return r.hang("dgn2_icicle_big", x + 0.5, top - length, z + 0.5, yaw=yaw, scale=scale)


def fringe(r, cells, y=1, scale=1.0, seed=0, name="dgn2_icicles", along=None):
    """Icicle props under the roof over each (x, z) of `cells`. `along` "x" or "z": the way the row runs (the
    fringe is long across the model's x); without it each turns as it likes."""
    out = []
    for (x, z) in cells:
        h = core.hash01(x, 6, z, r.seed + seed)
        yaw = {"x": 0.0, "z": 90.0}.get(along, h * 360.0) + (180.0 if h > 0.5 else 0.0)
        top = r.roof(x, z, y)
        out.append(r.hang(name, x + 0.5, top, z + 0.5, yaw=yaw, scale=scale * (0.85 + h * 0.4)))
    return out


# ------------------------------------------------------------------------------------------------ set pieces
def frame(r, theme=None, sides=None, ice=True):
    """The dressed stone of a Floor 2 door: andesite jambs on a deepslate plinth, a lintel of stone brick with
    the keep's chiselled keystone, in the mouth's plane and the gate's. With `ice` a fringe of icicles hangs
    under the lintel on the room's side (one prop a door)."""
    theme = theme or T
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
                    if y == 1:
                        block = "polished_deepslate"
                    elif y == core.DOOR_H + 1:
                        block = theme["cap"] if a == c else ("stone_bricks" if abs(a - c) <= h else theme["trim"])
                    r.set(x, y, z, block)
        if ice:                                                # in the gate's plane, a little to the room's side
            cx, cz, yaw = {"MINZ": (c + 0.5, 1.8, 0.0), "MAXZ": (c + 0.5, S - 1.8, 0.0), "MINX": (1.8, c + 0.5, 90.0),
                           "MAXX": (S - 1.8, c + 0.5, 90.0)}[side]
            r.hang("dgn2_icicles_wide", cx, core.DOOR_H + 1, cz, yaw=yaw, scale=5.0 / 3.0)


def pier(r, x, z, y1, y2, theme=None):
    """A wall pier or a free one, one block thick: a deepslate plinth, stone brick, an andesite cap."""
    for y in range(y1, y2 + 1):
        r.set(x, y, z, "polished_deepslate" if y == y1 else "polished_andesite" if y == y2 else
              ("stone_bricks" if core.hash01(x, y, z, r.seed) > 0.18 else "cracked_stone_bricks"))


def parapet(r, cells, y, block="stone_brick_wall", merlon=2, cap=None):
    """A breast wall along a list of (x, z): wall blocks, every `merlon`-th cell a full block one higher."""
    for i, (x, z) in enumerate(cells):
        if merlon and i % merlon == 0:
            r.set(x, y, z, "stone_bricks")
            r.set(x, y + 1, z, cap or slab("stone_brick"))
        else:
            r.set(x, y, z, block)


def ribs(r, wall, ceil, planes, axis="z", y1=1, block=None):
    """The transverse arches of a vault in their own pale stone (the planes named in kit.hall's `ribs`)."""
    v = r.Z if axis == "z" else r.X
    m = np.isin(v, tuple(planes)) & (ceil | wall) & (r.Y >= y1)
    kit.paint(r, m, block or T["rib"])
    return m


def ridge(r, ceil, axis="z", at=None, block=None):
    """The ridge rib along the crown of a pointed vault: the ceiling cells on the middle line."""
    u = r.X if axis == "z" else r.Z
    m = ceil & (u == (r.c if at is None else at))
    kit.paint(r, m, block or T["rib"])
    return m


def rock(r, mask, seed=81, ice=0.12):
    """Natural rock in place of masonry (a chasm's sides, a cave the keep broke into), ice in its seams."""
    m = mask & _masonry(r)
    r.sub[m] = core.pick(r.w, T["rock"], r.noise(3.2, seed))[m]
    veins = m & (r.noise(1.7, seed + 1) < ice)
    r.sub[veins] = r.w.id(W.norm("packed_ice"))
    return m


def top(r, x, z, y=1):
    """Feet level of the first free cell over (x, y, z): where a prop stands on a drift (snow layers counted)."""
    while not r.is_air(x, y, z) and y < r.H - 1:
        y += 1
    below = r.name(x, y - 1, z)
    if below == "snow":
        st = r.w.palette[int(r.sub[y - 1 + r.D, z, x])]
        return y - 1 + int(st.split("layers=")[1].split("]")[0].split(",")[0]) / 8.0
    return float(y)


def on_snow(r, name, x, z, y=1, sink=0.1, **kw):
    """A prop standing on (a little sunk in) whatever lies in the cell column (x, z): a drift, a step."""
    kw.setdefault("inset", True)
    return r.stand(name, x, z, y=top(r, x, z, y) - sink, **kw)


def fill_traps(r, block="stone", rounds=8):
    """Ledges in a ragged pit that the check calls traps (one can drop onto them and neither climb back nor walk
    on): filled a cell at a time until none is left. Call it last, before `finish`."""
    import check
    D, S, c = r.D, r.S, r.c
    door_feet = {"MINZ": (D + 1, 0, c), "MAXZ": (D + 1, S - 1, c), "MINX": (D + 1, c, 0), "MAXX": (D + 1, c, S - 1)}
    done = 0
    for _ in range(rounds):
        names = check.names_of(r)
        names[(r.sub == 0) & ~r.air] = "rock"
        feet, passable = check.walk_graph(names)
        starts = [door_feet[s] for s in r.doors][:1]
        trap = check.reach(feet, passable, starts) & ~check.reach(feet, passable, starts, reverse=True)
        if not trap.any():
            break
        ys, zs, xs = np.nonzero(trap)
        for y, z, x in zip(ys.tolist(), zs.tolist(), xs.tolist()):
            r.set(x, y - D, z, block)
            done += 1
    return done
