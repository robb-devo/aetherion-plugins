"""Preview pictures of the Foraging Isle's dump, through the Morningbell ray caster (the main island's views.py,
with the isle's own named shots and plan picture).

  python views.py <out dir> top [cx cz span W]          the plan from straight above (north is up)
  python views.py <out dir> iso [yaw pitch span]        the isle as a model, without perspective
  python views.py <out dir> at x y z yaw pitch [fov W H]     one free shot -> shots/at.png
  python views.py <out dir> look x y z tx ty tz [fov]   a shot from one point at another
  python views.py <out dir> set <name ...>              the named shots in SHOTS (all when none is named)
  python views.py <out dir> plan                        the plan picture with names, pad flight and cast
  add --light to compute the game's sky and block light first (slower, needed for interiors and night)

Needs MC_CLIENT_JAR (a 1.21.1 client jar) and the compiled caster (the toolkit's cast).
Angles as in the game: yaw 0 looks south, 90 west, 180 north, -90 east; pitch down is positive.
"""
import importlib.util
import json
import os
import sys

import land  # noqa: F401  (sets the import path)

_spec = importlib.util.spec_from_file_location("mainisle_views", os.path.join(land.MAINISLE, "views.py"))
mv = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(mv)
land.fix_path()                                   # the main island's views put the toolkit first: back in order

light, shot, aim, look, top, iso, sheet = mv.light, mv.shot, mv.aim, mv.look, mv.top, mv.iso, mv.sheet

import plan as P  # noqa: E402

# name -> (camera, target, fov): what a visitor sees, and what a builder needs
SHOTS = {
    "from_leap": ((360, 92, -210), (700, 150, -210), 70),         # Forager's Leap, before the jump
    "approach": ((470, 125, -214), (700, 140, -210), 75),         # half way along the pad's flight
    "landing": ((560, 92, -208), (700, 150, -215), 80),           # stepping off the pad
    "landing_back": ((620, 100, -200), (560, 90, -208), 75),      # the landing seen from the Vale
    "vale": ((600, 112, -170), (680, 120, -260), 80),
    "rangers_gate": ((670, 108, -300), (705, 110, -332), 75),
    "frostpine": ((720, 130, -360), (820, 125, -320), 80),
    "gorge": ((850, 130, -320), (880, 112, -285), 75),
    "crown": ((930, 140, -250), (880, 135, -190), 80),
    "sunscar": ((860, 145, -60), (760, 140, -80), 80),
    "sunscar_wall": ((640, 100, -120), (700, 130, -80), 75),
    "gloamwood": ((735, 165, -130), (700, 150, -210), 80),
    "brinefall": ((700, 172, -260), (760, 160, -280), 80),
    "blossom": ((850, 185, -260), (820, 175, -200), 80),
    "summit": ((800, 195, -150), (765, 215, -205), 80),
    "heart_from_vale": ((610, 132, -214), (765, 205, -205), 60),    # over the Vale's crowns
    "heart_foot": ((744, 177, -196), (765, 183, -205), 75),          # on the spring path, at the roots
    "north_face": ((765, 130, -470), (765, 140, -260), 80),
    "under": ((640, 20, -60), (760, 40, -210), 80),
    # the built ways
    "gate_ramp": ((668, 104, -318), (708, 113, -331), 70),
    "gate_high": ((728, 116, -322), (700, 110, -331), 70),
    "letdown": ((898, 124, -306), (876, 112, -286), 70),
    "letdown_deck": ((876.5, 117, -303), (876.5, 113, -270), 70),
    "root_arch": ((772, 159, -258), (795, 162, -269), 70),
    "ember_lift": ((734, 134, -86), (724, 133, -108), 70),
    "lift_top": ((718, 145, -128), (724, 138, -108), 70),
    "petal_bridge": ((849, 167, -207), (834, 162, -196), 70),
    "crown_bridge": ((918, 121, -210), (902, 114, -199), 70),
    "shrine_bridge": ((592, 94, -199), (580, 90, -189), 70),
    "return_pad": ((572, 95, -226), (557, 90, -217), 70),
    "spill_bridge": ((712, 140, -200), (699, 134, -212), 70),
    "chimney_bridge": ((646, 98, -207), (661, 95, -207), 70),
    "spine_foot": ((830, 132, -70), (800, 132, -110), 75),
    "boardwalk": ((730, 156, -300), (745, 148, -275), 70),
    "boardwalk_near": ((736, 152, -292), (746, 148, -278), 70),
    # the places
    "canopy_post": ((580, 96, -207), (572, 92, -196), 70),
    "sawyers": ((636, 104, -290), (652, 97, -272), 70),
    "sawyers_pond": ((663, 103, -258), (651, 96, -274), 70),
    "frost_lodge": ((796, 124, -335), (785, 118, -319), 70),
    "frost_lodge_side": ((770, 128, -330), (786, 119, -318), 70),
    "frost_horn": ((797, 126, -386), (810, 121, -396), 70),
    "bamboo_camp": ((886, 130, -200), (870, 124, -212), 70),
    "resin_camp": ((800, 128, -40), (783, 121, -24), 70),
    "sun_arch": ((785, 124, -44), (785, 124, -12), 60),
    "ledger": ((700, 140, -178), (706, 136, -197), 70),
    "root_door": ((713, 160, -191), (725, 157, -196), 65),
    "gloam_chimney": ((650, 106, -194), (664, 97, -201), 70),
    "heart_draft": ((704, 140, -170), (716, 135, -176), 70),
    "stilt_house": ((750, 158, -270), (736, 152, -290), 70),
    "petal_shrine": ((815, 167, -224), (801, 162, -233), 70),
    "wren_bower": ((786, 181, -176), (768, 176, -187), 70),
    "woodwright": ((684, 104, -306), (662, 98, -320), 70),
    "wayshrine": ((608, 96, -136), (624, 92, -147), 70),
    "sunscar_vent": ((668, 98, -96), (677, 93, -85), 70),
}


def named(dump, shots_dir, names):
    meta = json.load(open(os.path.join(dump, "meta.json"), encoding="utf-8"))
    out = []
    for n in names:
        cam, target, fov = SHOTS[n]
        out.append(look(dump, os.path.join(shots_dir, n + ".png"), cam, target, fov))
    return out


def plan_picture(dump, out_png, W=1800, title="The Foraging Isle - the Old Heart (north is up, grid 50 blocks)"):
    """The isle from straight above with its places, the pad's flight and the cast."""
    from PIL import Image, ImageDraw, ImageFont
    meta = json.load(open(os.path.join(dump, "meta.json"), encoding="utf-8"))
    cx, cz = 745.0, -200.0
    span = 460.0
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
    for v in range(500, 1050, 50):
        dr.line([px(v, cz - span), px(v, cz + span)], fill=(255, 255, 255, 30), width=1)
    for v in range(-450, 50, 50):
        dr.line([px(cx - span, v), px(cx + span, v)], fill=(255, 255, 255, 30), width=1)
    lx, _, lz = P.LANDING
    dr.line([px(cx - span, lz), px(lx, lz)], fill=(120, 255, 120, 220), width=3)
    f = font(20)
    for (name, x, z, r) in P.DISTRICTS:
        p = px(x, z)
        wdt = dr.textlength(name, font=f)
        dr.rectangle([p[0] - wdt / 2 - 5, p[1] - 13, p[0] + wdt / 2 + 5, p[1] + 13], fill=(255, 250, 238, 200),
                     outline=(60, 50, 40, 255))
        dr.text((p[0] - wdt / 2, p[1] - 11), name, font=f, fill=(40, 30, 24, 255))
    dr.text((18, 14), title, font=font(26), fill=(255, 250, 238, 255), stroke_width=3, stroke_fill=(30, 26, 22))
    im.save(out_png)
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
        print(top(dump, os.path.join(shots_dir, "top.png"), *(v[:3] if len(v) >= 3 else ()),
                  *([int(v[3])] if len(v) > 3 else [])))
    elif kind == "iso":
        v = [float(x) for x in a]
        print(iso(dump, os.path.join(shots_dir, "iso.png"), *v[:3], centre=(745.0, 110.0, -200.0)))
    elif kind == "at":
        v = [float(x) for x in a]
        print(shot(dump, os.path.join(shots_dir, "at.png"), *v[:5], *(v[5:6] or [80.0]), *(int(x) for x in v[6:8])))
    elif kind == "look":
        v = [float(x) for x in a]
        print(look(dump, os.path.join(shots_dir, "look.png"), v[:3], v[3:6], *(v[6:7] or [80.0])))
    elif kind == "plan":
        print(plan_picture(dump, os.path.join(shots_dir, "plan.png")))
    elif kind == "set":
        names = a or list(SHOTS)
        paths = named(dump, shots_dir, names)
        print(sheet(paths, os.path.join(shots_dir, "sheet.png")))
