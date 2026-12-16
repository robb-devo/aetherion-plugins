"""The masterplan as a picture: the ground's fields from land.py drawn from above (north is up).

  python planview.py <out.png> [scale]
"""
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont

import land
import plan as P
from plan import X0, Z0, SX, SZ


def font(size, bold=False):
    import os
    for path in ("/usr/share/fonts/truetype/dejavu/DejaVuSans%s.ttf" % ("-Bold" if bold else ""),
                 "C:/Windows/Fonts/segoeui%s.ttf" % ("b" if bold else "")):
        if os.path.isfile(path):
            return ImageFont.truetype(path, size)
    return ImageFont.load_default()


def draw(g, path, scale=2, labels=True):
    H = g.Hf
    land_ = g.land
    img = np.zeros((SZ, SX, 3), np.float32)
    # ground colour by height
    t = np.clip((H - 62) / 140.0, 0, 1)[..., None]
    low, mid, high, snow = np.array([120, 168, 84.0]), np.array([118, 140, 86.0]), np.array([138, 134, 128.0]), np.array([238, 240, 244.0])
    col = np.where(t < 0.25, low + (mid - low) * (t / 0.25), np.where(t < 0.7, mid + (high - mid) * ((t - 0.25) / 0.45), high + (snow - high) * ((t - 0.7) / 0.3)))
    img[:] = col
    if getattr(g, "border", None) is not None:
        img[g.border] = img[g.border] * 0.55 + np.array([140, 110, 84.0]) * 0.45
    gz, gx = np.gradient(H)
    shade = np.clip(1.0 + (gx * 0.5 + gz * 0.5) * 0.22, 0.55, 1.45)
    img *= shade[..., None]
    wet = g.water > -900
    img[wet] = np.array([70, 130, 200.0])
    use = g.use
    img[use == land.ROAD] = (214, 200, 170)
    img[use == land.STREET] = (200, 186, 160)
    img[use == land.PATH] = (176, 150, 110)
    img[use == land.RUINROAD] = (150, 140, 132)
    img[use == land.BRIDGE] = (120, 84, 60)
    img[use == land.SITE] = (170, 90, 70)
    img[~land_] = (24, 28, 44)
    im = Image.fromarray(np.clip(img, 0, 255).astype(np.uint8)).resize((SX * scale, SZ * scale), Image.NEAREST)
    dr = ImageDraw.Draw(im)

    def pt(x, z):
        return ((x - X0 + 0.5) * scale, (z - Z0 + 0.5) * scale)

    wl = [pt(x, z) for x, z in P.catmull(P.WALL, 2.0)]
    dr.line(wl, fill=(60, 50, 50), width=max(2, scale * 2))
    if labels:
        f = font(11 * scale // 2 + 6, True)
        for (name, x, z, r) in P.DISTRICTS:
            px, pz = pt(x, z)
            wdt = dr.textlength(name, font=f)
            dr.text((px - wdt / 2, pz - 8), name, font=f, fill=(255, 255, 255), stroke_width=3, stroke_fill=(20, 20, 20))
        for name, (x, z) in P.PADS.items():
            px, pz = pt(x, z)
            dr.ellipse([px - 6, pz - 6, px + 6, pz + 6], fill=(120, 230, 90), outline=(0, 0, 0))
            tx, ty, tz = P.PAD_TARGETS[name]
            ex, ez = pt(tx, tz)
            dr.line([px, pz, ex, ez], fill=(120, 230, 90), width=2)
        for gx_ in range(-400, 600, 100):
            dr.line([pt(gx_, Z0), pt(gx_, Z0 + SZ)], fill=(255, 255, 255, 40), width=1)
            dr.text((pt(gx_, Z0)[0] + 3, 3), str(gx_), font=font(12), fill=(255, 255, 0))
        for gz_ in range(-500, 400, 100):
            dr.line([pt(X0, gz_), pt(X0 + SX, gz_)], fill=(255, 255, 255, 40), width=1)
            dr.text((3, pt(X0, gz_)[1] + 3), str(gz_), font=font(12), fill=(255, 255, 0))
    im.save(path)
    return im


if __name__ == "__main__":
    g = land.shape()
    land.lay_roads(g)
    draw(g, sys.argv[1], int(sys.argv[2]) if len(sys.argv) > 2 else 2)
    Hh = g.Hf[g.land]
    print("land cells", int(g.land.sum()), "height", Hh.min(), Hh.max())
    zs, xs = np.nonzero(g.land)
    print("extent x", xs.min() + X0, xs.max() + X0, "z", zs.min() + Z0, zs.max() + Z0)
