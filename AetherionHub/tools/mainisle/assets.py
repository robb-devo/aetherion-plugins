"""Builds by other people that the island uses: loading (also the old numeric .schematic format), a look at them.

The files are not in the repository (docs/mainisland/builds/fetch.sh brings them to ASSETS, see BUILDS.md for every
build's author, page and licence). Every use is optional: a piece that is missing is skipped with a line in the log,
and the island stands without it.

  b = assets.load("ablage/largecog1.schematic")     a builds.Build (states already 1.21.1)
  python assets.py sheet <out.png> <file or folder> [...]      a contact sheet: the builds side by side, numbered
"""
import gzip
import json
import os
import sys

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
TOOLKIT = os.environ.get("ISLE_TOOLKIT") or os.path.normpath(
    os.path.join(HERE, "..", "..", "..", "AetherionTutorial", "tools", "isle"))
for p in (TOOLKIT, HERE):
    if p not in sys.path:
        sys.path.insert(0, p)

import builds  # noqa: E402
import nbt  # noqa: E402

ASSETS = os.environ.get("MAINISLE_ASSETS", "/mnt/project-files/mainisland/builds")
CACHE = os.environ.get("MAINISLE_CACHE") or os.path.normpath(os.path.join(HERE, "..", "..", "..", "build",
                                                                         "mainisle-cache"))
LEGACY_URL = ("https://raw.githubusercontent.com/EngineHub/WorldEdit/master/worldedit-core/src/main/resources/"
              "com/sk89q/worldedit/world/registry/legacy.json")
_legacy = None
_loaded = {}


def legacy_table():
    """Numeric id:data -> block state (WorldEdit's table, fetched once into the cache; it is not ours to commit)."""
    global _legacy
    if _legacy is None:
        path = os.path.join(CACHE, "legacy.json")
        if not os.path.isfile(path):
            import urllib.request
            os.makedirs(CACHE, exist_ok=True)
            urllib.request.urlretrieve(LEGACY_URL, path)
        _legacy = json.load(open(path, encoding="utf-8"))["blocks"]
    return _legacy


def _val(tag):
    return getattr(tag, "v", tag)


def _load_legacy(root, name):
    d = _val(root)
    w, h, l = int(_val(d["Width"])), int(_val(d["Height"])), int(_val(d["Length"]))
    blocks = np.frombuffer(bytes(_val(d["Blocks"])), dtype=np.uint8).astype(np.int32)
    data = np.frombuffer(bytes(_val(d["Data"])), dtype=np.uint8).astype(np.int32) & 15
    if "AddBlocks" in d:
        add = np.frombuffer(bytes(_val(d["AddBlocks"])), dtype=np.uint8).astype(np.int32)
        hi = np.zeros(blocks.size, dtype=np.int32)
        hi[0::2] = (add[:(blocks.size + 1) // 2] >> 4) & 15
        hi[1::2] = add[:blocks.size // 2] & 15
        blocks = blocks | (hi << 8)
    table = legacy_table()
    key = blocks * 16 + data
    uniq, inv = np.unique(key, return_inverse=True)
    palette, unknown = [], []
    for k in uniq.tolist():
        bid, dv = k >> 4, k & 15
        st = table.get("%d:%d" % (bid, dv)) or table.get("%d:0" % bid)
        if st is None:
            unknown.append("%d:%d" % (bid, dv))
            st = "minecraft:air"
        palette.append(builds.fix_state(st, unknown))
    ids = inv.reshape(h, l, w).transpose(2, 0, 1).astype(np.int32)        # [x, y, z]
    b = builds.Build(name, ids, palette, {}, 1343)
    b.unknown = unknown
    return b


def load(rel, member=None):
    """A build by its path under ASSETS (or an absolute path). Cached. None when the file is not there."""
    path = rel if os.path.isabs(rel) else os.path.join(ASSETS, rel)
    key = (path, member)
    if key in _loaded:
        return _loaded[key]
    b = None
    if os.path.isfile(path):
        if path.endswith(".schematic"):
            _, root = nbt.read(path)
            d = _val(root)
            b = _load_legacy(root, os.path.basename(path)) if "Blocks" in d and "Data" in d else builds.load(path, member)
        else:
            b = builds.load(path, member)
    _loaded[key] = b
    return b


def leaves_persistent(b):
    """Every leaf block keeps (no decay, whatever the file said)."""
    from world import props_of, canon, base_name
    for i, st in enumerate(b.palette):
        if base_name(st).endswith("_leaves"):
            p = props_of(st)
            p["persistent"] = "true"
            p["distance"] = "1"
            p.setdefault("waterlogged", "false")
            b.palette[i] = canon(st.split("[", 1)[0], p)
    return b


def sheet(out_png, paths, cols=8, gap=3, pitch=30.0, yaw=205.0):
    """The builds on one ground, in rows, as one picture. Prints the order (row by row, from the left)."""
    from world import World
    import views
    bs = []
    for p in paths:
        try:
            b = load(p)
        except Exception as e:           # a file we cannot read is news, not a crash
            print("cannot read", p, repr(e)[:120])
            continue
        if b is not None:
            b.trim()
            bs.append((p, b))
    if not bs:
        return None
    rows = [bs[i:i + cols] for i in range(0, len(bs), cols)]
    widths = [sum(b.size[0] + gap for _, b in r) for r in rows]
    depths = [max(b.size[2] for _, b in r) + gap for r in rows]
    sx = ((max(widths) + gap + 15) // 16) * 16
    sz = ((sum(depths) + gap + 15) // 16) * 16
    sy = ((max(b.size[1] for _, b in bs) + 2 + 15) // 16) * 16
    w = World(0, 0, sx, sz, 0, sy)
    w.fill(0, 0, 0, sx - 1, 0, sz - 1, "smooth_stone")
    z = gap
    n = 0
    for r, dp in zip(rows, depths):
        x = gap
        for p, b in r:
            builds.paste(w, b, x, 1, z, air=False)
            n += 1
            print("%3d  %-60s %s" % (n, os.path.relpath(p, ASSETS) if p.startswith(ASSETS) else p, b.size),
                  ("unknown: %s" % sorted(set(b.unknown))[:6]) if b.unknown else "")
            x += b.size[0] + gap
        z += dp
    dump = out_png + ".dump"
    w.dump(dump)
    span = max(sx, sz) * 1.05
    W = min(2400, max(1200, int(span * 9)))
    views.shot(dump, out_png, sx / 2.0, sy * 0.3, sz / 2.0, yaw, pitch, span, W, int(W * 0.66), mode=1)
    import shutil
    shutil.rmtree(dump, ignore_errors=True)
    return out_png


if __name__ == "__main__":
    if sys.argv[1] == "sheet":
        out = sys.argv[2]
        paths = []
        for a in sys.argv[3:]:
            if a.startswith("--"):
                continue
            a = a if os.path.isabs(a) else os.path.join(ASSETS, a)
            if os.path.isdir(a):
                for root, _, files in sorted(os.walk(a)):
                    paths += [os.path.join(root, f) for f in sorted(files)
                              if f.endswith((".schem", ".schematic", ".litematic", ".nbt"))]
            else:
                paths.append(a)
        cols = int(sys.argv[sys.argv.index("--cols") + 1]) if "--cols" in sys.argv else 8
        print(sheet(out, paths, cols))
