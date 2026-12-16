"""The last pass over the built island: every lamp mark finds its seat (a wall to hold its bracket, a block to stand
on, a ceiling to hang from), and the marks and notes become the props of the game (see props.py).

A lamp mark is where the light itself is: `post` stands on the block under it, `hang` hangs from the block over it
(a chain fills a gap of up to four cells), `wall` sits one cell out from the wall that `back` points at.
"""
import numpy as np

import kit

FREE = set(kit.STANDS_IN) - {"moss_carpet"}


def settle_lamps(w, log=print):
    """Move each lamp mark to the nearest cell where its kind can be fixed; drop the ones that find none."""
    def free(x, y, z):
        return w.inside(x, y, z) and w.name(x, y, z) in FREE

    def solid(x, y, z):
        return w.inside(x, y, z) and w.name(x, y, z) not in FREE and w.name(x, y, z) != "water"

    def wall(x, y, z, back):
        dirs = ([back] + [d for d in kit.DIRS if d != back]) if back else list(kit.DIRS)
        for d in dirs:
            dx, dz = kit.DIRS[d]
            for step in ((0, 1, 2, 3, -1, -2) if d == back else (0,)):
                for dy in (0, 1, -1, 2):
                    cx, cz = x + dx * step, z + dz * step
                    if free(cx, y + dy, cz) and solid(cx + dx, y + dy, cz + dz):
                        return (cx, y + dy, cz, d)
        return None

    kept, moved, chained, lost = [], 0, 0, []
    for l in getattr(w, "lamps", []):
        x, y, z, kind, back = l["x"], l["y"], l["z"], l.get("kind"), l.get("back")
        if not w.inside(x, y, z):
            kept.append(l)
            continue
        seat = None
        if kind == "hang":
            for dy in (0, -1, 1, -2, 2):
                if free(x, y + dy, z) and solid(x, y + dy + 1, z):
                    seat = (x, y + dy, z, back)
                    break
            if seat is None and free(x, y, z):                           # a higher ceiling: the lamp hangs on a chain
                for k in range(2, 15):
                    if solid(x, y + k, z) and all(free(x, y + j, z) for j in range(1, k)):
                        for j in range(1, k):
                            w.set(x, y + j, z, "chain[axis=y]")
                        chained += 1
                        seat = (x, y, z, back)
                        break
            if seat is None:                                             # no ceiling: a bracket on the nearest wall
                seat = wall(x, y, z, None)
                if seat:
                    l = dict(l, kind="wall")
        elif kind == "post":
            for dy in (0, 1, -1, 2, -2, -3):
                if free(x, y + dy, z) and solid(x, y + dy - 1, z):
                    seat = (x, y + dy, z, back)
                    break
        else:
            seat = wall(x, y, z, back)
        if seat is None:
            lost.append((x, y, z, kind))
            continue
        if seat != (x, y, z, back):
            moved += 1
        kept.append(dict(l, x=seat[0], y=seat[1], z=seat[2], back=seat[3]))
    w.lamps = kept
    log("lamps: %d seated (%d moved, %d on a chain), %d found no seat%s"
        % (len(kept), moved, chained, len(lost), ": " + ", ".join("%d %d %d %s" % t for t in lost) if lost else ""))
    return lost


def settle_marks(w):
    """Arrival points and look-outs stand on what is really there (a slab's half block counts)."""
    import math
    for k, v in w.marks.items():
        if not k.startswith(("spawn_", "vista_")) or not isinstance(v, list) or len(v) < 3:
            continue
        x, z = int(math.floor(v[0])), int(math.floor(v[2]))
        if w.inside(x, int(v[1]), z):
            v[1] = kit.stand(w, x, z, int(math.floor(v[1])) + 2, down=8)


def hold_water(w, log=print):
    """Nothing runs: where still water has air (or a plant) beside or under it, rock closes the gap. The land's own
    pass (land.finish) holds every pool on the ground; this one catches what is left under overhangs and at the
    feet of the cliffs in the lower sea."""
    src = np.zeros(len(w.palette), bool)
    opn = np.zeros(len(w.palette), bool)
    for i, s in enumerate(w.palette):
        n = s.replace("minecraft:", "").split("[")[0]
        src[i] = n == "water" and ("[" not in s or "level=0" in s)
        opn[i] = n in FREE and "waterlogged=true" not in s
    rock = [w.id("andesite"), w.id("tuff"), w.id("cobblestone")]
    b = w.blocks
    shut = 0
    for iy in range(1, b.shape[0]):
        cur = b[iy]
        m = src[cur]
        if not m.any():
            continue
        op = opn[cur]
        gap = np.zeros_like(m)
        gap[:, 1:] |= m[:, :-1] & op[:, 1:]
        gap[:, :-1] |= m[:, 1:] & op[:, :-1]
        gap[1:, :] |= m[:-1, :] & op[1:, :]
        gap[:-1, :] |= m[1:, :] & op[:-1, :]
        zz, xx = np.nonzero(gap)
        for z, x in zip(zz.tolist(), xx.tolist()):
            cur[z, x] = rock[(x * 7 + z * 13 + iy * 5) % 3]
        under = m & opn[b[iy - 1]]
        zz2, xx2 = np.nonzero(under)
        for z, x in zip(zz2.tolist(), xx2.tolist()):
            b[iy - 1, z, x] = rock[(x * 7 + z * 13 + iy * 5) % 3]
        shut += len(zz) + len(zz2)
    log("water: %d gaps closed with rock" % shut)


def settle_loose(w, log=print):
    """Sand and gravel lie on something: a cell of them over air or water becomes its firm cousin."""
    firm = {"sand": "sandstone", "red_sand": "red_sandstone", "gravel": "cobblestone"}
    names = [s.replace("minecraft:", "").split("[")[0] for s in w.palette]
    cousin = {i: w.id(firm.get(n, n.replace("_powder", ""))) for i, n in enumerate(names)
              if n in firm or n.endswith("_concrete_powder")}                     # (may add to the palette)
    lut = np.zeros(len(w.palette), np.int32)
    opn = np.zeros(len(w.palette), bool)
    for i, n in enumerate(names):
        lut[i] = cousin.get(i, -1) + 1
        opn[i] = n in FREE or n == "water"
    b = w.blocks
    n = 0
    for iy in range(1, b.shape[0]):
        cur = b[iy]
        m = (lut[cur] > 0) & opn[b[iy - 1]]
        if m.any():
            cur[m] = (lut[cur[m]] - 1).astype(cur.dtype)
            n += int(m.sum())
    log("loose ground: %d cells of sand and gravel made firm" % n)
