"""The bodies of the dungeons' third floor, the Throne of Ashes (2026-12-16): six monsters, what the Sovereign's
Cinder Rain drops, and the floor's boss.

    mob_f3_courtier       the Ash Courtier: a courtier of the burnt court, ash from his hat to his boots; a
                          cavalier's hat with one burnt plume, a ruff, a doublet with slashed sleeves, a short
                          cape off one shoulder, a gilt chain, and the rapier held en garde
    mob_f3_cinderling     the Cinderling: one of the court's lapdogs, burnt to a cinder that still runs; long
                          ears, a plumed tail over the back, the jewelled collar with its bell, and the ember in
                          its ribs showing through the cracks (it bursts)
    mob_f3_acolyte        the Ember Acolyte: a fire priest of the court in a tall pointed cowl and a robe of
                          burnt crimson with gilt hems, the stole of the sun, and a staff with a brazier of
                          prongs that still burns
    mob_f3_guard          the Cinder Guard: the throne's guard in blackened plate with gilt edges, an armet
                          with a sun crest of gilt rays, the black tabard with the sun, ember behind the visor,
                          a halberd
    mob_f3_page           the Herald's Page: a boy of the court in the quartered tabard with the sun, a cap with
                          a feather, a long trumpet with its pennon. The court's war banner he plants is a part
                          of his body that is never worn (banner, alt): the Banner move shows it
    mob_f3_herald         the Cinder Herald, a room's Warden: the court's herald, half again a man; the black
                          coif and the crowned cap, the ermine collar and the chain of office, the quartered
                          tabard, a mantle of court velvet, and a great bardiche with an ember edge. He plants
                          the war banner too (banner, alt)
    mob_f3_sovereign      the boss: a king of ash seven blocks tall; the crown of blackened gold, a beard of ash,
                          a cuirass of blackened gilt with the sun, a mantle with its ermine to the ground, and a
                          greatsword with a burning fuller. Everything that is ash is in parts of its own
                          (ash_*): at the last phase they fall, and the ember core under them (core_*, alt,
                          bright) is what fights on, crowned and without the sword
    mob_f3_cinder         what the Cinder Rain drops: a burning cinder

The court's palette and nothing else: ash grey, charcoal, blackened gilt, burnt crimson velvet, and ember for what
still burns (eyes, cracks, the edges of blades). Ash settles on every upper face, soot climbs from every lower
edge, and the ember shows in cracks (painted: only what is meant to glow in the dark is a bright part).

The boss is named mob_* like the other two floor bosses (the boss code range is full; docs/dungeons/BODIES.md).
Its director calls BossBody.dress(plugin, mob, "mob_f3_sovereign").
"""
import numpy as np

from bossforge import Boss, add, both, edge, glow
from forge import hash01
from monsters import SIDES, bands, bones, hems, lit, ramps, rivets, settled, sides, worn

ASH, ASH_D, ASH_L = "#8f8a84", "#5f5a55", "#c4beb5"
CHAR, CHAR_D = "#2f2a27", "#191513"
EMBER, EMBER_D, EMBER_W = "#ff8a2c", "#b9411a", "#ffdc8a"
GILT, GILT_D, GILT_L = "#a6863c", "#685024", "#d9b95f"
CRIMSON, CRIMSON_D = "#6d2326", "#3f1416"
STEEL, STEEL_D, STEEL_L = "#4b4644", "#2b2725", "#7a736c"
IVORY = "#d8cfba"
VOID = "#0c0705"


# ------------------------------------------------------------------------------------------------ paint help
def _uv(P):
    d = P.face.dir
    if d in ("north", "south"):
        return P.x, P.y
    if d in ("east", "west"):
        return P.z, P.y
    return P.x, P.z


def _voronoi(u, v, cell, seed):
    """Distance to the nearest and the second nearest of a jittered grid of points (a crack runs where they are
    nearly equal)."""
    gu, gv = np.floor(u / cell), np.floor(v / cell)
    best = np.full(u.shape, 1e9)
    second = np.full(u.shape, 1e9)
    for du in (-1, 0, 1):
        for dv in (-1, 0, 1):
            cu, cv = gu + du, gv + dv
            su = (cu + 0.15 + 0.7 * hash01(cu, cv, 0.0, seed)) * cell
            sv = (cv + 0.15 + 0.7 * hash01(cu, cv, 1.0, seed + 7)) * cell
            dist = np.hypot(u - su, v - sv)
            second = np.where(dist < best, best, np.minimum(second, dist))
            best = np.minimum(best, dist)
    return best, second


def cracks(b, mat, tags, seed, cell=5.0, width=0.7, share=0.55, light=0.2, faces=None):
    """Ember in the cracks of ash: the edges of a jittered cell pattern, only where a coarser noise opens them."""

    @b.paint
    def _cracks(P):
        if P.tag not in tags or (faces is not None and P.face.dir not in faces):
            return
        u, v = _uv(P)
        best, second = _voronoi(u, v, cell, seed)
        keep = hash01(np.floor(u / (cell * 1.7)), np.floor(v / (cell * 1.7)), 3.0, seed + 11) < share
        m = ((second - best) < width) & keep
        P.set(m, mat)
        P.light[m] += light


def veins(b, mat, tags, seed, cell=4.0, width=0.9):
    """The ember core's dark veins: the same cell pattern, every edge drawn, dark."""

    @b.paint
    def _veins(P):
        if P.tag not in tags:
            return
        u, v = _uv(P)
        best, second = _voronoi(u, v, cell, seed)
        m = (second - best) < width
        P.set(m, mat)
        P.light[m] -= 0.1
        P.light[best < cell * 0.18] += 0.12


def sun_mask(h, w, cy=None, cx=None, r=None):
    """The court's sun on a face of h x w texels: a disc and its rays, every second ray long."""
    cy = (h - 1) / 2.0 if cy is None else cy
    cx = (w - 1) / 2.0 if cx is None else cx
    r = min(h, w) * 0.2 if r is None else r
    rows = np.arange(h)[:, None] + np.zeros((1, w))
    cols = np.arange(w)[None, :] + np.zeros((h, 1))
    dy, dx = rows - cy, cols - cx
    d = np.hypot(dy, dx)
    a = np.mod(np.degrees(np.arctan2(dy, dx)) + 360.0, 45.0)
    disc = d <= r
    ray = (np.minimum(a, 45.0 - a) < 7.0) & (d > r + 0.6) & (d <= r * 2.3)
    long_ = (np.abs(np.mod(np.degrees(np.arctan2(dy, dx)) + 360.0, 90.0)) < 7.0) & (d > r) & (d <= r * 2.8)
    return disc | ray | long_


def quarters(h, w):
    """A tabard quartered: True in the first and the fourth quarter."""
    rows = np.arange(h)[:, None] + np.zeros((1, w))
    cols = np.arange(w)[None, :] + np.zeros((h, 1))
    return (rows < h / 2.0) == (cols < w / 2.0)


def ash_and_soot(b, ash_l, char, tags, seed, share=0.5):
    settled(b, ash_l, tags, seed, share=share, drip=0.22)
    worn(b, char, tags, seed + 3, reach=3.0, share=0.45)


def banner_part(b, bone, cols, name="banner"):
    """The court's war banner as planted: a black pole with a gilt sun for a finial, a crossbar, the crimson cloth
    with the sun in gilt, a swallowtail and a gilt fringe. Never worn (alt); the Banner move shows it as an item
    display 1.4 blocks over the ground at scale 1 (16 px a block), so its foot is at y -22.4 and it stands 2.6
    blocks."""
    crimson, crimson_d, gilt, gilt_d, char = cols
    q = b.part(name, bone)
    q.alt = True
    q.add("pole", (-0.8, -22.4, -0.8, 0.8, 17.4, 0.8), mat=char, tag="pole")
    q.add("shoe", (-1.0, -22.4, -1.0, 1.0, -20.4, 1.0), mat=gilt_d, tag="trim")
    q.add("bar", (-7.4, 15.0, -0.7, 7.4, 16.4, 0.7), mat=gilt_d, tag="trim")
    both(q, "bar_end", (7.4, 14.6, -1.0, 8.6, 16.8, 1.0), mat=gilt, tag="trim")
    q.add("sun", (-2.0, 17.4, -0.6, 2.0, 21.4, 0.6), mat=gilt, tag="trim")
    q.add("sun_ray_up", (-0.5, 21.4, -0.4, 0.5, 23.0, 0.4), mat=gilt, tag="trim")
    both(q, "sun_ray", (2.0, 19.0, -0.4, 3.4, 19.8, 0.4), mat=gilt, tag="trim")
    q.add("cloth", (-6.8, -3.0, 0.8, 6.8, 15.0, 1.4), mat=crimson, tag="banner")
    q.add("tail_l", (1.2, -7.6, 0.8, 6.8, -3.0, 1.4), mat=crimson, tag="banner")
    q.add("tail_r", (-6.8, -7.6, 0.8, -1.2, -3.0, 1.4), mat=crimson, tag="banner")
    q.add("fringe_l", (1.2, -8.6, 0.85, 6.8, -7.6, 1.35), mat=gilt_d, tag="trim")
    q.add("fringe_r", (-6.8, -8.6, 0.85, -1.2, -7.6, 1.35), mat=gilt_d, tag="trim")
    q.add("hem", (-6.8, 13.8, 0.75, 6.8, 15.0, 1.45), mat=crimson_d, tag="trim")
    return q


def banner_paint(b, gilt, crimson_d):
    @b.paint
    def _banner(P):
        if P.tag == "banner" and P.name.endswith("banner") and P.face.dir in ("south", "north"):
            h_, w_ = P.ramp.shape
            if h_ >= 12 and w_ >= 10:
                m = sun_mask(h_, w_, cy=h_ * 0.42, r=min(h_, w_) * 0.17)
                P.set(m, gilt)
                P.light[m] += 0.1
        if P.tag == "banner" and sides(P):
            P.light[:, ::3] -= 0.05


# ================================================================================================ the Courtier
def courtier():
    """One of the court who did not get up when the fire came, and gets up now: ash from the hat to the boots,
    in the clothes of the last feast. A cavalier's hat with one burnt plume, a pleated ruff, a doublet with the
    velvet of its slashed sleeves gone dark, a short cape off the left shoulder, a gilt chain, trunk hose with
    gilt bands. The rapier is held en garde. The eyes and the mouth are ember."""
    b = Boss("mob_f3_courtier")
    b.size, b.scale_ref = 1.08, 1.0
    ash, ash_d, ash_l, char, crimson, crimson_d, gilt, gilt_d, steel_l, ember, ember_w, void = ramps(
        b, ASH, ASH_D, ASH_L, CHAR, CRIMSON, CRIMSON_D, GILT, GILT_D, STEEL_L, EMBER, EMBER_W, VOID)
    B = bones(b, hip=24, chest=8, neck=18, hunch=3, shoulder=7.4, arm_y=14, leg_x=2.9, head_z=0.8,
              arm_rest=(12, 0, 3))
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("hose", (-4.6, -5.0, -3.0, 4.6, 4.0, 3.0), mat=crimson_d, tag="hose")
    p.add("peplum", (-4.5, 1.6, -3.3, 4.5, 5.0, 3.5), mat=ash, tag="ash")
    t = b.part("torso", B["chest"])
    t.add("doublet", (-4.3, 0.0, -2.6, 4.3, 13.0, 2.8), mat=ash, tag="ash")
    t.add("belly", (-3.2, -1.0, 1.6, 3.2, 4.0, 3.2), mat=ash, tag="ash")
    t.add("belt", (-4.5, 0.0, -2.8, 4.5, 1.4, 3.0), mat=gilt_d, tag="trim")
    for i, y in enumerate((3.2, 5.8, 8.4, 11.0)):
        t.add("button%d" % i, (-0.5, y, 2.8, 0.5, y + 1.0, 3.2), mat=gilt, tag="trim")
    t.add("ruff", (-4.6, 12.6, -3.6, 4.6, 15.4, 3.8), mat=ash_l, tag="ruff")
    t.add("chain", (-3.6, 9.4, 2.85, 3.6, 10.2, 3.15), mat=gilt, tag="trim")
    t.add("medal", (-1.0, 6.8, 2.9, 1.0, 9.0, 3.4), mat=gilt, tag="trim")
    t.add("cape_back", (0.4, 1.0, -4.3, 6.8, 15.0, -2.6), mat=crimson_d, tag="cape")
    t.add("cape_side", (5.2, 1.0, -2.6, 6.8, 15.0, 2.0), mat=crimson_d, tag="cape")
    t.add("cape_lining", (5.0, 1.0, 2.0, 6.8, 14.0, 2.4), mat=ash_d, tag="cape")
    h = b.part("head", B["head"])
    h.add("face", (-2.8, 0.0, -2.6, 2.8, 6.6, 2.8), mat=ash, tag="ash")
    h.add("hair", (-3.0, 1.6, -3.0, 3.0, 6.6, -1.4), mat=ash_d, tag="ash")
    both(h, "lock", (2.6, 0.6, -2.0, 3.2, 5.6, 1.0), mat=ash_d, tag="ash")
    h.add("beard", (-1.0, -1.8, 2.0, 1.0, 1.0, 3.1), mat=ash_d, tag="ash")
    h.add("moustache", (-2.0, 1.8, 2.8, 2.0, 2.4, 3.2), mat=ash_d, tag="ash")
    h.add("crown", (-3.2, 6.2, -3.2, 3.2, 9.2, 3.2), mat=char, tag="hat")
    h.add("band", (-3.3, 6.2, -3.3, 3.3, 7.0, 3.3), mat=gilt_d, tag="trim")
    h.add("brim", (-6.0, 5.8, -5.4, 6.0, 6.6, 5.4), mat=char, tag="hat")
    h.add("brim_up", (3.0, 6.6, -5.4, 6.0, 9.0, 5.4), mat=char, tag="hat", rot=("z", 22.5, (3.0, 6.6, 0.0)))
    h.add("plume", (1.4, 8.4, -7.8, 4.0, 9.8, 1.4), mat=ash_l, tag="plume", rot=("x", 22.5, (2.7, 9.2, 1.4)))
    h.add("plume_tip", (1.8, 8.6, -11.0, 3.6, 9.6, -7.8), mat=ash_l, tag="plume", rot=("x", 22.5, (2.7, 9.2, 1.4)))
    h.add("plume_curl", (2.0, 7.0, -12.4, 3.4, 9.0, -11.0), mat=ash, tag="plume", rot=("x", 22.5, (2.7, 9.2, 1.4)))
    g = b.part("glow", B["head"], bright=True)
    both(g, "eye", (0.7, 3.4, 2.75, 2.0, 4.3, 3.05), mat=ember_w, tag="light")
    g.add("mouth", (-1.1, 1.0, 2.75, 1.1, 1.5, 2.95), mat=ember, tag="light")
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "sleeve", (-2.2, -8.4, -2.2, 2.2, 1.6, 2.2), side, mat=ash, tag="sleeve")
        add(a, "fore", (-1.4, -16.0, -1.4, 1.4, -8.4, 1.4), side, mat=ash_d, tag="ash")
        add(a, "lace", (-1.9, -14.6, -1.9, 1.9, -13.2, 1.9), side, mat=ash_l, tag="ruff")
        add(a, "glove", (-1.5, -19.6, -1.5, 1.5, -16.0, 1.7), side, mat=char, tag="glove")
        leg = b.part("leg_" + n, B["leg_" + n])
        add(leg, "stocking", (-1.6, -11.6, -1.6, 1.6, 0.6, 1.6), side, mat=ash_d, tag="ash")
        add(leg, "boot", (-1.9, -21.4, -1.9, 1.9, -11.2, 2.1), side, mat=char, tag="boot")
        add(leg, "cuff", (-2.4, -12.8, -2.4, 2.4, -10.8, 2.6), side, mat=char, tag="boot")
        add(leg, "foot", (-1.9, -23.0, -1.9, 1.9, -21.4, 4.2), side, mat=char, tag="boot")
    # the rapier en garde: through the right fist along +z, its point a little up
    rp = b.part("rapier", B["arm_r"])
    tilt = ("x", -22.5, (0, -18.0, 0))
    rp.add("pommel", (-1.0, -19.0, -4.0, 1.0, -17.0, -2.4), mat=gilt, tag="trim", rot=tilt)
    rp.add("grip", (-0.7, -18.7, -2.4, 0.7, -17.3, 1.6), mat=crimson_d, tag="trim", rot=tilt)
    rp.add("cup", (-2.4, -20.4, 1.6, 2.4, -15.6, 2.6), mat=gilt, tag="trim", rot=tilt)
    rp.add("quillons", (-4.2, -18.5, 2.6, 4.2, -17.5, 3.4), mat=gilt, tag="trim", rot=tilt)
    rp.add("bow", (-0.5, -20.0, -2.2, 0.5, -19.2, 1.6), mat=gilt, tag="trim", rot=tilt)
    rp.add("blade", (-0.35, -18.5, 3.4, 0.35, -17.5, 30.0), mat=steel_l, tag="blade", rot=tilt)
    rp.add("tip", (-0.25, -18.3, 30.0, 0.25, -17.7, 34.0), mat=steel_l, tag="blade", rot=tilt)
    cracks(b, ember, ("ash", "sleeve"), 31, cell=5.0, width=0.5, share=0.3)
    ash_and_soot(b, ash_l, char, ("ash", "hat", "cape", "boot"), 33)
    bands(b, gilt_d, ("hose",), period=2.0, width=1.0, axis="x", faces=("south", "north", "east", "west"))
    bands(b, crimson_d, ("sleeve",), period=2.0, width=1.0, axis="xz", faces=("south", "north", "east", "west"))
    bands(b, ash, ("ruff",), period=2.0, width=1.0, axis="xz")
    hems(b, ("cape",), amount=0.12)
    lit(b)

    @b.paint
    def _court(P):
        if P.tag == "blade" and sides(P):
            P.light[:, :1] += 0.14
        if P.tag == "plume" and sides(P):
            P.light[:, ::2] -= 0.06
    b.point("hand_r", B["arm_r"], (0, -18.0, 0))
    b.point("hand_l", B["arm_l"], (0, -18.0, 0))
    b.point("weapon", B["arm_r"], (0, -10.0, 30.0))
    b.point("head", B["head"], (0, 4, 0))
    b.point("mouth", B["head"], (0, 1.2, 3.0))
    return b


# ================================================================================================ the Cinderling
def cinderling():
    """One of the court's lapdogs. The fire took it in its mistress's lap, and what is left runs: a spaniel of
    charcoal with long ears gone to ash, a plumed tail over its back, the jewelled collar and its little bell
    still on it, and the ember in its ribs showing through the cracks: it bursts when it reaches you."""
    b = Boss("mob_f3_cinderling")
    b.size, b.scale_ref = 1.0, 1.0
    char, char_d, ash, ash_l, ember, ember_d, ember_w, gilt, gilt_l, crimson, void = ramps(
        b, CHAR, CHAR_D, ASH, ASH_L, EMBER, EMBER_D, EMBER_W, GILT, GILT_L, CRIMSON, VOID)
    B = {}
    B["hips"] = b.bone("hips", None, (0, 8.0, -5.0))
    B["chest"] = b.bone("chest", B["hips"], (0, 0.8, 9.0))
    B["head"] = b.bone("head", B["chest"], (0, 3.4, 4.4), rest=(-6, 0, 0))
    for side, n in SIDES:
        B["arm_" + n] = b.bone("arm_" + n, B["chest"], (side * 2.5, -1.6, 1.4))
        B["leg_" + n] = b.bone("leg_" + n, B["hips"], (side * 2.7, -1.0, -1.2))
    B["tail1"] = b.bone("tail1", B["hips"], (0, 2.4, -4.4), rest=(-55, 0, 0))
    p = b.part("body", B["hips"], shadow=True)
    p.add("haunch", (-3.0, -2.6, -4.8, 3.0, 3.0, 2.0), mat=char, tag="coal")
    p.add("ribs", (-3.3, -3.4, 2.0, 3.3, 3.4, 9.6), mat=char, tag="coal")
    p.add("brisket", (-2.8, -4.4, 8.4, 2.8, 3.0, 13.0), mat=char, tag="coal")
    p.add("belly", (-2.4, -3.8, -2.0, 2.4, -2.6, 8.0), mat=char_d, tag="coal")
    p.add("feathering", (-2.6, -4.8, 1.0, 2.6, -3.4, 9.0), mat=ash, tag="fur")
    e = b.part("embers", B["hips"], bright=True)       # the ember through the cracks of its ribs
    for i, (z, y0, y1) in enumerate(((3.4, -2.6, 1.6), (5.8, -3.0, 2.2), (8.0, -2.4, 1.2))):
        both(e, "rib%d" % i, (3.3, y0, z, 3.55, y1, z + 0.9), mat=ember, tag="light")
    e.add("seam", (-0.6, 3.4, 0.6, 0.6, 3.65, 8.4), mat=ember_w, tag="light")
    e.add("under", (-1.2, -3.9, 2.4, 1.2, -3.75, 7.0), mat=ember_d, tag="light")
    h = b.part("head", B["head"])
    h.add("skull", (-2.6, -2.0, -2.2, 2.6, 2.8, 3.0), mat=char, tag="coal")
    h.add("dome", (-2.2, 2.8, -1.6, 2.2, 3.6, 2.2), mat=char, tag="coal")
    h.add("muzzle", (-1.5, -2.0, 3.0, 1.5, 0.4, 5.4), mat=char_d, tag="coal")
    h.add("nose", (-0.7, -0.2, 5.4, 0.7, 0.6, 5.9), mat=void, tag="ink")
    h.add("jaw", (-1.2, -2.8, 2.4, 1.2, -2.0, 5.0), mat=char_d, tag="coal")
    both(h, "ear", (2.3, -4.6, -1.2, 3.4, 2.2, 2.2), mat=ash, tag="fur")
    both(h, "ear_tip", (2.4, -5.6, -0.8, 3.3, -4.6, 1.8), mat=ash_l, tag="fur")
    h.add("collar", (-2.9, -2.6, -2.6, 2.9, -1.4, 1.4), mat=gilt, tag="trim")
    h.add("jewel", (-0.6, -2.5, 1.4, 0.6, -1.5, 1.8), mat=crimson, tag="trim")
    h.add("bell", (-0.7, -3.8, 1.2, 0.7, -2.6, 2.4), mat=gilt_l, tag="trim")
    g = b.part("glow", B["head"], bright=True)
    both(g, "eye", (1.2, 0.6, 2.95, 2.2, 1.5, 3.2), mat=ember_w, tag="light")
    g.add("maw", (-1.0, -2.2, 3.2, 1.0, -1.95, 5.2), mat=ember, tag="light")
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "leg", (-0.9, -6.6, -0.9, 0.9, 0.8, 1.1), side, mat=char, tag="coal")
        add(a, "feather", (-1.1, -4.6, -1.6, 1.1, 0.4, -0.6), side, mat=ash, tag="fur")
        add(a, "paw", (-1.1, -7.4, -1.0, 1.1, -6.4, 1.8), side, mat=char_d, tag="coal")
        leg = b.part("leg_" + n, B["leg_" + n])
        add(leg, "thigh", (-1.1, -3.2, -2.2, 1.3, 1.8, 1.6), side, mat=char, tag="coal")
        add(leg, "shank", (-0.8, -6.6, -2.0, 0.9, -3.2, -0.6), side, mat=char, tag="coal")
        add(leg, "paw", (-1.0, -7.2, -2.0, 1.1, -6.4, 0.6), side, mat=char_d, tag="coal")
    q = b.part("tail1", B["tail1"])
    q.add("plume", (-1.7, -1.2, -6.8, 1.7, 2.2, 0.4), mat=ash, tag="fur")
    q.add("tip", (-1.2, -0.8, -8.4, 1.2, 1.8, -6.8), mat=ash_l, tag="fur")
    q.add("curl", (-1.0, 1.8, -9.0, 1.0, 4.2, -6.4), mat=ash_l, tag="fur", rot=("x", 45, (0, 1.8, -7.6)))
    cracks(b, ember_d, ("coal",), 41, cell=3.4, width=0.6, share=0.5, light=0.26)
    settled(b, ash_l, ("coal", "fur"), 43, share=0.35, drip=0.12)
    lit(b)

    @b.paint
    def _coat(P):
        if P.tag == "fur" and sides(P):
            P.light[::2, :] -= 0.05
    b.point("head", B["head"], (0, 0, 3))
    b.point("mouth", B["head"], (0, -1.6, 5.2))
    b.point("heart", B["hips"], (0, 0, 6))
    return b


# ================================================================================================ the Acolyte
def acolyte():
    """A fire priest of the court; the court worshipped the sun, and the sun came. A tall pointed cowl bent a
    little back, a robe of crimson burnt nearly black with gilt at its hems, the stole of the sun down its front,
    bell sleeves, hands of charcoal with ember in their cracks. The staff ends in a brazier of gilt prongs, and the
    fire in it is lit (a bright part of its own): the lance comes out of it."""
    b = Boss("mob_f3_acolyte")
    b.size, b.scale_ref = 1.08, 1.0
    crimson, crimson_d, ash, ash_l, char, gilt, gilt_d, ember, ember_d, ember_w, void = ramps(
        b, CRIMSON, CRIMSON_D, ASH, ASH_L, CHAR, GILT, GILT_D, EMBER, EMBER_D, EMBER_W, VOID)
    B = bones(b, hip=25, chest=8, neck=18, hunch=6, shoulder=7.2, arm_y=14, leg_x=2.8, head_z=1.0, head_back=0.6,
              arm_rest=(18, 0, 4))
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("robe_front", (-4.6, -23.0, 1.6, 4.6, 3.0, 3.6), mat=crimson_d, tag="robe")
    p.add("robe_back", (-4.8, -23.0, -3.6, 4.8, 3.0, -1.6), mat=crimson_d, tag="robe")
    both(p, "robe_side", (3.4, -23.0, -1.6, 4.9, 3.0, 1.6), mat=crimson_d, tag="robe")
    p.add("cincture", (-5.0, 1.0, -3.8, 5.0, 2.4, 3.8), mat=gilt_d, tag="trim")
    p.add("tassel", (2.4, -7.0, 3.6, 3.4, 1.0, 4.4), mat=gilt_d, tag="trim")
    t = b.part("torso", B["chest"])
    t.add("robe", (-4.4, 0.0, -2.6, 4.4, 13.0, 2.8), mat=crimson_d, tag="robe")
    both(t, "stole", (1.0, -9.0, 2.8, 2.8, 13.4, 3.4), mat=gilt_d, tag="stole")
    t.add("sun", (-1.6, 6.6, 2.8, 1.6, 9.8, 3.3), mat=gilt, tag="trim")
    t.add("mozzetta", (-5.4, 9.0, -3.4, 5.4, 14.0, 3.6), mat=ash, tag="ash")
    t.add("mozzetta_low", (-5.0, 7.6, -3.2, 5.0, 9.0, 3.4), mat=ash_l, tag="ash")
    h = b.part("head", B["head"])
    h.add("face", (-2.5, 0.6, -2.0, 2.5, 6.4, 2.7), mat=char, tag="coal")
    h.add("shade", (-2.5, 0.6, 2.75, 2.5, 6.4, 2.8), mat=void, tag="ink")
    h.add("hood", (-3.6, 0.0, -3.8, 3.6, 8.6, 2.4), mat=crimson, tag="robe")
    both(h, "hood_cheek", (2.6, 0.0, 2.4, 3.6, 8.0, 3.2), mat=crimson, tag="robe")
    h.add("hood_brow", (-3.6, 6.6, 2.4, 3.6, 8.6, 3.2), mat=crimson, tag="robe")
    bend = ("x", -22.5, (0, 8.6, -0.6))
    h.add("peak", (-3.0, 8.6, -3.4, 3.0, 11.0, 2.2), mat=crimson, tag="robe", rot=bend)
    h.add("peak_2", (-2.0, 11.0, -2.8, 2.0, 13.6, 1.2), mat=crimson, tag="robe", rot=bend)
    h.add("peak_3", (-1.2, 13.6, -2.2, 1.2, 16.2, 0.4), mat=crimson, tag="robe", rot=bend)
    h.add("peak_tip", (-0.6, 16.2, -1.8, 0.6, 18.2, -0.4), mat=crimson, tag="robe", rot=bend)
    h.add("hood_rim", (-3.7, -0.2, 3.0, 3.7, 0.8, 3.4), mat=gilt_d, tag="trim")
    g = b.part("glow", B["head"], bright=True)
    both(g, "eye", (0.6, 3.6, 2.85, 1.8, 4.4, 3.05), mat=ember_w, tag="light")
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "upper", (-1.9, -9.0, -1.9, 1.9, 1.2, 1.9), side, mat=crimson_d, tag="robe")
        add(a, "bell", (-2.8, -15.6, -2.8, 2.8, -9.0, 2.8), side, mat=crimson_d, tag="robe")
        add(a, "bell_hem", (-2.9, -15.8, -2.9, 2.9, -14.8, 2.9), side, mat=gilt_d, tag="trim")
        add(a, "hand", (-1.3, -18.6, -1.3, 1.3, -15.6, 1.6), side, mat=char, tag="coal")
        leg = b.part("leg_" + n, B["leg_" + n])
        add(leg, "shin", (-1.5, -22.0, -1.5, 1.5, -10.0, 1.5), side, mat=char, tag="coal")
        add(leg, "foot", (-1.7, -24.0, -1.7, 1.7, -22.0, 3.6), side, mat=char, tag="boot")
    # the staff: upright through the right fist, the brazier of prongs at its top
    st = b.part("staff", B["arm_r"])
    st.add("shaft", (-0.7, -30.0, -0.7, 0.7, 10.0, 0.7), mat=char, tag="staff")
    st.add("shoe", (-0.9, -31.0, -0.9, 0.9, -29.0, 0.9), mat=gilt_d, tag="trim")
    st.add("band", (-0.95, -6.0, -0.95, 0.95, -4.6, 0.95), mat=gilt_d, tag="trim")
    st.add("knop", (-1.3, 7.0, -1.3, 1.3, 9.0, 1.3), mat=gilt_d, tag="trim")
    st.add("cup", (-2.0, 9.6, -2.0, 2.0, 11.6, 2.0), mat=gilt_d, tag="trim")
    for i, (ax, sgn) in enumerate((("z", 1), ("z", -1), ("x", 1), ("x", -1))):
        if ax == "z":
            box = (sgn * 1.6 - 0.5, 10.6, -0.5, sgn * 1.6 + 0.5, 15.2, 0.5)
        else:
            box = (-0.5, 10.6, sgn * 1.6 - 0.5, 0.5, 15.2, sgn * 1.6 + 0.5)
        st.add("prong%d" % i, box, mat=gilt, tag="trim", rot=(ax, (-22.5 if ax == "z" else 22.5) * sgn,
                                                              (0, 10.6, 0)))
    fl = b.part("flame", B["arm_r"], bright=True)       # the fire in the brazier
    fl.add("fire", (-1.4, 11.4, -1.4, 1.4, 14.6, 1.4), mat=ember, tag="light")
    fl.add("core", (-0.8, 12.0, -0.8, 0.8, 16.6, 0.8), mat=ember_w, tag="light")
    fl.add("tongue_a", (0.4, 13.0, -0.4, 1.2, 15.6, 0.4), mat=ember, tag="light")
    fl.add("tongue_b", (-1.2, 13.4, -0.2, -0.4, 15.0, 0.6), mat=ember_d, tag="light")
    cracks(b, ember_d, ("coal",), 51, cell=3.0, width=0.6, share=0.55, light=0.24)
    ash_and_soot(b, ash_l, char, ("robe", "ash"), 53, share=0.4)
    hems(b, ("robe",), amount=0.12)
    lit(b)

    @b.paint
    def _robe(P):
        # the stole's suns, one under the other; the robe's folds; gilt at the robe's hem
        if P.tag == "stole" and P.face.dir == "south":
            h_, w_ = P.ramp.shape
            m = np.zeros((h_, w_), dtype=bool)
            m[2::5, :] = True
            P.set(m, gilt)
        if P.tag == "robe" and sides(P) and P.bone == "hips":
            h_, w_ = P.ramp.shape
            m = np.zeros((h_, w_), dtype=bool)
            m[-2:, :] = True
            P.set(m, gilt_d)
            P.light[:, ::3] -= 0.05
        if P.tag == "trim" and P.name == "torso" and P.face.dir == "south":
            P.light += 0.06
    b.point("hand_r", B["arm_r"], (0, -17.0, 0))
    b.point("hand_l", B["arm_l"], (0, -17.0, 0))
    b.point("weapon", B["arm_r"], (0, 14.0, 0))
    b.point("head", B["head"], (0, 4, 0))
    b.point("mouth", B["head"], (0, 2, 3))
    return b


# ================================================================================================ the Cinder Guard
def cinder_guard():
    """The throne's guard. They stood the fire at their posts and the plate held what was in it: blackened
    plate with gilt at its edges, an armet with a crest of gilt rays, the court's black tabard with the sun,
    ember behind the visor and in the joins of the plates. A halberd: an axe, a spike, a back hook, gilt bands."""
    b = Boss("mob_f3_guard")
    b.size, b.scale_ref = 1.15, 1.25
    steel, steel_d, steel_l, char, char_d, gilt, gilt_d, ash_l, ember, ember_w, void = ramps(
        b, STEEL, STEEL_D, STEEL_L, CHAR, CHAR_D, GILT, GILT_D, ASH_L, EMBER, EMBER_W, VOID)
    B = bones(b, hip=25, chest=9, neck=19, hunch=4, shoulder=9.8, arm_y=15, leg_x=4.0, head_z=0.8,
              arm_rest=(10, 0, 8))
    B["tabard"] = b.bone("tabard", B["hips"], (0, 3.0, 4.2))
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("waist", (-5.6, -2.0, -3.6, 5.6, 5.0, 3.6), mat=steel_d, tag="plate")
    p.add("belt", (-6.0, 3.0, -4.0, 6.0, 5.0, 4.0), mat=char, tag="trim")
    p.add("buckle", (-1.2, 2.6, 4.0, 1.2, 5.4, 4.6), mat=gilt, tag="trim")
    both(p, "tasset", (4.4, -7.0, -3.8, 7.6, 4.0, 3.8), mat=steel, tag="plate")
    p.add("fauld_back", (-5.6, -9.0, -4.4, 5.6, 3.0, -3.2), mat=steel_d, tag="plate")
    tb = b.part("tabard", B["tabard"])
    tb.add("cloth", (-4.2, -15.0, 0.0, 4.2, 1.0, 0.8), mat=char, tag="tabard")
    tb.add("hem", (-4.2, -16.2, 0.0, 4.2, -15.0, 0.8), mat=gilt_d, tag="trim")
    t = b.part("torso", B["chest"])
    t.add("breast", (-6.4, 0.0, -3.8, 6.4, 14.0, 4.2), mat=steel, tag="plate")
    t.add("plackart", (-5.6, -2.0, -3.4, 5.6, 2.0, 4.6), mat=steel_d, tag="plate")
    t.add("tabard_up", (-4.2, 0.6, 4.2, 4.2, 12.0, 4.8), mat=char, tag="tabard")
    t.add("gorget", (-4.6, 13.4, -3.4, 4.6, 16.6, 3.6), mat=steel_d, tag="plate")
    both(t, "pauldron", (5.6, 10.6, -4.4, 10.6, 15.6, 4.4), mat=steel, tag="plate")
    both(t, "pauldron_2", (7.0, 7.6, -4.0, 11.0, 10.8, 4.0), mat=steel_d, tag="plate")
    both(t, "pauldron_rim", (5.4, 15.0, -4.6, 10.8, 16.0, 4.6), mat=gilt_d, tag="trim")
    h = b.part("head", B["head"])
    h.add("armet", (-3.6, 0.0, -3.8, 3.6, 8.6, 3.8), mat=steel, tag="plate")
    h.add("visor", (-3.2, 1.0, 3.8, 3.2, 6.6, 4.8), mat=steel, tag="plate")
    h.add("visor_ridge", (-0.6, 1.0, 4.8, 0.6, 6.6, 5.4), mat=steel_l, tag="trim")
    h.add("slit", (-2.6, 4.2, 4.8, 2.6, 5.0, 4.85), mat=void, tag="ink")
    h.add("crest_base", (-0.9, 8.6, -3.4, 0.9, 10.0, 3.4), mat=gilt_d, tag="trim")
    for i, ang in enumerate((-45.0, -22.5, 0.0, 22.5, 45.0)):
        h.add("ray%d" % i, (-0.5, 9.6, -0.45, 0.5, 15.6 - abs(ang) / 22.5 * 0.8, 0.45), mat=gilt, tag="trim",
              rot=None if ang == 0 else ("x", ang, (0, 9.6, 0)))
    g = b.part("glow", B["head"], bright=True)
    g.add("slit", (-2.4, 4.3, 4.86, 2.4, 4.9, 5.0), mat=ember, tag="light")
    both(g, "eye", (0.6, 4.25, 4.9, 1.8, 4.95, 5.05), mat=ember_w, tag="light")
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "upper", (-2.4, -9.0, -2.4, 2.4, 1.6, 2.4), side, mat=steel_d, tag="plate")
        add(a, "couter", (-2.8, -10.6, -2.8, 2.8, -7.6, 2.8), side, mat=steel, tag="plate")
        add(a, "vambrace", (-2.2, -17.0, -2.2, 2.2, -10.6, 2.2), side, mat=steel, tag="plate")
        add(a, "gauntlet", (-2.4, -21.0, -2.4, 2.4, -17.0, 2.6), side, mat=steel_d, tag="plate")
        leg = b.part("leg_" + n, B["leg_" + n])
        add(leg, "cuisse", (-2.4, -11.0, -2.4, 2.4, 0.6, 2.4), side, mat=steel, tag="plate")
        add(leg, "poleyn", (-2.2, -13.2, 2.0, 2.2, -10.0, 3.6), side, mat=steel_l, tag="trim")
        add(leg, "greave", (-2.2, -22.0, -2.2, 2.2, -12.0, 2.4), side, mat=steel_d, tag="plate")
        add(leg, "sabaton", (-2.4, -24.0, -2.4, 2.4, -22.0, 4.8), side, mat=steel, tag="foot")
    # the halberd, upright in the right fist; 78 px of it, two parts on the arm, the join under a gilt band
    hb = b.part("halberd", B["arm_r"])
    hb.add("shaft", (-0.8, -38.0, -0.8, 0.8, 6.0, 0.8), mat=char, tag="haft")
    hb.add("shoe", (-1.0, -40.0, -1.0, 1.0, -38.0, 1.0), mat=gilt_d, tag="trim")
    hb.add("band0", (-1.0, -12.0, -1.0, 1.0, -10.8, 1.0), mat=gilt_d, tag="trim")
    hh = b.part("halberd_head", B["arm_r"])
    hh.add("shaft", (-0.8, 6.0, -0.8, 0.8, 28.0, 0.8), mat=char, tag="haft")
    hh.add("band1", (-1.0, 5.4, -1.0, 1.0, 6.8, 1.0), mat=gilt_d, tag="trim")
    hh.add("socket", (-1.2, 24.0, -1.2, 1.2, 29.0, 1.2), mat=steel_d, tag="plate")
    hh.add("axe", (-0.45, 22.0, 1.2, 0.45, 32.0, 8.0), mat=steel_l, tag="blade")
    hh.add("axe_horn", (-0.4, 31.0, 1.2, 0.4, 33.6, 5.0), mat=steel_l, tag="blade")
    hh.add("hook", (-0.45, 26.0, -6.0, 0.45, 28.0, -1.2), mat=steel, tag="plate")
    hh.add("hook_tip", (-0.4, 23.6, -6.0, 0.4, 26.0, -4.6), mat=steel, tag="plate")
    hh.add("spike", (-0.5, 29.0, -0.5, 0.5, 38.0, 0.5), mat=steel_l, tag="blade")
    hh.add("tassel", (-0.9, 18.0, -0.9, 0.9, 22.0, 0.9), mat=gilt_d, tag="trim")
    edge(b, gilt_d, ("plate",), rows=1, where="top")
    rivets(b, gilt_d, ("plate",), every=4)
    cracks(b, ember, ("plate",), 61, cell=5.0, width=0.5, share=0.28, light=0.24,
           faces=("south", "north", "east", "west"))
    ash_and_soot(b, ash_l, char_d, ("plate", "tabard", "foot"), 63, share=0.45)
    hems(b, ("tabard",), amount=0.12)
    lit(b)

    @b.paint
    def _guard(P):
        if P.tag == "tabard" and P.face.dir == "south":
            h_, w_ = P.ramp.shape
            if h_ >= 8 and w_ >= 6:
                m = sun_mask(h_, w_, cy=min(h_ * 0.4, 6.0))
                P.set(m, gilt)
        if P.tag == "blade" and sides(P):
            P.light[:, -1:] += 0.16
        if P.tag == "haft" and sides(P):
            P.light[np.mod(np.floor(P.y), 6.0) == 3] -= 0.06
    b.point("hand_r", B["arm_r"], (0, -19.0, 0))
    b.point("hand_l", B["arm_l"], (0, -19.0, 0))
    b.point("weapon", B["arm_r"], (0, 28.0, 4.0))
    b.point("head", B["head"], (0, 4, 0))
    b.point("mouth", B["head"], (0, 4.6, 5.0))
    return b


# ================================================================================================ the Page
def page():
    """A boy of the court who ran its messages; he is ash now and still runs them. The court's quartered tabard
    with the sun over a doublet, a capelet, a flat cap with a feather, hose; in his right hand the long trumpet
    of the heralds with its pennon. The war banner he plants is a part of his body nobody sees on him."""
    b = Boss("mob_f3_page")
    b.size, b.scale_ref = 0.95, 1.0
    ash, ash_d, ash_l, char, crimson, crimson_d, gilt, gilt_d, ember, ember_w, void = ramps(
        b, ASH, ASH_D, ASH_L, CHAR, CRIMSON, CRIMSON_D, GILT, GILT_D, EMBER, EMBER_W, VOID)
    B = bones(b, hip=22, chest=7, neck=16, hunch=2, shoulder=6.8, arm_y=12.6, leg_x=2.6, head_z=0.6,
              arm_rest=(14, 0, 3))
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("hose", (-3.8, -3.0, -2.4, 3.8, 3.6, 2.4), mat=crimson_d, tag="hose")
    t = b.part("torso", B["chest"])
    t.add("doublet", (-3.8, 0.0, -2.2, 3.8, 11.6, 2.4), mat=ash, tag="ash")
    t.add("tabard_front", (-3.6, -8.0, 2.4, 3.6, 11.4, 3.0), mat=crimson, tag="tabard")
    t.add("tabard_back", (-3.6, -8.0, -3.0, 3.6, 11.4, -2.4), mat=crimson, tag="tabard")
    t.add("capelet", (-4.6, 7.6, -3.6, 4.6, 12.2, 3.2), mat=crimson_d, tag="cape")
    t.add("collar", (-3.4, 11.4, -2.8, 3.4, 12.6, 3.0), mat=ash_l, tag="ash")
    t.add("horn_strap", (-3.9, 2.0, -2.5, 3.9, 3.0, 3.1), mat=gilt_d, tag="trim", rot=("z", 22.5, (0, 2.5, 0)))
    h = b.part("head", B["head"])
    h.add("face", (-2.6, 0.0, -2.4, 2.6, 6.0, 2.6), mat=ash, tag="ash")
    h.add("hair", (-2.9, 2.2, -2.8, 2.9, 6.6, 1.0), mat=ash_d, tag="ash")
    both(h, "bob", (2.4, 0.6, -2.6, 3.0, 4.4, 1.4), mat=ash_d, tag="ash")
    h.add("cap", (-3.0, 6.0, -3.0, 3.0, 7.6, 3.0), mat=crimson_d, tag="cap")
    h.add("cap_roll", (-3.2, 5.6, -3.2, 3.2, 6.4, 3.2), mat=gilt_d, tag="trim")
    h.add("feather", (-3.7, 6.2, -5.6, -2.9, 7.6, 1.0), mat=ash_l, tag="plume", rot=("x", 22.5, (-3.3, 6.9, 1.0)))
    g = b.part("glow", B["head"], bright=True)
    both(g, "eye", (0.6, 3.0, 2.55, 1.7, 3.8, 2.8), mat=ember_w, tag="light")
    g.add("mouth", (-0.7, 1.2, 2.55, 0.7, 1.6, 2.7), mat=ember, tag="light")
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "sleeve", (-1.6, -8.2, -1.6, 1.6, 1.0, 1.6), side, mat=ash, tag="ash")
        add(a, "fore", (-1.3, -14.6, -1.3, 1.3, -8.2, 1.3), side, mat=crimson, tag="tabard")
        add(a, "hand", (-1.3, -17.4, -1.3, 1.3, -14.6, 1.5), side, mat=ash, tag="ash")
        leg = b.part("leg_" + n, B["leg_" + n])
        add(leg, "thigh", (-1.4, -10.0, -1.4, 1.4, 0.6, 1.4), side, mat=crimson_d, tag="hose")
        add(leg, "shin", (-1.5, -19.4, -1.5, 1.5, -10.0, 1.5), side, mat=ash_d, tag="ash")
        add(leg, "shoe", (-1.6, -21.0, -1.6, 1.6, -19.4, 3.4), side, mat=char, tag="boot")
    # the herald's trumpet in the right fist, the bell forward and a little down, its pennon hanging under it
    tr = b.part("trumpet", B["arm_r"])
    tilt = ("x", 22.5, (0, -16.0, 0))
    tr.add("mouthpiece", (-0.45, -16.45, -3.2, 0.45, -15.55, 0.0), mat=gilt, tag="trim", rot=tilt)
    tr.add("tube", (-0.5, -16.5, 0.0, 0.5, -15.5, 25.0), mat=gilt, tag="trim", rot=tilt)
    tr.add("knop", (-0.9, -16.9, 11.0, 0.9, -15.1, 13.0), mat=gilt_d, tag="trim", rot=tilt)
    tr.add("bell_1", (-0.9, -16.9, 22.0, 0.9, -15.1, 25.0), mat=gilt, tag="trim", rot=tilt)
    tr.add("bell_2", (-1.5, -17.5, 25.0, 1.5, -14.5, 27.0), mat=gilt, tag="trim", rot=tilt)
    tr.add("bell_3", (-2.3, -18.3, 27.0, 2.3, -13.7, 28.6), mat=gilt, tag="trim", rot=tilt)
    tr.add("bell_lip", (-2.8, -18.8, 28.6, 2.8, -13.2, 29.4), mat=gilt_d, tag="trim", rot=tilt)
    tr.add("bell_mouth", (-1.9, -17.9, 29.35, 1.9, -14.1, 29.45), mat=char, tag="ink", rot=tilt)
    tr.add("pennon", (-0.2, -24.0, 5.0, 0.2, -16.5, 21.0), mat=crimson, tag="pennon", rot=tilt)
    tr.add("pennon_fringe", (-0.25, -25.0, 5.0, 0.25, -24.0, 21.0), mat=gilt_d, tag="trim", rot=tilt)
    banner_part(b, B["hips"], (crimson, crimson_d, gilt, gilt_d, char))
    cracks(b, ember, ("ash",), 71, cell=4.0, width=0.55, share=0.4)
    ash_and_soot(b, ash_l, char, ("ash", "tabard", "cape", "cap", "boot"), 73, share=0.4)
    hems(b, ("tabard", "cape"), amount=0.12)
    banner_paint(b, gilt, crimson_d)
    lit(b)

    @b.paint
    def _page(P):
        # the court's quarters, gilt and crimson, and the sun over all of them
        if P.tag == "tabard" and P.name == "torso" and P.face.dir in ("south", "north"):
            h_, w_ = P.ramp.shape
            if h_ >= 10 and w_ >= 6:
                P.set(quarters(h_, w_), gilt_d)
                m = sun_mask(h_, w_, cy=h_ * 0.3, r=1.4)
                P.set(m, gilt)
        if P.tag == "pennon" and sides(P):
            h_, w_ = P.ramp.shape
            if h_ >= 6 and w_ >= 8:
                P.set(sun_mask(h_, w_, r=1.2), gilt)
    b.point("hand_r", B["arm_r"], (0, -16.0, 0))
    b.point("hand_l", B["arm_l"], (0, -16.0, 0))
    b.point("weapon", B["arm_r"], (0, -26.0, 26.0))
    b.point("head", B["head"], (0, 3, 0))
    b.point("mouth", B["head"], (0, 1.4, 2.8))
    return b


# ================================================================================================ the Cinder Herald
def cinder_herald():
    """The voice of the court, a room's Warden: he called the court to the throne for the last feast, and he
    calls it still. Half again a man, in a black coif under the herald's crowned cap, the ermine collar and the
    chain of office over a doublet of black velvet, the quartered tabard with the sun, a mantle of court crimson;
    a great bardiche whose edge still burns. He plants the war banner like his pages."""
    b = Boss("mob_f3_herald")
    b.size, b.scale_ref = 1.33, 1.45
    ash, ash_d, ash_l, char, char_d, crimson, crimson_d, gilt, gilt_d, gilt_l, steel_l, ember, ember_w, ivory, void = \
        ramps(b, ASH, ASH_D, ASH_L, CHAR, CHAR_D, CRIMSON, CRIMSON_D, GILT, GILT_D, GILT_L, STEEL_L, EMBER,
              EMBER_W, IVORY, VOID)
    B = bones(b, hip=26, chest=9, neck=20, hunch=3, shoulder=9.4, arm_y=15.6, leg_x=3.8, head_z=0.8,
              arm_rest=(12, 0, 6))
    B["tabard"] = b.bone("tabard", B["hips"], (0, 3.0, 4.0))
    B["cape"] = b.bone("cape", B["chest"], (0, 15.0, -4.2))
    p = b.part("pelvis", B["hips"], shadow=True)
    p.add("waist", (-5.2, -2.0, -3.4, 5.2, 5.0, 3.4), mat=char, tag="velvet")
    p.add("belt", (-5.6, 3.0, -3.8, 5.6, 5.0, 3.8), mat=gilt_d, tag="trim")
    p.add("skirt_back", (-5.4, -12.0, -3.8, 5.4, 3.0, -2.6), mat=char, tag="velvet")
    both(p, "skirt_side", (4.2, -12.0, -3.6, 5.6, 3.0, 2.8), mat=char, tag="velvet")
    tb = b.part("tabard", B["tabard"])
    tb.add("cloth", (-4.6, -17.0, 0.0, 4.6, 1.0, 0.8), mat=crimson, tag="tabard")
    tb.add("fringe", (-4.6, -18.2, 0.05, 4.6, -17.0, 0.75), mat=gilt_d, tag="trim")
    t = b.part("torso", B["chest"])
    t.add("doublet", (-5.8, 0.0, -3.4, 5.8, 14.0, 3.8), mat=char, tag="velvet")
    t.add("tabard_up", (-4.6, 0.6, 3.8, 4.6, 13.0, 4.4), mat=crimson, tag="tabard")
    t.add("ermine", (-6.8, 12.0, -4.2, 6.8, 16.4, 4.4), mat=ivory, tag="ermine")
    t.add("ermine_low", (-6.0, 10.4, 2.8, 6.0, 12.0, 4.6), mat=ivory, tag="ermine")
    t.add("chain", (-4.2, 9.4, 4.4, 4.2, 10.4, 4.9), mat=gilt, tag="chain")
    both(t, "chain_side", (3.6, 9.4, 3.0, 4.6, 12.4, 4.9), mat=gilt, tag="chain")
    t.add("badge", (-1.6, 5.6, 4.4, 1.6, 9.4, 5.2), mat=gilt_l, tag="badge")
    cp = b.part("cape", B["cape"])
    cp.add("mantle", (-7.0, -30.0, -1.6, 7.0, 1.0, 0.6), mat=crimson_d, tag="cape")
    for i, x in enumerate((-4.6, 0.0, 4.6)):
        cp.add("fold%d" % i, (x - 1.2, -30.0, -2.4, x + 1.2, -1.0, -1.6), mat=crimson_d, tag="cape")
    cp.add("hem", (-7.2, -31.2, -2.6, 7.2, -30.0, 0.8), mat=gilt_d, tag="trim")
    h = b.part("head", B["head"])
    h.add("face", (-3.0, 0.0, -2.8, 3.0, 7.0, 3.0), mat=ash, tag="ash")
    h.add("coif", (-3.5, -1.2, -3.6, 3.5, 6.6, 1.6), mat=char_d, tag="velvet")
    both(h, "coif_cheek", (2.8, -1.2, 1.6, 3.5, 5.6, 2.6), mat=char_d, tag="velvet")
    h.add("nose", (-0.6, 2.4, 3.0, 0.6, 4.4, 3.8), mat=ash, tag="ash")
    h.add("cap", (-3.4, 6.4, -3.4, 3.4, 11.0, 3.4), mat=crimson_d, tag="cap")
    h.add("circlet", (-3.7, 6.0, -3.7, 3.7, 7.6, 3.7), mat=gilt_d, tag="trim")
    for i, (x, z) in enumerate(((0.0, 3.7), (3.7, 0.0), (0.0, -3.7), (-3.7, 0.0))):
        h.add("point%d" % i, (x - 0.6, 7.6, z - 0.6, x + 0.6, 9.4, z + 0.6), mat=gilt, tag="trim")
    h.add("button", (-0.8, 11.0, -0.8, 0.8, 12.0, 0.8), mat=gilt, tag="trim")
    g = b.part("glow", B["head"], bright=True)
    both(g, "eye", (0.7, 4.2, 2.95, 2.1, 5.1, 3.2), mat=ember_w, tag="light")
    g.add("mouth", (-1.3, 1.0, 2.95, 1.3, 1.9, 3.15), mat=ember, tag="light")
    for side, n in SIDES:
        a = b.part("arm_" + n, B["arm_" + n])
        add(a, "sleeve", (-2.2, -9.4, -2.2, 2.2, 1.6, 2.2), side, mat=crimson, tag="tabard")
        add(a, "dag", (-2.6, -11.0, -2.6, 2.6, -9.4, 2.6), side, mat=gilt_d, tag="trim")
        add(a, "fore", (-1.6, -18.0, -1.6, 1.6, -11.0, 1.6), side, mat=char, tag="velvet")
        add(a, "glove", (-1.8, -21.6, -1.8, 1.8, -18.0, 2.0), side, mat=char_d, tag="glove")
        leg = b.part("leg_" + n, B["leg_" + n])
        add(leg, "hose", (-1.9, -12.0, -1.9, 1.9, 0.6, 1.9), side, mat=char, tag="velvet")
        add(leg, "boot", (-2.1, -23.4, -2.1, 2.1, -12.0, 2.3), side, mat=char_d, tag="boot")
        add(leg, "cuff", (-2.5, -14.4, -2.5, 2.5, -12.4, 2.7), side, mat=gilt_d, tag="trim")
        add(leg, "foot", (-2.1, -25.0, -2.1, 2.1, -23.4, 4.6), side, mat=char_d, tag="boot")
    # the bardiche, upright in the right fist: 90 px, the shaft and the head in two parts, the ember edge bright
    hb = b.part("halberd", B["arm_r"])
    hb.add("shaft", (-0.9, -40.0, -0.9, 0.9, 5.0, 0.9), mat=char, tag="haft")
    hb.add("shoe", (-1.2, -41.6, -1.2, 1.2, -40.0, 1.2), mat=gilt, tag="trim")
    for i, y in enumerate((-30.0, -12.0)):
        hb.add("band%d" % i, (-1.1, y, -1.1, 1.1, y + 1.2, 1.1), mat=gilt_d, tag="trim")
    hh = b.part("halberd_head", B["arm_r"])
    hh.add("shaft", (-0.9, 5.0, -0.9, 0.9, 32.0, 0.9), mat=char, tag="haft")
    hh.add("band2", (-1.1, 5.4, -1.1, 1.1, 6.8, 1.1), mat=gilt_d, tag="trim")
    hh.add("socket", (-1.3, 28.0, -1.3, 1.3, 33.0, 1.3), mat=gilt_d, tag="trim")
    hh.add("blade", (-0.5, 18.0, 1.0, 0.5, 40.0, 7.6), mat=steel_l, tag="blade")
    hh.add("beard", (-0.45, 14.0, 1.0, 0.45, 18.0, 4.6), mat=steel_l, tag="blade")
    hh.add("point", (-0.4, 40.0, 1.0, 0.4, 45.0, 4.0), mat=steel_l, tag="blade")
    hh.add("lug_low", (-0.6, 19.0, 0.6, 0.6, 21.0, 1.6), mat=gilt_d, tag="trim")
    hh.add("lug_up", (-0.6, 30.0, 0.6, 0.6, 32.0, 1.6), mat=gilt_d, tag="trim")
    hh.add("pennant", (-0.2, 20.0, -11.0, 0.2, 30.0, -1.0), mat=crimson, tag="pennon")
    hh.add("pennant_tail", (-0.2, 22.0, -15.0, 0.2, 27.0, -11.0), mat=crimson, tag="pennon")
    he = b.part("halberd_edge", B["arm_r"], bright=True)     # the edge still burns
    he.add("edge", (-0.55, 18.4, 7.6, 0.55, 40.0, 8.2), mat=ember, tag="light")
    he.add("edge_point", (-0.45, 40.0, 3.4, 0.45, 44.0, 4.2), mat=ember_w, tag="light")
    banner_part(b, B["hips"], (crimson, crimson_d, gilt, gilt_d, char))
    cracks(b, ember, ("ash",), 81, cell=4.0, width=0.55, share=0.45)
    ash_and_soot(b, ash_l, char_d, ("velvet", "tabard", "cape", "cap", "boot"), 83, share=0.4)
    hems(b, ("tabard", "cape"), amount=0.12)
    banner_paint(b, gilt, crimson_d)
    lit(b)

    @b.paint
    def _herald(P):
        if P.tag == "tabard" and P.face.dir in ("south", "north") and P.name in ("torso", "tabard"):
            h_, w_ = P.ramp.shape
            if h_ >= 10 and w_ >= 6:
                P.set(quarters(h_, w_), char)
                P.set(sun_mask(h_, w_, cy=min(5.0, h_ * 0.35), r=1.6), gilt)
        if P.tag == "ermine":
            n = hash01(np.floor(P.x), np.floor(P.y), np.floor(P.z), 85)
            P.set(n < 0.07, char_d)
        if P.tag == "chain" and sides(P):
            P.light[:, ::2] -= 0.08
        if P.tag == "badge" and P.face.dir == "south":
            P.light += 0.08
        if P.tag == "blade" and sides(P):
            P.light[:, -1:] += 0.12
        if P.tag == "pennon" and sides(P):
            P.light[:, ::3] -= 0.05
    b.point("hand_r", B["arm_r"], (0, -19.6, 0))
    b.point("hand_l", B["arm_l"], (0, -19.6, 0))
    b.point("weapon", B["arm_r"], (0, 30.0, 5.0))
    b.point("head", B["head"], (0, 4, 0))
    b.point("mouth", B["head"], (0, 1.4, 3.2))
    return b


# ================================================================================================ the Sovereign
BLACKGILT, BLACKGILT_D = "#2b2620", "#16120e"
BLADE, BLADE_L = "#544d47", "#a39a8f"
ERMINE, ERMINE_D = "#bdb5a3", "#857d6e"


def sovereign():
    """The Ashen Sovereign. The court burned at its last feast, and the king burned on his throne and did not get
    up; what sits there now is the shape the fire left him: a king of ash a little over seven blocks tall, the ember
    still in every crack of him. A crown of blackened gold with tall points over a velvet cap, the face and the long
    beard ash, two coals for eyes under the brow; a cuirass of blackened gilt with the court's sun raised on it,
    great pauldrons, a surcoat of court crimson burnt nearly black, the ermine of his mantle gone grey, and the
    mantle itself to his heels. In his right fist the greatsword of state, as long as he is from the chin down, a
    fuller that burns from the guard to the point.

    Parts, as the director knows them:
      ash_*        everything that is the ash king (the shell): at the last phase it is shed and crumbles
      glare_*      the coals of his eyes and the ember in the crack of his breastplate (hidden with the shell)
      core_*       the ember core under the ash (alt, bright): what fights on after the shell falls
      crown        the crown: it stays on the core, and at his death it falls and rolls (the director shows this
                   part as an item of its own)
      sword_*      the greatsword on the bone "sword" in his right fist, its fuller bright (sword_fire)
      remains      a kneeling king of ash, never worn (alt): the director stands it where he died, an item
                   display at scale REMAINS_SCALE with its foot on the floor (the model's foot is at y -22)"""
    b = Boss("mob_f3_sovereign")
    b.size, b.scale_ref = 2.2, 3.6
    (ash, ash_d, ash_l, bgilt, bgilt_d, gilt, gilt_d, gilt_l, crimson, crimson_d, ermine, ermine_d, blade_, blade_l,
     ember, ember_d, ember_w, char, void) = ramps(
        b, ASH, ASH_D, ASH_L, BLACKGILT, BLACKGILT_D, GILT, GILT_D, GILT_L, CRIMSON, CRIMSON_D, ERMINE, ERMINE_D, BLADE,
        BLADE_L, EMBER, EMBER_D, EMBER_W, CHAR, VOID, noise_=0.012)

    hips = b.bone("hips", None, (0, 40, 0))
    chest = b.bone("chest", hips, (0, 9, 0), rest=(-4, 0, 0))
    head = b.bone("head", chest, (0, 29, 1.5), rest=(4, 0, 0))
    cape = b.bone("cape", chest, (0, 27, -10.6))
    tabard = b.bone("tabard", hips, (0, -1, 10.4))

    # ---------------------------------------------------------------------------------------- the ash king
    p = b.part("ash_pelvis", hips, shadow=True)
    p.add("waist", (-12, -6, -8.4, 12, 8, 8.6), mat=bgilt, tag="plate")
    p.add("belt", (-13, 1.6, -9.2, 13, 7.0, 9.6), mat=gilt_d, tag="trim")
    p.add("buckle", (-3.4, 0.6, 9.6, 3.4, 8.0, 11.0), mat=gilt, tag="trim")
    p.add("skirt_back", (-12.4, -22, -9.8, 12.4, 2, -7.6), mat=crimson_d, tag="robe")
    both(p, "skirt_side", (11.0, -22, -8.0, 13.2, 2, 6.0), mat=crimson_d, tag="robe")
    both(p, "tasset", (8.8, -11, -8.8, 14.8, 3, 9.0), mat=bgilt, tag="plate")
    both(p, "tasset_low", (9.6, -15, -7.8, 14.4, -11, 8.0), mat=bgilt_d, tag="plate")

    tb = b.part("ash_tabard", tabard)                     # the surcoat's front, the sun on it
    tb.add("cloth", (-8.4, -25.0, 0.0, 8.4, 1.0, 1.4), mat=crimson_d, tag="surcoat")
    tb.add("hem", (-8.4, -26.6, 0.0, 8.4, -25.0, 1.4), mat=gilt_d, tag="trim")

    t = b.part("ash_torso", chest)
    t.add("breast", (-15, -2, -9, 15, 26, 10.4), mat=bgilt, tag="plate")
    t.add("breast_front", (-12, 4, 10.4, 12, 24, 12.0), mat=bgilt, tag="breast")
    t.add("plackart", (-12.6, -8, -8, 12.6, -2, 10.6), mat=bgilt_d, tag="plate")
    t.add("backplate", (-14, 1, -10.6, 14, 25, -9), mat=bgilt_d, tag="plate")
    t.add("gorget", (-10, 25.4, -8, 10, 30, 9.6), mat=gilt_d, tag="trim")
    t.add("gorget_rim", (-10.6, 25.0, -8.6, 10.6, 26.2, 10.2), mat=gilt, tag="trim")
    for side, n in SIDES:
        pd = b.part("ash_pauldron_" + n, chest)
        add(pd, "pauldron", (14.0, 20.0, -10.8, 30.4, 30.0, 10.8), side, mat=bgilt, tag="plate")
        add(pd, "pauldron_2", (17.0, 15.0, -9.8, 31.6, 20.4, 9.8), side, mat=bgilt_d, tag="plate")
        add(pd, "pauldron_3", (20.0, 10.6, -8.6, 31.2, 15.4, 8.6), side, mat=bgilt, tag="plate")
        add(pd, "pauldron_band", (30.4, 19.6, -11.0, 31.4, 30.2, 11.0), side, mat=gilt_d, tag="trim")
        add(pd, "pauldron_lip", (14.0, 29.6, 10.8, 30.4, 30.4, 11.4), side, mat=gilt_d, tag="trim")
        add(pd, "pauldron_boss", (29.4, 21.0, -3.0, 31.2, 27.0, 3.0), side, mat=gilt, tag="trim")
    gc = b.part("glare_chest", chest, bright=True)        # the ember in the crack of the breastplate
    gc.add("crack_a", (-0.6, 10.0, 12.0, 0.6, 18.0, 12.25), mat=ember, tag="light")
    gc.add("crack_b", (0.6, 15.0, 12.0, 4.0, 16.0, 12.25), mat=ember, tag="light")
    gc.add("crack_c", (-3.6, 11.0, 12.0, -0.6, 12.0, 12.25), mat=ember_d, tag="light")

    # the mantle: the ermine shoulder cape and the mantle to his heels (two parts: a model holds 47 px)
    cp = b.part("ash_cape", cape)
    cp.add("collar", (-18.6, -8, -4.4, 18.6, 3.2, 1.6), mat=ermine, tag="ermine")
    cp.add("shoulder", (-18.4, -30, -5.4, 18.4, -6, 0.4), mat=crimson_d, tag="mantle")
    for i, x in enumerate((-12.0, 0.0, 12.0)):
        cp.add("fold%d" % i, (x - 1.8, -30, -6.4, x + 1.8, -7, -5.4), mat=crimson_d, tag="mantle")
    cp.add("shoulder_hem", (-18.8, -32.0, -6.8, 18.8, -30, 0.8), mat=ermine, tag="ermine")
    cm = b.part("ash_mantle", cape)
    cm.add("cloth", (-17.4, -64, -3.2, 17.4, -24, 0.0), mat=crimson_d, tag="mantle")
    for i, x in enumerate((-13.0, -6.4, 0.0, 6.4, 13.0)):
        cm.add("fold%d" % i, (x - 1.6, -64, -4.4, x + 1.6, -24, -3.2), mat=crimson, tag="mantle")
    cm.add("hem", (-17.8, -66.4, -4.8, 17.8, -64, 0.6), mat=ermine, tag="ermine")
    both(cm, "edge", (15.6, -64, -3.4, 17.8, -24, 0.4), mat=ermine, tag="ermine")

    h = b.part("ash_head", head)
    h.add("skull", (-8.0, 0, -8.6, 8.0, 19.0, 8.4), mat=ash_d, tag="skin")
    h.add("brow", (-8.4, 11.0, 7.8, 8.4, 13.8, 9.8), mat=char, tag="skin")
    h.add("nose", (-1.4, 5.4, 8.4, 1.4, 11.4, 10.8), mat=ash_d, tag="skin")
    both(h, "socket", (1.2, 8.0, 8.42, 5.8, 11.0, 8.5), mat=void, tag="ink")
    h.add("hair_back", (-8.6, 3.0, -9.4, 8.6, 18.0, -6.4), mat=ash, tag="hair")
    both(h, "hair_side", (7.4, 3.0, -7.6, 8.8, 17.0, 2.4), mat=ash, tag="hair")
    h.add("moustache", (-5.6, 4.2, 9.2, 5.6, 6.0, 11.2), mat=ash_l, tag="hair")
    h.add("beard", (-7.4, -3.0, 5.6, 7.4, 6.0, 12.6), mat=ash, tag="beard")
    h.add("beard_2", (-5.6, -9.0, 7.4, 5.6, -3.0, 13.6), mat=ash, tag="beard")
    h.add("beard_3", (-3.4, -14.6, 8.6, 3.4, -9.0, 13.8), mat=ash, tag="beard")
    h.add("beard_tip", (-1.6, -18.4, 9.6, 1.6, -14.6, 13.4), mat=ash_d, tag="beard")
    ge = b.part("glare", head, bright=True)               # two coals for eyes
    both(ge, "eye", (1.8, 8.6, 8.5, 5.0, 10.4, 8.75), mat=ember_w, tag="light")
    both(ge, "eye_rim", (1.4, 8.2, 8.48, 5.4, 8.6, 8.7), mat=ember_d, tag="light")

    cr = b.part("crown", head)                            # the crown: it stays on the core, and falls at the end
    cr.add("cap", (-7.4, 20.0, -7.4, 7.4, 24.8, 7.4), mat=crimson_d, tag="velvet")
    cr.add("band", (-8.8, 17.4, -8.8, 8.8, 22.6, 8.8), mat=gilt_d, tag="crown")
    cr.add("rim", (-9.2, 17.0, -9.2, 9.2, 18.2, 9.2), mat=gilt, tag="crown")
    for i, (x, z, tall) in enumerate(((0.0, 8.8, 1), (8.8, 0.0, 1), (0.0, -8.8, 1), (-8.8, 0.0, 1),
                                      (6.2, 6.2, 0), (6.2, -6.2, 0), (-6.2, -6.2, 0), (-6.2, 6.2, 0))):
        hgt = 9.4 if tall else 5.6
        w = 1.4 if tall else 1.1
        ax, az = (w, 0.6) if abs(z) > abs(x) else (0.6, w)
        if not tall:
            ax = az = 0.9
        cr.add("point%d" % i, (x - ax, 22.6, z - az, x + ax, 22.6 + hgt, z + az), mat=gilt_d, tag="crown")
        cr.add("finial%d" % i, (x - 0.7, 22.6 + hgt, z - 0.7, x + 0.7, 24.0 + hgt, z + 0.7), mat=gilt, tag="crown")
    for i, (x, z, dx, dz) in enumerate(((0.0, 8.8, 1.6, 0.5), (8.8, 0.0, 0.5, 1.6), (0.0, -8.8, 1.6, 0.5),
                                         (-8.8, 0.0, 0.5, 1.6))):
        cr.add("jewel%d" % i, (x - dx, 18.8, z - dz, x + dx, 21.2, z + dz), mat=ember, tag="jewel")
    cr.add("orb", (-1.4, 24.8, -1.4, 1.4, 27.6, 1.4), mat=gilt, tag="crown")

    for side, n in SIDES:
        arm = b.bone("arm_" + n, chest, (side * 24, 22, 0))
        fore = b.bone("fore_" + n, arm, (side * 1, -20, 0), rest=(12, 0, 0))
        a = b.part("ash_arm_" + n, arm)
        add(a, "upper", (-5.4, -21, -5.4, 5.4, -2, 5.4), side, mat=bgilt_d, tag="plate")
        add(a, "rerebrace", (-6.0, -17, -6.0, 6.0, -8, 6.0), side, mat=bgilt, tag="plate")
        add(a, "sleeve", (-5.8, -8, -5.8, 5.8, -3, 5.8), side, mat=crimson_d, tag="robe")
        f = b.part("ash_fore_" + n, fore)
        add(f, "couter", (-6.4, -3.6, -6.6, 6.4, 3.4, 6.0), side, mat=gilt_d, tag="trim")
        add(f, "couter_wing", (6.4, -2.6, -3.0, 8.6, 2.6, 3.0), side, mat=gilt, tag="trim")
        add(f, "vambrace", (-5.8, -17, -5.8, 5.8, -2, 5.8), side, mat=bgilt, tag="plate")
        add(f, "cuff", (-6.8, -19.0, -6.8, 6.8, -15, 6.8), side, mat=gilt_d, tag="trim")
        add(f, "gauntlet", (-6.0, -26, -6.0, 6.0, -19.0, 6.4), side, mat=bgilt_d, tag="plate")
        add(f, "knuckles", (-6.4, -25.2, 2.8, 6.4, -21.4, 7.2), side, mat=gilt_d, tag="trim")
        leg = b.bone("leg_" + n, hips, (side * 8.6, -2, 0))
        shin = b.bone("shin_" + n, leg, (0, -18, 0))
        l = b.part("ash_leg_" + n, leg)
        add(l, "cuisse", (-6.6, -19, -6.6, 6.6, 2, 6.8), side, mat=bgilt, tag="plate")
        add(l, "poleyn", (-5.6, -21.6, 4.6, 5.6, -14.4, 9.6), side, mat=gilt_d, tag="trim")
        add(l, "poleyn_wing", (5.6, -20.4, 1.6, 7.6, -15.4, 7.6), side, mat=gilt, tag="trim")
        k = b.part("ash_shin_" + n, shin)
        add(k, "greave", (-6.0, -16, -6.0, 6.0, 1, 6.8), side, mat=bgilt_d, tag="plate")
        add(k, "greave_front", (-4.4, -15, 6.8, 4.4, -1, 8.0), side, mat=bgilt, tag="plate")
        add(k, "sabaton", (-6.8, -22, -7.6, 6.8, -15.6, 10.6), side, mat=bgilt, tag="foot")
        add(k, "toe", (-6.0, -22, 10.6, 6.0, -18.4, 14.6), side, mat=gilt_d, tag="foot")
        b.point("hand_" + n, fore, (side * 0.3, -22, 0))
        b.point("foot_" + n, shin, (0, -22, 3))

        # --------------------------------------------------------------------------- the ember core (alt)
        q = b.part("core_arm_" + n, arm, bright=True)
        q.alt = True
        add(q, "bone", (-3.6, -20.4, -3.6, 3.6, -0.6, 3.6), side, mat=ember, tag="core")
        add(q, "shoulder", (-4.6, -5.0, -4.6, 4.6, 0.6, 4.6), side, mat=ember_d, tag="core")
        q = b.part("core_fore_" + n, fore, bright=True)
        q.alt = True
        add(q, "bone", (-3.0, -18.0, -3.0, 3.0, -1.0, 3.0), side, mat=ember, tag="core")
        add(q, "hand", (-3.8, -24.6, -3.6, 3.8, -18.0, 4.0), side, mat=ember, tag="core")
        for i, x in enumerate((-2.6, 0.0, 2.6)):
            add(q, "claw%d" % i, (x - 0.7, -28.4, 1.0, x + 0.7, -24.6, 2.6), side, mat=ember_w, tag="claw")
        q = b.part("core_leg_" + n, leg, bright=True)
        q.alt = True
        add(q, "bone", (-4.2, -18.6, -4.2, 4.2, 1.0, 4.2), side, mat=ember, tag="core")
        q = b.part("core_shin_" + n, shin, bright=True)
        q.alt = True
        add(q, "bone", (-3.6, -16.0, -3.6, 3.6, 0.0, 3.6), side, mat=ember, tag="core")
        add(q, "foot", (-4.4, -22.0, -5.0, 4.4, -16.0, 9.0), side, mat=ember_d, tag="core")

    q = b.part("core_pelvis", hips, bright=True)
    q.alt = True
    q.add("loins", (-10.0, -5.0, -6.6, 10.0, 7.0, 6.6), mat=ember_d, tag="core")
    q.add("spine", (-2.4, 6.0, -5.6, 2.4, 9.6, -1.0), mat=ember, tag="core")
    q = b.part("core_torso", chest, bright=True)
    q.alt = True
    q.add("ribs", (-11.6, 2.0, -7.4, 11.6, 23.0, 8.0), mat=ember, tag="ribs")
    both(q, "clavicle", (11.0, 19.0, -3.6, 21.4, 24.0, 3.6), mat=ember_d, tag="core")
    q.add("waist", (-7.4, -4.0, -5.4, 7.4, 2.0, 5.6), mat=ember_d, tag="core")
    q.add("collar", (-13.0, 21.0, -6.0, 13.0, 25.0, 6.4), mat=ember_d, tag="core")
    q.add("neck", (-3.6, 25.0, -3.0, 3.6, 30.0, 3.6), mat=ember, tag="core")
    q.add("heart", (-3.4, 12.0, 7.8, 3.4, 18.6, 9.4), mat=ember_w, tag="heart")
    q = b.part("core_head", head, bright=True)
    q.alt = True
    q.add("skull", (-7.4, 3.0, -7.6, 7.4, 18.8, 7.6), mat=ember, tag="core")
    q.add("jaw", (-5.6, -2.4, -2.0, 5.6, 3.0, 7.0), mat=ember_d, tag="core")
    both(q, "eye", (1.6, 8.4, 7.55, 5.2, 10.8, 7.85), mat=ember_w, tag="claw")
    q.add("mouth", (-3.6, -0.6, 6.95, 3.6, 0.8, 7.15), mat=ember_w, tag="claw")

    # ---------------------------------------------------------------------------------------- the greatsword
    # its bone in the right fist; the grip along +y through the fist, the blade up, the edges fore and aft (+z/-z)
    fore_r = [bn for bn in b.bones if bn.name == "fore_r"][0]
    sw = b.bone("sword", fore_r, (-0.3, -22, 1.0), rest=(-14, 90, 0))
    s1 = b.part("sword", sw)                               # pommel, grip, guard and the blade's root
    s1.add("pommel", (-2.2, -11.6, -2.2, 2.2, -7.6, 2.2), mat=gilt, tag="trim")
    s1.add("pommel_jewel", (-2.3, -10.4, -0.8, 2.3, -8.8, 0.8), mat=ember, tag="jewel")
    s1.add("grip", (-1.4, -7.6, -1.4, 1.4, 6.2, 1.4), mat=char, tag="grip")
    s1.add("guard", (-1.6, 6.2, -10.6, 1.6, 8.8, 10.6), mat=gilt_d, tag="trim")
    for zz in (1, -1):
        s1.add("quillon_%s" % ("f" if zz > 0 else "b"),
               (-2.0, 5.0, min(zz * 10.6, zz * 13.0), 2.0, 9.8, max(zz * 10.6, zz * 13.0)), mat=gilt, tag="trim")
    s1.add("ricasso", (-0.9, 8.8, -3.6, 0.9, 13.0, 3.6), mat=blade_, tag="blade")
    s1.add("blade", (-0.8, 13.0, -3.8, 0.8, 35.0, 3.8), mat=blade_, tag="blade")
    s2 = b.part("sword_blade", sw)
    s2.add("blade", (-0.8, 35.0, -3.4, 0.8, 56.0, 3.4), mat=blade_, tag="blade")
    s2.add("taper", (-0.7, 56.0, -2.6, 0.7, 63.0, 2.6), mat=blade_, tag="blade")
    s2.add("point", (-0.55, 63.0, -1.4, 0.55, 68.6, 1.4), mat=blade_, tag="blade")
    sf = b.part("sword_fire", sw, bright=True)            # the fuller burns from the guard to the point
    sf.add("fuller", (-0.95, 11.0, -0.9, 0.95, 54.0, 0.9), mat=ember, tag="fuller")
    sf.add("fuller_tip", (-0.85, 54.0, -0.5, 0.85, 57.6, 0.5), mat=ember_d, tag="fuller")

    # ---------------------------------------------------------------------------------------- the remains (alt)
    # a king of ash kneeling, bowed, the hands on his thighs; shown by the director as an item of its own
    rm = b.part("remains", hips)
    rm.alt = True
    rm.add("mound", (-15.0, -22.0, -13.0, 15.0, -19.6, 15.0), mat=ash_d, tag="mound")
    rm.add("mound_2", (-11.0, -19.6, -10.0, 11.0, -18.4, 12.0), mat=ash, tag="mound")
    both(rm, "shin", (2.6, -19.6, -11.0, 8.4, -14.6, 5.6), mat=ash, tag="ash")
    both(rm, "foot", (3.4, -19.6, -13.0, 7.6, -16.4, -11.0), mat=ash_d, tag="ash")
    rm.add("lap", (-8.6, -16.0, -9.0, 8.6, -7.0, 5.0), mat=ash, tag="ash")
    bow = ("x", 22.5, (0.0, -7.0, -3.0))
    rm.add("body", (-8.4, -8.0, -8.0, 8.4, 9.0, 3.6), mat=ash, tag="ash", rot=bow)
    rm.add("mantle", (-9.4, -12.0, -10.0, 9.4, 9.0, -6.4), mat=ash_d, tag="ash", rot=bow)
    both(rm, "pauldron", (7.4, 3.6, -7.6, 12.6, 9.0, 3.2), mat=ash_d, tag="ash", rot=bow)
    both(rm, "arm", (8.6, -11.0, -3.0, 12.0, 4.0, 1.6), mat=ash, tag="ash", rot=bow)
    nod = ("x", 45, (0.0, 9.0, 0.0))
    rm.add("head", (-5.4, 9.0, -3.4, 5.4, 19.0, 6.6), mat=ash, tag="ash", rot=nod)
    rm.add("beard", (-4.0, 4.0, 3.6, 4.0, 11.0, 9.0), mat=ash_l, tag="ash", rot=nod)
    for i, (x, z, w) in enumerate(((-11.0, 9.0, 3.0), (10.0, 10.0, 2.6), (12.0, -6.0, 2.4), (-12.0, -8.0, 2.8))):
        rm.add("heap%d" % i, (x - w, -19.6, z - w, x + w, -17.2, z + w), mat=ash_l, tag="mound")

    b.point("weapon", sw, (0, 50, 0))
    b.point("sword_tip", sw, (0, 68, 0))
    b.point("sword_pommel", sw, (0, -11, 0))
    b.point("head", head, (0, 12, 0))
    b.point("mouth", head, (0, 4.0, 11.0))
    b.point("heart", chest, (0, 15, 12.6))
    b.point("crown", head, (0, 24, 0))
    b.point("top", head, (0, 36, 0))

    # ---------------------------------------------------------------------------------------- paint
    edge(b, gilt_d, ("plate", "breast"), rows=1, where="top")
    rivets(b, gilt_d, ("plate",), every=5)
    cracks(b, ember, ("skin",), 101, cell=4.4, width=0.6, share=0.5, light=0.26)
    cracks(b, ember_d, ("plate", "breast"), 103, cell=6.0, width=0.5, share=0.22, light=0.22,
           faces=("south", "north", "east", "west"))
    cracks(b, ember_d, ("beard", "hair"), 105, cell=3.6, width=0.45, share=0.25, light=0.2)
    ash_and_soot(b, ash_l, char, ("plate", "breast", "mantle", "robe", "surcoat", "foot"), 107, share=0.4)
    worn(b, char, ("ermine",), 109, reach=2.0, share=0.5)
    hems(b, ("mantle", "robe", "surcoat"), amount=0.12)
    veins(b, ember_d, ("core", "ribs"), 111, cell=4.2, width=0.8)
    glow(b, ("heart", "claw"), 0.35)
    glow(b, ("light", "fuller"), 0.3)
    glow(b, ("core",), 0.12)

    @b.paint
    def _king(P):
        # the court's sun raised on the breastplate and on the surcoat; the beard's strands; the ermine's tails;
        # the blade's bevel; the crown's jewels; the mantle's folds
        if P.tag in ("breast", "surcoat") and P.face.dir == "south":
            h_, w_ = P.ramp.shape
            if h_ >= 12 and w_ >= 12:
                m = sun_mask(h_, w_, cy=h_ * (0.45 if P.tag == "breast" else 0.3), r=min(h_, w_) * 0.17)
                P.set(m, gilt)
                P.light[m] += 0.06
        if P.tag in ("beard", "hair") and sides(P):
            P.light[:, ::2] -= 0.07
            P.set((np.arange(P.ramp.shape[1])[None, :] % 3 == 1) & (np.arange(P.ramp.shape[0])[:, None] % 4 != 3), ash_l)
        if P.tag == "ermine":
            n = hash01(np.floor(P.x), np.floor(P.y), np.floor(P.z), 113)
            P.set(n < 0.08, char)
        if P.tag == "blade" and sides(P) and P.face.dir in ("north", "south"):
            P.light[:, :] += 0.08
        if P.tag == "blade" and sides(P) and P.face.dir in ("east", "west"):
            h_, w_ = P.ramp.shape
            if w_ >= 4:
                P.set(np.zeros((h_, w_), dtype=bool) | (np.arange(w_)[None, :] == 0) |
                      (np.arange(w_)[None, :] == w_ - 1), blade_l)
        if P.tag == "jewel":
            P.light += 0.25
        if P.tag == "ribs" and P.face.dir in ("south", "north"):
            h_, w_ = P.ramp.shape
            m = (np.arange(h_)[:, None] % 4 == 2) & (np.abs(np.arange(w_)[None, :] - (w_ - 1) / 2.0) > 1.6)
            m &= np.arange(h_)[:, None] < h_ - 4
            P.set(m, char)
        if P.tag == "mantle" and sides(P):
            P.light[:, ::4] -= 0.05
        if P.tag == "grip" and sides(P):
            P.light[np.mod(np.floor(P.y), 2.0) == 0] -= 0.08
        if P.tag in ("ash", "mound"):
            n = hash01(np.floor(P.x), np.floor(P.y), np.floor(P.z), 115)
            P.light[n < 0.1] -= 0.08
            P.light[n > 0.93] += 0.06
    return b


# ================================================================================================ what falls
def shot_cinder():
    """A burning cinder as the Cinder Rain drops it: a lump of coal with the fire in its cracks, bright."""
    b = Boss("mob_f3_cinder")
    b.size, b.scale_ref = 1.0, 1.0
    char, ember, ember_d, ember_w = ramps(b, CHAR, EMBER, EMBER_D, EMBER_W)
    bone = b.bone("hips", None, (0, 0, 0))
    q = b.part("shot", bone, bright=True)
    q.add("lump", (-3.0, -2.6, -3.0, 3.0, 2.6, 3.0), mat=char, tag="coal")
    q.add("lump_b", (-2.4, -3.4, -2.4, 2.4, 3.4, 2.4), mat=char, tag="coal", rot=("y", 45, (0, 0, 0)))
    q.add("flame", (-2.0, 2.6, -2.0, 2.0, 5.0, 2.0), mat=ember, tag="light")
    q.add("flame_2", (-1.3, 5.0, -1.3, 1.3, 7.4, 1.3), mat=ember_w, tag="light")
    q.add("flame_tip", (-0.6, 7.4, -0.6, 0.6, 9.6, 0.6), mat=ember, tag="light")
    cracks(b, ember, ("coal",), 91, cell=2.4, width=0.6, share=0.8, light=0.3)
    return b


def all_f3():
    return [courtier(), cinderling(), acolyte(), cinder_guard(), page(), cinder_herald(), sovereign(),
            shot_cinder()]


_WALK = {"leg_l": (-28, 0, 0), "leg_r": (24, 0, 0), "arm_l": (20, 0, 0), "arm_r": (-20, 0, 0), "chest": (-4, 6, 0)}
_WINDUP = {"chest": (14, -25, 0), "arm_r": (150, 0, -20), "arm_l": (-30, 0, 20), "head": (-10, 20, 0)}
POSES = {m: {"windup": _WINDUP, "walk": _WALK} for m in (
    "mob_f3_courtier", "mob_f3_acolyte", "mob_f3_guard", "mob_f3_page", "mob_f3_herald")}
POSES["mob_f3_cinderling"] = {"run": {"leg_l": (-26, 0, 0), "leg_r": (26, 0, 0), "arm_l": (20, 0, 0),
                                      "arm_r": (-20, 0, 0), "tail1": (-10, 0, 0)}}
