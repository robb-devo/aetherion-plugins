"""Downs Farm and the windmill, on the open south-west of the island. Scenery: a patchwork of hedged fields that
shows from the bell hill (wheat, roots, stubble, young green wheat), field ways between them, a yard with house and
barn, and the windmill on its knoll right across the lane from Hob's lesson field: MrBirdy's Windmill Medieval (from
its download, see library.py and BUILDS.md). Until 2026-11-30 a generated tower mill stood 30 blocks off in the
north-west, where nobody went.

The crops are real (they are part of the picture); the tutorial plugin keeps hands off them, except on the lesson
field round the mark wheat_field, whose radius the field below sets.
"""
import math

import layout as L
from build import Canvas, Mix, mix_set, slab, lantern_post
from houses import House, dress_front, lean_to, PLASTER_WARM
from noise import hash01, value
from site_village import _barn, _cart

G = 71                              # the farmyard
MILL_X0, MILL_Z0 = -10, 25          # the windmill's min corner (door west, sails south over the lane)
MILL_G = 71                         # the knoll it stands on

YARD = Mix([("coarse_dirt", 4), ("dirt_path", 2.5), ("gravel", 1.5), ("cobblestone", 1.2), ("rooted_dirt", 1)],
           scale=2.6, seed=1401)

# (x1, z1, x2, z2, crop): a patchwork, each field hedged, a field way between neighbours
LESSON = (-16, 50, 2, 64, "wheat")         # Hob's field (the lesson: ten ripe ears), gate by Hob on the lane
FIELDS = [
    (-52, 63, -31, 76, "wheat"),          # the big field below the yard
    (-29, 66, -19, 75, "roots"),
    (-66, 52, -52, 62, "stubble"),
    LESSON,
    (-14, 67, 3, 77, "young"),            # below the lesson field, down to the beach
    (-60, 29, -42, 43, "wheat"),          # the north-west downs, where the old mill stood
    (-40, 25, -26, 34, "stubble"),
    (-64, 45, -48, 50, "roots"),
]


def prepare(t):
    import sites
    sites.level_box(t, -41, 51, -19, 61, G, 3)
    sites.clear_box(t, -43, 49, -17, 62, 2)
    for (x1, z1, x2, z2, crop) in FIELDS:
        sites.clear_box(t, x1, z1, x2, z2, 2)
    # the mill's knoll: its plinth and the hay round its foot, eased into the downs
    sites.level_box(t, MILL_X0 - 1, MILL_Z0 - 1, MILL_X0 + 17, MILL_Z0 + 16, MILL_G, 5)
    sites.clear_box(t, MILL_X0 - 2, MILL_Z0 - 2, MILL_X0 + 25, MILL_Z0 + 20)
    sites.clear_box(t, -19, 44, -7, 49, 1)


def build(w, t):
    c = Canvas(w, 0, 0, 0)
    _yard(c, t)
    # the farmhouse, west of the yard, front to the east: x -40..-34, z 52..60
    hc = Canvas(w, -40, G + 1, 60, 3)
    h = House(hc, 9, 7, floors=2, jetty=True, ridge="x", roof="shingle", seed=31, door=4, chimney=("right", 2),
              plaster=PLASTER_WARM)
    h.build()
    dress_front(hc, 9, 7, h, seed=7)
    lean_to(hc, h, "left", 1, 5, depth=3, kind="wood")
    hc.mark("farmhouse", 4, 0, 9)
    # the barn, east of the yard, front to the west: x -26..-20, z 52..59
    bc = Canvas(w, -20, G + 1, 52, 1)
    b = House(bc, 8, 7, floors=1, ridge="z", roof="spruce", seed=32, stone_ground="full", gable_window=False,
              fit_out=False)
    b.build()
    _barn((bc, b))
    for (x1, z1, x2, z2, crop) in FIELDS:
        _field(c, t, x1, z1, x2, z2, crop)
    _pen(c, t)
    _mill(c)
    # Hob waits by the gate of the lesson field (Wren and her fold are on the Tower Meadow: site_fold.py)
    hx, hz = L.HOB
    c.mark("farmer", hx, t.h(hx, hz) + 1, hz, yaw=180)
    # the lesson counts wheat within this radius of the mark: it reaches every corner of the field
    fx, fz = L.WHEAT
    x1, z1, x2, z2, _crop = LESSON
    reach = math.hypot((x2 - x1) / 2.0, (z2 - z1) / 2.0) + 0.5
    c.mark("wheat_field", fx, t.h(fx, fz) + 1, fz, radius=round(reach, 1))
    c.mark("farm_yard", -30, G + 1, 56)


def _yard(c, t):
    for x in range(-33, -26):
        for z in range(51, 62):
            if not t.is_land(x, z):
                continue
            y = t.h(x, z)
            if c.name(x, y, z) in ("grass_block", "dirt", "dirt_path", "coarse_dirt"):
                if hash01(x, 1, z, 1407) < 0.88:
                    mix_set(c, x, y, z, YARD)
    y = G + 1
    # the trough and the pump, a dung heap, a cart, hives against the house garden
    c.set(-30, y, 58, "water_cauldron[level=3]")
    c.set(-29, y, 58, "water_cauldron[level=2]")
    c.set(-31, y, 58, "spruce_fence")
    c.set(-31, y + 1, 58, "spruce_fence")
    c.set(-31, y + 2, 58, "spruce_trapdoor[facing=east,open=false,half=bottom]")
    for (x, z) in ((-28, 61), (-27, 61), (-28, 60)):
        c.set(x, y, z, "podzol" if (x + z) % 2 else "coarse_dirt")
    c.set(-27, y + 1, 61, "brown_mushroom")
    _cart(c.sub(-31, y, 53))
    for (x, z) in ((-42, 62), (-40, 62), (-38, 62)):
        c.set(x, y, z, "spruce_fence")
        c.set(x, y + 1, z, "beehive[facing=north,honey_level=5]")
    lantern_post(c, -33, y, 52, 3, "spruce")
    lantern_post(c, -27, y, 60, 3, "spruce")


def _hedge(c, t, x, z, seed):
    y = t.h(x, z)
    if not t.is_land(x, z) or t.path[z - L.Z0, x - L.X0] or not c.is_air(x, y + 1, z):
        return
    r = hash01(x, seed, z, 1409)
    leaves = "flowering_azalea_leaves" if r < 0.1 else ("azalea_leaves" if r < 0.45 else "oak_leaves")
    c.set(x, y + 1, z, "%s[persistent=true,distance=1]" % leaves)
    if hash01(x, seed + 1, z, 1411) < 0.22:
        c.set(x, y + 2, z, "%s[persistent=true,distance=1]" % leaves)


def _field(c, t, x1, z1, x2, z2, crop):
    """A hedged field that lies on the slope as it finds it."""
    gate = (x1 + (x2 - x1) // 3, z1)
    if (x1, z1, x2, z2, crop) == LESSON:
        gate = (L.HOB[0] - 1, z1)                     # the gate Hob waits by
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            if not t.is_land(x, z) or t.path[z - L.Z0, x - L.X0]:
                continue
            y = t.h(x, z)
            edge = x in (x1, x2) or z in (z1, z2)
            if edge:
                if (x, z) == gate or (x, z) == (gate[0] + 1, gate[1]):
                    continue
                _hedge(c, t, x, z, 3)
                continue
            if c.name(x, y, z) not in ("grass_block", "dirt", "coarse_dirt") or not c.is_air(x, y + 1, z):
                continue
            r = hash01(x, 5, z, 1413)
            if crop == "wheat":
                c.set(x, y, z, "farmland[moisture=7]")
                c.set(x, y + 1, z, "wheat[age=7]" if r > 0.06 else "wheat[age=6]")
            elif crop == "young":
                # a later sowing: still green, in a wave of ages across the field
                c.set(x, y, z, "farmland[moisture=7]")
                c.set(x, y + 1, z, "wheat[age=%d]" % (2 + int(value(x, z, 6.0, 1417) * 4)))
            elif crop == "roots":
                c.set(x, y, z, "farmland[moisture=7]")
                row = (x - x1) % 6
                kind = "carrots[age=7]" if row < 2 else ("potatoes[age=7]" if row < 4 else "beetroots[age=3]")
                c.set(x, y + 1, z, kind)
            else:
                # cut: stubble and the last sheaves
                c.set(x, y, z, "coarse_dirt" if value(x, z, 3.0, 1415) < 0.55 else "farmland[moisture=0]")
                if r < 0.035:
                    c.set(x, y + 1, z, "hay_block[axis=%s]" % ("x" if r < 0.017 else "z"))
    if crop == "wheat":
        sx, sz = (x1 + x2) // 2, (z1 + z2) // 2
        y = t.h(sx, sz)
        c.set(sx, y, sz, "coarse_dirt")
        c.set(sx, y + 1, sz, "spruce_fence")
        c.set(sx, y + 2, sz, "hay_block[axis=y]")
        c.set(sx, y + 3, sz, "carved_pumpkin[facing=north]")
        c.set(sx - 1, y + 2, sz, "spruce_fence")
        c.set(sx + 1, y + 2, sz, "spruce_fence")


def _pen(c, t):
    """The farm's paddock north of the lane: fenced, with a shelter. Hob's two cows stand in it (the sheep are
    Wren's, up on the Tower Meadow)."""
    x1, z1, x2, z2 = -22, 38, -11, 44
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            if not t.is_land(x, z) or t.path[z - L.Z0, x - L.X0]:
                continue
            y = t.h(x, z)
            if x in (x1, x2) or z in (z1, z2):
                if (x, z) == (x1 + 5, z2):
                    c.set(x, y + 1, z, "spruce_fence_gate[facing=south,open=false,in_wall=false]")
                elif c.is_air(x, y + 1, z):
                    c.set(x, y + 1, z, "spruce_fence")
    # a shelter in the corner: a low roof of slabs falling into the fold, on four posts
    y = t.h(x2 - 2, z1 + 1)
    for x in (x2 - 4, x2):
        for yy in (y + 1, y + 2, y + 3):
            c.set(x, yy, z1, "spruce_fence")
        for yy in (y + 1, y + 2):
            c.set(x, yy, z1 + 2, "spruce_fence")
    for x in range(x2 - 4, x2 + 1):
        c.set(x, y + 4, z1, slab("spruce"))
        c.set(x, y + 3, z1 + 1, slab("spruce", top=True))
        c.set(x, y + 3, z1 + 2, slab("spruce"))
    c.set(x2 - 2, y + 1, z1 + 1, "hay_block[axis=x]")
    c.set(x1 + 2, y + 1, z1 + 2, "water_cauldron[level=3]")
    c.mark("farm_pen", (x1 + x2) // 2, y + 1, (z1 + z2) // 2)


_SAILS = None


def mill_sails(b):
    """MrBirdy's block sails on the mill (turning.sails, or library.MILL_SAILS when it names them by hand), found once
    a run on the build as it was loaded: (cells in the build's frame, hub, reach, and x y z where the build's min
    corner stands)."""
    global _SAILS
    if _SAILS is None:
        import library
        import turning
        try:
            _SAILS = turning.sails(b.palette, b.ids, by_hand=getattr(library, "MILL_SAILS", None))
        except ValueError as e:
            raise SystemExit("windmill: %s; name its sails in library.MILL_SAILS (python3 turning.py --builds <folder>"
                             " <out> draws the mill's front)" % e)
    return _SAILS + (MILL_X0, MILL_G + 1, MILL_Z0)


def _mill(c):
    """The windmill on its knoll by the lesson field, the miller at the top of its steps. Its block sails come off and
    the sails prop every mill has turns on their hub, as big as they were (round islewalk; Robb, 2026-12-18: "ebenso,
    allen windmühlen, das custom windrad geben. einheit, für alles quasi.")."""
    import builds
    import library
    import turning
    b = library.get("windmill")
    cells, hub, reach, x0, y0, z0 = mill_sails(b)
    air = b.index("minecraft:air")
    for (x, y, z) in cells:
        b.ids[x, y, z] = air
        b.entities.pop((x, y, z), None)
    box = builds.paste(c.w, b, MILL_X0, MILL_G + 1, MILL_Z0, rot=0, air=False)
    c.w.props.append(dict(turning.sails_prop(hub, reach, x0, y0, z0), kind="mill_sails"))
    builds.ground_under(c.w, box, fill="cobblestone")
    dx, dy, dz = library.MILL_DOOR
    px, py, pz = library.MILL_PORCH
    c.mark("mill_door", MILL_X0 + dx, MILL_G + 1 + dy, MILL_Z0 + dz)
    c.mark("miller", MILL_X0 + px, MILL_G + 1 + py, MILL_Z0 + pz, yaw=180)       # looks down the steps (north)
