"""Places the story layer of the Exile from the survey: lamps, the Faded and what they left. Writes exile part of story-sites.json."""
import json, math, pickle, sys
import numpy as np
sys.path.insert(0, '/home/user/work')
from walk import tables
W = pickle.load(open('/home/user/work/exile.pkl', 'rb'))
vol, pal = W['vol'], W['palette']; X0, Y0, Z0 = W['origin']
st = np.load('/home/user/work/exile_stand.npy'); rc = np.load('/home/user/work/exile_reach.npy')
names = [p.split('[')[0].replace('minecraft:', '') for p in pal]
CAT = json.load(open('/home/user/aetherion-plugins/AetherionItems/src/main/resources/story-props.json'))['props']
PART = ('stairs', 'slab', 'wall', 'fence', 'pane', 'bars', 'chain', 'lantern', 'candle', 'trapdoor', 'door', 'sign', 'banner', 'head', 'skull', 'pot',
        'button', 'rod', 'chest', 'bed', 'lectern', 'anvil', 'campfire', 'cauldron', 'hopper', 'bell', 'ladder', 'carpet', 'leaves', 'glass', 'barrel',
        'air', 'light', 'water', 'lava', 'grass', 'fern', 'vine', 'torch', 'flower', 'web', 'roots', 'barrier', 'void')
cube = np.array([not any(s in n for s in PART) for n in names])
def at(x, y, z):
    yy, zz, xx = y - Y0, z - Z0, x - X0
    if 0 <= yy < vol.shape[0] and 0 <= zz < vol.shape[1] and 0 <= xx < vol.shape[2]:
        return yy, zz, xx
    return None
def name(x, y, z):
    i = at(x, y, z)
    return 'air' if i is None else names[vol[i]]
def is_cube(x, y, z):
    i = at(x, y, z)
    return i is not None and bool(cube[vol[i]])
def stand(x, y, z, reach=False):
    i = at(x, y, z)
    return i is not None and bool((rc if reach else st)[i])

# ------------------------------------------------------------------ lamps
lamps = []
swap = []
for x, y, z, kind, hanging, above, below in json.load(open('/home/user/work/lanterns.json')):
    soul = kind == 'soul_lantern'
    key = 'lamps/' + ('hang' if hanging else 'stand') + ('_soul' if soul else '')
    lamps.append([x, y, z, key, 0, 1 if soul else 0, 1 if hanging else 0])
DIRS = {'e': (1, 0, 90.0), 'w': (-1, 0, -90.0), 's': (0, 1, 180.0), 'n': (0, -1, 0.0)}   # wall side -> lamp faces away from it
sconces, hangs = [], []
for l in json.load(open('/home/user/work/lights.json')):
    x, y, z = l['x'], l['y'], l['z']
    if len(l['walls']) == 1:
        dx, dz, yaw = DIRS[l['walls']]
        if not is_cube(x + dx, y, z + dz) or not is_cube(x + dx, y - 1, z + dz):
            continue
        # the lamp's own cell and the one under it are free (not a shelf, a banner, a head)
        if name(x, y - 1, z) not in ('air', 'light', 'cave_air'):
            continue
        sconces.append([round(x + 0.5 + dx * 0.5, 2), round(y + 0.62, 2), round(z + 0.5 + dz * 0.5, 2), 'lamps/sconce', yaw])
    elif not l['walls'] and l['ceil'] and l['ceil'] <= 3 and is_cube(x, y + l['ceil'], z):
        if all(name(x, y + d, z) in ('air', 'light', 'cave_air') for d in range(1, l['ceil'])) and name(x, y - 1, z) in ('air', 'light', 'cave_air'):
            hangs.append([x + 0.5, float(y + l['ceil']), z + 0.5, 'lamps/hang', 0.0])
print('lamps', len(lamps), 'sconces', len(sconces), 'hanging at lights', len(hangs))

# ------------------------------------------------------------------ the Faded
def foot(key):
    c = CAT[key]
    return max(abs(c['lo'][0]), abs(c['hi'][0]), abs(c['lo'][2]), abs(c['hi'][2]))
def open_cells(x, y, z, r):
    """Every cell within r of (x, z) at height y can be stood in (free floor)."""
    n = int(math.ceil(r - 0.5))
    for dz in range(-n, n + 1):
        for dx in range(-n, n + 1):
            if dx * dx + dz * dz <= (r + 0.5) ** 2 and not stand(x + dx, y, z + dz):
                return False
    return True
def yaw_to(fx, fz, tx, tz):
    return round(math.degrees(math.atan2(-(tx - fx), tz - fz)), 1)
used = set()
def near_cells(ax, ay, az, r, dy=3):
    out = []
    for y in range(ay - dy, ay + dy + 1):
        for z in range(az - r, az + r + 1):
            for x in range(ax - r, ax + r + 1):
                if stand(x, y, z, True):
                    out.append((x, y, z))
    return out
def place_scene(sc):
    ax, ay, az = sc['anchor']
    r = sc.get('r', 6)
    main = sc['main']
    cells = near_cells(ax, ay, az, r, sc.get('dy', 3))
    best = None
    for (x, y, z) in cells:
        if (x, y, z) in used or not open_cells(x, y, z, max(0.6, foot(main))):
            continue
        # room for the extras round it
        spots = []
        taken = [(x, z, min(0.55, foot(main)))]
        ok = True
        for ex in sc.get('extras', []):
            fr = min(foot(ex[0]), 0.55) if sc.get('tight') else foot(ex[0])
            lo, hi = ex[1], ex[2]
            cand = None
            for dz in range(-4, 5):
                for dx in range(-4, 5):
                    d = math.hypot(dx, dz)
                    if d < lo or d > hi:
                        continue
                    px, pz = x + dx, z + dz
                    if any(math.hypot(px - tx, pz - tz) < min(fr, 0.8) + tr + 0.1 for tx, tz, tr in taken):
                        continue
                    if (px, y, pz) in used or not open_cells(px, y, pz, fr):
                        continue
                    # against something (a wall, a counter) reads better than in the middle of the floor
                    edge = sum(1 for ddx, ddz in ((2, 0), (-2, 0), (0, 2), (0, -2)) if not stand(px + ddx * (1 if fr < 1 else 1), y, pz + ddz))
                    score = edge * 2 - abs(d - (lo + hi) / 2) - 0.2 * math.hypot(px - ax, pz - az)
                    if cand is None or score > cand[0]:
                        cand = (score, px, pz)
            if cand is None:
                ok = False; break
            spots.append((cand[1], cand[2]))
            taken.append((cand[1], cand[2], min(fr, 0.8)))
        if not ok:
            continue
        d = math.hypot(x - ax, z - az) + abs(y - ay) * 1.5
        d += sc.get('away', 0) and abs(d - sc['away'])
        if best is None or d < best[0]:
            best = (d, x, y, z, spots)
    if best is None:
        return None
    _, x, y, z, spots = best
    used.add((x, y, z))
    props = []
    extras = sc.get('extras', [])
    look = spots[0] if spots else (ax, az)
    yaw = yaw_to(x, z, look[0], look[1]) if (look[0], look[1]) != (x, z) else 0.0
    if 'yaw' in sc: yaw = sc['yaw']
    for ex, (px, pz) in zip(extras, spots):
        used.add((px, y, pz))
        face = ex[3] if len(ex) > 3 else 'in'
        pyaw = yaw_to(px, pz, x, z)
        if face == 'out': pyaw = yaw_to(x, z, px, pz)
        elif face == 'side': pyaw = pyaw + 90
        elif face == 'same': pyaw = yaw
        size = ex[4] if len(ex) > 4 else 1.0
        props.append([ex[0], px + 0.5, float(y), pz + 0.5, round(pyaw, 1), size])
    return dict(x=x + 0.5, y=float(y), z=z + 0.5, yaw=yaw, main=main, props=props)

SCENES = json.load(open('/home/user/work/scenes_exile.json'))
out = []
miss = []
for i, sc in enumerate(SCENES):
    got = None
    if 'fixed' in sc:
        f = sc['fixed']
        got = dict(x=f['main'][0], y=f['main'][1], z=f['main'][2], yaw=f['main'][3], main=sc['main'], props=f['props'])
    for step in range(4):
        if got is not None: break
        trial = dict(sc)
        if step >= 1: trial['r'] = sc.get('r', 6) + 6
        if step == 2: trial['extras'] = sc.get('extras', [])[:1]
        if step == 3: trial['extras'] = []
        got = place_scene(trial)
        if got is not None:
            if step: print('   (fallback %d)' % step)
            break
    if got is None:
        miss.append(sc['id']); continue
    got.update(id=sc['id'], bit=sc['bit'], en=sc['en'], de=sc['de'])
    out.append(got)
    print('%-12s anchor %s -> %s yaw %s props %s' % (sc['id'], sc['anchor'], (got['x'], got['y'], got['z']), got['yaw'], [(p[0], p[1], p[3]) for p in got['props']]))
print('missed', miss)
json.dump(dict(lamps=lamps, sconces=sconces, hangs=hangs, memories=out), open('/home/user/work/exile_sites.json', 'w'))
