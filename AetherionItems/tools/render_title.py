#!/usr/bin/env python3
"""Renders inventory titles the way the 1.21.1 client lays them out, for checking menu art without a game client.

    python render_title.py <samples.txt> <out_dir> [vanilla 1.21.1 client jar] [seconds,seconds,...]

samples.txt: one title per line, ``<name> <rows> <layout>\\t<adventure JSON>`` (ManagerChromeTest.samples writes it
with -Djournal.samples=<file>); <layout> is one word per row joined by '/', letters as in JournalPage.Leaf.layout,
and only places a stand-in item where a real menu would show one. Fonts come from AetherionItems/resourcepack plus
the vanilla jar; minecraft:default gets the kit reference the served pack adds (build_served_pack.py).

Layout rules mirrored from the client: a bitmap glyph's advance is its last non-empty column + 1 (scaled to the
provider's height) + 1; its top sits at title y + 7 - ascent, the title at GUI (8, 6); container titles have no
shadow. Items are drawn above the title, so the stand-ins go on last.

The skill pages' moving glyphs (tools/tree_anim.py) and the Journal's (tools/journal_anim.py) are drawn the way the text shader draws them, at 60 s after their
page was sent (everything has settled). With a list of seconds, every title is drawn once per time instead
(``<name>@<milliseconds>.png``) and all of them side by side (``<name>@strip.png``).
"""
import io
import json
import os
import sys
import zipfile

from PIL import Image

import journal_anim
import tree_anim

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.normpath(os.path.join(HERE, '..', 'resourcepack'))
DEFAULT_JAR = os.path.expandvars(r'%APPDATA%\ModrinthApp\meta\versions\1.21.1-0.19.5\1.21.1-0.19.5.jar')
NAMED = {
    'black': 0x000000, 'dark_blue': 0x0000AA, 'dark_green': 0x00AA00, 'dark_aqua': 0x00AAAA, 'dark_red': 0xAA0000,
    'dark_purple': 0xAA00AA, 'gold': 0xFFAA00, 'gray': 0xAAAAAA, 'dark_gray': 0x555555, 'blue': 0x5555FF,
    'green': 0x55FF55, 'aqua': 0x55FFFF, 'red': 0xFF5555, 'light_purple': 0xFF55FF, 'yellow': 0xFFFF55,
    'white': 0xFFFFFF,
}
MARGIN = 24


class Fonts:
    def __init__(self, jar_path):
        self.jar = zipfile.ZipFile(jar_path)
        self.cache = {}
        self.textures = {}

    def _read(self, rel):
        path = os.path.join(PACK, rel)
        if os.path.exists(path):
            with open(path, 'rb') as f:
                return f.read()
        return self.jar.read(rel)

    def providers(self, font_id):
        if font_id in self.cache:
            return self.cache[font_id]
        ns, path = font_id.split(':', 1) if ':' in font_id else ('minecraft', font_id)
        if font_id.endswith('include/unifont'):
            self.cache[font_id] = []
            return []
        data = json.loads(self._read('assets/%s/font/%s.json' % (ns, path)))
        out = []
        for p in data['providers']:
            if p['type'] == 'reference':
                out.extend(self.providers(p['id']))
            else:
                out.append(p)
        if font_id == 'minecraft:default':
            out.extend(self.providers('aetherion:kit'))
        self.cache[font_id] = out
        return out

    def texture(self, file_id):
        if file_id not in self.textures:
            ns, path = file_id.split(':', 1) if ':' in file_id else ('minecraft', file_id)
            self.textures[file_id] = Image.open(io.BytesIO(self._read('assets/%s/textures/%s' % (ns, path)))) \
                .convert('RGBA')
        return self.textures[file_id]

    def glyph(self, font_id, ch):
        """(advance, image or None, ascent) for one character."""
        for p in self.providers(font_id):
            if p['type'] == 'space':
                if ch in p['advances']:
                    return p['advances'][ch], None, 0
            elif p['type'] == 'bitmap':
                rows = p['chars']
                for j, row in enumerate(rows):
                    i = row.find(ch)
                    if i < 0:
                        continue
                    tex = self.texture(p['file'])
                    cw, chh = tex.width // len(row), tex.height // len(rows)
                    cell = tex.crop((i * cw, j * chh, (i + 1) * cw, (j + 1) * chh))
                    height = p.get('height', 8)
                    if p.get('ascent', 7) > height:
                        # the client refuses the whole font then, and every glyph of it shows as a box
                        raise SystemExit('%s: ascent %d over height %d (%s)' % (font_id, p['ascent'], height, p['file']))
                    scale = height / chh
                    bbox = cell.getchannel('A').getbbox()
                    width = 0 if bbox is None else bbox[2]
                    advance = int(0.5 + width * scale) + 1
                    img = cell if scale == 1 else cell.resize((max(1, round(cw * scale)), height), Image.NEAREST)
                    return advance, img, p.get('ascent', 7)
        return 6, None, 0


def flatten(node, inherited=None):
    """Adventure JSON → [(text, colour, font)]."""
    style = dict(inherited or {'color': 0xFFFFFF, 'font': 'minecraft:default'})
    if isinstance(node, str):
        return [(node, style['color'], style['font'])]
    if isinstance(node, list):
        out = []
        for n in node:
            out.extend(flatten(n, style))
        return out
    if 'color' in node:
        c = node['color']
        style['color'] = int(c[1:], 16) if c.startswith('#') else NAMED.get(c, 0xFFFFFF)
    if 'font' in node:
        style['font'] = node['font']
    out = [(node.get('text', ''), style['color'], style['font'])]
    for child in node.get('extra', []):
        out.extend(flatten(child, style))
    return out


def tint(img, colour):
    r, g, b = (colour >> 16) & 255, (colour >> 8) & 255, colour & 255
    if (r, g, b) == (255, 255, 255):
        return img
    px = img.copy()
    data = [(p[0] * r // 255, p[1] * g // 255, p[2] * b // 255, p[3]) for p in px.getdata()]
    px.putdata(data)
    return px


def moving(glyph, colour, x, top, t):
    """A glyph in a moving colour (tree_anim) at t seconds after its page was sent: (image, x, top), or None when
    the colour is not a moving one. x, top: container-relative GUI px."""
    rgb = ((colour >> 16) & 255, (colour >> 8) & 255, colour & 255)
    mark = tree_anim.decode(rgb)
    if mark is None:
        return journal_anim.draw(glyph, rgb, x, top, t)     # the Journal's own table, or None
    role, start = mark
    st = tree_anim.state(role, (t * 20.0 - start) % tree_anim.TICKS / 20.0)
    r, g, b = tree_anim.art.TEXT_COLOURS[tree_anim.TINTS[st['tint']]]
    img = tint(glyph, (r << 16) | (g << 8) | b)
    fx, fy = float(x), float(top)
    if st['scale'] != 1.0:
        w, h = max(1, round(img.width * st['scale'])), max(1, round(img.height * st['scale']))
        fx -= (w - img.width) / 2.0
        fy -= (h - img.height) / 2.0
        img = img.resize((w, h), Image.NEAREST)
    fx += st['move'][0]
    fy += st['move'][1]
    px, py = int(round(fx)), int(round(fy))
    alpha = img.getchannel('A').point(lambda a: int(a * st['alpha']))
    if st['wipe'] is not None:
        axis, edge, soft = st['wipe']
        data = alpha.load()
        for yy in range(img.height):
            for xx in range(img.width):
                c = (px + xx) if axis == 'x' else (py + yy)
                data[xx, yy] = int(data[xx, yy] * min(1.0, max(0.0, (edge - c) / soft)))
    img.putalpha(alpha.point(lambda a: 0 if a < 26 else a))
    return img, px, py


def render(fonts, rows, layout, title_json, scale=3, t=60.0):
    h = 114 + 18 * rows
    im = Image.new('RGBA', (176 + 2 * MARGIN, h + 2 * MARGIN), (30, 31, 34, 255))
    x = 8
    for text, colour, font in flatten(json.loads(title_json)):
        for ch in text:
            advance, glyph, ascent = fonts.glyph(font, ch)
            if glyph is not None:
                top = 6 + 7 - ascent
                moved = moving(glyph, colour, x, top, t)
                if moved is None:
                    im.alpha_composite(tint(glyph, colour), (x + MARGIN, top + MARGIN))
                else:
                    layer = Image.new('RGBA', im.size, (0, 0, 0, 0))
                    layer.paste(moved[0], (moved[1] + MARGIN, moved[2] + MARGIN))
                    im.alpha_composite(layer)
            x += advance
    # stand-in items where the layout puts something (the client draws items over the title)
    # (a six-row page may name ten rows: the three inventory rows and the hotbar under the chest, for the pages
    # that use the whole window)
    for r, word in enumerate(layout.split('/')[:10 if rows == 6 else rows]):
        for c, letter in enumerate(word[:9]):
            if letter in 'PSB':
                top = 18 + 18 * r if r < 6 else 139 + 18 * (r - 6) if r < 9 else 197
                ix, iy = 8 + 18 * c + MARGIN, top + MARGIN
                for yy in range(4, 12):
                    for xx in range(4, 12):
                        if abs(xx - 7.5) + abs(yy - 7.5) <= 4.5:
                            im.putpixel((ix + xx, iy + yy), (120, 200, 230, 255) if letter == 'P'
                                        else (230, 170, 90, 255))
    return im.resize((im.width * scale, im.height * scale), Image.NEAREST)


def main(samples, out_dir, jar, times=None):
    fonts = Fonts(jar)
    os.makedirs(out_dir, exist_ok=True)
    names = []
    with open(samples, encoding='utf-8') as f:
        for line in f:
            line = line.rstrip('\n')
            if not line.strip():
                continue
            head, title = line.split('\t', 1)
            parts = head.split(' ')
            name, rows = parts[0], int(parts[1])
            layout = parts[2] if len(parts) > 2 else ''
            if not times:
                render(fonts, rows, layout, title).save(os.path.join(out_dir, name + '.png'))
            else:
                frames = [render(fonts, rows, layout, title, scale=2, t=t) for t in times]
                for t, frame in zip(times, frames):
                    frame.save(os.path.join(out_dir, '%s@%04d.png' % (name, round(t * 1000))))
                strip = Image.new('RGBA', (sum(f.width for f in frames), frames[0].height))
                at = 0
                for frame in frames:
                    strip.paste(frame, (at, 0))
                    at += frame.width
                strip.save(os.path.join(out_dir, name + '@strip.png'))
            names.append(name)
    print('rendered %d titles into %s' % (len(names), out_dir))


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2], sys.argv[3] if len(sys.argv) > 3 else DEFAULT_JAR,
         [float(v) for v in sys.argv[4].split(',')] if len(sys.argv) > 4 else None)
