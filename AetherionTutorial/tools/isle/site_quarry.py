"""The Old Quarry, cut in benches into the escarpment.

Real stone lives only here (the server lets players break STONE and ores anywhere, and grows them back), so
the quarry is where mining is learnt: fresh grey stone on every bench, a coal seam along the north face, a
little copper, and an iron vein that the first pickaxe cannot bite. Itzz_Aspect's timber jib crane (library.py)
stands in a notch cut into the north-east rim and reaches south out over the pit, seen side-on from the way in
and from the falls stair; the masons' lodge (Bauhuette) stands beside the way in. (A self-made treadwheel crane
stood on the floor until 2026-11-30.) The benches wander (terrain.py); spoil heaps, a timber scaffold up the north
wall and the cart track from the coal seam to the tip (see _track) make it a place where work goes on.
"""
import math

import numpy as np

import layout as L
from build import Canvas, Mix, RoofMat, mix_set, stair, slab, lantern_post, disc
from noise import hash01, value

QX, QZ = L.QUARRY
G = L.QUARRY_Y
# spoil heaps (x, z, half length x, half length z, height): one tipped against the south-west benches on the floor,
# one outside, on the slope below the way out
SPOIL = [(-36, -11, 3.5, 2.5, 3), (-29, -3, 4.5, 3.0, 3)]
SPOIL_MIX = Mix([("gravel", 4), ("cobblestone", 2.5), ("andesite", 1.5), ("tuff", 1.2), ("stone", 1)], scale=2.2,
                seed=709)
ROOF = RoofMat("spruce", "dark_oak", 0.25, ridge="dark_oak", seed=701)
CRANE_ROT = 0                       # the jib reaches south, out over the pit
CRANE_X0, CRANE_Z0 = -21, -42       # min corner: the base x -21..-17, z -39..-35, the mast at (-19, -37)
CRANE_Y = 79                        # the rim: the base's lowest layer sits in its top layer


def prepare(t):
    import sites
    sites.clear_disc(t, QX, QZ, 24)
    sites.level_box(t, -21, -9, -12, -4, G, 2)           # the lodge stands on the apron south-east of the floor
    _crane_notch(t)


def _crane_notch(t):
    """The crane's pad: the rim cut back into the slope behind it (lowered only, never raised, so the benches
    below keep their shape), its sides easing up two blocks a step; no tree in the crane's way."""
    import sites
    x1, z1, x2, z2 = CRANE_X0 - 1, CRANE_Z0 + 2, CRANE_X0 + 5, CRANE_Z0 + 7
    for z in range(z1 - 3, z2 + 1):
        for x in range(x1 - 3, x2 + 4):
            if not t.inb(x, z):
                continue
            zi, xi = z - L.Z0, x - L.X0
            d = max(x1 - x, 0, x - x2, z1 - z, 0)
            top = CRANE_Y + 2 * d
            if t.land[zi, xi] and int(t.H[zi, xi]) > top:
                t.H[zi, xi] = top
    sites.clear_box(t, CRANE_X0 - 2, CRANE_Z0 - 2, CRANE_X0 + 6, CRANE_Z0 + 17)


def build(w, t):
    c = Canvas(w, 0, 0, 0)
    _stone(w, t)
    _seams(c, t)
    _crane(c)
    _lodge(c)
    _clutter(c, t)
    _spoil(c, t)
    _scaffold(c, t)
    _track(c, t)
    # 2026-11-30 (Robb: "pack ihn mal eher paar blöcke weiter nach vorne. das er quasi wirklich am minen eingang ist"):
    # on the floor where the way comes down into the quarry, facing whoever comes down it (was 7 blocks south by
    # the lodge, behind the end of the bank, turned away)
    c.mark("grett", -20, G + 1, -17, yaw=-100)
    c.mark("quarry_floor", QX, G + 1, QZ)


def _stone(w, t):
    """Every surface of the cut becomes fresh stone, with rubble on the floor."""
    stone = "stone"
    zs, xs = np.nonzero(t.quarry)
    for zi, xi in zip(zs.tolist(), xs.tolist()):
        x, z = xi + L.X0, zi + L.Z0
        h = int(t.H[zi, xi])
        for y in range(h - 3, h + 1):
            w.set(x, y, z, stone)
        if h == G:
            r = float(hash01(x, 0, z, 703))
            patch = float(value(x, z, 3.0, 705))
            if patch > 0.74:
                w.set(x, h, z, "gravel")
            elif r < 0.07:
                w.set(x, h, z, "cobblestone")
    # the walls of the cut next to it: face them in stone too, so no andesite shows inside the bowl
    for zi, xi in zip(zs.tolist(), xs.tolist()):
        for dz, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            a, b = zi + dz, xi + dx
            if 0 <= a < L.SZ and 0 <= b < L.SX and not t.quarry[a, b] and t.land[a, b]:
                hn, hq = int(t.H[a, b]), int(t.H[zi, xi])
                if hn > hq:
                    for y in range(hq + 1, min(hn, hq + 4) + 1):
                        if w.name(b + L.X0, y, a + L.Z0) not in ("air", "grass_block", "dirt"):
                            w.set(b + L.X0, y, a + L.Z0, stone)


def _face_cells(t, level):
    """Columns of the bench that stands directly over the given level (their side faces that level)."""
    out = []
    zs, xs = np.nonzero(t.quarry)
    for zi, xi in zip(zs.tolist(), xs.tolist()):
        if int(t.H[zi, xi]) != level + 3:
            continue
        for dz, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            a, b = zi + dz, xi + dx
            if 0 <= a < L.SZ and 0 <= b < L.SX and t.quarry[a, b] and int(t.H[a, b]) == level:
                out.append((xi + L.X0, zi + L.Z0))
                break
    return out


def _seams(c, t):
    face = _face_cells(t, G)                  # the first bench: its wall rises from the floor
    north = sorted([p for p in face if p[1] < QZ - 3], key=lambda p: p[0])
    west = sorted([p for p in face if p[0] < QX - 5 and p[1] >= QZ - 3], key=lambda p: p[1])
    coal = []
    for i, (x, z) in enumerate(north):
        if 2 <= i < len(north) - 2:
            c.set(x, G + 1, z, "coal_ore")
            if i % 5 != 4:
                c.set(x, G + 2, z, "coal_ore")
            coal.append((x, z))
    for (x, z) in north[-2:]:
        c.set(x, G + 1, z, "copper_ore")
        c.set(x, G + 2, z, "copper_ore" if (x + z) % 2 else "stone")
    iron = west[1:4] if len(west) >= 4 else west
    for (x, z) in iron:
        c.set(x, G + 1, z, "iron_ore")
        c.set(x, G + 2, z, "iron_ore")
        c.set(x, G + 3, z, "iron_ore" if (x + z) % 2 == 0 else "stone")
    if coal:
        mx, mz = coal[len(coal) // 2]
        c.mark("coal_seam", mx, G + 1, mz + 1)
    if iron:
        mx, mz = iron[len(iron) // 2]
        c.mark("iron_vein", mx + 1, G + 1, mz)
    # a second small seam on the second bench for those who climb
    upper = sorted([p for p in _face_cells(t, G + 3) if p[1] < QZ - 6], key=lambda p: p[0])
    for (x, z) in upper[3:7]:
        c.set(x, G + 4, z, "coal_ore")


def _crane(c):
    """Itzz_Aspect's jib crane on the west rim: the counterweight over the slope behind, the pallet out over the
    benches."""
    import builds
    import library
    b = library.get("crane")
    box = builds.paste(c.w, b, CRANE_X0, CRANE_Y, CRANE_Z0, rot=CRANE_ROT, air=False)
    builds.ground_under(c.w, box, fill="stone_bricks")
    mx, mz = builds._local_to_world(b, CRANE_ROT, *library.CRANE_MAST)
    c.mark("crane", CRANE_X0 + mx, CRANE_Y + 1, CRANE_Z0 + mz)


def _lodge(c):
    """The masons' lodge: an open shed with a workbench, a stonecutter and dressed blocks."""
    x1, x2, z1, z2 = -20, -13, -8, -5
    y = G + 1
    for (x, z) in ((x1, z1), (x2, z1), (x1, z2), (x2, z2), ((x1 + x2) // 2, z1)):
        for yy in range(y, y + 3):
            c.set(x, yy, z, "stripped_spruce_log[axis=y]")
    for x in range(x1 - 1, x2 + 2):
        c.set(x, y + 3, z1 - 1, stair(ROOF.pick(x, y + 3, z1 - 1), "south"))
        c.set(x, y + 3, z1, "spruce_planks")
        for i, z in enumerate(range(z1 + 1, z2 + 2)):
            c.set(x, y + 3 - (i + 1) // 2, z, slab(ROOF.pick(x, y, z), top=(i % 2 == 0)))
    for x in range(x1 + 1, x2):
        c.set(x, y, z1, "cobblestone_wall" if x % 3 else "stone_brick_wall")
    c.set(x1 + 1, y, z1 + 1, "stonecutter[facing=south]")
    c.set(x1 + 2, y, z1 + 1, "barrel[facing=up]")
    c.set(x2 - 1, y, z1 + 1, "stone_bricks")
    c.set(x2 - 1, y + 1, z1 + 1, "stone_brick_slab[type=bottom]")
    c.set(x2 - 2, y, z1 + 1, "chiseled_stone_bricks")
    c.set(x2 - 1, y, z1 + 2, "stone_brick_stairs[facing=west,half=bottom]")
    c.set((x1 + x2) // 2, y + 2, z1 + 1, "lantern[hanging=true]")
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            if c.name(x, G, z) in ("grass_block", "dirt"):
                c.set(x, G, z, "gravel" if (x * 3 + z) % 4 else "coarse_dirt")


def _clutter(c, t):
    y = G + 1
    # cut blocks waiting on the floor, a ladder up the first bench, lamps
    for (x, z, b) in ((QX + 3, QZ + 4, "stone_bricks"), (QX + 4, QZ + 4, "stone_bricks"), (QX + 3, QZ + 5, "stone"),
                      (QX - 2, QZ + 5, "cobblestone"), (QX + 5, QZ - 1, "smooth_stone_slab[type=bottom]")):
        if c.is_air(x, y, z) and t.h(x, z) == G:
            c.set(x, y, z, b)
    c.set(QX + 3, y + 1, QZ + 4, "stone_brick_slab[type=bottom]")
    face = _face_cells(t, G)
    east = sorted([p for p in face if p[0] > QX + 4], key=lambda p: p[1])
    if east:
        x, z = east[len(east) // 2]
        if t.h(x - 1, z) == G:
            for yy in range(G + 1, G + 4):
                c.set(x - 1, yy, z, "ladder[facing=west]")
    lantern_post(c, QX + 9, y, QZ + 6, 3, "spruce")
    lantern_post(c, QX - 1, y, QZ + 7, 3, "spruce")


def _spoil(c, t):
    """Heaps of what the benches gave and nobody wanted: gravel, broken cobble, a few odd blocks."""
    for (cx, cz, rx, rz, top) in SPOIL:
        for dz in range(-int(rz) - 1, int(rz) + 2):
            for dx in range(-int(rx) - 1, int(rx) + 2):
                x, z = cx + dx, cz + dz
                d = (dx / rx) ** 2 + (dz / rz) ** 2 + (float(hash01(x, 1, z, 707)) - 0.5) * 0.35
                if d >= 1 or not t.inb(x, z):
                    continue
                zi, xi = z - L.Z0, x - L.X0
                if t.path[zi, xi] or t.stream[zi, xi] or not t.land[zi, xi]:
                    continue
                g = int(t.H[zi, xi])
                for y in range(g + 1, g + 1 + int(round(top * (1 - d) ** 0.7))):
                    if not c.is_air(x, y, z) and c.name(x, y, z) not in ("short_grass", "fern", "dandelion", "poppy"):
                        break
                    c.set(x, y, z, SPOIL_MIX.at(x, y, z))


def _scaffold(c, t):
    """A timber scaffold against a wall of the cut: two posts, a plank stage with a railing, a lantern under it, a
    ladder up beside it. Against the second bench's wall if one has room, else against the first."""
    for level in (G + 3, G):
        y = level + 1
        cells = set(_face_cells(t, level))
        for (fx, fz), facing in (((0, 1), "south"), ((1, 0), "east"), ((-1, 0), "west"), ((0, -1), "north")):
            ax, az = (1, 0) if fx == 0 else (0, 1)
            rail = "spruce_fence[east=true,west=true]" if ax else "spruce_fence[north=true,south=true]"
            for (x0, z0) in sorted(cells):
                run = [(x0 + ax * i, z0 + az * i) for i in range(3)]
                if not all(p in cells for p in run):
                    continue
                near = [(x + fx, z + fz) for x, z in run]
                far = [(x + 2 * fx, z + 2 * fz) for x, z in run]
                wall = (x0 + ax * 3, z0 + az * 3)
                ladder = (wall[0] + fx, wall[1] + fz)
                if not all(t.h(x, z) == level and c.is_air(x, y, z) and c.is_air(x, y + 2, z)
                           for x, z in near + far + [ladder]):
                    continue
                if t.h(*wall) != level + 3 or any(c.name(x, level + k, z) != "stone" for x, z in run + [wall]
                                                  for k in (1, 2)):
                    continue                          # the ladder needs its wall; keep clear of the seams
                for x, z in (far[0], far[2]):
                    for yy in range(y, y + 3):
                        c.set(x, yy, z, "stripped_spruce_log[axis=y]")
                for x, z in near:
                    c.set(x, y + 1, z, "spruce_slab[type=top]")
                c.set(far[1][0], y + 2, far[1][1], rail)
                c.set(near[1][0], y, near[1][1], "lantern[hanging=true]")
                c.set(far[1][0], y, far[1][1], "barrel[facing=up]")
                for yy in range(y, y + 3):
                    c.set(ladder[0], yy, ladder[1], "ladder[facing=%s]" % facing)
                return (x0, z0, level)
    return None


# The cart track (2026-12-01; the first one was an L of rails from nowhere to a single wall stone, Robb: "sieht echt
# komisch und falsch aus"). Now it is a piece of the works: it starts at the coal face in the seam's notch, runs
# south out of it, bends east and ends at the tip in the north-east corner of the floor, under the crane's reach,
# where the coal is tipped onto a timber stage. The rails lie in a bed of gravel; a real cart with a load of coal
# rolls along it, there and back (the plugin: QuarryCart, between the marks cart_a and cart_b).
TRACK_X = -31                       # the leg out of the notch runs south along this x
TRACK_Z = -25                       # the leg across the floor runs east along this z
TRACK_N = -32                       # its north end, at the coal face
TRACK_E = -21                       # its east end, at the tip
BED = Mix([("gravel", 5), ("coarse_dirt", 1.5), ("cobblestone", 1)], scale=1.8, seed=711)


def _track(c, t):
    """Lays the track if the floor is where it was planned (a changed quarry keeps its floor free rather than get
    half a track). Returns the number of rails."""
    route = [(TRACK_X, z, "north_south") for z in range(TRACK_N, TRACK_Z)] + [(TRACK_X, TRACK_Z, "north_east")] + \
        [(x, TRACK_Z, "east_west") for x in range(TRACK_X + 1, TRACK_E + 1)]
    for (x, z, _shape) in route + [(TRACK_E + 1, TRACK_Z, "")]:
        if not t.inb(x, z) or t.h(x, z) != G or not c.is_air(x, G + 1, z) or t.path[z - L.Z0, x - L.X0]:
            return 0
    y = G + 1
    for (x, z, shape) in route:
        c.set(x, G, z, "gravel")
        c.set(x, y, z, "rail[shape=%s]" % shape)
        # the bed spills a little to both sides
        for (dx, dz) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            nx, nz = x + dx, z + dz
            if t.inb(nx, nz) and t.h(nx, nz) == G and c.name(nx, G, nz) == "stone" and c.is_air(nx, y, nz) \
                    and hash01(nx, 2, nz, 713) < 0.45:
                mix_set(c, nx, G, nz, BED)
    # the buffer at the tip: a baulk across the rails between two posts
    bx = TRACK_E + 1
    c.set(bx, y, TRACK_Z, "stripped_spruce_log[axis=z]")
    for dz in (-1, 1):
        if t.h(bx, TRACK_Z + dz) == G and c.is_air(bx, y, TRACK_Z + dz):
            c.set(bx, y, TRACK_Z + dz, "spruce_fence")
    # the tip: a timber stage north of the rail's end, coal heaped on it, a barrel and a basket beside it
    stage = [(x, z) for x in range(TRACK_E - 1, TRACK_E + 2) for z in (TRACK_Z - 2, TRACK_Z - 1)]
    if all(t.h(x, z) == G and c.is_air(x, y, z) for (x, z) in stage):
        for (x, z) in stage:
            c.set(x, y, z, "spruce_slab[type=bottom]")
        c.set(TRACK_E, y, TRACK_Z - 2, "coal_block")
        c.set(TRACK_E + 1, y, TRACK_Z - 2, "coal_block")
        c.set(TRACK_E + 1, y + 1, TRACK_Z - 2, "black_carpet")
        c.set(TRACK_E - 1, y, TRACK_Z - 2, "barrel[facing=up]")
        c.set(TRACK_E + 1, y, TRACK_Z - 1, "composter")
    # the loading end, in the notch: a heap of coal waiting beside the rail, a shovel's worth spilled on the floor
    for (x, z, block) in ((TRACK_X - 1, TRACK_N + 1, "coal_block"), (TRACK_X + 1, TRACK_N + 2, "barrel[facing=up]")):
        if t.h(x, z) == G and c.is_air(x, y, z):
            c.set(x, y, z, block)
    if t.h(TRACK_X - 1, TRACK_N + 2) == G and c.is_air(TRACK_X - 1, y, TRACK_N + 2):
        c.set(TRACK_X - 1, y, TRACK_N + 2, "black_carpet")
    c.mark("cart_a", TRACK_X, y, TRACK_N)
    c.mark("cart_b", TRACK_E, y, TRACK_Z)
    return len(route)
