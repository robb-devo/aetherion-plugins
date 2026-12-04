"""Preview pictures of the pillar dump, through the Morningbell ray caster.

  python views.py <out dir> [name ...]      writes <out dir>/shots/<name>.png

Needs MC_CLIENT_JAR (a 1.21.1 client jar or a zip with assets/minecraft) and the compiled caster:
ISLE_CAST points at the binary (default: the toolkit's own cast / cast.exe).
"""
import json
import os
import shutil
import sys

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
TOOLKIT = os.environ.get("ISLE_TOOLKIT") or os.path.normpath(
    os.path.join(HERE, "..", "..", "..", "AetherionTutorial", "tools", "isle"))
sys.path.insert(0, TOOLKIT)

import render  # noqa: E402

if os.environ.get("ISLE_CAST"):
    render.CAST = os.environ["ISLE_CAST"]

CX, CZ, RIM = 53.5, 560.5, 89


ROCK = {"stone", "andesite", "tuff", "cobblestone", "deepslate", "cobbled_deepslate", "smooth_basalt", "blackstone",
        "dirt", "grass_block", "coarse_dirt", "gravel"}


def cut(dump, name, keep, face=None):
    """A copy of the dump with part of the world removed. keep(x, y, z arrays) -> bool mask to keep.
    face = ("x" | "z", value): the rock in that layer is painted as the section face."""
    dst = os.path.join(os.path.dirname(dump), "dump-" + name)
    meta = json.load(open(os.path.join(dump, "meta.json"), encoding="utf-8"))
    os.makedirs(dst, exist_ok=True)
    blocks = np.fromfile(os.path.join(dump, "blocks.u16"), dtype=np.uint16).reshape(meta["sy"], meta["sz"], meta["sx"])
    y = (meta["y0"] + np.arange(meta["sy"]))[:, None, None]
    z = (meta["z0"] + np.arange(meta["sz"]))[None, :, None] + 0.5
    x = (meta["x0"] + np.arange(meta["sx"]))[None, None, :] + 0.5
    out = np.where(keep(x, y, z), blocks, 0).astype(np.uint16)
    if face:
        pal = meta["palette"]
        if "minecraft:white_terracotta" not in pal:
            pal.append("minecraft:white_terracotta")
        paint = pal.index("minecraft:white_terracotta")
        rock = np.array([i for i, s in enumerate(pal) if s.split("[")[0].replace("minecraft:", "") in ROCK])
        if face[0] == "x":
            layer = out[:, :, face[1] - meta["x0"]]
        else:
            layer = out[:, face[1] - meta["z0"], :]
        layer[np.isin(layer, rock)] = paint
    out.tofile(os.path.join(dst, "blocks.u16"))
    json.dump(meta, open(os.path.join(dst, "meta.json"), "w", encoding="utf-8"))
    return dst


def shot(dump, out_png, x, y, z, yaw, pitch, fov=80.0, W=1280, H=720, day=1.0, ss=2, mode=0, sun=None):
    """One picture with the game's light (light.u8 next to the dump, see light.py)."""
    import struct  # noqa: F401
    import subprocess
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


def outside(out, name="aussen"):
    """The whole pillar from the north-east, in the game's light."""
    dump = os.path.join(out, "dump")
    path = os.path.join(out, "shots", name + ".png")
    shot(dump, path, CX, -56.0, CZ, 150.0, 12.0, 350.0, 1000, 1400, mode=1)
    return path


def section(out, name="schnitt"):
    """Cut along the north-south axis, seen from the east, with the stations named."""
    from PIL import Image, ImageDraw
    dump = os.path.join(out, "dump")
    path = os.path.join(out, "shots", name + ".png")
    W, Hh, span, mid_y = 1000, 1340, 330.0, -84.0
    render.cast(cut(dump, "ns", lambda x, y, z: x < CX + 0 * y + 0 * z, ("x", 52)), path, 1, (CX, mid_y, CZ),
                90.0, 0.0, span, W, Hh)
    scale = W / span
    im0 = Image.open(path).convert("RGB")
    bg = im0.getpixel((2, 2))
    left, right = 330, 250
    im = Image.new("RGB", (W + left + right, Hh), bg)
    im.paste(im0, (left, 0))
    dr = ImageDraw.Draw(im)
    ink, quiet = (40, 30, 24), (110, 90, 74)

    def py(y):
        return Hh / 2 - (y + 1 - mid_y) * scale

    def px(z):
        return left + W / 2 + (CZ - z) * scale

    rows = [
        (RIM, "Rand", "Stadt, Landing, Förderturm"),
        (RIM - 20, "1 · The Terraces", "offener Tagebau, Tageslicht"),
        (RIM - 80, "2 · Upper Galleries", "The Long Cut, Needle Gallery"),
        (RIM - 125, "3 · Deep Works", "The Great Works, Sunder Cut"),
        (RIM - 170, "4 · The Undercroft", "Platz im Schacht, Rootdeep, Emberseam"),
        (RIM - 240, "Roher Schacht", "130 Blöcke, nur der Lift fährt"),
        (RIM - 300, "Sohle", "Last Lamp, Kalles Kettenschacht"),
    ]
    for y, head, sub in rows:
        yy = py(y)
        dr.text((18, yy - 20), head, font=font(20, True), fill=ink)
        dr.text((18, yy + 4), sub, font=font(14), fill=quiet)
        dr.line([(left - 60, yy), (left - 8, yy)], fill=quiet, width=1)
    for d in (0, 35, 80, 125, 170, 300):
        yy = py(RIM - d)
        dr.line([(left + W + 6, yy), (left + W + 40, yy)], fill=quiet, width=1)
        dr.text((left + W + 48, yy - 9), "%d tief" % d if d else "Rand, Y 90", font=font(15), fill=ink)
    dr.text((left + W + 48, py(-256) - 22), "Weltboden Y -256", font=font(15), fill=quiet)
    notes = [
        (CZ - 78, RIM + 24, "Landing"), (CZ - 31, RIM + 34, "Förderturm"), (CZ - 80, RIM - 100, "Sunder Cut"),
        (CZ - 4, RIM - 186, "The Throat"), (CZ + 2, RIM - 322, "Kalles Schacht"),
    ]
    for z, y, text in notes:
        f = font(14, True)
        wdt = dr.textlength(text, font=f)
        x0, y0 = px(z) - wdt / 2, py(y) - 9
        dr.rectangle([x0 - 4, y0 - 2, x0 + wdt + 4, y0 + 18], fill=(255, 250, 240))
        dr.text((x0, y0), text, font=f, fill=ink)
    dr.text((18, 14), "Schnitt durch die Säule, Nord-Süd", font=font(22, True), fill=ink)
    dr.text((18, 44), "Norden (Origin) ist rechts.", font=font(14), fill=quiet)
    im.save(path)
    return path


def plan(out, name="oben"):
    """The rim town from above with its places named."""
    from PIL import Image, ImageDraw
    dump = os.path.join(out, "dump")
    path = os.path.join(out, "shots", name + ".png")
    W, span = 1400, 290.0
    render.top(dump, path, CX, CZ, span, W, labels=False)
    marks = json.load(open(os.path.join(dump, "meta.json"), encoding="utf-8"))["marks"]
    names = {
        "landing": "The Landing (Pad von Origin)", "old_wick": "Old Wick", "wicks_bench": "Wick's Bench",
        "gate": "Tor", "headframe": "The Headframe: Lift", "haul_road_top": "Haul Road: Weg nach unten",
        "contract_office": "Contract Office · Otto", "forge": "The Forge · Brann, Pip",
        "assay_office": "Assay Office · Ilse, Hanne", "hearth": "The Hearth · Nan", "ore_yard": "Erzhof · Kips Linie",
        "pond": "Teich und Bach", "outer_fall": "Wasserfall nach außen",
    }
    im = Image.open(path).convert("RGB")
    dr = ImageDraw.Draw(im)
    scale = W / span
    f = font(17, True)
    for key, text in names.items():
        if key not in marks:
            continue
        m = marks[key]
        x, y = (m["x"] + 0.5 - CX) * scale + W / 2, (m["z"] + 0.5 - CZ) * scale + W / 2
        wdt = dr.textlength(text, font=f)
        tx = min(max(8, x - wdt / 2), W - wdt - 8)
        ty = y - 34 if key not in ("old_wick", "gate") else y + 10
        if key == "wicks_bench":
            tx, ty = x + 12, y - 12
        if key == "old_wick":
            tx, ty = x - wdt - 14, y + 4
        dr.ellipse([x - 5, y - 5, x + 5, y + 5], fill=(255, 214, 64), outline=(0, 0, 0))
        dr.rectangle([tx - 5, ty - 2, tx + wdt + 5, ty + 22], fill=(255, 250, 240), outline=(60, 50, 40))
        dr.text((tx, ty), text, font=f, fill=(40, 30, 24))
    dr.text((16, 12), "Die Stadt am Rand, von oben (Norden ist oben)", font=font(24, True), fill=(40, 30, 24))
    im.save(path)
    return path


TOUR = [
    ("Anflug vom Origin-Pad", 30, 118, 400, -8, 20, 75),
    ("Von Origin aus gesehen", 22, 58, 330, -7, 8, 75),
    ("Landing: durch das Tor zum Förderturm", 53.5, 91.7, 484, 0, 8, 80),
    ("Vom Förderturm in den Schacht", 53.5, 93, 544.5, 0, 80, 95),
    ("The Terraces: Tagebau und Förderturm", 20, 96, 520, -50, 22, 85),
    ("Station 2: Ring, Lift-Halt, Wasserfall", CX + 22, 11.7, CZ + 18, 150, -2, 85),
    ("Sunder Cut: Spalt bis nach draußen", CX, -33.3, CZ - 36, 180, -12, 80),
    ("The Great Works", CX - 48, -33.3, CZ + 22, -20, -8, 90),
    ("The Emberseam", CX + 44, -79.3, CZ + 2, -60, 0, 90),
    ("The Undercroft: Platz mit Lift-Loch", CX - 20, -40, CZ + 8, -75, 55, 95),
    ("Unter dem Platz: die Fahrt ins Dunkle", CX + 3, -100, CZ - 17, 10, 60, 100),
    ("Sohle: Kalles Schacht", CX, -207, CZ - 21, 0, 2, 100),
]


def tour(out, name="rundgang", cols=3, w=960, h=540):
    """Contact sheet of the walk from the landing to the floor, in the game's light."""
    from PIL import Image, ImageDraw
    dump = os.path.join(out, "dump")
    path = os.path.join(out, "shots", name + ".png")
    rows = (len(TOUR) + cols - 1) // cols
    img = Image.new("RGB", (cols * w, rows * h), (20, 20, 20))
    dr = ImageDraw.Draw(img)
    for i, (text, x, y, z, yaw, pitch, fov) in enumerate(TOUR):
        tmp = path + ".%d.png" % i
        shot(dump, tmp, x, y, z, yaw, pitch, fov, w, h)
        tile = Image.open(tmp)
        img.paste(tile, ((i % cols) * w, (i // cols) * h))
        tile.close()
        os.remove(tmp)
        dr.text(((i % cols) * w + 14, (i // cols) * h + 10), "%d · %s" % (i + 1, text), font=font(24, True),
                fill=(255, 255, 255), stroke_width=3, stroke_fill=(0, 0, 0))
    img.save(path)
    return path


if __name__ == "__main__":
    out = sys.argv[1]
    os.makedirs(os.path.join(out, "shots"), exist_ok=True)
    todo = {"aussen": outside, "schnitt": section, "oben": plan, "rundgang": tour}
    for name in (sys.argv[2:] or list(todo)):
        print("wrote", todo[name](out))
