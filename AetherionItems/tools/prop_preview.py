#!/usr/bin/env python3
"""A quick look at world prop models without a client: draws item models (boxes with textures and the element
rotations the game allows) from one angle onto a contact sheet.

    python prop_preview.py <out.png> name [name ...]       names of models under models/item/world

Not the game's renderer: no smooth light, uv only roughly as the game maps it. Good enough to see a shape, its
proportions and its colours before the pack is built. Vanilla textures come from MC_CLIENT_JAR (a 1.21.1 client
jar; it also looks for client-1.21.1.jar beside the clone).
"""
import io
import json
import math
import os
import sys
import zipfile

import numpy as np
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.normpath(os.path.join(HERE, '..', 'resourcepack', 'assets'))
JAR = os.environ.get('MC_CLIENT_JAR') or next(
    (p for p in (os.path.normpath(os.path.join(HERE, *(['..'] * n), 'client-1.21.1.jar')) for n in (3, 4))
     if os.path.isfile(p)), None)
TILE = 360
STEP = 0.25
_tex = {}
_jar = None


def texture(ref):
    """A texture as an RGBA array (the first frame of an animated one)."""
    global _jar
    if ref in _tex:
        return _tex[ref]
    ns, path = ref.split(':', 1) if ':' in ref else ('minecraft', ref)
    img = None
    local = os.path.join(PACK, ns, 'textures', path + '.png')
    if os.path.isfile(local):
        img = Image.open(local)
    elif JAR:
        _jar = _jar or zipfile.ZipFile(JAR)
        try:
            img = Image.open(io.BytesIO(_jar.read('assets/%s/textures/%s.png' % (ns, path))))
        except KeyError:
            img = None
    if img is None:
        arr = np.full((16, 16, 4), (255, 0, 255, 255), np.uint8)
    else:
        img = img.convert('RGBA')
        arr = np.asarray(img.crop((0, 0, img.width, img.width)))
    _tex[ref] = arr
    return arr


def load(name):
    with open(os.path.join(PACK, 'aetherion', 'models', 'item', 'world', name + '.json'), encoding='utf-8') as f:
        m = json.load(f)
    if 'parent' in m and 'elements' not in m:
        base = load(m['parent'].split('/')[-1])
        tex = dict(base['textures'])
        tex.update(m.get('textures', {}))
        return {'textures': tex, 'elements': base['elements']}
    return m


FACES = {  # face -> (fixed axis, its side, u axis, v axis, shade)
    'up': (1, 1, 0, 2, 1.0), 'down': (1, 0, 0, 2, 0.5), 'north': (2, 0, 0, 1, 0.72), 'south': (2, 1, 0, 1, 0.86),
    'west': (0, 0, 2, 1, 0.62), 'east': (0, 1, 2, 1, 0.78),
}


def points(model):
    pts, cols = [], []
    tex = model['textures']
    for e in model['elements']:
        frm, to = np.array(e['from'], float), np.array(e['to'], float)
        for face, spec in e.get('faces', {}).items():
            fixed, side, ua, va, shade = FACES[face]
            ref = spec['texture']
            while ref.startswith('#'):
                ref = tex.get(ref[1:], 'missing')
            t = texture(ref)
            nu = max(2, int((to[ua] - frm[ua]) / STEP) + 1)
            nv = max(2, int((to[va] - frm[va]) / STEP) + 1)
            gu, gv = np.meshgrid(np.linspace(0, 1, nu), np.linspace(0, 1, nv))
            p = np.zeros((nv, nu, 3))
            p[..., ua] = frm[ua] + gu * (to[ua] - frm[ua])
            p[..., va] = frm[va] + gv * (to[va] - frm[va])
            p[..., fixed] = to[fixed] if side else frm[fixed]
            u0, v0, u1, v1 = spec.get('uv', [0, 0, 16, 16])
            tu = u0 + gu * (u1 - u0)
            if face in ('north', 'east'):              # the game lays these from +x (+z) back, as seen from outside:
                tu = u1 - gu * (u1 - u0)               # a lettered board read mirrored from its north side before
            tv = (v1 - gv * (v1 - v0)) if va == 1 else (v0 + gv * (v1 - v0))
            n = t.shape[0]
            c = t[np.clip((tv / 16.0 * n).astype(int), 0, n - 1), np.clip((tu / 16.0 * n).astype(int), 0, n - 1)]
            keep = c[..., 3] > 127
            if not e.get('shade', True):
                shade = 1.0
            p, c = p[keep], c[keep][:, :3] * shade
            rot = e.get('rotation')
            if rot and rot.get('angle'):
                a = math.radians(rot['angle'])
                o = np.array(rot['origin'], float)
                q = p - o
                i, j = {'x': (1, 2), 'y': (2, 0), 'z': (0, 1)}[rot['axis']]
                qi, qj = q[:, i] * math.cos(a) - q[:, j] * math.sin(a), q[:, i] * math.sin(a) + q[:, j] * math.cos(a)
                q[:, i], q[:, j] = qi, qj
                p = q + o
            pts.append(p)
            cols.append(c)
    return np.concatenate(pts), np.concatenate(cols)


def draw(name, yaw=-32.0, pitch=24.0):
    p, c = points(load(name))
    p = p - np.array([8.0, 8.0, 8.0])
    a, b = math.radians(yaw), math.radians(pitch)
    x = p[:, 0] * math.cos(a) + p[:, 2] * math.sin(a)
    z = -p[:, 0] * math.sin(a) + p[:, 2] * math.cos(a)
    y = p[:, 1] * math.cos(b) - z * math.sin(b)
    depth = p[:, 1] * math.sin(b) + z * math.cos(b)
    span = max(x.max() - x.min(), y.max() - y.min(), 12.0)
    s = (TILE - 50) / span
    px = ((x - (x.max() + x.min()) / 2) * s + TILE / 2).astype(int)
    py = (TILE / 2 + 10 - (y - (y.max() + y.min()) / 2) * s).astype(int)
    img = np.full((TILE, TILE, 3), (226, 220, 206), np.uint8)
    order = np.argsort(depth)
    ok = (px >= 0) & (px < TILE - 1) & (py >= 0) & (py < TILE - 1)
    order = order[ok[order]]
    r = max(1, int(math.ceil(s * STEP)))
    for dx in range(r):
        for dy in range(r):
            img[py[order] + dy, px[order] + dx] = np.clip(c[order], 0, 255).astype(np.uint8)
    return Image.fromarray(img)


def main():
    out, names = sys.argv[1], sys.argv[2:]
    cols = min(6, len(names))
    rows = (len(names) + cols - 1) // cols
    sheet = Image.new('RGB', (cols * TILE, rows * TILE), (226, 220, 206))
    dr = ImageDraw.Draw(sheet)
    for i, name in enumerate(names):
        sheet.paste(draw(name), ((i % cols) * TILE, (i // cols) * TILE))
        dr.text(((i % cols) * TILE + 8, (i // cols) * TILE + 6), name, fill=(40, 30, 24))
    sheet.save(out)
    print('wrote', out)


if __name__ == '__main__':
    main()
