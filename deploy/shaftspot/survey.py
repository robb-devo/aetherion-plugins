#!/usr/bin/env python3
"""Survey of the Mining Isle schematic: free flat spots and small top-view windows, as plain text.

Reads Mining-Eldervale-Island.schem (Sponge v2/v3), needs only the Python standard library, changes nothing.

  python survey.py <file.schem> [out.txt]                 the standard survey (spots + windows)
  python survey.py <file.schem> out.txt win X Z R [...]   only top-view windows round world X Z, radius R
  python survey.py <file.schem> out.txt box X0 Y0 Z0 X1 Y1 Z1   every layer of a small box, top layer first

World coordinates = paste point (22 90 580) + the schematic's own offset + position in the schematic.
"""
import gzip
import struct
import sys
import time
from array import array

PASTE = (22, 90, 580)
EXPECT_OFFSET = (-190, -181, -227)
ISLE = (-98, 192, 417, 703)          # x0 x1 z0 z1 of the island itself
BAND = (84, 125)                     # ground heights that count as "up top"
MARKS = [                            # name, x, z: what a spot's distance is measured to
    ('landing', 53, 486), ('forge', 53, 500), ('lantern_row', 25, 592), ('row_east', 55, 585),
    ('office', -53, 519), ('assay', 15, 660), ('tinkers', 152, 597), ('terraces', 99, 506),
]
KEEP_CLEAR = [(57, 485), (53, 500), (53, 486)]   # lamp warden, forge master, the landing pad itself

SOFT_NAMES = {
    'air', 'cave_air', 'void_air', 'short_grass', 'grass', 'tall_grass', 'fern', 'large_fern', 'dead_bush',
    'dandelion', 'poppy', 'blue_orchid', 'allium', 'azure_bluet', 'oxeye_daisy', 'cornflower',
    'lily_of_the_valley', 'sunflower', 'lilac', 'rose_bush', 'peony', 'snow', 'vine', 'glow_lichen',
    'moss_carpet', 'torch', 'wall_torch', 'soul_torch', 'soul_wall_torch', 'lantern', 'soul_lantern', 'chain',
    'cobweb', 'sweet_berry_bush', 'pink_petals', 'brown_mushroom', 'red_mushroom', 'hanging_roots',
    'spore_blossom', 'azalea', 'flowering_azalea', 'light', 'string', 'tripwire',
}
SOFT_ENDS = ('_leaves', '_sapling', '_tulip', '_carpet', '_button', '_pressure_plate', '_sign', '_banner')
PLANTS = {'short_grass', 'grass', 'tall_grass', 'fern', 'large_fern', 'dead_bush', 'dandelion', 'poppy',
          'blue_orchid', 'allium', 'azure_bluet', 'oxeye_daisy', 'cornflower', 'lily_of_the_valley', 'snow',
          'moss_carpet', 'pink_petals', 'brown_mushroom', 'red_mushroom', 'sweet_berry_bush'}
NATURAL = {'grass_block', 'dirt', 'coarse_dirt', 'rooted_dirt', 'podzol', 'moss_block', 'dirt_path', 'gravel',
           'sand', 'mud', 'packed_mud', 'mycelium', 'clay', 'farmland'}
NOT_FULL = ('slab', 'stairs', 'fence', 'wall', 'door', 'glass', 'pane', 'bars', 'campfire', 'chest', 'barrel',
            'anvil', 'cauldron', 'hopper', 'bed', 'rail', 'ladder', 'scaffolding', 'candle', 'pot', 'head',
            'skull', 'lectern', 'grindstone', 'bell', 'rod', 'pointed_dripstone', 'amethyst_cluster', 'bud')


class Reader:
    def __init__(self, data):
        self.d = data
        self.p = 0

    def take(self, fmt, n):
        v = struct.unpack_from(fmt, self.d, self.p)[0]
        self.p += n
        return v

    def string(self):
        n = self.take('>H', 2)
        s = bytes(self.d[self.p:self.p + n]).decode('utf-8', 'replace')
        self.p += n
        return s

    def payload(self, tag):
        if tag == 1:
            return self.take('>b', 1)
        if tag == 2:
            return self.take('>h', 2)
        if tag == 3:
            return self.take('>i', 4)
        if tag == 4:
            return self.take('>q', 8)
        if tag == 5:
            return self.take('>f', 4)
        if tag == 6:
            return self.take('>d', 8)
        if tag == 7:
            n = self.take('>i', 4)
            v = self.d[self.p:self.p + n]
            self.p += n
            return v
        if tag == 8:
            return self.string()
        if tag == 9:
            inner = self.take('>b', 1)
            n = self.take('>i', 4)
            return [self.payload(inner) for _ in range(n)]
        if tag == 10:
            out = {}
            while True:
                t = self.take('>b', 1)
                if t == 0:
                    return out
                name = self.string()
                out[name] = self.payload(t)
        if tag == 11:
            n = self.take('>i', 4)
            self.p += 4 * n
            return list(struct.unpack_from('>%di' % n, self.d, self.p - 4 * n))
        if tag == 12:
            n = self.take('>i', 4)
            self.p += 8 * n
            return None
        raise ValueError('tag %d' % tag)


def varints(buf, count):
    out = array('H', bytes(2 * count))
    i = 0
    value = 0
    shift = 0
    for b in buf:
        if b < 128 and shift == 0:
            out[i] = b
            i += 1
        elif b < 128:
            out[i] = value | (b << shift)
            i += 1
            value = 0
            shift = 0
        else:
            value |= (b & 127) << shift
            shift += 7
    if i != count:
        raise SystemExit('block data holds %d blocks, expected %d' % (i, count))
    return out


def short(name):
    name = name.split('[', 1)[0]
    return name.split(':', 1)[1] if ':' in name else name


class Isle:
    def __init__(self, path):
        raw = memoryview(gzip.open(path, 'rb').read())
        r = Reader(raw)
        tag = r.take('>b', 1)
        r.string()
        root = r.payload(tag)
        if 'Schematic' in root:
            root = root['Schematic']
        self.w, self.h, self.l = root['Width'] & 0xFFFF, root['Height'] & 0xFFFF, root['Length'] & 0xFFFF
        if 'Blocks' in root:
            pal, data = root['Blocks']['Palette'], root['Blocks']['Data']
        else:
            pal, data = root['Palette'], root['BlockData']
        if max(pal.values()) > 65535:
            raise SystemExit('palette too large')
        meta = root.get('Metadata') or {}
        off = root.get('Offset')
        if meta.get('WEOffsetX') is not None:
            off = [meta['WEOffsetX'], meta['WEOffsetY'], meta['WEOffsetZ']]
        self.offset = tuple(off) if off else EXPECT_OFFSET
        self.ox = PASTE[0] + self.offset[0]
        self.oy = PASTE[1] + self.offset[1]
        self.oz = PASTE[2] + self.offset[2]
        self.names = [''] * (max(pal.values()) + 1)
        for name, i in pal.items():
            self.names[i] = short(name)
        self.soft = [n in SOFT_NAMES or n.endswith(SOFT_ENDS) for n in self.names]
        self.air = [n in ('air', 'cave_air', 'void_air', '') for n in self.names]
        self.plant = [n in PLANTS for n in self.names]
        self.ids = varints(data, self.w * self.h * self.l)
        self.layer = self.w * self.l
        self._surf = {}

    def at(self, x, y, z):
        lx, ly, lz = x - self.ox, y - self.oy, z - self.oz
        if lx < 0 or ly < 0 or lz < 0 or lx >= self.w or ly >= self.h or lz >= self.l:
            return -1
        return self.ids[lx + lz * self.w + ly * self.layer]

    def top(self, x, z, soft_too):
        """Highest block of the column: (y, id), skipping air, and soft things unless soft_too."""
        lx, lz = x - self.ox, z - self.oz
        if lx < 0 or lz < 0 or lx >= self.w or lz >= self.l:
            return None
        base = lx + lz * self.w
        ids, layer = self.ids, self.layer
        skip = self.air if soft_too else self.soft
        for ly in range(self.h - 1, -1, -1):
            i = ids[base + ly * layer]
            if not skip[i]:
                return ly + self.oy, i
        return None

    def surface(self, x, z):
        key = (x, z)
        if key not in self._surf:
            self._surf[key] = self.top(x, z, False)
        return self._surf[key]

    def kind(self, i):
        n = self.names[i]
        if n in ('water', 'lava', 'bubble_column', 'seagrass', 'kelp', 'kelp_plant'):
            return 'w'
        if any(k in n for k in NOT_FULL):
            return 'x'
        if n.endswith(('_log', '_wood')):
            return 't'
        if n in NATURAL:
            return 'n'
        if n in ('stone', 'deepslate', 'andesite', 'diorite', 'granite', 'tuff', 'cobblestone', 'calcite',
                 'mossy_cobblestone', 'cobbled_deepslate', 'bedrock') or n.endswith('_ore'):
            return 's'
        return 'b'


def spot(isle, cx, cz):
    s = isle.surface(cx, cz)
    if s is None:
        return None
    g = s[0]
    if g < BAND[0] or g > BAND[1]:
        return None
    kinds = {}
    plants = 0
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            c = isle.surface(cx + dx, cz + dz)
            if c is None or c[0] != g:
                return None
            k = isle.kind(c[1])
            if k in ('w', 'x', 't'):
                return None
            name = isle.names[c[1]]
            kinds[name] = kinds.get(name, 0) + 1
            for y in range(g + 1, g + 9):
                i = isle.at(cx + dx, y, cz + dz)
                if i < 0 or isle.air[i]:
                    continue
                if y == g + 1 and isle.plant[i]:
                    plants += 1
                    continue
                return None
    flat = 0
    for dx in range(-4, 5):
        for dz in range(-4, 5):
            c = isle.surface(cx + dx, cz + dz)
            if c is not None and abs(c[0] - g) <= 1:
                flat += 1
    sides = ''
    for name, ax, az in (('N', 0, -1), ('E', 1, 0), ('S', 0, 1), ('W', -1, 0)):
        ok = True
        for depth in range(3, 6):
            for across in range(-1, 2):
                x = cx + ax * depth + (across if ax == 0 else 0)
                z = cz + az * depth + (across if az == 0 else 0)
                c = isle.surface(x, z)
                if c is None or abs(c[0] - g) > 1 or isle.kind(c[1]) in ('w', 'x', 't'):
                    ok = False
                    break
                for y in (c[0] + 1, c[0] + 2):
                    i = isle.at(x, y, z)
                    if i >= 0 and not isle.soft[i]:
                        ok = False
            if not ok:
                break
        if ok:
            sides += name
    if not sides:
        return None
    ground = sorted(kinds.items(), key=lambda kv: -kv[1])
    return {'x': cx, 'y': g, 'z': cz, 'flat': flat, 'sides': sides, 'plants': plants,
            'ground': ' '.join('%s:%d' % kv for kv in ground[:3])}


def dist(a, b, x, z):
    return ((a - x) ** 2 + (b - z) ** 2) ** 0.5


def window(isle, cx, cz, r, out, title):
    tops = {}
    names = {}
    base = isle.surface(cx, cz)
    g = base[0] if base else 90
    for z in range(cz - r, cz + r + 1):
        for x in range(cx - r, cx + r + 1):
            t = isle.top(x, z, True)
            tops[(x, z)] = t
            if t:
                names[isle.names[t[1]]] = names.get(isle.names[t[1]], 0) + 1
    letters = 'abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ'
    order = sorted(names, key=lambda n: -names[n])
    code = {n: (letters[i] if i < len(letters) else '?') for i, n in enumerate(order)}
    out.append('')
    out.append('WINDOW %s: centre %d %d, ground y %d, radius %d. North is up, x grows to the right.' % (title, cx, cz, g, r))
    out.append('each cell = block letter + height against y %d (0 same, 1..9 higher, a..i = 1..9 lower, ^ much higher, v much lower, __ nothing)' % g)
    out.append('       x ' + ' '.join('%-2s' % (str(abs(x))[-2:]) for x in range(cx - r, cx + r + 1)))
    for z in range(cz - r, cz + r + 1):
        cells = []
        for x in range(cx - r, cx + r + 1):
            t = tops[(x, z)]
            if not t:
                cells.append('__')
                continue
            d = t[0] - g
            if d == 0:
                hc = '0'
            elif 0 < d <= 9:
                hc = str(d)
            elif -9 <= d < 0:
                hc = 'abcdefghi'[-d - 1]
            else:
                hc = '^' if d > 0 else 'v'
            cells.append(code[isle.names[t[1]]] + hc)
        out.append('z %4d   %s' % (z, ' '.join(cells)))
    out.append('letters: ' + ', '.join('%s=%s' % (code[n], n) for n in order))


def box(isle, a, out):
    x0, y0, z0, x1, y1, z1 = a
    names = {}
    for y in range(y0, y1 + 1):
        for z in range(z0, z1 + 1):
            for x in range(x0, x1 + 1):
                i = isle.at(x, y, z)
                n = isle.names[i] if i >= 0 else ''
                names[n] = names.get(n, 0) + 1
    letters = 'abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789'
    order = sorted((n for n in names if n not in ('air', 'cave_air', '')), key=lambda n: -names[n])
    code = {n: (letters[i] if i < len(letters) else '?') for i, n in enumerate(order)}
    out.append('')
    out.append('BOX x %d..%d, y %d..%d, z %d..%d. One block per character, . is air, rows run north to south.' % (x0, x1, y0, y1, z0, z1))
    for y in range(y1, y0 - 1, -1):
        out.append('y %d' % y)
        for z in range(z0, z1 + 1):
            row = ''
            for x in range(x0, x1 + 1):
                i = isle.at(x, y, z)
                n = isle.names[i] if i >= 0 else ''
                row += code.get(n, '.')
            out.append('z %4d %s' % (z, row))
    out.append('letters: ' + ', '.join('%s=%s' % (code[n], n) for n in order))


def main():
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    path = sys.argv[1]
    target = sys.argv[2] if len(sys.argv) > 2 else 'survey.txt'
    extra = sys.argv[3:]
    t0 = time.time()
    isle = Isle(path)
    out = ['SURVEY of %s' % path.replace('\\', '/').rsplit('/', 1)[-1],
           'size %d x %d x %d, offset %s%s, palette %d, read in %.0f s' % (
               isle.w, isle.h, isle.l, isle.offset,
               '' if isle.offset == EXPECT_OFFSET else ' (EXPECTED %s)' % (EXPECT_OFFSET,),
               len(isle.names), time.time() - t0)]
    if extra and extra[0] == 'win':
        nums = [int(v) for v in extra[1:]]
        for k in range(0, len(nums) - 2, 3):
            window(isle, nums[k], nums[k + 1], nums[k + 2], out, 'asked')
    elif extra and extra[0] == 'box':
        box(isle, [int(v) for v in extra[1:7]], out)
    else:
        found = []
        for cx in range(ISLE[0] + 3, ISLE[1] - 2):
            for cz in range(ISLE[2] + 3, ISLE[3] - 2):
                s = spot(isle, cx, cz)
                if s and all(dist(s['x'], s['z'], kx, kz) >= 7 for kx, kz in KEEP_CLEAR):
                    found.append(s)
        out.append('free flat 5x5 spots with 8 blocks of air: %d (before thinning)' % len(found))

        def rank(s):
            return (-s['flat'], -len(s['sides']), s['plants'])

        found.sort(key=rank)
        thin = []
        for s in found:
            if all(dist(s['x'], s['z'], t['x'], t['z']) >= 6 for t in thin):
                thin.append(s)
        out.append('after thinning to one per 6 blocks: %d' % len(thin))
        out.append('')
        out.append('SPOTS (centre x y z | flat cells of 81 | open sides | plants on it | ground | nearest marks)')
        shown = []
        for mark, mx, mz in MARKS[:4]:
            near = sorted((s for s in thin if dist(s['x'], s['z'], mx, mz) <= 45), key=lambda s: dist(s['x'], s['z'], mx, mz))
            for s in near[:7]:
                if s not in shown:
                    shown.append(s)
        for s in sorted(thin, key=rank)[:10]:
            if s not in shown:
                shown.append(s)
        for n, s in enumerate(shown, 1):
            marks = sorted(((dist(s['x'], s['z'], mx, mz), name) for name, mx, mz in MARKS))[:2]
            out.append('%2d  %4d %3d %4d | %2d | %-4s | %2d | %s | %s' % (
                n, s['x'], s['y'], s['z'], s['flat'], s['sides'], s['plants'], s['ground'],
                ', '.join('%s %.0f' % (name, d) for d, name in marks)))
        picks = []
        for mark, mx, mz in (MARKS[0], MARKS[2]):
            near = sorted((s for s in thin if dist(s['x'], s['z'], mx, mz) <= 45 and s['flat'] >= 70),
                          key=lambda s: dist(s['x'], s['z'], mx, mz))
            picks += [s for s in near[:2] if s not in picks]
        for s in picks:
            window(isle, s['x'], s['z'], 9, out, 'spot %d' % (shown.index(s) + 1 if s in shown else 0))
        window(isle, 53, 493, 12, out, 'landing and forge')
    text = '\n'.join(out) + '\n'
    with open(target, 'w', encoding='utf-8') as f:
        f.write(text)
    sys.stdout.write(text)


if __name__ == '__main__':
    main()
