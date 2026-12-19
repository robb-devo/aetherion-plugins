#!/usr/bin/env python3
"""A look at the doors (door_props.py) as the game puts them together from the pack, without a client: reads the
blockstates and block models it wrote, builds a stone wall with one double door per design (facing south, the
pair paired as the game pairs it: west leaf hinge=right, east leaf hinge=left), and draws it shut and open.

    python door_preview.py <out.png> [open fraction 0..1, default: two rows, shut and open]

Textured faces cut into texels, painter's order, simple direction light: close enough to judge shape, colour and
which way a leaf stands, not the game's renderer. Vanilla textures come from MC_CLIENT_JAR (a 1.21.1 client jar;
it also looks for client-1.21.1.jar beside the clone), like prop_preview.py.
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
ASSETS = os.path.normpath(os.path.join(HERE, '..', 'resourcepack', 'assets'))
JAR = os.environ.get('MC_CLIENT_JAR') or next(
    (p for p in (os.path.normpath(os.path.join(HERE, *(['..'] * n), 'client-1.21.1.jar')) for n in (3, 4))
     if os.path.isfile(p)), None)
_jar = zipfile.ZipFile(JAR) if JAR else None
_tex = {}
def tex(ref):
    if ref in _tex:
        return _tex[ref]
    ns, path = ref.split(':', 1)
    local = os.path.join(ASSETS, ns, 'textures', path + '.png')
    if os.path.isfile(local):
        img = Image.open(local)
    else:
        img = Image.open(io.BytesIO(_jar.read('assets/%s/textures/%s.png' % (ns, path))))
    img = img.convert('RGBA')
    arr = np.asarray(img.crop((0, 0, img.width, img.width))).copy()
    _tex[ref] = arr
    return arr


def rot_y(deg, about):
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    M = np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])
    p = np.array(about, float)
    return lambda v: (v - p) @ M.T + p


def _elem_rot(e):
    r = e.get('rotation')
    if not r:
        return lambda v: v
    a = math.radians(r['angle'])
    c, s = math.cos(a), math.sin(a)
    M = {'x': [[1, 0, 0], [0, c, -s], [0, s, c]], 'y': [[c, 0, s], [0, 1, 0], [-s, 0, c]],
         'z': [[c, -s, 0], [s, c, 0], [0, 0, 1]]}[r['axis']]
    M = np.array(M)
    o = np.array(r['origin'], float)
    return lambda v: (v - o) @ M.T + o


# face -> corners (u1v1, u2v1, u1v2) as (x,y,z) picks from (from, to): 0 = from, 1 = to
FACES = {
    'north': ((1, 1, 0), (0, 1, 0), (1, 0, 0)), 'south': ((0, 1, 1), (1, 1, 1), (0, 0, 1)),
    'east': ((1, 1, 1), (1, 1, 0), (1, 0, 1)), 'west': ((0, 1, 0), (0, 1, 1), (0, 0, 0)),
    'up': ((0, 1, 0), (1, 1, 0), (0, 1, 1)), 'down': ((0, 0, 1), (1, 0, 1), (0, 0, 0)),
}


class Scene:
    def __init__(self):
        self.quads = []      # (depth, poly2d-later: 4x3 points, rgb)

    def add_model(self, textures, elements, xf):
        """xf: leaf/model space point array (n,3) -> world (n,3)."""
        for e in elements:
            f, t = np.array(e['from'], float), np.array(e['to'], float)
            er = _elem_rot(e)
            for name, face in e['faces'].items():
                pick = FACES[name]
                c = [np.array([(f, t)[k][i] for i, k in enumerate(p)]) for p in pick]
                c00, c10, c01 = [xf(er(x[None]))[0] for x in c]
                ref = face['texture']
                ref = textures[ref[1:]] if ref.startswith('#') else ref
                self._face(c00, c10, c01, tex(ref), face['uv'])

    def add_cube(self, lo, hi, ref, faces=('north', 'south', 'east', 'west', 'up', 'down')):
        e = {'from': lo, 'to': hi, 'faces': {}}
        for d in faces:
            e['faces'][d] = {'texture': ref, 'uv': [0, 0, 16, 16]}
        self.add_model({}, [e], lambda v: v)

    def _face(self, c00, c10, c01, img, uv):
        du, dv = c10 - c00, c01 - c00
        n = np.cross(dv, du)
        ln = np.linalg.norm(n)
        if ln < 1e-9:
            return
        n = n / ln
        W = img.shape[0]
        u1, v1, u2, v2 = uv
        nu = max(1, int(round(abs(u2 - u1) * W / 16)))
        nv = max(1, int(round(abs(v2 - v1) * W / 16)))
        nu, nv = min(nu, 64), min(nv, 64)
        for i in range(nu):
            for j in range(nv):
                tu = u1 + (u2 - u1) * (i + 0.5) / nu
                tv = v1 + (v2 - v1) * (j + 0.5) / nv
                px = img[min(W - 1, int(tv * W / 16)) % W, min(W - 1, int(tu * W / 16)) % W]
                if px[3] < 128:
                    continue
                a, b = i / nu, (i + 1) / nu
                cc, d = j / nv, (j + 1) / nv
                q = [c00 + du * a + dv * cc, c00 + du * b + dv * cc, c00 + du * b + dv * d, c00 + du * a + dv * d]
                self.quads.append((np.array(q), n, px[:3].astype(float)))

    def render(self, size, yaw, pitch, center, scale, bg=(28, 30, 38), light=(-0.45, 0.8, 0.55)):
        W, H = size[0] * 2, size[1] * 2
        a, b = math.radians(yaw), math.radians(pitch)
        L = np.array(light, float)
        L /= np.linalg.norm(L)
        view = np.array([-math.sin(a) * math.cos(b), math.sin(b), math.cos(a) * math.cos(b)])  # towards camera
        img = Image.new('RGB', (W, H), bg)
        dr = ImageDraw.Draw(img)
        items = []
        cen = np.array(center, float)
        for q, n, rgb in self.quads:
            if np.dot(n, view) <= 1e-4:
                continue
            p = q - cen
            x = p[:, 0] * math.cos(a) + p[:, 2] * math.sin(a)
            z = -p[:, 0] * math.sin(a) + p[:, 2] * math.cos(a)
            y = p[:, 1] * math.cos(b) - z * math.sin(b)
            depth = (p[:, 1] * math.sin(b) + z * math.cos(b)).mean()
            sh = 0.5 + 0.5 * max(0.0, float(np.dot(n, L)))
            sh *= {True: 1.0}.get(n[1] > 0.9, 0.92)
            col = tuple(int(min(255, c * sh)) for c in rgb)
            pts = [(W / 2 + xx * scale * 2, H / 2 - yy * scale * 2) for xx, yy in zip(x, y)]
            items.append((depth, pts, col))
        items.sort(key=lambda t: t[0])
        for _, pts, col in items:
            dr.polygon(pts, fill=col, outline=col)
        return img.resize(size, Image.LANCZOS)


def load_model(ref):
    ns, path = ref.split(':', 1)
    with open(os.path.join(ASSETS, ns, 'models', path + '.json'), encoding='utf-8') as f:
        return json.load(f)


def place(model, y, at):
    """A block model turned like a blockstate's y (clockwise seen from above, about the block's middle), at a block."""
    k = (y // 90) % 4
    base = np.array(at, float)

    def xf(v):
        v = v.copy()
        for _ in range(k):
            v[:, 0], v[:, 2] = 16 - v[:, 2], v[:, 0].copy()
        return v + base
    return xf


def wall_scene(designs, opened):
    s = Scene()
    types = {d: t for t, d in (('oak_door', 'cottage'), ('spruce_door', 'townhouse'),
                                ('dark_oak_door', 'keep'), ('warped_door', 'harbour'))}
    ops = [16 + i * 48 for i in range(len(designs))]
    width = 16 + len(designs) * 48
    for bx in range(0, width, 16):
        for by in range(0, 48, 16):
            if any(o <= bx < o + 32 for o in ops) and by < 32:
                continue
            s.add_cube([bx, by, 0], [bx + 16, by + 16, 16], V + 'stone_bricks', ['north', 'up', 'east', 'west'])
        for bz in (-48, -32, -16):
            s.add_cube([bx, -16, bz], [bx + 16, 0, bz + 16], V + 'polished_andesite', ['up'])
        for bz in (0, 16, 32, 48):
            s.add_cube([bx, -16, bz], [bx + 16, 0, bz + 16], V + 'spruce_planks', ['up'])
        for by in range(0, 48, 16):
            s.add_cube([bx, by, 64], [bx + 16, by + 16, 80], V + 'dark_oak_planks', ['north'])
    for o, design in zip(ops, designs):
        with open(os.path.join(ASSETS, 'minecraft', 'blockstates', types[design] + '.json'), encoding='utf-8') as f:
            variants = json.load(f)['variants']
        for bx, hinge in ((o, 'right'), (o + 16, 'left')):
            v = variants['facing=south,half=lower,hinge=%s,open=%s' % (hinge, 'true' if opened else 'false')]
            m = load_model(v['model'])
            s.add_model(m['textures'], m['elements'], place(m, v.get('y', 0), (bx, 0, 0)))
    return s, width


V = 'minecraft:block/'


def main():
    out = sys.argv[1]
    designs = ['cottage', 'townhouse', 'harbour', 'keep']
    rows = []
    for opened in (False, True):
        s, w = wall_scene(designs, opened)
        rows.append(s.render((1200, 520), 156, 22, (w / 2, 20, 8), 5.0))
    sheet = Image.new('RGB', (1200, 1040))
    for i, r in enumerate(rows):
        sheet.paste(r, (0, i * 520))
    sheet.save(out)
    print('wrote', out)


if __name__ == '__main__':
    main()
