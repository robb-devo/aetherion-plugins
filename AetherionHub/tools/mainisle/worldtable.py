"""The highest block of every column of a world, as the table the wall map is painted from.

  python3 worldtable.py <dir that holds world/region> <out file> [<out dir of isle.py>]

<out file> is what AetherionItems/tools/gen_world_map.py reads (map_mmor.bin.gz): a json head with x0, x1, z0, z1
and the palette, then a uint16 palette index and an int16 height for every column, row by row; palette entry ""
is a column without a block. The box holds the main island with the four isles and the Veil Quay. With the
island's own out dir its roads are stamped in as "road" and "footpath" (fields.npz knows them; from above the
trees hide half of them), so the map can draw them.

The world it is run on for the wall map is the rehearsal's grafted copy (rehearse.py real ... keeps it in
<work dir>/grafted), later the live world's own survey. The table holds the bought isles from above: it is not
committed, the painted sheet is.
"""
import gzip
import json
import os
import struct
import sys

import numpy as np

import plan as P
import surveyload


def box_of_everything(pad=16):
    boxes = list(P.ISLE_BOXES.values()) + [(P.X0, P.Z0, P.X0 + P.SX - 1, P.Z0 + P.SZ - 1)]
    return (min(b[0] for b in boxes) - pad, min(b[1] for b in boxes) - pad,
            max(b[2] for b in boxes) + pad, max(b[3] for b in boxes) + pad)


def table(src, box=None, isle=None):
    """(x0, z0, palette names, index [z, x], height [z, x]) of the box, read from the region files under src."""
    ov = os.path.join(src, "overview")
    if not os.path.isfile(os.path.join(ov, "overview.npz")):
        surveyload.load(src, ov, want_dump=False)
    d = np.load(os.path.join(ov, "overview.npz"))
    names = json.load(open(os.path.join(ov, "overview.json"), encoding="utf-8"))["palette"]
    top, topid, ox, oz = d["top"], d["topid"], int(d["ox"]), int(d["oz"])
    x0, z0, x1, z1 = box or box_of_everything()
    h, w = z1 - z0 + 1, x1 - x0 + 1
    idx = np.zeros((h, w), np.uint16)
    ys = np.zeros((h, w), np.int16)
    ax0, az0 = max(x0, ox), max(z0, oz)
    ax1, az1 = min(x1, ox + top.shape[1] - 1), min(z1, oz + top.shape[0] - 1)
    t = top[az0 - oz:az1 - oz + 1, ax0 - ox:ax1 - ox + 1]
    i = topid[az0 - oz:az1 - oz + 1, ax0 - ox:ax1 - ox + 1].astype(np.int64) + 1     # 0 = no block
    i[t <= -999] = 0
    idx[az0 - z0:az1 - z0 + 1, ax0 - x0:ax1 - x0 + 1] = i
    ys[az0 - z0:az1 - z0 + 1, ax0 - x0:ax1 - x0 + 1] = np.where(t > -999, t, 0)
    short = [""] + [n.split("[")[0].replace("minecraft:", "") for n in names]
    pal, at = [], {}
    for n in short + ["road", "footpath"]:                              # one entry a block, whatever its state
        at.setdefault(n, len(at))
        if len(pal) < len(at):
            pal.append(n)
    idx = np.array([at[n] for n in short], np.uint16)[idx]
    if isle:
        import land
        use = np.load(os.path.join(isle, "fields.npz"))["use"]
        for name, codes in (("road", (land.ROAD, land.STREET, land.RUINROAD, land.BRIDGE)), ("footpath", (land.PATH,))):
            zz, xx = np.nonzero(np.isin(use, codes))
            zz, xx = zz + P.Z0 - z0, xx + P.X0 - x0
            ok = (zz >= 0) & (zz < h) & (xx >= 0) & (xx < w)
            idx[zz[ok], xx[ok]] = at[name]
    return x0, z0, pal, idx, ys


def write(path, x0, z0, pal, idx, ys):
    head = json.dumps({"x0": x0, "x1": x0 + idx.shape[1] - 1, "z0": z0, "z1": z0 + idx.shape[0] - 1,
                       "palette": pal}).encode()
    with gzip.open(path, "wb") as fh:
        fh.write(struct.pack("<I", len(head)))
        fh.write(head)
        fh.write(idx.astype("<u2").tobytes())
        fh.write(ys.astype("<i2").tobytes())


if __name__ == "__main__":
    a = sys.argv[1:]
    if len(a) not in (2, 3):
        raise SystemExit(__doc__)
    t = table(a[0], isle=a[2] if len(a) == 3 else None)
    write(a[1], *t)
    print("table: x %d..%d, z %d..%d, %d kinds of block, %d columns with one" % (
        t[0], t[0] + t[3].shape[1] - 1, t[1], t[1] + t[3].shape[0] - 1, len(t[2]) - 1, int((t[3] != 0).sum())))
