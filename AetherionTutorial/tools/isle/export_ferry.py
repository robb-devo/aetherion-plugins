"""Export the Morningbell ferry (DieKalteHand's cog as the isle has her, library.cog) as display boxes for the
mainland arrival film.

    python export_ferry.py <out.json> --builds <builds folder>

Local frame: +x the bow, y = 0 the row of blocks that lies in the water, the main deck (slabs) at y = 3, z across
the beam with the mast at 0. Full cubes of the same block are merged into boxes (runs along x, then stacked along y
and z), and so are runs of the same slab; blocks no one can see (shut in on all six sides) are left out. Shaped blocks
(stairs, doors, ladders, fences, lanterns, panes, trapdoors) stay single. Block entities (banners, beds, chests) are
left out too: a block display does not draw them.
"""
import itertools
import json
import sys

import builds
import library

SKIP = ("banner", "_bed", "chest", "_sign", "_button", "flower_pot")       # too small to see, or not drawn at all
CUBES = ("planks", "_log", "_wood", "wool", "hay_block", "barrel", "cartography_table", "concrete", "terracotta",
         "beehive", "cobblestone")
FILM = {"white_concrete": "white_wool", "red_concrete": "red_wool"}         # the sail's stripes are too fine to see


def _split(state):
    base = state.split("[", 1)[0]
    props = dict(kv.split("=", 1) for kv in state[len(base) + 1:-1].split(",")) if "[" in state else {}
    return base, props


def opaque(state):
    base, props = _split(state)
    return any(base.endswith(c) or base == c for c in CUBES) or (base.endswith("_slab") and props.get("type") == "double")


def axes(state):
    """The axes along which a row of this block may become one stretched display without looking different."""
    base, p = _split(state)
    if opaque(state):
        return "xyz"
    if base.endswith("_slab"):
        return "xz"
    if base.endswith("_stairs") and p.get("shape", "straight") == "straight":
        return "z" if p.get("facing") in ("east", "west") else "x"
    if base.endswith("_trapdoor"):
        if p.get("open") != "true":
            return "xz"
        return "xy" if p.get("facing") in ("north", "south") else "yz"
    if base == "ladder":
        return "yz" if p.get("facing") in ("east", "west") else "xy"
    if base.endswith("_fence") and not any(p.get(d) == "true" for d in ("north", "south", "east", "west")):
        return "y"
    return ""


def cog_blocks():
    """The cog's blocks in the film's frame, those that can be seen."""
    b = library.get("cog")
    mx, mz = library.COG_MAST
    pal = [builds.turn_state(s, 2).replace("minecraft:", "") for s in b.palette]
    pal = [FILM.get(s, s) for s in pal]
    sx, sy, sz = b.size
    cells = {}
    for x in range(sx):
        for y in range(sy):
            for z in range(sz):
                s = pal[b.ids[x, y, z]]
                if s.split("[", 1)[0] != "air":
                    cells[(mx - x, y - library.COG_WATER, mz - z)] = s
    # the air outside her (a fill from the edges of her box): a block that touches none of it is never on screen
    xs, ys, zs = zip(*cells)
    lo, hi = (min(xs) - 1, min(ys) - 1, min(zs) - 1), (max(xs) + 1, max(ys) + 1, max(zs) + 1)
    outside, todo = {lo}, [lo]
    while todo:
        x, y, z = todo.pop()
        for p in ((x + 1, y, z), (x - 1, y, z), (x, y + 1, z), (x, y - 1, z), (x, y, z + 1), (x, y, z - 1)):
            if p not in outside and p not in cells and all(lo[i] <= p[i] <= hi[i] for i in range(3)):
                outside.add(p)
                todo.append(p)
    return {(x, y, z): s for (x, y, z), s in cells.items()
            if any(p in outside for p in ((x + 1, y, z), (x - 1, y, z), (x, y + 1, z), (x, y - 1, z), (x, y, z + 1),
                                          (x, y, z - 1)))}


def _runs(values):
    """Consecutive runs in a sorted list of ints: [(first, last), ...]."""
    out = []
    for v in values:
        if out and v == out[-1][1] + 1:
            out[-1] = (out[-1][0], v)
        else:
            out.append((v, v))
    return out


def _merge(boxes, axis):
    """Join boxes that touch along one axis and match in block and in the other two extents."""
    groups = {}
    for b in boxes:
        lo, hi, _ = b
        key = (b[2],) + tuple(v for i, v in enumerate(lo) if i != axis) + tuple(v for i, v in enumerate(hi) if i != axis)
        groups.setdefault(key, []).append(b)
    out = []
    for key, bs in groups.items():
        if "xyz"[axis] not in axes(bs[0][2]):
            out.extend(bs)
            continue
        bs.sort(key=lambda b: b[0][axis])
        cur = bs[0]
        for b in bs[1:]:
            if b[0][axis] == cur[1][axis] + 1:
                hi = list(cur[1])
                hi[axis] = b[1][axis]
                cur = (cur[0], tuple(hi), cur[2])
            else:
                out.append(cur)
                cur = b
        out.append(cur)
    return out


def boxes(blocks):
    """Merge equal blocks into boxes along the axes each block allows, in whichever order of the axes gives the
    fewest."""
    best = None
    for order in itertools.permutations(range(3)):
        bs = [(p, p, s) for p, s in blocks.items()]
        for axis in order:
            bs = _merge(bs, axis)
        if best is None or len(bs) < len(best):
            best = bs
    return [{"b": s, "x": lo[0], "y": lo[1], "z": lo[2], "sx": hi[0] - lo[0] + 1, "sy": hi[1] - lo[1] + 1,
             "sz": hi[2] - lo[2] + 1} for lo, hi, s in sorted(best, key=lambda b: (b[0][1], b[0][0], b[0][2]))]


def main():
    if "--builds" in sys.argv:
        builds.FOLDER = sys.argv[sys.argv.index("--builds") + 1]
    blocks = {k: v for k, v in cog_blocks().items() if not any(s in v for s in SKIP)}
    out = boxes(blocks)
    meta = {"name": "morningbell_ferry", "frame": "+x bow, y 0 waterline row, main deck y 3",
            "blocks": len(blocks), "boxes": len(out), "build": "DieKalteHand, Medieval Ship | Cog Frieda"}
    with open(sys.argv[1], "w", encoding="utf-8") as f:
        json.dump({"meta": meta, "boxes": out}, f, separators=(",", ":"))
    print(meta)


if __name__ == "__main__":
    main()
