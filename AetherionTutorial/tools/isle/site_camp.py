"""Burr's Clearing: a charcoal burner's camp in the north wood.

After the real thing: a Kohlenmeiler (billets stood on end round a central shaft, covered with turf and earth,
smoking from the crown), a second one half built, stacked cordwood, a heap of finished charcoal, water close by.
Burr sleeps in Dannypan's white canvas tent, and Dannypan's log wagon stands loaded by the way in (both from the
Traders & Travellers pack, library.py; until 2026-11-30 a self-made Koete hut and a birch pile stood there).
Here the first tree is felled and the first tool made.
"""
import math

import decor
import layout as L
from build import Canvas, Mix, mix_set, slab, stair, lantern_post, log_pile, disc
from noise import hash01

G = L.BURR_Y
CX, CZ = L.BURR

EARTH = Mix([("coarse_dirt", 4), ("rooted_dirt", 2), ("dirt", 2), ("podzol", 1.5), ("mud", 1.2), ("moss_block", 1.0)],
            scale=2.0, seed=501)
# the kiln's skin: turf cut from the clearing, laid over the earth (2026-12-02: the dome read as a heap of dirt)
TURF = Mix([("podzol", 3), ("moss_block", 2.2), ("coarse_dirt", 1.6), ("rooted_dirt", 1.0)], scale=1.6, seed=509)
DUST = Mix([("coarse_dirt", 3), ("black_concrete_powder", 2.4), ("gravel", 0.8)], scale=1.4, seed=511)
YARD = Mix([("coarse_dirt", 3), ("podzol", 1.5), ("dirt_path", 2.5), ("grass_block", 3), ("gravel", 0.8)],
           scale=3.0, seed=503)

KILN_A = (31, -67)
KILN_B = (22, -75)         # behind the tent and the fire
TENT_X0, TENT_Z0 = 7, -72  # the tent's min corner: x 7..17, z -72..-64, its open east end towards the fire
WAGON_X0, WAGON_Z0 = 5, -59  # the wagon's min corner: x 5..14, z -59..-53, south of where the way comes in
FIRE = (22, -62)
BENCH = (22, -55)          # the crafting table under its shelter
TREES = [(39, -58), (37, -50), (29, -49)]


def prepare(t):
    import sites
    sites.clear_disc(t, CX, CZ, 17)
    for (x, z) in TREES:
        sites.clear_disc(t, x, z, 6)
    sites.level_box(t, TENT_X0 - 1, TENT_Z0 - 1, TENT_X0 + 11, TENT_Z0 + 9, G, 2)
    sites.clear_box(t, TENT_X0 - 2, TENT_Z0 - 2, TENT_X0 + 12, TENT_Z0 + 10)
    sites.level_box(t, WAGON_X0 - 1, WAGON_Z0 - 1, WAGON_X0 + 10, WAGON_Z0 + 7, G, 2)
    sites.clear_box(t, WAGON_X0 - 2, WAGON_Z0 - 2, WAGON_X0 + 11, WAGON_Z0 + 8)
    sites.level_box(t, KILN_A[0] - 4, KILN_A[1] - 4, KILN_A[0] + 4, KILN_A[1] + 4, G, 2)
    sites.level_box(t, KILN_B[0] - 4, KILN_B[1] - 4, KILN_B[0] + 4, KILN_B[1] + 4, G, 2)


def build(w, t):
    c = Canvas(w, 0, 0, 0)
    _ground(c, t)
    _kiln(c, *KILN_A)
    _kiln_half(c, *KILN_B)
    _tent(c)
    _wagon(c)
    _shelter(c)
    _fire(c)
    _stores(c)
    c.mark("burr", FIRE[0] + 2, G + 1, FIRE[1] - 2, yaw=135)
    c.mark("workbench", BENCH[0], G + 1, BENCH[1])
    c.mark("kiln", KILN_A[0], G + 4, KILN_A[1])
    c.mark("chop_block", 27, G + 1, -58)


def after_flora(w, t, forest):
    from noise import Rng
    for i, (x, z) in enumerate(TREES):
        y = t.h(x, z)
        forest.oak(x, y, z, Rng(900 + i), big=False)
        w.set(x, y, z, "dirt")
        w.mark("lesson_tree_%d" % (i + 1), x, y + 1, z)


def _ground(c, t):
    for (x, z) in disc(CX, CZ, 13):
        if not t.inb(x, z) or t.path[z - L.Z0, x - L.X0]:
            continue
        d = math.hypot(x - CX, z - CZ)
        if d > 9 and hash01(x, 0, z, 507) < (d - 9) / 5.0:
            continue
        y = t.h(x, z)
        if c.name(x, y, z) == "grass_block":
            mix_set(c, x, y, z, YARD)


def _kiln(c, cx, cz):
    """The burning kiln: an earth dome, billets showing at its foot, smoke from the crown."""
    for (x, z) in disc(cx, cz, 3.7):
        d = math.hypot(x - cx, z - cz)
        h = int(round(4.2 * math.sqrt(max(0.0, 1 - (d / 4.0) ** 2))))
        for y in range(G + 1, G + 1 + h):
            mix_set(c, x, y, z, TURF if y == G + h else EARTH)
        c.set(x, G, z, "coarse_dirt")
    # the burning floor round it: charcoal dust trodden into the ground
    for (x, z) in disc(cx, cz, 5.6):
        if 3.7 < math.hypot(x - cx, z - cz) and c.name(x, G, z) in ("grass_block", "dirt", "coarse_dirt", "podzol"):
            mix_set(c, x, G, z, DUST)
    # the fire in the crown: hidden in the top, only its smoke shows
    c.set(cx, G + 2, cz, "hay_block[axis=y]")
    c.set(cx, G + 3, cz, "campfire[lit=true,signal_fire=true]")
    c.set(cx, G + 4, cz, "air")
    # billets stood round the foot, a ladder to tend the crown, a ring of charcoal dust
    for k in range(16):
        a = k * math.pi / 8
        x = int(round(cx + 4.3 * math.cos(a)))
        z = int(round(cz + 4.3 * math.sin(a)))
        if k % 3 == 0:
            c.set(x, G + 1, z, "oak_log[axis=y]")
    c.set(cx - 4, G + 1, cz + 1, "ladder[facing=west]")
    c.set(cx - 4, G + 2, cz + 1, "ladder[facing=west]")
    mix_set(c, cx - 3, G + 2, cz + 1, EARTH)
    c.set(cx + 5, G + 1, cz - 1, "water_cauldron[level=3]")
    c.set(cx + 5, G + 1, cz, "water_cauldron[level=2]")
    decor.put(c.w, "sacks", cx + 5.5, G + 1, cz + 2.5, yaw=-70)     # charcoal bagged for the village
    c.set(cx + 5, G + 1, cz + 2, "barrier")


def _kiln_half(c, cx, cz):
    """A kiln being built: the stacked billets still show, one side already under turf."""
    for tier, r in enumerate((3.2, 2.2, 1.2)):
        for (x, z) in disc(cx, cz, r):
            c.set(x, G + 1 + tier, z, "oak_log[axis=y]" if (x + z + tier) % 4 else "spruce_log[axis=y]")
    for y in range(G + 1, G + 6):
        c.set(cx, y, cz, "spruce_fence")
    for (x, z) in disc(cx, cz, 4.0):
        d = math.hypot(x - cx, z - cz)
        if x < cx - 0.5 and d > 1.8:
            h = int(round(3.4 * math.sqrt(max(0.0, 1 - (d / 4.2) ** 2))))
            top = G + h
            if c.is_air(x, top, z) or True:
                mix_set(c, x, top, z, EARTH)
                if h >= 2 and c.is_air(x, top - 1, z):
                    mix_set(c, x, top - 1, z, EARTH)
        c.set(x, G, z, "coarse_dirt")
    log_pile(c, cx + 5, G + 1, cz - 1, length=3, layers=2, axis="z", wood="oak")


def _tent(c):
    """Burr's tent: its own ground layer takes the place of the clearing's top layer."""
    import builds
    import library
    builds.paste(c.w, library.get("tent"), TENT_X0, G, TENT_Z0, rot=0, air=False)


def _wagon(c):
    """The log wagon, loaded, its shafts to the east."""
    import builds
    import library
    builds.paste(c.w, library.get("log_wagon"), WAGON_X0, G + 1, WAGON_Z0, rot=0, air=False)
    for x in range(WAGON_X0, WAGON_X0 + 10):
        for z in range(WAGON_Z0, WAGON_Z0 + 7):
            if c.name(x, G, z) == "grass_block":
                c.set(x, G, z, "coarse_dirt" if (x * 7 + z * 3) % 4 == 0 else "dirt_path")


def _shelter(c):
    """Burr's workshop: a little timber lean-to over the workbench. Log posts and a back wall of logs, a pitched
    roof, a tool rack with its lantern on the wall over the bench, crates and charcoal sacks at the side. Open to
    the north, where the way comes from the fire, and to the west, where it goes on (2026-12-02: Robb found the
    fence posts, flat slabs, barrel and grindstone "old"; the grindstone was never part of the lesson)."""
    x1, x2, z1, z2 = BENCH[0] - 2, BENCH[0] + 2, BENCH[1] - 1, BENCH[1] + 1
    y = G + 1
    for (x, z) in ((x1, z1), (x2, z1), (x1, z2), (x2, z2)):
        for yy in range(y, y + 3):
            c.set(x, yy, z, "stripped_spruce_log[axis=y]")
    # the back wall and the beams that tie the posts (none over the way in)
    for x in range(x1, x2 + 1):
        c.set(x, y + 2, z2, "stripped_spruce_log[axis=x]")
        if x1 < x < x2:
            c.set(x, y, z2, "spruce_log[axis=x]")
            c.set(x, y + 1, z2, "spruce_log[axis=x]")
    for x in (x1, x2):
        c.set(x, y + 2, BENCH[1], "stripped_spruce_log[axis=z]")
    # the roof: a ridge over the bench, the eaves a block lower on both sides, a gable board at each end
    rows = ((z1 - 1, y + 2, "south"), (z1, y + 3, "south"), (z2, y + 3, "north"), (z2 + 1, y + 2, "north"))
    for x in range(x1 - 1, x2 + 2):
        for (z, yy, facing) in rows:
            c.set(x, yy, z, stair("dark_oak" if (x + 2 * z) % 5 == 0 else "spruce", facing))
        c.set(x, y + 4, BENCH[1], slab("dark_oak"))
    for x in (x1, x2):
        c.set(x, y + 3, BENCH[1], "spruce_planks")
    # the bench and what stands round it
    c.set(BENCH[0], y, BENCH[1], "crafting_table")
    decor.put(c.w, "tool_rack", BENCH[0] + 0.5, y + 1, z2 - 0.5, yaw=decor.yaw_toward(0, -1, "front"))
    decor.add(c.w, "crates", BENCH[0] + 1, y, BENCH[1], yaw=15)
    decor.put(c.w, "sacks", x2 + 0.5, y, BENCH[1] + 0.5, yaw=100)
    c.set(x2, y, BENCH[1], "barrier")
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            if c.name(x, G, z) == "grass_block":
                c.set(x, G, z, "coarse_dirt")


def _fire(c):
    fx, fz = FIRE
    y = G + 1
    c.set(fx, y, fz, "campfire[lit=true,signal_fire=false]")
    c.set(fx, G, fz, "coarse_dirt")
    for (dx, dz, f) in ((1, 0, "west"), (-1, 0, "east"), (0, 1, "north"), (0, -1, "south")):
        c.set(fx + dx, y, fz + dz, "cobblestone_slab[type=bottom]" if (dx + dz) > 0 else "mossy_cobblestone_slab[type=bottom]")
    # two log seats
    for i in range(-1, 2):
        c.set(fx + i, y, fz + 3, "oak_log[axis=x]")
    for i in range(-1, 2):
        c.set(fx - 3, y, fz + i, "spruce_log[axis=z]")


def _stores(c):
    y = G + 1
    c.set(27, y, -58, "oak_log[axis=y]")                          # the chopping block
    log_pile(c, 30, y, -56, length=5, layers=2, axis="x", wood="oak")
    # finished charcoal: a dark heap, sacks and baskets
    for (x, z) in disc(36, -63, 1.7):
        c.set(x, y, z, "black_concrete_powder")
        c.set(x, G, z, "coarse_dirt")
    c.set(36, y + 1, -63, "black_concrete_powder")
    c.set(35, y + 1, -63, "blackstone")
    c.set(38, y, -64, "barrel[facing=up]")
    c.set(38, y, -62, "composter[level=7]")
    c.set(38, y + 1, -64, "barrel[facing=east]")
    lantern_post(c, 8, y, -62, 3, "spruce")
    lantern_post(c, 17, y, -54, 3, "spruce")
