"""The dungeons' props, part f2: Floor 2, Frostbound. Codes 9220..9299 (see dungeon_props.py: PARTS).

One function per name in _NAMES, each returning G.model(textures, elements, particle=...) or, for a lamp,
(model, [centre of the flame]). The helpers and textures of dungeon_props.py are there to use through D() (the
base module imports this one, so import it late).

The garrison's keep under the island: everything here was a soldier's and is under ice now. Pale iron, spruce
under rime, the watch's blue with its white anchor, and the men themselves, who never stood down.
"""
import math
import random

from gen_hub_props import box, face_box, tiled

BASE = 9220
ROOM = 80
_NAMES = (
    # light
    'dgn2_lamp_hang', 'dgn2_lamp_wall', 'dgn2_brazier_cold', 'dgn2_brazier_dead',
    # doors and gates (three blocks wide in the model; set with scale 5/3 into a door mouth)
    'dgn2_gate', 'dgn2_door', 'dgn2_gate_raised',
    # the watch
    'dgn2_frozen_guard', 'dgn2_frozen_sit', 'dgn2_snowed_man',
    # ice
    'dgn2_icicles', 'dgn2_icicles_wide', 'dgn2_icicle_big', 'dgn2_ice_spikes',
    # the barracks
    'dgn2_bunk', 'dgn2_bunk_snowed', 'dgn2_locker', 'dgn2_table', 'dgn2_bench',
    # arms
    'dgn2_rack_arms', 'dgn2_spear_stand', 'dgn2_shields', 'dgn2_banner',
    # the keep's gear
    'dgn2_winch', 'dgn2_crates_frost',
    # (appended: a name's place is its code) the rest of the watch
    'dgn2_frozen_push', 'dgn2_frozen_officer', 'dgn2_frozen_horn',
    # the inner keep's rooms
    'dgn2_grindstone', 'dgn2_armour_stand', 'dgn2_cask', 'dgn2_hooks', 'dgn2_well', 'dgn2_pell', 'dgn2_target',
    'dgn2_cauldron', 'dgn2_pots', 'dgn2_map_table', 'dgn2_chair', 'dgn2_standard', 'dgn2_pay_chest',
    # the anchor works
    'dgn2_capstan_bar', 'dgn2_sluice_wheel', 'dgn2_anchor_ring',
)
FOOT = {'dgn2_gate': -16, 'dgn2_door': -16, 'dgn2_frozen_guard': -16, 'dgn2_frozen_push': -16,
        'dgn2_frozen_horn': -16}
HAY = 'minecraft:block/hay_block_side'
MEAT = 'minecraft:block/white_terracotta'
GOLD = 'minecraft:block/gold_block'
TARGET = 'minecraft:block/target_top'

SPRUCE = 'minecraft:block/stripped_spruce_log'
PLANK = 'minecraft:block/spruce_planks'
DARKPLANK = 'minecraft:block/dark_oak_planks'
STEEL = 'minecraft:block/iron_block'
ICE = 'minecraft:block/packed_ice'
BLUEICE = 'minecraft:block/blue_ice'
SNOW = 'minecraft:block/snow'
LEATHER = 'minecraft:block/brown_terracotta'
STONE = 'minecraft:block/polished_andesite'


def D():
    import dungeon_props
    return dungeon_props


def B(*a, **k):
    return D().B(*a, **k)


def R(*a):
    return D().R(*a)


def oct(e, axis='y'):
    return D().oct(e, axis)


def dull(els):
    for e in els:
        e['shade'] = False
    return els


def icicle(x, z, top, drop, w=1.6, tex='#c', tip='#b'):
    """One icicle hanging from `top`: a thick root, a thin point."""
    cut = top - drop * 0.55
    return [B(x - w / 2, cut, z - w / 2, x + w / 2, top, z + w / 2, tex),
            B(x - w / 4, top - drop, z - w / 4, x + w / 4, cut, z + w / 4, tip)]


# ---------------------------------------------------------------------------------------------------- textures
def paint(G):
    """Pale iron, the cold flame, rime, spruce under frost, the watch's mail, cloth and skin, the anchor."""
    def paleiron(x, y):
        base = G._mix((146, 158, 172), (112, 124, 140), ((x * 5 + y * 3) % 7) / 7.0)
        if (x * 7 + y * 13) % 17 == 0:
            base = (220, 234, 244)
        if (x * 3 + y * 11) % 29 == 0:
            base = (86, 96, 112)
        return base
    G._paint('dgn2_paleiron', 9220, 4, paleiron)

    def coldfire(x, y):
        d = math.hypot(x - 7.5, y - 8.5) / 9.0
        return G._mix((244, 253, 255), (96, 176, 240), min(1.0, d * 1.3))
    G._paint('dgn2_coldfire', 9221, 3, coldfire)

    def rime(x, y):
        base = G._mix((238, 246, 252), (208, 226, 240), ((x * 3 + y * 5) % 6) / 6.0)
        if (x * 7 + y * 3) % 13 == 0:
            base = (176, 206, 232)
        return base
    G._paint('dgn2_rime', 9222, 3, rime)

    def frostwood(x, y):
        base = G._mix((104, 84, 66), (84, 68, 56), ((x * 2 + y * 7) % 5) / 5.0)
        if x % 5 == 4:
            base = (66, 54, 46)
        if y < 3 or (x * 5 + y * 9) % 11 == 0:
            base = G._mix(base, (226, 238, 248), 0.78 if y < 2 else 0.5)
        return base
    G._paint('dgn2_frostwood', 9223, 4, frostwood)

    def mail(x, y):
        base = (62, 70, 84) if (x + y) % 2 else (46, 52, 64)
        if (x * 5 + y * 7) % 9 == 0:
            base = (150, 172, 196)
        if y < 2:
            base = (196, 214, 230)
        return base
    G._paint('dgn2_mail', 9224, 4, mail)

    def anchor(x, y):
        """the garrison's sign: a white anchor"""
        on = (x in (7, 8) and 3 <= y <= 12) or (y == 5 and 5 <= x <= 10) \
            or (y in (1, 2) and x in (6, 7, 8, 9) and not (y == 2 and x in (7, 8))) or (y == 3 and x in (6, 9)) \
            or (y == 12 and 5 <= x <= 10) or (y == 11 and x in (4, 5, 10, 11)) or (y in (9, 10) and x in (3, 4, 11, 12))
        return on

    def tabard(x, y):
        base = G._mix((38, 56, 92), (28, 42, 72), ((x * 3 + y * 5) % 5) / 5.0)
        if anchor(x, y):
            base = (228, 238, 246)
        if y > 13 or (x * 7 + y * 5) % 23 == 0:
            base = G._mix(base, (214, 230, 244), 0.6)
        return base
    G._paint('dgn2_tabard', 9225, 3, tabard)

    def cloak(x, y):
        base = G._mix((44, 60, 96), (30, 44, 76), ((x * 5 + y * 2) % 6) / 6.0)
        if x % 6 == 5:
            base = (24, 34, 60)
        if y < 2 or (x * 3 + y * 7) % 19 == 0:
            base = G._mix(base, (222, 236, 248), 0.66)
        return base
    G._paint('dgn2_cloak', 9226, 3, cloak)

    def skin(x, y):
        base = G._mix((168, 184, 200), (140, 158, 180), ((x * 3 + y * 5) % 4) / 4.0)
        if (x * 5 + y * 11) % 13 == 0:
            base = (212, 228, 240)
        return base
    G._paint('dgn2_skin', 9227, 3, skin)

    def blanket(x, y):
        base = (88, 98, 116) if (x // 2 + y // 2) % 2 else (76, 86, 104)
        if y in (4, 5):
            base = (190, 204, 220)
        if (x * 7 + y * 3) % 17 == 0 or y > 13:
            base = G._mix(base, (228, 240, 250), 0.6)
        return base
    G._paint('dgn2_blanket', 9228, 3, blanket)

    def dark(x, y):
        return (20, 26, 38)
    G._paint('dgn2_dark', 9229, 2, dark)

    def emblem(x, y):
        """a shield's face: the watch's blue, a pale rim, the anchor"""
        if x in (0, 15) or y in (0, 15):
            return (150, 164, 180)
        base = G._mix((40, 60, 100), (30, 46, 80), ((x + y * 3) % 4) / 4.0)
        if anchor(x, y):
            base = (232, 240, 248)
        if (x * 5 + y * 3) % 19 == 0:
            base = G._mix(base, (220, 236, 248), 0.5)
        return base
    G._paint('dgn2_emblem', 9230, 3, emblem)

    def chart(x, y):
        """the council's map: parchment, the island's underside in ink, the anchor chains in the watch's blue"""
        base = G._mix((206, 196, 168), (188, 176, 148), ((x * 3 + y * 5) % 7) / 7.0)
        d = math.hypot(x - 7.5, y - 7.0)
        if 4.2 < d < 5.4 or (d < 4.2 and (x * 5 + y * 7) % 11 == 0):
            base = (74, 62, 50)
        if (abs(x - y) <= 0 or abs(x + y - 15) <= 0) and d > 5.4:
            base = (44, 66, 110)
        if x in (0, 15) or y in (0, 15):
            base = (150, 136, 108)
        if (x * 7 + y * 3) % 13 == 0 and y > 9:
            base = G._mix(base, (226, 238, 248), 0.7)
        return base
    G._paint('dgn2_chart', 9231, 3, chart)


# ------------------------------------------------------------------------------------------------------- light
def _lantern(cx, cz, top, k=1.0):
    """Frostbound's lantern: a tall narrow house of pale iron with a pointed roof, a cold flame standing in it,
    a beard of ice under the foot. `top` is the top of its ring. Returns (elements, centre of the flame)."""
    I, F = '#i', '#f'
    y = top
    els = [B(cx - 0.6 * k, y - 1.4 * k, cz - 0.25 * k, cx + 0.6 * k, y, cz + 0.25 * k, I)]
    y -= 1.4 * k
    for w in (1.0, 2.0, 3.0):                                   # the roof: three steps to a point
        els.append(B(cx - w * k, y - 0.9 * k, cz - w * k, cx + w * k, y, cz + w * k, I))
        y -= 0.9 * k
    els += oct(B(cx - 3.5 * k, y - 0.7 * k, cz - 3.5 * k, cx + 3.5 * k, y, cz + 3.5 * k, I))
    y -= 0.7 * k
    g1, g0 = y, y - 8.0 * k
    for (dx, dz) in ((-2.9, -2.9), (2.9, -2.9), (-2.9, 2.9), (2.9, 2.9)):
        els.append(B(cx + dx * k - 0.35 * k, g0, cz + dz * k - 0.35 * k, cx + dx * k + 0.35 * k, g1,
                     cz + dz * k + 0.35 * k, I))
    for (x0, z0, x1, z1) in ((-3.2, -3.2, 3.2, -2.7), (-3.2, 2.7, 3.2, 3.2), (-3.2, -3.2, -2.7, 3.2),
                             (2.7, -3.2, 3.2, 3.2)):           # the middle rail
        els.append(B(cx + x0 * k, g0 + 5.0 * k, cz + z0 * k, cx + x1 * k, g0 + 5.6 * k, cz + z1 * k, I))
    els += dull(oct(B(cx - 1.5 * k, g0 + 0.5 * k, cz - 1.5 * k, cx + 1.5 * k, g1 - 1.6 * k, cz + 1.5 * k, F)))
    els += dull([B(cx - 0.8 * k, g1 - 1.6 * k, cz - 0.8 * k, cx + 0.8 * k, g1 - 0.5 * k, cz + 0.8 * k, F)])
    els += oct(B(cx - 3.5 * k, g0 - 0.8 * k, cz - 3.5 * k, cx + 3.5 * k, g0, cz + 3.5 * k, I))
    els.append(B(cx - 2.0 * k, g0 - 1.5 * k, cz - 2.0 * k, cx + 2.0 * k, g0 - 0.8 * k, cz + 2.0 * k, I))
    b = g0 - 1.5 * k
    els += icicle(cx + 0.2 * k, cz - 0.3 * k, b, 5.6 * k, 1.8 * k)
    els += icicle(cx - 2.2 * k, cz + 1.4 * k, b + 0.7 * k, 3.4 * k, 1.2 * k)
    els += icicle(cx + 2.4 * k, cz + 0.6 * k, b + 0.7 * k, 2.6 * k, 1.1 * k)
    els += icicle(cx + 1.0 * k, cz - 2.6 * k, b + 0.7 * k, 2.0 * k, 1.0 * k)
    return els, (cx, (g0 + g1) / 2.0, cz)


def _lamp_tex(G):
    return {'i': G.NS + 'dgn2_paleiron', 'f': G.NS + 'dgn2_coldfire', 'c': ICE, 'b': BLUEICE}


def dgn2_lamp_hang(G):
    """The keep's lantern on its chain (hangs from y = 16): pale iron, a cold flame that never warmed anyone."""
    els = D().links(8.0, 8.0, 12.6, 16.0, '#i', k=0.9)
    lan, centre = _lantern(8.0, 8.0, 12.8, k=0.86)
    return G.model(_lamp_tex(G), els + lan, particle=G.NS + 'dgn2_paleiron'), [centre]


def dgn2_lamp_wall(G):
    """The same lantern on a forged bracket (the wall at z = 0), a brace under the arm, rime on the plate."""
    I = '#i'
    els = [B(6.4, 2.0, 0.0, 9.6, 15.6, 0.9, I), B(5.6, 13.4, 0.0, 10.4, 14.6, 1.2, I),
           B(5.6, 3.0, 0.0, 10.4, 4.2, 1.2, I),
           B(7.3, 13.0, 0.9, 8.7, 14.4, 9.4, I),
           B(7.4, 6.4, 0.6, 8.6, 7.6, 9.0, I, r=R(45, 'x', 8.0, 7.0, 0.9)),
           B(6.2, 15.6, 0.0, 9.8, 16.0, 1.6, '#r')]
    lan, centre = _lantern(8.0, 8.0, 13.2, k=0.74)
    tex = _lamp_tex(G)
    tex['r'] = G.NS + 'dgn2_rime'
    return G.model(tex, els + lan, particle=G.NS + 'dgn2_paleiron'), [centre]


def _brazier(G):
    """A watch brazier: a deep iron basket on three splayed legs, a hoop round its waist."""
    I = '#i'
    els = []
    for (x, z, ax, ang) in ((8.0, 3.4, 'x', 22.5), (4.0, 10.6, 'z', 22.5), (12.0, 10.6, 'z', -22.5)):
        els.append(B(x - 0.7, 0.0, z - 0.7, x + 0.7, 10.6, z + 0.7, I, r=R(ang, ax, x, 10.6, z)))
    els += oct(B(5.0, 4.6, 5.0, 11.0, 5.3, 11.0, I))
    els += oct(B(4.8, 9.6, 4.8, 11.2, 10.6, 11.2, I))
    els += oct(B(4.0, 10.6, 4.0, 12.0, 14.4, 12.0, I))
    els += oct(B(3.4, 12.0, 3.4, 12.6, 12.7, 12.6, I))
    els += oct(B(3.4, 14.4, 3.4, 12.6, 15.2, 12.6, I))
    return els


def dgn2_brazier_cold(G):
    """A brazier the cold lit: no coals in the basket but shards of ice that burn white and blue."""
    els = _brazier(G)
    F = '#f'
    els += dull(oct(B(4.6, 14.4, 4.6, 11.4, 16.0, 11.4, F)))
    for (x, z, h, w, ax, ang) in ((8.0, 8.0, 11.0, 2.6, 'x', 0), (5.8, 9.4, 7.0, 1.9, 'z', 22.5),
                                  (10.4, 6.6, 8.0, 1.9, 'z', -22.5), (9.6, 10.4, 5.6, 1.6, 'x', -22.5),
                                  (6.2, 5.8, 5.0, 1.5, 'x', 22.5)):
        e = [B(x - w / 2, 15.2, z - w / 2, x + w / 2, 15.2 + h * 0.62, z + w / 2, F),
             B(x - w / 4, 15.2 + h * 0.62, z - w / 4, x + w / 4, 15.2 + h, z + w / 4, F)]
        if ang:
            e = D().tilt(e, R(ang, ax, x, 15.2, z))
        els += dull(e)
    els += icicle(4.0, 8.0, 10.6, 4.6, 1.3) + icicle(11.4, 10.8, 10.6, 3.2, 1.1) + icicle(9.4, 4.2, 10.6, 3.8, 1.2)
    tex = _lamp_tex(G)
    return G.model(tex, els, particle=G.NS + 'dgn2_paleiron'), [(8.0, 19.0, 8.0)]


def dgn2_brazier_dead(G):
    """The watch fire that went out: the basket full of snow, ice down its legs."""
    els = _brazier(G)
    els += oct(B(4.2, 14.4, 4.2, 11.8, 16.4, 11.8, '#r'))
    els += [B(5.4, 16.4, 5.6, 10.4, 17.6, 10.6, '#r'), B(6.6, 17.6, 6.8, 9.4, 18.4, 9.4, '#r')]
    els += icicle(3.6, 7.0, 10.6, 6.0, 1.5) + icicle(12.2, 9.6, 10.6, 7.4, 1.6) + icicle(8.6, 3.8, 10.6, 4.4, 1.2) \
        + icicle(5.4, 12.0, 10.6, 3.0, 1.0)
    els += [B(1.6, 0.0, 9.0, 6.0, 1.6, 13.4, '#c'), B(10.2, 0.0, 9.2, 14.4, 1.2, 13.0, '#c')]
    tex = _lamp_tex(G)
    tex['r'] = G.NS + 'dgn2_rime'
    return G.model(tex, els, particle=G.NS + 'dgn2_paleiron')


# ------------------------------------------------------------------------------------------------------- gates
def dgn2_gate(G):
    """The keep's portcullis: a grid of pale iron with spiked feet, ice grown thick over its crossings and
    icicles under every rail. Three blocks wide and 2.4 high in the model (x -16..32, y -16..22.4) like the
    prison's; scale 5/3 fills a door mouth. Kin of the hub's dgn_gate_frost."""
    I = '#i'
    els = []
    xs = [-14.4 + i * 7.47 for i in range(7)]
    for i, x in enumerate(xs):
        els += tiled([x - 1.0, -13.6, 7.0], [x + 1.0, 22.4, 9.0], I)
        els.append(B(x - 0.6, -16.0, 7.4, x + 0.6, -13.6, 8.6, '#b'))
    for j, y in enumerate((-8.0, 4.0, 16.0)):
        els += tiled([-16.0, y, 6.8], [32.0, y + 1.8, 9.2], I)
        for k in range(10):
            x = -13.6 + k * 4.9
            drop = 1.6 + ((k * 7 + j * 5) % 5) * 1.1
            els += icicle(x, 8.0, y, drop, 1.3)
        for i, x in enumerate(xs):                              # ice over the crossings
            if (i * 3 + j * 5) % 4 != 1:
                s = 1.9 + ((i + j) % 3) * 0.5
                els.append(B(max(-16.0, x - s), y - 0.9, 6.3, min(32.0, x + s), y + 2.7, 9.7, '#c'))
    for (x, h, w) in ((-11.0, 9.0, 3.4), (2.0, 5.0, 3.0), (17.6, 11.0, 3.8), (27.4, 6.4, 3.0)):   # up from the sill
        els.append(B(x - w, -16.0, 5.8, x + w, -16.0 + h * 0.6, 10.2, '#c'))
        els.append(B(x - w * 0.5, -16.0 + h * 0.6, 6.4, x + w * 0.5, -16.0 + h, 9.6, '#b'))
    return G.model({'i': G.NS + 'dgn2_paleiron', 'c': ICE, 'b': BLUEICE}, els, particle=ICE)


def dgn2_door(G):
    """A door of the keep shut and frozen shut: two leaves of spruce under pale iron straps, the bar still down,
    ice grown up from the sill and down from the lintel. Three blocks wide and 2.4 high in the model
    (x -16..32, y -16..22.4): scale 5/3 fills a door mouth. Its back stands on the mouth's plane (z = 8)."""
    W_, I = '#w', '#i'
    els = tiled([-16.0, -16.0, 7.0], [8.0, 22.4, 8.6], W_) + tiled([8.0, -16.0, 7.0], [32.0, 22.4, 8.6], W_)
    for y in (-10.0, 3.0, 15.0):
        els += tiled([-16.0, y, 8.6], [7.4, y + 2.2, 9.3], I) + tiled([8.6, y, 8.6], [32.0, y + 2.2, 9.3], I)
        for x in (-13.0, -4.0, 5.0, 11.0, 20.0, 29.0):
            els.append(B(x - 0.6, y + 0.5, 9.3, x + 0.6, y + 1.7, 9.8, '#s'))
    els += [B(7.4, -16.0, 8.6, 8.6, 22.4, 9.4, I)]
    els += tiled([-14.0, -3.6, 9.4], [30.0, -1.2, 10.6], W_)
    els += [B(-15.0, -5.0, 9.3, -12.0, 0.2, 11.0, I), B(28.0, -5.0, 9.3, 31.0, 0.2, 11.0, I)]
    # ice from the sill: a ragged sheet, thicker at its foot
    for (x0, x1, h, t) in ((-16.0, -8.0, 9.0, 2.6), (-8.0, 0.0, 15.0, 2.0), (0.0, 7.0, 7.0, 2.8),
                           (7.0, 15.0, 11.0, 2.2), (15.0, 24.0, 5.6, 3.0), (24.0, 32.0, 13.0, 2.2)):
        els.append(B(x0, -16.0, 8.6, x1, -16.0 + h * 0.55, 8.6 + t, '#c'))
        els.append(B(x0 + 1.0, -16.0 + h * 0.55, 8.6, x1 - 1.4, -16.0 + h, 8.6 + t * 0.6, '#c'))
    # and from the lintel
    for k in range(11):
        x = -14.0 + k * 4.4
        els += icicle(x, 9.6, 22.4, 3.0 + ((k * 5) % 4) * 2.2, 1.6)
    els.append(B(-16.0, 21.2, 8.6, 32.0, 22.4, 10.6, '#r'))
    return G.model({'w': G.NS + 'dgn2_frostwood', 'i': G.NS + 'dgn2_paleiron', 's': STEEL, 'c': ICE, 'b': BLUEICE,
                    'r': G.NS + 'dgn2_rime'}, els, particle=G.NS + 'dgn2_frostwood')


def dgn2_gate_raised(G):
    """A portcullis wound up and frozen in its slot: only its lowest rails and the spiked feet show under the
    arch (it hangs from y = 16), and the ice has grown down from every spike. Three blocks wide in the model."""
    I = '#i'
    els = []
    xs = [-14.4 + i * 7.47 for i in range(7)]
    for i, x in enumerate(xs):
        els += tiled([x - 1.0, 2.4, 7.0], [x + 1.0, 16.0, 9.0], I)
        els.append(B(x - 0.6, 0.0, 7.4, x + 0.6, 2.4, 8.6, I))
        drop = (11.0, 5.0, 14.0, 7.0, 3.6, 12.0, 6.0)[i]
        els.append(B(x - 1.5, 0.0 - drop * 0.5, 6.5, x + 1.5, 1.2, 9.5, '#c'))
        els.append(B(x - 0.7, 0.0 - drop, 7.3, x + 0.7, 0.0 - drop * 0.5, 8.7, '#b'))
    for y in (4.6, 12.2):
        els += tiled([-16.0, y, 6.8], [32.0, y + 1.8, 9.2], I)
        for k in range(8):
            x = -11.0 + k * 5.6
            els += icicle(x, 8.0, y, 1.6 + ((k * 3) % 4) * 0.8, 1.2)
    els += [B(-16.0, 13.0, 5.8, -6.0, 16.0, 10.2, '#c'), B(4.0, 14.0, 6.0, 15.0, 16.0, 10.0, '#c'),
            B(22.0, 12.4, 5.8, 32.0, 16.0, 10.2, '#c')]
    return G.model({'i': G.NS + 'dgn2_paleiron', 'c': ICE, 'b': BLUEICE}, els, particle=ICE)


# --------------------------------------------------------------------------------------------------- the watch
def _watch_tex(G):
    return {'m': G.NS + 'dgn2_mail', 't': G.NS + 'dgn2_tabard', 'k': G.NS + 'dgn2_cloak', 's': G.NS + 'dgn2_skin',
            'i': G.NS + 'dgn2_paleiron', 'w': G.NS + 'dgn2_frostwood', 'r': G.NS + 'dgn2_rime', 'c': ICE,
            'b': BLUEICE, 'd': G.NS + 'dgn2_dark', 'e': G.NS + 'dgn2_emblem', 'l': LEATHER, 'x': STEEL}


def _helm(x, y, z):
    """A kettle helm over a mail coif: the head from the chin (y) up, facing +z."""
    els = [B(x - 2.2, y, z - 2.2, x + 2.2, y + 3.6, z + 2.2, '#m'),                    # the coif
           B(x - 1.5, y + 0.6, z + 2.2, x + 1.5, y + 2.8, z + 2.4, '#s'),              # the face
           B(x - 1.1, y + 1.7, z + 2.4, x - 0.3, y + 2.3, z + 2.5, '#d'),
           B(x + 0.3, y + 1.7, z + 2.4, x + 1.1, y + 2.3, z + 2.5, '#d')]
    els += oct(B(x - 3.2, y + 3.0, z - 3.2, x + 3.2, y + 3.8, z + 3.2, '#i'))           # the brim
    els += [B(x - 2.3, y + 3.8, z - 2.3, x + 2.3, y + 5.4, z + 2.3, '#i'),
            B(x - 1.4, y + 5.4, z - 1.4, x + 1.4, y + 6.0, z + 1.4, '#r')]
    return els


def dgn2_frozen_guard(G):
    """One of the watch at his post, as the cold left him: standing, spear grounded, shield at his knee, ice to
    the shins and hanging from helm, elbow and spear. Foot at y = -16; a little under two blocks tall."""
    els = oct(B(2.6, -16.0, 2.6, 13.4, -13.4, 13.4, '#c'))                             # the ice he stands in
    els += [B(4.0, -13.4, 4.4, 12.0, -11.0, 12.0, '#c'), B(9.4, -16.0, 2.4, 12.8, -5.0, 5.4, '#c',
                                                             r=R(22.5, 'z', 11.0, -16.0, 4.0)),
            B(9.8, -5.0, 3.0, 11.6, -1.0, 4.6, '#b', r=R(22.5, 'z', 11.0, -16.0, 4.0))]
    els += [B(5.0, -16.0, 6.6, 7.6, -4.6, 9.6, '#m'), B(8.4, -16.0, 6.6, 11.0, -4.6, 9.6, '#m')]     # legs
    els += [B(4.4, -7.4, 6.0, 11.6, -4.0, 10.2, '#m'),                                 # the mail skirt
            B(4.6, -4.0, 6.2, 11.4, 7.6, 10.0, '#t'),                                  # the tabard
            B(4.3, -4.8, 5.9, 11.7, -3.4, 10.3, '#l'),
            B(4.2, -8.0, 5.6, 11.8, 7.8, 6.3, '#k'),                                   # the cloak down his back
            B(3.8, -11.0, 5.2, 12.2, -8.0, 6.0, '#k')]
    els += [B(2.4, -2.6, 6.8, 4.6, 7.4, 9.4, '#m'),                                    # the shield arm, hanging
            B(11.4, 0.4, 6.8, 13.6, 7.4, 9.4, '#m'),                                   # the spear arm
            B(11.5, 0.4, 9.4, 13.5, 2.6, 12.6, '#m'),
            B(11.3, 0.0, 11.4, 13.7, 3.0, 13.0, '#l'),                                 # the glove on the shaft
            B(2.0, 6.2, 6.2, 5.0, 8.6, 10.0, '#i'), B(11.0, 6.2, 6.2, 14.0, 8.6, 10.0, '#i')]     # pauldrons
    els += _helm(8.0, 7.8, 8.0)
    els += tiled([12.1, -16.0, 11.8], [12.9, 27.0, 12.6], '#w')                        # the spear
    els += [B(11.7, 27.0, 11.9, 13.3, 28.2, 12.5, '#x'), B(12.0, 28.2, 12.0, 13.0, 31.6, 12.4, '#x')]
    els += [face_box([0.6, -15.0, 10.4], [6.6, -3.0, 11.4], '#x', {'south': ('#e', [0, 0, 16, 16])}),    # the shield
            B(1.6, -3.0, 10.4, 5.6, -1.6, 11.4, '#x')]
    # what the cold hung on him
    els += icicle(5.4, 10.6, 10.8, 3.4, 1.1) + icicle(10.4, 10.2, 10.8, 2.4, 0.9) + icicle(8.2, 5.2, 10.8, 2.8, 1.0)
    els += icicle(12.5, 12.8, 0.4, 4.6, 1.2) + icicle(3.4, 8.0, -2.6, 3.6, 1.2) + icicle(12.5, 12.2, 27.0, 3.0, 0.9)
    els += [B(2.0, 8.6, 6.4, 5.0, 9.2, 9.8, '#r'), B(11.0, 8.6, 6.4, 14.0, 9.2, 9.8, '#r'),
            B(0.6, -16.0, 10.0, 7.0, -13.0, 12.6, '#c')]
    return G.model(_watch_tex(G), els, particle=G.NS + 'dgn2_mail')


def dgn2_frozen_sit(G):
    """A watchman who sat down against the wall (z = 0) to rest his eyes: knees drawn up, head sunk on his arms,
    the cloak pulled round, snow in his lap and on his shoulders, his spear across his feet."""
    els = [B(4.2, 0.0, 1.0, 11.8, 3.0, 6.4, '#k'),                                     # the seat of the cloak
           B(4.6, 3.0, 1.0, 11.4, 11.6, 5.4, '#t'),                                    # the back, upright
           B(4.0, 2.0, 0.4, 12.0, 12.4, 1.4, '#k')]
    els += [B(4.8, 0.0, 6.4, 7.4, 8.4, 9.4, '#m', r=R(-22.5, 'x', 6.0, 0.0, 6.4)),      # the knees drawn up
            B(8.6, 0.0, 6.4, 11.2, 8.4, 9.4, '#m', r=R(-22.5, 'x', 10.0, 0.0, 6.4)),
            B(4.8, 0.0, 10.6, 7.4, 2.6, 14.4, '#l'), B(8.6, 0.0, 10.6, 11.2, 2.6, 14.4, '#l')]
    els += [B(3.2, 7.6, 3.6, 12.8, 10.0, 9.6, '#m')]                                   # the arms folded on the knees
    els += D().tilt(_helm(8.0, 9.6, 5.4), R(22.5, 'x', 8.0, 9.6, 4.0))
    els += [B(2.6, 10.4, 1.0, 5.4, 12.2, 5.6, '#i'), B(10.6, 10.4, 1.0, 13.4, 12.2, 5.6, '#i')]
    els += tiled([-7.0, 0.3, 13.6], [22.0, 1.1, 14.4], '#w') + [B(22.0, 0.1, 13.4, 26.0, 1.3, 14.6, '#x')]
    # the snow on him
    els += [B(2.4, 12.2, 0.6, 5.6, 13.2, 5.8, '#r'), B(10.4, 12.2, 0.6, 13.6, 13.2, 5.8, '#r'),
            B(3.6, 10.0, 4.4, 12.4, 10.9, 9.4, '#r'), B(4.6, 2.6, 9.6, 11.4, 4.0, 13.2, '#r'),
            B(1.0, 0.0, 0.0, 4.4, 4.6, 5.0, '#r'), B(11.6, 0.0, 0.0, 15.4, 3.4, 6.4, '#r'),
            B(0.4, 0.0, 4.0, 4.0, 2.0, 9.0, '#r')]
    els += icicle(4.0, 8.4, 7.6, 3.0, 1.0) + icicle(12.2, 8.0, 7.6, 2.2, 0.9)
    return G.model(_watch_tex(G), els, particle=G.NS + 'dgn2_cloak')


def dgn2_snowed_man(G):
    """The drift took him where he lay: a mound of snow, a shoulder, the helm, one arm reaching out of it."""
    rng = random.Random(9229)
    els = [B(0.0, 0.0, 0.0, 16.0, 2.4, 11.0, '#r'), B(1.6, 2.4, 0.6, 14.0, 4.6, 8.6, '#r'),
           B(3.6, 4.6, 1.4, 11.6, 6.2, 6.4, '#r')]
    els += G._lumps(rng, -3.0, 19.0, -2.0, 13.0, 0.0, 2.6, 7, ('#r',), size=(3.0, 5.0))
    els += [B(5.4, 1.0, 7.6, 11.8, 4.4, 12.4, '#t'),                                   # the shoulders, face down
            B(5.0, 3.6, 7.2, 12.2, 4.8, 12.0, '#k')]
    helm = _helm(8.4, 0.0, 0.0)
    for e in helm:                                                                    # the head lies forward: turn it
        f, t = e['from'], e['to']
        e['from'] = [f[0], round(f[2] + 0.4, 3), round(12.4 + f[1], 3)]
        e['to'] = [t[0], round(t[2] + 0.4, 3), round(12.4 + t[1], 3)]
        e.pop('rotation', None)
    els += [e for e in helm if e['to'][1] > 0.0][:1] + [B(5.6, 0.0, 15.4, 11.2, 0.8, 16.2, '#i'),
                                                        B(6.1, 0.0, 16.2, 10.7, 3.4, 18.0, '#i')]
    els += [B(11.8, 0.6, 10.0, 14.2, 2.8, 20.0, '#m', r=R(-22.5, 'y', 12.0, 0.0, 10.0)),            # the arm
            B(11.9, 0.4, 20.0, 14.1, 2.2, 23.0, '#s', r=R(-22.5, 'y', 12.0, 0.0, 10.0))]
    els += [B(3.0, 4.4, 8.0, 9.0, 5.4, 11.0, '#r'), B(11.0, 2.8, 12.0, 14.0, 3.4, 17.0, '#r',
                                                       r=R(-22.5, 'y', 12.0, 0.0, 10.0))]
    return G.model(_watch_tex(G), els, particle=G.NS + 'dgn2_rime')


# --------------------------------------------------------------------------------------------------------- ice
def dgn2_icicles(G):
    """A fringe of icicles one block wide, hanging from y = 16: a crust along the edge, seven teeth."""
    els = [B(0.0, 14.8, 4.6, 16.0, 16.0, 11.0, '#c')]
    for (x, z, w, drop) in ((1.6, 7.0, 2.4, 10.0), (4.4, 9.0, 1.7, 5.6), (7.2, 6.6, 2.8, 14.0), (10.4, 8.8, 1.9, 7.6),
                            (13.4, 7.2, 2.2, 11.0), (3.0, 5.6, 1.3, 3.8), (11.8, 5.8, 1.3, 4.6)):
        els += icicle(x, z, 15.0, drop, w)
    return G.model({'c': ICE, 'b': BLUEICE}, els, particle=ICE)


def dgn2_icicles_wide(G):
    """The same fringe three blocks wide (x -16..32, from y = 16): under a lintel or along an arch; scale 5/3
    spans a door mouth."""
    rng = random.Random(9231)
    els = tiled([-16.0, 14.6, 5.0], [32.0, 16.0, 11.0], '#c')
    x = -14.6
    while x < 31.0:
        w = rng.uniform(1.4, 2.9)
        drop = rng.choice((3.6, 5.0, 6.4, 8.0, 10.0, 13.0, 15.0)) * (0.55 if abs(x - 8.0) < 9.0 else 1.0)
        els += icicle(round(x, 2), round(rng.uniform(6.4, 9.4), 2), 14.8, round(drop, 2), round(w, 2))
        x += w + rng.uniform(0.8, 2.2)
    return G.model({'c': ICE, 'b': BLUEICE}, els, particle=ICE)


def dgn2_icicle_big(G):
    """One great icicle and its brood, hanging from y = 32: two blocks of ice coming to a point."""
    els = oct(B(3.4, 24.0, 3.4, 12.6, 32.0, 12.6, '#c'))
    els += oct(B(4.8, 14.0, 4.8, 11.2, 24.0, 11.2, '#c'))
    els += [B(6.0, 4.0, 6.0, 10.0, 14.0, 10.0, '#c'), B(7.0, -5.0, 7.0, 9.0, 4.0, 9.0, '#b'),
            B(7.6, -10.0, 7.6, 8.4, -5.0, 8.4, '#b')]
    els += icicle(2.4, 5.0, 32.0, 13.0, 2.6) + icicle(13.0, 11.6, 32.0, 17.0, 3.0) + icicle(12.4, 3.4, 32.0, 8.0, 2.0) \
        + icicle(3.6, 12.6, 30.0, 9.0, 2.0)
    return G.model({'c': ICE, 'b': BLUEICE}, els, particle=ICE)


def dgn2_ice_spikes(G):
    """Ice grown up from the floor where the drip fell: five spikes, the tallest a block and a half."""
    els = oct(B(2.0, 0.0, 2.0, 14.0, 1.6, 14.0, '#c'))
    for (x, z, h, w, ax, ang) in ((8.4, 8.0, 24.0, 4.4, 'x', 0), (4.4, 10.4, 13.0, 3.2, 'z', 22.5),
                                  (12.0, 5.4, 16.0, 3.4, 'z', -22.5), (11.4, 11.8, 9.0, 2.6, 'x', -22.5),
                                  (5.0, 4.6, 7.0, 2.4, 'x', 22.5)):
        e = [B(x - w / 2, 0.0, z - w / 2, x + w / 2, h * 0.45, z + w / 2, '#c'),
             B(x - w / 3, h * 0.45, z - w / 3, x + w / 3, h * 0.78, z + w / 3, '#c'),
             B(x - w / 6, h * 0.78, z - w / 6, x + w / 6, h, z + w / 6, '#b')]
        if ang:
            e = D().tilt(e, R(ang, ax, x, 0.0, z))
        els += e
    return G.model({'c': ICE, 'b': BLUEICE}, els, particle=ICE)


# ------------------------------------------------------------------------------------------------ the barracks
def _bunk(G, snowed):
    """A soldier's double bunk, two blocks long (x -8..24): spruce posts, two pallets, a ladder at the foot."""
    W_, P = '#w', '#p'
    els = []
    for x in (-7.6, 22.0):
        for z in (1.4, 12.6):
            els += tiled([x, 0.0, z], [x + 1.6, 27.0, z + 1.6], W_)
    for y in (4.6, 17.6):
        els += tiled([-7.6, y, 1.6], [23.6, y + 1.4, 3.0], W_) + tiled([-7.6, y, 12.6], [23.6, y + 1.4, 14.0], W_)
        els += tiled([-6.0, y + 0.2, 3.0], [22.0, y + 1.0, 12.6], P)
        els += tiled([-5.6, y + 1.0, 3.2], [21.6, y + 2.8, 12.4], '#s')                 # the pallet
    els += [B(-7.4, 22.0, 3.0, -6.4, 23.2, 12.6, W_), B(22.4, 22.0, 3.0, 23.4, 23.2, 12.6, W_),
            B(-7.4, 10.0, 3.0, -6.4, 11.2, 12.6, W_)]
    for y in (8.0, 12.4, 21.6):                                                        # the ladder's rungs
        els.append(B(22.2, y, 4.4, 23.4, y + 0.9, 11.2, W_))
    if not snowed:
        els += tiled([-1.0, 7.4, 3.0], [21.8, 8.3, 12.6], '#b')                         # blankets, folded back
        els += [B(-5.4, 7.4, 4.2, -1.2, 9.0, 11.4, '#r')]                               # a bolster, white with frost
        els += tiled([-5.8, 20.4, 3.0], [14.0, 21.3, 12.6], '#b')
        els += [B(14.0, 20.4, 3.0, 19.0, 22.4, 12.6, '#b'), B(17.0, 20.4, 4.0, 21.4, 21.6, 11.6, '#r')]
        els += [B(-8.8, 22.6, 5.6, -7.6, 26.2, 9.4, '#i'), B(-9.4, 22.2, 5.0, -7.6, 23.0, 10.0, '#i')]   # a helm
        els += [B(2.0, 0.0, 4.0, 5.0, 3.6, 7.0, '#l'), B(6.0, 0.0, 4.4, 9.0, 3.2, 7.4, '#l')]          # boots under it
        for (x, drop) in ((-2.0, 3.0), (9.0, 4.4), (18.0, 2.4)):
            els += icicle(x, 13.4, 17.6, drop, 1.1)
    else:
        rng = random.Random(9234)
        els += tiled([-6.0, 0.0, 2.0], [22.0, 4.6, 14.0], '#r')                        # the drift under and through it
        els += [B(-5.8, 7.4, 3.0, 12.0, 10.6, 12.6, '#r'), B(-5.8, 10.6, 3.6, 4.0, 13.0, 11.0, '#r'),
                B(12.0, 7.4, 3.0, 21.8, 8.6, 12.6, '#b')]
        els += tiled([-5.8, 20.4, 3.0], [21.8, 22.0, 12.6], '#r')
        els += [B(-5.0, 22.0, 4.0, 10.0, 23.6, 11.6, '#r'), B(-8.0, 27.0, 1.0, -5.6, 28.2, 3.4, '#r'),
                B(21.6, 27.0, 12.2, 24.0, 28.0, 14.6, '#r')]
        els += G._lumps(rng, -8.0, 24.0, 12.0, 22.0, 0.0, 4.4, 8, ('#r',), size=(3.4, 5.6))
        els += [B(-10.0, 0.0, 1.0, -6.0, 9.0, 14.6, '#r'), B(-11.6, 0.0, 3.0, -8.0, 5.0, 12.0, '#r')]
        for (x, drop) in ((-3.0, 5.4), (4.0, 3.0), (10.4, 6.6), (16.0, 4.0), (21.0, 2.6)):
            els += icicle(x, 13.4, 17.6, drop, 1.3)
    return G.model({'w': G.NS + 'dgn2_frostwood', 'p': PLANK, 's': D().CLOTH, 'b': G.NS + 'dgn2_blanket',
                    'r': G.NS + 'dgn2_rime', 'i': G.NS + 'dgn2_paleiron', 'l': LEATHER, 'c': ICE, 'e': BLUEICE},
                   _retex(els), particle=G.NS + 'dgn2_frostwood')


def _retex(els):
    """icicle() paints with #c and #b; in the bunk #b is the blanket: its points take #e."""
    for e in els:
        f, t = e['from'], e['to']
        if t[0] - f[0] < 0.9 and t[2] - f[2] < 0.9 and t[1] - f[1] > 0.5:
            for face in e['faces'].values():
                if face['texture'] == '#b':
                    face['texture'] = '#e'
    return els


def dgn2_bunk(G):
    """A double bunk as it was left at the alarm: blankets thrown back, a helm on the post, boots under it."""
    return _bunk(G, False)


def dgn2_bunk_snowed(G):
    """The same bunk where the drift came through the wall: snow in both beds and heaped against the foot."""
    return _bunk(G, True)


def dgn2_locker(G):
    """A soldier's footlocker: spruce under iron straps, the lid frozen ajar, snow on it."""
    els = [B(2.0, 0.0, 3.6, 14.0, 6.0, 11.6, '#w'), B(1.6, 0.0, 3.2, 3.2, 6.4, 12.0, '#i'),
           B(12.8, 0.0, 3.2, 14.4, 6.4, 12.0, '#i'), B(7.2, 2.4, 11.6, 8.8, 5.0, 12.2, '#i')]
    els += D().tilt([B(1.8, 6.0, 3.4, 14.2, 7.8, 11.8, '#w'), B(1.6, 5.8, 3.2, 3.2, 8.0, 12.0, '#i'),
                     B(12.8, 5.8, 3.2, 14.4, 8.0, 12.0, '#i'), B(3.4, 7.8, 4.0, 12.4, 8.8, 10.8, '#r')],
                    R(-22.5, 'x', 8.0, 6.0, 3.4))
    els += [B(0.6, 0.0, 9.6, 5.0, 1.6, 13.6, '#r'), B(11.0, 0.0, 10.6, 15.6, 1.2, 14.0, '#r')]
    return G.model({'w': G.NS + 'dgn2_frostwood', 'i': G.NS + 'dgn2_paleiron', 'r': G.NS + 'dgn2_rime'}, els,
                   particle=G.NS + 'dgn2_frostwood')


def dgn2_table(G):
    """The mess table, two blocks long: bowls frozen full, a jug split by its own ice, rime over one end and
    icicles off the edge."""
    W_ = '#w'
    els = tiled([-7.0, 9.6, 2.4], [23.0, 11.0, 13.6], W_)
    for x in (-4.0, 18.0):
        els += [B(x, 0.0, 3.4, x + 2.0, 9.6, 5.0, W_, r=R(22.5, 'x', x + 1.0, 9.6, 4.2)),
                B(x, 0.0, 11.0, x + 2.0, 9.6, 12.6, W_, r=R(-22.5, 'x', x + 1.0, 9.6, 11.8)),
                B(x - 0.2, 8.4, 2.8, x + 2.2, 9.6, 13.2, W_)]
    els += tiled([-3.0, 4.0, 7.4], [19.0, 5.2, 8.6], W_)
    for (x, z) in ((-3.0, 5.0), (4.0, 10.4), (11.0, 5.4)):
        els += oct(B(x, 11.0, z - 1.6, x + 3.2, 12.2, z + 1.6, '#i'))
        els.append(B(x + 0.5, 12.2, z - 1.1, x + 2.7, 12.7, z + 1.1, '#c'))
    els += oct(B(15.0, 11.0, 8.4, 18.0, 15.4, 11.4, '#i'))                              # the jug
    els += [B(15.6, 15.4, 9.0, 17.4, 17.4, 10.8, '#c'), B(18.0, 12.4, 9.4, 19.2, 14.6, 10.4, '#i')]
    els += tiled([-7.0, 11.0, 2.4], [1.0, 11.8, 13.6], '#r') + [B(-6.0, 11.8, 4.0, -1.0, 12.8, 9.0, '#r')]
    for (x, drop) in ((-5.6, 5.0), (-2.6, 7.6), (0.4, 3.4), (8.0, 2.6), (20.6, 4.4)):
        els += icicle(x, 13.0, 9.6, drop, 1.2)
    return G.model({'w': G.NS + 'dgn2_frostwood', 'i': G.NS + 'dgn2_paleiron', 'r': G.NS + 'dgn2_rime', 'c': ICE,
                    'b': BLUEICE}, els, particle=G.NS + 'dgn2_frostwood')


def dgn2_bench(G):
    """A bench two blocks long, white with frost."""
    W_ = '#w'
    els = tiled([-7.0, 6.4, 4.6], [23.0, 7.8, 11.4], W_)
    for x in (-4.6, 19.0):
        els += [B(x, 0.0, 5.2, x + 1.6, 6.4, 10.8, W_)]
    els += tiled([-3.0, 2.6, 7.4], [19.0, 3.8, 8.6], W_)
    els += [B(6.0, 7.8, 5.0, 17.0, 8.4, 11.0, '#r')] + icicle(-5.0, 11.0, 6.4, 3.6, 1.1) \
        + icicle(14.0, 5.0, 6.4, 2.6, 1.0)
    return G.model({'w': G.NS + 'dgn2_frostwood', 'r': G.NS + 'dgn2_rime', 'c': ICE, 'b': BLUEICE}, els,
                   particle=G.NS + 'dgn2_frostwood')


# -------------------------------------------------------------------------------------------------------- arms
def _spear(x, z, y0, y1, r=None, bill=False):
    els = tiled([x - 0.45, y0, z - 0.45], [x + 0.45, y1 - 4.0, z + 0.45], '#w')
    els += [B(x - 0.8, y1 - 4.0, z - 0.3, x + 0.8, y1 - 2.8, z + 0.3, '#x'),
            B(x - 0.5, y1 - 2.8, z - 0.25, x + 0.5, y1, z + 0.25, '#x')]
    if bill:
        els += [B(x + 0.5, y1 - 7.6, z - 0.25, x + 2.9, y1 - 3.6, z + 0.25, '#x'),
                B(x - 1.7, y1 - 6.0, z - 0.25, x - 0.5, y1 - 4.8, z + 0.25, '#x')]
    if r:
        D().tilt(els, r)
    return els


def dgn2_rack_arms(G):
    """The barracks' rack on the wall (z = 0), two blocks wide: spears and bills still in their rests, two
    swords on their pegs, frost on every edge. Nobody got as far as the rack."""
    W_ = '#w'
    els = tiled([-7.0, 4.0, 0.0], [23.0, 5.8, 1.6], W_) + tiled([-7.0, 19.0, 0.0], [23.0, 20.8, 1.6], W_)
    els += [B(-7.6, 0.0, 0.0, -6.0, 23.0, 2.0, W_), B(22.0, 0.0, 0.0, 23.6, 23.0, 2.0, W_)]
    for i, x in enumerate((-4.0, -0.4, 3.2, 6.8)):
        els += _spear(x, 2.2, 0.0, (31.0, 29.0, 31.6, 28.0)[i], bill=i in (1, 3))
        els.append(B(x - 1.0, 19.4, 1.6, x + 1.0, 20.4, 3.0, '#i'))
    for x in (12.0, 17.0):                                                             # swords, point down
        els += [B(x - 0.6, 4.0, 1.7, x + 0.6, 15.6, 2.3, '#x'), B(x - 2.0, 15.6, 1.5, x + 2.0, 16.6, 2.5, '#i'),
                B(x - 0.5, 16.6, 1.6, x + 0.5, 19.6, 2.4, '#l'), B(x - 0.8, 19.6, 1.5, x + 0.8, 20.6, 2.5, '#i')]
    els += tiled([-7.0, 20.8, 0.0], [23.0, 21.6, 2.0], '#r')
    for (x, drop) in ((-6.0, 3.6), (1.4, 5.4), (9.6, 2.6), (14.4, 4.6), (20.6, 6.6)):
        els += icicle(x, 1.0, 19.0, drop, 1.2)
    els += [B(-7.0, 0.0, 1.6, -1.0, 2.2, 5.6, '#r'), B(18.0, 0.0, 1.6, 23.6, 1.4, 4.6, '#r')]
    return G.model({'w': G.NS + 'dgn2_frostwood', 'i': G.NS + 'dgn2_paleiron', 'x': STEEL, 'l': LEATHER,
                    'r': G.NS + 'dgn2_rime', 'c': ICE, 'b': BLUEICE}, els, particle=G.NS + 'dgn2_frostwood')


def dgn2_spear_stand(G):
    """A stand of spears in the middle of a floor: an eight-sided foot, a ring at hip height, five shafts
    leaning in it, their heads furred white."""
    els = oct(B(2.6, 0.0, 2.6, 13.4, 1.6, 13.4, '#w'))
    for (x, z) in ((3.4, 3.4), (11.4, 3.4), (3.4, 11.4), (11.4, 11.4)):
        els.append(B(x, 1.6, z, x + 1.2, 14.0, z + 1.2, '#w'))
    for (x0, z0, x1, z1) in ((3.0, 3.0, 13.0, 4.6), (3.0, 11.4, 13.0, 13.0), (3.0, 3.0, 4.6, 13.0),
                             (11.4, 3.0, 13.0, 13.0)):
        els.append(B(x0, 14.0, z0, x1, 15.4, z1, '#w'))
    for (x, z, top, ax, ang, bill) in ((8.0, 8.0, 32.0, 'x', 0, False), (6.0, 9.8, 30.0, 'z', 22.5, True),
                                       (10.2, 6.4, 31.0, 'z', -22.5, False), (9.6, 10.4, 29.0, 'x', -22.5, False),
                                       (6.2, 6.0, 28.0, 'x', 22.5, True)):
        els += _spear(x, z, 1.6, top if not ang else top - 4.0, r=R(ang, ax, x, 1.6, z) if ang else None, bill=bill)
    els += [B(3.0, 15.4, 3.0, 13.0, 16.0, 4.6, '#r'), B(3.0, 15.4, 11.4, 13.0, 16.0, 13.0, '#r'),
            B(0.6, 0.0, 9.0, 5.0, 2.4, 14.6, '#r')]
    els += icicle(4.0, 13.4, 14.0, 4.0, 1.1) + icicle(12.4, 4.0, 14.0, 3.0, 1.0)
    return G.model({'w': G.NS + 'dgn2_frostwood', 'x': STEEL, 'r': G.NS + 'dgn2_rime', 'c': ICE, 'b': BLUEICE},
                   els, particle=G.NS + 'dgn2_frostwood')


def _shield(x, y, z=0.6):
    """A kite shield flat on the wall, its top edge at y: 7 wide, 11 high, the anchor on it."""
    return [face_box([x - 3.5, y - 6.0, z], [x + 3.5, y, z + 1.0], '#x', {'south': ('#e', [1, 0, 15, 10])}),
            face_box([x - 2.5, y - 9.0, z], [x + 2.5, y - 6.0, z + 1.0], '#x', {'south': ('#e', [3, 10, 13, 14])}),
            face_box([x - 1.2, y - 11.0, z], [x + 1.2, y - 9.0, z + 1.0], '#x', {'south': ('#e', [6, 14, 10, 16])})]


def dgn2_shields(G):
    """Three of the watch's shields hung on the wall (z = 0) over two crossed spears: the white anchor on blue."""
    els = _spear(8.0, 0.4, -4.0, 22.0, r=R(45, 'z', 8.0, 8.0, 0.4)) + _spear(8.0, 0.4, -4.0, 22.0,
                                                                             r=R(-45, 'z', 8.0, 8.0, 0.4))
    els += _shield(-1.0, 14.0) + _shield(8.0, 16.0, 1.0) + _shield(17.0, 14.0)
    els += [B(-4.5, 14.0, 0.4, 2.5, 14.7, 2.0, '#r'), B(4.5, 16.0, 0.8, 11.5, 16.7, 2.4, '#r'),
            B(13.5, 14.0, 0.4, 20.5, 14.7, 2.0, '#r')]
    els += icicle(-1.0, 1.1, 3.0, 3.4, 1.0) + icicle(8.0, 1.5, 5.0, 4.6, 1.2) + icicle(17.0, 1.1, 3.0, 2.6, 1.0)
    return G.model({'w': G.NS + 'dgn2_frostwood', 'x': STEEL, 'e': G.NS + 'dgn2_emblem', 'r': G.NS + 'dgn2_rime',
                    'c': ICE, 'b': BLUEICE}, els, particle=G.NS + 'dgn2_emblem')


def dgn2_banner(G):
    """The garrison's banner on its rod on the wall (z = 0), frozen stiff in the fold the last wind gave it: the
    white anchor on blue, ice along its hem. One block wide, from y = 30 down to -13."""
    I = '#i'
    els = [B(-1.6, 27.6, 0.4, 17.6, 29.0, 1.8, I), B(-2.4, 27.2, 0.2, -1.6, 29.4, 2.0, I),
           B(17.6, 27.2, 0.2, 18.4, 29.4, 2.0, I), B(1.0, 27.0, 0.0, 2.6, 30.0, 0.5, I),
           B(13.4, 27.0, 0.0, 15.0, 30.0, 0.5, I)]
    els += [face_box([0.0, 12.0, 0.8], [16.0, 28.0, 1.3], '#k', {'south': ('#t', [0, 0, 16, 16])}),
            face_box([0.0, -2.0, 0.8], [16.0, 12.0, 1.3], '#k', None, rot=R(-22.5, 'x', 8.0, 12.0, 1.0)),
            B(0.0, -4.0, 5.6, 16.0, -1.0, 6.6, '#k')]
    for (x, drop) in ((1.4, 5.0), (4.6, 8.4), (8.0, 4.0), (11.2, 9.6), (14.4, 6.0)):
        els += icicle(x, 6.1, -4.0, drop, 1.5)
    els += [B(-1.6, 29.0, 0.4, 17.6, 29.8, 2.2, '#r')]
    return G.model({'i': G.NS + 'dgn2_paleiron', 'k': G.NS + 'dgn2_cloak', 't': G.NS + 'dgn2_tabard',
                    'r': G.NS + 'dgn2_rime', 'c': ICE, 'b': BLUEICE}, els, particle=G.NS + 'dgn2_cloak')


# ---------------------------------------------------------------------------------------------- the keep's gear
def dgn2_winch(G):
    """The gate's windlass: two cheeks of spruce, a drum with the chain still wound on it, handspikes in the
    drum, all of it one lump of ice on the side the weather came from."""
    W_, I = '#w', '#i'
    els = []
    for x in (-3.0, 16.4):
        els += [B(x, 0.0, 2.0, x + 2.6, 2.4, 14.0, W_), B(x, 2.4, 6.0, x + 2.6, 14.0, 10.0, W_),
                B(x, 2.4, 2.6, x + 2.6, 12.0, 4.6, W_, r=R(22.5, 'x', x, 2.4, 3.6)),
                B(x, 2.4, 11.4, x + 2.6, 12.0, 13.4, W_, r=R(-22.5, 'x', x, 2.4, 12.4))]
    drum = tiled([-0.4, 7.6, 5.4], [16.4, 12.8, 10.6], W_)
    els += drum + [dict(e, rotation={'angle': 45, 'axis': 'x', 'origin': [8.0, 10.2, 8.0]},
                        faces={k: dict(v) for k, v in e['faces'].items()}) for e in drum]
    els += oct(B(3.0, 6.8, 4.6, 13.0, 13.6, 11.4, I), axis='x')[:1]                       # the chain on the drum
    els += [B(3.0, 6.4, 4.4, 5.0, 14.0, 11.6, I), B(7.0, 6.4, 4.4, 9.0, 14.0, 11.6, I),
            B(11.0, 6.4, 4.4, 13.0, 14.0, 11.6, I)]
    els += D().links(8.0, 8.0, 14.0, 30.0, I, k=1.3)                                    # and going up to the gate
    els += [B(-6.0, 9.6, 7.4, -3.0, 10.8, 8.6, I), B(19.0, 9.6, 7.4, 22.0, 10.8, 8.6, I),
            B(-6.6, 3.0, 7.3, -5.4, 17.0, 8.7, W_), B(20.6, 6.0, 7.3, 21.8, 10.4, 15.0, W_)]
    els += [B(12.0, 0.0, 1.0, 20.6, 5.0, 6.0, '#c'), B(13.0, 5.0, 2.0, 19.6, 9.0, 5.6, '#c'),
            B(14.0, 12.8, 5.0, 19.2, 14.6, 10.8, '#r'), B(-3.2, 14.0, 5.8, -0.2, 14.8, 10.2, '#r')]
    els += icicle(4.0, 8.0, 7.0, 4.0, 1.3) + icicle(10.0, 9.4, 7.0, 5.6, 1.4) + icicle(14.6, 7.0, 7.0, 3.0, 1.1)
    return G.model({'w': G.NS + 'dgn2_frostwood', 'i': G.NS + 'dgn2_paleiron', 'r': G.NS + 'dgn2_rime', 'c': ICE,
                    'b': BLUEICE}, els, particle=G.NS + 'dgn2_frostwood')


def dgn2_crates_frost(G):
    """The garrison's stores: two crates and a cask stacked in a corner, snow on every top, the cask split by
    the ice in it."""
    d = D()
    els = d.crate(0.0, 0.0, 1.0, 9.0, 8.0, 9.0, plank='#p', frame='#w')
    els += d.crate(1.4, 8.2, 2.0, 7.0, 6.4, 7.0, plank='#p', frame='#w', r=R(22.5, 'y', 5.0, 8.2, 5.5))
    els += d.cask(12.0, 5.6, 3.4, 0.0, 9.0, stave='#p', hoop='#i')
    els += [B(10.6, 9.0, 4.2, 13.4, 11.0, 7.0, '#c'), B(14.6, 1.0, 5.0, 16.0, 7.0, 6.4, '#c')]
    els += [B(0.2, 8.2, 1.2, 8.8, 8.9, 2.4, '#r'), B(2.0, 14.6, 2.6, 8.0, 15.6, 8.4, '#r',
                                                      r=R(22.5, 'y', 5.0, 8.2, 5.5)),
            B(9.0, 0.0, 9.0, 15.0, 2.0, 14.0, '#r'), B(0.0, 0.0, 10.0, 6.0, 1.2, 13.0, '#r')]
    els += icicle(9.0, 2.0, 8.0, 3.6, 1.0) + icicle(0.6, 9.6, 8.0, 2.6, 0.9)
    return G.model({'p': PLANK, 'w': G.NS + 'dgn2_frostwood', 'i': G.NS + 'dgn2_paleiron', 'r': G.NS + 'dgn2_rime',
                    'c': ICE, 'b': BLUEICE}, els, particle=PLANK)


# ------------------------------------------------------------------------------------------- the rest of the watch
def _body(lean=None):
    """Legs, skirt, tabard, cloak and pauldrons of a standing watchman (foot at y = -16), the trunk leaning
    forward by `lean` when given."""
    legs = [B(5.0, -16.0, 6.6, 7.6, -4.6, 9.6, '#m'), B(8.4, -16.0, 6.6, 11.0, -4.6, 9.6, '#m'),
            B(4.4, -7.4, 6.0, 11.6, -4.0, 10.2, '#m'), B(4.3, -4.8, 5.9, 11.7, -3.4, 10.3, '#l')]
    trunk = [B(4.6, -4.0, 6.2, 11.4, 7.6, 10.0, '#t'), B(4.2, -8.0, 5.6, 11.8, 7.8, 6.3, '#k'),
             B(2.0, 6.2, 6.2, 5.0, 8.6, 10.0, '#i'), B(11.0, 6.2, 6.2, 14.0, 8.6, 10.0, '#i'),
             B(2.0, 8.6, 6.4, 5.0, 9.2, 9.8, '#r'), B(11.0, 8.6, 6.4, 14.0, 9.2, 9.8, '#r')] + _helm(8.0, 7.8, 8.0)
    if lean:
        for e in trunk:
            e.pop('rotation', None)
        trunk = D().tilt(trunk, lean)
    return legs + trunk


def dgn2_frozen_push(G):
    """A man of the watch frozen at his work: leaning into it, both arms out before him (towards +z) at the
    height of a capstan bar, a wheel, a grindstone. Foot at y = -16."""
    els = oct(B(2.6, -16.0, 2.6, 13.4, -13.4, 13.4, '#c'))
    els += _body(R(22.5, 'x', 8.0, -4.6, 8.0))
    els += [B(2.4, 2.4, 11.0, 4.6, 4.8, 20.0, '#m'), B(11.4, 2.4, 11.0, 13.6, 4.8, 20.0, '#m'),
            B(2.3, 2.2, 20.0, 4.7, 5.0, 22.4, '#l'), B(11.3, 2.2, 20.0, 13.7, 5.0, 22.4, '#l'),
            B(2.4, 4.8, 12.0, 4.6, 5.4, 19.0, '#r'), B(11.4, 4.8, 12.0, 13.6, 5.4, 19.0, '#r')]
    els += icicle(3.5, 15.0, 2.4, 4.0, 1.1) + icicle(12.5, 18.0, 2.4, 3.0, 1.0) + icicle(8.0, 13.6, 9.0, 3.0, 1.0)
    els += [B(4.0, -13.4, 4.4, 12.0, -11.0, 12.0, '#c')]
    return G.model(_watch_tex(G), els, particle=G.NS + 'dgn2_mail')


def _chair():
    return [B(3.4, 0.0, 2.2, 12.6, 25.0, 3.6, '#w'), B(3.4, 6.2, 2.2, 12.6, 7.4, 11.4, '#w'),
            B(3.4, 0.0, 9.8, 5.0, 6.2, 11.4, '#w'), B(11.0, 0.0, 9.8, 12.6, 6.2, 11.4, '#w'),
            B(2.6, 7.4, 2.4, 4.0, 13.0, 11.0, '#w'), B(12.0, 7.4, 2.4, 13.4, 13.0, 11.0, '#w'),
            B(3.0, 25.0, 2.0, 13.0, 26.2, 3.8, '#i')]


def dgn2_chair(G):
    """An officer's chair, high-backed, empty: snow on the seat, rime down the back."""
    els = _chair() + [B(4.0, 7.4, 3.6, 12.0, 8.6, 10.6, '#r'), B(3.4, 20.0, 3.6, 12.6, 25.0, 4.0, '#r')]
    els += icicle(3.3, 6.0, 13.0, 3.0, 1.0) + icicle(12.7, 9.0, 13.0, 2.4, 0.9)
    return G.model(_watch_tex(G), els, particle=G.NS + 'dgn2_frostwood')


def dgn2_frozen_officer(G):
    """An officer of the last council in his chair (the table is before him, towards +z): upright, bare hands
    flat on the board, the cloak over one shoulder, frost in his beard. He has not been dismissed."""
    els = _chair()
    els += [B(4.8, 7.4, 5.0, 7.4, 10.0, 13.4, '#m'), B(8.6, 7.4, 5.0, 11.2, 10.0, 13.4, '#m'),      # thighs
            B(4.8, 0.0, 11.0, 7.4, 7.4, 13.6, '#m'), B(8.6, 0.0, 11.0, 11.2, 7.4, 13.6, '#m'),      # shins
            B(4.7, 0.0, 11.0, 7.5, 2.4, 15.4, '#l'), B(8.5, 0.0, 11.0, 11.3, 2.4, 15.4, '#l')]
    els += [B(4.6, 10.0, 3.8, 11.4, 20.6, 7.8, '#t'), B(4.2, 9.0, 3.6, 8.4, 21.0, 4.4, '#k'),
            B(2.2, 18.6, 3.8, 5.0, 21.2, 8.0, '#i'), B(11.0, 18.6, 3.8, 13.8, 21.2, 8.0, '#i'),
            B(2.4, 13.0, 4.4, 4.6, 18.6, 7.2, '#m'), B(11.4, 13.0, 4.4, 13.6, 18.6, 7.2, '#m'),
            B(2.4, 12.6, 7.2, 4.6, 14.8, 15.6, '#m'), B(11.4, 12.6, 7.2, 13.6, 14.8, 15.6, '#m'),
            B(2.5, 12.4, 15.6, 4.5, 13.6, 18.4, '#s'), B(11.5, 12.4, 15.6, 13.5, 13.6, 18.4, '#s')]
    els += _helm(8.0, 20.8, 5.8)
    els += [B(6.6, 20.6, 7.8, 9.4, 22.0, 8.6, '#r'),                                    # the frost in his beard
            B(2.2, 21.2, 4.0, 5.0, 22.0, 7.8, '#r'), B(11.0, 21.2, 4.0, 13.8, 22.0, 7.8, '#r'),
            B(4.8, 10.0, 7.8, 11.2, 10.8, 13.0, '#r')]
    els += icicle(3.5, 11.0, 12.6, 3.0, 1.0) + icicle(12.5, 13.0, 12.6, 2.4, 0.9)
    return G.model(_watch_tex(G), els, particle=G.NS + 'dgn2_tabard')


def dgn2_frozen_horn(G):
    """The signaller, the horn at his lips: he was still sounding the alarm. Foot at y = -16."""
    els = oct(B(2.6, -16.0, 2.6, 13.4, -13.4, 13.4, '#c')) + _body()
    els += [B(2.4, -2.6, 6.8, 4.6, 7.4, 9.4, '#m'),                                    # the left arm, hanging
            B(11.4, 3.6, 6.8, 13.6, 7.4, 9.4, '#m'),                                   # the right, raised to the horn
            B(9.6, 6.4, 9.0, 13.4, 8.8, 12.6, '#m'), B(9.4, 7.0, 12.0, 11.6, 9.4, 14.0, '#l')]
    els += [B(7.2, 9.4, 10.4, 8.8, 11.0, 13.4, '#i'), B(6.8, 9.6, 13.4, 9.2, 12.0, 16.6, '#i'),
            B(6.2, 10.2, 16.6, 9.8, 13.8, 19.6, '#i'), B(5.8, 10.0, 19.6, 10.2, 14.4, 20.4, '#r')]
    els += icicle(8.0, 18.0, 10.2, 3.4, 1.0) + icicle(3.4, 8.0, -2.6, 3.6, 1.2) + icicle(12.4, 11.0, 6.4, 2.6, 0.9)
    return G.model(_watch_tex(G), els, particle=G.NS + 'dgn2_mail')


# ------------------------------------------------------------------------------------------- the inner keep
def _gear_tex(G):
    return {'w': G.NS + 'dgn2_frostwood', 'i': G.NS + 'dgn2_paleiron', 'r': G.NS + 'dgn2_rime', 'c': ICE,
            'b': BLUEICE, 's': STONE, 'x': STEEL, 'd': G.NS + 'dgn2_dark'}


def dgn2_grindstone(G):
    """The armourer's wheel in its trestle: the stone, the crank, the trough under it frozen solid."""
    els = []
    for x in (1.6, 12.8):
        els += [B(x, 0.0, 2.6, x + 1.6, 10.0, 4.2, '#w', r=R(22.5, 'x', x + 0.8, 0.0, 3.4)),
                B(x, 0.0, 11.8, x + 1.6, 10.0, 13.4, '#w', r=R(-22.5, 'x', x + 0.8, 0.0, 12.6)),
                B(x - 0.2, 8.6, 5.4, x + 1.8, 10.2, 10.6, '#w')]
    els += [B(0.6, 9.6, 7.4, 16.6, 10.6, 8.6, '#i')]
    els += oct(B(6.2, 4.2, 2.2, 9.8, 16.0, 13.8, '#s'), 'x')
    els += [B(16.6, 9.4, 7.2, 17.6, 13.4, 8.8, '#i'), B(17.6, 12.2, 7.4, 20.6, 13.2, 8.6, '#w')]
    els += [B(3.8, 0.0, 4.0, 12.2, 3.2, 12.0, '#w'), B(4.8, 3.2, 5.0, 11.2, 4.0, 11.0, '#c'),
            B(6.4, 16.0, 5.4, 9.6, 16.8, 10.6, '#r')]
    els += icicle(8.0, 3.2, 4.4, 2.6, 1.0) + icicle(1.0, 8.0, 9.6, 4.0, 1.0) + icicle(19.0, 8.0, 12.2, 3.6, 1.0)
    return G.model(_gear_tex(G), els, particle=STONE)


def dgn2_armour_stand(G):
    """A stand in the armoury: a hauberk on its cross, the tabard over it, a kettle helm on the post, all white."""
    els = [B(7.2, 0.0, 7.2, 8.8, 21.0, 8.8, '#w'), B(2.0, 0.0, 7.2, 14.0, 1.4, 8.8, '#w'),
           B(7.2, 0.0, 2.0, 8.8, 1.4, 14.0, '#w'), B(1.4, 16.0, 7.2, 14.6, 17.6, 8.8, '#w')]
    els += [B(4.4, 6.0, 5.8, 11.6, 18.4, 10.2, '#m'), B(4.6, 8.0, 10.2, 11.4, 18.0, 10.6, '#t'),
            B(1.4, 11.6, 6.4, 4.4, 18.0, 9.6, '#m'), B(11.6, 11.6, 6.4, 14.6, 18.0, 9.6, '#m'),
            B(4.3, 10.4, 5.7, 11.7, 11.6, 10.7, '#l')]
    els += _helm(8.0, 19.4, 8.0)
    els += [B(1.4, 18.0, 6.4, 4.4, 18.8, 9.6, '#r'), B(11.6, 18.0, 6.4, 14.6, 18.8, 9.6, '#r')]
    els += icicle(2.6, 8.0, 11.6, 3.0, 1.0) + icicle(13.4, 8.0, 11.6, 2.2, 0.9) + icicle(6.0, 9.0, 6.0, 2.6, 0.9)
    return G.model(_watch_tex(G), els, particle=G.NS + 'dgn2_mail')


def dgn2_cask(G):
    """A cask of the cold store burst by its own ice: staves sprung, the ice standing out of the split."""
    els = oct(B(2.2, 0.0, 2.2, 13.8, 18.0, 13.8, '#w'))
    for y in (2.6, 8.2, 14.0):
        els += oct(B(1.8, y, 1.8, 14.2, y + 1.4, 14.2, '#i'))
    els += oct(B(3.0, 18.0, 3.0, 13.0, 19.2, 13.0, '#r'))
    els += [B(11.0, 4.0, 5.0, 17.0, 14.0, 11.0, '#c'), B(13.0, 0.0, 4.0, 19.0, 5.0, 12.0, '#c'),
            B(15.0, 6.0, 6.4, 18.6, 11.0, 9.6, '#b'),
            B(12.6, 6.0, 2.4, 14.0, 17.0, 4.4, '#w', r=R(22.5, 'z', 13.0, 6.0, 3.4)),
            B(12.6, 6.0, 11.6, 14.0, 17.0, 13.6, '#w', r=R(22.5, 'z', 13.0, 6.0, 12.6))]
    els += icicle(16.0, 8.0, 4.0, 2.4, 1.0)
    return G.model(_gear_tex(G), els, particle=G.NS + 'dgn2_frostwood')


def dgn2_hooks(G):
    """The larder's rail (hangs from y = 16, three blocks along x): iron hooks, three sides of meat frozen to
    stone, ice off every one."""
    els = tiled([-14.0, 14.6, 7.4], [30.0, 16.0, 8.6], '#i')
    for i, x in enumerate((-9.0, 5.0, 19.0)):
        long = (15.0, 18.0, 13.0)[i]
        els += [B(x + 1.6, 11.0, 7.6, x + 2.4, 14.6, 8.4, '#i'),
                B(x, 11.0 - long, 5.8, x + 4.0, 11.0, 10.2, '#f'), B(x - 0.6, 9.0 - long * 0.5, 5.4, x + 4.6, 9.6, 10.6, '#f'),
                B(x + 0.4, 11.0, 6.2, x + 3.6, 11.8, 9.8, '#r'), B(x - 0.6, 9.6, 5.4, x + 1.4, 10.2, 10.6, '#r')]
        els += icicle(x + 2.0, 8.0, 11.0 - long, 3.6, 1.2)
    return G.model(dict(_gear_tex(G), f=MEAT), els, particle=G.NS + 'dgn2_paleiron')


def dgn2_well(G):
    """The keep's well head, overflowed and frozen in the act: a dome of ice in the ring, a tongue of it over the
    lip and across the floor (towards +z), the windlass frame white above."""
    els = oct(B(1.0, 0.0, 1.0, 15.0, 8.0, 15.0, '#s')) + oct(B(3.0, 8.0, 3.0, 13.0, 10.6, 13.0, '#c'))
    els += [B(5.0, 10.6, 5.0, 11.0, 12.2, 11.0, '#b'), B(4.6, 0.0, 14.0, 11.4, 8.6, 18.0, '#c'),
            B(3.6, 0.0, 18.0, 12.4, 4.0, 22.0, '#c'), B(2.0, 0.0, 22.0, 14.0, 1.6, 27.0, '#c'),
            B(5.6, 4.0, 18.0, 10.4, 6.0, 20.6, '#b')]
    els += [B(0.2, 8.0, 7.0, 1.8, 26.0, 9.0, '#w'), B(14.2, 8.0, 7.0, 15.8, 26.0, 9.0, '#w'),
            B(-0.6, 24.6, 6.6, 16.6, 26.2, 9.4, '#w'), B(1.8, 20.0, 7.4, 14.2, 21.6, 8.6, '#w'),
            B(7.6, 10.6, 7.6, 8.4, 20.0, 8.4, '#i'), B(-0.6, 26.2, 6.6, 16.6, 27.0, 9.4, '#r')]
    els += icicle(3.0, 8.0, 24.6, 4.6, 1.2) + icicle(12.0, 8.0, 24.6, 3.0, 1.0) + icicle(8.0, 8.0, 20.0, 2.6, 0.9)
    return G.model(_gear_tex(G), els, particle=STONE)


def dgn2_pell(G):
    """A pell of the drill yard: a post hacked by a thousand practice cuts, straw bound round its middle, a cross
    arm for the shield hand."""
    els = oct(B(5.6, 0.0, 5.6, 10.4, 27.0, 10.4, '#w')) + oct(B(4.4, 9.0, 4.4, 11.6, 15.0, 11.6, '#h'))
    els += [B(-1.0, 19.0, 7.2, 17.0, 20.8, 8.8, '#w'), B(4.8, 8.6, 4.8, 11.2, 9.4, 11.2, '#i'),
            B(4.8, 14.6, 4.8, 11.2, 15.4, 11.2, '#i')]
    for (y, z) in ((22.0, 10.0), (17.0, 10.2), (24.4, 10.1)):
        els.append(B(6.4, y, z, 9.6, y + 0.8, z + 0.5, '#d'))
    els += oct(B(4.0, 0.0, 4.0, 12.0, 1.6, 12.0, '#c')) + oct(B(6.0, 27.0, 6.0, 10.0, 28.0, 10.0, '#r'))
    els += [B(-1.0, 20.8, 7.4, 17.0, 21.4, 8.6, '#r')]
    els += icicle(0.0, 8.0, 19.0, 3.4, 1.0) + icicle(16.0, 8.0, 19.0, 2.4, 0.9)
    return G.model(dict(_gear_tex(G), h=HAY), els, particle=G.NS + 'dgn2_frostwood')


def dgn2_target(G):
    """An archery butt on its tripod (the face towards +z): straw, the rings, three arrows still in it."""
    els = oct(B(1.0, 8.0, 6.0, 15.0, 22.0, 10.0, '#h'), 'z')
    els += [face_box([2.4, 9.4, 10.0], [13.6, 20.6, 10.4], '#h', {'south': ('#g', [0, 0, 16, 16])})]
    els += [B(2.4, 0.0, 9.0, 4.0, 12.0, 10.6, '#w', r=R(-22.5, 'z', 3.2, 12.0, 9.8)),
            B(12.0, 0.0, 9.0, 13.6, 12.0, 10.6, '#w', r=R(22.5, 'z', 12.8, 12.0, 9.8)),
            B(7.2, 0.0, 2.0, 8.8, 14.0, 3.6, '#w', r=R(22.5, 'x', 8.0, 14.0, 6.0))]
    for (x, y) in ((7.0, 15.6), (10.4, 13.0), (5.0, 17.6)):
        els += [B(x, y, 10.4, x + 0.6, y + 0.6, 17.0, '#w'), B(x - 0.5, y - 0.5, 16.0, x + 1.1, y + 1.1, 17.6, '#r')]
    els += [B(1.6, 21.0, 6.4, 14.4, 22.6, 9.6, '#r')] + icicle(3.0, 8.0, 9.0, 3.0, 1.0)
    return G.model(dict(_gear_tex(G), h=HAY, g=TARGET), els, particle=HAY)


def dgn2_cauldron(G):
    """A great pot of the kitchens on its three legs: it was boiling when the pipe burst; what boiled over froze
    down its side and the ladle stands in it."""
    els = oct(B(2.0, 3.0, 2.0, 14.0, 13.0, 14.0, '#i')) + oct(B(1.4, 12.0, 1.4, 14.6, 13.6, 14.6, '#i'))
    els += [B(3.0, 0.0, 3.0, 4.6, 3.0, 4.6, '#i'), B(11.4, 0.0, 3.0, 13.0, 3.0, 4.6, '#i'),
            B(7.2, 0.0, 11.6, 8.8, 3.0, 13.2, '#i')]
    els += oct(B(3.4, 13.0, 3.4, 12.6, 14.2, 12.6, '#c')) + [B(5.0, 14.2, 5.0, 11.0, 15.6, 11.0, '#c'),
                                                             B(12.6, 1.0, 5.6, 16.0, 13.4, 10.4, '#c'),
                                                             B(13.0, 0.0, 4.6, 18.4, 2.0, 11.4, '#c'),
                                                             B(13.4, 5.0, 6.6, 16.6, 10.0, 9.4, '#b')]
    els += [B(7.4, 14.0, 7.4, 8.6, 24.0, 8.6, '#i', r=R(22.5, 'z', 8.0, 14.0, 8.0))]
    els += icicle(2.0, 8.0, 12.0, 3.0, 1.0)
    return G.model(_gear_tex(G), els, particle=G.NS + 'dgn2_paleiron')


def dgn2_pots(G):
    """The kitchen's rail on the wall (z = 0), two blocks wide: pans, a skimmer and ladles on their hooks, ice
    run down from every one."""
    els = tiled([-7.0, 13.0, 0.2], [23.0, 14.4, 1.4], '#w')
    for (x, r_, drop) in ((-4.0, 3.2, 3.0), (3.0, 2.4, 2.2), (9.0, 3.6, 3.6), (17.0, 2.8, 2.6)):
        els += [B(x - 0.4, 9.0, 0.6, x + 0.4, 13.0, 1.2, '#i')]
        els += oct(B(x - r_, 9.0 - 2 * r_, 0.4, x + r_, 9.0, 1.6, '#i'), 'z')
        els += icicle(x, 1.0, 9.0 - 2 * r_, drop, 1.0)
    els += [B(-7.0, 14.4, 0.2, 23.0, 15.2, 1.8, '#r')]
    return G.model(_gear_tex(G), els, particle=G.NS + 'dgn2_paleiron')


def dgn2_map_table(G):
    """The Marshal's map table, two blocks long: the chart of the island's underside and its chains, markers
    of pale iron on it, a dagger through the place where the first chain went, frost creeping in from one end."""
    els = tiled([-8.0, 10.0, 1.6], [24.0, 11.6, 14.4], '#w')
    for x in (-5.0, 19.0):
        els += [B(x, 0.0, 3.0, x + 2.0, 10.0, 5.0, '#w'), B(x, 0.0, 11.0, x + 2.0, 10.0, 13.0, '#w'),
                B(x + 0.2, 4.0, 5.0, x + 1.8, 5.4, 11.0, '#w')]
    els += [face_box([-6.0, 11.6, 2.6], [10.0, 11.8, 13.4], '#w', {'up': ('#a', [0, 0, 16, 16])}),
            face_box([10.0, 11.6, 2.6], [22.0, 11.8, 13.4], '#w', {'up': ('#a', [4, 0, 16, 16])})]
    for (x, z) in ((-2.0, 5.0), (3.0, 9.0), (8.0, 6.0), (13.0, 10.0), (6.0, 11.0)):
        els += [B(x, 11.8, z, x + 1.4, 13.4, z + 1.4, '#i')]
    els += [B(15.6, 11.8, 5.4, 16.2, 15.6, 6.0, '#x'), B(14.8, 15.6, 5.2, 17.0, 16.2, 6.2, '#i'),
            B(15.4, 16.2, 5.3, 16.4, 18.4, 6.1, '#l')]
    els += tiled([-8.0, 11.6, 1.6], [-4.0, 12.4, 14.4], '#r') + [B(-4.0, 11.8, 9.0, 0.0, 12.2, 14.0, '#r')]
    for (x, drop) in ((-7.0, 5.0), (-3.6, 3.0), (2.0, 2.4), (21.0, 4.0)):
        els += icicle(x, 14.0, 10.0, drop, 1.2)
    return G.model(dict(_watch_tex(G), a=G.NS + 'dgn2_chart'), els, particle=G.NS + 'dgn2_frostwood')


def dgn2_standard(G):
    """The keep's colours on their pole: the white anchor on the watch's blue, frozen in its last fold, ice off
    the hem. Two blocks tall in the model; stood with a scale it is the tallest thing in a hall."""
    els = oct(B(4.4, 0.0, 4.4, 11.6, 2.0, 11.6, '#i')) + tiled([7.3, 2.0, 7.3], [8.7, 31.0, 8.7], '#w')
    els += [B(-1.0, 29.0, 7.4, 17.0, 30.4, 8.6, '#w'), B(7.0, 31.0, 7.0, 9.0, 32.0, 9.0, '#i')]
    els += [face_box([0.0, 13.0, 7.7], [16.0, 29.0, 8.3], '#t', {'south': ('#e', [0, 0, 16, 16]),
                                                                  'north': ('#e', [16, 0, 0, 16])}),
            B(0.0, 10.0, 7.7, 5.0, 13.0, 8.3, '#t'), B(11.0, 10.6, 7.7, 16.0, 13.0, 8.3, '#t')]
    els += [B(-1.0, 30.4, 7.2, 17.0, 31.0, 8.8, '#r')]
    for (x, top, drop) in ((2.0, 10.0, 3.4), (13.6, 10.6, 2.6), (8.0, 13.0, 4.0), (-0.4, 29.0, 3.0), (16.4, 29.0, 2.4)):
        els += icicle(x, 8.0, top, drop, 1.0)
    return G.model(_watch_tex(G), els, particle=G.NS + 'dgn2_tabard')


def dgn2_pay_chest(G):
    """A pay chest of the garrison, iron-bound, the lid thrown back: the coin in it under a skin of frost.
    Nobody was left to pay."""
    els = [B(1.0, 0.0, 3.0, 15.0, 8.0, 13.0, '#w'), B(0.6, 0.0, 2.6, 2.6, 8.4, 13.4, '#i'),
           B(13.4, 0.0, 2.6, 15.4, 8.4, 13.4, '#i'), B(7.0, 0.0, 2.6, 9.0, 8.4, 13.4, '#i'),
           B(2.4, 7.0, 4.2, 13.6, 8.8, 11.8, '#g'), B(2.4, 8.8, 4.2, 8.4, 9.4, 9.0, '#r'),
           B(9.6, 8.8, 6.0, 12.6, 9.8, 9.6, '#g')]
    els += D().tilt([B(1.0, 8.0, 3.0, 15.0, 11.0, 13.0, '#w'), B(0.6, 7.8, 2.6, 2.6, 11.4, 13.4, '#i'),
                     B(13.4, 7.8, 2.6, 15.4, 11.4, 13.4, '#i'), B(2.0, 11.0, 4.0, 14.0, 11.8, 12.0, '#r')],
                    R(-45, 'x', 8.0, 8.0, 3.0))
    els += [B(3.0, 0.0, 13.0, 6.0, 0.8, 15.6, '#g'), B(10.0, 0.0, 13.4, 12.0, 0.6, 15.0, '#g')]
    els += icicle(1.4, 13.2, 8.0, 3.0, 0.9)
    return G.model(dict(_gear_tex(G), g=GOLD), els, particle=G.NS + 'dgn2_frostwood')


# ------------------------------------------------------------------------------------------- the anchor works
def dgn2_capstan_bar(G):
    """One bar of the great capstan, three blocks long (along x, at the height of a man's chest), sheathed in
    ice, its end shod in iron."""
    els = tiled([-16.0, 18.0, 6.8], [32.0, 20.4, 9.2], '#w')
    els += [B(28.0, 17.6, 6.4, 32.0, 20.8, 9.6, '#i'), B(-16.0, 17.6, 6.4, -13.0, 20.8, 9.6, '#i')]
    els += tiled([-10.0, 20.4, 7.0], [26.0, 21.2, 9.0], '#r')
    for (x, drop) in ((-11.0, 5.0), (-4.0, 8.0), (3.0, 4.0), (10.0, 9.6), (17.0, 5.6), (24.0, 7.0)):
        els += icicle(x, 8.0, 18.0, drop, 1.4)
    return G.model(_gear_tex(G), els, particle=G.NS + 'dgn2_frostwood')


def dgn2_sluice_wheel(G):
    """A sluice's hand wheel on its screw post: six spokes of pale iron, frozen at the turn it was given last."""
    els = oct(B(6.4, 0.0, 6.4, 9.6, 3.0, 9.6, '#i')) + [B(7.2, 3.0, 7.2, 8.8, 18.0, 8.8, '#x')]
    els += [B(2.6, 25.4, 7.3, 13.4, 27.0, 8.7, '#i'), B(2.6, 13.0, 7.3, 13.4, 14.6, 8.7, '#i'),
            B(1.0, 14.6, 7.3, 2.6, 25.4, 8.7, '#i'), B(13.4, 14.6, 7.3, 15.0, 25.4, 8.7, '#i'),
            B(7.4, 14.6, 7.5, 8.6, 25.4, 8.5, '#i'), B(2.6, 19.4, 7.5, 13.4, 20.6, 8.5, '#i')]
    els += D().tilt([B(7.5, 13.6, 7.6, 8.5, 26.4, 8.4, '#i')], R(45, 'z', 8.0, 20.0, 8.0))
    els += D().tilt([B(7.5, 13.6, 7.6, 8.5, 26.4, 8.4, '#i')], R(-45, 'z', 8.0, 20.0, 8.0))
    els += oct(B(6.6, 18.6, 7.0, 9.4, 21.4, 9.0, '#x'), 'z') + oct(B(4.6, 0.0, 4.6, 11.4, 1.4, 11.4, '#c'))
    els += [B(2.6, 27.0, 7.4, 13.4, 27.6, 8.6, '#r')]
    els += icicle(2.0, 8.0, 14.6, 4.0, 1.1) + icicle(13.6, 8.0, 14.6, 3.0, 1.0) + icicle(8.0, 8.0, 13.0, 3.6, 1.0)
    return G.model(_gear_tex(G), els, particle=G.NS + 'dgn2_paleiron')


def dgn2_anchor_ring(G):
    """The shackle a chain of the island is made fast with: a bow of pale iron as thick as a man's leg, its pin
    through the eye, ice in the bend. Stood with a scale of two or three at the foot of a chain of blocks."""
    els = [B(0.0, 0.0, 5.6, 3.6, 15.0, 10.4, '#i'), B(12.4, 0.0, 5.6, 16.0, 15.0, 10.4, '#i'),
           B(1.8, 15.0, 5.6, 14.2, 18.6, 10.4, '#i'),
           B(0.6, 13.6, 5.8, 4.6, 17.6, 10.2, '#i', r=R(45, 'z', 2.6, 15.6, 8.0)),
           B(11.4, 13.6, 5.8, 15.4, 17.6, 10.2, '#i', r=R(45, 'z', 13.4, 15.6, 8.0))]
    els += [B(-2.6, 2.0, 6.6, 18.6, 5.0, 9.4, '#x'), B(-4.0, 1.4, 6.0, -2.6, 5.6, 10.0, '#x'),
            B(18.6, 2.6, 7.2, 20.0, 4.4, 8.8, '#x')]
    els += [B(3.6, 5.0, 6.4, 12.4, 9.0, 9.6, '#c'), B(5.0, 9.0, 6.8, 11.0, 11.0, 9.2, '#b'),
            B(1.8, 18.6, 5.8, 14.2, 19.4, 10.2, '#r')]
    els += icicle(4.6, 8.0, 15.0, 3.6, 1.2) + icicle(11.0, 8.0, 15.0, 2.6, 1.0)
    return G.model(_gear_tex(G), els, particle=G.NS + 'dgn2_paleiron')
