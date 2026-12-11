"""The monsters of Lullvane: what walks the Borderlands, the crypt, the deep mine, the fishing waters and the
Morningbell graveyard, each a body of its own instead of a plain zombie, skeleton or spider (Robb 2026-12-11).

They wear the boss forge's style (chunky cuboids, noisy colour ramps, lit seams) but are built lean: at most nine
parts each, because there are many of them at once (de.aetherion.bossengine.body.Wardrobe drives them). The arms
are one part from shoulder to hand, the legs one part from hip to boot, and everything that glows sits in one
bright part. All stand on the humanoid bone tree of BodyMoves (hips > chest > head, arm_l/arm_r, leg_l/leg_r, or
tail1 > tail2 for the ones that float), so the boss moves drive them without a line of their own.

The mob underneath decides what a monster does; the body only says what it is:

    Borderlands front (T1)   mob_hollow_patrolman (zombie, husk)   mob_toll_slinger (skeleton, stray)
                             mob_wall_crawler (spider)              mob_lampwretch (creeper)
    deep waste (T2/T3)       mob_ash_warden (vindicator, pillager)  mob_ash_warden_t3 (the same, seams aglow)
                             mob_veil_choir (witch)
    crypt (T4)               mob_crypt_sexton (melee)               mob_bone_reliquary (ranged)
    Mining Isle deep         mob_lost_collier (melee)               mob_slag_tosser (ranged)
    fishing encounters       mob_dock_dredger (drowned, low tiers)  mob_dock_dredger_deep (drowned, deep tiers)
                             mob_current_wretch (guardian)
    Morningbell graveyard    mob_restless_sleeper (look only)

What the ranged ones throw are bodies too (one bone, one part): mob_shot_stone, mob_shot_orb, mob_shot_bone,
mob_shot_slag, mob_shot_spike, mob_shot_lure. Their codes live in the monsters' own range (codes.json, 12001 to
12600). A thrown item is drawn facing whoever looks at it, so a long shot lies across the picture (turned 45 degrees
in it), never along the line of sight.
"""
import numpy as np

from bossforge import Boss, add, both, glow, speckle
from forge import hash01, ramp

SIDES = ((1, "l"), (-1, "r"))


def ramps(b, *cols, noise_=0.045):
    return [b.ramp(ramp(c, noise=noise_)) for c in cols]


# ------------------------------------------------------------------------------------------------ the lean frame
def frame(b, hunch=0.0, wide=1.0, arm=1.0, floating=False, hip=25.0, neck=19.0):
    """The humanoid bones (as the shades have them). ``arm`` is the arm's length against a man's."""
    B = {}
    B["hips"] = b.bone("hips", None, (0, hip, 0))
    B["chest"] = b.bone("chest", B["hips"], (0, 7, 0), rest=(-hunch, 0, 0))
    B["head"] = b.bone("head", B["chest"], (0, neck, 1), rest=(hunch * 0.7, 0, 0))
    for side, n in SIDES:
        B["arm_" + n] = b.bone("arm_" + n, B["chest"], (side * 9.6 * wide, neck - 4, 0))
    if floating:
        B["tail1"] = b.bone("tail1", B["hips"], (0, -3, -1))
        B["tail2"] = b.bone("tail2", B["tail1"], (0, -10, -2))
    else:
        for side, n in SIDES:
            B["leg_" + n] = b.bone("leg_" + n, B["hips"], (side * 3.7 * wide, -1, 0))
    B["arm_len"] = 10.0 * arm
    B["hip"] = hip
    return B


def arms(b, B, upper, fore, hand, thick=2.4, pad=None, cuff=None, claws=None):
    """Both arms, each one part from shoulder to fingertips (hanging straight). Returns the two parts and the
    height of the palm below the shoulder, so a body can put something in a hand."""
    ln = B["arm_len"]
    out = {}
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "upper", (-thick, -ln - 0.5, -thick, thick, 2, thick), side, mat=upper, tag="cloth")
        add(a, "fore", (-thick + 0.4, -2 * ln, -thick + 0.4, thick - 0.4, -ln, thick - 0.4), side, mat=fore, tag="ink")
        add(a, "hand", (-thick + 0.1, -2 * ln - 3.4, -thick + 0.1, thick - 0.1, -2 * ln, thick - 0.1), side, mat=hand, tag="ink")
        if pad is not None:
            add(a, "pad", (-thick - 1.2, -1.5, -thick - 1.2, thick + 1.6, 3.6, thick + 1.2), side, mat=pad, tag="trim")
        if cuff is not None:
            add(a, "cuff", (-thick - 0.3, -2 * ln + 0.5, -thick - 0.3, thick + 0.3, -2 * ln + 3.5, thick + 0.3), side,
                mat=cuff, tag="trim")
        if claws is not None:
            for i, x in enumerate((-1.9, -0.4, 1.1)):
                add(a, "claw%d" % i, (x, -2 * ln - 7.4, 0.6, x + 0.9, -2 * ln - 3.2, 1.8), side, mat=claws, tag="pale")
        out[n] = a
    return out, -2 * ln - 1.8


def legs(b, B, thigh, shin, boot, thick=2.9, skirt=None, toe=2.2):
    hip = B["hip"] - 1.0
    for side, n in SIDES:
        leg = b.part("leg_" + n, B["leg_" + n])
        add(leg, "thigh", (-thick, -12, -thick, thick, 1, thick), side, mat=thigh, tag="cloth")
        add(leg, "shin", (-thick + 0.5, -21, -thick + 0.5, thick - 0.5, -12, thick - 0.5), side, mat=shin, tag="ink")
        add(leg, "boot", (-thick, -hip, -thick, thick, -20, thick + toe), side, mat=boot, tag="trim")
        if skirt is not None:
            add(leg, "skirt", (-thick - 0.7, -9, -thick - 0.7, thick + 0.7, 1.5, thick + 0.7), side, mat=skirt, tag="cloth")


def robe_tail(b, B, cloth, seam, w1=6.6, w2=4.6):
    for name, w, d, ln in (("tail1", w1, 5.0, 11.0), ("tail2", w2, 3.8, 12.0)):
        q = b.part(name, B[name])
        q.add("cloth", (-w, -ln, -d, w, 2, d - 0.6), mat=cloth, tag="cloth")
        q.add("tatter_a", (-w - 0.7, -ln + 3, -d + 1, -w + 1.4, -ln + 8, d - 2), mat=cloth, tag="cloth")
        q.add("tatter_b", (w - 1.8, -ln - 2.5, -d + 0.6, w + 0.5, -ln + 4, d - 2.6), mat=cloth, tag="cloth")
        if seam is not None:
            q.add("seam", (-0.8, -ln + 1, d - 0.6, 0.8, 1, d + 0.1), mat=seam, tag="light")


def finish(b, ink, light, soot=0.14, motes=0.025, hem=0.14):
    """Soot through the cloth, a few motes of light in the dark of it, darker hems, lights painted lit."""
    speckle(b, ink, soot, 5, tags=("cloth",), cell=3.0)
    if light is not None:
        speckle(b, light, motes, 9, tags=("ink",))
    glow(b, ("light",), 0.34)

    @b.paint
    def _hem(P):
        if P.tag == "cloth" and P.face.dir not in ("up", "down"):
            P.light[-1:, :] -= hem
    return b


# ================================================================================================ Borderlands T1
def hollow_patrolman():
    """What is left of the lost patrol: rusted Council plate on nothing at all. The helm is empty but for the Veil's
    cold light where a face was; the red tabard has gone brown; the spear broke a hand's width under the head."""
    b = Boss("mob_hollow_patrolman")
    iron, rust, dark, red, hide, wood, veil, pale = ramps(
        b, "#6f7478", "#9a5a34", "#2c2a2a", "#7a3029", "#5e4430", "#6e5236", "#a99cff", "#efeaff")
    B = frame(b, hunch=6)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("waist", (-6.2, -3, -3.4, 6.2, 7, 3.4), mat=dark, tag="ink")
    p.add("faulds", (-6.9, -5, -4.1, 6.9, 3.4, 4.1), mat=iron, tag="trim")
    p.add("belt", (-7.1, 2.6, -4.4, 7.1, 4.8, 4.4), mat=hide, tag="trim")
    p.add("tabard_f", (-4.0, -14, 4.0, 4.0, 2.6, 5.0), mat=red, tag="cloth")
    p.add("tabard_b", (-4.0, -11, -5.0, 4.0, 2.6, -4.0), mat=red, tag="cloth")
    t = b.part("torso", B["chest"])
    t.add("ribs", (-7.4, 0, -3.8, 7.4, 16, 3.8), mat=dark, tag="ink")
    t.add("breast", (-8.0, 4, -4.4, 8.0, 16.4, 4.6), mat=iron, tag="trim")
    t.add("tabard", (-4.2, 0.5, 4.6, 4.2, 13.6, 5.4), mat=red, tag="cloth")
    t.add("dent", (2.4, 9, 4.5, 6.4, 12, 4.9), mat=rust, tag="trim")
    t.add("gorget", (-5.4, 14.6, -4.0, 5.4, 18.2, 4.2), mat=rust, tag="trim")
    t.add("hole", (-1.2, 6.0, 4.55, 1.2, 8.4, 4.75), mat=veil, tag="light")
    h = b.part("head", B["head"])
    h.add("helm", (-5.4, 0, -5.4, 5.4, 10.6, 5.4), mat=iron, tag="trim")
    h.add("brim", (-6.4, 7.8, -6.4, 6.4, 9.4, 6.4), mat=rust, tag="trim")
    h.add("ridge", (-0.8, 10.4, -5.2, 0.8, 12.6, 5.0), mat=rust, tag="trim")
    h.add("slit_bar", (-0.5, 1.2, 5.3, 0.5, 6.8, 5.8), mat=iron, tag="trim")
    h.add("dark_in", (-4.4, 1.0, 5.25, 4.4, 6.8, 5.35), mat=dark, tag="ink")
    g = b.part("glow", B["head"], bright=True)
    both(g, "eye", (1.2, 4.0, 5.3, 3.6, 5.2, 5.9), mat=veil, tag="light")
    g.add("breath", (-3.4, 1.6, 5.3, 3.4, 2.2, 5.7), mat=pale, tag="light")
    f, palm = arms(b, B, dark, iron, dark, pad=rust, cuff=iron)
    s = f["r"]
    s.add("shaft", (-0.8, palm - 0.8, -6, 0.8, palm + 0.8, 14), mat=wood, tag="trim")
    s.add("break", (-1.0, palm - 1.0, 14, 1.0, palm + 1.0, 15.2), mat=wood, tag="trim")
    s.add("head", (-1.4, palm - 0.6, 15.2, 1.4, palm + 0.6, 21), mat=iron, tag="trim")
    legs(b, B, dark, iron, rust)
    return finish(b, dark, veil)


def toll_slinger():
    """A scavenger of the King's Road who still collects the toll, with a sling and a pouch of road stones. A rag
    hood, a mask of road leather with two holes, a tally of coins sewn to the sash. Lean and quick."""
    b = Boss("mob_toll_slinger")
    rag, leather, dark, stone, coin, rope, skin, ember = ramps(
        b, "#8d7a5a", "#5e4430", "#2a2421", "#8a8780", "#d8b04a", "#a48f62", "#7b6656", "#ffb04a")
    B = frame(b, hunch=12, arm=1.05)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("waist", (-5.6, -3, -3.0, 5.6, 7, 3.0), mat=dark, tag="ink")
    p.add("sash", (-6.2, 2.4, -3.6, 6.2, 5.2, 3.6), mat=rag, tag="cloth")
    for i, x in enumerate((-4.4, -1.6, 1.2, 4.0)):
        p.add("coin%d" % i, (x, 3.0, 3.5, x + 1.6, 4.6, 3.9), mat=coin, tag="trim")
    p.add("pouch", (3.6, -3.4, -1.4, 7.6, 2.4, 3.0), mat=leather, tag="trim")
    p.add("rag_f", (-3.6, -12, 2.8, 3.6, 2.4, 3.8), mat=rag, tag="cloth")
    t = b.part("torso", B["chest"])
    t.add("ribs", (-6.6, 0, -3.4, 6.6, 15, 3.4), mat=dark, tag="ink")
    t.add("vest", (-7.0, 3, -3.8, 7.0, 15.4, 3.9), mat=leather, tag="trim")
    t.add("cloak", (-7.4, 6, -4.6, 7.4, 16, -3.4), mat=rag, tag="cloth")
    t.add("cloak_low", (-6.8, -6, -4.9, 6.8, 6, -3.8), mat=rag, tag="cloth")
    t.add("strap", (-6.2, 2, 3.8, -3.6, 15.4, 4.4), mat=rope, tag="trim", rot=("z", -22.5, (-4.9, 8.7, 4.1)))
    h = b.part("head", B["head"])
    h.add("skull", (-4.4, 0, -4.4, 4.4, 9, 4.4), mat=skin, tag="ink")
    h.add("hood", (-5.4, 2.6, -5.8, 5.4, 11.2, 4.2), mat=rag, tag="cloth")
    h.add("hood_tip", (-3.0, 8.4, -7.6, 3.0, 11.0, -5.6), mat=rag, tag="cloth")
    h.add("mask", (-4.6, 0.6, 4.2, 4.6, 6.4, 5.2), mat=leather, tag="trim")
    g = b.part("glow", B["head"], bright=True)
    both(g, "eye", (1.0, 3.6, 5.1, 2.8, 4.8, 5.6), mat=ember, tag="light")
    f, palm = arms(b, B, rag, leather, skin, thick=2.1, cuff=rope)
    sl = f["r"]
    sl.add("cord_a", (-0.4, palm - 0.4, 0, 0.4, palm + 0.4, 7.6), mat=rope, tag="trim")
    sl.add("cradle", (-1.6, palm - 1.4, 7.6, 1.6, palm + 1.4, 10.4), mat=leather, tag="trim")
    sl.add("stone", (-1.1, palm - 1.0, 8.0, 1.1, palm + 1.0, 10.0), mat=stone, tag="trim")
    legs(b, B, rag, leather, dark, thick=2.6)
    return finish(b, dark, ember, soot=0.18)


def wall_crawler():
    """The wall came alive where it was cracked: a crab of four grey wall stones round a rusted anchor-chain spine,
    two pincers of broken coping, four stone legs. It runs low and fast, and a moss beard hangs under its belly."""
    b = Boss("mob_wall_crawler")
    stone, stone_d, mortar, moss, chain, lichen, veil, pale = ramps(
        b, "#86837b", "#5e5c57", "#a39d8e", "#5f7446", "#6b4a34", "#8fa36a", "#a99cff", "#efeaff")
    b.size, b.scale_ref = 1.0, 1.0
    B = {}
    B["hips"] = b.bone("hips", None, (0, 9, 0))
    B["chest"] = b.bone("chest", B["hips"], (0, 2, 2))
    B["head"] = b.bone("head", B["chest"], (0, 3, 8))
    for side, n in SIDES:
        B["arm_" + n] = b.bone("arm_" + n, B["chest"], (side * 9.0, 2, 6), rest=(0, side * 30, side * -20))
        B["leg_" + n] = b.bone("leg_" + n, B["hips"], (side * 8.0, 0, -3), rest=(0, side * -25, side * -30))
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("back_stone", (-8.4, -2.4, -9.2, 8.4, 4.6, 0.4), mat=stone, tag="stone")
    p.add("mortar", (-8.0, 4.4, -8.8, 8.0, 5.4, 0.0), mat=mortar, tag="trim")
    p.add("chain", (-1.4, 4.6, -10.0, 1.4, 7.0, 2.0), mat=chain, tag="trim")
    p.add("beard", (-5.0, -5.4, -6.0, 5.0, -2.4, 0.0), mat=moss, tag="cloth")
    t = b.part("torso", B["chest"])
    t.add("front_stone", (-9.0, -3.4, -1.6, 9.0, 4.4, 8.6), mat=stone, tag="stone")
    t.add("cap", (-7.6, 4.2, -1.0, 7.6, 6.2, 7.8), mat=stone_d, tag="stone")
    t.add("crack", (-0.6, -3.4, 8.5, 0.6, 4.2, 8.9), mat=stone_d, tag="ink")
    t.add("moss_cap", (-5.4, 6.0, 0.6, 2.4, 7.0, 5.4), mat=lichen, tag="cloth")
    t.add("link", (-1.4, 3.6, -3.0, 1.4, 6.6, 0.0), mat=chain, tag="trim")
    h = b.part("head", B["head"])
    h.add("brow", (-6.4, -1.6, -1.0, 6.4, 3.2, 3.4), mat=stone_d, tag="stone")
    h.add("jaw", (-5.0, -4.0, -0.6, 5.0, -1.4, 3.0), mat=stone, tag="stone")
    both(h, "stalk", (2.4, 2.4, 0.4, 3.8, 6.4, 1.8), mat=chain, tag="trim")
    g = b.part("glow", B["head"], bright=True)
    both(g, "eye", (2.0, 6.2, -0.2, 4.2, 8.4, 2.0), mat=veil, tag="light")
    both(g, "eye_in", (2.6, 6.8, 1.9, 3.6, 7.8, 2.4), mat=pale, tag="light")
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "arm", (-1.8, -1.8, 0.0, 1.8, 1.8, 9.0), side, mat=stone_d, tag="stone")
        add(a, "claw_hi", (-2.6, 0.0, 9.0, 2.2, 3.0, 16.0), side, mat=stone, tag="stone")
        add(a, "claw_lo", (-2.2, -3.0, 9.0, 1.8, -0.4, 14.0), side, mat=stone_d, tag="stone")
        add(a, "claw_tip", (-1.6, 0.6, 16.0, 1.0, 2.4, 18.0), side, mat=mortar, tag="trim")
        leg = b.part("leg_" + n, B["leg_" + n])
        for i, z in enumerate((5.0, 0.0, -5.0)):
            add(leg, "leg%d_up" % i, (0.0, -1.2, z - 1.0, 9.0, 1.2, z + 1.0), side, mat=stone_d, tag="stone")
            add(leg, "leg%d_dn" % i, (7.6, -9.0, z - 0.9, 9.6, -1.0, z + 0.9), side, mat=stone, tag="stone")
    finish(b, stone_d, None, soot=0.1)
    speckle(b, lichen, 0.12, 21, tags=("stone",), cell=2.0)
    return b


def lampwretch():
    """One of the King's Road aether lamps that walked off its post: a cracked glass lantern for a body on two iron
    legs of its old bracket, the flame inside guttering. When it is hurt the glass cracks further; when it dies it
    bursts. No arms: the crook of the bracket hangs over it like a hood."""
    b = Boss("mob_lampwretch")
    iron, iron_d, glass, frame_, flame, core, soot, verd = ramps(
        b, "#3f4a46", "#232a28", "#b9d6cc", "#4f6a5c", "#ffb04a", "#fff2c8", "#1c1a19", "#5a8a76")
    B = frame(b, hunch=0, hip=17, neck=13)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("base", (-5.6, -2.4, -5.6, 5.6, 1.6, 5.6), mat=iron, tag="trim")
    p.add("drip", (-4.6, -3.6, -4.6, 4.6, -2.4, 4.6), mat=iron_d, tag="trim")
    t = b.part("torso", B["chest"])
    for x in (-5.0, 4.0):
        for z in (-5.0, 4.0):
            t.add("post%d%d" % (int(x), int(z)), (x, -6, z, x + 1, 9, z + 1), mat=frame_, tag="trim")
    t.add("verdigris", (-5.2, 7.6, -5.2, 5.2, 9.0, 5.2), mat=verd, tag="trim")
    t.add("sill", (-5.2, -6.4, -5.2, 5.2, -5.2, 5.2), mat=iron_d, tag="trim")
    h = b.part("head", B["head"])
    h.add("roof", (-6.4, -4.0, -6.4, 6.4, -1.6, 6.4), mat=iron, tag="trim")
    h.add("roof2", (-4.6, -1.6, -4.6, 4.6, 1.0, 4.6), mat=iron, tag="trim")
    h.add("finial", (-1.2, 1.0, -1.2, 1.2, 4.4, 1.2), mat=iron_d, tag="trim")
    h.add("hook", (-0.6, 4.4, -0.6, 0.6, 6.0, 5.0), mat=iron_d, tag="trim")
    h.add("hook_end", (-0.6, 2.4, 4.0, 0.6, 6.0, 5.2), mat=iron_d, tag="trim")
    # the glass is what glows: a lit pane on every side, soot eyes and a crack of a mouth on the front one
    g = b.part("glow", B["chest"], bright=True)
    g.add("glass_f", (-4.0, -5.2, 4.0, 4.0, 7.6, 4.6), mat=flame, tag="glass")
    g.add("glass_b", (-4.0, -5.2, -4.6, 4.0, 7.6, -4.0), mat=flame, tag="glass")
    g.add("glass_l", (4.0, -5.2, -4.0, 4.6, 7.6, 4.0), mat=flame, tag="glass")
    g.add("glass_r", (-4.6, -5.2, -4.0, -4.0, 7.6, 4.0), mat=flame, tag="glass")
    g.add("wick", (-0.9, -4.6, 4.55, 0.9, -1.4, 4.7), mat=core, tag="light")
    g.add("tip", (-0.5, -1.4, 4.55, 0.5, 0.2, 4.7), mat=core, tag="light")
    g.add("eye_l", (0.6, 2.6, 4.6, 3.2, 3.6, 4.8), mat=soot, tag="ink", rot=("z", -22.5, (1.9, 3.1, 4.7)))
    g.add("eye_r", (-3.2, 2.6, 4.6, -0.6, 3.6, 4.8), mat=soot, tag="ink", rot=("z", 22.5, (-1.9, 3.1, 4.7)))
    g.add("mouth", (-3.0, -3.0, 4.6, 3.0, -2.2, 4.8), mat=soot, tag="ink")
    for i, x in enumerate((-2.2, -0.4, 1.4)):
        g.add("fang%d" % i, (x, -2.2, 4.6, x + 0.8, -1.4, 4.8), mat=soot, tag="ink")
    for side, n in SIDES:
        leg = b.part("leg_" + n, B["leg_" + n])
        add(leg, "bracket", (-1.0, -9, -1.0, 1.0, 1, 1.0), side, mat=iron, tag="trim")
        add(leg, "knee", (-1.4, -10.4, -1.4, 1.4, -8.6, 1.6), side, mat=iron_d, tag="trim")
        add(leg, "shin", (-0.9, -15, -0.9, 0.9, -10, 0.9), side, mat=iron, tag="trim")
        add(leg, "foot", (-1.8, -16, -1.8, 1.8, -14.6, 3.6), side, mat=iron_d, tag="trim")
    finish(b, soot, None, soot=0.0)

    @b.paint
    def _smudge(P):
        if P.tag == "glass":
            P.light[:2, :] -= 0.22
            P.light[-1:, :] -= 0.12
    return b


# ================================================================================================ deep waste
def _ash_warden(sid, seams):
    """A knight of the Council's last watch, grown huge in the ash: a torn tabard over blackened plate, a great helm
    with a crown of rivets, and the toll bar of the road's gate swung as a hammer. The third tier glows in its seams."""
    b = Boss(sid)
    b.size, b.scale_ref = 1.0, 1.0
    plate, plate_d, ash, red, gold, wood, ember, hot = ramps(
        b, "#4a4a4c", "#262527", "#3a3431", "#6e2a24", "#b88a30", "#5e4430", "#ff8a2a", "#ffd890")
    B = frame(b, hunch=8, wide=1.25, arm=1.1, hip=27, neck=20)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("waist", (-7.6, -3, -4.2, 7.6, 7, 4.2), mat=ash, tag="ink")
    p.add("faulds", (-8.6, -6.4, -5.0, 8.6, 3.6, 5.0), mat=plate, tag="trim")
    p.add("tabard_f", (-5.0, -18, 5.0, 5.0, 3.0, 6.0), mat=red, tag="cloth")
    p.add("tabard_b", (-5.0, -15, -6.0, 5.0, 3.0, -5.0), mat=red, tag="cloth")
    p.add("rip", (1.2, -18, 5.9, 5.0, -10, 6.1), mat=ash, tag="ink")
    t = b.part("torso", B["chest"])
    t.add("ribs", (-9.0, 0, -4.6, 9.0, 17, 4.6), mat=ash, tag="ink")
    t.add("breast", (-9.8, 3, -5.4, 9.8, 17.6, 5.6), mat=plate, tag="trim")
    t.add("tabard", (-5.2, 0.5, 5.6, 5.2, 15, 6.4), mat=red, tag="cloth")
    t.add("chain", (-6.0, 15.0, -5.6, 6.0, 17.0, 6.0), mat=gold, tag="trim")
    both(t, "pauldron", (8.4, 13.0, -5.6, 14.4, 19.0, 5.6), mat=plate_d, tag="trim")
    h = b.part("head", B["head"])
    h.add("helm", (-5.6, 0, -5.6, 5.6, 11.6, 5.8), mat=plate, tag="trim")
    h.add("visor", (-5.0, 3.0, 5.6, 5.0, 4.4, 6.4), mat=plate_d, tag="ink")
    for i, x in enumerate((-4.6, -2.0, 0.6, 3.2)):
        h.add("rivet%d" % i, (x, 11.4, -1.0, x + 1.4, 13.2, 0.4), mat=gold, tag="trim")
    h.add("crest", (-0.8, 11.4, -5.0, 0.8, 14.0, 4.0), mat=red, tag="cloth")
    g = b.part("glow", B["head"], bright=True)
    both(g, "eye", (1.2, 3.2, 6.35, 3.6, 4.2, 6.7), mat=hot if seams else ember, tag="light")
    if seams:
        sg = b.part("seams", B["chest"], bright=True)
        sg.add("seam_v", (-0.5, 3.0, 5.65, 0.5, 15.0, 5.85), mat=ember, tag="light")
        sg.add("seam_h", (-8.0, 9.0, 5.65, 8.0, 9.8, 5.85), mat=ember, tag="light")
        both(sg, "seam_side", (9.85, 5.0, -3.0, 10.05, 15.0, 3.0), mat=ember, tag="light")
    f, palm = arms(b, B, plate, ash, plate_d, thick=3.0, pad=plate_d, cuff=plate)
    hm = f["r"]
    hm.add("haft", (-1.0, palm - 1.0, -4.0, 1.0, palm + 1.0, 16.0), mat=wood, tag="trim")
    hm.add("bar", (-1.8, palm - 5.0, 16.0, 1.8, palm + 5.0, 21.0), mat=plate_d, tag="trim")
    hm.add("band_a", (-2.1, palm - 5.4, 16.4, 2.1, palm - 3.6, 20.6), mat=red, tag="trim")
    hm.add("band_b", (-2.1, palm + 3.6, 16.4, 2.1, palm + 5.4, 20.6), mat=red, tag="trim")
    legs(b, B, ash, plate, plate_d, thick=3.3)
    finish(b, ash, ember if seams else None, soot=0.2)
    if seams:
        speckle(b, ember, 0.03, 31, tags=("trim",))
    return b


def ash_warden():
    return _ash_warden("mob_ash_warden", False)


def ash_warden_t3():
    return _ash_warden("mob_ash_warden_t3", True)


def veil_choir():
    """One of the Hanging Saint's following: an empty choir robe that floats, a lantern for a head, hands clasped
    round a hymn book of light it throws page by page. The hem is torn to ribbons and trails like smoke."""
    b = Boss("mob_veil_choir")
    robe, robe_d, white, brass, veil, pale, book, ink = ramps(
        b, "#4a3e66", "#2a2236", "#d6d0e2", "#b88a30", "#a99cff", "#f4efff", "#e8e0c8", "#1e1a24")
    B = frame(b, hunch=4, floating=True, hip=24)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("robe", (-6.8, -4, -4.6, 6.8, 7, 4.6), mat=robe, tag="cloth")
    p.add("rope", (-7.2, 4.2, -5.0, 7.2, 5.8, 5.0), mat=brass, tag="trim")
    p.add("knot", (-1.0, -2.4, 5.0, 1.0, 4.2, 5.8), mat=brass, tag="trim")
    t = b.part("torso", B["chest"])
    t.add("robe", (-7.4, 0, -4.2, 7.4, 15, 4.2), mat=robe, tag="cloth")
    t.add("surplice", (-7.8, 5, -4.6, 7.8, 15.4, 4.6), mat=white, tag="cloth")
    t.add("stole_l", (2.0, -2, 4.6, 3.8, 15.4, 5.2), mat=brass, tag="trim")
    t.add("stole_r", (-3.8, -2, 4.6, -2.0, 15.4, 5.2), mat=brass, tag="trim")
    t.add("hood", (-6.0, 12.0, -5.8, 6.0, 19.0, 2.0), mat=robe_d, tag="cloth")
    h = b.part("head", B["head"])
    h.add("cap", (-4.4, 7.2, -4.4, 4.4, 9.4, 4.4), mat=brass, tag="trim")
    h.add("ring", (-1.0, 9.4, -0.4, 1.0, 12.0, 0.4), mat=brass, tag="trim")
    h.add("base", (-4.0, -0.6, -4.0, 4.0, 1.0, 4.0), mat=brass, tag="trim")
    for x in (-4.0, 3.2):
        for z in (-4.0, 3.2):
            h.add("bar%d%d" % (int(x), int(z)), (x, 1.0, z, x + 0.8, 7.2, z + 0.8), mat=brass, tag="trim")
    g = b.part("glow", B["head"], bright=True)
    g.add("light", (-3.0, 1.2, -3.0, 3.0, 7.0, 3.0), mat=veil, tag="light")
    g.add("core", (-1.6, 2.4, -1.6, 1.6, 5.8, 1.6), mat=pale, tag="light")
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "sleeve", (-2.6, -10.5, -2.6, 2.6, 2, 2.6), side, mat=robe, tag="cloth")
        add(a, "cuff", (-3.0, -12.0, -3.0, 3.0, -9.0, 3.0), side, mat=white, tag="cloth", rot=("x", -45, (0, -10.5, 0)))
        add(a, "fore", (-2.2, -13.0, -1.4, 2.2, -9.0, 7.0), side, mat=robe, tag="cloth")
        add(a, "hand", (-2.0, -13.0, 7.0, 0.6 if side > 0 else 2.0, -9.6, 9.6), side, mat=ink, tag="ink")
    a = [prt for prt in b.parts if prt.name == "arm_l"][0]
    a.add("book", (-9.6, -14.2, 7.4, -0.2, -12.4, 13.2), mat=book, tag="trim")
    a.add("page", (-8.8, -12.5, 8.0, -1.0, -11.9, 12.6), mat=pale, tag="light")
    robe_tail(b, B, robe, veil)
    return finish(b, ink, veil, soot=0.1)


# ================================================================================================ crypt
def crypt_sexton():
    """The crypt's gravedigger, still at work: a stooped man of grave dirt in a long coat, a wide hat, a shovel worn
    to a sliver and a grave lantern on a hook at his belt. His face is a skull under a cloth."""
    b = Boss("mob_crypt_sexton")
    coat, coat_d, dirt, bone, iron, wood, lamp, pale = ramps(
        b, "#4a4038", "#2a2420", "#5b4a36", "#d9d2bc", "#5e6466", "#6e5236", "#9fe08a", "#e8ffd8")
    B = frame(b, hunch=16, arm=1.05)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("waist", (-6.0, -3, -3.4, 6.0, 7, 3.4), mat=coat_d, tag="ink")
    p.add("coat_f", (-6.4, -16, 3.0, 6.4, 6, 4.2), mat=coat, tag="cloth")
    p.add("coat_b", (-6.6, -18, -4.4, 6.6, 6, -3.0), mat=coat, tag="cloth")
    p.add("belt", (-6.8, 3.0, -3.8, 6.8, 5.0, 4.4), mat=wood, tag="trim")
    p.add("hook", (-7.4, -2.0, 1.0, -6.4, 4.0, 2.0), mat=iron, tag="trim")
    p.add("lamp", (-9.4, -6.6, -0.4, -6.0, -2.0, 3.4), mat=iron, tag="trim")
    t = b.part("torso", B["chest"])
    t.add("coat", (-7.2, 0, -4.0, 7.2, 15, 4.0), mat=coat, tag="cloth")
    t.add("collar", (-6.0, 12.6, -4.6, 6.0, 16.6, 3.0), mat=coat_d, tag="cloth")
    t.add("dirt", (-6.8, 0.5, 3.9, 0.4, 5.5, 4.3), mat=dirt, tag="ink")
    h = b.part("head", B["head"])
    h.add("skull", (-4.4, 0, -4.4, 4.4, 9.0, 4.4), mat=bone, tag="pale")
    h.add("jaw", (-3.4, -1.6, -2.4, 3.4, 0.4, 4.0), mat=bone, tag="pale")
    h.add("cloth", (-4.8, -2.0, 1.0, 4.8, 3.2, 4.8), mat=coat_d, tag="cloth")
    h.add("brim", (-8.4, 8.6, -8.4, 8.4, 10.0, 8.4), mat=coat_d, tag="cloth")
    h.add("crown", (-5.0, 10.0, -5.0, 5.0, 14.6, 5.0), mat=coat_d, tag="cloth")
    h.add("band", (-5.2, 10.0, -5.2, 5.2, 11.4, 5.2), mat=dirt, tag="trim")
    both(h, "socket", (0.6, 4.0, 4.3, 3.4, 6.6, 4.55), mat=coat_d, tag="ink")
    h.add("nose", (-0.6, 3.0, 4.3, 0.6, 4.2, 4.55), mat=coat_d, tag="ink")
    g = b.part("glow", B["head"], bright=True)
    both(g, "eye", (1.4, 4.8, 4.5, 2.6, 5.8, 4.75), mat=lamp, tag="light")
    lf = b.part("lamp", B["hips"], bright=True)
    lf.add("flame", (-8.6, -5.8, 0.4, -6.8, -2.8, 2.6), mat=lamp, tag="light")
    lf.add("wick", (-8.0, -5.0, 1.0, -7.4, -3.6, 2.0), mat=pale, tag="light")
    f, palm = arms(b, B, coat, coat_d, bone, thick=2.2, cuff=coat_d)
    sh = f["r"]
    sh.add("haft", (-0.8, palm - 0.8, -8.0, 0.8, palm + 0.8, 12.0), mat=wood, tag="trim")
    sh.add("grip", (-2.2, palm - 0.8, -9.6, 2.2, palm + 0.8, -8.0), mat=wood, tag="trim")
    sh.add("blade", (-2.6, palm - 0.5, 12.0, 2.6, palm + 0.5, 19.0), mat=iron, tag="trim")
    legs(b, B, coat_d, coat_d, dirt, thick=2.6)
    return finish(b, dirt, lamp, soot=0.2)


def bone_reliquary():
    """A reliquary shrine that tore itself off the crypt wall and floats: a gilt box with a glass front, ribs for a
    cage around it, a skull behind the glass that watches. It spits bone shards through the bars."""
    b = Boss("mob_bone_reliquary")
    gold, gold_d, bone, bone_d, glass, wood, soul, pale = ramps(
        b, "#c49a3e", "#7a5a22", "#d9d2bc", "#a49c86", "#9fb8c2", "#4a3424", "#7fd0ff", "#e8f8ff")
    B = frame(b, hunch=0, floating=True, hip=26, neck=14)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("foot", (-6.0, -3.0, -4.4, 6.0, 1.0, 4.4), mat=gold_d, tag="trim")
    p.add("spine", (-1.4, -9.0, -1.4, 1.4, -3.0, 1.4), mat=bone, tag="pale")
    t = b.part("torso", B["chest"])
    t.add("back", (-6.4, -6.0, -4.4, 6.4, 10.0, -3.2), mat=wood, tag="ink")
    both(t, "side", (5.2, -6.0, -4.4, 6.4, 10.0, 4.4), mat=wood, tag="ink")
    t.add("frame_t", (-7.0, 9.0, -5.0, 7.0, 11.4, 5.0), mat=gold, tag="trim")
    t.add("frame_b", (-7.0, -7.0, -5.0, 7.0, -4.8, 5.0), mat=gold, tag="trim")
    t.add("mullion_v", (-0.5, -4.8, 4.4, 0.5, 9.0, 5.0), mat=gold_d, tag="trim")
    t.add("mullion_h", (-6.2, 6.6, 4.4, 6.2, 7.4, 5.0), mat=gold_d, tag="trim")
    t.add("niche", (-5.2, -4.8, -3.2, 5.2, 9.0, -2.8), mat=glass, tag="glass")
    t.add("skull", (-3.2, -1.4, -0.4, 3.2, 5.4, 4.2), mat=bone, tag="pale")
    t.add("jaw", (-2.4, -3.0, 0.4, 2.4, -1.2, 3.8), mat=bone_d, tag="pale")
    for i, y in enumerate((-4.0, 0.0, 4.0, 8.0)):
        both(t, "rib%d" % i, (7.0, y, -3.6, 9.0, y + 1.6, 6.4), mat=bone, tag="pale")
    h = b.part("head", B["head"])
    h.add("roof", (-7.6, -2.4, -5.6, 7.6, 0.0, 5.6), mat=gold_d, tag="trim")
    h.add("gable", (-5.0, 0.0, -4.0, 5.0, 3.4, 4.0), mat=gold, tag="trim")
    h.add("cross_v", (-0.6, 3.4, -0.6, 0.6, 9.0, 0.6), mat=gold, tag="trim")
    h.add("cross_h", (-2.4, 6.0, -0.6, 2.4, 7.2, 0.6), mat=gold, tag="trim")
    g = b.part("glow", B["chest"], bright=True)
    both(g, "eye", (0.6, 1.8, 4.25, 2.2, 3.0, 4.45), mat=soul, tag="light")
    g.add("heart", (-1.4, -4.0, 0.6, 1.4, -2.0, 3.4), mat=pale, tag="light")
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "arm", (-1.2, -12.0, -1.2, 1.2, 1.0, 1.2), side, mat=bone, tag="pale")
        add(a, "hand", (-1.8, -15.0, -1.0, 1.8, -12.0, 2.4), side, mat=bone_d, tag="pale")
    q = b.part("tail1", B["tail1"])
    q.add("vertebra_a", (-1.6, -5.0, -1.6, 1.6, 0.0, 1.6), mat=bone, tag="pale")
    q.add("vertebra_b", (-1.2, -10.0, -1.2, 1.2, -5.6, 1.2), mat=bone_d, tag="pale")
    finish(b, bone_d, None, soot=0.0)

    @b.paint
    def _grime(P):
        if P.tag == "pale" and P.face.dir not in ("up",):
            P.light[-1:, :] -= 0.12
    return b


# ================================================================================================ Mining Isle deep
def lost_collier():
    """A miner the deep kept: an ore crust grown over his shoulders and back like a second coat, a cracked helmet
    whose lamp still burns, a pick worn short. He shuffles; the crust glints when the lamp swings."""
    b = Boss("mob_lost_collier")
    cloth, cloth_d, ore, ore_hi, iron, wood, lamp, pale = ramps(
        b, "#4f4a44", "#2c2926", "#5d5a63", "#c8a46a", "#6f7478", "#6e5236", "#ffd27a", "#fff6dc")
    B = frame(b, hunch=14, wide=1.1)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("waist", (-6.4, -3, -3.6, 6.4, 7, 3.6), mat=cloth_d, tag="ink")
    p.add("belt", (-6.9, 2.8, -4.0, 6.9, 4.8, 4.0), mat=wood, tag="trim")
    p.add("crust", (-5.0, -1.0, -4.6, 3.0, 4.0, -3.4), mat=ore, tag="ore")
    t = b.part("torso", B["chest"])
    t.add("jacket", (-7.6, 0, -4.0, 7.6, 15, 4.0), mat=cloth, tag="cloth")
    t.add("crust_back", (-8.4, 4, -5.6, 8.4, 17.0, -2.0), mat=ore, tag="ore")
    t.add("crust_sh", (-9.6, 12.0, -4.6, -3.0, 18.0, 3.4), mat=ore, tag="ore")
    t.add("crust_sh2", (4.0, 13.0, -4.2, 9.2, 17.0, 2.0), mat=ore, tag="ore")
    t.add("braces", (-5.0, 0.5, 4.0, -3.4, 15.0, 4.4), mat=wood, tag="trim")
    h = b.part("head", B["head"])
    h.add("face", (-4.4, 0, -4.4, 4.4, 8.4, 4.4), mat=cloth_d, tag="ink")
    h.add("helmet", (-5.4, 5.6, -5.4, 5.4, 10.4, 5.4), mat=iron, tag="trim")
    h.add("brim", (-6.0, 5.6, -6.0, 6.0, 6.6, 6.6), mat=iron, tag="trim")
    h.add("lamp_box", (-1.8, 6.4, 5.4, 1.8, 9.4, 7.0), mat=wood, tag="trim")
    h.add("crack", (2.0, 8.0, -5.5, 3.0, 10.4, 5.5), mat=cloth_d, tag="ink")
    g = b.part("glow", B["head"], bright=True)
    g.add("lamp", (-1.2, 7.0, 7.0, 1.2, 8.8, 7.6), mat=lamp, tag="light")
    both(g, "eye", (1.0, 3.4, 4.3, 2.8, 4.4, 4.7), mat=pale, tag="light")
    f, palm = arms(b, B, cloth, cloth_d, cloth_d, thick=2.5, pad=ore)
    pk = f["r"]
    pk.add("haft", (-0.8, palm - 0.8, -3.0, 0.8, palm + 0.8, 10.0), mat=wood, tag="trim")
    pk.add("head", (-0.9, palm - 5.4, 9.0, 0.9, palm + 5.0, 11.2), mat=iron, tag="trim")
    legs(b, B, cloth, cloth_d, iron, thick=2.8)
    finish(b, cloth_d, lamp, soot=0.22)
    speckle(b, ore_hi, 0.12, 17, tags=("ore",), cell=1.5)
    return b


def slag_tosser():
    """A furnace hand gone feral in the deep: a leather apron burnt through, a bucket of glowing slag hooked to his
    belt, tongs in one hand, the other bare and black. He lobs the slag in hissing lumps."""
    b = Boss("mob_slag_tosser")
    leather, leather_d, soot, iron, slag, hot, skin, rope = ramps(
        b, "#6b4a30", "#3e2a1c", "#221e1c", "#4a4c50", "#ff7a22", "#ffd890", "#6a5448", "#9a8a6a")
    B = frame(b, hunch=10, wide=1.05)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("waist", (-6.0, -3, -3.4, 6.0, 7, 3.4), mat=soot, tag="ink")
    p.add("apron", (-5.0, -15, 3.4, 5.0, 6.0, 4.4), mat=leather, tag="cloth")
    p.add("burn", (-2.0, -12, 4.3, 1.4, -8, 4.6), mat=soot, tag="ink")
    p.add("bucket", (5.6, -7.0, -2.6, 10.4, -1.0, 2.6), mat=iron, tag="trim")
    p.add("bail", (6.0, -1.0, -0.4, 10.0, 1.4, 0.4), mat=iron, tag="trim")
    t = b.part("torso", B["chest"])
    t.add("chest", (-7.0, 0, -3.8, 7.0, 15, 3.8), mat=skin, tag="ink")
    t.add("apron", (-5.2, 2, 3.8, 5.2, 15.0, 4.6), mat=leather, tag="cloth")
    t.add("strap", (-6.0, 11.0, -3.9, 6.0, 13.0, 4.7), mat=leather_d, tag="trim")
    t.add("hump", (-5.4, 9.0, -5.0, 5.4, 15.0, -3.4), mat=skin, tag="ink")
    h = b.part("head", B["head"])
    h.add("skull", (-4.4, 0, -4.4, 4.4, 8.6, 4.4), mat=skin, tag="ink")
    h.add("goggles", (-4.8, 4.4, 4.0, 4.8, 6.2, 5.0), mat=leather_d, tag="trim")
    h.add("cap", (-4.8, 6.6, -4.8, 4.8, 9.6, 4.8), mat=leather, tag="cloth")
    g = b.part("glow", B["head"], bright=True)
    both(g, "lens", (1.0, 4.6, 4.95, 3.4, 6.0, 5.25), mat=slag, tag="light")
    sg = b.part("slag", B["hips"], bright=True)
    sg.add("slag", (6.2, -2.0, -2.0, 9.8, -0.6, 2.0), mat=slag, tag="light")
    sg.add("slag_hot", (7.2, -1.2, -1.0, 8.8, -0.4, 1.0), mat=hot, tag="light")
    f, palm = arms(b, B, skin, soot, soot, thick=2.4, cuff=leather_d)
    tg = f["r"]
    tg.add("tong_a", (-0.4, palm - 0.4, -1.0, 0.4, palm + 0.4, 12.0), mat=iron, tag="trim")
    tg.add("tong_b", (-0.4, palm - 1.6, -1.0, 0.4, palm - 0.8, 12.0), mat=iron, tag="trim")
    tg.add("lump", (-1.2, palm - 2.0, 11.0, 1.2, palm + 0.6, 13.6), mat=slag, tag="light")
    legs(b, B, leather_d, soot, iron, thick=2.7)
    return finish(b, soot, slag, soot=0.24)


# ================================================================================================ fishing
def _dock_dredger(sid, deep):
    """A dock worker the harbour took: kelp for hair and a bucket for a helmet, a rope coiled over one shoulder and
    a boat hook. Barnacles on his boots. The deep tiers come up darker, with a lamp-fish glow under the bucket."""
    b = Boss(sid)
    if deep:
        skin, skin_d, kelp, wood, iron, rope, eye, pale = ramps(
            b, "#2e4a4c", "#1a2a2c", "#2a4a2e", "#3e3226", "#3a4246", "#6a6248", "#5ff0d0", "#e0fff6")
    else:
        skin, skin_d, kelp, wood, iron, rope, eye, pale = ramps(
            b, "#5a7a6e", "#34483e", "#4f7a3a", "#6e5236", "#6a7276", "#a48f62", "#9ff0ff", "#f0ffff")
    B = frame(b, hunch=10)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("waist", (-6.0, -3, -3.4, 6.0, 7, 3.4), mat=skin_d, tag="ink")
    p.add("trousers", (-6.4, -4, -3.8, 6.4, 4.4, 3.8), mat=wood, tag="cloth")
    p.add("rope_belt", (-6.6, 3.0, -4.0, 6.6, 4.6, 4.0), mat=rope, tag="trim")
    t = b.part("torso", B["chest"])
    t.add("chest", (-7.0, 0, -3.8, 7.0, 15, 3.8), mat=skin, tag="ink")
    t.add("vest", (-7.4, 2.0, -4.2, 7.4, 15.4, 4.2), mat=wood, tag="cloth")
    t.add("coil", (-8.4, 6.0, -4.6, -4.0, 16.0, 4.6), mat=rope, tag="trim")
    t.add("kelp", (-6.0, 4.0, 4.1, 2.0, 10.0, 4.6), mat=kelp, tag="cloth")
    h = b.part("head", B["head"])
    h.add("face", (-4.4, 0, -4.4, 4.4, 8.4, 4.4), mat=skin, tag="ink")
    h.add("bucket", (-5.2, 4.2, -5.2, 5.2, 11.6, 5.2), mat=iron, tag="trim")
    h.add("rim", (-5.6, 4.0, -5.6, 5.6, 5.4, 5.6), mat=iron, tag="trim")
    h.add("handle", (-5.6, 5.0, -0.4, 5.6, 6.0, 0.4), mat=iron, tag="trim")
    h.add("kelp_l", (3.4, -6.0, -4.6, 5.0, 4.4, 2.0), mat=kelp, tag="cloth")
    h.add("kelp_r", (-5.0, -4.0, -4.6, -3.4, 4.4, 1.0), mat=kelp, tag="cloth")
    g = b.part("glow", B["head"], bright=True)
    both(g, "eye", (1.0, 2.6, 4.3, 2.8, 3.8, 4.7), mat=eye, tag="light")
    if deep:
        g.add("lure", (-0.8, 2.0, 5.6, 0.8, 3.6, 7.2), mat=pale, tag="light")
    f, palm = arms(b, B, skin, skin_d, skin_d, thick=2.3)
    hk = f["r"]
    hk.add("pole", (-0.7, palm - 0.7, -8.0, 0.7, palm + 0.7, 14.0), mat=wood, tag="trim")
    hk.add("hook", (-0.8, palm - 0.8, 14.0, 0.8, palm + 4.0, 15.6), mat=iron, tag="trim")
    hk.add("barb", (-0.8, palm + 2.4, 12.0, 0.8, palm + 4.0, 14.0), mat=iron, tag="trim")
    legs(b, B, wood, skin_d, iron, thick=2.7)
    finish(b, skin_d, eye, soot=0.12)
    speckle(b, pale, 0.08, 23, tags=("trim",), cell=1.0)
    return b


def dock_dredger():
    return _dock_dredger("mob_dock_dredger", False)


def dock_dredger_deep():
    return _dock_dredger("mob_dock_dredger_deep", True)


def current_wretch():
    """An eel as long as a boat, wound round its own lantern lure: a blunt head with a jaw of glass needles, a lure on
    a stalk that hangs before its eyes, fins like torn sails. It swims; it does not beam. It spits the lure's light."""
    b = Boss("mob_current_wretch")
    b.size, b.scale_ref = 1.0, 1.0
    hide, hide_d, belly, fin, glass, stalk, lure, pale = ramps(
        b, "#3c5a5e", "#1e2e30", "#8aa6a0", "#5a7a7a", "#cfe8ee", "#2a3a3c", "#ffe08a", "#fffbe8")
    B = {}
    B["hips"] = b.bone("hips", None, (0, 8, 0))
    B["chest"] = b.bone("chest", B["hips"], (0, 0, 6))
    B["head"] = b.bone("head", B["chest"], (0, 0, 9))
    B["tail1"] = b.bone("tail1", B["hips"], (0, 0, -6))
    B["tail2"] = b.bone("tail2", B["tail1"], (0, 0, -10))
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("body", (-4.4, -4.0, -6.0, 4.4, 4.4, 1.0), mat=hide, tag="ink")
    p.add("belly", (-3.6, -4.6, -5.4, 3.6, -3.4, 0.6), mat=belly, tag="pale")
    p.add("fin_top", (-0.5, 4.4, -6.0, 0.5, 8.4, 0.0), mat=fin, tag="cloth")
    t = b.part("torso", B["chest"])
    t.add("body", (-5.0, -4.6, -1.0, 5.0, 5.0, 9.4), mat=hide, tag="ink")
    t.add("belly", (-4.2, -5.2, -0.4, 4.2, -4.0, 8.8), mat=belly, tag="pale")
    both(t, "fin", (5.0, -1.0, 0.0, 10.0, 0.4, 7.0), mat=fin, tag="cloth", rot=("z", -22.5, (5.0, -0.3, 3.5)))
    h = b.part("head", B["head"])
    h.add("skull", (-5.2, -3.6, 0.0, 5.2, 5.0, 8.4), mat=hide_d, tag="ink")
    h.add("jaw", (-4.6, -6.0, 0.6, 4.6, -3.4, 8.8), mat=hide, tag="ink")
    for i, x in enumerate((-3.6, -1.6, 0.4, 2.4)):
        h.add("tooth%d" % i, (x, -3.6, 8.0, x + 0.9, -1.4, 8.8), mat=glass, tag="pale")
    h.add("stalk", (-0.5, 5.0, 4.0, 0.5, 11.0, 5.0), mat=stalk, tag="trim")
    h.add("stalk2", (-0.5, 10.0, 5.0, 0.5, 11.0, 11.0), mat=stalk, tag="trim")
    h.add("drop", (-0.4, 7.4, 10.2, 0.4, 10.0, 11.0), mat=stalk, tag="trim")
    g = b.part("glow", B["head"], bright=True)
    g.add("lure", (-1.6, 4.8, 9.0, 1.6, 7.8, 12.2), mat=lure, tag="light")
    g.add("lure_core", (-0.8, 5.6, 9.8, 0.8, 7.0, 11.4), mat=pale, tag="light")
    both(g, "eye", (3.6, 1.6, 4.6, 5.4, 3.4, 6.8), mat=lure, tag="light")
    q1 = b.part("tail1", B["tail1"])
    q1.add("body", (-3.8, -3.6, -10.4, 3.8, 3.8, 0.4), mat=hide, tag="ink")
    q1.add("fin", (-0.5, 3.8, -10.0, 0.5, 7.0, -1.0), mat=fin, tag="cloth")
    q2 = b.part("tail2", B["tail2"])
    q2.add("body", (-2.8, -2.8, -9.0, 2.8, 2.8, 0.4), mat=hide_d, tag="ink")
    q2.add("fluke", (-0.6, -6.0, -14.0, 0.6, 6.0, -8.0), mat=fin, tag="cloth")
    return finish(b, hide_d, lure, soot=0.0)


# ================================================================================================ Morningbell
def restless_sleeper():
    """Someone who should be sleeping under the Morningbell grass and got up instead: a pale ghost in a striped
    nightshirt and a nightcap with a little bell for a bobble, eyes shut, one arm out like a sleepwalker, a candle
    stub held up in the other hand. The hem is grey with grave dirt and frays to nothing. Not frightening; a little
    sad."""
    b = Boss("mob_restless_sleeper")
    shirt, stripe, skin, cap, bell, eye, flame, dirt = ramps(
        b, "#c9cfdc", "#8f9bbd", "#bfd2d8", "#56679e", "#d8b04a", "#9fd8ff", "#ffd27a", "#5a5248")
    wax, brass, wick = ramps(b, "#efe6cc", "#b88a30", "#fff6dc")
    B = frame(b, hunch=6, floating=True, hip=24)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("shirt", (-6.2, -4, -4.0, 6.2, 7, 4.0), mat=shirt, tag="cloth")
    t = b.part("torso", B["chest"])
    t.add("shirt", (-6.8, 0, -3.8, 6.8, 15, 3.8), mat=shirt, tag="cloth")
    t.add("collar", (-4.6, 13.4, -4.2, 4.6, 15.8, 4.3), mat=stripe, tag="trim")
    t.add("placket", (-1.0, 1.0, 3.8, 1.0, 13.4, 4.2), mat=stripe, tag="trim")
    for i, y in enumerate((4.0, 8.0, 11.6)):
        t.add("button%d" % i, (-0.6, y, 4.1, 0.6, y + 1.2, 4.4), mat=bell, tag="trim")
    h = b.part("head", B["head"])
    h.add("face", (-4.2, 0, -4.2, 4.2, 8.2, 4.2), mat=skin, tag="pale")
    h.add("cap", (-4.6, 5.8, -4.6, 4.6, 9.6, 4.6), mat=cap, tag="cloth")
    h.add("cap_band", (-4.8, 5.4, -4.8, 4.8, 6.6, 4.8), mat=shirt, tag="trim")
    h.add("cap_tip", (-2.4, 8.6, -6.4, 2.4, 11.0, -2.0), mat=cap, tag="cloth", rot=("x", -22.5, (0, 8.6, -2.0)))
    h.add("bell", (-1.4, 9.0, -9.8, 1.4, 11.8, -7.0), mat=bell, tag="trim")
    h.add("clapper", (-0.4, 8.2, -8.8, 0.4, 9.0, -8.0), mat=dirt, tag="trim")
    both(h, "lid", (0.8, 3.9, 4.2, 3.2, 4.5, 4.45), mat=stripe, tag="ink")
    h.add("mouth", (-1.2, 1.4, 4.2, 1.2, 2.0, 4.45), mat=stripe, tag="ink")
    g = b.part("glow", B["head"], bright=True)
    both(g, "eye", (1.2, 3.3, 4.25, 2.8, 3.9, 4.5), mat=eye, tag="light")
    # the sleepwalker's arms: the left one out before him, the right one bent, the candle held up
    a = b.part("arm_l", B["arm_l"])
    a.add("sleeve", (-2.2, -2.0, -2.2, 2.2, 2.2, 9.0), mat=shirt, tag="cloth")
    a.add("cuff", (-2.5, -2.3, 8.0, 2.5, 2.5, 9.6), mat=stripe, tag="trim")
    a.add("hand", (-1.8, -1.6, 9.6, 1.8, 1.6, 12.6), mat=skin, tag="pale")
    r = b.part("arm_r", B["arm_r"])
    r.add("upper", (-2.2, -9.0, -2.2, 2.2, 2.2, 2.2), mat=shirt, tag="cloth")
    r.add("fore", (-2.0, -10.6, -2.0, 2.0, -6.6, 7.4), mat=shirt, tag="cloth")
    r.add("cuff", (-2.3, -10.9, 5.6, 2.3, -6.3, 7.0), mat=stripe, tag="trim")
    r.add("hand", (-1.8, -10.4, 7.0, 1.8, -7.0, 10.2), mat=skin, tag="pale")
    r.add("dish", (-2.4, -7.0, 6.8, 2.4, -6.2, 11.2), mat=brass, tag="trim")
    r.add("candle", (-0.9, -6.2, 8.1, 0.9, -2.6, 9.9), mat=wax, tag="pale")
    r.add("drip", (0.9, -5.0, 8.6, 1.3, -3.4, 9.2), mat=wax, tag="pale")
    fl = b.part("flame", B["arm_r"], bright=True)
    fl.add("flame", (-0.7, -2.6, 8.3, 0.7, 0.4, 9.7), mat=flame, tag="light")
    fl.add("wick", (-0.3, -2.4, 8.7, 0.3, -1.2, 9.3), mat=wick, tag="light")
    robe_tail(b, B, shirt, None, w1=6.0, w2=4.4)
    finish(b, dirt, None, soot=0.0, hem=0.08)

    @b.paint
    def _stripes(P):
        if P.tag == "cloth" and P.face.dir not in ("up", "down") and P.bone != "head":
            P.set((np.floor(P.x) + np.floor(P.z)) % 4 == 0, stripe)

    @b.paint
    def _grave(P):
        # the hem frays into grave dirt: the lowest pixels of the nightshirt go grey and brown
        if P.tag == "cloth" and P.bone in ("tail1", "tail2"):
            P.set(P.y < 4.0 + 3.0 * hash01(np.floor(P.x), 0, np.floor(P.z), 7), dirt)
    return b


# ================================================================================================ what they throw
def _shot(sid, build):
    b = Boss(sid)
    b.size, b.scale_ref = 1.0, 1.0
    bone = b.bone("hips", None, (0, 0, 0))
    build(b, bone)
    glow(b, ("light",), 0.34)
    return b


def shot_stone():
    def build(b, bone):
        stone, stone_d, dust = ramps(b, "#8a8780", "#5e5c57", "#b9b2a0")
        q = b.part("shot", bone)
        q.add("stone", (-2.0, -1.8, -2.2, 2.0, 1.8, 2.2), mat=stone, tag="trim")
        q.add("chip", (-1.4, 1.6, -1.0, 1.0, 2.6, 1.4), mat=stone_d, tag="trim")
        q.add("dust", (-1.2, -2.6, -1.6, 1.4, -1.6, 1.0), mat=dust, tag="trim")
    return _shot("mob_shot_stone", build)


def shot_orb():
    def build(b, bone):
        veil, pale, brass = ramps(b, "#a99cff", "#f4efff", "#b88a30")
        q = b.part("shot", bone, bright=True)
        q.add("orb", (-2.2, -2.2, -2.2, 2.2, 2.2, 2.2), mat=veil, tag="light")
        q.add("core", (-1.2, -1.2, -1.2, 1.2, 1.2, 1.2), mat=pale, tag="light")
        q.add("ring", (-3.0, -0.4, -3.0, 3.0, 0.4, 3.0), mat=brass, tag="trim")
    return _shot("mob_shot_orb", build)


def shot_bone():
    def build(b, bone):
        white, grey, soul = ramps(b, "#e8e0c8", "#a49c86", "#7fd0ff")
        q = b.part("shot", bone)
        tilt = ("z", 45, (0, 0, 0))
        q.add("shaft", (-5.0, -0.8, -0.8, 4.0, 0.8, 0.8), mat=white, tag="trim", rot=tilt)
        q.add("knob", (-6.4, -1.4, -1.4, -4.6, 1.4, 1.4), mat=grey, tag="trim", rot=tilt)
        q.add("point", (4.0, -0.5, -0.5, 6.4, 0.5, 0.5), mat=grey, tag="trim", rot=tilt)
        q.add("spark", (6.2, -0.3, -0.3, 6.8, 0.3, 0.3), mat=soul, tag="light", rot=tilt)
    return _shot("mob_shot_bone", build)


def shot_slag():
    def build(b, bone):
        slag, hot, crust = ramps(b, "#ff7a22", "#ffd890", "#3a2a22")
        q = b.part("shot", bone, bright=True)
        q.add("lump", (-2.2, -2.0, -2.2, 2.2, 2.0, 2.2), mat=slag, tag="light")
        q.add("hot", (-1.2, -1.0, -1.2, 1.2, 1.0, 1.2), mat=hot, tag="light")
        q.add("crust", (-2.4, 1.2, -1.6, 1.0, 2.4, 1.8), mat=crust, tag="trim")
    return _shot("mob_shot_slag", build)


def shot_spike():
    def build(b, bone):
        iron, rust, red = ramps(b, "#4a4a4c", "#9a5a34", "#6e2a24")
        q = b.part("shot", bone)
        tilt = ("z", 45, (0, 0, 0))
        q.add("shaft", (-6.0, -0.7, -0.7, 4.0, 0.7, 0.7), mat=iron, tag="trim", rot=tilt)
        q.add("head", (4.0, -1.3, -1.3, 7.0, 1.3, 1.3), mat=rust, tag="trim", rot=tilt)
        q.add("rag", (-6.0, -1.6, -0.2, -3.0, 1.6, 0.2), mat=red, tag="trim", rot=tilt)
    return _shot("mob_shot_spike", build)


def shot_lure():
    def build(b, bone):
        lure, pale, glass = ramps(b, "#ffe08a", "#fffbe8", "#cfe8ee")
        q = b.part("shot", bone, bright=True)
        q.add("glow", (-1.8, -1.8, -1.8, 1.8, 1.8, 1.8), mat=lure, tag="light")
        q.add("core", (-0.9, -0.9, -0.9, 0.9, 0.9, 0.9), mat=pale, tag="light")
        q.add("halo", (-2.6, -0.3, -2.6, 2.6, 0.3, 2.6), mat=glass, tag="light")
    return _shot("mob_shot_lure", build)


def all_monsters():
    return [hollow_patrolman(), toll_slinger(), wall_crawler(), lampwretch(), ash_warden(), ash_warden_t3(),
            veil_choir(), crypt_sexton(), bone_reliquary(), lost_collier(), slag_tosser(), dock_dredger(),
            dock_dredger_deep(), current_wretch(), restless_sleeper(),
            shot_stone(), shot_orb(), shot_bone(), shot_slag(), shot_spike(), shot_lure()]


_WALK = {"leg_l": (-28, 0, 0), "leg_r": (24, 0, 0), "arm_l": (20, 0, 0), "arm_r": (-20, 0, 0), "chest": (-4, 6, 0)}
_WINDUP = {"chest": (14, -25, 0), "arm_r": (150, 0, -20), "arm_l": (-30, 0, 20), "head": (-10, 20, 0)}
POSES = {m: {"windup": _WINDUP, "walk": _WALK} for m in (
    "mob_hollow_patrolman", "mob_toll_slinger", "mob_lampwretch", "mob_ash_warden", "mob_ash_warden_t3",
    "mob_crypt_sexton", "mob_lost_collier", "mob_slag_tosser", "mob_dock_dredger", "mob_dock_dredger_deep")}
POSES["mob_wall_crawler"] = {"walk": {"leg_l": (-20, 0, 0), "leg_r": (20, 0, 0), "arm_l": (15, 0, 0), "arm_r": (-15, 0, 0)}}
POSES["mob_veil_choir"] = {"cast": {"arm_l": (70, 0, 10), "arm_r": (70, 0, -10), "tail1": (-12, 0, 0)}}
