#!/usr/bin/env python3
"""The Lullvane mark, hand-set in pixels (2026-12-13, Robb: the old logo "sieht AI-generated aus"; clean, not AI).

    python gen_brand.py [preview_dir]

Every letter and the vane are drawn here texel by texel, on the HUD's palette (ink and brass, gen_carrier.py); no
picture comes from an image model. Three directions for Robb to choose from; BRAND (or the LV_BRAND environment
variable for previews) says which one the tab list and the other places use:

  a  Pixel title: LULLVANE in hand-set pixel serif capitals, brass, one dark outline, one step of shade. Icon: the L.
  b  The vane: a weathervane with the moon on its rod (lull + vane) as the mark; LULLVANE in quiet tracked 5x7
     capitals beside or under it. Icon: the vane on an ink disc.
  c  Carved: LULLVANE in chunky stone block letters with a brass inlay, extruded; the classic server-title make.

BRAND picks the wordmark, ICON the icon (the server list, the hub emblem, the client mod), so the two may mix; the
default is Robb's choice of 2026-12-13: a, the pixel title, and its L as the icon. wordmark(d) is 1 texel per GUI pixel; callers
scale it by whole numbers only.
"""
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from px_art import hx  # noqa: E402
from gen_gui_chrome import FONT as F57  # noqa: E402

BRAND = os.environ.get('LV_BRAND', 'a')
# the icon (server list, hub emblem, mod icon) may come from another direction than the wordmark
ICON = os.environ.get('LV_ICON', 'a')

# ----------------------------------------------------------------------------- letters ('#' = the letter)

SERIF = {
'L': [
"#####.....",
".##.......",
".##.......",
".##.......",
".##.......",
".##.......",
".##.......",
".##.......",
".##.......",
".##......#",
".##.....##",
"##########",
],
'U': [
"####...###",
".##.....#.",
".##.....#.",
".##.....#.",
".##.....#.",
".##.....#.",
".##.....#.",
".##.....#.",
".##.....#.",
".##.....#.",
"..##...#..",
"...####...",
],
'V': [
"####...###",
".##.....#.",
".##.....#.",
"..##...#..",
"..##...#..",
"..##...#..",
"...##.#...",
"...##.#...",
"...##.#...",
"....###...",
"....###...",
".....#....",
],
'A': [
".....#.....",
"....###....",
"....###....",
"...#.##....",
"...#.##....",
"...#..##...",
"..#...##...",
"..######...",
"..#....##..",
".#.....##..",
".#.....##..",
"###...####.",
],
'N': [
"###....###",
".##.....#.",
".###....#.",
".#.##...#.",
".#.##...#.",
".#..##..#.",
".#..##..#.",
".#...##.#.",
".#...##.#.",
".#....###.",
".#.....##.",
"###.....#.",
],
'E': [
"#########",
".##.....#",
".##.....#",
".##......",
".##...#..",
".######..",
".##...#..",
".##......",
".##......",
".##.....#",
".##.....#",
"#########",
],
}

BLOCK = {
'L': ["###....", "###....", "###....", "###....", "###....", "###....", "###....", "#######", "#######"],
'U': ["###.###", "###.###", "###.###", "###.###", "###.###", "###.###", "###.###", "#######", ".#####."],
'V': ["###.###", "###.###", "###.###", "###.###", "###.###", ".#####.", ".#####.", "..###..", "...#..."],
'A': [".#####.", "#######", "###.###", "###.###", "#######", "#######", "###.###", "###.###", "###.###"],
'N': ["###..##", "####.##", "#######", "#######", "##.####", "##..###", "##...##", "##...##", "##...##"],
'E': ["#######", "#######", "###....", "###....", "######.", "###....", "###....", "#######", "#######"],
}


OUT = hx('#0b0806'); BODY = hx('#241a13'); TRAY = hx('#16100b')
RIM_HI = hx('#c79a3a'); RIM_MID = hx('#7d5524'); RIM_LO = hx('#2a170e')
BRASS = hx('#d9a441'); BRASS_HI = hx('#f4d27a'); BRASS_LO = hx('#a8742c')
CREAM = hx('#f6e3b4'); CREAM_LO = hx('#d8c08c')
STONE = [hx('#2b2521'), hx('#4a423b'), hx('#6f665c'), hx('#9a8f80'), hx('#c9bfae'), hx('#efe7d6')]

def word_mask(font, text, gap):
    h = max(len(v) for v in font.values())
    w = sum(len(font[c][0]) for c in text) + gap * (len(text) - 1)
    m = np.zeros((h, w), bool); x = 0
    for c in text:
        g = font[c]
        for y, r in enumerate(g):
            for i, ch in enumerate(r):
                if ch == '#': m[y, x + i] = True
        x += len(g[0]) + gap
    return m

def grow(m):
    o = m.copy()
    o[1:] |= m[:-1]; o[:-1] |= m[1:]; o[:, 1:] |= m[:, :-1]; o[:, :-1] |= m[:, 1:]
    return o

def grow8(m):
    o = grow(m)
    o[1:, 1:] |= m[:-1, :-1]; o[1:, :-1] |= m[:-1, 1:]; o[:-1, 1:] |= m[1:, :-1]; o[:-1, :-1] |= m[1:, 1:]
    return o

def rgba(h, w):
    return np.zeros((h, w, 4), np.uint8)

def put(a, m, c, al=255):
    a[m, :3] = c; a[m, 3] = al

# ---------------------------------------------------------------- A: pixel serif wordmark, brass, flat
def wordmark_a():
    m = word_mask(SERIF, 'LULLVANE', 3)
    m = np.pad(m, 3)
    h, w = m.shape
    a = rgba(h + 2, w + 2)
    M = np.zeros((h + 2, w + 2), bool); M[:h, :w] = m
    sh = np.zeros_like(M); sh[1:, 1:] = M[:-1, :-1]          # 1 px drop down-right
    ol = grow8(M | sh) & ~(M | sh)
    put(a, ol, OUT)
    put(a, sh & ~M, RIM_LO)
    put(a, M, BRASS)
    ys = np.arange(h + 2)[:, None] * np.ones((1, w + 2), int)
    put(a, M & (ys <= 3 + 5), BRASS_HI)                      # upper half lit, hard step
    top = M & ~np.roll(M, 1, 0)
    put(a, top, hx('#fff1c4'))
    bot = M & ~np.roll(M, -1, 0)
    put(a, bot & (ys > 9), BRASS_LO)
    return Image.fromarray(a, 'RGBA')

def monogram_a(size=64):
    """L of the serif set, on a round-cornered ink plate with one brass hairline."""
    p = rgba(size, size)
    g = np.mgrid[0:size, 0:size]; yy, xx = g
    # plate with cut corners
    cut = 6
    box = (xx + yy >= cut) & ((size - 1 - xx) + yy >= cut) & (xx + (size - 1 - yy) >= cut) & ((size - 1 - xx) + (size - 1 - yy) >= cut)
    put(p, box, OUT)
    inner = box & (xx >= 1) & (yy >= 1) & (xx <= size - 2) & (yy <= size - 2)
    inner &= (xx + yy >= cut + 1) & ((size - 1 - xx) + yy >= cut + 1) & (xx + (size - 1 - yy) >= cut + 1) & ((size - 1 - xx) + (size - 1 - yy) >= cut + 1)
    put(p, inner, RIM_HI)
    in2 = np.zeros_like(inner); in2[1:-1, 1:-1] = inner[1:-1, 1:-1] & inner[:-2, 1:-1] & inner[2:, 1:-1] & inner[1:-1, :-2] & inner[1:-1, 2:]
    put(p, in2, RIM_LO)
    in3 = np.zeros_like(in2); in3[1:-1, 1:-1] = in2[1:-1, 1:-1] & in2[:-2, 1:-1] & in2[2:, 1:-1] & in2[1:-1, :-2] & in2[1:-1, 2:]
    put(p, in3, BODY)
    # the L at 3x of the serif set
    L = np.array([[c == '#' for c in r] for r in SERIF['L']])
    k = 3
    Lb = np.kron(L, np.ones((k, k), bool))
    lh, lw = Lb.shape
    x0, y0 = (size - lw) // 2 + 1, (size - lh) // 2
    M = np.zeros((size, size), bool); M[y0:y0 + lh, x0:x0 + lw] = Lb
    sh = np.zeros_like(M); sh[2:, 2:] = M[:-2, :-2]
    put(p, sh & ~M & in3, RIM_LO)
    put(p, M, BRASS)
    put(p, M & (yy < y0 + lh * 0.5), BRASS_HI)
    put(p, M & ~np.roll(M, 1, 0), hx('#fff1c4'))
    return Image.fromarray(p, 'RGBA')

# ---------------------------------------------------------------- B: the vane, quiet tracked caps
def vane(size=32):
    g = np.mgrid[0:size, 0:size].astype(float); yy, xx = g
    s = size / 32.0
    moon = ((xx - 16 * s) ** 2 + (yy - 6.5 * s) ** 2 <= (4.6 * s) ** 2) & ~(((xx - 18.3 * s) ** 2 + (yy - 5.2 * s) ** 2) <= (3.9 * s) ** 2)
    rod = (np.abs(xx - 15.5 * s) <= 0.5 * s + 0.01) & (yy >= 10.5 * s) & (yy <= 28 * s)
    knob = (xx - 15.5 * s) ** 2 + (yy - 14.5 * s) ** 2 <= (1.9 * s) ** 2
    shaft = (yy >= 14 * s) & (yy <= 15 * s + 0.01) & (xx >= 6 * s) & (xx <= 25 * s)
    # arrowhead pointing left
    head = (xx >= 2.5 * s) & (xx <= 8 * s) & (np.abs(yy - 14.5 * s) <= (xx - 2.5 * s) * 0.75)
    # tail: a swallowtail banner, its notch facing back
    fin = (xx >= 20.5 * s) & (xx <= 28.5 * s) & (yy >= 11.5 * s) & (yy <= 17.5 * s) & (np.abs(yy - 14.5 * s) <= 3.0 * s - (xx - 20.5 * s) * 0.12)
    notch = (xx >= 25 * s) & (np.abs(yy - 14.5 * s) <= (xx - 25 * s) * 0.9)
    fin &= ~notch
    arms = (yy >= 21.5 * s) & (yy <= 22.5 * s) & (xx >= 9.5 * s) & (xx <= 21.5 * s)
    balls = ((xx - 9 * s) ** 2 + (yy - 22 * s) ** 2 <= (1.3 * s) ** 2) | ((xx - 22 * s) ** 2 + (yy - 22 * s) ** 2 <= (1.3 * s) ** 2)
    base = (yy >= 27.5 * s) & (yy <= 29.5 * s) & (np.abs(xx - 15.5 * s) <= (yy - 26 * s) * 1.6)
    brass = rod | knob | shaft | head | fin | arms | balls | base
    a = rgba(size, size)
    allm = brass | moon
    put(a, grow8(allm) & ~allm, OUT)
    put(a, brass, BRASS)
    lit = brass & ~np.roll(brass, 1, 0) | brass & ~np.roll(brass, 1, 1)
    put(a, lit, BRASS_HI)
    dark = brass & ~np.roll(brass, -1, 0)
    put(a, dark & ~lit, BRASS_LO)
    put(a, moon, CREAM)
    put(a, moon & ~np.roll(moon, -1, 1) | moon & ~np.roll(moon, -1, 0), CREAM_LO)
    return Image.fromarray(a, 'RGBA')

def icon_b(size=64):
    p = rgba(size, size)
    yy, xx = np.mgrid[0:size, 0:size]
    d = np.sqrt((xx - size / 2 + 0.5) ** 2 + (yy - size / 2 + 0.5) ** 2)
    put(p, d <= size / 2 - 0.5, OUT)
    put(p, d <= size / 2 - 1.5, RIM_MID)
    put(p, d <= size / 2 - 2.5, RIM_LO)
    put(p, d <= size / 2 - 3.5, BODY)
    v = vane(48)
    im = Image.fromarray(p, 'RGBA'); im.alpha_composite(v, ((size - 48) // 2, (size - 48) // 2 + 1))
    return im

def tracked(text, gap=3, colour=CREAM):
    m = word_mask({k: v for k, v in F57.items() if k in text}, text, gap)
    m = np.pad(m, 2)
    a = rgba(*m.shape)
    sh = np.zeros_like(m); sh[1:, 1:] = m[:-1, :-1]
    put(a, sh & ~m, OUT)
    put(a, m, colour)
    return Image.fromarray(a, 'RGBA')

def wordmark_b():
    v = vane(32)
    t = tracked('LULLVANE', 4)
    t2 = t.resize((t.width * 2, t.height * 2), Image.NEAREST)
    w = max(v.width, t2.width); h = v.height + 4 + t2.height
    im = Image.new('RGBA', (w + 4, h + 4))
    im.alpha_composite(v, ((w - v.width) // 2 + 2, 0))
    im.alpha_composite(t2, ((w - t2.width) // 2 + 2, v.height + 4))
    return im

def wordmark_b_row():
    v = vane(32)
    t = tracked('LULLVANE', 4)
    t2 = t.resize((t.width * 2, t.height * 2), Image.NEAREST)
    im = Image.new('RGBA', (v.width + 6 + t2.width, max(v.height, t2.height)))
    im.alpha_composite(v, (0, 0))
    im.alpha_composite(t2, (v.width + 6, (v.height - t2.height) // 2 + 1))
    return im

# ---------------------------------------------------------------- C: carved block letters
def wordmark_c():
    m = word_mask(BLOCK, 'LULLVANE', 2)
    k = 3
    m = np.kron(m, np.ones((k, k), bool))
    m = np.pad(m, 4)
    h, w = m.shape
    a = rgba(h, w)
    ext = np.zeros_like(m)
    for d in range(1, 4):
        e = np.zeros_like(m); e[d:, d:] = m[:-d, :-d]; ext |= e
    ext &= ~m
    put(a, grow8(m | ext) & ~(m | ext), OUT)
    put(a, ext, RIM_LO)
    put(a, ext & ~np.roll(ext, -1, 0) , OUT)
    yy = np.mgrid[0:h, 0:w][0]
    put(a, m, STONE[4])
    put(a, m & ~np.roll(m, 1, 0), STONE[5])
    put(a, m & ~np.roll(m, 1, 1), STONE[5])
    put(a, m & ~np.roll(m, -1, 0), STONE[3])
    put(a, m & ~np.roll(m, -1, 1), STONE[3])
    # brass band through the middle of the letters, as if inlaid
    band = m & (yy >= 4 + 13) & (yy <= 4 + 14)
    put(a, band, BRASS)
    return Image.fromarray(a, 'RGBA')

def icon_c(size=64):
    p = rgba(size, size)
    yy, xx = np.mgrid[0:size, 0:size]
    box = (xx >= 2) & (yy >= 2) & (xx <= size - 3) & (yy <= size - 3)
    put(p, box, OUT)
    put(p, box & (xx >= 3) & (yy >= 3) & (xx <= size - 4) & (yy <= size - 4), STONE[1])
    put(p, (xx >= 4) & (yy >= 4) & (xx <= size - 5) & (yy <= size - 5), STONE[0])
    L = np.array([[c == '#' for c in r] for r in BLOCK['L']])
    k = 4
    Lb = np.kron(L, np.ones((k, k), bool))
    lh, lw = Lb.shape
    x0, y0 = (size - lw) // 2 - 2, (size - lh) // 2 - 2
    M = np.zeros((size, size), bool); M[y0:y0 + lh, x0:x0 + lw] = Lb
    ext = np.zeros_like(M)
    for d in range(1, 5):
        e = np.zeros_like(M); e[d:, d:] = M[:-d, :-d]; ext |= e
    ext &= ~M
    put(p, ext, RIM_LO)
    put(p, M, STONE[4])
    put(p, M & ~np.roll(M, 1, 0), STONE[5]); put(p, M & ~np.roll(M, 1, 1), STONE[5])
    put(p, M & ~np.roll(M, -1, 0), STONE[3]); put(p, M & ~np.roll(M, -1, 1), STONE[3])
    put(p, M & (yy >= y0 + 16) & (yy <= y0 + 19), BRASS)
    return Image.fromarray(p, 'RGBA')

def up(im, k):
    return im.resize((im.width * k, im.height * k), Image.NEAREST)

def tab_scale(d=None):
    """Whole-number scale of wordmark(d) in the tab list's header."""
    return {'a': 2, 'b': 1, 'c': 1}[d or BRAND]


def wordmark(d=None):
    return {'a': wordmark_a, 'b': wordmark_b_row, 'c': wordmark_c}[d or BRAND]()


def icon(d=None, size=64):
    return {'a': monogram_a, 'b': icon_b, 'c': icon_c}[d or ICON](size)


if __name__ == '__main__':
    out = sys.argv[1] if len(sys.argv) > 1 else '.'
    os.makedirs(out, exist_ok=True)
    for d in 'abc':
        up(wordmark(d), 6).save(os.path.join(out, 'wordmark_%s.png' % d))
        up(icon(d), 4).save(os.path.join(out, 'icon_%s.png' % d))
