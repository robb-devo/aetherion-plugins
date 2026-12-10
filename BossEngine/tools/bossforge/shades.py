"""The shades of the Exile's rifts (Items ``world/ExileRifts``): twelve bodies, three for each district.

A rift bleeds the evening that froze the island. What climbs out of it is what was there that evening, burnt down
to a dark shape with the district's light in its eyes and seams: the Sun Guard in the crater, the cast in the
theatre, the star readers in the observatory, the gardeners and what the roots made of them in the Root-Ground.

All twelve stand on the frame of the humanoid moves (de.aetherion.bossengine.body.BodyMoves): hips > chest > head,
arm_l/arm_r > fore_l/fore_r, leg_l/leg_r, or tail1 > tail2 for the one that floats. Ten parts each, no more: the
codes 9179..9300 are all the room there is between the T1 bodies and the props.
"""
from bossforge import Boss, add, both, glow, speckle
from forge import ramp

SIDES = ((1, "l"), (-1, "r"))


def ramps(b, *cols, noise_=0.04):
    return [b.ramp(ramp(c, noise=noise_)) for c in cols]


# ------------------------------------------------------------------------------------------------ the frame
def frame(b, hunch=0.0, wide=1.0, arm=1.0, floating=False, hip=25.0, neck=19.0):
    """The bones. ``hunch`` tips the chest forward (degrees), ``wide`` spreads shoulders and hips, ``arm`` is the
    length of an arm against a man's, ``floating`` trades the legs for two lengths of robe."""
    B = {}
    B["hips"] = b.bone("hips", None, (0, hip, 0))
    B["chest"] = b.bone("chest", B["hips"], (0, 7, 0), rest=(-hunch, 0, 0))
    B["head"] = b.bone("head", B["chest"], (0, neck, 1), rest=(hunch * 0.7, 0, 0))
    for side, n in SIDES:
        B["arm_" + n] = b.bone("arm_" + n, B["chest"], (side * 9.6 * wide, neck - 4, 0))
        B["fore_" + n] = b.bone("fore_" + n, B["arm_" + n], (0, -10 * arm, 0), rest=(-12, 0, 0))
    if floating:
        B["tail1"] = b.bone("tail1", B["hips"], (0, -3, -1))
        B["tail2"] = b.bone("tail2", B["tail1"], (0, -10, -2))
    else:
        for side, n in SIDES:
            B["leg_" + n] = b.bone("leg_" + n, B["hips"], (side * 3.7 * wide, -1, 0))
    B["arm_len"] = 10.0 * arm
    return B


def arms(b, B, upper, fore, hand, thick=2.4, pad=None, cuff=None, claws=None):
    """Both arms; returns the two forearm parts so a body can put something in a hand."""
    ln = B["arm_len"]
    out = {}
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "upper", (-thick, -ln - 0.5, -thick, thick, 2, thick), side, mat=upper, tag="cloth")
        if pad is not None:
            add(a, "pad", (-thick - 1.2, -1.5, -thick - 1.2, thick + 1.6, 3.6, thick + 1.2), side, mat=pad, tag="trim")
        f = b.part("fore_" + n, B["fore_" + n])
        add(f, "fore", (-thick + 0.4, -ln, -thick + 0.4, thick - 0.4, 0.5, thick - 0.4), side, mat=fore, tag="ink")
        if cuff is not None:
            add(f, "cuff", (-thick - 0.3, -ln + 0.5, -thick - 0.3, thick + 0.3, -ln + 3.5, thick + 0.3), side, mat=cuff, tag="trim")
        add(f, "hand", (-thick + 0.1, -ln - 3.4, -thick + 0.1, thick - 0.1, -ln, thick - 0.1), side, mat=hand, tag="ink")
        if claws is not None:
            for i, x in enumerate((-1.9, -0.4, 1.1)):
                add(f, "claw%d" % i, (x, -ln - 7.4, 0.6, x + 0.9, -ln - 3.2, 1.8), side, mat=claws, tag="pale")
        out[n] = f
    return out


def legs(b, B, thigh, shin, boot, thick=2.9, skirt=None):
    for side, n in SIDES:
        leg = b.part("leg_" + n, B["leg_" + n])
        add(leg, "thigh", (-thick, -12, -thick, thick, 1, thick), side, mat=thigh, tag="cloth")
        add(leg, "shin", (-thick + 0.5, -21, -thick + 0.5, thick - 0.5, -12, thick - 0.5), side, mat=shin, tag="ink")
        add(leg, "boot", (-thick, -hipdrop(B), -thick, thick, -20, thick + 2.2), side, mat=boot, tag="trim")
        if skirt is not None:
            add(leg, "skirt", (-thick - 0.7, -9, -thick - 0.7, thick + 0.7, 1.5, thick + 0.7), side, mat=skirt, tag="cloth")


def hipdrop(B):
    return B["hips"].pivot[1] - 1.0


def robe_tail(b, B, cloth, seam):
    for name, w, d, ln in (("tail1", 6.6, 5.0, 11.0), ("tail2", 4.6, 3.8, 12.0)):
        q = b.part(name, B[name])
        q.add("cloth", (-w, -ln, -d, w, 2, d - 0.6), mat=cloth, tag="cloth")
        q.add("tatter_a", (-w - 0.7, -ln + 3, -d + 1, -w + 1.4, -ln + 8, d - 2), mat=cloth, tag="cloth")
        q.add("tatter_b", (w - 1.8, -ln - 2.5, -d + 0.6, w + 0.5, -ln + 4, d - 2.6), mat=cloth, tag="cloth")
        q.add("seam", (-0.8, -ln + 1, d - 0.6, 0.8, 1, d + 0.1), mat=seam, tag="light")


def finish(b, ink, light, soot=0.16, motes=0.03):
    """What every shade shares: soot through the cloth, a few motes of the district's light in the dark of it,
    hems eaten to a darker edge, and its lights painted lit."""
    speckle(b, ink, soot, 5, tags=("cloth",), cell=3.0)
    speckle(b, light, motes, 9, tags=("ink",))
    glow(b, ("light",), 0.32)

    @b.paint
    def _hem(P):
        if P.tag == "cloth" and P.face.dir not in ("up", "down"):
            P.light[-1:, :] -= 0.16
    return b


def eyes(b, B, light, pale, y=5.6, x=2.0, z=5.6, w=2.2, h=1.1):
    e = b.part("eyes", B["head"], bright=True)
    both(e, "eye", (x, y, z, x + w, y + h, z + 0.6), mat=light, tag="light")
    both(e, "eye_in", (x + 0.4, y + 0.25, z + 0.5, x + w - 0.6, y + h - 0.25, z + 0.9), mat=pale, tag="light")
    return e


# ================================================================================================ the crater
def shade_sunguard():
    """Ash of the Sun Guard: a gaunt soldier of ash in what the fire left of his kit. An open sallet with a sun
    crest, a tabard in tatters, a short sword that still holds a line of heat."""
    b = Boss("shade_sunguard")
    b.size, b.scale_ref = 1.0, 1.0
    ash, soot, steel, gold, ember, hot, cloth = ramps(b, "#5a5650", "#2a2725", "#6a6660", "#b88a30", "#ff9a28", "#ffe2a0", "#6a3a22")
    B = frame(b, hunch=4)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("waist", (-6.2, -3, -3.4, 6.2, 7, 3.4), mat=ash, tag="ink")
    p.add("belt", (-6.8, 3, -4, 6.8, 5.6, 4), mat=steel, tag="trim")
    p.add("tabard_f", (-4.2, -15, 3.5, 4.2, 3.2, 4.6), mat=cloth, tag="cloth")
    p.add("tabard_b", (-4.2, -12, -4.6, 4.2, 3.2, -3.5), mat=cloth, tag="cloth")
    t = b.part("torso", B["chest"])
    t.add("ribs", (-7.4, 0, -3.8, 7.4, 16, 3.8), mat=ash, tag="ink")
    t.add("plate", (-7.9, 5, -4.3, 7.9, 16.6, 4.5), mat=steel, tag="trim")
    t.add("tabard", (-4.4, 0.5, 4.5, 4.4, 14, 5.2), mat=cloth, tag="cloth")
    t.add("sun", (-1.6, 7.4, 5.2, 1.6, 10.6, 5.7), mat=gold, tag="trim")
    both(t, "ray", (1.9, 8.5, 5.2, 3.3, 9.5, 5.6), mat=gold, tag="trim")
    t.add("crack", (-0.5, 3, 4.6, 0.5, 7, 5.3), mat=ember, tag="light")
    h = b.part("head", B["head"])
    h.add("skull", (-4.8, 0, -4.8, 4.8, 9.6, 4.8), mat=soot, tag="ink")
    h.add("sallet", (-5.6, 5.2, -5.8, 5.6, 11.4, 5.6), mat=steel, tag="trim")
    h.add("tail", (-4.6, 3, -7.4, 4.6, 6.6, -5.2), mat=steel, tag="trim")
    h.add("crest", (-0.7, 11.2, -5, 0.7, 13.6, 4.4), mat=gold, tag="trim")
    both(h, "cheek", (4.6, 1.4, -1, 5.6, 5.4, 4.4), mat=steel, tag="trim")
    eyes(b, B, ember, hot, y=5.9, z=4.8)
    f = arms(b, B, ash, soot, soot, pad=steel, cuff=steel)
    sword = f["r"]
    ln = B["arm_len"]
    sword.add("grip", (-0.8, -ln - 2.6, -3, 0.8, -ln - 1, 3.4), mat=cloth, tag="trim")
    sword.add("guard", (-3.2, -ln - 2.8, 3.4, 3.2, -ln - 0.8, 4.8), mat=gold, tag="trim")
    sword.add("blade", (-1.5, -ln - 2.3, 4.8, 1.5, -ln - 1.3, 20), mat=steel, tag="trim")
    sword.add("heat", (-0.5, -ln - 2.45, 6, 0.5, -ln - 1.15, 18), mat=ember, tag="light")
    sword.add("tip", (-0.8, -ln - 2.3, 20, 0.8, -ln - 1.3, 23), mat=steel, tag="trim")
    legs(b, B, ash, soot, steel, skirt=None)
    b.point("hand_r", B["fore_r"], (0, -ln - 2, 0))
    b.point("weapon", B["fore_r"], (0, -ln - 2, 20))
    b.point("head", B["head"], (0, 5, 4))
    speckle(b, ember, 0.03, 13, tags=("trim",))
    return finish(b, soot, ember)


def shade_guardsman():
    """Scorched Guardsman: broad, charred black plate with the fire still in its cracks, a kettle helm pulled
    low, a pole axe."""
    b = Boss("shade_guardsman")
    b.size, b.scale_ref = 1.0, 1.0
    char, soot, iron, ember, hot, leather = ramps(b, "#2b2624", "#191615", "#45413f", "#ff7a1e", "#ffd890", "#4a2f20")
    B = frame(b, hunch=7, wide=1.12)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("waist", (-7.2, -3, -3.8, 7.2, 7, 3.8), mat=char, tag="ink")
    p.add("fauld_f", (-7.8, -6, 3.2, 7.8, 3, 4.8), mat=iron, tag="trim")
    p.add("fauld_b", (-7.8, -6, -4.8, 7.8, 3, -3.2), mat=iron, tag="trim")
    both(p, "tasset", (6.6, -8, -3.6, 8.6, 2, 3.6), mat=iron, tag="trim")
    t = b.part("torso", B["chest"])
    t.add("cuirass", (-8.8, 0, -4.6, 8.8, 16.6, 4.8), mat=iron, tag="trim")
    t.add("belly", (-7.6, 0.4, 4.8, 7.6, 8, 5.8), mat=iron, tag="trim")
    t.add("gorget", (-5.4, 15.4, -4.2, 5.4, 18.4, 4.6), mat=iron, tag="trim")
    t.add("crack_a", (-3.4, 4, 5.8, -2.4, 13, 6.2), mat=ember, tag="light")
    t.add("crack_b", (-2.4, 9, 5.8, 2.6, 10, 6.2), mat=ember, tag="light")
    t.add("crack_c", (1.8, 2, 5.8, 2.8, 9, 6.2), mat=ember, tag="light")
    h = b.part("head", B["head"])
    h.add("skull", (-5, 0, -5, 5, 9.4, 5), mat=soot, tag="ink")
    h.add("kettle", (-5.6, 6.4, -5.6, 5.6, 11.6, 5.6), mat=iron, tag="trim")
    h.add("brim", (-8, 5.6, -8, 8, 6.8, 8), mat=iron, tag="trim")
    h.add("knob", (-1.2, 11.6, -1.2, 1.2, 12.8, 1.2), mat=iron, tag="trim")
    eyes(b, B, ember, hot, y=3.4, z=5.0, w=2.4, h=1.3)
    f = arms(b, B, char, soot, iron, thick=2.8, pad=iron, cuff=iron)
    ln = B["arm_len"]
    axe = f["r"]
    axe.add("shaft", (-0.7, -ln - 2.6, -12, 0.7, -ln - 1.2, 22), mat=leather, tag="trim")
    axe.add("blade", (-0.6, -ln - 8.4, 14, 0.6, -ln + 1.6, 20.6), mat=iron, tag="trim")
    axe.add("edge", (-0.3, -ln - 9.4, 15.4, 0.3, -ln - 8.2, 19.4), mat=ember, tag="light")
    axe.add("beak", (-0.6, -ln + 1.2, 16, 0.6, -ln + 4.4, 18.2), mat=iron, tag="trim")
    axe.add("spike", (-0.5, -ln - 2.4, 22, 0.5, -ln - 1.4, 27), mat=iron, tag="trim")
    legs(b, B, char, soot, iron, thick=3.2)
    b.point("hand_r", B["fore_r"], (0, -ln - 2, 0))
    b.point("weapon", B["fore_r"], (0, -ln - 4, 18))
    b.point("head", B["head"], (0, 4, 4))
    speckle(b, ember, 0.05, 13, tags=("trim",))
    return finish(b, soot, ember)


def shade_caedmon():
    """Caedmon's Shadow: the captain as the crater remembers him. A great helm with horns that sweep up, a cape,
    the star where his heart was, and the mace."""
    b = Boss("shade_caedmon")
    b.size, b.scale_ref = 1.0, 1.0       # the mob stands at 1.35: so does he
    steel, dark, gold, ember, hot, cape, soot = ramps(b, "#3c3e56", "#1a1b2a", "#f0c04a", "#ff9a28", "#fff0c0", "#5a1c14", "#141218")
    B = frame(b, hunch=2, wide=1.18, arm=1.05)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("waist", (-7.4, -3, -3.8, 7.4, 7, 3.8), mat=dark, tag="ink")
    p.add("belt", (-8, 3.4, -4.4, 8, 6.2, 4.4), mat=gold, tag="trim")
    for j in range(3):
        p.add("lame%d" % j, (-7.8 - 0.3 * j, 0.6 - 3.2 * (j + 1), 3.4, 7.8 + 0.3 * j, 3.4 - 3.2 * j, 4.8 + 0.4 * j), mat=steel, tag="trim")
    p.add("cape_low", (-7, -20, -6.4, 7, 4, -4.4), mat=cape, tag="cloth")
    t = b.part("torso", B["chest"])
    t.add("cuirass", (-9.2, 0, -4.8, 9.2, 17, 5), mat=steel, tag="trim")
    t.add("swell", (-6.6, 6, 5, 6.6, 15, 6.4), mat=steel, tag="trim")
    t.add("collar", (-6, 16, -4.6, 6, 19, 5.4), mat=gold, tag="trim")
    t.add("star", (-1.6, 9, 6.4, 1.6, 12.2, 7.2), mat=hot, tag="light")
    t.add("star_h", (-3.6, 10.1, 6.4, 3.6, 11.1, 7), mat=ember, tag="light")
    t.add("star_v", (-0.5, 7, 6.4, 0.5, 14.2, 7), mat=ember, tag="light")
    t.add("cape", (-9, -4, -7, 9, 17, -4.8), mat=cape, tag="cloth")
    h = b.part("head", B["head"])
    h.add("helm", (-5.6, 0, -5.6, 5.6, 11.4, 5.6), mat=steel, tag="trim")
    h.add("brow", (-6, 6.6, 4.4, 6, 8.6, 6.4), mat=gold, tag="trim")
    h.add("nasal", (-0.7, 0.6, 5.6, 0.7, 7, 6.6), mat=gold, tag="trim")
    h.add("ridge", (-0.6, 11.4, -5.6, 0.6, 12.8, 5), mat=gold, tag="trim")
    both(h, "horn_a", (5.4, 7, -1.6, 8, 9.4, 1.2), mat=gold, tag="trim")
    both(h, "horn_b", (7.2, 8.8, -1.4, 9, 13, 0.8), mat=gold, tag="trim")
    both(h, "horn_c", (8, 12.6, -1, 9, 16.4, 0.2), mat=ember, tag="light")
    e = b.part("eyes", B["head"], bright=True)
    e.add("slit", (-4.4, 4.6, 5.6, 4.4, 5.8, 6.2), mat=ember, tag="light")
    e.add("slit_in", (-3.2, 4.9, 6.1, 3.2, 5.5, 6.5), mat=hot, tag="light")
    f = arms(b, B, dark, steel, steel, thick=2.9, pad=gold, cuff=gold)
    ln = B["arm_len"]
    mace = f["r"]
    mace.add("shaft", (-0.8, -ln - 2.7, -5, 0.8, -ln - 1.1, 18), mat=dark, tag="trim")
    mace.add("pommel", (-1.3, -ln - 3.2, -7, 1.3, -ln - 0.6, -5), mat=gold, tag="trim")
    mace.add("head", (-3, -ln - 4.9, 18, 3, -ln + 1.1, 24), mat=steel, tag="trim")
    mace.add("flange_h", (-4.4, -ln - 2.5, 19, 4.4, -ln - 1.3, 23), mat=gold, tag="trim")
    mace.add("flange_v", (-0.6, -ln - 6.3, 19, 0.6, -ln + 2.5, 23), mat=gold, tag="trim")
    mace.add("star", (-1.1, -ln - 3, 24, 1.1, -ln - 0.8, 26.4), mat=hot, tag="light")
    legs(b, B, dark, steel, steel, thick=3.3)
    b.point("hand_r", B["fore_r"], (0, -ln - 2, 0))
    b.point("weapon", B["fore_r"], (0, -ln - 2, 21))
    b.point("head", B["head"], (0, 5, 5))
    b.point("heart", B["chest"], (0, 10.5, 7))
    speckle(b, ember, 0.03, 13, tags=("trim",))
    return finish(b, soot, ember)


# ================================================================================================ the theatre
def shade_extra():
    """Faded Extra: one of the cast with nothing to say. A tailcoat gone grey-violet, a white mask with no face
    on it, and the cut ends of the threads still at the wrists."""
    b = Boss("shade_extra")
    b.size, b.scale_ref = 1.0, 1.0
    coat, ink, mask, rose, pale, gold = ramps(b, "#5c4470", "#241a2e", "#e8e2ea", "#e678dc", "#ffe0fa", "#c8a04a")
    B = frame(b, hunch=3, wide=0.94)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("waist", (-5.6, -3, -3.2, 5.6, 7, 3.2), mat=ink, tag="ink")
    both(p, "tail", (0.8, -17, -4.4, 5.2, 3, -3.2), mat=coat, tag="cloth")
    t = b.part("torso", B["chest"])
    t.add("coat", (-7, 0, -3.8, 7, 16, 3.8), mat=coat, tag="cloth")
    t.add("shirt", (-2.2, 2, 3.8, 2.2, 14.4, 4.4), mat=mask, tag="trim")
    both(t, "lapel", (2.2, 6, 3.8, 4.6, 15.6, 4.7), mat=ink, tag="ink")
    t.add("bow", (-1.8, 14, 4.2, 1.8, 15.6, 5), mat=rose, tag="light")
    for i, y in enumerate((4, 7.4, 10.8)):
        t.add("button%d" % i, (-0.5, y, 4.4, 0.5, y + 1, 4.8), mat=gold, tag="trim")
    h = b.part("head", B["head"])
    h.add("skull", (-4.6, 0, -4.6, 4.6, 9.6, 4.4), mat=ink, tag="ink")
    h.add("mask", (-4.2, 0.6, 4.4, 4.2, 9, 5.2), mat=mask, tag="trim")
    h.add("hair", (-5, 6.6, -5.2, 5, 10.4, 2), mat=coat, tag="cloth")
    e = b.part("eyes", B["head"], bright=True)
    both(e, "hole", (1.4, 5.2, 5.2, 3.2, 6.2, 5.6), mat=rose, tag="light")
    e.add("tear", (2.0, 3, 5.2, 2.6, 5.2, 5.5), mat=rose, tag="light")
    f = arms(b, B, coat, ink, mask, thick=2.1, cuff=mask)
    ln = B["arm_len"]
    for n in ("l", "r"):
        f[n].add("thread", (-0.25, -ln + 1, -0.25, 0.25, -ln + 12, 0.25), mat=gold, tag="light")
    legs(b, B, ink, ink, coat, thick=2.5)
    b.point("hand_r", B["fore_r"], (0, -ln - 2, 0))
    b.point("head", B["head"], (0, 5, 4))
    return finish(b, ink, rose, soot=0.22)


def shade_prompter():
    """The Prompter: small, hooded, and it never touched the stage. It floats where the box was, an open book
    in both hands, and reads the lines nobody says any more."""
    b = Boss("shade_prompter")
    b.size, b.scale_ref = 0.62, 1.0
    robe, ink, page, rose, pale, gold = ramps(b, "#3a2a4a", "#1c1424", "#efe6d2", "#e678dc", "#ffe0fa", "#c8a04a")
    B = frame(b, hunch=10, wide=0.9, floating=True, hip=24.0)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("waist", (-6, -4, -4.2, 6, 7, 4.2), mat=robe, tag="cloth")
    p.add("cord", (-6.5, 2.4, -4.7, 6.5, 4, 4.7), mat=gold, tag="trim")
    t = b.part("torso", B["chest"])
    t.add("robe", (-7.2, 0, -4.2, 7.2, 16, 4.2), mat=robe, tag="cloth")
    t.add("mantle", (-8.6, 11, -5.2, 8.6, 17, 5.2), mat=ink, tag="ink")
    t.add("book", (-5, 3, 6.4, 5, 4.2, 12.4), mat=ink, tag="trim")
    t.add("page_l", (0.3, 4.2, 6.8, 4.6, 4.9, 12), mat=page, tag="trim")
    t.add("page_r", (-4.6, 4.2, 6.8, -0.3, 4.9, 12), mat=page, tag="trim")
    t.add("line", (-3.6, 4.9, 8.4, 3.6, 5.1, 9.2), mat=rose, tag="light")
    h = b.part("head", B["head"])
    h.add("hood", (-5.6, -1, -5.6, 5.6, 10.6, 4.6), mat=robe, tag="cloth")
    h.add("peak", (-3.6, 10.2, -7.6, 3.6, 13, -0.6), mat=robe, tag="cloth")
    h.add("brow", (-5.6, 7.4, 4.6, 5.6, 10.6, 6.6), mat=robe, tag="cloth")
    both(h, "cheek", (4.4, -1, 4.6, 5.6, 7.4, 6.2), mat=robe, tag="cloth")
    h.add("nothing", (-4.4, -1, 4.2, 4.4, 7.4, 4.9), mat=ink, tag="ink")
    eyes(b, B, rose, pale, y=3.6, x=1.2, z=4.9, w=2.0, h=0.9)
    arms(b, B, robe, ink, ink, thick=2.2, cuff=gold)
    robe_tail(b, B, robe, rose)
    b.point("head", B["head"], (0, 4, 5))
    return finish(b, ink, rose, soot=0.2)


def shade_lead():
    """The Lead Who Never Bowed: tall in the grandest costume of the house. A ruff, half a smiling mask, a long
    coat with a rose sash, and a cane he conducts with."""
    b = Boss("shade_lead")
    b.size, b.scale_ref = 1.0, 1.0
    coat, ink, mask, rose, pale, gold, wine = ramps(b, "#6a2c5c", "#22142a", "#f2ece6", "#e678dc", "#ffe0fa", "#d8b050", "#3c1432")
    B = frame(b, hunch=0, wide=1.04, arm=1.08, neck=20.0)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("waist", (-6.4, -3, -3.6, 6.4, 7, 3.6), mat=ink, tag="ink")
    p.add("sash", (-7, 2.6, -4.2, 7, 6, 4.2), mat=rose, tag="light")
    p.add("sash_end", (4.2, -9, 3.6, 6.6, 3, 4.6), mat=rose, tag="light")
    both(p, "skirt", (3.4, -19, -5, 7.6, 3, -1), mat=coat, tag="cloth")
    p.add("skirt_back", (-7.4, -21, -5.8, 7.4, 3, -4.4), mat=coat, tag="cloth")
    t = b.part("torso", B["chest"])
    t.add("coat", (-8, 0, -4.2, 8, 17, 4.2), mat=coat, tag="cloth")
    t.add("vest", (-3.4, 1, 4.2, 3.4, 15, 4.9), mat=wine, tag="cloth")
    both(t, "braid", (3.4, 3, 4.2, 4.4, 16, 5), mat=gold, tag="trim")
    for i, y in enumerate((3.4, 6.8, 10.2)):
        t.add("frog%d" % i, (-2.8, y, 4.9, 2.8, y + 0.9, 5.3), mat=gold, tag="trim")
    t.add("ruff", (-7.4, 16.4, -6, 7.4, 19.4, 6.4), mat=mask, tag="trim")
    both(t, "epaulette", (7.2, 15.2, -3.6, 11.6, 17.4, 3.6), mat=gold, tag="trim")
    h = b.part("head", B["head"])
    h.add("skull", (-4.8, 0, -4.8, 4.8, 10, 4.6), mat=ink, tag="ink")
    h.add("mask", (-4.6, 0.4, 4.6, 0.4, 9.4, 5.4), mat=mask, tag="trim")
    h.add("smile", (-3.8, 1.8, 5.4, -0.6, 2.6, 5.7), mat=wine, tag="cloth")
    h.add("hair", (-5.2, 6.4, -5.4, 5.2, 11, 2.4), mat=wine, tag="cloth")
    h.add("plume_a", (3.4, 10.6, -3, 5, 15.6, -1), mat=rose, tag="light")
    h.add("plume_b", (4.2, 14.6, -5, 5.6, 18.6, -2.4), mat=rose, tag="light")
    e = b.part("eyes", B["head"], bright=True)
    e.add("eye_mask", (-3.4, 5.6, 5.4, -1.4, 6.6, 5.8), mat=rose, tag="light")
    e.add("eye_bare", (1.4, 5.4, 4.6, 3.6, 6.8, 5.0), mat=pale, tag="light")
    f = arms(b, B, coat, ink, mask, thick=2.4, cuff=mask)
    ln = B["arm_len"]
    cane = f["r"]
    cane.add("cane", (-0.55, -ln - 2.4, -4, 0.55, -ln - 1.3, 24), mat=ink, tag="trim")
    cane.add("knob", (-1.3, -ln - 3.1, -6.4, 1.3, -ln - 0.6, -4), mat=gold, tag="trim")
    cane.add("ferrule", (-0.8, -ln - 2.65, 24, 0.8, -ln - 1.05, 26.4), mat=rose, tag="light")
    legs(b, B, ink, ink, wine, thick=2.7)
    b.point("hand_r", B["fore_r"], (0, -ln - 2, 0))
    b.point("weapon", B["fore_r"], (0, -ln - 2, 25))
    b.point("head", B["head"], (0, 5, 5))
    return finish(b, ink, rose, soot=0.12)


# ================================================================================================ the observatory
def shade_watcher():
    """Star-Glass Watcher: a keeper of the instruments with a lens where a face would be, a brass ring round a
    disc of star glass. It carries the long pointer of the great chart."""
    b = Boss("shade_watcher")
    b.size, b.scale_ref = 1.0, 1.0
    robe, ink, brass, glass, star, pale = ramps(b, "#2c3050", "#151728", "#b08a3a", "#7ad0ee", "#fff078", "#fffbe0")
    B = frame(b, hunch=3)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("waist", (-6, -3, -3.4, 6, 7, 3.4), mat=robe, tag="cloth")
    p.add("belt", (-6.6, 3, -4, 6.6, 5.2, 4), mat=brass, tag="trim")
    p.add("apron", (-4.6, -17, 3.2, 4.6, 3, 4.2), mat=robe, tag="cloth")
    p.add("back", (-5.6, -15, -4.4, 5.6, 3, -3.2), mat=robe, tag="cloth")
    t = b.part("torso", B["chest"])
    t.add("robe", (-7.4, 0, -3.9, 7.4, 16.4, 3.9), mat=robe, tag="cloth")
    t.add("stole_l", (2.6, 0, 3.9, 4.8, 16.4, 4.6), mat=brass, tag="trim")
    t.add("stole_r", (-4.8, 0, 3.9, -2.6, 16.4, 4.6), mat=brass, tag="trim")
    for i, (x, y) in enumerate(((-1.2, 4), (0.6, 8.4), (-0.6, 12))):
        t.add("star%d" % i, (x, y, 3.9, x + 1, y + 1, 4.3), mat=star, tag="light")
    h = b.part("head", B["head"])
    h.add("cowl", (-5.2, 0, -5.2, 5.2, 10.4, 3.2), mat=robe, tag="cloth")
    h.add("ring_t", (-5, 9, 3.2, 5, 10.6, 5), mat=brass, tag="trim")
    h.add("ring_b", (-5, -0.4, 3.2, 5, 1.2, 5), mat=brass, tag="trim")
    both(h, "ring_s", (3.6, 1.2, 3.2, 5, 9, 5), mat=brass, tag="trim")
    both(h, "screw", (5, 4.2, 3.4, 6.4, 6, 4.8), mat=brass, tag="trim")
    e = b.part("eyes", B["head"], bright=True)
    e.add("lens", (-3.6, 1.2, 3.6, 3.6, 9, 4.6), mat=glass, tag="light")
    e.add("pupil", (-1, 4, 4.6, 1, 6.2, 5.1), mat=star, tag="light")
    e.add("glint", (1.4, 6.8, 4.6, 2.4, 7.8, 5), mat=pale, tag="light")
    f = arms(b, B, robe, ink, ink, cuff=brass)
    ln = B["arm_len"]
    rod = f["r"]
    rod.add("rod", (-0.5, -ln - 2.4, -10, 0.5, -ln - 1.4, 26), mat=brass, tag="trim")
    rod.add("grip", (-0.9, -ln - 2.8, -3, 0.9, -ln - 1, 3), mat=ink, tag="ink")
    rod.add("tip", (-1.1, -ln - 3, 26, 1.1, -ln - 0.8, 28.2), mat=star, tag="light")
    rod.add("barb", (-0.3, -ln - 1.9 - 0.3, 28.2, 0.3, -ln - 1.9 + 0.3, 31), mat=pale, tag="light")
    legs(b, B, robe, ink, brass, skirt=robe)
    b.point("hand_r", B["fore_r"], (0, -ln - 2, 0))
    b.point("weapon", B["fore_r"], (0, -ln - 2, 28))
    b.point("head", B["head"], (0, 5, 5))
    return finish(b, ink, star)


def shade_novice():
    """Blinded Novice: he looked into the star the night it was woken. A novice's short habit, a bandage over
    the eyes that the light still comes through, hands out in front of him."""
    b = Boss("shade_novice")
    b.size, b.scale_ref = 0.96, 1.0
    habit, ink, linen, star, pale, cord = ramps(b, "#3c3a52", "#17172a", "#d8d2c0", "#fff078", "#fffbe0", "#8a6a2a")
    B = frame(b, hunch=12, wide=0.96, arm=1.06)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("waist", (-5.8, -3, -3.3, 5.8, 7, 3.3), mat=habit, tag="cloth")
    p.add("cord", (-6.3, 3, -3.8, 6.3, 4.4, 3.8), mat=cord, tag="trim")
    p.add("cord_end", (-4.6, -6, 3.3, -3.6, 3, 4.2), mat=cord, tag="trim")
    p.add("hem_f", (-5.6, -10, 3.0, 5.6, 3, 3.9), mat=habit, tag="cloth")
    p.add("hem_b", (-5.6, -10, -3.9, 5.6, 3, -3.0), mat=habit, tag="cloth")
    t = b.part("torso", B["chest"])
    t.add("habit", (-7, 0, -3.8, 7, 16.2, 3.8), mat=habit, tag="cloth")
    t.add("hood_down", (-5.4, 12, -6.6, 5.4, 17, -3.6), mat=habit, tag="cloth")
    t.add("scorch", (-3, 6, 3.8, 3, 12, 4.2), mat=ink, tag="ink")
    t.add("spark", (-0.6, 8.4, 4.2, 0.6, 9.6, 4.5), mat=star, tag="light")
    h = b.part("head", B["head"])
    h.add("skull", (-4.7, 0, -4.7, 4.7, 9.6, 4.7), mat=ink, tag="ink")
    h.add("tonsure", (-4.9, 7, -4.9, 4.9, 9.9, 1), mat=habit, tag="cloth")
    h.add("knot", (-1.2, 4.6, -6.2, 1.2, 7, -4.7), mat=linen, tag="trim")
    h.add("tail", (-0.8, 0.6, -5.9, 0.8, 4.8, -4.9), mat=linen, tag="trim")
    e = b.part("eyes", B["head"], bright=True)
    e.add("bandage", (-5, 4.6, -5, 5, 7, 5), mat=linen, tag="trim")
    both(e, "burn", (1.2, 5.2, 5, 3.4, 6.4, 5.4), mat=star, tag="light")
    both(e, "run", (1.9, 2.4, 4.7, 2.5, 4.6, 5.1), mat=star, tag="light")
    arms(b, B, habit, ink, ink, thick=2.2, claws=pale)
    legs(b, B, ink, ink, cord, thick=2.6)
    b.point("head", B["head"], (0, 5, 5))
    return finish(b, ink, star, soot=0.2)


def shade_astronomer():
    """The Last Astronomer: tall, a hat that comes to a point with stars on it, a beard to the belt, a cloak
    that is a chart of the sky, and a staff with the rings of an armillary sphere on its end."""
    b = Boss("shade_astronomer")
    b.size, b.scale_ref = 1.0, 1.0
    robe, ink, brass, star, pale, beard, night = ramps(b, "#232a58", "#10122a", "#c09a3e", "#fff078", "#fffbe0", "#b8b8c8", "#161a40")
    B = frame(b, hunch=5, wide=1.04, arm=1.06, neck=20.0)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("waist", (-6.4, -3, -3.6, 6.4, 7, 3.6), mat=robe, tag="cloth")
    p.add("belt", (-7, 3, -4.2, 7, 5.6, 4.2), mat=brass, tag="trim")
    p.add("front", (-6.2, -22, 3, 6.2, 3, 4.4), mat=robe, tag="cloth")
    p.add("back", (-7.4, -23, -6, 7.4, 3, -4), mat=night, tag="sky")
    both(p, "side", (5.6, -21, -4, 7.2, 3, 3), mat=robe, tag="cloth")
    t = b.part("torso", B["chest"])
    t.add("robe", (-7.8, 0, -4, 7.8, 17, 4), mat=robe, tag="cloth")
    t.add("cloak", (-9.4, -2, -6.2, 9.4, 18, -4), mat=night, tag="sky")
    both(t, "cloak_side", (7.8, 4, -4, 9.6, 18, 2.4), mat=night, tag="sky")
    t.add("clasp", (-2.2, 15, 4, 2.2, 17, 4.9), mat=brass, tag="trim")
    t.add("beard", (-3, 9, 4, 3, 19.4, 5.6), mat=beard, tag="hair")
    t.add("beard_low", (-2, 3, 4.2, 2, 9.4, 5.2), mat=beard, tag="hair")
    h = b.part("head", B["head"])
    h.add("skull", (-4.8, 0, -4.8, 4.8, 9.4, 4.8), mat=ink, tag="ink")
    h.add("brim", (-7.4, 8.4, -7.4, 7.4, 9.6, 7.4), mat=robe, tag="cloth")
    h.add("hat_a", (-5, 9.6, -5, 5, 14, 5), mat=robe, tag="cloth")
    h.add("hat_b", (-3.6, 14, -4.6, 3.6, 18.4, 2.6), mat=robe, tag="cloth")
    h.add("hat_c", (-2.2, 18.4, -5.6, 2.2, 22, -0.4), mat=robe, tag="cloth")
    h.add("hat_d", (-1.1, 21.6, -7.6, 1.1, 24, -3.8), mat=robe, tag="cloth")
    h.add("band", (-5.2, 9.6, -5.2, 5.2, 11, 5.2), mat=brass, tag="trim")
    h.add("brows", (-4, 6.2, 4.8, 4, 7.4, 5.6), mat=beard, tag="hair")
    both(h, "whisker", (2.6, 0, 4.2, 5, 3.4, 5.4), mat=beard, tag="hair")
    e = eyes(b, B, star, pale, y=4.6, x=1.4, z=4.8, w=2.2, h=1.2)
    e.add("hat_star", (-0.9, 15, 2.6, 0.9, 16.8, 3.1), mat=star, tag="light")
    f = arms(b, B, robe, ink, ink, thick=2.5, cuff=brass)
    ln = B["arm_len"]
    staff = f["r"]
    staff.add("staff", (-0.7, -ln - 2.6, -14, 0.7, -ln - 1.2, 20), mat=brass, tag="trim")
    staff.add("ring_a", (-4, -ln - 2.3, 20, 4, -ln - 1.5, 28), mat=brass, tag="trim")
    staff.add("ring_b", (-0.4, -ln - 5.9, 20, 0.4, -ln + 2.1, 28), mat=brass, tag="trim")
    staff.add("orb", (-1.4, -ln - 3.3, 22.6, 1.4, -ln - 0.5, 25.4), mat=star, tag="light")
    legs(b, B, robe, ink, brass, thick=2.6)
    b.point("hand_r", B["fore_r"], (0, -ln - 2, 0))
    b.point("weapon", B["fore_r"], (0, -ln - 2, 24))
    b.point("head", B["head"], (0, 5, 5))
    speckle(b, star, 0.035, 21, tags=("sky",))
    speckle(b, pale, 0.012, 23, tags=("sky",))
    return finish(b, ink, star, soot=0.1)


# ================================================================================================ the Root-Ground
def shade_gardener():
    """Root-Bound Gardener: straw hat, apron, shears. The roots came up through the boots a long time ago and
    hold the arms and the legs like a trellis holds a rose."""
    b = Boss("shade_gardener")
    b.size, b.scale_ref = 1.0, 1.0
    shirt, ink, straw, apron, root, leaf, bud, iron = ramps(b, "#4c5a3c", "#1a2216", "#c8aa5a", "#6a5236", "#4a3422", "#46a046", "#b4f078", "#70747c")
    B = frame(b, hunch=8)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("waist", (-6, -3, -3.4, 6, 7, 3.4), mat=ink, tag="ink")
    p.add("apron", (-5, -14, 3.2, 5, 5, 4.3), mat=apron, tag="cloth")
    p.add("pocket", (-3, -6, 4.3, 3, -1, 4.8), mat=apron, tag="cloth")
    p.add("root", (-6.6, -1, -4, 6.6, 0.6, 4.6), mat=root, tag="root")
    t = b.part("torso", B["chest"])
    t.add("shirt", (-7.2, 0, -3.8, 7.2, 16.2, 3.8), mat=shirt, tag="cloth")
    t.add("bib", (-3.8, 0, 3.8, 3.8, 12, 4.5), mat=apron, tag="cloth")
    both(t, "strap", (2.6, 12, 3.8, 3.8, 16.4, 4.5), mat=apron, tag="cloth")
    t.add("root_a", (-7.8, 3, -4.4, 7.8, 4.6, 4.9), mat=root, tag="root")
    t.add("root_b", (4.4, 4, 4.4, 6, 14, 5), mat=root, tag="root")
    t.add("root_c", (-7.9, 9, -4.5, -3, 10.4, 4.9), mat=root, tag="root")
    t.add("bud", (4.6, 13.6, 4.6, 6.2, 15.4, 5.6), mat=bud, tag="light")
    h = b.part("head", B["head"])
    h.add("skull", (-4.7, 0, -4.7, 4.7, 9.4, 4.7), mat=ink, tag="ink")
    h.add("brim", (-8.6, 7.6, -8.6, 8.6, 8.6, 8.6), mat=straw, tag="straw")
    h.add("crown", (-4.9, 8.6, -4.9, 4.9, 11.8, 4.9), mat=straw, tag="straw")
    h.add("band", (-5.1, 8.6, -5.1, 5.1, 9.6, 5.1), mat=leaf, tag="root")
    h.add("scarf", (-5, -1, -5, 5, 2.2, 5), mat=shirt, tag="cloth")
    h.add("sprig", (3, 11.8, 1, 4, 14.6, 2), mat=leaf, tag="root")
    eyes(b, B, leaf, bud, y=4.4, z=4.7)
    f = arms(b, B, shirt, ink, ink, cuff=root)
    ln = B["arm_len"]
    for n, side in (("l", 1), ("r", -1)):
        add(f[n], "vine", (1.6, -ln + 4, -2.6, 2.6, -1, 2.6), side, mat=root, tag="root")
    shears = f["r"]
    shears.add("grip_a", (-1.6, -ln - 2.6, -2.6, -0.4, -ln - 1.2, 3), mat=apron, tag="cloth")
    shears.add("grip_b", (0.4, -ln - 2.6, -2.6, 1.6, -ln - 1.2, 3), mat=apron, tag="cloth")
    shears.add("pin", (-1, -ln - 2.9, 3, 1, -ln - 0.9, 4.6), mat=iron, tag="trim")
    shears.add("blade_a", (-1.5, -ln - 2.3, 4.6, -0.2, -ln - 1.5, 17), mat=iron, tag="trim")
    shears.add("blade_b", (0.2, -ln - 2.3, 4.6, 1.5, -ln - 1.5, 15.4), mat=iron, tag="trim")
    legs(b, B, ink, ink, root, thick=2.8)
    b.point("hand_r", B["fore_r"], (0, -ln - 2, 0))
    b.point("weapon", B["fore_r"], (0, -ln - 2, 14))
    b.point("head", B["head"], (0, 5, 4))
    speckle(b, leaf, 0.06, 17, tags=("root",))
    speckle(b, apron, 0.14, 19, tags=("straw",), cell=2.0)
    return finish(b, ink, leaf)


def shade_brood():
    """Root Brood: what the roots raise when they have nobody to hold. A knot of them low to the ground on
    two bent legs, arms to the floor, no head: a bulb with a bud that looks at you."""
    b = Boss("shade_brood")
    b.size, b.scale_ref = 0.9, 0.8
    root, dark, bark, leaf, bud, thorn = ramps(b, "#4a3422", "#22180f", "#5e4630", "#46a046", "#c8ff8a", "#d8ccb0")
    B = frame(b, hunch=42, wide=1.1, arm=1.5, hip=17.0, neck=13.0)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("knot", (-6.6, -3, -5, 6.6, 6, 5), mat=root, tag="root")
    p.add("burl", (-4, -5, -7.4, 4, 3, -4.6), mat=bark, tag="root")
    both(p, "runner", (5.6, -4, -2, 8.6, -1.6, 2), mat=dark, tag="ink")
    t = b.part("torso", B["chest"])
    t.add("trunk", (-7.6, -1, -5, 7.6, 11, 5), mat=root, tag="root")
    t.add("hump", (-6, 9, -6.4, 6, 14.6, 2), mat=bark, tag="root")
    for i, (x, z) in enumerate(((-4.6, -4), (0, -6), (4.4, -3.4))):
        t.add("thorn%d" % i, (x - 0.7, 13.6, z - 0.7, x + 0.7, 18.6 - i, z + 0.7), mat=thorn, tag="pale")
    t.add("vein", (-0.6, 1, 5, 0.6, 9, 5.5), mat=leaf, tag="light")
    both(t, "rib", (2, 3, 4.6, 6.6, 4.4, 5.4), mat=dark, tag="ink")
    h = b.part("head", B["head"])
    h.add("bulb", (-4.4, 0, -3.6, 4.4, 7.4, 5.4), mat=bark, tag="root")
    h.add("husk_t", (-3.6, 7.4, -2.6, 3.6, 9, 4.6), mat=root, tag="root")
    both(h, "leaf", (4.2, 4.6, -1.6, 7.4, 5.6, 2.6), mat=leaf, tag="root")
    h.add("sprout", (-0.6, 9, 0, 0.6, 12.6, 1.2), mat=leaf, tag="root")
    e = b.part("eyes", B["head"], bright=True)
    e.add("bud", (-2.4, 1.8, 5.4, 2.4, 5.8, 6.2), mat=leaf, tag="light")
    e.add("bud_in", (-1.2, 2.8, 6.2, 1.2, 4.8, 6.7), mat=bud, tag="light")
    arms(b, B, root, dark, bark, thick=2.5, claws=thorn)
    legs(b, B, root, dark, bark, thick=3.0)
    b.point("head", B["head"], (0, 4, 6))
    speckle(b, leaf, 0.07, 17, tags=("root",))
    speckle(b, dark, 0.2, 19, tags=("root",), cell=2.0)
    return finish(b, dark, leaf, soot=0.0)


def shade_seedling():
    """What Grew Under the Seed: a hill of root and bark that learned to stand. Branches for antlers, fists like
    stumps, and in the cage of its chest a seed that still gives light."""
    b = Boss("shade_seedling")
    b.size, b.scale_ref = 1.5, 0.85
    bark, dark, root, leaf, seed, pale, moss = ramps(b, "#5a4430", "#20170f", "#3e2c1c", "#46a046", "#c8ff8a", "#f4ffd8", "#3c5a2c")
    B = frame(b, hunch=14, wide=1.3, arm=1.28, hip=22.0, neck=18.0)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("stump", (-8.6, -3, -5.4, 8.6, 7, 5.4), mat=bark, tag="root")
    both(p, "burl", (7.6, -1, -3, 10.4, 4, 3), mat=root, tag="root")
    p.add("moss", (-8.8, 5.6, -5.6, 8.8, 7.4, 5.6), mat=moss, tag="moss")
    t = b.part("torso", B["chest"])
    t.add("back", (-11, 0, -7, 11, 17, -2.6), mat=bark, tag="root")
    both(t, "flank", (8.6, 0, -2.6, 11, 17, 5), mat=bark, tag="root")
    t.add("shoulders", (-12.6, 14, -7.4, 12.6, 20, 5.6), mat=bark, tag="root")
    t.add("moss", (-12.8, 19.4, -7.6, 12.8, 21, 5.8), mat=moss, tag="moss")
    for i, y in enumerate((11, 7.4, 3.8)):
        both(t, "rib%d" % i, (1.4, y, 3.8, 8.8, y + 1.8, 5.6), mat=root, tag="root")
    t.add("sternum", (-1.2, 1, 4.2, 1.2, 14, 5.8), mat=root, tag="root")
    t.add("seed", (-3.4, 4.6, -1.6, 3.4, 11.4, 3.6), mat=seed, tag="light")
    t.add("seed_in", (-1.8, 6.2, 3.6, 1.8, 9.8, 4.1), mat=pale, tag="light")
    h = b.part("head", B["head"])
    h.add("knot", (-5.4, 0, -5.4, 5.4, 8.6, 5.6), mat=bark, tag="root")
    h.add("brow", (-6, 5.4, 4.4, 6, 7.6, 6.8), mat=root, tag="root")
    h.add("jaw", (-4.4, -1.6, 2.4, 4.4, 1.2, 6.6), mat=root, tag="root")
    both(h, "antler_a", (4.6, 6.4, -2, 6.6, 13, 0.4), mat=root, tag="root", rot=("z", -22.5, (5, 7, -1)))
    both(h, "antler_b", (6.2, 10.6, -1.8, 11, 12.4, 0.2), mat=root, tag="root", rot=("z", -22.5, (5, 7, -1)))
    both(h, "antler_c", (4.9, 12.6, -1.6, 6.3, 17.6, 0), mat=leaf, tag="root", rot=("z", -22.5, (5, 7, -1)))
    h.add("moss", (-5.6, 8.2, -5.6, 5.6, 9.6, 3), mat=moss, tag="moss")
    eyes(b, B, seed, pale, y=3.4, x=1.6, z=5.6, w=2.4, h=1.4)
    arms(b, B, bark, root, bark, thick=3.6, pad=moss, cuff=root)
    legs(b, B, bark, root, bark, thick=3.9)
    b.point("head", B["head"], (0, 4, 6))
    b.point("heart", B["chest"], (0, 8, 4))
    speckle(b, leaf, 0.05, 17, tags=("root",))
    speckle(b, dark, 0.22, 19, tags=("root",), cell=2.0)
    speckle(b, leaf, 0.3, 27, tags=("moss",))
    return finish(b, dark, leaf, soot=0.0)


def all_shades():
    return [shade_sunguard(), shade_guardsman(), shade_caedmon(), shade_extra(), shade_prompter(), shade_lead(),
            shade_watcher(), shade_novice(), shade_astronomer(), shade_gardener(), shade_brood(), shade_seedling()]


_WALK = {"leg_l": (-28, 0, 0), "leg_r": (24, 0, 0), "arm_l": (20, 0, 0), "arm_r": (-20, 0, 0), "chest": (-4, 6, 0)}
_WINDUP = {"chest": (14, -25, 0), "arm_r": (150, 0, -20), "fore_r": (40, 0, 0), "arm_l": (-30, 0, 20), "head": (-10, 20, 0)}
POSES = {b_: {"windup": _WINDUP, "walk": _WALK} for b_ in (
    "shade_sunguard", "shade_guardsman", "shade_caedmon", "shade_extra", "shade_prompter", "shade_lead",
    "shade_watcher", "shade_novice", "shade_astronomer", "shade_gardener", "shade_brood", "shade_seedling")}
