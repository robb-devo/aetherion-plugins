"""Rehearse swap.py on a made-up world: dry run, apply, read the isle back out of the merged files, roll back.

  python swap_selftest.py <out dir>      needs <out dir>/stage (export.py); works in <out dir>/selftest

The made-up world has the old isle's chunks (junk bytes), neighbours that are not the isle's in the same region
files, a region file that does not exist yet, entities and points of interest inside and outside the isle and a
decor.json with props inside and outside. Exit 1 if anything is not as it should be.
"""
import hashlib
import json
import os
import shutil
import subprocess
import sys
import zlib

import pillar as P
import swap

sys.path.insert(0, P.TOOLKIT)
import nbt  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))


def junk(tag, cx, cz):
    body = zlib.compress(("%s %d %d " % (tag, cx, cz)).encode() * 40)
    return (len(body) + 1).to_bytes(4, "big") + b"\x02" + body


def digest(folder):
    out = {}
    for root, _, files in os.walk(folder):
        for f in files:
            p = os.path.join(root, f)
            out[os.path.relpath(p, folder)] = hashlib.sha256(open(p, "rb").read()).hexdigest()
    return out


def block_at(region_folder, x, y, z):
    """The block state name at a spot, read out of a region file the way the game stores it."""
    cx, cz = x >> 4, z >> 4
    chunks = swap.read_region(os.path.join(region_folder, "r.%d.%d.mca" % (cx >> 5, cz >> 5)))
    raw, _ = chunks[(cx & 31, cz & 31)]
    root = nbt.plain(nbt.read(raw[5:])[1])
    assert root["xPos"] == cx and root["zPos"] == cz
    for sec in root["sections"]:
        if sec["Y"] != y >> 4:
            continue
        pal = sec["block_states"]["palette"]
        if len(pal) == 1:
            return pal[0]["Name"]
        bits = max(4, (len(pal) - 1).bit_length())
        per = 64 // bits
        i = ((y & 15) * 16 + (z & 15)) * 16 + (x & 15)
        word = int(sec["block_states"]["data"][i // per]) & 0xFFFFFFFFFFFFFFFF
        return pal[(word >> ((i % per) * bits)) & ((1 << bits) - 1)]["Name"]
    return None


def main():
    out = sys.argv[1]
    stage = os.path.join(out, "stage")
    manifest = json.load(open(os.path.join(stage, "manifest.json")))
    (cx1, cx2), (cz1, cz2) = manifest["chunks"]["x"], manifest["chunks"]["z"]
    work = os.path.join(out, "selftest")
    if os.path.isdir(work):
        shutil.rmtree(work)
    world, backup = os.path.join(work, "world"), os.path.join(work, "backup")
    for side in ("region", "entities", "poi"):
        os.makedirs(os.path.join(world, side))
    open(os.path.join(world, "level.dat"), "wb").write(b"x")
    # old isle chunks plus a neighbour outside the isle in three of the four region files; the fourth is missing
    names = manifest["regions"]
    outside = {}
    for name in names[:-1]:
        rx, rz = swap.region_of(name)
        inside = [(cx, cz) for cx in range(cx1, cx2 + 1) for cz in range(cz1, cz2 + 1)
                  if (cx >> 5, cz >> 5) == (rx, rz)][:30]
        far = [(cx, cz) for cx in range(rx * 32, rx * 32 + 32) for cz in range(rz * 32, rz * 32 + 32)
               if not (cx1 <= cx <= cx2 and cz1 <= cz <= cz2)][:25]
        for side in ("region", "entities", "poi"):
            chunks = {(cx & 31, cz & 31): (junk(side + " old", cx, cz), 7) for cx, cz in inside}
            chunks.update({(cx & 31, cz & 31): (junk(side + " far", cx, cz), 9) for cx, cz in far})
            swap.write_region(os.path.join(world, side, name), chunks)
            outside[(side, name)] = {(cx & 31, cz & 31): junk(side + " far", cx, cz) for cx, cz in far}
    (bx1, bx2), (bz1, bz2) = manifest["blocks"]["x"], manifest["blocks"]["z"]
    old_props = [{"x": bx1 + 5.5, "y": 70.0, "z": bz1 + 5.5, "cmd": 1}, {"x": bx2 + 400.5, "y": 70.0, "z": 0.5, "cmd": 2}]
    old_seats = [{"x": bx1 + 6.5, "y": 70.5, "z": bz1 + 6.5, "yaw": 0.0, "out": [bx1 + 6.5, 70, bz1 + 7.5]},
                 {"x": bx2 + 401.5, "y": 70.5, "z": 0.5, "yaw": 0.0, "out": [bx2 + 401.5, 70, 1.5]}]
    json.dump({"props": old_props, "seats": old_seats}, open(os.path.join(world, "decor.json"), "w"))
    odd = os.path.join(world, "region", names[0])
    os.chmod(odd, 0o666)                                 # as on the host: the swap must leave a file's mode alone
    before = digest(world)

    def run(*extra):
        cmd = [sys.executable, os.path.join(HERE, "swap.py"), "--world", world, "--backup", backup] + list(extra)
        r = subprocess.run(cmd, capture_output=True, text=True)
        if r.returncode:
            sys.exit("swap.py failed: " + r.stdout + r.stderr)
        return r.stdout

    bad = []
    pack = os.path.join(HERE, "datapack", "lullvane-deep-world")
    run("--stage", stage, "--datapack", pack)
    if digest(world) != before or os.path.isdir(backup):
        bad.append("the dry run changed something")
    print(run("--stage", stage, "--datapack", pack, "--apply"))
    total = 0
    for name in names:
        live = swap.read_region(os.path.join(world, "region", name))
        staged = swap.read_region(os.path.join(stage, "region", name))
        total += len(staged)
        for k, (raw, _) in staged.items():
            if live.get(k, (None,))[0] != raw:
                bad.append("region/%s chunk %s is not the staged one" % (name, k))
                break
        for side in ("region", "entities", "poi"):
            keepers = outside.get((side, name), {})
            now = swap.read_region(os.path.join(world, side, name)) if os.path.isfile(os.path.join(world, side, name)) else {}
            if any(now.get(k, (None,))[0] != raw for k, raw in keepers.items()):
                bad.append("%s/%s: a chunk outside the isle changed" % (side, name))
            if side != "region" and len(now) != len(keepers):
                bad.append("%s/%s: %d entries left, %d expected" % (side, name, len(now), len(keepers)))
    if os.stat(odd).st_mode & 0o777 != 0o666:
        bad.append("the swap changed a region file's mode to %o" % (os.stat(odd).st_mode & 0o777))
    if total != (cx2 - cx1 + 1) * (cz2 - cz1 + 1):
        bad.append("the stage holds %d chunks" % total)
    props = json.load(open(os.path.join(world, "decor.json")))["props"]
    if len(props) != manifest["props"] + 1 or old_props[1] not in props or old_props[0] in props:
        bad.append("decor.json: %d props" % len(props))
    seats = json.load(open(os.path.join(world, "decor.json"))).get("seats", [])
    staged_seats = json.load(open(os.path.join(stage, "decor.json"))).get("seats", [])
    if len(seats) != len(staged_seats) + 1 or old_seats[1] not in seats or old_seats[0] in seats:
        bad.append("decor.json: %d seats (the stage has %d)" % (len(seats), len(staged_seats)))
    if not os.path.isfile(os.path.join(world, "datapacks", "lullvane-deep-world", "pack.mcmeta")):
        bad.append("the data pack is not in the world")
    # the isle, read back out of the merged files, against the generator's own dump
    marks = json.load(open(os.path.join(out, "isle.json")))["marks"]
    probes = [("the Origin pad", 52, 89, 481, "minecraft:slime_block")]
    floor = marks["kalle_shaft"]
    probes.append(("Kalle's pad", floor["x"], floor["y"] - 1, floor["z"], None))
    probes.append(("air over Kalle's pad", floor["x"], floor["y"], floor["z"], "minecraft:air"))
    for what, x, y, z, want in probes:
        got = block_at(os.path.join(world, "region"), x, y, z)
        print("%-22s %d %d %d = %s" % (what, x, y, z, got))
        if (want and got != want) or got in (None, "minecraft:air") and want != "minecraft:air":
            bad.append("%s reads %s" % (what, got))
    run("--rollback")
    after = digest(world)
    if os.stat(odd).st_mode & 0o777 != 0o666:
        bad.append("the rollback changed a region file's mode")
    if after != before:
        diff = sorted(set(before.items()) ^ set(after.items()))
        bad.append("the rollback left a difference: %s" % sorted({k for k, _ in diff})[:6])
    if bad:
        print("SWAP SELFTEST FAILED")
        for b in bad:
            print("  " + b)
        sys.exit(1)
    print("swap selftest: ok (%d chunks in, neighbours untouched, rollback byte for byte)" % total)


if __name__ == "__main__":
    main()
