"""PetForge core: pet bodies as modelled, textured parts.

A body is a small bone tree (the same bones the gaits in de.aetherion.aethermobs.pet.body.Gaits animate) and, on
every bone, one or more PARTS. A part is a handful of cuboids with their own painted texture; in the game it is ONE
item display showing ONE item model, so a head with snout, nose and whiskers costs the server what a single wool
box cost before.

Space. Rig space as in the plugin: +Z forward, +X left, +Y up. Everything here is measured in pet pixels (pp);
``ppb`` pixels make one block at size 1, so 32 means twice the texel density of a vanilla mob. A cuboid is given
relative to its bone's pivot, in the bone's own rest frame.

What comes out (see export.py):
  * assets/aetherion/models/item/pet/<species>/<part>.json and textures/item/pet/<species>.png (one atlas each),
  * the CustomModelData codes (codes.json, append-only, so a code never changes its meaning),
  * pet-bodies.json for the plugin: bones, roles, parts, sizes.
"""
import math

import numpy as np

DIRS = ("north", "south", "west", "east", "up", "down")
NORMAL = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0), "up": (0, 1, 0),
          "down": (0, -1, 0)}


# ------------------------------------------------------------------------------------------------ colours
def hx(s):
    s = s.lstrip("#")
    return tuple(int(s[i:i + 2], 16) for i in (0, 2, 4))


def _hsv(rgb):
    import colorsys
    return colorsys.rgb_to_hsv(rgb[0] / 255.0, rgb[1] / 255.0, rgb[2] / 255.0)


def _rgb(h, s, v):
    import colorsys
    r, g, b = colorsys.hsv_to_rgb(h % 1.0, min(max(s, 0.0), 1.0), min(max(v, 0.0), 1.0))
    return (int(round(r * 255)), int(round(g * 255)), int(round(b * 255)))


class Ramp:
    """Five tones of one material, dark to light. Shadows lean to cold, lights to warm (hand-pixelled look)."""

    def __init__(self, tones, noise=0.05):
        self.tones = [tuple(t) for t in tones]
        self.noise = noise

    @staticmethod
    def of(base, noise=0.05, contrast=1.0, warm=0.035):
        base = hx(base) if isinstance(base, str) else base
        h, s, v = _hsv(base)
        steps = (-0.34, -0.17, 0.0, 0.12, 0.23)
        tones = []
        for k in steps:
            k *= contrast
            # darker tones: a little more saturation, hue drifts towards blue-violet; lighter: towards yellow
            dh = -warm * k * 1.6 if 0.08 < h < 0.75 else warm * k * 1.6
            ns = s * (1.0 - 0.35 * max(k, 0.0)) + 0.10 * max(-k, 0.0) * (1.0 if s > 0.08 else 0.0)
            nv = v + k if k < 0 else v + k * (1.0 - v) * 2.2
            tones.append(_rgb(h + dh, ns, nv))
        return Ramp(tones, noise)

    def tone(self, i):
        return self.tones[max(0, min(len(self.tones) - 1, int(i)))]


def ramp(base, **kw):
    return Ramp.of(base, **kw)


# ------------------------------------------------------------------------------------------------ geometry
class Bone:
    def __init__(self, name, parent, pivot, rest=(0.0, 0.0, 0.0)):
        self.name = name
        self.parent = parent          # Bone or None (None = hangs on the root)
        self.pivot = tuple(float(v) for v in pivot)   # pp, relative to the parent's pivot
        self.rest = tuple(float(v) for v in rest)     # pitch, yaw, roll in degrees (Rig.euler)
        self.index = -1

    def matrix(self):
        """4x4 rest transform into rig space (pp)."""
        m = np.eye(4)
        if self.parent is not None:
            m = self.parent.matrix()
        t = np.eye(4)
        t[:3, 3] = self.pivot
        return m @ t @ euler(*self.rest)


def euler(pitch, yaw, roll):
    """Rig.euler: rotateY(yaw) * rotateX(-pitch) * rotateZ(roll), degrees."""
    cy, sy = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
    cx, sx = math.cos(math.radians(-pitch)), math.sin(math.radians(-pitch))
    cz, sz = math.cos(math.radians(roll)), math.sin(math.radians(roll))
    ry = np.array([[cy, 0, sy, 0], [0, 1, 0, 0], [-sy, 0, cy, 0], [0, 0, 0, 1]], dtype=float)
    rx = np.array([[1, 0, 0, 0], [0, cx, -sx, 0], [0, sx, cx, 0], [0, 0, 0, 1]], dtype=float)
    rz = np.array([[cz, -sz, 0, 0], [sz, cz, 0, 0], [0, 0, 1, 0], [0, 0, 0, 1]], dtype=float)
    return ry @ rx @ rz


def axis_rot(axis, deg, origin):
    c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    if axis == "x":
        r = np.array([[1, 0, 0, 0], [0, c, -s, 0], [0, s, c, 0], [0, 0, 0, 1]], dtype=float)
    elif axis == "y":
        r = np.array([[c, 0, s, 0], [0, 1, 0, 0], [-s, 0, c, 0], [0, 0, 0, 1]], dtype=float)
    else:
        r = np.array([[c, -s, 0, 0], [s, c, 0, 0], [0, 0, 1, 0], [0, 0, 0, 1]], dtype=float)
    t = np.eye(4)
    t[:3, 3] = origin
    ti = np.eye(4)
    ti[:3, 3] = [-origin[0], -origin[1], -origin[2]]
    return t @ r @ ti


class Face:
    """One side of a cuboid: a small image seen from outside (u to the right, v down)."""

    def __init__(self, cub, d, w, h):
        self.cub, self.dir = cub, d
        self.w, self.h = w, h
        self.img = np.zeros((h, w, 4), dtype=np.uint8)
        self.light = np.zeros((h, w), dtype=np.float32)       # shading value before quantising
        self.ramp_of = np.zeros((h, w), dtype=np.int32)       # index into the species' ramp list
        self.locked = np.zeros((h, w), dtype=bool)            # decal pixels: shading leaves them alone
        self.rect = None                                      # (x, y) in the atlas

    # --- where a texel sits in the cuboid's own space (pp, relative to the bone pivot, before the element turn)
    def points(self):
        c = self.cub
        x0, y0, z0, x1, y1, z1 = c.box
        w, h = self.w, self.h
        i = (np.arange(w) + 0.5) / w
        j = (np.arange(h) + 0.5) / h
        I, J = np.meshgrid(i, j)
        d = self.dir
        if d == "south":
            X, Y, Z = x0 + I * (x1 - x0), y1 - J * (y1 - y0), np.full_like(I, z1)
        elif d == "north":
            X, Y, Z = x1 - I * (x1 - x0), y1 - J * (y1 - y0), np.full_like(I, z0)
        elif d == "east":
            X, Y, Z = np.full_like(I, x1), y1 - J * (y1 - y0), z1 - I * (z1 - z0)
        elif d == "west":
            X, Y, Z = np.full_like(I, x0), y1 - J * (y1 - y0), z0 + I * (z1 - z0)
        elif d == "up":
            X, Y, Z = x0 + I * (x1 - x0), np.full_like(I, y1), z0 + J * (z1 - z0)
        else:
            X, Y, Z = x0 + I * (x1 - x0), np.full_like(I, y0), z1 - J * (z1 - z0)
        return X, Y, Z

    # --- drawing helpers for decals: integer texel coordinates, (0, 0) top left as seen from outside
    def px(self, u, v, colour, a=255):
        if 0 <= u < self.w and 0 <= v < self.h:
            self.img[v, u] = (colour[0], colour[1], colour[2], a)
            self.locked[v, u] = True

    def rect_fill(self, u0, v0, u1, v1, colour, a=255):
        for v in range(v0, v1):
            for u in range(u0, u1):
                self.px(u, v, colour, a)

    def clear(self, u, v):
        if 0 <= u < self.w and 0 <= v < self.h:
            self.img[v, u] = (0, 0, 0, 0)
            self.locked[v, u] = True

    def mirror_px(self, u, v, colour, a=255):
        self.px(u, v, colour, a)
        self.px(self.w - 1 - u, v, colour, a)


class Cuboid:
    def __init__(self, name, box, rot=None, faces=DIRS, tag=None, mat=0, inflate=0.0, alpha=255):
        x0, y0, z0, x1, y1, z1 = [float(v) for v in box]
        self.name = name
        self.box = (min(x0, x1), min(y0, y1), min(z0, z1), max(x0, x1), max(y0, y1), max(z0, z1))
        self.rot = rot                # (axis, degrees, (ox, oy, oz)) : multiples of 22.5 up to 45
        self.tag = tag or name
        self.mat = mat                # default ramp index for the whole cuboid
        self.inflate = inflate        # drawn this much larger on every side (overlays that must not z-fight)
        self.alpha = alpha            # how solid the painted texels are (wing membranes: about 150)
        self.faces = {}
        bx = self.box
        sx, sy, sz = bx[3] - bx[0], bx[4] - bx[1], bx[5] - bx[2]
        for d in faces:
            if d in ("north", "south"):
                w, h = sx, sy
            elif d in ("west", "east"):
                w, h = sz, sy
            else:
                w, h = sx, sz
            if w <= 0 or h <= 0:
                continue
            self.faces[d] = Face(self, d, max(1, int(math.ceil(w - 1e-6))), max(1, int(math.ceil(h - 1e-6))))

    def face(self, d):
        return self.faces[d]

    def local(self):
        """4x4 of the element's own turn (identity without one)."""
        if not self.rot:
            return np.eye(4)
        axis, deg, origin = self.rot
        return axis_rot(axis, deg, origin)


class Part:
    """What one item display shows: cuboids on one bone."""

    def __init__(self, name, bone, tier=0, bright=False, shadow=False, view=None, min_rarity=None, alt_of=None):
        self.name = name
        self.bone = bone
        self.cuboids = []
        self.tier = tier              # 0 core, 1 detail (only posed when a player is near), 2 rarity extra
        self.bright = bright
        self.shadow = shadow
        self.view = view
        self.min_rarity = min_rarity  # e.g. "RARE": only built from that rarity on
        self.alt_of = alt_of          # (part name, kind): an alternative look of that part ("blink", "happy")

    def add(self, name, box, **kw):
        c = Cuboid(name, box, **kw)
        self.cuboids.append(c)
        return c

    def get(self, name):
        for c in self.cuboids:
            if c.name == name:
                return c
        raise KeyError(name)


class Body:
    """One species: bones, parts, what the gaits may move, and how it is painted."""

    def __init__(self, sid, skeleton, ppb=32, dragon=False):
        self.id = sid
        self.skeleton = skeleton
        self.ppb = ppb
        self.dragon = dragon
        self.bones = []
        self.parts = []
        self.roles = {}
        self.ramps = []               # list of Ramp; cuboid.mat / painter pick by index
        self.painters = []            # fn(P) run in order on every face: sets P.ramp where it wants
        self.size = 1.0
        self.top = None               # pp above the feet where the name plate hangs (None = from the bounds)
        self.middle = None            # pp: body centre height (catch beam, effects)
        self.body_half = None
        self.shiny = None             # dict ramp index -> Ramp for the shiny coat (None = hue turn)
        self.notes = ""

    # --- building
    def bone(self, name, parent, pivot, rest=(0, 0, 0)):
        b = Bone(name, parent, pivot, rest)
        b.index = len(self.bones) + 1          # 0 is the rig's root
        self.bones.append(b)
        return b

    def part(self, name, bone, **kw):
        p = Part(name, bone, **kw)
        self.parts.append(p)
        return p

    def ramp(self, r):
        self.ramps.append(r if isinstance(r, Ramp) else Ramp.of(r))
        return len(self.ramps) - 1

    def paint(self, fn):
        self.painters.append(fn)
        return fn

    def get(self, name):
        for p in self.parts:
            if p.name == name:
                return p
        raise KeyError(name)

    # --- measuring (rest pose, pp in rig space)
    def bounds(self, skip=()):
        lo = np.array([1e9, 1e9, 1e9])
        hi = -lo
        for p in self.parts:
            if p.alt_of or p.min_rarity or p.name in skip:
                continue
            m = p.bone.matrix()
            for c in p.cuboids:
                for corner in corners(c):
                    v = (m @ c.local() @ np.array([corner[0], corner[1], corner[2], 1.0]))[:3]
                    lo = np.minimum(lo, v)
                    hi = np.maximum(hi, v)
        return lo, hi


def corners(c):
    x0, y0, z0, x1, y1, z1 = c.box
    g = c.inflate
    x0, y0, z0, x1, y1, z1 = x0 - g, y0 - g, z0 - g, x1 + g, y1 + g, z1 + g
    return [(x, y, z) for x in (x0, x1) for y in (y0, y1) for z in (z0, z1)]


# ------------------------------------------------------------------------------------------------ painting
class P:
    """What a painter sees of one face: positions in rig space (pp) and the face it belongs to."""

    def __init__(self, body, part, cub, face, X, Y, Z, n):
        self.body, self.part, self.cub, self.face = body, part, cub, face
        self.x, self.y, self.z = X, Y, Z          # rig space, rest pose
        self.n = n                                # outward normal in rig space
        self.name = part.name
        self.tag = cub.tag
        self.bone = part.bone.name
        self.ramp = face.ramp_of                  # int array: write ramp indices here
        self.light = face.light                   # float array: add to it for local light / dark

    def set(self, mask, ramp_index):
        self.ramp[mask] = ramp_index

    def is_part(self, *names):
        return self.name in names or any(self.name.startswith(n + "_") for n in names)


def hash01(x, y, z, seed=0):
    """Deterministic per-texel noise in 0..1 (stable between runs and between the two coats of a species)."""
    v = np.sin(x * 12.9898 + y * 78.233 + z * 37.719 + seed * 4.123) * 43758.5453
    return v - np.floor(v)


BASE_LIGHT = {"up": 0.68, "south": 0.58, "north": 0.52, "west": 0.55, "east": 0.55, "down": 0.42}


def shade(body):
    """Paints every face of every part: ramp by the species' painters, tone by a small set of light rules."""
    seed = sum(ord(ch) for ch in body.id)
    for part in body.parts:
        m = part.bone.matrix()
        for cub in part.cuboids:
            ml = m @ cub.local()
            for d, face in cub.faces.items():
                X, Y, Z = face.points()
                pts = np.stack([X, Y, Z, np.ones_like(X)], axis=-1) @ ml.T
                nv = ml[:3, :3] @ np.array(NORMAL[d], dtype=float)
                face.ramp_of[:] = cub.mat
                face.light[:] = 0.0
                view = P(body, part, cub, face, pts[..., 0], pts[..., 1], pts[..., 2], nv)
                for fn in body.painters:
                    fn(view)
                w, h = face.w, face.h
                light = face.light + BASE_LIGHT[d]
                # the turned normal shifts the base light a little (a tilted ear is lit like a slope)
                light += 0.10 * float(nv[1]) - 0.10 * NORMAL[d][1]
                if d in ("north", "south", "west", "east"):
                    if h >= 3:
                        light[0, :] += 0.10                       # the top row catches light
                        light[-1, :] -= 0.12                      # the bottom row sits in shade
                    if w >= 4:
                        light[:, 0] -= 0.05
                        light[:, -1] -= 0.05
                    if h >= 6:
                        light += np.linspace(0.05, -0.05, h)[:, None]
                elif d == "up":
                    if w >= 4 and h >= 4:
                        light[0, :] -= 0.05
                        light[-1, :] -= 0.05
                        light[:, 0] -= 0.05
                        light[:, -1] -= 0.05
                for r_index in np.unique(face.ramp_of):
                    r = body.ramps[int(r_index)]
                    sel = face.ramp_of == r_index
                    noise = (hash01(np.floor(view.x), np.floor(view.y), np.floor(view.z), seed) - 0.5) * 2.0 * r.noise
                    val = light + noise
                    n = len(r.tones)
                    idx = np.clip(np.round(val * (n - 1) * 1.25 - 0.25), 0, n - 1).astype(int)
                    tones = np.array(r.tones, dtype=np.uint8)
                    rgb = tones[idx]
                    keep = sel & ~face.locked
                    face.img[..., :3][keep] = rgb[keep]
                    face.img[..., 3][keep] = cub.alpha


# ------------------------------------------------------------------------------------------------ atlas
def pack(body, gutter=1):
    """Shelf-packs every face into one atlas. Returns the atlas image (numpy RGBA) and its size."""
    faces = []
    for part in body.parts:
        for cub in part.cuboids:
            for d in DIRS:
                if d in cub.faces:
                    faces.append(cub.faces[d])
    faces.sort(key=lambda f: (-f.h, -f.w))
    size = 32
    while True:
        x = y = shelf = 0
        ok = True
        for f in faces:
            fw, fh = f.w + 2 * gutter, f.h + 2 * gutter
            if fw > size:
                ok = False
                break
            if x + fw > size:
                x = 0
                y += shelf
                shelf = 0
            if y + fh > size:
                ok = False
                break
            f.rect = (x + gutter, y + gutter)
            x += fw
            shelf = max(shelf, fh)
        if ok:
            break
        size *= 2
        if size > 1024:
            raise ValueError("%s: atlas over 1024" % body.id)
    atlas = np.zeros((size, size, 4), dtype=np.uint8)
    for f in faces:
        x, y = f.rect
        atlas[y:y + f.h, x:x + f.w] = f.img
        # gutter: repeat the edge texels so neighbours never bleed in at a distance (mip levels)
        if gutter:
            atlas[y - 1, x:x + f.w] = f.img[0]
            atlas[y + f.h, x:x + f.w] = f.img[-1]
            atlas[y - 1:y + f.h + 1, x - 1] = atlas[y - 1:y + f.h + 1, x]
            atlas[y - 1:y + f.h + 1, x + f.w] = atlas[y - 1:y + f.h + 1, x + f.w - 1]
    return atlas, size


# ------------------------------------------------------------------------------------------------ the shiny coat
def shiny_ramp(r, turn=0.5, sat=1.15, val=1.06):
    tones = []
    for t in r.tones:
        h, s, v = _hsv(t)
        tones.append(_rgb(h + turn, s * sat, v * val))
    return Ramp(tones, r.noise)
