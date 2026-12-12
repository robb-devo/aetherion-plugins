#!/usr/bin/env python3
"""The tab list's own art (2026-12-06, Robb: "visuell extrem gepolished, nicht einfach nur Text, gern echte Textur").

    python gen_tab_art.py [preview_dir]

Core's TabFrame (de.aetherion.core.tab.TabFrame) sends every player the tab list's header and footer as text in
these fonts; the client centres every line on its own, so a picture and the text over it only have to share a line
grid (9 GUI px per line) and the middle:

  header  line 1   the plate (dark panel in the menu chrome, gold filigree corners, the pendant on top, a sunk
                   plaque at the bottom) hangs down over the next lines
          line 2   the LULLVANE wordmark from the logo (two halves, 2 texels per GUI px, one -1 space between)
          line 7   the server's name in the 5x7 menu lettering, inside the plaque
  footer  line 1   a slim plate of the same kind
          line 2   players online and ping, icons and 5x7 lettering, inside it

Fonts (assets/aetherion/font/):
  tab.json       the pictures; U+F801.. / U+F821.. the usual power-of-two spaces (as in carrier.json)
  tab_name.json  ASCII in 5x7 lettering, placed for header line 7 (the server's name)
  tab_stat.json  ASCII in 5x7 lettering plus the footer icons, placed for footer line 2
  tab_row.json   the player list's own rows (2026-12-06, round 3): ASCII in 5x7 lettering for the headings, the
                 7 x 7 stat icons (TAB_ICONS, U+E020..), the heading gem and the section ornament; every glyph
                 sits on the row's text line (top = the row's top)
A glyph's top is the line's top + 7 - ascent, and Minecraft wants ascent <= height: a glyph is raised with empty
rows under it and lowered with empty rows over it. Every number here is mirrored in TabFrame.java.

The wordmark comes from tools/tab_wordmark_src.png, cut and keyed (dark background to alpha) from the Lullvane
logo (branding/lullvane-logo-clean.jpg), the same artwork as the hub emblem and the server icon.
"""
import json
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
# ink and brass, the HUD's palette (UI pass 2026-12-12: the tab list is of the Journal's family, no lilac stone)
from gen_carrier import BEV_HI, BEV_LO, BODY, OUT, RIM_HI, RIM_LO, RIM_MID, TRAY, WELL_SH  # noqa: E402
from gen_gui_chrome import FONT as BIG  # noqa: E402  5x7 caps of the menu titles
from gen_carrier import BIG_EXTRA  # noqa: E402  digits and marks for the 5x7 lettering
from px_art import AMBER, GOLD, Px, hx, mix, mc_advance, shrink  # noqa: E402

PACK = os.path.join(HERE, '..', 'resourcepack')
TEX = ('assets', 'aetherion', 'textures', 'font', 'tab')
REF = 'aetherion:font/tab/'
CARRIER_TEX = os.path.join(PACK, 'assets', 'aetherion', 'textures', 'font', 'carrier')

# ----------------------------------------------------------------------------- layout (mirrored in TabFrame.java)

LINE = 9
HEAD_W, HEAD_H = 232, 76
HEAD_LINES = 9                   # 81 px: the plate and a little air under it
WORD_W, WORD_H = 160, 52         # GUI px; the texture holds 2 texels per GUI px
WORD_TOP = 6
WORD_LINE = 1                    # 0-based header line the wordmark rides on
PLAQUE_W, PLAQUE_H, PLAQUE_TOP = 104, 15, 58
NAME_LINE = 6                    # 0-based header line of the server's name
NAME_TOP = PLAQUE_TOP + 4        # the 7 px caps sit in the plaque's middle
FOOT_W, FOOT_H = 232, 21
FOOT_LINES = 3
STAT_LINE = 1
STAT_TOP = 7

CP_HEAD = 0xE000
CP_WORD = (0xE001, 0xE002)
CP_FOOT = 0xE003
CP_PEOPLE = 0xE010
CP_PING = 0xE011                 # + 0..3: one to four lit bars
CP_GEM = 0xE015
NEG_SPACE, POS_SPACE = 0xF801, 0xF821
# tab_row.json (mirrored in AetherionPit/tools/tab/patch_tab_style.py)
CP_ROW_GEM = 0xE01F
CP_ROW_ICON = 0xE020             # + index in TAB_ICONS
CP_ROW_RULE = 0xE03F
RULE_W = 44

LAV = mix(hx('#d9a441'), (255, 255, 255), 0.25)     # the light of the lettering's ornaments: brass, once lavender
BODY_A = 236


def out(*parts):
    path = os.path.join(PACK, *parts)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    return path


# ----------------------------------------------------------------------------- the plates

def mirror(im, x=False, y=False):
    if x:
        im = im.transpose(Image.FLIP_LEFT_RIGHT)
    if y:
        im = im.transpose(Image.FLIP_TOP_BOTTOM)
    return im


def panel(w, h, cut=3):
    """Menu-chrome panel: ink outline, bevel lit top-left, a faint inner rim; corners cut by ``cut`` texels."""
    p = Px(w, h)
    g = p.g
    box = g.rect(0, 0, w, h)
    for y in range(cut):
        for x in range(cut - y):
            for (px_, py_) in ((x, y), (w - 1 - x, y), (x, h - 1 - y), (w - 1 - x, h - 1 - y)):
                box[py_, px_] = False
    body = shrink(box)
    p.put(box, OUT)
    p.put(body, BODY, BODY_A)
    lit = body & ~shrink(body)
    p.put(lit & ((g.y < 2) | (g.x < 2)), BEV_HI)
    p.put(lit & ((g.y > h - 3) | (g.x > w - 3)), BEV_LO)
    inner = shrink(shrink(shrink(body)))
    p.put(inner & ~shrink(inner), RIM_LO, 200)
    return p


def glow(p, cx, cy, rx, ry, colour, strength):
    """A soft violet light behind the wordmark: a radial ramp in eight flat steps (bands, not dither)."""
    g = p.g
    d = np.sqrt(((g.x - cx) / rx) ** 2 + ((g.y - cy) / ry) ** 2)
    body = p.px[..., 3] >= BODY_A
    t = np.clip(1.0 - d, 0.0, 1.0) ** 1.6 * strength
    t = np.floor(t * 8.0) / 8.0
    for level in np.unique(t):
        if level <= 0:
            continue
        p.put(body & (t == level), mix(BODY, colour, float(level)), BODY_A)


def stamp(p, im, x0, y0):
    a = np.asarray(im.convert('RGBA'))
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            if a[y, x, 3] and 0 <= x0 + x < p.w and 0 <= y0 + y < p.h:
                p.px[y0 + y, x0 + x] = a[y, x]


def plaque(p, x0, y0, w, h):
    """A sunk well with gold end caps, for the server's name."""
    g = p.g
    well = g.rect(x0, y0, x0 + w, y0 + h)
    p.put(well, TRAY, 255)
    p.put(well & ~shrink(well), OUT)
    inner = shrink(shrink(well))
    p.put(inner, mix(TRAY, AMBER[1], 0.25))
    p.put(inner & (g.y < y0 + 3), WELL_SH)
    p.put(inner & (g.y >= y0 + h - 3), mix(TRAY, RIM_MID, 0.5))
    # gold caps: a small lozenge at each end
    for cx in (x0 + 1, x0 + w - 2):
        cy = y0 + h // 2
        for dy in range(-3, 4):
            span = 3 - abs(dy)
            for dx in range(-span, span + 1):
                c = GOLD[4] if dy < 0 else GOLD[3] if dy == 0 else GOLD[2]
                p.at(cx + dx, cy + dy, c)
        p.at(cx, cy, AMBER[4])
    # thin gold rules running out from the plaque to the plate's edges
    for x in list(range(10, x0 - 3)) + list(range(x0 + w + 3, p.w - 10)):
        p.at(x, y0 + h // 2, GOLD[3])
        p.at(x, y0 + h // 2 + 1, mix(GOLD[1], BODY, 0.4))


def head_plate():
    p = panel(HEAD_W, HEAD_H)
    glow(p, HEAD_W / 2, WORD_TOP + WORD_H * 0.5, WORD_W * 0.66, WORD_H * 0.72, AMBER[2], 0.5)
    corner = Image.open(os.path.join(CARRIER_TEX, 'screen_corner_tl.png')).convert('RGBA')
    stamp(p, corner, 2, 2)
    stamp(p, mirror(corner, x=True), HEAD_W - 2 - corner.width, 2)
    stamp(p, mirror(corner, y=True), 2, HEAD_H - 2 - corner.height)
    stamp(p, mirror(corner, x=True, y=True), HEAD_W - 2 - corner.width, HEAD_H - 2 - corner.height)
    pendant = Image.open(os.path.join(CARRIER_TEX, 'screen_pendant_top.png')).convert('RGBA')
    stamp(p, pendant, (HEAD_W - pendant.width) // 2, 1)
    plaque(p, (HEAD_W - PLAQUE_W) // 2, PLAQUE_TOP, PLAQUE_W, PLAQUE_H)
    p.pin_advance()
    return p.image()


def foot_plate():
    p = panel(FOOT_W, FOOT_H)
    g = p.g
    # gold studs and short rails in the corners, the pendant's gem in the middle of the top edge
    for (cx, cy) in ((5, 5), (FOOT_W - 6, 5), (5, FOOT_H - 6), (FOOT_W - 6, FOOT_H - 6)):
        for dy in range(-2, 3):
            span = 2 - abs(dy)
            for dx in range(-span, span + 1):
                p.at(cx + dx, cy + dy, GOLD[4] if dy < 0 else GOLD[3] if dy == 0 else GOLD[2])
        p.at(cx, cy, AMBER[4])
    for x in range(9, 40):
        for y in (5, FOOT_H - 6):
            p.at(x, y, GOLD[3] if (x - 9) % 2 == 0 or x < 30 else mix(GOLD[2], BODY, 0.5))
            p.at(FOOT_W - 1 - x, y, GOLD[3] if (x - 9) % 2 == 0 or x < 30 else mix(GOLD[2], BODY, 0.5))
    well = g.rect(44, 4, FOOT_W - 44, FOOT_H - 4)
    p.put(well, mix(TRAY, AMBER[1], 0.18))
    p.put(well & ~shrink(well), OUT)
    p.put(shrink(well) & (g.y < 6), WELL_SH)
    p.pin_advance()
    return p.image()


# ----------------------------------------------------------------------------- the wordmark

def wordmark():
    src = Image.open(os.path.join(HERE, 'tab_wordmark_src.png')).convert('RGBA')
    big = src.resize((WORD_W * 2, WORD_H * 2), Image.LANCZOS)
    a = np.asarray(big).copy()
    # the text shader drops alpha < 0.1; a hair of glow under that would only fray the edge
    a[a[..., 3] < 30, 3] = 0
    big = Image.fromarray(a, 'RGBA')
    halves = []
    for i in range(2):
        half = big.crop((i * WORD_W, 0, (i + 1) * WORD_W, WORD_H * 2))
        q = np.asarray(half).copy()
        if q[:, -1, 3].max() == 0:
            q[WORD_H, -1] = (0, 0, 0, 1)
        halves.append(Image.fromarray(q, 'RGBA'))
    return halves


# ----------------------------------------------------------------------------- icons (7 x 7, drawn white to take a tint)

PEOPLE = [
    "..###..",
    "..###..",
    "..###..",
    ".......",
    ".#####.",
    "#######",
    "#######",
]


def people():
    p = Px(7, 7)
    rows = PEOPLE
    for y, r in enumerate(rows):
        for x, ch in enumerate(r):
            if ch == '#':
                p.at(x, y, (255, 255, 255) if y < 6 else (214, 208, 230))
    return p.image()


def ping(lit):
    p = Px(7, 7)
    for i in range(4):
        h = 2 + i * 5 // 3
        x = i * 2
        for y in range(7 - h, 7):
            on = i < lit
            p.at(x, y, (255, 255, 255) if on else (70, 66, 84), 255 if on else 200)
    return p.image()


def gem():
    p = Px(5, 7)
    rows = ["..#..", ".###.", "##.##", "#.#.#", "##.##", ".###.", "..#.."]
    for y, r in enumerate(rows):
        for x, ch in enumerate(r):
            if ch == '#':
                p.at(x, y, AMBER[4] if y < 3 else AMBER[3])
    p.at(2, 3, (255, 255, 255))
    return p.image()


# ----------------------------------------------------------------------------- row icons (7 x 7, in colour)

def shaded(mask, ramp):
    """A 7 x 7 silhouette lit from the top left: its top / left edge light, its bottom / right edge dark."""
    on = {(x, y) for y, r in enumerate(mask) for x, ch in enumerate(r) if ch == '#'}
    p = Px(7, 7)
    for (x, y) in on:
        lit = ((x - 1, y) not in on) + ((x, y - 1) not in on)
        dark = ((x + 1, y) not in on) + ((x, y + 1) not in on)
        tone = 4 if lit and not dark else 5 if lit else 2 if dark >= 2 else 3 if dark else 4
        p.at(x, y, ramp[tone])
    return p.image()


def _row_icons():
    """(name, image) of the stat icons: the HUD's own icons where it has one, the rest drawn here alike."""
    from gen_carrier import ICON_ART, icon as carrier_icon, arrow  # noqa: F401
    from gen_bars import ICONS7, icon as bar_icon
    from gen_gui_chrome import SIGILS
    from px_art import AMBER, CRIMSON, ROSE, STEEL
    bars = {name: bar_icon(art, colours, 7) for name, art, colours in ICONS7}
    sword = ['.....##', '....###', '...###.', '#.###..', '.###...', '.##....', '#.#....']
    return [
        ('damage', shaded(sword, STEEL)),
        ('defense', carrier_icon('shield')),
        ('health', carrier_icon('heart')),
        ('crit', carrier_icon('star')),
        ('crit_damage', shaded(SIGILS['starfive'], CRIMSON)),
        ('attack_spread', shaded(SIGILS['claw'], ROSE)),
        ('speed', shaded(SIGILS['bolt'], AMBER)),
        ('mining', bars['pick']),
        ('fortune', bars['crystal']),
        ('spread', bars['leaf']),
        ('harvest', bars['wheat']),
        ('fish_speed', bars['bobber']),
        ('fish_catch', bars['fish']),
        ('catch', bars['paw']),
        ('coins', carrier_icon('coin')),
        ('shards', carrier_icon('shard')),
        ('area', bars['compass']),
        ('weather', carrier_icon('cloud')),
        ('pet', bars['paw']),
        ('players', people()),
        ('island', bars['house']),
        ('quarry', bars['mill']),
        ('ping', ping(4)),
    ]


TAB_ICONS = ('damage', 'defense', 'health', 'crit', 'crit_damage', 'attack_spread', 'speed', 'mining', 'fortune',
             'spread', 'harvest', 'fish_speed', 'fish_catch', 'catch', 'coins', 'shards', 'area', 'weather', 'pet',
             'players', 'island', 'quarry', 'ping')


def rule():
    """The section ornament: a gold hairline fading out to both sides with a violet gem in the middle."""
    p = Px(RULE_W, 7)
    mid = RULE_W // 2
    for x in range(RULE_W):
        t = abs(x - mid + 0.5) / mid
        if abs(x - mid + 0.5) < 4:
            continue
        a = int(255 * max(0.0, 1.0 - t) ** 0.8)
        if a > 25:
            p.at(x, 3, GOLD[4] if t < 0.5 else GOLD[3], a)
    g = gem()
    gp = g.load()
    for y in range(7):
        for x in range(5):
            if gp[x, y][3]:
                p.at(mid - 3 + x, y, gp[x, y][:3])
    return p.image()


# ----------------------------------------------------------------------------- lettering

def letters(pad_top, pad_bottom):
    """16 x 6 cells (U+0020..007F) of the 5x7 caps: white core with a soft vertical sheen, no baked shadow
    (the tab list draws its own drop shadow); ``pad_top`` / ``pad_bottom`` empty rows place it on the line."""
    font = dict(BIG)
    font.update(BIG_EXTRA)
    font[':'] = [".", "#", ".", ".", ".", "#", "."]
    font['/'] = ["....#", "...#.", "...#.", "..#..", ".#...", ".#...", "#...."]
    cw = max(len(r[0]) for r in font.values())
    ch = pad_top + 7 + pad_bottom
    im = Image.new('RGBA', (16 * cw, 6 * ch), (0, 0, 0, 0))
    px = im.load()
    shades = [255, 255, 246, 236, 226, 214, 204]
    for code in range(0x21, 0x80):
        c = chr(code)
        if c not in font:
            continue
        cx, cy = ((code - 0x20) % 16) * cw, ((code - 0x20) // 16) * ch + pad_top
        for y, r in enumerate(font[c]):
            for x, v in enumerate(r):
                if v == '#':
                    s = shades[y]
                    px[cx + x, cy + y] = (s, s, min(255, s + 8), 255)
    cps = [code if (chr(code) in font and chr(code) != ' ') else 0 for code in range(0x20, 0x80)]
    return im, ch, cps, font


def rows_of(cps, cols):
    return [''.join(chr(c) for c in cps[i:i + cols]) for i in range(0, len(cps), cols)]


def place(line, top, height):
    """(pad_top, pad_bottom, ascent) that put a ``height`` px glyph's top at ``top`` px under the block's top,
    riding on 0-based ``line``."""
    d = top - line * LINE
    if d >= 0:
        return d, 0, 7 if height + d >= 7 else height + d
    return 0, -d, height - d


def spaces():
    adv = {}
    for bit in range(8):
        adv[chr(NEG_SPACE + bit)] = -(1 << bit)
        adv[chr(POS_SPACE + bit)] = 1 << bit
    return {'type': 'space', 'advances': adv}


def bitmap(name, im, cp, ascent, height=None):
    im.save(out(*TEX, name + '.png'))
    return {'type': 'bitmap', 'file': REF + name + '.png', 'ascent': ascent,
            'height': height if height is not None else im.height, 'chars': [chr(cp)]}


def letter_font(name, line, top, extra=()):
    pad_top, pad_bottom, ascent = place(line, top, 7)
    im, ch, cps, font = letters(pad_top, pad_bottom)
    assert ascent <= ch, (name, ascent, ch)
    im.save(out(*TEX, name + '.png'))
    prov = [{'type': 'space', 'advances': {' ': 4}},
            {'type': 'bitmap', 'file': REF + name + '.png', 'ascent': ascent, 'height': ch,
             'chars': rows_of(cps, 16)}]
    for glyph_name, glyph, cp in extra:
        # icons share the letters' line: same top, their own rows padded like the letters
        h = glyph.height
        g_top, g_bottom, g_ascent = place(line, top, h)
        canvas = Image.new('RGBA', (glyph.width, g_top + h + g_bottom), (0, 0, 0, 0))
        canvas.alpha_composite(glyph, (0, g_top))
        prov.append(bitmap(glyph_name, canvas, cp, g_ascent))
    with open(out('assets', 'aetherion', 'font', name + '.json'), 'w', encoding='utf-8', newline='\n') as f:
        json.dump({'providers': prov}, f, indent=1, ensure_ascii=True)
    return font


def main():
    preview = sys.argv[1] if len(sys.argv) > 1 else None
    head = head_plate()
    foot = foot_plate()
    halves = wordmark()
    prov = [spaces(),
            bitmap('head', head, CP_HEAD, 7),
            bitmap('foot', foot, CP_FOOT, 7)]
    word_ascent = 7 - (WORD_TOP - WORD_LINE * LINE)
    assert word_ascent <= WORD_H
    for i, half in enumerate(halves):
        prov.append(bitmap('word_%d' % i, half, CP_WORD[i], word_ascent, WORD_H))
    with open(out('assets', 'aetherion', 'font', 'tab.json'), 'w', encoding='utf-8', newline='\n') as f:
        json.dump({'providers': prov}, f, indent=1, ensure_ascii=True)
    # the advances TabFrame.java counts on
    assert mc_advance(head, head.height) == HEAD_W + 1
    assert mc_advance(foot, foot.height) == FOOT_W + 1
    for half in halves:
        assert mc_advance(half, WORD_H) == WORD_W // 2 + 1, mc_advance(half, WORD_H)

    letter_font('tab_name', NAME_LINE, NAME_TOP)
    icons = [('icon_people', people(), CP_PEOPLE), ('icon_gem', gem(), CP_GEM)]
    icons += [('icon_ping_%d' % k, ping(k + 1), CP_PING + k) for k in range(4)]
    letter_font('tab_stat', STAT_LINE, STAT_TOP, icons)
    rows = dict(_row_icons())
    assert tuple(rows) == TAB_ICONS
    extra = [('row_gem', gem(), CP_ROW_GEM), ('row_rule', rule(), CP_ROW_RULE)]
    extra += [('row_' + name, rows[name], CP_ROW_ICON + i) for i, name in enumerate(TAB_ICONS)]
    letter_font('tab_row', 0, 0, extra)
    print('tab art: head %dx%d, wordmark %dx%d, foot %dx%d' % (HEAD_W, HEAD_H, WORD_W, WORD_H, FOOT_W, FOOT_H))
    if preview:
        import tab_preview
        tab_preview.render(preview)


if __name__ == '__main__':
    main()
