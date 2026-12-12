"""Preview pictures of the Fishing Isle's dump, through the Morningbell ray caster, in the game's light.

  python views.py <out dir> [oben] [anflug] [iso] [rundgang]      writes <out dir>/shots/*.png
  python views.py <out dir> at x y z yaw pitch [fov]              one picture from anywhere

Needs MC_CLIENT_JAR (a 1.21.1 client jar) and the compiled caster (ISLE_CAST, default: the toolkit's cast / cast.exe).
The camera, the light and the tile sheet are the Farming Isle's views.py; this file only knows this isle's places.
"""
import importlib.util
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
_spec = importlib.util.spec_from_file_location(
    "farm_views", os.path.normpath(os.path.join(HERE, "..", "..", "..", "AetherionFarming", "tools", "isle", "views.py")))
fv = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(fv)
render = fv.render

MID = (-392.0, -915.0)
LABELS = {
    "landing": "Landing", "wishing_fountain": "Wishing Fountain", "harbour_hall": "Harbourmaster's Hall · Maren",
    "trophy_house": "Trophy House · Odile", "bait_shack": "Bait Shack · Tilly", "smoke_house": "Smoke House",
    "boat_shed": "Boat Shed", "lighthouse": "Lighthouse · Tower Pools (12)", "lesson_water": "Lantern Cove (0)",
    "reed_stage_west": "Reedwater (5)", "reed_stage_east": "Boathouse Reach (5)", "gull_rock": "Gull Rock · Mirror Reach (12)",
    "heron_rock": "Heron Rock · Westwater (12)", "bell_rock": "Bell Rock · South Deep (20)",
    "old_light": "Old Light · Bellwater (20)", "sky_eye": "The Sky Eye (30)", "skyfall": "Skyfall Tarn (20)",
    "gate_westcliff_pools": "Westcliff Pools (12)", "gate_eastridge_tarns": "Eastridge Tarns (12)",
    "old_finn": "Old Finn", "pier_warden": "Pier Warden",
}


def plan(out, name="oben"):
    """The whole isle from above with its places and the waters' levels (north is up)."""
    from PIL import Image, ImageDraw
    dump = os.path.join(out, "dump")
    path = os.path.join(out, "shots", name + ".png")
    W, span = 1500, 372.0
    render.top(dump, path, MID[0], MID[1], span, W, labels=False)
    marks = json.load(open(os.path.join(dump, "meta.json"), encoding="utf-8"))["marks"]
    im = Image.open(path).convert("RGB")
    dr = ImageDraw.Draw(im)
    scale = W / span
    f = fv.font(15, True)
    for key, text in LABELS.items():
        if key not in marks:
            continue
        m = marks[key]
        x, y = (m["x"] + 0.5 - MID[0]) * scale + W / 2, (m["z"] + 0.5 - MID[1]) * scale + W / 2
        wdt = dr.textlength(text, font=f)
        tx, ty = min(max(8, x - wdt / 2), W - wdt - 8), y - 32
        dr.ellipse([x - 5, y - 5, x + 5, y + 5], fill=(255, 214, 64), outline=(0, 0, 0))
        dr.rectangle([tx - 5, ty - 2, tx + wdt + 5, ty + 20], fill=(255, 250, 240), outline=(60, 50, 40))
        dr.text((tx, ty), text, font=f, fill=(40, 30, 24))
    for key, m in marks.items():
        if key.startswith("gate_"):
            x, y = (m["x"] + 0.5 - MID[0]) * scale + W / 2, (m["z"] + 0.5 - MID[1]) * scale + W / 2
            dr.rectangle([x - 5, y - 5, x + 5, y + 5], fill=(214, 70, 50), outline=(0, 0, 0))
    dr.text((16, 12), "Fishing Isle · Skywater, from above (north is up; red = gate, number = level)",
            font=fv.font(24, True), fill=(40, 30, 24))
    im.save(path)
    return path


def approach(out, name="anflug"):
    """What you see flying in from the pad, from the south: the harbour, the lake behind it, the Eye, the rim."""
    path = os.path.join(out, "shots", name + ".png")
    fv.shot(os.path.join(out, "dump"), path, -380.5, 131.0, -728.0, 180.0, 14.0, 80.0, 1600, 900)
    return path


def iso(out, name="iso"):
    """The isle as a model, from the landing's side (south-east), without perspective."""
    path = os.path.join(out, "shots", name + ".png")
    fv.shot(os.path.join(out, "dump"), path, MID[0], 110.0, MID[1], 152.0, 33.0, 430.0, 1700, 1150, mode=1)
    return path


def tour_shots(marks):
    """The walk from the landing out to the Eye: (caption, x, y, z, yaw, pitch, fov)."""
    def P(name, up=1.7):
        m = marks[name]
        return m["x"] + 0.5, m["y"] + up, m["z"] + 0.5

    def look(text, cam, target, fov=85, lift=0.0, back=(0.0, 0.0, 0.0)):
        x, y, z = cam[0] + back[0], cam[1] + back[1], cam[2] + back[2]
        yaw, pitch = fv._aim(x, y, z, target[0], target[1] + lift, target[2])
        return (text, x, y, z, yaw, pitch, fov)

    return [
        look("Landing: der erste Blick über den Hafen", P("landing"), P("sky_eye"), fov=92, lift=4),
        look("Brunnenplatz, Harbourmaster's Hall", P("landing"), P("harbour_hall"), lift=4, back=(4, 0, -4)),
        look("Trophy House, Odile", P("wishing_fountain"), P("trophy_house"), lift=4, back=(-2, 0, 0)),
        look("Kai und Hafenbecken (Lantern Cove)", P("lesson_quay"), P("lesson_water"), fov=95, lift=-1, back=(0, 1, 4)),
        look("Bait Shack, Tilly", P("tilly"), P("bait_shack"), lift=2, back=(9, 1, 3)),
        look("Räucherhaus", P("smoker"), P("smoke_house"), lift=3, back=(-9, 1, 3)),
        look("Westmole: Old Finn, Blick auf den See", P("mole_west"), P("sky_eye"), fov=95, lift=3, back=(0, 1, 5)),
        look("Tor zum Schilf (Reedwater)", P("gate_reedwater"), P("reed_stage_west"), fov=85, back=(6, 1.5, 6)),
        look("Schilf-Steg West", P("reed_stage_west"), P("heron_rock"), fov=95, back=(4, 2, 5)),
        look("Long Pier nach Gull Rock", P("mole_east"), P("gull_rock"), fov=85, lift=1, back=(0, 2, 4)),
        look("Gull Rock: hinaus zu Bell Rock", P("gull_rock"), P("bell_rock"), fov=90, back=(5, 2, 2)),
        look("Der Ring am Sky Eye", P("bell_rock"), P("sky_eye"), fov=95, lift=-2, back=(3, 3, 3)),
        look("Blick in das Sky Eye", P("sky_eye"), (-391.5, 80.0, -927.5), fov=100, back=(0, 2, 0)),
        look("Leuchtturm und Tower Pools", P("gate_tower_pools"), P("lighthouse"), fov=90, lift=12, back=(-8, 1, 4)),
        look("Skyfall: der Fall in den See", P("old_light"), P("skyfall"), fov=70, lift=8, back=(0, 2, 0)),
        look("Vom Leuchtturm über die ganze Insel", P("lighthouse"), P("sky_eye"), fov=95, lift=-6, back=(2, 26, 2)),
    ]


if __name__ == "__main__":
    out = sys.argv[1]
    os.makedirs(os.path.join(out, "shots"), exist_ok=True)
    fv.light(os.path.join(out, "dump"))
    if len(sys.argv) > 2 and sys.argv[2] == "at":
        a = [float(v) for v in sys.argv[3:]]
        fv.shot(os.path.join(out, "dump"), os.path.join(out, "shots", "at.png"), *a[:5], *(a[5:6] or [85.0]))
        print("wrote", os.path.join(out, "shots", "at.png"))
        sys.exit(0)
    fv.tour_shots = tour_shots                      # the Farming sheet, with this isle's stops
    todo = {"oben": plan, "anflug": approach, "iso": iso, "rundgang": fv.tour}
    for name in (sys.argv[2:] or list(todo)):
        print("wrote", todo[name](out))
