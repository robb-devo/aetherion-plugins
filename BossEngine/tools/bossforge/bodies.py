"""The boss bodies BossForge builds: the four Borderlands rite bosses and the Pathwarden.

Every body has the same kind of bone tree, so one set of moves (de.aetherion.bossengine.body.BodyMoves) drives
them all: hips > chest > head > jaw, arm_l/arm_r > fore_l/fore_r, leg_l/leg_r > shin_l/shin_r, and whatever
hangs and sways (sack, cape, tabard, tail1..3, wing_l/wing_r). Left is +x, forward is +z.
"""
import math

import numpy as np

from bossforge import Boss, add, both, edge, glow, noise, speckle
from forge import hx, ramp

import dungeon_f1
import dungeon_f2
import dungeon_f3
import monsters
import shades

SIDES = ((1, "l"), (-1, "r"))


def ramps(b, *cols, noise_=0.05):
    return [b.ramp(ramp(c, noise=noise_)) for c in cols]


# ================================================================================================ Bridge Troll
def bridge_troll():
    """Keeper of the Toll: a hunched hill of a troll who wears what he took. Mossy hide, an underbite with two
    tusks, a toll keeper's gold circlet, a coin the size of a plate on his chest, a sack of takings on his back
    and a gold axe in his right fist. Gold, chain and leather; nothing glows."""
    b = Boss("bridge_troll")
    b.size, b.scale_ref = 1.02, 1.55
    skin, wart, belly, gold, gold_d, leather, cloth, ivory, iron, hair = ramps(
        b, "#6d7d58", "#5c6c4c", "#8d9a72", "#f0c040", "#b7801f", "#6b4630", "#927551", "#ece2c6", "#474a55", "#2f2a27",
        noise_=0.03)
    dark = b.ramp(ramp("#3c4a36", noise=0.02))

    hips = b.bone("hips", None, (0, 35, 0))
    chest = b.bone("chest", hips, (0, 14, 0), rest=(-9, 0, 0))
    head = b.bone("head", chest, (0, 21, 11), rest=(7, 0, 0))
    jaw = b.bone("jaw", head, (0, 0, 2))
    sack = b.bone("sack", chest, (0, 27, -13))

    p = b.part("pelvis", hips, shadow=True)
    p.add("gut", (-17, -3, -11, 17, 15, 14), mat=belly, tag="gut")
    p.add("rump", (-16, -5, -12, 16, 4, 10), tag="hide")
    p.add("belt", (-18, 1, -12.5, 18, 6, 15), mat=gold_d, tag="belt", inflate=0.2)
    p.add("buckle", (-4.5, -1.5, 15, 4.5, 8.5, 16.5), mat=gold, tag="coin")
    p.add("kilt_front", (-11, -15, 11, 11, 2, 13.5), mat=leather, tag="kilt")
    p.add("kilt_back", (-13, -13, -13.5, 13, 2, -11), mat=leather, tag="kilt")
    both(p, "kilt_side", (14.5, -11, -8, 17.5, 2, 9), mat=leather, tag="kilt")
    both(p, "pouch", (17.5, -7, -2, 22.5, 2, 6), mat=cloth, tag="pouch")
    both(p, "pouch_tie", (17.8, 1, -1, 22.2, 3, 5), mat=gold_d, tag="tie")

    t = b.part("torso", chest)
    t.add("ribs", (-21, -3, -12, 21, 19, 13), tag="hide")
    t.add("pecs", (-19, 8, 12, 19, 20, 15), mat=belly, tag="gut")
    t.add("shoulders", (-23.4, 15, -14, 23.4, 29, 10), tag="hide")
    t.add("hump", (-15, 27, -15, 15, 34, 1), tag="hide")
    t.add("hump_top", (-8, 33, -13, 8, 37, -3), tag="hide")
    both(t, "strap", (9, 14, -14.5, 14, 30, 15.5), mat=leather, tag="strap")
    t.add("plate", (-12, 3, 14.5, 12, 15, 16.5), mat=gold_d, tag="plate")
    t.add("medal", (-6, 4, 16.5, 6, 16, 18), mat=gold, tag="coin")
    t.add("chain", (-17, 15, 13, 17, 17.5, 15.8), mat=iron, tag="chain")

    h = b.part("head", head)
    h.add("skull", (-11, -2, -8, 11, 16, 12), tag="face")
    h.add("brow", (-11.5, 9, 11, 11.5, 13, 14.5), mat=wart, tag="brow")
    h.add("nose", (-3.5, 2, 12, 3.5, 10, 17), tag="hide")
    h.add("nose_tip", (-2.5, 0.5, 16, 2.5, 6, 19.5), mat=wart, tag="hide")
    both(h, "ear", (11, 3, -1, 20, 10, 1.5), tag="ear", rot=("z", 22.5, (11, 6, 0)))
    both(h, "ear_tip", (18, 8, -0.5, 23, 11, 1), tag="ear", rot=("z", 22.5, (11, 6, 0)))
    both(h, "ear_ring", (14.5, -1, -0.2, 17, 3.5, 0.8), mat=gold, tag="ring", rot=("z", 22.5, (11, 6, 0)))
    h.add("circlet", (-12, 12.5, -9, 12, 16.5, 13), mat=gold, tag="circlet", inflate=0.25)
    for i, x in enumerate((-10.5, -5.5, -1.5, 2.5, 7.5)):
        tall = 23 if i == 2 else 20.5
        h.add("spike%d" % i, (x, 16.5, 10, x + 3, tall, 13), mat=gold, tag="circlet")
    both(h, "spike_side", (9, 16.5, 0, 12, 20, 3), mat=gold, tag="circlet")
    h.add("gem", (-1.5, 13.3, 13, 1.5, 15.8, 13.8), mat=iron, tag="gem")
    h.add("scalp", (-7, 15.5, -7, 7, 18.5, 6), mat=hair, tag="hair")

    j = b.part("jaw", jaw)
    j.add("jaw", (-10.5, -6, -7, 10.5, 1, 13.5), tag="hide")
    both(j, "tusk", (6, 0.5, 11, 9, 9, 14), mat=ivory, tag="tusk")
    both(j, "tusk_tip", (6.6, 8.5, 11.5, 8.4, 12.5, 13.3), mat=ivory, tag="tusk")
    j.add("teeth", (-4.5, 1, 12.6, 4.5, 3.5, 14.2), mat=ivory, tag="tusk")
    j.add("braid", (-2.2, -12, 9.5, 2.2, -5.5, 13), mat=hair, tag="hair")
    j.add("braid_ring", (-2.8, -9.5, 9, 2.8, -7.5, 13.5), mat=gold, tag="ring")

    s = b.part("sack", sack)
    s.add("bag", (-13, -23, -15, 13, 1, 1), mat=cloth, tag="sack")
    s.add("bag_low", (-11, -27, -13, 11, -22, -1), mat=cloth, tag="sack")
    s.add("neck", (-6, 1, -11, 6, 7, -3), mat=cloth, tag="sack")
    s.add("rope", (-7, 0, -12, 7, 2.5, -2), mat=gold_d, tag="tie")
    s.add("patch", (-13.4, -15, -11, -12.6, -6, -3), mat=leather, tag="kilt")
    s.add("coin_a", (-4, 6.5, -9, -0.5, 9, -5.5), mat=gold, tag="coin")
    s.add("coin_b", (0.5, 6.5, -8, 4, 8.5, -4), mat=gold, tag="coin", rot=("z", 22.5, (2, 7, -6)))
    s.add("spill", (12.6, -24, -9, 13.6, -18, -4), mat=gold, tag="coin")

    for side, n in SIDES:
        arm = b.bone("arm_" + n, chest, (side * 24, 21, -1))
        fore = b.bone("fore_" + n, arm, (side * 0.5, -23, 0), rest=(-12, 0, 0))
        a = b.part("arm_" + n, arm)
        add(a, "ball", (-6, -6, -7.5, 7.5, 7, 7.5), side, tag="hide")
        add(a, "upper", (-5, -24, -6.5, 6.5, -4, 6.5), side, tag="hide")
        if side > 0:
            add(a, "pauldron", (-5, 3, -9, 10, 9.5, 9), side, mat=gold_d, tag="plate")
            add(a, "pauldron_rim", (-5.5, 2, -9.5, 10.5, 4, 9.5), side, mat=gold, tag="circlet")
            add(a, "pauldron_spike", (3, 9.5, -2, 7, 14, 2), side, mat=gold, tag="circlet")
        else:
            add(a, "band", (-5.6, -14, -7, 7, -10, 7), side, mat=iron, tag="chain")
        f = b.part("fore_" + n, fore)
        add(f, "fore", (-6, -22, -7, 7.5, 1, 7.5), side, tag="hide")
        add(f, "bracer", (-6.6, -17, -7.6, 8.1, -8, 8.1), side, mat=gold_d, tag="plate")
        add(f, "bracer_rim", (-7, -9.5, -8, 8.5, -7.5, 8.5), side, mat=gold, tag="circlet")
        add(f, "fist", (-7, -32, -8, 8.5, -21, 9), side, mat=wart, tag="fist")
        add(f, "knuckles", (-6, -33.5, 5, 7.5, -29, 10.2), side, tag="hide")
        add(f, "thumb", (-9, -29, 1, -6, -23, 6), side, tag="hide")
        leg = b.bone("leg_" + n, hips, (side * 10, 0, 0))
        shin = b.bone("shin_" + n, leg, (0, -17, 0))
        l = b.part("leg_" + n, leg)
        add(l, "thigh", (-7.5, -19, -7.5, 7.5, 2, 8.5), side, tag="hide")
        add(l, "knee", (-5, -20, 7, 5, -14, 10), side, mat=wart, tag="fist")
        k = b.part("shin_" + n, shin)
        add(k, "shin", (-6.5, -14, -6.5, 6.5, 1, 7.5), side, tag="hide")
        add(k, "anklet", (-7, -11, -7, 7, -8.5, 8), side, mat=gold_d, tag="tie")
        add(k, "foot", (-8, -18, -8, 8, -13, 14), side, mat=wart, tag="fist")
        for i, x in enumerate((-6.5, -1.5, 3.5)):
            add(k, "nail%d" % i, (x, -18, 14, x + 3, -15, 16), side, mat=ivory, tag="tusk")

    # the gold axe: the right fist closes round its shaft
    fore_r = [bn for bn in b.bones if bn.name == "fore_r"][0]
    axe = b.part("axe", fore_r)
    axe.add("shaft", (-2, -28.6, -10.5, 1, -25.6, 30), mat=leather, tag="shaft")
    axe.add("pommel", (-3, -29.6, -13, 2, -24.6, -10.5), mat=gold, tag="circlet")
    axe.add("collar", (-3, -29.6, 15, 2, -24.6, 18), mat=gold, tag="circlet")
    # a bearded blade under the shaft (three steps widening to the edge), a spike on the back
    axe.add("bit_neck", (-1.6, -33, 20, 0.6, -28, 28), mat=gold_d, tag="blade")
    axe.add("bit", (-1.6, -39, 17, 0.6, -33, 31), mat=gold, tag="blade")
    axe.add("bit_wide", (-1.6, -43, 14, 0.6, -39, 33), mat=gold, tag="blade")
    axe.add("bit_edge", (-1.1, -45.5, 13, 0.1, -43, 33.5), mat=ivory, tag="edge")
    axe.add("back", (-1.6, -25.6, 21, 0.6, -21, 27), mat=gold_d, tag="blade")
    axe.add("back_spike", (-1.1, -21, 22.5, 0.1, -17, 25.5), mat=gold, tag="edge")
    axe.add("cap", (-2.5, -29, 30, 1.5, -25, 33), mat=gold, tag="circlet")
    b.point("hand_r", fore_r, (0.5, -27, 0))
    b.point("weapon", fore_r, (-0.5, -36, 26))
    b.point("head", head, (0, 8, 4))
    b.point("mouth", jaw, (0, 2, 14))

    speckle(b, wart, 0.34, 5, tags=("hide", "ear"), cell=4.0, base=skin)       # mottled hide, in blotches
    speckle(b, dark, 0.035, 3, tags=("hide", "face", "ear", "fist"))            # a wart here and there
    speckle(b, skin, 0.10, 9, tags=("gut",), cell=2.0)
    speckle(b, gold_d, 0.07, 11, tags=("coin", "circlet", "blade"))
    speckle(b, leather, 0.22, 13, tags=("sack", "pouch"), cell=3.0)

    @b.paint
    def _sack_ropes(P):                                                         # the sack is roped round twice
        if P.tag == "sack" and P.face.dir != "up":
            P.set((np.floor(P.y) == 48) | (np.floor(P.y) == 62), gold_d)
    edge(b, gold, ("plate", "belt"), rows=1, where="both")
    edge(b, iron, ("kilt",), rows=1, where="bottom")
    glow(b, ("edge", "gem"), 0.25)

    f = h.get("skull").face("south")          # 22 wide, 18 high: two small mean eyes under the brow
    for u0, inner in ((3, 3), (15, 0)):
        f.rect_fill(u0, 7, u0 + 4, 10, hx("#1c1a12"))
        f.rect_fill(u0 + (1 if inner else 0), 8, u0 + (4 if inner else 3), 10, hx("#ffd94a"))
        f.px(u0 + inner, 8, hx("#fff3b0"))
        f.px(u0 + (2 if inner else 1), 9, hx("#3a2606"))
    f.rect_fill(7, 13, 15, 14, hx("#3a4530"))
    g = h.get("gem").face("south")
    g.rect_fill(0, 0, g.w, g.h, hx("#b3262e"))
    g.px(1, 0, hx("#ff8a7a"))
    m = t.get("medal").face("south")           # the toll coin: a rim and a troll's face stamped in it
    for u in range(m.w):
        for v in range(m.h):
            if u in (0, m.w - 1) or v in (0, m.h - 1):
                m.px(u, v, hx("#8a5c12"))
    for (u, v) in ((4, 4), (7, 4), (4, 8), (5, 9), (6, 9), (7, 8)):
        m.px(u, v, hx("#8a5c12"))
    k = p.get("buckle").face("south")
    for u in range(k.w):
        for v in range(k.h):
            if u in (0, k.w - 1) or v in (0, k.h - 1) or (u + v) % 4 == 0:
                k.px(u, v, hx("#8a5c12"))
    return b


# ================================================================================================ Hollow Lurker
def hollow_lurker():
    """What Waits Below: a cowled hollow thing that has no legs, only a robe that runs down into its pool. The hood
    holds a black nothing with two slits of light and a jaw of pale fangs; the chest is an open cage of ribs round
    a lit sculk heart; the arms are too long and end in three claws. Ink black and sculk cyan."""
    b = Boss("hollow_lurker")
    b.size, b.scale_ref = 0.92, 1.4
    ink, robe, sculk, cyan, pale, bone, void = ramps(
        b, "#1b2026", "#232b36", "#0f3b42", "#2ad6cc", "#b4fbf4", "#aebcb8", "#07090c", noise_=0.03)

    hips = b.bone("hips", None, (0, 36, 0))
    chest = b.bone("chest", hips, (0, 12, 0), rest=(-6, 0, 0))
    head = b.bone("head", chest, (0, 27, 3), rest=(5, 0, 0))
    jaw = b.bone("jaw", head, (0, 2, 2))
    tail1 = b.bone("tail1", hips, (0, -5, -1))
    tail2 = b.bone("tail2", tail1, (0, -11, -3))
    tail3 = b.bone("tail3", tail2, (0, -10, -4))

    p = b.part("pelvis", hips, shadow=True)
    p.add("waist", (-7, -6, -5, 7, 12, 5), mat=ink, tag="ink")
    p.add("spine_a", (-2, 2, -7, 2, 5, -5), mat=bone, tag="bone")
    p.add("spine_b", (-2, 7, -7, 2, 10, -5), mat=bone, tag="bone")
    p.add("sash", (-8.5, -1, -6.5, 8.5, 3, 6.5), mat=sculk, tag="sculk")
    p.add("flap_front", (-8, -17, 5, 8, 0, 7), mat=robe, tag="robe")
    p.add("flap_front_b", (-4, -22, 5.2, 3, -16, 6.8), mat=robe, tag="robe")
    both(p, "flap_side", (7.5, -14, -6, 10, 1, 6), mat=robe, tag="robe")
    p.add("flap_back", (-9, -15, -8, 9, 1, -5.5), mat=robe, tag="robe")

    t = b.part("torso", chest)
    t.add("back", (-12, -3, -8, 12, 13, -4), mat=ink, tag="ink")
    both(t, "flank", (10.5, -3, -5, 12.5, 13, 5), mat=ink, tag="ink")
    t.add("shoulders", (-14, 13, -8, 14, 24, 8), mat=ink, tag="ink")
    t.add("mantle", (-16, 20, -10, 16, 27, 10), mat=robe, tag="robe")
    t.add("mantle_front", (-11, 14, 9, 11, 21, 11), mat=robe, tag="robe")
    t.add("sternum", (-1.5, -3, 7, 1.5, 14, 9), mat=bone, tag="bone")
    for i, (y, x1) in enumerate(((9.5, 11), (5.5, 10.5), (1.5, 9.5), (-2.5, 8))):
        both(t, "rib%d" % i, (1.5, y, 6.5, x1, y + 2, 8.5), mat=bone, tag="bone")
        both(t, "rib_side%d" % i, (x1 - 1, y, 3, x1 + 1, y + 2, 7), mat=bone, tag="bone")
    both(t, "growth", (12, 22, -4, 17, 30, 3), mat=sculk, tag="sculk", rot=("z", -22.5, (13, 24, 0)))
    both(t, "growth_tip", (14, 29, -2, 16.5, 35, 1.5), mat=sculk, tag="sculk", rot=("z", -22.5, (13, 24, 0)))
    core = b.part("core", chest, bright=True)
    core.add("heart", (-5, 0, -3, 5, 11, 4.5), mat=cyan, tag="heart")
    core.add("heart_in", (-3, 2.5, 4.5, 3, 8.5, 5.5), mat=pale, tag="heart")
    core.add("vein_up", (-1, 11, -1, 1, 15, 1), mat=cyan, tag="heart")
    both(core, "vein", (5, 4, 0, 10, 6, 1.5), mat=cyan, tag="heart")

    h = b.part("head", head)
    h.add("hood", (-10, -3, -10, 10, 17, 7), mat=robe, tag="robe")
    h.add("hood_peak", (-7, 16, -13, 7, 21, 1), mat=robe, tag="robe")
    h.add("hood_tail", (-4, 12, -17, 4, 18, -12), mat=robe, tag="robe")
    h.add("hood_brow", (-10, 13, 7, 10, 17, 11), mat=robe, tag="robe")
    both(h, "hood_cheek", (8, -3, 7, 10, 13, 10.5), mat=robe, tag="robe")
    h.add("nothing", (-8, -3, 6.5, 8, 13, 7.5), mat=void, tag="void")
    both(h, "antler", (9.5, 12, -3, 12.5, 25, 0.5), mat=sculk, tag="sculk", rot=("z", -22.5, (10, 13, -1)))
    both(h, "antler_fork", (12, 19, -2.5, 18, 22, 0), mat=sculk, tag="sculk", rot=("z", -22.5, (10, 13, -1)))
    both(h, "antler_tip", (9.8, 24.5, -2.5, 12.2, 29, 0), mat=cyan, tag="heart", rot=("z", -22.5, (10, 13, -1)))
    eyes = b.part("eyes", head, bright=True)
    both(eyes, "slit", (2.5, 7.5, 7.5, 7, 9.5, 8.3), mat=cyan, tag="heart")
    both(eyes, "slit_in", (3, 8, 8.3, 5.5, 9, 8.8), mat=pale, tag="heart")
    j = b.part("jaw", jaw)
    j.add("jaw", (-6, -7, 3, 6, -1, 8.5), mat=ink, tag="ink")
    for i, x in enumerate((-5.5, -3, -0.8, 1.6, 4)):
        j.add("fang%d" % i, (x, -1, 7.2, x + 1.5, 3.5 if i in (0, 4) else 2.2, 8.7), mat=pale, tag="fang")
    j.add("drool", (-0.6, -11, 7.5, 0.6, -7, 8.5), mat=cyan, tag="heart")

    for side, n in SIDES:
        arm = b.bone("arm_" + n, chest, (side * 15.5, 20, 0))
        fore = b.bone("fore_" + n, arm, (side * 0.5, -24, 0), rest=(-16, 0, 0))
        a = b.part("arm_" + n, arm)
        add(a, "shoulder", (-4, -4, -4.5, 5, 4, 4.5), side, mat=robe, tag="robe")
        add(a, "sleeve", (-3.5, -12, -4, 4.5, -3, 4), side, mat=robe, tag="robe")
        add(a, "upper", (-2.5, -25, -2.5, 3, -10, 2.5), side, mat=ink, tag="ink")
        add(a, "scab", (2.2, -20, -3, 4.2, -13, 3), side, mat=sculk, tag="sculk")
        f = b.part("fore_" + n, fore)
        add(f, "fore", (-2.5, -24, -2.5, 3, 1, 2.5), side, mat=ink, tag="ink")
        add(f, "wrist", (-3.2, -23, -3.2, 3.7, -19, 3.2), side, mat=sculk, tag="sculk")
        add(f, "hand", (-4, -29, -3, 4.5, -23, 3.5), side, mat=ink, tag="ink")
        for i, (x, ln) in enumerate(((-4, -39), (-0.7, -42), (2.8, -39))):
            add(f, "claw%d" % i, (x, ln, 1, x + 1.7, -28, 3), side, mat=pale, tag="fang")
        add(f, "thumb", (-5.5, -34, -2.5, -4, -26, -0.8), side, mat=pale, tag="fang")

    for bone_, name, w, d, ln in ((tail1, "tail1", 7.5, 6.5, 13), (tail2, "tail2", 5.5, 5, 12), (tail3, "tail3", 3.5, 3.5, 13)):
        q = b.part(name, bone_)
        q.add("cloth", (-w, -ln, -d, w, 2, d - 1), mat=robe, tag="robe")
        q.add("tatter_a", (-w - 0.8, -ln + 3, -d + 1, -w + 1.5, -ln + 9, d - 2), mat=robe, tag="robe")
        q.add("tatter_b", (w - 2, -ln - 3, -d + 0.5, w + 0.5, -ln + 4, d - 3), mat=robe, tag="robe")
        q.add("seam", (-1, -ln + 1, d - 1, 1, 1, d - 0.2), mat=sculk, tag="sculk")

    fore_r = [bn for bn in b.bones if bn.name == "fore_r"][0]
    blade = b.part("blade", fore_r)
    blade.add("grip", (-1.3, -27.6, -6, 1.3, -24.8, 5), mat=sculk, tag="sculk")
    blade.add("pommel", (-2, -28.2, -8.5, 2, -24.2, -6), mat=bone, tag="bone")
    blade.add("guard", (-5.5, -27.8, 5, 5.5, -24.6, 7.5), mat=bone, tag="bone")
    blade.add("blade", (-2.8, -27, 7.5, 2.8, -25.4, 33), mat=ink, tag="warp")
    blade.add("blade_tip", (-1.8, -27, 33, 1.8, -25.4, 38), mat=ink, tag="warp")
    blade.add("notch", (1.8, -27.2, 16, 4.2, -25.2, 20), mat=ink, tag="warp")
    edge_ = b.part("blade_edge", fore_r, bright=True)
    edge_.add("fuller", (-0.7, -27.3, 9, 0.7, -25.1, 31), mat=cyan, tag="heart")
    edge_.add("eye", (-1.6, -27.5, 5.6, 1.6, -24.9, 7), mat=pale, tag="heart")
    edge_.add("tip", (-0.6, -27.2, 36, 0.6, -25.2, 40), mat=pale, tag="heart")
    b.point("hand_r", fore_r, (0.5, -26, 0))
    b.point("weapon", fore_r, (0, -26, 34))
    b.point("head", head, (0, 6, 6))
    b.point("mouth", jaw, (0, 0, 8))
    b.point("heart", chest, (0, 6, 5))

    speckle(b, cyan, 0.05, 3, tags=("sculk",))
    speckle(b, ink, 0.22, 5, tags=("robe",), cell=4.0)
    speckle(b, sculk, 0.05, 7, tags=("ink", "robe"), cell=2.0)
    speckle(b, cyan, 0.04, 9, tags=("warp",))
    glow(b, ("heart",), 0.3)

    @b.paint
    def _hem(P):                                   # every hem of the robe is eaten away to a darker edge
        if P.tag == "robe" and P.face.dir not in ("up", "down"):
            P.light[-1:, :] -= 0.18
    return b


# ================================================================================================ McNugget
def mcnugget():
    """Terror of the Coop: a rooster the size of a shed who is half way to being a nugget. Cream feathers above, a
    golden crust from the belly down, a furious face under a cap of his own eggshell, and on the shell the smallest
    crown in the Borderlands. Straw, shell, yolk and feathers."""
    b = Boss("mcnugget")
    b.size, b.scale_ref = 0.86, 2.8
    feather, shade, crumb, crumb_d, comb, beak, shank, shell, gold, dark = ramps(
        b, "#f5eedc", "#dccfb2", "#e09a2c", "#b06a1b", "#d8392c", "#f4ad1f", "#eaa41f", "#fbf7ec", "#f0c040", "#2a2018",
        noise_=0.03)
    b.clips = "BIRD"

    hips = b.bone("hips", None, (0, 30, 0))
    neck = b.bone("chest", hips, (0, 15, 14), rest=(-6, 0, 0))
    head = b.bone("head", neck, (0, 13, 2), rest=(6, 0, 0))
    jaw = b.bone("jaw", head, (0, 3, 9))
    tail = b.bone("tail1", hips, (0, 10, -21))

    p = b.part("body", hips, shadow=True)
    p.add("barrel", (-21, -13, -19, 21, 16, 19), mat=feather, tag="feather")
    p.add("breast", (-17, -11, 19, 17, 12, 22.5), mat=feather, tag="feather")
    p.add("breast_top", (-12, 10, 15, 12, 18, 21), mat=feather, tag="feather")
    p.add("back", (-16, 16, -16, 16, 21, 14), mat=feather, tag="feather")
    p.add("back_top", (-11, 21, -11, 11, 24, 8), mat=feather, tag="feather")
    p.add("rump", (-15, -7, -23, 15, 14, -19), mat=feather, tag="feather")
    p.add("crust", (-21.6, -13.6, -19.6, 21.6, -3, 19.6), mat=crumb, tag="crust")
    p.add("crust_breast", (-17.6, -11.6, 19.4, 17.6, -2, 23), mat=crumb, tag="crust")
    p.add("crust_drip_a", (-21.8, -3, -6, -21, 3, 8), mat=crumb, tag="crust")
    p.add("crust_drip_b", (8, -3, 22.4, 17.8, 4, 23.1), mat=crumb, tag="crust")
    p.add("crust_drip_c", (21, -3, -16, 21.8, 2, -6), mat=crumb, tag="crust")
    p.add("crust_drip_d", (-12, -3, 22.4, -6, 1, 23.1), mat=crumb, tag="crust")
    c = b.part("neck", neck)
    c.add("neck", (-8, -3, -7, 8, 14, 7), mat=feather, tag="feather")
    c.add("ruff", (-10.5, -4, -9, 10.5, 2, 9.5), mat=shade, tag="ruff")
    c.add("ruff_low", (-12, -8, -8, 12, -3, 10), mat=shade, tag="ruff")

    h = b.part("head", head)
    h.add("skull", (-9, 0, -8, 9, 15, 9), mat=feather, tag="face")
    both(h, "cheek", (8.5, 1, -2, 10.5, 7, 6), mat=shade, tag="ruff")
    h.add("beak", (-4, 4, 9, 4, 8.5, 16), mat=beak, tag="beak")
    h.add("beak_tip", (-2.5, 2.5, 15, 2.5, 6.5, 18.5), mat=beak, tag="beak")
    h.add("brow_l", (2, 11, 8.6, 9.5, 13.5, 10.2), mat=dark, tag="brow", rot=("z", -22.5, (5.5, 12, 9)))
    h.add("brow_r", (-9.5, 11, 8.6, -2, 13.5, 10.2), mat=dark, tag="brow", rot=("z", 22.5, (-5.5, 12, 9)))
    h.add("comb_a", (-1.5, 14, 2, 1.5, 21, 9.5), mat=comb, tag="comb")
    h.add("comb_b", (-1.5, 20, 4, 1.5, 24, 8), mat=comb, tag="comb")
    h.add("comb_c", (-1.5, 13, 9, 1.5, 18, 11.5), mat=comb, tag="comb")
    # the cap of eggshell he never shook off, cracked into teeth along its edge
    h.add("shell", (-10, 12.5, -9.5, 10, 18.5, 1.5), mat=shell, tag="shell")
    h.add("shell_top", (-7.5, 18.5, -7.5, 7.5, 21, 0), mat=shell, tag="shell")
    for i, (x, y) in enumerate(((-10, 9.5), (-5.5, 10.5), (-1, 9), (3.5, 10.5), (7.5, 9.5))):
        h.add("shell_tooth%d" % i, (x, y, -10, x + 2.5, 12.5, -9), mat=shell, tag="shell")
    both(h, "shell_side", (9.5, 9.5, -8, 10.4, 12.5, -3), mat=shell, tag="shell")
    h.add("crown", (-3.5, 21, -6.5, 3.5, 23.5, -0.5), mat=gold, tag="crown", rot=("z", -22.5, (0, 21, -3.5)))
    for i, x in enumerate((-3.5, -0.9, 1.7)):
        h.add("crown_pt%d" % i, (x, 23.5, -6.5, x + 1.8, 25.8, -0.5), mat=gold, tag="crown",
              rot=("z", -22.5, (0, 21, -3.5)))
    j = b.part("jaw", jaw)
    j.add("lower", (-3.5, -2, 0, 3.5, 1, 6.5), mat=beak, tag="beak_low")
    j.add("wattle", (-2.5, -9, -1.5, 2.5, -1.5, 2.5), mat=comb, tag="comb")
    j.add("wattle_b", (-1.5, -11.5, -1, 1.5, -8.5, 2), mat=comb, tag="comb")

    for side, n in SIDES:
        wing = b.bone("arm_" + n, hips, (side * 21.5, 9, 4))
        w = b.part("arm_" + n, wing)
        add(w, "wing", (0, -17, -18, 5, 4, 12), side, mat=feather, tag="feather")
        add(w, "shoulder", (0, -2, 8, 6, 5, 15), side, mat=shade, tag="ruff")
        add(w, "primaries", (0.6, -21, -22, 4.4, -13, 4), side, mat=shade, tag="ruff")
        add(w, "tips", (1.2, -24, -26, 3.8, -17, -8), side, mat=crumb, tag="crust")
        add(w, "bar", (4.6, -9, -16, 5.6, -6, 10), side, mat=shade, tag="ruff")
        leg = b.bone("leg_" + n, hips, (side * 9, -13, 2))
        shin = b.bone("shin_" + n, leg, (0, -6, 0))
        l = b.part("leg_" + n, leg)
        add(l, "drumstick", (-5, -8, -5, 5, 3, 5.5), side, mat=crumb, tag="crust")
        add(l, "fluff", (-5.6, -3, -5.6, 5.6, 4, 6), side, mat=feather, tag="feather")
        k = b.part("shin_" + n, shin)
        add(k, "shank", (-1.8, -9, -1.8, 1.8, 1, 1.8), side, mat=shank, tag="shank")
        add(k, "pad", (-3, -11, -2.5, 3, -8.5, 3), side, mat=shank, tag="shank")
        for i, (x, z1) in enumerate(((-5.5, 9), (-1.2, 11), (3, 9))):
            add(k, "toe%d" % i, (x, -11, 2, x + 2.5, -9.2, z1), side, mat=shank, tag="shank")
            add(k, "claw%d" % i, (x + 0.4, -11, z1, x + 2.1, -9.6, z1 + 2), side, mat=dark, tag="brow")
        add(k, "spur", (-1, -10.6, -6, 1, -9.2, -2), side, mat=shank, tag="shank")

    q = b.part("tail1", tail)
    q.add("fan_mid", (-3.5, -2, -9, 3.5, 20, -1), mat=feather, tag="feather", rot=("x", 22.5, (0, 0, -3)))
    both(q, "fan_in", (3, -3, -8, 9, 16, -1.5), mat=shade, tag="ruff", rot=("x", 22.5, (0, 0, -3)))
    both(q, "fan_out", (8.5, -4, -7, 14, 11, -2), mat=feather, tag="feather", rot=("x", 22.5, (0, 0, -3)))
    q.add("fan_tip", (-2.5, 19.5, -8.5, 2.5, 24, -2), mat=crumb, tag="crust", rot=("x", 22.5, (0, 0, -3)))

    b.point("head", head, (0, 8, 4))
    b.point("mouth", head, (0, 5, 18))
    b.point("weapon", head, (0, 5, 18))

    speckle(b, shade, 0.22, 3, tags=("feather", "face"), cell=3.0)
    speckle(b, crumb_d, 0.3, 5, tags=("crust",), cell=1.0)
    speckle(b, gold, 0.12, 7, tags=("crust",), cell=1.0)
    speckle(b, shade, 0.06, 9, tags=("shell",))

    @b.paint
    def _feather_rows(P):                          # rows of feather tips: every fourth row a little darker
        if P.tag in ("feather", "ruff") and P.face.dir not in ("up", "down"):
            P.light[(np.floor(P.y).astype(int) % 5) == 0] -= 0.07

    f = h.get("skull").face("south")               # 18 wide, 15 high: two round furious eyes
    for u0, pupil in ((2, 4), (11, 12)):
        f.rect_fill(u0, 4, u0 + 5, 9, hx("#fffdf2"))
        f.rect_fill(u0, 4, u0 + 5, 5, hx("#2a2018"))
        f.rect_fill(pupil, 6, pupil + 2, 9, hx("#1a1410"))
        f.px(pupil, 6, hx("#ffffff"))
        f.rect_fill(u0, 9, u0 + 5, 10, hx("#e8b0a0"))
    for u in (7, 10):
        h.get("beak").face("up").px(2 if u == 7 else 5, 2, hx("#a8651c"))
    return b


# ================================================================================================ Skuldugery
def skuldugery():
    """The Ash Archer: a Sun Guard who ran and kept burning. Charred bones in what is left of his bronze: a kettle
    helm with half its sun crest, one pauldron, a breastplate burnt open over ribs that still hold an ember, a
    cloak eaten to strips, a quiver of arrows that smoulder, and the long bow in his left hand."""
    b = Boss("skuldugery")
    b.size, b.scale_ref = 0.9, 1.75
    char, ash, ember, hot, bronze, bronze_d, cloth, soot, wood, string = ramps(
        b, "#4a4039", "#857567", "#ff7a1c", "#ffd98a", "#9a6a34", "#5e3f22", "#2c2522", "#191514", "#553620", "#d8cfc0",
        noise_=0.035)

    hips = b.bone("hips", None, (0, 54, 0))
    chest = b.bone("chest", hips, (0, 10, 0), rest=(-4, 0, 0))
    head = b.bone("head", chest, (0, 30, 1), rest=(4, 0, 0))
    jaw = b.bone("jaw", head, (0, 1, 3))
    cape = b.bone("cape", chest, (0, 26, -7))

    p = b.part("pelvis", hips, shadow=True)
    p.add("hip", (-9, -5, -4, 9, 3, 4.5), mat=ash, tag="bone")
    p.add("hip_hole", (-5, -5.4, -2, 5, -2, 4.9), mat=soot, tag="soot")
    p.add("spine", (-2, 3, -2.5, 2, 10, 2.5), mat=ash, tag="bone")
    p.add("spine_knob", (-2.6, 5, -3.2, 2.6, 7.5, 3.2), mat=char, tag="bone")
    p.add("belt", (-10, 1, -5.5, 10, 4.5, 5.5), mat=bronze_d, tag="strap")
    p.add("buckle", (-2.5, 0.5, 5.5, 2.5, 5, 6.7), mat=bronze, tag="bronze")
    both(p, "tasset", (3, -13, 4.5, 9.5, 1, 6.5), mat=bronze, tag="bronze")
    p.add("loin", (-3.5, -19, 4.8, 3.5, 1, 6.2), mat=cloth, tag="cloth")
    p.add("loin_back", (-6, -15, -6, 6, 1, -4.6), mat=cloth, tag="cloth")

    t = b.part("torso", chest)
    t.add("spine", (-2, -1, -3, 2, 25, 2), mat=ash, tag="bone")
    for i in range(4):
        y = 2.5 + i * 4.6
        x1 = 9.5 + (0.8 if i in (1, 2) else 0)
        both(t, "rib_f%d" % i, (2, y, 5, x1, y + 2.2, 7), mat=ash, tag="bone")
        both(t, "rib_s%d" % i, (x1 - 0.5, y, -5, x1 + 1.5, y + 2.2, 7), mat=ash, tag="bone")
        both(t, "rib_b%d" % i, (2, y, -6.5, x1, y + 2.2, -4.5), mat=ash, tag="bone")
    t.add("sternum", (-1.5, 2, 6, 1.5, 21, 8), mat=ash, tag="bone")
    t.add("yoke", (-14, 22, -6, 14, 27, 6), mat=bronze_d, tag="bronze")
    t.add("plate_top", (-12.5, 15, 5.5, 12.5, 24.5, 9), mat=bronze, tag="plate")
    t.add("plate_left", (7, 9, 6.5, 12.5, 15, 9), mat=bronze, tag="plate")
    t.add("plate_shard", (-12.5, 10, 6.5, -7, 15, 9), mat=bronze, tag="plate")
    t.add("backplate", (-12, 8, -8.5, 12, 25, -5.5), mat=bronze_d, tag="bronze")
    t.add("gorget", (-6, 26, -5, 6, 30, 5.5), mat=bronze, tag="bronze")
    t.add("quiver", (3, -2, -15, 11, 24, -8.5), mat=wood, tag="wood", rot=("z", 22.5, (7, 10, -11)))
    t.add("quiver_rim", (2.4, 22, -15.6, 11.6, 25, -7.9), mat=bronze, tag="bronze", rot=("z", 22.5, (7, 10, -11)))
    t.add("quiver_strap", (-9, 6, 8.6, 6, 9, 9.6), mat=wood, tag="wood", rot=("z", 22.5, (0, 8, 9)))
    for i, (x, z) in enumerate(((4.5, -13.5), (7, -11), (9, -13.5))):
        t.add("shaft%d" % i, (x, 25, z, x + 1, 33 + i, z + 1), mat=wood, tag="wood", rot=("z", 22.5, (7, 10, -11)))
    em = b.part("ember", chest, bright=True)
    em.add("coal", (-5, 5, -3, 5, 17, 3.5), mat=ember, tag="ember")
    em.add("coal_hot", (-3, 8, 3.5, 3, 14, 4.6), mat=hot, tag="ember")
    em.add("coal_low", (-3.5, 2, -2, 3.5, 5, 2.5), mat=ember, tag="ember")
    for i, (x, z) in enumerate(((4.2, -13.8), (6.7, -11.3), (8.7, -13.8))):
        em.add("fletch%d" % i, (x, 33 + i, z, x + 1.6, 37 + i, z + 1.6), mat=ember, tag="ember",
               rot=("z", 22.5, (7, 10, -11)))

    h = b.part("head", head)
    h.add("skull", (-8, 0, -8, 8, 14, 8), mat=ash, tag="skullface")
    h.add("brim", (-11.5, 11, -11.5, 11.5, 13, 11.5), mat=bronze, tag="plate")
    h.add("dome", (-8.8, 13, -8.8, 8.8, 19, 8.8), mat=bronze, tag="plate")
    h.add("dome_top", (-6, 19, -6, 6, 21, 6), mat=bronze_d, tag="bronze")
    h.add("nasal", (-1.5, 6, 8, 1.5, 13, 9.5), mat=bronze, tag="bronze")
    h.add("crest", (-1.2, 21, -5, 1.2, 28, 5), mat=bronze, tag="plate")
    h.add("ray_a", (-1, 27, 5, 1, 30, 8), mat=bronze, tag="plate", rot=("x", -22.5, (0, 28, 5)))
    h.add("ray_b", (-1, 28, -1.5, 1, 32, 1.5), mat=bronze, tag="plate")
    h.add("ray_stub", (-1, 26, -8, 1, 28, -5), mat=bronze_d, tag="bronze")
    both(h, "cheek", (8, 2, -3, 9.5, 12, 4), mat=bronze_d, tag="bronze")
    ey = b.part("eyes", head, bright=True)
    both(ey, "eye", (2.5, 6.5, 7.6, 6, 9.5, 8.5), mat=ember, tag="ember")
    both(ey, "pupil", (3.5, 7.2, 8.4, 5, 8.6, 8.9), mat=hot, tag="ember")
    j = b.part("jaw", jaw)
    j.add("jaw", (-7, -5, -5, 7, 0.5, 8.2), mat=ash, tag="jawface")
    j.add("chin", (-3, -6.5, 5, 3, -4.5, 8.6), mat=char, tag="bone")

    for side, n in SIDES:
        arm = b.bone("arm_" + n, chest, (side * 14.5, 23, 0))
        fore = b.bone("fore_" + n, arm, (0, -22, 0), rest=(-10, 0, 0))
        a = b.part("arm_" + n, arm)
        add(a, "humerus", (-2.3, -22, -2.3, 2.3, 1, 2.3), side, mat=ash, tag="bone")
        add(a, "joint", (-3, -3, -3, 3.5, 3, 3), side, mat=char, tag="bone")
        if side > 0:
            add(a, "pauldron", (-3.5, 0, -6.5, 8, 6.5, 6.5), side, mat=bronze, tag="plate")
            add(a, "pauldron_low", (-2.5, -6, -5.5, 8.5, 0.5, 5.5), side, mat=bronze_d, tag="bronze")
            add(a, "pauldron_spike", (3, 6.5, -1.5, 6, 11, 1.5), side, mat=bronze, tag="plate")
        else:
            add(a, "sleeve", (-3.3, -11, -3.3, 3.6, 2, 3.3), side, mat=cloth, tag="cloth")
            add(a, "sleeve_rag", (-3.6, -16, -1, -1.5, -10, 3.5), side, mat=cloth, tag="cloth")
        f = b.part("fore_" + n, fore)
        add(f, "radius", (-2, -22, -2, 2, 1, 2), side, mat=ash, tag="bone")
        add(f, "vambrace", (-3, -15, -3, 3.2, -4, 3), side, mat=bronze, tag="plate")
        add(f, "hand", (-3, -27.5, -2.5, 3, -21.5, 2.5), side, mat=char, tag="bone")
        add(f, "fingers", (-3, -30, -1, 3, -27, 2.8), side, mat=ash, tag="bone")
        leg = b.bone("leg_" + n, hips, (side * 6, -2, 0))
        shin = b.bone("shin_" + n, leg, (0, -25, 0))
        l = b.part("leg_" + n, leg)
        add(l, "femur", (-2.5, -25, -2.5, 2.5, 2, 2.5), side, mat=ash, tag="bone")
        add(l, "cuisse", (-3.8, -14, -3.6, 4, -2, 4.2), side, mat=bronze_d, tag="bronze")
        add(l, "knee", (-3.5, -27.5, -1, 3.5, -22.5, 5), side, mat=bronze, tag="plate")
        k = b.part("shin_" + n, shin)
        add(k, "tibia", (-2, -24, -2, 2, 1, 2), side, mat=ash, tag="bone")
        add(k, "greave", (-3.4, -20, -3.2, 3.4, -5, 4.2), side, mat=bronze, tag="plate")
        add(k, "boot", (-3.6, -27, -4.5, 3.6, -22.5, 8.5), side, mat=soot, tag="soot")
        add(k, "boot_cap", (-3.9, -27, 5, 3.9, -24, 9), side, mat=bronze_d, tag="bronze")

    cp = b.part("cape", cape)
    for i, (x0, x1, ln) in enumerate(((-13, -8, 38), (-8.5, -3, 44), (-3.5, 2.5, 33), (2, 8, 41), (7.5, 13, 30))):
        cp.add("strip%d" % i, (x0, -ln, -2 + (i % 2) * 0.6, x1, 2, -0.6 + (i % 2) * 0.6), mat=cloth, tag="cape")
    cp.add("clasp", (-13.5, -1, -2.6, 13.5, 3, 0.4), mat=bronze_d, tag="bronze")

    fore_l = [bn for bn in b.bones if bn.name == "fore_l"][0]
    def bow_of(name, draw):
        """The bow in his left fist; ``draw`` 0 at rest, 1 half drawn, 2 at full draw with the arrow on the string."""
        bow = b.part(name, fore_l)
        bow.add("grip", (-1.6, -27, -4, 1.6, -23, 4), mat=bronze_d, tag="bronze")
        for s_, tag in ((1, "u"), (-1, "d")):
            for i, (z0, z1, y0) in enumerate(((3.5, 12, -27.5), (11, 19, -26), (18, 23, -24))):
                za, zb = (z0, z1) if s_ > 0 else (-z1, -z0)
                bow.add("limb_%s%d" % (tag, i), (-1.1, y0, za, 1.1, y0 + 2.6, zb), mat=wood, tag="wood")
            za, zb = (21.5, 23.5) if s_ > 0 else (-23.5, -21.5)
            bow.add("nock_%s" % tag, (-1.4, -22.4, za, 1.4, -19.4, zb), mat=bronze, tag="plate")
        if draw == 0:
            bow.add("string", (-0.3, -20.6, -22.5, 0.3, -20, 22.5), mat=string, tag="string")
            return bow
        # the string comes back toward the elbow in two straight lengths from the nocks (a model turns in steps of
        # 22.5 degrees: half drawn they run at 22.5, at full draw at 45, which brings the fingers back to the elbow)
        angle = 45.0 if draw == 2 else 22.5
        reach = 22.5 / math.cos(math.radians(angle))
        bow.add("string_u", (-0.3, -20.6, 22.5 - reach, 0.3, -20, 22.5), mat=string, tag="string",
                rot=("x", angle, (0, -20.3, 22.5)))
        bow.add("string_d", (-0.3, -20.6, -22.5, 0.3, -20, -22.5 + reach), mat=string, tag="string",
                rot=("x", -angle, (0, -20.3, -22.5)))
        back = -20.3 + 22.5 * math.tan(math.radians(angle))
        # the arrow on the string: nock at the fingers, the shaft past the grip, the head out in front
        bow.add("shaft", (1.7, back - 30, -0.5, 2.7, back, 0.5), mat=wood, tag="wood")
        bow.add("head", (1.0, back - 34, -1.2, 3.4, back - 30, 1.2), mat=bronze, tag="plate")
        bow.add("head_up", (1.7, back - 33.5, -1.9, 2.7, back - 30, 1.9), mat=bronze_d, tag="plate")
        bow.add("point", (1.85, back - 36.5, -0.35, 2.55, back - 34, 0.35), mat=hot, tag="ember")
        bow.add("bind", (1.3, back - 28.5, -0.9, 3.1, back - 27, 0.9), mat=ember, tag="ember")
        bow.add("vane_a", (0.3, back - 7, -0.25, 4.1, back - 1.2, 0.25), mat=cloth, tag="cloth")
        bow.add("vane_b", (1.95, back - 7, -1.9, 2.45, back - 1.2, 1.9), mat=cloth, tag="cloth")
        return bow

    bow_of("bow", 0)
    # the same bow twice more, hidden until he draws (BossBody.hide): half drawn and at full draw
    bow_of("drawn_half", 1).alt = True
    bow_of("drawn_full", 2).alt = True
    b.point("hand_l", fore_l, (0, -25, 0))
    b.point("weapon", fore_l, (0, -25, 0))
    b.point("hand_r", [bn for bn in b.bones if bn.name == "fore_r"][0], (0, -25, 0))
    b.point("head", head, (0, 7, 4))
    b.point("mouth", jaw, (0, 0, 8))
    b.point("heart", chest, (0, 10, 4))

    speckle(b, char, 0.3, 3, tags=("bone", "skullface", "jawface"), cell=4.0, base=ash)
    speckle(b, soot, 0.03, 5, tags=("bone", "skullface", "jawface"))
    speckle(b, bronze_d, 0.2, 7, tags=("plate",), cell=5.0, base=bronze)
    speckle(b, soot, 0.02, 9, tags=("plate", "bronze"))
    speckle(b, soot, 0.25, 11, tags=("cape", "cloth"), cell=2.0)
    glow(b, ("ember",), 0.3)

    @b.paint
    def _burning_hems(P):                          # the strips of the cloak still glow where they end
        if P.tag == "cape" and P.face.dir not in ("up", "down"):
            h_, w_ = P.ramp.shape
            P.ramp[h_ - 1:, :] = ember
            if h_ > 3:
                glint = noise(P, 21) < 0.45
                row = np.zeros((h_, w_), dtype=bool)
                row[h_ - 3:h_ - 1, :] = True
                P.set(row & glint, ember)
            P.light[h_ - 1:, :] += 0.3

    f = h.get("skull").face("south")               # 16 wide, 14 high: sockets and the hole of a nose
    for u0 in (2, 10):
        f.rect_fill(u0, 4, u0 + 4, 8, hx("#120f0e"))
    f.rect_fill(7, 8, 9, 11, hx("#120f0e"))
    f.rect_fill(1, 12, 15, 13, hx("#120f0e"))
    for u in range(2, 14, 2):
        f.px(u, 13, hx("#d8cfc0"))
    g = j.get("jaw").face("south")
    for u in range(1, g.w - 1, 2):
        g.px(u, 0, hx("#d8cfc0"))
        g.px(u + 1, 0, hx("#120f0e"))
    s = t.get("plate_top").face("south")           # half a sun, struck into the bronze
    cx = s.w // 2
    for (du, v) in ((0, 2), (-1, 3), (0, 3), (1, 3), (-2, 4), (2, 4), (-1, 4), (0, 4), (1, 4), (-4, 5), (4, 5), (-3, 2), (3, 2), (0, 0)):
        s.px(cx + du, v, hx("#f0c070"))
    return b


# ================================================================================================ Pathwarden
def pathwarden():
    """The gate that walks. A giant in plate the colour of a portcullis: the visor is a grille with one azure eye
    and one crimson eye behind it, the breastplate carries the gate in relief, the left side is trimmed in azure and
    the right in crimson, and each fist holds a blade of that colour as long as a tree."""
    b = Boss("pathwarden")
    b.size, b.scale_ref = 3.05, 1.0
    iron, iron_d, iron_l, steel, azure, azure_l, crimson, crimson_l, cloth, white = ramps(
        b, "#8a909b", "#5c616d", "#b9c0cc", "#30333c", "#3f9df2", "#bfe6ff", "#d62a38", "#ffc0b8", "#343846", "#e6e9f0",
        noise_=0.03)

    hips = b.bone("hips", None, (0, 56, 0))
    chest = b.bone("chest", hips, (0, 13, 0), rest=(-3, 0, 0))
    head = b.bone("head", chest, (0, 33, 0), rest=(3, 0, 0))
    tabard = b.bone("tabard", hips, (0, 2, 9.5))
    cape = b.bone("cape", chest, (0, 28, -11))

    p = b.part("pelvis", hips, shadow=True)
    p.add("mail", (-14, -7, -8, 14, 9, 8), mat=steel, tag="mail")
    p.add("belt", (-15.5, 4, -9.5, 15.5, 9.5, 9.5), mat=iron_d, tag="plate")
    p.add("belt_boss", (-4, 3, 9.5, 4, 10.5, 11.5), mat=iron_l, tag="trim")
    both(p, "tasset", (9.5, -15, -8.5, 16.5, 4, 8.5), mat=iron, tag="plate")
    both(p, "tasset_rim", (9, -16.5, -9, 17, -14.5, 9), mat=iron_l, tag="trim")
    p.add("fauld_back", (-10, -12, -10, 10, 4, -8), mat=iron, tag="plate")
    p.add("codpiece", (-5, -9, 7, 5, 4, 9.6), mat=iron_d, tag="plate")

    t = b.part("torso", chest)
    t.add("breast", (-17, -3, -10, 17, 26, 11), mat=iron, tag="plate")
    t.add("chest_front", (-14, 7, 11, 14, 25, 13.5), mat=iron_l, tag="trim")
    t.add("gate_frame", (-10.5, 8, 13.5, 10.5, 24, 14.6), mat=iron_d, tag="plate")
    for i, x in enumerate((-8, -4.2, -1, 2.2, 6)):
        t.add("gate_bar%d" % i, (x, 9, 14.6, x + 2, 23, 15.6), mat=steel, tag="bars")
    t.add("gate_cross_a", (-9.5, 13, 14.4, 9.5, 14.5, 15.2), mat=steel, tag="bars")
    t.add("gate_cross_b", (-9.5, 18, 14.4, 9.5, 19.5, 15.2), mat=steel, tag="bars")
    t.add("abdomen", (-13, -5, -9, 13, 4, 10), mat=iron_d, tag="plate")
    t.add("back_ridge", (-3, 2, -12.5, 3, 25, -10), mat=iron_d, tag="plate")
    t.add("gorget", (-10, 25, -9, 10, 31, 9), mat=iron_d, tag="plate")
    t.add("collar", (-11.5, 29, -10.5, 11.5, 33, 10.5), mat=iron_l, tag="trim")
    t.add("inlay_l", (17, 2, -6, 18, 22, 7), mat=crimson, tag="crimson")
    t.add("inlay_r", (-18, 2, -6, -17, 22, 7), mat=azure, tag="azure")

    h = b.part("head", head)
    h.add("helm", (-9, 0, -9, 9, 17, 9), mat=iron, tag="plate")
    h.add("helm_top", (-7, 17, -7, 7, 19.5, 7), mat=iron_d, tag="plate")
    h.add("visor_dark", (-7, 5, 8.4, 7, 12.5, 9.4), mat=steel, tag="dark")
    for i, x in enumerate((-6.2, -3.4, -0.7, 2, 4.8)):
        h.add("visor_bar%d" % i, (x, 4, 9.2, x + 1.4, 13.5, 10.4), mat=iron_l, tag="trim")
    h.add("visor_top", (-8, 12.5, 8.6, 8, 14.5, 10.8), mat=iron_d, tag="plate")
    h.add("visor_low", (-8, 2.5, 8.6, 8, 4.5, 10.8), mat=iron_d, tag="plate")
    h.add("crest", (-1.5, 17, -10, 1.5, 23, 10), mat=iron_d, tag="plate")
    for i, z in enumerate((-8, -3.5, 1, 5.5)):
        h.add("crest_tooth%d" % i, (-1.5, 23, z, 1.5, 26, z + 2.5), mat=iron_l, tag="trim")
    both(h, "tower", (9, 6, -3.5, 12.5, 21, 3.5), mat=iron_d, tag="plate")
    both(h, "tower_cap", (8.6, 21, -4, 13, 23.5, 4), mat=iron_l, tag="trim")
    h.add("cheek_l", (9, 1, -2, 9.8, 6, 6), mat=crimson, tag="crimson")
    h.add("cheek_r", (-9.8, 1, -2, -9, 6, 6), mat=azure, tag="azure")
    ey = b.part("eyes", head, bright=True)
    ey.add("eye_l", (1.8, 8, 8.9, 6, 10.5, 9.7), mat=crimson_l, tag="lit")
    ey.add("eye_r", (-6, 8, 8.9, -1.8, 10.5, 9.7), mat=azure_l, tag="lit")

    tb = b.part("tabard", tabard)
    tb.add("cloth", (-7.5, -36, 0, 7.5, 2, 1.2), mat=cloth, tag="tabard")
    tb.add("hem_a", (-7.5, -41, 0, -2, -35, 1.2), mat=cloth, tag="tabard")
    tb.add("hem_b", (2.5, -39, 0, 7.5, -35, 1.2), mat=cloth, tag="tabard")
    cpp = b.part("cape", cape)
    for i, (x0, x1, ln) in enumerate(((-16, -9, 37), (-9.5, -3, 40), (-3.5, 3.5, 42), (3, 9.5, 39), (9, 16, 36))):
        cpp.add("fold%d" % i, (x0, -ln, -1.5 + (i % 2) * 0.7, x1, 2, 0 + (i % 2) * 0.7), mat=cloth, tag="cape")
    cpp.add("yoke", (-16.5, -1, -2, 16.5, 3, 1), mat=iron_d, tag="plate")

    for side, n in SIDES:
        tint_, tag_ = (crimson, "crimson") if side > 0 else (azure, "azure")
        arm = b.bone("arm_" + n, chest, (side * 23, 24, 0))
        fore = b.bone("fore_" + n, arm, (side * 1, -25, 0), rest=(-8, 0, 0))
        a = b.part("arm_" + n, arm)
        add(a, "mail", (-5.5, -25, -5.5, 6, 2, 5.5), side, mat=steel, tag="mail")
        add(a, "rerebrace", (-6.5, -18, -6.5, 7, -6, 6.5), side, mat=iron, tag="plate")
        add(a, "pauldron", (-8, -3, -10, 12, 9, 10), side, mat=iron, tag="plate")
        add(a, "pauldron_top", (-6, 9, -8, 10, 12, 8), side, mat=iron_d, tag="plate")
        add(a, "pauldron_rim", (-8.5, -4.5, -10.5, 12.5, -2.5, 10.5), side, mat=iron_l, tag="trim")
        add(a, "pauldron_inlay", (12, -1, -7, 13, 7, 7), side, mat=tint_, tag=tag_)
        for i, z in enumerate((-7, -1.5, 4)):
            add(a, "pauldron_tooth%d" % i, (4, 12, z, 8, 16, z + 3), side, mat=iron_l, tag="trim")
        f = b.part("fore_" + n, fore)
        add(f, "gauntlet", (-6.5, -24, -6.5, 7, 1, 6.5), side, mat=iron, tag="plate")
        add(f, "cuff", (-7.5, -8, -7.5, 8, -2, 7.5), side, mat=iron_l, tag="trim")
        add(f, "couter", (-5, -1, -8.5, 5.5, 5, -5), side, mat=iron_d, tag="plate")
        add(f, "fist", (-6.5, -32, -6.5, 7, -24, 7), side, mat=iron_d, tag="plate")
        add(f, "knuckle", (-7, -31, 3, 7.5, -27, 8.2), side, mat=iron_l, tag="trim")
        add(f, "band", (7, -20, -4, 7.8, -10, 4), side, mat=tint_, tag=tag_)
        leg = b.bone("leg_" + n, hips, (side * 8.5, -2, 0))
        shin = b.bone("shin_" + n, leg, (0, -26, 0))
        l = b.part("leg_" + n, leg)
        add(l, "cuisse", (-7, -26, -7, 7, 2, 7), side, mat=iron, tag="plate")
        add(l, "cuisse_ridge", (-2, -22, 7, 2, -2, 8.5), side, mat=iron_d, tag="plate")
        add(l, "knee", (-6, -31, 5, 6, -22, 10), side, mat=iron_l, tag="trim")
        add(l, "knee_spike", (-1.5, -27.5, 10, 1.5, -24.5, 13), side, mat=iron_d, tag="plate")
        k = b.part("shin_" + n, shin)
        add(k, "greave", (-6.5, -22, -6.5, 6.5, 1, 7), side, mat=iron, tag="plate")
        add(k, "greave_ridge", (-1.5, -20, 7, 1.5, -4, 8.2), side, mat=iron_l, tag="trim")
        add(k, "sabaton", (-7.5, -28, -8, 7.5, -21, 12), side, mat=iron_d, tag="plate")
        add(k, "toe", (-6.5, -28, 12, 6.5, -23.5, 15.5), side, mat=iron, tag="plate")
        add(k, "ankle", (6.5, -18, -3, 7.3, -8, 3), side, mat=tint_, tag=tag_)
        # the blade of this side: a hilt in the fist, then two lengths of lit blade
        hilt = b.part("hilt_" + n, fore)
        add(hilt, "grip", (-1.6, -29.6, -7, 1.6, -26.4, 7.5), side, mat=steel, tag="mail")
        add(hilt, "pommel", (-2.6, -30.6, -11, 2.6, -25.4, -7), side, mat=iron_l, tag="trim")
        add(hilt, "guard", (-8, -30.2, 7.5, 8, -25.8, 10.5), side, mat=iron_d, tag="plate")
        add(hilt, "guard_gem", (-2, -30.8, 8, 2, -25.2, 10), side, mat=tint_, tag=tag_)
        light = crimson_l if side > 0 else azure_l
        bl = b.part("blade_" + n, fore, bright=True)
        add(bl, "blade", (-4, -28.9, 10.5, 4, -27.1, 52), side, mat=tint_, tag="lit")
        add(bl, "core", (-1.2, -29.3, 11, 1.2, -26.7, 52), side, mat=light, tag="lit")
        tipb = b.bone("tip_" + n, fore, (0, -28, 52))
        bt = b.part("blade_tip_" + n, tipb, bright=True)
        add(bt, "blade", (-4, -0.9, 0, 4, 0.9, 26), side, mat=tint_, tag="lit")
        add(bt, "core", (-1.2, -1.3, 0, 1.2, 1.3, 24), side, mat=light, tag="lit")
        add(bt, "point", (-2.4, -0.9, 26, 2.4, 0.9, 32), side, mat=tint_, tag="lit")
        add(bt, "point_tip", (-1, -0.9, 32, 1, 0.9, 36), side, mat=light, tag="lit")
        b.point("hand_" + n, fore, (0, -28, 0))
        b.point("blade_" + n, tipb, (0, 0, 36))
    b.point("weapon", [bn for bn in b.bones if bn.name == "tip_r"][0], (0, 0, 36))
    b.point("head", head, (0, 9, 6))
    b.point("mouth", head, (0, 6, 10))

    speckle(b, iron_d, 0.22, 3, tags=("plate",), cell=5.0, base=iron)
    speckle(b, steel, 0.008, 5, tags=("plate", "trim"))
    speckle(b, iron_d, 0.45, 7, tags=("mail",), cell=1.0)
    speckle(b, steel, 0.2, 9, tags=("tabard", "cape"), cell=3.0)
    edge(b, iron_l, ("plate",), rows=1, where="top")
    glow(b, ("lit", "azure", "crimson"), 0.22)

    @b.paint
    def _rivets(P):                                # a rivet every fourth texel along the lower edge of a plate
        if P.tag == "plate" and P.face.dir not in ("up", "down"):
            h_, w_ = P.ramp.shape
            if h_ >= 6 and w_ >= 6:
                P.ramp[h_ - 2, 1::4] = steel

    c = tb.get("cloth").face("south")              # the gate on his tabard: an arch and its bars
    w_ = c.w
    for v in range(8, 26):
        for u in (3, w_ - 4):
            c.px(u, v, hx("#e6e9f0"))
    for u in range(4, w_ - 4):
        c.px(u, 8, hx("#e6e9f0"))
        if u % 3 == 0:
            for v in range(10, 26):
                c.px(u, v, hx("#aeb4c0"))
    for u in range(4, w_ - 4):
        c.px(u, 16, hx("#aeb4c0"))
    return b


def all_bodies():
    return ([bridge_troll(), hollow_lurker(), mcnugget(), skuldugery(), pathwarden()] + shades.all_shades()
            + monsters.all_monsters() + dungeon_f1.all_f1() + dungeon_f2.all_f2() + dungeon_f3.all_f3())


# poses for the preview sheet: {id: {name: {bone: (pitch, yaw, roll)}}}
_WINDUP = {"chest": (14, -25, 0), "arm_r": (150, 0, -20), "fore_r": (40, 0, 0), "arm_l": (-30, 0, 20),
           "head": (-10, 20, 0), "jaw": (-18, 0, 0)}
_WALK = {"leg_l": (-28, 0, 0), "shin_l": (10, 0, 0), "leg_r": (24, 0, 0), "shin_r": (30, 0, 0),
         "arm_l": (20, 0, 0), "arm_r": (-20, 0, 0), "chest": (-4, 6, 0)}
POSES = {
    "bridge_troll": {"windup": _WINDUP, "walk": _WALK},
    "hollow_lurker": {"windup": _WINDUP, "reach": {"arm_l": (80, 0, 10), "arm_r": (95, 0, -10), "fore_l": (10, 0, 0),
                                                  "jaw": (-30, 0, 0), "tail1": (-12, 0, 0), "tail2": (-14, 0, 0)}},
    "mcnugget": {"flap": {"arm_l": (0, 0, 70), "arm_r": (0, 0, -70), "chest": (20, 0, 0), "jaw": (-25, 0, 0),
                          "leg_l": (-30, 0, 0), "leg_r": (25, 0, 0)}},
    "skuldugery": {"draw": {"arm_l": (88, 0, 8), "fore_l": (4, 0, 0), "arm_r": (70, 0, -30), "fore_r": (95, 0, 0),
                            "chest": (0, 35, 0), "head": (0, -30, 0)}, "walk": _WALK},
    "pathwarden": {"windup": {"chest": (10, -20, 0), "arm_r": (160, 0, -15), "fore_r": (20, 0, 0),
                              "arm_l": (40, 0, 30), "fore_l": (30, 0, 0)}, "walk": _WALK},
}
POSES.update(shades.POSES)
POSES.update(monsters.POSES)
POSES.update(dungeon_f1.POSES)
POSES.update(dungeon_f2.POSES)
POSES.update(dungeon_f3.POSES)
