#!/usr/bin/env python3
"""The tab list's own art (2026-12-06, Robb: "visuell extrem gepolished, nicht einfach nur Text, gern echte Textur").

    python gen_tab_art.py [preview_dir]

Core's TabFrame (de.aetherion.core.tab.TabFrame) sends every player the tab list's header and footer as text in
these fonts; the client centres every line on its own, so a picture and the text over it only have to share a line
grid (9 GUI px per line) and the middle. The plate itself is no picture any more (2026-12-13, Robb: every row looked
like a strip of its own): the pack's rendertype_gui shader turns the overlay's three frame fills into ONE panel in
the HUD's ink and brass, rows without fills (write_shader below writes it). The text only carries what sits on it:

  header  line 0             the LULLVANE wordmark (gen_brand.py, whole-number scale)
          line NAME_LINE     the server's name in the 5x7 menu lettering between two brass rules
          last line          a transparent glyph HEAD_W wide (the panel's least width) with the gem on the groove
  footer  line 0             players online and ping, icons and 5x7 lettering
          line 1             air and the panel's foot

Fonts (assets/aetherion/font/):
  tab.json       the wordmark and the header's width glyph; U+F801.. / U+F821.. the usual power-of-two spaces
  tab_name.json  ASCII in 5x7 lettering plus the two rules, placed for header line NAME_LINE (the server's name)
  tab_stat.json  ASCII in 5x7 lettering plus the footer icons, placed for footer line 0
  tab_row.json   the player list's own rows (2026-12-06, round 3): ASCII in 5x7 lettering for the headings, the
                 7 x 7 stat icons (TAB_ICONS, U+E020..), the heading gem and the section ornament; every glyph
                 sits on the row's text line (top = the row's top)
A glyph's top is the line's top + 7 - ascent, and Minecraft wants ascent <= height: a glyph is raised with empty
rows under it and lowered with empty rows over it. Every number here is mirrored in TabFrame.java.

The wordmark is hand-set pixel work from gen_brand.py (the old one was cut from an AI-made logo).
"""
import json
import os
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
# ink and brass, the HUD's palette (UI pass 2026-12-12: the tab list is of the Journal's family, no lilac stone)
from gen_carrier import BODY, OUT, RIM_HI, RIM_LO, RIM_MID  # noqa: E402
from gen_gui_chrome import FONT as BIG  # noqa: E402  5x7 caps of the menu titles
from gen_carrier import BIG_EXTRA  # noqa: E402  digits and marks for the 5x7 lettering
from px_art import AMBER, GOLD, Px, mc_advance  # noqa: E402

PACK = os.path.join(HERE, '..', 'resourcepack')
TEX = ('assets', 'aetherion', 'textures', 'font', 'tab')
REF = 'aetherion:font/tab/'

# ----------------------------------------------------------------------------- layout (mirrored in TabFrame.java)

LINE = 9
HEAD_W = 252                     # the panel's least width (the list can make it wider)
WORD_TOP = 7                     # px under the header's first line top (the panel's rim takes the first three)
NAME_GAP = 6                     # px between the wordmark and the server's name
NAME_AIR = 8                     # least px between the name and the groove
RULE_W = 24                      # the brass rules either side of the name
FOOT_LINES = 2
STAT_LINE = 0
STAT_TOP = 5
OVERLAY_TOP = 10                 # PlayerTabOverlay draws its first header line at GUI y 10, its fill from y 9
GROOVE_INSET = 6                 # the groove under the header / over the footer stops this far from the sides

CP_HEAD = 0xE000                 # the header's last line: HEAD_W wide, the gem on the groove
CP_WORD = 0xE001
CP_PEOPLE = 0xE010
CP_PING = 0xE011                 # + 0..3: one to four lit bars
CP_GEM = 0xE015
CP_RULE_L, CP_RULE_R = 0xE0A0, 0xE0A1    # in tab_name.json
NEG_SPACE, POS_SPACE = 0xF801, 0xF821
# tab_row.json (mirrored in AetherionPit/tools/tab/patch_tab_style.py)
CP_ROW_GEM = 0xE01F
CP_ROW_ICON = 0xE020             # + index in TAB_ICONS
CP_ROW_RULE = 0xE03F
ROW_RULE_W = 44

BODY_A = 236                     # the panel body: the world shows through a hair, as under the HUD


def head_layout(word_h):
    """(name_top, head_lines) for a wordmark ``word_h`` GUI px tall: the name under it, the groove (on the fill's
    third and second rows from the bottom) at least NAME_AIR under the name."""
    name_top = WORD_TOP + word_h + NAME_GAP
    name_bottom = OVERLAY_TOP + name_top + 7          # GUI y of the first row under the name
    lines = 1
    while OVERLAY_TOP + lines * LINE - 3 < name_bottom + NAME_AIR:
        lines += 1
    return name_top, lines


def out(*parts):
    path = os.path.join(PACK, *parts)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    return path


# ----------------------------------------------------------------------------- the panel (pack shader)

PANEL = {
    'OUT': OUT, 'RIM_HI': RIM_HI, 'RIM_MID': RIM_MID, 'RIM_LO': RIM_LO, 'BODY': BODY,
    'GROOVE_DARK': OUT, 'GROOVE_LIT': RIM_MID,
}
PANEL_ALPHA = {'BODY': BODY_A}


def panel_colour(name):
    c = PANEL[name]
    return tuple(c) + (PANEL_ALPHA.get(name, 255),)


def panel_pixel(lx, ty, w, h, top, head_lines):
    """The colour (r, g, b, a) the fragment shader gives GUI pixel (lx, ty) of a frame fill w x h whose top is at GUI
    y ``top``; rendertype_gui.fsh's tabPanel line for line (tab_preview.py draws with this)."""
    head_top = OVERLAY_TOP - 1
    list_top = OVERLAY_TOP + head_lines * LINE
    head = top < head_top + 0.5
    lst = abs(top - list_top) < 0.5
    foot = not head and not lst
    rx, by = w - 1 - lx, h - 1 - ty
    ex = min(lx, rx)
    ey = ty if head else (by if foot else 10 ** 4)
    e = min(ex, ey, ex + ey - 2)
    if e < 0:
        return (0, 0, 0, 0)
    if e < 1:
        return panel_colour('OUT')
    if e < 2:
        lit = head if ey < ex else lx <= rx
        return panel_colour('RIM_HI' if lit else 'RIM_MID')
    if e < 3:
        return panel_colour('RIM_LO')
    if ex >= GROOVE_INSET:
        if (head and by == 3) or (foot and ty == 2):
            return panel_colour('GROOVE_DARK')
        if (head and by == 2) or (foot and ty == 3):
            return panel_colour('GROOVE_LIT')
    return panel_colour('BODY')


FSH = os.path.join(PACK, 'assets', 'minecraft', 'shaders', 'core', 'rendertype_gui.fsh')
FSH_TEMPLATE = os.path.join(HERE, 'tab_panel.fsh.txt')


def write_shader(head_lines):
    def vec(name):
        r, g, b, a = panel_colour(name)
        return 'vec4(%d.0, %d.0, %d.0, %d.0) / 255.0' % (r, g, b, a)
    with open(FSH_TEMPLATE, encoding='utf-8') as f:
        src = f.read()
    values = {k: vec(k) for k in PANEL}
    values.update(HEAD_TOP='%d.0' % (OVERLAY_TOP - 1), LIST_TOP='%d.0' % (OVERLAY_TOP + head_lines * LINE),
                  HEAD_LINES=str(head_lines), GROOVE_INSET='%d.0' % GROOVE_INSET)
    with open(FSH, 'w', encoding='utf-8', newline='\n') as f:
        f.write(src % values)


# ----------------------------------------------------------------------------- the header's pictures

def head_glyph(head_lines):
    """HEAD_W wide and transparent but for the gem, which sits on the groove: the header's last line."""
    p = Px(HEAD_W, 7)
    g = gem().load()
    for y in range(7):
        for x in range(5):
            if g[x, y][3]:
                p.at(HEAD_W // 2 - 2 + x, y, g[x, y][:3])
    p.at(0, 3, (0, 0, 0), 1)
    p.pin_advance()
    return p.image()


def name_rule(left):
    """A brass hairline with a stud at its outer end, on the caps' middle row."""
    p = Px(RULE_W, 7)
    for x in range(RULE_W):
        p.at(x, 3, RIM_HI)
    stud = 0 if left else RULE_W - 1
    for dy in (-1, 0, 1):
        p.at(stud, 3 + dy, GOLD[4] if dy < 0 else GOLD[3] if dy == 0 else GOLD[2])
    return p.image()


def wordmark():
    import gen_brand
    return gen_brand.wordmark()


def word_scale():
    """GUI px per texel of the wordmark (whole numbers only: pixel art)."""
    import gen_brand
    return gen_brand.tab_scale()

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
    p = Px(ROW_RULE_W, 7)
    mid = ROW_RULE_W // 2
    for x in range(ROW_RULE_W):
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
    word = wordmark()
    word_h = word.height * word_scale()
    name_top, head_lines = head_layout(word_h)
    prov = [spaces()]
    # the gem's middle row on the groove's dark row: GUI y OVERLAY_TOP + 9 * head_lines - 4
    gem_top = 9 * head_lines - 4 - 3                    # px under the header's first line top
    g_pad_top, g_pad_bottom, g_ascent = place(head_lines - 1, gem_top, 7)
    head = head_glyph(head_lines)
    canvas = Image.new('RGBA', (head.width, g_pad_top + 7 + g_pad_bottom), (0, 0, 0, 0))
    canvas.alpha_composite(head, (0, g_pad_top))
    prov.append(bitmap('head', canvas, CP_HEAD, g_ascent))
    w_ascent = 7 - WORD_TOP
    assert -word_h < w_ascent <= word_h
    prov.append(bitmap('word', word, CP_WORD, w_ascent, word_h))
    with open(out('assets', 'aetherion', 'font', 'tab.json'), 'w', encoding='utf-8', newline='\n') as f:
        json.dump({'providers': prov}, f, indent=1, ensure_ascii=True)
    # the advances TabFrame.java counts on
    assert mc_advance(canvas, canvas.height) == HEAD_W + 1, mc_advance(canvas, canvas.height)
    write_shader(head_lines)

    rules = [('rule_l', name_rule(True), CP_RULE_L), ('rule_r', name_rule(False), CP_RULE_R)]
    letter_font('tab_name', name_top // LINE, name_top, rules)
    icons = [('icon_people', people(), CP_PEOPLE), ('icon_gem', gem(), CP_GEM)]
    icons += [('icon_ping_%d' % k, ping(k + 1), CP_PING + k) for k in range(4)]
    letter_font('tab_stat', STAT_LINE, STAT_TOP, icons)
    rows = dict(_row_icons())
    assert tuple(rows) == TAB_ICONS
    extra = [('row_gem', gem(), CP_ROW_GEM), ('row_rule', rule(), CP_ROW_RULE)]
    extra += [('row_' + name, rows[name], CP_ROW_ICON + i) for i, name in enumerate(TAB_ICONS)]
    letter_font('tab_row', 0, 0, extra)
    print('tab art: wordmark %dx%d GUI px, header %d lines, name on line %d, panel at least %d wide'
          % (word.width * word_scale(), word_h, head_lines, name_top // LINE, HEAD_W))
    if preview:
        import tab_preview
        tab_preview.render(preview)


if __name__ == '__main__':
    main()
