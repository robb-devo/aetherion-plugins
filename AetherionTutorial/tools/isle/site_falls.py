"""The fall: the Fall Bridge right above its lip, the Overlook beside it on the edge of the escarpment (the first full
view of the lower island: village, harbour, ferry), and a stone stair from the Overlook down towards the quarry.

The trail runs over all three in one go: over the bridge (the water drops away just south of its rail), straight on
over the Overlook's deck while the view opens to the south, onto the stair's landing and down. The part of the deck
that hangs over the edge stands on short posts on a spur of rock. (Until 2026-11-30 a
slab bridge crossed the stream nine blocks upstream, a small deck hung over the edge off the way, and a narrow cut led
down beside it.) The timber of the bridge and the deck, the stone of the stair: see bridges.py.
"""
import layout as L
import bridges
from build import Canvas, stair

# the bridge spans the stream on the last cells before the lip (x 1..3); sills on the banks, steps beyond them
BRIDGE = bridges.Timber("falls", "x", -30, (-1, 5), deck=80, lamps=("b-",), flush=("a",))   # a: onto the Overlook
LOOK = (-6, -31, -2, -25)         # the Overlook's deck: x1, z1, x2, z2 (its south part hangs over the edge)
LOOK_Y = 79                       # its blocks; the north part lies on the plateau, level with the ground round it
LANDING = (-11, -31, -7, -30)     # the stone landing at the head of the stair, level with the deck
STAIR = bridges.Frame("z", -9)    # the stair runs south down the slope, three wide (x -10..-8)
STAIR_TOP_Z = -29
STAIR_N = 8
VIEW = (30.0, 92.0)               # what the Overlook looks at: the harbour (and the ferry)


def stair_cells():
    """[(z, y)] of the stair, from the top: the first stair is level with the landing, each next one a block lower."""
    return [(STAIR_TOP_Z + i, LOOK_Y - i) for i in range(STAIR_N)]


def prepare(t):
    import sites
    bridges.prepare_timber(t, BRIDGE)
    H = t.H
    # the Overlook: where the plateau reaches under the deck it lies one lower; over the edge the deck hangs free
    x1, z1, x2, z2 = LOOK
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            zi, xi = z - L.Z0, x - L.X0
            if H[zi, xi] >= LOOK_Y - 1:
                H[zi, xi] = LOOK_Y - 1
    # a rock spur under the part that hangs over the edge: the deck stands on short posts on it, not on stilts
    # down the whole scarp
    for x in range(x1 - 1, x2 + 2):
        for z in range(z1, z2 + 2):
            zi, xi = z - L.Z0, x - L.X0
            if H[zi, xi] >= LOOK_Y - 3:
                continue
            top = LOOK_Y - 3 - 2 * max(0, z - z2) - (1 if x in (x1 - 1, x2 + 1) else 0)
            H[zi, xi] = max(int(H[zi, xi]), top)
    # the landing, and the ground one under every tread and cheek of the stair
    lx1, lz1, lx2, lz2 = LANDING
    for x in range(lx1, lx2 + 1):
        for z in range(lz1, lz2 + 1):
            H[z - L.Z0, x - L.X0] = LOOK_Y - 1
    for (z, y) in stair_cells():
        for v in range(-2, 3):
            x, _ = STAIR.xz(z, v)
            H[z - L.Z0, x - L.X0] = y - 1
    sites.clear_box(t, -13, -35, 8, -19, 1)
    # the Overlook looks down the island to the harbour: no tree may stand in that line
    ox, oz = (x1 + x2) / 2.0, float(z2)
    hx, hz = VIEW
    for k in range(0, 75):
        f = k / 118.0
        sites.clear_disc(t, ox + (hx - ox) * f, oz + (hz - oz) * f, 4.5 + k * 0.03)


def build(w, t):
    c = Canvas(w, 0, 0, 0)
    bridges.build_timber(c, t, BRIDGE)
    _overlook(c, t)
    _stair(c, t)


def _overlook(c, t):
    """A timber deck on the edge: planks framed by stripped logs, posts with knee braces under the part that hangs
    free, a rail round it except towards the way, a bench and a telescope turned to the harbour, a Harbour Lamp."""
    import decor
    x1, z1, x2, z2 = LOOK
    y = LOOK_Y
    free = [z for z in range(z1, z2 + 1) if any(t.h(x, z) < y - 1 for x in range(x1, x2 + 1))]
    edge = min(free) if free else z2
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            if z == z2:
                c.set(x, y, z, "stripped_spruce_log[axis=x]")
            elif x in (x1, x2) and z >= edge:
                c.set(x, y, z, "stripped_spruce_log[axis=z]")
            else:
                r = float(__import__("noise").hash01(x, 4, z, 611))
                c.set(x, y, z, "dark_oak_planks" if r < 0.18 else "spruce_planks")
            for yy in range(y + 1, y + 4):
                c.set(x, yy, z, "air")
    # the spur under it is bare rock: no cobble patch or pale band that would read as masonry next to the timber
    for x in range(x1 - 1, x2 + 2):
        for z in range(z2 - 3, z2 + 3):
            for yy in range(y - 12, y):
                if c.name(x, yy, z) in ("cobblestone", "diorite", "calcite"):
                    r = float(__import__("noise").hash01(x, yy, z, 613))
                    c.set(x, yy, z, "andesite" if r < 0.62 else ("tuff" if r < 0.86 else "mossy_cobblestone"))
    # posts down to the ground under the outer edge, a knee brace either side of each
    mid = (x1 + x2) // 2
    for px in (x1, mid, x2):
        c.column_down(px, y - 1, z2, "stripped_spruce_log[axis=y]", 12)
        for dx, toward in ((1, "west"), (-1, "east")):
            if x1 <= px + dx <= x2 and c.is_air(px + dx, y - 1, z2):
                c.set(px + dx, y - 1, z2, stair("spruce", toward, top=True))
        if c.is_air(px, y - 1, z2 - 1):
            c.set(px, y - 1, z2 - 1, stair("spruce", "south", top=True))
    # the rail: along the outer edge and down both sides as far as the deck hangs free; posts at its corners and ends
    rail = [(x, z2) for x in range(x1, x2 + 1)] + [(x, z) for x in (x1, x2) for z in range(edge, z2)]
    for (x, z) in rail:
        corner = (x in (x1, x2) and z in (edge, z2))
        c.set(x, y + 1, z, "stripped_spruce_log[axis=y]" if corner else "spruce_fence")
    # a bench looking out, a telescope at the rail turned to the harbour, a lamp on the corner post by the stair
    decor.add(c.w, "bench", mid - 0.5, y + 1, z2 - 2, yaw=0)
    hx, hz = VIEW
    tx, tz = x2 - 1, z2 - 1
    decor.add(c.w, "telescope", tx, y + 1, tz, yaw=decor.yaw_toward(hx - tx, hz - tz, "front"))
    decor.lamp(c.w, x1, y + 2, z2, toward=(1, -1))
    c.mark("overlook", mid, y + 1, z2 - 2, yaw=decor.yaw_toward(hx - mid, hz - z2, "front"))


def _stair(c, t):
    """The stone landing at the Overlook's level and the stair down from it (bridges.flight), newels at its head."""
    import bridges as B
    lx1, lz1, lx2, lz2 = LANDING
    for x in range(lx1, lx2 + 1):
        for z in range(lz1, lz2 + 1):
            B.mix_set(c, x, LOOK_Y, z, B.DECK)
            for yy in range(LOOK_Y + 1, LOOK_Y + 4):
                c.set(x, yy, z, "air")
    cells = stair_cells()
    B.flight(c, t, STAIR, cells, "north")
    # newels where the cheeks start, so the head reads as a gate onto the stair
    z0, y0 = cells[0]
    for v in (-2, 2):
        x, z = STAIR.xz(z0, v)
        B.mix_set(c, x, y0 + 1, z, B.DRESSED)
        c.set(x, y0 + 2, z, "stone_brick_slab[type=bottom]")
    zf, yf = cells[-1]
    c.mark("falls_stair_top", STAIR.c, LOOK_Y + 1, lz2)
    c.mark("falls_stair_foot", STAIR.c, yf, zf + 1)
