"""What stands between the houses: the landing stage, the terrace gates and their sluices, the well, the spring's
grotto, the wart cellar under the Granary, road lamps, and the small things of the fields (scarecrows, field signs,
ricks, benches, skeps).

plan(g) runs before the fields are laid, build(w, g) after the houses, dress(w, g) after the trees.
"""
import math

import numpy as np

import farmkit as fk
from farmkit import FIELDSTONE, FLAGS
from isle import (AX, BEE_MEADOW, BENCH_T, BENCH_Y, FIELD, FREE, G0, G4, LANDING, POOL, ROAD, SITES, SPRING, WAY,
                  X0, Z0, TERRACES, road_x, site_box, way)
from noise import Rng, hash01

WELL = (-287, 594)


def plan(g):
    """The sluice of each terrace: where the stream comes over that terrace's wall, and a bank way to it from the
    head of the road's flight."""
    g.sluices = {}
    pts = g.stream_pts
    for f in g.flights:
        if f["gate"] is None:
            continue
        for (ax, az), (bx, bz) in zip(pts, pts[1:]):
            a, b = (int(math.floor(ax)), int(math.floor(az))), (int(math.floor(bx)), int(math.floor(bz)))
            if g.H0[a[1] - Z0, a[0] - X0] == f["high"] and g.H0[b[1] - Z0, b[0] - X0] < f["high"]:
                head = f["z0"] + f["run"]
                rx = road_x(head)
                side = 1 if a[0] > rx else -1                    # the stream lies on this side of the road
                stand = (a[0] - 4 * side, a[1] + 2)
                way(g, [(rx + 2 * side, head + 1), (stand[0], head + 1), stand])
                g.sluices[f["gate"]] = dict(x=a[0], z=a[1] + 1, stand=stand, side=side, head=head, rx=rx)
                break
    g.take(WELL[0] - 2, WELL[1] - 2, WELL[0] + 2, WELL[1] + 2)
    way(g, [(WELL[0], WELL[1] + 3), (WELL[0], 600)])


def landing(w, g):
    """The stage the pad drops you on: a round of dressed stone on the isle's prow, open to the sky, a ring of
    darker stone in it, low lamps where it meets the road."""
    lx, lz = LANDING
    for x in range(lx - 9, lx + 10):
        for z in range(lz - 9, lz + 10):
            d = math.hypot(x - lx, z - lz)
            if d <= 8.3 and g.is_land(x, z):
                ring = 5.0 <= d < 6.0 or d < 1.0
                w.set(x, G0, z, "polished_andesite" if ring else FLAGS.at(x, G0, z))
                for y in range(G0 + 1, G0 + 4):
                    if w.name(x, y, z) != "air":
                        w.set(x, y, z, "air")
    for dx in (-6, 6):
        fk.lamp_post(w, lx + dx, G0 + 1, lz + 9, toward=(-1 if dx > 0 else 1, 0))
    g.take(lx - 15, lz - 16, lx + 15, lz + 11)            # no tree may reach over the stage or into the pad's arc
    w.mark("landing_stage", lx, G0 + 1, lz, radius=8)


def gates(w, g):
    """At the head of every big flight: an oak gate frame over the road. The terrace's sluice stands where the
    stream comes over the same wall; the plugin opens a terrace at its sluice."""
    for f in g.flights:
        n = f["gate"]
        if n is None:
            continue
        head = f["z0"] + f["run"]
        x, y = road_x(head), f["high"] + 1
        for ox in (-2, 2):
            w.set(x + ox, y, head, "cobblestone")
            for k in (1, 2, 3):
                w.set(x + ox, y + k, head, fk.log("y", "stripped_oak"))
        for ox in range(-2, 3):
            w.set(x + ox, y + 4, head, fk.log("x", "stripped_oak"))
        for ox in (-3, 3):
            w.set(x + ox, y + 4, head, "oak_stairs[facing=%s,half=top]" % ("east" if ox < 0 else "west"))
        for ox in (-1, 1):
            w.set(x + ox, y + 3, head, "lantern[hanging=true]")
        t = TERRACES[n]
        w.mark("t%d_gate" % n, x, y, head, terrace=t["id"], level=t["level"])
        w.mark("t%d_foot" % n, road_x(f["z0"] - 2), f["low"] + 1, f["z0"] - 2)
        s = g.sluices.get(n)
        if not s:
            continue
        fk.prop(w, "sluice_gate", s["x"] + 0.5, y - 1, s["z"] + 0.5, yaw=0.0, scale=2.0)
        sx, sz = s["stand"]
        w.mark("t%d_sluice" % n, sx, y, sz, terrace=t["id"], level=t["level"], water=[s["x"], y - 1, s["z"]])
        fk.lamp_post(w, sx - s["side"], y, sz + 2, toward=(s["side"], 0))


def well(w, g):
    """The well on Rootsteps: a stone ring with still water, a little roof on two posts. Marta draws here."""
    x0, z0 = WELL
    y = BENCH_Y[3]
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            d = max(abs(dx), abs(dz))
            w.set(x0 + dx, y, z0 + dz, FLAGS.at(x0 + dx, y, z0 + dz))
            if d == 1:
                w.set(x0 + dx, y + 1, z0 + dz, FIELDSTONE.at(x0 + dx, y + 1, z0 + dz) if dx and dz else
                      "stone_brick_slab[type=bottom]")
    w.set(x0, y, z0, "water[level=0]")
    w.set(x0, y + 1, z0, "water[level=0]")
    for dx in (-1, 1):
        for k in (2, 3):
            w.set(x0 + dx, y + k, z0, "oak_fence")
    for dx in (-1, 0, 1):
        w.set(x0 + dx, y + 4, z0, "spruce_slab[type=bottom]")
    w.set(x0, y + 3, z0, "chain[axis=y]")
    w.mark("well", x0, y + 1, z0 + 3)
    w.mark("marta", x0 + 3, y + 1, z0 + 4, yaw=90)


def spring(w, g):
    """Where the water comes from: a stack of mossy rock at the Crown's foot, the spring falling out of it into the
    pond."""
    x0, z0 = SPRING[0], SPRING[1] + 8
    rng = Rng(77)
    for dx in range(-4, 5):
        for dz in range(-3, 5):
            d = math.hypot(dx, dz * 1.2)
            top = int(round(6.5 - d * 1.5 + 1.5 * (hash01(x0 + dx, 1, z0 + dz, 81) - 0.5)))
            for k in range(1, max(0, top) + 1):
                x, y, z = x0 + dx, g.h(x0 + dx, z0 + dz) + k, z0 + dz
                if w.name(x, y, z) in ("air", "short_grass", "water"):
                    w.set(x, y, z, rng.weighted([("mossy_cobblestone", 4), ("andesite", 4), ("cobblestone", 2),
                                                 ("moss_block", 2), ("tuff", 1)]))
    top = G4 + 5
    w.set(x0, top, z0 - 1, "water[level=0]")
    for y in range(G4 + 1, top):
        w.set(x0, y, z0 - 2, "water[level=8]")
    w.set(x0, top, z0 - 2, "water[level=1]")
    w.mark("spring", SPRING[0], G4 + 1, SPRING[1] - 9)
    w.mark("spring_source", x0, top, z0 - 1)


def cellar(w, g):
    """The wart cellar under the Old Granary: a vault on soul sand, an aisle down its middle, reached by an open
    stair along the Granary's north wall. Nether Wart grows nowhere else on the network."""
    x1, z1, x2, z2 = site_box("old_granary")
    top = BENCH_Y[SITES["old_granary"][5]]             # the Granary's ground block
    fl = top - 6                                       # the cellar's floor block
    ax = (x1 + x2) // 2
    cells = []
    for x in range(x1 + 1, x2):
        for z in range(z1 + 2, z2 - 1):
            edge = x in (x1 + 1, x2 - 1) or z in (z1 + 2, z2 - 2)
            for y in range(fl, fl + 5):
                if edge or y == fl + 4:
                    w.set(x, y, z, FIELDSTONE.at(x, y, z) if y < fl + 4 else "stone_bricks")
                elif y == fl:
                    w.set(x, y, z, FLAGS.at(x, y, z) if x == ax else "soul_sand")
                else:
                    w.set(x, y, z, "air")
            if not edge and x != ax:
                w.set(x, fl + 1, z, "nether_wart[age=3]")
                g.crop_cells.add((x, fl + 1, z))
                cells.append((x, z))
    for z in range(z1 + 4, z2 - 2, 4):
        w.set(ax, fl + 3, z, "lantern[hanging=true]")
    # the stair: from the yard west of the Granary's north wall, down eastwards, then in through the north wall
    zs = z1 - 2
    xa = x1 - 3
    for i in range(0, 6):
        x = xa + i
        for y in range(top - i, top + 4):
            w.set(x, y, zs, "air")
        w.set(x, top - i, zs, "stone_brick_stairs[facing=west,half=bottom]")
        for zz in (zs - 1, zs + 1):
            for y in range(top - i, top + 1):
                w.set(x, y, zz, FIELDSTONE.at(x, y, zz))
            w.set(x, top + 1, zz, "cobblestone_wall")
    xb = xa + 6
    for x in range(xb, xb + 2):
        for y in range(fl, top + 4):
            w.set(x, y, zs, FLAGS.at(x, y, zs) if y == fl else "air")
        for zz in (zs - 1, zs + 1):
            for y in range(fl, top + 1):
                if not (zz == zs + 1 and x == xb and y in (fl + 1, fl + 2)):
                    w.set(x, y, zz, FIELDSTONE.at(x, y, zz))
            w.set(x, top + 1, zz, "cobblestone_wall")
    for y in range(fl, top + 1):
        w.set(xb + 2, y, zs, FIELDSTONE.at(xb + 2, y, zs))
    w.set(xb + 2, top + 1, zs, "cobblestone_wall")
    for z in range(zs + 1, z1 + 3):                    # the passage under the wall into the vault
        for y in (fl + 1, fl + 2):
            w.set(xb, y, z, "air")
        w.set(xb, fl, z, FLAGS.at(xb, fl, z))
    w.set(xb, fl + 3, zs, "lantern[hanging=true]")
    w.set(xb, fl + 4, zs, "chain[axis=y]")
    w.mark("wart_cellar", ax, fl + 1, (z1 + z2) // 2, box=[x1 + 2, fl + 1, z1 + 3, x2 - 2, fl + 3, z2 - 3])
    w.mark("cellar_stair", xa - 1, top + 1, zs)
    w.mark("cellar_keeper", xa - 3, top + 1, zs - 1, yaw=-90)
    g.fields.append(dict(id="wart_cellar", terrace="canewater", crop="wart", x=float(ax), y=fl + 1,
                         z=float((z1 + z2) // 2), radius=8.0, plants=len(cells),
                         box=[x1 + 2, z1 + 3, x2 - 2, z2 - 3]))


def road_lamps(w, g):
    """A lamp every fourteen blocks of the Steps Road, left and right in turn, never on a flight."""
    on_flight = set()
    for f in g.flights:
        on_flight.update(range(f["z0"] - 2, f["z0"] + f["run"] + 3))
    n = 0
    for i, (x, z) in enumerate(g.road):
        if i % 14 != 7 or z in on_flight or z < LANDING[1] + 12:
            continue
        side = 3 if (i // 14) % 2 else -3
        for s in (side, -side):
            cx = x + s
            y = g.h(cx, z)
            if g.use[z - Z0, cx - X0] in (FREE, WAY) and y == g.h(x, z) and w.is_air(cx, y + 1, z):
                if w.name(cx, y, z) in ("water", "farmland"):
                    continue
                fk.lamp_post(w, cx, y + 1, z, toward=(-1 if s > 0 else 1, 0))
                n += 1
                break
    return n


def build(w, g):
    landing(w, g)
    gates(w, g)
    well(w, g)
    spring(w, g)
    cellar(w, g)
    print("road lamps:", road_lamps(w, g))
    # the lesson: the wheat field of the landing nearest to Elsie, west of the road
    e = w.marks["elsie"]
    first = min((f for f in g.fields if f["terrace"] == "landing" and f["x"] < road_x(int(f["z"])) - 4),
                key=lambda f: math.hypot(f["x"] - e["x"], f["z"] - e["z"]))
    first["lesson"] = True
    w.mark("lesson_field", int(round(first["x"])), first["y"], int(round(first["z"])), radius=first["radius"],
           field=first["id"])
    px, pz = g.pool_way_end
    w.mark("pip", px, G0 + 1, pz + 1, yaw=-120)
    w.mark("landing_pool", POOL[0], G0 + 1, POOL[1], radius=7)
    w.mark("bee_meadow", BEE_MEADOW[0], g.h(BEE_MEADOW[0], BEE_MEADOW[1]) + 1, BEE_MEADOW[1], radius=BEE_MEADOW[2])
    fk.prop(w, "farm_bench", px + 3.5, G0 + 1, pz - 2 + 0.5, yaw=fk.YAW["north"])


# what stands in the yards: (building, prop, along its front, blocks out from the wall)
YARDS = (
    ("harvest_hall", "farm_bench", 1, 1), ("harvest_hall", "hay_bale", 13, 1),
    ("cottage_low", "farm_trough", 7, 2), ("cottage_low", "hay_bale", 1, 2),
    ("market_barn", "farm_crates", 5, 2), ("market_barn", "hay_bale", 15, 1), ("market_barn", "hay_bale", 16, 2),
    ("market_barn", "farm_trough", 12, 5),
    ("cottage_well", "farm_bench", 7, 1), ("oven_house", "farm_crates", 10, 1), ("oven_house", "farm_bench", 1, 1),
    ("hive_lodge", "bee_skep", 1, 2), ("hive_lodge", "bee_skep", 7, 2),
    ("hay_barn", "hay_bale", 11, 1), ("hay_barn", "hay_bale", 12, 3), ("tinker_shed", "hay_bale", 0, 2),
    ("old_granary", "hand_cart", 12, 2), ("old_granary", "hay_bale", 1, 1),
)


def stand(w, g, kind, x, z, yaw, body=((0, 0, 0),)):
    """A yard prop on the cell (x, z) if that cell is free ground."""
    y = g.h(x, z) + 1
    if not (g.is_land(x, z) and w.is_air(x, y, z) and w.is_air(x, y + 1, z)) or w.name(x, y - 1, z) in (
            "water", "farmland", "air"):
        return 0
    fk.prop(w, kind, x + 0.5, y, z + 0.5, yaw=yaw, body=body)
    return 1


def furnish(w, g):
    """Benches, bales, troughs and crates in the yards, a bench at every gate's head and two by the spring."""
    import town
    n = 0
    for (name, kind, along, out) in YARDS:
        x, z = town.front(name, out, along)
        n += stand(w, g, kind, x, z, fk.YAW[SITES[name][4]], body=() if kind == "farm_bench" else ((0, 0, 0),))
    for f in g.flights:
        if f["gate"] is not None:
            head = f["z0"] + f["run"] + 4
            n += stand(w, g, "farm_bench", road_x(head) + 3, head, fk.YAW["west"], body=())
    n += stand(w, g, "farm_bench", SPRING[0] + 10, SPRING[1] - 6, fk.YAW["west"], body=())
    n += stand(w, g, "farm_bench", SPRING[0] - 10, SPRING[1] - 5, fk.YAW["east"], body=())
    n += stand(w, g, "farm_crates", SITES["mill"][0] - 8, SITES["mill"][1] - 4, fk.YAW["west"])
    n += stand(w, g, "farm_trough", WELL[0] - 4, WELL[1], fk.YAW["east"])
    return n


def dress(w, g):
    """The fields' small things: a sign at each field's corner, a scarecrow in every third, ricks on the flank
    meadows, skeps on the bee meadow."""
    n = 0
    for i, f in enumerate(g.fields):
        if f["id"] in ("canewater_banks", "wart_cellar"):
            continue
        x1, z1, x2, z2 = f["box"]
        y = f["y"]
        for (sx, sz) in ((x1 - 1, z1), (x2 + 1, z1), (x1 - 1, z2), (x2 + 1, z2)):
            if g.use[sz - Z0, sx - X0] in (WAY, FREE) and g.h(sx, sz) == y - 1 and w.is_air(sx, y, sz):
                fk.prop(w, "field_sign_" + f["crop"], sx + 0.5, y, sz + 0.5, yaw=0.0)
                f["sign"] = [sx, y, sz]
                break
        if i % 3 == 0 and f["crop"] not in ("cane",):
            x0, z0 = int(round(f["x"])), int(round(f["z"]))
            spots = sorted(((dx * dx + dz * dz, x0 + dx, z0 + dz) for dx in range(-3, 4) for dz in range(-3, 4)))
            x, z = next(((sx, sz) for _, sx, sz in spots if (sx, y, sz) in g.crop_cells), (x0, z0))
            if g.use[z - Z0, x - X0] == FIELD and (x, y, z) in g.crop_cells:
                g.crop_cells.discard((x, y, z))
                w.set(x, y, z, "air")
                w.set(x, y - 1, z, "coarse_dirt")
                fk.prop(w, "scarecrow", x + 0.5, y, z + 0.5, yaw=180.0, body=((0, 0, 0), (0, 1, 0)))
                w.mark("scarecrow_%d" % n, x, y, z, field=f["id"])
                n += 1
    rng = Rng(505)
    ricks = 0
    for _ in range(4000):
        if ricks >= 16:
            break
        x, z = rng.int(X0 + 20, X0 + 363), rng.int(Z0 + 20, Z0 + 347)
        zi, xi = z - Z0, x - X0
        if abs(x - AX) < 96 or g.crown[zi, xi] or not g.land[zi, xi] or g.ed[zi, xi] < 8:
            continue
        if (g.use[zi - 2:zi + 3, xi - 2:xi + 3] != FREE).any() or (g.H[zi - 2:zi + 3, xi - 2:xi + 3] != g.H[zi, xi]).any():
            continue
        y = g.h(x, z) + 1
        if not all(w.name(x + dx, y + dy, z + dz) in ("air", "short_grass", "fern", "dandelion", "poppy")
                   for dx in (-1, 0, 1) for dz in (-1, 0, 1) for dy in (0, 1, 2, 3)):
            continue
        fk.prop(w, "hay_rick", x + 0.5, y, z + 0.5, yaw=90.0 * rng.int(0, 3), scale=1.2,
                body=tuple((dx, dy, dz) for dx in (-1, 0, 1) for dz in (-1, 0, 1) for dy in (0, 1)))
        g.use[zi - 1:zi + 2, xi - 1:xi + 2] = WAY
        ricks += 1
    bx, bz, br = BEE_MEADOW
    for k in range(7):
        a = k * 2 * math.pi / 7 + 0.4
        x, z = int(round(bx + math.cos(a) * (br - 6))), int(round(bz + math.sin(a) * (br - 6)))
        y = g.h(x, z) + 1
        if g.use[z - Z0, x - X0] == FREE and w.name(x, y - 1, z) == "grass_block":
            w.set(x, y, z, "air")
            fk.prop(w, "bee_skep", x + 0.5, y, z + 0.5, yaw=math.degrees(a) + 90, body=((0, 0, 0),))
    print("scarecrows:", n, "ricks:", ricks, "yard things:", furnish(w, g))
