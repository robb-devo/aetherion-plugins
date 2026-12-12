#!/usr/bin/env python3
"""Every vanilla screen as a page of the book (2026-12-12, UI pass step 7).

    python gen_book_screens.py <vanilla 1.21.1 client jar> [preview.png]

The player's own inventory, the crafting table, furnace, chest, hopper, enchanting table, loom, villager ... and the
recipe book and the written book: the client draws them from fixed textures, so each one is redrawn from vanilla's
own picture. Nothing moves: every slot, arrow and edge stays where the client expects it. What changes is what it is
made of, the Journal's materials (gen_gui_chrome.py, gen_journal_art.py, the HUD's palette in gen_carrier.py):

- the frame is dark leather with a brass rim (the HUD's ink and brass);
- everything above the player's own rows is one sheet of parchment (grain, a warm vignette, an ink border); slots on
  it are the Journal's pockets, pressed into the paper with ink round each block; arrows, flames and other marks are
  ink. The client writes its labels ("Crafting", "Inventory", a chest's name) in a fixed dark grey: on parchment
  that grey is ink, so the sheet reaches down to just under the "Inventory" label;
- the player's rows and the hotbar are dark wells in the leather, as under every page of the Journal.

Sprites the client lays over these screens (progress arrows, scrollers, recipe buttons, horse slots, the recipe
book's tabs) get the same treatment; a progress fill is brass. The client's own buttons, sliders and text fields
(sprites/widget: the pause menu, a villager's trade list) are leather with a brass edge under the pointer, and the
client's toasts (sprites/toast) are leather or parchment plates. The hotbar (sprites/hud/hotbar*) is brass over
leather with ink slots. The anvil stays as it was (Robb: the anvil screen is
not touched). Replaces gen_container_skins.py and gen_vanilla_gui.py's recolour (lavender stone), which this pass
retired; the recipe button is built by gen_vanilla_gui.py.

Tunable: the palette below. Output: resourcepack/assets/minecraft/textures/gui (build_served_pack.py COPY has
gui/container, gui/sprites/container, gui/sprites/widget, gui/sprites/toast, gui/recipe_book.png, gui/sprites/recipe_book,
gui/book.png).
"""
import io
import os
import sys
import zipfile

from PIL import Image

import gen_gui_chrome as gc

HERE = os.path.dirname(os.path.abspath(__file__))
GUI = os.path.normpath(os.path.join(HERE, '..', 'resourcepack', 'assets', 'minecraft', 'textures', 'gui'))

mix, hx = gc.mix, gc.hx
PAGE, PAGE_DARK, INK, INK_SOFT = gc.PAGE, gc.PAGE_DARK, gc.INK, gc.INK_SOFT
PAGE_LIT = mix(PAGE, (255, 255, 255), 0.30)
# leather and brass: the HUD's palette (gen_carrier.py)
OUT = hx('#0b0806')
BEV_HI = hx('#4b3a28')
BEV_LO = hx('#120d09')
BODY = hx('#241a13')
TRAY = hx('#16100b')
WELL = hx('#2e2219')
WELL_SH = hx('#18120d')
WELL_HI = hx('#4b3a28')
RIM_HI = hx('#c79a3a')
RIM_MID = hx('#7d5524')
RIM_LO = hx('#2a170e')
GOLD = hx('#f4d27a')
GOLD_DEEP = hx('#c79a3a')
LEATHER = hx('#4a2c1c')
LEATHER_LO = hx('#2a170e')

# vanilla's six greys
V_BODY, V_HI, V_SH = (198, 198, 198), (255, 255, 255), (85, 85, 85)
V_SLOT, V_SLOT_SH, V_BLACK = (139, 139, 139), (55, 55, 55), (0, 0, 0)

# every screen but the anvil (left as it is) and the game-mode switcher (not a container)
CONTAINERS = (
    'inventory', 'crafting_table', 'crafter', 'furnace', 'blast_furnace', 'smoker', 'enchanting_table',
    'brewing_stand', 'grindstone', 'smithing', 'stonecutter', 'loom', 'cartography_table', 'beacon', 'villager',
    'horse', 'generic_54', 'hopper', 'dispenser', 'shulker_box',
)
SPRITE_SKIP = ('anvil/', 'creative_inventory/', 'bundle/')
PROGRESS = ('burn_progress', 'brew_progress', 'bubbles')
LEATHER_SPRITES = ('inventory/',)

# the client's own buttons, sliders and text fields (pause menu, a villager's trades): leather, a brass edge when the
# pointer is on one; their lettering is white, so they stay dark
WIDGET_RAMP = ((0, OUT), (44, hx('#1b130e')), (86, WELL), (111, LEATHER), (130, hx('#5a3722')), (170, hx('#8a5a34')),
               (255, hx('#e0b65a')))
# the client's toasts (top right): the dark ones (advancement, system) are leather with a brass edge, the light ones
# (recipe, tutorial; their lettering is dark) are parchment
TOAST_DARK = ((0, OUT), (35, BODY), (86, RIM_MID), (170, GOLD_DEEP), (255, GOLD))
TOAST_LIGHT = ((0, INK), (170, INK_SOFT), (222, PAGE), (255, PAGE_LIT))
TOASTS = {'advancement': TOAST_DARK, 'system': TOAST_DARK, 'recipe': TOAST_LIGHT, 'tutorial': TOAST_LIGHT}
# the hotbar (always on screen, under our HUD): the frame in brass over leather, the slots sunk in ink; the frame
# round the held slot is bright brass
HOTBAR_RAMP = ((0, OUT), (93, hx('#3a2a1c')), (126, hx('#5a4026')), (147, RIM_MID), (171, hx('#a47a30')), (206, RIM_HI),
               (255, GOLD))
SELECT_RAMP = ((0, OUT), (100, RIM_MID), (170, GOLD_DEEP), (225, GOLD), (255, hx('#fff0c0')))
HOTBAR = {'hotbar': HOTBAR_RAMP, 'hotbar_offhand_left': HOTBAR_RAMP, 'hotbar_offhand_right': HOTBAR_RAMP,
          'hotbar_selection': SELECT_RAMP}
HOTBAR_GLASS = 205    # alpha of the sunk slots (vanilla: 186)
LIT_RAMP = ((0, RIM_LO), (110, RIM_MID), (190, GOLD_DEEP), (255, GOLD))
RECESS_MIN = 300      # slot-grey texels in one piece: from here on it is an area, below it a mark (an arrow)
RECESS = mix(PAGE, PAGE_DARK, 0.42)

PAPER_RAMP = ((0, TRAY), (55, INK), (85, mix(INK, INK_SOFT, 0.5)), (139, INK_SOFT), (198, PAGE), (255, PAGE_LIT))
# vanilla's own olive brown under a list (stonecutter, loom, an enchantment out of reach) is not a grey and would
# pass as it is: here it is warm umber, like the leather
V_BED = (81, 73, 58)
BED = hx('#55402c')
# and its grey tan on the buttons that lie on that bed (a recipe, a pattern, an enchantment): old paper
V_TAN = (160, 145, 114)
TAN = mix(PAGE_DARK, INK_SOFT, 0.22)
LEATHER_RAMP = ((0, OUT), (55, WELL_SH), (85, BEV_LO), (139, WELL), (198, BODY), (255, BEV_HI))
GOLD_RAMP = ((0, RIM_LO), (104, RIM_MID), (255, GOLD_DEEP))


def ramp(stops, level):
    for (a, ca), (b, cb) in zip(stops, stops[1:]):
        if level <= b:
            return mix(ca, cb, (level - a) / float(b - a))
    return stops[-1][1]


def grey(c):
    return max(c[:3]) - min(c[:3]) <= 20


def lum(c):
    return (c[0] * 299 + c[1] * 587 + c[2] * 114) // 1000


def find_slots(px, w, h):
    """Vanilla's wells (x, y, w, h): a dark edge up and left, a white lip down and right; slots, result boxes,
    recessed lists."""
    def at(x, y):
        if 0 <= x < w and 0 <= y < h and px[x, y][3]:
            return px[x, y][:3]
        return None

    out = []
    for y in range(h):
        for x in range(w):
            if at(x, y) != V_SLOT_SH or at(x - 1, y) == V_SLOT_SH or at(x, y - 1) == V_SLOT_SH:
                continue
            sw = 1
            while at(x + sw, y) == V_SLOT_SH:
                sw += 1
            sh = 1
            while at(x, y + sh) == V_SLOT_SH:
                sh += 1
            sw, sh = sw + 1, sh + 1
            if sw < 10 or sh < 10:
                continue
            if any(at(xx, y + sh - 1) != V_HI for xx in range(x + 1, x + sw)):
                continue
            if any(at(x + sw - 1, yy) != V_HI for yy in range(y + 1, y + sh)):
                continue
            out.append((x, y, sw, sh))
    return out


def recesses(px, w, h, inside):
    """Texels of vanilla's slot grey that are a recessed area (a list, a tab's face), not a mark like an arrow: the
    grey outside the wells, in pieces of {@code RECESS_MIN} texels and more."""
    seen = set()
    out = set()
    for y in range(h):
        for x in range(w):
            if (x, y) in seen or (x, y) in inside or not px[x, y][3] or px[x, y][:3] != V_SLOT:
                continue
            piece = []
            todo = [(x, y)]
            seen.add((x, y))
            while todo:
                cx, cy = todo.pop()
                piece.append((cx, cy))
                for nx, ny in ((cx + 1, cy), (cx - 1, cy), (cx, cy + 1), (cx, cy - 1)):
                    if 0 <= nx < w and 0 <= ny < h and (nx, ny) not in seen and (nx, ny) not in inside                             and px[nx, ny][3] and px[nx, ny][:3] == V_SLOT:
                        seen.add((nx, ny))
                        todo.append((nx, ny))
            if len(piece) >= RECESS_MIN:
                out.update(piece)
    return out


def panel_box(px, w, h):
    """The panel around texel (8, 8): how far the picture runs right and down from there."""
    x0 = 8
    while x0 > 0 and px[x0 - 1, 8][3]:
        x0 -= 1
    x1 = 8
    while x1 + 1 < w and px[x1 + 1, 8][3]:
        x1 += 1
    y0 = 8
    while y0 > 0 and px[8, y0 - 1][3]:
        y0 -= 1
    y1 = 8
    while y1 + 1 < h and px[8, y1 + 1][3]:
        y1 += 1
    return x0, y0, x1, y1


def paper_at(x, y, box):
    x0, y0, x1, y1 = box
    edge = min(x - x0, x1 - x, y - y0, y1 - y)
    t = 0.0 if edge >= 8 else (8 - edge) / 8.0 * 0.55
    return gc._paper(mix(PAGE, PAGE_DARK, t), x, y)


def draw_slot(out, src, slot, leather, inside):
    """One well: a pocket in the paper, or a dark well in the leather; a ring round a block of them."""
    x, y, sw, sh = slot
    if leather:
        fill, top, low, ring = WELL, WELL_SH, WELL_HI, TRAY
    else:
        fill = mix(PAGE, PAGE_DARK, 0.42)
        top = mix(PAGE_DARK, INK_SOFT, 0.55)
        low = PAGE_LIT
        ring = INK_SOFT
    stops = LEATHER_RAMP if leather else PAPER_RAMP
    for yy in range(y, y + sh):
        for xx in range(x, x + sw):
            c = src[xx, yy]
            if c[:3] == V_SLOT or xx in (x, x + sw - 1) or yy in (y, y + sh - 1):
                col = fill if leather else gc._paper(fill, xx, yy, 4)
            elif grey(c):
                col = ramp(stops, lum(c))        # a ghost picture inside the well
            else:
                col = c[:3]
            out[xx, yy] = col + (255,)
    for xx in range(x, x + sw):
        out[xx, y] = top + (255,)
        out[xx, y + sh - 1] = low + (255,)
    for yy in range(y, y + sh):
        out[x, yy] = top + (255,)
        out[x + sw - 1, yy] = low + (255,)
    if not leather:
        shade = mix(fill, INK_SOFT, 0.22)
        for xx in range(x + 1, x + sw - 1):
            out[xx, y + 1] = shade + (255,)
        for yy in range(y + 1, y + sh - 1):
            out[x + 1, yy] = shade + (255,)
    for xx in range(x - 1, x + sw + 1):
        for yy in (y - 1, y + sh):
            if (xx, yy) not in inside:
                out[xx, yy] = ring + (255,)
    for yy in range(y - 1, y + sh + 1):
        for xx in (x - 1, x + sw):
            if (xx, yy) not in inside:
                out[xx, yy] = ring + (255,)


def screen(im, leather_only=False):
    """A container texture: frame, parchment, pockets, the player's rows as wells."""
    im = im.convert('RGBA')
    w, h = im.size
    src = im.load()
    res = Image.new('RGBA', im.size, (0, 0, 0, 0))
    out = res.load()
    x0, y0, x1, y1 = panel_box(src, w, h)
    slots = find_slots(src, w, h)
    # the player's rows: the lowest row of single slots is the hotbar, the three rows start 58 px above it
    singles = [s for s in slots if s[2] == 18 and s[3] == 18]
    split = y1 + 1
    if leather_only:
        split = y0
    elif singles:
        hotbar = max(s[1] for s in singles)
        if sum(1 for s in singles if s[1] == hotbar) == 9:
            split = hotbar - 58
    inside = set()
    for (sx, sy, sw, sh) in slots:
        for yy in range(sy, sy + sh):
            for xx in range(sx, sx + sw):
                inside.add((xx, yy))
    area = recesses(src, w, h, inside)
    # the leather under the player's rows runs the panel's whole width, unless the screen has something of its own
    # beside them (the villager's trade list): that side stays paper
    lx0, lx1 = x0, x1
    rows = [s for s in singles if s[1] >= split]
    if rows and split <= y1:
        ix0, ix1 = min(s[0] for s in rows), max(s[0] + 17 for s in rows)

        def busy(xs):
            return any(src[x, y][3] and src[x, y][:3] != V_BODY for x in xs for y in range(split, y1 - 2))
        if busy(range(x0 + 5, ix0 - 4)):
            lx0 = ix0 - 5
        if busy(range(ix1 + 5, x1 - 4)):
            lx1 = ix1 + 5
    whole = lx0 == x0 and lx1 == x1

    def zone(x, y):
        """0 outside the panel, 1 frame, 2 paper, 3 leather."""
        if not (x0 <= x <= x1 and y0 <= y <= y1) or not src[x, y][3]:
            return 0
        if min(x - x0, x1 - x, y - y0, y1 - y) <= 2:
            return 1
        return 3 if y >= split and lx0 <= x <= lx1 else 2

    paper = (x0 + 3, y0 + 3, x1 - 3, split - 1 if split <= y1 and whole else y1 - 3)
    for y in range(h):
        for x in range(w):
            c = src[x, y]
            if not c[3]:
                continue
            in_panel = x0 <= x <= x1 and y0 <= y <= y1
            d = min(x - x0, x1 - x, y - y0, y1 - y) if in_panel else 99
            leather = zone(x, y) == 3
            if d <= 2 and grey(c):
                if c[:3] == V_BLACK or d == 0:
                    col = OUT
                elif d == 1:
                    col = RIM_HI if (x - x0 == 1 or y - y0 == 1) else RIM_MID
                    if (x - x0 == 1 or y - y0 == 1) and (x1 - x == 1 or y1 - y == 1):
                        col = mix(RIM_HI, RIM_MID, 0.5)
                else:
                    col = BEV_LO
            elif c[:3] == V_BED:
                col = gc._paper(BED, x, y, 3)
            elif c[:3] == V_TAN:
                col = TAN
            elif not grey(c):
                col = c[:3]
            elif leather:
                col = BODY if c[:3] == V_BODY else ramp(LEATHER_RAMP, lum(c))
                if c[:3] == V_BODY and y1 - y <= 4:
                    col = mix(BODY, OUT, (5 - (y1 - y)) * 0.08)
            elif in_panel:
                if any(zone(nx, ny) != 2 for nx, ny in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1))):
                    col = INK                    # the sheet's ink border
                elif (x, y) in area:
                    col = gc._paper(RECESS, x, y, 4)
                elif c[:3] == V_BODY:
                    col = paper_at(x, y, paper)
                elif c[:3] == V_HI:
                    col = gc._paper(PAGE_LIT, x, y, 3)
                else:
                    col = ramp(PAPER_RAMP, lum(c))
            else:
                col = ramp(PAPER_RAMP, lum(c))
            out[x, y] = col + (c[3],)
    for slot in slots:
        draw_slot(out, src, slot, zone(slot[0], slot[1]) == 3, inside)
    return res


def sprite(im, name):
    """A sprite the client lays over a screen: ink on paper, pockets for wells, brass for a progress fill."""
    im = im.convert('RGBA')
    if any(name.startswith(p) for p in LEATHER_SPRITES):
        return screen(im, leather_only=True)
    w, h = im.size
    src = im.load()
    res = Image.new('RGBA', im.size, (0, 0, 0, 0))
    out = res.load()
    progress = any(p in name for p in PROGRESS)
    lit = 'highlighted' in name or 'selected' in name
    stops = GOLD_RAMP if progress else PAPER_RAMP
    area = set() if progress else recesses(src, w, h, set())
    for y in range(h):
        for x in range(w):
            c = src[x, y]
            if not c[3]:
                continue
            if c[:3] == V_BED and not lit:
                col = gc._paper(BED, x, y, 3)
            elif c[:3] == V_TAN and not lit:
                col = TAN
            elif not grey(c):
                # vanilla marks "under the pointer" and "picked" in lilac and blue: here that is brass
                col = ramp(LIT_RAMP, lum(c)) if lit else c[:3]
            elif c[:3] == V_BODY:
                col = gc._paper(PAGE, x, y, 4)
            elif (x, y) in area:
                col = gc._paper(RECESS, x, y, 4)
            else:
                col = ramp(stops, lum(c))
            out[x, y] = col + (c[3],)
    if stops is PAPER_RAMP:
        slots = find_slots(src, w, h)
        inside = set()
        for (sx, sy, sw, sh) in slots:
            for yy in range(sy, sy + sh):
                for xx in range(sx, sx + sw):
                    inside.add((xx, yy))
        # no ring: a sprite ends at the well's edge
        for (sx, sy, sw, sh) in slots:
            for yy in range(sy - 1, sy + sh + 1):
                for xx in range(sx - 1, sx + sw + 1):
                    inside.add((xx, yy))
        clip = Image.new('RGBA', (w + 2, h + 2), (0, 0, 0, 0))
        clip.paste(res, (1, 1))
        cpx = clip.load()

        class Shift:
            def __setitem__(self, key, value):
                cpx[key[0] + 1, key[1] + 1] = value

        for slot in slots:
            draw_slot(Shift(), src, slot, False, inside)
        res = clip.crop((1, 1, w + 1, h + 1))
    return res


def widget(im):
    """A button, slider or text field: vanilla's greys as leather, white (the pointer's outline) as brass."""
    im = im.convert('RGBA')
    src = im.load()
    res = Image.new('RGBA', im.size, (0, 0, 0, 0))
    out = res.load()
    for y in range(im.height):
        for x in range(im.width):
            c = src[x, y]
            if c[3]:
                out[x, y] = (ramp(WIDGET_RAMP, lum(c)) if grey(c) else c[:3]) + (c[3],)
    return res


def toast(im, stops):
    """A toast's plate: every texel by its lightness (the system toast is blue in vanilla), grain on parchment."""
    im = im.convert('RGBA')
    src = im.load()
    res = Image.new('RGBA', im.size, (0, 0, 0, 0))
    out = res.load()
    for y in range(im.height):
        for x in range(im.width):
            c = src[x, y]
            if not c[3]:
                continue
            col = ramp(stops, lum(c))
            if stops is TOAST_LIGHT and lum(c) >= 215:
                col = gc._paper(col, x, y, 4)
            out[x, y] = col + (c[3],)
    return res


def hotbar(im, stops):
    """A hotbar piece: opaque texels by their lightness, the see-through slot floor as ink."""
    im = im.convert('RGBA')
    src = im.load()
    res = Image.new('RGBA', im.size, (0, 0, 0, 0))
    out = res.load()
    for y in range(im.height):
        for x in range(im.width):
            c = src[x, y]
            if not c[3]:
                continue
            if c[3] < 255:
                out[x, y] = (OUT if lum(c) < 15 else TRAY) + (max(c[3], HOTBAR_GLASS) if stops is HOTBAR_RAMP else c[3],)
            else:
                out[x, y] = ramp(stops, lum(c)) + (255,)
    return res


def book(im):
    """The written book's page (book.png): vanilla's own shape as a parchment leaf in a leather cover."""
    im = im.convert('RGBA')
    w, h = im.size
    src = im.load()
    res = Image.new('RGBA', im.size, (0, 0, 0, 0))
    out = res.load()
    for y in range(h):
        for x in range(w):
            c = src[x, y]
            if not c[3]:
                continue
            level = lum(c)
            if level >= 200:
                col = gc._paper(mix(PAGE_DARK, PAGE, (level - 200) / 55.0), x, y, 4)
            elif level >= 120:
                col = mix(INK_SOFT, PAGE_DARK, (level - 120) / 80.0)
            elif level >= 50:
                col = mix(LEATHER_LO, LEATHER, (level - 50) / 70.0)
            else:
                col = mix(OUT, LEATHER_LO, level / 50.0)
            out[x, y] = col + (c[3],)
    return res


def save(im, *parts):
    path = os.path.join(GUI, *parts)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    im.save(path)


def main():
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    jar = zipfile.ZipFile(sys.argv[1])
    base = 'assets/minecraft/textures/gui/'

    def vanilla(path):
        return Image.open(io.BytesIO(jar.read(base + path)))

    done = {}
    for name in CONTAINERS:
        done[name] = screen(vanilla('container/%s.png' % name))
        save(done[name], 'container', name + '.png')
    save(screen(vanilla('recipe_book.png')), 'recipe_book.png')
    save(book(vanilla('book.png')), 'book.png')
    count = 0
    for folder in ('sprites/container/', 'sprites/recipe_book/', 'sprites/widget/'):
        for n in sorted(jar.namelist()):
            if not n.startswith(base + folder) or not n.endswith('.png'):
                continue
            leaf = n[len(base + folder):]
            if any(leaf.startswith(p) for p in SPRITE_SKIP) or (folder.endswith('recipe_book/')
                                                               and leaf.startswith('button')):
                continue
            draw = widget(vanilla(folder + leaf)) if folder.endswith('widget/') else sprite(vanilla(folder + leaf), leaf)
            save(draw, *(folder + leaf).split('/'))
            count += 1
            # the client reads a sprite's nine-slice .mcmeta from the pack that serves the png: it travels along
            if n + '.mcmeta' in jar.namelist():
                with open(os.path.join(GUI, *(folder + leaf + '.mcmeta').split('/')), 'wb') as meta:
                    meta.write(jar.read(n + '.mcmeta'))
    for name, stops in TOASTS.items():
        save(toast(vanilla('sprites/toast/%s.png' % name), stops), 'sprites', 'toast', name + '.png')
    for name, stops in HOTBAR.items():
        save(hotbar(vanilla('sprites/hud/%s.png' % name), stops), 'sprites', 'hud', name + '.png')
    print('book screens: %d screens, recipe book, written book, %d sprites' % (len(CONTAINERS), count))
    if len(sys.argv) > 2:
        preview(done, sys.argv[2])


def preview(done, path):
    """The screens side by side at 2x, sprites laid over the furnace as the client does."""
    names = ('inventory', 'crafting_table', 'furnace', 'generic_54', 'enchanting_table', 'brewing_stand',
             'villager', 'beacon', 'stonecutter', 'loom', 'hopper', 'horse', 'recipe_book', 'book')
    for extra in ('recipe_book', 'book'):
        done[extra] = Image.open(os.path.join(GUI, extra + '.png')).convert('RGBA')
    cols = 4
    cw, ch = 290, 236
    sheet = Image.new('RGBA', (cw * cols, ch * ((len(names) + cols - 1) // cols)), (38, 38, 44, 255))
    for i, name in enumerate(names):
        im = done[name].copy()
        if name == 'furnace':
            for leaf, at in (('furnace/burn_progress.png', (79, 34)), ('furnace/lit_progress.png', (56, 36))):
                over = Image.open(os.path.join(GUI, 'sprites', 'container', *leaf.split('/'))).convert('RGBA')
                im.alpha_composite(over, at)
        sheet.alpha_composite(im.crop((0, 0, 280, 226)), (5 + cw * (i % cols), 5 + ch * (i // cols)))
    sheet = sheet.resize((sheet.width * 2, sheet.height * 2), Image.NEAREST)
    sheet.save(path)


if __name__ == '__main__':
    main()
