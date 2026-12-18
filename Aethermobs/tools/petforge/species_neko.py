"""Neko: Nicki's own cat, the one pet nobody can catch (2026-12-18).

A black-and-white tuxedo cat, drawn after her photos: black coat, white bib down the chest, four white paws, a white
muzzle with a little black spot on the chin, a white tip on the tail, pink nose and toe beans, yellow-green eyes
with slit pupils. Plump, the way she is. What makes her a bit more than a cat: a violet collar with a glowing
crescent charm, and three small moon-green motes that drift around her (modelled, not particles).
"""
import numpy as np

from kit import INK, SHINE, quad, Quad, coat_rules
from kit2 import add_ears, tint, everything, blink, orbiter
from forge import ramp, hx

LEGS = ("leg_fl", "leg_fr", "leg_bl", "leg_br")

COAT = "#201d27"        # black with a cool undertone, so the shading still reads
WHITE_FUR = "#f3f0ea"
PINK = "#e9939f"
EYE = hx("#c6dc4a")     # yellow-green
EYE_LIGHT = hx("#eef7b0")
COLLAR = "#5b3f9e"
CHARM = "#b9f58f"       # the moon-green of her eyes, brighter


def neko():
    q = Quad(len=13, wid=7, hei=7, leg_h=5, leg_t=2, head=(9, 8, 7), head_up=2.5, snout=(3, 2, 1),
             tail="long", tail_len=12, tail_t=2, tail_pitch=62, ears="none")
    b = quad("neko", "TROT", q)
    coat = b.ramp(ramp(COAT, noise=0.012))           # 0
    white = b.ramp(ramp(WHITE_FUR, noise=0.012))     # 1
    pink = b.ramp(ramp(PINK, noise=0))              # 2
    collar = b.ramp(ramp(COLLAR, noise=0.02))       # 3
    charm = b.ramp(ramp(CHARM, noise=0))            # 4
    hw, hh, hl = q.wid / 2.0, q.hei / 2.0, q.len / 2.0
    by = q.leg_h + hh
    base = by + q.head_up - 1.0

    # coat: all black, white paws
    coat_rules(b, socks_below=1.6, socks=white)
    # the bib: white from the throat down the chest, a narrowing strip under the belly
    tint(b, white, lambda P: (P.z > hl - 3.2) & (P.y < by + 1.2) & (np.abs(P.x) < hw - 0.6), parts=("torso",))
    tint(b, white, lambda P: (P.y < by - hh + 0.2) & (P.z > hl - 6.0) & (np.abs(P.x) < 1.6 + (P.z - hl + 6.0) * 0.4),
         parts=("torso",))
    # a white tip on the tail
    tint(b, white, lambda P: P.y > by + 9.4, parts=("tail2",))
    # face: white muzzle, chin and a little blaze up to the nose
    tint(b, white, everything, tags=("snout",))
    tint(b, white, lambda P: (P.y < base + 2.4) & (np.abs(P.x) < 2.6) & (P.z > 4), tags=("skull",))
    tint(b, white, lambda P: (P.y < base + 0.6) & (np.abs(P.x) < 3.0), tags=("skull",))
    add_ears(b, "pointy", w=3, h=4, mat=coat, inner=pink)

    def face(p, shut):
        skull = p.get("skull").face("south")
        if shut:
            for u in (1, 2, 3, 5, 6, 7):
                skull.px(u, 3, EYE if u in (2, 6) else INK)
        else:
            # slit pupils: iris | pupil | iris, two rows, a light texel up front
            for u0 in (1, 5):
                for dv in (0, 1):
                    skull.px(u0, 2 + dv, EYE)
                    skull.px(u0 + 1, 2 + dv, INK)
                    skull.px(u0 + 2, 2 + dv, EYE)
            skull.px(1, 2, EYE_LIGHT)
            skull.px(7, 2, EYE_LIGHT)
        # whiskers
        for u in (0, skull.w - 1):
            skull.px(u, 5, hx("#fff6e8"))
            skull.px(u, 6, hx("#e8e2d8"))
        snout = p.get("snout").face("south")
        snout.px(1, 0, hx("#e58a9a"))                 # pink nose
        snout.px(1, 1, hx("#d9d2c8"))                 # mouth line
        chin = p.get("snout").face("down")
        chin.px(1, 0, hx("#2a2630"))                  # her black chin spot

    blink(b, face)

    # toe beans under the paws
    @b.paint
    def _beans(P):
        if P.name.startswith("leg_") and P.face.dir == "down":
            P.set(np.ones_like(P.x, dtype=bool), pink)

    # violet collar under the skull, with a glowing crescent charm in front
    head = b.get("head")
    neck = b.part("collar", head.bone, tier=1)
    neck.add("band", (-3.0, -2.0, -2.2, 3.0, -0.9, 2.6), tag="collar", mat=collar)
    gem = b.part("charm", head.bone, tier=1, bright=True)
    gem.add("moon", (-0.9, -3.6, 2.4, 0.9, -1.6, 3.3), tag="charm", mat=charm)
    gem.add("horn", (0.5, -3.9, 2.4, 1.2, -3.3, 3.3), tag="charm", mat=charm)

    # three small motes that drift around her
    orbiter(b, 3, radius=10.0, y=[5.0, 7.5, 6.0], size=(1.2, 1.2, 1.2), tag="mote", mat=charm, bright=True, tier=1)

    b.top = by + q.head_up + 8 + 4 + 6
    b.icon = ("head", "ear_l", "ear_r", "collar", "charm")   # the menu icon: her head with collar and charm
    b.notes = "Nicki's cat; hidden pet, granted by /neko only"
    return b


def all_bodies():
    return [neko()]
