"""Lullvane's own props (2026-12-17, the capital's polish): the market stalls whose wares the isle family's five
(produce, fish, bakery, cloth, gear) do not show, and the goods a shop sets out beside its door where nothing in the
world's set says its trade (the clockmaker's long clock, the tailor's dress form, the cobbler's bench of boots, the
jeweller's glass case, the butcher's block and rack). gen_world_props.py builds them with the rest (codes
8940..8969 on minecraft:turtle_scute); this file only holds their shapes and textures.

Robb, 2026-12-17: the market's stalls each sell one thing, readable from what lies on the counter, and each has its
keeper. A stall here is the isle family's stall (aetherion:item/isle/stall: counter, three crates of goods, the
striped awning, a lantern) with other goods and its own stripes, so it stands, lifts and glows like the others.
"""
import json
import os

from PIL import Image

from main_props import B, R, drum, CREAM, DARK, LEATHER, PLANK, RED

HERE = os.path.dirname(os.path.abspath(__file__))
ISLE = os.path.normpath(os.path.join(HERE, '..', 'resourcepack', 'assets', 'aetherion'))
STALL = 'aetherion:item/isle/stall'

CODES = {
    'stall_honey': 8940,
    'stall_flowers': 8941,
    'ware_clock': 8942,
    'ware_dressform': 8943,
    'ware_boots': 8944,
    'ware_jewels': 8945,
    'ware_meat': 8946,
}
# the stall's ground is its model's y = -16, as in the isle family; the wares stand on y = 0
FOOT = {name: -16 for name in CODES if name.startswith('stall_')}

# the three crates on the counter
GOODS = {
    'honey': ('minecraft:block/honeycomb_block', 'minecraft:item/honey_bottle', 'minecraft:block/honey_block_top'),
    'flowers': ('minecraft:block/poppy', 'minecraft:block/cornflower', 'minecraft:block/oxeye_daisy'),
}
# the awning's two stripes (the produce stall's green and white, repainted)
STRIPES = {'honey': ((201, 138, 34), (238, 226, 192)), 'flowers': ((190, 86, 132), (240, 234, 224))}
LANTERN = [8.0, 18.5, 10.0]                   # the lantern under the awning (model px): where the stall glows


def _recolour(path, dark, light):
    """The produce stall's sheet with its stripes in two other colours: each texel keeps its alpha and its shade,
    the darker of the two stripes takes `dark`, the paler `light`."""
    src = Image.open(path).convert('RGBA')
    px = src.load()
    lum = sorted({(0.3 * r + 0.59 * g + 0.11 * b) for (r, g, b, a) in src.getdata() if a})
    mid = (lum[0] + lum[-1]) / 2.0
    out = Image.new('RGBA', src.size)
    q = out.load()
    for y in range(src.size[1]):
        for x in range(src.size[0]):
            r, g, b, a = px[x, y]
            if not a:
                q[x, y] = (0, 0, 0, 0)
                continue
            v = 0.3 * r + 0.59 * g + 0.11 * b
            base = dark if v < mid else light
            ref = lum[0] if v < mid else lum[-1]
            k = max(0.7, min(1.15, v / ref if ref else 1.0))
            q[x, y] = tuple(max(0, min(255, int(c * k))) for c in base) + (a,)
    return out


def paint(G):
    for kind, (dark, light) in STRIPES.items():
        for part in ('awning', 'valance'):
            img = _recolour(os.path.join(ISLE, 'textures', 'item', 'isle', part + '_produce.png'), dark, light)
            G._save(img, 'stall_%s_%s' % (part, kind))


DOVETAIL = 'minecraft:block/stripped_dark_oak_log'
BLACK = 'minecraft:block/black_concrete'


def clock(G):
    """The clockmaker's long clock beside his door: a plinth, a trunk with its door and the pendulum's brass bob
    behind a slot, a moulded waist, the hood with a cream dial and black hands on both faces, a brass finial. Two
    blocks high."""
    els = [B(3.5, 0.0, 4.5, 12.5, 3.0, 11.5, '#d'), B(4.5, 3.0, 5.5, 11.5, 20.5, 10.5, '#d'),
           B(5.4, 5.0, 10.5, 10.6, 18.4, 10.8, '#t'), B(5.4, 5.0, 5.2, 10.6, 18.4, 5.5, '#t'),
           B(7.6, 9.6, 10.8, 8.4, 17.0, 11.0, '#b'), B(6.8, 8.0, 10.8, 9.2, 10.4, 11.1, '#b'),
           B(4.0, 20.5, 5.0, 12.0, 22.0, 11.0, '#t'), B(4.2, 22.0, 5.2, 11.8, 30.0, 10.8, '#d'),
           B(3.6, 30.0, 4.6, 12.4, 31.2, 11.4, '#t'), B(7.0, 31.2, 7.0, 9.0, 32.0, 9.0, '#b')]
    for z0, z1 in ((10.8, 11.1), (4.9, 5.2)):
        els += [B(5.2, 23.0, z0, 10.8, 29.0, z1, '#c')]
        h0, h1 = (z1, z1 + 0.1) if z0 > 8 else (z0 - 0.1, z0)
        els += [B(7.8, 25.8, h0, 8.2, 28.4, h1, '#k'), B(8.0, 25.8, h0, 10.0, 26.2, h1, '#k'),
                B(7.6, 25.6, h0, 8.4, 26.4, h1, '#b')]
    return G.model({'d': DARK, 't': DOVETAIL, 'b': G.BRASS, 'c': CREAM, 'k': BLACK}, els, particle=DARK)


def dressform(G):
    """The tailor's dress form at his door: a stand on crossed feet, a red gown on the form with a white lace
    waist, a yellow tape over one shoulder, a bolt of blue cloth leaning on the foot."""
    els = [B(7.3, 0.0, 2.4, 8.7, 1.2, 13.6, '#w'), B(2.4, 0.0, 7.3, 13.6, 1.2, 8.7, '#w'),
           B(7.4, 1.2, 7.4, 8.6, 6.0, 8.6, '#w'),
           B(3.8, 6.0, 3.8, 12.2, 9.0, 12.2, '#r'), B(4.5, 9.0, 4.5, 11.5, 12.0, 11.5, '#r'),
           B(5.2, 12.0, 5.2, 10.8, 15.0, 10.8, '#r'), B(5.8, 15.0, 6.0, 10.2, 17.0, 10.0, '#l'),
           B(5.0, 17.0, 5.6, 11.0, 22.0, 10.4, '#r'), B(4.6, 22.0, 6.0, 11.4, 23.4, 10.0, '#r'),
           B(7.2, 23.4, 7.2, 8.8, 25.4, 8.8, '#w'), B(6.8, 25.4, 6.8, 9.2, 26.2, 9.2, '#w'),
           B(5.6, 21.0, 9.9, 6.4, 23.6, 10.7, '#y'), B(5.6, 21.0, 5.3, 6.4, 23.6, 6.1, '#y'),
           B(11.0, 0.0, 1.0, 14.0, 13.0, 4.0, '#b', r=R(22.5, 'z', 12.5, 0.0, 2.5))]
    return G.model({'w': DARK, 'r': RED, 'l': 'minecraft:block/white_wool', 'y': 'minecraft:block/yellow_wool',
                    'b': 'minecraft:block/blue_wool'}, els, particle=RED)


def boots(G):
    """The cobbler's bench before his window: a plank on four legs, a pair of brown boots, one black one, a
    wooden last at the end and a pair of shoes underneath."""
    els = [B(0.5, 6.0, 4.0, 15.5, 7.4, 12.0, '#p')]
    for (x, z) in ((1.4, 4.8), (13.2, 4.8), (1.4, 9.8), (13.2, 9.8)):
        els.append(B(x, 0.0, z, x + 1.4, 6.0, z + 1.4, '#d'))

    def boot(x, z, tex, high=15.0, y=7.4):
        return [B(x, y, z, x + 2.6, high, z + 3.0, tex), B(x, y, z + 3.0, x + 2.6, y + 2.2, z + 6.2, tex),
                B(x - 0.1, y, z - 0.1, x + 2.7, y + 0.5, z + 6.3, '#s')]
    els += boot(2.0, 5.0, '#l') + boot(5.2, 5.2, '#l') + boot(9.0, 5.4, '#k', high=13.6)
    els += [B(12.4, 7.4, 6.0, 14.4, 9.6, 11.0, '#a'), B(12.6, 9.6, 6.2, 14.2, 11.6, 8.4, '#a')]
    els += boot(4.0, 5.0, '#l', high=3.2, y=0.0) + boot(7.2, 5.6, '#l', high=3.2, y=0.0)
    return G.model({'p': PLANK, 'd': DARK, 'l': LEATHER, 'k': 'minecraft:block/black_terracotta',
                    's': DARK, 'a': 'minecraft:block/birch_planks'}, els, particle=LEATHER)


def jewels(G):
    """The jeweller's glass case on turned legs: dark wood, a red velvet bed under the glass, a gold ring, an
    emerald, an amethyst and a diamond on it."""
    els = []
    for (x, z) in ((2.0, 4.0), (12.8, 4.0), (2.0, 10.8), (12.8, 10.8)):
        els.append(B(x, 0.0, z, x + 1.2, 10.0, z + 1.2, '#d'))
    els += [B(1.5, 10.0, 3.5, 14.5, 12.6, 12.5, '#d'), B(2.2, 12.6, 4.2, 13.8, 13.2, 11.8, '#r')]
    for (x, z) in ((1.5, 3.5), (13.7, 3.5), (1.5, 11.7), (13.7, 11.7)):
        els.append(B(x, 12.6, z, x + 0.8, 17.0, z + 0.8, '#d'))
    els += [B(3.4, 13.2, 6.0, 5.0, 14.8, 7.6, '#e'), B(6.4, 13.2, 8.4, 7.6, 14.6, 9.6, '#a'),
            B(9.2, 13.2, 5.6, 10.0, 14.6, 7.2, '#g'), B(10.6, 13.2, 5.6, 11.4, 14.6, 7.2, '#g'),
            B(10.0, 14.0, 5.6, 10.6, 14.6, 7.2, '#g'), B(11.2, 13.2, 8.8, 12.4, 14.4, 10.0, '#i'),
            B(1.5, 16.4, 3.5, 14.5, 17.0, 12.5, '#x', shade=False), B(1.6, 12.6, 3.5, 14.4, 16.4, 3.7, '#x'),
            B(1.6, 12.6, 12.3, 14.4, 16.4, 12.5, '#x')]
    return G.model({'d': DARK, 'r': RED, 'e': 'minecraft:block/emerald_block', 'a': 'minecraft:block/amethyst_block',
                    'g': 'minecraft:block/gold_block', 'i': 'minecraft:block/diamond_block',
                    'x': 'minecraft:block/glass'}, els, particle=DARK)


def meat(G):
    """The butcher's block and rack: an oak block with the cleaver in it, behind it two posts and a bar with a ham
    and two strings of sausages on twine."""
    els = drum(8.0, 10.0, 4.6, 0.0, 9.0, '#o', '#e')
    els += [B(6.0, 9.0, 9.7, 10.4, 12.6, 10.1, '#i'), B(10.4, 11.6, 9.5, 14.2, 12.6, 10.3, '#w'),
            B(1.0, 0.0, 2.4, 2.2, 26.0, 3.6, '#w'), B(13.8, 0.0, 2.4, 15.0, 26.0, 3.6, '#w'),
            B(1.0, 24.0, 2.5, 15.0, 25.2, 3.5, '#w'),
            B(4.4, 20.0, 2.8, 4.8, 24.0, 3.2, '#s'), B(3.0, 12.0, 1.4, 6.4, 20.0, 4.6, '#h'),
            B(3.9, 20.0, 2.3, 5.4, 21.4, 3.7, '#c')]
    for x in (8.4, 10.6):
        els += [B(x + 0.3, 22.0, 2.8, x + 0.7, 24.0, 3.2, '#s'), B(x, 14.4, 2.4, x + 1.0, 22.0, 3.6, '#q'),
                B(x + 0.2, 14.0, 2.6, x + 0.8, 14.4, 3.4, '#s')]
    return G.model({'o': 'minecraft:block/oak_log', 'e': 'minecraft:block/oak_log_top',
                    'i': 'minecraft:block/iron_block', 'w': DARK, 's': 'minecraft:block/white_wool',
                    'h': 'minecraft:block/terracotta', 'c': CREAM, 'q': 'minecraft:block/red_terracotta'},
                   els, particle='minecraft:block/oak_log')


WARES = {'ware_clock': clock, 'ware_dressform': dressform, 'ware_boots': boots, 'ware_jewels': jewels,
         'ware_meat': meat}


def build(G):
    """(built models, their light centres, base models). Called by gen_world_props.main()."""
    paint(G)
    with open(os.path.join(ISLE, 'models', 'item', 'isle', 'stall.json'), encoding='utf-8') as f:
        stall = json.load(f)
    built, lights = {}, {}
    for kind, (g1, g2, g3) in GOODS.items():
        name = 'stall_' + kind
        built[name] = G.child(stall['elements'], STALL, {'aw': G.NS + 'stall_awning_' + kind,
                                                         'va': G.NS + 'stall_valance_' + kind,
                                                         'g1': g1, 'g2': g2, 'g3': g3})
        lights[name] = [list(LANTERN)]
    for name, fn in WARES.items():
        built[name] = fn(G)
    return built, lights, {}
