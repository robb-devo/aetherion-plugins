"""The first wave: the pets a newcomer meets on Morningbell (fox, rabbit, squirrel, frog, bee, butterfly, owl)."""
import kit
from kit import (INK, SHINE, WHITE, quad, Quad, hopper, insect, bird, coat_rules, eyes, closed_eyes, nose, stepped,
                 clone_part)
from forge import ramp, hx


def _blink(b, paint_face, bone=None):
    """Adds the head with its eyes shut as another look of the head."""
    head = b.get("head")
    paint_face(head, False)
    shut = clone_part(b, head, "head_blink", bone or b.roles["head"], alt_of=("head", "blink"))
    paint_face(shut, True)


# ------------------------------------------------------------------------------------------------ fox
def fox():
    q = Quad(len=14, wid=8, hei=7, leg_h=6, leg_t=3, head=(10, 8, 8), head_up=2.5, snout=(4, 3, 4),
             tail="bushy", tail_len=13, tail_t=6, tail_pitch=24, ears="none", ruff=1.5)
    b = quad("fox", "TROT", q)
    orange = b.ramp(ramp("#e9772a", noise=0.05))
    cream = b.ramp(ramp("#f8eedd", noise=0.03))
    dark = b.ramp(ramp("#40282c", noise=0.03))
    pink = b.ramp(ramp("#e3959a", noise=0.0))
    body_y = q.leg_h + q.hei / 2.0
    base = body_y + q.head_up - 1.0          # underside of the skull
    coat_rules(b, belly_below=body_y - 1.6, belly=cream, socks_below=4.2, socks=dark)

    @b.paint
    def coat(P):
        if P.tag == "tailtip":
            z = P.face.points()[2]
            if P.face.dir == "north":
                P.set(P.x == P.x, cream)
            else:
                P.set(z < -3.4, cream)
        if P.tag == "skull":
            cheek = (P.y < base + 3.6) & (abs(P.x) > 1.4 + (P.y - base) * 0.9)
            P.set(cheek, cream)
            if P.face.dir == "down":
                P.set(P.x == P.x, cream)
        if P.tag == "cheek":
            P.set(P.x == P.x, cream)
        if P.tag == "snout":
            P.set(P.y < base + 1.6, cream)
            if P.face.dir == "down":
                P.set(P.x == P.x, cream)
        if P.tag == "ear_tip":
            P.set(P.x == P.x, dark)
        if P.tag == "ear_in":
            P.set(P.x == P.x, pink)
        if P.name == "torso" and P.face.dir == "up":
            # a slightly deeper line along the spine
            P.light[:, :] -= 0.0

    head = b.get("head")
    bone_head = b.roles["head"]
    # cheek tufts: the head is wider below than above, like a fox's
    for side in (1, -1):
        x0, x1 = (5.0, 6.0) if side > 0 else (-6.0, -5.0)
        head.add("cheek%d" % side, (x0, -1.0, 0.5, x1, 1.5, 4.5), tag="cheek", mat=cream)
        head.add("cheekb%d" % side, (x0, 1.5, 1.5, x1, 2.5, 3.5), tag="cheek", mat=cream)
    ears = []
    for side, name in ((1, "ear_l"), (-1, "ear_r")):
        bone = b.bone(name, bone_head, (side * 3.0, 6.6, 1.5))
        part = b.part(name, bone, tier=1)
        rot = ("z", -22.5 * side, (0, 0, 0))
        stepped(part, "ear", [(4, 0), (4, 0), (3, 0.5 * side), (3, 0.5 * side), (2, 1.0 * side), (1, 1.5 * side)],
                tag="ear", rot=rot, tags={4: "ear_tip", 5: "ear_tip"})
        part.add("in", (-1.0, 0.6, 0.5, 1.0, 2.8, 0.62), tag="ear_in", rot=rot, faces=("south",))
        ears.append(bone)
    b.roles["ears"] = ears

    def face(part, shut):
        skull = part.get("skull").face("south")
        if shut:
            closed_eyes(skull, 4, 1, 2)
        else:
            eyes(skull, 2, 1, 2, 3, iris=hx("#c8751c"))
        tipf = part.get("snout").face("south")
        nose(tipf, 0, 2, 1)
        tipf.px(1, 2, hx("#cbb9a2"))
        tipf.px(2, 2, hx("#cbb9a2"))
        up = part.get("snout").face("up")
        up.px(1, up.h - 1, INK)
        up.px(2, up.h - 1, INK)

    _blink(b, face)
    b.top = body_y + q.head_up + 7 + 9
    return b


# ------------------------------------------------------------------------------------------------ rabbit
def _rabbit(sid, fur, belly_c, ear_in, eye_c, nose_c):
    b = hopper(sid, 9, 8, 11, (9, 8, 8), 6, foot_w=3, foot_h=2, tail=(4, 4, 3, 30))
    coat = b.ramp(ramp(fur, noise=0.03))
    belly = b.ramp(ramp(belly_c, noise=0.02))
    dark = b.ramp(ramp(fur, noise=0.03, contrast=1.0))
    pink = b.ramp(ramp(ear_in, noise=0.0))
    body_y = 2 + 4.0

    @b.paint
    def paint(P):
        if P.name == "torso":
            P.set(P.y < body_y - 1.5, belly)
        if P.tag == "foot":
            P.set(P.x == P.x, coat)
            P.set(P.y < 0.9, belly)
        if P.tag in ("paw",):
            P.set(P.x == P.x, belly)
        if P.tag == "muzzle":
            P.set(P.x == P.x, belly)
        if P.tag == "ear_in":
            P.set(P.x == P.x, pink)
        if P.tag == "ear":
            P.set(P.x == P.x, coat)
        if P.tag == "skull" and P.face.dir in ("south", "down"):
            P.set(P.y < body_y + 4 * 0.84 - 8 * 0.35 + 2.2, belly)

    torso = b.get("torso")
    # front paws tucked under the chest
    for side in (1, -1):
        torso.add("paw%d" % side, (side * 2.2 - 1.0, -4.0 - 2.0, 3.5, side * 2.2 + 1.0, -4.0 + 0.5, 6.0), tag="paw", mat=belly)
    head = b.get("head")
    head.add("muzzle", (-2.0, -8 * 0.35, 8 * 0.6, 2.0, -8 * 0.35 + 3.0, 8 * 0.6 + 1.5), tag="muzzle", mat=belly)
    bone_head = b.roles["head"]
    top = 8 * 0.65
    ears = []
    for side, name in ((1, "ear_l"), (-1, "ear_r")):
        bone = b.bone(name, bone_head, (side * 2.5, top - 0.5, -1.0), (-12, 0, 0))
        part = b.part(name, bone, tier=1)
        rot = ("z", -22.5 * side * 0.0, (0, 0, 0)) if False else None
        part.add("ear", (-1.5, 0, -0.5, 1.5, 8, 0.5), tag="ear")
        part.add("tip", (-1.0, 8, -0.5, 1.0, 9, 0.5), tag="ear")
        part.add("in", (-0.5, 1.0, 0.5, 0.5, 7.5, 0.62), tag="ear_in", faces=("south",))
        ears.append(bone)
    b.roles["ears"] = ears

    def face(part, shut):
        skull = part.get("skull").face("south")
        if shut:
            closed_eyes(skull, 3, 1, 2)
        else:
            eyes(skull, 2, 1, 2, 3, iris=eye_c)
        mz = part.get("muzzle").face("south")
        mz.px(1, 0, nose_c)
        mz.px(2, 0, nose_c)
        mz.px(1, 1, hx("#bfb1a4"))
        mz.px(2, 1, hx("#bfb1a4"))
        mz.px(1, 2, WHITE)          # two front teeth
        mz.px(2, 2, WHITE)
        # a blush under each eye
        skull.px(1, 5, kit.BLUSH)
        skull.px(skull.w - 2, 5, kit.BLUSH)

    _blink(b, face)
    b.top = body_y + 4 * 0.84 + top + 9 + 6
    return b


def rabbit():
    return _rabbit("rabbit", "#a9794f", "#f1e2c8", "#e9a3a8", hx("#5a3418"), hx("#d9838c"))


def farm_rabbit():
    return _rabbit("farm_rabbit", "#f4f0ea", "#ffffff", "#f3a9b6", hx("#b8405c"), hx("#e58a9a"))


# ------------------------------------------------------------------------------------------------ squirrel
def squirrel():
    b = hopper("squirrel", 7, 8, 8, (8, 7, 7), 5, foot_w=2, foot_h=2)
    coat = b.ramp(ramp("#c8642a", noise=0.05))
    belly = b.ramp(ramp("#f5e6cf", noise=0.03))
    dark = b.ramp(ramp("#7a3a1c", noise=0.04))
    body_y = 2 + 4.0

    @b.paint
    def paint(P):
        if P.name == "torso":
            P.set((P.y < body_y + 2.0) & (P.z > 1.0) & (abs(P.x) < 2.6), belly)
            if P.face.dir == "south":
                P.set(abs(P.x) < 2.6, belly)
        if P.tag == "foot":
            P.set(P.x == P.x, coat)
        if P.tag == "paw":
            P.set(P.x == P.x, coat)
        if P.tag == "skull":
            P.set((P.y < body_y + 4 * 0.84 - 7 * 0.35 + 2.4) & (P.z > 4.0), belly)
        if P.tag == "tailfur":
            P.set(P.x == P.x, coat)
            P.light += 0.0
        if P.tag == "tailcore":
            P.set(P.x == P.x, dark)
        if P.tag == "tuft":
            P.set(P.x == P.x, dark)

    torso = b.get("torso")
    for side in (1, -1):
        torso.add("paw%d" % side, (side * 2.0 - 1.0, -1.0, 3.0, side * 2.0 + 1.0, 1.0, 5.5), tag="paw")
    bone_body = b.roles["body"]
    # the big tail: up behind the back, curling forward over it at the top (two bones: it sways)
    t1 = b.bone("tail", bone_body, (0, -2.0, -4.0), (72, 180, 0))
    p1 = b.part("tail", t1)
    p1.add("fur", (-3.0, -2.5, 0, 3.0, 2.5, 8.0), tag="tailfur")
    p1.add("under", (-2.0, 2.5, 1.0, 2.0, 3.0, 7.5), tag="tailcore")
    t2 = b.bone("tail2", t1, (0, 0.0, 8.0), (50, 0, 0))
    p2 = b.part("tail2", t2, tier=1)
    p2.add("fur", (-3.5, -3.0, -1.0, 3.5, 3.0, 6.0), tag="tailfur")
    p2.add("tip", (-2.5, -2.0, 6.0, 2.5, 2.0, 8.0), tag="tailfur")
    b.roles["tail"] = [t1, t2]
    bone_head = b.roles["head"]
    top = 7 * 0.65
    ears = []
    for side, name in ((1, "ear_l"), (-1, "ear_r")):
        bone = b.bone(name, bone_head, (side * 2.6, top - 0.5, -0.5))
        part = b.part(name, bone, tier=1)
        part.add("ear", (-1.0, 0, -0.5, 1.0, 2.0, 0.5), tag="ear")
        part.add("tuft", (-0.5, 2.0, -0.5, 0.5, 3.5, 0.5), tag="tuft")
        ears.append(bone)
    b.roles["ears"] = ears
    head = b.get("head")
    head.add("muzzle", (-1.5, -7 * 0.35, 7 * 0.6, 1.5, -7 * 0.35 + 2.5, 7 * 0.6 + 1.0), tag="muzzle", mat=belly)

    def face(part, shut):
        skull = part.get("skull").face("south")
        if shut:
            closed_eyes(skull, 3, 1, 2)
        else:
            eyes(skull, 2, 1, 2, 2)
        mz = part.get("muzzle").face("south")
        mz.px(1, 0, INK)
        mz.px(0, 2, hx("#b9a892"))
        mz.px(2, 2, hx("#b9a892"))

    _blink(b, face)
    b.top = body_y + 18
    return b


# ------------------------------------------------------------------------------------------------ frog
def frog():
    b = hopper("frog", 10, 6, 10, (10, 5, 6), 6, foot_w=3, foot_h=1)
    green = b.ramp(ramp("#5fae3a", noise=0.04))
    belly = b.ramp(ramp("#e9e6b0", noise=0.03))
    dark = b.ramp(ramp("#2f6e2c", noise=0.03))
    body_y = 1 + 3.0

    @b.paint
    def paint(P):
        if P.name == "torso":
            P.set(P.y < body_y - 1.0, belly)
            spots = (kit_noise(P, 3.1) > 0.80) & (P.y > body_y + 0.5)
            P.set(spots, dark)
        if P.tag in ("foot", "thigh", "arm"):
            P.set(P.x == P.x, green)
            P.set(P.y < 0.9, dark)
        if P.tag == "skull":
            P.set((P.y < body_y + 3 * 0.84 - 5 * 0.35 + 1.6), belly)
        if P.tag == "eyebump":
            P.set(P.x == P.x, green)

    torso = b.get("torso")
    for side in (1, -1):
        torso.add("thigh%d" % side, (side * 4.5 - 1.5, -3.0, -5.0, side * 4.5 + 1.5, 0.5, -1.0), tag="thigh")
        torso.add("arm%d" % side, (side * 3.8 - 1.0, -3.0 - 1.0, 2.5, side * 3.8 + 1.0, -1.0, 4.5), tag="arm")
    head = b.get("head")
    hy = 5
    for side in (1, -1):
        head.add("bump%d" % side, (side * 3.0 - 1.5, hy * 0.65 - 0.5, 0.5, side * 3.0 + 1.5, hy * 0.65 + 2.5, 3.6),
                 tag="eyebump")

    def face(part, shut):
        skull = part.get("skull").face("south")
        # the wide mouth
        for u in range(1, skull.w - 1):
            skull.px(u, 3, hx("#2c5a27"))
        skull.px(0, 2, hx("#2c5a27"))
        skull.px(skull.w - 1, 2, hx("#2c5a27"))
        for side in (1, -1):
            f = part.get("bump%d" % side).face("south")
            if shut:
                for u in range(f.w):
                    f.px(u, 1, hx("#2c5a27"))
            else:
                f.px(0, 0, hx("#f2d24a"))
                f.px(1, 0, hx("#f2d24a"))
                f.px(2, 0, hx("#f2d24a"))
                f.px(0, 1, hx("#f2d24a"))
                f.px(1, 1, INK)
                f.px(2, 1, hx("#f2d24a"))
                f.px(0, 2, hx("#f2d24a"))
                f.px(1, 2, INK)
                f.px(2, 2, hx("#f2d24a"))

    _blink(b, face)
    b.top = body_y + 14
    return b


def kit_noise(P, scale):
    from forge import hash01
    import numpy as np
    return hash01(np.floor(P.x / scale), np.floor(P.y / scale), np.floor(P.z / scale), 17)


# ------------------------------------------------------------------------------------------------ bee
def bee():
    b = insect("bee", "HOVER", 9, 8, 11, (8, 7, 4), 9, 10, four=False, wing_alpha=150)
    yellow = b.ramp(ramp("#f3c12a", noise=0.04))
    light = b.ramp(ramp("#fff0b0", noise=0.02))
    dark = b.ramp(ramp("#3a2a22", noise=0.03))
    wing = b.ramp(ramp("#dff3ff", noise=0.0, contrast=0.4))

    @b.paint
    def paint(P):
        if P.name == "torso":
            z = P.z + 1.1
            stripe = ((z > -5.5) & (z < -3.0)) | ((z > -0.5) & (z < 2.0))
            P.set(stripe, dark)
            P.set(z < -6.0, dark)
        if P.tag in ("skull", "antenna", "leg", "sting"):
            P.set(P.x == P.x, dark)
        if P.tag == "collar":
            P.set(P.x == P.x, light)

    torso = b.get("torso")
    torso.add("collar", (-4.0, -3.5, 4.4 - 1.1, 4.0, 4.5, 5.9 - 1.1), tag="collar", mat=light, inflate=0.25)
    torso.add("sting", (-0.5, -0.5, -8.6, 0.5, 0.5, -6.6), tag="sting")
    for i, z in enumerate((-3.0, 0.0, 3.0)):
        for side in (1, -1):
            torso.add("leg%d_%d" % (i, side), (side * 2.5 - 0.5, -6.0, z - 1.1, side * 2.5 + 0.5, -4.0, z - 0.1), tag="leg")
    head = b.get("head")
    for side in (1, -1):
        head.add("antenna%d" % side, (side * 2.0 - 0.5, 3.5, 1.5, side * 2.0 + 0.5, 6.5, 2.5), tag="antenna",
                 rot=("x", 22.5, (side * 2.0, 3.5, 2.0)))

    @b.paint
    def veins(P):
        if P.tag == "wing":
            pass

    for name in ("wing_l", "wing_r"):
        for d in ("up", "down"):
            f = b.get(name).get("wing").face(d)
            kit.cut_round(f, rx=f.w * 0.5, ry=f.h * 0.5)
            for v in range(f.h):
                for u in range(f.w):
                    if f.img[v, u, 3] == 0 and f.locked[v, u]:
                        continue
                    # a rim and two veins
                    rim = ((u + 0.5 - f.w / 2.0) / (f.w / 2.0)) ** 2 + ((v + 0.5 - f.h / 2.0) / (f.h / 2.0)) ** 2 > 0.62
                    if rim or u == f.w // 2 or v == f.h // 2:
                        f.px(u, v, hx("#9fc7e6"), 215)

    def face(part, shut):
        skull = part.get("skull").face("south")
        if shut:
            closed_eyes(skull, 3, 1, 2, happy=False, colour=hx("#8a7c74"))
        else:
            for u0 in (1, skull.w - 3):
                for dv in range(3):
                    for du in range(2):
                        skull.px(u0 + du, 2 + dv, hx("#11151c"))
                skull.px(u0 + (0 if u0 == 1 else 1), 2, SHINE)
        skull.px(3, 5, hx("#8a7c74"))
        skull.px(4, 5, hx("#8a7c74"))
        skull.px(2, 4, hx("#8a7c74"))
        skull.px(5, 4, hx("#8a7c74"))

    _blink(b, face)
    b.top = 12
    return b


# ------------------------------------------------------------------------------------------------ butterfly
def butterfly():
    b = insect("butterfly", "FLUTTER", 2, 2, 9, (3, 3, 2), 12, 13, four=True, wing_alpha=255)
    body = b.ramp(ramp("#2b2230", noise=0.02))
    b.ramp(ramp("#ffffff"))
    b.ramp(ramp("#2b2230"))
    b.ramp(ramp("#f08a24", noise=0.0))
    wing_colours = {"o": hx("#f08a24"), "y": hx("#ffc940"), "k": hx("#231a26"), "w": hx("#fff6e6"), "r": hx("#d9521a")}
    fore = [
        "..kkkkk...",
        ".kooooyk..",
        "koooooyyk.",
        "kooykooyyk",
        "kooooooyyk",
        "kokoooooyk",
        "koookooowk",
        ".kooooowkk",
        "..koooowk.",
        "...kkkkk..",
    ]
    hind = [
        ".kkkkk.",
        "koorook",
        "kooorok",
        "kooyook",
        "kwooook",
        ".kwook.",
        "..kkk..",
    ]

    def paint_wing(face, rows, mirror):
        for v in range(face.h):
            row = rows[min(len(rows) - 1, int(v * len(rows) / face.h))]
            for u in range(face.w):
                uu = face.w - 1 - u if mirror else u
                ch = row[min(len(row) - 1, int(uu * len(row) / face.w))]
                if ch == ".":
                    face.clear(u, v)
                else:
                    face.px(u, v, wing_colours[ch])

    # up face: u follows x. The left wing's root is at u = 0; the right wing's at u = w - 1.
    for name, rows in (("wing_l", fore), ("wing_r", fore), ("wing_l2", hind), ("wing_r2", hind)):
        cub = b.get(name).cuboids[0]
        right = name.startswith("wing_r")
        # pattern rows are drawn root-at-left, front edge at the top (v = 0 is the back on the up face)
        flipped = [r for r in reversed(rows)]
        paint_wing(cub.face("up"), flipped, mirror=right)
        paint_wing(cub.face("down"), rows, mirror=right)
    head = b.get("head")
    for side in (1, -1):
        head.add("antenna%d" % side, (side * 1.0 - 0.5, 1.5, 1.0, side * 1.0 + 0.5, 5.0, 2.0), tag="antenna",
                 rot=("x", 22.5, (side * 1.0, 1.5, 1.5)))
    b.top = 9
    return b


# ------------------------------------------------------------------------------------------------ owl
def owl():
    b = bird("owl", "FLAP", 10, 11, 9, (12, 10, 9), 14, 9, two_segment=True, tail_l=4)
    brown = b.ramp(ramp("#8a5a34", noise=0.035))
    cream = b.ramp(ramp("#f1dfc0", noise=0.04))
    dark = b.ramp(ramp("#4d2f1c", noise=0.05))
    beak = b.ramp(ramp("#e2a23a", noise=0.0))

    @b.paint
    def paint(P):
        if P.name == "torso":
            chest = (P.z > 2.0) & (abs(P.x) < 3.6) & (P.y < 4.0)
            P.set(chest, cream)
            if P.face.dir == "south":
                P.set((abs(P.x) < 3.6) & (P.y < 4.0), cream)
                # rows of little feather tips on the chest
                fx = ((kit_floor(P.x + 20) + kit_floor(P.y + 20) * 1.0) % 2 == 0) & (kit_floor(P.y + 20) % 2 == 0)
                P.set(fx & (abs(P.x) < 3.6) & (P.y < 3.5), brown)
        if P.tag in ("wing", "wingtip", "tail"):
            band = (kit_floor(P.z + 40) % 3 == 0)
            P.set(band, dark)
        if P.tag == "skull" and P.face.dir == "south":
            hy = 11 * 0.5 * 0.76
            cx = abs(P.x)
            disc = ((cx - 2.6) ** 2 + (P.y - (hy + 2.2)) ** 2) < 7.5
            P.set(disc, cream)
        if P.tag == "tuft":
            P.set(P.x == P.x, dark)
        if P.tag == "beak":
            P.set(P.x == P.x, beak)
        if P.tag == "foot":
            P.set(P.x == P.x, beak)

    head = b.get("head")
    top = 10 * 0.7
    head.add("beak", (-1.0, -0.2, 9 * 0.45, 1.0, 1.8, 9 * 0.45 + 1.5), tag="beak")
    for side in (1, -1):
        stepped(head, "tuft%d" % side, [(2, 0), (1, 0.5 * side)], x=side * 4.5, y=top, z0=-1.0, z1=1.0, tag="tuft")
    torso = b.get("torso")
    for side in (1, -1):
        torso.add("foot%d" % side, (side * 2.0 - 1.0, -7.0, 0.5, side * 2.0 + 1.0, -5.5, 3.5), tag="foot")

    def face(part, shut):
        skull = part.get("skull").face("south")
        for u0, flip in ((1, False), (skull.w - 5, True)):
            if shut:
                for du in range(4):
                    skull.px(u0 + du, 4, hx("#6b4a2c"))
            else:
                for dv in range(4):
                    for du in range(4):
                        corner = (du in (0, 3)) and (dv in (0, 3))
                        if corner:
                            continue
                        skull.px(u0 + du, 2 + dv, hx("#f6c531"))
                for dv in (1, 2):
                    for du in (1, 2):
                        skull.px(u0 + du, 2 + dv, INK)
                skull.px(u0 + (1 if not flip else 2), 3, SHINE)

    _blink(b, face)
    b.top = 16
    return b


def kit_floor(a):
    import numpy as np
    return np.floor(a)


def all_bodies():
    return [fox(), rabbit(), farm_rabbit(), squirrel(), frog(), bee(), butterfly(), owl()]
