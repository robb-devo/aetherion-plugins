"""Write the generated isle as chunk sections, ready to be grafted into the main world in place.

  python export.py <out dir>      writes <out dir>/stage/

  stage/region/r.X.Z.mca    the isle's chunks (23 x 22), each holding ONLY the sections from y 32 up
  stage/decor.json          the model props and seats for AetherionCore's WorldDecor
  stage/manifest.json       which chunks, the cut height, how many blocks, a hash of the isle
  stage/graft.py, swap.py   the tools that put it in (copies, so the stage is all the server host needs)

The stage is not a world and its chunks are not whole chunks. graft.py (the Farming Isle's, which knows both isles)
keeps everything of the live world below the cut height and replaces only what is above it. The isle's lowest block
is at y 46 (`isle.MIN_Y`), the manifest's cut; the live round surveys the real box first (deploy survey.py) and may
cut lower (the whole box, as the Farming round did). The pier gates (pier_gate, pier_gate_open) are not in the
stage's decor.json: the plugin shows them per player (FishGates). Never run against a server from here.
"""
import hashlib
import json
import os
import shutil
import sys

import numpy as np

import isle as I
import fishkit as fk

import anvil  # noqa: E402
import decor  # noqa: E402
from world import BLOCK_ENTITY, base_name  # noqa: E402

FIRST_SECTION = 2                       # y 32: the lowest section the stage holds
WORLD_MIN_SECTION, WORLD_MAX_SECTION = -16, 19      # the main world's height since the deep-world data pack
GATE_CMDS = (8514, 8515)                # pier_gate, pier_gate_open: drawn per player by the plugin


def block_entities(w):
    ids = {}
    for i, s in enumerate(w.palette):
        n = base_name(s)
        be = BLOCK_ENTITY.get(n)
        if be is None and n.endswith("_sign"):
            be = "hanging_sign" if n.endswith("_hanging_sign") else "sign"
        if be is None and n.endswith("_banner"):
            be = "banner"
        if be is None and n.endswith("_bed"):
            be = "bed"
        if be:
            ids[i] = be
    by_chunk = {}
    if ids:
        ys, zs, xs = np.nonzero(np.isin(w.blocks, np.array(list(ids), dtype=np.uint16)))
        for xi, yi, zi in zip(xs.tolist(), ys.tolist(), zs.tolist()):
            x, y, z = xi + w.x0, yi + w.y0, zi + w.z0
            by_chunk.setdefault((x >> 4, z >> 4), []).append(
                w._be_tag(x, y, z, ids[int(w.blocks[yi, zi, xi])], w.bents.get((x, y, z))))
    return by_chunk


def content_hash(w):
    """One hash over every block of the isle (by state name, so palette order does not matter) and its props."""
    h = hashlib.sha256()
    names = sorted(set(w.palette))
    order = {n: i for i, n in enumerate(names)}
    remap = np.array([order[n] for n in w.palette], dtype=np.uint16)
    h.update("\n".join(names).encode())
    h.update(np.ascontiguousarray(remap[w.blocks]).astype("<u2").tobytes())
    h.update(json.dumps(decor.listing(w), sort_keys=True).encode())
    return h.hexdigest()


def export(w, g, out):
    stage = os.path.join(out, "stage")
    if os.path.isdir(stage):
        shutil.rmtree(stage)
    ys = np.nonzero(w.blocks.any(axis=(1, 2)))[0]
    low, high = int(ys.min()) + w.y0, int(ys.max()) + w.y0
    assert low >= I.MIN_Y >= FIRST_SECTION * 16, "the isle reaches below its floor"
    assert w.x0 % 16 == 0 and w.z0 % 16 == 0 and w.sx % 16 == 0 and w.sz % 16 == 0
    last = high >> 4
    # the dump's rows from y 64 up, padded to whole sections
    rows = np.zeros(((last - FIRST_SECTION + 1) * 16, w.sz, w.sx), dtype=w.blocks.dtype)
    off = w.y0 - FIRST_SECTION * 16                     # the dump starts above the first section (y 40 > y 32)
    assert off >= 0
    n = min(w.sy, rows.shape[0] - off)
    rows[off:off + n] = w.blocks[:n]
    anvil.MIN_SECTION, anvil.MAX_SECTION = WORLD_MIN_SECTION, WORLD_MAX_SECTION      # chunk_bytes writes yPos from this
    writer = anvil.RegionWriter(os.path.join(stage, "region"))
    bes = block_entities(w)
    cx0, cz0, ncx, ncz = w.x0 >> 4, w.z0 >> 4, w.sx >> 4, w.sz >> 4
    for cz in range(cz0, cz0 + ncz):
        for cx in range(cx0, cx0 + ncx):
            lx, lz = (cx - cx0) * 16, (cz - cz0) * 16
            column = rows[:, lz:lz + 16, lx:lx + 16]
            sections = []
            for sy in range(FIRST_SECTION, last + 1):
                k = sy - FIRST_SECTION
                part = column[k * 16:k * 16 + 16]
                sections.append(anvil.section_tag(sy, part if part.any() else None, w.palette, 0, w.biome_names))
            writer.put(cx, cz, anvil.chunk_bytes(cx, cz, sections, bes.get((cx, cz), [])))
    regions = sorted("r.%d.%d.mca" % k for k in writer.regions)
    writer.flush()
    listing = decor.listing(w)
    listing["props"] = [p for p in listing["props"] if p.get("cmd") not in GATE_CMDS]
    with open(os.path.join(stage, "decor.json"), "w", encoding="utf-8") as fh:
        json.dump(listing, fh, indent=1)
    manifest = {
        "isle": "fishing",
        "world": "world",
        "chunks": {"x": [cx0, cx0 + ncx - 1], "z": [cz0, cz0 + ncz - 1]},
        "blocks": {"x": [w.x0, w.x0 + w.sx - 1], "z": [w.z0, w.z0 + w.sz - 1], "y": [low, high]},
        "regions": regions,
        # graft.py: the live world stays as it is below this y; from it up the stage replaces everything
        "cut": I.MIN_Y,
        "sections": [FIRST_SECTION, last],
        "needs": {"min_y": WORLD_MIN_SECTION * 16, "height": (WORLD_MAX_SECTION - WORLD_MIN_SECTION + 1) * 16,
                  "data_version": anvil.DATA_VERSION},
        "solid_blocks": int(np.count_nonzero(w.blocks)),
        # the isle itself, independent of how the region files were compressed: an export made elsewhere must match
        "blocks_sha256": content_hash(w),
        "block_entities": sum(len(v) for v in bes.values()),
        "props": len(listing["props"]),
        "seats": len(listing.get("seats", [])),
        "return_pad": list(I.RETURN_PAD) + [I.QUAY],
    }
    with open(os.path.join(stage, "manifest.json"), "w", encoding="utf-8") as fh:
        json.dump(manifest, fh, indent=1)
    shutil.copy2(os.path.join(I.HERE, "graft.py"), os.path.join(stage, "graft.py"))
    shutil.copy2(os.path.join(fk.MINING, "swap.py"), os.path.join(stage, "swap.py"))
    print("stage: %d chunks in %s, y %d..%d (cut %d), %d props, %d solid blocks" % (
        ncx * ncz, regions, low, high, manifest["cut"], manifest["props"], manifest["solid_blocks"]))
    return manifest


if __name__ == "__main__":
    out_dir = sys.argv[1] if len(sys.argv) > 1 else os.path.join(I.HERE, "out")
    world, geo = I.build(export=True)          # no stand-in blocks: the props are in decor.json
    export(world, geo, out_dir)
