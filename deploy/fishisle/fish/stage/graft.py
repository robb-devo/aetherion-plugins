"""Graft the staged Fishing Isle (Skywater) into the live main world, in place. Runs on the server host, server stopped.

A copy of the Farming Isle's graft.py (2026-12-12, round farmisle): the code is the same, only the stage it accepts
is the Fishing Isle's (manifest "isle": "fishing"). The Farming text below holds for this isle too.


  python3 graft.py --world <world folder> --stage <stage folder> --backup <backup folder>            (dry run)
  python3 graft.py --world <world folder> --stage <stage folder> --backup <backup folder> --apply
  python3 graft.py --world <world folder> --backup <backup folder> --rollback
  python3 graft.py ... --cut <y>        cut lower than the manifest says (never higher than the isle's lowest block)

The Farming Isle hangs in the sky over the mainland, so its chunks are not replaced whole (that is what the Mining
Isle's swap.py does). Inside the isle's chunks, and nothing else:
  region/     below the cut height the live chunk stays block for block (the mainland, its block entities and
              ticks); from the cut up the stage's sections replace everything (the old isle goes, air where the new
              one has nothing). Light and height maps are left to the server (isLightOn 0, as in a fresh export).
              Every other chunk of the file is carried over byte for byte.
  entities/   entities at or above the cut are dropped (old displays, armour stands, frames); those below stay
  poi/        points of interest at or above the cut are dropped
  decor.json  props and seats inside the isle's box at or above the cut are replaced by the stage's; others stay

The dry run changes nothing and prints, besides the counts, how many live blocks lie on each height round the cut:
the mainland's top and the old isle's underside must show a gap with the cut inside it. If they do not, stop.
It refuses a chunk it cannot graft safely (not there, not fully generated, another data version, a compression it
does not read) instead of guessing.

Every file it changes is copied to the backup folder first; --rollback copies them back. Standard library only.
Needs the Mining Isle's swap.py beside it (region files, backup, rollback are the same code); export.py copies both
into the stage.
"""
import argparse
import gzip
import json
import os
import struct
import sys
import time
import zlib

HERE = os.path.dirname(os.path.abspath(__file__))
for _p in (HERE, os.path.normpath(os.path.join(HERE, "..", "..", "..", "AetherionMining", "tools", "isle"))):
    if os.path.isfile(os.path.join(_p, "swap.py")):
        sys.path.append(_p)                 # at the end: the Mining Isle's folder has a town.py and works.py too
        break
import swap  # noqa: E402

AIR = (b"minecraft:air", b"minecraft:cave_air", b"minecraft:void_air")


# --- NBT, exact both ways: a tag is [type, value]; compound = dict (bytes name -> tag), list = [type, [values]],
#     strings, floats and arrays stay raw bytes

def _read(b, p, t):
    if t == 1:
        return b[p:p + 1], p + 1
    if t == 2:
        return b[p:p + 2], p + 2
    if t in (3, 5):
        return b[p:p + 4], p + 4
    if t in (4, 6):
        return b[p:p + 8], p + 8
    if t == 7:
        n = struct.unpack_from(">i", b, p)[0]
        return b[p + 4:p + 4 + n], p + 4 + n
    if t == 8:
        n = struct.unpack_from(">H", b, p)[0]
        return b[p + 2:p + 2 + n], p + 2 + n
    if t == 9:
        et = b[p]
        n = struct.unpack_from(">i", b, p + 1)[0]
        p += 5
        items = []
        for _ in range(n):
            v, p = _read(b, p, et)
            items.append(v)
        return [et, items], p
    if t == 10:
        d = {}
        while True:
            ct = b[p]
            p += 1
            if ct == 0:
                return d, p
            n = struct.unpack_from(">H", b, p)[0]
            name = b[p + 2:p + 2 + n]
            v, p = _read(b, p + 2 + n, ct)
            d[name] = [ct, v]
    if t in (11, 12):
        n = struct.unpack_from(">i", b, p)[0]
        size = n * (4 if t == 11 else 8)
        return b[p + 4:p + 4 + size], p + 4 + size
    raise ValueError("nbt tag type %d" % t)


def _write(out, t, v):
    if t in (1, 2, 3, 4, 5, 6):
        out.append(v)
    elif t == 7:
        out.append(struct.pack(">i", len(v)))
        out.append(v)
    elif t == 8:
        out.append(struct.pack(">H", len(v)))
        out.append(v)
    elif t == 9:
        out.append(bytes([v[0]]) + struct.pack(">i", len(v[1])))
        for item in v[1]:
            _write(out, v[0], item)
    elif t == 10:
        for name, (ct, cv) in v.items():
            out.append(bytes([ct]) + struct.pack(">H", len(name)) + name)
            _write(out, ct, cv)
        out.append(b"\x00")
    elif t in (11, 12):
        out.append(struct.pack(">i", len(v) // (4 if t == 11 else 8)))
        out.append(v)


def load(raw):
    """Root compound of a chunk as stored in a region file (length, compression byte, data)."""
    kind, data = raw[4], raw[5:]
    if kind == 2:
        data = zlib.decompress(data)
    elif kind == 1:
        data = gzip.decompress(data)
    elif kind != 3:
        raise ValueError("compression %d is not read here" % kind)
    n = struct.unpack_from(">H", data, 1)[0]
    return _read(data, 3 + n, 10)[0]


def store(root):
    out = [b"\x0a\x00\x00"]
    _write(out, 10, root)
    body = zlib.compress(b"".join(out), 6)
    return struct.pack(">I", len(body) + 1) + b"\x02" + body


def i32(v):
    return struct.unpack(">i", v)[0]


# --- sections

def section_y(sec):
    return struct.unpack(">b", sec[b"Y"][1])[0]


def indices(sec):
    """(palette, 4096 palette indices in y z x order) of a section's blocks."""
    bs = sec[b"block_states"][1]
    pal = bs[b"palette"][1][1]
    if b"data" not in bs:
        return pal, [0] * 4096
    raw = bs[b"data"][1]
    bits = max(4, (len(pal) - 1).bit_length())
    per, mask = 64 // bits, (1 << bits) - 1
    out = []
    for v in struct.unpack(">%dQ" % (len(raw) // 8), raw):
        for _ in range(per):
            out.append(v & mask)
            v >>= bits
    return pal, out[:4096]


def air_at(pal):
    return [p[b"Name"][1] in AIR for p in pal]


def key(state):
    out = []
    _write(out, 10, state)
    return b"".join(out)


def blocks_tag(pal, idx):
    """A block_states compound from a palette and 4096 indices; only the states in use are kept."""
    used = sorted(set(idx))
    if len(used) == 1:
        return {b"palette": [9, [10, [pal[used[0]]]]]}
    remap = {old: new for new, old in enumerate(used)}
    bits = max(4, (len(used) - 1).bit_length())
    per = 64 // bits
    longs = []
    for a in range(0, 4096, per):
        v = 0
        for k, i in enumerate(idx[a:a + per]):
            v |= remap[i] << (k * bits)
        longs.append(v)
    return {b"palette": [9, [10, [pal[i] for i in used]]], b"data": [12, struct.pack(">%dQ" % len(longs), *longs)]}


def air_section(y, biomes):
    sec = {b"Y": [1, struct.pack(">b", y)],
           b"block_states": [10, {b"palette": [9, [10, [{b"Name": [8, b"minecraft:air"]}]]]}]}
    if biomes is not None:
        sec[b"biomes"] = biomes
    return sec


def mixed(live, staged, layers):
    """One section: its lowest `layers` layers from the live section, the rest from the staged one."""
    lp, li = indices(live)
    sp, si = indices(staged) if staged is not None else ([{b"Name": [8, b"minecraft:air"]}], [0] * 4096)
    pal, seen = [], {}

    def to(p):
        k = key(p)
        if k not in seen:
            seen[k] = len(pal)
            pal.append(p)
        return seen[k]
    lmap, smap = [to(p) for p in lp], [to(p) for p in sp]
    n = layers * 256
    idx = [lmap[i] for i in li[:n]] + [smap[i] for i in si[n:]]
    out = dict(live)
    out.pop(b"SkyLight", None)
    out.pop(b"BlockLight", None)
    out[b"block_states"] = [10, blocks_tag(pal, idx)]
    return out


def graft(live_raw, staged_raw, cut, data_version=None):
    """The live chunk with everything from `cut` up replaced by the staged chunk. Raises ValueError if unsafe."""
    live, staged = load(live_raw), load(staged_raw)
    if live.get(b"Status", [8, b""])[1] != b"minecraft:full":
        raise ValueError("not fully generated (%s)" % live.get(b"Status", [8, b"?"])[1].decode())
    lv, sv = i32(live[b"DataVersion"][1]), i32(staged[b"DataVersion"][1])
    if lv != sv or (data_version is not None and lv != data_version):
        raise ValueError("data version %d, the stage is %d" % (lv, sv))
    ls = {section_y(s): s for s in live[b"sections"][1][1]}
    ss = {section_y(s): s for s in staged[b"sections"][1][1]}
    out = []
    for y in sorted(set(ls) | set(ss)):
        low = y * 16
        if low + 15 < cut:
            if y in ls:
                out.append(ls[y])
        elif low >= cut:
            if y in ss:
                out.append(ss[y])
            elif y in ls:
                out.append(air_section(y, ls[y].get(b"biomes")))
        elif y in ls:
            out.append(mixed(ls[y], ss.get(y), cut - low))
        elif y in ss:
            out.append(ss[y])
    new = dict(live)
    new[b"sections"] = [9, [10, out]]

    def below(tag):
        return i32(tag[b"y"][1]) < cut
    bes = [t for t in live.get(b"block_entities", [9, [10, []]])[1][1] if below(t)]
    new[b"block_entities"] = [9, [10, bes + staged.get(b"block_entities", [9, [10, []]])[1][1]]]
    for ticks in (b"block_ticks", b"fluid_ticks"):
        if ticks in live:
            new[ticks] = [9, [10, [t for t in live[ticks][1][1] if below(t)]]]
    new[b"Heightmaps"] = [10, {}]
    new[b"isLightOn"] = [1, b"\x00"]
    return store(new)


def layer_counts(raw, y1, y2, counts):
    """Add the chunk's solid blocks per height (y1..y2) to counts."""
    for sec in load(raw)[b"sections"][1][1]:
        y = section_y(sec) * 16
        if y + 15 < y1 or y > y2 or b"block_states" not in sec:
            continue
        pal, idx = indices(sec)
        air = air_at(pal)
        if all(air):
            continue
        for k in range(16):
            if y1 <= y + k <= y2:
                counts[y + k] = counts.get(y + k, 0) + sum(1 for i in idx[k * 256:k * 256 + 256] if not air[i])


def entities_below(raw, cut):
    """(chunk without the entities at or above the cut, how many went) or (None, 0) if nothing changes."""
    root = load(raw)
    tag = root.get(b"Entities")
    if not tag:
        return None, 0
    keep = [e for e in tag[1][1] if struct.unpack(">d", e[b"Pos"][1][1][1])[0] < cut]
    gone = len(tag[1][1]) - len(keep)
    if not gone:
        return None, 0
    root[b"Entities"] = [9, [10 if keep else tag[1][0], keep]]
    return store(root), gone


def poi_below(raw, cut):
    root = load(raw)
    tag = root.get(b"Sections")
    if not tag:
        return None, 0
    gone = 0
    for name in list(tag[1]):
        sec = tag[1][name][1]
        recs = sec.get(b"Records")
        if not recs:
            continue
        keep = [r for r in recs[1][1] if struct.unpack(">3i", r[b"pos"][1])[1] < cut]
        gone += len(recs[1][1]) - len(keep)
        if keep:
            sec[b"Records"] = [9, [10, keep]]
        elif len(keep) != len(recs[1][1]):
            del tag[1][name]
    return (store(root), gone) if gone else (None, 0)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--world", required=True)
    ap.add_argument("--stage")
    ap.add_argument("--backup", required=True)
    ap.add_argument("--cut", type=int)
    ap.add_argument("--apply", action="store_true")
    ap.add_argument("--rollback", action="store_true")
    ap.add_argument("--even-if-running", action="store_true")
    a = ap.parse_args()
    if not os.path.isfile(os.path.join(a.world, "level.dat")):
        sys.exit("not a world folder (no level.dat): " + a.world)
    if (a.apply or a.rollback) and swap.server_running(a.world) and not a.even_if_running:
        sys.exit("a server seems to be running on this world: stop it first")
    if a.rollback:
        swap.rollback(a.world, a.backup)
        return
    if not a.stage:
        sys.exit("--stage is needed")
    manifest = json.load(open(os.path.join(a.stage, "manifest.json")))
    if manifest.get("isle") not in ("farming", "fishing") or "cut" not in manifest:
        sys.exit("this stage is not a sky isle's (no cut height): use the Mining Isle's swap.py for whole chunks")
    cut = manifest["cut"] if a.cut is None else a.cut
    if cut > manifest["blocks"]["y"][0]:
        sys.exit("the cut (%d) is above the isle's lowest block (%d)" % (cut, manifest["blocks"]["y"][0]))
    (cx1, cx2), (cz1, cz2) = manifest["chunks"]["x"], manifest["chunks"]["z"]
    mine = {(cx, cz) for cx in range(cx1, cx2 + 1) for cz in range(cz1, cz2 + 1)}
    log, bad, layers = [], [], {}
    now = int(time.time())
    work = []
    # first pass: graft everything in memory, change nothing. Only a clean pass may write.
    for name in manifest["regions"]:
        rx, rz = swap.region_of(name)
        staged = swap.read_region(os.path.join(a.stage, "region", name))
        if not {(rx * 32 + lx, rz * 32 + lz) for (lx, lz) in staged} <= mine:
            sys.exit("stage file %s holds chunks outside the manifest" % name)
        live_path = os.path.join(a.world, "region", name)
        live = swap.read_region(live_path) if os.path.isfile(live_path) else {}
        merged = dict(live)
        done = 0
        for k, (raw, _) in sorted(staged.items()):
            at = "chunk %d %d" % (rx * 32 + k[0], rz * 32 + k[1])
            if k not in live:
                bad.append(at + ": not in the live world")
                continue
            try:
                merged[k] = (graft(live[k][0], raw, cut, manifest["needs"].get("data_version")), now)
                if not a.apply:
                    layer_counts(live[k][0], cut - 12, cut + 24, layers)
                done += 1
            except (ValueError, KeyError, struct.error, zlib.error) as e:
                bad.append("%s: %s" % (at, e))
        log.append("region/%s: %d chunks in the file, %d grafted from y %d up, %d untouched" % (
            name, len(live), done, cut, len(live) - done))
        work.append((os.path.join("region", name), merged))
        for side, fn in (("entities", entities_below), ("poi", poi_below)):
            path = os.path.join(a.world, side, name)
            if not os.path.isfile(path):
                continue
            chunks = swap.read_region(path)
            changed, gone = 0, 0
            for k in list(chunks):
                if (rx * 32 + k[0], rz * 32 + k[1]) not in mine:
                    continue
                try:
                    raw, n = fn(chunks[k][0], cut)
                except (ValueError, KeyError, struct.error, zlib.error) as e:
                    bad.append("%s/%s chunk %d %d: %s" % (side, name, rx * 32 + k[0], rz * 32 + k[1], e))
                    continue
                if raw is not None:
                    chunks[k] = (raw, chunks[k][1])
                    changed, gone = changed + 1, gone + n
            log.append("%s/%s: %d entries at or above y %d dropped in %d chunks" % (side, name, gone, cut, changed))
            if changed:
                work.append((os.path.join(side, name), chunks))
    # props and seats: the isle's replace what lies inside its box at or above the cut
    (x1, x2), (z1, z2) = manifest["blocks"]["x"], manifest["blocks"]["z"]
    staged_doc = json.load(open(os.path.join(a.stage, "decor.json")))
    decor_path = os.path.join(a.world, "decor.json")
    doc = json.load(open(decor_path)) if os.path.isfile(decor_path) else {}

    def old_isle(p):
        return x1 <= p["x"] <= x2 + 1 and z1 <= p["z"] <= z2 + 1 and p["y"] >= cut
    out = dict(doc)
    for what in ("props", "seats"):
        old = doc.get(what, [])
        stay = [p for p in old if not old_isle(p)]
        fresh = staged_doc.get(what, [])
        if old or fresh:
            log.append("decor.json: %d %s kept, %d of the old isle dropped, %d new" % (
                len(stay), what, len(old) - len(stay), len(fresh)))
        if stay or fresh or what == "props":
            out[what] = stay + fresh
        else:
            out.pop(what, None)
    print("\n".join(log))
    if not a.apply:
        print("live blocks per height round the cut (y: blocks), the gap must hold the cut at y %d:" % cut)
        print("  " + "  ".join("%d: %d" % (y, layers.get(y, 0)) for y in range(cut - 12, cut + 25)))
        below = [y for y in range(cut - 12, cut) if layers.get(y, 0)]
        print("  highest live block below the cut: %s; first live block from the cut up: %s" % (
            max(below) if below else "none in this range",
            next((y for y in range(cut, cut + 25) if layers.get(y, 0)), "none in this range")))
    if bad:
        print("\n".join(bad[:40]))
        sys.exit("%d chunks cannot be grafted: nothing was changed" % len(bad))
    if not a.apply:
        print("dry run: nothing was changed (add --apply)")
        return
    for rel, chunks in work:
        swap.keep(a.backup, a.world, rel, log)
        swap.write_region(os.path.join(a.world, rel), chunks)
    swap.keep(a.backup, a.world, "decor.json", log)
    tmp = decor_path + ".swap-tmp"
    with open(tmp, "w", encoding="utf-8") as fh:
        json.dump(out, fh, indent=1)
    swap.like(tmp, decor_path if os.path.isfile(decor_path) else a.world)
    os.replace(tmp, decor_path)
    print("APPLIED: %d files written, backup in %s" % (len(work) + 1, a.backup))


if __name__ == "__main__":
    main()
