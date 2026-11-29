"""Wave 3: everything else that walks, hops or crawls. Upright walkers (STRIDE): zombie, skeleton, their dungeon
kin, witch, swamp hag, hacker. Brutes (LUMBER): iron golem, yeti. And the odd ones: the sack of potatoes (HOP),
the slime minion (BOUNCE), the cave spider (SCUTTLE), turtle and armadillo (CRAWL), the mudling (SLITHER),
shroomling and mycelord (WADDLE)."""
import numpy as np

import kit
from kit import INK, SHINE, WHITE, eyes, closed_eyes
from kit2 import (std_face, add_ears, patches, bands, tint, everything, mirrored, skull_of, blink, biped, blob,
                  spider, shelled, slug, shroom)
from forge import Body, ramp, hx, hash01

ARMS = ("arm_l", "arm_r")
LEGS2 = ("leg_l", "leg_r")


def ramps(b, *cols, noise=0.04):
    return [b.ramp(ramp(c, noise=noise)) for c in cols]


def up_only(P):
    return everything(P) if P.face.dir == "up" else ~everything(P)


# ------------------------------------------------------------------------------------------------ zombies
def _zombie(sid, skin_c, shirt_c, trouser_c, dungeon):
    b = biped(sid, "STRIDE", torso=(8, 10, 5), head=(9, 9, 8), arm=(9, 3), leg=(8, 3), arm_rest=(78, 0, 0))
    skin, shirt, trousers = ramps(b, skin_c, shirt_c, trouser_c)
    dark = b.ramp(ramp("#26262c", noise=0.02))
    by = 8 + 5.0
    tint(b, shirt, everything, parts=("torso",))
    tint(b, shirt, lambda P: P.z < 4.2, parts=ARMS)
    # the shirt is torn at the hem: skin shows through
    tint(b, skin, lambda P: (P.y < by - 3.0) & (hash01(np.floor(P.x + 30), np.floor(P.y + 30), np.floor(P.z + 30), 5) > 0.55),
         parts=("torso",))
    tint(b, dark, lambda P: P.y < 1.3, parts=LEGS2)
    hw, bottom, back, top, front = skull_of(b)
    head = b.get("head")
    if dungeon:
        iron = b.ramp(ramp("#8d939b", noise=0.05))
        rust = b.ramp(ramp("#8a5a3c", noise=0.06))
        head.add("helmet", (-hw - 0.5, top - 3.0, back - 0.5, hw + 0.5, top + 1.0, front + 0.5), tag="helmet", mat=iron)
        head.add("guard", (-0.5, top - 6.0, front, 0.5, top - 3.0, front + 0.6), tag="helmet", mat=iron)
        torso = b.get("torso")
        mirrored(torso, "pad", (3.0, 3.5, -3.0, 5.5, 5.8, 3.0), tag="pad", mat=iron)
        patches(b, rust, scale=1.0, cut=0.78, seed=3, tags=("helmet", "pad"), parts=())

    def face(p, shut):
        f = p.get("skull").face("south")
        k = hx("#14181a")
        v = 4 if dungeon else 3
        for u0 in (1, f.w - 3):
            if shut:
                f.rect_fill(u0, v + 1, u0 + 2, v + 2, k)
            else:
                f.rect_fill(u0, v, u0 + 2, v + 2, k)
                if dungeon:
                    f.px(u0 + (1 if u0 == 1 else 0), v + 1, hx("#ff4a3a"))
        f.rect_fill(4, v + 2, 5, v + 3, kit.darker(hx(skin_c), 0.7))
        f.rect_fill(3, v + 4, 6, v + 5, kit.darker(hx(skin_c), 0.45))

    blink(b, face)
    return b


def zombie():
    return _zombie("zombie", "#5f9f4e", "#2f9aa3", "#48489c", False)


def dungeon_zombie():
    return _zombie("dungeon_zombie", "#6f8a66", "#5a4638", "#3a3a48", True)


# ------------------------------------------------------------------------------------------------ skeletons
def _skeleton(sid, bone_c, dungeon):
    b = biped(sid, "STRIDE", torso=(8, 10, 3), head=(9, 9, 8), arm=(9, 2), leg=(8, 2))
    bone, light, dark = ramps(b, bone_c, "#f6f3e8", "#26262e", noise=0.03)
    tint(b, bone, everything, parts=LEGS2)
    by = 8 + 5.0
    bands(b, dark, "y", period=2.0, width=1.0, parts=("torso",), where=lambda P: (abs(P.x) > 0.7) & (P.y > by - 3.6))
    tint(b, dark, lambda P: (abs(P.x) > 1.6) & (P.y < by - 3.6) & (P.y > by - 4.6), parts=("torso",))
    hw, bottom, back, top, front = skull_of(b)
    head = b.get("head")
    if dungeon:
        iron = b.ramp(ramp("#6f757d", noise=0.05))
        head.add("helmet", (-hw - 0.5, top - 2.5, back - 0.5, hw + 0.5, top + 1.0, front + 0.5), tag="helmet", mat=iron)
        head.add("crest", (-0.5, top + 1.0, back, 0.5, top + 2.5, front), tag="helmet", mat=iron)
        torso = b.get("torso")
        mirrored(torso, "pad", (3.0, 3.5, -2.0, 5.2, 5.6, 2.0), tag="pad", mat=iron)

    def face(p, shut):
        f = p.get("skull").face("south")
        k = hx("#17171d")
        for u0 in (1, f.w - 4):
            if shut:
                f.rect_fill(u0, 4, u0 + 3, 5, k)
            else:
                f.rect_fill(u0, 3, u0 + 3, 6, k)
                if dungeon:
                    f.px(u0 + 1, 4, hx("#ff4a3a"))
        f.px(4, 6, k)
        for u in range(1, f.w - 1):
            f.px(u, 8, k if u % 2 else hx("#f6f3e8"))
        f.rect_fill(1, 7, f.w - 1, 8, hx("#cfcabb"))

    blink(b, face)
    return b


def skeleton():
    return _skeleton("skeleton", "#dedac9", False)


def dungeon_skeleton():
    return _skeleton("dungeon_skeleton", "#a9a493", True)


# ------------------------------------------------------------------------------------------------ witches
def _witch(sid, skin_c, robe_c, hat_c, band_c, hag):
    b = biped(sid, "STRIDE", torso=(8, 10, 6), head=(8, 8, 8), arm=(8, 3), leg=(7, 3), snout=(2, 2, 2))
    skin, robe, dark = ramps(b, skin_c, robe_c, "#2a2330")
    hat = b.ramp(ramp(hat_c, noise=0.03))
    band = b.ramp(ramp(band_c, noise=0.02))
    by = 7 + 5.0
    tint(b, robe, everything, parts=("torso",))
    tint(b, robe, lambda P: P.y > by - 2.0, parts=ARMS)
    torso = b.get("torso")
    torso.add("skirt", (-5.0, -11.5, -3.5, 5.0, -5.0, 3.5), tag="skirt", mat=robe)
    torso.add("hem", (-5.5, -11.5, -4.0, 5.5, -10.0, 4.0), tag="hem", mat=robe)
    if hag:
        moss = b.ramp(ramp("#5f8f3a", noise=0.07))
        patches(b, moss, scale=2.0, cut=0.74, seed=4, parts=("torso",), tags=("skirt", "hem", "cone"))
    hw, bottom, back, top, front = skull_of(b)
    head = b.get("head")
    head.add("brim", (-6.5, top - 0.5, -6.5, 6.5, top + 0.5, 6.5), tag="brim", mat=hat)
    head.add("cone0", (-3.5, top + 0.5, -3.5, 3.5, top + 3.0, 3.5), tag="cone", mat=hat)
    head.add("cone1", (-2.5, top + 3.0, -3.0, 2.5, top + 5.5, 2.0), tag="cone", mat=hat)
    head.add("cone2", (-1.5, top + 5.5, -3.0, 1.5, top + 7.5, 0.5), tag="cone", mat=hat)
    head.add("cone3", (-0.5, top + 6.5, -4.5, 0.5, top + 7.5, -3.0), tag="cone", mat=hat)
    head.add("band", (-3.5, top + 0.5, -3.5, 3.5, top + 1.5, 3.5), tag="band", mat=band, inflate=0.15)
    if hag:
        mirrored(head, "hair", (hw - 0.5, 0.5, back + 1.0, hw + 0.5, top - 1.0, back + 5.0), tag="hair", mat=dark)
    else:
        head.get("band").face("south").rect_fill(3, 0, 5, 1, hx("#f0c84a"))

    def face(p, shut):
        f = p.get("skull").face("south")
        k = hx("#1c1622")
        for u0 in (1, f.w - 3):
            if shut:
                f.rect_fill(u0, 4, u0 + 2, 5, k)
            else:
                f.rect_fill(u0, 3, u0 + 2, 5, k)
                f.px(u0 + (0 if u0 == 1 else 1), 3, hx("#b7ff6a") if hag else hx("#d8a8ff"))
            f.rect_fill(u0, 2, u0 + 2, 3, kit.darker(hx(skin_c), 0.55))
        f.rect_fill(3, 7, 5, 8, kit.darker(hx(skin_c), 0.5))
        s = p.get("snout").face("east")
        s.px(0, 1, hx("#5a8a3a") if hag else hx("#a8744a"))

    blink(b, face)
    b.top = by + 5 + 8 + 9 + 6
    return b


def witch():
    return _witch("witch", "#dcbc9c", "#6a3a8a", "#2c2630", "#4fae4a", False)


def swamp_hag():
    return _witch("swamp_hag", "#86b070", "#5a4a3a", "#3d3a2c", "#6fa03a", True)


# ------------------------------------------------------------------------------------------------ hacker
def hacker():
    b = biped("hacker", "STRIDE", torso=(8, 10, 5), head=(9, 9, 8), arm=(9, 3), leg=(8, 3))
    hood, skin, trousers = ramps(b, "#23272e", "#e0b895", "#14171c", noise=0.03)
    green = b.ramp(ramp("#39ff88", noise=0.0))
    by = 8 + 5.0
    tint(b, skin, lambda P: P.y < by - 4.6, parts=ARMS)
    tint(b, green, lambda P: (abs(P.x) < 0.6) & (P.z > 2.0), parts=("torso",))
    hw, bottom, back, top, front = skull_of(b)
    bone_body = b.roles["body"]
    screen = b.bone("screen", bone_body, (0, 3.0, 9.0))
    sp = b.part("screen", screen, tier=1, bright=True, view=0.6)
    plate = sp.add("screen", (-5.0, -3.5, -0.25, 5.0, 3.5, 0.25), tag="screen", mat=trousers, alpha=215)
    for d in ("south", "north"):
        f = plate.face(d)
        for v, row in enumerate(("#.##.###..", "..........", "###.#.....", "..........", "#.####.##.", "..........", "##.#......")):
            for u, ch in enumerate(row):
                if ch == "#":
                    f.px(u, v, hx("#39ff88"), 235)
    b.roles["orbit"] = [screen]

    def face(p, shut):
        f = p.get("skull").face("south")
        f.rect_fill(1, 3, f.w - 1, f.h, hx("#e0b895"))
        f.rect_fill(1, 3, f.w - 1, 4, hx("#b98f70"))
        for u0 in (1, f.w - 4):
            if shut:
                f.rect_fill(u0, 5, u0 + 3, 6, hx("#1f3a2c"))
            else:
                f.rect_fill(u0, 4, u0 + 3, 6, hx("#10261b"))
                f.px(u0, 4, hx("#39ff88"))
                f.px(u0 + 1, 5, hx("#39ff88"))
        f.px(4, 5, hx("#10261b"))
        f.rect_fill(3, 7, 6, 8, hx("#a8705a"))

    blink(b, face)
    return b


# ------------------------------------------------------------------------------------------------ brutes
def iron_golem():
    b = biped("iron_golem", "LUMBER", torso=(14, 12, 8), head=(8, 9, 7), arm=(16, 4), leg=(9, 5), snout=(2, 4, 2))
    iron, light, dark = ramps(b, "#d6d1c7", "#f0ede6", "#a39d92", noise=0.05)
    vine = b.ramp(ramp("#4f8f3a", noise=0.06))
    by = 9 + 6.0
    n = lambda P, s: hash01(np.floor(P.x + 40), np.floor(P.y + 40), np.floor(P.z + 40), s)
    tint(b, dark, lambda P: n(P, 3) < 0.07)
    tint(b, vine, lambda P: (n(P, 9) > 0.8) & (np.mod(np.floor(P.x + P.y + 40), 3) == 0), parts=("torso", "arm_l", "leg_r"))
    tint(b, dark, lambda P: (P.y < by - 3.0) & (P.y > by - 4.2), parts=("torso",))
    tint(b, dark, everything, tags=("snout",))

    def face(p, shut):
        f = p.get("skull").face("south")
        f.rect_fill(1, 2, f.w - 1, 3, hx("#8f897e"))
        for u0 in (1, f.w - 3):
            if shut:
                f.rect_fill(u0, 4, u0 + 2, 5, hx("#6a2a22"))
            else:
                f.rect_fill(u0, 3, u0 + 2, 5, hx("#3a1512"))
                f.px(u0 + (1 if u0 == 1 else 0), 4, hx("#ff5a3a"))
                f.px(u0 + (0 if u0 == 1 else 1), 3, hx("#c8342a"))

    blink(b, face)
    return b


def yeti():
    b = biped("yeti", "LUMBER", torso=(14, 13, 9), head=(10, 8, 8), arm=(15, 5), leg=(7, 5), head_drop=2.0, head_fwd=1.5)
    fur, face_c, dark = ramps(b, "#f1f5f8", "#7f9fb8", "#5d7890", noise=0.045)
    horn = b.ramp(ramp("#4a5a6a", noise=0.02))
    by = 7 + 6.5
    tint(b, fur, lambda P: P.y > 1.6, parts=LEGS2)
    tint(b, face_c, lambda P: P.y < by - 5.5, parts=ARMS)
    torso = b.get("torso")
    torso.add("mane", (-7.5, 4.0, -5.0, 7.5, 7.5, 5.0), tag="mane", inflate=0.3)
    torso.add("belly", (-4.0, -4.5, 4.5, 4.0, 2.0, 5.0), tag="bellyfur", mat=face_c)
    hw, bottom, back, top, front = skull_of(b)
    head = b.get("head")
    mirrored(head, "horn", (hw - 1.5, top - 1.0, back + 2.0, hw + 0.5, top + 1.0, back + 4.0), tag="horn", mat=horn)
    mirrored(head, "horntip", (hw - 0.5, top + 1.0, back + 2.5, hw + 0.5, top + 2.5, back + 3.5), tag="horn", mat=horn)

    def face(p, shut):
        f = p.get("skull").face("south")
        f.rect_fill(2, 2, f.w - 2, f.h - 1, hx("#7f9fb8"))
        f.rect_fill(2, 2, f.w - 2, 3, hx("#5d7890"))
        for u0 in (2, f.w - 4):
            if shut:
                f.rect_fill(u0, 4, u0 + 2, 5, hx("#2b3a4a"))
            else:
                f.rect_fill(u0, 3, u0 + 2, 5, hx("#16202c"))
                f.px(u0 + (0 if u0 == 2 else 1), 3, hx("#bfe8ff"))
        f.rect_fill(4, 5, 6, 6, hx("#2b3a4a"))
        f.rect_fill(3, 6, 7, 7, hx("#2b3a4a"))
        f.px(3, 7, WHITE)
        f.px(6, 7, WHITE)

    blink(b, face)
    return b


# ------------------------------------------------------------------------------------------------ sack of potatoes
def sack_of_potatoes():
    b = Body("sack_of_potatoes", "HOP", 32)
    burlap = b.ramp(ramp("#b8946a", noise=0.09))
    rope = b.ramp(ramp("#e6d3a6", noise=0.03))
    dark = b.ramp(ramp("#7a5c3c", noise=0.05))
    spud = b.ramp(ramp("#c9a25a", noise=0.07))
    bone_body = b.bone("body", None, (0, 5.5, 0))
    b.roles["body"] = bone_body
    t = b.part("torso", bone_body, shadow=True)
    t.add("skull", (-5.0, -5.5, -4.5, 5.0, 4.5, 4.5), tag="sack")
    t.add("base", (-5.5, -5.5, -5.0, 5.5, -3.5, 5.0), tag="sack")
    t.add("patch", (2.0, -2.5, 4.5, 4.5, 0.0, 4.62), tag="patch", mat=dark, faces=("south",))
    bone_head = b.bone("head", bone_body, (0, 4.5, 0))
    b.roles["head"] = bone_head
    h = b.part("head", bone_head)
    h.add("neck", (-3.5, 0.0, -3.0, 3.5, 2.0, 3.0), tag="sack")
    h.add("rope", (-4.0, 0.5, -3.5, 4.0, 1.5, 3.5), tag="rope", mat=rope)
    h.add("spud0", (-2.5, 2.0, -1.5, -0.5, 4.0, 0.5), tag="spud", mat=spud)
    h.add("spud1", (0.0, 2.0, -0.5, 2.5, 4.5, 1.5), tag="spud", mat=spud)
    h.add("spud2", (-1.0, 2.0, 0.5, 1.0, 3.5, 2.5), tag="spud", mat=spud)
    bands(b, dark, "x", period=3.0, width=0.5, parts=("torso",), where=lambda P: np.mod(np.floor(P.y + 40), 3) == 0)

    def face(p, shut):
        f = p.get("skull").face("south")
        if shut:
            closed_eyes(f, 4, 2, 2, happy=False, colour=hx("#4a3424"))
        else:
            eyes(f, 3, 2, 2, 2)
        f.px(4, 6, hx("#4a3424"))
        f.px(5, 6, hx("#4a3424"))
        f.px(3, 5, hx("#4a3424"))
        f.px(6, 5, hx("#4a3424"))

    blink(b, face, part="torso")
    b.body_half = 5.5
    b.middle = 5.5
    b.top = 11 + 5 + 7
    return b


# ------------------------------------------------------------------------------------------------ slime
def slime_minion():
    b = blob("slime_minion", size=12, core=6, alpha=150)
    jelly, core, dark = ramps(b, "#86d95e", "#4fae3a", "#2f7a2a", noise=0.02)

    def face(p, shut):
        f = p.get("skull").face("south")
        k = hx("#1f4a1c")
        for u0 in (2, f.w - 4):
            if shut:
                f.rect_fill(u0, 5, u0 + 2, 6, k)
            else:
                f.rect_fill(u0, 4, u0 + 2, 6, k)
                f.px(u0 + (0 if u0 == 2 else 1), 4, SHINE)
        f.px(5, 7, k)
        f.px(6, 7, k)

    blink(b, face, part="torso")
    return b


# ------------------------------------------------------------------------------------------------ spider
def cave_spider():
    b = spider("cave_spider", abdomen=(10, 7, 10), head=(7, 5, 6), leg_len=9)
    body, light, dark = ramps(b, "#1f4f52", "#4f9a9a", "#12292c", noise=0.05)
    bands(b, light, "z", period=3.0, width=1.0, tags=("abdomen",), parts=(), where=lambda P: abs(P.x) < 3.0)
    f = b.get("head").get("skull").face("south")
    red = hx("#ff3a2e")
    f.rect_fill(1, 1, 3, 3, red)
    f.rect_fill(4, 1, 6, 3, red)
    f.px(1, 1, hx("#ffb0a8"))
    f.px(4, 1, hx("#ffb0a8"))
    f.px(0, 3, red)
    f.px(6, 3, red)
    f.px(3, 0, red)
    f.px(2, 4, hx("#bfe0e0"))
    f.px(4, 4, hx("#bfe0e0"))
    return b


# ------------------------------------------------------------------------------------------------ shells
def turtle():
    b = shelled("turtle", shell=(14, 7, 16), head=(6, 5, 6), leg=(4, 3), tail=3)
    shell, belly, skin = ramps(b, "#3f8f4a", "#e6dc9a", "#7fbf5a")
    rim = b.ramp(ramp("#2c6a3a", noise=0.03))
    tint(b, skin, everything, parts=("head",))
    tint(b, rim, lambda P: (np.mod(np.floor(P.x + 41), 4) == 0) | (np.mod(np.floor(P.z + 40), 4) == 0), tags=("shell",))
    std_face(b, eye=(2, 2), eye_v=1, inset=0, nose_wh=None, extra=lambda p, shut: p.get("skull").face("south").rect_fill(2, 4, 4, 5, hx("#4a8a3a")))
    return b


def armadillo():
    b = shelled("armadillo", shell=(12, 8, 14), head=(5, 5, 7), leg=(3, 2), tail=5)
    shell, belly, skin = ramps(b, "#b98a6a", "#ecd0b8", "#d9a58c")
    dark = b.ramp(ramp("#8a5f48", noise=0.04))
    tint(b, skin, everything, parts=("head",))
    bands(b, dark, "z", period=2.0, width=1.0, tags=("shell",), parts=(), where=lambda P: abs(P.z) < 4.2)
    add_ears(b, "pointy", w=2, h=3, mat=skin, lean=0, dx=1.5, z=1.5)
    std_face(b, eye=(1, 2), eye_v=1, inset=0, nose_wh=(1, 1), nose_c=hx("#7a4a3a"))
    return b


# ------------------------------------------------------------------------------------------------ mudling
def mudling():
    b = slug("mudling", head=(9, 8, 8), segs=3, seg=(8, 6, 6), taper=1.5)
    mud, wet, dark = ramps(b, "#7a5a3e", "#a8845c", "#4a3424", noise=0.07)
    leaf = b.ramp(ramp("#6fb04a", noise=0.03))
    tint(b, wet, up_only)
    patches(b, dark, scale=2.0, cut=0.8, seed=6, parts=("head", "seg0", "seg1", "seg2"))
    head = b.get("head")
    head.add("stem", (-0.5, 4.0, -1.0, 0.5, 6.0, 0.0), tag="leaf", mat=leaf)
    head.add("leaf", (-0.5, 5.5, -1.0, 2.5, 6.5, 0.0), tag="leaf", mat=leaf)

    def mouth(p, shut):
        f = p.get("skull").face("south")
        f.rect_fill(3, 6, 6, 7, hx("#3a2618"))

    std_face(b, eye=(2, 3), eye_v=2, inset=1, nose_wh=None, extra=mouth)
    return b


# ------------------------------------------------------------------------------------------------ mushroom folk
def _shroom(sid, stem_c, cap_c, spot_c, lord):
    b = shroom(sid, stem=(9, 10, 8), cap=(18, 7, 18), leg=(3, 3), arm=(6, 2)) if lord else \
        shroom(sid, stem=(7, 7, 6), cap=(14, 6, 14), leg=(2, 2), arm=(4, 2))
    stem, gills, feet = ramps(b, stem_c, "#e3cfae", "#b99a7a", noise=0.03)
    cap = b.ramp(ramp(cap_c, noise=0.04))
    spot = hx(spot_c)
    head = b.get("head")
    for name in ("cap", "crown"):
        c = head.get(name)
        f = c.face("up")
        for (u, v) in ((1, 1), (f.w - 3, 2), (f.w // 2, f.h - 3), (2, f.h - 4), (f.w - 2, f.h - 2)):
            f.rect_fill(u, v, min(f.w, u + 2), min(f.h, v + 2), spot)
        for d in ("south", "north", "east", "west"):
            g = c.face(d)
            for u in range(1, g.w - 1, 5):
                g.rect_fill(u, 0, min(g.w, u + 2), min(g.h, 2), spot)
    if lord:
        torso = b.get("torso")
        torso.add("beard", (-3.0, -4.0, 4.0, 3.0, -0.5, 4.8), tag="beard", mat=gills)
        torso.add("beardtip", (-1.5, -6.0, 4.0, 1.5, -4.0, 4.6), tag="beard", mat=gills)
        top = 7.0
        for i, (x, z) in enumerate(((-5.0, 3.0), (5.0, -2.0), (0.0, -6.0))):
            head.add("ministem%d" % i, (x - 0.5, top, z - 0.5, x + 0.5, top + 2.0, z + 0.5), tag="stem")
            head.add("minicap%d" % i, (x - 1.5, top + 2.0, z - 1.5, x + 1.5, top + 3.5, z + 1.5), tag="cap", mat=cap)

    def face(p, shut):
        f = p.get("skull").face("south")
        v = 3 if lord else 2
        glow = hx("#7af0e0") if lord else None
        for u0 in (1, f.w - 3):
            if shut:
                f.rect_fill(u0, v + 1, u0 + 2, v + 2, INK)
            else:
                f.rect_fill(u0, v, u0 + 2, v + 2, INK)
                f.px(u0 + (0 if u0 == 1 else 1), v, glow or SHINE)
        if not lord:
            f.px(1, v + 3, kit.BLUSH)
            f.px(f.w - 2, v + 3, kit.BLUSH)
        f.rect_fill(f.w // 2 - 1, v + 3, f.w // 2 + 1, v + 4, hx("#8a6a52"))

    blink(b, face, part="torso")
    return b


def shroomling():
    return _shroom("shroomling", "#f3ead8", "#d6382f", "#ffffff", False)


def mycelord():
    return _shroom("mycelord", "#e9e2d2", "#6a3f8a", "#7af0e0", True)


def all_bodies():
    return [zombie(), dungeon_zombie(), skeleton(), dungeon_skeleton(), witch(), swamp_hag(), hacker(), iron_golem(),
            yeti(), sack_of_potatoes(), slime_minion(), cave_spider(), turtle(), armadillo(), mudling(), shroomling(),
            mycelord()]
