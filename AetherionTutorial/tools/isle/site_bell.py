"""The Morning Bell: the summit where everyone arrives.

A small stone church, TheHyperboloid's Small Medieval Church (from its download, see library.py and BUILDS.md),
turned so that its tower and door face the Landing, with the great bell hanging in the belfry. Beside it the Landing
(a paved circle), a small bell on a frame that players ring themselves, and the Bell Steps down to the island.
Until 2026-11-30 a red timber belfry generated here stood in the church's place.
"""
import math

import layout as L
from build import Canvas, Mix, mix_set, stair, lantern_post, bench, disc
from noise import hash01

G = L.BELL_Y                      # ground block of the summit
LX, LZ = L.BELL[0] + 8, L.BELL[1]         # centre of the Landing, at the head of the steps
CX0, CZ0 = LX - 25, LZ - 8                # the church's min corner (x -75..-56, z -58..-42), turned half round
CHURCH_ROT = 2
TX, TZ = LX - 12, LZ                      # centre of the church tower (the great bell hangs in it)
DOOR_X = LX - 5                           # in front of the porch, on the way to the Landing
STEP_TOP_X = -45                  # first stair of the Bell Steps
STEPS = 14                        # how many stairs; prepare() sets it so the flight ends level with the trail

STONE = Mix([("cobblestone", 4), ("andesite", 3), ("stone_bricks", 2), ("mossy_cobblestone", 1.2),
             ("cracked_stone_bricks", 0.8)], scale=2.6, seed=301)
PAVE = Mix([("cobblestone", 3), ("andesite", 2.5), ("gravel", 1.2), ("stone_bricks", 1.5),
            ("mossy_cobblestone", 0.8)], scale=2.2, seed=307)
STAIR_MATS = ["cobblestone", "cobblestone", "andesite", "stone_brick", "mossy_cobblestone", "cobblestone",
              "mossy_stone_brick"]


def step_y(x):
    """y of the stair block of the Bell Steps at column x."""
    return G - (x - STEP_TOP_X)


def _trail_level(t):
    """Height of the lesson trail where it leaves the foot of the steps (None when there is no trail yet)."""
    line = getattr(t, "path_lines", {}).get("bell_down")
    if not line:
        return None
    for (x, z) in line:
        if x >= STEP_TOP_X + 21:
            lv = int(t.path_level[int(math.floor(z)) - L.Z0, int(math.floor(x)) - L.X0])
            if lv > 0:
                return lv
    return None


def prepare(t):
    import sites
    global STEPS
    # The flight used to stop four blocks above the trail: it now runs down until its foot is level with the way
    # that leads on (one stair per block of height, whatever the hill turns out to be).
    level = _trail_level(t)
    if level is not None:
        STEPS = max(10, min(26, G - level))
    z0 = L.STEPS_Z
    for x in range(STEP_TOP_X - 5, STEP_TOP_X + STEPS + 4):
        for z in range(z0 - 3, z0 + 4):
            zi, xi = z - L.Z0, x - L.X0
            if x < STEP_TOP_X:
                lvl = G
            elif x < STEP_TOP_X + STEPS:
                lvl = step_y(x) - 1
            else:
                lvl = step_y(STEP_TOP_X + STEPS - 1) - 1
            if abs(z - z0) <= 2:
                t.H[zi, xi] = lvl
            else:
                t.H[zi, xi] = int(round((int(t.H[zi, xi]) + lvl) / 2.0))
    # the church reaches further west than the knoll's flat top: level a terrace for it, eased into the slope
    sites.level_box(t, CX0 - 2, CZ0 - 2, DOOR_X + 1, CZ0 + 18, G, 4)
    sites.clear_disc(t, L.BELL[0] + 2, L.BELL[1], 14)
    sites.clear_box(t, CX0 - 3, CZ0 - 3, DOOR_X + 2, CZ0 + 19)
    sites.clear_box(t, STEP_TOP_X - 2, z0 - 9, STEP_TOP_X + STEPS + 14, z0 + 9)


def build(w, t):
    c = Canvas(w, 0, 0, 0)
    _plaza(c, t)
    bell_at = _church(c)
    _ring_bell(c)
    _steps(c, t)
    _yard(c, t)
    c.mark("arrival", LX, G + 1, LZ, yaw=-90)
    c.mark("bell_big", *bell_at)
    c.mark("oda", LX - 2, G + 1, LZ - 3, yaw=-45)
    # Tolly waits on the other side of the bell frame, turned to whoever wakes on the Landing
    c.mark("tolly", LX + 3, G + 1, LZ - 2, yaw=56)
    c.mark("steps_top", STEP_TOP_X - 1, G + 1, L.STEPS_Z)
    c.mark("steps_foot", STEP_TOP_X + STEPS + 1, step_y(STEP_TOP_X + STEPS - 1), L.STEPS_Z)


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
    """The small bell on its frame beside the Landing: the one every newcomer rings. Dark timber on stone feet, like
    the church's roof beams (the frame was red while the belfry stood)."""
    bx, bz = LX, LZ - 4
    y = G + 1
    for px in (bx - 1, bx + 1):
        c.set(px, y - 1, bz, "stone_bricks")
        c.set(px, y, bz, "andesite_wall")
        for yy in range(y + 1, y + 3):
            c.set(px, yy, bz, "spruce_fence")
    for px in range(bx - 1, bx + 2):
        c.set(px, y + 3, bz, "stripped_dark_oak_log[axis=x]")
    c.set(bx, y + 2, bz, "bell[attachment=ceiling,facing=north]")
    c.set(bx - 2, y + 3, bz, stair("dark_oak", "east", top=False))
    c.set(bx + 2, y + 3, bz, stair("dark_oak", "west", top=False))
    for px in range(bx - 1, bx + 2):
        c.set(px, y + 4, bz, "dark_oak_slab[type=bottom]")
    c.mark("bell", bx, y + 2, bz)


def _steps(c, t):
    z0 = L.STEPS_Z
    for i in range(STEPS):
        x = STEP_TOP_X + i
        y = step_y(x)
        for z in range(z0 - 1, z0 + 2):
            m = STAIR_MATS[int(hash01(x, 0, z, 313) * 97) % len(STAIR_MATS)]
            c.set(x, y, z, stair(m, "west"))
            mix_set(c, x, y - 1, z, STONE)
            for yy in range(y + 1, y + 5):
                c.set(x, yy, z, "air")
        # cheeks: a stone curb each side, stepping down with the flight
        for z in (z0 - 2, z0 + 2):
            mix_set(c, x, y, z, STONE)
            mix_set(c, x, y - 1, z, STONE)
            c.column_down(x, y - 2, z, "cobblestone", 6)
            for yy in range(y + 1, y + 4):
                c.set(x, yy, z, "air")
            if i % 4 == 1:
                c.set(x, y + 1, z, "cobblestone_wall")
                c.set(x, y + 2, z, "lantern[hanging=false]")
            elif i % 2 == 0:
                c.set(x, y + 1, z, "cobblestone_wall" if (x + z) % 3 else "mossy_cobblestone_wall")
    # the foot: a small paved landing where the trail begins
    fy = step_y(STEP_TOP_X + STEPS - 1) - 1
    for x in range(STEP_TOP_X + STEPS, STEP_TOP_X + STEPS + 3):
        for z in range(z0 - 2, z0 + 3):
            mix_set(c, x, fy, z, PAVE)
            for yy in range(fy + 1, fy + 5):
                c.set(x, yy, z, "air")
    lantern_post(c, STEP_TOP_X + STEPS + 1, fy + 1, z0 - 3, 3, "spruce")
    # head of the steps: two pillars with lanterns
    for z in (z0 - 2, z0 + 2):
        mix_set(c, STEP_TOP_X - 1, G + 1, z, STONE)
        c.set(STEP_TOP_X - 1, G + 2, z, "stone_brick_wall")
        c.set(STEP_TOP_X - 1, G + 3, z, "lantern[hanging=false]")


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
