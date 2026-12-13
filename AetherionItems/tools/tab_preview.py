#!/usr/bin/env python3
"""The tab list as the 1.21.1 client draws it (PlayerTabOverlay) with the pack's fonts and panel shader, no client.

    python tab_preview.py <out_dir> [--fonts vanilla-fonts.zip] [--background picture.png] [--name HUB]
                          [--layout] [--gui 3]

Writes tab_preview.png (the whole screen) and tab_preview_crop.png (the panel). ``--layout`` draws a game server's
80-slot TAB layout (AetherionPit/tools/tab/patch_tab_style.py SAMPLE_REALM, restyled) instead of the hub's players.

What is mirrored
  the overlay: rows per column (at most 20), column width from the widest name (+ 9 for the face, + 13), columns
               5 apart, the header's fill from y 9, one line every 9 px, one pixel between header, list and footer;
               every line centred on its own; text with the 25 % drop shadow one pixel down-right; the face 8 x 8,
               the ping icon 11 from the row's right end.
  the pack:    the three frame fills through gen_tab_art.panel_pixel (rendertype_gui.fsh line for line), rows
               without fill; header and footer as TabFrame.java writes them.
Fonts come from AetherionItems/resourcepack plus a zip with the vanilla 1.21.1 font files (assets/minecraft/font/
*.json, font/include/*.json, textures/font/*.png; the client jar works too, or raw.githubusercontent.com/
InventivetalentDev/minecraft-assets/1.21.1). Faces are stand-ins (a flat skin tone, a dark square for TAB's slots).
"""
import argparse
import os
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import gen_tab_art as art  # noqa: E402
from render_title import Fonts, tint  # noqa: E402

GUI_W, GUI_H = 640, 360
DEFAULT = 'minecraft:default'
GOLD, PAPER, WHITE, GREEN = 0xF2C94C, 0xF6E3B4, 0xFFFFFF, 0x62D977


def rgb_int(rgb):
    return (rgb[0] << 16) | (rgb[1] << 8) | rgb[2]


class Painter:
    def __init__(self, fonts, scale, canvas):
        self.fonts, self.k, self.canvas = fonts, scale, canvas

    def width(self, runs):
        return sum(self.fonts.glyph(f, c)[0] for f, t, _ in runs for c in t)

    def draw(self, runs, x, y):
        """Text at GUI (x, y) with the vanilla drop shadow; a glyph's top at y + 7 - ascent."""
        for shadow in (True, False):
            cx = x
            for font, text, colour in runs:
                for ch in text:
                    adv, img, ascent = self.fonts.glyph(font, ch)
                    if img is not None:
                        c = colour
                        if shadow:
                            c = ((colour >> 16 & 255) // 4 << 16) | ((colour >> 8 & 255) // 4 << 8) | (colour & 255) // 4
                        g = tint(img, c).resize((img.width * self.k, img.height * self.k), Image.NEAREST)
                        off = 1 if shadow else 0
                        self.canvas.alpha_composite(g, ((cx + off) * self.k, (y + 7 - ascent + off) * self.k))
                    cx += adv
        return x

    def panel(self, x0, y0, x1, y1, head_lines):
        """One frame fill (fill(x0, y0, x1, y1, 0x80000000)) as the pack's fragment shader draws it."""
        w, h = x1 - x0, y1 - y0
        im = Image.new('RGBA', (w, h))
        px = im.load()
        for ty in range(h):
            for lx in range(w):
                px[lx, ty] = art.panel_pixel(lx, ty, w, h, y0, head_lines)
        self.canvas.alpha_composite(im.resize((w * self.k, h * self.k), Image.NEAREST), (x0 * self.k, y0 * self.k))

    def rect(self, x0, y0, x1, y1, rgba):
        im = Image.new('RGBA', ((x1 - x0) * self.k, (y1 - y0) * self.k), rgba)
        self.canvas.alpha_composite(im, (x0 * self.k, y0 * self.k))

    def sprite(self, img, x, y):
        self.canvas.alpha_composite(img.resize((img.width * self.k, img.height * self.k), Image.NEAREST),
                                    (x * self.k, y * self.k))


def head_lines_and_name():
    word = art.wordmark()
    name_top, lines = art.head_layout(word.height * art.word_scale())
    return lines, name_top // art.LINE


def header(name):
    """TabFrame.buildHeader as runs per line."""
    lines, name_line = head_lines_and_name()
    out = []
    for i in range(lines):
        if i == 0:
            out.append([('aetherion:tab', chr(art.CP_WORD), WHITE)])
        elif i == name_line and name:
            out.append([('aetherion:tab_name', chr(art.CP_RULE_L) + ' ', WHITE), ('aetherion:tab_name', name, GOLD),
                        ('aetherion:tab_name', ' ' + chr(art.CP_RULE_R), WHITE)])
        elif i == lines - 1:
            out.append([('aetherion:tab', chr(art.CP_HEAD), WHITE)])
        else:
            out.append([(DEFAULT, ' ', WHITE)])
    return out


def footer(online, ping):
    """TabFrame.buildFooter as runs per line."""
    stat = 'aetherion:tab_stat'
    bars = 4 if ping <= 60 else 3 if ping <= 120 else 2 if ping <= 250 else 1
    stats = [(stat, chr(art.CP_PEOPLE) + ' ', WHITE), (stat, str(online), GOLD), (stat, ' ONLINE   ', PAPER),
             (stat, chr(art.CP_GEM), WHITE), (stat, '   ' + chr(art.CP_PING + bars - 1) + ' ', GREEN),
             (stat, str(ping), GOLD), (stat, ' MS', PAPER)]
    return [stats] + [[(DEFAULT, ' ', WHITE)]] * (art.FOOT_LINES - 1)


PLAYERS = [('A3therion', (214, 64, 64)), ('Shuminite', (120, 220, 230)), ('david679964', None), ('Niki', None),
           ('BBenecraft', None), ('QaTut01', None)]
SKIN = [(196, 140, 100), (120, 84, 60), (230, 190, 150), (90, 70, 60), (170, 120, 80), (210, 170, 120)]


def entries(layout):
    """[(runs, face, is_player)] in slot order."""
    if not layout:
        out = []
        for i, (name, pill) in enumerate(PLAYERS):
            runs = [(DEFAULT, name, WHITE)]
            out.append((runs, SKIN[i % len(SKIN)], True, pill))
        return out
    sys.path.insert(0, os.path.join(HERE, '..', '..', 'AetherionPit', 'tools', 'tab'))
    import patch_tab_style as pts
    demo = {'%aetherion_damage%': '182', '%aetherion_defense%': '96', '%aetherion_health%': '340',
            '%aetherion_crit_chance%': '18', '%aetherion_crit_damage%': '64', '%aetherion_attack_spread%': '12',
            '%aetherion_speed%': '110', '%aetherion_mining_power%': '45', '%aetherion_fortune%': '120',
            '%aetherion_spread%': '8', '%aetherion_harvest%': '30', '%aetherion_fishing_speed%': '15',
            '%aetherion_fishing_catch%': '22', '%aetherion_catch_rate%': '9', '%aetherion_coins%': '12,480',
            '%aetherion_shards%': '35', '%aetherion_area%': 'Harbour', '%aetherion_weather%': 'Clear',
            '%aethermobs_pet_name%': 'Ember Fox', '%online%': '6', '%aetherion_level_title%': '&eWanderer',
            '%aetherion_level_colored%': '&e12'}
    slots = {}
    for slot, text in pts.SAMPLE_REALM:
        new = pts.restyle_slot(text)
        if new is None:
            continue
        new = pts.restyle_slot(new)
        for k, v in demo.items():
            new = new.replace(k, v)
        runs = [(f if f else DEFAULT, t, rgb_int(c)) for f, t, c in pts.preview_runs(new, 'aetherion:tab_row')]
        slots[slot] = runs
    for i, (name, _pill) in enumerate(PLAYERS):
        slots[24 + i] = [(DEFAULT, name, WHITE)]
    out = []
    for slot in range(1, 81):
        if 24 <= slot < 24 + len(PLAYERS):
            out.append((slots[slot], SKIN[(slot - 24) % len(SKIN)], True, None))
        else:
            out.append((slots.get(slot, [(DEFAULT, '', WHITE)]), (36, 30, 26), False, None))
    return out


def render(out_dir, fonts_zip=None, background=None, name='HUB', layout=False, scale=3):
    fonts_zip = fonts_zip or os.environ.get('LV_VANILLA_FONTS', '/tmp/vanilla-font.zip')
    fonts = Fonts(fonts_zip)
    bg = background or '/mnt/project-files/Hub2-Spawn.png'
    if os.path.isfile(bg):
        canvas = Image.open(bg).convert('RGBA').resize((GUI_W * scale, GUI_H * scale))
    else:
        canvas = Image.new('RGBA', (GUI_W * scale, GUI_H * scale), (96, 128, 170, 255))
    p = Painter(fonts, scale, canvas)
    head_lines, _ = head_lines_and_name()
    head, foot = header(name), footer(12, 23)
    rows = entries(layout)
    names_w = max(p.width(r) + (18 if pill else 0) for r, _, _, pill in rows)
    n_all = len(rows)
    m, n = n_all, 1
    while m > 20:
        n += 1
        m = (n_all + n - 1) // n
    col = min(n * (9 + names_w + 13), GUI_W - 50) // n
    left = GUI_W // 2 - (col * n + (n - 1) * 5) // 2
    s = col * n + (n - 1) * 5
    for line in head + foot:
        s = max(s, p.width(line))
    r = 10
    p.panel(GUI_W // 2 - s // 2 - 1, r - 1, GUI_W // 2 + s // 2 + 1, r + len(head) * 9, head_lines)
    for line in head:
        p.draw(line, GUI_W // 2 - p.width(line) // 2, r)
        r += 9
    r += 1
    p.panel(GUI_W // 2 - s // 2 - 1, r - 1, GUI_W // 2 + s // 2 + 1, r + m * 9, head_lines)
    ping = Image.open(fonts.jar.open('assets/minecraft/textures/gui/sprites/icon/ping_5.png')).convert('RGBA') \
        if 'assets/minecraft/textures/gui/sprites/icon/ping_5.png' in fonts.jar.namelist() else None
    for i, (runs, face, player, pill) in enumerate(rows):
        cx = left + (i // m) * (col + 5)
        cy = r + (i % m) * 9
        x = cx
        p.rect(x, cy, x + 8, cy + 8, tuple(face) + (255,))
        if player:
            p.rect(x + 2, cy + 3, x + 3, cy + 4, (40, 30, 30, 255))
            p.rect(x + 5, cy + 3, x + 6, cy + 4, (40, 30, 30, 255))
        x += 9
        if pill:
            p.rect(x, cy + 1, x + 16, cy + 7, tuple(pill) + (255,))
            x += 18
        p.draw(runs, x, cy)
        if player and ping is not None:
            p.sprite(ping, cx + col - 11, cy)
    r += m * 9 + 1
    p.panel(GUI_W // 2 - s // 2 - 1, r - 1, GUI_W // 2 + s // 2 + 1, r + len(foot) * 9, head_lines)
    for line in foot:
        p.draw(line, GUI_W // 2 - p.width(line) // 2, r)
        r += 9
    os.makedirs(out_dir, exist_ok=True)
    canvas.save(os.path.join(out_dir, 'tab_preview.png'))
    pad = 10
    canvas.crop(((GUI_W // 2 - s // 2 - pad) * scale, 0, (GUI_W // 2 + s // 2 + pad) * scale, (r + pad) * scale)) \
        .save(os.path.join(out_dir, 'tab_preview_crop.png'))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('out_dir')
    ap.add_argument('--fonts')
    ap.add_argument('--background')
    ap.add_argument('--name', default='HUB')
    ap.add_argument('--layout', action='store_true')
    ap.add_argument('--gui', type=int, default=3)
    a = ap.parse_args()
    render(a.out_dir, a.fonts, a.background, a.name, a.layout, a.gui)


if __name__ == '__main__':
    main()
