"""The secret under Skyreach's west rim (round islewalk, 2026-12-18): the models of the Hollow.

Robb, 2026-12-18: "einmal ein extrem langen tunnel oder höhle machen. aber mit gern teils iwie gruseligen props, oder
kryptischen dingen. am ende, evt mit nem kleinen raum. dort, kann gern was völlig sci-fi mäßiges sein. gern klein
halten. gern custom prop. extrem ausrasten. das soll völlig fehl am platz und kryptisch sein. Ohne auch nur irgend
eine erklärung."

So two families that must not meet anywhere else on the island:
  - the tunnel's: what someone left down there long ago and what should not be there at all: bones, a chair, a
    lantern that is out, scratched tallies, a glyph nobody can read, a door set flat on the rock, a figure
  - the room's: clean white tech that belongs to no age of this world: the core (a black seed hovering over its
    plinth inside two rings), the pod, the terminal, the porthole, the light panels, the glowing strips, the cables,
    the portal frame, a vent

gen_world_props.py builds them with the rest (codes 9620..9649 on minecraft:turtle_scute) and checks them with the same
rules. Every model is drawn with scene_props.Shape in blocks of the thing's own frame (y up from the floor, +z its
front); SHAPES gives each one's frame centre and display scale, and the world generator (mainisle/secret.py) places it
at that scale, so a frame block is a world block. FOOT follows from SHAPES: decor.py then stands the frame's y = 0 on
the floor of the prop's cell. Nothing here glows by itself: the room's light comes from light blocks at LIGHTS (the
lamps' way), the "glow" is a bright texture drawn without shade.
"""
import math

from scene_props import Shape

NS = 'aetherion:item/world/'
WHITE = 'minecraft:block/white_concrete'
LGRAY = 'minecraft:block/light_gray_concrete'
GRAY = 'minecraft:block/gray_concrete'
BLACK = 'minecraft:block/black_concrete'
QUARTZ = 'minecraft:block/quartz_block_bottom'
BONE = 'minecraft:block/bone_block_side'
BONE_END = 'minecraft:block/bone_block_top'
OAK = 'minecraft:block/dark_oak_planks'
OAK_LOG = 'minecraft:block/stripped_dark_oak_log'
DOOR_TOP = 'minecraft:block/dark_oak_door_top'
DOOR_LOW = 'minecraft:block/dark_oak_door_bottom'
IRON = 'minecraft:block/polished_blackstone'
FRAME = 'minecraft:block/tuff_bricks'
FIGURE = 'minecraft:block/black_concrete_powder'
GLASS_OUT = NS + 'lantern_glass_dark'           # scene_props paints it: smoky glass with no flame behind it
GLOW = NS + 'secret_glow'
LAMP = NS + 'secret_lamp'
SCREEN = NS + 'secret_screen'
FROST = NS + 'secret_frost'
TALLY = NS + 'secret_tally'
TALLY2 = NS + 'secret_tally2'
GLYPH = NS + 'secret_glyph'

CODES = {
    'secret_bones': 9620,
    'secret_chair': 9621,
    'secret_lantern_out': 9622,
    'secret_tally': 9623,
    'secret_tally_wall': 9624,
    'secret_glyph': 9625,
    'secret_door': 9626,
    'secret_figure': 9627,
    'secret_core': 9628,
    'secret_core_ring': 9629,
    'secret_pod': 9630,
    'secret_terminal': 9631,
    'secret_porthole': 9632,
    'secret_panel_light': 9633,
    'secret_strip': 9634,
    'secret_cable': 9635,
    'secret_portal': 9636,
    'secret_vent': 9637,
    'secret_beacon': 9638,           # round walk2: the tunnel's lamp, cold and white, in place of the old lantern
    'secret_beacon_off': 9639,       # 2026-12-19: the same lamp with its tube dead (HollowLife swaps it in a flicker)
}
assert 9620 <= min(CODES.values()) and max(CODES.values()) <= 9649

# name -> (frame centre, display scale): the model's px (8, 8, 8) is the frame point `centre`, a frame block is
# 16 / scale px, so a model may reach 1.5 * scale blocks from its centre (gen_world_props.check: px -16..32)
SHAPES = {
    'secret_bones': ((0.0, 0.5, 0.0), 1.0),
    'secret_chair': ((0.0, 0.75, 0.0), 1.0),
    'secret_lantern_out': ((0.0, 0.5, 0.0), 1.0),
    'secret_tally': ((0.0, 0.5, 0.0), 1.0),
    'secret_tally_wall': ((0.0, 1.0, 0.0), 1.0),
    'secret_glyph': ((0.0, 0.5, 0.0), 1.0),
    'secret_door': ((0.0, 1.2, 0.0), 1.0),
    'secret_figure': ((0.0, 1.25, 0.0), 1.0),
    'secret_core': ((0.0, 1.5, 0.0), 2.0),
    'secret_core_ring': ((0.0, 0.0, 0.0), 2.0),
    'secret_pod': ((0.0, 1.5, 0.0), 2.0),
    'secret_terminal': ((0.0, 0.75, 0.0), 1.0),
    'secret_porthole': ((0.0, 0.0, 0.0), 2.0),
    'secret_panel_light': ((0.0, 0.0, 0.0), 1.0),
    'secret_strip': ((0.0, 0.0, 0.0), 1.0),
    'secret_cable': ((0.0, 0.0, 0.0), 1.0),
    'secret_portal': ((0.0, 1.5, 0.0), 2.0),
    'secret_vent': ((0.0, 0.0, 0.0), 1.0),
    'secret_beacon': ((0.0, 0.35, 0.0), 1.0),
    'secret_beacon_off': ((0.0, 0.35, 0.0), 1.0),
}
FOOT = {name: round(8.0 - c[1] * 16.0 / s, 3) for name, (c, s) in SHAPES.items()}

# where each light block belongs, in the frame (blocks): props.glow sets one there (or in the nearest free cell)
LIGHTS = {
    'secret_core': [(0.0, 1.55, 0.0)],
    'secret_pod': [(0.0, 0.35, 0.9)],
    'secret_terminal': [(0.0, 1.2, 0.6)],
    'secret_panel_light': [(0.0, -0.6, 0.0)],
    'secret_beacon': [(0.0, 0.45, 0.0)],
}
CORE_Y = 1.55              # the seed's middle over the floor (the ring's frame is centred there: secret.py lifts it)
_T = math.tan(math.radians(22.5))


# ------------------------------------------------------------------------------------------------- textures
def paint(G):
    """Seven small pictures: two of scratched tallies and the glyph (cut into rock, on clear ground), the terminal's
    screen (columns of signs that are no script), the cold glow of the strips and rings, the light panels' face and
    the pod's frosted pane (half clear)."""
    def scratches(groups, seed):
        import random
        rng = random.Random(seed)
        marks = {}
        x = 1
        for g in groups:
            for k in range(g):
                top, bot = 2 + rng.randint(0, 2), 13 - rng.randint(0, 2)
                lean = rng.choice((0, 0, 1))
                for y in range(top, bot + 1):
                    xx = x + (lean if y > (top + bot) // 2 else 0)
                    marks[(xx, y)] = 'cut'
                    marks.setdefault((xx + 1, y), 'lip')
                x += 2
            if g == 5:                                                   # the fifth stroke across the four
                for k in range(9):
                    xx, yy = x - 10 + k, 11 - k
                    if 0 <= xx < 16:
                        marks[(xx, yy)] = 'cut'
                        marks.setdefault((xx, yy + 1), 'lip')
            x += 1
        return marks

    def carve(marks):
        def fn(x, y):
            m = marks.get((x, y))
            if m == 'cut':
                return (58, 54, 50, 235)
            if m == 'lip':
                return (176, 170, 160, 150)
            return None
        return fn
    G._paint('secret_tally', 9620, 6, carve(scratches((5, 2), 9621)))
    G._paint('secret_tally2', 9622, 6, carve(scratches((1, 5, 1), 9623)))

    def glyph(x, y):
        """a sign of no script: a ring cut through by a stroke that runs on below it into three short feet, a dot
        to one side"""
        dx, dy = x - 7.5, y - 6.5
        r = math.hypot(dx, dy)
        cut = abs(r - 4.6) < 0.62 or (x in (7, 8) and 1 <= y <= 12) or (y == 12 and 4 <= x <= 11) \
            or (y in (13, 14) and x in (4, 11)) or (y == 14 and x in (7, 8)) or (x in (13, 14) and y in (2, 3))
        if cut:
            return (40, 38, 36, 240)
        dx, dy = x - 8.5, y - 7.5                                        # the light on the cut's lower lip
        if abs(math.hypot(dx, dy) - 4.6) < 0.5 or (x == 9 and 1 <= y <= 12):
            return (170, 166, 158, 120)
        return None
    G._paint('secret_glyph', 9624, 4, glyph)

    import random
    rng = random.Random(9631)
    signs = {(x, y): rng.random() < 0.55 for x in range(16) for y in range(16)}

    def screen(x, y):
        if y in (0, 15) or x in (0, 15):
            return (24, 30, 34)
        if y == 4:
            return (120, 236, 248)                                       # the bright line across
        col = x % 5
        if col in (1, 2, 3) and y > 5 and signs[(x, y)] and y % 3 != 0:
            return (70, 200, 220) if (x + y) % 4 else (150, 246, 255)
        if y < 4 and 2 <= x <= 13 and (x * 7 + y * 3) % 5 == 0:
            return (40, 120, 140)
        return (8, 14, 18)
    G._paint('secret_screen', 9632, 3, screen)

    def glow(x, y):
        t = 1.0 - abs(y - 7.5) / 7.5
        return G._mix((90, 214, 236), (226, 252, 255), t * t)
    G._paint('secret_glow', 9634, 2, glow)

    def lamp(x, y):
        if x in (0, 15) or y in (0, 15):
            return (176, 232, 244)
        return (246, 252, 255)
    G._paint('secret_lamp', 9633, 1, lamp)

    def frost(x, y):
        streak = (x * 3 + y) % 11 == 0
        base = (178, 222, 232, 150) if not streak else (214, 240, 246, 175)
        if y in (0, 15):
            base = (120, 170, 186, 200)
        return base
    G._paint('secret_frost', 9630, 5, frost)


# ------------------------------------------------------------------------------------------------- helpers
def _oct_flat(s, r, y0, y1, tex, shade=True, only=None):
    """An octagonal slab of apothem r from y0 to y1 (two squares, one turned 45 degrees about the vertical)."""
    a = r
    s.box((-a, y0, -a * _T), (a, y1, a * _T), tex, shade=shade, only=only)
    s.box((-a * _T, y0, -a), (a * _T, y1, a), tex, shade=shade, only=only)
    s.box((-a, y0, -a * _T), (a, y1, a * _T), tex, rot=(45, 'y', (0, y0, 0)), shade=shade, only=only)
    s.box((-a * _T, y0, -a), (a * _T, y1, a), tex, rot=(45, 'y', (0, y0, 0)), shade=shade, only=only)


def _ring_flat(s, r, y0, y1, th, tex, shade=True):
    """A level octagon ring: its eight sides at apothem r, th thick."""
    a = (r + th / 2.0) * _T
    for rot in (None, (45, 'y', (0, y0, 0))):
        s.box((-a, y0, r - th / 2.0), (a, y1, r + th / 2.0), tex, rot=rot, shade=shade)
        s.box((-a, y0, -r - th / 2.0), (a, y1, -r + th / 2.0), tex, rot=rot, shade=shade)
        s.box((r - th / 2.0, y0, -a), (r + th / 2.0, y1, a), tex, rot=rot, shade=shade)
        s.box((-r - th / 2.0, y0, -a), (-r + th / 2.0, y1, a), tex, rot=rot, shade=shade)


def _ring_upright(s, r, yc, z0, z1, th, tex, shade=True):
    """An upright octagon ring in the x-y plane round (0, yc), from z0 to z1 deep."""
    a = (r + th / 2.0) * _T
    for rot in (None, (45, 'z', (0, yc, 0))):
        s.box((-a, yc + r - th / 2.0, z0), (a, yc + r + th / 2.0, z1), tex, rot=rot, shade=shade)
        s.box((-a, yc - r - th / 2.0, z0), (a, yc - r + th / 2.0, z1), tex, rot=rot, shade=shade)
        s.box((r - th / 2.0, yc - a, z0), (r + th / 2.0, yc + a, z1), tex, rot=rot, shade=shade)
        s.box((-r - th / 2.0, yc - a, z0), (-r + th / 2.0, yc + a, z1), tex, rot=rot, shade=shade)


def _ring_side(s, r, yc, x0, x1, th, tex, shade=True):
    """An upright octagon ring in the y-z plane round (yc, 0), from x0 to x1 wide."""
    a = (r + th / 2.0) * _T
    for rot in (None, (45, 'x', (0, yc, 0))):
        s.box((x0, yc + r - th / 2.0, -a), (x1, yc + r + th / 2.0, a), tex, rot=rot, shade=shade)
        s.box((x0, yc - r - th / 2.0, -a), (x1, yc - r + th / 2.0, a), tex, rot=rot, shade=shade)
        s.box((x0, yc - a, r - th / 2.0), (x1, yc + a, r + th / 2.0), tex, rot=rot, shade=shade)
        s.box((x0, yc - a, -r - th / 2.0), (x1, yc + a, -r + th / 2.0), tex, rot=rot, shade=shade)


def _shape(name):
    return Shape(*SHAPES[name])


# ------------------------------------------------------------------------------------------------- the tunnel
def bones(G):
    """What is left of someone: a skull turned on its side, the ribs fallen flat round the spine, a thigh bone, a
    shin, a hand's few small bones."""
    s = _shape('secret_bones')
    # the skull (a little turned), its sockets and the nose hole dark
    rot = (22.5, 'y', (0.32, 0, 0.22))
    s.box((0.16, 0.0, 0.06), (0.48, 0.25, 0.40), BONE, rot=rot)
    s.box((0.2, 0.0, 0.38), (0.44, 0.12, 0.47), BONE, rot=rot)                      # the upper jaw
    for x in (0.22, 0.34):
        s.box((x, 0.12, 0.399), (x + 0.08, 0.2, 0.405), BLACK, rot=rot, only=('south',))
    s.box((0.29, 0.06, 0.469), (0.33, 0.1, 0.475), BLACK, rot=rot, only=('south',))
    s.box((0.2, 0.0, 0.5), (0.42, 0.05, 0.58), BONE, rot=(-22.5, 'y', (0.3, 0, 0.54)))    # the jaw, apart
    # the spine and the ribs, splayed
    s.box((-0.62, 0.0, -0.5), (-0.56, 0.06, 0.12), BONE)
    for k, z in enumerate((-0.42, -0.3, -0.18, -0.06)):
        ang = 22.5 if k % 2 else -22.5
        s.box((-0.86, 0.0, z), (-0.6, 0.05, z + 0.04), BONE, rot=(ang, 'y', (-0.6, 0, z)))
        s.box((-0.58, 0.0, z), (-0.32, 0.05, z + 0.04), BONE, rot=(-ang, 'y', (-0.58, 0, z)))
    s.box((-0.7, 0.0, 0.14), (-0.48, 0.07, 0.3), BONE)                              # the pelvis
    # the thigh bone and a shin, crossed
    s.box((-0.3, 0.0, 0.3), (-0.24, 0.06, 0.86), BONE, rot=(45, 'y', (-0.27, 0, 0.58)))
    s.box((-0.33, 0.0, 0.26), (-0.2, 0.09, 0.34), BONE_END, rot=(45, 'y', (-0.27, 0, 0.58)))
    s.box((-0.33, 0.0, 0.82), (-0.2, 0.09, 0.9), BONE_END, rot=(45, 'y', (-0.27, 0, 0.58)))
    s.box((0.02, 0.0, -0.62), (0.07, 0.05, -0.12), BONE, rot=(-22.5, 'y', (0.05, 0, -0.37)))
    for k in range(4):
        s.box((0.28 + k * 0.07, 0.0, -0.3 + (k % 2) * 0.05), (0.32 + k * 0.07, 0.03, -0.2 + (k % 2) * 0.05), BONE)
    return G.model({'b': BONE}, s.els, particle=BONE)


def chair(G):
    """A plain chair of dark oak, a slat gone from its back; it stands looking at whatever its front faces."""
    s = _shape('secret_chair')
    for x in (-0.22, 0.16):
        for z in (-0.22, 0.16):
            s.box((x, 0.0, z), (x + 0.06, 0.48, z + 0.06), OAK_LOG)
    s.box((-0.25, 0.48, -0.25), (0.25, 0.55, 0.25), OAK)
    for x in (-0.22, 0.16):
        s.box((x, 0.55, -0.25), (x + 0.06, 1.12, -0.19), OAK_LOG)
    s.box((-0.22, 1.02, -0.25), (0.22, 1.1, -0.2), OAK)
    s.box((-0.16, 0.66, -0.245), (0.16, 0.72, -0.205), OAK)
    s.box((-0.22, 0.14, -0.21), (0.22, 0.18, -0.17), OAK)                           # the stretcher
    return G.model({'o': OAK}, s.els, particle=OAK)


def lantern_out(G):
    """A small iron lantern set down on the rock and gone out long ago: smoky glass, no flame, its bail lying over."""
    s = _shape('secret_lantern_out')
    s.box((-0.16, 0.0, -0.16), (0.16, 0.04, 0.16), IRON)
    for x in (-0.16, 0.12):
        for z in (-0.16, 0.12):
            s.box((x, 0.04, z), (x + 0.04, 0.38, z + 0.04), IRON)
    s.box((-0.13, 0.04, -0.13), (0.13, 0.38, 0.13), GLASS_OUT)
    s.box((-0.17, 0.38, -0.17), (0.17, 0.42, 0.17), IRON)
    s.box((-0.11, 0.42, -0.11), (0.11, 0.48, 0.11), IRON)
    s.box((-0.04, 0.48, -0.04), (0.04, 0.53, 0.04), IRON)
    s.box((-0.02, 0.5, -0.2), (0.02, 0.53, 0.2), IRON, rot=(-45, 'x', (0, 0.5, 0)))   # the bail, fallen over
    return G.model({'g': GLASS_OUT, 'i': IRON}, s.els, particle=IRON)


def tally(G, name, tiles):
    """Scratches in the rock, counted in fives: a picture flat on the wall (front +z), tiles of (x, y) blocks."""
    s = _shape(name)
    for (x, y, tex, flip) in tiles:
        uv = (16, 0, 0, 16) if flip else (0, 0, 16, 16)
        s.plane((x, y, 0.0), (x + 1.0, y + 1.0, 0.012), tex, uv=uv, faces=('south',), shade=True)
    return G.model({'t': TALLY}, s.els, particle=TALLY)


def glyph(G):
    s = _shape('secret_glyph')
    s.plane((-0.5, 0.0, 0.0), (0.5, 1.0, 0.012), GLYPH, faces=('south',), shade=True)
    return G.model({'g': GLYPH}, s.els, particle=GLYPH)


def door(G):
    """A door to nowhere: a dark oak door, banded with iron, in a frame of dressed tuff, set flat on the face of the
    rock. Its front is +z; its back is the rock."""
    s = _shape('secret_door')
    s.box((-0.72, 0.0, 0.0), (-0.52, 2.28, 0.2), FRAME)
    s.box((0.52, 0.0, 0.0), (0.72, 2.28, 0.2), FRAME)
    s.box((-0.78, 2.12, 0.0), (0.78, 2.4, 0.22), FRAME)
    s.box((-0.62, -0.0, 0.0), (0.62, 0.04, 0.22), FRAME)
    s.plane((-0.52, 0.04, 0.06), (0.52, 1.08, 0.07), DOOR_LOW, faces=('south',), shade=True)
    s.plane((-0.52, 1.08, 0.06), (0.52, 2.12, 0.07), DOOR_TOP, faces=('south',), shade=True)
    s.box((-0.52, 0.04, 0.0), (0.52, 2.12, 0.06), OAK, only=('south',))
    for y in (0.34, 1.7):
        s.box((-0.5, y, 0.07), (0.3, y + 0.07, 0.09), IRON)
    s.box((0.3, 1.0, 0.07), (0.38, 1.18, 0.1), IRON)                                  # the ring's plate
    s.box((0.31, 0.86, 0.1), (0.37, 1.02, 0.12), IRON, rot=(22.5, 'x', (0.34, 1.0, 0.1)))
    return G.model({'f': FRAME, 'd': DOOR_TOP, 'l': DOOR_LOW}, s.els, particle=OAK)


def figure(G):
    """Something standing: too tall, too thin, no face; arms that hang past its knees, the head a little forward.
    Black as the dark it stands in. It faces +z."""
    s = _shape('secret_figure')
    for x in (-0.13, 0.03):
        s.box((x, 0.0, -0.05), (x + 0.1, 1.2, 0.07), FIGURE)
    s.box((-0.2, 1.18, -0.1), (0.2, 1.95, 0.1), FIGURE)
    s.box((-0.24, 1.82, -0.09), (0.24, 1.96, 0.09), FIGURE)                           # the shoulders
    s.box((-0.04, 1.95, -0.02), (0.04, 2.04, 0.06), FIGURE)
    s.box((-0.12, 2.02, -0.02), (0.12, 2.3, 0.22), FIGURE, rot=(22.5, 'x', (0, 2.02, 0.04)))
    for side in (-1, 1):
        x0 = 0.24 if side > 0 else -0.32
        s.box((x0, 0.62, -0.04), (x0 + 0.08, 1.9, 0.04), FIGURE)
        for k in range(3):
            fx = x0 + 0.005 + k * 0.026
            s.box((fx, 0.4 - k * 0.03, -0.02), (fx + 0.018, 0.64, 0.02), FIGURE)
    return G.model({'f': FIGURE}, s.els, particle=FIGURE)


# ------------------------------------------------------------------------------------------------- the room
def core(G):
    """The heart of the room: a black seed, longer than it is wide, hovering a hand over a white plinth; two level
    rings of cold light round its middle, a glowing disc on the plinth under it."""
    s = _shape('secret_core')
    _oct_flat(s, 0.82, 0.0, 0.3, WHITE)
    _oct_flat(s, 0.66, 0.3, 0.46, LGRAY)
    _oct_flat(s, 0.5, 0.46, 0.49, GLOW, shade=False, only=('up',))
    _ring_flat(s, 0.74, 0.3, 0.33, 0.05, GLOW, shade=False)
    y = CORE_Y
    # (half width, half height): the widest tier the flattest, so the stack reads as a seed with two points
    tiers = ((0.28, 0.2), (0.22, 0.4), (0.15, 0.58), (0.08, 0.74), (0.035, 0.84))
    for (a, h) in tiers:
        for rot in (None, (45, 'y', (0, y, 0))):
            s.box((-a, y - h, -a), (a, y + h, a), BLACK, rot=rot)
    for (yy, a) in ((y - 0.42, 0.235), (y - 0.015, 0.295), (y + 0.39, 0.235)):
        for rot in (None, (45, 'y', (0, y, 0))):
            s.box((-a, yy, -a), (a, yy + 0.03, a), GLOW, rot=rot, shade=False)
    _ring_flat(s, 0.62, y - 0.02, y + 0.02, 0.04, GLOW, shade=False)
    _ring_flat(s, 0.92, y - 0.24, y - 0.2, 0.04, LGRAY)
    return G.model({'b': BLACK, 'g': GLOW}, s.els, particle=WHITE)


def core_ring(G):
    """Two rings that cross round the seed, white outside and lit inside, joined by four studs; their frame's middle
    is the seed's (secret.py lifts it to CORE_Y). Made to turn about its front axis if decor.spin is ever given it."""
    s = _shape('secret_core_ring')
    _ring_upright(s, 1.22, 0.0, -0.06, 0.06, 0.09, WHITE)
    _ring_upright(s, 1.14, 0.0, -0.035, 0.035, 0.03, GLOW, shade=False)
    _ring_side(s, 1.06, 0.0, -0.05, 0.05, 0.08, WHITE)
    _ring_side(s, 0.99, 0.0, -0.03, 0.03, 0.03, GLOW, shade=False)
    for (x, y) in ((0, 1.22), (0, -1.22)):
        s.box((x - 0.1, y - 0.1, -0.1), (x + 0.1, y + 0.1, 0.1), LGRAY)
    return G.model({'w': WHITE, 'g': GLOW}, s.els, particle=WHITE)


def pod(G):
    """A pod standing on a lit ring: a white shell of eight sides, a frosted pane in front with nothing to be seen
    behind it but dark, a domed cap and two lines back to the wall. Front +z."""
    s = _shape('secret_pod')
    _oct_flat(s, 0.66, 0.0, 0.16, LGRAY)
    _ring_flat(s, 0.6, 0.16, 0.2, 0.05, GLOW, shade=False)
    _oct_flat(s, 0.55, 0.16, 2.46, WHITE)
    s.box((-0.3, 0.52, 0.5), (0.3, 2.16, 0.55), BLACK, only=('south',))
    s.box((-0.32, 0.5, 0.555), (0.32, 2.18, 0.575), FROST, only=('south',), shade=False)
    for y in (0.46, 2.18):
        s.box((-0.38, y, 0.54), (0.38, y + 0.06, 0.6), LGRAY)
    for x in (-0.38, 0.32):
        s.box((x, 0.46, 0.54), (x + 0.06, 2.24, 0.6), LGRAY)
    _oct_flat(s, 0.44, 2.46, 2.62, WHITE)
    _oct_flat(s, 0.28, 2.62, 2.74, LGRAY)
    s.box((-0.06, 2.74, -0.06), (0.06, 2.84, 0.06), GLOW, shade=False)
    for x in (-0.2, 0.14):
        s.box((x, 2.56, -1.0), (x + 0.07, 2.63, -0.4), BLACK)
    return G.model({'w': WHITE, 'f': FROST}, s.els, particle=WHITE)


def terminal(G):
    """A console on a slim white stand: the face tilted toward whoever stands before it (+z), a screen of signs
    that are no script, a row of lit keys, a pin of light on its shoulder."""
    s = _shape('secret_terminal')
    s.box((-0.3, 0.0, -0.25), (0.3, 0.06, 0.25), LGRAY)
    s.box((-0.16, 0.06, -0.14), (0.16, 0.92, 0.1), WHITE)
    s.box((-0.03, 0.3, 0.1), (0.03, 0.8, 0.11), GLOW, shade=False)
    piv = (0, 0.98, 0)
    s.box((-0.46, 0.92, -0.3), (0.46, 1.02, 0.3), WHITE, rot=(22.5, 'x', piv))
    s.box((-0.4, 1.02, -0.26), (0.4, 1.025, 0.12), SCREEN, rot=(22.5, 'x', piv), only=('up',), shade=False)
    for k in range(5):
        x = -0.3 + k * 0.13
        s.box((x, 1.02, 0.16), (x + 0.09, 1.04, 0.24), GLOW if k != 2 else LGRAY, rot=(22.5, 'x', piv), shade=False)
    s.box((0.4, 1.0, -0.24), (0.44, 1.32, -0.2), LGRAY)
    s.box((0.39, 1.32, -0.25), (0.45, 1.36, -0.19), GLOW, shade=False)
    return G.model({'w': WHITE, 's': SCREEN}, s.els, particle=WHITE)


def porthole(G):
    """The round window: an eight-sided white frame round three by three blocks of glass in the room's wall, its
    inner edge lit, bolts round it, plates over the square's corners. Flat on the wall, front +z, middle at 0."""
    s = _shape('secret_porthole')
    r_in, r_out = 1.42, 1.78
    for (cx, cy) in ((1.5, 1.5), (-1.5, 1.5), (1.5, -1.5), (-1.5, -1.5)):
        h = 0.48
        s.box((cx - h, cy - h, 0.0), (cx + h, cy + h, 0.05), WHITE, rot=(45, 'z', (cx, cy, 0.0)))
    r = (r_in + r_out) / 2.0
    _ring_upright(s, r, 0.0, 0.0, 0.16, r_out - r_in, WHITE)
    _ring_upright(s, r_in + 0.03, 0.0, 0.0, 0.18, 0.05, GLOW, shade=False)
    for k in range(8):
        a = math.radians(22.5 + 45 * k)
        x, y = 1.62 * math.cos(a), 1.62 * math.sin(a)
        s.box((x - 0.06, y - 0.06, 0.16), (x + 0.06, y + 0.06, 0.2), LGRAY)
    return G.model({'w': WHITE, 'g': GLOW}, s.els, particle=WHITE)


def beacon(G):
    """A lamp that belongs to no age of this world (Robb 2026-12-19: "evt die laterne durch ne art scifi laterne"):
    a cold white tube in a grey cage on a round foot, knee high. Its light flickers (HollowLife, per player)."""
    s = _shape('secret_beacon')
    s.box((-0.13, 0.0, -0.13), (0.13, 0.05, 0.13), LGRAY)
    s.box((-0.09, 0.05, -0.09), (0.09, 0.1, 0.09), WHITE)
    s.box((-0.045, 0.1, -0.045), (0.045, 0.62, 0.045), GLOW, shade=False)
    for x in (-0.085, 0.065):
        for z in (-0.085, 0.065):
            s.box((x, 0.1, z), (x + 0.02, 0.62, z + 0.02), LGRAY)
    s.box((-0.075, 0.33, -0.075), (0.075, 0.355, 0.075), LGRAY)
    s.box((-0.1, 0.62, -0.1), (0.1, 0.68, 0.1), LGRAY)
    s.box((-0.03, 0.68, -0.03), (0.03, 0.72, 0.03), GLOW, shade=False)
    return G.model({'w': WHITE, 'g': GLOW, 'l': LGRAY}, s.els, particle=WHITE)


def beacon_off(G):
    """The tunnel's lamp with its tube gone dark (Robb 2026-12-19: "typisches flackerndes Bürolicht"): the same cage
    and foot as secret_beacon, the tube a dead grey. HollowLife shows it for the tube's off moments."""
    s = _shape('secret_beacon_off')
    s.box((-0.13, 0.0, -0.13), (0.13, 0.05, 0.13), LGRAY)
    s.box((-0.09, 0.05, -0.09), (0.09, 0.1, 0.09), WHITE)
    s.box((-0.045, 0.1, -0.045), (0.045, 0.62, 0.045), GRAY)
    for x in (-0.085, 0.065):
        for z in (-0.085, 0.065):
            s.box((x, 0.1, z), (x + 0.02, 0.62, z + 0.02), LGRAY)
    s.box((-0.075, 0.33, -0.075), (0.075, 0.355, 0.075), LGRAY)
    s.box((-0.1, 0.62, -0.1), (0.1, 0.68, 0.1), LGRAY)
    s.box((-0.03, 0.68, -0.03), (0.03, 0.72, 0.03), GRAY)
    return G.model({'w': WHITE, 'd': GRAY, 'l': LGRAY}, s.els, particle=WHITE)


def panel_light(G):
    """A light panel hung under the ceiling: a lit face two blocks long in a grey rim, on two short hangers. Its
    frame's y = 0 is the ceiling's underside."""
    s = _shape('secret_panel_light')
    s.box((-0.96, -0.2, -0.42), (0.96, -0.12, 0.42), LGRAY)
    s.box((-0.9, -0.205, -0.36), (0.9, -0.2, 0.36), LAMP, only=('down',), shade=False)
    for x in (-0.6, 0.6):
        s.box((x - 0.03, -0.12, -0.03), (x + 0.03, 0.0, 0.03), LGRAY)
    return G.model({'g': LGRAY, 'l': LAMP}, s.els, particle=LAMP)


def strip(G):
    """A lit strip three blocks long in a grey channel where the floor meets the wall: frame y = 0 the floor,
    z = 0 the wall's face, the light toward +z."""
    s = _shape('secret_strip')
    s.box((-1.5, 0.0, 0.0), (1.5, 0.12, 0.12), LGRAY)
    s.box((-1.48, 0.12, 0.02), (1.48, 0.125, 0.1), GLOW, only=('up',), shade=False)
    s.box((-1.48, 0.02, 0.12), (1.48, 0.1, 0.125), GLOW, only=('south',), shade=False)
    return G.model({'g': LGRAY, 'l': GLOW}, s.els, particle=GLOW)


def cable(G):
    """A heavy black cable lying on the floor three blocks along +z with a bend in it, a grey coupling at each end."""
    s = _shape('secret_cable')
    s.box((-0.07, 0.0, -1.5), (0.07, 0.12, -0.5), BLACK)
    s.box((-0.07, 0.0, -0.55), (0.07, 0.12, 0.45), BLACK, rot=(22.5, 'y', (0, 0, -0.55)))
    s.box((0.31, 0.0, 0.35), (0.45, 0.12, 1.45), BLACK)
    for z0 in (-1.5, 1.3):
        x = 0.0 if z0 < 0 else 0.38
        s.box((x - 0.11, 0.0, z0), (x + 0.11, 0.18, z0 + 0.2), LGRAY)
    return G.model({'b': BLACK}, s.els, particle=BLACK)


def portal(G):
    """The frame of the way in: two white posts, the corners cut at 45 degrees, a lit line inside the frame. Round
    an opening three wide and three high; flat on the wall, front +z."""
    s = _shape('secret_portal')
    s.box((-1.78, 0.0, 0.0), (-1.5, 2.55, 0.2), WHITE)
    s.box((1.5, 0.0, 0.0), (1.78, 2.55, 0.2), WHITE)
    s.box((-1.05, 3.0, 0.0), (1.05, 3.28, 0.2), WHITE)
    for side in (-1, 1):
        cx = side * 1.27
        s.box((cx - 0.38, 2.64, 0.0), (cx + 0.38, 2.92, 0.2), WHITE, rot=(45 * -side, 'z', (cx, 2.78, 0.1)))
        s.box((side * 1.5 - (0.04 if side > 0 else 0.0), 0.0, 0.2), (side * 1.5 + (0.0 if side > 0 else 0.04), 2.5,
              0.22), GLOW, shade=False)
    s.box((-1.0, 2.96, 0.2), (1.0, 3.0, 0.22), GLOW, shade=False)
    s.box((-1.9, -0.0, 0.0), (1.9, 0.04, 0.26), LGRAY)
    return G.model({'w': WHITE, 'g': GLOW}, s.els, particle=WHITE)


def vent(G):
    """A grille in the wall: a grey frame and dark slats, flat on the wall, front +z, its middle at y = 0."""
    s = _shape('secret_vent')
    s.box((-0.42, -0.26, 0.0), (0.42, 0.26, 0.05), LGRAY)
    for k in range(5):
        y = -0.2 + k * 0.09
        s.box((-0.36, y, 0.05), (0.36, y + 0.045, 0.07), BLACK)
    return G.model({'g': LGRAY}, s.els, particle=LGRAY)


def build(G, built):
    """(built models, their light centres, base models); called by gen_world_props.main()."""
    paint(G)
    out = {
        'secret_bones': bones(G),
        'secret_chair': chair(G),
        'secret_lantern_out': lantern_out(G),
        'secret_tally': tally(G, 'secret_tally', ((-0.5, 0.0, TALLY, False),)),
        'secret_tally_wall': tally(G, 'secret_tally_wall', (
            (-1.5, 0.0, TALLY, False), (-0.5, 0.0, TALLY2, True), (0.5, 0.0, TALLY, True),
            (-1.5, 1.0, TALLY2, False), (-0.5, 1.0, TALLY, False), (0.5, 1.0, TALLY2, True))),
        'secret_glyph': glyph(G),
        'secret_door': door(G),
        'secret_figure': figure(G),
        'secret_core': core(G),
        'secret_core_ring': core_ring(G),
        'secret_pod': pod(G),
        'secret_terminal': terminal(G),
        'secret_porthole': porthole(G),
        'secret_panel_light': panel_light(G),
        'secret_strip': strip(G),
        'secret_cable': cable(G),
        'secret_portal': portal(G),
        'secret_vent': vent(G),
        'secret_beacon': beacon(G),
        'secret_beacon_off': beacon_off(G),
    }
    lights = {}
    for name in out:
        c, sc = SHAPES[name]
        lights[name] = [[round(8.0 + (p[i] - c[i]) * 16.0 / sc, 2) for i in range(3)] for p in LIGHTS.get(name, [])]
    return out, lights, {}
