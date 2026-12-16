#!/usr/bin/env python3
"""
The boss plates: one top bar of its own for each boss that has one (Robb 2026-12-09: "oben bossbar beim spawnen
eines bosses, via TP eigen und passend etwas designen").

    python gen_boss_plates.py <preview_dir>     writes boss_plates_preview.png (a mock-up at 4x) for checking the art

gen_bars.py calls ``providers`` and writes the textures; nothing here writes into the pack on its own.

A plate is painted completely by glyphs in the bar's title; the bar itself is the clear BLUE one (the HUD carrier's
colour, its background sprite is empty and its progress stays 0), so nothing of the game's own bar shows:

    under   the sunk track, 182 x 7 px (two rows taller than the game's bar), with its ink outline
    lag     pale strips, as wide as the health was a moment ago (what a hit just took stays lit for a beat)
    fill    strips in the boss's colour, exactly as wide as its health in px (widths 1, 2, 4 ... 128, added up)
    over    the frame: rails, the medallion with the boss's emblem on the left, its finial on the right, what hangs
            under the bar, and the ten cuts over the fill
    pip     a small marker on the rail where the next phase starts

Geometry is gen_bars.py's: canvas x 0..181 / dy 0 is the bar's top left, the title text stands in dy -9..-2 over
x 0..181, so inside that span a plate only touches dy -1; the caps left and right of the bar are free.

Java mirror: de.aetherion.core.api.BarChrome.Plate (codepoints, cap width, window height).
"""
import math
import os
import random
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_gui_chrome import OUT, hx, mix  # noqa: E402

BAR_W = 182
WIN_H = 7                       # rows dy 0..6
TOP, BOTTOM = -6, 16
CELL_H = BOTTOM - TOP + 1       # 23
ASCENT = -2 - TOP               # 4
CAP = 34                        # px a plate reaches past each end of the bar
PLATE_W = CAP + BAR_W + CAP     # 250
CELL_W = 256

FILL_BASE = 0xE958              # + log2(width), 8 strips
PLATE_BASE = 0xE960             # + 2 * boss (under), + 2 * boss + 1 (over)
PIP = 0xE96A

BOSSES = ('troll', 'lurker', 'nugget', 'archer', 'warden')

WHITE = (255, 255, 255)
INK = hx('#0d0b12')


class Cv:
    def __init__(self):
        self.im = Image.new('RGBA', (CELL_W, CELL_H), (0, 0, 0, 0))
        self.px = self.im.load()

    def put(self, x, y, c, a=255):
        x, y = x + CAP, y - TOP
        if 0 <= x < PLATE_W and 0 <= y < CELL_H:
            if a >= 255:
                self.px[x, y] = (c[0], c[1], c[2], 255)
            else:
                r, g, b, o = self.px[x, y]
                if o == 0:
                    self.px[x, y] = (c[0], c[1], c[2], a)
                else:
                    t = a / 255.0
                    self.px[x, y] = (round(r + (c[0] - r) * t), round(g + (c[1] - g) * t), round(b + (c[2] - b) * t),
                                     max(o, a))

    def get(self, x, y):
        x, y = x + CAP, y - TOP
        return self.px[x, y] if 0 <= x < PLATE_W and 0 <= y < CELL_H else (0, 0, 0, 0)

    def hline(self, x0, x1, y, c, a=255):
        for x in range(x0, x1 + 1):
            self.put(x, y, c, a)

    def vline(self, x, y0, y1, c, a=255):
        for y in range(y0, y1 + 1):
            self.put(x, y, c, a)

    def rect(self, x0, y0, x1, y1, c, a=255):
        for y in range(y0, y1 + 1):
            self.hline(x0, x1, y, c, a)

    def shape(self, inside, x0, y0, x1, y1, ring, body, hi=None, lo=None):
        """Ink outline, a ring (lit top left, dark bottom right) and the body, for any boolean shape."""
        pts = {(x, y) for y in range(y0, y1 + 1) for x in range(x0, x1 + 1) if inside(x, y)}

        def depth(p):
            for d in range(1, 9):
                for dx in range(-d, d + 1):
                    for dy in range(-d, d + 1):
                        if max(abs(dx), abs(dy)) == d and (p[0] + dx, p[1] + dy) not in pts:
                            return d
            return 9
        for p in pts:
            d = depth(p)
            if d == 1:
                self.put(*p, INK)
            elif d == 2:
                side = (p[0] - x0) + (p[1] - y0) - (x1 - x0 + y1 - y0) / 2.0
                if hi is not None and side < -2:
                    self.put(*p, hi)
                elif lo is not None and side > 2:
                    self.put(*p, lo)
                else:
                    self.put(*p, ring)
            else:
                self.put(*p, body(*p) if callable(body) else body)

    def art(self, x0, y0, rows, colours):
        for y, row in enumerate(rows):
            for x, ch in enumerate(row):
                if ch in colours:
                    self.put(x0 + x, y0 + y, colours[ch])

    def pinned(self):
        """The glyph's advance is its last painted column + 1: an alpha-1 pixel pins it to the plate's width."""
        x, y = PLATE_W - 1, 0
        if not any(self.px[x, yy][3] for yy in range(CELL_H)):
            self.px[x, y] = (0, 0, 0, 1)
        return self.im


def circle(cx, cy, r):
    return lambda x, y: (x - cx) ** 2 + (y - cy) ** 2 <= r * r


# ----------------------------------------------------------------------------- what every plate shares

def under(hue):
    """The sunk track: darker at its upper lip, a hair of the boss's colour in the well."""
    cv = Cv()
    well = mix(hx('#100e15'), hue, 0.14)
    cv.rect(-1, -1, BAR_W, WIN_H, INK)
    for y in range(WIN_H):
        t = (0.0, 0.25, 0.55, 0.75, 0.9, 1.0, 0.8)[y]
        cv.hline(0, BAR_W - 1, y, mix(hx('#07060a'), well, t))
    for x in (-1, BAR_W):
        cv.put(x, -1, (0, 0, 0), 0)
        cv.px[x + CAP, -1 - TOP] = (0, 0, 0, 0)
        cv.px[x + CAP, WIN_H - TOP] = (0, 0, 0, 0)
    return cv.pinned()


def cuts(cv, shade=95, gloss=38):
    """Over the fill: ten cuts, a lit upper edge and a shaded lower one (the fill itself is flat strips)."""
    cv.hline(0, BAR_W - 1, 0, WHITE, gloss)
    cv.hline(0, BAR_W - 1, WIN_H - 1, INK, 70)
    for k in range(1, 10):
        x = round(BAR_W * k / 10.0) - 1
        cv.vline(x, 0, WIN_H - 1, INK, shade)
        cv.vline(x + 1, 1, WIN_H - 2, WHITE, 22)


def rails(cv, top, bottom):
    for x in range(-1, BAR_W + 1):
        cv.put(x, -1, top(x) if callable(top) else top)
        cv.put(x, WIN_H, bottom(x) if callable(bottom) else bottom)
    for x in range(0, BAR_W):
        cv.put(x, WIN_H + 1, INK, 150)


def medallion(cv, ring, hi, lo, body, cx=-15, cy=3, r=9.4):
    cv.shape(circle(cx, cy, r), cx - 10, cy - 10, cx + 10, cy + 10, ring, body, hi, lo)
    # the collar that joins it to the bar
    for y in range(0, WIN_H):
        cv.put(-2, y, lo)
        cv.put(-3, y, ring)
        cv.put(-4, y, hi if y < 3 else ring)
    cv.vline(-1, 0, WIN_H - 1, INK)


def collar_right(cv, ring, hi, lo):
    cv.vline(BAR_W, 0, WIN_H - 1, INK)
    for y in range(0, WIN_H):
        cv.put(BAR_W + 1, y, hi if y < 3 else ring)
        cv.put(BAR_W + 2, y, ring)
        cv.put(BAR_W + 3, y, lo)
    cv.vline(BAR_W + 4, -1, WIN_H, INK)


# ----------------------------------------------------------------------------- Bridge Troll: gold, chain, coins

GOLD = hx('#f2c14a')
GOLD_HI = hx('#fff0a8')
GOLD_LO = hx('#9c6a1c')
GOLD_DEEP = hx('#5a3a10')


def chain(cv, x, y0, links, a=GOLD, b=GOLD_LO):
    for i in range(links):
        y = y0 + i * 2
        cv.put(x, y, a if i % 2 == 0 else b)
        cv.put(x, y + 1, b if i % 2 == 0 else a)
        cv.put(x - 1, y, INK, 120)
        cv.put(x + 1, y, INK, 120)


def coin(cv, cx, cy):
    cv.art(cx - 2, cy - 2, ['.###.', '#+++#', '#+o+#', '#+++#', '.###.'], {'#': GOLD_LO, '+': GOLD, 'o': GOLD_HI})


def over_troll():
    cv = Cv()
    rivet = lambda base: (lambda x: GOLD_HI if x % 13 == 6 else base)
    rails(cv, rivet(mix(GOLD, WHITE, 0.25)), rivet(GOLD_LO))
    cuts(cv)
    medallion(cv, GOLD, GOLD_HI, GOLD_LO, mix(GOLD_DEEP, OUT, 0.35))
    # the toll coin: a hole in the middle, square, as on the coins he leaks
    cv.art(-19, -1, ['..#####..', '.#+++++#.', '#++---++#', '#+-ooo-+#', '#+-ooo-+#', '#+-ooo-+#', '#++---++#',
                     '.#+++++#.', '..#####..'],
           {'#': GOLD_LO, '+': GOLD, '-': GOLD_HI, 'o': hx('#1a1208')})
    # two links of the toll chain run off to the left
    for i, x in enumerate(range(-33, -25, 3)):
        cv.art(x, 2, ['.#.', '#.#', '.#.'], {'#': GOLD if i % 2 == 0 else GOLD_LO})
    cv.put(-25, 3, GOLD_LO)
    # right: a stack of coins on its side
    collar_right(cv, GOLD, GOLD_HI, GOLD_LO)
    for i, x in enumerate(range(BAR_W + 6, BAR_W + 24, 4)):
        h = (5, 6, 6, 5, 4)[i]
        cv.shape(lambda px, py, x=x, h=h: x <= px <= x + 3 and abs(py - 3) <= h, x, 3 - h, x + 3, 3 + h,
                 GOLD, mix(GOLD, GOLD_LO, 0.5), GOLD_HI, GOLD_LO)
    # under the bar: three chains, a coin on each
    for q, links in ((1, 2), (2, 3), (3, 2)):
        x = round(BAR_W * q / 4.0) - 1
        chain(cv, x, WIN_H + 1, links)
        coin(cv, x, WIN_H + 1 + links * 2 + 2)
    return cv.pinned()


# ----------------------------------------------------------------------------- Hollow Lurker: ink, sculk, fangs

CYAN = hx('#28d6cc')
PALE = hx('#a0faf4')
DEEP = hx('#12464c')
BLACK = hx('#06090b')


def over_lurker():
    cv = Cv()
    rng = random.Random(41)
    glint = lambda x: CYAN if x % 23 in (4, 5) else (DEEP if x % 7 == 3 else BLACK)
    rails(cv, glint, lambda x: DEEP if x % 11 == 5 else BLACK)
    cuts(cv, shade=120, gloss=26)
    medallion(cv, DEEP, CYAN, BLACK, BLACK)
    # the eye that waits below: a slit, lit round its rim
    cv.art(-19, -1, ['.........', '..#####..', '.#+++++#.', '#++-o-++#', '#++-o-++#', '#++-o-++#', '.#+++++#.',
                     '..#####..', '.........'],
           {'#': DEEP, '+': CYAN, '-': PALE, 'o': BLACK})
    # fangs close over the bar's ends
    for side, x0 in ((1, -1), (-1, BAR_W)):
        for i in range(3):
            x = x0 + side * (2 + i * 4) if side == 1 else x0 - (2 + i * 4)
            if 0 <= x < BAR_W:
                cv.put(x, 0, BLACK)
                cv.put(x, 1, BLACK, 200)
                cv.put(x + side, 0, BLACK, 160)
                cv.put(x, WIN_H - 1, BLACK)
                cv.put(x, WIN_H - 2, BLACK, 200)
    # left: tendrils reaching away from the eye
    for y, n in ((0, 7), (3, 9), (6, 6)):
        for i in range(n):
            cv.put(-26 - i, y + (1 if i > n // 2 else 0), BLACK if i < n - 2 else DEEP)
        cv.put(-26 - n, y + 1, CYAN, 200)
    # right: a hooked claw
    collar_right(cv, DEEP, CYAN, BLACK)
    fang = lambda x, y: 0 <= x - (BAR_W + 5) <= 24 and -3 - (24 - (x - (BAR_W + 5))) * 0.12 <= y - 3 \
        <= (24 - (x - (BAR_W + 5))) * 0.42
    cv.shape(fang, BAR_W + 5, -4, BAR_W + 30, 14, BLACK, BLACK, DEEP, BLACK)
    for x in range(BAR_W + 8, BAR_W + 22, 3):
        cv.put(x, 1, CYAN, 230 - (x - BAR_W) * 6)
    cv.put(BAR_W + 28, 3, PALE)
    # under the bar: it drips
    x = 3
    while x < BAR_W - 2:
        n = rng.choice((1, 2, 2, 3, 4, 6))
        for i in range(n):
            cv.put(x, WIN_H + 1 + i, BLACK, 255 - i * 22)
        cv.put(x, WIN_H + 1 + n, CYAN if n >= 3 else DEEP, 220)
        x += rng.choice((5, 7, 9, 12))
    return cv.pinned()


# ----------------------------------------------------------------------------- McNugget: straw, shell, feathers

YOLK = hx('#ffc233')
STRAW = hx('#e2c462')
STRAW_LO = hx('#a8842e')
SHELL = hx('#f6efe0')
SHELL_LO = hx('#c9b99a')
COMB = hx('#e0443a')


def feather(cv, x0, y0, flip=False):
    rows = ['......##..', '....##++#.', '..##++++#.', '.#++++-+#.', '#++--+##..', '.###+#....', '....#.....']
    if flip:
        rows = [r[::-1] for r in rows]
    cv.art(x0, y0, rows, {'#': SHELL_LO, '+': SHELL, '-': YOLK})


def over_nugget():
    cv = Cv()
    rng = random.Random(7)
    straw = lambda x: STRAW if (x * 7 + 3) % 5 else STRAW_LO
    rails(cv, lambda x: mix(straw(x), WHITE, 0.2), lambda x: mix(straw(x + 2), OUT, 0.2))
    cuts(cv, shade=80, gloss=44)
    medallion(cv, STRAW, mix(STRAW, WHITE, 0.4), STRAW_LO, hx('#3a2a12'))
    # the egg, cracked
    cv.art(-19, -2, ['...###...', '..#+++#..', '.#+++++#.', '.#++o++#.', '#++o+o++#', '#+o+++o+#', '#+++++++#',
                     '#+++++++#', '.#+++++#.', '..#####..'],
           {'#': SHELL_LO, '+': SHELL, 'o': hx('#5a3a10')})
    # a tiny crown on the medallion
    cv.art(-18, -6, ['#.#.#.#', '#######'], {'#': hx('#f2c14a')})
    cv.put(-15, -6, COMB)
    # left: two feathers
    feather(cv, -34, -3)
    feather(cv, -34, 4)
    # right: the comb and a feather
    collar_right(cv, STRAW, mix(STRAW, WHITE, 0.4), STRAW_LO)
    feather(cv, BAR_W + 6, -4, flip=True)
    feather(cv, BAR_W + 10, 3, flip=True)
    # under the bar: straw sticking out, a feather drifting
    x = 2
    while x < BAR_W - 2:
        n = rng.choice((1, 1, 2, 3))
        lean = rng.choice((-1, 0, 1))
        for i in range(n):
            cv.put(x + (lean if i == n - 1 else 0), WIN_H + 1 + i, STRAW if i % 2 == 0 else STRAW_LO)
        x += rng.choice((3, 4, 6, 9))
    return cv.pinned()


# ----------------------------------------------------------------------------- Skuldugery: char, ember, an arrow

EMBER = hx('#ff761c')
EMBER_HI = hx('#ffce5a')
CHAR = hx('#221c1a')
SOOT = hx('#46403c')
BONE = hx('#e8e2d4')
BONE_LO = hx('#a89e8c')


def over_archer():
    cv = Cv()
    rng = random.Random(19)
    crack = lambda x: EMBER if (x * 31 + 7) % 17 == 0 else (EMBER_HI if (x * 13) % 41 == 0 else
                                                           (SOOT if x % 3 == 0 else CHAR))
    rails(cv, crack, lambda x: crack(x + 5))
    cuts(cv, shade=110, gloss=30)
    medallion(cv, SOOT, mix(SOOT, WHITE, 0.25), CHAR, hx('#120e0d'))
    # the skull, its eyes still burning
    cv.art(-19, -2, ['..#####..', '.#+++++#.', '#+++++++#', '#+oo+oo+#', '#+oe+eo+#', '.#++o++#.', '..#+++#..',
                     '..#-#-#..', '...#.#...'],
           {'#': BONE_LO, '+': BONE, 'o': hx('#3a1208'), 'e': EMBER, '-': hx('#6a6052')})
    # left: the fletching of the arrow the whole bar is
    for i, (dy, n) in enumerate(((-3, 6), (-1, 8), (5, 8), (7, 6))):
        for k in range(n):
            cv.put(-26 - k, 3 + dy + (-1 if dy < 0 else 1) * (k // 3), BONE if k % 2 == 0 else BONE_LO)
    cv.hline(-33, -25, 3, SOOT)
    # right: its head, still glowing at the edge
    collar_right(cv, SOOT, mix(SOOT, WHITE, 0.25), CHAR)
    head = lambda x, y: 0 <= x - (BAR_W + 5) <= 24 and abs(y - 3) <= (24 - (x - (BAR_W + 5))) * 0.36
    cv.shape(head, BAR_W + 5, -6, BAR_W + 30, 12, SOOT, CHAR, EMBER_HI, EMBER)
    cv.hline(BAR_W + 7, BAR_W + 20, 3, mix(SOOT, WHITE, 0.2))
    # under the bar: embers fall
    x = 4
    while x < BAR_W - 2:
        y = WIN_H + 2 + rng.randrange(0, 7)
        cv.put(x, y, EMBER_HI if rng.random() < 0.3 else EMBER, rng.choice((255, 220, 170, 120)))
        if rng.random() < 0.4:
            cv.put(x, y - 1, EMBER, 90)
        x += rng.choice((4, 6, 7, 10, 13))
    return cv.pinned()


# ----------------------------------------------------------------------------- Pathwarden: steel, azure, crimson

AZURE = hx('#50b4ff')
AZURE_LO = hx('#2a6aa8')
CRIM = hx('#dc2837')
CRIM_LO = hx('#7a1620')
STEEL = hx('#d8dce6')
STEEL_LO = hx('#7c8496')


def over_warden():
    cv = Cv()
    half = BAR_W // 2
    top = lambda x: STEEL if abs(x - half) <= 1 else (mix(AZURE, WHITE, 0.2) if x < half else mix(CRIM, WHITE, 0.2))
    bottom = lambda x: STEEL_LO if abs(x - half) <= 1 else (AZURE_LO if x < half else CRIM_LO)
    rails(cv, top, bottom)
    cuts(cv, shade=85, gloss=48)
    medallion(cv, STEEL, WHITE, STEEL_LO, hx('#141822'))
    # the scales: one pan azure, one crimson
    cv.art(-19, -2, ['....#....', '.###+###.', '.#..#..#.', '.#..#..#.', '###.#.###', '#a#.#.#c#', '###.#.###',
                     '....#....', '..#####..'],
           {'#': STEEL, '+': WHITE, 'a': AZURE, 'c': CRIM})
    # left: the hilt
    cv.shape(lambda x, y: -34 <= x <= -26 and abs(y - 3) <= 1, -34, 2, -26, 4, STEEL, STEEL_LO, WHITE, STEEL_LO)
    cv.shape(lambda x, y: -27 <= x <= -25 and abs(y - 3) <= 6, -27, -3, -25, 9, STEEL, AZURE_LO, WHITE, STEEL_LO)
    cv.put(-34, 3, AZURE)
    # right: the blade, azure on one edge, crimson on the other
    collar_right(cv, STEEL, WHITE, STEEL_LO)
    blade = lambda x, y: 0 <= x - (BAR_W + 5) <= 28 and abs(y - 3) <= min(4, (28 - (x - (BAR_W + 5))) * 0.5)
    cv.shape(blade, BAR_W + 5, -2, BAR_W + 34, 8, STEEL, mix(STEEL, STEEL_LO, 0.4), WHITE, STEEL_LO)
    for x in range(BAR_W + 7, BAR_W + 27):
        cv.put(x, 0, AZURE)
        cv.put(x, 6, CRIM)
    cv.hline(BAR_W + 7, BAR_W + 29, 3, WHITE)
    # under the bar: seal ribbons at the quarters, azure and crimson by turns
    for q in (1, 2, 3):
        x = round(BAR_W * q / 4.0) - 1
        a, b = (AZURE, AZURE_LO) if q != 2 else (STEEL, STEEL_LO)
        c, d = (CRIM, CRIM_LO) if q != 2 else (STEEL, STEEL_LO)
        for i in range(5 if q == 2 else 4):
            cv.put(x - 1, WIN_H + 1 + i, a if i < 3 else b)
            cv.put(x, WIN_H + 1 + i, INK, 140)
            cv.put(x + 1, WIN_H + 1 + i, c if i < 3 else d)
    return cv.pinned()


# ============================================================================= the Exile bosses' plates
# A second sheet (plates_exile.png, from EXILE_BASE): the first one's code points end at the pip.

EXILE = ('sun', 'saint', 'herald', 'helios', 'unbroken', 'nihil', 'aetherion')
EXILE_BASE = 0xE96B             # + 2 * boss (under), + 2 * boss + 1 (over)

VIOLET = hx('#8d4dff')
VIOLET_HI = hx('#e6d4ff')
VIOLET_LO = hx('#4a1f9a')
IVORY = hx('#f1eadc')
IVORY_LO = hx('#b9ab98')
ROSE = hx('#da1e2e')
SUNSTEEL = hx('#3c3e56')
SUNSTEEL_HI = hx('#6b6e92')
SUNSTEEL_LO = hx('#22233a')
ROCK = hx('#4a4a52')
ROCK_HI = hx('#70707c')
ROCK_LO = hx('#26262b')
VOID = hx('#0c0914')
HIDE = hx('#2e2932')
HIDE_HI = hx('#4a4353')
HIDE_LO = hx('#17141b')
HOT = hx('#fff3c4')


def pendants(cv, draw, quarters=(1, 2, 3)):
    for q in quarters:
        draw(round(BAR_W * q / 4.0) - 1, q)


def over_sun():
    """The Hollow Sun: steel and gold, a sun with nothing in its middle, the mace, rays that hang."""
    cv = Cv()
    rails(cv, lambda x: GOLD_HI if x % 17 == 8 else GOLD, lambda x: GOLD_LO if x % 17 != 8 else GOLD)
    cuts(cv, shade=90, gloss=44)
    medallion(cv, SUNSTEEL_HI, WHITE, SUNSTEEL_LO, hx('#141522'))
    cv.art(-20, -2, ['....+....', '.+..+..+.', '..#####..', '..#ooo#..', '++#o.o#++', '..#ooo#..', '..#####..',
                     '.+..+..+.', '....+....'],
           {'#': GOLD, '+': GOLD_HI, 'o': GOLD_LO, '.': None} if False else {'#': GOLD, '+': GOLD_HI, 'o': hx('#08070c')})
    for i, x in enumerate(range(-33, -26, 3)):
        cv.vline(x, 1 + (i % 2), 5 - (i % 2), GOLD if i % 2 else GOLD_HI)
    collar_right(cv, GOLD, GOLD_HI, GOLD_LO)
    # right: the mace, its flanged head
    cv.rect(BAR_W + 5, 2, BAR_W + 18, 4, SUNSTEEL)
    cv.hline(BAR_W + 5, BAR_W + 18, 2, SUNSTEEL_HI)
    for x in (BAR_W + 8, BAR_W + 13):
        cv.vline(x, 1, 5, GOLD)
    head = lambda x, y: abs(x - (BAR_W + 25)) <= 5 and abs(y - 3) <= 6 - abs(x - (BAR_W + 25)) // 2
    cv.shape(head, BAR_W + 19, -4, BAR_W + 31, 10, GOLD, SUNSTEEL, GOLD_HI, GOLD_LO)
    cv.art(BAR_W + 23, 1, ['.+.', '+o+', '+o+', '+o+', '.+.'], {'+': GOLD_HI, 'o': HOT})
    pendants(cv, lambda x, q: [cv.vline(x + d, WIN_H + 1, WIN_H + (6 if d == 0 else 3), GOLD_HI if d == 0 else GOLD) for d in (-2, 0, 2)])
    return cv.pinned()


def over_saint():
    """Seraphine: porcelain and gold thread, her face, a needle, threads that hang with a bead of red."""
    cv = Cv()
    rails(cv, lambda x: GOLD if x % 9 == 4 else IVORY, lambda x: IVORY_LO)
    cuts(cv, shade=70, gloss=60)
    medallion(cv, IVORY, WHITE, IVORY_LO, hx('#1a1216'))
    cv.art(-20, -2, ['.#######.', '#+++++++#', '#+++++++#', '#+r+++r+#', '#+++++++#', '#+p+++p+#', '#+++m+++#',
                     '.#+++++#.', '..#####..'],
           {'#': GOLD, '+': IVORY, 'r': ROSE, 'p': hx('#e9a9a0'), 'm': hx('#b42626')})
    cv.hline(-34, -26, 3, hx('#cfd3da'))
    cv.put(-34, 3, WHITE)
    cv.art(-27, 2, ['#', '.', '#'], {'#': GOLD})
    collar_right(cv, GOLD, GOLD_HI, GOLD_LO)
    cv.hline(BAR_W + 5, BAR_W + 30, 3, hx('#cfd3da'))
    cv.hline(BAR_W + 5, BAR_W + 9, 2, GOLD)
    cv.hline(BAR_W + 5, BAR_W + 9, 4, GOLD)
    cv.put(BAR_W + 31, 3, WHITE)
    for i in range(6):
        cv.put(BAR_W + 10 + i * 3, 5 + (i % 2), ROSE, 200)

    def thread(x, q):
        n = (5, 7, 5)[q - 1]
        cv.vline(x, WIN_H + 1, WIN_H + n, GOLD, 220)
        cv.put(x, WIN_H + n + 1, ROSE)
    pendants(cv, thread)
    return cv.pinned()


def over_herald():
    """The Herald: sun-steel, the helm with its slit of light, a blade of pale stone edged in gold."""
    cv = Cv()
    rails(cv, lambda x: GOLD if x % 26 < 3 else SUNSTEEL_HI, lambda x: GOLD_LO if x % 26 < 3 else SUNSTEEL_LO)
    cuts(cv, shade=95, gloss=40)
    medallion(cv, GOLD, GOLD_HI, GOLD_LO, hx('#141522'))
    cv.art(-20, -2, ['...+g+...', '..#####..', '.#######.', '.#hhhhh#.', '.#######.', '.##.#.##.', '.##.#.##.',
                     '..#.#.#..', '.........'],
           {'#': SUNSTEEL_HI, 'h': HOT, 'g': GOLD_HI, '+': GOLD})
    for i, x in enumerate(range(-33, -26, 2)):
        cv.vline(x, 2 - (i % 2), 4 + (i % 2), GOLD)
    collar_right(cv, GOLD, GOLD_HI, GOLD_LO)
    cv.rect(BAR_W + 5, 2, BAR_W + 8, 4, SUNSTEEL)
    cv.vline(BAR_W + 9, -1, 7, GOLD)
    blade = lambda x, y: 0 <= x - (BAR_W + 10) <= 23 and abs(y - 3) <= min(2, (23 - (x - (BAR_W + 10))) * 0.5)
    cv.shape(blade, BAR_W + 10, 0, BAR_W + 34, 6, IVORY, IVORY, WHITE, GOLD)
    cv.hline(BAR_W + 11, BAR_W + 30, 3, GOLD_HI)
    pendants(cv, lambda x, q: cv.art(x - 1, WIN_H + 1, ['###', '.#.', '.+.'], {'#': GOLD, '+': HOT}))
    return cv.pinned()


def over_helios():
    """Helios: gold and white fire, the mask under its crown of rays, a sun that sets at the other end."""
    cv = Cv()
    rails(cv, lambda x: HOT if x % 11 == 5 else GOLD_HI, lambda x: GOLD)
    cuts(cv, shade=80, gloss=70)
    medallion(cv, GOLD_HI, WHITE, GOLD, hx('#1c1408'))
    cv.art(-20, -3, ['+.+.+.+.+', '.+.+++.+.', '..#####..', '.#eeeee#.', '.#b#e#b#.', '.#eg.ge#.', '.#eg#ge#.',
                     '..#e-e#..', '...###...'],
           {'+': GOLD_HI, '#': GOLD, 'e': IVORY, 'b': hx('#08070c'), 'g': GOLD_HI, '-': hx('#3a2a1a')})
    for i, x in enumerate(range(-34, -26, 2)):
        cv.put(x, 3, HOT if i % 2 else GOLD_HI)
    collar_right(cv, GOLD_HI, WHITE, GOLD)
    cv.shape(circle(BAR_W + 17, 3, 6.4), BAR_W + 10, -4, BAR_W + 24, 10, GOLD_HI, HOT, WHITE, GOLD)
    for dx, dy in ((-9, 0), (9, 0), (0, -8), (0, 8), (-7, -6), (7, -6), (-7, 6), (7, 6)):
        cv.put(BAR_W + 17 + dx, 3 + dy, GOLD_HI)
        cv.put(BAR_W + 17 + dx - (1 if dx > 0 else -1 if dx < 0 else 0), 3 + dy - (1 if dy > 0 else -1 if dy < 0 else 0), GOLD)
    pendants(cv, lambda x, q: [cv.put(x + d, WIN_H + 1 + abs(d), GOLD_HI if d == 0 else GOLD) for d in (-3, -2, -1, 0, 1, 2, 3)]
             + [cv.vline(x, WIN_H + 1, WIN_H + 4, HOT)])
    return cv.pinned()


def over_unbroken():
    """The Unbroken: carved rock, the seam of violet where it broke, the helm, a fist."""
    cv = Cv()
    rails(cv, lambda x: ROCK_HI if (x * 7) % 5 else ROCK, lambda x: ROCK_LO)
    cuts(cv, shade=110, gloss=26)
    medallion(cv, ROCK, ROCK_HI, ROCK_LO, hx('#121216'))
    cv.art(-20, -2, ['..#####..', '.#######.', '.#######.', '.#vvvvv#.', '.#######.', '.###.###.', '.###.###.',
                     '..##.##..', '.........'],
           {'#': ROCK_HI, 'v': VIOLET_HI})
    cv.art(-33, 0, ['.#.#.', '#####', '#####', '#####', '.###.', '..#..'], {'#': ROCK})
    collar_right(cv, ROCK, ROCK_HI, ROCK_LO)
    fist = lambda x, y: 0 <= x - (BAR_W + 6) <= 20 and abs(y - 3) <= (5 if x - (BAR_W + 6) > 6 else 3)
    cv.shape(fist, BAR_W + 6, -2, BAR_W + 26, 8, ROCK, mix(ROCK, ROCK_LO, 0.5), ROCK_HI, ROCK_LO)
    for y in (0, 3, 6):
        cv.hline(BAR_W + 20, BAR_W + 24, y, ROCK_LO)
    cv.vline(BAR_W + 12, 1, 5, VIOLET)
    # the seam: a crack of light that runs along the lower rail
    for x in range(8, BAR_W - 8, 3):
        cv.put(x, WIN_H + ((x // 3) % 2), VIOLET if (x // 3) % 4 else VIOLET_HI)
    pendants(cv, lambda x, q: cv.art(x - 1, WIN_H + 1, ['###', '.#.', '.v.', '.#.'], {'#': ROCK, 'v': VIOLET_HI}))
    return cv.pinned()


def over_nihil():
    """Nihil: the void with stars in it, an eye that opens, fangs along the far end."""
    cv = Cv()
    rnd = random.Random(7)
    rails(cv, lambda x: VIOLET_HI if x % 23 == 11 else VIOLET_LO, lambda x: VOID)
    cuts(cv, shade=120, gloss=30)
    medallion(cv, VIOLET_LO, VIOLET, VOID, VOID)
    cv.art(-20, -1, ['..#####..', '.#vvvvv#.', '#vvhkhvv#', '#vhhkhhv#', '#vvhkhvv#', '.#vvvvv#.', '..#####..'],
           {'#': VIOLET_LO, 'v': VIOLET, 'h': VIOLET_HI, 'k': VOID})
    for _ in range(9):
        cv.put(rnd.randint(-34, -26), rnd.randint(-3, 9), VIOLET_HI, 200)
    collar_right(cv, VIOLET_LO, VIOLET, VOID)
    jaw = lambda x, y: 0 <= x - (BAR_W + 5) <= 28 and abs(y - 3) <= 2
    cv.shape(jaw, BAR_W + 5, 1, BAR_W + 33, 5, VIOLET_LO, VOID, VIOLET, VOID)
    for i, x in enumerate(range(BAR_W + 7, BAR_W + 32, 4)):
        n = 4 if i % 2 == 0 else 3
        for d in range(n):
            cv.put(x, 6 + d, VIOLET_HI if d < n - 1 else WHITE)
            cv.put(x, 0 - d, VIOLET_HI if d < n - 1 else WHITE)
    for x in range(4, BAR_W - 3):
        if rnd.random() < 0.07:
            cv.put(x, WIN_H + 1 + rnd.randint(0, 3), VIOLET_HI, 210)
    pendants(cv, lambda x, q: cv.art(x - 1, WIN_H + 1, ['#.#', '#.#', '.#.', '.+.'], {'#': VIOLET, '+': WHITE}))
    return cv.pinned()


def over_aetherion():
    """Aetherion: black scales with embers in the seams, the horned head, a wing, sparks that fall."""
    cv = Cv()
    rnd = random.Random(11)
    rails(cv, lambda x: EMBER if x % 8 == 3 else HIDE_HI, lambda x: EMBER_HI if x % 16 == 7 else HIDE_LO)
    cuts(cv, shade=105, gloss=30)
    medallion(cv, HIDE_HI, EMBER, HIDE_LO, hx('#120a08'))
    cv.art(-21, -3, ['h.......h', 'hh.....hh', '.h#####h.', '.#######.', '.#e###e#.', '.#######.', '..#####..',
                     '..#.#.#..', '...#.#...'],
           {'#': HIDE_HI, 'h': BONE, 'e': EMBER_HI})
    for i, x in enumerate(range(-34, -27, 2)):
        cv.art(x, 2 + (i % 2), ['#', '+'], {'#': HIDE_HI, '+': EMBER})
    collar_right(cv, HIDE_HI, EMBER, HIDE_LO)
    wing = lambda x, y: 0 <= x - (BAR_W + 5) <= 28 and -4 + (x - (BAR_W + 5)) * 0.18 <= y <= 3 + min(6, (x - (BAR_W + 5)) * 0.5) * (1 if (x - (BAR_W + 5)) < 22 else 0.4)
    cv.shape(wing, BAR_W + 5, -5, BAR_W + 34, 10, HIDE_HI, hx('#4a1c1c'), EMBER, HIDE_LO)
    for x in (BAR_W + 12, BAR_W + 19, BAR_W + 26):
        cv.vline(x, 0, 6, HIDE_LO)
    for x in range(4, BAR_W - 3):
        if rnd.random() < 0.08:
            cv.put(x, WIN_H + 1 + rnd.randint(0, 4), EMBER_HI if rnd.random() < 0.4 else EMBER, 220)
    pendants(cv, lambda x, q: cv.art(x - 1, WIN_H + 1, ['#.#', '###', '.#.', '.e.'], {'#': HIDE_HI, 'e': EMBER_HI}))
    return cv.pinned()


EXILE_OVER = {'sun': over_sun, 'saint': over_saint, 'herald': over_herald, 'helios': over_helios,
              'unbroken': over_unbroken, 'nihil': over_nihil, 'aetherion': over_aetherion}
EXILE_HUE = {'sun': GOLD, 'saint': hx('#e83a4a'), 'herald': GOLD, 'helios': HOT, 'unbroken': VIOLET, 'nihil': VIOLET,
             'aetherion': EMBER}

# ============================================================================= the Deep's bosses' plates
# A third sheet (plates_deep.png, from DUNGEON_BASE, right behind the Exile's): one row pair per floor boss of the
# dungeons. Six code points are kept for the three of them (E979 .. E97E, BarChrome.PLATE_LAST).

DUNGEON = ('sentinel', 'frostbound', 'sovereign')
DUNGEON_BASE = 0xE979              # + 2 * boss (under), + 2 * boss + 1 (over)

IRON = hx('#4b4f57')
IRON_HI = hx('#8d929c')
IRON_LO = hx('#2b2d33')
RUST = hx('#74452c')
BRASS = hx('#a07c34')
BRASS_HI = hx('#e0c070')
BRASS_LO = hx('#5e4619')
TALLOW = hx('#ffb44a')
FLAME = hx('#fff0c4')
CELL = hx('#0f0d10')


def over_sentinel():
    """The Sentinel: the bar is a barred window with tallow light behind it. Riveted iron, the padlock that is its
    head, the brass key, and what hangs in the Counting Hall: shackles and a cage."""
    cv = Cv()
    rnd = random.Random(5)
    rivet = lambda base, lit: (lambda x: lit if x % 13 == 6 else (RUST if rnd.random() < 0.07 else base))
    rails(cv, rivet(IRON_HI, WHITE), rivet(IRON_LO, IRON))
    # the bars of the window: nine of them where other plates only have cuts
    cv.hline(0, BAR_W - 1, 0, WHITE, 30)
    cv.hline(0, BAR_W - 1, WIN_H - 1, INK, 80)
    for k in range(1, 10):
        x = round(BAR_W * k / 10.0) - 1
        cv.vline(x - 1, 0, WIN_H - 1, INK, 110)
        cv.vline(x, 0, WIN_H - 1, IRON_LO)
        cv.vline(x + 1, 0, WIN_H - 1, IRON_HI, 235)
        cv.vline(x + 2, 0, WIN_H - 1, INK, 60)
    medallion(cv, IRON, IRON_HI, IRON_LO, CELL)
    # the padlock: shackle, body, and the keyhole it looks out of
    cv.art(-19, -3, ['..#####..', '.##...##.', '.#.....#.', '.#.....#.', '+++++++++', '+===o===+', '+==ooo==+',
                     '+===o===+', '+===o===+', '+=======+', '.+++++++.'],
           {'#': IRON_HI, '+': IRON, '=': mix(IRON, IRON_HI, 0.55), 'o': TALLOW})
    cv.put(-15, 3, FLAME)
    # a broken chain runs off to the left, its last link open
    for i, x in enumerate(range(-33, -25, 3)):
        cv.art(x, 2, ['.#.', '#.#', '.#.'] if i else ['.#.', '..#', '.#.'], {'#': IRON_HI if i % 2 == 0 else IRON})
    cv.put(-25, 3, IRON)
    # right: the key as long as a man, bit at the bar, bow at the far end
    collar_right(cv, IRON, IRON_HI, IRON_LO)
    x0 = BAR_W + 6
    cv.rect(x0 - 1, 2, x0 + 16, 4, INK)
    cv.hline(x0, x0 + 16, 3, BRASS)
    cv.hline(x0, x0 + 16, 2, BRASS_HI, 200)
    cv.art(x0 + 1, 4, ['#####', '#+#+#', '#.#+#', '..#.#'], {'#': BRASS_LO, '+': BRASS})
    cv.art(x0 + 1, 5, ['.....', '.+.+.', '...+.'], {'+': BRASS_HI})
    bx = x0 + 21
    cv.shape(lambda x, y: (x - bx) ** 2 + (y - 3) ** 2 <= 31.0, bx - 6, -3, bx + 6, 9, BRASS, BRASS, BRASS_HI, BRASS_LO)
    for y in range(0, 7):
        for x in range(bx - 3, bx + 4):
            if (x - bx) ** 2 + (y - 3) ** 2 <= 5.0:
                cv.px[x + CAP, y - TOP] = (INK[0], INK[1], INK[2], 255)
    for x in (x0 + 8, x0 + 11):
        cv.vline(x, 2, 4, BRASS_LO)
    # under the bar: a shackle on a chain at each quarter, a cage in the middle
    for q in (1, 3):
        x = round(BAR_W * q / 4.0) - 1
        chain(cv, x, WIN_H + 1, 2, IRON_HI, IRON)
        cv.art(x - 2, WIN_H + 5, ['.###.', '#...#', '#...#', '.#.#.'], {'#': IRON_HI})
        cv.put(x - 2, WIN_H + 6, IRON)
        cv.put(x + 2, WIN_H + 7, IRON)
    x = round(BAR_W / 2.0) - 1
    chain(cv, x, WIN_H + 1, 1, IRON_HI, IRON)
    cv.art(x - 3, WIN_H + 3, ['..###..', '.#####.', '#.#.#.#', '#.#.#.#', '#.#o#.#', '#######'],
           {'#': IRON_HI, 'o': TALLOW})
    for dx in (-3, 3):
        for dy in (5, 6, 7):
            cv.put(x + dx, WIN_H + dy, IRON)
    return cv.pinned()


ICE = hx('#9fd8ff')
ICE_HI = hx('#e6f7ff')
ICE_LO = hx('#4f8cc4')
COLDSTEEL = hx('#6f86a0')
COLDSTEEL_HI = hx('#c2d4e6')
COLDSTEEL_LO = hx('#34455c')
NIGHTICE = hx('#081321')


def icicle(cv, x, y0, length, wide=False):
    """An icicle hanging from y0: pale, lit on its left, a drop of light at the tip."""
    for i in range(length):
        y = y0 + i
        half = 1 if wide and i < length * 0.45 else 0
        for dx in range(-half, half + 1):
            cv.put(x + dx, y, ICE_HI if dx < 0 or (half == 0 and i < 2) else ICE)
        cv.put(x - half - 1, y, INK, 120)
        cv.put(x + half + 1, y, INK, 120)
    cv.put(x, y0 + length, WHITE, 170)


def over_frostbound():
    """The Frostbound: old blue steel under rime. The bar is a pane of lake ice with cracks where other plates have
    cuts; the medallion is the great helm with the cold in its slit, ice grows off it to the left, the glaive lies
    along the right, and icicles hang off the whole bar (the long ones where the watch's chains were)."""
    cv = Cv()
    rnd = random.Random(13)
    rails(cv, lambda x: WHITE if x % 11 == 4 else (ICE_HI if rnd.random() < 0.55 else COLDSTEEL_HI),
          lambda x: ICE_LO if x % 11 == 4 else COLDSTEEL_LO)
    # the pane: a frosted upper edge, and ten cracks that wander a pixel either way
    cv.hline(0, BAR_W - 1, 0, WHITE, 52)
    cv.hline(0, BAR_W - 1, WIN_H - 1, INK, 70)
    for k in range(1, 10):
        x = round(BAR_W * k / 10.0) - 1
        for y in range(WIN_H):
            dx = (0, 0, 1, 1, 0, -1, 0)[(y + k) % 7]
            cv.put(x + dx, y, INK, 100)
            cv.put(x + dx + 1, y, ICE_HI, 70)
    for x in range(0, BAR_W):
        if rnd.random() < 0.22:
            cv.put(x, 1, WHITE, 60)
        if rnd.random() < 0.10:
            cv.put(x, 0, WHITE, 140)
    # the helm: rime on the crown, the visor slit with the cold looking out of it
    medallion(cv, COLDSTEEL, COLDSTEEL_HI, COLDSTEEL_LO, NIGHTICE)
    cv.art(-19, -3, ['..rrrrr..', '.rhhhhh#.', 'rh######l', 'h#######l', 'h#######l', 'ssesssess',
                     'h###s###l', 'h###s###l', '.h##s##l.', '..#####..', '...lll...'],
           {'r': WHITE, 'h': COLDSTEEL_HI, '#': COLDSTEEL, 'l': COLDSTEEL_LO, 's': NIGHTICE, 'e': ICE_HI})
    cv.put(-17, 2, WHITE)
    cv.put(-13, 2, WHITE)
    # ice grows off the medallion to the left: three spikes from one root, inked so they read on a bright sky
    spikes = (((-33, -2), (-26, 5)), ((-29, -5), (-25, 4)), ((-34, 6), (-26, 7)))
    cells = []
    for tip, root in spikes:
        steps = max(abs(tip[0] - root[0]), abs(tip[1] - root[1]))
        for i in range(steps + 1):
            t = i / float(steps)
            x = round(root[0] + (tip[0] - root[0]) * t)
            y = round(root[1] + (tip[1] - root[1]) * t)
            cells.append((x, y, ICE_HI if t > 0.35 else ICE))
            if t < 0.6:
                cells.append((x + 1, y, ICE_LO))
                cells.append((x, y + 1, ICE))
        cells.append((tip[0], tip[1], WHITE))
    painted = {(x, y) for x, y, _ in cells}
    for x, y, _ in cells:
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            if (x + dx, y + dy) not in painted and x + dx < -24:
                cv.put(x + dx, y + dy, INK, 150)
    for x, y, c in cells:
        cv.put(x, y, c)
    # right: the glaive, its haft bound in rime, the long single-edged blade sweeping up off the end
    collar_right(cv, COLDSTEEL, COLDSTEEL_HI, COLDSTEEL_LO)
    x0 = BAR_W + 6
    s = BAR_W + 16
    cv.rect(x0 - 1, 1, s, 5, INK)
    cv.hline(x0, s - 1, 2, COLDSTEEL_HI)
    cv.hline(x0, s - 1, 3, COLDSTEEL)
    cv.hline(x0, s - 1, 4, COLDSTEEL_LO)
    for x in (x0 + 2, x0 + 6):
        cv.vline(x, 2, 4, ICE_HI)

    def blade(x, y):
        t = (x - s) / 16.0
        if not 0.0 <= t <= 1.0:
            return False
        back = 5.5 - 9.0 * t ** 1.6
        return back - (2.0 + 6.0 * math.sin(math.pi * (0.25 + 0.75 * t))) <= y <= back
    cv.shape(blade, s - 1, -6, s + 17, 7, ICE, ICE_HI, WHITE, ICE_LO)
    # the edge catches the light along its whole length
    for x in range(s + 2, s + 16):
        top = min(y for y in range(-6, 8) if blade(x, y))
        cv.put(x, top + 1, WHITE, 210)
    # the socket, and the hook on the blade's back
    cv.rect(s - 1, 0, s + 1, 6, INK)
    cv.vline(s, 1, 5, COLDSTEEL_HI)
    cv.art(s + 3, 6, ['#c#', '.#c', '..#'], {'#': INK, 'c': COLDSTEEL_HI})
    # under the bar: icicles all along, long ones at the quarters and in the middle
    for x in range(3, BAR_W - 3):
        if x % 4 == 1 and rnd.random() < 0.7:
            icicle(cv, x, WIN_H + 1, rnd.choice((1, 1, 2, 2, 3)))
    for q, n in ((1, 6), (2, 8), (3, 6)):
        x = round(BAR_W * q / 4.0) - 1
        icicle(cv, x, WIN_H + 1, n, wide=True)
    return cv.pinned()


GILT = hx('#b8913a')
GILT_HI = hx('#f0d48a')
GILT_LO = hx('#5e4418')
CHAR = hx('#16110f')
ASHEN = hx('#8c847a')
ASHEN_HI = hx('#cfc7ba')
VELVET = hx('#8e1c22')
VELVET_HI = hx('#c4404a')
CINDER = hx('#ff7a1e')
CINDER_HI = hx('#ffd27a')


def over_sovereign():
    """The Ashen Sovereign: blackened gilt under ash. The bar is a crust of ash over ember (its cuts are cracks that
    glow at their foot); the medallion is his crown on its cushion, embers drift up off it to the left, the
    greatsword of state lies along the right with its fuller burning, and ash heaps under the bar with embers in
    them."""
    cv = Cv()
    rnd = random.Random(17)
    rails(cv, lambda x: GILT_HI if x % 12 == 5 else (ASHEN if rnd.random() < 0.3 else GILT),
          lambda x: CINDER if x % 12 == 5 else (CHAR if rnd.random() < 0.3 else GILT_LO))
    # the crust: ash on the upper lip, ten cracks that wander and glow where they meet the ember
    cv.hline(0, BAR_W - 1, 0, ASHEN_HI, 48)
    cv.hline(0, BAR_W - 1, WIN_H - 1, INK, 70)
    for k in range(1, 10):
        x = round(BAR_W * k / 10.0) - 1
        for y in range(WIN_H - 1):
            dx = (0, 1, 1, 0, 0, -1, 0)[(y + 2 * k) % 7]
            cv.put(x + dx, y, INK, 115)
        cv.put(x, WIN_H - 2, CINDER, 170)
        cv.put(x, WIN_H - 1, CINDER_HI, 120)
    for x in range(0, BAR_W):
        if rnd.random() < 0.12:
            cv.put(x, 1, ASHEN_HI, 70)
    # the medallion: blackened gilt; in it the crown on its cushion, its jewels lit
    medallion(cv, GILT, GILT_HI, GILT_LO, CHAR)
    cv.art(-19, -3, ['..o.o.o..', '..#.#.#..', '.o#.#.#o.', '.#######.', '.#e#r#e#.', '.#######.',
                     'ccccccccc', 'cvvvvvvvc', '.ccccccc.', 't.......t'],
           {'o': GILT_HI, '#': GILT, 'e': CINDER, 'r': VELVET_HI, 'c': VELVET, 'v': VELVET_HI, 't': GILT_LO})
    cv.put(-17, 0, GILT_HI)
    cv.put(-13, 0, GILT_LO)
    # embers drift up off it to the left
    for x, y, a in ((-27, 4, 255), (-29, 1, 220), (-31, -2, 180), (-28, -4, 150), (-33, 3, 140), (-34, -1, 110),
                    (-30, 6, 200), (-26, 0, 240)):
        cv.put(x, y, CINDER_HI if a > 200 else CINDER, a)
        cv.put(x + 1, y, INK, 90)
    # right: the greatsword of state, the hilt at the collar, the blade to the end, its fuller burning
    collar_right(cv, GILT, GILT_HI, GILT_LO)
    x0 = BAR_W + 6
    cv.rect(x0 - 1, 2, x0 + 4, 4, INK)
    cv.hline(x0, x0 + 3, 3, GILT_LO)
    cv.put(x0, 3, GILT_HI)
    for x in (x0 + 1, x0 + 3):
        cv.put(x, 3, CHAR)
    g = x0 + 5
    cv.rect(g - 1, -2, g + 1, 8, INK)
    cv.vline(g, -1, 7, GILT)
    cv.put(g, -1, GILT_HI)
    cv.put(g, 7, GILT_LO)
    cv.put(g, 3, CINDER)
    b0, b1 = g + 2, BAR_W + 32
    cv.rect(b0, 1, b1, 5, INK)
    cv.hline(b0, b1 - 1, 2, ASHEN_HI)
    cv.hline(b0, b1 - 1, 3, CINDER)
    cv.hline(b0, b1 - 1, 4, ASHEN)
    for x in range(b0, b1 - 1):
        if x % 3 == 0:
            cv.put(x, 3, CINDER_HI)
    cv.put(b1, 3, ASHEN_HI)
    cv.put(b1 + 1, 3, INK)
    cv.put(b1, 2, INK)
    cv.put(b1, 4, INK)
    # under the bar: heaps of ash at the quarters and in the middle, embers in them; ash falling between
    for q, w in ((1, 4), (2, 6), (3, 4)):
        x = round(BAR_W * q / 4.0) - 1
        for i in range(-w, w + 1):
            h = max(1, round((1.0 - (abs(i) / (w + 0.5)) ** 2) * (3 if w > 4 else 2)))
            for y in range(h):
                c = ASHEN_HI if y == h - 1 and i < 0 else ASHEN
                cv.put(x + i, WIN_H + 1 + y, c)
            cv.put(x + i, WIN_H + 1 + h, INK, 150)
        cv.put(x - 1, WIN_H + 2, CINDER)
        cv.put(x + 2, WIN_H + 1, CINDER_HI)
    for x in range(4, BAR_W - 4):
        if x % 9 == 4 and rnd.random() < 0.6:
            n = rnd.choice((1, 2, 2, 3))
            for i in range(n):
                cv.put(x, WIN_H + 1 + 2 * i, ASHEN, 200 - 50 * i)
    return cv.pinned()


DUNGEON_OVER = {'sentinel': over_sentinel, 'frostbound': over_frostbound, 'sovereign': over_sovereign}
DUNGEON_HUE = {'sentinel': TALLOW, 'frostbound': ICE, 'sovereign': CINDER}

OVER = {'troll': over_troll, 'lurker': over_lurker, 'nugget': over_nugget, 'archer': over_archer,
        'warden': over_warden}
HUE = {'troll': GOLD, 'lurker': CYAN, 'nugget': YOLK, 'archer': EMBER, 'warden': AZURE}
OVER.update(EXILE_OVER)
HUE.update(EXILE_HUE)
OVER.update(DUNGEON_OVER)
HUE.update(DUNGEON_HUE)
# The colours the Java side tints the strips with (BarChrome.Plate): normal, late phase.
TINT = {'troll': ('#ffd95a', '#ff9a2e'), 'lurker': ('#28d6cc', '#9afff4'), 'nugget': ('#ffb01f', '#ff6a2e'),
        'archer': ('#ff8a2a', '#ff3b1e'), 'warden': ('#50b4ff', '#dc2837'),
        'sun': ('#ffc85a', '#b98aff'), 'saint': ('#f0d9a8', '#e83a4a'), 'herald': ('#ffd070', '#ff8a2a'),
        'helios': ('#ffe9a0', '#9a4dff'), 'unbroken': ('#b98aff', '#e6d4ff'), 'nihil': ('#8d4dff', '#e04dff'),
        'aetherion': ('#ff7a1e', '#ff3b1e'),
        'sentinel': ('#ffb44a', '#ff5a36'), 'frostbound': ('#9fd8ff', '#4a7dff'),
        'sovereign': ('#e9c46a', '#ff7a1e')}


# ----------------------------------------------------------------------------- strips, pip, sheets

FILL_ROWS = (0.80, 1.00, 0.96, 0.88, 0.80, 0.70, 0.56)


def fill_sheet():
    """Eight strips, 1 .. 128 px wide, white with the rows' shading: the title's colour tints them."""
    im = Image.new('RGBA', (128 * 8, WIN_H), (0, 0, 0, 0))
    px = im.load()
    for b in range(8):
        for y, v in enumerate(FILL_ROWS):
            g = round(255 * v)
            for x in range(1 << b):
                px[b * 128 + x, y] = (g, g, g, 255)
    return im


def pip():
    """Where the next phase starts: a small spike on both rails."""
    im = Image.new('RGBA', (3, WIN_H + 4), (0, 0, 0, 0))
    px = im.load()
    for x, y, a in ((1, 0, 255), (0, 1, 255), (1, 1, 255), (2, 1, 255), (1, 2, 200),
                    (1, WIN_H + 1, 200), (0, WIN_H + 2, 255), (1, WIN_H + 2, 255), (2, WIN_H + 2, 255),
                    (1, WIN_H + 3, 255)):
        px[x, y] = (255, 255, 255, a)
    for y in range(3, WIN_H + 1):
        px[1, y] = (255, 255, 255, 70)
    return im


def plate_sheet(bosses=BOSSES):
    im = Image.new('RGBA', (CELL_W, CELL_H * len(bosses) * 2), (0, 0, 0, 0))
    for i, boss in enumerate(bosses):
        im.paste(under(HUE[boss]), (0, CELL_H * (2 * i)))
        im.paste(OVER[boss](), (0, CELL_H * (2 * i + 1)))
    return im


def write(tex_dir):
    """Textures into the pack's font/bar folder; returns the providers for default.json."""
    plate_sheet().save(os.path.join(tex_dir, 'plates.png'), optimize=True)
    plate_sheet(EXILE).save(os.path.join(tex_dir, 'plates_exile.png'), optimize=True)
    plate_sheet(DUNGEON).save(os.path.join(tex_dir, 'plates_deep.png'), optimize=True)
    fill_sheet().save(os.path.join(tex_dir, 'plate_fill.png'), optimize=True)
    pip().save(os.path.join(tex_dir, 'plate_pip.png'), optimize=True)
    own = 'aetherion:font/bar/'
    return [
        {'type': 'bitmap', 'file': own + 'plates.png', 'ascent': ASCENT, 'height': CELL_H,
         'chars': [chr(PLATE_BASE + i) for i in range(len(BOSSES) * 2)]},
        {'type': 'bitmap', 'file': own + 'plates_exile.png', 'ascent': ASCENT, 'height': CELL_H,
         'chars': [chr(EXILE_BASE + i) for i in range(len(EXILE) * 2)]},
        {'type': 'bitmap', 'file': own + 'plates_deep.png', 'ascent': ASCENT, 'height': CELL_H,
         'chars': [chr(DUNGEON_BASE + i) for i in range(len(DUNGEON) * 2)]},
        # the strips stand in the window: dy 0 is their top row
        {'type': 'bitmap', 'file': own + 'plate_fill.png', 'ascent': -2, 'height': WIN_H,
         'chars': [''.join(chr(FILL_BASE + b) for b in range(8))]},
        # the pip reaches one row over each rail: dy -2 .. dy 8
        {'type': 'bitmap', 'file': own + 'plate_pip.png', 'ascent': 0, 'height': WIN_H + 4, 'chars': [chr(PIP)]},
    ]


def preview(path, scale=4, only=None):
    """Each plate at three healths on a dusk sky, with a stand-in for the title."""
    rows = []
    for boss in (BOSSES + EXILE + DUNGEON if only is None else only):
        for share, lag, late in ((1.0, 1.0, False), (0.62, 0.74, False), (0.21, 0.21, True)):
            rows.append((boss, share, lag, late))
    pad = 14
    w, h = PLATE_W + 2 * pad, (CELL_H + 16) * len(rows) + pad
    out = Image.new('RGBA', (w, h), hx('#2a3148') + (255,))
    for r, (boss, share, lag, late) in enumerate(rows):
        x0, y0 = pad, pad + r * (CELL_H + 16) + 9
        cell = Image.new('RGBA', (CELL_W, CELL_H), (0, 0, 0, 0))
        cell.alpha_composite(under(HUE[boss]))
        strip = Image.new('RGBA', (CELL_W, CELL_H), (0, 0, 0, 0))
        spx = strip.load()
        for colour, part in (((244, 240, 230), lag), (hx(TINT[boss][1 if late else 0]), share)):
            for x in range(round(BAR_W * part)):
                for y, v in enumerate(FILL_ROWS):
                    spx[CAP + x, y - TOP] = (round(colour[0] * v), round(colour[1] * v), round(colour[2] * v), 255)
        cell.alpha_composite(strip)
        cell.alpha_composite(OVER[boss]())
        out.alpha_composite(cell, (x0, y0))
        # the title's place: a pale strip where the name stands (dy -9 .. -2)
        for x in range(60, 122):
            for y in range(-9, -2):
                if (x + y) % 3:
                    out.putpixel((x0 + CAP + x, y0 - TOP + y), (236, 232, 222, 255))
    out = out.resize((w * scale, h * scale), Image.NEAREST)
    out.save(path)
    return path


if __name__ == '__main__':
    target = sys.argv[1] if len(sys.argv) > 1 else '.'
    os.makedirs(target, exist_ok=True)
    print(preview(os.path.join(target, 'boss_plates_preview.png')))
