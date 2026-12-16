"""The dungeons' family of world props (2026-12-16): everything in the Dungeon Hub and in the rooms of the three
floors that is not masonry. Lamps, bunks, tables, benches, chains, cages, racks, doors and gates, the bones of
those who stayed. gen_world_props.py builds them with the rest (codes 9000..9399 on minecraft:turtle_scute) and
checks them with the same rules; this file only holds their shapes and textures.

Model space as in gen_world_props.py: 16 px = 1 block, every coordinate inside -16..32, element rotations only by
-45/-22.5/0/22.5/45. A prop faces +z. Tall props have their foot at y = -16 (FOOT), low ones at y = 0. Things on a
wall have the wall behind them at z = 0; things under a ceiling hang from y = 16.

Robb, 2026-12-16: furniture and objects are never built from blocks, always props; many and clean, but never so
many that anything lags. So one prop is one thing with all that lies on it (a laid table is one model), nearly
every one of them static, and none uses more boxes than its silhouette needs.
"""
import math
import random

from gen_hub_props import box, face_box, tiled

IRON_V = 'minecraft:block/polished_blackstone'
STEEL = 'minecraft:block/iron_block'
DARK = 'minecraft:block/dark_oak_planks'
TAR = 'minecraft:block/stripped_dark_oak_log'
SPRUCE = 'minecraft:block/stripped_spruce_log'
PLANK = 'minecraft:block/spruce_planks'
DEEP = 'minecraft:block/polished_deepslate'
DEEPBRICK = 'minecraft:block/deepslate_bricks'
TUFF = 'minecraft:block/polished_tuff'
TUFFBRICK = 'minecraft:block/tuff_bricks'
COAL = 'minecraft:block/coal_block'
CLOTH = 'minecraft:block/gray_wool'
WAX = 'minecraft:block/calcite'

_NAMES = (
    # light
    'dgn_lamp_hang', 'dgn_lamp_wall', 'dgn_brazier', 'dgn_candles',
    # the prison's furniture
    'dgn_bunk', 'dgn_bunk_torn', 'dgn_table', 'dgn_bench', 'dgn_stool', 'dgn_bucket', 'dgn_straw',
    # iron
    'dgn_shackles', 'dgn_chains_hang', 'dgn_cage', 'dgn_rack', 'dgn_keyboard', 'dgn_winch', 'dgn_stocks',
    # the dead
    'dgn_skeleton', 'dgn_bones',
    # stores
    'dgn_crates', 'dgn_casks', 'dgn_sacks', 'dgn_barricade',
    # the keepers' things
    'dgn_desk', 'dgn_notice',
    # doors and gates (three blocks wide in the model; set with scale 5/3 into a door mouth)
    'dgn_door', 'dgn_portcullis',
)
CODES = {name: 9000 + i for i, name in enumerate(_NAMES)}
FOOT = {'dgn_door': -16, 'dgn_portcullis': -16, 'dgn_cage': -16}

# The family grows in parts, each with its own block of codes (so parts can be written side by side): a module
# with BASE, ROOM, _NAMES, FOOT, an optional paint(G) and one function per name, using this file's helpers.
PARTS = ('dungeon_props_s', 'dungeon_props_m', 'dungeon_props_l', 'dungeon_props_h', 'dungeon_props_f2',
         'dungeon_props_f3')
_parts = []
for _p in PARTS:
    _m = __import__(_p)
    assert len(_m._NAMES) <= _m.ROOM, '%s has more models than its block of codes' % _p
    _parts.append(_m)
    CODES.update({name: _m.BASE + i for i, name in enumerate(_m._NAMES)})
    FOOT.update(_m.FOOT)
assert len(set(CODES.values())) == len(CODES), 'two dungeon props share a code'
_all = list(_NAMES) + [n for _m in _parts for n in _m._NAMES]
assert len(set(_all)) == len(_all), 'two dungeon props share a name: %s' % sorted(n for n in set(_all) if _all.count(n) > 1)
SEAT_TOP = 8.6


# ----------------------------------------------------------------------------------------------------- helpers
def B(x0, y0, z0, x1, y1, z1, tex, r=None, uv=None, shade=True):
    return box([round(x0, 3), round(y0, 3), round(z0, 3)], [round(x1, 3), round(y1, 3), round(z1, 3)], tex, rot=r,
               uv=uv, shade=shade)


def R(angle, axis, x, y, z):
    return {'angle': angle, 'axis': axis, 'origin': [x, y, z]}


def oct(e, axis='y'):
    """A square piece and its twin turned by 45 degrees: eight sides for two boxes."""
    f, t = e['from'], e['to']
    c = dict(e, faces={k: dict(v) for k, v in e['faces'].items()})
    c['rotation'] = {'angle': 45, 'axis': axis, 'origin': [(f[i] + t[i]) / 2.0 for i in range(3)]}
    return [e, c]


def tilt(els, r):
    for e in els:
        if 'rotation' not in e:
            e['rotation'] = dict(r)
    return els


def links(x, z, y0, y1, tex, k=1.0):
    """A chain hanging straight: flat links by turns across x and across z."""
    out = []
    n = max(1, int(round((y1 - y0) / (2.4 * k))))
    step = (y1 - y0) / n
    for i in range(n):
        a, b = max(y0, y0 + i * step - 0.3 * k), min(y1, y0 + (i + 1) * step + 0.3 * k)
        if i % 2:
            out.append(B(x - 0.9 * k, a, z - 0.3 * k, x + 0.9 * k, b, z + 0.3 * k, tex))
        else:
            out.append(B(x - 0.3 * k, a, z - 0.9 * k, x + 0.3 * k, b, z + 0.9 * k, tex))
    return out


def cage_lamp(cx, cz, top, k=1.0):
    """The prison's lamp: a dish, a fat tallow flame behind eight iron bars, a cap with a ring. `top` is the ring's
    top. Returns (elements, centre of the flame)."""
    I, F = '#i', '#f'
    h = 6.4 * k
    cap0 = top - 1.2 * k - 1.6 * k
    g1 = cap0
    g0 = g1 - h
    els = [B(cx - 0.6 * k, top - 1.2 * k, cz - 0.25 * k, cx + 0.6 * k, top, cz + 0.25 * k, I)]
    els += oct(B(cx - 3.0 * k, cap0, cz - 3.0 * k, cx + 3.0 * k, cap0 + 0.8 * k, cz + 3.0 * k, I))
    els += oct(B(cx - 1.9 * k, cap0 + 0.8 * k, cz - 1.9 * k, cx + 1.9 * k, cap0 + 1.6 * k, cz + 1.9 * k, I))
    core = B(cx - 1.7 * k, g0 + 0.4 * k, cz - 1.7 * k, cx + 1.7 * k, g1 - 0.9 * k, cz + 1.7 * k, F, shade=False)
    els.append(core)
    for (dx, dz) in ((-2.6, -2.6), (2.6, -2.6), (-2.6, 2.6), (2.6, 2.6)):
        els.append(B(cx + dx * k - 0.3 * k, g0, cz + dz * k - 0.3 * k, cx + dx * k + 0.3 * k, g1, cz + dz * k + 0.3 * k, I))
    for (dx, dz) in ((0, -3.2), (0, 3.2), (-3.2, 0), (3.2, 0)):
        els.append(B(cx + dx * k - 0.3 * k, g0, cz + dz * k - 0.3 * k, cx + dx * k + 0.3 * k, g1, cz + dz * k + 0.3 * k, I))
    els += oct(B(cx - 3.0 * k, g0 - 0.7 * k, cz - 3.0 * k, cx + 3.0 * k, g0, cz + 3.0 * k, I))
    els.append(B(cx - 1.0 * k, g0 - 1.5 * k, cz - 1.0 * k, cx + 1.0 * k, g0 - 0.7 * k, cz + 1.0 * k, I))
    return els, (cx, (g0 + g1) / 2.0, cz)


def crate(x0, y0, z0, sx, sy, sz, plank='#p', frame='#d', r=None):
    x1, y1, z1 = x0 + sx, y0 + sy, z0 + sz
    els = [B(x0, y0, z0, x1, y1, z1, plank)]
    for (x, z) in ((x0 - 0.3, z0 - 0.3), (x1 - 0.9, z0 - 0.3), (x0 - 0.3, z1 - 0.9), (x1 - 0.9, z1 - 0.9)):
        els.append(B(x, y0, z, x + 1.2, y1 + 0.2, z + 1.2, frame))
    els += [B(x0 - 0.3, y1 - 1.0, z0 - 0.3, x1 + 0.3, y1 + 0.2, z0 + 0.9, frame),
            B(x0 - 0.3, y1 - 1.0, z1 - 0.9, x1 + 0.3, y1 + 0.2, z1 + 0.3, frame)]
    if r:
        tilt(els, r)
    return els


def cask(x, z, r, y0, h, stave='#p', hoop='#i'):
    els = oct(B(x - r, y0, z - r, x + r, y0 + h, z + r, stave))
    for y in (y0 + h * 0.16, y0 + h * 0.74):
        els += oct(B(x - r - 0.3, y, z - r - 0.3, x + r + 0.3, y + h * 0.09, z + r + 0.3, hoop))
    return els


def skull(x, y, z, tex='#b', r=None):
    els = [B(x - 1.9, y, z - 2.0, x + 1.9, y + 3.2, z + 2.0, tex), B(x - 1.3, y - 1.0, z - 0.2, x + 1.3, y + 0.2, z + 2.0, tex),
           B(x - 1.3, y + 1.2, z + 2.0, x - 0.3, y + 2.2, z + 2.1, '#k'), B(x + 0.3, y + 1.2, z + 2.0, x + 1.3, y + 2.2, z + 2.1, '#k')]
    if r:
        tilt(els, r)
    return els


# ---------------------------------------------------------------------------------------------------- textures
def paint(G):
    """The family's own textures: old iron and rust, the lamps' tallow flame, embers, foul straw, sackcloth, bone,
    parchment, a struck-out roll."""
    def iron(x, y):
        base = G._mix((58, 56, 62), (40, 39, 44), ((x * 5 + y * 3) % 7) / 7.0)
        if (x * 7 + y * 13) % 23 == 0:
            base = (104, 64, 42)
        if (x * 3 + y * 11) % 31 == 0:
            base = (84, 82, 90)
        return base
    G._paint('dgn_iron', 9000, 5, iron)

    def rust(x, y):
        base = G._mix((120, 70, 42), (84, 50, 34), ((x * 3 + y * 7) % 9) / 9.0)
        if (x + y * 3) % 8 == 0:
            base = (62, 58, 62)
        return base
    G._paint('dgn_rust', 9001, 6, rust)

    def flame(x, y):
        d = math.hypot(x - 7.5, y - 8.5) / 9.0
        return G._mix((255, 236, 170), (240, 138, 44), min(1.0, d * 1.25))
    G._paint('dgn_flame', 9002, 3, flame)

    def embers(x, y):
        if (x * 7 + y * 5) % 9 in (0, 1) or (x + y * 3) % 11 == 0:
            return G._mix((255, 190, 80), (236, 96, 30), ((x + y) % 4) / 4.0)
        return G._mix((70, 34, 26), (34, 24, 24), ((x * 3 + y) % 5) / 5.0)
    G._paint('dgn_embers', 9003, 5, embers)

    def straw(x, y):
        base = (150, 124, 62)
        if (x * 3 + y) % 7 == 0:
            base = (112, 90, 44)
        if (x + y * 5) % 11 == 0:
            base = (176, 150, 84)
        if (x * 5 + y * 7) % 13 == 0:
            base = (86, 78, 50)
        return base
    G._paint('dgn_straw', 9004, 7, straw)

    def sack(x, y):
        base = (142, 122, 92) if (x + y) % 2 else (124, 106, 80)
        if y % 6 == 5:
            base = G._mix(base, (86, 72, 54), 0.5)
        return base
    G._paint('dgn_sack', 9005, 5, sack)

    def bone(x, y):
        base = G._mix((226, 218, 192), (196, 186, 158), ((x * 3 + y * 5) % 7) / 7.0)
        if (x * 7 + y * 3) % 19 == 0:
            base = (160, 150, 126)
        return base
    G._paint('dgn_bone', 9006, 4, bone)
    G._paint('dgn_socket', 9007, 2, lambda x, y: (26, 22, 24))

    def parchment(x, y):
        base = G._mix((216, 198, 152), (196, 176, 130), ((x + y * 3) % 5) / 5.0)
        if y in (3, 6, 9, 12) and 2 <= x <= 13 and (x * 5 + y) % 7:
            base = (70, 54, 40)
        if y in (6, 9) and 2 <= x <= 13:
            base = G._mix(base, (130, 36, 30), 0.75)             # names struck out in red
        return base
    G._paint('dgn_roll', 9008, 4, parchment)

    def blanket(x, y):
        base = (86, 92, 84) if y % 4 < 2 else (72, 78, 72)
        if x in (2, 13):
            base = (58, 62, 58)
        return base
    G._paint('dgn_blanket', 9009, 4, blanket)

    def slop(x, y):
        return G._mix((96, 100, 72), (72, 78, 56), ((x * 3 + y * 5) % 6) / 6.0)
    G._paint('dgn_slop', 9010, 4, slop)


# ------------------------------------------------------------------------------------------------------- light
def dgn_lamp_hang(G):
    """The prison's cage lamp on five links of chain. It hangs in its cell from a rib, a beam or a vault."""
    els, centre = cage_lamp(8.0, 8.0, 10.4, k=1.15)
    els += links(8.0, 8.0, 10.4, 16.0, '#i')
    return G.model({'i': G.NS + 'dgn_iron', 'f': G.NS + 'dgn_flame'}, els, particle=G.NS + 'dgn_iron'), [centre]


def dgn_lamp_wall(G):
    """A cage lamp on a forged bracket: a back plate on the wall (z = 0), an arm with a scroll, the lamp under it."""
    I = '#i'
    els = [B(6.6, 3.0, 0.0, 9.4, 14.0, 0.8, I), B(7.3, 11.4, 0.8, 8.7, 12.8, 8.4, I),
           B(7.4, 6.0, 0.8, 8.6, 7.2, 6.8, I, r=R(45, 'x', 8.0, 6.6, 0.8)),
           B(7.2, 10.4, 7.6, 8.8, 13.4, 9.0, I)]
    lan, centre = cage_lamp(8.0, 7.2, 11.4, k=0.95)
    els += lan
    return G.model({'i': G.NS + 'dgn_iron', 'f': G.NS + 'dgn_flame'}, els, particle=G.NS + 'dgn_iron'), [centre]


def dgn_brazier(G):
    """A fire basket on three forged legs, coals heaped in it. A block and a quarter high."""
    I, E = '#i', '#e'
    els = [B(7.3, 0.0, 2.0, 8.7, 11.0, 3.4, I, r=R(-22.5, 'x', 8.0, 11.0, 2.7)),
           B(2.0, 0.0, 10.2, 3.4, 11.0, 11.6, I, r=R(-22.5, 'z', 2.7, 11.0, 10.9)),
           B(12.6, 0.0, 10.2, 14.0, 11.0, 11.6, I, r=R(22.5, 'z', 13.3, 11.0, 10.9))]
    els += oct(B(3.4, 10.6, 3.4, 12.6, 11.6, 12.6, I))
    for k in range(4):
        a = 3.0 + k * 3.0
        els += [B(a, 11.6, 2.8, a + 1.0, 17.0, 3.8, I), B(a, 11.6, 12.2, a + 1.0, 17.0, 13.2, I),
                B(2.8, 11.6, a, 3.8, 17.0, a + 1.0, I), B(12.2, 11.6, a, 13.2, 17.0, a + 1.0, I)]
    els += [B(2.6, 17.0, 2.6, 13.4, 18.0, 3.8, I), B(2.6, 17.0, 12.2, 13.4, 18.0, 13.4, I),
            B(2.6, 17.0, 3.8, 3.8, 18.0, 12.2, I), B(12.2, 17.0, 3.8, 13.4, 18.0, 12.2, I)]
    els.append(B(3.8, 11.6, 3.8, 12.2, 15.6, 12.2, E, shade=False))
    rng = random.Random(9002)
    coals = G._lumps(rng, 3.8, 12.2, 3.8, 12.2, 15.6, 19.4, 10, (E, E, '#c'), size=(2.0, 3.2))
    for e in coals:
        e['shade'] = False
    els += coals
    return G.model({'i': G.NS + 'dgn_iron', 'e': G.NS + 'dgn_embers', 'c': COAL}, els,
                   particle=G.NS + 'dgn_iron'), [(8.0, 18.0, 8.0)]


def dgn_candles(G):
    """Tallow stubs burnt down on an iron pricket stand, wax run over its dish."""
    I, Wx, F = '#i', '#w', '#f'
    els = oct(B(5.0, 0.0, 5.0, 11.0, 0.8, 11.0, I)) + [B(7.4, 0.8, 7.4, 8.6, 9.0, 8.6, I)]
    els += oct(B(3.6, 9.0, 3.6, 12.4, 9.8, 12.4, I))
    for (x, z, h) in ((8.0, 8.0, 5.0), (5.6, 9.4, 3.2), (10.4, 6.8, 2.2), (9.8, 10.6, 3.8)):
        els.append(B(x - 0.9, 9.8, z - 0.9, x + 0.9, 9.8 + h, z + 0.9, Wx))
        els.append(B(x - 0.5, 9.8 + h, z - 0.5, x + 0.5, 9.8 + h + 1.5, z + 0.5, F, shade=False))
    els.append(B(4.4, 9.8, 6.0, 6.4, 10.2, 8.4, Wx))
    return G.model({'i': G.NS + 'dgn_iron', 'w': WAX, 'f': G.NS + 'dgn_flame'}, els,
                   particle=G.NS + 'dgn_iron'), [(8.0, 15.0, 8.0)]


# --------------------------------------------------------------------------------------------------- furniture
def _bunk(G):
    """A plank bunk two blocks long on an iron frame: a straw pallet, a blanket thrown back."""
    I, P, S, Bl = '#i', '#p', '#s', '#b'
    els = []
    for x in (-7.0, 21.6):
        els += [B(x, 0.0, 2.2, x + 1.4, 7.0, 3.6, I), B(x, 0.0, 12.4, x + 1.4, 7.0, 13.8, I)]
    els += tiled([-7.4, 5.0, 2.0], [23.4, 6.2, 14.0], P)
    els += [B(-7.4, 5.0, 1.6, 23.4, 7.2, 2.2, I), B(-7.4, 5.0, 13.8, 23.4, 7.2, 14.4, I)]
    els += tiled([-6.4, 6.2, 2.8], [22.4, 7.8, 13.2], S)
    els += [B(-6.0, 7.8, 3.4, -1.0, 9.0, 12.6, S)]                      # a bolster
    els += [B(6.0, 7.8, 2.6, 22.6, 8.5, 13.4, Bl), B(4.0, 8.2, 3.0, 9.0, 9.2, 13.0, Bl)]
    return els


def dgn_bunk(G):
    return G.model({'i': G.NS + 'dgn_iron', 'p': DARK, 's': G.NS + 'dgn_straw', 'b': G.NS + 'dgn_blanket'},
                   _bunk(G), particle=DARK)


def dgn_bunk_torn(G):
    """A bunk thrown on its side, the pallet burst."""
    I, P, S = '#i', '#p', '#s'
    els = tiled([-7.4, 0.0, 6.0], [23.4, 12.0, 7.2], P)
    els = tilt(els, R(-22.5, 'x', 8.0, 0.0, 6.6))
    els += [B(-7.0, 0.0, 2.0, -5.6, 1.4, 9.0, I), B(21.6, 0.0, 2.0, 23.0, 1.4, 9.0, I),
            B(-7.0, 10.0, 0.2, -5.6, 11.4, 6.4, I, r=R(-22.5, 'x', 8.0, 0.0, 6.6)),
            B(21.6, 10.0, 0.2, 23.0, 11.4, 6.4, I, r=R(-22.5, 'x', 8.0, 0.0, 6.6))]
    rng = random.Random(9005)
    els += G._lumps(rng, -4.0, 20.0, 7.6, 15.6, 0.0, 3.4, 9, (S,), size=(3.0, 5.0))
    return G.model({'i': G.NS + 'dgn_iron', 'p': DARK, 's': G.NS + 'dgn_straw'}, els, particle=DARK)


def dgn_table(G):
    """A mess table two blocks long on trestles: tin bowls, a jug, a heel of bread, a knife left standing."""
    P, D, T, S = '#p', '#d', '#t', '#s'
    els = tiled([-7.0, 9.6, 2.4], [23.0, 11.0, 13.6], P)
    for x in (-4.0, 18.0):
        els += [B(x, 0.0, 3.4, x + 2.0, 9.6, 5.0, D, r=R(22.5, 'x', x + 1.0, 9.6, 4.2)),
                B(x, 0.0, 11.0, x + 2.0, 9.6, 12.6, D, r=R(-22.5, 'x', x + 1.0, 9.6, 11.8)),
                B(x - 0.2, 8.4, 2.8, x + 2.2, 9.6, 13.2, D)]
    els.append(B(-2.0, 4.2, 7.4, 18.0, 5.4, 8.6, D))
    for (x, z) in ((-2.6, 5.4), (5.0, 10.4), (13.0, 5.0), (19.0, 10.0)):
        els += oct(B(x - 1.7, 11.0, z - 1.7, x + 1.7, 12.0, z + 1.7, T))
        els.append(B(x - 1.1, 11.6, z - 1.1, x + 1.1, 12.1, z + 1.1, S))
    els += oct(B(8.0, 11.0, 6.2, 11.0, 15.0, 9.2, T)) + [B(11.0, 12.2, 7.2, 12.2, 14.0, 8.2, T)]
    els += [B(0.6, 11.0, 9.6, 3.6, 12.6, 12.0, '#b'), B(15.6, 11.0, 8.4, 16.0, 14.4, 8.8, T),
            B(15.3, 14.4, 8.1, 16.3, 15.6, 9.1, D)]
    return G.model({'p': PLANK, 'd': TAR, 't': STEEL, 's': G.NS + 'dgn_slop', 'b': 'minecraft:block/mushroom_stem'},
                   els, particle=PLANK)


def dgn_bench(G):
    """A plank bench two blocks long."""
    P, D = '#p', '#d'
    els = tiled([-7.0, 6.6, 4.6], [23.0, SEAT_TOP, 11.4], P)
    for x in (-4.6, 18.6):
        els += [B(x, 0.0, 5.0, x + 2.0, 6.6, 6.4, D), B(x, 0.0, 9.6, x + 2.0, 6.6, 11.0, D),
                B(x + 0.3, 3.0, 6.4, x + 1.7, 4.2, 9.6, D)]
    els.append(B(-2.6, 3.2, 7.4, 18.6, 4.2, 8.6, D))
    return G.model({'p': PLANK, 'd': TAR}, els, particle=PLANK)


def dgn_stool(G):
    P, D = '#p', '#d'
    els = oct(B(4.4, 6.4, 4.4, 11.6, 7.8, 11.6, P))
    for (x, z, ax, a) in ((5.0, 5.0, 'x', 22.5), (11.0, 5.0, 'x', 22.5), (8.0, 11.2, 'x', -22.5)):
        els.append(B(x - 0.7, 0.0, z - 0.7, x + 0.7, 6.6, z + 0.7, D, r=R(a, ax, x, 6.6, z)))
    return G.model({'p': PLANK, 'd': TAR}, els, particle=PLANK)


def dgn_bucket(G):
    """A slop bucket of staves with a rope handle."""
    els = oct(B(4.6, 0.0, 4.6, 11.4, 7.0, 11.4, '#p'))
    els += oct(B(4.3, 1.2, 4.3, 11.7, 2.0, 11.7, '#i')) + oct(B(4.3, 5.2, 4.3, 11.7, 6.0, 11.7, '#i'))
    els += [B(5.4, 6.2, 5.4, 10.6, 6.6, 10.6, '#s'), B(4.2, 6.0, 7.6, 4.8, 10.4, 8.4, '#i'),
            B(11.2, 6.0, 7.6, 11.8, 10.4, 8.4, '#i'), B(4.2, 10.0, 7.6, 11.8, 10.6, 8.4, '#i')]
    return G.model({'p': PLANK, 'i': G.NS + 'dgn_iron', 's': G.NS + 'dgn_slop'}, els, particle=PLANK)


def dgn_straw(G):
    """Foul straw raked into a corner."""
    rng = random.Random(9010)
    els = [B(0.0, 0.0, 0.0, 16.0, 1.2, 16.0, '#s')]
    els += G._lumps(rng, 0.0, 16.0, 0.0, 16.0, 0.6, 4.6, 12, ('#s',), size=(3.4, 6.0))
    return G.model({'s': G.NS + 'dgn_straw'}, els, particle=G.NS + 'dgn_straw')


# -------------------------------------------------------------------------------------------------------- iron
def dgn_shackles(G):
    """A ring bolted to the wall (z = 0), two chains, the manacles lying open on the floor."""
    I, Rr = '#i', '#r'
    els = [B(5.6, 16.0, 0.0, 10.4, 20.8, 0.8, I), B(7.0, 17.4, 0.8, 9.0, 19.4, 2.6, Rr)]
    els += links(6.4, 2.0, 2.0, 17.6, I, k=0.8) + links(9.8, 2.2, 6.4, 17.6, I, k=0.8)
    els += [B(4.6, 0.0, 2.0, 8.2, 1.4, 5.6, Rr), B(5.4, 0.0, 2.8, 7.4, 1.5, 4.8, '#k'),
            B(8.4, 4.6, 1.0, 11.6, 6.4, 3.6, Rr)]
    return G.model({'i': G.NS + 'dgn_iron', 'r': G.NS + 'dgn_rust', 'k': G.NS + 'dgn_socket'}, els,
                   particle=G.NS + 'dgn_iron')


def dgn_chains_hang(G):
    """Three chains from the ceiling (y = 16), one with a hook, all of different lengths."""
    I = '#i'
    els = links(4.0, 6.0, -8.0, 16.0, I) + links(10.6, 9.6, -2.0, 16.0, I) + links(7.0, 12.0, 4.0, 16.0, I)
    els += [B(3.4, -10.6, 5.4, 4.6, -8.0, 6.6, I), B(3.4, -11.4, 5.4, 6.6, -10.6, 6.6, I),
            B(5.8, -10.6, 5.4, 6.6, -9.4, 6.6, I)]
    return G.model({'i': G.NS + 'dgn_iron'}, els, particle=G.NS + 'dgn_iron')


def dgn_cage(G):
    """A hanging cage for one, its floor a grid, what is left of the last one still in it. Hangs from y = 32."""
    I, Rr = '#i', '#r'
    els = links(8.0, 8.0, 22.0, 32.0, I, k=1.3)
    els += oct(B(1.6, 20.6, 1.6, 14.4, 22.0, 14.4, Rr))
    els += oct(B(1.6, -8.0, 1.6, 14.4, -6.8, 14.4, Rr))
    els += oct(B(1.4, 6.0, 1.4, 14.6, 7.0, 14.6, I))
    for (x, z) in ((2.0, 2.0), (14.0, 2.0), (2.0, 14.0), (14.0, 14.0), (8.0, 0.8), (8.0, 15.2), (0.8, 8.0), (15.2, 8.0)):
        els += tiled([x - 0.45, -6.8, z - 0.45], [x + 0.45, 20.6, z + 0.45], I)
    els += skull(8.6, -5.6, 7.0, r=R(22.5, 'y', 8.6, -5.6, 7.0))
    els += [B(4.0, -6.8, 9.4, 11.0, -5.9, 10.4, '#b', r=R(22.5, 'y', 8.0, -6.8, 10.0)),
            B(5.0, -6.8, 4.0, 6.0, -5.9, 10.0, '#b')]
    return G.model({'i': G.NS + 'dgn_iron', 'r': G.NS + 'dgn_rust', 'b': G.NS + 'dgn_bone',
                    'k': G.NS + 'dgn_socket'}, els, particle=G.NS + 'dgn_iron')


def dgn_rack(G):
    """The turnkeys' rack on the wall (z = 0): two rails, three bills and a row of truncheons."""
    D, I, S = '#d', '#i', '#s'
    els = tiled([-6.0, 4.0, 0.0], [22.0, 5.6, 1.4], D) + tiled([-6.0, 19.0, 0.0], [22.0, 20.6, 1.4], D)
    for x in (-3.0, 3.6, 10.2):
        els += tiled([x, 0.0, 1.4], [x + 1.2, 27.0, 2.6], D)
        els += [B(x - 0.4, 27.0, 1.5, x + 1.6, 31.6, 2.5, S), B(x + 1.6, 26.0, 1.6, x + 3.8, 29.0, 2.4, S)]
    for x in (15.0, 17.6, 20.2):
        els += [B(x, 5.6, 1.4, x + 1.4, 17.0, 2.8, D), B(x - 0.2, 14.0, 1.2, x + 1.6, 17.6, 3.0, I)]
    return G.model({'d': TAR, 'i': G.NS + 'dgn_iron', 's': STEEL}, els, particle=TAR)


def dgn_keyboard(G):
    """The board of keys on the wall (z = 0): rows of hooks, most rings still on them."""
    D, I, K = '#d', '#i', '#k'
    els = [B(0.0, 3.0, 0.0, 16.0, 15.0, 1.0, D), B(-0.6, 2.4, 0.0, 16.6, 3.2, 1.3, I), B(-0.6, 14.8, 0.0, 16.6, 15.6, 1.3, I)]
    rng = random.Random(9015)
    for row, y in enumerate((12.0, 8.0)):
        for i in range(5):
            x = 1.8 + i * 3.1
            els.append(B(x, y, 1.0, x + 0.6, y + 0.6, 2.0, I))
            if rng.random() < 0.72:
                els += [B(x - 0.6, y - 2.2, 1.3, x + 1.2, y - 0.2, 1.7, K), B(x, y - 3.6, 1.35, x + 0.6, y - 2.0, 1.65, K)]
    return G.model({'d': DARK, 'i': G.NS + 'dgn_iron', 'k': 'minecraft:block/raw_gold_block'}, els, particle=DARK)


def dgn_winch(G):
    """A windlass in an oak frame: the drum wound with chain, a crank with four spokes."""
    D, I = '#d', '#i'
    els = [B(0.4, 0.0, 2.0, 2.4, 12.0, 14.0, D), B(13.6, 0.0, 2.0, 15.6, 12.0, 14.0, D),
           B(0.0, 0.0, 1.0, 16.0, 1.6, 3.0, D), B(0.0, 0.0, 13.0, 16.0, 1.6, 15.0, D)]
    drum = B(2.4, 5.4, 5.4, 13.6, 10.6, 10.6, D)
    els += oct(drum, 'x')
    els += oct(B(4.0, 4.8, 4.8, 12.0, 11.2, 11.2, I), 'x')
    els += [B(15.6, 7.4, 7.4, 17.6, 8.6, 8.6, I), B(17.0, 2.6, 7.5, 18.0, 13.4, 8.5, I),
            B(17.0, 7.5, 2.6, 18.0, 8.5, 13.4, I)]
    els += links(8.0, 8.0, 11.0, 16.0, I)
    return G.model({'d': TAR, 'i': G.NS + 'dgn_iron'}, els, particle=TAR)


def dgn_stocks(G):
    """The stocks: two posts, the boards with their three holes, the top one thrown open."""
    D, I = '#d', '#i'
    els = [B(-5.0, 0.0, 6.6, -2.6, 17.0, 9.4, D), B(18.6, 0.0, 6.6, 21.0, 17.0, 9.4, D)]
    els += tiled([-2.6, 7.0, 7.2], [18.6, 11.4, 8.8], D)
    els += tilt(tiled([-2.6, 11.4, 7.2], [18.6, 15.8, 8.8], D), R(22.5, 'z', -2.6, 11.4, 8.0))
    for x in (1.4, 7.0, 12.6):
        els.append(B(x, 10.2, 7.0, x + 2.6, 11.5, 9.0, '#k'))
    els += [B(-3.0, 10.6, 6.2, -2.2, 12.2, 9.8, I), B(18.2, 9.0, 6.2, 19.0, 11.0, 9.8, I)]
    return G.model({'d': TAR, 'i': G.NS + 'dgn_iron', 'k': G.NS + 'dgn_socket'}, els, particle=TAR)


# ---------------------------------------------------------------------------------------------------- the dead
def dgn_skeleton(G):
    """One of the Nameless, sat down against the wall (z = 0) and never got up: skull fallen forward, ribs, the
    legs out along the floor, a tin cup by the hand."""
    Bn = '#b'
    els = [B(5.4, 0.0, 1.0, 10.6, 2.0, 4.0, Bn)]                                              # the hips
    els += [B(7.4, 2.0, 1.4, 8.6, 9.0, 2.6, Bn)]                                              # the spine
    for y in (4.0, 5.8, 7.6):
        els.append(B(5.0, y, 1.2, 11.0, y + 0.9, 4.2, Bn))
    els += skull(8.0, 9.4, 3.0, r=R(22.5, 'x', 8.0, 9.4, 3.0))
    els += [B(5.2, 0.0, 4.0, 6.6, 1.3, 13.0, Bn), B(9.4, 0.0, 4.0, 10.8, 1.3, 11.0, Bn),
            B(9.2, 0.0, 11.0, 11.0, 1.3, 12.2, Bn, r=R(45, 'y', 10.1, 0.0, 11.0)),
            B(3.4, 0.0, 2.0, 4.6, 8.4, 3.2, Bn, r=R(22.5, 'z', 4.0, 8.4, 2.6)),
            B(11.4, 3.0, 2.0, 12.6, 8.4, 3.2, Bn), B(11.4, 2.0, 2.0, 12.6, 3.2, 7.0, Bn)]
    els += oct(B(12.2, 0.0, 7.4, 14.6, 2.4, 9.8, '#t'))
    return G.model({'b': G.NS + 'dgn_bone', 'k': G.NS + 'dgn_socket', 't': STEEL}, els, particle=G.NS + 'dgn_bone')


def dgn_bones(G):
    """A heap of bones swept together, two skulls on it."""
    rng = random.Random(9019)
    els = []
    for _ in range(12):
        x, z = rng.uniform(2.0, 12.0), rng.uniform(2.0, 12.0)
        ln = rng.uniform(4.0, 8.0)
        els.append(B(x, rng.uniform(0.0, 2.4), z, x + ln, rng.uniform(0.0, 2.4) + 1.0, z + 1.0, '#b',
                     r=R(rng.choice((0, 22.5, -22.5, 45, -45)), 'y', round(x, 2), 0.0, round(z, 2))))
    for e in els:
        e['to'][1] = round(e['from'][1] + 1.0, 3)
    els += skull(6.0, 3.0, 7.0, r=R(-22.5, 'y', 6.0, 3.0, 7.0)) + skull(11.0, 1.2, 10.4, r=R(45, 'y', 11.0, 1.2, 10.4))
    return G.model({'b': G.NS + 'dgn_bone', 'k': G.NS + 'dgn_socket'}, els, particle=G.NS + 'dgn_bone')


# ------------------------------------------------------------------------------------------------------ stores
def dgn_crates(G):
    """Three packing cases, the top one askew."""
    els = crate(0.4, 0.0, 1.0, 9.0, 8.4, 9.0) + crate(8.0, 0.0, 6.4, 7.6, 7.0, 8.0)
    els += crate(2.0, 8.6, 2.4, 7.6, 6.6, 7.6, r=R(22.5, 'y', 5.8, 8.6, 6.2))
    return G.model({'p': PLANK, 'd': TAR}, els, particle=PLANK)


def dgn_casks(G):
    """Two casks standing, a small one on its side before them."""
    els = cask(4.6, 5.0, 4.2, 0.0, 11.0) + cask(11.6, 9.4, 3.9, 0.0, 10.2)
    els += oct(B(2.0, 0.4, 11.0, 8.4, 5.6, 16.2, '#p'), 'x')
    els += oct(B(3.0, 0.1, 10.7, 3.8, 5.9, 16.5, '#i'), 'x') + oct(B(6.6, 0.1, 10.7, 7.4, 5.9, 16.5, '#i'), 'x')
    return G.model({'p': PLANK, 'i': G.NS + 'dgn_iron'}, els, particle=PLANK)


def dgn_sacks(G):
    """Meal sacks slumped against one another, one split."""
    S = '#s'
    els = [B(1.0, 0.0, 2.0, 8.0, 8.0, 8.4, S, r=R(-22.5, 'z', 4.5, 0.0, 5.0)),
           B(7.6, 0.0, 3.0, 14.6, 9.4, 9.6, S), B(4.0, 0.0, 8.6, 12.4, 5.0, 14.6, S, r=R(22.5, 'y', 8.0, 0.0, 11.6)),
           B(9.6, 9.4, 5.0, 12.6, 10.8, 7.6, S), B(1.0, 0.0, 12.0, 5.0, 1.0, 15.6, '#m')]
    return G.model({'s': G.NS + 'dgn_sack', 'm': 'minecraft:block/birch_planks'}, els, particle=G.NS + 'dgn_sack')


def dgn_barricade(G):
    """What the Nameless threw across the hall the night the doors gave: a bunk on end, a table on its side,
    benches, a pike rammed through. Two blocks wide, shoulder high."""
    P, D, I, S = '#p', '#d', '#i', '#s'
    els = tilt(tiled([-7.0, 0.0, 6.0], [10.0, 13.0, 7.4], P), R(-22.5, 'x', 2.0, 0.0, 6.7))
    els += tilt(tiled([6.0, 0.0, 8.0], [23.0, 11.0, 9.4], D), R(22.5, 'x', 14.0, 0.0, 8.7))
    els += [B(-6.0, 0.0, 10.0, 6.0, 2.0, 12.0, D, r=R(22.5, 'y', 0.0, 0.0, 11.0)),
            B(8.0, 0.0, 3.0, 20.0, 2.4, 5.4, P, r=R(-22.5, 'y', 14.0, 0.0, 4.2)),
            B(1.0, 10.0, 5.0, 2.4, 12.0, 12.0, I), B(14.0, 8.4, 6.6, 15.4, 10.4, 12.6, I)]
    els += tilt(tiled([6.6, 2.0, 7.0], [7.8, 22.0, 8.2], D), R(22.5, 'z', 7.2, 2.0, 7.6))
    els.append(B(5.9, 21.0, 7.1, 8.5, 25.0, 8.1, S, r=R(22.5, 'z', 7.2, 2.0, 7.6)))
    els += crate(15.0, 0.0, 9.6, 7.0, 6.4, 6.0, plank=P, frame=D)
    return G.model({'p': PLANK, 'd': TAR, 'i': G.NS + 'dgn_iron', 's': STEEL}, els, particle=PLANK)


# ------------------------------------------------------------------------------------------- the keepers' things
def dgn_desk(G):
    """A standing desk of dark oak: the roll lies open on its slope, names struck out line by line; an ink horn,
    a quill, a seal press."""
    D, T = '#d', '#t'
    els = [B(1.0, 0.0, 3.0, 3.0, 13.0, 5.0, T), B(13.0, 0.0, 3.0, 15.0, 13.0, 5.0, T),
           B(1.0, 0.0, 11.0, 3.0, 15.0, 13.0, T), B(13.0, 0.0, 11.0, 15.0, 15.0, 13.0, T),
           B(1.4, 4.0, 3.4, 14.6, 5.2, 12.6, D), B(0.6, 12.4, 2.4, 15.4, 13.4, 13.6, D)]
    slope = face_box([0.2, 13.2, 2.0], [15.8, 14.4, 12.6], D, {'up': ('#r', [0, 0, 16, 16])},
                     rot=R(22.5, 'x', 8.0, 13.2, 12.6))
    els.append(slope)
    els += [B(0.2, 15.6, 12.6, 15.8, 17.4, 14.0, T)]
    els += oct(B(11.6, 17.4, 12.4, 13.4, 19.6, 14.2, '#i'))
    els.append(B(12.3, 19.6, 13.1, 12.7, 24.0, 13.5, '#q', r=R(22.5, 'z', 12.5, 19.6, 13.3)))
    els += oct(B(2.4, 17.4, 12.2, 5.0, 20.0, 14.4, '#i'))
    return G.model({'d': DARK, 't': TAR, 'r': G.NS + 'dgn_roll', 'i': G.NS + 'dgn_iron', 'q': WAX}, els,
                   particle=DARK)


def dgn_notice(G):
    """A board on the wall (z = 0) with the roll nailed to it: every name struck through but the last."""
    D = '#d'
    els = [B(0.0, 2.0, 0.0, 16.0, 16.0, 0.9, D), B(-0.6, 1.4, 0.0, 16.6, 2.4, 1.2, '#t'),
           B(-0.6, 15.6, 0.0, 16.6, 16.6, 1.2, '#t')]
    sheet = face_box([2.0, 3.4, 0.9], [14.0, 15.0, 1.1], '#r', {'south': ('#r', [0, 0, 16, 16])})
    els.append(sheet)
    els += [B(7.6, 14.2, 1.1, 8.4, 15.0, 1.5, '#i')]
    return G.model({'d': DARK, 't': TAR, 'r': G.NS + 'dgn_roll', 'i': G.NS + 'dgn_iron'}, els, particle=DARK)


# ----------------------------------------------------------------------------------------------- doors and gates
def dgn_door(G):
    """A prison door shut for good: two leaves of dark oak under iron straps in a forged frame, a bar dropped
    across, the lock plate rusted solid. Three blocks wide and 2.4 high in the model (x -16..32, y -16..22.4):
    scale 5/3 fills a door mouth of five by four. Its back stands on the mouth's plane (z = 8)."""
    D, I, Rr = '#d', '#i', '#r'
    els = tiled([-16.0, -16.0, 7.0], [8.0, 22.4, 8.6], D) + tiled([8.0, -16.0, 7.0], [32.0, 22.4, 8.6], D)
    for y in (-11.0, 1.0, 13.0):
        els += tiled([-16.0, y, 8.6], [7.4, y + 2.4, 9.3], I) + tiled([8.6, y, 8.6], [32.0, y + 2.4, 9.3], I)
        for x in (-13.0, -4.0, 5.0, 11.0, 20.0, 29.0):
            els.append(B(x - 0.6, y + 0.6, 9.3, x + 0.6, y + 1.8, 9.8, Rr))
    els += [B(7.4, -16.0, 8.6, 8.6, 22.4, 9.4, I)]
    els += tiled([-14.0, -4.6, 9.4], [30.0, -2.0, 10.6], D)
    els += [B(-15.0, -6.0, 9.3, -12.0, -0.6, 11.0, I), B(28.0, -6.0, 9.3, 31.0, -0.6, 11.0, I),
            B(9.4, 4.6, 9.3, 14.0, 10.0, 10.0, Rr), B(11.2, 6.0, 10.0, 12.2, 8.0, 10.2, '#k')]
    return G.model({'d': DARK, 'i': G.NS + 'dgn_iron', 'r': G.NS + 'dgn_rust', 'k': G.NS + 'dgn_socket'}, els,
                   particle=DARK)


def dgn_portcullis(G):
    """The prison's gate: a grid of forged bars with spiked feet, three blocks wide and 2.4 high in the model.
    The plugin lifts it into the wall over the mouth when a room is won."""
    I, Rr = '#i', '#r'
    els = []
    for i in range(9):
        x = -15.0 + i * 5.75
        els += tiled([x - 0.8, -14.0, 7.2], [x + 0.8, 22.4, 8.8], I)
        els.append(B(x - 0.5, -16.0, 7.5, x + 0.5, -14.0, 8.5, Rr))
    for y in (-9.0, 0.0, 9.0, 18.0):
        els += tiled([-16.0, y, 7.0], [32.0, y + 1.6, 9.0], I)
    return G.model({'i': G.NS + 'dgn_iron', 'r': G.NS + 'dgn_rust'}, els, particle=G.NS + 'dgn_iron')


# -------------------------------------------------------------------------------------------------------- build
def build(G):
    paint(G)
    built, lights = {}, {}
    todo = [(globals()[name], name) for name in _NAMES]
    for part in _parts:
        if hasattr(part, 'paint'):
            part.paint(G)
        todo += [(getattr(part, name), name) for name in part._NAMES]
    for fn, name in todo:
        out = fn(G)
        if isinstance(out, tuple):
            built[name], centres = out
            lights[name] = [[round(v, 2) for v in c] for c in centres]
        else:
            built[name] = out
    return built, lights, {}
