#!/usr/bin/env python3
"""Read-only survey 5 (2026-12-05): the hub's whole axis (plaza, stairs, bridge, moon gate) block by block, every
placed thing with coordinates near it. Plain Python 3, no packages. Changes nothing.

  survey5.py hub <hub server dir>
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




def yaml_blocks(path, skip, limit):
    if not os.path.isfile(path):
        print("  (no %s)" % os.path.basename(path))
        return
    with open(path, "r", encoding="utf-8", errors="replace") as f:
        lines = f.read().splitlines()
    show = True
    n = 0
    for l in lines:
        if l and not l[0].isspace() and not l.startswith("#"):
            show = not re.search(skip, l.split(":", 1)[0])
        if show and l.strip() and not l.strip().startswith("#"):
            if re.search(r"(?i)(password|secret|token|webhook|invite|host|address|url|key:)", l):
                continue
            print("  | " + l[:220])
            n += 1
            if n >= limit:
                print("  | ... (cut at %d lines)" % limit)
                return


def entities(world_dir, x0, x1, y0, y1, z0, z1):
    edir = os.path.join(world_dir, "entities")
    n = 0
    for cx in range(x0 >> 4, (x1 >> 4) + 1):
        for cz in range(z0 >> 4, (z1 >> 4) + 1):
            path = os.path.join(edir, "r.%d.%d.mca" % (cx >> 5, cz >> 5))
            if not os.path.isfile(path):
                continue
            try:
                root = chunk_at(path, cx, cz)
            except Exception as ex:
                print("  (entity chunk %d %d unreadable: %s)" % (cx, cz, type(ex).__name__))
                continue
            for e in (root or {}).get("Entities") or []:
                pos = e.get("Pos") or [0, 0, 0]
                if not (x0 <= pos[0] <= x1 + 1 and y0 <= pos[1] <= y1 + 1 and z0 <= pos[2] <= z1 + 1):
                    continue
                extra = ""
                tags = e.get("Tags")
                if tags:
                    extra += " tags=" + ",".join(str(t) for t in tags)[:80]
                item = e.get("item") or e.get("Item")
                if isinstance(item, dict):
                    extra += " item=" + str(item.get("id", "")).split(":")[-1]
                bs = e.get("block_state")
                if isinstance(bs, dict):
                    extra += " block=" + str(bs.get("Name", "")).split(":")[-1]
                name = e.get("CustomName")
                if name:
                    extra += " name=" + re.sub(r"\s+", " ", str(name))[:60]
                pdc = e.get("BukkitValues")
                if isinstance(pdc, dict):
                    extra += " pdc=" + ",".join(sorted(pdc.keys()))[:120]
                print("  E %s %.2f %.2f %.2f%s" % (str(e.get("id", "?")).split(":")[-1], pos[0], pos[1], pos[2], extra))
                n += 1
    print("  entities in the box: %d" % n)


def hub(server):
    world_dir, region = region_dir(server)
    x0, x1, y0, y1, z0, z1 = -34, 36, 56, 92, -18, 18
    print("== HUB BOX x %d..%d y %d..%d z %d..%d, run-length rows: 'R y z idx*n,...' (x ascending), P = palette" % (x0, x1, y0, y1, z0, z1))
    w = World(region)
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
    print("== HUB HEIGHTS x -70..70 (step 1), rows z -40..40: top solid y - 50 as one char (0-9a-zA-Z), '.' none")
    digits = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
    for z in range(-40, 41):
        row = ""
        for x in range(-70, 71):
            c = "."
            for y in range(100, 49, -1):
                s = w.get(x, y, z)
                if s not in ("air", "cave_air", "void_air", "light") and not s.startswith("light["):
                    c = digits[min(y - 50, len(digits) - 1)]
                    break
            row += c
        print("H %3d %s" % (z, row))
    print("== HUB ENTITIES in x -40..40 y 50..100 z -24..24 (saved entity files)")
    entities(world_dir, -40, 40, 50, 100, -24, 24)
    print("== HUB CONFIG AetherionPit config.yml (without levels, economy, messages)")
    yaml_blocks(os.path.join(server, "plugins", "AetherionPit", "config.yml"), r"^(levels|economy|messages|discord-invite|aetherion-server|modpack)$", 700)
    for plug in ("AetherionPit", "AetherionHub", "AetherionCore", "FancyNpcs", "FancyHolograms"):
        d = os.path.join(server, "plugins", plug)
        if os.path.isdir(d):
            print("== files in plugins/%s: %s" % (plug, " ".join(sorted(os.listdir(d)))[:600]))
    print("== files in the hub world folder: " + " ".join(sorted(os.listdir(world_dir)))[:600])
    for name in ("decor.json", "places.yml"):
        p = os.path.join(world_dir, name)
        if os.path.isfile(p):
            with open(p, "r", encoding="utf-8", errors="replace") as f:
                t = f.read()
            print("== hub world %s (%d bytes)" % (name, len(t)))
            print(t[:60000])
    for rel in (("plugins", "AetherionPit", "decor.json"), ("plugins", "AetherionPit", "props.yml"),
                ("plugins", "AetherionHub", "places.yml")):
        p = os.path.join(server, *rel)
        if os.path.isfile(p):
            with open(p, "r", encoding="utf-8", errors="replace") as f:
                t = f.read()
            print("== hub %s (%d bytes)" % ("/".join(rel), len(t)))
            print(t[:60000])
    npcs = os.path.join(server, "plugins", "FancyNpcs", "npcs.yml")
    print("== HUB FancyNpcs: name and place")
    if os.path.isfile(npcs):
        with open(npcs, "r", encoding="utf-8", errors="replace") as f:
            cur = None
            for l in f:
                m = re.match(r"^  ([^ :][^:]*):\s*$", l)
                if m:
                    cur = m.group(1)
                m = re.match(r"^\s+(name|world|x|y|z|yaw):\s*(.+)$", l)
                if m and cur:
                    print("  N %s %s=%s" % (cur[:40], m.group(1), m.group(2).strip()[:60]))
    else:
        print("  (none)")
    holo = os.path.join(server, "plugins", "FancyHolograms", "holograms.yml")
    if os.path.isfile(holo):
        print("== HUB FancyHolograms: name and place")
        with open(holo, "r", encoding="utf-8", errors="replace") as f:
            cur = None
            for l in f:
                m = re.match(r"^  ([^ :][^:]*):\s*$", l)
                if m:
                    cur = m.group(1)
                m = re.match(r"^\s+(world|x|y|z):\s*(.+)$", l)
                if m and cur:
                    print("  HOLO %s %s=%s" % (cur[:40], m.group(1), m.group(2).strip()[:40]))


if __name__ == "__main__":
    hub(sys.argv[2])
