"""Skill tree plan v3 mocks: a full-height page (the chest plus the player's inventory area, masked), the skills list,
the Mining tree with 17 nodes in four lanes, and the open transition (simulated frames).

Scratch tool for the plan doc only (the pictures in mocks/v3/ came from it; the real pages are drawn by
AetherionItems/tools/gen_skill_tree_art.py + SkillArt). Draws at GUI scale 1, then scales up with nearest neighbour
like the client. GUI coordinates are relative to the container's top-left (the 176 x 222 six-row chest screen).

    MOCK_JAR=<1.21.1 client jar> MOCK_ITEMS=<folder> MOCK_OUT=<folder> python v3.py [--gif]

MOCK_ITEMS: 1.21.1 item textures as <item>.png, block textures as b_<block>.png (from the jar's
assets/minecraft/textures/item and .../block).
"""
import math
import os
import sys

sys.path.insert(0, os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', '..',
                                                 'AetherionItems', 'tools')))
import render_title as rt
import gen_gui_chrome as gc
from PIL import Image, ImageDraw

ITEMS = os.path.join(os.environ.get('MOCK_ITEMS', '/tmp/mcassets/items'), '')
OUT = os.path.join(os.environ.get('MOCK_OUT', '/tmp/mock3'), '')
fonts = rt.Fonts(os.environ.get('MOCK_JAR', '/tmp/mcassets/client-fonts.zip'))

# canvas: GUI (0, 0) sits at canvas (OX, OY); room on the right for tooltips
OX, OY = 40, 10
TIP_W = 176
CW, CH = 256 + TIP_W, 256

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
MUTED = (0xA8, 0x9A, 0x86)
LIGHT = (0xEF, 0xE2, 0xBC)
LIT = (0xF7, 0xE3, 0xA3)
EDGE = (0x1A, 0x16, 0x20)
LEATHER = (0x4A, 0x2C, 0x1C)
LEATHER_HI = (0x6B, 0x41, 0x29)
LEATHER_LO = (0x2A, 0x17, 0x0E)

LILAC = '#9d86cf'


def rgba(c, a=255):
    return (c[0], c[1], c[2], int(max(0, min(255, a))))


def mix(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


# ------------------------------------------------------------------------------------------------ geometry
def slot_y(r):
    if r < 6:
        return 18 + 18 * r
    if r < 9:
        return 139 + 18 * (r - 6)
    return 197


def slot_x(c):
    return 8 + 18 * c


def centre(c, r):
    return slot_x(c) + 8, slot_y(r) + 8


def cv_xy(x, y):
    return x + OX, y + OY


SHEET = (-14, -2, 189, 225)          # outer frame, GUI coords (inclusive)
PAPER_BOX = (-7, 16, 182, 216)       # the parchment

# ------------------------------------------------------------------------------------------------ text + icons
_icon_cache = {}


CUBES = {'cube_cobble': ('b_cobblestone', 'b_cobblestone'), 'cube_tnt': ('b_tnt_top', 'b_tnt_side')}


def icon(name, size=16):
    key = (name, size)
    if key not in _icon_cache:
        im = cube(*CUBES[name]) if name in CUBES else Image.open(ITEMS + name + '.png').convert('RGBA')
        if im.height > im.width:  # animated strips: first frame
            im = im.crop((0, 0, im.width, im.width))
        if im.size != (16, 16):
            im = im.resize((16, 16), Image.NEAREST)
        if size != 16:
            im = im.resize((size, size), Image.NEAREST)
        _icon_cache[key] = im
    return _icon_cache[key]


def cube(top, side, front=None):
    """A 16 px inventory-style block: top rhombus, two shaded side faces, sampled per pixel."""
    T = Image.open(ITEMS + top + '.png').convert('RGBA').crop((0, 0, 16, 16))
    S = Image.open(ITEMS + side + '.png').convert('RGBA').crop((0, 0, 16, 16))
    F = Image.open(ITEMS + (front or side) + '.png').convert('RGBA').crop((0, 0, 16, 16))
    out = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            px, py = x + 0.5, y + 0.5
            u = (px / 8 - (py - 4) / 4) / 2
            v = (px / 8 + (py - 4) / 4) / 2
            if 0 <= u < 1 and 0 <= v < 1:
                c = T.getpixel((min(15, int(u * 16)), min(15, int(v * 16))))
                out.putpixel((x, y), c)
                continue
            if px < 8:
                u = px / 8
                v = (py - 4 - 4 * u) / 8
                tex, shade = F, 0.78
            else:
                u = (px - 8) / 8
                v = (py - 8 + 4 * u) / 8
                tex, shade = S, 0.60
            if 0 <= u < 1 and 0 <= v < 1:
                r, g, b, a = tex.getpixel((min(15, int(u * 16)), min(15, int(v * 16))))
                out.putpixel((x, y), (int(r * shade), int(g * shade), int(b * shade), a))
    return out


def pencil(img, amount=0.6, alpha=0.9):
    """Locked things read as pencil on the page, not ink."""
    out = img.copy()
    px = out.load()
    for y in range(out.height):
        for x in range(out.width):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            lum = (r * 3 + g * 6 + b) // 10
            px[x, y] = (int(lum + (PAPER[0] - lum) * amount), int(lum + (PAPER[1] - lum) * amount),
                        int(lum + (PAPER[2] - lum) * amount), int(a * alpha))
    return out


def with_alpha(img, f):
    if f >= 0.999:
        return img
    out = img.copy()
    a = out.getchannel('A').point(lambda v: int(v * max(0.0, f)))
    out.putalpha(a)
    return out


def blank(size=(CW, CH)):
    return Image.new('RGBA', size, (0, 0, 0, 0))


def text(layer, s, gx, gy_top, colour, alpha=255, shadow=None):
    """Vanilla font, GUI coords; gy_top = top of a capital letter."""
    if shadow is not None:
        text(layer, s, gx + 1, gy_top + 1, shadow, alpha)
    x = gx + OX
    for ch in s:
        adv, g, ascent = fonts.glyph('minecraft:default', ch)
        if g is not None:
            t = rt.tint(g, (colour[0] << 16) | (colour[1] << 8) | colour[2])
            if alpha < 255:
                t = with_alpha(t, alpha / 255.0)
            layer.alpha_composite(t, (x, gy_top + OY + 7 - ascent))
        x += adv
    return x - OX


def width(s):
    return sum(fonts.glyph('minecraft:default', ch)[0] for ch in s) - 1


def disc(d, cx, cy, r, fill=None, outline=None):
    x, y = cv_xy(cx, cy)
    d.ellipse([x - r, y - r, x + r - 1, y + r - 1], fill=fill, outline=outline)


def diamond(d, cx, cy, r, fill=None, outline=None):
    x, y = cv_xy(cx, cy)
    pts = [(x, y - r), (x + r - 1, y), (x, y + r - 1), (x - r, y)]
    d.polygon(pts, fill=fill, outline=outline)


def rect(d, x0, y0, x1, y1, fill=None, outline=None):
    a, b = cv_xy(x0, y0)
    c, e = cv_xy(x1, y1)
    d.rectangle([a, b, c, e], fill=fill, outline=outline)


def hline(d, x0, x1, y, colour):
    a, b = cv_xy(x0, y)
    c, _ = cv_xy(x1, y)
    d.line([(a, b), (c, b)], fill=colour)


def vline(d, x, y0, y1, colour):
    a, b = cv_xy(x, y0)
    _, e = cv_xy(x, y1)
    d.line([(a, b), (a, e)], fill=colour)


def dotted_h(d, x0, x1, y, colour):
    for x in range(int(x0), int(x1) + 1):
        if (x // 2) % 2 == 0:
            d.point(cv_xy(x, y), fill=colour)


def dotted_v(d, x, y0, y1, colour):
    for y in range(int(y0), int(y1) + 1):
        if (y // 2) % 2 == 0:
            d.point(cv_xy(x, y), fill=colour)


def paste_icon(layer, img, cx, cy):
    x, y = cv_xy(cx - img.width // 2, cy - img.height // 2)
    layer.alpha_composite(img, (x, y))


# ------------------------------------------------------------------------------------------------ the sheet
def sheet(title):
    """Frame + parchment, the real chrome palette (gen_gui_chrome), one tall page."""
    th = gc.Theme('skills', title, LILAC, 'star')
    cv = gc.Canvas()
    x0, y0, x1, y1 = SHEET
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
    # inner accent ring with the chrome's corner brackets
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
    # leather cover + one tall parchment leaf
    px0, py0, px1, py1 = PAPER_BOX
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
    # ink corner brackets
    for (cx, cy, dx, dy) in ((px0 + 3, py0 + 3, 1, 1), (px1 - 3, py0 + 3, -1, 1),
                             (px0 + 3, py1 - 3, 1, -1), (px1 - 3, py1 - 3, -1, -1)):
        for k in range(4):
            cv.put(cx + dx * k, cy, gc.INK_SOFT)
            cv.put(cx, cy + dy * k, gc.INK_SOFT)
    gc.draw_diamond(cv, 87, py0 - 1, 1, (0xF4, 0xD2, 0x7A), (0xC7, 0x9A, 0x3A))
    gc.draw_plate(cv, th)
    im = cv.im  # 256x256, GUI (0,0) = (40, 10)
    out = Image.new('RGBA', (CW, CH), (30, 31, 34, 255))
    out.alpha_composite(im, (OX - gc.OX, OY - gc.OY))
    return out


# ------------------------------------------------------------------------------------------------ shared pieces
def seal(layer, cx, cy, kind, alpha=1.0, hover=False):
    """Small ink seal: back arrow or reset."""
    s = blank()
    d = ImageDraw.Draw(s)
    disc(d, cx, cy, 8, fill=rgba(PLATE), outline=rgba(BRASS_HI if hover else BRASS))
    x, y = cv_xy(cx, cy)
    if kind == 'back':
        d.line([(x - 4, y), (x + 3, y)], fill=rgba(CREAM))
        d.line([(x - 4, y), (x - 1, y - 3)], fill=rgba(CREAM))
        d.line([(x - 4, y), (x - 1, y + 3)], fill=rgba(CREAM))
    else:  # reset: an open circle arrow
        d.arc([x - 4, y - 4, x + 3, y + 3], 40, 330, fill=rgba(CREAM))
        d.line([(x + 3, y - 4), (x + 3, y - 1)], fill=rgba(CREAM))
        d.line([(x + 1, y - 1), (x + 3, y - 1)], fill=rgba(CREAM))
    layer.alpha_composite(with_alpha(s, alpha))


def medallion(layer, cx, cy, r, ic, lit=True, alpha=1.0, inner_ring=False):
    m = blank()
    d = ImageDraw.Draw(m)
    disc(d, cx, cy, r + 1, fill=rgba(EDGE))
    disc(d, cx, cy, r, fill=rgba(BRASS if lit else FADED))
    disc(d, cx, cy, r - 1, fill=rgba(EDGE))
    disc(d, cx, cy, r - 2, fill=rgba(LIGHT if lit else (0xD8, 0xCF, 0xBC)))
    if inner_ring:
        disc(d, cx, cy, r - 4, outline=rgba((0xD8, 0xB8, 0x72)))
    paste_icon(m, ic, cx, cy)
    layer.alpha_composite(with_alpha(m, alpha))


def badge(layer, cx, cy, n, alpha=1.0):
    b = blank()
    d = ImageDraw.Draw(b)
    s = str(n)
    w = width(s)
    x0, x1 = cx - w // 2 - 2, cx - w // 2 + w + 1
    rect(d, x0, cy - 5, x1, cy + 4, fill=rgba(AMBER), outline=rgba((0x6E, 0x38, 0x05)))
    text(b, s, cx - w // 2, cy - 3, (0xFF, 0xF1, 0xC8))
    layer.alpha_composite(with_alpha(b, alpha))


# ------------------------------------------------------------------------------------------------ skills list
# name, icon, level, xp fraction, points to spend, open, row, column of the medallion (zig-zag)
SKILLS = [
    ('Mining', 'iron_pickaxe', 55, 0.62, 3, True, 2, 0),
    ('Foraging', 'iron_axe', 31, 0.20, 0, True, 3, 1),
    ('Farming', 'iron_hoe', 12, 0.75, 0, True, 4, 0),
    ('Fishing', 'fishing_rod', 8, 0.40, 0, True, 5, 1),
    ('Combat', 'iron_sword', 24, 0.88, 1, True, 6, 0),
    ('Dungeon', 'trial_key', 1, 0.0, 0, False, 7, 1),
]
NAME_X = 52
RIGHT_X = 172
LIST_R = 11


def section_label(layer, s, gx, gy, alpha=1.0, rule_to=None):
    t = blank()
    text(t, s, gx, gy, INK_SOFT)
    if rule_to:
        d = ImageDraw.Draw(t)
        x = gx + width(s) + 4
        for xx in range(x, rule_to):
            if xx % 2 == 0:
                d.point(cv_xy(xx, gy + 3), fill=rgba(PAPER_DARK))
    layer.alpha_composite(with_alpha(t, alpha))


def list_entry(layer, i, alpha=1.0, slide=0, emblem=True, hover=False, text_alpha=1.0):
    name, ic, lvl, frac, pts, open_, row, col = SKILLS[i]
    cx, cy = centre(col, row)
    y = slot_y(row)
    t = blank()
    d = ImageDraw.Draw(t)
    name_c = INK if open_ else PENCIL
    text(t, name, NAME_X + slide, y + 1, name_c)
    if open_:
        lv = 'Lv ' + str(lvl)
        text(t, lv, RIGHT_X - width(lv) + slide, y + 1, INK_SOFT)
        bx0, bx1, by = NAME_X + slide, RIGHT_X + slide, y + 11
        for x in range(bx0, bx1 + 1):
            d.point(cv_xy(x, by), fill=rgba(PAPER_DARK))
        fill_to = bx0 + int((bx1 - bx0) * frac)
        if frac > 0:
            hline(d, bx0, fill_to, by, rgba(BRASS))
        if pts:
            s = str(pts) + (' point' if pts == 1 else ' points')
            px = RIGHT_X - width(lv) - 8 - width(s) + slide
            text(t, s, px, y + 1, AMBER)
    else:
        s = 'after Floor 1'
        text(t, s, RIGHT_X - width(s) + slide, y + 1, PENCIL)
        for x in range(NAME_X + slide, RIGHT_X + slide + 1):
            if x % 2 == 0:
                d.point(cv_xy(x, y + 11), fill=rgba(PAPER_DARK))
    layer.alpha_composite(with_alpha(t, alpha * text_alpha))
    if emblem:
        ic_img = icon(ic) if open_ else pencil(icon(ic), 0.35)
        medallion(layer, cx + slide, cy, LIST_R, ic_img, lit=open_, alpha=alpha)


def chain(layer, alpha=1.0, upto=None):
    """The brass strand that links the zig-zag medallions, broken between the two sections."""
    c = blank()
    d = ImageDraw.Draw(c)
    pts = [centre(s[7], s[6]) for s in SKILLS]
    for k in range(len(pts) - 1):
        if k == 3:  # Fishing -> Combat: the section break
            continue
        (ax, ay), (bx, by) = pts[k], pts[k + 1]
        a, b = cv_xy(ax, ay), cv_xy(bx, by)
        d.line([a, b], fill=rgba(BRASS_DIM if SKILLS[k + 1][5] else FADED), width=1)
    layer.alpha_composite(with_alpha(c, alpha))


def list_page(layer, alpha=1.0, hover=None):
    seal(layer, *centre(0, 0), 'back', alpha)
    t = blank()
    s = 'A point every 3 levels'
    text(t, s, 88 - width(s) // 2, slot_y(9) + 4, FADED)
    layer.alpha_composite(with_alpha(t, alpha))
    section_label(layer, 'Gathering', 8, 42, alpha, rule_to=176)
    section_label(layer, 'Fighting', 8, 128, alpha, rule_to=176)
    chain(layer, alpha)
    for i in range(len(SKILLS)):
        list_entry(layer, i, alpha=alpha, hover=(hover == i))


# ------------------------------------------------------------------------------------------------ the tree
LANE_ROWS = [2, 4, 6, 8]
TIER_COLS = [2, 4, 6, 8]
TIER_LEVELS = [10, 25, 50, 100]
EMBLEM_C = centre(0, 5)
EMBLEM_R = 15
TRUNK_X = 34
LEVEL = 55
POINTS = 3
LANES = ['Speed', 'Yield', 'Finds', 'Work']
# lane -> 4 nodes: name, icon, kind ('stat' circle / 'ability' diamond), rank
NODES = {
    0: [('Mining Power', 'diamond_pickaxe', 'stat', 3), ('Stone Breaker', 'cube_cobble', 'ability', 2),
        ('Mining Burst', 'blaze_powder', 'ability', 1), ('Vein Mining', 'diamond', 'ability', 0)],
    1: [('Fortune', 'raw_gold', 'stat', 3), ('Spread', 'cube_tnt', 'stat', 1),
        ('Fortune', 'gold_ingot', 'stat', 0), ('Double Ore', 'raw_iron', 'ability', 0)],
    2: [('Ore Sight', 'ender_eye', 'ability', 2), ('Crystal Finds', 'amethyst_shard', 'stat', 0),
        ('Compact Drops', 'bundle', 'stat', 0), ('Crystal Sight', 'spyglass', 'ability', 0)],
    3: [('Mining XP', 'experience_bottle', 'stat', 1), ('Contract Pay', 'gold_nugget', 'stat', 0),
        ('Cave Power', 'lantern', 'stat', 0), ('Deep Fortune', 'lapis_lazuli', 'stat', 0)],
}
EMBLEM_RANK = 3


def tier_open(t):
    return TIER_LEVELS[t] <= LEVEL


def node_state(lane, t):
    name, ic, kind, rank = NODES[lane][t]
    if not tier_open(t):
        return 'locked'
    prev_rank = EMBLEM_RANK if t == 0 else NODES[lane][t - 1][3]
    if rank >= 3:
        return 'maxed'
    if rank > 0:
        return 'learned'
    if prev_rank > 0 and POINTS > 0:
        return 'ready'
    return 'blocked'


def node_xy(lane, t):
    return centre(TIER_COLS[t], LANE_ROWS[lane])


def node_r(kind, t):
    if kind == 'stat':
        return 10
    return 12


def draw_node(layer, lane, t, grow=1.0, alpha=1.0, hover=False):
    name, ic_name, kind, rank = NODES[lane][t]
    state = node_state(lane, t)
    cx, cy = node_xy(lane, t)
    n = blank()
    d = ImageDraw.Draw(n)
    cap = t == 3
    rad = node_r(kind, t)
    rad = max(4, int(round(rad * (0.6 + 0.4 * grow))))
    if state in ('learned', 'maxed'):
        fill, rim, edge = LIT, (BRASS_HI if state == 'maxed' else BRASS), EDGE
    elif state == 'ready':
        fill, rim, edge = LIGHT, AMBER, EDGE
    elif state == 'blocked':
        fill, rim, edge = (0xE9, 0xDC, 0xB8), BRASS_DIM, (0x5A, 0x4A, 0x3A)
    else:
        fill, rim, edge = (0xE6, 0xD8, 0xB2), PENCIL, PENCIL
    shape = disc if kind == 'stat' else diamond
    if cap and kind != 'stat':
        # capstone: an outer brass frame a step out
        diamond(d, cx, cy, rad + 3, fill=rgba(edge))
        diamond(d, cx, cy, rad + 2, fill=rgba(rim))
        diamond(d, cx, cy, rad + 1, fill=rgba(edge))
    elif cap:
        disc(d, cx, cy, rad + 3, fill=rgba(edge))
        disc(d, cx, cy, rad + 2, fill=rgba(rim))
        disc(d, cx, cy, rad + 1, fill=rgba(edge))
    if state == 'ready' and not cap:
        shape(d, cx, cy, rad + 3, fill=rgba(AMBER, 90))
        shape(d, cx, cy, rad + 2, fill=rgba(AMBER, 170))
    shape(d, cx, cy, rad + 1, fill=rgba(edge))
    shape(d, cx, cy, rad, fill=rgba(rim))
    shape(d, cx, cy, rad - 1, fill=rgba(edge if state != 'locked' else PENCIL))
    shape(d, cx, cy, rad - 2, fill=rgba(fill))
    ic_img = icon(ic_name)
    if state == 'locked':
        ic_img = pencil(ic_img, 0.55)
    elif state == 'blocked':
        ic_img = pencil(ic_img, 0.25, 1.0)
    if grow < 0.99:
        s = max(4, int(16 * (0.6 + 0.4 * grow)))
        ic_img = ic_img.resize((s, s), Image.NEAREST)
    paste_icon(n, ic_img, cx, cy)
    # rank pips under the node
    if grow > 0.9:
        py = cy + rad + (5 if cap else 3)
        for i in range(3):
            pxx = cx - 4 + i * 3
            nxt = i == rank and state in ('learned', 'ready') and POINTS > 0
            col = BRASS if i < rank else (AMBER if nxt else (PAPER_DARK if state != 'locked' else (0xD9, 0xCA, 0xA2)))
            rect(d, pxx, py, pxx + 1, py + 1, fill=rgba(col))
    layer.alpha_composite(with_alpha(n, alpha))


def lane_lines(layer, prog, alpha=1.0):
    """prog: dict 'trunk' -> 0..1, t -> 0..1 for each tier column."""
    l = blank()
    d = ImageDraw.Draw(l)
    ex, ey = EMBLEM_C
    tp = prog.get('trunk', 0.0)
    ys = [node_xy(k, 0)[1] for k in range(4)]
    if tp > 0:
        # stem out of the emblem, then the trunk grows up and down
        reach = TRUNK_X - (ex + EMBLEM_R)
        f = min(1.0, tp * 2)
        rect(d, ex + EMBLEM_R, ey - 1, ex + EMBLEM_R + int(reach * f), ey, fill=rgba(BRASS))
        if tp > 0.5:
            g = (tp - 0.5) * 2
            top = int(ey - (ey - ys[0]) * g)
            bot = int(ey + (ys[3] - ey) * g)
            rect(d, TRUNK_X - 1, top, TRUNK_X, bot, fill=rgba(BRASS))
            # round elbows at both ends
    for lane in range(4):
        y = ys[lane]
        prev_x = TRUNK_X
        for t in range(4):
            p = prog.get(t, 0.0)
            if p <= 0:
                break
            name, ic, kind, rank = NODES[lane][t]
            nx, ny = node_xy(lane, t)
            rad = node_r(kind, t) + (3 if t == 3 else 0)
            left = prev_x + (1 if t == 0 else 0)
            right = nx - rad - 1
            xe = int(left + (right - left) * min(1.0, p * 1.6))
            prev_rank = EMBLEM_RANK if t == 0 else NODES[lane][t - 1][3]
            lit = rank > 0 and prev_rank > 0
            if lit:
                rect(d, left, y - 1, xe, y, fill=rgba(BRASS))
            else:
                col = FADED if tier_open(t) else PENCIL
                dotted_h(d, left, xe, y, rgba(col))
            prev_x = nx + node_r(kind, t) + (3 if t == 3 else 0) + 1
    layer.alpha_composite(with_alpha(l, alpha))


def lane_labels(layer, alpha=1.0):
    t = blank()
    for lane, s in enumerate(LANES):
        nx, ny = node_xy(lane, 0)
        text(t, s, TRUNK_X + 6, ny - 19, FADED)
    layer.alpha_composite(with_alpha(t, alpha))


def tier_ruler(layer, alpha=1.0):
    """Level marks under the tier columns: reached tiers in ink, the rest in pencil."""
    r = blank()
    d = ImageDraw.Draw(r)
    y = slot_y(9) + 4
    for t, lvl in enumerate(TIER_LEVELS):
        cx = centre(TIER_COLS[t], 9)[0]
        s = 'Lv ' + str(lvl)
        col = INK_SOFT if tier_open(t) else PENCIL
        text(r, s, cx - width(s) // 2, y, col)
    layer.alpha_composite(with_alpha(r, alpha))


def tree_header(layer, alpha=1.0):
    h = blank()
    text(h, 'Level ' + str(LEVEL), 30, 22, INK)
    s = str(POINTS) + ' points'
    text(h, s, 148 - width(s), 22, AMBER)
    layer.alpha_composite(with_alpha(h, alpha))
    seal(layer, *centre(8, 0), 'reset', alpha)


def tree_page(layer, prog, emblem_pos=None, emblem_r=EMBLEM_R, emblem_alpha=1.0, extras=1.0, hover=None):
    lane_lines(layer, prog)
    for t in range(4):
        p = prog.get(t, 0.0)
        if p <= 0.25:
            continue
        a = min(1.0, (p - 0.25) / 0.6)
        for lane in range(4):
            draw_node(layer, lane, t, grow=a, alpha=a, hover=(hover == (lane, t)))
    if extras > 0:
        lane_labels(layer, extras)
        tier_ruler(layer, extras)
        tree_header(layer, extras)
    if emblem_pos is not None:
        ex, ey = emblem_pos
        size_icon = 16 + int(16 * max(0.0, min(1.0, (emblem_r - LIST_R) / float(EMBLEM_R - LIST_R))))
        medallion(layer, ex, ey, int(round(emblem_r)), icon('iron_pickaxe', size_icon), lit=True,
                  alpha=emblem_alpha, inner_ring=emblem_r > 13)
        if emblem_r >= EMBLEM_R - 0.5 and extras > 0:
            pd = blank()
            d = ImageDraw.Draw(pd)
            for i in range(3):
                pxx = ex - 4 + i * 3
                rect(d, pxx, ey + emblem_r + 3, pxx + 1, ey + emblem_r + 4,
                     fill=rgba(BRASS if i < EMBLEM_RANK else PAPER_DARK))
            layer.alpha_composite(with_alpha(pd, extras))


# ------------------------------------------------------------------------------------------------ tooltips
GOLD = BRASS_HI
WHITE = CREAM
GRAY = MUTED
YEL = (0xFF, 0xD0, 0x6A)


def tooltip(img, gx, gy, lines, alpha=1.0):
    """Tooltip in the journal's colours (ink glass, one brass hairline) instead of vanilla purple."""
    pad = 4
    w = max(width(t) for t, _ in lines) + pad * 2 + 1
    h = 10 * len(lines) + 2 + pad + 1
    t = blank(img.size)
    d = ImageDraw.Draw(t)
    x, y = cv_xy(gx, gy)
    d.rectangle([x, y, x + w, y + h], fill=(0x18, 0x14, 0x1E, 242))
    d.rectangle([x, y, x + w, y + h], outline=rgba(BRASS, 220))
    d.line([(x + 2, y + 12), (x + w - 2, y + 12)], fill=rgba(BRASS_DIM, 200))
    ty = gy + 3
    for i, (s, colour) in enumerate(lines):
        sh = (colour[0] // 4, colour[1] // 4, colour[2] // 4)
        text(t, s, gx + pad, ty, colour, shadow=sh)
        ty += 10 + (3 if i == 0 else 0)
    img.alpha_composite(with_alpha(t, alpha))


def cursor(img, gx, gy):
    d = ImageDraw.Draw(img)
    x, y = cv_xy(gx, gy)
    pts = [(x, y), (x, y + 10), (x + 3, y + 7), (x + 5, y + 11), (x + 6, y + 10), (x + 4, y + 6), (x + 7, y + 6)]
    d.polygon(pts, fill=(255, 255, 255, 255), outline=(0, 0, 0, 255))


def crop(im, tip=True):
    x0, y0 = cv_xy(SHEET[0] - 6, -12)
    x1, y1 = cv_xy(SHEET[2] + 6 + (TIP_W - 10 if tip else 0), SHEET[3] + 6)
    return im.crop((x0, y0, x1, y1))


def still_list(hover=0, tip=True):
    c = sheet('SKILLS')
    layer = blank()
    list_page(layer, hover=hover)
    c.alpha_composite(layer)
    if tip:
        _, row = SKILLS[hover][6], SKILLS[hover][6]
        cursor(c, 110, slot_y(row) + 6)
        tooltip(c, 196, slot_y(row) - 6, [
            ('Mining · Level 55', GOLD),
            ('1,240 / 2,010 XP to 56', GRAY),
            ('Level bonus: +55 Fortune', WHITE),
            ('  (with a pickaxe in hand)', GRAY),
            ('3 points to spend', YEL),
            ('Next point at Mining 57', GRAY),
            ('Click to open the tree', GRAY),
        ])
    return c


def still_tree(hover=(0, 2), tip=True):
    c = sheet('MINING')
    layer = blank()
    prog = {'trunk': 1.0, 0: 1.0, 1: 1.0, 2: 1.0, 3: 1.0}
    tree_page(layer, prog, emblem_pos=EMBLEM_C, hover=hover)
    back = blank()
    seal(back, *centre(0, 0), 'back')
    layer.alpha_composite(back)
    c.alpha_composite(layer)
    if tip and hover:
        lane, t = hover
        x, y = node_xy(lane, t)
        cursor(c, x + 2, y + 2)
        tooltip(c, 196, y - 30, [
            ('Mining Burst', GOLD),
            ('Speed · Ability · Rank 1 of 3', GRAY),
            ('Every 50 ores, you mine', WHITE),
            ('50% faster for 6 s.', WHITE),
            ('Rank 2: 9 s · Rank 3: 12 s', GRAY),
            ('Click for rank 2 (1 point)', YEL),
        ])
    return c


# ------------------------------------------------------------------------------------------------ transition
def ease_out(t):
    t = max(0.0, min(1.0, t))
    return 1 - (1 - t) ** 3


def ease_in_out(t):
    t = max(0.0, min(1.0, t))
    return 3 * t * t - 2 * t * t * t


DUR = 0.62


def transition_frame(t, back=False):
    """t in seconds from the click (0 .. DUR). back=True plays the fold back into the list."""
    if back:
        t = DUR - t
    k = ease_in_out((t - 0.10) / 0.14)
    c = Image.blend(SHEET_LIST, SHEET_TREE, k) if 0 < k < 1 else (SHEET_TREE if k >= 1 else SHEET_LIST).copy()
    layer = blank()
    fade_others = 1 - ease_out(t / 0.16)
    fade_clicked = 1 - ease_out((t - 0.02) / 0.14)
    # list chrome and the other skills fade and drift left
    if fade_others > 0.01:
        tl = blank()
        t2 = blank()
        s = 'A point every 3 levels'
        text(t2, s, 88 - width(s) // 2, slot_y(9) + 4, FADED)
        tl.alpha_composite(with_alpha(t2, fade_others))
        section_label(tl, 'Gathering', 8 - int(6 * (1 - fade_others)), 42, fade_others, rule_to=176)
        section_label(tl, 'Fighting', 8 - int(6 * (1 - fade_others)), 128, fade_others, rule_to=176)
        chain(tl, fade_others)
        layer.alpha_composite(tl)
    for i in range(1, len(SKILLS)):
        if fade_others > 0.01:
            list_entry(layer, i, alpha=fade_others, slide=-int(8 * (1 - fade_others)))
    if fade_clicked > 0.01:
        list_entry(layer, 0, alpha=fade_clicked, emblem=False, slide=-int(6 * (1 - fade_clicked)))
    c.alpha_composite(layer)
    # the clicked medallion glides from its row to the root of the tree and grows
    g = ease_out((t - 0.02) / 0.26)
    sx, sy = centre(SKILLS[0][7], SKILLS[0][6])
    ex, ey = EMBLEM_C
    pos = (int(round(sx + (ex - sx) * g)), int(round(sy + (ey - sy) * g)))
    rad = LIST_R + (EMBLEM_R - LIST_R) * g
    prog = {'trunk': ease_out((t - 0.14) / 0.12)}
    for k in range(4):
        prog[k] = ease_out((t - 0.20 - 0.06 * k) / 0.16)
    extras = ease_out((t - 0.42) / 0.14)
    tl = blank()
    tree_page(tl, prog, emblem_pos=pos, emblem_r=rad, extras=extras)
    c.alpha_composite(tl)
    bl = blank()
    seal(bl, *centre(0, 0), 'back')
    c.alpha_composite(bl)
    return c


SHEET_LIST = sheet('SKILLS')
SHEET_TREE = sheet('MINING')


def up(im, k=3):
    return im.resize((im.width * k, im.height * k), Image.NEAREST)


def main():
    os.makedirs(OUT, exist_ok=True)
    s = crop(still_list())
    s.save(OUT + 'skills_1x.png')
    up(s).save(OUT + 'skills_3x.png')
    tr = crop(still_tree())
    tr.save(OUT + 'tree_1x.png')
    up(tr).save(OUT + 'tree_3x.png')
    if '--gif' in sys.argv:
        frames, durations = [], []

        def add(img, ms):
            frames.append(up(crop(img, tip=False), 2).convert('RGB'))
            durations.append(ms)

        rest = still_list(tip=False)
        cursor(rest, 110, slot_y(2) + 6)
        add(rest, 1200)
        fps = 50
        steps = int(DUR * fps) + 1
        for k in range(steps):
            add(transition_frame(k / fps), 20)
        add(still_tree(hover=None, tip=False), 2200)
        for k in range(steps):
            add(transition_frame(k / fps, back=True), 20)
        add(still_list(hover=None, tip=False), 1000)
        frames[0].save(OUT + 'transition.gif', save_all=True, append_images=frames[1:], duration=durations, loop=0,
                       optimize=True, disposal=1)
        strip = [transition_frame(x) for x in (0.0, 0.08, 0.16, 0.26, 0.36, 0.46, 0.62)]
        tiles = [crop(f, tip=False) for f in strip]
        w, h = tiles[0].size
        sheet_im = Image.new('RGBA', (w * 4 + 9, h * 2 + 3), (30, 31, 34, 255))
        for i, tile in enumerate(tiles):
            sheet_im.alpha_composite(tile, ((i % 4) * (w + 3), (i // 4) * (h + 3)))
        up(sheet_im, 2).save(OUT + 'transition_strip.png')
        print('frames', len(frames))
    print('ok')


if __name__ == '__main__':
    main()
