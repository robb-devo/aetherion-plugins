#!/usr/bin/env python3
"""Casino cabinet art: the insides of the three casino pages, and the cabinet's own items.

    python gen_casino_art.py <pack_root> [preview_dir]     e.g. python gen_casino_art.py ../resourcepack

2026-12-02, Robb: the casino looked cheap (a parchment book page full of stained glass). Now it is a cabinet in the
Lullvane frame: the same stone panel, accent ring and title plate as every Manager page (gen_gui_chrome.render), but
night velvet with gold inlay inside instead of the book page, brass sockets under the marquee bulbs, a reel window
for Slots and the wheel drawn into the page for Roulette.

Pages: gen_gui_chrome.THEMES has casino (the floor, 3 rows), casino_slots and casino_roulette (6 rows); its render()
asks interior() here for the inside, so ``python gen_gui_chrome.py <pack_root>`` writes them with the others.
Slot numbers mirror CasinoGames / CasinoService (keep them in step).

Items (this script): 16 px, CustomModelData 8500.. on the stained glass the Java used before, so without the pack
the old glass shows. Lit bulbs and lamps breathe: animated textures, played by the client (no packets); the
server still chases the colours round the marquee every second and a half. Entries are merged into gui_icons.json
(run after gen_gui_icons.py, which rewrites that file).
"""
import json
import math
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_gui_chrome as gc  # noqa: E402
from gen_gui_chrome import OUT, hx, mix  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
NS = 'aetherion:item/gui/'

# ----------------------------------------------------------------------------- palette

VELVET = hx('#2c1528')
VELVET_HI = hx('#45213d')
VELVET_LO = hx('#160913')
LACQUER = hx('#1a0f18')
GLASS = hx('#2a2134')
GLASS_LO = hx('#0f0b14')
WOOD = hx('#6b2f1c')
WOOD_HI = hx('#9a4a2a')
WOOD_LO = hx('#3a160d')
FELT = hx('#1f6b3e')
FELT_LO = hx('#123f25')
WHITE = (255, 255, 255)


def cell(r, c):
    """Top-left of slot (r, c)'s 18 px frame."""
    return 7 + 18 * c, 17 + 18 * r


def centre(r, c):
    return 15.5 + 18 * c, 25.5 + 18 * r


def rc(slot):
    return divmod(slot, 9)


# ----------------------------------------------------------------------------- page pieces

def velvet(cv, th, g):
    """Tufted velvet over the container rows: a soft top light, diagonal seams every 12 px, a gold double rule."""
    x0, y0, x1, y1 = 3, 16, 172, g['cont_bot'] + 3
    for y in range(y0, y1 + 1):
        t = (y - y0) / max(1, y1 - y0)
        base = mix(mix(VELVET, VELVET_HI, 0.35), VELVET, min(1.0, t * 1.6))
        for x in range(x0, x1 + 1):
            edge = min(x - x0, x1 - x, y - y0, y1 - y)
            c = mix(base, VELVET_LO, 0.0 if edge >= 6 else (6 - edge) / 6.0 * 0.5)
            u, v = (x + y) % 12, (x - y) % 12
            if u == 0 or v == 0:
                c = mix(c, VELVET_LO, 0.55)
            elif u == 1 or v == 11:
                c = mix(c, VELVET_HI, 0.22)
            n = gc._grain(x, y) * 3
            cv.put(x, y, tuple(max(0, min(255, round(k + n))) for k in c))
    for k, c in ((0, th.acc_dim), (2, th.acc_faint)):
        cv.hline(x0 + k, x1 - k, y0 + k, c)
        cv.hline(x0 + k, x1 - k, y1 - k, c)
        cv.vline(x0 + k, y0 + k, y1 - k, c)
        cv.vline(x1 - k, y0 + k, y1 - k, c)
    for (cx, cy) in ((x0 + 5, y0 + 5), (x1 - 5, y0 + 5), (x0 + 5, y1 - 5), (x1 - 5, y1 - 5)):
        gc.draw_diamond(cv, cx, cy, 1, th.acc, th.acc_deep)


def _lit(dx, dy, reach):
    """0..1, brightest toward the top left."""
    return max(0.0, min(1.0, 0.5 - 0.5 * (dx + dy) / (reach * 1.414)))


def socket(cv, th, slot, radius=7.4):
    """A brass socket under a marquee bulb: dark well, a ring lit from the top left, a fine dark edge."""
    cx, cy = centre(*rc(slot))
    well = mix(LACQUER, OUT, 0.35)
    reach = int(radius) + 3
    for y in range(int(cy) - reach, int(cy) + reach + 1):
        for x in range(int(cx) - reach, int(cx) + reach + 1):
            dx, dy = x - cx, y - cy
            d = math.hypot(dx, dy)
            if d <= radius - 1.6:
                cv.put(x, y, mix(well, OUT, max(0.0, -dy / radius) * 0.5))
            elif d <= radius:
                cv.put(x, y, mix(th.acc_deep, th.acc_hi, _lit(dx, dy, radius)))
            elif d <= radius + 1.0:
                cv.put(x, y, OUT)


def medallion(cv, th, slot):
    """A larger socket for a game or a sign: two brass rings round a lacquered disc."""
    socket(cv, th, slot, radius=9.6)
    cx, cy = centre(*rc(slot))
    for y in range(int(cy) - 8, int(cy) + 9):
        for x in range(int(cx) - 8, int(cx) + 9):
            d = math.hypot(x - cx, y - cy)
            if 6.4 < d <= 7.2:
                cv.put(x, y, mix(th.acc_deep, th.acc_dim, _lit(x - cx, y - cy, 7)))


def button(cv, th, slot):
    """A lacquered plate with a brass edge under a button (back, bet, spin, ...)."""
    x, y = cell(*rc(slot))
    x1, y1 = x + 17, y + 17
    for yy in range(y, y1 + 1):
        for xx in range(x, x1 + 1):
            corner = min(xx - x, x1 - xx) + min(yy - y, y1 - yy)
            if corner < 2:
                continue
            on_edge = xx in (x, x1) or yy in (y, y1) or corner == 2
            if on_edge:
                cv.put(xx, yy, OUT)
            elif xx in (x + 1, x1 - 1) or yy in (y + 1, y1 - 1) or corner == 3:
                lit = yy == y + 1 or xx == x + 1
                cv.put(xx, yy, th.acc if lit else th.acc_deep)
            else:
                t = (yy - y) / 17.0
                cv.put(xx, yy, mix(mix(LACQUER, th.acc_deep, 0.35), LACQUER, t))


def lamp_rail(cv, th, slot):
    """Where a payline lamp sits: a short brass rail across the slot, its ends pointing at the reels."""
    cx, cy = centre(*rc(slot))
    y = int(cy)
    for x in range(int(cx) - 8, int(cx) + 9):
        cv.put(x, y - 5, OUT)
        cv.put(x, y + 5, OUT)
        cv.put(x, y - 4, th.acc_dim)
        cv.put(x, y + 4, th.acc_deep)
    for dy in range(-3, 4):
        for x in range(int(cx) - 8, int(cx) + 9):
            cv.put(x, y + dy, mix(LACQUER, OUT, 0.3))


def reel_window(cv, th, rows, cols):
    """The reels behind glass: a brass bezel, a dark strip per reel shaded like a drum, thin gaps between reels."""
    (r0, r1), (c0, c1) = rows, cols
    x0, y0 = cell(r0, c0)
    x1, y1 = cell(r1, c1)
    x0, y0, x1, y1 = x0 - 2, y0 - 2, x1 + 19, y1 + 19
    cv.rect(x0 - 1, y0 - 1, x1 + 1, y1 + 1, OUT)
    for k in range(2):
        for x in range(x0 + k, x1 - k + 1):
            cv.put(x, y0 + k, th.acc_hi if k == 0 else th.acc)
            cv.put(x, y1 - k, th.acc_deep if k == 0 else th.acc_dim)
        for y in range(y0 + k, y1 - k + 1):
            cv.put(x0 + k, y, th.acc if k == 0 else th.acc_dim)
            cv.put(x1 - k, y, th.acc_deep)
    gy0, gy1 = y0 + 2, y1 - 2
    mid = (gy0 + gy1) / 2.0
    half = (gy1 - gy0) / 2.0
    for c in range(c0, c1 + 1):
        sx, _ = cell(r0, c)
        for x in range(sx, sx + 18):
            across = abs(x - (sx + 8.5)) / 9.0
            for y in range(gy0, gy1 + 1):
                drum = ((y - mid) / half) ** 2
                col = mix(GLASS, GLASS_LO, min(1.0, 0.25 + across * 0.55 + drum * 0.45))
                if x == sx and c > c0:
                    col = mix(GLASS_LO, OUT, 0.5)
                cv.put(x, y, col)
    for x in range(x0 + 3, x1 - 2):
        cv.put(x, gy0, mix(GLASS, WHITE, 0.10))
    # payline ticks on the bezel at each reel row
    for r in range(r0, r1 + 1):
        _, sy = centre(r, 0)
        for x in (x0 - 1, x1 + 1):
            cv.put(x, int(sy), th.acc_hi)
            cv.put(x, int(sy) - 1, th.acc)
            cv.put(x, int(sy) + 1, th.acc)


def _rounded(x, y, x0, y0, x1, y1, r):
    """Inside a rounded rectangle?"""
    cx = min(max(x, x0 + r), x1 - r)
    cy = min(max(y, y0 + r), y1 - r)
    return (x - cx) ** 2 + (y - cy) ** 2 <= r * r


def wheel(cv, th):
    """Roulette from above: a mahogany bowl under the number track, the inner cone in wood, green felt round the
    ball's slot in the middle (the turret: a brass hub). Slots: RING_SLOTS, ROULETTE_WOOD, ROULETTE_FELT, BALL."""
    bx0, by0 = cell(0, 1)
    bx1, by1 = cell(4, 7)
    bx0, by0, bx1, by1 = bx0 - 3, by0 - 1, bx1 + 20, by1 + 19
    ix0, iy0 = cell(1, 2)
    ix1, iy1 = cell(3, 6)
    ix1, iy1 = ix1 + 17, iy1 + 17
    fx0, fy0 = cell(1, 3)
    fx1, fy1 = cell(3, 5)
    fx1, fy1 = fx1 + 17, fy1 + 17
    for y in range(by0 - 1, by1 + 2):
        for x in range(bx0 - 1, bx1 + 2):
            if not _rounded(x, y, bx0 - 1, by0 - 1, bx1 + 1, by1 + 1, 17):
                continue
            if not _rounded(x, y, bx0, by0, bx1, by1, 16):
                cv.put(x, y, OUT)
            elif not _rounded(x, y, bx0 + 1, by0 + 1, bx1 - 1, by1 - 1, 15):
                cv.put(x, y, mix(th.acc_deep, th.acc_hi, _lit(x - 88, y - 62, 70)))
            elif not _rounded(x, y, ix0 - 1, iy0 - 1, ix1 + 1, iy1 + 1, 9):
                # the number track: dark wood with brass frets on the slot seams
                t = gc._grain(x, y) * 4
                col = mix(WOOD_LO, OUT, 0.25)
                cv.put(x, y, tuple(max(0, min(255, round(k + t))) for k in col))
            elif not _rounded(x, y, ix0, iy0, ix1, iy1, 8):
                cv.put(x, y, th.acc_dim)
            elif not _rounded(x, y, fx0 - 1, fy0 - 1, fx1 + 1, fy1 + 1, 7):
                # the cone: polished wood, lit from the top left, grain along x
                t = _lit(x - 88, y - 62, 50)
                col = mix(WOOD_LO, WOOD_HI, 0.25 + 0.6 * t)
                g = gc._grain(x // 3, y) * 6
                cv.put(x, y, tuple(max(0, min(255, round(k + g))) for k in col))
            elif not _rounded(x, y, fx0, fy0, fx1, fy1, 6):
                cv.put(x, y, mix(th.acc_deep, th.acc, _lit(x - 88, y - 62, 30)))
            else:
                d = math.hypot(x - 87.5, y - 61.5)
                col = mix(FELT, FELT_LO, min(1.0, d / 34.0))
                if (x * 3 + y * 5) % 11 == 0:
                    col = mix(col, FELT_LO, 0.35)
                cv.put(x, y, col)
    # frets: a brass pin where two pockets of the track meet
    for slot in (2, 3, 4, 5, 6, 38, 39, 40, 41, 42):
        x, y = cell(*rc(slot))
        for yy in (y + 1, y + 16):
            cv.put(x, yy, th.acc)
    # the turret under the ball
    socket(cv, th, 22, radius=8.2)


# Slot numbers (CasinoGames / CasinoService).
LOBBY_LIGHTS = (0, 1, 2, 3, 4, 5, 6, 7, 8, 17, 26, 25, 24, 23, 21, 20, 19, 18, 9)
SLOTS_LIGHTS = (0, 2, 3, 5, 6, 8, 46, 48, 50, 52)
SLOTS_INFO = (1, 4, 7)
SLOTS_BUTTONS = (45, 47, 49, 51, 53)
ROULETTE_LIGHTS = (0, 1, 7, 8, 17, 26, 35, 44, 52, 50, 43, 37, 36, 27, 18, 9)
ROULETTE_BUTTONS = (45, 46, 47, 48, 49, 51, 53)


def interior(cv, th, g):
    velvet(cv, th, g)
    if th.key == 'casino':
        for slot in LOBBY_LIGHTS:
            socket(cv, th, slot)
        for slot in (11, 13, 15):
            medallion(cv, th, slot)
        button(cv, th, 22)
    elif th.key == 'casino_slots':
        reel_window(cv, th, (1, 4), (1, 7))
        for r in range(1, 5):
            lamp_rail(cv, th, 9 * r)
            lamp_rail(cv, th, 9 * r + 8)
        for slot in SLOTS_LIGHTS:
            socket(cv, th, slot)
        for slot in SLOTS_INFO:
            socket(cv, th, slot, radius=8.2)
        for slot in SLOTS_BUTTONS:
            button(cv, th, slot)
    elif th.key == 'casino_roulette':
        wheel(cv, th)
        for slot in ROULETTE_LIGHTS:
            socket(cv, th, slot)
        for slot in ROULETTE_BUTTONS:
            button(cv, th, slot)


# ----------------------------------------------------------------------------- items

N = 16


def _img(frames=1):
    return Image.new('RGBA', (N, N * frames), (0, 0, 0, 0))


def _put(im, x, y, c, a=255, frame=0):
    if 0 <= x < N and 0 <= y < N:
        im.putpixel((x, y + N * frame), (c[0], c[1], c[2], max(0, min(255, int(a)))))


# A bulb breathes: brightness per frame (the client blends between them).
BREATH = (1.0, 0.86, 0.72, 0.86)


def bulb(hexc, lit=True):
    c = hx(hexc)
    frames = len(BREATH) if lit else 1
    im = _img(frames)
    cx = cy = 7.5
    for f in range(frames):
        k = BREATH[f] if lit else 0.0
        for y in range(N):
            for x in range(N):
                d = math.hypot(x - cx, y - cy)
                if d <= 4.8:
                    if not lit:
                        col = mix(hx('#3a3340'), hx('#141018'), min(1.0, d / 4.8 + (y - cy) / 12))
                    else:
                        hot = mix(c, WHITE, 0.12 + 0.38 * k)
                        col = mix(hot, mix(c, (0, 0, 0), 0.22), min(1.0, (d / 4.8) ** 1.6))
                    if d > 4.0:
                        col = mix(col, OUT, 0.5)
                    _put(im, x, y, col, 255, f)
                elif lit and d <= 7.8:
                    a = 140 * k * (1.0 - (d - 4.8) / 3.0) ** 1.5
                    _put(im, x, y, mix(c, WHITE, 0.25), a, f)
        # glint, top left
        _put(im, 6, 5, mix(c, WHITE, 0.9) if lit else hx('#8a8296'), 255, f)
        _put(im, 5, 6, mix(c, WHITE, 0.7) if lit else hx('#5e5868'), 255, f)
        if not lit:
            _put(im, 7, 8, hx('#6a4a2a'), 255, f)
            _put(im, 8, 8, hx('#6a4a2a'), 255, f)
    return im


def lamp(hexc, lit=True, sparkle=False):
    """A payline lamp: a pill of coloured glass in a brass rim (the same on both sides of the reels)."""
    c = hx(hexc)
    frames = 4 if lit else 1
    im = _img(frames)
    x0, y0, x1, y1 = 1, 4, 14, 11
    for f in range(frames):
        k = BREATH[f] if lit else 0.0
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                if not _rounded(x, y, x0, y0, x1, y1, 3):
                    continue
                if not _rounded(x, y, x0 + 1, y0 + 1, x1 - 1, y1 - 1, 2):
                    _put(im, x, y, OUT, 255, f)
                    continue
                t = (y - y0) / (y1 - y0)
                if lit:
                    col = mix(mix(c, WHITE, 0.25 + 0.3 * k), mix(c, (0, 0, 0), 0.3), t)
                else:
                    col = mix(hx('#4a4452'), hx('#24202a'), t)
                _put(im, x, y, col, 255, f)
        for x in range(x0 + 3, x1 - 2):
            _put(im, x, y0 + 2, mix(c, WHITE, 0.85) if lit else hx('#6a6474'), 200 if lit else 160, f)
        if sparkle:
            sx = 4 + 2 * f
            _put(im, sx, 6, WHITE, 255, f)
            _put(im, sx - 1, 7, WHITE, 140, f)
            _put(im, sx + 1, 7, WHITE, 140, f)
            _put(im, sx, 8, WHITE, 140, f)
        if lit:
            for x in range(x0 + 2, x1 - 1):
                _put(im, x, y0 - 1, c, 60 * k, f)
                _put(im, x, y1 + 1, c, 60 * k, f)
    return im


QMARK = [".###.", "#...#", "....#", "...#.", "..#..", ".....", "..#.."]


def reel_blank():
    """An empty reel position before the first pull: a faint question mark on the dark reel."""
    im = _img()
    col = mix(hx('#e2c766'), GLASS, 0.55)
    for j, row in enumerate(QMARK):
        for i, ch in enumerate(row):
            if ch == '#':
                _put(im, 5 + i, 4 + j, col)
                _put(im, 6 + i, 5 + j, GLASS_LO, 160)
    return im


def veil(hexc, alpha, sparkle=False):
    """A tint over a slot (the felt after a spin: gold when you won, grey when you lost)."""
    c = hx(hexc)
    frames = 4 if sparkle else 1
    im = _img(frames)
    spots = ((3, 4), (11, 3), (7, 9), (13, 12), (2, 13))
    for f in range(frames):
        for y in range(N):
            for x in range(N):
                _put(im, x, y, c, alpha, f)
        if sparkle:
            for i, (sx, sy) in enumerate(spots):
                if (i + f) % 4 == 0:
                    _put(im, sx, sy, WHITE, 230, f)
                    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        _put(im, sx + dx, sy + dy, mix(c, WHITE, 0.6), 150, f)
    return im


# name: (cmd, material, image, frametime, frame order) — frame order shifts the breath so neighbours never pulse
# in step.
def items():
    return {
        'casino_bulb_off': (8500, 'black_stained_glass_pane', bulb('#ffffff', lit=False), 0, None),
        'casino_bulb_gold': (8501, 'yellow_stained_glass_pane', bulb('#ffd24a'), 7, [0, 1, 2, 3]),
        'casino_bulb_amber': (8502, 'orange_stained_glass_pane', bulb('#ff9a2e'), 7, [2, 3, 0, 1]),
        'casino_bulb_red': (8503, 'red_stained_glass_pane', bulb('#ff4a4a'), 7, [1, 2, 3, 0]),
        'casino_bulb_white': (8504, 'white_stained_glass_pane', bulb('#fff4dc'), 7, [3, 0, 1, 2]),
        'casino_bulb_pink': (8505, 'magenta_stained_glass_pane', bulb('#ff6ad0'), 7, [0, 1, 2, 3]),
        'casino_bulb_purple': (8506, 'purple_stained_glass_pane', bulb('#b07aff'), 7, [2, 3, 0, 1]),
        'casino_bulb_lime': (8507, 'lime_stained_glass_pane', bulb('#8af05a'), 7, [1, 2, 3, 0]),
        'casino_bulb_sky': (8508, 'light_blue_stained_glass_pane', bulb('#62d4ff'), 7, [3, 0, 1, 2]),
        'casino_lamp_yellow': (8510, 'yellow_stained_glass_pane', lamp('#ffd84a'), 10, [0, 1, 2, 3]),
        'casino_lamp_aqua': (8511, 'light_blue_stained_glass_pane', lamp('#5ad8ff'), 10, [1, 2, 3, 0]),
        'casino_lamp_red': (8512, 'red_stained_glass_pane', lamp('#ff5050'), 10, [2, 3, 0, 1]),
        'casino_lamp_lime': (8513, 'lime_stained_glass_pane', lamp('#86ee5a'), 10, [3, 0, 1, 2]),
        'casino_lamp_magenta': (8514, 'magenta_stained_glass_pane', lamp('#ff6ad8'), 10, [0, 1, 2, 3]),
        'casino_lamp_off': (8515, 'gray_stained_glass_pane', lamp('#808080', lit=False), 0, None),
        'casino_lamp_win': (8516, 'gold_block', lamp('#ffcc33', sparkle=True), 2, [0, 1, 2, 3]),
        'casino_reel_blank': (8520, 'light_gray_stained_glass_pane', reel_blank(), 0, None),
        'casino_felt_won': (8521, 'yellow_stained_glass_pane', veil('#ffd24a', 70, sparkle=True), 4, [0, 1, 2, 3]),
        'casino_veil': (8522, 'gray_stained_glass_pane', veil('#0c0a10', 130), 0, None),
    }


def write_items(root):
    tex = os.path.join(root, 'assets/aetherion/textures/item/gui')
    mdl = os.path.join(root, 'assets/aetherion/models/item/gui')
    os.makedirs(tex, exist_ok=True)
    os.makedirs(mdl, exist_ok=True)
    table = items()
    for name, (_cmd, _material, im, frametime, order) in table.items():
        im.save(os.path.join(tex, name + '.png'), optimize=True)
        meta = os.path.join(tex, name + '.png.mcmeta')
        if im.height > N:
            anim = {'frametime': frametime, 'interpolate': frametime >= 4}
            if order:
                anim['frames'] = order
            with open(meta, 'w', encoding='utf-8', newline='\n') as f:
                json.dump({'animation': anim}, f, indent=2)
                f.write('\n')
        elif os.path.exists(meta):
            os.remove(meta)
        with open(os.path.join(mdl, name + '.json'), 'w', encoding='utf-8', newline='\n') as f:
            json.dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': NS + name}}, f, indent=2)
            f.write('\n')
    # gui_icons.json: drop our old entries (8500..8599), add the current ones, keep everyone else's.
    path = os.path.join(HERE, 'gui_icons.json')
    with open(path, encoding='utf-8') as f:
        icons = json.load(f)
    for material in list(icons):
        icons[material] = [e for e in icons[material] if not 8500 <= e[0] <= 8599]
        if not icons[material]:
            del icons[material]
    for name, (cmd, material, _im, _ft, _order) in sorted(table.items(), key=lambda kv: kv[1][0]):
        icons.setdefault(material, []).append([cmd, NS + name])
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(icons, f, indent=2, sort_keys=True)
        f.write('\n')
    return table


# ----------------------------------------------------------------------------- preview

def first_frame(im):
    return im.crop((0, 0, N, N))


def preview(out_dir, table, stand_ins):
    """The three screens as the client would show them: the page from gen_gui_chrome, our items in their slots,
    flat coloured stand-ins for vanilla items (marked with a dot). 3x."""
    os.makedirs(out_dir, exist_ok=True)
    themes = {key: (label, accent, sigil, rows) for key, label, accent, sigil, rows, _g in gc.THEMES}
    for key, slots in stand_ins.items():
        label, accent, sigil, rows = themes[key]
        th = gc.make_theme(key, label, accent, sigil)
        page = gc.render(th, rows)
        g = gc.geometry(rows)
        w, h = 176 + 24, g['h'] + 24
        im = Image.new('RGBA', (w, h), (30, 30, 34, 255))
        im.alpha_composite(page.crop((gc.OX - 12, gc.OY - 12, gc.OX - 12 + w, gc.OY - 12 + h)))
        for slot, what in slots.items():
            x, y = cell(*rc(slot))
            x, y = x + 1 + 12, y + 1 + 12
            if what in table:
                im.alpha_composite(first_frame(table[what][2]), (x, y))
            else:
                stand = Image.new('RGBA', (N, N), (0, 0, 0, 0))
                col = hx(what)
                for yy in range(3, 13):
                    for xx in range(3, 13):
                        if (xx - 7.5) ** 2 + (yy - 7.5) ** 2 <= 26:
                            stand.putpixel((xx, yy), col + (255,))
                stand.putpixel((7, 7), (255, 255, 255, 255))
                im.alpha_composite(stand, (x, y))
        im = im.resize((w * 3, h * 3), Image.NEAREST)
        im.save(os.path.join(out_dir, 'casino_%s.png' % key))


def demo_slots():
    s = {}
    lights = ['casino_bulb_gold', 'casino_bulb_amber', 'casino_bulb_off']
    for i, slot in enumerate((0, 2, 3, 5, 6, 8, 52, 50, 48, 46)):
        s[slot] = lights[i % 3]
    s.update({1: '#c8a0ff', 4: '#d08a40', 7: '#ffd23a', 45: '#c0c0c0', 47: '#ffd23a', 49: '#e8e0c0', 51: '#8a6a4a',
              53: '#6ad0ff'})
    lamps = ['casino_lamp_red', 'casino_lamp_yellow', 'casino_lamp_aqua', 'casino_lamp_off']
    symbols = ['#e04050', '#ffd23a', '#40d070', '#7ae8f0', '#5a5260', '#fff8c0', '#ffb030', '#b08850']
    for r in range(4):
        s[9 * (r + 1)] = lamps[r]
        s[9 * (r + 1) + 8] = lamps[r]
        for c in range(7):
            s[9 * (r + 1) + c + 1] = symbols[(r * 3 + c * 5) % len(symbols)]
    return s


def demo_roulette():
    s = {}
    lights = ['casino_bulb_red', 'casino_bulb_gold', 'casino_bulb_off']
    for i, slot in enumerate(ROULETTE_LIGHTS):
        s[slot] = lights[i % 3]
    ring = (4, 5, 6, 16, 25, 34, 42, 41, 40, 39, 38, 28, 19, 10, 2, 3)
    for i, slot in enumerate(ring):
        s[slot] = '#3ad060' if i == 0 else ('#e03a3a' if i % 2 else '#2a2a30')
    s.update({22: '#f0f0f0', 45: '#c0c0c0', 46: '#e03a3a', 47: '#2a2a30', 48: '#3ad060', 49: '#ffd23a',
              51: '#8a6a4a', 53: '#ffd23a'})
    return s


def demo_lobby():
    s = {}
    lights = ['casino_bulb_gold', 'casino_bulb_amber', 'casino_bulb_off']
    for i, slot in enumerate(LOBBY_LIGHTS):
        s[slot] = lights[i % 3]
    s.update({11: '#d08a40', 13: '#c8a0ff', 15: '#e03a3a', 22: '#e04040'})
    return s


def main(root, preview_dir=None):
    table = write_items(root)
    print('casino: %d items, CMD %d..%d' % (len(table), min(v[0] for v in table.values()),
                                           max(v[0] for v in table.values())))
    if preview_dir:
        preview(preview_dir, table, {'casino': demo_lobby(), 'casino_slots': demo_slots(),
                                     'casino_roulette': demo_roulette()})


if __name__ == '__main__':
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    main(sys.argv[1], sys.argv[2] if len(sys.argv) > 2 else None)
