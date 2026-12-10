"""Armour art: the 16x16 icons of every armour set and the worn textures that match them.

Robb, 2026-12-10: the armour icons were 32x32 and cel-shaded ("zu clean, zu smooth, nichts Pixeliges mehr"), and
worn armour was the vanilla layer in the icon's colours, so it looked nothing like the icon. Both come from here
now, from one drawing per piece:

* Every piece is a 16x16 template in a handful of colour ramps (the game's own size and shading: five tones a
  ramp, a dark coloured outline, light from the top left). A set is a family's templates plus its ramps.
* The worn texture (64x32, the game's armour layout) is wrapped from the same templates: the chestplate icon's
  torso is the body's front, its shoulders are the arms, the helmet icon's face is the head's front, its brow
  band runs round the head, the leggings' belt and knees and the boots' cuffs and toes sit where the icon has
  them. What the icon cannot show (backs, sides, tops) continues the rows of the front.

Writes, in AetherionItems/resourcepack:
  assets/minecraft/textures/item/<icon>.png                      the icons the live item models already name
  assets/aetherion/textures/trims/models/armor/<set>[_leggings]_aether.png      worn, 1.21.1 clients
  assets/aetherion/textures/trims/entity/humanoid[_leggings]/<set>_aether.png   worn, 1.21.2+ clients
and tools/armor_icons.txt, the icon paths build_served_pack.py copies over the live pack's.

Worn armour is still an armour trim per set (gen_armor_trims.py: data pack, atlas, armor-looks.yml); only the
pictures changed, so this is a pack-only change. A trim is drawn over the base armour, so every pixel the base
layer of the set's material has must be painted here (cover()).

Usage: python gen_armor_art.py <vanilla 1.21.1 client jar>
"""
import io
import os
import sys
import zipfile

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.normpath(os.path.join(HERE, '..', 'resourcepack'))
ICON_DIR = os.path.join(PACK, 'assets', 'minecraft', 'textures', 'item')
TRIM_OLD = os.path.join(PACK, 'assets', 'aetherion', 'textures', 'trims', 'models', 'armor')
TRIM_NEW = os.path.join(PACK, 'assets', 'aetherion', 'textures', 'trims', 'entity')
ICON_LIST = os.path.join(HERE, 'armor_icons.txt')
SUFFIX = 'aether'
PIECES = ('helmet', 'chestplate', 'leggings', 'boots')
LAYER = {'leather': 'leather', 'chainmail': 'chainmail', 'iron': 'iron', 'golden': 'gold', 'diamond': 'diamond',
         'netherite': 'netherite'}

# ---------------------------------------------------------------------------------------------------------------
# Colour ramps. A ramp is (shade, mid, light); six tones come of it: outline, deep, shade, mid, light, highlight.
# Template characters: ramp M "012345", S "Aabcde", T "Ppqrst", U "Vvwxyz", W "Ffghij"; the first of each is the
# outline. 'k' is the dark of an opening (neck, visor), '*' a white glint, '.' nothing.
# ---------------------------------------------------------------------------------------------------------------
RAMP_CHARS = {'M': '012345', 'S': 'Aabcde', 'T': 'Ppqrst', 'U': 'Vvwxyz', 'W': 'Ffghij'}
CHAR_RAMP = {ch: (ramp, tone) for ramp, chars in RAMP_CHARS.items() for tone, ch in enumerate(chars)}
HOLE = (0x1e, 0x18, 0x28)
GLINT = (0xff, 0xff, 0xff)


def rgb(h):
    return ((h >> 16) & 255, (h >> 8) & 255, h & 255)


def mix(a, b, t):
    return tuple(int(round(a[k] * (1 - t) + b[k] * t)) for k in range(3))


def tones(ramp):
    shade, mid, light = (rgb(c) for c in ramp[:3])
    outline = rgb(ramp[3]) if len(ramp) > 3 else mix(shade, (14, 8, 32), 0.66)
    return [outline, mix(shade, outline, 0.45), shade, mid, light, mix(light, (255, 255, 255), 0.5)]


def colour(ch, palette):
    if ch == 'k':
        return HOLE
    if ch == '*':
        return GLINT
    ramp, tone = CHAR_RAMP[ch]
    return palette[ramp][tone]


def shift(ch, by):
    """The same ramp, `by` tones lighter (negative: darker); never the outline, never past the highlight."""
    if ch is None or ch not in CHAR_RAMP:
        return ch
    ramp, tone = CHAR_RAMP[ch]
    return RAMP_CHARS[ramp][max(1, min(5, tone + by))]


def ramp_of(ch):
    return CHAR_RAMP[ch][0] if ch in CHAR_RAMP else None


def solid(ch):
    """A template character as worn: no outline (the deepest tone instead), nothing stays nothing."""
    if ch is None or ch == '.':
        return None
    if ch in CHAR_RAMP and CHAR_RAMP[ch][1] == 0:
        return RAMP_CHARS[CHAR_RAMP[ch][0]][1]
    return ch


def grid(rows):
    assert len(rows) == 16, len(rows)
    for i, r in enumerate(rows):
        assert len(r) == 16, (i, r, len(r))
    return [list(r) for r in rows]


def over(base, *layers):
    """Lay templates over a base; a space in a layer keeps what is under it."""
    out = [list(r) for r in base]
    for layer in layers:
        assert len(layer) == 16, len(layer)
        for y, row in enumerate(layer):
            assert len(row) == 16, (y, row, len(row))
            for x, ch in enumerate(row):
                if ch != ' ':
                    out[y][x] = ch
    return out


E = ' ' * 16
D = '.' * 16


def tr(t, frm, to):
    """The template with the characters of `frm` replaced by those of `to` (a ramp for a ramp)."""
    table = str.maketrans(frm, to)
    return [list(''.join(r).translate(table)) for r in t]


def at(row0, *rows):
    """An overlay of the given rows starting at row0."""
    return [E] * row0 + list(rows) + [E] * (16 - row0 - len(rows))


# ---------------------------------------------------------------------------------------------------------------
# Wrapping the templates onto the armour layers
# ---------------------------------------------------------------------------------------------------------------
class Layer:
    def __init__(self):
        self.c = [[None] * 64 for _ in range(32)]

    def put(self, x, y, ch):
        if ch is not None and 0 <= x < 64 and 0 <= y < 32:
            self.c[y][x] = ch

    def rect(self, x, y, rows):
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                self.put(x + i, y + j, ch)


def dominant(chars, prefer=None):
    """The most common painted character of a row (openings do not count)."""
    seen = {}
    for ch in chars:
        if ch is not None and ch != 'k':
            seen[ch] = seen.get(ch, 0) + 1
    if not seen:
        return None
    return max(sorted(seen), key=lambda ch: seen[ch])


def stripe(chars):
    """True when a row is one band of a ramp other than the plate's (a belt, a hem, a cuff)."""
    ramps = {ramp_of(ch) for ch in chars if ch is not None}
    return len(ramps) == 1 and None not in ramps and 'M' not in ramps and all(ch is not None for ch in chars)


def plain_centre(row, keep, edges=False):
    """The row as it shows on a back: mirrored, without the emblem. `keep`: as it is; `edges`: the two outer
    columns on each side stay (shoulder straps), only the middle is cleared."""
    row = list(reversed(row))
    if keep or stripe(row):
        return row
    seen = {}
    for ch in row:
        if ch is not None and ch != 'k':
            seen[ramp_of(ch)] = seen.get(ramp_of(ch), 0) + 1
    if not seen:
        return row
    ramp = max(sorted(seen, key=str), key=lambda r: seen[r])
    base = dominant([ch for ch in row if ramp_of(ch) == ramp])
    out = list(row)
    span = range(len(row) // 4, len(row) - len(row) // 4) if edges else range(len(row))
    for i in span:
        if out[i] is None:
            continue
        if out[i] == 'k' or ramp_of(out[i]) != ramp:
            out[i] = base
    return out


def main_ramp(rows):
    """The ramp most of a piece is painted in."""
    seen = {}
    for row in rows:
        for ch in row:
            r = ramp_of(ch) if ch else None
            if r:
                seen[r] = seen.get(r, 0) + 1
    return max(sorted(seen), key=lambda r: seen[r]) if seen else 'M'


def tone(ramp, n):
    return RAMP_CHARS[ramp][n]


def face_row(t, entry, cols):
    """A template row as eight worn characters; entry: a row, (row, columns) or None for an empty row."""
    if entry is None:
        return None, None
    if isinstance(entry, tuple):
        entry, cols = entry
    return entry, [solid(t[entry][c]) for c in cols]


def wrap_helmet(layer, t, spec):
    rows = spec['face_rows']
    assert len(rows) == 8
    open_face = spec.get('open_face', False)
    cols = spec.get('face_cols', list(range(4, 12)))
    front, src = [], []
    for entry in rows:
        r, row = face_row(t, entry, cols)
        if row is None:
            front.append([None] * 8)
            src.append(None)
            continue
        front.append([None if (ch == 'k' and open_face) else ch for ch in row])
        src.append(r)
    layer.rect(8, 8, front)
    main = spec.get('helmet_ramp') or main_ramp(front)
    side_rows = spec.get('side_rows', 8)   # how far down the sides and the back reach
    for i, row in enumerate(front):
        if src[i] is None or i >= side_rows:
            continue
        r = src[i]
        edge = solid(t[r][3])
        if edge in (None, 'k'):
            edge = next((ch for ch in row if ch not in (None, 'k')), None)
        if edge is None:
            continue
        if stripe(row):
            fill = row[0]
        else:
            own = [ch for ch in row if ch is not None and ramp_of(ch) == main]
            fill = dominant(own) if own else (edge if ramp_of(edge) == main else None)
        if fill is None:
            continue
        # the player's right side: its last column touches the front; the left side: its first
        layer.rect(0, 8 + i, [[shift(fill, -1)] + [fill] * 6 + [edge]])
        layer.rect(16, 8 + i, [[edge] + [fill] * 6 + [shift(fill, -1)]])
        layer.rect(24, 8 + i, [[shift(fill, -1)] + [fill] * 6 + [shift(fill, -1)]])
    # ornaments beside the dome (wings, horns, bolts): the two columns left of it, onto both sides
    for i, r in enumerate(src):
        if r is None:
            continue
        for k, c in enumerate((0, 1)):
            ch = solid(t[r][c])
            if ch is not None:
                layer.put(3 + k, 8 + i, ch)
                layer.put(16 + 4 - k, 8 + i, ch)
    # the top: the dome's first row, lighter in the middle, and what stands on the dome
    first = dominant([ch for ch in front[0] if ch and ramp_of(ch) == main]) or tone(main, 3)
    top = [[first] * 8 for _ in range(8)]
    for y in range(2, 6):
        for x in range(2, 6):
            top[y][x] = shift(first, 1)
    for x in range(8):
        top[7][x] = front[0][x] if (front[0][x] and front[0][x] != 'k') else first
        top[0][x] = shift(first, -1)
    above = {}
    if src[0] is not None:
        for r in range(src[0] - 1, -1, -1):
            for c in range(4, 12):
                raw = t[r][c]
                if raw in CHAR_RAMP and CHAR_RAMP[raw][1] != 0:
                    above.setdefault(c - 4, raw)
    crest = spec.get('crest', 'ridge')
    for x, ch in above.items():
        if crest == 'ridge' and x in (3, 4):
            for y in range(8):
                top[y][x] = ch
        elif crest == 'ring':
            top[6][x] = ch
            top[1][x] = ch
            top[x][1] = ch
            top[x][6] = ch
    for y, x, ch in spec.get('top_marks', ()):
        top[y][x] = ch
    layer.rect(8, 0, top)


def wrap_chest(layer, t, spec):
    rows = spec.get('body_rows', [2, 3, 4, 6, 7, 8, 9, 10, 11, 12])
    assert len(rows) == 10
    front = [[solid(t[r][c]) for c in range(4, 12)] for r in rows]
    main = spec.get('chest_ramp') or main_ramp(front)
    collar = tone(main, 2)
    for row in front:
        d = dominant(row) or tone(main, 3)
        for i, ch in enumerate(row):
            if ch == 'k':
                row[i] = collar
            elif ch is None:
                row[i] = d
    layer.rect(20, 20, front)
    keep = spec.get('back_keep', False)
    strap_rows = spec.get('strap_rows', 3)   # how many rows from the top keep what lies on the shoulders
    for i, row in enumerate(front):
        layer.rect(32, 20 + i, [plain_centre(row, keep, edges=i < strap_rows)])
        if stripe(row):
            side = row[0]
        else:
            own = [ch for ch in row if ramp_of(ch) == main]
            side = shift(dominant(own) or tone(main, 3), -1)
        layer.rect(16, 20 + i, [[side] * 4])
        layer.rect(28, 20 + i, [[side] * 4])
    layer.rect(20, 16, [list(front[0])] * 4)
    # arms: the shoulder of the icon, then the sleeve
    if spec.get('arm_explicit'):
        arm = [list(r) for r in spec['arm_explicit']]
        arm = [[None if ch == '.' else ch for ch in r] for r in arm]
        shoulder = 0
    else:
        arm_rows = spec.get('arm_rows', [2, 3, 4, 5])
        shoulder = len(arm_rows)
        sleeve = spec.get('sleeve', [tone(main, 2) + tone(main, 3) * 2 + tone(main, 2),
                                      tone(main, 1) + tone(main, 2) * 2 + tone(main, 1)])
        arm = [[solid(t[r][c]) for c in range(0, 4)] for r in arm_rows]
        n = 0
        while len(arm) < 6:
            arm.append(list(sleeve[n % len(sleeve)]))
            n += 1
        for srow in spec.get('long_sleeve', ()):
            arm.append([None if ch == '.' else ch for ch in srow])
    for i, row in enumerate(arm):
        if all(ch is None for ch in row):
            continue
        fill = dominant(row[1:3]) or dominant(row) or tone(main, 2)
        row = [ch if ch is not None else (shift(fill, -1) if i < shoulder else fill) for ch in row]
        layer.rect(44, 20 + i, [row])
        layer.rect(52, 20 + i, [list(reversed(row))])
        outer = row[1] if i < shoulder else row[0]
        layer.rect(40, 20 + i, [[shift(outer, -1), outer, outer, row[0]]])
        layer.rect(48, 20 + i, [[shift(row[3], -1)] * 4])
    cap = dominant(arm[0][1:3]) or dominant(arm[0]) or tone(main, 3)
    layer.rect(44, 16, [[cap, shift(cap, 1), shift(cap, 1), cap], [shift(cap, 1), shift(cap, 1), cap, cap],
                        [cap, cap, cap, cap], [arm[0][1] or cap] * 4])


def wrap_leggings(layer, t, spec):
    waist = spec.get('waist_rows', [2, 3, 4, 5, 5])
    assert len(waist) == 5
    keep = spec.get('back_keep', False)
    legs = spec.get('leg_rows', [3, 4, 5, 6, 7, 8, 9, 9, 10, 10, 11, 12])
    assert len(legs) == 12
    lcols = spec.get('leg_cols', [3, 4, 4, 5])
    leg_front = [None if r is None else [solid(t[r][c]) for c in lcols] for r in legs]
    main = spec.get('legs_ramp') or main_ramp([r for r in leg_front if r])
    plate = tone(main, 2)
    for i, r in enumerate(waist):
        row = [solid(t[r][c]) for c in range(4, 12)]
        d = dominant(row) or tone(main, 3)
        row = [d if (ch is None or ch == 'k') else ch for ch in row]
        y = 20 + 7 + i
        layer.rect(20, y, [row])
        layer.rect(32, y, [plain_centre(row, keep)])
        side = row[0] if stripe(row) else shift(d, -1)
        layer.rect(16, y, [[side] * 4])
        layer.rect(28, y, [[side] * 4])
    pads = spec.get('pad_rows', ())
    for i, r in enumerate(legs):
        if r is None:
            continue
        row = leg_front[i]
        d = dominant(row) or tone(main, 3)
        row = [d if (ch is None or ch == 'k') else ch for ch in row]
        y = 20 + i
        layer.rect(4, y, [row])
        if stripe(row) and r not in pads:
            outer = [row[0]] * 4
            inner = [shift(row[3], -1)] * 4
            back = list(reversed(row))
        elif r in pads:
            outer = [shift(plate, -1), plate, row[0] if ramp_of(row[0]) == main else plate, row[0]]
            inner = [shift(row[3], -1), plate, plate, plate]
            back = [plate, tone(main, 3), plate, plate]
        else:
            side = row[0] if ramp_of(row[0]) == main else plate
            outer = [shift(side, -1), side, side, row[0]]
            inner = [shift(row[3], -1)] * 4
            back = plain_centre(row, keep)
        layer.rect(0, y, [outer])
        layer.rect(8, y, [inner])
        layer.rect(12, y, [back])
    first = next(r for r in leg_front if r)
    layer.rect(4, 16, [[ch or tone(main, 3) for ch in first]] * 4)


def wrap_boots(layer, t, spec):
    rows = spec.get('boot_rows', [3, 4, 6, 7, 9, 10])
    assert len(rows) == 6
    toes = spec.get('toe_rows', rows[-2:])
    bcols = spec.get('boot_cols', [3, 4, 4, 5])
    fronts = [[solid(t[r][c]) for c in bcols] for r in rows]
    main = spec.get('boots_ramp') or main_ramp(fronts)
    for i, r in enumerate(rows):
        shaft = fronts[i]
        d = dominant(shaft) or tone(main, 3)
        shaft = [d if (ch is None or ch == 'k') else ch for ch in shaft]
        toe = [solid(t[r][c]) for c in (1, 2)]
        y = 26 + i
        if toe[0] is not None and toe[1] is not None and r in toes:
            front = [toe[0], toe[1], toe[1], toe[0]]
            outer = [shift(shaft[1], -1), shaft[1], toe[1], toe[0]]
            inner = [shift(toe[0], -1)] + [shift(shaft[1], -1)] * 3
            back = list(reversed(shaft))
        else:
            front = shaft
            outer = [shaft[0]] * 4 if stripe(shaft) else [shift(shaft[0], -1), shaft[0], shaft[0], shaft[0]]
            inner = [shift(shaft[3], -1)] * 4
            back = list(reversed(shaft))
        layer.rect(4, y, [front])
        layer.rect(0, y, [outer])
        layer.rect(8, y, [inner])
        layer.rect(12, y, [back])
    layer.rect(8, 16, [[tone(main, 1)] * 4] * 4)


def closed(mask):
    """The mask with its one-pixel holes filled (chain mail is a checkerboard of holes)."""
    out = [list(r) for r in mask]
    for y in range(32):
        for x in range(64):
            if mask[y][x]:
                continue
            across = 0 < x < 63 and mask[y][x - 1] and mask[y][x + 1]
            down = 0 < y < 31 and mask[y - 1][x] and mask[y + 1][x]
            if across or down:
                out[y][x] = True
    return out


def cover(layer, mask, under):
    """Paint every pixel the base armour has and the wrap left open: with what is painted next to it, or `under`."""
    mask = closed(mask)
    todo = [(x, y) for y in range(32) for x in range(64) if mask[y][x] and layer.c[y][x] is None]
    for _ in range(6):
        rest = []
        fills = []
        for x, y in todo:
            found = None
            for dx, dy in ((0, -1), (-1, 0), (1, 0), (0, 1)):
                xx, yy = x + dx, y + dy
                if 0 <= xx < 64 and 0 <= yy < 32 and layer.c[yy][xx] is not None and layer.c[yy][xx] != 'k':
                    found = layer.c[yy][xx]
                    break
            if found is None:
                rest.append((x, y))
            else:
                fills.append((x, y, found if under is None else under))
        for x, y, ch in fills:
            layer.c[y][x] = ch
        todo = rest
    for x, y in todo:
        layer.c[y][x] = under or '1'


# ---------------------------------------------------------------------------------------------------------------
# Effects on a character grid
# ---------------------------------------------------------------------------------------------------------------
def chain(cells, ramps='M'):
    """Chain mail, woven straw: every second pixel of the ramp one tone down."""
    for y, row in enumerate(cells):
        for x, ch in enumerate(row):
            if ch in CHAR_RAMP and CHAR_RAMP[ch][0] in ramps and CHAR_RAMP[ch][1] >= 2 and (x + y) % 2 == 0:
                row[x] = shift(ch, -1)


def plaid(cells, ramps='M'):
    """A checked shirt: a darker line every third column and row."""
    for y, row in enumerate(cells):
        for x, ch in enumerate(row):
            if ch in CHAR_RAMP and CHAR_RAMP[ch][0] in ramps and CHAR_RAMP[ch][1] >= 2:
                n = (x % 3 == 0) + (y % 3 == 0)
                if n:
                    row[x] = shift(ch, -n)


FX = {'chain': lambda c: chain(c, 'M'), 'weave': lambda c: chain(c, 'W'), 'plaid': lambda c: plaid(c, 'M')}


def paint(cells, palette):
    h, w = len(cells), len(cells[0])
    img = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    px = img.load()
    for y in range(h):
        for x in range(w):
            ch = cells[y][x]
            if ch is None or ch == '.':
                continue
            px[x, y] = colour(ch, palette) + (255,)
    return img


# ---------------------------------------------------------------------------------------------------------------
# The families. A family: templates per piece and how they wrap; a set: a family, its ramps, its variant.
# ---------------------------------------------------------------------------------------------------------------
FAMILIES = {}
SETS = {}


def family(name, **kw):
    FAMILIES[name] = kw


def armour_set(key, fam, mat, ramps, icons=None, variant=None, fx=()):
    """icons: the four icon file names (default <family prefix>_<piece>[_<tier>])."""
    SETS[key] = {'family': fam, 'mat': mat, 'ramps': ramps, 'icons': icons, 'variant': variant, 'fx': fx}


def icon_names(key):
    s = SETS[key]
    if s['icons']:
        return dict(zip(PIECES, s['icons']))
    base, _, tier = key.rpartition('_')
    if tier.isdigit() and base:
        return {p: '%s_%s_%s' % (base, p, tier) for p in PIECES}
    return {p: '%s_%s' % (key, p) for p in PIECES}


def templates(key):
    s = SETS[key]
    fam = FAMILIES[s['family']]
    out = {}
    for piece in PIECES:
        t = fam[piece]
        out[piece] = t(s['variant']) if callable(t) else [list(r) for r in t]
    return out


def palette(key):
    return {ramp: tones(v) for ramp, v in SETS[key]['ramps'].items()}


def icons(key):
    """{piece: 16x16 image}"""
    s = SETS[key]
    pal = palette(key)
    out = {}
    for piece, t in templates(key).items():
        cells = [list(r) for r in t]
        for fx in s['fx']:
            FX[fx](cells)
        out[piece] = paint(cells, pal)
    return out


def worn(key, masks):
    """(layer 1 image, layer 2 image) for the set; masks: {1: alpha grid, 2: alpha grid} of its base material."""
    s = SETS[key]
    fam = FAMILIES[s['family']]
    t = templates(key)
    spec = dict(fam.get('wrap', {}))
    if callable(fam.get('wrap_variant')):
        spec.update(fam['wrap_variant'](s['variant']))
    one, two = Layer(), Layer()
    wrap_chest(one, t['chestplate'], spec)
    wrap_boots(one, t['boots'], spec)
    wrap_helmet(one, t['helmet'], spec)
    wrap_leggings(two, t['leggings'], spec)
    under = spec.get('under')
    cover(one, masks[1], under)
    cover(two, masks[2], under)
    for fx in s['fx']:
        FX[fx](one.c)
        FX[fx](two.c)
    pal = palette(key)
    return paint(one.c, pal), paint(two.c, pal)


# ----------------------------------------------------------------------------------------------- shared shapes
GLINT_TOP = at(1, '              e ')
M2S, M2T, M2U, M2W = ('012345', 'Aabcde'), ('012345', 'Ppqrst'), ('012345', 'Vvwxyz'), ('012345', 'Ffghij')
T2S, T2U, T2M = ('Ppqrst', 'Aabcde'), ('Ppqrst', 'Vvwxyz'), ('Ppqrst', '012345')
S2T, S2M, S2U = ('Aabcde', 'Ppqrst'), ('Aabcde', '012345'), ('Aabcde', 'Vvwxyz')


def swap(t, *pairs):
    """Several ramp-for-ramp replacements at once."""
    frm = ''.join(p[0] for p in pairs)
    to = ''.join(p[1] for p in pairs)
    return tr(t, frm, to)


def plate_helm():
    """A closed helm: dome, brow band (S), a Y-shaped visor."""
    return grid([
        D,
        D,
        '.....000000.....',
        '...0045544300...',
        '..034554433320..',
        '..034444333220..',
        '..AdeeeddccbbA..',
        '..032kk43kk220..',
        '..032kk43kk210..',
        '..0322kkkk2210..',
        '..03322kk22110..',
        '...0320kk0210...',
        '....00000000....',
        D, D, D])


def hood_helm():
    """An open cap: dome, band (S), a round opening for the face."""
    return grid([
        D,
        D,
        '.....000000.....',
        '...0045544300...',
        '..034554433320..',
        '..034444333220..',
        '..AcdeeddcccbA..',
        '..0332kkkk2210..',
        '..032kkkkkk210..',
        '..032kkkkkk210..',
        '..032kkkkkk210..',
        '...032kkkk210...',
        '....00000000....',
        D, D, D])


def plate_chest():
    """A cuirass: round pauldrons (T), collar, hem band (S)."""
    return grid([
        D,
        '.PPPP0kkkk0PPPP.',
        'PstsrP0kk0PrsrqP',
        'PsssrP3003PrrrqP',
        'PrrrqP3443PqrqqP',
        '.PPP03443320PPP.',
        '...0344333220...',
        '...0344433220...',
        '...0334433220...',
        '...0334332220...',
        '...0333332210...',
        '...AdeddccbbA...',
        '...0322222110...',
        '....00000000....',
        D, D])


def shirt_chest():
    """A shirt: short sleeves of the body's cloth, round neck."""
    return grid([
        D,
        '.00000kkkk00000.',
        '0344430kk0333320',
        '0344443003333320',
        '0334444433333220',
        '.00034444332000.',
        '...0344443320...',
        '...0344433220...',
        '...0334433220...',
        '...0334332220...',
        '...0333332220...',
        '...0333322220...',
        '...0222222110...',
        '....00000000....',
        D, D])


def plate_legs():
    """Leggings: belt (S), knee pads (T), hems (S)."""
    return grid([
        D,
        '..000000000000..',
        '..AdeddccccbbA..',
        '..034443333220..',
        '..034433333220..',
        '..034433332220..',
        '..034300003220..',
        '..PrsrP..PrsrP..',
        '..PqrqP..PqrqP..',
        '..03430..03320..',
        '..03430..03220..',
        '..03330..03220..',
        '..AddcA..AdcbA..',
        '..00000..00000..',
        D, D])


def plate_boots():
    """Boots: cuffs (S), toe caps (T)."""
    return grid([
        D, D,
        '..00000..00000..',
        '..AdecA..AdecA..',
        '..03430..03420..',
        '..03430..03420..',
        '..03430..03320..',
        '..03330..03320..',
        '.003330..033200.',
        'Prs3330..0332srP',
        'Pqr2220..0221rqP',
        '0000000..0000000',
        D, D, D, D])


GEM = at(6, '       ss       ', '      sttr      ', '      rssq      ', '       qq       ')
CREST = at(0, '       PP       ', '      PtsP      ', '      PsrP      ', '    004sr4300   ')
WINGS = at(2, 'A              A', 'dA            Ad', 'cd            dc', 'Ac            cA', ' A            A ')
RIVETS = at(7, '     5    4     ', E, '     4    3     ')
CROSS = at(6, '     5    5     ', '      5  5      ', '       55       ', '      5  2      ', '     5    2     ')
BRACERS = ['....', '....', '....', 'abba', 'bddb', 'bccb']


# ----------------------------------------------------------------------------------------------- combat
def combat_helmet(v):
    t = plate_helm()
    if 'crest' in v:
        t = over(t, CREST)
    if 'wings' in v:
        t = over(t, WINGS)
    if 'browgem' in v:
        t = over(t, at(5, '       st       ', '       rs       '))
    if 'glint' in v:
        t = over(t, GLINT_TOP)
    return t


def combat_chest(v):
    t = plate_chest()
    if 'trim' in v:          # pauldrons in the trim's colour, the accent kept for the gem
        t = swap(t, T2S)
    if 'gem' in v:
        t = over(t, GEM)
    if 'cross' in v:
        t = over(t, CROSS)
    if 'rivets' in v:
        t = over(t, RIVETS)
    if 'chainline' in v:     # a chain from the shoulder to the hip
        t = over(t, at(5, '          b     ', '         b      ', E, E, '      b         ', '     b          '))
    return t


def combat_legs(v):
    t = plate_legs()
    if 'trim' in v:
        t = swap(t, T2S)
    if 'beltgem' in v:
        t = over(t, at(2, '       st       ', '       rq       '))
    return t


def combat_boots(v):
    t = plate_boots()
    if 'trim' in v:
        t = swap(t, T2S)
    if 'cuffgem' in v:
        t = over(t, at(3, '    st    st    '))
    if 'fins' in v:
        t = over(t, at(1, ' A            A ', ' dA          Ad ', '  d          d  '))
    return t


family('combat', helmet=combat_helmet, chestplate=combat_chest, leggings=combat_legs, boots=combat_boots,
       wrap={'face_rows': [4, 5, 6, 7, 8, 9, 10, 11], 'pad_rows': (7, 8)},
       wrap_variant=lambda v: {'long_sleeve': BRACERS} if 'bracers' in v else {})

RED = (0x7a1f2a, 0xa8323a, 0xd0575a)
GOLD = (0xac7501, 0xe2b13c, 0xedca74)
BROWN = (0x5f301d, 0x7a4a32, 0xa07d6a)
STEEL = (0x585468, 0x7e7b8c, 0xb6bdc7)
armour_set('combat', 'combat', 'chainmail',
           {'M': (0x686e7b, 0x9aa1ae, 0xb6bdc7), 'S': STEEL, 'T': RED}, variant=('rivets',), fx=('chain',))
armour_set('combat_2', 'combat', 'iron',
           {'M': (0x5789a9, 0x8fc6e6, 0xabdaf1), 'S': (0x6c717c, 0x999eab, 0xc9cfdc), 'T': (0x6c717c, 0x999eab, 0xc9cfdc)},
           variant=('cross',))
armour_set('combat_3', 'combat', 'diamond',
           {'M': (0x6b4ca6, 0x9a7ad8, 0xbaa0ed), 'S': (0x6f2bb3, 0x9b59e0, 0xc087fa), 'T': (0x6f2bb3, 0x9b59e0, 0xc087fa)},
           variant=('gem', 'crest', 'bracers'))
armour_set('combat_4', 'combat', 'netherite',
           {'M': (0x35262d, 0x4a3a40, 0x76686c), 'S': (0xb95a14, 0xf08a2c, 0xfcc588), 'T': (0xb95a14, 0xf08a2c, 0xfcc588)},
           variant=('gem', 'crest', 'glint', 'bracers'))
armour_set('combat_5', 'combat', 'netherite',
           {'M': (0xcba85f, 0xf4dc8e, 0xfbedbc), 'S': GOLD, 'T': RED},
           variant=('gem', 'crest', 'wings', 'glint', 'bracers'))
# The dungeon relics: dark plate, a glowing stone on every piece, a chain across the chest.
for _tier, _glow in (('t2', (0x6f2bb3, 0xb98af0, 0xecd9ff)), ('t3', (0xb95a14, 0xf5a040, 0xffe0a8))):
    armour_set('dungeon_%s_relic' % _tier, 'combat', 'leather',
               {'M': (0x484150, 0x6a6272, 0x8d8491), 'S': (0x3e3a4d, 0x585468, 0x7e7b8c), 'T': _glow},
               variant=('trim', 'gem', 'browgem', 'beltgem', 'cuffgem', 'chainline'))
armour_set('aetherion', 'combat', 'netherite',
           {'M': (0x9996ad, 0xc8c4dc, 0xdfe0f1), 'S': (0x705a9f, 0x9d86cf, 0xbca8e4), 'T': (0x2b8fb0, 0x6fd3e8, 0xd6f6ff)},
           variant=('trim', 'gem', 'browgem', 'wings', 'glint', 'fins', 'bracers'))


# ----------------------------------------------------------------------------------------------- simple
def simple_helmet(v):
    return hood_helm()


family('simple', helmet=simple_helmet,
       chestplate=lambda v: over(swap(plate_chest(), T2S), at(11, '   A2c2c2c2cA   ')),
       leggings=lambda v: swap(plate_legs(), T2S), boots=lambda v: swap(plate_boots(), T2S),
       wrap={'face_rows': [4, 5, 6, 7, 8, 9, 10, 11], 'open_face': True, 'pad_rows': (7, 8)})
armour_set('simple', 'simple', 'leather', {'M': BROWN, 'S': (0x4a2f3a, 0x6a525c, 0x8b787f)})


# ----------------------------------------------------------------------------------------------- mining
def mining_helmet(v):
    t = grid([
        D, D, D,
        '.....000000.....',
        '...0045544300...',
        '..034554433320..',
        '..0344wxxw3320..',
        '..0344wstw3320..',
        '..0334wrsw3220..',
        'AcdeeddddccccbbA',
        '.AAAAAAAAAAAAAA.',
        D, D, D, D, D])
    if 'glint' in v:
        t = over(t, GLINT_TOP)
    return t


def mining_chest(v):
    t = grid([
        D,
        '.00000kkkk00000.',
        '0344430kk0333320',
        '0344w430033w3320',
        '03344w4433w33220',
        '.00034w43w32000.',
        '...0344de3320...',
        '...0334dc3220...',
        '...033w33w220...',
        '...03w3333w20...',
        '...0w333322w0...',
        '...AcddccbbbA...',
        '...0322222110...',
        '....00000000....',
        D, D])
    if 'pauldrons' in v:
        t = over(t, at(1, ' VVVV      VVVV ', 'VxyxwV    VwxxwV', 'VxxxwV    VwxwwV', 'VwwwvV    VvwvvV',
                       ' VVV        VVV '))
    if 'rivets' in v:
        t = over(t, at(6, '    5      4    ', E, E, E, E))
    return t


def mining_legs(v):
    t = grid([
        D,
        '..000000000000..',
        '..AcddccccccbA..',
        '..0xw443333xw0..',
        '..0wv443333wv0..',
        '..034433332220..',
        '..034300003220..',
        '..VxyxV..VxyxV..',
        '..VwxwV..VwxwV..',
        '..03430..03320..',
        '..03430..03220..',
        '..03330..03220..',
        '..AdccA..AccbA..',
        '..00000..00000..',
        D, D])
    if 'plain' in v:
        t = over(t, at(3, '   34      32   ', '   34      32   '))
    return t


def mining_boots(v):
    t = swap(plate_boots(), T2S)
    if 'leather_toe' in v:
        t = swap(plate_boots(), T2U)
    return t


family('mining', helmet=mining_helmet, chestplate=mining_chest, leggings=mining_legs, boots=mining_boots,
       wrap={'face_rows': [6, 7, 8, 9, None, None, None, None], 'pad_rows': (7, 8), 'back_keep': True,
             'body_rows': [2, 3, 4, 5, 6, 7, 8, 9, 10, 11], 'crest': 'none'})
for _key, _mat, _m, _s, _lamp, _v in (
        ('mining', 'chainmail', (0x686e7b, 0x9aa1ae, 0xb6bdc7), STEEL, (0xd09a20, 0xffcf4a, 0xfff0b0), ()),
        ('mining_2', 'iron', (0x5789a9, 0x8fc6e6, 0xabdaf1), (0x6c717c, 0x999eab, 0xc9cfdc), (0x5fb5d8, 0xa0e4f8, 0xe6faff), ()),
        ('mining_3', 'diamond', (0x6b4ca6, 0x9a7ad8, 0xbaa0ed), (0x6f2bb3, 0x9b59e0, 0xc087fa), (0xb48ae8, 0xe3c7fb, 0xf7eeff),
         ('pauldrons',)),
        ('mining_4', 'netherite', (0x35262d, 0x4a3a40, 0x76686c), (0x3e3a4d, 0x585468, 0x7e7b8c), (0xe8a868, 0xfdd5ad, 0xfff0e0),
         ('pauldrons', 'glint')),
        ('mining_5', 'netherite', (0xcba85f, 0xf4dc8e, 0xfbedbc), GOLD, (0xd09a20, 0xffcf4a, 0xfff0b0),
         ('pauldrons', 'glint'))):
    armour_set(_key, 'mining', _mat, {'M': _m, 'S': _s, 'T': _lamp, 'U': BROWN}, variant=_v)


# ----------------------------------------------------------------------------------------------- ironhide
def ironhide_helmet(v):
    return grid([
        D,
        '.......VV.......',
        '.....00xw00.....',
        '...0044444300...',
        '..034454433320..',
        '..034444333220..',
        '..AcdddccccbbA..',
        '..034443333220..',
        '..03kkkkkkkk20..',
        '..034443333220..',
        '..035443353210..',
        '...0333322210...',
        '....00000000....',
        D, D, D])


family('ironhide', helmet=ironhide_helmet, chestplate=lambda v: mining_chest(('pauldrons', 'rivets')),
       leggings=lambda v: over(mining_legs(('plain',)), at(4, '    5      4    ', E, E, E, E, E, '    4      3    ')),
       boots=lambda v: over(swap(plate_boots(), T2U), at(5, '    5      4    ', E, '     4    3     ')),
       wrap={'face_rows': [4, 5, 6, 7, 8, 9, 10, 11], 'pad_rows': (7, 8), 'back_keep': True,
             'body_rows': [2, 3, 4, 5, 6, 7, 8, 9, 10, 11]})
armour_set('ironhide', 'ironhide', 'iron',
           {'M': (0x605d6d, 0x8a8798, 0xa9a8b6), 'S': (0x393745, 0x585468, 0x7e7b8c), 'U': (0x8a5226, 0xc07c45, 0xe0a570)})


# ----------------------------------------------------------------------------------------------- farming
def farming_helmet(v):
    return grid([
        D, D, D,
        '......FFFF......',
        '....FFhiihFF....',
        '....FhiihhgF....',
        '....PrsssrqP....',
        '.FFFhhiihhhgFFF.',
        'FhiiiihhhhhhgggF',
        '.FFggggggggggFF.',
        '...FFFFFFFFFF...',
        D, D, D, D, D])


def farming_chest(v):
    return grid([
        D,
        '.00000kkkk00000.',
        '03344x0kk0x33320',
        '03344x3003x33320',
        '03344x3443w33220',
        '.0003x3433w2000.',
        '...03xyyxxw20...',
        '...03xyihxw20...',
        '...03xxhgxw20...',
        '...0xxyxxxww0...',
        '...0xxxxxwww0...',
        '...0wxxxwwwv0...',
        '...VwwwwwvvvV...',
        '....VVVVVVVV....',
        D, D])


def farming_legs(v):
    return grid([
        D,
        '..AAAAAAAAAAAA..',
        '..AcddccccccbA..',
        '..VxyyxxxxxwwV..',
        '..VxyxxxxxxwwV..',
        '..VxyxxxxxwwwV..',
        '..VxyxVVVVxwwV..',
        '..Vx43V..Vx43V..',
        '..Vx32V..Vx32V..',
        '..VxyxV..VxwwV..',
        '..VxyxV..VxwwV..',
        '..VxxxV..VwwwV..',
        '..AcdcA..AccbA..',
        '..AAAAA..AAAAA..',
        D, D])


def farming_boots(v):
    t = swap(plate_boots(), M2S)
    return over(t, at(4, '    e      e    ', '     e    e     ', '    e      e    ', '     e    e     '))


family('farming', helmet=farming_helmet, chestplate=farming_chest, leggings=farming_legs, boots=farming_boots,
       wrap={'face_rows': [(4, [4, 5, 6, 7, 8, 9, 10, 11]), (5, [5, 5, 6, 7, 8, 9, 10, 10]), (6, [4, 5, 6, 7, 8, 9, 10, 11]),
                           (8, [2, 4, 6, 7, 8, 9, 11, 13]), None, None, None, None],
             'face_cols': [5, 5, 6, 7, 8, 9, 10, 10], 'pad_rows': (7, 8), 'crest': 'none', 'helmet_ramp': 'W',
             'body_rows': [2, 3, 4, 5, 6, 7, 8, 9, 10, 11], 'chest_ramp': 'M', 'sleeve': ['3443', '2332'],
             'strap_rows': 4,
             'legs_ramp': 'U'})
STRAW = (0xb48831, 0xd9b45c, 0xedd499)
for _key, _pants, _band in (
        ('farming', (0x254275, 0x3f5f94, 0x698ab4), (0x901a35, 0xb8424a, 0xe18a85)),
        ('farming_2', (0x4878a2, 0x78acd8, 0x96c4e5), (0x679fb9, 0x9fdcf4, 0xc3effd)),
        ('farming_3', (0x4b3085, 0x6a50a8, 0x937ec7), (0x734eb1, 0xa07ae0, 0xceb2fc)),
        ('farming_4', (0x2d2026, 0x3e3036, 0x6a5d61), (0xb95a14, 0xf08a2c, 0xfcc588)),
        ('farming_5', (0x8e7651, 0xb9a57c, 0xe6d6aa), (0xbf8606, 0xf2c440, 0xfde290))):
    armour_set(_key, 'farming', 'leather',
               {'M': (0x901a35, 0xb8424a, 0xe18a85), 'S': BROWN, 'T': _band, 'U': _pants, 'W': STRAW},
               fx=('plaid', 'weave'))


# ----------------------------------------------------------------------------------------------- fishing
def fishing_helmet(v):
    return grid([
        D, D,
        '......0000......',
        '....00455400....',
        '....04455430....',
        '....04444330....',
        '....PrssrrqP....',
        '..003444433300..',
        '.03444433333220.',
        '0332V......V2220',
        '0320.V....V.0220',
        '.00...VVVV...00.',
        D, D, D, D])


def fishing_chest(v):
    return over(shirt_chest(), at(6, '     ss   w     ', '     rsr        ', '          w     ', E,
                                  '          w     '))


def fishing_legs(v):
    return grid([
        '....r......r....',
        '....r......r....',
        '..PrssrrrrrrqP..',
        '..AcddcccccbbA..',
        '..AcdccccccbbA..',
        '..AcdcccccbbbA..',
        '..AcdcAAAAcbbA..',
        '..AcdcA..AcbbA..',
        '..AcdcA..AcbbA..',
        '..AcdcA..AcbbA..',
        '..AcdcA..AcbbA..',
        '..AccbA..AcbbA..',
        '..AbbaA..AbaaA..',
        '..AAAAA..AAAAA..',
        D, D])


def fishing_boots(v):
    t = swap(plate_boots(), ('012345Aabcde', 'AabcdePpqrst'), T2S)
    return over(t, at(10, 'PqqqqqP  PqqqqqP'))


family('fishing', helmet=fishing_helmet, chestplate=fishing_chest, leggings=fishing_legs, boots=fishing_boots,
       wrap={'face_rows': [(4, [5, 5, 6, 7, 8, 9, 10, 10]), (5, [5, 5, 6, 7, 8, 9, 10, 10]),
                           (6, [4, 5, 6, 7, 8, 9, 10, 11]), 8, 9, 10, None, None],
             'crest': 'none', 'helmet_ramp': 'M', 'body_rows': [2, 3, 4, 5, 6, 7, 8, 9, 10, 12],
             'waist_rows': [2, 3, 4, 5, 5], 'leg_rows': [3, 4, 5, 6, 7, 8, 9, 9, 10, 11, 12, 12]})
WADERS = (0x183448, 0x2c4a5e, 0x5a7584)
for _key, _m, _t in (
        ('fishing', (0xc38d12, 0xe8b830, 0xf7d987), (0x0f6a80, 0x16869f, 0x5cc2d6)),
        ('fishing_2', (0x9db4c1, 0xcde6f2, 0xe0f2f9), (0x4d7e96, 0x679fb9, 0x9fdcf4)),
        ('fishing_3', (0x9a78d8, 0xb99dec, 0xd8c4fa), (0x5a3a92, 0x734eb1, 0xa07ae0)),
        ('fishing_4', (0x8a2e22, 0xae6153, 0xd09386), (0xb95a14, 0xf08a2c, 0xfcc588)),
        ('fishing_5', (0xc8b58c, 0xf6e8bc, 0xfcf3d4), (0xbf8606, 0xf2c440, 0xfde290))):
    armour_set(_key, 'fishing', 'leather', {'M': _m, 'S': WADERS, 'T': _t, 'U': (0x0a0d1a, 0x183448, 0x2c4a5e)})


# ----------------------------------------------------------------------------------------------- foraging
def foraging_helmet(v):
    return over(hood_helm(), at(0, '      s  s      ', '    s r  r s    ', '    r000000r    '))


def foraging_chest(v):
    return over(plate_chest(), at(3, '      s00s      ', E, E, '    3cddccb2    ', '    33433322    ',
                                  '    3cddccb2    ', '    33433222    ', '    3cddccb2    ',
                                  '   0333322210   ', '   0322222110   '))


def foraging_legs(v):
    return grid([
        D,
        '..AAAAAAAAAAAA..',
        '..AcddccccccbA..',
        '..034443333220..',
        '..AcddccccccbA..',
        '..AcdcccccbbbA..',
        '..AcdcAAAAcbbA..',
        '..AcsrA..AsrbA..',
        '..AcrqA..ArqbA..',
        '..AcdcA..AcbbA..',
        '..AcdcA..AcbbA..',
        '..AccbA..AcbbA..',
        '..AbbaA..AbaaA..',
        '..AAAAA..AAAAA..',
        D, D])


def foraging_boots(v):
    t = swap(plate_boots(), ('012345Aabcde', 'AabcdePpqrst'))
    return over(t, at(3, '   sts    sts   '))


family('foraging', helmet=foraging_helmet, chestplate=foraging_chest, leggings=foraging_legs, boots=foraging_boots,
       wrap={'face_rows': [4, 5, 6, 7, 8, 9, 10, 11], 'open_face': True, 'pad_rows': (7, 8), 'crest': 'ring',
             'waist_rows': [2, 3, 3, 4, 5]})
FBROWN = (0x512e1f, 0x6a4a32, 0x8b705c)
for _key, _m, _t in (
        ('foraging', (0x005720, 0x3f7a3a, 0x729a62), (0x3f7a3a, 0x6cc04a, 0xaedb85)),
        ('foraging_2', (0x41898a, 0x7ec6c2, 0x9ed7d3), (0x5cb0cc, 0x9fdcf4, 0xc3effd)),
        ('foraging_3', (0x4a2b7a, 0x6a4a9c, 0x9178bc), (0x7a55c0, 0xa07ae0, 0xceb2fc)),
        ('foraging_4', (0x813108, 0xa8582c, 0xc3825d), (0xb95a14, 0xf08a2c, 0xfcc588)),
        ('foraging_5', (0x98780b, 0xc9b648, 0xdacc79), (0xbf8606, 0xf2c440, 0xfde290))):
    armour_set(_key, 'foraging', 'leather', {'M': _m, 'S': FBROWN, 'T': _t})


# ----------------------------------------------------------------------------------------------- catcher
def catcher_helmet(v):
    return over(hood_helm(), at(6, '  AsrdeddccsrA  '))


def catcher_chest(v):
    return over(shirt_chest(), at(3, '     ed00dc     ', '       dc       ', E, '       sr       ', '       ed       ', E, E,
                                  E, '   PrssrrrqqP   '))


def catcher_legs(v):
    return grid([
        D,
        '..AAAAAAAAAAAA..',
        '..AdeeddddccbA..',
        '..034443333220..',
        '..0ed433333dc0..',
        '..0dc433332cb0..',
        '..034300003220..',
        '..03430..03320..',
        '..03430..03320..',
        '..03430..03220..',
        '..03430..03220..',
        '..03330..03220..',
        '..AddcA..AdcbA..',
        '..AAAAA..AAAAA..',
        D, D])


family('catcher', helmet=catcher_helmet, chestplate=catcher_chest, leggings=catcher_legs,
       boots=lambda v: swap(plate_boots(), T2S),
       wrap={'face_rows': [4, 5, 6, 7, 8, 9, 10, 11], 'open_face': True, 'crest': 'none',
             'body_rows': [2, 3, 4, 5, 6, 7, 8, 10, 11, 12]})
WHITE = (0x87838a, 0xb8b3bb, 0xece6ee)
for _key, _m in (('catcher', (0x086862, 0x2f9a8a, 0x6ab6a6)), ('catcher_2', (0x4167a2, 0x6f9ad8, 0x8eb8e8)),
                 ('catcher_3', (0x986615, 0xc59018, 0xe8c050))):
    armour_set(_key, 'catcher', 'golden', {'M': _m, 'S': WHITE, 'T': (0x8a1c2a, 0xc8323e, 0xe7706b)})


# ----------------------------------------------------------------------------------------------- diving
def diving_helmet(v):
    return grid([
        D, D,
        '.....000000.....',
        '...0044554300...',
        '..034554433320..',
        '..0344PPPP3220..',
        'Ps034PsttrP320sP',
        'Pr034PrssqP320rP',
        '..0344PPPP2220..',
        '..034443332220..',
        '...0033322200...',
        '..034444333220..',
        '..000000000000..',
        D, D, D])


def diving_chest(v):
    return grid([
        D,
        '.AAA00000000AAA.',
        'Acdd04454430cbbA',
        'Acdd03535320cbbA',
        'Abccd000000ccbbA',
        '.AAAcddddccbAAA.',
        '...AcddddccbA...',
        '...AcdddcccbA...',
        '...AcddccccbA...',
        '...AccdcccbbA...',
        '...AcccccbbbA...',
        '...0344433320...',
        '...AbbbbbbaaA...',
        '....AAAAAAAA....',
        D, D])


family('diving', helmet=diving_helmet, chestplate=diving_chest,
       leggings=lambda v: swap(plate_legs(), ('012345Aabcde', 'Aabcde012345'), T2M),
       boots=lambda v: swap(plate_boots(), ('012345Aabcde', 'Aabcde012345'), T2M),
       wrap={'face_rows': [4, 5, 6, 7, 8, 9, 10, 11], 'pad_rows': (7, 8), 'crest': 'none',
             'body_rows': [2, 3, 4, 5, 6, 7, 8, 9, 11, 12], 'chest_ramp': 'S'})
armour_set('diving', 'diving', 'leather',
           {'M': (0x9b6a08, 0xc9a24a, 0xdabc79), 'S': (0x77543c, 0x987959, 0xb8a07a), 'T': (0x2a6a8c, 0x67acc4, 0xb8e4f2)})


# ----------------------------------------------------------------------------------------------- helios
def helios_helmet(v):
    t = over(plate_helm(), at(0, '    d d  d d    ', '    c0c00c0c    '))
    return over(t, at(7, '   c        c   ', '   c        c   ', '   c        c   ', '   c        c   '))


family('helios', helmet=helios_helmet,
       chestplate=lambda v: over(tr(plate_chest(), 'P', 'b'), at(5, '      c  c      ', '       cc       ', '      cdec      ',
                                                                '      bcdb      ', '       bb       ')),
       leggings=lambda v: over(plate_legs(), at(7, '  crsrc  crsrc  ', '  bqrqb  bqrqb  ')),
       boots=lambda v: over(plate_boots(), at(1, 'd              d', 'cA            Ac', ' c            c ')),
       wrap={'face_rows': [4, 5, 6, 7, 8, 9, 10, 11], 'pad_rows': (), 'crest': 'ring',
             'long_sleeve': BRACERS})
armour_set('helios', 'helios', 'netherite',
           {'M': (0xc1b09f, 0xefe4cf, 0xf8f1e2), 'S': GOLD, 'T': (0xc8754f, 0xf0a07a, 0xffd0b0)},
           icons=('helios_crown', 'helios_heartplate', 'helios_orbit_greaves', 'helios_dawn_treads'))


# ----------------------------------------------------------------------------------------------- hollow sun
def hollow_helmet(v):
    return grid([
        D,
        '....d.d..d.d....',
        '....c0c00c0c....',
        '...0034444300...',
        '..034443333220..',
        'd.034443332220.d',
        'AdcdeedddccccbdA',
        '..032222222110..',
        '..03yzzzzzzy10..',
        '..032222221110..',
        '..032k22k21110..',
        '...0222111110...',
        '....00000000....',
        D, D, D])


family('hollow_sun', helmet=hollow_helmet,
       chestplate=lambda v: over(tr(plate_chest(), 'P', 'b'), at(4, '      c  c      ', '       cc       ', '      cddc      ',
                                                                '     cdyzdb     ', '     cdyydb     ', '      bccb      ')),
       leggings=lambda v: over(swap(plate_legs(), ('012345', 'Ppqrst'), ('Ppqrst', 'Aabcde')),
                               at(9, '    y      y    ', E, '     y    y     ')),
       boots=lambda v: over(plate_boots(), at(11, 'Abbbbbb  bbbbbbA')),
       wrap={'face_rows': [4, 5, 6, 7, 8, 9, 10, 11], 'pad_rows': (7, 8), 'crest': 'ring',
             'long_sleeve': BRACERS})
armour_set('hollow_sun', 'hollow_sun', 'netherite',
           {'M': (0x381724, 0x4a2630, 0x79585e), 'S': GOLD, 'T': (0x95072e, 0xc8323e, 0xe7706b),
            'U': (0xc2571a, 0xfba76e, 0xffd9b0)})


# ----------------------------------------------------------------------------------------------- seraphine
def seraphine_helmet(v):
    return grid([
        '.....cddddc.....',
        '....c......c....',
        '.....cccccc.....',
        '...PPPPPPPPPP...',
        '..PssttttsssrP..',
        '..Ps03444430rP..',
        '..Ps03455430rP..',
        '..Ps03g44g30rP..',
        '..Ps03444430rP..',
        '..Ps0344g320rP..',
        '..Pss033220srP..',
        '.PsssstsssrrrrP.',
        '.PPPPPPPPPPPPPP.',
        D, D, D])


def seraphine_chest(v):
    return grid([
        D,
        '....c......c....',
        '....d......d....',
        '...0d0....0d0...',
        '...0440xx0430...',
        '...0454c44330...',
        '...04544c4330...',
        '....044c4320....',
        '....0434c320....',
        '...0444c43320...',
        '...04434c3220...',
        '...AcddddccbA...',
        '....AAAAAAAA....',
        D, D, D])


def seraphine_legs(v):
    return grid([
        D, D,
        '.....AAAAAA.....',
        '....AcdxxdcA....',
        '....04544430....',
        '...0454344320...',
        '..045434434320..',
        '..045434434320..',
        '.04543443443320.',
        '.04543443443320.',
        '0454344344343320',
        '0454344344343220',
        'AcddcddcddcdccbA',
        'AAAAAAAAAAAAAAAA',
        D, D])


def seraphine_boots(v):
    return grid([
        D, D,
        '..00000..00000..',
        '..0x4x0..0x4x0..',
        '..04x40..04x30..',
        '..0x4x0..0x4x0..',
        '..04x40..04x30..',
        '..0x4x0..0x3x0..',
        '..03430..03420..',
        '..03430..03320..',
        '..0cdc0..0dcb0..',
        '..00000..00000..',
        D, D, D, D])


family('seraphine', helmet=seraphine_helmet, chestplate=seraphine_chest, leggings=seraphine_legs,
       boots=seraphine_boots,
       wrap={'face_rows': [4, 5, 6, 7, 8, 9, 10, 11], 'crest': 'ring', 'helmet_ramp': 'T',
             'body_rows': [3, 4, 5, 6, 7, 8, 9, 10, 11, 11], 'chest_ramp': 'M',
             'arm_explicit': ['4543', '4433', '3443', '3332', 'cddc', 'bccb'],
             'waist_rows': [3, 4, 5, 6, 7], 'leg_rows': [5, 6, 7, 8, 9, 10, 11, 11, 12, None, None, None],
             'leg_cols': [3, 4, 5, 6],
             'boot_rows': [3, 4, 5, 6, 9, 10], 'toe_rows': ()})
armour_set('seraphine', 'seraphine', 'leather',
           {'M': (0xb8b3bb, 0xece6ee, 0xf5f1f6), 'S': GOLD, 'T': (0xa9c9dc, 0xcfe6f4, 0xe1f3fb),
            'U': (0xc9708f, 0xfcb0ca, 0xffe0ea), 'W': (0x242835, 0x3d4755, 0x6a7585)},
           icons=('seraphine_veil', 'seraphine_bodice', 'seraphine_bell_skirt', 'seraphine_pointe_slippers'))


# ----------------------------------------------------------------------------------------------- worldhide
def worldhide_helmet(v):
    return grid([
        D,
        '....t.t.t.t.t...',
        '....r0r0r0r0r...',
        '...0034433200...',
        '..034443322220..',
        '..033332222210..',
        '..032222222110..',
        '..AbcddddccbbA..',
        '..032222221110..',
        '..031deeeed110..',
        '..032222211110..',
        '...0222111110...',
        '....00000000....',
        D, D, D])


family('worldhide', helmet=worldhide_helmet,
       chestplate=lambda v: over(plate_chest(), at(6, '    2222d222    ', '    1111c111    ', '    2222d222    ',
                                                   '    1111c111    ', '    2222d222    ')),
       leggings=lambda v: over(swap(plate_legs(), T2S), at(4, '   bbbbbbbbbb   ', E, E, E, E, '   bbb    bbb   ', E,
                                                           '   bbb    bbb   ')),
       boots=lambda v: over(swap(plate_boots(), T2M), at(5, '   bbb    bbb   ', E, '   bbb    bbb   ', E,
                                                        ' 54          45 ')),
       wrap={'face_rows': [3, 4, 5, 7, 9, 10, 11, 11], 'pad_rows': (7, 8), 'crest': 'ring',
             'long_sleeve': BRACERS})
armour_set('worldhide', 'worldhide', 'netherite',
           {'M': (0x190e2d, 0x2c2142, 0x4e4366), 'S': (0x420977, 0x6f2bb3, 0x9b59e0), 'T': (0x6d6a80, 0xa9a2b6, 0xd0cbe0)})


# ---------------------------------------------------------------------------------------------------------------
def base_masks(jar, mat):
    out = {}
    for n in (1, 2):
        names = ['assets/minecraft/textures/models/armor/%s_layer_%d.png' % (LAYER[mat], n)]
        if mat == 'leather':
            names.append('assets/minecraft/textures/models/armor/leather_layer_%d_overlay.png' % n)
        m = [[False] * 64 for _ in range(32)]
        for name in names:
            img = Image.open(io.BytesIO(jar.read(name))).convert('RGBA')
            px = img.load()
            for y in range(32):
                for x in range(64):
                    if px[x, y][3] > 0:
                        m[y][x] = True
        out[n] = m
    return out


def main(jar_path):
    jar = zipfile.ZipFile(jar_path)
    for d in (ICON_DIR, TRIM_OLD, os.path.join(TRIM_NEW, 'humanoid'), os.path.join(TRIM_NEW, 'humanoid_leggings')):
        os.makedirs(d, exist_ok=True)
    listed = []
    for key in sorted(SETS):
        names = icon_names(key)
        for piece, img in icons(key).items():
            img.save(os.path.join(ICON_DIR, names[piece] + '.png'), optimize=True)
            listed.append('assets/minecraft/textures/item/%s.png' % names[piece])
        one, two = worn(key, base_masks(jar, SETS[key]['mat']))
        one.save(os.path.join(TRIM_OLD, '%s_%s.png' % (key, SUFFIX)), optimize=True)
        two.save(os.path.join(TRIM_OLD, '%s_leggings_%s.png' % (key, SUFFIX)), optimize=True)
        one.save(os.path.join(TRIM_NEW, 'humanoid', '%s_%s.png' % (key, SUFFIX)), optimize=True)
        two.save(os.path.join(TRIM_NEW, 'humanoid_leggings', '%s_%s.png' % (key, SUFFIX)), optimize=True)
    with open(ICON_LIST, 'w', encoding='utf-8', newline='\n') as f:
        f.write('\n'.join(sorted(listed)) + '\n')
    print('%d sets, %d icons' % (len(SETS), len(listed)))


if __name__ == '__main__':
    main(sys.argv[1])
