"""Morningbell's hidden chests (2026-12-01, Robb: "evt auch paar secrets einbauen, diese chests, die wir haben").

Six places off the lesson trail where looking around pays, each with one of the network's exploration chests (the
plugin seeds a chest at every mark secret_<name>; here the spot is built and its cell reserved with a barrier,
which is what such a chest stands on anyway):

  falls    a cave in the cliff beside the waterfall, glow berries in its mouth
  watch    the fighting deck of the Old Watch, up the ladder
  wreck    in the lee of the wrecked cog's stern, among the flotsam
  islet    the castaway's rock off the south-west shore (a short swim)
  ledge    the quarry's first bench on the far west side (up the ladder, round the bowl)
  stones   an old ring of stones in the wood north of Burr's camp

A mark's yaw is the way the chest looks (towards whoever finds it).
"""
import math

import layout as L
from build import Canvas, Mix, mix_set
from noise import hash01

# the cave beside the fall: a mouth in the cliff east of the pool, two blocks of rock between it and the water
CAVE_X, CAVE_Z = 7, -26              # the mouth (the cliff's first cell); the ledge in front of it is (7, -25)
CAVE_Y = 72                          # feet height inside (the ledge's ground is one below)
STONES = (52, -77)                   # the ring in the north wood
ISLET = (-76, 112)                   # see layout.ISLETS
MOSS = Mix([("moss_block", 3), ("stone", 2), ("mossy_cobblestone", 1.5), ("gravel", 1)], scale=1.7, seed=1701)


def prepare(t):
    import sites
    sites.clear_disc(t, STONES[0], STONES[1], 4)
    # the ledge in front of the cave keeps its bushes: nothing else grows on it
    sites.clear_box(t, CAVE_X - 2, CAVE_Z, CAVE_X + 2, CAVE_Z + 2, 0)
    # the ring stands on level ground
    sites.level_box(t, STONES[0] - 2, STONES[1] - 2, STONES[0] + 2, STONES[1] + 2, t.h(STONES[0], STONES[1]), 2)


def build(w, t):
    """The watch needs its tower, the wreck its hull: both stand when this runs (sites.SITES order)."""
    c = Canvas(w, 0, 0, 0)
    _cave(c, t)
    _watch(c, t)
    _wreck(c, t)
    _islet(c, t)
    _stones(c, t)


def after_flora(w, t, forest):
    c = Canvas(w, 0, 0, 0)
    _ledge(c, t)


def _chest(c, name, x, y, z, yaw):
    """Reserves the chest's cell (the barrier such a chest stands on) and names it for the plugin."""
    c.set(x, y, z, "barrier")
    c.mark("secret_" + name, x, y, z, yaw=yaw)


def _cave(c, t):
    x, z, y = CAVE_X, CAVE_Z, CAVE_Y
    if t.h(x, z + 1) != y - 1 or t.h(x, z) < y + 3:
        print("secrets: the cliff by the fall has moved, no cave (ledge %d, cliff %d)" % (t.h(x, z + 1), t.h(x, z)))
        return
    # the mouth and a short neck, then a room three by three
    for zz in (z, z - 1):
        for yy in (y, y + 1):
            c.set(x, yy, zz, "air")
    for xx in range(x - 1, x + 2):
        for zz in range(z - 4, z - 1):
            for yy in range(y, y + 3):
                c.set(xx, yy, zz, "air")
    # floor: moss creeping in from the mouth
    for xx in range(x - 1, x + 2):
        for zz in range(z - 4, z + 1):
            if c.name(xx, y, zz) == "air" and c.name(xx, y - 1, zz) != "air":
                mix_set(c, xx, y - 1, zz, MOSS)
    c.set(x - 1, y, z - 2, "moss_carpet")
    c.set(x + 1, y, z - 3, "moss_carpet")
    # light: glow berries in the mouth (what catches the eye from the pool) and over the chest, a lantern on a keg
    c.set(x, y + 1, z, "cave_vines[berries=true,age=25]")
    c.set(x - 1, y + 2, z - 3, "cave_vines[berries=true,age=25]")
    c.set(x + 1, y + 2, z - 2, "cave_vines[berries=false,age=25]")
    c.set(x + 1, y, z - 4, "barrel[facing=up]")
    c.set(x + 1, y + 1, z - 4, "lantern[hanging=false]")
    _chest(c, "falls", x, y, z - 4, 0)
    # the mouth sits between two bushes on the ledge: plain to whoever stands in front, hidden from the side
    for (bx, flowering) in ((x - 1, False), (x + 1, True)):
        by = t.h(bx, z + 1) + 1
        if c.is_air(bx, by, z + 1):
            c.set(bx, by, z + 1, "%s[persistent=true,distance=1]" % ("flowering_azalea_leaves" if flowering else "azalea_leaves"))
    c.mark("cave_mouth", x, y, z + 1)


def _watch(c, t):
    import site_yard as Y
    x, y, z = Y.TX + 2, Y.G + 1 + 11, Y.TZ - 2
    if c.name(x, y - 1, z) == "air" or not c.is_air(x, y, z):
        print("secrets: no deck cell on the Old Watch at", (x, y, z), c.name(x, y - 1, z), c.name(x, y, z))
        return
    _chest(c, "watch", x, y, z, 90)


def _wreck(c, t):
    """A dry cell of sand close to the stern, with the hull beside it and outside Old Clanger's ring."""
    import site_flat as F
    best = None
    for z in range(int(F.WRECK_Z) - 9, int(F.WRECK_Z) + 2):
        for x in range(F.WRECK_XS - 4, F.WRECK_XS + 4):
            if math.hypot(x - F.CX, z - F.CZ) < F.ARENA_R + 3.5:
                continue
            y = t.h(x, z)
            if y != F.Y or c.name(x, y, z) not in ("sand", "sandstone", "gravel") or not c.is_air(x, y + 1, z) \
                    or not c.is_air(x, y + 2, z):
                continue
            hull = sum(1 for dx in (-1, 0, 1) for dz in (-1, 0, 1) for dy in (1, 2)
                       if c.name(x + dx, y + dy, z + dz).endswith(("_planks", "_log", "_slab", "_stairs", "_wood")))
            if hull == 0:
                continue
            score = hull - 0.2 * abs(x - F.WRECK_XS)
            if best is None or score > best[0]:
                best = (score, x, y + 1, z)
    if best is None:
        print("secrets: no dry sand by the wreck's stern")
        return
    _, x, y, z = best
    # it looks back at the Flat, where a finder comes from
    yaw = math.degrees(math.atan2(-(F.CX - x), F.CZ - z))
    _chest(c, "wreck", x, y, z, round(yaw / 90.0) * 90.0)


def _islet(c, t):
    x, z = ISLET
    best = None
    for dx in range(-3, 4):
        for dz in range(-3, 4):
            xx, zz = x + dx, z + dz
            if not t.is_land(xx, zz):
                continue
            y = t.h(xx, zz)
            if y <= L.SEA or not c.is_air(xx, y + 1, zz) or not c.is_air(xx, y + 2, zz):
                continue
            score = y - 0.3 * math.hypot(dx, dz)
            if best is None or score > best[0]:
                best = (score, xx, y + 1, zz)
    if best is None:
        print("secrets: the islet has no dry top")
        return
    _, cx, cy, cz = best
    # towards the island
    yaw = math.degrees(math.atan2(-(-40 - cx), 80 - cz))
    _chest(c, "islet", cx, cy, cz, round(yaw / 90.0) * 90.0)
    # a castaway's leftovers beside it: a cold fire, a bit of driftwood
    for (dx, dz, block) in ((1, 0, "campfire[lit=false,signal_fire=false]"), (-1, 1, "stripped_spruce_log[axis=x]"),
                            (0, -1, "dead_bush")):
        xx, zz = cx + dx, cz + dz
        if t.is_land(xx, zz) and c.is_air(xx, t.h(xx, zz) + 1, zz) and t.h(xx, zz) > L.SEA \
                and c.name(xx, t.h(xx, zz), zz) not in ("water", "air"):
            if block == "dead_bush" and c.name(xx, t.h(xx, zz), zz) not in ("sand", "coarse_dirt", "podzol", "dirt", "grass_block"):
                continue
            c.set(xx, t.h(xx, zz) + 1, zz, block)


def _stones(c, t):
    x, z = STONES
    if not t.is_land(x, z):
        print("secrets: no land for the ring of stones at", STONES)
        return
    y = t.h(x, z)
    ring = [(2, 0), (1, 2), (-1, 2), (-2, 0), (-1, -2), (1, -2)]
    blocks = ["mossy_cobblestone", "cobblestone", "andesite", "mossy_stone_bricks", "mossy_cobblestone", "stone"]
    for i, (dx, dz) in enumerate(ring):
        gx, gz = x + dx, z + dz
        gy = t.h(gx, gz)
        c.set(gx, gy + 1, gz, blocks[i])
        if i % 2 == 0:
            c.set(gx, gy + 2, gz, "mossy_cobblestone_wall" if i else "cobblestone_wall")
    for dx in range(-1, 2):
        for dz in range(-1, 2):
            gy = t.h(x + dx, z + dz)
            if c.name(x + dx, gy, z + dz) == "grass_block" and hash01(x + dx, 5, z + dz, 1703) < 0.7:
                c.set(x + dx, gy, z + dz, "podzol" if (dx + dz) % 2 else "moss_block")
    # the ring opens to the south-west, where Burr's camp lies
    _chest(c, "stones", x, y + 1, z, 0)


def _ledge(c, t):
    """The far end of the quarry's first bench: the cell furthest from the way in that has rock behind it."""
    import site_quarry as Q
    best = None
    for z in range(Q.QZ - 16, Q.QZ + 16):
        for x in range(Q.QX - 22, Q.QX - 6):
            if not t.inb(x, z) or not t.quarry[z - L.Z0, x - L.X0] or t.h(x, z) != Q.G + 3:
                continue
            y = Q.G + 4
            if not c.is_air(x, y, z) or not c.is_air(x, y + 1, z):
                continue
            # a bench cell with the bowl on its east side (so the chest looks out over the quarry)
            if t.h(x + 1, z) != Q.G and t.h(x + 2, z) != Q.G:
                continue
            if c.name(x, y - 1, z) != "stone" or t.h(x - 1, z) < Q.G + 3:
                continue
            score = -x + 0.1 * abs(z - Q.QZ)
            if best is None or score > best[0]:
                best = (score, x, y, z)
    if best is None:
        print("secrets: no bench cell on the quarry's west side")
        return
    _, x, y, z = best
    _chest(c, "ledge", x, y, z, -90)
    # somebody's lunch spot: a keg and a lantern beside it
    for dz in (1, -1):
        if t.h(x, z + dz) == Q.G + 3 and c.is_air(x, y, z + dz):
            c.set(x, y, z + dz, "barrel[facing=up]")
            c.set(x, y + 1, z + dz, "lantern[hanging=false]")
            break
