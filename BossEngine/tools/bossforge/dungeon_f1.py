"""The bodies of the dungeons' first floor, the Warden's Prison (2026-12-16): six monsters, what one of them
throws, a length of chain, and the floor's boss.

    mob_f1_shackled       a starved prisoner bent over his own chains: wrist irons, a collar, and on the longer
                          chain the stone it was torn out of the wall with
    mob_f1_rat            the Gaol Rat: as long as a dog and as low as a boot, a naked tail as long again
    mob_f1_chainlasher    a jailer's hound of a man: cropped hood, iron muzzle, one arm wound thick with chain,
                          the hook in the other fist (a part of its own)
    mob_f1_turnkey        the Turnkey: a belly behind a leather apron, a sack hood, a ring of keys that swings
                          at his belt, a banded cudgel
    mob_f1_wailer         the shade of one of the Nameless: a grey shroud that floats, the mouth bound, the hands
                          clapped over the ears, light where the scream cannot get out
    mob_f1_head_turnkey   the room's Warden, half again a man: a coat hung with keys, a wide hat, a great key for
                          a mace, a cage lantern on a crook
    mob_f1_sentinel       the boss, the prison's last door walking: riveted iron four blocks high, the chest a
                          cell door with a barred, lit window (a part and a bone of its own: it swings open),
                          shoulders that are door hinges, a padlock for a helm, a key as long as a man for a maul
    mob_shot_hook         what the Chainlasher throws
    mob_f1_chain          a block's length of chain along +Z, for the line between a thrown hook and its thrower
                          and for the Sentinel's sweep

The prison's palette and nothing else: old iron, rust, bone, grey rag, leather, and tallow light for the few
things that glow. Flat colour, a rivet row, rust that climbs from the lower edges; no speckle. Every monster stands
on the bones BodyMoves knows, so the Wardrobe drives it; the Sentinel has the two-jointed limbs of a boss.

The Sentinel is named mob_* as well: the boss bodies' code range (9101 to 9300) is full, and a catalog key equal to
the template id (dungeon_sentinel) would make BossManager hide the mob before a director exists that dresses it.
Its director calls BossBody.dress(plugin, mob, "mob_f1_sentinel"). docs/dungeons/BODIES.md is the sheet for
whoever writes that director.
"""
import numpy as np

from bossforge import Boss, add, both, edge, glow
from monsters import SIDES, bands, bones, hems, lit, ramps, rivets, sides, worn

IRON, IRON_D, IRON_L = "#4b4f57", "#2b2d33", "#7a7f89"
RUST = "#74452c"
BONE = "#d8cfb4"
RAG, RAG_D = "#857f70", "#57534a"
SKIN, SKIN_D = "#a69c87", "#7b7263"
LEATHER, LEATHER_D = "#62432a", "#3b291c"
BRASS, BRASS_L = "#a07c34", "#d0ac58"
TALLOW, FLAME = "#ffb44a", "#fff0c4"
VOID = "#0f0d10"
STONE = "#8c897f"


def chain(part, name, at, links, side=1, link=3.2, wide=1.2, thin=0.55, mat=0, tag="chain"):
    """A chain hanging from ``at``: links seen broad and narrow by turns. Returns the height of its lower end."""
    x, y, z = at
    step = link - 0.7
    for i in range(links):
        a, c = (wide, thin) if i % 2 == 0 else (thin, wide)
        top = y - i * step
        add(part, "%s%d" % (name, i), (x - a, top - link, z - c, x + a, top, z + c), side, mat=mat, tag=tag)
    return y - (links - 1) * step - link


def chain_z(part, name, z0, z1, link=4.0, wide=1.5, thin=0.7, mat=0, tag="chain", rot=None):
    """A chain along z from z0 to z1 (a thrown line, a taut length)."""
    step = link - 0.8
    i = 0
    z = z0
    while z < z1 - 0.01:
        a, c = (wide, thin) if i % 2 == 0 else (thin, wide)
        end = min(z + link, z1)
        part.add("%s%d" % (name, i), (-a, -c, z, a, c, end), mat=mat, tag=tag, rot=rot)
        z += step
        i += 1


def key(part, name, x, top, length, side=1, mat=0, tag="key", z=(-0.55, 0.55), bit=1.0):
    """A key hanging by its bow from ``top``: bow, shaft, and the bit turned to ``bit`` (+1 to +x)."""
    z0, z1 = z
    add(part, name + "_bow", (x - 1.4, top - 2.6, z0 - 0.1, x + 1.4, top, z1 + 0.1), side, mat=mat, tag=tag)
    add(part, name + "_shaft", (x - 0.6, top - length, z0, x + 0.6, top - 2.4, z1), side, mat=mat, tag=tag)
    b0, b1 = (x + 0.6, x + 2.4) if bit > 0 else (x - 2.4, x - 0.6)
    add(part, name + "_bit", (b0, top - length, z0, b1, top - length + 2.4, z1), side, mat=mat, tag=tag)


# ================================================================================================ the Shackled
def shackled():
    """A prisoner nobody let out. Skin over ribs, bent nearly double, the head hanging; arms too long, each in a
    wrist iron with its chain still on it: the right one snapped short, the left one long, and at its end the
    stone it was pulled out of the wall with. An iron collar, a rag round the hips, one ankle iron."""
    b = Boss("mob_f1_shackled")
    b.size, b.scale_ref = 1.08, 1.0
    skin, skin_d, rag, rag_d, iron, iron_d, rust, void, stone = ramps(
        b, "#b7af9c", "#8a8271", "#4b4741", "#302d2a", IRON, IRON_D, RUST, VOID, STONE)
    B = bones(b, hip=23, chest=7, neck=17, hunch=24, shoulder=8.2, arm_y=14, leg_x=3.2, head_z=2.0,
              head_back=0.3, arm_rest=(36, 0, 3))
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("hip", (-4.4, -1.0, -2.6, 4.4, 5.0, 2.6), mat=skin_d, tag="skin")
    p.add("rope", (-4.9, 3.0, -3.1, 4.9, 4.4, 3.1), mat=rag_d, tag="trim")
    p.add("rag_front", (-4.2, -9.0, 2.6, 1.6, 3.4, 3.5), mat=rag, tag="cloth")
    p.add("rag_front_b", (1.6, -5.0, 2.6, 4.2, 3.4, 3.5), mat=rag, tag="cloth")
    p.add("rag_back", (-3.6, -7.0, -3.5, 4.2, 3.4, -2.6), mat=rag, tag="cloth")
    p.add("rag_side", (-5.0, -4.0, -2.4, -4.2, 3.4, 2.4), mat=rag, tag="cloth")
    t = b.part("torso", B["chest"])
    t.add("waist", (-3.6, -1.0, -2.3, 3.6, 7.0, 2.4), mat=skin_d, tag="skin")
    t.add("ribs", (-5.2, 6.0, -3.0, 5.2, 16.0, 3.4), mat=skin, tag="ribs")
    t.add("spine", (-0.8, 0.0, -3.7, 0.8, 15.0, -2.9), mat=skin, tag="spine")
    t.add("shirt", (-5.6, 3.0, 3.3, -0.6, 15.0, 4.0), mat=rag, tag="cloth")
    t.add("shirt_strap", (-5.7, 14.6, -3.4, -2.6, 16.6, 4.0), mat=rag, tag="cloth")
    t.add("shirt_back", (-5.6, 1.0, -3.7, 1.0, 15.0, -3.0), mat=rag, tag="cloth")
    t.add("collar", (-3.9, 15.8, -3.6, 3.9, 18.6, 4.0), mat=iron, tag="plate")
    t.add("collar_loop", (-1.0, 14.0, 4.0, 1.0, 16.6, 5.0), mat=iron_d, tag="trim")
    chain(t, "neck_chain", (0.0, 14.4, 4.7), 4, link=3.4, wide=1.4, thin=0.65, mat=iron_d)
    h = b.part("head", B["head"])
    h.add("skull", (-3.7, 0.4, -3.8, 3.7, 7.8, 3.6), mat=skin, tag="skin")
    h.add("jaw", (-2.8, -1.6, -1.4, 2.8, 0.6, 3.4), mat=skin_d, tag="skin")
    h.add("brow", (-3.5, 5.0, 3.4, 3.5, 6.0, 4.1), mat=skin_d, tag="skin")
    both(h, "socket", (0.7, 3.2, 3.5, 2.9, 5.0, 3.75), mat=void, tag="ink")
    h.add("mouth", (-1.8, -1.0, 3.3, 1.8, 1.0, 3.55), mat=void, tag="ink")
    h.add("hair", (-3.9, 1.0, -4.3, 3.9, 6.6, -3.6), mat=rag_d, tag="cloth")
    h.add("hair_l", (3.5, 0.0, -3.6, 4.1, 5.0, -0.6), mat=rag_d, tag="cloth")
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "upper", (-1.5, -9.6, -1.5, 1.5, 1.2, 1.5), side, mat=skin, tag="skin")
        add(a, "elbow", (-1.8, -10.6, -1.8, 1.8, -8.8, 1.8), side, mat=skin_d, tag="skin")
        add(a, "fore", (-1.3, -18.0, -1.3, 1.3, -10.2, 1.3), side, mat=skin, tag="skin")
        add(a, "iron", (-2.3, -19.6, -2.3, 2.3, -16.2, 2.3), side, mat=iron, tag="plate")
        add(a, "hand", (-1.6, -23.0, -1.5, 1.6, -19.6, 1.9), side, mat=skin_d, tag="skin")
        add(a, "claw", (-1.4, -25.2, 0.5, 1.4, -23.0, 1.9), side, mat=skin, tag="skin")
        add(a, "staple", (2.3, -18.8, -0.9, 3.5, -17.0, 0.9), side, mat=iron_d, tag="trim")
        low = chain(a, "chain", (3.3, -17.6, 0.0), 6 if side > 0 else 3, side, link=3.7, wide=1.7, thin=0.75,
                    mat=iron_d)
        if side > 0:
            add(a, "stone", (0.9, low - 3.8, -2.4, 5.5, low + 0.6, 2.4), side, mat=stone, tag="stone")
            add(a, "stone_chip", (1.6, low - 5.2, -1.4, 4.2, low - 3.8, 1.8), side, mat=stone, tag="stone")
        leg = b.part("leg_" + n, B["leg_" + n])
        add(leg, "breech", (-2.2, -7.0, -2.2, 2.2, 0.8, 2.2), side, mat=rag, tag="cloth")
        add(leg, "thigh", (-1.7, -10.4, -1.7, 1.7, -6.0, 1.7), side, mat=skin, tag="skin")
        add(leg, "knee", (-1.9, -11.6, -1.2, 1.9, -9.6, 2.4), side, mat=skin_d, tag="skin")
        add(leg, "shin", (-1.4, -20.2, -1.4, 1.4, -11.0, 1.4), side, mat=skin, tag="skin")
        add(leg, "foot", (-1.8, -22.0, -1.7, 1.8, -20.0, 3.8), side, mat=skin_d, tag="skin")
    leg = b.get("leg_r")
    leg.add("ankle_iron", (-2.3, -19.4, -2.3, 2.3, -16.8, 2.3), mat=iron, tag="plate")
    chain(leg, "ankle_chain", (-3.0, -17.4, -1.0), 2, link=3.0, wide=1.1, mat=iron_d)
    bands(b, skin_d, ("ribs",), period=2.6, width=0.9, axis="y", faces=("south", "east", "west"))
    bands(b, skin_d, ("spine",), period=3.0, width=1.0, axis="y")
    worn(b, rust, ("plate",), 11, reach=2.0, share=0.5)
    worn(b, rag_d, ("cloth",), 5, reach=4.0, share=0.6)
    hems(b)
    b.point("hand_r", B["arm_r"], (0, -22, 1))
    b.point("hand_l", B["arm_l"], (0, -22, 1))
    b.point("head", B["head"], (0, 4, 0))
    return b


# ================================================================================================ the Gaol Rat
def gaol_rat():
    """A rat the size of a dog, fed on what the prison throws away. High in the haunch and low in the head, a
    bristle ridge down the back, two long yellow teeth, ears like torn leather, eyes that catch the tallow light,
    and a naked ringed tail as long as the rest of it."""
    b = Boss("mob_f1_rat")
    b.size, b.scale_ref = 1.0, 1.0
    fur, fur_d, belly, pink, tooth, eye, void = ramps(
        b, "#514840", "#352e2a", "#8b8072", "#a8806f", "#d9c98a", TALLOW, VOID)
    B = {}
    B["hips"] = b.bone("hips", None, (0, 9.5, -6))
    B["chest"] = b.bone("chest", B["hips"], (0, -1.0, 13))
    B["head"] = b.bone("head", B["chest"], (0, 0.0, 6.0), rest=(-10, 0, 0))
    for side, n in SIDES:
        B["arm_" + n] = b.bone("arm_" + n, B["chest"], (side * 4.4, -2.0, 1.0))
        B["leg_" + n] = b.bone("leg_" + n, B["hips"], (side * 5.6, -1.5, -1.5))
    # a tail lies back, not down: the moves lift it as it runs, the rest pose lets it droop
    B["tail1"] = b.bone("tail1", B["hips"], (0, 0.5, -8.0), rest=(16, 0, 0))
    B["tail2"] = b.bone("tail2", B["tail1"], (0, 0, -11.0), rest=(12, 0, 0))
    p = b.part("body", B["hips"], shadow=True)
    p.add("haunch", (-6.4, -4.6, -8.2, 6.4, 5.4, 4.0), mat=fur, tag="fur")
    p.add("haunch_top", (-4.8, 5.4, -7.0, 4.8, 7.0, 2.6), mat=fur, tag="fur")
    p.add("back", (-5.4, -4.4, 4.0, 5.4, 5.0, 12.0), mat=fur, tag="fur")
    p.add("shoulder", (-5.0, -4.8, 12.0, 5.0, 3.8, 17.0), mat=fur, tag="fur")
    p.add("belly", (-4.6, -5.6, -5.0, 4.6, -4.4, 13.0), mat=belly, tag="belly")
    p.add("ridge", (-1.1, 7.0, -6.4, 1.1, 8.8, 1.0), mat=fur_d, tag="bristle")
    p.add("ridge_b", (-0.9, 5.0, 1.0, 0.9, 6.8, 9.0), mat=fur_d, tag="bristle")
    p.add("ridge_c", (-0.8, 3.8, 9.0, 0.8, 5.4, 15.0), mat=fur_d, tag="bristle")
    p.add("rump", (-4.6, -3.6, -9.4, 4.6, 4.4, -8.2), mat=fur_d, tag="fur")
    h = b.part("head", B["head"])
    h.add("neck", (-4.2, -3.8, -6.0, 4.2, 3.6, 0.0), mat=fur, tag="fur")
    h.add("skull", (-3.6, -3.2, 0.0, 3.6, 3.4, 5.4), mat=fur, tag="fur")
    h.add("snout", (-2.3, -3.0, 5.4, 2.3, 1.4, 9.4), mat=fur_d, tag="fur")
    h.add("nose", (-1.2, -1.2, 9.4, 1.2, 0.8, 10.6), mat=pink, tag="skin")
    h.add("ear_l", (2.6, 2.6, 0.4, 6.4, 7.0, 1.3), mat=pink, tag="skin", rot=("z", -22.5, (3.0, 3.0, 0.8)))
    h.add("ear_r", (-6.0, 2.6, 0.4, -2.6, 5.6, 1.3), mat=pink, tag="skin", rot=("z", 22.5, (-3.0, 3.0, 0.8)))
    h.add("tooth_l", (0.1, -5.4, 8.0, 1.1, -2.8, 8.9), mat=tooth, tag="trim")
    h.add("tooth_r", (-1.1, -5.0, 8.0, -0.1, -2.8, 8.9), mat=tooth, tag="trim")
    h.add("jaw", (-1.9, -4.0, 2.0, 1.9, -3.0, 7.6), mat=belly, tag="belly")
    g = b.part("glow", B["head"], bright=True)
    both(g, "eye", (2.5, 0.7, 2.8, 3.85, 2.3, 4.4), mat=eye, tag="light")
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "leg", (-1.3, -4.4, -1.3, 1.5, 1.2, 1.5), side, mat=fur_d, tag="fur")
        add(a, "paw", (-1.5, -6.5, -1.0, 1.7, -4.4, 3.4), side, mat=pink, tag="skin")
        leg = b.part("leg_" + n, B["leg_" + n])
        add(leg, "thigh", (-1.2, -4.0, -3.6, 2.2, 3.4, 3.2), side, mat=fur, tag="fur")
        add(leg, "hock", (-1.0, -6.4, -3.8, 1.6, -3.4, -1.2), side, mat=fur_d, tag="fur")
        add(leg, "foot", (-1.3, -8.0, -3.4, 1.9, -6.2, 4.4), side, mat=pink, tag="skin")
    q = b.part("tail1", B["tail1"])
    q.add("tail", (-1.4, -1.4, -11.4, 1.4, 1.4, 1.0), mat=pink, tag="tail")
    q = b.part("tail2", B["tail2"])
    q.add("tail", (-1.0, -1.0, -11.0, 1.0, 1.0, 0.6), mat=pink, tag="tail")
    q.add("tip", (-0.6, -0.6, -17.0, 0.6, 0.6, -11.0), mat=pink, tag="tail")
    bands(b, fur_d, ("tail",), period=3.0, width=1.0, axis="z")
    worn(b, fur_d, ("fur",), 13, reach=4.0, share=0.5)

    @b.paint
    def _coat(P):
        # the bristles stand: the top row of the ridge is broken, and the fur's upper faces carry its dark stripe
        if P.tag == "bristle" and sides(P):
            P.light[0, ::2] -= 0.2
        if P.tag == "fur" and P.face.dir == "up":
            P.set(np.abs(P.x) < 1.6, fur_d)
    lit(b)
    b.point("head", B["head"], (0, 0, 4))
    b.point("mouth", B["head"], (0, -3, 9))
    return b


# ================================================================================================ the Chainlasher
def chainlasher():
    """The jailers kept hounds; this one walks upright. Long in the leg and bent at the waist, a hood cropped to
    two ears, an iron muzzle strapped over the face. The left arm is wound thick with chain from wrist to elbow,
    a loop of it hanging from the fist; the right fist holds the hook it is all for."""
    b = Boss("mob_f1_chainlasher")
    b.size, b.scale_ref = 1.08, 1.0
    hide, hide_d, rag, rag_d, skin, iron, iron_d, iron_l, rust, void = ramps(
        b, "#4c392c", "#2f231c", "#8f8a7b", RAG_D, "#b3aa96", IRON, IRON_D, "#9aa0aa", RUST, VOID)
    B = bones(b, hip=27, chest=8, neck=18, hunch=15, shoulder=8.4, arm_y=14, leg_x=3.3, head_z=1.6,
              head_back=0.55, arm_rest=(18, 0, 3))
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("hips", (-4.4, -1.0, -2.8, 4.4, 5.0, 2.8), mat=rag_d, tag="cloth")
    p.add("belt", (-4.9, 3.2, -3.3, 4.9, 5.2, 3.3), mat=hide_d, tag="trim")
    p.add("buckle", (-1.2, 2.8, 3.3, 1.2, 5.6, 4.0), mat=iron, tag="trim")
    both(p, "skirt", (3.0, -8.0, -3.1, 4.9, 3.4, 3.1), mat=hide, tag="hide")
    p.add("skirt_back", (-3.4, -10.0, -3.5, 3.4, 3.4, -2.6), mat=hide, tag="hide")
    t = b.part("torso", B["chest"])
    t.add("jerkin", (-4.8, 0.0, -2.9, 4.8, 10.0, 3.1), mat=hide, tag="hide")
    t.add("yoke", (-6.0, 9.0, -3.3, 6.0, 16.0, 3.6), mat=hide_d, tag="hide")
    t.add("neck", (-2.2, 16.0, -2.0, 2.2, 18.6, 2.4), mat=skin, tag="skin")
    t.add("sling", (-1.1, -1.0, 3.1, 1.1, 17.0, 4.0), mat=iron_d, tag="links", rot=("z", 22.5, (0, 8.0, 3.5)))
    t.add("sling_back", (-1.1, -1.0, -3.8, 1.1, 17.0, -2.9), mat=iron_d, tag="links",
          rot=("z", -22.5, (0, 8.0, -3.4)))
    h = b.part("head", B["head"])
    h.add("hood", (-3.8, 0.0, -4.0, 3.8, 8.4, 3.4), mat=hide_d, tag="hide")
    h.add("hood_back", (-3.0, 1.0, -5.2, 3.0, 7.0, -4.0), mat=hide_d, tag="hide")
    both(h, "ear", (1.6, 8.4, -2.8, 3.8, 10.2, -0.4), mat=hide_d, tag="ear")
    both(h, "ear_tip", (2.4, 10.2, -2.4, 3.8, 11.8, -1.0), mat=hide_d, tag="ear")
    h.add("face", (-2.6, 3.6, 3.3, 2.6, 6.4, 3.7), mat=skin, tag="skin")
    h.add("eyes", (-2.4, 4.4, 3.6, 2.4, 5.4, 3.9), mat=void, tag="ink")
    h.add("muzzle", (-2.5, 0.0, 3.4, 2.5, 3.6, 7.6), mat=iron, tag="muzzle")
    h.add("muzzle_tip", (-1.9, 0.4, 7.6, 1.9, 3.0, 8.6), mat=iron_d, tag="muzzle")
    h.add("strap", (-4.1, 1.4, -4.3, 4.1, 2.6, 3.6), mat=iron_d, tag="trim")
    h.add("strap_top", (-0.7, 2.6, -4.3, 0.7, 8.7, 3.7), mat=iron_d, tag="trim")
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "upper", (-1.6, -10.0, -1.6, 1.6, 1.2, 1.6), side, mat=hide, tag="hide")
        add(a, "fore", (-1.4, -19.4, -1.4, 1.4, -10.0, 1.4), side, mat=skin, tag="skin")
        add(a, "fist", (-1.8, -23.0, -1.8, 1.8, -19.4, 2.0), side, mat=hide_d, tag="hide")
        leg = b.part("leg_" + n, B["leg_" + n])
        add(leg, "thigh", (-1.9, -12.6, -1.9, 1.9, 0.6, 1.9), side, mat=rag, tag="cloth")
        add(leg, "boot", (-2.1, -24.0, -2.1, 2.1, -12.6, 2.3), side, mat=hide_d, tag="hide")
        add(leg, "cuff", (-2.5, -14.2, -2.5, 2.5, -12.2, 2.7), side, mat=hide, tag="hide")
        add(leg, "foot", (-2.1, -26.0, -2.1, 2.1, -23.8, 4.6), side, mat=hide_d, tag="hide")
    a = b.get("arm_l")
    a.add("pauldron", (-2.2, -2.0, -2.5, 3.4, 2.8, 2.5), mat=iron, tag="plate")
    for i, y in enumerate((-19.0, -16.6, -14.2, -11.8)):
        a.add("coil%d" % i, (-3.2, y, -3.2, 3.2, y + 2.2, 3.2), mat=iron if i % 2 == 0 else iron_d, tag="coil")
    a.add("loop_in", (-2.9, -33.0, -0.7, -1.5, -22.0, 0.7), mat=iron_d, tag="chain")
    a.add("loop_out", (1.5, -33.0, -0.7, 2.9, -22.0, 0.7), mat=iron_d, tag="chain")
    a.add("loop_low", (-2.9, -34.4, -0.7, 2.9, -33.0, 0.7), mat=iron, tag="chain")
    a = b.get("arm_r")
    a.add("bracer", (-2.0, -18.6, -1.9, 1.9, -13.0, 1.9), mat=hide_d, tag="hide")
    # the hook, a part of its own (hidden while it flies): a shank forward out of the fist, bent down and back
    hk = b.part("hook", B["arm_r"])
    hk.add("grip", (-0.9, -22.2, -3.0, 0.9, -20.4, 3.0), mat=hide, tag="trim")
    hk.add("shank", (-0.9, -22.2, 3.0, 0.9, -20.4, 13.0), mat=iron_l, tag="hook")
    hk.add("bend", (-0.9, -30.0, 11.4, 0.9, -20.4, 13.2), mat=iron_l, tag="hook")
    hk.add("return", (-0.9, -31.6, 5.6, 0.9, -29.8, 13.2), mat=iron_l, tag="hook")
    hk.add("point", (-0.8, -30.0, 5.6, 0.8, -26.4, 7.2), mat=iron_l, tag="hook")
    hk.add("barb", (-0.7, -27.2, 7.2, 0.7, -26.0, 8.6), mat=iron_l, tag="hook")
    hk.add("ring", (-1.4, -22.8, -4.6, 1.4, -19.8, -3.0), mat=iron_d, tag="trim")
    chain(hk, "tail", (0.0, -21.6, -4.2), 4, link=3.4, wide=1.3, thin=0.6, mat=iron_d)
    bands(b, iron, ("links",), period=3.0, width=1.6, axis="y")
    bands(b, void, ("muzzle",), period=2.0, width=1.0, axis="x", faces=("south", "up", "down"))
    bands(b, void, ("muzzle",), period=2.0, width=1.0, axis="z", faces=("east", "west"))
    worn(b, rust, ("plate",), 11, reach=2.0, share=0.4)
    worn(b, rag_d, ("cloth",), 5, reach=4.0, share=0.5)
    hems(b, ("cloth", "hide"), amount=0.12)
    b.point("hand_r", B["arm_r"], (0, -21.3, 0))
    b.point("hook", B["arm_r"], (0, -28, 6.4))
    b.point("hand_l", B["arm_l"], (0, -21.3, 0))
    b.point("head", B["head"], (0, 4, 0))
    return b


# ================================================================================================ the Turnkey
def turnkey():
    """The man who locks the doors. All belly and shoulder under a leather apron that hangs to his shins, a sack
    hood with two holes and an iron band, forearms like hams, and a cudgel banded in iron. His ring of keys hangs
    in front of his left hip and swings as he walks: the one bright thing on him."""
    b = Boss("mob_f1_turnkey")
    b.size, b.scale_ref = 1.1, 1.0
    apron, apron_d, shirt, shirt_d, skin, skin_d, iron, iron_d, rust, wood, brass, hood, void = ramps(
        b, LEATHER, LEATHER_D, "#8f8876", "#5b564c", "#b09a84", "#856f5d", IRON, IRON_D, RUST, "#5c4129", BRASS_L,
        "#40332b", VOID)
    B = bones(b, hip=22, chest=9, neck=17, hunch=7, shoulder=11.6, arm_y=13, leg_x=4.6, head_z=1.4, head_back=0.8)
    B["sack"] = b.bone("sack", B["hips"], (5.6, 3.4, 9.2))
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("hips", (-7.4, -3.0, -5.0, 7.4, 6.0, 5.4), mat=shirt_d, tag="cloth")
    p.add("belt", (-8.0, 3.0, -5.5, 8.0, 5.6, 6.0), mat=apron_d, tag="trim")
    p.add("apron", (-6.4, -16.0, 5.4, 6.4, 3.6, 7.4), mat=apron, tag="apron")
    p.add("apron_fold", (-6.4, -16.0, 7.4, -4.6, -10.0, 7.9), mat=apron_d, tag="apron")
    p.add("tails", (-6.6, -9.0, -5.6, 6.6, 3.0, -4.8), mat=shirt_d, tag="cloth")
    t = b.part("torso", B["chest"])
    t.add("belly", (-9.0, -2.0, -5.2, 9.0, 9.0, 8.8), mat=shirt, tag="cloth")
    t.add("chest", (-9.4, 8.0, -5.0, 9.4, 16.0, 5.8), mat=shirt, tag="cloth")
    t.add("bib", (-5.4, -2.0, 8.8, 5.4, 9.6, 9.6), mat=apron, tag="apron")
    t.add("bib_top", (-4.6, 9.0, 5.8, 4.6, 14.0, 6.8), mat=apron, tag="apron")
    t.add("bib_slope", (-4.6, 8.6, 6.6, 4.6, 10.0, 9.2), mat=apron, tag="apron")
    both(t, "strap", (2.8, 13.6, -5.4, 4.6, 16.6, 6.6), mat=apron_d, tag="trim")
    t.add("mantle", (-6.4, 15.4, -5.4, 6.4, 18.0, 5.6), mat=hood, tag="hood")
    h = b.part("head", B["head"])
    h.add("hood", (-4.5, -0.6, -4.5, 4.5, 8.2, 4.3), mat=hood, tag="hood")
    h.add("hood_top", (-3.9, 8.2, -3.9, 3.9, 9.4, 3.7), mat=hood, tag="hood")
    h.add("band", (-4.8, 6.6, -4.8, 4.8, 8.0, 4.6), mat=iron, tag="band")
    both(h, "eye", (0.9, 3.4, 4.25, 3.1, 5.2, 4.5), mat=void, tag="ink")
    h.add("seam", (-0.4, -0.4, 4.3, 0.4, 5.6, 4.6), mat=apron_d, tag="trim")
    h.add("knot", (-1.4, 9.4, -1.4, 1.4, 11.4, 1.2), mat=hood, tag="hood")
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "sleeve", (-2.8, -8.6, -2.9, 3.0, 2.0, 2.9), side, mat=shirt, tag="cloth")
        add(a, "roll", (-3.2, -10.4, -3.3, 3.4, -8.0, 3.3), side, mat=shirt_d, tag="trim")
        add(a, "fore", (-2.6, -18.0, -2.7, 2.8, -10.2, 2.7), side, mat=skin, tag="skin")
        add(a, "band", (-3.0, -17.4, -3.1, 3.2, -14.8, 3.1), side, mat=apron_d, tag="trim")
        add(a, "fist", (-3.0, -23.0, -3.1, 3.2, -18.0, 3.3), side, mat=skin_d, tag="skin")
        leg = b.part("leg_" + n, B["leg_" + n])
        add(leg, "thigh", (-3.2, -10.6, -3.1, 3.2, 0.6, 3.2), side, mat=shirt_d, tag="cloth")
        add(leg, "boot", (-3.5, -21.0, -3.4, 3.5, -10.0, 3.5), side, mat=apron_d, tag="boot")
        add(leg, "boot_top", (-3.9, -11.6, -3.8, 3.9, -9.6, 3.9), side, mat=apron, tag="boot")
        add(leg, "foot", (-3.5, -21.0, 3.5, 3.5, -18.2, 6.4), side, mat=apron_d, tag="boot")
    c = b.get("arm_r")
    c.add("haft", (-1.1, -21.6, -6.0, 1.1, -19.4, 7.0), mat=wood, tag="wood")
    c.add("club", (-2.3, -22.8, 7.0, 2.3, -18.2, 21.0), mat=wood, tag="wood")
    c.add("club_band_a", (-2.7, -23.2, 9.6, 2.7, -17.8, 11.4), mat=iron, tag="plate")
    c.add("club_band_b", (-2.7, -23.2, 16.4, 2.7, -17.8, 18.2), mat=iron, tag="plate")
    c.add("club_cap", (-1.9, -22.4, 21.0, 1.9, -18.6, 22.4), mat=iron_d, tag="plate")
    c.add("pommel", (-1.5, -22.0, -7.4, 1.5, -19.0, -6.0), mat=iron_d, tag="plate")
    k = b.part("keys", B["sack"])
    k.add("loop", (-0.9, -1.0, -1.0, 0.9, 2.4, 0.6), mat=apron_d, tag="trim")
    k.add("ring_top", (-4.6, -2.4, -0.7, 4.6, -1.0, 0.7), mat=iron, tag="ring")
    k.add("ring_low", (-4.6, -10.2, -0.7, 4.6, -8.8, 0.7), mat=iron, tag="ring")
    both(k, "ring_side", (3.2, -10.2, -0.7, 4.6, -1.0, 0.7), mat=iron, tag="ring")
    key(k, "key_a", -2.6, -9.6, 8.0, mat=brass, bit=-1)
    key(k, "key_b", 0.3, -9.6, 11.0, mat=brass)
    key(k, "key_c", 3.2, -9.6, 7.0, mat=brass)
    worn(b, apron_d, ("apron",), 7, reach=7.0, share=0.75)
    worn(b, shirt_d, ("cloth",), 5, reach=3.0, share=0.4)
    worn(b, rust, ("plate", "ring"), 11, reach=2.0, share=0.35)
    hems(b, ("cloth", "apron", "hood"), amount=0.12)

    @b.paint
    def _grain(P):
        # the cudgel's grain runs along it; the apron carries one old dark stain below the bib
        if P.tag == "wood" and P.face.dir not in ("north", "south"):
            P.light[np.mod(np.floor(P.x + P.y), 3) == 0] -= 0.08
        if P.tag == "apron" and P.face.dir == "south":
            d = ((P.x + 1.5) / 3.6) ** 2 + ((P.y - 26.0) / 5.0) ** 2
            P.set(d < 1.0, apron_d)
    b.point("hand_r", B["arm_r"], (0, -20.5, 0))
    b.point("weapon", B["arm_r"], (0, -20.5, 21))
    b.point("hand_l", B["arm_l"], (0, -20.5, 0))
    b.point("head", B["head"], (0, 4, 0))
    return b


# ================================================================================================ the Wailer
def wailer():
    """One of the Nameless, what is left when even the name is gone: a thin grey thing in its shroud, a hand's
    width over the floor. They bound its mouth, so it holds its own ears: elbows wide, hands clapped to the head,
    the head thrown back. The scream is still in there; it shows as light in the eye pits and between the
    stitches."""
    b = Boss("mob_f1_wailer")
    b.size, b.scale_ref = 1.05, 1.0
    shroud, shroud_d, flesh, flesh_d, gag, bone, void, pale, white = ramps(
        b, "#5f5f5d", "#414140", "#bdbbae", "#8d8b80", "#b3a88c", BONE, VOID, "#cfe0cf", "#f4fbf0")
    B = bones(b, hip=34, chest=7, neck=16, hunch=10, shoulder=6.2, arm_y=13, legs=False, tails=2, head_z=1.0,
              head_back=2.6)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("waist", (-4.2, -4.0, -2.6, 4.2, 8.0, 2.8), mat=shroud, tag="cloth")
    p.add("rope", (-4.7, 4.6, -3.1, 4.7, 6.0, 3.3), mat=shroud_d, tag="trim")
    p.add("rope_end", (-3.4, -1.0, 2.8, -2.2, 4.6, 3.5), mat=shroud_d, tag="trim")
    t = b.part("torso", B["chest"])
    t.add("chest", (-4.8, 0.0, -2.8, 4.8, 13.0, 3.0), mat=shroud, tag="cloth")
    t.add("shoulders", (-6.4, 11.4, -2.9, 6.4, 14.4, 3.1), mat=shroud, tag="cloth")
    t.add("neck", (-1.6, 14.6, -1.4, 1.6, 17.0, 1.8), mat=flesh_d, tag="skin")
    t.add("rent", (-2.3, 2.6, 2.95, 2.3, 10.6, 3.2), mat=void, tag="ink")
    for i, y in enumerate((3.4, 5.8, 8.2)):
        t.add("rib%d" % i, (-2.3, y, 3.1, 2.3, y + 1.0, 3.5), mat=bone, tag="bone")
    t.add("breastbone", (-0.5, 3.0, 3.2, 0.5, 10.6, 3.6), mat=bone, tag="bone")
    h = b.part("head", B["head"])
    h.add("skull", (-3.3, 0.0, -3.5, 3.3, 8.0, 3.3), mat=flesh, tag="skin")
    both(h, "socket", (0.6, 3.5, 3.2, 2.8, 6.6, 3.5), mat=void, tag="ink")
    both(h, "cheek", (2.3, 1.6, 2.9, 3.4, 4.2, 3.4), mat=flesh_d, tag="skin")
    h.add("gag", (-3.6, 0.2, -3.8, 3.6, 3.3, 3.7), mat=gag, tag="gag")
    h.add("jaw", (-2.4, -2.2, -1.0, 2.4, 0.2, 3.2), mat=flesh_d, tag="skin")
    h.add("knot", (-1.2, 0.2, -5.0, 1.2, 3.6, -3.8), mat=gag, tag="gag")
    h.add("knot_end_a", (-1.7, -6.0, -4.7, -0.5, 0.6, -4.1), mat=gag, tag="gagend")
    h.add("knot_end_b", (0.5, -8.4, -4.7, 1.7, 0.6, -4.1), mat=gag, tag="gagend")
    h.add("cowl", (-3.9, 4.6, -4.2, 3.9, 9.0, 0.6), mat=shroud_d, tag="cloth")
    h.add("cowl_fall", (-4.3, -3.0, -4.6, 4.3, 5.0, -3.3), mat=shroud_d, tag="cloth")
    g = b.part("glow", B["head"], bright=True)
    both(g, "eye", (1.2, 4.2, 3.5, 2.2, 5.4, 3.65), mat=pale, tag="light")
    both(g, "eye_in", (1.45, 4.5, 3.6, 1.95, 5.1, 3.8), mat=white, tag="light")
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        ex, ey = 5.66, -5.66                                   # the elbow, out and down from the shoulder
        add(a, "upper", (-1.2, -8.0, -1.2, 1.2, 0.8, 1.2), side, mat=shroud, tag="cloth",
            rot=("z", 45, (0, 0, 0)))
        add(a, "fore", (ex - 1.0, ey - 0.6, -1.0, ex + 1.0, ey + 12.4, 1.0), side, mat=flesh, tag="skin",
            rot=("z", 22.5, (ex, ey, 0)))
        add(a, "hand", (ex - 3.6, ey + 10.6, -1.7, ex + 0.9, ey + 15.0, 1.9), side, mat=flesh_d, tag="skin",
            rot=("z", 22.5, (ex, ey, 0)))
        # the shroud hangs from the raised arm like a curtain, longest under the elbow
        add(a, "drape_a", (0.4, -9.0, -1.0, 2.6, -1.0, 0.4), side, mat=shroud, tag="drape")
        add(a, "drape_b", (2.6, -15.0, -1.2, 4.8, -3.0, 0.4), side, mat=shroud, tag="drape")
        add(a, "drape_c", (4.8, -11.0, -1.0, 7.4, -5.0, 0.6), side, mat=shroud_d, tag="drape")
        add(a, "drape_d", (3.4, -19.0, -1.0, 4.6, -15.0, 0.2), side, mat=shroud_d, tag="drape")
    q = b.part("tail1", B["tail1"])
    q.add("fall", (-4.7, -11.0, -3.1, 4.7, 3.0, 3.3), mat=shroud, tag="cloth")
    q = b.part("tail2", B["tail2"])
    q.add("fall", (-4.0, -7.0, -2.6, 4.0, 2.0, 2.8), mat=shroud, tag="cloth")
    for i, (x, w, ln, z) in enumerate(((-4.0, 2.2, 4.0, 1.6), (-1.8, 2.0, 9.0, 1.6), (0.2, 1.8, 13.0, 1.4),
                                       (2.0, 2.0, 6.0, 1.6), (-3.6, 2.4, 7.0, -2.6), (-1.2, 2.2, 11.0, -2.4),
                                       (1.0, 2.6, 5.0, -2.6))):
        q.add("tatter%d" % i, (x, -7.0 - ln, z, x + w, -7.0, z + 1.2), mat=shroud if i % 2 else shroud_d,
              tag="tatter")
    worn(b, shroud_d, ("tatter", "drape"), 5, reach=5.0, share=0.7)
    worn(b, shroud_d, ("gagend",), 7, reach=3.0, share=0.7)
    lit(b)

    @b.paint
    def _shroud(P):
        # the shroud falls in long folds; the gag's stitches stand dark across the mouth
        if P.tag in ("cloth", "tatter") and sides(P) and P.bone in ("tail1", "tail2", "hips", "chest"):
            along = P.x if P.face.dir in ("north", "south") else P.z
            P.light[np.mod(np.floor(along), 4) == 1] -= 0.1
        if P.tag == "gag" and sides(P):
            h_, w_ = P.ramp.shape
            P.light[0, :] += 0.08
            P.light[-1, :] -= 0.08
    b.point("hand_r", B["arm_r"], (-1, 8, 0))
    b.point("hand_l", B["arm_l"], (1, 8, 0))
    b.point("head", B["head"], (0, 4, 0))
    b.point("mouth", B["head"], (0, 2, 4))
    return b


# ================================================================================================ the Head Turnkey
def head_turnkey():
    """The Warden of a room: the oldest of the turnkeys, half again a man. A black coat to the ankles, hung with
    every key he ever turned, row over row, and more on the hem; a wide hat with a key through its band, a grey
    beard, a padlock on a chain where another man wears a heart. A great key in the right fist for a mace, and in
    the left a crook with a cage lantern: the only light he lets anyone have."""
    b = Boss("mob_f1_head_turnkey")
    b.size, b.scale_ref = 1.36, 1.5
    coat, coat_d, brass, brass_l, iron, iron_d, iron_l, rust, skin, beard, hide, wood, tallow, flame, void = ramps(
        b, "#3f3c44", "#26242a", BRASS, BRASS_L, IRON, IRON_D, IRON_L, RUST, SKIN, "#b7b1a0", LEATHER_D, "#4e3725",
        TALLOW, FLAME, VOID)
    B = bones(b, hip=27, chest=10, neck=20, hunch=5, shoulder=12.6, arm_y=16, leg_x=4.4, head_z=1.0)
    B["tabard"] = b.bone("tabard", B["hips"], (0, 1.0, 6.0))
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("waist", (-8.0, -3.0, -5.4, 8.0, 8.0, 5.6), mat=coat, tag="coat")
    p.add("belt", (-8.5, 3.6, -5.9, 8.5, 6.6, 6.1), mat=hide, tag="trim")
    p.add("buckle", (-2.0, 3.0, 6.1, 2.0, 7.2, 7.0), mat=brass_l, tag="brass")
    p.add("skirt_back", (-8.2, -22.0, -6.2, 8.2, -2.0, -4.6), mat=coat, tag="keycoat")
    both(p, "skirt_side", (6.6, -22.0, -4.6, 8.2, -2.0, 5.4), mat=coat_d, tag="coat")
    for i, (x, ln) in enumerate(((-6.6, 4.4), (-2.8, 6.0), (1.4, 4.0), (5.0, 5.4))):
        key(p, "hem_key%d" % i, x, -21.6, ln, mat=brass, z=(-6.0, -5.0))
    tb = b.part("tabard", B["tabard"])
    both(tb, "skirt", (0.7, -23.0, -0.6, 8.2, 2.0, 0.9), mat=coat, tag="keycoat")
    for i, (x, ln) in enumerate(((-6.4, 5.6), (-3.0, 4.2), (2.6, 6.4), (6.0, 4.6))):
        key(tb, "hem_key%d" % i, x, -22.6, ln, mat=brass, z=(-0.4, 0.7), bit=-1 if x < 0 else 1)
    t = b.part("torso", B["chest"])
    t.add("coat", (-9.6, -2.0, -5.6, 9.6, 17.0, 6.0), mat=coat, tag="keycoat")
    t.add("collar_back", (-6.4, 16.0, -5.2, 6.4, 21.0, -2.6), mat=coat_d, tag="coat")
    both(t, "collar_side", (4.6, 16.0, -2.6, 6.4, 20.0, 5.0), mat=coat_d, tag="coat")
    both(t, "epaulette", (8.4, 16.0, -4.8, 13.6, 18.0, 4.8), mat=hide, tag="trim")
    both(t, "epaulette_rim", (12.6, 14.6, -4.8, 13.8, 16.0, 4.8), mat=brass_l, tag="brass")
    t.add("lock_chain", (-5.0, 12.0, 6.0, 5.0, 13.2, 6.7), mat=iron_l, tag="links")
    t.add("lock", (-2.4, 5.6, 6.0, 2.4, 10.2, 7.6), mat=iron, tag="plate")
    t.add("lock_bow_l", (1.2, 10.2, 6.3, 2.2, 12.4, 7.3), mat=iron_l, tag="trim")
    t.add("lock_bow_r", (-2.2, 10.2, 6.3, -1.2, 12.4, 7.3), mat=iron_l, tag="trim")
    t.add("lock_hole", (-0.5, 6.6, 7.6, 0.5, 8.8, 7.8), mat=void, tag="ink")
    h = b.part("head", B["head"])
    h.add("face", (-4.2, 0.0, -4.2, 4.2, 8.4, 4.2), mat=skin, tag="skin")
    h.add("eyes", (-3.6, 4.8, 4.1, 3.6, 6.2, 4.4), mat=void, tag="ink")
    h.add("nose", (-0.9, 2.6, 4.2, 0.9, 5.6, 5.6), mat=skin, tag="skin")
    h.add("beard", (-4.4, -3.6, 1.6, 4.4, 2.8, 5.0), mat=beard, tag="beard")
    h.add("beard_low", (-2.6, -7.6, 2.6, 2.6, -3.6, 4.8), mat=beard, tag="beard")
    h.add("hair", (-4.5, 1.0, -4.6, 4.5, 8.0, -2.0), mat=beard, tag="beard")
    h.add("brim", (-7.6, 7.6, -7.6, 7.6, 8.8, 7.6), mat=coat_d, tag="coat")
    h.add("crown", (-4.9, 8.8, -4.9, 4.9, 14.6, 4.9), mat=coat, tag="coat")
    h.add("band", (-5.2, 8.8, -5.2, 5.2, 10.4, 5.2), mat=brass, tag="brass")
    h.add("hat_key", (5.2, 8.4, -0.6, 6.2, 17.4, 0.6), mat=brass_l, tag="brass")
    h.add("hat_key_bow", (4.4, 17.0, -1.6, 7.0, 20.0, 1.6), mat=brass_l, tag="brass")
    h.add("hat_key_bit", (6.2, 9.4, -0.6, 7.8, 11.6, 0.6), mat=brass_l, tag="brass")
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "sleeve", (-3.2, -13.0, -3.3, 3.5, 2.0, 3.3), side, mat=coat, tag="coat")
        add(a, "cuff", (-3.7, -15.4, -3.8, 4.0, -11.6, 3.8), side, mat=coat_d, tag="coat")
        add(a, "cuff_band", (-3.9, -13.0, -4.0, 4.2, -11.8, 4.0), side, mat=brass, tag="brass")
        add(a, "wrist", (-2.4, -20.0, -2.5, 2.7, -15.4, 2.5), side, mat=hide, tag="trim")
        add(a, "fist", (-3.0, -25.0, -3.0, 3.3, -20.0, 3.3), side, mat=hide, tag="trim")
        leg = b.part("leg_" + n, B["leg_" + n])
        add(leg, "thigh", (-3.0, -14.0, -3.0, 3.0, 0.6, 3.2), side, mat=coat_d, tag="coat")
        add(leg, "boot", (-3.4, -26.0, -3.4, 3.4, -13.0, 3.6), side, mat=hide, tag="boot")
        add(leg, "foot", (-3.4, -26.0, 3.6, 3.4, -22.8, 6.8), side, mat=hide, tag="boot")
        add(leg, "boot_buckle", (-1.4, -17.0, 3.6, 1.4, -15.0, 4.3), side, mat=brass, tag="brass")
    k = b.get("arm_r")                                  # the great key, along +Z through the fist
    k.add("key_bow_top", (-1.0, -18.4, -13.0, 1.0, -16.6, -3.0), mat=brass_l, tag="greatkey")
    k.add("key_bow_low", (-1.0, -28.4, -13.0, 1.0, -26.6, -3.0), mat=brass_l, tag="greatkey")
    k.add("key_bow_back", (-1.0, -28.4, -13.0, 1.0, -16.6, -11.2), mat=brass_l, tag="greatkey")
    k.add("key_bow_front", (-1.0, -28.4, -4.8, 1.0, -16.6, -3.0), mat=brass_l, tag="greatkey")
    k.add("key_shaft", (-1.2, -23.7, -3.0, 1.2, -21.3, 24.0), mat=brass, tag="greatkey")
    k.add("key_collar", (-1.9, -24.4, 12.0, 1.9, -20.6, 14.0), mat=brass_l, tag="greatkey")
    k.add("key_bit_a", (-1.0, -31.0, 16.6, 1.0, -23.7, 19.0), mat=brass_l, tag="greatkey")
    k.add("key_bit_b", (-1.0, -28.6, 19.0, 1.0, -23.7, 21.0), mat=brass_l, tag="greatkey")
    k.add("key_bit_c", (-1.0, -31.6, 21.0, 1.0, -23.7, 24.0), mat=brass_l, tag="greatkey")
    k.add("key_end", (-1.6, -24.1, 24.0, 1.6, -20.9, 25.8), mat=brass_l, tag="greatkey")
    s = b.get("arm_l")                                  # the crook and its lantern's cage
    L = 9.0                                             # the lantern hangs this high over the shoulder
    s.add("staff", (-0.9, -26.6, -0.4, 0.9, L + 9.0, 1.4), mat=wood, tag="wood")
    s.add("staff_shoe", (-1.2, -27.8, -0.7, 1.2, -25.6, 1.7), mat=iron_d, tag="plate")
    s.add("crook", (-0.9, L + 8.0, 1.4, 0.9, L + 9.8, 10.0), mat=iron_d, tag="plate")
    s.add("crook_end", (-0.9, L + 6.4, 8.4, 0.9, L + 8.0, 10.0), mat=iron_d, tag="plate")
    s.add("lamp_ring", (-0.6, L + 3.8, 8.6, 0.6, L + 6.4, 9.8), mat=iron_l, tag="trim")
    s.add("lamp_cap", (-3.4, L + 2.4, 5.8, 3.4, L + 3.8, 12.6), mat=iron_d, tag="plate")
    s.add("lamp_base", (-3.4, L - 6.6, 5.8, 3.4, L - 5.2, 12.6), mat=iron_d, tag="plate")
    for i, (x, z) in enumerate(((-3.2, 6.0), (2.4, 6.0), (-3.2, 11.6), (2.4, 11.6))):
        s.add("lamp_bar%d" % i, (x, L - 5.2, z, x + 0.8, L + 2.4, z + 0.8), mat=iron, tag="plate")
    g = b.part("glow", B["arm_l"], bright=True)
    g.add("tallow", (-1.6, L - 5.2, 7.6, 1.6, L - 2.6, 10.8), mat=flame, tag="light")
    g.add("flame", (-1.2, L - 2.6, 8.0, 1.2, L + 0.6, 10.4), mat=tallow, tag="light")
    g.add("flame_tip", (-0.6, L + 0.6, 8.6, 0.6, L + 1.8, 9.8), mat=tallow, tag="light")
    g.add("flame_core", (-0.6, L - 2.4, 8.6, 0.6, L - 0.4, 9.8), mat=flame, tag="light", inflate=0.05)
    bands(b, iron_d, ("links",), period=2.0, width=1.0, axis="x")
    worn(b, rust, ("plate",), 11, reach=2.0, share=0.3)
    hems(b, ("coat", "keycoat"), amount=0.12)
    lit(b)

    @b.paint
    def _keys(P):
        # the coat of keys: every third column a key on its nail, row over row, bow up and bit down
        if P.tag != "keycoat" or P.face.dir not in ("south", "north"):
            return
        col = np.mod(np.floor(P.x + 40.0), 5.0)
        row = np.mod(np.floor(P.y + np.mod(np.floor((P.x + 40.0) / 5.0), 2.0) * 5.0), 10.0)
        bow = (col <= 1.0) & (row >= 5.0) & (row <= 6.0)
        shaft = (col == 0.0) & (row >= 1.0) & (row <= 4.0)
        bit = (col == 1.0) & (row == 1.0)
        nail = (col == 0.0) & (row == 7.0)
        P.set(bow | shaft | bit, brass)
        P.set(nail, coat_d)
        h_, w_ = P.ramp.shape
        edge_ = np.zeros((h_, w_), dtype=bool)
        edge_[:, :1] = True
        edge_[:, -1:] = True
        P.set(edge_, coat)
    b.point("hand_r", B["arm_r"], (0, -22.5, 0))
    b.point("weapon", B["arm_r"], (0, -27, 21))
    b.point("hand_l", B["arm_l"], (0, -22.5, 0))
    b.point("lantern", B["arm_l"], (0, 7, 9.2))
    b.point("head", B["head"], (0, 4, 0))
    return b


# ================================================================================================ the Sentinel
def sentinel():
    """The prison's last door, walking. A jailer of riveted iron four blocks high: the chest is a cell door in its
    frame, strap hinges and a barred window with tallow light behind it; the shoulders are the barrels of door
    hinges; the helm is a padlock, shackle and all, and looks out of its keyhole. Manacles for cuffs, their chains
    broken; ankle irons; a skirt of chains and open shackles; and for a maul a brass key as long as a man.

    The door is a part on a bone of its own (``door``, the hinge line on the body's left): yaw 0 is shut, about
    +110 wide open. Behind it the cell is black, and when the director hides ``heart`` it is empty."""
    b = Boss("mob_f1_sentinel")
    b.size, b.scale_ref = 1.22, 1.85
    iron, iron_d, iron_l, rust, void, brass, brass_l, tallow, flame = ramps(
        b, IRON, IRON_D, IRON_L, RUST, VOID, BRASS, BRASS_L, TALLOW, FLAME, noise_=0.012)

    hips = b.bone("hips", None, (0, 40, 0))
    chest = b.bone("chest", hips, (0, 9, 0), rest=(-4, 0, 0))
    head = b.bone("head", chest, (0, 30, 1), rest=(4, 0, 0))
    door = b.bone("door", chest, (13, 1, 12.4))
    tabard = b.bone("tabard", hips, (0, -2, 9.8))

    p = b.part("pelvis", hips, shadow=True)
    p.add("waist", (-12, -6, -8, 12, 8, 8), mat=iron_d, tag="plate")
    p.add("belt", (-13.5, 1.5, -9.5, 13.5, 7.5, 9.8), mat=iron, tag="belt")
    p.add("belt_lock", (-3.5, 0.5, 9.8, 3.5, 8.5, 11.4), mat=iron_l, tag="trim")
    p.add("belt_hole", (-0.7, 2.4, 11.4, 0.7, 6.0, 11.6), mat=void, tag="ink")
    both(p, "tasset", (8.5, -13, -8.4, 15, 3, 8.4), mat=iron, tag="plate")
    p.add("fauld_back", (-9, -11, -9.6, 9, 3, -7.6), mat=iron, tag="plate")

    t = b.part("torso", chest)
    t.add("cell", (-18, -3, -9, 18, 28, 11), mat=iron, tag="cell")
    t.add("cell_dark", (-13, 0.5, 11, 13, 27, 11.1), mat=void, tag="ink")
    both(t, "jamb", (13, -3, 11, 17.5, 28, 15.4), mat=iron_l, tag="frame")
    t.add("lintel", (-17.5, 27, 11, 17.5, 30.5, 15.4), mat=iron_l, tag="frame")
    t.add("sill", (-17.5, -3, 11, 17.5, 0.5, 15.4), mat=iron_d, tag="frame")
    t.add("abdomen", (-14, -9, -8, 14, -3, 9.6), mat=iron_d, tag="plate")
    t.add("backplate", (-14, 1, -10.8, 14, 25, -9), mat=iron_d, tag="plate")
    t.add("spine", (-2.5, -2, -12.4, 2.5, 27, -10.8), mat=iron, tag="plate")
    t.add("gorget", (-10.5, 28, -8.5, 10.5, 31, 9.5), mat=iron_d, tag="plate")
    both(t, "leaf", (14.5, 24.5, -7.5, 22, 29, 7.5), mat=iron_l, tag="frame")

    ht = b.part("heart", chest, bright=True)                      # the light in the cell, behind the bars
    ht.add("glow", (-9, 12.5, 11.1, 9, 23.5, 11.5), mat=tallow, tag="lit")
    ht.add("core", (-3, 13.5, 11.5, 3, 19.5, 11.9), mat=flame, tag="lit")
    ht.add("core_tip", (-1.4, 19.5, 11.5, 1.4, 22.5, 11.9), mat=flame, tag="lit")

    d = b.part("door", door)                                      # x runs from the hinge (0) to the free edge
    d.add("panel", (-26, 0, 0, 0, 11.5, 2.8), mat=iron, tag="door")
    d.add("rail", (-26, 22.5, 0, 0, 26, 2.8), mat=iron, tag="door")
    d.add("stile_free", (-26, 11.5, 0, -22, 22.5, 2.8), mat=iron, tag="door")
    d.add("stile_hinge", (-4, 11.5, 0, 0, 22.5, 2.8), mat=iron, tag="door")
    for i, x in enumerate((-19.4, -15.0, -10.6, -6.6)):
        d.add("bar%d" % i, (x, 11.5, 0.6, x + 2.0, 22.5, 2.3), mat=iron_d, tag="bars")
    d.add("crossbar", (-22, 16.2, 0.4, -4, 17.9, 2.5), mat=iron_d, tag="bars")
    d.add("strap_low", (-21, 2.6, 2.8, 1.6, 5.4, 3.8), mat=iron_l, tag="strap")
    d.add("strap_top", (-21, 23, 2.8, 1.6, 25.4, 3.8), mat=iron_l, tag="strap")
    d.add("knuckle_low", (-1.2, 1.6, 2.0, 2.4, 6.4, 5.2), mat=iron_d, tag="trim")
    d.add("knuckle_top", (-1.2, 22, 2.0, 2.4, 26.4, 5.2), mat=iron_d, tag="trim")
    d.add("lock", (-26.6, 5.6, 2.8, -20.6, 10.6, 4.6), mat=iron_d, tag="trim")
    d.add("lock_hole", (-24.1, 6.6, 4.6, -23.1, 9.2, 4.8), mat=void, tag="ink")
    d.add("hatch", (-17, 7.4, 2.8, -7, 9.4, 3.2), mat=iron_d, tag="trim")

    h = b.part("head", head)                                      # the padlock
    h.add("lock", (-10, 0, -9, 10, 17, 9), mat=iron, tag="plate")
    h.add("lock_band", (-10.6, -1.5, -9.6, 10.6, 2, 9.6), mat=iron_d, tag="plate")
    h.add("lock_top", (-9, 17, -8, 9, 19, 8), mat=iron_d, tag="plate")
    both(h, "shackle_post", (4.6, 19, -2.2, 8.6, 26, 2.2), mat=iron_l, tag="shackle")
    both(h, "shackle_bend", (2.4, 24.6, -2.2, 7.4, 28.6, 2.2), mat=iron_l, tag="shackle",
         rot=("z", 22.5, (5.0, 26.6, 0)))
    h.add("shackle_bar", (-4.6, 26.6, -2.2, 4.6, 30.4, 2.2), mat=iron_l, tag="shackle")
    h.add("scutcheon", (-5.5, 2, 9, 5.5, 15, 10.2), mat=iron_l, tag="frame")
    h.add("hole_dark", (-3.0, 3.2, 10.2, 3.0, 13.6, 10.3), mat=void, tag="ink")
    both(h, "bolt", (10, 6, -2.6, 11.8, 11, 2.6), mat=iron_d, tag="trim")
    e = b.part("eye", head, bright=True)                          # the keyhole it looks out of
    e.add("round_a", (-2.4, 9.0, 10.3, 2.4, 12.2, 10.7), mat=tallow, tag="lit")
    e.add("round_b", (-1.4, 8.0, 10.3, 1.4, 13.2, 10.7), mat=tallow, tag="lit")
    e.add("slot", (-1.1, 3.6, 10.3, 1.1, 8.4, 10.7), mat=tallow, tag="lit")
    e.add("core", (-1.1, 9.4, 10.7, 1.1, 11.8, 10.9), mat=flame, tag="lit")

    tb = b.part("tabard", tabard)                                 # the cell's tally plate, on two chains
    for i, x in enumerate((-5.4, 5.4)):
        chain(tb, "chain%d_" % i, (x, 1.0, 0.0), 2, link=4.6, wide=1.8, thin=0.9, mat=iron_d)
    tb.add("plate", (-8, -23, -0.9, 8, -6.6, 0.9), mat=iron_d, tag="tally")
    tb.add("plate_rim", (-8.6, -8.4, -1.2, 8.6, -6.2, 1.2), mat=iron_l, tag="frame")

    ends = {}
    for side, n in SIDES:
        arm = b.bone("arm_" + n, chest, (side * 24, 24, 0))
        fore = b.bone("fore_" + n, arm, (side * 1, -20, 0), rest=(12, 0, 0))
        a = b.part("arm_" + n, arm)
        # the shoulder is the barrel of a hinge, lying front to back: three knuckles on one pin
        for i, (z0, z1, m_) in enumerate(((-13.5, -5.0, iron), (-4.0, 4.0, iron_l), (5.0, 13.5, iron))):
            g_ = 0.7 if i == 1 else 0.0
            add(a, "knuckle%d_a" % i, (-6.5 - g_, -1.5 - g_, z0, 8.5 + g_, 9.5 + g_, z1), side, mat=m_, tag="hinge")
            add(a, "knuckle%d_b" % i, (-4.0 - g_, -4.0 - g_, z0, 6.0 + g_, 12.0 + g_, z1), side, mat=m_, tag="hinge")
        add(a, "pin", (-1.6, 1.4, -15.5, 3.6, 6.6, 15.5), side, mat=iron_d, tag="pin")
        add(a, "upper", (-5, -21, -5, 5.6, -3, 5), side, mat=iron_d, tag="plate")
        add(a, "strap", (5.6, -15, -3.6, 6.8, -3, 3.6), side, mat=iron_l, tag="strap")
        f = b.part("fore_" + n, fore)
        add(f, "elbow", (-5.6, -2.6, -6.2, 6.2, 3, 5.2), side, mat=iron_l, tag="frame")
        add(f, "gauntlet", (-6, -17, -6, 6.6, 0, 6), side, mat=iron, tag="plate")
        add(f, "manacle", (-7.2, -13, -7.2, 7.8, -7.6, 7.2), side, mat=iron_d, tag="cuff")
        add(f, "staple", (7.8, -12, -1.6, 10, -8.6, 1.6), side, mat=iron_l, tag="trim")
        add(f, "fist", (-6, -25, -6, 6.6, -17, 6.6), side, mat=iron_d, tag="plate")
        add(f, "knuckles", (-6.4, -24.2, 2.6, 7, -20.6, 7.8), side, mat=iron_l, tag="frame")
        low = chain(f, "chain", (9.0, -10.6, 0.0), 5 if side > 0 else 3, side, link=5.0, wide=1.9, thin=0.9,
                    mat=iron_d)
        ends[n] = (fore, low)
        leg = b.bone("leg_" + n, hips, (side * 9, -2, 0))
        shin = b.bone("shin_" + n, leg, (0, -18, 0))
        l = b.part("leg_" + n, leg)
        add(l, "thigh", (-6.5, -19, -6.5, 6.5, 2, 6.5), side, mat=iron, tag="plate")
        add(l, "knee", (-5.5, -21.5, 4.5, 5.5, -14, 9.2), side, mat=iron_l, tag="frame")
        k = b.part("shin_" + n, shin)
        add(k, "greave", (-6, -15, -6, 6, 1, 6.6), side, mat=iron_d, tag="plate")
        add(k, "iron", (-7.2, -12.4, -7.2, 7.2, -8, 7.8), side, mat=iron, tag="cuff")
        add(k, "iron_staple", (-1.4, -11.6, -9.2, 1.4, -8.8, -7.2), side, mat=iron_l, tag="trim")
        add(k, "foot", (-7, -20, -7.6, 7, -14.6, 11), side, mat=iron, tag="foot")
        add(k, "toe", (-6, -20, 11, 6, -16.6, 14), side, mat=iron_d, tag="foot")
        b.point("hand_" + n, fore, (side * 0.3, -21, 0))
        b.point("chain_" + n, fore, (side * 9.0, low, 0))
        b.point("foot_" + n, shin, (0, -20, 3))
    fore_r = [bn for bn in b.bones if bn.name == "fore_r"][0]
    key_ = b.bone("key", fore_r, (-0.3, -21, 0), rest=(-37, 0, 0))
    tip = b.bone("key_tip", key_, (0, 0, 19))
    kp = b.part("key", key_)                                      # bow behind the fist, the shaft through it
    kp.add("bow_top", (-1.6, 4.4, -15.5, 1.6, 7, -3), mat=brass_l, tag="key")
    kp.add("bow_low", (-1.6, -7, -15.5, 1.6, -4.4, -3), mat=brass_l, tag="key")
    kp.add("bow_back", (-1.6, -7, -15.5, 1.6, 7, -12.9), mat=brass_l, tag="key")
    kp.add("bow_front", (-1.6, -7, -5.6, 1.6, 7, -3), mat=brass_l, tag="key")
    kp.add("bow_heart", (-1.0, -1.6, -12.9, 1.0, 1.6, -5.6), mat=brass, tag="key")
    kp.add("shaft", (-1.7, -1.7, -3, 1.7, 1.7, 19), mat=brass, tag="key")
    kp.add("collar", (-2.6, -2.6, 8, 2.6, 2.6, 10.4), mat=brass_l, tag="key")
    kb = b.part("key_bit", tip)
    kb.add("shaft", (-1.7, -1.7, 0, 1.7, 1.7, 16), mat=brass, tag="key")
    kb.add("collar", (-2.6, -2.6, 1.6, 2.6, 2.6, 4), mat=brass_l, tag="key")
    kb.add("bit_a", (-1.6, -15, 5, 1.6, -1.7, 8.6), mat=brass_l, tag="key")
    kb.add("bit_b", (-1.6, -11, 8.6, 1.6, -1.7, 11.4), mat=brass_l, tag="key")
    kb.add("bit_c", (-1.6, -15.6, 11.4, 1.6, -1.7, 16), mat=brass_l, tag="key")
    kb.add("end", (-2.3, -2.3, 16, 2.3, 2.3, 18.6), mat=brass_l, tag="key")
    b.point("weapon", tip, (0, -9, 10.5))
    b.point("key_tip", tip, (0, 0, 18.6))
    b.point("head", head, (0, 9, 0))
    b.point("mouth", head, (0, 8.4, 11))
    b.point("heart", chest, (0, 18, 12))
    b.point("door_hinge", chest, (13, 14, 12.4))
    b.point("door", door, (-13, 13, 1.4))
    b.point("top", head, (0, 30.4, 0))

    edge(b, iron_l, ("plate", "door"), rows=1, where="top")
    rivets(b, iron_l, ("door", "belt", "cell"), every=4)
    worn(b, rust, ("foot", "cuff", "cell"), 11, reach=2.0, share=0.55)
    glow(b, ("lit",), 0.3)

    @b.paint
    def _iron(P):
        # rivet heads down the straps and round the frame, a rust run under every strap, the window's glow barred
        if P.tag in ("strap", "frame") and sides(P):
            h_, w_ = P.ramp.shape
            if w_ >= h_ and h_ >= 2:
                P.ramp[h_ // 2, 1::4] = iron_d
            elif h_ > w_ and w_ >= 2:
                P.ramp[1::4, w_ // 2] = iron_d
        if P.tag in ("belt", "cell", "foot") and P.face.dir not in ("up", "down"):
            P.light[0, :] += 0.1
        if P.tag == "shackle" and sides(P):
            P.light[:, :1] += 0.08
        if P.tag == "tally" and P.face.dir == "south":
            # four strokes and the one across them, scratched into the plate
            h_, w_ = P.ramp.shape
            rows = np.arange(h_)[:, None] + np.zeros((1, w_), dtype=int)
            cols = np.arange(w_)[None, :] + np.zeros((h_, 1), dtype=int)
            strokes = (rows >= 4) & (rows <= h_ - 4) & np.isin(cols, (3, 6, 9, 12))
            across = (np.abs((rows - h_ // 2) + (cols - w_ // 2) * 0.5) < 0.75) & (cols >= 1) & (cols <= w_ - 2)
            P.set(strokes | across, iron_l)
    return b


# ================================================================================================ what flies
def _single(sid, part, build):
    b = Boss(sid)
    b.size, b.scale_ref = 1.0, 1.0
    bone = b.bone("hips", None, (0, 0, 0))
    q = b.part(part, bone)
    build(b, q)
    return b


def shot_hook():
    """The Chainlasher's hook in the air: drawn facing whoever looks, so it lies across the picture, three links
    of its chain behind it."""
    def build(b, q):
        iron_l, iron_d = ramps(b, "#9aa0aa", IRON_D)
        tilt = ("z", 45, (0, 0, 0))
        q.add("shank", (-5.0, -0.9, -0.9, 5.0, 0.9, 0.9), mat=iron_l, tag="hook", rot=tilt)
        q.add("bend", (4.0, -6.4, -0.9, 5.8, 0.9, 0.9), mat=iron_l, tag="hook", rot=tilt)
        q.add("return", (-0.6, -7.6, -0.9, 5.8, -5.8, 0.9), mat=iron_l, tag="hook", rot=tilt)
        q.add("point", (-0.6, -6.0, -0.8, 1.0, -3.0, 0.8), mat=iron_l, tag="hook", rot=tilt)
        q.add("ring", (-6.8, -1.5, -0.6, -5.0, 1.5, 0.6), mat=iron_d, tag="chain", rot=tilt)
        q.add("link_a", (-9.6, -0.6, -1.2, -6.4, 0.6, 1.2), mat=iron_d, tag="chain", rot=tilt)
        q.add("link_b", (-12.4, -1.2, -0.6, -9.2, 1.2, 0.6), mat=iron_d, tag="chain", rot=tilt)
        q.add("link_c", (-15.2, -0.6, -1.2, -12.0, 0.6, 1.2), mat=iron_d, tag="chain", rot=tilt)
    return _single("mob_shot_hook", "shot", build)


def chain_length():
    """One block of chain (32 px at size 1), lying along +Z with its middle at the origin: a display stretched
    along its own z draws the line from a thrower to its hook, or the Sentinel's sweep."""
    def build(b, q):
        iron, iron_d = ramps(b, IRON, IRON_D)
        chain_z(q, "link", -16.0, 16.0, link=4.8, wide=1.6, thin=0.75, mat=iron_d)
        for c in q.cuboids[::2]:
            c.mat = iron
    return _single("mob_f1_chain", "chain", build)


def all_f1():
    return [shackled(), gaol_rat(), chainlasher(), turnkey(), wailer(), head_turnkey(), sentinel(),
            shot_hook(), chain_length()]


_WALK = {"leg_l": (-28, 0, 0), "leg_r": (24, 0, 0), "arm_l": (20, 0, 0), "arm_r": (-20, 0, 0), "chest": (-4, 6, 0)}
_WINDUP = {"chest": (14, -25, 0), "arm_r": (150, 0, -20), "arm_l": (-30, 0, 20), "head": (-10, 20, 0)}
POSES = {m: {"windup": _WINDUP, "walk": _WALK} for m in (
    "mob_f1_shackled", "mob_f1_chainlasher", "mob_f1_turnkey", "mob_f1_head_turnkey")}
POSES["mob_f1_rat"] = {"run": {"leg_l": (-26, 0, 0), "leg_r": (26, 0, 0), "arm_l": (20, 0, 0), "arm_r": (-20, 0, 0),
                               "tail1": (-30, 0, 0), "tail2": (-20, 0, 0)}}
POSES["mob_f1_wailer"] = {"drift": {"tail1": (-24, 0, 0), "tail2": (-16, 0, 0), "chest": (-6, 0, 0)}}
# The Sentinel's tiles: the walk, the plugin's own slam, and three poses BodyMoves has no clip for yet (the low chain
# sweep, Roll Call, the door open). Their angles are the ones docs/dungeons/BODIES.md hands to the director.
_CROUCH = {"leg_l": (24, 0, 6), "shin_l": (-44, 0, 0), "leg_r": (24, 0, -6), "shin_r": (-44, 0, 0)}
POSES["mob_f1_sentinel"] = {
    "walk": {"leg_l": (-28, 0, 0), "shin_l": (10, 0, 0), "leg_r": (24, 0, 0), "shin_r": (30, 0, 0),
             "arm_l": (20, 0, 0), "arm_r": (-20, 0, 0), "chest": (-4, 6, 0), "tabard": (8, 0, 0)},
    "slam": {"chest": (16, 0, 0), "arm_r": (170, 0, -10), "fore_r": (20, 0, 0), "arm_l": (170, 0, 10),
             "fore_l": (20, 0, 0), "head": (10, 0, 0)},
    "sweep_back": dict(_CROUCH, chest=(-14, 48, 0), head=(0, -40, 0), arm_l=(-30, 0, 62), fore_l=(8, 0, 0),
                       arm_r=(-12, 0, -16), fore_r=(20, 0, 0)),
    "sweep_through": dict(_CROUCH, chest=(-18, -52, 0), head=(0, 44, 0), arm_l=(62, 0, 30), fore_l=(14, 0, 0),
                          arm_r=(-24, 0, -22), fore_r=(20, 0, 0)),
    "rollcall": {"chest": (6, 8, 0), "head": (-20, 16, 0), "arm_l": (58, 0, -6), "fore_l": (62, 0, 0),
                 "arm_r": (-8, 0, -14), "fore_r": (4, 0, 0), "key": (24, 0, 0)},
    "door": {"door": (0, 110, 0), "chest": (12, 0, 0), "head": (24, 0, 0), "arm_l": (-14, 0, 22),
             "arm_r": (-14, 0, -22), "fore_l": (-6, 0, 0), "fore_r": (-6, 0, 0)},
}
