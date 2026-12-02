"""The Old Quarry, cut in benches into the escarpment.

Real stone lives only here (the server lets players break STONE and ores anywhere, and grows them back), so
the quarry is where mining is learnt: fresh grey stone on every bench, a coal seam along the north face, a
copper seam at its east end under the crane, and an iron vein that the first pickaxe cannot bite (the Mining Pickaxe
from eight coal takes the copper, and the copper's Mining Armour takes the iron). Itzz_Aspect's timber jib crane (library.py)
stands in a notch cut into the north-east rim and reaches south out over the pit, seen side-on from the way in
and from the falls stair; the masons' lodge (Bauhuette) stands beside the way in. (A self-made treadwheel crane
stood on the floor until 2026-11-30.) The benches wander (terrain.py); spoil heaps, a timber scaffold up the north
wall and the cart track from the coal seam to the tip (see _track) make it a place where work goes on.
"""
import math

import numpy as np

import layout as L
from build import Canvas, Mix, RoofMat, mix_set, stair, slab, lantern_post, disc, gable_roof
from noise import hash01, value

QX, QZ = L.QUARRY
G = L.QUARRY_Y
# spoil heaps (x, z, half length x, half length z, height): one tipped against the south-west benches on the floor,
# one outside, on the slope below the way out
SPOIL = [(-36, -11, 3.5, 2.5, 3), (-29, -3, 4.5, 3.0, 3)]
COPPER_CELLS = 6                    # the east end of the north face (see _seams)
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
    _works(c, t)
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
    # 2026-12-02 (Robb: "mach doch meinetwegen auch noch ein bisschen Kupfer hin, dann kann man sich halt die erste
    # Rüstung machen"): the east end of the north face, under the crane, is a copper seam two blocks high (was two
    # cells and a half in the corner). Copper makes the Mining Armour, and its chestplate on top of the Mining Pickaxe
    # reaches iron, so the island has its own way from coal to iron.
    copper = north[-COPPER_CELLS:]
    coal = []
    for i, (x, z) in enumerate(north):
        if 2 <= i < len(north) - COPPER_CELLS:
            c.set(x, G + 1, z, "coal_ore")
            if i % 5 != 4:
                c.set(x, G + 2, z, "coal_ore")
            coal.append((x, z))
    for (x, z) in copper:
        c.set(x, G + 1, z, "copper_ore")
        c.set(x, G + 2, z, "copper_ore")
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
    """The masons' lodge (Bauhuette): a timber-framed open workshop under a gabled shingle roof.

    2026-12-02 (Robb, the wooden thing next to the mine: "das geht sicherlich WESENTLICH besser"): it was four
    orange posts under a lean-to of slabs with a low cobble wall, which read as a heap of beams. Now dark posts on the
    corners and in the middle of the long sides carry spruce beams that run out past them, with knee braces that
    make arches between the posts; a weathered gable roof with an overhang sits on them; the back and the east end
    have a stone foot and a plank wall up to the braces; inside, on a dressed stone floor, a stonecutter, a
    grindstone, a block being worked and a barrel; two lanterns hang under the ridge. Open towards the quarry (north)
    and the way down (west), so whoever passes looks in. tools/isle/lodge_cells.py turns the change into cells for
    the live isle."""
    x1, x2, z1, z2 = -20, -13, -8, -5
    xm = -17                                          # the middle posts of the long sides
    y = G + 1
    beam = y + 3
    post = "stripped_dark_oak_log[axis=y]"
    # the floor: dressed stone inside, a border of stone bricks
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            if c.name(x, G, z) in ("grass_block", "dirt", "gravel", "coarse_dirt"):
                edge = x in (x1, x2) or z in (z1, z2)
                c.set(x, G, z, "stone_bricks" if edge else "polished_andesite")
    # posts
    for (x, z) in ((x1, z1), (xm, z1), (x2, z1), (x1, z2), (xm, z2), (x2, z2)):
        for yy in range(y, beam):
            c.set(x, yy, z, post)
    # beams: along the long sides past the end posts, across the ends between them
    for z in (z1, z2):
        for x in range(x1 - 1, x2 + 2):
            c.set(x, beam, z, "stripped_spruce_log[axis=x]")
    for x in (x1, x2):
        for z in range(z1 + 1, z2):
            c.set(x, beam, z, "stripped_spruce_log[axis=z]")
    # knee braces under the beams: an arch in every bay
    for z in (z1, z2):
        for (x, facing) in ((x1 + 1, "west"), (xm - 1, "east"), (xm + 1, "west"), (x2 - 1, "east")):
            c.set(x, beam - 1, z, stair("spruce", facing, top=True))
    for x in (x1, x2):
        c.set(x, beam - 1, z1 + 1, stair("spruce", "north", top=True))
        c.set(x, beam - 1, z2 - 1, stair("spruce", "south", top=True))
    # the back (south) and the east end: a stone foot, planks up to the braces
    for x in range(x1 + 1, x2):
        if x == xm:
            continue
        c.set(x, y, z2, "mossy_stone_bricks" if hash01(x, y, z2, 731) < 0.3 else "stone_bricks")
        c.set(x, y + 1, z2, "spruce_planks")
    for z in range(z1 + 1, z2):
        c.set(x2, y, z, "mossy_stone_bricks" if hash01(x2, y, z, 731) < 0.3 else "stone_bricks")
        c.set(x2, y + 1, z, "spruce_planks")
    # the roof: weathered shingles, an overhang all round, the gable ends closed in planks
    gable_roof(c, x1, z1, x2, z2, beam + 1, ROOF, "x", overhang=1, gable_fill=lambda gx, gy, gz: "spruce_planks")
    # the work inside
    c.set(x2 - 1, y, z2 - 1, "stonecutter[facing=west]")
    c.set(x2 - 1, y, z1 + 1, "grindstone[face=floor,facing=north]")
    c.set(xm, y, z2 - 1, "chiseled_stone_bricks")
    c.set(xm + 1, y, z2 - 1, "stone_bricks")
    c.set(xm + 1, y + 1, z2 - 1, "stone_brick_slab[type=bottom]")
    c.set(xm + 2, y, z2 - 1, "stone_brick_stairs[facing=north,half=bottom]")
    c.set(x1 + 1, y, z2 - 1, "barrel[facing=up]")
    c.set(x1 + 2, y, z2 - 1, "smooth_stone_slab[type=bottom]")
    # dressed blocks waiting under the west overhang
    c.set(x1 - 1, y, z2, "stone_bricks")
    c.set(x1 - 1, y + 1, z2, "stone_brick_slab[type=bottom]")
    c.set(x1 - 1, y, z2 - 1, "stone_brick_slab[type=bottom]")
    # two lanterns under the ridge
    for x in (xm - 1, xm + 2):
        c.set(x, beam + 1, z1 + 1, "lantern[hanging=true]")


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


# The cart track. 2026-12-01 morning: an L of vanilla rails from nowhere to a single wall stone ("sieht echt komisch
# und falsch aus"); 2026-12-01 03:00: real rails and a minecart; since round 4 (Robb: "ein Custom-Prop-Modell fuer die
# Mine, beziehungsweise fuer das Kart und die Schienen ... vielleicht mit einem NPC, der da ein bisschen Arbeit
# vollbringt") a line of the island's own track props in a bed of gravel. It starts deep in an adit, a timber-framed
# tunnel driven into the north face at the end of the seam's notch, runs south out of the notch, bends east in one
# smooth curve and ends at a buffer, behind it the coal bunker under the crane. The plugin (QuarryWorks) runs the
# cart along the same line, its load heaped in it, with Dobb the miner pushing it, and the line is in isle.json
# ("lines": {"cart": [[x, y, z], ...]}).
LINE_X = -30.5                      # the line's leg out of the adit and the notch (the middle of the cells x = -31)
LINE_Z = -24.5                      # its leg across the floor (the middle of the cells z = -25)
LINE_N = -37.5                      # where it starts, at the face inside the adit
LINE_E = -21.0                      # where it ends, at the buffer
BEND = 2.5                          # the radius of its curve
ADIT_Z1, ADIT_Z2 = -38, -33         # the adit: from its face (north) to its mouth in the notch's end wall
ADIT_X1, ADIT_X2 = -32, -30
BED = Mix([("gravel", 5), ("coarse_dirt", 1.5), ("cobblestone", 1)], scale=1.8, seed=711)


def line_points(step=0.25):
    """The middle of the track from the face in the adit to the buffer, as (x, z) points `step` apart."""
    pts = []
    z = LINE_N
    bend_z = LINE_Z - BEND
    while z < bend_z:
        pts.append((LINE_X, z))
        z += step
    cx, cz = LINE_X + BEND, bend_z
    n = max(4, int(round(math.pi / 2 * BEND / step)))
    for k in range(n + 1):
        a = math.pi - (math.pi / 2) * k / n
        pts.append((cx + BEND * math.cos(a), cz + BEND * math.sin(a)))
    x = LINE_X + BEND + step
    while x <= LINE_E + 1e-6:
        pts.append((x, LINE_Z))
        x += step
    return pts


def _along(pts, spacing):
    """Points every `spacing` blocks along a polyline, each with the direction of travel there."""
    out = []
    want = 0.0
    run = 0.0
    for (ax, az), (bx, bz) in zip(pts, pts[1:]):
        seg = math.hypot(bx - ax, bz - az)
        while run + seg >= want and seg > 0:
            t = (want - run) / seg
            out.append((ax + (bx - ax) * t, az + (bz - az) * t, (bx - ax) / seg, (bz - az) / seg))
            want += spacing
        run += seg
    return out


def _adit(c, t):
    """The adit: three wide, three high, driven north into the face; timber sets every two blocks, a timber portal
    with a little roof where it opens into the notch, lanterns on brackets inside, the coal face at its end."""
    import decor
    y = G + 1
    for z in range(ADIT_Z1, ADIT_Z2 + 1):
        for x in range(ADIT_X1, ADIT_X2 + 1):
            for yy in range(y, y + 3):
                c.set(x, yy, z, "air")
            c.set(x, G, z, "stone")
        for x in (ADIT_X1 - 1, ADIT_X2 + 1):
            for yy in range(y, y + 3):
                if c.is_air(x, yy, z):
                    c.set(x, yy, z, "stone")
        for x in range(ADIT_X1 - 1, ADIT_X2 + 2):
            if c.is_air(x, y + 3, z):
                c.set(x, y + 3, z, "stone" if z <= ADIT_Z2 - 2 else "spruce_planks")
    # the face at its end: coal in the stone
    for x in range(ADIT_X1, ADIT_X2 + 1):
        for yy in range(y, y + 3):
            c.set(x, yy, ADIT_Z1 - 1, "coal_ore" if (x + yy) % 3 else "deepslate_coal_ore")
    # timber sets: two posts and a cap, every two blocks
    for z in range(ADIT_Z2 - 1, ADIT_Z1, -2):
        for x in (ADIT_X1, ADIT_X2):
            for yy in (y, y + 1):
                c.set(x, yy, z, "stripped_spruce_log[axis=y]")
        for x in range(ADIT_X1, ADIT_X2 + 1):
            c.set(x, y + 2, z, "stripped_spruce_log[axis=x]")
    # the portal: posts beside the opening, a lintel, a little roof of planks and stairs over the mouth
    z = ADIT_Z2
    for x in (ADIT_X1 - 1, ADIT_X2 + 1):
        for yy in range(y, y + 3):
            c.set(x, yy, z, "stripped_dark_oak_log[axis=y]")
    for x in range(ADIT_X1 - 1, ADIT_X2 + 2):
        c.set(x, y + 3, z, "stripped_dark_oak_log[axis=x]")
        c.set(x, y + 4, z + 1, stair("spruce", "north"))
        c.set(x, y + 4, z, "spruce_planks")
        c.set(x, y + 4, z - 1, stair("spruce", "south"))
    for x in (ADIT_X1 - 2, ADIT_X2 + 2):
        if c.is_air(x, y + 3, z + 1):
            c.set(x, y + 3, z + 1, stair("spruce", "east" if x > ADIT_X2 else "west"))
    # lanterns on brackets on the west wall between the sets
    for zz in (ADIT_Z2 - 2, ADIT_Z1 + 1):
        wx, wy, wz = c.at(ADIT_X1, y + 1, zz)
        decor.lamp_wall(c.w, wx, wy, wz, back="west")
    c.mark("adit", ADIT_X1 + 1, y, ADIT_Z2, yaw=0)
    return True


def _track(c, t):
    """Lays the track, the buffer and the bunker if the floor is where it was planned (a changed quarry keeps its
    floor free rather than get half a track). Returns the number of track props."""
    import decor
    pts = line_points()
    for (x, z) in pts:
        bx, bz = int(math.floor(x)), int(math.floor(z))
        if not t.inb(bx, bz) or t.path[bz - L.Z0, bx - L.X0]:
            return 0
        if not (ADIT_Z1 <= bz <= ADIT_Z2 + 1) and t.h(bx, bz) != G:
            return 0
    _adit(c, t)
    y = G + 1
    on_line = {(int(math.floor(px)), int(math.floor(pz))) for (px, pz) in pts}
    beds = set()
    for (x, z) in on_line:
        for (dx, dz) in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
            beds.add((x + dx, z + dz))
    # clear what the old floor had on the line (the first track's rails, a barrel, a coal heap, the tip stage)
    for (x, z) in beds:
        if c.name(x, y, z) in ("rail", "barrel", "coal_block", "black_carpet", "composter", "spruce_slab",
                               "spruce_fence", "stripped_spruce_log"):
            c.set(x, y, z, "air")
    for (x, z) in sorted(beds):
        if c.name(x, G, z) in ("stone", "cobblestone", "gravel", "andesite") and c.is_air(x, y, z):
            if (x, z) in on_line or hash01(x, 2, z, 713) < 0.45:
                mix_set(c, x, G, z, BED)
    n = 0
    for (x, z, dx, dz) in _along(pts, 1.0):
        decor.put(c.w, "rail", x, y, z, yaw=decor.yaw_toward(dx, dz, "front"))
        n += 1
    # the buffer just past the end of the line, its pads towards the line; the bunker behind it, open to the line
    ex, ez = pts[-1]
    decor.put(c.w, "rail_buffer", ex + 0.5, y, ez, yaw=decor.yaw_toward(1, 0, "front"))
    decor.put(c.w, "ore_bin", ex + 1.05, y, ez, yaw=decor.yaw_toward(1, 0, "front"))
    for bx in (int(math.floor(ex + 1.3)), int(math.floor(ex + 2.3))):
        for bz in (int(math.floor(ez - 1.0)), int(math.floor(ez)), int(math.floor(ez + 1.0))):
            if c.is_air(bx, y, bz):
                c.set(bx, y, bz, "barrier")
    c.w.lines = getattr(c.w, "lines", {})
    c.w.lines["cart"] = [[round(px, 3), y, round(pz, 3)] for (px, pz) in pts]
    # the lesson's coal: a stretch of the seam off the line (the adit took the cells at the end of the notch)
    best = None
    for x in range(QX - 20, QX + 10):
        for z in range(QZ - 16, QZ):
            if c.name(x, y, z) != "coal_ore" or t.h(x, z + 1) != G or not c.is_air(x, y, z + 1):
                continue
            if any(abs(x + 0.5 - px) < 3.0 and abs(z + 1.5 - pz) < 3.0 for (px, pz) in pts):
                continue
            d = (x + 36) ** 2 + (z + 27) ** 2
            if best is None or d < best[0]:
                best = (d, x, z)
    if best:
        c.mark("coal_seam", best[1], y, best[2] + 1)
    c.mark("miner", int(math.floor(LINE_X)), y, ADIT_Z1 + 1, yaw=180)       # Dobb, at the face in the adit
    c.mark("cart_a", int(math.floor(pts[0][0])), y, int(math.floor(pts[0][1])))
    c.mark("cart_b", int(math.floor(ex)), y, int(math.floor(ez)))
    return n


def _works(c, t):
    """What the miners leave about: the tool rack against the notch wall by the mouth of the adit, dressed stone on
    pallets waiting for the crane, a wheelbarrow by the spoil heap."""
    import decor
    y = G + 1
    decor.put(c.w, "tool_rack", ADIT_X2 + 0.5, y, ADIT_Z2 + 3.5, yaw=decor.yaw_toward(-1, 0, "front"))
    for (x, z, yaw) in ((-24.5, -21.0, 12), (-23.0, -19.6, -20), (-14.6, -10.6, 35)):
        bx, bz = int(math.floor(x)), int(math.floor(z))
        if t.h(bx, bz) == G and c.is_air(bx, y, bz):
            decor.put(c.w, "stone_pallet", x, y, z, yaw=yaw)
            c.set(bx, y, bz, "barrier")
    x, z = -32.2, -13.4
    if t.h(int(math.floor(x)), int(math.floor(z))) == G:
        decor.put(c.w, "wheelbarrow", x, y, z, yaw=-130)
