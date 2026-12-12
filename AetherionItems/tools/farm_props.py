"""The farm family of world props (2026-12-12), for the Farming Isle (AetherionFarming/tools/isle): the isle's own
lamps, the mill's sails, the water wheel, the terrace sluice, a scarecrow, hay, crates, a trough, a bee skep, a
hand cart, a bench, and a field sign per crop. gen_world_props.py builds them with the rest (codes 8481..8503 on
minecraft:turtle_scute) and checks them with the same rules; this file only holds their shapes and textures.

Model space as in gen_world_props.py: 16 px = 1 block, every coordinate inside -16..32, element rotations only by
-45/-22.5/0/22.5/45. A prop faces +z. The sails and the wheel turn about the model's middle (8, 8, 8) on z: the
plugin turns the display, the model stands still.
"""
from gen_hub_props import box, face_box, tiled

OAK = 'minecraft:block/stripped_oak_log'
OAK_PLANK = 'minecraft:block/oak_planks'
SPRUCE = 'minecraft:block/stripped_spruce_log'
PLANK = 'minecraft:block/spruce_planks'
DARK = 'minecraft:block/dark_oak_planks'
IRON = 'minecraft:block/polished_blackstone'
COBBLE = 'minecraft:block/cobblestone'
PUMPKIN = 'minecraft:block/pumpkin_side'
PUMPKIN_TOP = 'minecraft:block/pumpkin_top'
CARROT = 'minecraft:block/orange_terracotta'
BEET = 'minecraft:block/red_terracotta'
LEAF = 'minecraft:block/moss_block'

CODES = {
    'farm_lamp': 8481, 'farm_lamp_hang': 8482, 'farm_lamp_stand': 8483,
    'mill_sails': 8484, 'water_wheel': 8485, 'sluice_gate': 8486, 'sluice_gate_open': 8487,
    'scarecrow': 8488, 'hay_bale': 8489, 'hay_rick': 8490, 'farm_crates': 8491, 'farm_trough': 8492,
    'bee_skep': 8493, 'hand_cart': 8494, 'farm_bench': 8495,
    'field_sign_wheat': 8496, 'field_sign_carrot': 8497, 'field_sign_potato': 8498, 'field_sign_beetroot': 8499,
    'field_sign_cane': 8500, 'field_sign_pumpkin': 8501, 'field_sign_melon': 8502, 'field_sign_wart': 8503,
}
FOOT = {'farm_lamp': -16, 'scarecrow': -16}
SIGN_ICONS = {'wheat': 'minecraft:item/wheat', 'carrot': 'minecraft:item/carrot', 'potato': 'minecraft:item/potato',
              'beetroot': 'minecraft:item/beetroot', 'cane': 'minecraft:item/sugar_cane',
              'pumpkin': 'minecraft:block/pumpkin_side', 'melon': 'minecraft:block/melon_side',
              'wart': 'minecraft:item/nether_wart'}
SEAT_TOP = 8.6


def paint(G):
    """The family's own textures: straw, sail cloth on its lattice, patched cloth, the scarecrow's face, water."""
    def straw(x, y):
        base = (214, 176, 74)
        if (x * 3 + y) % 7 == 0:
            base = (176, 138, 50)
        if (x + y * 5) % 11 == 0:
            base = (238, 208, 112)
        if y % 5 == 4 and x % 3:
            base = G._mix(base, (150, 112, 40), 0.35)
        return base
    G._paint('straw', 8481, 7, straw)

    def sail(x, y):
        if x in (0, 15) or y in (0, 15) or x % 5 == 0 or y % 5 == 0:
            return (112, 82, 52)                     # the lattice: the sail's frame and bars
        return G._mix((236, 226, 200), (206, 192, 160), ((x * 7 + y * 3) % 9) / 9.0)
    G._paint('sail', 8482, 4, sail)

    def cloth(x, y):
        base = (74, 98, 128)
        if 3 <= x <= 7 and 8 <= y <= 12:
            base = (150, 92, 60)                     # a patch
            if x in (3, 7) or y in (8, 12):
                base = (60, 44, 30)
        elif (x + y) % 6 == 0:
            base = (60, 80, 108)
        return base
    G._paint('patch_cloth', 8483, 6, cloth)

    def face(x, y):
        base = (196, 164, 110) if (x + y) % 2 else (186, 152, 98)
        if (x in (4, 5, 10, 11) and y in (5, 6)) or (y == 6 and x in (3, 12)):
            return (40, 30, 24)                      # button eyes, a stitch beside each
        if y == 10 and 4 <= x <= 11 or (y == 9 and x in (3, 12)):
            return (58, 40, 30)                      # the stitched mouth
        if y in (9, 11) and x in (5, 7, 9):
            return (58, 40, 30)
        if y == 8 and x in (7, 8):
            return (206, 110, 40)                    # a carrot stub of a nose
        return base
    G._paint('scarecrow_face', 8484, 4, face)
    G._paint('trough_water', 8485, 4, lambda x, y: (70, 122, 176) if (x + y * 2) % 7 else (112, 160, 204))


def _octo(e, origin, axis='y'):
    """The element and a copy turned by 45 degrees: a square becomes an octagon."""
    c = dict(e, faces={k: dict(v) for k, v in e['faces'].items()})
    c['rotation'] = {'angle': 45, 'axis': axis, 'origin': list(origin)}
    return [e, c]


def horn_lantern(G, cx, cz, top, hang):
    """The farm's lantern: the network's lantern shape, framed in dark wood instead of black iron, a little smaller."""
    return G.lantern(cx, cz, top, k=0.85, hang=hang)


def farm_lamp(G):
    """The road lamp of the Farming Isle: an oak post on a fieldstone foot, bound with rope, a crooked arm like a
    shepherd's staff, the lantern hanging from its tip. Same size and reach as the other lamps (foot at y = -16)."""
    P, S, I, R = '#p', '#s', '#i', '#r'
    els = [box([4.4, -16.0, 4.4], [11.6, -12.6, 11.6], S), box([5.2, -12.6, 5.2], [10.8, -11.2, 10.8], S)]
    els += tiled([6.4, -11.2, 6.4], [9.6, 26.0, 9.6], P)
    els += [
        box([6.0, 2.0, 6.0], [10.0, 3.6, 10.0], R),
        box([6.6, 24.6, 7.0], [14.0, 26.6, 9.0], P, rot={'angle': 22.5, 'axis': 'z', 'origin': [8.0, 25.6, 8.0]}),
        box([13.0, 27.2, 7.1], [22.6, 29.0, 8.9], P),
        box([21.0, 25.6, 7.2], [22.6, 27.2, 8.8], P),
        box([9.4, 19.0, 7.5], [17.0, 20.2, 8.5], P, rot={'angle': 45, 'axis': 'z', 'origin': [13.0, 19.6, 8.0]}),
        box([19.4, 25.0, 7.6], [20.2, 27.2, 8.4], I),
    ]
    lan, centre = horn_lantern(G, 19.8, 8.0, 25.0, True)
    return G.model({'p': OAK, 's': COBBLE, 'i': DARK, 'r': G.ROPE, 'g': G.GLASS}, els + lan, particle=OAK), [centre]


def farm_lamp_hang(G):
    """The farm's lantern on a hook: it hangs in its cell from a beam, an eave or a gate's lintel."""
    els = [box([7.6, 13.6, 7.6], [8.4, 16.0, 8.4], '#i')]
    lan, centre = horn_lantern(G, 8.0, 8.0, 13.6, True)
    return G.model({'i': DARK, 'g': G.GLASS}, els + lan, particle=DARK), [centre]


def farm_lamp_stand(G):
    """The farm's lantern set down on a post, a wall head or a sill."""
    lan, centre = horn_lantern(G, 8.0, 8.0, 0.0, False)
    return G.model({'i': DARK, 'g': G.GLASS}, lan, particle=DARK), [centre]


def mill_sails(G):
    """The mill's four sails as one wheel in the x-y plane, the hub in the model's middle, the windshaft running
    back (-z) into the cap. Each sail: a whip and a cloth on its lattice, set like a pinwheel. Three blocks across
    at scale 1; the mill hangs it at scale 6.5 (about nineteen blocks)."""
    W, C, I = '#w', '#c', '#i'
    z0, z1 = 7.5, 8.5
    els = [
        box([5.6, 5.6, 6.4], [10.4, 10.4, 9.6], W), box([6.8, 6.8, 9.6], [9.2, 9.2, 10.6], I),
        box([7.0, 7.0, -2.0], [9.0, 9.0, 6.4], W),
        box([7.2, 10.4, z0], [8.8, 32.0, z1], W), box([7.2, -16.0, z0], [8.8, 5.6, z1], W),
        box([10.4, 7.2, z0], [32.0, 8.8, z1], W), box([-16.0, 7.2, z0], [5.6, 8.8, z1], W),
    ]
    for (frm, to) in (([8.8, 13.0, 7.7], [15.6, 32.0, 8.3]), ([0.4, -16.0, 7.7], [7.2, 3.0, 8.3]),
                      ([13.0, 0.4, 7.7], [32.0, 7.2, 8.3]), ([-16.0, 8.8, 7.7], [3.0, 15.6, 8.3])):
        e = box(frm, to, C, uv=[0, 0, 16, 16])
        tall = to[1] - frm[1] > to[0] - frm[0]
        for f in ('north', 'south'):
            e['faces'][f]['uv'] = [0, 0, 6, 16] if tall else [0, 0, 16, 6]
        els.append(e)
    return G.model({'w': SPRUCE, 'c': G.NS + 'sail', 'i': IRON}, els, particle=SPRUCE)


def water_wheel(G):
    """An undershot wheel in the x-y plane: two rims of eight boards, eight spokes, eight paddles between the rims,
    an iron-bound nave. About 2.9 blocks across at scale 1; the Oven House hangs it at scale 3."""
    W, D, I = '#w', '#d', '#i'
    mid = [8.0, 8.0, 8.0]
    els = []
    for (za, zb) in ((2.6, 4.2), (11.8, 13.4)):
        for (frm, to) in (([-1.2, 28.4, za], [17.2, 30.4, zb]), ([-1.2, -14.4, za], [17.2, -12.4, zb]),
                          ([28.4, -1.2, za], [30.4, 17.2, zb]), ([-14.4, -1.2, za], [-12.4, 17.2, zb])):
            els += _octo(box(frm, to, D), mid, 'z')
        els += _octo(box([7.0, -12.4, za + 0.2], [9.0, 28.4, zb - 0.2], W), mid, 'z')
        els += _octo(box([-12.4, 7.0, za + 0.2], [28.4, 9.0, zb - 0.2], W), mid, 'z')
    for (frm, to) in (([5.6, 26.0, 2.2], [10.4, 31.4, 13.8]), ([5.6, -15.4, 2.2], [10.4, -10.0, 13.8]),
                      ([26.0, 5.6, 2.2], [31.4, 10.4, 13.8]), ([-15.4, 5.6, 2.2], [-10.0, 10.4, 13.8])):
        e = box(frm, to, W)
        thin = dict(e)
        if to[1] - frm[1] > 5.0 and to[0] - frm[0] < 5.0:          # paddles stand across the rim: thin them
            thin = box([7.4, frm[1], frm[2]], [8.6, to[1], to[2]], W)
        else:
            thin = box([frm[0], 7.4, frm[2]], [to[0], 8.6, to[2]], W)
        els += _octo(thin, mid, 'z')
    els += _octo(box([5.4, 5.4, 1.6], [10.6, 10.6, 14.4], D), mid, 'z')
    els.append(box([6.8, 6.8, -4.0], [9.2, 9.2, 20.0], I))
    return G.model({'w': SPRUCE, 'd': DARK, 'i': IRON}, els, particle=DARK)


def sluice_gate(G, opened=False):
    """A terrace's sluice: two oak posts and a head beam across the stream, the gate board between them on an iron
    spindle with a hand wheel on top. Closed, the board stands in the water; open, it hangs under the beam. Two
    blocks wide at scale 1 (posts at x -8 and 24); the isle sets it at scale 2 over the stream's three blocks."""
    P, B, I, S = '#p', '#b', '#i', '#s'
    lift = 10.0 if opened else 0.0
    els = []
    for x in (-9.0, 21.6):
        els.append(box([x - 0.6, 0.0, 5.4], [x + 4.0, 2.4, 10.6], S))
        els += tiled([x, 2.4, 6.2], [x + 3.4, 27.0, 9.8], P)
        els.append(box([x + 3.4, 2.4, 7.2], [x + 4.2, 25.0, 8.8], I))
    els += tiled([-10.6, 27.0, 5.8], [26.6, 30.0, 10.2], P)
    els += tiled([-5.4, 1.0 + lift, 7.3], [21.4, 15.0 + lift, 8.7], B)
    els += [
        box([-5.4, 4.0 + lift, 7.0], [21.4, 5.0 + lift, 9.0], I), box([-5.4, 11.0 + lift, 7.0], [21.4, 12.0 + lift, 9.0], I),
        box([7.3, 15.0 + lift, 7.3], [8.7, 31.4, 8.7], I),
        box([3.6, 31.0, 7.4], [12.4, 32.0, 8.6], I), box([7.4, 31.0, 3.6], [8.6, 32.0, 12.4], I),
        box([6.6, 30.0, 6.6], [9.4, 31.0, 9.4], I),
    ]
    return G.model({'p': OAK, 'b': PLANK, 'i': IRON, 's': COBBLE}, els, particle=OAK)


def scarecrow(G):
    """A scarecrow on a pole: a burlap head with button eyes under a straw hat, a patched coat on a cross bar,
    straw at the cuffs and the hem. Three blocks tall (foot at y = -16)."""
    W, C, F, S, U = '#w', '#c', '#f', '#s', '#u'
    els = tiled([7.2, -16.0, 7.2], [8.8, 14.0, 8.8], W)
    els += tiled([-6.0, 9.6, 7.3], [22.0, 11.0, 8.7], W)
    els += [
        box([3.4, -3.0, 5.4], [12.6, 12.4, 10.6], C),                    # the coat
        box([-4.0, 8.4, 6.2], [3.4, 12.2, 9.8], C), box([12.6, 8.4, 6.2], [20.0, 12.2, 9.8], C),
        box([-7.4, 8.8, 6.8], [-4.0, 11.8, 9.2], S), box([20.0, 8.8, 6.8], [23.4, 11.8, 9.2], S),
        box([4.0, -5.6, 6.0], [12.0, -3.0, 10.0], S),
        box([6.8, 12.4, 6.8], [9.2, 13.6, 9.2], S),
        face_box([4.2, 13.6, 4.4], [11.8, 21.2, 11.6], U, {'south': (F, [0, 0, 16, 16])}),
        box([0.8, 21.2, 1.0], [15.2, 22.2, 15.0], S), box([4.0, 22.2, 4.2], [12.0, 26.0, 11.8], S),
        box([3.8, 22.2, 4.0], [12.2, 23.2, 12.0], C),
        box([9.6, 26.0, 7.0], [10.6, 29.0, 8.0], S, rot={'angle': 22.5, 'axis': 'z', 'origin': [10.0, 26.0, 7.5]}),
    ]
    tex = {'w': SPRUCE, 'c': G.NS + 'patch_cloth', 'f': G.NS + 'scarecrow_face', 's': G.NS + 'straw',
           'u': G.NS + 'burlap'}
    return G.model(tex, els, particle=G.NS + 'straw')


def hay_bale(G):
    """A bound bale lying on the stubble, two cords round it, loose straw at one end."""
    S, R = '#s', '#r'
    els = [box([0.4, 0.0, 2.6], [15.6, 10.4, 13.4], S), box([1.2, 10.4, 3.4], [14.8, 11.4, 12.6], S),
           box([3.6, -0.1, 2.4], [4.6, 11.5, 13.6], R), box([11.4, -0.1, 2.4], [12.4, 11.5, 13.6], R),
           box([15.6, 0.0, 4.0], [17.6, 3.0, 12.0], S)]
    return G.model({'s': G.NS + 'straw', 'r': G.ROPE}, els, particle=G.NS + 'straw')


def hay_rick(G):
    """A rick of hay round its pole: four rounds, each narrower, combed down, the pole's tip out of the top. Three
    blocks across at scale 1."""
    S, W = '#s', '#w'
    els = []
    for (r, y0, y1) in ((20.0, 0.0, 9.0), (17.0, 9.0, 17.0), (12.5, 17.0, 24.0), (7.0, 24.0, 29.0)):
        e = box([8.0 - r, y0, 8.0 - r], [8.0 + r, y1, 8.0 + r], S, uv=[0, 0, 16, 16])
        els += _octo(e, [8.0, y0, 8.0]) if r <= 16.9 else [e]
    els.append(box([7.2, 29.0, 7.2], [8.8, 32.0, 8.8], W))
    return G.model({'s': G.NS + 'straw', 'w': SPRUCE}, els, particle=G.NS + 'straw')


def farm_crates(G):
    """Two harvest crates: one of carrots, one with a pumpkin and beets."""
    P, D = '#p', '#d'
    els = []
    for (x0, z0, w, h) in ((0.4, 1.0, 8.6, 7.0), (8.2, 6.4, 7.6, 6.0)):
        els += [box([x0, 0.0, z0], [x0 + w, 1.0, z0 + w], P),
                box([x0, 1.0, z0], [x0 + w, h, z0 + 0.9], P), box([x0, 1.0, z0 + w - 0.9], [x0 + w, h, z0 + w], P),
                box([x0, 1.0, z0 + 0.9], [x0 + 0.9, h, z0 + w - 0.9], P),
                box([x0 + w - 0.9, 1.0, z0 + 0.9], [x0 + w, h, z0 + w - 0.9], P),
                box([x0 - 0.2, h - 2.2, z0 - 0.2], [x0 + w + 0.2, h - 1.2, z0 + w + 0.2], D)]
    for i, (x, z) in enumerate(((1.8, 2.4), (4.0, 3.0), (6.2, 2.2), (2.6, 5.4), (5.2, 6.0), (3.4, 7.6), (6.6, 7.4))):
        els.append(box([x, 5.0, z], [x + 1.4, 8.2 + (i % 3) * 0.5, z + 1.4], '#c'))
        els.append(box([x + 0.3, 8.2 + (i % 3) * 0.5, z + 0.3], [x + 1.1, 9.6 + (i % 3) * 0.5, z + 1.1], '#l'))
    els += [face_box([9.4, 4.4, 7.6], [14.6, 9.4, 12.8], '#k', {'up': ('#t', None)}),
            box([11.6, 9.4, 9.8], [12.4, 10.6, 10.6], '#l'),
            box([9.6, 4.6, 12.6], [11.6, 6.8, 13.6], '#b'), box([12.2, 4.6, 12.8], [14.0, 6.4, 13.8], '#b')]
    tex = {'p': OAK_PLANK, 'd': DARK, 'c': CARROT, 'l': LEAF, 'k': PUMPKIN, 't': PUMPKIN_TOP, 'b': BEET}
    return G.model(tex, els, particle=OAK_PLANK)


def farm_trough(G):
    """A watering trough hewn from boards on two trestles, full; two blocks long (x -7..23)."""
    P, W = '#p', '#w'
    els = tiled([-7.0, 3.0, 4.4], [23.0, 4.2, 11.6], P)
    els += tiled([-7.0, 4.2, 4.0], [23.0, 9.4, 5.2], P) + tiled([-7.0, 4.2, 10.8], [23.0, 9.4, 12.0], P)
    els += [box([-7.6, 3.6, 4.0], [-6.4, 9.4, 12.0], P), box([22.4, 3.6, 4.0], [23.6, 9.4, 12.0], P)]
    els += tiled([-6.4, 7.4, 5.2], [22.4, 7.9, 10.8], '#a')
    for x in (-4.0, 18.0):
        els += [box([x, 0.0, 3.4], [x + 2.0, 3.0, 5.0], W), box([x, 0.0, 11.0], [x + 2.0, 3.0, 12.6], W),
                box([x + 0.2, 1.0, 5.0], [x + 1.8, 2.2, 11.0], W)]
    return G.model({'p': PLANK, 'w': SPRUCE, 'a': G.NS + 'trough_water'}, els, particle=PLANK)


def bee_skep(G):
    """A straw skep on a three-board stand under a little roof board: the beekeeper's hive, not a vanilla box."""
    S, P, W = '#s', '#p', '#w'
    els = [box([2.4, 4.6, 2.4], [13.6, 5.8, 13.6], P)]
    for (x, z) in ((3.0, 3.0), (11.4, 3.0), (3.0, 11.4), (11.4, 11.4)):
        els.append(box([x, 0.0, z], [x + 1.6, 4.6, z + 1.6], W))
    for (r, y0, y1) in ((4.6, 5.8, 8.6), (4.2, 8.6, 11.2), (3.3, 11.2, 13.4), (2.0, 13.4, 14.8)):
        els += _octo(box([8.0 - r, y0, 8.0 - r], [8.0 + r, y1, 8.0 + r], S, uv=[0, 0, 16, 16]), [8.0, y0, 8.0])
    els.append(box([7.0, 5.8, 12.4], [9.0, 7.2, 12.8], '#i'))
    els.append(box([7.4, 14.8, 7.4], [8.6, 15.6, 8.6], S))
    return G.model({'s': G.NS + 'straw', 'p': PLANK, 'w': SPRUCE, 'i': IRON}, els, particle=G.NS + 'straw')


def hand_cart(G):
    """A two-wheeled hand cart with a load of hay, its shafts and cross bar in front (+z) on a prop leg."""
    P, W, I, S = '#p', '#w', '#i', '#s'
    els = tiled([1.0, 6.0, -5.0], [15.0, 7.2, 15.0], P)
    els += tiled([1.0, 7.2, -5.0], [2.0, 11.6, 15.0], P) + tiled([14.0, 7.2, -5.0], [15.0, 11.6, 15.0], P)
    els += [box([2.0, 7.2, -5.0], [14.0, 11.6, -4.0], P),
            box([2.4, 7.2, -3.6], [13.6, 13.4, 13.6], S), box([3.6, 13.4, -2.0], [12.4, 15.6, 11.6], S),
            box([7.2, 4.6, -6.0], [8.8, 6.0, -5.0], W)]
    for x in (-0.8, 15.2):
        els += _octo(box([x, 0.0, 0.6], [x + 1.6, 9.6, 10.2], W), [x + 0.8, 4.8, 5.4], 'x')
        els.append(box([x - 0.2, 3.8, 4.4], [x + 1.8, 5.8, 6.4], I))
    els.append(box([0.8, 4.2, 4.8], [15.2, 5.4, 6.0], I))
    for x in (2.0, 12.8):
        els += tiled([x, 5.0, 15.0], [x + 1.2, 6.2, 29.0], W)
    els += [box([2.0, 5.0, 27.6], [14.0, 6.2, 28.8], W), box([7.2, 0.0, 22.0], [8.8, 5.0, 23.4], W)]
    return G.model({'p': PLANK, 'w': SPRUCE, 'i': IRON, 's': G.NS + 'straw'}, els, particle=PLANK)


def farm_bench(G):
    """The farm's bench: two oak boards on turned legs, a slatted back, a basket of apples left on one end. Two
    blocks wide (x -7..23); two sit on it (same seats as the miners' bench)."""
    P, W = '#p', '#w'
    els = []
    for x in (-4.6, 19.0):
        els += [box([x, 0.0, 4.0], [x + 1.6, 7.2, 5.6], W), box([x, 0.0, 10.6], [x + 1.6, 7.2, 12.2], W),
                box([x + 0.2, 3.0, 5.6], [x + 1.4, 4.0, 10.6], W),
                box([x, 7.2, 1.8], [x + 1.6, 17.6, 3.2], W)]
    els += tiled([-7.0, 7.2, 3.6], [23.0, SEAT_TOP, 8.0], P) + tiled([-7.0, 7.2, 8.3], [23.0, SEAT_TOP, 12.8], P)
    els += tiled([-6.4, 11.0, 2.2], [22.4, 13.0, 3.0], P) + tiled([-6.4, 14.6, 2.2], [22.4, 16.8, 3.0], P)
    els += _octo(box([16.2, SEAT_TOP, 5.6], [21.0, SEAT_TOP + 2.6, 10.4], '#s', uv=[0, 0, 16, 16]),
                 [18.6, SEAT_TOP, 8.0])
    for (x, z) in ((17.2, 6.8), (19.0, 7.6), (18.0, 9.0)):
        els.append(box([x, SEAT_TOP + 2.2, z], [x + 1.4, SEAT_TOP + 3.6, z + 1.4], '#a'))
    return G.model({'p': OAK_PLANK, 'w': OAK, 's': G.NS + 'straw', 'a': BEET}, els, particle=OAK_PLANK)


def field_sign(G):
    """A field's sign: an oak stake with a board that shows the crop's picture on both faces (the base model; one
    child per crop swaps the picture)."""
    els = [box([7.2, 0.0, 7.2], [8.8, 13.0, 8.8], '#w'),
           face_box([1.6, 11.0, 6.9], [14.4, 21.0, 7.9], '#p'),
           box([1.0, 20.6, 6.6], [15.0, 21.8, 8.2], '#w')]
    for z, mirror in ((8.2, False), (6.6, True)):
        els.append(G._sprite(4.0, 12.0, 12.0, 20.0, z, '#icon', mirror=mirror))
    return G.model({'w': OAK, 'p': OAK_PLANK, 'icon': SIGN_ICONS['wheat']}, els, particle=OAK_PLANK)


def build(G):
    """(built models, their light centres, base models). Called by gen_world_props.main()."""
    paint(G)
    built, lights = {}, {}
    for name, fn in (('farm_lamp', farm_lamp), ('farm_lamp_hang', farm_lamp_hang), ('farm_lamp_stand', farm_lamp_stand)):
        m, centres = fn(G)
        built[name] = m
        lights[name] = [[round(v, 2) for v in c] for c in centres]
    built.update({
        'mill_sails': mill_sails(G), 'water_wheel': water_wheel(G), 'sluice_gate': sluice_gate(G),
        'sluice_gate_open': sluice_gate(G, True), 'scarecrow': scarecrow(G), 'hay_bale': hay_bale(G),
        'hay_rick': hay_rick(G), 'farm_crates': farm_crates(G), 'farm_trough': farm_trough(G),
        'bee_skep': bee_skep(G), 'hand_cart': hand_cart(G), 'farm_bench': farm_bench(G),
    })
    base = field_sign(G)
    for crop, icon in SIGN_ICONS.items():
        built['field_sign_' + crop] = G.child(base['elements'], G.NS + 'field_sign', {'icon': icon})
    return built, lights, {'field_sign': base}
