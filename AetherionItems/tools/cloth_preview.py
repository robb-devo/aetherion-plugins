#!/usr/bin/env python3
"""Offline preview of the waving cloth (cloth_props.py): the shader's vertex maths run in Python on the real models.

    python cloth_preview.py OUT_DIR [--seconds 4] [--fps 15]

For each model below it bakes the faces like the 1.21.1 client (face UVs pulled toward their middle by 4 / atlas
size, sprites stitched side by side into a 1024 texel atlas, smaller than the live one), runs the vertex shader's cloth lookup (cloth_move) on
every vertex against that atlas, moves the cloth with the same wave as the GLSL, and draws the frames with a small
z-buffer rasteriser (nearest texels, alpha < 0.1 discarded, the game's two item lights). It checks on the way that
no vertex that is not cloth is ever moved, and that the staff edge (w = 0) and both faces of a strip stay together.

Writes flags_wave.gif (the animation), flags_still.png (the new models at rest next to the old ones from git
revision OLD_REV: the same look) and prints what it checked.
"""
import io
import json
import math
import os
import subprocess
import sys
import zipfile

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import cloth_props as C  # noqa: E402

REPO = os.path.normpath(os.path.join(HERE, '..', '..'))
PACK = C.PACK_ROOT
CLIENT_JAR = os.environ.get('MC_CLIENT_JAR')        # the vanilla textures (minecraft:block/...)
OLD_REV = '1dd68df'
MODELS = (('pennant_town', 0.0), ('banner_pole_town', 0.0), ('bunting', 0.0), ('cog_pennant', 0.0),
          ('banner_town', 0.0), ('pennant_arena', 40.0))
TAU = 2.0 * math.pi
L0 = np.array([0.2, 1.0, -0.7]) / np.linalg.norm([0.2, 1.0, -0.7])
L1 = np.array([-0.2, 1.0, 0.7]) / np.linalg.norm([-0.2, 1.0, 0.7])


# ------------------------------------------------------------------------------------------------- loading
def _read_model(name, rev=None):
    rel = 'AetherionItems/resourcepack/assets/aetherion/models/item/world/%s.json' % name
    if rev:
        return json.loads(subprocess.run(['git', '-C', REPO, 'show', '%s:%s' % (rev, rel)], check=True,
                                         capture_output=True, text=True).stdout)
    with open(os.path.join(REPO, rel)) as f:
        return json.load(f)


def load_model(name, rev=None):
    m = _read_model(name, rev)
    tex = dict(m.get('textures', {}))
    els = m.get('elements')
    par = m.get('parent')
    while par and par.startswith('aetherion:item/world/') and els is None:
        pm = _read_model(par.split('/')[-1], rev)
        for k, v in pm.get('textures', {}).items():
            tex.setdefault(k, v)
        els = pm.get('elements')
        par = pm.get('parent')
    return els, tex


def texture_image(path):
    ns, rel = path.split(':', 1) if ':' in path else ('minecraft', path)
    member = 'assets/%s/textures/%s.png' % (ns, rel)
    p = os.path.join(PACK, member)
    if os.path.exists(p):
        img, animated = Image.open(p), os.path.exists(p + '.mcmeta')
    elif CLIENT_JAR:
        with zipfile.ZipFile(CLIENT_JAR) as z:
            img = Image.open(io.BytesIO(z.read(member)))
            animated = member + '.mcmeta' in z.namelist()
    else:
        raise FileNotFoundError('%s (set MC_CLIENT_JAR for the vanilla textures)' % path)
    img = img.convert('RGBA')
    if animated and img.height > img.width:          # an animated strip: its first frame
        img = img.crop((0, 0, img.width, img.width))
    return img


# ------------------------------------------------------------------------------------------------- baking
DIRS = {'north': (0, 0, -1), 'south': (0, 0, 1), 'east': (1, 0, 0), 'west': (-1, 0, 0), 'up': (0, 1, 0),
        'down': (0, -1, 0)}


def face_corners(face, f, t):
    """The four corners of a face (model units) in the order of the UV corners (u0,v0) (u1,v0) (u1,v1) (u0,v1)."""
    x0, y0, z0 = f
    x1, y1, z1 = t
    return {
        'south': [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
        'north': [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
        'east': [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],
        'west': [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
        'up': [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
        'down': [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)],
    }[face]


def rotate(points, rot, normal):
    if not rot:
        return points, normal
    a = math.radians(rot['angle'])
    o = np.array(rot['origin'], float)
    c, s = math.cos(a), math.sin(a)
    ax = rot['axis']
    if ax == 'x':
        m = np.array([[1, 0, 0], [0, c, -s], [0, s, c]])
    elif ax == 'y':
        m = np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])
    else:
        m = np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])
    pts = [tuple(m @ (np.array(p) - o) + o) for p in points]
    return pts, tuple(m @ np.array(normal))


class Atlas:
    """The model's sprites side by side, like the game's block atlas (UVs 0..1 over the whole sheet)."""

    def __init__(self, paths):
        imgs = {p: texture_image(p) for p in sorted(set(paths))}
        # the live block atlas is 2048 or more texels wide (the pack has a 1254 texel sprite); 1024 here pulls the
        # face UVs in twice as far as the game (FaceBakery: 4 / atlas size), the harder case for the lookup
        W = max(1024, sum(i.width for i in imgs.values()) + 16)
        H = max(1024, max(i.height for i in imgs.values()))
        self.img = Image.new('RGBA', (W, H), (0, 0, 0, 0))
        self.where = {}
        x = 0
        for p, i in imgs.items():
            self.img.paste(i, (x, 0))
            self.where[p] = (x, 0, i.width, i.height)
            x += i.width
        self.px = np.asarray(self.img).astype(np.int64)
        self.size = (W, H)

    def uv(self, path, u, v):
        x, y, w, h = self.where[path]
        return ((x + u / 16.0 * w) / self.size[0], (y + v / 16.0 * h) / self.size[1])

    def fetch(self, at):
        x = min(max(at[0], 0), self.size[0] - 1)
        y = min(max(at[1], 0), self.size[1] - 1)
        return tuple(int(c) for c in self.px[y, x])


def bake(els, tex):
    """Quads: corners (blocks, the model's 0..16 as 0..1), normal, atlas UVs, texture path."""
    def resolve(ref):
        while ref.startswith('#'):
            ref = tex[ref[1:]]
        return ref
    paths = [resolve(f['texture']) for e in els for f in e['faces'].values()]
    atlas = Atlas(paths)
    shrink = 4.0 / max(atlas.size)          # TextureAtlasSprite.uvShrinkRatio for this sheet
    quads = []
    for e in els:
        for face, f in e['faces'].items():
            pts = face_corners(face, e['from'], e['to'])
            pts, n = rotate(pts, e.get('rotation'), DIRS[face])
            u0, v0, u1, v1 = f['uv']
            cu, cv = (u0 + u1) / 2.0, (v0 + v1) / 2.0
            u0, u1 = u0 + (cu - u0) * shrink, u1 + (cu - u1) * shrink
            v0, v1 = v0 + (cv - v0) * shrink, v1 + (cv - v1) * shrink
            path = resolve(f['texture'])
            uvs = [atlas.uv(path, u, v) for (u, v) in ((u0, v0), (u1, v0), (u1, v1), (u0, v1))]
            quads.append({'p': [np.array(p) / 16.0 for p in pts], 'n': np.array(n, float), 'uv': uvs,
                          'tex': path})
    return quads, atlas


# --------------------------------------------------------------------------------- the shader, in Python
def turn(gt, cycles):
    return TAU * ((gt * cycles) % 1.0)


def cloth_wave(mode, w, a, seed, gt):
    W = C.WAVE
    if mode == 0:
        q = W['fly']
        p1 = turn(gt, q['f1']) - TAU * q['k1'] * w + seed + q['lag1'] * a
        p2 = turn(gt, q['f2']) - TAU * q['k2'] * w + 2.0 * seed + q['lag2'] * a
        k = (0.78 + 0.22 * math.sin(turn(gt, q['gust']) + 3.0 * seed)) * (1.0 + 0.18 * a)
        e = w * (0.35 + 0.65 * w)
        s = math.sin(p1) + q['m2'] * math.sin(p2)
        ds = -TAU * (q['k1'] * math.cos(p1) + q['m2'] * q['k2'] * math.cos(p2))
        return k * e * s, k * ((0.35 + 1.3 * w) * s + e * ds)
    if mode == 1:
        q = W['wall']
        ps = turn(gt, q['fs']) + seed
        pr = turn(gt, q['fr']) - TAU * q['kr'] * w + 2.0 * seed + q['lag'] * a
        b = 0.6 + 0.4 * math.sin(ps) + 0.2 * w * math.sin(pr)
        return w * b, b + w * (0.2 * math.sin(pr) - 0.2 * w * TAU * q['kr'] * math.cos(pr))
    if mode == 2:
        q = W['pole']
        ps = turn(gt, q['fs']) + seed
        pr = turn(gt, q['fr']) - TAU * q['kr'] * w + 2.0 * seed + q['lag'] * a
        b = 0.5 + 0.3 * math.sin(ps) + q['mr'] * w * math.sin(pr)
        return w * b, b + w * (q['mr'] * math.sin(pr) - q['mr'] * w * TAU * q['kr'] * math.cos(pr))
    q = W['bunt']
    p1 = turn(gt, q['f1']) - TAU * q['k1'] * w + seed
    p2 = turn(gt, q['f2']) - TAU * q['k2'] * w + 2.0 * seed + q['lag'] * a
    s = math.sin(p1) + q['m2'] * math.sin(p2)
    return w * s, s - w * TAU * (q['k1'] * math.cos(p1) + q['m2'] * q['k2'] * math.cos(p2))


def lookup(atlas, uv):
    """cloth_move's texel lookup: (point, params) or None."""
    tc = (uv[0] * atlas.size[0], uv[1] * atlas.size[1])
    lo = (math.floor(tc[0] - 0.5), math.floor(tc[1] - 0.5))
    hi = (math.floor(tc[0] + 0.5), math.floor(tc[1] + 0.5))
    for i in range(4):
        d = (-1 if i < 2 else 1, -1 if (i & 1) == 0 else 1)
        at = (lo[0] if d[0] < 0 else hi[0], lo[1] if d[1] < 0 else hi[1])
        t = atlas.fetch(at)
        if C.is_point(t):
            s = atlas.fetch((at[0] + d[0], at[1] + d[1]))
            return (t, s) if C.is_params(s) else None
    return None


def cloth_move(pos, normal, hit, gt):
    """The shader's cloth_move for one vertex (world axes; the display's yaw already applied)."""
    if hit is None:
        return pos, normal
    t, s = hit
    nl = np.linalg.norm(normal)
    if nl < 0.5:
        return pos, normal
    f = t[2] & 15
    side = -1.0 if f & 1 else 1.0
    mode = (f >> 1) & 3
    n = normal / nl
    nc = n * side
    yaw = math.atan2(nc[2], nc[0]) if nc[0] ** 2 + nc[2] ** 2 > 0.0001 else 0.0
    seed = 3.0 * yaw + TAU * (s[2] & 15) / 16.0
    wx, wy = cloth_wave(mode, t[0] / 255.0, t[1] / 255.0, seed, gt)
    amp = s[0] / 512.0
    ln = ((s[2] >> 4) + 1) / 4.0
    pos = pos + nc * (amp * wx)
    along = np.array([0.0, -1.0, 0.0])
    if mode == 0:
        c = np.cross([0.0, 1.0, 0.0], nc)
        cl = np.linalg.norm(c)
        along = c / cl * (-1.0 if f & 8 else 1.0) if cl > 0.001 else np.zeros(3)
    along = along - np.dot(along, n) * n
    nn = n - side * (amp * wy / ln) * along
    return pos, nn / np.linalg.norm(nn)


# ------------------------------------------------------------------------------------------------ drawing
class Scene:
    def __init__(self, name, yaw_deg, rev=None):
        els, tex = load_model(name, rev)
        self.quads, self.atlas = bake(els, tex)
        self.name = name
        a = math.radians(yaw_deg)
        self.rot = np.array([[math.cos(a), 0, math.sin(a)], [0, 1, 0], [-math.sin(a), 0, math.cos(a)]])
        self.hits = [[lookup(self.atlas, uv) for uv in q['uv']] for q in self.quads]
        self.cloth_vertices = sum(1 for h in self.hits for v in h if v is not None)
        self.cloth_quads = sum(1 for h in self.hits if all(v is not None for v in h))
        # every vertex of a face that does not name a wave sprite must stay still
        for q, h in zip(self.quads, self.hits):
            is_wave = os.path.basename(q['tex']).startswith('wave_')
            if not is_wave:
                assert all(v is None for v in h), ('a vertex that is not cloth would move', name, q['tex'])
            else:
                assert all(v is not None for v in h), ('a cloth vertex without its data', name, q['tex'])

    def frame(self, gt, wave=True):
        out = []
        for q, h in zip(self.quads, self.hits):
            pts, ns = [], []
            for p, hit in zip(q['p'], h):
                pw = self.rot @ (p - 0.5)
                nw = self.rot @ q['n']
                if wave:
                    pw, nw = cloth_move(pw, nw, hit, gt)
                pts.append(pw)
                ns.append(nw)
            out.append((pts, ns, q['uv']))
        return out


def render(scene_quads, atlas, size, cam_yaw, cam_pitch, centre, dist, fov=40.0):
    W = H = size
    img = np.zeros((H, W, 3), float)
    img[:] = (0.62, 0.74, 0.86)
    zbuf = np.full((H, W), np.inf)
    cy, sy = math.cos(math.radians(cam_yaw)), math.sin(math.radians(cam_yaw))
    cp, sp = math.cos(math.radians(cam_pitch)), math.sin(math.radians(cam_pitch))
    fwd = np.array([-sy * cp, -sp, -cy * cp])
    eye = np.array(centre) - fwd * dist
    right = np.cross(fwd, [0, 1, 0])
    right /= np.linalg.norm(right)
    up = np.cross(right, fwd)
    focal = (W / 2.0) / math.tan(math.radians(fov / 2.0))
    tex = atlas.px.astype(float) / 255.0
    AW, AH = atlas.size

    def project(p):
        d = p - eye
        z = np.dot(d, fwd)
        return np.array([W / 2.0 + focal * np.dot(d, right) / z, H / 2.0 - focal * np.dot(d, up) / z, z])

    for pts, ns, uvs in scene_quads:
        sp_ = [project(p) for p in pts]
        cols = []
        for n in ns:
            l0 = max(0.0, float(np.dot(L0, n)))
            l1 = max(0.0, float(np.dot(L1, n)))
            cols.append(min(1.0, (l0 + l1) * 0.6 + 0.4))
        for tri in ((0, 1, 2), (0, 2, 3)):
            a, b, c = (sp_[i] for i in tri)
            # back faces are culled (the _cull shaders)
            area = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0])
            if area <= 0 or min(a[2], b[2], c[2]) <= 0.05:
                continue
            x0, x1 = int(max(0, math.floor(min(a[0], b[0], c[0])))), int(min(W - 1, math.ceil(max(a[0], b[0], c[0]))))
            y0, y1 = int(max(0, math.floor(min(a[1], b[1], c[1])))), int(min(H - 1, math.ceil(max(a[1], b[1], c[1]))))
            if x1 < x0 or y1 < y0:
                continue
            xs, ys = np.meshgrid(np.arange(x0, x1 + 1) + 0.5, np.arange(y0, y1 + 1) + 0.5)
            w0 = ((b[0] - xs) * (c[1] - ys) - (b[1] - ys) * (c[0] - xs)) / area
            w1 = ((c[0] - xs) * (a[1] - ys) - (c[1] - ys) * (a[0] - xs)) / area
            w2 = 1.0 - w0 - w1
            inside = (w0 >= 0) & (w1 >= 0) & (w2 >= 0)
            if not inside.any():
                continue
            # perspective-correct UVs
            iz = w0 / a[2] + w1 / b[2] + w2 / c[2]
            z = 1.0 / np.maximum(iz, 1e-9)
            uva, uvb, uvc = (np.array(uvs[i]) for i in tri)
            u = (w0 * uva[0] / a[2] + w1 * uvb[0] / b[2] + w2 * uvc[0] / c[2]) * z
            v = (w0 * uva[1] / a[2] + w1 * uvb[1] / b[2] + w2 * uvc[1] / c[2]) * z
            tx = np.clip((u * AW).astype(int), 0, AW - 1)
            ty = np.clip((v * AH).astype(int), 0, AH - 1)
            texel = tex[ty, tx]
            light = (w0 * cols[tri[0]] / a[2] + w1 * cols[tri[1]] / b[2] + w2 * cols[tri[2]] / c[2]) * z
            ok = inside & (texel[..., 3] >= 0.1) & (z < zbuf[y0:y1 + 1, x0:x1 + 1])
            zb = zbuf[y0:y1 + 1, x0:x1 + 1]
            zb[ok] = z[ok]
            region = img[y0:y1 + 1, x0:x1 + 1]
            region[ok] = texel[..., :3][ok] * light[ok][:, None]
    return Image.fromarray((np.clip(img, 0, 1) * 255).astype(np.uint8))


VIEWS = {  # camera yaw, pitch, look-at centre (blocks, model origin at the middle), distance
    'pennant_town': (35, 8, (0.6, 0.85, 0.0), 2.6),
    'pennant_arena': (35, 8, (0.6, 0.85, 0.0), 2.6),
    'banner_pole_town': (30, 6, (0.0, 0.6, 0.0), 3.4),
    'bunting': (25, 6, (0.0, 0.1, 0.0), 3.6),
    'cog_pennant': (60, 6, (0.0, 0.0, 0.3), 2.2),
    'banner_town': (35, 6, (0.0, -0.3, 0.2), 2.8),
}


def main(argv):
    out = argv[0] if argv else '.'
    seconds = float(argv[argv.index('--seconds') + 1]) if '--seconds' in argv else 4.0
    fps = float(argv[argv.index('--fps') + 1]) if '--fps' in argv else 15.0
    os.makedirs(out, exist_ok=True)
    scenes = [Scene(n, yaw) for n, yaw in MODELS]
    for s in scenes:
        print('%-18s quads %4d, cloth quads %4d, cloth vertices %4d, still vertices %4d' % (
            s.name, len(s.quads), s.cloth_quads, s.cloth_vertices, 4 * len(s.quads) - s.cloth_vertices))
    tile = 300
    frames = []
    n = int(seconds * fps)
    stats = {s.name: {'max': 0.0, 'staff': 0.0, 'pair': 0.0} for s in scenes}
    for k in range(n):
        gt = (500.0 + k / fps) / 1200.0          # GameTime: some way into the 1200 s day
        sheet = Image.new('RGB', (tile * 3, tile * 2))
        for i, s in enumerate(scenes):
            quads = s.frame(gt)
            still = s.frame(gt, wave=False)
            for (pts, _n, _uv), (p0, _n0, _uv0), h in zip(quads, still, s.hits):
                for p, q, hit in zip(pts, p0, h):
                    d = float(np.linalg.norm(p - q))
                    stats[s.name]['max'] = max(stats[s.name]['max'], d)
                    if hit is not None and hit[0][0] == 0:
                        stats[s.name]['staff'] = max(stats[s.name]['staff'], d)
            # front and back of each strip move by the same offset: every model position maps to one offset
            moved = {}
            for (pts, _n, _uv), (p0, n0, _uv0), h in zip(quads, still, s.hits):
                for p, q, n, hit in zip(pts, p0, n0, h):
                    if hit is None:
                        continue
                    nc = n * (-1.0 if hit[0][2] & 1 else 1.0)       # the front face's normal
                    key = tuple(np.round(q - np.dot(q, nc) * nc, 4))  # the place on the cloth, either face
                    moved.setdefault(key, []).append(p - q)
            for offs in moved.values():
                for o in offs[1:]:
                    stats[s.name]['pair'] = max(stats[s.name]['pair'], float(np.linalg.norm(o - offs[0])))
            yaw, pitch, centre, dist = VIEWS[s.name]
            im = render(quads, s.atlas, tile, yaw, pitch, centre, dist)
            sheet.paste(im, ((i % 3) * tile, (i // 3) * tile))
        frames.append(sheet)
    frames[0].save(os.path.join(out, 'flags_wave.gif'), save_all=True, append_images=frames[1:],
                   duration=int(1000 / fps), loop=0, optimize=True)
    for name, st in stats.items():
        print('%-18s largest move %.3f blocks; staff edge moves %.4f; faces apart at most %.4f' % (
            name, st['max'], st['staff'], st['pair']))
    # still: the new model at rest next to the old one (git OLD_REV)
    sheet = Image.new('RGB', (tile * len(scenes), tile * 2))
    for i, s in enumerate(scenes):
        yaw, pitch, centre, dist = VIEWS[s.name]
        sheet.paste(render(s.frame(0.0, wave=False), s.atlas, tile, yaw, pitch, centre, dist), (i * tile, 0))
        old = Scene.__new__(Scene)
        els, tex = load_model(s.name, OLD_REV)
        old.quads, old.atlas = bake(els, tex)
        old.rot, old.hits = s.rot, [[None] * 4 for _ in old.quads]
        sheet.paste(render(old.frame(0.0, wave=False), old.atlas, tile, yaw, pitch, centre, dist), (i * tile, tile))
    sheet.save(os.path.join(out, 'flags_still.png'))
    print('wrote', os.path.join(out, 'flags_wave.gif'), 'and flags_still.png (top: new at rest, bottom: %s)' % OLD_REV)


if __name__ == '__main__':
    main(sys.argv[1:])
