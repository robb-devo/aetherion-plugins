"""The fishing family of world props (2026-12-12), for the cast minigame and the Fishing Isle
(AetherionFishing/tools/isle): the little fish under the float, and the isle's own harbour pieces.
gen_world_props.py builds them with the rest (codes from 8504 on minecraft:turtle_scute) and checks them with the
same rules; this file only holds their shapes and textures.

Model space as in gen_world_props.py: 16 px = 1 block, every coordinate inside -16..32, element rotations only by
-45/-22.5/0/22.5/45. A prop faces +z. The lure fish swim about their middle (8, 8, 8), nose to +z: the plugin
(Fishing `LureLook`) turns and sizes the display.
"""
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
}
CODES = {
    'lure_dace': 8504, 'lure_perch': 8505, 'lure_bream': 8506, 'lure_heavy': 8507, 'lure_gold': 8508,
    'lure_pale': 8509, 'lure_silver': 8510,
}
FOOT = {}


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


def build(G):
    """(built models, their light centres, base models). Called by gen_world_props.main()."""
    paint(G)
    built, lights, bases = {}, {}, {}
    base = lure_fish(G)
    bases['lure_fish'] = base
    for name in LURES:
        built['lure_' + name] = G.child(base['elements'], G.NS + 'lure_fish', {'b': G.NS + 'lure_' + name})
    return built, lights, bases
