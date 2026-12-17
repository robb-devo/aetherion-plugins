"""Read the surveyed copy of mmo-r's main world (docs/mainisland/survey) into arrays the analysis and the graft
rehearsal work on.

  python surveyload.py <survey dir> <out dir>

Writes <out>/overview.npz (top height, top block, lowest block for every column of every surveyed region) and
<out>/dump (blocks.u16 + meta.json of the old main island's box, for the renderer). Nothing this writes may be
committed: it is the bought map (docs/mainisland/survey/README.md).
"""
import json
import os
import sys
import time

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
TOOLKIT = os.environ.get("ISLE_TOOLKIT") or os.path.normpath(
    os.path.join(HERE, "..", "..", "..", "AetherionTutorial", "tools", "isle"))
sys.path.insert(0, TOOLKIT)

import worldcut  # noqa: E402

AIRS = ("minecraft:air", "minecraft:cave_air", "minecraft:void_air")
# the old main island's box (chunk-aligned), all of its height
BX0, BZ0, BSX, BSZ = -576, -656, 1088, 1072
BY0, BSY = -64, 336


def load(survey, out, box=(BX0, BZ0, BSX, BSZ, BY0, BSY), want_dump=True):
    x0, z0, sx, sz, y0, sy = box
    region = os.path.join(survey, "world", "region")
    names = sorted(n for n in os.listdir(region) if n.endswith(".mca"))
    rxs = [int(n.split(".")[1]) for n in names]
    rzs = [int(n.split(".")[2]) for n in names]
    ox, oz = min(rxs) * 512, min(rzs) * 512
    w, h = (max(rxs) - min(rxs) + 1) * 512, (max(rzs) - min(rzs) + 1) * 512
    top = np.full((h, w), -999, np.int16)
    low = np.full((h, w), 999, np.int16)
    topid = np.zeros((h, w), np.uint16)
    palette = ["minecraft:air"]
    index = {a: 0 for a in AIRS}
    blocks = np.zeros((sy, sz, sx), np.uint16) if want_dump else None
    bents = []
    dv = 0
    t0 = time.time()
    for n in names:
        data = open(os.path.join(region, n), "rb").read()
        nch = 0
        for root in worldcut._chunks(data):
            r = root.v
            if "sections" not in r:
                continue
            dv = max(dv, r["DataVersion"].v)
            cx, cz = r["xPos"].v, r["zPos"].v
            col = {}
            for s in r["sections"].v[1]:
                sv = s.v
                if "block_states" not in sv:
                    continue
                bs = sv["block_states"].v
                pal = [worldcut._state(p) for p in bs["palette"].v[1]]
                if len(pal) == 1 and pal[0] in AIRS:
                    continue
                ids = []
                for p in pal:
                    i = index.get(p)
                    if i is None:
                        i = len(palette)
                        palette.append(p)
                        index[p] = i
                    ids.append(i)
                ids = np.array(ids, np.uint16)
                idx = worldcut._indices(bs["data"].v if "data" in bs else [], len(pal), dv) \
                    if len(pal) > 1 else np.zeros(4096, np.int64)
                col[sv["Y"].v] = ids[idx].reshape(16, 16, 16)
            if not col:
                continue
            nch += 1
            ys = sorted(col)
            stack = np.zeros(((ys[-1] - ys[0] + 1) * 16, 16, 16), np.uint16)
            for yy in ys:
                stack[(yy - ys[0]) * 16:(yy - ys[0] + 1) * 16] = col[yy]
            solid = stack != 0
            anyc = solid.any(axis=0)
            if not anyc.any():
                continue
            t = stack.shape[0] - 1 - np.argmax(solid[::-1], axis=0)
            b = np.argmax(solid, axis=0)
            px, pz = cx * 16 - ox, cz * 16 - oz
            zz, xx = np.nonzero(anyc)
            top[pz + zz, px + xx] = (t[zz, xx] + ys[0] * 16).astype(np.int16)
            low[pz + zz, px + xx] = (b[zz, xx] + ys[0] * 16).astype(np.int16)
            topid[pz + zz, px + xx] = stack[t[zz, xx], zz, xx]
            if want_dump:
                bx, bz = cx * 16 - x0, cz * 16 - z0
                if 0 <= bx < sx and 0 <= bz < sz:
                    for yy in ys:
                        by = yy * 16 - y0
                        if 0 <= by < sy:
                            blocks[by:by + 16, bz:bz + 16, bx:bx + 16] = col[yy]
                        elif col[yy].any():
                            print("  blocks outside the dump's height in chunk", cx, cz, "section", yy)
                    bes = r.get("block_entities")
                    if bes is not None:
                        for be in bes.v[1]:
                            bb = be.v
                            bents.append((bb["x"].v, bb["y"].v, bb["z"].v, bb["id"].v))
        print("%s: %d chunks with blocks (%.0f s)" % (n, nch, time.time() - t0), flush=True)
    os.makedirs(out, exist_ok=True)
    np.savez_compressed(os.path.join(out, "overview.npz"), top=top, low=low, topid=topid, ox=ox, oz=oz)
    json.dump({"palette": palette, "ox": ox, "oz": oz, "dv": dv, "block_entities": bents},
              open(os.path.join(out, "overview.json"), "w"))
    if want_dump:
        d = os.path.join(out, "dump")
        os.makedirs(d, exist_ok=True)
        blocks.tofile(os.path.join(d, "blocks.u16"))
        json.dump({"x0": x0, "y0": y0, "z0": z0, "sx": sx, "sy": sy, "sz": sz, "palette": palette, "marks": {},
                   "props": []}, open(os.path.join(d, "meta.json"), "w"))
    return top, low, topid, palette


if __name__ == "__main__":
    load(sys.argv[1], sys.argv[2])
