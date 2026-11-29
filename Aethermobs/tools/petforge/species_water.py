"""Wave 5: what swims. Fish (SWIM): cod, salmon, tropical fish, pufferfish, axolotl, guardian. Squid (JET): squid,
glow squid. And the dolphin (PORPOISE)."""
import math

import numpy as np

import kit
from kit import INK, SHINE, WHITE, eyes, closed_eyes
from kit2 import (patches, bands, tint, everything, mirrored, blink, fish, squid, side_eyes, blink_sides)
from forge import ramp, hx, hash01

FISH_PARTS = ("torso", "tail0", "tail1")


def ramps(b, *cols, noise=0.04):
    return [b.ramp(ramp(c, noise=noise)) for c in cols]


def _lips(colour):
    def paint(p, shut):
        f = p.get("skull").face("south")
        f.rect_fill(1, f.h - 2, f.w - 1, f.h - 1, colour)
    return paint


# ------------------------------------------------------------------------------------------------ plain fish
def cod():
    b = fish("cod", body=(4, 6, 13), tail_segs=1, tail=(1, 6, 4), dorsal=2, side_fins=3)
    back, belly, fin = ramps(b, "#8f7a52", "#efe4c8", "#6a5a3c", noise=0.06)
    tint(b, belly, lambda P: P.y < -0.8, parts=FISH_PARTS)
    patches(b, fin, scale=1.0, cut=0.84, seed=4, parts=FISH_PARTS, where=lambda P: P.y > -0.8)
    tint(b, belly, lambda P: (P.y > -0.6) & (P.y < 0.4) & (P.z < 4.0), parts=FISH_PARTS)
    torso = b.get("torso")
    torso.add("barbel", (-0.5, -4.5, 5.0, 0.5, -3.0, 6.0), tag="fin", mat=fin)
    blink_sides(b, "torso", "skull", 1, 1, w=2, h=2, extra=_lips(hx("#5a4a30")))
    return b


def salmon():
    b = fish("salmon", body=(4, 7, 16), tail_segs=1, tail=(1, 8, 5), dorsal=2, side_fins=3, peduncle=(3, 4, 5))
    back, belly, fin = ramps(b, "#5f8a80", "#f0e6e0", "#b84a3c", noise=0.05)
    red = b.ramp(ramp("#d8604e", noise=0.05))
    tint(b, red, lambda P: P.y < 1.2, parts=FISH_PARTS)
    tint(b, belly, lambda P: P.y < -1.8, parts=FISH_PARTS)
    patches(b, fin, scale=1.0, cut=0.9, seed=5, parts=FISH_PARTS, where=lambda P: P.y > 1.2)
    torso = b.get("torso")
    torso.add("jaw", (-1.5, -3.5, 8.0, 1.5, -2.0, 9.5), tag="jaw", mat=red)
    blink_sides(b, "torso", "skull", 2, 1, w=2, h=2, extra=_lips(hx("#8a3a30")))
    return b


def tropical_fish():
    b = fish("tropical_fish", body=(3, 8, 9), tail_segs=1, tail=(1, 7, 4), dorsal=3, side_fins=3, peduncle=(2, 3, 2))
    orange, white, dark = ramps(b, "#f58a24", "#fff6ea", "#2a1a14", noise=0.03)
    for z0 in (2.0, -2.5):
        tint(b, dark, lambda P, z0=z0: (P.z > z0 - 0.5) & (P.z < z0 + 2.5), parts=("torso",))
        tint(b, white, lambda P, z0=z0: (P.z > z0) & (P.z < z0 + 2.0), parts=("torso",))
    tint(b, orange, everything, tags=("fin", "tailfin"))
    tint(b, dark, lambda P: P.z < -11.5, tags=("tailfin",))
    tint(b, dark, lambda P: P.y > 6.2, tags=("fin",))
    blink_sides(b, "torso", "skull", 2, 0, w=2, h=2)
    return b


# ------------------------------------------------------------------------------------------------ pufferfish
def pufferfish():
    b = fish("pufferfish", body=(9, 9, 9), tail_segs=1, tail=(1, 4, 3), dorsal=0, side_fins=3, peduncle=(3, 3, 2))
    yellow, belly, fin = ramps(b, "#e8c83a", "#fbf6e2", "#c8922a", noise=0.04)
    spike = b.ramp(ramp("#f6ecc0", noise=0.0))
    tint(b, belly, lambda P: P.y < -1.0, parts=("torso",))
    patches(b, fin, scale=1.0, cut=0.88, seed=3, parts=("torso",), where=lambda P: P.y > 0.0)
    body = b.roles["body"]
    spikes = []
    for i, (ax, ay) in enumerate(((0, 1), (0, -1), (1, 0), (-1, 0))):
        bone = b.bone("spikes%d" % i, body, (ax * 4.5, ay * 4.5, 0))
        p = b.part("spikes%d" % i, bone, tier=1)
        for j, (u, w) in enumerate(((-2.5, -2.5), (2.5, -2.5), (0.0, 0.0), (-2.5, 2.5), (2.5, 2.5))):
            if ax:
                box = (min(0, ax * 1.5), u - 0.5, w - 0.5, max(0, ax * 1.5), u + 0.5, w + 0.5)
            else:
                box = (u - 0.5, min(0, ay * 1.5), w - 0.5, u + 0.5, max(0, ay * 1.5), w + 0.5)
            p.add("spike%d" % j, box, tag="spike", mat=spike)
        spikes.append(bone)
    b.roles["spikes"] = spikes

    def face(p, shut):
        f = p.get("skull").face("south")
        for u0 in (1, f.w - 3):
            if shut:
                f.rect_fill(u0, 3, u0 + 2, 4, hx("#6a4a14"))
            else:
                f.rect_fill(u0, 2, u0 + 2, 4, INK)
                f.px(u0 + (0 if u0 == 1 else 1), 2, SHINE)
        f.rect_fill(4, 5, 5, 6, hx("#a8641c"))

    blink(b, face, part="torso")
    return b


# ------------------------------------------------------------------------------------------------ axolotl
def axolotl():
    b = fish("axolotl", body=(6, 5, 10), tail_segs=1, tail=(1, 6, 6), dorsal=1, side_fins=0, peduncle=(3, 4, 5))
    pink, belly, gill = ramps(b, "#f4a8c4", "#fde0ea", "#d8527a", noise=0.03)
    tint(b, belly, lambda P: P.y < -1.4, parts=FISH_PARTS)
    tint(b, pink, everything, tags=("tailfin", "fin"))
    torso = b.get("torso")
    torso.add("head", (-4.5, -2.5, 4.5, 4.5, 3.0, 10.0), tag="head")
    for side in (1, -1):
        for i, (y, z) in enumerate(((3.0, 6.0), (1.5, 5.0), (0.0, 6.0))):
            x0, x1 = (4.5, 7.0 - i * 0.5) if side > 0 else (-7.0 + i * 0.5, -4.5)
            torso.add("gill%d_%d" % (side, i), (x0, y - 0.5, z - 0.5, x1, y + 0.5, z + 0.5), tag="gill", mat=gill)
    body = b.roles["body"]
    legs = []
    for name, sx, z in (("leg_fl", 1, 3.0), ("leg_fr", -1, 3.0), ("leg_bl", 1, -3.5), ("leg_br", -1, -3.5)):
        bone = b.bone(name, body, (sx * 3.0, -2.0, z))
        p = b.part(name, bone, tier=1)
        x0, x1 = (0, 3.0) if sx > 0 else (-3.0, 0)
        p.add("leg", (x0, -2.5, -1.0, x1, 0.5, 1.0), tag="leg")
        legs.append(bone)
    b.roles["legs"] = legs

    def face(p, shut):
        f = p.get("head").face("south")
        for u0 in (1, f.w - 2):
            if shut:
                f.px(u0, 2, hx("#8a3a5a"))
            else:
                f.px(u0, 1, INK)
                f.px(u0, 2, INK)
        for u in range(3, f.w - 3):
            f.px(u, 3, hx("#b84a72"))
        f.px(2, 2, hx("#b84a72"))
        f.px(f.w - 3, 2, hx("#b84a72"))

    blink(b, face, part="torso")
    return b


# ------------------------------------------------------------------------------------------------ guardian
def guardian():
    b = fish("guardian", body=(12, 12, 12), tail_segs=2, tail=(1, 8, 5), dorsal=0, side_fins=0, peduncle=(5, 5, 5))
    teal, light, dark = ramps(b, "#5f9a8f", "#a8d0c0", "#3a6a66", noise=0.06)
    orange = b.ramp(ramp("#e8843a", noise=0.04))
    patches(b, dark, scale=3.0, cut=0.6, seed=4, parts=FISH_PARTS)
    patches(b, light, scale=1.0, cut=0.9, seed=8, parts=FISH_PARTS)
    tint(b, orange, everything, tags=("tailfin",))
    body = b.roles["body"]
    spikes = []
    dirs = []
    for sx in (-1, 1):
        dirs.append((sx, 0, 0.3))
        dirs.append((sx, 0, -0.5))
    for sy in (-1, 1):
        dirs.append((0, sy, 0.3))
        dirs.append((0, sy, -0.5))
    dirs += [(0.7, 0.7, 0), (-0.7, 0.7, 0), (0.7, -0.7, 0), (-0.7, -0.7, 0)]
    for i, (dx, dy, dz) in enumerate(dirs):
        bone = b.bone("spike%d" % i, body, (dx * 6.0, dy * 6.0, dz * 6.0))
        p = b.part("spike%d" % i, bone, tier=1)
        if abs(dx) > abs(dy):
            p.add("spike", (min(0, dx * 5.0), -1.0, -1.0, max(0, dx * 5.0), 1.0, 1.0), tag="spike", mat=orange)
        elif abs(dy) > abs(dx):
            p.add("spike", (-1.0, min(0, dy * 5.0), -1.0, 1.0, max(0, dy * 5.0), 1.0), tag="spike", mat=orange)
        else:
            p.add("spike", (min(0, dx * 4.0), min(0, dy * 4.0), -1.0, max(0, dx * 4.0), max(0, dy * 4.0), 1.0), tag="spike",
                  mat=orange)
        spikes.append(bone)
    b.roles["spikes"] = spikes

    def face(p, shut):
        f = p.get("skull").face("south")
        f.rect_fill(3, 3, 9, 9, hx("#f2ead8"))
        if shut:
            f.rect_fill(3, 5, 9, 7, hx("#3a6a66"))
        else:
            f.rect_fill(4, 4, 8, 8, hx("#d8402e"))
            f.rect_fill(5, 5, 7, 7, hx("#2a0f0c"))
            f.px(4, 4, hx("#ffb0a0"))
        f.rect_fill(3, 2, 9, 3, hx("#2f5a56"))

    blink(b, face, part="torso")
    return b


# ------------------------------------------------------------------------------------------------ squid
def _squid(sid, body_c, arm_c, glow):
    b = squid(sid, mantle=(10, 13, 10), arms=8, arm=(2, 11))
    body, light, arm = ramps(b, body_c, kit.lighter(hx(body_c), 0.45), arm_c, noise=0.05)
    if glow:
        spark = b.ramp(ramp("#bffff0", noise=0.0))
        patches(b, spark, scale=1.0, cut=0.9, seed=5, parts=("torso",) + tuple("arm%d" % i for i in range(8)))
        b.get("torso").bright = True
        for i in range(8):
            b.get("arm%d" % i).bright = True
    else:
        patches(b, light, scale=2.0, cut=0.82, seed=5, parts=("torso",))
    tint(b, light, lambda P: P.y < -17.0, tags=("arm",))

    def face(p, shut):
        f = p.get("skull").face("south")
        for u0 in (1, f.w - 3):
            if shut:
                f.rect_fill(u0, 9, u0 + 2, 10, hx("#10182a"))
            else:
                f.rect_fill(u0, 8, u0 + 2, 11, hx("#0c1220"))
                f.px(u0 + (0 if u0 == 1 else 1), 8, SHINE)

    blink(b, face, part="torso")
    return b


def squid_():
    return _squid("squid", "#3a4f6e", "#2a3a54", False)


def glow_squid():
    return _squid("glow_squid", "#2fb8a8", "#1f8a8a", True)


# ------------------------------------------------------------------------------------------------ dolphin
def dolphin():
    b = fish("dolphin", body=(7, 7, 16), tail_segs=2, tail=(9, 1, 5), dorsal=0, side_fins=4, skeleton="PORPOISE",
             peduncle=(5, 5, 5))
    grey, belly, fin = ramps(b, "#7f9fb8", "#f1f6fa", "#5f7f9a", noise=0.035)
    tint(b, belly, lambda P: P.y < -1.2, parts=FISH_PARTS)
    torso = b.get("torso")
    torso.add("beak", (-2.0, -2.5, 8.0, 2.0, -0.5, 12.0), tag="beak")
    torso.add("melon", (-3.0, -0.5, 8.0, 3.0, 2.5, 9.5), tag="beak")
    tint(b, belly, lambda P: P.y < -1.4, tags=("beak",))
    for i, (z0, z1, h) in enumerate(((-3.0, 2.0, 2.0), (-3.0, 0.5, 3.5), (-3.0, -1.0, 5.0))):
        torso.add("dorsal%d" % i, (-0.5, 3.5 + (0 if i == 0 else h - 1.5), z0, 0.5, 3.5 + h, z1), tag="fin", mat=fin)

    def smile(p, shut):
        c = p.get("beak")
        for d in ("east", "west"):
            f = c.face(d)
            for u in range(f.w):
                f.px(u, 1, hx("#4a657f"))

    blink_sides(b, "torso", "skull", 2, 1, w=2, h=2, extra=smile)
    return b


def all_bodies():
    return [cod(), salmon(), tropical_fish(), pufferfish(), axolotl(), guardian(), squid_(), glow_squid(), dolphin()]
