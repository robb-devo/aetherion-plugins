"""The dungeons' props, part m: the medium rooms of Floor 1. Codes 9080..9119 (see dungeon_props.py: PARTS).

One function per name in _NAMES, each returning G.model(textures, elements, particle=...) or, for a lamp,
(model, [centre of the flame]). The helpers and textures of dungeon_props.py are there to use through D() (the
base module imports this one, so import it late).

What is here: the Chain Forge (hearths, anvil, quench trough, chain on racks and in heaps, a hoist, bellows, the
smiths' tools), the Mess Hall (the long table with the last meal, a bench thrown over, the kettle, the serving
counter, the wheel of tallow lights), the Drowned Cistern (the sluice wheel, the keepers' punt, a pipe mouth), the
Collapsed Wing (a fallen beam, shoring, a barrow of rubble), the Question Room (the chair, a standing lamp, the
small table, the shelves of rolls) and the Turnkeys' Chapel (the wall of skulls, the altar, a kneeling bench, a
candle stand, the book of the dead).
"""
import math
import random

BASE = 9080
ROOM = 40
_NAMES = (
    # the Chain Forge
    'dgn_hearth', 'dgn_hearth_warm', 'dgn_anvil', 'dgn_trough', 'dgn_chain_rack', 'dgn_chain_pile', 'dgn_hoist',
    'dgn_bellows', 'dgn_forge_tools',
    # the Mess Hall
    'dgn_table_long', 'dgn_bench_over', 'dgn_kettle', 'dgn_counter', 'dgn_chandelier',
    # the Drowned Cistern
    'dgn_sluice', 'dgn_punt', 'dgn_pipe',
    # the Collapsed Wing
    'dgn_beam_fallen', 'dgn_shore', 'dgn_barrow',
    # the Question Room
    'dgn_chair', 'dgn_lamp_stand', 'dgn_tray_table', 'dgn_shelves',
    # the Turnkeys' Chapel
    'dgn_bone_wall', 'dgn_altar', 'dgn_pew', 'dgn_candle_stand', 'dgn_bookstand',
    # later additions (codes stay in order of arrival)
    'dgn_coal_heap',
)
FOOT = {'dgn_shore': -16, 'dgn_lamp_stand': -16}


def D():
    import dungeon_props
    return dungeon_props


def paint(G):
    def ash(x, y):
        base = G._mix((92, 90, 92), (62, 60, 64), ((x * 5 + y * 3) % 7) / 7.0)
        if (x * 7 + y * 11) % 17 == 0:
            base = (34, 30, 32)
        if (x * 3 + y * 13) % 29 == 0:
            base = (132, 126, 122)
        return base
    G._paint('dgn_ash', 9080, 5, ash)

    def black_water(x, y):
        base = G._mix((16, 24, 30), (26, 38, 44), ((x + y * 3) % 6) / 6.0)
        if (x * 5 + y * 7) % 23 == 0:
            base = (58, 76, 80)
        return base
    G._paint('dgn_water_black', 9081, 3, black_water)

    def skulls(x, y):
        """Skulls stacked brow to brow, four to a row, sockets and the dark between them."""
        cx, cy = x % 4, y % 4
        if cy == 3 or (cx == 3 and cy != 0):
            return (44, 38, 36)
        if cy == 1 and cx in (0, 2):
            return (30, 26, 26)
        if cy == 2 and cx == 1:
            return (70, 60, 52)
        return G._mix((214, 204, 176), (186, 174, 146), ((x * 3 + y * 5) % 5) / 5.0)
    G._paint('dgn_skullwall', 9082, 5, skulls)

    def bones(x, y):
        """The ends of long bones laid in a course: knuckles in rows."""
        if y % 3 == 2:
            return (48, 42, 38)
        if (x + (y // 3) * 2) % 3 == 2:
            return (92, 82, 70)
        return G._mix((206, 196, 168), (176, 164, 136), ((x * 5 + y) % 4) / 4.0)
    G._paint('dgn_boneends', 9083, 5, bones)

    def book(x, y):
        base = G._mix((214, 198, 156), (198, 180, 136), ((x + y * 3) % 5) / 5.0)
        if x in (7, 8):
            return (120, 100, 76)
        if y in (3, 5, 7, 9, 11) and 1 <= x <= 14 and (x * 3 + y) % 5:
            base = (66, 52, 42)
        return base
    G._paint('dgn_book', 9084, 3, book)


# ---------------------------------------------------------------------------------------------- the Chain Forge
def _hearth(G, warm):
    """A forge hearth against the wall (z = 0): a block of masonry a block and a half wide, the fire bed sunk in
    its top, an iron fender, the poker left in the bed."""
    d = D()
    B, R = d.B, d.R
    els = d.tiled([-4.0, 0.0, 0.0], [20.0, 9.0, 15.0], '#s')
    els += d.tiled([-5.0, 9.0, 0.0], [21.0, 11.0, 16.0], '#t')
    els += [B(-3.0, 11.0, 1.0, 19.0, 11.6, 13.0, '#a' if not warm else '#e', shade=not warm)]
    rng = random.Random(9080 + int(warm))
    lumps = G._lumps(rng, -2.0, 18.0, 2.0, 12.0, 11.4, 13.6, 9, ('#a', '#a', '#c') if not warm else ('#e', '#e', '#c'),
                     size=(2.2, 3.6))
    if warm:
        for e in lumps:
            e['shade'] = False
    els += lumps
    els += [B(-5.0, 11.0, 15.0, 21.0, 12.6, 16.0, '#i'), B(-5.0, 11.0, 0.0, -4.0, 12.6, 15.0, '#i'),
            B(20.0, 11.0, 0.0, 21.0, 12.6, 15.0, '#i')]
    els.append(B(12.0, 12.0, 6.0, 13.0, 13.0, 22.0, '#i', r=R(22.5, 'x', 12.5, 12.5, 6.0)))
    tex = {'s': d.DEEPBRICK, 't': d.DEEP, 'a': G.NS + 'dgn_ash', 'e': G.NS + 'dgn_embers', 'c': d.COAL,
           'i': G.NS + 'dgn_iron'}
    return G.model(tex, els, particle=d.DEEPBRICK)


def dgn_hearth(G):
    return _hearth(G, False)


def dgn_hearth_warm(G):
    """The one hearth that never quite went out."""
    return _hearth(G, True), [(8.0, 13.0, 7.0)]


def dgn_anvil(G):
    """An anvil on an oak stump, the hammer across its face, a length of chain half made hanging off the horn."""
    d = D()
    B = d.B
    els = d.oct(B(3.4, 0.0, 3.4, 12.6, 7.0, 12.6, '#w'))
    els += [B(4.6, 7.0, 5.4, 11.4, 8.4, 10.6, '#i'), B(6.0, 8.4, 6.4, 10.0, 10.4, 9.6, '#i'),
            B(2.6, 10.4, 5.2, 13.0, 13.4, 10.8, '#i'), B(13.0, 11.2, 6.2, 16.6, 13.0, 9.8, '#i'),
            B(16.6, 11.8, 7.0, 18.6, 12.8, 9.0, '#i')]
    els += [B(4.0, 13.4, 7.4, 11.0, 14.2, 8.4, '#w'), B(3.2, 13.4, 6.6, 5.4, 15.4, 9.4, '#s')]
    els += d.links(17.6, 8.0, 4.0, 11.8, '#r', k=0.8)
    return G.model({'w': d.TAR, 'i': d.IRON_V, 's': d.STEEL, 'r': G.NS + 'dgn_rust'}, els, particle=d.IRON_V)


def dgn_trough(G):
    """The quench trough, two blocks long: stone sides, the water black with scale, tongs hung on its rim."""
    d = D()
    B = d.B
    els = d.tiled([-8.0, 0.0, 2.0], [24.0, 2.0, 14.0], '#s')
    els += d.tiled([-8.0, 2.0, 2.0], [24.0, 9.0, 4.0], '#s') + d.tiled([-8.0, 2.0, 12.0], [24.0, 9.0, 14.0], '#s')
    els += [B(-8.0, 2.0, 4.0, -6.0, 9.0, 12.0, '#s'), B(22.0, 2.0, 4.0, 24.0, 9.0, 12.0, '#s')]
    els += d.tiled([-6.0, 2.0, 4.0], [22.0, 7.6, 12.0], '#w')
    els += [B(-8.4, 9.0, 1.6, 24.4, 9.8, 4.2, '#i'), B(-8.4, 9.0, 11.8, 24.4, 9.8, 14.4, '#i')]
    els += [B(14.0, 4.0, 13.8, 14.8, 12.0, 14.6, '#i'), B(16.0, 4.0, 13.8, 16.8, 12.0, 14.6, '#i'),
            B(13.6, 11.4, 13.6, 17.2, 12.2, 14.8, '#i')]
    return G.model({'s': d.DEEPBRICK, 'w': G.NS + 'dgn_water_black', 'i': G.NS + 'dgn_iron'}, els,
                   particle=d.DEEPBRICK)


def dgn_chain_rack(G):
    """A beam on the wall (z = 0) with five pegs: chain in loops of different lengths, a set of leg irons."""
    d = D()
    B = d.B
    els = d.tiled([-7.0, 24.0, 0.0], [23.0, 26.6, 1.6], '#d')
    rng = random.Random(9084)
    for i in range(5):
        x = -4.0 + i * 6.0
        els.append(B(x - 0.5, 25.0, 1.6, x + 0.5, 26.0, 4.0, '#i'))
        low = rng.choice((4.0, 8.0, 12.0, 2.0))
        els += d.links(x - 1.2, 2.6, low, 25.0, '#i', k=1.7) + d.links(x + 1.2, 3.2, low + 1.0, 25.0, '#i', k=1.7)
        els.append(B(x - 1.6, low - 1.0, 2.2, x + 1.6, low + 0.2, 3.6, '#r'))
    els += [B(-6.0, 0.0, 1.0, -2.0, 1.6, 5.0, '#r'), B(0.0, 0.0, 1.6, 4.0, 1.6, 5.6, '#r'),
            B(-2.0, 0.4, 2.6, 0.0, 1.2, 3.6, '#i')]
    return G.model({'d': d.TAR, 'i': G.NS + 'dgn_iron', 'r': G.NS + 'dgn_rust'}, els, particle=G.NS + 'dgn_iron')


def dgn_chain_pile(G):
    """Chain dropped in a heap, an end trailing off across the floor."""
    d = D()
    B, R = d.B, d.R
    rng = random.Random(9085)
    els = G._lumps(rng, 1.0, 15.0, 1.0, 15.0, 0.0, 6.0, 14, ('#i', '#i', '#r'), size=(2.0, 3.4))
    for i in range(6):
        x = 12.0 + i * 1.9
        els.append(B(x, 0.0, 9.0 + (i % 2) * 0.8, x + 2.2, 0.8, 10.0 + (i % 2) * 0.8, '#i',
                     r=R(22.5, 'y', x, 0.0, 9.5)))
    return G.model({'i': G.NS + 'dgn_iron', 'r': G.NS + 'dgn_rust'}, els, particle=G.NS + 'dgn_iron')


def dgn_hoist(G):
    """A block and tackle from the vault (y = 16): the sheave in its iron cheeks, the fall of chain, a hook with
    a bundle of new shackles still on it."""
    d = D()
    B = d.B
    els = d.links(8.0, 8.0, 10.0, 16.0, '#i', k=1.2)
    els += [B(6.0, 4.0, 6.8, 10.0, 10.0, 9.2, '#i')] + d.oct(B(6.4, 4.6, 7.2, 9.6, 9.4, 8.8, '#d'), 'z')
    els += d.links(8.0, 8.0, -6.0, 4.0, '#i')
    els += [B(7.4, -8.6, 7.4, 8.6, -6.0, 8.6, '#i'), B(7.4, -9.6, 7.4, 10.6, -8.6, 8.6, '#i'),
            B(9.8, -8.6, 7.4, 10.6, -7.2, 8.6, '#i')]
    for (x, z, a) in ((6.0, 6.4, 22.5), (9.0, 7.0, -22.5), (7.4, 9.4, 45)):
        els.append(B(x - 1.6, -14.0, z - 0.6, x + 1.6, -9.0, z + 0.6, '#r', r=d.R(a, 'y', x, -12.0, z)))
    els.append(B(5.0, -12.4, 5.6, 11.0, -11.4, 10.4, '#i'))
    return G.model({'i': G.NS + 'dgn_iron', 'r': G.NS + 'dgn_rust', 'd': d.TAR}, els, particle=G.NS + 'dgn_iron')


def dgn_bellows(G):
    """The great bellows on its frame, nose towards +x: two boards, the leather between gone stiff, the pole."""
    d = D()
    B, R = d.B, d.R
    els = [B(0.0, 0.0, 3.0, 1.6, 9.0, 4.6, '#d'), B(0.0, 0.0, 11.4, 1.6, 9.0, 13.0, '#d'),
           B(12.0, 0.0, 3.0, 13.6, 7.0, 4.6, '#d'), B(12.0, 0.0, 11.4, 13.6, 7.0, 13.0, '#d'),
           B(0.0, 7.0, 3.0, 13.6, 8.2, 13.0, '#d')]
    els += [B(-1.0, 8.2, 3.6, 13.0, 9.4, 12.4, '#p'), B(-1.0, 9.4, 4.2, 12.0, 12.4, 11.8, '#l'),
            B(13.0, 8.6, 6.8, 19.0, 10.4, 9.2, '#i')]
    els.append(B(-1.0, 12.4, 3.6, 13.0, 13.6, 12.4, '#p', r=R(22.5, 'z', 13.0, 12.4, 8.0)))
    els.append(B(-6.0, 15.4, 7.4, 4.0, 16.4, 8.6, '#d', r=R(22.5, 'z', 4.0, 15.4, 8.0)))
    return G.model({'d': d.TAR, 'p': d.DARK, 'l': 'minecraft:block/brown_terracotta', 'i': G.NS + 'dgn_iron'}, els,
                   particle=d.DARK)


def dgn_forge_tools(G):
    """A board on the wall (z = 0): tongs, two hammers, a set of punches, a link gauge."""
    d = D()
    B, R = d.B, d.R
    els = [B(0.0, 3.0, 0.0, 16.0, 15.0, 1.0, '#d'), B(-0.4, 13.0, 1.0, 16.4, 13.8, 1.8, '#i')]
    els += [B(1.6, 4.0, 1.0, 2.4, 13.0, 1.8, '#i'), B(3.4, 4.0, 1.0, 4.2, 13.0, 1.8, '#i'),
            B(1.4, 8.4, 1.0, 4.4, 9.2, 2.0, '#i')]
    for (x, h) in ((6.4, 5.0), (9.4, 6.4)):
        els += [B(x, h, 1.0, x + 0.9, 13.0, 1.9, '#w'), B(x - 1.0, h - 2.0, 0.9, x + 1.9, h, 2.6, '#s')]
    for i in range(3):
        els.append(B(12.2 + i * 1.2, 8.0 + i, 1.0, 12.9 + i * 1.2, 13.0, 1.7, '#s'))
    return G.model({'d': d.DARK, 'i': G.NS + 'dgn_iron', 'w': d.TAR, 's': d.STEEL}, els, particle=d.DARK)


# ------------------------------------------------------------------------------------------------- the Mess Hall
def dgn_table_long(G):
    """The mess table, three blocks long on three trestles: the last meal on it. Bowls where they were left, one
    turned over, the jug on its side, a loaf, spoons."""
    d = D()
    B, R = d.B, d.R
    els = d.tiled([-16.0, 9.6, 2.0], [32.0, 11.0, 14.0], '#p')
    for x in (-13.0, 7.0, 27.0):
        els += [B(x, 0.0, 3.4, x + 2.0, 9.6, 5.0, '#d', r=R(22.5, 'x', x + 1.0, 9.6, 4.2)),
                B(x, 0.0, 11.0, x + 2.0, 9.6, 12.6, '#d', r=R(-22.5, 'x', x + 1.0, 9.6, 11.8)),
                B(x - 0.2, 8.4, 2.6, x + 2.2, 9.6, 13.4, '#d')]
    els += d.tiled([-11.0, 4.2, 7.4], [27.0, 5.4, 8.6], '#d')
    for (x, z, full) in ((-12.0, 5.0, 1), (-11.0, 11.0, 1), (-3.0, 4.6, 0), (-1.0, 11.4, 1), (9.0, 5.0, 1),
                         (16.0, 11.0, 1), (24.0, 4.8, 0), (26.0, 11.2, 1)):
        els += d.oct(B(x - 1.6, 11.0, z - 1.6, x + 1.6, 12.0, z + 1.6, '#t'))
        if full:
            els.append(B(x - 1.0, 11.6, z - 1.0, x + 1.0, 12.1, z + 1.0, '#s'))
    els += [B(3.0, 11.0, 6.4, 7.0, 14.0, 9.6, '#t'), B(7.0, 11.0, 7.0, 11.0, 11.3, 9.6, '#s')]
    els += [B(18.0, 11.0, 6.0, 22.0, 13.0, 9.0, '#b'), B(-7.0, 11.0, 7.0, -6.4, 11.4, 10.0, '#t'),
            B(12.6, 11.0, 8.0, 13.2, 11.4, 11.0, '#t', r=R(22.5, 'y', 13.0, 11.0, 9.0))]
    return G.model({'p': d.PLANK, 'd': d.TAR, 't': d.STEEL, 's': G.NS + 'dgn_slop',
                    'b': 'minecraft:block/mushroom_stem'}, els, particle=d.PLANK)


def dgn_bench_over(G):
    """A bench kicked over as they ran: on its side, legs in the air."""
    d = D()
    B = d.B
    els = d.tiled([-7.0, 0.0, 5.0], [23.0, 6.8, 7.0], '#p')
    for x in (-4.6, 18.6):
        els += [B(x, 0.4, 7.0, x + 2.0, 1.8, 13.6, '#d'), B(x, 5.0, 7.0, x + 2.0, 6.4, 13.6, '#d'),
                B(x + 0.3, 1.8, 10.0, x + 1.7, 5.0, 11.2, '#d')]
    els.append(B(-2.6, 2.8, 9.6, 18.6, 4.0, 10.6, '#d'))
    return G.model({'p': d.PLANK, 'd': d.TAR}, els, particle=d.PLANK)


def dgn_kettle(G):
    """The cook's kettle: black iron on three legs with a bail, the ladle standing in what is left."""
    d = D()
    B, R = d.B, d.R
    els = d.oct(B(2.0, 3.0, 2.0, 14.0, 12.0, 14.0, '#i'))
    els += d.oct(B(1.4, 11.0, 1.4, 14.6, 12.6, 14.6, '#i'))
    els += [B(3.6, 11.8, 3.6, 12.4, 12.3, 12.4, '#s')]
    for (x, z) in ((3.4, 3.4), (12.6, 3.4), (8.0, 13.0)):
        els.append(B(x - 0.8, 0.0, z - 0.8, x + 0.8, 3.4, z + 0.8, '#i'))
    els += [B(1.2, 12.0, 7.4, 2.0, 18.0, 8.6, '#i'), B(14.0, 12.0, 7.4, 14.8, 18.0, 8.6, '#i'),
            B(1.2, 17.4, 7.4, 14.8, 18.2, 8.6, '#i')]
    els.append(B(9.6, 11.0, 9.6, 10.4, 20.0, 10.4, '#t', r=R(22.5, 'z', 10.0, 11.0, 10.0)))
    return G.model({'i': G.NS + 'dgn_iron', 's': G.NS + 'dgn_slop', 't': d.STEEL}, els,
                   particle=G.NS + 'dgn_iron')


def dgn_counter(G):
    """The serving board, two blocks long, for the sill of the hatch: stacks of tin bowls, a tub, the ladle rack."""
    d = D()
    B = d.B
    els = d.tiled([-8.0, 0.0, 3.0], [24.0, 1.6, 13.0], '#p')
    for (x, n) in ((-5.0, 5), (-0.6, 3), (3.8, 6)):
        for i in range(n):
            els += d.oct(B(x - 1.7, 1.6 + i * 0.9, 6.3, x + 1.7, 2.3 + i * 0.9, 9.7, '#t'))[:1]
    els += d.oct(B(10.0, 1.6, 4.6, 17.0, 7.0, 11.6, '#d'))
    els += d.oct(B(9.7, 2.6, 4.3, 17.3, 3.4, 11.9, '#i')) + [B(11.0, 6.4, 5.6, 16.0, 6.8, 10.6, '#s')]
    els += [B(19.4, 1.6, 7.0, 20.2, 10.0, 7.8, '#d'), B(22.4, 1.6, 7.0, 23.2, 10.0, 7.8, '#d'),
            B(19.0, 9.4, 6.8, 23.6, 10.2, 8.0, '#d'), B(20.6, 3.0, 8.0, 21.2, 9.4, 8.6, '#t'),
            B(20.0, 2.0, 7.8, 21.8, 3.4, 9.4, '#t')]
    return G.model({'p': d.PLANK, 'd': d.TAR, 't': d.STEEL, 'i': G.NS + 'dgn_iron', 's': G.NS + 'dgn_slop'}, els,
                   particle=d.PLANK)


def dgn_chandelier(G):
    """The mess hall's wheel of lights: an iron ring two blocks across on three chains (from y = 16), six
    tallow dips burning in their cups."""
    d = D()
    B = d.B
    I, F = '#i', '#f'
    els = d.links(8.0, 8.0, 9.0, 16.0, I, k=1.2)
    for (x, z) in ((-3.0, 8.0), (13.6, 17.6), (13.6, -1.6)):
        mx, mz = (x + 8.0) / 2.0, (z + 8.0) / 2.0
        els += d.links(mx, mz, 2.0, 9.0, I, k=0.9)
    els += d.tiled([-8.0, 0.0, -8.0], [24.0, 1.6, -6.0], I) + d.tiled([-8.0, 0.0, 22.0], [24.0, 1.6, 24.0], I)
    els += d.tiled([-8.0, 0.0, -6.0], [-6.0, 1.6, 22.0], I) + d.tiled([22.0, 0.0, -6.0], [24.0, 1.6, 22.0], I)
    els += d.tiled([-6.0, 0.4, 7.2], [22.0, 1.4, 8.8], I) + d.tiled([7.2, 0.4, -6.0], [8.8, 1.4, 22.0], I)
    for (x, z) in ((-7.0, -7.0), (23.0, -7.0), (-7.0, 23.0), (23.0, 23.0), (8.0, -7.0), (8.0, 23.0)):
        els += [B(x - 1.3, 1.6, z - 1.3, x + 1.3, 2.4, z + 1.3, I), B(x - 0.8, 2.4, z - 0.8, x + 0.8, 4.6, z + 0.8, '#w'),
                B(x - 0.6, 4.6, z - 0.6, x + 0.6, 6.6, z + 0.6, F, shade=False)]
    return G.model({'i': G.NS + 'dgn_iron', 'f': G.NS + 'dgn_flame', 'w': d.WAX}, els,
                   particle=G.NS + 'dgn_iron'), [(8.0, 5.0, 8.0)]


# --------------------------------------------------------------------------------------------- the Drowned Cistern
def dgn_sluice(G):
    """The sluice gear: a hand wheel on a screw between two iron posts, the gate rod going down through the kerb."""
    d = D()
    B = d.B
    I, Rr = '#i', '#r'
    els = [B(2.0, 0.0, 6.6, 4.0, 18.0, 9.4, I), B(12.0, 0.0, 6.6, 14.0, 18.0, 9.4, I),
           B(1.0, 0.0, 5.6, 15.0, 1.4, 10.4, I), B(2.0, 16.6, 6.6, 14.0, 18.6, 9.4, I),
           B(7.2, 0.0, 7.2, 8.8, 26.0, 8.8, Rr)]
    els += [B(2.6, 22.0, 7.4, 13.4, 23.2, 8.6, I), B(7.4, 22.0, 2.6, 8.6, 23.2, 13.4, I)]
    rim = [B(1.6, 21.8, 1.6, 14.4, 23.4, 3.0, I), B(1.6, 21.8, 13.0, 14.4, 23.4, 14.4, I),
           B(1.6, 21.8, 3.0, 3.0, 23.4, 13.0, I), B(13.0, 21.8, 3.0, 14.4, 23.4, 13.0, I)]
    els += rim
    for e in rim:
        c = dict(e, faces={k: dict(v) for k, v in e['faces'].items()})
        c['rotation'] = {'angle': 45, 'axis': 'y', 'origin': [8.0, 22.6, 8.0]}
        els.append(c)
    els += [B(6.6, 24.0, 6.6, 9.4, 25.4, 9.4, I)]
    return G.model({'i': G.NS + 'dgn_iron', 'r': G.NS + 'dgn_rust'}, els, particle=G.NS + 'dgn_iron')


def dgn_punt(G):
    """The keepers' punt, two blocks long, low in the water: tarred boards, a pole, a coil of line, a lamp iron."""
    d = D()
    B, R = d.B, d.R
    els = d.tiled([-10.0, 0.0, 3.0], [26.0, 1.4, 13.0], '#d')
    els += d.tiled([-10.0, 1.4, 2.0], [26.0, 5.6, 3.4], '#d') + d.tiled([-10.0, 1.4, 12.6], [26.0, 5.6, 14.0], '#d')
    els += [B(-13.0, 1.0, 4.0, -10.0, 5.6, 12.0, '#d', r=R(22.5, 'z', -10.0, 1.0, 8.0)),
            B(26.0, 1.0, 4.0, 29.0, 5.6, 12.0, '#d', r=R(-22.5, 'z', 26.0, 1.0, 8.0))]
    els += [B(-2.0, 4.0, 3.4, 0.4, 5.0, 12.6, '#p'), B(15.0, 4.0, 3.4, 17.4, 5.0, 12.6, '#p')]
    els += d.tiled([-12.0, 5.6, 10.4], [30.0, 6.6, 11.4], '#p')
    els += d.oct(B(19.0, 1.4, 5.0, 24.0, 3.0, 10.0, '#r'))
    return G.model({'d': d.TAR, 'p': d.SPRUCE, 'r': 'minecraft:block/brown_wool'}, els, particle=d.TAR)


def dgn_pipe(G):
    """The mouth of a feed pipe in the wall (z = 0): an iron collar, a broken grille, the stain under it."""
    d = D()
    B = d.B
    els = d.oct(B(2.0, 2.0, 0.0, 14.0, 14.0, 3.0, '#i'), 'z')
    els += d.oct(B(4.0, 4.0, 0.4, 12.0, 12.0, 3.2, '#k'), 'z')
    els += [B(5.6, 3.0, 2.6, 6.4, 13.0, 3.4, '#r'), B(9.6, 6.0, 2.6, 10.4, 13.0, 3.4, '#r'),
            B(3.0, 7.6, 2.6, 13.0, 8.4, 3.4, '#r')]
    els += [B(6.0, -12.0, 0.0, 10.0, 2.6, 0.4, '#m'), B(4.6, -16.0, 0.0, 11.4, -12.0, 0.5, '#m')]
    return G.model({'i': G.NS + 'dgn_iron', 'r': G.NS + 'dgn_rust', 'k': G.NS + 'dgn_socket',
                    'm': 'minecraft:block/mossy_cobblestone'}, els, particle=G.NS + 'dgn_iron')


# -------------------------------------------------------------------------------------------- the Collapsed Wing
def dgn_beam_fallen(G):
    """A roof beam come down, three blocks of it: one end on the floor, the other up on the rubble, split."""
    d = D()
    B, R = d.B, d.R
    els = d.tilt(d.tiled([-16.0, 0.0, 5.0], [30.0, 4.6, 10.0], '#d'), R(22.5, 'z', -16.0, 0.0, 7.5))
    els += d.tilt([B(4.0, 4.6, 5.6, 14.0, 5.6, 7.0, '#p'), B(20.0, 4.6, 8.0, 30.0, 6.0, 9.6, '#p')],
                  R(22.5, 'z', -16.0, 0.0, 7.5))
    els += [B(-12.0, 0.0, 10.4, -4.0, 1.4, 12.0, '#p', r=R(22.5, 'y', -8.0, 0.0, 11.0)),
            B(-8.0, 0.0, 2.0, -2.0, 1.2, 3.4, '#p', r=R(-22.5, 'y', -5.0, 0.0, 2.6))]
    return G.model({'d': d.TAR, 'p': d.DARK}, els, particle=d.TAR)


def dgn_shore(G):
    """Shoring: two props and a head tree with wedges, set under a vault somebody did not trust. Three blocks
    high (y -16..32), a block and a half wide."""
    d = D()
    B, R = d.B, d.R
    els = d.tiled([-3.0, -16.0, 6.0], [0.6, 27.0, 9.6], '#d') + d.tiled([15.4, -16.0, 6.0], [19.0, 27.0, 9.6], '#d')
    els += d.tiled([-6.0, 27.0, 5.4], [22.0, 31.0, 10.2], '#d')
    els += [B(-4.0, -16.0, 5.0, 1.6, -14.6, 10.6, '#p'), B(14.4, -16.0, 5.0, 20.0, -14.6, 10.6, '#p'),
            B(-2.0, 31.0, 6.4, 3.0, 32.0, 9.2, '#p'), B(13.0, 31.0, 6.4, 18.0, 32.0, 9.2, '#p')]
    els.append(B(0.6, 16.0, 7.0, 15.4, 18.4, 8.6, '#d', r=R(22.5, 'z', 8.0, 17.2, 7.8)))
    return G.model({'d': d.TAR, 'p': d.DARK}, els, particle=d.TAR)


def dgn_barrow(G):
    """A hand barrow loaded with broken stone, set down where the clearing stopped."""
    d = D()
    B, R = d.B, d.R
    els = [B(1.0, 4.0, 2.6, 15.0, 5.2, 13.4, '#p'), B(1.0, 5.2, 2.6, 15.0, 8.6, 3.6, '#p'),
           B(1.0, 5.2, 12.4, 15.0, 8.6, 13.4, '#p'), B(1.0, 5.2, 3.6, 2.0, 8.6, 12.4, '#p'),
           B(14.0, 5.2, 3.6, 15.0, 8.6, 12.4, '#p')]
    els += d.tiled([-8.0, 4.0, 3.0], [24.0, 5.0, 4.0], '#d') + d.tiled([-8.0, 4.0, 12.0], [24.0, 5.0, 13.0], '#d')
    for (x, z) in ((2.0, 3.0), (2.0, 12.0), (13.0, 3.0), (13.0, 12.0)):
        els.append(B(x, 0.0, z, x + 1.0, 4.0, z + 1.0, '#d'))
    rng = random.Random(9099)
    els += G._lumps(rng, 2.0, 14.0, 3.6, 12.4, 5.2, 10.6, 9, ('#s', '#t', '#s'), size=(2.6, 4.2))
    return G.model({'p': d.DARK, 'd': d.TAR, 's': 'minecraft:block/cobbled_deepslate', 't': 'minecraft:block/tuff'},
                   els, particle=d.DARK)


# ---------------------------------------------------------------------------------------------- the Question Room
def dgn_chair(G):
    """The chair: oak under iron, bolted to the floor, straps at the arms and the feet, a rest for the head.
    Nothing on it. It faces +z."""
    d = D()
    B = d.B
    els = [B(2.0, 0.0, 2.0, 14.0, 1.2, 15.0, '#i')]
    for (x, z) in ((3.0, 3.0), (11.0, 3.0), (3.0, 11.6), (11.0, 11.6)):
        els.append(B(x, 1.2, z, x + 2.0, 8.0, z + 2.0, '#d'))
    els += [B(2.6, 8.0, 2.6, 13.4, 9.6, 14.0, '#d'), B(2.6, 9.6, 2.6, 13.4, 26.0, 4.4, '#d'),
            B(4.6, 26.0, 2.8, 11.4, 30.0, 4.2, '#d'), B(2.0, 13.6, 4.4, 4.0, 15.0, 13.4, '#d'),
            B(12.0, 13.6, 4.4, 14.0, 15.0, 13.4, '#d'), B(2.4, 9.6, 11.6, 3.8, 13.6, 13.0, '#d'),
            B(12.2, 9.6, 11.6, 13.6, 13.6, 13.0, '#d')]
    els += [B(1.8, 15.0, 9.0, 4.2, 15.6, 11.0, '#s'), B(11.8, 15.0, 9.0, 14.2, 15.6, 11.0, '#s'),
            B(2.4, 2.4, 13.6, 13.6, 3.6, 14.4, '#i'), B(2.2, 18.0, 4.4, 13.8, 19.4, 4.9, '#s'),
            B(2.2, 9.2, 2.2, 13.8, 10.0, 2.8, '#i'), B(2.2, 24.6, 2.2, 13.8, 25.4, 2.8, '#i')]
    return G.model({'d': d.TAR, 'i': G.NS + 'dgn_iron', 's': 'minecraft:block/brown_terracotta'}, els,
                   particle=d.TAR)


def dgn_lamp_stand(G):
    """A cage lamp on an iron standard as tall as a man (y -16..18), three feet, for a clerk to write by."""
    d = D()
    B, R = d.B, d.R
    els = [B(7.3, -16.0, 7.3, 8.7, 8.0, 8.7, '#i')]
    for a, ax, x, z in ((22.5, 'x', 8.0, 4.4), (-22.5, 'z', 4.6, 9.8), (22.5, 'z', 11.4, 9.8)):
        els.append(B(x - 0.6, -16.0, z - 0.6, x + 0.6, -10.0, z + 0.6, '#i', r=R(a, ax, x, -10.0, z)))
    els += d.oct(B(6.4, -3.0, 6.4, 9.6, -2.0, 9.6, '#i'))
    lan, centre = d.cage_lamp(8.0, 8.0, 18.0, k=1.0)
    els += lan
    return G.model({'i': G.NS + 'dgn_iron', 'f': G.NS + 'dgn_flame'}, els, particle=G.NS + 'dgn_iron'), [centre]


def dgn_tray_table(G):
    """A small table set out with care: a cloth over what lies on the tray, a jug of water, one cup."""
    d = D()
    B = d.B
    els = [B(2.0, 10.0, 3.0, 14.0, 11.2, 13.0, '#d')]
    for (x, z) in ((2.6, 3.6), (12.0, 3.6), (2.6, 11.0), (12.0, 11.0)):
        els.append(B(x, 0.0, z, x + 1.4, 10.0, z + 1.4, '#d'))
    els += [B(3.4, 4.0, 4.4, 12.6, 4.8, 11.6, '#d'), B(3.0, 11.2, 4.0, 10.0, 11.8, 12.0, '#t'),
            B(2.6, 11.8, 3.6, 10.4, 13.4, 12.4, '#c'), B(2.6, 11.2, 3.4, 10.4, 12.0, 3.8, '#c')]
    els += d.oct(B(11.0, 11.2, 4.6, 13.4, 15.0, 7.0, '#t')) + [B(11.2, 11.2, 9.6, 12.8, 13.0, 11.2, '#t')]
    return G.model({'d': d.TAR, 't': d.STEEL, 'c': 'minecraft:block/light_gray_wool'}, els, particle=d.TAR)


def dgn_shelves(G):
    """Shelves against the wall (z = 0), two blocks high: what was asked and what was answered, rolled and tied,
    hundreds of them, and one shelf swept empty."""
    d = D()
    B = d.B
    els = d.tiled([0.0, 0.0, 0.0], [1.4, 31.0, 7.0], '#d') + d.tiled([14.6, 0.0, 0.0], [16.0, 31.0, 7.0], '#d')
    els += d.tiled([1.4, 0.0, 0.0], [14.6, 31.0, 0.8], '#p')
    rng = random.Random(9103)
    for i, y in enumerate((0.0, 7.6, 15.2, 22.8, 30.0)):
        els.append(B(0.0, y, 0.0, 16.0, y + 1.2, 7.4, '#d'))
        if i in (2, 4):
            continue
        x = 1.8
        while x < 13.0:
            w = rng.choice((1.6, 2.0, 2.4))
            h = rng.choice((1.6, 2.0, 2.0, 3.6, 5.6))
            els.append(B(x, y + 1.2, 1.2, x + w, y + 1.2 + h, 6.6 - rng.random(), '#r' if rng.random() < 0.8 else '#k'))
            x += w + 0.3
    els += [B(3.0, 16.4, 2.0, 8.0, 17.6, 6.0, '#r', r=d.R(22.5, 'y', 5.0, 16.4, 4.0))]
    return G.model({'d': d.TAR, 'p': d.DARK, 'r': G.NS + 'dgn_roll', 'k': 'minecraft:block/brown_terracotta'}, els,
                   particle=d.TAR)


# ------------------------------------------------------------------------------------------ the Turnkeys' Chapel
def dgn_bone_wall(G):
    """A niche filled to its head (against z = 0): three blocks wide, two high. Courses of long bones laid end
    out, a course of skulls between each, and a few set forward to look at who comes in."""
    d = D()
    B = d.B
    els = []
    y = 0.0
    for i, (h, tex) in enumerate(((5.0, '#e'), (4.0, '#s'), (5.0, '#e'), (4.0, '#s'), (5.0, '#e'), (4.0, '#s'),
                                  (4.0, '#e'))):
        depth = 5.0 if tex == '#e' else 4.2
        els += d.tiled([-16.0, y, 0.0], [32.0, y + h, depth], tex)
        y += h
    rng = random.Random(9104)
    for row, yy in enumerate((5.2, 14.2, 23.2)):
        for x in (-12.0 + row * 3.0, 0.0 - row * 2.0, 9.0 + row * 2.0, 22.0 - row * 3.0):
            if rng.random() < 0.8:
                els += d.skull(x, yy, 3.2)
    return G.model({'e': G.NS + 'dgn_boneends', 's': G.NS + 'dgn_skullwall', 'b': G.NS + 'dgn_bone',
                    'k': G.NS + 'dgn_socket'}, els, particle=G.NS + 'dgn_bone')


def dgn_altar(G):
    """The turnkeys' altar: a slab on two blocks, a grey cloth, the first Warden's key laid on it between two
    candles that someone still lights."""
    d = D()
    B = d.B
    els = d.tiled([-6.0, 0.0, 3.0], [-1.0, 10.0, 13.0], '#s') + d.tiled([17.0, 0.0, 3.0], [22.0, 10.0, 13.0], '#s')
    els += d.tiled([-8.0, 10.0, 2.0], [24.0, 12.6, 14.0], '#t')
    els += d.tiled([-3.0, 12.6, 1.8], [19.0, 13.0, 14.2], '#c') + [B(-3.0, 6.0, 14.0, 19.0, 12.8, 14.3, '#c')]
    els += [B(3.0, 13.0, 7.2, 12.0, 13.8, 8.8, '#k'), B(11.0, 13.0, 5.6, 15.0, 13.8, 10.4, '#k'),
            B(12.2, 13.0, 6.8, 13.8, 13.9, 9.2, '#c'), B(4.0, 13.0, 8.8, 5.4, 13.8, 10.8, '#k'),
            B(6.6, 13.0, 8.8, 8.0, 13.8, 10.2, '#k')]
    for x in (-5.0, 21.0):
        els += d.oct(B(x - 1.6, 12.6, 6.4, x + 1.6, 13.6, 9.6, '#i'))
        els += [B(x - 0.9, 13.6, 7.1, x + 0.9, 19.0, 8.9, '#w'),
                B(x - 0.5, 19.0, 7.5, x + 0.5, 20.8, 8.5, '#f', shade=False)]
    return G.model({'s': d.DEEPBRICK, 't': d.TUFF, 'c': d.CLOTH, 'k': 'minecraft:block/raw_gold_block',
                    'i': G.NS + 'dgn_iron', 'w': d.WAX, 'f': G.NS + 'dgn_flame'}, els,
                   particle=d.TUFF), [(8.0, 19.0, 8.0)]


def dgn_pew(G):
    """A kneeling bench two blocks long: a plank to kneel on, a rail worn pale where the hands went."""
    d = D()
    B = d.B
    els = d.tiled([-7.0, 2.0, 9.0], [23.0, 3.4, 14.0], '#p') + d.tiled([-7.0, 10.0, 3.0], [23.0, 11.6, 6.0], '#s')
    for x in (-6.0, 7.2, 20.4):
        els += [B(x, 0.0, 3.6, x + 1.6, 10.0, 5.4, '#d'), B(x, 0.0, 5.4, x + 1.6, 2.0, 13.6, '#d')]
    els += d.tiled([-7.0, 4.0, 3.8], [23.0, 9.0, 4.6], '#d')
    return G.model({'p': d.DARK, 'd': d.TAR, 's': d.SPRUCE}, els, particle=d.DARK)


def dgn_candle_stand(G):
    """An iron stand a block and a half high with a ring of five candles of different lengths."""
    d = D()
    B = d.B
    els = d.oct(B(4.4, 0.0, 4.4, 11.6, 1.0, 11.6, '#i')) + [B(7.3, 1.0, 7.3, 8.7, 18.0, 8.7, '#i')]
    els += d.oct(B(6.4, 8.0, 6.4, 9.6, 9.0, 9.6, '#i'))
    els += d.oct(B(2.6, 18.0, 2.6, 13.4, 19.0, 13.4, '#i'))
    for (x, z, h) in ((8.0, 8.0, 6.0), (3.8, 8.0, 3.4), (12.2, 8.0, 4.4), (8.0, 3.8, 2.4), (8.0, 12.2, 5.0)):
        els += [B(x - 0.9, 19.0, z - 0.9, x + 0.9, 19.0 + h, z + 0.9, '#w'),
                B(x - 0.5, 19.0 + h, z - 0.5, x + 0.5, 20.6 + h, z + 0.5, '#f', shade=False)]
    return G.model({'i': G.NS + 'dgn_iron', 'w': d.WAX, 'f': G.NS + 'dgn_flame'}, els,
                   particle=G.NS + 'dgn_iron'), [(8.0, 24.0, 8.0)]


def dgn_bookstand(G):
    """A reading stand with the book of the turnkeys who died down here, open at the last page written."""
    d = D()
    B, R = d.B, d.R
    els = d.oct(B(4.0, 0.0, 4.0, 12.0, 1.6, 12.0, '#d')) + [B(6.8, 1.6, 6.8, 9.2, 15.0, 9.2, '#d')]
    els.append(B(2.0, 14.6, 4.0, 14.0, 16.0, 12.6, '#d', r=R(22.5, 'x', 8.0, 14.6, 12.6)))
    els.append(d.face_box([2.6, 16.0, 4.6], [13.4, 17.2, 12.0], '#c', {'up': ('#b', [0, 0, 16, 16])},
                          rot=R(22.5, 'x', 8.0, 14.6, 12.6)))
    els += [B(2.0, 13.0, 12.6, 14.0, 15.2, 13.6, '#d')]
    return G.model({'d': d.TAR, 'c': 'minecraft:block/brown_terracotta', 'b': G.NS + 'dgn_book'}, els,
                   particle=d.TAR)


# ------------------------------------------------------------------------------------------------ later additions
def dgn_coal_heap(G):
    """Forge coal tipped against the wall, the shovel left standing in it."""
    d = D()
    B, R = d.B, d.R
    rng = random.Random(9109)
    els = [B(0.0, 0.0, 0.0, 16.0, 1.4, 16.0, '#c')]
    els += G._lumps(rng, 0.0, 16.0, 0.0, 16.0, 0.8, 8.0, 14, ('#c', '#c', '#a'), size=(3.0, 5.0))
    els += [B(10.4, 3.0, 9.4, 11.4, 17.0, 10.4, '#d', r=R(-22.5, 'z', 10.9, 3.0, 9.9)),
            B(8.6, 1.0, 8.4, 12.6, 4.4, 11.4, '#i', r=R(-22.5, 'z', 10.9, 3.0, 9.9))]
    return G.model({'c': d.COAL, 'a': G.NS + 'dgn_ash', 'd': d.TAR, 'i': G.NS + 'dgn_iron'}, els, particle=d.COAL)
