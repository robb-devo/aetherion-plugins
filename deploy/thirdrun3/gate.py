#!/usr/bin/env python3
"""The hub's moon gate at five wide (Robb's third run, 2026-12-05): checks of the world step, read from the region
files. Plain Python 3, no packages. Reads only.

The middle of the hub (the ring, the shrine with the moon, the gate, the bridge, the stairs, the great arch) was
built round the line between two blocks, so its walk was four wide (z -2..1) while the spawn and the plaza sit on a
block (z 0). The world step moves everything of that middle from z 0 northwards one block north (the row z 0 stays
and so stands twice): the walk becomes five wide (z -2..2) with the spawn's block in its middle.

  gate.py state <hub server dir> <gate_old.txt>   last line: STATE OLD | NEW | UNKNOWN
  gate.py post  <hub server dir> <gate_old.txt>   after the step: how many cells differ from the plan
"""
import gzip
import os
import struct
import sys
import zlib

# the cells set by hand after the move, so that the two things with a middle seam get a real middle
POLISH = {
    (-33, 71, 0): "sandstone_slab[type=top,waterlogged=false]",
    (-5, 110, 0): "birch_stairs[facing=east,half=top,shape=straight,waterlogged=false]",
    (-4, 110, 0): "birch_stairs[facing=west,half=top,shape=straight,waterlogged=false]",
    (-5, 111, 0): "birch_stairs[facing=east,half=bottom,shape=straight,waterlogged=false]",
    (-4, 111, 0): "birch_stairs[facing=west,half=bottom,shape=straight,waterlogged=false]",
}
TOLERANCE = 60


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


def load(path):
    """the band as it was: bounds and {(x, y, z): state}, air left out"""
    pal = {}
    cells = {}
    bounds = None
    with open(path, "r", encoding="utf-8") as f:
        for line in f:
            line = line.rstrip("\n")
            if line.startswith("B "):
                bounds = tuple(int(v) for v in line.split()[1:])
            elif line.startswith("P "):
                _, i, s = line.split(" ", 2)
                pal[int(i)] = s
            elif line.startswith("R "):
                _, y, z, runs = line.split(" ", 3)
                x = bounds[0]
                for run in runs.split(","):
                    i, n = run.split("*")
                    s = pal[int(i)]
                    if s != "air":
                        for k in range(int(n)):
                            cells[(x + k, int(y), int(z))] = s
                    x += int(n)
    return bounds, cells


def planned(bounds, old):
    """the band after the move: row z0 stays, every row from z0 on stands one further north"""
    x0, x1, y0, y1, z0, z1 = bounds
    new = {}
    for (x, y, z), s in old.items():
        if z == z0:
            new[(x, y, z)] = s
        if z < z1:
            new[(x, y, z + 1)] = s
    new.update(POLISH)
    return new


def name(s):
    return s.split("[", 1)[0]


def compare(world, bounds, want):
    """(cells, other block, same block but other state, examples)"""
    x0, x1, y0, y1, z0, z1 = bounds
    cells = other = turned = 0
    examples = []
    for y in range(y0, y1 + 1):
        for z in range(z0, z1 + 1):
            for x in range(x0, x1 + 1):
                cells += 1
                have = world.get(x, y, z)
                if have in ("cave_air", "void_air"):
                    have = "air"
                w = want.get((x, y, z), "air")
                if have == w:
                    continue
                if name(have) == name(w):
                    turned += 1
                else:
                    other += 1
                    if len(examples) < 25:
                        examples.append("%d %d %d: %s (plan: %s)" % (x, y, z, name(have), name(w)))
    return cells, other, turned, examples


def main():
    if len(sys.argv) != 4 or sys.argv[1] not in ("state", "post"):
        print(__doc__)
        return 2
    mode, server, data = sys.argv[1:]
    bounds, old = load(data)
    _, region = region_dir(server)
    if not os.path.isdir(region):
        print("gate: no region folder")
        print("STATE UNKNOWN")
        return 0
    new = planned(bounds, old)
    if mode == "state":
        cells, o_old, t_old, ex_old = compare(World(region), bounds, old)
        _, o_new, t_new, _ = compare(World(region), bounds, new)
        print("gate: %d cells; against the survey: %d other blocks, %d turned; against the plan: %d other blocks, %d turned"
              % (cells, o_old, t_old, o_new, t_new))
        if o_old <= TOLERANCE:
            for e in ex_old[:10]:
                print("  not as surveyed: " + e)
            print("STATE OLD")
        elif o_new <= TOLERANCE:
            print("STATE NEW")
        else:
            for e in ex_old[:10]:
                print("  not as surveyed: " + e)
            print("STATE UNKNOWN")
        return 0
    cells, other, turned, examples = compare(World(region), bounds, new)
    print("gate after the move: %d cells checked, %d hold another block than planned, %d the planned block in another state"
          % (cells, other, turned))
    for e in examples:
        print("  differs: " + e)
    # the cells that say it in one look: the stairs' side flaps, the gate's width, the ring's width
    w = World(region)
    look = [((-3, 65, -3), "acacia_trapdoor"), ((-3, 65, 3), "acacia_trapdoor"), ((-3, 65, 2), "granite_stairs"),
            ((-20, 70, 3), "end_gateway"), ((-20, 70, -3), "end_gateway"), ((-20, 68, 2), "end_gateway"),
            ((-45, 65, 5), "granite_slab"), ((-45, 65, -5), "granite_slab")]
    good = 0
    for (x, y, z), block in look:
        have = name(w.get(x, y, z))
        good += have == block
        print("  look %d %d %d: %s%s" % (x, y, z, have, "" if have == block else " (should be %s)" % block))
    print("POST %s" % ("OK" if other <= 150 and good == len(look) else "BAD"))
    return 0


if __name__ == "__main__":
    sys.exit(main())
