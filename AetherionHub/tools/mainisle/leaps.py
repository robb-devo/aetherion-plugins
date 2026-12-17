"""The four Leaps: where the pads to the skill isles stand on the island's rim.

Each Leap is a stone pier that runs out over the rim toward its isle. A gate of two pylons under a small roof
stands at its root, the pad lies at its far end with nothing in front of it but the sky and the isle. Beside the
gate the pad's guide has a shelter (the Surveyor at Miner's Leap, the guides at the Farmer's and the Forager's).
The return pad's landing is the paved court behind the gate.

Local coordinates: the origin is plan.PADS[name] on the ground block, +z looks at the isle.
"""
import numpy as np

import kit
import land
import plan as P
import town as T
from build import Canvas, Mix, mix_set, stair, slab
from noise import hash01

THEMES = {
    "mining": dict(face="south", title="Miner's Leap", stone=kit.STONE, wall="stone_brick_wall", cap="stone_brick",
                   wood="spruce", roof=kit.SLATE, npc="surveyor", hut="survey", style="craft"),
    "farming": dict(face="south", title="Farmer's Leap", stone=kit.FIELDSTONE, wall="cobblestone_wall",
                    cap="cobblestone", wood="oak", roof=kit.SHINGLE, npc="farm_isle_guide", hut="shelter",
                    style="boards"),
    "fishing": dict(face="north", title="Angler's Leap", stone=kit.TUFFSTONE, wall="tuff_brick_wall",
                    cap="tuff_brick", wood="dark_oak", roof=kit.TEAL, npc=None, hut=None, style="boards"),
    "forage": dict(face="east", title="Forager's Leap", stone=kit.ROUGH, wall="mossy_cobblestone_wall",
                   cap="mossy_cobblestone", wood="spruce", roof=kit.SHINGLE, npc="forage_pad_guide", hut="shelter",
                   style="boards"),
}
COURT = Mix([("stone_bricks", 3), ("andesite", 3), ("cobblestone", 2.4), ("polished_andesite", 1)], scale=2.2,
            seed=801)
PADFLOOR = "slime_block"                         # the Hub reads a pad by the slime under the feet (IslandLaunchPads)
PADRIM = "polished_blackstone"


def plan(g):
    """The court behind each gate is level and taken (the head itself is levelled in land.shape)."""
    XI, ZI = land.XI, land.ZI
    for name, (px, pz) in P.PADS.items():
        d = np.hypot(XI - px, ZI - pz)
        y = land.LEAP_Y[name]
        flat = (d < 12) & (np.abs(g.Hf - y) < 1.6) & (g.h2 < 0) & (g.water < -900)
        g.Hf[flat] = y
        g.use[(d < 12) & np.isin(g.use, (land.FREE,))] = land.SITE
        if THEMES[name]["hut"]:
            c = Canvas(None, px, 0, pz, T.ROT[THEMES[name]["face"]])
            (ax, _, az), (bx, _, bz) = c.at(-15, 0, -11), c.at(-6, 0, -3)
            g.level(min(ax, bx), min(az, bz), max(ax, bx), max(az, bz), y, margin=3)


def _roof(c, x1, x2, y, th, depth=2):
    """A small gable roof over the gate (the pylons stand on z -2 and -1): ridge along x."""
    for i in range(depth):
        for x in range(x1, x2 + 1):
            wx, wy, wz = c.at(x, y + i, 0)
            c.set(x, y + i, -1 - depth + i, stair_of(th["roof"], wx, wy, wz, "south"))
            c.set(x, y + i, depth - 2 - i, stair_of(th["roof"], wx, wy, wz, "north"))


def stair_of(roofing, wx, wy, wz, facing):
    mat = roofing.at(wx, wy, wz)
    return stair(mat, facing)


def leap(w, g, name, log=print):
    th = THEMES[name]
    px, pz = P.PADS[name]
    y = land.LEAP_Y[name]
    c = Canvas(w, px, y, pz, T.ROT[th["face"]])
    if not w.inside(px, y, pz):
        return
    stone = th["stone"]

    def ground(x, z):
        wx, wy, wz = c.at(x, 0, z)
        return w.top(wx, wz) >= y - 2

    # how far the land goes toward the isle, and the pier that runs out over it
    zr = 0
    while zr < 22 and all(ground(x, zr + 1) for x in (-2, 0, 2)):
        zr += 1
    L = max(zr + 5, 9)                                                  # the pier's last row
    for z in range(-7, L + 1):
        for x in range(-4, 5):
            edge = abs(x) == 4
            if z < -1 and abs(x) > 3:
                continue
            for yy in range(1, 9):
                if c.name(x, yy, z) not in ("air",):
                    c.set(x, yy, z, "air")
            if edge:
                mix_set(c, x, 0, z, stone)
            elif abs(x) == 3 or z in (-7, L):
                c.set(x, 0, z, "polished_andesite")
            else:
                mix_set(c, x, 0, z, COURT)
            if z <= zr:
                c.column_down(x, -1, z, "cobblestone", limit=10)
            else:                                                       # corbels under the overhang
                k = z - zr
                for yy in range(1, max(0, 5 - k) + 1):
                    wx, wy, wz = c.at(x, -yy, z)
                    c.set(x, -yy, z, kit.ROUGH.at(wx, wy, wz))
                if 5 - k >= 0 and abs(x) < 4:
                    c.set(x, -(5 - k) - 1, z, stair("cobblestone", "north", top=True))
    # the pad at the far end: five by three, a dark rim round it
    for x in range(-3, 4):
        for z in range(L - 4, L + 1):
            inner = abs(x) <= 2 and L - 3 <= z <= L - 1
            c.set(x, 0, z, PADFLOOR if inner else PADRIM)
    # parapets along both sides, posts every fourth block, none round the pad
    for z in range(0, L + 1):
        for x in (-4, 4):
            post = z % 4 == 0 or z == L
            if post:
                mix_set(c, x, 1, z, stone)
                c.set(x, 2, z, slab(th["cap"]))
                if z % 8 == 4:
                    kit.lamp(c, x, 3, z, "post")
            else:
                c.set(x, 1, z, th["wall"])
    # the gate: two pylons, a beam, a small roof
    for sx in (-1, 1):
        for x in (4 * sx, 5 * sx):
            for z in (-2, -1):
                c.column_down(x, 0, z, "cobblestone", limit=6)
                for yy in range(0, 7):
                    mix_set(c, x, yy, z, stone if yy else kit.ROUGH)
        c.set(3 * sx, 6, -2, stair(th["cap"], "east" if sx > 0 else "west", top=True))
        c.set(3 * sx, 6, -1, stair(th["cap"], "east" if sx > 0 else "west", top=True))
    for x in range(-5, 6):
        for z in (-2, -1):
            c.set(x, 7, z, "%s_log[axis=x]" % th["wood"] if abs(x) < 6 else "air")
    _roof(c, -6, 6, 8, th, depth=2)
    kit.note(c, "padsign", 0, 6, -3, face="north", text=th["title"])
    kit.note(c, "banner", -4, 6, -3, face="north", isle=name)
    kit.note(c, "banner", 4, 6, -3, face="north", isle=name)
    kit.lamp(c, -3, 6, -2, "hang")
    kit.lamp(c, 3, 6, -2, "hang")
    kit.note(c, "padring", 0, 1, L - 2, isle=name)
    kit.note(c, "spyglass", 3, 1, L - 6, face="south")
    kit.note(c, "bench", 6, 1, -5, face="west")
    # the court behind the gate, where the way back lands
    for x in range(-7, 8):
        for z in range(-12, -1):
            d = abs(x) * 0.9 + max(0, -4 - z) * 0.55
            if d < 7.2 and c.name(x, 0, z) in ("grass_block", "dirt", "coarse_dirt", "moss_block", "podzol",
                                              "andesite", "tuff", "gravel"):
                mix_set(c, x, 0, z, COURT if d < 6.2 or hash01(x, 5, z, 811) < 0.5 else kit.ROUGH)
    wx, wy, wz = c.at(0, 1, -5)
    lx, ly, lz = c.at(0, 1, L - 2)
    p1, p2 = c.at(-2, 1, L - 3), c.at(2, 1, L - 1)
    w.marks["leap_" + name] = dict(
        title=th["title"], facing=th["face"], landing=[wx + 0.5, wy, wz + 0.5],
        # the pad's box is the slime itself (its block row), the landing is where feet stand
        pad=[min(p1[0], p2[0]), ly - 1, min(p1[2], p2[2]), max(p1[0], p2[0]), ly - 1, max(p1[2], p2[2])],
        target=list(P.PAD_TARGETS[name]))
    # the guide's place
    if th["hut"] == "survey":
        h = c.sub(-14, 0, -4, rot=3)                                    # a hut five by seven, its door to the court
        b = kit.Building(h, kit.STYLES["craft"].but(roof=kit.SLATE), seed=821, ground=4, storey=4)
        b.role = "office"                                         # the surveyor's
        b.wing(0, 0, 6, 4, floors=1, stone=1, axis="x", prof="tall")
        b.door(at=4)
        b.chimney(1, 2, rise=2)
        b.build()
        kit.note(c, "theodolite", -7, 1, -10, face="south")
        kit.note(c, "stage", -8, 1, -6, name=th["npc"], facing="east")
        kit.note(c, "sign", -9, 3, -7, face="east", text="survey")
    elif th["hut"] == "shelter":
        for x in (-11, -8):
            for z in (-8, -5):
                for yy in range(1, 4):
                    c.set(x, yy, z, "%s_log[axis=y]" % th["wood"])
                c.column_down(x, 0, z, "cobblestone", limit=4)
        for x in range(-12, -6):
            for i, z in enumerate((-9, -8, -7)):
                wx, wy, wz = c.at(x, 4 + i, z)
                c.set(x, 4 + i, z, stair_of(th["roof"], wx, wy, wz, "south"))
                c.set(x, 4 + i, -4 - i if i < 2 else -6, stair_of(th["roof"], wx, wy, wz, "north") if i < 2
                      else th["roof"].at(wx, wy, wz) + "_slab[type=bottom]")
        for x in range(-11, -7):
            for z in range(-8, -4):
                if c.name(x, 0, z) in ("grass_block", "dirt", "coarse_dirt", "moss_block", "podzol"):
                    mix_set(c, x, 0, z, kit.ROUGH)
        kit.note(c, "stage", -6, 1, -6, name=th["npc"], facing="east")
        kit.note(c, "crate", -10, 1, -7)
        kit.lamp(c, -9, 3, -6, "hang")
    else:
        kit.note(c, "netrack", -7, 1, -6)
        kit.note(c, "bench", -6, 1, -5, face="east")
    log("%s: pier %d long, %d over the rim" % (th["title"], L + 8, L - zr))


def build(w, g, log=print):
    for name in P.PADS:
        leap(w, g, name, log)
