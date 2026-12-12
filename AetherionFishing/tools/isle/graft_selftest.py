"""Rehearse graft.py on a made-up world: export, refusals, dry run, apply, read every block back, roll back.

The Farming Isle's selftest (2026-12-12) for the Fishing Isle: every height is the Farming one shifted by
D = isle.MIN_Y - 66 (the Fishing Isle's lowest block is y 46, the Farming Isle's y 66).

  python graft_selftest.py <out dir>      builds the isle, writes <out dir>/stage, works in <out dir>/selftest

The made-up world has, in every chunk of the isle: a mainland of stone up to y 60..65, an "old isle" of glowstone
at y 70..72, 100 and 250, a chest below the cut and one above; around them chunks that are not the isle's in the
same region files; entities, points of interest and a decor.json with props and seats below the cut, above it
and outside. After the graft every block of every chunk is read back and compared: the mainland below the cut,
the new isle (the generator's own array) from the cut up, air above it. Exit 1 if anything is not as it should be.
Never a server: everything here is made up.
"""
import hashlib
import json
import os
import shutil
import subprocess
import sys
import zlib

import numpy as np

import isle as I
import export as E
import graft as G

import anvil  # noqa: E402
import nbt  # noqa: E402
import swap  # noqa: E402

LIVE = ["minecraft:air", "minecraft:stone", "minecraft:glowstone"]
D = I.MIN_Y - 66                                # the Farming selftest's heights, moved to this isle's cut
OLD_ISLE = (70 + D, 71 + D, 72 + D, 100 + D, 250 + D)


def canon(s):
    name, props = nbt.parse_state(s)
    return name + ("[" + ",".join("%s=%s" % kv for kv in sorted(props.items())) + "]" if props else "")


def canon_tag(state):
    name = state[b"Name"][1].decode()
    props = state.get(b"Properties")
    if not props:
        return name
    return name + "[" + ",".join("%s=%s" % (k.decode(), v[1].decode()) for k, v in sorted(props[1].items())) + "]"


def junk(tag, cx, cz):
    return ("%s %d %d " % (tag, cx, cz)).encode() * 40


def digest(folder):
    out = {}
    for root, _, files in os.walk(folder):
        for f in files:
            p = os.path.join(root, f)
            out[os.path.relpath(p, folder)] = hashlib.sha256(open(p, "rb").read()).hexdigest()
    return out


def live_column():
    """(288, 16, 16) ids into LIVE for y -256..319 minus what is air anyway: here y 0..319 is enough to matter;
    the same in every chunk."""
    col = np.zeros((576, 16, 16), dtype=np.uint16)                  # y -256 .. 319
    zz, xx = np.mgrid[0:16, 0:16]
    top = 60 + D + (xx * 7 + zz * 13) % 6                           # the mainland's surface, y 60..65 (+ D)
    for y in range(0 + D, 66 + D):
        col[y + 256][top >= y] = 1
    for y in OLD_ISLE:
        col[y + 256] = 2
    return col


def be(x, y, z):
    return nbt.Compound({"id": nbt.String("minecraft:chest"), "x": nbt.Int(x), "y": nbt.Int(y), "z": nbt.Int(z),
                         "keepPacked": nbt.Byte(0)})


def entity_chunk(cx, cz, ys):
    return nbt.dumps(nbt.Compound({
        "DataVersion": nbt.Int(anvil.DATA_VERSION), "Position": nbt.IntArray([cx, cz]),
        "Entities": nbt.List(10, [nbt.Compound({
            "id": nbt.String("minecraft:item_display"),
            "Pos": nbt.List(6, [nbt.Double(cx * 16 + 8.5), nbt.Double(y), nbt.Double(cz * 16 + 8.5)])}) for y in ys])}))


def poi_chunk(cx, cz, ys):
    def rec(y):
        return nbt.Compound({"pos": nbt.IntArray([cx * 16 + 4, y, cz * 16 + 4]),
                             "type": nbt.String("minecraft:meeting"), "free_tickets": nbt.Int(0)})
    secs = {}
    for y in ys:
        secs.setdefault(str(y >> 4), []).append(rec(y))
    return nbt.dumps(nbt.Compound({
        "DataVersion": nbt.Int(anvil.DATA_VERSION),
        "Sections": nbt.Compound({k: nbt.Compound({"Valid": nbt.Byte(1), "Records": nbt.List(10, v)})
                                  for k, v in secs.items()})}))


def decode(sec, ids):
    """(16, 16, 16) array of ids (canonical state name -> id through `ids`) of one section read with graft's codec."""
    bs = sec[b"block_states"][1]
    pal = np.array([ids.setdefault(canon_tag(p), len(ids)) for p in bs[b"palette"][1][1]], dtype=np.int64)
    if b"data" not in bs:
        return np.full((16, 16, 16), pal[0], dtype=np.int64)
    bits = max(4, (len(pal) - 1).bit_length())
    per = 64 // bits
    longs = np.frombuffer(bs[b"data"][1], dtype=">u8").astype(np.uint64)
    idx = (longs[:, None] >> (np.arange(per, dtype=np.uint64) * np.uint64(bits))[None, :]) & np.uint64((1 << bits) - 1)
    return pal[idx.reshape(-1)[:4096].astype(np.int64)].reshape(16, 16, 16)


def run(script, *args):
    r = subprocess.run([sys.executable, script] + list(args), capture_output=True, text=True)
    return r.returncode, r.stdout + r.stderr


def main():
    out = sys.argv[1]
    w, g = I.build(export=True)
    manifest = E.export(w, g, out)
    stage = os.path.join(out, "stage")
    tool = os.path.join(stage, "graft.py")              # the copies in the stage are what the server host gets
    cut = manifest["cut"]
    (cx1, cx2), (cz1, cz2) = manifest["chunks"]["x"], manifest["chunks"]["z"]
    mine = [(cx, cz) for cz in range(cz1, cz2 + 1) for cx in range(cx1, cx2 + 1)]
    work = os.path.join(out, "selftest")
    if os.path.isdir(work):
        shutil.rmtree(work)
    world, backup = os.path.join(work, "world"), os.path.join(work, "backup")
    os.makedirs(world)
    open(os.path.join(world, "level.dat"), "wb").write(b"x")
    fails = []

    def expect(ok, what):
        print(("ok    " if ok else "FAIL  ") + what)
        if not ok:
            fails.append(what)

    # --- the made-up live world
    anvil.MIN_SECTION, anvil.MAX_SECTION = -16, 19
    col = live_column()
    sections = [anvil.section_tag(sy, col[(sy + 16) * 16:(sy + 16) * 16 + 16] if col[(sy + 16) * 16:(sy + 16) * 16 + 16].any()
                                  else None, LIVE, 0, ["minecraft:meadow"]) for sy in range(-16, 20)]
    outside = [(cx1 - 1, cz1), (cx2 + 1, cz1 + 4), (cx1 + 9, cz1 - 1), (cx1 + 9, cz2 + 1)]
    first = mine[0]
    regions = anvil.RegionWriter(os.path.join(world, "region"))
    for (cx, cz) in mine:
        if (cx, cz) == first:
            continue                                     # one chunk is missing at first: the graft must refuse
        regions.put(cx, cz, anvil.chunk_bytes(cx, cz, sections, [be(cx * 16 + 3, 62 + D, cz * 16 + 3),
                                                                  be(cx * 16 + 3, 100 + D, cz * 16 + 3)]))
    for (cx, cz) in outside:
        regions.put(cx, cz, junk("terrain", cx, cz))
    regions.flush()
    some = mine[5::37]
    ents = anvil.RegionWriter(os.path.join(world, "entities"))
    pois = anvil.RegionWriter(os.path.join(world, "poi"))
    for (cx, cz) in some:
        ents.put(cx, cz, entity_chunk(cx, cz, [62.0 + D, 65.9 + D, 66.0 + D, 100.0 + D]))
        pois.put(cx, cz, poi_chunk(cx, cz, [62 + D, 100 + D]))
    ents.put(*mine[3], entity_chunk(mine[3][0], mine[3][1], [40.0 + D]))      # nothing to drop: must stay as stored
    for (cx, cz) in outside[:2]:
        ents.put(cx, cz, entity_chunk(cx, cz, [100.0 + D]))
        pois.put(cx, cz, poi_chunk(cx, cz, [100 + D]))
    ents.flush()
    pois.flush()
    bx, bz = manifest["blocks"]["x"], manifest["blocks"]["z"]
    mid = {"x": (bx[0] + bx[1]) / 2.0, "z": (bz[0] + bz[1]) / 2.0}
    old_doc = {"props": [dict(mid, y=62.0 + D, item="minecraft:turtle_scute", cmd=1, yaw=0, scale=1, lift=0, tag="below"),
                         dict(mid, y=100.0 + D, item="minecraft:turtle_scute", cmd=2, yaw=0, scale=1, lift=0, tag="old isle"),
                         {"x": bx[1] + 40.5, "y": 100.0 + D, "z": mid["z"], "item": "minecraft:turtle_scute", "cmd": 3,
                          "yaw": 0, "scale": 1, "lift": 0, "tag": "outside"}],
               "seats": [dict(mid, y=100.0 + D, yaw=0, tag="old isle"), {"x": bx[1] + 40.5, "y": 70.0 + D, "z": mid["z"],
                                                                          "yaw": 0, "tag": "outside"}],
               "ropes": [{"from": [0, 70 + D, 0], "to": [4, 70 + D, 0]}]}
    json.dump(old_doc, open(os.path.join(world, "decor.json"), "w"))
    base = ["--world", world, "--stage", stage, "--backup", backup]

    # --- refusals
    before = digest(world)
    code, text = run(tool, *base, "--apply")
    expect(code != 0 and "not in the live world" in text and digest(world) == before and not os.path.isdir(backup),
           "a chunk missing in the live world: refused, nothing changed, no backup made")
    name = "r.%d.%d.mca" % (first[0] >> 5, first[1] >> 5)
    path = os.path.join(world, "region", name)
    chunks = swap.read_region(path)
    half = nbt.dumps(nbt.Compound({"DataVersion": nbt.Int(anvil.DATA_VERSION), "Status": nbt.String("minecraft:noise"),
                                   "sections": nbt.List(10, [])}))
    body = zlib.compress(half)
    chunks[(first[0] & 31, first[1] & 31)] = ((len(body) + 1).to_bytes(4, "big") + b"\x02" + body, 7)
    swap.write_region(path, chunks)
    before = digest(world)
    code, text = run(tool, *base, "--apply")
    expect(code != 0 and "not fully generated" in text and digest(world) == before,
           "a chunk that is not fully generated: refused, nothing changed")
    body = zlib.compress(anvil.chunk_bytes(first[0], first[1], sections, [be(first[0] * 16 + 3, 62 + D, first[1] * 16 + 3),
                                                                           be(first[0] * 16 + 3, 100 + D, first[1] * 16 + 3)]))
    chunks[(first[0] & 31, first[1] & 31)] = ((len(body) + 1).to_bytes(4, "big") + b"\x02" + body, 7)
    swap.write_region(path, chunks)
    before = digest(world)
    code, text = run(tool, *base, "--apply", "--cut", str(manifest["blocks"]["y"][0] + 1))
    expect(code != 0 and digest(world) == before, "a cut above the isle's lowest block: refused")
    raw_before = {side: {n: swap.read_region(os.path.join(world, side, n)) for n in os.listdir(os.path.join(world, side))}
                  for side in ("region", "entities", "poi")}

    # --- dry run
    code, text = run(tool, *base)
    print(text.strip())
    expect(code == 0 and digest(world) == before and not os.path.isdir(backup), "dry run: nothing changed")
    expect("highest live block below the cut: %d" % (65 + D) in text and "first live block from the cut up: %d" % (70 + D) in text,
           "dry run names the gap: mainland up to y %d, old isle from y %d" % (65 + D, 70 + D))

    # --- apply
    code, text = run(tool, *base, "--apply")
    print(text.strip().splitlines()[-1])
    expect(code == 0, "apply runs")
    ids = {}
    names = [canon(s) for s in w.palette]
    remap = np.array([ids.setdefault(n, len(ids)) for n in names], dtype=np.int64)
    air = ids.setdefault("minecraft:air", len(ids))
    live_ids = np.array([ids.setdefault(n, len(ids)) for n in LIVE], dtype=np.int64)
    want_live = live_ids[col]                                            # (576, 16, 16), y -256..319
    wrong, bad_be, bad_root, staged_bes = 0, 0, 0, 0
    after = {n: swap.read_region(os.path.join(world, "region", n)) for n in os.listdir(os.path.join(world, "region"))}
    for (cx, cz) in mine:
        root = G.load(after["r.%d.%d.mca" % (cx >> 5, cz >> 5)][(cx & 31, cz & 31)][0])
        got = np.full((576, 16, 16), -1, dtype=np.int64)
        for sec in root[b"sections"][1][1]:
            y = (G.section_y(sec) + 16) * 16
            got[y:y + 16] = decode(sec, ids)
        want = want_live.copy()
        want[cut + 256:] = air
        lx, lz = cx * 16 - w.x0, cz * 16 - w.z0
        a = cut - w.y0
        want[cut + 256:w.y0 + w.sy + 256] = remap[w.blocks[a:, lz:lz + 16, lx:lx + 16]]
        wrong += int((got != want).sum())
        bes = [(G.i32(t[b"x"][1]), G.i32(t[b"y"][1]), G.i32(t[b"z"][1]), t[b"id"][1]) for t in root[b"block_entities"][1][1]]
        low = [t for t in bes if t[1] < cut]
        if low != [(cx * 16 + 3, 62 + D, cz * 16 + 3, b"minecraft:chest")] or any(t[1] == 100 + D and t[3] == b"minecraft:chest" for t in bes):
            bad_be += 1
        staged_bes += len(bes) - len(low)
        if root[b"isLightOn"][1] != b"\x00" or root[b"Heightmaps"][1] or root[b"Status"][1] != b"minecraft:full" \
                or G.i32(root[b"xPos"][1]) != cx or G.i32(root[b"zPos"][1]) != cz:
            bad_root += 1
    expect(wrong == 0, "every block of all %d chunks: mainland below y %d, the new isle from there up, air above (%d wrong)" % (
        len(mine), cut, wrong))
    expect(bad_be == 0 and staged_bes == manifest["block_entities"],
           "block entities: the chest below the cut stays, the one above is gone, the isle's %d are in" % manifest["block_entities"])
    expect(bad_root == 0, "chunks keep place and status; light and height maps are left to the server")
    same = all(after["r.%d.%d.mca" % (cx >> 5, cz >> 5)][(cx & 31, cz & 31)][0]
               == raw_before["region"]["r.%d.%d.mca" % (cx >> 5, cz >> 5)][(cx & 31, cz & 31)][0] for (cx, cz) in outside)
    expect(same, "chunks outside the isle: byte for byte as before")
    ok = True
    for side, fn in (("entities", lambda r: [__import__("struct").unpack(">d", e[b"Pos"][1][1][1])[0] for e in r[b"Entities"][1][1]]),
                     ("poi", lambda r: sorted(__import__("struct").unpack(">3i", x[b"pos"][1])[1]
                                              for s in r[b"Sections"][1].values() for x in s[1][b"Records"][1][1]))):
        now = {n: swap.read_region(os.path.join(world, side, n)) for n in os.listdir(os.path.join(world, side))}
        for (cx, cz) in some:
            got = fn(G.load(now["r.%d.%d.mca" % (cx >> 5, cz >> 5)][(cx & 31, cz & 31)][0]))
            ok &= got == ([62.0 + D, 65.9 + D] if side == "entities" else [62 + D])
        for (cx, cz) in outside[:2] + ([mine[3]] if side == "entities" else []):
            k, n = (cx & 31, cz & 31), "r.%d.%d.mca" % (cx >> 5, cz >> 5)
            ok &= now[n][k][0] == raw_before[side][n][k][0]
    expect(ok, "entities and points of interest: below the cut kept, from the cut up dropped, outside untouched")
    doc = json.load(open(os.path.join(world, "decor.json")))
    staged_doc = json.load(open(os.path.join(stage, "decor.json")))
    tags = sorted(p["tag"] for p in doc["props"] if "tag" in p)
    seat_tags = sorted(s["tag"] for s in doc.get("seats", []) if "tag" in s)
    expect(tags == ["below", "outside"] and seat_tags == ["outside"] and doc["ropes"] == old_doc["ropes"]
           and len(doc["props"]) == 2 + len(staged_doc["props"])
           and len(doc.get("seats", [])) == 1 + len(staged_doc.get("seats", [])),
           "decor.json: %d new props and %d seats in, the old isle's out, those below and outside kept, ropes kept" % (
               len(staged_doc["props"]), len(staged_doc.get("seats", []))))

    # --- rollback
    code, text = run(tool, "--world", world, "--backup", backup, "--rollback")
    expect(code == 0 and digest(world) == before, "rollback: every file as before")
    print("SELFTEST " + ("OK" if not fails else "FAILED: %d" % len(fails)))
    sys.exit(1 if fails else 0)


if __name__ == "__main__":
    main()
