"""Read a 1.18+ world (region/*.mca) into the generator's voxel volume (round 5: edit the live hub, do not rebuild it).

  load_world(region_dir, vol)    fills vol.a / vol.pal with the blocks inside the volume's bounds
  block_entities(region_dir)     {(x, y, z): raw nbt dict} of every block entity (for looking, not for export)

Block states come out the way the generators write them: no namespace, properties sorted by name, e.g.
``grass_block[snowy=false]``.
"""
import gzip
import math
import os
import struct
import zlib

import numpy as np

from schemread import _read


def _chunks(path):
    with open(path, "rb") as f:
        data = f.read()
    if len(data) < 8192:
        return
    for i in range(1024):
        off = int.from_bytes(data[i * 4:i * 4 + 3], "big")
        cnt = data[i * 4 + 3]
        if off == 0 or cnt == 0:
            continue
        start = off * 4096
        n = struct.unpack_from(">i", data, start)[0]
        comp = data[start + 4]
        raw = data[start + 5:start + 4 + n]
        if comp == 2:
            buf = zlib.decompress(raw)
        elif comp == 1:
            buf = gzip.decompress(raw)
        elif comp == 3:
            buf = raw
        else:
            raise ValueError("chunk compression %d in %s" % (comp, path))
        nlen = struct.unpack_from(">H", buf, 1)[0]
        root, _ = _read(buf, 3 + nlen, buf[0])
        yield root


def state_name(entry):
    name = entry["Name"]
    if name.startswith("minecraft:"):
        name = name[10:]
    props = entry.get("Properties")
    if props:
        name += "[" + ",".join("%s=%s" % (k, props[k]) for k in sorted(props)) + "]"
    return name


def load_world(region_dir, vol, x0, y0, z0):
    """vol.a is indexed [x - x0, y - y0, z - z0]; cells outside the array are skipped."""
    sx, sy, sz = vol.a.shape
    count = 0
    for fn in sorted(os.listdir(region_dir)):
        if not fn.endswith(".mca"):
            continue
        for root in _chunks(os.path.join(region_dir, fn)):
            cx, cz = root["xPos"], root["zPos"]
            bx, bz = cx * 16, cz * 16
            if bx + 15 < x0 or bx >= x0 + sx or bz + 15 < z0 or bz >= z0 + sz:
                continue
            if root.get("Status", "minecraft:full") not in ("minecraft:full", "full"):
                continue
            for sec in root.get("sections", []):
                by = sec["Y"] * 16
                if by + 15 < y0 or by >= y0 + sy:
                    continue
                bs = sec.get("block_states")
                if not bs:
                    continue
                pal = [state_name(e) for e in bs["palette"]]
                if len(pal) == 1:
                    if pal[0] == "air":
                        continue
                    idx = np.zeros(4096, np.int32)
                else:
                    bits = max(4, math.ceil(math.log2(len(pal))))
                    per = 64 // bits
                    longs = np.array(bs["data"], dtype=np.int64).astype(np.uint64)
                    mask = np.uint64((1 << bits) - 1)
                    idx = np.zeros(per * len(longs), np.int32)
                    for k in range(per):
                        idx[k::per] = ((longs >> np.uint64(k * bits)) & mask).astype(np.int32)
                    idx = idx[:4096]
                ids = np.array([vol.p(s) for s in pal], np.int32)[idx].reshape(16, 16, 16)   # [y, z, x]
                blk = np.transpose(ids, (2, 0, 1))                                              # -> [x, y, z]
                ax0, ay0, az0 = bx - x0, by - y0, bz - z0
                xs = slice(max(ax0, 0), min(ax0 + 16, sx))
                ys = slice(max(ay0, 0), min(ay0 + 16, sy))
                zs = slice(max(az0, 0), min(az0 + 16, sz))
                if xs.start >= xs.stop or ys.start >= ys.stop or zs.start >= zs.stop:
                    continue
                vol.a[xs, ys, zs] = blk[xs.start - ax0:xs.stop - ax0, ys.start - ay0:ys.stop - ay0,
                                        zs.start - az0:zs.stop - az0]
                count += 1
    return count


def block_entities(region_dir):
    out = {}
    for fn in sorted(os.listdir(region_dir)):
        if not fn.endswith(".mca"):
            continue
        for root in _chunks(os.path.join(region_dir, fn)):
            for be in root.get("block_entities", []):
                out[(be["x"], be["y"], be["z"])] = be
    return out
