"""The dungeons' props, part h: the hub (the Undercroft), gates, doors and Reliquaries. Codes 9160..9219 (see
dungeon_props.py: PARTS).

One function per name in _NAMES, each returning G.model(textures, elements, particle=...) or, for a lamp,
(model, [centre of the flame]). The helpers and textures of dungeon_props.py are there to use through D() (the
base module imports this one, so import it late).

The first eight names are pinned: the run engine and the gear code know their codes (9160..9167). New models go
to the end of _NAMES, never in between.
"""
import math
import random

from gen_hub_props import box, face_box, tiled

BASE = 9160
ROOM = 60
_NAMES = (
    # pinned (9160..9167): the run's own things
    'dgn_reliquary', 'dgn_reliquary_lid', 'dgn_casket', 'dgn_casket_lid', 'dgn_secret_wall', 'dgn_shade_mark',
    'dgn_shrine', 'dgn_totem',
    # the gates of Floor 2 and 3 (three blocks wide in the model, set with scale 5/3)
    'dgn_gate_frost', 'dgn_gate_ember',
    # the Undercroft: light
    'hub_chandelier', 'hub_lamp_stand', 'hub_ice_lantern', 'hub_ember_bowl',
    # the Keeper, the Scribe, the bench
    'hub_map_table', 'hub_shelf', 'hub_chart', 'hub_forge_bench', 'hub_anvil', 'hub_toolrack',
    # the three doors
    'hub_banner_iron', 'hub_banner_frost', 'hub_banner_ember', 'hub_sign_f1', 'hub_sign_f2', 'hub_sign_f3',
    'hub_icicles', 'hub_ash_heap',
    # the delvers' camp
    'hub_bedroll', 'hub_packs', 'hub_rug', 'hub_weapon_stand',
    # later additions (new names only ever at the end)
    'hub_bookcase', 'hub_grindstone',
)
FOOT = {'dgn_gate_frost': -16, 'dgn_gate_ember': -16, 'hub_lamp_stand': -16}

DARK = 'minecraft:block/dark_oak_planks'
TAR = 'minecraft:block/stripped_dark_oak_log'
SPRUCE = 'minecraft:block/stripped_spruce_log'
PLANK = 'minecraft:block/spruce_planks'
DEEP = 'minecraft:block/polished_deepslate'
DEEPBRICK = 'minecraft:block/deepslate_bricks'
TUFF = 'minecraft:block/polished_tuff'
TUFFBRICK = 'minecraft:block/tuff_bricks'
CALCITE = 'minecraft:block/calcite'
STEEL = 'minecraft:block/iron_block'
GOLD = 'minecraft:block/gold_block'
ICE = 'minecraft:block/packed_ice'
BLUEICE = 'minecraft:block/blue_ice'
BLACK = 'minecraft:block/polished_blackstone'
BASALT = 'minecraft:block/smooth_basalt'
LEATHER = 'minecraft:block/brown_terracotta'
REDCLOTH = 'minecraft:block/red_terracotta'


def D():
    import dungeon_props
    return dungeon_props


def B(*a, **k):
    return D().B(*a, **k)


def R(*a):
    return D().R(*a)


def oct(e, axis='y'):
    return D().oct(e, axis)


def ring(cx, cz, y0, y1, r, t, tex):
    """A flat eight-sided ring: four bars and their twins turned by 45 degrees."""
    out = []
    for (x0, z0, x1, z1) in ((cx - r, cz - r, cx + r, cz - r + t), (cx - r, cz + r - t, cx + r, cz + r),
                             (cx - r, cz - r, cx - r + t, cz + r), (cx + r - t, cz - r, cx + r, cz + r)):
        e = B(x0, y0, z0, x1, y1, z1, tex)
        out.append(e)
        c = dict(e, faces={k: dict(v) for k, v in e['faces'].items()})
        c['rotation'] = {'angle': 45, 'axis': 'y', 'origin': [cx, (y0 + y1) / 2.0, cz]}
        out.append(c)
    return out


# ---------------------------------------------------------------------------------------------------- textures
def paint(G):
    def stele(x, y):
        base = G._mix((150, 154, 146), (124, 128, 122), ((x * 3 + y * 5) % 7) / 7.0)
        if y in (2, 4, 6, 10, 12) and 3 <= x <= 12:
            base = (70, 72, 70) if (x * 5 + y) % 6 else base        # names cut into the stone
            if 4 <= x <= 11 and (x + y) % 3 == 0:
                base = (54, 50, 50)                                 # and struck through
        if y == 8 and 4 <= x <= 11:
            base = (236, 200, 110)                                  # the one name nobody struck
        return base
    G._paint('dgn_stele', 9160, 4, stele)

    def spirit(x, y):
        d = math.hypot(x - 7.5, y - 7.5) / 9.0
        return G._mix((170, 255, 236), (28, 150, 140), min(1.0, d * 1.3))
    G._paint('dgn_spirit', 9161, 3, spirit)

    def shade(x, y):
        return G._mix((226, 232, 236), (176, 190, 200), ((x * 3 + y * 7) % 5) / 5.0)
    G._paint('dgn_shade', 9162, 3, shade)

    def crack(x, y):
        base = G._mix((118, 122, 112), (96, 100, 92), ((x * 5 + y * 3) % 7) / 7.0)
        if y % 5 == 4 or (x + (y // 5) * 4) % 8 == 7:
            base = (72, 74, 70)
        if abs((x - 3) - (y * 0.62)) < 0.8 or (abs((x - 12) + (y - 6) * 0.5) < 0.7 and y > 5):
            base = (30, 30, 32)
        return base
    G._paint('dgn_crack', 9163, 4, crack)

    def frost(x, y):
        d = math.hypot(x - 7.5, y - 8.5) / 9.0
        return G._mix((236, 250, 255), (120, 190, 236), min(1.0, d * 1.25))
    G._paint('hub_frostlight', 9164, 3, frost)

    def paleiron(x, y):
        base = G._mix((150, 160, 170), (118, 128, 140), ((x * 5 + y * 3) % 7) / 7.0)
        if (x * 7 + y * 13) % 19 == 0:
            base = (214, 228, 238)
        return base
    G._paint('hub_paleiron', 9165, 4, paleiron)

    def core(x, y):
        d = math.hypot(x - 7.5, y - 7.5) / 8.0
        return G._mix((236, 214, 255), (120, 60, 170), min(1.0, d * 1.2))
    G._paint('hub_core', 9166, 3, core)

    def chart(x, y):
        base = G._mix((214, 196, 150), (194, 174, 128), ((x + y * 3) % 5) / 5.0)
        if x in (0, 15) or y in (0, 15):
            return (150, 128, 90)
        for (cx, cy, col) in ((4, 4, (70, 74, 84)), (10, 8, (86, 132, 170)), (5, 12, (150, 54, 40))):
            if abs(x - cx) <= 2 and abs(y - cy) <= 1 and (x + y) % 2 == 0:
                base = col                                          # the three floors, room by room
            if abs(x - cx) == 3 and y == cy:
                base = (70, 54, 40)
        if (x, y) in ((7, 5), (8, 6), (8, 9), (7, 10), (6, 11)):
            base = (70, 54, 40)                                     # the stairs between them
        return base
    G._paint('hub_chart', 9167, 3, chart)

    def rug(x, y):
        base = (122, 46, 38) if (x + y) % 2 else (108, 40, 34)
        if x in (1, 14) or y in (1, 14):
            base = (196, 160, 90)
        if x in (0, 15) or y in (0, 15):
            base = (58, 34, 30)
        if abs(x - 7.5) + abs(y - 7.5) in (3.0, 4.0):
            base = (56, 66, 82)
        return base
    G._paint('hub_rug', 9168, 4, rug)

    def cloth(ground, dark, emblem, shape):
        def fn(x, y):
            base = ground if y % 4 < 3 else dark
            if x in (0, 15):
                base = dark
            if shape(x, y):
                base = emblem
            return base
        return fn

    def key(x, y):          # a key, bow up
        return ((x - 7.5) ** 2 + (y - 4.5) ** 2 < 7 and (x - 7.5) ** 2 + (y - 4.5) ** 2 > 1.6) or \
            (x in (7, 8) and 6 <= y <= 13) or (y in (11, 13) and 9 <= x <= 10)

    def crystal(x, y):      # a frost star
        dx, dy = abs(x - 7.5), abs(y - 7.5)
        return (dx < 0.6 and dy < 5.6) or (dy < 0.6 and dx < 5.6) or (abs(dx - dy) < 0.6 and dx < 4.1)

    def crown(x, y):        # a crown
        return (9 <= y <= 11 and 3 <= x <= 12) or (y in (6, 7, 8) and x in (3, 7, 8, 12)) or \
            (y == 5 and x in (3, 12)) or (y == 4 and x in (7, 8))

    G._paint('hub_cloth_iron', 9169, 4, cloth((74, 78, 88), (52, 54, 62), (198, 200, 206), key))
    G._paint('hub_cloth_frost', 9170, 4, cloth((150, 196, 226), (110, 160, 200), (244, 250, 255), crystal))
    G._paint('hub_cloth_ember', 9171, 4, cloth((70, 30, 28), (40, 22, 24), (240, 150, 50), crown))

    def plate(ground, emblem, shape):
        def fn(x, y):
            if math.hypot(x - 7.5, y - 7.5) > 7.9:
                return (40, 40, 44)
            return emblem if shape(x, y) else ground
        return fn
    G._paint('hub_emblem_1', 9172, 3, plate((62, 64, 72), (214, 216, 222), key))
    G._paint('hub_emblem_2', 9173, 3, plate((96, 150, 196), (244, 250, 255), crystal))
    G._paint('hub_emblem_3', 9174, 3, plate((54, 26, 26), (250, 170, 60), crown))

    def mapface(x, y):
        base = G._mix((206, 186, 138), (184, 162, 116), ((x * 3 + y) % 5) / 5.0)
        if x in (0, 15) or y in (0, 15):
            return (140, 116, 80)
        if (y == 4 and 2 <= x <= 6) or (x == 6 and 4 <= y <= 8) or (y == 8 and 6 <= x <= 11) or \
                (x == 11 and 8 <= y <= 12) or (y == 12 and 9 <= x <= 13):
            base = (64, 48, 36)                                     # the way down, drawn in ink
        if (x, y) in ((2, 4), (9, 8), (13, 12)):
            base = (170, 40, 34)                                    # three marks
        return base
    G._paint('hub_map', 9175, 3, mapface)

    def ash(x, y):
        base = G._mix((120, 116, 112), (86, 84, 84), ((x * 3 + y * 5) % 7) / 7.0)
        if (x * 7 + y * 5) % 17 == 0:
            base = (240, 130, 40)
        return base
    G._paint('hub_ash', 9176, 5, ash)


# ---------------------------------------------------------------------------------- pinned: the run's own things
def _chest_body(x0, z0, x1, z1, h, wall, band, feet=2.0):
    """An open coffer: four walls, a dark inside, bands and corner posts."""
    y0 = feet
    els = [B(x0, y0, z0, x1, y0 + 1.2, z1, wall),
           B(x0, y0, z0, x1, h, z0 + 1.2, wall), B(x0, y0, z1 - 1.2, x1, h, z1, wall),
           B(x0, y0, z0 + 1.2, x0 + 1.2, h, z1 - 1.2, wall), B(x1 - 1.2, y0, z0 + 1.2, x1, h, z1 - 1.2, wall),
           B(x0 + 1.2, y0 + 1.2, z0 + 1.2, x1 - 1.2, y0 + 1.6, z1 - 1.2, '#k')]
    for (x, z) in ((x0 - 0.5, z0 - 0.5), (x1 - 1.1, z0 - 0.5), (x0 - 0.5, z1 - 1.1), (x1 - 1.1, z1 - 1.1)):
        els.append(B(x, 0.0, z, x + 1.6, h + 0.3, z + 1.6, band))
    els += [B(x0 - 0.4, h - 1.2, z0 - 0.4, x1 + 0.4, h, z0 + 0.5, band),
            B(x0 - 0.4, h - 1.2, z1 - 0.5, x1 + 0.4, h, z1 + 0.4, band),
            B(x0 - 0.4, h - 1.2, z0 + 0.5, x0 + 0.5, h, z1 - 0.5, band),
            B(x1 - 0.5, h - 1.2, z0 + 0.5, x1 + 0.4, h, z1 - 0.5, band)]
    return els


def dgn_reliquary(G):
    """The floor-end Reliquary without its lid: a casket of pale stone in a frame of dark iron on four feet, a
    lock plate on its front (+z). A block and a half wide. The plugin shows the lid (dgn_reliquary_lid) at the
    same point and lifts it."""
    els = _chest_body(-4.0, 2.4, 20.0, 13.6, 11.0, '#s', '#i')
    for x in (2.0, 8.0, 14.0):
        els.append(B(x - 0.7, 2.0, 2.0, x + 0.7, 11.0, 2.5, '#i'))
        els.append(B(x - 0.7, 2.0, 13.5, x + 0.7, 11.0, 14.0, '#i'))
    els += [B(6.4, 5.4, 13.6, 9.6, 9.4, 14.6, '#r'), B(7.5, 6.4, 14.6, 8.5, 8.0, 14.9, '#k'),
            B(-4.6, 4.6, 6.4, -4.0, 7.4, 9.6, '#i'), B(20.0, 4.6, 6.4, 20.6, 7.4, 9.6, '#i')]
    return G.model({'s': CALCITE, 'i': G.NS + 'dgn_iron', 'r': G.NS + 'dgn_rust', 'k': G.NS + 'dgn_socket'}, els,
                   particle=CALCITE)


def dgn_reliquary_lid(G):
    """The Reliquary's lid alone: a stepped stone roof in an iron rim, a ring on its ridge. Sits right when shown
    at the Reliquary's own point."""
    els = [B(-4.6, 11.0, 1.8, 20.6, 12.4, 14.2, '#i'), B(-3.6, 12.4, 2.8, 19.6, 14.2, 13.2, '#s'),
           B(-2.0, 14.2, 4.4, 18.0, 15.6, 11.6, '#s'), B(-3.0, 15.6, 7.2, 19.0, 16.4, 8.8, '#i')]
    for x in (2.0, 8.0, 14.0):
        els.append(B(x - 0.7, 12.4, 2.5, x + 0.7, 14.5, 13.5, '#i'))
    els += [B(7.0, 16.4, 7.4, 9.0, 18.6, 8.6, '#r'), B(7.5, 16.9, 7.3, 8.5, 18.1, 8.7, '#k')]
    return G.model({'s': CALCITE, 'i': G.NS + 'dgn_iron', 'r': G.NS + 'dgn_rust', 'k': G.NS + 'dgn_socket'}, els,
                   particle=CALCITE)


def dgn_casket(G):
    """The room casket without its lid: dark oak under iron bands, one block wide."""
    els = _chest_body(1.0, 3.4, 15.0, 12.6, 8.0, '#d', '#i', feet=0.8)
    els += [B(6.8, 3.6, 12.6, 9.2, 6.6, 13.4, '#r'), B(7.6, 4.4, 13.4, 8.4, 5.6, 13.6, '#k')]
    return G.model({'d': DARK, 'i': G.NS + 'dgn_iron', 'r': G.NS + 'dgn_rust', 'k': G.NS + 'dgn_socket'}, els,
                   particle=DARK)


def dgn_casket_lid(G):
    els = [B(0.6, 8.0, 3.0, 15.4, 9.2, 13.0, '#d'), B(1.4, 9.2, 4.0, 14.6, 10.4, 12.0, '#d'),
           B(2.6, 10.4, 5.4, 13.4, 11.2, 10.6, '#d')]
    for x in (3.0, 13.0):
        els += [B(x - 0.7, 8.0, 2.8, x + 0.7, 9.4, 13.2, '#i'), B(x - 0.7, 9.4, 3.8, x + 0.7, 10.6, 12.2, '#i'),
                B(x - 0.7, 10.6, 5.2, x + 0.7, 11.4, 10.8, '#i')]
    return G.model({'d': DARK, 'i': G.NS + 'dgn_iron'}, els, particle=DARK)


def dgn_secret_wall(G):
    """A cracked piece of prison wall, one block big: a thin stone face that stands in front of a wall cell (the
    wall behind it at z = 0), one brick worked loose, the crack running through it."""
    els = [face_box([0.0, 0.0, 0.0], [16.0, 16.0, 1.6], TUFFBRICK, {'south': ('#c', [0, 0, 16, 16])}),
           B(2.4, 8.6, 1.6, 7.8, 11.6, 2.6, '#b', r=R(22.5, 'y', 5.0, 10.0, 1.6)),
           B(10.0, 2.0, 1.6, 14.0, 4.6, 2.2, '#b'),
           B(6.6, 0.0, 1.6, 9.6, 0.9, 3.4, '#g'), B(3.0, 0.0, 1.8, 4.6, 0.6, 3.0, '#g')]
    return G.model({'c': G.NS + 'dgn_crack', 'b': 'minecraft:block/cracked_deepslate_bricks',
                    'g': 'minecraft:block/tuff'}, els, particle=TUFFBRICK)


def dgn_shade_mark(G):
    """What marks the place where one of the party fell: a pale shackle ring, broken, hanging in the air."""
    S = '#s'
    els = []
    for e in ring(8.0, 8.0, 7.4, 8.6, 4.4, 0.9, S)[:7]:              # the eighth bar is the break
        e['shade'] = False
        els.append(e)
    for (y0, y1, flat) in ((4.2, 7.0, True), (1.6, 4.6, False), (-0.8, 2.0, True)):
        e = B(7.6, y0, 3.2, 8.4, y1, 4.8, S, shade=False) if flat else B(7.2, y0, 3.6, 8.8, y1, 4.4, S, shade=False)
        els.append(e)
    return G.model({'s': G.NS + 'dgn_shade'}, els, particle=G.NS + 'dgn_shade')


def dgn_shrine(G):
    """The shrine of the Unstruck Name: a stele of pale stone, every name on it struck out but one; tallow stubs
    burnt down at its foot."""
    els = oct(B(1.6, 0.0, 3.6, 14.4, 1.6, 12.4, '#d'))
    els += [B(3.0, 1.6, 5.4, 13.0, 3.0, 11.0, '#t'),
            face_box([4.0, 3.0, 6.2], [12.0, 23.0, 10.0], TUFF, {'south': ('#n', [0, 0, 16, 16])}),
            B(3.4, 23.0, 5.8, 12.6, 24.6, 10.4, '#t'), B(5.0, 24.6, 6.6, 11.0, 26.0, 9.6, '#t')]
    centre = (8.0, 6.0, 12.0)
    for (x, z, h) in ((3.2, 12.2, 3.0), (6.4, 13.2, 1.8), (10.4, 12.8, 2.6), (13.0, 11.8, 1.4)):
        els.append(B(x - 0.8, 1.6, z - 0.8, x + 0.8, 1.6 + h, z + 0.8, '#w'))
        els.append(B(x - 0.4, 1.6 + h, z - 0.4, x + 0.4, 2.9 + h, z + 0.4, '#f', shade=False))
    return G.model({'d': DEEP, 't': TUFF, 'n': G.NS + 'dgn_stele', 'w': CALCITE, 'f': G.NS + 'dgn_flame'}, els,
                   particle=TUFF), [centre]


def dgn_totem(G):
    """The Spiritbind's totem: a carved post with a mask, bones and feathers on a cross-piece. A block and a half."""
    T, Sp = '#t', '#s'
    els = oct(B(5.6, 0.0, 5.6, 10.4, 15.0, 10.4, T))
    els += [B(3.4, 14.0, 4.6, 12.6, 23.0, 11.4, '#d'), B(4.4, 23.0, 5.6, 11.6, 24.4, 10.4, '#d'),
            B(4.6, 17.6, 11.4, 6.8, 19.8, 11.7, Sp, shade=False), B(9.2, 17.6, 11.4, 11.4, 19.8, 11.7, Sp, shade=False),
            B(6.4, 14.8, 11.4, 9.6, 15.8, 11.7, Sp, shade=False),
            B(7.2, 15.6, 11.4, 8.8, 19.0, 12.4, '#d'),
            B(-1.0, 11.0, 7.2, 17.0, 12.4, 8.8, T),
            B(-0.6, 7.0, 7.6, 0.2, 11.0, 8.4, '#b'), B(15.8, 6.0, 7.6, 16.6, 11.0, 8.4, '#b'),
            B(1.6, 8.4, 7.7, 2.2, 11.0, 8.3, '#b'), B(13.8, 8.0, 7.7, 14.4, 11.0, 8.3, '#b'),
            B(2.6, 24.4, 7.4, 4.2, 28.0, 8.6, Sp, shade=False, r=R(-22.5, 'z', 3.4, 24.4, 8.0)),
            B(11.8, 24.4, 7.4, 13.4, 28.0, 8.6, Sp, shade=False, r=R(22.5, 'z', 12.6, 24.4, 8.0))]
    return G.model({'t': TAR, 'd': DARK, 's': G.NS + 'dgn_spirit', 'b': G.NS + 'dgn_bone'}, els, particle=TAR)


# ------------------------------------------------------------------------------------------------------- gates
def dgn_gate_frost(G):
    """Floor 2's gate: bars of ice grown over a pale iron grid, icicles under every crossbar. Three blocks wide and
    2.4 high in the model like the prison's portcullis; scale 5/3 fills a door mouth."""
    els = []
    for i in range(7):
        x = -14.0 + i * 7.33
        els += tiled([x - 1.2, -16.0, 6.8], [x + 1.2, 22.4, 9.2], '#c')
    for y in (-8.0, 4.0, 16.0):
        els += tiled([-16.0, y, 7.0], [32.0, y + 1.6, 9.0], '#i')
        for k in range(9):
            x = -13.0 + k * 5.4
            drop = 1.4 + ((k * 7 + int(y)) % 4) * 0.9
            els.append(B(x - 0.5, y - drop, 7.6, x + 0.5, y, 8.4, '#b'))
    return G.model({'c': ICE, 'b': BLUEICE, 'i': G.NS + 'hub_paleiron'}, els, particle=ICE)


def dgn_gate_ember(G):
    """Floor 3's gate: bars of blackened stone-iron with ember still in their feet, the court's crown on the
    middle rail. Three blocks wide and 2.4 high in the model; scale 5/3 fills a door mouth."""
    els = []
    for i in range(9):
        x = -15.0 + i * 5.75
        els += tiled([x - 0.9, -12.0, 7.1], [x + 0.9, 22.4, 8.9], '#k')
        els.append(B(x - 0.9, -16.0, 7.1, x + 0.9, -12.0, 8.9, '#e', shade=False))
    for y in (-6.0, 6.0, 18.0):
        els += tiled([-16.0, y, 6.9], [32.0, y + 1.8, 9.1], '#k')
    els += [B(3.0, 7.8, 9.1, 13.0, 10.2, 9.9, '#g'), B(3.0, 10.2, 9.1, 4.6, 13.0, 9.9, '#g'),
            B(7.2, 10.2, 9.1, 8.8, 14.0, 9.9, '#g'), B(11.4, 10.2, 9.1, 13.0, 13.0, 9.9, '#g')]
    return G.model({'k': BLACK, 'e': G.NS + 'dgn_embers', 'g': GOLD}, els, particle=BLACK)


# ------------------------------------------------------------------------------------------- the Undercroft: light
def hub_chandelier(G):
    """A wheel of forged iron with four cage lamps, on one chain. Hangs from y = 32 (two blocks of the model above
    its lamps); the flame's centre is given for the light block."""
    d = D()
    els = d.links(8.0, 8.0, 14.0, 32.0, '#i', k=1.4)
    els += ring(8.0, 8.0, 11.0, 12.4, 11.0, 1.6, '#i')
    els += [B(-3.0, 11.3, 7.3, 19.0, 12.1, 8.7, '#i'), B(7.3, 11.3, -3.0, 8.7, 12.1, 19.0, '#i')]
    els += oct(B(6.2, 10.6, 6.2, 9.8, 14.0, 9.8, '#i'))
    for (x, z) in ((-2.4, 8.0), (18.4, 8.0), (8.0, -2.4), (8.0, 18.4)):
        lan, _ = d.cage_lamp(x, z, 11.0, k=0.8)
        els += lan
    return G.model({'i': G.NS + 'dgn_iron', 'f': G.NS + 'dgn_flame'}, els, particle=G.NS + 'dgn_iron'), \
        [(8.0, 6.0, 8.0)]


def hub_lamp_stand(G):
    """A standing lamp for a camp: a forged foot, a pole a man's height, the prison's cage lamp on top. Foot at
    y = -16."""
    d = D()
    els = oct(B(4.0, -16.0, 4.0, 12.0, -14.6, 12.0, '#i'))
    els += oct(B(6.2, -14.6, 6.2, 9.8, -13.0, 9.8, '#i'))
    els += tiled([7.2, -13.0, 7.2], [8.8, 14.0, 8.8], '#i')
    els += oct(B(6.4, 2.0, 6.4, 9.6, 3.2, 9.6, '#r'))
    lan, centre = d.cage_lamp(8.0, 8.0, 26.0, k=1.15)
    els += lan
    return G.model({'i': G.NS + 'dgn_iron', 'r': G.NS + 'dgn_rust', 'f': G.NS + 'dgn_flame'}, els,
                   particle=G.NS + 'dgn_iron'), [centre]


def hub_ice_lantern(G):
    """Frostbound's light: a cage of pale iron on a bracket (the wall at z = 0), a cold flame that never warmed
    anyone, a beard of ice under it."""
    d = D()
    I = '#i'
    els = [B(6.6, 3.0, 0.0, 9.4, 14.0, 0.8, I), B(7.3, 11.4, 0.8, 8.7, 12.8, 8.4, I),
           B(7.2, 10.4, 7.6, 8.8, 13.4, 9.0, I)]
    lan, centre = d.cage_lamp(8.0, 7.2, 11.4, k=0.95)
    els += lan
    els += [B(7.3, -0.6, 6.5, 8.7, 2.6, 7.9, '#c'), B(6.0, 0.8, 6.0, 6.9, 2.8, 6.9, '#c'),
            B(9.2, 0.2, 7.6, 10.0, 2.8, 8.4, '#c')]
    return G.model({'i': G.NS + 'hub_paleiron', 'f': G.NS + 'hub_frostlight', 'c': ICE}, els,
                   particle=G.NS + 'hub_paleiron'), [centre]


def hub_ember_bowl(G):
    """The Throne's light: a wide bowl of blackened iron on a stone foot, heaped with embers that do not go out."""
    els = oct(B(4.4, 0.0, 4.4, 11.6, 2.0, 11.6, '#k'))
    els += oct(B(6.2, 2.0, 6.2, 9.8, 7.0, 9.8, '#k'))
    els += oct(B(2.0, 7.0, 2.0, 14.0, 8.4, 14.0, '#i'))
    els += ring(8.0, 8.0, 8.4, 10.6, 7.0, 1.2, '#i')
    for e in oct(B(3.2, 8.4, 3.2, 12.8, 10.0, 12.8, '#e')):
        e['shade'] = False
        els.append(e)
    rng = random.Random(9173)
    coals = G._lumps(rng, 3.6, 12.4, 3.6, 12.4, 10.0, 12.6, 7, ('#e', '#e', '#c'), size=(2.0, 3.0))
    for e in coals:
        e['shade'] = False
    els += coals
    return G.model({'k': BLACK, 'i': G.NS + 'dgn_iron', 'e': G.NS + 'dgn_embers',
                    'c': 'minecraft:block/coal_block'}, els, particle=BLACK), [(8.0, 12.0, 8.0)]


# ------------------------------------------------------------------------- the Keeper, the Scribe, the bench
def hub_map_table(G):
    """The Keeper's table: two blocks of dark oak on trestles, the map of the way down pinned open by a dagger,
    marker pins, a candle, a rolled chart."""
    T, Dk = '#t', '#d'
    els = []
    for x in (-4.0, 18.0):
        els += [B(x, 0.0, 2.6, x + 2.0, 12.0, 4.6, T, r=R(-22.5, 'x', x + 1.0, 12.0, 3.6)),
                B(x, 0.0, 11.4, x + 2.0, 12.0, 13.4, T, r=R(22.5, 'x', x + 1.0, 12.0, 12.4)),
                B(x, 5.0, 3.6, x + 2.0, 6.4, 12.4, T)]
    els += [B(-3.0, 6.0, 7.2, 19.0, 7.2, 8.8, T)]
    els += tiled([-7.0, 12.0, 1.6], [23.0, 13.8, 14.4], Dk)
    els.append(face_box([-2.0, 13.8, 3.0], [14.0, 14.1, 13.0], '#p', {'up': ('#m', [0, 0, 16, 16])}))
    els += [B(11.6, 14.1, 4.0, 12.2, 17.6, 4.6, '#s', r=R(22.5, 'z', 11.9, 14.1, 4.3)),
            B(11.0, 17.2, 3.7, 12.8, 17.8, 4.9, '#i', r=R(22.5, 'z', 11.9, 14.1, 4.3)),
            B(0.6, 14.1, 5.4, 1.2, 15.6, 6.0, '#r'), B(6.6, 14.1, 8.4, 7.2, 15.6, 9.0, '#r'),
            B(10.6, 14.1, 11.4, 11.2, 15.6, 12.0, '#r'),
            B(15.6, 13.8, 3.0, 21.6, 15.4, 4.8, '#p', r=R(22.5, 'y', 18.6, 13.8, 3.9))]
    els += oct(B(17.0, 13.8, 9.6, 20.0, 14.4, 12.6, '#i'))
    els += [B(17.8, 14.4, 10.4, 19.2, 18.0, 11.8, '#w'), B(18.2, 18.0, 10.8, 18.8, 19.4, 11.4, '#f', shade=False)]
    return G.model({'t': TAR, 'd': DARK, 'p': G.NS + 'dgn_roll', 'm': G.NS + 'hub_map', 's': STEEL,
                    'i': G.NS + 'dgn_iron', 'r': REDCLOTH, 'w': CALCITE, 'f': G.NS + 'dgn_flame'}, els,
                   particle=DARK), [(18.5, 18.0, 11.0)]


def hub_shelf(G):
    """A scribe's shelf on the wall (z = 0): two boards on iron brackets, rolls stacked on the lower, ledgers
    standing on the upper."""
    Dk = '#d'
    els = [B(-6.0, 0.0, 0.0, 22.0, 1.2, 6.0, Dk), B(-6.0, 11.0, 0.0, 22.0, 12.2, 6.0, Dk),
           B(-5.0, -3.0, 0.0, -4.0, 0.0, 4.0, '#i'), B(20.0, -3.0, 0.0, 21.0, 0.0, 4.0, '#i'),
           B(-5.0, 8.0, 0.0, -4.0, 11.0, 4.0, '#i'), B(20.0, 8.0, 0.0, 21.0, 11.0, 4.0, '#i')]
    rng = random.Random(9175)
    x = -4.6
    while x < 20.0:                                                  # ledgers
        w, h = rng.choice((1.4, 1.8, 2.2)), rng.choice((6.0, 7.0, 7.6))
        if x + w > 21.0:
            break
        if rng.random() < 0.82:
            els.append(B(x, 12.2, 0.6, x + w, 12.2 + h, 5.0, rng.choice(('#l', '#l', '#c', '#k'))))
        x += w + 0.2
    for (x, y, n) in ((-3.0, 1.2, 4), (6.0, 1.2, 3), (14.0, 1.2, 4)):  # rolls
        for i in range(n):
            row = 0 if i < (n + 1) // 2 else 1
            col = i if row == 0 else i - (n + 1) // 2
            els.append(B(x + col * 2.4 + row * 1.2, y + row * 2.1, 0.8, x + col * 2.4 + row * 1.2 + 2.2,
                         y + row * 2.1 + 2.2, 5.6, '#p'))
    return G.model({'d': DARK, 'i': G.NS + 'dgn_iron', 'l': LEATHER, 'c': REDCLOTH,
                    'k': 'minecraft:block/gray_terracotta', 'p': G.NS + 'dgn_roll'}, els, particle=DARK)


def hub_chart(G):
    """The floors' chart on a board on the wall (z = 0): the three floors drawn one under the other, the stairs
    between them inked in. Two blocks wide."""
    els = [B(-8.0, 0.0, 0.0, 24.0, 18.0, 0.9, '#d'),
           B(-8.6, -0.6, 0.0, 24.6, 0.6, 1.3, '#t'), B(-8.6, 17.4, 0.0, 24.6, 18.6, 1.3, '#t'),
           face_box([-6.6, 1.4, 0.9], [22.6, 16.6, 1.2], '#p', {'south': ('#c', [0, 0, 16, 16])})]
    for x in (-5.8, 21.2):
        els.append(B(x, 15.4, 1.2, x + 0.6, 16.0, 1.5, '#i'))
    return G.model({'d': DARK, 't': TAR, 'p': G.NS + 'dgn_roll', 'c': G.NS + 'hub_chart',
                    'i': G.NS + 'dgn_iron'}, els, particle=DARK)


def hub_forge_bench(G):
    """The Reliquary Bench: a smith's bench two blocks long, a thick top on iron legs; three sockets for Cores let
    into it (one holds a Core, lit), a vice, a hammer and tongs left lying."""
    T, I = '#t', '#i'
    els = []
    for x in (-6.0, 20.0):
        els += [B(x, 0.0, 2.6, x + 2.0, 11.0, 4.6, I), B(x, 0.0, 11.4, x + 2.0, 11.0, 13.4, I),
                B(x + 0.4, 3.0, 4.6, x + 1.6, 4.4, 11.4, I)]
    els += [B(-4.0, 3.2, 7.2, 20.0, 4.4, 8.8, I)]
    els += tiled([-7.0, 11.0, 1.6], [23.0, 14.0, 14.4], T)
    els += [B(-7.2, 11.6, 1.4, 23.2, 13.2, 1.8, I), B(-7.2, 11.6, 14.2, 23.2, 13.2, 14.6, I)]
    for i, x in enumerate((1.0, 8.0, 15.0)):                         # the sockets
        els += ring(x, 6.0, 14.0, 14.8, 2.4, 0.8, I)
        els.append(B(x - 1.3, 14.0, 4.7, x + 1.3, 14.3 + (1.9 if i == 1 else 0.0), 7.3, '#c' if i == 1 else '#k',
                     shade=i != 1))
    els += [B(-6.0, 14.0, 9.0, -2.0, 17.6, 13.0, I), B(-6.6, 15.0, 10.4, -6.0, 16.4, 11.6, '#s'),
            B(-9.0, 15.3, 10.7, -6.6, 16.1, 11.3, '#s'),
            B(4.0, 14.0, 10.0, 11.0, 15.0, 11.0, '#w', r=R(22.5, 'y', 7.5, 14.0, 10.5)),
            B(10.4, 14.0, 9.2, 13.0, 16.2, 11.8, '#s', r=R(22.5, 'y', 7.5, 14.0, 10.5)),
            B(15.0, 14.0, 10.6, 22.0, 14.6, 11.2, I, r=R(-22.5, 'y', 18.5, 14.0, 11.0)),
            B(15.0, 14.0, 11.6, 22.0, 14.6, 12.2, I, r=R(-22.5, 'y', 18.5, 14.0, 11.9))]
    return G.model({'t': TAR, 'i': G.NS + 'dgn_iron', 's': STEEL, 'w': SPRUCE, 'c': G.NS + 'hub_core',
                    'k': G.NS + 'dgn_socket'}, els, particle=TAR), [(8.0, 16.0, 6.0)]


def hub_anvil(G):
    """The bench's anvil: a face of bright steel on a dark waist, a horn, set on an oak stump bound with iron."""
    els = oct(B(3.4, 0.0, 3.4, 12.6, 7.0, 12.6, '#t'))
    els += oct(B(3.0, 4.6, 3.0, 13.0, 5.8, 13.0, '#i'))
    els += [B(4.4, 7.0, 5.0, 11.6, 8.4, 11.0, '#i'), B(5.6, 8.4, 6.0, 10.4, 11.0, 10.0, '#i'),
            B(1.6, 11.0, 4.8, 13.6, 13.6, 11.2, '#s'), B(13.6, 11.6, 6.0, 16.4, 13.2, 10.0, '#s'),
            B(16.4, 12.0, 7.0, 18.4, 12.9, 9.0, '#s'), B(2.6, 13.6, 6.0, 4.2, 13.9, 7.6, '#k')]
    return G.model({'t': TAR, 'i': G.NS + 'dgn_iron', 's': STEEL, 'k': G.NS + 'dgn_socket'}, els, particle=TAR)


def hub_toolrack(G):
    """A smith's rack on the wall (z = 0): a rail on two plates, hammers, tongs, a file, a pair of pincers."""
    I, S, W = '#i', '#s', '#w'
    els = [B(-5.0, 12.0, 0.0, 21.0, 13.6, 1.4, '#d'), B(-4.0, 10.6, 0.0, -2.4, 15.0, 0.8, I),
           B(18.4, 10.6, 0.0, 20.0, 15.0, 0.8, I)]
    for (x, kind) in ((-2.6, 'hammer'), (2.6, 'tongs'), (7.4, 'hammer'), (11.6, 'file'), (15.6, 'tongs')):
        els.append(B(x, 11.4, 1.4, x + 0.9, 12.2, 2.6, I))
        if kind == 'hammer':
            els += [B(x - 0.1, 1.0, 1.5, x + 1.0, 11.4, 2.5, W), B(x - 1.6, 8.6, 1.2, x + 2.5, 11.2, 2.9, S)]
        elif kind == 'tongs':
            els += [B(x - 0.5, 0.6, 1.6, x + 0.1, 11.4, 2.2, I), B(x + 0.8, 0.6, 1.6, x + 1.4, 11.4, 2.2, I),
                    B(x - 0.5, 8.0, 1.6, x + 1.4, 8.8, 2.2, I)]
        else:
            els += [B(x + 0.1, 3.0, 1.6, x + 0.8, 11.4, 2.2, S), B(x - 0.1, 1.0, 1.5, x + 1.0, 3.0, 2.4, W)]
    return G.model({'d': DARK, 'i': G.NS + 'dgn_iron', 's': STEEL, 'w': SPRUCE}, els, particle=DARK)


# --------------------------------------------------------------------------------------------- the three doors
def _banner(G, cloth):
    """A long banner on an iron rod on the wall (z = 0): three cloth panels, the lowest cut to two tails."""
    els = [B(-1.6, 27.6, 0.4, 17.6, 29.0, 1.8, '#i'), B(-2.4, 27.2, 0.2, -1.6, 29.4, 2.0, '#i'),
           B(17.6, 27.2, 0.2, 18.4, 29.4, 2.0, '#i'),
           B(1.0, 27.0, 0.0, 2.6, 30.0, 0.5, '#i'), B(13.4, 27.0, 0.0, 15.0, 30.0, 0.5, '#i')]
    els += [face_box([0.0, 12.0, 0.8], [16.0, 28.0, 1.3], '#c', {'south': ('#c', [0, 0, 16, 16]),
                                                               'north': ('#c', [0, 0, 16, 16])}),
            face_box([0.0, -4.0, 0.8], [16.0, 12.0, 1.3], '#c', {'south': ('#c', [0, 12, 16, 16]),
                                                               'north': ('#c', [0, 12, 16, 16])}),
            face_box([0.0, -10.0, 0.8], [6.0, -4.0, 1.3], '#c', {'south': ('#c', [0, 12, 6, 16])}),
            face_box([10.0, -10.0, 0.8], [16.0, -4.0, 1.3], '#c', {'south': ('#c', [10, 12, 16, 16])}),
            face_box([0.0, -13.0, 0.8], [3.0, -10.0, 1.3], '#c', {'south': ('#c', [0, 12, 3, 15])}),
            face_box([13.0, -13.0, 0.8], [16.0, -10.0, 1.3], '#c', {'south': ('#c', [13, 12, 16, 15])})]
    return G.model({'i': G.NS + 'dgn_iron', 'c': G.NS + cloth}, els, particle=G.NS + cloth)


def hub_banner_iron(G):
    return _banner(G, 'hub_cloth_iron')


def hub_banner_frost(G):
    return _banner(G, 'hub_cloth_frost')


def hub_banner_ember(G):
    return _banner(G, 'hub_cloth_ember')


def _sign(G, emblem, rim):
    """A round shield of a floor's emblem on the wall (z = 0), in a rim of forged iron."""
    els = [B(2.6, 0.6, 0.0, 13.4, 15.4, 1.3, '#r'), B(0.6, 2.6, 0.0, 15.4, 13.4, 1.3, '#r'),
           B(1.4, 1.4, 0.0, 14.6, 14.6, 1.1, '#r'),
           face_box([2.0, 2.0, 1.1], [14.0, 14.0, 1.9], '#r', {'south': ('#e', [0, 0, 16, 16])}),
           B(7.2, 15.4, 0.0, 8.8, 17.4, 1.0, '#r')]
    return G.model({'r': rim, 'e': G.NS + emblem}, els, particle=rim)


def hub_sign_f1(G):
    return _sign(G, 'hub_emblem_1', G.NS + 'dgn_iron')


def hub_sign_f2(G):
    return _sign(G, 'hub_emblem_2', G.NS + 'hub_paleiron')


def hub_sign_f3(G):
    return _sign(G, 'hub_emblem_3', BLACK)


def hub_icicles(G):
    """Icicles under an arch: a fringe of ice one block wide, hanging from y = 16."""
    els = []
    for (x, z, w, drop) in ((1.6, 7.0, 2.2, 9.0), (4.6, 9.0, 1.6, 5.0), (7.2, 6.6, 2.6, 12.5), (10.6, 8.6, 1.8, 7.0),
                            (13.2, 7.2, 2.0, 10.0), (3.0, 5.4, 1.2, 3.6), (11.8, 5.8, 1.2, 4.4)):
        els.append(B(x - w / 2, 16.0 - drop * 0.6, z - w / 2, x + w / 2, 16.0, z + w / 2, '#c'))
        els.append(B(x - w / 4, 16.0 - drop, z - w / 4, x + w / 4, 16.0 - drop * 0.6, z + w / 4, '#b'))
    els.append(B(0.0, 15.0, 4.6, 16.0, 16.0, 10.4, '#c'))
    return G.model({'c': ICE, 'b': BLUEICE}, els, particle=ICE)


def hub_ash_heap(G):
    """Ash drifted out under the Throne's door, a few sparks still in it."""
    rng = random.Random(9187)
    els = [B(1.0, 0.0, 2.0, 15.0, 1.0, 14.0, '#a'), B(3.0, 1.0, 4.0, 12.0, 2.2, 12.0, '#a')]
    els += G._lumps(rng, 1.0, 15.0, 2.0, 14.0, 0.0, 3.4, 7, ('#a', '#a', '#g'), size=(2.6, 4.4))
    return G.model({'a': G.NS + 'hub_ash', 'g': 'minecraft:block/light_gray_concrete_powder'}, els,
                   particle=G.NS + 'hub_ash')


# -------------------------------------------------------------------------------------------- the delvers' camp
def hub_bedroll(G):
    """A delver's bed: a bedroll laid out on a hide, the blanket thrown back, a pack for a pillow, boots beside."""
    els = [B(-6.0, 0.0, 1.0, 22.0, 0.6, 15.0, '#h'), B(-4.0, 0.6, 3.0, 20.0, 2.0, 13.0, '#b'),
           B(2.0, 2.0, 2.6, 20.4, 2.9, 13.4, '#c'), B(0.0, 2.2, 3.0, 4.0, 3.6, 13.0, '#c'),
           B(-5.6, 0.6, 4.4, -1.0, 5.0, 11.6, '#s'), B(-5.0, 5.0, 5.4, -1.6, 6.0, 10.6, '#s'),
           B(-4.6, 2.0, 11.6, -2.0, 4.0, 12.2, '#l'),
           B(8.0, 0.0, 15.2, 10.4, 4.6, 16.0, '#l'), B(8.0, 0.0, 16.0, 10.4, 1.6, 18.4, '#l'),
           B(11.4, 0.0, 15.4, 13.8, 1.8, 19.6, '#l', r=R(22.5, 'y', 12.6, 0.0, 17.4))]
    return G.model({'h': LEATHER, 'b': 'minecraft:block/gray_wool', 'c': G.NS + 'dgn_blanket',
                    's': G.NS + 'dgn_sack', 'l': 'minecraft:block/brown_wool'}, els, particle=LEATHER)


def hub_packs(G):
    """What a party sets down: two packs with their bedrolls strapped on, a coil of rope, a shield leaned on them."""
    S, L = '#s', '#l'
    els = [B(1.0, 0.0, 6.0, 8.0, 8.0, 12.0, S), B(1.6, 8.0, 6.6, 7.4, 9.4, 11.4, S),
           B(0.4, 9.0, 5.6, 8.6, 11.6, 8.4, '#b'), B(2.4, 2.0, 12.0, 6.6, 5.6, 13.0, L),
           B(8.6, 0.0, 3.0, 14.6, 6.4, 8.6, S, r=R(22.5, 'y', 11.6, 0.0, 5.8)),
           B(9.0, 6.4, 3.4, 14.2, 7.6, 8.2, L, r=R(22.5, 'y', 11.6, 0.0, 5.8))]
    els += ring(11.6, 12.2, 0.0, 1.4, 3.0, 1.2, '#r')
    els += ring(11.6, 12.2, 1.4, 2.6, 2.6, 1.1, '#r')
    els += [B(-2.6, 0.0, 9.6, -1.4, 11.0, 15.6, '#d', r=R(-22.5, 'z', -2.0, 0.0, 12.6)),
            B(-2.0, 4.4, 11.6, -1.2, 6.8, 13.6, '#i', r=R(-22.5, 'z', -2.0, 0.0, 12.6))]
    return G.model({'s': G.NS + 'dgn_sack', 'l': LEATHER, 'b': G.NS + 'dgn_blanket', 'r': G.NS + 'dgn_straw',
                    'd': DARK, 'i': G.NS + 'dgn_iron'}, els, particle=G.NS + 'dgn_sack')


def hub_rug(G):
    """A worn rug, three blocks by two, the thing that makes a vault a camp."""
    els = []
    for x in (-16.0, 0.0, 16.0):
        for z in (-8.0, 8.0):
            els.append(face_box([x, 0.0, z], [x + 16.0, 0.4, z + 16.0], '#r', {'up': ('#r', [0, 0, 16, 16])}))
    return G.model({'r': G.NS + 'hub_rug'}, els, particle=G.NS + 'hub_rug')


def hub_weapon_stand(G):
    """A stand of arms: two posts and two rails, three spears and a halberd leaned in it, a round shield hung on
    its end."""
    T, S, W = '#t', '#s', '#w'
    els = [B(-4.0, 0.0, 6.0, -2.4, 16.0, 7.6, T), B(18.4, 0.0, 6.0, 20.0, 16.0, 7.6, T),
           B(-5.0, 0.0, 4.0, -1.4, 1.2, 9.6, T), B(17.4, 0.0, 4.0, 21.0, 1.2, 9.6, T),
           B(-4.0, 13.0, 6.2, 20.0, 14.4, 7.4, T), B(-4.0, 4.0, 6.2, 20.0, 5.4, 7.4, T)]
    for (x, top, head) in ((0.0, 30.0, 'spear'), (4.6, 28.0, 'spear'), (9.4, 31.0, 'halberd'), (14.0, 29.0, 'spear')):
        r = R(-22.5, 'x', x + 0.5, 0.0, 10.0)
        els.append(B(x, 0.0, 9.5, x + 1.0, top - 4.0, 10.5, W, r=r))
        els.append(B(x - 0.3, top - 4.0, 9.7, x + 1.3, top, 10.3, S, r=r))
        if head == 'halberd':
            els.append(B(x + 1.3, top - 5.4, 9.8, x + 4.0, top - 1.6, 10.2, S, r=r))
    els += oct(B(19.6, 5.4, 3.6, 20.6, 13.4, 11.6, '#d'), axis='x')
    els.append(B(20.6, 8.6, 6.8, 21.4, 10.2, 8.4, S))
    return G.model({'t': TAR, 's': STEEL, 'w': SPRUCE, 'd': DARK}, els, particle=TAR)


# ------------------------------------------------------------------------------------------------ later additions
def hub_bookcase(G):
    """The Scribe's case against the wall (z = 0): one block wide, two high, four boards of ledgers and rolls."""
    Dk = '#d'
    els = [B(0.0, 0.0, 0.0, 1.2, 31.0, 6.4, Dk), B(14.8, 0.0, 0.0, 16.0, 31.0, 6.4, Dk),
           B(0.0, 0.0, 0.0, 16.0, 31.0, 0.6, '#t'), B(-0.4, 30.0, 0.0, 16.4, 31.4, 6.8, Dk),
           B(0.0, 0.0, 0.0, 16.0, 2.0, 6.4, Dk)]
    rng = random.Random(9192)
    for i, y in enumerate((2.0, 9.4, 16.6, 23.6)):
        if i:
            els.append(B(1.2, y - 0.9, 0.6, 14.8, y, 6.2, Dk))
        if i == 1:                                                   # a board of rolls
            for row in range(2):
                for col in range(5 - row):
                    x = 1.8 + col * 2.6 + row * 1.3
                    els.append(B(x, y + row * 2.2, 0.8, x + 2.3, y + row * 2.2 + 2.3, 5.8, '#p'))
            continue
        x = 1.5
        while x < 14.0:
            w, h = rng.choice((1.3, 1.7, 2.1)), rng.choice((4.6, 5.2, 5.8))
            if x + w > 14.6:
                break
            if rng.random() < 0.86:
                els.append(B(x, y, 1.0, x + w, y + h, 5.4, rng.choice(('#l', '#l', '#c', '#k', '#g'))))
            x += w + 0.15
    return G.model({'d': DARK, 't': TAR, 'l': LEATHER, 'c': REDCLOTH, 'k': 'minecraft:block/gray_terracotta',
                    'g': 'minecraft:block/green_terracotta', 'p': G.NS + 'dgn_roll'}, els, particle=DARK)


def hub_grindstone(G):
    """The bench's grindstone: a stone wheel in a timber frame over its trough, a crank on the axle."""
    T, S = '#t', '#s'
    els = [B(1.0, 0.0, 3.0, 2.6, 9.0, 4.6, T), B(1.0, 0.0, 11.4, 2.6, 9.0, 13.0, T),
           B(13.4, 0.0, 3.0, 15.0, 9.0, 4.6, T), B(13.4, 0.0, 11.4, 15.0, 9.0, 13.0, T),
           B(1.0, 8.0, 3.0, 15.0, 9.4, 4.6, T), B(1.0, 8.0, 11.4, 15.0, 9.4, 13.0, T),
           B(1.0, 2.0, 4.6, 2.4, 3.2, 11.4, T), B(13.6, 2.0, 4.6, 15.0, 3.2, 11.4, T),
           B(3.0, 3.0, 5.4, 13.0, 5.6, 10.6, '#w'), B(3.6, 5.6, 6.0, 12.4, 5.9, 10.0, '#a'),
           B(7.4, 9.4, 2.0, 8.6, 10.6, 15.6, '#i'),
           B(7.2, 6.0, 15.6, 8.8, 10.8, 16.4, '#i'), B(7.2, 6.0, 16.4, 8.8, 7.2, 18.4, T)]
    els += oct(B(6.6, 4.4, 5.0, 9.4, 15.6, 11.0, S), axis='x')
    return G.model({'t': TAR, 's': 'minecraft:block/andesite', 'w': DARK, 'i': G.NS + 'dgn_iron',
                    'a': BLUEICE}, els, particle=TAR)

