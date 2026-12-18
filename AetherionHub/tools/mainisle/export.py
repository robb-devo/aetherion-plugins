"""Write the built island as a stage: the chunks the swap puts into the live main world, the props, a manifest.

  python3 export.py <out dir of isle.py> [stage dir]        default stage: <out dir>/stage

  stage/region/r.X.Z.mca    every chunk of the cut box (plan.CUT) that is ours in whole or in part, each from the
                            world's floor (y -256) to its top: the island where we built, air everywhere else
  stage/decor.json          the model props, mooring lines and seats for AetherionCore's WorldDecor
  stage/scenes.json         the island's scenes and lamps by the hour for AetherionCore's scene engine (when
                            places.py wrote one into the out dir)
  stage/island.json         the notice boards, the casino's machines, the herds and the hidden chests for the
                            plugins (islandfile.py; when isle.py wrote one)
  stage/manifest.json       the cut box, the boxes that stay, the stitch, counts and a hash of the island
  stage/graft.py, farmgraft.py, swap.py    the tools that put it in (copies: the stage is all the host needs)

The stage is not a world. graft.py replaces whole chunks; where a chunk also holds columns of another isle's box
(plan.ISLE_BOXES) it keeps those columns of the live world block for block. Chunks that lie wholly inside such a
box are not in the stage at all. The one place where we build inside a box is the causeway's last course on the
Veil Quay's landing (mark `causeway_stitch`): there a block of ours goes only where the islet has air.

The stage holds the trees, rocks and ships of licensed packs (BUILDS.md): it is never committed. It works from
what isle.py wrote (dump, fields.npz, decor.json, isle.json); nothing is built again here. Never run graft.py
against a server from here: that is the live round.
"""
import hashlib
import json
import os
import shutil
import sys

import numpy as np

import land  # noqa: F401  (sets the toolkit path)
import plan as P

import anvil  # noqa: E402
import nbt  # noqa: E402
from world import BLOCK_ENTITY, base_name  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.normpath(os.path.join(HERE, "..", "..", ".."))
AIR = ("minecraft:air", "minecraft:cave_air", "minecraft:void_air")
OUTSIDE_BIOME = "minecraft:plains"


def keep_mask():
    """True for every column of the cut box that belongs to another isle (z, x from the cut's corner)."""
    x1, z1, x2, z2 = P.CUT
    m = np.zeros((z2 - z1 + 1, x2 - x1 + 1), bool)
    for (bx1, bz1, bx2, bz2) in P.ISLE_BOXES.values():
        ax1, az1, ax2, az2 = max(bx1, x1), max(bz1, z1), min(bx2, x2), min(bz2, z2)
        if ax1 <= ax2 and az1 <= az2:
            m[az1 - z1:az2 - z1 + 1, ax1 - x1:ax2 - x1 + 1] = True
    return m


def content_hash(blocks, palette, doc):
    """One hash over every block (by state name, so palette order does not matter) and the props."""
    h = hashlib.sha256()
    names = sorted(set(palette))
    order = {n: i for i, n in enumerate(names)}
    remap = np.array([order[n] for n in palette], dtype=np.uint16)
    h.update("\n".join(names).encode())
    for y in range(blocks.shape[0]):
        h.update(np.ascontiguousarray(remap[blocks[y]]).astype("<u2").tobytes())
    h.update(json.dumps(doc, sort_keys=True).encode())
    return h.hexdigest()


def export(out, stage=None):
    stage = stage or os.path.join(out, "stage")
    if os.path.isdir(stage):
        shutil.rmtree(stage)
    meta = json.load(open(os.path.join(out, "dump", "meta.json"), encoding="utf-8"))
    isle = json.load(open(os.path.join(out, "isle.json"), encoding="utf-8"))
    assert isle["window"] == [P.X0, P.Z0, P.X0 + P.SX - 1, P.Z0 + P.SZ - 1], "a window build is not the island"
    fields = np.load(os.path.join(out, "fields.npz"))
    assert "biome" in fields.files, "this build is older than isle.py's biome map: build again"
    palette = meta["palette"]
    blocks = np.memmap(os.path.join(out, "dump", "blocks.u16"), dtype=np.uint16, mode="r",
                       shape=(meta["sy"], meta["sz"], meta["sx"]))
    x0, y0, z0, sx, sy, sz = meta["x0"], meta["y0"], meta["z0"], meta["sx"], meta["sy"], meta["sz"]
    assert (x0, z0, sx, sz) == (P.X0, P.Z0, P.SX, P.SZ) and y0 % 16 == 0 and sy % 16 == 0
    cx1, cz1, cx2, cz2 = P.CUT[0] >> 4, P.CUT[1] >> 4, P.CUT[2] >> 4, P.CUT[3] >> 4
    assert P.CUT[0] % 16 == 0 and P.CUT[1] % 16 == 0 and (P.CUT[2] + 1) % 16 == 0 and (P.CUT[3] + 1) % 16 == 0
    assert P.CUT[0] <= x0 and P.CUT[1] <= z0 and P.CUT[2] >= x0 + sx - 1 and P.CUT[3] >= z0 + sz - 1
    keep = keep_mask()
    airy = np.array([s.split("[")[0] in AIR for s in palette])
    # ---- what we hold inside another isle's box: only the stitch
    fx, fz = x0 - P.CUT[0], z0 - P.CUT[1]
    inbox = keep[fz:fz + sz, fx:fx + sx]
    st = isle["marks"]["causeway_stitch"]
    stitch_cells = 0
    bad = []
    zs, xs = np.nonzero(inbox)
    cols = np.zeros((sz, sx), bool)
    for lo in range(0, sy, 16):
        cols |= ~airy[np.asarray(blocks[lo:lo + 16])].all(axis=0)
    zs, xs = np.nonzero(cols & inbox)
    stitch = None
    if len(zs):
        stitch = [int(xs.min()) + x0, int(zs.min()) + z0, int(xs.max()) + x0, int(zs.max()) + z0]
        part = np.asarray(blocks[:, stitch[1] - z0:stitch[3] - z0 + 1, stitch[0] - x0:stitch[2] - x0 + 1])
        stitch_cells = int((~airy[part]).sum())
        if not (st[0] - 1 <= stitch[0] and stitch[2] <= st[2] + 1 and st[1] - 1 <= stitch[1] and stitch[3] <= st[3] + 1):
            bad.append("blocks of ours inside another isle's box beyond the causeway's stitch: %s" % stitch)
    if bad:
        sys.exit("\n".join(bad))
    # ---- block entities (the bells)
    ids = {}
    for i, s in enumerate(palette):
        be = BLOCK_ENTITY.get(base_name(s))
        if be:
            ids[i] = be
    bes, be_count = {}, {}
    for i, be in ids.items():
        for lo in range(0, sy, 16):
            ys, zz, xx = np.nonzero(np.asarray(blocks[lo:lo + 16]) == i)
            for yy, z, x in zip(ys.tolist(), zz.tolist(), xx.tolist()):
                wx, wy, wz = x + x0, yy + lo + y0, z + z0
                bes.setdefault((wx >> 4, wz >> 4), []).append(nbt.Compound({
                    "id": nbt.String("minecraft:" + be), "x": nbt.Int(wx), "y": nbt.Int(wy), "z": nbt.Int(wz),
                    "keepPacked": nbt.Byte(0)}))
                be_count[be] = be_count.get(be, 0) + 1
    # ---- chunks
    anvil.MIN_SECTION, anvil.MAX_SECTION = P.WORLD_MIN_SECTION, P.WORLD_MAX_SECTION   # chunk_bytes writes yPos from this
    biome_names = [str(n) for n in fields["biome_names"]]
    if OUTSIDE_BIOME not in biome_names:
        biome_names.append(OUTSIDE_BIOME)
    outside = biome_names.index(OUTSIDE_BIOME)
    biome = fields["biome"]
    first, last = y0 >> 4, (y0 + sy - 1) >> 4
    writer = anvil.RegionWriter(os.path.join(stage, "region"))
    air_sections = {}
    whole = mixed = kept = holding = 0
    solid = 0
    for cz in range(cz1, cz2 + 1):
        lz = cz * 16 - z0
        for cx in range(cx1, cx2 + 1):
            lx = cx * 16 - x0
            k = keep[cz * 16 - P.CUT[1]:cz * 16 - P.CUT[1] + 16, cx * 16 - P.CUT[0]:cx * 16 - P.CUT[0] + 16]
            ours = 0 <= lx < sx and 0 <= lz < sz
            column = np.asarray(blocks[:, lz:lz + 16, lx:lx + 16]) if ours else None
            has = column is not None and not airy[column].all()
            if k.all() and not has:
                kept += 1
                continue                                                # another isle's chunk: not in the stage
            bcol = biome[lz // 4:lz // 4 + 4, lx // 4:lx // 4 + 4] if ours else None
            uniform = outside if bcol is None else (int(bcol.flat[0]) if (bcol == bcol.flat[0]).all() else None)
            sections = []
            for s in range(P.WORLD_MIN_SECTION, P.WORLD_MAX_SECTION + 1):
                part = None
                if has and first <= s <= last:
                    part = column[(s - first) * 16:(s - first) * 16 + 16]
                    if airy[part].all():
                        part = None
                if part is None and uniform is not None:
                    key = (s, uniform)
                    if key not in air_sections:
                        air_sections[key] = anvil.section_tag(s, None, palette, uniform, biome_names)
                    sections.append(air_sections[key])
                else:
                    biomes = uniform if uniform is not None else np.broadcast_to(bcol, (4, 4, 4))
                    sections.append(anvil.section_tag(s, part, palette, biomes, biome_names))
            writer.put(cx, cz, anvil.chunk_bytes(cx, cz, sections, bes.get((cx, cz), [])))
            if has:
                holding += 1
                solid += int((~airy[column]).sum())
            if k.any():
                mixed += 1
            else:
                whole += 1
    regions = sorted("r.%d.%d.mca" % k for k in writer.regions)
    writer.flush()
    doc = json.load(open(os.path.join(out, "decor.json"), encoding="utf-8"))
    with open(os.path.join(stage, "decor.json"), "w", encoding="utf-8") as fh:
        json.dump(doc, fh, indent=1)
    scenes = None                                                       # the island's scenes (scenes.py, places.py)
    if os.path.isfile(os.path.join(out, "scenes.json")):
        shutil.copy2(os.path.join(out, "scenes.json"), os.path.join(stage, "scenes.json"))
        scenes = json.load(open(os.path.join(out, "scenes.json"), encoding="utf-8"))
    island = None                                                       # boards, casino, herds, chests (islandfile.py)
    if os.path.isfile(os.path.join(out, "island.json")):
        shutil.copy2(os.path.join(out, "island.json"), os.path.join(stage, "island.json"))
        island = json.load(open(os.path.join(out, "island.json"), encoding="utf-8"))
    ys = np.nonzero(np.array([not airy[np.asarray(blocks[y])].all() for y in range(sy)]))[0]
    manifest = {
        "isle": "main",
        "world": "world",
        "chunks": {"x": [cx1, cx2], "z": [cz1, cz2]},
        "cut": {"x": [P.CUT[0], P.CUT[2]], "z": [P.CUT[1], P.CUT[3]]},
        "island": {"x": [x0, x0 + sx - 1], "z": [z0, z0 + sz - 1], "y": [int(ys.min()) + y0, int(ys.max()) + y0]},
        # the boxes of the other isles (x1, z1, x2, z2): their columns stay as they are in the live world
        "keep": {name: list(box) for name, box in P.ISLE_BOXES.items()},
        # inside a kept box: our blocks go only where the live cell is air (the causeway's last course)
        "stitch": stitch,
        "stitch_blocks": stitch_cells,
        "regions": regions,
        "sections": [P.WORLD_MIN_SECTION, P.WORLD_MAX_SECTION],
        "needs": {"min_y": P.WORLD_MIN_SECTION * 16,
                  "height": (P.WORLD_MAX_SECTION - P.WORLD_MIN_SECTION + 1) * 16, "data_version": anvil.DATA_VERSION},
        "staged_chunks": whole + mixed, "whole_chunks": whole, "mixed_chunks": mixed, "chunks_with_blocks": holding,
        "chunks_left_alone": kept,
        "solid_blocks": solid,
        # the island itself, independent of how the region files were compressed: an export made elsewhere must match
        "blocks_sha256": content_hash(blocks, palette, doc),
        "block_entities": be_count,
        "props": len(doc["props"]), "ropes": len(doc.get("ropes", [])), "seats": len(doc.get("seats", [])),
    }
    if scenes is not None:
        manifest["scenes"] = len(scenes["scenes"])
        manifest["scene_lamps"] = len(scenes.get("lamps", []))
    if island is not None:
        manifest["island_file"] = {k: len(island.get(k, [])) for k in ("boards", "casino", "fauna", "chests")}
    with open(os.path.join(stage, "manifest.json"), "w", encoding="utf-8") as fh:
        json.dump(manifest, fh, indent=1)
    shutil.copy2(os.path.join(HERE, "graft.py"), os.path.join(stage, "graft.py"))
    shutil.copy2(os.path.join(REPO, "AetherionFarming", "tools", "isle", "graft.py"), os.path.join(stage, "farmgraft.py"))
    shutil.copy2(os.path.join(REPO, "AetherionMining", "tools", "isle", "swap.py"), os.path.join(stage, "swap.py"))
    size = sum(os.path.getsize(os.path.join(stage, "region", n)) for n in regions)
    print("stage: %d chunks (%d whole, %d shared with another isle, %d left alone) in %d region files, %.1f MB"
          % (whole + mixed, whole, mixed, kept, len(regions), size / 1e6))
    print("stage: %d chunks hold blocks, %d solid blocks, y %d..%d; %s; %d props, %d ropes, %d seats; stitch %s (%d)"
          % (holding, solid, manifest["island"]["y"][0], manifest["island"]["y"][1], be_count, manifest["props"],
             manifest["ropes"], manifest["seats"], stitch, stitch_cells))
    return manifest


if __name__ == "__main__":
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    export(sys.argv[1], sys.argv[2] if len(sys.argv) > 2 else None)
