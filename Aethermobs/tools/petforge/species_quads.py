"""Wave 2: the four-legged ones. Runners (TROT): wolf, cat, ocelot, deer, goat, llama, horse, pig, boar, creeper.
Heavy walkers (AMBLE): cow, mooshroom, sheep, polar bear, panda, camel, sniffer."""
import numpy as np

import kit
from kit import INK, SHINE, WHITE, quad, Quad, coat_rules
from kit2 import (std_face, add_ears, patches, bands, tint, everything, mirrored, skull_of, blink)
from forge import ramp, hx, hash01

LEGS = ("leg_fl", "leg_fr", "leg_bl", "leg_br")


def ramps(b, *cols, noise=0.04):
    return [b.ramp(ramp(c, noise=noise)) for c in cols]


def by_of(q):
    return q.leg_h + q.hei / 2.0


# ------------------------------------------------------------------------------------------------ wolf
def wolf():
    q = Quad(len=16, wid=8, hei=8, leg_h=7, leg_t=3, head=(10, 9, 8), head_up=3.0, snout=(5, 4, 5),
             tail="bushy", tail_len=12, tail_t=5, tail_pitch=8, ears="none", ruff=2)
    b = quad("wolf", "TROT", q)
    grey, cream, dark = ramps(b, "#8b9099", "#ece8e0", "#454a55")
    pink = b.ramp(ramp("#d58a92", noise=0))
    by = by_of(q)
    base = by + q.head_up - 1.0
    coat_rules(b, belly_below=by - 1.5, belly=cream, socks_below=3.0, socks=cream, tail_tip=-18.0, tip=dark)
    tint(b, dark, lambda P: (P.y > by + 2.6) & (abs(P.x) < 3.1), parts=("torso",))
    tint(b, cream, lambda P: P.y < base + 2.4, tags=("snout",))
    tint(b, cream, lambda P: (P.y < base + 3.4) & (abs(P.x) > 1.6 + (P.y - base) * 0.9), tags=("skull",))
    tint(b, dark, lambda P: (P.y > base + 6.4) & (abs(P.x) < 2.2), tags=("skull",))
    add_ears(b, "pointy", w=4, h=5, mat=grey, tip=dark, inner=pink)
    std_face(b, eye=(2, 3), eye_v=2, inset=1, iris=hx("#e2a52a"), nose_wh=(3, 1))
    b.top = by + q.head_up + 9 + 5 + 6
    return b


# ------------------------------------------------------------------------------------------------ cats
def _cat(sid, coat_c, belly_c, mark_c, eye_c, spotted):
    q = Quad(len=13, wid=6, hei=6, leg_h=5, leg_t=2, head=(9, 8, 7), head_up=2.5, snout=(3, 2, 1),
             tail="long", tail_len=12, tail_t=2, tail_pitch=62, ears="none")
    b = quad(sid, "TROT", q)
    coat, cream, dark = ramps(b, coat_c, belly_c, mark_c)
    pink = b.ramp(ramp("#e9939f", noise=0))
    by = by_of(q)
    base = by + q.head_up - 1.0
    coat_rules(b, belly_below=by - 1.2, belly=cream, socks_below=1.8, socks=cream)
    if spotted:
        patches(b, dark, scale=2.0, cut=0.7, seed=5, parts=("torso",) + LEGS, where=lambda P: P.y > by - 1.6)
        bands(b, dark, "y", period=3.0, width=1.2, parts=("tail", "tail2"))
    else:
        bands(b, dark, "z", period=3.5, width=1.2, parts=("torso",), where=lambda P: P.y > by - 0.4)
        bands(b, dark, "y", period=3.0, width=1.2, parts=("tail", "tail2"))
        tint(b, dark, lambda P: (P.y > base + 5.8) & (np.mod(np.floor(P.x + 20), 2) == 0) & (abs(P.x) < 3), tags=("skull",))
    tint(b, cream, everything, tags=("snout",))
    tint(b, cream, lambda P: (P.y < base + 2.6) & (abs(P.x) < 3.2) & (P.z > 4), tags=("skull",))
    add_ears(b, "pointy", w=3, h=4, mat=coat, inner=pink, tip=dark if spotted else None, tip_rows=1)

    def whiskers(p, shut):
        skull = p.get("skull").face("south")
        for u in (0, skull.w - 1):
            skull.px(u, 5, hx("#fff6e8"))

    std_face(b, eye=(2, 3), eye_v=2, inset=1, iris=eye_c, nose_wh=(1, 1), nose_c=hx("#e58a9a"), extra=whiskers)
    b.top = by + q.head_up + 8 + 4 + 6
    return b


def cat():
    return _cat("cat", "#e8953a", "#fbead2", "#b9611e", hx("#7ac043"), False)


def ocelot():
    return _cat("ocelot", "#e9c05a", "#fbf3dc", "#5a3a1e", hx("#c9d43a"), True)


# ------------------------------------------------------------------------------------------------ deer
def deer():
    q = Quad(len=15, wid=7, hei=7, leg_h=10, leg_t=2, head=(8, 7, 7), snout=(4, 3, 4), neck=6, neck_pitch=62,
             neck_t=4, tail="fluff", tail_len=3, tail_t=3, tail_pitch=40, ears="none")
    b = quad("deer", "TROT", q)
    tan, cream, dark = ramps(b, "#b98450", "#f6ebd6", "#3d2b22")
    antler = b.ramp(ramp("#e9dcbd", noise=0.02))
    pink = b.ramp(ramp("#e3a1a0", noise=0))
    by = by_of(q)
    coat_rules(b, belly_below=by - 1.6, belly=cream, socks_below=1.8, socks=dark)
    patches(b, cream, scale=2.0, cut=0.86, seed=11, parts=("torso",), where=lambda P: P.y > by + 0.8)
    tint(b, cream, lambda P: P.z < -5.5, parts=("torso",))
    tint(b, cream, lambda P: P.y < by + 6.0, tags=("snout",))
    tint(b, cream, lambda P: (P.z > 0) & (P.y < by + 1.5), parts=("neck",))
    hw, bottom, back, top, front = skull_of(b)
    add_ears(b, "leaf", w=3, h=5, mat=tan, inner=pink, lean=45, dx=hw - 0.5, z=back + 2.0)
    head = b.get("head")
    mirrored(head, "beam", (1.5, top, back + 2.5, 2.5, top + 6.0, back + 3.5), tag="antler", mat=antler)
    mirrored(head, "tine1", (2.5, top + 2.0, back + 2.5, 4.5, top + 3.0, back + 3.5), tag="antler", mat=antler)
    mirrored(head, "tine1b", (4.5, top + 2.0, back + 2.5, 5.5, top + 4.5, back + 3.5), tag="antler", mat=antler)
    mirrored(head, "tine2", (1.5, top + 4.0, back + 3.5, 2.5, top + 5.0, back + 5.5), tag="antler", mat=antler)
    mirrored(head, "tine3", (2.5, top + 5.0, back + 2.5, 3.5, top + 7.5, back + 3.5), tag="antler", mat=antler)
    std_face(b, eye=(2, 3), eye_v=2, inset=0, iris=hx("#5a3418"), nose_wh=(2, 1))
    b.top = by + 26
    return b


# ------------------------------------------------------------------------------------------------ goat
def goat():
    q = Quad(len=14, wid=7, hei=7, leg_h=7, leg_t=2, head=(8, 7, 7), head_up=2.5, snout=(4, 3, 3),
             tail="stub", tail_len=3, tail_t=2, tail_pitch=55, ears="none")
    b = quad("goat", "TROT", q)
    white, cream, dark = ramps(b, "#ebe7dd", "#fbf8f0", "#5c5048")
    horn = b.ramp(ramp("#8a7458", noise=0.03))
    pink = b.ramp(ramp("#e3a1a0", noise=0))
    by = by_of(q)
    coat_rules(b, belly_below=by - 1.5, belly=cream, socks_below=1.6, socks=dark)
    hw, bottom, back, top, front = skull_of(b)
    add_ears(b, "side", w=2, h=4, mat=white, inner=pink, lean=0, z=back + 2.5)
    head = b.get("head")
    mirrored(head, "horn", (1.0, top - 0.5, back + 2.0, 2.5, top + 3.0, back + 3.5), tag="horn", mat=horn,
             rot=("x", -22.5, (1.75, top, back + 2.75)))
    mirrored(head, "horn2", (1.0, top + 2.0, back - 1.5, 2.5, top + 3.5, back + 1.5), tag="horn", mat=horn)
    mirrored(head, "horn3", (1.0, top + 0.5, back - 2.5, 2.5, top + 2.0, back - 1.0), tag="horn", mat=horn)
    head.add("beard", (-1.0, bottom - 3.0, front, 1.0, bottom, front + 1.5), tag="beard", mat=cream)
    head.add("beardtip", (-0.5, bottom - 4.5, front, 0.5, bottom - 3.0, front + 1.0), tag="beard", mat=cream)
    std_face(b, eye=(3, 2), eye_v=2, inset=0, iris=hx("#e8c84a"), nose_wh=(2, 1), nose_c=hx("#c98f8f"))
    b.top = by + 2.5 + 7 + 5 + 6
    return b


# ------------------------------------------------------------------------------------------------ llama
def llama():
    q = Quad(len=14, wid=9, hei=9, leg_h=8, leg_t=3, head=(7, 7, 7), snout=(4, 3, 3), neck=9, neck_pitch=75,
             neck_t=6, tail="stub", tail_len=3, tail_t=3, tail_pitch=30, ears="none")
    b = quad("llama", "TROT", q)
    wool, light, dark = ramps(b, "#eadfc6", "#fbf5e6", "#6a5444", noise=0.06)
    red = b.ramp(ramp("#c8443a", noise=0.02))
    teal = b.ramp(ramp("#2f8f8a", noise=0.02))
    gold = b.ramp(ramp("#e8b83a", noise=0.02))
    by = by_of(q)
    hh, hl = q.hei / 2.0, q.len / 2.0
    coat_rules(b, belly_below=by - 2.0, belly=light, socks_below=2.0, socks=dark)
    torso = b.get("torso")
    torso.add("blanket", (-q.wid / 2.0, -0.5, -4.0, q.wid / 2.0, hh, 4.0), tag="blanket", mat=red, inflate=0.35)
    bands(b, teal, "z", period=3.0, width=1.0, tags=("blanket",), parts=())
    tint(b, gold, lambda P: (abs(P.z) > 3.6) | (P.y < by - 0.4), tags=("blanket",))
    hw, bottom, back, top, front = skull_of(b)
    add_ears(b, "leaf", w=2, h=5, mat=wool, lean=0, dx=2.0, z=back + 1.5)
    head = b.get("head")
    head.add("tuft", (-2.5, top, back + 1.0, 2.5, top + 2.0, back + 4.5), tag="tuft", mat=light)
    tint(b, light, everything, tags=("snout",))
    std_face(b, eye=(2, 3), eye_v=2, inset=0, nose_wh=(2, 1), mouth=hx("#b9a892"))
    b.top = by + 28
    return b


# ------------------------------------------------------------------------------------------------ horse
def horse():
    q = Quad(len=20, wid=9, hei=9, leg_h=13, leg_t=3, head=(7, 8, 8), snout=(5, 5, 6), neck=9, neck_pitch=58,
             neck_t=5, tail="hang", tail_len=11, tail_t=3, tail_pitch=-62, ears="none")
    b = quad("horse", "TROT", q)
    brown, light, dark = ramps(b, "#8c5a34", "#f4ead8", "#33241d")
    by = by_of(q)
    coat_rules(b, socks_below=4.0, socks=light)
    tint(b, dark, lambda P: P.y < 1.3, parts=LEGS)
    tint(b, dark, everything, tags=("tail",))
    neck = b.get("neck")
    t = q.neck_t / 2.0
    neck.add("mane", (-1.0, t, -1.0, 1.0, t + 2.0, q.neck), tag="mane", mat=dark)
    neck.add("mane2", (-1.0, t + 2.0, 1.0, 1.0, t + 3.0, q.neck - 2.0), tag="mane", mat=dark)
    hw, bottom, back, top, front = skull_of(b)
    head = b.get("head")
    head.add("forelock", (-1.5, top, front - 3.5, 1.5, top + 1.5, front + 0.5), tag="mane", mat=dark)
    head.add("lock", (-1.0, top - 2.0, front, 1.0, top, front + 0.5), tag="mane", mat=dark)
    add_ears(b, "leaf", w=2, h=4, mat=brown, lean=0, dx=2.5, z=back + 1.5)
    tint(b, dark, lambda P: P.z > q.len / 2.0 + 14.5, tags=("snout",))

    def blaze(p, shut):
        skull = p.get("skull").face("south")
        mid = skull.w // 2
        for v in range(4, skull.h):
            skull.px(mid, v, hx("#f8f0e0"))
        up = p.get("snout").face("up")
        for v in range(up.h):
            up.px(up.w // 2, v, hx("#f8f0e0"))
        f = p.get("snout").face("south")
        f.px(1, 1, INK)
        f.px(f.w - 2, 1, INK)

    std_face(b, eye=(2, 3), eye_v=1, inset=0, iris=hx("#3a2416"), nose_wh=None, extra=blaze)
    b.top = by + 30
    return b


# ------------------------------------------------------------------------------------------------ pig, boar
def pig():
    q = Quad(len=15, wid=10, hei=9, leg_h=4, leg_t=3, head=(10, 9, 8), head_up=1.0, snout=(6, 4, 2),
             tail="curl", tail_len=5, tail_t=2, tail_pitch=30, ears="none", rump=1)
    b = quad("pig", "TROT", q)
    pink, light, dark = ramps(b, "#f2a7b2", "#f9cfd5", "#c06c7c", noise=0.03)
    plate = b.ramp(ramp("#ea8f9d", noise=0.0))
    by = by_of(q)
    coat_rules(b, belly_below=by - 2.5, belly=light, socks_below=1.5, socks=dark)
    tint(b, plate, everything, tags=("snout",))
    add_ears(b, "pointy", w=4, h=3, mat=pink, inner=dark, lean=22.5, tip_rows=0)

    def nostrils(p, shut):
        f = p.get("snout").face("south")
        f.px(1, 1, hx("#9c4f60"))
        f.px(1, 2, hx("#9c4f60"))
        f.px(f.w - 2, 1, hx("#9c4f60"))
        f.px(f.w - 2, 2, hx("#9c4f60"))

    std_face(b, eye=(2, 2), eye_v=3, inset=1, nose_wh=None, blush=True, extra=nostrils)
    b.top = by + 1 + 9 + 3 + 6
    return b


def boar():
    q = Quad(len=16, wid=9, hei=9, leg_h=5, leg_t=3, head=(9, 8, 8), head_up=1.0, snout=(5, 4, 5),
             tail="thin", tail_len=5, tail_t=2, tail_pitch=-40, ears="none")
    b = quad("boar", "TROT", q)
    brown, light, dark = ramps(b, "#5d4435", "#8a6a54", "#2c211b", noise=0.06)
    ivory = b.ramp(ramp("#f1e9d2", noise=0.0))
    by = by_of(q)
    hh, hl = q.hei / 2.0, q.len / 2.0
    coat_rules(b, belly_below=by - 2.5, belly=light, socks_below=1.5, socks=dark)
    torso = b.get("torso")
    for i, z in enumerate(range(-6, 8, 2)):
        torso.add("bristle%d" % i, (-1.0, hh, z, 1.0, hh + (2.0 if i % 2 else 3.0), z + 2.0), tag="bristle", mat=dark)
    hw, bottom, back, top, front = skull_of(b)
    head = b.get("head")
    head.add("crest", (-1.0, top, back + 1.0, 1.0, top + 2.0, front - 2.0), tag="bristle", mat=dark)
    mirrored(head, "tusk", (2.5, bottom + 0.5, front + 2.0, 3.5, bottom + 3.0, front + 3.0), tag="tusk", mat=ivory)
    tint(b, dark, lambda P: P.z > hl + 10.5, tags=("snout",))
    add_ears(b, "pointy", w=3, h=3, mat=brown, tip=dark, tip_rows=1)
    std_face(b, eye=(2, 2), eye_v=3, inset=1, iris=None, nose_wh=None)
    b.top = by + 1 + 8 + 3 + 6
    return b


# ------------------------------------------------------------------------------------------------ creeper
def creeper():
    q = Quad(len=8, wid=8, hei=12, leg_h=4, leg_t=3, head=(10, 10, 10), head_up=7.0, head_fwd=-6.0,
             snout=(0, 0, 0), tail="none", ears="none")
    b = quad("creeper", "TROT", q)
    green, light, dark = ramps(b, "#5bb04a", "#8ad06a", "#357a35", noise=0.03)
    pale = b.ramp(ramp("#d8efc8", noise=0.0))

    @b.paint
    def mottle(P):
        P.set(everything(P), green)
        n = hash01(np.floor(P.x / 2.0 + 50), np.floor(P.y / 2.0 + 50), np.floor(P.z / 2.0 + 50), 23)
        P.set(n > 0.74, light)
        P.set(n < 0.22, dark)
        P.set((n > 0.48) & (n < 0.52), pale)
        if P.name in LEGS:
            P.set(P.y < 1.2, dark)

    def face(p, shut):
        f = p.get("skull").face("south")
        k = hx("#10160f")
        for u0 in (2, 6):
            if shut:
                f.rect_fill(u0, 3, u0 + 2, 4, k)
            else:
                f.rect_fill(u0, 2, u0 + 2, 4, k)
        f.rect_fill(4, 4, 6, 5, k)
        f.rect_fill(3, 5, 7, 7, k)
        f.px(3, 7, k)
        f.px(6, 7, k)

    blink(b, face)
    b.top = 4 + 12 + 10 + 7
    return b


# ------------------------------------------------------------------------------------------------ cow, mooshroom
def _cow(sid, base_c, patch_c, shrooms):
    q = Quad(len=18, wid=11, hei=10, leg_h=7, leg_t=3, head=(10, 9, 8), head_up=2.0, snout=(7, 4, 3),
             tail="thin", tail_len=9, tail_t=2, tail_pitch=-66, ears="none")
    b = quad(sid, "AMBLE", q)
    base, patch, dark = ramps(b, base_c, patch_c, "#3a3230")
    pink = b.ramp(ramp("#f0adb4", noise=0.0))
    horn = b.ramp(ramp("#e9dcbd", noise=0.02))
    by = by_of(q)
    hh, hl = q.hei / 2.0, q.len / 2.0
    coat_rules(b, socks_below=1.6, socks=dark)
    patches(b, patch, scale=5.0, cut=0.52, seed=7, parts=("torso",) + LEGS, where=lambda P: P.y > 1.6)
    patches(b, patch, scale=4.0, cut=0.45, seed=9, tags=("skull",), parts=(), where=lambda P: abs(P.x) > 2.0)
    tint(b, pink, everything, tags=("snout", "udder"))
    torso = b.get("torso")
    torso.add("udder", (-2.5, -hh - 1.5, -hl + 3.0, 2.5, -hh, -hl + 7.0), tag="udder", mat=pink)
    tail = b.get("tail")
    tail.add("tuft", (-1.5, -1.5, -q.tail_len - 2.0, 1.5, 1.5, -q.tail_len), tag="tuft", mat=patch if not shrooms else dark)
    hw, bottom, back, top, front = skull_of(b)
    head = b.get("head")
    mirrored(head, "horn", (hw - 1.0, top - 0.5, back + 2.0, hw + 2.0, top + 0.5, back + 3.5), tag="horn", mat=horn)
    mirrored(head, "horntip", (hw + 1.0, top + 0.5, back + 2.0, hw + 2.0, top + 2.5, back + 3.5), tag="horn", mat=horn)
    add_ears(b, "side", w=2, h=3, mat=base, inner=pink, lean=0, z=back + 2.75)
    if shrooms:
        red = b.ramp(ramp("#d6382f", noise=0.02))
        stem = b.ramp(ramp("#f3ead8", noise=0.0))
        spots = []
        for i, (x, z) in enumerate(((-2.5, 5.0), (2.5, -1.0), (-1.5, -6.0))):
            torso.add("stem%d" % i, (x - 0.5, hh, z - 0.5, x + 0.5, hh + 2.0, z + 0.5), tag="stem", mat=stem)
            spots.append(torso.add("cap%d" % i, (x - 2.0, hh + 2.0, z - 2.0, x + 2.0, hh + 4.0, z + 2.0), tag="shcap", mat=red))
        head.add("stemh", (-0.5, top, back + 3.5, 0.5, top + 1.5, back + 4.5), tag="stem", mat=stem)
        spots.append(head.add("caph", (-1.5, top + 1.5, back + 2.5, 1.5, top + 3.0, back + 5.5), tag="shcap", mat=red))
        for cap in spots:
            f = cap.face("up")
            f.px(0, 0, WHITE)
            f.px(f.w - 2, 1, WHITE)
            f.px(1, f.h - 1, WHITE)
            for d in ("south", "east", "west", "north"):
                cap.face(d).px(1, 1, WHITE)

    def nostrils(p, shut):
        f = p.get("snout").face("south")
        f.px(1, 1, hx("#b8727c"))
        f.px(f.w - 2, 1, hx("#b8727c"))

    std_face(b, eye=(2, 3), eye_v=2, inset=1, nose_wh=None, extra=nostrils)
    b.top = by + 2 + 9 + 4 + 6
    return b


def cow():
    return _cow("cow", "#f3efe8", "#2f2b2e", False)


def mooshroom():
    return _cow("mooshroom", "#b3302b", "#f3efe8", True)


# ------------------------------------------------------------------------------------------------ sheep
def sheep():
    q = Quad(len=15, wid=10, hei=9, leg_h=6, leg_t=2, head=(8, 8, 7), head_up=1.5, snout=(5, 4, 2),
             tail="stub", tail_len=2, tail_t=3, tail_pitch=20, ears="none")
    b = quad("sheep", "AMBLE", q)
    skin = b.ramp(ramp("#e9c9a6", noise=0.03))
    wool = b.ramp(ramp("#f6f3ec", noise=0.08, contrast=0.8))
    dark = b.ramp(ramp("#5b4a3e", noise=0.02))
    pink = b.ramp(ramp("#e9a3a8", noise=0))
    by = by_of(q)
    hw_, hh, hl = q.wid / 2.0, q.hei / 2.0, q.len / 2.0
    coat_rules(b, socks_below=1.5, socks=dark)
    tint(b, wool, everything, parts=("torso", "tail"))
    torso = b.get("torso")
    torso.add("wool", (-hw_, -hh + 1.0, -hl, hw_, hh, hl), tag="wool", mat=wool, inflate=1.0)
    hw, bottom, back, top, front = skull_of(b)
    head = b.get("head")
    head.add("woolcap", (-hw, top - 2.0, back, hw, top + 1.0, front - 2.0), tag="wool", mat=wool, inflate=0.5)
    add_ears(b, "side", w=2, h=3, mat=skin, inner=pink, lean=0, z=back + 3.0)
    std_face(b, eye=(2, 3), eye_v=3, inset=1, nose_wh=(2, 1), nose_c=hx("#d98f96"), mouth=hx("#b9977a"))
    b.top = by + 1.5 + 8 + 2 + 6
    return b


# ------------------------------------------------------------------------------------------------ bears
def polar_bear():
    q = Quad(len=24, wid=14, hei=13, leg_h=8, leg_t=5, head=(11, 9, 9), head_up=0.5, snout=(6, 5, 5),
             tail="stub", tail_len=2, tail_t=3, tail_pitch=10, ears="none", rump=2)
    b = quad("polar_bear", "AMBLE", q)
    white, cream, dark = ramps(b, "#f3f6f9", "#fbf6ea", "#8f959e", noise=0.025)
    by = by_of(q)
    coat_rules(b, belly_below=by - 3.5, belly=cream, socks_below=1.4, socks=dark)
    add_ears(b, "round", w=3, h=2, mat=white, lean=0)
    tint(b, cream, lambda P: P.z > q.len / 2.0 + 9.5, tags=("snout",))
    std_face(b, eye=(2, 2), eye_v=3, inset=2, nose_wh=(4, 2), mouth=hx("#9aa0a8"))
    b.top = by + 0.5 + 9 + 2 + 6
    return b


def panda():
    q = Quad(len=18, wid=13, hei=12, leg_h=6, leg_t=5, head=(12, 10, 9), head_up=2.0, snout=(5, 4, 2),
             tail="stub", tail_len=2, tail_t=3, tail_pitch=10, ears="none")
    b = quad("panda", "AMBLE", q)
    white, cream, black = ramps(b, "#f6f6f2", "#ffffff", "#26232a", noise=0.025)
    by = by_of(q)
    tint(b, black, lambda P: (P.z > 3.0) & (P.z < 9.6), parts=("torso",))
    add_ears(b, "round", w=3, h=3, mat=black, lean=0)

    def patches_(p, shut):
        f = p.get("skull").face("south")
        k = hx("#221f26")
        for u0, flip in ((1, False), (f.w - 4, True)):
            f.rect_fill(u0, 2, u0 + 3, 6, k)
            f.px(u0 + (0 if not flip else 2), 2, hx("#f6f6f2"))
            f.px(u0 + (2 if not flip else 0), 5, hx("#f6f6f2"))
            if shut:
                f.px(u0 + 1, 4, hx("#8a8794"))
            else:
                f.px(u0 + 1, 3, SHINE)
                f.px(u0 + 1, 4, hx("#f6f6f2") if False else hx("#0b0a10"))

    def face(p, shut):
        patches_(p, shut)
        s = p.get("snout").face("south")
        s.rect_fill(1, 0, 4, 1, INK)
        s.px(2, 1, INK)
        s.px(1, 2, hx("#9a98a2"))
        s.px(3, 2, hx("#9a98a2"))

    blink(b, face)
    b.top = by + 2 + 10 + 3 + 6
    return b


# ------------------------------------------------------------------------------------------------ camel
def camel():
    q = Quad(len=20, wid=10, hei=10, leg_h=14, leg_t=3, head=(7, 7, 8), snout=(5, 5, 5), snout_drop=1, neck=10,
             neck_pitch=64, neck_t=5, tail="thin", tail_len=7, tail_t=2, tail_pitch=-70, ears="none")
    b = quad("camel", "AMBLE", q)
    sand, light, dark = ramps(b, "#d8b676", "#eedcb0", "#8a6a44", noise=0.05)
    tuft = b.ramp(ramp("#b48a4a", noise=0.07))
    by = by_of(q)
    hh, hl = q.hei / 2.0, q.len / 2.0
    coat_rules(b, belly_below=by - 3.0, belly=light, socks_below=1.5, socks=dark)
    torso = b.get("torso")
    for i, z in enumerate((3.5, -4.5)):
        torso.add("hump%d" % i, (-3.5, hh, z - 3.0, 3.5, hh + 3.5, z + 3.0), tag="hump")
        torso.add("humptop%d" % i, (-2.5, hh + 3.5, z - 2.0, 2.5, hh + 5.0, z + 2.0), tag="humptop", mat=tuft)
    hw, bottom, back, top, front = skull_of(b)
    head = b.get("head")
    head.add("tuft", (-2.0, top, back + 1.0, 2.0, top + 1.5, back + 4.0), tag="humptop", mat=tuft)
    add_ears(b, "round", w=2, h=2, mat=sand, lean=0, dx=3.0, z=back + 1.5)
    tint(b, light, lambda P: P.y < by + 9.0, tags=("snout",))
    std_face(b, eye=(2, 3), eye_v=1, inset=0, iris=hx("#4a3018"), nose_wh=(3, 1), nose_c=hx("#7a5a3a"), mouth=hx("#7a5a3a"))
    b.top = by + 31
    return b


# ------------------------------------------------------------------------------------------------ sniffer
def sniffer():
    q = Quad(len=24, wid=16, hei=11, leg_h=5, leg_t=4, head=(12, 9, 8), head_up=-0.5, snout=(10, 5, 5),
             tail="none", ears="none")
    b = quad("sniffer", "AMBLE", q)
    red, cream, dark = ramps(b, "#a43a30", "#dcbc8c", "#74241f", noise=0.04)
    moss = b.ramp(ramp("#4f8a3a", noise=0.08))
    frond = b.ramp(ramp("#7fbf4f", noise=0.05))
    yellow = b.ramp(ramp("#e8c64a", noise=0.03))
    by = by_of(q)
    hw_, hh, hl = q.wid / 2.0, q.hei / 2.0, q.len / 2.0
    coat_rules(b, belly_below=by - 3.0, belly=cream, socks_below=1.4, socks=cream)
    tint(b, dark, lambda P: P.y >= 1.4, parts=LEGS)
    torso = b.get("torso")
    torso.add("moss", (-hw_, hh - 3.0, -hl, hw_, hh, hl), tag="moss", mat=moss, inflate=0.8)
    for i, (x, z, h) in enumerate(((-5, 7, 3), (4, 3, 4), (-2, -2, 3), (5, -7, 4), (-5, -8, 3), (0, 9, 2))):
        torso.add("frond%d" % i, (x - 1.0, hh + 0.8, z - 1.0, x + 1.0, hh + 0.8 + h, z + 1.0), tag="frond", mat=frond)
    mirrored(torso, "midleg", (hw_ - 4.5, -hh - 5.0, -2.0, hw_ - 0.5, -hh + 1.0, 2.0), tag="midleg", mat=dark)
    tint(b, cream, lambda P: P.y < 1.4, tags=("midleg",))
    tint(b, yellow, everything, tags=("snout",))
    add_ears(b, "flop", w=4, h=6, mat=yellow, thick=1.5)

    def nose_(p, shut):
        f = p.get("snout").face("south")
        f.rect_fill(2, 0, f.w - 2, 2, hx("#e58a9a"))
        f.px(3, 1, hx("#8f3c50"))
        f.px(f.w - 4, 1, hx("#8f3c50"))

    std_face(b, eye=(2, 2), eye_v=2, inset=1, nose_wh=None, extra=nose_)
    b.top = by + 9 + 8
    return b


def all_bodies():
    return [wolf(), cat(), ocelot(), deer(), goat(), llama(), horse(), pig(), boar(), creeper(), cow(), mooshroom(),
            sheep(), polar_bear(), panda(), camel(), sniffer()]
