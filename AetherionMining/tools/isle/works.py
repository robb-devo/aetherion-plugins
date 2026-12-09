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
                if decor.lamp_wall(w, x, f + y_up, z, back=name, kind="pit_lamp_wall"):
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
        w.props.append({"kind": "station_bell", "item": decor.WORLD_ITEM, "cmd": decor.WORLD["station_bell"]["cmd"],
                        "x": x + dx + 0.5, "y": y + 1, "z": z + dz + 0.5, "yaw": 0.0, "scale": 1.0, "lift": 0.5})


def hut(w, f, facing, ox, oz, deep, who, mark, height=4):
    """A station hut in a niche of the ring's outer wall: a timber front flush with the rock, a room behind it.
    (ox, oz) is the world cell of the front wall's left end as seen from outside; `facing` looks at the shaft.
    `height` is the room's clear height; its roof lies one above (a hut under the Haul Road has to stay below it)."""
    rot = {"south": 0, "west": 1, "north": 2, "east": 3}[facing]
    c = Canvas(w, ox, f + 1, oz, rot)
    wd, dp = 7, 4
    top = height - 1
    floor_mix = kit.PLANK_FLOOR
    wall = "cobblestone" if not deep else "cobbled_deepslate"
    # local frame: x 0..6 along the front, z = 0 the front wall, the room behind it at z -1..-3
    for x in range(0, wd):
        for z in range(-dp, 1):
            for y in range(0, height):
                edge = x in (0, wd - 1) or z == -dp
                c.set(x, y, z, wall if edge and z != 0 else "air")
            mix_set(c, x, -1, z, floor_mix)
            c.set(x, height, z, wall)
    for x in range(0, wd):
        for y in range(0, height):
            if x in (0, wd - 1):
                c.set(x, y, 0, log("y"))
            elif y == top:
                c.set(x, y, 0, log("x"))
            else:
                c.set(x, y, 0, "spruce_planks")
    kit.door(c, 2, 0, 0, "south")
    for x in (4, 5):
        c.set(x, 1, 0, "glass_pane")
    # a little roof over the front; a low hut stands under the Haul Road and leaves the road's own blocks alone
    put = c.set if height >= 4 else c.set_if_air
    for x in range(1, 6):
        put(x, top, 1, slab("deepslate_tile", top=True))
    for x in (0, 6):
        put(x, top, 1, stair(TIMBER, "north", top=True))
    kit.wall_lamp(c, 3, 2 if height > 3 else 1, 1, "north")
    # inside: a desk under the window, a shelf, a lamp
    kit.table(c, 4, 0, -1, length=2)
    c.set(5, 0, -2, stair("spruce", "north"))
    for x in (1, 2):
        c.set(x, 0, -3, "spruce_planks")
        c.set(x, 1, -3, "decorated_pot" if x == 1 else "flower_pot")
    kit.hang(c, 3, top, -2)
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
        w.set(x, f + 1, 538, "dark_oak_fence")               # the mouth is railed: the cage hangs beyond the gate
    w.set(53, f + 1, 538, "dark_oak_fence_gate[facing=south,open=false]")
    for x in (51, 55):                                       # short rails back from the posts
        if w.is_air(x, f + 1, 537):
            w.set(x, f + 1, 537, "dark_oak_fence")
    w.mark(name + "_lift", 53, f + 1, 537)
    w.places["lift"]["stops"].append({"id": name, "y": f + 1, "exit": "53.5 %d 537.5 180" % (f + 1),
                                      "bell": name + "_bell"})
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
    """Kip's Siding: a bay cut into the west wall of the S1 ring, north of his hut, so his line runs clear of the
    ring walk. He digs at the bay's north face; the track runs south to the ore bin, the points in its middle send
    the tub round a bend to the spoil heap at the back wall. Rails, tub, bin, heap and lever are the plugin's props
    (KipLine draws them along the points below), so the generator only makes the room and the bed."""
    x1, z1, z2 = 9, 538, 555
    tx = 13
    for z in range(z1, z2 + 1):
        for x in range(x1, AX):
            if math.hypot(x + 0.5 - AX - 0.5, z + 0.5 - AZ - 0.5) < 35.2:
                break                                        # the ring's ledge begins here
            high = 4 + (1 if hash01(x // 2, 7, z // 2, 417) < 0.45 and z < 551 and x > x1 else 0)
            for y in range(f + 1, f + 1 + high):
                w.set(x, y, z, "air")
            h = hash01(x, f, z, 419)
            if x == tx:
                w.set(x, f, z, "gravel" if h < 0.7 else "coarse_dirt")       # the bed under the rails
            else:
                w.set(x, f, z, "cobblestone" if h < 0.3 else ("gravel" if h < 0.5 else ("tuff" if h < 0.62 else "andesite")))
    for z in range(z1 + 1, z2, 4):                           # props along the open side
        for x in range(x1, AX):
            if math.hypot(x - AX, z - AZ) < 36.6:
                top = f + 1
                while w.is_air(x, top, z) and top < f + 7:
                    top += 1
                if 4 <= top - f - 1 <= 6:
                    for y in range(f + 1, top):
                        w.set(x, y, z, log("y"))
                break
    pit_lamp(w, tx + 3, f + 1, 543, toward=(-1, 0), glow=3)
    pit_lamp(w, tx - 3, f + 1, 550, toward=(1, 0), glow=3)
    cx = tx + 0.5
    bend = [(cx - 0.1, 548.5), (cx - 0.4, 549.4), (cx - 0.9, 550.2), (cx - 1.5, 550.9), (cx - 2.1, 551.5),
            (cx - 2.5, 552.2), (cx - 2.7, 553.0)]
    y = f + 1
    w.places["kip"] = {
        "dig": "%.1f %d 539.6 180" % (cx, y),
        "main": ["%.1f %d 541.8" % (cx, y), "%.1f %d 547.5" % (cx, y)],
        "ore": ["%.1f %d 554.0" % (cx, y)],
        "spoil": ["%.2f %d %.2f" % (px, y, pz) for px, pz in bend],
        "lever": "%d %d 546" % (tx + 2, y),
        "heap": "%.1f %d 554.2" % (cx - 2.9, y),
        "rack": "%.1f %d 539.5 0" % (cx - 2.0, y),
        "barrow": "%.1f %d 544.3 160" % (cx + 1.8, y),
    }
    w.mark("kip_dig", tx, y, 539)
    w.mark("kip_points", tx + 2, y, 546)
    w.mark("kip_bin", tx, y, 554)
    w.mark("kip_spoil", tx - 3, y, 553)
    w.mark("kips_siding", tx + 3, y, 547)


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
    # The Haul Road comes down over this niche: the hut stands where the road is still high enough above it and
    # is one lower than the others (until 2026-12-06 its roof stuck four blocks long through the road's last ramp
    # and left a drop of two and a half blocks behind it; pillar.road_proof now stops the build on such a thing).
    hut(w, F1, "east", 18, 562, False, "kip", "kip", height=3)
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
                       else (0, -1 if math.cos(a) > 0 else 1), kind="pit_lamp_twin")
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


SHAFT_DEPTH = 38                                           # free blocks under Kalle's pad


def kalle_shaft(w, FLOOR):
    """The shaft under Kalle's cage, for real (Robb 2026-12-05: "das man wirklich checkt, man geht gewaltig tief nach
    unten"): three by three, 38 blocks down under the pad, which stays whole (the plugin opens it for the rider
    alone and rides them down; it finds the depth by itself). What passes the cage on the way: twelve blocks of
    lined shaft with lamps in niches and a timber ring every four, then raw rock in bands with older rings and two
    blue lamps, then the shell of a geode: basalt, calcite, amethyst. Dim light all the way, so the wall is seen
    to move."""
    top = FLOOR - 1
    lined = kit.Mix([("deepslate_bricks", 5), ("polished_deepslate", 2), ("cracked_deepslate_bricks", 1.2),
                 ("cobbled_deepslate", 1.5)], scale=2.0, seed=541)
    bands = ("cobbled_deepslate", "tuff", "blackstone", "smooth_basalt", "tuff", "cobbled_deepslate")
    for i in range(SHAFT_DEPTH + 1):
        y = top - i
        last = i == SHAFT_DEPTH
        for x in range(51, 56):
            for z in range(558, 563):
                inner = 52 <= x <= 54 and 559 <= z <= 561
                corner = x in (51, 55) and z in (558, 562)
                r = hash01(x, y, z, 547)
                if inner and not last:
                    w.set(x, y, z, "air")
                    continue
                if i < 12:
                    if i % 4 == 3:
                        state = log("y") if corner else log("x" if z in (558, 562) else "z")
                    else:
                        state = lined.at(x, y, z)
                elif i < 26:
                    if i % 6 == 1 and r < 0.8:
                        state = "stripped_spruce_log[axis=%s]" % ("y" if corner else ("x" if z in (558, 562) else "z"))
                    else:
                        state = bands[(i + int(2 * hash01(x, 0, z, 549))) // 3 % len(bands)]
                    if r < (i - 14) * 0.03:
                        state = "amethyst_block"
                elif i < 29:
                    state = "smooth_basalt" if r > 0.25 else "amethyst_block"
                elif i < 32:
                    state = "calcite" if r > 0.4 else "amethyst_block"
                else:
                    state = "amethyst_block" if r > 0.12 else "calcite"
                w.set(x, y, z, state)
        if last:
            break
        # lamps in niches of the wall (the cage fills the shaft): three warm ones in the lined part, two blue below
        niche = {2: 55, 6: 51, 10: 55, 16: 51, 22: 55}.get(i)
        if niche:
            w.set(niche, y, 560, "air")
            w.set(niche, y - 1, 560, "polished_deepslate")
            w.set(niche, y, 560, "lantern[hanging=false]" if i < 12 else "soul_lantern[hanging=false]")
        elif i >= 12 and i % 3 == 0:
            w.set(53, y, 560, "light[level=%d]" % (6 if i < 26 else 10))


def floor(w, geo):
    """The floor of the cavern: the place of Kalle's Chain Shaft, the Last Lamp, the lift's landing. The shaft's
    headframe, wheel and cage are the plugin's (LullShaft builds them from display blocks on the spot it is given),
    so the generator only lays the pad they stand on and lights the way to it."""
    FLOOR = geo["FLOOR"]
    y = FLOOR + 1
    for x in range(49, 58):                                 # the pad: dressed stone, a ring of darker tiles
        for z in range(556, 565):
            edge = x in (49, 57) or z in (556, 564)
            w.set(x, FLOOR, z, "deepslate_tiles" if edge else "polished_deepslate")
            for yy in range(y, y + 8):
                if not w.is_air(x, yy, z) and "water" not in w.name(x, yy, z):
                    w.set(x, yy, z, "air")
    for x, z in ((49, 556), (57, 556), (49, 564), (57, 564)):
        w.set(x, y, z, "polished_deepslate_wall")
        w.set(x, y + 1, z, "soul_lantern[hanging=false]")
    for z in (546, 550, 554):                               # the way from the lift to the shaft
        for x in (50, 56):
            if w.name(x, FLOOR, z) != "air" and w.is_air(x, y, z):
                w.set(x, y, z, "polished_deepslate_wall")
                w.set(x, y + 1, z, "soul_lantern[hanging=false]")
    kalle_shaft(w, FLOOR)
    w.mark("kalle_shaft", 53, y, 560)
    w.mark("marta", 48, y, 558, facing="east")
    w.places["kalle_shaft"] = "53.5 %d 560.5 180" % y       # yaw: the way out of the cage, towards the lift
    # the lift's landing: boards, two pit lamps
    for x in range(51, 56):
        for z in range(538, 546):
            if w.name(x, FLOOR, z) != "air":
                w.set(x, FLOOR, z, "dark_oak_planks" if (x + z) % 3 else "spruce_planks")
    for x in (49, 57):
        for yy in range(y, y + 5):
            if w.name(x, yy, 545) != "air":
                w.set(x, yy, 545, "air")
        pit_lamp(w, x, y, 545, (1, 0) if x == 49 else (-1, 0), glow=3)
    w.places["lift"]["stops"].append({"id": "floor", "y": y, "exit": "53.5 %d 543.5 0" % y, "bell": None,
                                      "opens_with": "s4"})


def benches(w, geo):
    """The working benches of The Terraces become one walk: an adit through the lift's rib joins each bench to the
    Haul Road where the road passes its level, and a plank bridge carries it over the stream."""
    RIM = geo["RIM"]

    def standable(x, f, z):
        return (not w.is_air(x, f, z)) and w.is_air(x, f + 1, z) and w.is_air(x, f + 2, z) \
            and "water" not in w.name(x, f, z)

    for n, d in enumerate((9, 18, 27), 1):
        f = RIM - d
        # the rib's flanks are rough: on every row find the first standable cell either side of it
        def flank(z, sign):
            for k in range(9, 24):
                if standable(AX + sign * k, f, z):
                    return AX + sign * k
            return None
        rows = {}
        for z in range(AZ - 58, AZ - 24):
            xw, xe = flank(z, -1), flank(z, 1)
            if xw is not None and xe is not None:
                rows[z] = (xw, xe)
        good = [z for z in rows if all(k in rows for k in (z - 2, z - 1, z + 1, z + 2))]
        if not good:
            print("bench", n, "has no straight way through the rib")
            continue
        c = min(good, key=lambda z: (max(rows[k][1] for k in range(z - 2, z + 3))
                                     - min(rows[k][0] for k in range(z - 2, z + 3)), abs(z - (AZ - 40))))
        xw = min(rows[k][0] for k in range(c - 2, c + 3))
        xe = max(rows[k][1] for k in range(c - 2, c + 3))
        for x in range(xw, xe + 1):
            for z in range(c - 2, c + 3):
                h = noise_hash(x, f, z)
                w.set(x, f, z, "stone_bricks" if h < 0.5 else ("cobblestone" if h < 0.8 else "gravel"))
                for y in range(f + 1, f + 5):
                    w.set(x, y, z, "air")
            for z in (c - 2, c + 2):                           # the top corners stay rock: a low arch
                w.set(x, f + 4, z, "andesite" if noise_hash(x, f + 4, z) < 0.5 else "cobblestone")
        for i, x in enumerate(range(xw + 1, xe, 4)):
            timber_set(w, x, c, f, (0, 1), half=2, height=4, lamp=(i % 2 == 1))
            if i % 2 == 1:
                for ox in (-1, 1):
                    if w.is_air(x + ox, f + 3, c):
                        w.set(x + ox, f + 3, c, "light[level=13]")
        w.mark("bench_%d" % n, xe + 2, f + 1, c)
        w.mark("bench_%d_adit" % n, xw - 1, f + 1, c)
        # the stream runs in a cut across the bench on the east side: planks over it, flush with the floor
        xs = [x for x in range(AX + 20, AX + 60) if standable(x, f, AZ - 3)]
        for x in xs:
            for z in range(AZ - 2, AZ + 3):
                if "water" in w.name(x, f, z):
                    w.set(x, f, z, "dark_oak_slab[type=top]")


# ----------------------------------------------------------------------------------------------- the crew's heading
# Last polish (2026-12-09, Robb: "ne art kleine mining gruppe, die tatsächlich neue art tunnel baut. sehr langsam ...
# prop drill ... evt kann man denen auch helfen"). The generator only prepares it: the mouth of a new heading in the
# wall of Station 1's ring (three blocks deep, a timber set, a lamp), and far behind it in the solid rock a closed
# pocket of better ore. The Mining plugin's TunnelCrew drives the heading from the mouth to the pocket in real
# time, block by block, with three miners and their rock drill (isle.json: crew_heading, crew_pocket).
HEADING_LEN = 30            # blocks from the mouth to the pocket's wall
POCKET_R = 4.6


def crew_heading(w, geo):
    f = geo["F"][0]
    best = None
    for (dx, dz) in ((0, 1), (1, 0), (-1, 0)):                      # south, east, west (north is the lift)
        px, pz = -dz, dx                                             # across the heading
        for off in (0, 7, -7, 14, -14, 21, -21):
            face = None
            for r in range(24, 52):
                x, z = AX + dx * r + px * off, AZ + dz * r + pz * off
                if solid(w, x, f + 1, z) and solid(w, x, f + 2, z) and w.is_air(x - dx, f + 1, z - dz) \
                        and w.is_air(x - dx, f + 2, z - dz) and solid(w, x - dx, f, z - dz):
                    face = r
                    break
            if face is None:
                continue
            ok = True
            for i in range(1, HEADING_LEN + 13):
                for a in range(-6, 7):
                    for y in range(f - 3, f + 9):
                        x, z = AX + dx * (face + i) + px * (off + a), AZ + dz * (face + i) + pz * (off + a)
                        if not solid(w, x, y, z):
                            ok = False
                            break
                    if not ok:
                        break
                if not ok:
                    break
            if ok:
                best = (dx, dz, off, face)
                break
        if best:
            break
    if not best:
        print("no room for the crew's heading")
        return
    dx, dz, off, face = best
    px, pz = -dz, dx
    facing = {(0, 1): "south", (1, 0): "east", (-1, 0): "west"}[(dx, dz)]

    def cell(i, a):
        return AX + dx * (face + i) + px * (off + a), AZ + dz * (face + i) + pz * (off + a)

    # the mouth: three blocks in, three wide, three high, a floor of trodden gravel, a set at the entrance
    for i in range(0, 3):
        for a in (-1, 0, 1):
            x, z = cell(i, a)
            for y in range(f + 1, f + 4):
                w.set(x, y, z, "air")
            w.set(x, f, z, "gravel" if hash01(x, f, z, 741) < 0.6 else "cobblestone")
    mx, mz = cell(0, 0)
    timber_set(w, mx, mz, f, (px, pz), half=2, height=4, lamp=True)
    # the pocket: a closed bubble in the rock, its skin studded with iron and redstone and a little gold
    cx, cz = cell(HEADING_LEN + 5, 0)
    ores = ("iron_ore", "iron_ore", "redstone_ore", "redstone_ore", "gold_ore", "raw_iron_block")
    for ax in range(-7, 8):
        for az in range(-7, 8):
            for ay in range(-2, 7):
                d = math.sqrt(ax * ax + az * az + (ay - 1.2) ** 2 * 1.9) + 1.3 * (hash01(cx + ax, f + ay, cz + az, 743) - 0.5)
                x, y, z = cx + ax, f + 1 + ay, cz + az
                if d < POCKET_R and ay >= 0:
                    w.set(x, y, z, "air")
                elif d < POCKET_R + 1.25 and hash01(x, y, z, 745) < 0.55:
                    w.set(x, y, z, ores[int(hash01(x, y, z, 747) * len(ores))])
    for (ax, az) in ((-2, -2), (2, 1), (0, 3)):                      # crystals of light in the pocket's floor
        if w.is_air(cx + ax, f + 1, cz + az):
            w.set(cx + ax, f + 1, cz + az, "light[level=9]")
    w.mark("crew_heading", mx, f + 1, mz, facing=facing, length=HEADING_LEN)
    w.mark("crew_pocket", cx, f + 1, cz)
    sx, sz = cell(-3, 0)
    w.mark("crew_site", sx, f + 1, sz, facing=facing)
    print("crew heading: mouth", (mx, f + 1, mz), facing, "pocket", (cx, f + 1, cz))


def noise_hash(x, y, z):
    return float(hash01(x, y, z, 733))


def build(w, geo):
    stations(w, geo)
    benches(w, geo)
    hall_dress(w, geo)
    crystals(w, geo)
    floor(w, geo)
    crew_heading(w, geo)
