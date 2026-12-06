#!/usr/bin/env python3
"""A mock-up of the tab list as the 1.21.1 client lays it out (PlayerTabOverlay), for checking gen_tab_art.py's art.

    python tab_preview.py <dir> [background.png]

Reads the fonts the generator wrote and draws header and footer the way the client does: every line centred on
its own, 9 px per line, a 25 % drop shadow one pixel down-right under every glyph, the dark backing behind header
and footer and the faint one behind each player row. Player names are a stand-in lettering (no vanilla font here).
Writes tab_preview.png at GUI scale 3.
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
    d.rectangle([(cx - q // 2 - 1) * SCALE, (y - 1) * SCALE, (cx + q // 2 + 1) * SCALE, (y + len(header) * 9) * SCALE],
                fill=(0, 0, 0, 128))
    rows_top = y + len(header) * 9 + 1
    rows = len(players)
    d.rectangle([(cx - q // 2 - 1) * SCALE, (rows_top - 1) * SCALE, (cx + q // 2 + 1) * SCALE,
                 (rows_top + rows * 9) * SCALE], fill=(0, 0, 0, 128))
    for i in range(rows):
        d.rectangle([(cx - entry_w // 2) * SCALE, (rows_top + i * 9) * SCALE, (cx + entry_w // 2) * SCALE,
                     (rows_top + i * 9 + 8) * SCALE], fill=(255, 255, 255, 32))
    foot_top = rows_top + rows * 9 + 1
    d.rectangle([(cx - q // 2 - 1) * SCALE, (foot_top - 1) * SCALE, (cx + q // 2 + 1) * SCALE,
                 (foot_top + len(footer) * 9) * SCALE], fill=(0, 0, 0, 128))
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
