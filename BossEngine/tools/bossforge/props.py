"""The props of the boss fights as models: what a boss throws, stands on, crawls out of and leaves behind.

Robb, after the bodies: "SO ein krass animierter boss, und stumpfe vanilla riesen pfeile, passt einfach nich" and
"du solltest ALLES polishen". Until now a rite boss in a modelled body fought among scaled vanilla blocks and item
sprites: concrete fangs, an end stone egg, hay cubes, arrow and egg sprites, log cubes. Every one of them is a
model from here now, painted with the palette of the body it belongs to.

    python3 props.py preview <dir>      one sheet per set, nothing written into the repo
    python3 props.py write              models, atlases, CustomModelData rows and the catalog

A set is one atlas (the props of one boss); a prop is one part of it, so one item display shows it. Space as in
the bodies: +Z forward, +X left, +Y up, 32 pixels to a block at size 1. A prop that stands has its foot at the
origin, one that flies points along +Z, one that lies flat has its middle at the origin.

What comes out:
  * assets/aetherion/models/item/prop/<set>/<prop>.json and textures/item/prop/<set>.png,
  * CustomModelData rows on minecraft:music_disc_relic from 9301 (prop_codes.json, append-only; the bodies keep
    9101 and up), and the row 9007 on minecraft:fishing_rod: the grappling hook in the hand ("hook/item"),
  * BossEngine/src/main/resources/boss-props.json for de.aetherion.bossengine.body.BossProps.
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image

import bossforge
from bossforge import Boss, noise, speckle, edge, glow, forge, render, petexport
from forge import hx, ramp

PACK = bossforge.PACK
MODELS = os.path.join(PACK, "models", "item", "prop")
TEXTURES = os.path.join(PACK, "textures", "item", "prop")
CATALOG = os.path.join(bossforge.REPO, "BossEngine", "src", "main", "resources", "boss-props.json")
CODES = os.path.join(bossforge.HERE, "prop_codes.json")
MATERIAL = bossforge.MATERIAL
FIRST_CODE = 9301
REF = "aetherion:item/prop/"
# The hook in the hand: the model "hook/item" on the rod the hook is made of. The same number is in
# de.aetherion.items.item.BossWeaponLook; like the weapons it stays below 9100.
HOOK_MATERIAL = "fishing_rod"
HOOK_CODE = 9007


def ramps(b, *cols, noise_=0.03):
    return [b.ramp(ramp(c, noise=noise_)) for c in cols]


def _set(sid):
    b = Boss(sid, ppb=32)
    b.root = b.bone("root", None, (0, 0, 0))
    b.lit = set()
    return b


def _prop(b, name, bright=False):
    part = b.part(name, b.root, bright=bright)
    return part


def oct_y(part, name, y0, y1, a, b_, **kw):
    """An eight-sided slab lying in the ground plane: two crossed boxes (the second a hair lower so no two faces
    share a plane)."""
    part.add(name + "_x", (-a, y0, -b_, a, y1, b_), **kw)
    part.add(name + "_z", (-b_, y0 + 0.04, -a, b_, y1 - 0.04, a), **kw)


def oct_z(part, name, z0, z1, a, b_, cy=0.0, **kw):
    """The same standing upright, facing along z (a coin on its edge)."""
    part.add(name + "_x", (-a, cy - b_, z0, a, cy + b_, z1), **kw)
    part.add(name + "_y", (-b_, cy - a, z0 + 0.04, b_, cy + a, z1 - 0.04), **kw)


# ================================================================================================ Hollow Lurker
def lurker():
    """Ink, sculk and the cyan light of the thing below: its fangs, its hands, its pool and what grows out of it."""
    b = _set("lurker")
    ink, robe, sculk, cyan, pale, bone, void = ramps(
        b, "#1b2026", "#232b36", "#0f3b42", "#2ad6cc", "#b4fbf4", "#aebcb8", "#07090c")

    # a fang: rooted in sculk, pale bone, curving in over what it closes on (+z is inward)
    f = _prop(b, "fang")
    f.add("root", (-4.5, 0, -4, 4.5, 6, 4), mat=sculk, tag="sculk")
    f.add("gum", (-3.6, 5, -3.2, 3.6, 11, 3.2), mat=ink, tag="ink")
    f.add("s1", (-2.9, 10, -2.6, 2.9, 21, 2.6), mat=bone, tag="tooth")
    f.add("s2", (-2.2, 20, -2.0, 2.2, 31, 2.2), mat=bone, tag="tooth", rot=("x", 22.5, (0, 20, 0)))
    f.add("s3", (-1.5, 29, 2.6, 1.5, 38, 5.6), mat=bone, tag="tooth", rot=("x", 45, (0, 29, 4.0)))
    f.add("tip", (-0.8, 33, 8.4, 0.8, 39, 10.0), mat=pale, tag="lit", rot=("x", 45, (0, 34, 9.4)))
    f.add("vein", (-0.5, 6, 3.2, 0.5, 20, 3.7), mat=cyan, tag="lit")

    # a hand out of the pool: a forearm of ink, a palm, four long fingers that curl forward, lit claws
    h = _prop(b, "hand")
    h.add("arm", (-3, 0, -2.6, 3, 17, 2.6), mat=robe, tag="ink")
    h.add("cuff", (-3.8, 0, -3.4, 3.8, 3, 3.4), mat=sculk, tag="sculk")
    h.add("palm", (-5.4, 16, -2.2, 5.4, 26, 2.2), mat=ink, tag="ink")
    for i, x in enumerate((-4.3, -1.45, 1.45, 4.3)):
        top = 34 if i in (1, 2) else 32.5
        h.add("f%da" % i, (x - 1.05, 25, -1.4, x + 1.05, top, 1.4), mat=ink, tag="ink")
        h.add("f%db" % i, (x - 0.95, top - 1, -1.1, x + 0.95, top + 6, 1.1), mat=ink, tag="ink",
              rot=("x", 45, (x, top - 1, 0)))
        h.add("f%dc" % i, (x - 0.6, top + 5, -0.7, x + 0.6, top + 9, 0.7), mat=pale, tag="lit",
              rot=("x", 45, (x, top - 1, 0)))
    h.add("thumb", (5.4, 18, -1.2, 8.2, 24, 1.2), mat=ink, tag="ink")
    h.add("thumb_tip", (7.4, 23, -0.7, 8.6, 27, 0.7), mat=pale, tag="lit")
    h.add("rune", (-1.5, 19, 2.2, 1.5, 23, 2.6), mat=cyan, tag="lit")

    # the pool: a flat eight-sided sheet of black that turns round a deeper middle
    p = _prop(b, "pool")
    up = ("up",)
    p.add("mid", (-14, 0, -14, 14, 0.5, 14), mat=ink, tag="pool", faces=up)
    for i, (x0, z0, x1, z1) in enumerate(((-9, 14, 9, 20), (-9, -20, 9, -14), (14, -9, 20, 9), (-20, -9, -14, 9),
                                         (9, 14, 14, 17), (-14, 14, -9, 17), (9, -17, 14, -14), (-14, -17, -9, -14),
                                         (14, 9, 17, 14), (14, -14, 17, -9), (-17, 9, -14, 14), (-17, -14, -14, -9))):
        p.add("rim%d" % i, (x0, 0, z0, x1, 0.5, z1), mat=ink, tag="pool", faces=up)

    @b.paint
    def _pool(P):
        if P.tag != "pool":
            return
        r = np.sqrt(P.x * P.x + P.z * P.z)
        arm = np.sin(np.arctan2(P.z, P.x) * 3.0 + r * 0.42)
        P.set(r >= 0, void)
        P.set(arm > 0.45, ink)
        P.set(arm > 0.82, sculk)
        P.set((arm > 0.94) & (noise(P, 5, 1.0) > 0.45), cyan)
        P.set(r > 17.5, sculk)
        P.set(r < 5.5, void)
        P.light -= 0.12

    # a tendril of sculk that grows out of the pool and carries buds of light
    t = _prop(b, "tendril")
    t.add("foot", (-4, 0, -4, 4, 4, 4), mat=sculk, tag="sculk")
    t.add("a", (-3, 3, -3, 3, 12, 3), mat=ink, tag="ink")
    t.add("b", (-2.5, 11, -1.6, 2.5, 21, 3.4), mat=sculk, tag="sculk")
    t.add("c", (-2, 20, -0.4, 2, 30, 3.6), mat=ink, tag="ink")
    t.add("d", (-1.5, 29, -1.0, 1.5, 38, 2.0), mat=sculk, tag="sculk")
    t.add("bud_top", (-2.2, 37, -1.7, 2.2, 41.5, 2.7), mat=cyan, tag="lit")
    t.add("bud_a", (2.5, 13, -1, 4.6, 16, 1.2), mat=cyan, tag="lit")
    t.add("bud_b", (-4.4, 23, 0.4, -2, 26, 2.6), mat=pale, tag="lit")
    t.add("bud_c", (1.5, 31, -0.2, 3.2, 33.4, 1.6), mat=cyan, tag="lit")

    speckle(b, sculk, 0.22, 3, tags=("ink",), cell=2.0)
    speckle(b, cyan, 0.05, 7, tags=("sculk",))
    speckle(b, ink, 0.25, 9, tags=("sculk",), cell=2.0)
    speckle(b, pale, 0.12, 11, tags=("tooth",), cell=2.0)

    @b.paint
    def _stain(P):                                  # a tooth is dark where it leaves the gum
        if P.tag == "tooth":
            P.light -= np.clip((16.0 - P.y) * 0.03, 0.0, 0.25)
    glow(b, ("lit",), 0.3)
    return b


# ================================================================================================ McNugget
EGG = ((0, 2, 6, 4), (2, 5, 9, 6.2), (5, 10, 11.5, 8.2), (10, 19, 12.5, 9), (19, 24, 11.5, 8.2), (24, 28, 9.5, 6.6),
       (28, 31, 7, 4.6), (31, 33, 4, 2.6))


def nugget():
    """Shell, yolk, straw and feathers: the egg he comes out of and the eggs he throws, the nest, what an egg leaves
    when it bursts, his crown and what is left of him."""
    b = _set("nugget")
    shell, shell_d, gold, gold_d, crumb, crumb_d, straw, straw_d, yolk, yolk_d, white, comb, dark, steel = ramps(
        b, "#fbf7ec", "#dccfb2", "#f0c040", "#b7801f", "#e09a2c", "#b06a1b", "#d2aa4e", "#8f6a2a", "#ffc93c", "#f08a1c",
        "#ffffff", "#d8392c", "#2a2018", "#c9ced8")

    def layers(part, rows, lift=0.0, tag="shell", mat=None):
        for i, (y0, y1, a, b_) in enumerate(rows):
            oct_y(part, "l%d" % i, y0 + lift, y1 + lift, a, b_, mat=shell if mat is None else mat, tag=tag)

    e = _prop(b, "egg")
    layers(e, EGG)
    ec = _prop(b, "egg_cracked")
    layers(ec, EGG, tag="cracked")
    eg = _prop(b, "egg_gold", bright=True)           # the golden one of the barrage: the one worth running from
    layers(eg, EGG, tag="golden", mat=gold)

    # the lower half, open: a jagged rim and the yolk light inside
    sb = _prop(b, "shell_bottom")
    layers(sb, EGG[:3] + ((10, 15, 12.5, 9),), tag="shell")
    sb.add("inside", (-8.5, 15, -8.5, 8.5, 15.3, 8.5), mat=yolk, tag="inside", faces=("up",))
    for i, (x, z, hgt) in enumerate(((-11, -3, 4), (-11, 4, 2.5), (11, -5, 3), (11, 2, 4.5), (-4, 8, 3.5), (3, 8, 2.5),
                                    (-6, -8.9, 2.5), (1, -8.9, 4))):
        long_x = abs(x) < 10
        box = (x, 15, z - 0.45, x + 3, 15 + hgt, z + 0.45) if long_x else (x - 0.45, 15, z, x + 0.45, 15 + hgt, z + 3)
        sb.add("tooth%d" % i, box, mat=shell, tag="shell")

    # the cap: the upper half upside up, teeth hanging from its rim
    st = _prop(b, "shell_top")
    layers(st, tuple((y0 - 17, y1 - 17, a, b_) for (y0, y1, a, b_) in ((17, 19, 12.5, 9),) + EGG[4:]), tag="shell")
    for i, (x, z, hgt) in enumerate(((-11, -4, 3), (-11, 3, 4), (11, -3, 4.5), (11, 4, 2.5), (-5, 8, 3), (2, 8, 4),
                                    (-3, -8.9, 4), (4, -8.9, 2.5))):
        long_x = abs(x) < 10
        box = (x, -hgt, z - 0.45, x + 3, 0, z + 0.45) if long_x else (x - 0.45, -hgt, z, x + 0.45, 0, z + 3)
        st.add("tooth%d" % i, box, mat=shell, tag="shell")

    sh = _prop(b, "shard")
    sh.add("a", (-3, -2.5, -0.5, 3, 2.5, 0.5), mat=shell, tag="shell")
    sh.add("b", (-1.6, 2.5, -0.5, 1.6, 4.6, 0.5), mat=shell, tag="shell", rot=("z", 22.5, (0, 2.5, 0)))
    sh.add("c", (1.5, -4.2, -0.5, 3.4, -2.5, 0.5), mat=shell, tag="shell")

    # the nest: a floor of straw and a wall of twigs laid round it, a second course on top that sticks out
    n = _prop(b, "nest")
    oct_y(n, "floor", 0, 1.6, 15, 10.5, mat=straw_d, tag="straw")
    for i, (x0, z0, x1, z1) in enumerate(((-8.5, 14, 8.5, 18.5), (-8.5, -18.5, 8.5, -14), (14, -8.5, 18.5, 8.5),
                                         (-18.5, -8.5, -14, 8.5))):
        n.add("wall%d" % i, (x0, 1, z0, x1, 6.5, z1), mat=straw, tag="straw")
    for i, (sx, sz) in enumerate(((1, 1), (-1, -1), (1, -1), (-1, 1))):
        cx, cz = 12.2 * sx, 12.2 * sz
        n.add("diag%d" % i, (cx - 7.5, 1, cz - 2.2, cx + 7.5, 6.5, cz + 2.2), mat=straw, tag="straw",
              rot=("y", 45 if sx == sz else -45, (cx, 3, cz)))
    for i, (x0, y0, z0, x1, y1, z1, deg, ox, oz) in enumerate((
            (-12, 6, 14.5, 6, 8, 16.3, 22.5, -3, 15.4), (-6, 6, -17, 13, 8, -15.2, 22.5, 3, -16),
            (14.6, 6, -11, 16.4, 8, 5, -22.5, 15.5, -3), (-17, 6, -4, -15.2, 8, 12, -22.5, -16, 4),
            (-4, 7.5, 13, 16, 9, 14.4, -22.5, 6, 13.7), (-16, 7.5, -15, 3, 9, -13.6, -22.5, -6, -14.3))):
        n.add("twig%d" % i, (x0, y0, z0, x1, y1, z1), mat=straw_d, tag="twig", rot=("y", deg, (ox, 7, oz)))

    # what a burst egg leaves: a splash of white with the yolk standing in it
    y = _prop(b, "yolk")
    oct_y(y, "white", 0, 0.9, 13, 8.5, mat=white, tag="eggwhite")
    y.add("lobe_a", (9, 0, 5, 16.5, 0.8, 11), mat=white, tag="eggwhite")
    y.add("lobe_b", (-16, 0, -5, -11, 0.8, 2), mat=white, tag="eggwhite")
    y.add("lobe_c", (-7, 0, -13.5, -1, 0.8, -8), mat=white, tag="eggwhite")
    oct_y(y, "yolk", 0.9, 3.0, 6, 4, mat=yolk, tag="yolk")
    y.add("yolk_top", (-3.4, 3.0, -3.4, 3.4, 4.2, 3.4), mat=yolk, tag="yolk")

    # a feather, quill down: white vane, golden tip
    fe = _prop(b, "feather")
    fe.add("quill", (-0.45, 0, -0.35, 0.45, 24, 0.35), mat=gold_d, tag="quill")
    fe.add("vane_low", (-2.2, 4, -0.22, 2.2, 8, 0.22), mat=shell, tag="vane")
    fe.add("vane", (-3.6, 8, -0.22, 3.6, 19, 0.22), mat=shell, tag="vane")
    fe.add("vane_high", (-2.6, 19, -0.22, 2.6, 23, 0.22), mat=shell, tag="vane")
    fe.add("vane_tip", (-1.4, 23, -0.22, 1.4, 26, 0.22), mat=gold, tag="vane")

    # the smallest crown in the Borderlands
    c = _prop(b, "crown")
    for i, (x0, z0, x1, z1) in enumerate(((-5, 4, 5, 5), (-5, -5, 5, -4), (4, -4, 5, 4), (-5, -4, -4, 4))):
        c.add("band%d" % i, (x0, 0, z0, x1, 3.2, z1), mat=gold, tag="crown")
    for i, (x, z) in enumerate(((-5, -5), (4, -5), (-5, 4), (4, 4), (-0.5, -5), (-0.5, 4), (-5, -0.5), (4, -0.5))):
        c.add("point%d" % i, (x, 3.2, z, x + 1, 6.4 if i < 4 else 5.2, z + 1), mat=gold, tag="crown")
    for i, (x0, z0, x1, z1) in enumerate(((-1, 5, 1, 5.5), (-1, -5.5, 1, -5))):
        c.add("gem%d" % i, (x0, 0.8, z0, x1, 2.4, z1), mat=comb, tag="lit")

    # what is left of him: done to a turn, on a platter
    r = _prop(b, "roast")
    oct_y(r, "platter", 0, 1.3, 15.5, 10.5, mat=steel, tag="platter")
    r.add("body", (-8.5, 1.3, -6.5, 8.5, 10, 7), mat=crumb, tag="roast")
    r.add("breast", (-6.5, 10, -4.5, 6.5, 12.6, 5), mat=crumb, tag="roast")
    for side in (1, -1):
        bossforge.add(r, "thigh" + ("l" if side > 0 else "r"), (6.5, 5, -7.5, 10.5, 9.5, -3), side, mat=crumb, tag="roast")
        bossforge.add(r, "leg" + ("l" if side > 0 else "r"), (7.4, 9, -7, 9.8, 16, -4.4), side, mat=crumb_d, tag="roast")
        bossforge.add(r, "knob" + ("l" if side > 0 else "r"), (6.9, 16, -7.5, 10.3, 18.4, -3.9), side, mat=white, tag="knob")
        bossforge.add(r, "wing" + ("l" if side > 0 else "r"), (8.5, 4, 1, 10.6, 8, 6), side, mat=crumb_d, tag="roast")
    r.add("leaf_a", (-13, 1.3, 2, -9.5, 2.3, 6), mat=b.ramp(ramp("#5fa23c", noise=0.03)), tag="leaf")
    r.add("leaf_b", (9.5, 1.3, -7.5, 13.5, 2.3, -4.5), mat=len(b.ramps) - 1, tag="leaf")

    @b.paint
    def _shell(P):
        if P.tag in ("shell", "cracked") and P.name not in ("shard",):
            P.set(noise(P, 3, 1.0) < 0.05, gold_d)
            P.set(noise(P, 5, 2.0) < 0.07, shell_d)
        if P.tag == "cracked" and P.face.dir not in ("up", "down"):
            u = P.x + P.z
            line = 17.0 + 3.2 * np.sin(u * 0.55) + 1.6 * np.sin(u * 1.9)
            d = np.abs(P.y - line)
            P.set(d < 1.7, yolk)
            P.set(d < 0.8, dark)
            branch = (np.abs(P.y - line - (u % 9.0)) < 0.7) & (P.y > line) & (P.y < line + 6)
            P.set(branch, dark)
        if P.tag == "golden":
            P.set(noise(P, 27, 2.0) < 0.16, gold_d)
            P.set(noise(P, 29, 1.0) < 0.05, shell)
            P.light += np.where(P.y > 20, 0.1, 0.0)
        if P.tag == "inside":
            rr = np.sqrt(P.x * P.x + P.z * P.z)
            P.set(rr > 5.5, shell_d)
            P.set(rr > 7.8, dark)
        if P.tag == "eggwhite":
            P.set(noise(P, 9, 3.0) < 0.12, shell_d)
        if P.tag == "yolk":
            P.set(noise(P, 13, 2.0) < 0.2, yolk_d)
        if P.tag == "vane":
            barb = (np.floor(P.y - np.abs(P.x)) % 3) == 0
            P.set(barb & (P.ramp == shell), shell_d)
        if P.tag == "roast":
            P.set(noise(P, 15, 2.0) < 0.3, crumb_d)
            P.set(noise(P, 17, 1.0) < 0.05, gold)
        if P.tag == "platter":
            rr = np.sqrt(P.x * P.x + P.z * P.z)
            P.light += np.where(rr > 12.5, 0.12, -0.04)
    speckle(b, straw_d, 0.38, 21, tags=("straw",), cell=1.0)
    speckle(b, gold, 0.08, 23, tags=("straw", "twig"))
    speckle(b, gold_d, 0.1, 25, tags=("crown",))
    glow(b, ("lit", "inside", "yolk"), 0.22)
    yt = y.get("yolk_top").face("up")
    yt.px(1, 1, hx("#fff2b8"))
    yt.px(2, 1, hx("#fff2b8"))
    return b


# ================================================================================================ Bridge Troll
def troll():
    """Gold, chain and toll wood: the coin he takes, the heap he sits on, the chain across the bridge, the toll
    gate and the chest of takings."""
    b = _set("troll")
    gold, gold_d, gold_l, wood, wood_d, iron, iron_d, red, cream, ivory = ramps(
        b, "#f0c040", "#b7801f", "#ffe58a", "#6b4630", "#4a2f20", "#6a6e7a", "#474a55", "#b8322a", "#ece2c6", "#ece2c6")

    # the toll coin, on its edge: a thick rim and his tusk struck into both faces
    c = _prop(b, "coin")
    oct_z(c, "disc", -1.1, 1.1, 7, 4.6, cy=7, mat=gold, tag="coin")

    # THE toll: the coin as tall as a man that he rolls down the road, and the last one he ever takes
    tl = _prop(b, "toll")
    for i, deg in enumerate((0, 45, 90, 135)):
        th = 1.9 - i * 0.06
        kw = {} if deg == 0 else {"rot": ("z", deg if deg <= 45 else deg - 180, (0, 22, 0))}
        if deg == 90:
            tl.add("face%d" % i, (-9.1, 0, -th, 9.1, 44, th), mat=gold, tag="toll")
        else:
            tl.add("face%d" % i, (-22, 12.9, -th, 22, 31.1, th), mat=gold, tag="toll", **kw)
    tl.add("boss_s", (-6, 16, 1.9, 6, 28, 2.6), mat=gold_l, tag="tollboss")
    tl.add("boss_n", (-6, 16, -2.6, 6, 28, -1.9), mat=gold_l, tag="tollboss")

    # what is left of a toll gate
    sp = _prop(b, "splinter")
    sp.add("a", (-1.3, -6, -0.8, 1.3, 6, 0.8), mat=wood, tag="wood")
    sp.add("b", (-0.9, 1, -0.7, 1.1, 8.5, 0.7), mat=wood_d, tag="wood", rot=("z", 22.5, (0, 1, 0)))
    sp.add("c", (-1.0, -8.5, -0.6, 0.6, -5, 0.6), mat=wood_d, tag="wood")

    # a heap of them
    p = _prop(b, "pile")
    for i, (y0, y1, a, b_) in enumerate(((0, 3.2, 14, 10), (3.2, 6.2, 11, 7.6), (6.2, 9, 7.6, 5), (9, 11.2, 4.2, 2.6))):
        oct_y(p, "h%d" % i, y0, y1, a, b_, mat=gold, tag="heap")
    for i, (x, y_, z, deg) in enumerate(((9, 4.2, 3, 22.5), (-8, 5, -4, -45), (3, 8.4, -4.5, 45), (-3, 9.6, 3, -22.5))):
        p.add("loose%d" % i, (x - 2.6, y_, z - 0.6, x + 2.6, y_ + 5.2, z + 0.6), mat=gold_l, tag="coin_edge",
              rot=("z", deg, (x, y_, z)))

    # a length of chain, one block long, hanging down from the origin
    ch = _prop(b, "chain")
    for i in range(5):
        y1 = -i * 6.2
        y0 = y1 - 8
        if i % 2 == 0:
            ch.add("l%da" % i, (-2.6, y0, -0.7, -1.3, y1, 0.7), mat=iron, tag="chain")
            ch.add("l%db" % i, (1.3, y0, -0.7, 2.6, y1, 0.7), mat=iron, tag="chain")
            ch.add("l%dc" % i, (-1.3, y1 - 1.3, -0.7, 1.3, y1, 0.7), mat=iron, tag="chain")
            ch.add("l%dd" % i, (-1.3, y0, -0.7, 1.3, y0 + 1.3, 0.7), mat=iron, tag="chain")
        else:
            ch.add("l%da" % i, (-0.7, y0, -2.6, 0.7, y1, -1.3), mat=iron_d, tag="chain")
            ch.add("l%db" % i, (-0.7, y0, 1.3, 0.7, y1, 2.6), mat=iron_d, tag="chain")
            ch.add("l%dc" % i, (-0.7, y1 - 1.3, -1.3, 0.7, y1, 1.3), mat=iron_d, tag="chain")
            ch.add("l%dd" % i, (-0.7, y0, -1.3, 0.7, y0 + 1.3, 1.3), mat=iron_d, tag="chain")

    # the toll gate in its three pieces (he comes down through it): a post capped in gold, foot at the origin ...
    g = _prop(b, "post")
    g.add("post", (-2.75, 0, -3, 2.75, 36, 3), mat=wood, tag="wood")
    g.add("foot", (-3.75, 0, -4, 3.75, 4, 4), mat=wood_d, tag="wood")
    g.add("band", (-3.25, 24, -3.5, 3.25, 27, 3.5), mat=iron_d, tag="iron")
    g.add("cap", (-3.45, 36, -3.7, 3.45, 39, 3.7), mat=gold, tag="goldcap")
    g.add("knob", (-1.65, 39, -1.7, 1.65, 42, 1.7), mat=gold, tag="goldcap")
    # ... and the striped bar with his coin on a board under it, the bar's middle at the origin
    br = _prop(b, "bar")
    br.add("bar", (-16.5, -2.75, -1.6, 16.5, 2.75, 1.6), mat=cream, tag="bar")
    br.add("board", (-6.5, -15.75, -0.9, 6.5, -4.75, 0.9), mat=wood_d, tag="board")
    br.add("hang_l", (-5, -4.75, -0.4, -4, -2.75, 0.4), mat=iron_d, tag="iron")
    br.add("hang_r", (4, -4.75, -0.4, 5, -2.75, 0.4), mat=iron_d, tag="iron")

    # the chest of takings, open and too full
    k = _prop(b, "chest")
    k.add("box", (-10, 0, -7, 10, 10, 7), mat=wood, tag="wood")
    k.add("band_a", (-7.6, 0, -7.4, -5.4, 10.4, 7.4), mat=iron_d, tag="iron")
    k.add("band_b", (5.4, 0, -7.4, 7.6, 10.4, 7.4), mat=iron_d, tag="iron")
    k.add("lock", (-1.5, 5.5, 7, 1.5, 9, 8), mat=gold, tag="goldcap")
    k.add("lid", (-10, 10, -7, 10, 12.6, 7), mat=wood_d, tag="wood", rot=("x", -45, (0, 10, -7)))
    k.add("gold_a", (-8.6, 10, -5.4, 8.6, 12.4, 5.6), mat=gold, tag="heap")
    k.add("gold_b", (-5.5, 12.4, -3.2, 5.5, 14.4, 3.6), mat=gold, tag="heap")
    k.add("gold_c", (-2.4, 14.4, -1.2, 2.6, 15.8, 1.8), mat=gold_l, tag="heap")

    @b.paint
    def _gold(P):
        if P.tag == "heap":
            if P.face.dir in ("up", "down"):
                cell = (np.floor(P.x / 2.6) + np.floor(P.z / 2.6)) % 2 == 0
                P.set(cell, gold_d)
                P.set(noise(P, 5, 1.0) < 0.12, gold_l)
            else:
                P.set(np.floor(P.y * 1.6) % 2 == 0, gold_d)
                P.set(noise(P, 7, 1.0) < 0.1, gold_l)
        if P.tag == "toll":
            if P.face.dir in ("south", "north"):
                P.set(noise(P, 15, 1.0) < 0.1, gold_l)
                P.set(noise(P, 17, 2.0) < 0.14, gold_d)
            else:
                P.set(np.floor(P.z * 2.0 + P.x + P.y) % 2 == 0, gold_d)
        if P.tag == "tollboss":
            P.set(noise(P, 19, 1.0) < 0.2, gold)
        if P.tag == "bar" and P.face.dir not in ("west", "east"):
            P.set(np.floor((P.x + P.y * 0.6) / 4.0) % 2 == 0, red)
        if P.tag == "wood":
            P.set(noise(P, 9, 1.0) < 0.16, wood_d)
            P.set(np.floor(P.x + 0.5) % 5 == 0, wood_d)
        if P.tag == "chain":
            P.set(noise(P, 11, 1.0) < 0.18, iron_d)
    speckle(b, gold_d, 0.1, 13, tags=("goldcap", "coin_edge"))
    edge(b, gold_d, ("goldcap",), rows=1, where="bottom")
    edge(b, iron, ("iron",), rows=1, where="top")
    # the coin's faces: a dark rim and the tusk
    for name, d in (("disc_x", "south"), ("disc_x", "north"), ("disc_y", "south"), ("disc_y", "north")):
        f = c.get(name).face(d)
        for u in range(f.w):
            for v in range(f.h):
                rim = u in (0, f.w - 1) or v in (0, f.h - 1)
                if rim:
                    f.px(u, v, hx("#8a5c12"))
    f = c.get("disc_x").face("south")
    for (u, v) in ((5, 2), (5, 3), (6, 4), (6, 5), (7, 6), (8, 6), (9, 5), (9, 4), (9, 3), (8, 2)):
        f.px(u, v, hx("#8a5c12"))
    f = c.get("disc_x").face("north")
    for (u, v) in ((4, 2), (5, 2), (6, 2), (7, 2), (8, 2), (9, 2), (6, 3), (7, 3), (6, 4), (7, 4), (6, 5), (7, 5), (6, 6), (7, 6)):
        f.px(u, v, hx("#8a5c12"))
    # the big coin: a struck rim on every arm of its eight sides and the tusk on its boss
    for i in range(4):
        for d in ("south", "north"):
            f = tl.get("face%d" % i).face(d)
            for u in range(f.w):
                for v in range(f.h):
                    if i == 2:
                        rim, groove = v in (0, f.h - 1), v in (2, f.h - 3)
                    else:
                        rim, groove = u in (0, f.w - 1), u in (2, f.w - 3)
                    if rim:
                        f.px(u, v, hx("#8a5c12"))
                    elif groove:
                        f.px(u, v, hx("#b7801f"))
    for part_, tusk in (("boss_s", ((3, 2), (3, 3), (3, 4), (4, 5), (4, 6), (5, 7), (6, 8), (7, 8), (8, 7), (8, 6), (8, 5),
                                    (8, 4), (8, 3), (7, 2))),
                        ("boss_n", ((2, 2), (3, 2), (4, 2), (5, 2), (6, 2), (7, 2), (8, 2), (9, 2), (5, 3), (6, 3), (5, 4),
                                    (6, 4), (5, 5), (6, 5), (5, 6), (6, 6), (5, 7), (6, 7), (5, 8), (6, 8)))):
        f = tl.get(part_).face("south" if part_ == "boss_s" else "north")
        for u in range(f.w):
            for v in range(f.h):
                if u in (0, f.w - 1) or v in (0, f.h - 1):
                    f.px(u, v, hx("#b7801f"))
        for (u, v) in tusk:
            if u < f.w and v < f.h:
                f.px(u, v, hx("#8a5c12"))
    bd = br.get("board").face("south")
    for (u, v) in ((5, 3), (6, 2), (7, 2), (8, 3), (9, 4), (9, 5), (9, 6), (8, 7), (7, 8), (6, 8), (5, 7), (4, 6), (4, 5), (4, 4)):
        bd.px(u, v, hx("#f0c040"))
    for (u, v) in ((6, 4), (7, 4), (6, 5), (7, 5), (6, 6), (7, 6)):
        bd.px(u, v, hx("#b7801f"))
    return b


# ================================================================================================ Skuldugery
def skull():
    """Charred wood, bronze and what still burns in it: his arrows, the pyre he stands up out of, a bone, and
    what is left of him at the end: an ash mound and his Sun Guard badge."""
    b = _set("skull")
    char, ash, ember, hot, bronze, bronze_d, cloth, soot, wood, string = ramps(
        b, "#4a4039", "#857567", "#ff7a1c", "#ffd98a", "#9a6a34", "#5e3f22", "#5a1d1a", "#191514", "#553620", "#d8cfc0")

    # the ash arrow, flying along +z: a charred shaft, a barbed bronze head that glows at its point, burnt vanes
    a = _prop(b, "arrow")
    a.add("shaft", (-0.6, -0.6, -15, 0.6, 0.6, 13), mat=wood, tag="shaft")
    a.add("head_flat", (-1.7, -0.5, 13, 1.7, 0.5, 17.5), mat=bronze, tag="plate")
    a.add("head_up", (-0.5, -1.7, 13, 0.5, 1.7, 17.5), mat=bronze, tag="plate")
    a.add("head_b", (-1.0, -1.0, 17.5, 1.0, 1.0, 20.5), mat=bronze, tag="plate")
    a.add("point", (-0.45, -0.45, 20.5, 0.45, 0.45, 23), mat=hot, tag="lit")
    a.add("barb_l", (-2.9, -0.4, 11.5, -1.7, 0.4, 15), mat=bronze_d, tag="plate")
    a.add("barb_r", (1.7, -0.4, 11.5, 2.9, 0.4, 15), mat=bronze_d, tag="plate")
    a.add("bind", (-1.0, -1.0, 9.5, 1.0, 1.0, 11.5), mat=ember, tag="lit")
    a.add("vane_flat", (-2.6, -0.25, -16.5, 2.6, 0.25, -9.5), mat=cloth, tag="vane")
    a.add("vane_up", (-0.25, -2.6, -16.5, 0.25, 2.6, -9.5), mat=cloth, tag="vane")
    a.add("nock", (-0.8, -0.8, -17.5, 0.8, 0.8, -16), mat=bronze_d, tag="plate")

    # the pyre: charred logs laid crosswise, burning from inside
    p = _prop(b, "pyre")
    for i, (x0, y0, z0, x1, y1, z1) in enumerate(((-15, 0, -11, 15, 5, -6), (-15, 0, 6, 15, 5, 11),
                                                 (-11, 5, -15, -6, 10, 15), (6, 5, -15, 11, 10, 15),
                                                 (-12, 10, -8, 12, 14.5, -3.5), (-12, 10, 3.5, 12, 14.5, 8))):
        p.add("log%d" % i, (x0, y0, z0, x1, y1, z1), mat=char, tag="log")
    p.add("heart", (-6, 0.5, -6, 6, 9.5, 6), mat=ember, tag="lit")
    p.add("ash", (-13, 0, -13, 13, 0.6, 13), mat=ash, tag="ashbed", faces=("up",))

    # one log of that pyre on its own (the rite lays it log by log before it burns); it lies along x
    lg = _prop(b, "log")
    lg.add("log", (-15, 0, -2.5, 15, 5, 2.5), mat=char, tag="log")

    # a bone of his, upright
    bn = _prop(b, "bone")
    bn.add("shaft", (-1, 2, -1, 1, 15, 1), mat=ash, tag="bone")
    bn.add("knob_a", (-2.1, 0, -1.3, 2.1, 2.8, 1.3), mat=ash, tag="bone")
    bn.add("knob_b", (-2.1, 14.2, -1.3, 2.1, 17, 1.3), mat=ash, tag="bone")

    # what is left of him: a mound of ash, still warm inside
    m = _prop(b, "ash")
    for i, (w, y0, y1) in enumerate(((13, 0, 2.2), (10, 2.2, 4.2), (6.5, 4.2, 6), (3, 6, 7.2))):
        m.add("heap%d" % i, (-w, y0, -w * 0.9, w, y1, w * 0.9), mat=ash, tag="ashbed")

    # the badge of the Sun Guard he wore: a bronze sun lying face up, eight rays round a boss that still glows
    g = _prop(b, "badge")
    g.add("disc", (-3.6, 0, -3.6, 3.6, 1, 3.6), mat=bronze, tag="plate")
    g.add("disc_d", (-3.6, 0, -3.6, 3.6, 1, 3.6), mat=bronze, tag="plate", rot=("y", 45, (0, 0, 0)))
    g.add("ray_ns", (-0.8, 0.1, -6.4, 0.8, 0.8, 6.4), mat=bronze_d, tag="plate")
    g.add("ray_ew", (-6.4, 0.1, -0.8, 6.4, 0.8, 0.8), mat=bronze_d, tag="plate")
    g.add("ray_a", (-0.7, 0.1, -5.6, 0.7, 0.8, 5.6), mat=bronze_d, tag="plate", rot=("y", 45, (0, 0, 0)))
    g.add("ray_b", (-5.6, 0.1, -0.7, 5.6, 0.8, 0.7), mat=bronze_d, tag="plate", rot=("y", 45, (0, 0, 0)))
    g.add("boss", (-1.7, 1, -1.7, 1.7, 1.9, 1.7), mat=hot, tag="lit")

    @b.paint
    def _burn(P):
        if P.tag == "log":
            P.set(noise(P, 3, 2.0) < 0.3, soot)
            crack = noise(P, 5, 1.0) > 0.85
            P.set(crack, ember)
            P.set(crack & (noise(P, 7, 1.0) > 0.6), hot)
        if P.tag == "shaft":
            P.set(noise(P, 9, 1.0) < 0.3, soot)
            P.set(noise(P, 11, 1.0) > 0.9, ember)
        if P.tag == "vane":
            P.set(noise(P, 13, 1.0) < 0.3, soot)
            P.set((P.z < -15.2) & (noise(P, 15, 1.0) > 0.5), ember)
        if P.tag == "ashbed":
            P.set(noise(P, 17, 1.0) < 0.3, char)
            P.set(noise(P, 19, 1.0) > 0.93, ember)
        if P.tag == "bone":
            P.set(noise(P, 21, 2.0) < 0.3, char)
    speckle(b, bronze_d, 0.2, 23, tags=("plate",), cell=2.0, base=bronze)
    glow(b, ("lit",), 0.3)
    return b


# ================================================================================================ Pathwarden
def warden():
    """Gate iron and his two lights: each of his blades as it stands driven into the ground, a bar of the verdict
    cage and the seal stone of the gate."""
    b = _set("warden")
    iron, iron_d, iron_l, steel, azure, azure_l, crimson, crimson_l, cloth, white = ramps(
        b, "#8a909b", "#5c616d", "#b9c0cc", "#30333c", "#3f9df2", "#bfe6ff", "#d62a38", "#ffc0b8", "#343846", "#e6e9f0")

    # a blade of his, the point at the origin and the hilt up: as it stands in the ground, or as it comes down
    for name, tint, light, tag in (("sword_azure", azure, azure_l, "azure"), ("sword_crimson", crimson, crimson_l, "crimson")):
        s = _prop(b, name, bright=True)
        s.add("tip", (-1, 0, -0.9, 1, 3.4, 0.9), mat=light, tag="lit")
        s.add("point", (-2.4, 3.4, -0.9, 2.4, 9, 0.9), mat=tint, tag="lit")
        s.add("blade", (-4, 9, -0.9, 4, 33.5, 0.9), mat=tint, tag="lit")
        s.add("core", (-1.2, 6, -1.3, 1.2, 33.5, 1.3), mat=light, tag="lit")
        s.add("guard", (-8, 33.5, -2.2, 8, 36.5, 2.2), mat=iron_d, tag="plate")
        s.add("gem", (-2, 34, -2.7, 2, 36, 2.7), mat=tint, tag="lit")
        s.add("grip", (-1.6, 36.5, -1.6, 1.6, 43.5, 1.6), mat=steel, tag="mail")
        s.add("pommel", (-2.6, 43.5, -2.6, 2.6, 46.5, 2.6), mat=iron_l, tag="trim")

    # a bar of the cage: gate iron, a spike on top, his azure struck into it
    c = _prop(b, "bar")
    c.add("bar", (-1.6, 0, -1.6, 1.6, 38, 1.6), mat=iron, tag="plate")
    c.add("foot", (-2.6, 0, -2.6, 2.6, 3, 2.6), mat=iron_d, tag="plate")
    c.add("collar", (-2.4, 33, -2.4, 2.4, 36, 2.4), mat=iron_l, tag="trim")
    c.add("spike_a", (-1.1, 38, -1.1, 1.1, 42, 1.1), mat=iron_l, tag="trim")
    c.add("spike_b", (-0.5, 42, -0.5, 0.5, 45.5, 0.5), mat=white, tag="trim")
    c.add("rune_a", (-0.6, 10, 1.6, 0.6, 16, 1.9), mat=azure, tag="lit")
    c.add("rune_b", (-0.6, 20, 1.6, 0.6, 26, 1.9), mat=azure, tag="lit")
    c.add("rune_c", (-0.6, 10, -1.9, 0.6, 16, -1.6), mat=crimson, tag="lit")
    c.add("rune_d", (-0.6, 20, -1.9, 0.6, 26, -1.6), mat=crimson, tag="lit")

    # the lintel bar of the cage, lying along x
    l_ = _prop(b, "lintel")
    l_.add("bar", (-23, -1.6, -1.6, 23, 1.6, 1.6), mat=iron_d, tag="plate")
    l_.add("boss_a", (-23.4, -2.4, -2.4, -19, 2.4, 2.4), mat=iron_l, tag="trim")
    l_.add("boss_b", (19, -2.4, -2.4, 23.4, 2.4, 2.4), mat=iron_l, tag="trim")
    l_.add("boss_c", (-2.4, -2.2, -2.2, 2.4, 2.2, 2.2), mat=iron_l, tag="trim")

    # a slab of the old gate: what he breaks out of and what falls when he does
    g = _prop(b, "slab")
    g.add("stone", (-11, 0, -3, 11, 30, 3), mat=iron, tag="plate")
    g.add("ridge_l", (-12, 0, -3.6, -9, 31, 3.6), mat=iron_d, tag="plate")
    g.add("ridge_r", (9, 0, -3.6, 12, 31, 3.6), mat=iron_d, tag="plate")
    g.add("lintel", (-12.5, 30, -4, 12.5, 34, 4), mat=iron_l, tag="trim")
    g.add("eye_a", (-6, 19, 3, -2.5, 22.5, 3.5), mat=azure, tag="lit")
    g.add("eye_c", (2.5, 19, 3, 6, 22.5, 3.5), mat=crimson, tag="lit")
    for i, x in enumerate((-6.5, -2.2, 2.2, 6.5)):
        g.add("grille%d" % i, (x - 0.7, 3, 3, x + 0.7, 15, 3.6), mat=steel, tag="mail")

    speckle(b, iron_d, 0.22, 3, tags=("plate",), cell=5.0, base=iron)
    speckle(b, steel, 0.01, 5, tags=("plate", "trim"))
    speckle(b, iron_d, 0.45, 7, tags=("mail",), cell=1.0)
    edge(b, iron_l, ("plate",), rows=1, where="top")
    glow(b, ("lit",), 0.22)
    return b


# ================================================================================================ the grappling hook
def hook():
    """Vex's hook: a grapnel of dark steel with three flukes, brass at the collar, the aether cell that pulls it
    lit in its shank, and a length of its line."""
    b = _set("hook")
    steel, steel_d, steel_l, brass, brass_d, cyan, cyan_l, rope, rope_d = ramps(
        b, "#5a6272", "#353b48", "#c5ccd8", "#c08a3c", "#7d5524", "#5ad2e6", "#d6f8ff", "#3c7f8f", "#235462")

    # the head, flying along +z
    h = _prop(b, "head")
    h.add("shank", (-0.9, -0.9, -7, 0.9, 0.9, 6), mat=steel, tag="steel")
    h.add("point", (-0.5, -0.5, 6, 0.5, 0.5, 9), mat=steel_l, tag="edge")
    h.add("collar", (-1.5, -1.5, -3.5, 1.5, 1.5, -1), mat=brass, tag="brass")
    h.add("cell", (-1.2, -1.2, 0.5, 1.2, 1.2, 3.2), mat=cyan, tag="lit")
    h.add("eye_a", (-1.7, -0.6, -9.5, -0.8, 0.6, -7), mat=brass_d, tag="brass")
    h.add("eye_b", (0.8, -0.6, -9.5, 1.7, 0.6, -7), mat=brass_d, tag="brass")
    h.add("eye_c", (-1.7, -0.6, -10.4, 1.7, 0.6, -9.5), mat=brass_d, tag="brass")
    for i, (ax, sign) in enumerate((("y", 1), ("x", 1), ("x", -1))):
        # a fluke: out from the shank near the point, then back along it, ending in a sharp tine
        if ax == "y":
            h.add("f%da" % i, (-0.7, 0.9, 3.4, 0.7, 5.2, 5.2), mat=steel, tag="steel")
            h.add("f%db" % i, (-0.7, 3.9, -1.2, 0.7, 5.2, 3.4), mat=steel_d, tag="steel")
            h.add("f%dc" % i, (-0.45, 4.2, -3.6, 0.45, 5.0, -1.2), mat=steel_l, tag="edge")
        else:
            x0, x1 = (0.9, 5.2) if sign > 0 else (-5.2, -0.9)
            xa, xb = (3.9, 5.2) if sign > 0 else (-5.2, -3.9)
            xc, xd = (4.2, 5.0) if sign > 0 else (-5.0, -4.2)
            h.add("f%da" % i, (x0, -2.3, 3.4, x1, -0.9, 5.2), mat=steel, tag="steel")
            h.add("f%db" % i, (xa, -2.3, -1.2, xb, -0.9, 3.4), mat=steel_d, tag="steel")
            h.add("f%dc" % i, (xc, -2.0, -3.6, xd, -1.2, -1.2), mat=steel_l, tag="edge")

    # a block of its line along +z: two strands wound round each other, a lit thread in them
    l_ = _prop(b, "line", bright=True)
    l_.add("strand", (-0.55, -0.55, 0, 0.55, 0.55, 32), mat=rope, tag="rope")

    # the hook in the hand: the head on a short haft, the line coiled under it (built upright like a weapon)
    it = _prop(b, "item")
    it.add("haft", (-1.1, -9, -1.1, 1.1, 8, 1.1), mat=steel_d, tag="steel")
    it.add("grip", (-1.4, -6.5, -1.4, 1.4, 1.5, 1.4), mat=brass_d, tag="grip")
    it.add("pommel", (-1.8, -10.5, -1.8, 1.8, -9, 1.8), mat=brass, tag="brass")
    it.add("collar", (-1.9, 8, -1.9, 1.9, 10.5, 1.9), mat=brass, tag="brass")
    it.add("cell", (-1.5, 10.5, -1.5, 1.5, 13.5, 1.5), mat=cyan, tag="lit")
    it.add("shank", (-0.9, 13.5, -0.9, 0.9, 20, 0.9), mat=steel, tag="steel")
    it.add("point", (-0.5, 20, -0.5, 0.5, 23, 0.5), mat=steel_l, tag="edge")
    for i, (x0, x1, xa, xb, xc, xd) in enumerate(((0.9, 5.6, 4.3, 5.6, 4.6, 5.4), (-5.6, -0.9, -5.6, -4.3, -5.4, -4.6))):
        it.add("f%da" % i, (x0, 16.4, -0.7, x1, 18.2, 0.7), mat=steel, tag="steel")
        it.add("f%db" % i, (xa, 12.4, -0.7, xb, 16.4, 0.7), mat=steel_d, tag="steel")
        it.add("f%dc" % i, (xc, 10.2, -0.45, xd, 12.4, 0.45), mat=steel_l, tag="edge")
    it.add("f2a", (-0.7, 16.4, 0.9, 0.7, 18.2, 4.6), mat=steel, tag="steel")
    it.add("f2b", (-0.7, 12.4, 3.3, 0.7, 16.4, 4.6), mat=steel_d, tag="steel")
    it.add("f2c", (-0.45, 10.2, 3.6, 0.45, 12.4, 4.4), mat=steel_l, tag="edge")
    for i, y0 in enumerate((2.2, 4.0, 5.8)):
        it.add("coil%d" % i, (-2.2, y0, -2.2, 2.2, y0 + 1.5, 2.2), mat=rope, tag="coil")

    @b.paint
    def _line(P):
        if P.tag == "rope":
            twist = np.floor((P.z + (P.x + P.y) * 1.5) / 2.0) % 2 == 0
            P.set(twist, rope_d)
            P.set((np.floor(P.z + P.x - P.y) % 8) == 0, cyan_l)
        if P.tag == "coil" and P.face.dir not in ("up", "down"):
            P.set(np.floor(P.x + P.z + P.y * 2) % 3 == 0, rope_d)
        if P.tag == "grip" and P.face.dir not in ("up", "down"):
            P.set(np.floor(P.y) % 2 == 0, brass)
    speckle(b, steel_d, 0.12, 3, tags=("steel",), cell=2.0, base=steel)
    speckle(b, steel_l, 0.03, 5, tags=("steel",))
    edge(b, brass_d, ("brass",), rows=1, where="bottom")
    glow(b, ("lit", "edge"), 0.25)
    return b


def all_sets():
    return [lurker(), nugget(), troll(), skull(), warden(), hook()]


# ------------------------------------------------------------------------------------------------ export
def _bounds(part):
    lo = np.array([1e9] * 3)
    hi = -lo
    for c in part.cuboids:
        m = c.local()
        for corner in forge.corners(c):
            v = (m @ np.array([corner[0], corner[1], corner[2], 1.0]))[:3]
            lo = np.minimum(lo, v)
            hi = np.maximum(hi, v)
    return lo, hi


def write():
    codes = {}
    if os.path.exists(CODES):
        with open(CODES, encoding="utf-8") as f:
            codes = json.load(f)

    def code_for(key):
        if key not in codes:
            codes[key] = max(list(codes.values()) + [FIRST_CODE - 1]) + 1
        return codes[key]

    catalog = {"version": 1, "material": MATERIAL.upper(), "props": {}}
    rows = []
    seen = set()
    os.makedirs(TEXTURES, exist_ok=True)
    r = petexport._r
    for body in all_sets():
        forge.shade(body)
        atlas, size = forge.pack(body)
        ref = REF + body.id
        Image.fromarray(atlas, "RGBA").save(os.path.join(TEXTURES, body.id + ".png"), optimize=True)
        folder = os.path.join(MODELS, body.id)
        os.makedirs(folder, exist_ok=True)
        ppb = float(body.ppb)
        for part in body.parts:
            model, shift = petexport.model_json(body, part, size, ref)
            if body.id == "hook" and part.name == "item":
                import weapons
                lo, hi = _bounds(part)
                model["gui_light"] = "front"
                model["display"] = weapons.display(hi[1] - lo[1], (-shift[0], -shift[1], -shift[2]), 0.95)
            with open(os.path.join(folder, part.name + ".json"), "w", encoding="utf-8", newline="\n") as f:
                json.dump(model, f, separators=(",", ":"))
            seen.add((body.id, part.name + ".json"))
            key = "%s/%s" % (body.id, part.name)
            code = code_for(key)
            rows.append([code, "%s/%s" % (ref, part.name)])
            lo, hi = _bounds(part)
            entry = {"cmd": code, "s": r(16.0 / ppb),
                     "lo": [r(v / ppb) for v in lo], "hi": [r(v / ppb) for v in hi]}
            if any(abs(v) > 1e-9 for v in shift):
                entry["o"] = [r(shift[0] / ppb), r(shift[1] / ppb), r(shift[2] / ppb)]
            if part.bright:
                entry["bright"] = True
            catalog["props"][key] = entry
        print("%-8s %2d props, atlas %4d" % (body.id, len(body.parts), size))
    with open(CODES, "w", encoding="utf-8", newline="\n") as f:
        json.dump(codes, f, indent=1, sort_keys=True)
        f.write("\n")
    with open(CATALOG, "w", encoding="utf-8", newline="\n") as f:
        json.dump(catalog, f, separators=(",", ":"))
        f.write("\n")
    with open(bossforge.ICONS, encoding="utf-8") as f:
        registry = json.load(f)
    # the bodies own the rows of item/boss on this material, the props the rows of item/prop
    kept = [row for row in registry.get(MATERIAL, []) if not row[1].startswith(REF)]
    registry[MATERIAL] = sorted(kept + rows)
    registry[HOOK_MATERIAL] = sorted([row for row in registry.get(HOOK_MATERIAL, []) if row[0] != HOOK_CODE]
                                     + [[HOOK_CODE, REF + "hook/item"]])
    with open(bossforge.ICONS, "w", encoding="utf-8", newline="\n") as f:
        json.dump(registry, f, indent=2, sort_keys=True)
        f.write("\n")
    for sid in os.listdir(MODELS):
        folder = os.path.join(MODELS, sid)
        if not os.path.isdir(folder):
            continue
        for name in os.listdir(folder):
            if (sid, name) not in seen:
                os.remove(os.path.join(folder, name))
        if not os.listdir(folder):
            os.rmdir(folder)


def preview(out, only=()):
    os.makedirs(out, exist_ok=True)
    for body in all_sets():
        if only and body.id not in only:
            continue
        forge.shade(body)
        tiles = []
        for part in body.parts:
            one = Boss(body.id, ppb=body.ppb)
            one.bones, one.ramps = body.bones, body.ramps
            one.parts = [part]
            for (yaw, pitch) in ((-30, 22), (120, 12)):
                tiles.append(render.render(one, yaw=yaw, pitch=pitch, px=6, bg=(40, 44, 56, 255)))
        cols = 6
        tw = max(t.width for t in tiles) + 8
        th = max(t.height for t in tiles) + 8
        rows_ = (len(tiles) + cols - 1) // cols
        sheet = Image.new("RGBA", (cols * tw + 8, rows_ * th + 8), (40, 44, 56, 255))
        for i, t in enumerate(tiles):
            sheet.alpha_composite(t, (8 + (i % cols) * tw, 8 + (i // cols) * th + th - 8 - t.height))
        path = os.path.join(out, "props_%s.png" % body.id)
        sheet.save(path)
        print(path, sheet.size)


if __name__ == "__main__":
    mode = sys.argv[1] if len(sys.argv) > 1 else "preview"
    if mode == "preview":
        preview(sys.argv[2], set(sys.argv[3:]))
    elif mode == "write":
        write()
    else:
        raise SystemExit(__doc__)
