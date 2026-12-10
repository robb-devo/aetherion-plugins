"""Prove swap.py against the survey, in a scratch folder (nothing here touches a server).

  python swaptest.py <survey world folder> <forge out dir> <scratch dir> [story-sites.json]

1. the patch laid into a copy of the survey must give exactly the forge's volume;
2. a copy in which the server changed cells the forge left alone (the story lamps turned to light, as the story
   plugin does) must keep those cells and still take the whole patch;
3. a second run changes nothing; --rollback gives back the survey's files byte for byte.

A later round's patch holds only what differs from the world the round before brought live. It is proved against
such a world (a copy of the live region files, or the scratch world "b" the proof above leaves behind):

  python swaptest.py --live <live world folder> <forge out dir> <scratch dir>

The patch is read here by a decoder of its own: every cell it names must carry the forge's state, the swap must
change exactly those cells and no other, a second run changes nothing, and --rollback gives the files back.
"""
import hashlib
import json
import os
import shutil
import subprocess
import sys

import numpy as np

import core

HERE = os.path.dirname(os.path.abspath(__file__))


CODES = {}


def code(state):
    """One number per block state, whatever way its string is written."""
    import nbt
    name, props = nbt.parse_state(state)
    key = name + ("[" + ",".join("%s=%s" % (k, props[k]) for k in sorted(props)) + "]" if props else "")
    return CODES.setdefault(key, len(CODES))


def coded(palette, blocks):
    return np.array([code(s) for s in palette], np.int32)[blocks]


def swap(*args):
    r = subprocess.run([sys.executable, os.path.join(HERE, "swap.py")] + list(args), capture_output=True, text=True)
    print("  " + "\n  ".join((r.stdout + r.stderr).strip().splitlines()[-6:]))
    if r.returncode:
        raise SystemExit("swap.py failed")
    return r.stdout


def sums(folder):
    out = {}
    for root, _d, files in os.walk(folder):
        for f in files:
            p = os.path.join(root, f)
            out[os.path.relpath(p, folder)] = hashlib.sha256(open(p, "rb").read()).hexdigest()
    return out


def fresh(src, dst):
    shutil.rmtree(dst, ignore_errors=True)
    shutil.copytree(src, dst)
    os.makedirs(os.path.join(dst, "poi"), exist_ok=True)
    for name in os.listdir(os.path.join(dst, "region")):                # something for the poi step to work on
        shutil.copy(os.path.join(dst, "region", name), os.path.join(dst, "poi", name))


def patch_cells(stage):
    """The patch read without swap.py: (x, y, z, state) of every cell it names."""
    import struct
    import zlib
    palette = json.load(open(os.path.join(stage, "manifest.json")))["palette"]
    raw = zlib.decompress(open(os.path.join(stage, "patch.bin"), "rb").read())
    assert raw[:8] == b"EXPATCH1"
    (chunks,) = struct.unpack_from("<I", raw, 8)
    at = 12
    out = []
    for _c in range(chunks):
        cx, cz, n_sec, n_be = struct.unpack_from("<iiBH", raw, at)
        at += 11
        for _s in range(n_sec):
            sy, n = struct.unpack_from("<bH", raw, at)
            at += 3
            if n < 4096:
                mask = np.unpackbits(np.frombuffer(raw, np.uint8, 512, at), bitorder="little").astype(bool)
                at += 512
            else:
                mask = np.ones(4096, bool)
            ids = np.frombuffer(raw, "<u2", n, at)
            at += 2 * n
            for i, k in zip(np.nonzero(mask)[0].tolist(), ids.tolist()):
                out.append((cx * 16 + (i & 15), sy * 16 + (i >> 8), cz * 16 + (i >> 4 & 15), palette[k]))
        for _b in range(n_be):
            (size,) = struct.unpack_from("<I", raw, at)
            at += 4 + size
    assert at == len(raw)
    return out


def live_round(live, out, scratch):
    stage = os.path.join(out, "stage")
    meta = json.load(open(os.path.join(out, "dump", "meta.json")))
    want = np.fromfile(os.path.join(out, "dump", "blocks.u16"), np.uint16).reshape(core.SY, core.SZ, core.SX)
    want = coded(meta["palette"], want)
    cells = patch_cells(stage)
    print("1. the patch: %d cells, each with the forge's state" % len(cells))
    w0 = core.Exile.read(live)
    expect = coded(w0.palette, w0.blocks)
    for x, y, z, state in cells:
        c = code(state)
        assert c == want[y - core.Y0, z - core.Z0, x - core.X0], "the patch and the forge disagree at %d %d %d" % (x, y, z)
        expect[y - core.Y0, z - core.Z0, x - core.X0] = c
    own = expect != want
    names = {v: k for k, v in CODES.items()}
    kinds = {}
    for c in expect[own].tolist():
        kinds[names[c].split("[")[0]] = kinds.get(names[c].split("[")[0], 0) + 1
    print("   cells the server holds differently from the forge and keeps: %d %s" % (int(own.sum()), kinds))
    print("2. the swap on a copy of the live world")
    a = os.path.join(scratch, "live")
    fresh(live, a)
    before = sums(a)
    swap("--world", a, "--stage", stage, "--backup", os.path.join(scratch, "live-backup"))
    assert sums(a) == before, "the dry run wrote something"
    swap("--world", a, "--stage", stage, "--backup", os.path.join(scratch, "live-backup"), "--apply", "--even-if-running")
    w = core.Exile.read(a)
    got = coded(w.palette, w.blocks)
    bad = int((got != expect).sum())
    print("   cells that differ from live + patch: %d" % bad)
    assert bad == 0
    lost = [k for k in w0.old_bents if k not in w.old_bents]
    new = [k for k in w.old_bents if k not in w0.old_bents]
    print("   block entities: %d before, %d after (%d gone with their blocks, %d new)" % (
        len(w0.old_bents), len(w.old_bents), len(lost), len(new)))
    for x, y, z in lost:
        assert w0.names()[w0.blocks[y - core.Y0, z - core.Z0, x - core.X0]] != \
            w.names()[w.blocks[y - core.Y0, z - core.Z0, x - core.X0]], "a block entity was lost though its block stayed"
    print("3a. a second run")
    text = swap("--world", a, "--stage", stage, "--backup", os.path.join(scratch, "live-backup"), "--apply", "--even-if-running")
    assert "%d cells were already as the patch wants them" % len(cells) in text
    print("3b. rollback")
    swap("--world", a, "--backup", os.path.join(scratch, "live-backup"), "--rollback", "--even-if-running")
    after = sums(a)
    assert after == before, "rollback did not give back the files: %s" % [k for k in before if after.get(k) != before[k]]
    print("   every file as before")
    print("ALL GOOD")


def main():
    if sys.argv[1] == "--live":
        return live_round(*sys.argv[2:5])
    survey, out, scratch = sys.argv[1:4]
    stage = os.path.join(out, "stage")
    meta = json.load(open(os.path.join(out, "dump", "meta.json")))
    want = np.fromfile(os.path.join(out, "dump", "blocks.u16"), np.uint16).reshape(core.SY, core.SZ, core.SX)
    want = coded(meta["palette"], want)

    print("1. the patch on a copy of the survey")
    a = os.path.join(scratch, "a")
    fresh(survey, a)
    before = sums(a)
    swap("--world", a, "--stage", stage, "--backup", os.path.join(scratch, "a-backup"))
    assert sums(a) == before, "the dry run wrote something"
    swap("--world", a, "--stage", stage, "--backup", os.path.join(scratch, "a-backup"), "--apply", "--even-if-running")
    w = core.Exile.read(a)
    got = coded(w.palette, w.blocks)
    bad = int((got != want).sum())
    print("   cells that differ from the forge's volume: %d" % bad)
    assert bad == 0
    kept = {k for k in w.old_bents}
    s0 = core.Exile.read(survey)
    ch = s0.blocks != w.blocks
    lost = [k for k in s0.old_bents if k not in kept]
    print("   block entities: %d in the survey, %d after; lost: %d" % (len(s0.old_bents), len(kept), len(lost)))
    for k in lost:
        x, y, z = k
        assert s0.names()[s0.blocks[y - core.Y0, z - core.Z0, x - core.X0]] != \
            w.names()[w.blocks[y - core.Y0, z - core.Z0, x - core.X0]], "a block entity was lost though its block stayed"
    print("3a. a second run")
    text = swap("--world", a, "--stage", stage, "--backup", os.path.join(scratch, "a-backup"), "--apply", "--even-if-running")
    assert "%d cells were already as the patch wants them" % int(json.load(open(os.path.join(stage, "manifest.json")))["cells_changed"]) in text
    print("3b. rollback")
    swap("--world", a, "--backup", os.path.join(scratch, "a-backup"), "--rollback", "--even-if-running")
    after = sums(a)
    assert after == before, "rollback did not give back the files: %s" % [k for k in before if after.get(k) != before[k]]
    print("   every file as before")

    if len(sys.argv) > 4:
        print("2. the server changed cells since the survey")
        sites = json.load(open(sys.argv[4]))["exile"]
        live = core.Exile.read(survey)
        cells = [(l[0], l[1], l[2]) for l in sites["lamps"]]
        for x, y, z in cells:
            live.set(x, y, z, "light[level=15,waterlogged=false]")
        pa = os.path.join(scratch, "b-live-patch")
        live.export(pa)
        b = os.path.join(scratch, "b")
        fresh(survey, b)
        swap("--world", b, "--stage", pa, "--backup", os.path.join(scratch, "b-backup0"), "--apply", "--even-if-running")
        swap("--world", b, "--stage", stage, "--backup", os.path.join(scratch, "b-backup"), "--apply", "--even-if-running")
        w = core.Exile.read(b)
        got = coded(w.palette, w.blocks)
        expect = want.copy()
        for x, y, z in cells:
            expect[y - core.Y0, z - core.Z0, x - core.X0] = code("minecraft:light[level=15,waterlogged=false]")
        bad = int((got != expect).sum())
        lamps = sum(1 for x, y, z in cells if got[y - core.Y0, z - core.Z0, x - core.X0] == code("light[level=15,waterlogged=false]"))
        print("   cells that differ from forge + the server's lamps: %d; lamps still light: %d of %d" % (bad, lamps, len(cells)))
        assert bad == 0 and lamps == len(cells)
    print("ALL GOOD")


if __name__ == "__main__":
    main()
