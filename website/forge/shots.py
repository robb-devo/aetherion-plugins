"""Screenshots (PNG or JPEG, 16:9) to the widths the site serves.

  python3 forge/shots.py <out dir> <shot.png> [<shot.png> ...]      # name-480/-960/-1600.webp
  HERO=1 python3 forge/shots.py <out dir> <shot.png>                 # also -1920.webp

The file name without extension becomes the shot's name in src/shots.js.
"""
import os
import sys

from PIL import Image

WIDTHS = [480, 960, 1600]


def main():
    out, files = sys.argv[1], sys.argv[2:]
    widths = WIDTHS + ([1920] if os.environ.get("HERO") else [])
    os.makedirs(out, exist_ok=True)
    for path in files:
        name = os.path.splitext(os.path.basename(path))[0]
        im = Image.open(path).convert("RGB")
        w, h = im.size
        target = round(w * 9 / 16)
        if abs(h - target) > 1:  # crop to 16:9 around the middle
            if h > target:
                top = (h - target) // 2
                im = im.crop((0, top, w, top + target))
            else:
                nw = round(h * 16 / 9)
                left = (w - nw) // 2
                im = im.crop((left, 0, left + nw, h))
        for width in widths:
            r = im.resize((width, round(width * 9 / 16)), Image.LANCZOS)
            dest = os.path.join(out, "%s-%d.webp" % (name, width))
            r.save(dest, quality=82 if width >= 1600 else 80, method=6)
        print(name, ", ".join("%d" % x for x in widths))


if __name__ == "__main__":
    main()
