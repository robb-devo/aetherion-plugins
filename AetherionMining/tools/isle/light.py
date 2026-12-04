"""Sky light and block light of a dumped world, as the game would compute them, for the preview renderer.

  python light.py <dump dir>            writes <dump dir>/light.u8 (sky light << 4 | block light)

Sky light is 15 in every column open to the sky, all the way down, and loses one level per block from there.
Block light starts at a lamp's level and loses one per block. Full cubes stop both.
"""
import json
import os
import sys

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
TOOLKIT = os.environ.get("ISLE_TOOLKIT") or os.path.normpath(
    os.path.join(HERE, "..", "..", "..", "AetherionTutorial", "tools", "isle"))
sys.path.insert(0, TOOLKIT)

from world import base_name, is_full  # noqa: E402

EMIT = {"lantern": 15, "soul_lantern": 10, "lava": 15, "campfire": 15, "soul_campfire": 10, "magma_block": 3,
        "glowstone": 15, "shroomlight": 15, "pearlescent_froglight": 12, "ochre_froglight": 12, "verdant_froglight": 12, "sea_lantern": 15, "torch": 14, "wall_torch": 14, "fire": 15,
        "glow_lichen": 7, "amethyst_cluster": 5, "redstone_torch": 7, "candle": 3}
SEE_THROUGH = {"glass", "tinted_glass", "ice", "barrier", "light"}


def spread(level, solid, rounds):
    for _ in range(rounds):
        before = int(level.sum(dtype=np.int64))
        for axis in range(3):
            lo = [slice(None)] * 3
            hi = [slice(None)] * 3
            lo[axis], hi[axis] = slice(0, -1), slice(1, None)
            lo, hi = tuple(lo), tuple(hi)
            a = level[hi].astype(np.int8) - 1
            np.maximum(level[lo], np.maximum(a, 0).astype(np.uint8), out=level[lo])
            a = level[lo].astype(np.int8) - 1
            np.maximum(level[hi], np.maximum(a, 0).astype(np.uint8), out=level[hi])
        level[solid] = 0
        if int(level.sum(dtype=np.int64)) == before:
            break
    return level


def compute(dump):
    meta = json.load(open(os.path.join(dump, "meta.json"), encoding="utf-8"))
    blocks = np.fromfile(os.path.join(dump, "blocks.u16"), dtype=np.uint16).reshape(meta["sy"], meta["sz"], meta["sx"])
    names = [base_name(s) for s in meta["palette"]]
    solid_id = np.array([n != "air" and is_full(n) and n not in SEE_THROUGH and not n.endswith("glass")
                         and n not in EMIT for n in names])
    emit_id = np.array([EMIT.get(n, 0) for n in names], dtype=np.uint8)
    for i, state in enumerate(meta["palette"]):               # invisible light blocks carry their level
        if names[i] == "light":
            emit_id[i] = int(state.split("level=")[1].split("]")[0].split(",")[0]) if "level=" in state else 15
    solid = solid_id[blocks]
    open_sky = np.logical_and.accumulate(~solid[::-1], axis=0)[::-1]
    sky = np.where(open_sky, 15, 0).astype(np.uint8)
    sky = spread(sky, solid, 15)
    blk = emit_id[blocks]
    lamps = blk.copy()
    blk = spread(blk, solid, 15)
    blk = np.maximum(blk, lamps)
    ((sky << 4) | blk).astype(np.uint8).tofile(os.path.join(dump, "light.u8"))


if __name__ == "__main__":
    compute(sys.argv[1])
    print("light written")
