"""The Flat: bare sand at the level of the sea, south-east of the harbour. Old Clanger lives here.

An old fish weir (a curved fence of stakes) closes the seaward side, so the place is a ring without looking
like one; tide pools with sea pickles lie towards the rim. The middle stays empty: that is where the harbour bell
lies until it gets up and walks.

Outside the weir lies the wreck that gives the place its story: a cog driven ashore in a storm, her stern on the
sand, her bow down in the shallows, heeled over so her deck faces the Flat; the snapped top of her mast lies on
the beach with its yard and the torn, striped sail. Sea stacks stand off the point.
"""
import math

import layout as L
from build import Canvas, Mix, mix_set, stair, slab, disc
from noise import hash01, value

CX, CZ = L.FLAT
Y = L.FLAT_Y                      # the sand; feet stand one above
ARENA_R = 13
WEIR_R = 15.2

# The wreck (see _shipwreck). Keel along x, the stern on the beach, the bow out in the shallows.
WRECK_XS, WRECK_XB = 89, 116
WRECK_Z = 101.5                    # the keel line
WRECK_YK = (61.2, 57.0)            # keel bottom at the stern and at the bow: she lies bow down
WRECK_LIST = math.radians(24)      # heeled over to port (north), so her deck faces the Flat
WRECK_BEAM = 5.3                   # half the beam amidships
WRECK_DEPTH = 7.2                  # keel to deck amidships
WRECK_K = (WRECK_XB - WRECK_XS) / 22.0     # her size against the first, smaller wreck (holes and breaks scale)
# sea stacks and boulders: (x, z, radius, top y)
STACKS = [(104, 88, 3.2, 66), (101, 93, 1.6, 63), (108, 96, 1.8, 64), (94, 83, 1.7, 65), (99, 108, 1.5, 64)]

POOLS = [(-8, 5, 2.3, 1.7), (-4, 10, 1.9, 1.5), (6, 9, 2.5, 1.9), (10, -5, 1.7, 1.5), (-11, -1, 1.6, 2.0),
         (10, 3, 1.6, 1.4)]


def _weir_side(x, z):
    """True for the directions the weir closes: east, south and south-west (the land lies north and west)."""
    ang = math.degrees(math.atan2(z - CZ, x - CX)) % 360
    return ang <= 205 or ang >= 322


def prepare(t):
    import sites
    sites.clear_disc(t, CX, CZ, WEIR_R + 3)
    sites.clear_box(t, 84, 80, 116, 112, 1)
    for (x, z) in disc(CX, CZ, WEIR_R + 1.5):
        zi, xi = z - L.Z0, x - L.X0
        if t.land[zi, xi]:
            t.H[zi, xi] = Y


def build(w, t):
    c = Canvas(w, 0, 0, 0)
    _sand(c, t)
    _pools(c, t)
    _weir(c, t)
    _shipwreck(c, t)
    _spars(c, t)
    _stacks(c, t)
    _flotsam(c, t)
    c.mark("clanger", CX, Y + 1, CZ)
    c.mark("arena", CX, Y + 1, CZ, radius=ARENA_R)
    c.mark("arena_gate_west", CX - 12, Y + 1, CZ - 7)
    c.mark("arena_gate_north", CX + 2, Y + 1, CZ - 13)


def _sand(c, t):
    """Sand, with a margin of wet clay round the tide pools where the water stood (round 4: grey patches strewn at
    random across the Flat read as noise; a rim follows the pools, as the water leaves it)."""
    for (x, z) in disc(CX, CZ, WEIR_R + 1.5):
        if not t.is_land(x, z) or t.h(x, z) != Y:
            continue
        near = min((((x - CX - dx) / (rx + 1.4)) ** 2 + ((z - CZ - dz) / (rz + 1.4)) ** 2)
                   for (dx, dz, rx, rz) in POOLS)
        r = hash01(x, 1, z, 1203)
        if near <= 1.0 and r < 0.7:
            c.set(x, Y, z, "clay" if r < 0.5 else "gravel")
        else:
            c.set(x, Y, z, "sand")


def _pools(c, t):
    for i, (dx, dz, rx, rz) in enumerate(POOLS):
        px, pz = CX + dx, CZ + dz
        cells = []
        for x in range(px - 4, px + 5):
            for z in range(pz - 4, pz + 5):
                d = ((x - px) / rx) ** 2 + ((z - pz) / rz) ** 2
                if d <= 1.0 + (hash01(x, 2 + i, z, 1205) - 0.5) * 0.5 and t.is_land(x, z) and t.h(x, z) == Y:
                    cells.append((x, z))
        for (x, z) in cells:
            c.set(x, Y - 1, z, "gravel" if hash01(x, 3, z, 1207) < 0.4 else "sand")
            c.set(x, Y, z, "water")
        for (x, z) in cells:
            r = hash01(x, 4, z, 1209)
            if r < 0.16:
                c.set(x, Y, z, "sea_pickle[pickles=%d,waterlogged=true]" % (1 + int(r * 25) % 3))
            elif r < 0.30:
                c.set(x, Y, z, "seagrass")
        c.mark("pool_%d" % (i + 1), px, Y + 1, pz)


def _weir(c, t):
    """Stakes on an arc; wattle between most of them, a few gaps where the sea broke through."""
    last = None
    n = int(2 * math.pi * WEIR_R)
    for k in range(n):
        a = 2 * math.pi * k / n
        x = int(round(CX + WEIR_R * math.cos(a)))
        z = int(round(CZ + WEIR_R * math.sin(a)))
        if (x, z) == last or not _weir_side(x, z) or not t.inb(x, z):
            continue
        if last is not None and x != last[0] and z != last[1] and abs(x - last[0]) + abs(z - last[1]) == 2:
            _stake(c, t, x, last[1])                     # close the corner, so the line has no slits
        last = (x, z)
        _stake(c, t, x, z)


def _stake(c, t, x, z):
    base = t.h(x, z) + 1                                 # in the shallows the stake stands on the sea bed
    gap = value(x, z, 4.0, 1211) > 0.83
    top = Y + 2 if not gap else Y
    tall = hash01(x, 5, z, 1213) < 0.28
    for yy in range(base, top + 1 + (1 if tall and not gap else 0)):
        c.set(x, yy, z, "spruce_fence" if yy > Y else "stripped_spruce_log[axis=y]")


def _wet(state, y):
    """Stairs, slabs, fences and trapdoors below the sea's surface hold water like the sea around them."""
    if y > L.SEA:
        return state
    base = state.split("[")[0]
    if not (base.endswith("_stairs") or base.endswith("_slab") or base.endswith("_fence") or base.endswith("_trapdoor")):
        return state
    if "[" in state:
        return state[:-1] + ",waterlogged=true]"
    return state + "[waterlogged=true]"


def _hull_dims(s):
    """Deck height above the keel, half the beam at the deck, and the height of the bottom at station s."""
    f = s / float(WRECK_XB - WRECK_XS)
    top = WRECK_DEPTH + 1.9 * max(0.0, (f - 0.62) / 0.38) ** 2 + 1.3 * max(0.0, (0.22 - f) / 0.22) ** 2
    if f < 0.28:
        beam = WRECK_BEAM * (0.74 + 0.26 * math.sin(math.pi / 2 * f / 0.28))
    elif f <= 0.6:
        beam = WRECK_BEAM
    else:
        beam = WRECK_BEAM * max(0.0, math.cos(math.pi / 2 * (f - 0.6) / 0.4)) ** 0.8
    bottom = 3.4 * max(0.0, (f - 0.8) / 0.2) ** 1.6
    return top, beam, bottom


def _shipwreck(c, t):
    """The cog: planked hull with ribs and a wale, an aftcastle over the stern, a small forecastle, a deck that broke
    in amidships, a hole in her side that shows the ribs, the mast standing as a stump, a rudder hanging off.

    Built in ship coordinates (s along the keel, u to starboard, v up) and turned into the world by the list; every
    block is tested at its centre. Below the sea's surface nothing is ever made air: where planks are missing, the
    sea (or the sand she lies in) stays, so no water is left with an open side."""
    length = WRECK_XB - WRECK_XS
    cs, sn = math.cos(WRECK_LIST), math.sin(WRECK_LIST)
    # tarred, sea-darkened planking with a pale deck and pale frames (round 4: in bleached oak all over she read as
    # a heap from the Flat; dark sides drawn round a light deck give her a ship's outline)
    hull = Mix([("spruce_planks", 4), ("dark_oak_planks", 2.4), ("stripped_spruce_wood", 0.7), ("oak_planks", 0.5)],
               scale=1.7, seed=1231)
    deck = Mix([("oak_planks", 4), ("birch_planks", 1.2), ("stripped_oak_wood", 0.8), ("spruce_planks", 0.6)],
               scale=1.5, seed=1233)
    out = {}

    def put(x, y, z, state):
        if state == "air" and y <= L.SEA:
            return
        out[(x, y, z)] = _wet(state, y)

    for x in range(WRECK_XS, WRECK_XB):
        s = x + 0.5 - WRECK_XS
        f = s / length
        yk = WRECK_YK[0] + (WRECK_YK[1] - WRECK_YK[0]) * f
        top, beam, bottom = _hull_dims(s)
        castle = 2.6 if f < 0.24 else (1.8 if f > 0.84 else 0.0)
        aft_front = f < 0.24 and s > 0.24 * length - 1.0
        fore_front = f > 0.84 and s < 0.84 * length + 1.0
        rib = int(s) % 3 == 0
        for z in range(int(WRECK_Z) - 16, int(WRECK_Z) + 10):
            dz = z + 0.5 - WRECK_Z
            for y in range(int(yk) - 2, int(yk + top + castle) + 6):
                dy = y + 0.5 - yk
                u = dz * cs + dy * sn
                v = -dz * sn + dy * cs
                if v < bottom - 0.6 or v > top + castle + 1.2:
                    continue
                hw = beam * (0.2 + 0.8 * min(1.0, max(0.0, (min(v, top) - bottom) / max(0.8 * top - bottom, 0.5))) ** 0.5)
                au = abs(u)
                if au > hw + 0.05:
                    continue
                side = au >= hw - 1.3
                floor = v <= bottom + 1.1
                n = hash01(x, y, z, 1235)
                if v <= top:
                    if s < 1.0:
                        # the transom; a stern window under the castle
                        if top - 3.2 <= v <= top - 1.8 and au < 1.3:
                            put(x, y, z, "air")
                        else:
                            put(x, y, z, hull.at(x, y, z))
                    elif side or floor:
                        sk = s / WRECK_K
                        broken = (12.5 <= sk <= 17.5 and 1.4 <= v <= 4.6 * WRECK_K and u < 0
                                  and ((sk - 15.0) / 2.6) ** 2 + ((v / WRECK_K - 3.0) / 1.7) ** 2
                                  < 1.0 + (n - 0.5) * 0.5)
                        if broken and not rib:
                            continue
                        if floor and au < 1.0:
                            put(x, y, z, "dark_oak_wood")                     # the keel
                        elif rib:
                            put(x, y, z, "stripped_oak_wood")                 # a frame (pale against the dark sides)
                        elif top - 2.1 <= v <= top - 1.2:
                            put(x, y, z, "dark_oak_wood")                     # the wale
                        else:
                            put(x, y, z, hull.at(x, y, z))
                    elif v >= top - 1.0:
                        sk = s / WRECK_K
                        hole = (8.5 <= sk <= 14.5 and ((sk - 11.5) / 3.0) ** 2 + (u / (2.6 * WRECK_K)) ** 2
                                < 1.0 + (n - 0.5) * 0.7)
                        if not hole:
                            put(x, y, z, deck.at(x, y, z))
                    elif 0 < f < 0.5 and v <= bottom + 2.2 and n < 0.06:
                        put(x, y, z, "barrel[facing=up]")                     # cargo in the flooded hold
                elif castle and v <= top + castle:
                    if side or s < 1.0:
                        put(x, y, z, hull.at(x, y, z) if v < top + castle - 0.6 else "dark_oak_fence")
                    elif aft_front or fore_front:
                        door = au < 0.8 and v <= top + 2.0 and aft_front
                        put(x, y, z, "air" if door else hull.at(x, y, z))
                    elif v >= top + castle - 1.0:
                        put(x, y, z, deck.at(x, y, z))
                    else:
                        put(x, y, z, "air")
                elif v <= top + 1.0 and side and n > 0.22:
                    put(x, y, z, "dark_oak_fence")                            # the bulwark rail, broken in places
    # the rudder hanging off the stern
    top_s, _b, _bt = _hull_dims(0.5)
    for k in range(0, int((top_s - 2.0) * 4)):
        v = k * 0.25
        y = int(WRECK_YK[0] + v * cs)
        z = int(WRECK_Z - v * sn)
        if t.is_land(WRECK_XS - 1, z) and y <= t.h(WRECK_XS - 1, z):
            continue
        put(WRECK_XS - 1, y, z, "stripped_oak_wood")
    # the mast: a stump that snapped a man's height above the deck
    sm = 0.47 * length
    xm = WRECK_XS + int(sm)
    yk_m = WRECK_YK[0] + (WRECK_YK[1] - WRECK_YK[0]) * sm / length
    top_m, _b, bottom_m = _hull_dims(sm)
    last = None
    for k in range(0, int((top_m + 4.5 - bottom_m) * 5)):
        v = bottom_m + 0.5 + k * 0.2
        cell = (xm, int(yk_m + v * cs), int(WRECK_Z - v * sn))
        if cell != last:
            put(cell[0], cell[1], cell[2], "stripped_spruce_log[axis=y]")
            last = cell
    put(last[0], last[1] + 1, last[2], "spruce_fence")
    put(last[0], last[1] + 2, last[2] - 1, "spruce_fence")
    for (x, y, z), state in out.items():
        c.set(x, y, z, state)
    c.mark("wreck", WRECK_XS + 1, Y + 1, int(WRECK_Z) - 6)


def _spars(c, t):
    """The snapped top of the mast on the beach, the yard across it, and the sail: striped cloth torn and heaped in
    folds on the sand between the yard and the water."""
    z = 91
    for x in range(89, 98):
        if t.is_land(x, z):
            c.set(x, Y + 1, z, "stripped_spruce_log[axis=x]")
        else:
            c.set(x, Y, z, "stripped_spruce_log[axis=x]")
    for x in range(90, 97):
        if t.is_land(x, 88):
            c.set(x, Y + 1, 88, "stripped_spruce_log[axis=x]")
    c.set(89, Y + 2, z, "spruce_fence")                      # the splintered end
    for x in range(89, 98):
        for zz in range(83, 88):
            if not t.is_land(x, zz) or t.h(x, zz) != Y or not c.is_air(x, Y + 1, zz):
                continue
            r = hash01(x, 7, zz, 1237)
            if r < 0.13:
                continue                                      # torn
            red = (zz // 2) % 2 == 0
            if r > 0.86:
                c.set(x, Y + 1, zz, "red_wool" if red else "white_wool")
            else:
                c.set(x, Y + 1, zz, "red_carpet" if red else "white_carpet")
    # cargo washed up at the tide line
    for (x, zz, state) in ((90, 98, "barrel[facing=up]"), (91, 97, "barrel[facing=east]"),
                           (88, 99, "barrel[facing=south]"), (87, 102, "barrel[facing=up]"),
                           (89, 100, "spruce_trapdoor[facing=north,half=bottom,open=false]"),
                           (92, 96, "spruce_trapdoor[facing=east,half=bottom,open=false]")):
        if t.is_land(x, zz) and c.is_air(x, Y + 1, zz):
            c.set(x, Y + 1, zz, state)


def _stacks(c, t):
    """Sea stacks off the point and a boulder on the shoulder of the sand: weathered stone, mossy at the foot."""
    rock = Mix([("andesite", 4), ("stone", 3), ("tuff", 2), ("cobblestone", 1.5)], scale=1.8, seed=1239)
    foot = Mix([("mossy_cobblestone", 3), ("andesite", 2), ("tuff", 1)], scale=1.5, seed=1241)
    for (sx, sz, r, top) in STACKS:
        ri = int(math.ceil(r)) + 1
        for x in range(sx - ri, sx + ri + 1):
            for z in range(sz - ri, sz + ri + 1):
                if not t.inb(x, z):
                    continue
                base = t.h(x, z) + 1
                for y in range(base, top + 1):
                    k = (y - base) / float(max(1, top - base))
                    rr = r * (1.0 - 0.55 * k) + (value(x, z, 1.7, 1245) - 0.5) * 1.6 + (hash01(x, y // 2, z, 1243) - 0.5) * 0.6
                    if (x - sx) ** 2 + (z - sz) ** 2 <= rr * rr:
                        mix_set(c, x, y, z, foot if y <= L.SEA + 1 else rock)


def _flotsam(c, t):
    rocks = ["mossy_cobblestone", "tuff", "andesite", "mossy_cobblestone", "cobblestone"]
    for (dx, dz, n) in ((-13, 8, 4), (4, 14, 5), (13, 9, 3), (-6, -13, 3)):
        x0, z0 = CX + dx, CZ + dz
        for k in range(n):
            x = x0 + int(hash01(x0, k, z0, 1215) * 3) - 1
            z = z0 + int(hash01(x0, k + 9, z0, 1217) * 3) - 1
            if not t.inb(x, z):
                continue
            y = max(t.h(x, z) + 1, Y)
            if c.name(x, y, z) in ("air", "water"):
                c.set(x, y, z, rocks[(k + x) % len(rocks)])
                if k == 0:
                    c.set(x, y + 1, z, rocks[(k + z) % len(rocks)])
    # driftwood, a stove-in barrel, kelp thrown up by the tide
    for (dx, dz, state) in ((-9, -8, "stripped_birch_log[axis=x]"), (-8, -8, "stripped_birch_log[axis=x]"),
                            (3, 11, "stripped_birch_log[axis=z]"), (-12, 4, "barrel[facing=east]"),
                            (8, 11, "dried_kelp_block"), (-3, -11, "dried_kelp_block"),
                            (12, 6, "composter[level=1]")):
        x, z = CX + dx, CZ + dz
        if t.is_land(x, z) and c.is_air(x, Y + 1, z) and c.name(x, Y, z) != "water":
            c.set(x, Y + 1, z, state)
