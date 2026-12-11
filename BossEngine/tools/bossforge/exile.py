"""The Exile bosses' own matter: every piece of their bodies and everything they throw, as painted models.

The Exile bosses (Hollow Sun, Seraphine and the Hand, the Herald and Helios, the Unbroken and Nihil, Aetherion)
were built out of scaled vanilla blocks: a quartz doll, a blackstone dragon, froglight stars, stained glass light.
Robb, after the Borderlands bosses got bodies of their own: "die ganzen anderen Bosse, die jetzt schon im Exil
verlinkt sind ... ebenfalls overhaulen ... die Attacken der Bosse, die Modelle, die Sounds, oben die Bossbar."

Their rigs stay (thousands of lines of choreography hang on them). What changes is what every display shows: a
model from here instead of a block. A model here is a BLOCK PIECE: it is written so that an item display showing
it fills exactly the unit cube a block display fills under the same transformation. A rig keeps every matrix it
ever computed; de.aetherion.bossengine.body.BossBlocks swaps what is shown.

    python3 exile.py preview <dir> [set ...]     sheets only, nothing written into the repo
    python3 exile.py write                        models, atlases, codes, the catalog boss-blocks.json

A piece is authored in pixels about the middle of its box: the box of a piece of size (sx, sy, sz) rig units is
(-sx/2 .. sx/2) * ppu and so on. Detail may reach out of the box: up to one and a half box lengths below the
box's low corner and half a box length beyond its high corner on every axis (the limits of a model).

Names (see BossBlocks): <set>/<piece>, <set>/<piece>@<material> (another look of the piece),
<set>/m_<material> (the boss's own version of a plain block, a 16 pixel cube stretched like the block was).

What comes out:
  * assets/aetherion/models/item/exile/<set>/<piece>.json and textures/item/exile/<set>.png,
  * CustomModelData rows on minecraft:music_disc_relic from 9401 (exile_codes.json, append-only),
  * BossEngine/src/main/resources/boss-blocks.json for BossBlocks.
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image

import bossforge
from bossforge import Boss, forge, render, petexport, noise
from forge import hx, ramp

PACK = bossforge.PACK
MODELS = os.path.join(PACK, "models", "item", "exile")
TEXTURES = os.path.join(PACK, "textures", "item", "exile")
CATALOG = os.path.join(bossforge.REPO, "BossEngine", "src", "main", "resources", "boss-blocks.json")
CODES = os.path.join(bossforge.HERE, "exile_codes.json")
DUMP = os.path.join(bossforge.REPO, "BossEngine", "tools", "bossforge", "exile_rigs.json")
MATERIAL = bossforge.MATERIAL
FIRST_CODE = 9401
REF = "aetherion:item/exile/"
SWAP = {"north": "south", "south": "north", "east": "west", "west": "east", "up": "up", "down": "down"}


# ------------------------------------------------------------------------------------------------ the kit
class FixedBone:
    """Where a piece rests in its rig, as one matrix (pixels): the painters and the preview see the body whole."""

    def __init__(self, name, m):
        self.name = name
        self.parent = None
        self.pivot = (0.0, 0.0, 0.0)
        self.rest = (0.0, 0.0, 0.0)
        self.index = 1
        self.m = np.array(m, dtype=float)

    def matrix(self):
        return self.m


def quat(x, y, z, w):
    n = math.sqrt(x * x + y * y + z * z + w * w) or 1.0
    x, y, z, w = x / n, y / n, z / n, w / n
    return np.array([
        [1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
        [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
        [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])


def rest(centre=(0.0, 0.0, 0.0), rot=None):
    """A rest frame from a centre (rig units) and a quaternion (x, y, z, w) or a 3x3."""
    m = np.eye(4)
    if rot is not None:
        m[:3, :3] = quat(*rot) if len(rot) == 4 else np.array(rot, dtype=float)
    m[:3, 3] = centre
    return m


class Kit(Boss):
    """One boss: one atlas. Pieces are block pieces (see the module text)."""

    def __init__(self, sid, ppu=16.0, cap=26.0):
        super().__init__(sid, ppb=32)
        self.ppu = float(ppu)       # pixels to a rig unit, before the cap
        self.cap = float(cap)       # no side of a piece is painted with more pixels than this
        self.frames = {}            # piece name -> its box in pixels
        self.loose = set()          # pieces that are no part of the body at rest (props, looks, plain matter)
        self.looks = {}             # material -> (kind, ramp indices, options)
        self.seed = sum(ord(ch) for ch in sid)
        self.paint(_paint_looks)

    # ---- what a material is to this boss
    def look(self, material, kind, cols, **opts):
        """This boss's own version of a material: how it is painted wherever it shows."""
        ramps_ = []
        for c in cols:
            if isinstance(c, (list, tuple)) and c and isinstance(c[0], (str, tuple, list)):
                ramps_.append(self.ramp(lit(*c)))
            else:
                ramps_.append(self.ramp(ramp(c, noise=opts.get("noise", 0.03))))
        self.looks[material] = (kind, ramps_, opts)
        return self

    def mat(self, material):
        """(tag, ramp) for a cuboid made of that material."""
        if material not in self.looks:
            if material not in LOOKS:
                raise KeyError("%s: no look for %s" % (self.id, material))
            kind, cols, opts = LOOKS[material]
            self.look(material, kind, cols, **opts)
        return {"tag": "k:" + material, "mat": self.looks[material][1][0],
                "alpha": self.looks[material][2].get("alpha", 255)}

    # ---- pieces
    def piece(self, name, size, at=None, loose=False, bright=False, frame=None):
        """A piece whose box is ``size`` rig units; ``at`` is its rest frame (rig units), None = at the origin.
        ``frame`` is the box in pixels the piece is authored in (default: the size in pixels, capped)."""
        size = [max(1e-4, float(v)) for v in size]
        if frame is None:
            frame = tuple(min(self.cap, max(2.0, round(v * self.ppu))) for v in size)
        frame = tuple(float(v) for v in frame)
        m = np.eye(4) if at is None else np.array(at, dtype=float)
        px = np.eye(4)
        scale = [size[i] * self.ppu / frame[i] for i in range(3)]
        px[:3, :3] = m[:3, :3] @ np.diag(scale)
        px[:3, 3] = m[:3, 3] * self.ppu
        part = self.part(name, FixedBone(name, px), bright=bright)
        self.frames[name] = frame
        if loose:
            self.loose.add(name)
        return part

    def cube(self, name, px=16.0, loose=True, bright=False, at=None):
        """A piece in a cube frame of ``px`` pixels (a star, a lump of rock): it may hold turned elements."""
        return self.piece(name, (px / self.ppu,) * 3, at=at, loose=loose, bright=bright, frame=(px, px, px))

    def prop(self, name, frame, bright=False):
        """A loose piece authored in a frame of pixels (what a boss throws): the game stretches it to its box."""
        return self.piece(name, tuple(v / self.ppu for v in frame), loose=True, bright=bright, frame=frame)

    def matter(self, material):
        """The boss's own version of a plain block: a cube stretched in the game like the block was. A block that
        is no cube (a rod of light, a chain, a lantern, a crystal) keeps the room the block took in its box."""
        name = "m_" + material
        if material in NOT_CUBES or any(p.name == name for p in self.parts):
            return None
        part = self.prop(name, (12.0, 12.0, 12.0))
        k = self.mat(material)
        if material == "end_rod":
            part.add("rod", (-0.8, -6, -0.8, 0.8, 6, 0.8), **k)
            part.add("foot", (-1.5, -6, -1.5, 1.5, -5.2, 1.5), **k)
        elif material == "chain":
            for j in range(4):
                y0 = -6 + j * 3
                if j % 2 == 0:
                    part.add("link%d" % j, (-1.2, y0, -0.4, 1.2, y0 + 3.4, 0.4), **k)
                else:
                    part.add("link%d" % j, (-0.4, y0, -1.2, 0.4, y0 + 3.4, 1.2), **k)
        elif material in ("lantern", "soul_lantern"):
            part.add("cage", (-2.2, -6, -2.2, 2.2, -0.8, 2.2), **k)
            part.add("cap", (-1.5, -0.8, -1.5, 1.5, 0.6, 1.5), **self.mat("chain"))
            part.add("ring", (-0.5, 0.6, -0.5, 0.5, 2.0, 0.5), **self.mat("chain"))
        elif material in ("amethyst_cluster", "pointed_dripstone"):
            for j, (x, z, h, w) in enumerate(((0, 0, 12, 2.0), (-2.6, 1.2, 8, 1.5), (2.4, -1.6, 9, 1.5), (1.0, 2.8, 6, 1.2), (-1.4, -2.8, 7, 1.2))):
                part.add("c%d_a" % j, (x - w, -6, z - w, x + w, -6 + h * 0.6, z + w), **k)
                part.add("c%d_b" % j, (x - w * 0.5, -6 + h * 0.55, z - w * 0.5, x + w * 0.5, -6 + h, z + w * 0.5), **k)
        else:
            part.add("box", (-6, -6, -6, 6, 6, 6), **k)
        return part


NOT_CUBES = {"dark_oak_stairs", "spruce_trapdoor", "oak_fence", "torch", "light", "ender_eye", "snow", "amethyst"}


# ------------------------------------------------------------------------------------------------ shading
def shade(kit):
    """forge.shade for block pieces: a piece's frame may be stretched (the light goes by the true normal), a
    painter also sees the piece's own space (lx, ly, lz), the texel grid (u, v), may say how solid a texel is
    (alpha) and may pick a tone outright (tone: light that does not shade)."""
    seed = kit.seed
    for part in kit.parts:
        m = part.bone.matrix()
        for cub in part.cuboids:
            ml = m @ cub.local()
            cl = cub.local()
            for d, face in cub.faces.items():
                X, Y, Z = face.points()
                one = np.ones_like(X)
                pts = np.stack([X, Y, Z, one], axis=-1) @ ml.T
                loc = np.stack([X, Y, Z, one], axis=-1) @ cl.T
                nv = ml[:3, :3] @ np.array(forge.NORMAL[d], dtype=float)
                nv = nv / (np.linalg.norm(nv) or 1.0)
                face.ramp_of[:] = cub.mat
                face.light[:] = 0.0
                view = forge.P(kit, part, cub, face, pts[..., 0], pts[..., 1], pts[..., 2], nv)
                view.lx, view.ly, view.lz = loc[..., 0], loc[..., 1], loc[..., 2]
                h, w = face.h, face.w
                view.u, view.v = np.meshgrid(np.arange(w), np.arange(h))
                view.w, view.h = w, h
                view.alpha = np.full((h, w), float(cub.alpha), dtype=np.float32)
                view.tone = np.full((h, w), np.nan, dtype=np.float32)
                view.frame = kit.frames.get(part.name, (16.0, 16.0, 16.0))
                for fn in kit.painters:
                    fn(view)
                light = face.light + forge.BASE_LIGHT[d]
                light += 0.10 * float(nv[1]) - 0.10 * forge.NORMAL[d][1]
                if d in ("north", "south", "west", "east"):
                    if h >= 3:
                        light[0, :] += 0.10
                        light[-1, :] -= 0.12
                    if w >= 4:
                        light[:, 0] -= 0.05
                        light[:, -1] -= 0.05
                    if h >= 6:
                        light += np.linspace(0.05, -0.05, h)[:, None]
                elif d == "up" and w >= 4 and h >= 4:
                    light[0, :] -= 0.05
                    light[-1, :] -= 0.05
                    light[:, 0] -= 0.05
                    light[:, -1] -= 0.05
                for r_index in np.unique(face.ramp_of):
                    r = kit.ramps[int(r_index)]
                    sel = face.ramp_of == r_index
                    nz = (forge.hash01(np.floor(view.lx), np.floor(view.ly), np.floor(view.lz), seed) - 0.5) * 2.0 * r.noise
                    val = light + nz
                    n = len(r.tones)
                    idx = np.clip(np.round(val * (n - 1) * 1.25 - 0.25), 0, n - 1)
                    idx = np.where(np.isnan(view.tone), idx, np.clip(view.tone, 0, n - 1)).astype(int)
                    rgb = np.array(r.tones, dtype=np.uint8)[idx]
                    keep = sel & ~face.locked
                    face.img[..., :3][keep] = rgb[keep]
                    face.img[..., 3][keep] = np.clip(view.alpha, 0, 255).astype(np.uint8)[keep]


def n3(P, seed, cell=1.0):
    """Noise in the piece's own space (stable however the piece rests)."""
    return forge.hash01(np.floor(P.lx / cell + 300), np.floor(P.ly / cell + 300), np.floor(P.lz / cell + 300), seed)


def smooth3(P, seed, cell):
    """Soft noise: the cell noise blended over its neighbours."""
    def at(dx, dy, dz):
        return forge.hash01(np.floor(P.lx / cell + 300) + dx, np.floor(P.ly / cell + 300) + dy,
                            np.floor(P.lz / cell + 300) + dz, seed)
    fx = (P.lx / cell + 300) % 1.0
    fy = (P.ly / cell + 300) % 1.0
    fz = (P.lz / cell + 300) % 1.0
    out = 0.0
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                wgt = (fx if dx else 1 - fx) * (fy if dy else 1 - fy) * (fz if dz else 1 - fz)
                out = out + wgt * at(dx, dy, dz)
    return out


def _edge(P, n=1):
    return (P.u < n) | (P.u >= P.w - n) | (P.v < n) | (P.v >= P.h - n)


# ---- the kinds of matter. r = the look's ramps, o = its options.
def _k_stone(P, r, o, seed):
    big = smooth3(P, seed, 4.0)
    fine = n3(P, seed + 1, 1.0)
    P.set(big < 0.36, r[1])
    P.set((fine < 0.07) & (big > 0.3), r[2])
    crack = np.abs(np.sin(P.lx * 0.83 + P.ly * 1.31 + P.lz * 1.07 + big * 7.0))
    P.set((crack < 0.07) & (n3(P, seed + 2, 3.0) < 0.55), r[1])
    P.light -= 0.10 * (crack < 0.07)
    if len(r) > 3:                       # a vein of light in the cracks
        vein = (crack < 0.045) & (smooth3(P, seed + 3, 6.0) > o.get("vein", 0.62))
        P.set(vein, r[3])
        P.tone[vein] = 3 + (fine[vein] > 0.5)
    if P.w >= 6 and P.h >= 6:
        P.light -= 0.08 * _edge(P)


def _k_metal(P, r, o, seed):
    fine = n3(P, seed, 1.0)
    P.light += (fine - 0.5) * 0.06
    if P.w >= 5 and P.h >= 5:
        P.set(_edge(P), r[1])
        inner = (P.u == 1) | (P.v == 1)
        P.set(inner & ~_edge(P), r[2])
        P.light += 0.10 * ((P.v == 1) & ~_edge(P))
    if P.w >= 9 and P.h >= 9 and o.get("rivets", True):
        for (cu, cv) in ((2, 2), (P.w - 3, 2), (2, P.h - 3), (P.w - 3, P.h - 3)):
            P.set((P.u == cu) & (P.v == cv), r[2])
            P.light += 0.2 * ((P.u == cu) & (P.v == cv))
    if o.get("etch") and P.w >= 7 and P.h >= 7:
        band = (np.abs(P.v - P.h // 2) <= 0) & (P.u > 2) & (P.u < P.w - 3)
        P.set(band, r[1])
    # a soft sheen that runs across the face
    P.light += 0.07 * np.sin((P.u + P.v * 0.6) * 0.5 + seed)


def _k_light(P, r, o, seed):
    cu, cv = (P.w - 1) / 2.0, (P.h - 1) / 2.0
    du = np.abs(P.u - cu) / max(1.0, cu + 0.5)
    dv = np.abs(P.v - cv) / max(1.0, cv + 0.5)
    rim = np.maximum(du, dv)
    flick = smooth3(P, seed, 2.5)
    tone = 4.2 - rim * 2.4 + (flick - 0.5) * 1.6
    P.tone[:] = np.clip(np.round(tone), o.get("lo", 1), 4)
    if o.get("alpha"):
        P.alpha[:] = o["alpha"] + (1.0 - rim) * o.get("core", 60)


def _k_glass(P, r, o, seed):
    a = float(o.get("alpha", 120))
    streak = np.sin((P.u * 0.9 + P.v * 0.55) + smooth3(P, seed, 4.0) * 5.0)
    P.tone[:] = 2 + (streak > 0.55) + (streak > 0.9)
    P.alpha[:] = a + 45.0 * (streak > 0.55)
    if P.w >= 4 and P.h >= 4:
        e = _edge(P)
        P.tone[e] = 4
        P.alpha[e] = min(255.0, a + 95.0)


def _k_molten(P, r, o, seed):
    a = smooth3(P, seed, 3.2)
    b = smooth3(P, seed + 5, 3.2)
    c = np.sin(P.lx * 0.9 + a * 6.0) * np.sin(P.ly * 0.9 + b * 6.0) * np.sin(P.lz * 0.9 + (a + b) * 3.0)
    crack = np.abs(c)
    P.set(crack >= 0.0, r[0])
    P.set(n3(P, seed + 2, 1.0) < 0.12, r[1] if len(r) > 2 else r[0])
    hot = crack < o.get("hot", 0.085)
    warm = (crack < 0.2) & ~hot
    P.set(warm, r[-1])
    P.tone[warm] = 0 + (n3(P, seed + 3, 1.0)[warm] > 0.5)
    P.set(hot, r[-1])
    P.tone[hot] = 3 + (n3(P, seed + 4, 1.0)[hot] > 0.4)


def _k_crystal(P, r, o, seed):
    band = np.floor((P.lx + P.ly * 0.62 + P.lz * 0.81) / 2.6)
    hb = forge.hash01(band, band * 0.37, 1.0, seed)
    P.light += (hb - 0.5) * 0.34
    P.set(hb < 0.3, r[1])
    fine = n3(P, seed + 1, 1.0)
    vein = (np.abs(np.sin(P.lx * 0.7 - P.ly * 1.1 + P.lz * 0.9 + hb * 5.0)) < o.get("vein", 0.11))
    P.set(vein, r[-1])
    P.tone[vein] = 2 + 2 * (fine[vein] > 0.45)
    if o.get("alpha"):
        P.alpha[:] = o["alpha"]
        P.alpha[vein] = 255


def _k_porcelain(P, r, o, seed):
    soft = smooth3(P, seed, 5.0)
    P.light += (soft - 0.5) * 0.10 + 0.05
    hair = np.abs(np.sin(P.lx * 1.27 + soft * 9.0) * np.sin(P.ly * 1.13 + smooth3(P, seed + 1, 5.0) * 9.0))
    line = (hair < 0.022) & (smooth3(P, seed + 2, 7.0) > 0.5)
    P.set(line, r[1])
    if P.w >= 6 and P.h >= 6:
        P.light -= 0.07 * _edge(P)


def _k_wood(P, r, o, seed):
    along = P.u if P.w >= P.h else P.v
    across = P.v if P.w >= P.h else P.u
    g = forge.hash01(np.floor(across), 3.0, 7.0, seed)
    P.set(g < 0.3, r[1])
    P.set(g > 0.86, r[2])
    P.light += (forge.hash01(np.floor(across), np.floor(along / 5.0), 1.0, seed + 1) - 0.5) * 0.10
    plank = (across % 5) == 4
    P.set(plank, r[1])
    P.light -= 0.10 * plank


def _k_cloth(P, r, o, seed):
    fold = np.sin(P.u * 0.95 + smooth3(P, seed, 5.0) * 3.0)
    P.light += 0.13 * fold
    P.set(fold < -0.72, r[1])
    P.set(((P.u + P.v) % 2 == 0) & (n3(P, seed + 1, 1.0) < 0.25), r[2])
    if P.h >= 6:
        P.set(P.v >= P.h - 1, r[1])


def _k_earth(P, r, o, seed):
    fine = n3(P, seed, 1.0)
    P.set(fine < 0.22, r[1])
    P.set(fine > 0.9, r[2])
    P.light += (smooth3(P, seed + 1, 4.0) - 0.5) * 0.16
    if len(r) > 3:                       # what grows on top of it
        if P.face.dir == "up":
            P.set(fine >= 0.0, r[3])
            P.set(fine < 0.25, r[4] if len(r) > 4 else r[3])
        elif P.face.dir != "down":
            depth = 2 + (forge.hash01(P.u, 1.0, 2.0, seed + 2) * 2.2).astype(int)
            top = P.v < depth
            P.set(top, r[3])
            P.set(top & (fine < 0.25), r[4] if len(r) > 4 else r[3])


def _k_void(P, r, o, seed):
    big = smooth3(P, seed, 4.5)
    P.set(big < 0.42, r[1])
    P.light -= 0.10
    star = n3(P, seed + 1, 1.0) < o.get("stars", 0.035)
    P.set(star, r[2])
    P.tone[star] = 3 + (n3(P, seed + 2, 1.0)[star] > 0.5)
    if len(r) > 3:
        wisp = (np.abs(np.sin(P.lx * 0.6 + P.ly * 0.8 + big * 8.0)) < 0.06) & (big > 0.55)
        P.set(wisp, r[3])
        P.tone[wisp] = 2


def _k_bone(P, r, o, seed):
    streak = forge.hash01(np.floor(P.u if P.w < P.h else P.v), 2.0, 5.0, seed)
    P.set(streak < 0.28, r[1])
    P.light += 0.06
    P.set(n3(P, seed + 1, 1.0) < 0.05, r[1])


def _k_leaf(P, r, o, seed):
    fine = n3(P, seed, 1.0)
    P.set(fine < 0.3, r[1])
    P.set(fine > 0.85, r[2])
    P.alpha[n3(P, seed + 1, 1.0) < 0.2] = 0


def _k_scale(P, r, o, seed):
    """A hide of scales: rows that overlap, a lit rim on each, embers in the seams where the hide is thin."""
    row = P.v // 3
    col = (P.u + (row % 2) * 2) % 4
    bottom = (P.v % 3 == 2)
    side = (col == 0) & ~bottom
    big = smooth3(P, seed, 5.0)
    P.light += (big - 0.5) * 0.14
    P.set(bottom, r[1])
    P.light -= 0.06 * side
    P.set((P.v % 3 == 0) & (col == 2), r[2])
    if len(r) > 3:
        hot = bottom & (smooth3(P, seed + 3, 4.0) > o.get("vein", 0.66))
        P.set(hot, r[3])
        P.tone[hot] = 1 + np.round(n3(P, seed + 4, 1.0)[hot] * 3.0)


KINDS = {"scale": _k_scale, "stone": _k_stone, "metal": _k_metal, "light": _k_light, "glass": _k_glass, "molten": _k_molten,
         "crystal": _k_crystal, "porcelain": _k_porcelain, "wood": _k_wood, "cloth": _k_cloth, "earth": _k_earth,
         "void": _k_void, "bone": _k_bone, "leaf": _k_leaf}


def _paint_looks(P):
    if not P.tag.startswith("k:"):
        return
    material = P.tag[2:].split(":")[0]
    kit = P.body
    if material not in kit.looks:
        return
    kind, r, o = kit.looks[material]
    seed = kit.seed + sum(ord(ch) for ch in material) + sum(ord(ch) for ch in P.name) * 3
    P.set(P.ramp >= 0, r[0])
    KINDS[kind](P, r, o, seed)


# ---- what a material is when a boss has not said otherwise (kind, colours, options)
def _glass(col, alpha=120):
    return ("glass", [col], {"alpha": alpha})


def _lightc(*tones, **o):
    return ("light", [list(tones)], o)


LOOKS = {
    # the dark stones
    "blackstone": ("stone", ["#2c2731", "#1b1820", "#454050"], {}),
    "polished_blackstone": ("stone", ["#34303c", "#211e27", "#514b5e"], {}),
    "polished_blackstone_bricks": ("stone", ["#322e39", "#1f1c25", "#4c4658"], {}),
    "chiseled_polished_blackstone": ("stone", ["#3a3542", "#231f29", "#5a5368"], {}),
    "gilded_blackstone": ("stone", ["#2f2a33", "#1c1921", "#4a4352", ["#7a4f10", "#b98524", "#e3b041", "#f7d774", "#fff0b0"]], {"vein": 0.45}),
    "basalt": ("stone", ["#3b3a40", "#26252a", "#55545c"], {}),
    "polished_basalt": ("stone", ["#44434a", "#2a292e", "#62616b"], {}),
    "deepslate": ("stone", ["#3a3a40", "#252529", "#4f4f58"], {}),
    "polished_deepslate": ("stone", ["#424249", "#2a2a2f", "#5a5a64"], {}),
    "deepslate_tiles": ("stone", ["#333338", "#202024", "#48484f"], {}),
    "deepslate_bricks": ("stone", ["#38383e", "#232327", "#4d4d55"], {}),
    "cracked_deepslate_tiles": ("stone", ["#313136", "#1d1d21", "#45454c"], {}),
    "cracked_deepslate_bricks": ("stone", ["#36363c", "#212125", "#4a4a52"], {}),
    "chiseled_deepslate": ("stone", ["#3c3c43", "#26262b", "#55555e"], {}),
    "cobbled_deepslate": ("stone", ["#3d3d44", "#28282d", "#57575f"], {}),
    "bedrock": ("stone", ["#2b2b2e", "#17171a", "#4a4a50"], {}),
    "obsidian": ("crystal", ["#1a1426", "#0e0a16", ["#2c1f47", "#3d2a63", "#5a3d91", "#7a55bf", "#a886e8"]], {"vein": 0.05}),
    "crying_obsidian": ("crystal", ["#1d1230", "#100a1c", ["#4a1f9a", "#6a2fd0", "#8d4dff", "#b98aff", "#e6d4ff"]], {"vein": 0.2}),
    "netherite_block": ("metal", ["#3a3438", "#211d20", "#5b5358"], {}),
    "stone": ("stone", ["#6f6f73", "#56565a", "#8a8a8f"], {}),
    "cobblestone": ("stone", ["#68686c", "#4e4e52", "#86868b"], {}),
    "andesite": ("stone", ["#74767a", "#5a5c60", "#8e9094"], {}),
    "tuff": ("stone", ["#5d6058", "#474a43", "#767a70"], {}),
    "stone_bricks": ("stone", ["#6b6b6f", "#525256", "#87878c"], {}),
    # the pale stones
    "smooth_quartz": ("porcelain", ["#ece6dc", "#b9ae9f"], {}),
    "quartz_block": ("porcelain", ["#ece6dc", "#b9ae9f"], {}),
    "chiseled_quartz_block": ("porcelain", ["#e6dfd3", "#b1a595"], {}),
    "quartz_pillar": ("porcelain", ["#e9e2d7", "#b5a999"], {}),
    "quartz_bricks": ("porcelain", ["#e7e0d5", "#b3a797"], {}),
    "calcite": ("porcelain", ["#e2e0d9", "#aeaba1"], {}),
    "white_glazed_terracotta": ("porcelain", ["#f1ece4", "#c4b6a6"], {}),
    "smooth_sandstone": ("porcelain", ["#dccfa6", "#a9986b"], {}),
    "sandstone": ("porcelain", ["#d6c898", "#a29163"], {}),
    "bone_block": ("bone", ["#e3dcc6", "#b3a98a"], {}),
    "pointed_dripstone": ("bone", ["#d9cfe6", "#9c8fb3"], {}),
    # metals
    "gold_block": ("metal", ["#e9b93f", "#a8741c", "#ffe891"], {}),
    "iron_block": ("metal", ["#c9ccd2", "#8b8f98", "#f4f6fa"], {}),
    "chain": ("metal", ["#5c6068", "#3a3d44", "#8d919a"], {"rivets": False}),
    "heavy_core": ("metal", ["#4a4c58", "#2d2e37", "#737688"], {}),
    # light
    "shroomlight": _lightc("#c2551a", "#ee7f1f", "#ffab3a", "#ffd676", "#fff3c4"),
    "ochre_froglight": _lightc("#c48a1c", "#eeb62f", "#ffd95a", "#ffeE96", "#fffbe0"),
    "pearlescent_froglight": _lightc("#b48ac2", "#dab4e2", "#f1d6f2", "#fbeefa", "#ffffff"),
    "verdant_froglight": _lightc("#4c9a54", "#7cc97e", "#b0e9ae", "#dcf8d8", "#ffffff"),
    "sea_lantern": _lightc("#6fa6b4", "#a4d3dc", "#d0eef1", "#eefafa", "#ffffff"),
    "glowstone": _lightc("#a8741c", "#dba539", "#f7cf62", "#ffe9a0", "#fff8dc"),
    "end_rod": _lightc("#c9b98f", "#e9dcb4", "#f8f0d6", "#fffaec", "#ffffff"),
    "white_concrete": _lightc("#d9d4c6", "#ece8dc", "#f7f4ec", "#fdfcf7", "#ffffff"),
    "light": _lightc("#d9d4c6", "#ece8dc", "#f7f4ec", "#fdfcf7", "#ffffff", alpha=60),
    "lantern": _lightc("#a8611c", "#dc9a34", "#f9c75a", "#ffe69a", "#fff6d6"),
    "soul_lantern": _lightc("#1c7f8c", "#34b5c2", "#6fe0e6", "#b6f6f6", "#eaffff"),
    "torch": _lightc("#a8611c", "#dc9a34", "#f9c75a", "#ffe69a", "#fff6d6"),
    "redstone_block": _lightc("#6e0a0a", "#a81212", "#e02222", "#ff5a4a", "#ffb0a0"),
    "yellow_concrete": _lightc("#b98a12", "#e2b01e", "#f9d13a", "#ffe77a", "#fff6c4"),
    "magenta_concrete": _lightc("#7a1f8a", "#a92fbd", "#d44fe6", "#ee8af7", "#fbd0ff"),
    "light_blue_concrete": _lightc("#1f6f9a", "#2f9acb", "#56c0ee", "#96dcfa", "#d6f3ff"),
    "red_concrete": _lightc("#6e1212", "#9c1c1c", "#c62a2a", "#e85a4e", "#ffa696"),
    "gray_concrete": ("stone", ["#4a4d52", "#33363a", "#666a70"], {}),
    "black_concrete": ("void", ["#0c0b12", "#050408", ["#3b2a66", "#5a3d91", "#7a55bf", "#b99cf0", "#efe6ff"]], {}),
    "sculk": ("void", ["#0b1a20", "#060d12", ["#0f5a66", "#168a94", "#22c3c4", "#7cf0e6", "#d6fffa"]], {"stars": 0.06}),
    "ender_eye": _lightc("#3b1a66", "#6a2fd0", "#a86bff", "#d9bcff", "#ffffff"),
    # fire
    "magma_block": ("molten", ["#2a1410", "#3d1a12", ["#8a2408", "#c8400c", "#f07818", "#ffb53a", "#ffe9a0"]], {}),
    "netherrack": ("molten", ["#4a1a1a", "#5e2424", ["#8a2408", "#c8400c", "#f07818", "#ffb53a", "#ffe9a0"]], {"hot": 0.03}),
    "amethyst_block": ("crystal", ["#6a45b8", "#4a2d8a", ["#8a62d6", "#a884ee", "#c6a8ff", "#e2d0ff", "#ffffff"]], {}),
    "amethyst_cluster": ("crystal", ["#7a55c8", "#55359a", ["#9a72e6", "#b894f6", "#d2b8ff", "#eadcff", "#ffffff"]], {"vein": 0.16}),
    "amethyst": ("crystal", ["#7a55c8", "#55359a", ["#9a72e6", "#b894f6", "#d2b8ff", "#eadcff", "#ffffff"]], {"vein": 0.16}),
    "packed_ice": ("crystal", ["#8ab4e8", "#6a94d0", ["#a8ccf4", "#c4defa", "#dcecfd", "#eef6ff", "#ffffff"]], {}),
    "blue_ice": ("crystal", ["#6a9ae0", "#4a7ac8", ["#8ab4f0", "#a8ccf8", "#c8e0fc", "#e4f0ff", "#ffffff"]], {}),
    # wood and cloth (her theatre)
    "dark_oak_planks": ("wood", ["#3e2a18", "#2a1b0e", "#55391f"], {}),
    "spruce_planks": ("wood", ["#6b4d2c", "#4d361d", "#87643b"], {}),
    "oak_planks": ("wood", ["#a8834c", "#7f6136", "#c4a064"], {}),
    "dark_oak_stairs": ("wood", ["#3e2a18", "#2a1b0e", "#55391f"], {}),
    "spruce_trapdoor": ("wood", ["#6b4d2c", "#4d361d", "#87643b"], {}),
    "oak_log": ("wood", ["#6a5232", "#4a3820", "#8a6c44"], {}),
    "birch_log": ("wood", ["#d8d4c6", "#3a3a36", "#f0ede2"], {}),
    "spruce_log": ("wood", ["#3e2c1a", "#2a1c0e", "#553c22"], {}),
    "oak_fence": ("wood", ["#a8834c", "#7f6136", "#c4a064"], {}),
    "crafting_table": ("wood", ["#8a6238", "#5e4124", "#b0844e"], {}),
    "hay_block": ("wood", ["#c8a22c", "#96761a", "#e6c452"], {}),
    "red_wool": ("cloth", ["#9c1c22", "#6a1016", "#c43a3e"], {}),
    "white_wool": ("cloth", ["#e9e6df", "#bdb7ab", "#ffffff"], {}),
    # the world Nihil eats
    "dirt": ("earth", ["#7a5638", "#5a3e26", "#96704c"], {}),
    "coarse_dirt": ("earth", ["#6e4e34", "#523822", "#8a6646"], {}),
    "podzol": ("earth", ["#7a5638", "#5a3e26", "#96704c", "#5a4020", "#3e2a12"], {}),
    "grass_block": ("earth", ["#7a5638", "#5a3e26", "#96704c", "#5c9a3a", "#3f7526"], {}),
    "mycelium": ("earth", ["#7a5638", "#5a3e26", "#96704c", "#7a6a80", "#5c4e62"], {}),
    "dirt_path": ("earth", ["#7a5638", "#5a3e26", "#96704c", "#9a8450", "#7a6638"], {}),
    "moss_block": ("earth", ["#5a7a2c", "#42601e", "#74963e"], {}),
    "sand": ("earth", ["#dccfa0", "#b8a878", "#efe6c0"], {}),
    "red_sand": ("earth", ["#b8642a", "#8e4a1c", "#d4844a"], {}),
    "gravel": ("earth", ["#84807c", "#625e5a", "#a29e98"], {}),
    "clay": ("earth", ["#9aa2b0", "#767e8c", "#b8c0cc"], {}),
    "mud": ("earth", ["#3e3a3e", "#2a262a", "#565256"], {}),
    "packed_mud": ("earth", ["#8e6a50", "#6a4c38", "#aa866a"], {}),
    "snow_block": ("earth", ["#f2f6fa", "#cdd6e2", "#ffffff"], {}),
    "snow": ("earth", ["#f2f6fa", "#cdd6e2", "#ffffff"], {}),
    "end_stone": ("earth", ["#dcdc9e", "#b4b47a", "#f0f0be"], {}),
    "end_stone_bricks": ("earth", ["#d8d89a", "#b0b076", "#ececba"], {}),
    "granite": ("earth", ["#9a6a56", "#76503e", "#b88670"], {}),
    "diorite": ("earth", ["#bcbcc0", "#94949a", "#dcdce0"], {}),
    "mossy_cobblestone": ("earth", ["#68686c", "#4e4e52", "#86868b", "#5a7a2c", "#42601e"], {}),
    "mossy_stone_bricks": ("earth", ["#6b6b6f", "#525256", "#87878c", "#5a7a2c", "#42601e"], {}),
    "cracked_stone_bricks": ("stone", ["#68686c", "#4a4a4e", "#84848a"], {}),
    "prismarine": ("earth", ["#5a9a8a", "#3e7668", "#7abcaa"], {}),
    "dark_prismarine": ("earth", ["#2e5a4c", "#1e4034", "#42766a"], {}),
    "orange_terracotta": ("earth", ["#a0541e", "#7a3e14", "#bc7036"], {}),
    "warped_wart_block": ("earth", ["#167a7c", "#0e5a5c", "#2a9a9a"], {}),
    "warped_nylium": ("earth", ["#4a1a1a", "#361212", "#5e2424", "#2a8a7a", "#1c6a5c"], {}),
    "crimson_nylium": ("earth", ["#4a1a1a", "#361212", "#5e2424", "#b0222a", "#8a1820"], {}),
    "red_mushroom_block": ("earth", ["#c02a26", "#941c1a", "#e04a44"], {}),
    "oak_leaves": ("leaf", ["#4a8a2a", "#35681c", "#62a83c"], {}),
    "birch_leaves": ("leaf", ["#6a9a48", "#4e7832", "#84b660"], {}),
    "spruce_leaves": ("leaf", ["#3a6a3a", "#284e28", "#4e844e"], {}),
    "jungle_leaves": ("leaf", ["#3e9a22", "#2c7616", "#56b836"], {}),
    "cherry_leaves": ("leaf", ["#e8a8c8", "#c880a6", "#f8ccde"], {}),
}
for _c, _hex in (("white", "#fff6e0"), ("orange", "#ff9a2e"), ("yellow", "#ffd84a"), ("red", "#e83a2a"),
                 ("purple", "#9a4dff"), ("magenta", "#e04dff"), ("pink", "#ff8ac8"), ("light_blue", "#6ac8ff"),
                 ("cyan", "#3ad8d8"), ("lime", "#9aff5a"), ("light_gray", "#d0d0d8"), ("black", "#1a1426")):
    _h = hx(_hex)
    LOOKS[_c + "_stained_glass"] = ("glass", [[tuple(int(v * k) for v in _h) for k in (0.55, 0.72, 0.86, 1.0)]
                                              + [tuple(min(255, int(v + (255 - v) * 0.55)) for v in _h)]],
                                    {"alpha": 150 if _c == "black" else 120})


# ------------------------------------------------------------------------------------------------ shapes
def chamfer(part, f, k, name="c", cut=None, grow=0.0):
    """The piece's box with its edges cut: three crossed boxes."""
    fx, fy, fz = f
    c = cut if cut is not None else max(0.8, min(fx, fy, fz) * 0.14)
    hx_, hy, hz = fx / 2 + grow, fy / 2 + grow, fz / 2 + grow
    if min(fx, fy, fz) < 4.5:
        part.add(name, (-hx_, -hy, -hz, hx_, hy, hz), **k)
        return
    part.add(name + "x", (-hx_, -hy + c, -hz + c, hx_, hy - c, hz - c), **k)
    part.add(name + "y", (-hx_ + c, -hy, -hz + c, hx_ - c, hy, hz - c), **k)
    part.add(name + "z", (-hx_ + c, -hy + c, -hz, hx_ - c, hy - c, hz), **k)


def spike(part, f, k, axis=1, sign=1, steps=4, name="s", bend=(0.0, 0.0), tip=None, base=1.0, sharp=0.16):
    """A horn, a claw, a fang, a ray: it narrows along ``axis`` towards ``sign``, bent a little if asked."""
    other = [i for i in range(3) if i != axis]
    half = [f[0] / 2, f[1] / 2, f[2] / 2]
    for i in range(steps):
        t0, t1 = i / steps, (i + 1) / steps
        w = base + (sharp - base) * (i / max(1, steps - 1))
        lo = [0.0, 0.0, 0.0]
        hi = [0.0, 0.0, 0.0]
        a0 = -half[axis] + t0 * f[axis]
        a1 = -half[axis] + t1 * f[axis] + (0.3 if i < steps - 1 else 0.0)
        if sign < 0:
            a0, a1 = -a1, -a0
        lo[axis], hi[axis] = a0, a1
        for j, o in enumerate(other):
            off = bend[j] * half[o] * (t0 + t1) / 2.0
            lo[o] = -half[o] * w + off
            hi[o] = half[o] * w + off
        kk = dict(tip) if (tip and i == steps - 1) else dict(k)
        part.add("%s%d" % (name, i), (lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]), **kk)


def ball(part, name, radius, k, layers=5, squash=1.0, cy=0.0, cx=0.0, cz=0.0):
    """A stepped ball: eight-sided layers (two crossed boxes each)."""
    for i in range(layers):
        t0 = -1.0 + 2.0 * i / layers
        t1 = -1.0 + 2.0 * (i + 1) / layers
        tm = (t0 + t1) / 2.0
        r = radius * math.sqrt(max(0.0, 1.0 - tm * tm))
        a, b_ = r, r * 0.62
        y0, y1 = cy + t0 * radius * squash, cy + t1 * radius * squash
        part.add("%s%d_x" % (name, i), (cx - a, y0, cz - b_, cx + a, y1, cz + b_), **k)
        part.add("%s%d_z" % (name, i), (cx - b_, y0 + 0.02, cz - a, cx + b_, y1 - 0.02, cz + a), **k)


def lump(part, name, r, k, seed=1, knobs=8):
    """A jagged lump about the middle: a core and knobs that stick out of it, no two alike."""
    rnd = np.random.RandomState(seed)
    part.add(name + "_core", (-r * 0.62, -r * 0.62, -r * 0.62, r * 0.62, r * 0.62, r * 0.62), **k)
    dirs = ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1), (1, 1, 0), (-1, 0, 1), (0, -1, -1),
            (1, 0, -1), (-1, 1, 1), (1, -1, 1))
    for i, (dx, dy, dz) in enumerate(dirs[:knobs]):
        w = r * rnd.uniform(0.26, 0.42)
        c = np.array([dx, dy, dz], dtype=float)
        c = c / np.linalg.norm(c) * r * rnd.uniform(0.46, 0.58) + rnd.uniform(-0.1, 0.1, 3) * r
        lo = np.clip(c - w, -r, r)
        hi = np.clip(c + w, -r, r)
        part.add("%s_k%d" % (name, i), (lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]), **k)


def band(part, f, k, axis=1, at=0.0, width=1.6, grow=0.7, name="band"):
    """A ring round the piece across ``axis`` (a strap, a cuff)."""
    half = [f[0] / 2 + grow, f[1] / 2 + grow, f[2] / 2 + grow]
    lo = [-half[0], -half[1], -half[2]]
    hi = [half[0], half[1], half[2]]
    lo[axis] = at * f[axis] / 2 - width / 2
    hi[axis] = at * f[axis] / 2 + width / 2
    part.add(name, (lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]), **k)


def rel(part, f, name, box, k):
    """A cuboid given in parts of the piece's box: -0.5 .. 0.5 is the box itself on every axis."""
    # a model reaches half a box beyond the high side of its box and one and a half beyond the low side: no further
    u0, v0, w0, u1, v1, w1 = [min(1.0, max(-2.0, float(v))) for v in box]
    return part.add(name, (u0 * f[0], v0 * f[1], w0 * f[2], u1 * f[0], v1 * f[1], w1 * f[2]), **k)


def flat(col):
    c = hx(col) if isinstance(col, str) else col
    return forge.Ramp([c] * 5, 0.0)


def lit(*cols):
    """A ramp given tone by tone, dark to light (five tones; fewer are spread)."""
    tones = [hx(c) if isinstance(c, str) else tuple(c) for c in cols]
    while len(tones) < 5:
        tones.append(tones[-1])
    return forge.Ramp(tones[:5], 0.0)


# ------------------------------------------------------------------------------------------------ the rigs' own boxes
def rigs():
    """What BossEngine's ExileRigsTest wrote: every box of every Exile rig, with where it rests."""
    if not os.path.exists(DUMP):
        return {}
    with open(DUMP, encoding="utf-8") as f:
        return json.load(f)


def rig_pieces(kit, rig, prefix="p", shape=None, skip=(), fine=None, ppu=None, loose=False):
    """A piece for every box of a rig. ``shape(i, entry, part, frame)`` may build the piece itself (return True);
    what it leaves is built by what the box is made of and what it is (a horn narrows, a body has cut edges)."""
    out = []
    for i, e in enumerate(rigs()[rig]):
        if e.get("item") or i in skip:
            out.append(None)
            continue
        name = "%s%d" % (prefix, i)
        hidden = e["group"] in HIDDEN_AT_REST
        frame = None
        if ppu or (fine and i in fine):
            k_ = (ppu or kit.ppu) * (fine.get(i, 1.0) if fine else 1.0)
            cap = kit.cap * (1.5 if fine and i in fine else 1.0)
            frame = tuple(min(cap, max(2.0, round(v * k_))) for v in e["s"])
        part = kit.piece(name, e["s"], at=rest(e["c"], e["q"]), loose=hidden or loose, frame=frame)
        f = kit.frames[name]
        if not (shape and shape(i, e, part, f)):
            auto_shape(kit, part, f, e)
        out.append(part)
    return out


HIDDEN_AT_REST = {"crack", "eyesClosed", "browEye", "armcrack0", "armcrack1"}
SPIKY = {"horn", "claw", "fang", "spine", "needle", "ray"}


def auto_shape(kit, part, f, e):
    k = kit.mat(e["mat"])
    group = e["group"]
    kind = kit.looks[e["mat"]][0]
    if group in SPIKY:
        axis = int(np.argmax(f))
        spike(part, f, k, axis=axis, sign=e.get("sign", 1), steps=4 if f[axis] >= 8 else 3)
    elif kind in ("light", "glass", "molten") or min(f) < 3.0:
        part.add("box", (-f[0] / 2, -f[1] / 2, -f[2] / 2, f[0] / 2, f[1] / 2, f[2] / 2), **k)
    else:
        chamfer(part, f, k)


# ------------------------------------------------------------------------------------------------ export
def _bounds(c):
    x0, y0, z0, x1, y1, z1 = c.box
    g = c.inflate
    return x0 - g, y0 - g, z0 - g, x1 + g, y1 + g, z1 + g


def model_json(kit, part, size, texture):
    """The model of a block piece: turned half round and shifted so an item display puts it where a block would be."""
    sx, sy, sz = kit.frames[part.name]
    r = petexport._r

    def mx(x):
        return 8.0 - 16.0 * (x + sx / 2.0) / sx

    def my(y):
        return 8.0 + 16.0 * (y + sy / 2.0) / sy

    def mz(z):
        return 8.0 - 16.0 * (z + sz / 2.0) / sz

    elements = []
    for c in part.cuboids:
        x0, y0, z0, x1, y1, z1 = _bounds(c)
        frm = [mx(x1), my(y0), mz(z1)]
        to = [mx(x0), my(y1), mz(z0)]
        faces = {}
        k = 16.0 / size
        for d, face in c.faces.items():
            x, y = face.rect
            uv = [x * k, y * k, (x + face.w) * k, (y + face.h) * k]
            if d in ("up", "down"):
                uv = [uv[2], uv[3], uv[0], uv[1]]
            faces[SWAP[d]] = {"uv": [r(v) for v in uv], "texture": "#0"}
        el = {"from": [r(v) for v in frm], "to": [r(v) for v in to], "faces": faces}
        if c.rot:
            axis, deg, origin = c.rot
            if abs(deg) > 45.0001 or abs(deg / 22.5 - round(deg / 22.5)) > 1e-6:
                raise ValueError("%s/%s: an element turns in steps of 22.5 up to 45, not %s" % (part.name, c.name, deg))
            across = {"x": (sy, sz), "y": (sx, sz), "z": (sx, sy)}[axis]
            if abs(across[0] - across[1]) > 1e-6:
                raise ValueError("%s/%s: a turned element needs a box that is square across the turn" % (part.name, c.name))
            el["rotation"] = {"origin": [r(mx(origin[0])), r(my(origin[1])), r(mz(origin[2]))], "axis": axis,
                              "angle": r(deg if axis == "y" else -deg)}
        for v in el["from"] + el["to"]:
            if v < -16.0001 or v > 32.0001:
                raise ValueError("%s/%s leaves the model box: %s" % (part.name, c.name, v))
        elements.append(el)
    return {"textures": {"0": texture, "particle": texture}, "elements": elements}


def write(kits):
    codes = {}
    if os.path.exists(CODES):
        with open(CODES, encoding="utf-8") as f:
            codes = json.load(f)

    def code_for(key):
        if key not in codes:
            codes[key] = max(list(codes.values()) + [FIRST_CODE - 1]) + 1
            if codes[key] >= 12001:
                raise SystemExit("no code left for %s: the monsters (bossforge.MOB_FIRST) begin at 12001" % key)
        return codes[key]

    catalog = {"version": 1, "material": MATERIAL.upper(), "blocks": {}}
    rows = []
    seen = set()
    os.makedirs(TEXTURES, exist_ok=True)
    for kit in kits:
        shade(kit)
        atlas, size = forge.pack(kit)
        ref = REF + kit.id
        Image.fromarray(atlas, "RGBA").save(os.path.join(TEXTURES, kit.id + ".png"), optimize=True)
        folder = os.path.join(MODELS, kit.id)
        os.makedirs(folder, exist_ok=True)
        for part in kit.parts:
            model = model_json(kit, part, size, ref)
            fname = part.name.replace("@", "__") + ".json"
            with open(os.path.join(folder, fname), "w", encoding="utf-8", newline="\n") as f:
                json.dump(model, f, separators=(",", ":"))
            seen.add((kit.id, fname))
            key = "%s/%s" % (kit.id, part.name)
            code = code_for(key)
            rows.append([code, "%s/%s" % (ref, part.name.replace("@", "__"))])
            catalog["blocks"][key] = code
        if getattr(kit, "ground", None):
            # what this fight shows as the block it is, on purpose (the ground of its island): nothing to report
            catalog.setdefault("ground", {})[kit.id] = sorted(kit.ground)
        print("%-10s %3d pieces, atlas %4d" % (kit.id, len(kit.parts), size))
    with open(CODES, "w", encoding="utf-8", newline="\n") as f:
        json.dump(codes, f, indent=1, sort_keys=True)
        f.write("\n")
    with open(CATALOG, "w", encoding="utf-8", newline="\n") as f:
        json.dump(catalog, f, separators=(",", ":"), sort_keys=True)
        f.write("\n")
    with open(bossforge.ICONS, encoding="utf-8") as f:
        registry = json.load(f)
    # the bodies own the rows of item/boss on this material, the props those of item/prop, this the rows of item/exile
    kept = [row for row in registry.get(MATERIAL, []) if not row[1].startswith(REF)]
    registry[MATERIAL] = sorted(kept + rows)
    with open(bossforge.ICONS, "w", encoding="utf-8", newline="\n") as f:
        json.dump(registry, f, indent=2, sort_keys=True)
        f.write("\n")
    if os.path.isdir(MODELS):
        for sid in os.listdir(MODELS):
            folder = os.path.join(MODELS, sid)
            if not os.path.isdir(folder):
                continue
            for name in os.listdir(folder):
                if (sid, name) not in seen:
                    os.remove(os.path.join(folder, name))
            if not os.listdir(folder):
                os.rmdir(folder)
    return catalog


# ------------------------------------------------------------------------------------------------ preview
def _only(kit, names):
    one = Boss(kit.id, ppb=kit.ppb)
    one.bones, one.ramps = kit.bones, kit.ramps
    one.parts = [p for p in kit.parts if p.name in names]
    return one


def preview(kits, out, px=5, single=True):
    os.makedirs(out, exist_ok=True)
    bg = (40, 44, 56, 255)
    for kit in kits:
        shade(kit)
        body = [p.name for p in kit.parts if p.name not in kit.loose]
        if body:
            views = ((-32, 14), (-90, 6), (148, 16), (0, 6))
            tiles = [render.render(_only(kit, set(body)), yaw=y, pitch=p, px=px, bg=bg) for (y, p) in views]
            w = sum(t.width for t in tiles) + 8 * (len(tiles) + 1)
            h = max(t.height for t in tiles) + 16
            sheet = Image.new("RGBA", (w, h), bg)
            x = 8
            for t in tiles:
                sheet.alpha_composite(t, (x, h - 8 - t.height))
                x += t.width + 8
            path = os.path.join(out, "exile_%s_body.png" % kit.id)
            sheet.save(path)
            print(path, sheet.size)
        loose = [p for p in kit.parts if p.name in kit.loose]
        if loose and single:
            tiles = []
            for part in loose:
                one = Boss(kit.id, ppb=kit.ppb)
                one.bones, one.ramps = kit.bones, kit.ramps
                flat_part = forge.Part(part.name, FixedBone(part.name, np.eye(4)), bright=part.bright)
                flat_part.cuboids = part.cuboids
                one.parts = [flat_part]
                for (yaw, pitch) in ((-30, 22),):
                    tiles.append(render.render(one, yaw=yaw, pitch=pitch, px=max(2, px - 1), bg=bg))
            cols = 10
            tw = max(t.width for t in tiles) + 8
            th = max(t.height for t in tiles) + 8
            rows_ = (len(tiles) + cols - 1) // cols
            sheet = Image.new("RGBA", (cols * tw + 8, rows_ * th + 8), bg)
            for i, t in enumerate(tiles):
                sheet.alpha_composite(t, (8 + (i % cols) * tw, 8 + (i // cols) * th + th - 8 - t.height))
            path = os.path.join(out, "exile_%s_loose.png" % kit.id)
            sheet.save(path)
            print(path, sheet.size)
        atlas, size = forge.pack(kit)
        print("%-10s %3d pieces (%d of the body), atlas %4d" % (kit.id, len(kit.parts), len(body), size))


def all_kits():
    import exile_kits
    return exile_kits.all_kits()


if __name__ == "__main__":
    mode = sys.argv[1] if len(sys.argv) > 1 else "preview"
    if mode == "preview":
        only = set(sys.argv[3:])
        preview([k for k in all_kits() if not only or k.id in only], sys.argv[2])
    elif mode == "write":
        cat = write(all_kits())
        print("wrote %d pieces" % len(cat["blocks"]))
    else:
        raise SystemExit(__doc__)
