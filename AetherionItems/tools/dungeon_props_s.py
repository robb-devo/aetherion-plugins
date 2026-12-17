"""The dungeons' props, part s: the small rooms, the lobby and the exit of Floor 1. Codes 9040..9079 (see dungeon_props.py: PARTS).

One function per name in _NAMES, each returning G.model(textures, elements, particle=...) or, for a lamp,
(model, [centre of the flame]). The helpers and textures of dungeon_props.py are there to use through D() (the
base module imports this one, so import it late).

What these rooms needed and the base family did not have: the archive of the struck rolls (shelves, heaps of rolls,
the great roll on its board), the Intake (the counter, what was taken from the Nameless at the door, the manacle
rail), solitary's iron doors, the strongroom's boxes, the shrine of the one name nobody struck, the crown's torn
banner and its guards' gear.
"""
import random

BASE = 9040
ROOM = 40
_NAMES = (
    # the archive
    'dgn_shelf_rolls', 'dgn_shelf_fallen', 'dgn_rolls_heap', 'dgn_roll_board',
    # the Intake
    'dgn_intake_counter', 'dgn_effects_heap', 'dgn_manacle_rail',
    # solitary
    'dgn_cell_door', 'dgn_cell_door_fallen',
    # the strongroom
    'dgn_coffer',
    # the crown and its guards
    'dgn_guard_shield', 'dgn_crown_banner', 'dgn_armour_stand',
    # the shrine
    'dgn_name_slab', 'dgn_kneeler', 'dgn_candle_wall',
    # the drains
    'dgn_drain_mouth',
)
FOOT = {'dgn_shelf_rolls': -16}


def D():
    import dungeon_props
    return dungeon_props


def paint(G):
    def scroll(x, y):
        """The end of a rolled sheet: rings of parchment round a dark eye."""
        d = max(abs(x - 7.5), abs(y - 7.5))
        base = (214, 196, 150) if int(d) % 2 == 0 else (176, 154, 110)
        if d < 1.5:
            base = (74, 58, 42)
        return base
    G._paint('dgn_rollend', 9040, 4, scroll)

    def ledger(x, y):
        """Spines of bound rolls side by side: oxblood, tan, black, each with a paler band."""
        spine = (x // 4) % 4
        base = ((96, 40, 34), (122, 92, 58), (52, 46, 44), (84, 70, 40))[spine]
        if x % 4 == 0:
            base = (30, 26, 26)
        if y in (3, 4, 11):
            base = G._mix(base, (190, 168, 110), 0.55)
        return base
    G._paint('dgn_rollspine', 9041, 4, ledger)

    def cloth(x, y):
        """The crown's cloth: a faded red with a paler border and a crown picked out in old gold, half unpicked."""
        base = G._mix((122, 38, 36), (92, 28, 30), ((x + y * 3) % 5) / 5.0)
        if x in (0, 1, 14, 15):
            base = (150, 120, 70)
        crown = (y == 9 and 4 <= x <= 11) or (y in (6, 7, 8) and x in (4, 7, 8, 11)) or (y == 5 and x in (4, 11))
        if crown and (x * 7 + y * 3) % 5:
            base = (196, 160, 78)
        return base
    G._paint('dgn_crowncloth', 9042, 5, cloth)

    def names(x, y):
        """A wall of names: every line chiselled out to a rough scar, one line left whole and gilded."""
        base = G._mix((168, 170, 160), (148, 150, 142), ((x * 3 + y * 5) % 7) / 7.0)
        if y in (2, 5, 11, 14) and 2 <= x <= 13:
            base = (96, 96, 92) if (x * 5 + y) % 3 else (120, 120, 114)        # struck: a ragged groove
        if y == 8 and 3 <= x <= 12 and x not in (6, 10):
            base = (226, 188, 92)                                             # the one that was left
        return base
    G._paint('dgn_namewall', 9043, 3, names)

    def struck(x, y):
        base = G._mix((168, 170, 160), (148, 150, 142), ((x * 3 + y * 5) % 7) / 7.0)
        if y in (2, 5, 8, 11, 14) and 2 <= x <= 13:
            base = (96, 96, 92) if (x * 5 + y * 3) % 3 else (120, 120, 114)
        return base
    G._paint('dgn_namestruck', 9045, 3, struck)

    def leather(x, y):
        base = G._mix((92, 62, 40), (70, 46, 32), ((x * 5 + y * 3) % 6) / 6.0)
        if (x + y * 5) % 13 == 0:
            base = (116, 84, 56)
        return base
    G._paint('dgn_oldleather', 9044, 4, leather)


# ------------------------------------------------------------------------------------------------- the archive
def _shelf_frame(B, tiled, x0, x1, y0, y1, depth, wood, dark):
    els = [B(x0, y0, 0.0, x0 + 1.4, y1, depth, dark), B(x1 - 1.4, y0, 0.0, x1, y1, depth, dark),
           B((x0 + x1) / 2 - 0.7, y0, 0.0, (x0 + x1) / 2 + 0.7, y1, depth, dark)]
    els += tiled([x0, y0, 0.0], [x1, y1, 0.7], wood)
    return els


def dgn_shelf_rolls(G):
    """A press of the archive against the wall (z = 0): three blocks wide, two and a half high, four boards. Rolls
    lie in it end on, bound ledgers stand between them; the top board is half empty where somebody pulled the
    rolls out by the armful."""
    d = D()
    B, tiled = d.B, d.tiled
    W, T, S, L = '#w', '#t', '#s', '#l'
    els = _shelf_frame(B, tiled, -16.0, 32.0, -16.0, 24.0, 7.0, W, T)
    rng = random.Random(9040)
    for row, y in enumerate((-16.0, -6.0, 4.0, 14.0)):
        els += tiled([-16.0, y, 0.7], [32.0, y + 1.2, 7.0], W)
        for bay, (a, b) in enumerate(((-14.4, 7.0), (9.0, 30.4))):
            kind = rng.choice(('rolls', 'rolls', 'ledgers', 'mixed')) if row < 3 else rng.choice(('few', 'none'))
            if kind in ('rolls', 'mixed'):
                w = (b - a) if kind == 'rolls' else (b - a) * 0.5
                n = int(w // 2.9)
                for i in range(n):
                    x = a + i * 2.9 + rng.uniform(0.0, 0.3)
                    els.append(B(x, y + 1.2, 1.0, x + 2.5, y + 3.7, 6.4 + rng.uniform(-0.6, 0.3), S))
                    if rng.random() < 0.55 and i < n - 1:
                        els.append(B(x + 1.4, y + 3.7, 1.2, x + 3.9, y + 6.2, 6.0, S))
            if kind in ('ledgers', 'mixed'):
                x = a if kind == 'ledgers' else a + (b - a) * 0.5 + 0.6
                els.append(B(x, y + 1.2, 1.0, b - rng.uniform(0.4, 3.0), y + 7.6, 5.6, L))
            if kind == 'few':
                x = a + rng.uniform(1.0, 8.0)
                els += [B(x, y + 1.2, 1.0, x + 2.5, y + 3.7, 6.2, S),
                        B(x + 5.0, y + 1.2, 2.0, x + 11.0, y + 3.2, 4.4, S, r=d.R(22.5, 'y', x + 8.0, y + 1.2, 3.2))]
    els += tiled([-16.0, 22.8, 0.0], [32.0, 24.0, 7.4], T)
    return G.model({'w': d.DARK, 't': d.TAR, 's': G.NS + 'dgn_rollend', 'l': G.NS + 'dgn_rollspine'}, els,
                   particle=d.DARK)


def dgn_shelf_fallen(G):
    """A press that came down on its face and broke its back over what it fell on: two blocks long, the boards
    sprung, rolls spilt out from under it."""
    d = D()
    B, tiled = d.B, d.tiled
    W, T, S, L = '#w', '#t', '#s', '#l'
    lean = d.R(-22.5, 'x', 8.0, 0.0, 0.0)
    els = d.tilt(tiled([-8.0, 0.0, 0.0], [24.0, 1.2, 22.0], W), lean)
    for x in (-8.0, 7.3, 22.6):
        els += d.tilt([B(x, 1.2, 0.0, x + 1.4, 6.4, 22.0, T)], lean)
    for z in (5.0, 11.0, 17.0):
        els += d.tilt([B(-8.0, 1.2, z, 24.0, 6.0, z + 1.0, W)], lean)
    rng = random.Random(9041)
    els += G._lumps(rng, -8.0, 24.0, 18.0, 30.0, 0.0, 3.4, 9, (S, S, L), size=(2.4, 3.4))
    els += [B(-4.0, 0.0, 24.0, 4.0, 2.4, 26.4, S, r=d.R(22.5, 'y', 0.0, 0.0, 25.0)),
            B(12.0, 0.0, 26.0, 20.0, 2.4, 28.4, S, r=d.R(-22.5, 'y', 16.0, 0.0, 27.0))]
    return G.model({'w': d.DARK, 't': d.TAR, 's': G.NS + 'dgn_rollend', 'l': G.NS + 'dgn_rollspine'}, els,
                   particle=d.DARK)


def dgn_rolls_heap(G):
    """Rolls thrown in a heap to be burnt: the ones at the edge are whole, the ones in the middle are char."""
    d = D()
    B = d.B
    S, L, C = '#s', '#l', '#c'
    rng = random.Random(9042)
    els = G._lumps(rng, 0.0, 16.0, 0.0, 16.0, 0.0, 6.0, 12, (S, S, L, C), size=(2.4, 3.6))
    els += G._lumps(rng, 4.0, 12.0, 4.0, 12.0, 3.0, 8.0, 5, (C, C, S), size=(2.2, 3.0))
    for (x, z, a) in ((-2.0, 3.0, 22.5), (9.0, 14.0, -22.5), (12.0, -1.0, 45)):
        els.append(B(x, 0.0, z, x + 7.0, 2.4, z + 2.4, S, r=d.R(a, 'y', x + 3.5, 0.0, z + 1.2)))
    return G.model({'s': G.NS + 'dgn_rollend', 'l': G.NS + 'dgn_rollspine', 'c': d.COAL}, els,
                   particle=G.NS + 'dgn_rollend')


def dgn_roll_board(G):
    """The great roll on the wall (z = 0): three blocks of sheets under an oak rail, every name of a year struck
    through in red, the council's seal hanging from its ribbon."""
    d = D()
    B, tiled = d.B, d.tiled
    els = tiled([-16.0, 0.0, 0.0], [32.0, 30.0, 0.8], '#d')
    els += tiled([-16.0, 28.6, 0.0], [32.0, 30.6, 1.6], '#t') + tiled([-16.0, -0.6, 0.0], [32.0, 1.0, 1.4], '#t')
    for i in range(3):
        x = -15.0 + i * 16.0
        for j, y in enumerate((2.0, 15.6)):
            drop = 0.0 if (i + j) % 2 else 1.2
            els.append(G.face_box([x, y + drop, 0.8], [x + 14.0, y + 12.6, 1.1], '#r',
                                  {'south': ('#r', [0, 0, 16, 16])}))
    els += [B(22.0, 2.0, 1.1, 23.0, 7.0, 1.4, '#c'), B(20.6, -0.4, 1.1, 24.4, 3.0, 1.9, '#c')]
    for x in (-12.0, 8.0, 28.0):
        els.append(B(x - 0.4, 29.0, 1.6, x + 0.4, 29.8, 2.0, '#i'))
    return G.model({'d': d.DARK, 't': d.TAR, 'r': G.NS + 'dgn_roll', 'c': G.NS + 'dgn_crowncloth',
                    'i': G.NS + 'dgn_iron'}, els, particle=d.DARK)


# -------------------------------------------------------------------------------------------------- the Intake
def dgn_intake_counter(G):
    """The Intake's counter, two blocks long: a slab of oak on a panelled front. On it the day's ledger, the stamp,
    and the tray of what was taken off the last of them: rings, a comb, a child's wooden horse."""
    d = D()
    B, tiled = d.B, d.tiled
    Dk, T = '#d', '#t'
    els = tiled([-8.0, 0.0, 4.0], [24.0, 13.0, 11.0], Dk)
    for x in (-8.0, 2.4, 12.8, 23.0):
        els.append(B(x - 0.4, 0.0, 3.4, x + 1.0, 13.0, 4.0, T))
    els += tiled([-9.0, 13.0, 2.6], [25.0, 14.6, 12.6], T)
    els.append(G.face_box([-5.0, 14.6, 4.0], [3.0, 15.4, 11.0], Dk, {'up': ('#r', [0, 0, 16, 16])}))
    els += d.oct(B(5.6, 14.6, 5.0, 7.8, 17.4, 7.2, '#i'))                                   # the stamp
    els += [B(6.3, 17.4, 5.7, 7.1, 19.6, 6.5, T)]
    els += [B(11.0, 14.6, 4.0, 22.0, 15.2, 11.0, '#l'), B(11.0, 15.2, 4.0, 22.0, 16.0, 4.6, '#l'),
            B(11.0, 15.2, 10.4, 22.0, 16.0, 11.0, '#l'), B(11.0, 15.2, 4.6, 11.6, 16.0, 10.4, '#l'),
            B(21.4, 15.2, 4.6, 22.0, 16.0, 10.4, '#l')]
    els += [B(12.6, 15.2, 5.4, 13.8, 15.7, 6.6, '#g'), B(14.6, 15.2, 8.6, 15.6, 15.6, 9.6, '#g'),
            B(16.0, 15.2, 5.2, 19.0, 15.6, 6.0, '#b'),                                       # a comb
            B(17.0, 15.2, 7.4, 20.4, 17.2, 8.6, '#w'), B(19.8, 17.0, 7.5, 21.0, 18.8, 8.5, '#w'),  # the horse
            B(17.2, 14.9, 7.5, 17.8, 15.4, 8.5, '#w')]
    return G.model({'d': d.DARK, 't': d.TAR, 'r': G.NS + 'dgn_roll', 'i': G.NS + 'dgn_iron',
                    'l': G.NS + 'dgn_oldleather', 'g': 'minecraft:block/raw_gold_block', 'b': G.NS + 'dgn_bone',
                    'w': d.PLANK}, els, particle=d.DARK)


def dgn_effects_heap(G):
    """What they came in with: bundles, boots in pairs and not in pairs, a coat, a crutch, sorted by nobody."""
    d = D()
    B = d.B
    rng = random.Random(9045)
    els = G._lumps(rng, 0.0, 16.0, 1.0, 16.0, 0.0, 7.0, 9, ('#s', '#s', '#c', '#l'), size=(3.4, 5.4))
    for (x, z, a) in ((1.0, 0.0, 22.5), (6.0, -1.0, -22.5), (11.0, 0.6, 0), (-2.0, 9.0, 45)):
        els += [B(x, 0.0, z, x + 2.0, 1.4, z + 4.0, '#l', r=d.R(a, 'y', x + 1.0, 0.0, z + 2.0)),
                B(x, 1.4, z + 2.4, x + 2.0, 4.2, z + 4.0, '#l', r=d.R(a, 'y', x + 1.0, 0.0, z + 2.0))]
    els.append(B(13.0, 0.0, 6.0, 14.0, 15.0, 7.0, '#w', r=d.R(-22.5, 'z', 13.5, 0.0, 6.5)))  # the crutch
    els.append(B(16.4, 12.6, 5.0, 20.4, 13.8, 8.0, '#w', r=d.R(-22.5, 'z', 13.5, 0.0, 6.5)))
    els.append(B(3.0, 6.0, 5.0, 11.0, 7.2, 12.0, '#c', r=d.R(22.5, 'x', 7.0, 6.0, 8.0)))    # a coat thrown on top
    return G.model({'s': G.NS + 'dgn_sack', 'c': d.CLOTH, 'l': G.NS + 'dgn_oldleather', 'w': d.PLANK}, els,
                   particle=G.NS + 'dgn_sack')


def dgn_manacle_rail(G):
    """The rail they were made fast to while they waited (wall at z = 0): three blocks of iron bar on brackets,
    a pair of manacles every arm's length, two pairs still shut."""
    d = D()
    B, tiled = d.B, d.tiled
    I, Rr = '#i', '#r'
    els = tiled([-16.0, 11.0, 2.0], [32.0, 12.4, 3.4], I)
    for x in (-13.0, 8.0, 29.0):
        els += [B(x - 0.8, 9.0, 0.0, x + 0.8, 14.4, 0.8, I), B(x - 0.6, 11.1, 0.8, x + 0.6, 12.3, 2.0, I)]
    for i, x in enumerate((-9.0, 0.0, 16.0, 25.0)):
        for dx in (-1.8, 1.8):
            els += d.links(x + dx, 2.9, 5.0, 11.0, I, k=0.8)
            shut = i in (1, 2)
            els.append(B(x + dx - 1.3, 2.6 if shut else 3.2, 1.8, x + dx + 1.3, 5.0, 4.2, Rr))
            if shut:
                els.append(B(x + dx - 0.7, 3.2, 2.4, x + dx + 0.7, 4.4, 3.6, '#k'))
    return G.model({'i': G.NS + 'dgn_iron', 'r': G.NS + 'dgn_rust', 'k': G.NS + 'dgn_socket'}, els,
                   particle=G.NS + 'dgn_iron')


# ---------------------------------------------------------------------------------------------------- solitary
def _cell_door(d, lying):
    """One block wide, two high: oak under iron, a shuttered spy hole, a slot at the foot for the bowl."""
    B, tiled = d.B, d.tiled
    Dk, I, Rr, K = '#d', '#i', '#r', '#k'

    def P(x0, y0, z0, x1, y1, z1, tex):
        if lying:                                   # the door on its back: its height runs along z
            return B(x0, z0 - 6.6, y0 - 8.0, x1, z1 - 6.6, y1 - 8.0, tex)
        return B(x0, y0, z0, x1, y1, z1, tex)
    els = [P(0.6, 0.0, 6.6, 15.4, 16.0, 8.6, Dk), P(0.6, 16.0, 6.6, 15.4, 31.0, 8.6, Dk)]
    for y in (2.6, 13.6, 26.0):
        els.append(P(0.0, y, 8.6, 16.0, y + 2.2, 9.3, I))
        for x in (2.0, 8.0, 14.0):
            els.append(P(x - 0.5, y + 0.6, 9.3, x + 0.5, y + 1.6, 9.7, Rr))
    els += [P(4.6, 19.6, 8.6, 11.4, 24.0, 9.2, I), P(5.6, 20.6, 9.2, 10.4, 23.0, 9.4, K),
            P(6.6, 20.6, 9.3, 7.2, 23.0, 9.7, I), P(8.8, 20.6, 9.3, 9.4, 23.0, 9.7, I),      # the spy hole's bars
            P(3.6, 0.0, 8.6, 12.4, 1.8, 9.1, K),                                            # the slot for the bowl
            P(11.6, 12.4, 9.3, 15.0, 16.6, 10.2, Rr), P(12.8, 13.6, 10.2, 13.8, 15.0, 10.4, K),
            P(-0.4, 4.0, 7.2, 0.6, 7.0, 9.0, I), P(-0.4, 24.0, 7.2, 0.6, 27.0, 9.0, I)]       # hinges
    return els


def dgn_cell_door(G):
    d = D()
    return G.model({'d': d.DARK, 'i': G.NS + 'dgn_iron', 'r': G.NS + 'dgn_rust', 'k': G.NS + 'dgn_socket'},
                   _cell_door(d, False), particle=d.DARK)


def dgn_cell_door_fallen(G):
    """The same door torn off its hinges, flat on the floor, the frame's bolts still in it."""
    d = D()
    els = _cell_door(d, True)
    els += [d.B(-2.0, 0.0, 1.0, -0.6, 1.2, 3.0, '#i'), d.B(-2.4, 0.0, 18.0, -0.8, 1.0, 20.4, '#i')]
    return G.model({'d': d.DARK, 'i': G.NS + 'dgn_iron', 'r': G.NS + 'dgn_rust', 'k': G.NS + 'dgn_socket'},
                   els, particle=d.DARK)


# ----------------------------------------------------------------------------------------------- the strongroom
def dgn_coffer(G):
    """A strongbox of the old crown: oak in a cage of iron straps, a round lid, a lock the size of a fist. A
    smaller coffer sits on the floor beside it with its hasp broken."""
    d = D()
    B, tiled = d.B, d.tiled
    Dk, I, Rr, K = '#d', '#i', '#r', '#k'
    els = [B(0.0, 0.0, 3.0, 13.0, 7.0, 12.0, Dk), B(0.4, 7.0, 3.4, 12.6, 9.4, 11.6, Dk),
           B(1.4, 9.4, 4.2, 11.6, 10.6, 10.8, Dk)]
    for x in (0.6, 5.7, 10.8):
        els += [B(x, 0.0, 2.7, x + 1.6, 7.2, 12.3, I), B(x, 7.2, 3.1, x + 1.6, 9.7, 11.9, I),
                B(x, 9.7, 3.9, x + 1.6, 10.9, 11.1, I)]
    els += [B(-0.3, 6.2, 2.7, 13.3, 7.4, 12.3, I), B(4.9, 3.4, 12.0, 8.1, 7.0, 13.0, Rr),
            B(6.0, 4.4, 13.0, 7.0, 5.8, 13.2, K), B(-0.8, 3.0, 6.0, 0.0, 4.4, 9.0, I), B(13.0, 3.0, 6.0, 13.8, 4.4, 9.0, I)]
    cof = [B(11.0, 0.0, 9.0, 18.0, 4.0, 14.0, Dk), B(10.7, 3.2, 8.7, 18.3, 4.2, 14.3, I),
           B(11.0, 4.2, 9.0, 18.0, 5.2, 11.0, Dk), B(14.0, 1.6, 14.0, 15.4, 3.4, 14.5, Rr)]
    els += d.tilt(cof, d.R(22.5, 'y', 14.5, 0.0, 11.5))
    return G.model({'d': d.DARK, 'i': G.NS + 'dgn_iron', 'r': G.NS + 'dgn_rust', 'k': G.NS + 'dgn_socket'}, els,
                   particle=d.DARK)


# --------------------------------------------------------------------------------------- the crown and its guards
def dgn_guard_shield(G):
    """A guard's shield hung on the wall (z = 0) over two crossed truncheons: the crown's red, the crown itself
    scratched through by a later hand."""
    d = D()
    B = d.B
    I, C, T = '#i', '#c', '#t'
    els = [B(7.2, 2.0, 0.0, 8.8, 15.0, 0.9, T, r=d.R(45, 'z', 8.0, 8.5, 0.4)),
           B(7.2, 2.0, 0.0, 8.8, 15.0, 0.9, T, r=d.R(-45, 'z', 8.0, 8.5, 0.4))]
    els += [G.face_box([3.6, 7.0, 0.9], [12.4, 15.0, 1.7], I, {'south': (C, [3, 3, 13, 11])}),
            G.face_box([4.6, 4.4, 0.9], [11.4, 7.0, 1.7], I, {'south': (C, [4, 11, 12, 13])}),
            G.face_box([6.0, 2.4, 0.9], [10.0, 4.4, 1.7], I, {'south': (C, [6, 13, 10, 15])}),
            B(3.2, 14.6, 0.9, 12.8, 15.4, 1.9, I),
            B(3.4, 10.0, 1.7, 12.6, 10.6, 1.9, '#k', r=d.R(-22.5, 'z', 8.0, 10.3, 1.8))]     # the scratch
    return G.model({'i': G.NS + 'dgn_iron', 'c': G.NS + 'dgn_crowncloth', 't': d.TAR, 'k': G.NS + 'dgn_socket'}, els,
                   particle=G.NS + 'dgn_iron')


def dgn_crown_banner(G):
    """The old crown's banner on an iron rod (wall at z = 0), two blocks of it: sun-bleached where there was
    never sun, the lower edge torn away in two tails."""
    d = D()
    B = d.B
    I, C = '#i', '#c'
    els = [B(-1.6, 29.6, 0.6, 17.6, 30.8, 1.8, I), B(-1.0, 28.6, 0.0, 0.2, 31.6, 0.8, I),
           B(15.8, 28.6, 0.0, 17.0, 31.6, 0.8, I)]
    els += [G.face_box([1.0, 14.0, 0.9], [15.0, 30.0, 1.3], C, {'south': (C, [0, 0, 16, 16]),
                                                                'north': (C, [0, 0, 16, 16])}),
            G.face_box([1.0, 6.0, 0.9], [15.0, 14.0, 1.3], C, {'south': (C, [0, 2, 16, 5]),
                                                               'north': (C, [0, 2, 16, 5])}),
            G.face_box([1.0, 0.6, 0.9], [5.4, 6.0, 1.3], C, {'south': (C, [0, 10, 5, 16])}),
            G.face_box([9.0, 3.0, 0.9], [15.0, 6.0, 1.3], C, {'south': (C, [10, 12, 16, 15])}),
            G.face_box([11.4, 1.2, 0.9], [13.4, 3.0, 1.3], C, {'south': (C, [12, 14, 14, 16])})]
    return G.model({'i': G.NS + 'dgn_iron', 'c': G.NS + 'dgn_crowncloth'}, els, particle=G.NS + 'dgn_crowncloth')


def dgn_armour_stand(G):
    """A turnkey's harness on its stand: a kettle hat, a breast of black iron over a leather coat, the ring of
    keys still on the belt. Nobody came for it."""
    d = D()
    B = d.B
    T, I, L, K = '#t', '#i', '#l', '#k'
    els = [B(3.0, 0.0, 7.0, 13.0, 1.4, 9.0, T), B(7.0, 0.0, 3.0, 9.0, 1.4, 13.0, T), B(7.2, 1.4, 7.2, 8.8, 24.0, 8.8, T),
           B(2.0, 19.0, 7.3, 14.0, 20.4, 8.7, T)]
    els += [B(3.6, 9.0, 5.6, 12.4, 20.0, 10.4, L), B(4.0, 12.0, 5.0, 12.0, 20.6, 11.0, I),      # coat, breast
            B(2.0, 14.0, 6.0, 4.0, 20.6, 10.0, L), B(12.0, 14.0, 6.0, 14.0, 20.6, 10.0, L),      # the sleeves' stumps
            B(3.4, 10.6, 5.2, 12.6, 12.0, 10.8, T),                                              # the belt
            B(10.6, 7.4, 10.8, 12.2, 10.6, 11.2, K), B(11.0, 5.4, 10.9, 11.6, 7.6, 11.1, K)]
    els += d.oct(B(5.0, 24.0, 5.0, 11.0, 27.4, 11.0, I))
    els += d.oct(B(3.0, 23.4, 3.0, 13.0, 24.2, 13.0, I))
    return G.model({'t': d.TAR, 'i': G.NS + 'dgn_iron', 'l': G.NS + 'dgn_oldleather',
                    'k': 'minecraft:block/raw_gold_block'}, els, particle=G.NS + 'dgn_iron')


# -------------------------------------------------------------------------------------------------- the shrine
def dgn_name_slab(G):
    """The wall of names (z = 0), two blocks of it: every name chiselled out but one. Under it a ledge worn
    hollow, and on the ledge the stubs of candles that somebody still lights."""
    d = D()
    B, tiled = d.B, d.tiled
    N, S, Wx, F = '#n', '#s', '#w', '#f'
    els = []
    for x in (-8.0, 8.0):
        for y in (6.0, 18.0):
            whole = x > 0 and y < 10                                # the one name: at the height of a kneeling eye
            els.append(G.face_box([x, y, 0.0], [x + 16.0, y + 12.0, 1.2], S,
                                  {'south': (N if whole else '#x', [0, 2, 16, 14])}))
    els += tiled([-9.0, 29.8, 0.0], [25.0, 31.4, 2.0], S) + tiled([-9.0, 3.6, 0.0], [25.0, 6.0, 4.6], S)
    flames = []
    for (x, h) in ((-5.0, 3.0), (-1.4, 1.6), (4.0, 3.8), (8.6, 2.2), (12.6, 4.4), (17.0, 1.8), (20.6, 3.2)):
        els.append(B(x - 0.8, 6.0, 1.6, x + 0.8, 6.0 + h, 3.2, Wx))
        els.append(B(x - 0.4, 6.0 + h, 2.0, x + 0.4, 7.4 + h, 2.8, F, shade=False))
        flames.append((x, 6.8 + h, 2.4))
    els += [B(0.6, 6.0, 2.6, 3.0, 6.3, 4.4, Wx), B(14.0, 6.0, 2.8, 16.0, 6.3, 4.4, Wx)]         # wax run flat
    return G.model({'n': G.NS + 'dgn_namewall', 'x': G.NS + 'dgn_namestruck', 's': d.TUFF, 'w': d.WAX,
                    'f': G.NS + 'dgn_flame'}, els, particle=d.TUFF), [(8.0, 10.0, 2.4)]


def dgn_kneeler(G):
    """A kneeling bench: a board for the knees worn pale in two places, a rail for the hands."""
    d = D()
    B, tiled = d.B, d.tiled
    Dk, T = '#d', '#t'
    els = tiled([-4.0, 1.6, 8.0], [20.0, 2.8, 14.0], Dk)
    els += [B(-4.0, 0.0, 8.4, -2.4, 1.6, 13.6, T), B(18.4, 0.0, 8.4, 20.0, 1.6, 13.6, T),
            B(-3.4, 0.0, 3.0, -1.8, 10.0, 4.6, T), B(17.8, 0.0, 3.0, 19.4, 10.0, 4.6, T)]
    els += tiled([-4.4, 10.0, 2.2], [20.4, 11.4, 5.6], Dk)
    els += [B(1.0, 2.8, 9.0, 5.0, 3.0, 13.0, '#p'), B(11.0, 2.8, 9.0, 15.0, 3.0, 13.0, '#p')]
    return G.model({'d': d.DARK, 't': d.TAR, 'p': d.PLANK}, els, particle=d.DARK)


def dgn_candle_wall(G):
    """An iron pricket on the wall (z = 0): a back plate, a short arm, a dish with three stubs of tallow."""
    d = D()
    B = d.B
    I, Wx, F = '#i', '#w', '#f'
    els = [B(6.6, 3.0, 0.0, 9.4, 9.0, 0.7, I), B(7.4, 4.6, 0.7, 8.6, 5.6, 5.0, I)]
    els += d.oct(B(5.0, 5.6, 2.6, 11.0, 6.3, 8.6, I))
    for (x, z, h) in ((8.0, 5.6, 3.6), (6.4, 4.6, 2.0), (9.6, 6.6, 2.6)):
        els.append(B(x - 0.7, 6.3, z - 0.7, x + 0.7, 6.3 + h, z + 0.7, Wx))
        els.append(B(x - 0.4, 6.3 + h, z - 0.4, x + 0.4, 7.6 + h, z + 0.4, F, shade=False))
    return G.model({'i': G.NS + 'dgn_iron', 'w': d.WAX, 'f': G.NS + 'dgn_flame'}, els,
                   particle=G.NS + 'dgn_iron'), [(8.0, 10.0, 5.6)]


# -------------------------------------------------------------------------------------------------- the drains
def dgn_drain_mouth(G):
    """A drain's mouth in the wall (z = 0): a collar of dressed stone, an iron cross in it, and what has run out
    of it for a hundred years hanging down the wall in a green tongue."""
    d = D()
    B = d.B
    S, I, Sl, K = '#s', '#i', '#g', '#k'
    els = d.oct(B(2.0, 5.0, 0.0, 14.0, 17.0, 3.4, S), 'z')
    els += d.oct(B(4.0, 7.0, 3.0, 12.0, 15.0, 3.6, K), 'z')
    els += [B(7.4, 6.0, 3.4, 8.6, 16.0, 4.2, I), B(3.0, 10.4, 3.4, 13.0, 11.6, 4.2, I)]
    els += [B(5.0, 0.0, 0.0, 11.0, 7.0, 1.0, Sl), B(6.0, 4.0, 1.0, 10.0, 7.6, 3.8, Sl), B(6.6, 0.0, 1.0, 9.0, 4.0, 1.8, Sl),
            B(3.0, 0.0, 0.0, 13.6, 0.5, 5.0, Sl)]
    return G.model({'s': d.DEEP, 'i': G.NS + 'dgn_iron', 'g': G.NS + 'dgn_slop', 'k': G.NS + 'dgn_socket'}, els,
                   particle=d.DEEP)
