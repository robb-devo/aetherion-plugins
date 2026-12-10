"""Item art: the 16x16 icons of the tools, weapons, charms, boosters and the pressed resources.

Robb, 2026-12-10, after the armour went 16x16 (gen_armor_art.py): the same look for every normal progression
tool and every other older item, "eine Ebene tiefer", and own icons for the compressed and compacted resources.
Left alone on his word: everything a boss drops (those get sculpted models, BossWeaponLook) and the catch
spheres.

Every icon is a 16x16 drawing in the ramps of gen_armor_art.py (five tones a ramp, light from the top left) with
a dark outline in the colour of what it borders, which edge() adds. A family is one drawing (a pickaxe, a
sword, a charm); an item is a family, its ramps and a few marks on top (a gem, a wrap on the grip, a glint).

Writes, in AetherionItems/resourcepack:
  assets/minecraft/textures/item/<icon>.png      the icons the live item models already name
  assets/aetherion/textures/item/pressed/*.png   the pressed resources (compressed, compacted, refined)
and tools/item_icons.txt, the paths build_served_pack.py copies over the live pack's.

Usage: python gen_item_art.py
"""
import os

from PIL import Image

from gen_armor_art import CHAR_RAMP, RAMP_CHARS, colour, tones

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.normpath(os.path.join(HERE, '..', 'resourcepack'))
ICON_DIR = os.path.join(PACK, 'assets', 'minecraft', 'textures', 'item')
PRESSED_DIR = os.path.join(PACK, 'assets', 'aetherion', 'textures', 'item', 'pressed')
ICON_LIST = os.path.join(HERE, 'item_icons.txt')


# ---------------------------------------------------------------------------------------------------------------
# Drawing
# ---------------------------------------------------------------------------------------------------------------
def blank():
    return [['.'] * 16 for _ in range(16)]


def stamp(cells, rows, x=0, y=0):
    """Lay rows onto the drawing at x, y; a space or a dot keeps what is there, an underscore clears it."""
    for j, row in enumerate(rows):
        for i, ch in enumerate(row):
            if ch not in ' .' and 0 <= y + j < 16 and 0 <= x + i < 16:
                cells[y + j][x + i] = '.' if ch == '_' else ch
    return cells


def draw(*rows):
    assert len(rows) == 16, len(rows)
    for i, r in enumerate(rows):
        assert len(r) == 16, (i, r, len(r))
    return [list(r) for r in rows]


def shaft(cells, x, y, n, chars='db', step=(1, -1)):
    """A two-pixel shaft of n steps from x, y (its lower left end) up to the right."""
    for i in range(n):
        xx, yy = x + i * step[0], y + i * step[1]
        if 0 <= yy < 16:
            if 0 <= xx < 16:
                cells[yy][xx] = chars[0]
            if 0 <= xx + 1 < 16:
                cells[yy][xx + 1] = chars[1]
    return cells


def thin(cells, x, y, n, ch='c', step=(1, -1)):
    """A one-pixel line of n steps."""
    for i in range(n):
        xx, yy = x + i * step[0], y + i * step[1]
        if 0 <= xx < 16 and 0 <= yy < 16:
            cells[yy][xx] = ch
    return cells


def edge(cells, soft=''):
    """The outline: every empty pixel beside a painted one takes the outline tone of that pixel's ramp.

    Pixels of the ramps in `soft` (a fishing line, a bow string, a glow) get no outline."""
    out = [list(r) for r in cells]
    for y in range(16):
        for x in range(16):
            if cells[y][x] != '.':
                continue
            best = None
            for dx, dy in ((1, 0), (0, 1), (-1, 0), (0, -1)):
                xx, yy = x + dx, y + dy
                if 0 <= xx < 16 and 0 <= yy < 16:
                    ch = cells[yy][xx]
                    if ch in CHAR_RAMP and CHAR_RAMP[ch][0] not in soft and CHAR_RAMP[ch][1] > 0:
                        ramp, tone = CHAR_RAMP[ch]
                        if best is None or tone < best[1]:
                            best = (ramp, tone)
            if best:
                out[y][x] = RAMP_CHARS[best[0]][0]
    return out


def tr(cells, frm, to):
    table = str.maketrans(frm, to)
    return [list(''.join(r).translate(table)) for r in cells]


M, S, T, U, W = (RAMP_CHARS[k] for k in 'MSTUW')


def ramp(cells, a, b):
    """The drawing with ramp a painted in ramp b ('M', 'S', ...)."""
    return tr(cells, RAMP_CHARS[a], RAMP_CHARS[b])


def paint(cells, ramps):
    palette = {k: tones(v) for k, v in ramps.items()}
    for k in 'MSTUW':
        palette.setdefault(k, palette.get('M') or next(iter(palette.values())))
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    px = img.load()
    for y in range(16):
        for x in range(16):
            ch = cells[y][x]
            if ch != '.':
                px[x, y] = colour(ch, palette) + (255,)
    return img


# ---------------------------------------------------------------------------------------------------------------
# Colours (shade, mid, light)
# ---------------------------------------------------------------------------------------------------------------
WOOD = (0x5f301d, 0x7a4a32, 0xa07d6a)
DARKWOOD = (0x3a2630, 0x54404a, 0x7a666c)
PALEWOOD = (0x8a6a3c, 0xb08f5a, 0xd4b98a)
STONE = (0x5e6068, 0x8a8c94, 0xb0b2b8)
IRON = (0x686e7b, 0x9aa1ae, 0xc6ccd6)
STEEL = (0x585468, 0x7e7b8c, 0xb6bdc7)
SKY = (0x5789a9, 0x8fc6e6, 0xc4e8f8)
VIOLET = (0x6b4ca6, 0x9a7ad8, 0xc6b0f2)
NETHER = (0x35262d, 0x4a3a40, 0x76686c)
EMBER = (0xb95a14, 0xf08a2c, 0xfcc588)
GOLD = (0xac7501, 0xe2b13c, 0xf6dc82)
PALEGOLD = (0xcba85f, 0xf4dc8e, 0xfbedbc)
COPPER = (0x9a4f2c, 0xc87a4c, 0xeaa77c)
DIAMOND = (0x2f9aa0, 0x5fd4d2, 0xa6f2ea)
EMERALD = (0x148a3c, 0x3fc85a, 0x8ff09a)
RED = (0x7a1f2a, 0xa8323a, 0xd0575a)
RUBY = (0x9a1420, 0xd8303a, 0xf47a78)
NAVY = (0x1f3a6a, 0x34589a, 0x6c8ec8)
TEAL = (0x0f5f66, 0x1f8a8c, 0x5cc2c0)
PURPLE = (0x4a1f86, 0x7a3fc0, 0xb07ef0)
BONE = (0x9a927c, 0xcfc8ae, 0xf0ecd8)
GREEN = (0x2f6a2a, 0x58a03a, 0x9ad06a)
MOSS = (0x55603a, 0x7e8a52, 0xaab47c)
OBSIDIAN = (0x1c1430, 0x32264e, 0x5a4a80)
SILVER = (0x7c8494, 0xb4bcc8, 0xe6eaf0)
WHITE = (0xa8b0bc, 0xdce2ea, 0xffffff)
COAL = (0x1c1a20, 0x33303a, 0x57525e)
LAPIS = (0x1c3aa0, 0x345ad8, 0x7a9af4)
REDSTONE = (0x8a0f14, 0xd0201c, 0xff6a50)
GLOW = (0xc07a18, 0xf2b83c, 0xffe9a0)
PARCHMENT = (0xb08a52, 0xd8b87c, 0xf0dcae)
INK = (0x3a2a22, 0x5a4636, 0x80684e)


# ---------------------------------------------------------------------------------------------------------------
# The drawings. Tools lie as the game's own do: the grip at the lower left, the head at the upper right.
# Ramps: M the head or blade, S the shaft, T the wrap on the grip or the guard, U a stone set in it, W extras.
# ---------------------------------------------------------------------------------------------------------------
def grip(cells, n=3, chars='rq'):
    """A wrap of n steps on the lower end of the shaft."""
    for i in range(n):
        x, y = 1 + i, 13 - i
        cells[y][x] = chars[0]
        cells[y][x + 1] = chars[1]
    return cells


def pickaxe(v=()):
    c = shaft(blank(), 1, 13, 10)
    stamp(c, ['.455443.',
              '3..34443..',
              '.......443',
              '........43',
              '........43',
              '........32',
              '.........2'], 4, 2)
    c[2][4] = '.'
    if 'wrap' in v:
        grip(c)
    if 'gem' in v:
        stamp(c, ['yx', 'xw'], 11, 3)
    if 'heavy' in v:       # a broad, blunt head
        stamp(c, ['4554433', '3344443'], 5, 1)
        stamp(c, ['43', '43', '32'], 12, 6)
        stamp(c, ['3'], 13, 9)
    if 'pronged' in v:     # a second point under the first
        stamp(c, ['4', '3'], 11, 6)
        stamp(c, ['4', '3'], 7, 3)
    if 'glint' in v:
        c[1][13] = '*'
    return edge(c)


def sword(v=()):
    c = blank()
    for i in range(8):
        x, y = 12 - i, 1 + i
        c[y][x] = '4'
        c[y][x + 1] = '5'
        if i:
            c[y][x + 2] = '3'
    c[1][13] = '5'
    c[1][12] = '4'
    if 'broad' in v:
        for i in range(1, 8):
            x, y = 12 - i, 1 + i
            if x - 1 >= 0 and i > 1:
                c[y][x - 1] = '4'
    if 'fuller' in v:      # a dark line down the blade
        for i in range(2, 8):
            c[1 + i][13 - i] = '2'
    if 'core' in v:        # a glowing line down the blade
        for i in range(2, 8):
            c[1 + i][13 - i] = 'x'
    # guard
    g = 't' if 'gold_guard' not in v else 't'
    stamp(c, ['rs', '.rs', '..qsr', '...qr', '....qr'], 2, 7)
    if 'wide_guard' in v:
        stamp(c, ['s'], 1, 6)
        stamp(c, ['r'], 7, 12)
        stamp(c, ['t'], 2, 6)
    # grip and pommel
    stamp(c, ['.cb', 'cb'], 2, 10)
    stamp(c, ['q'], 1, 12)
    stamp(c, ['rq'], 1, 12)
    stamp(c, ['q'], 1, 13)
    if 'gem' in v:
        stamp(c, ['y'], 5, 9)
        stamp(c, ['x'], 1, 12)
    if 'glint' in v:
        c[2][14] = '*' if c[2][14] == '.' else c[2][14]
        c[0][14] = '*'
    return edge(c)


def dagger(v=()):
    c = blank()
    for i in range(5):
        x, y = 10 - i, 3 + i
        c[y][x] = '4'
        c[y][x + 1] = '5'
        if i:
            c[y][x + 2] = '3'
    if 'curved' in v:      # a fang: the point bends over
        stamp(c, ['45', '.4'], 11, 2)
        c[3][12] = '.'
    if 'drip' in v:
        c[5][11] = 'x'
        c[7][9] = 'x'
    stamp(c, ['rs', '.rsr', '..qr'], 4, 7)
    stamp(c, ['.cb', 'cb'], 3, 10)
    stamp(c, ['rq'], 2, 12)
    if 'gem' in v:
        c[12][2] = 'x'
    return edge(c)


def axe(v=()):
    """The head sits on the end of the shaft: the edge up and to the left, the beard down the right."""
    c = shaft(blank(), 1, 13, 9)
    stamp(c, ['...45',
              '..4554',
              '.45543',
              '455443',
              '.44  33',
              '.....32',
              '......2'], 6, 1)
    if 'double' in v:      # a heavier head: a longer edge and a longer beard
        stamp(c, ['4', '34'], 5, 3)
        stamp(c, ['43', '.32', '..2'], 12, 4)
        c[7][12] = '3'
    if 'notch' in v:
        c[3][9] = '2'
    if 'wrap' in v:
        grip(c)
    if 'leaf' in v:        # a sprig on the shaft
        stamp(c, ['y', 'x'], 7, 9)
    if 'gem' in v:
        stamp(c, ['y'], 9, 3)
    if 'glint' in v:
        c[0][12] = '*'
    return edge(c)


def cleaver(v=()):
    c = shaft(blank(), 1, 13, 7)
    stamp(c, ['.4555554',
              '45555543',
              '45555443',
              '45554433',
              '44443332',
              '.333222'], 5, 1)
    if 'hole' in v:
        c[2][11] = 'k'
    if 'chipped' in v:
        stamp(c, ['_'], 5, 3)
        stamp(c, ['_'], 8, 6)
        stamp(c, ['2'], 9, 3)
        stamp(c, ['2'], 7, 4)
    if 'ember' in v:
        stamp(c, ['y', '.x', 'y'], 7, 2)
        stamp(c, ['x'], 10, 4)
        c[0][13] = 'y'
        c[3][3] = 'x'
    if 'leaf' in v:
        stamp(c, ['y', 'x'], 5, 8)
    if 'wrap' in v:
        grip(c)
    return edge(c)


def hoe(v=()):
    c = shaft(blank(), 1, 13, 11)
    stamp(c, ['.455443',
              '344..43',
              '32'], 6, 1)
    if 'broad' in v:
        stamp(c, ['4554', '3443', '.32'], 5, 2)
    if 'wrap' in v:
        grip(c)
    if 'charm' in v:       # a tag hanging at the head
        stamp(c, ['y', 'x'], 12, 5)
    if 'gem' in v:
        c[2][12] = 'y'
    if 'glint' in v:
        c[0][13] = '*'
    return edge(c)


def scythe(v=()):
    c = shaft(blank(), 1, 13, 11)
    stamp(c, ['...4555543',
              '.455433.443',
              '344......43',
              '32'], 2, 1)
    if 'wrap' in v:
        grip(c)
    if 'gem' in v:
        stamp(c, ['y'], 11, 2)
    if 'glint' in v:
        c[5][2] = '*'
    return edge(c)


def gaff(v=()):
    c = shaft(blank(), 1, 13, 10)
    stamp(c, ['.444',
              '4...4',
              '3...43',
              '....43',
              '...43'], 8, 1)
    c[5][11] = '4'
    c[5][12] = '3'
    grip(c, 3)
    if 'bead' in v:
        c[7][8] = 'y'
    return edge(c)


def hammer(v=()):
    c = shaft(blank(), 1, 13, 8)
    stamp(c, ['344555543',
              '345555443',
              '345554432',
              '234444332',
              '.2333322'], 5, 1)
    if 'cracks' in v:
        stamp(c, ['2', '.2', '2'], 8, 2)
        c[4][11] = '2'
    if 'runes' in v:
        stamp(c, ['y', '.x', 'y'], 8, 2)
        c[3][11] = 'x'
    if 'bands' in v:
        for y in range(1, 6):
            for x in (6, 12):
                if c[y][x] != '.':
                    c[y][x] = 'r'
    if 'wrap' in v:
        grip(c)
    return edge(c)


def mace(v=()):
    c = shaft(blank(), 1, 13, 8)
    stamp(c, ['..454',
              '.45554',
              '4555443',
              '.544433',
              '.44332',
              '..332'], 7, 2)
    stamp(c, ['4'], 10, 1)
    stamp(c, ['4'], 6, 3)
    stamp(c, ['3'], 14, 5)
    stamp(c, ['2'], 11, 8)
    stamp(c, ['4'], 13, 2)
    grip(c)
    if 'gem' in v:
        stamp(c, ['yx', 'xw'], 9, 4)
    if 'glint' in v:
        c[0][13] = '*'
    return edge(c)


def fishing_rod(v=()):
    c = blank()
    thin(c, 2, 12, 11, 'd')
    thin(c, 3, 12, 10, 'b')
    stamp(c, ['dc', 'cb'], 1, 12)          # the butt
    stamp(c, ['rq'], 3, 10)                # the wrap
    stamp(c, ['rq'], 4, 9)
    stamp(c, ['43', '32'], 5, 10)          # the reel
    thin(c, 13, 3, 6, 'h', (0, 1))         # the line
    stamp(c, ['y', 'x', 'w'], 13, 9)       # the float
    c[12][13] = 'h'
    if 'tips' in v:
        c[2][12] = 'y'
        c[3][11] = 'x'
    if 'hook' in v:        # a latch instead of a float
        stamp(c, ['4.4', '434'], 12, 10)
        c[9][13] = 'h'
        c[12][13] = '.'
    if 'glint' in v:
        c[1][14] = '*'
    return edge(c, soft='W')


def bow(v=()):
    """The limb bends through the upper left; the string runs straight from tip to tip."""
    c = blank()
    long = 'long' in v
    thin(c, 2, 13, 12, 'h')                # the string
    if long:
        limb = [(13, 1), (12, 1), (11, 1), (10, 1), (9, 2), (8, 2), (7, 2), (6, 3), (5, 3), (4, 4), (3, 5),
                (3, 6), (2, 7), (2, 8), (2, 9), (1, 10), (1, 11), (1, 12), (1, 13)]
    else:
        limb = [(12, 2), (11, 2), (10, 2), (9, 3), (8, 3), (7, 4), (6, 4), (5, 5), (4, 6), (4, 7), (3, 8),
                (3, 9), (2, 10), (2, 11), (2, 12)]
        c[13][2] = '.'
        c[2][13] = '.'
    for i, (x, y) in enumerate(limb):
        c[y][x] = 'd' if i % 3 else 'c'
        if len(limb) // 2 - 3 < i < len(limb) // 2 + 3 and c[y + 1][x + 1] in '.h':
            c[y + 1][x + 1] = 'b'      # the belly, thicker at the grip
    mid = limb[len(limb) // 2]
    stamp(c, ['rs', 'qr'], mid[0], mid[1])   # the grip
    for (x, y) in (limb[0], limb[-1]):
        c[y][x] = '4'                         # the tips
    if 'plates' in v:      # metal on the limb
        for k in (3, len(limb) - 4):
            x, y = limb[k]
            c[y][x] = '4'
            c[y + 1][x + 1] = '3'
    if 'gem' in v:
        c[mid[1]][mid[0]] = 'y'
    if 'glint' in v:
        c[0][14] = '*'
    return edge(c, soft='W')


def line(cells, a, b, ch):
    """A straight line from a to b on the empty pixels."""
    (x0, y0), (x1, y1) = a, b
    n = max(abs(x1 - x0), abs(y1 - y0))
    for i in range(n + 1):
        x = int(round(x0 + (x1 - x0) * i / max(1, n)))
        y = int(round(y0 + (y1 - y0) * i / max(1, n)))
        if cells[y][x] == '.':
            cells[y][x] = ch


def crossbow(state='idle', v=()):
    """The stock lies like a tool's shaft; the limbs bend round its head and the string runs from tip to tip."""
    c = shaft(blank(), 1, 13, 9)             # the stock
    stamp(c, ['rq'], 3, 11)
    top = [(9, 2), (8, 2), (7, 2), (6, 2), (5, 3), (4, 3), (3, 4), (3, 5)]
    side = [(13, 5), (13, 6), (13, 7), (13, 8), (12, 9), (12, 10), (11, 11), (10, 12)]
    for limb in (top, side):
        for i, (x, y) in enumerate(limb):
            c[y][x] = 'd' if i < 3 else 'c' if i < 6 else 'b'
    stamp(c, ['.44', '4543', '.432'], 10, 2)  # where they meet
    pull = {'idle': 0, 'pulling_0': 1, 'pulling_1': 2, 'pulling_2': 3, 'arrow': 3, 'firework': 3, 'loaded': 3}[state]
    a, b = (3, 6), (9, 12)
    if pull == 0:
        line(c, a, b, 'h')
    else:
        nock = (6 - pull, 9 + pull)
        line(c, a, nock, 'h')
        line(c, b, nock, 'h')
    if state in ('arrow', 'loaded', 'firework'):   # the bolt lies on the stock
        for i in range(3, 9):
            c[13 - i][2 + i] = 'i'
    if state in ('arrow', 'loaded'):
        stamp(c, ['.jj', '.ij', 'i'], 12, 0)
    if state == 'firework':
        stamp(c, ['.yz', '.xy', 'x'], 12, 0)
    return edge(c, soft='W')


def staff(v=()):
    """A rod with something on top: an orb, a crook, a crystal, a flame."""
    c = shaft(blank(), 1, 13, 10)
    if 'thin' in v:
        c = blank()
        thin(c, 1, 14, 11, 'd')
        thin(c, 2, 14, 10, 'b')
    if 'orb' in v:
        stamp(c, ['.yy', 'yzyx', 'yyxw', '.xw'], 10, 1)
        stamp(c, ['4', '.4'], 9, 5) if 'claw' in v else None
        stamp(c, ['44'], 13, 5) if 'claw' in v else None
    if 'crook' in v:
        stamp(c, ['.ddc', 'd...c', 'c...b', '...yb', '..yzx', '...xw'], 9, 0)
    if 'crystal' in v:
        stamp(c, ['..y', '.yzy', 'yzyx', '.yxw', '..w'], 9, 0)
    if 'flame' in v:
        stamp(c, ['..y', '.yzy', 'yzzx', 'xyyx', '.xw'], 9, 0)
    if 'cap' in v:
        stamp(c, ['43', '32'], 10, 4)
    if 'bands' in v:
        stamp(c, ['rq'], 4, 10)
        stamp(c, ['rq'], 7, 7)
    if 'wrap' in v:
        grip(c)
    if 'glint' in v:
        c[0][14] = '*'
    return edge(c)


def wand(v=()):
    c = blank()
    thin(c, 2, 13, 8, 'd')
    thin(c, 3, 13, 8, 'b')
    stamp(c, ['.44', '4yz3', '4zx3', '.33'], 9, 2)
    stamp(c, ['rq'], 3, 11)
    if 'glint' in v:
        c[1][13] = '*'
    return edge(c)


def glaive(v=()):
    c = blank()
    thin(c, 1, 14, 9, 'd')
    thin(c, 2, 14, 9, 'b')
    stamp(c, ['....45', '...455', '..4553', '.4553', '3443', '.33'], 8, 1)
    stamp(c, ['rq'], 7, 8)
    if 'splinter' in v:
        c[6][7] = 'y'
        c[4][9] = '3'
    return edge(c)


def shard(v=()):
    c = blank()
    stamp(c, ['.....45', '....455', '...4553', '..45543', '.455443', '4554432', '344332', '.3322', 'cb', 'b'], 4, 2)
    stamp(c, ['.cb', 'cb'], 2, 11)
    stamp(c, ['rq'], 4, 10)
    c[1][12] = '*'
    return edge(c)


def spyglass(v=()):
    c = draw(
        '................',
        '..........444...',
        '.........4yz43..',
        '........44zx33..',
        '.......dd4433...',
        '......dedc33....',
        '.....rsdcb......',
        '....rsrqb.......',
        '...ddrqb........',
        '..dedcb.........',
        '.rsdcb..........',
        '.rqcb...........',
        '..qb............',
        '................',
        '................',
        '................')
    return edge(c)


# ---- things that do not lie in the hand as tools
def medal(symbol, v=()):
    """A charm: a ring on a loop, a coloured field, a sign on it. M the metal, T the field, U the sign."""
    c = draw(
        '................',
        '......4554......',
        '......4..3......',
        '.....445533.....',
        '...4455555433...',
        '..445qqqqqq433..',
        '..45qrrrrrrq43..',
        '..45qrrrrrrq43..',
        '..45qrrrrrrq33..',
        '..44qrrrrrrq32..',
        '..34qrrrrrrq32..',
        '..334qqqqqq322..',
        '...3322222222...',
        '.....332222.....',
        '................',
        '................')
    stamp(c, symbol, 5, 6)
    if 'star' in v:
        c[1][13] = '*'
        c[2][13] = '5'
        c[1][12] = '5'
        c[0][13] = '5'
        c[1][14] = '5'
    if 'points' in v:      # points on the rim
        c[8][1] = '4'
        c[8][14] = '3'
        c[14][7] = '3'
        c[14][8] = '2'
    return edge(c)


SIGNS = {
    'sword': ['     z', '    z ', ' x z  ', '  y   ', ' x x  '],
    'wheat': ['  z   ', ' zyz  ', '  z   ', ' zyz  ', '  x   '],
    'fish': ['      ', ' zz  x', 'zyzzx ', ' zz  x', '      '],
    'axe': [' zz   ', 'zzzx  ', ' z x  ', '    x ', '     x'],
    'pick': [' zzz  ', 'z  xz ', '  x  z', ' x    ', 'x     '],
    'star': ['  z   ', '  z   ', 'zzyzz ', '  z   ', '  z   '],
    'house': ['  z   ', ' zzz  ', 'zzzzz ', ' y y  ', ' yyy  '],
    'anvil': ['zzzzz ', ' zzzy ', '  yy  ', ' yyyx ', '      '],
    'press': [' zzzz ', '  yy  ', ' zzzz ', '      ', ' xxxx '],
    'coin': ['  zz  ', ' zyyz ', ' zyyz ', '  zz  ', '      '],
}


def cube(v=(), sign=None):
    """A block seen over its corner: the top M light, the left face M, the right face darker.

    T is whatever is put on it (frame, planks' nails, cord), U what glows or is drawn on it."""
    c = draw(
        '................',
        '......5554......',
        '....55544444....',
        '..555444444444..',
        '.55444444444443.',
        '.33544444444322.',
        '.33335444432222.',
        '.33333354222222.',
        '.33333342222222.',
        '.33333342222222.',
        '.33333342222222.',
        '.23333342222221.',
        '...2333422221...',
        '.....234221.....',
        '.......31.......',
        '................')
    if 'small' in v:
        c = draw(
            '................',
            '................',
            '................',
            '......5554......',
            '....55544444....',
            '...5544444443...',
            '...3354444322...',
            '...3333542222...',
            '...3333422222...',
            '...3333422222...',
            '...2333422221...',
            '.....234221.....',
            '.......31.......',
            '................',
            '................',
            '................')
        if 'cord' in v:
            for y in range(6, 11):
                for x, ch in ((5, 'r'), (10, 'q')):
                    if c[y][x] != '.':
                        c[y][x] = ch
            stamp(c, ['s'], 6, 5)
            stamp(c, ['s'], 9, 5)
            stamp(c, ['ss'], 7, 4)
        if 'crumbs' in v:
            stamp(c, ['43', '32'], 1, 11)
            stamp(c, ['4'], 13, 12)
            stamp(c, ['43'], 11, 13)
        if 'glint' in v:
            c[2][12] = '*'
        return edge(c)
    if 'grain' in v:       # a log's rings on top, bark on the sides
        stamp(c, ['..xyyx', '.xyxxyx', '..xyyx'], 3, 3)
        for y in range(6, 13):
            for x in (2, 5, 10, 13):
                if c[y][x] in '32':
                    c[y][x] = {'3': '2', '2': '1'}[c[y][x]]
    if 'planks' in v:      # a crate: boards and corner posts
        for x in range(1, 15):
            for y in (8, 10):
                if c[y][x] in '32':
                    c[y][x] = {'3': '2', '2': '1'}[c[y][x]]
        for y in range(5, 13):
            for x in (1, 14):
                if c[y][x] != '.':
                    c[y][x] = 'r' if x == 1 else 'q'
        for y in range(8, 14):
            if c[y][7] != '.':
                c[y][7] = 's'
    if 'frame' in v:       # metal on every edge
        for y in range(5, 13):
            for x in (1, 14):
                if c[y][x] != '.':
                    c[y][x] = 'r' if x == 1 else 'q'
        for y in range(8, 14):
            if c[y][7] != '.':
                c[y][7] = 's'
        for x, y in ((6, 1), (9, 1), (4, 2), (5, 2), (10, 2), (11, 2), (2, 3), (3, 3), (12, 3), (13, 3), (1, 4),
                     (2, 4), (13, 4), (14, 4), (3, 5), (4, 5), (11, 5), (12, 5), (5, 6), (6, 6), (9, 6), (10, 6),
                     (7, 7), (8, 7), (7, 1), (8, 1)):
            c[y][x] = 's' if (x + y) % 2 else 'r'
    if 'core' in v:        # something glowing set in each face
        stamp(c, ['yz', 'xy'], 3, 8)
        stamp(c, ['yx', 'xw'], 10, 8)
    if 'topcore' in v:
        stamp(c, ['.yy', 'yzzy', '.yy'], 6, 3)
    if 'studs' in v:
        for x, y in ((3, 7), (5, 11), (12, 7), (10, 11)):
            c[y][x] = 'y'
    if 'cracks' in v:
        stamp(c, ['2', '.2', '2'], 3, 7)
        stamp(c, ['1', '.1'], 10, 8)
        stamp(c, ['3', '.3'], 6, 3)
    if 'facets' in v:      # a cut stone: lighter triangles
        stamp(c, ['5', '55'], 2, 6)
        stamp(c, ['.3', '33'], 11, 8)
        stamp(c, ['*'], 5, 3)
    if sign:
        stamp(c, sign, 5, 2)
    if 'sprout' in v:
        stamp(c, ['y.y', '.x'], 6, 0)
    if 'flame' in v:
        stamp(c, ['.y', 'yzy'], 6, 0)
    if 'glint' in v:
        c[1][13] = '*'
    return edge(c)


def crystal(v=()):
    c = draw(
        '................',
        '.......55.......',
        '......4554......',
        '.....445543.....',
        '....44555433....',
        '...4455554332...',
        '...4555544332...',
        '...3445443322...',
        '...3344433222...',
        '....33443222....',
        '....3334322.....',
        '.....333221.....',
        '......3321......',
        '.......21.......',
        '................',
        '................')
    if 'facets' in v:
        for x, y in ((7, 4), (7, 5), (7, 6), (6, 7), (8, 7)):
            c[y][x] = '5'
    if 'star' in v:
        c[2][12] = '*'
        c[11][3] = '*'
    if 'star2' in v:
        c[1][12] = '*'
        c[12][2] = '*'
        c[12][12] = '*'
    return edge(c)


def sheet(sign, v=()):
    """A sheet with a drawing on it: M the paper, U the drawing."""
    c = draw(
        '................',
        '..4555555555....',
        '..45555555554...',
        '..455555555554..',
        '..455555555553..',
        '..455555555553..',
        '..455555555553..',
        '..455555555553..',
        '..455555555553..',
        '..455555555553..',
        '..455555555553..',
        '..455555555543..',
        '..445555555433..',
        '..334444443332..',
        '................',
        '................')
    stamp(c, ['3', '33'], 12, 1) if 'curl' in v else None
    if 'curl' in v:
        c[1][12] = '.'
        c[2][12] = '3'
        c[3][13] = '3'
        c[2][11] = '4'
    if 'torn' in v:
        c[13][2] = '.'
        c[13][3] = '.'
        c[12][2] = '3'
        c[1][11] = '.'
    stamp(c, [r.replace('y', 'w').replace('x', 'v') for r in sign], 4, 3)
    return edge(c)


def framed(sign, v=()):
    """A plan on a board: S the frame, M the grid, U the drawing."""
    c = draw(
        '................',
        '.dd..........dd.',
        '.dccccccccccccb.',
        '..c3434343434b..',
        '..c4343434343b..',
        '..c3434343434b..',
        '..c4343434343b..',
        '..c3434343434b..',
        '..c4343434343b..',
        '..c3434343434b..',
        '..c4343434343b..',
        '..c3434343434b..',
        '.dbbbbbbbbbbbba.',
        '.cb..........ba.',
        '................',
        '................')
    stamp(c, sign, 4, 4)
    if 'star' in v:
        stamp(c, ['y'], 10, 10)
        c[9][10] = 'z'
    return edge(c)


PLAN = {
    'tool': ['      yy', '     yy ', '    yy  ', '   yy   ', '  xy    ', ' xx     ', 'xx      '],
    'hoe': ['   yyyy ', '  y   y ', '     y  ', '    y   ', '   y    ', '  x     ', ' x      '],
    'axe': ['    yy  ', '   yyyy ', '   yyy  ', '    y y ', '   y    ', '  x     ', ' x      '],
    'scythe': [' yyyyy  ', 'y    yy ', '      y ', '     y  ', '    y   ', '   x    ', '  x     '],
    'rod': ['      y ', '     y y', '    y  y', '   y   y', '  y    x', ' x      ', 'x       '],
    'pick': ['  yyyy  ', '      y ', '     yy ', '    y  y', '   y    ', '  x     ', ' x      '],
    'glass': ['     yy ', '    yyyy', '   yyyy ', '  yyy   ', ' xxy    ', 'xxx     ', ' x      '],
    'blade': ['      yy', '     yy ', '    yy  ', ' x yy   ', '  xy    ', ' x x    ', 'x       '],
}


def book(sign, v=()):
    """A closed book: M the cover, S the pages, T the corners and the clasp, U the sign."""
    c = draw(
        '................',
        '..44444444443...',
        '..45555555443d..',
        '..45555555443d..',
        '..45555555443d..',
        '..45555555443d..',
        '..45555555443c..',
        '..45555555443c..',
        '..45555555443c..',
        '..44555554433c..',
        '..44555544433c..',
        '..34444444332c..',
        '..33333333322c..',
        '..3ddddddddcb...',
        '...2222222221...',
        '................')
    stamp(c, ['s'], 2, 1)
    stamp(c, ['s'], 11, 1)
    stamp(c, ['r'], 2, 12)
    stamp(c, ['r'], 11, 12)
    stamp(c, sign, 4, 3)
    if 'strap' in v:
        for y in range(1, 13):
            c[y][9] = 'r' if y % 2 else 's'
    if 'glint' in v:
        c[0][13] = '*'
    return edge(c)


def biscuit():
    c = draw(
        '................',
        '.....44..44.....',
        '....45544554....',
        '..445555555544..',
        '..455555555543..',
        '...5rr5rr5rr3...',
        '..45rr5rr5rr43..',
        '.4555555555553..',
        '.455555rr55543..',
        '..4555rrrr5543..',
        '..455rrrrrr543..',
        '...45rrqqrr43...',
        '..445555555433..',
        '..344544554332..',
        '....33..332.....',
        '................')
    return edge(c)


# ---------------------------------------------------------------------------------------------------------------
# The items
# ---------------------------------------------------------------------------------------------------------------
ITEMS = {}


def item(name, cells, **ramps):
    assert name not in ITEMS, name
    ITEMS[name] = (cells, ramps)


# -- tiers: what a tier's tool is made of, the wrap on its grip, what is set in it
TIERS = {
    1: dict(M=IRON, S=WOOD, T=WOOD, U=IRON, v=()),
    2: dict(M=SKY, S=WOOD, T=NAVY, U=WHITE, v=('wrap',)),
    3: dict(M=VIOLET, S=DARKWOOD, T=PURPLE, U=(0xb48ae8, 0xe3c7fb, 0xf7eeff), v=('wrap', 'gem')),
    4: dict(M=NETHER, S=DARKWOOD, T=EMBER, U=EMBER, v=('wrap', 'gem', 'glint')),
    5: dict(M=PALEGOLD, S=WOOD, T=RED, U=RUBY, v=('wrap', 'gem', 'glint')),
}


def tiered(prefix, fn, names=None, extra=()):
    for n, t in TIERS.items():
        name = (names[n - 1] if names else (prefix if n == 1 else '%s_%d' % (prefix, n)))
        item(name, fn(t['v'] + tuple(extra)), M=t['M'], S=t['S'], T=t['T'], U=t['U'], W=WHITE)


tiered('mining_pickaxe', pickaxe)
tiered('combat_sword', sword, extra=('fuller',))
tiered('foraging_axe', axe, extra=('leaf',))
ITEMS['foraging_axe'] = (axe(('leaf',)), dict(M=IRON, S=WOOD, T=WOOD, U=GREEN))
ITEMS['foraging_axe_2'] = (axe(('leaf', 'wrap')), dict(M=SKY, S=WOOD, T=NAVY, U=GREEN))
ITEMS['foraging_axe_3'] = (axe(('leaf', 'wrap', 'notch')), dict(M=VIOLET, S=DARKWOOD, T=PURPLE, U=GREEN))
ITEMS['foraging_axe_4'] = (axe(('leaf', 'wrap', 'double', 'glint')), dict(M=NETHER, S=DARKWOOD, T=EMBER, U=GREEN))
ITEMS['foraging_axe_5'] = (axe(('leaf', 'wrap', 'double', 'glint')), dict(M=PALEGOLD, S=WOOD, T=RED, U=GREEN))
tiered('farming_hoe', hoe, extra=('charm',))
for _n, _name in enumerate(('farming_hoe', 'farming_hoe_2', 'farming_hoe_3', 'farming_hoe_4', 'farming_hoe_5')):
    _c, _r = ITEMS[_name]
    _r = dict(_r)
    _r['U'] = GOLD
    ITEMS[_name] = (hoe(TIERS[_n + 1]['v'] and tuple(x for x in TIERS[_n + 1]['v'] if x != 'gem') + ('charm',)
                        or ('charm',)), _r)
tiered('fishing_rod', fishing_rod, names=['fishing_rod_t%d' % n for n in range(1, 6)])
for _n, (_m, _f) in enumerate(((PALEWOOD, RUBY), (SKY, SKY), (VIOLET, PURPLE), (DARKWOOD, EMBER), (GOLD, GOLD))):
    ITEMS['fishing_rod_t%d' % (_n + 1)] = (
        fishing_rod(('tips',) if _n >= 2 else ()) if _n < 3 else fishing_rod(('tips', 'glint')),
        dict(M=IRON, S=_m, T=WOOD if _n == 0 else TIERS[_n + 1]['T'], U=_f, W=WHITE))

# -- the first tools
item('simple_pickaxe', pickaxe(), M=STONE, S=WOOD)
item('simple_axe', axe(), M=STONE, S=WOOD)
item('simple_hoe', hoe(), M=STONE, S=WOOD)
item('simple_sword', sword(), M=STONE, S=WOOD, T=WOOD)
item('beginner_pickaxe', pickaxe(('wrap',)), M=DIAMOND, S=WOOD, T=WOOD)
item('copper_sword', sword(), M=COPPER, S=WOOD, T=(0x7a3a20, 0xa85c38, 0xd08a5c))

# -- pressed-resource tools
item('compressed_stone_pickaxe', pickaxe(('heavy',)), M=STONE, S=WOOD)
item('compacted_iron_pickaxe', pickaxe(('heavy', 'wrap')), M=IRON, S=DARKWOOD, T=STEEL)
item('compacted_diamond_pickaxe', pickaxe(('heavy', 'wrap', 'glint')), M=DIAMOND, S=DARKWOOD, T=NAVY)
item('compacted_cobble_hammer', hammer(('cracks',)), M=STONE, S=WOOD)
item('compressed_gold_sword', sword(('broad',)), M=GOLD, S=WOOD, T=(0x8a5a10, 0xc08a28, 0xe8c060))
item('compacted_diamond_sword', sword(('broad', 'gem', 'glint')), M=DIAMOND, S=DARKWOOD, T=STEEL, U=WHITE)
item('compacted_midas_dagger', dagger(('gem',)), M=GOLD, S=WOOD, T=(0x8a5a10, 0xc08a28, 0xe8c060), U=RUBY)
item('compacted_emerald_scythe', scythe(('wrap', 'glint')), M=EMERALD, S=DARKWOOD, T=GREEN, W=WHITE)

# -- crafted weapons and tools
item('bone_knife', dagger(), M=BONE, S=WOOD, T=INK)
item('venom_dagger', dagger(('drip',)), M=(0x2f5a2a, 0x4f8a3a, 0x8ac85a), S=DARKWOOD, T=STEEL, U=(0x58c020, 0xa0f040, 0xe0ffa0))
item('webweave_fang', dagger(('curved', 'gem')), M=BONE, S=(0x8a8a94, 0xc0c0c8, 0xf0f0f4), T=STEEL, U=RUBY)
item('splinter_glaive', glaive(('splinter',)), M=SILVER, S=PALEWOOD, T=MOSS, U=PALEWOOD)
item('ashen_cleaver', cleaver(('ember',)), M=COAL, S=DARKWOOD, U=EMBER)
item('rotten_cleaver', cleaver(('chipped',)), M=MOSS, S=(0x4a4a2a, 0x6a6a40, 0x8f8f62))
item('canopy_cleaver', cleaver(('leaf',)), M=(0x6a8a7a, 0x9ab8a4, 0xc8dcc8), S=WOOD, U=GREEN)
item('bounty_hoe', hoe(('broad', 'charm', 'glint')), M=GOLD, S=WOOD, U=GOLD)
item('resonance_scythe', scythe(('gem', 'glint')), M=(0x6a5a9a, 0x9a8cc8, 0xd0c8f0), S=DARKWOOD, U=PURPLE, W=WHITE)
item('vein_siphon', pickaxe(('gem', 'pronged')), M=STEEL, S=WOOD, U=PURPLE)
item('voided_455', pickaxe(('gem', 'wrap', 'pronged', 'glint')), M=OBSIDIAN, S=DARKWOOD, T=GOLD, U=PURPLE)
item('obsidian_maul', hammer(('runes',)), M=OBSIDIAN, S=DARKWOOD, U=PURPLE)
item('tide_latch', fishing_rod(('hook', 'tips')), M=IRON, S=SKY, T=WOOD, U=WHITE, W=WHITE)
item('wild_sight', spyglass(), M=GOLD, S=PALEWOOD, T=GOLD, U=EMERALD)
item('copper_rod', staff(('thin', 'crystal')), S=COPPER, U=SKY)
item('ember_rod', staff(('thin', 'flame')), S=DARKWOOD, U=EMBER)
item('mender_staff', staff(('thin', 'crystal', 'bands')), S=WOOD, T=GOLD, U=EMERALD)
item('frost_shard', shard(), M=SKY, S=WOOD, T=STEEL)
for _n, (_name, _m, _t) in enumerate((('catcher_gaff', STEEL, TEAL), ('catcher_gaff_2', SKY, TEAL),
                                      ('catcher_gaff_3', NETHER, TEAL))):
    item(_name, gaff(('bead',)), M=_m, S=WOOD, T=_t, U=RUBY if _n < 2 else EMBER)

# -- bows
item('simple_shortbow', bow(), M=STONE, S=WOOD, T=INK, W=WHITE)
item('simple_longbow', bow(('long',)), M=STONE, S=WOOD, T=INK, W=WHITE)
item('reinforced_shortbow', bow(('plates',)), M=IRON, S=WOOD, T=STEEL, W=WHITE)
item('iron_longbow', bow(('long', 'plates')), M=IRON, S=DARKWOOD, T=STEEL, W=WHITE)
item('hunter_bow', bow(('long',)), M=IRON, S=WOOD, T=GREEN, W=WHITE)
for _state, _name in (('idle', 'hunter_crossbow'), ('pulling_0', 'hunter_crossbow_pulling_0'),
                      ('pulling_1', 'hunter_crossbow_pulling_1'), ('pulling_2', 'hunter_crossbow_pulling_2'),
                      ('arrow', 'hunter_crossbow_arrow'), ('firework', 'hunter_crossbow_firework'),
                      ('loaded', 'hunter_crossbow_loaded')):
    item(_name, crossbow(_state), M=IRON, S=WOOD, T=GREEN, U=RUBY, W=WHITE)

# -- dungeon weapons: dark steel, the tier's stone
DUNGEON = {1: (STEEL, (0x2a8a8a, 0x4fd0c8, 0xb0f4ec), ()), 2: (STEEL, (0x6f2bb3, 0xb98af0, 0xecd9ff), ('glint',)),
           3: ((0x4a4450, 0x6e6676, 0x9a92a0), (0xb95a14, 0xf5a040, 0xffe0a8), ('glint',))}
for _n, (_m, _u, _v) in DUNGEON.items():
    _p = 'dungeon' if _n == 1 else 'dungeon_t%d' % _n
    _guard = {1: RED, 2: PURPLE, 3: GOLD}[_n]
    item(_p + '_sword', sword(('wide_guard', 'gem') + (('core',) if _n == 3 else ('fuller',)) + _v),
         M=IRON if _n < 3 else SILVER, S=DARKWOOD, T=_guard, U=_u)
    item(_p + '_mace', mace(('gem',) + _v), M=_m, S=DARKWOOD, T=NAVY if _n < 3 else _guard, U=_u)
    item(_p + '_bow', bow(('long', 'gem') + (('plates',) if _n > 1 else ()) + _v), M=_m,
         S={1: DARKWOOD, 2: (0x4a2a7a, 0x6a48a8, 0x9a7ad8), 3: (0x8a5a10, 0xc08a28, 0xe8c060)}[_n], T=_guard, U=_u,
         W=WHITE)
    item(_p + '_staff', staff(('thin', 'crook', 'bands') + _v), S=WOOD if _n < 3 else DARKWOOD, T=_guard, U=_u)
    item(_p + '_wand', wand(_v), M=_m, S=DARKWOOD, T=_guard, U=_u)
item('dungeon_t2_weapon_relic', staff(('orb', 'bands', 'glint')), S=STEEL, T=NETHER, U=DUNGEON[2][1])
item('dungeon_t3_weapon_relic', staff(('orb', 'bands', 'glint')), S=STEEL, T=NETHER, U=DUNGEON[3][1])
item('dungeon_core_1', crystal(('facets',)), M=(0x1f8a80, 0x3fd0b8, 0xa0f4e0))
item('dungeon_core_2', crystal(('facets', 'star')), M=(0x5a2aa8, 0x8a5ae0, 0xc8a8fa))
item('dungeon_core_3', crystal(('facets', 'star2')), M=(0xa01828, 0xe03a48, 0xff9a9a))

# -- charms: bronze, silver, gold
FIELDS = {'combat': ((0x5a1018, 0x7a1820, 0x9a2a30), 'sword', WHITE), 'farming': ((0x3a2414, 0x54341c, 0x74502c), 'wheat', GLOW),
          'fishing': ((0x143a5a, 0x1f5480, 0x3a78a8), 'fish', SKY), 'foraging': ((0x1c4a1c, 0x2a6a2a, 0x4a8a3a), 'axe', SILVER),
          'mining': ((0x1a2a6a, 0x2a4090, 0x4a62b8), 'pick', SILVER), 'utility': ((0x143a3a, 0x1f5858, 0x2f7a78), 'star', WHITE)}
METALS = ((COPPER, ()), (SILVER, ('points',)), (GOLD, ('points', 'star')))
for _kind, (_field, _sign, _ink) in FIELDS.items():
    for _n, (_metal, _v) in enumerate(METALS):
        item('charm_%s' % _kind if _n == 0 else 'charm_%s_%d' % (_kind, _n + 1), medal(SIGNS[_sign], _v),
             M=_metal, T=_field, U=_ink)
item('charm_estate', medal(SIGNS['house']), M=COPPER, T=(0x3a2414, 0x54341c, 0x74502c), U=RUBY)
item('charm_forge', medal(SIGNS['anvil']), M=COPPER, T=(0x6a1c0c, 0x9a2c14, 0xc84a20), U=COAL)
item('charm_press', medal(SIGNS['press'], ('points',)), M=COPPER, T=(0x8a4a2a, 0xb06a40, 0xd09060), U=SILVER)
item('charm_shiny', medal(SIGNS['coin'], ('star',)), M=COPPER, T=(0x2a1460, 0x40208a, 0x6038b0), U=GOLD)

# -- boosters and upgrade stones
item('coal_booster', cube(('cracks', 'core', 'flame')), M=COAL, U=EMBER)
item('iron_booster', cube(('frame', 'core')), M=IRON, T=STEEL, U=VIOLET)
item('gold_booster', cube(('frame', 'studs', 'glint')), M=GOLD, T=(0x8a5a10, 0xc08a28, 0xe8c060), U=WHITE)
item('diamond_booster', cube(('facets', 'glint')), M=DIAMOND)
item('emerald_booster', cube(('facets', 'frame', 'sprout')), M=EMERALD, T=WOOD, U=GREEN)
item('redstone_booster', cube(('frame', 'core', 'topcore')), M=(0x5a5058, 0x80767e, 0xa69ca4), T=STEEL, U=REDSTONE)
item('lapis_booster', cube(('facets', 'core')), M=LAPIS, U=(0x6a9af4, 0xa8c8ff, 0xe0ecff))
item('glowstone_booster', cube(('cracks', 'studs', 'glint')), M=GLOW, U=WHITE)
item('wheat_booster', cube(('planks', 'sprout')), M=(0xa87a1c, 0xd8aa3c, 0xf0d070), T=WOOD, U=GLOW)
item('oak_booster', cube(('grain', 'frame')), M=WOOD, T=STEEL, U=PALEWOOD)
item('birch_booster', cube(('grain', 'sprout')), M=(0x9a9a94, 0xc8c8c0, 0xecece4), U=GREEN)
item('upgrade_stone_2', cube(('core', 'topcore', 'glint')), M=PURPLE, U=(0xd060f0, 0xf0a0ff, 0xffe0ff))
item('upgrade_stone_3', cube(('core', 'topcore', 'glint')), M=NAVY, U=(0x6ab0f4, 0xa8d8ff, 0xe8f6ff))
item('upgrade_stone_4', cube(('core', 'topcore', 'cracks', 'glint')), M=(0x6a4a2a, 0x94703c, 0xc09a5c), U=GLOW)

# -- plans, books, the rest
_BP = (0xa87a44, 0xd0a060, 0xecc890)
item('blueprint_bounty_hoe', sheet(PLAN['hoe'], ('curl',)), M=_BP, U=(0x6a4a10, 0x9a7018, 0xc09830))
item('blueprint_canopy_cleaver', sheet(PLAN['axe'], ('torn',)), M=(0xa8a070, 0xd0c890, 0xece4b8), U=(0x2a5a3a, 0x3f7a52, 0x60a070))
item('blueprint_resonance_scythe', sheet(PLAN['scythe'], ('curl',)), M=(0xb86a8a, 0xe090a8, 0xf8c0d0), U=PURPLE)
item('blueprint_tide_latch', sheet(PLAN['rod'], ('torn',)), M=_BP, U=NAVY)
item('blueprint_vein_syphon', sheet(PLAN['pick'], ('curl',)), M=(0xb0a898, 0xd8d0c0, 0xf0ece0), U=(0x1c4aa0, 0x2f6ad0, 0x5a94f0))
item('blueprint_wild_sight', sheet(PLAN['glass'], ('torn',)), M=(0x9a9a58, 0xc0c078, 0xe0e0a0), U=(0x4a5a1c, 0x6a7a2a, 0x8a9a40))
_GRID = (0x2a5aa8, 0x3f78c8, 0x5a94e0)
item('weapon_schematic', framed(PLAN['blade'], ('star',)), M=_GRID, S=WOOD, U=(0xc0d8f0, 0xe8f2ff, 0xffffff))
item('dungeon_weapon_schematic', framed(PLAN['blade'], ('star',)), M=_GRID, S=DARKWOOD, U=(0xb890f0, 0xe0c8ff, 0xffffff))
item('aetherion_manager', book([' ', '   yy', '  y  y', '  yyyy', '  y  y', ' ', '  y y y'], ('glint',)),
     M=(0x1c2a8a, 0x2c40b8, 0x4a62d8), S=BONE, T=GOLD, U=(0x8ab0ff, 0xc8dcff, 0xffffff))
item('recipe_book', book([' ', '   yy', '  yzzy', '  yzzy', '   yy'], ('strap',)),
     M=(0x145a5a, 0x1f7a78, 0x3a9a98), S=BONE, T=GOLD, U=(0x6ad0d0, 0xa8f0f0, 0xe0ffff))
item('pet_biscuit', biscuit(), M=(0xa8742c, 0xd8a048, 0xf0c878), T=(0x6a3a14, 0x8a5420, 0xb07838))


# ---------------------------------------------------------------------------------------------------------------
# The pressed resources (Items economy/CompressedResource): compressed, compacted and, for the pantry three,
# refined. Compressed is the resource tied up small (a corded block of ore, a bundle of logs, a sack);
# compacted is a full block of it (framed ore, a banded log block, a crate); refined is a jar.
# The numbers are the custom model data CompressedResource gives its items: base + the resource's place in the
# enum. gui_icons.json carries the overrides (merge_gui_overrides.py puts them into the item models).
# ---------------------------------------------------------------------------------------------------------------
CMD_COMPRESSED, CMD_COMPACTED, CMD_REFINED = 8530, 8620, 8660
RESOURCE_JAVA = os.path.normpath(os.path.join(
    HERE, '..', 'src', 'main', 'java', 'de', 'aetherion', 'items', 'economy', 'CompressedResource.java'))
MODEL_DIR = os.path.join(PACK, 'assets', 'aetherion', 'models', 'item', 'pressed')
GUI_ICONS = os.path.join(HERE, 'gui_icons.json')


def sack(sign):
    c = draw(
        '................',
        '.......rr.......',
        '......4sr4......',
        '.....45rq54.....',
        '....455555543...',
        '...4555555543...',
        '..45555555554...',
        '..455555555543..',
        '.4555555555443..',
        '.4555555554433..',
        '.4555555544332..',
        '.4455555443332..',
        '..34444443332...',
        '...333333322....',
        '................',
        '................')
    stamp(c, sign, 5, 6)
    return edge(c)


def logs():
    """Three logs from the end, tied: M the bark, U the wood, T the cord."""
    c = blank()
    end = ['.4554.', '45yy43', '4yxyx3', '4yyxy2', '34xy32', '.3322.']
    stamp(c, end, 1, 8)
    stamp(c, end, 9, 8)
    stamp(c, end, 5, 2)
    stamp(c, ['r', 's', 'r'], 4, 6)
    stamp(c, ['q', 'r', 'q'], 11, 6)
    stamp(c, ['rsrrsr'], 5, 8)
    return edge(c)


def jar(sign):
    c = draw(
        '................',
        '.....rrrrrr.....',
        '.....rssssq.....',
        '......4554......',
        '.....455543.....',
        '....45555543....',
        '....5jjjjjj3....',
        '....5jjjjjj3....',
        '....5jjjjjj3....',
        '....5jjjjjj3....',
        '....45555443....',
        '....44555433....',
        '.....344432.....',
        '................',
        '................',
        '................')
    stamp(c, [r[:5] for r in sign[:4]], 5, 6)
    return edge(c)


MARKS = {
    'wheat': [' z z ', 'z z z', ' zyz ', '  y  ', '  y  '],
    'carrot': ['   zz', '  yy ', ' yy  ', 'yy   ', 'y    '],
    'potato': [' zzz ', 'zzzyz', 'zyzzz', ' zzz ', '     '],
    'sugar_cane': [' z z ', ' y z ', ' z y ', ' z z ', ' y z '],
    'nether_wart': [' z   ', 'zzz z', ' z zz', '   z ', '     '],
    'leather': ['zz zz', 'zzzzz', ' zzz ', 'zzzzz', 'zz zz'],
    'bone': ['zz   ', 'zzy  ', '  y  ', '  yzz', '   zz'],
    'string': [' zzz ', 'z   z', ' zz  ', '   z ', ' zz  '],
    'feather': ['   zz', '  zz ', ' zzy ', ' zy  ', 'y    '],
    'gunpowder': ['  z  ', ' zzz ', ' zzzz', 'zzzzz', '     '],
    'rotten_flesh': [' zzz ', 'zzyzz', 'zyzz ', ' zz  ', '     '],
    'cod': ['     ', ' zz y', 'zzzzy', ' zz y', '     '],
    'salmon': ['     ', ' zz y', 'zzzzy', ' zz y', '     '],
    'pufferfish': [' z z ', 'zzzzz', ' zyz ', 'zzzzz', ' z z '],
    'prismarine_shard': ['   z ', '  zz ', ' zzy ', ' zy  ', '     '],
}
# resource -> (kind, body ramp, mark or inner ramp)
BARK = {'oak_log': (WOOD, PALEWOOD), 'birch_log': ((0x9a9a94, 0xc8c8c0, 0xecece4), (0xb09a6a, 0xd4be8a, 0xf0e0b4)),
        'spruce_log': ((0x33221a, 0x4a3426, 0x6e5440), (0x6a4a2a, 0x8a6a40, 0xb08f62)),
        'jungle_log': ((0x4a3a1a, 0x6a5626, 0x8f7a44), (0x9a6a44, 0xc08a5c, 0xe0b084)),
        'acacia_log': ((0x55504a, 0x76706a, 0x9a948c), (0xa04a20, 0xd06a34, 0xf09a5c)),
        'dark_oak_log': ((0x24180e, 0x3a2816, 0x5a4226), (0x3a2614, 0x5a3c20, 0x80603a)),
        'mangrove_log': ((0x4a3424, 0x6a4c34, 0x8f6e50), (0x6a2020, 0x963030, 0xc05850)),
        'cherry_log': ((0x2a1a24, 0x44303a, 0x6a525c), (0xd08a9a, 0xf0b4c0, 0xffdce4)),
        'bamboo_block': ((0x4a6a1c, 0x7a9a2c, 0xb0c85a), (0xa0a040, 0xc8c860, 0xe8e890)),
        'crimson_stem': ((0x4a1428, 0x6e2038, 0x9a3a54), (0x6a2a44, 0x94405c, 0xc0607a)),
        'warped_stem': ((0x14403a, 0x1f6058, 0x3a8a80), (0x2a6a6a, 0x3f9090, 0x64b8b4))}
ORE = {'cobblestone': (STONE, STONE), 'coal': (COAL, EMBER), 'raw_iron': ((0x8a7a6a, 0xc0ac98, 0xe6d8c8), (0xc09070, 0xe8c0a0, 0xffe8d4)),
       'raw_gold': (GOLD, WHITE), 'raw_copper': (COPPER, (0x3a9a80, 0x60c8a8, 0xa0f0d4)), 'redstone': (REDSTONE, (0xff5040, 0xff9a80, 0xffd8c8)),
       'lapis': (LAPIS, (0x6a9af4, 0xa8c8ff, 0xe0ecff)), 'diamond': (DIAMOND, WHITE), 'emerald': (EMERALD, (0x6ad06a, 0xa8f090, 0xe0ffd0))}
BURLAP = (0x7a5a34, 0xa07c4c, 0xc4a070)
GOODS = {'leather': ((0x6a3a1c, 0x94582c, 0xc0844c), PARCHMENT), 'bone': (BURLAP, WHITE), 'string': (BURLAP, WHITE),
         'wheat': (BURLAP, GLOW), 'carrot': (BURLAP, (0xc85a10, 0xf08a20, 0xffc060)),
         'potato': (BURLAP, (0x8a6a2a, 0xb89444, 0xe0c070)), 'gunpowder': (BURLAP, COAL),
         'feather': (BURLAP, WHITE), 'rotten_flesh': (BURLAP, (0x7a3a1c, 0xa85a2c, 0xd08a50)),
         'cod': (BURLAP, (0x7a6a4a, 0xa89a70, 0xd8cca0)), 'salmon': (BURLAP, (0xa83a30, 0xd86050, 0xf89a88)),
         'pufferfish': (BURLAP, (0xb08a10, 0xe0b820, 0xffe060)), 'sugar_cane': (BURLAP, GREEN),
         'nether_wart': (BURLAP, (0x7a1420, 0xa82030, 0xd84a54)), 'prismarine_shard': (BURLAP, TEAL)}
CRATE = (0x6a4a2a, 0x8f6a3c, 0xb89460)


def resources():
    """[(key, input material, compacted block, compressed is a head, compacted is a head)] in enum order."""
    import re
    with open(RESOURCE_JAVA, encoding='utf-8') as f:
        text = f.read()
    out = []
    for m in re.finditer(r'^    [A-Z_0-9]+\(\s*"([a-z_0-9]+)",\s*Material\.([A-Z_0-9]+),\s*Material\.([A-Z_0-9]+),'
                         r'\s*"[^"]*",\s*"[^"]*",\s*(null|"[0-9a-f]*")(?:,\s*(null|true|false|"[0-9a-f]*"))?',
                         text, re.M):
        seventh = m.group(5) or ''
        out.append((m.group(1), m.group(2).lower(), m.group(3).lower(), m.group(4) not in ('null', '""'),
                    seventh.startswith('"') and len(seventh) > 2))
    return out


def pressed_icons(key):
    """{'compressed': (cells, ramps), 'compacted': ..., 'refined': ... (pantry only)}"""
    out = {}
    if key in ORE:
        body, glow = ORE[key]
        out['compressed'] = (cube(('small', 'cord', 'crumbs')), dict(M=body, T=PARCHMENT))
        out['compacted'] = (cube(('frame', 'core', 'glint') if key != 'cobblestone' else ('frame', 'cracks')),
                            dict(M=body, T=STEEL, U=glow))
    elif key in BARK:
        bark, wood = BARK[key]
        out['compressed'] = (logs(), dict(M=bark, U=wood, T=PARCHMENT))
        out['compacted'] = (cube(('grain', 'frame', 'glint')), dict(M=bark, U=wood, T=STEEL))
    else:
        body, ink = GOODS[key]
        mark = MARKS[key]
        out['compressed'] = (sack(mark), dict(M=body, T=INK, U=ink))
        out['compacted'] = (cube(('planks', 'glint'), sign=[' ' + r for r in mark[:4]]), dict(M=CRATE, T=STEEL, U=ink))
        if key in ('wheat', 'carrot', 'potato'):
            out['refined'] = (jar(mark), dict(M=(0x8ab0b8, 0xc0e0e4, 0xf0ffff), T=GOLD, U=ink, W=PARCHMENT))
    return out


def pressed():
    """[(file name, cells, ramps, material, custom model data)] for every pressed resource."""
    out = []
    for n, (key, inp, block, head, block_head) in enumerate(resources()):
        icons = pressed_icons(key)
        out.append(('compressed_' + key, ) + icons['compressed'] + ('player_head' if head else inp, CMD_COMPRESSED + n))
        out.append(('compacted_' + key, ) + icons['compacted']
                   + ('player_head' if block_head else block, CMD_COMPACTED + n))
        if 'refined' in icons:
            out.append(('refined_' + key, ) + icons['refined'] + (block, CMD_REFINED + n))
    return out


def main():
    import json
    os.makedirs(ICON_DIR, exist_ok=True)
    paths = []
    for name in sorted(ITEMS):
        cells, ramps = ITEMS[name]
        paint(cells, ramps).save(os.path.join(ICON_DIR, name + '.png'))
        paths.append('assets/minecraft/textures/item/%s.png' % name)
    os.makedirs(PRESSED_DIR, exist_ok=True)
    os.makedirs(MODEL_DIR, exist_ok=True)
    with open(GUI_ICONS, encoding='utf-8') as f:
        gui = json.load(f)
    for material in list(gui):
        gui[material] = [e for e in gui[material] if not e[1].startswith('aetherion:item/pressed/')]
        if not gui[material]:
            del gui[material]
    made = pressed()
    for name, cells, ramps, material, cmd in made:
        paint(cells, ramps).save(os.path.join(PRESSED_DIR, name + '.png'))
        with open(os.path.join(MODEL_DIR, name + '.json'), 'w', encoding='utf-8', newline='\n') as f:
            json.dump({'parent': 'minecraft:item/generated',
                       'textures': {'layer0': 'aetherion:item/pressed/' + name}}, f, indent=2)
            f.write('\n')
        gui.setdefault(material, []).append([cmd, 'aetherion:item/pressed/' + name])
    for material in gui:
        gui[material].sort()
    with open(GUI_ICONS, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(dict(sorted(gui.items())), f, indent=2)
        f.write('\n')
    paths += ['assets/aetherion/textures/item/pressed', 'assets/aetherion/models/item/pressed']
    with open(ICON_LIST, 'w', encoding='utf-8', newline='\n') as f:
        f.write('\n'.join(paths) + '\n')
    print('%d icons, %d pressed resources' % (len(ITEMS), len(made)))


if __name__ == '__main__':
    main()
