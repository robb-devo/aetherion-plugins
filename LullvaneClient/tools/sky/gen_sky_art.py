#!/usr/bin/env python3
"""Paints the Lullvane sky bodies (the ringed giant, the ember moon and the pale moon) as textures for LvSky.

    python3 gen_sky_art.py [out dir]   (default: ../../src/main/resources/assets/lullvane/textures/sky)

The bodies are the ones our own Lullvane shader drew (LullvaneShader/pack/shaders/lib/sky.glsl, planetDisc, branch
claude/lullvane-shader): banded surface with value noise, soft light from one side, a bright rim, a thin atmosphere halo
and, for the giant, a ribbed ring in front of and behind the body. Here they are baked once into RGBA images (straight
alpha), so any shader pack that keeps textured sky (Complementary does: gbuffers_skytextured squares the colour, i.e.
reads it as sRGB) or no shader at all shows them. Colours are written gamma 2 encoded for that reason.
"""
import json
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.normpath(os.path.join(HERE, '..', '..', 'src', 'main', 'resources', 'assets', 'lullvane', 'textures', 'sky'))

# light comes from the upper right, a little in front: a lit face with a soft terminator on the lower left
LIGHT = np.array([0.45, 0.35, 0.82])
LIGHT = LIGHT / np.linalg.norm(LIGHT)
LEVEL = 1.30  # the old shader used 1.6 by day and 1.15 by night


def fract(x):
    return x - np.floor(x)


def hash12(px, py):
    a = fract(px * 0.1031)
    b = fract(py * 0.1031)
    c = fract(px * 0.1031)
    d = a * (b + 33.33) + b * (c + 33.33) + c * (a + 33.33)
    a, b, c = a + d, b + d, c + d
    return fract((a + b) * c)


def vnoise2(x, y):
    ix, iy = np.floor(x), np.floor(y)
    fx, fy = x - ix, y - iy
    ux, uy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    a = hash12(ix, iy)
    b = hash12(ix + 1, iy)
    c = hash12(ix, iy + 1)
    d = hash12(ix + 1, iy + 1)
    return (a + (b - a) * ux) + ((c + (d - c) * ux) - (a + (b - a) * ux)) * uy


def smoothstep(e0, e1, x):
    t = np.clip((x - e0) / (e1 - e0), 0, 1)
    return t * t * (3 - 2 * t)


def body(size, extent, col_a, col_b, bands, ring_tilt, ring, seed):
    col_a, col_b = np.array(col_a), np.array(col_b)
    j, i = np.mgrid[0:size, 0:size]
    x = ((i + 0.5) / size * 2 - 1) * extent
    y = -((j + 0.5) / size * 2 - 1) * extent
    r = np.sqrt(x * x + y * y)

    # ring, tilted, flattened to 0.26; ribbed; in front where it passes below the body's centre line
    c, s = np.cos(ring_tilt), np.sin(ring_tilt)
    rx, ry = c * x + s * y, -s * x + c * y
    rr = np.sqrt(rx * rx + (ry / 0.26) ** 2)
    ring_mask = ring * smoothstep(1.35, 1.42, rr) * (1 - smoothstep(2.10, 2.25, rr)) * (0.55 + 0.45 * np.sin(rr * 38.0))
    ring_front = ry < 0
    ring_col = (col_a + (1 - col_a) * 0.5) * 0.9

    # surface
    z = np.sqrt(np.clip(1 - r * r, 0, 1))
    lat = y + 0.15 * x
    band = 0.5 + 0.5 * np.sin(lat * bands + vnoise2(x * 3 + 7 + seed, y * 3 + 7) * 2.5)
    surf = col_a[None, None, :] * (1 - band[..., None]) + col_b[None, None, :] * band[..., None]
    surf *= (0.82 + 0.30 * vnoise2(x * 7 + col_a[0] * 13 + seed, y * 7 + col_a[1] * 13) + 0.10 * vnoise2(x * 19 - 3, y * 19 - 3 + seed))[..., None]
    lit = np.clip((x * LIGHT[0] + y * LIGHT[1] + z * LIGHT[2]) * 0.9 + 0.25, 0, 1)
    rim = r ** 6
    rim_col = col_b + (1 - col_b) * 0.4
    col = surf * (0.10 + 1.1 * lit)[..., None] + rim_col[None, None, :] * (rim * 0.6)[..., None]
    front = (ring_front & (ring_mask > 0))[..., None]
    col = np.where(front, col + (ring_col[None, None, :] - col) * (ring_mask * 0.8)[..., None], col)
    inside = r < 1.0
    body_a = 1 - smoothstep(0.97, 1.0, r)

    # outside: the ring behind, plus the halo (premultiplied, then straight)
    halo = np.exp(-np.maximum(r - 1, 0) * 6) * (r >= 1) * 0.25
    pre = ring_col[None, None, :] * (ring_mask * 0.8)[..., None] + col_b[None, None, :] * halo[..., None]
    out_a = np.maximum(ring_mask * 0.8, halo * 0.6)
    out_col = pre / np.maximum(out_a, 1e-4)[..., None]

    rgb = np.where(inside[..., None], col, out_col)
    a = np.where(inside, np.maximum(body_a, out_a), out_a)
    rgb = np.clip(rgb * LEVEL, 0, 1) ** 0.5  # Complementary squares textured sky back
    img = np.dstack([rgb, a[..., None]])
    return Image.fromarray(np.clip(np.round(img * 255), 0, 255).astype(np.uint8), 'RGBA')


BODIES = [
    # name, size px, extent (quad half-size / body radius), colour A, colour B, bands, ring tilt, ring
    ('giant', 512, 2.30, (0.30, 0.55, 0.85), (0.75, 0.40, 0.95), 14.0, 0.35, 1.0),
    ('ember', 256, 1.40, (0.80, 0.36, 0.22), (1.00, 0.72, 0.50), 9.0, 0.0, 0.0),
    ('pale', 128, 1.40, (0.70, 0.92, 1.00), (0.95, 0.98, 1.00), 6.0, 0.0, 0.0),
]


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else OUT
    os.makedirs(out, exist_ok=True)
    for k, (name, size, extent, a, b, bands, tilt, ring) in enumerate(BODIES):
        img = body(size, extent, a, b, bands, tilt, ring, seed=k * 17.0)
        path = os.path.join(out, name + '.png')
        img.save(path, optimize=True)
        print(path, img.size)


if __name__ == '__main__':
    main()
