"""The Exile as one editable volume: read the surveyed world, change it, write what changed as a patch.

The Exile's map is not made from code that still exists; the forge starts from the world as it stands on the server
(a copy of its region files, see README.md) and rebuilds what is seen on it. Everything is a pass over one array of
blocks. What leaves the forge is the list of cells that differ from the survey; swap.py lays them into the server's
own chunks, so biomes, the block entities of untouched cells (signs, books, banners, beds), entities and whatever
the server changed since the survey stay as they are.
"""
import json
import os
import sys

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
TOOLKIT = os.environ.get("ISLE_TOOLKIT") or os.path.normpath(
    os.path.join(HERE, "..", "..", "..", "AetherionTutorial", "tools", "isle"))
sys.path.insert(0, TOOLKIT)

import nbt  # noqa: E402
import world as isle_world  # noqa: E402
import worldcut  # noqa: E402
from world import base_name  # noqa: E402

X0, Z0, SX, SZ = -256, -256, 544, 544          # the box the forge may build in (the map stands in x -160..207)
Y0, SY = -64, 384
AIRS = ("minecraft:air", "minecraft:cave_air", "minecraft:void_air")


class Exile(isle_world.World):
    """The isle toolkit's World, filled with the surveyed Exile. Cells the forge did not touch keep the state the
    server saved (finalize() only works out the connections of what changed and its neighbours)."""

    def __init__(self):
        super().__init__(X0, Z0, SX, SZ, Y0, SY)
        self.roots = {}            # (cx, cz) -> the server's chunk, as read
        self.old_bents = {}        # (x, y, z) -> the server's block entity tag
        self.orig = None
        self.base = None           # the state the live world has (a patch holds what differs from it)
        self.dv = 0
        self.far = []

    # ------------------------------------------------------------------ reading
    @classmethod
    def read(cls, src):
        w = cls()
        files, _level = worldcut._open_world(src)
        index = {a: 0 for a in AIRS}
        for _rel, data in sorted(files.items()):
            for root in worldcut._chunks(data):
                r = root.v
                w.dv = max(w.dv, r["DataVersion"].v)
                cx, cz = r["xPos"].v, r["zPos"].v
                bx, bz = cx * 16 - X0, cz * 16 - Z0
                if not (0 <= bx < SX and 0 <= bz < SZ):
                    w.far.append((cx, cz))                  # empty chunks far out: not the forge's business
                    continue
                w.roots[(cx, cz)] = root
                for s in r["sections"].v[1]:
                    sv = s.v
                    if "block_states" not in sv:
                        continue
                    bs = sv["block_states"].v
                    pal = [worldcut._state(p) for p in bs["palette"].v[1]]
                    if len(pal) == 1 and pal[0] in AIRS:
                        continue
                    ids = []
                    for p in pal:
                        i = index.get(p)
                        if i is None:
                            i = len(w.palette)
                            w.palette.append(p)
                            index[p] = i
                        ids.append(i)
                    ids = np.array(ids, np.uint16)
                    idx = worldcut._indices(bs["data"].v if "data" in bs else [], len(pal), w.dv) \
                        if len(pal) > 1 else np.zeros(4096, np.int64)
                    by = sv["Y"].v * 16 - Y0
                    if not 0 <= by < SY:
                        raise ValueError("section %d of chunk %d,%d lies outside the forge's box" % (sv["Y"].v, cx, cz))
                    w.blocks[by:by + 16, bz:bz + 16, bx:bx + 16] = ids[idx].reshape(16, 16, 16)
                bes = r.get("block_entities")
                if bes is not None:
                    for be in bes.v[1]:
                        b = be.v
                        w.old_bents[(b["x"].v, b["y"].v, b["z"].v)] = be
        for p, i in index.items():
            w.index[p] = i
            w.raw_index[p] = i
        w.orig = w.blocks.copy()
        w._names = None
        return w

    # ------------------------------------------------------------------ lookups
    def names(self):
        """Base name per palette id (cached until the palette grows)."""
        if self._names is None or len(self._names) != len(self.palette):
            self._names = np.array([base_name(s) for s in self.palette])
        return self._names

    def is_name(self, pred):
        """Boolean table over the palette: pred(base name)."""
        return np.array([bool(pred(n)) for n in self.names()])

    def where(self, pred):
        """Boolean volume [y, z, x] of the cells whose base name satisfies pred."""
        return self.is_name(pred)[self.blocks]

    def sl(self, x1, y1, z1, x2, y2, z2):
        """Index slices of a world box (inclusive), clipped to the volume."""
        return (slice(max(y1 - Y0, 0), min(y2 - Y0 + 1, SY)), slice(max(z1 - Z0, 0), min(z2 - Z0 + 1, SZ)),
                slice(max(x1 - X0, 0), min(x2 - X0 + 1, SX)))

    def changed(self):
        return self.blocks != self.orig

    # ------------------------------------------------------------------ writing
    def thaw_changed(self):
        """finalize() may recompute a cell that changed and the cells that touch it; every other cell is frozen."""
        ch = self.changed()
        near = ch.copy()
        near[1:] |= ch[:-1]
        near[:-1] |= ch[1:]
        near[:, 1:] |= ch[:, :-1]
        near[:, :-1] |= ch[:, 1:]
        near[:, :, 1:] |= ch[:, :, :-1]
        near[:, :, :-1] |= ch[:, :, 1:]
        self.frozen = ~near

    def _be_kind(self):
        kinds = {}
        for i, n in enumerate(self.names()):
            be = isle_world.BLOCK_ENTITY.get(n)
            if be is None and n.endswith("_sign"):
                be = "hanging_sign" if n.endswith("_hanging_sign") else "sign"
            if be is None and n.endswith("_banner"):
                be = "banner"
            if be is None and n.endswith("_bed"):
                be = "bed"
            if be is None and (n.endswith("_skull") or n.endswith("_head")):
                be = "skull"
            if be is None and n in ("decorated_pot", "chiseled_bookshelf", "brewing_stand", "smoker", "blast_furnace",
                                    "lectern", "bell", "campfire", "soul_campfire", "barrel", "chest", "furnace",
                                    "trapped_chest", "hopper", "dropper", "dispenser", "jukebox", "beehive",
                                    "bee_nest", "enchanting_table", "ender_chest", "shulker_box"):
                be = n
            if be:
                kinds[i] = be
        return kinds

    def export(self, stage):
        """Write the patch: every cell that differs from the live world (the survey, or the state an earlier
        round brought live: self.base), with its new state. swap.py lays it into the
        live world cell by cell, so whatever the server changed since the survey in cells the forge left alone
        (a lantern the story plugin turned into light, an opened gate) stays as the server has it.

        patch.bin (zlib): "EXPATCH1", uint32 chunks; per chunk int32 cx, int32 cz, uint8 sections, uint16 block
        entities; per section int8 Y, uint16 count, a 512 byte mask when count < 4096 (bit i = cell i, cell
        i = (y * 16 + z) * 16 + x, lowest bit first), then count uint16 ids into the manifest's palette in cell
        order; per block entity uint32 length and the tag as an unnamed root compound."""
        import struct
        import zlib
        os.makedirs(stage, exist_ok=True)
        live = self.orig if self.base is None else self.base
        ch = self.blocks != live
        kinds = self._be_kind()
        names = self.names()
        used = np.unique(self.blocks[ch])
        remap = np.zeros(len(self.palette), np.uint16)
        remap[used] = np.arange(len(used), dtype=np.uint16)
        palette = []
        for i in used:
            name, props = nbt.parse_state(self.palette[int(i)])
            palette.append(name + ("[" + ",".join("%s=%s" % (k, props[k]) for k in sorted(props)) + "]" if props else ""))
        biome = "minecraft:plains"
        for root in self.roots.values():
            hit = next((s.v["biomes"] for s in root.v["sections"].v[1] if "biomes" in s.v), None)
            if hit is not None:
                biome = nbt.plain(hit)["palette"][0]
                break
        body = bytearray()
        touched, fresh, n_bes, n_sections = [], [], 0, 0
        for cz in range(Z0 >> 4, (Z0 + SZ) >> 4):
            for cx in range(X0 >> 4, (X0 + SX) >> 4):
                lx, lz = cx * 16 - X0, cz * 16 - Z0
                cch = ch[:, lz:lz + 16, lx:lx + 16]
                if not cch.any():
                    continue
                column = self.blocks[:, lz:lz + 16, lx:lx + 16]
                was = live[:, lz:lz + 16, lx:lx + 16]
                secs = bytearray()
                count_secs = 0
                for k in range(0, SY, 16):
                    m = cch[k:k + 16].reshape(-1)
                    n = int(m.sum())
                    if not n:
                        continue
                    secs += struct.pack("<bH", (k + Y0) // 16, n)
                    if n < 4096:
                        secs += np.packbits(m, bitorder="little").tobytes()
                    secs += remap[column[k:k + 16].reshape(-1)[m]].astype("<u2").tobytes()
                    count_secs += 1
                bes = []
                ys, zs, xs = np.nonzero(cch & np.isin(column, np.array(sorted(kinds), np.uint16)))
                for yi, zi, xi in zip(ys.tolist(), zs.tolist(), xs.tolist()):
                    i = int(column[yi, zi, xi])
                    x, y, z = xi + cx * 16, yi + Y0, zi + cz * 16
                    if names[i] == names[int(was[yi, zi, xi])] and (x, y, z) not in self.bents:
                        continue                 # the same block in another state: the server's block entity stays
                    bes.append(nbt.dumps(self._be_tag(x, y, z, kinds[i], self.bents.get((x, y, z)))))
                body += struct.pack("<iiBH", cx, cz, count_secs, len(bes)) + secs
                for raw in bes:
                    body += struct.pack("<I", len(raw)) + raw
                n_bes += len(bes)
                n_sections += count_secs
                (touched if (cx, cz) in self.roots else fresh).append([cx, cz])
        blob = zlib.compress(b"EXPATCH1" + struct.pack("<I", len(touched) + len(fresh)) + bytes(body), 9)
        with open(os.path.join(stage, "patch.bin"), "wb") as fh:
            fh.write(blob)
        every = touched + fresh
        manifest = {
            "world": "aetherion_exile",
            "data_version": self.dv,
            "min_section": Y0 // 16,
            "max_section": (Y0 + SY) // 16 - 1,
            "biome": biome,
            "palette": palette,
            "chunks": len(every),
            "chunks_new": fresh,
            "sections": n_sections,
            "cells_changed": int(ch.sum()),
            "block_entities": n_bes,
            "regions": sorted({"r.%d.%d.mca" % (c[0] >> 5, c[1] >> 5) for c in every}),
        }
        with open(os.path.join(stage, "manifest.json"), "w", encoding="utf-8") as fh:
            json.dump(manifest, fh)
        return manifest

    def dump(self, folder):
        """The volume for the preview renderer (blocks.u16 + meta.json)."""
        os.makedirs(folder, exist_ok=True)
        self.blocks.tofile(os.path.join(folder, "blocks.u16"))
        meta = dict(sx=SX, sy=SY, sz=SZ, x0=X0, y0=Y0, z0=Z0, palette=self.palette, marks={})
        with open(os.path.join(folder, "meta.json"), "w", encoding="utf-8") as fh:
            json.dump(meta, fh)
