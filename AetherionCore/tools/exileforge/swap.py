"""Lay the rebuilt Exile into the live world, cell by cell. Runs on the server host, with the server stopped.

  python3 swap.py --world <world folder> --stage <stage folder> --backup <backup folder>            (dry run)
  python3 swap.py --world <world folder> --stage <stage folder> --backup <backup folder> --apply
  python3 swap.py --world <world folder> --stage <stage folder> --check                (is the patch in place?)
  python3 swap.py --world <world folder> --backup <backup folder> --rollback

The stage (forge.py --export) is a patch: the cells the forge changed against its survey of the world, and their
new states. What the swap does, and nothing else:

  region/r.X.Z.mca   in every chunk the patch names, the named cells get their new state; every other cell keeps
                     what the server has there NOW (not what the survey saw). A block entity stays when its cell is
                     not in the patch or keeps its block; the patch brings the ones its own blocks need. The chunk's
                     light and height maps are dropped (the server works them out on load). A chunk the server does
                     not have yet is made new. Every other chunk of the file is carried over byte for byte.
  poi/r.X.Z.mca      the entries of the patched chunks are dropped (the server builds them again from the blocks)
  entities/          untouched

Every file it changes is copied to the backup folder first; --rollback copies them back and removes what was new.
The dry run does the whole merge in memory and writes nothing. After --apply the files are read back from disk and
every patched cell is compared (the PROOF line). Standard library only. It refuses to work while a server runs on
the world (best effort: a java process started in the folder above the world).
"""
import argparse
import gzip
import json
import os
import shutil
import struct
import sys
import time
import zlib

SECTOR = 4096
MAGIC = b"EXPATCH1"


# ---------------------------------------------------------------------------------------------------------- NBT
# A tag's value: ints for 1..4; the raw bytes for 5, 6 (floats), 7, 8 (strings), 11, 12 (arrays); (element type,
# [values]) for a list; {name bytes: (type, value)} for a compound. What is read and written back is the same bytes.
_INT = {1: ">b", 2: ">h", 3: ">i", 4: ">q"}
_SIZE = {1: 1, 2: 2, 3: 4, 4: 8, 5: 4, 6: 8}


def _read(buf, pos, t):
    if t in _INT:
        return struct.unpack_from(_INT[t], buf, pos)[0], pos + _SIZE[t]
    if t in (5, 6):
        return buf[pos:pos + _SIZE[t]], pos + _SIZE[t]
    if t == 8:
        n = struct.unpack_from(">H", buf, pos)[0]
        return buf[pos + 2:pos + 2 + n], pos + 2 + n
    if t in (7, 11, 12):
        n = struct.unpack_from(">i", buf, pos)[0] * {7: 1, 11: 4, 12: 8}[t]
        return buf[pos + 4:pos + 4 + n], pos + 4 + n
    if t == 9:
        et = buf[pos]
        n = struct.unpack_from(">i", buf, pos + 1)[0]
        pos += 5
        out = []
        for _ in range(n):
            v, pos = _read(buf, pos, et)
            out.append(v)
        return (et, out), pos
    if t == 10:
        out = {}
        while True:
            ct = buf[pos]
            pos += 1
            if ct == 0:
                return out, pos
            n = struct.unpack_from(">H", buf, pos)[0]
            name = buf[pos + 2:pos + 2 + n]
            v, pos = _read(buf, pos + 2 + n, ct)
            out[name] = (ct, v)
    raise ValueError("unknown NBT tag type %d" % t)


def _write(out, t, v):
    if t in _INT:
        out.append(struct.pack(_INT[t], v))
    elif t in (5, 6):
        out.append(v)
    elif t == 8:
        out.append(struct.pack(">H", len(v)))
        out.append(v)
    elif t in (7, 11, 12):
        out.append(struct.pack(">i", len(v) // {7: 1, 11: 4, 12: 8}[t]))
        out.append(v)
    elif t == 9:
        et, items = v
        out.append(struct.pack(">bi", et, len(items)))
        for item in items:
            _write(out, et, item)
    elif t == 10:
        for name, (ct, cv) in v.items():
            out.append(struct.pack(">bH", ct, len(name)))
            out.append(name)
            _write(out, ct, cv)
        out.append(b"\x00")
    else:
        raise ValueError("unknown NBT tag type %d" % t)


def nbt_load(buf):
    """An uncompressed chunk -> its root compound."""
    if buf[0] != 10:
        raise ValueError("not a compound at the root")
    n = struct.unpack_from(">H", buf, 1)[0]
    root, _ = _read(buf, 3 + n, 10)
    return root


def nbt_dump(root):
    out = [struct.pack(">bH", 10, 0)]
    _write(out, 10, root)
    return b"".join(out)


# ------------------------------------------------------------------------------------------------------- states
def state_key(tag):
    """A palette entry -> 'minecraft:name[k=v,...]' with the properties in order of their names."""
    name = tag[b"Name"][1].decode("utf-8")
    props = tag.get(b"Properties")
    if props and props[1]:
        return name + "[" + ",".join(sorted("%s=%s" % (k.decode("utf-8"), v[1].decode("utf-8"))
                                              for k, v in props[1].items())) + "]"
    return name


def state_tag(key):
    name, _, rest = key.partition("[")
    tag = {b"Name": (8, name.encode("utf-8"))}
    if rest:
        props = {}
        for part in rest.rstrip("]").split(","):
            k, _, v = part.partition("=")
            props[k.encode("utf-8")] = (8, v.encode("utf-8"))
        tag[b"Properties"] = (10, props)
    return tag


def block_of(key):
    return key.partition("[")[0]


def bits_for(n):
    return max(4, (n - 1).bit_length())


def unpack(section):
    """A section -> (keys of its palette, 4096 palette indices)."""
    bs = section[b"block_states"][1]
    pal = bs[b"palette"][1][1]
    keys = [state_key(p) for p in pal]
    if len(pal) == 1 or b"data" not in bs:
        return keys, [0] * 4096
    raw = bs[b"data"][1]
    bits = bits_for(len(pal))
    per = 64 // bits
    count = len(raw) // 8
    if count != (4096 + per - 1) // per:
        raise ValueError("a section's block data has %d longs, %d bits per block want %d" % (
            count, bits, (4096 + per - 1) // per))
    mask = (1 << bits) - 1
    idx = []
    add = idx.append
    for v in struct.unpack(">%dQ" % count, raw):
        for _ in range(per):
            add(v & mask)
            v >>= bits
    del idx[4096:]
    return keys, idx


def pack(keys, idx, tags=None):
    """(palette keys, 4096 indices) -> a block_states compound holding only the states in use."""
    used = sorted(set(idx))
    if len(used) != len(keys):
        to = {old: new for new, old in enumerate(used)}
        idx = [to[i] for i in idx]
    pal = [(tags[i] if tags and tags[i] is not None else state_tag(keys[i])) for i in used]
    out = {b"palette": (9, (10, pal))}
    if len(pal) > 1:
        bits = bits_for(len(pal))
        per = 64 // bits
        longs = []
        for start in range(0, 4096, per):
            v = 0
            shift = 0
            for i in idx[start:start + per]:
                v |= i << shift
                shift += bits
            longs.append(v)
        out[b"data"] = (12, struct.pack(">%dQ" % len(longs), *longs))
    return out


# -------------------------------------------------------------------------------------------------------- patch
def read_patch(stage):
    """-> (manifest, {(cx, cz): ({section Y: (mask bytes or None, palette ids)}, [block entity bytes])})"""
    manifest = json.load(open(os.path.join(stage, "manifest.json"), encoding="utf-8"))
    with open(os.path.join(stage, "patch.bin"), "rb") as fh:
        buf = zlib.decompress(fh.read())
    if buf[:8] != MAGIC:
        sys.exit("patch.bin is not an Exile patch")
    chunks = {}
    pos = 12
    cells = 0
    for _ in range(struct.unpack_from("<I", buf, 8)[0]):
        cx, cz, n_sec, n_be = struct.unpack_from("<iiBH", buf, pos)
        pos += 11
        sections = {}
        for _s in range(n_sec):
            sy, count = struct.unpack_from("<bH", buf, pos)
            pos += 3
            mask = None
            if count < 4096:
                mask = buf[pos:pos + 512]
                pos += 512
            sections[sy] = (mask, struct.unpack_from("<%dH" % count, buf, pos))
            pos += 2 * count
            cells += count
        bes = []
        for _b in range(n_be):
            n = struct.unpack_from("<I", buf, pos)[0]
            bes.append(buf[pos + 4:pos + 4 + n])
            pos += 4 + n
        chunks[(cx, cz)] = (sections, bes)
    if pos != len(buf) or cells != manifest["cells_changed"] or len(chunks) != manifest["chunks"]:
        sys.exit("patch.bin and manifest.json do not belong together")
    return manifest, chunks


def cells_of(mask):
    if mask is None:
        return range(4096)
    return [i for i in range(4096) if mask[i >> 3] >> (i & 7) & 1]


# -------------------------------------------------------------------------------------------------------- chunks
def air_section(y, biome):
    return {b"Y": (1, y),
            b"block_states": (10, {b"palette": (9, (10, [state_tag("minecraft:air")]))}),
            b"biomes": (10, {b"palette": (9, (8, [biome.encode("utf-8")]))})}


def new_chunk(cx, cz, manifest):
    lo, hi = manifest["min_section"], manifest["max_section"]
    return {
        b"DataVersion": (3, manifest["data_version"]),
        b"xPos": (3, cx), b"yPos": (3, lo), b"zPos": (3, cz),
        b"Status": (8, b"minecraft:full"),
        b"LastUpdate": (4, 0), b"InhabitedTime": (4, 0),
        b"isLightOn": (1, 0),
        b"sections": (9, (10, [air_section(y, manifest["biome"]) for y in range(lo, hi + 1)])),
        b"block_entities": (9, (10, [])),
        b"block_ticks": (9, (10, [])), b"fluid_ticks": (9, (10, [])),
        b"Heightmaps": (10, {}),
        b"structures": (10, {b"References": (10, {}), b"starts": (10, {})}),
    }


def merge(root, cx, cz, sections, bes, manifest, stats, write=True):
    """Lay one chunk's patch into the chunk (root is changed in place when write). Counts into stats."""
    palette = manifest["palette"]
    if root[b"xPos"][1] != cx or root[b"zPos"][1] != cz:
        raise ValueError("chunk %d,%d sits in the slot of %d,%d" % (root[b"xPos"][1], root[b"zPos"][1], cx, cz))
    if root[b"DataVersion"][1] != manifest["data_version"]:
        raise ValueError("chunk %d,%d was saved by another Minecraft version (%d) than the patch was made for (%d)" % (
            cx, cz, root[b"DataVersion"][1], manifest["data_version"]))
    have = root[b"sections"][1][1]
    by_y = {s[b"Y"][1]: s for s in have}
    dropped = set()                                   # cells whose block is another one now: their block entity goes
    for sy, (mask, ids) in sections.items():
        sec = by_y.get(sy)
        if sec is None or b"block_states" not in sec:
            fresh = air_section(sy, manifest["biome"])
            if sec is None:
                have.append(fresh)
                sec = by_y[sy] = fresh
            else:
                sec[b"block_states"] = fresh[b"block_states"]
        keys, idx = unpack(sec)
        tags = list(sec[b"block_states"][1][b"palette"][1][1])
        where = {}
        for i, k in enumerate(keys):
            where.setdefault(k, i)
        same = 0
        for n, i in enumerate(cells_of(mask)):
            want = palette[ids[n]]
            was = keys[idx[i]]
            if was == want:
                same += 1
                continue
            if block_of(was) != block_of(want):
                dropped.add((cx * 16 + (i & 15), sy * 16 + (i >> 8), cz * 16 + (i >> 4 & 15)))
            j = where.get(want)
            if j is None:
                j = where[want] = len(keys)
                keys.append(want)
                tags.append(None)
            idx[i] = j
        stats["cells"] += len(ids)
        stats["same"] += same
        if write and same != len(ids):
            sec[b"block_states"] = (10, pack(keys, idx, tags))
    stats["sections"] += len(sections)
    if not write:
        return
    for s in have:                                    # light goes: the server lights the chunk again on load
        for k in [k for k in s if k not in (b"Y", b"block_states", b"biomes")]:
            del s[k]
    have.sort(key=lambda s: s[b"Y"][1])
    fresh_bes = [nbt_load(raw) for raw in bes]
    taken = {(b[b"x"][1], b[b"y"][1], b[b"z"][1]) for b in fresh_bes}
    kept = []
    for b in (root[b"block_entities"][1][1] if b"block_entities" in root else []):
        at = (b[b"x"][1], b[b"y"][1], b[b"z"][1])
        if at in taken or at in dropped:
            stats["bes_gone"] += 1
        else:
            kept.append(b)
    stats["bes_new"] += len(fresh_bes)
    root[b"block_entities"] = (9, (10, kept + fresh_bes))
    for k in [k for k in root if k.startswith(b"starlight.")]:
        del root[k]
    root[b"isLightOn"] = (1, 0)
    root[b"Heightmaps"] = (10, {})


# ------------------------------------------------------------------------------------------------- region files
def read_region(path):
    """{(lx, lz): (raw, timestamp)}; raw = length prefix + compression byte + data, as stored."""
    out = {}
    with open(path, "rb") as fh:
        data = fh.read()
    if len(data) < 2 * SECTOR:
        return out
    for i in range(1024):
        loc = struct.unpack(">I", data[4 * i:4 * i + 4])[0]
        off, count = loc >> 8, loc & 0xFF
        if off == 0 or count == 0:
            continue
        start = off * SECTOR
        if start + 5 > len(data):
            continue
        length = struct.unpack(">I", data[start:start + 4])[0]
        if length == 0 or start + 4 + length > len(data):
            continue
        stamp = struct.unpack(">I", data[SECTOR + 4 * i:SECTOR + 4 * i + 4])[0]
        out[(i % 32, i // 32)] = (data[start:start + 4 + length], stamp)
    return out


def chunk_data(raw):
    kind = raw[4]
    body = raw[5:]
    if kind == 2:
        return zlib.decompress(body)
    if kind == 1:
        return gzip.decompress(body)
    if kind == 3:
        return bytes(body)
    raise ValueError("a chunk is stored with compression type %d, which this script cannot read" % kind)


def chunk_raw(data):
    comp = zlib.compress(data, 6)
    return struct.pack(">IB", len(comp) + 1, 2) + comp


def like(path, ref):
    """Give path the owner and mode of ref (a file it replaces, or the folder it is new in)."""
    try:
        st = os.stat(ref)
    except OSError:
        return
    if os.path.isdir(ref) and not os.path.isdir(path):
        mode = st.st_mode & 0o666
    else:
        mode = st.st_mode & 0o7777
    try:
        os.chmod(path, mode)
    except OSError:
        pass
    if hasattr(os, "chown"):
        try:
            os.chown(path, st.st_uid, st.st_gid)
        except OSError:
            pass


def write_region(path, chunks):
    locations = bytearray(SECTOR)
    stamps = bytearray(SECTOR)
    body = bytearray()
    sector = 2
    for (lx, lz), (raw, stamp) in sorted(chunks.items(), key=lambda kv: (kv[0][1], kv[0][0])):
        count = (len(raw) + SECTOR - 1) // SECTOR
        if count > 255:
            raise ValueError("chunk %d,%d of %s is too large for a region file" % (lx, lz, path))
        i = 4 * (lx + lz * 32)
        locations[i:i + 4] = struct.pack(">I", (sector << 8) | count)
        stamps[i:i + 4] = struct.pack(">I", stamp)
        body += raw + b"\x00" * (count * SECTOR - len(raw))
        sector += count
    tmp = path + ".swap-tmp"
    with open(tmp, "wb") as fh:
        fh.write(locations)
        fh.write(stamps)
        fh.write(body)
    like(tmp, path if os.path.isfile(path) else os.path.dirname(path))
    os.replace(tmp, path)


def server_running(world):
    """Best effort: is a java process running that was started in the folder above this world?"""
    home = os.path.realpath(os.path.join(world, os.pardir))
    try:
        for pid in os.listdir("/proc"):
            if not pid.isdigit():
                continue
            try:
                cwd = os.path.realpath(os.readlink("/proc/%s/cwd" % pid))
                with open("/proc/%s/cmdline" % pid, "rb") as fh:
                    cmd = fh.read()
            except OSError:
                continue
            if cwd == home and b"java" in cmd:
                return True
    except OSError:
        pass
    return False


def keep(backup, world, rel, log):
    """Copy world/rel into the backup once (or note that it did not exist)."""
    src, dst = os.path.join(world, rel), os.path.join(backup, rel)
    state = os.path.join(backup, "swap-backup.json")
    known = json.load(open(state)) if os.path.isfile(state) else {"files": {}}
    if rel in known["files"]:
        return
    os.makedirs(os.path.dirname(dst) or backup, exist_ok=True)
    if os.path.isfile(src):
        shutil.copy2(src, dst)
        known["files"][rel] = "copied"
    else:
        known["files"][rel] = "new"
    with open(state, "w") as fh:
        json.dump(known, fh, indent=1)
    log("backup " + rel + " (" + known["files"][rel] + ")")


def rollback(world, backup):
    state = os.path.join(backup, "swap-backup.json")
    if not os.path.isfile(state):
        sys.exit("no swap-backup.json in " + backup)
    known = json.load(open(state))
    for rel, how in known["files"].items():
        dst = os.path.join(world, rel)
        if how == "copied":
            ref = dst if os.path.isfile(dst) else os.path.dirname(dst)
            tmp = dst + ".swap-tmp"
            shutil.copy2(os.path.join(backup, rel), tmp)
            like(tmp, ref)
            os.replace(tmp, dst)
            print("restored", rel)
        elif how == "new" and os.path.isfile(dst):
            os.remove(dst)
            print("removed", rel)
    print("rolled back", len(known["files"]), "files")


# --------------------------------------------------------------------------------------------------------- main
def by_region(chunks):
    out = {}
    for (cx, cz) in chunks:
        out.setdefault((cx >> 5, cz >> 5), []).append((cx, cz))
    return out


def run(world, stage, backup, apply, log):
    """The merge, region by region. Nothing is written before every region merged cleanly."""
    manifest, chunks = read_patch(stage)
    stats = dict(cells=0, same=0, sections=0, bes_gone=0, bes_new=0, made=0, unfinished=0)
    ready = {}
    for (rx, rz), mine in sorted(by_region(chunks).items()):
        name = "r.%d.%d.mca" % (rx, rz)
        path = os.path.join(world, "region", name)
        live = read_region(path) if os.path.isfile(path) else {}
        now = int(time.time())
        for (cx, cz) in sorted(mine):
            slot = (cx & 31, cz & 31)
            root = nbt_load(chunk_data(live[slot][0])) if slot in live else None
            if root is not None and root.get(b"Status", (8, b""))[1] != b"minecraft:full":
                stats["unfinished"] += 1                  # a chunk the server never finished: nobody has seen it
                root = None
            if root is None:
                root = new_chunk(cx, cz, manifest)
                stats["made"] += 1
            sections, bes = chunks[(cx, cz)]
            merge(root, cx, cz, sections, bes, manifest, stats)
            live[slot] = (chunk_raw(nbt_dump(root)), now)
        ready[name] = (path, live, len(mine))
        log("region/%s: %d chunks patched, %d chunks in the file" % (name, len(mine), len(live)))
    log("%d chunks, %d sections, %d cells; %d cells were already as the patch wants them" % (
        len(chunks), stats["sections"], stats["cells"], stats["same"]))
    log("%d chunks made new (%d of them stood unfinished in the file); block entities: %d dropped, %d brought" % (
        stats["made"], stats["unfinished"], stats["bes_gone"], stats["bes_new"]))
    if not apply:
        return stats
    os.makedirs(os.path.join(world, "region"), exist_ok=True)
    for name, (path, live, _n) in ready.items():
        keep(backup, world, os.path.join("region", name), log)
        write_region(path, live)
    for (rx, rz), mine in sorted(by_region(chunks).items()):
        name = "r.%d.%d.mca" % (rx, rz)
        path = os.path.join(world, "poi", name)
        if not os.path.isfile(path):
            continue
        poi = read_region(path)
        gone = [(cx & 31, cz & 31) for (cx, cz) in mine if (cx & 31, cz & 31) in poi]
        log("poi/%s: %d of %d chunk entries dropped" % (name, len(gone), len(poi)))
        if gone:
            keep(backup, world, os.path.join("poi", name), log)
            for k in gone:
                del poi[k]
            write_region(path, poi)
    return stats


def check(world, stage, log):
    """Read the world from disk: how many of the patch's cells hold the patch's state?"""
    manifest, chunks = read_patch(stage)
    stats = dict(cells=0, same=0, sections=0, bes_gone=0, bes_new=0)
    missing = 0
    for (rx, rz), mine in sorted(by_region(chunks).items()):
        path = os.path.join(world, "region", "r.%d.%d.mca" % (rx, rz))
        live = read_region(path) if os.path.isfile(path) else {}
        for (cx, cz) in sorted(mine):
            slot = (cx & 31, cz & 31)
            if slot not in live:
                missing += 1
                stats["cells"] += sum(len(ids) for _m, ids in chunks[(cx, cz)][0].values())
                continue
            merge(nbt_load(chunk_data(live[slot][0])), cx, cz, chunks[(cx, cz)][0], [], manifest, stats, write=False)
    log("PROOF exile swap: %d of %d cells in place (%d chunks, %d not in the world)" % (
        stats["same"], stats["cells"], len(chunks), missing))
    return stats["same"] == stats["cells"]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--world", required=True)
    ap.add_argument("--stage")
    ap.add_argument("--backup")
    ap.add_argument("--apply", action="store_true")
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--rollback", action="store_true")
    ap.add_argument("--even-if-running", action="store_true")
    a = ap.parse_args()
    if not os.path.isdir(os.path.join(a.world, "region")):
        sys.exit("not a world folder (no region folder): " + a.world)
    if (a.apply or a.rollback) and server_running(a.world) and not a.even_if_running:
        sys.exit("a server seems to be running on this world: stop it first")

    def log(msg):
        print(msg, flush=True)
    if a.rollback:
        if not a.backup:
            sys.exit("--backup is needed")
        rollback(a.world, a.backup)
        return
    if not a.stage:
        sys.exit("--stage is needed")
    if a.check:
        sys.exit(0 if check(a.world, a.stage, log) else 1)
    if a.apply and not a.backup:
        sys.exit("--backup is needed")
    run(a.world, a.stage, a.backup, a.apply, log)
    if not a.apply:
        print("dry run: nothing was changed (add --apply)")
        return
    if not check(a.world, a.stage, log):
        sys.exit("the world on disk does not hold the patch: roll back (--rollback) and look at it")
    print("APPLIED")


if __name__ == "__main__":
    main()
