#!/usr/bin/env python3
"""The skill pages' art: Journal > Skills (the six skills down the left) and one tree per skill.

    python gen_skill_tree_art.py [1.21.1 item textures: a folder of <item>.png or the 1.21.1 client jar]

Writes into AetherionItems:
    resourcepack/assets/aetherion/font/skilltree.json             every art glyph, plus the pack's move spaces
    resourcepack/assets/aetherion/textures/font/skilltree/*.png   sheets, node frames, lines, seals, medallions
    resourcepack/assets/aetherion/font/skt_<y>.json               vanilla text moved so its capitals start at GUI y
    src/main/resources/skilltree-art.json                         what de.aetherion.items.skill.tree.SkillArt reads

The split: Java (SkillArt, SkillPages) knows the slots, the anchors (slot middles, list rows) and each node's state;
everything about how a thing looks lives here and reaches Java through skilltree-art.json: code points, advances,
where a glyph sits against its anchor, the text rows and their x, the colours. A new look is a run of this script.
Slots stay where "layout" says (a node must sit on a slot so its tooltip answers the mouse).

The page fills the whole window: the 6-row chest plus the player's inventory area, whose slots
de.aetherion.core.api.InventoryVeil fills with blank tooltip items while a skill page is open. Title glyph tops sit at
GUI y = 13 - ascent (title at (8, 6)); a bitmap glyph advances by its last non-empty column + 1, so every cell carries
an alpha-1 pin in its top-right corner and advances cell width + 1. Node icons point at the vanilla item textures
(nothing is copied into the pack); their advances come from the 1.21.1 textures given on the command line.
Vanilla draws the "Inventory" label after the title; the text shader keeps it behind the page (see TEXT_COLOURS).
"""
import json
import os
import re
import sys
import zipfile

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import gen_gui_chrome as gc  # noqa: E402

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
INK = (0x3B, 0x2A, 0x1A)
INK_SOFT = (0x7A, 0x5C, 0x38)
FADED = (0x9C, 0x8B, 0x6E)
PENCIL = (0xB4, 0xA4, 0x84)
AMBER = (0xC2, 0x6A, 0x10)
BRASS = (0xC8, 0x8E, 0x2A)
BRASS_HI = (0xF0, 0xC8, 0x5A)
BRASS_DIM = (0x8A, 0x63, 0x24)
PAPER = (0xE3, 0xD1, 0xA4)
PAPER_DARK = (0xCD, 0xB7, 0x87)
PLATE = (0x2B, 0x25, 0x33)
CREAM = (0xF2, 0xE6, 0xC8)
LIGHT = (0xEF, 0xE2, 0xBC)
LIT = (0xF7, 0xE3, 0xA3)
EDGE = (0x1A, 0x16, 0x20)
LEATHER = (0x4A, 0x2C, 0x1C)
LEATHER_HI = (0x6B, 0x41, 0x29)
LEATHER_LO = (0x2A, 0x17, 0x0E)
LILAC = '#9d86cf'

# The colours SkillArt draws with, by role: 'art' tints every art glyph (white = the bitmap's own colours), the rest
# are text. EVERY glyph of a page has one of these colours, nudged by page_colour() to a value no other text uses:
# the text shader lifts glyphs of exactly these colours one unit towards the viewer (tools/gen_carrier.py, block
# aetherion-pages), so vanilla's "Inventory" label, drawn after the title at the old depth, stays hidden behind the
# page's opaque art. A glyph in any other colour is hidden behind the sheet too, so a new colour goes in here, and
# gen_carrier.py runs after this script whenever the colours change (SkillArtTest checks both).
TEXT_COLOURS = {
    'art': (0xFF, 0xFF, 0xFF),
    'ink': INK, 'ink_soft': INK_SOFT, 'faded': FADED, 'pencil': PENCIL, 'amber': AMBER,
    'icon_dormant': (0xE4, 0xD9, 0xC2),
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

# The list page: one skill per row, its medallion zig-zagging between columns 0 and 1, a section break between the
# gathering skills and the fighting ones (rows 5 and 6: the gap between the chest and the inventory area).
LIST_ROWS = [2, 3, 4, 5, 6, 7]
LIST_COLS = [0, 1, 0, 1, 0, 1]
LIST_BREAK = 3                     # no chain link between list entry 3 (Fishing) and 4 (Combat)
LIST_R = 11
NAME_X = 52
RIGHT_X = 172
SECTION_X = 8
SECTION_TOPS = [43, 128]           # "Gathering" over row 2, "Fighting" in the chest/inventory gap
SECTION_RULE_X0 = 62
FOOTER_TOP = 205

# The tree page: the emblem (tier I) on the left, four lanes of four nodes growing right.
LANE_ROWS = [2, 4, 6, 8]
TIER_COLS = [2, 4, 6, 8]
EMBLEM_SLOT = (0, 5)               # (column, row)
EMBLEM_R = 15
TRUNK_X = 34                       # the trunk is 2 px wide: x 33..34
BACK_SLOT = (0, 0)
RESET_SLOT = (8, 0)
HEADER_TOP = 22
HEADER_LEFT_X = 30
HEADER_RIGHT_X = 148
LANE_LABEL_X = 40
LANE_LABEL_ABOVE = 19              # a lane's name: its top this far over the lane's middle
RULER_TOP = 205

RANKS = 3
SHAPES = ['circle', 'diamond', 'circle_end', 'diamond_end']
LOOKS = ['locked', 'dormant', 'ready_0', 'ready_1', 'ready_2', 'owned_1', 'owned_2', 'maxed']


def node_r(shape):
    return 10 if shape.startswith('circle') else 12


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


def disc(d, cx, cy, r, fill=None, outline=None):
    d.ellipse([cx - r, cy - r, cx + r - 1, cy + r - 1], fill=fill, outline=outline)


def diamond(d, cx, cy, r, fill=None, outline=None):
    d.polygon([(cx, cy - r), (cx + r - 1, cy), (cx, cy + r - 1), (cx - r, cy)], fill=fill, outline=outline)


def shape_fn(shape):
    return disc if shape.startswith('circle') else diamond


class Atlas:
    """One bitmap provider: equal cells whose tops sit at one GUI y."""

    def __init__(self, name, cw, ch, top, height=None):
        self.name, self.cw, self.ch, self.top = name, cw, ch, top
        self.height = height or ch
        self.cells = []

    def add(self, key, im, dx):
        assert im.size == (self.cw, self.ch), (key, im.size, (self.cw, self.ch))
        self.cells.append((key, pin(im), dx))


class Icon:
    """A provider pointing at a vanilla item texture (no pin: the advance comes from the texture)."""

    def __init__(self, key, item, top, size, dx, advance):
        self.key, self.item, self.top, self.size, self.dx, self.advance = key, item, top, size, dx, advance


# ------------------------------------------------------------------------------------------------ the sheets
def sheet(plate):
    """Frame, leather cover and one tall parchment leaf over the whole window, the plate on top."""
    th = gc.Theme('skills', plate, LILAC, 'star')
    cv = gc.Canvas()
    x0, y0, x1, y1 = -14, -2, 189, 225
    cv.rect(x0, y0, x1, y1, th.t(gc.OUT))
    rim_hi = gc.mix(th.t(gc.RIM_HI), th.acc, 0.45)
    rim_mid = gc.mix(th.t(gc.RIM_MID), th.acc, 0.22)
    cv.rect(x0 + 1, y0 + 1, x1 - 1, y1 - 1, rim_mid)
    cv.hline(x0 + 1, x1 - 1, y0 + 1, rim_hi)
    cv.vline(x0 + 1, y0 + 1, y1 - 1, rim_hi)
    cv.hline(x0 + 1, x1 - 1, y1 - 1, th.t(gc.RIM_LO))
    cv.vline(x1 - 1, y0 + 1, y1 - 1, th.t(gc.RIM_LO))
    cv.rect(x0 + 2, y0 + 2, x1 - 2, y1 - 2, th.t(gc.BEV_LO))
    body = th.t(gc.BODY)
    cv.rect(x0 + 3, y0 + 3, x1 - 3, y1 - 3, body)
    for k, t in ((0, 0.24), (1, 0.12), (2, 0.05)):
        cv.hline(x0 + 3, x1 - 3, y0 + 3 + k, gc.mix(body, th.t(gc.BEV_HI), t))
    for y in range(2, 14):
        t = (y - 2) / 11.0
        cv.hline(x0 + 4, x1 - 4, y, gc.mix(gc.mix(body, th.acc, 0.16), body, t))
    for (cx, cy, dx, dy) in ((x0, y0, 1, 1), (x1, y0, -1, 1), (x0, y1, 1, -1), (x1, y1, -1, -1)):
        cv.put(cx, cy, (0, 0, 0), 0)
        cv.put(cx + dx, cy, (0, 0, 0), 0)
        cv.put(cx, cy + dy, (0, 0, 0), 0)
        cv.put(cx + dx, cy + dy, th.t(gc.OUT))
    rx0, ry0, rx1, ry1 = x0 + 2, y0 + 3, x1 - 2, y1 - 2
    ring = gc.mix(th.acc_faint, th.acc_dim, 0.5)
    cv.hline(rx0, rx1, ry0, ring)
    cv.hline(rx0, rx1, ry1, ring)
    cv.vline(rx0, ry0, ry1, ring)
    cv.vline(rx1, ry0, ry1, ring)
    gc.draw_corner(cv, th, rx0, ry0, 1, 1)
    gc.draw_corner(cv, th, rx1, ry0, -1, 1)
    gc.draw_corner(cv, th, rx0, ry1, 1, -1)
    gc.draw_corner(cv, th, rx1, ry1, -1, -1)
    px0, py0, px1, py1 = -7, 16, 182, 216
    for y in range(py0 - 2, py1 + 3):
        for x in range(px0 - 2, px1 + 3):
            cv.put(x, y, gc._paper(LEATHER, x, y, 6))
    cv.hline(px0 - 2, px1 + 2, py0 - 2, LEATHER_HI)
    cv.hline(px0 - 2, px1 + 2, py1 + 2, LEATHER_LO)
    cv.vline(px0 - 2, py0 - 2, py1 + 2, LEATHER_HI)
    cv.vline(px1 + 2, py0 - 2, py1 + 2, LEATHER_LO)
    edge_c = gc.mix(gc.PAGE_DARK, gc.INK_SOFT, 0.25)
    cv.vline(px0 - 1, py0, py1 + 1, edge_c)
    cv.vline(px1 + 1, py0, py1 + 1, edge_c)
    cv.hline(px0 - 1, px1 + 1, py1 + 1, edge_c)
    for y in range(py0, py1 + 1):
        for x in range(px0, px1 + 1):
            edge = min(x - px0, px1 - x, y - py0, py1 - y)
            t = 0.0 if edge >= 8 else (8 - edge) / 8.0 * 0.42
            cv.put(x, y, gc._paper(gc.mix(gc.PAGE, gc.PAGE_DARK, min(1.0, t)), x, y))
    for (cx, cy, dx, dy) in ((px0 + 3, py0 + 3, 1, 1), (px1 - 3, py0 + 3, -1, 1),
                             (px0 + 3, py1 - 3, 1, -1), (px1 - 3, py1 - 3, -1, -1)):
        for k in range(4):
            cv.put(cx + dx * k, cy, gc.INK_SOFT)
            cv.put(cx, cy + dy * k, gc.INK_SOFT)
    gc.draw_diamond(cv, 87, py0 - 1, 1, (0xF4, 0xD2, 0x7A), (0xC7, 0x9A, 0x3A))
    gc.draw_plate(cv, th)
    return cv


def list_sheet(plate):
    cv = sheet(plate)
    # dotted rules after the two section names (the names are text: SkillArt writes them)
    for top in SECTION_TOPS:
        for x in range(SECTION_RULE_X0, RIGHT_X + 5):
            if x % 2 == 0:
                cv.put(x, top + 3, PAPER_DARK)
    return pin(cv.im)


def tree_sheet(plate):
    return pin(sheet(plate).im)


# ------------------------------------------------------------------------------------------------ nodes
NODE_CW, NODE_CH = 32, 40          # node centre at (16, 16) in the cell, the rank pips under it
EMB_CW, EMB_CH = 40, 44            # emblem centre at (20, 20)


def look_colours(look):
    """(fill, rim, edge) of a node frame."""
    if look == 'locked':
        return (0xE6, 0xD8, 0xB2), PENCIL, PENCIL
    if look == 'dormant':
        return (0xE9, 0xDC, 0xB8), BRASS_DIM, (0x5A, 0x4A, 0x3A)
    if look == 'ready_0':
        return LIGHT, AMBER, EDGE
    if look == 'maxed':
        return LIT, BRASS_HI, EDGE
    return LIT, BRASS, EDGE


def look_rank(look):
    if look in ('locked', 'dormant', 'ready_0'):
        return 0
    if look == 'maxed':
        return RANKS
    return int(look[-1])


def draw_pips(d, cx, top, look):
    rank = look_rank(look)
    ready = look.startswith('ready')
    for i in range(RANKS):
        x = cx - 4 + i * 3
        if i < rank:
            col = BRASS
        elif i == rank and ready:
            col = AMBER
        elif look == 'locked':
            col = (0xD9, 0xCA, 0xA2)
        else:
            col = PAPER_DARK
        d.rectangle([x, top, x + 1, top + 1], fill=rgba(col))


def frame_cell(shape, look):
    im = blank(NODE_CW, NODE_CH)
    d = ImageDraw.Draw(im)
    cx, cy = 16, 16
    end = shape.endswith('_end')
    rad = node_r(shape)
    draw = shape_fn(shape)
    fill, rim, edge = look_colours(look)
    if end:
        # a lane's last node: an outer brass frame one step out
        draw(d, cx, cy, rad + 3, fill=rgba(edge))
        draw(d, cx, cy, rad + 2, fill=rgba(rim))
        draw(d, cx, cy, rad + 1, fill=rgba(edge))
    elif look == 'ready_0':
        draw(d, cx, cy, rad + 3, fill=rgba(AMBER, 90))
        draw(d, cx, cy, rad + 2, fill=rgba(AMBER, 170))
    draw(d, cx, cy, rad + 1, fill=rgba(edge))
    draw(d, cx, cy, rad, fill=rgba(rim))
    draw(d, cx, cy, rad - 1, fill=rgba(edge if look != 'locked' else PENCIL))
    draw(d, cx, cy, rad - 2, fill=rgba(fill))
    draw_pips(d, cx, cy + rad + (5 if end else 3), look)
    return im


def haze_cell(shape, w, h, cx, cy, rad, alpha=150):
    im = blank(w, h)
    d = ImageDraw.Draw(im)
    shape_fn(shape)(d, cx, cy, rad - 2, fill=rgba(PAPER, alpha))
    return im


def emblem_cell(look):
    im = blank(EMB_CW, EMB_CH)
    d = ImageDraw.Draw(im)
    cx, cy, r = 20, 20, EMBLEM_R
    fill, rim, edge = look_colours(look)
    if look == 'ready_0':
        disc(d, cx, cy, r + 3, fill=rgba(AMBER, 90))
        disc(d, cx, cy, r + 2, fill=rgba(AMBER, 170))
    disc(d, cx, cy, r + 1, fill=rgba(edge if look != 'locked' else PENCIL))
    disc(d, cx, cy, r, fill=rgba(rim if look not in ('owned_1', 'owned_2', 'ready_1', 'ready_2') else BRASS))
    disc(d, cx, cy, r - 1, fill=rgba(edge if look != 'locked' else PENCIL))
    disc(d, cx, cy, r - 2, fill=rgba(fill if look != 'maxed' else LIGHT))
    disc(d, cx, cy, r - 4, outline=rgba((0xD8, 0xB8, 0x72) if look != 'locked' else PAPER_DARK))
    draw_pips(d, cx, cy + r + 3, look)
    return im


# ------------------------------------------------------------------------------------------------ lines
LINK_W = 36
STUB_X0 = TRUNK_X + 1
STYLES = ['lit', 'open', 'locked']


def line_cell(w, style):
    """A lane's line: lit = 2 px brass, open = dotted faded, locked = dotted pencil (cell rows: y-1, y)."""
    im = blank(w, 2)
    px = im.load()
    for x in range(w):
        if style == 'lit':
            px[x, 0] = rgba(BRASS)
            px[x, 1] = rgba(BRASS)
        elif (x // 2) % 2 == 0:
            px[x, 1] = rgba(FADED if style == 'open' else PENCIL)
    return im


def trunk_cell(lit, lane_ys, emblem_y):
    """The stem out of the emblem (x 31..34) and the trunk down the lanes (x 33..34)."""
    top, bottom = lane_ys[0] - 1, lane_ys[-1]
    x0 = 16 + EMBLEM_R
    im = blank(TRUNK_X - x0 + 1, bottom - top + 1)
    px = im.load()

    def put(x, y, c):
        px[x - x0, y - top] = rgba(c)

    for y in range(top, bottom + 1):
        if lit:
            put(TRUNK_X - 1, y, BRASS)
            put(TRUNK_X, y, BRASS)
        elif (y // 2) % 2 == 0:
            put(TRUNK_X, y, FADED)
    for x in range(x0, TRUNK_X + 1):
        if lit:
            put(x, emblem_y - 1, BRASS)
            put(x, emblem_y, BRASS)
        elif (x // 2) % 2 == 0:
            put(x, emblem_y, FADED)
    return im, x0, top


# ------------------------------------------------------------------------------------------------ seals
SEAL_W = 20


def seal_cell(kind):
    im = blank(SEAL_W, SEAL_W)
    d = ImageDraw.Draw(im)
    cx, cy = 10, 10
    rim = {'back': BRASS, 'reset': BRASS, 'reset_off': FADED, 'reset_armed': AMBER}[kind]
    body = PLATE if kind != 'reset_off' else (0x6E, 0x66, 0x72)
    disc(d, cx, cy, 8, fill=rgba(body), outline=rgba(rim))
    if kind == 'reset_armed':
        disc(d, cx, cy, 9, outline=rgba(AMBER, 170))
    ink = rgba(CREAM if kind != 'reset_off' else (0xC9, 0xC0, 0xB4))
    if kind == 'back':
        d.line([(cx - 4, cy), (cx + 3, cy)], fill=ink)
        d.line([(cx - 4, cy), (cx - 1, cy - 3)], fill=ink)
        d.line([(cx - 4, cy), (cx - 1, cy + 3)], fill=ink)
    else:
        d.arc([cx - 4, cy - 4, cx + 3, cy + 3], 40, 330, fill=ink)
        d.line([(cx + 3, cy - 4), (cx + 3, cy - 1)], fill=ink)
        d.line([(cx + 1, cy - 1), (cx + 3, cy - 1)], fill=ink)
    return im


# ------------------------------------------------------------------------------------------------ the list
MED_W = 2 * (LIST_R + 1)


def medallion_cell(lit):
    im = blank(MED_W, MED_W)
    d = ImageDraw.Draw(im)
    c, r = MED_W // 2, LIST_R
    disc(d, c, c, r + 1, fill=rgba(EDGE))
    disc(d, c, c, r, fill=rgba(BRASS if lit else FADED))
    disc(d, c, c, r - 1, fill=rgba(EDGE))
    disc(d, c, c, r - 2, fill=rgba(LIGHT if lit else (0xD8, 0xCF, 0xBC)))
    return im


def chain_cell(a, b, lit):
    """The brass strand between two list medallions (a, b: their middles), drawn under them."""
    x0, x1 = min(a[0], b[0]), max(a[0], b[0])
    y0, y1 = min(a[1], b[1]), max(a[1], b[1])
    im = blank(x1 - x0 + 1, y1 - y0 + 1)
    d = ImageDraw.Draw(im)
    d.line([(a[0] - x0, a[1] - y0), (b[0] - x0, b[1] - y0)], fill=rgba(BRASS_DIM if lit else FADED))
    return im, x0, y0


def track_cell(open_):
    w = RIGHT_X - NAME_X + 1
    im = blank(w, 1)
    px = im.load()
    for x in range(w):
        if open_ or (NAME_X + x) % 2 == 0:
            px[x, 0] = rgba(PAPER_DARK)
    return im


FILLS = [64, 32, 16, 8, 4, 2, 1]


def fill_cell(w):
    im = blank(w, 1)
    px = im.load()
    for x in range(w):
        px[x, 0] = rgba(BRASS)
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
    atlases, icons, glyphs = [], [], {}
    lane_ys = [centre(0, r)[1] for r in LANE_ROWS]
    tier_xs = [centre(c, 0)[0] for c in TIER_COLS]
    ecx, ecy = centre(*EMBLEM_SLOT)

    # sheets: one per plate text (a German plate that reads like the English one shares its sheet)
    aliases = {}
    seen = {}
    for lang in ('en', 'de'):
        for page in ['LIST'] + SKILLS:
            key = 'sheet.%s.%s' % (page.lower(), lang)
            plate = PLATES[lang][page]
            if (page, plate) in seen:
                aliases[key] = seen[(page, plate)]
                continue
            seen[(page, plate)] = key
            a = Atlas('sheet_%s_%s' % (page.lower(), lang), 256, 256, -10)
            a.add(key, list_sheet(plate) if page == 'LIST' else tree_sheet(plate), -40)
            atlases.append(a)

    # seals (row 0)
    _, seal_cy = centre(*BACK_SLOT)
    a = Atlas('seals', SEAL_W, SEAL_W, seal_cy - SEAL_W // 2)
    for kind in ('back', 'reset', 'reset_off', 'reset_armed'):
        a.add('seal.' + kind, seal_cell(kind), -SEAL_W // 2)
    atlases.append(a)

    # node frames, hazes and lines per lane row
    for lane, y in enumerate(lane_ys):
        a = Atlas('frames_%d' % lane, NODE_CW, NODE_CH, y - 16)
        for shape in SHAPES:
            for look in LOOKS:
                a.add('frame.%d.%s.%s' % (lane, shape, look), frame_cell(shape, look), -16)
        atlases.append(a)
        a = Atlas('haze_%d' % lane, NODE_CW, NODE_CW, y - 16)
        for shape in ('circle', 'diamond'):
            a.add('haze.%d.%s' % (lane, shape), haze_cell(shape, NODE_CW, NODE_CW, 16, 16, node_r(shape)), -16)
        atlases.append(a)
        a = Atlas('links_%d' % lane, LINK_W, 2, y - 1)
        for style in STYLES:
            a.add('link.%d.%s' % (lane, style), line_cell(LINK_W, style), -LINK_W)
        atlases.append(a)
        stub_w = tier_xs[0] - STUB_X0
        a = Atlas('stubs_%d' % lane, stub_w, 2, y - 1)
        for style in STYLES:
            a.add('stub.%d.%s' % (lane, style), line_cell(stub_w, style), -stub_w)
        atlases.append(a)

    # trunk
    lit_im, tx0, ttop = trunk_cell(True, lane_ys, ecy)
    dim_im, _, _ = trunk_cell(False, lane_ys, ecy)
    a = Atlas('trunk', lit_im.width, lit_im.height, ttop)
    a.add('trunk.lit', lit_im, tx0)
    a.add('trunk.open', dim_im, tx0)
    atlases.append(a)

    # emblem
    a = Atlas('emblem', EMB_CW, EMB_CH, ecy - 20)
    for look in LOOKS:
        a.add('emblem.' + look, emblem_cell(look), -20)
    atlases.append(a)
    a = Atlas('emblem_haze', EMB_CW, EMB_CW, ecy - 20)
    a.add('haze.emblem', haze_cell('circle', EMB_CW, EMB_CW, 20, 20, EMBLEM_R, 140), -20)
    atlases.append(a)

    # node icons: each node sits on its lane's row; the emblem is drawn at twice the size
    for nid, skill, lane, tier, shape, item in nodes:
        if lane < 0:
            icons.append(Icon('icon.' + nid, item, ecy - 16, 32, -16, textures.advance(item, 32)))
        else:
            icons.append(Icon('icon.' + nid, item, lane_ys[lane] - 8, 16, -8, textures.advance(item, 16)))

    # the list page
    meds = [centre(c, r) for c, r in zip(LIST_COLS, LIST_ROWS)]
    emblem_items = {skill: item for nid, skill, lane, tier, shape, item in nodes if lane < 0}
    for i, (mx, my) in enumerate(meds):
        a = Atlas('medallion_%d' % i, MED_W, MED_W, my - MED_W // 2)
        a.add('medallion.%d.lit' % i, medallion_cell(True), -MED_W // 2)
        a.add('medallion.%d.dim' % i, medallion_cell(False), -MED_W // 2)
        atlases.append(a)
        a = Atlas('list_haze_%d' % i, MED_W, MED_W, my - MED_W // 2)
        a.add('list_haze.%d' % i, haze_cell('circle', MED_W, MED_W, MED_W // 2, MED_W // 2, LIST_R, 120),
              -MED_W // 2)
        atlases.append(a)
        item = emblem_items[SKILLS[i]]
        icons.append(Icon('list_icon.%d' % i, item, my - 8, 16, -8, textures.advance(item, 16)))
        y = slot_y(LIST_ROWS[i]) + 11
        a = Atlas('track_%d' % i, RIGHT_X - NAME_X + 1, 1, y)
        a.add('track.%d.open' % i, track_cell(True), 0)
        a.add('track.%d.closed' % i, track_cell(False), 0)
        atlases.append(a)
        for w in FILLS:
            a = Atlas('fill_%d_%d' % (i, w), w, 1, y)
            a.add('fill.%d.%d' % (i, w), fill_cell(w), 0)
            atlases.append(a)
    for k in range(len(meds) - 1):
        if k == LIST_BREAK:
            continue
        lit_im, cx0, cy0 = chain_cell(meds[k], meds[k + 1], True)
        dim_im, _, _ = chain_cell(meds[k], meds[k + 1], False)
        a = Atlas('chain_%d' % k, lit_im.width, lit_im.height, cy0)
        a.add('chain.%d.lit' % k, lit_im, cx0)
        a.add('chain.%d.dim' % k, dim_im, cx0)
        atlases.append(a)
    return nodes, atlases, icons, aliases


def text_fonts():
    """name -> GUI y of the capitals' top; one font aetherion:skt_<y> per y."""
    rows = {'header': HEADER_TOP, 'footer': FOOTER_TOP, 'ruler': RULER_TOP}
    for i, r in enumerate(LIST_ROWS):
        rows['list_row.%d' % i] = slot_y(r) + 1
    for i, top in enumerate(SECTION_TOPS):
        rows['section.%d' % i] = top
    for lane, r in enumerate(LANE_ROWS):
        rows['lane.%d' % lane] = centre(0, r)[1] - LANE_LABEL_ABOVE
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
    cp = FIRST_CP
    for a in atlases:
        cols = min(16, len(a.cells))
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
        im.save(os.path.join(TEX_DIR, a.name + '.png'), optimize=True)
        providers.append({'type': 'bitmap', 'file': TEX_REF + a.name + '.png', 'ascent': ascent_for(a.top),
                          'height': a.height, 'chars': chars})
    for icon in icons:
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

    art = {
        'about': 'Written by AetherionItems/tools/gen_skill_tree_art.py: change the look there, not here.',
        'font': FONT_KEY,
        'layout': {
            'list_rows': LIST_ROWS, 'list_cols': LIST_COLS, 'list_break': LIST_BREAK,
            'name_x': NAME_X, 'right_x': RIGHT_X, 'section_x': SECTION_X, 'footer_x': 88,
            'bar_x0': NAME_X, 'bar_x1': RIGHT_X, 'fills': FILLS,
            'lane_rows': LANE_ROWS, 'tier_cols': TIER_COLS,
            'emblem_slot': EMBLEM_SLOT[1] * 9 + EMBLEM_SLOT[0], 'back_slot': BACK_SLOT[1] * 9 + BACK_SLOT[0],
            'reset_slot': RESET_SLOT[1] * 9 + RESET_SLOT[0],
            'header_left_x': HEADER_LEFT_X, 'header_right_x': HEADER_RIGHT_X, 'lane_label_x': LANE_LABEL_X,
        },
        'colours': {k: hexc(page_colour(v)) for k, v in TEXT_COLOURS.items()},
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
