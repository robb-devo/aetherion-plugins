#!/usr/bin/env python3
"""The player's own inventory and the crafting table in the Journal's look (2026-12-02).

    python gen_container_skins.py

Robb (2026-12-02): "das normale, eigene inventar, so wie der normale crafting table braucht unbedingt noch seine
eigene, server passende textur". gen_vanilla_gui.py only recolours vanilla's greys to lavender, so these two read as
vanilla. This draws them new, in the Journal's language (gen_gui_chrome.py): a dark plum frame with a lit metal rim
and the accent ring with its corner brackets, a parchment page over the crafting part, dark recessed wells for the
slots, ink arrows. Every slot, the player's window and the recipe-book button stay exactly where the client puts them.

The client writes "Crafting" and "Inventory" in its fixed dark grey: both labels sit on parchment, where that grey is
ink. Run it after gen_vanilla_gui.py (that one would recolour vanilla over these two again).
"""
import os

from PIL import Image

import gen_gui_chrome as C

HERE = os.path.dirname(os.path.abspath(__file__))
OUT_DIR = os.path.normpath(os.path.join(HERE, '..', 'resourcepack', 'assets', 'minecraft', 'textures', 'gui',
                                        'container'))
W, H = 176, 166
TH = C.make_theme('manager', 'AETHERION', C.LILAC, 'star')


class Canvas(C.Canvas):
    """gen_gui_chrome's canvas with the GUI origin at the image's corner (a container texture, not a font glyph)."""

    def put(self, gx, gy, c, a=255):
        if 0 <= gx < C.CANVAS and 0 <= gy < C.CANVAS:
            self.px[gx, gy] = (c[0], c[1], c[2], a)

    def get(self, gx, gy):
        return self.px[gx, gy]


def frame(cv):
    """The dark panel: outline, lit metal rim, groove, body with a soft top light, the accent ring and its corners."""
    x0, y0, x1, y1 = 0, 0, W - 1, H - 1
    cv.rect(x0, y0, x1, y1, TH.t(C.OUT))
    rim_hi = C.mix(TH.t(C.RIM_HI), TH.acc, 0.45)
    rim_mid = C.mix(TH.t(C.RIM_MID), TH.acc, 0.22)
    cv.rect(x0 + 1, y0 + 1, x1 - 1, y1 - 1, rim_mid)
    cv.hline(x0 + 1, x1 - 1, y0 + 1, rim_hi)
    cv.vline(x0 + 1, y0 + 1, y1 - 1, rim_hi)
    cv.hline(x0 + 1, x1 - 1, y1 - 1, TH.t(C.RIM_LO))
    cv.vline(x1 - 1, y0 + 1, y1 - 1, TH.t(C.RIM_LO))
    cv.rect(x0 + 2, y0 + 2, x1 - 2, y1 - 2, TH.t(C.BEV_LO))
    body = TH.t(C.BODY)
    cv.rect(x0 + 3, y0 + 3, x1 - 3, y1 - 3, body)
    for k, t in ((0, 0.30), (1, 0.14)):
        cv.hline(x0 + 3, x1 - 3, y1 - 3 - k, C.mix(body, TH.t(C.OUT), t))
    for (cx, cy, dx, dy) in ((x0, y0, 1, 1), (x1, y0, -1, 1), (x0, y1, 1, -1), (x1, y1, -1, -1)):
        cv.put(cx, cy, (0, 0, 0), 0)
        cv.put(cx + dx, cy, (0, 0, 0), 0)
        cv.put(cx, cy + dy, (0, 0, 0), 0)
        cv.put(cx + dx, cy + dy, TH.t(C.OUT))


def ring(cv, y_page_bot):
    """The accent ring inside the frame, around the inventory part, with corner brackets and a keystone gem."""
    rx0, ry0, rx1, ry1 = 3, y_page_bot + 2, W - 4, H - 4
    line = C.mix(TH.acc_faint, TH.acc_dim, 0.5)
    cv.hline(rx0, rx1, ry1, line)
    cv.vline(rx0, ry0, ry1, line)
    cv.vline(rx1, ry0, ry1, line)
    C.draw_corner(cv, TH, rx0, ry1, 1, -1)
    C.draw_corner(cv, TH, rx1, ry1, -1, -1)
    cx = W // 2 - 1
    for k in range(4, 9):
        cv.put(cx - k, ry1, TH.acc_dim if k < 7 else TH.acc_faint)
        cv.put(cx + k, ry1, TH.acc_dim if k < 7 else TH.acc_faint)
    C.draw_gem(cv, TH, cx, ry1, 2)


def page(cv, x0, y0, x1, y1):
    """Parchment with grain, a warm vignette, a double ink rule and ink diamonds in its corners; a gem-studded rule
    where it meets the dark part below."""
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            edge = min(x - x0, x1 - x, y - y0, y1 - y)
            t = 0.0 if edge >= 7 else (7 - edge) / 7.0 * 0.5
            cv.put(x, y, C._paper(C.mix(C.PAGE, C.PAGE_DARK, t), x, y))
    cv.hline(x0, x1, y0, C.INK)
    cv.hline(x0, x1, y1, C.INK)
    cv.vline(x0, y0, y1, C.INK)
    cv.vline(x1, y0, y1, C.INK)
    cv.hline(x0 + 2, x1 - 2, y0 + 2, C.INK_SOFT)
    cv.hline(x0 + 2, x1 - 2, y1 - 2, C.INK_SOFT)
    cv.vline(x0 + 2, y0 + 2, y1 - 2, C.INK_SOFT)
    cv.vline(x1 - 2, y0 + 2, y1 - 2, C.INK_SOFT)
    for (cx, cy) in ((x0 + 2, y0 + 2), (x1 - 2, y0 + 2), (x0 + 2, y1 - 2), (x1 - 2, y1 - 2)):
        C.draw_diamond(cv, cx, cy, 1, C.INK)


def window(cv, x0, y0, x1, y1):
    """The player's window: a deep plum night with a little light from below, in a gilt-ink frame."""
    for y in range(y0, y1 + 1):
        t = (y - y0) / max(1, y1 - y0)
        c = C.mix(C.hx('#0d0b14'), C.mix(C.hx('#2a2140'), TH.acc, 0.12), t * t)
        cv.hline(x0, x1, y, c)
    cv.hline(x0 - 1, x1 + 1, y0 - 1, C.INK)
    cv.hline(x0 - 1, x1 + 1, y1 + 1, C.INK)
    cv.vline(x0 - 1, y0 - 1, y1 + 1, C.INK)
    cv.vline(x1 + 1, y0 - 1, y1 + 1, C.INK)
    cv.hline(x0, x1, y0, C.mix(C.hx('#0d0b14'), (0, 0, 0), 0.5))


def wells(cv, x0, y0, cols, rows):
    """Slot frames at vanilla's places (x0, y0 = the first frame's corner): the Journal's recessed wells."""
    C.draw_wells(cv, TH, x0, y0, cols, rows, brackets=(False, False, False, False))


def big_well(cv, x0, y0, size):
    """The crafting table's large result well (vanilla's 26 px box)."""
    well = C.mix(TH.t(C.WELL), TH.t(C.OUT), 0.10)
    cv.rect(x0, y0, x0 + size - 1, y0 + size - 1, TH.t(C.TRAY))
    cv.rect(x0 + 1, y0 + 1, x0 + size - 2, y0 + size - 2, well)
    sh = C.mix(TH.t(C.WELL_SH), TH.t(C.OUT), 0.35)
    hi = C.mix(C.mix(TH.t(C.WELL_HI), TH.acc, 0.30), (255, 255, 255), 0.06)
    cv.hline(x0 + 1, x0 + size - 2, y0 + 1, sh)
    cv.vline(x0 + 1, y0 + 1, y0 + size - 2, sh)
    cv.hline(x0 + 2, x0 + size - 2, y0 + size - 2, hi)
    cv.vline(x0 + size - 2, y0 + 2, y0 + size - 2, hi)
    # gilt corners: the result is the prize
    for (cx, cy, dx, dy) in ((x0, y0, 1, 1), (x0 + size - 1, y0, -1, 1), (x0, y0 + size - 1, 1, -1),
                             (x0 + size - 1, y0 + size - 1, -1, -1)):
        for k in range(0, 4):
            cv.put(cx + dx * k, cy, TH.acc)
            cv.put(cx, cy + dy * k, TH.acc)
        cv.put(cx, cy, TH.acc_hi)


def arrow(cv, x0, cy, length):
    """An ink arrow pointing right: a tapered shaft and a head, a lighter ink line under it."""
    head = 5
    for x in range(x0, x0 + length - head):
        cv.put(x, cy, C.INK)
        cv.put(x, cy + 1, C.INK)
        cv.put(x, cy + 2, C.INK_SOFT)
    for k in range(head + 1):
        x = x0 + length - head - 1 + k
        h = head - k
        cv.vline(x, cy - h + 1, cy + h, C.INK)
    cv.put(x0 - 2, cy, C.INK_SOFT)
    cv.put(x0 - 2, cy + 1, C.INK_SOFT)


def ornament(cv, cx, cy):
    """A small ink flourish: a diamond with two tails."""
    C.draw_diamond(cv, cx, cy, 2, C.INK_SOFT, C.INK)
    for k in range(3, 9):
        c = C.INK_SOFT if k < 6 else C.mix(C.INK_SOFT, C.PAGE, 0.5)
        cv.put(cx - k, cy, c)
        cv.put(cx + k, cy, c)


def inventory():
    cv = Canvas()
    frame(cv)
    page(cv, 4, 4, W - 5, 80)
    ring(cv, 80)
    window(cv, 26, 8, 75, 77)
    wells(cv, 7, 7, 1, 4)                 # armour
    wells(cv, 76, 61, 1, 1)               # off hand
    wells(cv, 97, 17, 2, 2)               # the 2x2 grid
    wells(cv, 153, 27, 1, 1)              # its result
    arrow(cv, 136, 35, 14)
    wells(cv, 7, 83, 9, 3)                # pockets
    wells(cv, 7, 141, 9, 1)               # hotbar
    hotbar_seam(cv)
    return cv.im


def crafting_table():
    cv = Canvas()
    frame(cv)
    page(cv, 4, 4, W - 5, 80)
    ring(cv, 80)
    wells(cv, 29, 16, 3, 3)               # the 3x3 grid
    big_well(cv, 119, 30, 26)             # the result
    arrow(cv, 91, 41, 21)
    ornament(cv, 131, 65)
    wells(cv, 7, 83, 9, 3)
    wells(cv, 7, 141, 9, 1)
    hotbar_seam(cv)
    return cv.im


def hotbar_seam(cv):
    y = 138
    cx = W // 2 - 1
    for k in range(3, 30):
        c = TH.acc_dim if k < 12 else TH.acc_faint
        cv.put(cx - k, y, c)
        cv.put(cx + k, y, c)
    C.draw_diamond(cv, cx, y, 1, TH.acc, TH.acc_dim)


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    for name, fn in (('inventory', inventory), ('crafting_table', crafting_table)):
        im = fn()
        path = os.path.join(OUT_DIR, name + '.png')
        # keep what vanilla's sheet holds outside the panel (nothing the client reads for these two in 1.21.1)
        im.save(path)
        print('wrote', path)


if __name__ == '__main__':
    main()
