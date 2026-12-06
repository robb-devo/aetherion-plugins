"""The harbour: a stone quay, the pier, the ferry alongside it (DieKalteHand's cog, see library.cog: moored bow to
the quay, so the red bell on her sail faces the island and shows from the village and from the Overlook), the empty
frame the harbour bell belongs in, the net loft and a fisher's hut.

Quay and pier stand two blocks over the water and the ferry's main deck half a block higher: the gangway at the pier
head walks straight on board.
"""
import builds
import layout as L
import library
from build import Canvas, Mix, mix_set, stair, slab, lantern_post
from houses import House, dress_front, lean_to
from noise import hash01

G = 64                                  # the ground of the harbour apron (two over the sea)
SEA = L.SEA
QUAY_Z = 79                             # the last row of land between QUAY_X1 and QUAY_X2
QUAY_X1, QUAY_X2 = 17, 36
PIER_X1, PIER_X2 = 25, 27               # three wide
PIER_Z1, PIER_Z2 = 80, 99
HEAD_X1 = 21                            # the pier's end widens to the west (z HEAD_Z1..PIER_Z2)
HEAD_Z1 = 96
# the cog lies north-south on the pier's east side, bow to the quay: turned a quarter, her box starts here (the bow
# at its low z, her starboard side, the cog's z 15, at x 29), the sea level on her layer COG_WATER
SHIP_AT = (25, SEA - library.COG_WATER, 81)
MOORING_Z = (SHIP_AT[2] + 9, SHIP_AT[2] + 13)      # the rows the ferry's two lines run in
GANG_Z = (96, 97)                       # the gangway crosses the gap at x = 28 to the opening in her bulwark
BELL = (22, 77)                         # the bell frame on the quay

APRON = Mix([("cobblestone", 5), ("andesite", 2.5), ("gravel", 1.5), ("stone_bricks", 1.2),
             ("mossy_cobblestone", 1.0)], scale=2.4, seed=1101)
QUAY = Mix([("stone_bricks", 4), ("cobblestone", 2.5), ("mossy_stone_bricks", 1.6), ("mossy_cobblestone", 1.4),
            ("andesite", 1.0)], scale=2.0, seed=1103)
DECK = Mix([("spruce_planks", 6), ("dark_oak_planks", 1.3)], scale=1.7, seed=1105)


def prepare(t):
    import sites
    sites.level_box(t, 18, 66, 46, QUAY_Z, G, 2)
    sites.clear_box(t, 14, 62, 50, QUAY_Z, 2)
    # a dredged berth where the ferry lies
    for z in range(SHIP_AT[2] + 4, SHIP_AT[2] + 36):
        for x in range(SHIP_AT[0] + 2, SHIP_AT[0] + 17):
            zi, xi = z - L.Z0, x - L.X0
            if not t.land[zi, xi]:
                t.H[zi, xi] = min(int(t.H[zi, xi]), SEA - 5)


def on_ship(x, y, z):
    """A cell of the cog (her own coordinates) in the world."""
    return SHIP_AT[0] + library.get("cog").size[2] - 1 - z, SHIP_AT[1] + y, SHIP_AT[2] + x


def build(w, t):
    c = Canvas(w, 0, 0, 0)
    _apron(c, t)
    _quay(c, t)
    _pier(c, t)
    _bell_frame(c)
    _buildings(w, c, t)
    _clutter(c, t)
    # two rowing boats on the water (the island's own prop since round 4; slabs in trapdoors before): one moored at
    # the landing steps, its bow to the quay, one off the beach
    import decor
    decor.put(w, "rowboat", 20.0, SEA, 83.5, yaw=decor.yaw_toward(1, 0, "front"), raise_by=0.72)
    decor.put(w, "rowboat", 9.5, SEA, 87.5, yaw=decor.yaw_toward(0, 1, "front") + 12, raise_by=0.72)
    _ship(w, c)
    for z in GANG_Z:
        c.set(PIER_X2 + 1, G, z, slab("spruce", top=True))
    c.mark("harbour", 26, G + 1, 77)
    c.mark("pier_head", 24, G + 1, 97)
    c.mark("captain", 26, G + 1, GANG_Z[0] - 2, yaw=180)
    # the ferry hand at the far end of the pier
    c.mark("tolly_harbour", 24, G + 1, PIER_Z2, yaw=-90)
    c.mark("gangway", PIER_X2 + 1, G + 1, GANG_Z[0])
    c.mark("bell_post", BELL[0], G + 2, BELL[1])


# ------------------------------------------------------------------------------------------------ the shore
def _apron(c, t):
    for x in range(17, 40):
        for z in range(72, QUAY_Z + 1):
            if not t.inb(x, z) or not t.land[z - L.Z0, x - L.X0] or t.stream[z - L.Z0, x - L.X0]:
                continue
            edge = min(x - 17, 39 - x, z - 72)
            if edge < 2 and hash01(x, 1, z, 1107) < (0.75 if edge == 0 else 0.4):
                continue
            y = t.h(x, z)
            if c.name(x, y, z) in ("grass_block", "dirt", "dirt_path", "coarse_dirt", "gravel", "sand", "cobblestone"):
                mix_set(c, x, y, z, APRON)


def _quay(c, t):
    for x in range(QUAY_X1, QUAY_X2 + 1):
        if not t.land[QUAY_Z - L.Z0, x - L.X0]:
            continue
        for y in range(SEA - 2, G + 1):
            mix_set(c, x, y, QUAY_Z, QUAY)
        c.set(x, G, QUAY_Z, "stone_bricks" if hash01(x, 2, QUAY_Z, 1109) < 0.8 else "mossy_stone_bricks")
    # bollards
    for x in (19, 23, 30, 34):
        c.set(x, G + 1, QUAY_Z, "cobblestone_wall")
    # the landing steps west of the pier
    for x in (20, 21):
        c.set(x, G, QUAY_Z, stair("stone_brick", "north"))
        c.set(x, G - 1, QUAY_Z + 1, stair("stone_brick", "north"))
        c.set(x, G - 2, QUAY_Z + 2, stair("mossy_stone_brick", "north"))
        for z in (QUAY_Z + 1, QUAY_Z + 2):
            for y in range(SEA - 3, G - 1 - (z - QUAY_Z - 1)):
                mix_set(c, x, y, z, QUAY)
    c.mark("landing_steps", 20, G, QUAY_Z + 1)


def _pier(c, t):
    def pile(x, z, top):
        for y in range(t.h(x, z) + 1, top + 1):
            c.set(x, y, z, "stripped_spruce_log[axis=y]")

    for z in range(PIER_Z1, PIER_Z2 + 1):
        for x in range(HEAD_X1 if z >= HEAD_Z1 else PIER_X1, PIER_X2 + 1):
            mix_set(c, x, G, z, DECK)
    # piles and the beams they carry; on the ferry's side they end under the deck and serve as fenders
    for i, z in enumerate(range(PIER_Z1 + 1, PIER_Z2 + 1, 3)):
        west = HEAD_X1 - 1 if z >= HEAD_Z1 else PIER_X1 - 1
        pile(west, z, G + (1 if i % 2 == 0 else 0))
        if z not in GANG_Z:
            pile(PIER_X2 + 1, z, G - 1)
        for x in range(west + 1, PIER_X2 + 1):
            c.set(x, G - 1, z, "stripped_spruce_log[axis=x]")
        if i % 2 == 0:
            import decor
            decor.put(c.w, "lantern_top", west + 0.5, G + 2, z + 0.5, yaw=90)
    for x in (HEAD_X1 - 1, HEAD_X1 + 2):
        pile(x, PIER_Z2 + 1, G)
    pile(PIER_X2, PIER_Z2 + 1, G + 1)
    import decor
    decor.put(c.w, "lantern_top", PIER_X2 + 0.5, G + 2, PIER_Z2 + 1.5, yaw=0)
    # freight waiting at the head
    for (x, z, b) in ((21, 96, "barrel[facing=up]"), (22, 96, "barrel[facing=up]"), (21, 97, "barrel[facing=east]"),
                      (21, 99, "hay_block[axis=x]"), (22, 99, "barrel[facing=up]"), (23, 99, "composter[level=2]")):
        c.set(x, G + 1, z, b)
    c.set(21, G + 2, 96, "barrel[facing=up]")


def _bell_frame(c):
    """Two posts and a beam on a low plinth, a hook, and no bell: Old Clanger wears it."""
    bx, bz = BELL
    for x in range(bx - 2, bx + 3):
        for z in (bz - 1, bz, bz + 1):
            c.set(x, G, z, "stone_bricks" if (x + z) % 3 else "mossy_stone_bricks")
    for x in (bx - 1, bx + 1):
        for y in range(G + 1, G + 4):
            c.set(x, y, bz, "stripped_spruce_log[axis=y]")
    for x in range(bx - 2, bx + 3):
        c.set(x, G + 4, bz, "stripped_spruce_log[axis=x]")
    for x in (bx - 2, bx + 2):
        c.set(x, G + 3, bz, stair("spruce", "east" if x < bx else "west", top=True))
    c.set(bx, G + 3, bz, "chain[axis=y]")
    c.set(bx, G + 5, bz, slab("dark_oak"))
    for x in (bx - 1, bx + 1):
        c.set(x, G + 5, bz, slab("dark_oak"))


def _buildings(w, c, t):
    # the net loft: tall and narrow, gable to the water, a hoist under the ridge. x 31..37, z 66..72
    hc = Canvas(w, 31, G + 1, 66, 0)
    h = House(hc, 7, 7, floors=2, jetty=True, ridge="z", roof="spruce", seed=11, door=3, stone_ground="low",
              chimney=("left", 2))
    top = h.build()
    dress_front(hc, 7, 7, h, seed=5)
    for z in (8, 9):
        hc.set(3, top - 1, z, "stripped_spruce_log[axis=z]")
    hc.set(3, top - 2, 9, "chain[axis=y]")
    hc.set(3, top - 3, 9, "chain[axis=y]")
    hc.set(3, top - 4, 9, "barrel[facing=up]")
    lean_to(hc, h, "right", 1, 5, depth=3, kind="store")
    hc.mark("net_loft", 3, 0, 9)
    # the fisher's hut: x 42..46, z 68..72
    fc = Canvas(w, 42, G + 1, 68, 0)
    f = House(fc, 5, 5, floors=1, ridge="x", roof="spruce", seed=12, chimney=("right", 2), gable_window=False)
    f.build()
    dress_front(fc, 5, 5, f, seed=9)
    fc.mark("fisher_hut", 2, 0, 6)


def _clutter(c, t):
    y = G + 1
    # nets drying on a rack in front of the hut
    for x in (42, 45):
        for yy in (y, y + 1, y + 2):
            c.set(x, yy, 74, "spruce_fence")
    for x in (43, 44):
        c.set(x, y + 2, 74, "spruce_fence")
        c.set(x, y + 1, 74, "cobweb")
    c.set(43, y, 74, "cobweb")
    # a hand crane on the quay
    for yy in range(y, y + 4):
        c.set(33, yy, QUAY_Z - 1, "stripped_spruce_log[axis=y]")
    c.set(33, y + 3, QUAY_Z, "stripped_spruce_log[axis=z]")
    c.set(33, y + 3, QUAY_Z + 1, "stripped_spruce_log[axis=z]")
    c.set(33, y + 2, QUAY_Z + 1, "chain[axis=y]")
    c.set(33, y + 1, QUAY_Z + 1, "chain[axis=y]")
    c.set(32, y, QUAY_Z - 1, "barrel[facing=up]")
    c.set(34, y, QUAY_Z - 2, "barrel[facing=up]")
    c.set(34, y + 1, QUAY_Z - 2, "barrel[facing=up]")
    c.set(35, y, QUAY_Z - 2, "composter[level=3]")
    # pots and a coil by the bell frame, a bench looking out
    c.set(18, y, 77, "composter[level=0]")
    c.set(18, y, 76, "composter[level=0]")
    c.set(19, y, 75, "barrel[facing=up]")
    c.set(30, y, 75, stair("spruce", "north"))
    c.set(31, y, 75, stair("spruce", "north"))
    lantern_post(c, 24, y, QUAY_Z - 1, 3, "spruce", arm="east")
    lantern_post(c, 29, y, 73, 3, "spruce")
    lantern_post(c, 38, y, 75, 3, "spruce")


def _skiff(c):
    """A small rowing boat lying in the water (its bow towards +x): a dry floor of slabs inside thin gunwales."""
    for x in range(0, 4):
        c.set(x, 0, 0, "spruce_slab[type=bottom,waterlogged=false]")
        c.set(x, 0, -1, "spruce_trapdoor[facing=north,open=true,half=bottom]")
        c.set(x, 0, 1, "spruce_trapdoor[facing=south,open=true,half=bottom]")
    c.set(4, 0, 0, "spruce_trapdoor[facing=east,open=true,half=bottom]")
    c.set(-1, 0, 0, "spruce_trapdoor[facing=west,open=true,half=bottom]")


# ------------------------------------------------------------------------------------------------ the ferry
def _ship(w, c):
    b = library.get("cog")
    builds.paste(w, b, SHIP_AT[0], SHIP_AT[1], SHIP_AT[2], rot=1, air=False)
    # the floor of the hold lies on the sea's layer: what the paste waterlogged there is dry inside her
    sx, sy, sz = b.size
    for x in range(sx):
        for z in range(sz):
            if builds.base_name(b.palette[b.ids[x, library.COG_WATER + 1, z]]) != "air":
                continue
            inside = any(builds.base_name(b.palette[b.ids[x, library.COG_WATER + 1, zz]]) != "air" for zz in range(z))
            inside &= any(builds.base_name(b.palette[b.ids[x, library.COG_WATER + 1, zz]]) != "air"
                          for zz in range(z + 1, sz))
            wx, wy, wz = on_ship(x, library.COG_WATER, z)
            st = w.get(wx, wy, wz)
            if inside and "waterlogged=true" in st:
                # straight into the array: World.set would let the sea that stood here waterlog it again
                w.blocks[wy - w.y0, wz - w.z0, wx - w.x0] = w.id(st.replace("waterlogged=true", "waterlogged=false"))
    # mooring lines from the pier's edge to her side: the bow line and a spring aft of it. Since 2026-12-05 (Robb:
    # "custom seil prop mit so ner art teil") each is a bollard on the pier and a hanging line (decor.json "ropes"),
    # where rows of chain blocks used to run. The live isle got them by deploy/thirdrun/moorings.py.
    # Robb 2026-12-06: "das erste seil beim boot is noch ca 1-2 blöcke zu kurz und berührt das boot nich": a sign
    # hangs on her side there, and the line ended at the sign's cell, most of a block short of the planks. A sign or
    # a trapdoor on the hull is not the hull: the line runs on to the planks and is made fast just over the board.
    for z in MOORING_Z:
        x = PIER_X2 + 1
        thin = False
        while x < PIER_X2 + 7:
            name = c.name(x, G + 1, z)
            if name == "air":
                x += 1
            elif name.endswith("wall_sign") or name.endswith("trapdoor"):
                thin = True
                x += 1
            else:
                break
        if x > PIER_X2 + 1:
            decor.mooring(c.w, PIER_X2, G + 1, z, x, hull_y=(G + 1 + 0.9) if thin else None)
    mx, mz = library.COG_MAST
    deck = library.COG_DECK
    # the films hang their keys off ferry_deck (Scenes.arrive and depart): on the port side of the waist the flight in
    # passes clear of her sail (its course checked against the blocks)
    c.mark("ferry_deck", *_feet(on_ship(mx + 2, deck, 6), 0.5))
    c.mark("ferry_helm", *_feet(on_ship(28, 8, mz), 0.5))
    c.mark("ferry_bow", *_feet(on_ship(7, 7, mz - 1), 0.5))


def _feet(cell, top):
    """Standing on the bottom slab in this cell."""
    x, y, z = cell
    return x, y + top, z
