#!/usr/bin/env python3
"""Read-only survey for the island jump pads: reads copies of the world's region files and tries flight curves
against the real terrain, the way IslandLaunchPads does at start-up. Prints small text only.

usage: python survey_pads.py <folder with r.X.Z.mca copies>
"""
import math
import os
import re
import struct
import sys
import zlib
import gzip

PADS = [
    # id, pad min (x y z), pad max (x y z), target (x y z)
    ("origin_to_mining", (20, 54, 304), (24, 54, 306), (53.5, 91.0, 482.5)),
    ("mining_to_origin", (52, 89, 481), (55, 89, 483), (22.5, 56.0, 305.5)),
    ("origin_to_forage", (435, 54, -237), (441, 56, -231), (559.5, 90.0, -208.0)),
    ("forage_to_origin", (558, 89, -211), (560, 89, -206), (438.5, 57.0, -233.5)),
    ("origin_to_farming", (-296, 54, 339), (-292, 54, 340), (-303.5, 107.0, 483.0)),
    ("farming_to_origin", (-305, 106, 482), (-301, 106, 483), (-294.5, 55.0, 339.5)),
    ("origin_to_fishing", (-368, 62, -489), (-363, 62, -488), (-380.0, 90.0, -815.5)),
    ("fishing_to_origin", (-382, 89, -816), (-378, 89, -815), (-365.5, 63.0, -488.5)),
]
DETAIL = {"origin_to_mining", "mining_to_origin"}

# ---------------------------------------------------------------- nbt


def _nbt_payload(buf, pos, tag):
    if tag == 1:
        return buf[pos] - 256 if buf[pos] > 127 else buf[pos], pos + 1
    if tag == 2:
        return struct.unpack_from(">h", buf, pos)[0], pos + 2
    if tag == 3:
        return struct.unpack_from(">i", buf, pos)[0], pos + 4
    if tag == 4:
        return struct.unpack_from(">q", buf, pos)[0], pos + 8
    if tag == 5:
        return struct.unpack_from(">f", buf, pos)[0], pos + 4
    if tag == 6:
        return struct.unpack_from(">d", buf, pos)[0], pos + 8
    if tag == 7:
        n = struct.unpack_from(">i", buf, pos)[0]
        return None, pos + 4 + n
    if tag == 8:
        n = struct.unpack_from(">H", buf, pos)[0]
        return buf[pos + 2:pos + 2 + n].decode("utf-8", "replace"), pos + 2 + n
    if tag == 9:
        inner = buf[pos]
        n = struct.unpack_from(">i", buf, pos + 1)[0]
        pos += 5
        out = []
        for _ in range(n):
            v, pos = _nbt_payload(buf, pos, inner)
            out.append(v)
        return out, pos
    if tag == 10:
        out = {}
        while True:
            t = buf[pos]
            pos += 1
            if t == 0:
                return out, pos
            n = struct.unpack_from(">H", buf, pos)[0]
            name = buf[pos + 2:pos + 2 + n].decode("utf-8", "replace")
            pos += 2 + n
            v, pos = _nbt_payload(buf, pos, t)
            out[name] = v
    if tag == 11:
        n = struct.unpack_from(">i", buf, pos)[0]
        return None, pos + 4 + 4 * n
    if tag == 12:
        n = struct.unpack_from(">i", buf, pos)[0]
        return struct.unpack_from(">%dQ" % n, buf, pos + 4), pos + 4 + 8 * n
    raise ValueError("nbt tag %d" % tag)


def nbt_root(buf):
    if buf[0] != 10:
        raise ValueError("root is not a compound")
    n = struct.unpack_from(">H", buf, 1)[0]
    v, _ = _nbt_payload(buf, 3 + n, 10)
    return v


# ---------------------------------------------------------------- world


class World:
    def __init__(self, folder):
        self.folder = folder
        self.regions = {}
        self.chunks = {}
        self.missing = set()
        self.notes = set()

    def _region(self, rx, rz):
        key = (rx, rz)
        if key not in self.regions:
            path = os.path.join(self.folder, "r.%d.%d.mca" % (rx, rz))
            data = None
            if os.path.isfile(path):
                with open(path, "rb") as fh:
                    data = fh.read()
            else:
                self.notes.add("region file r.%d.%d.mca is not in the folder" % (rx, rz))
            self.regions[key] = data
        return self.regions[key]

    def _chunk(self, cx, cz):
        key = (cx, cz)
        if key in self.chunks:
            return self.chunks[key]
        sections = None
        data = self._region(cx >> 5, cz >> 5)
        if data is not None and len(data) >= 8192:
            i = 4 * ((cx & 31) + (cz & 31) * 32)
            off = (data[i] << 16) | (data[i + 1] << 8) | data[i + 2]
            if off and data[i + 3]:
                start = off * 4096
                length = struct.unpack_from(">i", data, start)[0]
                kind = data[start + 4]
                raw = data[start + 5:start + 4 + length]
                try:
                    if kind == 2:
                        raw = zlib.decompress(raw)
                    elif kind == 1:
                        raw = gzip.decompress(raw)
                    elif kind == 3:
                        pass
                    else:
                        raise ValueError("compression type %d" % kind)
                    root = nbt_root(raw)
                    if str(root.get("Status", "")).endswith("full"):
                        sections = {}
                        for sec in root.get("sections", []):
                            states = sec.get("block_states")
                            if not states:
                                continue
                            palette = [p.get("Name", "minecraft:air") + _layers(p) for p in states.get("palette", [])]
                            sections[sec.get("Y")] = (palette, states.get("data"))
                    else:
                        self.notes.add("a chunk on the way is not fully generated")
                except Exception as e:  # noqa: BLE001
                    self.notes.add("chunk %d %d unreadable: %s" % (cx, cz, e))
        if sections is None:
            self.missing.add(key)
        self.chunks[key] = sections
        return sections

    def block(self, x, y, z):
        sections = self._chunk(x >> 4, z >> 4)
        if sections is None:
            return "minecraft:air"
        sec = sections.get(y >> 4)
        if sec is None:
            return "minecraft:air"
        palette, data = sec
        if len(palette) == 1 or not data:
            return palette[0]
        bits = max(4, (len(palette) - 1).bit_length())
        per = 64 // bits
        idx = ((y & 15) * 16 + (z & 15)) * 16 + (x & 15)
        return palette[(data[idx // per] >> ((idx % per) * bits)) & ((1 << bits) - 1)]


def _layers(p):
    props = p.get("Properties") or {}
    if p.get("Name") == "minecraft:snow":
        return "[layers=%s]" % props.get("layers", "1")
    return ""


PASS_EXACT = {
    "air", "cave_air", "void_air", "water", "lava", "bubble_column", "light", "structure_void", "short_grass", "grass",
    "tall_grass", "fern", "large_fern", "dead_bush", "seagrass", "tall_seagrass", "kelp", "kelp_plant", "vine",
    "glow_lichen", "sculk_vein", "dandelion", "poppy", "blue_orchid", "allium", "azure_bluet", "oxeye_daisy",
    "cornflower", "lily_of_the_valley", "wither_rose", "torchflower", "sunflower", "lilac", "rose_bush", "peony",
    "pitcher_plant", "brown_mushroom", "red_mushroom", "crimson_fungus", "warped_fungus", "crimson_roots",
    "warped_roots", "nether_sprouts", "torch", "wall_torch", "soul_torch", "soul_wall_torch", "redstone_torch",
    "redstone_wall_torch", "lever", "tripwire", "tripwire_hook", "redstone_wire", "fire", "soul_fire", "sugar_cane",
    "wheat", "carrots", "potatoes", "beetroots", "melon_stem", "pumpkin_stem", "attached_melon_stem",
    "attached_pumpkin_stem", "sweet_berry_bush", "cobweb", "nether_portal", "end_portal", "pink_petals",
    "spore_blossom", "hanging_roots", "cave_vines", "cave_vines_plant", "weeping_vines", "weeping_vines_plant",
    "twisting_vines", "twisting_vines_plant", "small_dripleaf", "powder_snow", "rail", "powered_rail",
    "detector_rail", "activator_rail", "snow[layers=1]", "nether_wart", "torchflower_crop", "pitcher_crop",
    "frogspawn", "end_gateway",
}
PASS_RE = re.compile(r"(_tulip|_sapling|_button|_pressure_plate|_sign|_banner|_coral_fan|_coral|_propagule)$")


def passable(name):
    n = name.split(":", 1)[-1]
    return n in PASS_EXACT or bool(PASS_RE.search(n))


# ---------------------------------------------------------------- the pad's curve, as the plugin flies it


def top_of(lo, hi):
    return ((lo[0] + hi[0]) / 2.0 + 0.5, max(lo[1], hi[1]) + 1.0, (lo[2] + hi[2]) / 2.0 + 0.5)


def bump(u, k, apex):
    w = u if apex == 0.5 else u ** (math.log(0.5) / math.log(apex))
    return (4.0 * w * (1.0 - w)) ** k


def point(a, b, h, k, apex, u):
    return (a[0] + (b[0] - a[0]) * u, a[1] + (b[1] - a[1]) * u + h * bump(u, k, apex), a[2] + (b[2] - a[2]) * u)


def fits(world, at):
    for dy in (0.2, 1.5):
        for dx, dz in ((0, 0), (0.45, 0), (-0.45, 0), (0, 0.45), (0, -0.45)):
            x, y, z = math.floor(at[0] + dx), math.floor(at[1] + dy), math.floor(at[2] + dz)
            name = world.block(x, y, z)
            if not passable(name):
                return (name.split(":", 1)[-1], x, y, z)
    return None


def blocked(world, a, b, h, k, apex):
    way = math.hypot(b[0] - a[0], b[2] - a[2])
    steps = max(8, math.ceil(way / 0.7))
    hits = []
    for i in range(1, steps):
        u = i / steps
        if u * way < 2.5 or (1.0 - u) * way < 2.0:
            continue
        hit = fits(world, point(a, b, h, k, apex, u))
        if hit:
            hits.append((round(u * way, 1),) + hit)
    return hits


def lowest(world, a, b, k, apex, base, top=96.0, step=3.0):
    best = None
    h = base
    while h <= base + top:
        hits = blocked(world, a, b, h, k, apex)
        if not hits:
            return h, []
        if best is None or len(hits) < len(best[1]):
            best = (h, hits)
        h += step
    return best


def solid_union(world, x, y, z, px, pz):
    for o in (-0.45, 0.0, 0.45):
        if not passable(world.block(math.floor(x + px * o), y, math.floor(z + pz * o))):
            return True
    return False


def side_view(world, end, other, label):
    way = math.hypot(other[0] - end[0], other[2] - end[2])
    dx, dz = (other[0] - end[0]) / way, (other[2] - end[2]) / way
    px, pz = -dz, dx
    y0 = math.floor(end[1])
    print("  side view at %s (left = 4 blocks behind it, then along the line towards the other end; # solid, . free;"
          " the end stands in column 4, row y=%d)" % (label, y0))
    for y in range(y0 + 26, y0 - 4, -1):
        row = "".join("#" if solid_union(world, end[0] + dx * s, y, end[2] + dz * s, px, pz) else "."
                      for s in range(-4, 34))
        print("   y=%4d %s" % (y, row))


def top_view(world, end, label):
    x0, y0, z0 = math.floor(end[0]), math.floor(end[1]), math.floor(end[2])
    print("  top view at %s, x %d..%d left to right, z %d..%d top to bottom"
          " (# no room to stand, o room and open sky for 40, r room under a roof)" % (label, x0 - 12, x0 + 12,
                                                                                    z0 - 12, z0 + 12))
    for z in range(z0 - 12, z0 + 13):
        row = ""
        for x in range(x0 - 12, x0 + 13):
            room = all(passable(world.block(x, y, z)) for y in (y0, y0 + 1))
            if not room:
                row += "#"
            else:
                sky = all(passable(world.block(x, y, z)) for y in range(y0 + 2, y0 + 41))
                row += "o" if sky else "r"
        print("   z=%5d %s" % (z, row))


def profile(world, a, b):
    way = math.hypot(b[0] - a[0], b[2] - a[2])
    dx, dz = (b[0] - a[0]) / way, (b[2] - a[2]) / way
    px, pz = -dz, dx
    out = []
    s = 0.0
    while s <= way:
        topy = None
        for y in range(200, 0, -1):
            if solid_union(world, a[0] + dx * s, y, a[2] + dz * s, px, pz):
                topy = y
                break
        out.append("%d:%s" % (round(s), "-" if topy is None else topy))
        s += 6.0
    print("  highest solid block along the line (distance:y, - = nothing): " + " ".join(out))


def fmt_hits(hits, n=3):
    return "; ".join("%s at %d %d %d (%.1f along)" % (h[1], h[2], h[3], h[4], h[0]) for h in hits[:n])


def pick(world, a, b):
    """The plugin's rule: the gentle arc first, then the nearest ones under and over it, flatter first."""
    way = math.hypot(b[0] - a[0], b[2] - a[2])
    gentle = max(6.0, min(30.0, way * 0.16))
    best, least = gentle, None
    for i in range(0, 65):
        h = gentle + (-3.0 if i % 2 == 1 else 3.0) * ((i + 1) // 2)
        if h < 6.0:
            continue
        hits = blocked(world, a, b, h, 1.0, 0.5)
        if not hits:
            return h, []
        if least is None or len(hits) < len(least):
            best, least = h, hits
    return best, least


def gap(world, a, b, h):
    """How close the arc comes to anything solid: free cells under the feet and over the head, at the worst spot."""
    way = math.hypot(b[0] - a[0], b[2] - a[2])
    steps = max(8, math.ceil(way / 0.7))
    under, over = 99, 99
    for i in range(1, steps):
        u = i / steps
        if u * way < 2.5 or (1.0 - u) * way < 2.0:
            continue
        x, y, z = point(a, b, h, 1.0, 0.5, u)
        n = 0
        while n < 12 and passable(world.block(math.floor(x), math.floor(y) - 1 - n, math.floor(z))):
            n += 1
        under = min(under, n)
        n = 0
        while n < 12 and passable(world.block(math.floor(x), math.floor(y) + 2 + n, math.floor(z))):
            n += 1
        over = min(over, n)
    return under, over


def main():
    world = World(sys.argv[1])
    for pid, lo, hi, target in PADS:
        a, b = top_of(lo, hi), target
        way = math.hypot(b[0] - a[0], b[2] - a[2])
        gentle = max(6.0, min(30.0, way * 0.16))
        clear = []
        h = gentle
        while h - 3.0 >= 6.0:
            h -= 3.0
        while h <= gentle + 96.0:
            if not blocked(world, a, b, h, 1.0, 0.5):
                clear.append("%d" % round(h))
            h += 3.0
        ph, hits = pick(world, a, b)
        dy = b[1] - a[1]
        print("pad %s: %d along the ground, gentle arc %d" % (pid, round(way), round(gentle)))
        print("  clear heights: " + (" ".join(clear) if clear else "none"))
        if hits:
            print("  PICK %d, touches %d: %s" % (round(ph), len(hits), fmt_hits(hits, 4)))
        else:
            under, over = gap(world, a, b, ph)
            print("  PICK %d, clear; leaves at %.2f up per block, lands at %.2f down per block; least room under the"
                  " feet %d, over the head %d (12 = 12 or more)"
                  % (round(ph), (dy + 4.0 * ph) / way, -(dy - 4.0 * ph) / way, under, over))
    for note in sorted(world.notes):
        print("note: " + note)
    print("chunks read: %d, missing: %d" % (len(world.chunks) - len(world.missing), len(world.missing)))


if __name__ == "__main__":
    main()
