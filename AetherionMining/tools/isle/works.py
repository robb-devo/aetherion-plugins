"""The workings below the rim: what stands at the four stations, in the halls and on the floor of the cavern.

pillar.py cuts the rock and lays the floors; this module puts the mine into it: the lift stops with their bells,
the station huts, timber sets in every doorway, Kip's ore line on The Terraces, lamps on the walls, the gantry of
Kalle's Chain Shaft and the Last Lamp on the floor.

Angles as in pillar.py: 0 = east, 90 = south. `geo` carries pillar's numbers (see pillar.dress).
"""
import math

import numpy as np

import kit
from kit import Canvas, log, mix_set, stair, slab, hash01, TIMBER, SLATE
import decor

AX, AZ = 53, 560
CARD = {"east": (1, 0), "west": (-1, 0), "south": (0, 1), "north": (0, -1)}


def at(ang, r):
    a = math.radians(ang)
    return int(math.floor(AX + 0.5 + r * math.cos(a))), int(math.floor(AZ + 0.5 + r * math.sin(a)))


def solid(w, x, y, z):
    n = w.name(x, y, z)
    return n not in ("air", "light", "water") and kit_full(n)


def kit_full(n):
    from world import is_full
    return is_full(n)


def pit_lamp(w, x, y, z, toward=(1, 0), glow=0, soul=False):
    """A pit lamp: a timber post with an arm and a lantern hanging from it. Stands on the floor under (x, y, z)."""
    for i in range(3):
        w.set(x, y + i, z, "dark_oak_fence")
    ax, az = x + toward[0], z + toward[1]
    if w.is_air(ax, y + 2, az) and w.is_air(ax, y + 1, az):
        w.set(ax, y + 2, az, "dark_oak_fence")
        w.set(ax, y + 1, az, "%slantern[hanging=true]" % ("soul_" if soul else ""))
    else:
        w.set(x, y + 3, z, "%slantern[hanging=false]" % ("soul_" if soul else ""))
    for ox, oz in ((glow, 0), (-glow, 0), (0, glow), (0, -glow)) if glow else ():
        if w.is_air(x + ox, y + 3, z + oz):
            w.set(x + ox, y + 3, z + oz, "light[level=13]")


def timber_set(w, x, z, f, across, half=2, height=4, lamp=False):
    """A timber set across a way: a post either side, a cap over them. `across` is the unit vector across the way."""
    ends = []
    for s in (-1, 1):
        px, pz = int(round(x + s * half * across[0])), int(round(z + s * half * across[1]))
        for y in range(f + 1, f + height):
            w.set(px, y, pz, log("y"))
        ends.append((px, pz))
    (x1, z1), (x2, z2) = ends
    n = max(abs(x2 - x1), abs(z2 - z1), 1)
    axis = "x" if abs(x2 - x1) >= abs(z2 - z1) else "z"
    for i in range(n + 1):
        w.set(int(round(x1 + (x2 - x1) * i / n)), f + height, int(round(z1 + (z2 - z1) * i / n)), log(axis))
    if lamp:
        mx, mz = int(round(x)), int(round(z))
        if w.is_air(mx, f + height - 1, mz):
            w.set(mx, f + height - 1, mz, "lantern[hanging=true]")


def wall_lamps(w, f, r_from, r_to, angles, y_up=3):
    """Wall lanterns (model props) on the outer wall of a ring, at these angles."""
    n = 0
    for ang in angles:
        last = None
        r = r_from
        while r < r_to:
            x, z = at(ang, r)
            if not w.is_air(x, f + y_up, z):
                break
            last = (x, z)
            r += 0.5
        if last is None or r >= r_to:
            continue
        x, z = last
        a = math.radians(ang)
        best = sorted(CARD.items(), key=lambda kv: -(kv[1][0] * math.cos(a) + kv[1][1] * math.sin(a)))
        for name, (dx, dz) in best[:2]:
            if solid(w, x + dx, f + y_up, z + dz) and w.is_air(x, f + y_up - 1, z):
                if decor.lamp_wall(w, x, f + y_up, z, back=name):
                    n += 1
                break
    return n


def bell_post(w, x, y, z, arm="west", name=None):
    """The station bell: a post, an arm, the bell under it (a model prop; the mark is what the lift listens to)."""
    for i in range(4):
        w.set(x, y + i, z, log("y"))
    dx, dz = CARD[arm]
    w.set(x + dx, y + 3, z + dz, log("x" if dx else "z"))
    w.set(x + dx, y + 2, z + dz, "chain[axis=y]")
    w.set(x, y - 1, z, "polished_andesite" if y > 20 else "polished_deepslate")
    if name:
        w.mark(name, x + dx, y, z + dz)
        w.props.append({"kind": "station_bell", "item": decor.WORLD_ITEM, "cmd": decor.WORLD["morning_bell"]["cmd"],
                        "x": x + dx + 0.5, "y": y + 1, "z": z + dz + 0.5, "yaw": 0.0, "scale": 0.5, "lift": 0.5})


def hut(w, f, facing, ox, oz, deep, who, mark):
    """A station hut in a niche of the ring's outer wall: a timber front flush with the rock, a room behind it.
    (ox, oz) is the world cell of the front wall's left end as seen from outside; `facing` looks at the shaft."""
    rot = {"south": 0, "west": 1, "north": 2, "east": 3}[facing]
    c = Canvas(w, ox, f + 1, oz, rot)
    wd, dp = 7, 4
    floor_mix = kit.PLANK_FLOOR
    wall = "cobblestone" if not deep else "cobbled_deepslate"
    # local frame: x 0..6 along the front, z = 0 the front wall, the room behind it at z -1..-3
    for x in range(0, wd):
        for z in range(-dp, 1):
            for y in range(0, 4):
                edge = x in (0, wd - 1) or z == -dp
                c.set(x, y, z, wall if edge and z != 0 else "air")
            mix_set(c, x, -1, z, floor_mix)
            c.set(x, 4, z, wall)
    for x in range(0, wd):
        for y in range(0, 4):
            if x in (0, wd - 1):
                c.set(x, y, 0, log("y"))
            elif y == 3:
                c.set(x, y, 0, log("x"))
            else:
                c.set(x, y, 0, "spruce_planks")
    kit.door(c, 2, 0, 0, "south")
    for x in (4, 5):
        c.set(x, 1, 0, "glass_pane")
    for x in range(1, 6):                                    # a little roof over the front
        c.set(x, 3, 1, slab("deepslate_tile", top=True))
    for x in (0, 6):
        c.set(x, 3, 1, stair(TIMBER, "north", top=True))
    kit.wall_lamp(c, 3, 2, 1, "north")
    # inside: a desk under the window, a shelf, a lamp
    kit.table(c, 4, 0, -1, length=2)
    c.set(5, 0, -2, stair("spruce", "north"))
    for x in (1, 2):
        c.set(x, 0, -3, "spruce_planks")
        c.set(x, 1, -3, "decorated_pot" if x == 1 else "flower_pot")
    kit.hang(c, 3, 3, -2)
    c.mark(mark, 3, 0, 3, facing="south")
    c.mark(mark + "_hut", 2, 0, 1)
    return c


def lift_stop(w, f, r0, name, deep, plaza=False):
    """One stop of the lift: the stage in boards, a timber frame at its mouth, the bell on the ring beside it."""
    z_far = 535 if plaza else 536
    for x in range(51, 56):
        for z in range(z_far, 539):
            w.set(x, f, z, "spruce_planks" if (x + z) % 3 else "dark_oak_planks")
            for y in range(f + 1, f + 4):
                if w.name(x, y, z).endswith(("_wall", "_fence")):
                    w.set(x, y, z, "air")
    for x in (51, 55):
        for y in range(f + 1, f + 4):
            w.set(x, y, 538, log("y"))
    for x in range(51, 56):
        w.set(x, f + 4, 538, log("x"))
    for x in (52, 54):
        w.set(x, f + 3, 538, "lantern[hanging=true]")
    for x in (51, 55):                                       # short rails back from the posts
        if w.is_air(x, f + 1, 537):
            w.set(x, f + 1, 537, "dark_oak_fence")
    w.mark(name + "_lift", 53, f + 1, 537)
    if not plaza:
        zm = AZ - int(r0 + 1)                                # the ring end of the doorway through the rib
        for z in range(zm - 2, 537):                         # nothing may stand in the doorway
            for x in range(51, 56):
                for y in range(f + 1, f + 5):
                    n = w.name(x, y, z)
                    if n.endswith(("_wall", "_fence")) or n in ("lantern",):
                        w.set(x, y, z, "air")
        timber_set(w, 53, zm + 1, f, (1, 0), half=2, height=4, lamp=True)
        bell_post(w, 58, f + 1, zm - 1, "west", name + "_bell")
    else:
        bell_post(w, 59, f + 1, 532, "west", name + "_bell")


def portals(w, geo):
    """A timber set at both ends of every doorway from a ring into a hall, a lantern under the cap."""
    for hall, angles in geo["PORTALS"].items():
        h = geo["HALLS"][hall]
        f = h["f"]
        r0 = geo["funnel"](geo["RIM"] - f)
        for a in angles:
            ca, sa = math.cos(math.radians(a)), math.sin(math.radians(a))
            for u in (r0 + geo["LEDGE_W"] + 0.5, h["r1"] + 1.5):
                x, z = AX + 0.5 + u * ca, AZ + 0.5 + u * sa
                timber_set(w, x - 0.5, z - 0.5, f, (-sa, ca), half=2, height=4, lamp=True)
            xm, zm = at(a, r0 + geo["LEDGE_W"] - 2)
            w.mark("%s_door_%d" % (hall, a), xm, f + 1, zm)


def kip_line(w, f):
    """Kip's ore line on the west bench of The Terraces: a straight track, the points in its middle, the ore bin
    at its south end, the spoil tip where the bend leads to the edge. The tub and the points are the plugin's."""
    x = 23
    for z in range(547, 568):
        if w.name(x, f, z) == "air":
            continue
        w.set(x, f, z, "gravel" if z % 2 else "cobblestone")
        w.set(x, f + 1, z, "rail[shape=north_south]")
    for z in (547, 567):                                     # buffers
        w.set(x, f + 1, z, "air")
        w.set(x, f + 1, z, log("x"))
    w.set(x, f + 1, 557, "rail[shape=north_south]")
    w.set(x + 1, f + 1, 558, "rail[shape=east_west]") if w.name(x + 1, f + 1, 558) == "air" else None
    w.mark("kip_dig", x - 2, f + 1, 549)
    w.mark("kip_points", x - 1, f + 1, 557)
    w.mark("kip_bin", x, f + 1, 566)
    w.mark("kip_spoil", x + 1, f + 1, 558)
    w.mark("kip_track_north", x, f + 1, 548)
    w.mark("kip_track_south", x, f + 1, 566)


def flume_bridge(w, f):
    """Boards over the channel that crosses the east bench of The Terraces."""
    for x in range(83, 88):
        for z in range(558, 563):
            w.set(x, f + 1, z, "spruce_slab[type=bottom]")
    for (x, z) in ((83, 558), (87, 558), (83, 562), (87, 562)):
        w.set(x, f + 1, z, "spruce_planks")
        w.set(x, f + 2, z, "dark_oak_fence")


def boardwalk(w, f, r0, deep):
    """The walk round a ring: two boards wide, a little out from the edge, wherever the ledge has a floor."""
    for x in range(AX - 44, AX + 45):
        for z in range(AZ - 44, AZ + 45):
            r = math.hypot(x - AX, z - AZ)
            if not (r0 + 3.4 <= r < r0 + 5.6):
                continue
            n = w.name(x, f, z)
            if n in ("air", "water", "spruce_planks", "dark_oak_planks") or "slab" in n or not w.is_air(x, f + 1, z):
                continue
            w.set(x, f, z, "dark_oak_planks" if hash01(x, f, z, 861) < 0.28 else "spruce_planks")


def ring_posts(w, f, r0, angles):
    """Roof posts along the back of a ring: a log from floor to roof, a brace either side under the cap."""
    for ang in angles:
        r = r0 + 5.0
        spot = None
        while r < r0 + 14:
            x, z = at(ang, r)
            if not w.is_air(x, f + 2, z):
                break
            spot = (x, z)
            r += 0.5
        if spot is None:
            continue
        a = math.radians(ang)
        x, z = at(ang, r - 1.6)
        if not (w.is_air(x, f + 1, z) and w.name(x, f, z) not in ("air", "water")):
            continue
        top = None
        for y in range(f + 1, f + 9):
            if not w.is_air(x, y, z):
                top = y
                break
        if top is None or top - f < 4:
            continue
        for y in range(f + 1, top):
            w.set(x, y, z, log("y"))
        for dx, dz, face in ((1, 0, "west"), (-1, 0, "east"), (0, 1, "north"), (0, -1, "south")):
            if abs(dx * -math.sin(a) + dz * math.cos(a)) > 0.7 and w.is_air(x + dx, top - 1, z + dz):
                w.set(x + dx, top - 1, z + dz, stair(TIMBER, face, top=True))


def stations(w, geo):
    F1, F2, F3, F4 = geo["F"]
    fun, RIM = geo["funnel"], geo["RIM"]
    lift_stop(w, F1, fun(35), "s1", False)
    lift_stop(w, F2, fun(80), "s2", True)
    lift_stop(w, F3, fun(125), "s3", True)
    lift_stop(w, F4, fun(170), "s4", True, plaza=True)
    # The Terraces: Kip's hut in the west wall, his line before it, boards over the channel
    hut(w, F1, "east", 18, 564, False, "kip", "kip")
    kip_line(w, F1)
    flume_bridge(w, F1)
    # Upper Galleries and Deep Works: the hand's hut in the east wall, looking at the waterfall
    for f, d, who in ((F2, 80, "bors"), (F3, 125, "jory")):
        r = fun(d) + geo["LEDGE_W"]
        hut(w, f, "west", AX + int(r) + 1, 557, True, who, who)
    # The Undercroft: Edda's hut in the south wall of the plaza
    hut(w, F4, "north", 56, AZ + 35, True, "edda", "edda")
    for f, d in ((F1, 35), (F2, 80), (F3, 125)):
        r0 = fun(d)
        boardwalk(w, f, r0, d > 60)
        if d > 60:
            ring_posts(w, f, r0, [k * 12 + 6 for k in range(30)])
        wall_lamps(w, f, r0 + 3, r0 + 16, [k * 12 for k in range(30)])
    wall_lamps(w, F4, 26, 40, [k * 12 + 6 for k in range(30)])
    for k in range(8):                                      # the plaza's lamps: twin lamps in a ring
        x, z = at(k * 45 + 22.5, 22.5)
        if w.name(x, F4, z) != "air" and w.is_air(x, F4 + 1, z):
            a = math.radians(k * 45 + 22.5)
            decor.lamp(w, x, F4 + 1, z, toward=(-1 if math.sin(a) > 0 else 1, 0) if abs(math.cos(a)) < abs(math.sin(a))
                       else (0, -1 if math.cos(a) > 0 else 1), kind="lamp_twin")
    portals(w, geo)
    # the hole of the lift in the plaza: a kerb and a rail round it, open where the stage is
    for dx in range(-7, 8):
        for dz in range(-7, 8):
            d = math.hypot(dx, dz)
            x, z = 53 + dx, 540 + dz
            if 5.2 <= d < 6.4 and not (abs(dx) <= 2 and dz < 0) and w.name(x, F4, z) != "air":
                w.set(x, F4, z, "polished_deepslate")
                if w.is_air(x, F4 + 1, z):
                    w.set(x, F4 + 1, z, "polished_deepslate_wall")


def hall_dress(w, geo):
    """Roof supports, heaps and stacks in the halls: what a working mine leaves standing about."""
    rng = np.random.default_rng(991)
    for name, h in geo["HALLS"].items():
        f = h["f"]
        deep = f < 20
        post = log("y", "spruce") if not deep else log("y")
        n_posts = n_heaps = 0
        for _ in range(900):
            a = h["th"] + rng.uniform(-h["hw"], h["hw"])
            r = rng.uniform(h["r1"] + 2, h["r2"] - 2)
            x, z = at(a, r)
            if w.name(x, f, z) in ("air", "lava", "water", "magma_block") or not w.is_air(x, f + 1, z):
                continue
            if not all(w.is_air(x + dx, f + 1, z + dz) and w.name(x + dx, f, z + dz) not in ("air", "lava")
                       for dx in (-1, 0, 1) for dz in (-1, 0, 1)):
                continue
            # how high is the roof here, and is a wall near
            top = None
            for y in range(f + 2, f + 12):
                if not w.is_air(x, y, z):
                    top = y
                    break
            near_wall = any(not w.is_air(x + dx, f + 2, z + dz) for dx, dz in ((3, 0), (-3, 0), (0, 3), (0, -3)))
            kind = rng.uniform()
            if top is not None and 4 <= top - f <= 9 and kind < 0.35 and n_posts < 14 and near_wall:
                for y in range(f + 1, top):
                    w.set(x, y, z, post)
                for dx, dz, face in ((1, 0, "west"), (-1, 0, "east"), (0, 1, "north"), (0, -1, "south")):
                    if w.is_air(x + dx, top - 1, z + dz):
                        w.set(x + dx, top - 1, z + dz, stair(TIMBER, face, top=True))
                n_posts += 1
            elif kind > 0.8 and near_wall and n_heaps < 8 and h["style"] != "seam":
                mat = (["gravel", "cobblestone", "tuff"] if not deep else ["cobbled_deepslate", "gravel", "tuff"])
                kit.heap(Canvas(w, 0, f + 1, 0), x, 0, z, mat, r=1.9, h=2, seed=n_heaps)
                n_heaps += 1


def crystals(w, geo):
    """The veins in the cavern wall: amethyst, with a soft light before every vein (the Lullveins seeping up)."""
    b = w.blocks
    y0 = w.y0
    frog = w.id("pearlescent_froglight")
    # no budding amethyst and no clusters: buds would grow clusters, and a cluster is minable ore for the plugin
    ame, bud = w.id("amethyst_block"), w.id("amethyst_block")
    FLOOR, F4 = geo["FLOOR"], geo["F"][3]
    air = 0
    lit = w.id("light[level=11]")
    for y in range(FLOOR, F4 - 20):
        layer = b[y - y0]
        zi, xi = np.nonzero(layer == frog)
        if not len(zi):
            continue
        h = hash01(xi + w.x0, np.zeros_like(xi) + y, zi + w.z0, 881)
        layer[zi, xi] = np.where(h < 0.2, bud, ame)
        for z_, x_, hv in zip(zi, xi, h):
            if hv > 0.86:
                continue
            for dx, dz, face in ((1, 0, "east"), (-1, 0, "west"), (0, 1, "south"), (0, -1, "north")):
                if 0 <= z_ + dz < layer.shape[0] and 0 <= x_ + dx < layer.shape[1] and layer[z_ + dz, x_ + dx] == air:
                    if hv < 0.16:
                        layer[z_ + dz, x_ + dx] = w.id("large_amethyst_bud[facing=%s]" % face)
                    elif hv < 0.24:
                        layer[z_ + dz, x_ + dx] = w.id("medium_amethyst_bud[facing=%s]" % face)
                    elif 0.45 < hv < 0.7:
                        layer[z_ + dz, x_ + dx] = lit
                    break


def floor(w, geo):
    """The floor of the cavern: the gantry of Kalle's Chain Shaft, the Last Lamp, the lift's landing."""
    FLOOR = geo["FLOOR"]
    y = FLOOR + 1
    # the gantry: four raked legs meeting over the pit, a winch drum under the cap, the chain down the middle
    for sx in (-1, 1):
        for sz in (-1, 1):
            for i in range(0, 9):
                px = 53 + sx * (5 - i // 2)
                pz = 560 + sz * (5 - i // 2)
                w.set(px, y + i, pz, log("y"))
            w.set(53 + sx * 5, FLOOR, 560 + sz * 5, "polished_deepslate")
    for i in range(-1, 2):
        for k in range(-1, 2):
            w.set(53 + i, y + 9, 560 + k, log("x") if k else "dark_oak_planks")
    for x in range(51, 56):                                 # the drum
        for dy in (-1, 0, 1):
            for dz in (-1, 0, 1):
                if abs(dy) + abs(dz) < 2:
                    w.set(x, y + 6 + dy, 560 + dz, "stripped_dark_oak_wood" if (dy or dz) else log("x"))
    for yy in range(FLOOR - 34, y + 5):
        w.set(53, yy, 560, "chain[axis=y]")
    for x, z in ((50, 557), (56, 557), (50, 563), (56, 563)):
        if w.name(x, y, z) in ("polished_deepslate_wall",):
            for yy in range(y, y + 4):
                w.set(x, yy, z, "air")
    for x in range(50, 57):                                 # a rail round the pit, open to the south
        for z in range(557, 564):
            if (x in (50, 56) or z in (557, 563)) and not (z == 563 and 52 <= x <= 54):
                w.set(x, y, z, "polished_deepslate_wall")
    for x, z in ((50, 557), (56, 557), (50, 563), (56, 563)):
        w.set(x, y + 1, z, "soul_lantern[hanging=false]")
    for sx in (-1, 1):
        for sz in (-1, 1):
            w.set(53 + sx * 2, y + 7, 560 + sz * 2, "lantern[hanging=true]") if w.is_air(53 + sx * 2, y + 7, 560 + sz * 2) \
                else None
    for z in (546, 550, 554):                               # the way from the lift to the shaft
        for x in (50, 56):
            if w.name(x, FLOOR, z) != "air" and w.is_air(x, y, z):
                w.set(x, y, z, "polished_deepslate_wall")
                w.set(x, y + 1, z, "soul_lantern[hanging=false]")
    w.mark("kalle_shaft", 53, y, 564)
    w.mark("kalle", 57, y, 566)
    w.mark("marta", 48, y, 556)
    # the lift's landing: boards, two pit lamps
    for x in range(51, 56):
        for z in range(538, 543):
            if w.name(x, FLOOR, z) != "air":
                w.set(x, FLOOR, z, "dark_oak_planks" if (x + z) % 3 else "spruce_planks")
    for x in (49, 57):
        for yy in range(y, y + 5):
            if w.name(x, yy, 543) != "air":
                w.set(x, yy, 543, "air")
        pit_lamp(w, x, y, 543, (1, 0) if x == 49 else (-1, 0), glow=3)


def benches(w, geo):
    """The working benches of The Terraces become one walk: an adit through the lift's rib joins each bench to the
    Haul Road where the road passes its level, and a plank bridge carries it over the stream."""
    RIM = geo["RIM"]

    def standable(x, f, z):
        return (not w.is_air(x, f, z)) and w.is_air(x, f + 1, z) and w.is_air(x, f + 2, z) \
            and "water" not in w.name(x, f, z)

    for n, d in enumerate((9, 18, 27), 1):
        f = RIM - d
        west = [z for z in range(AZ - 60, AZ - 20) if standable(AX - 9, f, z)]
        east = [z for z in range(AZ - 60, AZ - 20) if standable(AX + 9, f, z)]
        both = sorted(set(west) & set(east))
        if len(both) < 3:
            print("bench", n, "has no straight way through the rib", west, east)
            continue
        c = both[len(both) // 2]
        for x in range(AX - 8, AX + 9):
            for z in range(c - 2, c + 3):
                h = noise_hash(x, f, z)
                w.set(x, f, z, "stone_bricks" if h < 0.5 else ("cobblestone" if h < 0.8 else "gravel"))
                for y in range(f + 1, f + 5):
                    w.set(x, y, z, "air")
            for z in (c - 2, c + 2):                           # the top corners stay rock: a low arch
                w.set(x, f + 4, z, "andesite" if noise_hash(x, f + 4, z) < 0.5 else "cobblestone")
        for i, x in enumerate(range(AX - 8, AX + 9, 4)):
            timber_set(w, x, c, f, (0, 1), half=2, height=4, lamp=(i % 2 == 1))
            if i % 2 == 1:
                for ox in (-1, 1):
                    if w.is_air(x + ox, f + 3, c):
                        w.set(x + ox, f + 3, c, "light[level=13]")
        w.mark("bench_%d" % n, AX + 11, f + 1, c)
        w.mark("bench_%d_adit" % n, AX - 10, f + 1, c)
        # the stream runs in a cut across the bench on the east side: planks over it, flush with the floor
        xs = [x for x in range(AX + 20, AX + 60) if standable(x, f, AZ - 3)]
        for x in xs:
            for z in range(AZ - 2, AZ + 3):
                if "water" in w.name(x, f, z):
                    w.set(x, f, z, "dark_oak_slab[type=top]")


def noise_hash(x, y, z):
    return float(hash01(x, y, z, 733))


def build(w, geo):
    stations(w, geo)
    benches(w, geo)
    hall_dress(w, geo)
    crystals(w, geo)
    floor(w, geo)
