#!/usr/bin/env python3
"""The skill pages' art: Journal > Skills (the six skills down the left) and one tree per skill.

    python gen_skill_tree_art.py [1.21.1 item textures: a folder of <item>.png or the 1.21.1 client jar]

Writes into AetherionItems:
    resourcepack/assets/aetherion/font/skilltree.json             every art glyph, plus the pack's move spaces
    resourcepack/assets/aetherion/textures/font/skilltree/*.png   the sheet, plates, seals, lines
    resourcepack/assets/aetherion/font/skt_<y>.json               vanilla text moved so its capitals start at GUI y
    src/main/resources/skilltree-art.json                         what de.aetherion.items.skill.tree.SkillArt reads

The split: Java (SkillArt, SkillPages) knows the slots, the anchors (slot middles, list rows) and each node's state;
everything about how a thing looks lives here and reaches Java through skilltree-art.json: code points, advances,
where a glyph sits against its anchor, the text rows and their x, the colours, the transitions' roles
(tree_anim.py). A new look is a run of this script. Slots stay where "layout" says (a node must sit on a slot so its
tooltip answers the mouse; its picture may sit a few pixels off the slot's middle, see LANE_SHIFT).

The look (2026-12-11, the visual pass; Robb: "extrem clean", one visual language with the Journal): the Journal's
own things and nothing else. A node is one of the Journal's ink seals (gen_gui_chrome.draw_seal) whose ring is cut
in three: a rank turns a third of it gold, the third rank the whole seal (the Journal's picked seal). Values are
round, abilities six-sided; both hold a 16 px item whole. A lane's last node wears a second fine ring. What can be
learned now wears an amber ring. The list is a page of Journal lines: seal, name, level, and the row's rule is its
XP bar.

The page fills the whole window: the 6-row chest plus the player's inventory area, whose slots
de.aetherion.core.api.InventoryVeil fills with blank tooltip items while a skill page is open. Title glyph tops sit at
GUI y = 13 - ascent (title at (8, 6)); a bitmap glyph advances by its last non-empty column + 1, so every cell carries
an alpha-1 pin in its top-right corner and advances cell width + 1. Node icons point at the vanilla item textures
(nothing is copied into the pack); their advances come from the 1.21.1 textures given on the command line.
Vanilla draws the "Inventory" label after the title; the text shader keeps it behind the page (see TEXT_COLOURS).
"""
import json
import math
import os
import re
import sys
import zipfile

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import gen_gui_chrome as gc  # noqa: E402
from gen_gui_chrome import mix  # noqa: E402

ROOT = os.path.normpath(os.path.join(HERE, '..'))
PACK = os.path.join(ROOT, 'resourcepack')
FONT_DIR = os.path.join(PACK, 'assets', 'aetherion', 'font')
TEX_DIR = os.path.join(PACK, 'assets', 'aetherion', 'textures', 'font', 'skilltree')
TEX_REF = 'aetherion:font/skilltree/'
ART_JSON = os.path.join(ROOT, 'src', 'main', 'resources', 'skilltree-art.json')
TREE_NODE = os.path.join(ROOT, 'src', 'main', 'java', 'de', 'aetherion', 'items', 'skill', 'tree', 'TreeNode.java')
CAPTION_FONT = os.path.join(FONT_DIR, 'mgr_caption_1.json')   # vanilla pages moved to GUI y 37 (gen_gui_chrome)
CAPTION_TOP = 37
FONT_KEY = 'aetherion:skilltree'
FIRST_CP = 0xE000

# ------------------------------------------------------------------------------------------------ palette
# The Journal's own tones (gen_gui_chrome / gen_journal_art): parchment, sepia ink, the gold of a picked seal.
PAGE = gc.PAGE
PAGE_DARK = gc.PAGE_DARK
INK = gc.INK
INK_SOFT = gc.INK_SOFT
FADED = (0x9C, 0x8B, 0x6E)
PENCIL = (0xB4, 0xA4, 0x84)
AMBER = (0xA8, 0x59, 0x0A)          # JournalPage.Ink.AMBER: what opens next, what there is to spend
AMBER_LIT = (0xD8, 0x7A, 0x12)      # the ring round what can be learned now
GOLD = (0xF4, 0xD2, 0x7A)
GOLD_DEEP = (0xC7, 0x9A, 0x3A)
SEAL = mix(PAGE_DARK, INK_SOFT, 0.18)        # a seal's ring
SEAL_IN = mix(PAGE, PAGE_DARK, 0.65)         # its pressed middle
WASH = mix(PAGE, (0xF2, 0xCF, 0x6B), 0.60)   # the middle of a picked seal
RULE = mix(PAGE_DARK, INK_SOFT, 0.32)        # the Journal's ruled lines
PLATE = (0x2B, 0x25, 0x33)
CREAM = (0xF2, 0xE6, 0xC8)
LEATHER = (0x4A, 0x2C, 0x1C)
LEATHER_HI = (0x6B, 0x41, 0x29)
LEATHER_LO = (0x2A, 0x17, 0x0E)
LILAC = '#9d86cf'

# The colours SkillArt draws with, by role: 'art' tints every art glyph (white = the bitmap's own colours), the rest
# are text. EVERY glyph of a page has one of these colours, nudged by page_colour() to a value no other text uses:
# the text shader lifts glyphs of exactly these colours one unit towards the viewer (tools/gen_carrier.py, block
# aetherion-pages), so vanilla's "Inventory" label, drawn after the title at the old depth, stays hidden behind the
# page's opaque art. A glyph in any other colour is hidden behind the sheet too, so a new colour goes in here, and
# gen_carrier.py runs after this script whenever the colours change (SkillArtTest checks both). The order is the
# tint number a moving glyph carries (tree_anim.py): append only.
TEXT_COLOURS = {
    'art': (0xFF, 0xFF, 0xFF),
    'ink': INK, 'ink_soft': INK_SOFT, 'faded': FADED, 'pencil': PENCIL, 'amber': AMBER,
    'icon_dormant': (0xDC, 0xD0, 0xB8),
    'fresh': (0x8E, 0x2B, 0x2B),        # JournalPage.Ink.FRESH: the skill pages do not draw it, the Journal's lines do
}


def hexc(c):
    return '#%02x%02x%02x' % c


def page_colour(c):
    """c with the lowest bit of its blue flipped: the same to the eye, but a value no other text of ours uses."""
    return c[0], c[1], c[2] ^ 1


def rgba(c, a=255):
    return c[0], c[1], c[2], int(max(0, min(255, a)))


# ------------------------------------------------------------------------------------------------ geometry
def slot_y(r):
    """Item top of slot row r: 0..5 the chest, 6..8 the inventory, 9 the hotbar (6-row chest screen)."""
    if r < 6:
        return 18 + 18 * r
    if r < 9:
        return 139 + 18 * (r - 6)
    return 197


def slot_x(c):
    return 8 + 18 * c


def centre(c, r):
    """A slot's middle (the boundary between its 8th and 9th pixel)."""
    return slot_x(c) + 8, slot_y(r) + 8


def ascent_for(top):
    """Ascent that puts a glyph's top row at GUI y ``top``."""
    return 13 - top


# The skills in list order (SkillTrees.ORDER) and the plate names.
SKILLS = ['MINING', 'FORAGING', 'FARMING', 'FISHING', 'COMBAT', 'DUNGEON']
PLATES = {
    'en': {'MINING': 'MINING', 'FORAGING': 'FORAGING', 'FARMING': 'FARMING', 'FISHING': 'FISHING',
           'COMBAT': 'COMBAT', 'DUNGEON': 'DUNGEON', 'LIST': 'SKILLS'},
    'de': {'MINING': 'BERGBAU', 'FORAGING': 'HOLZSAMMELN', 'FARMING': 'ACKERBAU', 'FISHING': 'ANGELN',
           'COMBAT': 'KAMPF', 'DUNGEON': 'DUNGEON', 'LIST': 'SKILLS'},
}
PAPER_BOX = (-7, 16, 182, 216)     # the parchment, GUI px (inclusive)

# The list page: Journal lines. One skill per slot row, its seal in column 0, the name beside it, the level at the
# right edge; the rule under a row is its XP bar. A heading over the gathering skills and one over the fighting ones.
LIST_ROWS = [2, 3, 4, 5, 7, 8]
SECTION_ROWS = [1, 6]              # "Gathering" over row 2, "Fighting" over row 7
LIST_COL = 0
SECTIONS = [(0, 4), (4, 2)]        # (first list entry, how many): the entries under each heading share a rack
NAME_X = 30
RIGHT_X = 176
SECTION_X = 8
SECTION_DROP = 6                   # a heading's capitals this far under its slot row's top
ROW_TEXT_DROP = 4                  # a row's text: centred on its 16 px
RULE_DROP = 17                     # the rule: the pixel row between two slot rows
FOOTER_TOP = 203

# The tree page: the emblem (tier I) on the left, four lanes of four nodes growing right. The chest and the
# inventory area are 13 px apart, so the lanes' slot rows are not evenly spaced; the pictures sit a few pixels off
# their slots' middles (LANE_SHIFT, EMBLEM_SHIFT) so that the trunk is the same length above and below the emblem.
LANE_ROWS = [2, 4, 6, 8]
LANE_SHIFT = [-3, -3, -2, -2]
TIER_COLS = [2, 4, 6, 8]
EMBLEM_SLOT = (0, 5)               # (column, row)
EMBLEM_SHIFT = 4
NODE_R = 11                        # a node's seal: 22 px wide
HEX_V = 6.5                        # an ability's seal: six-sided, 22 x 24, its slopes two across for one down
EMBLEM_R = 15
TRUNK_X = 36                       # the trunk is 2 px wide: x 35..36
BACK_SLOT = (0, 0)
RESET_SLOT = (8, 0)
HEADER_TOP = 22
HEADER_LEFT_X = 30
HEADER_RIGHT_X = 147
LANE_LABEL_X = 40
LANE_LABEL_ABOVE = 22              # a lane's name: its capitals' top this far over the lane's middle
RULER_TOP = 201

RANKS = 3
SHAPES = ['circle', 'hex', 'circle_end', 'hex_end']
LOOKS = ['locked', 'dormant', 'rank_0', 'rank_1', 'rank_2', 'rank_3']


def lane_ys():
    return [centre(0, r)[1] + s for r, s in zip(LANE_ROWS, LANE_SHIFT)]


def emblem_xy():
    x, y = centre(*EMBLEM_SLOT)
    return x, y + EMBLEM_SHIFT


def list_ys():
    """The middles of the list's seals."""
    return [centre(LIST_COL, r)[1] for r in LIST_ROWS]


# ------------------------------------------------------------------------------------------------ cells
def blank(w, h):
    return Image.new('RGBA', (w, h), (0, 0, 0, 0))


def pin(im):
    """Alpha-1 pixel in the top-right corner: the client then measures the full cell width."""
    px = im.load()
    x = im.width - 1
    if px[x, 0][3] == 0:
        px[x, 0] = (0, 0, 0, 1)
    return im


class Atlas:
    """One bitmap provider: equal cells whose tops sit at one GUI y. Providers with the same ``tex`` share a file."""

    def __init__(self, name, cw, ch, top, tex=None, cols=16):
        self.name, self.cw, self.ch, self.top = name, cw, ch, top
        self.tex = tex or name
        self.cols = cols
        self.cells = []

    def add(self, key, im, dx):
        assert im.size == (self.cw, self.ch), (key, im.size, (self.cw, self.ch))
        self.cells.append((key, pin(im), dx))


class Icon:
    """A provider pointing at a vanilla item texture (no pin: the advance comes from the texture)."""

    def __init__(self, key, item, top, size, dx, advance):
        self.key, self.item, self.top, self.size, self.dx, self.advance = key, item, top, size, dx, advance


# ------------------------------------------------------------------------------------------------ the sheet
def sheet():
    """Frame, leather cover and one tall parchment leaf over the whole window (the plate is its own glyph)."""
    th = gc.Theme('skills', 'SKILLS', LILAC, 'star')
    cv = gc.Canvas()
    x0, y0, x1, y1 = -14, -2, 189, 225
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
    px0, py0, px1, py1 = PAPER_BOX
    for y in range(py0 - 2, py1 + 3):
        for x in range(px0 - 2, px1 + 3):
            cv.put(x, y, gc._paper(LEATHER, x, y, 6))
    cv.hline(px0 - 2, px1 + 2, py0 - 2, LEATHER_HI)
    cv.hline(px0 - 2, px1 + 2, py1 + 2, LEATHER_LO)
    cv.vline(px0 - 2, py0 - 2, py1 + 2, LEATHER_HI)
    cv.vline(px1 + 2, py0 - 2, py1 + 2, LEATHER_LO)
    edge_c = mix(PAGE_DARK, INK_SOFT, 0.25)
    cv.vline(px0 - 1, py0, py1 + 1, edge_c)
    cv.vline(px1 + 1, py0, py1 + 1, edge_c)
    cv.hline(px0 - 1, px1 + 1, py1 + 1, edge_c)
    for y in range(py0, py1 + 1):
        for x in range(px0, px1 + 1):
            edge = min(x - px0, px1 - x, y - py0, py1 - y)
            t = 0.0 if edge >= 8 else (8 - edge) / 8.0 * 0.42
            cv.put(x, y, gc._paper(mix(PAGE, PAGE_DARK, min(1.0, t)), x, y))
    # the Journal's ink corner brackets
    for (cx, cy, dx, dy) in ((px0 + 3, py0 + 3, 1, 1), (px1 - 3, py0 + 3, -1, 1),
                             (px0 + 3, py1 - 3, 1, -1), (px1 - 3, py1 - 3, -1, -1)):
        for k in range(4):
            cv.put(cx + dx * k, cy, INK_SOFT)
            cv.put(cx, cy + dy * k, INK_SOFT)
    gc.draw_diamond(cv, 87, py0 - 1, 1, GOLD, GOLD_DEEP)
    return pin(cv.im)


# (the client refuses a font whose glyph has more ascent than height: a cell that starts 9 px over the title's
# line must be at least 22 px tall)
PLATE_X0, PLATE_W, PLATE_TOP, PLATE_H = -4, 184, -9, 24


def plate_cell(label):
    """The title plate with its ribbons and wings, cut out of the frame so one page's plate can give way to another's."""
    cv = gc.Canvas()
    gc.draw_plate(cv, gc.Theme('skills', label, LILAC, 'star'))
    box = (PLATE_X0 + gc.OX, PLATE_TOP + gc.OY, PLATE_X0 + gc.OX + PLATE_W, PLATE_TOP + gc.OY + PLATE_H)
    used = cv.im.getbbox()
    assert box[0] <= used[0] and box[1] <= used[1] and used[2] <= box[2] and used[3] <= box[3], (label, used, box)
    return cv.im.crop(box)


# ------------------------------------------------------------------------------------------------ seals
def circle(radius):
    """How deep a point (dx, dy from the middle) lies inside a circle, px."""
    return lambda dx, dy: radius - math.hypot(dx, dy)


def hexagon(half, v):
    """The same for a six-sided seal: ``half`` wide to either side, upright sides ``v`` up and down from the middle,
    the slopes two across for one down (clean pixel stairs)."""
    c = v + half / 2.0
    k = math.sqrt(1.25)
    return lambda dx, dy: min(half - abs(dx), (c - abs(dy) - abs(dx) / 2.0) / k)


def shape_of(shape, grow=0.0):
    if shape.startswith('circle'):
        return circle(NODE_R + grow)
    return hexagon(NODE_R + grow, HEX_V + grow * 0.6)


def ink_edge(x, y, tone=INK_SOFT):
    """The Journal's rough ink line (gen_gui_chrome.draw_seal)."""
    return tone if (x + y) % 7 else mix(tone, INK, 0.6)


def third(dx, dy):
    """(which third of the ring, how near its start or end in turns): thirds run clockwise from the top."""
    turn = (math.atan2(dx, -dy) / (2.0 * math.pi)) % 1.0
    k = min(2, int(turn * 3.0))
    inside = turn * 3.0 - k
    return k, min(inside, 1.0 - inside) / 3.0


GROOVE = mix(PAGE, PAGE_DARK, 0.80)          # a third of the ring no rank has filled yet


def seal_cell(size, depth, look, band=2, medal=False):
    """A node's seal in a ``size`` square cell, its middle the cell's.

    From the rim inwards: one pixel of ink, the ring (``band`` px, cut in three by a pixel of ink; a rank fills a third
    with gold), the pressed middle. A seal with all its ranks is the Journal's picked seal: gold all round, a gold
    wash inside. ``medal``: a fine ring inside the middle (the emblem)."""
    im = blank(size, size)
    px = im.load()
    mid = size / 2.0
    rank = int(look[-1]) if look.startswith('rank') else 0
    maxed = rank >= RANKS
    locked, dormant = look == 'locked', look == 'dormant'
    edge = PENCIL if locked else mix(INK_SOFT, PAGE_DARK, 0.45) if dormant else \
        mix(GOLD_DEEP, INK, 0.45) if maxed else mix(INK_SOFT, INK, 0.35) if rank > 0 else INK_SOFT
    for y in range(size):
        for x in range(size):
            dx, dy = x + 0.5 - mid, y + 0.5 - mid
            d = depth(dx, dy)
            if d < 0:
                continue
            if d < 1.0:
                c = edge if locked or dormant else ink_edge(x, y, edge)
            elif d < 1.0 + band:
                k, near = third(dx, dy)
                gap = near * 2.0 * math.pi * math.hypot(dx, dy) < 0.75
                if locked:
                    c = mix(PAGE, PAGE_DARK, 0.55)
                elif gap and not maxed:
                    c = edge
                elif dormant:
                    c = mix(GROOVE, PAGE_DARK, 0.5)
                elif k < rank:
                    c = GOLD_DEEP if d < 2.0 else GOLD
                else:
                    c = GROOVE if d < 2.0 else mix(GROOVE, PAGE, 0.5)
            else:
                fall = max(0.0, dy / (mid + 4.0))
                if locked:
                    c = mix(PAGE, PAGE_DARK, 0.40)
                elif dormant:
                    c = mix(mix(PAGE, PAGE_DARK, 0.52), PAGE_DARK, fall)
                elif maxed:
                    c = mix(WASH, PAGE, max(0.0, dy / (mid + 2.0)))
                else:
                    c = mix(SEAL_IN, PAGE_DARK, fall)
                if d < 1.0 + band + 1.0 and not locked:
                    c = mix(c, INK_SOFT, 0.30 if not dormant else 0.15)       # the ring's shadow on the middle
                if medal and 5.0 <= d < 6.0:
                    c = PENCIL if locked else mix(c, GOLD_DEEP if rank > 0 else INK_SOFT, 0.55)
            px[x, y] = rgba(c)
    return im


def halo_cell(size, depth):
    """The amber light round what can be learned now: it hugs the seal's rim and fades out over three pixels."""
    im = blank(size, size)
    px = im.load()
    mid = size / 2.0
    for y in range(size):
        for x in range(size):
            d = -depth(x + 0.5 - mid, y + 0.5 - mid)
            if 0.0 < d <= 1.0:
                px[x, y] = rgba(AMBER_LIT, 245)
            elif 1.0 < d <= 2.0:
                px[x, y] = rgba(AMBER_LIT, 130)
            elif 2.0 < d <= 3.0:
                px[x, y] = rgba(AMBER_LIT, 55)
    return im


def haze_cell(size, depth, alpha=150):
    """Parchment over a locked node's item: it reads as pencil, not ink."""
    im = blank(size, size)
    px = im.load()
    mid = size / 2.0
    for y in range(size):
        for x in range(size):
            if depth(x + 0.5 - mid, y + 0.5 - mid) >= 1.0:
                px[x, y] = rgba(mix(PAGE, PAGE_DARK, 0.40), alpha)
    return im


CALL_CORE, CALL_RING, CALL_GLOW = (0xFF, 0xF0, 0xFF), (0xEE, 0x74, 0xFF), (0xCC, 0x54, 0xFF)


def call_cell(size, depth, out):
    """What a lesson wants clicked: the Journal's call (gen_journal_art.call_ring: white-hot ring, violet glow),
    laid round the seal ``out`` px off its rim."""
    im = blank(size, size)
    px = im.load()
    mid = size / 2.0
    for y in range(size):
        for x in range(size):
            d = -depth(x + 0.5 - mid, y + 0.5 - mid) - out
            if 0.0 <= d < 1.0:
                px[x, y] = rgba(CALL_CORE)
            elif 1.0 <= d < 2.0:
                px[x, y] = rgba(CALL_RING)
            elif 2.0 <= d < 5.0:
                px[x, y] = rgba(CALL_GLOW, 200 * ((5.0 - d) / 3.0) ** 1.4)
    return im


NODE_CELL = 32                     # a node's cell: its middle at (16, 16); tree_anim scales about it
EMBLEM_CELL = 40
RACK_W, RACK_CELL = 20, 20         # the list's rack: 2 px round every item
CALL_CELL = 32


def rounded(w, h, r):
    """How deep a pixel middle (x, y from the box's top left) lies inside a w x h box with corners of radius r."""
    def depth(x, y):
        ax, ay = min(x, w - x), min(y, h - y)
        if ax < r and ay < r:
            return r - math.hypot(r - ax, r - ay)
        return min(ax, ay)
    return depth


def rack_cells(count, closed):
    """The rack a section's items hang in: one tall rounded tablet in the seals' make (ink rim, ring, pressed middle),
    cut into one piece per list row so a closed skill's piece can be pencil. Returns the pieces, top to bottom; a
    piece's cell starts 2 px over its row's slot."""
    height = 18 * count + 2
    depth = rounded(RACK_W, height, 5.0)
    pieces = []
    for i in range(count):
        im = blank(RACK_CELL, RACK_CELL)
        px = im.load()
        first = 0 if i == 0 else 1
        last = 19 if i == count - 1 else 18
        for cy in range(first, last + 1):
            y = i * 18 + cy
            for x in range(RACK_W):
                d = depth(x + 0.5, y + 0.5)
                if d < 0:
                    continue
                if d < 1.0:
                    c = PENCIL if closed else ink_edge(x, y)
                elif d < 2.0:
                    c = mix(PAGE, PAGE_DARK, 0.55) if closed else GROOVE
                else:
                    c = mix(PAGE, PAGE_DARK, 0.40) if closed else mix(SEAL_IN, PAGE_DARK, 0.25 * y / height)
                    if d < 3.0 and not closed:
                        c = mix(c, INK_SOFT, 0.22)
                px[x, cy] = rgba(c)
        pieces.append(im)
    return pieces


def rack_haze(count):
    """Parchment over a closed skill's item, inside its piece of the rack."""
    depth = rounded(RACK_W, 18 * count + 2, 5.0)
    pieces = []
    for i in range(count):
        im = blank(RACK_CELL, RACK_CELL)
        px = im.load()
        for cy in range(1, 19):
            for x in range(RACK_W):
                if depth(x + 0.5, i * 18 + cy + 0.5) >= 2.0:
                    px[x, cy] = rgba(mix(PAGE, PAGE_DARK, 0.40), 140)
        pieces.append(im)
    return pieces


# ------------------------------------------------------------------------------------------------ lines
LINK_W = 36
STYLES = ['lit', 'open', 'locked']
DOT = {'open': mix(INK_SOFT, PAGE_DARK, 0.35), 'locked': PENCIL}


def line_cell(w, style):
    """A lane's line: lit = 2 px gold, open = dotted ink, locked = dotted pencil (cell rows: y - 1, y)."""
    im = blank(w, 2)
    px = im.load()
    for x in range(w):
        if style == 'lit':
            px[x, 0] = rgba(GOLD_DEEP)
            px[x, 1] = rgba(GOLD_DEEP)
        elif (x // 2) % 2 == 0:
            px[x, 1] = rgba(DOT[style])
    return im


def trunk_cell(lit):
    """The stem out of the emblem and the trunk down the lanes (2 px wide, its right column at TRUNK_X)."""
    ys = lane_ys()
    ex, ey = emblem_xy()
    top, bottom = ys[0] - 1, ys[-1]
    assert (top + bottom + 1) == 2 * ey, 'the emblem is not in the middle of the trunk'
    x0 = ex + EMBLEM_R
    im = blank(TRUNK_X - x0 + 1, bottom - top + 1)
    px = im.load()

    def put(x, y, c):
        px[x - x0, y - top] = rgba(c)

    for y in range(top, bottom + 1):
        if lit:
            put(TRUNK_X - 1, y, GOLD_DEEP)
            put(TRUNK_X, y, GOLD_DEEP)
        elif (y // 2) % 2 == 0:
            put(TRUNK_X, y, DOT['open'])
    for x in range(x0, TRUNK_X + 1):
        if lit:
            put(x, ey - 1, GOLD_DEEP)
            put(x, ey, GOLD_DEEP)
        elif (x // 2) % 2 == 0:
            put(x, ey, DOT['open'])
    return im, x0, top


# ------------------------------------------------------------------------------------------------ buttons
BUTTON_W = 20


def button_cell(kind):
    """Back and reset: the plate's dark stone as a round stud with a gold rim, the sign in cream."""
    im = blank(BUTTON_W, BUTTON_W)
    px = im.load()
    off = kind == 'reset_off'
    armed = kind == 'reset_armed'
    depth = circle(9.0)
    for y in range(BUTTON_W):
        for x in range(BUTTON_W):
            dx, dy = x + 0.5 - 10.0, y + 0.5 - 10.0
            d = depth(dx, dy)
            if d < 0:
                continue
            if d < 1.0:
                c = PENCIL if off else AMBER_LIT if armed else GOLD_DEEP
            elif off:
                c = mix(PAGE, PAGE_DARK, 0.40)
            else:
                c = mix(PLATE, (0, 0, 0), max(0.0, dy / 30.0))
                if d < 2.0:
                    c = mix(c, (0, 0, 0), 0.35)
            px[x, y] = rgba(c)
    sign = PENCIL if off else GOLD if armed else CREAM
    if kind == 'back':
        art = ["...#....",
               "..#.....",
               ".#......",
               "########",
               ".#......",
               "..#.....",
               "...#...."]
        ox, oy = 6, 7
    else:
        art = ["..####.#",
               ".#....##",
               "#....###",
               "#.......",
               "#......#",
               ".#....#.",
               "..####.."]
        ox, oy = 6, 7
    for j, row in enumerate(art):
        for i, ch in enumerate(row):
            if ch == '#':
                px[ox + i, oy + j] = rgba(sign)
    return im


# ------------------------------------------------------------------------------------------------ the list
def track_cell(open_):
    """The rule under a list row: the Journal's ruled line (dotted for a closed skill)."""
    w = RIGHT_X - NAME_X + 1
    im = blank(w, 2)
    px = im.load()
    for x in range(w):
        if open_ or (NAME_X + x) % 2 == 0:
            px[x, 1] = rgba(RULE if open_ else PAGE_DARK)
    return im


FILLS = [64, 32, 16, 8, 4, 2, 1]


def fill_cell(w):
    """A piece of a row's XP: gold lying on the rule."""
    im = blank(w, 2)
    px = im.load()
    for x in range(w):
        px[x, 0] = rgba(GOLD_DEEP)
        px[x, 1] = rgba(mix(GOLD_DEEP, INK, 0.25))
    return im


# ------------------------------------------------------------------------------------------------ inputs
NODE_RE = re.compile(r'^\s+([A-Z_]+)\(Category\.([A-Z]+),\s*(-?\d+),\s*(\d+),\s*Shape\.([A-Z]+),\s*"[^"]*",\s*'
                     r'Material\.([A-Z_]+)', re.M)


def read_nodes():
    """(id, skill, lane, tier, shape, item) per TreeNode constant, in ordinal order."""
    with open(TREE_NODE, encoding='utf-8') as f:
        src = f.read()
    nodes = [(m.group(1).lower(), m.group(2), int(m.group(3)), int(m.group(4)), m.group(5), m.group(6).lower())
             for m in NODE_RE.finditer(src)]
    assert len(nodes) == 6 * 17, len(nodes)
    return nodes


class Textures:
    """1.21.1 item textures from a folder of <item>.png or a client jar (only used to measure advances)."""

    def __init__(self, source):
        self.source = source
        self.jar = zipfile.ZipFile(source) if source.endswith('.jar') or source.endswith('.zip') else None

    def item(self, name):
        if self.jar is not None:
            from io import BytesIO
            data = self.jar.read('assets/minecraft/textures/item/%s.png' % name)
            return Image.open(BytesIO(data)).convert('RGBA')
        return Image.open(os.path.join(self.source, name + '.png')).convert('RGBA')

    def advance(self, name, size):
        im = self.item(name)
        assert im.size == (16, 16), (name, im.size)
        box = im.getchannel('A').getbbox()
        width = 0 if box is None else box[2]
        return int(0.5 + width * size / 16.0) + 1


# ------------------------------------------------------------------------------------------------ build
def build(textures):
    nodes = read_nodes()
    atlases, icons = [], []
    ys = lane_ys()
    tier_xs = [centre(c, 0)[0] for c in TIER_COLS]
    ecx, ecy = emblem_xy()

    # the sheet, and one plate per plate text (a German plate that reads like the English one shares its glyph)
    a = Atlas('sheet', 256, 256, -10)
    a.add('sheet', sheet(), -40)
    atlases.append(a)
    aliases, seen = {}, {}
    a = Atlas('plates', PLATE_W, PLATE_H, PLATE_TOP, cols=1)
    for lang in ('en', 'de'):
        for page in ['LIST'] + SKILLS:
            key = 'plate.%s.%s' % (page.lower(), lang)
            label = PLATES[lang][page]
            if label in seen:
                aliases[key] = seen[label]
                continue
            seen[label] = key
            a.add(key, plate_cell(label), PLATE_X0)
    atlases.append(a)

    # back and reset (row 0)
    _, by = centre(*BACK_SLOT)
    a = Atlas('buttons', BUTTON_W, BUTTON_W, by - BUTTON_W // 2)
    for kind in ('back', 'reset', 'reset_off', 'reset_armed'):
        a.add('button.' + kind, button_cell(kind), -BUTTON_W // 2)
    atlases.append(a)

    # node seals, their amber rings and hazes, and the lines, per lane row
    half = NODE_CELL // 2
    for lane, y in enumerate(ys):
        a = Atlas('seals_%d' % lane, NODE_CELL, NODE_CELL, y - half, tex='seals')
        for shape in SHAPES:
            for look in LOOKS:
                a.add('seal.%d.%s.%s' % (lane, shape, look), seal_cell(NODE_CELL, shape_of(shape), look), -half)
        atlases.append(a)
        a = Atlas('extras_%d' % lane, NODE_CELL, NODE_CELL, y - half, tex='extras')
        for shape in SHAPES:
            a.add('halo.%d.%s' % (lane, shape), halo_cell(NODE_CELL, shape_of(shape)), -half)
        for shape in ('circle', 'hex'):
            a.add('haze.%d.%s' % (lane, shape), haze_cell(NODE_CELL, shape_of(shape)), -half)
        for shape in SHAPES:
            a.add('call.%d.%s' % (lane, shape), call_cell(NODE_CELL, shape_of(shape), 1.0), -half)
        atlases.append(a)
        a = Atlas('links_%d' % lane, LINK_W, 2, y - 1, tex='links')
        for style in STYLES:
            a.add('link.%d.%s' % (lane, style), line_cell(LINK_W, style), -LINK_W)
        atlases.append(a)
        stub_w = tier_xs[0] - TRUNK_X - 1
        a = Atlas('stubs_%d' % lane, stub_w, 2, y - 1, tex='stubs')
        for style in STYLES:
            a.add('stub.%d.%s' % (lane, style), line_cell(stub_w, style), -stub_w)
        atlases.append(a)

    # trunk
    lit_im, tx0, ttop = trunk_cell(True)
    dim_im, _, _ = trunk_cell(False)
    a = Atlas('trunk', lit_im.width, lit_im.height, ttop)
    a.add('trunk.lit', lit_im, tx0)
    a.add('trunk.open', dim_im, tx0)
    atlases.append(a)

    # emblem
    ehalf = EMBLEM_CELL // 2
    a = Atlas('emblem', EMBLEM_CELL, EMBLEM_CELL, ecy - ehalf)
    for look in LOOKS:
        a.add('emblem.' + look, seal_cell(EMBLEM_CELL, circle(EMBLEM_R), look, medal=True), -ehalf)
    a.add('halo.emblem', halo_cell(EMBLEM_CELL, circle(EMBLEM_R)), -ehalf)
    a.add('haze.emblem', haze_cell(EMBLEM_CELL, circle(EMBLEM_R)), -ehalf)
    a.add('call.emblem', call_cell(EMBLEM_CELL, circle(EMBLEM_R), 1.0), -ehalf)
    atlases.append(a)

    # node icons: the vanilla item, whole, in the middle of its seal
    for nid, skill, lane, tier, shape, item in nodes:
        y = ecy if lane < 0 else ys[lane]
        icons.append(Icon('icon.' + nid, item, y - 8, 16, -8, textures.advance(item, 16)))

    # the list page
    emblem_items = {skill: item for nid, skill, lane, tier, shape, item in nodes if lane < 0}
    racks = {}
    for first, count in SECTIONS:
        pieces = zip(rack_cells(count, False), rack_cells(count, True), rack_haze(count))
        for k, piece in enumerate(pieces):
            racks[first + k] = piece
    for i, r in enumerate(LIST_ROWS):
        top = slot_y(r)
        open_im, closed_im, haze_im = racks[i]
        a = Atlas('list_seal_%d' % i, RACK_CELL, RACK_CELL, top - 2, cols=3)
        a.add('list_seal.%d.open' % i, open_im, -RACK_W // 2)
        a.add('list_seal.%d.closed' % i, closed_im, -RACK_W // 2)
        a.add('list_haze.%d' % i, haze_im, -RACK_W // 2)
        atlases.append(a)
        a = Atlas('list_call_%d' % i, CALL_CELL, CALL_CELL, top + 8 - CALL_CELL // 2, tex='list_call')
        a.add('list_call.%d' % i, call_cell(CALL_CELL, circle(9.0), 0.0), -CALL_CELL // 2)
        atlases.append(a)
        item = emblem_items[SKILLS[i]]
        icons.append(Icon('list_icon.%d' % i, item, top, 16, -8, textures.advance(item, 16)))
        y = top + RULE_DROP - 1
        a = Atlas('track_%d' % i, RIGHT_X - NAME_X + 1, 2, y, tex='track')
        a.add('track.%d.open' % i, track_cell(True), 0)
        a.add('track.%d.closed' % i, track_cell(False), 0)
        atlases.append(a)
        for w in FILLS:
            a = Atlas('fill_%d_%d' % (i, w), w, 2, y, tex='fill_%d' % w)
            a.add('fill.%d.%d' % (i, w), fill_cell(w), 0)
            atlases.append(a)
    return nodes, atlases, icons, aliases


def text_fonts():
    """name -> GUI y of the capitals' top; one font aetherion:skt_<y> per y."""
    rows = {'header': HEADER_TOP, 'footer': FOOTER_TOP, 'ruler': RULER_TOP}
    for i, r in enumerate(LIST_ROWS):
        rows['list_row.%d' % i] = slot_y(r) + ROW_TEXT_DROP
    for i, r in enumerate(SECTION_ROWS):
        rows['section.%d' % i] = slot_y(r) + SECTION_DROP
    for lane, y in enumerate(lane_ys()):
        rows['lane.%d' % lane] = y - LANE_LABEL_ABOVE
    return rows


def write(textures):
    nodes, atlases, icons, aliases = build(textures)
    os.makedirs(TEX_DIR, exist_ok=True)
    for name in os.listdir(TEX_DIR):
        if name.endswith('.png'):
            os.remove(os.path.join(TEX_DIR, name))
    with open(CAPTION_FONT, encoding='utf-8') as f:
        caption = json.load(f)['providers']
    with open(os.path.join(PACK, 'assets', 'minecraft', 'font', 'default.json'), encoding='utf-8') as f:
        moves = {}
        for p in json.load(f)['providers']:
            if p.get('type') == 'space':
                moves.update({k: v for k, v in p['advances'].items() if 0xE980 <= ord(k) <= 0xE998})
    assert len(moves) == 18, moves
    space = {'type': 'space', 'advances': dict(moves)}

    providers = [space]
    glyphs = {}
    written = {}
    cp = FIRST_CP
    for a in atlases:
        cols = min(a.cols, len(a.cells))
        rows = (len(a.cells) + cols - 1) // cols
        im = blank(cols * a.cw, rows * a.ch)
        chars = []
        for j in range(rows):
            line = ''
            for i in range(cols):
                n = j * cols + i
                if n >= len(a.cells):
                    line += '\u0000'
                    continue
                key, cell, dx = a.cells[n]
                im.alpha_composite(cell, (i * a.cw, j * a.ch))
                line += chr(cp)
                glyphs[key] = {'cp': cp, 'dx': dx, 'adv': a.cw + 1}
                cp += 1
                assert cp < 0xE980, 'art glyphs ran into the move spaces'
            chars.append(line)
        data = im.tobytes()
        if a.tex in written:
            assert written[a.tex] == (im.size, data), 'providers sharing %s.png differ' % a.tex
        else:
            written[a.tex] = (im.size, data)
            im.save(os.path.join(TEX_DIR, a.tex + '.png'), optimize=True)
        assert ascent_for(a.top) <= a.ch, 'the client refuses %s: ascent %d over height %d' % (
            a.name, ascent_for(a.top), a.ch)
        providers.append({'type': 'bitmap', 'file': TEX_REF + a.tex + '.png', 'ascent': ascent_for(a.top),
                          'height': a.ch, 'chars': chars})
    for icon in icons:
        assert ascent_for(icon.top) <= icon.size, icon.key
        providers.append({'type': 'bitmap', 'file': 'minecraft:item/%s.png' % icon.item,
                          'ascent': ascent_for(icon.top), 'height': icon.size, 'chars': [chr(cp)]})
        glyphs[icon.key] = {'cp': cp, 'dx': icon.dx, 'adv': icon.advance}
        cp += 1
    for alias, key in aliases.items():
        glyphs[alias] = glyphs[key]
    with open(os.path.join(FONT_DIR, 'skilltree.json'), 'w', encoding='utf-8') as f:
        json.dump({'providers': providers}, f, ensure_ascii=True, indent=1)

    # text fonts: the vanilla pages (as mgr_caption_1 has them at y 37) moved to each row
    tops = text_fonts()
    for name in os.listdir(FONT_DIR):
        if re.fullmatch(r'skt_\d+\.json', name):
            os.remove(os.path.join(FONT_DIR, name))
    text = {}
    for key, top in sorted(tops.items()):
        font = 'skt_%d' % top
        text[key] = {'font': 'aetherion:' + font, 'top': top}
        out = []
        for p in caption:
            q = dict(p)
            if q.get('type') == 'space':
                q['advances'] = dict(q['advances'], **moves)
            elif 'ascent' in q:
                q['ascent'] = p['ascent'] - (top - CAPTION_TOP)
            out.append(q)
        with open(os.path.join(FONT_DIR, font + '.json'), 'w', encoding='utf-8') as f:
            json.dump({'providers': out}, f, ensure_ascii=True, separators=(',', ':'))

    import tree_anim
    art = {
        'about': 'Written by AetherionItems/tools/gen_skill_tree_art.py: change the look there, not here.',
        'font': FONT_KEY,
        'layout': {
            'list_rows': LIST_ROWS, 'list_col': LIST_COL, 'section_rows': SECTION_ROWS,
            'name_x': NAME_X, 'right_x': RIGHT_X, 'section_x': SECTION_X, 'footer_x': 88,
            'bar_x0': NAME_X, 'bar_x1': RIGHT_X, 'fills': FILLS,
            'lane_rows': LANE_ROWS, 'tier_cols': TIER_COLS,
            'emblem_slot': EMBLEM_SLOT[1] * 9 + EMBLEM_SLOT[0], 'back_slot': BACK_SLOT[1] * 9 + BACK_SLOT[0],
            'reset_slot': RESET_SLOT[1] * 9 + RESET_SLOT[0],
            'header_left_x': HEADER_LEFT_X, 'header_right_x': HEADER_RIGHT_X, 'lane_label_x': LANE_LABEL_X,
        },
        'colours': {k: hexc(page_colour(v)) for k, v in TEXT_COLOURS.items()},
        'anim': tree_anim.art_json(),
        'text': text,
        'glyphs': glyphs,
    }
    with open(ART_JSON, 'w', encoding='utf-8') as f:
        json.dump(art, f, indent=1, sort_keys=True)
        f.write('\n')
    return len(glyphs), len(providers)


def default_textures():
    import glob
    candidates = ['/tmp/mcassets/items',
                  os.path.expandvars(r'%APPDATA%\.minecraft\versions\1.21.1\1.21.1.jar')]
    # the Modrinth App keeps the client jar of a 1.21.1 profile under meta/versions/1.21.1-<loader>/
    candidates += sorted(glob.glob(os.path.expandvars(r'%APPDATA%\ModrinthApp\meta\versions\1.21.1*\1.21.1*.jar')))
    for candidate in candidates:
        if os.path.exists(candidate):
            return candidate
    raise SystemExit('give the 1.21.1 item textures: a folder of <item>.png or the 1.21.1 client jar')


if __name__ == '__main__':
    n, p = write(Textures(sys.argv[1] if len(sys.argv) > 1 else default_textures()))
    print('skilltree: %d glyphs in %d providers' % (n, p))
