"""Built rock: outcrops, spires and overhangs shaped for one spot (the library's boulders are for scattering).

A rock is a union of ellipsoids with a noisy skin, laid in strata: every band of two or three blocks is one stone,
with a few cells of the next band's stone let in, so a face reads as bedded rock and not as a speckle. `carve` cuts
a recess (a shelter under an overhang, a doorway); `lean` shears the whole mass. None of the tones uses a block the
mmo-r mining rules treat as ore or minable stone.
"""
import math

from noise import hash01, value

TONES = {
    # bands from the foot up (repeating), the cap on flat tops, the scree at the foot
    "waste": dict(bands=["cobbled_deepslate", "tuff", "tuff", "smooth_basalt", "tuff", "andesite", "tuff",
                         "cobbled_deepslate", "tuff"],
                  cap=["tuff", "andesite", "coarse_dirt"], foot=["cobbled_deepslate", "gravel", "tuff"]),
    "scorch": dict(bands=["blackstone", "smooth_basalt", "cobbled_deepslate", "smooth_basalt", "blackstone",
                          "tuff", "smooth_basalt"],
                   cap=["smooth_basalt", "tuff", "blackstone"], foot=["blackstone", "gravel", "cobbled_deepslate"]),
    "grey": dict(bands=["andesite", "tuff", "andesite", "cobblestone", "andesite", "andesite", "tuff"],
                 cap=["andesite", "mossy_cobblestone", "moss_block"], foot=["cobblestone", "gravel", "andesite"]),
    "pale": dict(bands=["calcite", "andesite", "calcite", "diorite", "calcite", "andesite"],
                 cap=["calcite", "diorite", "andesite"], foot=["andesite", "gravel", "calcite"]),
    "statue": dict(bands=["andesite", "polished_andesite", "andesite", "andesite", "polished_andesite"],
                   cap=["polished_andesite", "andesite"], foot=["andesite", "cobblestone"]),
    "bone": dict(bands=["bone_block[axis=y]", "calcite", "bone_block[axis=y]", "bone_block[axis=y]", "calcite"],
                 cap=["bone_block[axis=y]", "calcite"], foot=["calcite", "bone_block[axis=y]"]),
}


def _n3(x, y, z, scale, seed):
    return float(value(x + y * 0.71, z - y * 0.53, scale, seed))


def cells(cx, cy, cz, parts, seed, rough=0.5, lean=(0.0, 0.0), carve=None):
    """The set of cells of a rock. parts: (dx, dy, dz, rx, ry, rz) ellipsoids about the anchor."""
    out = set()
    x1 = int(math.floor(min(cx + p[0] - p[3] for p in parts))) - 3
    x2 = int(math.ceil(max(cx + p[0] + p[3] for p in parts))) + 3
    y1 = int(math.floor(min(cy + p[1] - p[4] for p in parts))) - 1
    y2 = int(math.ceil(max(cy + p[1] + p[4] for p in parts))) + 1
    z1 = int(math.floor(min(cz + p[2] - p[5] for p in parts))) - 3
    z2 = int(math.ceil(max(cz + p[2] + p[5] for p in parts))) + 3
    lx, lz = lean
    x1, x2 = x1 - int(abs(lx) * (y2 - y1)) - 1, x2 + int(abs(lx) * (y2 - y1)) + 1
    z1, z2 = z1 - int(abs(lz) * (y2 - y1)) - 1, z2 + int(abs(lz) * (y2 - y1)) + 1
    for y in range(y1, y2 + 1):
        sx, sz = lx * (y - cy), lz * (y - cy)
        for x in range(x1, x2 + 1):
            for z in range(z1, z2 + 1):
                f = 9.0
                for (dx, dy, dz, rx, ry, rz) in parts:
                    q = ((x - sx - cx - dx) / rx) ** 2 + ((y - cy - dy) / ry) ** 2 + ((z - sz - cz - dz) / rz) ** 2
                    if q < f:
                        f = q
                if f > 1.6:
                    continue
                n = _n3(x, y, z, 3.6, seed) * 0.7 + _n3(x, y, z, 1.7, seed + 1) * 0.3
                if f < 1.0 + (n - 0.5) * rough:
                    if carve is not None and carve(x, y, z):
                        continue
                    out.add((x, y, z))
    return out


def lay(w, cs, tone="waste", seed=0, base=None, soft=None, warp=1.6):
    """Set a rock's cells in strata. base: the y the bands count from (default the lowest cell). soft: only these
    block names are replaced (None: everything)."""
    if not cs:
        return 0
    t = TONES[tone]
    bands, cap, foot = t["bands"], t["cap"], t["foot"]
    y0 = min(c[1] for c in cs) if base is None else base
    n = 0
    for (x, y, z) in cs:
        if soft is not None and w.name(x, y, z) not in soft:
            continue
        if not w.inside(x, y, z):
            continue
        top = (x, y + 1, z) not in cs
        low = (x, y - 1, z) not in cs
        yy = y - y0 + (value(x, z, 9.0, seed + 5) - 0.5) * 2 * warp
        k = int(math.floor(yy / 2.4))
        name = bands[k % len(bands)]
        r = hash01(x, y, z, seed + 7)
        if r < 0.16:
            name = bands[(k + 1) % len(bands)]
        if top and y - y0 >= 2 and r > 0.45:
            name = cap[int(hash01(x, 3, z, seed + 9) * len(cap)) % len(cap)] if r > 0.8 else cap[0]
        if y - y0 <= 0 and (low or r > 0.6):
            name = foot[int(r * 97) % len(foot)]
        w.set(x, y, z, name)
        n += 1
    return n


def rock(w, cx, cy, cz, parts, seed, tone="waste", rough=0.5, lean=(0.0, 0.0), carve=None, base=None, soft=None):
    cs = cells(cx, cy, cz, parts, seed, rough, lean, carve)
    lay(w, cs, tone, seed, base, soft)
    return cs


def spire(w, x, y, z, height, radius, seed, tone="scorch", lean=(0.0, 0.0), soft=None):
    """A standing stone or a burnt spire: a stack of shrinking ellipsoids, a little off line."""
    parts = []
    k = max(2, int(height / max(radius * 1.3, 1.5)))
    for i in range(k + 1):
        t = i / float(k)
        r = radius * (1 - 0.72 * t ** 1.3) + 0.4
        ox = (hash01(i, 1, seed, 77) - 0.5) * radius * 0.5
        oz = (hash01(i, 2, seed, 78) - 0.5) * radius * 0.5
        parts.append((ox, t * height * 0.86, oz, r, max(height / k * 0.95, 1.6), r))
    return rock(w, x, y, z, parts, seed, tone, rough=0.45, lean=lean, base=y - 1, soft=soft)


def monolith(w, x, y, z, height, along="x", wide=3, seed=0, tone="waste", soft=None, lying=None):
    """A hewn standing stone: a slab `wide` cells along one axis and two thick, tapering, its top broken on a
    slant. (x, y, z) is the middle of its foot, y the first cell above the ground. lying=(dx, dz): it lies on the
    ground instead, pointing that way, half sunk."""
    cs = set()
    r = lambda k: hash01(k, seed, 7, 311)
    if lying is not None:
        dx, dz = lying
        n = int(height)
        for i in range(n):
            for s in (-1, 0):
                for dy in (-1, 0, 1 if (i < n * 0.6 and s == 0) else 0):
                    if hash01(i, s + 3, dy + seed, 313) < 0.08 and dy >= 0:
                        continue
                    px = x + dx * i + (s if dz else 0)
                    pz = z + dz * i + (s if dx else 0)
                    cs.add((px, y + dy, pz))
        lay(w, cs, tone, seed, base=y - 1, soft=soft)
        return cs
    slant = 0.5 + r(1) * 0.9
    sign = 1 if r(2) < 0.5 else -1
    for a in range(wide):
        for b in range(2):
            ca = a - (wide - 1) / 2.0
            h = height - slant * (ca * sign + (wide - 1) / 2.0) - (0.8 if b == 1 else 0.0) - r(10 + a * 2 + b) * 0.8
            edge = abs(ca) > (wide - 1) / 2.0 - 0.1
            if edge and wide >= 3:
                h = min(h, height * (0.62 + 0.2 * r(20 + a)))
            for dy in range(-2, max(1, int(round(h)))):
                if along == "x":
                    cs.add((x + a - (wide - 1) // 2, y + dy, z + b))
                else:
                    cs.add((x + b, y + dy, z + a - (wide - 1) // 2))
    lay(w, cs, tone, seed, base=y - 1, soft=soft)
    return cs
