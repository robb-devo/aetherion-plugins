#!/usr/bin/env python3
"""Round farmisle: does the Farming Isle's cut fit this world? Reads only (safe while the server runs).

  python3 gap.py <world folder> <stage folder>

graft.py keeps every live block below the cut (y 66) and replaces everything from the cut up inside the isle's 552
chunks. That is right only when the mainland under the isle stays below the cut and the old isle hangs wholly above
it: then the layer at the cut holds no block at all (terrain and the old isle are each one piece, so a piece that
crossed the cut would show there). This counts the solid blocks per height over every chunk of the stage, from 40
under the cut to the top, and prints one verdict line:

  GAP: FIT  ...        the cut lies in an empty layer: graft.py may run
  GAP: NO FIT ...      something crosses the cut: do not graft, decide by hand
  GAP: NO WORLD ...    chunks of the isle are not there (never generated): nothing to graft here

and how much stands above the cut ("old isle: N blocks"), so a server whose world never held the isle shows 0.
Exit 0 always (the verdict is the answer); 2 for a broken call.
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))


def main(world, stage):
    sys.path.insert(0, stage)
    import graft as G  # noqa: E402  (the stage's own copy, beside swap.py)
    import swap  # noqa: E402
    manifest = json.load(open(os.path.join(stage, "manifest.json")))
    cut = manifest["cut"]
    (cx1, cx2), (cz1, cz2) = manifest["chunks"]["x"], manifest["chunks"]["z"]
    mine = {(cx, cz) for cx in range(cx1, cx2 + 1) for cz in range(cz1, cz2 + 1)}
    layers, seen, broken = {}, set(), 0
    for name in manifest["regions"]:
        rx, rz = swap.region_of(name)
        path = os.path.join(world, "region", name)
        if not os.path.isfile(path):
            continue
        for (lx, lz), (raw, _) in swap.read_region(path).items():
            at = (rx * 32 + lx, rz * 32 + lz)
            if at not in mine:
                continue
            try:
                G.layer_counts(raw, cut - 40, 319, layers)
                seen.add(at)
            except Exception:  # noqa: BLE001 - a chunk it cannot read counts as missing
                broken += 1
    missing = len(mine) - len(seen)
    below = [y for y in range(cut - 40, cut) if layers.get(y, 0)]
    above = [y for y in range(cut, 320) if layers.get(y, 0)]
    old = sum(layers.get(y, 0) for y in range(cut, 320))
    print("gap: %d of %d chunks read (%d not there, %d unreadable), cut y %d" % (len(seen), len(mine), missing - broken, broken, cut))
    print("gap: per height " + "  ".join("y%d=%d" % (y, layers.get(y, 0)) for y in range(cut - 8, cut + 9)))
    print("gap: highest block below the cut y %s, lowest block from the cut up y %s, old isle: %d blocks up to y %s"
          % (max(below) if below else "-", min(above) if above else "-", old, max(above) if above else "-"))
    if missing:
        print("GAP: NO WORLD (%d of the isle's chunks are not in this world)" % missing)
    elif layers.get(cut, 0):
        print("GAP: NO FIT (%d blocks lie in the cut's own layer y %d)" % (layers[cut], cut))
    else:
        print("GAP: FIT (the layer y %d is empty; below it up to y %s, above it from y %s)"
              % (cut, max(below) if below else "-", min(above) if above else "-"))
    return 0


if __name__ == "__main__":
    if len(sys.argv) != 3:
        print(__doc__)
        sys.exit(2)
    sys.exit(main(sys.argv[1], sys.argv[2]))
