"""Shared building blocks for PetForge species: colours, face decals (eyes, noses), cut-out shapes, and the body
templates the species files start from (quadruped, hopper, bird, insect, ...).

Templates give every species the bones the gaits expect and sensible, well-proportioned cuboids; a species file
then says what makes the animal that animal: its coat, its face, its ears, a ruff, a tail tip.
"""
import math

import numpy as np

from forge import Body, Ramp, ramp, hx

# ------------------------------------------------------------------------------------------------ colours
INK = hx("#1b1622")            # the darkest line colour: eyes, noses, claws (never pure black)
INK_SOFT = hx("#2e2536")
WHITE = hx("#ffffff")
SHINE = hx("#fdfdff")
BLUSH = hx("#f29cae")
PINK = hx("#f5b4c0")
CLAW = hx("#e8e0d0")


def darker(c, k=0.7):
    return tuple(int(round(v * k)) for v in c)


def lighter(c, k=0.3):
    return tuple(int(round(v + (255 - v) * k)) for v in c)


def mix(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


# ------------------------------------------------------------------------------------------------ decals
def eye(face, u, v, w=2, h=2, iris=None, lid=None, shine=True, flip=False):
    """An eye with its top-left texel at (u, v): dark, one bright texel in the upper corner, an iris row when it
    is tall enough. ``flip`` puts the shine on the right (the eye on the other side of the face)."""
    for dv in range(h):
        for du in range(w):
            c = INK
            if iris is not None and h >= 3 and dv == h - 1:
                c = iris
            if iris is not None and h == 2 and w >= 3 and dv == 1 and 0 < du < w - 1:
                c = iris
            face.px(u + du, v + dv, c)
    if shine:
        face.px(u + (w - 1 if flip else 0), v, SHINE)
    if lid is not None:
        for du in range(w):
            face.px(u + du, v - 1, lid)


def eyes(face, v, inset, w=2, h=2, iris=None, lid=None, shine=True):
    """A pair of eyes, mirrored about the middle of the face; ``inset`` texels from the left / right edge."""
    eye(face, inset, v, w, h, iris, lid, shine, flip=False)
    eye(face, face.w - inset - w, v, w, h, iris, lid, shine, flip=True)


def closed_eyes(face, v, inset, w=2, happy=False, colour=INK):
    """Eyes shut: a line; ``happy`` bends it into a little arc."""
    for side in (0, 1):
        u0 = inset if side == 0 else face.w - inset - w
        for du in range(w):
            up = 1 if happy and (du == 0 or du == w - 1) and w >= 3 else 0
            face.px(u0 + du, v + up, colour)


def nose(face, v, w=2, h=1, colour=INK):
    u0 = (face.w - w) // 2
    face.rect_fill(u0, v, u0 + w, v + h, colour)


def cut_triangle(face, apex="up", lean=0.0):
    """Cuts a face down to a triangle (pointed ears, fins): everything outside becomes clear."""
    w, h = face.w, face.h
    for v in range(h):
        t = (v + 0.5) / h
        if apex == "up":
            half = t * w / 2.0
            mid = w / 2.0 + lean * (1 - t) * w
        else:
            half = (1 - t) * w / 2.0
            mid = w / 2.0 + lean * t * w
        for u in range(w):
            if abs(u + 0.5 - mid) > half + 0.25:
                face.clear(u, v)


def cut_round(face, rx=None, ry=None, cx=None, cy=None):
    """Cuts a face down to an ellipse (round ears, wings, lily pads)."""
    w, h = face.w, face.h
    cx = w / 2.0 if cx is None else cx
    cy = h / 2.0 if cy is None else cy
    rx = w / 2.0 if rx is None else rx
    ry = h / 2.0 if ry is None else ry
    for v in range(h):
        for u in range(w):
            if ((u + 0.5 - cx) / rx) ** 2 + ((v + 0.5 - cy) / ry) ** 2 > 1.0:
                face.clear(u, v)


def cut_mask(face, rows):
    """Cuts by a picture: rows of text, '.' = clear, anything else stays. Rows are stretched to the face."""
    w, h = face.w, face.h
    for v in range(h):
        row = rows[min(len(rows) - 1, int(v * len(rows) / h))]
        for u in range(w):
            ch = row[min(len(row) - 1, int(u * len(row) / w))]
            if ch == ".":
                face.clear(u, v)


def both(cub, a, b, fn):
    """Runs fn(face, mirrored) on two opposite faces of a thin cuboid (front and back of an ear, a wing)."""
    if a in cub.faces:
        fn(cub.faces[a], False)
    if b in cub.faces:
        fn(cub.faces[b], True)


def stepped(part, name, rows, x=0.0, y=0.0, z0=-0.5, z1=0.5, tag=None, mat=0, rot=None, tags=None, faces=None):
    """A shape that narrows in steps (ears, horns, tufts): ``rows`` are (width, shift) per pixel row from the
    bottom; equal neighbours become one cuboid. ``tags``: {row index: tag} to name rows (an ear's dark tip)."""
    out = []
    i = 0
    while i < len(rows):
        j = i
        t = (tags or {}).get(i, tag)
        while j + 1 < len(rows) and rows[j + 1] == rows[i] and (tags or {}).get(j + 1, tag) == t:
            j += 1
        w, shift = rows[i]
        kw = {"tag": t or name, "mat": mat, "rot": rot}
        if faces:
            kw["faces"] = faces
        out.append(part.add("%s%d" % (name, len(out)), (x + shift - w / 2.0, y + i, z0, x + shift + w / 2.0, y + j + 1, z1),
                            **kw))
        i = j + 1
    return out


def clone_part(body, src, name, bone, **kw):
    """The same cuboids again as another part (a head with its eyes shut is the head, painted differently)."""
    part = body.part(name, bone, **kw)
    for c in src.cuboids:
        part.add(c.name, c.box, rot=c.rot, tag=c.tag, mat=c.mat, faces=tuple(c.faces.keys()), inflate=c.inflate,
                 alpha=c.alpha)
    return part


# ------------------------------------------------------------------------------------------------ quadruped
class Quad:
    """Proportions of a four-legged body, in pet pixels. Defaults: a small dog."""

    def __init__(self, **kw):
        self.len, self.wid, self.hei = 16, 8, 7          # torso
        self.leg_h, self.leg_t = 7, 3                    # legs: height, thickness
        self.leg_in = 0.5                                # legs sit this far inside the flank
        self.head = (10, 9, 8)                           # skull: width, height, depth
        self.head_up, self.head_fwd = 2.0, 0.0           # neck joint above the torso middle / in front of the chest
        self.snout = (5, 4, 4)                           # width, height, length (0 length = flat face)
        self.snout_drop = 0                              # the snout's underside below the skull's underside
        self.neck = 0                                    # length of a real neck (deer, horse, llama); 0 = none
        self.neck_pitch, self.neck_t = 55, 5
        self.tail = "bushy"                              # bushy, thin, curl, stub, hang, fluff, long, none
        self.tail_len, self.tail_t, self.tail_pitch = 12, 5, 12
        self.ears = "pointy"                             # pointy, round, floppy, tall, tuft, none
        self.ear_w, self.ear_h = 3, 5
        self.ruff = 0                                    # chest ruff: how far it stands out (0 = none)
        self.rump = 0                                    # a slightly bigger hind end (bears, pigs): extra texels
        for k, v in kw.items():
            if not hasattr(self, k):
                raise TypeError("Quad has no %s" % k)
            setattr(self, k, v)


def quad(sid, skeleton, q, ppb=32):
    """Bones and plain cuboids of a quadruped. Materials: 0 coat, 1 belly / light, 2 dark (legs, ear tips), 3 extra.

    Parts: torso (+ruff), head (skull, snout), ear_l, ear_r, leg_fl, leg_fr, leg_bl, leg_br, tail (+tail2).
    Returns the Body; the species paints and decorates it.
    """
    b = Body(sid, skeleton, ppb)
    hw, hh, hl = q.wid / 2.0, q.hei / 2.0, q.len / 2.0
    body_y = q.leg_h + hh
    bone_body = b.bone("body", None, (0, body_y, 0))
    b.roles["body"] = bone_body
    torso = b.part("torso", bone_body, shadow=True)
    torso.add("torso", (-hw, -hh, -hl, hw, hh, hl))
    if q.rump:
        torso.add("rump", (-hw - q.rump / 2.0, -hh, -hl - 0.5, hw + q.rump / 2.0, hh + q.rump / 2.0, -hl + q.len * 0.45))
    if q.ruff:
        torso.add("ruff", (-hw + 1, -hh - 1, hl - 4, hw - 1, hh - 2, hl + q.ruff), tag="ruff", mat=1)

    # head, with or without a real neck
    hx_, hy_, hz_ = q.head
    if q.neck > 0:
        bone_neck = b.bone("neck", bone_body, (0, hh * 0.4, hl - q.neck_t * 0.4), (q.neck_pitch, 0, 0))
        b.roles["neck"] = [bone_neck]
        neck = b.part("neck", bone_neck)
        t = q.neck_t / 2.0
        neck.add("neck", (-t, -t, 0, t, t, q.neck), tag="neck")
        bone_head = b.bone("head", bone_neck, (0, 0, q.neck), (-q.neck_pitch, 0, 0))
        base_y, base_z = -hy_ * 0.35, -hz_ * 0.35
    else:
        bone_head = b.bone("head", bone_body, (0, q.head_up, hl - 1 + q.head_fwd))
        base_y, base_z = -1.0, -2.0
    b.roles["head"] = bone_head
    head = b.part("head", bone_head)
    skull = head.add("skull", (-hx_ / 2.0, base_y, base_z, hx_ / 2.0, base_y + hy_, base_z + hz_))
    sw, sh, sl = q.snout
    if sl > 0:
        head.add("snout", (-sw / 2.0, base_y - q.snout_drop, base_z + hz_, sw / 2.0, base_y - q.snout_drop + sh,
                           base_z + hz_ + sl), tag="snout")
    # ears on their own bones (they flick)
    if q.ears != "none":
        top = base_y + hy_
        ex = hx_ / 2.0 - q.ear_w / 2.0 - 0.5
        ez = base_z + hz_ * 0.45
        ears = []
        for side, name in ((1, "ear_l"), (-1, "ear_r")):
            if q.ears == "floppy":
                bone = b.bone(name, bone_head, (side * (hx_ / 2.0), top - 1.5, ez))
                part = b.part(name, bone, tier=1)
                part.add("ear", (0 if side > 0 else -1, -q.ear_h, -q.ear_w / 2.0, 1 if side > 0 else 0, 0.5,
                                 q.ear_w / 2.0), tag="ear", mat=2)
            else:
                bone = b.bone(name, bone_head, (side * ex, top - 0.5, ez))
                part = b.part(name, bone, tier=1)
                part.add("ear", (-q.ear_w / 2.0, 0, -0.5, q.ear_w / 2.0, q.ear_h, 0.5), tag="ear",
                         rot=("z", -22.5 * side if q.ears in ("pointy", "tuft") else 0, (0, 0, 0)))
            ears.append(bone)
        b.roles["ears"] = ears
    # legs: FL, FR, BL, BR
    lx = hw - q.leg_t / 2.0 - q.leg_in
    lz = hl - q.leg_t / 2.0 - 1.0
    legs = []
    t = q.leg_t / 2.0
    for name, sx, sz in (("leg_fl", 1, 1), ("leg_fr", -1, 1), ("leg_bl", 1, -1), ("leg_br", -1, -1)):
        bone = b.bone(name, bone_body, (sx * lx, -hh + 1.0, sz * lz))
        part = b.part(name, bone)
        part.add("leg", (-t, -q.leg_h - 1.0, -t, t, 1.0, t), tag="leg", mat=2)
        legs.append(bone)
    b.roles["legs"] = legs
    # tail
    tails = []
    if q.tail != "none":
        tt = q.tail_t / 2.0
        bone_tail = b.bone("tail", bone_body, (0, hh * 0.45, -hl + 1.0), (-q.tail_pitch, 0, 0))
        tail = b.part("tail", bone_tail)
        tails.append(bone_tail)
        if q.tail in ("bushy", "long", "curl"):
            half = q.tail_len / 2.0
            tail.add("tail", (-tt, -tt, -half, tt, tt, 0.5), tag="tail")
            bend = {"bushy": -8, "long": 0, "curl": -55}[q.tail]
            bone_tip = b.bone("tail2", bone_tail, (0, 0, -half), (bend, 0, 0))
            tip = b.part("tail2", bone_tip, tier=1)
            grow = 0.5 if q.tail == "bushy" else -0.5
            tip.add("tail", (-tt - grow, -tt - grow, -half, tt + grow, tt + grow, 0.5), tag="tailtip")
            tails.append(bone_tip)
        elif q.tail == "stub":
            tail.add("tail", (-tt, -tt, -q.tail_len, tt, tt, 0.5), tag="tail")
        elif q.tail == "fluff":
            tail.add("tail", (-tt, -tt, -q.tail_len, tt, tt, 0.5), tag="tailtip", mat=1)
        else:   # thin, hang
            tail.add("tail", (-tt, -tt, -q.tail_len, tt, tt, 0.5), tag="tail")
        b.roles["tail"] = tails
    b.body_half = hh
    b.middle = body_y
    return b


def coat_rules(b, belly_below=None, belly=1, socks_below=None, socks=2, tail_tip=None, tip=1):
    """The usual coat: a lighter underside, dark feet, a tail tip. Heights in pp above the ground (rig space)."""

    @b.paint
    def _paint(P):
        if belly_below is not None and P.name in ("torso", "neck"):
            P.set(P.y < belly_below, belly)
        if socks_below is not None and P.name.startswith("leg_"):
            P.set(P.y >= socks_below, 0)
            P.set(P.y < socks_below, socks)
        if tail_tip is not None and P.tag == "tailtip":
            P.set(P.z < tail_tip, tip)
            P.set(P.z >= tail_tip, 0)
    return _paint


# ------------------------------------------------------------------------------------------------ hopper
def hopper(sid, body_w, body_h, body_l, head, foot_l, ppb=32, foot_w=3, foot_h=2, tail=None, skeleton="HOP"):
    """Rabbits, frogs, squirrels: a body that squashes about its feet, two long back feet that kick, a head.

    ``head`` = (width, height, depth). Parts: torso, head, leg_bl, leg_br (the back feet), tail when asked for.
    Materials: 0 coat, 1 belly / light, 2 dark.
    """
    b = Body(sid, skeleton, ppb)
    hw, hh, hl = body_w / 2.0, body_h / 2.0, body_l / 2.0
    body_y = foot_h + hh
    bone_body = b.bone("body", None, (0, body_y, 0))
    b.roles["body"] = bone_body
    torso = b.part("torso", bone_body, shadow=True)
    torso.add("torso", (-hw, -hh, -hl, hw, hh, hl))
    hx_, hy_, hz_ = head
    bone_head = b.bone("head", bone_body, (0, hh * 0.84, hl * 0.84))
    b.roles["head"] = bone_head
    part = b.part("head", bone_head)
    part.add("skull", (-hx_ / 2.0, -hy_ * 0.35, -hz_ * 0.4, hx_ / 2.0, hy_ * 0.65, hz_ * 0.6))
    if foot_l > 0:
        legs = []
        for side, name in ((1, "leg_bl"), (-1, "leg_br")):
            bone = b.bone(name, bone_body, (side * (hw - foot_w / 2.0 + 0.5), -hh, -hl * 0.36))
            leg = b.part(name, bone)
            leg.add("foot", (-foot_w / 2.0, -foot_h, -foot_l * 0.25, foot_w / 2.0, 0.5, foot_l * 0.75), tag="foot", mat=2)
            legs.append(bone)
        b.roles["legs"] = legs
    if tail:
        tw, th, tl, pitch = tail
        bone_tail = b.bone("tail", bone_body, (0, hh * 0.44, -hl + 0.5), (-pitch, 0, 0))
        tp = b.part("tail", bone_tail, tier=1)
        tp.add("tail", (-tw / 2.0, -th / 2.0, -tl, tw / 2.0, th / 2.0, 0.5), tag="tail", mat=1)
        b.roles["tail"] = [bone_tail]
    b.body_half = hh
    b.middle = body_y
    return b


# ------------------------------------------------------------------------------------------------ insect
def insect(sid, skeleton, body_w, body_h, body_l, head, wing_w, wing_l, four=False, ppb=32, wing_alpha=150):
    """Bees, butterflies, fairies: body centre on the anchor, a head, two or four flat wings that beat about z.

    Wings are flat planes painted from above and below; the species paints their pattern. Materials: 0 body,
    1 light, 2 dark, 3 wing.
    """
    b = Body(sid, skeleton, ppb)
    hw, hh, hl = body_w / 2.0, body_h / 2.0, body_l / 2.0
    bone_body = b.bone("body", None, (0, 0, 0))
    b.roles["body"] = bone_body
    torso = b.part("torso", bone_body, shadow=True)
    torso.add("torso", (-hw, -hh, -hl - body_l * 0.1, hw, hh, hl - body_l * 0.1))
    hx_, hy_, hz_ = head
    bone_head = b.bone("head", bone_body, (0, body_h * 0.2, hl - body_l * 0.1))
    b.roles["head"] = bone_head
    part = b.part("head", bone_head)
    part.add("skull", (-hx_ / 2.0, -hy_ / 2.0, -0.5, hx_ / 2.0, hy_ / 2.0, hz_ - 0.5))
    wings = []
    for side, name in ((1, "wing_l"), (-1, "wing_r")):
        bone = b.bone(name, bone_body, (side * hw * 0.6, hh, body_l * 0.05))
        w = b.part(name, bone, view=0.6)
        x0, x1 = (0, wing_w) if side > 0 else (-wing_w, 0)
        w.add("wing", (x0, 0, -wing_l * 0.7, x1, 0, wing_l * 0.3), tag="wing", mat=3, alpha=wing_alpha,
              faces=("up", "down"))
        wings.append(bone)
    if four:
        for side, name in ((1, "wing_l2"), (-1, "wing_r2")):
            bone = b.bone(name, bone_body, (side * hw * 0.6, hh * 0.8, -body_l * 0.2))
            w = b.part(name, bone, tier=1, view=0.5)
            ww, wl = wing_w * 0.72, wing_l * 0.7
            x0, x1 = (0, ww) if side > 0 else (-ww, 0)
            w.add("wing", (x0, 0, -wl * 0.8, x1, 0, wl * 0.2), tag="wing2", mat=3, alpha=wing_alpha,
                  faces=("up", "down"))
            wings.append(bone)
    b.roles["wings"] = wings
    b.body_half = hh
    b.middle = 0
    return b


# ------------------------------------------------------------------------------------------------ bird
def bird(sid, skeleton, body_w, body_h, body_l, head, span, chord, two_segment=True, tail_l=4, ppb=32):
    """Owls, hawks, parrots, bats: body centre on the anchor, a head, wings of one or two segments, a tail fan.

    Wings are thin slabs (1 px) so they read from every side. Materials: 0 body, 1 light (chest), 2 dark (wing
    tips), 3 extra.
    """
    b = Body(sid, skeleton, ppb)
    hw, hh, hl = body_w / 2.0, body_h / 2.0, body_l / 2.0
    bone_body = b.bone("body", None, (0, 0, 0))
    b.roles["body"] = bone_body
    torso = b.part("torso", bone_body, shadow=True)
    torso.add("torso", (-hw, -hh, -hl, hw, hh, hl))
    hx_, hy_, hz_ = head
    bone_head = b.bone("head", bone_body, (0, hh * 0.76, hl * 0.92))
    b.roles["head"] = bone_head
    part = b.part("head", bone_head)
    part.add("skull", (-hx_ / 2.0, -hy_ * 0.3, -hz_ * 0.55, hx_ / 2.0, hy_ * 0.7, hz_ * 0.45))
    inner = span * 0.52 if two_segment else span
    wings, outers = [], []
    for side, name in ((1, "wing_l"), (-1, "wing_r")):
        bone = b.bone(name, bone_body, (side * (hw - 0.5), hh * 0.44, 0.5))
        w = b.part(name, bone)
        x0, x1 = (0, inner) if side > 0 else (-inner, 0)
        w.add("wing", (x0, -0.5, -chord * 0.65, x1, 0.5, chord * 0.35), tag="wing", mat=0)
        wings.append(bone)
        if two_segment:
            outer = span - inner
            ob = b.bone(name + "2", bone, (side * inner, 0, 0))
            o = b.part(name + "2", ob, tier=1)
            x0, x1 = (0, outer) if side > 0 else (-outer, 0)
            o.add("wing", (x0, -0.5, -chord * 0.6, x1, 0.5, chord * 0.2), tag="wingtip", mat=2)
            outers.append(ob)
    b.roles["wings"] = wings + outers
    if tail_l > 0:
        bone_tail = b.bone("tail", bone_body, (0, -hh * 0.1, -hl), (6, 0, 0))
        t = b.part("tail", bone_tail, tier=1)
        t.add("tail", (-hw * 0.8, -0.5, -tail_l, hw * 0.8, 0.5, 0.5), tag="tail", mat=2)
        b.roles["tail"] = [bone_tail]
    b.body_half = hh
    b.middle = 0
    return b
