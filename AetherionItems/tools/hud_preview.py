#!/usr/bin/env python3
"""Draws HUD carrier titles the way the 1.21.1 client and the pack's text shader do, without a game client.

    python hud_preview.py <scenes.txt> <out_dir> <vanilla 1.21.1 client jar> [--screen 1920x1080] [--gui 3]
                          [--backdrop picture.png] [--crop]

scenes.txt: one title per line, ``<name>\\t<adventure JSON>`` (HudSceneSamplesTest writes it with
-Dhud.scenes=<file>: the real painter, a stand-in player). Every picture is the whole screen; ``--crop`` also
writes the top left and top right corners at full size.

What is mirrored
  the client: a boss bar's title is centred at the top (its width is 0 here, so it starts at the middle), y 3;
              a bitmap glyph's top sits at y + 7 - ascent, its advance is last column + 2; bold draws twice;
              the title's drop shadow (the text shader drops it for carrier colours).
  the shader: ``aetherion_hud`` in rendertype_text.vsh (gen_carrier.py), vertex by vertex: this file's ``place``
              is that function line for line. A change there must be made here too; the palette is read from
              PanelPalette.java like the generator does.
Each glyph's quad is drawn through its four moved corners, nearest texel, so a turned minimap tile looks as it does
in the game.
"""
import argparse
import json
import math
import os
import re
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from render_title import Fonts, NAMED  # noqa: E402

MARGIN = 3.0
RADAR = 64.0
SCREEN_INSET = 5.0
CORNER = 32.0
SHADE_H = 32.0
SHADE_W = 256.0
BANNER_W = 230.0
BANNER_TOP = 44.0
TITLE_Y = 3


def flatten(node, inherited=None):
    """Adventure JSON -> [(text, colour, font, bold)]."""
    style = dict(inherited or {'color': 0xFFFFFF, 'font': 'minecraft:default', 'bold': False})
    if isinstance(node, str):
        return [(node, style['color'], style['font'], style['bold'])]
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
    if 'bold' in node:
        style['bold'] = bool(node['bold'])
    out = [(node.get('text', ''), style['color'], style['font'], style['bold'])]
    for child in node.get('extra', []):
        out.extend(flatten(child, style))
    return out


def palette():
    path = os.path.join(HERE, '..', 'src', 'main', 'java', 'de', 'aetherion', 'items', 'hud', 'PanelPalette.java')
    text = open(path, encoding='utf-8').read()
    block = text[text.index('// palette:start'):text.index('// palette:end')]
    return [int(h, 16) for h in re.findall(r'0x([0-9A-Fa-f]{6})', block)]


class Screen:
    def __init__(self, width, height, gui):
        self.w, self.h, self.gui = width, height, gui
        self.gui_w = width / gui
        self.gui_h = height / gui
        self.eff = max(1.0, min(float(gui), math.floor(min(height / 320.0, width / 520.0))))
        self.k = self.eff / gui
        self.start_x = math.floor(math.ceil(self.gui_w - 0.01) * 0.5)


def place(scr, pal, x, y, colour):
    """aetherion_hud: GUI position and colour of one vertex -> (x, y, (r, g, b), alpha factor) or None (dropped)."""
    r, g, b = (colour >> 16) & 255, (colour >> 8) & 255, colour & 255
    rgb = (r, g, b)
    if y <= -1.5 or y >= 100.0:
        return x, y, rgb, 1.0
    if r in (19, 20) and g < 64:
        return None
    if (r != 76 or (g & 3) != 0) and (r < 77 or r > 83):
        return x, y, rgb, 1.0
    code = g >> 2
    k, gui, eff = scr.k, scr.gui, scr.eff
    lx, ly = x - scr.start_x, y - 10.0
    art_w = math.floor(scr.gui_w * gui / eff + 0.001)
    art_h = math.floor(scr.gui_h * gui / eff + 0.001)

    def pal_rgb(i):
        v = pal[min(i, len(pal) - 1)]
        return ((v >> 16) & 255, (v >> 8) & 255, v & 255)

    if r == 77:
        state = g // 64
        rgb = pal_rgb(g - state * 64)
        if state == 3:
            return (MARGIN + lx) * k, (MARGIN + ly + b) * k, rgb, 1.0
        top = 3.0 if state == 0 else (27.0 if state == 1 else 52.0)
        left = art_w - MARGIN - RADAR
        return (left + lx) * k, top + (ly + b) * k, rgb, 1.0
    if 80 <= r <= 82:
        state = r - 80
        top = 3.0 if state == 0 else (27.0 if state == 1 else 52.0)
        left = art_w - MARGIN - RADAR
        vx, vy = lx - RADAR * 0.5, ly + b - 64.0 - RADAR * 0.5
        turn = g * 0.02454369
        cs, sn = math.cos(turn), math.sin(turn)
        vx, vy = vx * cs - vy * sn + RADAR * 0.5, vx * sn + vy * cs + RADAR * 0.5
        return (left + vx) * k, top + vy * k, (255, 255, 255), 1.0
    if r == 78:
        mid_x = math.floor(scr.gui_w * gui / eff * 0.5 + 0.001)
        mid_y = math.floor(scr.gui_h * gui / eff * 0.5 + 0.001)
        return (mid_x + lx) * k, (mid_y + ly + b - 128.0) * k, pal_rgb(g), 1.0
    if r == 83:
        fade = b // 64
        mid_x = math.floor(art_w * 0.5)
        return (mid_x + lx) * k, BANNER_TOP + (g + ly) * k, pal_rgb(b - fade * 64), 1.0 - 0.25 * fade
    if r == 79:
        mode = g // 16
        p = float(g - mode * 16)
        fade = b // 64
        rgb = pal_rgb(b - fade * 64)
        alpha = 1.0 - 0.25 * fade
        mid_x = math.floor(art_w * 0.5)
        gap = SCREEN_INSET + CORNER
        if mode < 4:
            ax = SCREEN_INSET + lx if mode in (0, 2) else art_w - SCREEN_INSET + lx
            ay = SCREEN_INSET + 4.0 * p + ly if mode < 2 else art_h - SCREEN_INSET - 4.0 * p + ly
        elif mode < 6:
            ax = art_w * 0.5 + lx * (art_w - 2.0 * gap) / 64.0
            ay = SCREEN_INSET + 4.0 * p + ly if mode == 4 else art_h - SCREEN_INSET - 4.0 * p + ly
        elif mode < 8:
            ax = SCREEN_INSET + lx if mode == 6 else art_w - SCREEN_INSET + lx
            ay = art_h * 0.5 + (ly - 32.0) * (art_h - 2.0 * gap) / 64.0
        elif mode < 10:
            ax = mid_x + lx
            ay = SCREEN_INSET + 4.0 * p + ly if mode == 8 else art_h - SCREEN_INSET - 4.0 * p + ly
            if mode == 9 and p > 3.5:
                ay = art_h - (SCREEN_INSET + 6.0 * p) / k + ly
        elif mode < 13 or mode == 15:
            strip = mode in (12, 15)
            size = 2.0 if mode == 11 else 1.0
            wide = (p + 1.0) / 16.0 * BANNER_W / (SHADE_W if mode == 15 else 64.0) if strip else size
            ax = mid_x + lx * wide
            ay = BANNER_TOP / k + (0.0 if strip else 4.0 * p) + ly * size
        else:
            slid = (15.0 - p) / 15.0 * SHADE_H
            ax = art_w * 0.5 + lx * (art_w + 2.0) / SHADE_W
            ay = ly - slid if mode == 13 else art_h - SHADE_H + ly + slid
        return ax * k, ay * k, rgb, alpha
    rgb = pal_rgb(b)
    if code < 40:
        return (MARGIN + lx) * k, (MARGIN + ly + code * 2.0) * k, rgb, 1.0
    part = (code - 40) % 8
    state = (code - 40) // 8
    top = 3.0 if state == 0 else (27.0 if state == 1 else 52.0)
    if part == 1:
        ly += b - 64.0
        rgb = (255, 255, 255)
    elif part >= 2:
        ly += 66.0 + 4.0 * (part - 2)
    left = art_w - MARGIN - RADAR
    return (left + lx) * k, top + ly * k, rgb, 1.0


def draw_quad(canvas, tex, corners, rgb, alpha):
    """Composites ``tex`` (h x w x 4 uint8) onto ``canvas`` (H x W x 3 float) through the parallelogram with screen
    corners (top left, top right, bottom left), nearest texel, tinted."""
    (x0, y0), (x1, y1), (x2, y2) = corners
    ux, uy = x1 - x0, y1 - y0            # one texture width along the screen
    vx, vy = x2 - x0, y2 - y0            # one texture height
    det = ux * vy - uy * vx
    if abs(det) < 1e-9:
        return
    xs = [x0, x1, x2, x1 + x2 - x0]
    ys = [y0, y1, y2, y1 + y2 - y0]
    lo_x, hi_x = max(0, int(math.floor(min(xs)))), min(canvas.shape[1], int(math.ceil(max(xs))))
    lo_y, hi_y = max(0, int(math.floor(min(ys)))), min(canvas.shape[0], int(math.ceil(max(ys))))
    if lo_x >= hi_x or lo_y >= hi_y:
        return
    px = np.arange(lo_x, hi_x) + 0.5 - x0
    py = np.arange(lo_y, hi_y) + 0.5 - y0
    gx, gy = np.meshgrid(px, py)
    s = (gx * vy - gy * vx) / det
    t = (gy * ux - gx * uy) / det
    th, tw = tex.shape[0], tex.shape[1]
    inside = (s >= 0) & (s < 1) & (t >= 0) & (t < 1)
    if not inside.any():
        return
    tx = np.clip((s * tw).astype(int), 0, tw - 1)
    ty = np.clip((t * th).astype(int), 0, th - 1)
    texel = tex[ty, tx].astype(np.float32)
    a = texel[..., 3] / 255.0 * alpha
    a = np.where(inside & (a >= 0.1), a, 0.0)[..., None]         # the text shader discards alpha < 0.1
    tint = np.array(rgb, dtype=np.float32) / 255.0
    region = canvas[lo_y:hi_y, lo_x:hi_x]
    region[:] = region * (1 - a) + texel[..., :3] * tint * a


def backdrop(width, height, path):
    if path:
        img = Image.open(path).convert('RGB')
        scale = max(width / img.width, height / img.height)
        img = img.resize((int(math.ceil(img.width * scale)), int(math.ceil(img.height * scale))), Image.LANCZOS)
        left, top = (img.width - width) // 2, (img.height - height) // 2
        return np.asarray(img.crop((left, top, left + width, top + height)), dtype=np.float32).copy()
    # a quiet evening sky over dark ground: enough to judge the HUD against bright and dark
    y = np.linspace(0, 1, height)[:, None]
    sky = np.array([118, 150, 196], dtype=np.float32) * (1 - y) + np.array([196, 190, 176], dtype=np.float32) * y
    ground = np.array([52, 62, 48], dtype=np.float32) * (1.0 - 0.4 * (y - 0.62) / 0.38)
    rows = np.where(y < 0.62, sky, ground)
    return np.repeat(rows[:, None, :], width, axis=1).reshape(height, width, 3).copy()


def render(fonts, scr, pal, title_json, canvas):
    textures = {}
    x = float(scr.start_x)
    gui = scr.gui
    for text, colour, font, bold in flatten(json.loads(title_json)):
        for ch in text:
            advance, glyph, ascent = fonts.glyph(font, ch)
            if glyph is not None:
                key = id(glyph), font, ch
                tex = textures.get(key)
                if tex is None:
                    tex = textures[key] = np.asarray(glyph.convert('RGBA'))
                top = TITLE_Y + 7 - ascent
                w, h = glyph.width, glyph.height
                for shift in ((0, 1) if bold else (0,)):           # bold: the glyph once more, a pixel on
                    gx = x + shift
                    moved = [place(scr, pal, vx, vy, colour) for vx, vy in ((gx, top), (gx + w, top), (gx, top + h))]
                    if all(m is not None for m in moved):
                        corners = [(m[0] * gui, m[1] * gui) for m in moved]
                        draw_quad(canvas, tex, corners, moved[0][2], moved[0][3])
            x += advance + (1 if bold else 0)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('scenes')
    ap.add_argument('out')
    ap.add_argument('jar')
    ap.add_argument('--screen', default='1920x1080')
    ap.add_argument('--gui', type=int, default=3)
    ap.add_argument('--backdrop')
    ap.add_argument('--crop', action='store_true')
    args = ap.parse_args()
    width, height = (int(v) for v in args.screen.split('x'))
    scr = Screen(width, height, args.gui)
    pal = palette()
    fonts = Fonts(args.jar)
    os.makedirs(args.out, exist_ok=True)
    base = backdrop(width, height, args.backdrop)
    count = 0
    with open(args.scenes, encoding='utf-8') as f:
        for line in f:
            line = line.rstrip('\n')
            if not line.strip():
                continue
            name, title = line.split('\t', 1)
            canvas = base.copy()
            render(fonts, scr, pal, title, canvas)
            img = Image.fromarray(np.clip(np.round(canvas), 0, 255).astype(np.uint8), 'RGB')
            img.save(os.path.join(args.out, name + '.png'))
            if args.crop:
                cw, chh = min(width, int(250 * scr.eff)), min(height, int(150 * scr.eff))
                img.crop((0, 0, cw, chh)).save(os.path.join(args.out, name + '_left.png'))
                img.crop((width - cw, 0, width, chh)).save(os.path.join(args.out, name + '_right.png'))
            count += 1
    print('drew %d HUD pictures into %s (screen %dx%d, GUI %d, art px = %d screen px)'
          % (count, args.out, width, height, args.gui, scr.eff))


if __name__ == '__main__':
    main()
