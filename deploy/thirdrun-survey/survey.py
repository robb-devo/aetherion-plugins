#!/usr/bin/env python3
"""Read-only look at two places for the third-run round (2026-12-05). Plain Python 3, no packages.

  survey.py hub  <hub server dir>     the moon gate's blocks (x -27..-8, y 63..80, z -9..9) and the lobby's
                                      placement keys (spawn, portals, decor, seats ...)
  survey.py mmor <mmo-r server dir>   the harbour: every horizontal run of chain blocks near it, what it hangs
                                      between, and whether the world has a decor.json
Changes nothing. Prints text only.
"""
import gzip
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


def top_blocks(path, want, limit):
    """the top-level blocks of a YAML file whose key matches `want`, as text"""
    if not os.path.isfile(path):
        print("  (no %s)" % os.path.basename(path))
        return
    with open(path, "r", encoding="utf-8", errors="replace") as f:
        lines = f.read().splitlines()
    keys = [l.split(":", 1)[0] for l in lines if l and not l[0].isspace() and not l.startswith("#") and ":" in l]
    print("  top-level keys: " + " ".join(keys))
    show = False
    n = 0
    for l in lines:
        if l and not l[0].isspace() and not l.startswith("#"):
            show = bool(re.search(want, l.split(":", 1)[0]))
        if show and l.strip() and not l.strip().startswith("#"):
            print("  | " + l[:200])
            n += 1
            if n >= limit:
                print("  | ... (cut at %d lines)" % limit)
                return


def hub(server):
    world_dir, region = region_dir(server)
    print("== HUB CONFIG (AetherionPit)")
    top_blocks(os.path.join(server, "plugins", "AetherionPit", "config.yml"),
               r"^(spawn|portals|gate|decor|seats|benches|way|arrival|safe-zone|floaters)$", 420)
    print("== HUB GATE BLOCKS x -27..-8 (left to right), one row per z -9..9, one layer per y")
    w = World(region)
    legend = {}
    x0, x1, z0, z1 = -27, -8, -9, 9
    for y in range(63, 81):
        rows = []
        for z in range(z0, z1 + 1):
            row = ""
            for x in range(x0, x1 + 1):
                s = w.get(x, y, z)
                if s in ("air", "cave_air", "void_air"):
                    row += "."
                    continue
                if s not in legend:
                    legend[s] = ALPHA[1 + len(legend)] if 1 + len(legend) < len(ALPHA) else "@"
                row += legend[s]
            rows.append(row)
        if all(set(r) == {"."} for r in rows):
            continue
        print("y %d" % y)
        for z, row in zip(range(z0, z1 + 1), rows):
            print("  z %3d %s" % (z, row))
    print("LEGEND")
    for s, c in legend.items():
        print("  %s %s" % (c, s))
    print("== HUB PLAZA TOPS x -8..45, z -8..8: top block name at the axis rows z -1, 0, 1")
    for z in (-2, -1, 0, 1, 2):
        out = []
        for x in range(-8, 46):
            top = "-"
            for y in range(72, 60, -1):
                s = w.get(x, y, z)
                if s not in ("air", "cave_air", "void_air", "light") and not s.startswith("light["):
                    top = "%d:%s" % (y, s.split("[")[0])
                    break
            out.append(top)
        print("  z %2d %s" % (z, " ".join(out)))


def harbour_point(server):
    path = os.path.join(server, "plugins", "AetherionHub", "config.yml")
    if not os.path.isfile(path):
        return None
    with open(path, "r", encoding="utf-8", errors="replace") as f:
        lines = f.read().splitlines()
    for i, l in enumerate(lines):
        if re.match(r"^\s*harbour:\s*$", l):
            got = {}
            for m in lines[i + 1:i + 14]:
                mm = re.match(r"^\s*(x|y|z):\s*(-?[0-9.]+)", m)
                if mm:
                    got[mm.group(1)] = float(mm.group(2))
            if "x" in got and "z" in got:
                return got
    return None


def mmor(server):
    world_dir, region = region_dir(server)
    print("== MMO-R world folder: " + os.path.basename(world_dir))
    decor = os.path.join(world_dir, "decor.json")
    if os.path.isfile(decor):
        try:
            with open(decor, "r", encoding="utf-8") as f:
                d = json.load(f)
            props = d.get("props") or []
            print("  decor.json: %d props, keys %s" % (len(props), sorted(d.keys())))
            for p in props[:2]:
                print("  sample " + json.dumps(p, sort_keys=True))
        except Exception as ex:
            print("  decor.json unreadable: %s" % type(ex).__name__)
    else:
        print("  decor.json: none")
    at = harbour_point(server)
    print("== HARBOUR point (AetherionHub config): %s" % (at,))
    if not at:
        return
    cx, cz = int(at["x"]), int(at["z"])
    w = World(region)
    rad = 150
    found = {}
    for chx in range((cx - rad) >> 4, ((cx + rad) >> 4) + 1):
        for chz in range((cz - rad) >> 4, ((cz + rad) >> 4) + 1):
            for sy, (pal, idx) in w.chunk(chx, chz).items():
                if sy is None or sy < 3 or sy > 7:
                    continue
                want = {i: p for i, p in enumerate(pal) if p.startswith("chain[")}
                if not want:
                    continue
                if idx is None:
                    continue
                for n, v in enumerate(idx):
                    if v in want:
                        y = (sy << 4) | (n >> 8)
                        z = (chz << 4) | ((n >> 4) & 15)
                        x = (chx << 4) | (n & 15)
                        found[(x, y, z)] = "x" if "axis=x" in want[v] else "z" if "axis=z" in want[v] else "y"
    print("== CHAINS within %d of the harbour, y 48..127: %d cells (%d upright)" % (
        rad, len(found), sum(1 for a in found.values() if a == "y")))
    seen = set()
    runs = []
    for (x, y, z), axis in sorted(found.items()):
        if axis == "y" or (x, y, z) in seen:
            continue
        dx, dz = (1, 0) if axis == "x" else (0, 1)
        sx, sz = x, z
        while found.get((sx - dx, y, sz - dz)) == axis:
            sx, sz = sx - dx, sz - dz
        ex, ez = sx, sz
        n = 1
        seen.add((sx, y, sz))
        while found.get((ex + dx, y, ez + dz)) == axis:
            ex, ez = ex + dx, ez + dz
            seen.add((ex, y, ez))
            n += 1
        runs.append((axis, sx, y, sz, ex, ez, n))
    for axis, sx, y, sz, ex, ez, n in runs:
        dx, dz = (1, 0) if axis == "x" else (0, 1)
        a = w.get(sx - dx, y, sz - dz)
        b = w.get(ex + dx, y, ez + dz)
        mx, mz = (sx + ex) // 2, (sz + ez) // 2
        under = "-"
        for yy in range(y - 1, y - 12, -1):
            s = w.get(mx, yy, mz)
            if s not in ("air", "cave_air"):
                under = "%d below: %s" % (y - yy, s.split("[")[0])
                break
        fa = sum(1 for yy in range(y - 6, y + 1) if w.get(sx - 2 * dx, yy, sz - 2 * dz) not in ("air", "cave_air", "water[level=0]"))
        fb = sum(1 for yy in range(y - 6, y + 1) if w.get(ex + 2 * dx, yy, ez + 2 * dz) not in ("air", "cave_air", "water[level=0]"))
        print("  run axis=%s len=%d from %d %d %d to %d %d %d | before: %s | after: %s | mid %s | solid 2 beyond: %d/%d of 7"
              % (axis, n, sx, y, sz, ex, y, ez, a.split("[")[0], b.split("[")[0], under, fa, fb))


if __name__ == "__main__":
    if len(sys.argv) != 3 or sys.argv[1] not in ("hub", "mmor"):
        print(__doc__)
        sys.exit(2)
    (hub if sys.argv[1] == "hub" else mmor)(sys.argv[2])
