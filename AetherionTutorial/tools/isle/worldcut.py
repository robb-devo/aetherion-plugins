"""Cut a build out of a world save, for builds whose authors only offer a world download (2026-11-30).

  python worldcut.py <world .zip or folder> --map <out.png>                       where the build stands (top view)
  python worldcut.py <world .zip or folder> <out.nbt> x1 y1 z1 x2 y2 z2 [--ground N]

Reads 1.13+ region files (both chunk layouts) and writes the box as a vanilla structure .nbt (palette + blocks +
block entities, the world's own DataVersion), which builds.load() reads like any schematic. --ground N drops the
flat world's ground: every cell at or below y = N becomes nothing (the isle puts its own ground under a build).
"""
import gzip
import io
import math
import os
import struct
import sys
import zipfile
import zlib

import numpy as np

import nbt


def _open_world(src):
    """{relative region path: bytes} for every region/*.mca of the save (a zip or a folder), and level.dat."""
    files = {}
    level = None
    if os.path.isdir(src):
        for root, _dirs, names in os.walk(src):
            for n in names:
                p = os.path.join(root, n)
                rel = os.path.relpath(p, src).replace(os.sep, "/")
                if rel.split("/")[-2:-1] == ["region"] and n.endswith(".mca"):
                    files[rel] = open(p, "rb").read()
                elif n == "level.dat" and level is None:
                    level = open(p, "rb").read()
    else:
        z = zipfile.ZipFile(src)
        for n in z.namelist():
            parts = n.split("/")
            if len(parts) >= 2 and parts[-2] == "region" and n.endswith(".mca") and "DIM" not in n:
                files[n] = z.read(n)
            elif parts[-1] == "level.dat" and level is None:
                level = z.read(n)
    return files, level


def _chunks(data):
    if len(data) < 8192:
        return
    for i in range(1024):
        off = int.from_bytes(data[i * 4:i * 4 + 3], "big")
        if off == 0 or data[i * 4 + 3] == 0:
            continue
        start = off * 4096
        n = struct.unpack_from(">i", data, start)[0]
        comp = data[start + 4]
        raw = data[start + 5:start + 4 + n]
        buf = zlib.decompress(raw) if comp == 2 else gzip.decompress(raw) if comp == 1 else raw
        nlen = struct.unpack_from(">H", buf, 1)[0]
        root, _ = nbt._read(buf, 3 + nlen, buf[0])
        yield root


def _state(entry):
    e = nbt.plain(entry)
    name = e["Name"]
    props = e.get("Properties") or {}
    if props:
        return name + "[" + ",".join("%s=%s" % (k, props[k]) for k in sorted(props)) + "]"
    return name


def _indices(longs, n_pal, data_version, legacy_min=4):
    bits = max(legacy_min, math.ceil(math.log2(n_pal))) if n_pal > 1 else 0
    if bits == 0:
        return np.zeros(4096, np.int64)
    longs = np.asarray(longs, dtype=np.int64).astype(np.uint64)
    mask = np.uint64((1 << bits) - 1)
    if data_version >= 2527:              # 1.16+: values never span two longs
        per = 64 // bits
        idx = np.zeros(per * len(longs), np.int64)
        for k in range(per):
            idx[k::per] = ((longs >> np.uint64(k * bits)) & mask).astype(np.int64)
        return idx[:4096]
    pos = np.arange(4096, dtype=np.uint64) * np.uint64(bits)
    li = (pos >> np.uint64(6)).astype(np.int64)
    off = pos & np.uint64(63)
    lo = longs[li] >> off
    hi_i = np.minimum(li + 1, len(longs) - 1)
    spill = (off + np.uint64(bits)) > np.uint64(64)
    hi = np.where(spill, longs[hi_i] << ((np.uint64(64) - off) % np.uint64(64)), np.uint64(0))
    return ((lo | hi) & mask).astype(np.int64)


def read_world(src):
    """Every block of the save: (blocks {(cx, cz): (y0, array[y, z, x] of palette ids)}, palette, block entities,
    data version)."""
    files, level = _open_world(src)
    index = {}
    chunks = {}
    bents = {}
    dv_seen = 0
    for _rel, data in sorted(files.items()):
        for root in _chunks(data):
            r = root.v
            lv = r["Level"].v if "Level" in r else r
            dv = r["DataVersion"].v if "DataVersion" in r else 0
            dv_seen = max(dv_seen, dv)
            cx, cz = lv["xPos"].v, lv["zPos"].v
            secs = lv.get("sections") or lv.get("Sections")
            if secs is None:
                continue
            layers = {}
            for s in secs.v[1]:
                sv = s.v
                sy = sv["Y"].v
                if "block_states" in sv:
                    bs = sv["block_states"].v
                    pal = [_state(p) for p in bs["palette"].v[1]]
                    data_l = bs["data"].v if "data" in bs else []
                elif "Palette" in sv:
                    pal = [_state(p) for p in sv["Palette"].v[1]]
                    data_l = sv["BlockStates"].v if "BlockStates" in sv else []
                else:
                    continue
                if len(pal) == 1 and pal[0].endswith(":air"):
                    continue
                ids = np.array([index.setdefault(p, len(index)) for p in pal], np.int64)
                idx = _indices(data_l, len(pal), dv) if len(pal) > 1 else np.zeros(4096, np.int64)
                layers[sy] = ids[idx].reshape(16, 16, 16)          # [y, z, x]
            if layers:
                chunks[(cx, cz)] = layers
            bes = lv.get("block_entities") or lv.get("TileEntities")
            if bes is not None:
                for be in bes.v[1]:
                    b = be.v
                    bents[(b["x"].v, b["y"].v, b["z"].v)] = be
    palette = sorted(index, key=index.get)
    return chunks, palette, bents, dv_seen


def cut(chunks, palette, x1, y1, z1, x2, y2, z2, ground=None):
    sx, sy, sz = x2 - x1 + 1, y2 - y1 + 1, z2 - z1 + 1
    air = palette.index("minecraft:air") if "minecraft:air" in palette else len(palette)
    if air == len(palette):
        palette = palette + ["minecraft:air"]
    a = np.full((sx, sy, sz), air, np.int64)
    for (cx, cz), layers in chunks.items():
        bx, bz = cx * 16, cz * 16
        if bx + 15 < x1 or bx > x2 or bz + 15 < z1 or bz > z2:
            continue
        for secy, arr in layers.items():
            by = secy * 16
            if by + 15 < y1 or by > y2:
                continue
            for lx in range(16):
                x = bx + lx
                if not x1 <= x <= x2:
                    continue
                for lz in range(16):
                    z = bz + lz
                    if not z1 <= z <= z2:
                        continue
                    for ly in range(16):
                        y = by + ly
                        if y1 <= y <= y2:
                            a[x - x1, y - y1, z - z1] = arr[ly, lz, lx]
    if ground is not None and ground >= y1:
        a[:, :ground - y1 + 1, :] = air
    return a, palette


def write_structure(path, a, palette, bents, origin, data_version):
    sx, sy, sz = a.shape
    used = sorted(set(np.unique(a).tolist()))
    remap = {v: i for i, v in enumerate(used)}
    air_names = ("minecraft:air", "minecraft:cave_air", "minecraft:void_air")
    blocks = []
    x1, y1, z1 = origin
    for x in range(sx):
        for y in range(sy):
            for z in range(sz):
                v = int(a[x, y, z])
                if palette[v] in air_names:
                    continue
                d = {"pos": nbt.List(3, [nbt.Int(x), nbt.Int(y), nbt.Int(z)]), "state": nbt.Int(remap[v])}
                be = bents.get((x + x1, y + y1, z + z1))
                if be is not None:
                    d["nbt"] = nbt.Compound({k: t for k, t in be.v.items() if k not in ("x", "y", "z", "keepPacked")})
                blocks.append(nbt.Compound(d))
    pal_tags = [nbt.state_tag(palette[v]) for v in used]
    root = nbt.Compound({
        "DataVersion": nbt.Int(data_version or 3955),
        "size": nbt.List(3, [nbt.Int(sx), nbt.Int(sy), nbt.Int(sz)]),
        "palette": nbt.List(10, pal_tags),
        "blocks": nbt.List(10, blocks),
        "entities": nbt.List(10, []),
    })
    with open(path, "wb") as f:
        f.write(gzip.compress(nbt.dumps(root)))


def top_map(chunks, palette, out):
    """A top view of the save: the colour of the highest block that is not the flat ground, by chunk area."""
    from PIL import Image
    xs = [c[0] for c in chunks]
    zs = [c[1] for c in chunks]
    cx0, cz0 = min(xs), min(zs)
    W, H = (max(xs) - cx0 + 1) * 16, (max(zs) - cz0 + 1) * 16
    heights = np.full((H, W), -999, np.int32)
    names = np.array([p.split("[")[0].replace("minecraft:", "") for p in palette])
    is_air = np.isin(names, ["air", "cave_air", "void_air"])
    for (cx, cz), layers in chunks.items():
        for secy in sorted(layers):
            arr = layers[secy]
            for ly in range(16):
                solid = ~is_air[arr[ly]]
                zz, xx = np.nonzero(solid)
                heights[(cz - cz0) * 16 + zz, (cx - cx0) * 16 + xx] = secy * 16 + ly
    valid = heights > -999
    lo = np.percentile(heights[valid], 50)
    img = np.zeros((H, W, 3), np.uint8)
    rel = np.clip((heights - lo) / 30.0, 0, 1)
    img[..., 0] = (rel * 255).astype(np.uint8)
    img[..., 1] = (rel * 200).astype(np.uint8)
    img[..., 2] = 60
    img[~valid] = 0
    Image.fromarray(img).resize((W * 2, H * 2), Image.NEAREST).save(out)
    return cx0 * 16, cz0 * 16, W, H, int(lo)


def main():
    src = sys.argv[1]
    chunks, palette, bents, dv = read_world(src)
    if "--map" in sys.argv:
        out = sys.argv[sys.argv.index("--map") + 1]
        x0, z0, W, H, ground = top_map(chunks, palette, out)
        print("map %s: x %d..%d z %d..%d (2 px per block), ground about y %d, %d chunks, data version %d"
              % (out, x0, x0 + W - 1, z0, z0 + H - 1, ground, len(chunks), dv))
        return
    out = sys.argv[2]
    x1, y1, z1, x2, y2, z2 = (int(v) for v in sys.argv[3:9])
    ground = int(sys.argv[sys.argv.index("--ground") + 1]) if "--ground" in sys.argv else None
    a, pal = cut(chunks, palette, min(x1, x2), min(y1, y2), min(z1, z2), max(x1, x2), max(y1, y2), max(z1, z2),
                 ground)
    write_structure(out, a, pal, bents, (min(x1, x2), min(y1, y2), min(z1, z2)), dv)
    print("%s: %s blocks box, data version %d" % (out, a.shape, dv))


if __name__ == "__main__":
    main()
