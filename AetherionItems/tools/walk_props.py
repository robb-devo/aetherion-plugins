"""The main island after Robb's walk (round islewalk, 2026-12-18): the models the walk asked for.

  - the Great Crane's slewing head: a post that turns in its bearing on the crane house's north gable, the jib with
    its sheave, the tie from the post's head, the tail with its counterweight, the cap; scenes.py turns it between
    the cog's hold and the quay (the hook hangs straight down from the sheave, nothing swings by magic)
  - Lucky Vince's casino (Robb: "das darf richtig heftig edel sein"): the marquee over the door, the gilded
    three-lantern lamps at the steps, the brass posts with their velvet rope along the red carpet, the black urns
    with clipped box, the gilded sconces of the hall, the long red banners of the house on its gables

gen_world_props.py builds them with the rest (codes 9600..9659 on minecraft:turtle_scute) and checks them with the
same rules; this file only holds their shapes and textures. Big things are drawn with scene_props.Shape (blocks of
the thing's own frame, the grain of the world's blocks at any display scale); SHAPES gives scenes.py the same
numbers.
"""
import math

import main_props as M
from gen_hub_props import face_box
from scene_props import Shape

NS = 'aetherion:item/world/'
TIMBER = 'minecraft:block/stripped_dark_oak_log'
DARK = 'minecraft:block/dark_oak_planks'
SPRUCE = 'minecraft:block/spruce_planks'
IRON = 'minecraft:block/polished_blackstone'
COBBLE = 'minecraft:block/cobblestone'
GOLD = 'minecraft:block/gold_block'
BLACK = 'minecraft:block/polished_blackstone'
VELVET = 'minecraft:block/red_wool'
GLOWING = 'minecraft:block/glowstone'
B, R = M.B, M.R

CODES = {
    'crane_head': 9600,
    'casino_marquee': 9601, 'casino_lamp': 9602, 'velvet_post': 9603, 'casino_planter': 9605,
    'gold_sconce': 9606, 'casino_banner': 9607,
}
assert 9600 <= min(CODES.values()) and max(CODES.values()) <= 9659
FOOT = {'casino_lamp': -16, 'casino_banner': -16}

# Scale and frame of the big things (as scene_props.SHAPES): the model drawn by Shape(centre, scale) shows the
# thing's own frame when its display has translation `centre`, scale `scale` and no left rotation.
SHAPES = {
    'crane_head': ((0.0, 1.65, 2.175), 4.0),
}

# The crane's head (its frame: y up from the post's foot on the ridge, z along the jib, x across it)
CRANE_REACH = 7.3           # the sheave's middle from the post's axis: the hook hangs straight down there
CRANE_ROPE_TOP = 0.25       # the rope leaves the sheave this far above the post's foot
CRANE_TAIL = 3.1            # the tail's end behind the post (its counterweight on it)
_T = math.tan(math.radians(22.5))


def crane_head(G):
    """The slewing head of the Great Crane on the crane house's north gable: a square post shod with iron, turning in
    a collar of planks on the ridge; the jib out to the sheave, hung from the post's head by an iron tie at 22.5
    degrees; behind the post the tail with a counterweight of stones in an iron strap, tied back at 45 degrees; the
    hoist rope over the sheave, back under the jib and down the post into the house; a little cap over the post's
    head. Shown at scale 4 (SHAPES)."""
    s = Shape(*SHAPES['crane_head'])
    R = CRANE_REACH
    jy0, jy1 = 0.62, 1.08                                                # the jib's underside and top
    s.box((-0.3, -1.1, -0.3), (0.3, 4.1, 0.3), TIMBER)                  # the post (its foot down in the roof)
    for y in (-0.25, 1.5, 3.25):
        s.box((-0.34, y, -0.34), (0.34, y + 0.18, 0.34), IRON)           # its iron bands
    s.box((-0.58, -0.16, -0.58), (0.58, 0.1, 0.58), DARK)               # the collar it turns in
    s.box((-0.24, jy0, -0.3), (0.24, jy1, R + 0.32), TIMBER)            # the jib
    s.box((-0.27, jy0 - 0.03, R - 0.08), (0.27, jy1 + 0.03, R + 0.38), IRON)    # its iron-shod end
    s.box((-0.2, 0.12, R - 0.32), (-0.13, jy0, R + 0.32), IRON)         # the sheave's cheeks
    s.box((0.13, 0.12, R - 0.32), (0.2, jy0, R + 0.32), IRON)
    s.box((-0.11, 0.18, R - 0.26), (0.11, 0.56, R + 0.26), DARK)        # the sheave
    s.box((-0.03, 0.18, R - 0.03), (0.03, 0.56, R + 0.03), IRON)        # its axle's boss
    # the hoist rope: off the sheave's back, under the jib to the post, down the post's face into the house
    s.box((-0.045, 0.5, 0.32), (0.045, 0.58, R - 0.22), G.ROPE)
    s.box((-0.045, -1.05, 0.31), (0.045, 0.58, 0.39), G.ROPE)
    # the tie from the post's head down to the jib's end (22.5 degrees: its run is the reach less the post)
    ty = jy1 + (R - 0.3) * _T
    length = (R - 0.3) / math.cos(math.radians(22.5))
    s.box((-0.06, ty - 0.12, 0.3), (0.06, ty, 0.3 + length), IRON, rot=(22.5, 'x', (0.0, ty, 0.3)))
    # the tail and its counterweight, tied back at 45 degrees
    tail = CRANE_TAIL
    top = jy1 + 0.62                                                     # the counterweight's top
    cz = -0.3 - (ty - top)                                               # where the 45 degree tie meets it
    s.box((-0.22, jy0, -tail), (0.22, jy1 - 0.08, -0.3), TIMBER)
    s.box((-0.44, jy1 - 0.08, cz - 0.45), (0.44, top, cz + 0.45), COBBLE)
    s.box((-0.47, jy1 + 0.1, cz - 0.48), (0.47, jy1 + 0.2, cz + 0.48), IRON)
    s.box((-0.12, top, cz - 0.12), (0.12, top + 0.08, cz + 0.12), IRON)          # the tie's eye
    s.box((-0.06, top, cz - 0.06), (0.06, top + (ty - top) * math.sqrt(2.0), cz + 0.06), IRON,
          rot=(45, 'x', (0.0, top, cz)))
    # the cap over the post's head
    s.box((-0.46, 4.1, -0.46), (0.46, 4.2, 0.46), SPRUCE)
    s.box((-0.32, 4.2, -0.32), (0.32, 4.3, 0.32), SPRUCE)
    s.box((-0.12, 4.3, -0.12), (0.12, 4.46, 0.12), IRON)
    return G.model({'t': TIMBER}, s.els, particle=TIMBER)


# ------------------------------------------------------------------------------------------- Lucky Vince's
def paint(G):
    """The casino's two painted sheets: the marquee's lettering and the house's banner."""
    cells = M._lettering(('LUCKY', "VINCE'S"))

    def marquee(x, y):
        # the upper half of a 64 px sheet: deep red velvet, gold capitals with a dark cut under them, a gold line
        # inside the frame and a row of little bulbs round it
        if y >= 32:
            return None
        if x in (0, 1, 62, 63) or y in (0, 1, 30, 31):
            return (255, 238, 172) if (x + y) % 4 == 0 else (190, 146, 50)
        if (x, y) in cells:
            return (246, 208, 98)
        if (x - 1, y - 1) in cells:
            return (58, 8, 16)
        if x in (3, 60) or y in (3, 28):
            return (172, 128, 40)
        return (124, 18, 32) if (x * 5 + y * 3) % 17 else (110, 14, 28)
    G._paint('casino_marquee', 9611, 2, marquee, size=64)

    def banner(x, y):
        # 48 x 48 texels on a cloth 15 x 44.6 px: every column of the design three texels wide (no stretching);
        # deep red in folds, a gold hem, a gold coin with the house's V, a diamond under it, a swallowtail end
        lx, ly = x // 3, y
        if ly > 40 and abs(lx - 7.5) < (ly - 40) * 0.95:
            return None                                                   # the swallowtail's notch
        if ly >= 44:
            return (214, 170, 64) if lx % 2 == 0 else (150, 110, 34)     # the fringe
        if lx in (0, 15) or ly in (0, 1):
            return (214, 170, 64)
        d = math.hypot(lx - 7.5, (ly - 17.0) / 1.0)
        if d < 5.6:
            if d > 4.6:
                return (234, 196, 86)                                     # the coin's rim
            if 12 <= ly <= 21 and abs(abs(lx - 7.5) - (21 - ly) * 0.42) < 0.75:
                return (120, 16, 28)                                      # the V
            return (204, 160, 58)
        if abs(lx - 7.5) + abs(ly - 30.0) / 1.6 < 3.0:
            return (226, 184, 76)                                         # the diamond
        if lx in (5, 10):
            return (112, 16, 28)                                          # the folds
        return (136, 22, 36)
    G._paint('casino_banner', 9612, 3, banner, size=48)


def casino_marquee(G):
    """The marquee over the casino's door: a black board, gold frame, the name in gold on red velvet, a row of bulbs
    along its foot. On a wall (its back at z 0), three blocks wide, one high (it sits under the balcony)."""
    els = [B(-16.0, 0.0, 0.0, 32.0, 16.0, 1.0, '#k')]
    t = face_box([-15.0, 1.0, 1.0], [31.0, 15.0, 1.4], '#k')
    t['faces']['south'] = {'texture': '#t', 'uv': [0, 0, 16, 8]}
    els.append(t)
    els += [B(-16.0, 14.8, 0.6, 32.0, 16.0, 2.2, '#g'), B(-16.0, 0.0, 0.6, 32.0, 1.2, 2.2, '#g'),
            B(-16.0, 1.2, 0.6, -14.8, 14.8, 2.2, '#g'), B(30.8, 1.2, 0.6, 32.0, 14.8, 2.2, '#g')]
    for i in range(9):
        x = -14.2 + i * 5.55
        els.append(B(x, 0.25, 2.2, x + 1.1, 1.0, 3.0, '#b'))
    return G.model({'k': BLACK, 't': G.NS + 'casino_marquee', 'g': GOLD, 'b': GLOWING}, els, particle=BLACK)


def casino_lamp(G):
    """A gilded lamp of three lanterns for the casino's steps: a black plinth and post with gold rings, a gilded
    crossarm, one lantern on top and one hung from each end. Three blocks tall."""
    els = [B(3.5, -16.0, 3.5, 12.5, -13.5, 12.5, '#k'), B(4.5, -13.5, 4.5, 11.5, -12.5, 11.5, '#g'),
           B(6.6, -12.5, 6.6, 9.4, 20.5, 9.4, '#k')]
    for y in (-3.0, 8.0):
        els.append(B(6.2, y, 6.2, 9.8, y + 1.2, 9.8, '#g'))
    els.append(B(0.4, 20.5, 7.2, 15.6, 21.7, 8.8, '#g'))

    def lantern(cx, y0, h):
        return [B(cx - 2.2, y0, 5.8, cx + 2.2, y0 + h, 10.2, '#l'),
                B(cx - 2.6, y0 + h, 5.4, cx + 2.6, y0 + h + 0.9, 10.6, '#g'),
                B(cx - 2.6, y0 - 0.9, 5.4, cx + 2.6, y0, 10.6, '#g'),
                B(cx - 0.6, y0 + h + 0.9, 7.4, cx + 0.6, y0 + h + 2.2, 8.6, '#g')]
    els += lantern(8.0, 22.6, 5.6)
    els += lantern(2.6, 14.0, 4.6) + [B(2.2, 19.5, 7.6, 3.0, 20.5, 8.4, '#g')]
    els += lantern(13.4, 14.0, 4.6) + [B(13.0, 19.5, 7.6, 13.8, 20.5, 8.4, '#g')]
    return G.model({'k': BLACK, 'g': GOLD, 'l': G.NS + 'lantern_glass'}, els, particle=BLACK)


def velvet_post(G):
    """A brass post (at the model's x -8: the cell before its note's) with the velvet rope hung from its head to the
    cell after its note's (the next post, or a lamp's), in a shallow swag."""
    els = [B(-11.0, 0.0, 5.0, -5.0, 0.8, 11.0, '#b'), B(-8.8, 0.8, 7.2, -7.2, 12.0, 8.8, '#b'),
           B(-9.5, 12.0, 6.5, -6.5, 14.4, 9.5, '#b'),
           B(-8.0, 9.9, 7.4, -1.9, 11.1, 8.6, '#r', R(-22.5, 'z', -8.0, 11.1, 8.0)),
           B(-2.6, 7.6, 7.4, 18.6, 8.8, 8.6, '#r'),
           B(17.9, 9.9, 7.4, 24.0, 11.1, 8.6, '#r', R(22.5, 'z', 24.0, 11.1, 8.0))]
    return G.model({'b': G.BRASS, 'r': VELVET}, els, particle=G.BRASS)


def casino_planter(G):
    """A black urn on a gilded foot with a ball of clipped box in it, for the casino's door."""
    els = [B(4.0, 0.0, 4.0, 12.0, 1.2, 12.0, '#g'), B(4.6, 1.2, 4.6, 11.4, 7.4, 11.4, '#k'),
           B(3.8, 7.4, 3.8, 12.2, 8.6, 12.2, '#g'), B(5.0, 8.0, 5.0, 11.0, 8.8, 11.0, '#d'),
           B(7.3, 8.8, 7.3, 8.7, 12.6, 8.7, '#w'), B(3.4, 12.6, 3.4, 12.6, 21.0, 12.6, '#a'),
           B(5.2, 21.0, 5.2, 10.8, 24.4, 10.8, '#a')]
    return G.model({'g': GOLD, 'k': BLACK, 'd': 'minecraft:block/rooted_dirt', 'w': TIMBER,
                    'a': 'minecraft:block/moss_block'}, els, particle=BLACK)


def gold_sconce(G):
    """A gilded wall sconce of two candles (its back on the wall at z 0)."""
    els = [B(6.0, 3.0, 0.0, 10.0, 13.0, 0.9, '#g'), B(7.0, 13.0, 0.0, 9.0, 14.6, 0.7, '#g'),
           B(3.0, 6.4, 0.9, 13.0, 7.4, 2.0, '#g'),
           B(2.4, 7.4, 0.9, 5.2, 8.2, 3.8, '#g'), B(10.8, 7.4, 0.9, 13.6, 8.2, 3.8, '#g'),
           B(3.2, 8.2, 1.8, 4.4, 11.6, 3.0, '#w'), B(11.6, 8.2, 1.8, 12.8, 11.6, 3.0, '#w'),
           B(3.45, 11.6, 2.05, 4.15, 12.8, 2.75, '#f'), B(11.85, 11.6, 2.05, 12.55, 12.8, 2.75, '#f')]
    return G.model({'g': GOLD, 'w': 'minecraft:block/white_candle', 'f': GLOWING}, els, particle=GOLD)


def casino_banner(G):
    """The house's long banner on a gilded rod (its back on the wall at z 0): deep red, a gold coin with a V, a
    swallowtail end with a fringe. Almost three blocks long."""
    els = [B(-1.5, 29.6, 0.2, 17.5, 31.0, 2.4, '#g'), B(-2.4, 29.2, 0.0, -1.2, 31.4, 2.6, '#g'),
           B(17.2, 29.2, 0.0, 18.4, 31.4, 2.6, '#g')]
    cloth = face_box([0.5, -15.0, 1.0], [15.5, 29.6, 1.5], '#c')
    cloth['faces']['south'] = {'texture': '#t', 'uv': [0, 0, 16, 16]}
    cloth['faces']['north'] = {'texture': '#t', 'uv': [16, 0, 0, 16]}
    els.append(cloth)
    return G.model({'g': GOLD, 'c': VELVET, 't': G.NS + 'casino_banner'}, els, particle=VELVET)


def build(G, built):
    """(built models, their light centres, base models); called by gen_world_props.main()."""
    paint(G)
    out = {
        'crane_head': crane_head(G),
        'casino_marquee': casino_marquee(G), 'casino_lamp': casino_lamp(G), 'velvet_post': velvet_post(G), 'casino_planter': casino_planter(G),
        'gold_sconce': gold_sconce(G), 'casino_banner': casino_banner(G),
    }
    lights = {name: [] for name in out}
    lights.update({'casino_marquee': [[8.0, 8.0, 3.0]], 'casino_lamp': [[8.0, 25.0, 8.0]],
                   'gold_sconce': [[8.0, 12.0, 2.4]]})
    return out, lights, {}
