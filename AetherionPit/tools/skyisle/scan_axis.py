#!/usr/bin/env python3
"""What stands where on the hub island, as plain text: the highest block of every column, and the room over the
plaza, the shrine bridge and the moon gate. For planning a flight path (HubEvents) at a desk, away from the world.

  python3 scan_axis.py <region dir | world dir | server dir>

Reads only. Plain Python 3, no packages. The output is letters, digits, dots, dashes and spaces only, so it survives
being passed around as text. `flightplan.py` reads it back.

  TOPS      one line per z, one character per x: the highest block of the column (any block that is not air, the
            way the plugin's heightmap sees it). Character = height - 60 in 0-9A-Za-z ('5' = 65, the lawn),
            '.' = nothing there, 'z' = 121 or higher, '0' = 60 or lower.
  ROOM      one line per x, one field per z: the blocks between y 64 and 96 as runs, two characters a run
            (first and last height, same code as above), '-' = empty column. ROOM ALL counts everything a player
            sees; ROOM HARD leaves out leaves and thin things (vines, chains, lanterns, fences, flowers).
  NAMES     what the blocks above the paths are, by count.
"""
import gzip
import os
import struct
import sys
import zlib

ALPHA = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz"
Y0 = 60
TOPS_X = (-58, 52)
TOPS_Z = (-60, 50)
ROOM_X = (-26, 30)
ROOM_Z = (-9, 9)
ROOM_Y = (64, 96)

AIR = {"minecraft:air", "minecraft:cave_air", "minecraft:void_air"}
UNSEEN = {"minecraft:light", "minecraft:barrier", "minecraft:structure_void"}
THIN_WORDS = ("vine", "chain", "lantern", "_fence", "_wall", "iron_bars", "_pane", "torch", "carpet", "button",
              "short_grass", "tall_grass", "fern", "petals", "sapling", "banner", "_sign", "rail", "candle", "lichen",
              "hanging_roots", "spore_blossom", "dripleaf", "lever", "pressure_plate", "amethyst_cluster", "_bud",
              "end_rod", "lightning_rod", "_head", "skull", "tulip", "orchid", "allium", "azure_bluet", "daisy",
              "poppy", "dandelion", "cornflower", "lily", "dead_bush", "berry_bush", "cobweb", "ladder", "bamboo",
              "sugar_cane", "flower_pot", "potted_", "tripwire", "string", "scaffolding", "bell", "peony", "lilac",
              "rose_bush", "sunflower", "pitcher", "torchflower", "moss_carpet", "snow")


def kind(name):
    """0 air, 1 unseen, 2 thin, 3 leaves, 4 hard"""
    if name in AIR:
        return 0
    if name in UNSEEN:
        return 1
    short = name.split(":", 1)[-1]
    if short.endswith("_leaves") or short in ("azalea", "flowering_azalea"):
        return 3
    if short in ("snow_block", "powder_snow", "bamboo_block", "bamboo_planks", "bamboo_mosaic", "chain_command_block"):
        return 4
    for word in THIN_WORDS:
        if word in short:
            return 2
    return 4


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


def chunks(path):
    with open(path, "rb") as f:
        data = f.read()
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
        if comp == 2:
            buf = zlib.decompress(raw)
        elif comp == 1:
            buf = gzip.decompress(raw)
        elif comp == 3:
            buf = raw
        else:
            raise ValueError("chunk compression %d in %s (only gzip, zlib and none are read)" % (comp, path))
        name = struct.unpack_from(">H", buf, 1)[0]
        root, _ = read(buf, 3 + name, buf[0])
        yield root


def cells(section):
    """(palette names, 4096 palette indexes or None when the whole section is one block)"""
    states = section.get("block_states")
    if not states:
        return None, None
    names = [p.get("Name", "minecraft:air") for p in states.get("palette") or []]
    if not names or all(n in AIR for n in names):
        return None, None
    data = states.get("data")
    if not data or len(names) == 1:
        return names, None
    bits = max(4, (len(names) - 1).bit_length())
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
    return names, out


def region_dir(path):
    props = os.path.join(path, "server.properties")
    if os.path.isfile(props):
        level = "world"
        with open(props, "r", encoding="utf-8", errors="replace") as f:
            for line in f:
                if line.startswith("level-name="):
                    level = line.split("=", 1)[1].strip() or "world"
        path = os.path.join(path, level)
    if os.path.isdir(os.path.join(path, "region")):
        path = os.path.join(path, "region")
    return path


def code(y):
    return ALPHA[max(0, min(len(ALPHA) - 1, y - Y0))]


def main():
    if len(sys.argv) < 2:
        print(__doc__)
        return 2
    folder = region_dir(sys.argv[1])
    x_lo = min(TOPS_X[0], ROOM_X[0])
    x_hi = max(TOPS_X[1], ROOM_X[1])
    z_lo = min(TOPS_Z[0], ROOM_Z[0])
    z_hi = max(TOPS_Z[1], ROOM_Z[1])
    tops = {}
    room = {}
    names_seen = {}
    files = read_chunks = read_sections = 0
    for fn in sorted(os.listdir(folder)):
        parts = fn.split(".")
        if len(parts) != 4 or parts[0] != "r" or parts[3] != "mca":
            continue
        try:
            rx, rz = int(parts[1]), int(parts[2])
        except ValueError:
            continue
        if rx * 512 + 511 < x_lo or rx * 512 > x_hi or rz * 512 + 511 < z_lo or rz * 512 > z_hi:
            continue
        files += 1
        for root in chunks(os.path.join(folder, fn)):
            cx, cz = root.get("xPos"), root.get("zPos")
            if cx is None or cz is None:
                continue
            bx, bz = cx * 16, cz * 16
            if bx + 15 < x_lo or bx > x_hi or bz + 15 < z_lo or bz > z_hi:
                continue
            read_chunks += 1
            for section in root.get("sections") or []:
                names, idx = cells(section)
                if names is None:
                    continue
                read_sections += 1
                by = section.get("Y", 0) * 16
                kinds = [kind(n) for n in names]
                for i in range(4096):
                    p = idx[i] if idx is not None else 0
                    k = kinds[p]
                    if k == 0:
                        continue
                    x = bx + (i & 15)
                    z = bz + ((i >> 4) & 15)
                    y = by + (i >> 8)
                    key = (x, z)
                    if y > tops.get(key, -9999):
                        tops[key] = y
                    if k > 1 and ROOM_X[0] <= x <= ROOM_X[1] and ROOM_Z[0] <= z <= ROOM_Z[1] \
                            and ROOM_Y[0] <= y <= ROOM_Y[1]:
                        room.setdefault(key, {})[y] = k
                        if y >= 67:
                            names_seen[(k, names[p])] = names_seen.get((k, names[p]), 0) + 1
    print("HUBSCAN 1 files %d chunks %d sections %d" % (files, read_chunks, read_sections))
    print("TOPS x %d %d z %d %d base %d" % (TOPS_X[0], TOPS_X[1], TOPS_Z[0], TOPS_Z[1], Y0))
    for z in range(TOPS_Z[0], TOPS_Z[1] + 1):
        row = "".join(code(tops[(x, z)]) if (x, z) in tops else "." for x in range(TOPS_X[0], TOPS_X[1] + 1))
        print("z %d %s" % (z, row))
    for title, least in (("ALL", 2), ("HARD", 4)):
        print("ROOM %s x %d %d z %d %d y %d %d base %d" % (title, ROOM_X[0], ROOM_X[1], ROOM_Z[0], ROOM_Z[1],
                                                         ROOM_Y[0], ROOM_Y[1], Y0))
        for x in range(ROOM_X[0], ROOM_X[1] + 1):
            fields = []
            for z in range(ROOM_Z[0], ROOM_Z[1] + 1):
                column = room.get((x, z), {})
                ys = sorted(y for y, k in column.items() if k >= least)
                runs = ""
                start = prev = None
                for y in ys:
                    if start is None:
                        start = prev = y
                    elif y == prev + 1:
                        prev = y
                    else:
                        runs += code(start) + code(prev)
                        start = prev = y
                if start is not None:
                    runs += code(start) + code(prev)
                fields.append(runs or "-")
            print("x %d %s" % (x, " ".join(fields)))
    print("NAMES kind 2 thin 3 leaves 4 hard, blocks from y 67 up inside the ROOM box")
    for (k, name), count in sorted(names_seen.items(), key=lambda e: -e[1])[:70]:
        print("n %d %s %d" % (k, name.split(":", 1)[-1], count))
    print("HUBSCAN END")
    return 0


if __name__ == "__main__":
    sys.exit(main())
