"""Put the staged isle into the live main world, in place. Runs on the server host, with the server stopped.

  python3 swap.py --world <world folder> --stage <stage folder> --backup <backup folder>            (dry run)
  python3 swap.py --world <world folder> --stage <stage folder> --backup <backup folder> --apply
  python3 swap.py --world <world folder> --backup <backup folder> --rollback
  python3 swap.py --world <world folder> --stage <stage folder> --backup <backup folder> --decor-only [--apply]
                                                   (only the props: when the isle's blocks did not change)

What it does, and nothing else:
  region/r.X.Z.mca      the isle's chunks replace the chunks at the same place; every other chunk of the file is
                        carried over byte for byte (the Origin and whatever else shares these region files)
  entities/, poi/       the entries of the isle's chunks are dropped (old item frames, armour stands, displays and
                        points of interest of the old isle would otherwise float in the new one)
  decor.json            the isle's props replace the props inside the isle's block box; other props stay
  datapacks/            the data pack that lowers the world's floor is copied in (--datapack <folder>)

Every file it changes is copied to the backup folder first; --rollback copies them back and removes what was
new. Files it writes keep the owner and mode of the file they replace (new ones take the world folder's); run it
as the server's own user all the same. Standard library only, so it runs on any python3. It refuses to work while the world's session.lock is held
by a running server (best effort: it checks for a server process that names the world's folder).
"""
import argparse
import json
import os
import shutil
import struct
import sys
import time

SECTOR = 4096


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


def like(path, ref):
    """Give path the owner and mode of ref (a file it replaces, or the folder it is new in). The server runs as
    its own user: a file left as root with mode 644 is a file the server cannot save. Best effort on the owner
    (only root may give files away); run the swap as the server's user and there is nothing to give."""
    try:
        st = os.stat(ref)
    except OSError:
        return
    if os.path.isdir(ref) and not os.path.isdir(path):
        mode = st.st_mode & 0o666                       # a new file in a folder: the folder's bits without x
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


def region_of(name):
    _, rx, rz, _ = name.split(".")
    return int(rx), int(rz)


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


def keep(backup, world, rel, log, new_dir=False):
    """Copy world/rel into the backup once (or note that it did not exist; new_dir: a folder that will be made)."""
    src, dst = os.path.join(world, rel), os.path.join(backup, rel)
    state = os.path.join(backup, "swap-backup.json")
    known = json.load(open(state)) if os.path.isfile(state) else {"files": {}}
    if rel in known["files"]:
        return
    os.makedirs(os.path.dirname(dst) or backup, exist_ok=True)
    if new_dir:
        known["files"][rel] = "dir-new"
    elif os.path.isfile(src):
        shutil.copy2(src, dst)
        known["files"][rel] = "copied"
    else:
        known["files"][rel] = "new"
    with open(state, "w") as fh:
        json.dump(known, fh, indent=1)
    log.append("backup " + rel + " (" + known["files"][rel] + ")")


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
        elif how == "dir-new" and os.path.isdir(dst):
            shutil.rmtree(dst)
            print("removed", rel)
    print("rolled back", len(known["files"]), "files")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--world", required=True)
    ap.add_argument("--stage")
    ap.add_argument("--backup", required=True)
    ap.add_argument("--datapack")
    ap.add_argument("--apply", action="store_true")
    ap.add_argument("--rollback", action="store_true")
    ap.add_argument("--even-if-running", action="store_true")
    ap.add_argument("--decor-only", action="store_true")
    a = ap.parse_args()
    if not os.path.isfile(os.path.join(a.world, "level.dat")):
        sys.exit("not a world folder (no level.dat): " + a.world)
    if (a.apply or a.rollback) and server_running(a.world) and not a.even_if_running:
        sys.exit("a server seems to be running on this world: stop it first")
    if a.rollback:
        rollback(a.world, a.backup)
        return
    if not a.stage:
        sys.exit("--stage is needed")
    manifest = json.load(open(os.path.join(a.stage, "manifest.json")))
    (cx1, cx2), (cz1, cz2) = manifest["chunks"]["x"], manifest["chunks"]["z"]
    mine = {(cx, cz) for cx in range(cx1, cx2 + 1) for cz in range(cz1, cz2 + 1)}
    log = []
    now = int(time.time())
    for name in ([] if a.decor_only else manifest["regions"]):
        rx, rz = region_of(name)
        staged = read_region(os.path.join(a.stage, "region", name))
        here = {(rx * 32 + lx, rz * 32 + lz) for (lx, lz) in staged}
        if not here <= mine:
            sys.exit("stage file %s holds chunks outside the manifest" % name)
        live_path = os.path.join(a.world, "region", name)
        live = read_region(live_path) if os.path.isfile(live_path) else {}
        replaced = sum(1 for k in staged if k in live)
        log.append("region/%s: %d chunks in the file, %d replaced, %d added, %d untouched" % (
            name, len(live), replaced, len(staged) - replaced, len(live) - replaced))
        if a.apply:
            keep(a.backup, a.world, os.path.join("region", name), log)
            merged = dict(live)
            for k, (raw, _) in staged.items():
                merged[k] = (raw, now)
            os.makedirs(os.path.dirname(live_path), exist_ok=True)
            write_region(live_path, merged)
        for side in ("entities", "poi"):
            path = os.path.join(a.world, side, name)
            if not os.path.isfile(path):
                continue
            chunks = read_region(path)
            gone = [k for k in chunks if (rx * 32 + k[0], rz * 32 + k[1]) in mine]
            log.append("%s/%s: %d of %d chunk entries dropped" % (side, name, len(gone), len(chunks)))
            if a.apply and gone:
                keep(a.backup, a.world, os.path.join(side, name), log)
                for k in gone:
                    del chunks[k]
                write_region(path, chunks)
    # props: the isle's replace whatever lies inside its box
    (x1, x2), (z1, z2) = manifest["blocks"]["x"], manifest["blocks"]["z"]
    staged_doc = json.load(open(os.path.join(a.stage, "decor.json")))
    fresh = staged_doc["props"]
    decor_path = os.path.join(a.world, "decor.json")
    doc = json.load(open(decor_path)) if os.path.isfile(decor_path) else {}
    old = doc.get("props", [])

    def inside(p):
        return x1 <= p["x"] <= x2 + 1 and z1 <= p["z"] <= z2 + 1
    outside = [p for p in old if not inside(p)]
    log.append("decor.json: %d props kept, %d of the old isle dropped, %d new" % (len(outside), len(old) - len(outside), len(fresh)))
    # seats (Core WorldSeats) go the same way: the isle's replace those inside its box, the others stay
    old_seats = doc.get("seats", [])
    seats = [s for s in old_seats if not inside(s)] + staged_doc.get("seats", [])
    if old_seats or seats:
        log.append("decor.json: %d seats kept, %d of the old isle dropped, %d new" % (
            len(seats) - len(staged_doc.get("seats", [])), len(old_seats) - (len(seats) - len(staged_doc.get("seats", []))),
            len(staged_doc.get("seats", []))))
    if a.apply:
        keep(a.backup, a.world, "decor.json", log)
        tmp = decor_path + ".swap-tmp"
        with open(tmp, "w", encoding="utf-8") as fh:
            out = dict(doc, props=outside + fresh)                         # ropes and whatever else the file holds stay
            if seats:
                out["seats"] = seats
            else:
                out.pop("seats", None)
            json.dump(out, fh, indent=1)
        like(tmp, decor_path if os.path.isfile(decor_path) else a.world)
        os.replace(tmp, decor_path)
    if a.datapack and not a.decor_only:
        name = os.path.basename(os.path.normpath(a.datapack))
        rel = os.path.join("datapacks", name)
        log.append("datapacks/%s: %s" % (name, "already there" if os.path.isdir(os.path.join(a.world, rel)) else "to copy in"))
        if a.apply and not os.path.isdir(os.path.join(a.world, rel)):
            keep(a.backup, a.world, rel, log, new_dir=True)
            shutil.copytree(a.datapack, os.path.join(a.world, rel))
            packs = os.path.join(a.world, "datapacks")
            for root, dirs, files in os.walk(os.path.join(a.world, rel)):
                like(root, packs)
                for f in files:
                    like(os.path.join(root, f), a.world)
    print("\n".join(log))
    print("APPLIED" if a.apply else "dry run: nothing was changed (add --apply)")


if __name__ == "__main__":
    main()
