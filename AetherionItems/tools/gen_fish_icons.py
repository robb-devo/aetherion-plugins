#!/usr/bin/env python3
"""The Angler's Log's own fish: one 16 x 16 icon per isle species (Fishing, Skywater 2026-12-12).

    python gen_fish_icons.py <pack_root> [preview.png]     e.g. python gen_fish_icons.py ../resourcepack

Every fish swims to the right, lit from the top left like the menu icons (gen_gui_icons.py), with a dark outline
tinted toward its own colour. A species not in the player's Log yet shows as an ink silhouette of the same shape
(``fish_<id>_unknown``), so the book's pages hint at what is still out there.

Writes:
    assets/aetherion/textures/item/gui/fish/<icon>.png
    assets/aetherion/models/item/gui/fish/<icon>.json
    gui_icons.json (next to this script): minecraft:turtle_scute 8530 + i (the fish), 8550 + i (the silhouettes)

The order of SPECIES is the order of the Java enum de.aetherion.fishing.isle.Species: the code is 8530 + ordinal
(FishIcons.java reads it that way). Never reorder; add new species at the end.
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from px_art import grow, hx, mix  # noqa: E402

N = 16
MATERIAL = 'turtle_scute'
BASE = 8530
UNKNOWN = 8550
OUT = hx('#0a090e')
INK = hx('#3b2a1a')
INK_LIGHT = hx('#6a5238')


def mask():
    return np.zeros((N, N), bool)


def ellipse(cx, cy, rx, ry, front=1.0):
    """Texel centres inside; ``front`` < 1 makes the head end (right) blunter, > 1 pointier."""
    m = mask()
    for y in range(N):
        for x in range(N):
            dx = (x + 0.5 - cx) / rx
            dy = (y + 0.5 - cy) / ry
            if dx > 0:
                dx = abs(dx) ** front
            if dx * dx + dy * dy <= 1.0:
                m[y, x] = True
    return m


def tri(a, b, c):
    m = mask()
    (x1, y1), (x2, y2), (x3, y3) = a, b, c
    d = (y2 - y3) * (x1 - x3) + (x3 - x2) * (y1 - y3)
    if d == 0:
        return m
    for y in range(N):
        for x in range(N):
            px, py = x + 0.5, y + 0.5
            l1 = ((y2 - y3) * (px - x3) + (x3 - x2) * (py - y3)) / d
            l2 = ((y3 - y1) * (px - x3) + (x1 - x3) * (py - y3)) / d
            if l1 >= -0.02 and l2 >= -0.02 and 1 - l1 - l2 >= -0.02:
                m[y, x] = True
    return m


def dots(points):
    m = mask()
    for x, y in points:
        if 0 <= x < N and 0 <= y < N:
            m[y, x] = True
    return m


def line(x0, y0, x1, y1):
    m = mask()
    steps = max(abs(x1 - x0), abs(y1 - y0)) * 2 + 1
    for i in range(int(steps) + 1):
        t = i / steps
        x = int(round(x0 + (x1 - x0) * t))
        y = int(round(y0 + (y1 - y0) * t))
        if 0 <= x < N and 0 <= y < N:
            m[y, x] = True
    return m


def tail(join_x, cy, spread, fork=True, tip=0.5):
    """A tail fin from the body's end (``join_x``) back to the left edge, forked unless ``fork`` is False."""
    m = tri((join_x + 1.0, cy), (tip, cy - spread), (tip, cy + spread))
    if fork:
        m &= ~tri((tip - 0.5, cy), (tip + 2.6, cy - 0.6), (tip + 2.6, cy + 0.6))
    return m


class Fish:
    """Body + fins in their own colours, the eye, the pattern, then one outline round everything."""

    def __init__(self, top, mid, belly, fin, outline=None):
        self.top, self.mid, self.belly, self.fin = hx(top), hx(mid), hx(belly), hx(fin)
        self.outline = mix(hx(outline) if outline else self.top, OUT, 0.55)
        self.rgba = np.zeros((N, N, 4), np.uint8)
        self.body = mask()
        self.fins = mask()

    def paint(self, m, col, alpha=255):
        self.rgba[m, :3] = col
        self.rgba[m, 3] = alpha

    def shape(self, body, fins):
        self.body, self.fins = body, fins & ~body
        self.paint(self.fins, self.fin)
        ys = np.where(body.any(axis=1))[0]
        y0, y1 = (ys.min(), ys.max()) if len(ys) else (0, 0)
        span = max(1, y1 - y0)
        for y in range(N):
            for x in range(N):
                if body[y, x]:
                    t = (y - y0) / span
                    col = self.top if t < 0.34 else self.mid if t < 0.7 else self.belly
                    self.rgba[y, x, :3] = col
                    self.rgba[y, x, 3] = 255
        # a highlight texel along the back, light from the top left
        for x in range(N):
            col = np.where(body[:, x])[0]
            if len(col) >= 3 and x % 3 == 1:
                y = col.min() + 1
                self.rgba[y, x, :3] = mix(self.top, (255, 255, 255), 0.35)
        return self

    def put(self, m, col, alpha=255):
        m = m & (self.body | self.fins)
        self.paint(m, hx(col) if isinstance(col, str) else col, alpha)
        return self

    def eye(self, x, y, col='#0d0b10', glint=True):
        self.paint(dots([(x, y)]), hx(col))
        return self

    def done(self, glass=None, after=()):
        solid = self.rgba[..., 3] > 0
        ring = grow(solid) & ~solid
        self.rgba[ring, :3] = self.outline
        self.rgba[ring, 3] = 255
        if glass is not None:
            inner = solid & ~ring
            self.rgba[inner, 3] = glass
        # thin parts drawn over the outline (whiskers): one texel wide, no ring of their own
        for m, col in after:
            free = m & ~solid
            self.rgba[free, :3] = hx(col)
            self.rgba[free, 3] = 255
        return Image.fromarray(self.rgba, 'RGBA')


def standard(f, cx, cy, rx, ry, *, front=1.0, tail_spread=3.0, fork=True, dorsal=None, belly_fin=True, snout=None):
    body = ellipse(cx, cy, rx, ry, front)
    if snout:
        body |= tri((cx + rx - 1.0, cy - 0.6), (cx + rx - 1.0, cy + 0.9), (cx + rx + snout, cy + 0.2))
    fins = tail(cx - rx, cy, tail_spread, fork)
    if dorsal is not None:
        fins |= dorsal
    if belly_fin:
        fins |= tri((cx - 1.0, cy + ry - 0.6), (cx + 1.0, cy + ry - 0.6), (cx - 1.5, cy + ry + 1.4))
    f.shape(body, fins)
    return f


# ----------------------------------------------------------------------------- the species (Java enum order)

def silver_perch():
    f = Fish('#4f6b4a', '#9fb79a', '#e8efe0', '#e0742a')
    standard(f, 8.6, 8.0, 5.0, 3.0, dorsal=tri((6.0, 5.6), (10.5, 5.6), (7.0, 3.2)))
    f.put(dots([(6, y) for y in range(6, 10)] + [(8, y) for y in range(6, 10)] + [(10, y) for y in range(6, 10)]), '#2e3f2c')
    return f.eye(12, 7).done()


def mudgill_carp():
    f = Fish('#4a3a22', '#8a7240', '#d6c08a', '#6a5030')
    standard(f, 8.4, 8.0, 5.3, 3.6, front=0.9, dorsal=tri((5.5, 5.0), (10.0, 5.0), (6.5, 3.4)))
    f.put(dots([(7, 7), (9, 8), (6, 9), (10, 7)]), '#b89a58')
    return f.eye(12, 7).done(after=[(line(14, 10, 15, 12), '#3a2c18')])


def bluegill_bream():
    f = Fish('#1e4f7a', '#3f8fae', '#f0a040', '#2a6a8e')
    standard(f, 8.6, 8.0, 4.4, 4.2, front=0.9, tail_spread=3.2,
             dorsal=tri((6.0, 4.4), (10.5, 4.4), (6.5, 2.8)))
    f.put(dots([(11, 7), (11, 8)]), '#0d1a2a')
    f.put(dots([(7, 6), (9, 6), (8, 7)]), '#7fd0e6')
    return f.eye(12, 6).done()


def brook_trout():
    f = Fish('#3f5a32', '#8aa060', '#f3dcc0', '#c0603a')
    standard(f, 8.4, 8.0, 5.6, 2.8, dorsal=tri((6.5, 5.6), (9.5, 5.6), (7.5, 3.8)))
    f.put(dots([(5, 6), (7, 7), (9, 6), (11, 7), (6, 8)]), '#24331c')
    f.put(dots([(x, 9) for x in range(5, 12)]), '#e06a6a')
    return f.eye(12, 7).done()


def reed_pike():
    f = Fish('#2c4a22', '#6a8a3a', '#e0e2b0', '#4a6a2a')
    standard(f, 7.8, 8.0, 6.4, 2.2, front=1.4, tail_spread=2.6, snout=1.2,
             dorsal=tri((3.2, 6.2), (5.6, 6.2), (3.6, 4.6)))
    f.put(dots([(4, 7), (6, 8), (8, 7), (10, 8), (12, 7), (5, 8), (9, 8)]), '#c8d88a')
    return f.eye(13, 7).done()


def lantern_eel():
    f = Fish('#141a3a', '#283a6a', '#4a5a8a', '#283a6a')
    body = mask()
    for x in range(1, 15):
        cy = 8.0 + 1.6 * math.sin((x - 1) / 13.0 * math.pi * 1.6)
        for y in range(N):
            if abs(y + 0.5 - cy) <= (1.4 if x > 2 else 0.8):
                body[y, x] = True
    fins = mask()
    f.shape(body, fins)
    lights = []
    for x in (3, 6, 9, 12):
        col = np.where(body[:, x])[0]
        if len(col):
            lights.append((x, col.min()))
    f.put(dots(lights), '#ffe070')
    col = np.where(body[:, 14])[0]
    return f.eye(14, int(col.min()) if len(col) else 7, col='#ffd040').done()


def glasswing_dace():
    f = Fish('#5aa8b8', '#a8e0e8', '#e8fbff', '#d8f6ff')
    standard(f, 8.8, 8.0, 4.6, 2.3, dorsal=tri((7.0, 6.0), (9.5, 6.0), (7.5, 4.6)), belly_fin=False)
    wing = tri((9.0, 8.4), (11.0, 8.4), (6.0, 12.6))
    f.fins |= wing & ~f.body
    f.paint(wing & ~f.body, hx('#cdf2ff'), 200)
    f.put(dots([(x, 8) for x in range(6, 12)]), '#ffffff')
    return f.eye(12, 7).done(glass=215)


def deepwater_gar():
    f = Fish('#2a3a3a', '#58706a', '#b8c8b0', '#3a4a48')
    standard(f, 7.4, 8.0, 5.8, 1.9, tail_spread=2.4, snout=3.0, fork=False,
             dorsal=tri((2.6, 6.6), (4.6, 6.6), (2.8, 5.2)))
    f.put(dots([(4, 8), (6, 7), (8, 8), (10, 7)]), '#1c2828')
    return f.eye(11, 7).done()


def bell_snapper():
    f = Fish('#8a1e2a', '#d2505a', '#f6c0b0', '#e0806a')
    standard(f, 8.4, 8.2, 5.0, 3.4, front=0.8, dorsal=tri((5.0, 5.4), (10.5, 5.0), (6.0, 2.8)))
    f.put(dots([(7, 7), (8, 6), (9, 7)]), '#f6e070')
    return f.eye(12, 7).done()


def cliff_grayling():
    f = Fish('#4a4060', '#8a84a8', '#e0dcea', '#7a5aa0')
    standard(f, 8.6, 8.4, 5.2, 2.6, dorsal=tri((4.0, 6.6), (11.0, 6.4), (5.0, 1.6)))
    f.put(dots([(6, 8), (8, 9), (10, 8)]), '#3a3050')
    return f.eye(12, 8).done()


def ember_koi():
    f = Fish('#a02a10', '#ec6a26', '#ffd2a0', '#ffb648')
    standard(f, 8.6, 8.0, 5.0, 3.0, dorsal=tri((6.0, 5.6), (10.0, 5.6), (7.0, 3.6)))
    f.put(dots([(6, 7), (7, 7), (7, 6), (10, 8), (11, 8)]), '#fff2e0')
    return f.eye(12, 7).done()


def cloudscale_char():
    f = Fish('#3a5a8a', '#8ab0e0', '#f8c8d0', '#c8d8f0')
    standard(f, 8.4, 8.0, 5.4, 2.8, dorsal=tri((6.5, 5.6), (9.5, 5.6), (7.5, 3.8)))
    f.put(dots([(5, 7), (6, 7), (9, 6), (10, 6), (10, 7)]), '#ffffff')
    return f.eye(12, 7).done()


def mirrorback_sturgeon():
    f = Fish('#3a4250', '#7a8698', '#d8dde4', '#4a5260')
    standard(f, 7.8, 8.2, 6.2, 2.4, tail_spread=2.8, snout=1.4,
             dorsal=tri((3.0, 6.4), (5.0, 6.4), (3.2, 4.8)))
    f.put(dots([(x, 6) for x in range(4, 13, 2)]), '#f4f8ff')
    f.put(dots([(x, 8) for x in range(5, 12, 3)]), '#c6d3e3')
    return f.eye(12, 7).done()


def old_whiskers():
    f = Fish('#2e2418', '#5e4a30', '#a8906a', '#3e3020')
    standard(f, 8.0, 8.4, 6.0, 3.0, front=0.7, tail_spread=2.8, fork=False,
             dorsal=tri((7.0, 5.8), (9.0, 5.8), (7.6, 4.0)))
    whiskers = line(15, 9, 15, 13) | line(14, 11, 13, 14) | line(15, 7, 15, 5)
    return f.eye(12, 7, col='#f0d070').done(after=[(whiskers, '#1e180e')])


def wishing_koi():
    f = Fish('#c8b890', '#f4efe0', '#ffffff', '#f6d470')
    standard(f, 8.6, 8.0, 5.0, 3.0, dorsal=tri((6.0, 5.6), (10.0, 5.6), (7.0, 3.6)))
    f.put(dots([(6, 6), (7, 6), (7, 7), (10, 8), (11, 7), (9, 9)]), '#e0a23c')
    return f.eye(12, 7).done()


def silverrun_herring():
    f = Fish('#1c3a6a', '#8aa8d0', '#f4f8ff', '#86d0ff')
    standard(f, 8.8, 8.0, 5.0, 2.0, tail_spread=2.6, belly_fin=False)
    f.put(dots([(x, 7) for x in range(6, 13, 2)]), '#ffffff')
    return f.eye(12, 7).done()


def goldscale_emperor():
    f = Fish('#7a3a1c', '#e0a23c', '#fff6cf', '#f6d470')
    crown = tri((5.0, 5.0), (6.4, 5.0), (5.2, 2.2)) | tri((7.0, 4.8), (8.4, 4.8), (7.6, 1.6)) | tri((9.0, 5.0), (10.4, 5.0), (9.8, 2.2))
    standard(f, 8.4, 8.2, 5.4, 3.4, front=0.9, dorsal=crown)
    f.put(dots([(6, 7), (8, 6), (10, 7), (7, 9), (9, 9)]), '#fff6cf')
    f.put(dots([(5, 3), (7, 2), (9, 3)]), '#fff2a8')
    return f.eye(12, 7, col='#5a0e0a').done()


def pale_ghost():
    f = Fish('#a8b8d0', '#e0e8f4', '#ffffff', '#cdd8ea')
    standard(f, 8.4, 8.0, 5.4, 3.0, dorsal=tri((6.0, 5.6), (10.0, 5.6), (6.8, 3.6)))
    f.put(dots([(7, 7), (9, 8), (5, 8)]), '#c0d0e8')
    return f.eye(12, 7, col='#5fdcff').done(glass=190)


SPECIES = (
    ('silver_perch', silver_perch), ('mudgill_carp', mudgill_carp), ('bluegill_bream', bluegill_bream),
    ('brook_trout', brook_trout), ('reed_pike', reed_pike), ('lantern_eel', lantern_eel),
    ('glasswing_dace', glasswing_dace), ('deepwater_gar', deepwater_gar), ('bell_snapper', bell_snapper),
    ('cliff_grayling', cliff_grayling), ('ember_koi', ember_koi), ('cloudscale_char', cloudscale_char),
    ('mirrorback_sturgeon', mirrorback_sturgeon), ('old_whiskers', old_whiskers), ('wishing_koi', wishing_koi),
    ('silverrun_herring', silverrun_herring), ('goldscale_emperor', goldscale_emperor), ('pale_ghost', pale_ghost),
)


def silhouette(im):
    """Not in the Log yet: the same fish in ink, a lighter ink inside, like a print on the page."""
    a = np.asarray(im).copy()
    solid = a[..., 3] > 0
    inner = solid & ~(grow(~solid) & solid)
    a[solid, :3] = INK
    a[inner, :3] = INK_LIGHT
    a[solid, 3] = 255
    return Image.fromarray(a, 'RGBA')


def main(root, preview=None):
    tex = os.path.join(root, 'assets/aetherion/textures/item/gui/fish')
    mdl = os.path.join(root, 'assets/aetherion/models/item/gui/fish')
    os.makedirs(tex, exist_ok=True)
    os.makedirs(mdl, exist_ok=True)
    rows = []
    images = []

    def write(name, im, cmd):
        im.save(os.path.join(tex, name + '.png'), optimize=True)
        with open(os.path.join(mdl, name + '.json'), 'w', encoding='utf-8', newline='\n') as f:
            json.dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': 'aetherion:item/gui/fish/' + name}},
                      f, indent=2)
            f.write('\n')
        rows.append([cmd, 'aetherion:item/gui/fish/' + name])
        images.append(im)

    for i, (name, draw) in enumerate(SPECIES):
        im = draw()
        write('fish_' + name, im, BASE + i)
        write('fish_' + name + '_unknown', silhouette(im), UNKNOWN + i)

    path = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'gui_icons.json')
    with open(path, encoding='utf-8') as f:
        merged = {material: [list(e) for e in entries] for material, entries in json.load(f).items()}
    mine = {r[0]: r for r in rows}
    kept = [e for e in merged.get(MATERIAL, []) if e[0] not in mine]
    clash = [e for e in kept if BASE <= e[0] < UNKNOWN + 20]
    if clash:
        raise SystemExit('codes already taken on %s: %s' % (MATERIAL, clash))
    merged[MATERIAL] = sorted(kept + rows, key=lambda e: e[0])
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(merged, f, indent=2, sort_keys=True)
        f.write('\n')
    if preview:
        sheet(images, preview)
    print('%d fish icons written (%s %d..%d, %d..%d)' % (len(rows), MATERIAL, BASE, BASE + len(SPECIES) - 1,
                                                         UNKNOWN, UNKNOWN + len(SPECIES) - 1))


def sheet(images, path, scale=6):
    cols = 6
    cell = 18 * scale
    rows = (len(images) + cols - 1) // cols
    im = Image.new('RGBA', (cols * cell, rows * cell), (210, 188, 148, 255))
    for k, icon in enumerate(images):
        x, y = (k % cols) * cell, (k // cols) * cell
        im.alpha_composite(icon.resize((16 * scale, 16 * scale), Image.NEAREST), (x + scale, y + scale))
    im.save(path)


if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) > 1 else 'out', sys.argv[2] if len(sys.argv) > 2 else None)
