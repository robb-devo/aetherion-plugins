"""Export the Morningbell ferry (the cog of site_harbour._ship) as display boxes for the mainland arrival film.

    python export_ferry.py <out.json>

Local frame as in the generator: +x the bow, y = 0 the row of blocks that lies in the water, the deck at y = 2,
z across the beam. Full cubes of the same block are merged into boxes (runs along x, then stacked along y and z),
so the whole ship is a couple of hundred block displays. Shaped blocks (stairs, doors, ladders, fences, lanterns,
slabs, panes, trapdoors) stay single. Block entities (banners, beds, chests) are left out: a block display does not
draw them.
"""
import json
import sys

import site_harbour

SKIP = ("banner", "_bed", "chest")
CUBES = ("planks", "_log", "_wood", "wool", "hay_block", "barrel", "cartography_table")


class Recorder:
    def __init__(self):
        self.blocks = {}

    def set(self, x, y, z, state):
        if state is None or state == "air":
            self.blocks.pop((x, y, z), None)
        else:
            self.blocks[(x, y, z)] = state

    def mark(self, *args, **kwargs):
        pass


def cube(state):
    base = state.split("[", 1)[0]
    return any(base.endswith(c) or base == c for c in CUBES)


def boxes(blocks):
    single = []
    runs = {}
    # 1. runs along x for full cubes
    by_line = {}
    for (x, y, z), s in blocks.items():
        if cube(s):
            by_line.setdefault((y, z, s), []).append(x)
        else:
            single.append({"b": s, "x": x, "y": y, "z": z, "sx": 1, "sy": 1, "sz": 1})
    xr = []
    for (y, z, s), xs in by_line.items():
        xs.sort()
        start = prev = xs[0]
        for x in xs[1:] + [None]:
            if x is not None and x == prev + 1:
                prev = x
                continue
            xr.append((start, prev, y, z, s))
            if x is not None:
                start = prev = x
    # 2. stack equal x-runs along y
    by_col = {}
    for x0, x1, y, z, s in xr:
        by_col.setdefault((x0, x1, z, s), []).append(y)
    yr = []
    for (x0, x1, z, s), ys in by_col.items():
        ys.sort()
        start = prev = ys[0]
        for y in ys[1:] + [None]:
            if y is not None and y == prev + 1:
                prev = y
                continue
            yr.append((x0, x1, start, prev, z, s))
            if y is not None:
                start = prev = y
    # 3. stack equal x/y boxes along z
    by_slab = {}
    for x0, x1, y0, y1, z, s in yr:
        by_slab.setdefault((x0, x1, y0, y1, s), []).append(z)
    out = []
    for (x0, x1, y0, y1, s), zs in by_slab.items():
        zs.sort()
        start = prev = zs[0]
        for z in zs[1:] + [None]:
            if z is not None and z == prev + 1:
                prev = z
                continue
            out.append({"b": s, "x": x0, "y": y0, "z": start, "sx": x1 - x0 + 1, "sy": y1 - y0 + 1, "sz": prev - start + 1})
            if z is not None:
                start = prev = z
    return out + single


def main():
    rec = Recorder()
    site_harbour._ship(rec)
    blocks = {k: v for k, v in rec.blocks.items() if not any(s in v for s in SKIP)}
    out = boxes(blocks)
    meta = {"name": "morningbell_ferry", "frame": "+x bow, y 0 waterline row, deck y 2",
            "blocks": len(blocks), "boxes": len(out)}
    with open(sys.argv[1], "w", encoding="utf-8") as f:
        json.dump({"meta": meta, "boxes": out}, f, separators=(",", ":"))
    print(meta)


if __name__ == "__main__":
    main()
