"""The dungeons' props, part l: the large rooms, the Warden's hall and the boss arena of Floor 1. Codes 9120..9159 (see dungeon_props.py: PARTS).

One function per name in _NAMES, each returning G.model(textures, elements, particle=...) or, for a lamp,
(model, [centre of the flame]). The helpers and textures of dungeon_props.py are there to use through D() (the
base module imports this one, so import it late).

What is here: the Execution Yard's gibbet, block and council stalls, the crown's struck banner; the Turnkey's
Hall's boards of keys, its wheel of keys and candles, the floor's key, the high seat, the heap of keys nobody
asked for any more, the strongbox; the Counting Hall's tally slates, its lectern with the great roll, the muster
rings in its floor and the great gate the Sentinel comes through.
"""
import random

BASE = 9120
ROOM = 40
_NAMES = (
    # the Execution Yard
    'dgn_gibbet', 'dgn_block', 'dgn_council_seat', 'dgn_banner',
    # the Turnkey's Hall
    'dgn_keywall', 'dgn_keywall_bare', 'dgn_keyring_lamp', 'dgn_great_key', 'dgn_high_seat', 'dgn_key_heap',
    'dgn_strongbox',
    # the Counting Hall
    'dgn_tally_wall', 'dgn_count_lectern', 'dgn_muster_ring', 'dgn_great_gate',
    # the Panopticon
    'dgn_beacon',
    # the Sentinel's Lockdown
    'dgn_lock_bars',
)
FOOT = {'dgn_gibbet': -16, 'dgn_high_seat': -16, 'dgn_great_gate': -16, 'dgn_beacon': -16,
        'dgn_lock_bars': -16}

BRASS = 'minecraft:block/raw_gold_block'
STONE = 'minecraft:block/polished_deepslate'


def D():
    import dungeon_props
    return dungeon_props


def paint(G):
    """Own textures: the struck banner's cloth, a slate full of tally strokes, old key brass."""
    def cloth(x, y):
        base = (112, 34, 30) if (x + y) % 2 else (98, 28, 26)
        if x in (0, 15):
            base = (70, 22, 22)
        if (x * 5 + y * 3) % 17 == 0:
            base = (84, 30, 28)
        return base
    G._paint('dgn_cloth', 9120, 4, cloth)

    def tally(x, y):
        base = G._mix((52, 56, 62), (40, 43, 50), ((x * 3 + y * 5) % 7) / 7.0)
        row = y % 5
        if row in (1, 2, 3) and x % 8 in (1, 3, 5, 7) and x < 15:
            base = (206, 204, 190)                              # a stroke of chalk
        if row == 2 and x % 8 in (0, 2, 4, 6) and (y // 5) % 2 == 0:
            base = (206, 204, 190)                              # the fifth stroke, across
        if y in (7, 12) and 1 <= x <= 14 and (x + y) % 5:
            base = G._mix(base, (150, 40, 34), 0.8)             # a row struck out in red
        return base
    G._paint('dgn_tally', 9121, 3, tally)

    def brass(x, y):
        base = G._mix((176, 138, 62), (128, 96, 44), ((x * 3 + y * 7) % 8) / 8.0)
        if (x * 5 + y * 11) % 13 == 0:
            base = (212, 178, 96)
        if (x + y * 3) % 17 == 0:
            base = (84, 70, 44)
        return base
    G._paint('dgn_brass', 9122, 5, brass)


def _key(B, x, y, z, long_, tex, flat='z'):
    """A key hanging from (x, y): a bow, a shank, a bit. `flat`: the axis it is thin along."""
    if flat == 'z':
        return [B(x - 0.9, y - 2.0, z, x + 0.9, y, z + 0.4, tex),
                B(x - 0.3, y - 2.0 - long_, z + 0.05, x + 0.3, y - 2.0, z + 0.35, tex),
                B(x + 0.3, y - 2.0 - long_, z + 0.05, x + 1.1, y - 1.0 - long_, z + 0.35, tex)]
    return [B(x, y - 2.0, z - 0.9, x + 0.4, y, z + 0.9, tex),
            B(x + 0.05, y - 2.0 - long_, z - 0.3, x + 0.35, y - 2.0, z + 0.3, tex),
            B(x + 0.05, y - 2.0 - long_, z + 0.3, x + 0.35, y - 1.0 - long_, z + 1.1, tex)]


# ------------------------------------------------------------------------------------------------ the yard
def dgn_gibbet(G):
    """The yard's gibbet: two posts on sole beams, the cross beam with its braces, three ropes. One was cut."""
    d = D()
    B, R, tiled = d.B, d.R, d.tiled
    T, Rp, I = '#t', '#r', '#i'
    els = tiled([-12.0, -14.0, 6.5], [-9.0, 30.0, 9.5], T) + tiled([25.0, -14.0, 6.5], [28.0, 30.0, 9.5], T)
    els += tiled([-15.0, 28.0, 6.0], [31.0, 31.6, 10.0], T)
    els += [B(-13.0, -16.0, 0.0, -8.0, -14.0, 16.0, T), B(24.0, -16.0, 0.0, 29.0, -14.0, 16.0, T)]
    els += [B(-9.0, 18.0, 7.2, 2.0, 20.0, 8.8, T, r=R(45, 'z', -9.0, 19.0, 8.0)),
            B(14.0, 18.0, 7.2, 25.0, 20.0, 8.8, T, r=R(-45, 'z', 25.0, 19.0, 8.0)),
            B(-11.2, -14.0, 1.0, -9.8, -4.0, 2.4, T, r=R(-22.5, 'x', -10.5, -14.0, 1.7)),
            B(26.2, -14.0, 13.6, 27.6, -4.0, 15.0, T, r=R(22.5, 'x', 26.9, -14.0, 14.3))]
    for x, low in ((3.0, 10.0), (13.0, 14.0)):
        els += [B(x - 0.5, low + 5.0, 7.5, x + 0.5, 28.0, 8.5, Rp),
                B(x - 2.0, low, 7.6, x + 2.0, low + 1.0, 8.4, Rp), B(x - 2.0, low + 4.0, 7.6, x + 2.0, low + 5.0, 8.4, Rp),
                B(x - 2.0, low + 1.0, 7.6, x - 1.0, low + 4.0, 8.4, Rp), B(x + 1.0, low + 1.0, 7.6, x + 2.0, low + 4.0, 8.4, Rp),
                B(x - 0.9, 27.6, 7.1, x + 0.9, 32.0, 8.9, Rp)]
    els += [B(8.0 - 0.5, 23.0, 7.5, 8.5, 28.0, 8.5, Rp), B(7.1, 27.6, 7.1, 8.9, 32.0, 8.9, Rp)]      # the cut one
    els += [B(-12.6, 4.0, 6.0, -8.4, 5.4, 10.0, I), B(24.4, 4.0, 6.0, 28.6, 5.4, 10.0, I)]
    return G.model({'t': d.TAR, 'r': G.ROPE, 'i': G.NS + 'dgn_iron'}, els, particle=d.TAR)


def dgn_block(G):
    """The headsman's block, hollowed by use, and his axe left leaning on it."""
    d = D()
    B, R = d.B, d.R
    T, S, I = '#t', '#s', '#i'
    els = d.oct(B(3.0, 0.0, 3.0, 12.0, 6.4, 12.0, T))
    els += [B(5.0, 6.4, 3.6, 10.0, 7.2, 5.6, T), B(5.0, 6.4, 10.4, 10.0, 7.2, 12.0, T)]
    els += [B(12.6, 0.0, 7.3, 13.8, 17.0, 8.7, '#h', r=R(22.5, 'z', 13.2, 0.0, 8.0)),
            B(9.4, 12.6, 7.5, 14.4, 17.6, 8.5, S, r=R(22.5, 'z', 13.2, 0.0, 8.0)),
            B(8.6, 12.0, 7.7, 9.6, 18.2, 8.3, S, r=R(22.5, 'z', 13.2, 0.0, 8.0))]
    els.append(B(2.4, 1.6, 2.4, 12.6, 2.6, 12.6, I))
    return G.model({'t': d.TAR, 's': d.STEEL, 'i': G.NS + 'dgn_iron', 'h': d.DARK}, els, particle=d.TAR)


def dgn_council_seat(G):
    """Two stalls of the council's gallery: a bench under a high panelled back, arm rests between the seats, the
    cushions gone grey with ash and red where nobody sat."""
    d = D()
    B, tiled = d.B, d.tiled
    Dk, C, I = '#d', '#c', '#i'
    els = tiled([-8.0, 0.0, 1.0], [24.0, 26.0, 3.2], Dk)
    els += tiled([-8.0, 0.0, 3.2], [24.0, 6.4, 14.0], Dk)
    els += [B(-7.0, 6.4, 4.0, 7.0, 7.4, 13.4, C), B(9.0, 6.4, 4.0, 23.0, 7.4, 13.4, C)]
    for x in (-8.0, 7.2, 22.4):
        els += [B(x, 6.4, 3.2, x + 1.6, 12.0, 14.4, Dk), B(x - 0.3, 12.0, 3.0, x + 1.9, 13.0, 14.8, Dk)]
    els += tiled([-8.6, 26.0, 0.6], [24.6, 28.0, 3.8], Dk)
    for x in (-8.6, 7.0, 22.6):
        els.append(B(x, 28.0, 1.2, x + 2.0, 30.4, 3.2, I))
    els += [B(-5.0, 14.0, 3.2, 5.0, 23.0, 3.6, '#p'), B(11.0, 14.0, 3.2, 21.0, 23.0, 3.6, '#p')]
    return G.model({'d': d.DARK, 'c': G.NS + 'dgn_cloth', 'i': G.NS + 'dgn_iron', 'p': d.TAR}, els, particle=d.DARK)


def dgn_banner(G):
    """The crown's banner on the wall (z = 0), torn at the foot, the crown on it struck through with pitch."""
    d = D()
    B, R, tiled = d.B, d.R, d.tiled
    C, I = '#c', '#i'
    els = [B(-2.0, 29.0, 0.4, 18.0, 30.4, 1.8, I), B(-2.6, 28.6, 0.2, -1.4, 30.8, 2.0, I), B(17.4, 28.6, 0.2, 18.6, 30.8, 2.0, I)]
    els += tiled([0.0, 4.0, 0.8], [16.0, 29.0, 1.3], C)
    els += [B(0.0, -4.0, 0.8, 4.4, 4.0, 1.3, C), B(6.0, 0.0, 0.8, 10.6, 4.0, 1.3, C), B(12.0, -9.0, 0.8, 16.0, 4.0, 1.3, C)]
    P = '#p'
    els += [B(4.0, 16.0, 1.3, 12.0, 18.0, 1.6, P), B(4.0, 18.0, 1.3, 5.6, 21.6, 1.6, P), B(7.2, 18.0, 1.3, 8.8, 22.6, 1.6, P),
            B(10.4, 18.0, 1.3, 12.0, 21.6, 1.6, P)]
    els.append(B(1.0, 17.6, 1.6, 15.0, 19.6, 1.9, '#k', r=R(22.5, 'z', 8.0, 18.6, 1.7)))
    return G.model({'c': G.NS + 'dgn_cloth', 'i': G.NS + 'dgn_iron', 'p': d.WAX, 'k': G.NS + 'dgn_socket'}, els,
                   particle=G.NS + 'dgn_cloth')


# ------------------------------------------------------------------------------------------- the court of keys
def _keywall(G, share, seed):
    d = D()
    B, tiled = d.B, d.tiled
    Dk, I, K, P = '#d', '#i', '#k', '#p'
    els = tiled([-8.0, 0.0, 0.0], [24.0, 24.0, 1.0], Dk)
    els += tiled([-8.6, -0.6, 0.0], [24.6, 0.8, 1.4], I) + tiled([-8.6, 23.2, 0.0], [24.6, 24.6, 1.4], I)
    els += [B(-8.6, 0.8, 0.0, -7.4, 23.2, 1.4, I), B(23.4, 0.8, 0.0, 24.6, 23.2, 1.4, I)]
    rng = random.Random(seed)
    for row, y in enumerate((20.6, 14.8, 9.0)):
        els += tiled([-6.6, y, 1.0], [22.6, y + 0.6, 1.8], I)
        for i in range(9):
            x = -5.4 + i * 3.3
            if rng.random() < share:
                els += _key(B, x, y + 0.1, 1.2 + (i % 2) * 0.3, rng.choice((1.6, 2.2, 2.8)), K)
            elif rng.random() < 0.5:
                els.append(B(x - 0.7, y - 2.2, 1.0, x + 0.7, y - 0.6, 1.2, P))       # only its tag is left
    return G.model({'d': d.DARK, 'i': G.NS + 'dgn_iron', 'k': G.NS + 'dgn_brass', 'p': G.NS + 'dgn_roll'}, els,
                   particle=d.DARK)


def dgn_keywall(G):
    """A board of keys on the wall (z = 0), two blocks wide: three rails, a key for every door of a wing."""
    return _keywall(G, 0.86, 9124)


def dgn_keywall_bare(G):
    """The same board stripped: a handful of keys, the tags of the rest."""
    return _keywall(G, 0.22, 9125)


def dgn_keyring_lamp(G):
    """The wheel of keys: an iron hoop on a chain (from y = 32), four tallow stubs burning on it, keys of every
    size hung round its rim. The hall's light."""
    d = D()
    B, R = d.B, d.R
    I, K, Wx, F = '#i', '#k', '#w', '#f'
    cx, cz, y = 8.0, 8.0, 19.0
    els = d.links(cx, cz, 23.0, 32.0, I, k=1.2)
    els += [B(cx - 0.6, 20.0, cz - 0.6, cx + 0.6, 23.0, cz + 0.6, I)]
    els += [B(cx - 12.0, y + 0.3, cz - 0.5, cx + 12.0, y + 0.9, cz + 0.5, I), B(cx - 0.5, y + 0.3, cz - 12.0, cx + 0.5, y + 0.9, cz + 12.0, I)]
    for (a, b) in ((cx - 5.0, cx + 5.0),):
        els += [B(a, y, cz - 12.6, b, y + 1.2, cz - 11.4, I), B(a, y, cz + 11.4, b, y + 1.2, cz + 12.6, I),
                B(cx - 12.6, y, a, cx - 11.4, y + 1.2, b, I), B(cx + 11.4, y, a, cx + 12.6, y + 1.2, b, I)]
    for sx in (-1, 1):
        for sz in (-1, 1):
            px, pz = cx + sx * 8.5, cz + sz * 8.5
            els.append(B(px - 5.0, y, pz - 0.6, px + 5.0, y + 1.2, pz + 0.6, I, r=R(45 if sx * sz > 0 else -45, 'y', px, y + 0.6, pz)))
    for (dx, dz) in ((0, -12), (0, 12), (-12, 0), (12, 0)):
        px, pz = cx + dx, cz + dz
        els += [B(px - 1.2, y + 1.2, pz - 1.2, px + 1.2, y + 1.9, pz + 1.2, I),
                B(px - 0.7, y + 1.9, pz - 0.7, px + 0.7, y + 4.4, pz + 0.7, Wx),
                B(px - 0.45, y + 4.4, pz - 0.45, px + 0.45, y + 6.2, pz + 0.45, F, shade=False)]
    rng = random.Random(9126)
    spots = [(-4.0, -12.0, 'x'), (4.0, -12.0, 'x'), (-4.0, 12.0, 'x'), (4.0, 12.0, 'x'), (-12.0, -4.0, 'z'), (-12.0, 4.0, 'z'),
             (12.0, -4.0, 'z'), (12.0, 4.0, 'z'), (-8.5, -8.5, 'x'), (8.5, 8.5, 'x'), (-8.5, 8.5, 'z'), (8.5, -8.5, 'z'),
             (0.0, -6.0, 'x'), (6.0, 0.0, 'z')]
    for (dx, dz, along) in spots:
        hang = rng.choice((2.0, 3.2, 4.6))
        px, pz = cx + dx, cz + dz
        els.append(B(px - 0.15, y - hang, pz - 0.15, px + 0.15, y, pz + 0.15, I))
        els += _key(B, px - (0.2 if along == 'z' else 0.0), y - hang, pz - (0.2 if along == 'x' else 0.0),
                    rng.choice((2.4, 3.2, 4.0)), K, flat='z' if along == 'x' else 'x')
    return (G.model({'i': G.NS + 'dgn_iron', 'k': G.NS + 'dgn_brass', 'w': d.WAX, 'f': G.NS + 'dgn_flame'}, els,
                    particle=G.NS + 'dgn_iron'), [(cx, y + 4.0, cz)])


def dgn_great_key(G):
    """The floor's key on its two hooks (the wall at z = 0): as long as a man, its bow a ring you could put an
    arm through. Whoever holds it opens the Counting Hall."""
    d = D()
    B, tiled = d.B, d.tiled
    I, K = '#i', '#k'
    els = [B(-1.0, 9.0, 0.0, 0.6, 15.0, 0.8, I), B(-1.0, 9.0, 0.8, 0.6, 10.4, 4.6, I), B(-1.0, 10.4, 3.6, 0.6, 12.0, 4.6, I),
           B(17.0, 9.0, 0.0, 18.6, 15.0, 0.8, I), B(17.0, 9.0, 0.8, 18.6, 10.4, 4.6, I), B(17.0, 10.4, 3.6, 18.6, 12.0, 4.6, I)]
    els += tiled([-6.0, 10.4, 1.4], [27.0, 12.4, 3.2], K)
    els += [B(-15.0, 7.0, 1.4, -6.0, 8.8, 3.2, K), B(-15.0, 14.0, 1.4, -6.0, 15.8, 3.2, K), B(-15.0, 8.8, 1.4, -13.2, 14.0, 3.2, K),
            B(-7.8, 8.8, 1.4, -6.0, 14.0, 3.2, K), B(-6.6, 9.6, 1.0, -4.6, 13.2, 3.6, K), B(4.0, 9.8, 1.1, 5.4, 13.0, 3.5, K)]
    els += [B(20.0, 4.0, 1.5, 22.4, 10.4, 3.1, K), B(22.4, 4.0, 1.5, 24.0, 7.0, 3.1, K), B(24.0, 4.0, 1.5, 26.6, 10.4, 3.1, K),
            B(27.0, 9.6, 1.0, 28.6, 13.2, 3.6, K)]
    return G.model({'i': G.NS + 'dgn_iron', 'k': G.NS + 'dgn_brass'}, els, particle=G.NS + 'dgn_brass')


def dgn_high_seat(G):
    """The Head Turnkey's seat: a chair of black oak under iron on two steps of stone, a back as high as a door
    with the prison's key let into it, spikes along its head."""
    d = D()
    B, tiled = d.B, d.tiled
    Dk, I, K, C, S = '#d', '#i', '#k', '#c', '#s'
    els = tiled([-6.0, -16.0, -4.0], [22.0, -13.0, 24.0], S) + tiled([-2.0, -13.0, 0.0], [18.0, -10.0, 20.0], S)
    els += tiled([1.0, -10.0, 3.0], [15.0, -3.0, 15.0], Dk)
    els += [B(2.0, -3.0, 5.0, 14.0, -2.0, 14.6, C)]
    els += [B(0.0, -10.0, 3.0, 2.0, 4.0, 15.4, Dk), B(14.0, -10.0, 3.0, 16.0, 4.0, 15.4, Dk),
            B(-0.4, 4.0, 2.6, 2.4, 5.2, 16.0, I), B(13.6, 4.0, 2.6, 16.4, 5.2, 16.0, I)]
    els += tiled([0.0, -10.0, 1.0], [16.0, 27.0, 3.4], Dk)
    for y in (-1.0, 12.0, 24.0):
        els.append(B(-0.5, y, 0.8, 16.5, y + 1.6, 3.8, I))
    els += [B(-0.5, -10.0, 0.8, 1.1, 27.0, 3.8, I), B(14.9, -10.0, 0.8, 16.5, 27.0, 3.8, I)]
    els += [B(6.0, 18.0, 3.4, 10.0, 19.2, 4.0, K), B(6.0, 21.8, 3.4, 10.0, 23.0, 4.0, K), B(6.0, 19.2, 3.4, 7.2, 21.8, 4.0, K),
            B(8.8, 19.2, 3.4, 10.0, 21.8, 4.0, K), B(7.4, 4.0, 3.4, 8.6, 18.0, 4.0, K), B(8.6, 4.0, 3.4, 10.6, 5.4, 4.0, K),
            B(8.6, 7.0, 3.4, 10.0, 8.4, 4.0, K)]
    for x in (0.4, 4.2, 8.0, 11.8, 15.6):
        els.append(B(x - 0.6, 27.0, 1.6, x + 0.6, 31.0, 2.8, I))
    return G.model({'d': d.TAR, 'i': G.NS + 'dgn_iron', 'k': G.NS + 'dgn_brass', 'c': G.NS + 'dgn_cloth', 's': STONE},
                   els, particle=d.TAR)


def dgn_key_heap(G):
    """Keys nobody will ask for again, tipped out on the floor: a heap of brass, a few rings still strung."""
    d = D()
    B, R = d.B, d.R
    K, I = '#k', '#i'
    rng = random.Random(9129)
    els = G._lumps(rng, 1.0, 15.0, 1.0, 15.0, 0.0, 4.6, 12, (K, K, I), size=(2.6, 4.4))
    for _ in range(9):
        x, z = rng.uniform(0.0, 13.0), rng.uniform(0.0, 13.0)
        a = rng.choice((0, 22.5, -22.5, 45, -45))
        e = B(x, 0.0, z, x + 4.6, 0.5, z + 0.7, K)
        f = B(x - 1.4, 0.0, z - 0.6, x + 0.2, 0.5, z + 1.3, K)
        for el in (e, f):
            if a:
                el['rotation'] = R(a, 'y', x + 1.6, 0.25, z + 0.35)
        els += [e, f]
    els += [B(11.0, 0.0, 2.0, 16.0, 0.6, 2.8, I), B(11.0, 0.0, 6.2, 16.0, 0.6, 7.0, I), B(11.0, 0.0, 2.8, 11.8, 0.6, 6.2, I),
            B(15.2, 0.0, 2.8, 16.0, 0.6, 6.2, I)]
    return G.model({'k': G.NS + 'dgn_brass', 'i': G.NS + 'dgn_iron'}, els, particle=G.NS + 'dgn_brass')


def dgn_strongbox(G):
    """An iron-bound coffer: three straps over a domed lid, a lock the size of a fist."""
    d = D()
    B = d.B
    Dk, I, Rr = '#d', '#i', '#r'
    els = [B(1.0, 0.0, 3.0, 15.0, 7.6, 13.0, Dk), B(0.6, 7.6, 2.6, 15.4, 9.6, 13.4, Dk), B(1.6, 9.6, 3.6, 14.4, 10.8, 12.4, Dk)]
    for x in (2.2, 7.2, 12.2):
        els += [B(x, 0.0, 2.7, x + 1.6, 9.8, 13.3, I), B(x, 9.6, 3.4, x + 1.6, 11.0, 12.6, I)]
    els += [B(6.6, 4.4, 13.3, 9.4, 7.8, 14.2, Rr), B(7.6, 5.2, 14.2, 8.4, 6.4, 14.4, '#k'),
            B(0.2, 4.0, 6.4, 1.0, 5.0, 9.6, I), B(15.0, 4.0, 6.4, 15.8, 5.0, 9.6, I)]
    return G.model({'d': d.DARK, 'i': G.NS + 'dgn_iron', 'r': G.NS + 'dgn_rust', 'k': G.NS + 'dgn_socket'}, els,
                   particle=d.DARK)


# ------------------------------------------------------------------------------------------- the Counting Hall
def dgn_tally_wall(G):
    """A slate of the count on the wall (z = 0), two blocks wide: fives of chalk strokes row on row, rows struck
    out in red, a ledge with the last stub of chalk."""
    d = D()
    B, tiled = d.B, d.tiled
    Dk = '#d'
    els = tiled([-8.0, 2.0, 0.0], [24.0, 24.0, 0.9], '#s')
    els += tiled([-8.8, 1.0, 0.0], [24.8, 2.2, 2.6], Dk) + tiled([-8.8, 23.8, 0.0], [24.8, 25.0, 1.4], Dk)
    els += [B(-8.8, 2.2, 0.0, -7.8, 23.8, 1.4, Dk), B(23.8, 2.2, 0.0, 24.8, 23.8, 1.4, Dk), B(3.0, 2.2, 1.4, 4.6, 2.7, 2.0, '#w')]
    return G.model({'s': G.NS + 'dgn_tally', 'd': d.TAR, 'w': d.WAX}, els, particle=G.NS + 'dgn_tally')


def dgn_count_lectern(G):
    """The lectern of the count: the great roll lies open on it and runs down its front to a heap on the floor."""
    d = D()
    B, R, tiled = d.B, d.R, d.tiled
    Dk, P, I = '#d', '#p', '#i'
    els = d.oct(B(3.6, 0.0, 3.6, 12.4, 1.6, 12.4, Dk)) + [B(6.6, 1.6, 6.6, 9.4, 15.0, 9.4, Dk), B(5.6, 13.0, 5.6, 10.4, 15.0, 10.4, Dk)]
    tilt = R(22.5, 'x', 8.0, 15.0, 8.0)
    els += [B(0.6, 15.0, 2.0, 15.4, 16.4, 14.0, Dk, r=tilt), B(0.6, 16.4, 13.0, 15.4, 17.6, 14.0, Dk, r=tilt),
            B(2.0, 16.4, 2.6, 14.0, 16.8, 13.0, P, r=tilt)]
    els += tiled([3.0, 1.0, 14.6], [13.0, 12.6, 15.0], P)
    els += [B(3.0, 0.0, 13.0, 13.0, 1.0, 19.0, P), B(2.6, 0.0, 19.0, 13.4, 2.4, 21.4, P)]
    els += [B(13.4, 17.6, 3.0, 15.0, 19.6, 4.6, I)]
    return G.model({'d': d.TAR, 'p': G.NS + 'dgn_roll', 'i': G.NS + 'dgn_iron'}, els, particle=d.TAR)


def dgn_muster_ring(G):
    """A ring let into the floor where one of the counted stood: a plate, a staple, the ring, three links."""
    d = D()
    B, R = d.B, d.R
    I, Rr = '#i', '#r'
    els = [B(4.6, 0.0, 4.6, 11.4, 0.5, 11.4, I), B(7.2, 0.5, 6.6, 8.8, 1.8, 7.6, I), B(7.2, 0.5, 8.4, 8.8, 1.8, 9.4, I),
           B(7.2, 1.4, 6.6, 8.8, 2.0, 9.4, I)]
    els += [B(5.0, 0.5, 9.6, 11.0, 1.2, 10.4, Rr), B(5.0, 0.5, 13.6, 11.0, 1.2, 14.4, Rr), B(5.0, 0.5, 10.4, 5.8, 1.2, 13.6, Rr),
            B(10.2, 0.5, 10.4, 11.0, 1.2, 13.6, Rr)]
    els += [B(11.0, 0.0, 11.4, 13.4, 0.6, 12.2, I, r=R(22.5, 'y', 11.0, 0.3, 11.8)),
            B(12.8, 0.0, 12.4, 15.2, 0.6, 13.2, I, r=R(45, 'y', 12.8, 0.3, 12.8)),
            B(14.2, 0.0, 14.2, 16.4, 0.6, 15.0, I)]
    return G.model({'i': G.NS + 'dgn_iron', 'r': G.NS + 'dgn_rust'}, els, particle=G.NS + 'dgn_iron')


def dgn_great_gate(G):
    """The Counting Hall's inner gate: a portcullis of bars as thick as a wrist, three blocks square in the model
    (x and y -16..32); scale 7/3 fills the arch of seven by seven. The Sentinel comes through it."""
    d = D()
    B, tiled = d.B, d.tiled
    I, Rr = '#i', '#r'
    els = []
    for i in range(9):
        x = -14.6 + i * 5.65
        els += tiled([x - 1.0, -13.6, 7.0], [x + 1.0, 32.0, 9.0], I)
        els.append(B(x - 0.6, -16.0, 7.4, x + 0.6, -13.6, 8.6, Rr))
    for y in (-9.0, 1.0, 11.0, 21.0, 29.6):
        els += tiled([-16.0, y, 6.6], [32.0, y + 2.0, 9.4], I)
    for i in range(0, 9, 2):
        x = -14.6 + i * 5.65
        for y in (-9.0, 11.0, 29.6):
            els.append(B(x - 1.4, y - 0.3, 6.2, x + 1.4, y + 2.3, 9.8, Rr))
    return G.model({'i': G.NS + 'dgn_iron', 'r': G.NS + 'dgn_rust'}, els, particle=G.NS + 'dgn_iron')


# ------------------------------------------------------------------------------------------------ the Panopticon
def dgn_beacon(G):
    """The watch tower's light: a fire basket the height of a man on a forged stem, coals to its brim, a hood of
    iron over it so the light falls outward on the cells and not up."""
    d = D()
    B, R = d.B, d.R
    I, E = '#i', '#e'
    els = d.oct(B(2.0, -16.0, 2.0, 14.0, -14.6, 14.0, I)) + [B(6.6, -14.6, 6.6, 9.4, 2.0, 9.4, I)]
    for (x, z, ax, sgn) in ((8.0, 3.0, 'x', -1), (8.0, 13.0, 'x', 1), (3.0, 8.0, 'z', 1), (13.0, 8.0, 'z', -1)):
        els.append(B(x - 0.6, -14.6, z - 0.6, x + 0.6, -4.0, z + 0.6, I, r=R(22.5 * sgn, ax, 8.0, -4.0, 8.0)))
    els += d.oct(B(1.6, 2.0, 1.6, 14.4, 3.2, 14.4, I))
    for k in range(5):
        a = 1.4 + k * 3.05
        els += [B(a, 3.2, 1.0, a + 1.0, 11.0, 2.0, I), B(a, 3.2, 14.0, a + 1.0, 11.0, 15.0, I),
                B(1.0, 3.2, a, 2.0, 11.0, a + 1.0, I), B(14.0, 3.2, a, 15.0, 11.0, a + 1.0, I)]
    els += [B(0.8, 11.0, 0.8, 15.2, 12.2, 2.0, I), B(0.8, 11.0, 14.0, 15.2, 12.2, 15.2, I),
            B(0.8, 11.0, 2.0, 2.0, 12.2, 14.0, I), B(14.0, 11.0, 2.0, 15.2, 12.2, 14.0, I)]
    els.append(B(2.0, 3.2, 2.0, 14.0, 9.4, 14.0, E, shade=False))
    rng = random.Random(9135)
    coals = G._lumps(rng, 2.0, 14.0, 2.0, 14.0, 9.4, 13.4, 12, (E, E, '#c'), size=(2.4, 3.8))
    for e in coals:
        e['shade'] = False
    els += coals
    for (x, z) in ((1.4, 1.4), (14.6, 1.4), (1.4, 14.6), (14.6, 14.6)):
        els.append(B(x - 0.5, 12.2, z - 0.5, x + 0.5, 22.0, z + 0.5, I))
    els += d.oct(B(-1.0, 22.0, -1.0, 17.0, 23.2, 17.0, I)) + d.oct(B(3.0, 23.2, 3.0, 13.0, 25.0, 13.0, I))
    els.append(B(6.8, 25.0, 6.8, 9.2, 28.0, 9.2, I))
    return (G.model({'i': G.NS + 'dgn_iron', 'e': G.NS + 'dgn_embers', 'c': d.COAL}, els, particle=G.NS + 'dgn_iron'),
            [(8.0, 12.0, 8.0)])


# ------------------------------------------------------------------------------------------- the Sentinel's fight
def dgn_lock_bars(G):
    """Lockdown: a length of the bars that shoot up out of the Counting Hall's floor lines. Three blocks long
    (x -16..32) and three high (y -16..32), a hand thick; eight bars with forged points, bound by two flat rails and
    shod with a sill that stays level with the floor. The run sets them end to end along a line and lifts them."""
    d = D()
    B, R = d.B, d.R
    I, Rr = '#i', '#r'
    els = [B(-16.0, -16.0, 6.6, 32.0, -14.8, 9.4, Rr)]
    for i in range(8):
        x = -13.0 + i * 6.0
        tall = 29.0 if i % 2 == 0 else 26.4
        els.append(B(x - 1.0, -14.8, 7.0, x + 1.0, tall, 9.0, I))
        # the point: a square spike turned on its corner
        els.append(B(x - 0.9, tall - 0.9, 7.1, x + 0.9, tall + 0.9, 8.9, I, r=R(45, 'z', x, tall, 8.0)))
        els.append(B(x - 0.4, tall + 0.6, 7.6, x + 0.4, tall + 3.0, 8.4, I))
    for y in (-6.0, 16.0):
        els.append(B(-16.0, y, 6.7, 32.0, y + 1.8, 9.3, I))
        for i in range(8):
            x = -13.0 + i * 6.0
            els.append(B(x - 1.3, y - 0.3, 6.4, x + 1.3, y + 2.1, 9.6, Rr))
    return G.model({'i': G.NS + 'dgn_iron', 'r': G.NS + 'dgn_rust'}, els, particle=G.NS + 'dgn_iron')
