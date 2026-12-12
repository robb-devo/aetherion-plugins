#!/usr/bin/env python3
"""Every tooltip in the Journal's make: dark ink with a brass line (Robb, 2026-12-11: one visual language).

    python gen_tooltip.py

1.21.1 draws a tooltip as plain fills: the box in 0xF0100010 and a one pixel frame that runs from 0x505000FF down
to 0x5028007F (TooltipRenderUtil). The block between ``aetherion-tooltip:begin`` and ``:end`` in
resourcepack/assets/minecraft/shaders/core/rendertype_gui.vsh, written here, turns exactly those three colours into
INK and the brass run TOP -> LOW. No other fill of the game uses them.

Clients from 1.21.2 on draw tooltips from two sprites instead (gui/sprites/tooltip/background and frame, nine-slice);
the same look is written as those sprites, in the vanilla sprites' shapes. 1.21.1 never reads them, and the newer
clients never get the 1.21.1 core shaders (newer_clients.py), so each client has one of the two.

The text in a tooltip is the menus' business; the colours that sit well on this box are the Journal's tooltip
colours (title F0C85A, body F2E6C8, soft A89A86, action FFD06A, deny E08A6A).
"""
import json
import os
import re

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.normpath(os.path.join(HERE, '..', 'resourcepack'))
VSH = os.path.join(PACK, 'assets', 'minecraft', 'shaders', 'core', 'rendertype_gui.vsh')
SPRITES = os.path.join(PACK, 'assets', 'minecraft', 'textures', 'gui', 'sprites', 'tooltip')

INK = (0x18, 0x13, 0x10, 0xF6)        # the box: the Journal's ink, nearly black, a breath of the world through it
TOP = (0xD9, 0xAE, 0x52, 0xFF)        # the brass line under light
LOW = (0x8E, 0x69, 0x2A, 0xFF)        # and in its own shadow
BEGIN, END = '// aetherion-tooltip:begin', '// aetherion-tooltip:end'


def vec(c):
    return 'vec4(%s)' % ', '.join('%d.0 / 255.0' % v for v in c)


def block():
    return '''%s  (tools/gen_tooltip.py)
// Tooltips in the Journal's make. 1.21.1 fills a tooltip's box with 0xF0100010 and draws its frame from 0x505000FF
// down to 0x5028007F; those three colours, wherever they are filled, become dark ink and a brass line.
const vec4 TIP_BOX = vec4(16.0, 0.0, 16.0, 240.0) / 255.0;
const vec4 TIP_FRAME_TOP = vec4(80.0, 0.0, 255.0, 80.0) / 255.0;
const vec4 TIP_FRAME_LOW = vec4(40.0, 0.0, 127.0, 80.0) / 255.0;
const vec4 TIP_INK = %s;
const vec4 TIP_BRASS_TOP = %s;
const vec4 TIP_BRASS_LOW = %s;

vec4 aetherion_tooltip(vec4 c) {
    if (all(lessThan(abs(c - TIP_BOX), vec4(0.002)))) {
        return TIP_INK;
    }
    if (all(lessThan(abs(c - TIP_FRAME_TOP), vec4(0.002)))) {
        return TIP_BRASS_TOP;
    }
    if (all(lessThan(abs(c - TIP_FRAME_LOW), vec4(0.002)))) {
        return TIP_BRASS_LOW;
    }
    return c;
}
%s''' % (BEGIN, vec(INK), vec(TOP), vec(LOW), END)


def write_shader():
    with open(VSH, encoding='utf-8') as f:
        src = f.read()
    a, b = src.find(BEGIN), src.find(END)
    assert a >= 0 and b > a, 'rendertype_gui.vsh has no aetherion-tooltip block'
    src = src[:a] + block() + src[b + len(END):]
    assert 'aetherion_tooltip(Color)' in src, 'rendertype_gui.vsh does not call aetherion_tooltip'
    with open(VSH, 'w', encoding='utf-8', newline='\n') as f:
        f.write(src)


def write_sprites():
    """The vanilla sprites' shapes (100 x 100; the box 8..91 and the frame 9..90, both without their corner pixels)."""
    os.makedirs(SPRITES, exist_ok=True)
    box = Image.new('RGBA', (100, 100), (0, 0, 0, 0))
    px = box.load()
    for y in range(8, 92):
        for x in range(8, 92):
            if (x in (8, 91)) and (y in (8, 91)):
                continue
            px[x, y] = INK
    box.save(os.path.join(SPRITES, 'background.png'), optimize=True)
    frame = Image.new('RGBA', (100, 100), (0, 0, 0, 0))
    px = frame.load()
    for y in range(9, 91):
        t = (y - 9) / 81.0
        c = tuple(int(round(TOP[i] + (LOW[i] - TOP[i]) * t)) for i in range(4))
        for x in range(9, 91):
            edge = x in (9, 90) or y in (9, 90)
            corner = (x in (9, 90)) and (y in (9, 90))
            if edge and not corner:
                px[x, y] = c
    frame.save(os.path.join(SPRITES, 'frame.png'), optimize=True)
    meta = {
        'background.png.mcmeta': {'type': 'nine_slice', 'width': 100, 'height': 100, 'border': 9},
        'frame.png.mcmeta': {'type': 'nine_slice', 'width': 100, 'height': 100, 'border': 10, 'stretch_inner': True},
    }
    for name, scaling in meta.items():
        with open(os.path.join(SPRITES, name), 'w', encoding='utf-8', newline='\n') as f:
            json.dump({'gui': {'scaling': scaling}}, f, indent=4)
            f.write('\n')


if __name__ == '__main__':
    write_shader()
    write_sprites()
    print('tooltip: shader block and 2 sprites')
