"""The main island after Robb's walk (round islewalk, 2026-12-18): the models the walk asked for.

  - the Great Crane's slewing head: a post that turns in its bearing on the crane house's north gable, the jib with
    its sheave, the tie from the post's head, the tail with its counterweight, the cap; scenes.py turns it between
    the cog's hold and the quay (the hook hangs straight down from the sheave, nothing swings by magic)

gen_world_props.py builds them with the rest (codes 9600..9659 on minecraft:turtle_scute) and checks them with the
same rules; this file only holds their shapes and textures. Big things are drawn with scene_props.Shape (blocks of
the thing's own frame, the grain of the world's blocks at any display scale); SHAPES gives scenes.py the same
numbers.
"""
import math

from scene_props import Shape

NS = 'aetherion:item/world/'
TIMBER = 'minecraft:block/stripped_dark_oak_log'
DARK = 'minecraft:block/dark_oak_planks'
SPRUCE = 'minecraft:block/spruce_planks'
IRON = 'minecraft:block/polished_blackstone'
COBBLE = 'minecraft:block/cobblestone'

CODES = {
    'crane_head': 9600,
}
assert 9600 <= min(CODES.values()) and max(CODES.values()) <= 9659
FOOT = {}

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


def build(G, built):
    """(built models, their light centres, base models); called by gen_world_props.main()."""
    out = {
        'crane_head': crane_head(G),
    }
    lights = {name: [] for name in out}
    return out, lights, {}
