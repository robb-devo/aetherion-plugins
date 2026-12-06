#!/usr/bin/env python3
"""Read-only survey 7 (2026-12-06, Robb's fourth run): where NPCs stand, the blocks round a few of them, the two
mooring ropes on Morningbell, a top-down table of mmo-r's main world for a wall map. Plain Python 3, no packages.
Changes nothing.

  survey7.py <mmor|mmot> <server dir> <out dir>
"""
import gzip
import time
import json
import os
import re
import struct
import sys
import zlib

AIR = {"minecraft:air", "minecraft:cave_air", "minecraft:void_air"}
ALPHA = ".0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz+*#%&=?!<>/~^"


def read(buf, pos, t):
    if t == 1:
        return struct.unpack_from(">b", buf, pos)[0], pos + 1
    if t == 2:
        return struct.unpack_from(">h", buf, pos)[0], pos + 2
    if t == 3:
        return struct.unpack_from(">i", buf, pos)[0], pos + 4
    if t == 4:
        return struct.unpack_from(">q", buf, pos)[0], pos + 8
    if t == 5:
        return struct.unpack_from(">f", buf, pos)[0], pos + 4
    if t == 6:
        return struct.unpack_from(">d", buf, pos)[0], pos + 8
    if t == 7:
        n = struct.unpack_from(">i", buf, pos)[0]
        return None, pos + 4 + n
    if t == 8:
        n = struct.unpack_from(">H", buf, pos)[0]
        return buf[pos + 2:pos + 2 + n].decode("utf-8", "replace"), pos + 2 + n
    if t == 9:
        et = buf[pos]
        n = struct.unpack_from(">i", buf, pos + 1)[0]
        pos += 5
        out = []
        for _ in range(n):
            v, pos = read(buf, pos, et)
            out.append(v)
        return out, pos
    if t == 10:
        d = {}
        while True:
            tt = buf[pos]
            pos += 1
            if tt == 0:
                return d, pos
            n = struct.unpack_from(">H", buf, pos)[0]
            key = buf[pos + 2:pos + 2 + n].decode("utf-8", "replace")
            pos += 2 + n
            d[key], pos = read(buf, pos, tt)
    if t == 11:
        n = struct.unpack_from(">i", buf, pos)[0]
        return None, pos + 4 + 4 * n
    if t == 12:
        n = struct.unpack_from(">i", buf, pos)[0]
        return struct.unpack_from(">%dQ" % n, buf, pos + 4), pos + 4 + 8 * n
    raise ValueError("nbt tag %d" % t)


def chunk_at(path, cx, cz):
    """the chunk's root tag, or None"""
    with open(path, "rb") as f:
        i = (cx & 31) + (cz & 31) * 32
        f.seek(i * 4)
        head = f.read(4)
        off = int.from_bytes(head[:3], "big")
        if off == 0 or head[3] == 0:
            return None
        f.seek(off * 4096)
        n = struct.unpack(">i", f.read(4))[0]
        comp = f.read(1)[0]
        raw = f.read(n - 1)
    if comp == 2:
        buf = zlib.decompress(raw)
    elif comp == 1:
        buf = gzip.decompress(raw)
    elif comp == 3:
        buf = raw
    else:
        return None
    name = struct.unpack_from(">H", buf, 1)[0]
    root, _ = read(buf, 3 + name, buf[0])
    return root


def state(entry):
    name = entry.get("Name", "minecraft:air")
    props = entry.get("Properties") or {}
    short = name.split(":", 1)[-1]
    if props:
        short += "[" + ",".join("%s=%s" % (k, props[k]) for k in sorted(props)) + "]"
    return short


def section_cells(section):
    states = section.get("block_states")
    if not states:
        return None, None
    pal = [state(p) for p in states.get("palette") or []]
    if not pal:
        return None, None
    data = states.get("data")
    if not data or len(pal) == 1:
        return pal, None
    bits = max(4, (len(pal) - 1).bit_length())
    per = 64 // bits
    mask = (1 << bits) - 1
    out = [0] * 4096
    i = 0
    for v in data:
        for _ in range(per):
            if i >= 4096:
                break
            out[i] = v & mask
            v >>= bits
            i += 1
    return pal, out


class World:
    def __init__(self, region):
        self.region = region
        self.chunks = {}

    def chunk(self, cx, cz):
        key = (cx, cz)
        if key not in self.chunks:
            path = os.path.join(self.region, "r.%d.%d.mca" % (cx >> 5, cz >> 5))
            secs = {}
            if os.path.isfile(path):
                try:
                    root = chunk_at(path, cx, cz)
                except Exception as ex:
                    root = None
                    print("  (chunk %d %d unreadable: %s)" % (cx, cz, type(ex).__name__))
                for s in (root or {}).get("sections") or []:
                    pal, idx = section_cells(s)
                    if pal:
                        secs[s.get("Y")] = (pal, idx)
            self.chunks[key] = secs
        return self.chunks[key]

    def get(self, x, y, z):
        sec = self.chunk(x >> 4, z >> 4).get(y >> 4)
        if not sec:
            return "air"
        pal, idx = sec
        if idx is None:
            return pal[0]
        return pal[idx[((y & 15) << 8) | ((z & 15) << 4) | (x & 15)]]




def region_dir(server):
    level = "world"
    props = os.path.join(server, "server.properties")
    if os.path.isfile(props):
        with open(props, "r", encoding="utf-8", errors="replace") as f:
            for line in f:
                if line.startswith("level-name="):
                    level = line.split("=", 1)[1].strip() or "world"
    return os.path.join(server, level), os.path.join(server, level, "region")


def dump(w, x0, x1, y0, y1, z0, z1, tag):
    print("== %s BOX x %d..%d y %d..%d z %d..%d, rows 'R y z idx*n,...' (x ascending), P = palette" % (tag, x0, x1, y0, y1, z0, z1))
    pal = {}
    rows = []
    for y in range(y0, y1 + 1):
        for z in range(z0, z1 + 1):
            runs = []
            last, cnt = None, 0
            for x in range(x0, x1 + 1):
                s = w.get(x, y, z)
                if s in ("cave_air", "void_air"):
                    s = "air"
                i = pal.setdefault(s, len(pal))
                if i == last:
                    cnt += 1
                else:
                    if last is not None:
                        runs.append("%d*%d" % (last, cnt))
                    last, cnt = i, 1
            runs.append("%d*%d" % (last, cnt))
            if len(runs) == 1 and runs[0].startswith("%d*" % pal.get("air", -1)):
                continue
            rows.append("R %d %d %s" % (y, z, ",".join(runs)))
    for s, i in pal.items():
        print("P %d %s" % (i, s))
    for r in rows:
        print(r)
    print("== END %s" % tag)


def text(path, limit):
    if not os.path.isfile(path):
        print("  (no file %s)" % os.path.basename(path))
        return
    with open(path, "r", encoding="utf-8", errors="replace") as f:
        t = f.read()
    print("  (%d bytes)" % len(t))
    for l in t[:limit].splitlines():
        if re.search(r"(?i)(password|secret|token|webhook|invite|texture|signature|value:)", l):
            continue
        print("  | " + l[:200])


def npcs(server):
    """FancyNpcs' saved people: one line each (name, shown name, world, spot, skin note)."""
    path = os.path.join(server, "plugins", "FancyNpcs", "npcs.yml")
    out = []
    if not os.path.isfile(path):
        print("  (no FancyNpcs/npcs.yml)")
        return out
    with open(path, "r", encoding="utf-8", errors="replace") as f:
        lines = f.read().splitlines()
    cur = None
    sect = ""
    for l in lines:
        if not l.strip() or l.lstrip().startswith("#"):
            continue
        ind = len(l) - len(l.lstrip())
        key, _, val = l.strip().partition(":")
        val = val.strip().strip("'\"")
        if ind == 2 and not val:
            cur = {"id": key}
            out.append(cur)
            sect = ""
        elif cur is None:
            continue
        elif ind == 4:
            sect = key if not val else ""
            if key in ("name", "displayName", "type", "mirrorSkin", "collidable", "turnToPlayer"):
                cur[key] = val
        elif ind == 6 and sect == "location" and key in ("world", "x", "y", "z", "yaw"):
            cur[key] = val
        elif ind == 6 and sect == "skin":
            if key == "identifier":
                cur["skin"] = ("url" if "://" in val else "name:" + val[:24]) if val else "none"
            elif key in ("variant", "mirrorSkin"):
                cur["skin_" + key] = val
    for n in out:
        try:
            pos = "%.1f %.1f %.1f" % (float(n.get("x", 0)), float(n.get("y", 0)), float(n.get("z", 0)))
        except ValueError:
            pos = "?"
        shown = re.sub(r"<[^>]*>|[&§].", "", n.get("displayName", ""))[:40]
        print("  N %s | %s | %s %s | %s | skin=%s %s mirror=%s" % (n.get("name", n["id"])[:40], shown, n.get("world", "?"), pos,
                                                           n.get("type", "?"), n.get("skin", "-"), n.get("skin_variant", ""),
                                                           n.get("mirrorSkin", n.get("skin_mirrorSkin", ""))))
    print("  people: %d" % len(out))
    return out


def quest_npcs(server):
    """Quests' saved story cast (npcs.yml): id, name, world, spot."""
    path = os.path.join(server, "plugins", "AetherionQuests", "npcs.yml")
    out = []
    if not os.path.isfile(path):
        print("  (no AetherionQuests/npcs.yml)")
        return out
    cur = None
    with open(path, "r", encoding="utf-8", errors="replace") as f:
        for l in f.read().splitlines():
            if not l.strip() or l.lstrip().startswith("#"):
                continue
            ind = len(l) - len(l.lstrip())
            key, _, val = l.strip().partition(":")
            val = val.strip().strip("'\"")
            if ind == 2 and not val:
                cur = {"id": key, "name": key}
                out.append(cur)
            elif cur is not None and ind == 4 and key in ("name", "world", "x", "y", "z", "yaw", "serviceId", "questId"):
                if key == "name":
                    cur["displayName"] = val
                else:
                    cur[key] = val
    for n in out:
        try:
            pos = "%.1f %.1f %.1f" % (float(n.get("x", 0)), float(n.get("y", 0)), float(n.get("z", 0)))
        except ValueError:
            pos = "?"
        print("  Q %s | %s | %s %s | yaw %s | service=%s quest=%s" % (n["id"][:40], re.sub(r"[&§].", "", n.get("displayName", ""))[:40],
                                                              n.get("world", "?"), pos, n.get("yaw", "")[:6], n.get("serviceId", ""), n.get("questId", "")[:30]))
    print("  story cast: %d" % len(out))
    return out


def near(w, people, pattern, rx, y_lo, y_hi, tag, world="world"):
    n = 0
    for p in people:
        label = (p.get("name", "") + " " + p.get("displayName", "")).lower()
        if not re.search(pattern, label) or p.get("world", world) != world:
            continue
        try:
            x, y, z = int(float(p["x"]) // 1), int(float(p["y"]) // 1), int(float(p["z"]) // 1)
        except (KeyError, ValueError):
            continue
        n += 1
        if n > 2:
            break
        dump(w, x - rx, x + rx, y + y_lo, y + y_hi, z - rx, z + rx, "%s%d at %d %d %d" % (tag, n, x, y, z))
    if n == 0:
        print("== %s: nobody matches /%s/" % (tag, pattern))


SKIP = {"air", "cave_air", "void_air", "barrier", "light", "structure_void"}


def topdown(region, x0, x1, z0, z1, out_path):
    """the highest block that is not air of every column: palette index (uint16) and y (int16), row by row (z, then x)"""
    import array
    w, h = x1 - x0 + 1, z1 - z0 + 1
    idx = array.array("H", [0]) * (w * h)
    ys = array.array("h", [-999]) * (w * h)
    pal = {"": 0}
    chunks = 0
    for cz in range(z0 >> 4, (z1 >> 4) + 1):
        for cx in range(x0 >> 4, (x1 >> 4) + 1):
            path = os.path.join(region, "r.%d.%d.mca" % (cx >> 5, cz >> 5))
            if not os.path.isfile(path):
                continue
            try:
                root = chunk_at(path, cx, cz)
            except Exception:
                root = None
            if not root:
                continue
            secs = []
            for s in root.get("sections") or []:
                p, cells = section_cells(s)
                if not p:
                    continue
                names = [q.split("[", 1)[0] for q in p]
                if cells is None and names[0] in SKIP:
                    continue
                secs.append((s.get("Y"), names, cells))
            if not secs:
                continue
            chunks += 1
            secs.sort(key=lambda t: -t[0])
            for lz in range(16):
                z = cz * 16 + lz
                if z < z0 or z > z1:
                    continue
                for lx in range(16):
                    x = cx * 16 + lx
                    if x < x0 or x > x1:
                        continue
                    found = None
                    for sy, names, cells in secs:
                        if cells is None:
                            found = (names[0], sy * 16 + 15)
                            break
                        base = (lz << 4) | lx
                        for ly in range(15, -1, -1):
                            nm = names[cells[(ly << 8) | base]]
                            if nm not in SKIP:
                                found = (nm, sy * 16 + ly)
                                break
                        if found:
                            break
                    if found:
                        o = (z - z0) * w + (x - x0)
                        idx[o] = pal.setdefault(found[0], len(pal))
                        ys[o] = found[1]
    if sys.byteorder != "little":
        idx.byteswap()
        ys.byteswap()
    with gzip.open(out_path, "wb", 6) as f:
        head = json.dumps({"x0": x0, "x1": x1, "z0": z0, "z1": z1, "palette": sorted(pal, key=pal.get)}).encode()
        f.write(struct.pack("<I", len(head)))
        f.write(head)
        f.write(idx.tobytes())
        f.write(ys.tobytes())
    print("  topdown x %d..%d z %d..%d: %d chunks with blocks, %d kinds, file %s (%d bytes)" % (
        x0, x1, z0, z1, chunks, len(pal), os.path.basename(out_path), os.path.getsize(out_path)))


def mmor(server, out):
    world_dir, region = region_dir(server)
    print("== mmor level folder: %s, region files: %d" % (os.path.basename(world_dir), len(os.listdir(region)) if os.path.isdir(region) else -1))
    if os.path.isdir(region):
        print("  " + " ".join(sorted(n[2:-4] for n in os.listdir(region) if n.endswith(".mca") and os.path.getsize(os.path.join(region, n)) > 8192)))
    print("== mmor people (FancyNpcs)")
    people = npcs(server)
    print("== mmor story cast (Quests npcs.yml)")
    cast = quest_npcs(server)
    seen = set()
    merged = []
    for p in cast + people:
        key = (p.get("x"), p.get("z"))
        if key in seen:
            continue
        seen.add(key)
        merged.append(p)
    people = merged
    w = World(region)
    near(w, people, r"vince", 30, -4, 16, "VINCE")
    near(w, people, r"gear", 12, -4, 7, "GEAR")
    near(w, people, r"ledger", 24, -3, 9, "LEDGER")
    near(w, people, r"hollis", 6, -2, 5, "HOLLIS")
    for name in ("lullveins.yml", "mine-cast.yml"):
        print("== mmor plugins/AetherionMining/%s" % name)
        text(os.path.join(server, "plugins", "AetherionMining", name), 5000)
    print("== mmor plugins/AetherionQuests files")
    qd = os.path.join(server, "plugins", "AetherionQuests")
    if os.path.isdir(qd):
        print("  " + " ".join(sorted(n for n in os.listdir(qd) if os.path.isfile(os.path.join(qd, n)))[:80]))
    print("== mmor topdown")
    t = time.time()
    topdown(region, int(os.environ.get("S7_X0", -560)), int(os.environ.get("S7_X1", 500)), int(os.environ.get("S7_Z0", -650)), int(os.environ.get("S7_Z1", 740)), os.path.join(out, "map_mmor.bin.gz"))
    print("  (%.0f s)" % (time.time() - t))


def mmot(server, out):
    world_dir, region = region_dir(server)
    print("== mmot level folder: %s" % os.path.basename(world_dir))
    print("== mmot people (FancyNpcs)")
    npcs(server)
    print("== mmot story cast (Quests npcs.yml)")
    quest_npcs(server)
    w = World(region)
    for cand in (os.path.join(world_dir, "decor.json"), os.path.join(server, "morningbell", "decor.json")):
        if not os.path.isfile(cand):
            continue
        print("== mmot %s" % os.path.relpath(cand, server))
        try:
            with open(cand, "r", encoding="utf-8") as f:
                decor = json.load(f)
        except Exception as ex:
            print("  (unreadable: %s)" % type(ex).__name__)
            continue
        if isinstance(decor, dict):
            print("  keys: %s" % ", ".join("%s(%s)" % (k, len(v) if hasattr(v, "__len__") else "-") for k, v in decor.items()))
            ropes = decor.get("ropes") or []
            for i, r in enumerate(ropes):
                print("  ROPE %d %s" % (i, json.dumps(r)[:300]))
            props = decor.get("props") or decor.get("decor") or []
            for p in props if isinstance(props, list) else []:
                s = json.dumps(p)
                if re.search(r"bollard|rope|8460|8461", s):
                    print("  PROP %s" % s[:300])
            for i, r in enumerate(ropes):
                nums = [v for v in re.findall(r"-?\d+(?:\.\d+)?", json.dumps(r))]
                pts = []
                for key in ("from", "to", "a", "b"):
                    v = r.get(key) if isinstance(r, dict) else None
                    if isinstance(v, (list, tuple)) and len(v) >= 3:
                        pts.append([float(c) for c in v[:3]])
                    elif isinstance(v, str):
                        c = [float(q) for q in re.findall(r"-?\d+(?:\.\d+)?", v)]
                        if len(c) >= 3:
                            pts.append(c[:3])
                if len(pts) >= 2:
                    xs = [p[0] for p in pts]; ys_ = [p[1] for p in pts]; zs = [p[2] for p in pts]
                    dump(w, int(min(xs)) - 7, int(max(xs)) + 7, int(min(ys_)) - 4, int(max(ys_)) + 4,
                         int(min(zs)) - 4, int(max(zs)) + 4, "ROPE%d" % i)
                else:
                    print("  (rope %d: no two points found; numbers %s)" % (i, nums[:12]))
        break
    else:
        print("== mmot: no decor.json found in the level folder")


if __name__ == "__main__":
    os.makedirs(sys.argv[3], exist_ok=True)
    if sys.argv[1] == "mmor":
        mmor(sys.argv[2], sys.argv[3])
    else:
        mmot(sys.argv[2], sys.argv[3])
