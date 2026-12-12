"""Preview pictures of the Farming Isle's dump, through the Morningbell ray caster, in the game's light.

  python views.py <out dir> [name ...]      writes <out dir>/shots/<name>.png   (oben, anflug, iso, rundgang)
  python views.py <out dir> at x y z yaw pitch [fov]      one free shot to <out dir>/shots/at.png

Needs MC_CLIENT_JAR (a 1.21.1 client jar) and the compiled caster (ISLE_CAST, default: the toolkit's cast / cast.exe).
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
if not os.environ.get("MC_CLIENT_JAR"):
    _jar = os.path.normpath(os.path.join(HERE, "..", "..", "..", "..", "client-1.21.1.jar"))
    for _p in (_jar, os.path.normpath(os.path.join(HERE, "..", "..", "..", "..", "..", "client-1.21.1.jar"))):
        if os.path.isfile(_p):
            render.JAR = _p

MID = (-304.0, 612.0)


def light(dump):
    """Sky and block light next to the dump (the Mining Isle's light.py), once per dump."""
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
    if os.path.isfile(lpath):
        args += [lpath, str(day)]
    subprocess.run(args, check=True)
    img = np.fromfile(raw, dtype=np.uint8).reshape(H, W, 3)
    os.remove(raw)
    Image.fromarray(img, "RGB").save(out_png)


def font(size, bold=False):
    from PIL import ImageFont
    for path in ("/usr/share/fonts/truetype/dejavu/DejaVuSans%s.ttf" % ("-Bold" if bold else ""),
                 "C:/Windows/Fonts/segoeui%s.ttf" % ("b" if bold else "")):
        if os.path.isfile(path):
            return ImageFont.truetype(path, size)
    return ImageFont.load_default()


LABELS = {
    "landing": "The Landing (pad from Clucksworth)", "harvest_hall": "Harvest Hall · Elsie",
    "market_barn": "Market Barn · Hattie", "oven_house": "Oven House · Bram", "hive_lodge": "Hive Lodge · Old Wren",
    "old_granary": "Old Granary · Gus · wart cellar", "mill": "The Mill", "spring": "The Spring",
    "tinker_shed": "Tobias", "glasshouse_site": "kept: glasshouse", "landing_pool": "Landing Pool · Pip",
    "edge_fall": "edge fall", "well": "Well · Marta", "hay_barn": "hay barn", "bee_meadow": "bee meadow",
    "t1_gate": "Gate 1 · Goldacre · Farming 5", "t2_gate": "Gate 2 · Rootsteps · Farming 12",
    "t3_gate": "Gate 3 · Canewater · Farming 20", "t4_gate": "Gate 4 · Springhead · Farming 30",
}


def plan(out, name="oben"):
    """The whole isle from above with its places named (north is up)."""
    from PIL import Image, ImageDraw
    dump = os.path.join(out, "dump")
    path = os.path.join(out, "shots", name + ".png")
    W, span = 1500, 340.0
    render.top(dump, path, MID[0], MID[1], span, W, labels=False)
    marks = json.load(open(os.path.join(dump, "meta.json"), encoding="utf-8"))["marks"]
    im = Image.open(path).convert("RGB")
    dr = ImageDraw.Draw(im)
    scale = W / span
    f = font(16, True)
    for key, text in LABELS.items():
        if key not in marks:
            continue
        m = marks[key]
        x, y = (m["x"] + 0.5 - MID[0]) * scale + W / 2, (m["z"] + 0.5 - MID[1]) * scale + W / 2
        wdt = dr.textlength(text, font=f)
        gate = key.endswith("_gate")
        tx = x + 12 if gate else min(max(8, x - wdt / 2), W - wdt - 8)
        ty = y - 11 if gate else y - 34
        dr.ellipse([x - 5, y - 5, x + 5, y + 5], fill=(255, 214, 64), outline=(0, 0, 0))
        dr.rectangle([tx - 5, ty - 2, tx + wdt + 5, ty + 21], fill=(255, 250, 240), outline=(60, 50, 40))
        dr.text((tx, ty), text, font=f, fill=(40, 30, 24))
    dr.text((16, 12), "Farming Isle · Brightwater Steps, from above (north is up)", font=font(24, True),
            fill=(40, 30, 24))
    im.save(path)
    return path


def approach(out, name="anflug"):
    """What you see flying in from the pad: the whole valley rising in front of you."""
    dump = os.path.join(out, "dump")
    path = os.path.join(out, "shots", name + ".png")
    shot(dump, path, -303.5, 128.0, 440.0, 0.0, 5.0, 80.0, 1600, 900)
    return path


def iso(out, name="iso"):
    """The isle as a model, from the landing's side (north-east), without perspective."""
    dump = os.path.join(out, "dump")
    path = os.path.join(out, "shots", name + ".png")
    shot(dump, path, MID[0], 120.0, MID[1], 28.0, 33.0, 400.0, 1700, 1150, mode=1)
    return path


def _aim(x, y, z, tx, ty, tz):
    dx, dy, dz = tx - x, ty - y, tz - z
    return math.degrees(math.atan2(-dx, dz)), -math.degrees(math.atan2(dy, math.hypot(dx, dz)))


def tour_shots(marks):
    """The walk from the landing to the spring: (caption, x, y, z, yaw, pitch, fov)."""
    def P(name, up=1.7):
        m = marks[name]
        return m["x"] + 0.5, m["y"] + up, m["z"] + 0.5

    def look(text, cam, target, fov=85, lift=0.0, back=(0.0, 0.0, 0.0)):
        x, y, z = cam[0] + back[0], cam[1] + back[1], cam[2] + back[2]
        yaw, pitch = _aim(x, y, z, target[0], target[1] + lift, target[2])
        return (text, x, y, z, yaw, pitch, fov)

    return [
        look("Landing: der erste Blick ins Tal", P("landing"), P("t1_gate"), fov=92, lift=6),
        look("Harvest Hall und Elsie", P("landing"), P("harvest_hall"), lift=3, back=(-4, 0, 4)),
        look("Landing Pool, Pip, der Fall über die Kante", P("pip"), P("landing_pool"), fov=90, back=(-5, 1, 6)),
        look("Vor Stufe 1: Aufgang und Tor Goldacre", P("t1_foot"), P("t1_gate"), fov=88, lift=1, back=(0, 0, -9)),
        look("Goldacre: Market Barn, Hattie", P("hattie"), P("market_barn"), lift=3, back=(-9, 1, -3)),
        look("Goldacre von oben (Tor 2)", P("t2_gate"), P("t1_gate"), fov=95, lift=-2, back=(0, 7, 4)),
        look("Rootsteps: Brunnen, Marta", P("marta"), P("well"), fov=85, back=(4, 1, 6)),
        look("Rootsteps: Oven House, Bram, das Wasserrad", P("bram"), P("oven_house"), lift=3, back=(-8, 1, -6)),
        look("Rootsteps: Hive Lodge, Bienenwiese", P("old_wren"), P("bee_meadow"), fov=90, lift=1, back=(-7, 2, 0)),
        look("Schleuse 3 · Canewater", P("t3_sluice"), P("t3_gate"), fov=92, lift=1, back=(0, 1.5, 5)),
        look("Canewater: Zuckerrohr, Kürbisse, Tobias", P("tobias"), P("old_granary"), fov=92, lift=2, back=(-6, 3, -6)),
        look("Old Granary, Gus, Kellertreppe", P("gus"), P("old_granary"), lift=4, back=(-9, 1, 4)),
        look("Im Warzenkeller", P("wart_cellar"), P("wart_cellar"), fov=100, back=(0, 0.3, -3), lift=-0.5),
        look("Springhead: die Mühle", P("t4_gate"), P("mill"), fov=88, lift=11, back=(-10, 0, -4)),
        look("Die Quelle", P("spring"), P("spring_source"), fov=85, lift=-2, back=(4, 1, -6)),
        look("Von der Mühle zurück ins Tal", P("mill"), P("landing"), fov=80, lift=0, back=(-14, 22, 10)),
    ]


def tour(out, name="rundgang", cols=4, w=640, h=360):
    from PIL import Image, ImageDraw
    dump = os.path.join(out, "dump")
    path = os.path.join(out, "shots", name + ".png")
    marks = json.load(open(os.path.join(dump, "meta.json"), encoding="utf-8"))["marks"]
    shots = tour_shots(marks)
    rows = (len(shots) + cols - 1) // cols
    img = Image.new("RGB", (cols * w, rows * h), (20, 20, 20))
    dr = ImageDraw.Draw(img)
    for i, (text, x, y, z, yaw, pitch, fov) in enumerate(shots):
        tmp = path + ".%d.png" % i
        shot(dump, tmp, x, y, z, yaw, pitch, fov, w, h)
        tile = Image.open(tmp)
        img.paste(tile, ((i % cols) * w, (i // cols) * h))
        tile.close()
        os.remove(tmp)
        dr.text(((i % cols) * w + 12, (i // cols) * h + 8), "%d · %s" % (i + 1, text), font=font(15, True),
                fill=(255, 255, 255), stroke_width=3, stroke_fill=(0, 0, 0))
    img.save(path)
    return path


if __name__ == "__main__":
    out = sys.argv[1]
    os.makedirs(os.path.join(out, "shots"), exist_ok=True)
    light(os.path.join(out, "dump"))
    if len(sys.argv) > 2 and sys.argv[2] == "at":
        a = [float(v) for v in sys.argv[3:]]
        shot(os.path.join(out, "dump"), os.path.join(out, "shots", "at.png"), *a[:5], *(a[5:6] or [85.0]))
        print("wrote", os.path.join(out, "shots", "at.png"))
        sys.exit(0)
    todo = {"oben": plan, "anflug": approach, "iso": iso, "rundgang": tour}
    for name in (sys.argv[2:] or list(todo)):
        print("wrote", todo[name](out))
