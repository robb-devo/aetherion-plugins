"""The monsters of Lullvane: what walks the Borderlands, the crypt, the deep mine, the fishing waters and the
Morningbell graveyard, each a body of its own instead of a plain zombie, skeleton or spider (Robb 2026-12-11).

Second pass, the same day (Robb: "cool, aber irgendwie sehr gleich"): nine of the fifteen were one box man in
nine coats. Now every kind has a build of its own, a palette of its own and one thing nobody else carries, so it
is told apart by its outline alone, long before its colours can be read:

    Borderlands front (T1)   mob_hollow_patrolman   armour standing on nothing: gaps where a man was, a kettle
                                                    helm, a tower shield, Veil light in every gap (steel, violet)
                             mob_toll_slinger       a small bent scavenger under a pointed hood, loot sack on
                                                    his back, the toll box on his chest (ochre, coin gold)
                             mob_wall_crawler       a crab of wall stones that carries its battlement (grey, moss)
                             mob_lampwretch         a road lamp on its bracket legs, its post bent over it like
                                                    a crook (verdigris, amber)
    deep waste (T2/T3)       mob_ash_warden         a hulk with no neck, ash lying on his shoulders like snow, the
                                                    toll gate's striped bar for a maul (charcoal, ash white)
                             mob_ash_warden_t3      the captain: the same hulk, horned, lit from inside
                             mob_veil_choir         a bell of a robe that floats, a lantern in a pointed hood, a
                                                    halo of light behind it (violet, white, brass)
    crypt (T4)               mob_crypt_sexton       bent double under the coffin on his back, a wide hat, a
                                                    shovel, a grave lamp on a chain (black green, bone)
                             mob_bone_reliquary     a gilt shrine that floats, a skull that looks out of it, rib
                                                    arms, candles on its roof (gold, velvet red, soul blue)
    Mining Isle deep         mob_lost_collier       a stocky bearded miner, half of him ore: a crystal hump and
                                                    one arm a boulder (slate blue, teal crystal)
                             mob_slag_tosser        a walking stove: pot belly with a lit grate, a stove pipe,
                                                    a long ladle of slag (rust, orange)
    fishing encounters       mob_dock_dredger       a drowned docker in a yellow oilskin, a bucket on his head,
                                                    a peg leg, an anchor for a club
                             mob_dock_dredger_deep  the one from far below: a copper diving helmet with a lit
                                                    port, a black coat, a lure on a stalk
                             mob_current_wretch     a banded eel wound round its lantern lure
    Morningbell graveyard    mob_restless_sleeper   the sleepwalker in his nightshirt (look only; as he was)

They wear the boss forge's style (chunky cuboids, clean colour blocks, a few painted details, lit seams) and stay
lean: at most nine parts each, because there are many of them at once (de.aetherion.bossengine.body.Wardrobe
drives them; a part is one display entity, a cuboid costs the server nothing). An arm is one part from shoulder to
hand, a leg one part from hip to boot, and what glows sits in its own bright part. All stand on bones BodyMoves
knows (hips > chest > head, arm_l/arm_r, leg_l/leg_r, tail1 > tail2 > tail3 for the ones that float or swim, and
sack / cape / jaw where a body has something that should sway), so the boss moves drive them without a line of
their own. The mob underneath decides what a monster does; the body only says what it is.

What the ranged ones throw are bodies too (one bone, one part): mob_shot_stone, mob_shot_orb, mob_shot_bone,
mob_shot_slag, mob_shot_spike, mob_shot_lure. Their codes live in the monsters' own range (codes.json, 12001 to
12600). A thrown item is drawn facing whoever looks at it, so a long shot lies across the picture (turned 45 degrees
in it), never along the line of sight.
"""
import numpy as np

from bossforge import Boss, add, both, glow, noise, speckle
from forge import hash01, ramp

SIDES = ((1, "l"), (-1, "r"))


def ramps(b, *cols, noise_=0.03):
    return [b.ramp(ramp(c, noise=noise_)) for c in cols]


def ramps1(b, *cols):
    """The first pass's grain; the sleeper and the shots keep it (their textures stay as they are)."""
    return ramps(b, *cols, noise_=0.045)


# ------------------------------------------------------------------------------------------------ bones
def bones(b, hip=24.0, chest=8.0, neck=19.0, hunch=0.0, shoulder=10.0, arm_y=None, leg_x=4.0, legs=True, tails=0,
          head_z=1.0, head_back=0.7, arm_rest=None):
    """The bone tree every walker shares. ``hunch`` leans the chest forward, the head lifts most of it back."""
    B = {}
    B["hips"] = b.bone("hips", None, (0, hip, 0))
    B["chest"] = b.bone("chest", B["hips"], (0, chest, 0), rest=(-hunch, 0, 0))
    B["head"] = b.bone("head", B["chest"], (0, neck, head_z), rest=(hunch * head_back, 0, 0))
    for side, n in SIDES:
        rest = (0, 0, 0) if arm_rest is None else (arm_rest[0], side * arm_rest[1], side * arm_rest[2])
        B["arm_" + n] = b.bone("arm_" + n, B["chest"], (side * shoulder, neck - 4 if arm_y is None else arm_y, 0),
                               rest=rest)
    if legs:
        for side, n in SIDES:
            B["leg_" + n] = b.bone("leg_" + n, B["hips"], (side * leg_x, -1, 0))
    last = B["hips"]
    for i in range(tails):
        at = (0, -3, -1) if i == 0 else (0, -10, -2)
        last = B["tail%d" % (i + 1)] = b.bone("tail%d" % (i + 1), last, at)
    return B


# ------------------------------------------------------------------------------------------------ paint
def sides(P):
    return P.face.dir not in ("up", "down")


def lit(b, tags=("light",), amount=0.34):
    glow(b, tags, amount)


def hems(b, tags=("cloth",), amount=0.14, rows=1):
    """The lowest row of every cloth face a tone darker: a hem."""

    @b.paint
    def _hem(P):
        if P.tag in tags and sides(P):
            P.light[-rows:, :] -= amount


def worn(b, mat, tags, seed, reach=5.0, share=0.75):
    """Dirt, rust or ash that climbs a cuboid from its lower edge: thick at the bottom row, gone ``reach`` rows up."""

    @b.paint
    def _worn(P):
        if P.tag not in tags or not sides(P):
            return
        h, w = P.ramp.shape
        up = (h - 1 - np.arange(h))[:, None].astype(float)
        P.set(hash01(np.floor(P.x), np.floor(P.y), np.floor(P.z), seed) < share * (1.0 - up / reach), mat)


def settled(b, mat, tags, seed, share=0.85, drip=0.3):
    """What lies on a thing from above (ash, moss, barnacles): its top faces, and a broken row under their edges."""

    @b.paint
    def _settled(P):
        if P.tag not in tags:
            return
        n = hash01(np.floor(P.x), np.floor(P.y), np.floor(P.z), seed)
        if P.face.dir == "up":
            P.set(n < share, mat)
        elif P.face.dir != "down":
            m = np.zeros(P.ramp.shape, dtype=bool)
            m[0, :] = n[0, :] < drip * 2.2
            if P.ramp.shape[0] > 3:
                m[1, :] = n[1, :] < drip * 0.6
            P.set(m, mat)


def rivets(b, mat, tags, every=3, row=-2):
    """A rivet every few texels along one row of a plate (second lowest by default)."""

    @b.paint
    def _rivets(P):
        if P.tag not in tags or not sides(P):
            return
        h, w = P.ramp.shape
        if h < 4 or w < 4:
            return
        m = np.zeros((h, w), dtype=bool)
        m[row, 1::every] = True
        P.set(m, mat)


def bands(b, mat, tags, period=4.0, width=1.0, axis="y", phase=0.0, faces=None):
    """Stripes across the tagged cuboids, measured in the body's own space so they run on over every edge."""

    @b.paint
    def _bands(P):
        if P.tag not in tags or (faces is not None and P.face.dir not in faces):
            return
        v = {"x": P.x, "y": P.y, "z": P.z, "xz": P.x + P.z, "xy": P.x + P.y, "yz": P.y + P.z}[axis]
        P.set(np.mod(np.floor(v + phase), period) < width, mat)


def frame(b, hunch=0.0, wide=1.0, arm=1.0, floating=False, hip=25.0, neck=19.0):
    """The first pass's bones; the sleeper still stands on them."""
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
    """What is left of the lost patrol: Council plate standing on nothing at all. Every piece hangs where a man
    wore it, with a hand's width of air between them, and the Veil's cold light stands in the gaps: at the waist,
    at the neck, in the hole that killed him. A kettle helm, a tower shield with the Council's lozenge, a spear."""
    b = Boss("mob_hollow_patrolman")
    steel, steel_d, rust, red, hide, wood, void, veil, pale, brass = ramps(
        b, "#8a96a6", "#56606e", "#9a5a34", "#9a2f2c", "#5e4430", "#6e5236", "#1d1930", "#a99cff", "#efeaff", "#c8a04a")
    B = bones(b, hip=24, chest=8, neck=20, hunch=5, shoulder=11.0, arm_y=15, head_z=0.5)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("faulds_a", (-6.2, 1.6, -4.2, 6.2, 5.0, 4.2), mat=steel, tag="plate")
    p.add("faulds_b", (-7.0, -2.2, -4.8, 7.0, 1.8, 4.8), mat=steel_d, tag="plate")
    p.add("faulds_c", (-7.8, -6.0, -5.4, 7.8, -2.0, 5.4), mat=steel, tag="plate")
    p.add("belt", (-6.6, 4.4, -4.6, 6.6, 6.0, 4.6), mat=hide, tag="trim")
    p.add("buckle", (-1.4, 3.8, 4.6, 1.4, 6.4, 5.4), mat=brass, tag="trim")
    p.add("tabard_long", (-3.8, -14.0, 5.4, 0.6, 2.0, 6.2), mat=red, tag="cloth")
    p.add("tabard_torn", (0.6, -8.0, 5.4, 3.8, 2.0, 6.2), mat=red, tag="cloth")
    p.add("tabard_back", (-3.8, -10.0, -6.2, 3.8, 2.0, -5.4), mat=red, tag="cloth")
    t = b.part("torso", B["chest"])
    t.add("cuirass_low", (-6.4, 1.0, -4.0, 6.4, 7.0, 4.4), mat=steel_d, tag="plate")
    t.add("breast", (-7.6, 6.0, -4.6, 7.6, 15.0, 5.2), mat=steel, tag="plate")
    t.add("keel", (-2.6, 7.0, 5.2, 2.6, 14.0, 6.2), mat=steel, tag="plate")
    t.add("backplate", (-6.0, 3.0, -5.6, 6.0, 13.0, -4.6), mat=steel_d, tag="plate")
    t.add("gorget", (-5.0, 15.0, -4.4, 5.0, 17.2, 4.6), mat=steel_d, tag="plate")
    t.add("collar", (-5.8, 16.6, -5.0, 5.8, 17.8, 5.2), mat=rust, tag="trim")
    t.add("inside", (-4.4, 17.8, -3.6, 4.4, 18.0, 3.8), mat=void, tag="ink")
    t.add("breach", (2.6, 7.6, 5.25, 6.4, 13.0, 5.45), mat=void, tag="ink")
    t.add("sash", (-1.5, 0.6, 5.3, 1.5, 15.4, 6.0), mat=red, tag="cloth", rot=("z", 22.5, (0, 8.0, 5.6)))
    h = b.part("head", B["head"])
    h.add("skull", (-4.8, 0.6, -4.8, 4.8, 8.0, 4.6), mat=steel, tag="plate")
    h.add("dark_in", (-3.4, 0.6, 4.55, 3.4, 6.6, 4.75), mat=void, tag="ink")
    both(h, "cheek", (3.2, 0.6, 3.6, 5.0, 5.2, 5.6), mat=steel_d, tag="plate")
    h.add("nasal", (-0.7, 2.4, 4.8, 0.7, 7.6, 5.9), mat=steel_d, tag="trim")
    h.add("brim", (-8.0, 7.0, -8.0, 8.0, 8.4, 8.0), mat=steel_d, tag="plate")
    h.add("crown", (-5.4, 8.4, -5.4, 5.4, 11.0, 5.4), mat=steel, tag="plate")
    h.add("crown_top", (-3.6, 11.0, -3.6, 3.6, 12.6, 3.6), mat=steel, tag="plate")
    h.add("ridge", (-0.8, 8.4, -6.2, 0.8, 13.4, 6.2), mat=rust, tag="trim")
    h.add("bolt", (3.0, 10.0, -0.5, 9.5, 11.0, 0.5), mat=wood, tag="trim", rot=("z", 22.5, (3.0, 10.5, 0)))
    h.add("fletch", (8.0, 9.4, -0.3, 10.4, 11.6, 0.3), mat=red, tag="trim", rot=("z", 22.5, (3.0, 10.5, 0)))
    g = b.part("glow", B["head"], bright=True)
    both(g, "eye", (1.0, 3.6, 4.7, 2.8, 4.8, 5.1), mat=veil, tag="light")
    both(g, "eye_in", (1.5, 3.9, 5.0, 2.3, 4.5, 5.25), mat=pale, tag="light")
    g.add("neck", (-1.5, -2.6, -1.5, 1.5, 0.6, 1.5), mat=veil, tag="light")
    g.add("neck_core", (-0.7, -2.2, -0.7, 0.7, 0.6, 0.7), mat=pale, tag="light", inflate=0.05)
    w = b.part("wisp", B["chest"], bright=True)
    w.add("waist", (-1.8, -4.2, -1.8, 1.8, 1.0, 1.8), mat=veil, tag="light")
    w.add("waist_core", (-0.8, -4.2, -0.8, 0.8, 1.0, 0.8), mat=pale, tag="light", inflate=0.05)
    w.add("breach", (3.2, 8.4, 5.3, 5.8, 12.2, 5.6), mat=veil, tag="light")
    w.add("breach_core", (4.0, 9.4, 5.5, 5.0, 11.2, 5.75), mat=pale, tag="light")
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "pauldron", (-3.4, -0.4, -4.2, 4.6, 3.6, 4.2), side, mat=steel, tag="plate")
        add(a, "pauldron_low", (-2.6, -3.0, -3.6, 5.4, 0.0, 3.6), side, mat=steel_d, tag="plate")
        add(a, "pauldron_rim", (-3.7, 1.6, -4.5, 4.9, 2.6, 4.5), side, mat=steel_d, tag="trim")
        add(a, "pauldron_stud", (-0.2, 3.6, -1.0, 1.8, 4.4, 1.0), side, mat=brass, tag="trim")
        add(a, "nothing", (-0.7, -9.4, -0.7, 0.7, -2.6, 0.7), side, mat=void, tag="ink")
        add(a, "couter", (-2.9, -10.8, -2.9, 2.9, -8.6, 2.9), side, mat=steel_d, tag="plate")
        add(a, "vambrace", (-2.4, -17.0, -2.4, 2.4, -10.4, 2.4), side, mat=steel, tag="plate")
        add(a, "cuff", (-3.0, -18.2, -3.0, 3.0, -16.6, 3.0), side, mat=steel_d, tag="plate")
        add(a, "gauntlet", (-2.6, -22.0, -2.6, 2.6, -18.0, 2.8), side, mat=steel_d, tag="plate")
        leg = b.part("leg_" + n, B["leg_" + n])
        add(leg, "nothing", (-0.9, -20.0, -0.9, 0.9, 0.0, 0.9), side, mat=void, tag="ink")
        add(leg, "cuisse", (-2.8, -8.6, -2.8, 2.8, 0.4, 3.0), side, mat=steel, tag="plate")
        add(leg, "poleyn", (-2.4, -12.4, -1.4, 2.4, -9.6, 3.8), side, mat=steel_d, tag="plate")
        add(leg, "greave", (-2.5, -20.0, -2.5, 2.5, -12.4, 2.7), side, mat=steel, tag="plate")
        add(leg, "sabaton", (-2.8, -23.0, -2.8, 2.8, -20.0, 5.2), side, mat=steel_d, tag="plate")
        add(leg, "toe", (-2.0, -23.0, 5.2, 2.0, -21.4, 6.6), side, mat=steel, tag="plate")
    sh = b.get("arm_l")
    sh.add("shield", (-5.6, -27.0, 3.2, 5.6, -9.0, 4.6), mat=red, tag="shield")
    sh.add("shield_top", (-5.6, -9.0, 3.2, 2.0, -3.0, 4.6), mat=red, tag="shield")
    sh.add("rim_top", (-6.0, -3.4, 3.0, 2.4, -2.2, 4.8), mat=steel_d, tag="trim")
    sh.add("rim_bite", (2.0, -9.4, 3.0, 6.0, -8.2, 4.8), mat=steel_d, tag="trim")
    sh.add("rim_low", (-6.0, -27.8, 3.0, 6.0, -26.6, 4.8), mat=steel_d, tag="trim")
    sh.add("boss", (-1.6, -17.0, 4.6, 1.6, -13.8, 5.8), mat=steel, tag="trim")
    sp = b.get("arm_r")
    sp.add("shaft", (-0.7, -20.4, -13.0, 0.7, -19.0, 19.0), mat=wood, tag="trim")
    sp.add("socket", (-1.0, -20.7, 17.0, 1.0, -18.7, 20.0), mat=steel_d, tag="trim")
    sp.add("blade", (-1.7, -20.1, 20.0, 1.7, -19.3, 25.5), mat=steel, tag="plate")
    sp.add("tip", (-0.9, -20.1, 25.5, 0.9, -19.3, 28.0), mat=steel, tag="plate")
    sp.add("pennant", (-0.3, -25.6, 12.0, 0.3, -20.4, 17.0), mat=red, tag="cloth")
    sp.add("pennant_tail", (-0.3, -28.0, 12.0, 0.3, -25.6, 14.4), mat=red, tag="cloth")
    rivets(b, steel_d, ("plate",), every=3)
    worn(b, rust, ("plate",), 11, reach=2.0, share=0.2)
    worn(b, void, ("cloth",), 5, reach=3.0, share=0.6)
    hems(b)
    lit(b)

    @b.paint
    def _lozenge(P):
        # the Council's lozenge, pale on the red of the shield and half scratched away
        if P.tag != "shield" or P.face.dir != "south":
            return
        d = np.abs(P.x - 11.0) + np.abs(P.y - 31.0) * 0.6
        P.set((d < 3.6) & (d > 1.6) & (hash01(np.floor(P.x), np.floor(P.y), 0, 3) < 0.8), pale)
    return b


def toll_slinger():
    """A scavenger of the King's Road who still collects the toll: half a man's height, bent under a loot sack,
    arms to his ankles. A pointed hood whose tail ends in a coin, a mask of road leather with a long nose, the toll
    box of the gate hung on his chest, and a sling."""
    b = Boss("mob_toll_slinger")
    ochre, stripe, leather, leather_d, dark, stone, coin, rope, skin, sack, ember, hot = ramps(
        b, "#c2963a", "#7e3b26", "#6a4a30", "#44301f", "#2a2421", "#8f8c84", "#f0c648", "#b09a68", "#8a7460",
        "#b7a57c", "#ffb04a", "#fff0c0")
    B = bones(b, hip=17, chest=6, neck=15.5, hunch=18, shoulder=8.4, arm_y=11.5, leg_x=3.4, head_z=2.0)
    B["sack"] = b.bone("sack", B["chest"], (0, 11.0, -4.0))
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("hips", (-5.0, -2.4, -3.4, 5.0, 5.0, 3.4), mat=leather_d, tag="ink")
    p.add("sash", (-5.6, 2.4, -4.0, 5.6, 5.4, 4.0), mat=stripe, tag="sash")
    for i, x in enumerate((-4.6, -2.2, 0.2, 2.6)):
        p.add("coin%d" % i, (x, 2.9, 4.0, x + 1.8, 4.9, 4.5), mat=coin, tag="coin")
    p.add("pouch", (-8.6, -4.2, -2.4, -4.8, 2.4, 3.2), mat=leather, tag="trim")
    p.add("pouch_stones", (-8.0, 2.4, -1.6, -5.4, 3.6, 2.4), mat=stone, tag="stone")
    p.add("rag", (-2.8, -9.0, 3.4, 2.8, 2.6, 4.2), mat=ochre, tag="cloth")
    t = b.part("torso", B["chest"])
    t.add("ribs", (-5.4, 0.0, -3.2, 5.4, 13.0, 3.4), mat=dark, tag="ink")
    t.add("poncho_a", (-6.4, 9.0, -4.2, 6.4, 14.4, 4.4), mat=ochre, tag="cloth")
    t.add("poncho_b", (-7.8, 5.0, -4.8, 7.8, 9.2, 5.0), mat=ochre, tag="cloth")
    t.add("poncho_c", (-9.0, 1.6, -5.2, 9.0, 5.2, 5.4), mat=ochre, tag="poncho")
    t.add("poncho_tip", (-3.0, -2.0, 4.6, 3.0, 1.8, 5.4), mat=ochre, tag="poncho")
    t.add("box", (-3.6, 2.4, 5.4, 3.6, 8.4, 9.4), mat=leather, tag="box")
    t.add("box_lid", (-4.0, 8.4, 5.0, 4.0, 9.6, 9.8), mat=leather_d, tag="trim")
    t.add("slot", (-2.0, 9.6, 6.9, 2.0, 9.8, 7.7), mat=dark, tag="ink")
    t.add("box_coin", (-1.4, 4.0, 9.4, 1.4, 6.8, 9.8), mat=coin, tag="coin")
    both(t, "box_strap", (2.8, 9.6, 4.4, 3.8, 14.6, 5.6), mat=rope, tag="trim")
    h = b.part("head", B["head"])
    h.add("skull", (-4.6, 0.0, -4.4, 4.6, 8.4, 4.4), mat=dark, tag="ink")
    h.add("mask", (-5.0, 0.4, 3.6, 5.0, 7.4, 5.2), mat=leather, tag="mask")
    h.add("nose", (-1.2, 1.4, 5.2, 1.2, 4.4, 8.4), mat=leather_d, tag="trim")
    h.add("nose_tip", (-0.8, 1.0, 8.4, 0.8, 3.0, 10.6), mat=leather_d, tag="trim")
    both(h, "socket", (0.8, 4.0, 5.15, 3.6, 6.4, 5.3), mat=dark, tag="ink")
    h.add("hood", (-5.6, 2.0, -5.6, 5.6, 9.6, 3.6), mat=ochre, tag="cloth")
    h.add("hood_brow", (-5.8, 7.6, 3.6, 5.8, 9.8, 6.0), mat=ochre, tag="poncho")
    h.add("hood_a", (-4.6, 9.6, -5.4, 4.6, 12.8, 3.4), mat=ochre, tag="cloth")
    h.add("hood_b", (-3.4, 12.8, -5.6, 3.4, 16.0, 1.4), mat=ochre, tag="cloth")
    h.add("hood_c", (-2.2, 16.0, -6.4, 2.2, 19.0, -1.2), mat=ochre, tag="cloth")
    h.add("hood_d", (-1.4, 18.0, -9.6, 1.4, 20.4, -4.4), mat=ochre, tag="cloth")
    h.add("hood_e", (-1.0, 14.0, -11.0, 1.0, 19.0, -9.0), mat=stripe, tag="cloth")
    h.add("hood_coin", (-1.5, 10.8, -11.6, 1.5, 14.0, -8.6), mat=coin, tag="coin")
    g = b.part("glow", B["head"], bright=True)
    both(g, "eye", (1.4, 4.4, 5.25, 3.0, 6.0, 5.6), mat=ember, tag="light")
    both(g, "eye_in", (1.9, 4.8, 5.5, 2.5, 5.6, 5.75), mat=hot, tag="light")
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "upper", (-1.8, -9.0, -1.8, 1.8, 1.5, 1.8), side, mat=rope, tag="wrap")
        add(a, "fore", (-1.5, -18.0, -1.5, 1.5, -9.0, 1.5), side, mat=skin, tag="skin")
        add(a, "wrist", (-1.8, -17.6, -1.8, 1.8, -15.0, 1.8), side, mat=rope, tag="wrap")
        add(a, "hand", (-2.1, -21.6, -2.1, 2.1, -18.0, 2.3), side, mat=skin, tag="skin")
        leg = b.part("leg_" + n, B["leg_" + n])
        add(leg, "trouser", (-2.9, -9.0, -2.9, 2.9, 1.0, 3.1), side, mat=leather_d, tag="ink")
        add(leg, "shin", (-2.1, -13.4, -2.1, 2.1, -9.0, 2.3), side, mat=rope, tag="wrap")
        add(leg, "foot", (-2.6, -16.0, -2.6, 2.6, -13.4, 5.0), side, mat=leather, tag="trim")
        add(leg, "toe", (-1.8, -15.0, 5.0, 1.8, -13.4, 6.6), side, mat=leather, tag="trim")
    sl = b.get("arm_r")
    sl.add("cord_a", (-1.3, -29.4, 0.0, -0.7, -21.0, 0.6), mat=rope, tag="trim")
    sl.add("cord_b", (0.7, -29.4, 0.0, 1.3, -21.0, 0.6), mat=rope, tag="trim")
    sl.add("cradle", (-1.9, -31.6, -1.4, 1.9, -29.4, 2.0), mat=leather_d, tag="trim")
    sl.add("stone", (-1.3, -31.0, -0.9, 1.3, -28.6, 1.5), mat=stone, tag="stone")
    s = b.part("sack", B["sack"])
    s.add("bag", (-6.4, -9.0, -9.4, 6.4, 3.0, 0.0), mat=sack, tag="sack")
    s.add("bag_low", (-5.0, -11.4, -8.4, 5.0, -9.0, -1.0), mat=sack, tag="sack")
    s.add("neck", (-2.6, 3.0, -6.8, 2.6, 6.4, -2.6), mat=sack, tag="sack")
    s.add("tie", (-3.0, 2.4, -7.2, 3.0, 3.8, -2.2), mat=rope, tag="trim")
    s.add("patch", (-3.0, -6.0, -9.6, 1.6, -1.4, -9.2), mat=stripe, tag="trim")
    s.add("pan", (6.4, -8.0, -7.6, 7.2, -2.0, -1.6), mat=stone, tag="stone")
    s.add("pan_grip", (6.4, -2.0, -5.2, 7.2, 2.4, -4.0), mat=stone, tag="stone")
    bands(b, leather_d, ("wrap",), period=3, width=1, axis="y")
    bands(b, leather_d, ("box",), period=4, width=1, axis="x", faces=("south",))
    worn(b, leather_d, ("poncho", "sack"), 5, reach=2.0, share=0.35)
    hems(b, ("cloth", "poncho", "sack"))
    lit(b)

    @b.paint
    def _trim(P):
        # the poncho's border: one row of the road's red a little above every lower edge, and stitches on the mask
        if P.tag == "poncho" and sides(P) and P.ramp.shape[0] >= 3:
            P.ramp[-2, :] = stripe
        if P.tag == "mask" and P.face.dir == "south":
            P.set((np.abs(P.x) < 0.5) & (np.mod(np.floor(P.y), 2) == 0), leather_d)
            P.light[-2:, :] -= 0.1
    return b


def wall_crawler():
    """The wall came alive where it was cracked: a crab of wall stones round a rusted anchor chain, that still
    carries its stretch of battlement, three merlons and the stick of a pennant. Two pincers of broken coping, the
    left one twice the right, six stone legs, a moss beard under its belly, eyes of Veil light on chain stalks."""
    b = Boss("mob_wall_crawler")
    stone, stone_d, mortar, moss, chain, lichen, veil, pale, red, wood = ramps(
        b, "#8f8c84", "#63615c", "#b4ad9c", "#5f7a40", "#6b4a34", "#93ad62", "#a99cff", "#efeaff", "#9a2f2c", "#6e5236")
    b.size, b.scale_ref = 1.0, 1.0
    B = {}
    B["hips"] = b.bone("hips", None, (0, 10, 0))
    B["chest"] = b.bone("chest", B["hips"], (0, 2, 2))
    B["head"] = b.bone("head", B["chest"], (0, 2, 9))
    for side, n in SIDES:
        B["arm_" + n] = b.bone("arm_" + n, B["chest"], (side * 9.0, 1, 6), rest=(0, side * 30, side * -20))
        B["leg_" + n] = b.bone("leg_" + n, B["hips"], (side * 8.0, 0, -3), rest=(0, side * -25, side * -30))
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("back_stone", (-8.4, -2.4, -10.2, 8.4, 4.6, 0.4), mat=stone, tag="stone")
    p.add("back_course", (-7.4, 4.6, -9.4, 7.4, 6.4, -0.4), mat=stone_d, tag="stone")
    p.add("chain", (-1.4, 6.4, -11.0, 1.4, 8.2, 1.0), mat=chain, tag="chain")
    p.add("chain_end", (-1.0, 2.0, -12.6, 1.0, 7.4, -10.6), mat=chain, tag="chain")
    p.add("beard", (-5.0, -5.6, -7.0, 5.0, -2.4, 0.0), mat=moss, tag="moss")
    p.add("beard_low", (-3.0, -7.6, -5.0, 2.0, -5.6, -1.0), mat=moss, tag="moss")
    both(p, "merlon", (4.6, 6.4, -8.8, 8.0, 10.6, -5.2), mat=stone, tag="stone")
    p.add("stick", (-0.5, 8.2, -6.6, 0.5, 19.0, -5.6), mat=wood, tag="trim")
    p.add("pennant", (0.5, 14.6, -6.3, 6.0, 18.4, -5.9), mat=red, tag="cloth")
    p.add("pennant_tail", (6.0, 15.8, -6.3, 8.4, 18.4, -5.9), mat=red, tag="cloth")
    t = b.part("torso", B["chest"])
    t.add("front_stone", (-9.2, -3.6, -1.6, 9.2, 4.4, 8.6), mat=stone, tag="stone")
    t.add("course", (-8.2, 4.4, -1.0, 8.2, 6.4, 7.8), mat=stone_d, tag="stone")
    t.add("merlon_l", (4.8, 6.4, 3.4, 8.2, 11.0, 7.4), mat=stone, tag="stone")
    t.add("merlon_m", (-1.7, 6.4, 3.4, 1.7, 11.0, 7.4), mat=stone, tag="stone")
    t.add("merlon_r", (-8.2, 6.4, 3.4, -4.8, 9.4, 7.4), mat=stone, tag="stone")
    t.add("crack", (-0.6, -3.6, 8.5, 0.6, 4.2, 8.8), mat=stone_d, tag="ink")
    t.add("link", (-1.4, 6.0, -2.6, 1.4, 8.2, 3.0), mat=chain, tag="chain")
    h = b.part("head", B["head"])
    h.add("brow", (-6.4, -1.2, -1.0, 6.4, 3.0, 3.6), mat=stone_d, tag="stone")
    h.add("jaw", (-5.0, -4.4, -0.6, 5.0, -1.6, 3.2), mat=stone, tag="stone")
    for i, x in enumerate((-4.2, -1.8, 0.6, 3.0)):
        h.add("tooth%d" % i, (x, -1.8, 2.6, x + 1.2, -0.6, 3.5), mat=mortar, tag="trim")
    both(h, "stalk", (2.6, 3.0, 0.4, 3.8, 7.4, 1.6), mat=chain, tag="chain")
    g = b.part("glow", B["head"], bright=True)
    both(g, "eye", (2.0, 7.2, -0.2, 4.4, 9.6, 2.2), mat=veil, tag="light")
    both(g, "eye_in", (2.7, 7.9, 2.1, 3.7, 8.9, 2.5), mat=pale, tag="light")
    for side, n in SIDES:
        k = 1.0 if side > 0 else 0.62          # the left pincer is the big one
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "arm", (-1.9, -1.9, 0.0, 1.9, 1.9, 8.0), side, mat=stone_d, tag="stone")
        add(a, "wrist", (-2.6 * k, -2.6 * k, 7.0, 2.6 * k, 2.8 * k, 10.0), side, mat=stone, tag="stone")
        add(a, "claw_hi", (-3.2 * k, 0.4, 10.0, 2.8 * k, 4.4 * k, 10.0 + 9.0 * k), side, mat=stone, tag="stone")
        add(a, "claw_lo", (-2.6 * k, -3.6 * k, 10.0, 2.2 * k, -0.2, 10.0 + 6.6 * k), side, mat=stone_d, tag="stone")
        add(a, "claw_tip", (-1.8 * k, 1.0, 10.0 + 9.0 * k, 1.4 * k, 3.4 * k, 10.0 + 11.6 * k), side, mat=mortar,
            tag="trim")
        leg = b.part("leg_" + n, B["leg_" + n])
        for i, z in enumerate((5.4, 0.0, -5.4)):
            add(leg, "leg%d_up" % i, (0.0, -1.0, z - 1.2, 8.0, 1.6, z + 1.2), side, mat=stone_d, tag="stone",
                rot=("z", 22.5, (0.0, 0.0, z)))
            add(leg, "leg%d_knee" % i, (6.4, 1.6, z - 1.5, 9.4, 4.6, z + 1.5), side, mat=stone, tag="stone")
            add(leg, "leg%d_dn" % i, (7.6, -9.8, z - 1.0, 9.6, 2.0, z + 1.0), side, mat=stone, tag="stone")
            add(leg, "leg%d_toe" % i, (7.2, -10.4, z - 1.3, 10.8, -8.8, z + 1.3), side, mat=mortar, tag="trim")
    settled(b, lichen, ("stone",), 21, share=0.55, drip=0.25)
    hems(b, ("cloth", "moss"))
    lit(b)

    @b.paint
    def _courses(P):
        # laid stone: a mortar line every fourth row, the upright joints staggered from course to course
        if P.tag != "stone" or not sides(P):
            return
        row = np.floor(P.y / 4.0)
        along = P.x if P.face.dir in ("north", "south") else P.z
        joint = np.mod(np.floor(along) + 3 * np.mod(row, 2), 6) == 0
        P.set((np.mod(np.floor(P.y), 4) == 0) | joint, mortar)
    return b


def lampwretch():
    """One of the King's Road aether lamps that walked off: the lantern itself, on the two legs of its bracket,
    with its own post still riveted to its back and bent over it like a shepherd's crook. A face of soot on the
    glass, the flame guttering behind it. When it is hurt it swells; when it dies it bursts."""
    b = Boss("mob_lampwretch")
    b.size, b.scale_ref = 1.1, 1.0
    iron, iron_d, frame_, flame, core, soot, verd, stone = ramps(
        b, "#44544e", "#262e2b", "#557565", "#ffb04a", "#fff2c8", "#1c1a19", "#6aa58a", "#8f8c84")
    B = bones(b, hip=22, chest=2, neck=15, legs=True, leg_x=3.6)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("yoke", (-5.0, -1.6, -5.0, 5.0, 0.6, 5.0), mat=iron, tag="iron")
    p.add("yoke_low", (-3.6, -3.2, -3.6, 3.6, -1.6, 3.6), mat=iron_d, tag="iron")
    both(p, "hip", (3.4, -3.0, -1.5, 5.6, 0.0, 1.5), mat=iron_d, tag="iron")
    # its own post, up its back and over its head; the end it broke off at trails behind
    p.add("post", (-1.1, -2.0, -8.2, 1.1, 27.0, -6.0), mat=iron, tag="post")
    p.add("post_clamp_a", (-1.6, 3.0, -8.6, 1.6, 5.0, -5.0), mat=verd, tag="iron")
    p.add("post_clamp_b", (-1.6, 15.0, -8.6, 1.6, 17.0, -5.0), mat=verd, tag="iron")
    p.add("post_bend", (-1.1, 27.0, -8.2, 1.1, 29.2, -3.0), mat=iron, tag="post",
          rot=("x", -22.5, (0.0, 27.0, -7.1)))
    p.add("crook", (-1.1, 28.8, -4.4, 1.1, 31.0, 3.4), mat=iron, tag="post")
    p.add("crook_tip", (-1.1, 25.6, 1.4, 1.1, 29.0, 3.4), mat=iron_d, tag="post")
    p.add("stump", (-1.1, -9.0, -8.2, 1.1, -2.0, -6.0), mat=iron_d, tag="post", rot=("x", -22.5, (0.0, -2.0, -7.1)))
    p.add("kerb", (-2.4, -12.4, -12.4, 2.4, -8.6, -8.4), mat=stone, tag="stone", rot=("x", -22.5, (0.0, -2.0, -7.1)))
    t = b.part("torso", B["chest"])
    t.add("sill", (-5.2, -0.6, -5.2, 5.2, 0.8, 5.2), mat=iron_d, tag="iron")
    for x in (-5.0, 3.8):
        for z in (-5.0, 3.8):
            t.add("post%d%d" % (int(x), int(z)), (x, 0.8, z, x + 1.2, 13.0, z + 1.2), mat=frame_, tag="iron")
    t.add("rail", (-5.4, 12.6, -5.4, 5.4, 14.0, 5.4), mat=verd, tag="iron")
    # the roof is a part of its own (it sits on the chest bone: a lamp does not turn its roof to look at you)
    t = b.part("head", B["chest"])
    t.add("eave", (-7.0, 14.0, -7.0, 7.0, 15.4, 7.0), mat=iron, tag="roof")
    t.add("roof_a", (-5.4, 15.4, -5.4, 5.4, 17.4, 5.4), mat=iron, tag="roof")
    t.add("roof_b", (-3.6, 17.4, -3.6, 3.6, 19.2, 3.6), mat=iron, tag="roof")
    t.add("vent", (-1.6, 19.2, -1.6, 1.6, 21.4, 1.6), mat=iron_d, tag="iron")
    t.add("ring", (-0.5, 21.4, -1.6, 0.5, 24.0, 1.6), mat=verd, tag="iron")
    # the glass is what glows: a lit pane on every side, soot eyes and a crack of a mouth on the front one
    g = b.part("glow", B["chest"], bright=True)
    g.add("glass_f", (-3.8, 0.8, 4.0, 3.8, 12.6, 4.6), mat=flame, tag="glass")
    g.add("glass_b", (-3.8, 0.8, -4.6, 3.8, 12.6, -4.0), mat=flame, tag="glass")
    g.add("glass_l", (4.0, 0.8, -3.8, 4.6, 12.6, 3.8), mat=flame, tag="glass")
    g.add("glass_r", (-4.6, 0.8, -3.8, -4.0, 12.6, 3.8), mat=flame, tag="glass")
    g.add("wick", (-0.9, 1.2, 4.55, 0.9, 4.4, 4.7), mat=core, tag="light")
    g.add("tip", (-0.5, 4.4, 4.55, 0.5, 6.0, 4.7), mat=core, tag="light")
    g.add("eye_l", (0.7, 8.6, 4.6, 3.3, 9.8, 4.8), mat=soot, tag="ink", rot=("z", -22.5, (2.0, 9.2, 4.7)))
    g.add("eye_r", (-3.3, 8.6, 4.6, -0.7, 9.8, 4.8), mat=soot, tag="ink", rot=("z", 22.5, (-2.0, 9.2, 4.7)))
    g.add("mouth", (-3.0, 2.6, 4.6, 3.0, 3.4, 4.8), mat=soot, tag="ink")
    for i, x in enumerate((-2.4, -0.4, 1.6)):
        g.add("fang%d" % i, (x, 3.4, 4.6, x + 0.8, 4.4, 4.8), mat=soot, tag="ink")
    for side, n in SIDES:
        leg = b.part("leg_" + n, B["leg_" + n])
        add(leg, "thigh", (-1.0, -9.0, -1.0, 1.0, 1.0, 1.0), side, mat=iron, tag="iron", rot=("x", 22.5, (0, 0, 0)))
        add(leg, "knee", (-1.5, -9.6, -5.0, 1.5, -6.8, -2.2), side, mat=verd, tag="iron")
        add(leg, "shin", (-0.9, -21.0, -4.3, 0.9, -8.3, -2.5), side, mat=iron, tag="iron",
            rot=("x", -22.5, (0, -8.3, -3.4)))
        add(leg, "foot", (-1.9, -21.0, -1.0, 1.9, -19.6, 5.4), side, mat=iron_d, tag="iron")
        add(leg, "spur", (-0.7, -21.0, -3.4, 0.7, -20.0, -1.0), side, mat=iron_d, tag="iron")
        add(leg, "toe_out", (1.9, -21.0, 1.6, 3.4, -20.0, 4.6), side, mat=iron_d, tag="iron")
    worn(b, verd, ("post", "roof"), 7, reach=5.0, share=0.5)
    lit(b)

    @b.paint
    def _smudge(P):
        if P.tag == "glass":
            P.light[:2, :] -= 0.22
            P.light[-1:, :] -= 0.12
    return b


# ================================================================================================ deep waste
def _ash_warden(sid, captain):
    """A knight of the Council's last watch, grown huge in the ash: no neck, the great helm sunk between shoulders
    like doors, fists at his knees, the ash of the waste lying on him like snow. He swings the toll gate's own bar,
    red and white, by its counterweight. The captain (third tier) wears horns, and burns behind his grate."""
    b = Boss(sid)
    b.size, b.scale_ref = (1.12, 1.0) if captain else (1.04, 1.0)
    plate, plate_d, mail, ash, red, white, wood, void, ember, hot, gold = ramps(
        b, "#3c3d44", "#222228", "#2e2a2c", "#c2bcb2", "#7c2620", "#d9d3c6", "#5e4430", "#120f10", "#ff8a2a",
        "#ffe09a", "#c8982e")
    trim = gold if captain else plate_d
    B = bones(b, hip=24, chest=10, neck=16, hunch=10, shoulder=15.0, arm_y=13, leg_x=5.0, head_z=2.0, head_back=0.9)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("waist", (-6.6, -2.0, -4.4, 6.6, 9.0, 4.4), mat=mail, tag="mail")
    p.add("faulds", (-8.0, -5.0, -5.4, 8.0, 2.4, 5.4), mat=plate, tag="plate")
    p.add("belt", (-8.4, 2.0, -5.8, 8.4, 4.4, 5.8), mat=trim, tag="trim")
    p.add("tabard", (-4.2, -18.0, 5.4, 4.2, 2.0, 6.4), mat=red, tag="cloth")
    p.add("tabard_rip", (-0.8, -18.0, 5.3, 1.6, -9.0, 6.5), mat=void, tag="ink")
    p.add("tabard_back", (-4.2, -14.0, -6.4, 4.2, 2.0, -5.4), mat=red, tag="cloth")
    t = b.part("torso", B["chest"])
    t.add("barrel", (-10.0, 0.0, -5.6, 10.0, 11.0, 6.0), mat=plate, tag="plate")
    t.add("chest", (-11.6, 9.0, -6.6, 11.6, 17.0, 6.6), mat=plate, tag="plate")
    t.add("collar", (-6.8, 17.0, -6.2, 6.8, 19.6, 6.6), mat=plate_d, tag="plate")
    t.add("collar_rim", (-7.2, 19.0, -6.6, 7.2, 20.2, 7.0), mat=trim, tag="trim")
    t.add("grate", (-4.6, 1.6, 6.0, 4.6, 9.0, 6.6), mat=void, tag="grate")
    t.add("grate_frame", (-5.4, 8.6, 5.8, 5.4, 10.0, 7.0), mat=trim, tag="trim")
    t.add("grate_sill", (-5.4, 0.6, 5.8, 5.4, 2.0, 7.0), mat=trim, tag="trim")
    t.add("cape", (-9.4, -13.0, -8.0, 9.4, 16.0, -6.6), mat=red, tag="cape")
    t.add("cape_a", (-9.4, -20.0, -8.0, -4.6, -13.0, -6.6), mat=red, tag="cape")
    t.add("cape_b", (-1.6, -17.0, -8.0, 3.4, -13.0, -6.6), mat=red, tag="cape")
    t.add("cape_c", (6.0, -22.0, -8.0, 9.4, -13.0, -6.6), mat=red, tag="cape")
    h = b.part("head", B["head"])
    h.add("helm", (-5.6, -2.4, -5.6, 5.6, 9.0, 5.8), mat=plate, tag="plate")
    h.add("helm_top", (-6.0, 9.0, -6.0, 6.0, 10.4, 6.2), mat=plate_d, tag="plate")
    h.add("slit", (-4.6, 4.2, 5.8, 4.6, 5.8, 6.2), mat=void, tag="ink")
    h.add("nasal", (-0.8, -1.0, 5.8, 0.8, 8.6, 6.6), mat=trim, tag="trim")
    h.add("brow", (-5.2, 5.8, 5.8, 5.2, 7.0, 6.5), mat=trim, tag="trim")
    for i, x in enumerate((-3.8, -2.2, 1.4, 3.0)):
        h.add("breath%d" % i, (x, 0.6, 5.8, x + 0.8, 3.0, 6.1), mat=void, tag="ink")
    if captain:
        both(h, "horn", (5.6, 5.0, -1.6, 9.6, 7.6, 1.6), mat=ash, tag="horn")
        both(h, "horn_up", (7.8, 7.6, -1.3, 10.0, 13.0, 1.3), mat=ash, tag="horn")
        both(h, "horn_tip", (8.6, 13.0, -0.9, 9.8, 16.0, 0.9), mat=white, tag="horn")
        h.add("crest", (-1.0, 10.4, -6.0, 1.0, 13.0, 5.0), mat=gold, tag="trim")
    g = b.part("glow", B["head"], bright=True)
    both(g, "eye", (1.2, 4.4, 6.0, 4.2, 5.6, 6.4), mat=hot if captain else ember, tag="light")
    if captain:
        g.add("plume_a", (-0.7, 13.0, -5.0, 0.7, 16.0, 3.0), mat=ember, tag="light")
        g.add("plume_b", (-0.7, 16.0, -4.0, 0.7, 18.4, 0.0), mat=ember, tag="light")
        g.add("plume_c", (-0.5, 14.0, -3.0, 0.5, 16.6, 1.0), mat=hot, tag="light", inflate=0.3)
        sg = b.part("seams", B["chest"], bright=True)
        sg.add("fire", (-4.4, 2.0, 6.1, 4.4, 8.6, 6.75), mat=ember, tag="fire")
        sg.add("fire_hot", (-2.4, 2.0, 6.2, 2.4, 5.6, 6.85), mat=hot, tag="fire")
        sg.add("seam", (-11.7, 12.4, -6.7, 11.7, 13.4, 6.7), mat=ember, tag="light")
        both(sg, "seam_side", (10.05, 1.0, -2.0, 10.25, 9.0, 2.0), mat=ember, tag="light")
    for side, n in SIDES:
        big = side > 0
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "pauldron", (-5.4, -2.4, -6.8, 6.8, 4.6, 6.8), side, mat=plate, tag="plate")
        add(a, "pauldron_top", (-4.0, 4.6, -5.4, 6.2, 7.2, 5.4), side, mat=plate_d, tag="plate")
        add(a, "pauldron_rim", (-5.8, -3.2, -7.2, 7.2, -1.8, 7.2), side, mat=trim, tag="trim")
        if big:
            add(a, "fin", (2.6, 7.2, -4.4, 4.6, 12.6, 4.4), side, mat=plate_d, tag="plate")
            add(a, "fin_tip", (2.9, 12.6, -2.6, 4.3, 15.0, 2.6), side, mat=plate_d, tag="plate")
        else:
            add(a, "stud", (-0.6, 7.2, -1.6, 2.6, 8.8, 1.6), side, mat=trim, tag="trim")
        add(a, "upper", (-3.2, -11.0, -3.4, 3.6, -2.4, 3.4), side, mat=mail, tag="mail")
        add(a, "bracer", (-3.9, -21.0, -4.0, 4.3, -10.6, 4.2), side, mat=plate, tag="plate")
        add(a, "bracer_rim", (-4.3, -12.0, -4.4, 4.7, -10.4, 4.6), side, mat=trim, tag="trim")
        add(a, "fist", (-4.2, -26.6, -4.2, 4.6, -21.0, 4.8), side, mat=plate_d, tag="plate")
        leg = b.part("leg_" + n, B["leg_" + n])
        add(leg, "thigh", (-3.6, -10.0, -3.6, 3.6, 1.0, 3.8), side, mat=mail, tag="mail")
        add(leg, "knee", (-3.2, -12.0, 2.0, 3.2, -8.0, 5.4), side, mat=trim, tag="trim")
        add(leg, "greave", (-3.9, -19.0, -3.9, 3.9, -9.6, 4.2), side, mat=plate, tag="plate")
        add(leg, "boot", (-4.3, -23.0, -4.3, 4.3, -18.6, 6.6), side, mat=plate_d, tag="plate")
    hm = b.get("arm_r")
    hm.add("beam", (-1.6, -25.4, -10.0, 1.6, -22.2, 23.0), mat=white, tag="bar")
    hm.add("weight", (-3.8, -27.8, 23.0, 3.8, -19.8, 31.0), mat=plate_d, tag="weight")
    hm.add("weight_band", (-4.1, -28.1, 25.6, 4.1, -19.5, 27.6), mat=trim, tag="trim")
    hm.add("hinge", (-2.2, -26.0, -12.4, 2.2, -21.6, -10.0), mat=plate_d, tag="weight")
    bands(b, red, ("bar",), period=8, width=4, axis="z")
    bands(b, plate_d, ("mail",), period=2, width=1, axis="y")
    bands(b, plate_d, ("grate",), period=2, width=1, axis="x")
    if captain:
        bands(b, void, ("fire",), period=2, width=1, axis="x", phase=1.0)
    if captain:
        rivets(b, gold, ("plate",), every=4)
    settled(b, ash, ("plate", "weight", "cape", "horn"), 17, share=0.9, drip=0.32)
    worn(b, void, ("cloth", "cape"), 5, reach=4.0, share=0.7)
    hems(b, ("cloth", "cape"))
    lit(b, ("light", "fire"))
    return b


def ash_warden():
    return _ash_warden("mob_ash_warden", False)


def ash_warden_t3():
    return _ash_warden("mob_ash_warden_t3", True)


def veil_choir():
    """One of the Hanging Saint's following: an empty choir robe that floats, wide as a bell at the hem and torn to
    ribbons there, a lantern where the face was, deep in a pointed hood, and a halo of Veil light behind it. Hanging
    sleeves, hands round a hymn book it throws page by page, and the two ends of its stole trailing after it."""
    b = Boss("mob_veil_choir")
    robe, robe_d, white, brass, veil, pale, book, ink = ramps(
        b, "#5a3f8a", "#34264f", "#e2dcec", "#c8982e", "#a99cff", "#f4efff", "#e8e0c8", "#1e1a24")
    B = bones(b, hip=27, chest=7, neck=17, hunch=6, shoulder=8.6, arm_y=13, legs=False, tails=2)
    B["cape"] = b.bone("cape", B["chest"], (0, 14.0, -5.0))
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("robe", (-6.6, -4.0, -4.8, 6.6, 7.0, 4.8), mat=robe, tag="cloth")
    p.add("rope", (-7.0, 4.2, -5.2, 7.0, 5.8, 5.2), mat=brass, tag="trim")
    p.add("knot", (2.0, -3.0, 5.2, 3.6, 4.2, 6.0), mat=brass, tag="trim")
    t = b.part("torso", B["chest"])
    t.add("robe", (-6.6, 0.0, -4.2, 6.6, 14.0, 4.2), mat=robe, tag="cloth")
    t.add("surplice", (-7.2, 4.0, -4.6, 7.2, 14.4, 4.6), mat=white, tag="white")
    t.add("mantle", (-8.0, 11.0, -5.6, 8.0, 15.0, 5.0), mat=robe_d, tag="cloth")
    both(t, "stole", (2.2, -1.0, 4.6, 4.0, 14.6, 5.2), mat=brass, tag="stole")
    h = b.part("head", B["head"])
    h.add("cowl", (-5.6, -1.0, -5.6, 5.6, 9.0, 3.0), mat=robe_d, tag="cloth")
    both(h, "cowl_side", (4.0, -1.0, 3.0, 5.6, 9.0, 6.4), mat=robe_d, tag="cloth")
    h.add("cowl_top", (-5.6, 8.0, 3.0, 5.6, 10.0, 6.8), mat=robe_d, tag="cloth")
    h.add("cowl_dark", (-4.0, -0.6, 2.0, 4.0, 8.0, 3.2), mat=ink, tag="ink")
    h.add("hood_a", (-4.6, 9.0, -5.2, 4.6, 12.4, 4.6), mat=robe_d, tag="cloth")
    h.add("hood_b", (-3.0, 12.4, -5.0, 3.0, 15.6, 1.6), mat=robe_d, tag="cloth")
    h.add("hood_c", (-1.8, 15.6, -5.0, 1.8, 18.6, -1.0), mat=robe_d, tag="cloth")
    h.add("hood_d", (-1.0, 18.6, -5.4, 1.0, 21.6, -3.0), mat=robe, tag="cloth")
    h.add("lamp_base", (-3.0, -0.4, 3.0, 3.0, 0.8, 6.0), mat=brass, tag="trim")
    h.add("lamp_cap", (-3.0, 6.8, 3.0, 3.0, 8.0, 6.0), mat=brass, tag="trim")
    both(h, "lamp_bar", (2.2, 0.8, 5.2, 3.0, 6.8, 6.0), mat=brass, tag="trim")
    g = b.part("glow", B["head"], bright=True)
    g.add("light", (-2.2, 0.8, 3.2, 2.2, 6.8, 5.8), mat=veil, tag="light")
    g.add("core", (-1.2, 2.0, 5.6, 1.2, 5.6, 6.1), mat=pale, tag="light")
    halo = (-4.2, 15.6, -7.8, 4.2, 17.4, -6.8)
    centre = (0.0, 6.0, -7.3)
    g.add("halo_t", halo, mat=pale, tag="light")
    g.add("halo_b", (-4.2, -5.4, -7.8, 4.2, -3.6, -6.8), mat=pale, tag="light")
    both(g, "halo_s", (9.6, 1.8, -7.8, 11.4, 10.2, -6.8), mat=pale, tag="light")
    for i, deg in enumerate((45, -45)):
        g.add("halo_d%d" % i, halo, mat=veil, tag="light", rot=("z", deg, centre))
        g.add("halo_e%d" % i, (-4.2, -5.4, -7.8, 4.2, -3.6, -6.8), mat=veil, tag="light", rot=("z", deg, centre))
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "sleeve", (-2.6, -9.0, -2.6, 2.6, 2.0, 2.6), side, mat=robe, tag="cloth")
        add(a, "fore", (-2.4, -11.6, -2.0, 2.4, -6.6, 8.0), side, mat=robe, tag="cloth")
        add(a, "hang", (-2.8, -18.0, 3.0, 2.8, -11.6, 8.4), side, mat=robe, tag="sleeve")
        add(a, "hang_tip", (-2.2, -21.0, 5.0, 2.2, -18.0, 8.2), side, mat=robe, tag="sleeve")
        add(a, "lining", (-3.0, -12.2, 7.6, 3.0, -6.0, 8.8), side, mat=white, tag="white")
        add(a, "hollow", (-2.0, -11.2, 8.7, 2.0, -7.0, 9.0), side, mat=ink, tag="ink")
    a = b.get("arm_l")
    a.add("book_l", (-8.6, -8.4, 9.6, -3.8, -7.4, 15.6), mat=book, tag="page", rot=("z", 22.5, (-8.6, -7.9, 12.6)))
    a.add("book_r", (-13.4, -8.4, 9.6, -8.6, -7.4, 15.6), mat=book, tag="page", rot=("z", -22.5, (-8.6, -7.9, 12.6)))
    a.add("book_spine", (-9.2, -9.4, 9.2, -8.0, -7.6, 16.0), mat=robe_d, tag="trim")
    q = b.part("tail1", B["tail1"])
    q.add("bell", (-8.2, -11.0, -6.0, 8.2, 2.0, 5.6), mat=robe, tag="cloth")
    q.add("apron", (-3.4, -11.0, 5.6, 3.4, 2.0, 6.2), mat=white, tag="white")
    q = b.part("tail2", B["tail2"])
    q.add("bell", (-9.8, -8.0, -5.4, 9.8, 1.0, 7.8), mat=robe, tag="cloth")
    q.add("hem", (-10.2, -9.6, -5.8, 10.2, -7.6, 8.2), mat=white, tag="hemband")
    for i, (x, w, ln, z) in enumerate(((-9.6, 3.0, 7.0, 3.0), (-5.4, 2.4, 4.6, 6.4), (-1.6, 3.2, 8.4, 5.6),
                                       (3.2, 2.2, 5.4, 6.6), (6.6, 3.0, 7.6, 2.0), (-7.0, 2.6, 6.0, -5.0),
                                       (-1.0, 2.8, 9.0, -5.4), (4.6, 3.0, 5.0, -4.6))):
        q.add("ribbon%d" % i, (x, -9.6 - ln, z, x + w, -9.6, z + 1.2), mat=robe if i % 2 else robe_d, tag="cloth")
    c = b.part("cape", B["cape"])
    both(c, "tail", (3.0, -26.0, -1.0, 5.6, 0.0, 0.0), mat=white, tag="white")
    both(c, "tail_end", (2.6, -30.0, -1.2, 6.0, -26.0, 0.2), mat=brass, tag="stole")
    both(c, "tail_fringe", (3.0, -32.0, -1.0, 5.6, -30.0, 0.0), mat=white, tag="white")
    bands(b, veil, ("hemband",), period=4, width=2, axis="xz")
    bands(b, robe_d, ("stole",), period=5, width=1, axis="y")
    worn(b, veil, ("sleeve",), 3, reach=3.0, share=0.5)
    hems(b, ("cloth", "white", "sleeve"))
    lit(b, ("light", "page"), 0.3)

    @b.paint
    def _folds(P):
        # the robe falls in folds: every third column of the bell a tone darker
        if P.tag == "cloth" and sides(P) and P.bone in ("tail1", "tail2", "hips"):
            along = P.x if P.face.dir in ("north", "south") else P.z
            P.light[np.mod(np.floor(along), 4) == 0] -= 0.12
    return b


# ================================================================================================ crypt
def crypt_sexton():
    """The crypt's gravedigger, still at work and bent double under it: a coffin roped to his back, taller than he
    is. A wide hat with a grave candle stuck to its brim, a skull under a neckcloth, a long coat, a shovel held like
    a pike and a grave lamp swinging from the other hand on its chain."""
    b = Boss("mob_crypt_sexton")
    coat, coat_d, dirt, bone, iron, wood, wood_d, lamp, pale, scarf, void = ramps(
        b, "#3a4c44", "#1f2a26", "#6b563c", "#ddd6c0", "#62696c", "#5a3e2a", "#3a271b", "#9fe08a", "#ecffdc",
        "#7a3a34", "#0f1412")
    B = bones(b, hip=23, chest=7, neck=17, hunch=30, shoulder=9.0, arm_y=13, leg_x=3.6, head_z=2.0, head_back=0.85)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("waist", (-5.8, -2.0, -3.4, 5.8, 7.0, 3.4), mat=coat_d, tag="ink")
    p.add("coat_back", (-6.4, -17.0, -4.8, 6.4, 5.0, -3.0), mat=coat, tag="cloth")
    both(p, "coat_side", (5.0, -15.0, -3.0, 6.4, 5.0, 2.0), mat=coat, tag="cloth")
    p.add("belt", (-6.6, 3.0, -5.0, 6.6, 5.0, 4.0), mat=wood_d, tag="trim")
    t = b.part("torso", B["chest"])
    t.add("coat", (-6.8, 0.0, -4.0, 6.8, 15.0, 4.2), mat=coat, tag="cloth")
    t.add("mantle", (-8.2, 10.4, -5.0, 8.2, 14.6, 5.0), mat=coat_d, tag="cloth")
    t.add("collar", (-5.6, 14.0, -4.6, 5.6, 17.4, 3.2), mat=coat_d, tag="cloth")
    t.add("rope_a", (-1.0, -0.4, 4.2, 1.0, 15.4, 5.0), mat=iron, tag="chain", rot=("z", 22.5, (0, 7.5, 4.6)))
    t.add("rope_b", (-1.0, -0.4, 4.2, 1.0, 15.4, 5.0), mat=iron, tag="chain", rot=("z", -22.5, (0, 7.5, 4.6)))
    t.add("lock", (-1.6, 6.0, 4.8, 1.6, 9.0, 5.8), mat=iron, tag="trim")
    # the coffin: narrow at the feet, widest at the shoulders, narrow again at the head; its lid faces backwards
    for i, (w, y0, y1) in enumerate(((4.0, -9.0, -3.0), (5.4, -3.0, 5.0), (6.8, 5.0, 14.0), (5.6, 14.0, 19.0),
                                     (4.2, 19.0, 23.0))):
        t.add("coffin%d" % i, (-w, y0, -11.6, w, y1, -5.0), mat=wood, tag="coffin")
    t.add("cross_v", (-0.9, -2.0, -12.3, 0.9, 20.0, -11.6), mat=bone, tag="pale")
    t.add("cross_h", (-3.8, 11.6, -12.3, 3.8, 13.4, -11.6), mat=bone, tag="pale")
    t.add("band_a", (-7.1, 8.4, -11.9, 7.1, 9.8, -4.7), mat=iron, tag="trim")
    t.add("band_b", (-5.7, -1.0, -11.9, 5.7, 0.4, -4.7), mat=iron, tag="trim")
    h = b.part("head", B["head"])
    h.add("skull", (-4.2, 0.0, -4.2, 4.2, 8.6, 4.2), mat=bone, tag="pale")
    h.add("jaw", (-3.2, -1.8, -2.0, 3.2, 0.4, 4.0), mat=bone, tag="pale")
    h.add("scarf", (-4.8, -2.6, -4.6, 4.8, 2.2, 4.8), mat=scarf, tag="cloth")
    both(h, "socket", (0.7, 3.8, 4.1, 3.5, 6.6, 4.35), mat=void, tag="ink")
    h.add("nose", (-0.6, 2.6, 4.1, 0.6, 3.8, 4.35), mat=void, tag="ink")
    h.add("brim", (-9.0, 8.2, -9.0, 9.0, 9.6, 9.0), mat=coat_d, tag="hat")
    h.add("crown", (-5.0, 9.6, -5.0, 5.0, 13.6, 5.0), mat=coat_d, tag="hat")
    h.add("crown_top", (-4.2, 13.6, -4.6, 3.4, 16.2, 3.6), mat=coat_d, tag="hat")
    h.add("band", (-5.2, 9.6, -5.2, 5.2, 11.0, 5.2), mat=scarf, tag="trim")
    h.add("candle", (5.4, 9.6, 5.0, 7.2, 12.4, 6.8), mat=bone, tag="pale")
    h.add("wax", (5.0, 9.6, 4.6, 7.6, 10.2, 7.2), mat=bone, tag="pale")
    g = b.part("glow", B["head"], bright=True)
    both(g, "eye", (1.5, 4.6, 4.3, 2.7, 5.8, 4.55), mat=lamp, tag="light")
    g.add("flame", (5.8, 12.4, 5.4, 6.8, 14.6, 6.4), mat=lamp, tag="light")
    g.add("flame_tip", (6.0, 14.6, 5.6, 6.6, 15.8, 6.2), mat=pale, tag="light")
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "sleeve", (-2.3, -11.0, -2.3, 2.3, 1.5, 2.3), side, mat=coat, tag="cloth")
        add(a, "fore", (-2.0, -19.0, -2.0, 2.0, -11.0, 2.0), side, mat=coat_d, tag="cloth")
        add(a, "cuff", (-2.5, -19.4, -2.5, 2.5, -17.4, 2.5), side, mat=coat, tag="cloth")
        add(a, "hand", (-1.8, -22.4, -1.8, 1.8, -19.4, 2.0), side, mat=bone, tag="pale")
        leg = b.part("leg_" + n, B["leg_" + n])
        add(leg, "skirt", (-3.4, -15.0, -3.0, 3.2, 1.6, 4.0), side, mat=coat, tag="cloth")
        add(leg, "shin", (-2.0, -19.0, -2.0, 2.0, -14.0, 2.2), side, mat=coat_d, tag="ink")
        add(leg, "boot", (-2.6, -22.0, -2.6, 2.6, -18.6, 5.0), side, mat=dirt, tag="trim")
    la = b.get("arm_l")
    la.add("chain", (-0.4, -27.4, 0.2, 0.4, -22.4, 1.0), mat=iron, tag="chain")
    la.add("lamp_cap", (-2.6, -28.6, -2.0, 2.6, -27.4, 3.2), mat=iron, tag="trim")
    la.add("lamp_foot", (-2.6, -35.6, -2.0, 2.6, -34.4, 3.2), mat=iron, tag="trim")
    for x in (-2.4, 1.6):
        for z in (-1.8, 2.2):
            la.add("lamp_bar%d%d" % (int(x), int(z)), (x, -34.4, z, x + 0.8, -28.6, z + 0.8), mat=iron, tag="trim")
    lf = b.part("lamp", B["arm_l"], bright=True)
    lf.add("flame", (-1.6, -34.4, -1.0, 1.6, -29.6, 2.2), mat=lamp, tag="light")
    lf.add("wick", (-0.7, -33.6, 2.0, 0.7, -30.8, 2.5), mat=pale, tag="light")
    sh = b.get("arm_r")
    sh.add("haft", (-0.8, -21.6, -13.0, 0.8, -20.0, 14.0), mat=wood, tag="trim")
    sh.add("grip", (-2.4, -21.6, -14.6, 2.4, -20.0, -13.0), mat=wood_d, tag="trim")
    sh.add("neck", (-1.2, -21.9, 12.0, 1.2, -19.7, 15.0), mat=iron, tag="trim")
    sh.add("blade", (-3.2, -21.3, 15.0, 3.2, -20.3, 21.0), mat=iron, tag="blade")
    sh.add("blade_tip", (-2.0, -21.3, 21.0, 2.0, -20.3, 23.4), mat=iron, tag="blade")
    bands(b, wood_d, ("coffin",), period=4, width=1, axis="x", faces=("north", "south"))
    bands(b, coat_d, ("chain",), period=2, width=1, axis="y")
    worn(b, dirt, ("cloth", "coffin", "blade"), 9, reach=3.0, share=0.4)
    hems(b, ("cloth", "hat"))
    lit(b)
    return b


def bone_reliquary():
    """A reliquary shrine that tore itself off the crypt wall and floats: a gilt house lined with red, the saint's
    skull inside it turning to watch whoever comes, ribs clasped round it, rib arms reaching out of its sides, four
    candles burning blue on its roof, the spine it hung by trailing under it with the censer still on the end."""
    b = Boss("mob_bone_reliquary")
    gold, gold_d, bone, bone_d, wood, velvet, soul, pale, void, wax = ramps(
        b, "#d2a63e", "#8a6524", "#ddd6c0", "#a8a088", "#4a3424", "#8a1f2e", "#7fd0ff", "#e8f8ff", "#140f12",
        "#efe6cc")
    B = bones(b, hip=27, chest=4, neck=6, shoulder=9.6, arm_y=9, legs=False, tails=2, head_z=0.5,
              arm_rest=(0, 0, 26))
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("plinth", (-6.6, 0.0, -5.0, 6.6, 3.0, 5.0), mat=gold_d, tag="gold")
    p.add("plinth_low", (-5.0, -2.2, -3.8, 5.0, 0.0, 3.8), mat=gold, tag="gold")
    p.add("boss", (-2.0, -3.6, -2.0, 2.0, -2.2, 2.0), mat=gold_d, tag="gold")
    t = b.part("torso", B["chest"])
    t.add("back", (-6.0, 0.0, -4.8, 6.0, 17.0, -3.4), mat=wood, tag="ink")
    both(t, "wall", (5.0, 0.0, -4.8, 6.2, 17.0, 4.4), mat=gold_d, tag="gold")
    t.add("lining", (-5.0, 0.0, -3.4, 5.0, 17.0, -3.0), mat=velvet, tag="velvet")
    t.add("cushion", (-5.0, -0.4, -3.0, 5.0, 1.2, 4.4), mat=velvet, tag="velvet")
    t.add("lintel", (-6.8, 16.4, -5.4, 6.8, 18.4, 5.4), mat=gold, tag="gold")
    both(t, "column", (4.6, 0.6, 3.8, 6.4, 16.4, 5.4), mat=gold, tag="column")
    t.add("eave", (-7.8, 18.4, -6.2, 7.8, 20.0, 6.2), mat=gold_d, tag="gold")
    t.add("roof_a", (-6.0, 20.0, -4.8, 6.0, 22.4, 4.8), mat=gold, tag="roof")
    t.add("roof_b", (-4.0, 22.4, -3.4, 4.0, 24.6, 3.4), mat=gold, tag="roof")
    t.add("roof_c", (-2.0, 24.6, -2.0, 2.0, 26.6, 2.0), mat=gold_d, tag="roof")
    t.add("cross_v", (-0.7, 26.6, -0.7, 0.7, 33.4, 0.7), mat=gold, tag="gold")
    t.add("cross_h", (-2.6, 29.6, -0.7, 2.6, 31.0, 0.7), mat=gold, tag="gold")
    for i, y in enumerate((2.6, 7.2, 11.8)):
        both(t, "rib%d" % i, (6.2, y, -3.6, 8.4, y + 1.6, 6.6), mat=bone, tag="pale")
        both(t, "rib%d_hook" % i, (4.4, y, 6.6, 8.4, y + 1.6, 7.8), mat=bone_d, tag="pale")
    for i, (x, z) in enumerate(((5.6, 3.8), (-7.2, 3.8), (5.6, -5.4), (-7.2, -5.4))):
        t.add("candle%d" % i, (x, 20.0, z, x + 1.6, 23.0 + (i % 2) * 1.4, z + 1.6), mat=wax, tag="pale")
    h = b.part("head", B["head"])
    h.add("skull", (-3.4, -2.4, -2.6, 3.4, 5.0, 3.6), mat=bone, tag="pale")
    h.add("jaw", (-2.6, -4.6, -1.6, 2.6, -2.2, 3.4), mat=bone_d, tag="pale")
    both(h, "socket", (0.5, 0.2, 3.5, 2.9, 3.0, 3.75), mat=void, tag="ink")
    h.add("nose", (-0.5, -1.2, 3.5, 0.5, 0.0, 3.75), mat=void, tag="ink")
    h.add("circlet", (-3.7, 3.6, -2.9, 3.7, 5.2, 3.9), mat=gold, tag="gold")
    h.add("circlet_peak", (-1.0, 5.2, 2.6, 1.0, 6.8, 3.9), mat=gold, tag="gold")
    g = b.part("glow", B["head"], bright=True)
    both(g, "eye", (1.0, 0.8, 3.6, 2.4, 2.4, 3.95), mat=soul, tag="light")
    cf = b.part("candles", B["chest"], bright=True)
    for i, (x, z) in enumerate(((5.6, 3.8), (-7.2, 3.8), (5.6, -5.4), (-7.2, -5.4))):
        top = 23.0 + (i % 2) * 1.4
        cf.add("flame%d" % i, (x + 0.3, top, z + 0.3, x + 1.3, top + 2.4, z + 1.3), mat=soul, tag="light")
        cf.add("tip%d" % i, (x + 0.5, top + 2.4, z + 0.5, x + 1.1, top + 3.6, z + 1.1), mat=pale, tag="light")
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "upper", (-1.1, -11.0, -1.1, 1.1, 1.0, 1.1), side, mat=bone, tag="pale")
        add(a, "elbow", (-1.7, -12.6, -1.7, 1.7, -10.0, 1.7), side, mat=bone_d, tag="pale")
        add(a, "fore", (-1.0, -12.2, 0.0, 1.0, -10.4, 10.0), side, mat=bone, tag="pale")
        add(a, "palm", (-2.2, -13.0, 10.0, 2.2, -9.8, 11.6), side, mat=bone_d, tag="pale")
        for i, x in enumerate((-2.2, -0.5, 1.2)):
            add(a, "finger%d" % i, (x, -16.6, 10.8, x + 1.0, -13.0, 11.8), side, mat=bone, tag="pale")
    q = b.part("tail1", B["tail1"])
    q.add("vertebra_a", (-1.6, -4.4, -1.6, 1.6, 0.6, 1.6), mat=bone, tag="pale")
    q.add("wing_a", (-3.2, -2.8, -0.8, 3.2, -1.2, 0.8), mat=bone_d, tag="pale")
    q.add("vertebra_b", (-1.3, -9.6, -1.3, 1.3, -5.0, 1.3), mat=bone, tag="pale")
    q.add("wing_b", (-2.6, -8.0, -0.7, 2.6, -6.6, 0.7), mat=bone_d, tag="pale")
    q = b.part("tail2", B["tail2"])
    q.add("vertebra_c", (-1.1, -4.4, -1.1, 1.1, 0.0, 1.1), mat=bone, tag="pale")
    q.add("chain", (-0.4, -6.4, -0.4, 0.4, -4.4, 0.4), mat=gold_d, tag="gold")
    q.add("censer_cap", (-1.6, -7.6, -1.6, 1.6, -6.4, 1.6), mat=gold, tag="gold")
    q.add("censer", (-2.6, -11.6, -2.6, 2.6, -7.6, 2.6), mat=gold_d, tag="censer")
    q.add("censer_foot", (-1.4, -12.8, -1.4, 1.4, -11.6, 1.4), mat=gold, tag="gold")
    bands(b, gold_d, ("column",), period=4, width=1, axis="y")
    bands(b, gold_d, ("roof",), period=2, width=1, axis="x", faces=("north", "south"))
    bands(b, gold_d, ("roof",), period=2, width=1, axis="z", faces=("west", "east"))
    bands(b, void, ("censer",), period=2, width=1, axis="xz", faces=("north", "south", "west", "east"))
    worn(b, bone_d, ("pale",), 13, reach=2.0, share=0.5)
    lit(b)

    @b.paint
    def _quilt(P):
        # the velvet is quilted: a diamond of darker stitches
        if P.tag == "velvet" and P.face.dir == "south":
            P.light[(np.mod(np.floor(P.x + P.y), 4) == 0) | (np.mod(np.floor(P.x - P.y), 4) == 0)] -= 0.14
    return b


# ================================================================================================ Mining Isle deep
def lost_collier():
    """A miner the deep kept, and is still taking: short, broad, a coal-grey beard to his belt, and half of him
    gone to ore. A hump of it over his back and right shoulder with crystals standing out of it that glow, the right
    arm one long boulder he swings like a club. The lamp on his helmet still burns; the pick drags from his left hand."""
    b = Boss("mob_lost_collier")
    blue, blue_d, shirt, skin, beard, tin, brass, hide, wood, iron, ore, ore_d, vein, teal, pale, lamp = ramps(
        b, "#4f6690", "#33425e", "#a89c88", "#4a403c", "#c4c2ba", "#8e969a", "#c8982e", "#5a4030", "#6e5236",
        "#62696c", "#5b5560", "#3c3842", "#e0b64e", "#58e0cc", "#e4fff8", "#ffd66a")
    B = bones(b, hip=19, chest=7, neck=15, hunch=14, shoulder=10.6, arm_y=11.5, leg_x=4.2, head_z=1.5)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("waist", (-6.6, -2.0, -4.0, 6.6, 6.0, 4.2), mat=blue, tag="overall")
    p.add("belt", (-7.0, 3.0, -4.4, 7.0, 5.0, 4.6), mat=hide, tag="trim")
    p.add("buckle", (-1.4, 2.6, 4.6, 1.4, 5.4, 5.2), mat=brass, tag="trim")
    p.add("flask", (4.6, -3.0, 2.4, 7.8, 2.6, 5.0), mat=tin, tag="trim")
    t = b.part("torso", B["chest"])
    t.add("shirt", (-7.6, 0.0, -4.4, 7.6, 14.0, 4.6), mat=shirt, tag="shirt")
    t.add("bib", (-4.6, 0.0, 4.6, 4.6, 9.0, 5.3), mat=blue, tag="overall")
    both(t, "brace", (2.8, 9.0, 4.6, 4.4, 14.2, 5.3), mat=blue_d, tag="overall")
    both(t, "button", (3.0, 7.4, 5.3, 4.2, 8.6, 5.7), mat=brass, tag="trim")
    t.add("hump_a", (-9.6, 4.0, -9.4, 3.4, 16.0, -3.0), mat=ore, tag="ore")
    t.add("hump_b", (-11.4, 10.0, -7.4, -3.0, 19.0, 2.4), mat=ore, tag="ore")
    t.add("hump_c", (-7.4, 16.0, -8.4, -0.6, 21.6, -2.0), mat=ore_d, tag="ore")
    t.add("hump_d", (-2.0, 8.0, -11.0, 5.0, 14.0, -8.0), mat=ore_d, tag="ore")
    h = b.part("head", B["head"])
    h.add("face", (-4.4, 0.0, -4.2, 4.4, 7.6, 4.2), mat=skin, tag="skin")
    h.add("nose", (-1.3, 2.2, 4.2, 1.3, 4.8, 6.0), mat=skin, tag="skin")
    h.add("beard_a", (-5.2, -5.0, 1.6, 5.2, 2.4, 5.4), mat=beard, tag="beard")
    h.add("beard_b", (-3.8, -9.0, 2.4, 3.8, -5.0, 5.2), mat=beard, tag="beard")
    h.add("beard_c", (-2.2, -12.0, 3.0, 2.2, -9.0, 4.8), mat=beard, tag="beard")
    both(h, "moustache", (0.4, 1.4, 5.2, 4.6, 2.8, 6.2), mat=beard, tag="beard")
    both(h, "whisker", (4.4, -2.0, -1.4, 5.4, 4.2, 3.4), mat=beard, tag="beard")
    h.add("helmet", (-5.2, 7.0, -5.2, 5.2, 10.4, 5.2), mat=tin, tag="tin")
    h.add("brim", (-6.2, 6.6, -6.2, 6.2, 7.6, 7.2), mat=tin, tag="tin")
    h.add("ridge", (-1.0, 10.4, -4.8, 1.0, 11.6, 4.8), mat=tin, tag="tin")
    h.add("lamp_box", (-2.2, 7.2, 5.2, 2.2, 11.0, 7.4), mat=brass, tag="trim")
    h.add("lamp_hood", (-2.6, 10.6, 5.0, 2.6, 11.8, 8.4), mat=brass, tag="trim")
    g = b.part("glow", B["head"], bright=True)
    g.add("lamp", (-1.5, 7.8, 7.4, 1.5, 10.2, 8.0), mat=lamp, tag="light")
    g.add("lamp_core", (-0.7, 8.4, 7.9, 0.7, 9.6, 8.25), mat=pale, tag="light")
    both(g, "eye", (1.3, 4.8, 4.15, 3.1, 6.0, 4.45), mat=pale, tag="light")
    c = b.part("crystals", B["chest"], bright=True)
    c.add("spike_a", (-9.4, 19.0, -5.4, -6.6, 28.0, -2.6), mat=teal, tag="crystal", rot=("z", 22.5, (-8.0, 19.0, -4.0)))
    c.add("spike_b", (-5.2, 21.6, -6.8, -3.0, 29.6, -4.6), mat=teal, tag="crystal")
    c.add("spike_c", (-1.4, 14.0, -12.4, 1.2, 21.0, -9.8), mat=teal, tag="crystal", rot=("x", -22.5, (0.0, 14.0, -11.0)))
    c.add("spike_d", (-13.4, 14.0, -3.4, -11.0, 20.0, -1.0), mat=teal, tag="crystal", rot=("z", 45, (-11.4, 14.0, -2.2)))
    c.add("spike_e", (-8.4, 16.0, -11.0, -6.2, 22.0, -8.8), mat=teal, tag="crystal",
          rot=("x", -22.5, (-7.3, 16.0, -9.4)))
    c.add("bud_a", (1.0, 13.0, -10.4, 3.0, 16.6, -9.0), mat=teal, tag="crystal")
    a = b.part("arm_l", B["arm_l"])
    a.add("sleeve", (-2.6, -9.0, -2.6, 2.6, 1.5, 2.6), mat=shirt, tag="shirt")
    a.add("roll", (-2.9, -10.2, -2.9, 2.9, -8.2, 2.9), mat=shirt, tag="shirt")
    a.add("fore", (-2.3, -17.0, -2.3, 2.3, -10.0, 2.3), mat=skin, tag="skin")
    a.add("glove", (-2.7, -21.4, -2.7, 2.7, -16.4, 2.9), mat=hide, tag="trim")
    a.add("haft", (-0.8, -19.8, -8.0, 0.8, -18.2, 12.0), mat=wood, tag="trim")
    a.add("pick", (-0.9, -23.0, 10.0, 0.9, -15.0, 12.4), mat=iron, tag="tin")
    a.add("pick_up", (-0.8, -15.0, 8.0, 0.8, -13.0, 11.6), mat=iron, tag="tin")
    a.add("pick_dn", (-0.8, -25.0, 8.0, 0.8, -23.0, 11.6), mat=iron, tag="tin")
    r = b.part("arm_r", B["arm_r"])
    r.add("shoulder", (-4.4, -3.0, -3.8, 3.6, 3.4, 3.8), mat=ore, tag="ore")
    r.add("upper", (-3.4, -10.0, -3.0, 3.0, -3.0, 3.0), mat=ore_d, tag="ore")
    r.add("fore", (-4.6, -18.0, -4.0, 3.8, -10.0, 4.2), mat=ore, tag="ore")
    r.add("fist", (-6.2, -27.0, -5.2, 5.2, -18.0, 5.8), mat=ore, tag="ore")
    r.add("knuckle_a", (-7.2, -24.0, -2.0, -6.2, -20.0, 3.0), mat=ore_d, tag="ore")
    r.add("knuckle_b", (-3.0, -28.4, -3.0, 3.0, -27.0, 4.0), mat=ore_d, tag="ore")
    r.add("shard_a", (-5.4, -19.6, 5.8, -3.4, -15.0, 7.4), mat=teal, tag="crystal")
    r.add("shard_b", (0.6, -25.0, 5.8, 2.6, -21.0, 7.6), mat=teal, tag="crystal")
    for side, n in SIDES:
        leg = b.part("leg_" + n, B["leg_" + n])
        add(leg, "overall", (-3.0, -9.0, -3.0, 3.0, 1.0, 3.2), side, mat=blue, tag="overall")
        add(leg, "patch", (-2.0, -7.6, 3.2, 1.6, -3.6, 3.6), side, mat=blue_d, tag="trim")
        add(leg, "boot", (-3.3, -17.0, -3.3, 3.3, -8.6, 3.6), side, mat=hide, tag="boot")
        add(leg, "cap", (-3.5, -18.0, -3.5, 3.5, -15.4, 6.2), side, mat=iron, tag="tin")
    speckle(b, vein, 0.045, 17, tags=("ore",), cell=1.0)
    worn(b, ore_d, ("overall", "shirt"), 5, reach=3.0, share=0.4)
    bands(b, hide, ("boot",), period=3, width=1, axis="y")
    lit(b, ("light", "crystal"), 0.3)

    @b.paint
    def _facets(P):
        # a crystal is lit from its tip: the top third pale, one edge dark
        if P.tag == "crystal" and sides(P):
            hgt = P.ramp.shape[0]
            P.ramp[: max(1, hgt // 3), :] = pale
            P.light[:, -1] -= 0.2
        if P.tag == "beard" and sides(P):
            P.light[np.mod(np.floor(P.x + 0.5), 2) == 0] -= 0.1
    return b


def slag_tosser():
    """A furnace hand who climbed into his stove and never came out: the pot belly IS the stove, its door a grate
    with the fire behind it, the pipe still on its back and taller than he is. A small head under a smith's mask on
    top, two short legs under it, and a ladle as long as himself, full of slag."""
    b = Boss("mob_slag_tosser")
    iron, iron_d, rust, hide, hide_d, skin, brass, void, slag, hot = ramps(
        b, "#514a48", "#2c2827", "#a8552c", "#7a5230", "#4a3020", "#75625a", "#c8982e", "#120e0d", "#ff7a22",
        "#ffe08a")
    B = bones(b, hip=15, chest=5, neck=18, hunch=5, shoulder=11.6, arm_y=14.5, leg_x=4.6, head_z=1.0)
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("base", (-7.2, -1.0, -6.2, 7.2, 5.0, 6.4), mat=iron_d, tag="iron")
    p.add("ash_pan", (-5.4, -2.6, -4.6, 5.4, -1.0, 5.0), mat=rust, tag="rust")
    p.add("apron", (-4.6, -9.0, 6.4, 4.6, 3.6, 7.2), mat=hide, tag="apron")
    p.add("burn", (-1.8, -9.0, 6.3, 1.0, -5.4, 7.3), mat=void, tag="ink")
    t = b.part("torso", B["chest"])
    t.add("belly_low", (-8.2, 0.0, -7.2, 8.2, 4.0, 7.4), mat=iron, tag="iron")
    t.add("belly", (-9.6, 4.0, -8.2, 9.6, 13.0, 8.6), mat=iron, tag="iron")
    t.add("belly_top", (-8.2, 13.0, -7.2, 8.2, 17.0, 7.4), mat=iron, tag="iron")
    t.add("lid", (-8.8, 17.0, -7.8, 8.8, 18.4, 8.0), mat=rust, tag="rust")
    t.add("door", (-5.2, 4.4, 8.6, 5.2, 12.8, 9.2), mat=rust, tag="rust")
    t.add("door_dark", (-4.0, 5.4, 9.1, 4.0, 11.8, 9.3), mat=void, tag="ink")
    t.add("latch", (5.2, 7.6, 8.8, 6.8, 9.6, 10.0), mat=brass, tag="trim")
    both(t, "band", (9.6, 7.6, -6.0, 10.2, 9.6, 6.4), mat=rust, tag="rust")
    t.add("pipe", (3.0, 18.4, -6.6, 6.8, 31.0, -2.8), mat=iron_d, tag="pipe")
    t.add("pipe_collar", (2.6, 23.0, -7.0, 7.2, 24.6, -2.4), mat=rust, tag="rust")
    t.add("pipe_cap", (2.0, 31.0, -7.6, 7.8, 32.4, -1.8), mat=rust, tag="rust")
    t.add("pipe_cone", (3.4, 32.4, -6.2, 6.4, 34.2, -3.2), mat=iron_d, tag="pipe")
    h = b.part("head", B["head"])
    h.add("skull", (-3.8, 0.0, -3.8, 3.8, 6.8, 3.8), mat=skin, tag="skin")
    h.add("cap", (-4.2, 5.4, -4.2, 4.2, 8.2, 4.0), mat=hide, tag="apron")
    both(h, "flap", (3.8, 0.6, -3.0, 4.8, 5.4, 1.6), mat=hide, tag="apron")
    h.add("mask", (-4.4, 0.0, 3.8, 4.4, 7.2, 5.0), mat=iron, tag="iron")
    h.add("mask_chin", (-3.0, -2.0, 3.8, 3.0, 0.0, 5.0), mat=iron_d, tag="iron")
    h.add("slit", (-3.4, 3.6, 4.95, 3.4, 5.2, 5.15), mat=void, tag="ink")
    both(h, "lens", (0.8, 3.8, 5.05, 3.0, 5.0, 5.3), mat=slag, tag="light")
    for i, x in enumerate((-2.4, -0.4, 1.6)):
        h.add("vent%d" % i, (x, 0.8, 4.95, x + 0.8, 2.4, 5.15), mat=void, tag="ink")
    g = b.part("glow", B["chest"], bright=True)
    g.add("fire", (-3.8, 5.6, 9.2, 3.8, 11.6, 9.7), mat=slag, tag="fire")
    g.add("fire_hot", (-2.2, 5.6, 9.3, 2.2, 8.6, 9.8), mat=hot, tag="fire")
    g.add("seam", (-8.3, 16.2, -7.3, 8.3, 17.0, 7.5), mat=slag, tag="light")
    g.add("pipe_glow", (3.6, 34.2, -6.0, 6.2, 34.6, -3.4), mat=slag, tag="light")
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "upper", (-2.6, -9.0, -2.6, 2.6, 1.5, 2.6), side, mat=skin, tag="skin")
        add(a, "bracer", (-2.9, -17.0, -2.9, 2.9, -9.0, 2.9), side, mat=hide, tag="apron")
        add(a, "mitt", (-3.3, -21.8, -3.3, 3.3, -16.6, 3.5), side, mat=hide_d, tag="trim")
        leg = b.part("leg_" + n, B["leg_" + n])
        add(leg, "trouser", (-3.0, -8.0, -3.0, 3.0, 1.0, 3.2), side, mat=hide_d, tag="trim")
        add(leg, "boot", (-3.4, -14.0, -3.4, 3.4, -7.6, 3.8), side, mat=iron_d, tag="iron")
        add(leg, "toe", (-3.4, -14.0, 3.8, 3.4, -11.6, 6.2), side, mat=iron, tag="iron")
    la = b.get("arm_r")
    la.add("rod", (-0.7, -20.2, -8.0, 0.7, -18.8, 22.0), mat=iron_d, tag="pipe")
    la.add("rod_ring", (-1.3, -20.8, -10.0, 1.3, -18.2, -8.0), mat=rust, tag="rust")
    la.add("cup", (-3.2, -22.6, 22.0, 3.2, -18.4, 28.4), mat=iron_d, tag="pipe")
    la.add("cup_rim", (-3.6, -18.8, 21.6, 3.6, -17.8, 28.8), mat=rust, tag="rust")
    lg = b.part("slag", B["arm_r"], bright=True)
    lg.add("slag", (-2.6, -18.4, 22.6, 2.6, -17.5, 27.8), mat=slag, tag="light")
    lg.add("slag_hot", (-1.4, -18.0, 23.8, 1.4, -17.3, 26.6), mat=hot, tag="light")
    lg.add("drip", (2.2, -23.6, 27.4, 3.4, -19.0, 28.6), mat=slag, tag="light")
    bands(b, void, ("fire",), period=2, width=1, axis="x", phase=1.0)
    rivets(b, rust, ("iron",), every=4)
    worn(b, rust, ("iron", "pipe"), 7, reach=2.0, share=0.22)
    worn(b, void, ("apron",), 5, reach=3.0, share=0.5)
    lit(b, ("light", "fire"))
    return b


# ================================================================================================ fishing
def _lattice(P, tag, cell=3):
    """A net: only every third row and column of the tagged cuboid is there at all."""
    if P.tag != tag:
        return
    along = P.x if P.face.dir in ("north", "south", "up", "down") else P.z
    up = P.z if P.face.dir in ("up", "down") else P.y
    hole = (np.mod(np.floor(along), cell) != 0) & (np.mod(np.floor(up), cell) != 0)
    P.face.img[hole] = 0
    P.face.locked[hole] = True


def _dock_dredger(sid, deep):
    """A dock worker the harbour took and gave back. On the shallow grounds: a yellow oilskin, a bucket jammed on
    his head with the kelp hanging out from under it, a peg leg, a net with its floats over his shoulders, and an
    anchor carried like a club. The one from the deep grounds wears black and a copper diving helmet with its port
    still lit from inside, the hose torn off, and has grown a lure."""
    b = Boss(sid)
    if deep:
        coat, coat_d, skin, skin_d, kelp, wood, iron, rope, cork, eye, pale, metal, metal_d, void = ramps(
            b, "#243a48", "#15242e", "#8fb0a8", "#5a7a76", "#2c5a3a", "#3e3226", "#3a4246", "#6a6248", "#a8452e",
            "#5ff0d0", "#e0fff6", "#b86a3c", "#4f8a78", "#0c1416")
    else:
        coat, coat_d, skin, skin_d, kelp, wood, iron, rope, cork, eye, pale, metal, metal_d, void = ramps(
            b, "#d8b030", "#a07c1e", "#6f9a88", "#44695c", "#4f8a3a", "#6e5236", "#6a7276", "#b8a474", "#d8562e",
            "#9ff0ff", "#f0ffff", "#9aa4a8", "#6a7276", "#0c1416")
    B = bones(b, hip=24, chest=8, neck=18, hunch=8, shoulder=10.0, arm_y=14, leg_x=3.8)
    B["cape"] = b.bone("cape", B["chest"], (0, 15.0, -4.8))
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("waist", (-6.0, -2.0, -3.6, 6.0, 7.0, 3.6), mat=wood, tag="trouser")
    p.add("coat_back", (-6.8, -12.0, -4.6, 6.8, 6.0, -3.0), mat=coat, tag="coat")
    both(p, "coat_side", (5.4, -12.0, -3.0, 6.8, 6.0, 3.6), mat=coat, tag="coat")
    p.add("coat_l", (1.2, -11.0, 3.6, 6.8, 6.0, 4.6), mat=coat, tag="coat")
    p.add("coat_r", (-6.8, -8.0, 3.6, -1.6, 6.0, 4.6), mat=coat, tag="coat")
    p.add("rope", (-7.0, 3.6, -4.8, 7.0, 5.2, 4.8), mat=rope, tag="rope")
    p.add("rope_end", (-4.4, -3.0, 4.6, -3.2, 3.6, 5.4), mat=rope, tag="rope")
    t = b.part("torso", B["chest"])
    t.add("coat", (-7.2, 0.0, -4.2, 7.2, 15.0, 4.4), mat=coat, tag="coat")
    t.add("collar", (-6.0, 13.4, -4.8, 6.0, 17.2, 3.6), mat=coat_d, tag="coat")
    both(t, "lapel", (0.6, 9.0, 4.4, 4.0, 15.0, 5.0), mat=coat_d, tag="coat")
    for i, y in enumerate((2.0, 6.0)):
        t.add("toggle%d" % i, (-1.6, y, 4.4, 1.6, y + 1.2, 5.2), mat=wood, tag="trim")
    t.add("kelp_a", (-7.6, 8.0, -2.0, -4.6, 15.6, 5.0), mat=kelp, tag="kelp")
    t.add("kelp_b", (-7.0, 1.0, 4.4, -5.2, 8.0, 5.0), mat=kelp, tag="kelp")
    h = b.part("head", B["head"])
    g = b.part("glow", B["head"], bright=True)
    if deep:
        h.add("helmet", (-5.6, -1.0, -5.6, 5.6, 9.6, 5.6), mat=metal, tag="copper")
        h.add("dome", (-4.2, 9.6, -4.2, 4.2, 11.4, 4.2), mat=metal, tag="copper")
        h.add("corselet", (-6.8, -3.0, -6.0, 6.8, -0.6, 6.6), mat=metal, tag="copper")
        h.add("port", (-3.4, 1.4, 5.6, 3.4, 8.2, 6.6), mat=metal_d, tag="verd")
        both(h, "port_side", (5.6, 2.6, -2.0, 6.4, 7.0, 2.0), mat=metal_d, tag="verd")
        h.add("valve", (-1.2, 6.0, -7.4, 1.2, 8.4, -5.6), mat=metal_d, tag="verd")
        h.add("hose", (-0.9, -12.0, -8.4, 0.9, 7.4, -6.8), mat=void, tag="ink")
        h.add("hose_end", (-1.3, -14.0, -8.8, 1.3, -12.0, -6.4), mat=metal_d, tag="verd")
        h.add("stalk", (-0.5, 11.4, 0.0, 0.5, 18.0, 1.0), mat=skin_d, tag="skin")
        h.add("stalk_bend", (-0.5, 17.0, 1.0, 0.5, 18.0, 9.0), mat=skin_d, tag="skin")
        h.add("stalk_drop", (-0.5, 14.6, 8.0, 0.5, 17.0, 9.0), mat=skin_d, tag="skin")
        g.add("glass", (-2.6, 2.2, 6.5, 2.6, 7.4, 6.9), mat=eye, tag="glass")
        both(g, "glass_side", (6.3, 3.4, -1.2, 6.6, 6.2, 1.2), mat=eye, tag="light")
        g.add("lure", (-1.5, 11.6, 7.0, 1.5, 14.6, 10.0), mat=eye, tag="light")
        g.add("lure_core", (-0.7, 12.4, 9.8, 0.7, 13.8, 10.3), mat=pale, tag="light")
    else:
        h.add("face", (-4.2, 0.0, -4.2, 4.2, 8.0, 4.2), mat=skin, tag="skin")
        h.add("jaw", (-3.4, -2.2, -1.0, 3.4, 0.4, 4.4), mat=skin_d, tag="skin")
        h.add("bucket", (-5.2, 4.4, -5.2, 5.2, 12.4, 5.2), mat=metal, tag="tin")
        h.add("bucket_rim", (-5.8, 4.0, -5.8, 5.8, 5.4, 5.8), mat=metal_d, tag="tin")
        h.add("bucket_foot", (-4.4, 12.4, -4.4, 4.4, 13.4, 4.4), mat=metal_d, tag="tin")
        both(h, "bail", (5.8, -2.0, -0.5, 6.6, 5.0, 0.5), mat=iron, tag="trim")
        h.add("bail_chin", (-6.6, -3.0, -0.5, 6.6, -2.0, 0.5), mat=iron, tag="trim")
        both(h, "kelp_side", (4.2, -8.0, -4.4, 5.4, 4.4, 1.0), mat=kelp, tag="kelp")
        h.add("kelp_back", (-4.0, -10.0, -5.4, 4.0, 4.4, -4.2), mat=kelp, tag="kelp")
        h.add("kelp_front", (-4.4, 0.0, 4.2, -2.0, 4.4, 5.0), mat=kelp, tag="kelp")
        both(g, "eye", (0.9, 2.2, 4.2, 2.9, 3.6, 4.5), mat=eye, tag="light")
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "sleeve", (-2.6, -11.0, -2.6, 2.6, 1.5, 2.6), side, mat=coat, tag="coat")
        add(a, "fore", (-2.2, -17.4, -2.2, 2.2, -11.0, 2.2), side, mat=coat_d, tag="coat")
        add(a, "cuff", (-2.8, -18.0, -2.8, 2.8, -16.0, 2.8), side, mat=coat, tag="coat")
        add(a, "hand", (-2.2, -22.0, -2.2, 2.2, -18.0, 2.4), side, mat=skin, tag="skin")
        leg = b.part("leg_" + n, B["leg_" + n])
        if side < 0 and not deep:
            add(leg, "stump", (-2.7, -9.0, -2.7, 2.7, 1.0, 2.9), side, mat=wood, tag="trouser")
            add(leg, "cup", (-2.3, -11.4, -2.3, 2.3, -8.4, 2.3), side, mat=iron, tag="trim")
            add(leg, "peg", (-1.2, -23.0, -1.2, 1.2, -11.4, 1.2), side, mat=rope, tag="peg")
            add(leg, "ferrule", (-1.6, -23.0, -1.6, 1.6, -21.2, 1.6), side, mat=iron, tag="trim")
        else:
            add(leg, "trouser", (-2.7, -11.0, -2.7, 2.7, 1.0, 2.9), side, mat=wood, tag="trouser")
            add(leg, "boot", (-3.0, -23.0, -3.0, 3.0, -11.0, 3.2), side, mat=void if not deep else iron, tag="boot")
            add(leg, "boot_cuff", (-3.4, -12.6, -3.4, 3.4, -10.4, 3.6), side, mat=iron, tag="trim")
            add(leg, "toe", (-3.0, -23.0, 3.2, 3.0, -20.0, 5.8), side, mat=void if not deep else iron, tag="boot")
    an = b.get("arm_r")
    an.add("shank", (-0.9, -20.8, -5.0, 0.9, -19.0, 21.0), mat=iron, tag="anchor")
    an.add("ring", (-0.6, -22.2, -8.0, 0.6, -17.6, -5.0), mat=iron, tag="anchor")
    an.add("stock", (-5.4, -20.6, -3.4, 5.4, -19.2, -2.0), mat=wood, tag="trim")
    an.add("crown", (-1.2, -28.0, 20.0, 1.2, -11.8, 22.6), mat=iron, tag="anchor")
    an.add("arm_up", (-1.2, -13.8, 16.6, 1.2, -11.8, 20.0), mat=iron, tag="anchor")
    an.add("fluke_up", (-2.6, -15.6, 14.4, 2.6, -11.4, 17.0), mat=iron, tag="anchor")
    an.add("arm_dn", (-1.2, -28.0, 16.6, 1.2, -26.0, 20.0), mat=iron, tag="anchor")
    an.add("fluke_dn", (-2.6, -28.4, 14.4, 2.6, -24.2, 17.0), mat=iron, tag="anchor")
    c = b.part("cape", B["cape"])
    c.add("net", (-8.4, -22.0, -1.6, 8.4, 1.0, -0.6), mat=rope, tag="net")
    c.add("net_l", (7.4, -14.0, -1.4, 8.4, 1.0, 6.0), mat=rope, tag="net")
    c.add("net_r", (-8.4, -10.0, -1.4, -7.4, 1.0, 6.0), mat=rope, tag="net")
    c.add("net_rope", (-8.8, 0.4, -2.0, 8.8, 1.6, -0.2), mat=rope, tag="rope")
    for i, x in enumerate((-8.0, -3.0, 2.4, 6.4)):
        c.add("float%d" % i, (x, -0.6, -3.0, x + 2.4, 2.4, -0.4), mat=cork, tag="trim")
    c.add("float_low", (-5.0, -23.6, -2.6, -2.6, -20.6, -0.2), mat=cork, tag="trim")
    c.add("float_low2", (3.6, -18.0, -2.6, 6.0, -15.0, -0.2), mat=cork, tag="trim")
    bands(b, wood if deep else void, ("rope", "peg"), period=3, width=1, axis="xy")
    settled(b, pale, ("boot", "anchor", "tin", "copper"), 23, share=0.25, drip=0.2)
    worn(b, kelp, ("coat", "trouser"), 5, reach=3.0, share=0.28)
    worn(b, metal_d, ("copper",), 7, reach=4.0, share=0.5)
    hems(b, ("coat", "kelp"))
    lit(b, ("light", "glass"))

    @b.paint
    def _details(P):
        _lattice(P, "net")
        if P.tag == "glass" and P.face.dir == "south":
            # what looks out of the lit port: two holes and a line
            P.set((np.abs(np.abs(P.x) - 1.3) < 0.6) & (np.abs(P.y - 55.4) < 0.9), void)
        if P.tag == "kelp" and sides(P):
            P.light[np.mod(np.floor(P.x + P.z), 2) == 0] -= 0.08
    return b


def dock_dredger():
    return _dock_dredger("mob_dock_dredger", False)


def dock_dredger_deep():
    return _dock_dredger("mob_dock_dredger_deep", True)


def current_wretch():
    """An eel as long as a boat, banded like a warning, wound round its own lantern lure: a blunt head, a lower jaw
    that juts past the upper one, glass needles for teeth in both, the lure on a stalk before its eyes, a sail of a
    fin down its back. It swims; it does not beam. It spits the lure's light."""
    b = Boss("mob_current_wretch")
    b.size, b.scale_ref = 1.0, 1.0
    hide, hide_d, band, belly, fin, glass, stalk, lure, pale, void = ramps(
        b, "#34406e", "#1c2444", "#d8c66a", "#a9bcc0", "#3f9a96", "#d6eef2", "#232a44", "#ffe08a", "#fffbe8",
        "#0d0f1c")
    B = {}
    B["hips"] = b.bone("hips", None, (0, 9, 0))
    B["chest"] = b.bone("chest", B["hips"], (0, 0, 6))
    B["head"] = b.bone("head", B["chest"], (0, 0, 9))
    B["jaw"] = b.bone("jaw", B["head"], (0, -2.4, 1))
    B["tail1"] = b.bone("tail1", B["hips"], (0, 0, -6))
    B["tail2"] = b.bone("tail2", B["tail1"], (0, 0, -9))
    B["tail3"] = b.bone("tail3", B["tail2"], (0, 0, -8))
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("body", (-4.4, -4.2, -6.0, 4.4, 4.6, 1.0), mat=hide, tag="hide")
    p.add("belly", (-3.6, -4.9, -5.4, 3.6, -3.6, 0.6), mat=belly, tag="belly")
    p.add("fin_top", (-0.5, 4.6, -6.0, 0.5, 9.6, 1.0), mat=fin, tag="fin")
    t = b.part("torso", B["chest"])
    t.add("body", (-5.2, -4.8, -1.0, 5.2, 5.2, 9.4), mat=hide, tag="hide")
    t.add("belly", (-4.2, -5.5, -0.4, 4.2, -4.2, 8.8), mat=belly, tag="belly")
    t.add("sail_a", (-0.5, 5.2, -1.0, 0.5, 10.0, 2.4), mat=fin, tag="fin")
    t.add("sail_b", (-0.5, 5.2, 2.4, 0.5, 13.0, 6.4), mat=fin, tag="fin")
    t.add("sail_c", (-0.5, 5.2, 6.4, 0.5, 9.0, 8.6), mat=fin, tag="fin")
    both(t, "gill", (5.2, -2.6, 6.0, 6.6, 3.4, 8.8), mat=fin, tag="fin")
    both(t, "flipper", (5.2, -2.6, 0.0, 12.0, -1.4, 6.0), mat=fin, tag="fin", rot=("z", -22.5, (5.2, -2.0, 3.0)))
    h = b.part("head", B["head"])
    h.add("skull", (-5.6, -2.4, 0.0, 5.6, 5.4, 9.0), mat=hide_d, tag="hide")
    h.add("snout", (-4.4, -1.8, 9.0, 4.4, 3.6, 12.4), mat=hide_d, tag="hide")
    both(h, "brow", (2.6, 5.4, 2.0, 5.8, 7.0, 7.4), mat=hide, tag="hide")
    for i, x in enumerate((-4.0, -2.2, -0.4, 1.4, 3.2)):
        h.add("fang%d" % i, (x, -4.6 if i % 2 == 0 else -3.6, 11.4, x + 0.8, -1.8, 12.2), mat=glass, tag="glass")
    both(h, "fang_side", (3.6, -4.0, 7.0, 4.4, -2.4, 7.8), mat=glass, tag="glass")
    h.add("stalk", (-0.5, 5.4, 5.0, 0.5, 12.6, 6.0), mat=stalk, tag="trim")
    h.add("stalk_bend", (-0.5, 11.6, 6.0, 0.5, 12.6, 15.0), mat=stalk, tag="trim")
    h.add("stalk_drop", (-0.5, 9.4, 14.0, 0.5, 11.6, 15.0), mat=stalk, tag="trim")
    j = b.part("jaw", B["jaw"])
    j.add("jaw", (-5.0, -3.6, 0.0, 5.0, 0.2, 10.6), mat=hide, tag="hide")
    j.add("chin", (-4.2, -3.0, 10.6, 4.2, 0.0, 14.0), mat=hide, tag="hide")
    j.add("throat", (-4.0, -4.3, 0.6, 4.0, -3.4, 9.6), mat=belly, tag="belly")
    for i, x in enumerate((-3.4, -1.4, 0.6, 2.6)):
        j.add("tooth%d" % i, (x, 0.0, 12.8, x + 0.8, 3.2 if i % 2 else 2.4, 13.6), mat=glass, tag="glass")
    both(j, "tooth_side", (3.8, 0.2, 9.6, 4.6, 2.2, 10.4), mat=glass, tag="glass")
    j.add("barbel", (-0.4, -7.4, 9.0, 0.4, -3.6, 9.8), mat=stalk, tag="trim")
    g = b.part("glow", B["head"], bright=True)
    g.add("lure", (-1.8, 6.0, 13.0, 1.8, 9.4, 16.6), mat=lure, tag="light")
    g.add("lure_core", (-0.9, 6.9, 16.4, 0.9, 8.5, 16.9), mat=pale, tag="light")
    both(g, "eye", (4.4, 2.0, 5.6, 5.9, 4.4, 8.0), mat=lure, tag="light")
    q1 = b.part("tail1", B["tail1"])
    q1.add("body", (-3.8, -3.6, -9.4, 3.8, 4.0, 0.4), mat=hide, tag="hide")
    q1.add("belly", (-3.0, -4.2, -9.0, 3.0, -3.0, 0.0), mat=belly, tag="belly")
    q1.add("fin", (-0.5, 4.0, -9.0, 0.5, 7.6, 0.0), mat=fin, tag="fin")
    q1.add("fin_low", (-0.5, -6.4, -8.0, 0.5, -3.6, -2.0), mat=fin, tag="fin")
    q2 = b.part("tail2", B["tail2"])
    q2.add("body", (-3.0, -2.8, -8.4, 3.0, 3.2, 0.4), mat=hide, tag="hide")
    q2.add("fin", (-0.5, 3.2, -8.0, 0.5, 6.0, 0.0), mat=fin, tag="fin")
    q3 = b.part("tail3", B["tail3"])
    q3.add("body", (-2.2, -2.0, -7.0, 2.2, 2.4, 0.4), mat=hide_d, tag="hide")
    q3.add("fluke", (-0.6, -4.4, -10.0, 0.6, 5.0, -6.0), mat=fin, tag="fin")
    q3.add("fluke_up", (-0.6, 2.0, -14.0, 0.6, 8.4, -9.0), mat=fin, tag="fin")
    q3.add("fluke_dn", (-0.6, -7.6, -14.0, 0.6, -1.4, -9.0), mat=fin, tag="fin")
    bands(b, band, ("hide",), period=7, width=2, axis="z", faces=("west", "east", "up"))
    lit(b)

    @b.paint
    def _rays(P):
        # the fins are ribbed, and darker where they leave the body
        if P.tag == "fin":
            along = P.z if P.face.dir in ("west", "east") else P.x
            P.light[np.mod(np.floor(along), 2) == 0] -= 0.12
    return b


# ================================================================================================ Morningbell
def restless_sleeper():
    """Someone who should be sleeping under the Morningbell grass and got up instead: a pale ghost in a striped
    nightshirt and a nightcap with a little bell for a bobble, eyes shut, one arm out like a sleepwalker, a candle
    stub held up in the other hand. The hem is grey with grave dirt and frays to nothing. Not frightening; a little
    sad."""
    b = Boss("mob_restless_sleeper")
    shirt, stripe, skin, cap, bell, eye, flame, dirt = ramps1(
        b, "#c9cfdc", "#8f9bbd", "#bfd2d8", "#56679e", "#d8b04a", "#9fd8ff", "#ffd27a", "#5a5248")
    wax, brass, wick = ramps1(b, "#efe6cc", "#b88a30", "#fff6dc")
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
        stone, stone_d, dust = ramps1(b, "#8a8780", "#5e5c57", "#b9b2a0")
        q = b.part("shot", bone)
        q.add("stone", (-2.0, -1.8, -2.2, 2.0, 1.8, 2.2), mat=stone, tag="trim")
        q.add("chip", (-1.4, 1.6, -1.0, 1.0, 2.6, 1.4), mat=stone_d, tag="trim")
        q.add("dust", (-1.2, -2.6, -1.6, 1.4, -1.6, 1.0), mat=dust, tag="trim")
    return _shot("mob_shot_stone", build)


def shot_orb():
    def build(b, bone):
        veil, pale, brass = ramps1(b, "#a99cff", "#f4efff", "#b88a30")
        q = b.part("shot", bone, bright=True)
        q.add("orb", (-2.2, -2.2, -2.2, 2.2, 2.2, 2.2), mat=veil, tag="light")
        q.add("core", (-1.2, -1.2, -1.2, 1.2, 1.2, 1.2), mat=pale, tag="light")
        q.add("ring", (-3.0, -0.4, -3.0, 3.0, 0.4, 3.0), mat=brass, tag="trim")
    return _shot("mob_shot_orb", build)


def shot_bone():
    def build(b, bone):
        white, grey, soul = ramps1(b, "#e8e0c8", "#a49c86", "#7fd0ff")
        q = b.part("shot", bone)
        tilt = ("z", 45, (0, 0, 0))
        q.add("shaft", (-5.0, -0.8, -0.8, 4.0, 0.8, 0.8), mat=white, tag="trim", rot=tilt)
        q.add("knob", (-6.4, -1.4, -1.4, -4.6, 1.4, 1.4), mat=grey, tag="trim", rot=tilt)
        q.add("point", (4.0, -0.5, -0.5, 6.4, 0.5, 0.5), mat=grey, tag="trim", rot=tilt)
        q.add("spark", (6.2, -0.3, -0.3, 6.8, 0.3, 0.3), mat=soul, tag="light", rot=tilt)
    return _shot("mob_shot_bone", build)


def shot_slag():
    def build(b, bone):
        slag, hot, crust = ramps1(b, "#ff7a22", "#ffd890", "#3a2a22")
        q = b.part("shot", bone, bright=True)
        q.add("lump", (-2.2, -2.0, -2.2, 2.2, 2.0, 2.2), mat=slag, tag="light")
        q.add("hot", (-1.2, -1.0, -1.2, 1.2, 1.0, 1.2), mat=hot, tag="light")
        q.add("crust", (-2.4, 1.2, -1.6, 1.0, 2.4, 1.8), mat=crust, tag="trim")
    return _shot("mob_shot_slag", build)


def shot_spike():
    def build(b, bone):
        iron, rust, red = ramps1(b, "#4a4a4c", "#9a5a34", "#6e2a24")
        q = b.part("shot", bone)
        tilt = ("z", 45, (0, 0, 0))
        q.add("shaft", (-6.0, -0.7, -0.7, 4.0, 0.7, 0.7), mat=iron, tag="trim", rot=tilt)
        q.add("head", (4.0, -1.3, -1.3, 7.0, 1.3, 1.3), mat=rust, tag="trim", rot=tilt)
        q.add("rag", (-6.0, -1.6, -0.2, -3.0, 1.6, 0.2), mat=red, tag="trim", rot=tilt)
    return _shot("mob_shot_spike", build)


def shot_lure():
    def build(b, bone):
        lure, pale, glass = ramps1(b, "#ffe08a", "#fffbe8", "#cfe8ee")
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
