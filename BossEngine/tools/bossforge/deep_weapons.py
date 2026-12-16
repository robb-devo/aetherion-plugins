"""The Deep's weapons as models in the hand, built like the boss weapons in weapons.py (which writes them): upright,
the grip's middle at the origin, the cutting side to -x, at most 47 texels long.

A rung's gear looks like the floor it comes from. Rung 1 is the Warden's Prison: cell-door iron, rust, brass keys,
tallow light, and whatever a prisoner could get hold of.

    deep_maul_1        Turnkey's Cell Maul      a key ring melted into a fist of cell-door iron
    deep_bow_1         Escapist's Shortbow      bed slats, rag and cell-door wire
    deep_sword_1       Riot Warden's Breaker    a broad riot blade with breaker teeth and a knuckle bow
    deep_staff_1       Chaplain's Censer        the chapel's censer on its pole, still smoking
    deep_wand_1        Whisperer's Rod          a guard's lantern pole: the light went out, the voices moved in
    deep_sentinel_key  The Sentinel's Key       the brass key as long as a man

Rung 2 is the Frozen Garrison: blued steel under rime, white cloth and fur, navy, ice; and the hearth.

    deep_maul_2             Gatewatch's Portcullis Maul   a bar of the gate for a haft, its bottom rail for a head
    deep_bow_2              Whiteout Icicle Bow           a pale recurve in white cloth, ice tips, frozen sinew
    deep_sword_2            Winter Lancer's Sabre         a stirrup-hilted sabre, its scabbard's throat frozen on
    deep_staff_2            Hearthkeeper's Brazier        the last fire in the fort, carried on a pole
    deep_wand_2             Rimeseer's Icicle Wand        a shard of the lake over the garrison's compass rose
    deep_frostbound_glaive  Frostbound Glaive             his glaive, a man's length, the standard frozen to it

The codes are de.aetherion.items.dungeon.DungeonWeaponKind#model (10560 + kind * 3 + rung - 1) and DeepItems'
signature numbers behind them. ALIASES: a rung whose own weapon is not drawn yet shows its kind's rung 1 (without
a row of its own it would show whatever other weapon stands below it on its material).
"""
from bossforge import noise, speckle, edge, glow
from forge import hx

import numpy as np

from weapons import ramps, _weapon, _both_z, _wrap
from exile_weapons import _octagon, _lit_where

IRON, IRON_D, IRON_L = "#4b4f57", "#2b2d33", "#7a7f89"
RUST = "#74452c"
BRASS, BRASS_D = "#b08a3c", "#6e5320"
TALLOW = "#ffb44a"
WOOD, WOOD_D = "#6b4a30", "#3f2a1c"
RAG, RAG_D = "#857f70", "#57534a"

# id -> (material, CustomModelData, length in the hand in blocks)
WEAPONS = {
    "deep_maul_1": ("iron_axe", 10560, 1.4),
    "deep_bow_1": ("bow", 10563, 1.15),
    "deep_sword_1": ("iron_sword", 10566, 1.35),
    "deep_staff_1": ("blaze_rod", 10569, 1.55),
    "deep_wand_1": ("blaze_rod", 10572, 1.05),
    "deep_sentinel_key": ("iron_axe", 10575, 1.55),
    "deep_maul_2": ("iron_axe", 10561, 1.45),
    "deep_bow_2": ("bow", 10564, 1.2),
    "deep_sword_2": ("iron_sword", 10567, 1.4),
    "deep_staff_2": ("blaze_rod", 10570, 1.6),
    "deep_wand_2": ("blaze_rod", 10573, 1.05),
    "deep_frostbound_glaive": ("iron_sword", 10576, 1.75),
}
# (material, code) -> the model shown until that weapon has its own
ALIASES = {
    ("netherite_axe", 10562): "deep_maul_1",
    ("bow", 10565): "deep_bow_1",
    ("netherite_sword", 10568): "deep_sword_1",
    ("blaze_rod", 10571): "deep_staff_1",
    ("blaze_rod", 10574): "deep_wand_1",
}

# rung 2: the Frozen Garrison (dungeon_f2.py's colours)
F_STEEL, F_STEEL_D, F_STEEL_L = "#6f86a0", "#34455c", "#b4c8dc"
F_RIME = "#eef8ff"
F_ICE, F_ICE_L = "#9fd8ff", "#e2f5ff"
F_NAVY, F_NAVY_D = "#2f4470", "#1b2844"
F_FUR, F_FUR_D = "#dfe3dc", "#a7ada4"
F_LEATHER, F_LEATHER_D = "#5a4634", "#33281e"
F_ASH, F_ASH_D = "#6c6a66", "#4a4844"


def _rust(b, rust, tags, share=0.10, seed=7):
    speckle(b, rust, share, seed, tags=tags, cell=1.0)


def _icicle(w, name, x, y, z, length, width=1.2, mat=0, tag="ice"):
    """An icicle hanging from (x, y, z): a thick upper half and a thin tip."""
    h = width / 2.0
    w.add(name + "_a", (x - h, y - length * 0.55, z - h, x + h, y, z + h), mat=mat, tag=tag)
    t = h * 0.55
    w.add(name + "_b", (x - t, y - length, z - t, x + t, y - length * 0.55, z + t), mat=mat, tag=tag)


# ================================================================================================ Turnkey's Cell Maul
def deep_maul_1():
    """A block of cell-door iron in two riveted bands, a turnkey's keys fused into both cheeks, the key ring still
    on the pommel."""
    b, w = _weapon("deep_maul_1")
    iron, iron_d, iron_l, rust, brass, brass_d, wood, wood_d = ramps(b, IRON, IRON_D, IRON_L, RUST, BRASS, BRASS_D, WOOD, WOOD_D)
    w.add("shaft", (-1.4, -10, -1.4, 1.4, 18, 1.4), mat=wood, tag="shaft")
    w.add("pommel", (-2.2, -12, -2.2, 2.2, -10, 2.2), mat=iron, tag="band")
    _octagon(w, "ring", 0, -14.6, 2.8, 0.9, 0.5, brass, "brass")
    w.add("collar", (-2.2, 15.5, -2.2, 2.2, 18, 2.2), mat=iron, tag="band")
    w.add("head", (-6.5, 18, -4, 6.5, 28, 4), mat=iron_d, tag="head")
    w.add("face", (-8, 19, -3.4, -6.5, 27, 3.4), mat=iron_l, tag="face")
    w.add("back", (6.5, 19, -3.4, 8, 27, 3.4), mat=iron, tag="face")
    w.add("band_low", (-7, 18, -4.4, 7, 19.4, 4.4), mat=iron, tag="band")
    w.add("band_high", (-7, 26.6, -4.4, 7, 28, 4.4), mat=iron, tag="band")
    w.add("cap", (-1.6, 28, -1.6, 1.6, 29.4, 1.6), mat=iron, tag="band")
    _both_z(w, "key_shaft", (-4.5, 22.4, 4, 3, 23.4, 4.6), mat=brass, tag="brass")
    _both_z(w, "key_bow", (3, 21.2, 4, 5.6, 24.6, 4.6), mat=brass, tag="brass")
    _both_z(w, "key_bit", (-4.5, 20.6, 4, -3, 22.4, 4.6), mat=brass_d, tag="brass")
    _wrap(b, "shaft", wood_d)
    _rust(b, rust, ("head", "face"), 0.14, 5)
    edge(b, iron_l, ("band",), rows=1, where="top")

    @b.paint
    def _bars(P):                                   # the strike face was a cell door: its bars still show
        if P.tag == "face" and P.face.dir in ("west", "east"):
            P.set((P.z % 2.0) < 0.6, iron_d)
    for name, face in (("key_bow_a", "south"), ("key_bow_b", "north")):
        m = w.get(name).face(face)
        m.px(m.w // 2, m.h // 2, hx(IRON_D))
    return b


# ================================================================================================ Escapist's Shortbow
def deep_bow_1():
    """Two bed slats lashed with rag, nails through the joints, strung with cell-door wire; a spoon for an arrow
    rest."""
    b, w = _weapon("deep_bow_1")
    wood, wood_d, rag, rag_d, iron_l, wire = ramps(b, "#8a6a48", "#5a4028", RAG, RAG_D, IRON_L, "#b9bec8")
    w.add("grip", (-1.8, -4, -1.6, 1.8, 4, 1.6), mat=rag, tag="rag")
    limbs = ((-3.4, -0.4, 4, 9), (-6.0, -2.8, 9, 13.5), (-7.2, -4.2, 13.5, 17.5), (-5.8, -2.8, 17.5, 20.5))
    for sign, tag in ((1, "up"), (-1, "down")):
        for i, (x0, x1, y0, y1) in enumerate(limbs):
            ya, yb = (y0, y1) if sign > 0 else (-y1, -y0)
            w.add("limb_%s%d" % (tag, i), (x0, ya, -1.1, x1, yb, 1.1), mat=wood, tag="wood")
        ya, yb = (8, 10) if sign > 0 else (-10, -8)
        w.add("lash_" + tag, (-6.4, ya, -1.4, 0, yb, 1.4), mat=rag, tag="rag")
        ya, yb = (20.5, 22) if sign > 0 else (-22, -20.5)
        w.add("nock_" + tag, (-3.6, ya, -1.3, 0.2, yb, 1.3), mat=iron_l, tag="nail")
    w.add("string", (-0.8, -21, -0.2, -0.4, 21, 0.2), mat=wire, tag="string")
    w.add("spoon_stem", (-4.6, -0.5, -0.4, -1.8, 0.5, 0.4), mat=iron_l, tag="nail")
    w.add("spoon_bowl", (-6.6, -1.1, -0.5, -4.6, 1.1, 0.5), mat=iron_l, tag="nail")
    _wrap(b, "rag", rag_d, every=2)
    speckle(b, wood_d, 0.16, 9, tags=("wood",), cell=1.0)

    @b.paint
    def _grain(P):                                  # slat wood: long grain lines
        if P.tag == "wood" and P.face.dir in ("south", "north"):
            P.set(noise(P, 13, 4.0) > 0.8, wood_d)
    return b


# ================================================================================================ Riot Warden's Breaker
def deep_sword_1():
    """A broad riot blade: clipped point, breaker teeth down its back, a knuckle bow, the grip in the guard's red."""
    b, w = _weapon("deep_sword_1")
    iron, iron_d, iron_l, rust, red, red_d = ramps(b, IRON, IRON_D, "#a9afba", RUST, "#94322c", "#5c1c1a")
    w.add("pommel", (-2, -9.5, -2, 2, -6.5, 2), mat=iron, tag="guard")
    w.add("grip", (-1.3, -6.5, -1.3, 1.3, 4, 1.3), mat=red, tag="grip")
    w.add("guard", (-5.8, 4, -1.7, 5, 6, 1.7), mat=iron, tag="guard")
    w.add("bow", (-5.8, -7.5, -0.8, -4.6, 4, 0.8), mat=iron, tag="guard")
    w.add("bow_foot", (-4.6, -7.5, -0.8, -2, -6.3, 0.8), mat=iron, tag="guard")
    w.add("blade", (-3.4, 6, -0.8, 3, 29, 0.8), mat=iron, tag="blade")
    w.add("tip_a", (-3.4, 29, -0.8, 1.6, 32, 0.8), mat=iron, tag="blade")
    w.add("tip_b", (-3.4, 32, -0.7, 0, 34.5, 0.7), mat=iron, tag="blade")
    w.add("edge", (-4.3, 7, -0.4, -3.4, 34, 0.4), mat=iron_l, tag="edge")
    w.add("spine", (3, 6, -1.1, 4, 27, 1.1), mat=iron_d, tag="spine")
    for i, y in enumerate((10, 14.5, 19, 23.5)):
        w.add("tooth%d" % i, (4, y, -0.8, 5.6, y + 2.2, 0.8), mat=iron_d, tag="spine")
    _both_z(w, "fuller", (-0.8, 8, 0.8, 0, 26, 1.0), mat=iron_d, tag="fuller")
    _wrap(b, "grip", red_d, every=2)
    _rust(b, rust, ("blade",), 0.035, 3)
    edge(b, iron_l, ("guard",), rows=1, where="top")
    glow(b, ("edge",), 0.15)
    return b


# ================================================================================================ Chaplain's Censer
def deep_staff_1():
    """The chapel's censer hung from a crook on its pole: brass, pierced, tallow light inside, and a small cross
    over it."""
    b, w = _weapon("deep_staff_1")
    wood, wood_d, brass, brass_d, iron, tallow = ramps(b, "#4a3526", "#2c1f16", "#c9a04a", BRASS_D, IRON, TALLOW)
    w.add("pole", (-1.1, -13, -1.1, 1.1, 27, 1.1), mat=wood, tag="pole")
    w.add("ferrule", (-1.5, -14.5, -1.5, 1.5, -13, 1.5), mat=iron, tag="iron")
    w.add("band_low", (-1.6, -5, -1.6, 1.6, -3.6, 1.6), mat=brass, tag="brass")
    w.add("band_high", (-1.6, 4, -1.6, 1.6, 5.4, 1.6), mat=brass, tag="brass")
    w.add("crook", (-6.4, 26.2, -0.9, 1.1, 27.8, 0.9), mat=brass_d, tag="brass")
    w.add("finial", (-0.8, 27.8, -0.8, 0.8, 32, 0.8), mat=brass, tag="brass")
    w.add("cross", (-2.4, 29.4, -0.8, 2.4, 30.6, 0.8), mat=brass, tag="brass")
    w.add("chain", (-5.8, 22.4, -0.35, -5.0, 26.2, 0.35), mat=iron, tag="iron")
    w.add("lid", (-7.2, 21.2, -1.8, -3.6, 22.4, 1.8), mat=brass_d, tag="brass")
    w.add("bowl", (-8, 16.6, -2.6, -2.8, 21.2, 2.6), mat=brass, tag="bowl")
    w.add("foot", (-6.2, 15.4, -1, -4.6, 16.6, 1), mat=brass_d, tag="brass")
    w.add("ember", (-7, 17.6, -2.9, -3.8, 20.2, 2.9), mat=tallow, tag="lit")
    _wrap(b, "pole", wood_d, every=4)
    edge(b, brass_d, ("bowl",), rows=1, where="both")
    glow(b, ("lit",), 0.35)

    @b.paint
    def _pierced(P):                                # the light shows only through the piercings
        if P.tag == "lit" and P.face.dir in ("south", "north"):
            P.set(((P.x + P.y) % 2.0) < 1.0, brass)
    return b


# ================================================================================================ Whisperer's Rod
def deep_wand_1():
    """A guard's lantern pole cut short: the iron cage of the lantern, and in it not a flame but something teal
    that leans toward whoever holds it."""
    b, w = _weapon("deep_wand_1")
    iron, iron_d, iron_l, teal, teal_l, cloth, cloth_d = ramps(b, IRON, IRON_D, IRON_L, "#1c9a90", "#8ff5e6", "#2a6e6a", "#174542")
    w.add("pole", (-0.9, -11, -0.9, 0.9, 12, 0.9), mat=iron_d, tag="pole")
    w.add("grip", (-1.2, -5, -1.2, 1.2, 4, 1.2), mat=cloth, tag="grip")
    w.add("butt", (-1.3, -12.5, -1.3, 1.3, -11, 1.3), mat=iron, tag="iron")
    w.add("base", (-3, 12, -3, 3, 13.2, 3), mat=iron, tag="iron")
    for i, (sx, sz) in enumerate(((-1, -1), (1, -1), (-1, 1), (1, 1))):
        x0, z0 = (-3, -3) if (sx, sz) == (-1, -1) else (2.2 if sx > 0 else -3, 2.2 if sz > 0 else -3)
        w.add("post%d" % i, (x0, 13.2, z0, x0 + 0.8, 19, z0 + 0.8), mat=iron_l, tag="iron")
    w.add("roof", (-3.3, 19, -3.3, 3.3, 20.2, 3.3), mat=iron, tag="iron")
    w.add("roof_cap", (-1.6, 20.2, -1.6, 1.6, 21.6, 1.6), mat=iron_d, tag="iron")
    w.add("loop", (-0.6, 21.6, -0.6, 0.6, 23.2, 0.6), mat=iron_l, tag="iron")
    w.add("wisp", (-1.5, 13.8, -1.5, 1.5, 17.6, 1.5), mat=teal, tag="lit")
    w.add("wisp_top", (-0.8, 17.6, -0.8, 0.8, 18.8, 0.8), mat=teal_l, tag="lit")
    _wrap(b, "grip", cloth_d, every=2)
    glow(b, ("lit",), 0.4)

    @b.paint
    def _voices(P):                                 # the wisp is not even: brighter knots drift in it
        if P.tag == "lit":
            P.set(noise(P, 17, 1.0) > 0.7, teal_l)
    return b


# ================================================================================================ The Sentinel's Key
def deep_sentinel_key():
    """The key the Sentinel carried for a maul: brass, the bow a ring at the pommel, the bit a row of teeth at the
    top, the shaft wrapped where a hand can hold it."""
    b, w = _weapon("deep_sentinel_key")
    brass, brass_d, brass_l, leather, leather_d, tallow = ramps(b, BRASS, BRASS_D, "#e0c070", "#62432a", "#3b291c", TALLOW)
    w.add("shaft", (-1.2, -8.5, -1.2, 1.2, 28.2, 1.2), mat=brass, tag="shaft")
    w.add("grip", (-1.5, -6, -1.5, 1.5, 6, 1.5), mat=leather, tag="grip")
    _octagon(w, "bow", 0, -12.5, 4.2, 1.4, 0.9, brass, "trim")
    w.add("collar_low", (-1.9, -8.6, -1.9, 1.9, -7.2, 1.9), mat=brass_l, tag="trim")
    w.add("collar_high", (-1.9, 15.4, -1.9, 1.9, 17, 1.9), mat=brass_l, tag="trim")
    for i, (x0, y0, y1) in enumerate(((-8, 18.5, 20.6), (-5.6, 20.6, 22.6), (-8.6, 22.6, 25.2), (-5, 25.2, 26.8),
                                      (-8, 26.8, 28.4))):
        w.add("tooth%d" % i, (x0, y0, -0.9, -1.2, y1, 0.9), mat=brass_d, tag="bit")
    w.add("bit_edge", (-9.2, 22.8, -0.5, -8.6, 25, 0.5), mat=brass_l, tag="trim")
    w.add("cap", (-1.7, 28.2, -1.7, 1.7, 30, 1.7), mat=brass_l, tag="trim")
    _both_z(w, "ward", (-0.6, 10, 1.2, 0.6, 14, 1.5), mat=tallow, tag="lit")
    _wrap(b, "grip", leather_d, every=2)
    speckle(b, brass_d, 0.10, 21, tags=("shaft", "bit"), cell=1.0)
    edge(b, brass_d, ("trim",), rows=1, where="bottom")
    glow(b, ("lit",), 0.3)
    return b


# ================================================================================================ Gatewatch's Portcullis Maul
def deep_maul_2():
    """A length of the garrison's portcullis: one of its bars is the haft, the bottom rail is the head, with the
    stubs of the next bars broken off under it, a tooth on its back and the gate's lattice on its strike face;
    rime has grown along the rail and icicles hang under it. The grip is bound in fur against the cold."""
    b, w = _weapon("deep_maul_2")
    steel, steel_d, steel_l, rime, ice, fur, fur_d, leather = ramps(
        b, F_STEEL, F_STEEL_D, F_STEEL_L, F_RIME, F_ICE, F_FUR, F_FUR_D, F_LEATHER)
    w.add("bar", (-1.3, -12, -1.3, 1.3, 19, 1.3), mat=steel_d, tag="bar")
    w.add("grip", (-1.7, -9, -1.7, 1.7, 3, 1.7), mat=fur, tag="grip")
    w.add("strap", (-1.8, 3, -1.8, 1.8, 4.2, 1.8), mat=leather, tag="band")
    w.add("foot", (-2.0, -13.4, -2.0, 2.0, -12, 2.0), mat=steel, tag="band")
    w.add("foot_tooth", (-1.1, -15.2, -1.1, 1.1, -13.4, 1.1), mat=steel_l, tag="band")   # a bar ends in a tooth
    w.add("rail", (-8, 19, -3.0, 7, 26, 3.0), mat=steel, tag="rail")
    w.add("face", (-9.6, 19.6, -2.6, -8, 25.4, 2.6), mat=steel_l, tag="face")
    w.add("rime", (-8.4, 26, -3.2, 7.4, 27.2, 3.2), mat=rime, tag="rime")
    w.add("bar_top", (-1.3, 27.2, -1.3, 1.3, 29.6, 1.3), mat=steel_d, tag="bar")         # cut off above the rail
    for i, x in enumerate((-5.0, 4.0)):
        w.add("stub%d" % i, (x - 1.0, 15.6, -1.0, x + 1.0, 19, 1.0), mat=steel_d, tag="bar")
        w.add("stub%d_end" % i, (x - 0.7, 14.6, -0.7, x + 0.7, 15.6, 0.7), mat=steel, tag="bar")
    w.add("back_tooth", (7, 20.6, -1.6, 9.6, 24.4, 1.6), mat=steel_d, tag="tooth")
    w.add("back_tip", (9.6, 21.6, -0.9, 11.6, 23.4, 0.9), mat=steel_l, tag="tooth")
    for i, (x, length) in enumerate(((-6.8, 3.2), (-2.6, 2.2), (1.8, 2.8), (6.0, 2.0))):
        _icicle(w, "icicle%d" % i, x, 19, 2.4 if i % 2 == 0 else -2.4, length, 1.2, ice, "ice")
    _wrap(b, "grip", fur_d, every=2)
    speckle(b, rime, 0.06, 31, tags=("rail", "tooth"), cell=1.0)
    speckle(b, rime, 0.03, 32, tags=("bar",), cell=1.0)
    glow(b, ("ice",), 0.15)

    @b.paint
    def _lattice(P):                                # the strike face is a piece of the gate: its bars cross on it
        if P.tag == "face" and P.face.dir == "west":
            P.set((np.floor(P.y - 19.6) % 3 == 2) | (np.floor(P.z + 2.6) % 3 == 2), steel_d)
        if P.tag == "rail" and P.face.dir in ("south", "north"):    # a rivet where each bar went through
            near = (np.abs(P.x + 5.0) < 1.0) | (np.abs(P.x) < 1.0) | (np.abs(P.x - 4.0) < 1.0)
            P.set(near & (np.abs(P.y - 22.5) < 1.0), steel_l)
    return b


# ================================================================================================ Whiteout Icicle Bow
def deep_bow_2():
    """A recurve of pale ash under white cloth, so it does not show against the snow; the tips are ice, the
    string is frozen sinew, and rime has grown along the backs of the limbs."""
    b, w = _weapon("deep_bow_2")
    wood, wood_d, cloth, cloth_d, ice, ice_l, sinew, navy = ramps(
        b, "#c3c8cb", "#8d959c", "#eef3f6", "#b9c6d2", F_ICE, F_ICE_L, "#d6ecfa", F_NAVY)
    w.add("grip", (-1.8, -4.5, -1.6, 1.8, 4.5, 1.6), mat=cloth, tag="cloth")
    w.add("rest", (-2.6, 4.5, -0.6, -1.8, 5.6, 0.6), mat=ice, tag="ice")                # an arrow rest of ice
    limbs = ((-2.4, 0.4, 4.5, 9.0), (-3.8, -1.0, 9.0, 13.0), (-5.0, -2.2, 13.0, 17.0), (-5.6, -3.0, 17.0, 19.6),
             (-5.6, -3.2, 19.6, 21.2))
    for sign, tag in ((1, "up"), (-1, "down")):
        def ys(y0, y1):
            return (y0, y1) if sign > 0 else (-y1, -y0)
        for i, (x0, x1, y0, y1) in enumerate(limbs):
            ya, yb = ys(y0, y1)
            w.add("limb_%s%d" % (tag, i), (x0, ya, -1.1, x1, yb, 1.1), mat=wood, tag="wood")
        ya, yb = ys(21.2, 23.0)
        w.add("tip_" + tag, (-4.6, ya, -0.9, -1.4, yb, 0.9), mat=ice, tag="ice")          # the recurve, in ice
        ya, yb = ys(8.0, 10.2)
        w.add("wrap_" + tag, (-4.1, ya, -1.4, -0.6, yb, 1.4), mat=cloth, tag="cloth")
        ya, yb = ys(13.6, 15.0)
        w.add("band_" + tag, (-5.3, ya, -1.3, -1.9, yb, 1.3), mat=navy, tag="band")
        ya, yb = ys(10.2, 11.8)
        w.add("frost_%s0" % tag, (-1.0, ya, -0.6, 0.2, yb, 0.6), mat=ice, tag="ice")       # rime on the back
        ya, yb = ys(15.0, 16.4)
        w.add("frost_%s1" % tag, (-2.2, ya, -0.5, -1.2, yb, 0.5), mat=ice, tag="ice")
    w.add("string", (-5.9, -21.2, -0.2, -5.5, 21.2, 0.2), mat=sinew, tag="string")
    _wrap(b, "cloth", cloth_d, every=2)
    speckle(b, ice_l, 0.10, 33, tags=("wood",), cell=1.0)
    glow(b, ("ice",), 0.2)
    glow(b, ("string",), 0.15)

    @b.paint
    def _grain(P):                                  # pale ash: long grain lines
        if P.tag == "wood" and P.face.dir in ("south", "north"):
            P.set(noise(P, 13, 4.0) > 0.8, wood_d)
    return b


# ================================================================================================ Winter Lancer's Sabre
def deep_sword_2():
    """A cavalry sabre with a stirrup hilt, the blade curved to cut from the saddle and blued by the cold, rime
    along its back; the throat of its scabbard froze to it and came along when it was drawn."""
    b, w = _weapon("deep_sword_2")
    steel, steel_d, steel_l, rime, navy, leather, leather_d = ramps(
        b, F_STEEL, F_STEEL_D, F_STEEL_L, F_RIME, F_NAVY, F_LEATHER, F_LEATHER_D)
    w.add("pommel", (-1.6, -9.0, -1.5, 2.2, -6.6, 1.5), mat=steel, tag="guard")
    w.add("grip", (-1.2, -6.6, -1.2, 1.2, 3.4, 1.2), mat=navy, tag="grip")
    w.add("guard", (-5.6, 3.4, -1.5, 3.0, 5.2, 1.5), mat=steel, tag="guard")
    w.add("quillon", (3.0, 2.2, -0.8, 4.4, 5.2, 0.8), mat=steel, tag="guard")
    w.add("bow", (-5.6, -7.6, -0.7, -4.4, 3.4, 0.7), mat=steel, tag="guard")
    w.add("bow_foot", (-4.4, -8.4, -0.7, -1.6, -7.2, 0.7), mat=steel, tag="guard")
    # the blade climbs in steps towards its back, so the edge (-x) runs on the outside of the curve
    segs = ((5.2, 12.0, -3.2, 0.2), (12.0, 18.0, -2.8, 0.6), (18.0, 23.5, -2.2, 1.1), (23.5, 28.0, -1.4, 1.7),
            (28.0, 31.6, -0.5, 2.2), (31.6, 34.2, 0.4, 2.4), (34.2, 35.8, 1.3, 2.4))
    for i, (y0, y1, x0, x1) in enumerate(segs):
        w.add("blade%d" % i, (x0, y0, -0.6, x1, y1, 0.6), mat=steel, tag="blade")
        if i < 6:
            w.add("edge%d" % i, (x0 - 0.7, y0, -0.35, x0, y1, 0.35), mat=steel_l, tag="edge")
        if i < 4:
            w.add("spine%d" % i, (x1, y0, -0.8, x1 + 0.6, y1, 0.8), mat=steel_d, tag="spine")
    w.add("locket", (-4.0, 5.2, -1.3, 1.6, 8.0, 1.3), mat=leather, tag="locket")
    w.add("locket_band", (-4.2, 7.4, -1.45, 1.8, 8.4, 1.45), mat=steel_l, tag="trim")
    w.add("locket_rime", (-4.2, 8.4, -1.2, 1.8, 9.0, 1.2), mat=rime, tag="rime")
    _both_z(w, "fuller", (-1.6, 9.6, 0.6, -0.6, 17.6, 0.75), mat=steel_d, tag="fuller")
    _wrap(b, "grip", steel_l, every=2)              # silver wire over navy
    speckle(b, rime, 0.35, 41, tags=("spine",), cell=1.0)
    speckle(b, rime, 0.03, 43, tags=("blade",), cell=1.0)
    speckle(b, leather_d, 0.2, 45, tags=("locket",), cell=1.0)
    edge(b, steel_l, ("guard",), rows=1, where="top")
    glow(b, ("edge",), 0.15)
    return b


# ================================================================================================ Hearthkeeper's Brazier
def deep_staff_2():
    """The last fire in the fort, carried on a pole: an iron basket of coals still burning, its prongs curled
    out, the pole bound in felt where the hands go; the frost has climbed the pole as far as it dares."""
    b, w = _weapon("deep_staff_2")
    wood, wood_d, felt, felt_d, steel, steel_d, coal, ember, flame, rime = ramps(
        b, "#4a3a2e", "#2c221a", "#7a3b2e", "#4c2219", F_STEEL, F_STEEL_D, "#2a2422", "#e0702a", "#ffc06a", F_RIME)
    w.add("pole", (-1.1, -13.0, -1.1, 1.1, 24.0, 1.1), mat=wood, tag="pole")
    w.add("ferrule", (-1.5, -14.5, -1.5, 1.5, -13.0, 1.5), mat=steel_d, tag="iron")
    w.add("felt", (-1.5, -6.0, -1.5, 1.5, 3.0, 1.5), mat=felt, tag="felt")
    w.add("band", (-1.6, 10.0, -1.6, 1.6, 11.4, 1.6), mat=steel, tag="iron")
    w.add("floor", (-3.4, 23.4, -3.4, 3.4, 24.8, 3.4), mat=steel_d, tag="iron")
    w.add("coals", (-3.2, 24.8, -3.2, 3.2, 28.0, 3.2), mat=coal, tag="coals")
    w.add("heap", (-2.2, 28.0, -2.2, 2.2, 29.2, 2.2), mat=ember, tag="lit")
    w.add("flame_a", (-1.0, 29.2, -0.7, 0.8, 31.4, 0.7), mat=flame, tag="lit")
    w.add("flame_b", (0.6, 29.2, -1.2, 1.8, 30.4, 0.0), mat=flame, tag="lit")
    w.add("flame_c", (-1.9, 29.2, 0.2, -0.7, 30.0, 1.4), mat=flame, tag="lit")
    for i, (sx, sz) in enumerate(((-1, -1), (1, -1), (-1, 1), (1, 1))):
        x0, z0 = (3.0 if sx > 0 else -4.0), (3.0 if sz > 0 else -4.0)
        w.add("post%d" % i, (x0, 24.0, z0, x0 + 1.0, 30.2, z0 + 1.0), mat=steel, tag="iron")
        px = (x0 + 1.0, x0 + 2.0) if sx > 0 else (x0 - 1.0, x0)
        w.add("prong%d" % i, (px[0], 29.4, z0, px[1], 31.0, z0 + 1.0), mat=steel, tag="iron")
    for j, (y0, y1) in enumerate(((25.2, 26.2), (28.6, 29.6))):           # two hoops round the coals
        w.add("hoop%d_n" % j, (-3.2, y0, -4.0, 3.2, y1, -3.2), mat=steel_d, tag="iron")
        w.add("hoop%d_s" % j, (-3.2, y0, 3.2, 3.2, y1, 4.0), mat=steel_d, tag="iron")
        w.add("hoop%d_w" % j, (-4.0, y0, -3.2, -3.2, y1, 3.2), mat=steel_d, tag="iron")
        w.add("hoop%d_e" % j, (3.2, y0, -3.2, 4.0, y1, 3.2), mat=steel_d, tag="iron")
    _wrap(b, "felt", felt_d, every=2)
    _lit_where(b, "coals", lambda P: noise(P, 51, 1.0) > 0.7, ember, 0.35)    # the coals glow in their cracks
    glow(b, ("lit",), 0.45)

    @b.paint
    def _frost(P):                                  # rime on the pole's foot, none near the fire
        if P.tag in ("pole", "iron") and P.face.dir not in ("up", "down"):
            P.set((P.y < 4.0) & (noise(P, 53, 1.0) > 0.62), rime)
    return b


# ================================================================================================ Rimeseer's Icicle Wand
def deep_wand_2():
    """A shard of the lake's ice on a navy-bound handle, and under it the garrison's compass rose: the needle
    points north; then the ice points at you."""
    b, w = _weapon("deep_wand_2")
    steel, steel_d, steel_l, navy, navy_d, ice, ice_l = ramps(
        b, F_STEEL, F_STEEL_D, F_STEEL_L, F_NAVY, F_NAVY_D, F_ICE, F_ICE_L)
    w.add("handle", (-0.9, -10.0, -0.9, 0.9, 6.4, 0.9), mat=steel_d, tag="iron")
    w.add("grip", (-1.2, -6.0, -1.2, 1.2, 3.0, 1.2), mat=navy, tag="grip")
    w.add("butt", (-1.3, -11.4, -1.3, 1.3, -10.0, 1.3), mat=steel_l, tag="trim")
    _octagon(w, "rose", 0, 9.0, 3.4, 0.9, 0.6, steel_l, "trim")
    w.add("dial", (-2.6, 6.4, -0.35, 2.6, 11.6, 0.35), mat=navy_d, tag="dial")
    w.add("cap", (-1.5, 11.8, -1.5, 1.5, 12.6, 1.5), mat=steel, tag="iron")
    for i, (y0, y1, r) in enumerate(((12.6, 18.0, 1.4), (18.0, 23.6, 1.0), (23.6, 28.0, 0.65), (28.0, 30.8, 0.35))):
        w.add("ice%d" % i, (-r, y0, -r, r, y1, r), mat=ice, tag="ice")
    w.add("shard0", (-2.8, 12.0, -0.5, -1.8, 15.6, 0.5), mat=ice, tag="ice", rot=("z", 22.5, (-2.3, 12.0, 0)))
    w.add("shard1", (1.8, 12.0, -0.5, 2.8, 14.8, 0.5), mat=ice, tag="ice", rot=("z", -22.5, (2.3, 12.0, 0)))
    w.add("shard2", (-0.5, 12.0, 1.6, 0.5, 14.4, 2.6), mat=ice, tag="ice", rot=("x", 22.5, (0, 12.0, 2.1)))
    _wrap(b, "grip", steel_l, every=2)
    glow(b, ("ice",), 0.3)

    @b.paint
    def _ice(P):                                    # clear ice with brighter flaws in it; the needle on the dial
        if P.tag == "ice":
            P.set(noise(P, 61, 1.0) > 0.72, ice_l)
        if P.tag == "dial" and P.face.dir in ("south", "north"):
            needle = np.abs(P.x) < 0.5
            P.set(needle & (P.y > 9.0) & (P.y < 11.2), ice_l)
            P.set(needle & (P.y <= 9.0) & (P.y > 6.8), steel_l)
    return b


# ================================================================================================ Frostbound Glaive
def deep_frostbound_glaive():
    """The Frostbound's glaive at a man's length: the ash-grey haft bound in steel and leather, the long single
    edge rimed, the hook on its back; and under the socket the garrison's standard, frozen stiff in the wind it
    last flew in, the anchor still on it."""
    b, w = _weapon("deep_frostbound_glaive")
    ash, ash_d, steel, steel_d, steel_l, rime, navy, navy_d, fur, leather, leather_d, ice = ramps(
        b, F_ASH, F_ASH_D, F_STEEL, F_STEEL_D, F_STEEL_L, F_RIME, F_NAVY, F_NAVY_D, F_FUR, F_LEATHER, F_LEATHER_D,
        F_ICE)
    w.add("haft", (-0.9, -11.2, -0.9, 0.9, 20.2, 0.9), mat=ash, tag="haft")
    w.add("butt", (-1.3, -12.4, -1.3, 1.3, -11.2, 1.3), mat=steel_d, tag="plate")
    w.add("grip", (-1.2, -4.5, -1.2, 1.2, 4.5, 1.2), mat=leather, tag="grip")
    w.add("binding0", (-1.2, 8.6, -1.2, 1.2, 9.8, 1.2), mat=steel_d, tag="trim")
    w.add("binding1", (-1.2, 12.0, -1.2, 1.2, 13.2, 1.2), mat=leather, tag="trim")
    w.add("socket", (-1.4, 19.4, -1.5, 1.4, 22.2, 1.5), mat=steel_d, tag="plate")
    w.add("collar", (-1.7, 21.6, -1.7, 1.7, 22.6, 1.7), mat=steel_l, tag="trim")
    w.add("blade_low", (-4.8, 22.6, -0.55, 1.2, 28.8, 0.55), mat=steel_l, tag="blade")
    w.add("blade_up", (-5.1, 28.8, -0.5, 0.0, 31.6, 0.5), mat=steel_l, tag="blade")
    w.add("blade_tip", (-5.1, 31.6, -0.4, -1.8, 33.4, 0.4), mat=steel_l, tag="blade")
    w.add("point", (-4.9, 33.4, -0.35, -3.3, 34.3, 0.35), mat=steel_l, tag="blade")
    w.add("spine", (1.2, 22.6, -0.75, 1.9, 29.0, 0.75), mat=steel, tag="plate")
    w.add("hook", (1.9, 23.8, -0.6, 4.4, 25.0, 0.6), mat=steel, tag="plate")
    w.add("hook_tip", (3.6, 25.0, -0.5, 4.4, 26.6, 0.5), mat=steel, tag="plate")
    w.add("edge", (-5.4, 23.0, -0.4, -4.8, 28.8, 0.4), mat=rime, tag="edge")
    w.add("edge_up", (-5.7, 28.8, -0.4, -5.1, 33.6, 0.4), mat=rime, tag="edge")
    # the standard: tied on under the socket and frozen out in the wind, a swallowtail with the anchor on it
    w.add("flag", (1.0, 15.8, -0.35, 6.8, 19.2, 0.35), mat=navy, tag="flag")
    w.add("tail_a", (1.0, 13.8, -0.35, 3.6, 15.8, 0.35), mat=navy, tag="flag")
    w.add("tail_b", (4.4, 13.6, -0.35, 6.8, 15.8, 0.35), mat=navy, tag="flag")
    w.add("flag_rime", (1.0, 19.2, -0.45, 6.8, 19.8, 0.45), mat=rime, tag="rime")
    w.add("tie", (-1.1, 18.4, -1.1, 1.1, 19.4, 1.1), mat=leather, tag="trim")
    _icicle(w, "drip_a", 2.4, 13.8, 0, 1.6, 0.8, ice, "ice")
    _icicle(w, "drip_b", 5.6, 13.6, 0, 1.4, 0.8, ice, "ice")
    _wrap(b, "grip", leather_d, every=2)
    speckle(b, rime, 0.06, 47, tags=("blade", "plate"), cell=1.0)
    speckle(b, rime, 0.12, 49, tags=("flag",), cell=1.0)
    glow(b, ("edge", "ice"), 0.2)
    anchor = {(3, 0), (2, 1), (3, 1), (4, 1), (3, 2), (1, 2), (5, 2), (2, 3), (3, 3), (4, 3)}

    @b.paint
    def _standard(P):                               # the anchor of the garrison on both faces; ash grain
        if P.tag == "flag" and P.face.dir in ("south", "north"):
            col = np.floor(P.x - 1.0).astype(int)
            row = np.floor(19.2 - P.y).astype(int)
            m = np.zeros(P.x.shape, dtype=bool)
            for (c, r) in anchor:
                m |= (col == c) & (row == r)
            P.set(m, fur)
        if P.tag == "haft" and P.face.dir not in ("up", "down"):
            P.set(noise(P, 57, 3.0) > 0.8, ash_d)
    return b


def all_deep_weapons():
    return [deep_maul_1(), deep_bow_1(), deep_sword_1(), deep_staff_1(), deep_wand_1(), deep_sentinel_key(),
            deep_maul_2(), deep_bow_2(), deep_sword_2(), deep_staff_2(), deep_wand_2(), deep_frostbound_glaive()]
