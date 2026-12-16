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
    # (Opus, from where Fable stopped) the robing room, the chapel, the rolls office
    'dgn3_robe_stand', 'dgn3_glass', 'dgn3_press', 'dgn3_crown_rest', 'dgn3_pew', 'dgn3_pew_ash', 'dgn3_desk',
    'dgn3_clerk', 'dgn3_pigeonholes', 'dgn3_papers',
    # the kitchen, the petitioners, the tally hall
    'dgn3_spit_rack', 'dgn3_block_table', 'dgn3_kettle', 'dgn3_ash_bearer', 'dgn3_bench', 'dgn3_ash_wait',
    'dgn3_counter', 'dgn3_scales', 'dgn3_coins', 'dgn3_bars_sagged',
    # the garden, the dance, the library, the hall of audience
    'dgn3_fountain', 'dgn3_tree_dead', 'dgn3_ash_pair', 'dgn3_harp', 'dgn3_shelves', 'dgn3_shelves_ember',
    'dgn3_ash_rank',
    # the herald and the throne
    'dgn3_rostrum', 'dgn3_throne', 'dgn3_throne_ash',
    # the crown vault: what did not burn
    'dgn3_regalia', 'dgn3_gold_heap', 'dgn3_coffer_gold',
)
FOOT = {'dgn3_gate': -16, 'dgn3_door': -16, 'dgn3_statue_king': -16, 'dgn3_statue_king_b': -16,
        'dgn3_statue_broken': -16, 'dgn3_throne': -16, 'dgn3_throne_ash': -16}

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

    def mirror(x, y):
        # a pier glass the fire got to: the silver gone dark and run from the top, one gleam, a star of cracks
        base = G._mix((96, 102, 116), (50, 54, 66), min(1.0, y / 15.0 * 0.6 + ((x * 3 + y) % 5) / 12.0))
        if abs((x - 4.5) - (y - 3.0) * 0.55) < 0.7 and y < 12:
            base = (156, 162, 176)
        if (x * 5 + y // 3) % 7 == 0 and y > 9:
            base = (34, 32, 38)                                  # where the silver ran
        dx, dy = x - 10.5, y - 6.5
        d = math.hypot(dx, dy)
        if d < 7.5 and abs(math.sin((math.atan2(dy, dx) - 0.3) * 3.0)) * d < 0.6:
            base = (192, 196, 206)
        return base
    G._paint('dgn3_mirror', 9311, 3, mirror)

    def robe(x, y):
        # court velvet, deep red gone brown in the folds, a gilt hem; scorched through in holes
        base = (94, 26, 30) if x % 4 not in (0, 3) else (66, 20, 24)
        if y >= 14:
            base = (178, 130, 52) if (x + y) % 3 else (122, 88, 40)
        for (hx, hy, hr) in ((5.5, 9.5, 1.6), (12.0, 4.0, 1.2), (2.0, 2.5, 0.9)):
            d = math.hypot(x - hx, y - hy)
            if d < hr:
                return (22, 18, 18)
            if d < hr + 0.9:
                return (48, 26, 24)
        return base
    G._paint('dgn3_robe', 9312, 4, robe)

    def spines(x, y):
        # a shelf of burnt books, spine by spine: dark leathers, gilt bands, the fire's black come down from the top
        widths = (2, 1, 2, 3, 1, 2, 2, 3)
        acc, i = 0, 0
        while acc + widths[i % 8] <= x:
            acc += widths[i % 8]
            i += 1
        top = 1 + (i * 5) % 4
        if y < top:
            return (18, 14, 14)
        cols = ((72, 30, 28), (44, 50, 36), (60, 42, 30), (36, 36, 46), (82, 58, 36))
        base = cols[i % 5]
        if x == acc:
            base = G._mix(base, (16, 14, 14), 0.6)
        if y in (top + 2, 12) and i % 3 != 1:
            base = (150, 110, 46)
        burn = 6 + 3 * math.sin(i * 1.7) - top
        if y < top + burn and (x * 3 + y * 5 + i) % 4:
            base = G._mix(base, (20, 18, 18), 0.8)
        return base
    G._paint('dgn3_spines', 9313, 4, spines)


TEX = {'k': BLACK, 'q': ROUGH, 'c': COAL}


def tex(G, **more):
    t = {'g': G.NS + 'dgn3_gilt', 'o': G.NS + 'dgn3_gold', 'w': G.NS + 'dgn3_char', 'a': G.NS + 'dgn3_ash',
         's': G.NS + 'dgn3_stone', 'f': G.NS + 'dgn3_scar', 'e': G.NS + 'dgn3_ember', 'n': G.NS + 'dgn3_plate'}
    t.update(TEX)
    t.update({'i': G.NS + 'dgn_iron', 'r': G.NS + 'dgn_roll', 'v': G.NS + 'dgn3_robe', 'm': G.NS + 'dgn3_mirror',
              'b': G.NS + 'dgn3_spines', 'x': G.NS + 'dgn3_cloth'})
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


# ---------------------------------------------------------------------------------------------- the robing room
def _plane(e, keep=('north', 'south')):
    """A flat piece: only the faces named stay (cloth, glass, a page)."""
    for side in list(e['faces']):
        if side not in keep:
            del e['faces'][side]
    return e


def dgn3_robe_stand(G):
    """A court robe on its stand, burnt to the wire it was shaped on: a black foot and pole, gilt shoulders, the
    hoops of the skirt's frame and a few rags of velvet still hanging from the collar; the rest is ash at its foot."""
    els = oct(B(3.6, 0.0, 3.6, 12.4, 1.6, 12.4, '#k'))
    els += [B(7.3, 1.6, 7.3, 8.7, 26.4, 8.7, '#k'), B(2.0, 23.0, 7.0, 14.0, 24.6, 9.0, '#g'),
            B(1.4, 22.4, 6.6, 2.6, 25.2, 9.4, '#o'), B(13.4, 22.4, 6.6, 14.6, 25.2, 9.4, '#o')]
    els += oct(B(6.4, 26.4, 6.4, 9.6, 29.4, 9.6, '#g'))
    for (y, rr) in ((2.6, 6.8), (8.0, 5.8), (13.4, 4.6), (18.2, 4.9), (22.2, 5.6)):
        els += ring(8.0, 8.0, y, y + 0.5, rr, 0.5, '#i')
    for (y0, y1, rr) in ((2.6, 13.6, 5.7), (13.4, 22.4, 4.9)):
        for (x, z) in ((8.0 - rr, 8.0), (8.0 + rr, 8.0), (8.0, 8.0 - rr), (8.0, 8.0 + rr)):
            els.append(B(x - 0.25, y0, z - 0.25, x + 0.25, y1, z + 0.25, '#i'))
    els += [_plane(B(3.0, 11.0, 12.9, 6.6, 22.6, 13.2, '#v', uv=[0, 2, 6, 16])),
            _plane(B(9.8, 14.6, 13.0, 12.6, 22.6, 13.3, '#v', uv=[8, 6, 12, 16])),
            _plane(B(3.4, 9.0, 2.6, 6.8, 22.6, 2.9, '#v', uv=[2, 0, 6, 16])),
            _plane(B(9.8, 16.0, 2.6, 11.8, 22.6, 2.9, '#v', uv=[10, 8, 12, 16])),
            B(5.0, 21.8, 5.0, 11.0, 23.0, 11.0, '#v')]
    rng = random.Random(9326)
    els += G._lumps(rng, 1.0, 15.0, 1.0, 15.0, 1.4, 3.4, 7, ('#a', '#a', '#v', '#a'), size=(2.0, 3.6))
    return M(G, els, G.NS + 'dgn3_robe')


def dgn3_glass(G):
    """A pier glass of the court standing against the wall (z = 0): a gilt frame nearly two blocks high with the
    crown over it; the glass cracked from one blow and its silver run dark in the heat; a shard at its foot."""
    els = [B(0.6, 0.0, 0.0, 15.4, 1.6, 3.4, '#k'),
           B(1.0, 1.6, 0.2, 2.8, 26.0, 2.2, '#g'), B(13.2, 1.6, 0.2, 15.0, 26.0, 2.2, '#g'),
           B(1.0, 1.6, 0.2, 15.0, 3.4, 2.2, '#g'), B(1.0, 24.2, 0.2, 15.0, 26.0, 2.2, '#g'),
           B(0.4, 12.0, 0.0, 1.4, 14.6, 2.6, '#o'), B(14.6, 12.0, 0.0, 15.6, 14.6, 2.6, '#o'),
           B(2.8, 3.4, 0.0, 13.2, 24.2, 0.8, '#k'),
           _plane(B(2.8, 3.4, 1.0, 13.2, 24.2, 1.2, '#m', uv=[0, 0, 16, 16], shade=False), ('south',))]
    els += _crown(3.0, 25.6, 0.4, 2.0, '#o')
    for (x, y, h) in ((4.2, 3.4, 3.0), (6.6, 3.4, 1.6), (9.8, 3.4, 4.4), (11.6, 3.4, 2.2)):
        els.append(B(x, y, 1.1, x + 0.9, y + h, 1.5, '#k'))                # the silver, run down
    els += [B(5.0, 0.0, 6.0, 9.0, 0.3, 9.6, '#m', r=R(22.5, 'y', 7.0, 0.0, 7.8)),
            B(10.0, 0.0, 4.4, 12.0, 0.3, 6.6, '#m', r=R(-45, 'y', 11.0, 0.0, 5.5))]
    return M(G, els, G.NS + 'dgn3_gilt')


def dgn3_press(G):
    """A court press against the wall (z = 0), two blocks high: charred boards in iron straps, one door burnt off
    and the other hanging open; on its shelves what was kept there, as ash, and a few rolls the fire missed."""
    els = [B(1.0, 0.0, 0.0, 15.0, 1.6, 12.0, '#w'),
           B(1.0, 1.6, 0.0, 2.4, 30.0, 12.0, '#w'), B(13.6, 1.6, 0.0, 15.0, 30.0, 12.0, '#w'),
           B(2.4, 1.6, 0.0, 13.6, 30.0, 1.0, '#w'), B(0.4, 30.0, 0.0, 15.6, 31.8, 12.8, '#w')]
    for y in (9.0, 16.4, 23.4):
        els.append(B(2.4, y, 1.0, 13.6, y + 0.8, 11.4, '#w'))
    for y in (3.0, 14.0, 27.0):
        els += [B(0.7, y, 10.6, 2.6, y + 1.3, 12.3, '#i'), B(13.4, y, 10.6, 15.3, y + 1.3, 12.3, '#i')]
    els.append(B(8.6, 2.0, 11.6, 15.0, 29.4, 12.6, '#w', r=R(-45, 'y', 15.0, 15.0, 12.0)))   # the door left
    els += [B(9.2, 6.0, 12.6, 14.4, 7.2, 12.9, '#i', r=R(-45, 'y', 15.0, 15.0, 12.0)),
            B(9.2, 24.0, 12.6, 14.4, 25.2, 12.9, '#i', r=R(-45, 'y', 15.0, 15.0, 12.0))]
    els.append(B(1.0, 2.0, 12.0, 2.8, 11.0, 12.8, '#w'))                   # and the stub of the other
    rng = random.Random(9327)
    for y in (1.6, 9.8, 17.2, 24.2):
        els += G._lumps(rng, 2.6, 13.4, 1.4, 11.0, y, y + 2.6, 4, ('#a', '#a', '#w'), size=(1.8, 3.2))
    els += oct(B(3.4, 17.2, 4.0, 6.0, 19.8, 11.0, '#r'), 'z') + oct(B(6.2, 17.2, 5.0, 8.8, 19.8, 11.0, '#r'), 'z')
    els += oct(B(9.0, 9.8, 3.0, 11.6, 12.4, 10.6, '#r'), 'z')
    return M(G, els, G.NS + 'dgn3_char')


# ---------------------------------------------------------------------------------------------- the crown chapel
def dgn3_crown_rest(G):
    """Where the crown lay on feast days: a gilt stand and a cushion of court velvet with the ring of the crown
    still pressed into it. Nothing on it."""
    els = oct(B(4.0, 0.0, 4.0, 12.0, 1.6, 12.0, '#k'))
    els += oct(B(6.2, 1.6, 6.2, 9.8, 9.0, 9.8, '#g'))
    els += oct(B(5.2, 6.4, 5.2, 10.8, 7.4, 10.8, '#o'))
    els += [B(3.4, 9.0, 3.4, 12.6, 10.0, 12.6, '#g'), B(3.8, 10.0, 3.8, 12.2, 12.4, 12.2, '#v')]
    for (x, z) in ((3.6, 3.6), (12.4, 3.6), (3.6, 12.4), (12.4, 12.4)):
        els.append(B(x - 0.6, 9.2, z - 0.6, x + 0.6, 12.0, z + 0.6, '#o'))
    els += ring(8.0, 8.0, 12.4, 12.6, 2.8, 0.7, '#c')
    return M(G, els, G.NS + 'dgn3_gilt')


def _pew():
    """A chapel pew two blocks long (x -8..24): its back at the rear (z 0..2), the seat, the kneeler in front; it
    faces +z."""
    els = tiled([-6.6, 0.0, 0.4], [22.6, 16.0, 2.0], '#w') + tiled([-6.6, 7.0, 2.0], [22.6, 8.4, 9.4], '#w')
    els += tiled([-6.6, 1.4, 11.0], [22.6, 3.0, 14.0], '#w') + tiled([-6.6, 15.0, -0.2], [22.6, 16.4, 2.6], '#w')
    for x in (-8.0, 22.6):
        els += [B(x, 0.0, 0.0, x + 1.4, 17.0, 10.0, '#w'), B(x, 17.0, 0.0, x + 1.4, 18.4, 1.8, '#g'),
                B(x + 0.2, 0.0, 10.0, x + 1.2, 2.4, 14.2, '#w')]
    els += [B(7.3, 0.0, 3.0, 8.7, 7.0, 8.0, '#w'), B(7.3, 0.0, 11.6, 8.7, 1.4, 13.4, '#w')]
    return els


def dgn3_pew(G):
    """An empty pew of the palace chapel, charred."""
    return M(G, _pew(), G.NS + 'dgn3_char')


def _pew_kneeler(cx, lean):
    """One of the congregation, as ash, kneeling at the pew towards +z, arms on the back of the pew in front."""
    r = R(-lean, 'x', cx, 11.0, 12.4)
    return [B(cx - 3.0, 3.0, 6.0, cx + 3.0, 5.4, 13.8, '#a'), B(cx - 3.2, 5.4, 10.8, cx + 3.2, 11.4, 14.0, '#a'),
            B(cx - 3.4, 11.0, 10.4, cx + 3.4, 19.4, 14.4, '#a', r=r), B(cx - 2.4, 19.0, 11.0, cx + 2.4, 23.2, 15.0, '#a', r=r),
            B(cx - 4.0, 15.2, 13.0, cx - 2.6, 16.6, 18.2, '#a'), B(cx + 2.6, 15.2, 13.0, cx + 4.0, 16.6, 18.2, '#a')]


def dgn3_pew_ash(G):
    """A pew of the chapel with two of the congregation still at it: ash, kneeling towards the rest, their arms on
    the pew in front."""
    els = _pew() + _pew_kneeler(0.0, 22.5) + _pew_kneeler(16.0, 22.5)
    els += [B(-6.0, 1.4, 14.0, 22.0, 1.9, 16.0, '#a')]
    return M(G, els, G.NS + 'dgn3_ash')


# ---------------------------------------------------------------------------------------------- the rolls office
def dgn3_desk(G):
    """A clerk's desk, charred: a sloped top on four legs (its low front edge towards -z, where the clerk sits), a
    rail of ink pots behind, a leaf or two of the rolls still on it."""
    slope = R(22.5, 'x', 8.0, 12.0, 1.0)
    els = [B(1.4, 0.0, 1.4, 2.8, 12.0, 2.8, '#w'), B(13.2, 0.0, 1.4, 14.6, 12.0, 2.8, '#w'),
           B(1.4, 0.0, 12.4, 2.8, 16.4, 13.8, '#w'), B(13.2, 0.0, 12.4, 14.6, 16.4, 13.8, '#w'),
           B(2.8, 3.0, 1.8, 13.2, 4.2, 2.6, '#w'), B(2.8, 3.0, 12.6, 13.2, 4.2, 13.4, '#w'),
           B(1.0, 12.0, 1.0, 15.0, 13.0, 13.4, '#w', r=slope),
           B(1.0, 16.4, 11.6, 15.0, 17.4, 15.4, '#w')]
    els += [B(3.0, 13.0, 2.4, 8.0, 13.2, 9.0, '#r', r=slope), B(8.6, 13.0, 4.0, 13.0, 13.2, 10.4, '#c', r=slope)]
    for x in (3.4, 6.2):
        els += oct(B(x, 17.4, 12.4, x + 2.0, 19.4, 14.4, '#c'))
    els.append(B(10.4, 17.4, 13.0, 11.0, 22.0, 13.6, '#a', r=R(22.5, 'z', 10.7, 17.4, 13.3)))
    return M(G, els, G.NS + 'dgn3_char')


def dgn3_clerk(G):
    """A clerk who did not look up: ash on a three-legged stool, bowed over the desk in front of him (set the desk
    one cell on, towards +z), one arm still out along it."""
    lean = R(-45, 'x', 8.0, 10.6, 6.8)
    els = oct(B(4.4, 7.0, 3.6, 11.6, 8.4, 10.8, '#w'))
    els += [B(5.0, 0.0, 4.0, 6.2, 7.0, 5.2, '#w'), B(9.8, 0.0, 4.0, 11.0, 7.0, 5.2, '#w'),
            B(7.4, 0.0, 9.4, 8.6, 7.0, 10.6, '#w'),
            B(4.6, 8.4, 4.6, 11.4, 11.0, 13.6, '#a'),
            B(4.8, 0.0, 11.4, 7.4, 8.4, 13.6, '#a'), B(8.6, 0.0, 11.4, 11.2, 8.4, 13.6, '#a'),
            B(4.4, 10.6, 4.6, 11.6, 19.6, 9.0, '#a', r=lean), B(5.4, 19.2, 4.8, 10.6, 23.6, 9.4, '#a', r=lean),
            B(10.8, 13.4, 11.0, 12.2, 14.8, 21.0, '#a'), B(3.6, 13.0, 9.6, 5.0, 14.4, 15.0, '#a')]
    rng = random.Random(9328)
    els += G._lumps(rng, 3.0, 13.0, 2.0, 15.0, 0.0, 1.6, 4, ('#a',), size=(1.8, 3.0))
    return M(G, els, G.NS + 'dgn3_ash')


def dgn3_pigeonholes(G):
    """A rack of pigeonholes on the wall (z = 0), two blocks high: charred cubbies, the end of a roll in some, ash
    where the rest were."""
    els = [B(0.4, 0.0, 0.0, 15.6, 30.0, 0.8, '#w'), B(-0.2, 30.0, 0.0, 16.2, 31.6, 7.6, '#w')]
    for x in (0.4, 4.2, 8.0, 11.8, 15.6):
        els.append(B(x - 0.4, 0.0, 0.8, x + 0.4, 30.0, 7.0, '#w'))
    for y in (0.0, 5.0, 10.0, 15.0, 20.0, 25.0):
        els.append(B(0.0, y, 0.8, 16.0, y + 0.8, 7.0, '#w'))
    rng = random.Random(9329)
    for row in range(6):
        for col in range(4):
            x, y = 2.3 + col * 3.8, row * 5.0 + 0.8
            h = rng.random()
            if h < 0.45:
                for k in range(1 if h < 0.25 else 2):
                    cx = x + (k - 0.5) * 1.4 if h >= 0.25 else x
                    els += oct(B(cx - 0.9, y + 0.1 + k * 1.3, 3.6, cx + 0.9, y + 1.9 + k * 1.3, 7.3, '#r'), 'z')
            elif h < 0.75:
                els.append(B(x - 1.4, y, 1.6, x + 1.4, y + rng.uniform(0.6, 1.6), 6.6, '#a'))
    return M(G, els, G.NS + 'dgn3_char')


def dgn3_papers(G):
    """Leaves of the rolls on the floor, burnt at their edges and curling, and the ash of the ones that went."""
    rng = random.Random(9330)
    els = [B(1.0, 0.0, 2.0, 15.0, 0.2, 14.0, '#a')]
    for i in range(7):
        x, z = rng.uniform(3.0, 13.0), rng.uniform(3.0, 13.0)
        w, d = rng.uniform(3.0, 4.6), rng.uniform(4.0, 5.6)
        a = rng.choice((-45, -22.5, 0, 22.5, 45))
        y = 0.2 + i * 0.06
        t = '#c' if i % 3 == 2 else '#r'
        els.append(B(x - w / 2, y, z - d / 2, x + w / 2, y + 0.12, z + d / 2, t, r=R(a, 'y', x, y, z)))
        if i % 2:
            els.append(B(x - w / 2, y, z + d / 2 - 0.5, x + w / 2, y + 1.1, z + d / 2, t, r=R(a, 'y', x, y, z)))
    return M(G, els, G.NS + 'dgn3_ash', r=G.NS + 'dgn_roll')


# ---------------------------------------------------------------------------------------------- the great kitchen
def dgn3_spit_rack(G):
    """A kitchen hearth's spit: two iron firedogs, the spit across them with what was turning on it burnt to coal,
    the cold ash of the fire under it, the fat run into the tray. A block wide; set it in a hearth."""
    els = [B(0.0, 0.0, 1.0, 16.0, 0.8, 15.0, '#a')]
    for x in (2.0, 14.0):
        els += [B(x - 0.8, 0.8, 4.0, x + 0.8, 1.8, 12.0, '#i'), B(x - 0.7, 1.8, 7.3, x + 0.7, 14.0, 8.7, '#i'),
                B(x - 1.2, 12.0, 7.0, x + 1.2, 12.8, 9.0, '#i'), B(x - 0.6, 14.0, 7.4, x + 0.6, 16.2, 8.6, '#i')]
    els += [B(-1.0, 12.8, 7.6, 17.0, 13.6, 8.4, '#i'), B(-2.0, 12.4, 7.2, -1.0, 16.0, 8.8, '#i'),
            B(-3.6, 15.0, 7.4, -1.0, 16.0, 8.6, '#i'),
            B(5.0, 10.4, 5.6, 11.0, 15.4, 10.4, '#c'), B(4.0, 11.4, 6.6, 5.0, 14.4, 9.4, '#w'),
            B(11.0, 11.0, 6.4, 12.4, 13.0, 9.6, '#c'),
            B(4.0, 0.8, 4.6, 12.0, 1.6, 11.4, '#i'), B(5.0, 1.6, 5.6, 11.0, 2.0, 10.4, '#g')]
    rng = random.Random(9331)
    els += G._lumps(rng, 1.0, 15.0, 1.0, 15.0, 0.6, 2.6, 7, ('#a', '#c', '#a', '#w'), size=(1.8, 3.2))
    return M(G, els, G.NS + 'dgn3_char')


def dgn3_block_table(G):
    """A kitchen block table, a block and a half long (x -4..20): a top two hands thick on heavy legs, charred, a
    cleaver still standing in it, a joint burnt to coal, a bowl, the ash of what else was on it."""
    els = tiled([-4.0, 10.0, 1.0], [20.0, 14.0, 15.0], '#w') + tiled([-2.0, 3.0, 7.2], [18.0, 4.4, 8.8], '#w')
    for (x, z) in ((-3.2, 2.0), (16.8, 2.0), (-3.2, 11.6), (16.8, 11.6)):
        els.append(B(x, 0.0, z, x + 2.4, 10.0, z + 2.4, '#w'))
    els += [B(9.8, 12.6, 4.0, 10.4, 17.6, 9.6, '#i'), B(9.6, 15.0, 9.6, 10.6, 16.4, 14.6, '#w'),
            B(0.0, 14.0, 4.0, 6.0, 17.0, 9.0, '#c', r=R(22.5, 'y', 3.0, 14.0, 6.5)),
            B(5.6, 14.6, 5.6, 8.0, 15.8, 6.8, '#a', r=R(22.5, 'y', 3.0, 14.0, 6.5)),
            B(-3.0, 14.0, 9.6, 5.0, 14.3, 14.0, '#a')]
    els += oct(B(13.0, 14.0, 9.6, 17.4, 15.8, 14.0, '#i')) + oct(B(13.8, 15.4, 10.4, 16.6, 15.9, 13.2, '#a'))
    return M(G, els, G.NS + 'dgn3_char')


def dgn3_kettle(G):
    """A great kitchen kettle of iron on its three feet, full of the ash that came down into it, a ladle left in."""
    els = [B(3.0, 0.0, 3.0, 4.4, 3.0, 4.4, '#i'), B(11.6, 0.0, 3.0, 13.0, 3.0, 4.4, '#i'),
           B(7.3, 0.0, 12.0, 8.7, 3.0, 13.4, '#i')]
    els += oct(B(2.4, 2.0, 2.4, 13.6, 11.0, 13.6, '#i')) + oct(B(1.4, 4.0, 1.4, 14.6, 9.0, 14.6, '#i'))
    els += ring(8.0, 8.0, 11.0, 12.4, 6.4, 1.0, '#i') + oct(B(3.0, 10.4, 3.0, 13.0, 11.2, 13.0, '#a'))
    els += [B(0.2, 8.6, 7.2, 1.4, 12.4, 8.8, '#i'), B(14.6, 8.6, 7.2, 15.8, 12.4, 8.8, '#i'),
            B(9.4, 10.0, 9.0, 10.4, 21.0, 10.0, '#i', r=R(-22.5, 'x', 9.9, 10.0, 9.5))]
    return M(G, els, G.NS + 'dgn3_char')


def dgn3_ash_bearer(G):
    """One of the cooks at the pass with the next course: ash in an apron and a tall cap, both arms out under a
    gilt tray, its cover still on. Nearly two blocks."""
    els = [B(3.4, 0.0, 3.6, 12.6, 3.0, 12.4, '#a')]
    els += oct(B(4.6, 3.0, 4.8, 11.4, 14.0, 11.2, '#a'))
    els += [B(4.4, 14.0, 5.4, 11.6, 23.0, 10.6, '#a'), B(5.0, 6.0, 10.6, 11.0, 18.0, 11.4, '#a'),
            B(5.6, 23.0, 5.6, 10.4, 28.0, 10.4, '#a'), B(5.4, 27.6, 5.4, 10.6, 31.6, 10.6, '#a'),
            B(2.9, 16.4, 6.6, 4.4, 22.4, 9.4, '#a'), B(11.6, 16.4, 6.6, 13.1, 22.4, 9.4, '#a'),
            B(2.9, 16.4, 9.4, 4.4, 18.0, 15.4, '#a'), B(11.6, 16.4, 9.4, 13.1, 18.0, 15.4, '#a'),
            B(2.2, 18.0, 10.0, 13.8, 18.8, 17.6, '#g'), B(7.4, 22.6, 13.2, 8.6, 23.8, 14.4, '#o')]
    els += oct(B(4.6, 18.8, 10.6, 11.4, 22.6, 17.4, '#g'))
    return M(G, els, G.NS + 'dgn3_ash')


# ---------------------------------------------------------------------------------------------- the petitioners
def dgn3_bench(G):
    """A plain bench of the antechamber, charred, two blocks long; the ash of whoever sat on it last, and what he
    dropped."""
    els = tiled([-7.6, 7.0, 4.0], [23.6, 8.6, 12.0], '#w') + tiled([-5.0, 2.0, 7.4], [21.0, 3.2, 8.6], '#w')
    els += [B(-6.4, 0.0, 4.6, -5.0, 7.0, 11.4, '#w'), B(21.0, 0.0, 4.6, 22.4, 7.0, 11.4, '#w'),
            B(7.3, 0.0, 5.0, 8.7, 7.0, 11.0, '#w'),
            B(10.0, 8.6, 4.6, 21.0, 9.0, 11.4, '#a'), B(-2.0, 0.0, 13.0, 3.0, 1.4, 14.4, '#r')]
    rng = random.Random(9332)
    els += G._lumps(rng, 11.0, 20.0, 5.0, 11.0, 8.6, 10.8, 4, ('#a',), size=(2.0, 3.4))
    return M(G, els, G.NS + 'dgn3_char')


def dgn3_ash_wait(G):
    """A petitioner, as ash, still in the line: a plain cloak, the head bowed, both hands holding the petition
    before him."""
    nod = R(-22.5, 'x', 8.0, 22.6, 8.0)
    els = [B(3.6, 0.0, 3.8, 12.4, 2.6, 12.2, '#a')]
    els += oct(B(4.8, 2.6, 5.0, 11.2, 15.0, 11.0, '#a'))
    els += [B(4.6, 15.0, 5.6, 11.4, 23.0, 10.4, '#a'), B(4.0, 20.0, 5.0, 12.0, 23.4, 10.8, '#a'),
            B(5.8, 22.6, 6.0, 10.2, 27.0, 10.4, '#a', r=nod), B(5.4, 25.8, 5.6, 10.6, 27.6, 10.8, '#a', r=nod),
            B(3.6, 16.0, 6.4, 4.8, 22.6, 9.6, '#a'), B(11.2, 16.0, 6.4, 12.4, 22.6, 9.6, '#a'),
            B(4.4, 15.4, 9.6, 11.6, 17.0, 12.4, '#a'), B(5.6, 16.4, 11.4, 10.4, 17.6, 12.8, '#r')]
    rng = random.Random(9333)
    els += G._lumps(rng, 1.0, 15.0, 1.0, 15.0, 0.0, 1.4, 4, ('#a',), size=(2.0, 3.0))
    return M(G, els, G.NS + 'dgn3_ash', r=G.NS + 'dgn_roll')


# ---------------------------------------------------------------------------------------------- the tally hall
def dgn3_counter(G):
    """A teller's counter, two blocks long: charred, a gilt lip on the public side (+z), the coin still in stacks
    run together into puddles, a counting board, the ledger. The teller sits on its -z side."""
    els = tiled([-7.6, 13.0, 1.0], [23.6, 14.6, 13.0], '#w') + tiled([-7.6, 0.0, 12.0], [23.6, 13.0, 13.6], '#w')
    els += tiled([-8.0, 14.6, 12.4], [24.0, 16.0, 14.0], '#g')
    els += [B(-7.2, 0.0, 1.4, -5.8, 13.0, 2.8, '#w'), B(21.8, 0.0, 1.4, 23.2, 13.0, 2.8, '#w')]
    for x in (-2.0, 8.0, 18.0):
        els.append(B(x - 3.6, 2.4, 13.6, x + 3.6, 10.6, 14.0, '#g'))
    for (x, z, h) in ((-4.0, 4.0, 2.4), (-2.2, 6.0, 1.4), (3.0, 5.0, 3.2), (4.8, 3.6, 1.8), (19.0, 8.0, 2.6)):
        els += oct(B(x - 1.0, 14.6, z - 1.0, x + 1.0, 14.6 + h, z + 1.0, '#o'))
    els += [B(0.0, 14.6, 6.0, 7.0, 15.0, 11.0, '#o', r=R(22.5, 'y', 3.5, 14.6, 8.5)),
            B(-6.6, 14.6, 7.0, -1.0, 15.0, 11.6, '#k'), B(-6.0, 15.0, 8.0, -1.6, 15.2, 8.4, '#g'),
            B(-6.0, 15.0, 10.0, -1.6, 15.2, 10.4, '#g'),
            B(9.0, 14.6, 3.0, 15.6, 15.4, 9.0, '#r'), B(12.0, 14.6, 2.8, 12.6, 15.6, 9.2, '#w'),
            B(16.0, 14.6, 2.0, 22.0, 14.9, 6.0, '#a')]
    return M(G, els, G.NS + 'dgn3_char')


def dgn3_scales(G):
    """The Tally Hall's great balance: a black post, the gilt beam tipped one way, a pan on each end; in the low
    pan the gold it was weighing, run into one lump."""
    tip = R(22.5, 'z', 8.0, 24.0, 8.0)
    els = oct(B(3.0, 0.0, 3.0, 13.0, 2.0, 13.0, '#k')) + oct(B(6.6, 2.0, 6.6, 9.4, 25.0, 9.4, '#k'))
    els += oct(B(6.0, 25.0, 6.0, 10.0, 27.0, 10.0, '#o'))
    els += [B(-6.0, 23.4, 7.4, 22.0, 24.6, 8.6, '#g', r=tip), B(7.6, 24.0, 8.6, 8.4, 30.6, 9.0, '#o', r=tip),
            B(-5.3, 6.8, 7.7, -4.5, 18.6, 8.3, '#g'), B(20.5, 17.6, 7.7, 21.3, 29.4, 8.3, '#g')]
    els += oct(B(-9.0, 6.0, 4.0, -1.0, 6.8, 12.0, '#o')) + oct(B(17.0, 16.8, 4.0, 25.0, 17.6, 12.0, '#o'))
    els += [B(-7.0, 6.8, 6.0, -3.0, 8.8, 10.0, '#o', r=R(22.5, 'y', -5.0, 6.8, 8.0))]
    return M(G, els, G.NS + 'dgn3_gilt')


def dgn3_coins(G):
    """A spill of the treasury's coin on the floor: loose pieces, a little heap, and where it lay hottest a puddle
    of gold with the coins sunk in it."""
    rng = random.Random(9334)
    els = [B(6.0, 0.0, 5.0, 14.0, 0.4, 12.0, '#o'), B(8.0, 0.0, 3.0, 13.0, 0.3, 14.0, '#o', r=R(22.5, 'y', 10.5, 0.0, 8.5))]
    for i in range(16):
        x, z = rng.uniform(1.5, 14.5), rng.uniform(1.5, 14.5)
        y = 0.4 if (6.0 < x < 14.0 and 5.0 < z < 12.0) else 0.0
        els.append(B(x - 0.8, y, z - 0.8, x + 0.8, y + 0.4, z + 0.8, '#o',
                     r=R(rng.choice((0, 22.5, 45, -22.5)), 'y', x, y, z)))
    els += G._lumps(rng, 1.0, 7.0, 2.0, 8.0, 0.0, 2.4, 5, ('#o', '#o', '#g'), size=(1.4, 2.2))
    return M(G, els, G.NS + 'dgn3_gold')


def dgn3_bars_sagged(G):
    """The strongroom's grille after the heat: iron bars two blocks wide and two high (x -8..24) in the plane
    z = 8, sagged out of true and bowed towards +z, one broken and down, one fallen out; slag run down them."""
    els = tiled([-8.0, 0.0, 7.0], [24.0, 2.0, 9.0], '#i') + tiled([-8.0, 29.0, 7.0], [24.0, 31.0, 9.0], '#i')
    for i, x in enumerate((-6.0, -2.0, 2.0, 6.0, 10.0, 14.0, 18.0, 22.0)):
        if x in (2.0, 6.0, 10.0):
            k = 1.0 if x == 6.0 else 0.75
            els += [B(x - 0.8, 2.0, 7.2, x + 0.8, 10.0, 8.8, '#i'),
                    B(x - 0.8, 10.0, 7.2, x + 0.8, 10.0 + 11.5 * k, 8.8, '#i', r=R(-22.5, 'x', x, 10.0, 8.0)),
                    B(x - 0.8, 29.0 - 9.0 * k, 7.2, x + 0.8, 29.0, 8.8, '#i', r=R(22.5, 'x', x, 29.0, 8.0)),
                    B(x - 1.0, 9.0, 7.0, x + 1.0, 11.4, 9.0, '#g')]
        elif x == 14.0:
            els += [B(x - 0.8, 2.0, 7.2, x + 0.8, 12.0, 8.8, '#i'), B(x - 0.8, 22.0, 7.2, x + 0.8, 29.0, 8.8, '#i'),
                    B(x - 0.8, 0.0, 12.0, x + 0.8, 1.6, 26.0, '#i', r=R(22.5, 'y', x, 0.0, 12.0))]
        elif x == 18.0:
            els += [B(x - 0.8, 2.0, 7.2, x + 0.8, 5.0, 8.8, '#i'), B(x - 0.8, 25.0, 7.2, x + 0.8, 29.0, 8.8, '#i'),
                    B(x - 6.0, 0.0, 11.0, x + 6.0, 1.6, 12.6, '#i', r=R(-22.5, 'y', x, 0.0, 12.0))]
        else:
            els.append(B(x - 0.8, 2.0, 7.2, x + 0.8, 29.0, 8.8, '#i'))
    for (x, y, h) in ((-2.0, 20.0, 3.0), (22.0, 12.0, 4.0), (-6.0, 6.0, 2.0)):
        els.append(B(x - 1.0, y, 7.0, x + 1.0, y + h, 9.0, '#g'))
    els += [B(1.0, 0.0, 9.0, 11.0, 0.5, 15.0, '#g'), B(4.0, 0.5, 10.0, 8.0, 0.9, 13.0, '#o')]
    return M(G, els, G.NS + 'dgn_iron')


# ---------------------------------------------------------------------------------------------- the outer court
def dgn3_fountain(G):
    """The garden fountain's heart, for a basin built of stone: a shaft of the court's dark stone, two dishes, a
    gilt crown on top. It has not run since the fire; ash fills its dishes."""
    els = oct(B(3.0, 0.0, 3.0, 13.0, 3.0, 13.0, '#k')) + oct(B(5.2, 3.0, 5.2, 10.8, 13.0, 10.8, '#s'))
    els += oct(B(4.4, 6.0, 4.4, 11.6, 7.0, 11.6, '#g'))
    els += oct(B(-2.0, 13.0, -2.0, 18.0, 14.6, 18.0, '#s')) + ring(8.0, 8.0, 14.6, 16.4, 10.0, 1.2, '#s')
    els += oct(B(-0.6, 14.6, -0.6, 16.6, 15.8, 16.6, '#a'))
    els += oct(B(6.0, 15.8, 6.0, 10.0, 23.0, 10.0, '#s'))
    els += oct(B(2.4, 23.0, 2.4, 13.6, 24.2, 13.6, '#s')) + ring(8.0, 8.0, 24.2, 25.4, 5.6, 0.9, '#s')
    els += oct(B(3.4, 24.2, 3.4, 12.6, 25.0, 12.6, '#a')) + oct(B(6.6, 25.0, 6.6, 9.4, 27.0, 9.4, '#g'))
    els += oct(B(5.6, 27.0, 5.6, 10.4, 28.4, 10.4, '#o'))
    for (x, z) in ((5.6, 5.6), (9.4, 5.6), (5.6, 9.4), (9.4, 9.4)):
        els.append(B(x, 28.4, z, x + 1.0, 30.6, z + 1.0, '#o'))
    els += [B(10.6, 3.0, 7.0, 11.2, 12.0, 8.6, '#g'), B(17.6, 9.0, 7.2, 18.4, 13.0, 8.6, '#g')]
    return M(G, els, G.NS + 'dgn3_stone')


def dgn3_tree_dead(G):
    """One of the court's garden trees as the fire left it: a charred trunk split at the top, its limbs broken off
    short, roots gripping the bed, a thread of ember deep in the split. Two blocks; scale it up."""
    els = oct(B(5.0, 0.0, 5.0, 11.0, 20.0, 11.0, '#w')) + oct(B(5.8, 20.0, 5.8, 10.2, 26.0, 10.2, '#w'))
    els += [B(5.6, 25.0, 6.0, 7.8, 31.0, 8.2, '#w', r=R(22.5, 'z', 6.7, 25.0, 7.1)),
            B(8.4, 25.0, 7.8, 10.4, 30.0, 10.0, '#w', r=R(-22.5, 'z', 9.4, 25.0, 8.9)),
            B(10.0, 0.0, 6.6, 16.0, 2.6, 9.4, '#w', r=R(-22.5, 'z', 10.0, 0.0, 8.0)),
            B(0.0, 0.0, 6.6, 6.0, 2.6, 9.4, '#w', r=R(22.5, 'z', 6.0, 0.0, 8.0)),
            B(6.6, 0.0, 10.0, 9.4, 2.6, 16.0, '#w', r=R(22.5, 'x', 8.0, 0.0, 10.0)),
            B(6.6, 0.0, 0.0, 9.4, 2.6, 6.0, '#w', r=R(-22.5, 'x', 8.0, 0.0, 6.0)),
            B(10.0, 13.0, 7.0, 21.0, 15.6, 9.6, '#w', r=R(22.5, 'z', 10.0, 14.3, 8.3)),
            B(-5.0, 17.0, 7.0, 6.0, 19.4, 9.2, '#w', r=R(-22.5, 'z', 6.0, 18.2, 8.1)),
            B(7.0, 21.0, 9.0, 9.2, 23.0, 19.0, '#w', r=R(-22.5, 'x', 8.1, 22.0, 9.0)),
            B(18.0, 17.0, 7.6, 19.0, 21.0, 8.6, '#w', r=R(45, 'z', 18.5, 17.0, 8.1)),
            B(-3.0, 19.0, 7.6, -2.0, 23.0, 8.6, '#w', r=R(-45, 'z', -2.5, 19.0, 8.1))]
    els += glow([B(7.6, 16.0, 10.05, 8.4, 25.0, 10.45, '#e'), B(7.2, 25.0, 7.4, 8.8, 26.2, 8.6, '#e')])
    return M(G, els, G.NS + 'dgn3_char')


# ---------------------------------------------------------------------------------------------- the long dance
def dgn3_ash_pair(G):
    """Two of the dancers in their figure, as ash: facing each other a step apart, hands joined and raised between
    them, her skirt wide. They did not stop."""
    els = [B(4.8, 0.0, 1.0, 7.6, 2.0, 4.6, '#a'), B(8.4, 0.0, 1.6, 11.2, 2.0, 5.2, '#a'),
           B(5.0, 2.0, 1.4, 7.4, 12.0, 4.2, '#a'), B(8.6, 2.0, 1.8, 11.0, 12.0, 4.6, '#a'),
           B(4.4, 11.0, 0.8, 11.6, 22.0, 5.2, '#a'), B(4.8, 6.0, 0.2, 11.2, 12.0, 1.4, '#a'),
           B(5.6, 22.0, 1.0, 10.4, 27.0, 5.2, '#a'),
           B(2.8, 17.0, 2.0, 4.4, 22.0, 4.2, '#a'), B(2.8, 21.0, 3.6, 4.4, 22.6, 8.4, '#a'),
           B(11.6, 13.6, 2.2, 13.0, 21.0, 4.2, '#a'), B(11.6, 13.6, 4.2, 13.0, 15.0, 10.2, '#a')]
    els += oct(B(3.0, 0.0, 9.0, 13.0, 4.0, 19.0, '#a')) + oct(B(3.8, 4.0, 9.8, 12.2, 12.0, 18.2, '#a'))
    els += [B(5.0, 12.0, 11.8, 11.0, 21.0, 16.2, '#a'), B(5.8, 21.0, 12.0, 10.2, 25.6, 16.0, '#a'),
            B(6.8, 24.6, 15.2, 9.2, 26.8, 17.4, '#a'), B(6.2, 24.8, 11.6, 9.8, 25.6, 16.4, '#o'),
            B(2.8, 21.0, 8.2, 4.4, 22.6, 12.8, '#a'), B(3.4, 18.0, 12.4, 5.0, 22.0, 14.0, '#a'),
            B(3.0, 22.2, 7.4, 4.2, 23.4, 9.2, '#a'),
            B(11.0, 19.0, 5.0, 12.4, 20.4, 12.8, '#a'), B(11.0, 17.0, 12.4, 12.6, 21.0, 14.0, '#a'),
            B(0.6, 0.0, -0.4, 15.4, 0.5, 19.6, '#a')]
    return M(G, els, G.NS + 'dgn3_ash')


def dgn3_harp(G):
    """The musicians' harp, charred, on the gallery: the pillar, the neck, the soundbox and what is left of the
    strings, some snapped and curled. Nearly two blocks."""
    els = [B(0.6, 0.0, 5.6, 9.0, 2.0, 10.4, '#w'), B(1.6, 2.0, 7.0, 3.4, 27.0, 9.0, '#w'),
           B(1.2, 24.4, 6.6, 3.8, 25.8, 9.4, '#g'), B(1.2, 2.0, 6.6, 3.8, 3.4, 9.4, '#g'),
           B(1.6, 27.0, 7.3, 14.6, 29.6, 8.7, '#w'), B(13.0, 26.0, 7.0, 15.4, 30.4, 9.0, '#g'),
           B(7.2, 1.0, 6.4, 10.4, 28.0, 9.6, '#w', r=R(-22.5, 'z', 8.8, 14.5, 8.0)),
           B(8.0, 3.0, 9.6, 9.6, 26.0, 9.9, '#g', r=R(-22.5, 'z', 8.8, 14.5, 8.0))]
    for i, x in enumerate((4.6, 5.8, 7.0, 8.2, 9.4, 10.6, 11.8)):
        y = 14.5 + (x - 7.07) / 0.414
        if i in (2, 5):
            els.append(B(x - 0.15, 22.0, 7.85, x + 0.15, 27.0, 8.15, '#o'))
            els.append(B(x - 0.15, y, 7.85, x + 0.15, y + 2.0, 8.15, '#o', r=R(45, 'z', x, y, 8.0)))
        else:
            els.append(B(x - 0.15, max(2.0, y), 7.85, x + 0.15, 27.0, 8.15, '#o'))
    return M(G, els, G.NS + 'dgn3_char')


# ---------------------------------------------------------------------------------------------- the burnt library
def _shelves(G, seed, ember):
    """A library press's face on the wall (z = 0), two blocks high: charred uprights, four shelves of burnt books,
    some rows gone to ash. `ember`: the fire is still in this one's books."""
    rng = random.Random(seed)
    els = [B(0.0, 0.0, 0.0, 16.0, 32.0, 0.8, '#w'), B(0.0, 0.0, 0.8, 1.4, 32.0, 9.0, '#w'),
           B(14.6, 0.0, 0.8, 16.0, 32.0, 9.0, '#w'), B(-0.4, 30.4, 0.0, 16.4, 32.0, 9.6, '#w')]
    lights = []
    for row, y0 in enumerate((1.4, 8.8, 16.2, 23.6)):
        els.append(B(1.4, y0 - 1.0, 0.8, 14.6, y0, 9.0, '#w'))
        kind = rng.random()
        h = 6.0 if row else 5.6
        if kind < 0.45:
            els.append(B(1.4, y0, 1.6, 14.6, y0 + h, 8.2, '#b', uv=[0, 16 - h - 2, 16, 16 - 2]))
        elif kind < 0.75:
            cut = rng.uniform(5.0, 10.0)
            els.append(B(1.4, y0, 1.6, cut, y0 + h, 8.2, '#b', uv=[0, 16 - h - 2, cut, 16 - 2]))
            els.append(B(cut, y0, 1.6, cut + 1.2, y0 + h - 0.4, 8.2, '#b', uv=[3, 2, 4, 2 + h],
                         r=R(-22.5, 'z', cut, y0, 4.9)))
            els += G._lumps(rng, cut + 1.0, 14.6, 1.6, 8.2, y0, y0 + 1.6, 3, ('#a', '#a', '#c'), size=(1.6, 2.6))
        else:
            els += G._lumps(rng, 1.6, 14.4, 1.6, 8.2, y0, y0 + 1.8, 5, ('#a', '#a', '#c', '#b'), size=(1.6, 2.8))
        if ember and row in (1, 2):
            for x in (rng.uniform(3.0, 6.0), rng.uniform(9.0, 12.0)):
                els += glow([B(x, y0, 7.8, x + 1.4, y0 + rng.uniform(2.0, 4.0), 8.6, '#e')])
            lights.append((8.0, y0 + 2.0, 8.0))
    if ember:
        return M(G, els, G.NS + 'dgn3_char'), lights[:1] or [(8.0, 12.0, 8.0)]
    return M(G, els, G.NS + 'dgn3_char')


def dgn3_shelves(G):
    return _shelves(G, 9335, False)


def dgn3_shelves_ember(G):
    """Upper presses of the library still smoulder: the embers sit in the books, no flame."""
    return _shelves(G, 9336, True)


# ---------------------------------------------------------------------------------------------- the hall of audience
def _kneeler(cx, bow, seed):
    """One of the court kneeling towards -z, as ash (the figure of dgn3_ash_kneel), centred on x = cx."""
    o = cx - 8.0
    r = R(bow, 'x', cx, 6.0, 5.6)
    els = [B(4.4 + o, 0.0, 1.6, 11.6 + o, 3.2, 10.0, '#a'), B(4.4 + o, 3.2, 2.0, 11.6 + o, 7.4, 7.4, '#a'),
           B(4.4 + o, 6.0, 3.4, 11.6 + o, 15.4, 7.8, '#a', r=r), B(5.6 + o, 15.4, 3.4, 10.4 + o, 19.8, 8.0, '#a', r=r),
           B(3.2 + o, 7.4, 4.0, 4.4 + o, 15.0, 7.0, '#a', r=r), B(11.6 + o, 7.4, 4.0, 12.8 + o, 15.0, 7.0, '#a', r=r),
           B(3.0 + o, 0.0, 12.0, 5.0 + o, 1.6, 15.4, '#a'), B(11.0 + o, 0.0, 12.0, 13.0 + o, 1.6, 15.4, '#a')]
    rng = random.Random(seed)
    els += _G._lumps(rng, 2.0 + o, 14.0 + o, 0.0, 6.0, 0.0, 1.6, 3, ('#a',), size=(2.0, 3.0))
    return els


def dgn3_ash_rank(G):
    """Three of the court kneeling side by side, as ash, bowed towards the throne (-z): a rank of the Hall of
    Audience in one prop (x -9..25)."""
    els = _kneeler(-4.0, 45, 9337) + _kneeler(8.0, 22.5, 9338) + _kneeler(20.0, 45, 9339)
    els += [B(5.6, 17.6, 3.6, 10.4, 18.4, 8.2, '#o', r=R(22.5, 'x', 8.0, 6.0, 5.6)),
            B(-8.0, 0.0, 0.6, 24.0, 0.6, 13.0, '#a')]
    return M(G, els, G.NS + 'dgn3_ash')


# ---------------------------------------------------------------------------------------------- the herald and the throne
def dgn3_rostrum(G):
    """The herald's rostrum: an eight-sided drum of black stone with a gilt band, a sloped rest for the roll of
    those who come before the throne, the herald's long trumpet laid across it, the court's banner hung down its
    front (+z). The herald stands behind it, towards -z."""
    rest = R(22.5, 'x', 8.0, 17.6, 9.0)
    els = oct(B(0.0, 0.0, 0.0, 16.0, 2.0, 16.0, '#k')) + oct(B(1.0, 2.0, 1.0, 15.0, 16.0, 15.0, '#s'))
    els += oct(B(0.6, 12.0, 0.6, 15.4, 13.6, 15.4, '#g')) + oct(B(0.0, 16.0, 0.0, 16.0, 17.6, 16.0, '#k'))
    els += [B(3.0, 17.6, 9.0, 13.0, 18.6, 15.0, '#k', r=rest), B(4.0, 18.6, 10.0, 12.0, 18.9, 14.4, '#r', r=rest),
            B(-6.0, 17.6, 3.0, 21.0, 18.6, 4.0, '#o')]
    els += oct(B(19.0, 16.8, 1.6, 23.0, 19.4, 5.4, '#o'), 'x')
    els.append(_plane(B(3.0, 1.0, 15.4, 13.0, 15.4, 15.8, '#x', uv=[0, 0, 16, 16]), ('north', 'south')))
    return M(G, els, BLACK)


def _rays(cx, cy, z0, z1, n=9, k=1.0):
    """A sunburst of gilt rays about (cx, cy) on the plane z0..z1: up, and at 22.5 and 45 degrees either side."""
    out = []
    for a in (-45, -22.5, 0, 22.5, 45):
        out.append(B(cx - 0.6, cy, z0, cx + 0.6, cy + 8.0 * k, z1, '#g', r=R(a, 'z', cx, cy, z0)))
    for s in (-1, 1):
        for a in (-22.5, 22.5):
            x0, x1 = (cx, cx + 7.0 * k) if s > 0 else (cx - 7.0 * k, cx)
            out.append(B(x0, cy - 0.5, z0, x1, cy + 0.5, z1, '#o', r=R(a, 'z', cx, cy, z0)))
    return out[:n]


def dgn3_throne(G):
    """The Throne of Ashes: the court's seat of black stone and blackened gilt, the velvet of its back burnt to
    rags, a sunburst of gilt behind the crown on its crest and embers in the crown's points. Three blocks high
    (foot at y = -16); set it at the Sovereign's scale."""
    els = tiled([-6.0, -16.0, -3.0], [22.0, -13.0, 20.0], '#k')
    els += tiled([-3.0, -13.0, 1.0], [19.0, -6.0, 17.0], '#k') + tiled([-1.6, -6.0, 2.6], [17.6, -4.4, 16.6], '#v')
    for x0 in (-5.6, 17.6):
        els += tiled([x0, -6.0, 1.0], [x0 + 4.0, 3.0, 18.0], '#k')
        els += [B(x0 - 0.4, 3.0, 0.6, x0 + 4.4, 4.4, 18.6, '#g')]
        els += oct(B(x0 + 0.2, 1.0, 16.6, x0 + 3.8, 6.2, 20.2, '#g'))
    els += tiled([-3.0, -6.0, -2.0], [19.0, 24.0, 1.0], '#k') + tiled([0.0, -4.4, 1.0], [16.0, 20.0, 1.6], '#v')
    els += [B(-0.8, -4.4, 1.0, 0.0, 20.8, 2.2, '#g'), B(16.0, -4.4, 1.0, 16.8, 20.8, 2.2, '#g'),
            B(-0.8, 20.0, 1.0, 16.8, 20.8, 2.2, '#g')]
    for x0 in (-5.4, 18.4):
        els += tiled([x0, -6.0, -2.4], [x0 + 3.0, 26.0, 1.6], '#k')
        els += oct(B(x0 - 0.2, 26.0, -2.6, x0 + 3.2, 27.4, 1.8, '#g')) + oct(B(x0 + 0.7, 27.4, -1.7, x0 + 2.3, 31.0, 0.9, '#o'))
    els += _rays(8.0, 24.0, -1.4, -0.4, 9, 1.0)
    els += _crown(3.0, 24.0, -0.4, 1.4, '#o')
    els += glow([B(3.0, 29.0, -0.2, 4.6, 30.6, 1.2, '#e'), B(7.2, 30.0, -0.2, 8.8, 31.6, 1.2, '#e'),
                 B(11.4, 29.0, -0.2, 13.0, 30.6, 1.2, '#e')])
    els += [B(1.0, -4.4, 4.0, 9.0, -4.0, 14.0, '#a'), B(18.0, -3.0, 18.0, 21.0, 3.0, 18.8, '#g'),
            B(19.2, -13.0, 17.0, 20.6, -6.0, 18.4, '#g')]
    return M(G, els, BLACK)


def dgn3_throne_ash(G):
    """What is left of the throne once he stands: it falls to cinders behind him. A heap of ember and ash with the
    crown's rays and pieces of the back in it; the velvet is gone. Foot at y = -16, like the throne."""
    rng = random.Random(9340)
    els = tiled([-6.0, -16.0, -3.0], [22.0, -13.0, 20.0], '#k')
    els += G._lumps(rng, -6.0, 22.0, -3.0, 20.0, -13.0, -4.0, 16, ('#a', '#a', '#c', '#k', '#w'), size=(3.0, 6.0))
    els += glow(G._lumps(rng, -2.0, 18.0, 1.0, 16.0, -12.0, -6.0, 6, ('#e',), size=(1.6, 2.6)))
    els += tiled([-3.0, -13.0, 4.0], [19.0, -10.0, 10.0], '#k', rot=R(-22.5, 'x', 8.0, -13.0, 7.0))
    els += [B(-5.4, -13.0, 12.0, -2.4, -10.0, 31.0, '#k', r=R(22.5, 'y', -3.9, -13.0, 12.0)),
            B(4.0, -13.0, 20.0, 5.2, -12.4, 28.0, '#g', r=R(45, 'y', 4.6, -13.0, 20.0)),
            B(10.0, -13.0, 21.0, 11.2, -12.4, 29.0, '#g', r=R(-22.5, 'y', 10.6, -13.0, 21.0)),
            B(14.0, -10.0, 6.0, 15.2, -9.4, 14.0, '#g', r=R(22.5, 'y', 14.6, -10.0, 6.0))]
    return M(G, els, BLACK)


# ---------------------------------------------------------------------------------------------- the crown vault
def dgn3_regalia(G):
    """The rest of the regalia, as it was laid out on the last feast day and never fetched: a gilt stand with a
    cushion of court velvet, the sceptre laid across it, the orb beside; between them the place of the crown,
    empty. Bright gold: the vault's door held."""
    els = oct(B(3.0, 0.0, 3.0, 13.0, 1.4, 13.0, '#k'))
    els += oct(B(6.2, 1.4, 6.2, 9.8, 8.0, 9.8, '#o')) + oct(B(5.0, 5.0, 5.0, 11.0, 6.0, 11.0, '#o'))
    els += [B(1.4, 8.0, 3.0, 14.6, 9.0, 13.0, '#o'), B(1.8, 9.0, 3.4, 14.2, 11.2, 12.6, '#v')]
    for (x, z) in ((1.8, 3.4), (14.2, 3.4), (1.8, 12.6), (14.2, 12.6)):
        els.append(B(x - 0.6, 7.6, z - 0.6, x + 0.6, 11.0, z + 0.6, '#o'))
    rod = R(22.5, 'y', 8.0, 11.7, 8.0)
    els += [B(-1.0, 11.2, 9.6, 15.0, 12.2, 10.6, '#o', r=rod), B(-2.4, 10.8, 9.2, -0.6, 12.6, 11.0, '#o', r=rod)]
    els += oct(B(14.6, 10.9, 8.7, 17.6, 13.9, 11.5, '#o'), 'x')
    els += oct(B(3.0, 11.2, 3.8, 7.0, 15.2, 7.8, '#o'))
    els += [B(4.7, 15.2, 5.5, 5.3, 17.8, 6.1, '#o'), B(3.9, 16.4, 5.5, 6.1, 17.0, 6.1, '#o')]
    els += ring(10.4, 5.6, 11.2, 11.4, 2.4, 0.6, '#c')
    return M(G, els, G.NS + 'dgn3_gold')


def dgn3_gold_heap(G):
    """The treasury as it was left: the court's gold heaped against the wall, coin and plate, a cup and a dish on
    the heap, bright as the day it was counted."""
    rng = random.Random(9357)
    els = [B(0.5, 0.0, 1.0, 15.5, 0.6, 15.0, '#o')]
    els += G._lumps(rng, 0.0, 16.0, 0.0, 16.0, 0.4, 7.0, 18, ('#o', '#o', '#o', '#g'), size=(2.2, 4.2))
    for (x, z, a) in ((3.0, 12.0, 22.5), (12.5, 3.5, -22.5)):
        els += [B(x - 2.6, 0.4, z - 0.3, x + 2.6, 5.6, z + 0.3, '#o', r=R(a, 'y', x, 3.0, z))]
    els += [e for e in _goblet(9.0, 8.0) for e in [dict(e, **{'from': [e['from'][0], e['from'][1] - 5.0, e['from'][2]],
                                                              'to': [e['to'][0], e['to'][1] - 5.0, e['to'][2]]})]]
    return M(G, els, G.NS + 'dgn3_gold')


def dgn3_coffer_gold(G):
    """A strongbox of the vault, black with gilt straps, its lid thrown back and the gold to its rim."""
    rng = random.Random(9358)
    els = [B(2.0, 0.0, 4.0, 14.0, 7.0, 12.0, '#k'), B(1.7, 0.0, 3.7, 14.3, 1.0, 12.3, '#o'),
           B(1.7, 6.0, 3.7, 14.3, 7.0, 12.3, '#o')]
    for x in (4.0, 12.0):
        els.append(B(x - 0.6, 0.0, 3.6, x + 0.6, 7.2, 12.4, '#o'))
    els += [B(7.0, 3.4, 3.5, 9.0, 5.6, 4.0, '#o')]
    els += [B(2.6, 6.0, 4.6, 13.4, 7.8, 11.4, '#o')]
    els += G._lumps(rng, 2.6, 13.4, 4.6, 11.4, 7.4, 9.6, 8, ('#o', '#o', '#g'), size=(1.6, 2.6))
    hinge = R(-45, 'x', 8.0, 7.0, 12.0)
    els += [B(2.0, 7.0, 12.0, 14.0, 8.6, 20.0, '#k', r=hinge), B(1.7, 6.8, 11.8, 14.3, 7.4, 20.2, '#o', r=hinge)]
    for x in (4.0, 12.0):
        els.append(B(x - 0.6, 6.8, 11.8, x + 0.6, 8.8, 20.2, '#o', r=hinge))
    return M(G, els, G.NS + 'dgn3_gold')
