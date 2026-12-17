#!/usr/bin/env python3
"""The live config values of round islepolish on mmo-r: four deep patches, nothing else in the files changes.

  python3 cfg.py plan    <server dir>               what would change (reads only); exit 1 on a "!!" line
  python3 cfg.py apply   <server dir> <backup dir>  the live files into <backup dir>/cfg once, then the patches
  python3 cfg.py restore <server dir> <backup dir>  the files from <backup dir>/cfg back (server stopped)
  python3 cfg.py back    <server dir> <backup dir>  by hand, later: only the leaves the round set get their old
                                                    values back, in the files as they are now (server stopped)

  plugins/AetherionQuests/npcs.yml       cfg/npcs.patch.yml          the five NPCs the polished capital moves
  plugins/AetherionItems/areas.yml       cfg/areas.patch.yml         the Shabby Mine's zone, down with the mine
  plugins/AetherionItems/pet-habitats.yml  cfg/pet-habitats.patch.yml  five zones' centre height
  plugins/AetherionMining/config.yml     cfg/mining.patch.yml        the Shabby Mine's crew (new keys)

deep_patch.py does the work leaf by leaf (comments, order and every other key stay). A patch may only set values
under maps the live file has already (an NPC id, a zone id); only the Mining patch adds keys, and only under
mine-scenes.crew and mine-scenes.crew-run, inside a mine-scenes block the live file has. Anything else is "!!" and
nothing is written. Standard library only (PyYAML, when the host has it, proves each result once more).
"""
import importlib.util
import os
import shutil
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location("deep_patch", os.path.join(HERE, "deep_patch.py"))
DP = importlib.util.module_from_spec(spec)
spec.loader.exec_module(DP)

# (plugin folder, file, patch, maps that must exist, where keys may be added)
TABLE = (
    ("AetherionQuests", "npcs.yml", "npcs.patch.yml",
     [("npcs", n) for n in ("liquidator", "isle_clerk", "auction_house", "fence", "bench_cynic")], ()),
    ("AetherionItems", "areas.yml", "areas.patch.yml",
     [("zones", "620db057-2aaa-5a72-bdfc-2a25f43bc7e8")], ()),
    ("AetherionItems", "pet-habitats.yml", "pet-habitats.patch.yml",
     [("zones", z) for z in ("c5ffe58e-9a19-5068-9f16-9736b8a689a3", "a9b671e9-d301-5af1-be4f-ac8dd3969ea4",
                             "ed4b5f53-b7dc-567f-ac94-b514c54cdbf6", "aac444aa-5ce5-55f0-91ed-b28c72e4c88e",
                             "08890702-e858-57c2-911b-64f65d525e91")], ()),
    ("AetherionMining", "config.yml", "mining.patch.yml",
     [("mine-scenes",)], (("mine-scenes", "crew"), ("mine-scenes", "crew-run"))),
)


def read(path):
    raw = open(path, encoding="utf-8", newline="").read()
    return raw, raw.replace("\r\n", "\n")


def prefixes(text):
    out = set()
    for path, _ in DP.read_leaves(text):
        for k in range(1, len(path)):
            out.add(path[:k])
    return out


def proved(before, after, patch_text):
    try:
        import yaml
    except ImportError:
        return True
    want = DP.merged(yaml.safe_load(before) or {}, yaml.safe_load(patch_text) or {})
    return yaml.safe_load(after) == want


def plan_one(server, row):
    """(lines, bad, after text or None, crlf) for one file."""
    plugin, name, patch, must, may_add = row
    target = os.path.join(server, "plugins", plugin, name)
    lines, bad = [], 0
    if not os.path.isfile(target):
        return ["!! %s/%s: not in this server" % (plugin, name)], 1, None, False
    raw, before = read(target)
    have = prefixes(before)
    for m in must:
        if m not in have:
            lines.append("!! %s/%s has no %s - look first" % (plugin, name, ".".join(m)))
            bad += 1
    patch_text = open(os.path.join(HERE, "cfg", patch), encoding="utf-8").read()
    leaves = DP.read_patch(patch_text)
    try:
        after, log = DP.patch(before, leaves)
    except SystemExit as e:
        return lines + ["!! %s/%s: %s" % (plugin, name, e)], bad + 1, None, False
    sets = adds = 0
    for kind, path, what in log:
        if kind == "add":
            adds += 1
            if not any(path[:len(p)] == p for p in may_add):
                lines.append("!! %s/%s: %s is not in the live file (the patch would add it)" % (plugin, name, ".".join(path)))
                bad += 1
            else:
                lines.append("%s/%s add %s: %s" % (plugin, name, ".".join(path), what))
        else:
            sets += 1
            lines.append("%s/%s set %s: %s" % (plugin, name, ".".join(path), what))
    if not proved(before, after, patch_text):
        lines.append("!! %s/%s: the patched file is not the live file + the patch" % (plugin, name))
        bad += 1
    lines.append("%s/%s: %d leaves in the patch, %d set, %d added, %d already right" % (
        plugin, name, len(leaves), sets, adds, len(leaves) - sets - adds))
    return lines, bad, after, "\r\n" in raw


def plan(server):
    bad = 0
    for row in TABLE:
        lines, b, _, _ = plan_one(server, row)
        print("\n".join(lines))
        bad += b
    return bad


def apply(server, backup):
    bad = plan(server)
    if bad:
        print("!! cfg: nothing written")
        return 1
    root = os.path.join(backup, "cfg")
    taken = os.path.join(root, ".taken")
    if not os.path.exists(taken):
        for plugin, name, _, _, _ in TABLE:
            os.makedirs(os.path.join(root, plugin), exist_ok=True)
            shutil.copy2(os.path.join(server, "plugins", plugin, name), os.path.join(root, plugin, name))
        open(taken, "w").write("taken\n")
    for row in TABLE:
        plugin, name = row[0], row[1]
        target = os.path.join(server, "plugins", plugin, name)
        _, _, after, crlf = plan_one(server, row)
        st = os.stat(target)
        tmp = target + ".islepolish-tmp"
        with open(tmp, "w", encoding="utf-8", newline="") as fh:
            fh.write(after.replace("\n", "\r\n") if crlf else after)
        try:
            os.chown(tmp, st.st_uid, st.st_gid)
        except OSError:
            pass
        os.chmod(tmp, st.st_mode & 0o7777)
        os.replace(tmp, target)
    print("cfg: %d files patched, the live ones in %s" % (len(TABLE), root))
    return 0


def restore(server, backup):
    root = os.path.join(backup, "cfg")
    if not os.path.exists(os.path.join(root, ".taken")):
        print("cfg: no backup (nothing was patched)")
        return 0
    n = 0
    for plugin, name, _, _, _ in TABLE:
        src = os.path.join(root, plugin, name)
        if os.path.isfile(src):
            dst = os.path.join(server, "plugins", plugin, name)
            tmp = dst + ".islepolish-tmp"
            shutil.copy2(src, tmp)
            os.replace(tmp, dst)
            n += 1
    print("cfg: %d files back as they were before the round" % n)
    return 0


def write_like(target, text, crlf):
    st = os.stat(target)
    tmp = target + ".islepolish-tmp"
    with open(tmp, "w", encoding="utf-8", newline="") as fh:
        fh.write(text.replace("\n", "\r\n") if crlf else text)
    try:
        os.chown(tmp, st.st_uid, st.st_gid)
    except OSError:
        pass
    os.chmod(tmp, st.st_mode & 0o7777)
    os.replace(tmp, target)


def back(server, backup):
    """restore (go.sh) puts the whole files back right after the round; rollback.sh runs later, when the files may
    have changed in the game since: there only the leaves this round set get the values they had before it. Keys the
    round added (the Shabby Mine's crew) stay: the old Mining code reads only its own crew's keys."""
    root = os.path.join(backup, "cfg")
    if not os.path.exists(os.path.join(root, ".taken")):
        print("cfg: no backup (nothing was patched)")
        return 0
    bad = 0
    for plugin, name, patch, _, _ in TABLE:
        src = os.path.join(root, plugin, name)
        target = os.path.join(server, "plugins", plugin, name)
        if not (os.path.isfile(src) and os.path.isfile(target)):
            print("!! cfg back %s/%s: the live file or its backup is missing - left alone" % (plugin, name))
            bad += 1
            continue
        old = dict(DP.read_leaves(read(src)[1]))
        leaves = DP.read_patch(open(os.path.join(HERE, "cfg", patch), encoding="utf-8").read())
        rev = [(path, old[path]) for path, _ in leaves if path in old]
        raw, now = read(target)
        try:
            after, log = DP.patch(now, rev)
        except SystemExit as e:
            print("!! cfg back %s/%s: %s - left alone" % (plugin, name, e))
            bad += 1
            continue
        if after != now:
            write_like(target, after, "\r\n" in raw)
        print("cfg back %s/%s: %d of %d leaves set to their value from before the round, %d keys the round added "
              "stay" % (plugin, name, len(log), len(rev), len(leaves) - len(rev)))
    return 1 if bad else 0


def main(argv):
    if len(argv) == 2 and argv[0] == "plan":
        return 1 if plan(argv[1]) else 0
    if len(argv) == 3 and argv[0] == "apply":
        return apply(argv[1], argv[2])
    if len(argv) == 3 and argv[0] == "restore":
        return restore(argv[1], argv[2])
    if len(argv) == 3 and argv[0] == "back":
        return back(argv[1], argv[2])
    print(__doc__)
    return 2


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
