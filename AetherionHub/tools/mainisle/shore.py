"""The bay's shores outside the harbour: Gullrest, the fishers' hamlet on the west shore, and the Seawatch Light
on the east head of the bay's mouth.

Gullrest (2026-12-17): Robb walked it and asked "Tackle hat auch ein ganzes village, ohne das was passiert?", and of
the rowing boats beside the jetty, built of slabs and trapdoors, "die, weg. durch props wenn dann ersetzen". So the
hamlet works now: two cottages gave their ground to a net yard (nets on poles, a mender, the fire) and a fish yard
(the gutting table, drying racks, the gutter) on either side of the smokehouse; on the shingle a boat lies on chocks
being caulked, another hangs upside down on trestles for her paint, two are moored at the jetty, all of them props
(main_props.py: boat_moored, boat_beached, boat_trestles); creels and coiled rope lie about. Three fisher folk have
their stages at that work (gull_netmender, gull_caulker, gull_gutter), each twelve blocks from Tackle and each other.
"""
import math
import os

import numpy as np
from scipy import ndimage

import kit
import land
import plan as P
import town as T
from build import Canvas, Mix, mix_set, stair, slab
from noise import Rng, hash01

SEA = P.SEA

# ------------------------------------------------------------------------------------------------ Gullrest
GY = 66
GBOX = (-124, -400, -70, -344)
GCORE = (-120, -397, -80, -347)
JETTY = (-73, -373, -57, -371)                  # from the beach out into the bay: x1, z1, x2, z2
SMOKE = (-91, -370, -85, -364)
NETYARD = (-96, -390, -80, -374)                # where a cottage stood north of the landing: nets, the mender, the fire
FISHYARD = (-97, -362, -80, -352)               # where one stood south of the smokehouse: gutting, racks, the gutter
GSTREETS = [([(-98, -347), (-98, -370)], 4, 2), ([(-107, -370), (-98, -370)], 4, 2),
            ([(-107, -370), (-107, -397)], 4, 2), ([(-96, -372), (-81, -372)], 3, 1)]

GPAVE = {
    "main": Mix([("cobblestone", 3), ("gravel", 2), ("andesite", 1.5)], scale=2.2, seed=601),
    "kerb": Mix([("cobblestone", 3), ("gravel", 2)], scale=2.0, seed=603),
    "street": Mix([("cobblestone", 3.4), ("gravel", 2.4), ("andesite", 1.6), ("coarse_dirt", 0.6)], scale=2.2,
                  seed=605),
    "lane": Mix([("gravel", 3), ("coarse_dirt", 2)], scale=2.0, seed=607),
    "square": Mix([("gravel", 3), ("cobblestone", 2)], scale=2.0, seed=609),
    "edge": Mix([("cobblestone", 3), ("gravel", 2)], scale=2.0, seed=611),
    "fore": Mix([("gravel", 2.5), ("coarse_dirt", 2), ("cobblestone", 1)], scale=2.0, seed=613),
    "yard": Mix([("grass_block", 5), ("coarse_dirt", 1), ("podzol", 0.3)], scale=3.0, seed=615),
}
TAR = kit.Style("tar", kit.FIELDSTONE, "cobblestone", "dark_oak", Mix([("dark_oak_planks", 4), ("spruce_planks", 1)],
                scale=1.8, seed=531), kit.SHINGLE, base2=kit.ROUGH, wood="dark_oak", shutter="spruce", door="spruce")
GPAL = [
    (kit.STYLES["boards"], 3.0),
    (TAR, 2.2),
    (kit.STYLES["craft"], 1.6),
    (kit.STYLES["craft"].but(plaster=kit.DAUB), 1.0),
]

# ------------------------------------------------------------------------------------------------ the light
LIGHT = (110, -482)
LIGHT_Y = 74
ASHLAR = Mix([("tuff_bricks", 5), ("polished_tuff", 1.6), ("tuff", 0.8), ("stone_bricks", 1.2)], scale=2.6, seed=621)
LIME = Mix([("calcite", 6), ("diorite", 1.2), ("polished_diorite", 0.8)], scale=2.2, seed=623)


def plan(g):
    XI, ZI = land.XI, land.ZI
    x1, z1, x2, z2 = GCORE
    core = (XI >= x1) & (XI <= x2) & (ZI >= z1) & (ZI <= z2) & (g.water < -900) & (np.abs(g.Hf - GY) < 1.3)
    g.Hf[core] = GY
    g.h2[core] = -1                                                      # the hamlet lays its own street
    free = np.isin(g.use, (land.FREE, land.STREET, land.ROAD, land.PATH))
    g.use[core & free] = land.SITE
    g.gullrest = core
    # the light's knoll: a level head of rock
    lx, lz = LIGHT
    d = np.hypot(XI - lx, ZI - lz)
    wgt = (1 - land.smooth(d, 7.5, 15)) * (g.water < -900)
    g.Hf[:] = g.Hf * (1 - wgt) + LIGHT_Y * wgt
    g.use[(d < 8) & np.isin(g.use, (land.FREE,))] = land.SITE


def smokehouse(w, t, lot):
    """The smokehouse: a low stone hut, most of it chimney."""
    c = lot.canvas(w, t.y)
    W, D = lot.w, lot.d
    st = kit.STYLES["craft"].but(base=kit.FIELDSTONE, roof=kit.SLATE)
    b = kit.Building(c, st, seed=131, ground=4, storey=4, lit=False)
    b.role = "smokehouse"
    b.wing(0, 0, W - 1, D - 2, floors=1, stone=1, axis="x", prof="plain")
    b.door()
    b.chimney((W - 1) // 2, (D - 2) // 2, wide=2, rise=5)
    b.build()
    kit.note(c, "fishrack", W + 1, 1, D - 3)
    kit.note(c, "fishrack", W + 1, 1, D - 6)
    return b


def gullrest(w, g, log=print):
    t = T.Town("gullrest", GBOX, GY, seed=131)
    rng = Rng(13101)
    sl = (slice(GBOX[1] - P.Z0, GBOX[3] + 1 - P.Z0), slice(GBOX[0] - P.X0, GBOX[2] + 1 - P.X0))
    core = g.gullrest[sl]
    t.use[~core] = T.OUT
    for pts, wd, rank in GSTREETS:
        t.street(pts, wd, rank)
    t.use[(t.use == T.STREET) & ~core] = T.OUT
    lot = t.reserve(*SMOKE, kind="smoke", face="north")
    t.frontage((2,), {5: 1.5, 7: 3, 9: 2}, {7: 2, 9: 3}, pg=0.15, gaps=(0, 3, 5), margin=2)
    t.frontage((1,), {5: 2, 7: 2}, {7: 2}, pg=0.1, gaps=(0, 3, 5), margin=2)
    gone = clear_yards(t)
    t.open_sides()
    t.yards()
    t.pave(w, GPAVE)
    floor = GPAVE["fore"]                                           # the fish yard's floor: trodden gravel and cobbles
    x1, z1, x2, z2 = FISHYARD
    for z in range(z1, z2 + 1):
        for x in range(x1, x2 + 1):
            if t.get(x, z) == T.YARD and hash01(x, z, 0, 617) < 0.8:
                w.set(x, GY, z, floor.at(x, GY, z))
    n = 0
    for lt in t.lots:
        if lt.kind == "house":
            lt.role = "cottage"
            T.house(w, t, lt, GPAL, rng, tall=0.0, ground=4)
            n += 1
    smokehouse(w, t, lot)
    log("gullrest: %d cottages and the smokehouse (%d cottages gave their ground to the yards)" % (n, gone))
    c = Canvas(w, 0, 0, 0)
    # the jetty on piles, one step under the beach's top
    x1, z1, x2, z2 = JETTY
    for x in range(x1, x2 + 1):
        wet = w.name(x, SEA, z1) == "water"
        for z in range(z1, z2 + 1):
            w.set(x, SEA + 1, z, "spruce_planks" if (x + z) % 5 else "dark_oak_planks")
            for y in range(SEA + 2, SEA + 5):
                if not w.is_air(x, y, z):
                    w.set(x, y, z, "air")
        if wet and (x - x1) % 4 == 0:
            for z in (z1, z2):
                y = SEA
                while y > w.y0 + 1 and w.name(x, y, z) == "water":
                    w.set(x, y, z, "dark_oak_log[axis=y]")
                    y -= 1
                if (x - x1) % 8 == 0:
                    w.set(x, SEA + 2, z, "dark_oak_log[axis=y]")
    kit.note(c, "stage", x1 - 4, kit.feet(w, x1 - 4, z1 + 1, GY + 3), z1 + 1, name="fisher", facing="east")
    kit.note(c, "netrack", x1 - 2, SEA + 2, z2 + 6)
    kit.note(c, "netrack", x1 - 3, SEA + 2, z1 - 8)
    kit.lamp(c, x2, SEA + 2, z1 + 1, "post")
    work(w, c, log)
    out = os.environ.get("MAINISLE_PLANS")
    if out:
        t.picture(os.path.join(out, "gullrest_plan.png"))
    g.towns = getattr(g, "towns", {})
    g.towns["gullrest"] = t
    return t


def clear_yards(t):
    """The cottages whose plots fall in the net yard or the fish yard are not built: their ground is a yard."""
    keep, gone = [], 0
    for lt in t.lots:
        cx, cz = (lt.x1 + lt.x2) / 2.0, (lt.z1 + lt.z2) / 2.0
        if lt.kind == "house" and any(a <= cx <= c and b <= cz <= d for (a, b, c, d) in (NETYARD, FISHYARD)):
            s = t.sl(lt.x1, lt.z1, lt.x2, lt.z2)
            t.use[s] = T.FREE
            t.lot_id[s] = 0
            gone += 1
            continue
        keep.append(lt)
    t.lots[:] = keep
    return gone


def work(w, c, log=print):
    """What the hamlet does: the nets, the boats, the catch. Three fisher folk at it (their stages twelve blocks from
    Tackle and from each other, the talk room before each kept clear), the boats as props, the creels and gear."""
    def at(key, x, z, top=GY + 3, **kw):
        kit.note(c, key, x, kit.feet(w, x, z, top), z, **kw)

    # the net yard: the mender before a line of nets on their poles, a boat upside down on trestles for her paint,
    # the fire behind the nets
    at("stage", -90, -380, name="gull_netmender", facing="south")
    for x in (-93, -90, -87):
        at("netpoles", x, -382, face="south")
    at("ropecoil", -84, -384, face="east")
    at("trestleboat", -85, -377, face="east")
    at("firepit", -88, -387)
    at("woodpile", -94, -388, face="east")
    at("choppingblock", -92, -386)
    at("eeltraps", -82, -378)
    at("eeltraps", -83, -383)
    # the shingle: a boat on her chocks being caulked, the caulker on the terrace above her, looking at his work
    at("stage", -74, -387, name="gull_caulker", facing="east")
    at("beachedboat", -69, -387, face="north")
    at("eeltraps", -72, -393)
    # the fish yard: the gutting table, the racks, the smokehouse's wood
    at("stage", -83, -358, name="gull_gutter", facing="north")
    at("fishtable", -83, -356, face="north")
    at("fishrack", -88, -357, face="east")
    at("fishrack", -88, -354, face="east")
    at("barrels", -80, -355, face="west")
    at("bucket", -81, -356)
    at("woodpile", -88, -362, face="north")
    for z in (-360, -356):                                          # the flakes on the shingle, the catch drying
        at("fishrack", -78, z, face="east")
    at("eeltraps", -72, -375)
    # the jetty: two boats on their painters, creels at its edge
    kit.note(c, "mooredboat", -64, SEA + 1, -369, face="east", turn=-5)
    kit.note(c, "mooredboat", -61, SEA + 1, -376, face="west", turn=7)
    kit.note(c, "eeltraps", -60, SEA + 2, -371)
    log("gullrest: 3 fisher folk at work, 4 boats (props), the net and fish yards")


def lantern(w, c, cx, cz, gy):
    """The Seawatch Light's lantern on its gallery (floor at gy): an octagon of glass, three panes to a side
    in an iron frame (the landward side is the door out onto the gallery), the lamp on its stand; over it a
    cornice on corbels and a bell-cast cap of teal stone, flared over the gallery, with its finial."""
    def ring(dx, dz):
        return (abs(dx) == 3 and abs(dz) <= 2) or (abs(dz) == 3 and abs(dx) <= 2)

    for k in range(1, 5):
        y = gy + k
        for dx in range(-3, 4):
            for dz in range(-3, 4):
                if not ring(dx, dz) and not (abs(dx) == 2 and abs(dz) == 2):
                    continue
                x, z = cx + dx, cz + dz
                post = abs(dx) == 2 or abs(dz) == 2
                door = dz == 3 and abs(dx) <= 1
                if k == 4:
                    w.set(x, y, z, "polished_tuff")
                elif post or (door and dx != 0):
                    w.set(x, y, z, "iron_bars")                # an iron frame: the lantern is glass
                elif door:
                    w.set(x, y, z, "air" if k <= 2 else "polished_tuff")
                else:
                    w.set(x, y, z, "glass_pane")
    w.set(cx, gy + 1, cz, "polished_tuff")
    kit.note(c, "beacon", cx, gy + 2, cz)
    w.set(cx, gy + 2, cz, "light[level=15]")
    # the cornice: corbels one out from the lantern's top
    for dx in range(-4, 5):
        for dz in range(-4, 5):
            if max(abs(dx), abs(dz)) == 4 and abs(dx) + abs(dz) <= 5:
                face = ("west" if dx > 0 else "east") if abs(dx) >= abs(dz) else ("north" if dz > 0 else "south")
                w.set(cx + dx, gy + 4, cz + dz, stair("polished_tuff", face, top=True))
    # the cap: rings of teal stone, wide over the gallery, steeper to the top
    radii = (4.4, 3.5, 2.8, 2.2, 1.7, 1.2, 0.8)
    for k, r in enumerate(radii):
        inner = radii[k + 1] if k + 1 < len(radii) else -1.0
        y = gy + 5 + k
        for dx in range(-5, 6):
            for dz in range(-5, 6):
                d = math.hypot(dx, dz)
                if d > r:
                    continue
                x, z = cx + dx, cz + dz
                if d > inner and (dx or dz):
                    face = ("west" if dx > 0 else "east") if abs(dx) >= abs(dz) else ("north" if dz > 0 else "south")
                    w.set(x, y, z, stair("dark_prismarine", face))
                else:
                    w.set(x, y, z, "dark_prismarine")
    top = gy + 5 + len(radii)
    w.set(cx, top, cz, "tuff_brick_wall")
    w.set(cx, top + 1, cz, "iron_bars")
    w.set(cx, top + 2, cz, "iron_bars")


def lighthouse(w, g, log=print):
    """The Seawatch Light: a tapering tower of tuff with a white band, a gallery on corbels, the lantern under a
    teal cap. A ladder runs up inside; the keeper's cottage leans on its landward side."""
    cx, cz = LIGHT
    y0 = LIGHT_Y
    c = Canvas(w, 0, 0, 0)
    H = 34
    r0, r1 = 5.3, 3.5

    def rad(k):
        return r0 - (r0 - r1) * min(1.0, k / float(H))
    for dx in range(-8, 9):                                             # the footing and a paved apron
        for dz in range(-8, 9):
            d = math.hypot(dx, dz)
            x, z = cx + dx, cz + dz
            if d <= 7.6 and w.name(x, y0, z) not in ("air", "water"):
                mix_set(c, x, y0, z, kit.ROUGH if d > 6.4 else kit.STONE)
            if d <= r0 + 0.4:
                for y in range(y0 - 3, y0 + 1):
                    mix_set(c, x, y, z, kit.ROUGH)
    for k in range(1, H + 1):
        r = rad(k)
        band = 11 <= k <= 24
        for dx in range(-7, 8):
            for dz in range(-7, 8):
                d = math.hypot(dx, dz)
                if d > r + 0.35:
                    continue
                x, y, z = cx + dx, y0 + k, cz + dz
                if d > r - 1.0:
                    if k in (10, 25, H):
                        w.set(x, y, z, "polished_tuff")
                    else:
                        mix_set(c, x, y, z, LIME if band else (kit.ROUGH if k <= 2 else ASHLAR))
                else:
                    w.set(x, y, z, "air")
                    if k % 7 == 0 and not (dx == 0 and dz == 1):
                        w.set(x, y, z, "spruce_planks")                 # a floor, with the ladder's hole
    for k in range(1, H + 1):                                           # the mast inside, the ladder on it
        w.set(cx, y0 + k, cz, "spruce_log[axis=y]")
        w.set(cx, y0 + k, cz + 1, "ladder[facing=south]")
    # the door (south, toward the path) and slits winding up
    for y in (y0 + 1, y0 + 2):
        for dz in range(2, 7):
            if w.name(cx, y, cz + dz) != "air" and dz >= 3:
                w.set(cx, y, cz + dz, "air")
    zf = cz + int(r0 + 0.35)
    w.set(cx, y0 + 1, zf, "warped_door[facing=north,half=lower,hinge=left,open=false]")
    w.set(cx, y0 + 2, zf, "warped_door[facing=north,half=upper,hinge=left,open=false]")
    w.set(cx, y0 + 3, zf, "polished_tuff")
    for i, k in enumerate(range(5, H - 3, 5)):
        ddx, ddz = [(1, 0), (0, -1), (-1, 0), (0, 1)][i % 4]
        r = int(rad(k) + 0.35)
        for kk in (k, k + 1):
            x, z = cx + ddx * r, cz + ddz * r
            if w.name(x, y0 + kk, z) != "air":
                w.set(x, y0 + kk, z, "air")
    # the gallery: a ring on corbels, its rail
    gy = y0 + H + 1
    R = r1 + 2.0
    for dx in range(-7, 8):
        for dz in range(-7, 8):
            d = math.hypot(dx, dz)
            x, z = cx + dx, cz + dz
            if d <= R + 0.3:
                if d > r1 + 0.35:
                    face = ("west" if dx > 0 else "east") if abs(dx) >= abs(dz) else ("north" if dz > 0 else "south")
                    w.set(x, gy - 1, z, stair("polished_tuff", face, top=True))
                w.set(x, gy, z, "polished_tuff" if d > R - 1.2 else "spruce_planks")
                if d > R - 0.9:
                    w.set(x, gy + 1, z, "tuff_brick_wall")
    w.set(cx, gy, cz + 1, "air")
    w.set(cx, gy, cz, "spruce_log[axis=y]")
    w.set(cx, gy, cz + 1, "ladder[facing=south]")
    lantern(w, c, cx, cz, gy)
    # the keeper's cottage
    t = T.Town("seawatch", (cx - 16, cz - 12, cx + 16, cz + 14), y0, seed=141)
    lot = t.reserve(cx + 7, cz - 3, cx + 13, cz + 5, kind="cottage", face="south")
    cc = lot.canvas(w, y0)
    b = kit.Building(cc, kit.STYLES["craft"].but(roof=kit.SLATE), seed=141, ground=4, storey=4)
    b.wing(0, 0, lot.w - 1, lot.d - 2, floors=2, stone=1, axis="z", prof="plain")
    b.door()
    b.chimney(1, 2, rise=2)
    b.build()
    for x in range(cx + 7, cx + 14):
        for z in range(cz - 3, cz + 6):
            for y in range(y0 - 3, y0):
                if w.name(x, y, z) in ("air", "water"):
                    mix_set(c, x, y, z, kit.ROUGH)
    kit.note(c, "stage", cx + 2, y0 + 1, cz + 8, name="lighthouse_keeper", facing="south")
    kit.lamp(c, cx - 1, y0 + 3, zf + 1, "wall", back="north")
    w.marks["seawatch_light"] = [cx + 0.5, float(gy + 1), cz + 0.5]


def build(w, g, log=print):
    gullrest(w, g, log)
    lighthouse(w, g, log)
