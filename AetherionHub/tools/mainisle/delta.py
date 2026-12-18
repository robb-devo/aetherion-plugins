"""Cut a delta stage: only the chunks of a new export whose island differs from the live stage's.

  python3 delta.py <out dir of the new build> <out dir of the live build> [delta dir]
                   [--skip x1,z1,x2,z2 ...] [--also x,z ...]           default delta dir: <new out>/delta

export.py writes every chunk of the cut box, and graft.py puts a stage in whole. Once the island is live, other
rounds graft their own isles over parts of the cut box (round forageisle: the Foraging Isle's stage over chunks
x 31..66, z -33..1) and players change chunks. A round that changes only parts of the island stages only those:

  * every chunk whose blocks or biomes differ between the two builds (both dumps, compared by block state name),
    taken byte for byte from the new build's full stage (<new out>/stage: run export.py first);
  * never a chunk that touches a --skip box (block coordinates, both corners inside the box);
  * and every chunk that holds an --also cell (x, z), e.g. where a block a plugin once placed must go.

The live build must be the very island the live stage was exported from: its content hash (export.content_hash)
must be the live stage's blocks_sha256 (--live-sha256, or the manifest of <live out>/stage).

decor.json is the new stage's whole decor: graft.py replaces every prop, rope and seat on the island's columns with it
(props are no chunk data). scenes.json and island.json, when the stage has them, go along whole. The manifest is the new stage's
plus "delta" (graft.py leaves the box's other chunks as they are), "delta_of" (the live stage's blocks_sha256),
"delta_chunks" and the --skip and --also it was cut with.
"""
import argparse
import json
import os
import shutil
import sys

import numpy as np

import land  # noqa: F401  (sets the toolkit path)
import plan as P
import export

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.normpath(os.path.join(HERE, "..", "..", ".."))
sys.path.insert(0, os.path.join(REPO, "AetherionMining", "tools", "isle"))
import swap  # noqa: E402


def load(out):
    meta = json.load(open(os.path.join(out, "dump", "meta.json"), encoding="utf-8"))
    blocks = np.memmap(os.path.join(out, "dump", "blocks.u16"), dtype=np.uint16, mode="r",
                       shape=(meta["sy"], meta["sz"], meta["sx"]))
    fields = np.load(os.path.join(out, "fields.npz"))
    doc = json.load(open(os.path.join(out, "decor.json"), encoding="utf-8"))
    return meta, blocks, fields, doc


def changed_columns(new, old):
    """(sz, sx) True where any block of the column or its biome differs, by name."""
    (nm, nb, nf, _), (om, ob, of, _) = new, old
    for k in ("x0", "y0", "z0", "sx", "sy", "sz"):
        if nm[k] != om[k]:
            sys.exit("the two builds do not cover the same box (%s %s against %s)" % (k, nm[k], om[k]))
    names = sorted(set(nm["palette"]) | set(om["palette"]))
    uid = {n: i for i, n in enumerate(names)}
    nmap = np.array([uid[n] for n in nm["palette"]], dtype=np.uint32)
    omap = np.array([uid[n] for n in om["palette"]], dtype=np.uint32)
    diff = np.zeros((nm["sz"], nm["sx"]), bool)
    for y in range(nm["sy"]):
        diff |= nmap[np.asarray(nb[y])] != omap[np.asarray(ob[y])]
    bnames = sorted(set(map(str, nf["biome_names"])) | set(map(str, of["biome_names"])))
    bid = {n: i for i, n in enumerate(bnames)}
    nbm = np.array([bid[str(n)] for n in nf["biome_names"]])[nf["biome"]]
    obm = np.array([bid[str(n)] for n in of["biome_names"]])[of["biome"]]
    bdiff = np.repeat(np.repeat(nbm != obm, 4, axis=0), 4, axis=1)[:nm["sz"], :nm["sx"]]
    return diff, diff | bdiff


def touches(cx, cz, box):
    x1, z1, x2, z2 = box
    return cx * 16 <= x2 and cx * 16 + 15 >= x1 and cz * 16 <= z2 and cz * 16 + 15 >= z1


def cut(new_out, old_out, dest=None, skip=(), also=(), live_sha256=None):
    dest = dest or os.path.join(new_out, "delta")
    stage = os.path.join(new_out, "stage")
    full = json.load(open(os.path.join(stage, "manifest.json"), encoding="utf-8"))
    new, old = load(new_out), load(old_out)
    if live_sha256 is None:
        mp = os.path.join(old_out, "stage", "manifest.json")
        if not os.path.isfile(mp):
            sys.exit("give --live-sha256 (the live stage's blocks_sha256) or keep <live out>/stage")
        live_sha256 = json.load(open(mp, encoding="utf-8"))["blocks_sha256"]
    got = export.content_hash(old[1], old[0]["palette"], old[3])
    if got != live_sha256:
        sys.exit("the live build is not the live stage's island (hash %s, the stage %s)" % (got[:8], live_sha256[:8]))
    if export.content_hash(new[1], new[0]["palette"], new[3]) != full["blocks_sha256"]:
        sys.exit("<new out>/stage is not this build's export: run export.py again")
    blocks_only, diff = changed_columns(new, old)
    x0, z0 = new[0]["x0"], new[0]["z0"]
    zs, xs = np.nonzero(diff)
    want = {(int(x) >> 4, int(z) >> 4) for x, z in zip((xs + x0).tolist(), (zs + z0).tolist())}
    bz, bx = np.nonzero(blocks_only)
    by_blocks = len({(int(x) >> 4, int(z) >> 4) for x, z in zip((bx + x0).tolist(), (bz + z0).tolist())})
    for (x, z) in also:
        want.add((x >> 4, z >> 4))
    skipped = sorted(c for c in want if any(touches(c[0], c[1], b) for b in skip))
    want -= set(skipped)
    # the chunks, byte for byte from the full stage
    if os.path.isdir(dest):
        shutil.rmtree(dest)
    os.makedirs(os.path.join(dest, "region"))
    taken, regions, mixed = set(), [], 0
    for name in full["regions"]:
        rx, rz = swap.region_of(name)
        chunks = swap.read_region(os.path.join(stage, "region", name))
        mine = {k: v for k, v in chunks.items() if (rx * 32 + k[0], rz * 32 + k[1]) in want}
        if not mine:
            continue
        swap.write_region(os.path.join(dest, "region", name), mine)
        regions.append(name)
        for k in mine:
            c = (rx * 32 + k[0], rz * 32 + k[1])
            taken.add(c)
            if any(touches(c[0], c[1], b) for b in P.ISLE_BOXES.values()):
                mixed += 1
    missing = sorted(want - taken)                                      # wholly inside another isle's box
    shutil.copy2(os.path.join(stage, "decor.json"), os.path.join(dest, "decor.json"))
    for f in ("scenes.json", "island.json"):
        if os.path.isfile(os.path.join(stage, f)):
            shutil.copy2(os.path.join(stage, f), os.path.join(dest, f))
    for f in ("graft.py", "farmgraft.py", "swap.py"):
        shutil.copy2(os.path.join(stage, f), os.path.join(dest, f))
    m = dict(full)
    m.update({"delta": True, "delta_of": live_sha256, "regions": sorted(regions),
              "staged_chunks": len(taken), "whole_chunks": len(taken) - mixed, "mixed_chunks": mixed,
              "delta_chunks": sorted([list(c) for c in taken]),
              "delta_skip": [list(b) for b in skip], "delta_also": [list(a) for a in also]})
    for k in ("chunks_with_blocks", "chunks_left_alone", "solid_blocks"):
        m.pop(k, None)
    with open(os.path.join(dest, "manifest.json"), "w", encoding="utf-8") as fh:
        json.dump(m, fh, indent=1)
    size = sum(os.path.getsize(os.path.join(dest, "region", n)) for n in regions)
    print("delta: %d of %d chunks (%d with other blocks, the rest by biome or --also; %d shared with another isle) "
          "in %d region files, %.1f MB -> %s" % (len(taken), full["staged_chunks"], by_blocks, mixed, len(regions),
                                                 size / 1e6, dest))
    if skipped:
        print("delta: %d changed chunks left out (--skip): %s" % (len(skipped), " ".join("%d,%d" % c for c in skipped)))
    if missing:
        print("delta: %d changed chunks are not in the stage (another isle's): %s" % (
            len(missing), " ".join("%d,%d" % c for c in missing)))
    return m


if __name__ == "__main__":
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("new_out")
    ap.add_argument("old_out")
    ap.add_argument("dest", nargs="?")
    ap.add_argument("--skip", action="append", default=[], help="x1,z1,x2,z2 (blocks): no chunk touching it")
    ap.add_argument("--also", action="append", default=[], help="x,z (a block): its chunk goes in")
    ap.add_argument("--live-sha256")
    a = ap.parse_args()
    cut(a.new_out, a.old_out, a.dest, [tuple(int(v) for v in s.split(",")) for s in a.skip],
        [tuple(int(v) for v in s.split(",")) for s in a.also], a.live_sha256)
