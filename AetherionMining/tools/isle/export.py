"""Write the generated isle as chunks, ready to be put into the main world in place.

  python export.py <out dir>      writes <out dir>/stage/

  stage/region/r.X.Z.mca    region files that hold ONLY the isle's chunks (20 x 20 chunks, y -256 .. 319)
  stage/decor.json          the model props (lamps, station bells) for AetherionCore's WorldDecor
  stage/manifest.json       which chunks, how many blocks, what the world needs

The stage is not a world. swap.py puts it into the live world's region files on the server (server stopped),
keeps a copy of everything it touches and can take it back. The chunks reach down to y -256, so the world must
run with the data pack in datapack/lullvane-deep-world (min_y -256, height 576) before they are loaded.
"""
import hashlib
import json
import os
import shutil
import sys

import numpy as np

import pillar as P

sys.path.insert(0, P.TOOLKIT)
import anvil  # noqa: E402
import decor  # noqa: E402
from world import BLOCK_ENTITY, base_name  # noqa: E402

MIN_SECTION, MAX_SECTION = -16, 19            # y -256 .. 319 (the data pack's world height)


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


def export(w, out):
    stage = os.path.join(out, "stage")
    if os.path.isdir(stage):
        shutil.rmtree(stage)
    anvil.MIN_SECTION, anvil.MAX_SECTION = MIN_SECTION, MAX_SECTION      # chunk_bytes writes yPos from this
    assert w.y0 == MIN_SECTION * 16 and w.sy % 16 == 0
    writer = anvil.RegionWriter(os.path.join(stage, "region"))
    bes = block_entities(w)
    cx0, cz0, ncx, ncz = w.x0 >> 4, w.z0 >> 4, w.sx >> 4, w.sz >> 4
    nsec = w.sy >> 4
    for cz in range(cz0, cz0 + ncz):
        for cx in range(cx0, cx0 + ncx):
            lx, lz = (cx - cx0) * 16, (cz - cz0) * 16
            column = w.blocks[:, lz:lz + 16, lx:lx + 16]
            sections = []
            for sy in range(MIN_SECTION, MAX_SECTION + 1):
                k = sy - MIN_SECTION
                part = column[k * 16:k * 16 + 16] if k < nsec else None
                states = part if part is not None and part.any() else None
                sections.append(anvil.section_tag(sy, states, w.palette, 0, w.biome_names))
            writer.put(cx, cz, anvil.chunk_bytes(cx, cz, sections, bes.get((cx, cz), [])))
    regions = sorted("r.%d.%d.mca" % k for k in writer.regions)
    writer.flush()
    with open(os.path.join(stage, "decor.json"), "w", encoding="utf-8") as fh:
        json.dump(decor.listing(w), fh, indent=1)
    manifest = {
        "world": "world",
        "chunks": {"x": [cx0, cx0 + ncx - 1], "z": [cz0, cz0 + ncz - 1]},
        "blocks": {"x": [w.x0, w.x0 + w.sx - 1], "z": [w.z0, w.z0 + w.sz - 1], "y": [w.y0, MAX_SECTION * 16 + 15]},
        "regions": regions,
        "needs": {"min_y": MIN_SECTION * 16, "height": (MAX_SECTION - MIN_SECTION + 1) * 16,
                  "datapack": "lullvane-deep-world"},
        "solid_blocks": int(np.count_nonzero(w.blocks)),
        # the isle itself, independent of how the region files were compressed: an export made elsewhere must match
        "blocks_sha256": content_hash(w),
        "props": len(w.props),
        "ore": getattr(w, "ore", {}),
    }
    with open(os.path.join(stage, "manifest.json"), "w", encoding="utf-8") as fh:
        json.dump(manifest, fh, indent=1)
    print("stage: %d chunks in %s, %d props, %d solid blocks" % (ncx * ncz, regions, len(w.props), manifest["solid_blocks"]))
    return manifest


if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(P.HERE, "out")
    world = P.build()
    P.dress(world)
    world.finalize()                               # no stand-in blocks: the lamps are props in decor.json
    export(world, out)
