"""The main island's moving scenes and its lamps by the hour (round islelife, 2026-12-17): AetherionCore's world.scene
plays them, AetherionHub/tools/mainisle/scenes.py places them.

  - every street lamp's unlit model: the same lamp, its glass dark and sooty, no flame behind it (a street lamp is out
    by day; same item, its own code; the lit model is the lamp's own)
  - the trade cog that calls at Anker Harbour: the two halves of her hull (clinker sides, through-beams, the castles
    fore and aft, the hatch over her hold), her mast with its top and shrouds, her striped square sail set and furled,
    her pennant; the rope of the harbour crane's hook
  - the shipwright's smack in her five stages on the slip (keel, frames, planked, decked with her mast stepped,
    painted), her lug sail, the slip's blocks and ways
  - the Gullrest rowing boat with her oars out, and one oar
  - the lighthouse's turning beam (see-through, drawn full bright by the engine, never a vanilla beacon)
  - a fire in a ring of stones as it burns, burnt down to embers and gone cold (Moss's glade; no campfire block)
  - a market stall's night cover, a stook of sheaves, the carter's horse and one of its legs

gen_world_props.py builds them with the rest (codes 9500..9599 on minecraft:turtle_scute) and checks them with the
same rules; this file only holds their shapes and textures.

Things of a ship's size are drawn at a display scale of their own (SHAPES below: the scale and the point of the
thing's frame at the model's middle, so scenes.py places them by the same numbers) and cut into pieces of one block
in the world, each piece showing its texture at 16 px a block: their planks have the grain of the world's blocks
however large the model is shown (Shape). Static models, as every prop; what moves is the display that shows them.
"""
import math

import main_props as M
from gen_hub_props import box, face_box

B, R, octo, drum, lying, lying_z, tilt = M.B, M.R, M.octo, M.drum, M.lying, M.lying_z, M.tilt
sprite_x, sprite_z = M.sprite_x, M.sprite_z

NS = 'aetherion:item/world/'
DARK = 'minecraft:block/dark_oak_planks'
SPRUCE = 'minecraft:block/spruce_planks'
OAK_PLANK = 'minecraft:block/oak_planks'
BIRCH_PLANK = 'minecraft:block/birch_planks'
TIMBER = 'minecraft:block/stripped_dark_oak_log'
SPRUCE_LOG = 'minecraft:block/stripped_spruce_log'
OAK_LOG = 'minecraft:block/oak_log'
OAK_TOP = 'minecraft:block/oak_log_top'
IRON = 'minecraft:block/polished_blackstone'
COBBLE = 'minecraft:block/cobblestone'
MOSSY = 'minecraft:block/mossy_cobblestone'
FIRE = 'minecraft:block/campfire_fire'
CHAR = 'minecraft:block/coal_block'
HAY = 'minecraft:block/hay_block_side'
HAY_TOP = 'minecraft:block/hay_block_top'

# the street lamps (every lamp whose glass is lantern_glass) that get an unlit twin, in code order
LAMPS = ['lamp', 'lamp_twin', 'lamp_wall', 'lamp_low', 'lamp_quay', 'lantern_top', 'pit_lamp', 'pit_lamp_twin',
         'pit_lamp_wall', 'pit_lamp_hang', 'pit_lamp_stand', 'farm_lamp', 'farm_lamp_hang', 'farm_lamp_stand',
         'harbour_lamp', 'harbour_lamp_hang', 'harbour_lamp_stand', 'town_lamp', 'town_lamp_wall', 'town_lamp_hang',
         'lighthouse_lamp']
CODES = {name + '_unlit': 9500 + i for i, name in enumerate(LAMPS)}
CODES.update({
    'cog_bow': 9530, 'cog_stern': 9531, 'cog_mast': 9532, 'cog_sail': 9533, 'cog_sail_furled': 9534,
    'cog_pennant': 9535, 'crane_rope': 9536,
    'smack_keel': 9540, 'smack_ribs': 9541, 'smack_planked': 9542, 'smack_decked': 9543, 'smack_done': 9544,
    'smack_rig': 9545, 'slip_ways': 9546,
    'gull_boat': 9550, 'gull_oar': 9551,
    'light_beam': 9555,
    'glade_fire': 9560, 'glade_embers': 9561, 'glade_cold': 9562,
    'stall_cover': 9565,
    'field_stook': 9570,
    'cart_horse': 9575, 'horse_leg': 9576,
})
assert 9500 <= min(CODES.values()) and max(CODES.values()) <= 9599
FOOT = {}

# Scale and frame of the big things: a model drawn by Shape(centre, scale) shows the thing's own frame (blocks; the
# cog's and the smack's: x across, y up from the waterline, z forward) when its display has translation `centre`,
# scale `scale` and no left rotation. scenes.py reads these.
SHAPES = {
    'cog_bow': ((0.0, 1.2, 4.0), 3.0),
    'cog_stern': ((0.0, 1.2, -4.0), 3.0),
    'cog_mast': ((0.0, 8.5, 2.5), 5.0),
    'cog_sail': ((0.0, 9.0, 2.9), 4.0),
    'cog_sail_furled': ((0.0, 9.0, 2.9), 4.0),
    'cog_pennant': ((0.0, 15.6, 1.4), 2.0),
    'smack_keel': ((0.0, 0.6, 0.0), 3.0),
    'smack_ribs': ((0.0, 0.6, 0.0), 3.0),
    'smack_planked': ((0.0, 0.6, 0.0), 3.0),
    'smack_decked': ((0.0, 0.6, 0.0), 3.0),
    'smack_done': ((0.0, 0.6, 0.0), 3.0),
    'smack_rig': ((0.0, 3.4, 0.0), 2.5),
    'slip_ways': ((0.0, -1.2, -0.8), 3.0),
    'light_beam': ((0.0, 0.0, 0.0), 16.0),
}
COG_MAST_Z = 2.5            # the cog's mast stands this far forward of her middle (her hatch is at the middle)
COG_DECK = 1.5              # her waist deck, above the waterline
CROSS = 22.5                # the only lean a model's element may take besides 45


# ----------------------------------------------------------------------------------------------- the shape helper

class Shape:
    """Elements drawn in blocks of the thing's own frame, for a model shown at display scale `scale` whose middle
    (px 8, 8, 8) is the frame's point `centre`. Every box is cut into pieces of at most `step` blocks and every face
    of a piece shows its texture at 16 px a block, so the grain is the world's at any scale."""

    def __init__(self, centre, scale):
        self.c = centre
        self.k = 16.0 / scale
        self.els = []

    def px(self, p):
        return [round(8.0 + (p[i] - self.c[i]) * self.k, 3) for i in range(3)]

    def rot(self, angle, axis, origin):
        assert angle in (-45, -22.5, 0, 22.5, 45), angle
        return {'angle': angle, 'axis': axis, 'origin': self.px(origin)}

    def box(self, frm, to, tex, rot=None, step=1.0, shade=True, only=None):
        """A box (blocks); rot = (angle, axis, origin in blocks); only = the faces to keep."""
        frm, to = [min(frm[i], to[i]) for i in range(3)], [max(frm[i], to[i]) for i in range(3)]
        cuts = []
        for i in range(3):
            a, b = frm[i], to[i]
            n = max(1, int(math.ceil((b - a) / step - 1e-6)))
            cuts.append([(a + (b - a) * j / n, a + (b - a) * (j + 1) / n) for j in range(n)])
        r = self.rot(*rot) if rot else None
        for (x0, x1) in cuts[0]:
            for (y0, y1) in cuts[1]:
                for (z0, z1) in cuts[2]:
                    dx, dy, dz = (x1 - x0) * 16.0, (y1 - y0) * 16.0, (z1 - z0) * 16.0
                    uv = {'north': (dx, dy), 'south': (dx, dy), 'east': (dz, dy), 'west': (dz, dy),
                          'up': (dx, dz), 'down': (dx, dz)}
                    faces = {}
                    for f, (u, v) in uv.items():
                        if only is None or f in only:
                            faces[f] = {'texture': tex, 'uv': [0, 0, round(min(16.0, u), 3), round(min(16.0, v), 3)]}
                    e = {'from': self.px((x0, y0, z0)), 'to': self.px((x1, y1, z1)), 'faces': faces}
                    if r:
                        e['rotation'] = dict(r)
                    if not shade:
                        e['shade'] = False
                    self.els.append(e)

    def plane(self, frm, to, tex, uv=(0, 0, 16, 16), rot=None, faces=('up', 'down'), shade=False):
        """One flat piece whose given faces show the whole picture `uv` (a sail's cloth, a flag, the beam)."""
        e = {'from': self.px(frm), 'to': self.px(to),
             'faces': {f: {'texture': tex, 'uv': list(uv)} for f in faces}}
        if rot:
            e['rotation'] = self.rot(*rot)
        if not shade:
            e['shade'] = False
        self.els.append(e)


def mirror_x(el, cx=8.0):
    """An element mirrored across the plane x = cx (px): its rotations about y and z turn the other way."""
    e = dict(el)
    f, t = el['from'], el['to']
    e['from'] = [round(2 * cx - t[0], 3), f[1], f[2]]
    e['to'] = [round(2 * cx - f[0], 3), t[1], t[2]]
    faces = {}
    for k, v in el['faces'].items():
        faces[{'east': 'west', 'west': 'east'}.get(k, k)] = dict(v)
    e['faces'] = faces
    if 'rotation' in el:
        r = el['rotation']
        o = r['origin']
        e['rotation'] = {'angle': -r['angle'] if r['axis'] in ('y', 'z') else r['angle'], 'axis': r['axis'],
                         'origin': [round(2 * cx - o[0], 3), o[1], o[2]]}
    return e


def both_sides(shape, fn):
    """Draws fn(shape) for the starboard side (+x) and adds its mirror for the port side."""
    start = len(shape.els)
    fn(shape)
    side = shape.els[start:]
    cx = 8.0 - shape.c[0] * shape.k
    shape.els += [mirror_x(e, cx) for e in side]


def bends(x_out, end, z_b1, k_in=0.25):
    """The plan of a strake that runs straight at half-width x_out to z_b1, bends in by 22.5 degrees and then by 45
    to meet the stem (or the sternpost) at half-width k_in at z = end: [(x, z, angle, length)] of its bent pieces."""
    s1, c1 = math.sin(math.radians(CROSS)), math.cos(math.radians(CROSS))
    run = abs(end - z_b1)
    l1 = max(0.0, (run - (x_out - k_in)) / (c1 - s1))
    if l1 * s1 > x_out - k_in:
        l1 = (x_out - k_in) / s1
    sign = 1.0 if end > z_b1 else -1.0
    x1, z1 = x_out - l1 * s1, z_b1 + sign * l1 * c1
    l2 = max(0.0, (x1 - k_in)) * math.sqrt(2.0)
    return [(x_out, z_b1, CROSS, l1), (x1, z1, 45, l2)]


def half_width(x_out, end, z_b1, z, k_in=0.25):
    """How far out a strake of that plan stands at z."""
    sign = 1.0 if end > z_b1 else -1.0
    d = (z - z_b1) * sign
    if d <= 0:
        return x_out
    (xa, za, _, la), (xb, zb, _, lb) = bends(x_out, end, z_b1, k_in)
    c1 = math.cos(math.radians(CROSS))
    if d <= la * c1:
        return x_out - d * math.tan(math.radians(CROSS))
    return max(k_in, xb - (d - la * c1))


def strake(s, y0, y1, x_out, z_mid, end, z_b1, tex, thick=0.22, k_in=0.25):
    """One side's strake (+x side) from z_mid along the straight side to z_b1, then bent in to the stem or the
    sternpost at z = end (end > z_mid: forward)."""
    fwd = end > z_mid
    sign = 1.0 if fwd else -1.0
    if (z_b1 - z_mid) * sign > 0.02:
        s.box((x_out - thick, y0, min(z_mid, z_b1 + sign * 0.03)), (x_out, y1, max(z_mid, z_b1 + sign * 0.03)), tex)
    (xa, za, _, la), (xb, zb, _, lb) = bends(x_out, end, z_b1, k_in)
    if la >= 0.05:
        # the first bend, hung on its start
        z0, z1 = (za - 0.04, za + la + 0.04) if fwd else (za - la - 0.04, za + 0.04)
        s.box((xa - thick, y0, z0), (xa, y1, z1), tex, rot=(-CROSS * sign, 'y', (xa, y0, za)))
    if lb >= 0.05:
        # the second, hung on the stem's end (its box then stays inside the model's room)
        z0, z1 = (end - lb - 0.04, end) if fwd else (end, end + lb + 0.04)
        s.box((k_in - thick, y0, z0), (k_in, y1, z1), tex, rot=(-45 * sign, 'y', (k_in, y0, end)))


# ----------------------------------------------------------------------------------------------- textures

def paint(G):
    def glass_dark(x, y):
        """the lantern's pane with no flame behind it: smoky glass, the sky's grey in it, soot at the top, the
        burner's dark wick low in the middle"""
        base = G._mix((64, 66, 70), (96, 104, 114), max(0.0, 1.0 - y / 11.0) * 0.6)
        if 2 <= (x - y + 16) % 16 <= 3 and 2 <= y <= 12:
            base = G._mix(base, (150, 158, 168), 0.45)                  # a streak of light on the glass
        if y <= 2:
            base = G._mix(base, (28, 24, 20), 0.6 if y == 0 else 0.35)
        if 6 <= x <= 9 and 11 <= y <= 15:
            base = (86, 70, 44) if y >= 13 else (40, 34, 30)            # the burner and its wick
        if x in (0, 15):
            base = G._mix(base, (40, 34, 30), 0.3)
        return base
    G._paint('lantern_glass_dark', 9500, 3, glass_dark)

    def sail(x, y):
        """a trader's sailcloth: cream and red in broad stripes, the seams of its cloths, weathered toward the foot"""
        c = (224, 212, 182) if x < 10 else (168, 52, 44)
        if x in (0, 5, 10):
            c = G._mix(c, (120, 96, 70), 0.35)
        if y >= 12:
            c = G._mix(c, (150, 138, 116), (y - 11) * 0.06)
        return c
    G._paint('cog_sail', 9530, 4, sail)

    def pennant(x, y):
        """a long pennant streaming from the masthead: red, a white stripe, its tail cut in two"""
        half = abs(y - 7.5)
        width = 7.5 - x * 0.36
        if half > width:
            return None
        if x > 11 and half < 1.6:
            return None
        return (238, 232, 220) if 5.5 <= y <= 9.5 else (178, 40, 36)
    G._paint('cog_pennant', 9531, 3, pennant)

    def smack_sail(x, y):
        """a fishing smack's tanned sail: red-brown cloth, its seams, a reef band"""
        c = (150, 74, 46)
        if x % 4 == 0:
            c = G._mix(c, (96, 46, 28), 0.4)
        if y == 4:
            c = G._mix(c, (210, 180, 140), 0.5)
        return c
    G._paint('smack_sail', 9540, 5, smack_sail)

    def beam(x, y):
        """the lighthouse's beam seen across: brightest at the lens (top), its cone widening and fading away"""
        along = y / 15.0
        half = 0.16 + 0.84 * along
        across = abs(x - 7.5) / 8.0
        if across > half:
            return None
        edge = 1.0 - (across / half) ** 2
        a = int(150 * (1.0 - along) ** 1.4 * edge)
        if a < 6:
            return None
        return (255, 236, 186, a)
    G._paint('light_beam', 9555, 0, beam)

    def coat(x, y):
        """a bay draught horse's coat: warm brown with darker dapples"""
        c = (124, 78, 46)
        if (x * 3 + y * 5) % 11 == 0:
            c = (104, 64, 38)
        return c
    G._paint('horse_coat', 9575, 5, coat)
    G._paint('horse_mane', 9576, 5, lambda x, y: (36, 26, 20) if (x + y) % 3 else (54, 40, 30))
    G._paint('horse_hoof', 9577, 4, lambda x, y: (226, 214, 196) if y < 9 else (58, 52, 48))


# ----------------------------------------------------------------------------------------------- the lamps

def unlit(G, built):
    """Every street lamp's unlit twin: its own model with the glass dark (no light, see world_props.json)."""
    out = {}
    for name in LAMPS:
        lit = built[name]
        out[name + '_unlit'] = G.child(lit['elements'], G.NS + name, {'g': G.NS + 'lantern_glass_dark'})
        FOOT[name + '_unlit'] = G.FOOT.get(name, 0)
    return out


# ----------------------------------------------------------------------------------------------- the trade cog

STRAKES = 6                 # five strakes to the deck and the bulwark


def cog_plan(k, half):
    """Strake k's plan: (x_out, end, z_b1) for the bow half (1) or the stern half (-1)."""
    x_out = 1.95 + 0.17 * k
    if half > 0:
        return x_out, 6.6 + 0.26 * k, 3.8 + 0.14 * k
    return x_out, -(6.9 + 0.2 * k), -(4.4 + 0.12 * k)


def cog_width(z, half, k=STRAKES - 1):
    """The cog's half-width inside strake k at z (to lay her decks)."""
    x_out, end, zb = cog_plan(k, half)
    return half_width(x_out, end, zb, z) - 0.22


def _cog_strakes(s, half):
    """The cog's +x side: clinker strakes flaring out as they rise, bent in to the stem (half 1) or to the sternpost
    (half -1); a wale; the ends of her deck beams through her side (a cog's mark)."""
    for k in range(STRAKES):
        y0 = -1.25 + 0.62 * k
        x_out, end, zb = cog_plan(k, half)
        tex = TIMBER if k <= 1 else (SPRUCE if k < STRAKES - 1 else DARK)
        strake(s, y0, y0 + 0.70, x_out, 0.0, end, zb, tex)
    # the wale: a heavy timber along her side over the third strake; the bulwark's cap
    x3, end3, zb3 = cog_plan(3, half)
    strake(s, 0.85, 1.12, x3 + 0.14, 0.0, end3 + 0.35 * half, zb3, DARK, thick=0.2)
    x5, end5, zb5 = cog_plan(STRAKES - 1, half)
    strake(s, 2.48, 2.62, x5 + 0.08, 0.0, end5 + 0.05 * half, zb5, TIMBER, thick=0.34)
    # deck beams' ends through the side, where it runs straight
    for z in ((0.9, 2.3, 3.5) if half > 0 else (-0.8, -2.2, -3.6)):
        s.box((2.0, 1.02, z - 0.16), (2.8, 1.32, z + 0.16), TIMBER)


def _deck(s, z0, z1, y0, y1, half, tex, k=STRAKES - 1, step=0.5, hole=None):
    """A deck between z0 and z1 inside strake k, laid in strips that follow the hull's narrowing."""
    lo, hi = min(z0, z1), max(z0, z1)
    z = lo
    while z < hi - 1e-6:
        z2 = min(hi, z + step)
        far = z2 if half > 0 else z
        w = cog_width(far, half, k)
        if hole and hole[0] < z2 and z < hole[1]:
            s.box((-w, y0, z), (-hole[2], y1, z2), tex)
            s.box((hole[2], y0, z), (w, y1, z2), tex)
        else:
            s.box((-w, y0, z), (w, y1, z2), tex)
        z = z2


def _cog_half(half):
    """Half the cog: half = 1 the bow half (z 0..8, forecastle, stem), -1 the stern half (z -8..0, aftcastle,
    sternpost, rudder). Waterline y = 0, waist deck at y = 1.5, her middle (z = 0) under the hatch."""
    s = Shape(*SHAPES['cog_bow' if half > 0 else 'cog_stern'])
    both_sides(s, lambda sh: _cog_strakes(sh, half))
    # the flat bottom and the keel
    _deck(s, 0.0, 6.4 * half, -1.42, -1.22, half, TIMBER, k=0)
    s.box((-0.22, -1.62, min(0.0, 6.6 * half)), (0.22, -1.38, max(0.0, 6.6 * half)), DARK)
    # the waist deck round the hatch (x +-1.0, z +-1.35) up to the castles
    if half > 0:
        _deck(s, 0.0, 4.4, 1.35, 1.5, half, SPRUCE, k=4, hole=(0.0, 1.35, 1.0))
    else:
        _deck(s, -3.4, 0.0, 1.35, 1.5, half, SPRUCE, k=4, hole=(-1.35, 0.0, 1.0))
    # the hatch's coaming, the hold below it with her cargo in it
    zc0, zc1 = (0.0, 1.35) if half > 0 else (-1.35, 0.0)
    zend = 1.35 * half
    s.box((-1.18, 1.5, min(zend, zend + 0.18 * half)), (1.18, 1.86, max(zend, zend + 0.18 * half)), DARK)
    s.box((1.0, 1.5, zc0), (1.18, 1.86, zc1), DARK)
    s.box((-1.18, 1.5, zc0), (-1.0, 1.86, zc1), DARK)
    # (the hold's floor lies over the waterline: the bay's water stands inside every hull a display draws)
    s.box((-1.6, 0.06, zc0), (1.6, 0.2, zc1), SPRUCE)
    if half > 0:
        s.box((-0.95, 0.2, 0.1), (-0.05, 1.05, 1.0), OAK_PLANK)
        s.box((0.1, 0.2, 0.25), (0.95, 0.85, 1.15), OAK_PLANK)
    else:
        s.box((-0.85, 0.2, -1.1), (0.05, 0.9, -0.2), OAK_PLANK)
        s.box((0.15, 0.2, -0.95), (0.95, 1.2, -0.15), OAK_PLANK)
    if half > 0:
        # the mast's partners on deck; the bitts; the forecastle over the bow
        z = COG_MAST_Z
        s.box((-0.48, 1.5, z - 0.48), (0.48, 1.8, z + 0.48), DARK)
        for x in (-0.65, 0.65):
            s.box((x - 0.16, 1.5, 3.75), (x + 0.16, 2.4, 4.05), TIMBER)
        s.box((-0.85, 2.1, 3.8), (0.85, 2.28, 4.0), TIMBER)
        _deck(s, 4.4, 7.4, 2.62, 2.78, half, SPRUCE)
        w = cog_width(4.4, half) + 0.2
        s.box((-w, 2.78, 4.36), (w, 3.36, 4.52), DARK)                     # its breastwork over the waist
        for x in (-2.2, -1.1, 0.0, 1.1, 2.2):
            s.box((x - 0.1, 1.5, 4.36), (x + 0.1, 2.62, 4.52), TIMBER)
        x5, end5, zb5 = cog_plan(STRAKES - 1, half)
        both_sides(s, lambda sh: strake(sh, 2.62, 3.3, x5 + 0.02, 4.4, end5 + 0.05, max(zb5, 4.4), DARK, thick=0.18))
        both_sides(s, lambda sh: strake(sh, 3.3, 3.44, x5 + 0.06, 4.4, end5 + 0.1, max(zb5, 4.4), TIMBER, thick=0.28))
        # the stem, raked
        s.box((-0.22, -1.5, 6.45), (0.22, 2.9, 6.85), DARK, rot=(CROSS, 'x', (0.0, -1.5, 6.65)))
    else:
        # the aftcastle: its deck, its sides and rail, the bulkhead with its door to the waist
        _deck(s, -7.5, -3.4, 3.0, 3.16, half, SPRUCE)
        x5, end5, zb5 = cog_plan(STRAKES - 1, half)
        both_sides(s, lambda sh: strake(sh, 2.62, 3.95, x5 + 0.02, -3.4, end5 - 0.05, min(zb5, -3.4), DARK, thick=0.18))
        both_sides(s, lambda sh: strake(sh, 3.95, 4.1, x5 + 0.06, -3.4, end5 - 0.1, min(zb5, -3.4), TIMBER, thick=0.28))
        w = cog_width(-3.4, half) + 0.2
        s.box((-w, 1.5, -3.42), (w, 3.0, -3.26), DARK)
        s.box((-0.45, 1.5, -3.27), (0.45, 2.65, -3.18), TIMBER)            # the door
        s.box((-w, 3.16, -3.42), (w, 3.3, -3.26), TIMBER)
        s.box((-w, 3.82, -3.42), (w, 3.96, -3.26), TIMBER)
        for x in (-2.3, -1.15, 0.0, 1.15, 2.3):
            s.box((x - 0.08, 3.3, -3.4), (x + 0.08, 3.82, -3.28), TIMBER)
        # the sternpost, the rudder hung on it, its tiller into the castle
        s.box((-0.22, -1.6, -7.95), (0.22, 3.9, -7.55), DARK)
        s.box((-0.12, -1.35, -8.4), (0.12, 2.2, -7.95), TIMBER)
        s.box((-0.1, 2.9, -7.95), (0.1, 3.06, -6.4), TIMBER)
    return s


def cog_half(G, half):
    s = _cog_half(half)
    return G.model({'s': SPRUCE}, s.els, particle=SPRUCE)


def cog_mast(G):
    """Her mast: a single tree from the deck, a round top near its head, two shrouds a side, the forestay to her
    bow. Shown at scale 5."""
    s = Shape(*SHAPES['cog_mast'])
    z = COG_MAST_Z
    s.box((-0.28, 1.5, z - 0.28), (0.28, 15.3, z + 0.28), SPRUCE_LOG)
    s.box((-0.8, 12.55, z - 0.8), (0.8, 12.8, z + 0.8), SPRUCE)
    s.box((-0.86, 12.8, z - 0.86), (0.86, 13.35, z - 0.7), DARK)
    s.box((-0.86, 12.8, z + 0.7), (0.86, 13.35, z + 0.86), DARK)
    s.box((-0.86, 12.8, z - 0.7), (-0.7, 13.35, z + 0.7), DARK)
    s.box((0.7, 12.8, z - 0.7), (0.86, 13.35, z + 0.7), DARK)
    s.box((-0.36, 14.9, z - 0.36), (0.36, 15.15, z + 0.36), DARK)          # the cap at the head

    def shrouds(sh):
        for dz in (-0.5, 0.5):
            length = (2.75 - 0.32) / math.sin(math.radians(CROSS))
            sh.box((2.71, 2.6, z + dz - 0.04), (2.79, 2.6 + length, z + dz + 0.04), TIMBER,
                   rot=(CROSS, 'z', (2.75, 2.6, z + dz)))
    both_sides(s, shrouds)
    # the forestay: from the forecastle's head up to the top
    length = (12.6 - 3.3) / math.cos(math.radians(CROSS))
    zb = z + (12.6 - 3.3) * math.tan(math.radians(CROSS))
    s.box((-0.05, 3.3, zb - 0.05), (0.05, 3.3 + length, zb + 0.05), TIMBER, rot=(-CROSS, 'x', (0.0, 3.3, zb)))
    return G.model({'s': SPRUCE_LOG}, s.els, particle=SPRUCE_LOG)


def cog_sail(G, furled=False):
    """Her yard and her square sail: set (bellied forward, striped cream and red) or furled on the yard."""
    s = Shape(*SHAPES['cog_sail'])
    zy = COG_MAST_Z + 0.36
    s.box((-4.7, 12.95, zy - 0.16), (4.7, 13.27, zy + 0.16), SPRUCE_LOG)
    s.box((-0.5, 12.85, zy - 0.4), (0.5, 13.37, zy - 0.12), DARK)          # the parrel on the mast
    sail = NS + 'cog_sail'
    if furled:
        s.box((-4.3, 12.45, zy - 0.12), (4.3, 12.95, zy + 0.38), sail, step=1.5)
        for x in (-3.4, -1.7, 0.0, 1.7, 3.4):
            s.box((x - 0.07, 12.4, zy - 0.17), (x + 0.07, 13.0, zy + 0.43), NS + 'rope')
        return G.model({'s': SPRUCE_LOG}, s.els, particle=SPRUCE_LOG)
    top, foot, belly = 12.95, 4.3, 0.75
    zc = zy + 0.2 + belly
    # the middle cloth stands forward of the yard; the side cloths run back to the yard's arms
    s.box((-1.7, foot, zc - 0.04), (1.7, top - 0.35, zc + 0.04), sail, step=1.5, shade=False)
    side = (4.3 - 1.7) / math.cos(math.radians(CROSS))

    def cloth(sh):
        sh.box((1.7, foot + 0.2, zc - 0.04), (1.7 + side, top - 0.3, zc + 0.04), sail, step=1.5, shade=False,
               rot=(CROSS, 'y', (1.7, foot, zc)))
    both_sides(s, cloth)
    # the head of the sail laced to the yard; its foot's bolt rope; the sheets down to the bulwarks
    s.box((-1.7, top - 0.35, zy + 0.1), (1.7, top, zc), sail, step=1.5)
    s.box((-1.75, foot - 0.08, zc - 0.07), (1.75, foot + 0.04, zc + 0.07), NS + 'rope')
    return G.model({'s': SPRUCE_LOG}, s.els, particle=SPRUCE_LOG)


def cog_pennant(G):
    """The pennant at her masthead: a short staff and a long streaming flag."""
    s = Shape(*SHAPES['cog_pennant'])
    z = COG_MAST_Z
    s.box((-0.05, 15.15, z - 0.05), (0.05, 16.5, z + 0.05), TIMBER)
    s.plane((-0.01, 15.55, z - 3.0), (0.01, 16.35, z), NS + 'cog_pennant', uv=(16, 0, 0, 16),
            faces=('east', 'west'))
    return G.model({'s': TIMBER}, s.els, particle=TIMBER)


def crane_rope(G):
    """The harbour crane's rope: three blocks of rope hanging from y = 32 px; the engine stretches it to the hook."""
    els = []
    for y0 in (-16.0, 0.0, 16.0):
        e = box([7.4, y0, 7.4], [8.6, y0 + 16.0, 8.6], '#r')
        els.append(e)
    return G.model({'r': G.ROPE}, els, particle=G.ROPE)


# ----------------------------------------------------------------------------------------------- the smack on the slip

SMACK_STAGES = ['smack_keel', 'smack_ribs', 'smack_planked', 'smack_decked', 'smack_done']


def smack_plan(k, fwd):
    """The smack's strake k: (x_out, end, z_b1) toward her bow (fwd) or her stern."""
    x_out = 0.95 + 0.11 * k
    if fwd:
        return x_out, 3.35 + 0.08 * k, 1.2 + 0.1 * k
    return x_out, -(3.6 + 0.06 * k), -(1.5 + 0.1 * k)


def _half_beam(z):
    """the smack's half-beam inside her planking at z (her frames stand there)"""
    return half_width(*smack_plan(2, z > 0), z, k_in=0.16) - 0.1


def _smack(stage):
    s = Shape(*SHAPES['smack_keel'])
    painted = stage >= 4
    # keel, stem and sternpost (from the first day)
    s.box((-0.15, -0.85, -3.6), (0.15, -0.55, 3.5), DARK)
    s.box((-0.14, -0.7, 3.3), (0.14, 1.45, 3.6), DARK, rot=(CROSS, 'x', (0.0, -0.7, 3.45)))
    s.box((-0.14, -0.75, -3.95), (0.14, 1.3, -3.65), DARK, rot=(-CROSS, 'x', (0.0, -0.75, -3.8)))
    if stage >= 1:
        # frames: a floor across the keel and a futtock up each side, narrowing toward the ends
        z = -3.0
        while z <= 2.81:
            hb = _half_beam(z) - 0.12
            s.box((-hb, -0.55, z - 0.07), (hb, -0.4, z + 0.07), OAK_LOG)
            for sx in (-1, 1):
                x0 = sx * (hb - 0.12)
                s.box((min(x0, x0 + sx * 0.14), -0.45, z - 0.07), (max(x0, x0 + sx * 0.14), 0.95, z + 0.07), OAK_LOG)
            z += 0.6
    if stage >= 2:
        # clinker planking, the planks fresh and pale until she is painted
        lower = NS + 'boat_tar' if painted else BIRCH_PLANK
        upper = NS + 'boat_red' if painted else BIRCH_PLANK

        def side(sh):
            for k in range(4):
                y0 = -0.6 + 0.4 * k
                tex = lower if k < 3 else upper
                for fwd in (True, False):
                    x, end, zb = smack_plan(k, fwd)
                    strake(sh, y0, y0 + 0.46, x, 0.0, end, zb, tex, thick=0.12, k_in=0.16)
            rail = DARK if painted else OAK_PLANK
            strake(sh, 1.0, 1.12, 1.37, 0.0, 3.68, 1.5, rail, thick=0.18, k_in=0.16)
            strake(sh, 1.0, 1.12, 1.37, 0.0, -3.9, -1.8, rail, thick=0.18, k_in=0.16)
        both_sides(s, side)
        s.box((-0.85, -0.58, -2.6), (0.85, -0.46, 2.4), BIRCH_PLANK if not painted else NS + 'boat_tar')
    if stage >= 3:
        # half decked: a foredeck and an afterdeck, a thwart between, the mast stepped through the foredeck
        for (z0, z1) in ((1.3, 3.0), (-3.3, -1.9)):
            z = z0
            while z < z1 - 1e-6:
                z2 = min(z1, z + 0.4)
                far = z2 if z2 > 0 else z
                w = half_width(*smack_plan(3, far > 0), far, k_in=0.16) - 0.12
                s.box((-w, 0.85, z), (w, 0.97, z2), SPRUCE)
                z = z2
        s.box((-1.15, 0.55, -0.3), (1.15, 0.67, 0.1), OAK_PLANK)
        s.box((-0.12, 0.0, 1.62), (0.12, 4.6, 1.86), SPRUCE_LOG)
        s.box((-0.08, -0.4, -4.35), (0.08, 0.9, -3.95), DARK)              # her rudder
        s.box((-0.06, 0.95, -4.05), (0.06, 1.06, -3.1), TIMBER)
    tex = {'s': SPRUCE}
    return s.els, tex


def smack(G, stage):
    els, tex = _smack(stage)
    return G.model(tex, els, particle=SPRUCE)


def smack_rig(G):
    """Her lug sail on its yard, slung from her mast (the mast stands in the decked model)."""
    s = Shape(*SHAPES['smack_rig'])
    zm = 1.74
    s.box((-0.07, 4.08, zm - 2.6), (0.07, 4.22, zm + 1.0), SPRUCE_LOG)
    s.plane((-0.02, 1.15, zm - 2.5), (0.02, 4.1, zm + 0.9), NS + 'smack_sail', uv=(0, 0, 16, 16), faces=('east', 'west'))
    s.box((-0.05, 1.08, zm - 2.6), (0.05, 1.18, zm + 0.95), SPRUCE_LOG)
    return G.model({'s': SPRUCE_LOG}, s.els, particle=SPRUCE_LOG)


def slip_ways(G):
    """The shipwright's slip on the quay: three ways of squared timber running to the quay's edge (rig -z), keel
    blocks on them under the smack's keel, a shore against her bilge each side."""
    s = Shape(*SHAPES['slip_ways'])
    for x in (-2.6, 0.0, 2.6):
        s.box((x - 0.35, -1.7, -3.6), (x + 0.35, -1.45, 2.0), TIMBER)
        s.box((x - 0.3, -1.45, -0.5), (x + 0.3, -1.15, 0.5), DARK)
        s.box((x - 0.26, -1.15, -0.4), (x + 0.26, -0.85, 0.4), TIMBER)
    for sz in (-1, 1):
        for x in (-1.6, 1.6):
            z0 = sz * 1.9
            length = 1.35 / math.cos(math.radians(CROSS))
            s.box((x - 0.09, -1.45, z0 - 0.09), (x + 0.09, -1.45 + length, z0 + 0.09), SPRUCE_LOG,
                  rot=((CROSS if sz > 0 else -CROSS), 'x', (x, -1.45, z0)))
    return G.model({'s': TIMBER}, s.els, particle=TIMBER)


# ----------------------------------------------------------------------------------------------- Gullrest's boats

def gull_boat(G):
    """The Gullrest rowing boat as she goes out: her blue strake, ribs, floor and thwarts, the oars out of her (the
    engine shows them), her painter coiled. Drawn about 2.6 blocks long like boat_moored; shown at 1.5."""
    tex = dict(M.BOAT_TEX, s=M.PLANK, b=G.NS + 'boat_blue', r=G.ROPE, n=M.PLANK, c=M.LOG)
    return G.model(tex, M._hull('beached'), particle=M.PLANK)


def gull_oar(G):
    """One oar as it is worked: the loom along +x from the thole pin (the model's middle), the handle inboard, the
    blade out to x = 28 px. The engine turns it about its middle for the stroke."""
    els = M.lying(1.0, 22.0, 8.0, 8.0, 0.45, '#o', '#o')
    els += [B(22.0, 7.85, 6.6, 29.0, 8.15, 9.4, '#o'), B(1.0, 7.6, 7.6, 3.2, 8.4, 8.4, '#w')]
    return G.model({'o': M.OAK, 'w': M.DARK}, els, particle=M.OAK)


# ----------------------------------------------------------------------------------------------- the lighthouse

def light_beam(G):
    """The lighthouse's beam, both ways from the lens: two crossed sheets of light each way, widening and fading
    (the texture's alpha). Shown at scale 16 and full bright; the engine turns it."""
    s = Shape(*SHAPES['light_beam'])
    tex = NS + 'light_beam'
    for sign in (1, -1):
        z0, z1 = (0.75, 23.0) if sign > 0 else (-23.0, -0.75)
        uv = (0, 0, 16, 16) if sign > 0 else (0, 16, 16, 0)
        for lean in (45, -45):
            s.plane((-3.2, -0.01, z0), (3.2, 0.01, z1), tex, uv=uv, rot=(lean, 'z', (0.0, 0.0, 0.0)))
    return G.model({'b': tex}, s.els, particle=tex)


# ----------------------------------------------------------------------------------------------- the glade's fire

def _stones():
    els = []
    for k in range(9):
        a = k * 2 * math.pi / 9 + 0.3
        cx, cz = 8.0 + 6.2 * math.cos(a), 8.0 + 6.2 * math.sin(a)
        r = 1.5 + (k % 3) * 0.3
        els.append(B(round(cx - r, 2), 0.0, round(cz - r, 2), round(cx + r, 2), 1.9 + (k % 2) * 0.7, round(cz + r, 2),
                     '#m' if k % 3 == 1 else '#s'))
    return els


def glade_fire(G, phase):
    """A fire in a ring of stones on bare ground: 'fire' two logs burning with their flames, 'embers' the logs burnt
    to glowing embers, 'cold' ash and the charred ends of the logs."""
    els = _stones()
    els.append(B(3.4, 0.0, 3.4, 12.6, 0.5, 12.6, '#a'))
    if phase == 'fire':
        els.append(B(4.6, 0.5, 4.6, 11.4, 1.0, 11.4, '#e'))
        els += lying(3.6, 12.4, 1.8, 7.2, 0.95, '#l', '#c') + lying_z(3.8, 12.2, 8.8, 2.8, 0.85, '#l', '#c')
        els += [sprite_z(3.8, 1.0, 12.2, 13.0, 8.0, '#f'), sprite_x(3.8, 1.0, 12.2, 13.0, 8.0, '#f')]
        return G.model({'s': COBBLE, 'm': MOSSY, 'a': G.NS + 'ash', 'e': G.NS + 'embers', 'l': OAK_LOG,
                        'c': OAK_TOP, 'f': FIRE}, els, particle=COBBLE)
    if phase == 'embers':
        els += [B(4.2, 0.5, 4.6, 11.8, 1.3, 11.4, '#e'), B(5.6, 1.3, 6.0, 10.0, 1.9, 10.2, '#e')]
        els += lying(4.4, 9.0, 1.6, 7.0, 0.7, '#k', '#e') + lying_z(5.0, 11.0, 9.4, 2.2, 0.6, '#k', '#e')
        return G.model({'s': COBBLE, 'm': MOSSY, 'a': G.NS + 'ash', 'e': G.NS + 'embers', 'k': CHAR}, els,
                       particle=COBBLE)
    els += lying(4.8, 8.6, 1.1, 7.4, 0.6, '#k', '#k') + lying_z(6.0, 10.4, 9.6, 1.0, 0.5, '#k', '#k')
    return G.model({'s': COBBLE, 'm': MOSSY, 'a': G.NS + 'ash', 'k': CHAR}, els, particle=COBBLE)


# ----------------------------------------------------------------------------------------------- market, field, road

def stall_cover(G):
    """A market stall's night cover: an oiled cloth over the counter and its wares, roped down at the corners. Two
    blocks wide (x), one deep, the counter's top at y = 14 px."""
    els = [B(-7.0, 13.0, 0.5, 23.0, 19.0, 15.5, '#c'),
           B(-7.6, 9.0, 0.2, -6.9, 19.0, 15.8, '#c'), B(22.9, 9.0, 0.2, 23.6, 19.0, 15.8, '#c'),
           B(-7.0, 8.0, 15.4, 23.0, 19.0, 16.0, '#c'), B(-7.0, 8.0, 0.0, 23.0, 19.0, 0.6, '#c'),
           B(-6.0, 19.0, 2.0, 22.0, 20.2, 14.0, '#c')]
    for x in (-7.4, 22.6):
        for z in (0.0, 15.2):
            els.append(B(x, 4.0, z, x + 0.8, 9.2, z + 0.8, '#r'))
    return G.model({'c': G.NS + 'canvas_sheet', 'r': G.ROPE}, els, particle=G.NS + 'canvas_sheet')


def field_stook(G):
    """Eight sheaves of wheat stood up together to dry on the stubble, their heads leaning in, bound with straw."""
    els = []
    for k in range(8):
        a = k * math.pi / 4.0 + 0.2
        c, sn = math.cos(a), math.sin(a)
        cx, cz = 8.0 + 3.8 * c, 8.0 + 3.8 * sn
        e = B(round(cx - 1.4, 2), 0.0, round(cz - 1.4, 2), round(cx + 1.4, 2), 14.0, round(cz + 1.4, 2), '#h')
        if abs(c) >= abs(sn):
            e['rotation'] = {'angle': 22.5 if c > 0 else -22.5, 'axis': 'z', 'origin': [round(cx, 2), 0.0, round(cz, 2)]}
        else:
            e['rotation'] = {'angle': -22.5 if sn > 0 else 22.5, 'axis': 'x', 'origin': [round(cx, 2), 0.0, round(cz, 2)]}
        els.append(e)
    els += [B(5.6, 10.5, 5.6, 10.4, 17.0, 10.4, '#h'), B(6.6, 17.0, 6.6, 9.4, 18.6, 9.4, '#h'),
            B(5.3, 9.0, 5.3, 10.7, 9.8, 10.7, '#b')]
    return G.model({'h': G.NS + 'straw', 'b': G.NS + 'rope'}, els, particle=G.NS + 'straw')


def cart_horse(G):
    """The carter's draught horse without its legs (horse_leg, four of them, the engine swings them): body, neck and
    head held a little low, mane and tail, collar and hames, the traces back to the cart. Faces +z, its shoulder at
    the model's middle; shown at scale 1.4 its back stands about 1.6 blocks high."""
    els = [B(3.5, 6.0, -6.0, 12.5, 14.0, 13.0, '#c'),                      # barrel
           B(4.0, 6.6, -9.0, 12.0, 13.6, -6.0, '#c'),                      # quarters
           B(5.0, 11.0, 12.0, 11.0, 18.0, 17.0, '#c', r=R(-22.5, 'x', 8.0, 11.0, 13.0)),   # neck
           B(5.6, 15.0, 16.5, 10.4, 19.0, 24.5, '#c', r=R(22.5, 'x', 8.0, 17.0, 17.0)),    # head
           B(7.3, 14.2, 12.0, 8.7, 20.6, 16.0, '#m', r=R(-22.5, 'x', 8.0, 11.0, 13.0)),    # mane
           B(7.0, 6.0, -10.6, 9.0, 12.6, -8.8, '#m', r=R(22.5, 'x', 8.0, 12.6, -9.0)),     # tail
           B(4.4, 10.5, 11.0, 11.6, 16.2, 12.8, '#l'), B(3.8, 11.5, 11.2, 4.6, 17.6, 12.6, '#b'),
           B(11.4, 11.5, 11.2, 12.2, 17.6, 12.6, '#b'),                    # collar and hames
           B(3.2, 9.4, -6.0, 3.6, 10.0, 11.0, '#l'), B(12.4, 9.4, -6.0, 12.8, 10.0, 11.0, '#l'),  # traces
           B(3.4, 12.2, 1.0, 12.6, 13.0, 3.4, '#l')]                       # the back band
    return G.model({'c': G.NS + 'horse_coat', 'm': G.NS + 'horse_mane', 'l': M.DARK, 'b': G.NS + 'brass'}, els,
                   particle=G.NS + 'horse_coat')


def horse_leg(G):
    """One of the horse's legs hanging from its hip or shoulder at the model's middle (y 8): forearm, knee, cannon,
    the feathered fetlock and the hoof."""
    els = [B(6.6, -2.0, 6.6, 9.4, 8.4, 9.4, '#c'), B(6.9, -6.5, 6.9, 9.1, -2.0, 9.1, '#c'),
           B(6.4, -8.4, 6.4, 9.6, -6.5, 9.6, '#h')]
    return G.model({'c': G.NS + 'horse_coat', 'h': G.NS + 'horse_hoof'}, els, particle=G.NS + 'horse_coat')


# ----------------------------------------------------------------------------------------------- build

def build(G, built):
    """(built models, their light centres, base models). Called by gen_world_props.main() with the models built so
    far (the lamps' unlit twins are children of the lit ones)."""
    paint(G)
    out = unlit(G, built)
    out.update({
        'cog_bow': cog_half(G, 1), 'cog_stern': cog_half(G, -1), 'cog_mast': cog_mast(G),
        'cog_sail': cog_sail(G), 'cog_sail_furled': cog_sail(G, True), 'cog_pennant': cog_pennant(G),
        'crane_rope': crane_rope(G),
        'smack_rig': smack_rig(G), 'slip_ways': slip_ways(G),
        'gull_boat': gull_boat(G), 'gull_oar': gull_oar(G),
        'light_beam': light_beam(G),
        'glade_fire': glade_fire(G, 'fire'), 'glade_embers': glade_fire(G, 'embers'), 'glade_cold': glade_fire(G, 'cold'),
        'stall_cover': stall_cover(G), 'field_stook': field_stook(G),
        'cart_horse': cart_horse(G), 'horse_leg': horse_leg(G),
    })
    for i, name in enumerate(SMACK_STAGES):
        out[name] = smack(G, i)
    lights = {name: [] for name in out}
    lights['glade_fire'] = [[8.0, 4.0, 8.0]]
    lights['glade_embers'] = [[8.0, 2.0, 8.0]]
    return out, lights, {}
