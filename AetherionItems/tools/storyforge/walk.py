"""Standable cells of a loaded world and what a walker reaches from seeds."""
import numpy as np, collections, pickle, os
from load import load
NOCOL = ('air', 'cave_air', 'void_air', 'light', 'short_grass', 'tall_grass', 'fern', 'large_fern', 'vine', 'glow_lichen', 'hanging_roots',
         'torch', 'wall_torch', 'soul_torch', 'soul_wall_torch', 'redstone_torch', 'lever', 'tripwire', 'string', 'rail', 'powered_rail',
         'moss_carpet', 'snow', 'dead_bush', 'sugar_cane', 'kelp', 'seagrass', 'cobweb', 'structure_void', 'spore_blossom', 'pink_petals',
         'small_dripleaf', 'big_dripleaf_stem', 'sweet_berry_bush', 'nether_sprouts', 'crimson_roots', 'warped_roots', 'twisting_vines', 'weeping_vines',
         'cave_vines', 'cave_vines_plant', 'azalea_bush', 'ladder', 'lightning_rod_x')
def no_collision(n):
    if n in NOCOL: return True
    if n.endswith('_banner') or n.endswith('_sign') or n.endswith('carpet') and n != 'moss_carpet' and False: return True
    if n.endswith('_sapling') or n.endswith('button') or n.endswith('pressure_plate'): return True
    if n in ('poppy', 'dandelion', 'oxeye_daisy', 'lily_of_the_valley', 'cornflower', 'allium', 'azure_bluet', 'blue_orchid', 'red_tulip', 'orange_tulip',
             'white_tulip', 'pink_tulip', 'wither_rose', 'torchflower', 'sunflower', 'lilac', 'rose_bush', 'peony', 'brown_mushroom', 'red_mushroom',
             'crimson_fungus', 'warped_fungus', 'wheat', 'carrots', 'potatoes', 'beetroots', 'melon_stem', 'pumpkin_stem', 'nether_wart', 'fire', 'soul_fire'):
        return True
    if 'candle' in n and 'cake' not in n: return False   # tiny collision; treat as obstacle for standing
    return False
def tables(w):
    pal = w['palette']
    names = [p.split('[')[0].replace('minecraft:', '') for p in pal]
    free = np.array([no_collision(n) for n in names])
    liquid = np.array([n in ('water', 'lava', 'bubble_column') for n in names])
    carpet = np.array([n.endswith('_carpet') for n in names])
    opendoor = np.array([(n.endswith('_door') or n.endswith('fence_gate') or n.endswith('trapdoor')) and 'open=true' in p for n, p in zip(names, pal)])
    door = np.array([n.endswith('_door') for n in names])
    # a floor: something with a real top
    low = np.array([n.endswith('_slab') and 'type=bottom' in p or n.endswith('carpet') or n in ('snow',) for n, p in zip(names, pal)])
    fenceish = np.array([n.endswith('_fence') or n.endswith('_wall') or n.endswith('fence_gate') or n in ('iron_bars',) or n.endswith('glass_pane') for n in names])
    return names, free, liquid, carpet, opendoor, door, low, fenceish
def standable(w):
    vol = w['vol']
    names, free, liquid, carpet, opendoor, door, low, fenceish = tables(w)
    F = free[vol] | carpet[vol] | door[vol] | opendoor[vol]      # body may be here (doors: a walker opens them)
    Lq = liquid[vol]
    solid = ~(free[vol] | Lq | door[vol] | opendoor[vol])
    solid &= ~carpet[vol]
    st = np.zeros(vol.shape, bool)
    # stand in cell y: floor at y-1 solid (not a fence), cells y and y+1 free
    st[1:-1] = solid[:-2] & ~fenceish[vol[:-2]] & F[1:-1] & F[2:] & ~Lq[1:-1]
    # standing on a carpet/low slab: cell itself is the low thing, treat the cell as standable when below it solid
    return st, solid
def reach(st, seeds, up=1, down=3):
    Y, Z, X = st.shape
    seen = np.zeros(st.shape, bool)
    q = collections.deque()
    for s in seeds:
        if st[s]: seen[s] = True; q.append(s)
    while q:
        y, z, x = q.popleft()
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            xx, zz = x + dx, z + dz
            if not (0 <= xx < X and 0 <= zz < Z): continue
            for dy in range(up, -down - 1, -1):
                yy = y + dy
                if 0 <= yy < Y and st[yy, zz, xx]:
                    if not seen[yy, zz, xx]:
                        seen[yy, zz, xx] = True; q.append((yy, zz, xx))
                    break
    return seen
def snap(st, origin, x, y, z, r=3):
    X0, Y0, Z0 = origin
    best = None
    for dy in range(-r, r + 1):
        for dz in range(-r, r + 1):
            for dx in range(-r, r + 1):
                yy, zz, xx = y - Y0 + dy, z - Z0 + dz, x - X0 + dx
                if 0 <= yy < st.shape[0] and 0 <= zz < st.shape[1] and 0 <= xx < st.shape[2] and st[yy, zz, xx]:
                    d = dx * dx + dy * dy * 2 + dz * dz
                    if best is None or d < best[0]: best = (d, (yy, zz, xx))
    return best[1] if best else None
if __name__ == '__main__':
    w = load(None, '/home/user/work/exile.pkl')
    st, solid = standable(w)
    O = w['origin']
    seeds = {'spawn': (162, 73, 6), 'court': (79, 117, 21), 'lower': (84, 107, 108), 'forecourt': (24, 143, 0), 'garden_gate': (-60, 135, 120),
             'theatre': (-13, 144, 69), 'observatory': (-123, 157, -166), 'crater': (96, 99, -112), 'maw': (-128, 135, 84), 'upper': (50, 129, -22)}
    comp = {}
    for k, (x, y, z) in seeds.items():
        s = snap(st, O, x, y, z)
        if s is None: print(k, 'no stand'); continue
        r = reach(st, [s])
        comp[k] = r
        print(k, s[2] + O[0], s[0] + O[1], s[1] + O[2], 'reaches', int(r.sum()), 'cells; others:', [o for o in seeds if o != k and (lambda t: t is not None and r[t])(snap(st, O, *seeds[o]))])
    allr = np.zeros(st.shape, bool)
    for r in comp.values(): allr |= r
    np.save('/home/user/work/exile_reach.npy', allr)
    np.save('/home/user/work/exile_stand.npy', st)
    print('stand', int(st.sum()), 'reach', int(allr.sum()))
