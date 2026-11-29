"""Wave 6: the dragons. Western dragons (DRAGON): ice, fire, nature, forest, mining, poison, dungeon. Eastern
wyrms (WYRM): lightning, water, and Aetherion itself.

They are built a little coarser than the small pets (24 pet pixels to the block instead of 32): the same care per
texel, a third more dragon.
"""
import math

import numpy as np

import kit
from kit import INK, SHINE, WHITE
from kit2 import (patches, bands, tint, everything, mirrored, blink, drake, Drake, wyrm, orbiter, skull_of)
from forge import ramp, hx, hash01

PPB = 24
SCALED = ("chest", "neck0", "neck1", "head", "leg_fl", "leg_fr", "leg_bl", "leg_br", "tail0", "tail1", "tail2", "tail3",
          "tail4")


def ramps(b, *cols, noise=0.05):
    return [b.ramp(ramp(c, noise=noise)) for c in cols]


def _scales(b, dark, parts=SCALED, seed=3):
    """Rows of scales: every other texel of every other row a tone darker, broken up so it never looks ruled."""

    @b.paint
    def paint(P):
        if P.name not in parts or P.tag in ("plates", "claw", "horn", "spine", "jaw", "belly", "mane"):
            return
        row = np.mod(np.floor(P.y + P.z * 0.5 + 60), 2) == 0
        col = np.mod(np.floor(P.x + P.z + 60), 2) == 0
        n = hash01(np.floor(P.x + 60), np.floor(P.y + 60), np.floor(P.z + 60), seed)
        P.set(row & col & (n > 0.62), dark)
    return paint


def _membranes(b, finger_mat, tatter=0.0, seed=7):
    """Wing skins: darker finger bones through them, a scalloped trailing edge, the outer skin running to a point."""
    tint(b, finger_mat, lambda P: np.mod(np.abs(P.x) + 0.5, 5.0) < 1.0, tags=("membrane", "membrane2"))
    for name in ("wing_l", "wing_r", "wing_l2", "wing_r2"):
        part = b.get(name)
        cub = part.get("skin")
        right = name.startswith("wing_r")
        outer = name.endswith("2")
        for d in ("up", "down"):
            f = cub.face(d)
            for v in range(f.h):
                # how far this row lies from the trailing edge (the back): "up" has the back at v = 0
                t = v if d == "up" else f.h - 1 - v
                for u in range(f.w):
                    xi = f.w - 1 - u if right else u            # texels out from the wing root
                    scallop = 2.6 * abs(math.sin(math.pi * (xi + 0.5) / 5.0))
                    run = (xi / float(f.w)) * f.h * (0.92 if outer else 0.3)
                    hole = tatter > 0 and hash01(xi * 1.0, t * 1.0, 3.0, seed) < tatter and t < f.h - 2
                    if t < scallop + run or hole:
                        f.clear(u, v)


def _dragon_face(b, iris, pupil=INK, teeth=True, part="head"):
    """Eyes on both flanks of the skull and looking out over the snout, nostrils, a row of teeth, the blink."""

    def face(p, shut):
        skull = p.get("skull")
        for d in ("east", "west"):
            f = skull.face(d)
            u0 = 1 if d == "east" else f.w - 4
            f.rect_fill(u0, 1, u0 + 3, 2, kit.darker(iris, 0.35))
            if shut:
                f.rect_fill(u0, 2, u0 + 3, 3, kit.darker(iris, 0.5))
            else:
                f.rect_fill(u0, 2, u0 + 3, 4, iris)
                f.rect_fill(u0 + 1, 2, u0 + 2, 4, pupil)
                f.px(u0 if d == "east" else u0 + 2, 2, SHINE)
        s = skull.face("south")
        for u0 in (1, s.w - 3):
            s.rect_fill(u0, 0, u0 + 2, 1, kit.darker(iris, 0.35))
            if shut:
                s.rect_fill(u0, 1, u0 + 2, 2, kit.darker(iris, 0.5))
            else:
                s.rect_fill(u0, 1, u0 + 2, 3, iris)
                s.px(u0 + (1 if u0 == 1 else 0), 2, pupil)
        snout = p.get("snout")
        up = snout.face("up")
        up.px(1, up.h - 2, INK)
        up.px(up.w - 2, up.h - 2, INK)
        if teeth:
            for d in ("east", "west"):
                f = snout.face(d)
                for u in range(1, f.w, 2):
                    f.px(u, f.h - 1, WHITE)
            fs = snout.face("south")
            for u in range(0, fs.w, 2):
                fs.px(u, fs.h - 1, WHITE)

    blink(b, face, part)


def _dragon(sid, scales, belly, horn, membrane, iris, dark=None, d=None, noise=0.05, wing_alpha=235, tatter=0.0):
    b = drake(sid, d or Drake(), ppb=PPB)
    s, be, h, m = ramps(b, scales, belly, horn, membrane, noise=noise)
    deep = b.ramp(ramp(dark or kit.darker(hx(scales), 0.72), noise=noise))
    _scales(b, deep)
    _membranes(b, deep, tatter=tatter)
    for name in ("wing_l", "wing_r", "wing_l2", "wing_r2"):
        b.get(name).get("skin").alpha = wing_alpha
    _dragon_face(b, hx(iris))
    return b, (s, be, h, m, deep)


# ------------------------------------------------------------------------------------------------ the seven
def ice_dragon():
    b, (s, be, h, m, deep) = _dragon("ice_dragon", "#8fc8ec", "#eaf7ff", "#f6fcff", "#c4e8ff", "#2f8fe0", wing_alpha=205)
    frost = b.ramp(ramp("#ffffff", noise=0.0))
    patches(b, frost, scale=1.0, cut=0.9, seed=5, parts=SCALED, where=lambda P: P.n[1] > 0.5 if hasattr(P, "n") else everything(P))
    chest = b.get("chest")
    for i, z in enumerate((6.0, 2.0, -2.0, -6.0)):
        chest.add("icicle%d" % i, (-0.5, 5.5, z - 0.5, 0.5, 5.5 + 3.0 + (i % 2) * 1.5, z + 0.5), tag="spine", mat=h)
    head = b.get("head")
    mirrored(head, "frill", (5.5, 0.0, -3.5, 6.5, 4.5, -0.5), tag="horn", mat=h)
    return b


def fire_dragon():
    b, (s, be, h, m, deep) = _dragon("fire_dragon", "#b4302a", "#f2a23a", "#2a2024", "#e8601c", "#ffd24a")
    ember = b.ramp(ramp("#ffb02e", noise=0.0))
    n = lambda P: hash01(np.floor(P.x * 0.5 + 60), np.floor(P.y + 60), np.floor(P.z * 0.5 + 60), 9)
    tint(b, ember, lambda P: (n(P) > 0.9) & (np.mod(np.floor(P.x + P.y + 60), 2) == 0), parts=SCALED)
    tint(b, ember, lambda P: np.mod(np.abs(P.x) + 0.5, 5.0) < 1.0, tags=("membrane", "membrane2"))
    tail = b.get("tailtip")
    tail.add("flame", (-1.5, -1.5, -15.0, 1.5, 1.5, -12.0), tag="flame", mat=ember)
    tail.add("flame2", (-0.5, -0.5, -17.0, 0.5, 2.5, -15.0), tag="flame", mat=ember)
    return b


def nature_dragon():
    b, (s, be, h, m, deep) = _dragon("nature_dragon", "#5fae4a", "#ece4b0", "#8a6a44", "#a6dc6e", "#f2d24a", wing_alpha=215)
    pink = b.ramp(ramp("#f48ab8", noise=0.02))
    yellow = b.ramp(ramp("#ffe06a", noise=0.0))
    chest = b.get("chest")
    for i, (x, z) in enumerate(((-2.5, 6.0), (2.5, 2.5), (-2.0, -2.0), (2.5, -6.0), (0.0, 0.0))):
        chest.add("bloom%d" % i, (x - 1.5, 5.5, z - 1.5, x + 1.5, 6.5, z + 1.5), tag="bloom", mat=pink)
        chest.add("heart%d" % i, (x - 0.5, 6.5, z - 0.5, x + 0.5, 7.2, z + 0.5), tag="bloom", mat=yellow)
    tint(b, pink, lambda P: hash01(np.floor(P.x + 60), 1.0, np.floor(P.z + 60), 4) > 0.94, tags=("membrane", "membrane2"))
    tail = b.get("tailtip")
    tail.add("leaf", (-3.5, -0.5, -15.0, 3.5, 0.5, -10.0), tag="leaf", mat=m)
    return b


def forest_dragon():
    b, (s, be, h, m, deep) = _dragon("forest_dragon", "#4a6a3c", "#6a4e34", "#dcccA4".lower(), "#3f8a4a", "#bff26a",
                                     d=Drake(horn=0))
    moss = b.ramp(ramp("#7fbf4f", noise=0.07))
    cap = b.ramp(ramp("#c8443a", noise=0.02))
    patches(b, moss, scale=2.0, cut=0.74, seed=6, parts=("chest", "neck0", "tail0", "tail1"), where=lambda P: P.y > 12.0)
    head = b.get("head")
    hw, bottom, back, top, front = skull_of(b)
    for side in (1, -1):
        x = side * 3.0
        head.add("beam%d" % side, (x - 0.5, top, back + 1.0, x + 0.5, top + 5.0, back + 2.0), tag="horn", mat=h)
        head.add("tine%d" % side, (x + (0.5 if side > 0 else -2.5), top + 2.0, back + 1.0, x + (2.5 if side > 0 else -0.5),
                                   top + 3.0, back + 2.0), tag="horn", mat=h)
        head.add("tineb%d" % side, (x + (1.5 if side > 0 else -2.5), top + 3.0, back + 1.0, x + (2.5 if side > 0 else -1.5),
                                    top + 5.0, back + 2.0), tag="horn", mat=h)
        head.add("tinec%d" % side, (x - 0.5, top + 3.5, back + 2.0, x + 0.5, top + 4.5, back + 4.0), tag="horn", mat=h)
    chest = b.get("chest")
    for i, (x, z) in enumerate(((-3.0, 4.0), (3.0, -3.0))):
        chest.add("stem%d" % i, (x - 0.5, 5.5, z - 0.5, x + 0.5, 7.0, z + 0.5), tag="stem", mat=be)
        c = chest.add("cap%d" % i, (x - 1.5, 7.0, z - 1.5, x + 1.5, 8.5, z + 1.5), tag="cap", mat=cap)
        c.face("up").px(0, 0, WHITE)
        c.face("up").px(2, 1, WHITE)
    return b


def mining_dragon():
    b, (s, be, h, m, deep) = _dragon("mining_dragon", "#7c818a", "#aaa69c", "#3a3d44", "#5c616c", "#5fe0e0", noise=0.07)
    gold = b.ramp(ramp("#f2c84a", noise=0.0))
    gem = b.ramp(ramp("#5fe0e0", noise=0.0))
    n = lambda P, sd: hash01(np.floor(P.x * 0.5 + 60), np.floor(P.y * 0.5 + 60), np.floor(P.z * 0.5 + 60), sd)
    tint(b, gold, lambda P: n(P, 4) > 0.93, parts=SCALED)
    tint(b, gem, lambda P: n(P, 11) > 0.95, parts=SCALED)
    chest = b.get("chest")
    for i, (x, z, hgt) in enumerate(((-2.0, 5.0, 3.0), (2.0, 1.0, 4.0), (-1.5, -4.0, 2.5))):
        chest.add("crystal%d" % i, (x - 1.0, 5.5, z - 1.0, x + 1.0, 5.5 + hgt, z + 1.0), tag="crystal", mat=gem)
    tail = b.get("tailtip")
    tail.add("lantern", (-1.5, -4.5, -13.0, 1.5, -1.5, -10.0), tag="lantern", mat=gold)
    tail.add("lanterncap", (-1.0, -1.5, -12.5, 1.0, -0.5, -10.5), tag="lantern", mat=h)
    return b


def poison_dragon():
    b, (s, be, h, m, deep) = _dragon("poison_dragon", "#6a3f8a", "#b8e04a", "#2a1f30", "#8fd03a", "#d8ff4a", wing_alpha=200)
    slime = b.ramp(ramp("#b8ff3a", noise=0.0))
    n = lambda P: hash01(np.floor(P.x + 60), np.floor(P.y * 0.34 + 60), np.floor(P.z + 60), 8)
    tint(b, slime, lambda P: (n(P) > 0.88) & (P.y < 12.0), parts=SCALED)
    head = b.get("head")
    hw, bottom, back, top, front = skull_of(b)
    for i, x in enumerate((-2.5, 0.0, 2.5)):
        head.add("quill%d" % i, (x - 0.5, top, back + 0.5, x + 0.5, top + 3.0 + (i % 2), back + 1.5), tag="horn", mat=h)
    chest = b.get("chest")
    mirrored(chest, "sac", (6.0, -2.0, 3.0, 7.5, 1.5, 7.0), tag="sac", mat=be)
    return b


def dungeon_dragon():
    b, (s, be, h, m, deep) = _dragon("dungeon_dragon", "#2c2c33", "#d8d2c0", "#efe8d8", "#5a2a6a", "#ff3a2e",
                                     dark="#18181d", tatter=0.1)
    bone = h
    head = b.get("head")
    hw, bottom, back, top, front = skull_of(b)
    head.add("mask", (-hw - 0.4, top - 2.5, back + 3.0, hw + 0.4, top + 0.6, front + 0.4), tag="mask", mat=bone)
    chest = b.get("chest")
    for i, z in enumerate((6.0, 2.5, -1.0, -4.5)):
        mirrored(chest, "rib%d" % i, (6.0, -4.0, z - 0.75, 6.6, 4.5, z + 0.75), tag="rib", mat=bone)
    mirrored(chest, "chain", (2.0, 5.5, 7.0, 3.0, 6.5, 9.0), tag="chain", mat=deep)
    return b


# ------------------------------------------------------------------------------------------------ wyrms
def _wyrm_face(b, iris):
    _dragon_face(b, iris, teeth=True)


def _wyrm(sid, scales, belly, horn, mane, iris, segs=9, seg=(7, 7, 8), head=(11, 9, 11), noise=0.05, mane_alpha=255,
          stripes=None):
    b = wyrm(sid, head=head, snout=(7, 5, 8), segs=segs, seg=seg, ppb=PPB)
    s, be, h, m = ramps(b, scales, belly, horn, mane, noise=noise)
    deep = b.ramp(ramp(kit.darker(hx(scales), 0.72), noise=noise))
    names = ("head",) + tuple("seg%d" % i for i in range(segs))
    _scales(b, deep, parts=names)
    if stripes is not None:
        bands(b, stripes, "z", period=6.0, width=1.5, parts=names, where=lambda P: P.y > 0.0)
    hw, bottom, back, top, front = skull_of(b)
    head_p = b.get("head")
    for side in (1, -1):
        x = side * 2.5
        head_p.add("horn%d" % side, (x - 0.5, top, back + 0.5, x + 0.5, top + 2.0, back + 4.5), tag="horn", mat=h,
                   rot=("x", -22.5, (x, top, back + 4.5)))
        head_p.add("hornb%d" % side, (x - 0.5, top + 2.5, back - 3.5, x + 0.5, top + 3.5, back + 1.0), tag="horn", mat=h)
        head_p.add("prong%d" % side, (x - 0.5, top + 3.5, back - 1.5, x + 0.5, top + 5.5, back - 0.5), tag="horn", mat=h)
        # whiskers trail back from the snout
        sx = side * 3.0
        head_p.add("whisker%d" % side, (sx + (0 if side > 0 else -6.0), -2.0, front + 3.0, sx + (6.0 if side > 0 else 0), -1.0,
                                        front + 4.0), tag="mane", mat=m)
        head_p.add("whiskerb%d" % side, (sx + (5.0 if side > 0 else -6.0), -2.0, front - 3.0, sx + (6.0 if side > 0 else -5.0),
                                         -1.0, front + 3.0), tag="mane", mat=m)
    head_p.add("crest", (-1.0, top, back + 4.5, 1.0, top + 2.5, front - 0.5), tag="mane", mat=m)
    for i in range(segs):
        p = b.get("seg%d" % i)
        for c in p.cuboids:
            if c.tag == "mane":
                c.alpha = mane_alpha
    for c in b.get("tailfan").cuboids:
        c.alpha = mane_alpha
    _wyrm_face(b, hx(iris))
    return b, (s, be, h, m, deep)


def lightning_dragon():
    b, (s, be, h, m, deep) = _wyrm("lightning_dragon", "#f2d23a", "#fff7d4", "#f0a428", "#5fc8ff", "#5fc8ff")
    bolt = b.ramp(ramp("#ffffff", noise=0.0))
    names = tuple("seg%d" % i for i in range(9))
    # a jagged white line down each flank
    tint(b, bolt, lambda P: (np.abs(P.y + np.where(np.mod(np.floor(P.z + 60), 4) < 2, 1.0, -1.0) * 0.8) < 0.6)
         & (np.abs(P.x) > 2.0), parts=names)
    for name in names:
        b.get(name).bright = False
    return b


def water_dragon():
    b, (s, be, h, m, deep) = _wyrm("water_dragon", "#2f9aa8", "#c4f0f2", "#f1f6fa", "#5fe0d0", "#fff0a0", mane_alpha=205)
    foam = b.ramp(ramp("#e8fbff", noise=0.0))
    names = tuple("seg%d" % i for i in range(9))
    tint(b, foam, lambda P: (np.mod(np.floor(P.z + 60 + np.floor(P.y)), 5) == 0) & (P.y > 0.5) & (P.y < 2.5), parts=names)
    # side fins on two of the segments
    for i in (2, 5):
        p = b.get("seg%d" % i)
        mirrored(p, "sidefin", (3.0, -0.5, -3.0, 7.0, 0.5, 2.0), tag="mane", mat=m, alpha=205)
    return b


def aetherion():
    b, (s, be, h, m, deep) = _wyrm("aetherion", "#f1ecff", "#ffe9a8", "#f2c84a", "#b46bff", "#b46bff", segs=11,
                                   seg=(8, 8, 8), head=(12, 10, 12), noise=0.035)
    cyan = b.ramp(ramp("#6fe8ff", noise=0.02))
    violet = b.ramp(ramp("#c9a2ff", noise=0.02))
    star = b.ramp(ramp("#fff6c8", noise=0.0))
    names = tuple("seg%d" % i for i in range(11))
    # the body runs from white through violet into cyan towards the tail, sprinkled with stars
    tint(b, violet, lambda P: (P.z < -22.0) & (np.mod(np.floor(P.x + P.y + P.z + 90), 2) == 0), parts=names)
    tint(b, violet, lambda P: P.z < -38.0, parts=names)
    tint(b, cyan, lambda P: (P.z < -52.0) & (np.mod(np.floor(P.x + P.y + P.z + 90), 2) == 0), parts=names)
    tint(b, cyan, lambda P: P.z < -66.0, parts=names)
    tint(b, star, lambda P: hash01(np.floor(P.x + 60), np.floor(P.y + 60), np.floor(P.z + 60), 13) > 0.955, parts=names + ("head",))
    tint(b, cyan, lambda P: P.z < -40.0, tags=("mane",))
    orbiter(b, 6, 9.0, y=7.0, size=(2, 2, 2), tag="halo", mat=h, parent=b.roles["head"], name="halo")
    head_p = b.get("head")
    hw, bottom, back, top, front = skull_of(b)
    head_p.add("gem", (-1.0, top - 2.0, front - 0.5, 1.0, top, front + 0.6), tag="gem", mat=m)
    return b


def all_bodies():
    return [ice_dragon(), fire_dragon(), nature_dragon(), forest_dragon(), mining_dragon(), poison_dragon(),
            dungeon_dragon(), lightning_dragon(), water_dragon(), aetherion()]
