"""Look at a server before the isle swap. Reads only, changes nothing, may run while the server is up.

  python3 survey.py --server <server folder> --stage <stage folder> [--world world]

It answers what the swap round has to know and what cannot be seen from the repository:
  - which world is the main one, which worlds there are, which data packs the main world already has
  - the isle's region files: how many chunks lie in the isle's box and how many beside it
  - which saved entities and points of interest sit in the isle's chunks (they go with the old isle)
  - which props of decor.json lie in the box
  - every line in the plugins' YAML files that names a spot inside the box: NPC places, quest sites, the forge
    site, placed cast roles, regions. Each of them points into the old isle and has to move or go.

Standard library only. It prints coordinates and file names, never whole config files.
"""
import argparse
import gzip
import json
import os
import re
import struct
import zlib

import swap

NUM = r"-?\d+(?:\.\d+)?"
INLINE = re.compile(r"(?<![\w.#-])(%s)[ ,;]+(%s)[ ,;]+(%s)(?![\w.])" % (NUM, NUM, NUM))
FLOW = re.compile(r"x['\"]?\s*:\s*(%s)\s*,\s*['\"]?y['\"]?\s*:\s*(%s)\s*,\s*['\"]?z['\"]?\s*:\s*(%s)" % (NUM, NUM, NUM), re.I)
AXIS = re.compile(r"^\s*-?\s*['\"]?(?:min-|max-|pos)?([xyz])\d?['\"]?\s*:\s*(%s)\s*$" % NUM, re.I)


def nbt_entities(raw):
    """Entity ids of one entities chunk (zlib NBT), read just far enough to find them."""
    try:
        kind = raw[4]
        body = raw[5:]
        data = zlib.decompress(body) if kind == 2 else gzip.decompress(body) if kind == 1 else body
    except Exception:
        return ["(unreadable)"]
    # ids are strings stored as  08 00 02 'id' <len> <text>
    out = []
    key = b"\x08\x00\x02id"
    at = data.find(key)
    while at >= 0:
        n = struct.unpack_from(">H", data, at + 5)[0]
        out.append(data[at + 7:at + 7 + n].decode("utf-8", "replace"))
        at = data.find(key, at + 7 + n)
    return out


def yaml_hits(path, box):
    (x1, x2), (z1, z2), (y1, y2) = box
    hits = []
    try:
        with open(path, encoding="utf-8", errors="replace") as fh:
            lines = fh.read().splitlines()
    except OSError:
        return hits
    axis = {}
    for no, line in enumerate(lines, 1):
        text = line.split(" #", 1)[0]
        m = AXIS.match(text)
        if m:
            axis[m.group(1).lower()] = (float(m.group(2)), no)
            if all(k in axis for k in "xyz") and max(v[1] for v in axis.values()) - min(v[1] for v in axis.values()) <= 6:
                x, y, z = (axis[k][0] for k in "xyz")
                if x1 <= x <= x2 + 1 and z1 <= z <= z2 + 1 and y1 <= y <= y2:
                    hits.append((min(v[1] for v in axis.values()), "x %g  y %g  z %g" % (x, y, z)))
                axis = {}
            continue
        for m in list(FLOW.finditer(text)) + list(INLINE.finditer(text)):
            x, y, z = (float(g) for g in m.groups())
            if x1 <= x <= x2 + 1 and z1 <= z <= z2 + 1 and y1 <= y <= y2:
                hits.append((no, text.strip()[:140]))
                break
    return hits


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--server", required=True)
    ap.add_argument("--stage", required=True)
    ap.add_argument("--world")
    a = ap.parse_args()
    manifest = json.load(open(os.path.join(a.stage, "manifest.json")))
    (cx1, cx2), (cz1, cz2) = manifest["chunks"]["x"], manifest["chunks"]["z"]
    bx, bz = manifest["blocks"]["x"], manifest["blocks"]["z"]
    box = (bx, bz, (-64, 320))                       # the old isle's heights

    level = "world"
    props = os.path.join(a.server, "server.properties")
    if os.path.isfile(props):
        for line in open(props, encoding="utf-8", errors="replace"):
            if line.startswith("level-name="):
                level = line.split("=", 1)[1].strip() or "world"
    world_name = a.world or level
    world = os.path.join(a.server, world_name)
    print("main world (level-name): %s   surveyed world: %s" % (level, world_name))
    worlds = sorted(d for d in os.listdir(a.server) if os.path.isfile(os.path.join(a.server, d, "level.dat")))
    print("worlds in the server folder: " + ", ".join(worlds))
    print("  (the data pack that lowers the floor changes every one of them that is a normal overworld)")
    packs = os.path.join(a.server, level, "datapacks")
    print("data packs of the main world: " + (", ".join(sorted(os.listdir(packs))) if os.path.isdir(packs) else "none"))

    print("\nregion files of the isle")
    for name in manifest["regions"]:
        rx, rz = swap.region_of(name)

        def inside(k):
            return cx1 <= rx * 32 + k[0] <= cx2 and cz1 <= rz * 32 + k[1] <= cz2
        path = os.path.join(world, "region", name)
        if not os.path.isfile(path):
            print("  region/%s: not there" % name)
        else:
            chunks = read = swap.read_region(path)
            n_in = sum(1 for k in chunks if inside(k))
            print("  region/%s: %d chunks, %d in the isle's box, %d beside it (%.1f MB)" % (
                name, len(read), n_in, len(chunks) - n_in, os.path.getsize(path) / 1e6))
        kinds = {}
        path = os.path.join(world, "entities", name)
        if os.path.isfile(path):
            for k, (raw, _) in swap.read_region(path).items():
                if inside(k):
                    for e in nbt_entities(raw):
                        kinds[e] = kinds.get(e, 0) + 1
        if kinds:
            print("    saved entities in the box: " + ", ".join("%s %d" % kv for kv in sorted(kinds.items(), key=lambda kv: -kv[1])))
        path = os.path.join(world, "poi", name)
        if os.path.isfile(path):
            print("    poi chunk entries in the box: %d" % sum(1 for k in swap.read_region(path) if inside(k)))

    decor = os.path.join(world, "decor.json")
    if os.path.isfile(decor):
        old = json.load(open(decor)).get("props", [])
        n = sum(1 for p in old if bx[0] <= p["x"] <= bx[1] + 1 and bz[0] <= p["z"] <= bz[1] + 1)
        print("\ndecor.json: %d props, %d of them in the box" % (len(old), n))
    else:
        print("\ndecor.json: not there")

    print("\nplugin files that name a spot inside the box (x %d..%d, z %d..%d)" % (bx[0], bx[1], bz[0], bz[1]))
    plugins = os.path.join(a.server, "plugins")
    found = 0
    for root, dirs, files in os.walk(plugins):
        dirs[:] = [d for d in dirs if d not in ("cache", "backups", "playerdata", "players", "userdata", "logs")]
        for f in sorted(files):
            if not f.endswith((".yml", ".yaml", ".json")):
                continue
            path = os.path.join(root, f)
            if os.path.getsize(path) > 4_000_000:
                continue
            hits = yaml_hits(path, box)
            if not hits:
                continue
            found += 1
            print("  %s: %d" % (os.path.relpath(path, a.server), len(hits)))
            for no, text in hits[:10]:
                print("      %5d  %s" % (no, text))
            if len(hits) > 10:
                print("      ... and %d more" % (len(hits) - 10))
    if not found:
        print("  none")
    print("\nNothing was changed.")


if __name__ == "__main__":
    main()
