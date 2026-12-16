"""Pictures of the island with its props in them.

The ray caster draws blocks. The island's lamps, signs, benches, wagons and stalls are item displays (decor.json),
so a plain preview shows a town without a single lantern. This lays every prop over the caster's picture, hidden
where a block stands before it: the caster also writes how far each pixel's ray went (CAST_DEPTH), and the models'
faces are drawn as points with the textures of the pack (the same reading of a model as
AetherionItems/tools/prop_preview.py).

  python propview.py <out dir> look x y z tx ty tz [fov]     one shot from a point at another -> shots/look.png
  python propview.py <out dir> set [name ...]                the named views of views.SHOTS -> shots/<name>_props.png

Not the game's renderer: no smooth light on the props, a prop under a roof or a tree is simply drawn darker.
Good enough to see that a lamp hangs where it should, that a sign is not in a wall and that a stall fits its
pitch. Needs what views.py needs (MC_CLIENT_JAR, the compiled caster).
"""
import json
import math
import os
import sys

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.normpath(os.path.join(HERE, "..", "..", "..", "AetherionItems", "tools")))

import views  # noqa: E402
import prop_preview as pp  # noqa: E402

PACK = pp.PACK
BIAS = 0.06                                         # a prop's face this far behind a block's face still shows
_models = {}
_codes = None


def codes():
    """(item, cmd) -> (folder, model name) for every prop the island uses."""
    global _codes
    if _codes is None:
        import decor
        _codes = {}
        for name, m in decor.WORLD.items():
            if isinstance(m, dict) and "cmd" in m:
                _codes[(decor.WORLD_ITEM, m["cmd"])] = ("world", name)
        for name, k in decor.KINDS.items():
            _codes[(decor.ITEM, k["cmd"])] = ("isle", name)
    return _codes


def load(folder, name):
    with open(os.path.join(PACK, "aetherion", "models", "item", folder, name + ".json"), encoding="utf-8") as f:
        m = json.load(f)
    if "parent" in m and "elements" not in m:
        parts = m["parent"].split(":")[-1].split("/")
        base = load(parts[-2], parts[-1])
        tex = dict(base["textures"])
        tex.update(m.get("textures", {}))
        return {"textures": tex, "elements": base["elements"]}
    return m


def points(folder, name, step):
    key = (folder, name, step)
    if key not in _models:
        old = pp.STEP
        pp.STEP = step
        try:
            p, c = pp.points(load(folder, name))
        finally:
            pp.STEP = old
        _models[key] = (p.astype(np.float32), np.clip(c, 0, 255).astype(np.float32))
    return _models[key]


def camera(cam, target):
    yaw, pitch = views.aim(*cam, *target)
    a, b = math.radians(yaw), math.radians(pitch)
    fwd = np.array([-math.sin(a) * math.cos(b), -math.sin(b), math.cos(a) * math.cos(b)])
    right = np.array([-math.cos(a), 0.0, -math.sin(a)])
    up = np.cross(right, fwd)
    if up[1] < 0:
        up = -up
    return yaw, pitch, fwd, right, up


def overlay(dump, img, depth, cam, target, fov, decor_path=None, reach=240.0):
    """Draws the props of decor.json into img (H, W, 3 uint8), behind what `depth` (H, W) says is nearer."""
    H, W = depth.shape
    doc = json.load(open(decor_path or os.path.join(os.path.dirname(os.path.abspath(dump)), "decor.json"),
                         encoding="utf-8"))
    meta = json.load(open(os.path.join(dump, "meta.json"), encoding="utf-8"))
    blocks = np.memmap(os.path.join(dump, "blocks.u16"), dtype=np.uint16, mode="r",
                       shape=(meta["sy"], meta["sz"], meta["sx"]))
    air = [i for i, s in enumerate(meta["palette"])
           if s.replace("minecraft:", "").split("[")[0] in ("air", "light", "barrier", "chain")]
    _, _, fwd, right, up = camera(cam, target)
    eye = np.array(cam, float)
    tanh, aspect = math.tan(math.radians(fov) / 2.0), W / float(H)
    table = codes()
    zbuf = (depth.astype(np.float32) + BIAS).ravel().copy()
    out = img.reshape(-1, 3)
    P_all, C_all, R_all = [], [], []
    drawn = 0
    for e in doc["props"]:
        mid = np.array([e["x"], e["y"] + e["lift"], e["z"]])
        rel = mid - eye
        zc = float(rel @ fwd)
        dist = float(np.linalg.norm(rel))
        if zc < -3.0 or dist > reach:
            continue
        if abs(float(rel @ right)) > (zc + 8.0) * tanh * aspect + 6.0 or abs(float(rel @ up)) > (zc + 8.0) * tanh + 8.0:
            continue
        spot = table.get((e["item"], e["cmd"]))
        if spot is None:
            continue
        s = e["scale"]
        px_per_block = (H / 2.0) / (max(zc, 1.0) * tanh)
        step = 0.25 if px_per_block * s / 16.0 * 0.5 > 1.0 else (0.5 if px_per_block * s / 16.0 > 1.0 else 1.0)
        p, c = points(spot[0], spot[1], step)
        q = (p - 8.0) / 16.0 * s
        a = math.radians(-e["yaw"])
        wx = e["x"] + q[:, 0] * math.cos(a) + q[:, 2] * math.sin(a)
        wz = e["z"] - q[:, 0] * math.sin(a) + q[:, 2] * math.cos(a)
        wy = e["y"] + e["lift"] + q[:, 1]
        # under a roof or a crown: darker
        cx, cy, cz = int(math.floor(e["x"])) - meta["x0"], int(math.floor(e["y"] + e["lift"])) - meta["y0"], \
            int(math.floor(e["z"])) - meta["z0"]
        shade = 0.92
        if 0 <= cx < meta["sx"] and 0 <= cz < meta["sz"] and 0 <= cy < meta["sy"] - 3:
            if not np.isin(np.asarray(blocks[cy + 2:min(meta["sy"], cy + 40), cz, cx]), air).all():
                shade = 0.6
        P_all.append(np.stack([wx, wy, wz], 1))
        C_all.append(c * shade)
        R_all.append(np.full(len(p), step / 16.0 * s, np.float32))
        drawn += 1
    for r in doc.get("ropes", []):                                       # mooring lines: the curve WorldDecor lays
        a3, b3 = np.array(r["from"], float), np.array(r["to"], float)
        if np.linalg.norm((a3 + b3) / 2.0 - eye) > reach:
            continue
        t = np.linspace(0.0, 1.0, int(np.linalg.norm(b3 - a3) * 24) + 2)[:, None]
        pts = a3 + (b3 - a3) * t
        pts[:, 1] -= r.get("sag", 0.3) * 4.0 * t[:, 0] * (1.0 - t[:, 0])
        P_all.append(pts)
        C_all.append(np.tile(np.array([[132.0, 108.0, 74.0]]), (len(pts), 1)))
        R_all.append(np.full(len(pts), 0.085 * r.get("thick", 1.0), np.float32))
    if not P_all:
        return 0
    Pw = np.concatenate(P_all) - eye
    C = np.concatenate(C_all)
    R = np.concatenate(R_all)
    zc = Pw @ fwd
    ok = zc > 0.15
    Pw, C, R, zc = Pw[ok], C[ok], R[ok], zc[ok]
    fx = ((Pw @ right) / (zc * tanh * aspect) + 1.0) * 0.5 * W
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
            inside = (x >= 0) & (x < W) & (y >= 0) & (y < H)
            idx = (y[inside] * W + x[inside])
            k = np.nonzero(sel)[0][inside]
            np.minimum.at(zbuf, idx, dist[k])
            jobs.append((idx, k))
    for idx, k in jobs:
        win = dist[k] <= zbuf[idx] + 1e-5
        out[idx[win]] = C[k[win]].astype(np.uint8)
    return drawn


def look(dump, out_png, cam, target, fov=80.0, W=1600, H=1000, decor_path=None, reach=240.0):
    from PIL import Image
    yaw, pitch = views.aim(*cam, *target)
    dpath = out_png + ".depth"
    os.environ["CAST_DEPTH"] = dpath
    try:
        views.shot(dump, out_png, cam[0], cam[1], cam[2], yaw, pitch, fov, W, H)
    finally:
        del os.environ["CAST_DEPTH"]
    depth = np.fromfile(dpath, dtype=np.float32).reshape(H, W)
    os.remove(dpath)
    img = np.array(Image.open(out_png).convert("RGB"))
    n = overlay(dump, img, depth, cam, target, fov, decor_path, reach)
    Image.fromarray(img, "RGB").save(out_png)
    return n


def main():
    dump = os.path.join(sys.argv[1], "dump")
    shots = os.path.join(sys.argv[1], "shots")
    os.makedirs(shots, exist_ok=True)
    cmd = sys.argv[2] if len(sys.argv) > 2 else "set"
    if cmd == "look":
        v = [float(t) for t in sys.argv[3:]]
        n = look(dump, os.path.join(shots, "look.png"), v[0:3], v[3:6], v[6] if len(v) > 6 else 80.0)
        print("look.png, %d props in sight" % n)
        return
    meta = json.load(open(os.path.join(dump, "meta.json"), encoding="utf-8"))
    for name in (sys.argv[3:] or list(views.SHOTS)):
        cam, target, fov = views.SHOTS[name]
        cam = (min(max(cam[0], meta["x0"] + 1), meta["x0"] + meta["sx"] - 2), cam[1],
               min(max(cam[2], meta["z0"] + 1), meta["z0"] + meta["sz"] - 2))
        n = look(dump, os.path.join(shots, name + "_props.png"), cam, target, fov)
        print("%s_props.png, %d props in sight" % (name, n))


if __name__ == "__main__":
    main()
