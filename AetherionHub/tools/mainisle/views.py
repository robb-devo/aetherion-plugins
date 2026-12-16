"""Preview pictures of the main island's dump, through the Morningbell ray caster.

  python views.py <out dir> top [cx cz span W]          the plan from straight above (north is up)
  python views.py <out dir> iso [yaw pitch span]        the island as a model, without perspective
  python views.py <out dir> at x y z yaw pitch [fov W H]     one free shot -> shots/at.png
  python views.py <out dir> look x y z tx ty tz [fov]   a shot from one point at another
  python views.py <out dir> set <name ...>              the named shots in SHOTS (all when none is named)
  add --light to compute the game's sky and block light first (slower, needed for interiors and night)

Needs MC_CLIENT_JAR (a 1.21.1 client jar) and the compiled caster (the toolkit's cast).
Angles as in the game: yaw 0 looks south, 90 west, 180 north, -90 east; pitch down is positive.
"""
import json
import math
import os
import subprocess
import sys

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
TOOLKIT = os.environ.get("ISLE_TOOLKIT") or os.path.normpath(
    os.path.join(HERE, "..", "..", "..", "AetherionTutorial", "tools", "isle"))
MINING = os.path.normpath(os.path.join(HERE, "..", "..", "..", "AetherionMining", "tools", "isle"))
sys.path.insert(0, TOOLKIT)

import render  # noqa: E402

if os.environ.get("ISLE_CAST"):
    render.CAST = os.environ["ISLE_CAST"]


def light(dump):
    path = os.path.join(dump, "light.u8")
    if not os.path.isfile(path) or os.path.getmtime(path) < os.path.getmtime(os.path.join(dump, "blocks.u16")):
        import importlib.util
        spec = importlib.util.spec_from_file_location("isle_light", os.path.join(MINING, "light.py"))
        mod = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(mod)
        mod.compute(dump)


def shot(dump, out_png, x, y, z, yaw, pitch, fov=80.0, W=1280, H=720, ss=2, mode=0, sun=None, day=1.0):
    from PIL import Image
    meta, tpath, apath = render.tables(dump)
    raw = out_png + ".rgb"
    sun = sun or (render.SUN_YAW, render.SUN_PITCH)
    args = [render.CAST, os.path.join(dump, "blocks.u16"), str(meta["sx"]), str(meta["sy"]), str(meta["sz"]), tpath,
            apath, raw, str(W), str(H), str(mode), "%.3f" % (x - meta["x0"]), "%.3f" % (y - meta["y0"]),
            "%.3f" % (z - meta["z0"]), str(yaw), str(pitch), str(fov), str(sun[0]), str(sun[1]), str(ss)]
    lpath = os.path.join(dump, "light.u8")
    if os.path.isfile(lpath) and os.path.getmtime(lpath) >= os.path.getmtime(os.path.join(dump, "blocks.u16")):
        args += [lpath, str(day)]
    subprocess.run(args, check=True)
    img = np.fromfile(raw, dtype=np.uint8).reshape(H, W, 3)
    os.remove(raw)
    Image.fromarray(img, "RGB").save(out_png)
    return out_png


def aim(x, y, z, tx, ty, tz):
    dx, dy, dz = tx - x, ty - y, tz - z
    return math.degrees(math.atan2(-dx, dz)), -math.degrees(math.atan2(dy, math.hypot(dx, dz)))


def look(dump, out_png, cam, target, fov=80.0, W=1280, H=720):
    yaw, pitch = aim(*cam, *target)
    return shot(dump, out_png, cam[0], cam[1], cam[2], yaw, pitch, fov, W, H)


def top(dump, out_png, cx=None, cz=None, span=None, W=1600):
    meta = json.load(open(os.path.join(dump, "meta.json"), encoding="utf-8"))
    if cx is None:
        cx, cz = meta["x0"] + meta["sx"] / 2.0, meta["z0"] + meta["sz"] / 2.0
    if span is None:
        span = float(max(meta["sx"], meta["sz"]))
    Hh = int(W * min(1.0, meta["sz"] / span + 0.02)) if span >= meta["sx"] else W
    shot(dump, out_png, cx, meta["y0"] + meta["sy"] - 1, cz, 180, 89.99, span, W, W, mode=1)
    return out_png


def iso(dump, out_png, yaw=-150.0, pitch=32.0, span=None, centre=None, W=2000, H=1250):
    meta = json.load(open(os.path.join(dump, "meta.json"), encoding="utf-8"))
    if centre is None:
        centre = (meta["x0"] + meta["sx"] / 2.0, 70.0, meta["z0"] + meta["sz"] / 2.0)
    if span is None:
        span = float(max(meta["sx"], meta["sz"])) * 1.12
    return shot(dump, out_png, centre[0], centre[1], centre[2], yaw, pitch, span, W, H, mode=1)


# name -> (camera, target, fov): the views a visitor has, and a few a builder needs
SHOTS = {
    "arrival": ((40, 74, -470), (20, 84, -200), 80),              # from the ship in the bay's mouth: town and mountain
    "quay": ((40, 67, -306), (12, 84, -150), 85),                 # stepping off the ship
    "court": ((10, 79.7, -138), (-10, 86, -160), 85),             # the spawn's first look: Ledger, hall, Skyreach
    "court_wide": ((60, 110, -90), (0, 78, -160), 80),
    "town_air": ((120, 150, -330), (10, 76, -170), 75),
    "south_gate": ((20, 82, -40), (10, 80, -120), 80),
    "mountain": ((-60, 100, -60), (-262, 190, -104), 75),
    "tarn": ((-190, 116, -240), (-214, 108, -206), 85),
    "bellwater": ((-80, 74, -330), (-180, 100, -240), 80),
    "clucksworth": ((-150, 96, 60), (-210, 72, 130), 80),
    "mine": ((0, 90, 60), (60, 90, 130), 80),
    "colosseum": ((34, 112, 150), (90, 90, 196), 80),
    "wall": ((100, 90, -20), (160, 72, 30), 80),
    "borderlands": ((160, 90, 20), (296, 60, 176), 80),
    "reach": ((330, 80, 230), (560, 52, 322), 75),
    "eastwood": ((150, 95, -150), (240, 74, -200), 80),
    "mere": ((200, 86, -150), (236, 72, -100), 80),
    "bloomfield": ((150, 90, -290), (200, 72, -350), 80),
    "gullrest": ((-40, 74, -340), (-100, 67, -374), 80),
    "whisperwood": ((-170, 100, -420), (-250, 80, -350), 80),
    "brim": ((40, 70, -560), (40, 50, -490), 85),                 # the bay's fall from outside (clipped to the box)
    "under": ((-60, -40, -560), (-200, 30, -100), 80),            # the island's underside
}


def named(dump, shots_dir, names):
    meta = json.load(open(os.path.join(dump, "meta.json"), encoding="utf-8"))
    out = []
    for n in names:
        cam, target, fov = SHOTS[n]
        cam = (min(max(cam[0], meta["x0"] + 1), meta["x0"] + meta["sx"] - 2), cam[1],
               min(max(cam[2], meta["z0"] + 1), meta["z0"] + meta["sz"] - 2))
        out.append(look(dump, os.path.join(shots_dir, n + ".png"), cam, target, fov))
    return out


def plan(dump, out_png, W=2000, title="Lullvane · the new main island (north is up, grid 100 blocks)"):
    """The island from straight above with its places, roads' ends and pad flights named."""
    from PIL import Image, ImageDraw, ImageFont
    sys.path.insert(0, HERE)
    import plan as P
    meta = json.load(open(os.path.join(dump, "meta.json"), encoding="utf-8"))
    cx, cz = meta["x0"] + meta["sx"] / 2.0, meta["z0"] + meta["sz"] / 2.0
    span = float(max(meta["sx"], meta["sz"])) + 60
    shot(dump, out_png, cx, meta["y0"] + meta["sy"] - 1, cz, 180, 89.99, span, W, W, mode=1)
    im = Image.open(out_png).convert("RGB")
    dr = ImageDraw.Draw(im, "RGBA")
    k = W / span
    px = lambda x, z: ((x - cx) * k + W / 2, (z - cz) * k + W / 2)

    def font(size):
        try:
            return ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", size)
        except OSError:
            return ImageFont.load_default()
    for v in range(-400, 600, 100):
        dr.line([px(v, meta["z0"]), px(v, meta["z0"] + meta["sz"])], fill=(255, 255, 255, 46), width=1)
        dr.line([px(meta["x0"], v), px(meta["x0"] + meta["sx"], v)], fill=(255, 255, 255, 46), width=1)
        dr.text((px(v, meta["z0"])[0] + 3, px(0, meta["z0"])[1] + 2), str(v), font=font(13), fill=(90, 70, 50, 255))
        dr.text((px(meta["x0"], 0)[0] + 2, px(0, v)[1] + 2), str(v), font=font(13), fill=(90, 70, 50, 255))
    for name, (tx, ty, tz) in P.PAD_TARGETS.items():
        a = px(*P.PADS[name])
        b = px(tx, tz)
        dr.line([a, b], fill=(120, 255, 120, 220), width=3)
        dr.ellipse([a[0] - 7, a[1] - 7, a[0] + 7, a[1] + 7], fill=(120, 255, 120, 255), outline=(0, 0, 0, 255))
    f = font(19)
    for (name, x, z, r) in P.DISTRICTS:
        p = px(x, z)
        wdt = dr.textlength(name, font=f)
        dr.rectangle([p[0] - wdt / 2 - 5, p[1] - 13, p[0] + wdt / 2 + 5, p[1] + 13], fill=(255, 250, 238, 215),
                     outline=(60, 50, 40, 255))
        dr.text((p[0] - wdt / 2, p[1] - 11), name, font=f, fill=(40, 30, 24, 255))
    dr.text((18, 14), title, font=font(26), fill=(40, 30, 24, 255))
    im = im.crop((0, int(px(0, meta["z0"])[1]) - 10, W, int(px(0, meta["z0"] + meta["sz"])[1]) + 10))
    im.save(out_png)
    return out_png


def sheet(paths, out_png, cols=3, w=640):
    """Several pictures on one sheet, each with its file name."""
    from PIL import Image, ImageDraw, ImageFont
    ims = [Image.open(p).convert("RGB") for p in paths]
    h = int(w * ims[0].height / ims[0].width)
    rows = (len(ims) + cols - 1) // cols
    img = Image.new("RGB", (cols * w, rows * h), (16, 16, 16))
    dr = ImageDraw.Draw(img)
    try:
        f = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 16)
    except OSError:
        f = ImageFont.load_default()
    for i, (p, im) in enumerate(zip(paths, ims)):
        img.paste(im.resize((w, h)), ((i % cols) * w, (i // cols) * h))
        dr.text(((i % cols) * w + 8, (i // cols) * h + 6), os.path.splitext(os.path.basename(p))[0], font=f,
                fill=(255, 255, 255), stroke_width=3, stroke_fill=(0, 0, 0))
    img.save(out_png)
    return out_png


if __name__ == "__main__":
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    out, kind = args[0], args[1]
    dump = os.path.join(out, "dump")
    shots_dir = os.path.join(out, "shots")
    os.makedirs(shots_dir, exist_ok=True)
    if "--light" in sys.argv:
        light(dump)
    a = args[2:]
    if kind == "top":
        v = [float(x) for x in a]
        print(top(dump, os.path.join(shots_dir, "top.png"), *(v[:3] if len(v) >= 3 else ()), *( [int(v[3])] if len(v) > 3 else [])))
    elif kind == "iso":
        v = [float(x) for x in a]
        print(iso(dump, os.path.join(shots_dir, "iso.png"), *v[:3]))
    elif kind == "at":
        v = [float(x) for x in a]
        print(shot(dump, os.path.join(shots_dir, "at.png"), *v[:5], *(v[5:6] or [80.0]), *(int(x) for x in v[6:8])))
    elif kind == "look":
        v = [float(x) for x in a]
        print(look(dump, os.path.join(shots_dir, "look.png"), v[:3], v[3:6], *(v[6:7] or [80.0])))
    elif kind == "plan":
        print(plan(dump, os.path.join(shots_dir, "plan.png")))
    elif kind == "set":
        names = a or list(SHOTS)
        paths = named(dump, shots_dir, names)
        print(sheet(paths, os.path.join(shots_dir, "sheet.png")))
