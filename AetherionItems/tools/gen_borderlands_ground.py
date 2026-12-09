#!/usr/bin/env python3
"""The ground inside the Borderlands wall, as a table the server reads (Robb 2026-12-09: "ausserhalb der mauer
sollen keine monster sein oder kommen. da is der spawn. also, der is ja bei vex").

    python gen_borderlands_ground.py <map_mmor.bin.gz> [preview.png]

The Borderlands mob zone is a disk; the land is not. The wall runs from Vex's gatehouse west and south in one arc,
a second arc closes the north-east, a third the south, hills close the rest and the sea the east. This tool takes
the top-down survey of the main world (the same table gen_world_map.py paints the wall map from: highest block and
its height per column) and floods the low ground from Cinder's camp. What the flood reaches is inside; wall blocks,
hill masses (thin overhead lines such as ropes and fallen trunks do not count) and the island's edge stop it. Where
the wall is hidden under a trunk or ends a few blocks short of a cliff, SEALS closes it.

Writes src/main/resources/borderlands-ground.bin: "BLG1", then x0, z0, width, height as int32 (big endian), then one
byte per column, row by row (z, then x): 0 = outside, 1 = the wall and the hills that close the land, 2..255 =
inside, the value minus 1 being the distance in blocks to the nearest column that is not inside (capped at 254).
de.aetherion.items.world.BorderlandsGround reads it. Run it again after the wall moved; the table is checked in.
"""
import array
import collections
import gzip
import json
import os
import struct
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.normpath(os.path.join(HERE, '..', 'src', 'main', 'resources', 'borderlands-ground.bin'))

# the box the Borderlands lie in (world blocks, inclusive)
X0, X1, Z0, Z1 = 90, 470, 50, 340
# a column this high or higher is hill; hills stop the flood when they are a mass
HILL = 70
# where the flood starts: Cinder's camp
SEED = (141, 118)
# wall the survey cannot see (a trunk lies over it) or that stops short of a cliff: x, z to x, z
SEALS = ((296, 296, 312, 300), (410, 130, 423, 138), (322, 128, 332, 134), (213, 90, 224, 96), (400, 318, 404, 334))

WALLISH = ('cobblestone_wall', 'mossy_cobblestone_wall', 'stone_brick_wall', 'andesite_wall', 'mossy_stone_brick_wall')
STONEY = ('cobblestone', 'mossy_cobblestone', 'chiseled_stone_bricks', 'stone_bricks', 'stone_brick_slab',
          'stone_brick_stairs', 'cobblestone_slab', 'cobblestone_stairs', 'mossy_cobblestone_slab',
          'mossy_cobblestone_stairs', 'cracked_stone_bricks', 'mossy_stone_bricks')


def read(path):
    raw = gzip.open(path, 'rb').read()
    n = struct.unpack_from('<I', raw, 0)[0]
    head = json.loads(raw[4:4 + n].decode())
    w = head['x1'] - head['x0'] + 1
    h = head['z1'] - head['z0'] + 1
    idx = array.array('H')
    idx.frombytes(raw[4 + n:4 + n + 2 * w * h])
    ys = array.array('h')
    ys.frombytes(raw[4 + n + 2 * w * h:4 + n + 4 * w * h])
    if sys.byteorder != 'little':
        idx.byteswap()
        ys.byteswap()
    return head, w, idx, ys


def build(path):
    head, w, idx, ys = read(path)
    pal = head['palette']
    W, H = X1 - X0 + 1, Z1 - Z0 + 1
    wall = [[False] * W for _ in range(H)]
    hill = [[False] * W for _ in range(H)]
    void = [[False] * W for _ in range(H)]
    for z in range(Z0, Z1 + 1):
        for x in range(X0, X1 + 1):
            i = (z - head['z0']) * w + (x - head['x0'])
            name, y = pal[idx[i]], ys[i]
            if y < -60:
                void[z - Z0][x - X0] = True
            elif name in WALLISH or (name in STONEY and y >= 61):
                wall[z - Z0][x - X0] = True
            elif y >= HILL:
                hill[z - Z0][x - X0] = True
    for ax, az, bx, bz in SEALS:
        steps = max(abs(bx - ax), abs(bz - az), 1)
        for s in range(steps + 1):
            x, z = round(ax + (bx - ax) * s / steps), round(az + (bz - az) * s / steps)
            for dx in (-1, 0, 1):
                for dz in (-1, 0, 1):
                    if X0 <= x + dx <= X1 and Z0 <= z + dz <= Z1:
                        wall[z + dz - Z0][x + dx - X0] = True
    # opening of the hill mask: a line one or two columns wide overhead is no barrier
    r = 2
    core = [[False] * W for _ in range(H)]
    for j in range(H):
        for i in range(W):
            if not hill[j][i]:
                continue
            ok = True
            for dj in range(-r, r + 1):
                for di in range(-r, r + 1):
                    a, b = i + di, j + dj
                    if not (0 <= a < W and 0 <= b < H) or not (hill[b][a] or wall[b][a]):
                        ok = False
                        break
                if not ok:
                    break
            core[j][i] = ok
    mass = [[False] * W for _ in range(H)]
    for j in range(H):
        for i in range(W):
            if core[j][i]:
                for dj in range(-r, r + 1):
                    for di in range(-r, r + 1):
                        a, b = i + di, j + dj
                        if 0 <= a < W and 0 <= b < H and hill[b][a]:
                            mass[b][a] = True
    hill = mass
    # walls one column thicker, so a diagonal run does not leak
    thick = [row[:] for row in wall]
    for j in range(H):
        for i in range(W):
            if wall[j][i]:
                for dj, di in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    if 0 <= j + dj < H and 0 <= i + di < W:
                        thick[j + dj][i + di] = True
    # the flood over the low ground
    low = [[False] * W for _ in range(H)]
    seed = (SEED[0] - X0, SEED[1] - Z0)
    queue = collections.deque([seed])
    low[seed[1]][seed[0]] = True
    while queue:
        i, j = queue.popleft()
        for di, dj in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            a, b = i + di, j + dj
            if not (0 <= a < W and 0 <= b < H):
                raise SystemExit('the flood leaks out of the box near %d %d: the wall has a gap, add a seal'
                                 % (i + X0, j + Z0))
            if low[b][a] or thick[b][a] or hill[b][a] or void[b][a]:
                continue
            low[b][a] = True
            queue.append((a, b))
    # the outside: everything the box's rim reaches without crossing the low ground
    out = [[False] * W for _ in range(H)]
    queue = collections.deque()
    for i in range(W):
        for j in (0, H - 1):
            if not low[j][i] and not out[j][i]:
                out[j][i] = True
                queue.append((i, j))
    for j in range(H):
        for i in (0, W - 1):
            if not low[j][i] and not out[j][i]:
                out[j][i] = True
                queue.append((i, j))
    while queue:
        i, j = queue.popleft()
        for di, dj in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            a, b = i + di, j + dj
            if 0 <= a < W and 0 <= b < H and not out[b][a] and not low[b][a]:
                out[b][a] = True
                queue.append((a, b))
    # inside = the low ground and what it encloses (hills and ruins in the middle of the land)
    inside = [[not out[j][i] and not void[j][i] for i in range(W)] for j in range(H)]
    # distance of every inside column to the nearest one that is not (chamfer 3-4, close enough for a margin)
    big = 10 ** 6
    dist = [[big if inside[j][i] else 0 for i in range(W)] for j in range(H)]
    for j in range(H):
        for i in range(W):
            d = dist[j][i]
            if d == 0:
                continue
            for di, dj, c in ((-1, 0, 3), (0, -1, 3), (-1, -1, 4), (1, -1, 4)):
                a, b = i + di, j + dj
                d = min(d, (dist[b][a] if 0 <= a < W and 0 <= b < H else 0) + c)
            dist[j][i] = d
    for j in range(H - 1, -1, -1):
        for i in range(W - 1, -1, -1):
            d = dist[j][i]
            if d == 0:
                continue
            for di, dj, c in ((1, 0, 3), (0, 1, 3), (1, 1, 4), (-1, 1, 4)):
                a, b = i + di, j + dj
                d = min(d, (dist[b][a] if 0 <= a < W and 0 <= b < H else 0) + c)
            dist[j][i] = d
    table = bytearray(W * H)
    for j in range(H):
        for i in range(W):
            if inside[j][i]:
                table[j * W + i] = min(255, 1 + max(1, round(dist[j][i] / 3.0)))
            elif (wall[j][i] or hill[j][i]) and not void[j][i]:
                table[j * W + i] = 1
    return W, H, table, low


def main(path, preview=None):
    W, H, table, low = build(path)
    with open(OUT, 'wb') as f:
        f.write(b'BLG1')
        f.write(struct.pack('>iiii', X0, Z0, W, H))
        f.write(bytes(table))
    inside = sum(1 for b in table if b >= 2)
    print('borderlands ground: %d x %d columns from %d %d, %d inside, %d wall or hill, wrote %s'
          % (W, H, X0, Z0, inside, sum(1 for b in table if b == 1), os.path.relpath(OUT, HERE)))
    if preview:
        from PIL import Image
        img = Image.new('RGB', (W * 2, H * 2))
        px = img.load()
        for j in range(H):
            for i in range(W):
                b = table[j * W + i]
                c = (20, 60, 30) if b == 0 else (150, 40, 40) if b == 1 else (
                    (255, 230, 150) if b - 1 >= 6 else (200, 140, 60))
                for dy in (0, 1):
                    for dx in (0, 1):
                        px[i * 2 + dx, j * 2 + dy] = c
        img.save(preview)


if __name__ == '__main__':
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    main(sys.argv[1], sys.argv[2] if len(sys.argv) > 2 else None)
