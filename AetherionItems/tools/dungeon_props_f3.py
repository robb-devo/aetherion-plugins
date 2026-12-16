"""The dungeons' props, part f3: Floor 3, the Throne of Ashes. Codes 9300..9389 (see dungeon_props.py: PARTS).

One function per name in _NAMES, each returning G.model(textures, elements, particle=...) or, for a lamp,
(model, [centre of the flame]). The helpers and textures of dungeon_props.py are there to use through D() (the
base module imports this one, so import it late).

The court's things and what the fire left of them: blackened gilt, charred wood, pale ash, the old kings in dark
stone with every face struck off. Nothing here burns with a flame: the light is ember, in bowls, cups and the
cracks of the floor. The court itself is still here, as ash: seated, kneeling, standing where the fire found it.
"""
import math
import random

from gen_hub_props import tiled

BASE = 9300
ROOM = 90
_NAMES = (
    # light
    'dgn3_ember_bowl', 'dgn3_lamp_wall', 'dgn3_chandelier', 'dgn3_chandelier_fallen', 'dgn3_ember_seam',
    # doors and gates (three blocks wide in the model; set with scale 5/3 into a door mouth)
    'dgn3_gate', 'dgn3_door',
    # the feast
    'dgn3_table_long', 'dgn3_table_broken', 'dgn3_chair', 'dgn3_chair_ash', 'dgn3_chair_fallen',
    # the court, as ash
    'dgn3_ash_kneel', 'dgn3_ash_stand', 'dgn3_ash_heap', 'dgn3_footprints',
    # the kings
    'dgn3_statue_king', 'dgn3_statue_king_b', 'dgn3_statue_broken', 'dgn3_bust', 'dgn3_chips',
    # the council
    'dgn3_council_seat', 'dgn3_round_table',
    # the fire's work
    'dgn3_beam_fallen', 'dgn3_banner', 'dgn3_slag',
)
FOOT = {'dgn3_gate': -16, 'dgn3_door': -16, 'dgn3_statue_king': -16, 'dgn3_statue_king_b': -16,
        'dgn3_statue_broken': -16}

BLACK = 'minecraft:block/polished_blackstone'
ROUGH = 'minecraft:block/blackstone'
COAL = 'minecraft:block/coal_block'
GOLD = 'minecraft:block/gold_block'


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


def glow(els):
    for e in els:
        e['shade'] = False
    return els


def embers(cx, cz, y, r, seed, n=6):
    """A heap of live embers on a dish at height y."""
    rng = random.Random(seed)
    els = glow(oct(B(cx - r, y, cz - r, cx + r, y + 1.4, cz + r, '#e')))
    els += glow(D_lumps(rng, cx - r, cx + r, cz - r, cz + r, y + 1.2, y + 3.4, n, ('#e', '#e', '#c'),
                        size=(1.6, 2.6)))
    return els


_G = None


def D_lumps(*a, **k):
    return _G._lumps(*a, **k)


# ---------------------------------------------------------------------------------------------------- textures
def paint(G):
    global _G
    _G = G

    def gilt(x, y):
        base = G._mix((52, 42, 34), (34, 30, 30), ((x * 5 + y * 3) % 7) / 7.0)
        if (x * 7 + y * 5) % 11 in (0, 1):
            base = (206, 152, 56)
        if (x * 3 + y * 11) % 17 == 0:
            base = (244, 206, 110)
        if (x + y * 7) % 13 == 0:
            base = (132, 92, 40)
        return base
    G._paint('dgn3_gilt', 9300, 5, gilt)

    def gold(x, y):
        base = G._mix((226, 172, 62), (170, 118, 40), ((x * 3 + y * 5) % 7) / 7.0)
        if (x * 7 + y * 3) % 13 == 0:
            base = (70, 52, 36)
        if (x + y * 5) % 17 == 0:
            base = (252, 226, 140)
        return base
    G._paint('dgn3_gold', 9301, 5, gold)

    def char(x, y):
        base = G._mix((30, 27, 27), (17, 16, 17), ((x * 3 + y * 7) % 5) / 5.0)
        if x % 5 == 4 or (y + (x // 5) * 3) % 7 == 6:
            base = (60, 56, 54)                                  # the craze of burnt wood
        if (x * 7 + y * 13) % 41 == 0:
            base = (236, 104, 34)
        return base
    G._paint('dgn3_char', 9302, 4, char)

    def ash(x, y):
        base = G._mix((182, 178, 172), (146, 143, 140), ((x * 3 + y * 5) % 7) / 7.0)
        if (x * 7 + y * 5) % 19 == 0:
            base = (104, 100, 100)
        if (x * 5 + y * 11) % 23 == 0:
            base = (212, 208, 200)
        return base
    G._paint('dgn3_ash', 9303, 5, ash)

    def stone(x, y):
        base = G._mix((78, 76, 88), (58, 56, 68), ((x * 5 + y * 3) % 7) / 7.0)
        if (x + y * 3) % 16 == 15:
            base = (44, 42, 52)
        return base
    G._paint('dgn3_stone', 9304, 4, stone)

    def scar(x, y):
        base = G._mix((158, 154, 160), (128, 124, 132), ((x * 3 + y * 7) % 5) / 5.0)
        if (x * 2 + y) % 5 == 0 or (x - y * 2) % 7 == 0:
            base = (70, 66, 76)                                  # chisel strokes, this way and that
        return base
    G._paint('dgn3_scar', 9305, 5, scar)

    def ember(x, y):
        if (x * 7 + y * 5) % 9 in (0, 1, 2) or (x + y * 3) % 5 == 0:
            return G._mix((255, 214, 120), (242, 112, 32), ((x * 3 + y) % 4) / 4.0)
        return G._mix((120, 44, 24), (58, 28, 24), ((x * 3 + y) % 5) / 5.0)
    G._paint('dgn3_ember', 9306, 5, ember)

    def seam(x, y):
        # a crack that forks: its heart ember, its lips char, the rest nothing
        d = min(abs(y - (7.5 + 2.6 * math.sin(x * 0.55) + (x - 8) * 0.12)),
                abs((x - 10.5) - (y - 9) * 0.9) + (0 if y > 8 else 9),
                abs((x - 4.5) + (y - 6) * 0.8) + (0 if y < 7 else 9))
        if d < 0.75:
            return G._mix((255, 208, 110), (244, 120, 36), ((x * 3 + y) % 3) / 3.0)
        if d < 1.7:
            return (30, 22, 22, 235)
        return None
    G._paint('dgn3_seam', 9307, 4, seam)

    def prints(x, y):
        # a square of ash (the colour of the film on the floors) with two feet pressed into it, a pace apart
        for (cx, cy) in ((4.5, 11.0), (11.0, 4.0)):
            if (abs(x - cx) <= 1.2 and -2.2 <= y - cy <= 1.6) or (abs(x - cx) <= 0.9 and 2.4 <= y - cy <= 3.6):
                return (50, 48, 50)
        return G._mix((146, 146, 140), (134, 134, 128), ((x * 3 + y * 5) % 4) / 4.0)
    G._paint('dgn3_prints', 9308, 3, prints)

    def cloth(x, y):
        # a court banner: the crown on dark red; the fire took its lower half
        burn = 9.5 + 2.2 * math.sin(x * 1.3) + (1.5 if x in (3, 4, 11) else 0)
        if y > burn + 1:
            return None
        if y > burn - 0.6:
            return (240, 128, 40)
        if y > burn - 2.2:
            return (26, 22, 22)
        base = (96, 30, 30) if y % 4 < 3 else (70, 24, 26)
        if x in (0, 15):
            base = (160, 120, 50)
        crown = (5 <= y <= 6 and 4 <= x <= 11) or (y in (2, 3, 4) and x in (4, 7, 8, 11)) or (y == 1 and x in (7, 8))
        if crown:
            base = (226, 170, 60)
        return base
    G._paint('dgn3_cloth', 9309, 4, cloth)

    def plate(x, y):
        base = G._mix((196, 148, 58), (150, 108, 44), ((x * 3 + y * 5) % 7) / 7.0)
        if x in (0, 15) or y in (0, 15):
            return (60, 44, 34)
        if y in (5, 6, 9, 10) and 2 <= x <= 13 and (x * 5 + y // 2) % 4:
            base = (58, 42, 34)                                  # the name
        if abs((y - 7.5) - (x - 7.5) * 0.35) < 1.1 and 1 <= x <= 14:
            base = (24, 20, 22)                                  # and the stroke through it
        return base
    G._paint('dgn3_plate', 9310, 4, plate)


TEX = {'k': BLACK, 'q': ROUGH, 'c': COAL}


def tex(G, **more):
    t = {'g': G.NS + 'dgn3_gilt', 'o': G.NS + 'dgn3_gold', 'w': G.NS + 'dgn3_char', 'a': G.NS + 'dgn3_ash',
         's': G.NS + 'dgn3_stone', 'f': G.NS + 'dgn3_scar', 'e': G.NS + 'dgn3_ember', 'n': G.NS + 'dgn3_plate'}
    t.update(TEX)
    t.update(more)
    return t


def only(t, els):
    """Only the textures the elements use."""
    used = {f['texture'][1:] for e in els for f in e['faces'].values()}
    return {k: v for k, v in t.items() if k in used}


def M(G, els, particle, **more):
    t = only(tex(G, **more), els)
    return G.model(t, els, particle=particle)


# ------------------------------------------------------------------------------------------------------- light
def dgn3_ember_bowl(G):
    """The court's light: a wide gilt dish on a fluted stem and a black plinth, heaped with embers that do not go
    out. A good block high."""
    els = [B(4.0, 0.0, 4.0, 12.0, 2.0, 12.0, '#k')]
    els += oct(B(5.6, 2.0, 5.6, 10.4, 3.2, 10.4, '#g'))
    els += oct(B(6.6, 3.2, 6.6, 9.4, 9.0, 9.4, '#k'))
    els += oct(B(5.8, 6.0, 5.8, 10.2, 7.0, 10.2, '#g'))
    els += oct(B(4.4, 9.0, 4.4, 11.6, 10.4, 11.6, '#g'))
    els += oct(B(1.6, 10.4, 1.6, 14.4, 11.8, 14.4, '#g'))
    els += ring(8.0, 8.0, 11.8, 13.4, 7.2, 1.2, '#g')
    els += embers(8.0, 8.0, 11.8, 5.4, 9300, n=8)
    return M(G, els, BLACK), [(8.0, 14.0, 8.0)]


def dgn3_lamp_wall(G):
    """A court sconce: a blackened gilt plate on the wall (z = 0), a crown's point over it, an arm and a cup of
    embers."""
    els = [B(5.4, 3.0, 0.0, 10.6, 13.0, 0.8, '#g'), B(6.4, 13.0, 0.0, 9.6, 14.4, 0.8, '#g'),
           B(7.3, 14.4, 0.0, 8.7, 16.0, 0.8, '#o'),
           B(7.2, 5.6, 0.8, 8.8, 7.2, 6.4, '#g'),
           B(7.3, 3.4, 0.8, 8.7, 4.8, 4.6, '#g', r=R(45, 'x', 8.0, 4.1, 0.8))]
    els += oct(B(5.6, 7.2, 4.2, 10.4, 8.4, 9.0, '#g'))
    els += oct(B(4.6, 8.4, 3.2, 11.4, 9.6, 10.0, '#g'))
    els += embers(8.0, 6.6, 9.6, 2.6, 9301, n=4)
    return M(G, els, G.NS + 'dgn3_gilt'), [(8.0, 11.0, 6.6)]


def _wheel(y, cups=True, seed=9302):
    """The court chandelier's wheel at height y: a gilt ring, a cross of bars, a crown boss, four ember cups."""
    els = ring(8.0, 8.0, y, y + 1.8, 12.0, 1.8, '#g')
    els += [B(-4.0, y + 0.3, 7.2, 20.0, y + 1.5, 8.8, '#g'), B(7.2, y + 0.3, -4.0, 8.8, y + 1.5, 20.0, '#g')]
    els += oct(B(5.8, y - 0.8, 5.8, 10.2, y + 2.6, 10.2, '#g'))
    if cups:
        for i, (x, z) in enumerate(((-3.4, 8.0), (19.4, 8.0), (8.0, -3.4), (8.0, 19.4))):
            els += oct(B(x - 2.2, y + 1.8, z - 2.2, x + 2.2, y + 2.8, z + 2.2, '#g'))
            els += embers(x, z, y + 2.8, 1.7, seed + i, n=2)
    return els


def dgn3_chandelier(G):
    """The court's wheel of blackened gilt on one chain: four cups of embers where the candles were. Hangs from
    y = 32."""
    els = D().links(8.0, 8.0, 14.6, 32.0, '#g', k=1.4)
    els += _wheel(12.0)
    els += oct(B(6.6, 9.4, 6.6, 9.4, 11.2, 9.4, '#o'))
    return M(G, els, G.NS + 'dgn3_gilt'), [(8.0, 14.0, 8.0)]


def dgn3_chandelier_fallen(G):
    """One that came down with the roof: the wheel flat in the ash, its chain heaped over it, two cups still
    alight."""
    rng = random.Random(9303)
    els = ring(8.0, 8.0, 0.4, 2.2, 12.0, 1.8, '#g')
    els += [B(-4.0, 0.7, 7.2, 20.0, 1.9, 8.8, '#g'), B(7.2, 0.7, -4.0, 8.8, 1.9, 13.0, '#g'),
            B(7.2, 1.2, 12.0, 8.8, 2.4, 21.0, '#g', r=R(22.5, 'y', 8.0, 1.8, 12.0))]
    els += oct(B(5.8, 0.0, 5.8, 10.2, 3.4, 10.2, '#g'))
    els += G._lumps(rng, 3.0, 13.0, 2.0, 12.0, 2.0, 5.0, 7, ('#g', '#g', '#k'), size=(1.6, 2.4))
    for i, (x, z) in enumerate(((-3.4, 8.0), (8.0, -3.4))):
        els += oct(B(x - 2.2, 2.2, z - 2.2, x + 2.2, 3.2, z + 2.2, '#g'))
        els += embers(x, z, 3.2, 1.7, 9304 + i, n=2)
    els += [B(15.0, 0.0, 10.0, 22.0, 0.8, 17.0, '#a'), B(-5.0, 0.0, 11.0, 2.0, 0.6, 18.0, '#a')]
    return M(G, els, G.NS + 'dgn3_gilt'), [(8.0, 4.0, 8.0)]


def dgn3_ember_seam(G):
    """A crack in the floor with the fire still under it: a flat piece, a block square (scale it to run long)."""
    e = B(0.0, 0.0, 0.0, 16.0, 0.3, 16.0, '#m', uv=[0, 0, 16, 16], shade=False)
    for side in ('north', 'south', 'east', 'west', 'down'):
        del e['faces'][side]
    return G.model({'m': G.NS + 'dgn3_seam'}, [e], particle=G.NS + 'dgn3_ember'), [(8.0, 1.0, 8.0)]


# ------------------------------------------------------------------------------------------------------- gates
def _crown(x0, y0, z0, z1, tex_):
    """The court's crown, ten wide and six high, on a plane."""
    return [B(x0, y0, z0, x0 + 10.0, y0 + 2.4, z1, tex_), B(x0, y0 + 2.4, z0, x0 + 1.6, y0 + 5.2, z1, tex_),
            B(x0 + 4.2, y0 + 2.4, z0, x0 + 5.8, y0 + 6.2, z1, tex_),
            B(x0 + 8.4, y0 + 2.4, z0, x0 + 10.0, y0 + 5.2, z1, tex_)]


def dgn3_gate(G):
    """The court's gate (kin to the hub's ember gate): black bars with the ember still in their feet, gilt spear
    heads, the crown in a ring on the middle rail. Three blocks wide, 2.4 high in the model; scale 5/3 fills a
    door mouth. The plugin lifts it when a room is won."""
    els = []
    for i in range(9):
        x = -15.0 + i * 5.75
        els += tiled([x - 0.9, -12.0, 7.1], [x + 0.9, 19.6, 8.9], '#k')
        els.append(B(x - 0.9, -16.0, 7.1, x + 0.9, -12.0, 8.9, '#e', shade=False))
        els.append(B(max(-16.0, x - 1.3), 19.6, 6.7, min(32.0, x + 1.3), 20.6, 9.3, '#g'))
        els.append(B(x - 0.7, 20.6, 7.3, x + 0.7, 22.4, 8.7, '#o'))
    for y in (-7.0, 16.0):
        els += tiled([-16.0, y, 6.9], [32.0, y + 1.8, 9.1], '#k')
    els += tiled([-16.0, 4.0, 6.7], [32.0, 6.2, 9.3], '#g')
    for (x0, y0, x1, y1) in ((0.0, -4.0, 16.0, -2.4), (0.0, 13.0, 16.0, 14.6), (0.0, -4.0, 1.6, 14.6),
                             (14.4, -4.0, 16.0, 14.6)):
        els.append(B(x0, y0, 6.5, x1, y1, 9.5, '#g'))
    els.append(B(1.6, -2.4, 7.4, 14.4, 13.0, 8.6, '#k'))
    els += _crown(3.0, 2.2, 6.3, 9.7, '#o')
    return M(G, els, BLACK)


def dgn3_door(G):
    """A court door shut for good: two leaves of black bronze in gilt rails, the crown across them, and the fire
    has welded them: slag down the seam, ember under the sill. Three blocks wide, 2.4 high; scale 5/3 fills a
    door mouth. Its back stands on the mouth's plane (z = 8)."""
    els = tiled([-16.0, -16.0, 7.0], [7.6, 22.4, 8.6], '#k') + tiled([8.4, -16.0, 7.0], [32.0, 22.4, 8.6], '#k')
    for y in (-13.4, -1.0, 11.0, 20.2):
        els += tiled([-16.0, y, 8.6], [7.2, y + 2.2, 9.3], '#g') + tiled([8.8, y, 8.6], [32.0, y + 2.2, 9.3], '#g')
    for x in (-16.0, 5.4, 8.8, 30.2):
        els += tiled([x, -16.0, 8.6], [x + 1.8, 22.4, 9.2], '#g')
    for x in (-5.0, 21.0):                                             # the panels' middles
        for y in (-8.2, 4.0, 14.6):
            els.append(B(x - 3.0, y, 8.6, x + 3.0, y + 3.2, 9.0, '#q'))
            els.append(B(x - 0.7, y + 0.9, 9.0, x + 0.7, y + 2.3, 9.6, '#o'))
    els += [B(1.0, -1.6, 9.3, 4.6, 2.0, 10.2, '#g'), B(11.4, -1.6, 9.3, 15.0, 2.0, 10.2, '#g'),
            B(1.8, -5.6, 9.6, 3.8, -1.6, 10.4, '#o'), B(12.2, -5.6, 9.6, 14.2, -1.6, 10.4, '#o')]
    els += _crown(3.0, 12.6, 9.3, 10.0, '#o')
    rng = random.Random(9306)
    for i in range(9):                                                  # the weld
        y = -15.0 + i * 4.1
        w = rng.uniform(0.9, 1.9)
        els.append(B(8.0 - w, y, 8.4, 8.0 + w, y + rng.uniform(3.0, 4.4), 9.6 + rng.uniform(0.0, 0.5), '#g'))
    els.append(B(-16.0, -16.0, 8.6, 32.0, -15.0, 9.6, '#e', shade=False))
    els += tiled([-16.0, -15.0, 8.6], [32.0, -13.4, 9.5], '#w')
    return M(G, els, BLACK)


# --------------------------------------------------------------------------------------------------- the feast
def _goblet(x, z, lying=False):
    if lying:
        return [B(x - 1.9, 11.6, z - 0.9, x + 1.5, 13.2, z + 0.9, '#o'), B(x + 1.5, 11.8, z - 0.5, x + 2.9, 13.0, z + 0.5, '#o')]
    return [B(x - 0.9, 11.6, z - 0.9, x + 0.9, 12.0, z + 0.9, '#o'), B(x - 0.35, 12.0, z - 0.35, x + 0.35, 13.2, z + 0.35, '#o'),
            B(x - 0.9, 13.2, z - 0.9, x + 0.9, 15.0, z + 0.9, '#o')]


def _dish(x, z, r=2.0, heap=None):
    els = oct(B(x - r, 11.6, z - r, x + r, 12.0, z + r, '#g'))
    if heap:
        els.append(B(x - r * 0.6, 12.0, z - r * 0.6, x + r * 0.6, 12.0 + r * 0.6, z + r * 0.6, heap,
                     r=R(22.5, 'y', x, 12.0, z)))
    return els


def _pedestal(x):
    return [B(x - 2.6, 0.0, 3.6, x + 2.6, 1.4, 12.4, '#w'), B(x - 1.4, 1.4, 5.0, x + 1.4, 9.0, 11.0, '#w'),
            B(x - 2.2, 9.0, 3.6, x + 2.2, 10.0, 12.4, '#w')]


def dgn3_table_long(G):
    """The feast burnt where it stood: a court table three blocks long, charred black, its plate still laid:
    gilt dishes with what was on them burnt to coal, cups standing and fallen, ash over all of it."""
    els = tiled([-15.6, 10.0, 2.4], [31.6, 11.6, 13.6], '#w')
    els += tiled([-14.0, 8.6, 3.4], [30.0, 10.0, 4.4], '#w') + tiled([-14.0, 8.6, 11.6], [30.0, 10.0, 12.6], '#w')
    for x in (-11.0, 8.0, 27.0):
        els += _pedestal(x)
    for (x, z, h) in ((-11.0, 5.0, '#c'), (-3.0, 11.0, None), (4.0, 5.2, '#c'), (13.0, 10.8, '#a'), (20.5, 5.0, None),
                      (27.5, 10.6, '#c')):
        els += _dish(x, z, 2.0, h)
    els += oct(B(4.6, 11.6, 5.6, 11.4, 12.2, 10.4, '#g'))                 # the charger in the middle
    els += [B(5.6, 12.2, 6.4, 10.4, 14.6, 9.6, '#c', r=R(22.5, 'y', 8.0, 12.2, 8.0))]
    for (x, z, ly) in ((-8.0, 10.6, False), (-1.0, 5.4, True), (9.0, 12.0, False), (16.0, 5.6, True), (24.0, 9.4, False),
                       (29.0, 5.2, True)):
        els += _goblet(x, z, ly)
    els += [B(-14.0, 11.6, 6.6, -6.0, 11.9, 9.6, '#a'), B(14.0, 11.6, 7.0, 24.0, 12.0, 9.0, '#a'),
            B(-1.0, 11.6, 8.4, 3.6, 12.3, 12.0, '#a'), B(25.0, 11.6, 2.8, 31.0, 11.9, 6.4, '#a')]
    return M(G, els, G.NS + 'dgn3_char')


def dgn3_table_broken(G):
    """A table burnt through: its two ends still stand, the middle is down in the ash with what was on it."""
    rl, rr = R(-22.5, 'z', -12.0, 10.8, 8.0), R(22.5, 'z', 28.0, 10.8, 8.0)
    els = tiled([-15.6, 10.0, 2.4], [6.4, 11.6, 13.6], '#w', rot=rl)
    els += tiled([9.6, 10.0, 2.4], [31.6, 11.6, 13.6], '#w', rot=rr)
    els += _pedestal(-11.0) + _pedestal(27.0)
    els += [B(-6.0, 11.6, 4.0, -2.0, 12.0, 8.0, '#g', r=rl), B(0.0, 11.6, 9.0, 3.6, 13.0, 10.8, '#o', r=rl),
            B(16.0, 11.6, 8.0, 20.0, 12.0, 12.0, '#g', r=rr), B(12.0, 11.6, 4.4, 15.4, 13.0, 6.2, '#o', r=rr)]
    rng = random.Random(9307)
    els += G._lumps(rng, 0.0, 16.0, 2.0, 14.0, 0.0, 4.2, 9, ('#w', '#c', '#a', '#a'), size=(2.6, 4.6))
    els += [B(-2.0, 0.0, 1.0, 18.0, 1.0, 15.0, '#a'), B(5.0, 1.0, 6.0, 9.0, 1.6, 10.0, '#g')]
    els += glow([B(6.0, 1.0, 10.4, 9.6, 2.2, 13.0, '#e', r=R(22.5, 'y', 8.0, 1.0, 12.0))])
    return M(G, els, G.NS + 'dgn3_char')


def _chair_boxes():
    """A high-backed court chair as plain boxes (x0, y0, z0, x1, y1, z1, texture); it faces +z."""
    out = [(3.0, 0.0, 3.0, 4.6, 8.0, 4.6, 'w'), (11.4, 0.0, 3.0, 13.0, 8.0, 4.6, 'w'),
           (3.0, 0.0, 11.4, 4.6, 8.0, 13.0, 'w'), (11.4, 0.0, 11.4, 13.0, 8.0, 13.0, 'w'),
           (2.6, 8.0, 2.6, 13.4, 9.6, 13.4, 'w'),
           (2.6, 9.6, 2.6, 4.2, 23.0, 4.2, 'w'), (11.8, 9.6, 2.6, 13.4, 23.0, 4.2, 'w'),
           (4.2, 12.0, 2.9, 11.8, 21.0, 3.8, 'w'), (2.6, 21.0, 2.4, 13.4, 23.0, 4.3, 'w'),
           (2.6, 23.0, 2.6, 4.2, 24.6, 4.2, 'o'), (11.8, 23.0, 2.6, 13.4, 24.6, 4.2, 'o'),
           (6.6, 15.0, 3.8, 9.4, 18.0, 4.1, 'g')]
    return out


def _ash_sitter():
    """Somebody of the court, as ash, still in the chair: bowed forward, hands in the lap, a gilt circlet."""
    lean = R(22.5, 'x', 8.0, 10.6, 6.4)
    els = [B(4.4, 9.6, 5.0, 11.6, 12.4, 13.2, '#a'), B(4.8, 0.0, 11.0, 11.2, 9.6, 13.6, '#a'),
           B(4.4, 11.6, 4.6, 11.6, 20.0, 8.8, '#a', r=lean), B(3.2, 13.0, 5.0, 4.4, 19.4, 8.2, '#a', r=lean),
           B(11.6, 13.0, 5.0, 12.8, 19.4, 8.2, '#a', r=lean), B(5.6, 20.0, 4.6, 10.4, 24.4, 9.2, '#a', r=lean),
           B(5.3, 22.6, 4.3, 10.7, 23.6, 9.5, '#o', r=lean),
           B(3.4, 12.2, 8.4, 4.8, 13.8, 13.4, '#a'), B(11.2, 12.2, 8.4, 12.6, 13.8, 13.4, '#a')]
    rng = random.Random(9308)
    els += _G._lumps(rng, 3.0, 13.0, 12.0, 17.0, 0.0, 2.0, 4, ('#a',), size=(2.0, 3.2))
    return els


def dgn3_chair(G):
    els = [B(*b[:6], '#' + b[6]) for b in _chair_boxes()]
    return M(G, els, G.NS + 'dgn3_char')


def dgn3_chair_ash(G):
    """A court chair with its guest still in it: ash in the shape of somebody who did not get up."""
    els = [B(*b[:6], '#' + b[6]) for b in _chair_boxes()] + _ash_sitter()
    return M(G, els, G.NS + 'dgn3_ash')


def dgn3_chair_fallen(G):
    """A chair on its back, a leg burnt off."""
    els = []
    for i, b in enumerate(_chair_boxes()):
        if i == 2:
            continue
        x0, y0, z0, x1, y1, z1, t = b
        els.append(B(x0, z0 - 2.4, 24.6 - y1 - 6.0, x1, z1 - 2.4, 24.6 - y0 - 6.0, '#' + t))
    els += [B(1.0, 0.0, 6.0, 15.0, 0.6, 16.0, '#a')]
    return M(G, els, G.NS + 'dgn3_char')


# ------------------------------------------------------------------------------------------- the court, as ash
def dgn3_ash_kneel(G):
    """Somebody who knelt, and is ash: shins on the floor, the body bowed over, the head nearly down."""
    bow = R(45, 'x', 8.0, 6.0, 5.6)
    els = [B(4.4, 0.0, 1.6, 11.6, 3.2, 10.0, '#a'), B(4.4, 3.2, 2.0, 11.6, 7.4, 7.4, '#a'),
           B(4.4, 6.0, 3.4, 11.6, 15.4, 7.8, '#a', r=bow), B(5.6, 15.4, 3.4, 10.4, 19.8, 8.0, '#a', r=bow),
           B(3.2, 7.4, 4.0, 4.4, 15.0, 7.0, '#a', r=bow), B(11.6, 7.4, 4.0, 12.8, 15.0, 7.0, '#a', r=bow),
           B(3.0, 0.0, 12.0, 5.0, 1.6, 17.0, '#a'), B(11.0, 0.0, 12.0, 13.0, 1.6, 17.0, '#a')]
    rng = random.Random(9309)
    els += G._lumps(rng, 2.0, 14.0, 0.0, 6.0, 0.0, 1.8, 5, ('#a',), size=(2.0, 3.4))
    els.append(B(1.6, 0.0, 0.6, 14.4, 0.7, 13.0, '#a'))
    return M(G, els, G.NS + 'dgn3_ash')


def dgn3_ash_stand(G):
    """Somebody who stood, and is ash: a robe, a head, an arm thrown up before the face. Nearly two blocks."""
    els = [B(3.4, 0.0, 3.6, 12.6, 3.0, 12.4, '#a')]
    els += oct(B(4.6, 3.0, 4.8, 11.4, 14.0, 11.2, '#a'))
    els += [B(4.4, 14.0, 5.4, 11.6, 23.0, 10.6, '#a'), B(5.6, 23.0, 5.6, 10.4, 28.0, 10.4, '#a'),
            B(3.1, 13.0, 6.4, 4.4, 22.6, 9.6, '#a'), B(11.6, 17.4, 6.4, 12.9, 22.8, 9.6, '#a'),
            B(11.5, 20.4, 9.0, 13.0, 22.0, 14.6, '#a', r=R(-22.5, 'x', 12.2, 21.2, 9.0)),
            B(5.3, 26.4, 5.3, 10.7, 27.3, 10.7, '#o')]
    rng = random.Random(9310)
    els += G._lumps(rng, 1.0, 15.0, 1.0, 15.0, 0.0, 1.6, 5, ('#a',), size=(2.0, 3.2))
    return M(G, els, G.NS + 'dgn3_ash')


def dgn3_ash_heap(G):
    """A soft heap of ash with a few sparks still in it, and something gilt that did not burn."""
    rng = random.Random(9311)
    els = [B(0.6, 0.0, 1.6, 15.4, 1.0, 14.4, '#a'), B(2.6, 1.0, 3.6, 12.6, 2.4, 12.4, '#a'),
           B(4.8, 2.4, 5.4, 10.6, 3.6, 10.6, '#a')]
    els += G._lumps(rng, 1.0, 15.0, 2.0, 14.0, 0.0, 4.0, 7, ('#a', '#a', '#a', '#w'), size=(2.6, 4.4))
    els += glow([B(10.6, 1.0, 9.4, 12.2, 2.9, 11.0, '#e'), B(3.4, 0.6, 5.0, 4.6, 1.9, 6.2, '#e')])
    els.append(B(6.0, 3.2, 3.6, 9.4, 4.0, 4.6, '#o', r=R(22.5, 'y', 8.0, 3.6, 4.0)))
    return M(G, els, G.NS + 'dgn3_ash')


def dgn3_footprints(G):
    """Two footprints in the ash, a pace apart, walking towards +z: a square of the ash film a block wide (it
    lies where the film is left out)."""
    e = B(0.0, 0.0, 0.0, 16.0, 1.0, 16.0, '#m', uv=[0, 0, 16, 16])
    for side in ('north', 'south', 'east', 'west'):
        e['faces'][side]['uv'] = [0, 0, 16, 1]
    return G.model({'m': G.NS + 'dgn3_prints'}, [e], particle=G.NS + 'dgn3_ash')


# --------------------------------------------------------------------------------------------------- the kings
def _plinth(y0=-16.0):
    return [B(1.0, y0, 1.0, 15.0, y0 + 2.0, 15.0, '#k'), B(2.0, y0 + 2.0, 2.0, 14.0, y0 + 9.0, 14.0, '#s'),
            B(1.0, y0 + 9.0, 1.0, 15.0, y0 + 10.6, 15.0, '#k'),
            B(4.0, y0 + 3.4, 14.0, 12.0, y0 + 7.4, 14.3, '#n', uv=[0, 4, 16, 12])]


def _king(variant):
    """A king of the old line in dark stone, a block's plinth under him, robed and crowned. The face is gone:
    struck off with a chisel, every one of them."""
    els = _plinth()
    els += [B(3.0, -5.4, 4.0, 13.0, -2.6, 12.0, '#s'), B(3.6, -2.6, 4.6, 12.4, 10.0, 11.4, '#s'),
            B(3.6, 10.0, 5.0, 12.4, 19.0, 11.0, '#s'), B(2.4, 16.0, 4.6, 13.6, 19.6, 11.4, '#s'),
            B(6.6, 19.6, 6.4, 9.4, 20.6, 9.6, '#s'), B(5.6, 20.6, 5.4, 10.4, 26.0, 9.8, '#s'),
            B(6.0, 21.0, 9.8, 10.0, 25.6, 10.1, '#f'),
            B(5.2, 26.0, 5.0, 10.8, 27.2, 10.2, '#o'), B(5.2, 27.2, 5.0, 6.4, 29.0, 6.2, '#o'),
            B(9.6, 27.2, 5.0, 10.8, 29.0, 6.2, '#o'), B(5.2, 27.2, 9.0, 6.4, 29.0, 10.2, '#o'),
            B(9.6, 27.2, 9.0, 10.8, 29.0, 10.2, '#o'),
            B(4.4, -5.4, 3.4, 11.6, 18.0, 4.6, '#s')]                      # the mantle down his back
    if variant == 'a':                                                    # both hands on the sword
        els += [B(2.2, 10.0, 6.0, 3.8, 18.0, 10.6, '#s'), B(12.2, 10.0, 6.0, 13.8, 18.0, 10.6, '#s'),
                B(3.8, 9.6, 10.6, 12.2, 11.6, 12.6, '#s'),
                B(7.3, -5.4, 11.6, 8.7, 9.6, 12.5, '#g'), B(5.4, 9.2, 11.4, 10.6, 10.4, 12.8, '#g'),
                B(7.2, 11.6, 11.4, 8.8, 13.6, 12.8, '#o')]
    else:                                                                 # the orb, and the arm that held the sceptre
        els += [B(2.2, 10.0, 6.0, 3.8, 18.0, 10.6, '#s'), B(2.2, 10.0, 10.6, 3.8, 11.8, 13.6, '#s'),
                B(12.2, 13.4, 6.0, 13.8, 18.0, 10.6, '#s'), B(12.2, 14.0, 10.6, 13.8, 15.8, 13.0, '#f')]
        els += oct(B(1.6, 11.8, 11.0, 4.4, 14.6, 13.8, '#o'))
    return els


def dgn3_statue_king(G):
    return M(G, _king('a'), G.NS + 'dgn3_stone')


def dgn3_statue_king_b(G):
    return M(G, _king('b'), G.NS + 'dgn3_stone')


def dgn3_statue_broken(G):
    """One they pulled down: the plinth and the robe's hem still stand, the rest lies beside it in three pieces,
    the crown rolled off."""
    els = _plinth()
    els += [B(3.0, -5.4, 4.0, 13.0, -2.6, 12.0, '#s'), B(3.6, -2.6, 4.6, 12.4, 2.0, 11.4, '#s'),
            B(4.6, 2.0, 5.4, 9.0, 4.4, 10.0, '#f'),
            B(15.6, -16.0, 2.0, 24.4, -9.2, 14.0, '#s', r=R(22.5, 'y', 20.0, -16.0, 8.0)),
            B(24.0, -16.0, 6.0, 31.0, -10.0, 15.0, '#s'),
            B(17.0, -16.0, 16.0, 22.0, -11.0, 21.0, '#s', r=R(-22.5, 'y', 19.5, -16.0, 18.5)),
            B(17.4, -15.4, 21.0, 21.6, -11.4, 21.3, '#f', r=R(-22.5, 'y', 19.5, -16.0, 18.5)),
            B(26.0, -16.0, 18.0, 31.0, -14.8, 23.0, '#o'), B(26.0, -14.8, 18.0, 27.2, -13.0, 19.2, '#o'),
            B(29.8, -14.8, 21.8, 31.0, -13.0, 23.0, '#o')]
    rng = random.Random(9312)
    els += G._lumps(rng, 14.0, 31.0, 0.0, 24.0, -15.4, -13.6, 6, ('#s', '#f', '#s'), size=(1.8, 3.0))
    return M(G, els, G.NS + 'dgn3_stone')


def dgn3_bust(G):
    """A king's head and shoulders on a short column, for a niche. The face struck off like all of them."""
    els = [B(4.0, 0.0, 4.0, 12.0, 1.6, 12.0, '#k')]
    els += oct(B(5.6, 1.6, 5.6, 10.4, 11.0, 10.4, '#s'))
    els += [B(4.0, 11.0, 4.0, 12.0, 12.6, 12.0, '#k'), B(3.0, 12.6, 5.0, 13.0, 17.0, 11.0, '#s'),
            B(6.6, 17.0, 6.4, 9.4, 18.2, 9.6, '#s'), B(5.6, 18.2, 5.4, 10.4, 23.6, 9.8, '#s'),
            B(6.0, 18.6, 9.8, 10.0, 23.2, 10.1, '#f'), B(5.2, 23.6, 5.0, 10.8, 24.8, 10.2, '#o'),
            B(5.2, 24.8, 5.0, 6.4, 26.4, 6.2, '#o'), B(9.6, 24.8, 5.0, 10.8, 26.4, 6.2, '#o'),
            B(5.2, 24.8, 9.0, 6.4, 26.4, 10.2, '#o'), B(9.6, 24.8, 9.0, 10.8, 26.4, 10.2, '#o'),
            B(5.0, 13.4, 11.0, 11.0, 16.0, 11.3, '#n', uv=[0, 4, 16, 12])]
    return M(G, els, G.NS + 'dgn3_stone')


def dgn3_chips(G):
    """What the chisels left on the floor: chips of pale stone, and half a face nobody will know."""
    rng = random.Random(9313)
    els = G._lumps(rng, 0.0, 16.0, 0.0, 16.0, 0.0, 1.6, 11, ('#f', '#f', '#s'), size=(1.4, 3.0))
    els += [B(5.0, 0.0, 6.0, 9.6, 1.8, 11.0, '#f', r=R(22.5, 'y', 7.0, 0.0, 8.0)),
            B(5.8, 1.8, 7.0, 7.0, 2.3, 8.0, '#s', r=R(22.5, 'y', 7.0, 0.0, 8.0))]
    return M(G, els, G.NS + 'dgn3_scar')


# ------------------------------------------------------------------------------------------------- the council
def dgn3_council_seat(G):
    """A councillor's stall of black stone: a high back with gilt finials and, where the name was, a plate with a
    stroke through it. Its cushion is char."""
    els = [B(1.4, 0.0, 1.6, 14.6, 2.0, 15.0, '#k'), B(2.4, 2.0, 2.6, 13.6, 8.0, 14.0, '#s'),
           B(1.4, 8.0, 2.6, 3.4, 12.6, 13.6, '#k'), B(12.6, 8.0, 2.6, 14.6, 12.6, 13.6, '#k'),
           B(1.4, 8.0, 1.2, 14.6, 26.0, 3.8, '#s'), B(2.6, 26.0, 1.2, 13.4, 28.0, 3.6, '#k'),
           B(1.4, 26.0, 1.2, 3.0, 30.0, 3.8, '#o'), B(13.0, 26.0, 1.2, 14.6, 30.0, 3.8, '#o'),
           B(6.8, 28.0, 1.6, 9.2, 30.6, 3.2, '#o'),
           B(4.0, 18.6, 3.8, 12.0, 23.4, 4.1, '#n', uv=[0, 3, 16, 13]),
           B(3.4, 8.0, 4.0, 12.6, 9.0, 13.6, '#w')]
    return M(G, els, G.NS + 'dgn3_stone')


def dgn3_round_table(G):
    """The round table of the rolls: black stone on a drum, two and a half blocks across. The rolls are still on
    it, name after name struck out; the seal, the knife, the ink burnt dry; ash on all of it."""
    els = oct(B(-12.0, 11.0, -12.0, 28.0, 13.0, 28.0, '#k'))
    els += oct(B(-9.0, 9.6, -9.0, 25.0, 11.0, 25.0, '#g'))
    els += oct(B(2.0, 2.0, 2.0, 14.0, 9.6, 14.0, '#s'))
    els += oct(B(-1.0, 0.0, -1.0, 17.0, 2.0, 17.0, '#k'))
    for (x, z, a) in ((-6.0, 2.0, 22.5), (10.0, -6.0, -22.5), (18.0, 12.0, 45), (0.0, 18.0, 0), (12.0, 20.0, 22.5)):
        els.append(B(x - 4.5, 13.0, z - 3.0, x + 4.5, 13.25, z + 3.0, '#r', r=R(a, 'y', x, 13.0, z)))
    els += [B(3.0, 13.0, 4.0, 13.0, 13.3, 12.0, '#r'), B(3.0, 13.3, 3.4, 13.0, 14.5, 4.6, '#r'),
            B(20.0, 13.0, 0.0, 23.0, 14.4, 1.4, '#r', r=R(45, 'y', 21.5, 13.0, 0.7)),
            B(-8.0, 13.0, 10.0, -5.0, 14.4, 11.4, '#r', r=R(-22.5, 'y', -6.5, 13.0, 10.7))]
    els += oct(B(14.4, 13.0, 4.6, 17.6, 15.6, 7.8, '#o'))                 # the seal
    els += [B(-2.4, 13.0, 10.6, -0.2, 15.4, 12.8, '#c'),                  # the ink, burnt dry
            B(8.6, 13.3, 7.0, 9.2, 17.6, 7.6, '#g', r=R(-22.5, 'z', 8.9, 13.3, 7.3)),
            B(14.0, 13.0, 14.0, 24.0, 13.6, 22.0, '#a'), B(-8.0, 13.0, -6.0, 2.0, 13.5, 0.0, '#a')]
    rng = random.Random(9314)
    els += G._lumps(rng, 15.0, 23.0, 15.0, 21.0, 13.4, 15.4, 4, ('#a',), size=(2.0, 3.2))
    return M(G, els, BLACK, r=G.NS + 'dgn_roll')


# ------------------------------------------------------------------------------------------------ the fire's work
def dgn3_beam_fallen(G):
    """A roof beam that came down burning: one end on the floor, the other still up on whatever stopped it, a
    shorter length beside it, coals where it lay."""
    up = R(22.5, 'z', -14.0, 0.0, 8.0)
    els = tiled([-14.0, 0.0, 5.0], [31.0, 5.6, 10.6], '#w', rot=up)
    els += tiled([-10.0, 0.0, 11.6], [14.0, 4.4, 15.8], '#w', rot=R(22.5, 'y', 2.0, 0.0, 13.6))
    rng = random.Random(9315)
    els += G._lumps(rng, -14.0, 10.0, 0.0, 8.0, 0.0, 2.4, 6, ('#w', '#c', '#a'), size=(2.0, 3.6))
    els += glow([B(-8.0, 0.0, 9.4, -5.0, 1.6, 11.6, '#e'), B(1.0, 0.0, 2.0, 3.2, 1.4, 4.2, '#e')])
    return M(G, els, G.NS + 'dgn3_char')


def dgn3_banner(G):
    """A court banner on a gilt rod (the wall at z = 0): the crown on dark red, burnt away from below, its edge
    still creeping."""
    els = [B(0.6, 13.6, 0.3, 15.4, 15.0, 1.7, '#g'), B(-0.4, 13.2, 0.0, 0.6, 15.4, 2.0, '#o'),
           B(15.4, 13.2, 0.0, 16.4, 15.4, 2.0, '#o')]
    e = B(1.6, -14.0, 0.7, 14.4, 13.6, 1.1, '#b', uv=[0, 0, 16, 16], shade=True)
    for side in ('east', 'west', 'up', 'down'):
        del e['faces'][side]
    els.append(e)
    return G.model({'g': G.NS + 'dgn3_gilt', 'o': G.NS + 'dgn3_gold', 'b': G.NS + 'dgn3_cloth'}, els,
                   particle=G.NS + 'dgn3_cloth')


def dgn3_slag(G):
    """Where the gilding ran and froze: a puddle of black slag with the gold still in it."""
    rng = random.Random(9316)
    els = [B(1.0, 0.0, 2.0, 14.0, 0.7, 13.0, '#g'), B(4.0, 0.0, 0.0, 12.0, 0.5, 16.0, '#g', r=R(22.5, 'y', 8.0, 0.0, 8.0)),
           B(3.0, 0.7, 4.0, 10.0, 1.3, 10.0, '#g')]
    els += G._lumps(rng, 1.0, 15.0, 1.0, 15.0, 0.0, 1.7, 6, ('#g', '#o', '#k'), size=(1.6, 2.8))
    return M(G, els, G.NS + 'dgn3_gilt')
