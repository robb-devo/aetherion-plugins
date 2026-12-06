#!/usr/bin/env python3
"""A mock-up of the tab list as the 1.21.1 client lays it out (PlayerTabOverlay), for checking gen_tab_art.py's art.

    python tab_preview.py <dir> [background.png]

Reads the fonts the generator wrote and draws header and footer the way the client does: every line centred on
its own, 9 px per line, a 25 % drop shadow one pixel down-right under every glyph, and the row fills as the pack's
rendertype_gui shader leaves them (no frame, the rows in violet glass). Player names are a stand-in lettering (no
vanilla font here). Writes tab_preview.png at GUI scale 3; with TAB_LAYOUT=1 a game server's 80-slot list with
the row font (tab_row) instead of the hub's few players.
"""
import json
import os
import sys

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.join(HERE, '..', 'resourcepack', 'assets')
SCALE = 3
GUI_W, GUI_H = 640, 360


class Font:
    def __init__(self, name):
        self.glyphs = {}
        with open(os.path.join(PACK, 'aetherion', 'font', name + '.json'), encoding='utf-8') as f:
            providers = json.load(f)['providers']
        for p in providers:
            if p['type'] == 'space':
                for ch, adv in p['advances'].items():
                    self.glyphs[ch] = (None, adv, 0, 0)
                continue
            ns, path = p['file'].split(':', 1)
            im = Image.open(os.path.join(PACK, ns, 'textures', path)).convert('RGBA')
            rows = p['chars']
            cw, ch = im.width // len(rows[0]), im.height // len(rows)
            scale = p['height'] / ch
            for r, row in enumerate(rows):
                for c, cp in enumerate(row):
                    if cp == '\0':
                        continue
                    cell = im.crop((c * cw, r * ch, (c + 1) * cw, (r + 1) * ch))
                    alpha = cell.split()[3]
                    box = alpha.getbbox()
                    actual = 0 if box is None else box[2]
                    adv = int(0.5 + actual * scale) + 1
                    if scale != 1:
                        cell = cell.resize((max(1, round(cw * scale * SCALE)), max(1, round(ch * scale * SCALE))),
                                           Image.LANCZOS)
                    else:
                        cell = cell.resize((cw * SCALE, ch * SCALE), Image.NEAREST)
                    self.glyphs[cp] = (cell, adv, p['ascent'], scale)

    def width(self, text):
        return sum(self.glyphs.get(c, (None, 0, 0, 0))[1] for c in text)


def tinted(im, rgb, k=1.0):
    r, g, b, a = im.split()
    r = r.point(lambda v: int(v * rgb[0] / 255 * k))
    g = g.point(lambda v: int(v * rgb[1] / 255 * k))
    b = b.point(lambda v: int(v * rgb[2] / 255 * k))
    a = a.point(lambda v: 0 if v < 26 else v)
    return Image.merge('RGBA', (r, g, b, a))


def draw_line(canvas, runs, centre, y):
    """runs = [(font, text, rgb)]; centred on ``centre`` like the client; glyph top = y + 7 - ascent."""
    w = sum(f.width(t) for f, t, _ in runs)
    x = centre - w // 2
    for shadow in (True, False):
        cx = x
        for f, t, rgb in runs:
            for c in t:
                im, adv, ascent, _ = f.glyphs.get(c, (None, 0, 0, 0))
                if im is not None:
                    gx, gy = cx + (1 if shadow else 0), y + 7 - ascent + (1 if shadow else 0)
                    canvas.alpha_composite(tinted(im, rgb, 0.25 if shadow else 1.0), (gx * SCALE, gy * SCALE))
                cx += adv
    return w


ROW_GLASS = (24, 19, 36, 150)   # rendertype_gui.vsh


def vanilla(canvas, x, y, text, rgb):
    """Stand-in for the vanilla font (7 px caps), shadow included; returns the advance."""
    dd = ImageDraw.Draw(canvas)
    dd.text(((x + 1) * SCALE, (y + 1) * SCALE - 2), text, fill=tuple(int(v * 0.25) for v in rgb) + (255,),
            font_size=8 * SCALE)
    dd.text((x * SCALE, y * SCALE - 2), text, fill=tuple(rgb) + (255,), font_size=8 * SCALE)
    return int(dd.textlength(text, font_size=8 * SCALE) / SCALE) + 1


def runs_width(runs):
    w = 0
    for f, t, _ in runs:
        w += f.width(t) if f is not None else int(ImageDraw.Draw(Image.new('RGBA', (1, 1))).textlength(
            t, font_size=8 * SCALE) / SCALE) + 1
    return w


def draw_runs(canvas, runs, x, y):
    for f, t, rgb in runs:
        if f is None:
            x += vanilla(canvas, x, y, t, rgb)
            continue
        for shadow in (True, False):
            cx = x
            for c in t:
                im, adv, ascent, _ = f.glyphs.get(c, (None, 0, 0, 0))
                if im is not None:
                    gx, gy = cx + (1 if shadow else 0), y + 7 - ascent + (1 if shadow else 0)
                    canvas.alpha_composite(tinted(im, rgb, 0.25 if shadow else 1.0), (gx * SCALE, gy * SCALE))
                cx += adv
        x = cx


def layout_slots():
    """The realm's default layout (slot -> runs) as patch_tab_style.py writes it, players in 24..40."""
    sys.path.insert(0, os.path.join(HERE, '..', '..', 'AetherionPit', 'tools', 'tab'))
    import patch_tab_style as pts
    row = Font('tab_row')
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
        for k, v in demo.items():
            new = new.replace(k, v)
        slots[slot] = pts.preview_runs(new, row)
    for i, p in enumerate(['A3therion', 'Shuminite', 'david679964', 'Niki', 'BBenecraft', 'QaTut01']):
        slots[24 + i] = [(None, p, (255, 255, 255))]
    return slots


def render_layout(canvas, out_dir, header, footer, rows_top):
    slots = layout_slots()
    cols, per = 4, 20
    col_w = max(runs_width(r) for r in slots.values()) + 9 + 13
    total = cols * col_w + (cols - 1) * 5
    cx = GUI_W // 2
    shade = Image.new('RGBA', canvas.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(shade)
    left = cx - total // 2
    for c in range(cols):
        for r in range(per):
            x = left + c * (col_w + 5)
            y = rows_top + r * 9
            d.rectangle([x * SCALE, y * SCALE, (x + col_w) * SCALE - 1, (y + 9) * SCALE - 1], fill=ROW_GLASS)
    canvas.alpha_composite(shade)
    dd = ImageDraw.Draw(canvas)
    for c in range(cols):
        for r in range(per):
            slot = c * per + r + 1
            x = left + c * (col_w + 5)
            y = rows_top + r * 9
            dd.rectangle([x * SCALE, y * SCALE, (x + 8) * SCALE - 1, (y + 8) * SCALE - 1], fill=(64, 58, 80, 255))
            if slot in slots:
                draw_runs(canvas, slots[slot], x + 9, y)
    for i, line in enumerate(header):
        if line:
            draw_line(canvas, line, cx, 10 + i * 9)
    foot_top = rows_top + per * 9 + 1
    for i, line in enumerate(footer):
        if line:
            draw_line(canvas, line, cx, foot_top + i * 9)
    canvas.save(os.path.join(out_dir, 'tab_preview.png'))
    canvas.crop(((cx - total // 2 - 12) * SCALE, 0, (cx + total // 2 + 12) * SCALE,
                 (foot_top + len(footer) * 9 + 8) * SCALE)).save(os.path.join(out_dir, 'tab_preview_crop.png'))


def render(out_dir, background=None):
    tab, name, stat = Font('tab'), Font('tab_name'), Font('tab_stat')
    bg = background or os.path.join('/mnt/project-files', 'Hub2-Spawn.png')
    if os.path.isfile(bg):
        canvas = Image.open(bg).convert('RGBA').resize((GUI_W * SCALE, GUI_H * SCALE))
    else:
        canvas = Image.new('RGBA', (GUI_W * SCALE, GUI_H * SCALE), (96, 128, 170, 255))
    shade = Image.new('RGBA', canvas.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(shade)
    gold, lav, green = (242, 201, 76), (207, 199, 230), (98, 217, 119)
    neg1 = ''
    header = [[(tab, '', (255, 255, 255))], [(tab, '' + neg1 + '', (255, 255, 255))],
              [], [], [], [], [(name, os.environ.get('TAB_NAME', 'HUB'), gold)], [], []]
    stats = [(stat, ' ', (255, 255, 255)), (stat, '12', gold), (stat, ' ONLINE   ', lav),
             (stat, '', (255, 255, 255)), (stat, '    ', green), (stat, '23', gold), (stat, ' MS', lav)]
    footer = [[(tab, '', (255, 255, 255))], stats, []]
    players = ['A3therion', 'Shuminite', 'david679964', 'Niki', 'BBenecraft', 'QaTut01']
    cx = GUI_W // 2
    widths = [sum(f.width(t) for f, t, _ in line) for line in header + footer]
    entry_w = 9 + 13 + 80
    q = max(widths + [entry_w])
    y = 10
    rows_top = y + len(header) * 9 + 1
    rows = len(players)
    if os.environ.get('TAB_LAYOUT'):
        return render_layout(canvas, out_dir, header, footer, rows_top)
    for i in range(rows):
        d.rectangle([(cx - entry_w // 2) * SCALE, (rows_top + i * 9) * SCALE, (cx + entry_w // 2) * SCALE,
                     (rows_top + i * 9 + 9) * SCALE - 1], fill=ROW_GLASS)
    foot_top = rows_top + rows * 9 + 1
    canvas.alpha_composite(shade)
    for i, line in enumerate(header):
        if line:
            draw_line(canvas, line, cx, y + i * 9)
    dd = ImageDraw.Draw(canvas)
    for i, p in enumerate(players):
        ry = rows_top + i * 9
        dd.rectangle([(cx - entry_w // 2) * SCALE, ry * SCALE, (cx - entry_w // 2 + 8) * SCALE - 1,
                      (ry + 8) * SCALE - 1], fill=(120, 90, 60, 255))
        pill = (178, 255, 255) if i == 1 else (255, 85, 85) if i == 0 else None
        x0 = cx - entry_w // 2 + 10
        if pill:
            dd.rectangle([x0 * SCALE, (ry + 1) * SCALE, (x0 + 18) * SCALE, (ry + 7) * SCALE], fill=pill + (255,))
            x0 += 21
        dd.text((x0 * SCALE, ry * SCALE), p, fill=(255, 255, 255, 255), font_size=7 * SCALE)
    for i, line in enumerate(footer):
        if line:
            draw_line(canvas, line, cx, foot_top + i * 9)
    canvas.save(os.path.join(out_dir, 'tab_preview.png'))
    canvas.crop(((cx - q // 2 - 12) * SCALE, 0, (cx + q // 2 + 12) * SCALE, (foot_top + len(footer) * 9 + 8) * SCALE)) \
        .save(os.path.join(out_dir, 'tab_preview_crop.png'))


if __name__ == '__main__':
    render(sys.argv[1], sys.argv[2] if len(sys.argv) > 2 else None)
