import json, math, pickle, sys, collections
import numpy as np
sys.path.insert(0, '/home/user/work')
RES = '/home/user/aetherion-plugins/AetherionItems/src/main/resources/'
ex = json.load(open('/home/user/work/exile_sites.json'))
bd = json.load(open('/home/user/work/border_sites.json'))
books_en = json.load(open('/home/user/work/books.json'))
books_de = json.load(open('/home/user/work/books_de.json'))
def flat(p):
    if isinstance(p, dict):
        out = p.get('text', '')
        for e in p.get('extra', []):
            if isinstance(e, dict) and e.get('strikethrough'):
                out += '(struck through:) ' + e.get('text', '')
            else:
                out += flat(e) if isinstance(e, dict) else str(e)
        return out
    s = str(p)
    if len(s) >= 2 and s[0] in '"{' and s[-1] in '"}':
        s = json.loads(s)
        if isinstance(s, dict):
            return flat(s)
    return s
books = {}
for k, b in books_en.items():
    d = books_de[k]
    assert len(d['pages']) == len(b['pages']), k
    books[k] = dict(en=dict(title=b['title'], by=b['author'], pages=[flat(p) for p in b['pages']]), de=d)
S = lambda x, y, z, n, r=7: dict(name=n, a=[x, y, z], r=r)
L = lambda a, b, n, r=5: dict(name=n, a=list(a), b=list(b), r=r)
places = [
    S(82, 108, 100, 'The Last Bell'), S(56, 130, 43, 'Chapel of the Bells', 8), S(107, 108, 22, 'Royal Post'), S(92, 107, 71, 'Bell Foundry'),
    S(100, 108, -21, 'Bakery', 6), S(118, 108, -21, 'Stables'), S(119, 108, 41, 'School'), S(115, 108, 69, 'Laundry', 6), S(98, 106, 62, 'Apothecary', 6),
    S(94, 108, 94, 'Weaver', 6), S(38, 130, 99, 'Tailor', 6), S(53, 130, -22, 'Clocks & Repairs', 6), S(25, 130, 72, 'Toys & Puppets', 6),
    S(73, 118, -41, 'Sun Guard'), S(86, 118, -21, 'Rolls of the Household', 6), S(88, 118, 20, 'Maps of the Sixteen', 6),
    S(141, 76, -18, 'Customs House', 9), S(132, 75, 28, "The King's Lift", 5), S(152, 75, 11, 'The Ferry', 6), S(49, 117, 123, 'Lamp Square', 10),
    S(127, 107, 35, 'Kitchen Lane', 9), S(128, 107, -41, 'Guard Row', 9), S(103, 123, -60, 'Bell Alley', 9), S(19, 117, 145, 'Lower Ring', 10),
    S(73, 107, 143, "Cooper's Steps", 9),
    L((25, 129, 63), (123, 107, 63), 'Lantern Lane'), L((28, 129, 93), (123, 107, 93), 'Gate Lane'), L((43, 129, -83), (43, 129, 116), 'Sun Steps', 4),
    L((19, 129, 117), (47, 117, 123), 'Garden Way'),
]
# ---------------------------------------------------------------- rift ground from the survey
from walk import tables
W = pickle.load(open('/home/user/work/exile.pkl', 'rb')); vol = W['vol']; X0, Y0, Z0 = W['origin']
names, free, liquid, carpet, opendoor, door, low, fenceish = tables(W)
reach = np.load('/home/user/work/exile_reach.npy'); st = np.load('/home/user/work/exile_stand.npy')
SOL = ~(free[vol] | liquid[vol]); PAS = free[vol]
D = {'CRATER': (96, -112, 44, 0, 95, 132, (96.5, -111.5, 14)), 'THEATRE': (-23, 69, 30, 24, 142, 160, (-35.5, 69.5, 6)),
     'OBSERVATORY': (-114, -166, 22, 0, 150, 178, (-126.5, -165.5, 7)), 'GARDEN': (-124, 44, 34, 0, 128, 150, None)}
rifts = {}
for name, (cx, cz, rx, hz, y0, y1, site) in D.items():
    good = []
    for x in range(int(cx - rx) - 1, int(cx + rx) + 2):
        for z in range(int(cz - (hz or rx)) - 1, int(cz + (hz or rx)) + 2):
            dx, dz = x + 0.5 - cx, z + 0.5 - cz
            inside = (abs(dx) <= rx - 1 and abs(dz) <= hz - 1) if hz else dx * dx + dz * dz <= (rx - 1) ** 2
            if not inside: continue
            if site and (x + 0.5 - site[0]) ** 2 + (z + 0.5 - site[1]) ** 2 <= (site[2] + 1) ** 2: continue
            xi, zi = x - X0, z - Z0
            if not (1 <= xi < vol.shape[2] - 1 and 1 <= zi < vol.shape[1] - 1): continue
            for y in range(y0 - 2, y1 + 1):
                yi = y - Y0
                # a walker reaches it, three free blocks over the floor, and the eight cells round it are floor too (room for the wave)
                if reach[yi, zi, xi] and PAS[yi + 2, zi, xi] and st[yi, zi - 1:zi + 2, xi - 1:xi + 2].all():
                    good.append((x, y, z))
    ys = collections.Counter(y for _, y, _ in good)
    step = max(1, len(good) // 420)
    good.sort(key=lambda c: (c[0] * 7 + c[2] * 13) % 101)
    pick = sorted(good[::step])
    rifts[name] = [list(c) for c in pick]
    print(name, len(good), '->', len(pick), sorted(ys.items()))
out = dict(version=1,
           exile=dict(world='aetherion_exile', lamps=ex['lamps'], fixtures=ex['sconces'] + ex['hangs'], memories=ex['memories'], places=places, books=books),
           border=dict(memories=bd))
json.dump(out, open(RES + 'story-sites.json', 'w'), ensure_ascii=False, separators=(',', ':'))
json.dump(dict(version=1, districts=rifts), open(RES + 'exile-rift-ground.json', 'w'), separators=(',', ':'))
import os
print(os.path.getsize(RES + 'story-sites.json'), os.path.getsize(RES + 'exile-rift-ground.json'))
