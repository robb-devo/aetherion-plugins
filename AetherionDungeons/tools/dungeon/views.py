"""Pictures of rooms, runs and the hub without a client: the Morningbell ray caster with the game's block light,
and the props of the pack laid over it (the main island's propview, made for closed rooms).

  python views.py room <out dir> <room id>          the standard sheet of one built room (doors, corners, top)
  python views.py nbt <file.nbt> <out.png>          any structure file from its four corners (old rooms too)

Needs MC_CLIENT_JAR (a 1.21.1 client assets jar) and the compiled caster (DUNGEON_CAST or the toolkit's `cast`,
built from cast.c with CAST_DEPTH support). Angles as in the game: yaw 0 looks south, pitch down is positive.
"""
import importlib.util
import json
import math
import os
import shutil
import subprocess
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont

import core

sys.path.insert(0, core.TOOLKIT)
import render  # noqa: E402

import blocktex  # noqa: E402

# bars are what a prison is made of: draw them as bars (the toolkit shows them as a flat grey pane)
blocktex.FLAT_LOOK.pop("iron_bars", None)
_shape = blocktex.shape


def _bar_shape(name, p):
    boxes, flags = _shape(name, p)
    return (boxes, flags | blocktex.F_CUTOUT) if name == "iron_bars" else (boxes, flags)


blocktex.shape = _bar_shape

CAST = os.environ.get("DUNGEON_CAST") or render.CAST
BIAS = 0.06
GAMMA = 0.62                        # door views: nearer to what the shader shows of block light
_light = None
_pp = None
_models = {}


def _light_mod():
    global _light
    if _light is None:
        path = os.path.join(core.REPO, "AetherionMining", "tools", "isle", "light.py")
        spec = importlib.util.spec_from_file_location("isle_light", path)
        _light = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(_light)
    return _light


def _prop_preview():
    global _pp
    if _pp is None:
        import prop_preview
        _pp = prop_preview
    return _pp


def font(size):
    try:
        return ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", size)
    except OSError:
        return ImageFont.load_default()


def prepare(w, folder, decor=None, sky=False):
    """Dumps a world for the caster and computes its light. `decor`: the props (WorldDecor rows, world coords)."""
    os.makedirs(folder, exist_ok=True)
    for old in os.listdir(folder):                # the looks are patched above: no table of another run
        if old.startswith(("table-", "atlas-")):
            os.remove(os.path.join(folder, old))
    w.dump(folder)
    _light_mod().compute(folder)
    if not sky:                                   # a dungeon has no sky: take the sky light out again
        p = os.path.join(folder, "light.u8")
        lg = np.fromfile(p, dtype=np.uint8)
        (lg & 0x0F).astype(np.uint8).tofile(p)
    with open(os.path.join(folder, "decor.json"), "w", encoding="utf-8") as f:
        json.dump({"props": decor or []}, f)
    return folder


def unroof_cells(blocks, palette, floor_y, cut_y):
    """What hides rooms from above, as a mask over a [y][z][x] block array: in every column the stone over its
    highest air (between floor_y and cut_y), and of the walls what stands higher than the air nearest to them.
    Low cells beside a high hall lose their roofs too; pits under floor_y do not count."""
    ids = [i for i, st in enumerate(palette)
           if st.split("[")[0].replace("minecraft:", "") in ("air", "light", "barrier", "chain", "iron_bars")]
    airy = np.isin(blocks, ids)
    airy[cut_y:] = False
    airy[:floor_y + 1] = False
    has = airy.any(0)
    if not has.any():
        return np.zeros(blocks.shape, bool)
    top_air = np.where(has, airy.shape[0] - 1 - np.argmax(airy[::-1], axis=0), -1)
    from scipy import ndimage
    iz, ix = ndimage.distance_transform_edt(~has, return_distances=False, return_indices=True)
    keep_to = top_air[iz, ix]
    ys = np.arange(blocks.shape[0])[:, None, None]
    return ys > keep_to[None]


def unroof(room, cut_y):
    """`unroof_cells` for one room (cut_y counted from the template's bottom)."""
    return unroof_cells(room.sub, room.w.palette, room.D, cut_y)


def cut(dump, folder, above=None, box=None, studio=True, drop=None):
    """A copy of a dump with everything above a height (or outside a box, or in the mask `drop` over the cells
    from the dump's origin) taken away, lit as the whole was."""
    os.makedirs(folder, exist_ok=True)
    meta = json.load(open(os.path.join(dump, "meta.json"), encoding="utf-8"))
    blocks = np.fromfile(os.path.join(dump, "blocks.u16"), dtype=np.uint16).reshape(meta["sy"], meta["sz"], meta["sx"])
    blocks = blocks.copy()
    if above is not None:
        blocks[above:] = 0
    if box is not None:
        x1, y1, z1, x2, y2, z2 = box
        keep = np.zeros(blocks.shape, bool)
        keep[y1:y2 + 1, z1:z2 + 1, x1:x2 + 1] = True
        blocks[~keep] = 0
    if drop is not None:
        blocks[:drop.shape[0], :drop.shape[1], :drop.shape[2]][drop] = 0
    blocks.tofile(os.path.join(folder, "blocks.u16"))
    for old in os.listdir(folder):
        if old.startswith(("table-", "atlas-")):
            os.remove(os.path.join(folder, old))
    for name in ("meta.json", "decor.json"):
        shutil.copyfile(os.path.join(dump, name), os.path.join(folder, name))
    if studio:                                    # daylight through the cut: a model on a table
        _light_mod().compute(folder)
    else:
        shutil.copyfile(os.path.join(dump, "light.u8"), os.path.join(folder, "light.u8"))
        os.utime(os.path.join(folder, "light.u8"))
    return folder


def aim(x, y, z, tx, ty, tz):
    dx, dy, dz = tx - x, ty - y, tz - z
    return math.degrees(math.atan2(-dx, dz)), -math.degrees(math.atan2(dy, math.hypot(dx, dz)))


def _cast(dump, out_png, cam, yaw, pitch, fov, W, H, mode=0, ss=2, depth=None, day=0.0):
    meta, tpath, apath = render.tables(dump)
    raw = out_png + ".rgb"
    args = [CAST, os.path.join(dump, "blocks.u16"), str(meta["sx"]), str(meta["sy"]), str(meta["sz"]), tpath, apath,
            raw, str(W), str(H), str(mode), "%.3f" % (cam[0] - meta["x0"]), "%.3f" % (cam[1] - meta["y0"]),
            "%.3f" % (cam[2] - meta["z0"]), str(yaw), str(pitch), str(fov), str(render.SUN_YAW),
            str(render.SUN_PITCH), str(ss)]
    lpath = os.path.join(dump, "light.u8")
    if os.path.isfile(lpath):
        args += [lpath, str(day)]
    env = dict(os.environ)
    if depth:
        env["CAST_DEPTH"] = depth
    subprocess.run(args, check=True, env=env)
    img = np.fromfile(raw, dtype=np.uint8).reshape(H, W, 3).copy()
    os.remove(raw)
    return img


def _points(name, step):
    key = (name, step)
    if key not in _models:
        pp = _prop_preview()
        old = pp.STEP
        pp.STEP = step
        try:
            p, c = pp.points(pp.load(name))
        finally:
            pp.STEP = old
        _models[key] = (p.astype(np.float32), np.clip(c, 0, 255).astype(np.float32))
    return _models[key]


def _camera(cam, target):
    yaw, pitch = aim(*cam, *target)
    a, b = math.radians(yaw), math.radians(pitch)
    fwd = np.array([-math.sin(a) * math.cos(b), -math.sin(b), math.cos(a) * math.cos(b)])
    right = np.array([-math.cos(a), 0.0, -math.sin(a)])
    up = np.cross(right, fwd)
    if up[1] < 0:
        up = -up
    return yaw, pitch, fwd, right, up


def overlay(dump, img, depth, cam, target, fov, reach=160.0, day=0.0):
    """Draws the props of the dump's decor.json into img, behind what the depth picture says is nearer.
    A prop is lit by the block light of the cell it stands in."""
    H, Wd = depth.shape
    doc = json.load(open(os.path.join(dump, "decor.json"), encoding="utf-8"))
    if not doc["props"]:
        return 0
    meta = json.load(open(os.path.join(dump, "meta.json"), encoding="utf-8"))
    light = None
    lpath = os.path.join(dump, "light.u8")
    if os.path.isfile(lpath):
        light = np.memmap(lpath, dtype=np.uint8, mode="r", shape=(meta["sy"], meta["sz"], meta["sx"]))
    by_cmd = {m["cmd"]: n for n, m in core.props_meta().items() if isinstance(m, dict) and "cmd" in m}
    _, _, fwd, right, up = _camera(cam, target)
    eye = np.array(cam, float)
    tanh, aspect = math.tan(math.radians(fov) / 2.0), Wd / float(H)
    zbuf = (depth.astype(np.float32) + BIAS).ravel().copy()
    out = img.reshape(-1, 3)
    P_all, C_all, R_all = [], [], []
    drawn = 0
    for e in doc["props"]:
        mid = np.array([e["x"], e["y"] + e.get("lift", 0.5), e["z"]])
        rel = mid - eye
        zc = float(rel @ fwd)
        if zc < -4.0 or float(np.linalg.norm(rel)) > reach:
            continue
        name = by_cmd.get(e["cmd"])
        if name is None:
            continue
        s = e.get("scale", 1.0)
        px_per_block = (H / 2.0) / (max(zc, 1.0) * tanh)
        step = 0.25 if px_per_block * s / 16.0 * 0.5 > 1.0 else (0.5 if px_per_block * s / 16.0 > 1.0 else 1.0)
        try:
            p, c = _points(name, step)
        except FileNotFoundError:
            continue
        q = (p - 8.0) / 16.0 * s
        a = math.radians(-e.get("yaw", 0.0))
        wx = e["x"] + q[:, 0] * math.cos(a) + q[:, 2] * math.sin(a)
        wz = e["z"] - q[:, 0] * math.sin(a) + q[:, 2] * math.cos(a)
        wy = e["y"] + e.get("lift", 0.5) + q[:, 1]
        shade = 1.0
        if light is not None:
            cx, cy, cz = int(math.floor(e["x"])) - meta["x0"], int(math.floor(e["y"] + 0.5)) - meta["y0"], \
                int(math.floor(e["z"])) - meta["z0"]
            best = 0
            for dy in (0, 1, 2):
                if 0 <= cx < meta["sx"] and 0 <= cz < meta["sz"] and 0 <= cy + dy < meta["sy"]:
                    v = int(light[cy + dy, cz, cx])
                    best = max(best, v & 15, int((v >> 4) * day))
            shade = 0.16 + 0.84 * (best / 15.0) ** 1.4
        P_all.append(np.stack([wx, wy, wz], 1))
        C_all.append(c * shade)
        R_all.append(np.full(len(p), step / 16.0 * s, np.float32))
        drawn += 1
    if not P_all:
        return 0
    Pw = np.concatenate(P_all) - eye
    C = np.concatenate(C_all)
    R = np.concatenate(R_all)
    zc = Pw @ fwd
    ok = zc > 0.15
    Pw, C, R, zc = Pw[ok], C[ok], R[ok], zc[ok]
    fx = ((Pw @ right) / (zc * tanh * aspect) + 1.0) * 0.5 * Wd
    fy = (1.0 - (Pw @ up) / (zc * tanh)) * 0.5 * H
    dist = np.linalg.norm(Pw, axis=1).astype(np.float32)
    size = np.clip(np.ceil(R / zc / tanh * (H / 2.0) + 0.35), 1, 6).astype(np.int32)
    px0 = np.floor(fx - size / 2.0 + 0.5).astype(np.int64)
    py0 = np.floor(fy - size / 2.0 + 0.5).astype(np.int64)
    jobs = []
    for dx in range(6):
        for dy in range(6):
            sel = (size > dx) & (size > dy)
            if not sel.any():
                continue
            x, y = px0[sel] + dx, py0[sel] + dy
            inside = (x >= 0) & (x < Wd) & (y >= 0) & (y < H)
            idx = (y[inside] * Wd + x[inside])
            k = np.nonzero(sel)[0][inside]
            np.minimum.at(zbuf, idx, dist[k])
            jobs.append((idx, k))
    for idx, k in jobs:
        win = dist[k] <= zbuf[idx] + 1e-5
        out[idx[win]] = C[k[win]].astype(np.uint8)
    return drawn


def look(dump, out_png, cam, target, fov=80.0, W=1280, H=720, props=True, gain=1.0, day=0.0, gamma=1.0,
         void=None):
    """`void`: the colour of what lies beyond the masonry (an open door mouth); None leaves the caster's sky."""
    yaw, pitch = aim(*cam, *target)
    dpath = out_png + ".depth"
    img = _cast(dump, out_png, cam, yaw, pitch, fov, W, H, depth=dpath, day=day)
    depth = np.fromfile(dpath, dtype=np.float32).reshape(H, W)
    os.remove(dpath)
    if void is not None:
        img[depth > 1e29] = void
    if props:
        overlay(dump, img, depth, cam, target, fov, day=day)
    if gain != 1.0 or gamma != 1.0:
        f = np.clip(img.astype(np.float32) / 255.0 * gain, 0, 1) ** gamma
        img = (f * 255).astype(np.uint8)
    Image.fromarray(img, "RGB").save(out_png)
    return out_png


def top(dump, out_png, x1, z1, x2, z2, y, W=900):
    """Straight down on a box, from height y (cut the dump first if a ceiling is in the way)."""
    span = float(max(x2 - x1, z2 - z1)) + 2
    cx, cz = (x1 + x2) / 2.0 + 0.5, (z1 + z2) / 2.0 + 0.5
    img = _cast(dump, out_png, (cx, y, cz), 180, 89.99, span, W, W, mode=1, day=1.0)
    Image.fromarray(img, "RGB").save(out_png)
    return out_png, (cx, cz, span)


def sheet(paths, out_png, cols=3, w=640, titles=None):
    ims = [Image.open(p).convert("RGB") for p in paths]
    h = int(w * ims[0].height / ims[0].width)
    rows = (len(ims) + cols - 1) // cols
    img = Image.new("RGB", (cols * w, rows * h), (12, 12, 14))
    dr = ImageDraw.Draw(img)
    f = font(17)
    for i, (p, im) in enumerate(zip(paths, ims)):
        k = min(w / float(im.width), h / float(im.height))
        ww, hh = max(1, int(im.width * k)), max(1, int(im.height * k))
        img.paste(im.resize((ww, hh)), ((i % cols) * w + (w - ww) // 2, (i // cols) * h + (h - hh) // 2))
        label = titles[i] if titles else os.path.splitext(os.path.basename(p))[0]
        dr.text(((i % cols) * w + 8, (i // cols) * h + 6), label, font=f, fill=(255, 255, 255), stroke_width=3,
                stroke_fill=(0, 0, 0))
    img.save(out_png, quality=90)
    return out_png


# -------------------------------------------------------------------- the standard pictures of one room
def room_shots(room, folder, gain=1.0, doors=True, corners=(0, 1, 2, 3), plan=True):
    """Door views, cut-away corner views and a plan of a built room. Returns the picture paths."""
    S, H, D = room.S, room.H, room.D
    dump = prepare(room.w, os.path.join(folder, "dump"),
                   [dict(p, y=p["y"] + D) for p in room.prop_list()])
    shots = os.path.join(folder, "shots")
    os.makedirs(shots, exist_ok=True)
    c = S / 2.0
    out = []
    if doors:
        eyes = {"MINZ": ((c, D + 2.62, 1.6), (c, D + 2.2, S - 2)), "MAXZ": ((c, D + 2.62, S - 1.6), (c, D + 2.2, 2)),
                "MINX": ((1.6, D + 2.62, c), (S - 2, D + 2.2, c)), "MAXX": ((S - 1.6, D + 2.62, c), (2, D + 2.2, c))}
        for side in core.SIDES:
            if side in room.doors:
                out.append(look(dump, os.path.join(shots, "door_%s.png" % side.lower()), *eyes[side], fov=86,
                                gain=gain, gamma=GAMMA, void=(6, 6, 8)))
    for i, (cam, target) in enumerate(getattr(room, "views", [])):
        out.append(look(dump, os.path.join(shots, "view_%d.png" % i), (cam[0], cam[1] + D, cam[2]),
                        (target[0], target[1] + D, target[2]), fov=86, gain=gain, gamma=GAMMA, void=(6, 6, 8)))
    # the wall height that still shows the room: cut the vault off for the corner views
    # and take the roofs off what is lower than that (cells, aisles, alcoves)
    cut_y = D + min(H - 1, max(6, int(H * 0.62)))
    cdump = cut(dump, os.path.join(folder, "dump_cut"), above=cut_y, drop=unroof(room, cut_y))
    r = S * 0.80
    for k in corners:
        ang = math.radians(45 + 90 * k)
        cam = (c + math.cos(ang) * r, D + S * 0.86, c + math.sin(ang) * r)
        out.append(look(cdump, os.path.join(shots, "corner_%d.png" % k), cam, (c, D + 1.0, c), fov=52, day=1.0))
    if plan:
        p, (cx, cz, span) = top(cdump, os.path.join(shots, "plan.png"), 0, 0, S - 1, S - 1, D + H + 4)
        im = Image.open(p).convert("RGB")
        dr = ImageDraw.Draw(im, "RGBA")
        k = im.width / span
        px = lambda x, z: ((x + 0.5 - cx) * k + im.width / 2, (z + 0.5 - cz) * k + im.width / 2)
        for pad in room.pads:
            a = px(pad[0], pad[1])
            col = (255, 80, 80, 255) if len(pad) < 3 else (255, 170, 60, 255)
            dr.ellipse([a[0] - 6, a[1] - 6, a[0] + 6, a[1] + 6], fill=col, outline=(0, 0, 0, 255))
        if room.loot:
            a = px(room.loot[0], room.loot[1])
            dr.rectangle([a[0] - 8, a[1] - 8, a[0] + 8, a[1] + 8], fill=(250, 210, 70, 255), outline=(0, 0, 0, 255))
        for key, vals in room.marks.items():
            for v in vals:
                at = v["at"] if isinstance(v, dict) else v
                a = px(at[0], at[-1] if len(at) == 2 else at[2] if len(at) > 2 else at[1])
                dr.text((a[0] + 6, a[1] - 8), key, font=font(14), fill=(120, 220, 255, 255), stroke_width=2,
                        stroke_fill=(0, 0, 0, 255))
                dr.ellipse([a[0] - 4, a[1] - 4, a[0] + 4, a[1] + 4], fill=(120, 220, 255, 255))
        im.save(p)
        out.append(p)
    return out


def nbt_sheet(path, out_png, gain=1.6, tmp=None):
    """Any structure file from its four corners, ceiling cut away (for the old rooms)."""
    w, (sx, sy, sz) = core.structure_world(path)
    tmp = tmp or (out_png + ".tmp")
    dump = prepare(w, os.path.join(tmp, "dump"))
    cdump = cut(dump, os.path.join(tmp, "cut"), above=min(sy - 1, max(6, int(sy * 0.6))))
    c = sx / 2.0
    paths = []
    for k in (0, 2):
        ang = math.radians(45 + 90 * k)
        cam = (c + math.cos(ang) * sx * 0.80, sx * 0.86, c + math.sin(ang) * sx * 0.80)
        paths.append(look(cdump, os.path.join(tmp, "c%d.png" % k), cam, (c, 1.0, c), fov=52, props=False, day=1.0))
    paths.append(look(dump, os.path.join(tmp, "in.png"), (c, 2.6, 1.6), (c, 2.2, sz - 2), fov=86, props=False,
                      gain=gain, gamma=GAMMA))
    sheet(paths, out_png, cols=3, w=560, titles=[os.path.basename(path)[:-4], "", "from the north door"])
    shutil.rmtree(tmp, ignore_errors=True)
    return out_png


if __name__ == "__main__":
    if sys.argv[1] == "nbt":
        print(nbt_sheet(sys.argv[2], sys.argv[3]))
