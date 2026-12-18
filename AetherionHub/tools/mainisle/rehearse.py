"""Rehearse the swap: graft the stage into a world that is not the live one, and prove what happened.

  python3 rehearse.py fake <out dir of isle.py> <work dir>
        a made-up world with every case graft.py knows, on purpose: live chunks on our columns, chunks the world
        does not have, a chunk shared with another isle, one that is only half generated, entities, points of
        interest and props on our columns, on kept columns and outside the box
  python3 rehearse.py real <out dir of isle.py> <world folder> <work dir> [live Hub config.yml]
        a copy of the surveyed main world (docs/mainisland/survey): dry run, graft, proof, pad arcs, a map of the
        result with the isles beside it, rollback, proof that the copy is the survey again

Both take the stage from <out dir>/stage (export.py) and run the stage's own graft.py, as the live round will.
What "proof" means here:
  * every chunk the stage does not hold is the same bytes as before (the other isles, the rest of the world)
  * every block of the cut box is what it must be: ours from the dump, air where we built nothing, and on the
    columns of another isle's box the live block, except in the stitch where the live cell was air
  * after --rollback every file has the hash it had before
  * the eight pads' arcs clear the terrain (IslandLaunchPads.measure(), rebuilt here on the grafted blocks)
Nothing this writes may be committed: the work dir holds the surveyed map.
"""
import hashlib
import json
import math
import os
import shutil
import struct
import subprocess
import sys
import zlib
import gzip

import numpy as np

import land  # noqa: F401  (sets the toolkit path)
import plan as P

import anvil  # noqa: E402
import nbt  # noqa: E402
import worldcut  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
AIRS = ("minecraft:air", "minecraft:cave_air", "minecraft:void_air")
# what a rider passes through (Block.isPassable): no collision shape
PASS_EXACT = {"air", "cave_air", "void_air", "light", "water", "short_grass", "tall_grass", "fern", "large_fern",
              "dead_bush", "dandelion", "poppy", "blue_orchid", "allium", "azure_bluet", "oxeye_daisy", "cornflower",
              "lily_of_the_valley", "sunflower", "lilac", "rose_bush", "peony", "torchflower", "pink_petals",
              "brown_mushroom", "red_mushroom", "sweet_berry_bush", "wheat", "carrots", "potatoes", "beetroots",
              "sugar_cane", "vine", "glow_lichen", "hanging_roots", "spore_blossom", "cobweb", "torch", "wall_torch",
              "seagrass", "tall_seagrass", "kelp", "kelp_plant", "structure_void", "small_dripleaf", "crimson_roots",
              "warped_roots", "nether_sprouts", "string", "tripwire", "rail", "lever", "redstone_torch",
              "bubble_column", "fire", "soul_fire", "cave_vines", "cave_vines_plant", "weeping_vines", "twisting_vines"}
PASS_END = ("_tulip", "_sapling", "_sign", "_banner", "_button", "_pressure_plate", "_coral_fan", "_wall_fan")


def canon(state):
    name, props = nbt.parse_state(state)
    return name + ("[" + ",".join("%s=%s" % (k, props[k]) for k in sorted(props)) + "]" if props else "")


def passable(state):
    n = state.split("[")[0].replace("minecraft:", "")
    return n in PASS_EXACT or n.endswith(PASS_END)


def sha(path):
    h = hashlib.sha256()
    with open(path, "rb") as fh:
        for part in iter(lambda: fh.read(1 << 20), b""):
            h.update(part)
    return h.hexdigest()


def hashes(folder):
    out = {}
    for root, _dirs, names in os.walk(folder):
        for n in names:
            p = os.path.join(root, n)
            out[os.path.relpath(p, folder)] = sha(p)
    return out


def raw_chunks(path):
    """{(cx, cz): the chunk's stored bytes} of one region file."""
    out = {}
    if not os.path.isfile(path):
        return out
    data = open(path, "rb").read()
    _, rx, rz, _ = os.path.basename(path).split(".")
    rx, rz = int(rx), int(rz)
    for i in range(1024):
        off = int.from_bytes(data[i * 4:i * 4 + 3], "big")
        if off == 0 or data[i * 4 + 3] == 0:
            continue
        start = off * 4096
        n = struct.unpack_from(">i", data, start)[0]
        out[(rx * 32 + i % 32, rz * 32 + i // 32)] = data[start:start + 4 + n]
    return out


def root_of(raw):
    comp, body = raw[4], raw[5:]
    buf = zlib.decompress(body) if comp == 2 else gzip.decompress(body) if comp == 1 else body
    nlen = struct.unpack_from(">H", buf, 1)[0]
    return nbt._read(buf, 3 + nlen, buf[0])[0]


def sections(root, names):
    """{section y: array [y, z, x] of ids into `names` (a growing list of canonical state names)} of a chunk."""
    index = sections.index
    r = root.v
    dv = r["DataVersion"].v
    out = {}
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
                i = len(names)
                names.append(p)
                index[p] = i
            ids.append(i)
        idx = worldcut._indices(bs["data"].v if "data" in bs else [], len(pal), dv) if len(pal) > 1 \
            else np.zeros(4096, np.int64)
        out[sv["Y"].v] = np.array(ids, np.int32)[idx].reshape(16, 16, 16)
    return out


sections.index = {}


class Blocks:
    """Any block of a world folder by coordinate, chunks read as they are asked for."""

    def __init__(self, world):
        self.world = world
        self.regions, self.chunks = {}, {}
        self.names = ["minecraft:air"]
        sections.index.setdefault("minecraft:air", 0)

    def chunk(self, cx, cz):
        key = (cx, cz)
        if key not in self.chunks:
            rk = (cx >> 5, cz >> 5)
            if rk not in self.regions:
                self.regions[rk] = raw_chunks(os.path.join(self.world, "region", "r.%d.%d.mca" % rk))
            raw = self.regions[rk].get(key)
            self.chunks[key] = sections(root_of(raw), NAMES) if raw else {}
        return self.chunks[key]

    def name(self, x, y, z):
        sec = self.chunk(x >> 4, z >> 4).get(y >> 4)
        return "minecraft:air" if sec is None else NAMES[int(sec[y & 15, z & 15, x & 15])]


NAMES = ["minecraft:air"]
sections.index["minecraft:air"] = 0
for _a in AIRS[1:]:
    sections.index[_a] = 0


def run(stage, world, backup, *flags):
    cmd = [sys.executable, os.path.join(stage, "graft.py"), "--world", world, "--backup", backup] + list(flags)
    if "--rollback" not in flags:
        cmd += ["--stage", stage]
    p = subprocess.run(cmd, capture_output=True, text=True)
    return p.returncode, p.stdout + p.stderr


class Proof:
    def __init__(self):
        self.lines, self.bad = [], 0

    def add(self, ok, text):
        self.lines.append(("  ok   " if ok else "  BAD  ") + text)
        self.bad += 0 if ok else 1
        print(self.lines[-1], flush=True)


def keep_columns(manifest):
    (x1, x2), (z1, z2) = manifest["cut"]["x"], manifest["cut"]["z"]
    keep = np.zeros((z2 - z1 + 1, x2 - x1 + 1), bool)
    for (bx1, bz1, bx2, bz2) in manifest["keep"].values():
        ax1, az1, ax2, az2 = max(bx1, x1), max(bz1, z1), min(bx2, x2), min(bz2, z2)
        if ax1 <= ax2 and az1 <= az2:
            keep[az1 - z1:az2 - z1 + 1, ax1 - x1:ax2 - x1 + 1] = True
    stitch = np.zeros_like(keep)
    s = manifest.get("stitch")
    if s:
        stitch[s[1] - z1:s[3] - z1 + 1, s[0] - x1:s[2] - x1 + 1] = True
    return keep, stitch


def prove_blocks(out, manifest, before, after, proof):
    """Every block of the cut box in the grafted world against what it must be."""
    meta = json.load(open(os.path.join(out, "dump", "meta.json"), encoding="utf-8"))
    dump = np.memmap(os.path.join(out, "dump", "blocks.u16"), dtype=np.uint16, mode="r",
                     shape=(meta["sy"], meta["sz"], meta["sx"]))
    x0, y0, z0, sx, sy, sz = meta["x0"], meta["y0"], meta["z0"], meta["sx"], meta["sy"], meta["sz"]
    for s in meta["palette"]:                                           # the dump's ids -> the shared names
        c = canon(s)
        if c not in sections.index:
            sections.index[c] = len(NAMES)
            NAMES.append(c)
    remap = np.array([sections.index[canon(s)] for s in meta["palette"]], np.int32)
    keep, stitch = keep_columns(manifest)
    (cx1, cx2), (cz1, cz2) = manifest["chunks"]["x"], manifest["chunks"]["z"]
    X1, Z1 = manifest["cut"]["x"][0], manifest["cut"]["z"][0]
    s_lo, s_hi = manifest["sections"]
    wrong = ours = kept = stitched = held = 0
    first = None
    checked = 0
    seen = set()
    for name in sorted(n for n in os.listdir(os.path.join(after, "region")) if n.endswith(".mca")):
        new = raw_chunks(os.path.join(after, "region", name))
        old = None
        for (cx, cz), raw in new.items():
            if not (cx1 <= cx <= cx2 and cz1 <= cz <= cz2):
                continue
            seen.add((cx, cz))
            k = keep[cz * 16 - Z1:cz * 16 - Z1 + 16, cx * 16 - X1:cx * 16 - X1 + 16]
            if k.all() and not stitch[cz * 16 - Z1:cz * 16 - Z1 + 16, cx * 16 - X1:cx * 16 - X1 + 16].any():
                continue                                                # another isle's own chunk: proven by bytes
            st = stitch[cz * 16 - Z1:cz * 16 - Z1 + 16, cx * 16 - X1:cx * 16 - X1 + 16]
            got = sections(root_of(raw), NAMES)
            live = {}
            if k.any():
                if old is None:
                    old = raw_chunks(os.path.join(before, "region", name))
                if (cx, cz) in old:
                    live = sections(root_of(old[(cx, cz)]), NAMES)
            lx, lz = cx * 16 - x0, cz * 16 - z0
            inside = 0 <= lx < sx and 0 <= lz < sz
            checked += 1
            for s in range(s_lo, s_hi + 1):
                g = got.get(s)
                want = np.zeros((16, 16, 16), np.int32)
                ly = s * 16 - y0
                if inside and 0 <= ly < sy:
                    want = remap[np.asarray(dump[ly:ly + 16, lz:lz + 16, lx:lx + 16])]
                if k.any():
                    l = live.get(s)
                    l = np.zeros((16, 16, 16), np.int32) if l is None else l
                    take = np.broadcast_to(st, (16, 16, 16)) & (l == 0) & (want != 0)
                    stitched += int(take.sum())
                    held += int((np.broadcast_to(st, (16, 16, 16)) & (l != 0) & (want != 0)).sum())
                    mixed = np.where(np.broadcast_to(k, (16, 16, 16)) & ~take, l, want)
                    kept += int((np.broadcast_to(k, (16, 16, 16)) & (l != 0)).sum())
                    want = mixed
                g = np.zeros((16, 16, 16), np.int32) if g is None else g
                diff = g != want
                if diff.any():
                    wrong += int(diff.sum())
                    if first is None:
                        yy, zz, xx = [int(v[0]) for v in np.nonzero(diff)]
                        first = "%d %d %d: %s, must be %s" % (cx * 16 + xx, s * 16 + yy, cz * 16 + zz,
                                                               NAMES[int(g[yy, zz, xx])], NAMES[int(want[yy, zz, xx])])
                ours += int((want != 0).sum())
    absent = lost = 0
    for cz in range(cz1, cz2 + 1):                                      # no chunk there: then we built nothing there
        for cx in range(cx1, cx2 + 1):
            if (cx, cz) in seen:
                continue
            absent += 1
            lx, lz = cx * 16 - x0, cz * 16 - z0
            if 0 <= lx < sx and 0 <= lz < sz and not keep[cz * 16 - Z1:cz * 16 - Z1 + 16,
                                                         cx * 16 - X1:cx * 16 - X1 + 16].all():
                n = int((remap[np.asarray(dump[:, lz:lz + 16, lx:lx + 16])] != 0).sum())
                lost += n
                if n and first is None:
                    first = "chunk %d %d is not in the world and holds %d of our blocks" % (cx, cz, n)
    wrong += lost
    proof.add(wrong == 0, "the cut box block for block: %d chunks read, %d blocks stand as they must, %d differ; "
              "%d places of the box have no chunk, %d of our blocks are missing there%s"
              % (checked, ours, wrong - lost, absent, lost, "" if first is None else " (first: %s)" % first))
    proof.add(True, "on other isles' columns in shared chunks %d live blocks stand untouched; the stitch set %d of "
              "our blocks and left %d cells to the islet" % (kept, stitched, held))
    return stitched, held


def prove_untouched(manifest, before, after, proof, sides=("region", "entities", "poi")):
    """Every chunk the stage does not hold is the same bytes as before."""
    (cx1, cx2), (cz1, cz2) = manifest["chunks"]["x"], manifest["chunks"]["z"]
    keep, stitch = keep_columns(manifest)
    X1, Z1 = manifest["cut"]["x"][0], manifest["cut"]["z"][0]

    def ours(cx, cz):
        if not (cx1 <= cx <= cx2 and cz1 <= cz <= cz2):
            return False
        return not keep[cz * 16 - Z1:cz * 16 - Z1 + 16, cx * 16 - X1:cx * 16 - X1 + 16].all() or \
            bool(stitch[cz * 16 - Z1:cz * 16 - Z1 + 16, cx * 16 - X1:cx * 16 - X1 + 16].any())
    for side in sides:
        folder = os.path.join(before, side)
        if not os.path.isdir(folder):
            continue
        same = changed = lost = 0
        isles = {n: 0 for n in manifest["keep"]}
        for name in sorted(os.listdir(folder)):
            if not name.endswith(".mca"):
                continue
            old = raw_chunks(os.path.join(folder, name))
            new = raw_chunks(os.path.join(after, side, name))
            for key, raw in old.items():
                if ours(*key):
                    continue
                if key not in new:
                    lost += 1
                elif new[key] != raw:
                    changed += 1
                else:
                    same += 1
                    for n, (bx1, bz1, bx2, bz2) in manifest["keep"].items():
                        if bx1 <= key[0] * 16 + 15 and bx2 >= key[0] * 16 and bz1 <= key[1] * 16 + 15 and bz2 >= key[1] * 16:
                            isles[n] += 1
        proof.add(changed == 0 and lost == 0, "%s: %d chunks that are not ours are the same bytes as before, %d "
                  "changed, %d lost%s" % (side, same, changed, lost, "" if side != "region" else
                                           " (in the isles' boxes: %s)" % ", ".join("%s %d" % kv for kv in isles.items())))


# ------------------------------------------------------------------------------------------------ pad arcs
ARC_LOWEST, ARC_STEP = 6.0, 3.0


def fits(B, x, y, z):
    for dy in (0.2, 1.5):
        for dx, dz in ((0, 0), (0.45, 0), (-0.45, 0), (0, 0.45), (0, -0.45)):
            if not passable(B.name(int(math.floor(x + dx)), int(math.floor(y + dy)), int(math.floor(z + dz)))):
                return False
    return True


def blocked(B, a, b, height):
    way = math.hypot(b[0] - a[0], b[2] - a[2])
    steps = max(8, int(math.ceil(way / 0.7)))
    hits = []
    for i in range(1, steps):
        u = i / float(steps)
        if u * way < 2.5 or (1.0 - u) * way < 2.0:
            continue
        p = (a[0] + (b[0] - a[0]) * u, a[1] + (b[1] - a[1]) * u + 4.0 * height * u * (1.0 - u), a[2] + (b[2] - a[2]) * u)
        if not fits(B, *p):
            hits.append(p)
    return hits


def measure(B, a, b):
    """IslandLaunchPads.measure(): (arc height, points that touch, the gentle height it started from)."""
    way = math.hypot(b[0] - a[0], b[2] - a[2])
    gentle = max(ARC_LOWEST, min(30.0, way * 0.16))
    best, least = gentle, None
    for i in range(65):
        h = gentle + (-ARC_STEP if i % 2 == 1 else ARC_STEP) * ((i + 1) // 2)
        if h < ARC_LOWEST:
            continue
        hits = blocked(B, a, b, h)
        if not hits:
            return h, [], gentle
        if least is None or len(hits) < len(least):
            least, best = hits, h
    return best, least, gentle


def arcs(B, cfg, live_hub, proof):
    """The eight pads as the Hub will fly them: ours from the draft, the isles' own boxes from the live config."""
    import yaml
    pads = yaml.safe_load(open(os.path.join(cfg, "hub-config.patch.yml"), encoding="utf-8"))["island-pads"]["pads"]
    live = {}
    if live_hub and os.path.isfile(live_hub):
        live = yaml.safe_load(open(live_hub, encoding="utf-8")).get("island-pads", {}).get("pads", {})
    rows = []
    for pid, pad in pads.items():
        box = pad if "min" in pad else live.get(pid)
        t = pad["target"]
        if not box or "min" not in box:                                 # no live file: the isle's pad is where
            other = pads.get("origin_to_" + pid[:-len("_to_origin")]) if pid.endswith("_to_origin") else None
            if other is None:
                continue
            ot = other["target"]
            a = (ot["x"], ot["y"] - 1.0, ot["z"])                       # the outbound target, one above the pad
        else:
            a = ((box["min"]["x"] + box["max"]["x"]) / 2.0 + 0.5, max(box["min"]["y"], box["max"]["y"]) + 1.0,
                 (box["min"]["z"] + box["max"]["z"]) / 2.0 + 0.5)
        b = (t["x"], t["y"], t["z"])
        h, hits, gentle = measure(B, a, b)
        way = math.hypot(b[0] - a[0], b[2] - a[2])
        # the landing itself: the rider is set down at the target and falls one block onto the floor
        land_ok = fits(B, *b) and not passable(B.name(int(math.floor(b[0])), int(math.floor(b[1])) - 2,
                                                      int(math.floor(b[2]))))
        rows.append((pid, h, way, gentle))
        proof.add(not hits and land_ok, "pad %s: arc %d over the line (gentle %d), %d blocks along the ground, %s%s"
                  % (pid, round(h), round(gentle), round(way),
                     "clear" if not hits else "touches at %d points, first %s (%s)" % (
                         len(hits), "%.0f %.0f %.0f" % hits[0],
                         B.name(int(math.floor(hits[0][0])), int(math.floor(hits[0][1] + 0.2)), int(math.floor(hits[0][2])))),
                     "" if land_ok else "; THE LANDING IS NOT FREE OR HAS NO FLOOR"))
    return rows


# ------------------------------------------------------------------------------------------------ the two rehearsals
def copy_world(src, dst):
    if os.path.isdir(dst):
        shutil.rmtree(dst)
    os.makedirs(dst)
    for n in ("region", "entities", "poi"):
        if os.path.isdir(os.path.join(src, n)):
            shutil.copytree(os.path.join(src, n), os.path.join(dst, n))
    for n in ("level.dat", "decor.json"):
        if os.path.isfile(os.path.join(src, n)):
            shutil.copy2(os.path.join(src, n), os.path.join(dst, n))


def graft_and_prove(out, stage, src, work, proof, after_apply=None):
    manifest = json.load(open(os.path.join(stage, "manifest.json")))
    world, backup = os.path.join(work, "world"), os.path.join(work, "backup")
    if os.path.isdir(backup):
        shutil.rmtree(backup)
    copy_world(src, world)
    was = hashes(world)
    code, text = run(stage, world, backup)
    print(text)
    proof.add(code == 0 and "dry run: nothing was changed" in text, "the dry run ends clean")
    proof.add(hashes(world) == was, "the dry run changed no file")
    code, text = run(stage, world, backup, "--apply")
    print("\n".join(l for l in text.splitlines() if l.startswith(("chunks:", "shared", "APPLIED", "decor"))))
    proof.add(code == 0 and "APPLIED" in text, "the graft applies")
    prove_untouched(manifest, src, world, proof)
    stitched, held = prove_blocks(out, manifest, src, world, proof)
    proof.add(stitched + held == manifest["stitch_blocks"], "the stitch accounts for all %d of its blocks"
              % manifest["stitch_blocks"])
    # the props
    old = json.load(open(os.path.join(src, "decor.json"))) if os.path.isfile(os.path.join(src, "decor.json")) else {}
    new = json.load(open(os.path.join(world, "decor.json")))
    staged = json.load(open(os.path.join(stage, "decor.json")))
    keep, _ = keep_columns(manifest)
    (X1, X2), (Z1, Z2) = manifest["cut"]["x"], manifest["cut"]["z"]

    def ours(p):
        x, z = (p["from"][0], p["from"][2]) if "from" in p else (p["x"], p["z"])
        x, z = int(math.floor(x)), int(math.floor(z))
        return X1 <= x <= X2 and Z1 <= z <= Z2 and not keep[z - Z1, x - X1]
    for what in ("props", "ropes", "seats"):
        stay = [p for p in old.get(what, []) if not ours(p)]
        want = stay + staged.get(what, [])
        proof.add(new.get(what, []) == want, "decor.json %s: %d of other places kept as they were, %d of the old "
                  "island gone, %d of ours in" % (what, len(stay), len(old.get(what, [])) - len(stay),
                                                   len(staged.get(what, []))))
    # the files the main island's alone (scenes.json, island.json): the stage's, byte for byte
    for name in ("scenes.json", "island.json"):
        if os.path.isfile(os.path.join(stage, name)):
            proof.add(os.path.isfile(os.path.join(world, name)) and sha(os.path.join(world, name))
                      == sha(os.path.join(stage, name)), "%s: the world's is the stage's" % name)
    if after_apply:
        after_apply(world, manifest)
    code, text = run(stage, world, backup, "--rollback")
    proof.add(code == 0 and hashes(world) == was, "after --rollback every file has the hash it had before")
    return manifest


def fake(out, work):
    """A made-up world round the real stage."""
    stage = os.path.join(out, "stage")
    manifest = json.load(open(os.path.join(stage, "manifest.json")))
    src = os.path.join(work, "made-up")
    if os.path.isdir(src):
        shutil.rmtree(src)
    os.makedirs(src)
    anvil.MIN_SECTION, anvil.MAX_SECTION = manifest["sections"]
    pal = ["minecraft:air", "minecraft:bedrock", "minecraft:glass", "minecraft:gold_block"]
    names = ["minecraft:plains"]
    (cx1, cx2), (cz1, cz2) = manifest["chunks"]["x"], manifest["chunks"]["z"]
    keep, stitch = keep_columns(manifest)
    X1, Z1 = manifest["cut"]["x"][0], manifest["cut"]["z"][0]
    writer = anvil.RegionWriter(os.path.join(src, "region"))
    s = manifest["stitch"]
    cases = {"missing": 0, "half": 0, "live": 0}
    air = {y: anvil.section_tag(y, None, pal, 0, names) for y in range(anvil.MIN_SECTION, anvil.MAX_SECTION + 1)}
    for cz in range(cz1 - 2, cz2 + 3):
        for cx in range(cx1 - 2, cx2 + 3):
            if (cx * 7 + cz * 13) % 11 == 0 and not (cx1 <= cx <= cx2 and cz1 <= cz <= cz2 and
                                                    keep[cz * 16 - Z1:cz * 16 - Z1 + 16, cx * 16 - X1:cx * 16 - X1 + 16].any()):
                cases["missing"] += 1                                   # the world has no chunk here
                continue
            secs = dict(air)
            # an "old island": bedrock at the floor, a glass slab at y 60..61, gold at y 300 in every column
            low = np.zeros((16, 16, 16), np.uint16)
            low[0] = 1
            secs[-16] = anvil.section_tag(-16, low, pal, 0, names)
            mid = np.zeros((16, 16, 16), np.uint16)
            mid[12:14] = 2
            if s and cx == s[0] >> 4 and (s[1] >> 4) <= cz <= (s[3] >> 4):   # the islet leaves the stitch free but for one cell
                for z in range(max(s[1], cz * 16), min(s[3], cz * 16 + 15) + 1):
                    mid[:, z - cz * 16, s[0] - cx * 16] = 0
                zc = (s[1] + s[3]) // 2
                if zc >> 4 == cz:
                    secs[2] = None
            secs[3] = anvil.section_tag(3, mid, pal, 0, names)
            top = np.zeros((16, 16, 16), np.uint16)
            top[12] = 3
            secs[18] = anvil.section_tag(18, top, pal, 0, names)
            if secs.get(2) is None:                                     # one cell of the stitch is taken (y 47)
                held = np.zeros((16, 16, 16), np.uint16)
                held[15, zc - cz * 16, s[0] - cx * 16] = 3
                held[14, zc - cz * 16, s[0] - cx * 16] = 3
                held[13, zc - cz * 16, s[0] - cx * 16] = 3
                secs[2] = anvil.section_tag(2, held, pal, 0, names)
            be = [nbt.Compound({"id": nbt.String("minecraft:bell"), "x": nbt.Int(cx * 16 + 3), "y": nbt.Int(60),
                                "z": nbt.Int(cz * 16 + 3), "keepPacked": nbt.Byte(0)}),
                  nbt.Compound({"id": nbt.String("minecraft:bell"), "x": nbt.Int(cx * 16 + 12), "y": nbt.Int(60),
                                "z": nbt.Int(cz * 16 + 12), "keepPacked": nbt.Byte(0)})]
            if (cx * 5 + cz * 3) % 17 == 0:                             # only half generated: no blocks yet
                root = nbt.read(anvil.chunk_bytes(cx, cz, [air[y] for y in sorted(air)], []))[1]
                root.v["Status"] = nbt.String("minecraft:structure_starts")
                data = nbt.dumps(root)
                cases["half"] += 1
            else:
                data = anvil.chunk_bytes(cx, cz, [secs[y] for y in sorted(secs)], be)
                cases["live"] += 1
            writer.put(cx, cz, data)
    writer.flush()
    # entities and points of interest: one on every 5th chunk's two corners
    for side in ("entities", "poi"):
        w2 = anvil.RegionWriter(os.path.join(src, side))
        for cz in range(cz1 - 2, cz2 + 3, 3):
            for cx in range(cx1 - 2, cx2 + 3, 3):
                spots = [(cx * 16 + 2.5, 70.0, cz * 16 + 2.5), (cx * 16 + 13.5, 70.0, cz * 16 + 13.5)]
                if side == "entities":
                    root = nbt.Compound({"DataVersion": nbt.Int(anvil.DATA_VERSION),
                                         "Position": nbt.IntArray([cx, cz]),
                                         "Entities": nbt.List(10, [nbt.Compound({
                                             "id": nbt.String("minecraft:armor_stand"),
                                             "Pos": nbt.List(6, [nbt.Double(v) for v in p])}) for p in spots])})
                else:
                    root = nbt.Compound({"DataVersion": nbt.Int(anvil.DATA_VERSION), "Sections": nbt.Compound({
                        "4": nbt.Compound({"Valid": nbt.Byte(1), "Records": nbt.List(10, [nbt.Compound({
                            "pos": nbt.IntArray([int(p[0]), int(p[1]), int(p[2])]),
                            "type": nbt.String("minecraft:meeting"), "free_tickets": nbt.Int(0)}) for p in spots])})})})
                w2.put(cx, cz, nbt.dumps(root))
        w2.flush()
    open(os.path.join(src, "level.dat"), "wb").write(b"made up")
    props = []
    for x in range(manifest["cut"]["x"][0] - 40, manifest["cut"]["x"][1] + 41, 37):
        for z in range(manifest["cut"]["z"][0] - 40, manifest["cut"]["z"][1] + 41, 41):
            props.append({"item": "minecraft:turtle_scute", "cmd": 1, "x": x + 0.5, "y": 70, "z": z + 0.5, "yaw": 0.0,
                          "scale": 1.0, "lift": 0.5})
    json.dump({"props": props, "seats": [dict(p, id="s") for p in props[::9]],
               "ropes": [{"item": "x", "cmd": 8461, "from": [p["x"], 70, p["z"]], "to": [p["x"] + 3, 70, p["z"]]}
                         for p in props[::13]]}, open(os.path.join(src, "decor.json"), "w"))
    print("made-up world: %d chunks, %d only half generated, %d places without a chunk"
          % (cases["live"], cases["half"], cases["missing"]))
    proof = Proof()

    def sides(world, manifest):
        """Entities and points of interest: gone on our columns, kept on the others."""
        keep, _ = keep_columns(manifest)
        (X1, X2), (Z1, Z2) = manifest["cut"]["x"], manifest["cut"]["z"]

        def ours(x, z):
            x, z = int(math.floor(x)), int(math.floor(z))
            return X1 <= x <= X2 and Z1 <= z <= Z2 and not keep[z - Z1, x - X1]
        for side in ("entities", "poi"):
            left_ours = lost_theirs = stay = 0
            want = 0
            for name in sorted(os.listdir(os.path.join(src, side))):
                old = raw_chunks(os.path.join(src, side, name))
                new = raw_chunks(os.path.join(world, side, name))
                for key, raw in old.items():
                    def spots(rw):
                        r = nbt.plain(root_of(rw))
                        if side == "entities":
                            return [tuple(e["Pos"]) for e in r.get("Entities", [])]
                        return [tuple(float(v) for v in rec["pos"]) for sec in r.get("Sections", {}).values()
                                for rec in sec.get("Records", [])]
                    a = spots(raw)
                    b = spots(new[key]) if key in new else []
                    want += sum(1 for p in a if not ours(p[0], p[2]))
                    stay += len(b)
                    left_ours += sum(1 for p in b if ours(p[0], p[2]))
                    lost_theirs += sum(1 for p in a if not ours(p[0], p[2]) and p not in b)
            proof.add(left_ours == 0 and lost_theirs == 0 and stay == want,
                      "%s: %d entries stay (all on columns that are not ours), %d of ours left behind, %d of "
                      "others lost" % (side, stay, left_ours, lost_theirs))
    graft_and_prove(out, stage, src, work, proof, after_apply=sides)
    refuses(stage, work, manifest, proof)
    print("\nrehearsal on the made-up world: %d proofs, %d bad" % (len(proof.lines), proof.bad))
    return proof.bad == 0


def refuses(stage, work, manifest, proof):
    """What graft.py must not touch: it has to say no and write nothing."""
    world, backup = os.path.join(work, "world"), os.path.join(work, "backup-refused")
    keep, stitch = keep_columns(manifest)
    (cx1, cx2), (cz1, cz2) = manifest["chunks"]["x"], manifest["chunks"]["z"]
    X1, Z1 = manifest["cut"]["x"][0], manifest["cut"]["z"][0]
    shared = None
    for cz in range(cz1, cz2 + 1):
        for cx in range(cx1, cx2 + 1):
            k = keep[cz * 16 - Z1:cz * 16 - Z1 + 16, cx * 16 - X1:cx * 16 - X1 + 16]
            if k.any() and not k.all() and (cx * 5 + cz * 3) % 17 != 0 and shared is None:
                path = os.path.join(world, "region", "r.%d.%d.mca" % (cx >> 5, cz >> 5))
                if (cx, cz) in raw_chunks(path):
                    shared = (cx, cz, path)
    cx, cz, path = shared
    original = open(path, "rb").read()

    def tamper(change, text, needle):
        w = anvil.RegionWriter(os.path.dirname(path))
        for key, raw in raw_chunks(path).items():
            data = zlib.decompress(raw[5:])
            if key == (cx, cz):
                root = nbt.read(data)[1]
                change(root)
                data = nbt.dumps(root)
            w.put(key[0], key[1], data)
        w.flush()
        was = hashes(world)
        code, out = run(stage, world, backup, "--apply")
        proof.add(code != 0 and needle in out and "nothing was changed" in out and hashes(world) == was
                  and not os.path.isdir(backup), text)
        open(path, "wb").write(original)

    def half(root):
        root.v["Status"] = nbt.String("minecraft:features")

    def older(root):
        root.v["DataVersion"] = nbt.Int(anvil.DATA_VERSION - 100)
    tamper(half, "a chunk shared with another isle that is half generated but holds blocks: refused, nothing written",
           "not fully generated")
    tamper(older, "a shared chunk of another data version: refused, nothing written", "data version")
    # a stage that lost a chunk
    lame = os.path.join(work, "lame-stage")
    if os.path.isdir(lame):
        shutil.rmtree(lame)
    shutil.copytree(stage, lame)
    first = sorted(manifest["regions"])[0]
    rp = os.path.join(lame, "region", first)
    chunks = raw_chunks(rp)
    w = anvil.RegionWriter(os.path.dirname(rp))
    for key, raw in list(chunks.items())[1:]:
        w.put(key[0], key[1], zlib.decompress(raw[5:]))
    w.flush()
    was = hashes(world)
    code, out = run(lame, world, backup, "--apply")
    proof.add(code != 0 and "nothing was changed" in out and hashes(world) == was and not os.path.isdir(backup),
              "a stage with a chunk missing: refused, nothing written")
    shutil.rmtree(lame)


def real(out, survey_world, work, live_hub=None):
    stage = os.path.join(out, "stage")
    proof = Proof()
    cfg = os.path.join(HERE, "out", "config")
    found = {}

    def with_world(world, manifest):
        B = Blocks(world)
        found["arcs"] = arcs(B, cfg, live_hub, proof)
        # keep the grafted regions for pictures (the caller's own business; never committed)
        keepdir = os.path.join(work, "grafted")
        if os.path.isdir(keepdir):
            shutil.rmtree(keepdir)
        os.makedirs(os.path.join(keepdir, "world"))
        shutil.copytree(os.path.join(world, "region"), os.path.join(keepdir, "world", "region"))
        shutil.copy2(os.path.join(world, "decor.json"), os.path.join(keepdir, "world", "decor.json"))
    graft_and_prove(out, stage, survey_world, work, proof, after_apply=with_world)
    with open(os.path.join(work, "rehearsal.txt"), "w", encoding="utf-8") as fh:
        fh.write("\n".join(proof.lines) + "\n")
    print("\nrehearsal on the surveyed copy: %d proofs, %d bad" % (len(proof.lines), proof.bad))
    return proof.bad == 0


if __name__ == "__main__":
    a = sys.argv[1:]
    if len(a) >= 3 and a[0] == "fake":
        sys.exit(0 if fake(a[1], a[2]) else 1)
    if len(a) >= 4 and a[0] == "real":
        sys.exit(0 if real(a[1], a[2], a[3], a[4] if len(a) > 4 else None) else 1)
    raise SystemExit(__doc__)
