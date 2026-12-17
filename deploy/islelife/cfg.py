#!/usr/bin/env python3
"""The live config values of round islelife on mmo-r: one deep patch and one list row, nothing else in the files changes.

  python3 cfg.py plan    <server dir>               what would change (reads only); exit 1 on a "!!" line
  python3 cfg.py apply   <server dir> <backup dir>  the live files into <backup dir>/cfg once, then the changes
  python3 cfg.py restore <server dir> <backup dir>  the files from <backup dir>/cfg back (server stopped)
  python3 cfg.py back    <server dir> <backup dir>  by hand, later: only what the round set gets its old value back,
                                                    in the files as they are now (server stopped)

  plugins/AetherionQuests/npcs.yml           cfg/npcs.patch.yml   the 21 quest NPCs who move into their own building
  plugins/AetherionQuests/merchant-chest.yml the "chests" list    the merchant's sample chest follows him into his
                                                                  hall: row world|-6|65|-296 becomes world|-8|65|-285

deep_patch.py does the npcs.yml work leaf by leaf (comments, order and every other key stay). The patch may only set
values under NPC ids the live file has already; anything else is "!!" and nothing is written. merchant-chest.yml is
the plugin's own save file (MerchantChestService: "chests" is a list of "world|x|y|z"; last-open, unlocked and
claimed are players' records and stay as they are): only the one row changes; a row of the old island that is still
there (world|248|64|-355, rock on the new island) goes with it. When the list has neither the old nor the new row, the
new one is added (NOTE). Standard library only (PyYAML, when the host has it, proves each result once more).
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

MOVED = ("ledger", "quartermaster", "vince", "bookie", "liquidator", "isle_clerk", "trader", "auction_house", "bazaar",
         "gear_trader", "fence", "larder", "booster_tutor", "merchant", "harbourmaster", "rivet", "foreman",
         "ore_ledger", "farmer", "lark", "timber_clerk")
# (plugin folder, file, patch or CHEST, maps that must exist, where keys may be added)
CHEST = ":chest-row"
TABLE = (
    ("AetherionQuests", "npcs.yml", "npcs.patch.yml", [("npcs", n) for n in MOVED], ()),
    ("AetherionQuests", "merchant-chest.yml", CHEST, [], ()),
)
OLD_ROW, NEW_ROW = "world|-6|65|-296", "world|-8|65|-285"
DEAD_ROWS = ("world|248|64|-355",)
TMP = ".islelife-tmp"


def read(path):
    raw = open(path, encoding="utf-8", newline="").read()
    return raw, raw.replace("\r\n", "\n")


def prefixes(text):
    out = set()
    for path, _ in DP.read_leaves(text):
        for k in range(1, len(path)):
            out.add(path[:k])
    return out


# ---- merchant-chest.yml: the "chests" list
KEY = re.compile(r"^chests:\s*(\[\s*\])?\s*(#.*)?$")
ITEM = re.compile(r"^(\s*)-\s+(.*?)\s*$")


def chest_rows(text):
    """(lines, index of the "chests:" line or None, [(line index, row value)], item prefix)"""
    lines = text.split("\n")
    at = next((i for i, l in enumerate(lines) if KEY.match(l)), None)
    rows, pre = [], "- "
    if at is None or KEY.match(lines[at]).group(1):
        return lines, at, rows, pre
    for i in range(at + 1, len(lines)):
        l = lines[i]
        if not l.strip() or l.lstrip().startswith("#"):
            continue
        m = ITEM.match(l)
        if not m:
            break
        if not rows:
            pre = m.group(1) + "- "
        v = m.group(2)
        if len(v) >= 2 and v[0] == v[-1] and v[0] in "'\"":
            v = v[1:-1]
        rows.append((i, v))
    return lines, at, rows, pre


def chest_change(text, give, take):
    """The file with row `give` in the list instead of `take` (and without the dead rows when give is the new row).
    Returns (after, [log lines], note or None)."""
    lines, at, rows, pre = chest_rows(text)
    values = [v for _, v in rows]
    drop = set(DEAD_ROWS) if give == NEW_ROW else set()
    want, log, note = [], [], None
    for v in values:
        if v == take:
            if give not in want and give not in values:
                want.append(give)
            log.append("chests: %s -> %s" % (take, give))
        elif v in drop:
            log.append("chests: %s dropped (a cell of the old island, rock now)" % v)
        elif v not in want:
            want.append(v)
    if give not in want:
        want.append(give)
        if take not in values:
            note = "NOTE chests: neither %s nor %s in the list - %s added" % (take, give, give)
            log.append("chests: %s added" % give)
    if want == values:
        return text, [], None
    block = ["chests:"] + [pre + v for v in want]
    if at is None:
        body = text.rstrip("\n")
        after = (body + "\n" if body else "") + "\n".join(block) + "\n"
    else:
        end = rows[-1][0] + 1 if rows else at + 1
        after = "\n".join(lines[:at] + block + lines[end:])
    return after, log, note


def chest_proved(before, after, give, take):
    try:
        import yaml
    except ImportError:
        return True
    a, b = yaml.safe_load(before) or {}, yaml.safe_load(after) or {}
    if {k: v for k, v in a.items() if k != "chests"} != {k: v for k, v in b.items() if k != "chests"}:
        return False
    old = [str(v) for v in (a.get("chests") or [])]
    new = [str(v) for v in (b.get("chests") or [])]
    drop = set(DEAD_ROWS) if give == NEW_ROW else set()
    return give in new and take not in new and not (drop & set(new)) \
        and set(new) - {give} == set(old) - {take} - drop - {give}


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
    if patch == CHEST:
        after, log, note = chest_change(before, NEW_ROW, OLD_ROW)
        lines += ["%s/%s %s" % (plugin, name, l) for l in log]
        if note:
            lines.append("%s/%s %s" % (plugin, name, note))
        if after != before and not chest_proved(before, after, NEW_ROW, OLD_ROW):
            lines.append("!! %s/%s: the changed file is not the live file with the one row changed" % (plugin, name))
            bad += 1
        lines.append("%s/%s: %s" % (plugin, name, "the row beside the merchant set" if log else "already right"))
        return lines, bad, after, "\r\n" in raw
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
    n = 0
    for row in TABLE:
        plugin, name = row[0], row[1]
        target = os.path.join(server, "plugins", plugin, name)
        _, _, after, crlf = plan_one(server, row)
        if after != read(target)[1]:
            write_like(target, after, crlf)
            n += 1
    print("cfg: %d files changed, the live ones in %s" % (n, root))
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
            tmp = dst + TMP
            shutil.copy2(src, tmp)
            os.replace(tmp, dst)
            n += 1
    print("cfg: %d files back as they were before the round" % n)
    return 0


def back(server, backup):
    """restore (go.sh) puts the whole files back right after the round; rollback.sh runs later, when the files may
    have changed in the game since: there only what this round set gets its value from before it (the NPC leaves of
    the patch; the chest row back to world|-6|65|-296, other rows stay)."""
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
        raw, now = read(target)
        if patch == CHEST:
            had = [v for _, v in chest_rows(read(src)[1])[2]]
            if OLD_ROW not in had:
                print("cfg back %s/%s: the list had no %s before the round - left alone" % (plugin, name, OLD_ROW))
                continue
            after, log, _ = chest_change(now, OLD_ROW, NEW_ROW)
            if after != now:
                write_like(target, after, "\r\n" in raw)
            print("cfg back %s/%s: %s" % (plugin, name, "; ".join(log) or "already as before the round"))
            continue
        old = dict(DP.read_leaves(read(src)[1]))
        leaves = DP.read_patch(open(os.path.join(HERE, "cfg", patch), encoding="utf-8").read())
        rev = [(path, old[path]) for path, _ in leaves if path in old]
        try:
            after, log = DP.patch(now, rev)
        except SystemExit as e:
            print("!! cfg back %s/%s: %s - left alone" % (plugin, name, e))
            bad += 1
            continue
        if after != now:
            write_like(target, after, "\r\n" in raw)
        print("cfg back %s/%s: %d of %d leaves set to their value from before the round" % (
            plugin, name, len(log), len(rev)))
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
