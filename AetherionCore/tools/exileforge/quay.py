"""The King's Quay and the King's Lift (second round).

The quay: its paving was five kinds of stone thrown together; it is laid in bays now (a grid of polished lines,
brick in the fields, a coping along the edge). Every mooring had its colour as loose cubes standing on the pier's
edge; the cubes are bollards now (props) and the colour stays where it always was, in the pier's middle plank.
The loose cargo (hay, wool, barrels as blocks) is gone or became props: crates, barrels with nets, sacks. The
pen of fence posts beside the Ferryman's hut made room for a chandler's stall, benches and planters.

The lift: there was a cage of blocks in the shaft and a wall between it and the quay; one was carried up in a
white flash. The cage is the plugin's now (Core ExileLift: a cage of displays one rides in, as on the Mining
Isle), so the shaft is empty: a hall at the bottom with a gate in the quay wall's arch, two guide chains up the
shaft, a head beam, and at the top a gate to the west under a copper canopy. The gates' openings hold barriers:
the grilles one sees in them are the plugin's and open when the cage is there.
"""
import random

import numpy as np

import core
import decor
import kit
from kit import st, slab

DECK = 72                               # the quay's paving; one stands at 73
QUAY = (136, -72, 166, 102)             # x1, z1, x2, z2 of the stone quay
PAVERS = ("stone_bricks", "cracked_stone_bricks", "mossy_stone_bricks", "andesite", "polished_andesite", "tuff",
          "cobblestone", "mossy_cobblestone", "stone", "gravel")
MARKERS = ("pink_terracotta", "mangrove_planks", "gilded_blackstone", "smooth_red_sandstone", "snow_block",
           "calcite", "yellow_terracotta", "oak_planks", "dark_prismarine", "purpur_block", "polished_deepslate",
           "smooth_sandstone")
CARGO = ("hay_block", "white_wool", "light_gray_wool", "red_wool", "barrel", "red_mushroom_block", "cobweb")
# what the plugins hold on the quay: nothing changes in these boxes (x1, y1, z1, x2, y2, z2)
KEEP = ((155, 69, 10, 171, 78, 18),         # the berth and the barge
        (160, 72, 4, 165, 76, 9),           # where one lands
        (136, 72, -32, 149, 92, -14),       # the customs house
        (149, 72, 10, 158, 84, 21),         # the Ferryman's hut
        (135, 72, 9, 139, 76, 16))          # the family that waits (a Faded and their trunks)

SHAFT = (131, 23, 137, 29)              # the lift shaft's inside (x1, z1, x2, z2)
CX, CZ = 134, 26                        # the cage's column
BOTTOM, TOP = 73, 105                   # where one stands at the stops
HEAD = 113                              # the head beam


def _kept(x, y, z):
    return any(b[0] <= x <= b[3] and b[1] <= y <= b[4] and b[2] <= z <= b[5] for b in KEEP)


def paving(w, log=print):
    rng = random.Random(7310)
    x1, z1, x2, z2 = QUAY
    n = 0
    for z in range(z1, z2 + 1):
        for x in range(x1, x2 + 1):
            if w.name(x, DECK, z) not in PAVERS or _kept(x, DECK, z):
                continue
            above = w.name(x, DECK + 1, z)
            if above not in ("air", "light", "barrier") and above not in CARGO and above not in MARKERS \
                    and not above.endswith(("_carpet", "_sign", "_fence", "_banner")):
                continue
            edge = any(w.name(x + dx, DECK, z + dz) in ("air", "chain") for dx, dz in
                       ((1, 0), (-1, 0), (0, 1), (0, -1)))
            if edge:
                s = "smooth_stone"
            elif x % 6 == 3 or z % 6 == 2:
                s = "polished_andesite"
            else:
                s = "cracked_stone_bricks" if rng.random() < 0.07 else "stone_bricks"
            w.set(x, DECK, z, s)
            n += 1
    log("quay: %d cells of paving laid in bays" % n)


def moorings(w, log=print):
    """The loose cube of a mooring's colour on a pier's edge becomes a bollard; loose cargo becomes props."""
    rng = random.Random(7311)
    y = DECK + 1
    bollards = cargo = 0
    for z in range(QUAY[1], QUAY[3] + 1):
        for x in range(138, 178):
            if _kept(x, y, z):
                continue
            n = w.name(x, y, z)
            if n in MARKERS and w.is_air(x, y + 1, z) and w.name(x, y - 1, z) != "air" and all(
                    w.name(x + dx, y, z + dz) in ("air", "light") for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                w.set(x, y, z, "barrier")
                decor.put(w, "bollard", x + 0.5, y, z + 0.5, yaw=decor.yaw_toward(1, 0, "front"), light=0,
                          posts=False)
                bollards += 1
            elif n in CARGO:
                top = y
                while w.name(x, top + 1, z) in CARGO or w.name(x, top + 1, z).endswith("_carpet"):
                    top += 1
                kit.air(w, x, y, z, x, top, z)
                if w.name(x, y - 1, z) != "air" and rng.random() < 0.7:
                    kind = kit.pick(rng, (("crates", 4), ("net_barrel", 3), ("sacks", 3)))
                    if kind == "sacks":
                        decor.put(w, "sacks", x + 0.5, y, z + 0.5, yaw=rng.choice((0, 90, 180, -90)), light=0,
                                  posts=False)
                    else:
                        decor.add(w, kind, x, y, z, yaw=rng.choice((0, 90, 180, -90)))
                cargo += 1
    log("quay: %d mooring cubes became bollards, %d blocks of loose cargo cleared or made props" % (bollards, cargo))


def landing(w, log=print):
    """Beside the Ferryman's hut: the pen of fence posts goes; a chandler's stall, benches, planters, a flag."""
    kit.drop(w, 140, DECK + 1, 13, 148, DECK + 6, 21)
    kit.air(w, 140, DECK + 1, 13, 148, DECK + 6, 21)
    decor.add(w, "stall_gear", 144, DECK + 1, 18, yaw=180)             # its counter to the north, to the way
    decor.add(w, "crates", 141, DECK + 1, 20, yaw=90)
    decor.add(w, "net_barrel", 147, DECK + 1, 20, yaw=0)
    decor.put(w, "sacks", 147.5, DECK + 1, 16.5, yaw=90, light=0, posts=False)
    w.set(147, DECK + 1, 16, "barrier")
    # along the great wall, north and south of the lift: benches with a planter either side, every so often
    for z in (-6, 4, 40, 48):
        x = 137 if w.is_air(137, DECK + 1, z) and not w.is_air(136, DECK + 2, z) else None
        if x is None:
            for cx in range(136, 142):
                if w.is_air(cx, DECK + 1, z) and not w.is_air(cx - 1, DECK + 2, z):
                    x = cx
                    break
        if x is None or _kept(x, DECK + 1, z):
            continue
        decor.add(w, "bench", x, DECK + 1, z, yaw=-90)
        for dz in (-2, 2):
            if w.is_air(x, DECK + 1, z + dz) and not _kept(x, DECK + 1, z + dz):
                decor.add(w, "planter", x, DECK + 1, z + dz, yaw=0)
    log("quay: the pen by the hut made room for a stall; benches and planters along the wall")


def lift(w, log=print):
    x1, z1, x2, z2 = SHAFT
    kit.drop(w, x1 - 1, BOTTOM, z1 - 1, x2 + 3, HEAD + 6, z2 + 1)
    # the shaft: empty from the hall's floor to its head
    kit.air(w, x1, BOTTOM, z1, x2, HEAD + 4, z2)
    kit.box(w, x1, DECK, z1, x2, DECK, z2, "polished_tuff")
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            ring = max(abs(x - CX), abs(z - CZ))
            if ring == 2:
                w.set(x, DECK, z, "cut_sandstone")
            elif ring <= 1:
                w.set(x, DECK, z, "smooth_quartz" if ring else "gilded_blackstone")
    for z in (CZ - 2, CZ + 2):
        kit.box(w, CX, BOTTOM, z, CX, HEAD - 1, z, "chain[axis=y,waterlogged=false]")
    kit.box(w, CX, HEAD, z1 - 1, CX, HEAD, z2 + 1, kit.log("dark_oak_log", "z"))
    for z in (CZ - 2, CZ + 2):
        w.set(CX, HEAD + 1, z, "polished_blackstone")
    # the gate in the quay wall: through the arch's back, three wide, its head rounded
    for (gx, y0, out) in ((x2 + 1, BOTTOM, "east"), (x1 - 1, TOP, "west")):
        for dz in (-1, 0, 1):
            kit.box(w, gx, y0, CZ + dz, gx, y0 + 2, CZ + dz, "barrier")
        w.set(gx, y0 + 3, CZ, "barrier")
        w.set(gx, y0 + 3, CZ - 1, st("smooth_sandstone_stairs", "north", "top"))
        w.set(gx, y0 + 3, CZ + 1, st("smooth_sandstone_stairs", "south", "top"))
        w.set(gx, y0 + 4, CZ, "chiseled_sandstone")
        w.set(gx, y0 - 1, CZ - 1, "cut_sandstone")
        w.set(gx, y0 - 1, CZ + 1, "cut_sandstone")
        w.set(gx, y0 - 1, CZ, "smooth_quartz")
    # the hall's lamps, and one each side of the quay gate
    for z in (z1, z2):
        kit.sconce(w, x1, BOTTOM + 2, z, "east")
    for z in (z1 - 1, z2 + 1):
        kit.sconce(w, x2 + 3, BOTTOM + 2, z, "east")
    # the top: a landing under a copper canopy before the west gate
    lx1, lx2 = x1 - 7, x1 - 2
    kit.air(w, lx1, TOP, z1 - 1, lx2, TOP + 6, z2 + 1)
    for x in range(lx1, lx2 + 1):
        for z in range(z1 - 1, z2 + 2):
            edge = x == lx1 or z in (z1 - 1, z2 + 1)
            kit.box(w, x, TOP - 3, z, x, TOP - 2, z, "smooth_sandstone")
            w.set(x, TOP - 1, z, "smooth_quartz" if edge else ("polished_tuff" if (x + z) % 2 else "tuff_bricks"))
    for z in (z1 - 1, z2 + 1):
        kit.box(w, lx1 + 2, TOP, z, lx1 + 2, TOP + 3, z, "quartz_pillar[axis=y]")
        w.set(lx1 + 2, TOP, z, "chiseled_quartz_block")
        kit.box(w, lx2, TOP, z, lx2, TOP + 3, z, "quartz_pillar[axis=y]")
        w.set(lx2, TOP, z, "chiseled_quartz_block")
    copper = "waxed_oxidized_cut_copper"
    for x in range(lx1 + 1, lx2 + 1):
        for z in range(z1 - 2, z2 + 3):
            rim = x == lx1 + 1 or z in (z1 - 2, z2 + 2)
            w.set(x, TOP + 4, z, slab(copper + "_slab") if rim else copper)
    for z in range(z1, z2 + 1):
        if abs(z - CZ) <= 2:
            for x in range(lx1 + 3, lx2):
                w.set(x, TOP + 5, z, slab(copper + "_slab"))
    for z in (CZ - 3, CZ + 3):
        kit.hang(w, lx1 + 4, TOP + 3, z)
    decor.add(w, "bench", lx1 + 3, TOP, z1 - 1, yaw=0)
    decor.add(w, "bench", lx1 + 3, TOP, z2 + 1, yaw=180)
    log("lift: the shaft cleared for the cage of displays, gates east at the quay and west at the top, "
        "a canopy over the top landing")


def ship_lines(w, log=print):
    """The cog's two hawsers were runs of chain blocks. They are rope now: the mooring line of the world props
    (the one the ferry of Morningbell lies on), hanging through between the pier's head and her side."""
    import isles
    cx, cy, cz, _rot = isles.SHIP
    names = w.names()
    chain = np.array([n == "chain" for n in names])
    lines = 0
    for z in range(cz - 18, cz + 19):
        for y in range(cy, cy + 6):
            row = chain[w.blocks[y - core.Y0, z - core.Z0, cx - 45 - core.X0:cx - core.X0]]
            xs = np.nonzero(row)[0]
            if len(xs) < 6 or xs[-1] - xs[0] + 1 != len(xs):
                continue
            if "axis=x" not in w.get(int(xs[0]) + cx - 45, y, z):
                continue
            x1, x2 = int(xs[0]) + cx - 45, int(xs[-1]) + cx - 45
            kit.air(w, x1, y, z, x2, y, z)
            decor.rope(w, (x1 - 0.1, y + 0.55, z + 0.5), (x2 + 1.1, y + 0.6, z + 0.5), sag=0.9, thick=1.2)
            lines += 1
    log("ship: %d hawsers of chain became rope" % lines)


def customs(w, log=print):
    """The Customs House is the first building one walks to from the ferry, and its side to the quay was a bare
    wall under a gable nobody had closed (one looked into the roof). It gets a side like its front: a grey base
    as the great wall has, engaged columns, windows with sills, the band between the floors, a frieze, and a
    pediment with a window in it. Before the door a lane between rope and bollards, as a customs has."""
    E, Z1, Z2 = 147, -30, -16
    # the gable, closed: the wall goes up into the roof
    filled = 0
    for k, y in enumerate(range(82, 89)):
        for z in range(Z1 + 1 + k, Z2 - k):
            if w.is_air(E, y, z):
                w.set(E, y, z, "cut_sandstone" if z in (Z1 + 1 + k, Z2 - 1 - k) else "smooth_sandstone")
                filled += 1
    for y in (84, 85):
        for z in (-24, -23, -22):
            w.set(E, y, z, "glass_pane")
    w.set(E, 86, -23, "chiseled_sandstone")
    for z in (-24, -23, -22):
        if w.is_air(E + 1, 83, z):
            w.set(E + 1, 83, z, kit.slab("smooth_sandstone_slab", top=True))
    # the pediment's foot and the frieze under it
    for z in range(Z1, Z2 + 1):
        w.set(E, 81, z, "chiseled_sandstone")
    for z in range(Z1 + 1, Z2):
        if w.is_air(E + 1, 82, z) and z not in (-24, -23, -22):
            w.set(E + 1, 82, z, st("smooth_sandstone_stairs", "west", "top"))
    # the band between the floors, as on the front
    for z in range(Z1, Z2 + 1):
        if w.is_air(E + 1, 77, z):
            w.set(E + 1, 77, z, st("smooth_sandstone_stairs", "west", "top"))
    # windows: three below, three above, a sill under each
    for y0, sill in ((75, 74), (79, 78)):
        for z in (-27, -23, -19):
            for y in (y0, y0 + 1):
                w.set(E, y, z, "glass_pane")
            if y0 == 75 and w.is_air(E + 1, sill, z):
                w.set(E + 1, sill, z, kit.slab("smooth_sandstone_slab", top=True))
    # engaged columns between the windows: a chiseled foot and head, a shaft of wall
    for z in (-29, -25, -21, -17):
        if all(w.is_air(E + 1, y, z) for y in (73, 74, 75, 76)):
            w.set(E + 1, 73, z, "chiseled_sandstone")
            w.set(E + 1, 74, z, "sandstone_wall")
            w.set(E + 1, 75, z, "sandstone_wall")
            w.set(E + 1, 76, z, "chiseled_sandstone")
    # the grey base: the side, and the front save the door's own bay (its lamp hangs there)
    for z in range(Z1, Z2 + 1):
        w.set(E, 73, z, "polished_andesite" if z in (Z1, Z2) else "stone_bricks")
    for x in range(133, E):
        if x in (138, 139, 140, 141):
            continue
        if w.name(x, 73, Z2) in ("smooth_sandstone", "cut_sandstone", "chiseled_sandstone", "calcite"):
            w.set(x, 73, Z2, "stone_bricks")
    # the lane before the door: bollards and rope either side, a tub at its mouth
    y = DECK + 1
    for x in (137, 142):
        posts = [(x + 0.5, -12.5), (x + 0.5, -9.5), (x + 0.5, -6.5)]
        for fx, fz in posts:
            decor.put(w, "bollard", fx, y, fz, yaw=0, light=0, posts=False)
        for (ax, az), (bx, bz) in zip(posts, posts[1:]):
            decor.rope(w, (ax, y + 0.78, az), (bx, y + 0.78, bz), sag=0.22, thick=0.8)
    for x in (136, 143):
        if w.is_air(x, y, -14) and not w.is_air(x, y - 1, -14):
            decor.add(w, "planter", x, y, -14, yaw=0)
    log("quay: the Customs House's side to the quay (gable closed with %d blocks, columns, six windows, a base), "
        "a lane of rope before its door" % filled)


HUT = (149, 12, 155, 19)        # the Ferryman's hut: its walls (x1, z1, x2, z2), one floor, y 73..75


def hut(w, log=print):
    """The Ferryman's hut was boards between its posts. It is a framed house like the town's now: plaster between
    the posts over its stone foot; under the porch a bench and a tub. Posts, door, panes, roof and the room stay."""
    x1, z1, x2, z2 = HUT
    n = 0
    for y in (DECK + 2, DECK + 3):
        for z in range(z1, z2 + 1):
            for x in range(x1, x2 + 1):
                if (x in (x1, x2) or z in (z1, z2)) and w.name(x, y, z) == "dark_oak_planks":
                    w.set(x, y, z, "calcite")
                    n += 1
    # both gables stood open under the roof (one looked into it): framed and plastered like the walls
    g = 0
    for x in (x1, x2):
        for k, y in enumerate((DECK + 5, DECK + 6, DECK + 7)):
            for z in range(z1 + 1 + k, z2 - k):
                if w.is_air(x, y, z):
                    w.set(x, y, z, kit.log("stripped_spruce_log") if z in (15, 16) else "calcite")
                    g += 1
    n += g
    y = DECK + 1
    if w.is_air(150, y, 11) and w.is_air(150, y + 1, 11):
        decor.add(w, "bench", 150, y, 11, yaw=180)
    if w.is_air(154, y, 11) and w.is_air(154, y + 1, 11):
        decor.add(w, "planter", 154, y, 11, yaw=0)
    log("quay: the Ferryman's hut plastered between its posts and in its gables (%d cells), a bench and a tub "
        "under the porch" % n)


def build(w, log=print):
    ship_lines(w, log)
    moorings(w, log)
    paving(w, log)
    landing(w, log)
    customs(w, log)
    hut(w, log)
    lift(w, log)
