"""The Morning Bell: the summit where everyone arrives.

A small stone church, TheHyperboloid's Small Medieval Church (from its download, see library.py and BUILDS.md),
turned so that its tower and door face the Landing, with the great bell hanging in the belfry. Beside it the Landing
(a paved circle), a small bell on a frame that players ring themselves, and the Bell Steps down to the island.
Until 2026-11-30 a red timber belfry generated here stood in the church's place.

The Bell Steps (new 2026-11-30): three flights straight down the hill with a short landing between them,
stone-brick cheeks whose coping slopes down with each flight, a Harbour Lamp either side of the head (nothing
overhead: the arrival looks down them into the island), lamps beside the landings, and the hillside round them
uneven, in rock, moss and grass instead of grass terraces. (Before: one flight between cobblestone curbs.)
At their foot the way runs on level to the Spring Bridge, a stone arch over the outlet of the spring pond
(bridges.py; until 2026-11-30 a plank deck the ways laid themselves).
"""
import math

import layout as L
import bridges
from build import Canvas, Mix, mix_set, stair, bench, disc
from noise import hash01, value

G = L.BELL_Y                      # ground block of the summit
LX, LZ = L.BELL[0] + 8, L.BELL[1]         # centre of the Landing, at the head of the steps
CX0, CZ0 = LX - 25, LZ - 8                # the church's min corner (x -75..-56, z -58..-42), turned half round
CHURCH_ROT = 2
TX, TZ = LX - 12, LZ                      # centre of the church tower (the great bell hangs in it)
DOOR_X = LX - 5                           # in front of the porch, on the way to the Landing
STEP_TOP_X = -45                  # first stair of the Bell Steps
FLIGHTS, FLIGHT, LANDING = 3, 6, 2  # flights of six stairs, two-block landings between them
FOOT = 3                          # the paved foot where the trail begins
FOOT_Y = 82                       # the paved foot, and the way from it to the Spring Bridge
LAST = G - FOOT_Y - FLIGHT * (FLIGHTS - 1)     # stairs in the last flight (seven)
# the Spring Bridge over the outlet of the spring pond, north-east of the foot: a step up from the way onto its deck,
# its arch five wide over the three-wide brook and a strip of bank either side, and a stair down to the low ground
# north of the brook
SPRING = bridges.Arch("spring", "z", -16, (-57, -51), (-56, -52), deck=FOOT_Y + 1, water=79, channel=(-55, -53),
                      lamps=("a-", "b+"))

STONE = Mix([("cobblestone", 4), ("andesite", 3), ("stone_bricks", 2), ("mossy_cobblestone", 1.2),
             ("cracked_stone_bricks", 0.8)], scale=2.6, seed=301)
PAVE = Mix([("cobblestone", 3), ("andesite", 2.5), ("gravel", 1.2), ("stone_bricks", 1.5),
            ("mossy_cobblestone", 0.8)], scale=2.2, seed=307)
CHEEK = Mix([("stone_bricks", 5), ("mossy_stone_bricks", 1.6), ("cracked_stone_bricks", 1.0)], scale=2.0, seed=311)
TREAD = ["stone_brick", "stone_brick", "stone_brick", "mossy_stone_brick", "andesite", "stone_brick"]
ROCK = Mix([("stone", 4), ("andesite", 3), ("cobblestone", 1.2), ("mossy_cobblestone", 1.4), ("tuff", 1.0),
            ("moss_block", 1.4), ("grass_block", 3.5), ("coarse_dirt", 1.0)], scale=2.4, seed=317)


def route():
    """The Bell Steps from the head down: [(x, kind, y)], kind "stair" (the stair block's y), "landing" or "foot"
    (the paving block's y). A flight leaves a landing level with it; every stair is one block lower."""
    out = []
    x, y = STEP_TOP_X, G
    for f in range(FLIGHTS):
        for _ in range(FLIGHT if f < FLIGHTS - 1 else LAST):
            out.append((x, "stair", y))
            x += 1
            y -= 1
        for _ in range(LANDING if f < FLIGHTS - 1 else FOOT):
            out.append((x, "landing" if f < FLIGHTS - 1 else "foot", y))
            x += 1
    return out


def support(kind, y):
    """The terrain's top block under a cell of the steps."""
    return y - 1 if kind == "stair" else y


def prepare(t):
    import sites
    z0 = L.STEPS_Z
    # the spring pond comes no nearer the lower flights than three blocks: a rocky bank between it and their cheek,
    # instead of a wall that drops straight into the water
    for x in range(-31, -20):
        for z in (z0 - 4, z0 - 3):
            zi, xi = z - L.Z0, x - L.X0
            if t.stream[zi, xi]:
                t.stream[zi, xi] = False
                t.water[zi, xi] = -1
                t.H[zi, xi] = SPRING.water
    # the hill takes the steps' line: under them exactly, eased into the slope over five blocks either side
    for (x, kind, y) in route():
        lvl = support(kind, y)
        for z in range(z0 - 7, z0 + 8):
            if not t.inb(x, z):
                continue
            zi, xi = z - L.Z0, x - L.X0
            if t.stream[zi, xi] or not t.land[zi, xi]:
                continue                       # the spring and its brook north of the lower flights stay as they are
            d = abs(z - z0)
            if d <= 2:
                t.H[zi, xi] = lvl
            else:
                # eased towards the steps, with a block of unevenness either way so the contours wander
                k = (d - 2) / 6.0
                bump = (float(value(x, z, 3.5, 341)) - 0.5) * 2.6 * min(1.0, (d - 2) / 2.0)
                t.H[zi, xi] = int(round(lvl * (1 - k) + int(t.H[zi, xi]) * k + bump))
    for x in range(STEP_TOP_X - 5, STEP_TOP_X):
        for z in range(z0 - 3, z0 + 4):
            t.H[z - L.Z0, x - L.X0] = G
    # the church reaches further west than the knoll's flat top: level a terrace for it, eased into the slope
    sites.level_box(t, CX0 - 2, CZ0 - 2, DOOR_X + 1, CZ0 + 18, G, 4)
    sites.clear_disc(t, L.BELL[0] + 2, L.BELL[1], 14)
    sites.clear_box(t, CX0 - 3, CZ0 - 3, DOOR_X + 2, CZ0 + 19)
    last = route()[-1][0]
    sites.clear_box(t, STEP_TOP_X - 2, z0 - 9, last + 8, z0 + 9)
    _approach(t)
    bridges.prepare(t, SPRING)


def _approach(t):
    """The way from the foot to the Spring Bridge runs level with both; the ground beside it is eased down to the
    pond and the slope."""
    line = t.path_lines.get("bell_down") or [(-21.0, -50.0), (-16.0, -51.0)]
    for x in range(-26, -9):
        for z in range(-57, -43):
            zi, xi = z - L.Z0, x - L.X0
            if t.stream[zi, xi] or not t.land[zi, xi]:
                continue
            d = min(math.hypot(x + 0.5 - px, z + 0.5 - pz) for px, pz in line)
            if d <= 1.6:
                t.H[zi, xi] = FOOT_Y
                if t.path[zi, xi]:
                    t.path_level[zi, xi] = FOOT_Y
            elif d < 5.0:
                k = (d - 1.6) / 3.4
                t.H[zi, xi] = max(int(t.H[zi, xi]), int(round(FOOT_Y * (1 - k) + int(t.H[zi, xi]) * k)))


def build(w, t):
    c = Canvas(w, 0, 0, 0)
    _plaza(c, t)
    bell_at = _church(c)
    _ring_bell(c)
    _steps(c, t)
    bridges.build(c, t, SPRING)
    _yard(c, t)
    c.mark("arrival", LX, G + 1, LZ, yaw=-90)
    c.mark("bell_big", *bell_at)
    c.mark("oda", LX - 2, G + 1, LZ - 3, yaw=-45)
    # Tolly waits on the other side of the bell frame, turned to whoever wakes on the Landing
    c.mark("tolly", LX + 3, G + 1, LZ - 2, yaw=56)
    foot = route()[-1]
    c.mark("steps_top", STEP_TOP_X - 1, G + 1, L.STEPS_Z)
    c.mark("steps_foot", foot[0] - 1, foot[2] + 1, L.STEPS_Z)


def _plaza(c, t):
    # the Landing: a paved circle with a carved centre stone
    for (x, z) in disc(LX, LZ, 3.3):
        d = math.hypot(x - LX, z - LZ)
        if d < 0.8:
            c.set(x, G, z, "chiseled_stone_bricks")
        elif d < 2.0:
            c.set(x, G, z, "polished_andesite")
        elif d < 2.9:
            c.set(x, G, z, "stone_bricks" if (x + z) % 2 == 0 else "andesite")
        else:
            mix_set(c, x, G, z, PAVE)
    # the way from the church door over the Landing to the head of the steps
    for x in range(DOOR_X, STEP_TOP_X):
        for z in range(LZ - 1, LZ + 2):
            if math.hypot(x - LX, z - LZ) > 3.3:
                mix_set(c, x, G, z, PAVE)


def _church(c):
    """The church on the summit, its door to the Landing; returns where its great bell hangs (for bell_big)."""
    import builds
    import decor
    import library
    b = library.get("church")
    box = builds.paste(c.w, b, CX0, G, CZ0, rot=CHURCH_ROT, air=False)
    builds.ground_under(c.w, box, fill="stone")
    # the great bell: its crown in the build's own cells, turned with it
    bx, by, bz = library.CHURCH_BELL
    ox, oy, oz = b.offset
    wx, wz = builds._local_to_world(b, CHURCH_ROT, bx - ox, bz - oz)
    # two Harbour Lamps light the porch for the arrival before sunrise (the church has no light of its own)
    for dz in (-3, 3):
        decor.lamp(c.w, DOOR_X + 1, G + 1, LZ + dz, toward=(0, -dz))
    c.mark("church_door", DOOR_X, G + 1, LZ, yaw=90)
    return CX0 + wx, G + by - oy, CZ0 + wz


def _ring_bell(c):
    """The bell beside the Landing that every newcomer rings: a bell house of its own (2026-12-02, Robb: his brother
    took the old one, a game bell in a frame of fences and stairs, for nothing at all). The frame is a world prop
    (decor.put "bell_frame": two timber posts, a gabled roof, a lantern on the east post), the bell under its beam is
    the tutorial's own display (isle/MorningBell: it reads the frame's spot from decor.json and swings when rung).
    Here: a paved pad, chains hidden in the posts, barriers where the bell and its rope hang, the "bell" mark at the
    bell's middle."""
    import decor
    bx, bz = LX, LZ - 4
    y = G + 1
    for px in range(bx - 2, bx + 3):
        for pz in range(bz - 1, bz + 2):
            if math.hypot(px - LX, pz - LZ) <= 3.3:
                continue                                  # the Landing's own paving
            mix_set(c, px, G, pz, PAVE)
            c.column_down(px, G - 1, pz, "stone", 3)
            for yy in range(y, y + 5):
                if c.name(px, yy, pz) in decor.LAMP_SOFT:
                    c.set(px, yy, pz, "air")
    for px in (bx - 1, bx + 1):
        c.set(px, G, bz, "stone_bricks")
    c.set(bx, G, bz, "polished_andesite")
    decor.put(c.w, "bell_frame", bx + 0.5, y, bz + 0.5, yaw=0)
    for yy in (y, y + 1):
        c.set(bx, yy, bz, "barrier")
    c.mark("bell", bx, y + 2, bz)


def _steps(c, t):
    """The Bell Steps (see the top of this file): treads, cheeks with a sloping coping, the landings and the foot."""
    import decor
    z0 = L.STEPS_Z
    steps = route()
    for i, (x, kind, y) in enumerate(steps):
        for z in range(z0 - 1, z0 + 2):
            if kind == "stair":
                c.set(x, y, z, stair(TREAD[int(hash01(x, 0, z, 313) * 97) % len(TREAD)], "west"))
                mix_set(c, x, y - 1, z, STONE)
            elif kind == "landing":
                c.set(x, y, z, "polished_andesite" if z == z0 else "stone_bricks")
            else:
                mix_set(c, x, y, z, PAVE)
            c.column_down(x, y - 2 if kind == "stair" else y - 1, z, "stone", 8)
            for yy in range(y + 1, y + 5):
                c.set(x, yy, z, "air")
        if kind == "foot":
            continue
        # the cheeks: a stone-brick wall each side, its coping one block over the treads and falling with them
        nxt = steps[i + 1] if i + 1 < len(steps) else None
        for z in (z0 - 2, z0 + 2):
            mix_set(c, x, y, z, CHEEK)
            mix_set(c, x, y - 1, z, CHEEK)
            c.column_down(x, y - 2, z, "cobblestone", 8)
            for yy in range(y + 2, y + 5):
                c.set(x, yy, z, "air")
            if kind == "stair" and nxt is not None and nxt[1] == "stair":
                c.set(x, y + 1, z, stair("stone_brick", "west"))
            elif kind == "stair":
                c.set(x, y + 1, z, "stone_bricks")                   # the newel where a flight meets a landing
                c.set(x, y + 2, z, "stone_brick_slab[type=bottom]")
            else:
                c.set(x, y + 1, z, "stone_brick_wall")
    # the first landing opens south into a little balcony with a bench (the quarry and the island below it);
    # Harbour Lamps beside the landings, and one at the foot where the trail takes over
    landings = [(x, y) for (x, kind, y) in steps if kind == "landing" and (x - STEP_TOP_X) % (FLIGHT + LANDING) == FLIGHT]
    for n, (x, y) in enumerate(landings):
        decor.lamp(c.w, x, y + 1, z0 - 3, toward="south")
        if n == 0:
            _balcony(c, x, y, z0)
        else:
            decor.lamp(c.w, x + 1, y + 1, z0 + 3, toward="north")
    fx, _, fy = steps[-1]
    decor.lamp(c.w, fx, fy + 1, z0 + 3, toward="north")          # south of the foot: the trail turns north
    # the head: a Harbour Lamp either side where the cheeks begin, nothing overhead
    hx = STEP_TOP_X - 1
    for z in (z0 - 2, z0 + 2):
        c.set(hx, G, z, "chiseled_stone_bricks")
    decor.lamp(c.w, hx, G + 1, z0 - 2, toward="north")
    decor.lamp(c.w, hx, G + 1, z0 + 2, toward="south")
    _hillside(c, t, steps)


def _balcony(c, x, y, z0):
    """A bay off the south side of a landing (x, x + 1 at paving height y): paved, walled, a bench looking out."""
    import decor
    zs = range(z0 + 2, z0 + 5)
    for bx in range(x - 1, x + 3):
        for bz in range(z0 + 2, z0 + 6):
            edge = bx in (x - 1, x + 2) or bz == z0 + 5
            mix_set(c, bx, y, bz, CHEEK) if edge else c.set(bx, y, bz, "polished_andesite")
            c.column_down(bx, y - 1, bz, "stone_bricks", 10)
            for yy in range(y + 1, y + 4):
                c.set(bx, yy, bz, "air")
            if edge:
                c.set(bx, y + 1, bz, "stone_brick_wall")
    decor.add(c.w, "bench", x + 0.5, y + 1, z0 + 4, yaw=0)


def _hillside(c, t, steps):
    """The slope either side of the steps: rock, moss and grass in patches where it falls steeply, a few boulders
    and bushes, so the hill no longer shows as grass terraces."""
    z0 = L.STEPS_Z
    x1, x2 = STEP_TOP_X - 1, steps[-1][0] + 4
    for x in range(x1, x2 + 1):
        for z in range(z0 - 9, z0 + 10):
            if abs(z - z0) <= 2 or not t.inb(x, z) or t.path[z - L.Z0, x - L.X0]:
                continue
            y = t.h(x, z)
            if c.name(x, y, z) not in ("grass_block", "dirt", "coarse_dirt"):
                continue
            fall = max(abs(y - t.h(x + dx, z + dz)) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            if fall >= 2 or (fall == 1 and float(value(x, z, 4.0, 343)) > 0.6):
                mix_set(c, x, y, z, ROCK)
                if c.name(x, y, z) != "grass_block" and c.name(x, y - 1, z) in ("dirt", "grass_block"):
                    c.set(x, y - 1, z, "stone")
    # boulders and bushes, placed by hash on the slope (two blocks clear of any way and of the steps' cheeks)
    for x in range(x1, x2 + 1, 2):
        for z in range(z0 - 8, z0 + 9, 2):
            if abs(z - z0) <= 4 or not t.inb(x, z):
                continue
            if any(t.inb(x + dx, z + dz) and t.path[z + dz - L.Z0, x + dx - L.X0]
                   for dx in range(-2, 3) for dz in range(-2, 3)):
                continue
            r = float(hash01(x, 5, z, 331))
            y = t.h(x, z)
            if not c.is_air(x, y + 1, z) or c.name(x, y, z) in ("water",):
                continue
            if r < 0.10:
                c.set(x, y + 1, z, "andesite" if r < 0.05 else "stone")
                if r < 0.035 and c.is_air(x + 1, y + 1, z):
                    c.set(x + 1, y + 1, z, "mossy_cobblestone")
                if r < 0.02 and c.is_air(x, y + 2, z):
                    c.set(x, y + 2, z, "andesite_slab[type=bottom]")
            elif r < 0.17:
                c.set(x, y + 1, z, "azalea_leaves[persistent=true]" if r < 0.135 else "flowering_azalea_leaves[persistent=true]")
            elif r < 0.26:
                c.set(x, y + 1, z, ("fern", "short_grass", "lily_of_the_valley", "cornflower")[int(r * 1000) % 4])


def _yard(c, t):
    """Round the church: a bench looking down over the Landing, flowers along the foot of its walls."""
    bench(c, LX - 1, G + 1, LZ + 5, facing="north", wood="spruce", length=2)
    spots = [(DOOR_X - 1, LZ - 7, "allium"), (DOOR_X - 1, LZ - 6, "cornflower"), (DOOR_X, LZ - 7, "oxeye_daisy"),
             (DOOR_X - 1, LZ + 6, "allium"), (DOOR_X, LZ + 7, "cornflower"), (DOOR_X - 1, LZ + 7, "oxeye_daisy"),
             (LX - 4, LZ - 5, "poppy"), (LX - 5, LZ - 4, "poppy")]
    for x in range(CX0 + 2, DOOR_X - 2, 3):
        spots.append((x, CZ0 - 1, ("allium", "oxeye_daisy", "cornflower")[x % 3]))
        spots.append((x, CZ0 + 17, ("cornflower", "allium", "oxeye_daisy")[x % 3]))
    for (x, z, f) in spots:
        if c.is_air(x, G + 1, z) and c.name(x, G, z) == "grass_block":
            c.set(x, G + 1, z, f)
