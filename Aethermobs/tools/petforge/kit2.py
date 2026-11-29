"""More building blocks: the blink, standard faces, ears, coat patterns, and the body templates of everything
that is not a plain quadruped, hopper, bird or insect (bipeds, blobs, spiders, shells, slugs, mushroom folk,
spirits, floaters, fish, squid, dolphins, dragons, wyrms).

Every template names the bones the gait of its skeleton moves (see Gaits.java): a species that starts from a
template walks, flies or swims without another line.
"""
import math

import numpy as np

from forge import Body, hash01, hx
from kit import INK, SHINE, WHITE, BLUSH, clone_part, eyes, closed_eyes, nose


# ------------------------------------------------------------------------------------------------ small things
def has(part, name):
    return any(c.name == name for c in part.cuboids)


def blink(b, paint_face, part="head"):
    """Paints the face and adds the same part with its eyes shut as its "blink" look."""
    head = b.get(part)
    paint_face(head, False)
    shut = clone_part(b, head, part + "_blink", head.bone, alt_of=(part, "blink"))
    paint_face(shut, True)


def std_face(b, eye=(2, 3), eye_v=2, inset=1, iris=None, nose_wh=(2, 1), nose_c=INK, nose_v=0, mouth=None,
             blush=False, on="skull", snout="snout", extra=None, shut_c=INK, part="head"):
    """The usual face: two eyes on the front of the skull, a nose on the snout (or under the eyes when there is
    none), an optional mouth colour under the nose, and the blink."""

    def face(p, shut):
        skull = p.get(on).face("south")
        w, h = eye
        if shut:
            closed_eyes(skull, eye_v + h - 1, inset, w, colour=shut_c)
        else:
            eyes(skull, eye_v, inset, w, h, iris=iris)
        if blush:
            skull.px(inset, eye_v + h + 1, BLUSH)
            skull.px(skull.w - 1 - inset, eye_v + h + 1, BLUSH)
        target = p.get(snout).face("south") if snout and has(p, snout) else None
        if nose_wh:
            if target is not None:
                nose(target, nose_v, nose_wh[0], nose_wh[1], nose_c)
                if mouth is not None:
                    u0 = (target.w - 2) // 2
                    target.px(u0, nose_v + nose_wh[1] + 1, mouth)
                    target.px(u0 + 1, nose_v + nose_wh[1] + 1, mouth)
            else:
                nose(skull, eye_v + h + 1 + nose_v, nose_wh[0], nose_wh[1], nose_c)
        if extra:
            extra(p, shut)

    blink(b, face, part)


def skull_of(b, part="head", name="skull"):
    """(half width, bottom, back, top, front) of the skull in its bone's space."""
    x0, y0, z0, x1, y1, z1 = b.get(part).get(name).box
    return x1, y0, z0, y1, z1


def add_ears(b, kind="pointy", w=3, h=5, dx=None, z=None, mat=0, tip=None, inner=None, lean=22.5, drop=0.5,
             tip_rows=2, part="head", thick=1.0, tier=1):
    """Ears on their own bones (they flick): pointy, round, leaf (tall and narrow), flop (hanging down the side
    of the head), side (standing out sideways). ``tip`` / ``inner`` are ramp indices."""
    head = b.get(part)
    hw, _bottom, back, top, front = skull_of(b, part)
    dx = hw - w / 2.0 - 0.5 if dx is None else dx
    z = (back + front) / 2.0 if z is None else z
    bones = []
    for side, name in ((1, "ear_l"), (-1, "ear_r")):
        if kind == "flop":
            bone = b.bone(name, head.bone, (side * hw, top - 1.5, z))
            p = b.part(name, bone, tier=tier)
            x0, x1 = (0, thick) if side > 0 else (-thick, 0)
            p.add("ear", (x0, -h, -w / 2.0, x1, 0.5, w / 2.0), tag="ear", mat=mat)
            if tip is not None:
                p.add("eartip", (x0, -h - 1, -w / 2.0 + 0.5, x1, -h, w / 2.0 - 0.5), tag="ear_tip", mat=tip)
        elif kind == "side":
            bone = b.bone(name, head.bone, (side * hw, top - 2.5, z))
            p = b.part(name, bone, tier=tier)
            x0, x1 = (0, h) if side > 0 else (-h, 0)
            p.add("ear", (x0, -w / 2.0, -thick / 2.0, x1, w / 2.0, thick / 2.0), tag="ear", mat=mat,
                  rot=("z", 22.5 * side * (1 if lean else 0), (0, 0, 0)))
            if inner is not None:
                i0, i1 = (1, h - 1) if side > 0 else (-h + 1, -1)
                p.add("in", (i0, -w / 2.0 + 0.6, thick / 2.0, i1, w / 2.0 - 0.6, thick / 2.0 + 0.12), tag="ear_in",
                      mat=inner, faces=("south",), rot=("z", 22.5 * side * (1 if lean else 0), (0, 0, 0)))
        else:
            bone = b.bone(name, head.bone, (side * dx, top - drop, z))
            p = b.part(name, bone, tier=tier)
            rot = ("z", -lean * side, (0, 0, 0)) if lean else None
            if kind == "pointy":
                widths = [max(1, int(math.ceil(w * (h - i) / float(h)))) for i in range(h)]
            elif kind == "round":
                widths = [w] * max(1, h - 1) + [max(1, w - 2)]
            else:   # leaf
                widths = [max(1, w - 1)] + [w] * max(1, h - 3) + [max(1, w - 1), max(1, w - 2)]
            i = 0
            n = 0
            while i < len(widths):
                j = i
                tipped = tip is not None and i >= len(widths) - tip_rows
                while (j + 1 < len(widths) and widths[j + 1] == widths[i]
                       and (tip is not None and j + 1 >= len(widths) - tip_rows) == tipped):
                    j += 1
                ww = widths[i]
                shift = side * (w - ww) * 0.25
                p.add("ear%d" % n, (shift - ww / 2.0, i, -thick / 2.0, shift + ww / 2.0, j + 1, thick / 2.0),
                      tag="ear_tip" if tipped else "ear", mat=tip if tipped else mat, rot=rot)
                n += 1
                i = j + 1
            if inner is not None and w >= 3:
                p.add("in", (-(w - 2) / 2.0, 0.8, thick / 2.0, (w - 2) / 2.0, max(1.6, h * 0.55), thick / 2.0 + 0.12),
                      tag="ear_in", mat=inner, faces=("south",), rot=rot)
        bones.append(bone)
    b.roles["ears"] = bones
    return bones


def patches(b, mat, scale=4.0, cut=0.6, seed=3, parts=("torso",), tags=None, where=None, yscale=None):
    """Blocky patches of another colour (a cow's coat, a fawn's spots): cells of ``scale`` pp, a share of them."""
    ys = yscale or scale

    @b.paint
    def _paint(P):
        if not (P.name in parts or (tags and P.tag in tags)):
            return
        n = hash01(np.floor(P.x / scale + 100), np.floor(P.y / ys + 100), np.floor(P.z / scale + 100), seed)
        m = n > cut
        if where is not None:
            m = m & where(P)
        P.set(m, mat)
    return _paint


def bands(b, mat, axis="z", period=4.0, width=1.5, phase=0.0, parts=("torso",), tags=None, where=None):
    """Stripes across an axis (a tabby's back, a tail's rings, a bee's rings)."""

    @b.paint
    def _paint(P):
        if not (P.name in parts or (tags and P.tag in tags)):
            return
        v = {"x": P.x, "y": P.y, "z": P.z}[axis]
        m = np.mod(v + phase + 1000.0, period) < width
        if where is not None:
            m = m & where(P)
        P.set(m, mat)
    return _paint


def tint(b, mat, where, parts=None, tags=None):
    """Sets a ramp wherever ``where(P)`` holds, on the named parts / tags (all when both are None)."""

    @b.paint
    def _paint(P):
        if parts is not None or tags is not None:
            if not ((parts and P.name in parts) or (tags and P.tag in tags)):
                return
        P.set(where(P), mat)
    return _paint


def everything(P):
    return P.x == P.x


def mirrored(part, name, box, **kw):
    """Adds a cuboid and its mirror image across x. ``box`` is given for the left side (+x)."""
    x0, y0, z0, x1, y1, z1 = box
    a = part.add(name + "_l", box, **kw)
    kw2 = dict(kw)
    if kw2.get("rot"):
        axis, deg, o = kw2["rot"]
        kw2["rot"] = (axis, -deg if axis in ("y", "z") else deg, (-o[0], o[1], o[2]))
    b_ = part.add(name + "_r", (-x1, y0, z0, -x0, y1, z1), **kw2)
    return a, b_


# ------------------------------------------------------------------------------------------------ biped
def biped(sid, skeleton, torso=(8, 10, 5), head=(9, 9, 8), arm=(9, 3), leg=(8, 3), ppb=32, arm_out=0.0,
          head_fwd=0.0, snout=None, arm_rest=(0, 0, 0), head_drop=0.0):
    """Upright walkers: torso, head, two arms that swing from the shoulders, two legs from the hips.

    torso / head = (width, height, depth); arm / leg = (length, thickness). Materials: 0 skin / coat, 1 light,
    2 dark (clothes, feet), 3 extra. Parts: torso, head, arm_l, arm_r, leg_l, leg_r.
    """
    b = Body(sid, skeleton, ppb)
    tw, th, td = torso
    hw_, hh_, hd_ = head
    al, at_ = arm
    ll, lt = leg
    body_y = ll + th / 2.0
    bone_body = b.bone("body", None, (0, body_y, 0))
    b.roles["body"] = bone_body
    t = b.part("torso", bone_body, shadow=True)
    t.add("torso", (-tw / 2.0, -th / 2.0, -td / 2.0, tw / 2.0, th / 2.0, td / 2.0))
    bone_head = b.bone("head", bone_body, (0, th / 2.0 - head_drop, head_fwd))
    b.roles["head"] = bone_head
    h = b.part("head", bone_head)
    h.add("skull", (-hw_ / 2.0, 0, -hd_ / 2.0, hw_ / 2.0, hh_, hd_ / 2.0))
    if snout:
        sw, sh, sl = snout
        h.add("snout", (-sw / 2.0, 0.5, hd_ / 2.0, sw / 2.0, 0.5 + sh, hd_ / 2.0 + sl), tag="snout")
    arms, legs = [], []
    for side, name in ((1, "arm_l"), (-1, "arm_r")):
        bone = b.bone(name, bone_body, (side * (tw / 2.0 + at_ / 2.0 + arm_out), th / 2.0 - 1.0, 0), arm_rest)
        p = b.part(name, bone)
        p.add("arm", (-at_ / 2.0, -al + 1.0, -at_ / 2.0, at_ / 2.0, 1.0, at_ / 2.0), tag="arm")
        arms.append(bone)
    for side, name in ((1, "leg_l"), (-1, "leg_r")):
        bone = b.bone(name, bone_body, (side * (tw / 2.0 - lt / 2.0 - 0.25), -th / 2.0 + 0.5, 0))
        p = b.part(name, bone)
        p.add("leg", (-lt / 2.0, -ll - 0.5, -lt / 2.0, lt / 2.0, 0.5, lt / 2.0), tag="leg", mat=2)
        legs.append(bone)
    b.roles["arms"] = arms
    b.roles["legs"] = legs
    b.body_half = th / 2.0
    b.middle = body_y
    b.top = body_y + th / 2.0 + hh_ + 7
    return b


# ------------------------------------------------------------------------------------------------ blob
def blob(sid, size=12, core=6, ppb=32, alpha=150):
    """A bouncing jelly: a see-through outer cube that squashes about its feet, a solid core that bobs inside."""
    b = Body(sid, "BOUNCE", ppb)
    h = size / 2.0
    bone_body = b.bone("body", None, (0, h, 0))
    b.roles["body"] = bone_body
    b.roles["head"] = bone_body
    core_bone = b.bone("core", bone_body, (0, -h * 0.15, 0))
    cp = b.part("core", core_bone)
    c = core / 2.0
    cp.add("core", (-c, -c, -c, c, c, c), tag="core", mat=1)
    b.roles["orbit"] = [core_bone]
    outer = b.part("torso", bone_body, shadow=True, view=0.8)
    outer.add("skull", (-h, -h, -h, h, h, h), tag="jelly", alpha=alpha)
    b.body_half = h
    b.middle = h
    b.top = size + 7
    return b


# ------------------------------------------------------------------------------------------------ spider
def spider(sid, abdomen=(10, 7, 10), head=(7, 5, 6), leg_len=9, ppb=32):
    """Eight legs in four pairs (front to back, left then right), a fat abdomen behind a small head."""
    b = Body(sid, "SCUTTLE", ppb)
    aw, ah, al = abdomen
    hw_, hh_, hl_ = head
    body_y = 4.5 + ah / 2.0 - 1.0
    bone_body = b.bone("body", None, (0, body_y, 0))
    b.roles["body"] = bone_body
    t = b.part("torso", bone_body, shadow=True)
    t.add("abdomen", (-aw / 2.0, -ah / 2.0, -al - 1.0, aw / 2.0, ah / 2.0, -1.0), tag="abdomen")
    t.add("thorax", (-hw_ / 2.0 + 0.5, -hh_ / 2.0, -2.0, hw_ / 2.0 - 0.5, hh_ / 2.0 - 0.5, 3.0), tag="thorax")
    bone_head = b.bone("head", bone_body, (0, -0.5, 2.5))
    b.roles["head"] = bone_head
    h = b.part("head", bone_head)
    h.add("skull", (-hw_ / 2.0, -hh_ / 2.0, 0, hw_ / 2.0, hh_ / 2.0, hl_))
    legs = []
    for i, z in enumerate((2.5, 0.8, -0.9, -2.6)):
        for side, sname in ((1, "l"), (-1, "r")):
            yaw = (28, 9, -9, -28)[i] * side
            bone = b.bone("leg_%s%d" % (sname, i), bone_body, (side * (hw_ / 2.0 - 0.5), -0.5, z), (0, yaw, 0))
            p = b.part("leg_%s%d" % (sname, i), bone, tier=0 if i in (0, 3) else 1)
            x0, x1 = (0, leg_len * 0.55) if side > 0 else (-leg_len * 0.55, 0)
            p.add("upper", (x0, 0, -0.5, x1, 1, 0.5), tag="leg", mat=2, rot=("z", 22.5 * side, (0, 0, 0)))
            k0, k1 = (x1 - 0.2, x1 + 1.0) if side > 0 else (x0 - 1.0, x0 + 0.2)
            kx = (leg_len * 0.55) * 0.92 * side
            ky = (leg_len * 0.55) * 0.38
            p.add("lower", (kx - 0.5, ky - body_y + 0.2, -0.5, kx + 0.5, ky + 0.6, 0.5), tag="leg", mat=2)
            legs.append(bone)
    b.roles["legs"] = legs
    b.body_half = ah / 2.0
    b.middle = body_y
    b.top = body_y + ah / 2.0 + 7
    return b


# ------------------------------------------------------------------------------------------------ shell
def shelled(sid, shell=(14, 7, 16), head=(6, 5, 6), leg=(4, 3), ppb=32, tail=3):
    """Low crawlers under a dome: turtles and armadillos. The head pokes in and out, four legs row."""
    b = Body(sid, "CRAWL", ppb)
    sw, sh, sl = shell
    body_y = leg[0] - 1.0 + sh / 2.0
    bone_body = b.bone("body", None, (0, body_y, 0))
    b.roles["body"] = bone_body
    t = b.part("torso", bone_body, shadow=True)
    t.add("belly", (-sw / 2.0 + 1, -sh / 2.0, -sl / 2.0 + 1, sw / 2.0 - 1, -sh / 2.0 + 2, sl / 2.0 - 1), tag="belly", mat=1)
    t.add("shell", (-sw / 2.0, -sh / 2.0 + 1.5, -sl / 2.0, sw / 2.0, sh / 2.0 - 1.5, sl / 2.0), tag="shell")
    t.add("dome", (-sw / 2.0 + 2, sh / 2.0 - 1.5, -sl / 2.0 + 2, sw / 2.0 - 2, sh / 2.0, sl / 2.0 - 2), tag="shell")
    hw_, hh_, hl_ = head
    bone_head = b.bone("head", bone_body, (0, -sh / 2.0 + 1.5 + hh_ / 2.0, sl / 2.0 - 1.5))
    b.roles["head"] = bone_head
    h = b.part("head", bone_head)
    h.add("skull", (-hw_ / 2.0, -hh_ / 2.0, 0, hw_ / 2.0, hh_ / 2.0, hl_))
    legs = []
    ll, lt = leg
    for name, sx, sz in (("leg_fl", 1, 1), ("leg_fr", -1, 1), ("leg_bl", 1, -1), ("leg_br", -1, -1)):
        bone = b.bone(name, bone_body, (sx * (sw / 2.0 - 1.0), -sh / 2.0 + 1.5, sz * (sl / 2.0 - 3.0)))
        p = b.part(name, bone)
        p.add("leg", (-lt / 2.0 + sx * 1.0, -ll + 0.5, -lt / 2.0, lt / 2.0 + sx * 1.0, 0.5, lt / 2.0), tag="leg", mat=2)
        legs.append(bone)
    b.roles["legs"] = legs
    if tail:
        bone_tail = b.bone("tail", bone_body, (0, -sh / 2.0 + 2.0, -sl / 2.0 + 0.5))
        tp = b.part("tail", bone_tail, tier=1)
        tp.add("tail", (-1.0, -1.0, -tail, 1.0, 1.0, 0.5), tag="tail", mat=2)
        b.roles["tail"] = [bone_tail]
    b.body_half = sh / 2.0
    b.middle = body_y
    b.top = body_y + sh / 2.0 + 7
    return b


# ------------------------------------------------------------------------------------------------ slug
def slug(sid, head=(9, 8, 8), segs=3, seg=(8, 6, 6), ppb=32, taper=1.0):
    """A soft crawler in segments that follow the head in a wave."""
    b = Body(sid, "SLITHER", ppb)
    hw_, hh_, hl_ = head
    bone_body = b.bone("body", None, (0, hh_ / 2.0, 2.0))
    b.roles["body"] = bone_body
    b.roles["head"] = bone_body
    h = b.part("head", bone_body, shadow=True)
    h.add("skull", (-hw_ / 2.0, -hh_ / 2.0, -hl_ / 2.0, hw_ / 2.0, hh_ / 2.0, hl_ / 2.0))
    out = []
    z = 2.0 - hl_ / 2.0
    w, hgt, ln = seg
    for i in range(segs):
        bone = b.bone("seg%d" % i, None, (0, hgt / 2.0, z - ln / 2.0 + 0.5))
        p = b.part("seg%d" % i, bone, tier=0 if i == 0 else 1)
        p.add("seg", (-w / 2.0, -hgt / 2.0, -ln / 2.0, w / 2.0, hgt / 2.0, ln / 2.0), tag="seg")
        out.append(bone)
        z -= ln - 1.0
        w, hgt = max(2.0, w - taper), max(2.0, hgt - taper)
    b.roles["segments"] = out
    b.body_half = hh_ / 2.0
    b.middle = hh_ / 2.0
    b.top = hh_ + 7
    return b


# ------------------------------------------------------------------------------------------------ mushroom folk
def shroom(sid, stem=(7, 7, 6), cap=(14, 6, 14), leg=(2, 2), arm=(4, 2), ppb=32):
    """A stem on two small feet under a wide cap: waddles, rocks from side to side."""
    b = Body(sid, "WADDLE", ppb)
    sw, sh, sd = stem
    ll, lt = leg
    body_y = ll + sh / 2.0
    bone_body = b.bone("body", None, (0, body_y, 0))
    b.roles["body"] = bone_body
    t = b.part("torso", bone_body, shadow=True)
    t.add("skull", (-sw / 2.0, -sh / 2.0, -sd / 2.0, sw / 2.0, sh / 2.0, sd / 2.0), tag="stem")
    cw, ch, cd = cap
    bone_head = b.bone("head", bone_body, (0, sh / 2.0 - 0.5, 0))
    b.roles["head"] = bone_head
    h = b.part("head", bone_head)
    h.add("gills", (-cw / 2.0 + 1.5, -0.5, -cd / 2.0 + 1.5, cw / 2.0 - 1.5, 0.5, cd / 2.0 - 1.5), tag="gills", mat=1)
    h.add("cap", (-cw / 2.0, 0.5, -cd / 2.0, cw / 2.0, ch - 1.5, cd / 2.0), tag="cap", mat=3)
    h.add("crown", (-cw / 2.0 + 2, ch - 1.5, -cd / 2.0 + 2, cw / 2.0 - 2, ch, cd / 2.0 - 2), tag="cap", mat=3)
    legs, arms = [], []
    for side, name in ((1, "leg_l"), (-1, "leg_r")):
        bone = b.bone(name, bone_body, (side * (sw / 2.0 - lt / 2.0 - 0.5), -sh / 2.0 + 0.5, 0))
        p = b.part(name, bone)
        p.add("leg", (-lt / 2.0, -ll - 0.5, -lt / 2.0, lt / 2.0, 0.5, lt / 2.0 + 1.0), tag="leg", mat=2)
        legs.append(bone)
    al, at_ = arm
    for side, name in ((1, "arm_l"), (-1, "arm_r")):
        bone = b.bone(name, bone_body, (side * (sw / 2.0), 0.5, 0))
        p = b.part(name, bone, tier=1)
        x0, x1 = (0, at_) if side > 0 else (-at_, 0)
        p.add("arm", (x0, -al, -at_ / 2.0, x1, 0.5, at_ / 2.0), tag="arm")
        arms.append(bone)
    b.roles["legs"] = legs
    b.roles["arms"] = arms
    b.body_half = sh / 2.0
    b.middle = body_y
    b.top = body_y + sh / 2.0 + ch + 7
    return b


# ------------------------------------------------------------------------------------------------ spirit / floater
def floater(sid, skeleton, body=(8, 9, 7), head=None, wisps=3, wisp=(2, 6), arms=None, ppb=32, wisp_alpha=255,
            wisp_spread=None):
    """Things that hang in the air: a body about the anchor, an optional head on top, wisps (or tentacles) that
    trail below and sway, optional little arms. Orbiting motes are added by the species (``orbiter``).

    Materials: 0 body, 1 light, 2 dark, 3 extra / glow.
    """
    b = Body(sid, skeleton, ppb)
    bw, bh, bd = body
    bone_body = b.bone("body", None, (0, 0, 0))
    b.roles["body"] = bone_body
    t = b.part("torso", bone_body, shadow=True)
    t.add("skull" if head is None else "torso", (-bw / 2.0, -bh / 2.0, -bd / 2.0, bw / 2.0, bh / 2.0, bd / 2.0))
    if head is not None:
        hw_, hh_, hd_ = head
        bone_head = b.bone("head", bone_body, (0, bh / 2.0 - 0.5, 0.5))
        b.roles["head"] = bone_head
        h = b.part("head", bone_head)
        h.add("skull", (-hw_ / 2.0, 0, -hd_ / 2.0, hw_ / 2.0, hh_, hd_ / 2.0))
    else:
        b.roles["head"] = bone_body
    tent = []
    ww, wl = wisp
    spread = wisp_spread if wisp_spread is not None else max(0.0, bw / 2.0 - ww / 2.0 - 0.5)
    for i in range(wisps):
        if wisps == 1:
            x, z = 0.0, 0.0
        else:
            a = 2.0 * math.pi * i / wisps + (math.pi / wisps if wisps % 2 == 0 else math.pi / 2.0)
            x, z = math.cos(a) * spread, math.sin(a) * spread * (bd / float(bw))
        bone = b.bone("wisp%d" % i, bone_body, (x, -bh / 2.0 + 0.5, z))
        p = b.part("wisp%d" % i, bone, tier=1)
        p.add("wisp", (-ww / 2.0, -wl, -ww / 2.0, ww / 2.0, 0.5, ww / 2.0), tag="wisp", alpha=wisp_alpha)
        p.add("wisptip", (-ww / 2.0 + 0.5, -wl - 2.0, -ww / 2.0 + 0.5, ww / 2.0 - 0.5, -wl, ww / 2.0 - 0.5), tag="wisp",
              alpha=wisp_alpha)
        tent.append(bone)
    b.roles["tentacles"] = tent
    if arms:
        al, at_ = arms
        out = []
        for side, name in ((1, "arm_l"), (-1, "arm_r")):
            bone = b.bone(name, bone_body, (side * (bw / 2.0), bh / 2.0 - 2.0, 0))
            p = b.part(name, bone, tier=1)
            x0, x1 = (0, at_) if side > 0 else (-at_, 0)
            p.add("arm", (x0, -al, -at_ / 2.0, x1, 0.5, at_ / 2.0), tag="arm")
            out.append(bone)
        b.roles["arms"] = out
    b.body_half = bh / 2.0
    b.middle = 0
    b.top = bh / 2.0 + (head[1] if head else 0) + 7
    return b


def orbiter(b, count, radius, y=0.0, size=(2, 2, 2), tag="mote", mat=3, bright=True, tier=1, alpha=255, name="mote",
            tall=None, parent=None):
    """Motes that circle the body (crystals, petals, blaze rods): one bone each on a ring of ``radius`` pp."""
    root = parent if parent is not None else b.roles["body"]
    bones = list(b.roles.get("orbit", []))
    sx, sy, sz = size
    for i in range(count):
        a = 2.0 * math.pi * i / count
        yy = y[i % len(y)] if isinstance(y, (list, tuple)) else y
        bone = b.bone("%s%d" % (name, i), root, (math.cos(a) * radius, yy, math.sin(a) * radius))
        p = b.part("%s%d" % (name, i), bone, tier=tier, bright=bright)
        p.add(tag, (-sx / 2.0, -(tall or sy) / 2.0, -sz / 2.0, sx / 2.0, (tall or sy) / 2.0, sz / 2.0), tag=tag, mat=mat,
              alpha=alpha)
        bones.append(bone)
    b.roles["orbit"] = bones
    return bones


# ------------------------------------------------------------------------------------------------ fish
def fish(sid, body=(5, 8, 14), tail_segs=1, tail=(1, 7, 5), ppb=32, dorsal=3, side_fins=3, skeleton="SWIM",
         peduncle=(3, 4, 4)):
    """Swimmers: a body about the anchor, a tail that beats sideways (one or two segments and the fin), fins.

    body = (width, height, length); tail = (thickness, height, length) of the tail fin. Materials: 0 body,
    1 belly, 2 fins / dark, 3 extra.
    """
    b = Body(sid, skeleton, ppb)
    bw, bh, bl = body
    bone_body = b.bone("body", None, (0, 0, 0))
    b.roles["body"] = bone_body
    b.roles["head"] = bone_body
    t = b.part("torso", bone_body, shadow=True)
    t.add("skull", (-bw / 2.0, -bh / 2.0, -bl / 2.0, bw / 2.0, bh / 2.0, bl / 2.0), tag="body")
    if dorsal:
        t.add("dorsal", (-0.5, bh / 2.0, -bl * 0.25, 0.5, bh / 2.0 + dorsal, bl * 0.2), tag="fin", mat=2)
    tails = []
    parent = bone_body
    z = -bl / 2.0 + 0.5
    pw, ph, pl = peduncle
    for i in range(tail_segs):
        bone = b.bone("tail%d" % i, parent, (0, 0, z))
        p = b.part("tail%d" % i, bone)
        p.add("stalk", (-pw / 2.0, -ph / 2.0, -pl, pw / 2.0, ph / 2.0, 0.5), tag="body")
        tails.append(bone)
        parent = bone
        z = -pl + 0.5
        pw, ph = max(1.0, pw - 1.0), max(2.0, ph - 1.0)
    tw, tfh, tl = tail
    bone = b.bone("tailfin", parent, (0, 0, z))
    p = b.part("tailfin", bone)
    p.add("fin", (-tw / 2.0, -tfh / 2.0, -tl, tw / 2.0, tfh / 2.0, 0.5), tag="tailfin", mat=2)
    tails.append(bone)
    b.roles["tail"] = tails
    fins = []
    if side_fins:
        for side, name in ((1, "fin_l"), (-1, "fin_r")):
            bone = b.bone(name, bone_body, (side * bw / 2.0, -bh * 0.2, bl * 0.12))
            fp = b.part(name, bone, tier=1)
            x0, x1 = (0, side_fins) if side > 0 else (-side_fins, 0)
            fp.add("fin", (x0, -0.5, -side_fins, x1, 0.5, 0.5), tag="fin", mat=2, rot=("z", -22.5 * side, (0, 0, 0)))
            fins.append(bone)
        b.roles["fins"] = fins
    b.body_half = bh / 2.0
    b.middle = 0
    b.top = bh / 2.0 + dorsal + 7
    return b


# ------------------------------------------------------------------------------------------------ squid
def squid(sid, mantle=(10, 13, 10), arms=8, arm=(2, 11), ppb=32):
    """A mantle that squeezes, a ring of arms below it that flare and trail."""
    b = Body(sid, "JET", ppb)
    mw, mh, md = mantle
    bone_body = b.bone("body", None, (0, 0, 0))
    b.roles["body"] = bone_body
    b.roles["head"] = bone_body
    t = b.part("torso", bone_body, shadow=True)
    t.add("skull", (-mw / 2.0, -mh / 2.0, -md / 2.0, mw / 2.0, mh / 2.0, md / 2.0), tag="mantle")
    t.add("crown", (-mw / 2.0 + 1.5, mh / 2.0, -md / 2.0 + 1.5, mw / 2.0 - 1.5, mh / 2.0 + 2.0, md / 2.0 - 1.5), tag="mantle")
    out = []
    aw, al = arm
    ring = mw / 2.0 - aw / 2.0 - 0.5
    for i in range(arms):
        a = 2.0 * math.pi * i / arms + math.pi / arms
        bone = b.bone("arm%d" % i, bone_body, (math.cos(a) * ring, -mh / 2.0 + 0.5, math.sin(a) * ring))
        p = b.part("arm%d" % i, bone, tier=0 if i % 2 == 0 else 1)
        p.add("arm", (-aw / 2.0, -al, -aw / 2.0, aw / 2.0, 0.5, aw / 2.0), tag="arm", mat=2)
        out.append(bone)
    b.roles["tentacles"] = out
    b.body_half = mh / 2.0
    b.middle = 0
    b.top = mh / 2.0 + 9
    return b


# ------------------------------------------------------------------------------------------------ dragon
class Drake:
    """Proportions of a western dragon, in pet pixels."""

    def __init__(self, **kw):
        self.chest = (12, 11, 20)            # width, height, length
        self.leg_h, self.leg_t = 9, 4
        self.neck = (5, 5, 8)                # two segments of this size
        self.neck_pitch = 42
        self.head = (11, 9, 10)
        self.snout = (8, 5, 8)
        self.jaw = (7, 2, 8)
        self.tail_segs, self.tail_seg = 5, (5, 5, 8)
        self.wing_in, self.wing_out, self.chord = 17, 19, 17
        self.horn = 5
        self.spines = True
        for k, v in kw.items():
            if not hasattr(self, k):
                raise TypeError("Drake has no %s" % k)
            setattr(self, k, v)


def drake(sid, d=None, ppb=32):
    """Four legs, two wings of two segments, a neck of two, a jawed head, a long tail with spines.

    Materials: 0 scales, 1 belly plates, 2 horns / claws / spines, 3 wing membrane, 4 glow.
    Parts: chest, neck0, neck1, head, jaw, leg_*, wing_l, wing_r, wing_l2, wing_r2, tail0.., spine0..
    """
    d = d or Drake()
    b = Body(sid, "DRAGON", ppb, dragon=True)
    cw, ch, cl = d.chest
    body_y = d.leg_h + ch / 2.0
    bone_body = b.bone("body", None, (0, body_y, 0))
    b.roles["body"] = bone_body
    b.roles["chest"] = bone_body
    chest = b.part("chest", bone_body, shadow=True)
    chest.add("torso", (-cw / 2.0, -ch / 2.0, -cl / 2.0, cw / 2.0, ch / 2.0, cl / 2.0), tag="torso")
    chest.add("plates", (-cw / 2.0 + 2, -ch / 2.0 - 1, -cl / 2.0 + 2, cw / 2.0 - 2, -ch / 2.0, cl / 2.0 - 1), tag="plates", mat=1)
    # neck: two segments rising to the head
    nw, nh, nl = d.neck
    n0 = b.bone("neck0", bone_body, (0, ch * 0.2, cl / 2.0 - 2.0), (d.neck_pitch, 0, 0))
    p = b.part("neck0", n0)
    p.add("neck", (-nw / 2.0 - 0.5, -nh / 2.0 - 0.5, 0, nw / 2.0 + 0.5, nh / 2.0 + 0.5, nl), tag="neck")
    p.add("plates", (-nw / 2.0 + 1, -nh / 2.0 - 1.5, 1, nw / 2.0 - 1, -nh / 2.0 - 0.5, nl), tag="plates", mat=1)
    n1 = b.bone("neck1", n0, (0, 0, nl - 1.0), (12, 0, 0))
    p = b.part("neck1", n1)
    p.add("neck", (-nw / 2.0, -nh / 2.0, 0, nw / 2.0, nh / 2.0, nl), tag="neck")
    p.add("plates", (-nw / 2.0 + 1, -nh / 2.0 - 1.0, 0, nw / 2.0 - 1, -nh / 2.0, nl), tag="plates", mat=1)
    b.roles["neck"] = [n0, n1]
    hw_, hh_, hl_ = d.head
    bone_head = b.bone("head", n1, (0, 0, nl - 0.5), (-(d.neck_pitch + 12), 0, 0))
    b.roles["head"] = bone_head
    head = b.part("head", bone_head)
    head.add("skull", (-hw_ / 2.0, -hh_ * 0.4, -hl_ * 0.45, hw_ / 2.0, hh_ * 0.6, hl_ * 0.55))
    sw, sh, sl = d.snout
    head.add("snout", (-sw / 2.0, -hh_ * 0.4 + 2.0, hl_ * 0.55, sw / 2.0, -hh_ * 0.4 + 2.0 + sh, hl_ * 0.55 + sl), tag="snout")
    top_, back_ = hh_ * 0.6, -hl_ * 0.45
    # brow ridges over the eyes, a small crest between them
    for side in (1, -1):
        x0, x1 = (hw_ / 2.0 - 2.5, hw_ / 2.0 + 0.5) if side > 0 else (-hw_ / 2.0 - 0.5, -hw_ / 2.0 + 2.5)
        head.add("brow%d" % side, (x0, top_ - 1.0, hl_ * 0.55 - 5.0, x1, top_ + 0.6, hl_ * 0.55 - 0.5), tag="brow")
    if d.horn:
        for side in (1, -1):
            x = side * (hw_ / 2.0 - 2.0)
            # swept back in two steps: a thick root, a thinner tip further back and higher
            head.add("horn%d" % side, (x - 1.0, top_ - 0.5, back_ - 3.0, x + 1.0, top_ + 1.5, back_ + 2.0), tag="horn", mat=2)
            head.add("horntip%d" % side, (x - 0.75, top_ + 1.0, back_ - d.horn - 1.5, x + 0.75, top_ + 2.5, back_ - 2.5),
                     tag="horn", mat=2)
            head.add("hornend%d" % side, (x - 0.5, top_ + 2.5, back_ - d.horn - 2.5, x + 0.5, top_ + 3.5, back_ - d.horn),
                     tag="horn", mat=2)
    jw, jh, jl = d.jaw
    bone_jaw = b.bone("jaw", bone_head, (0, -hh_ * 0.4 + 2.0, hl_ * 0.55 - 1.0))
    b.roles["jaw"] = bone_jaw
    jaw = b.part("jaw", bone_jaw, tier=1)
    jaw.add("jaw", (-jw / 2.0, -jh, 0, jw / 2.0, 0, jl), tag="jaw", mat=1)
    # legs
    legs = []
    t = d.leg_t / 2.0
    lx = cw / 2.0 - t + 1.0
    lz = cl / 2.0 - t - 1.5
    for name, sx, sz in (("leg_fl", 1, 1), ("leg_fr", -1, 1), ("leg_bl", 1, -1), ("leg_br", -1, -1)):
        bone = b.bone(name, bone_body, (sx * lx, -ch / 2.0 + 2.0, sz * lz))
        p = b.part(name, bone)
        p.add("thigh", (-t - 0.5, -d.leg_h * 0.5, -t - 0.5, t + 0.5, 2.0, t + 0.5), tag="leg")
        p.add("shin", (-t, -d.leg_h - 2.0 + 1.5, -t, t, -d.leg_h * 0.5, t), tag="leg")
        p.add("claws", (-t - 0.5, -d.leg_h - 2.0, -t + 1.0, t + 0.5, -d.leg_h - 2.0 + 1.5, t + 2.5), tag="claw", mat=2)
        legs.append(bone)
    b.roles["legs"] = legs
    # wings: inner arm + membrane, outer arm + membrane
    wings, outers = [], []
    for side, sname in ((1, "l"), (-1, "r")):
        bone = b.bone("wing_%s" % sname, bone_body, (side * (cw / 2.0 - 1.0), ch / 2.0 - 0.5, cl * 0.18))
        p = b.part("wing_%s" % sname, bone, view=1.4)
        x0, x1 = (0, d.wing_in) if side > 0 else (-d.wing_in, 0)
        p.add("arm", (x0, -1.0, 2.0, x1, 1.0, 4.0), tag="wingarm", mat=0)
        p.add("skin", (x0, -0.02, -d.chord + 3.0, x1, 0.0, 2.5), tag="membrane", mat=3, faces=("up", "down"))
        wings.append(bone)
        ob = b.bone("wing_%s2" % sname, bone, (side * d.wing_in, 0, 3.0))
        o = b.part("wing_%s2" % sname, ob, tier=1, view=1.4)
        x0, x1 = (0, d.wing_out) if side > 0 else (-d.wing_out, 0)
        o.add("arm", (x0, -0.75, -1.0, x1, 0.75, 0.75), tag="wingarm", mat=0)
        o.add("skin", (x0, -0.02, -d.chord + 1.0, x1, 0.0, -0.5), tag="membrane2", mat=3, faces=("up", "down"))
        o.add("claw", (x1 - 1.0 if side > 0 else x0, -0.75, 0.75, x1 if side > 0 else x0 + 1.0, 0.75, 2.5), tag="claw", mat=2)
        outers.append(ob)
    b.roles["wings"] = wings + outers
    # tail
    tails = []
    parent = bone_body
    tw, th, tl = d.tail_seg
    pos = (0, ch * 0.1, -cl / 2.0 + 1.5)
    for i in range(d.tail_segs):
        bone = b.bone("tail%d" % i, parent, pos, (-6 if i == 0 else 0, 0, 0))
        p = b.part("tail%d" % i, bone, tier=0 if i < 2 else 1)
        p.add("tail", (-tw / 2.0, -th / 2.0, -tl, tw / 2.0, th / 2.0, 0.5), tag="tail")
        if d.spines:
            p.add("spine", (-0.5, th / 2.0, -tl * 0.7, 0.5, th / 2.0 + 1.5, -tl * 0.25), tag="spine", mat=2)
        tails.append(bone)
        parent = bone
        pos = (0, 0, -tl + 0.5)
        tw, th = max(1.5, tw - 1.0), max(1.5, th - 1.0)
    tip = b.part("tailtip", parent, tier=1)
    tip.add("blade", (-0.5, -2.5, -tl - 5.0, 0.5, 2.5, -tl + 0.5), tag="spine", mat=2)
    b.roles["tail"] = tails
    # spines along the back (they bristle when it breathes)
    if d.spines:
        spikes = []
        for i, z in enumerate((cl * 0.3, 0.0, -cl * 0.3)):
            bone = b.bone("spine%d" % i, bone_body, (0, ch / 2.0, z))
            p = b.part("spine%d" % i, bone, tier=1)
            p.add("spine", (-0.5, 0, -2.0, 0.5, 1.5, 1.5), tag="spine", mat=2)
            p.add("spinetip", (-0.5, 1.5, -2.0, 0.5, 3.0, -0.5), tag="spine", mat=2)
            spikes.append(bone)
        b.roles["spikes"] = spikes
    b.body_half = ch / 2.0
    b.middle = body_y
    b.top = body_y + ch / 2.0 + 16
    return b


# ------------------------------------------------------------------------------------------------ wyrm
def wyrm(sid, head=(11, 9, 11), snout=(7, 5, 8), segs=9, seg=(7, 7, 8), ppb=32, legs=True, taper=0.45):
    """An eastern dragon: a long body of segments that rides the air in a wave behind a jawed head.

    Materials: 0 scales, 1 belly, 2 horns / claws, 3 mane / fins, 4 glow.
    """
    b = Body(sid, "WYRM", ppb, dragon=True)
    hw_, hh_, hl_ = head
    bone_body = b.bone("body", None, (0, 0, 0))
    b.roles["body"] = bone_body
    bone_head = b.bone("head", bone_body, (0, 0.5, seg[2] * 0.5))
    b.roles["head"] = bone_head
    h = b.part("head", bone_head, shadow=True)
    h.add("skull", (-hw_ / 2.0, -hh_ * 0.45, -hl_ * 0.4, hw_ / 2.0, hh_ * 0.55, hl_ * 0.6))
    sw, sh, sl = snout
    h.add("snout", (-sw / 2.0, -hh_ * 0.45 + 2.0, hl_ * 0.6, sw / 2.0, -hh_ * 0.45 + 2.0 + sh, hl_ * 0.6 + sl), tag="snout")
    bone_jaw = b.bone("jaw", bone_head, (0, -hh_ * 0.45 + 2.0, hl_ * 0.6 - 1.0))
    b.roles["jaw"] = bone_jaw
    jaw = b.part("jaw", bone_jaw, tier=1)
    jaw.add("jaw", (-sw / 2.0 + 0.5, -2.0, 0, sw / 2.0 - 0.5, 0, sl + 0.5), tag="jaw", mat=1)
    out = []
    w, hgt, ln = seg
    z = seg[2] * 0.5 - hl_ * 0.4 + 1.0
    leg_bones = []
    for i in range(segs):
        bone = b.bone("seg%d" % i, None, (0, 0, z - ln / 2.0))
        p = b.part("seg%d" % i, bone, tier=0 if i < 4 else 1)
        p.add("seg", (-w / 2.0, -hgt / 2.0, -ln / 2.0, w / 2.0, hgt / 2.0, ln / 2.0), tag="seg")
        p.add("belly", (-w / 2.0 + 1.0, -hgt / 2.0 - 0.5, -ln / 2.0, w / 2.0 - 1.0, -hgt / 2.0, ln / 2.0), tag="belly", mat=1)
        p.add("fin", (-0.5, hgt / 2.0, -ln / 2.0 + 0.5, 0.5, hgt / 2.0 + max(1.5, 5.0 - i * 0.45), ln / 2.0 - 0.5), tag="mane", mat=3)
        if legs and i in (1, segs - 4):
            for side, sname in ((1, "l"), (-1, "r")):
                lb = b.bone("leg_%s%d" % (sname, i), bone, (side * (w / 2.0 - 0.5), -hgt / 2.0 + 1.0, 0))
                lp = b.part("leg_%s%d" % (sname, i), lb, tier=1)
                lp.add("leg", (-1.5, -5.0, -1.5, 1.5, 0.5, 1.5), tag="leg")
                lp.add("claw", (-2.0, -6.5, -1.5, 2.0, -5.0, 3.0), tag="claw", mat=2)
                leg_bones.append(lb)
        out.append(bone)
        z -= ln - 1.0
        w, hgt = max(2.0, w - taper), max(2.0, hgt - taper)
    last = out[-1]
    tp = b.part("tailfan", last, tier=1)
    tp.add("fan", (-0.5, -3.0, -ln / 2.0 - 4.0, 0.5, 3.0, -ln / 2.0 + 0.5), tag="mane", mat=3)
    tp.add("fan2", (-0.5, -5.5, -ln / 2.0 - 9.0, 0.5, 5.5, -ln / 2.0 - 4.0), tag="mane", mat=3)
    b.roles["segments"] = out
    if leg_bones:
        b.roles["legs"] = leg_bones
    b.body_half = seg[1] / 2.0
    b.middle = 0
    b.top = hh_ + 9
    return b


# ------------------------------------------------------------------------------------------------ eyes on the flanks
def side_eyes(cub, v, from_front, w=2, h=2, colour=INK, iris=None, shut=False, shut_c=None, shine=True):
    """Eyes on both flanks of a cuboid (fish, dragons): ``from_front`` texels behind its front edge, ``v`` from
    the top. With ``shut`` a closed line is drawn instead."""
    for d in ("east", "west"):
        if d not in cub.faces:
            continue
        f = cub.face(d)
        u0 = from_front if d == "east" else f.w - from_front - w
        if shut:
            f.rect_fill(u0, v + h - 1, u0 + w, v + h, shut_c or colour)
            continue
        f.rect_fill(u0, v, u0 + w, v + h, colour)
        if iris is not None:
            f.rect_fill(u0, v + h - 1, u0 + w, v + h, iris)
        if shine:
            f.px(u0 if d == "east" else u0 + w - 1, v, SHINE)


def blink_sides(b, part, cuboid, v, from_front, extra=None, **kw):
    """Side eyes on ``cuboid`` of ``part`` plus the blink look."""

    def face(p, shut):
        side_eyes(p.get(cuboid), v, from_front, shut=shut, **kw)
        if extra:
            extra(p, shut)

    blink(b, face, part)
