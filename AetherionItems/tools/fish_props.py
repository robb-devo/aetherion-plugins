"""The fishing family of world props (2026-12-12), for the cast minigame and the Fishing Isle
(AetherionFishing/tools/isle): the little fish under the float, and the isle's own harbour pieces.
gen_world_props.py builds them with the rest (codes from 8504 on minecraft:turtle_scute) and checks them with the
same rules; this file only holds their shapes and textures.

Model space as in gen_world_props.py: 16 px = 1 block, every coordinate inside -16..32, element rotations only by
-45/-22.5/0/22.5/45. A prop faces +z. The lure fish swim about their middle (8, 8, 8), nose to +z: the plugin
(Fishing `LureLook`) turns and sizes the display.
"""
import farm_props as FP
from gen_hub_props import box, face_box, tiled

# the fish under the float: name -> (back, belly, mark colour or None, how the mark is drawn)
LURES = {
    'dace': ((66, 108, 150), (208, 224, 234), (240, 246, 250), 'line'),
    'perch': ((62, 96, 48), (228, 208, 122), (34, 52, 30), 'bars'),
    'bream': ((52, 84, 150), (240, 168, 78), (30, 44, 96), 'gill'),
    'heavy': ((26, 34, 58), (96, 112, 144), (150, 170, 204), 'line'),
    'gold': ((186, 116, 22), (255, 228, 122), (255, 250, 200), 'scales'),
    'pale': ((196, 204, 214), (247, 249, 251), (150, 190, 226), 'spots'),
    'silver': ((146, 156, 170), (240, 244, 248), (255, 255, 255), 'line'),
    # the Eldermaw (Skywater's lake event): the same fish shape, shown many times its size, ancient and dark
    'maw': ((28, 22, 44), (92, 74, 118), (196, 132, 255), 'spots'),
}
CODES = {
    'lure_dace': 8504, 'lure_perch': 8505, 'lure_bream': 8506, 'lure_heavy': 8507, 'lure_gold': 8508,
    'lure_pale': 8509, 'lure_silver': 8510,
    'harbour_lamp': 8511, 'harbour_lamp_hang': 8512, 'harbour_lamp_stand': 8513, 'pier_gate': 8514,
    'pier_gate_open': 8515, 'buoy': 8516, 'net_rack': 8517, 'eel_trap': 8518, 'smoke_rack': 8519,
    'trophy_board': 8520, 'harbour_bench': 8521, 'bait_barrel': 8522, 'harbour_bell': 8523, 'lighthouse_lamp': 8524,
    'lure_maw': 8525,
    # 2026-12-19 (Robb: "die Tore ... smoother"): the gate in parts, so its leaves swing (FishGates)
    'pier_gate_frame': 8526, 'pier_gate_leaf': 8527,
}
FOOT = {'harbour_lamp': -16}


def paint(G):
    """The family's own textures. A fish's skin runs from the dark back (top rows) to the pale belly."""
    for i, (name, (back, belly, mark, kind)) in enumerate(LURES.items()):
        def skin(x, y, back=back, belly=belly, mark=mark, kind=kind):
            t = min(1.0, max(0.0, (y - 3) / 9.0))
            base = G._mix(back, belly, t * t * (3 - 2 * t))
            if (x + (y // 2) * 2) % 4 == 0 and 3 < y < 12:
                base = G._mix(base, back, 0.22)                      # the scales' shadow
            if kind == 'line' and y == 7:
                base = G._mix(base, mark, 0.7)                       # the lateral line
            elif kind == 'bars' and x % 4 == 1 and y < 10:
                base = G._mix(base, mark, 0.75)
            elif kind == 'gill' and 11 <= x <= 12 and 5 <= y <= 9:
                base = G._mix(base, mark, 0.8)
            elif kind == 'scales' and (x + y) % 3 == 0:
                base = G._mix(base, mark, 0.45)
            elif kind == 'spots' and (x * 5 + y * 3) % 11 == 0:
                base = G._mix(base, mark, 0.6)
            return base
        G._paint('lure_' + name, 8504 + i, 3, skin)
    G._paint('lure_eye', 8511, 0, lambda x, y: (250, 244, 220) if (x in (0, 15) or y in (0, 15)) else (18, 16, 20))


def lure_fish(G):
    """A small fish, nose to +z, about three quarters of a block long: a deep body that narrows to head and tail
    stem, a forked tail, a back fin, two side fins, a bright-rimmed eye on each side."""
    B, E = '#b', '#e'
    fin = [0, 0, 16, 5]                    # fins take the dark back rows of the skin
    els = [
        box([6.6, 5.4, 3.0], [9.4, 10.6, 10.0], B),
        box([7.0, 5.9, 10.0], [9.0, 10.1, 12.6], B),
        box([7.4, 6.6, 12.6], [8.6, 9.4, 13.6], B),
        box([7.2, 6.4, 0.6], [8.8, 9.6, 3.0], B),
        box([7.7, 7.4, -2.6], [8.3, 11.4, 1.0], B, uv=fin, rot={'angle': 22.5, 'axis': 'x', 'origin': [8.0, 8.0, 1.0]}),
        box([7.7, 4.6, -2.6], [8.3, 8.6, 1.0], B, uv=fin, rot={'angle': -22.5, 'axis': 'x', 'origin': [8.0, 8.0, 1.0]}),
        box([7.7, 10.6, 4.4], [8.3, 12.2, 9.0], B, uv=fin),
        box([7.7, 4.4, 5.4], [8.3, 5.4, 8.0], B, uv=fin),
        box([5.4, 6.4, 7.2], [6.6, 7.0, 9.6], B, uv=fin, rot={'angle': 22.5, 'axis': 'y', 'origin': [6.6, 6.7, 9.6]}),
        box([9.4, 6.4, 7.2], [10.6, 7.0, 9.6], B, uv=fin, rot={'angle': -22.5, 'axis': 'y', 'origin': [9.4, 6.7, 9.6]}),
        box([6.9, 8.3, 10.8], [9.1, 9.5, 12.0], E, uv=[0, 0, 16, 16]),
    ]
    return G.model({'b': G.NS + 'lure_dace', 'e': G.NS + 'lure_eye'}, els, particle=G.NS + 'lure_dace')


# ------------------------------------------------------------------------------------------ the isle's harbour
SPRUCE = 'minecraft:block/stripped_spruce_log'
PLANK = 'minecraft:block/spruce_planks'
DARK = 'minecraft:block/dark_oak_planks'
TAR = 'minecraft:block/stripped_dark_oak_log'
IRON = 'minecraft:block/polished_blackstone'
STONE = 'minecraft:block/stone_bricks'
SEAT_TOP = 8.6                                   # as the other benches: Core's WorldSeats sits you at this height


def paint_harbour(G):
    """Net mesh (see-through), the buoy's red and white, a smoked fish hung by its tail."""
    G._paint('fish_net', 8512, 5, lambda x, y: (198, 186, 150) if ((x + y) % 4 == 0 or (x - y) % 4 == 0) else None)

    def stripe(x, y):
        base = (232, 232, 224) if y < 6 else (196, 50, 42)
        return G._mix(base, (120, 70, 50), 0.4) if (x * 5 + y * 3) % 13 == 0 else base
    G._paint('buoy', 8513, 5, stripe)

    def smoked(x, y):
        yy = 15 - y                                                  # the tail is up, on the hook
        body = ((x - 7.5) / 3.2) ** 2 + ((yy - 6.0) / 6.0) ** 2 < 1.0
        tail = yy >= 11 and abs(x - 7.5) < (yy - 10) * 0.9
        if not (body or tail):
            return None
        base = (178, 112, 46) if (x + yy) % 3 else (146, 86, 34)
        return G._mix(base, (226, 170, 88), 0.5) if x in (6, 7) and body else base
    G._paint('smoked_fish', 8514, 4, smoked)


def harbour_lamp(G):
    """The quay lamp: a spruce post in a stone foot, iron bands, two turns of mooring rope, a straight iron arm on
    a brace, a brass ship's lantern under its tip. Same size and reach as the other lamps (foot at y = -16)."""
    P, S, A, R = '#p', '#s', '#a', '#r'
    els = [box([4.0, -16.0, 4.0], [12.0, -13.0, 12.0], S), box([5.0, -13.0, 5.0], [11.0, -11.4, 11.0], S)]
    els += tiled([6.5, -11.4, 6.5], [9.5, 27.0, 9.5], P)
    els += [
        box([6.1, -4.0, 6.1], [9.9, -2.6, 9.9], A), box([6.1, 20.0, 6.1], [9.9, 21.4, 9.9], A),
        box([6.0, 27.0, 6.0], [10.0, 28.4, 10.0], A),
        box([9.5, 25.4, 7.2], [22.4, 27.0, 8.8], A),
        box([9.4, 19.4, 7.5], [17.4, 20.6, 8.5], A, rot={'angle': 45, 'axis': 'z', 'origin': [13.0, 20.0, 8.0]}),
        box([19.4, 24.2, 7.6], [20.2, 25.4, 8.4], A),
        box([6.0, 4.0, 6.0], [10.0, 5.4, 10.0], R), box([6.0, 6.0, 6.0], [10.0, 7.4, 10.0], R),
    ]
    lan, centre = FP.horn_lantern(G, 19.8, 8.0, 24.2, True)
    return G.model({'p': SPRUCE, 's': STONE, 'a': IRON, 'r': G.ROPE, 'i': G.NS + 'brass', 'g': G.GLASS}, els + lan,
                   particle=SPRUCE), [centre]


def harbour_lamp_hang(G):
    """The brass ship's lantern on a hook: under an eave, a beam, a gate's lintel."""
    els = [box([7.6, 13.6, 7.6], [8.4, 16.0, 8.4], '#i')]
    lan, centre = FP.horn_lantern(G, 8.0, 8.0, 13.6, True)
    return G.model({'i': G.NS + 'brass', 'g': G.GLASS}, els + lan, particle=IRON), [centre]


def harbour_lamp_stand(G):
    """The ship's lantern set down on a deck, a pile head or a rock."""
    lan, centre = FP.horn_lantern(G, 8.0, 8.0, 0.0, False)
    return G.model({'i': G.NS + 'brass', 'g': G.GLASS}, lan, particle=IRON), [centre]


def pier_gate(G, opened=False):
    """The gate of a water: two piles and a tarred lintel, three blocks wide, a fish sign hanging in the middle.
    Closed: two rails across and a brass lock. Open: the rails stand parked against the piles."""
    P, D, R, B = '#p', '#d', '#r', '#b'
    els = []
    for x in (-15.6, 27.6):
        els += tiled([x, 0.0, 6.0], [x + 4.0, 28.0, 10.0], P)
        els += [box([x - 0.4, 0.0, 5.6], [x + 4.4, 2.0, 10.4], D), box([x - 0.4, 21.0, 5.6], [x + 4.4, 22.6, 10.4], R)]
    els += tiled([-16.0, 28.0, 5.4], [32.0, 32.0, 10.6], D)
    els += [box([3.0, 18.4, 7.4], [13.0, 26.4, 8.6], '#s'),
            box([5.0, 19.4, 8.6], [11.0, 25.4, 8.8], '#f', uv=[0, 0, 16, 16]),
            box([5.0, 19.4, 7.2], [11.0, 25.4, 7.4], '#f', uv=[16, 0, 0, 16]),
            box([4.0, 26.4, 7.7], [4.6, 28.0, 8.3], B), box([11.4, 26.4, 7.7], [12.0, 28.0, 8.3], B)]
    if opened:
        els += [box([-11.6, 1.0, 6.8], [-10.0, 20.0, 9.2], P), box([26.0, 1.0, 6.8], [27.6, 20.0, 9.2], P)]
    else:
        els += tiled([-12.0, 6.0, 7.0], [28.0, 8.4, 9.0], P) + tiled([-12.0, 13.0, 7.0], [28.0, 15.4, 9.0], P)
        els += [box([6.2, 7.6, 6.4], [9.8, 13.8, 9.6], B), box([7.4, 9.4, 6.2], [8.6, 11.4, 9.8], '#a')]
    return G.model({'p': SPRUCE, 'd': TAR, 'r': G.ROPE, 'b': G.NS + 'brass', 's': PLANK, 'a': IRON,
                    'f': 'minecraft:item/cod'}, els, particle=SPRUCE)


def pier_gate_frame(G):
    """The gate without its rails: the two piles, the lintel and the fish sign (FishGates swings the leaves)."""
    P, D, R, B = '#p', '#d', '#r', '#b'
    els = []
    for x in (-15.6, 27.6):
        els += tiled([x, 0.0, 6.0], [x + 4.0, 28.0, 10.0], P)
        els += [box([x - 0.4, 0.0, 5.6], [x + 4.4, 2.0, 10.4], D), box([x - 0.4, 21.0, 5.6], [x + 4.4, 22.6, 10.4], R)]
    els += tiled([-16.0, 28.0, 5.4], [32.0, 32.0, 10.6], D)
    els += [box([3.0, 18.4, 7.4], [13.0, 26.4, 8.6], '#s'),
            box([5.0, 19.4, 8.6], [11.0, 25.4, 8.8], '#f', uv=[0, 0, 16, 16]),
            box([5.0, 19.4, 7.2], [11.0, 25.4, 7.4], '#f', uv=[16, 0, 0, 16]),
            box([4.0, 26.4, 7.7], [4.6, 28.0, 8.3], B), box([11.4, 26.4, 7.7], [12.0, 28.0, 8.3], B)]
    return G.model({'p': SPRUCE, 'd': TAR, 'r': G.ROPE, 'b': G.NS + 'brass', 's': PLANK,
                    'f': 'minecraft:item/cod'}, els, particle=SPRUCE)


def pier_gate_leaf(G):
    """One leaf of the gate: its two rails and a brass hasp at the free end. The hinge is the model's middle
    (8, y, 8): the leaf reaches from it 20 px along +x, so a display turned about its own middle swings it."""
    els = tiled([8.0, 6.0, 7.0], [28.0, 8.4, 9.0], '#p') + tiled([8.0, 13.0, 7.0], [28.0, 15.4, 9.0], '#p')
    els += [box([8.0, 6.0, 6.8], [9.6, 15.4, 9.2], '#p'), box([26.0, 7.6, 6.4], [28.0, 13.8, 9.6], '#b')]
    return G.model({'p': SPRUCE, 'b': G.NS + 'brass'}, els, particle=SPRUCE)


def buoy(G):
    """A channel buoy: a red tub, a white shoulder, a staff with a brass top. It floats a third under water."""
    els = FP._octo(box([3.0, 0.0, 3.0], [13.0, 7.0, 13.0], '#b', uv=[0, 6, 16, 16]), [8.0, 0.0, 8.0])
    els += FP._octo(box([4.6, 7.0, 4.6], [11.4, 10.6, 11.4], '#b', uv=[0, 0, 16, 6]), [8.0, 7.0, 8.0])
    els += [box([5.6, 10.6, 5.6], [10.4, 11.6, 10.4], '#r'), box([7.3, 11.6, 7.3], [8.7, 20.0, 8.7], '#a'),
            box([6.4, 20.0, 6.4], [9.6, 22.6, 9.6], '#m')]
    return G.model({'b': G.NS + 'buoy', 'r': G.ROPE, 'a': IRON, 'm': G.NS + 'brass'}, els, particle=G.NS + 'buoy')


def net_rack(G):
    """A drying rack: two poles and a bar, a net hanging from it, cork floats along its foot. Two blocks wide."""
    els = [box([-6.0, 0.0, 7.2], [-4.4, 24.0, 8.8], '#p'), box([20.4, 0.0, 7.2], [22.0, 24.0, 8.8], '#p')]
    els += tiled([-7.0, 22.4, 7.4], [23.0, 24.0, 8.6], '#p')
    els += [box([-4.4, 3.0, 7.9], [20.4, 22.4, 8.1], '#n', uv=[0, 0, 16, 16]),
            box([-4.4, 3.0, 8.6], [8.0, 14.0, 8.8], '#n', uv=[0, 0, 8, 8])]
    for x in (-3.0, 3.0, 9.0, 15.0):
        els.append(box([x, 2.0, 7.2], [x + 2.2, 3.8, 8.8], '#c'))
    return G.model({'p': SPRUCE, 'n': G.NS + 'fish_net', 'c': 'minecraft:block/stripped_birch_log'}, els, particle=SPRUCE)


def eel_trap(G):
    """A wicker eel trap lying on the deck, its funnel mouth to +z, a coil of line beside it."""
    els = [box([4.5, 0.0, 2.0], [11.5, 7.0, 14.0], '#w'), box([5.5, 1.0, 0.4], [10.5, 6.0, 2.0], '#w'),
           box([5.5, 1.0, 14.0], [10.5, 6.0, 15.6], '#w'), box([6.6, 2.0, 15.6], [9.4, 5.0, 15.8], '#a'),
           box([4.2, 0.0, 4.4], [11.8, 7.3, 5.2], '#d'), box([4.2, 0.0, 10.8], [11.8, 7.3, 11.6], '#d')]
    els += FP._octo(box([12.6, 0.0, 3.0], [16.6, 1.6, 7.0], '#r', uv=[0, 0, 16, 16]), [14.6, 0.0, 5.0])
    return G.model({'w': G.NS + 'wicker', 'd': DARK, 'a': IRON, 'r': G.ROPE}, els, particle=G.NS + 'wicker')


def smoke_rack(G):
    """The smoker's rack: four poles, two bars, two rows of fish hung by the tail. Two blocks wide."""
    els = []
    for z in (5.2, 9.2):
        els += [box([-6.0, 0.0, z], [-4.4, 26.0, z + 1.6], '#p'), box([20.4, 0.0, z], [22.0, 26.0, z + 1.6], '#p')]
        els += tiled([-7.0, 23.0, z + 0.2], [23.0, 24.4, z + 1.4], '#p')
        for i in range(5):
            x = -3.0 + i * 5.0 + (1.2 if z > 6 else 0.0)
            els.append(box([x, 12.6, z + 0.7], [x + 4.4, 23.0, z + 0.9], '#f', uv=[0, 0, 16, 16]))
    els += [box([-5.8, 21.4, 6.8], [-4.6, 22.8, 9.2], '#p'), box([20.6, 21.4, 6.8], [21.8, 22.8, 9.2], '#p')]
    return G.model({'p': TAR, 'f': G.NS + 'smoked_fish'}, els, particle=TAR)


def trophy_board(G):
    """Odile's board: planks under a little roof on two posts, three mounted fish with a brass plate each."""
    els = [box([-7.0, 0.0, 7.2], [-5.0, 27.0, 8.8], '#p'), box([21.0, 0.0, 7.2], [23.0, 27.0, 8.8], '#p')]
    els += tiled([-8.0, 9.0, 7.0], [24.0, 27.0, 8.4], '#s')
    els += tiled([-9.4, 27.0, 5.8], [25.4, 28.6, 10.2], '#d')
    for x, tex in ((-5.4, '#f1'), (4.0, '#f2'), (13.4, '#f3')):
        els += [box([x, 15.0, 8.4], [x + 8.0, 23.0, 8.6], tex, uv=[0, 0, 16, 16]),
                box([x + 2.0, 11.2, 8.4], [x + 6.0, 12.8, 8.7], '#b')]
    return G.model({'p': SPRUCE, 's': PLANK, 'd': TAR, 'b': G.NS + 'brass', 'f1': 'minecraft:item/cod',
                    'f2': 'minecraft:item/salmon', 'f3': 'minecraft:item/tropical_fish'}, els, particle=PLANK)


def harbour_bench(G):
    """The quay's bench: spruce boards on tarred legs, a slatted back, a coil of rope left on one end. Two blocks
    wide (x -7..23); two sit on it (same seats as the miners' bench)."""
    P, W = '#p', '#w'
    els = []
    for x in (-4.6, 19.0):
        els += [box([x, 0.0, 4.0], [x + 1.6, 7.2, 5.6], W), box([x, 0.0, 10.6], [x + 1.6, 7.2, 12.2], W),
                box([x + 0.2, 3.0, 5.6], [x + 1.4, 4.0, 10.6], W), box([x, 7.2, 1.8], [x + 1.6, 17.6, 3.2], W)]
    els += tiled([-7.0, 7.2, 3.6], [23.0, SEAT_TOP, 8.0], P) + tiled([-7.0, 7.2, 8.3], [23.0, SEAT_TOP, 12.8], P)
    els += tiled([-6.4, 11.0, 2.2], [22.4, 13.0, 3.0], P) + tiled([-6.4, 14.6, 2.2], [22.4, 16.8, 3.0], P)
    els += FP._octo(box([17.0, SEAT_TOP, 6.0], [21.4, SEAT_TOP + 1.4, 10.4], '#r', uv=[0, 0, 16, 16]),
                    [19.2, SEAT_TOP, 8.2])
    return G.model({'p': PLANK, 'w': TAR, 'r': G.ROPE}, els, particle=PLANK)


def bait_barrel(G):
    """Tilly's bait barrel: staves and two iron hoops, dark bait to the brim, a worm or two, a scoop stuck in."""
    els = FP._octo(box([3.2, 0.0, 3.2], [12.8, 13.0, 12.8], '#s', uv=[0, 0, 16, 16]), [8.0, 0.0, 8.0])
    els += FP._octo(box([2.9, 2.4, 2.9], [13.1, 3.6, 13.1], '#a'), [8.0, 2.4, 8.0])
    els += FP._octo(box([2.9, 9.4, 2.9], [13.1, 10.6, 13.1], '#a'), [8.0, 9.4, 8.0])
    els += [box([4.6, 12.4, 4.6], [11.4, 13.3, 11.4], '#m'), box([5.6, 13.3, 6.0], [6.4, 13.7, 9.0], '#w'),
            box([8.0, 13.3, 5.4], [10.4, 13.7, 6.2], '#w'), box([9.6, 12.6, 9.0], [10.6, 19.0, 10.0], '#p'),
            box([9.0, 12.0, 8.4], [11.2, 13.6, 10.6], '#a')]
    return G.model({'s': 'minecraft:block/spruce_planks', 'a': IRON, 'm': 'minecraft:block/mud',
                    'w': 'minecraft:block/pink_terracotta', 'p': SPRUCE}, els, particle=PLANK)


def harbour_bell(G):
    """A lake bell: a brass bell under a tarred beam on two piles, its pull rope hanging. Rung for the lake events."""
    els = [box([0.4, 0.0, 7.0], [2.4, 25.0, 9.0], '#p'), box([13.6, 0.0, 7.0], [15.6, 25.0, 9.0], '#p')]
    els += tiled([-1.0, 25.0, 6.8], [17.0, 27.4, 9.2], '#d')
    els += FP._octo(box([5.4, 13.4, 5.4], [10.6, 20.6, 10.6], '#b', uv=[0, 0, 16, 16]), [8.0, 13.4, 8.0])
    els += FP._octo(box([4.6, 12.2, 4.6], [11.4, 13.6, 11.4], '#b', uv=[0, 0, 16, 4]), [8.0, 12.2, 8.0])
    els += [box([7.2, 20.6, 7.2], [8.8, 25.0, 8.8], '#a'), box([7.5, 10.4, 7.5], [8.5, 12.4, 8.5], '#a'),
            box([7.7, 3.0, 7.7], [8.3, 10.4, 8.3], '#r')]
    return G.model({'p': SPRUCE, 'd': TAR, 'b': G.NS + 'brass', 'a': IRON, 'r': G.ROPE}, els, particle=SPRUCE)


def lighthouse_lamp(G):
    """The lighthouse's light: a brass foot and cap, a glass lens, a gilt core. Hung at scale 2 in the lamp room."""
    els = FP._octo(box([3.0, 0.0, 3.0], [13.0, 3.0, 13.0], '#b', uv=[0, 0, 16, 4]), [8.0, 0.0, 8.0])
    els += FP._octo(box([4.0, 3.0, 4.0], [12.0, 17.0, 12.0], '#g', uv=[0, 0, 16, 16]), [8.0, 3.0, 8.0])
    els += FP._octo(box([3.4, 17.0, 3.4], [12.6, 19.0, 12.6], '#b', uv=[0, 0, 16, 4]), [8.0, 17.0, 8.0])
    els += [box([7.2, 19.0, 7.2], [8.8, 22.0, 8.8], '#b'), box([6.4, 5.0, 6.4], [9.6, 15.0, 9.6], '#c')]
    return G.model({'b': G.NS + 'brass', 'g': G.GLASS, 'c': G.NS + 'gilt'}, els, particle=G.NS + 'brass')


def build(G):
    """(built models, their light centres, base models). Called by gen_world_props.main()."""
    paint(G)
    paint_harbour(G)
    built, lights, bases = {}, {}, {}
    base = lure_fish(G)
    bases['lure_fish'] = base
    for name in LURES:
        built['lure_' + name] = G.child(base['elements'], G.NS + 'lure_fish', {'b': G.NS + 'lure_' + name})
    for name, fn in (('harbour_lamp', harbour_lamp), ('harbour_lamp_hang', harbour_lamp_hang),
                     ('harbour_lamp_stand', harbour_lamp_stand)):
        m, centres = fn(G)
        built[name] = m
        lights[name] = [[round(v, 2) for v in c] for c in centres]
    built.update({
        'pier_gate': pier_gate(G), 'pier_gate_open': pier_gate(G, True), 'buoy': buoy(G),
        'pier_gate_frame': pier_gate_frame(G), 'pier_gate_leaf': pier_gate_leaf(G), 'net_rack': net_rack(G),
        'eel_trap': eel_trap(G), 'smoke_rack': smoke_rack(G), 'trophy_board': trophy_board(G),
        'harbour_bench': harbour_bench(G), 'bait_barrel': bait_barrel(G), 'harbour_bell': harbour_bell(G),
        'lighthouse_lamp': lighthouse_lamp(G),
    })
    lights['lighthouse_lamp'] = [[8.0, 10.0, 8.0]]
    return built, lights, bases
