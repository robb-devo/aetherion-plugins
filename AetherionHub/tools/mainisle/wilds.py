"""The mountain's summit and the wild places.

  the High Bell      Mount Skyreach's summit: the path winds once round the crag to a walled plinth; on it a bell-cote
                     under a slate spire, the island's highest point and its widest view
  the Tarn toll      the toll house at the Tarn Bridge (the tollkeeper's; a troll moved in under the old crossing)
  the Veil           the dell at the foot of the Tarn's falls, all moss and azalea, and the grotto behind the curtain
  Moss's glade       the hermit's hut in the deep Whisperwood
  the Greenwell      the warm spring in the jungle hollow south-west of the mountain
  the Sedge          Heronmere on the plate (round islewalk): the marsh pond behind Clucksworth: mud, pools,
                     mangroves, a boardwalk to the Heron Stand
  the Old Mead House the beekeeper's, above Mirror Mere; the mere's jetty
  the Crossways      where the three roads meet south of the capital

Each is on a path, and each is the real ground of a pet habitat (plan.HABITATS). Nothing here is a lamp or a piece
of furniture: those are notes for the props.
"""
import math

import numpy as np
from scipy import ndimage

import border
import flora
import kit
import land
import plan as P
import rockwork
import town as T
from build import Canvas, Mix, mix_set, stair, slab, pyramid_roof
from noise import Rng, hash01, value

SOIL = ("grass_block", "dirt", "coarse_dirt", "moss_block", "podzol", "rooted_dirt", "mud", "gravel", "sand")
PLANTS = ("short_grass", "tall_grass", "fern", "large_fern", "dandelion", "poppy", "azure_bluet", "oxeye_daisy",
          "cornflower", "allium", "moss_carpet", "dead_bush", "pink_petals", "blue_orchid", "sunflower", "lilac",
          "peony", "rose_bush", "snow")
MASON = Mix([("stone_bricks", 5), ("andesite", 2.4), ("cobblestone", 1.6), ("mossy_stone_bricks", 0.9),
             ("cracked_stone_bricks", 0.6)], scale=2.2, seed=1701)
ROUGH = Mix([("cobblestone", 4), ("andesite", 3), ("mossy_cobblestone", 1.6), ("tuff", 1.0)], scale=2.4, seed=1703)
FLAGS = Mix([("stone_bricks", 3), ("andesite", 3), ("polished_andesite", 1.4), ("cobblestone", 1.4)], scale=1.6,
            seed=1705)

# ------------------------------------------------------------------------------------------------ the High Bell
BELL = (-269, -110)                               # the belfry's middle; the plinth is eleven by eleven round it
PL = 5                                            # the plinth's half width
LEDGE_GAP = 1                                     # the opening in the plinth's south wall: three wide
LEDGE_DROP = 2                                    # the viewing terrace lies two steps under the plinth
# the viewing terrace south of the plinth, round at its front: z offset from the bell -> its half width
LEDGE = {6: 4, 7: 4, 8: 4, 9: 4, 10: 3}
N4 = ((1, 0), (-1, 0), (0, 1), (0, -1))
# the summit's own rock for the spur under the terrace: the mountain's andesite and tuff, snow on its ledges
rockwork.TONES.setdefault("summit", dict(bands=["andesite", "tuff", "andesite", "andesite", "tuff", "cobblestone"],
                                         cap=["andesite", "snow_block", "tuff"], foot=["andesite", "gravel", "tuff"]))
N8 = N4 + ((1, 1), (-1, -1), (1, -1), (-1, 1))


def _hat(g, x, z):
    return int(g.H[z - P.Z0, x - P.X0])


def plan_summit(g):
    """The plinth's top is one step above the path's end; the crag inside it is cut to that."""
    end = g.roads["summit_path"]
    g.summit_y = int(end["h2"][-1]) // 2 + 1
    cx, cz = BELL
    XI, ZI = land.XI, land.ZI
    d = np.maximum(np.abs(XI - cx), np.abs(ZI - cz)) - PL            # 0 on the plinth's edge, 1.. outside
    box = d <= 0
    g.Hf[:] = np.where(box, float(g.summit_y), g.Hf)
    road = g.h2 >= 0
    skirt = (d >= 1) & (d <= 5) & ~road                              # the crag falls away from the plinth: it stands free
    g.Hf[:] = np.where(skirt, np.minimum(g.Hf, g.summit_y - d * 1.3), g.Hf)
    g.use[box] = land.SITE
    for x in (cx - 1, cx, cx + 1):                                   # the path's last cell stands one under the plinth
        iz, ix = cz - PL - 1 - P.Z0, x - P.X0
        if g.h2[iz, ix] >= 0:
            g.h2[iz, ix] = 2 * (g.summit_y - 1)


def summit(w, g, log=print):
    cx, cz = BELL
    if not w.inside(cx, 0, cz):
        return
    c = Canvas(w, 0, 0, 0)
    T0 = g.summit_y
    # the plinth: masonry down to the rock on every side, a flagged top, a low wall round it
    for x in range(cx - PL, cx + PL + 1):
        for z in range(cz - PL, cz + PL + 1):
            edge = max(abs(x - cx), abs(z - cz)) == PL
            low = T0
            for (dx, dz) in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (-1, -1), (1, -1), (-1, 1)):
                nx, nz = x + dx, z + dz
                if max(abs(nx - cx), abs(nz - cz)) > PL:
                    low = min(low, _hat(g, nx, nz))
            for y in range(min(low, T0 - 1) - 1, T0):
                if edge or w.is_air(x, y, z) or w.name(x, y, z) in ("snow_block",) + PLANTS:
                    mix_set(c, x, y, z, ROUGH if y < T0 - 2 else MASON)
            mix_set(c, x, T0, z, FLAGS)
            for y in range(T0 + 1, T0 + 22):
                if not w.is_air(x, y, z):
                    w.set(x, y, z, "air")
    gate = [(cx + d, cz - PL) for d in (-1, 0, 1)]                       # the path arrives from the north
    ledge = [(cx + d, cz + PL) for d in range(-LEDGE_GAP, LEDGE_GAP + 1)]  # the way out onto the viewing ledge
    for x in range(cx - PL, cx + PL + 1):
        for z in range(cz - PL, cz + PL + 1):
            if max(abs(x - cx), abs(z - cz)) != PL or (x, z) in gate or (x, z) in ledge:
                continue
            corner = abs(x - cx) == PL and abs(z - cz) == PL or (z == cz + PL and abs(x - cx) == LEDGE_GAP + 1)
            w.set(x, T0 + 1, z, "polished_andesite" if corner else "stone_brick_wall")
            if corner:
                w.set(x, T0 + 2, z, slab("polished_andesite"))
    for (x, z) in gate:                                                  # the last step up from the path
        w.set(x, T0, z, stair("stone_brick", "south"))
    # the path's last landing, one under the plinth, is flagged like it: the way arrives on a causeway, its sides
    # masonry down to the rock under them and a low wall along them
    paved = set()
    for x in range(cx - PL - 8, cx + PL + 9):
        for z in range(cz - PL - 8, cz + PL + 9):
            iz, ix = z - P.Z0, x - P.X0
            if g.use[iz, ix] == land.PATH and g.h2[iz, ix] == 2 * (T0 - 1) and \
                    w.name(x, T0 - 1, z) in ("gravel", "coarse_dirt", "dirt_path", "snow_block"):
                mix_set(c, x, T0 - 1, z, FLAGS)
                paved.add((x, z))
    side = set()
    for (x, z) in paved:
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                q = (x + dx, z + dz)
                if q in paved or max(abs(q[0] - cx), abs(q[1] - cz)) <= PL or g.h2[q[1] - P.Z0, q[0] - P.X0] >= 0:
                    continue
                side.add(q)
    for (x, z) in sorted(side):
        if _hat(g, x, z) > T0 - 1:
            continue
        low = min(_hat(g, x + dx, z + dz) for (dx, dz) in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        for y in range(min(low, T0 - 1) - 1, T0):
            mix_set(c, x, y, z, ROUGH if y < T0 - 2 else MASON)
        w.set(x, T0, z, "stone_brick_wall")
        for y in range(T0 + 1, T0 + 4):
            if not w.is_air(x, y, z) and w.name(x, y, z) in ("snow_block",) + PLANTS:
                w.set(x, y, z, "air")
    for d in (-2, 2):
        w.set(cx + d, T0 + 1, cz - PL, "polished_andesite")
        w.set(cx + d, T0 + 2, cz - PL, slab("polished_andesite"))
    # the belfry: open on every side, four stone columns at its corners carrying a timber ring beam on knee braces,
    # the bell's headstock across it, the bell on its chain in the open middle, the slate spire over all of it
    R = 3
    for dx in range(-R, R + 1):
        for dz in range(-R, R + 1):
            x, z = cx + dx, cz + dz
            ax, az = abs(dx), abs(dz)
            m = max(ax, az)
            if m <= 1:
                w.set(x, T0, z, "polished_andesite" if (dx == 0 or dz == 0) else "stone_bricks")
            elif m == 2:
                w.set(x, T0, z, "stone_bricks")
            if ax == R and az == R:                                      # a column
                w.set(x, T0 + 1, z, "polished_andesite")
                for y in range(T0 + 2, T0 + 6):
                    mix_set(c, x, y, z, MASON)
                w.set(x, T0 + 6, z, "chiseled_stone_bricks")
                w.set(x, T0 + 7, z, "dark_oak_wood")
            elif m == R:                                                 # the ring beam on the columns
                w.set(x, T0 + 7, z, "dark_oak_log[axis=%s]" % ("x" if az == R else "z"))
            else:
                for y in range(T0 + 1, T0 + 8):
                    w.set(x, y, z, "air")
    for sx in (-1, 1):                                                   # knee braces under the ring beam
        for sz in (-1, 1):
            w.set(cx + sx * (R - 1), T0 + 6, cz + sz * R, stair("dark_oak", "east" if sx > 0 else "west", top=True))
            w.set(cx + sx * R, T0 + 6, cz + sz * (R - 1), stair("dark_oak", "south" if sz > 0 else "north", top=True))
    for x in range(cx - R + 1, cx + R):                                  # the headstock, the bell on its chain
        w.set(x, T0 + 7, cz, "dark_oak_log[axis=x]")
    w.set(cx, T0 + 6, cz, "chain[axis=y]")
    w.set(cx, T0 + 5, cz, "bell[attachment=ceiling,facing=north,powered=false]")
    top = pyramid_roof(c, cx - R, cz - R, cx + R, cz + R, T0 + 8, border.ROOF, overhang=1, steep=True)
    w.set(cx, top - 1, cz, "deepslate_tiles")                            # the steep roof leaves its cap a block up
    w.set(cx, top - 2, cz, "deepslate_tiles")
    w.set(cx, top + 1, cz, "cobbled_deepslate_wall")
    w.set(cx, top + 2, cz, "iron_bars")
    spur = _summit_ledge(w, g, c, cx, cz, T0)
    snow = _summit_snow(w, g, cx, cz, T0)
    # what the props and the server get
    kit.lamp(c, cx - PL + 1, T0 + 1, cz + PL - 1, "post")
    kit.lamp(c, cx + PL - 1, T0 + 1, cz + PL - 1, "post")
    kit.note(c, "plaque", cx - 3, T0 + 3, cz - 4, face="north", text="THE HIGH BELL")
    w.marks["summit"] = [cx + 0.5, T0 + 1.0, cz + 0.5]
    w.marks["vista_summit"] = [cx + PL - 0.5, T0 + 1.0, cz + 0.5, -90.0]
    w.marks["bell_summit"] = [cx, T0 + 5, cz]
    w.marks["summit_glide"] = [cx + PL - 0.5, T0 + 1.0, cz + 0.5, P.SPAWN[0], P.SPAWN[1] + 30.0, P.SPAWN[2]]
    log("the High Bell: plinth y %d, spire to y %d, terrace y %d on %d cells of rock, snow on %d cells, %d steps on "
        "the island's paths" % (T0, top + 2, T0 - LEDGE_DROP, spur, snow, getattr(g, "path_steps", 0)))


def _summit_ledge(w, g, c, cx, cz, T0):
    """The viewing terrace: a round-fronted ledge south of the plinth, two steps under it, flagged on a spur of the
    mountain's own rock that falls away under it on every side; one course of kerb under the flags, a low wall round
    it and posts at its shoulders and its front. On it a stone bench looking south, the cairn every climber
    adds a stone to against its west wall, and torn pennants on the posts at its front and on the gate's posts."""
    Y = T0 - LEDGE_DROP                                                  # the terrace's flags
    cells = {(cx + dx, cz + dz) for dz, hw in LEDGE.items() for dx in range(-hw, hw + 1)}
    plinth = {(x, z) for x in range(cx - PL, cx + PL + 1) for z in range(cz - PL, cz + PL + 1)}
    rim = {q for q in cells if any((q[0] + a, q[1] + b) not in cells | plinth for a, b in N8)}
    spur = _summit_spur(w, g, cells, plinth, Y - 2)
    for (x, z) in sorted(cells):
        if (x, z) in rim or w.is_air(x, Y - 1, z) or w.name(x, Y - 1, z) in ("snow_block", "snow") + PLANTS:
            mix_set(c, x, Y - 1, z, MASON)                               # one course of kerb under the flags
        mix_set(c, x, Y, z, FLAGS)
        for y in range(Y + 1, T0 + 7):
            if not w.is_air(x, y, z):
                w.set(x, y, z, "air")
    for dx in range(-LEDGE_GAP, LEDGE_GAP + 1):                          # two steps down through the opening
        w.set(cx + dx, T0, cz + PL, stair("stone_brick", "north"))
        w.set(cx + dx, T0 - 1, cz + PL + 1, stair("stone_brick", "north"))
    posts = {(cx - 4, cz + 7), (cx + 4, cz + 7), (cx - 3, cz + 10), (cx + 3, cz + 10)}
    for (x, z) in sorted(rim):
        if (x, z) in posts:
            w.set(x, Y + 1, z, "polished_andesite")
            w.set(x, Y + 2, z, slab("polished_andesite"))
        else:
            w.set(x, Y + 1, z, "stone_brick_wall")
    # the cairn: a heap of stones against the west wall, the last ones put on its top
    for (dx, dz, stones) in ((-3, 7, ("cobblestone", "mossy_cobblestone_slab[type=bottom]")),
                             (-3, 8, ("mossy_cobblestone", "cobblestone", "cobblestone_wall")),
                             (-2, 8, ("andesite", "cobblestone_slab[type=bottom]")),
                             (-3, 9, ("cobblestone_slab[type=bottom]",))):
        if (cx + dx, cz + dz) in rim:
            continue
        for k, st in enumerate(stones):
            w.set(cx + dx, Y + 1 + k, cz + dz, st)
    kit.note(c, "stonebench", cx, Y + 1, cz + 9, facing="south")
    for (x, z) in ((cx - 3, cz + 10), (cx + 3, cz + 10)):
        kit.note(c, "summitflag", x, Y + 2, z)
    for (x, z) in ((cx - 2, cz - PL), (cx + 2, cz - PL)):
        kit.note(c, "summitflag", x, T0 + 2, z)
    w.marks["summit_ledge"] = [cx + 0.5, Y + 1.0, cz + 8.5, 0.0]
    w.marks["summit_cairn"] = [cx - 2.5, Y + 1.0, cz + 7.5]
    return spur


def _summit_spur(w, g, cells, plinth, top):
    """The rock the terrace sits on: its cells filled up to `top`, and round them a skirt that falls about a block
    and a half a cell, ragged, down to the rock that was there; only into air, never on the plinth, on the path or
    next to it (the path keeps its edges and its steps their low sides)."""
    soft = ("air", "cave_air", "snow") + PLANTS
    way = (g.use == land.PATH) | (g.h2 >= 0)
    cs = set()
    near = {}
    for (x, z) in cells:
        for a in range(-5, 6):
            for b in range(-5, 6):
                q = (x + a, z + b)
                if q in cells or q in plinth:
                    continue
                d = math.hypot(a, b)
                if d <= 4.6 and d < near.get(q, 99.0):
                    near[q] = d
    for q, d in list(near.items()) + [(p, 0.0) for p in cells]:
        x, z = q
        iz, ix = z - P.Z0, x - P.X0
        if d > 0 and way[iz - 1:iz + 2, ix - 1:ix + 2].any():
            continue
        t = top if d == 0 else top - int(round(d * 1.45 + (float(value(x, z, 4.0, 1757)) - 0.5) * 3.0))
        y = t
        while y > top - 40 and (w.is_air(x, y, z) or w.name(x, y, z) in soft):
            cs.add((x, y, z))
            y -= 1
    return rockwork.lay(w, cs, "summit", seed=1759, soft=soft)


def _summit_snow(w, g, cx, cz, T0):
    """Snow lying on the summit's rock: a layer or two where the rock is level enough to hold it, more in the lee
    of a step, none on the way up, on what was built, or near a lamp."""
    lamps = [(cx - PL + 1, cz + PL - 1), (cx + PL - 1, cz + PL - 1)]
    built = {(cx + dx, cz + dz) for dz, hw in LEDGE.items() for dx in range(-hw - 1, hw + 2)}
    rock = ("andesite", "tuff", "cobblestone", "gravel", "snow_block", "calcite", "diorite", "coarse_dirt",
            "mossy_cobblestone", "stone_bricks")
    n = 0
    for x in range(cx - 18, cx + 19):
        for z in range(cz - 18, cz + 19):
            r = math.hypot(x - cx, z - cz)
            if r > 18 or max(abs(x - cx), abs(z - cz)) <= PL + 1 or (x, z) in built:
                continue
            if any(math.hypot(x - lx, z - lz) < 5 for lx, lz in lamps):
                continue
            iz, ix = z - P.Z0, x - P.X0
            if not (0 <= iz < g.use.shape[0] and 0 <= ix < g.use.shape[1]) or g.use[iz, ix] == land.PATH \
                    or g.h2[iz, ix] >= 0:
                continue
            y = w.top(x, z) if hasattr(w, "top") else None
            if y is None:
                continue
            if w.name(x, y, z) not in rock or not w.is_air(x, y + 1, z):
                continue
            hs = [w.top(x + a, z + b) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))]
            hs = [h for h in hs if h is not None]
            if not hs or max(abs(h - y) for h in hs) > 2:
                continue                                                 # too steep to hold snow
            lee = sum(1 for h in hs if h > y)
            q = hash01(x, 3, z, 1751)
            if q > 0.25 + 0.15 * lee + (0.25 if r < 11 else 0.0):
                continue
            w.set(x, y + 1, z, "snow[layers=%d]" % (1 + (lee >= 1) + (lee >= 2 and q < 0.3)))
            n += 1
    return n


# ------------------------------------------------------------------------------------------------ helpers
def _disk(cx, cz, r):
    return np.hypot(land.XI - cx, land.ZI - cz) <= r


def _soft(w, x, y, z):
    return w.is_air(x, y, z) or w.name(x, y, z) in PLANTS


def _clear_plants(w, x, y, z):
    for yy in (y, y + 1):
        if w.name(x, yy, z) in PLANTS:
            w.set(x, yy, z, "air")


def _house(w, spec, y, style, seed, wings, door=None, chimney=None, ground=4):
    """A kit building on a lot (x1, z1, x2, z2, face). wings: list of wing() keyword dicts. Returns (canvas, lot)."""
    lot = T.Lot(spec[0], spec[1], spec[2], spec[3], spec[4], 2, "civic")
    c = lot.canvas(w, y)
    b = kit.Building(c, style, seed=seed, ground=ground, storey=4)
    for kw in wings:
        kw = dict(kw)
        rect = kw.pop("rect")
        b.wing(*rect, **kw)
    b.door(**(door or {}))
    if chimney:
        b.chimney(*chimney[:2], **(chimney[2] if len(chimney) > 2 else {}))
    b.build()
    return c, lot


HUT = kit.STYLES["craft"].but(base=kit.FIELDSTONE, roof=kit.SHINGLE)
CABIN = kit.STYLES["boards"]
MEAD = kit.STYLES["craft"].but(base=kit.FIELDSTONE, roof=kit.SHINGLE.but(eave=True), plaster=kit.CREAM)

def _stage_site(g, x, z, r=5.5):
    """No tree's crown over an NPC: the ground round a stage counts as built (trees keep their radius off it)."""
    m = _disk(x, z, r) & (g.use == land.FREE)
    g.use[m] = land.SITE


# ------------------------------------------------------------------------------------------------ the Tarn toll
TOLL = (-208, -231, -202, -226, "south")          # the toll house, north of the bridge's west end
TOLL_Y = 110                                      # house, porch and the keeper's landing level with the bridge's deck
BAR = (-207, -221)                                # the turnpike across the path at the bridge's west head
KEEPER = (-208, -222)                             # the keeper at the bar, in the path's north lane, facing west
LANDING = (-209, -225, -206, -223)                # flagstones between his porch and the path: the bar's pivot, his box
LEAD = (-215, -229, -210, -221)                   # the path west of the landing, where it jogs east and before


def plan_toll(g):
    g.level(TOLL[0] - 1, TOLL[1] - 1, TOLL[2] + 1, TOLL[3] + 2, TOLL_Y, margin=2)
    g.level(*LANDING, TOLL_Y, margin=1)
    # the path from the north-west: level with the landing where it jogs east (a step there ran half its width
    # and left its west edge two blocks over the bank), its steps down where it runs straight
    g.level(*LEAD, TOLL_Y, margin=2)
    _stage_site(g, KEEPER[0], KEEPER[1])


def toll(w, g, log=print):
    """(round islewalk) The keeper stood on an apron a block under the path, three blocks from the bar, which stood
    sunk a block into the ground. Now house, porch, landing, path and the bridge's deck lie level; the bar spans the
    path at the bridge's head, its pivot post on the house's side, the toll box beside it; the keeper stands at the
    bar in the path's north lane and faces the travellers coming down the path from the north-west."""
    if not w.inside(TOLL[0], 0, TOLL[1]):
        return
    c0 = Canvas(w, 0, 0, 0)
    c, lot = _house(w, TOLL, TOLL_Y, HUT, 1711,
                    [dict(rect=(0, 0, lot_w(TOLL) - 1, lot_d(TOLL) - 2), floors=1, stone=1, axis="x", prof="plain")],
                    door=dict(at=2), chimney=(lot_w(TOLL) - 2, 2, dict(rise=2)))
    W, D = lot.w, lot.d
    for x in (0, W - 1):                                                 # the porch: two posts, a lean-to
        for yy in range(1, 4):
            c.set(x, yy, D - 1, "spruce_fence")
    for x in range(-1, W + 1):
        c.set(x, 4, D - 1, stair("spruce", "north"))
    for x in range(0, W):
        mix_set(c, x, 0, D - 1, FLAGS)
    kit.note(c, "sign", W - 2, 3, D, face="south", text="toll")
    kit.lamp(c, 1, 3, D - 1, "hang")
    x1, z1, x2, z2 = LANDING
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            for yy in range(TOLL_Y + 3, TOLL_Y, -1):
                if w.name(x, yy, z) in SOIL + PLANTS:
                    w.set(x, yy, z, "air")
            if g.h2[z - P.Z0, x - P.X0] < 0 and w.name(x, TOLL_Y, z) in SOIL:
                mix_set(c0, x, TOLL_Y, z, FLAGS)
    bx, bz = BAR
    # the bar spans the path between its posts, just outside the path's edges (the model's posts stand off the cells'
    # middles: no chain or barrier in them, a block there showed beside the post)
    kit.note(c0, "tollbar", bx, _hat(g, bx, bz) + 1, bz, face="west")
    kit.note(c0, "tollbox", bx, TOLL_Y + 1, bz - 3, face="west")
    sx, sz = KEEPER
    kit.note(c0, "stage", sx, _hat(g, sx, sz) + 1, sz, name="tollkeeper", facing="west")
    kit.note(c0, "trollbones", -201, _hat(g, -201, -226) + 1, -226)
    kit.note(c0, "trollprint", -209, _hat(g, -209, -218) + 1, -218)
    w.marks["tarn_toll"] = [sx + 0.5, _hat(g, sx, sz) + 1.0, sz + 0.5]
    w.marks["troll_den"] = [-201.5, 107.0, -221.5]
    log("the Tarn toll: house %d x %d, the keeper at %d %d by the bar" % (W, D - 1, sx, sz))


def lot_w(spec):
    return (spec[2] - spec[0] + 1) if spec[4] in ("north", "south") else (spec[3] - spec[1] + 1)


def lot_d(spec):
    return (spec[3] - spec[1] + 1) if spec[4] in ("north", "south") else (spec[2] - spec[0] + 1)


# ------------------------------------------------------------------------------------------------ the Veil
DELL = (-175, -246, 13.0)                         # the plunge pool's dell: x, z, radius
GROT = (-186.0, -240.0, 3.6, 2.4)                 # the grotto under the outflow, behind the curtain
GROT_DOOR = ((-181, -246), (-182, -246), (-182, -245), (-183, -245), (-183, -244), (-184, -244), (-184, -243),
             (-184, -242))                        # the way in: a notch along the cliff's foot from the pool's shore
GROT_WINDOW = ((-182, -240), (-182, -239))        # open to the back of the falling water
GROT_Y = 93                                       # its floor block (the pool's ledge)


def veil(w, g, log=print):
    dx0, dz0, dr = DELL
    if not w.inside(dx0, 0, dz0):
        return
    c0 = Canvas(w, 0, 0, 0)
    rng = Rng(1721)
    n = 0
    # the dell: moss to the water's edge, azaleas, ferns, dripleaves standing in the pool
    for x in range(int(dx0 - dr) - 1, int(dx0 + dr) + 2):
        for z in range(int(dz0 - dr) - 1, int(dz0 + dr) + 2):
            d = math.hypot(x - dx0, z - dz0) + (hash01(x, 7, z, 1723) - 0.5) * 3
            if d > dr:
                continue
            iz, ix = z - P.Z0, x - P.X0
            y = int(g.H[iz, ix])
            wet = g.water[iz, ix] > -900
            if wet:
                top = int(g.water[iz, ix])
                near_bank = any(g.water[iz + b, ix + a] < -900 for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))
                r = hash01(x, 9, z, 1725)
                if near_bank and r < 0.16 and top - y >= 1 and w.name(x, top, z) == "water" and w.is_air(x, top + 1, z):
                    f = rng.pick(["north", "south", "east", "west"])
                    w.set(x, top, z, "big_dripleaf_stem[facing=%s,waterlogged=true]" % f)
                    w.set(x, top + 1, z, "big_dripleaf[facing=%s,tilt=none,waterlogged=false]" % f)
                elif r > 0.9 and w.name(x, top, z) == "water" and w.is_air(x, top + 1, z) and not near_bank:
                    w.set(x, top + 1, z, "lily_pad")
                continue
            if g.h2[iz, ix] >= 0 or y > 99 or w.name(x, y, z) not in SOIL + ("andesite", "cobblestone", "tuff"):
                continue
            r = hash01(x, 11, z, 1727)
            if w.name(x, y, z) in SOIL:
                w.set(x, y, z, "moss_block" if r < 0.8 else "rooted_dirt")
            else:                                                        # rock in the spray: green low down, bare higher
                wet_p = 0.85 - 0.07 * max(0, y - 93) - 0.03 * max(0.0, d - 6)
                if r >= wet_p:
                    continue
                w.set(x, y, z, "moss_block" if r < wet_p * 0.6 else "mossy_cobblestone")
            n += 1
            if not _soft(w, x, y + 1, z):
                continue
            _clear_plants(w, x, y + 1, z)
            r2 = hash01(x, 13, z, 1729)
            if w.name(x, y, z) != "moss_block":
                continue
            if r2 < 0.07:
                w.set(x, y + 1, z, "flowering_azalea" if hash01(x, 15, z, 1731) < 0.45 else "azalea")
            elif r2 < 0.22:
                w.set(x, y + 1, z, "moss_carpet")
            elif r2 < 0.36:
                w.set(x, y + 1, z, "fern")
            elif r2 < 0.42:
                w.set(x, y + 1, z, "large_fern[half=lower]")
                w.set(x, y + 2, z, "large_fern[half=upper]")
            elif r2 < 0.46:
                f = rng.pick(["north", "south", "east", "west"])
                w.set(x, y + 1, z, "small_dripleaf[facing=%s,half=lower,waterlogged=false]" % f)
                w.set(x, y + 2, z, "small_dripleaf[facing=%s,half=upper,waterlogged=false]" % f)
    # the grotto: a low dome under the stream's bed; its east side is the back of the falls
    gx, gz, rx, rz = GROT
    cells = []
    for x in range(int(gx - rx) - 1, int(gx + rx) + 2):
        for z in range(int(gz - rz) - 1, int(gz + rz) + 2):
            q = ((x - gx) / rx) ** 2 + ((z - gz) / rz) ** 2
            if q <= 1.0:
                cells.append((x, z, q))
    cells = [cl for cl in cells if (cl[0], cl[1]) not in GROT_DOOR + GROT_WINDOW]
    for (x, z) in GROT_DOOR:
        cells.append((x, z, 0.8))
    for (x, z) in GROT_WINDOW:
        cells.append((x, z, 0.95))
    floor = set()
    for (x, z, q) in cells:
        if g.water[z - P.Z0, x - P.X0] > -900 and int(g.water[z - P.Z0, x - P.X0]) <= GROT_Y:
            continue                                                     # the pool itself
        high = 3 + int(round(2.6 * (1 - q)))
        bed = int(g.H[z - P.Z0, x - P.X0])
        if (x, z) in GROT_DOOR and bed <= GROT_Y + 5:                    # too thin a roof: an open cut
            w.set(x, GROT_Y, z, "moss_block" if hash01(x, 17, z, 1733) < 0.6 else "mossy_cobblestone")
            for y in range(GROT_Y + 1, bed + 3):
                if not w.is_air(x, y, z):
                    w.set(x, y, z, "air")
            floor.add((x, z))
            continue
        if GROT_Y + high > bed - 3:
            high = bed - 3 - GROT_Y                                      # three blocks of rock stay under the stream
        if high < 2:
            continue
        r = hash01(x, 17, z, 1733)
        w.set(x, GROT_Y, z, "moss_block" if r < 0.62 else "clay" if r < 0.8 else "mossy_cobblestone")
        for y in range(GROT_Y + 1, GROT_Y + high + 1):
            w.set(x, y, z, "air")
        floor.add((x, z))
        top = GROT_Y + high
        r2 = hash01(x, 19, z, 1735)
        if r2 < 0.2 and high >= 4 and (x, z) not in GROT_DOOR + GROT_WINDOW:     # glow berries from the roof
            w.set(x, top, z, "cave_vines_plant[berries=%s]" % ("true" if r2 < 0.1 else "false"))
            w.set(x, top - 1, z, "cave_vines[age=25,berries=true]")
        r3 = hash01(x, 21, z, 1737)
        if r3 < 0.16:
            w.set(x, GROT_Y + 1, z, "moss_carpet")
        elif r3 < 0.24:
            w.set(x, GROT_Y + 1, z, "azalea")
    kit.note(c0, "curio", -188, GROT_Y + 1, -240, name="veil_grotto")
    w.marks["veil_grotto"] = [-187.5, GROT_Y + 1.0, -239.5]
    w.marks["veil_dell"] = [dx0 + 0.5, 93.0, dz0 + 0.5, dr]
    log("the Veil: %d cells of moss in the dell, a grotto of %d cells behind the falls" % (n, len(floor)))


# ------------------------------------------------------------------------------------------------ Moss's glade
GLADE = (-290, -311, 8.0)
CABIN_LOT = (-300, -315, -295, -308, "east")      # the hermit's hut, west of the glade's middle


def plan_glade(g):
    gx, gz, gr = GLADE
    m = _disk(gx, gz, gr + 3) & g.land & (g.h2 < 0)
    y = float(int(g.roads["hermit_path"]["h2"][-1]) // 2)                # the path walks in level
    g.glade_y = int(y)
    d = np.hypot(land.XI - gx, land.ZI - gz)
    t = np.clip((gr + 3 - d) / 3.0, 0, 1)
    g.Hf[:] = np.where(m, y * t + g.Hf * (1 - t), g.Hf)
    box = (land.XI >= CABIN_LOT[0] - 1) & (land.XI <= CABIN_LOT[2] + 1) & (land.ZI >= CABIN_LOT[1] - 1) & \
          (land.ZI <= CABIN_LOT[3] + 1)
    g.Hf[:] = np.where(box & (g.h2 < 0), y, g.Hf)
    flat = _disk(gx, gz, gr) | box                                       # the wood's floor meets it in easy steps
    far = ndimage.distance_transform_edt(~flat)
    ease = (far > 0) & (far < 9) & (g.h2 < 0) & g.land
    g.Hf[:] = np.where(ease, np.clip(g.Hf, y - far * 0.7, y + far * 0.7), g.Hf)
    site = (_disk(gx, gz, gr) | box) & (g.use == land.FREE)
    g.use[site] = land.SITE


def glade(w, g, log=print):
    gx, gz, gr = GLADE
    if not w.inside(gx, 0, gz):
        return
    y = g.glade_y
    c0 = Canvas(w, 0, 0, 0)
    for x in range(int(gx - gr) - 1, int(gx + gr) + 2):                  # the glade's floor: needles, moss, grass
        for z in range(int(gz - gr) - 1, int(gz + gr) + 2):
            if math.hypot(x - gx, z - gz) > gr or g.h2[z - P.Z0, x - P.X0] >= 0:
                continue
            yy = _hat(g, x, z)
            if w.name(x, yy, z) in SOIL:                                 # sun in the middle, needles under the eaves
                rim = math.hypot(x - gx, z - gz) / gr
                r = float(value(x, z, 4.5, 1741)) + (hash01(x, 3, z, 1741) - 0.5) * 0.16 + (rim - 0.5) * 0.5
                w.set(x, yy, z, "grass_block" if r < 0.52 else "moss_block" if r < 0.6 else "podzol" if r < 0.86
                      else "coarse_dirt")
    c, lot = _house(w, CABIN_LOT, y, CABIN, 1743,
                    [dict(rect=(0, 0, lot_w(CABIN_LOT) - 1, lot_d(CABIN_LOT) - 2), floors=1, stone=0, axis="x",
                          prof="tall")],
                    door=dict(at=3), chimney=(1, 2, dict(rise=2)))
    W, D = lot.w, lot.d
    for x in (1, W - 2):                                                 # a porch on two posts
        for yy in range(1, 4):
            c.set(x, yy, D - 1, "spruce_fence")
    for x in range(0, W):
        c.set(x, 4, D - 1, stair("spruce", "north"))
        mix_set(c, x, 0, D - 1, Mix([("spruce_planks", 3), ("dark_oak_planks", 1)], scale=1.5, seed=1745))
    kit.note(c, "bench", W - 2, 1, D - 1, face="south")
    kit.lamp(c, 1, 3, D, "hang")
    # his herb bed, fenced against the deer
    bx1, bz1, bx2, bz2 = gx - 3, gz + 4, gx + 1, gz + 6
    herbs = ("fern", "cornflower", "oxeye_daisy", "allium", "azure_bluet", "short_grass", "poppy")
    for x in range(bx1, bx2 + 1):
        for z in range(bz1, bz2 + 1):
            yy = _hat(g, x, z)
            edge = x in (bx1, bx2) or z in (bz1, bz2)
            _clear_plants(w, x, yy + 1, z)
            if edge:
                if not (x == bx1 + 2 and z == bz1):
                    w.set(x, yy + 1, z, "spruce_fence")
            else:
                w.set(x, yy, z, "rooted_dirt" if hash01(x, 5, z, 1747) < 0.5 else "coarse_dirt")
                w.set(x, yy + 1, z, herbs[int(hash01(x, 6, z, 1749) * len(herbs))])
    kit.note(c0, "stage", gx, y + 1, gz, name="hermit", facing="east")
    kit.note(c0, "writingdesk", gx - 2, y + 1, gz - 3, face="east")
    kit.note(c0, "bookstack", gx - 3, y + 1, gz - 2)
    kit.note(c0, "woodpile", gx - 5, y + 1, gz + 5, face="east")
    kit.note(c0, "choppingblock", gx - 2, y + 1, gz - 6)
    for (dx, dz) in ((4, -5), (-1, 7), (6, 4)):
        kit.note(c0, "birdhouse", gx + dx, _hat(g, gx + dx, gz + dz) + 1, gz + dz)
    w.marks["moss_glade"] = [gx + 0.5, y + 1.0, gz + 0.5]
    log("Moss's glade: y %d, hut %d x %d" % (y, W, D - 1))


# ------------------------------------------------------------------------------------------------ the Greenwell
WELL = (-336, 64, 5.4)                            # the spring's pool: x, z, radius


def plan_greenwell(g):
    wx, wz, wr = WELL
    XI, ZI = land.XI, land.ZI
    d = np.hypot(XI - wx, ZI - wz) + (land.fbm01(XI, ZI, 9, 2, land.SEED + 311) - 0.5) * 2.4
    around = (d <= wr + 6) & g.land & (g.h2 < 0)
    y = float(np.round(np.median(g.Hf[_disk(wx, wz, wr + 2)])))
    g.well_y = int(y)
    t = np.clip((wr + 6 - d) / 4.0, 0, 1)
    g.Hf[:] = np.where(around, y * t + g.Hf * (1 - t), g.Hf)
    pool = (d <= wr) & g.land & (g.h2 < 0)
    g.water[pool] = y - 1
    g.bed[pool] = y - 1 - 1.2 - 1.6 * np.clip(1 - d[pool] / wr, 0, 1)
    g.use[pool] = land.WATER
    g.well_pool = pool
    site = (d <= wr + 3) & ~pool & (g.use == land.FREE)
    g.use[site] = land.SITE


def greenwell(w, g, log=print):
    wx, wz, wr = WELL
    if not w.inside(wx, 0, wz):
        return
    c0 = Canvas(w, 0, 0, 0)
    y = g.well_y
    rng = Rng(1751)
    old = Mix([("mossy_stone_bricks", 4), ("mossy_cobblestone", 3), ("stone_bricks", 1.4), ("cracked_stone_bricks", 1.2)],
              scale=1.6, seed=1753)
    n = 0
    for x in range(wx - 12, wx + 13):
        for z in range(wz - 12, wz + 13):
            iz, ix = z - P.Z0, x - P.X0
            d = math.hypot(x - wx, z - wz)
            if g.well_pool[iz, ix]:
                bed = int(g.H[iz, ix])
                w.set(x, bed, z, "clay" if hash01(x, 3, z, 1755) < 0.4 else "mud")
                if w.name(x, y - 1, z) == "water" and w.is_air(x, y, z) and hash01(x, 4, z, 1757) < 0.12:
                    w.set(x, y, z, "lily_pad")
                continue
            if d > wr + 5.5 or g.h2[iz, ix] >= 0:
                continue
            yy = int(g.H[iz, ix])
            near = any(g.well_pool[iz + b, ix + a] for a in (-1, 0, 1) for b in (-1, 0, 1))
            ang = math.degrees(math.atan2(z - wz, x - wx)) % 360
            if near and 200 <= ang <= 340:                               # the well-head: an old wall round the north side
                h = 2 if 240 <= ang <= 300 else 1
                for k in range(0, h + 1):
                    mix_set(c0, x, yy + k, z, old)
                if h == 2 and 262 <= ang <= 278:
                    w.set(x, yy + 2, z, "chiseled_stone_bricks")
                n += 1
                continue
            if near and 60 <= ang <= 120:                                # three steps into the water on the south
                mix_set(c0, x, yy, z, old)
                continue
            if w.name(x, yy, z) in SOIL:
                r = hash01(x, 5, z, 1759)
                w.set(x, yy, z, "moss_block" if r < 0.5 else "podzol" if r < 0.75 else "mud" if near else "grass_block")
            if not _soft(w, x, yy + 1, z):
                continue
            _clear_plants(w, x, yy + 1, z)
            r2 = hash01(x, 6, z, 1761)
            if r2 < 0.12:
                w.set(x, yy + 1, z, "fern")
            elif r2 < 0.2:
                w.set(x, yy + 1, z, "large_fern[half=lower]")
                w.set(x, yy + 2, z, "large_fern[half=upper]")
            elif r2 < 0.25 and d > wr + 1.5:
                h = rng.int(4, 8)                                        # bamboo, grown out (stage 1: it grows no more)
                for k in range(h):
                    leaves = "large" if k >= h - 2 else "small" if k >= h - 4 else "none"
                    w.set(x, yy + 1 + k, z, "bamboo[age=1,leaves=%s,stage=1]" % leaves)
            elif r2 < 0.29:
                w.set(x, yy + 1, z, "blue_orchid")
    for (sx, sz) in ((wx - 1, wz + int(wr)), (wx, wz + int(wr)), (wx + 1, wz + int(wr))):
        iz, ix = sz - P.Z0, sx - P.X0
        if g.well_pool[iz, ix]:
            w.set(sx, y - 1, sz, stair("mossy_stone_brick", "south"))
    kit.note(c0, "offeringbowl", wx, y + 3, wz - int(wr) - 1, face="south")
    kit.note(c0, "stonebench", wx + 7, y + 1, wz + 4, face="west")
    w.marks["greenwell"] = [wx + 0.5, y + 1.0, wz + int(wr) + 2.5]
    log("the Greenwell: pool at y %d, %d stones of the old well-head" % (y - 1, n))


# ------------------------------------------------------------------------------------------------ the Sedge
SEDGE = (-203, 227, 30.0, 19.0)                   # the marsh: x, z, radii
SEDGE_Y = 67                                      # its water's top block; the hummocks' ground block is the same
WALK = [((-223, 208), (-223, 216)), ((-223, 216), (-209, 216)), ((-209, 216), (-209, 224))]   # the boardwalk's runs
STAND = (-212, 225, -206, 231)                    # the Heron Stand
DECKS = Mix([("spruce_slab", 4), ("dark_oak_slab", 1.2)], scale=1.3, seed=1771)


def _walk_cells():
    cells = {}
    for (a, b) in WALK:
        (x1, z1), (x2, z2) = a, b
        if x1 == x2:
            for z in range(min(z1, z2), max(z1, z2) + 1):
                for x in (x1, x1 + 1):
                    cells[(x, z)] = "z"
        else:
            for x in range(min(x1, x2), max(x1, x2) + 2):
                for z in (z1, z1 + 1):
                    cells[(x, z)] = "x"
    x1, z1, x2, z2 = STAND
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            cells[(x, z)] = "s"
    return cells


def plan_sedge(g):
    sx, sz, rx, rz = SEDGE
    XI, ZI = land.XI, land.ZI
    q = np.hypot((XI - sx) / rx, (ZI - sz) / rz) + (land.fbm01(XI, ZI, 22, 3, land.SEED + 321) - 0.5) * 0.7
    marsh = (q < 1.0) & g.main & (g.h2 < 0) & (g.use == land.FREE) & (g.water < -900) & (g.Hf < 69.8) & (g.ed > 6)
    marsh = ndimage.binary_opening(marsh, structure=np.ones((3, 3), bool))
    n = land.fbm01(XI, ZI, 9, 3, land.SEED + 323) * 0.7 + land.fbm01(XI, ZI, 3.5, 2, land.SEED + 325) * 0.3
    edge = ndimage.distance_transform_edt(marsh)
    pool = marsh & (n > 0.47) & (edge > 1.5)
    g.Hf[:] = np.where(marsh, SEDGE_Y + np.where(n < 0.24, 1.0, 0.0), g.Hf)        # a few dry knolls
    g.water[pool] = SEDGE_Y
    g.bed[pool] = SEDGE_Y - 1.2 - 0.9 * np.clip((n[pool] - 0.47) / 0.2, 0, 1)
    g.use[pool] = land.WATER
    g.use[marsh & ~pool] = land.SITE
    g.sedge, g.sedge_pool = marsh, pool


def mangrove(w, x, y, z, rng, wet, size=1):
    """A mangrove on its stilt roots; size 0 a young one, 1 grown, 2 old. (x, y, z): the first cell above the ground
    or the water. The crown is low and wide, in lobes, and trails a little at its rim."""
    h = (2, 3, 5)[size] + rng.int(0, 1 if size < 2 else 2)               # the trunk's length above the stilts
    stilt = (1, 2, 3)[size]
    low = -1 if wet else 0

    def root(xx, yy, zz):
        if not w.inside(xx, yy, zz):
            return
        nm = w.name(xx, yy, zz)
        if nm == "water":
            w.set(xx, yy, zz, "mangrove_roots[waterlogged=true]")
        elif w.is_air(xx, yy, zz) or nm in PLANTS + ("lily_pad", "moss_carpet"):
            w.set(xx, yy, zz, "mangrove_roots[waterlogged=false]")

    for k in range(low, stilt):
        root(x, y + k, z)
    ring = [(1, 0), (0, 1), (-1, 0), (0, -1), (1, 1), (-1, 1), (-1, -1), (1, -1)]
    start = rng.int(0, 3)
    arms = [ring[(start + i) % 4] for i in range(3 if size else 2)]
    if size == 2:
        arms.append(ring[4 + rng.int(0, 3)])
    for (dx, dz) in arms:                                                # each arm arches down and out
        for k in range(low, max(1, stilt - 1)):
            root(x + dx, y + k, z + dz)
        if size and rng.chance(0.6) and dx * dz == 0:
            for k in range(low, max(1, stilt - 2)):
                root(x + 2 * dx, y + k, z + 2 * dz)
    tx, tz = x, z
    lean = rng.pick(ring[:4]) if size and rng.chance(0.65) else None
    for k in range(stilt, stilt + h):
        if lean and k == stilt + (h + 1) // 2:
            w.set(tx, y + k, tz, "mangrove_log[axis=y]")
            flora.grown(w, tx, y + k, tz)
            tx, tz = tx + lean[0], tz + lean[1]
        w.set(tx, y + k, tz, "mangrove_log[axis=y]")
        flora.grown(w, tx, y + k, tz)
    top = y + stilt + h
    seed = rng.int(0, 9999)
    lobes = [(tx, top, tz, (1.7, 2.5, 3.1)[size] + rng.next() * 0.6)]
    for i in range((0, 1, 2)[size] + (1 if size and rng.chance(0.4) else 0)):
        dx, dz = ring[(start + 1 + 2 * i + rng.int(0, 1)) % 8]
        reach = 2 if size == 1 else 3
        lx, lz, ly = tx + dx * reach, tz + dz * reach, top - 1 + rng.int(0, 1)
        for j in range(1, reach):                                        # a bough carries the lobe
            w.set(tx + dx * j, top - 1, tz + dz * j, "mangrove_log[axis=%s]" % ("x" if dx and not dz else "z" if dz
                                                                                  and not dx else "y"))
            flora.grown(w, tx + dx * j, top - 1, tz + dz * j)
        lobes.append((lx, ly, lz, 1.7 + rng.next() * 0.7 + 0.3 * size))
    reach_all = 0.0
    for (lx, ly, lz, r) in lobes:
        R = int(r) + 1
        reach_all = max(reach_all, math.hypot(lx - x, lz - z) + r)
        for dy in range(-1, 3):
            for dx in range(-R, R + 1):
                for dz in range(-R, R + 1):
                    q = (dx / r) ** 2 + (dz / r) ** 2 + (dy / (1.5 if dy >= 0 else 1.1)) ** 2
                    q += 0.45 * (hash01(lx + dx, ly + dy, lz + dz, seed) - 0.5)
                    xx, yy, zz = lx + dx, ly + dy, lz + dz
                    if q <= 1.0 and w.inside(xx, yy, zz) and w.is_air(xx, yy, zz) and \
                            not flora.guarded_at(w, xx, yy, zz):
                        w.set(xx, yy, zz, "mangrove_leaves[persistent=true]")
                        if dy == -1 and q > 0.55 and hash01(xx, yy, zz, seed + 3) < 0.3:     # the rim trails
                            for k in range(1, 2 + int(hash01(xx, 1, zz, seed + 5) * 2)):
                                if w.inside(xx, yy - k, zz) and w.is_air(xx, yy - k, zz) and \
                                        not flora.guarded_at(w, xx, yy - k, zz):
                                    w.set(xx, yy - k, zz, "mangrove_leaves[persistent=true]")
    return reach_all


def sedge(w, g, log=print):
    sx, sz, rx, rz = SEDGE
    if not w.inside(sx, 0, sz):
        return
    c0 = Canvas(w, 0, 0, 0)
    rng = Rng(1773)
    walk = _walk_cells()
    zs, xs = np.nonzero(g.sedge)
    cells = [(ix + P.X0, iz + P.Z0) for iz, ix in zip(zs.tolist(), xs.tolist())]
    n_pool = 0
    for (x, z) in cells:
        if not w.inside(x, 0, z):
            continue
        iz, ix = z - P.Z0, x - P.X0
        y = int(g.H[iz, ix])
        r = hash01(x, 3, z, 1775)
        if g.sedge_pool[iz, ix]:
            n_pool += 1
            for yy in range(y - 1, y + 1):
                w.set(x, yy, z, "mud")
            if (x, z) not in walk and w.name(x, SEDGE_Y, z) == "water" and w.is_air(x, SEDGE_Y + 1, z) and r < 0.13:
                w.set(x, SEDGE_Y + 1, z, "lily_pad")
            continue
        w.set(x, y - 1, z, "mud")
        w.set(x, y, z, "mud" if r < 0.55 else "moss_block" if r < 0.72 else "grass_block" if r < 0.9 else "rooted_dirt")
        _clear_plants(w, x, y + 1, z)
        if (x, z) in walk or not w.is_air(x, y + 1, z):
            continue
        top = w.name(x, y, z)
        r2 = hash01(x, 5, z, 1777)
        if top == "mud":
            if r2 < 0.1:
                w.set(x, y + 1, z, "moss_carpet")
            continue
        if r2 < 0.3:
            w.set(x, y + 1, z, "short_grass")
        elif r2 < 0.48:
            w.set(x, y + 1, z, "tall_grass[half=lower]")
            w.set(x, y + 2, z, "tall_grass[half=upper]")
        elif r2 < 0.6:
            w.set(x, y + 1, z, "fern")
        elif r2 < 0.68:
            w.set(x, y + 1, z, "large_fern[half=lower]")
            w.set(x, y + 2, z, "large_fern[half=upper]")
        elif r2 < 0.74:
            w.set(x, y + 1, z, "blue_orchid")
    # the boardwalk on its piles, and the Heron Stand
    posts = 0
    for (x, z), kind in walk.items():
        iz, ix = z - P.Z0, x - P.X0
        y = int(g.H[iz, ix])
        if not g.sedge[iz, ix] and y >= SEDGE_Y + 1:
            continue                                                     # dry ground: the path's own
        for yy in range(SEDGE_Y + 1, SEDGE_Y + 4):
            if not w.is_air(x, yy, z):
                w.set(x, yy, z, "air")
        w.set(x, SEDGE_Y + 1, z, DECKS.at(x, 0, z) + "[type=bottom]")
        if kind == "s":
            x1, z1, x2, z2 = STAND
            if x in (x1, x2) and z in (z1, z2) or (x in (x1, x2) and z == (z1 + z2) // 2) or \
                    (z == z2 and x == (x1 + x2) // 2):
                for yy in range(y + 1, SEDGE_Y + 3):
                    w.set(x, yy, z, "spruce_log[axis=y]")
                posts += 1
    for (x, z), kind in walk.items():                                    # the walk's piles stand beside it, in pairs
        if kind == "s" or (z if kind == "z" else x) % 4:
            continue
        for (dx, dz) in (((-1, 0), (1, 0)) if kind == "z" else ((0, -1), (0, 1))):
            px, pz = x + dx, z + dz
            if (px, pz) in walk or not g.sedge[pz - P.Z0, px - P.X0] or not w.inside(px, 0, pz):
                continue
            for yy in range(int(g.H[pz - P.Z0, px - P.X0]) + 1, SEDGE_Y + 2):
                w.set(px, yy, pz, "spruce_log[axis=y]")
            _clear_plants(w, px, SEDGE_Y + 2, pz)
            posts += 1
    x1, z1, x2, z2 = STAND
    for x in range(x1, x2 + 1):                                          # the stand's rail on three sides
        for z in range(z1, z2 + 1):
            edge = x in (x1, x2) or z == z2
            if edge and w.name(x, SEDGE_Y + 1, z).endswith("_slab") and not (z == z1):
                w.set(x, SEDGE_Y + 2, z, "spruce_fence")
    flora.guard(w)
    # mangroves, away from the walk: a few old ones first, then the grown, then the young
    trees = []
    for size, want, apart in ((2, 4, 11), (1, 8, 7), (0, 7, 4)):
        tries, got = 0, 0
        while got < want and tries < 700:
            tries += 1
            x, z = rng.pick(cells)
            if not w.inside(x, 0, z) or min(abs(x - a) + abs(z - b) for (a, b) in walk) < (7, 6, 4)[size]:
                continue
            if any(math.hypot(x - a, z - b) < max(apart, r0 + 2) for (a, b, r0) in trees):
                continue
            iz, ix = z - P.Z0, x - P.X0
            wet = bool(g.sedge_pool[iz, ix])
            if wet and size == 0:
                continue                                                 # the young ones stand on the hummocks
            y = (SEDGE_Y if wet else int(g.H[iz, ix])) + 1
            if not w.is_air(x, y, z) and w.name(x, y, z) not in PLANTS + ("lily_pad", "moss_carpet"):
                continue
            for yy in (y, y + 1):
                if not w.is_air(x, yy, z):
                    w.set(x, yy, z, "air")
            trees.append((x, z, mangrove(w, x, y, z, rng, wet, size)))
            got += 1
    # the marsh's rim: the meadow goes rank and muddy before the water starts
    far = ndimage.distance_transform_edt(~g.sedge)
    zs2, xs2 = np.nonzero((far > 0) & (far <= 5) & (g.use == land.FREE) & g.main)
    for iz, ix in zip(zs2.tolist(), xs2.tolist()):
        x, z = ix + P.X0, iz + P.Z0
        if not w.inside(x, 0, z):
            continue
        y = int(g.H[iz, ix])
        if w.name(x, y, z) != "grass_block" or not _soft(w, x, y + 1, z):
            continue
        t = 1.0 - (float(far[iz, ix]) - 1) / 5.0
        r = hash01(x, 7, z, 1779)
        if r < 0.22 * t:
            w.set(x, y, z, "mud" if r < 0.1 * t else "moss_block" if r < 0.17 * t else "rooted_dirt")
            _clear_plants(w, x, y + 1, z)
            continue
        r2 = hash01(x, 9, z, 1781)
        if r2 < 0.5 * t:
            _clear_plants(w, x, y + 1, z)
            if r2 < 0.24 * t:
                w.set(x, y + 1, z, "tall_grass[half=lower]")
                w.set(x, y + 2, z, "tall_grass[half=upper]")
            elif r2 < 0.38 * t:
                w.set(x, y + 1, z, "large_fern[half=lower]")
                w.set(x, y + 2, z, "large_fern[half=upper]")
            else:
                w.set(x, y + 1, z, "fern")
    kit.note(c0, "bench", (x1 + x2) // 2, SEDGE_Y + 2, z2 - 1, face="north")
    kit.note(c0, "eeltraps", x1 + 1, SEDGE_Y + 2, z1 + 2)
    kit.lamp(c0, x2, SEDGE_Y + 4, z1, "post")
    w.marks["heron_stand"] = [(x1 + x2) / 2 + 0.5, SEDGE_Y + 1.5, (z1 + z2) / 2 + 0.5]
    w.marks["vista_sedge"] = [(x1 + x2) / 2 + 0.5, SEDGE_Y + 1.5, z2 - 0.5, 0.0]
    w.marks["sedge"] = [sx + 0.5, SEDGE_Y + 1.0, sz + 0.5, max(rx, rz)]
    log("the Sedge: %d cells, %d of them water, %d mangroves, %d piles" % (len(cells), n_pool, len(trees), posts))


# ------------------------------------------------------------------------------------------------ the Old Mead House
MEAD_LOT = (247, -147, 259, -140, "south")        # the house; its garden lies south of it, to z -131
MEAD_Y = 72                                       # one step above the mere path at its gate
GARDEN = (246, -139, 260, -130)
BEEKEEPER = (254, -134, "west")


def plan_mead(g):
    g.level(GARDEN[0] - 1, MEAD_LOT[1] - 1, GARDEN[2] + 1, GARDEN[3] + 1, MEAD_Y, margin=4)
    XI, ZI = land.XI, land.ZI
    lane = (ZI >= -135) & (ZI <= -133) & (XI >= 240) & (XI <= GARDEN[0]) & (g.h2 < 0)
    g.Hf[:] = np.where(lane & (XI >= 244), float(MEAD_Y), g.Hf)         # the lane's top two cells are the garden's level
    g.use[lane & (g.use == land.FREE)] = land.SITE


def mead(w, g, log=print):
    if not w.inside(MEAD_LOT[0], 0, MEAD_LOT[1]):
        return
    c0 = Canvas(w, 0, 0, 0)
    W, D = lot_w(MEAD_LOT), lot_d(MEAD_LOT)
    c, lot = _house(w, MEAD_LOT, MEAD_Y, MEAD, 1781,
                    [dict(rect=(0, 0, 8, D - 2), floors=2, stone=1, axis="x", jetty={"south": 1}, prof="tall"),
                     dict(rect=(9, 1, W - 1, D - 2), floors=1, stone=1, axis="z", prof="plain")],
                    door=dict(at=3), chimney=(7, 2, dict(rise=3, wide=2)), ground=5)
    kit.note(c, "sign", 5, 4, D, face="south", text="mead")
    kit.note(c, "meadbarrels", 10, 1, D - 1, face="south")
    kit.note(c, "bench", 1, 1, D - 1, face="south")
    kit.lamp(c, 2, 3, D, "wall", back="north")
    # the garden: a dry-stone wall, a gate to the lane, beds of flowers, the hives along the east wall
    x1, z1, x2, z2 = GARDEN
    flowers = ("cornflower", "oxeye_daisy", "allium", "poppy", "dandelion", "azure_bluet", "pink_tulip", "white_tulip",
               "orange_tulip", "lily_of_the_valley")
    path = Mix([("dirt_path", 5), ("coarse_dirt", 2), ("gravel", 1)], scale=1.4, seed=1783)
    bx, bz, _ = BEEKEEPER
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            edge = x in (x1, x2) or z == z2
            y = MEAD_Y
            _clear_plants(w, x, y + 1, z)
            if edge:
                gate = x == x1 and abs(z - bz) <= 1
                pier = (x in (x1, x2) and z in (z1, z2)) or (x == x1 and abs(z - bz) == 2) or \
                    (z == z2 and (x - x1) % 5 == 0) or (x == x2 and (z - z1) % 5 == 0)
                mossy = hash01(x, 3, z, 1785) < 0.35
                if gate:
                    mix_set(c0, x, y, z, path)
                elif pier:
                    w.set(x, y + 1, z, "mossy_cobblestone" if mossy else "cobblestone")
                    if x == x1 and abs(z - bz) == 2:
                        w.set(x, y + 2, z, "cobblestone_wall")
                else:                                                    # a low dry-stone wall between its piers
                    w.set(x, y + 1, z, "mossy_cobblestone_wall" if mossy else "cobblestone_wall")
                continue
            on_walk = abs(z - bz) <= 1 and x <= bx + 1 or (abs(x - (MEAD_LOT[0] + 3)) <= 1 and z <= bz)
            if on_walk:
                mix_set(c0, x, y, z, path)
            elif w.is_air(x, y + 1, z) and x < x2 - 2:
                r = hash01(x, 5, z, 1787)
                if r < 0.45:
                    w.set(x, y + 1, z, flowers[int(hash01(x // 2, 6, z // 2, 1789) * len(flowers))])
                elif r < 0.6:
                    w.set(x, y + 1, z, "short_grass")
    for x in range(241, x1):                                             # the lane from the mere path to the gate
        for z in range(bz - 1, bz + 2):
            y = _hat(g, x, z)
            if g.h2[z - P.Z0, x - P.X0] < 0 and w.name(x, y, z) in SOIL:
                mix_set(c0, x, y, z, path)
                _clear_plants(w, x, y + 1, z)
                if _hat(g, x - 1, z) == y - 1 and w.is_air(x, y + 1, z):                 # a step up from the path
                    w.set(x, y, z, stair("cobblestone", "east"))
    for k, z in enumerate((z1 + 1, z1 + 3, z1 + 5, z1 + 7)):
        kit.note(c0, "hive", x2 - 1, MEAD_Y + 1, z, face="west", empty=(k == 3))
    kit.note(c0, "stage", bx, MEAD_Y + 1, bz, name="beekeeper", facing="west")
    kit.note(c0, "honeytable", bx + 2, MEAD_Y + 1, bz + 2, face="west")
    w.marks["mead_house"] = [bx + 0.5, MEAD_Y + 1.0, bz + 0.5]
    # the mere's jetty, at the path's end
    jx, jz1, jz2 = 245, -127, -119
    wy = int(P.MERE[3])
    n = 0
    for z in range(jz1, jz2 + 1):
        for x in (jx, jx + 1):
            iz, ix = z - P.Z0, x - P.X0
            if g.water[iz, ix] < -900 and int(g.H[iz, ix]) > wy:
                continue
            for yy in (wy + 1, wy + 2, wy + 3):
                if not w.is_air(x, yy, z):
                    w.set(x, yy, z, "air")
            w.set(x, wy + 1, z, DECKS.at(x, 0, z) + "[type=bottom]")
            n += 1
            if z % 3 == 0 or z == jz2:
                for yy in range(int(g.H[iz, ix]) + 1, wy + 1):
                    w.set(x, yy, z, "spruce_log[axis=y]")
                if z == jz2:
                    w.set(x, wy + 1, z, "spruce_log[axis=y]")
    kit.note(c0, "rowboat", jx - 2, wy + 1, jz2 - 2, face="south")
    kit.lamp(c0, jx + 1, wy + 3, jz2, "post")
    w.marks["mere_jetty"] = [jx + 1.0, wy + 1.5, jz2 + 0.5]
    w.marks["vista_mere"] = [jx + 1.0, wy + 1.5, jz2 - 0.5, 0.0]
    log("the Old Mead House: %d x %d, garden to z %d; the mere's jetty %d cells" % (W, D - 1, z2, n))


# ------------------------------------------------------------------------------------------------ the mushroom grounds
CAPWOOD = (305, -195, 12.0, 23.0)                 # round the Forager's hollow (timber.HOLLOW): from, to
RING = (-264, -293, 7.5)                          # the Toadstool Ring in the Whisperwood, beside the hermit's path
FUNGI = ("red_mushroom", "brown_mushroom")


def _flat(g, x, z, most=1.3):
    iz, ix = z - P.Z0, x - P.X0
    patch = g.Hf[iz - 1:iz + 2, ix - 1:ix + 2]
    return float(patch.max() - patch.min()) <= most


def plan_caps(g):
    """Where the great mushrooms stand. Each foot is a site cell: no tree's crown comes over a cap."""
    rng = Rng(1801)
    cx, cz, r0, r1 = CAPWOOD
    caps = []
    tries = 0
    while len(caps) < 11 and tries < 900:
        tries += 1
        a, d = rng.next() * math.tau, r0 + (r1 - r0) * math.sqrt(rng.next())
        x, z = int(round(cx + d * math.cos(a))), int(round(cz + d * math.sin(a)))
        iz, ix = z - P.Z0, x - P.X0
        if g.use[iz, ix] != land.FREE or g.water[iz, ix] > -900 or not _flat(g, x, z):
            continue
        if (g.h2[iz - 3:iz + 4, ix - 3:ix + 4] >= 0).any() or (g.use[iz - 2:iz + 3, ix - 2:ix + 3] != land.FREE).any():
            continue
        if any(math.hypot(x - a2, z - b2) < 7.5 for (a2, b2, *_rest) in caps):
            continue
        kind = "red" if rng.chance(0.5) else "brown"
        size = rng.weighted([(0, 2), (1, 4), (2, 3)])                    # young, grown, old
        h = (2, 5, 8)[size] + rng.int(0, (1, 2, 3)[size])
        r = (1, 2, 3)[size] + (1 if kind == "brown" and size and rng.chance(0.5) else 0)
        lean = rng.pick([(1, 0), (-1, 0), (0, 1), (0, -1)]) if size == 2 and rng.chance(0.6) else None
        caps.append((x, z, kind, h, r, lean))
    rx, rz, rr = RING
    ring = []
    for k in range(7):                                                   # four grown ones and three young, with gaps
        a = k * math.tau / 7 + 0.35
        d = rr + (hash01(k, 3, 0, 1803) - 0.5) * 1.4
        x, z = int(round(rx + d * math.cos(a))), int(round(rz + d * math.sin(a)))
        if g.h2[z - P.Z0, x - P.X0] >= 0 or g.water[z - P.Z0, x - P.X0] > -900:
            continue
        young = k in (1, 3, 5)
        ring.append((x, z, "red", (2 + k % 2 if young else 4 + (k * 3) % 4), (1 if young else 2), None))
    g.caps, g.cap_ring = caps, ring
    for (x, z, *_rest) in caps:
        g.use[z - P.Z0, x - P.X0] = land.SITE
    m = _disk(rx, rz, rr + 2.5) & (g.use == land.FREE)
    g.use[m] = land.SITE


def caps(w, g, log=print):
    n = 0
    big = []
    for group, (ccx, ccz) in ((g.caps, CAPWOOD[:2]), (g.cap_ring, RING[:2])):
        for (x, z, kind, h, r, lean) in group:
            if not w.inside(x, 0, z):
                continue
            y = _hat(g, x, z)
            for dx in range(-r - 2, r + 3):                              # the ground under a cap: needles, moss, spawn
                for dz in range(-r - 2, r + 3):
                    d = math.hypot(dx, dz) + (hash01(x + dx, 5, z + dz, 1805) - 0.5) * 1.4
                    if d > r + 1.4 or g.h2[z + dz - P.Z0, x + dx - P.X0] >= 0:
                        continue
                    yy = _hat(g, x + dx, z + dz)
                    if w.name(x + dx, yy, z + dz) not in SOIL:
                        continue
                    q = hash01(x + dx, 7, z + dz, 1807)
                    w.set(x + dx, yy, z + dz, "podzol" if q < 0.62 else "moss_block" if q < 0.86 else "rooted_dirt")
                    if (dx or dz) and _soft(w, x + dx, yy + 1, z + dz):
                        _clear_plants(w, x + dx, yy + 1, z + dz)
                        q2 = hash01(x + dx, 9, z + dz, 1809)
                        if q2 < 0.1 and w.name(x + dx, yy, z + dz) == "podzol":
                            w.set(x + dx, yy + 1, z + dz, FUNGI[int(q2 * 20) % 2])
                        elif q2 < 0.2:
                            w.set(x + dx, yy + 1, z + dz, "fern")
            _clear_plants(w, x, y + 1, z)
            top = flora.great_cap(w, x, y + 1, z, kind, h, r, lean)
            if group is g.caps and h >= 5:
                big.append((x, y + 1, z, top))
            n += 1
    rx, rz, rr = RING
    if w.inside(rx, 0, rz):                                              # inside the ring: moss, and nothing else grows
        c0 = Canvas(w, 0, 0, 0)
        for x in range(int(rx - rr) - 1, int(rx + rr) + 2):
            for z in range(int(rz - rr) - 1, int(rz + rr) + 2):
                d = math.hypot(x - rx, z - rz)
                if d > rr - 1.2 or g.h2[z - P.Z0, x - P.X0] >= 0:
                    continue
                y = _hat(g, x, z)
                if w.name(x, y, z) in SOIL:
                    w.set(x, y, z, "moss_block" if hash01(x, 11, z, 1811) < 0.8 else "podzol")
                    _clear_plants(w, x, y + 1, z)
                    if abs(d - (rr - 2.4)) < 0.5 and hash01(x, 13, z, 1813) < 0.45:      # the small ring inside
                        w.set(x, y, z, "podzol")
                        w.set(x, y + 1, z, "red_mushroom")
        kit.note(c0, "curio", rx, _hat(g, rx, rz) + 1, rz, name="toadstool_ring")
        w.marks["toadstool_ring"] = [rx + 0.5, _hat(g, rx, rz) + 1.0, rz + 0.5, rr]
    cx, cz = CAPWOOD[:2]
    if w.inside(cx, 0, cz):
        w.marks["capwood"] = [cx + 0.5, _hat(g, cx, cz) + 1.0, cz + 0.5, CAPWOOD[3]]
        big.sort(key=lambda b: math.atan2(b[2] - cz, b[0] - cx))                  # three, well apart round the hollow
        for k in range(min(3, len(big))):
            x, y, z, top = big[(k * len(big)) // 3]
            w.marks["glowcap_%d" % k] = [x + 0.5, float(y), z + 0.5, list(top) if top else None]
    log("the mushroom grounds: %d great caps (the Capwood %d, the Toadstool Ring %d)" % (n, len(g.caps),
                                                                                         len(g.cap_ring)))


# ------------------------------------------------------------------------------------------ the Whisper Shrine
SHRINE = (-306, -370, 7.5)                        # the old shrine's precinct in the Whisperwood: x, z, radius
ELDERS = [("t370", -14, 2, 1), ("t350", 5, -15, 0), ("t188", 4, 15, 2)]   # the oldest trees: shape, du, dv, turn
STONES = [(205, 3), (252, 2), (300, 4), (338, 2), (118, 3), (70, 4), (158, 2)]   # the ring: degrees, height
OLD = Mix([("mossy_stone_bricks", 4), ("stone_bricks", 2.2), ("mossy_cobblestone", 2.4), ("cobblestone", 1.4),
           ("cracked_stone_bricks", 0.8), ("andesite", 1.0)], scale=1.7, seed=1901)
MENHIR = Mix([("tuff", 3), ("andesite", 2), ("mossy_cobblestone", 1.6), ("cobblestone", 1.0)], scale=1.4, seed=1903)


def plan_shrine(g):
    cx, cz, r = SHRINE
    y = float(int(g.roads["shrine_path"]["h2"][-1]) // 2) if "shrine_path" in g.roads else \
        float(round(float(g.Hf[cz - P.Z0, cx - P.X0])))
    g.shrine_y = int(y)
    d = np.hypot(land.XI - cx, land.ZI - cz)
    road = g.h2 >= 0
    inner = (d <= r + 0.5) & ~road
    g.Hf[:] = np.where(inner, y, g.Hf)
    far = d - (r + 0.5)
    skirt = (far > 0) & (far < 8) & ~road & (g.water < -900)
    g.Hf[:] = np.where(skirt, np.clip(g.Hf, y - far * 0.6, y + far * 0.6), g.Hf)
    g.use[inner & (g.use == land.FREE)] = land.SITE
    for (_n, du, dv, _t) in ELDERS:                                      # each elder's foot: the wood keeps off it
        m = _disk(cx + du, cz + dv, 3.0) & (g.use == land.FREE)
        g.use[m] = land.SITE


def shrine(w, g, log=print):
    """An old shrine of the island's first people under the Whisperwood's oldest trees: a ring of standing
    stones on mossy flags, in the middle a small stone canopy over the altar stone with a bell under its roof."""
    cx, cz, r = SHRINE
    if not w.inside(cx, 0, cz):
        return
    y = g.shrine_y
    c0 = Canvas(w, 0, 0, 0)
    for x in range(int(cx - r) - 2, int(cx + r) + 3):                    # the floor: flags that the moss is taking
        for z in range(int(cz - r) - 2, int(cz + r) + 3):
            if not w.inside(x, y, z) or g.h2[z - P.Z0, x - P.X0] >= 0:
                continue
            d = math.hypot(x - cx, z - cz) + (float(value(x, z, 3.0, 1905)) - 0.5) * 3.0
            if d > r + 0.4:
                continue
            for yy in (y + 1, y + 2):
                if w.name(x, yy, z) in PLANTS:
                    w.set(x, yy, z, "air")
            q = hash01(x, 3, z, 1907)
            if d > r - 1.6:
                w.set(x, y, z, "moss_block" if q < 0.55 else "podzol" if q < 0.8 else OLD.at(x, y, z))
                if q > 0.86 and w.is_air(x, y + 1, z):
                    w.set(x, y + 1, z, "fern")
            else:
                w.set(x, y, z, OLD.at(x, y, z) if q > 0.16 else "moss_block")
                if q > 0.93 and math.hypot(x - cx, z - cz) > 3.6 and w.is_air(x, y + 1, z):
                    w.set(x, y + 1, z, "moss_carpet")
    east = None
    for (deg, h) in STONES:                                              # the standing stones (the east is the way in)
        a = math.radians(deg)
        x, z = int(round(cx + (r - 1.0) * math.cos(a))), int(round(cz + (r - 1.0) * math.sin(a)))
        if g.h2[z - P.Z0, x - P.X0] >= 0:
            continue
        for k in range(1, h + 1):
            w.set(x, y + k, z, MENHIR.at(x, y + k, z))
        if h >= 3:                                                       # a broad one: a second stone leans on it
            sx, sz = x + (1 if math.cos(a) < 0 else -1) * (deg % 2), z + (1 if deg % 2 == 0 else 0)
            if (sx, sz) != (x, z) and g.h2[sz - P.Z0, sx - P.X0] < 0:
                for k in range(1, h - 1):
                    w.set(sx, y + k, sz, MENHIR.at(sx, y + k, sz))
        top = "mossy_cobblestone_slab[type=bottom]" if deg % 3 else "moss_carpet"
        if w.is_air(x, y + h + 1, z):
            w.set(x, y + h + 1, z, top)
    for k in range(3):                                                   # one has fallen, long ago
        fx, fz = cx - 2 + k, cz + int(r) - 2
        w.set(fx, y + 1, fz, MENHIR.at(fx, y + 1, fz))
    w.set(cx - 2, y + 2, cz + int(r) - 2, "moss_carpet")
    # the canopy: a step, four pillars, a low stone roof; the altar stone under it, the bell over the stone
    def side(dx, dz, m):
        return ("east" if dx < 0 else "west") if abs(dx) == m else ("south" if dz < 0 else "north")

    for dx in range(-3, 4):
        for dz in range(-3, 4):
            m = max(abs(dx), abs(dz))
            x, z = cx + dx, cz + dz
            mossy = hash01(dx, 1, dz, 1909) < 0.6
            if m == 3 and abs(dx) == abs(dz):
                w.set(x, y + 1, z, "mossy_stone_brick_slab[type=bottom]")
            elif m == 3:
                w.set(x, y + 1, z, stair("mossy_stone_brick" if mossy else "stone_brick", side(dx, dz, 3)))
            else:
                w.set(x, y + 1, z, OLD.at(x, y + 1, z) if (dx, dz) != (0, 0) else "chiseled_tuff_bricks")
            # the roof: eaves that reach over the step, two courses stepping in, a cap
            if m == 3:
                w.set(x, y + 6, z, "mossy_stone_brick_slab[type=top]" if abs(dx) == abs(dz) else
                      stair("mossy_stone_brick" if mossy else "stone_brick", side(dx, dz, 3), top=True))
                if abs(dx) != abs(dz) and hash01(dx, 4, dz, 1915) < 0.4:
                    w.set(x, y + 7, z, "moss_carpet")
            elif m == 2:
                w.set(x, y + 6, z, OLD.at(x, y + 6, z))
                w.set(x, y + 7, z, "mossy_stone_brick_slab[type=bottom]" if abs(dx) == abs(dz) else
                      stair("mossy_stone_brick" if mossy else "stone_brick", side(dx, dz, 2)))
            elif m == 1:
                w.set(x, y + 6, z, "tuff_brick_slab[type=top]")
                w.set(x, y + 7, z, OLD.at(x, y + 7, z))
                w.set(x, y + 8, z, "mossy_stone_brick_slab[type=bottom]" if abs(dx) == abs(dz) else
                      stair("stone_brick", side(dx, dz, 1)))
            else:
                w.set(x, y + 6, z, "chiseled_tuff_bricks")
                w.set(x, y + 7, z, "tuff_bricks")
                w.set(x, y + 8, z, "tuff_bricks")
                w.set(x, y + 9, z, "mossy_stone_brick_slab[type=bottom]")
    for dx in (-2, 2):
        for dz in (-2, 2):
            w.set(cx + dx, y + 2, cz + dz, "chiseled_tuff")
            for yy in (3, 4):
                w.set(cx + dx, y + yy, cz + dz, "polished_tuff")
            w.set(cx + dx, y + 5, cz + dz, "chiseled_tuff_bricks")
    w.set(cx + 2, y + 4, cz + 2, "mossy_stone_bricks")
    w.set(cx, y + 5, cz, "bell[attachment=ceiling,facing=east]")
    w.set(cx, y + 2, cz, "polished_tuff")                                # the altar stone
    kit.note(c0, "offeringbowl", cx, y + 3, cz)
    kit.note(c0, "candles", cx + 1, y + 2, cz - 1, facing="east")
    kit.note(c0, "candles", cx - 1, y + 2, cz + 1, facing="south")
    kit.lamp(c0, cx + 5, y + 1, cz - 3, "post")
    kit.lamp(c0, cx + 5, y + 1, cz + 3, "post")
    # the painter's stone: a seat that looks at the shrine from the way in
    px, pz = cx + int(r) - 3, cz + 3
    w.set(px, y + 1, pz, "mossy_cobblestone")
    w.set(px + 1, y + 1, pz, "mossy_cobblestone_slab[type=bottom]")
    kit.note(c0, "paintstone", px, y + 2, pz)
    # the oldest trees stand round it
    lib = flora.Library()
    flora.prepare(w)
    n = 0
    for (name, du, dv, turn) in ELDERS:
        t = lib.trees.get(name)
        x, z = cx + du, cz + dv
        if t is None or not w.inside(x, 0, z):
            continue
        ty = _hat(g, x, z)
        for dx in range(-3, 4):
            for dz in range(-3, 4):
                if math.hypot(dx, dz) <= 3.2 and w.inside(x + dx, ty, z + dz):
                    yy = _hat(g, x + dx, z + dz)
                    if w.name(x + dx, yy, z + dz) in SOIL and math.hypot(x + dx - cx, z + dz - cz) > r:
                        w.set(x + dx, yy, z + dz, "podzol" if hash01(x + dx, 5, z + dz, 1913) < 0.6 else "rooted_dirt")
                        _clear_plants(w, x + dx, yy + 1, z + dz)
        if flora.stamp(w, t, x, ty + 1, z, r=turn):
            n += 1
    w.marks["whisper_shrine"] = [cx + 0.5, y + 2.0, cz + 0.5, r]
    w.marks["bell_shrine"] = [cx + 0.5, y + 5, cz + 0.5]
    w.marks["paint_stone"] = [px + 0.5, y + 2.0, pz + 0.5]
    w.marks["spawn_whisperwood"] = [cx + r - 0.5, y + 1.0, cz + 0.5, 90.0]
    log("the Whisper Shrine: y %d, %d standing stones, %d elder trees" % (y, len(STONES), n))


# ------------------------------------------------------------------------------------ small places on the roads
PITCH = (24, -61, 31, -57)                        # the road mender's pitch in the Crossways' corner
YARD = (226, -162)                                # the beekeeper's out-yard, on the mere path (found near here)
SHOULDER = (-216, -84)                            # the cairn on Skyreach's shoulder, on the summit path (near here)


def plan_small(g):
    x1, z1, x2, z2 = PITCH
    y = int(g.h2[-56 - P.Z0, 26 - P.X0]) // 2 if g.h2[-56 - P.Z0, 26 - P.X0] >= 0 else \
        int(round(float(g.Hf[z2 - P.Z0, x1 - P.X0])))
    g.pitch_y = y
    g.level(x1, z1, x2, z2, y, margin=3)
    g.small = {}
    for key, (x, z), reach, r in (("yard", YARD, 12, 4.3), ("shoulder", SHOULDER, 14, 1.6)):
        spot = None
        for rr in range(3, reach + 1):                                   # the nearest level spot beside the path
            for k in range(24):
                a = k * math.tau / 24
                px, pz = int(round(x + rr * math.cos(a))), int(round(z + rr * math.sin(a)))
                iz, ix = pz - P.Z0, px - P.X0
                q = int(r) + 1
                if (g.use[iz - q:iz + q + 1, ix - q:ix + q + 1] != land.FREE).any():
                    continue
                if (g.water[iz - q:iz + q + 1, ix - q:ix + q + 1] > -900).any():
                    continue
                patch = g.Hf[iz - q:iz + q + 1, ix - q:ix + q + 1]
                if float(patch.max() - patch.min()) > (1.6 if key == "yard" else 4.5):
                    continue
                near = g.h2[iz - q - 3:iz + q + 4, ix - q - 3:ix + q + 4] >= 0
                if not near.any():
                    continue
                spot = (px, pz)
                break
            if spot:
                break
        if spot:
            g.small[key] = spot
            m = _disk(spot[0], spot[1], r) & (g.use == land.FREE)
            g.Hf[:] = np.where(m, float(round(float(g.Hf[spot[1] - P.Z0, spot[0] - P.X0]))), g.Hf)
            g.use[m] = land.SITE


def small(w, g, log=print):
    c0 = Canvas(w, 0, 0, 0)
    done = []
    x1, z1, x2, z2 = PITCH
    if w.inside(x1, 0, z1) and w.inside(x2, 0, z2):
        y = g.pitch_y
        for x in range(x1, x2 + 1):                                      # trodden ground, the work's litter
            for z in range(z1, z2 + 1):
                if g.h2[z - P.Z0, x - P.X0] >= 0 or w.name(x, y, z) not in SOIL:
                    continue
                q = hash01(x, 3, z, 1921)
                w.set(x, y, z, "coarse_dirt" if q < 0.5 else "gravel" if q < 0.72 else "cobblestone" if q < 0.82
                      else "grass_block")
                _clear_plants(w, x, y + 1, z)
        hx, hz = x1 + 1, z1 + 1                                          # the heap of setts he lays the roads with
        for dx, dz, k in ((0, 0, 2), (1, 0, 1), (0, 1, 1), (1, 1, 1), (2, 0, 0), (-1, 0, 0), (0, -1, 0), (2, 1, 0)):
            x, z = hx + dx, hz + dz
            if not (x1 <= x <= x2 and z1 - 1 <= z <= z2):
                continue
            for yy in range(1, k + 1):
                w.set(x, y + yy, z, "cobblestone" if hash01(x, yy, z, 1923) < 0.7 else "andesite")
            w.set(x, y + k + 1, z, "cobblestone_slab[type=bottom]" if hash01(x, 9, z, 1925) < 0.6 else
                  "andesite_slab[type=bottom]")
        kit.note(c0, "stage", x1 + 3, y + 1, z2 - 1, name="dust", facing="south")
        kit.note(c0, "handcart", x2 - 1, y + 1, z1 + 1, facing="west")
        kit.note(c0, "roadtools", x1 + 4, y + 1, z1, facing="south")
        kit.note(c0, "bench", x2, y + 1, z2 - 1, facing="south")
        w.marks["menders_pitch"] = [x1 + 4.5, y + 1.0, z2 - 0.5]
        done.append("the mender's pitch at the Crossways")
    spot = g.small.get("yard")
    if spot and w.inside(spot[0], 0, spot[1]):
        x, z = spot
        y = _hat(g, x, z)
        gate = 0.0                                                       # the gap looks at the path
        best = 1e9
        for dx in range(-12, 13):
            for dz in range(-12, 13):
                if g.h2[z + dz - P.Z0, x + dx - P.X0] >= 0 and math.hypot(dx, dz) < best:
                    best, gate = math.hypot(dx, dz), math.degrees(math.atan2(dz, dx)) % 360
        for dx in range(-4, 5):
            for dz in range(-4, 5):
                d = math.hypot(dx, dz)
                ring = (max(abs(dx), abs(dz)) == 3 and abs(dx) + abs(dz) <= 5) or (abs(dx), abs(dz)) == (2, 2)
                if not (ring or max(abs(dx), abs(dz)) < 3) or not w.inside(x + dx, y, z + dz) \
                        or g.h2[z + dz - P.Z0, x + dx - P.X0] >= 0:
                    continue
                yy = _hat(g, x + dx, z + dz)
                if w.name(x + dx, yy, z + dz) not in SOIL:
                    continue
                _clear_plants(w, x + dx, yy + 1, z + dz)
                if ring:                                                 # a low dry-stone ring, one gap in it
                    a = math.degrees(math.atan2(dz, dx)) % 360
                    if min(abs(a - gate), 360 - abs(a - gate)) > 20:
                        w.set(x + dx, yy + 1, z + dz, "mossy_cobblestone_wall" if hash01(x + dx, 5, z + dz, 1933) < 0.45
                              else "cobblestone_wall")
                else:
                    q = hash01(x + dx, 7, z + dz, 1935)
                    if q < 0.34 and (dx, dz) not in ((0, -1), (-1, 1), (1, 1), (0, 0)):
                        w.set(x + dx, yy + 1, z + dz, ("oxeye_daisy", "cornflower", "dandelion", "allium")[int(q * 11.7) % 4])
        for k, (dx, dz) in enumerate(((0, -1), (-1, 1), (1, 1))):
            kit.note(c0, "hive", x + dx, _hat(g, x + dx, z + dz) + 1, z + dz, face="west", empty=(k == 2))
            if w.name(x + dx, _hat(g, x + dx, z + dz) + 1, z + dz) in PLANTS:
                w.set(x + dx, _hat(g, x + dx, z + dz) + 1, z + dz, "air")
        w.marks["hive_yard"] = [x + 0.5, y + 1.0, z + 0.5]
        done.append("the hive yard at %d %d" % (x, z))
    spot = g.small.get("shoulder")
    if spot and w.inside(spot[0], 0, spot[1]):
        x, z = spot
        y = _hat(g, x, z)
        for dx in (0, 1):                                                # the cairn every climber adds a stone to
            for dz in (0, 1):
                _clear_plants(w, x + dx, _hat(g, x + dx, z + dz) + 1, z + dz)
                for yy in range(_hat(g, x + dx, z + dz) + 1, y + 2 + (1 if (dx, dz) == (0, 0) else 0)):
                    w.set(x + dx, yy, z + dz, "cobblestone" if hash01(x + dx, yy, z + dz, 1941) < 0.6 else "andesite")
        w.set(x, y + 3, z, "cobblestone_wall")
        w.set(x + 1, y + 2, z, "cobblestone_slab[type=bottom]")
        w.set(x, y + 2, z + 1, "andesite_wall")
        w.set(x + 1, y + 2, z + 1, "mossy_cobblestone_slab[type=bottom]")
        kit.note(c0, "bench", x - 1, _hat(g, x - 1, z + 2) + 1, z + 2, facing="south")
        w.marks["shoulder_cairn"] = [x + 0.5, y + 1.0, z + 2.5]
        w.marks["vista_shoulder"] = [x + 0.5, y + 1.0, z + 2.5, 0.0]
        done.append("the cairn on the shoulder at %d %d" % (x, z))
    log("small places: " + ("; ".join(done) if done else "none in this window"))


def travel(w, g, log=print):
    """Where the Hub's travel points belong on this island (Opus sets them; marks only)."""
    def put(key, x, z, yaw, y=None):
        if w.inside(x, 0, z):
            w.marks["spawn_" + key] = [x + 0.5, float((_hat(g, x, z) if y is None else y) + 1), z + 0.5, yaw]
    put("mines", 22, 80, 0.0)
    put("ore_ridge", 36, 86, 0.0)
    put("farm", -204, 96, 0.0)
    put("timber", 214, -186, 0.0)
    bx, bz = BELL
    if w.inside(bx, 0, bz):
        w.marks["spawn_summit"] = [bx + 0.5, g.summit_y + 1.0, bz + 3.5, 0.0]
    if "colosseum_spawn" in w.marks:
        w.marks["spawn_colosseum"] = list(w.marks["colosseum_spawn"])


# ------------------------------------------------------------------------------------------------ waymarks
# Where roads and paths part: a signpost (a prop) names the ways. (x, z, the names on its arms)
JUNCTIONS = [
    (20, -56, ("Lullvane", "Southridge", "The Borderlands")),
    (-116, -92, ("Mount Skyreach", "Lullvane", "Clucksworth")),
    (-84, -128, ("The Tarn", "Lullvane", "Clucksworth")),
    (-196, 100, ("Clucksworth", "Southridge", "Farmer's Leap")),
    (10, 48, ("Southridge", "Clucksworth", "Lullvane")),
    (-166, -440, ("Angler's Leap", "Gullrest", "Whisperwood")),
    (-246, -352, ("Whisper Cape", "The Tarn", "Gullrest")),
    (-238, -300, ("Moss's Glade", "The Tarn", "Gullrest")),
    (216, -182, ("Mirror Mere", "Forager's Leap", "Lullvane")),
    (118, -160, ("Bloomfield", "Eastwood", "Lullvane")),
    (-281, 107, ("The Greenwell", "Clucksworth")),
    (-233, 186, ("Heronmere", "Farmer's Leap", "Clucksworth")),
    (50, 196, ("The Colosseum", "Miner's Leap", "Southridge")),
]
CAPE = (-312, -424)


def _beside(g, x, z, reach=7):
    """The nearest free cell to (x, z) that is no road, at least one cell off it."""
    best = None
    for r in range(2, reach + 1):
        for k in range(16):
            a = k * math.pi / 8
            px, pz = int(round(x + r * math.cos(a))), int(round(z + r * math.sin(a)))
            iz, ix = pz - P.Z0, px - P.X0
            if g.use[iz, ix] != land.FREE or g.water[iz, ix] > -900:
                continue
            if any(g.h2[iz + b, ix + a2] >= 0 for a2 in (-1, 0, 1) for b in (-1, 0, 1)):
                continue
            if abs(g.Hf[iz, ix] - g.Hf[z - P.Z0, x - P.X0]) > 1.2:
                continue
            return px, pz
    return best


def plan_waymarks(g):
    g.waymarks = []
    _stage_site(g, CAPE[0], CAPE[1] - 1, 4.5)                            # the cape's bench looks out, under no tree
    for (x, z, names) in JUNCTIONS:
        spot = _beside(g, x, z) or _beside(g, x, z, reach=11)
        if spot is None:
            g.waymarks_missing = getattr(g, "waymarks_missing", []) + [names[0]]
            continue
        g.use[spot[1] - P.Z0, spot[0] - P.X0] = land.SITE
        g.waymarks.append((spot[0], spot[1], x, z, names))


def waymarks(w, g, log=print):
    c0 = Canvas(w, 0, 0, 0)
    n = 0
    for (x, z, jx, jz, names) in g.waymarks:
        if not w.inside(x, 0, z):
            continue
        y = _hat(g, x, z)
        _clear_plants(w, x, y + 1, z)
        w.set(x, y, z, "cobblestone")
        kit.note(c0, "signpost", x, y + 1, z, arms=list(names), junction=[jx, jz])
        n += 1
    cx, cz = CAPE
    if w.inside(cx, 0, cz):
        y = _hat(g, cx, cz)
        kit.note(c0, "bench", cx, y + 1, cz, face="north")
        w.marks["vista_cape"] = [cx + 0.5, y + 1.0, cz - 1.5, 180.0]
    x, z = 20, -56
    if w.inside(x, 0, z):
        w.marks["crossways"] = [x + 0.5, _hat(g, x, z) + 1.0, z + 0.5]
    log("waymarks: %d signposts at the junctions%s" % (n, "".join("; none at the one for " + m for m in
                                                                  getattr(g, "waymarks_missing", []))))


# ------------------------------------------------------------------------------------------------ driver
def plan(g):
    plan_summit(g)
    plan_toll(g)
    plan_glade(g)
    plan_greenwell(g)
    plan_sedge(g)
    plan_mead(g)
    plan_caps(g)
    plan_shrine(g)
    plan_small(g)
    plan_waymarks(g)


def build(w, g, log=print):
    summit(w, g, log)
    toll(w, g, log)
    veil(w, g, log)
    glade(w, g, log)
    greenwell(w, g, log)
    sedge(w, g, log)
    mead(w, g, log)
    caps(w, g, log)
    shrine(w, g, log)
    small(w, g, log)
    waymarks(w, g, log)
    travel(w, g, log)
