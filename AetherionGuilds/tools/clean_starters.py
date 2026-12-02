#!/usr/bin/env python3
"""
Clears the three personal island starters of everything man-made (2026-12-01).

Robb after a tester session: the starters need no odd buildings (the Grove's tent and camp, the Quarry's tool shed
and mine mouth, the Tide's house, pier and rowboat), just a nice, cozy, natural island to build on, because players
build themselves. This tool rewrites src/main/resources/templates/starter_{grove,quarry,tide}.schem in place:

  * every man-made block goes (wool, planks, fences, lanterns, chests, beds, the campfire, path rings, the sandstone
    pad, the boat, the pier and its posts, sheds, the mine mouth and its frame) together with its block entity;
  * a removed block that stood in water becomes water again (the pier posts, the boat in the lagoon);
  * a removed block in the ground layer or below takes the look of the natural ground around it (picked from
    its natural neighbours, so the surface keeps its mix instead of showing a bare patch);
  * where something stood on the ground, a few plants grow back at the density of the ground around it;
  * the old mine tunnel in the Quarry's outcrop is filled with the outcrop's own rock.

Dimensions, offset, spawn and the trees, pond, lagoon, ore outcrop and flowers stay as they are. The run is
deterministic (fixed seed per starter). Afterwards add the old files' SHA-256 to TemplateLibrary.RETIRED so live
servers replace their untouched extracted copies.

Usage: python3 clean_starters.py [templates_dir]    (needs nbtlib and numpy)
"""
import gzip
import hashlib
import io
import os
import random
import sys

import nbtlib
import numpy as np
from nbtlib import tag

HERE = os.path.dirname(os.path.abspath(__file__))
DEFAULT_DIR = os.path.join(HERE, "..", "src", "main", "resources", "templates")

MAN = {
    "white_wool", "light_gray_wool", "red_wool", "red_bed", "campfire", "chest", "barrel", "crafting_table",
    "furnace", "lantern", "spruce_fence", "spruce_planks", "dark_oak_planks", "spruce_slab", "oak_slab",
    "spruce_stairs", "spruce_door", "glass_pane", "spruce_trapdoor", "scaffolding", "anvil", "grindstone",
    "hopper", "stripped_spruce_log", "stripped_spruce_wood", "stripped_oak_log", "cobblestone_slab", "coal_block",
    "cobweb", "dirt_path", "smooth_sandstone", "cut_sandstone",
}
# single plants that may grow back on cleared soil
PLANTS = {"short_grass", "fern", "oxeye_daisy", "dandelion", "azure_bluet", "poppy", "cornflower", "moss_carpet"}
SOIL = {"grass_block", "moss_block", "podzol", "coarse_dirt", "rooted_dirt", "dirt"}
NOT_GROUND = PLANTS | {"air", "water", "sweet_berry_bush", "lily_pad", "seagrass", "kelp", "kelp_plant",
                       "sea_pickle", "sugar_cane", "hanging_roots"}
WATER = "minecraft:water[level=0]"
AIR = "minecraft:air"

# per starter: seed, spawn (relative to the origin, surface = y 0), boxes to fill with the rock around them
STARTERS = {
    "starter_grove": dict(seed=11, spawn=(0, 1, 12), fill=[]),
    "starter_quarry": dict(seed=23, spawn=(0, 1, 12), fill=[((-3, -1), (1, 3), (-8, -5))]),  # old mine tunnel
    "starter_tide": dict(seed=37, spawn=(0, 1, -12), fill=[]),
}


def base(state):
    return state.replace("minecraft:", "").split("[")[0]


def varints(data):
    out, i, n = [], 0, len(data)
    while i < n:
        value, shift = 0, 0
        while True:
            b = data[i]
            i += 1
            value |= (b & 0x7F) << shift
            if not b & 0x80:
                break
            shift += 7
        out.append(value)
    return out


def encode(values):
    out = bytearray()
    for v in values:
        while True:
            b = v & 0x7F
            v >>= 7
            if v:
                out.append(b | 0x80)
            else:
                out.append(b)
                break
    return out


def clean(path, cfg):
    f = nbtlib.load(path)
    s = f["Schematic"]
    W, H, L = int(s["Width"]), int(s["Height"]), int(s["Length"])
    blocks = s["Blocks"]
    pal = {int(v): str(k) for k, v in blocks["Palette"].items()}
    raw = bytes((x + 256) % 256 for x in blocks["Data"])
    ids = np.array(varints(raw), dtype=np.int32).reshape((H, L, W))  # index = x + z*W + y*W*L
    grid = [[[pal[int(ids[y, z, x])] for x in range(W)] for z in range(L)] for y in range(H)]
    ox, oy, oz = [-int(v) for v in s["Offset"]]
    rng = random.Random(cfg["seed"])

    def at(y, z, x):
        if 0 <= y < H and 0 <= z < L and 0 <= x < W:
            return grid[y][z][x]
        return AIR

    removed = [(y, z, x) for y in range(H) for z in range(L) for x in range(W) if base(grid[y][z][x]) in MAN]
    gone = set(removed)

    def natural_ground(y, z, x, radius=4):
        """Natural ground blocks on the same layer, nearest ring first (at least three if there are)."""
        found = []
        for r in range(1, radius + 1):
            for dz in range(-r, r + 1):
                for dx in range(-r, r + 1):
                    if max(abs(dz), abs(dx)) != r:
                        continue
                    q = (y, z + dz, x + dx)
                    if q in gone:
                        continue
                    st = at(*q)
                    if base(st) in NOT_GROUND or base(st) in MAN or "leaves" in st or "_log" in st or "_wood" in st:
                        continue
                    found.append(st)
            if len(found) >= 3:
                break
        return found

    def water_around(y, z, x):
        near = [at(y, z + dz, x + dx) for dz, dx in ((1, 0), (-1, 0), (0, 1), (0, -1))]
        return sum(1 for st in near if base(st) == "water") >= 2

    new = {}
    for (y, z, x) in removed:
        st = grid[y][z][x]
        rel = y - oy
        if "waterlogged=true" in st:
            new[(y, z, x)] = WATER
        elif rel <= 0 and water_around(y, z, x):
            new[(y, z, x)] = WATER
        elif rel <= 0:
            ground = natural_ground(y, z, x)
            new[(y, z, x)] = rng.choice(ground) if ground else "minecraft:stone"
        else:
            new[(y, z, x)] = AIR
    for (y, z, x), st in new.items():
        grid[y][z][x] = st

    # fill boxes (e.g. the mine tunnel) with the rock around them, bottom up
    filled = 0
    for (x0, x1), (y0, y1), (z0, z1) in cfg["fill"]:
        for ry in range(y0, y1 + 1):
            for rz in range(z0, z1 + 1):
                for rx in range(x0, x1 + 1):
                    y, z, x = ry + oy, rz + oz, rx + ox
                    if base(grid[y][z][x]) != "air":
                        continue
                    rock = [st for st in natural_ground(y, z, x, radius=3)
                            if base(st) not in SOIL and base(st) != "sand"]
                    grid[y][z][x] = rng.choice(rock) if rock else "minecraft:stone"
                    filled += 1

    # plants grow back on cleared soil at the density of the ground around it
    cleared = {(z, x) for (y, z, x) in removed}
    regrown = 0
    sy = oy  # the surface layer (relative y 0)
    for (z, x) in sorted(cleared):
        if base(grid[sy][z][x]) not in SOIL or base(grid[sy + 1][z][x]) != "air":
            continue
        around, plants = 0, []
        for dz in range(-4, 5):
            for dx in range(-4, 5):
                q = (z + dz, x + dx)
                if q in cleared or not (0 <= q[0] < L and 0 <= q[1] < W):
                    continue
                if base(grid[sy][q[0]][q[1]]) not in SOIL:
                    continue
                around += 1
                above = grid[sy + 1][q[0]][q[1]]
                if base(above) in PLANTS:
                    plants.append(above)
        if around and plants and rng.random() < len(plants) / around:
            grid[sy + 1][z][x] = rng.choice(plants)
            regrown += 1

    # checks
    for y in range(H):
        for z in range(L):
            for x in range(W):
                st = grid[y][z][x]
                if base(st) in MAN:
                    raise SystemExit(f"{path}: man-made block left at {x - ox},{y - oy},{z - oz}: {st}")
                if base(st) == "water":
                    for q in ((y - 1, z, x), (y, z + 1, x), (y, z - 1, x), (y, z, x + 1), (y, z, x - 1)):
                        if base(at(*q)) == "air":
                            raise SystemExit(f"{path}: water at {x - ox},{y - oy},{z - oz} would run out")
    sx, syy, sz = cfg["spawn"]
    for dy in (0, 1):
        st = grid[syy + dy + oy][sz + oz][sx + ox]
        if base(st) not in ("air",) and base(st) not in PLANTS:
            raise SystemExit(f"{path}: spawn not clear ({st})")
    if base(grid[oy][sz + oz][sx + ox]) in NOT_GROUND:
        raise SystemExit(f"{path}: nothing to stand on at the spawn")

    # write: fresh palette in first-use order, same size and offset, block entities of removed blocks dropped
    palette, data = {}, []
    for y in range(H):
        for z in range(L):
            for x in range(W):
                st = grid[y][z][x]
                if st not in palette:
                    palette[st] = len(palette)
                data.append(palette[st])
    blocks["Palette"] = tag.Compound({k: tag.Int(v) for k, v in palette.items()})
    blocks["Data"] = tag.ByteArray([b - 256 if b > 127 else b for b in encode(data)])
    kept = tag.List[tag.Compound]()
    dropped = 0
    for be in blocks.get("BlockEntities", []):
        px, py, pz = [int(v) for v in be["Pos"]]
        if (py, pz, px) in gone:
            dropped += 1
        else:
            kept.append(be)
    blocks["BlockEntities"] = kept
    buf = io.BytesIO()
    f.write(buf, byteorder="big")
    with open(path, "wb") as out:
        # fixed gzip time so the same input always gives the same bytes
        with gzip.GzipFile(fileobj=out, mode="wb", mtime=0) as gz:
            gz.write(buf.getvalue())
    print(f"{os.path.basename(path)}: removed {len(removed)} man-made blocks, dropped {dropped} block entities, "
          f"filled {filled}, regrew {regrown} plants, {len(kept)} block entities left")


def main():
    folder = sys.argv[1] if len(sys.argv) > 1 else DEFAULT_DIR
    for name, cfg in STARTERS.items():
        path = os.path.join(folder, name + ".schem")
        before = hashlib.sha256(open(path, "rb").read()).hexdigest()
        clean(path, cfg)
        after = hashlib.sha256(open(path, "rb").read()).hexdigest()
        print(f"  sha256 before {before}\n  sha256 after  {after}")


if __name__ == "__main__":
    main()
