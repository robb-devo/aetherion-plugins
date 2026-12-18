"""Graft the staged main island into the live main world, in place. Runs on the server host, server stopped.
The Foraging Isle's stage (AetherionForaging/tools/isle/export.py, manifest "isle": "forage") goes in by the same
rules: its own cut box from the world's floor to its top, the strips of it that are not its own kept (ISLES).

  python3 graft.py --world <world folder> --stage <stage folder> --backup <backup folder>            (dry run)
  python3 graft.py --world <world folder> --stage <stage folder> --backup <backup folder> --apply
  python3 graft.py --world <world folder> --backup <backup folder> --rollback

The old main island goes whole, from the world's floor to its top, and the new one stands in its place. The stage
(export.py) holds every chunk of the cut box that is ours; what happens to a chunk depends on whose columns it holds:
  ours alone          the staged chunk replaces the live one (or is added where the live world has none)
  shared              the columns inside another isle's box (manifest "keep") stay as they are in the live world,
                      block for block, with their block entities and ticks; all other columns come from the stage.
                      In the stitch (the causeway's last course on the Veil Quay's landing) a block of ours is
                      set only where the live cell is air.
  another isle's      not in the stage, not touched: carried over byte for byte, like every chunk outside the box
  entities/, poi/     entries on our columns are dropped (old displays, armour stands, frames, markers); those on
                      kept columns stay
  decor.json          props, ropes and seats on our columns are replaced by the stage's; all others stay
  scenes.json         when the stage has one: the world's file is replaced whole (the scenes and the lamps by the
                      hour are the main island's alone); --rollback puts the old one back or removes it
  island.json         the same (round islewalk): the notice boards, the casino's machines, the herds and the
                      hidden chests the plugins read (islandfile.py)

A delta stage (delta.py, manifest "delta": true) holds only the chunks a round changed: the other chunks of the box
stay as they are, and only the staged chunks' entities and points of interest are looked at. Its decor.json is the
whole island's all the same (props are no chunk data).

Light and height maps are left to the server (isLightOn 0, as in a fresh export). The dry run changes nothing and
prints what would happen. It refuses a chunk it cannot graft safely (another data version, a shared chunk that is
not fully generated, a compression it does not read) instead of guessing, and then writes nothing at all.

Every file it changes is copied to the backup folder first; --rollback copies them back. Standard library only.
Needs the Farming Isle's graft.py (exact NBT both ways; as farmgraft.py in a stage) and the Mining Isle's swap.py
(region files, backup, rollback) beside it; export.py copies both into the stage.
"""
import argparse
import importlib.util
import json
import math
import os
import shutil
import struct
import sys
import time
import zlib

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.normpath(os.path.join(HERE, "..", "..", ".."))


def _module(name, *paths):
    for p in paths:
        if os.path.isfile(p):
            d = os.path.dirname(p)
            if d not in sys.path:
                sys.path.append(d)                # the Farming graft looks for swap.py on the path
            spec = importlib.util.spec_from_file_location(name, p)
            mod = importlib.util.module_from_spec(spec)
            sys.modules[name] = mod
            spec.loader.exec_module(mod)
            return mod
    sys.exit("%s is missing beside graft.py" % name)


swap = _module("swap", os.path.join(HERE, "swap.py"), os.path.join(REPO, "AetherionMining", "tools", "isle", "swap.py"))
G = _module("farmgraft", os.path.join(HERE, "farmgraft.py"),
            os.path.join(REPO, "AetherionFarming", "tools", "isle", "graft.py"))

AIR_STATE = {b"Name": [8, b"minecraft:air"]}
ISLES = ("main", "forage")              # the stages this tool takes: the main island's and the Foraging Isle's


class Plan:
    """Whose column is whose, from the manifest."""

    def __init__(self, manifest):
        (self.cx1, self.cx2), (self.cz1, self.cz2) = manifest["chunks"]["x"], manifest["chunks"]["z"]
        self.keep = [tuple(b) for b in manifest["keep"].values()]
        self.names = list(manifest["keep"])
        self.stitch = tuple(manifest["stitch"]) if manifest.get("stitch") else None

    def in_box(self, cx, cz):
        return self.cx1 <= cx <= self.cx2 and self.cz1 <= cz <= self.cz2

    def kept(self, x, z):
        return any(x1 <= x <= x2 and z1 <= z <= z2 for (x1, z1, x2, z2) in self.keep)

    def ours(self, x, z):
        """A column the swap replaces: inside the cut box and in no other isle's box."""
        return self.in_box(x >> 4, z >> 4) and not self.kept(x, z)

    def columns(self, cx, cz):
        """(256 flags z*16+x: True = the live column stays, 256 flags: stitch) or None if the chunk is ours alone."""
        if not any(x1 <= cx * 16 + 15 and x2 >= cx * 16 and z1 <= cz * 16 + 15 and z2 >= cz * 16
                   for (x1, z1, x2, z2) in self.keep):
            return None
        keep = [self.kept(cx * 16 + (i & 15), cz * 16 + (i >> 4)) for i in range(256)]
        s = self.stitch
        st = [bool(s) and s[0] <= cx * 16 + (i & 15) <= s[2] and s[1] <= cz * 16 + (i >> 4) <= s[3] for i in range(256)]
        return keep, st


def has_blocks(root):
    for sec in root[b"sections"][1][1]:
        bs = sec.get(b"block_states")
        if bs and not all(G.air_at(bs[1][b"palette"][1][1])):
            return True
    return False


def mix(live, staged, y, keep, stitch, count):
    """One section of a shared chunk: kept columns from the live section, the others from the staged one."""
    def read(sec):
        if sec is None or b"block_states" not in sec:
            return [AIR_STATE], None
        pal, idx = G.indices(sec)
        return pal, (idx if len(pal) > 1 else None)
    lp, li = read(live)
    sp, si = read(staged)
    lair, sair = G.air_at(lp), G.air_at(sp)
    if li is None and si is None and lair[0] and sair[0]:
        base = dict(live if live is not None else staged)               # air on air
        base.pop(b"SkyLight", None)
        base.pop(b"BlockLight", None)
        return base
    pal, seen = [], {}

    def to(p):
        k = G.key(p)
        if k not in seen:
            seen[k] = len(pal)
            pal.append(p)
        return seen[k]
    lmap, smap = [to(p) for p in lp], [to(p) for p in sp]
    idx = [0] * 4096
    for i in range(4096):
        c = i & 255
        l = li[i] if li is not None else 0
        s = si[i] if si is not None else 0
        if keep[c]:
            if stitch[c] and lair[l] and not sair[s]:
                idx[i] = smap[s]
                count["stitched"] += 1
            else:
                idx[i] = lmap[l]
                if not lair[l]:
                    count["kept_blocks"] += 1
                if stitch[c] and not sair[s]:
                    count["stitch_blocked"] += 1
        else:
            idx[i] = smap[s]
            if not lair[l]:
                count["gone_blocks"] += 1
    out = dict(live if live is not None else staged)
    out[b"Y"] = [1, struct.pack(">b", y)]
    out.pop(b"SkyLight", None)
    out.pop(b"BlockLight", None)
    out[b"block_states"] = [10, G.blocks_tag(pal, idx)]
    return out


def merge(live_raw, staged_raw, cx, cz, plan, cols, count, data_version=None):
    """A shared chunk: the live chunk with our columns replaced by the staged chunk's. ValueError if unsafe."""
    live, staged = G.load(live_raw), G.load(staged_raw)
    if live.get(b"Status", [8, b""])[1] != b"minecraft:full":
        if has_blocks(live):
            raise ValueError("not fully generated (%s) but holds blocks" % live.get(b"Status", [8, b"?"])[1].decode())
        return staged_raw                                               # an empty proto-chunk: nothing to keep
    lv, sv = G.i32(live[b"DataVersion"][1]), G.i32(staged[b"DataVersion"][1])
    if lv != sv or (data_version is not None and lv != data_version):
        raise ValueError("data version %d, the stage is %d" % (lv, sv))
    keep, stitch = cols
    ls = {G.section_y(s): s for s in live[b"sections"][1][1]}
    ss = {G.section_y(s): s for s in staged[b"sections"][1][1]}
    out = [mix(ls.get(y), ss.get(y), y, keep, stitch, count) for y in sorted(set(ls) | set(ss))]
    new = dict(live)
    new[b"sections"] = [9, [10, out]]

    def stays(tag):
        x, z = G.i32(tag[b"x"][1]), G.i32(tag[b"z"][1])
        return keep[((z - cz * 16) << 4) | (x - cx * 16)] if (x >> 4, z >> 4) == (cx, cz) else False
    bes = [t for t in live.get(b"block_entities", [9, [10, []]])[1][1] if stays(t)]
    count["kept_block_entities"] += len(bes)
    fresh = [t for t in staged.get(b"block_entities", [9, [10, []]])[1][1] if not stays(t)]
    new[b"block_entities"] = [9, [10, bes + fresh]]
    for ticks in (b"block_ticks", b"fluid_ticks"):
        if ticks in live:
            new[ticks] = [9, [10, [t for t in live[ticks][1][1] if stays(t)]]]
    new[b"Heightmaps"] = [10, {}]
    new[b"isLightOn"] = [1, b"\x00"]
    return G.store(new)


def entities_kept(raw, plan):
    """(chunk with only the entities on kept columns, how many went) or (None, 0) if nothing changes."""
    root = G.load(raw)
    tag = root.get(b"Entities")
    if not tag or not tag[1][1]:
        return None, 0

    def stays(e):
        pos = e[b"Pos"][1][1]
        x, z = struct.unpack(">d", pos[0])[0], struct.unpack(">d", pos[2])[0]
        return not plan.ours(int(math.floor(x)), int(math.floor(z)))
    keep = [e for e in tag[1][1] if stays(e)]
    gone = len(tag[1][1]) - len(keep)
    if not gone:
        return None, 0
    root[b"Entities"] = [9, [10 if keep else tag[1][0], keep]]
    return G.store(root), gone


def poi_kept(raw, plan):
    root = G.load(raw)
    tag = root.get(b"Sections")
    if not tag:
        return None, 0
    gone = 0
    for name in list(tag[1]):
        sec = tag[1][name][1]
        recs = sec.get(b"Records")
        if not recs:
            continue

        def stays(r):
            x, _, z = struct.unpack(">3i", r[b"pos"][1])
            return not plan.ours(x, z)
        keep = [r for r in recs[1][1] if stays(r)]
        gone += len(recs[1][1]) - len(keep)
        if keep:
            sec[b"Records"] = [9, [10, keep]]
        elif len(keep) != len(recs[1][1]):
            del tag[1][name]
    return (G.store(root), gone) if gone else (None, 0)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--world", required=True)
    ap.add_argument("--stage")
    ap.add_argument("--backup", required=True)
    ap.add_argument("--apply", action="store_true")
    ap.add_argument("--rollback", action="store_true")
    ap.add_argument("--even-if-running", action="store_true")
    a = ap.parse_args()
    if not os.path.isfile(os.path.join(a.world, "level.dat")):
        sys.exit("not a world folder (no level.dat): " + a.world)
    if (a.apply or a.rollback) and swap.server_running(a.world) and not a.even_if_running:
        sys.exit("a server seems to be running on this world: stop it first")
    if a.rollback:
        swap.rollback(a.world, a.backup)
        return
    if not a.stage:
        sys.exit("--stage is needed")
    manifest = json.load(open(os.path.join(a.stage, "manifest.json")))
    if manifest.get("isle") not in ISLES or "keep" not in manifest:
        sys.exit("this stage is not one this tool grafts (%s, with kept boxes)" % ", ".join(ISLES))
    plan = Plan(manifest)
    dv = manifest["needs"].get("data_version")
    log, bad, work = [], [], []
    count = {"replaced": 0, "added": 0, "air_skipped": 0, "shared": 0, "kept_blocks": 0, "gone_blocks": 0,
             "stitched": 0, "stitch_blocked": 0, "kept_block_entities": 0, "left_alone": 0, "unchanged": 0}
    delta = bool(manifest.get("delta"))
    now = int(time.time())
    seen = 0
    # first pass: everything in memory, nothing changed. Only a clean pass may write.
    for name in manifest["regions"]:
        rx, rz = swap.region_of(name)
        staged = swap.read_region(os.path.join(a.stage, "region", name))
        live_path = os.path.join(a.world, "region", name)
        live = swap.read_region(live_path) if os.path.isfile(live_path) else {}
        merged = dict(live)
        probed = False
        for k, (raw, _) in sorted(staged.items()):
            cx, cz = rx * 32 + k[0], rz * 32 + k[1]
            at = "chunk %d %d" % (cx, cz)
            if not plan.in_box(cx, cz):
                sys.exit("stage file %s holds %s outside the manifest's box" % (name, at))
            seen += 1
            cols = plan.columns(cx, cz)
            try:
                if cols is None:
                    if k in live:
                        if not probed:                                  # one live chunk a file: the world's version
                            lv = G.i32(G.load(live[k][0])[b"DataVersion"][1])
                            if dv is not None and lv != dv:
                                raise ValueError("data version %d, the stage is %d" % (lv, dv))
                            probed = True
                        merged[k] = (raw, now)
                        count["replaced"] += 1
                    elif has_blocks(G.load(raw)):
                        merged[k] = (raw, now)
                        count["added"] += 1
                    else:
                        count["air_skipped"] += 1                       # air where the live world has no chunk
                elif k not in live:
                    merged[k] = (raw, now)
                    count["added"] += 1
                else:
                    merged[k] = (merge(live[k][0], raw, cx, cz, plan, cols, count, dv), now)
                    count["shared"] += 1
            except (ValueError, KeyError, struct.error, zlib.error) as e:
                bad.append("%s: %s" % (at, e))
        for k in live:                                                  # what the stage leaves alone must be another isle's
            cx, cz = rx * 32 + k[0], rz * 32 + k[1]
            if plan.in_box(cx, cz) and k not in staged and delta:
                count["unchanged"] += 1                                 # a delta: the round did not change it
            elif plan.in_box(cx, cz) and k not in staged:
                cols = plan.columns(cx, cz)
                if cols is None or not all(cols[0]):
                    bad.append("chunk %d %d lies in the cut box, is ours and is not in the stage" % (cx, cz))
                else:
                    count["left_alone"] += 1
        log.append("region/%s: %d chunks in the file, %d of them touched" % (
            name, len(live), sum(1 for k in merged if k not in live or merged[k] is not live[k])))
        work.append((os.path.join("region", name), merged))
        for side, fn in (("entities", entities_kept), ("poi", poi_kept)):
            path = os.path.join(a.world, side, name)
            if not os.path.isfile(path):
                continue
            chunks = swap.read_region(path)
            changed = gone = dropped = 0
            for k in list(chunks):
                cx, cz = rx * 32 + k[0], rz * 32 + k[1]
                if not plan.in_box(cx, cz) or (delta and k not in staged):
                    continue
                cols = plan.columns(cx, cz)
                if cols is None:
                    del chunks[k]                                       # ours alone: the whole entry goes
                    dropped += 1
                    continue
                if all(cols[0]):
                    continue
                try:
                    raw, n = fn(chunks[k][0], plan)
                except (ValueError, KeyError, struct.error, zlib.error) as e:
                    bad.append("%s/%s chunk %d %d: %s" % (side, name, cx, cz, e))
                    continue
                if raw is not None:
                    chunks[k] = (raw, chunks[k][1])
                    changed, gone = changed + 1, gone + n
            log.append("%s/%s: %d chunk entries dropped, %d single entries dropped in %d shared chunks" % (
                side, name, dropped, gone, changed))
            if dropped or changed:
                work.append((os.path.join(side, name), chunks))
    if seen != manifest["staged_chunks"]:
        bad.append("the stage holds %d chunks, its manifest says %d" % (seen, manifest["staged_chunks"]))
    # props, ropes and seats: ours replace what stands on our columns
    staged_doc = json.load(open(os.path.join(a.stage, "decor.json")))
    decor_path = os.path.join(a.world, "decor.json")
    doc = json.load(open(decor_path)) if os.path.isfile(decor_path) else {}

    def old(p):
        x, z = (p["from"][0], p["from"][2]) if "from" in p else (p["x"], p["z"])
        return plan.ours(int(math.floor(x)), int(math.floor(z)))
    out = dict(doc)
    for what in ("props", "ropes", "seats"):
        was = doc.get(what, [])
        stay = [p for p in was if not old(p)]
        fresh = staged_doc.get(what, [])
        if was or fresh:
            log.append("decor.json: %d %s kept, %d of the old island dropped, %d new" % (
                len(stay), what, len(was) - len(stay), len(fresh)))
        if stay or fresh or what == "props":
            out[what] = stay + fresh
        else:
            out.pop(what, None)
    scenes_src = os.path.join(a.stage, "scenes.json")
    if os.path.isfile(scenes_src):
        sc = json.load(open(scenes_src, encoding="utf-8"))
        if manifest.get("scenes") is not None and len(sc.get("scenes", [])) != manifest["scenes"]:
            bad.append("scenes.json holds %d scenes, the manifest says %d" % (len(sc.get("scenes", [])),
                                                                            manifest["scenes"]))
        log.append("scenes.json: %d scenes, %d lamps by the hour (%s the world's)" % (
            len(sc.get("scenes", [])), len(sc.get("lamps", [])),
            "replaces" if os.path.isfile(os.path.join(a.world, "scenes.json")) else "new in"))
    elif manifest.get("scenes"):
        bad.append("the manifest names %d scenes and the stage has no scenes.json" % manifest["scenes"])
    island_src = os.path.join(a.stage, "island.json")                  # boards, casino, herds, chests (islewalk)
    if os.path.isfile(island_src):
        isl = json.load(open(island_src, encoding="utf-8"))
        counts = {k: len(isl.get(k, [])) for k in ("boards", "casino", "fauna", "chests")}
        if manifest.get("island_file") is not None and counts != manifest["island_file"]:
            bad.append("island.json holds %s, the manifest says %s" % (counts, manifest["island_file"]))
        log.append("island.json: %d boards, %d casino machines, %d herds, %d hidden chests (%s the world's)" % (
            counts["boards"], counts["casino"], counts["fauna"], counts["chests"],
            "replaces" if os.path.isfile(os.path.join(a.world, "island.json")) else "new in"))
    elif manifest.get("island_file"):
        bad.append("the manifest names island.json and the stage has none")
    print("\n".join(log))
    print("chunks: %d replaced, %d added (the live world had none), %d of air not added, %d shared with another "
          "isle, %d of another isle left alone" % (count["replaced"], count["added"], count["air_skipped"],
                                                  count["shared"], count["left_alone"])
          + (", %d unchanged by this delta left alone" % count["unchanged"] if delta else ""))
    print("shared chunks: %d live blocks on kept columns stay (with %d block entities), %d live blocks on our "
          "columns go; stitch: %d blocks set, %d not set because the live cell is taken (the manifest has %d)"
          % (count["kept_blocks"], count["kept_block_entities"], count["gone_blocks"], count["stitched"],
             count["stitch_blocked"], manifest.get("stitch_blocks", 0)))
    if bad:
        print("\n".join(bad[:40]))
        sys.exit("%d chunks cannot be grafted: nothing was changed" % len(bad))
    if not a.apply:
        print("dry run: nothing was changed (add --apply)")
        return
    for rel, chunks in work:
        swap.keep(a.backup, a.world, rel, log)
        swap.write_region(os.path.join(a.world, rel), chunks)
    swap.keep(a.backup, a.world, "decor.json", log)
    tmp = decor_path + ".swap-tmp"
    with open(tmp, "w", encoding="utf-8") as fh:
        json.dump(out, fh, indent=1)
    swap.like(tmp, decor_path if os.path.isfile(decor_path) else a.world)
    os.replace(tmp, decor_path)
    written = len(work) + 1
    if os.path.isfile(scenes_src):
        dst = os.path.join(a.world, "scenes.json")
        swap.keep(a.backup, a.world, "scenes.json", log)
        tmp = dst + ".swap-tmp"
        shutil.copyfile(scenes_src, tmp)
        swap.like(tmp, dst if os.path.isfile(dst) else a.world)
        os.replace(tmp, dst)
        written += 1
    if os.path.isfile(island_src):
        dst = os.path.join(a.world, "island.json")
        swap.keep(a.backup, a.world, "island.json", log)
        tmp = dst + ".swap-tmp"
        shutil.copyfile(island_src, tmp)
        swap.like(tmp, dst if os.path.isfile(dst) else a.world)
        os.replace(tmp, dst)
        written += 1
    print("APPLIED: %d files written, backup in %s" % (written, a.backup))


if __name__ == "__main__":
    main()
