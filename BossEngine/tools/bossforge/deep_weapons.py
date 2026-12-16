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

The codes are de.aetherion.items.dungeon.DungeonWeaponKind#model (10560 + kind * 3 + rung - 1) and DeepItems'
signature numbers behind them. ALIASES: a rung whose own weapon is not drawn yet shows its kind's rung 1 (without
a row of its own it would show whatever other weapon stands below it on its material).
"""
from bossforge import noise, speckle, edge, glow
from forge import hx

from weapons import ramps, _weapon, _both_z, _wrap
from exile_weapons import _octagon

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
}
# (material, code) -> the model shown until that weapon has its own
ALIASES = {
    ("iron_axe", 10561): "deep_maul_1", ("netherite_axe", 10562): "deep_maul_1",
    ("bow", 10564): "deep_bow_1", ("bow", 10565): "deep_bow_1",
    ("iron_sword", 10567): "deep_sword_1", ("netherite_sword", 10568): "deep_sword_1",
    ("blaze_rod", 10570): "deep_staff_1", ("blaze_rod", 10571): "deep_staff_1",
    ("blaze_rod", 10573): "deep_wand_1", ("blaze_rod", 10574): "deep_wand_1",
    ("iron_sword", 10576): "deep_sword_1",
}


def _rust(b, rust, tags, share=0.10, seed=7):
    speckle(b, rust, share, seed, tags=tags, cell=1.0)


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


def all_deep_weapons():
    return [deep_maul_1(), deep_bow_1(), deep_sword_1(), deep_staff_1(), deep_wand_1(), deep_sentinel_key()]
