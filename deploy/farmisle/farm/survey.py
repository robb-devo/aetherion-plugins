#!/usr/bin/env python3
"""Round farmisle: what really stands inside the Farming Isle's box in a world? Reads only.

  python survey.py <world folder> <stage folder>

The dry run found blocks in the cut's own layer (y 66) on mmo-r. This tells the pieces apart, column by column over
the isle's 552 chunks (x -496..-113, z 416..783), from y -64 up:

  ground    every solid block joined, block to block, to a block at or below y 40 (the mainland with its caves,
            hills, trees, anything standing on it); in doubt a piece is ground, so it is never cut
  floating  every other solid block (the old isle, anything else hanging in the sky)

Water and lava are counted on their own and count as air here (falls would tie the old isle to the mainland).
It prints the counts per height, where the ground ends and where the floating blocks start, two coarse maps
(one character per 8 x 8 columns), the commonest blocks near the cut, the new isle's own underside against the
ground, and one verdict line:

  CUT: FIT y <bottom>  the whole box goes: no block lies on its north, south or west edge (the mainland is outside
                       the box, a piece of it inside would cross an edge; east borders the Mining Isle's own grid) and
                       besides the largest piece (the old isle) no piece is bigger than 5000 blocks
  CUT: FIT y <c>       else one flat cut: everything below it is ground, everything floating and the new isle lie
                       at or above it (c = the lowest floating block, at most the new isle's lowest)
  CUT: NO FIT ...       no flat cut keeps the ground and takes every floating block
Standard library only (uses the stage's graft.py and swap.py). Exit 0 always; 2 for a broken call.
"""
import collections
import re
import json
import os
import sys

Y0, Y1 = -64, 319          # the heights read (Y0 becomes the world's bottom from the stage's manifest)
H = Y1 - Y0 + 1
OTHER_MAX = 5000           # besides the largest piece (the old isle) no piece may be bigger than this for a whole-box cut
GROUND_MAX = 40            # a piece with any block at or below this height is ground (a doubt keeps it: never cut)
GROUND_SHARE = 0.5         # at least this share of the box's columns must show ground, or the reading is not trusted
CHARS = "0123456789abcdefghijklmnopqrstuvwxyz"


def ch(y):
    """One character for a height: 0 = y 40..43, 1 = 44..47, ... (4 per step); '-' below 40, '+' above 183."""
    if y is None:
        return "."
    if y < 40:
        return "-"
    k = (y - 40) // 4
    return CHARS[k] if k < len(CHARS) else "+"


def main(world, stage):
    global Y0, H
    sys.path.insert(0, stage)
    import graft as G  # noqa: E402
    import swap  # noqa: E402
    m = json.load(open(os.path.join(stage, "manifest.json"), encoding="utf-8"))
    Y0 = int(m.get("needs", {}).get("min_y", Y0))
    H = Y1 - Y0 + 1
    (cx1, cx2), (cz1, cz2) = m["chunks"]["x"], m["chunks"]["z"]
    mine = {(cx, cz) for cx in range(cx1, cx2 + 1) for cz in range(cz1, cz2 + 1)}
    W, D = (cx2 - cx1 + 1) * 16, (cz2 - cz1 + 1) * 16

    def columns(path_dir):
        """{(x, z): bytearray(H)} with 0 air, 1 solid, 2 liquid; {(chunk, section y): (pal names, idx bytes)} near the cut."""
        cols, near, read = {}, {}, 0
        tot, liq = [0] * (H + 1), [0] * (H + 1)
        for name in m["regions"]:
            rx, rz = swap.region_of(name)
            path = os.path.join(path_dir, "region", name)
            if not os.path.isfile(path):
                continue
            for (lx, lz), (raw, _) in swap.read_region(path).items():
                at = (rx * 32 + lx, rz * 32 + lz)
                if at not in mine:
                    continue
                read += 1
                cc = [bytearray(H) for _ in range(256)]
                for sec in G.load(raw)[b"sections"][1][1]:
                    sy = G.section_y(sec) * 16
                    if sy < Y0 or sy > Y1 or b"block_states" not in sec:
                        continue
                    pal, idx = G.indices(sec)
                    names = [p[b"Name"][1] for p in pal]
                    cls = bytes(0 if n in G.AIR else 2 if n in (b"minecraft:water", b"minecraft:lava") else 1 for n in names)
                    if not any(cls):
                        continue
                    if len(pal) == 1:
                        s = cls * 4096
                    else:
                        s = bytes(map(cls.__getitem__, idx))
                    o = sy - Y0
                    for k in range(16):
                        lay = s[k * 256:k * 256 + 256]
                        tot[o + k] += lay.count(1)
                        liq[o + k] += lay.count(2)
                    for c in range(256):
                        cc[c][o:o + 16] = s[c::256]
                    if 48 <= sy <= 80 and len(pal) <= 256:
                        near[(at, sy)] = (names, bytes(idx))
                bx, bz = at[0] * 16, at[1] * 16
                for c in range(256):
                    if any(cc[c]):
                        cols[(bx + (c & 15), bz + (c >> 4))] = cc[c].replace(b"\x02", b"\x00")
        return cols, near, read, tot, liq

    cols, near, read, total, liquid = columns(world)
    print("survey: %d of %d chunks read, %d columns hold blocks (y %d..%d read)" % (read, len(mine), len(cols), Y0, Y1))
    # every run of solid blocks in a column is a node; runs that touch in the next column (east, south) are one
    # piece; a piece that holds a run standing on the lowest layer read is ground, every other piece floats
    rs, re_, byc = [], [], {}
    for xz, col in cols.items():
        ids = []
        for mt in re.finditer(b"\x01+", bytes(col)):
            ids.append(len(rs))
            rs.append(mt.start())
            re_.append(mt.end())
        byc[xz] = ids
    parent = list(range(len(rs)))

    def find(a):
        while parent[a] != a:
            parent[a] = parent[parent[a]]
            a = parent[a]
        return a
    for (x, z), mine_ids in byc.items():
        for nb in ((x + 1, z), (x, z + 1)):
            other = byc.get(nb)
            if not other:
                continue
            i = j = 0
            while i < len(mine_ids) and j < len(other):
                a, b = mine_ids[i], other[j]
                if rs[a] < re_[b] and rs[b] < re_[a]:
                    ra, rb = find(a), find(b)
                    if ra != rb:
                        parent[ra] = rb
                if re_[a] < re_[b]:
                    i += 1
                else:
                    j += 1
    roots = {find(k) for k in range(len(rs)) if rs[k] + Y0 <= GROUND_MAX}
    grounded = [find(k) in roots for k in range(len(rs))]
    ground_d = [0] * (H + 1)
    gtop, fbot, gap_of, gruns, fsize = {}, {}, {}, {}, collections.Counter()
    for xz, ids in byc.items():
        g = [k for k in ids if grounded[k]]
        f = [k for k in ids if not grounded[k]]
        gruns[xz] = [(rs[k], re_[k]) for k in g]
        for k in g:
            ground_d[rs[k]] += 1
            ground_d[re_[k]] -= 1
        if g:
            gtop[xz] = max(re_[k] for k in g) - 1 + Y0
        if f:
            fbot[xz] = min(rs[k] for k in f) + Y0
            for k in f:
                fsize[find(k)] += re_[k] - rs[k]
            if g:
                gap_of[xz] = fbot[xz] - gtop[xz] - 1
    psize = collections.Counter()
    for k in range(len(rs)):
        psize[find(k)] += re_[k] - rs[k]
    big = [v for _, v in psize.most_common(2)]
    edge = {"north": 0, "south": 0, "west": 0, "east": 0}
    xw, xe, zn, zs = cx1 * 16, cx2 * 16 + 15, cz1 * 16, cz2 * 16 + 15
    for (x, z), col in cols.items():
        n = len(col) - col.count(0)
        if n:
            for side, hit in (("north", z == zn), ("south", z == zs), ("west", x == xw), ("east", x == xe)):
                if hit:
                    edge[side] += n
    print("survey: blocks on the box's edges: " + ", ".join("%s %d" % kv for kv in edge.items())
          + " (the mainland lies outside the box: a piece of it inside would cross an edge; east is the Mining Isle's grid)")
    print("survey: pieces by size: largest %s, next %s blocks" % (big[0] if big else 0, big[1] if len(big) > 1 else 0))
    print("survey: %d runs in %d pieces; ground pieces %d; floating pieces %d (largest: %s blocks)" % (
        len(rs), len({find(k) for k in range(len(rs))}), len(roots), len(fsize),
        ", ".join(str(v) for _, v in fsize.most_common(5)) or "-"))
    ground = []
    run = 0
    for i in range(H):
        run += ground_d[i]
        ground.append(run)

    def yrow(a, b, step):
        out = []
        for y in range(a, b + 1, step):
            i = y - Y0
            out.append("y%d t%d g%d f%d w%d" % (y, total[i], ground[i], total[i] - ground[i], liquid[i]))
        return out

    print("survey: per height (t solid, g ground, f floating, w water/lava):")
    rows = yrow(30, 140, 2)
    for k in range(0, len(rows), 4):
        print("  " + "  |  ".join(rows[k:k + 4]))
    hi = [y for y in range(141, Y1 + 1) if total[y - Y0]]
    print("survey: solid above y 140: %d blocks, highest y %s" % (sum(total[y - Y0] for y in hi), max(hi) if hi else "-"))
    print("survey: solid below y 30: %d blocks (ground rows %d columns)" % (sum(total[:30 - Y0]), len(gtop)))

    def hist(d, name):
        c = collections.Counter(min(max(v, 30), 140) // 4 * 4 for v in d.values())
        print("survey: %s (columns per 4 heights, 28 = at or below 31, 140 = 140 and up):" % name)
        print("  " + "  ".join("%d:%d" % (k, c[k]) for k in sorted(c)))

    hist(gtop, "ground top")
    hist(fbot, "lowest floating block")
    gmax = max(gtop.values()) if gtop else None
    fmin = min(fbot.values()) if fbot else None
    gx = max(gtop, key=gtop.get) if gtop else None
    fx = min(fbot, key=fbot.get) if fbot else None
    print("survey: ground highest y %s at %s; floating lowest y %s at %s" % (gmax, gx, fmin, fx))
    for t in (60, 64, 66, 70, 80, 90):
        print("  ground top >= %d: %d columns; floating starts below %d: %d columns"
              % (t, sum(1 for v in gtop.values() if v >= t), t, sum(1 for v in fbot.values() if v < t)))
    gc = collections.Counter(min(v, 40) // 2 * 2 for v in gap_of.values())
    print("survey: air gap between ground and floating (columns per 2 blocks, 40 = 40+): "
          + "  ".join("%d:%d" % (k, gc[k]) for k in sorted(gc)))

    # the new isle's underside against the ground
    scols = columns(stage)[0]
    sbot = {xz: c.find(1) + Y0 for xz, c in scols.items() if c.find(1) >= 0}
    clash = [xz for xz, b in sbot.items() if gtop.get(xz) is not None and gtop[xz] >= b]
    close = [xz for xz, b in sbot.items() if gtop.get(xz) is not None and 0 <= b - gtop[xz] - 1 < 8]
    print("survey: new isle: %d columns, lowest y %s; columns where the ground reaches it: %d; with under 8 air: %d"
          % (len(sbot), min(sbot.values()) if sbot else "-", len(clash), len(close)))

    # maps: one character per chunk (16 x 16 columns), side by side; west left, north (low z) up
    x0, z0 = cx1 * 16, cz1 * 16
    print("survey: maps, one char per chunk (x %d.. left to right, z %d.. top to bottom); height code: 0 = y 40-43,"
          " each next char +4 (a = 80, k = 120, u = 160), '-' below 40, '.' nothing" % (x0, z0))
    print("  %-26s %-26s %-26s" % ("ground top (highest)", "floating (lowest)", "new isle (lowest)"))
    grids = []
    for d, pick in ((gtop, max), (fbot, min), (sbot, min)):
        rows = []
        for gz in range(0, D, 16):
            line = []
            for gxx in range(0, W, 16):
                vals = [d[(x0 + gxx + i, z0 + gz + j)] for i in range(16) for j in range(16)
                        if (x0 + gxx + i, z0 + gz + j) in d]
                line.append(ch(pick(vals)) if vals else ".")
            rows.append("|" + "".join(line) + "|")
        grids.append(rows)
    for r in zip(*grids):
        print("  " + " ".join(r))

    # the commonest blocks near the cut, ground and floating apart (y 48..95)
    gn, fn = collections.Counter(), collections.Counter()
    for (at, sy), (names, idx) in near.items():
        bx, bz = at[0] * 16, at[1] * 16
        for i, p in enumerate(idx):
            n = names[p]
            if n in G.AIR or n in (b"minecraft:water", b"minecraft:lava"):
                continue
            y = sy + (i >> 8)
            xz = (bx + (i & 15), bz + ((i >> 4) & 15))
            yi = y - Y0
            isg = any(a <= yi < b for a, b in gruns.get(xz, ()))
            (gn if isg else fn)[n.decode().replace("minecraft:", "")] += 1
    print("survey: commonest ground blocks y 48..95: " + ", ".join("%s %d" % kv for kv in gn.most_common(10)))
    print("survey: commonest floating blocks y 48..95: " + ", ".join("%s %d" % kv for kv in fn.most_common(10)))

    low = m["blocks"]["y"][0]                     # the new isle's lowest block: a cut never lies above it
    top = low if fmin is None else min(fmin, low)  # the highest cut that still takes every floating block
    old_blocks = sum(psize.values())
    if edge["north"] == 0 and edge["south"] == 0 and edge["west"] == 0 and (len(big) < 2 or big[1] <= OTHER_MAX):
        # nothing in the box reaches out to the mainland: everything in it is the old isle and its crumbs
        print("CUT: FIT y %d (the whole box: no block on its north, south and west edges, nothing but the old isle "
              "and pieces under %d blocks; %d old blocks go)" % (Y0, OTHER_MAX + 1, old_blocks))
    elif len(gtop) < GROUND_SHARE * W * D:
        print("CUT: NO FIT (ground found under only %d of %d columns - read by hand)" % (len(gtop), W * D))
    elif gmax is not None and gmax >= top:
        print("CUT: NO FIT (ground reaches y %d, floating starts at y %s, the new isle at y %d)" % (gmax, fmin, low))
    else:
        print("CUT: FIT y %d (ground up to y %s, floating from y %s, the new isle from y %d)" % (top, gmax, fmin, low))
    return 0


if __name__ == "__main__":
    if len(sys.argv) != 3:
        print(__doc__)
        sys.exit(2)
    sys.exit(main(sys.argv[1], sys.argv[2]))
