#!/usr/bin/env python3
"""Mining Isle ore rework (mmo-r, world "world"), 2026-12-03.

Reads the region files under the isle footprint, finds every ore vein in the rock and
  * thins them a little (whole veins go back to the rock around them),
  * layers them by depth (deeper = better ore), with no diamond and no netherite on the isle,
  * keeps each vein's shape and its stone/deepslate look; a vein whose ore already fits its depth stays as it is.
Only ore blocks (and diamond/netherite blocks sitting in the rock) change. Every other block, entity, light and
height map stays byte for byte. Ore that does not sit in natural rock (a display, a cabinet, a build) is left alone
and listed.

  python3 isle_ores.py <world dir>                     dry run: report only, writes nothing
  python3 isle_ores.py <world dir> --apply --backup D  copies the touched region files to D, then rewrites them
                                                       (server must be stopped) and checks the result

Options: --thin 0.15  --seed 20261203  --no-emerald (emerald stays deep by default, Robb 2026-12-03)  --report <file>
"""
import argparse
import array
import collections
import io
import math
import os
import random
import shutil
import struct
import sys
import zlib

# ---------------------------------------------------------------- footprint (AetherionMining config mine-isle-footprint)
X0, X1, Z0, Z1, Y0, Y1 = -104, 198, 410, 710, -64, 200
# depth bands (config mine-isle.depth): surface >= 82, galleries 56..81, deep works 26..55, undercroft < 26
BANDS = ('surface', 'galleries', 'deep_works', 'undercroft')


def band_of(y):
    if y >= 82:
        return 'surface'
    if y >= 56:
        return 'galleries'
    if y >= 26:
        return 'deep_works'
    return 'undercroft'


# target share of each band's ore (blocks), after thinning. Order = ore tier (HarvestRules mining power:
# coal 8, copper 14, iron 24, redstone 30, gold 42, lapis 48, emerald 140).
# The isle's ore is cut into five depth layers of equal ore volume (top 20 % of the ore by height ... bottom 20 %),
# so every tier gets its share wherever the rock actually is (3/4 of the isle's ore lies below y 26).
# Overall: coal 13, copper 13, iron 26, redstone 15, gold 17, lapis 12, emerald ~3.6 (bottom layer only).
LAYERS = [
    {'coal': 45, 'copper': 40, 'iron': 15},
    {'coal': 15, 'copper': 20, 'iron': 50, 'redstone': 15},
    {'coal': 5, 'copper': 5, 'iron': 45, 'redstone': 25, 'gold': 20},
    {'iron': 20, 'redstone': 20, 'gold': 35, 'lapis': 25},
    {'gold': 30, 'lapis': 35, 'redstone': 17, 'emerald': 18},
]
LAYER_NO_EMERALD = {'gold': 36, 'lapis': 44, 'redstone': 20}
MIX = {
    'surface': {'coal': 55, 'copper': 35, 'iron': 10},
    'galleries': {'iron': 40, 'copper': 25, 'coal': 15, 'redstone': 20},
    'deep_works': {'iron': 20, 'redstone': 30, 'gold': 30, 'lapis': 20},
    'undercroft': {'gold': 45, 'lapis': 40, 'redstone': 15},
}
MIX_EMERALD = {'gold': 40, 'lapis': 32, 'redstone': 13, 'emerald': 15}
# a diamond / netherite (/ emerald) block sitting in the rock becomes this dense block
DENSE = {'surface': 'coal_block', 'galleries': 'raw_iron_block', 'deep_works': 'raw_gold_block',
         'undercroft': 'lapis_block'}

ORE_KINDS = ('coal', 'copper', 'iron', 'gold', 'redstone', 'lapis', 'diamond', 'emerald')
ORE = {}
for _k in ORE_KINDS:
    ORE['minecraft:%s_ore' % _k] = (_k, False)
    ORE['minecraft:deepslate_%s_ore' % _k] = (_k, True)
ORE['minecraft:nether_quartz_ore'] = ('quartz', None)
ORE['minecraft:nether_gold_ore'] = ('nether_gold', None)
ORE['minecraft:ancient_debris'] = ('ancient_debris', None)
BAD_BLOCKS = {'minecraft:diamond_block', 'minecraft:netherite_block'}
AIRS = {'minecraft:air', 'minecraft:cave_air', 'minecraft:void_air'}
NATURAL = {'minecraft:' + n for n in (
    'stone', 'deepslate', 'cobbled_deepslate', 'tuff', 'andesite', 'diorite', 'granite', 'calcite',
    'dripstone_block', 'pointed_dripstone', 'gravel', 'dirt', 'coarse_dirt', 'rooted_dirt', 'cobblestone',
    'mossy_cobblestone', 'smooth_basalt', 'basalt', 'blackstone', 'netherrack', 'bedrock', 'clay', 'moss_block',
    'amethyst_block', 'budding_amethyst', 'magma_block', 'obsidian', 'sandstone', 'terracotta', 'packed_ice')}
HOST_OK = NATURAL - {'minecraft:bedrock', 'minecraft:pointed_dripstone', 'minecraft:amethyst_block',
                     'minecraft:budding_amethyst', 'minecraft:magma_block', 'minecraft:obsidian'}
N6 = ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))
N26 = tuple((a, b, c) for a in (-1, 0, 1) for b in (-1, 0, 1) for c in (-1, 0, 1) if (a, b, c) != (0, 0, 0))


# ---------------------------------------------------------------- lossless NBT (strings kept as raw bytes)
class NBT:
    @staticmethod
    def read(buf):
        r = io.BytesIO(buf)
        t = r.read(1)[0]
        name = NBT._rstr(r)
        return t, name, NBT._payload(r, t)

    @staticmethod
    def _rstr(r):
        n = struct.unpack('>H', r.read(2))[0]
        return r.read(n)

    @staticmethod
    def _payload(r, t):
        if t == 1:
            return struct.unpack('>b', r.read(1))[0]
        if t == 2:
            return struct.unpack('>h', r.read(2))[0]
        if t == 3:
            return struct.unpack('>i', r.read(4))[0]
        if t == 4:
            return struct.unpack('>q', r.read(8))[0]
        if t == 5:
            return r.read(4)  # float/double kept as raw bytes: exact round trip
        if t == 6:
            return r.read(8)
        if t == 7:
            n = struct.unpack('>i', r.read(4))[0]
            return r.read(n)
        if t == 8:
            return NBT._rstr(r)
        if t == 9:
            et = r.read(1)[0]
            n = struct.unpack('>i', r.read(4))[0]
            return (et, [NBT._payload(r, et) for _ in range(n)])
        if t == 10:
            d = {}
            while True:
                tt = r.read(1)[0]
                if tt == 0:
                    return d
                name = NBT._rstr(r)
                d[name] = (tt, NBT._payload(r, tt))
        if t == 11:
            n = struct.unpack('>i', r.read(4))[0]
            return list(struct.unpack('>%di' % n, r.read(4 * n)))
        if t == 12:
            n = struct.unpack('>i', r.read(4))[0]
            return list(struct.unpack('>%dq' % n, r.read(8 * n)))
        raise ValueError('nbt tag %d' % t)

    @staticmethod
    def write(t, name, value):
        w = io.BytesIO()
        w.write(bytes([t]))
        NBT._wstr(w, name)
        NBT._wpayload(w, t, value)
        return w.getvalue()

    @staticmethod
    def _wstr(w, s):
        w.write(struct.pack('>H', len(s)))
        w.write(s)

    @staticmethod
    def _wpayload(w, t, v):
        if t == 1:
            w.write(struct.pack('>b', v))
        elif t == 2:
            w.write(struct.pack('>h', v))
        elif t == 3:
            w.write(struct.pack('>i', v))
        elif t == 4:
            w.write(struct.pack('>q', v))
        elif t in (5, 6):
            w.write(v)
        elif t == 7:
            w.write(struct.pack('>i', len(v)))
            w.write(v)
        elif t == 8:
            NBT._wstr(w, v)
        elif t == 9:
            et, items = v
            w.write(bytes([et]))
            w.write(struct.pack('>i', len(items)))
            for it in items:
                NBT._wpayload(w, et, it)
        elif t == 10:
            for name, (tt, vv) in v.items():
                w.write(bytes([tt]))
                NBT._wstr(w, name)
                NBT._wpayload(w, tt, vv)
            w.write(b'\x00')
        elif t == 11:
            w.write(struct.pack('>i', len(v)))
            w.write(struct.pack('>%di' % len(v), *v))
        elif t == 12:
            w.write(struct.pack('>i', len(v)))
            w.write(struct.pack('>%dq' % len(v), *v))
        else:
            raise ValueError('nbt tag %d' % t)


# ---------------------------------------------------------------- region files
class Region:
    def __init__(self, path):
        self.path = path
        with open(path, 'rb') as fh:
            self.raw = fh.read()
        self.loc = [int.from_bytes(self.raw[i * 4:i * 4 + 3], 'big') for i in range(1024)]
        self.cnt = [self.raw[i * 4 + 3] for i in range(1024)]
        self.ts = self.raw[4096:8192] if len(self.raw) >= 8192 else bytes(4096)
        self.new = {}  # index -> compressed payload bytes (type byte + data) for rewritten chunks

    def payload(self, i):
        off = self.loc[i]
        if not off:
            return None
        s = off * 4096
        length = int.from_bytes(self.raw[s:s + 4], 'big')
        return self.raw[s + 4:s + 4 + length]  # compression byte + data

    def chunk(self, i):
        p = self.payload(i)
        if p is None:
            return None, None
        ctype = p[0]
        if ctype & 0x80:
            return 'external', ctype
        if ctype == 1:
            import gzip
            data = gzip.decompress(p[1:])
        elif ctype == 2:
            data = zlib.decompress(p[1:])
        elif ctype == 3:
            data = p[1:]
        else:
            return 'unsupported', ctype
        return NBT.read(data), ctype

    def set_chunk(self, i, tree, ctype):
        data = NBT.write(*tree)
        if ctype == 3:
            self.new[i] = bytes([3]) + data
        else:
            self.new[i] = bytes([2]) + zlib.compress(data, 6)

    def build(self):
        head = bytearray(4096)
        body = bytearray()
        sector = 2
        for i in range(1024):
            if i in self.new:
                p = self.new[i]
            else:
                p = self.payload(i)
            if p is None:
                continue
            blob = len(p).to_bytes(4, 'big') + p
            n = (len(blob) + 4095) // 4096
            if n > 255:
                raise RuntimeError('chunk %d too large for the region file (%d sectors)' % (i, n))
            head[i * 4:i * 4 + 3] = sector.to_bytes(3, 'big')
            head[i * 4 + 3] = n
            body += blob + bytes(n * 4096 - len(blob))
            sector += n
        return bytes(head) + self.ts + bytes(body)


def tag(c, key):
    v = c.get(key.encode())
    return None if v is None else v[1]


def decode_section(sec):
    bs = tag(sec, 'block_states')
    if bs is None:
        return None
    pal_raw = tag(bs, 'palette')[1]
    names = [tag(p, 'Name').decode() for p in pal_raw]
    longs = tag(bs, 'data')
    if longs and len(names) > 1:
        bits = max(4, math.ceil(math.log2(len(names))))
        per = 64 // bits
        mask = (1 << bits) - 1
        idx = array.array('H', bytes(8192))
        n = 0
        for L in longs:
            L &= 0xFFFFFFFFFFFFFFFF
            for _ in range(per):
                if n >= 4096:
                    break
                idx[n] = L & mask
                L >>= bits
                n += 1
    else:
        idx = None
    return pal_raw, names, idx


def encode_section(sec, entries):
    """entries: list of 4096 palette compounds (dicts), shared objects allowed. Rebuilds palette + data."""
    keyof = {}
    pal = []
    idx = []
    for e in entries:
        k = NBT.write(10, b'', e)
        j = keyof.get(k)
        if j is None:
            j = len(pal)
            keyof[k] = j
            pal.append(e)
        idx.append(j)
    bs = tag(sec, 'block_states')
    bs[b'palette'] = (9, (10, pal))
    if len(pal) == 1:
        bs.pop(b'data', None)
        return
    bits = max(4, math.ceil(math.log2(len(pal))))
    per = 64 // bits
    longs = [0] * ((4096 + per - 1) // per)
    for n, j in enumerate(idx):
        longs[n // per] |= j << ((n % per) * bits)
    longs = [v - (1 << 64) if v >= (1 << 63) else v for v in longs]
    bs[b'data'] = (12, longs)


class World:
    def __init__(self, world_dir):
        self.rd = os.path.join(world_dir, 'region')
        self.regions = {}
        self.chunks = {}   # (cx, cz) -> dict(region, index, tree, ctype, sections{y: [sec, pal_raw, names, idx]})
        self.problems = []

    def region(self, rx, rz):
        key = (rx, rz)
        if key not in self.regions:
            p = os.path.join(self.rd, 'r.%d.%d.mca' % (rx, rz))
            self.regions[key] = Region(p) if os.path.isfile(p) else None
        return self.regions[key]

    def chunk(self, cx, cz):
        key = (cx, cz)
        if key in self.chunks:
            return self.chunks[key]
        res = None
        reg = self.region(cx >> 5, cz >> 5)
        if reg is not None:
            i = (cx & 31) + (cz & 31) * 32
            tree, ctype = reg.chunk(i)
            if tree in ('external', 'unsupported'):
                self.problems.append('chunk %d %d: %s compression %s, read and left alone' % (cx, cz, tree, ctype))
            elif tree is not None:
                secs = {}
                for sec in tag(tree[2], 'sections')[1]:
                    d = decode_section(sec)
                    if d is not None:
                        secs[tag(sec, 'Y')] = [sec] + list(d)
                res = {'region': reg, 'index': i, 'tree': tree, 'ctype': ctype, 'sections': secs}
        self.chunks[key] = res
        return res

    def block(self, x, y, z):
        c = self.chunk(x >> 4, z >> 4)
        if c is None:
            return None
        s = c['sections'].get(y >> 4)
        if s is None:
            return 'minecraft:air'
        _, _, names, idx = s
        if idx is None:
            return names[0]
        return names[idx[((y & 15) * 16 + (z & 15)) * 16 + (x & 15)]]


# ---------------------------------------------------------------- the rework
def open_face(w, x, y, z):
    return any(w.block(x + a, y + b, z + c) in AIRS for a, b, c in N6)


def run(args):
    w = World(args.world)
    if not os.path.isdir(w.rd):
        print('no region folder in', args.world)
        return 2
    mix = {b: dict(m) for b, m in MIX.items()}
    if args.keep_emerald:
        mix['undercroft'] = dict(MIX_EMERALD)
    allowed_everywhere = set(k for m in mix.values() for k in m)
    bad_dense = set(BAD_BLOCKS)
    if not args.keep_emerald:
        bad_dense.add('minecraft:emerald_block')

    # 1. collect ore + bad dense blocks + stray bedrock in the footprint
    ores = {}
    dense = {}
    bedrock = collections.Counter()
    for cx in range(X0 >> 4, (X1 >> 4) + 1):
        for cz in range(Z0 >> 4, (Z1 >> 4) + 1):
            c = w.chunk(cx, cz)
            if c is None:
                continue
            for sy, (sec, pal_raw, names, idx) in c['sections'].items():
                if (sy + 1) * 16 <= Y0 or sy * 16 > Y1:
                    continue
                hit = [n in ORE or n in bad_dense or n == 'minecraft:bedrock' for n in names]
                if not any(hit):
                    continue
                for n in range(4096):
                    j = idx[n] if idx is not None else 0
                    if not hit[j]:
                        continue
                    x = cx * 16 + (n & 15)
                    z = cz * 16 + ((n >> 4) & 15)
                    y = sy * 16 + (n >> 8)
                    if not (X0 <= x <= X1 and Z0 <= z <= Z1 and Y0 <= y <= Y1):
                        continue
                    name = names[j]
                    if name in ORE:
                        ores[(x, y, z)] = name
                    elif name in bad_dense:
                        dense[(x, y, z)] = name
                    elif y > -60:
                        bedrock[band_of(y)] += 1

    # 2. veins = 26-connected ore of one kind
    seen = set()
    veins = []
    for p, name in ores.items():
        if p in seen:
            continue
        kind = ORE[name][0]
        comp = []
        stack = [p]
        seen.add(p)
        while stack:
            q = stack.pop()
            comp.append(q)
            for a, b, c in N26:
                r = (q[0] + a, q[1] + b, q[2] + c)
                if r not in seen and r in ores and ORE[ores[r]][0] == kind:
                    seen.add(r)
                    stack.append(r)
        comp.sort()
        veins.append({'kind': kind, 'blocks': comp})
    veins.sort(key=lambda v: v['blocks'][0])

    # 3. in the rock or a display?
    for v in veins:
        rock = other = 0
        for (x, y, z) in v['blocks']:
            for a, b, c in N6:
                n = w.block(x + a, y + b, z + c)
                if n is None or n in AIRS or n in ORE or 'water' in n or 'lava' in n:
                    continue
                if n in NATURAL:
                    rock += 1
                else:
                    other += 1
        v['rock'] = rock > 0 and rock >= other
        v['band'] = band_of(round(sum(q[1] for q in v['blocks']) / len(v['blocks'])))

    rng = random.Random(args.seed)
    plan = {}   # pos -> new block name (or None for 'leave')
    # diamond / debris outside the rock but underground (in a mine build, by a cave) is mineable and regrows: it is
    # treated like rock ore. Above y 82 (the town, offices) it stays and is listed.
    for v in veins:
        if not v['rock'] and v['kind'] in ('diamond', 'ancient_debris') and max(q[1] for q in v['blocks']) < 82:
            v['rock'] = True
            v['was_decor'] = True
    decor = [v for v in veins if not v['rock']]
    rockv = [v for v in veins if v['rock']]
    layers = [dict(m) for m in LAYERS]
    if not args.keep_emerald:
        layers[-1] = dict(LAYER_NO_EMERALD)
    # depth layers of equal ore volume, by each vein's mean height (top first)
    for v in rockv:
        v['my'] = sum(q[1] for q in v['blocks']) / float(len(v['blocks']))
    by_height = sorted(rockv, key=lambda v: (-v['my'], v['blocks'][0]))
    all_blocks = sum(len(v['blocks']) for v in rockv)
    acc = 0
    layer_y = [[None, None] for _ in layers]
    for v in by_height:
        li = min(len(layers) - 1, int(acc * len(layers) / max(1, all_blocks)))
        v['layer'] = li
        acc += len(v['blocks'])
        lo, hi = layer_y[li]
        layer_y[li] = [v['my'] if lo is None else min(lo, v['my']), v['my'] if hi is None else max(hi, v['my'])]
    allowed_everywhere = set(k for m in layers for k in m)

    def host_of(x, y, z, deep):
        cnt = collections.Counter()
        for a, b, c in N6:
            n = w.block(x + a, y + b, z + c)
            if n in HOST_OK:
                cnt[n] += 1
        if cnt:
            best = max(cnt.values())
            for pref in ('minecraft:deepslate' if deep else 'minecraft:stone',
                         'minecraft:stone' if deep else 'minecraft:deepslate'):
                if cnt.get(pref) == best:
                    return pref
            return sorted(n for n, k in cnt.items() if k == best)[0]
        return 'minecraft:deepslate' if deep else 'minecraft:stone'

    def deep_of(v):
        flags = [ORE[ores[p]][1] for p in v['blocks']]
        if all(f is not None for f in flags):
            return None  # keep each block's own look
        cnt = collections.Counter()
        for (x, y, z) in v['blocks']:
            for a, b, c in N6:
                n = w.block(x + a, y + b, z + c)
                if n in ('minecraft:deepslate', 'minecraft:cobbled_deepslate', 'minecraft:tuff'):
                    cnt['d'] += 1
                elif n in HOST_OK:
                    cnt['s'] += 1
        return cnt['d'] > cnt['s']

    stats = {'removed': collections.Counter(), 'changed': collections.Counter(), 'kept': collections.Counter()}
    for li in range(len(layers)):
        bv = [v for v in rockv if v['layer'] == li]
        total = sum(len(v['blocks']) for v in bv)
        if not total:
            continue
        allowed = layers[li]
        # thinning: veins whose ore does not belong here go first, then any, until the share is reached
        order = list(bv)
        rng.shuffle(order)
        order.sort(key=lambda v: 0 if v['kind'] not in allowed else 1)
        goal = int(round(total * args.thin))
        removed = 0
        keep = []
        for v in order:
            if removed < goal and removed + len(v['blocks']) <= goal + max(3, goal // 50):
                v['fate'] = 'remove'
                removed += len(v['blocks'])
            else:
                keep.append(v)
        left = total - removed
        wsum = float(sum(allowed.values()))
        quota = {k: left * s / wsum for k, s in allowed.items()}
        # pass 1: a vein whose ore fits this depth stays, while that ore has room
        rng.shuffle(keep)
        rest = []
        for v in keep:
            n = len(v['blocks'])
            if v['kind'] in quota and quota[v['kind']] >= n * 0.5:
                v['fate'] = v['kind']
                quota[v['kind']] -= n
            else:
                rest.append(v)
        # pass 2: the others take the ore with the most room left (big veins first)
        rest.sort(key=lambda v: (-len(v['blocks']), v['blocks'][0]))
        for v in rest:
            k = max(sorted(quota), key=lambda kk: quota[kk])
            v['fate'] = k
            quota[k] -= len(v['blocks'])

    for v in rockv:
        fate = v['fate']
        if fate == 'remove':
            for (x, y, z) in v['blocks']:
                plan[(x, y, z)] = host_of(x, y, z, bool(ORE[ores[(x, y, z)]][1]))
            stats['removed'][v['kind']] += len(v['blocks'])
            continue
        if fate == v['kind']:
            stats['kept'][fate] += len(v['blocks'])
            continue
        stats['changed']['%s>%s' % (v['kind'], fate)] += len(v['blocks'])
        dv = deep_of(v)
        for p in v['blocks']:
            deep = ORE[ores[p]][1] if dv is None else dv
            plan[p] = 'minecraft:%s%s_ore' % ('deepslate_' if deep else '', fate)

    # diamond / netherite (/ emerald) blocks: in the rock -> the band's dense block; anywhere else -> listed
    dense_rock, dense_decor = collections.Counter(), []
    for (x, y, z), name in sorted(dense.items()):
        rock = sum(1 for a, b, c in N6 if w.block(x + a, y + b, z + c) in NATURAL or
                   w.block(x + a, y + b, z + c) in ORE)
        if rock >= 3:
            plan[(x, y, z)] = 'minecraft:' + DENSE[band_of(y)]
            dense_rock[name.split(':')[1]] += 1
        else:
            dense_decor.append((name.split(':')[1], x, y, z))

    # 4. report
    def after_name(p, name):
        return plan.get(p, name)

    def tally(getname):
        blocks = collections.defaultdict(collections.Counter)
        faces = collections.Counter()
        for p, name in ores.items():
            n = getname(p, name)
            if n not in ORE:
                continue
            k = ORE[n][0]
            blocks[band_of(p[1])][k] += 1
        return blocks

    before = tally(lambda p, n: n)
    after = tally(after_name)
    out = []
    pr = out.append
    pr('Mining Isle ore rework  (%s)  thin=%.2f seed=%d emerald=%s' % (
        'APPLY' if args.apply else 'dry run', args.thin, args.seed, 'kept deep' if args.keep_emerald else 'off'))
    pr('footprint x %d..%d  z %d..%d  y %d..%d, chunks read %d' % (
        X0, X1, Z0, Z1, Y0, Y1, sum(1 for c in w.chunks.values() if c)))
    for prob in w.problems:
        pr('  ! ' + prob)
    pr('ore blocks per band (before -> after):')
    for band in BANDS:
        kinds = sorted(set(before[band]) | set(after[band]), key=lambda k: (ORE_KINDS + ('quartz', 'nether_gold', 'ancient_debris')).index(k))
        pr('  %-11s %6d -> %6d   %s' % (band, sum(before[band].values()), sum(after[band].values()),
                                     '  '.join('%s %d->%d' % (k, before[band][k], after[band][k]) for k in kinds)))
    tb = collections.Counter()
    ta = collections.Counter()
    for band in BANDS:
        tb.update(before[band])
        ta.update(after[band])
    pr('  total       %6d -> %6d' % (sum(tb.values()), sum(ta.values())))
    pr('  by kind: ' + '  '.join('%s %d->%d' % (k, tb[k], ta[k]) for k in sorted(set(tb) | set(ta))))
    for li, (lo, hi) in enumerate(layer_y):
        if lo is None:
            continue
        lt = collections.Counter()
        for v in rockv:
            if v['layer'] == li:
                for p in v['blocks']:
                    n = after_name(p, ores[p])
                    if n in ORE:
                        lt[ORE[n][0]] += 1
        pr('  layer %d  y %5.1f..%5.1f  after: %s' % (li + 1, hi, lo, '  '.join('%s %d' % kv for kv in lt.most_common())))
    pr('underground diamond/debris outside the rock, reworked too: %d blocks' % sum(
        len(v['blocks']) for v in rockv if v.get('was_decor')))
    pr('veins: %d in the rock, %d not in the rock (left alone)' % (len(rockv), len(decor)))
    pr('blocks: removed %d, ore changed %d, kept %d' % (
        sum(stats['removed'].values()), sum(stats['changed'].values()), sum(stats['kept'].values())))
    pr('  removed by kind: ' + ', '.join('%s %d' % kv for kv in sorted(stats['removed'].items())))
    pr('  changed: ' + ', '.join('%s %d' % kv for kv in sorted(stats['changed'].items(), key=lambda kv: -kv[1])))
    pr('dense blocks in the rock changed: %s' % (dict(dense_rock) or '-'))
    pr('dense blocks left alone (not in rock): %d %s' % (len(dense_decor), dense_decor[:20]))
    dk = collections.Counter()
    for v in decor:
        dk[v['kind']] += len(v['blocks'])
    pr('ore not in the rock (left alone): %s' % (dict(dk) or '-'))
    for v in decor:
        if v['kind'] in ('diamond', 'ancient_debris', 'emerald') and (v['kind'] != 'emerald' or not args.keep_emerald):
            pr('  ! %s x%d at %s (a display? stays)' % (v['kind'], len(v['blocks']), v['blocks'][0]))
    pr('bedrock above y -60 in the footprint (report only): %s' % (dict(bedrock) or '-'))
    # open faces, a sample-free exact count
    fb = collections.Counter()
    fa = collections.Counter()
    for p, name in ores.items():
        if open_face(w, *p):
            fb[ORE[name][0]] += 1
            n = after_name(p, name)
            if n in ORE:
                fa[ORE[n][0]] += 1
    pr('open ore faces: ' + '  '.join('%s %d->%d' % (k, fb[k], fa[k]) for k in sorted(set(fb) | set(fa))))
    rock_after = collections.Counter()
    for v in rockv:
        for p in v['blocks']:
            n = after_name(p, ores[p])
            if n in ORE:
                rock_after[ORE[n][0]] += 1
    left_bad = sorted(k for k in rock_after if k in ('diamond', 'ancient_debris')
                      or (k == 'emerald' and not args.keep_emerald))
    pr('diamond/netherite left in the rock after: %s' % ('none' if not left_bad else left_bad))

    report = '\n'.join(out)
    print(report)
    if args.report:
        with open(args.report, 'w') as fh:
            fh.write(report + '\n')
    if not args.apply:
        print('dry run, nothing written (%d blocks would change)' % len(plan))
        return 0

    # 5. write
    if left_bad:
        print('!! not written: bad ore would stay')
        return 1
    if not args.backup:
        print('!! --apply needs --backup <dir>')
        return 2
    if w.problems and any(True for _ in w.problems):
        pass  # external / unsupported chunks were left alone; their ore stays in the plan only if read
    by_chunk = collections.defaultdict(dict)
    for (x, y, z), name in plan.items():
        by_chunk[(x >> 4, z >> 4)][(x, y, z)] = name
    touched = set()
    for (cx, cz), changes in by_chunk.items():
        c = w.chunk(cx, cz)
        by_sec = collections.defaultdict(list)
        for p, name in changes.items():
            by_sec[p[1] >> 4].append((p, name))
        for sy, items in by_sec.items():
            sec, pal_raw, names, idx = c['sections'][sy]
            entries = [pal_raw[idx[n] if idx is not None else 0] for n in range(4096)]
            for (x, y, z), name in items:
                e = {b'Name': (8, name.encode())}
                if 'redstone_ore' in name:
                    e[b'Properties'] = (10, {b'lit': (8, b'false')})
                entries[((y & 15) * 16 + (z & 15)) * 16 + (x & 15)] = e
            encode_section(sec, entries)
        c['region'].set_chunk(c['index'], c['tree'], c['ctype'])
        touched.add(c['region'])
    os.makedirs(args.backup, exist_ok=True)
    for reg in sorted(touched, key=lambda r: r.path):
        dst = os.path.join(args.backup, os.path.basename(reg.path))
        if not os.path.exists(dst):
            shutil.copy2(reg.path, dst)
        if open(dst, 'rb').read() != reg.raw:
            print('!! backup of %s differs from what was read - nothing written' % os.path.basename(reg.path))
            return 1
    for reg in sorted(touched, key=lambda r: r.path):
        data = reg.build()
        tmp = reg.path + '.isle-tmp'
        with open(tmp, 'wb') as fh:
            fh.write(data)
            fh.flush()
            os.fsync(fh.fileno())
        shutil.copystat(reg.path, tmp)
        os.replace(tmp, reg.path)
        print('written %s (%d chunks rewritten)' % (os.path.basename(reg.path), len(reg.new)))

    # 6. check: every block of every rewritten chunk is the old one unless planned, and the rest of each file is equal
    v = World(args.world)
    bad = 0
    for (cx, cz) in by_chunk:
        old = w.chunks[(cx, cz)]
        new = v.chunk(cx, cz)
        if old['tree'][2].keys() != new['tree'][2].keys():
            print('!! chunk %d %d: top level tags differ' % (cx, cz))
            bad += 1
        for sy, (sec, pal_raw, names, idx) in new['sections'].items():
            osec = old['sections'].get(sy)
            for n in range(4096):
                x = cx * 16 + (n & 15)
                z = cz * 16 + ((n >> 4) & 15)
                y = sy * 16 + (n >> 8)
                got = names[idx[n] if idx is not None else 0]
                want = plan.get((x, y, z))
                if want is None:
                    _, _, onames, oidx = osec
                    want = None
                    if (x, y, z) in ores or (x, y, z) in dense:
                        want = ores.get((x, y, z)) or dense.get((x, y, z))
                    else:
                        want = onames[oidx[n] if oidx is not None else 0]
                if got != want:
                    bad += 1
                    if bad < 10:
                        print('!! %d %d %d is %s, want %s' % (x, y, z, got, want))
    for reg in touched:
        nr = v.region(*[int(t) for t in os.path.basename(reg.path)[2:-4].split('.')])
        for i in range(1024):
            if i not in reg.new and reg.payload(i) != nr.payload(i):
                print('!! %s chunk %d changed but was not planned' % (os.path.basename(reg.path), i))
                bad += 1
    print('CHECK %s: %d planned blocks, %d mismatches' % ('OK' if bad == 0 else 'FAILED', len(plan), bad))
    return 0 if bad == 0 else 1


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('world')
    ap.add_argument('--apply', action='store_true')
    ap.add_argument('--backup')
    ap.add_argument('--thin', type=float, default=0.15)
    ap.add_argument('--seed', type=int, default=20261203)
    ap.add_argument('--no-emerald', dest='keep_emerald', action='store_false')
    ap.add_argument('--report')
    sys.exit(run(ap.parse_args()))


if __name__ == '__main__':
    main()
