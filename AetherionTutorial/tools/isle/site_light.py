"""The lighthouse at the harbour mouth, and the east point where the old one stood.

The lighthouse is Meowbeard's Medieval Lighthouse (from its download, see library.py and BUILDS.md): the keeper's
house with its quay and the tower on a rock at the end of the sand spit, where every ship turns into the harbour.
Until 2026-11-30 a generated white tower stood on the east point, away from everything; the point keeps the
keeper's old cot and his boat, and is now a lookout over the sea (a bench and a telescope)."""
import layout as L
from build import Canvas, Mix, mix_set, stair, lantern_post, round_cells, shell
from houses import House, dress_front, lean_to

G = L.LIGHT_Y
TX, TZ = 121, -22
FOOT = Mix([("stone_bricks", 4), ("cobblestone", 2), ("mossy_stone_bricks", 1.3), ("andesite", 1)], scale=2.0, seed=1301)

KERB = round_cells(4.5)          # the lookout's round floor, where the old tower stood


# the lighthouse: its min corner (it stands as drawn, its quay to the west towards the harbour)
LH_X0, LH_Z0 = 56, 110


def prepare(t):
    import sites
    sites.clear_box(t, LH_X0, LH_Z0, LH_X0 + 38, LH_Z0 + 32, margin=2)
    sites.clear_disc(t, TX, TZ, 13)
    sites.level_box(t, TX - 4, TZ - 4, TX + 4, TZ + 4, G, 2)
    sites.level_box(t, 107, -30, 117, -24, G, 2)
    sites.level_box(t, 106, -23, 113, -19, G, 2)


def build(w, t):
    _lighthouse(w)
    c = Canvas(w, TX, G + 1, TZ)
    _lookout(c)
    # the keeper's cot: six wide, a store leaning on the west wall, firewood on the east
    hc = Canvas(w, 111, G + 1, -29, 0)
    h = House(hc, 6, 5, floors=1, ridge="x", roof="slate", seed=21, chimney=("left", 2), gable_window=True, door=2)
    h.build()
    dress_front(hc, 6, 5, h, seed=3)
    lean_to(hc, h, "right", 1, 3, depth=3, kind="wood")
    lean_to(hc, h, "left", 1, 3, depth=3, kind="store")
    g = Canvas(w, 0, 0, 0)
    for (x, z) in ((116, -20), (116, -24)):
        lantern_post(g, x, G + 1, z, 3, "spruce")
    g.set(117, G + 1, -19, "barrel[facing=up]")
    g.set(118, G + 1, -18, "barrel[facing=up]")
    g.set(118, G + 2, -18, "barrel[facing=up]")
    # his boat, upturned on trestles for the winter, and the pots he sets for crabs
    for x in range(108, 113):
        g.set(x, G + 2, -21, stair("spruce", "north", top=True))
        g.set(x, G + 2, -20, stair("spruce", "south", top=True))
    g.set(107, G + 2, -21, "spruce_trapdoor[facing=west,half=top,open=false]")
    g.set(107, G + 2, -20, "spruce_trapdoor[facing=west,half=top,open=false]")
    for (x, z) in ((109, -21), (109, -20), (112, -21), (112, -20)):
        g.set(x, G + 1, z, "spruce_fence")
    for (x, z) in ((113, -18), (114, -18), (113, -17)):
        g.set(x, G + 1, z, "barrel[facing=east]" if x == 113 else "barrel[facing=up]")


def _lighthouse(w):
    import builds
    import library
    b = library.get("lighthouse")
    # its rock stands in the sea up to the layer the author drew the water line at
    box = builds.paste(w, b, LH_X0, L.SEA - library.LIGHTHOUSE_WATER, LH_Z0, rot=0, air=False)
    builds.ground_under(w, box, fill="stone")
    dx, dy, dz = library.LIGHTHOUSE_DOOR
    qx, qy, qz = library.LIGHTHOUSE_QUAY
    y0 = box[1]
    w.mark("lighthouse_door", LH_X0 + dx, y0 + dy, LH_Z0 + dz)
    w.mark("keeper", LH_X0 + qx, y0 + qy, LH_Z0 + qz, yaw=90)


def _lookout(c):
    """Where the old tower stood: a round stone floor with a low wall, a bench and a telescope that look out to sea
    (the network's own props, see decor.py)."""
    import decor
    for (dx, dz) in KERB:
        mix_set(c, dx, -1, dz, FOOT)
        c.column_down(dx, -2, dz, "cobblestone", 10)
        for y in range(0, 6):
            c.set(dx, y, dz, "air")
    for (dx, dz) in shell(KERB):
        if dx > -3:                                   # open towards the cot and the way in
            c.set(dx, 0, dz, "stone_brick_wall" if (dx + dz) % 3 else "mossy_stone_brick_wall")
    decor.add(c.w, "bench", TX + 1, G + 1, TZ - 2, yaw=-90)
    decor.add(c.w, "telescope", TX + 2, G + 1, TZ + 1, yaw=-90)
