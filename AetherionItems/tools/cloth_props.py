#!/usr/bin/env python3
"""Cloth that waves: the flags, banners, pennants and bunting of every world (round islewalk, 2026-12-18).

Robb, 2026-12-18: "können wir machen, das flaggen und banner so sick wehen?"

The client draws the wave. An item display of a non-block item is drawn by the core shader
rendertype_entity_translucent_cull (Fast and Fancy graphics) or rendertype_item_entity_translucent_cull (Fabulous).
The pack's copies of both (written by this file, identical) move the vertices of a cloth along the cloth's normal
with the game time: no packet, no server tick, no entity per strip, and a motion as smooth as the frame rate. A
server-side wave (the scene engine turning strips of each flag) would cost packets for ~60 flags and look stiffer.

How a vertex knows that it is cloth. A shader sees one vertex at a time: its position, normal and UV, nothing of
the model or the entity. So the cloth's texture carries the data, in texels no face ever shows:

  - every cloth face's UV rectangle is a region of its own sprite (wave_*.png), and the ring of texels around the
    region (the point ring) holds, next to each corner of each strip, that vertex's data: how far it is from the
    staff or rod (w), where across the cloth (a), front or back face, how the cloth waves (mode), which way the fly
    points. The ring around that (the params ring) holds the cloth's amplitude, its length and a phase slot;
  - the shader looks at the four texels that touch the vertex's UV point (up-left, down-left, up-right,
    down-right, in that order) and takes the first that is a point texel: alpha MAGIC_POINT and a check nibble
    over its bytes. Then it reads the params texel one diagonal step further out, which must be one too (alpha
    MAGIC_PARAMS and green SIGN_PARAMS); without that pair nothing moves;
  - a sprite's own outer ring (the moat) never holds data. A vertex of any other model has its UV inside its own
    sprite (a model's UV stays inside 0..16; the game pulls every face's UV a little toward its middle), so its four
    texels lie in its own sprite or in the ring just outside it: at most a neighbour's moat. Its own sprite holds no
    marked pair either: `python cloth_props.py --audit <dirs or zips>` scans every texture for a point texel with a
    params texel on a diagonal (or a point texel on a border, whose pair could sit in an atlas neighbour).
    2026-12-18: the 1.21.1 client's 3095 textures have no marker at all; the repo's 8710 PNGs (every pack and
    tool folder) have 78 lone point and 4 lone params texels and no pair, none on a border. Run it on the live zip
    before a swap. So only our cloth moves, and every other vertex is drawn
    with the very numbers the game's own shader uses.

Faces: front and back of each strip are the same plane twice (the back the front's mirror, as cloth seen from
behind); both move by the same offset, so they never part. The cloth is cut into strips along the wave (a strip a
source texel or two), so it bends smoothly; strips share their edges exactly, so it never tears. The staff edge
(w = 0) never moves. Different flags wave differently: the phase comes from the way the cloth faces (three times
its yaw: smooth, so a turning ship's pennant never jumps) and from a phase slot per region (each pennant of a line
of bunting its own) moved on per sprite (each colour of a banner its own). The shader sees no world position, so
two flags of one sprite that face the same way wave in step: give them yaws a few degrees apart in decor.json
(10 degrees is half a second of the fly's wave). The game time wraps every 1200 s; every frequency is a whole
number of cycles in that time, so the wrap is seamless.

    python gen_world_props.py          builds the models and their sprites (calls build() below)
    python cloth_props.py --shaders    writes the two shaders only
    python cloth_props.py --audit DIR_OR_ZIP ...   the collision scan

Switch it off (fast, no build): delete these four files from the served zip and swap it as usual
(newer_clients.py moves every core shader into the 1.21.1 overlay, so they sit under v1_21_1/):
    v1_21_1/assets/minecraft/shaders/core/rendertype_entity_translucent_cull.vsh  and .json
    v1_21_1/assets/minecraft/shaders/core/rendertype_item_entity_translucent_cull.vsh  and .json
The game then uses its own two shaders; the cloth simply stands still where it hangs at rest, and its data texels
are never shown (no face's UV covers them). Delete all four: a .json alone names GameTime, which vanilla's .vsh
lacks (a logged warning, no harm), a .vsh alone reads a uniform the vanilla .json never declares (it stays 0: still
cloth). Clients newer than 1.21.1 never load these shaders: their cloth always stands still.
"""
import io
import json
import math
import os
import sys
import zipfile
import zlib

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
PACK_ROOT = os.path.normpath(os.path.join(HERE, '..', 'resourcepack'))
TEX = os.path.join(PACK_ROOT, 'assets', 'aetherion', 'textures', 'item', 'world')
SHADER_DIR = os.path.join(PACK_ROOT, 'assets', 'minecraft', 'shaders', 'core')
SHADERS = ('rendertype_entity_translucent_cull', 'rendertype_item_entity_translucent_cull')
NS = 'aetherion:item/world/'

# The two markers. Alpha 29 and 227 are among the rarest alphas in the 1.21.1 client's and the pack's textures
# (2026-12-18). A point texel needs its alpha and a check nibble (a stray texel of that alpha passes one time in 16),
# a params texel its alpha and an exact green; the shader needs both, a diagonal step apart: see audit().
MAGIC_POINT, SALT_POINT = 29, 53
MAGIC_PARAMS, SIGN_PARAMS = 227, 180      # a params texel: alpha 227 and green 180 exactly
MODES = {'fly': 0, 'wall': 1, 'pole': 2, 'bunt': 3}
CODES = {}          # no codes of its own: the cloth models keep theirs
FOOT = {}

# How each mode waves (cycles per 1200 s of game time, so the wrap is seamless; waves per cloth length). The
# shader and the preview read these numbers; tune here.
WAVE = {
    # a flag or pennant on its staff: two travelling waves from the staff to the fly, a slow gust, the lower edge
    # a little behind and a little wider
    'fly': {'f1': 900, 'k1': 0.85, 'f2': 1392, 'k2': 1.6, 'm2': 0.32, 'gust': 84, 'lag1': 0.55, 'lag2': 1.1},
    # a banner against a wall: it swings out from the wall and back (never into it, as the game's own banners do),
    # a slow ripple down it
    'wall': {'fs': 240, 'fr': 540, 'kr': 0.6, 'lag': 0.3},
    # a banner on a pole's cross bar: the pole stands right behind the cloth, so like a wall banner it sways out
    # and back (never behind its rest place), a little freer, and a ripple down it
    'pole': {'fs': 300, 'fr': 660, 'kr': 0.7, 'mr': 0.2, 'lag': 0.4},
    # a pennant of bunting on its line: a quick flutter
    'bunt': {'f1': 1320, 'k1': 0.5, 'f2': 2076, 'k2': 0.9, 'm2': 0.35, 'lag': 0.7},
}


def _check(r, g, f, salt):
    return (r * 151 + g * 89 + f * 43 + salt) & 15


def point_texel(w, across, back, mode, flip):
    r, g = int(round(w * 255)), int(round(across * 255))
    f = (1 if back else 0) | (MODES[mode] << 1) | (8 if flip else 0)
    return (r, g, f | (_check(r, g, f, SALT_POINT) << 4), MAGIC_POINT)


def params_texel(amp, length, slot):
    """amp in blocks (red / 512), the cloth's length in blocks for the slope light (in quarters, 0.25..4: blue's
    high nibble + 1), the phase slot (blue's low nibble); green is the signature."""
    r, q = int(round(amp * 512)), int(round(length * 4)) - 1
    assert 0 < r < 256 and 0 <= q < 16, (amp, length)
    return (r, SIGN_PARAMS, (q << 4) | (slot & 15), MAGIC_PARAMS)


def shifted(params, shift):
    """A params texel with its phase slot moved on by shift (each sprite of a shared layout its own phase)."""
    if not shift:
        return params
    return params_texel(params[0] / 512.0, ((params[2] >> 4) + 1) / 4.0, (params[2] & 15) + shift)


def sprite_shift(name):
    """The phase slot step of a sprite: the same for the same name on every build."""
    return zlib.crc32(name.encode('utf-8')) & 15


def is_point(t):
    return t[3] == MAGIC_POINT and (t[2] >> 4) == _check(t[0], t[1], t[2] & 15, SALT_POINT)


def is_params(t):
    return t[3] == MAGIC_PARAMS and t[1] == SIGN_PARAMS and t[0] > 0


PROBES = ((-1, -1), (-1, 1), (1, -1), (1, 1))      # the shader's order: up-left, down-left, up-right, down-right


def probe(get, u, v):
    """The shader's lookup for a vertex at texel point (u, v): (point texel, params texel) or None."""
    lo = (math.floor(u - 0.5), math.floor(v - 0.5))
    hi = (math.floor(u + 0.5), math.floor(v + 0.5))
    for dx, dy in PROBES:
        at = (lo[0] if dx < 0 else hi[0], lo[1] if dy < 0 else hi[1])
        t = get(at)
        if is_point(t):
            return t, get((at[0] + dx, at[1] + dy))
    return None


# ------------------------------------------------------------------------------------------------ the layout
class Region:
    """A picture of the cloth in the sprite (front, or the back as its mirror) with its two rings."""

    def __init__(self, src, kx, ky, mirror, params, flip=False):
        self.src, self.kx, self.ky, self.mirror, self.params, self.flip = src, kx, ky, mirror, params, flip
        self.w = (src[2] - src[0]) * kx
        self.h = (src[3] - src[1]) * ky
        self.x = self.y = 0


class Panel:
    """A flat piece of a cloth: its rectangle in the model (h runs left to right as the front face is seen) and
    the part of the source texture it shows, as the front face shows it."""

    def __init__(self, h0, h1, y0, y1, src, kx=1, ky=1, flipx=False):
        self.h0, self.h1, self.y0, self.y1 = h0, h1, y0, y1       # y0 the top, y1 the bottom
        self.src, self.kx, self.ky, self.flipx = src, kx, ky, flipx


class Cloth:
    """One cloth of a model: its panels in one plane, how it waves, where it hangs from.

    plane: ('xy', z_back, z_front) with the front face south (+z), or ('zy', x_back, x_front) with the front east
    (+x). attach: 'left' / 'right' (a flag's staff, as the front face is seen) or 'top' (a banner's rod); groups:
    each a list of panels hanging from their own top with their own phase slot (bunting) or one list (a cloth).
    """

    def __init__(self, var, plane, mode, amp, length, groups, attach, step=2.0, slots=None):
        self.var, self.plane, self.mode, self.amp, self.length = var, plane, mode, amp, length
        self.groups, self.attach, self.step = groups, attach, step
        self.slots = slots or [0] * len(groups)


def _strip_cuts(n, size_units, step_units):
    """Region texels 0..n cut into strips of about step_units model units, at whole texels."""
    per = max(1, int(round(step_units * n / max(size_units, 1e-6))))
    cuts = list(range(0, n, per)) + [n]
    if len(cuts) > 2 and cuts[-1] - cuts[-2] < per / 2.0:
        del cuts[-2]
    return cuts


class Layout:
    """Every region, strip and data texel of one cloth sprite; the art comes later (render), so one layout serves
    every colour of a banner."""

    def __init__(self, cloth):
        self.cloth = cloth
        self.regions, self.faces, self.data = [], [], {}
        self.vertices = []          # (sheet u, v, expected point texel, expected params texel) for the check
        self._plan()

    # the regions, packed in rows; each footprint is the region and its two rings, the sheet keeps a free border
    def _pack(self):
        x, y, row_h, width = 1, 1, 0, 0
        limit = max(64, max(r.w + 4 for r in self.regions))
        for r in self.regions:
            if x + r.w + 4 > limit + 1:
                x, y, row_h = 1, y + row_h, 0
            r.x, r.y = x + 2, y + 2
            x += r.w + 4
            row_h = max(row_h, r.h + 4)
            width = max(width, x)
        self.size = (int(math.ceil((width + 1) / 16.0)) * 16, int(math.ceil((y + row_h + 1) / 16.0)) * 16)

    def _plan(self):
        c = self.cloth
        hang = c.attach == 'top'
        pairs = []
        for gi, group in enumerate(c.groups):
            params = params_texel(c.amp, c.length, c.slots[gi])
            for p in group:
                front = Region(p.src, p.kx, p.ky, False, params, p.flipx)
                back = Region(p.src, p.kx, p.ky, True, params, p.flipx)
                self.regions += [front, back]
                pairs.append((gi, p, front, back))
        self._pack()
        # the whole cloth's extent: w runs from the staff or the rod, a across it
        for gi, group in enumerate(c.groups):
            hs = [v for p in group for v in (p.h0, p.h1)]
            ys = [v for p in group for v in (p.y0, p.y1)]
            group_box = (min(hs), max(hs), max(ys), min(ys))
            for (g2, p, front, back) in pairs:
                if g2 == gi:
                    self._panel(p, front, back, group_box, hang)

    def _panel(self, p, front, back, box, hang):
        c = self.cloth
        hmin, hmax, ytop, ybot = box
        left_is_min = c.plane[0] == 'xy'        # south: left is -x; east: left is +z
        hl, hr = (hmin, hmax) if left_is_min else (hmax, hmin)
        if hang:
            length = ytop - ybot
            cuts = _strip_cuts(front.h, abs(p.y0 - p.y1), c.step)
        else:
            length = abs(hr - hl)
            cuts = _strip_cuts(front.w, abs(p.h1 - p.h0), c.step)

        def h_at(col):
            return p.h0 + (p.h1 - p.h0) * col / float(front.w)

        def y_at(row):
            return p.y0 + (p.y1 - p.y0) * row / float(front.h)

        def data(col, row, back_face):
            h, y = h_at(col), y_at(row)
            if hang:
                w = (ytop - y) / length
                a = (h - hl) / (hr - hl) if hr != hl else 0.0
            else:
                staff = hl if c.attach == 'left' else hr
                w = abs(h - staff) / length
                a = (ytop - y) / (ytop - ybot)
            # a fly's length runs along cross(up, front normal) or against it (the shader's slope light)
            flip = (c.attach == 'right') if not hang else False
            return point_texel(min(1.0, max(0.0, w)), min(1.0, max(0.0, a)), back_face, c.mode, flip)

        spans = [(cuts[i], cuts[i + 1]) for i in range(len(cuts) - 1)]
        for (s0, s1) in spans:
            if hang:
                cols, rows = (0, front.w), (s0, s1)
            else:
                cols, rows = (s0, s1), (0, front.h)
            # a strip that shows nothing but clear texels is left out
            self.faces.append({'panel': p, 'cols': cols, 'rows': rows, 'front': front, 'back': back,
                               'h': (h_at(cols[0]), h_at(cols[1])), 'y': (y_at(rows[0]), y_at(rows[1]))})
            for col in cols:
                for row in rows:
                    self._vertex(front, col, row, data(col, row, False))
                    self._vertex(back, front.w - col, row, data(col, row, True))

    def _vertex(self, region, col, row, point):
        """Write a vertex's point texel at the first of its four texels outside the picture (the point ring)."""
        u, v = region.x + col, region.y + row
        lo, hi = (u - 1, v - 1), (u, v)
        full = getattr(region, 'full', region)          # a panel over some columns: the whole picture counts
        for dx, dy in PROBES:
            at = (lo[0] if dx < 0 else hi[0], lo[1] if dy < 0 else hi[1])
            inside = full.x <= at[0] < full.x + full.w and full.y <= at[1] < full.y + full.h
            if inside:
                continue
            old = self.data.get(at)
            assert old is None or old == point, ('two vertices share a data texel', at, old, point)
            self.data[at] = point
            self.vertices.append((u, v, point, region.params))
            return
        raise AssertionError('no data texel for a vertex at %s' % ((u, v),))

    def render(self, source, shift=0):
        """The sprite for one source texture: both pictures of every panel, the rings, the data; shift moves every
        phase slot on (two sprites of one layout, two flags that wave apart)."""
        img = Image.new('RGBA', self.size, (0, 0, 0, 0))
        src = source.convert('RGBA')
        for r in self.regions:
            art = src.crop(r.src)
            if r.kx != 1 or r.ky != 1:
                art = art.resize((r.w, r.h), Image.NEAREST)
            if r.mirror != r.flip:
                art = art.transpose(Image.FLIP_LEFT_RIGHT)
            for (x, y) in ((x, y) for x in range(r.w) for y in range(r.h)):
                px = art.getpixel((x, y))
                # a picture texel never carries a marker's alpha (one step more is the same to the eye)
                if px[3] in (MAGIC_POINT, MAGIC_PARAMS):
                    art.putpixel((x, y), px[:3] + (px[3] + 1,))
            img.paste(art, (r.x, r.y))
            for x in range(r.x - 2, r.x + r.w + 2):
                for y in (r.y - 2, r.y + r.h + 1):
                    img.putpixel((x, y), shifted(r.params, shift))
            for y in range(r.y - 2, r.y + r.h + 2):
                for x in (r.x - 2, r.x + r.w + 1):
                    img.putpixel((x, y), shifted(r.params, shift))
        for at, t in self.data.items():
            img.putpixel(at, t)
        self.verify(img, shift)
        return img

    def verify(self, img, shift=0, shrink=(0.0, 0.05, 0.3, 0.45)):
        """Run the shader's lookup for every cloth vertex, with the UV pulled inward by up to 0.45 texel (the game
        pulls a face's UV toward its middle by far less), and require exactly the vertex's own data. And no data
        texel in the sprite's outer ring."""
        W, H = img.size
        px = img.load()

        def get(at):
            x, y = min(max(at[0], 0), W - 1), min(max(at[1], 0), H - 1)
            return px[x, y]
        for (x, y) in [(x, 0) for x in range(W)] + [(x, H - 1) for x in range(W)] + \
                      [(0, y) for y in range(H)] + [(W - 1, y) for y in range(H)]:
            assert not is_point(px[x, y]) and not is_params(px[x, y]), ('data in the moat', x, y)
        for (u, v, point, params) in self.vertices:
            for e in shrink:
                for du in (-e, e):
                    for dv in (-e, e):
                        got = probe(get, u + du, v + dv)
                        want = (point, shifted(params, shift))
                        assert got == want, ('lookup', (u, v, du, dv), got, want)

    def elements(self, var):
        """The strips as model elements: front and back face, UVs in the sprite (model units)."""
        c = self.cloth
        W, H = self.size
        axis, back_at, front_at = c.plane
        out = []
        for f in self.faces:
            fr, bk = f['front'], f['back']
            (c0, c1), (r0, r1) = f['cols'], f['rows']
            uv_f = [fr.x + c0, fr.y + r0, fr.x + c1, fr.y + r1]
            uv_b = [bk.x + bk.w - c1, bk.y + r0, bk.x + bk.w - c0, bk.y + r1]
            uv_f = [round(uv_f[0] * 16.0 / W, 6), round(uv_f[1] * 16.0 / H, 6),
                    round(uv_f[2] * 16.0 / W, 6), round(uv_f[3] * 16.0 / H, 6)]
            uv_b = [round(uv_b[0] * 16.0 / W, 6), round(uv_b[1] * 16.0 / H, 6),
                    round(uv_b[2] * 16.0 / W, 6), round(uv_b[3] * 16.0 / H, 6)]
            ha, hb = sorted(round(v, 4) for v in f['h'])
            ya, yb = sorted(round(v, 4) for v in f['y'])
            if axis == 'xy':
                e = {'from': [ha, ya, back_at], 'to': [hb, yb, front_at],
                     'faces': {'south': {'texture': '#' + var, 'uv': uv_f},
                               'north': {'texture': '#' + var, 'uv': uv_b}}}
            else:
                e = {'from': [back_at, ya, ha], 'to': [front_at, yb, hb],
                     'faces': {'east': {'texture': '#' + var, 'uv': uv_f},
                               'west': {'texture': '#' + var, 'uv': uv_b}}}
            out.append(e)
        return out


# -------------------------------------------------------------------------------------- the models' cloths
def _src_image(path):
    ns, rel = path.split(':', 1)
    full = os.path.join(PACK_ROOT, 'assets', ns, 'textures', rel + '.png')
    return Image.open(full)


def _tex_of(m, var):
    return m['textures'][var]


def _uses(e, var):
    return any(f.get('texture') in ('#' + var,) for f in e.get('faces', {}).values())


def _panel_from(e, face, src_size, var):
    """A panel from an unrotated cloth element whose front face (south) names the cloth: its rectangle and the
    texels it shows (UV in model units on a src_size texture; whole texels only)."""
    assert 'rotation' not in e, e
    uv = e['faces'][face]['uv']
    sx, sy = src_size[0] / 16.0, src_size[1] / 16.0
    u0, v0, u1, v1 = uv[0] * sx, uv[1] * sy, uv[2] * sx, uv[3] * sy
    for t in (u0, v0, u1, v1):
        assert abs(t - round(t)) < 1e-6, ('a cloth face shows part of a texel', uv)
    flipx = u0 > u1
    assert v0 < v1, uv
    src = (int(round(min(u0, u1))), int(round(v0)), int(round(max(u0, u1))), int(round(v1)))
    p = Panel(e['from'][0], e['to'][0], e['to'][1], e['from'][1], src, flipx=flipx)
    return p


def _upsample(p, hang, size_units, step_units):
    """Enough texels along the wave for strips of about step_units (a stretched picture is cut finer by repeating
    each texel: the same look, more places to bend)."""
    n = (p.src[3] - p.src[1]) if hang else (p.src[2] - p.src[0])
    k = max(1, int(math.ceil(size_units / (step_units * n) - 1e-6)))
    if hang:
        p.ky = k
    else:
        p.kx = k
    return p


def cloth_of(m, var, src_size, mode, amp, length, step=2.0, per_element=False, slots=None, keep=None):
    """A wall or pole banner (or bunting) whose cloth elements are flat, in z, their front face south: every
    element that names #var becomes a panel (or a group of its own), the rest of the model stays."""
    hang = True
    panels = []
    zs = set()
    for e in m['elements']:
        if not _uses(e, var):
            continue
        p = _panel_from(e, 'south', src_size, var)
        _upsample(p, hang, abs(p.y0 - p.y1), step)
        panels.append(p)
        zs.add((e['from'][2], e['to'][2]))
    z0 = min(z for z, _ in zs)
    z1 = z0 + min(0.3, min(b - a for a, b in zs))
    groups = [[p] for p in panels] if per_element else [panels]
    return Cloth(var, ('xy', round(z0, 4), round(z1, 4)), mode, amp, length, groups, 'top', step, slots)


def _replace(m, var, cloth, sprite_names, G):
    """The model with its cloth elements swapped for the strips; writes the sprite(s); returns the layout."""
    layout = Layout(cloth)
    els = [e for e in m['elements'] if not _uses(e, var)]
    m['elements'] = els + layout.elements(var)
    if 'display' in m:
        m['display'] = G.display_for(m['elements'])
    return layout


def _write(layout, source_path, name):
    img = layout.render(_src_image(source_path), sprite_shift(name))
    os.makedirs(TEX, exist_ok=True)
    img.save(os.path.join(TEX, name + '.png'))
    return NS + name


def pennant(G, m, cloth_name):
    """main_props.pennant: the staff, and the cloth with its fly cut in two tongues. The cloth was three elements
    (the body, two tongues at fractions of a texel); it becomes one picture with the notch cut clear (rows 6..9 of
    the fly's texels, the old notch 6.4..9.6), body and fly drawn at their old sizes."""
    src = (0, 0, 16, 16)
    body = Panel(8.7, 26.0, 28.0, 17.0, (0, 0, 12, 16))
    fly = Panel(26.0, 31.0, 28.0, 17.0, (12, 0, 16, 16))
    cloth = Cloth('c', ('xy', 7.85, 8.15), 'fly', 0.09, 2.0, [[body, fly]], 'left', step=1.5)
    # body and fly share one picture: two panels over its columns 0..12 and 12..16
    layout = Layout.__new__(Layout)
    layout.cloth, layout.regions, layout.faces, layout.data, layout.vertices = cloth, [], [], {}, []
    params = params_texel(cloth.amp, cloth.length, 0)
    front, back = Region(src, 1, 1, False, params), Region(src, 1, 1, True, params)
    layout.regions = [front, back]
    layout._pack()
    box = (8.7, 31.0, 28.0, 17.0)
    for p, cols in ((body, (0, 12)), (fly, (12, 16))):
        sub_front, sub_back = _SubRegion(front, cols), _SubRegion(back, (16 - cols[1], 16 - cols[0]))
        layout._panel(p, sub_front, sub_back, box, False)
    els = [e for e in m['elements'] if not _uses(e, 'c')]
    m['elements'] = els + layout.elements('c')
    m['display'] = G.display_for(m['elements'])
    source = _src_image(NS + 'pennant_' + cloth_name)
    art = source.convert('RGBA')
    for x in range(12, 16):
        for y in range(6, 10):
            art.putpixel((x, y), (0, 0, 0, 0))
    img = layout.render(art, sprite_shift('wave_pennant_' + cloth_name))
    img.save(os.path.join(TEX, 'wave_pennant_' + cloth_name + '.png'))
    m['textures']['c'] = NS + 'wave_pennant_' + cloth_name
    return layout


class _SubRegion:
    """Columns c0..c1 of a region, for a panel that shows only those (the pennant's body and fly)."""

    def __init__(self, region, cols):
        self.r, self.c0 = region, cols[0]
        self.w, self.h = cols[1] - cols[0], region.h
        self.x, self.y = region.x + cols[0], region.y
        self.params = region.params
        self.full = region


def build(G, built, bases):
    """Swap the cloth of every flag, banner, pennant and bunting model for strips that wave; called by
    gen_world_props.main() after every family is built. Same names, same codes, same look and size."""
    done = {}

    # the main island's pennants on their staffs (roofs, turrets, the arena's ring)
    for c in ('town', 'arena'):
        done['pennant_' + c] = pennant(G, built['pennant_' + c], c)

    # the wall banner (the base model; a child per cloth only names its own sprite)
    m = bases['banner']
    cloth = cloth_of(m, 'c', (64, 64), 'wall', 0.10, 3.0, step=2.0)
    layout = _replace(m, 'c', cloth, None, G)
    for c in G.main_props.CLOTHS:
        sprite = _write(layout, NS + 'cloth_' + c, 'wave_banner_' + c)
        built['banner_' + c]['textures'] = {'c': sprite}
        built['banner_' + c]['display'] = G.display_for(m['elements'])
    m['textures']['c'] = NS + 'wave_banner_town'
    done['banner'] = layout

    # the standards on their poles (the watch's, the town's, the King's torn one)
    for name, c in (('banner_pole_watch', 'watch'), ('banner_pole_town', 'town'), ('banner_pole_torn', 'king')):
        m = built[name]
        cloth = cloth_of(m, 'c', (64, 64), 'pole', 0.13, 2.3, step=2.0)
        layout = _replace(m, 'c', cloth, None, G)
        m['textures']['c'] = _write(layout, NS + 'cloth_' + c, 'wave_pole_' + c)
        done[name] = layout

    # the bunting across the streets: twelve pennants, each with a phase of its own
    m = built['bunting']
    cloth = cloth_of(m, 'c', (32, 32), 'bunt', 0.05, 0.8, step=1.0, per_element=True,
                     slots=[(k * 7) % 16 for k in range(12)])
    layout = _replace(m, 'c', cloth, None, G)
    m['textures']['c'] = _write(layout, NS + 'bunting', 'wave_bunting')
    done['bunting'] = layout

    # the summit's pennant on the Mining Isle: its three angled runs (a ripple frozen in place) become one cloth
    # that really ripples
    m = built['summit_pennant']
    els = [e for e in m['elements'] if not _uses(e, 'c')]
    m['elements'] = els + [{'from': [8.6, 17.0, 7.85], 'to': [31.6, 27.0, 8.15],
                            'faces': {'south': {'texture': '#c', 'uv': [0, 0, 16, 8]}}}]
    body = _panel_from(m['elements'][-1], 'south', (32, 32), 'c')
    cloth = Cloth('c', ('xy', 7.85, 8.15), 'fly', 0.09, 1.45, [[body]], 'left', step=1.5)
    layout = _replace(m, 'c', cloth, None, G)
    m['textures']['c'] = _write(layout, NS + 'summit_cloth', 'wave_summit')
    done['summit_pennant'] = layout

    # the cog's pennant at her masthead (the harbour scene): a plane in z, streaming from the mast at its +z end
    m = built['cog_pennant']
    cid = next(k for k, v in m['textures'].items() if v == NS + 'cog_pennant') if NS + 'cog_pennant' in \
        m['textures'].values() else None
    var = cid or 'v_cloth'
    for e in m['elements']:
        for f in e['faces'].values():
            if f.get('texture') == NS + 'cog_pennant':
                f['texture'] = '#' + var
    m['textures'][var] = NS + 'cog_pennant'
    e = next(e for e in m['elements'] if _uses(e, var))
    uv = e['faces']['east']['uv']
    src = (int(round(min(uv[0], uv[2]))), int(round(uv[1])), int(round(max(uv[0], uv[2]))), int(round(uv[3])))
    # east face: its left is +z (the mast); uv (16, 0, 0, 16) shows the picture mirrored from there
    body = Panel(e['to'][2], e['from'][2], e['to'][1], e['from'][1], src, flipx=uv[0] > uv[2])
    _upsample(body, False, abs(e['to'][2] - e['from'][2]), 1.5)
    xm = (e['from'][0] + e['to'][0]) / 2.0
    cloth = Cloth(var, ('zy', round(xm - 0.05, 4), round(xm + 0.05, 4)), 'fly', 0.14, 3.0, [[body]], 'left',
                  step=1.5)
    layout = _replace(m, var, cloth, None, G)
    m['textures'][var] = _write(layout, NS + 'cog_pennant', 'wave_cog')
    done['cog_pennant'] = layout

    # the dungeon hub's three door banners, the old crown's banner, the burnt court banner: indoors, a draught
    for name, var, size, amp, length in (('hub_banner_iron', 'c', (16, 16), 0.07, 2.6),
                                         ('hub_banner_frost', 'c', (16, 16), 0.07, 2.6),
                                         ('hub_banner_ember', 'c', (16, 16), 0.07, 2.6),
                                         ('dgn_crown_banner', 'c', (16, 16), 0.06, 1.9),
                                         ('dgn3_banner', 'b', (16, 16), 0.06, 1.8)):
        m = built[name]
        source = _tex_of(m, var)
        cloth = cloth_of(m, var, size, 'wall', amp, length, step=2.0)
        layout = _replace(m, var, cloth, None, G)
        m['textures'][var] = _write(layout, source, 'wave_' + name)
        done[name] = layout
    write_shaders()
    return done


# ------------------------------------------------------------------------------------------------ the shader
VSH = """#version 150

#moj_import <light.glsl>
#moj_import <fog.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in vec2 UV1;
in ivec2 UV2;
in vec3 Normal;

uniform sampler2D Sampler0;
uniform sampler2D Sampler2;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int FogShape;
uniform float GameTime;

uniform vec3 Light0_Direction;
uniform vec3 Light1_Direction;

out float vertexDistance;
out vec4 vertexColor;
out vec2 texCoord0;
out vec2 texCoord1;
out vec2 texCoord2;

// aetherion-cloth:begin
// The game's own shader plus cloth that waves (round islewalk, 2026-12-18). Written by
// AetherionItems/tools/cloth_props.py, which explains the data: a vertex is cloth only if a texel next to its UV
// point carries the point marker and the texel one diagonal step further out the params marker; every other vertex
// is drawn exactly as the game draws it. Plain ASCII on purpose (GLSL 1.50's source character set).
const float CLOTH_TAU = 6.28318531;

ivec4 cloth_texel(ivec2 p, ivec2 size) {
    return ivec4(texelFetch(Sampler0, clamp(p, ivec2(0), size - ivec2(1)), 0) * 255.0 + 0.5);
}

bool cloth_is_point(ivec4 t) {
    return t.a == %(magic_point)d && (t.b >> 4) == ((t.r * 151 + t.g * 89 + (t.b & 15) * 43 + %(salt_point)d) & 15);
}

bool cloth_is_params(ivec4 t) {
    return t.a == %(magic_params)d && t.g == %(sign_params)d && t.r > 0;
}

// Radians of something that turns `cycles` times while GameTime runs once from 0 to 1 (1200 s).
float cloth_turn(float cycles) {
    return CLOTH_TAU * fract(GameTime * cycles);
}

// The offset along the cloth's normal (in amplitudes) and its slope along the cloth (per cloth length) at w
// (0 at the staff or rod, 1 at the far end), a (0..1 across the cloth).
vec2 cloth_wave(int mode, float w, float a, float seed) {
    if (mode == 0) {
        float p1 = cloth_turn(%(fly_f1)s) - CLOTH_TAU * %(fly_k1)s * w + seed + %(fly_lag1)s * a;
        float p2 = cloth_turn(%(fly_f2)s) - CLOTH_TAU * %(fly_k2)s * w + 2.0 * seed + %(fly_lag2)s * a;
        float k = (0.78 + 0.22 * sin(cloth_turn(%(fly_gust)s) + 3.0 * seed)) * (1.0 + 0.18 * a);
        float e = w * (0.35 + 0.65 * w);
        float s = sin(p1) + %(fly_m2)s * sin(p2);
        float ds = -CLOTH_TAU * (%(fly_k1)s * cos(p1) + %(fly_m2)s * %(fly_k2)s * cos(p2));
        return k * vec2(e * s, (0.35 + 1.3 * w) * s + e * ds);
    }
    if (mode == 1) {
        float ps = cloth_turn(%(wall_fs)s) + seed;
        float pr = cloth_turn(%(wall_fr)s) - CLOTH_TAU * %(wall_kr)s * w + 2.0 * seed + %(wall_lag)s * a;
        float b = 0.6 + 0.4 * sin(ps) + 0.2 * w * sin(pr);
        return vec2(w * b, b + w * (0.2 * sin(pr) - 0.2 * w * CLOTH_TAU * %(wall_kr)s * cos(pr)));
    }
    if (mode == 2) {
        float ps = cloth_turn(%(pole_fs)s) + seed;
        float pr = cloth_turn(%(pole_fr)s) - CLOTH_TAU * %(pole_kr)s * w + 2.0 * seed + %(pole_lag)s * a;
        float b = 0.5 + 0.3 * sin(ps) + %(pole_mr)s * w * sin(pr);
        return vec2(w * b, b + w * (%(pole_mr)s * sin(pr) - %(pole_mr)s * w * CLOTH_TAU * %(pole_kr)s * cos(pr)));
    }
    float p1 = cloth_turn(%(bunt_f1)s) - CLOTH_TAU * %(bunt_k1)s * w + seed;
    float p2 = cloth_turn(%(bunt_f2)s) - CLOTH_TAU * %(bunt_k2)s * w + 2.0 * seed + %(bunt_lag)s * a;
    float s = sin(p1) + %(bunt_m2)s * sin(p2);
    return vec2(w * s, s - w * CLOTH_TAU * (%(bunt_k1)s * cos(p1) + %(bunt_m2)s * %(bunt_k2)s * cos(p2)));
}

void cloth_move(inout vec3 pos, inout vec3 normal) {
    ivec2 size = textureSize(Sampler0, 0);
    vec2 tc = UV0 * vec2(size);
    ivec2 lo = ivec2(floor(tc - 0.5));
    ivec2 hi = ivec2(floor(tc + 0.5));
    for (int i = 0; i < 4; i++) {
        ivec2 d = ivec2(i < 2 ? -1 : 1, (i & 1) == 0 ? -1 : 1);
        ivec2 at = ivec2(d.x < 0 ? lo.x : hi.x, d.y < 0 ? lo.y : hi.y);
        ivec4 t = cloth_texel(at, size);
        if (cloth_is_point(t)) {
            ivec4 s = cloth_texel(at + d, size);
            float nl = length(normal);
            if (!cloth_is_params(s) || nl < 0.5) {
                return;
            }
            int f = t.b & 15;
            float side = (f & 1) != 0 ? -1.0 : 1.0;
            int mode = (f >> 1) & 3;
            vec3 n = normal / nl;
            vec3 nc = n * side;
            float yaw = dot(nc.xz, nc.xz) > 0.0001 ? atan(nc.z, nc.x) : 0.0;
            float seed = 3.0 * yaw + CLOTH_TAU * float(s.b & 15) / 16.0;
            vec2 wave = cloth_wave(mode, float(t.r) / 255.0, float(t.g) / 255.0, seed);
            float amp = float(s.r) / 512.0;
            float len = float((s.b >> 4) + 1) / 4.0;
            pos += nc * (amp * wave.x);
            vec3 along = vec3(0.0, -1.0, 0.0);
            if (mode == 0) {
                vec3 c = cross(vec3(0.0, 1.0, 0.0), nc);
                float cl = length(c);
                along = cl > 0.001 ? c / cl * ((f & 8) != 0 ? -1.0 : 1.0) : vec3(0.0);
            }
            along -= dot(along, n) * n;
            normal = normalize(n - side * (amp * wave.y / len) * along);
            return;
        }
    }
}
// aetherion-cloth:end

void main() {
    vec3 pos = Position;
    vec3 normal = Normal;
    cloth_move(pos, normal);
    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);

    vertexDistance = fog_distance(pos, FogShape);
    vertexColor = minecraft_mix_light(Light0_Direction, Light1_Direction, normal, Color) * texelFetch(Sampler2, UV2 / 16, 0);
    texCoord0 = UV0;
    texCoord1 = UV1;
    texCoord2 = UV2;
}
"""


def _glsl_float(v):
    s = repr(float(v))
    return s if ('.' in s or 'e' in s) else s + '.0'


def shader_source():
    values = {'magic_point': MAGIC_POINT, 'salt_point': SALT_POINT, 'magic_params': MAGIC_PARAMS,
              'sign_params': SIGN_PARAMS}
    for mode, numbers in WAVE.items():
        for k, v in numbers.items():
            values['%s_%s' % (mode, k)] = _glsl_float(v)
    return VSH % values


# The 1.21.1 client's program description of both shaders (they are the same but for the name); ours adds GameTime,
# which the game sets for every program that declares it. write_shaders() compares with the client jar when
# MC_CLIENT_JAR names it.
_IDENTITY = [1.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 0.0, 1.0]
VANILLA_UNIFORMS = [
    {'name': 'ModelViewMat', 'type': 'matrix4x4', 'count': 16, 'values': _IDENTITY},
    {'name': 'ProjMat', 'type': 'matrix4x4', 'count': 16, 'values': _IDENTITY},
    {'name': 'ColorModulator', 'type': 'float', 'count': 4, 'values': [1.0, 1.0, 1.0, 1.0]},
    {'name': 'Light0_Direction', 'type': 'float', 'count': 3, 'values': [0.0, 0.0, 0.0]},
    {'name': 'Light1_Direction', 'type': 'float', 'count': 3, 'values': [0.0, 0.0, 0.0]},
    {'name': 'FogStart', 'type': 'float', 'count': 1, 'values': [0.0]},
    {'name': 'FogEnd', 'type': 'float', 'count': 1, 'values': [1.0]},
    {'name': 'FogColor', 'type': 'float', 'count': 4, 'values': [0.0, 0.0, 0.0, 0.0]},
    {'name': 'FogShape', 'type': 'int', 'count': 1, 'values': [0]},
]


def vanilla_json(name):
    return {'vertex': name, 'fragment': name, 'samplers': [{'name': 'Sampler0'}, {'name': 'Sampler2'}],
            'uniforms': [dict(u) for u in VANILLA_UNIFORMS]}


def shader_json(name):
    data = vanilla_json(name)
    data['uniforms'].append({'name': 'GameTime', 'type': 'float', 'count': 1, 'values': [0.0]})
    return json.dumps(data, indent=4) + '\n'


def as_vanilla(src):
    """The shader with the cloth taken out again: the cloth block, its two uniforms and the three lines in main()
    removed, pos and normal read as Position and Normal (what they are for every vertex cloth_move returns from
    early). write_shaders() requires this to be the client's own shader, byte for byte."""
    head, rest = src.split('// aetherion-cloth:begin\n')
    _block, tail = rest.split('// aetherion-cloth:end\n')
    out = head.replace('uniform sampler2D Sampler0;\n', '', 1).replace('uniform float GameTime;\n', '', 1)
    tail = tail.replace('    vec3 pos = Position;\n    vec3 normal = Normal;\n    cloth_move(pos, normal);\n', '', 1)
    tail = tail.replace('vec4(pos, 1.0)', 'vec4(Position, 1.0)').replace('fog_distance(pos,', 'fog_distance(Position,')
    tail = tail.replace(', normal, Color)', ', Normal, Color)')
    return out + tail[1:] if out.endswith('\n\n') and tail.startswith('\n') else out + tail


def write_shaders():
    jar = os.environ.get('MC_CLIENT_JAR')
    if jar and os.path.exists(jar):
        with zipfile.ZipFile(jar) as z:
            for name in SHADERS:
                real = json.loads(z.read('assets/minecraft/shaders/core/%s.json' % name).decode('utf-8'))
                assert real == vanilla_json(name), ('the client describes %s differently now' % name, real)
                vsh = z.read('assets/minecraft/shaders/core/%s.vsh' % name).decode('utf-8')
                assert 'gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);' in vsh, name
    os.makedirs(SHADER_DIR, exist_ok=True)
    src = shader_source()
    assert src.isascii(), 'a core shader must be plain ASCII (GLSL 1.50 source character set)'
    if jar and os.path.exists(jar):
        with zipfile.ZipFile(jar) as z:
            for name in SHADERS:
                vanilla = z.read('assets/minecraft/shaders/core/%s.vsh' % name).decode('utf-8')
                assert as_vanilla(src) == vanilla, ('the cloth shader is more than vanilla + cloth_move', name)
    for name in SHADERS:
        with open(os.path.join(SHADER_DIR, name + '.vsh'), 'w', encoding='utf-8', newline='\n') as f:
            f.write(src)
        with open(os.path.join(SHADER_DIR, name + '.json'), 'w', encoding='utf-8', newline='\n') as f:
            f.write(shader_json(name))


# ------------------------------------------------------------------------------------------------- the audit
def _pngs(root):
    if os.path.isfile(root) and zipfile.is_zipfile(root):
        with zipfile.ZipFile(root) as z:
            for n in z.namelist():
                if n.lower().endswith('.png'):
                    yield root + '!' + n, z.read(n)
        return
    for dp, _dn, fn in os.walk(root):
        for f in fn:
            if f.lower().endswith('.png'):
                with open(os.path.join(dp, f), 'rb') as fh:
                    yield os.path.join(dp, f), fh.read()


def _point_map(px):
    """The texels of an RGBA array (h, w, 4) the shader takes for a point texel (cloth_is_point)."""
    import numpy as np
    r, g, b, a = (px[..., k].astype(np.int64) for k in range(4))
    return (a == MAGIC_POINT) & ((b >> 4) == ((r * 151 + g * 89 + (b & 15) * 43 + SALT_POINT) & 15))


def _params_map(px):
    """The texels the shader takes for a params texel (cloth_is_params)."""
    return (px[..., 3] == MAGIC_PARAMS) & (px[..., 1] == SIGN_PARAMS) & (px[..., 0] > 0)


def audit(roots):
    """Every texture under the roots (folders or zips). The shader moves a vertex only if a point texel P touches
    its UV point AND the params texel P + d (d the diagonal step out of that probe) is one too. In a foreign
    texture that pair is a collision; a point texel on a texture's border whose P + d falls outside it is a risk
    (it needs a params texel in the very corner texel of an atlas neighbour). Lone markers are counted, harmless.
    Our own sprites must keep their outer ring (the moat) free of markers."""
    import numpy as np
    files = foreign_alpha = ours = lone_p = lone_q = 0
    hits = []
    for root in roots:
        for name, raw in _pngs(root):
            try:
                img = Image.open(io.BytesIO(raw))
                img.load()
                px = np.asarray(img.convert('RGBA'))
            except Exception as e:      # an unreadable file is no texture the game can draw
                print('unreadable:', name, e)
                continue
            files += 1
            own = os.path.basename(name.split('!')[-1]).startswith('wave_') and '/item/world/' in name.replace(
                os.sep, '/')
            P, Q = _point_map(px), _params_map(px)
            if own:
                ours += int(P.sum() + Q.sum())
                moat = P | Q
                moat[1:-1, 1:-1] = False
                for y, x in zip(*np.nonzero(moat)):
                    hits.append((name, int(x), int(y), tuple(int(v) for v in px[y, x]), 'marker in the moat'))
                continue
            foreign_alpha += int(((px[..., 3] == MAGIC_POINT) | (px[..., 3] == MAGIC_PARAMS)).sum())
            lone_p += int(P.sum())
            lone_q += int(Q.sum())
            H, W = P.shape
            for y, x in zip(*np.nonzero(P)):
                for dx, dy in PROBES:
                    qx, qy = x + dx, y + dy
                    if not (0 <= qx < W and 0 <= qy < H):
                        hits.append((name, int(x), int(y), tuple(int(v) for v in px[y, x]), 'risk at the border'))
                    elif Q[qy, qx]:
                        hits.append((name, int(x), int(y), tuple(int(v) for v in px[y, x]), 'collision'))
    kinds = {}
    for h in hits:
        kinds[h[4]] = kinds.get(h[4], 0) + 1
    print('%d textures; outside our sprites: %d texels with a marker alpha (%d or %d), %d lone point markers, '
          '%d lone params markers, %d point+params pairs (collisions), %d point markers on a border (risks); '
          'our sprites: %d data texels, %d in their moats' % (
              files, foreign_alpha, MAGIC_POINT, MAGIC_PARAMS, lone_p, lone_q, kinds.get('collision', 0),
              kinds.get('risk at the border', 0), ours, kinds.get('marker in the moat', 0)))
    for h in hits[:20]:
        print('  ', h)
    return not hits


def main(argv):
    if argv[:1] == ['--shaders']:
        write_shaders()
    elif argv[:1] == ['--audit']:
        sys.exit(0 if audit(argv[1:]) else 1)
    else:
        print(__doc__)


if __name__ == '__main__':
    main(sys.argv[1:])
