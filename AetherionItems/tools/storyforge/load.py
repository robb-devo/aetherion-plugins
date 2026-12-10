import sys, os, pickle, numpy as np
sys.path.insert(0, '/home/user/aetherion-plugins/AetherionTutorial/tools/isle')
import worldcut
def load(src, cache):
    if os.path.exists(cache):
        return pickle.load(open(cache, 'rb'))
    chunks, palette, bents, dv = worldcut.read_world(src)
    cxs = [c[0] for c in chunks]; czs = [c[1] for c in chunks]
    sys_ = [s for lay in chunks.values() for s in lay]
    x0, x1 = min(cxs) * 16, max(cxs) * 16 + 15
    z0, z1 = min(czs) * 16, max(czs) * 16 + 15
    y0, y1 = min(sys_) * 16, max(sys_) * 16 + 15
    air = palette.index('minecraft:air')
    vol = np.full((y1 - y0 + 1, z1 - z0 + 1, x1 - x0 + 1), air, np.uint16)
    for (cx, cz), lay in chunks.items():
        for sy, arr in lay.items():
            vol[sy * 16 - y0: sy * 16 - y0 + 16, cz * 16 - z0: cz * 16 - z0 + 16, cx * 16 - x0: cx * 16 - x0 + 16] = arr
    plain_bents = {k: worldcut.nbt.plain(v) for k, v in bents.items()}
    out = dict(vol=vol, palette=palette, origin=(x0, y0, z0), bents=plain_bents, dv=dv, chunks=sorted(chunks))
    pickle.dump(out, open(cache, 'wb'), protocol=4)
    return out
if __name__ == '__main__':
    for name, src in (('exile', '/home/user/survey/world/mmoc'), ('mmor', '/home/user/survey/world/mmor')):
        w = load(src, '/home/user/work/%s.pkl' % name)
        v = w['vol']; print(name, v.shape, 'origin', w['origin'], 'palette', len(w['palette']), 'bents', len(w['bents']), 'dv', w['dv'], 'chunks', len(w['chunks']))
