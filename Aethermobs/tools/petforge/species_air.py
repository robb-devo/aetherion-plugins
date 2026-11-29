"""Wave 4: what flies and floats. Fairies (FLUTTER): allay, bloom fairy. Birds and bats (FLAP / SOAR): bat, pigeon,
parrot, hawk. Spirits (DRIFT): moss sprite, forest spirit, lush oracle, snowflake, sand wraith. Floaters (HAUNT):
blaze, ghast, wither."""
import math

import numpy as np

import kit
from kit import INK, SHINE, WHITE, bird, eyes, closed_eyes, cut_round
from kit2 import (std_face, add_ears, patches, bands, tint, everything, mirrored, skull_of, blink, floater, orbiter)
from forge import ramp, hx, hash01


def ramps(b, *cols, noise=0.04):
    return [b.ramp(ramp(c, noise=noise)) for c in cols]


def back_wings(b, w, h, y, z, mat, four=False, alpha=170, rim=None, vein=None, lean=22.5):
    """Upright wings on the back (fairies): thin planes that spread sideways and beat about the body's long axis."""
    body = b.roles["body"]
    bones = []
    sets = [("wing_l", "wing_r", w, h, y, 0)]
    if four:
        sets.append(("wing_l2", "wing_r2", w * 0.7, h * 0.65, y - h * 0.45, 1))
    for ln, rn, ww, hh, yy, tier in sets:
        for side, name in ((1, ln), (-1, rn)):
            bone = b.bone(name, body, (side * 1.0, yy, z))
            p = b.part(name, bone, tier=tier, view=0.7)
            x0, x1 = (0, ww) if side > 0 else (-ww, 0)
            c = p.add("wing", (x0, -hh * 0.25, -0.02, x1, hh * 0.75, 0.0), tag="wing", mat=mat, alpha=alpha,
                      faces=("south", "north"), rot=("z", lean * side * (1 if tier == 0 else -1), (0, 0, 0)))
            for d in ("south", "north"):
                f = c.face(d)
                cut_round(f)
                if rim is not None or vein is not None:
                    for v in range(f.h):
                        for u in range(f.w):
                            if f.locked[v, u]:
                                continue
                            edge = ((u + 0.5 - f.w / 2.0) / (f.w / 2.0)) ** 2 + ((v + 0.5 - f.h / 2.0) / (f.h / 2.0)) ** 2 > 0.6
                            if edge and rim is not None:
                                f.px(u, v, rim, min(255, alpha + 60))
                            elif vein is not None and (u + v) % 4 == 0:
                                f.px(u, v, vein, min(255, alpha + 40))
            bones.append(bone)
    b.roles["wings"] = [bones[0], bones[1]] + bones[2:]
    return bones


# ------------------------------------------------------------------------------------------------ allay
def allay():
    b = floater("allay", "FLUTTER", body=(5, 6, 4), head=(8, 7, 7), wisps=1, wisp=(3, 2))
    blue, light, dark = ramps(b, "#3fc8f0", "#bff2ff", "#1f8ac0", noise=0.03)
    wing = b.ramp(ramp("#d8f6ff", noise=0.0, contrast=0.4))
    tint(b, light, lambda P: (P.z > 0) & (abs(P.x) < 1.6), parts=("torso",))
    tint(b, dark, everything, tags=("wisp",))
    torso = b.get("torso")
    mirrored(torso, "arm", (2.5, -2.0, -1.0, 4.5, 1.5, 1.0), tag="arm", mat=blue)
    back_wings(b, 11, 9, 0.5, -2.2, wing, alpha=190, rim=hx("#8fdcff"), lean=0)
    std_face(b, eye=(2, 3), eye_v=2, inset=1, iris=hx("#1a5fb0"), nose_wh=None, blush=True)
    return b


# ------------------------------------------------------------------------------------------------ bloom fairy
def bloom_fairy():
    b = floater("bloom_fairy", "FLUTTER", body=(4, 5, 3), head=(6, 6, 6), wisps=0)
    skin, dress, dark = ramps(b, "#f6d9c2", "#f07fb0", "#b84a82", noise=0.02)
    hair = b.ramp(ramp("#ffd86a", noise=0.04))
    leaf = b.ramp(ramp("#6fbf4f", noise=0.03))
    wing = b.ramp(ramp("#ffe6f4", noise=0.0, contrast=0.4))
    tint(b, dress, everything, parts=("torso",))
    torso = b.get("torso")
    for i, (x0, x1, y0) in enumerate(((-3.0, 3.0, -4.5), (-3.5, 3.5, -5.5))):
        torso.add("petal%d" % i, (x0, y0, x0 * 0.8, x1, y0 + 1.5, x1 * 0.8), tag="petal", mat=dress if i == 0 else dark)
    mirrored(torso, "leg", (0.5, -8.0, -0.5, 1.5, -5.5, 0.5), tag="leg", mat=skin)
    mirrored(torso, "arm", (2.0, -1.5, -0.5, 3.0, 2.0, 0.5), tag="arm", mat=skin)
    hw, bottom, back, top, front = skull_of(b)
    head = b.get("head")
    head.add("hair", (-hw - 0.5, top - 2.5, back - 0.5, hw + 0.5, top + 0.5, front - 1.0), tag="hair", mat=hair)
    head.add("hairback", (-hw - 0.5, bottom - 1.0, back - 0.5, hw + 0.5, top - 2.5, back + 1.5), tag="hair", mat=hair)
    head.add("bloom", (-1.5, top + 0.5, -0.5, 1.5, top + 1.5, 2.5), tag="bloom", mat=dress)
    head.add("bud", (-0.5, top + 1.5, 0.5, 0.5, top + 2.5, 1.5), tag="bud", mat=hair)
    mirrored(head, "leaf", (1.5, top + 0.5, 0.5, 3.0, top + 1.0, 1.5), tag="leaf", mat=leaf)
    back_wings(b, 8, 9, 0.5, -1.7, wing, four=True, alpha=170, rim=hx("#ff9fd0"), vein=hx("#ffc4e4"))
    std_face(b, eye=(2, 2), eye_v=3, inset=0, iris=None, nose_wh=None, blush=True)
    return b


# ------------------------------------------------------------------------------------------------ bat
def bat():
    b = bird("bat", "FLAP", 5, 6, 5, (7, 6, 6), 11, 8, two_segment=True, tail_l=0)
    fur, light, dark = ramps(b, "#4f3d49", "#8a6f7a", "#2c2029", noise=0.05)
    skinw = b.ramp(ramp("#6a5360", noise=0.03))
    pink = b.ramp(ramp("#d98a96", noise=0))
    tint(b, light, lambda P: (P.z > 1.0) & (abs(P.x) < 1.6) & (P.y < 1.5), parts=("torso",))
    tint(b, skinw, everything, tags=("wing", "wingtip"))
    tint(b, dark, lambda P: np.mod(np.floor(abs(P.x) + 0.5), 4) == 0, tags=("wing", "wingtip"))
    add_ears(b, "pointy", w=3, h=4, mat=fur, inner=pink, lean=22.5)
    torso = b.get("torso")
    mirrored(torso, "foot", (0.5, -4.5, -0.5, 1.5, -3.0, 0.5), tag="foot", mat=dark)

    def fangs(p, shut):
        f = p.get("skull").face("south")
        f.px(2, 5, WHITE)
        f.px(4, 5, WHITE)
        f.px(3, 4, hx("#1c1218"))

    std_face(b, eye=(2, 2), eye_v=2, inset=1, iris=None, nose_wh=None, extra=fangs)
    return b


# ------------------------------------------------------------------------------------------------ birds
def _beak(b, colour, w=2.0, h=2.0, l=2.0, hook=False, y=-0.5):
    hw, bottom, back, top, front = skull_of(b)
    head = b.get("head")
    head.add("beak", (-w / 2.0, y, front, w / 2.0, y + h, front + l), tag="beak", mat=colour)
    if hook:
        head.add("hook", (-w / 2.0 + 0.5, y - 1.0, front + l - 1.0, w / 2.0 - 0.5, y, front + l), tag="beak", mat=colour)


def _feet(b, colour, y):
    torso = b.get("torso")
    mirrored(torso, "foot", (1.0, y - 1.5, 0.0, 2.5, y, 2.5), tag="foot", mat=colour)


def pigeon():
    b = bird("pigeon", "FLAP", 7, 7, 9, (6, 6, 6), 9, 7, two_segment=True, tail_l=4)
    grey, light, dark = ramps(b, "#9aa3ad", "#d6dbe0", "#56606c", noise=0.04)
    neck = b.ramp(ramp("#4fa07a", noise=0.05))
    violet = b.ramp(ramp("#8a6fb0", noise=0.05))
    beak = b.ramp(ramp("#d8cfc0", noise=0))
    foot = b.ramp(ramp("#e07f8a", noise=0))
    tint(b, light, lambda P: (P.y < -1.0) & (P.z > -2.0), parts=("torso",))
    tint(b, neck, lambda P: P.z > 3.0, parts=("torso",))
    tint(b, violet, lambda P: (P.z > 3.0) & (P.y < 0.5), parts=("torso",))
    bands(b, dark, "z", period=4.0, width=1.0, tags=("wing", "wingtip"), parts=(), phase=1.0)
    tint(b, dark, lambda P: P.z < -7.5, tags=("tail",))
    tint(b, grey, lambda P: P.z >= -7.5, tags=("tail", "wingtip"))
    _beak(b, beak, 2.0, 1.5, 2.0)
    _feet(b, foot, -3.5)
    std_face(b, eye=(2, 2), eye_v=1, inset=0, iris=None, nose_wh=None,
             extra=lambda p, shut: None if shut else [p.get("skull").face("south").px(u, 2, hx("#f08a3a")) for u in (1, 4)])
    return b


def parrot():
    b = bird("parrot", "FLAP", 6, 8, 7, (7, 7, 7), 9, 7, two_segment=True, tail_l=7)
    red, yellow, blue = ramps(b, "#e23a34", "#f8d23a", "#2f6fd8", noise=0.04)
    green = b.ramp(ramp("#3fae4a", noise=0.04))
    beak = b.ramp(ramp("#f1e6cf", noise=0))
    dark = b.ramp(ramp("#2c2a30", noise=0))
    tint(b, red, everything, tags=("wing", "tail"))
    tint(b, yellow, lambda P: (abs(P.x) > 5.5) & (abs(P.x) < 8.0), tags=("wing", "wingtip"))
    tint(b, green, lambda P: (abs(P.x) >= 8.0) & (abs(P.x) < 10.0), tags=("wing", "wingtip"))
    tint(b, blue, lambda P: abs(P.x) >= 10.0, tags=("wing", "wingtip"))
    tint(b, blue, lambda P: P.z < -7.5, tags=("tail",))
    _beak(b, beak, 3.0, 3.0, 2.0, hook=True, y=-1.0)
    _feet(b, dark, -4.0)

    def patch(p, shut):
        f = p.get("skull").face("south")
        for u0 in (0, f.w - 3):
            f.rect_fill(u0, 1, u0 + 3, 4, hx("#fbf6ea"))
            if shut:
                f.rect_fill(u0 + 1, 3, u0 + 3 - (1 if u0 else 0), 4, INK)
            else:
                f.rect_fill(u0 + (1 if u0 == 0 else 0), 2, u0 + (3 if u0 == 0 else 2), 4, INK)
                f.px(u0 + (1 if u0 == 0 else 1), 2, SHINE)

    blink(b, patch)
    return b


def hawk():
    b = bird("hawk", "SOAR", 8, 8, 11, (7, 7, 7), 18, 9, two_segment=True, tail_l=6)
    brown, cream, dark = ramps(b, "#8a5c38", "#f1e2c4", "#3f2a1c", noise=0.045)
    beak = b.ramp(ramp("#f2c23a", noise=0))
    tint(b, cream, lambda P: (P.y < 0.5) & (P.z > -3.0), parts=("torso",))
    tint(b, brown, lambda P: (P.y < 0.5) & (P.z > -3.0) & (np.mod(np.floor(P.y + 20), 2) == 0)
         & (np.mod(np.floor(P.x + P.z + 40), 2) == 0), parts=("torso",))
    bands(b, dark, "z", period=3.0, width=1.0, tags=("wing", "wingtip", "tail"), parts=())
    tint(b, dark, lambda P: abs(P.x) > 17.5, tags=("wingtip",))
    tint(b, cream, lambda P: P.y < 5.0, tags=("skull",))
    _beak(b, beak, 2.0, 2.5, 2.5, hook=True, y=-0.5)
    _feet(b, beak, -4.0)

    def brow(p, shut):
        f = p.get("skull").face("south")
        for u0 in (0, f.w - 3):
            f.rect_fill(u0, 1, u0 + 3, 2, hx("#3f2a1c"))
            if shut:
                f.rect_fill(u0, 3, u0 + 3, 4, hx("#5a3a22"))
            else:
                f.rect_fill(u0, 2, u0 + 3, 4, hx("#f2c23a"))
                f.rect_fill(u0 + 1, 2, u0 + 2, 4, INK)

    blink(b, brow)
    return b


# ------------------------------------------------------------------------------------------------ spirits
def moss_sprite():
    b = floater("moss_sprite", "DRIFT", body=(9, 8, 9), head=None, wisps=3, wisp=(2, 3), arms=(3, 2))
    moss, light, dark = ramps(b, "#5f9a3f", "#9fd06a", "#3a6a2c", noise=0.08)
    leaf = b.ramp(ramp("#8fd95a", noise=0.03))
    patches(b, light, scale=2.0, cut=0.7, seed=3, parts=("torso",))
    patches(b, dark, scale=1.0, cut=0.86, seed=8, parts=("torso",))
    tint(b, dark, everything, tags=("wisp",))
    torso = b.get("torso")
    torso.add("stem", (-0.5, 4.0, -0.5, 0.5, 6.5, 0.5), tag="leaf", mat=leaf)
    torso.add("leaf_a", (0.5, 5.5, -0.5, 3.5, 6.5, 0.5), tag="leaf", mat=leaf)
    torso.add("leaf_b", (-2.5, 6.0, -0.5, -0.5, 7.0, 0.5), tag="leaf", mat=leaf)
    orbiter(b, 3, 9.0, y=[2.0, -1.0, 0.5], size=(2, 1, 3), tag="mote", mat=leaf, bright=False)

    def face(p, shut):
        f = p.get("skull").face("south")
        if shut:
            closed_eyes(f, 4, 1, 2, happy=True, colour=hx("#1f3a18"))
        else:
            eyes(f, 3, 1, 2, 3, iris=hx("#f2d24a"))
        f.px(4, 6, hx("#1f3a18"))

    blink(b, face, part="torso")
    return b


def forest_spirit():
    b = floater("forest_spirit", "DRIFT", body=(7, 9, 5), head=(9, 9, 7), wisps=3, wisp=(2, 5), arms=(5, 2))
    leafc, bark, dark = ramps(b, "#3f8a4a", "#7a5a3c", "#2a5a34", noise=0.07)
    mask = b.ramp(ramp("#f3ecd8", noise=0.02))
    glow = b.ramp(ramp("#bff26a", noise=0.0))
    patches(b, dark, scale=2.0, cut=0.7, seed=5, parts=("torso", "wisp0", "wisp1", "wisp2"))
    tint(b, bark, everything, parts=("arm_l", "arm_r"))
    tint(b, bark, everything, tags=("skull",))
    hw, bottom, back, top, front = skull_of(b)
    head = b.get("head")
    head.add("mask", (-3.5, 1.0, front, 3.5, 8.0, front + 0.8), tag="mask", mat=mask)
    for side in (1, -1):
        x = side * 3.0
        head.add("twig%d" % side, (x - 0.5, top, -0.5, x + 0.5, top + 4.0, 0.5), tag="twig", mat=bark)
        head.add("twigb%d" % side, (x + (0.5 if side > 0 else -2.5), top + 2.0, -0.5, x + (2.5 if side > 0 else -0.5), top + 3.0, 0.5),
                 tag="twig", mat=bark)
        head.add("bud%d" % side, (x - 1.0, top + 4.0, -1.0, x + 1.0, top + 5.5, 1.0), tag="bud", mat=leafc)
    orbiter(b, 4, 10.0, y=[4.0, -2.0, 6.0, 0.0], size=(1, 1, 1), tag="mote", mat=glow)

    def face(p, shut):
        f = p.get("mask").face("south")
        for u0 in (1, f.w - 3):
            if shut:
                f.rect_fill(u0, 3, u0 + 2, 4, hx("#3a2a1c"))
            else:
                f.rect_fill(u0, 2, u0 + 2, 5, hx("#1c2a14"))
                f.px(u0 + (1 if u0 == 1 else 0), 3, hx("#bff26a"))
        f.px(3, 5, hx("#c8443a"))
        f.px(1, 1, hx("#c8443a"))
        f.px(f.w - 2, 1, hx("#c8443a"))

    blink(b, face)
    return b


def lush_oracle():
    b = floater("lush_oracle", "DRIFT", body=(8, 10, 6), head=(9, 8, 8), wisps=4, wisp=(2, 5), arms=(6, 2))
    robe, light, dark = ramps(b, "#2f8f8a", "#7fd6c8", "#1f5f6a", noise=0.05)
    pink = b.ramp(ramp("#f07fb8", noise=0.03))
    skin = b.ramp(ramp("#e9f6e0", noise=0.02))
    gold = b.ramp(ramp("#f2c84a", noise=0.0))
    patches(b, pink, scale=1.0, cut=0.9, seed=4, parts=("torso",))
    tint(b, gold, lambda P: (abs(P.x) < 0.6) & (P.z > 2.0), parts=("torso",))
    tint(b, skin, everything, tags=("skull",))
    tint(b, light, everything, tags=("wisp",))
    hw, bottom, back, top, front = skull_of(b)
    head = b.get("head")
    head.add("hood", (-hw - 0.5, top - 3.0, back - 0.5, hw + 0.5, top + 1.0, front - 1.5), tag="hood", mat=robe)
    head.add("hoodback", (-hw - 0.5, bottom, back - 0.5, hw + 0.5, top - 3.0, back + 2.0), tag="hood", mat=robe)
    head.add("gem", (-1.0, top - 3.5, front, 1.0, top - 1.5, front + 0.8), tag="gem", mat=pink)
    for i, x in enumerate((-3.0, 0.0, 3.0)):
        head.add("flower%d" % i, (x - 1.0, top + 1.0, -1.0, x + 1.0, top + 2.5, 1.0), tag="flower", mat=pink)
    orbiter(b, 6, 11.0, y=3.0, size=(2, 1, 2), tag="mote", mat=pink)

    def face(p, shut):
        f = p.get("skull").face("south")
        for u0 in (1, f.w - 3):
            if shut:
                f.rect_fill(u0, 5, u0 + 2, 6, hx("#1f5f6a"))
            else:
                f.rect_fill(u0, 4, u0 + 2, 6, hx("#123c44"))
                f.px(u0 + (0 if u0 == 1 else 1), 4, hx("#7ff0e0"))
        f.px(4, 7, hx("#b88aa0"))

    blink(b, face)
    return b


def snowflake():
    b = floater("snowflake", "DRIFT", body=(6, 6, 4), head=None, wisps=0)
    ice, light, dark = ramps(b, "#bfe8ff", "#f4fbff", "#6fb8e8", noise=0.03)
    torso = b.get("torso")
    for i, (dx, dy) in enumerate(((1, 0), (-1, 0), (0, 1), (0, -1))):
        if dx:
            torso.add("arm%d" % i, (min(3.0 * dx, 9.0 * dx), -1.0, -1.0, max(3.0 * dx, 9.0 * dx), 1.0, 1.0), tag="spike", mat=light)
            torso.add("barb%d" % i, (min(6.0 * dx, 7.0 * dx), -2.5, -0.5, max(6.0 * dx, 7.0 * dx), 2.5, 0.5), tag="spike", mat=ice)
        else:
            torso.add("arm%d" % i, (-1.0, min(3.0 * dy, 9.0 * dy), -1.0, 1.0, max(3.0 * dy, 9.0 * dy), 1.0), tag="spike", mat=light)
            torso.add("barb%d" % i, (-2.5, min(6.0 * dy, 7.0 * dy), -0.5, 2.5, max(6.0 * dy, 7.0 * dy), 0.5), tag="spike", mat=ice)
    for i, (sx, sy) in enumerate(((1, 1), (-1, 1), (1, -1), (-1, -1))):
        torso.add("diag%d" % i, (min(2.5 * sx, 5.5 * sx), min(2.5 * sy, 5.5 * sy), -0.5, max(2.5 * sx, 5.5 * sx),
                                 max(2.5 * sy, 5.5 * sy), 0.5), tag="spike", mat=dark)
    orbiter(b, 4, 12.0, y=[3.0, -3.0, 1.0, -1.0], size=(1, 2, 1), tag="mote", mat=light)

    def face(p, shut):
        f = p.get("skull").face("south")
        if shut:
            closed_eyes(f, 3, 0, 2, colour=hx("#2f6fa8"))
        else:
            eyes(f, 2, 0, 2, 2)
        f.px(2, 4, hx("#2f6fa8"))
        f.px(3, 4, hx("#2f6fa8"))

    blink(b, face, part="torso")
    return b


def sand_wraith():
    b = floater("sand_wraith", "DRIFT", body=(8, 9, 6), head=(9, 8, 8), wisps=4, wisp=(2, 5), arms=(7, 2), wisp_alpha=200)
    sand, light, dark = ramps(b, "#d9b872", "#f0dca8", "#8a6a3c", noise=0.07)
    shade = b.ramp(ramp("#2a1f18", noise=0.0))
    bone = b.ramp(ramp("#efe6cf", noise=0.02))
    patches(b, dark, scale=1.0, cut=0.85, seed=7, parts=("torso", "head"))
    tint(b, light, lambda P: P.y < -6.0)
    tint(b, bone, lambda P: P.y < -5.5, parts=("arm_l", "arm_r"))
    torso = b.get("torso")
    torso.add("cloak", (-5.0, -6.5, -3.5, 5.0, -4.5, 3.5), tag="cloak", mat=sand)
    hw, bottom, back, top, front = skull_of(b)
    head = b.get("head")
    head.add("cowl", (-hw - 0.5, top - 1.0, back - 0.5, hw + 0.5, top + 1.5, front + 0.5), tag="cowl", mat=sand)
    head.add("peak", (-2.0, top + 1.5, back - 0.5, 2.0, top + 3.0, 1.5), tag="cowl", mat=sand)
    orbiter(b, 5, 10.0, y=[-3.0, 2.0, -5.0, 0.0, 4.0], size=(1, 1, 1), tag="mote", mat=light, bright=False)

    def face(p, shut):
        f = p.get("skull").face("south")
        f.rect_fill(1, 1, f.w - 1, f.h - 1, hx("#221812"))
        for u0 in (2, f.w - 4):
            if shut:
                f.rect_fill(u0, 4, u0 + 2, 5, hx("#a8641c"))
            else:
                f.rect_fill(u0, 3, u0 + 2, 5, hx("#ffb02e"))
                f.px(u0 + (0 if u0 == 2 else 1), 3, hx("#fff0a8"))

    blink(b, face)
    return b


# ------------------------------------------------------------------------------------------------ floaters
def blaze():
    b = floater("blaze", "HAUNT", body=(8, 8, 8), head=None, wisps=0)
    gold, light, dark = ramps(b, "#f2b82e", "#ffe680", "#a8541c", noise=0.06)
    rod = b.ramp(ramp("#f0a428", noise=0.05))
    patches(b, dark, scale=2.0, cut=0.78, seed=4, parts=("torso",))
    patches(b, light, scale=1.0, cut=0.88, seed=9, parts=("torso",))
    orbiter(b, 4, 7.0, y=1.0, size=(2, 7, 2), tag="rod", mat=rod, name="rod_a")
    orbiter(b, 4, 5.0, y=-7.0, size=(2, 6, 2), tag="rod", mat=rod, name="rod_b")
    orbiter(b, 4, 6.5, y=-14.0, size=(2, 5, 2), tag="rod", mat=rod, name="rod_c")

    def face(p, shut):
        f = p.get("skull").face("south")
        k = hx("#3a1a0c")
        for u0 in (1, f.w - 3):
            if shut:
                f.rect_fill(u0, 3, u0 + 2, 4, k)
            else:
                f.rect_fill(u0, 2, u0 + 2, 4, k)
                f.px(u0 + (1 if u0 == 1 else 0), 3, hx("#ff6a2a"))
        f.rect_fill(3, 5, 5, 6, k)

    blink(b, face, part="torso")
    b.top = 4 + 9
    return b


def ghast():
    b = floater("ghast", "HAUNT", body=(14, 14, 14), head=None, wisps=9, wisp=(2, 8), wisp_spread=5.0)
    white, light, dark = ramps(b, "#f1f1f4", "#ffffff", "#c2c2cc", noise=0.03)
    patches(b, dark, scale=2.0, cut=0.86, seed=6, parts=("torso",))
    tint(b, dark, lambda P: P.y < -14.0, tags=("wisp",))

    def face(p, shut):
        # "shut" is the blink look; for a ghast the blink is the moment it opens its eyes and cries
        f = p.get("skull").face("south")
        k = hx("#6a6a78")
        if shut:
            for u0 in (2, f.w - 5):
                f.rect_fill(u0, 4, u0 + 3, 7, hx("#b01a1a"))
                f.px(u0 + 1, 5, hx("#ff6a5a"))
            f.rect_fill(5, 9, 9, 12, hx("#8a1414"))
        else:
            for u0 in (2, f.w - 5):
                f.rect_fill(u0, 5, u0 + 3, 6, k)
                f.px(u0 + 1, 6, k)
                f.px(u0 + 1, 7, hx("#bfe0ff"))
            f.rect_fill(6, 10, 8, 11, k)

    blink(b, face, part="torso")
    b.top = 7 + 9
    return b


def wither():
    b = floater("wither", "HAUNT", body=(10, 4, 4), head=(8, 8, 8), wisps=0)
    dark, grey, deep = ramps(b, "#2e2e33", "#55555e", "#1a1a1f", noise=0.06)
    glow = hx("#e8f6ff")
    torso = b.get("torso")
    torso.add("spine", (-1.5, -12.0, -1.5, 1.5, -2.0, 1.5), tag="spine")
    for i, y in enumerate((-4.5, -7.5, -10.5)):
        torso.add("rib%d" % i, (-4.5 + i * 0.5, y, -1.0, 4.5 - i * 0.5, y + 1.5, 1.0), tag="rib", mat=grey)
    body = b.roles["body"]
    tail = b.bone("tail", body, (0, -12.0, 0))
    tp = b.part("tail", tail, tier=1)
    tp.add("tail", (-1.0, -5.0, -1.0, 1.0, 0.5, 1.0), tag="spine")
    tp.add("tailtip", (-0.5, -7.5, -0.5, 0.5, -5.0, 0.5), tag="spine")
    b.roles["tail"] = [tail]
    sides = []
    for side, name in ((1, "ear_l"), (-1, "ear_r")):
        bone = b.bone(name, body, (side * 6.0, 2.0, 0.0))
        p = b.part(name, bone)
        p.add("skull", (-3.0, 0.0, -3.0, 3.0, 6.0, 3.0), tag="skull")
        sides.append(bone)
    b.roles["ears"] = sides
    patches(b, grey, scale=2.0, cut=0.82, seed=5, parts=("head", "ear_l", "ear_r", "torso"))

    def paint(f, shut, big):
        v = 3 if big else 2
        w = 2 if big else 1
        for u0 in (1, f.w - 1 - w):
            if shut:
                f.rect_fill(u0, v + 1, u0 + w, v + 2, hx("#8fa0b0"))
            else:
                f.rect_fill(u0, v, u0 + w, v + 2, glow)
        f.rect_fill(2 if big else 1, v + 3, f.w - (2 if big else 1), v + 4, glow if not shut else hx("#8fa0b0"))

    def face(p, shut):
        paint(p.get("skull").face("south"), shut, True)

    blink(b, face)
    for name in ("ear_l", "ear_r"):
        paint(b.get(name).get("skull").face("south"), False, False)
    b.top = 2 + 8 + 9
    return b


def all_bodies():
    return [allay(), bloom_fairy(), bat(), pigeon(), parrot(), hawk(), moss_sprite(), forest_spirit(), lush_oracle(),
            snowflake(), sand_wraith(), blaze(), ghast(), wither()]
