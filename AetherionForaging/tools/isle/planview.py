"""The masterplan as a picture: the ground's fields from land.py drawn from above (north is up).

  python planview.py <out.png> [scale] [--forests]

Ground coloured by height with hill shading and contour lines every 10 blocks, water blue, roads and paths, the
forests' borders and names, the gates, the NPC stages, the updrafts and the pad's flight.
"""
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont

import land
import plan as P
from plan import X0, Z0, SX, SZ

FOREST_TINT = {1: (226, 236, 246), 2: (240, 170, 200), 3: (214, 120, 70), 4: (110, 170, 70), 5: (60, 70, 50),
               6: (90, 120, 80), 7: (40, 140, 60)}


def font(size, bold=True):
    for path in ("/usr/share/fonts/truetype/dejavu/DejaVuSans%s.ttf" % ("-Bold" if bold else ""),):
        if os.path.isfile(path):
            return ImageFont.truetype(path, size)
    return ImageFont.load_default()


def draw(g, path, scale=2, forests=False, crop=True):
    H = g.H if getattr(g, "H", None) is not None else g.Hf
    H = H.astype(np.float64)
    land_ = g.land
    t = np.clip((H - 85) / 100.0, 0, 1)[..., None]
    low, mid, high = np.array([118, 158, 84.0]), np.array([150, 150, 96.0]), np.array([196, 184, 160.0])
    col = np.where(t < 0.5, low + (mid - low) * (t / 0.5), mid + (high - mid) * ((t - 0.5) / 0.5))
    img = np.zeros((SZ, SX, 3), np.float32)
    img[:] = col
    if forests:
        for code, tint in FOREST_TINT.items():
            m = g.forest == code
            img[m] = img[m] * 0.45 + np.array(tint, np.float32) * 0.55
    gz, gx = np.gradient(H)
    shade = np.clip(1.0 + (gx * 0.45 - gz * 0.45) * 0.22, 0.45, 1.5)
    img *= shade[..., None]
    steep = np.hypot(gx, gz) > 1.6
    img[steep & land_] = img[steep & land_] * 0.55 + np.array([120, 116, 110.0]) * 0.45
    contour = (np.floor(H / 10) != np.floor(np.roll(H, 1, axis=0) / 10)) | (np.floor(H / 10) != np.floor(np.roll(H, 1, axis=1) / 10))
    img[contour & land_ & ~steep] *= 0.78
    wet = g.water > -900
    img[wet] = np.array([66, 128, 200.0])
    use = g.use
    img[use == land.ROAD] = (226, 210, 176)
    img[use == land.STREET] = (214, 196, 160)
    img[use == land.PATH] = (184, 156, 112)
    img[use == land.BRIDGE] = (128, 90, 62)
    img[use == land.SITE] = (176, 96, 74)
    img[~land_] = (22, 26, 40)
    im = Image.fromarray(np.clip(img, 0, 255).astype(np.uint8)).resize((SX * scale, SZ * scale), Image.NEAREST)
    dr = ImageDraw.Draw(im, "RGBA")

    def pt(x, z):
        return ((x - X0 + 0.5) * scale, (z - Z0 + 0.5) * scale)

    for gx_ in range(500, 1100, 50):
        dr.line([pt(gx_, Z0), pt(gx_, Z0 + SZ)], fill=(255, 255, 255, 30 if gx_ % 100 else 60), width=1)
        if gx_ % 100 == 0:
            dr.text((pt(gx_, Z0)[0] + 3, 3), str(gx_), font=font(12), fill=(255, 255, 0))
    for gz_ in range(-500, 50, 50):
        dr.line([pt(X0, gz_), pt(X0 + SX, gz_)], fill=(255, 255, 255, 30 if gz_ % 100 else 60), width=1)
        if gz_ % 100 == 0:
            dr.text((3, pt(X0, gz_)[1] + 3), str(gz_), font=font(12), fill=(255, 255, 0))
    # the pad's flight from Forager's Leap
    lx, ly, lz = P.LANDING
    dr.line([pt(X0, lz), pt(lx, lz)], fill=(120, 255, 120, 200), width=2)
    dr.ellipse([pt(lx, lz)[0] - 5, pt(lx, lz)[1] - 5, pt(lx, lz)[0] + 5, pt(lx, lz)[1] + 5], fill=(120, 255, 120),
               outline=(0, 0, 0))
    (a, _, c), (b, _, e) = P.RETURN_PAD
    dr.rectangle([pt(a, c), pt(b + 1, e + 1)], fill=(80, 220, 90), outline=(0, 0, 0))
    f = font(10 + 2 * scale, True)
    for nid, c in P.CAST.items():
        x, z = c["at"]
        p = pt(x, z)
        dr.ellipse([p[0] - 5, p[1] - 5, p[0] + 5, p[1] + 5], fill=(255, 230, 60), outline=(0, 0, 0))
        dr.text((p[0] + 7, p[1] - 7), c["name"].split(" (")[0], font=font(9 + scale), fill=(255, 250, 220),
                stroke_width=2, stroke_fill=(20, 20, 20))
    for u in P.UPDRAFTS:
        p, q = pt(*u["base"]), pt(*u["top"])
        dr.line([p, q], fill=(140, 220, 255, 230), width=3)
        dr.ellipse([p[0] - 4, p[1] - 4, p[0] + 4, p[1] + 4], fill=(140, 220, 255), outline=(0, 0, 0))
    p, q = pt(*P.LIFT["base"]), pt(*P.LIFT["top"])
    dr.line([p, q], fill=(255, 140, 60, 255), width=4)
    for gate in P.GATES:                                             # the gates and the bridges
        p = pt(*gate["at"])
        dr.rectangle([p[0] - 6, p[1] - 6, p[0] + 6, p[1] + 6], outline=(255, 60, 60), width=3)
        dr.text((p[0] + 8, p[1] + 2), gate["name"], font=font(9 + scale), fill=(255, 200, 200),
                stroke_width=2, stroke_fill=(20, 20, 20))
    for br in P.BRIDGES:
        p = pt(*br["at"])
        dr.ellipse([p[0] - 4, p[1] - 4, p[0] + 4, p[1] + 4], outline=(255, 160, 40), width=2)
    for (name, x, z, r) in P.DISTRICTS:
        px, pz = pt(x, z)
        wdt = dr.textlength(name, font=f)
        dr.text((px - wdt / 2, pz - 8), name, font=f, fill=(255, 255, 255), stroke_width=3, stroke_fill=(20, 20, 20))
    if crop:
        zs, xs = np.nonzero(land_)
        x1, x2 = max(xs.min() - 12, 0), min(xs.max() + 12, SX - 1)
        z1, z2 = max(zs.min() - 12, 0), min(zs.max() + 12, SZ - 1)
        im = im.crop((x1 * scale, z1 * scale, (x2 + 1) * scale, (z2 + 1) * scale))
    im.save(path)
    return im


if __name__ == "__main__":
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    g = land.shape()
    land.lay_roads(g)
    land.finish(g)
    draw(g, args[0], int(args[1]) if len(args) > 1 else 2, forests="--forests" in sys.argv)
    Hh = g.H[g.land]
    print("land cells", int(g.land.sum()), "height", Hh.min(), Hh.max())
    zs, xs = np.nonzero(g.land)
    print("extent x", xs.min() + X0, xs.max() + X0, "z", zs.min() + Z0, zs.max() + Z0)
    for code in range(1, 8):
        m = g.forest == code
        if m.any():
            print("forest", code, "cells", int(m.sum()), "height %d..%d" % (g.H[m].min(), g.H[m].max()))
