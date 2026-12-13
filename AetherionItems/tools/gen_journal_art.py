#!/usr/bin/env python3
"""Aether Journal art: the open book that replaces the Manager page, drawn as glyphs of the font ``aetherion:kit``.

gen_gui_kit.py calls ``add_glyphs`` while it writes kit.json, so these ride the same font (referenced from every
``minecraft:default``) and de.aetherion.core.api.JournalPage lays them out in the inventory title:

    spread     two parchment pages on a leather cover over all six container rows, the spine at GUI x 88,
               ruled lines under rows 1..4, a folded corner under Back (slot 45)
    ribbons    one silk bookmark per chapter (CHAPTERS, order = JournalPage.Chapter) in four looks:
               0 open, 1 the chapter you are in (longer, gold thread), 2 new (sparks), 3 next to unlock (pale)
    highlight  the one strong line of a page: a gold wash four slots wide, one glyph per row 1..4
    call       the slot a lesson or quest wants clicked: a glowing quest-tip ring with sparks round the slot, one
               glyph per container row 0..5 (JournalPage and ChromePage draw it last, over the marks)

``write_line_fonts`` derives aetherion:jrn_line_1..4 (vanilla text moved down onto rows 1..4) from the committed
mgr_caption_1.json, so no client jar is needed.

Codepoints, sizes and CHAPTERS are mirrored in JournalPage.java; change both together.
Coordinates are GUI coordinates as in gen_gui_chrome.py (title at x 8, y 6; glyph top = 13 - ascent).
"""
import json
import os

from PIL import Image

import gen_gui_chrome as gc
from gen_gui_chrome import INK, INK_SOFT, PAGE, PAGE_DARK, Canvas, hx, mix

SPREAD = 0xE400
RIBBON = 0xE410   # + 4 * chapter + look
HIGHLIGHT = 0xE440  # + row - 1
CALL = 0xE4C0       # + row 0..5: 28x28, texel (0, 0) = GUI (2 + 18 col, 12 + 18 row), advance 29;
                    # + 6..9: the player's inventory rows and hotbar under a six-row chest
SHEET = 0xE4D0      # the sheet of paper that turns when a ribbon is clicked (journal_anim.py SHEET_F / SHEET_B):
                    # 84 px wide from the spine (GUI x 88), as tall as a page; advance 85
TOKEN = 0xE5E0      # + 0..15: sixteen marks without width or picture. Four of them at the end of a page's glyphs
                    # name the page for de.aetherion.core.api.PageMotion (JournalPage.token)

# key, silk, sigil. Order = JournalPage.Chapter.
CHAPTERS = [
    ('today', '#e0b24c', 'star'),
    ('character', '#9d86cf', 'armor'),
    ('journey', '#c94f4f', 'scroll'),
    ('atlas', '#5aa86a', 'compass'),
    ('workshop', '#d9823f', 'anvil'),
    ('market', '#4f9fc9', 'coin'),
    ('codex', '#a45fb0', 'eye'),
    ('company', '#d97aa6', 'starfive'),
    ('settings', '#8c939e', 'gear'),
]
SIGILS = dict(gc.SIGILS)
SIGILS['gear'] = [".#.#.#.", "#######", ".#...#.", "##.#.##", ".#...#.", "#######", ".#.#.#."]

LEATHER = hx('#4a2c1c')
LEATHER_HI = hx('#6b4129')
LEATHER_LO = hx('#2a170e')
GOLD = hx('#f4d27a')
GOLD_DEEP = hx('#c79a3a')
PAPER_EDGE = mix(PAGE_DARK, INK_SOFT, 0.25)
RULE = mix(PAGE_DARK, INK_SOFT, 0.32)

LEFT = (4, 86)
RIGHT = (89, 171)
TOP, BOTTOM = 26, 124
LINE_TOPS = (40, 58, 76, 94)  # GUI y of the text on rows 1..4 (JournalPage.LINE_FONTS)
TWO_LINE_UP, TWO_LINE_DOWN = 4, 4   # a label in two lines: the first this far over the row's line top, the second under


# ----------------------------------------------------------------------------- spread

def _page(cv, x0, x1, spine_at_right, top=TOP, bottom=BOTTOM, ruled=True, gutter=(6, 0.55)):
    for y in range(top, bottom + 1):
        for x in range(x0, x1 + 1):
            outer = (x - x0) if spine_at_right else (x1 - x)
            inner = (x1 - x) if spine_at_right else (x - x0)
            edge = min(outer, y - top, bottom - y)
            t = 0.0 if edge >= 7 else (7 - edge) / 7.0 * 0.45
            t += max(0.0, (gutter[0] - inner) / gutter[0]) * gutter[1]   # the gutter falls into the spine
            cv.put(x, y, gc._paper(mix(PAGE, PAGE_DARK, min(1.0, t)), x, y))
    # ruled lines between rows 1..4, dotted toward the gutter
    for r in (range(1, 5) if ruled else ()):
        y = 35 + 18 * r
        a, b = (x0 + 3, x1 - 3)
        for x in range(a, b + 1):
            gap = (x1 - x) if spine_at_right else (x - x0)
            if gap < 8 and x % 2:
                continue
            cv.put(x, y, RULE)
    # ink corner brackets at the outer top and bottom
    ox = x0 + 2 if spine_at_right else x1 - 2
    step = 1 if spine_at_right else -1
    for (cy, dy) in ((top + 2, 1), (bottom - 2, -1)):
        for k in range(4):
            cv.put(ox + step * k, cy, INK_SOFT)
            cv.put(ox, cy + dy * k, INK_SOFT)


def spread():
    cv = Canvas()
    # the cover: leather one texel beyond the paper, a stitched seam
    for y in range(TOP - 2, BOTTOM + 3):
        for x in range(LEFT[0] - 2, RIGHT[1] + 3):
            cv.put(x, y, gc._paper(LEATHER, x, y, 6))
    for x in range(LEFT[0] - 2, RIGHT[1] + 3):
        cv.put(x, TOP - 2, LEATHER_HI)
        cv.put(x, BOTTOM + 2, LEATHER_LO)
    for y in range(TOP - 2, BOTTOM + 3):
        cv.put(LEFT[0] - 2, y, LEATHER_HI)
        cv.put(RIGHT[1] + 2, y, LEATHER_LO)
    # stacked page edges under the paper
    for y in range(TOP, BOTTOM + 2):
        cv.put(LEFT[0] - 1, y, PAPER_EDGE)
        cv.put(RIGHT[1] + 1, y, PAPER_EDGE)
    for x in range(LEFT[0] - 1, RIGHT[1] + 2):
        if x not in (87, 88):
            cv.put(x, BOTTOM + 1, PAPER_EDGE)
    _page(cv, LEFT[0], LEFT[1], True)
    _page(cv, RIGHT[0], RIGHT[1], False)
    # the spine: a dark seam, a gold bead at the head
    for y in range(TOP - 1, BOTTOM + 2):
        cv.put(87, y, LEATHER_LO)
        cv.put(88, y, LEATHER)
    gc.draw_diamond(cv, 87, TOP - 1, 1, GOLD, GOLD_DEEP)
    # the folded corner under Back (slot 45): the page turned up at the bottom left
    for k in range(10):
        for j in range(10 - k):
            x, y = LEFT[0] + j, BOTTOM - k
            cv.put(x, y, mix(PAGE_DARK, INK_SOFT, 0.12 + 0.02 * j) if j < 10 - k - 1 else INK_SOFT)
    for k in range(10):
        cv.put(LEFT[0] + k, BOTTOM - 9 + k, INK_SOFT)
    # a small fleuron at the foot of the right page
    cx, cy = (RIGHT[0] + RIGHT[1]) // 2, BOTTOM - 7
    gc.draw_diamond(cv, cx, cy, 1, INK_SOFT)
    for k in range(3, 12):
        if k % 2:
            cv.put(cx - k, cy, RULE)
            cv.put(cx + k, cy, RULE)
    cv.put(255 - gc.OX, 120, INK, 1)
    return cv.im


def turn_sheet():
    """The turning sheet: one page of the spread's paper, its gutter at the hinge (left), ruled like the pages."""
    cv = Canvas()
    _page(cv, 88, RIGHT[1], False)
    return cv.im.crop((88 + gc.OX, TOP + gc.OY, 88 + 84 + gc.OX, BOTTOM + 1 + gc.OY))


# ----------------------------------------------------------------------------- ribbons

class Ribbon:
    """A 20x28 glyph whose texel (0, 0) is GUI (6 + 18c, 12): the slot of column c spans local x 2..18."""

    def __init__(self):
        self.im = Image.new('RGBA', (20, 28), (0, 0, 0, 0))
        self.px = self.im.load()

    def put(self, x, y, c, a=255):
        if 0 <= x < 20 and 0 <= y < 28:
            self.px[x, y] = (c[0], c[1], c[2], a)


def ribbon(silk, sigil, look):
    rb = Ribbon()
    base = hx(silk)
    if look == 3:
        base = mix(base, hx('#b9ae98'), 0.6)
    top, bottom = (4, 20) if look == 3 else (0, 25 if look == 1 else 21)
    alpha = 150 if look == 3 else 255
    x0, x1 = 4, 15
    for y in range(top, bottom + 1):
        for x in range(x0, x1 + 1):
            if y > bottom - 3 and abs(x - 9.5) < (y - (bottom - 3)) + 0.5:   # the notch at the tail
                continue
            c = base
            if x in (x0, x1):
                c = mix(base, INK, 0.38)
            elif x == x0 + 2:
                c = mix(base, (255, 255, 255), 0.28)
            if y < top + 2:
                c = mix(c, INK, 0.25)   # the silk comes out from behind the cover
            rb.put(x, y, c, alpha)
    if look == 1:
        for y in range(top + 1, bottom - 2):
            rb.put(x0 + 1, y, GOLD)
            rb.put(x1 - 1, y, GOLD)
    glyph = SIGILS[sigil]
    ink = hx('#fff4dc') if look != 3 else mix(hx('#fff4dc'), base, 0.5)
    shadow = mix(base, INK, 0.55)
    sy = top + 5
    for j, row in enumerate(glyph):
        for i, ch in enumerate(row):
            if ch == '#':
                rb.put(6 + i, sy + j + 1, shadow, alpha)
    for j, row in enumerate(glyph):
        for i, ch in enumerate(row):
            if ch == '#':
                rb.put(6 + i, sy + j, ink, alpha)
    if look == 2:
        for (x, y) in ((17, 1), (18, 2), (17, 3), (16, 2), (2, 6), (1, 7), (2, 8), (3, 7)):
            rb.put(x, y, GOLD)
        rb.put(17, 2, (255, 255, 255))
        rb.put(2, 7, (255, 255, 255))
    if rb.px[19, 27][3] == 0:
        rb.px[19, 27] = (INK[0], INK[1], INK[2], 1)   # every ribbon measures 20 wide: advance 21
    return rb.im


# ----------------------------------------------------------------------------- highlight

def highlight():
    """76x20, texel (0, 0) = GUI (6 or 96, 17 + 18r): the four slots of one page line under a gold wash."""
    im = Image.new('RGBA', (76, 20), (0, 0, 0, 0))
    px = im.load()
    wash = mix(PAGE, hx('#f2cf6b'), 0.55)
    edge = mix(GOLD_DEEP, INK, 0.15)
    for y in range(1, 19):
        for x in range(1, 75):
            corner = (x in (1, 74)) and (y in (1, 18))
            if corner:
                continue
            border = x in (1, 74) or y in (1, 18)
            c = edge if border else mix(wash, PAGE, 0.25 * (y / 18.0))
            px[x, y] = (c[0], c[1], c[2], 255 if border else 215)
    for k in range(3):   # a pointer on the left edge
        for j in range(-2 + k, 3 - k):
            px[3 + k, 9 + j] = (edge[0], edge[1], edge[2], 255)
    px[75, 19] = (INK[0], INK[1], INK[2], 1)   # advance 77
    return im


# ----------------------------------------------------------------------------- leaf (sub-pages)

LEAF = 0xE450      # + rows: the open book for a menu of 1..6 rows (JournalPage.leaf)
TAIL = 0xE460      # + 16 * (rows - 1) + chapter: the chapter's ribbon hanging out under the book
LEAF_TOP = 16      # paper top: row 0's pockets and seals sit fully on the page
TAIL_X = 158       # GUI x of a tail's left edge (under the last column: the strip left of it carries the way)
STRIP = 9          # the leather strip under the paper that carries the way ("Workshop › Shop › Boosts"): this many
                   # px of leather under the cover's seam; the words' top is CRUMB_DY under the paper's bottom
CRUMB_DY = 3


def crumb_top(rows):
    """GUI y of the top of the words on a sub-page's strip (font aetherion:jrn_crumb_<rows>)."""
    return leaf_bottom(rows) + CRUMB_DY


def leaf_bottom(rows):
    """Paper bottom: one texel under the last row's slot frames."""
    return gc.geometry(rows)['cont_bot'] + 1


def leaf(rows):
    """The journal opened at a sub-page: the same leather cover, two pages and spine as the spread, but the paper
    runs from just under the header (row 0 holds buttons on most sub-pages) to under the last row, no ruled lines,
    and the folded corner sits under the bottom-left slot, where Back lives. The menu's pockets and seals are kit
    marks drawn over it."""
    top, bottom = LEAF_TOP, leaf_bottom(rows)
    cv = Canvas()
    for y in range(top - 2, bottom + 3):
        for x in range(LEFT[0] - 2, RIGHT[1] + 3):
            cv.put(x, y, gc._paper(LEATHER, x, y, 6))
    # the strip: the cover runs on under the paper, a seam where the old edge was, the way written on it in gold
    for y in range(bottom + 3, bottom + 3 + STRIP):
        for x in range(LEFT[0] - 2, RIGHT[1] + 3):
            cv.put(x, y, gc._paper(mix(LEATHER, LEATHER_LO, 0.22), x, y, 5))
    for x in range(LEFT[0] - 2, RIGHT[1] + 3):
        cv.put(x, top - 2, LEATHER_HI)
        cv.put(x, bottom + 2, LEATHER_LO)
        cv.put(x, bottom + 2 + STRIP, LEATHER_LO)
    for y in range(top - 2, bottom + 3 + STRIP):
        cv.put(LEFT[0] - 2, y, LEATHER_HI)
        cv.put(RIGHT[1] + 2, y, LEATHER_LO)
    for y in range(top, bottom + 2):
        cv.put(LEFT[0] - 1, y, PAPER_EDGE)
        cv.put(RIGHT[1] + 1, y, PAPER_EDGE)
    for x in range(LEFT[0] - 1, RIGHT[1] + 2):
        if x not in (87, 88):
            cv.put(x, bottom + 1, PAPER_EDGE)
    # a soft fold instead of the spread's leather spine: menus run their grids and captions across the middle
    _page(cv, LEFT[0], LEFT[1], True, top, bottom, ruled=False, gutter=(5, 0.32))
    _page(cv, RIGHT[0], RIGHT[1], False, top, bottom, ruled=False, gutter=(5, 0.32))
    for y in range(top, bottom + 1):
        cv.put(87, y, gc._paper(mix(PAGE_DARK, INK_SOFT, 0.30), 87, y, 3))
        cv.put(88, y, gc._paper(mix(PAGE_DARK, INK_SOFT, 0.16), 88, y, 3))
    for y in (top - 2, top - 1, bottom + 1, bottom + 2):
        cv.put(87, y, LEATHER_LO)
        cv.put(88, y, LEATHER)
    gc.draw_diamond(cv, 87, top - 1, 1, GOLD, GOLD_DEEP)
    if rows >= 2:
        fold = 8
        for k in range(fold):
            for j in range(fold - k):
                x, y = LEFT[0] + j, bottom - k
                cv.put(x, y, mix(PAGE_DARK, INK_SOFT, 0.12 + 0.02 * j) if j < fold - k - 1 else INK_SOFT)
        for k in range(fold):
            cv.put(LEFT[0] + k, bottom - fold + 1 + k, INK_SOFT)
    cv.put(255 - gc.OX, 120, INK, 1)
    return cv.im


def tail(silk):
    """10x12: a ribbon's end hanging out of the book, notched, the silk darker where it leaves the cover."""
    im = Image.new('RGBA', (10, 12), (0, 0, 0, 0))
    px = im.load()
    base = hx(silk)
    x0, x1 = 1, 8
    for y in range(0, 12):
        for x in range(x0, x1 + 1):
            if y > 8 and abs(x - 4.5) < (y - 8) + 0.5:
                continue
            c = base
            if x in (x0, x1):
                c = mix(base, INK, 0.38)
            elif x == x0 + 2:
                c = mix(base, (255, 255, 255), 0.28)
            if y < 3:
                c = mix(c, INK, 0.45 - 0.15 * y)
            px[x, y] = (c[0], c[1], c[2], 255)
    for y in range(2, 8):
        px[x0 + 1, y] = GOLD + (255,)
        px[x1 - 1, y] = GOLD + (255,)
    if px[9, 11][3] == 0:
        px[9, 11] = (INK[0], INK[1], INK[2], 1)   # measures 10 wide: advance 11
    return im


def add_leaf_glyphs(add):
    for rows in range(1, 7):
        add('journal_leaf_%d' % rows, leaf(rows), 23, 256, [chr(LEAF + rows)])
        sheet = Image.new('RGBA', (10 * len(CHAPTERS), 12), (0, 0, 0, 0))
        for n, (_key, silk, _sigil) in enumerate(CHAPTERS):
            sheet.alpha_composite(tail(silk), (10 * n, 0))
        top = leaf_bottom(rows) + 2
        add('journal_tail_%d' % rows, sheet, 13 - top, 12,
            [''.join(chr(TAIL + 16 * (rows - 1) + n) for n in range(len(CHAPTERS)))])


def chosen_pocket():
    """Mark 18 (slot-(0, 0) space like gen_gui_kit.pocket): the slot picked on this page, under a gold wash."""
    im = Image.new('RGBA', (20, 20), (0, 0, 0, 0))
    px = im.load()
    wash = mix(PAGE, hx('#f2cf6b'), 0.62)
    edge = mix(GOLD_DEEP, INK, 0.15)
    for y in range(0, 20):
        for x in range(0, 20):
            if x in (0, 19) and y in (0, 19):
                continue
            border = x in (0, 19) or y in (0, 19)
            c = edge if border else gc._paper(mix(wash, PAGE, 0.3 * (y / 19.0)), x, y, 3)
            px[x, y] = (c[0], c[1], c[2], 255)
    for (x, y) in ((1, 1), (18, 1), (1, 18), (18, 18)):
        px[x, y] = edge + (255,)
    return im


def arrow_mark():
    """Mark 20: an inked arrow across the slot, pointing right (craft grid to result)."""
    im = Image.new('RGBA', (20, 20), (0, 0, 0, 0))
    px = im.load()
    x, y = 3, 9
    for k in range(1, 13):
        px[x + k, y] = INK + (255,)
        if k <= 11:
            px[x + k, y + 1] = INK_SOFT + (255,)
    for k in range(1, 5):
        px[x + 13 - k, y - k] = INK + (255,)
        px[x + 13 - k, y + k] = INK + (255,)
        px[x + 12 - k, y + k + 1] = INK_SOFT + (255,)
    px[19, 19] = (INK[0], INK[1], INK[2], 1)
    return im


def call_ring():
    """The call (2026-11-29, Robb: what a lesson wants must really stand out, from our own pack, not only the
    enchantment glint): a white-hot ring on the slot's border, a quest-tip violet glow fading 4 px outwards (over
    the neighbours' edges), a soft light inside that shows wherever the item is transparent, and a spark at each
    corner. 28x28; the item's 16x16 sits at texel (6, 6)."""
    import math
    im = Image.new('RGBA', (28, 28), (0, 0, 0, 0))
    px = im.load()
    core = hx('#fff0ff')
    ring = hx('#ee74ff')
    glow = hx('#cc54ff')
    for y in range(28):
        for x in range(28):
            dx = max(6 - x, x - 21, 0)
            dy = max(6 - y, y - 21, 0)
            d = math.hypot(dx, dy) if dx and dy else max(dx, dy)
            if d == 0:
                edge = min(x - 6, 21 - x, y - 6, 21 - y)
                a = 60 + (110 * (1 - edge / 3.0) if edge < 3 else 0)
                c = mix(core, ring, 0.45)
            elif d <= 1.5:
                c, a = core, 255
            elif d <= 2.5:
                c, a = ring, 255
            elif d <= 6.5:
                c, a = glow, 210 * ((6.5 - d) / 4.0) ** 1.4
            else:
                continue
            px[x, y] = (c[0], c[1], c[2], int(round(a)))
    for (cx, cy) in ((2, 2), (25, 2), (2, 25), (25, 25)):
        for k, (c, a) in enumerate(((core, 255), (ring, 225), (glow, 130))):
            for (ox, oy) in ((0, 0),) if k == 0 else ((k, 0), (-k, 0), (0, k), (0, -k)):
                x, y = cx + ox, cy + oy
                if 0 <= x < 28 and 0 <= y < 28:
                    old = px[x, y]
                    if a >= old[3]:
                        px[x, y] = (c[0], c[1], c[2], a)
    if px[27, 27][3] == 0:
        px[27, 27] = (glow[0], glow[1], glow[2], 1)   # advance 29 whatever the sparks do
    return im


def extra_marks(chosen_seal):
    """Kit marks 18..20, appended to every marks row after the 16 pocket masks, the seal and the small seal.
    ``chosen_seal`` is mark 19, the picked button of a row (tab, category): gen_gui_chrome.draw_seal in gold, drawn
    by gen_gui_kit like its other seals."""
    return [chosen_pocket(), chosen_seal, arrow_mark()]


# ----------------------------------------------------------------------------- home (one main page, 2026-12-12)
#
# Robb after the live test: "minimal umbauen, dass es quasi 1 Hauptseite gibt; mittig bzw. links die Kategorien bzw.
# Seiten, ganz links die Bookmarks". The book's home is one tall page over the whole window (the chest's six rows,
# the three inventory rows and the hotbar, hidden by InventoryVeil): the chapters are silk bookmarks down the
# leather at the far left (column 0), the open chapter's pages are written in two groups beside them (icon in
# column 1, the name across columns 2..8). JournalPage.Home lays it out (the numbers below are mirrored there);
# rows are counted 0..9 down the window.

HOME = 0xE600        # + theme (gen_gui_kit.THEMES order = ChromePage.Theme): the sheet in that theme's frame, the
                     # leather, the bookmark strip, one page of paper; advance 257 like the spread
HOME_THEMES = ('aether', 'quest', 'island', 'forge', 'trade', 'guild', 'beta')   # JournalPage.theme(chapter)
HOME_FRAME = (-14, -2, 189, 225)     # the frame's outer box: wider than a chest, as the skill pages' sheet
HOME_TAB = 0xE610    # + 4 * chapter + look: a chapter's bookmark at its own row (HOME_TAB_ROWS)
HOME_WASH = 0xE640   # + row 1..9: the gold wash under the page's one strong line
HOME_PAPER = (22, 16, 182, 216)      # the paper, GUI px (inclusive); the strip runs from HOME_STRIP_X0 to its left
HOME_STRIP_X0 = -7
HOME_TAB_X = -22                     # GUI x of a bookmark glyph's texel 0
HOME_TAB_W, HOME_TAB_H = 50, 18
HOME_TAB_ROWS = {'today': 0, 'character': 1, 'journey': 2, 'atlas': 3, 'workshop': 4, 'company': 5, 'settings': 9}
HOME_WASH_X, HOME_WASH_W = 24, 157
HOME_ICON_COL = 1
HOME_TEXT_X = 47                     # a line's name: three px right of its icon
HOME_TEXT_MAX = 128                  # ... to six short of the paper's edge
HOME_CAPTION_X = 30
HOME_GROUP_ROWS = ((1, 2, 3, 4, 5), (6, 7, 8, 9))   # where a group's lines stand; row 9 is the page's foot
HOME_CAPTION_TOPS = (24, 127)        # a group's heading: over row 1, and in the band between the chest and the rows
HOME_TEXT_DROP = 4                   # a line's words: this far under its slot's top
# A bookmark's name stands left of its tail (JournalPage HOME_LABEL_*), at its slot's top + HOME_TEXT_DROP: the
# fonts of the rows no line stands on (row 0, Today's) are made too.


def home_slot_y(r):
    """Item top of window row r: 0..5 the chest, 6..8 the inventory rows, 9 the hotbar (a six-row chest screen)."""
    if r < 6:
        return 18 + 18 * r
    if r < 9:
        return 139 + 18 * (r - 6)
    return 197


def home_text_tops():
    """Every GUI y a line of words starts at on the home page: font aetherion:jrn_y<top> for each."""
    tops = set(HOME_CAPTION_TOPS)
    for r in HOME_TAB_ROWS.values():
        tops.add(home_slot_y(r) + HOME_TEXT_DROP)
    for group in HOME_GROUP_ROWS:
        for r in group:
            tops.add(home_slot_y(r) + HOME_TEXT_DROP)
    return sorted(tops)


def wide_frame(cv, th):
    """The menu frame in a theme's accent round the whole window, one size up from a chest's (the skill pages' sheet
    wears the same, gen_skill_tree_art.sheet): the home page is a book of its own, not a chest."""
    x0, y0, x1, y1 = HOME_FRAME
    cv.rect(x0, y0, x1, y1, th.t(gc.OUT))
    rim_hi = mix(th.t(gc.RIM_HI), th.acc, 0.45)
    rim_mid = mix(th.t(gc.RIM_MID), th.acc, 0.22)
    cv.rect(x0 + 1, y0 + 1, x1 - 1, y1 - 1, rim_mid)
    cv.hline(x0 + 1, x1 - 1, y0 + 1, rim_hi)
    cv.vline(x0 + 1, y0 + 1, y1 - 1, rim_hi)
    cv.hline(x0 + 1, x1 - 1, y1 - 1, th.t(gc.RIM_LO))
    cv.vline(x1 - 1, y0 + 1, y1 - 1, th.t(gc.RIM_LO))
    cv.rect(x0 + 2, y0 + 2, x1 - 2, y1 - 2, th.t(gc.BEV_LO))
    body = th.t(gc.BODY)
    cv.rect(x0 + 3, y0 + 3, x1 - 3, y1 - 3, body)
    for k, t in ((0, 0.24), (1, 0.12), (2, 0.05)):
        cv.hline(x0 + 3, x1 - 3, y0 + 3 + k, mix(body, th.t(gc.BEV_HI), t))
    for y in range(2, 14):
        t = (y - 2) / 11.0
        cv.hline(x0 + 4, x1 - 4, y, mix(mix(body, th.acc, 0.16), body, t))
    for (cx, cy, dx, dy) in ((x0, y0, 1, 1), (x1, y0, -1, 1), (x0, y1, 1, -1), (x1, y1, -1, -1)):
        cv.put(cx, cy, (0, 0, 0), 0)
        cv.put(cx + dx, cy, (0, 0, 0), 0)
        cv.put(cx, cy + dy, (0, 0, 0), 0)
        cv.put(cx + dx, cy + dy, th.t(gc.OUT))
    rx0, ry0, rx1, ry1 = x0 + 2, y0 + 3, x1 - 2, y1 - 2
    ring = mix(th.acc_faint, th.acc_dim, 0.5)
    cv.hline(rx0, rx1, ry0, ring)
    cv.hline(rx0, rx1, ry1, ring)
    cv.vline(rx0, ry0, ry1, ring)
    cv.vline(rx1, ry0, ry1, ring)
    gc.draw_corner(cv, th, rx0, ry0, 1, 1)
    gc.draw_corner(cv, th, rx1, ry0, -1, 1)
    gc.draw_corner(cv, th, rx0, ry1, 1, -1)
    gc.draw_corner(cv, th, rx1, ry1, -1, -1)


def home(th):
    """The home sheet: a theme's frame, the leather cover over the whole window, the strip the bookmarks lie on at the
    left, and one page of the Journal's paper, ruled where the lines stand."""
    px0, py0, px1, py1 = HOME_PAPER
    sx0 = HOME_STRIP_X0
    cv = Canvas()
    wide_frame(cv, th)
    for y in range(py0 - 2, py1 + 3):
        for x in range(sx0 - 2, px1 + 3):
            cv.put(x, y, gc._paper(LEATHER, x, y, 6))
    # the strip: the cover's inside, a shade darker, a stitched seam down its outer edge
    for y in range(py0, py1 + 1):
        for x in range(sx0, px0 - 1):
            cv.put(x, y, gc._paper(mix(LEATHER, LEATHER_LO, 0.30), x, y, 5))
        if (y - py0) % 4 < 2:
            cv.put(sx0 + 2, y, mix(LEATHER_HI, GOLD_DEEP, 0.25))
    for x in range(sx0 - 2, px1 + 3):
        cv.put(x, py0 - 2, LEATHER_HI)
        cv.put(x, py1 + 2, LEATHER_LO)
    for y in range(py0 - 2, py1 + 3):
        cv.put(sx0 - 2, y, LEATHER_HI)
        cv.put(px1 + 2, y, LEATHER_LO)
    # stacked page edges, then the paper: it falls into the binding at the left like a page into its spine
    for y in range(py0, py1 + 2):
        cv.put(px1 + 1, y, PAPER_EDGE)
    for x in range(px0, px1 + 2):
        cv.put(x, py1 + 1, PAPER_EDGE)
    for y in range(py0, py1 + 1):
        for x in range(px0, px1 + 1):
            edge = min(px1 - x, y - py0, py1 - y)
            t = 0.0 if edge >= 8 else (8 - edge) / 8.0 * 0.42
            t += max(0.0, (7 - (x - px0)) / 7.0) * 0.50
            cv.put(x, y, gc._paper(mix(PAGE, PAGE_DARK, min(1.0, t)), x, y))
    for y in range(py0 - 1, py1 + 2):
        cv.put(px0 - 1, y, LEATHER_LO)
    gc.draw_diamond(cv, px0 - 1, py0 - 1, 1, GOLD, GOLD_DEEP)
    # ruled like the spread: a line under every row a name can stand on; the last rule of the lower block is
    # dotted, the page's foot (row 9) stands under it
    solid = [r for r in HOME_GROUP_ROWS[0][:4]] + [6, 7]
    for r in solid + [8]:
        y = home_slot_y(r) + 17
        for x in range(px0 + 5, px1 - 4):
            if r == 8 and x % 3 != 0:
                continue
            if r != 8 and x - px0 < 12 and x % 2:
                continue
            cv.put(x, y, RULE)
    for (cx, cy, dx, dy) in ((px1 - 3, py0 + 3, -1, 1), (px1 - 3, py1 - 3, -1, -1)):
        for k in range(4):
            cv.put(cx + dx * k, cy, INK_SOFT)
            cv.put(cx, cy + dy * k, INK_SOFT)
    cv.put(255 - gc.OX, 120, INK, 1)
    return cv.im


def home_tab(silk, sigil, look):
    """A chapter's bookmark: silk laid across the strip, its tail (notched) reaching out over the window's left rim,
    the chapter's sigil on the slot of column 0. Looks as the ribbons had them: 0 open (tucked under the page),
    1 the chapter you are in (longer, gold thread, its head pointing into the page), 2 new (sparks), 3 next to
    unlock (pale, short). Texel (0, 0) = GUI (HOME_TAB_X, slot top - 1)."""
    im = Image.new('RGBA', (HOME_TAB_W, HOME_TAB_H), (0, 0, 0, 0))
    px = im.load()
    base = hx(silk)
    if look == 3:
        base = mix(base, hx('#8d8474'), 0.62)
    alpha = 165 if look == 3 else 255
    # GUI x of the tail's tip and of the head's end
    g0, g1 = {0: (-17, 21), 1: (-21, 25), 2: (-17, 21), 3: (-10, 21)}[look]
    x0, x1 = g0 - HOME_TAB_X, g1 - HOME_TAB_X
    top, bottom = 2, 15
    mid = (top + bottom) / 2.0
    for y in range(top, bottom + 1):
        for x in range(x0, x1 + 1):
            if x - x0 < 4 and abs(y - mid) < (4 - (x - x0)):     # the notch at the tail
                continue
            if look == 1 and x1 - x < 5 and abs(y - mid) > (x1 - x) + 2.5:   # the head: a point into the page
                continue
            c = base
            if y == top or y == bottom:
                c = mix(base, INK, 0.40)
            elif y == top + 2:
                c = mix(base, (255, 255, 255), 0.26)
            elif y >= bottom - 2:
                c = mix(base, INK, 0.12)
            if look != 1 and x1 - x < 3:
                c = mix(c, INK, 0.45 - 0.12 * (x1 - x))          # it goes under the page
            px[x, y] = (c[0], c[1], c[2], alpha)
    if look == 1:
        for x in range(x0 + 4, x1 - 4):
            px[x, top + 1] = GOLD + (255,)
            px[x, bottom - 1] = GOLD + (255,)
    glyph = SIGILS[sigil]
    ink = hx('#fff4dc') if look != 3 else mix(hx('#fff4dc'), base, 0.5)
    shadow = mix(base, INK, 0.55)
    sx, sy = 13 - HOME_TAB_X, 5
    for j, row in enumerate(glyph):
        for i, ch in enumerate(row):
            if ch == '#':
                px[sx + i, sy + j + 1] = shadow + (alpha,)
    for j, row in enumerate(glyph):
        for i, ch in enumerate(row):
            if ch == '#':
                px[sx + i, sy + j] = ink + (alpha,)
    if look == 2:
        for (x, y) in ((-3, 0), (-2, 1), (-3, 2), (-4, 1), (9, 14), (10, 15), (9, 16), (8, 15)):
            px[x - HOME_TAB_X, y] = GOLD + (255,)
        px[-3 - HOME_TAB_X, 1] = (255, 255, 255, 255)
        px[9 - HOME_TAB_X, 15] = (255, 255, 255, 255)
    if px[HOME_TAB_W - 1, HOME_TAB_H - 1][3] == 0:
        px[HOME_TAB_W - 1, HOME_TAB_H - 1] = (INK[0], INK[1], INK[2], 1)   # every bookmark measures the same
    return im


def home_wash():
    """The gold wash under the home page's one strong line: its icon and its name. Texel (0, 0) = GUI
    (HOME_WASH_X, slot top - 1)."""
    w = HOME_WASH_W
    im = Image.new('RGBA', (w, 18), (0, 0, 0, 0))
    px = im.load()
    wash = mix(PAGE, hx('#f2cf6b'), 0.55)
    edge = mix(GOLD_DEEP, INK, 0.15)
    for y in range(0, 18):
        for x in range(0, w - 1):
            if x in (0, w - 2) and y in (0, 17):
                continue
            border = x in (0, w - 2) or y in (0, 17)
            c = edge if border else mix(wash, PAGE, 0.25 * (y / 17.0))
            px[x, y] = (c[0], c[1], c[2], 255 if border else 215)
    px[w - 1, 17] = (INK[0], INK[1], INK[2], 1)
    return im


def add_home_glyphs(add, themes):
    """``themes``: gen_gui_kit's (key, gc.Theme) in ChromePage.Theme order."""
    for t, (key, th) in enumerate(themes):
        if key in HOME_THEMES:
            add('journal_home_%s' % key, home(th), 23, 256, [chr(HOME + t)])
    for n, (key, silk, sigil) in enumerate(CHAPTERS):
        if key not in HOME_TAB_ROWS:
            continue
        sheet = Image.new('RGBA', (HOME_TAB_W * 4, HOME_TAB_H), (0, 0, 0, 0))
        for look in range(4):
            sheet.alpha_composite(home_tab(silk, sigil, look), (HOME_TAB_W * look, 0))
        top = home_slot_y(HOME_TAB_ROWS[key]) - 1
        add('journal_home_tab_%s' % key, sheet, 13 - top, HOME_TAB_H,
            [''.join(chr(HOME_TAB + 4 * n + k) for k in range(4))])
    wash = home_wash()
    for r in range(1, 10):
        add('journal_home_wash_%d' % r, wash, 13 - (home_slot_y(r) - 1), 18, [chr(HOME_WASH + r)])


def write_home_fonts(root):
    """aetherion:jrn_y<top>: vanilla text with its top at GUI y <top>, one font for every line of the home page and
    of the stats ledger."""
    font_dir = os.path.join(root, 'assets/aetherion/font')
    with open(os.path.join(font_dir, 'mgr_caption_1.json'), encoding='utf-8') as f:
        caption = json.load(f)
    for name in os.listdir(font_dir):
        if name.startswith('jrn_y') and name.endswith('.json'):
            os.remove(os.path.join(font_dir, name))
    for top in sorted(set(home_text_tops()) | set(stats_tops())):
        providers = []
        for p in caption['providers']:
            q = dict(p)
            if q.get('type') == 'bitmap':
                q['ascent'] = p['ascent'] - (top - 37)
            providers.append(q)
        with open(os.path.join(font_dir, 'jrn_y%d.json' % top), 'w', encoding='utf-8', newline=chr(10)) as f:
            json.dump({'providers': providers}, f, ensure_ascii=True, separators=(',', ':'))


# ----------------------------------------------------------------------------- stats ledger (Character › Stats)
#
# Robb after the live test (2026-12-12): the captions under the seals ran into each other, the spine ran under a
# seal, the vanilla items did not say which stat they were. The page is a ledger over the whole window now, like
# the skill pages (InventoryVeil hides the inventory rows): two columns of seven stats, each a small ink pictogram
# (drawn here, into the sheet), its name and under it its value. StatsOverviewGUI writes the words
# (JournalPage.Sheet); STATS_* below are mirrored there.

STATS_SHEET = 0xE660
STATS_PAPER = (-7, 16, 182, 216)
STATS_COLS = (-3, 95)                # GUI x of a column's pictogram
STATS_FOLD_X = 91                    # the dotted fold between the columns
STATS_TEXT_DX = 15                   # a stat's words: this far right of its pictogram's left edge
STATS_HEAD_TOP = 23                  # the two headings
STATS_FIRST, STATS_PITCH = 36, 23    # a stat's block: its name's top, and the next block's
STATS_VALUE_DY = 10                  # the value under the name
STATS_FOOT_TOP = 201                 # the foot note beside Back (the hotbar's row)
STATS_ICONS = {
    'health': [".##...##.", "####.####", "#########", "#########", ".#######.", "..#####..", "...###...", "....#....",
               "........."],
    'defense': ["#########", "#.......#", "#..###..#", "#..###..#", ".#..#..#.", ".#.....#.", "..#...#..", "...#.#...",
                "....#...."],
    'damage': [".......##", "......###", ".....###.", "....###..", "#..###...", ".####....", "..##.....", ".#.##....",
               "#...#...."],
    'crit_chance': ["....#....", "....#....", "...###...", "..#####..", "#########", "..#####..", "...###...",
                    "....#....", "....#...."],
    'crit_damage': ["#...#...#", ".#..#..#.", "..#.#.#..", "...###...", "#########", "...###...", "..#.#.#..",
                    ".#..#..#.", "#...#...#"],
    'speed': ["#...#....", ".#...#...", "..#...#..", "...#...#.", "....#...#", "...#...#.", "..#...#..", ".#...#...",
              "#...#...."],
    'attack_spread': ["#...#...#", "#...#...#", ".#..#..#.", ".#..#..#.", "..#.#.#..", "..#.#.#..", "...###...",
                      "...###...", "....#...."],
    'mining_power': [".#####...", "#....##..", "......##.", ".....####", "....##.##", "...##...#", "..##.....",
                     ".##......", "##......."],
    'fortune': [".##...##.", "####.####", "####.####", ".#######.", "...###...", ".#######.", "####.####", "####.####",
                ".##.#.##."],
    'spread': ["##.##.##.", "##.##.##.", ".........", "##.##.##.", "##.##.##.", ".........", "##.##.##.", "##.##.##.",
               "........."],
    'harvest': ["....#....", "...#.#...", "..#.#.#..", "...#.#...", "..#.#.#..", "...#.#...", "....#....", "....#....",
                "....#...."],
    'catch_rate': [".##...##.", ".##...##.", ".........", "#..###..#", "#.#####.#", "..#####..", ".#######.",
                   ".#######.", "..##.##.."],
    'fish_speed': ["....##...", "....#.#..", "....##...", "....#....", "....#....", "#...#....", "#...#....",
                   ".#..#....", "..##....."],
    'fish_catch': [".........", "..###...#", ".#####.##", "###.#####", "#########", ".#####.##", "..###...#",
                   ".........", "........."],
}
# top to bottom, the left column then the right (StatsOverviewGUI.STATS in the same order)
STATS_ORDER = ('health', 'defense', 'damage', 'crit_chance', 'crit_damage', 'speed', 'attack_spread',
               'mining_power', 'fortune', 'spread', 'harvest', 'catch_rate', 'fish_speed', 'fish_catch')


def stats_tops():
    """Every GUI y the stats page writes words at (fonts aetherion:jrn_y<top>)."""
    tops = {STATS_HEAD_TOP, STATS_FOOT_TOP}
    for i in range(7):
        tops.add(STATS_FIRST + STATS_PITCH * i)
        tops.add(STATS_FIRST + STATS_PITCH * i + STATS_VALUE_DY)
    return sorted(tops)


def paper_sheet(cv, box):
    """Leather and one tall leaf of paper over the whole window (the skill pages' sheet), ink brackets in its
    corners."""
    px0, py0, px1, py1 = box
    for y in range(py0 - 2, py1 + 3):
        for x in range(px0 - 2, px1 + 3):
            cv.put(x, y, gc._paper(LEATHER, x, y, 6))
    for x in range(px0 - 2, px1 + 3):
        cv.put(x, py0 - 2, LEATHER_HI)
        cv.put(x, py1 + 2, LEATHER_LO)
    for y in range(py0 - 2, py1 + 3):
        cv.put(px0 - 2, y, LEATHER_HI)
        cv.put(px1 + 2, y, LEATHER_LO)
    for y in range(py0, py1 + 2):
        cv.put(px0 - 1, y, PAPER_EDGE)
        cv.put(px1 + 1, y, PAPER_EDGE)
    for x in range(px0 - 1, px1 + 2):
        cv.put(x, py1 + 1, PAPER_EDGE)
    for y in range(py0, py1 + 1):
        for x in range(px0, px1 + 1):
            edge = min(x - px0, px1 - x, y - py0, py1 - y)
            t = 0.0 if edge >= 8 else (8 - edge) / 8.0 * 0.42
            cv.put(x, y, gc._paper(mix(PAGE, PAGE_DARK, min(1.0, t)), x, y))
    for (cx, cy, dx, dy) in ((px0 + 3, py0 + 3, 1, 1), (px1 - 3, py0 + 3, -1, 1),
                             (px0 + 3, py1 - 3, 1, -1), (px1 - 3, py1 - 3, -1, -1)):
        for k in range(4):
            cv.put(cx + dx * k, cy, INK_SOFT)
            cv.put(cx, cy + dy * k, INK_SOFT)
    gc.draw_diamond(cv, 87, py0 - 1, 1, GOLD, GOLD_DEEP)


def stats_sheet(th):
    cv = Canvas()
    wide_frame(cv, th)
    paper_sheet(cv, STATS_PAPER)
    px0, py0, px1, py1 = STATS_PAPER
    # a rule under each heading, a dotted fold between the columns, a dotted rule over the foot
    for col_x in STATS_COLS:
        for x in range(col_x - 1, col_x + 84):
            cv.put(x, STATS_HEAD_TOP + 10, RULE)
    last = STATS_FIRST + STATS_PITCH * 6 + STATS_VALUE_DY + 8
    for y in range(STATS_HEAD_TOP, last + 1):
        if y % 3 == 0:
            cv.put(STATS_FOLD_X, y, RULE)
    for x in range(px0 + 5, px1 - 4):
        if x % 3 == 0:
            cv.put(x, 194, RULE)
    # the pictograms: ink on a small pressed tablet
    tablet = mix(PAGE, PAGE_DARK, 0.55)
    for n, key in enumerate(STATS_ORDER):
        x0 = STATS_COLS[n // 7] - 1
        y0 = STATS_FIRST + STATS_PITCH * (n % 7) + 1
        for y in range(13):
            for x in range(13):
                if (x in (0, 12)) and (y in (0, 12)):
                    continue
                edge = x in (0, 12) or y in (0, 12)
                cv.put(x0 + x, y0 + y, mix(tablet, INK_SOFT, 0.35) if edge else gc._paper(tablet, x0 + x, y0 + y, 3))
        for j, row in enumerate(STATS_ICONS[key]):
            for i, ch in enumerate(row):
                if ch == '#':
                    cv.put(x0 + 2 + i, y0 + 2 + j, INK)
    # Back: a small seal on the hotbar's first slot, bottom left
    gc.draw_seal(cv, (197 + 7.5 - 25.5) / 18.0, 0, gc.BUTTON_R)
    cv.put(255 - gc.OX, 120, INK, 1)
    return cv.im


def add_stats_glyphs(add, themes):
    for key, th in themes:
        if key == 'aether':
            add('journal_stats', stats_sheet(th), 23, 256, [chr(STATS_SHEET)])


# ----------------------------------------------------------------------------- kit hook + fonts

def add_glyphs(add):
    """Called by gen_gui_kit.main with its add(name, image, ascent, height, chars)."""
    add('journal_spread', spread(), 23, 256, [chr(SPREAD)])
    for n, (key, silk, sigil) in enumerate(CHAPTERS):
        sheet = Image.new('RGBA', (80, 28), (0, 0, 0, 0))
        for look in range(4):
            sheet.alpha_composite(ribbon(silk, sigil, look), (20 * look, 0))
        add('journal_ribbon_%s' % key, sheet, 1, 28, [''.join(chr(RIBBON + 4 * n + k) for k in range(4))])
    hi = highlight()
    for r in range(1, 5):
        add('journal_highlight_%d' % r, hi, 13 - (17 + 18 * r), 20, [chr(HIGHLIGHT + r - 1)])
    call = call_ring()
    for r in range(6):
        add('call_%d' % r, call, 13 - (12 + 18 * r), 28, [chr(CALL + r)])
    # Under a six-row chest: the player's own inventory (rows at GUI y 139, 157, 175) and the hotbar (y 197), so a
    # menu can ring the item in the player's pockets it wants (2026-12-04, the booster sockets).
    for r, top in enumerate((139, 157, 175, 197)):
        add('call_inv_%d' % r, call, 13 - (top - 6), 28, [chr(CALL + 6 + r)])
    add('journal_sheet', turn_sheet(), 13 - TOP, BOTTOM + 1 - TOP, [chr(SHEET)])
    add_leaf_glyphs(add)


def token_provider():
    """The sixteen page-name marks: no picture, no width (a space provider), so they change nothing on the page."""
    return {'type': 'space', 'advances': {chr(TOKEN + k): 0 for k in range(16)}}


def write_line_fonts(root):
    """aetherion:jrn_line_N = mgr_caption_1 (text top at GUI y 37) moved to LINE_TOPS[N-1]."""
    font_dir = os.path.join(root, 'assets/aetherion/font')
    with open(os.path.join(font_dir, 'mgr_caption_1.json'), encoding='utf-8') as f:
        caption = json.load(f)
    # row 0 (text top at GUI y 22) for the sub-pages' line lists (JournalPage.Leaf.line, the Teleports page)
    for n, top in [(0, 22)] + list(enumerate(LINE_TOPS, start=1)):
        providers = []
        for p in caption['providers']:
            q = dict(p)
            if q.get('type') == 'bitmap':
                q['ascent'] = p['ascent'] - (top - 37)
            providers.append(q)
        with open(os.path.join(font_dir, 'jrn_line_%d.json' % n), 'w', encoding='utf-8', newline='\n') as f:
            json.dump({'providers': providers}, f, ensure_ascii=True, separators=(',', ':'))
    # a label too long for one line is written in two, over and under the row's middle (2026-12-09: no label is cut
    # any more): aetherion:jrn_hi_N and jrn_lo_N, rows 1..4 (JournalPage.HI_FONTS / LO_FONTS)
    for n, top in enumerate(LINE_TOPS, start=1):
        for name, shift in (('hi', -TWO_LINE_UP), ('lo', TWO_LINE_DOWN)):
            providers = []
            for p in caption['providers']:
                q = dict(p)
                if q.get('type') == 'bitmap':
                    q['ascent'] = p['ascent'] - (top + shift - 37)
                providers.append(q)
            with open(os.path.join(font_dir, 'jrn_%s_%d.json' % (name, n)), 'w', encoding='utf-8', newline='\n') as f:
                json.dump({'providers': providers}, f, ensure_ascii=True, separators=(',', ':'))


def write_crumb_fonts(root):
    """aetherion:jrn_crumb_N: the way on the strip under a sub-page of N rows (JournalPage.CRUMB_FONTS)."""
    font_dir = os.path.join(root, 'assets/aetherion/font')
    with open(os.path.join(font_dir, 'mgr_caption_1.json'), encoding='utf-8') as f:
        caption = json.load(f)
    for rows in range(1, 7):
        providers = []
        for p in caption['providers']:
            q = dict(p)
            if q.get('type') == 'bitmap':
                q['ascent'] = p['ascent'] - (crumb_top(rows) - 37)
            providers.append(q)
        with open(os.path.join(font_dir, 'jrn_crumb_%d.json' % rows), 'w', encoding='utf-8', newline=chr(10)) as f:
            json.dump({'providers': providers}, f, ensure_ascii=True, separators=(',', ':'))


# ----------------------------------------------------------------------------- preview

def preview(path, frame_im, plate_draw=None, chapter=1, lines=(), strong=None, looks=None):
    """A composed page for checking the art: frame, spread, ribbons, the strong line, and line text in the plate caps
    (the game draws the vanilla font there)."""
    im = Image.new('RGBA', (256, 256), (34, 36, 40, 255))
    im.alpha_composite(frame_im)
    im.alpha_composite(spread())
    looks = looks or {}
    for n, (key, silk, sigil) in enumerate(CHAPTERS):
        look = looks.get(key, 1 if n == chapter else 0)
        if look is None:
            continue
        im.alpha_composite(ribbon(silk, sigil, look), (6 + 18 * n + gc.OX, 12 + gc.OY))
    if strong is not None:
        r, side = strong
        im.alpha_composite(highlight(), ((6 if side == 0 else 96) + gc.OX, 17 + 18 * r + gc.OY))
    if plate_draw:
        plate_draw(im)
    for (r, side, text, colour) in lines:
        x = (28 if side == 0 else 118) + gc.OX
        y = LINE_TOPS[r - 1] + gc.OY
        for ch in text.upper():
            if ch == ' ':
                x += 4
                continue
            rows = gc.FONT.get(ch)
            if not rows:
                continue
            for j, row in enumerate(rows):
                for i, on in enumerate(row):
                    if on == '#':
                        im.putpixel((x + i, y + j), hx(colour) + (255,))
            x += len(rows[0]) + 1
    im.resize((768, 768), Image.NEAREST).save(path)
