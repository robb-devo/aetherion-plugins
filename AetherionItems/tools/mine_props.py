"""The Shabby Mine's own props (2026-12-17, the deeper mine of the main island's polish) and the torn pennants of
the summit of Mount Skyreach: the shaft's cage, the boards that name the levels (and the inclines' way boards,
lettered apart on their two faces), the board at the cave-in, the sump's pump, the crew's coats on their pegs, the
crib's table set for the change of the shift, the summit's pennant.
gen_world_props.py builds them with the rest (codes 8900..8939 on minecraft:turtle_scute) and checks them with the
same rules; this file only holds their shapes and textures.

Model space as in gen_world_props.py: 16 px = 1 block, every coordinate inside -16..32, element rotations only by
-45/-22.5/0/22.5/45. A prop faces +z. Tall props have their foot at y = -16 (FOOT), low ones at y = 0. Things on a
wall have the wall behind them at z = 0. One model for one thing (Robb, 2026-12-16).
"""
import copy
import random

import main_props as M
from gen_hub_props import face_box, tiled

B, R, drum = M.B, M.R, M.drum

IRON = M.IRON
STEEL = 'minecraft:block/iron_block'
GATE = 'minecraft:block/anvil'                     # the cage's gate: worn dark iron, not bright
PLANK = M.PLANK
SPRUCE = M.SPRUCE
LOG = M.LOG
DARK = M.DARK
RAW_IRON = M.RAW_IRON
COAL = M.COAL

ROMAN = {'1': 'I', '2': 'II', '3': 'III'}
# mine_way_2 took the place of a LEVEL I board nobody hung (its lettering is the way board's back), so the codes
# after it stay as they were
_NAMES = ['mine_cage', 'mine_way_2', 'mine_level_2', 'mine_level_3', 'mine_board_danger', 'mine_pump',
          'mine_coats', 'mine_crib', 'summit_pennant', 'mine_way_3']
CODES = {name: 8900 + i for i, name in enumerate(_NAMES)}
FOOT = {'mine_cage': -16, 'summit_pennant': -16}


# ------------------------------------------------------------------------------------------------------- textures
def paint(G):
    """The level boards (LEVEL and its numeral in yellow on tarred boards, as the leap's board), the board at the
    cave-in (DANGER, KEEP OUT in red on a limed board with a red edge), the summit's cloth (a limed streamer with a
    faded madder band, its fly flogged to rags and holed)."""
    for i, (n, numeral) in enumerate(ROMAN.items()):
        cells = M._lettering(('LEVEL', numeral))

        def board(x, y, cells=cells):
            if y >= 32:
                return None
            if (x, y) in cells:
                return (236, 214, 138)
            if (x - 1, y - 1) in cells:
                return (58, 40, 24)
            if x in (0, 1, 62, 63) or y in (0, 1, 30, 31):
                return (70, 48, 28)
            return (110, 78, 44) if y % 8 else (92, 64, 36)
        G._paint('mine_level_' + n, 8900 + i, 3, board, size=64)
    cells = M._lettering(('DANGER', 'KEEP OUT'))

    def danger(x, y):
        if y >= 32:
            return None
        if (x, y) in cells:
            return (168, 34, 30)
        if x in (0, 1, 2, 61, 62, 63) or y in (0, 1, 2, 29, 30, 31):
            return (168, 34, 30) if ((x + y) // 4) % 2 == 0 else (222, 214, 196)
        return (222, 214, 196) if (x * 5 + y * 3) % 17 else (200, 192, 172)
    G._paint('mine_danger', 8910, 4, danger, size=64)
    rng = random.Random(8911)
    holes = {(rng.randrange(6, 30), rng.randrange(3, 13)) for _ in range(9)}

    def cloth(x, y):
        # 32 x 16 texels used (the upper half of a 32 px sheet): the hoist at x = 0, the fly at x = 31
        if y >= 16:
            return None
        if (x, y) in holes:
            return None
        if x >= 20:                                                       # the fly: tongues torn to rags
            tongue = (y // 3) % 2 == 0
            reach = 31 if tongue else 23 + (y * 7) % 5
            if x > reach or (x > 24 and (x * 3 + y * 5) % 7 == 0):
                return None
        if (y in (0, 15)) and (x * 11 + 3) % 5 == 0:                     # a frayed edge
            return None
        if 6 <= y <= 9:
            return (150, 66, 52) if (x + y) % 9 else (132, 58, 46)        # the band, faded
        return (226, 218, 198) if (x // 4 + y) % 7 else (206, 198, 178)
    G._paint('summit_cloth', 8912, 5, cloth, size=32)


# ------------------------------------------------------------------------------------------------------- models
def cage(G):
    """The shaft's cage, three blocks every way (foot at y = -16): an iron frame on a plank deck, barred on three
    sides, its gate of flat bars to the front (+z), a bonnet of plates with the bridle the chain takes, and in it a
    tub of ore on its way up. The cage carries ore, not people."""
    I, G2, P = '#i', '#g', '#p'
    els = [B(-16.0, -16.0, -16.0, 32.0, -14.0, 32.0, P),
           B(-16.0, -14.0, -16.0, 32.0, -13.0, -14.6, I), B(-16.0, -14.0, 30.6, 32.0, -13.0, 32.0, I),
           B(-16.0, -14.0, -14.6, -14.6, -13.0, 30.6, I), B(30.6, -14.0, -14.6, 32.0, -13.0, 30.6, I)]
    for (x0, z0) in ((-16.0, -16.0), (30.6, -16.0), (-16.0, 30.6), (30.6, 30.6)):
        els.append(B(x0, -13.0, z0, x0 + 1.4, 29.0, z0 + 1.4, I))
    els += [B(-16.0, 29.0, -16.0, 32.0, 30.4, -14.6, I), B(-16.0, 29.0, 30.6, 32.0, 30.4, 32.0, I),
            B(-16.0, 29.0, -14.6, -14.6, 30.4, 30.6, I), B(30.6, 29.0, -14.6, 32.0, 30.4, 30.6, I),
            B(-15.0, 30.4, -15.0, 31.0, 31.0, 31.0, '#b'),                  # the bonnet
            B(-16.0, 7.0, -15.8, 32.0, 8.2, -14.8, I), B(-15.8, 7.0, -14.6, -14.8, 8.2, 30.6, I),
            B(30.8, 7.0, -14.6, 31.8, 8.2, 30.6, I)]
    for v in range(-11, 30, 5):                                            # the bars, back and sides
        els += [B(v, -13.0, -15.6, v + 0.8, 29.0, -14.8, I), B(-15.6, -13.0, v, -14.8, 29.0, v + 0.8, I),
                B(30.8, -13.0, v, 31.6, 29.0, v + 0.8, I)]
    for y in (-9.0, 1.0, 11.0, 21.0):                                      # the gate: flat bars across, two upright
        els.append(B(-14.6, y, 30.8, 30.6, y + 1.4, 31.6, G2))
    for x in (-4.0, 7.4, 19.0):
        els.append(B(x, -13.0, 31.0, x + 1.2, 28.0, 31.4, G2))
    els += [B(6.6, 31.0, -12.0, 9.4, 32.0, 28.0, I), B(5.8, 31.0, 5.8, 10.2, 32.0, 10.2, G2)]       # the bridle
    # the tub with its ore
    els += [B(-7.0, -13.0, -4.0, 23.0, -1.0, 20.0, P), B(-7.4, -7.0, -4.4, 23.4, -5.8, 20.4, I),
            B(-7.4, -2.2, -4.4, 23.4, -1.0, 20.4, I)]
    rng = random.Random(8903)
    for k in range(9):
        x = rng.uniform(-6.0, 17.0)
        z = rng.uniform(-3.0, 14.0)
        s = rng.uniform(4.0, 6.0)
        els.append(B(round(x, 2), -1.0, round(z, 2), round(x + s, 2), round(-1.0 + rng.uniform(1.6, 4.0), 2),
                     round(z + s * 0.9, 2), '#o' if k % 3 else '#c'))
    return G.model({'i': IRON, 'g': GATE, 'p': PLANK, 'b': 'minecraft:block/polished_blackstone_bricks',
                    'o': RAW_IRON, 'c': COAL}, els, particle=IRON)


def danger_board(G):
    """The board at the cave-in: limed boards on two stakes driven into the rubble, DANGER, KEEP OUT in red on both
    faces, a bar nailed across the back."""
    e = face_box([-2.0, 8.0, 7.2], [18.0, 18.0, 8.6], '#w')
    e['faces']['south'] = {'texture': '#t', 'uv': [0, 0, 16, 8]}
    e['faces']['north'] = {'texture': '#t', 'uv': [0, 0, 16, 8]}
    els = [e, B(0.4, 0.0, 8.6, 2.0, 20.4, 10.2, '#s'), B(14.0, 0.0, 8.6, 15.6, 19.2, 10.2, '#s'),
           B(-2.4, 12.4, 8.6, 18.4, 13.6, 9.6, '#s'),
           B(0.8, 16.2, 6.8, 1.6, 17.0, 7.2, '#i'), B(14.4, 16.2, 6.8, 15.2, 17.0, 7.2, '#i'),
           B(0.8, 9.0, 6.8, 1.6, 9.8, 7.2, '#i'), B(14.4, 9.0, 6.8, 15.2, 9.8, 7.2, '#i')]
    return G.model({'w': 'minecraft:block/birch_planks', 't': G.NS + 'mine_danger', 's': SPRUCE, 'i': IRON}, els,
                   particle='minecraft:block/birch_planks')


def pump(G):
    """The sump's pump on the kerb: a trestle carrying the rocking beam, the beam's far end over the barrel (a bored
    log standing in the water past the kerb, +z, bound with iron), the rod down into it, the spout and its launder
    back over the kerb, the handle's end worn pale."""
    W, I = '#w', '#i'
    els = [B(2.0, 0.0, 2.0, 3.6, 15.0, 3.6, W), B(12.4, 0.0, 2.0, 14.0, 15.0, 3.6, W),
           B(2.0, 0.0, 6.4, 3.6, 13.0, 8.0, W, r=R(-22.5, 'x', 2.8, 0.0, 7.2)),
           B(12.4, 0.0, 6.4, 14.0, 13.0, 8.0, W, r=R(-22.5, 'x', 13.2, 0.0, 7.2)),
           B(1.6, 15.0, 1.6, 14.4, 16.4, 4.0, W), B(7.0, 16.4, 2.2, 9.0, 18.0, 3.4, I)]
    beam = [B(7.2, 16.8, -12.0, 8.8, 18.6, 24.0, '#b'), B(6.8, 16.6, -14.0, 9.2, 19.0, -11.0, '#h'),
            B(7.6, 18.6, 21.0, 8.4, 19.6, 23.0, I)]
    els += M.tilt(beam, R(-22.5, 'x', 8.0, 17.7, 2.8))
    els += [B(7.4, 6.0, 20.0, 8.6, 16.0, 21.2, I)]                          # the rod
    els += drum(8.0, 20.6, 3.0, -16.0, 8.0, '#l', '#t')                    # the barrel
    els += drum(8.0, 20.6, 3.3, 5.0, 6.2, I) + drum(8.0, 20.6, 3.3, -4.0, -2.8, I)
    els += [B(7.0, 3.6, 9.6, 9.0, 5.0, 17.8, W), B(6.4, 2.8, 4.0, 9.6, 3.6, 10.6, W),   # spout and launder
            B(6.4, 3.6, 4.0, 6.8, 4.6, 10.6, W), B(9.2, 3.6, 4.0, 9.6, 4.6, 10.6, W),
            B(6.8, 3.4, 4.0, 9.2, 3.6, 10.6, '#q')]
    return G.model({'w': SPRUCE, 'i': IRON, 'b': LOG, 'h': 'minecraft:block/stripped_birch_log',
                    'l': 'minecraft:block/spruce_log', 't': 'minecraft:block/spruce_log_top',
                    'q': 'minecraft:block/water_still'}, els, particle=SPRUCE)


def coats(G):
    """The crew's coats on the crib's wall: a peg rail, a brown coat and a grey one hung by their collars, a hard
    hat on the third peg, a lamp's bag on the last."""
    els = [B(-6.0, 19.0, 0.0, 22.0, 21.0, 1.6, '#w')]
    for x in (-3.0, 4.0, 11.0, 18.0):
        els += [B(x, 19.6, 1.6, x + 1.2, 20.6, 3.6, '#w')]
    for (x0, cloth, fold) in ((-6.4, '#a', '#A'), (0.8, '#c', '#C')):
        els += [B(x0, 5.0, 1.2, x0 + 7.6, 18.2, 3.8, cloth),                 # the body
                B(x0 + 1.4, 17.4, 1.4, x0 + 6.2, 19.8, 4.2, fold),          # the collar
                B(x0 - 0.6, 8.0, 1.6, x0 + 0.6, 17.0, 3.4, cloth),          # the sleeves
                B(x0 + 7.0, 8.0, 1.6, x0 + 8.2, 17.0, 3.4, cloth),
                B(x0 + 3.6, 5.0, 3.8, x0 + 4.0, 16.4, 4.0, fold)]           # the button line
    els += [B(9.0, 15.4, 1.2, 15.8, 18.6, 7.4, '#h'), B(8.2, 15.0, 0.6, 16.6, 15.6, 8.2, '#h'),
            B(11.6, 16.4, 7.4, 13.2, 17.8, 7.8, '#k')]
    els += [B(16.6, 11.0, 1.4, 21.0, 18.6, 4.6, '#s'), B(18.2, 18.6, 2.4, 19.4, 20.4, 3.8, '#s')]
    return G.model({'w': DARK, 'a': 'minecraft:block/brown_wool', 'A': 'minecraft:block/brown_terracotta',
                    'c': 'minecraft:block/gray_wool', 'C': 'minecraft:block/gray_terracotta',
                    'h': 'minecraft:block/orange_terracotta', 'k': 'minecraft:block/glowstone',
                    's': 'minecraft:block/brown_terracotta'}, els, particle=DARK)


def crib(G):
    """The crib's table, set for the change of the shift: a trestle table two blocks long (centred on the boundary
    of its two cells), scrubbed boards, snap tins open and shut, a stone jug, three mugs, a loaf and its knife."""
    W, I = '#w', '#i'
    els = [B(-16.0, 11.4, 2.6, 16.0, 13.0, 13.4, '#p'), B(-15.0, 10.4, 3.6, 15.0, 11.4, 4.6, W),
           B(-15.0, 10.4, 11.4, 15.0, 11.4, 12.4, W)]
    for x in (-13.0, 11.6):
        els += [B(x, 0.0, 3.4, x + 1.4, 10.4, 4.8, W), B(x, 0.0, 11.2, x + 1.4, 10.4, 12.6, W),
                B(x, 2.6, 4.8, x + 1.4, 3.8, 11.2, W)]
    els += [B(-11.6, 3.0, 7.4, 11.6, 4.2, 8.6, W)]
    els += [B(-12.0, 13.0, 4.0, -7.6, 15.2, 7.0, '#t'), B(-12.0, 15.2, 3.0, -7.6, 15.6, 4.0, '#t'),
            B(-6.0, 13.0, 9.0, -1.6, 15.2, 12.0, '#t'), B(-6.0, 15.2, 9.0, -1.6, 15.6, 12.0, '#t'),
            B(4.4, 13.0, 4.4, 8.6, 15.0, 7.6, '#t')]
    els += drum(0.6, 6.4, 1.8, 13.0, 18.0, '#j') + [B(-0.2, 18.0, 5.6, 1.4, 18.8, 7.2, '#j'),
                                                   B(2.4, 15.0, 6.0, 3.2, 17.0, 6.8, '#j')]
    for (x, z) in ((-9.0, 10.0), (3.6, 10.2), (10.6, 5.0)):
        els += [B(x, 13.0, z, x + 1.8, 15.2, z + 1.8, '#m')]
    els += [B(9.0, 13.0, 8.6, 14.4, 15.6, 11.6, '#b'), B(9.6, 15.6, 9.2, 13.8, 16.0, 11.0, '#b'),
            B(8.0, 13.0, 12.0, 14.0, 13.3, 12.6, I)]
    return G.model({'w': SPRUCE, 'p': 'minecraft:block/oak_planks', 'i': IRON, 't': STEEL,
                    'j': 'minecraft:block/terracotta', 'm': 'minecraft:block/white_terracotta',
                    'b': 'minecraft:block/stripped_oak_log'}, els, particle='minecraft:block/oak_planks')


def summit_pennant(G):
    """A pennant on the summit, the wind's for years (foot at y = -16): a tall ash pole with a knob, the long
    streamer flogged to rags, its fly in tatters, hung in three runs that ripple; it streams to the model's right
    (+x) as the town's pennants do."""
    els = tiled([7.4, -16.0, 7.4], [8.6, 30.0, 8.6], '#w') + drum(8.0, 8.0, 1.2, 30.0, 32.0, '#g')
    els += [B(7.0, -16.0, 7.0, 9.0, -13.0, 9.0, '#w')]
    runs = ((8.6, 16.0, 0.0, None), (16.0, 24.0, 5.3, R(22.5, 'y', 16.0, 22.0, 8.0)),
            (23.4, 31.6, 10.7, R(-22.5, 'y', 23.4, 22.0, 10.8)))
    for (x0, x1, u0, r) in runs:
        z = 8.0 if x0 < 16.0 else (8.0 if x0 < 23.0 else 10.8)
        c = face_box([x0, 17.0, z - 0.15], [x1, 27.0, z + 0.15], '#c', rot=r)
        u1 = min(16.0, u0 + 5.3 + (0.0 if x0 < 23.0 else 0.0))
        for f in ('north', 'south'):
            c['faces'][f] = {'texture': '#c', 'uv': [u0, 0, u1, 8] if f == 'south' else [u1, 0, u0, 8]}
        for f in ('east', 'west', 'up', 'down'):
            del c['faces'][f]
        els.append(c)
    return G.model({'w': 'minecraft:block/stripped_birch_log', 'g': IRON, 'c': G.NS + 'summit_cloth'}, els,
                   particle='minecraft:block/stripped_birch_log')


def way_board(G, board, n):
    """The board over an incline's mouth: the level it leads down to on its face (+z, the side you meet going down),
    the level it hangs in on its back (the side you meet coming up), so the way down and the way out both read. The
    name board's shape, its back lettered apart."""
    els = copy.deepcopy(board['elements'])
    els[0]['faces']['north'] = {'texture': '#b', 'uv': [0, 0, 16, 8]}
    return G.model({'w': DARK, 'i': IRON, 't': G.NS + 'mine_level_' + n, 'b': G.NS + 'mine_level_' + str(int(n) - 1)},
                   els, particle=DARK)


def build(G):
    """(built models, their light centres, base models). Called by gen_world_props.main()."""
    paint(G)
    built = {'mine_cage': cage(G), 'mine_board_danger': danger_board(G), 'mine_pump': pump(G), 'mine_coats': coats(G),
             'mine_crib': crib(G), 'summit_pennant': summit_pennant(G)}
    board = M.name_plate(G, 'board')
    for n in ('2', '3'):
        built['mine_level_' + n] = G.child(board['elements'], G.NS + 'name_board', {'t': G.NS + 'mine_level_' + n})
        built['mine_way_' + n] = way_board(G, board, n)
    return built, {}, {}
