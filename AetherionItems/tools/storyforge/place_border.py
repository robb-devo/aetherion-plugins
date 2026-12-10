"""The King's Road through the Borderlands: eight sites on surveyed flat ground inside the wall."""
import json, math, pickle, struct, sys
import numpy as np
W = pickle.load(open('/home/user/work/mmor.pkl', 'rb'))
vol, pal = W['vol'], W['palette']; X0, Y0, Z0 = W['origin']
names = [p.split('[')[0].replace('minecraft:', '') for p in pal]
b = open('/home/user/aetherion-plugins/AetherionItems/src/main/resources/borderlands-ground.bin', 'rb').read()
mx0, mz0, mw, mh = struct.unpack('>iiii', b[4:20]); mask = np.frombuffer(b[20:], np.uint8).reshape(mh, mw)
GROUND = ('grass_block', 'dirt', 'coarse_dirt', 'podzol', 'rooted_dirt', 'stone', 'gravel', 'cobblestone', 'mossy_cobblestone', 'andesite', 'sand',
          'brown_terracotta', 'brown_concrete', 'brown_wool', 'light_gray_concrete', 'polished_andesite', 'dirt_path', 'moss_block', 'mud', 'packed_mud', 'tuff', 'stone_bricks', 'mossy_stone_bricks', 'cracked_stone_bricks', 'terracotta')
SOFT = ('air', 'cave_air', 'light', 'cobweb', 'stone_button', 'short_grass', 'tall_grass', 'fern', 'large_fern', 'dead_bush', 'dandelion', 'poppy', 'oxeye_daisy', 'azure_bluet', 'cornflower')
ground_id = np.array([n in GROUND for n in names]); soft_id = np.array([n in SOFT for n in names])
def code(x, z):
    i, j = x - mx0, z - mz0
    return int(mask[j, i]) if 0 <= i < mw and 0 <= j < mh else 0
def floor(x, z):
    """Surface floor: the highest ground block above y 50 (the crypt lies under 55) with open sky of soft things above."""
    col = vol[:, z - Z0, x - X0]
    for y in range(110 - Y0, 52 - Y0, -1):
        if not soft_id[col[y]]:
            return (y + Y0) if ground_id[col[y]] else None
    return None
WRECKS = [(194, 107), (118, 150), (268, 156), (178, 221), (293, 221), (346, 177), (418, 168), (423, 302)]
AVOID = [(141.5, 118.5, 30), (237.5, 231.5, 26), (172, 92, 34)] + [(x, z, 26) for x, z in WRECKS]
def ok(x, z):
    if code(x, z) - 1 < 9:
        return None
    for ax, az, r in AVOID:
        if math.hypot(x - ax, z - az) < r:
            return None
    y = floor(x, z)
    if y is None:
        return None
    for dz in range(-2, 3):
        for dx in range(-2, 3):
            if code(x + dx, z + dz) < 2: return None
            f = floor(x + dx, z + dz)
            if f is None or abs(f - y) > (0 if max(abs(dx), abs(dz)) <= 1 else 1):
                return None
    return y
# the road runs from the gate side to the far corner, where the Veil Quay lies beyond the wall
A, B = (150.0, 118.0), (440.0, 300.0)
L = math.hypot(B[0] - A[0], B[1] - A[1]); ux, uz = (B[0] - A[0]) / L, (B[1] - A[1]) / L
road_yaw = math.degrees(math.atan2(-ux, uz))
KINDS = [('milestone', 1.0, 0), ('toll_bar', 1.15, 90), ('lamp_fallen', 1.0, 35), ('sealed_crate', 1.0, 20), ('statue_head', 1.9, -30),
         ('shrine', 1.0, 180), ('grave', 1.0, 90), ('chain_link', 2.6, 60)]
LINES = json.load(open('/home/user/work/road_lines.json'))
out = []; taken = []
for i, (kind, size, turn) in enumerate(KINDS):
    t = (i + 0.7) / 8.4
    side = (-1 if i % 2 else 1) * (10 + 6 * (i % 3))
    tx, tz = A[0] + ux * L * t - uz * side, A[1] + uz * L * t + ux * side
    best = None
    for z in range(int(tz) - 40, int(tz) + 41):
        for x in range(int(tx) - 40, int(tx) + 41):
            if not (mx0 + 3 <= x < mx0 + mw - 3 and mz0 + 3 <= z < mz0 + mh - 3):
                continue
            d = math.hypot(x - tx, z - tz)
            if best is not None and d >= best[0]:
                continue
            if any(math.hypot(x - px, z - pz) < 40 for px, pz in taken):
                continue
            y = ok(x, z)
            if y is not None:
                best = (d, x, y, z)
    if best is None:
        print('NO SITE', kind); continue
    d, x, y, z = best
    taken.append((x, z))
    out.append(dict(id=kind, bit=i, x=x + 0.5, y=float(y + 1), z=z + 0.5, yaw=round(road_yaw + turn, 1), main='road/' + kind, size=size,
                    en=LINES[kind][0], de=LINES[kind][1], props=[]))
    print('%-13s target %5.0f %5.0f -> %d %d %d (off %.0f) margin %d on %s' % (kind, tx, tz, x, y, z, d, code(x, z) - 1, names[vol[y - Y0, z - Z0, x - X0]]))
json.dump(out, open('/home/user/work/border_sites.json', 'w'), ensure_ascii=False)
