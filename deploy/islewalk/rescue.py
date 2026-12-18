#!/usr/bin/env python3
"""Players who logged out where the island now has a new block, sent to the spawn (round questplaces, again in round islewalk).

  python3 rescue.py --world <world> --stage <stage> --to X Y Z                     (dry run: who would go)
  python3 rescue.py --world <world> --stage <stage> --to X Y Z --apply --backup B   (server stopped, before the graft)
  python3 rescue.py --world <world> --backup B --rollback
  python3 rescue.py --world <world> --stage <stage> --back G --to X Y Z [--apply --backup B]   (by hand, later)

Runs BEFORE graft.py --apply: the live region files still hold the old island, the stage the new one. A player file
of <world>/playerdata whose Dimension is minecraft:overworld and whose feet stand on one of the island's own columns
(the stage's manifest, as graft.py decides it; of a delta stage only the chunks it holds, the others do not change)
is read at its feet and head cell, old and new: when either cell is
taken by a block in the new island that was not there before, the player would wake up in a wall, so the file's Pos
becomes the spawn (Motion and FallDistance zero, the look kept). Everybody else stays where they are. Each file it
changes is copied to B/playerdata first; --rollback puts them back (go.sh, when mmo-r does not come up right, right
after the round: nobody has played since). --back G is the other way round, for rollback.sh hours later: G is the
graft's backup folder, its region files the island the rollback puts back, the live world the polished island the
players stand in now; who would wake up in a block of the island that comes back goes to the spawn, and nobody's
file is put back (what they did since stays). Standard library only (the stage's graft.py, farmgraft.py and swap.py
read the blocks).
"""
import argparse
import gzip
import importlib.util
import json
import math
import os
import shutil
import struct
import sys

PASS = ("air", "cave_air", "void_air", "light", "water", "short_grass", "tall_grass", "fern", "large_fern",
        "dead_bush", "snow", "vine", "glow_lichen", "moss_carpet", "torch", "wall_torch", "lantern", "rail",
        "powered_rail", "detector_rail", "activator_rail", "ladder", "lever", "tripwire", "seagrass", "tall_seagrass",
        "kelp", "kelp_plant", "sugar_cane", "sweet_berry_bush", "hanging_roots", "cave_vines", "cave_vines_plant",
        "pink_petals", "lily_pad", "redstone_wire", "string", "cobweb")
PASS_END = ("_carpet", "_button", "_pressure_plate", "_sapling", "_sign", "_banner", "_flower", "_tulip", "_torch",
            "_coral_fan", "_mushroom", "_roots", "_petals", "_vines")
FLOWERS = ("dandelion", "poppy", "blue_orchid", "allium", "azure_bluet", "oxeye_daisy", "cornflower",
           "lily_of_the_valley", "wither_rose", "sunflower", "lilac", "rose_bush", "peony", "torchflower")


def module(name, path):
    spec = importlib.util.spec_from_file_location(name, path)
    mod = importlib.util.module_from_spec(spec)
    sys.modules[name] = mod
    spec.loader.exec_module(mod)
    return mod


def passable(name):
    n = name.split(":", 1)[-1]
    return n in PASS or n in FLOWERS or n.endswith(PASS_END)


class Blocks:
    """Block names at cells of one world's region folder (a chunk read once)."""

    def __init__(self, G, swap, folder):
        self.G, self.swap, self.folder = G, swap, folder
        self.regions, self.chunks = {}, {}

    def at(self, x, y, z):
        cx, cz = x >> 4, z >> 4
        key = (cx, cz)
        if key not in self.chunks:
            name = "r.%d.%d.mca" % (cx >> 5, cz >> 5)
            if name not in self.regions:
                path = os.path.join(self.folder, name)
                try:
                    self.regions[name] = self.swap.read_region(path) if os.path.isfile(path) else {}
                except Exception:
                    self.regions[name] = None
            try:
                if self.regions[name] is None:
                    raise ValueError("region not read")
                raw = self.regions[name].get((cx & 31, cz & 31))
                self.chunks[key] = self.G.load(raw[0]) if raw else None
            except Exception:                       # a chunk the running server is writing (dry run), or a broken one
                self.chunks[key] = False
        root = self.chunks[key]
        if root is False:
            return None
        if root is None:
            return "minecraft:air"
        for sec in root.get(b"sections", [9, [10, []]])[1][1]:
            if self.G.section_y(sec) != y >> 4 or b"block_states" not in sec:
                continue
            pal, idx = self.G.indices(sec)
            state = pal[idx[((y & 15) * 16 + (z & 15)) * 16 + (x & 15)]]
            return state[b"Name"][1].decode()
        return "minecraft:air"


def read_player(path):
    data = gzip.decompress(open(path, "rb").read())
    n = struct.unpack_from(">H", data, 1)[0]
    return data[:3 + n], G_read(data, 3 + n, 10)[0]


def doubles(tag):
    return [struct.unpack(">d", v)[0] for v in tag[1][1]]


def main():
    global G_read
    ap = argparse.ArgumentParser()
    ap.add_argument("--world", required=True)
    ap.add_argument("--stage")
    ap.add_argument("--to", nargs=3, type=float)
    ap.add_argument("--backup")
    ap.add_argument("--apply", action="store_true")
    ap.add_argument("--rollback", action="store_true")
    ap.add_argument("--names", help="the server's usercache.json (names for the report)")
    ap.add_argument("--back", help="the graft's backup folder: its region files are the island a rollback puts back")
    a = ap.parse_args()
    if a.rollback:
        folder = os.path.join(a.backup or "", "playerdata")
        names = sorted(os.listdir(folder)) if os.path.isdir(folder) else []
        for n in names:
            dst = os.path.join(a.world, "playerdata", n)
            tmp = dst + ".rescue-tmp"
            shutil.copy2(os.path.join(folder, n), tmp)
            os.replace(tmp, dst)
        print("rescue: %d player files back as they were" % len(names))
        return 0
    if not a.stage or not a.to:
        sys.exit("--stage and --to are needed")
    graft = module("graft", os.path.join(a.stage, "graft.py"))       # brings farmgraft and swap beside it
    G, swap = graft.G, graft.swap
    G_read = G._read
    manifest = json.load(open(os.path.join(a.stage, "manifest.json")))
    plan = graft.Plan(manifest)
    delta = bool(manifest.get("delta"))
    staged = {tuple(c) for c in manifest.get("delta_chunks", [])}
    old = Blocks(G, swap, os.path.join(a.world, "region"))
    new = Blocks(G, swap, os.path.join(a.back or a.stage, "region"))
    if a.back and not os.path.isfile(os.path.join(a.back, "swap-backup.json")):
        sys.exit("--back: no swap-backup.json in " + a.back)
    folder = os.path.join(a.world, "playerdata")
    files = sorted(n for n in os.listdir(folder) if n.endswith(".dat")) if os.path.isdir(folder) else []
    seen = ours = unread = 0
    move = []
    for n in files:
        path = os.path.join(folder, n)
        try:
            head, root = read_player(path)
            dim = root.get(b"Dimension", [8, b""])[1].decode("utf-8", "replace")
            pos = doubles(root[b"Pos"])
        except (OSError, ValueError, KeyError, struct.error, EOFError) as e:
            print("rescue: %s not read (%s) - left as it is" % (n[:8], type(e).__name__))
            continue
        seen += 1
        if dim != "minecraft:overworld":
            continue
        x, y, z = (int(math.floor(v)) for v in pos)
        if not plan.ours(x, z) or (delta and (x >> 4, z >> 4) not in staged):
            continue
        ours += 1
        why = []
        for dy, part in ((0, "feet"), (1, "head")):
            b_new, b_old = new.at(x, y + dy, z), old.at(x, y + dy, z)
            if b_new is None:
                # the island to come cannot be read here: safer at the spawn
                why.append("%s unreadable" % part)
                unread += 1
            elif not passable(b_new) and (b_old is None or b_new != b_old):
                why.append("%s %s%s" % (part, b_new.split(":", 1)[-1], " (old cell unreadable)" if b_old is None else ""))
                unread += b_old is None
        if why:
            move.append((n, path, head, root, x, y, z, why))
    names = {}
    try:
        for e in json.load(open(a.names, encoding="utf-8")) if a.names else []:
            names[e.get("uuid", "")] = e.get("name", "")
    except (OSError, ValueError, AttributeError):
        pass
    for k, (n, _, _, _, x, y, z, why) in enumerate(move, 1):
        who = names.get(n[:-4]) or "player %d" % k
        print("rescue: %s at %d %d %d -> the spawn (%s)" % (who, x, y, z, ", ".join(why)))
    print("rescue: %d player files, %d stand on the island's columns, %d of them would wake up in a block%s%s"
          % (seen, ours, len(move), "" if a.apply else " (dry run)",
             ", %d cells unreadable (sent to the spawn to be safe)" % unread if unread else ""))
    if not a.apply or not move:
        return 0
    if not a.backup:
        sys.exit("--backup is needed with --apply")
    keep = os.path.join(a.backup, "playerdata")
    os.makedirs(keep, exist_ok=True)
    for n, path, head, root, *_ in move:
        if not os.path.exists(os.path.join(keep, n)):
            shutil.copy2(path, os.path.join(keep, n))
        root[b"Pos"] = [9, [6, [struct.pack(">d", v) for v in a.to]]]
        root[b"Motion"] = [9, [6, [struct.pack(">d", 0.0)] * 3]]
        if b"FallDistance" in root:
            root[b"FallDistance"] = [5, struct.pack(">f", 0.0)]
        out = [head]
        G._write(out, 10, root)
        tmp = path + ".rescue-tmp"
        with open(tmp, "wb") as fh:
            fh.write(gzip.compress(b"".join(out), mtime=0))
        st = os.stat(path)
        try:
            os.chown(tmp, st.st_uid, st.st_gid)
        except OSError:
            pass
        os.chmod(tmp, st.st_mode & 0o7777)
        os.replace(tmp, path)
    print("rescue: %d player files now stand at the spawn, the old ones in %s" % (len(move), keep))
    return 0


G_read = None

if __name__ == "__main__":
    sys.exit(main())
