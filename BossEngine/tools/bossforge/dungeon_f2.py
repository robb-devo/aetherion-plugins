"""The bodies of the dungeons' second floor, Frostbound (2026-12-16): six monsters, what two of them throw, and the
floor's boss.

    mob_f2_watchman       the Rime Watchman: the garrison's rank and file, still at his post; a kettle helm with
                          icicles off its brim, mail over a gambeson, the blue tabard with its anchor gone grey,
                          a spear at the ready
    mob_f2_hound          the Frost Hound: a lean wolfhound in a coat of hoarfrost, a ridge of ice along its spine,
                          pale eyes, the breath frozen on its muzzle
    mob_f2_archer         the Ice Archer: hooded and wrapped in white fur, the face under a scarf, a quiver of
                          icicles on the back, a recurve of bone with ice at its tips
    mob_f2_brute          the Glacier Brute: a man the glacier grew over; shoulders of ice, a bascinet in rime,
                          a beard of icicles, a tower shield of clear ice on one arm and the other fist in a block
                          of it
    mob_f2_wisp           the Chill Wisp: what the cold leaves of a man: a veil of frost that floats, ribs of ice
                          round a cold light, a crown of shards over a face that is not there
    mob_f2_marshal        the Frost Marshal, a room's Warden: the garrison's officer, half again a man, in plate
                          with a sash, a frozen cloak, a crested helm, a partisan, and frost gathered in his
                          open hand
    mob_f2_frostbound     the boss: the last of the watch, six blocks of blue steel under rime, a great helm
                          with the cold in its visor, a mantle frozen stiff, and a glaive longer than he is tall.
                          The rime is in parts of its own (rime_*): the thaw at 60 % sheds them
    mob_f2_icicle         what the Ice Archer, the Marshal and the Frostbound's Icefall throw: one icicle

The keep's palette and nothing else: cold blue steel, rime white, clear ice, the garrison's navy, white fur, dark
leather, frost-blue skin, and a pale cold light for the few things that glow. Flat colour, rime that settles on
the upper faces, ice that hangs from the lower edges. Every monster stands on the bones BodyMoves knows; the
Frostbound has the two-jointed limbs of a boss, a cape, a tabard and the glaive on a bone of its own.

The boss is named mob_* like the Sentinel (the boss code range is full; docs/dungeons/BODIES.md). Its director
calls BossBody.dress(plugin, mob, "mob_f2_frostbound").
"""
import numpy as np

from bossforge import Boss, add, both, edge, glow
from forge import hash01
from monsters import SIDES, bands, bones, hems, lit, ramps, rivets, settled, sides, worn

STEEL, STEEL_D, STEEL_L = "#6f86a0", "#34455c", "#b4c8dc"
RIME, RIME_D = "#eef8ff", "#c4dbea"
ICE, ICE_D, ICE_L = "#9fd8ff", "#5f9ccc", "#e2f5ff"
NAVY, NAVY_D = "#2f4470", "#1b2844"
FUR, FUR_D = "#dfe3dc", "#a7ada4"
MAIL = "#7d8794"
PAD = "#8e9196"
LEATHER, LEATHER_D = "#5a4634", "#33281e"
SKIN, SKIN_D = "#a7b6c4", "#7a8a9a"
WOOD = "#5b554e"
BONE = "#d9d3c2"
GLOW, GLOW_W = "#bfeaff", "#f5fdff"
VOID = "#08121f"


def icicle(part, name, x, y, z, length, width=1.4, mat=0, tag="icicle"):
    """An icicle hanging from (x, y, z): two steps, the lower one thinner. Returns its tip's height."""
    w2 = width / 2.0
    part.add(name + "_a", (x - w2, y - length * 0.55, z - w2, x + w2, y, z + w2), mat=mat, tag=tag)
    t = w2 * 0.55
    part.add(name + "_b", (x - t, y - length, z - t, x + t, y - length * 0.55, z + t), mat=mat, tag=tag)
    return y - length


def shards(part, name, spots, mat, tag="shard", axis="z"):
    """Ice shards standing up from a surface: (x, y, z, height, width, lean) each; lean tilts it 22.5 degrees
    about ``axis`` (about z: +1 to the left, -1 to the right; about x: +1 forward, -1 back; 0 upright)."""
    for i, (x, y, z, h, w, lean) in enumerate(spots):
        w2 = w / 2.0
        rot = None if lean == 0 else (axis, 22.5 * lean, (x, y, z))
        part.add("%s%d" % (name, i), (x - w2, y, z - w2, x + w2, y + h, z + w2), mat=mat, tag=tag, rot=rot)


def clear_ice(P, seed):
    """Clear ice: lighter along its upper edge, a few bubbles lit and a few cracks dark, never a pattern."""
    P.light[0, :] += 0.12
    n = hash01(np.floor(P.x), np.floor(P.y), np.floor(P.z), seed)
    P.light[n < 0.05] -= 0.12
    P.light[n > 0.95] += 0.12


def anchor_mask(h, w, cx=None):
    """The garrison's anchor on a face of h x w texels: ring, stock, shank and the two arms."""
    cx = w // 2 if cx is None else cx
    rows = np.arange(h)[:, None] + np.zeros((1, w), dtype=int)
    cols = np.arange(w)[None, :] + np.zeros((h, 1), dtype=int)
    top, low = max(1, h // 8), h - max(2, h // 7)
    m = (np.abs(cols - cx) <= 0) & (rows >= top + 2) & (rows <= low)                      # shank
    m |= (rows == top + 4) & (np.abs(cols - cx) <= max(2, w // 6))                       # stock
    m |= ((rows == top) | (rows == top + 2)) & (np.abs(cols - cx) == 1)                  # ring
    m |= (rows == top + 1) & (np.abs(cols - cx) == 2)
    span = max(3, w // 4)
    arm = (rows == low) & (np.abs(cols - cx) <= span - 1)
    arm |= (rows == low - 1) & (np.abs(cols - cx) == span)
    arm |= (rows == low - 2) & (np.abs(cols - cx) == span)
    return m | arm


# ================================================================================================ the Watchman
def watchman():
    """The garrison's rank and file. Nobody relieved him, so he is still at his post: a kettle helm with icicles off
    its brim, a coif of mail, mail over a quilted gambeson, the garrison's blue tabard with its white anchor gone
    grey, a short cloak, and the spear held at the ready. Under the brim the face is frost-blue and the eyes are
    two pale lights."""
    b = Boss("mob_f2_watchman")
    b.size, b.scale_ref = 1.1, 1.0
    steel, steel_d, mail, pad, navy, navy_d, rime, ice, skin, leather, wood, steel_l, glow_, void = ramps(
        b, STEEL, STEEL_D, MAIL, PAD, NAVY, NAVY_D, RIME, ICE, SKIN, LEATHER_D, WOOD, STEEL_L, GLOW, VOID)
    B = bones(b, hip=24, chest=8, neck=18, hunch=6, shoulder=8.4, arm_y=14, leg_x=3.3, head_z=0.8,
              arm_rest=(14, 0, 4))
    B["tabard"] = b.bone("tabard", B["hips"], (0, 3.0, 3.4))
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("hips", (-4.4, -2.0, -2.8, 4.4, 5.0, 2.8), mat=pad, tag="cloth")
    p.add("belt", (-4.9, 3.0, -3.3, 4.9, 5.0, 3.3), mat=leather, tag="trim")
    p.add("buckle", (-1.1, 2.6, 3.3, 1.1, 5.4, 4.0), mat=steel_l, tag="trim")
    p.add("skirt_back", (-4.8, -8.0, -3.4, 4.8, 3.0, -2.2), mat=mail, tag="mail")
    both(p, "skirt_side", (3.6, -8.0, -3.2, 4.8, 3.0, 2.8), mat=mail, tag="mail")
    tb = b.part("tabard", B["tabard"])
    tb.add("cloth", (-3.4, -13.0, 0.0, 3.4, 1.0, 0.8), mat=navy, tag="tabard")
    tb.add("hem", (-3.4, -14.2, 0.0, 3.4, -13.0, 0.8), mat=navy_d, tag="cloth")
    icicle(tb, "hem_ice_a", -2.0, -14.2, 0.4, 2.6, 0.9, mat=ice)
    icicle(tb, "hem_ice_b", 1.6, -14.2, 0.4, 1.8, 0.8, mat=ice)
    t = b.part("torso", B["chest"])
    t.add("gambeson", (-4.6, 0.0, -2.7, 4.6, 9.0, 2.9), mat=pad, tag="cloth")
    t.add("mail", (-5.0, 3.0, -3.0, 5.0, 15.0, 3.2), mat=mail, tag="mail")
    t.add("tabard", (-3.6, 1.0, 3.2, 3.6, 14.0, 3.7), mat=navy, tag="tabard")
    t.add("coif", (-3.6, 14.0, -2.8, 3.6, 17.6, 3.0), mat=mail, tag="mail")
    both(t, "pauldron", (4.2, 11.6, -3.5, 7.6, 15.6, 3.5), mat=steel, tag="plate")
    t.add("cloak", (-5.2, 0.0, -4.3, 5.2, 15.6, -3.0), mat=navy_d, tag="cloth")
    t.add("cloak_fold", (-4.0, -2.0, -4.5, -1.6, 15.0, -4.2), mat=navy_d, tag="cloth")
    rm = b.part("rime", B["chest"])
    both(rm, "on_pauldron", (4.0, 15.6, -3.7, 7.8, 16.6, 3.7), mat=rime, tag="rime")
    rm.add("on_cloak", (-5.4, 15.0, -4.6, 5.4, 16.2, -2.8), mat=rime, tag="rime")
    icicle(rm, "pauldron_ice_l", 6.8, 11.6, 2.4, 3.2, 1.1, mat=ice)
    icicle(rm, "pauldron_ice_r", -6.4, 11.6, -1.0, 2.4, 1.0, mat=ice)
    h = b.part("head", B["head"])
    h.add("face", (-3.0, 0.0, -2.6, 3.0, 6.8, 3.0), mat=skin, tag="skin")
    h.add("coif", (-3.6, -1.2, -3.4, 3.6, 6.0, 1.4), mat=mail, tag="mail")
    h.add("crown", (-3.8, 5.8, -3.8, 3.8, 10.2, 3.8), mat=steel, tag="plate")
    h.add("brim", (-6.0, 5.2, -6.0, 6.0, 6.4, 6.0), mat=steel_d, tag="plate")
    h.add("ridge", (-0.7, 10.2, -3.8, 0.7, 11.0, 3.8), mat=steel_l, tag="trim")
    h.add("brim_rime", (-6.2, 6.4, -6.2, 6.2, 6.9, 6.2), mat=rime, tag="rime")
    h.add("mouth", (-1.4, 1.2, 2.95, 1.4, 1.8, 3.15), mat=void, tag="ink")
    for i, (x, z, ln) in enumerate(((-4.6, 5.0, 2.8), (-1.2, 5.4, 1.8), (2.4, 5.2, 3.4), (5.2, 1.4, 2.4),
                                    (-5.4, -2.0, 2.2), (4.6, -4.4, 3.0))):
        icicle(h, "brim_ice%d" % i, x, 5.2, z, ln, 0.9, mat=ice)
    g = b.part("glow", B["head"], bright=True)
    both(g, "eye", (0.8, 3.4, 2.95, 2.2, 4.4, 3.25), mat=glow_, tag="light")
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "upper", (-1.6, -9.6, -1.6, 1.6, 1.0, 1.6), side, mat=pad, tag="cloth")
        add(a, "sleeve", (-1.9, -6.0, -1.9, 1.9, 1.4, 1.9), side, mat=mail, tag="mail")
        add(a, "fore", (-1.4, -17.4, -1.4, 1.4, -9.6, 1.4), side, mat=leather, tag="trim")
        add(a, "cuff", (-1.8, -12.0, -1.8, 1.8, -9.6, 1.8), side, mat=leather, tag="trim")
        add(a, "fist", (-1.7, -21.0, -1.7, 1.7, -17.4, 1.9), side, mat=leather, tag="trim")
        leg = b.part("leg_" + n, B["leg_" + n])
        add(leg, "thigh", (-1.9, -11.0, -1.9, 1.9, 0.6, 1.9), side, mat=pad, tag="cloth")
        add(leg, "boot", (-2.1, -21.4, -2.1, 2.1, -11.0, 2.3), side, mat=leather, tag="boot")
        add(leg, "cuff", (-2.4, -12.4, -2.4, 2.4, -10.6, 2.6), side, mat=leather, tag="boot")
        add(leg, "foot", (-2.1, -23.0, -2.1, 2.1, -21.4, 4.6), side, mat=leather, tag="boot")
        add(leg, "snow", (-2.3, -23.2, -2.3, 2.3, -19.8, 2.5), side, mat=rime, tag="rime")
    # the spear at the ready: along +z through the right fist, tipped up by 45 degrees. A model holds 47 px, so
    # the spear is two parts on the arm: the butt end, and the head end from the leather wrap that hides the join
    sp = b.part("spear", B["arm_r"])
    tilt = ("x", -45, (0, -19.3, 0))
    sp.add("shaft", (-0.7, -20.0, -16.0, 0.7, -18.6, 12.0), mat=wood, tag="wood", rot=tilt)
    sp.add("butt", (-0.9, -20.2, -17.4, 0.9, -18.4, -16.0), mat=steel_d, tag="plate", rot=tilt)
    sh = b.part("spear_head", B["arm_r"])
    sh.add("shaft", (-0.7, -20.0, 12.0, 0.7, -18.6, 30.0), mat=wood, tag="wood", rot=tilt)
    sh.add("wrap", (-0.9, -20.2, 10.8, 0.9, -18.4, 13.2), mat=leather, tag="trim", rot=tilt)
    sh.add("socket", (-1.0, -20.3, 29.0, 1.0, -18.3, 32.0), mat=steel_d, tag="plate", rot=tilt)
    sh.add("head", (-0.4, -20.8, 32.0, 0.4, -17.8, 40.0), mat=steel_l, tag="blade", rot=tilt)
    sh.add("tip", (-0.3, -19.9, 40.0, 0.3, -18.7, 43.0), mat=steel_l, tag="blade", rot=tilt)
    sh.add("frost", (-0.8, -18.6, 14.0, 0.8, -18.2, 26.0), mat=rime, tag="rime", rot=tilt)
    worn(b, steel_d, ("mail",), 7, reach=3.0, share=0.35)
    hems(b, ("cloth", "tabard"), amount=0.12)
    settled(b, rime, ("plate", "cloth"), 21, share=0.6, drip=0.25)
    bands(b, steel_d, ("mail",), period=2.0, width=1.0, axis="y", faces=("south", "north", "east", "west"))
    lit(b)

    @b.paint
    def _watch(P):
        # the garrison's anchor on the tabard, gone grey; the brim's underside dark
        if P.tag == "tabard" and P.face.dir == "south" and P.bone == "chest":
            h_, w_ = P.ramp.shape
            if h_ >= 9 and w_ >= 5:
                P.set(anchor_mask(h_, w_), rime)
                P.light[anchor_mask(h_, w_)] -= 0.12
        if P.tag == "blade" and sides(P):
            P.light[:, :1] += 0.14
    b.point("hand_r", B["arm_r"], (0, -19.3, 0))
    b.point("hand_l", B["arm_l"], (0, -19.3, 0))
    b.point("weapon", B["arm_r"], (0, 9.0, 28.0))
    b.point("head", B["head"], (0, 4, 0))
    return b


# ================================================================================================ the Frost Hound
def frost_hound():
    """A wolfhound the garrison kept for the walls, gone wild in the cold: long in the leg and deep in the chest,
    a coat of hoarfrost, a ridge of ice standing along its spine, pale eyes, and its breath frozen white on the
    muzzle. A bushy tail held low."""
    b = Boss("mob_f2_hound")
    b.size, b.scale_ref = 1.0, 1.0
    fur, fur_d, belly, frost, ice, ice_l, nose, glow_, void = ramps(
        b, "#8f979c", "#5e666c", "#c3c8c6", RIME, ICE, ICE_L, "#2a2f36", GLOW, VOID)
    B = {}
    B["hips"] = b.bone("hips", None, (0, 15.0, -7.0))
    B["chest"] = b.bone("chest", B["hips"], (0, 0.6, 14.0))
    B["head"] = b.bone("head", B["chest"], (0, 4.6, 7.6), rest=(-4, 0, 0))
    for side, n in SIDES:
        B["arm_" + n] = b.bone("arm_" + n, B["chest"], (side * 3.6, -3.0, 2.0))
        B["leg_" + n] = b.bone("leg_" + n, B["hips"], (side * 4.0, -1.4, -2.0))
    B["tail1"] = b.bone("tail1", B["hips"], (0, 2.0, -6.8), rest=(40, 0, 0))
    B["tail2"] = b.bone("tail2", B["tail1"], (0, 0, -6.4), rest=(8, 0, 0))
    p = b.part("body", B["hips"], shadow=True)
    p.add("haunch", (-4.4, -3.6, -7.4, 4.4, 4.6, 3.0), mat=fur, tag="fur")
    p.add("loin", (-3.6, -2.0, 3.0, 3.6, 4.2, 9.0), mat=fur, tag="fur")
    p.add("ribs", (-4.6, -5.6, 9.0, 4.6, 5.0, 17.0), mat=fur, tag="fur")
    p.add("brisket", (-3.8, -7.0, 13.0, 3.8, -5.6, 18.0), mat=belly, tag="belly")
    p.add("belly", (-3.0, -3.0, -2.0, 3.0, -2.0, 9.0), mat=belly, tag="belly")
    p.add("chest_ruff", (-3.4, -6.4, 15.6, 3.4, 1.4, 19.0), mat=frost, tag="ruff")
    p.add("rump", (-3.8, -2.6, -8.4, 3.8, 3.8, -7.4), mat=fur_d, tag="fur")
    shards(p, "spine", ((0, 4.4, -5.0, 2.0, 1.2, -1), (0, 4.2, -1.6, 2.8, 1.4, -1), (0, 4.0, 2.0, 3.2, 1.6, -1),
                        (0, 4.8, 5.6, 3.8, 1.8, -1), (0, 4.8, 9.4, 4.4, 2.0, -1), (0, 4.8, 13.0, 3.8, 1.8, -1)), ice,
           axis="x")
    h = b.part("head", B["head"])
    h.add("skull", (-3.2, -2.8, -1.0, 3.2, 3.4, 5.4), mat=fur, tag="fur")
    h.add("mane", (-4.2, -4.4, -4.6, 4.2, 3.8, 0.6), mat=frost, tag="ruff")
    h.add("muzzle", (-1.9, -2.8, 5.4, 1.9, 0.8, 11.0), mat=fur_d, tag="fur")
    h.add("nose", (-1.0, -0.4, 11.0, 1.0, 1.0, 11.8), mat=nose, tag="ink")
    h.add("jaw", (-1.6, -4.0, 3.0, 1.6, -2.8, 10.0), mat=belly, tag="belly")
    h.add("breath", (-2.0, -3.2, 8.4, 2.0, 1.0, 9.8), mat=frost, tag="ruff")
    both(h, "ear", (0.8, 3.2, -0.8, 3.2, 6.0, 0.9), mat=fur_d, tag="fur")
    both(h, "ear_tip", (1.4, 6.0, -0.4, 2.6, 7.4, 0.5), mat=fur_d, tag="fur")
    both(h, "cheek", (2.6, -2.4, 0.0, 3.6, 1.0, 4.0), mat=frost, tag="ruff")
    both(h, "fang", (0.8, -4.6, 8.4, 1.3, -3.6, 8.9), mat=ice_l, tag="trim")
    g = b.part("glow", B["head"], bright=True)
    both(g, "eye", (1.7, 0.8, 4.0, 2.9, 1.8, 5.1), mat=glow_, tag="light")
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "upper", (-1.3, -6.0, -1.4, 1.5, 1.6, 1.8), side, mat=fur, tag="fur")
        add(a, "leg", (-0.9, -12.6, -0.9, 1.1, -6.0, 1.1), side, mat=fur_d, tag="fur")
        add(a, "paw", (-1.2, -13.6, -1.0, 1.4, -12.0, 2.4), side, mat=fur_d, tag="fur")
        add(a, "frost", (-1.4, -13.6, -1.2, 1.6, -11.0, 2.6), side, mat=frost, tag="ruff")
        leg = b.part("leg_" + n, B["leg_" + n])
        add(leg, "thigh", (-1.2, -5.6, -3.0, 2.0, 2.6, 2.6), side, mat=fur, tag="fur")
        add(leg, "hock", (-0.9, -10.0, -3.4, 1.3, -5.6, -1.2), side, mat=fur_d, tag="fur")
        add(leg, "shank", (-0.8, -12.4, -2.8, 1.2, -9.6, -1.0), side, mat=fur_d, tag="fur")
        add(leg, "paw", (-1.1, -13.6, -2.8, 1.5, -12.2, 0.8), side, mat=fur_d, tag="fur")
    q = b.part("tail1", B["tail1"])
    q.add("tail", (-1.8, -1.8, -7.0, 1.8, 2.0, 0.6), mat=fur, tag="fur")
    q = b.part("tail2", B["tail2"])
    q.add("tail", (-2.2, -2.0, -6.6, 2.2, 2.4, 0.4), mat=fur, tag="fur")
    q.add("tip", (-1.6, -1.4, -8.6, 1.6, 1.8, -6.6), mat=frost, tag="ruff")
    worn(b, fur_d, ("fur",), 17, reach=3.0, share=0.25)
    settled(b, frost, ("fur",), 23, share=0.45, drip=0.12)
    lit(b)

    @b.paint
    def _coat(P):
        # hoarfrost along the back: the fur's upper faces carry a broken white stripe
        if P.tag == "fur" and P.face.dir == "up":
            P.set(np.abs(P.x) < 1.2, frost)
        if P.tag == "shard" and sides(P):
            P.light[:, :1] += 0.18
    b.point("head", B["head"], (0, 0, 4))
    b.point("mouth", B["head"], (0, -1.6, 10.6))
    return b


# ================================================================================================ the Ice Archer
def ice_archer():
    """The keep's marksman, out on the walls too long: hooded and wrapped in white fur to the knees, the face under
    a scarf with only the eyes left, a quiver of icicles on the back. The bow is a recurve of old bone with ice
    grown at both tips; the string is a thread of frost."""
    b = Boss("mob_f2_archer")
    b.size, b.scale_ref = 1.08, 1.0
    fur, fur_d, navy, navy_d, leather, bone_, ice, ice_l, rime, skin, glow_, void = ramps(
        b, FUR, FUR_D, NAVY, NAVY_D, LEATHER_D, BONE, ICE, ICE_L, RIME, SKIN, GLOW, VOID)
    B = bones(b, hip=26, chest=8, neck=18, hunch=9, shoulder=7.8, arm_y=14, leg_x=3.2, head_z=1.0, head_back=0.6,
              arm_rest=(16, 0, 4))
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("hips", (-4.2, -1.0, -2.8, 4.2, 5.0, 2.8), mat=navy, tag="cloth")
    p.add("belt", (-4.6, 3.0, -3.2, 4.6, 4.8, 3.2), mat=leather, tag="trim")
    p.add("coat_back", (-4.8, -12.0, -3.4, 4.8, 3.0, -2.2), mat=fur, tag="fur")
    both(p, "coat_side", (3.6, -12.0, -3.2, 4.8, 3.0, 2.2), mat=fur, tag="fur")
    both(p, "coat_front", (1.0, -11.0, 2.2, 4.8, 3.0, 3.4), mat=fur, tag="fur")
    p.add("pouch", (2.6, 0.6, 3.2, 4.8, 3.6, 4.4), mat=leather, tag="trim")
    t = b.part("torso", B["chest"])
    t.add("coat", (-4.8, 0.0, -3.0, 4.8, 13.0, 3.2), mat=fur, tag="fur")
    t.add("mantle", (-5.8, 9.4, -3.6, 5.8, 15.0, 3.8), mat=fur, tag="fur")
    t.add("mantle_low", (-5.4, 7.6, -3.4, 5.4, 9.4, 3.6), mat=fur_d, tag="fur")
    t.add("strap", (-1.0, -0.4, 3.2, 1.0, 14.0, 3.9), mat=leather, tag="trim", rot=("z", -22.5, (0, 7.0, 3.5)))
    t.add("quiver", (-2.8, 1.0, -6.6, 1.2, 15.0, -3.0), mat=leather, tag="quiver", rot=("z", 22.5, (-0.8, 8.0, -4.8)))
    for i, (x, h_) in enumerate(((-2.4, 4.6), (-1.1, 6.2), (0.2, 3.8), (-0.6, 5.4))):
        t.add("shaft%d" % i, (x - 0.5, 15.0, -5.6, x + 0.5, 15.0 + h_, -4.4), mat=ice, tag="icicle",
              rot=("z", 22.5, (-0.8, 8.0, -4.8)))
    h = b.part("head", B["head"])
    h.add("face", (-2.8, 0.6, -2.4, 2.8, 6.4, 2.9), mat=skin, tag="skin")
    h.add("scarf", (-3.4, -0.6, -2.8, 3.4, 3.6, 3.4), mat=navy, tag="cloth")
    h.add("scarf_tail", (-3.0, -5.0, -4.0, -1.0, 1.0, -2.8), mat=navy_d, tag="cloth")
    h.add("hood", (-3.9, 2.8, -4.0, 3.9, 9.4, 3.0), mat=fur, tag="fur")
    h.add("hood_top", (-3.0, 9.4, -3.6, 3.0, 10.6, 1.6), mat=fur, tag="fur")
    h.add("hood_peak", (-1.2, 8.6, -5.6, 1.2, 10.0, -3.6), mat=fur_d, tag="fur")
    h.add("hood_rim", (-3.6, 2.8, 2.8, 3.6, 3.6, 3.6), mat=fur_d, tag="fur")
    both(h, "hood_cheek", (2.6, 2.8, 2.8, 3.6, 8.6, 3.6), mat=fur_d, tag="fur")
    h.add("shade", (-2.6, 3.6, 2.95, 2.6, 6.0, 3.0), mat=void, tag="ink")
    g = b.part("glow", B["head"], bright=True)
    both(g, "eye", (0.6, 4.2, 3.0, 1.9, 5.0, 3.2), mat=glow_, tag="light")
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "upper", (-1.7, -9.0, -1.7, 1.7, 1.2, 1.7), side, mat=fur, tag="fur")
        add(a, "fore", (-1.4, -17.0, -1.4, 1.4, -9.0, 1.4), side, mat=navy, tag="cloth")
        add(a, "bracer", (-1.7, -16.2, -1.7, 1.7, -11.6, 1.7), side, mat=leather, tag="trim")
        add(a, "fist", (-1.6, -20.6, -1.6, 1.6, -17.0, 1.8), side, mat=leather, tag="trim")
        leg = b.part("leg_" + n, B["leg_" + n])
        add(leg, "thigh", (-1.8, -12.0, -1.8, 1.8, 0.6, 1.8), side, mat=navy, tag="cloth")
        add(leg, "boot", (-2.1, -23.6, -2.1, 2.1, -12.0, 2.3), side, mat=fur_d, tag="fur")
        add(leg, "wrap", (-2.3, -18.0, -2.3, 2.3, -16.4, 2.5), side, mat=leather, tag="trim")
        add(leg, "foot", (-2.1, -25.0, -2.1, 2.1, -23.4, 4.4), side, mat=leather, tag="boot")
    # the bow: upright in the left fist, the grip in the hand, the limbs curving forward, ice at both tips
    bw = b.part("bow", B["arm_l"])
    y0, z0 = -18.8, 0.8
    bw.add("grip", (-1.0, y0 - 2.6, z0 - 1.0, 1.0, y0 + 2.6, z0 + 1.0), mat=leather, tag="trim")
    for k, sgn in (("up", 1), ("low", -1)):
        lo, hi = (y0 + 2.6, y0 + 13.0) if sgn > 0 else (y0 - 13.0, y0 - 2.6)
        bw.add("limb_" + k, (-0.9, lo, z0 - 0.9, 0.9, hi, z0 + 0.9), mat=bone_, tag="bow")
        ty = y0 + sgn * 13.0
        bw.add("curl_" + k, (-0.8, ty - 2.0, z0 - 0.2, 0.8, ty + 2.0, z0 + 3.6), mat=bone_, tag="bow",
               rot=("x", -22.5 * sgn, (0, ty, z0)))
        bw.add("tip_" + k, (-1.0, ty + (1.4 if sgn > 0 else -5.0), z0 + 2.0, 1.0, ty + (5.0 if sgn > 0 else -1.4),
                            z0 + 4.2), mat=ice, tag="icicle")
    bw.add("string", (-0.2, y0 - 13.0, z0 - 1.8, 0.2, y0 + 13.0, z0 - 1.4), mat=ice_l, tag="string")
    worn(b, fur_d, ("fur",), 19, reach=3.0, share=0.4)
    settled(b, rime, ("fur",), 29, share=0.5, drip=0.2)
    hems(b, ("fur", "cloth"), amount=0.1)
    lit(b)
    b.point("hand_r", B["arm_r"], (0, -18.8, 0))
    b.point("hand_l", B["arm_l"], (0, -18.8, 0))
    b.point("head", B["head"], (0, 4, 0))
    return b


# ================================================================================================ the Glacier Brute
def glacier_brute():
    """A man of the garrison the glacier grew over and did not kill. Shoulders of solid ice with the plate still
    inside them, a small head in a bascinet gone white, a beard of icicles. On the left arm a tower shield of
    clear ice he holds before him; the right fist is lost in a block of ice he hits with."""
    b = Boss("mob_f2_brute")
    b.size, b.scale_ref = 1.15, 1.0
    steel, steel_d, mail, pad, ice, ice_d, ice_l, rime, skin, leather, navy_d, glow_, void = ramps(
        b, STEEL, STEEL_D, MAIL, PAD, ICE, ICE_D, ICE_L, RIME, SKIN, LEATHER_D, NAVY_D, GLOW, VOID)
    B = bones(b, hip=24, chest=10, neck=16, hunch=14, shoulder=11.4, arm_y=14, leg_x=4.4, head_z=2.6,
              head_back=0.9, arm_rest=(12, 0, 8))
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("hips", (-6.4, -3.0, -4.2, 6.4, 6.0, 4.4), mat=pad, tag="cloth")
    p.add("belt", (-6.9, 3.2, -4.7, 6.9, 5.6, 4.9), mat=leather, tag="trim")
    p.add("fauld", (-6.6, -6.0, 3.6, 6.6, 3.2, 5.2), mat=mail, tag="mail")
    p.add("fauld_back", (-6.6, -6.0, -5.0, 6.6, 3.2, -3.8), mat=mail, tag="mail")
    t = b.part("torso", B["chest"])
    t.add("belly", (-6.6, -2.0, -4.4, 6.6, 8.0, 5.4), mat=pad, tag="cloth")
    t.add("chest", (-7.8, 6.0, -5.0, 7.8, 16.0, 5.8), mat=mail, tag="mail")
    t.add("breast", (-6.0, 6.0, 5.8, 6.0, 14.0, 6.8), mat=steel, tag="plate")
    t.add("hump", (-6.6, 12.0, -6.6, 6.6, 18.0, 2.0), mat=pad, tag="cloth")
    t.add("tabard_scrap", (-3.0, -2.0, 5.4, 3.0, 6.0, 6.0), mat=navy_d, tag="cloth")
    ic = b.part("glacier", B["chest"])                  # the shoulders the glacier grew: ice over plate
    for side, n in SIDES:
        add(ic, "shoulder", (5.6, 10.0, -6.0, 14.2, 19.6, 5.8), side, mat=ice, tag="ice")
        add(ic, "shoulder_top", (6.4, 19.6, -4.6, 12.6, 22.4, 4.2), side, mat=ice_l, tag="ice")
        add(ic, "plate_in", (7.0, 12.0, -4.4, 12.6, 17.6, 4.4), side, mat=steel_d, tag="inner")
        shards(ic, "spike_" + n, ((side * 9.6, 22.0, -1.4, 4.2, 2.2, side), (side * 12.4, 19.2, 2.2, 3.2, 1.8, side),
                                  (side * 7.2, 21.4, 2.4, 3.0, 1.6, 0)), ice_l)
        for i, (x, z, ln) in enumerate(((7.0, 4.4, 3.6), (10.6, 4.6, 5.0), (13.2, 0.0, 3.0), (9.0, -5.0, 4.0))):
            icicle(ic, "drip_%s%d" % (n, i), side * x, 10.0, z, ln, 1.2, mat=ice)
    h = b.part("head", B["head"])
    h.add("face", (-2.8, -0.6, -2.4, 2.8, 5.6, 2.9), mat=skin, tag="skin")
    h.add("bascinet", (-3.4, 3.4, -3.8, 3.4, 9.4, 3.2), mat=steel, tag="plate")
    h.add("point", (-1.6, 9.4, -3.0, 1.6, 11.0, 1.0), mat=steel, tag="plate")
    h.add("aventail", (-3.8, -2.2, -4.0, 3.8, 3.4, 1.4), mat=mail, tag="mail")
    h.add("helm_rime", (-3.6, 9.0, -4.0, 3.6, 9.8, 3.4), mat=rime, tag="rime")
    h.add("brow", (-2.8, 3.0, 2.9, 2.8, 3.8, 3.4), mat=steel_d, tag="plate")
    for i, (x, ln) in enumerate(((-2.0, 4.0), (-0.7, 5.6), (0.6, 4.6), (1.9, 3.4))):
        icicle(h, "beard%d" % i, x, 0.4, 2.6, ln, 1.1, mat=ice_l)
    g = b.part("glow", B["head"], bright=True)
    both(g, "eye", (0.6, 2.0, 2.95, 1.8, 2.9, 3.2), mat=glow_, tag="light")
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "upper", (-2.6, -11.0, -2.6, 2.6, 1.0, 2.6), side, mat=pad, tag="cloth")
        add(a, "fore", (-2.3, -19.4, -2.3, 2.3, -11.0, 2.3), side, mat=mail, tag="mail")
        add(a, "vambrace", (-2.7, -18.0, -2.7, 2.7, -12.6, 2.7), side, mat=steel, tag="plate")
        leg = b.part("leg_" + n, B["leg_" + n])
        add(leg, "thigh", (-2.8, -10.4, -2.8, 2.8, 0.6, 2.8), side, mat=pad, tag="cloth")
        add(leg, "greave", (-2.9, -21.0, -2.9, 2.9, -10.4, 3.1), side, mat=steel_d, tag="plate")
        add(leg, "foot", (-2.9, -23.0, -2.9, 2.9, -20.6, 5.4), side, mat=steel_d, tag="plate")
        add(leg, "ice", (-3.3, -23.2, -3.3, 3.3, -17.6, 3.5), side, mat=ice, tag="ice")
    a = b.get("arm_l")
    a.add("fist", (-2.2, -22.6, -2.2, 2.2, -19.4, 2.4), mat=leather, tag="trim")
    sh = b.part("shield", B["arm_l"])                   # the tower shield: clear ice, the arm behind it
    sh.add("slab", (-12.6, -30.0, 3.4, 4.2, 1.0, 6.2), mat=ice, tag="ice")
    sh.add("rim_top", (-12.0, 1.0, 3.8, 3.6, 2.6, 5.8), mat=ice_l, tag="ice")
    sh.add("boss", (-6.2, -16.4, 6.2, -2.0, -11.6, 7.6), mat=ice_l, tag="ice")
    sh.add("plate_in", (-9.0, -20.0, 4.2, 1.0, -6.0, 4.6), mat=steel_d, tag="inner")
    sh.add("strap", (-2.6, -15.0, 2.6, 2.6, -13.0, 3.4), mat=leather, tag="trim")
    for i, (x, ln) in enumerate(((-11.0, 3.0), (-7.0, 4.6), (-2.4, 2.4), (2.2, 3.8))):
        icicle(sh, "drip%d" % i, x, -30.0, 4.8, ln, 1.2, mat=ice)
    mb = b.part("maul", B["arm_r"])                     # the right fist in its block of ice
    mb.add("block", (-4.6, -29.0, -4.4, 4.6, -18.6, 4.8), mat=ice, tag="ice")
    mb.add("block_top", (-3.8, -18.6, -3.6, 3.8, -16.8, 4.0), mat=ice_l, tag="ice")
    mb.add("fist_in", (-2.0, -24.6, -2.0, 2.0, -20.0, 2.2), mat=leather, tag="inner")
    shards(mb, "knuckle", ((-2.6, -23.0, 4.8, 3.0, 1.8, 0), (1.4, -25.0, 4.8, 3.6, 1.8, 0)), ice_l)
    worn(b, steel_d, ("mail",), 9, reach=3.0, share=0.4)
    settled(b, rime, ("plate", "cloth", "mail"), 31, share=0.4, drip=0.15)
    hems(b, ("cloth",), amount=0.12)
    lit(b)

    @b.paint
    def _glacier(P):
        # clear ice: lighter at its upper edge, cracks across it, and what it holds shows dark through it
        if P.tag == "ice" and sides(P):
            clear_ice(P, 5)
        if P.tag == "inner":
            P.light -= 0.18
    b.point("hand_r", B["arm_r"], (0, -24, 0))
    b.point("hand_l", B["arm_l"], (0, -21, 0))
    b.point("shield", B["arm_l"], (1.0, -14.0, 6.0))
    b.point("head", B["head"], (0, 4, 0))
    return b


# ================================================================================================ the Chill Wisp
def chill_wisp():
    """What the cold leaves of a man who froze on the walls: a veil of frost a hand over the floor, ribs of ice
    round a cold light where the heart was, thin arms held out, and a crown of shards hanging over a hood with
    nothing in it but two lights. It trails mist."""
    b = Boss("mob_f2_wisp")
    b.size, b.scale_ref = 1.05, 1.0
    veil, veil_d, frost, ice, ice_l, glow_, white, void = ramps(
        b, "#c6d9e6", "#8ea9bd", RIME, ICE, ICE_L, GLOW, GLOW_W, VOID)
    B = bones(b, hip=33, chest=7, neck=15, hunch=6, shoulder=6.0, arm_y=12, legs=False, tails=2, head_z=0.8,
              head_back=1.2, arm_rest=(26, 0, 18))
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("waist", (-3.8, -4.0, -2.4, 3.8, 7.6, 2.6), mat=veil, tag="veil")
    t = b.part("torso", B["chest"])
    t.add("back", (-4.6, 0.0, -2.8, 4.6, 13.0, -1.0), mat=veil, tag="veil")
    t.add("shoulders", (-6.0, 10.6, -2.8, 6.0, 13.6, 2.4), mat=veil, tag="veil")
    both(t, "side", (3.4, 0.0, -1.0, 4.6, 11.0, 2.2), mat=veil_d, tag="veil")
    for i, y in enumerate((2.6, 5.0, 7.4, 9.8)):
        t.add("rib%d" % i, (-3.6, y, 2.2, 3.6, y + 1.0, 2.8), mat=ice_l, tag="rib")
    t.add("breastbone", (-0.5, 2.2, 2.4, 0.5, 11.0, 3.0), mat=ice_l, tag="rib")
    g = b.part("glow", B["chest"], bright=True)         # the cold light where the heart was
    g.add("heart", (-1.8, 4.4, -0.6, 1.8, 9.0, 2.2), mat=glow_, tag="light")
    g.add("core", (-0.9, 5.4, 0.0, 0.9, 8.0, 2.4), mat=white, tag="light")
    h = b.part("head", B["head"])
    h.add("hood", (-3.6, 0.0, -3.8, 3.6, 8.6, 2.6), mat=veil, tag="veil")
    h.add("hood_peak", (-2.4, 6.6, -5.4, 2.4, 9.4, -2.8), mat=veil_d, tag="veil")
    h.add("hollow", (-2.6, 0.8, 2.5, 2.6, 6.6, 2.7), mat=void, tag="ink")
    both(h, "hood_rim", (2.6, 0.0, 2.2, 3.8, 8.0, 3.2), mat=veil_d, tag="veil")
    h.add("hood_brow", (-3.6, 6.6, 2.2, 3.6, 8.6, 3.2), mat=veil_d, tag="veil")
    gh = b.part("eyes", B["head"], bright=True)
    both(gh, "eye", (0.7, 3.8, 2.7, 1.9, 5.0, 2.9), mat=white, tag="light")
    cr = b.part("crown", B["head"])                      # the shards hang over the head, not on it
    shards(cr, "shard", ((0.0, 11.0, -0.6, 4.6, 1.4, 0), (2.4, 10.4, -0.4, 3.4, 1.2, -1), (-2.4, 10.4, -0.4, 3.4, 1.2, 1),
                         (4.2, 9.4, -0.8, 2.4, 1.0, -1), (-4.2, 9.4, -0.8, 2.4, 1.0, 1), (0.0, 10.6, -3.2, 2.6, 1.0, 0)),
           ice_l)
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "sleeve", (-1.6, -7.0, -1.6, 1.6, 1.0, 1.6), side, mat=veil, tag="veil")
        add(a, "drape", (-1.4, -13.0, -2.0, 1.2, -5.0, -0.6), side, mat=veil_d, tag="veil")
        add(a, "fore", (-0.9, -15.0, -0.9, 0.9, -7.0, 0.9), side, mat=ice, tag="ice")
        for i, (dx, dz, ln) in enumerate(((-0.7, 0.6, 3.6), (0.0, 1.0, 4.4), (0.7, 0.6, 3.4))):
            icicle(a, "claw%d" % i, dx, -15.0, dz, ln, 0.6, mat=ice_l)
    for i, (name, w, ln) in enumerate((("tail1", 4.8, 10.0), ("tail2", 4.0, 9.0))):
        q = b.part(name, B[name])
        q.add("mist", (-w, -ln, -2.6, w, 2.0, 2.8), mat=veil, tag="veil")
        for j, (x, tw, tl, z) in enumerate(((-w + 0.4, 1.8, 5.0, 1.2), (-1.0, 2.0, 7.0, 1.2), (w - 2.2, 1.8, 4.0, 1.0),
                                            (-1.6, 2.2, 6.0, -2.2))):
            q.add("tatter%d" % j, (x, -ln - tl, z, x + tw, -ln, z + 1.0), mat=veil_d if j % 2 else veil,
                  tag="tatter")
    worn(b, veil_d, ("veil", "tatter"), 37, reach=4.0, share=0.3)
    glow(b, ("rib",), 0.12)
    lit(b)

    @b.paint
    def _veil(P):
        # the veil falls in thin folds and lets the light through at its edges
        if P.tag in ("veil", "tatter") and sides(P):
            along = P.x if P.face.dir in ("north", "south") else P.z
            P.light[np.mod(np.floor(along), 3) == 1] -= 0.07
            P.light[:, :1] += 0.08
    b.point("hand_r", B["arm_r"], (0, -16, 0.6))
    b.point("hand_l", B["arm_l"], (0, -16, 0.6))
    b.point("head", B["head"], (0, 4, 0))
    b.point("heart", B["chest"], (0, 6.8, 1.2))
    return b


# ================================================================================================ the Frost Marshal
def frost_marshal():
    """The Warden of a room: the garrison's officer, half again a man. Plate under a navy sash with the anchor on
    its badge, a cloak frozen into folds that hold their shape, a crested helm whose crest froze into a fin of
    ice, a closed visor with the cold looking out. A partisan in the right hand; the left hand open, and in it the
    frost he throws."""
    b = Boss("mob_f2_marshal")
    b.size, b.scale_ref = 1.36, 1.5
    steel, steel_d, steel_l, navy, navy_d, fur, rime, ice, ice_l, leather, wood, glow_, white, void = ramps(
        b, STEEL, STEEL_D, STEEL_L, NAVY, NAVY_D, FUR, RIME, ICE, ICE_L, LEATHER_D, WOOD, GLOW, GLOW_W, VOID)
    B = bones(b, hip=27, chest=10, neck=19, hunch=3, shoulder=12.4, arm_y=16, leg_x=4.4, head_z=1.0,
              arm_rest=(12, 0, 6))
    B["cape"] = b.bone("cape", B["chest"], (0, 17.0, -5.6))
    B["tabard"] = b.bone("tabard", B["hips"], (0, 2.0, 5.6))
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("waist", (-7.0, -2.0, -4.6, 7.0, 7.0, 5.0), mat=steel_d, tag="plate")
    p.add("belt", (-7.5, 3.6, -5.1, 7.5, 6.4, 5.5), mat=leather, tag="trim")
    p.add("buckle", (-1.8, 3.0, 5.5, 1.8, 7.0, 6.3), mat=steel_l, tag="trim")
    both(p, "tasset", (4.6, -9.0, -4.0, 8.4, 4.0, 5.0), mat=steel, tag="plate")
    p.add("tasset_back", (-6.0, -8.0, -5.4, 6.0, 4.0, -4.2), mat=steel, tag="plate")
    tb = b.part("tabard", B["tabard"])
    tb.add("cloth", (-4.4, -20.0, -0.4, 4.4, 1.0, 0.6), mat=navy, tag="tabard")
    tb.add("hem", (-4.4, -21.4, -0.4, 4.4, -20.0, 0.6), mat=rime, tag="rime")
    t = b.part("torso", B["chest"])
    t.add("breast", (-8.4, 0.0, -5.0, 8.4, 16.0, 5.8), mat=steel, tag="plate")
    t.add("plackart", (-6.6, -2.0, 4.4, 6.6, 7.0, 6.4), mat=steel_d, tag="plate")
    t.add("gorget", (-5.6, 15.0, -4.4, 5.6, 19.0, 4.8), mat=steel_d, tag="plate")
    t.add("sash", (-1.4, -1.0, 5.8, 1.4, 17.0, 6.6), mat=navy, tag="sash", rot=("z", 22.5, (0, 8.0, 6.2)))
    t.add("badge", (-2.6, 9.0, 6.4, 1.8, 14.0, 7.2), mat=steel_l, tag="badge")
    both(t, "pauldron", (7.6, 11.6, -5.4, 14.2, 18.0, 5.4), mat=steel, tag="plate")
    both(t, "pauldron_low", (8.4, 8.6, -5.0, 14.6, 11.6, 5.0), mat=steel_d, tag="plate")
    both(t, "fur", (6.8, 17.6, -5.6, 12.6, 20.0, 4.0), mat=fur, tag="fur")
    t.add("collar_fur", (-6.8, 17.6, -6.2, 6.8, 21.0, -2.0), mat=fur, tag="fur")
    cp = b.part("cape", B["cape"])                       # the cloak, frozen into folds that keep their shape
    cp.add("cloth", (-9.6, -40.0, -1.6, 9.6, 0.0, 0.0), mat=navy_d, tag="cape")
    for i, x in enumerate((-7.0, -2.4, 2.2, 6.8)):
        cp.add("fold%d" % i, (x - 1.0, -40.0, -2.4, x + 1.0, -2.0, -1.6), mat=navy, tag="cape")
    cp.add("hem", (-9.8, -41.6, -2.6, 9.8, -40.0, 0.2), mat=rime, tag="rime")
    for i, (x, ln) in enumerate(((-8.0, 4.0), (-4.6, 5.2), (-1.0, 3.4), (2.4, 4.8), (5.8, 4.4), (8.6, 2.8))):
        icicle(cp, "hem_ice%d" % i, x, -41.6, -1.2, ln, 1.2, mat=ice)
    h = b.part("head", B["head"])
    h.add("helm", (-4.6, 0.0, -4.8, 4.6, 11.0, 4.6), mat=steel, tag="plate")
    h.add("visor", (-4.2, 1.6, 4.6, 4.2, 8.4, 5.8), mat=steel_d, tag="plate")
    h.add("slit", (-3.4, 5.4, 5.8, 3.4, 6.4, 5.9), mat=void, tag="ink")
    h.add("breaths", (-2.4, 2.2, 5.8, 2.4, 4.0, 5.9), mat=void, tag="ink")
    h.add("brow", (-4.8, 8.4, 4.4, 4.8, 9.6, 6.0), mat=steel_l, tag="trim")
    h.add("comb", (-0.8, 11.0, -4.0, 0.8, 13.0, 3.6), mat=steel_l, tag="trim")
    h.add("rime_top", (-4.8, 10.6, -5.0, 4.8, 11.6, 4.8), mat=rime, tag="rime")
    shards(h, "crest", ((0.0, 12.6, 2.4, 5.0, 1.2, 0), (0.0, 12.6, -0.4, 7.4, 1.4, 0), (0.0, 12.6, -3.2, 6.0, 1.2, 0),
                        (0.0, 11.6, -5.4, 3.6, 1.0, 0)), ice_l)
    g = b.part("glow", B["head"], bright=True)
    both(g, "eye", (0.9, 5.5, 5.85, 2.6, 6.3, 6.0), mat=glow_, tag="light")
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "upper", (-3.0, -12.0, -3.0, 3.0, 2.0, 3.0), side, mat=steel_d, tag="plate")
        add(a, "couter", (-3.6, -14.6, -3.4, 3.6, -10.6, 3.8), side, mat=steel, tag="plate")
        add(a, "vambrace", (-2.7, -21.0, -2.7, 2.7, -14.6, 2.7), side, mat=steel, tag="plate")
        add(a, "gauntlet", (-3.0, -25.4, -3.0, 3.0, -21.0, 3.2), side, mat=steel_d, tag="plate")
        icicle(a, "elbow_ice", side * 0.6, -14.6, -3.0, 3.6, 1.2, mat=ice)
        leg = b.part("leg_" + n, B["leg_" + n])
        add(leg, "cuisse", (-3.0, -13.0, -3.0, 3.0, 0.6, 3.2), side, mat=steel, tag="plate")
        add(leg, "poleyn", (-2.8, -15.0, 2.4, 2.8, -11.6, 4.4), side, mat=steel_l, tag="trim")
        add(leg, "greave", (-3.0, -24.6, -3.0, 3.0, -13.0, 3.2), side, mat=steel_d, tag="plate")
        add(leg, "sabaton", (-3.2, -26.0, -3.2, 3.2, -23.0, 6.6), side, mat=steel, tag="plate")
        add(leg, "snow", (-3.4, -26.2, -3.4, 3.4, -21.6, 3.6), side, mat=rime, tag="rime")
    # the partisan: along +z through the right fist, tipped up 45 degrees; two parts (a model holds 47 px), the
    # join under a steel ring
    pt = b.part("partisan", B["arm_r"])
    tilt = ("x", -45, (0, -23.2, 0))
    pt.add("shaft", (-0.9, -24.1, -22.0, 0.9, -22.3, 18.0), mat=wood, tag="wood", rot=tilt)
    pt.add("butt", (-1.1, -24.3, -23.6, 1.1, -22.1, -22.0), mat=steel_d, tag="plate", rot=tilt)
    ph = b.part("partisan_head", B["arm_r"])
    ph.add("shaft", (-0.9, -24.1, 18.0, 0.9, -22.3, 38.0), mat=wood, tag="wood", rot=tilt)
    ph.add("ring", (-1.2, -24.4, 16.8, 1.2, -22.0, 19.2), mat=steel_d, tag="plate", rot=tilt)
    ph.add("socket", (-1.3, -24.5, 37.0, 1.3, -21.9, 41.0), mat=steel_d, tag="plate", rot=tilt)
    ph.add("blade", (-0.5, -26.0, 41.0, 0.5, -20.4, 52.0), mat=steel_l, tag="blade", rot=tilt)
    ph.add("point", (-0.4, -24.4, 52.0, 0.4, -22.0, 56.0), mat=steel_l, tag="blade", rot=tilt)
    ph.add("lugs", (-0.5, -28.6, 40.0, 0.5, -17.8, 42.0), mat=steel, tag="plate", rot=tilt)
    ph.add("tassel", (-1.0, -27.4, 35.0, 1.0, -23.6, 36.6), mat=navy, tag="sash", rot=tilt)
    ph.add("rime", (-1.0, -22.3, 20.0, 1.0, -21.7, 34.0), mat=rime, tag="rime", rot=tilt)
    fr = b.part("frost", B["arm_l"], bright=True)        # the frost in the open left hand
    fr.add("orb", (-1.8, -28.6, 1.0, 1.8, -25.0, 4.6), mat=glow_, tag="light")
    fr.add("core", (-1.0, -27.8, 1.8, 1.0, -25.8, 3.8), mat=white, tag="light", inflate=0.05)
    shards(fr, "spark", ((0.0, -25.0, 2.8, 2.2, 0.8, 0), (1.6, -26.4, 3.0, 1.6, 0.6, -1), (-1.6, -26.4, 3.0, 1.6, 0.6, 1)),
           glow_, tag="light")
    edge(b, steel_l, ("plate",), rows=1, where="top")
    rivets(b, steel_l, ("plate",), every=4)
    settled(b, rime, ("plate", "fur"), 41, share=0.55, drip=0.25)
    hems(b, ("cape", "tabard"), amount=0.12)
    lit(b)

    @b.paint
    def _marshal(P):
        # the anchor on the tabard and on the badge; the frozen cloak's folds catch the light
        if P.tag in ("tabard", "badge") and P.face.dir == "south":
            h_, w_ = P.ramp.shape
            if h_ >= 5 and w_ >= 5:
                P.set(anchor_mask(h_, w_), rime if P.tag == "tabard" else steel_d)
        if P.tag == "cape" and sides(P):
            P.light[:, :1] += 0.06
        if P.tag == "blade" and sides(P):
            P.light[:, :1] += 0.14
    b.point("hand_r", B["arm_r"], (0, -23.2, 0))
    b.point("hand_l", B["arm_l"], (0, -26.8, 2.8))
    b.point("weapon", B["arm_r"], (0, 15.0, 37.0))
    b.point("head", B["head"], (0, 5, 0))
    b.point("mouth", B["head"], (0, 3, 6))
    return b


# ================================================================================================ the Frostbound
def frostbound():
    """The last of the watch. When the anchor chains were cut he stayed at his post on the lake, and the cold kept
    him there: six blocks of blue steel under a crust of rime, icicles hanging off every lower edge, a great helm
    with a T for a visor and the cold looking out of it, a crown of ice grown on its top. A mantle of white fur
    and navy frozen into stiff folds, the garrison's anchor raised on the breastplate, a skirt of plates. In the
    right fist a glaive longer than he is tall: an ash-grey haft bound in rime, a long single-edged blade with a
    hook on its back.

    The rime is in parts of its own (rime_head, rime_chest, rime_arm_l/r, rime_leg_l/r): the director hides or
    sheds them by the prefix "rime" when he thaws, and what is left is bare blue steel. The glaive is a part on a
    bone of its own (glaive) in the right fist; the haft runs along that bone's +y, blade up."""
    b = Boss("mob_f2_frostbound")
    b.size, b.scale_ref = 1.75, 2.6
    steel, steel_d, steel_l, rime, rime_d, ice, ice_l, navy, navy_d, fur, fur_d, leather, ash, glow_, white, void = \
        ramps(b, STEEL, STEEL_D, STEEL_L, RIME, RIME_D, ICE, ICE_L, NAVY, NAVY_D, FUR, FUR_D, LEATHER_D, "#6c6a66",
              GLOW, GLOW_W, VOID, noise_=0.012)

    hips = b.bone("hips", None, (0, 40, 0))
    chest = b.bone("chest", hips, (0, 9, 0), rest=(-4, 0, 0))
    head = b.bone("head", chest, (0, 29, 1.5), rest=(4, 0, 0))
    cape = b.bone("cape", chest, (0, 27, -10.6))
    tabard = b.bone("tabard", hips, (0, -1, 10.4))

    p = b.part("pelvis", hips, shadow=True)
    p.add("waist", (-12, -6, -8.4, 12, 8, 8.6), mat=steel_d, tag="plate")
    p.add("belt", (-13, 1.6, -9.2, 13, 7.0, 9.6), mat=leather, tag="belt")
    p.add("buckle", (-3.2, 0.8, 9.6, 3.2, 7.8, 11.0), mat=steel_l, tag="trim")
    both(p, "tasset", (8.6, -14, -8.6, 15.4, 3, 8.8), mat=steel, tag="plate")
    both(p, "tasset_low", (9.4, -18, -7.6, 15.0, -14, 7.8), mat=steel_d, tag="plate")
    p.add("fauld_back", (-10, -14, -10.2, 10, 3, -8.2), mat=steel, tag="plate")

    tb = b.part("tabard", tabard)                         # the front skirt of plates
    for i, (y0, y1, w) in enumerate(((-7.0, 0.6, 9.6), (-13.6, -6.4, 9.0), (-20.4, -13.0, 8.2))):
        tb.add("lame%d" % i, (-w, y0, -0.6 + i * 0.5, w, y1, 1.6 + i * 0.5), mat=steel if i % 2 == 0 else steel_d,
               tag="plate")

    t = b.part("torso", chest)
    t.add("breast", (-15, -2, -9, 15, 26, 10.4), mat=steel, tag="plate")
    t.add("breast_front", (-12, 4, 10.4, 12, 24, 12.0), mat=steel, tag="breast")
    t.add("plackart", (-12.6, -8, -8, 12.6, -2, 10.6), mat=steel_d, tag="plate")
    t.add("backplate", (-14, 1, -10.6, 14, 25, -9), mat=steel_d, tag="plate")
    t.add("gorget", (-10, 26, -8, 10, 30, 9.6), mat=steel_d, tag="plate")
    t.add("collar", (-12.6, 25, -11.6, 12.6, 31.4, -3.0), mat=fur, tag="fur")
    both(t, "collar_side", (9.4, 25, -3.0, 12.6, 30.4, 6.0), mat=fur, tag="fur")
    for side, n in SIDES:
        # the pauldrons: three lames down the shoulder, the top one broad. A part of their own on the chest each:
        # with them the breastplate is 63 px wide, and a model holds 47
        pd = b.part("pauldron_" + n, chest)
        add(pd, "pauldron", (14.0, 20.0, -10.6, 30.0, 29.6, 10.6), side, mat=steel, tag="plate")
        add(pd, "pauldron_2", (17.0, 15.0, -9.6, 31.4, 20.4, 9.6), side, mat=steel_d, tag="plate")
        add(pd, "pauldron_3", (20.0, 10.6, -8.4, 31.0, 15.4, 8.4), side, mat=steel, tag="plate")
        add(pd, "pauldron_rim", (13.6, 28.6, -11.0, 30.6, 30.4, 11.0), side, mat=steel_l, tag="trim")

    ht = b.part("heart", chest, bright=True)              # the cold under the anchor
    ht.add("glow", (-1.6, 13.0, 12.0, 1.6, 16.0, 12.3), mat=glow_, tag="light")

    # the mantle, frozen stiff, under a shoulder cape with the fur on it. Two parts on the cape bone (a model holds
    # 47 px and the mantle hangs 71): the shoulder cape, and the mantle whose top sits inside it
    cp = b.part("cape", cape)
    cp.add("fur", (-18, -8, -4.0, 18, 2, 0.6), mat=fur, tag="fur")
    cp.add("shoulder", (-18.4, -30, -5.4, 18.4, -6, 0.4), mat=navy, tag="cape")
    for i, x in enumerate((-12.0, 0.0, 12.0)):
        cp.add("shoulder_fold%d" % i, (x - 1.8, -30, -6.4, x + 1.8, -7, -5.4), mat=navy_d, tag="cape")
    cp.add("shoulder_hem", (-18.6, -31.2, -6.6, 18.6, -30, 0.6), mat=rime, tag="rime")
    for i, (x, ln) in enumerate(((-15.6, 2.6), (-8.0, 3.4), (-2.0, 2.2), (5.0, 3.0), (11.6, 2.4), (16.4, 1.8))):
        icicle(cp, "shoulder_ice%d" % i, x, -31.2, -4.6, ln, 1.4, mat=ice)
    cm = b.part("cape_mantle", cape)
    cm.add("cloth", (-17, -58, -3.0, 17, -24, 0.0), mat=navy_d, tag="cape")
    for i, x in enumerate((-13.0, -6.4, 0.0, 6.4, 13.0)):
        cm.add("fold%d" % i, (x - 1.6, -58, -4.2, x + 1.6, -24, -3.0), mat=navy, tag="cape")
    cm.add("hem", (-17.4, -60.4, -4.4, 17.4, -58, 0.4), mat=rime, tag="rime")
    for i, (x, ln) in enumerate(((-14.6, 6.0), (-9.0, 9.0), (-3.4, 5.0), (2.0, 8.0), (7.6, 6.4), (13.4, 4.4))):
        icicle(cm, "hem_ice%d" % i, x, -60.4, -2.0, ln, 1.8, mat=ice)

    h = b.part("head", head)                              # the great helm
    h.add("helm", (-9.4, 0, -9.6, 9.4, 21, 9.4), mat=steel, tag="plate")
    h.add("helm_top", (-8.0, 21, -8.2, 8.0, 23.4, 8.0), mat=steel_d, tag="plate")
    h.add("face", (-8.6, 1.2, 9.4, 8.6, 18.6, 10.8), mat=steel, tag="plate")
    h.add("brow", (-9.8, 13.0, 9.0, 9.8, 15.6, 11.8), mat=steel_l, tag="trim")
    h.add("ridge", (-1.4, 15.6, 9.4, 1.4, 22.6, 11.4), mat=steel_l, tag="trim")
    h.add("slit_dark", (-7.0, 10.6, 10.8, 7.0, 12.6, 10.9), mat=void, tag="ink")
    h.add("stem_dark", (-1.4, 3.0, 10.8, 1.4, 10.6, 10.9), mat=void, tag="ink")
    both(h, "breaths", (3.2, 3.2, 10.8, 6.6, 4.2, 10.9), mat=void, tag="ink")
    both(h, "rivet_band", (9.0, 6.0, -9.8, 9.8, 7.6, 9.8), mat=steel_d, tag="trim")
    e = b.part("eyes", head, bright=True)                 # the cold in the visor
    e.add("slit", (-6.4, 10.9, 10.9, 6.4, 12.3, 11.1), mat=glow_, tag="light")
    both(e, "eye", (2.0, 10.6, 11.0, 4.8, 12.6, 11.3), mat=white, tag="light")
    e.add("stem", (-0.8, 4.4, 10.9, 0.8, 10.6, 11.1), mat=glow_, tag="light")

    rh = b.part("rime_head", head)                        # the crown of ice and the crust: shed at the thaw
    rh.add("crust", (-9.8, 20.6, -10.0, 9.8, 22.0, 9.8), mat=rime, tag="rime")
    rh.add("brow_crust", (-10.2, 15.4, 9.0, 10.2, 16.4, 12.2), mat=rime, tag="rime")
    shards(rh, "crown", ((0.0, 23.4, 0.0, 10.0, 2.6, 0), (4.6, 22.6, 1.2, 7.0, 2.2, -1), (-4.6, 22.6, 1.2, 7.0, 2.2, 1),
                         (7.6, 21.6, -2.0, 5.0, 1.8, -1), (-7.6, 21.6, -2.0, 5.0, 1.8, 1), (2.4, 22.6, -5.6, 6.0, 2.0, -1),
                         (-2.4, 22.6, -5.6, 6.0, 2.0, 1), (0.0, 22.0, 6.4, 4.4, 1.6, 0)), ice_l)
    for i, (x, z, ln) in enumerate(((-8.0, 11.6, 4.0), (-4.4, 12.0, 2.6), (4.0, 12.0, 3.4), (8.2, 11.4, 5.0),
                                    (9.8, 2.0, 4.4), (-9.8, -3.0, 3.6))):
        icicle(rh, "brow_ice%d" % i, x, 15.4, z, ln, 1.4, mat=ice)

    rc = b.part("rime_chest", chest)                      # the crust on the breast; each shoulder's crust, with the
    for side, n in SIDES:                                 # icicles off the pauldron, is a rime part of its own
        rp = b.part("rime_pauldron_" + n, chest)
        add(rp, "on_pauldron", (13.4, 29.6, -10.8, 30.4, 32.0, 10.8), side, mat=rime, tag="rime")
        shards(rp, "spikes_" + n, ((side * 24.0, 31.6, -4.0, 6.0, 2.4, side), (side * 19.0, 31.6, 4.0, 4.6, 2.0, 0),
                                   (side * 27.4, 31.0, 5.4, 4.0, 1.8, side)), ice_l)
        for i, (x, z, ln) in enumerate(((21.0, 8.6, 6.0), (25.4, 7.0, 9.0), (29.6, 2.0, 5.0), (26.0, -6.4, 7.0),
                                        (21.6, -8.2, 4.4))):
            icicle(rp, "drip_%s%d" % (n, i), side * x, 10.6, z, ln, 1.6, mat=ice)
    rc.add("breast_crust", (-12.4, 23.6, 10.2, 12.4, 25.2, 12.4), mat=rime, tag="rime")
    for i, (x, ln) in enumerate(((-9.0, 5.0), (-4.6, 3.4), (5.0, 4.4), (9.4, 6.0))):
        icicle(rc, "plack_ice%d" % i, x, -8.0, 9.6, ln, 1.6, mat=ice)

    for side, n in SIDES:
        arm = b.bone("arm_" + n, chest, (side * 24, 22, 0))
        fore = b.bone("fore_" + n, arm, (side * 1, -20, 0), rest=(12, 0, 0))
        a = b.part("arm_" + n, arm)
        add(a, "upper", (-5.4, -21, -5.4, 5.4, -2, 5.4), side, mat=steel_d, tag="plate")
        add(a, "rerebrace", (-6.0, -17, -6.0, 6.0, -8, 6.0), side, mat=steel, tag="plate")
        f = b.part("fore_" + n, fore)
        add(f, "couter", (-6.4, -3.6, -6.6, 6.4, 3.4, 6.0), side, mat=steel_l, tag="trim")
        add(f, "couter_wing", (6.4, -2.6, -3.0, 8.6, 2.6, 3.0), side, mat=steel, tag="plate")
        add(f, "vambrace", (-5.8, -17, -5.8, 5.8, -2, 5.8), side, mat=steel, tag="plate")
        add(f, "cuff", (-6.6, -18.6, -6.6, 6.6, -15, 6.6), side, mat=steel_d, tag="plate")
        add(f, "gauntlet", (-6.0, -26, -6.0, 6.0, -18.6, 6.4), side, mat=steel_d, tag="plate")
        add(f, "knuckles", (-6.4, -25.2, 2.8, 6.4, -21.4, 7.4), side, mat=steel_l, tag="trim")
        ra = b.part("rime_arm_" + n, fore)
        add(ra, "crust", (-6.2, -12.0, -6.2, 6.2, -2.0, 6.2), side, mat=rime_d, tag="rime")
        add(ra, "couter_crust", (-6.8, 3.4, -6.8, 6.8, 4.6, 6.4), side, mat=rime, tag="rime")
        for i, (x, z, ln) in enumerate(((0.0, -6.0, 7.0), (4.0, -5.2, 4.6), (-3.6, -5.6, 5.4))):
            icicle(ra, "elbow_ice%d" % i, side * x, -3.6, z, ln, 1.6, mat=ice)
        leg = b.bone("leg_" + n, hips, (side * 8.6, -2, 0))
        shin = b.bone("shin_" + n, leg, (0, -18, 0))
        l = b.part("leg_" + n, leg)
        add(l, "cuisse", (-6.6, -19, -6.6, 6.6, 2, 6.8), side, mat=steel, tag="plate")
        add(l, "poleyn", (-5.6, -21.6, 4.6, 5.6, -14.4, 9.6), side, mat=steel_l, tag="trim")
        add(l, "poleyn_wing", (5.6, -20.4, 1.6, 7.6, -15.4, 7.6), side, mat=steel, tag="plate")
        k = b.part("shin_" + n, shin)
        add(k, "greave", (-6.0, -16, -6.0, 6.0, 1, 6.8), side, mat=steel_d, tag="plate")
        add(k, "greave_front", (-4.4, -15, 6.8, 4.4, -1, 8.0), side, mat=steel, tag="plate")
        add(k, "sabaton", (-6.8, -22, -7.6, 6.8, -15.6, 10.6), side, mat=steel, tag="foot")
        add(k, "toe", (-6.0, -22, 10.6, 6.0, -18.4, 14.6), side, mat=steel_d, tag="foot")
        rl = b.part("rime_leg_" + n, shin)                # the lake's ice up to his shins
        add(rl, "ice", (-7.4, -22.4, -8.2, 7.4, -9.0, 9.0), side, mat=ice, tag="ice")
        add(rl, "ice_top", (-6.4, -9.0, -7.0, 6.4, -6.4, 7.6), side, mat=ice_l, tag="ice")
        add(rl, "toe_ice", (-6.6, -22.4, 9.0, 6.6, -16.6, 15.2), side, mat=ice, tag="ice")
        b.point("hand_" + n, fore, (side * 0.3, -22, 0))
        b.point("foot_" + n, shin, (0, -22, 3))

    # the glaive: its bone in the right fist; the haft along +y in front of the fist, blade up, edge forward
    fore_r = [bn for bn in b.bones if bn.name == "fore_r"][0]
    gl = b.bone("glaive", fore_r, (-0.3, -22, 8.6), rest=(-14, 0, 0))
    # 130 px of glaive, and a model holds 47: three parts on the bone, the joins under a binding and the collar
    g = b.part("glaive", gl)                              # the butt end, through the fist
    g.add("haft", (-1.6, -27, -1.6, 1.6, 16, 1.6), mat=ash, tag="haft")
    g.add("butt", (-2.2, -30, -2.2, 2.2, -27, 2.2), mat=steel_d, tag="plate")
    g.add("binding0", (-2.0, -8.0, -2.0, 2.0, -5.8, 2.0), mat=steel_d, tag="trim")
    gh = b.part("glaive_haft", gl)                        # the upper haft and the socket
    gh.add("haft", (-1.6, 16, -1.6, 1.6, 56, 1.6), mat=ash, tag="haft")
    for i, y in enumerate((14.9, 30.0, 45.0)):
        gh.add("binding%d" % (i + 1), (-2.0, y, -2.0, 2.0, y + 2.2, 2.0), mat=leather if i % 2 == 0 else steel_d,
               tag="trim")
    gh.add("socket", (-2.4, 54, -2.6, 2.4, 61, 2.6), mat=steel_d, tag="plate")
    gh.add("collar", (-2.8, 59.6, -3.0, 2.8, 61.6, 3.0), mat=steel_l, tag="trim")
    gb = b.part("glaive_blade", gl)                       # the blade and its hook
    gb.add("blade_low", (-0.9, 61, -2.8, 0.9, 80, 8.0), mat=steel_l, tag="blade")
    gb.add("blade_up", (-0.8, 80, -0.8, 0.8, 90, 8.6), mat=steel_l, tag="blade")
    gb.add("blade_tip", (-0.6, 90, 2.4, 0.6, 96, 8.6), mat=steel_l, tag="blade")
    gb.add("blade_point", (-0.5, 96, 5.0, 0.5, 99.6, 8.2), mat=steel_l, tag="blade")
    gb.add("spine", (-1.2, 61, -3.6, 1.2, 81, -2.2), mat=steel, tag="plate")
    gb.add("hook", (-1.0, 64, -10.4, 1.0, 66.6, -3.6), mat=steel, tag="plate")
    gb.add("hook_tip", (-0.8, 66.6, -10.4, 0.8, 70.0, -8.6), mat=steel, tag="plate")
    ge = b.part("glaive_edge", gl, bright=True)           # rime on the edge: it catches what light there is
    ge.add("edge", (-1.0, 62, 8.0, 1.0, 80, 8.6), mat=rime, tag="edge")
    ge.add("edge_up", (-0.9, 80, 8.6, 0.9, 90, 9.2), mat=rime, tag="edge")
    ge.add("edge_tip", (-0.7, 90, 8.6, 0.7, 97, 9.2), mat=rime, tag="edge")

    b.point("weapon", gl, (0, 80, 5))
    b.point("glaive_tip", gl, (0, 96, 4))
    b.point("glaive_butt", gl, (0, -30, 0))
    b.point("head", head, (0, 12, 0))
    b.point("mouth", head, (0, 7.0, 12.0))
    b.point("heart", chest, (0, 14, 12.6))
    b.point("top", head, (0, 33, 0))

    edge(b, steel_l, ("plate", "breast"), rows=1, where="top")
    rivets(b, steel_l, ("belt", "plate"), every=5)
    worn(b, steel_d, ("foot",), 13, reach=2.0, share=0.4)
    settled(b, rime, ("plate", "fur", "cape"), 47, share=0.45, drip=0.3)
    hems(b, ("cape",), amount=0.12)
    glow(b, ("light",), 0.3)
    glow(b, ("edge",), 0.12)

    @b.paint
    def _steel(P):
        # the anchor raised on the breastplate; clear ice lighter at its top and cracked; the haft's grain; the
        # blade's bevel along its edge; the cape's folds
        if P.tag == "breast" and P.face.dir == "south":
            h_, w_ = P.ramp.shape
            m = anchor_mask(h_, w_)
            P.set(m, steel_l)
            P.light[m] += 0.08
        if P.tag == "ice" and sides(P):
            clear_ice(P, 9)
        if P.tag == "haft" and sides(P):
            P.light[np.mod(np.floor(P.y), 5.0) == 2] -= 0.06
        if P.tag == "blade" and sides(P):
            h_, w_ = P.ramp.shape
            P.light[:, -1:] += 0.16
        if P.tag == "cape" and sides(P):
            P.light[:, :1] += 0.06
    return b


# ================================================================================================ what flies
def _single(sid, part, build):
    b = Boss(sid)
    b.size, b.scale_ref = 1.0, 1.0
    bone = b.bone("hips", None, (0, 0, 0))
    q = b.part(part, bone)
    build(b, q)
    return b


def shot_icicle():
    """An icicle in the air: drawn facing whoever looks, so it lies across the picture, thick end behind, the point
    leading, a little frost smoking off its root."""
    def build(b, q):
        ice, ice_l, rime = ramps(b, ICE, ICE_L, RIME)
        tilt = ("z", 45, (0, 0, 0))
        q.add("root", (-9.0, -1.6, -1.6, -4.0, 1.6, 1.6), mat=ice, tag="ice", rot=tilt)
        q.add("body", (-4.0, -1.2, -1.2, 2.0, 1.2, 1.2), mat=ice, tag="ice", rot=tilt)
        q.add("taper", (2.0, -0.8, -0.8, 6.0, 0.8, 0.8), mat=ice_l, tag="ice", rot=tilt)
        q.add("point", (6.0, -0.4, -0.4, 9.0, 0.4, 0.4), mat=ice_l, tag="ice", rot=tilt)
        q.add("frost", (-10.4, -1.0, -1.0, -9.0, 1.0, 1.0), mat=rime, tag="rime", rot=tilt)
    return _single("mob_f2_icicle", "shot", build)


def all_f2():
    return [watchman(), frost_hound(), ice_archer(), glacier_brute(), chill_wisp(), frost_marshal(), frostbound(),
            shot_icicle()]


_WALK = {"leg_l": (-28, 0, 0), "leg_r": (24, 0, 0), "arm_l": (20, 0, 0), "arm_r": (-20, 0, 0), "chest": (-4, 6, 0)}
_WINDUP = {"chest": (14, -25, 0), "arm_r": (150, 0, -20), "arm_l": (-30, 0, 20), "head": (-10, 20, 0)}
POSES = {m: {"windup": _WINDUP, "walk": _WALK} for m in (
    "mob_f2_watchman", "mob_f2_archer", "mob_f2_brute", "mob_f2_marshal")}
POSES["mob_f2_hound"] = {"run": {"leg_l": (-26, 0, 0), "leg_r": (26, 0, 0), "arm_l": (20, 0, 0), "arm_r": (-20, 0, 0),
                                 "tail1": (-10, 0, 0)}}
POSES["mob_f2_wisp"] = {"drift": {"tail1": (-24, 0, 0), "tail2": (-16, 0, 0), "chest": (-6, 0, 0)},
                        "spread": {"arm_l": (-10, 0, 60), "arm_r": (-10, 0, -60), "head": (20, 0, 0)}}
# The Frostbound's tiles: the walk and the six clips of his own (BodyMoves FROSTBOUND), at their held keys.
FROSTBOUND_CLIPS = {
    "walk": {"leg_l": (-26, 0, 0), "shin_l": (10, 0, 0), "leg_r": (22, 0, 0), "shin_r": (30, 0, 0),
             "arm_l": (18, 0, 0), "arm_r": (-14, 0, 0), "chest": (-4, 6, 0), "cape": (-14, 0, 0)},
}
POSES["mob_f2_frostbound"] = dict(FROSTBOUND_CLIPS)
