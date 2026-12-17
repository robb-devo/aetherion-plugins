#!/usr/bin/env python3
"""The live config of round forageisle on mmo-r (the new Foraging Isle): five files, patched, nothing else changes.

  python3 cfg.py plan    <server dir>               what would change (reads only); exit 1 on a "!!" line
  python3 cfg.py apply   <server dir> <backup dir>  the live files into <backup dir>/cfg once, then the patches
  python3 cfg.py restore <server dir> <backup dir>  the files from <backup dir>/cfg back (server stopped)
  python3 cfg.py back    <server dir> <backup dir>  by hand, later: what the round set goes back to what it was, in
                                                    the files as they are now (server stopped)

  plugins/AetherionForaging/config.yml       cfg/foraging.patch.yml   the return pad, the isle's box, the rite
                                                                      table, Miss Canopy's post (deep patch)
                                             cfg/foraging-layout.yml  isle-layout: gates, floors, the lift, the Old
                                                                      Heart's box (a new top-level block, added whole)
  plugins/AetherionForaging/forage-isle.yml  cfg/forage-isle.yml      version, landmarks, updrafts and cast: these
                                                                      four sections swapped whole (the old isle's
                                                                      places must go, not only the new ones come);
                                                                      enabled, tuning, events, critters stay
  plugins/AetherionHub/config.yml            cfg/hub.patch.yml        the forage_isle spawn and both pads (deep)
  plugins/AetherionQuests/npcs.yml           cfg/npcs.patch.yml       canopy_clerk (Hollis Frost) at the Lodge (deep)
  plugins/AetherionItems/pet-habitats.yml    cfg/pet-habitats.patch.yml  the isle's strict areas and zones, added
                                                                      beside the main island's (deep, new keys)

deep_patch.py does the deep patches leaf by leaf (comments, order and every other key stay). A deep patch may only
set values under maps the live file has already; only the pet habitats add keys, and only under strict-areas and
zones. The block and the sections are cut by their top-level key (with the comment lines right above it), as
AetherionMining/tools/isle/apply_config.py does. Anything else is "!!" and nothing is written. Standard library only
(PyYAML, when the host has it, proves each result: the live file plus exactly the round's change).
"""
import importlib.util
import os
import re
import shutil
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location("deep_patch", os.path.join(HERE, "deep_patch.py"))
DP = importlib.util.module_from_spec(spec)
spec.loader.exec_module(DP)
TMP = ".forageisle-tmp"

# (plugin folder, file, [steps]); a step is
#   ("deep",  patch file, maps that must exist, where keys may be added)
#   ("block", block file, its top-level key)        added whole when the live file lacks the key
#   ("swap",  file, [top-level keys], keys the live file must have)
TABLE = (
    ("AetherionForaging", "config.yml", [
        ("deep", "foraging.patch.yml",
         [("forage-isle",), ("forage-isle", "return-platform"), ("forage-isle", "light"), ("rituals", "grove"),
          ("isle-guide",)], ()),
        ("block", "foraging-layout.yml", "isle-layout"),
    ]),
    ("AetherionForaging", "forage-isle.yml", [
        ("swap", "forage-isle.yml", ["version", "landmarks", "updrafts", "cast"], ["landmarks", "cast"]),
    ]),
    ("AetherionHub", "config.yml", [
        ("deep", "hub.patch.yml",
         [("spawns", "forage_isle"), ("island-pads", "pads", "origin_to_forage"),
          ("island-pads", "pads", "forage_to_origin")], ()),
    ]),
    ("AetherionQuests", "npcs.yml", [
        ("deep", "npcs.patch.yml", [("npcs", "canopy_clerk")], ()),
    ]),
    ("AetherionItems", "pet-habitats.yml", [
        ("deep", "pet-habitats.patch.yml", [("strict-areas",), ("zones",)], (("strict-areas",), ("zones",))),
    ]),
)

KEY = re.compile(r"^([A-Za-z0-9_-]+):")


def read(path):
    raw = open(path, encoding="utf-8", newline="").read()
    return raw, raw.replace("\r\n", "\n")


def cfg_text(name):
    return open(os.path.join(HERE, "cfg", name), encoding="utf-8").read().replace("\r\n", "\n")


def prefixes(text):
    out = set()
    for path, _ in DP.read_leaves(text):
        for k in range(1, len(path)):
            out.add(path[:k])
    return out


def blocks(lines):
    """[(key or None, [lines])]: loose head lines, then one block per top-level key (from the comment lines right
    above it to the next block's comment lines)."""
    starts = []
    for i, line in enumerate(lines):
        m = KEY.match(line)
        if m:
            j = i
            while j > 0 and lines[j - 1].startswith("#"):
                j -= 1
            starts.append((j, m.group(1)))
    out = []
    if not starts or starts[0][0] > 0:
        out.append((None, lines[:starts[0][0]] if starts else lines))
    for n, (j, key) in enumerate(starts):
        end = starts[n + 1][0] if n + 1 < len(starts) else len(lines)
        out.append((key, lines[j:end]))
    return out


def top_keys(text):
    return [k for k, _ in blocks(text.split("\n")) if k]


def swap(text, new_text, keys):
    """text with the top-level sections in keys swapped for new_text's (a key text lacks is added at the end)."""
    new = {k: body for k, body in blocks(new_text.split("\n")) if k in keys}
    lines = text.split("\n")
    tail = ""
    if lines and lines[-1] == "":
        lines.pop()
        tail = "\n"
    out, seen = [], set()
    for key, body in blocks(lines):
        if key in new:
            keep = []
            while body and not body[-1].strip():
                keep.append(body.pop())
            fresh = list(new[key])
            while fresh and not fresh[-1].strip():
                fresh.pop()
            out.extend(fresh + keep)
            seen.add(key)
        else:
            out.extend(body)
    for key in keys:
        if key in new and key not in seen:
            if out and out[-1].strip():
                out.append("")
            out.extend(new[key])
    while out and not out[-1].strip():
        out.pop()
    return "\n".join(out) + tail


def drop(text, key):
    lines = text.split("\n")
    tail = ""
    if lines and lines[-1] == "":
        lines.pop()
        tail = "\n"
    out = []
    for k, body in blocks(lines):
        if k != key:
            out.extend(body)
    while out and not out[-1].strip():
        out.pop()
    return "\n".join(out) + tail


def drop_child(text, top, key):
    """text without the block of top-level key `top`'s child `key` (nothing changes when there is none)."""
    lines = text.split("\n")
    i, _ = DP.find(lines, 0, len(lines), 0, top)
    if i is None:
        return text
    end = DP.block_end(lines, i)
    j, _ = DP.find(lines, i + 1, end, DP.child_indent(lines, i, end), key)
    if j is None:
        return text
    del lines[j:DP.block_end(lines, j)]
    return "\n".join(lines)


def add_block(text, block_text):
    body = block_text.rstrip("\n").split("\n")
    out = text.rstrip("\n")
    return out + "\n\n" + "\n".join(body) + "\n"


def yaml_mod():
    try:
        import yaml
        return yaml
    except ImportError:
        return None


def plan_one(server, row):
    """(lines, bad, after text or None, crlf) for one file."""
    plugin, name, steps = row
    target = os.path.join(server, "plugins", plugin, name)
    label = "%s/%s" % (plugin, name)
    if not os.path.isfile(target):
        return ["!! %s: not in this server" % label], 1, None, False
    raw, before = read(target)
    text = before
    lines, bad = [], 0
    yaml = yaml_mod()
    want = yaml.safe_load(before) if yaml else None
    want = want if isinstance(want, dict) else {}
    for step in steps:
        kind = step[0]
        if kind == "deep":
            _, patch, must, may_add = step
            have = prefixes(text)
            for m in must:
                if m not in have:
                    lines.append("!! %s has no %s - look first" % (label, ".".join(m)))
                    bad += 1
            patch_text = cfg_text(patch)
            leaves = DP.read_patch(patch_text)
            try:
                text, log = DP.patch(text, leaves)
            except SystemExit as e:
                return lines + ["!! %s: %s" % (label, e)], bad + 1, None, False
            sets, added = 0, {}
            for what, path, value in log:
                if what == "add":
                    if not any(path[:len(p)] == p for p in may_add):
                        lines.append("!! %s: %s is not in the live file (the patch would add it)" % (label, ".".join(path)))
                        bad += 1
                    added.setdefault(".".join(path[:2]), 0)
                    added[".".join(path[:2])] += 1
                else:
                    sets += 1
                    lines.append("%s set %s: %s" % (label, ".".join(path), value))
            if added:
                tops = {}
                for k, n in added.items():
                    head = k.split(".")[0]
                    tops.setdefault(head, [0, 0])
                    tops[head][0] += 1
                    tops[head][1] += n
                for head, (keys, n) in sorted(tops.items()):
                    lines.append("%s add under %s: %d new keys (%d leaves)" % (label, head, keys, n))
            lines.append("%s: %d leaves in %s, %d set, %d added, %d already right" % (
                label, len(leaves), patch, sets, sum(added.values()), len(leaves) - sets - sum(added.values())))
            if yaml is not None:
                want = DP.merged(want, yaml.safe_load(patch_text) or {})
        elif kind == "block":
            _, block, key = step
            block_text = cfg_text(block)
            if key in top_keys(text):
                if yaml is not None and (yaml.safe_load(text) or {}).get(key) == (yaml.safe_load(block_text) or {}).get(key):
                    lines.append("%s: %s already right" % (label, key))
                else:
                    lines.append("!! %s has a %s block already, not the round's - look first" % (label, key))
                    bad += 1
            else:
                text = add_block(text, block_text)
                lines.append("%s add the %s block (%s, %d lines)" % (label, key, block,
                                                                       len(block_text.rstrip("\n").split("\n"))))
            if yaml is not None:
                want = dict(want)
                want[key] = (yaml.safe_load(block_text) or {}).get(key)
        elif kind == "swap":
            _, new_file, keys, must = step
            have = top_keys(text)
            for m in must:
                if m not in have:
                    lines.append("!! %s has no %s - look first" % (label, m))
                    bad += 1
            new_text = cfg_text(new_file)
            new_keys = top_keys(new_text)
            for k in keys:
                if k not in new_keys:
                    lines.append("!! cfg/%s has no %s" % (new_file, k))
                    bad += 1
            old_text = text
            text = swap(text, new_text, keys)
            if yaml is not None:
                newy = yaml.safe_load(new_text) or {}
                oldy = yaml.safe_load(old_text) or {}
                for k in keys:
                    a, b = oldy.get(k), newy.get(k)
                    if a == b:
                        lines.append("%s %s: already right" % (label, k))
                    elif isinstance(a, dict) and isinstance(b, dict):
                        lines.append("%s swap %s: %d entries out (%s), %d in, %d kept by id" % (
                            label, k, len(set(a) - set(b)), ", ".join(sorted(set(a) - set(b)))[:120],
                            len(set(b) - set(a)), len(set(a) & set(b))))
                    else:
                        lines.append("%s swap %s: %s -> %s" % (label, k, a, b))
                want = dict(want)
                for k in keys:
                    want[k] = newy.get(k)
            else:
                lines.append("%s swap %s (no PyYAML: not proved)" % (label, ", ".join(keys)))
    if yaml is not None and yaml.safe_load(text) != want:
        lines.append("!! %s: the patched file is not the live file + the round's change" % label)
        bad += 1
    return lines, bad, text, "\r\n" in raw


def plan(server):
    bad = 0
    for row in TABLE:
        lines, b, _, _ = plan_one(server, row)
        print("\n".join(lines))
        bad += b
    return bad


def write_like(target, text, crlf):
    st = os.stat(target)
    tmp = target + TMP
    with open(tmp, "w", encoding="utf-8", newline="") as fh:
        fh.write(text.replace("\n", "\r\n") if crlf else text)
    try:
        os.chown(tmp, st.st_uid, st.st_gid)
    except OSError:
        pass
    os.chmod(tmp, st.st_mode & 0o7777)
    os.replace(tmp, target)


def files():
    seen = []
    for plugin, name, _ in TABLE:
        if (plugin, name) not in seen:
            seen.append((plugin, name))
    return seen


def apply(server, backup):
    bad = plan(server)
    if bad:
        print("!! cfg: nothing written")
        return 1
    root = os.path.join(backup, "cfg")
    taken = os.path.join(root, ".taken")
    if not os.path.exists(taken):
        for plugin, name in files():
            os.makedirs(os.path.join(root, plugin), exist_ok=True)
            shutil.copy2(os.path.join(server, "plugins", plugin, name), os.path.join(root, plugin, name))
        open(taken, "w").write("taken\n")
    for row in TABLE:
        plugin, name = row[0], row[1]
        _, _, after, crlf = plan_one(server, row)
        target = os.path.join(server, "plugins", plugin, name)
        if after is not None and after != read(target)[1]:
            write_like(target, after, crlf)
    print("cfg: %d files patched, the live ones in %s" % (len(files()), root))
    return 0


def restore(server, backup):
    root = os.path.join(backup, "cfg")
    if not os.path.exists(os.path.join(root, ".taken")):
        print("cfg: no backup (nothing was patched)")
        return 0
    n = 0
    for plugin, name in files():
        src = os.path.join(root, plugin, name)
        if os.path.isfile(src):
            dst = os.path.join(server, "plugins", plugin, name)
            tmp = dst + TMP
            shutil.copy2(src, tmp)
            os.replace(tmp, dst)
            n += 1
    print("cfg: %d files back as they were before the round" % n)
    return 0


def back(server, backup):
    """restore (go.sh) puts the whole files back right after the round; rollback.sh runs later, when the plugins have
    written the files since: there the deep patches' leaves get the values they had before the round, the entries the
    round added go (the isle's strict areas and zones), the isle-layout block goes, and forage-isle.yml's four
    sections are the old ones again."""
    root = os.path.join(backup, "cfg")
    if not os.path.exists(os.path.join(root, ".taken")):
        print("cfg: no backup (nothing was patched)")
        return 0
    bad = 0
    for plugin, name, steps in TABLE:
        src = os.path.join(root, plugin, name)
        target = os.path.join(server, "plugins", plugin, name)
        label = "%s/%s" % (plugin, name)
        if not (os.path.isfile(src) and os.path.isfile(target)):
            print("!! cfg back %s: the live file or its backup is missing - left alone" % label)
            bad += 1
            continue
        old_text = read(src)[1]
        raw, now = read(target)
        text = now
        notes = []
        try:
            for step in steps:
                if step[0] == "deep":
                    old = dict(DP.read_leaves(old_text))
                    leaves = DP.read_patch(cfg_text(step[1]))
                    rev = [(path, old[path]) for path, _ in leaves if path in old]
                    text, log = DP.patch(text, rev)
                    gone = 0
                    had = prefixes(old_text)
                    for top, key in sorted({path[:2] for path, _ in leaves if len(path) > 2 and path[:2] not in had
                                            and any(path[:len(p)] == p for p in step[3])}):
                        cut = drop_child(text, top, key)
                        gone += cut != text
                        text = cut
                    notes.append("%d of %d leaves set to their value from before the round%s" % (
                        len(log), len(rev), ", %d entries the round added gone" % gone if gone else ""))
                elif step[0] == "block":
                    if step[2] in top_keys(old_text):
                        notes.append("%s was there before the round: stays" % step[2])
                    elif step[2] in top_keys(text):
                        text = drop(text, step[2])
                        notes.append("the %s block gone" % step[2])
                elif step[0] == "swap":
                    keys = [k for k in step[2] if k in top_keys(old_text)]
                    text = swap(text, old_text, keys)
                    notes.append("%s as before the round" % ", ".join(keys))
        except SystemExit as e:
            print("!! cfg back %s: %s - left alone" % (label, e))
            bad += 1
            continue
        if text != now:
            write_like(target, text, "\r\n" in raw)
        print("cfg back %s: %s" % (label, "; ".join(notes)))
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
