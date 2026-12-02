#!/usr/bin/env python3
"""The served pack of the Morningbell evening round (2026-12-02, PR #239) against the live one, before the swap.

  python3 pack_check.py <live.zip> <new.zip>

The new pack is built on the PC with build_served_pack.py from the live zip. This round changes three files: the
inventory and the crafting table screens and the finger board model. Those three must have changed, and nothing
else may be new, changed or missing (an overlay copy of one of the three for newer clients is allowed): exit 1 then.
"""
import hashlib
import sys
import zipfile

MUST = (
    "assets/minecraft/textures/gui/container/inventory.png",
    "assets/minecraft/textures/gui/container/crafting_table.png",
    "assets/aetherion/models/item/world/board.json",
)
TAILS = tuple(m.split("/", 1)[1] for m in MUST)          # the same file inside an overlay folder


def sha1(path):
    with open(path, "rb") as f:
        return hashlib.sha1(f.read()).hexdigest()


def entries(path):
    z = zipfile.ZipFile(path)
    bad = z.testzip()
    if bad is not None:
        raise SystemExit("!! %s: %s is damaged" % (path.rsplit("/", 1)[-1], bad))
    return {i.filename: i.CRC for i in z.infolist() if not i.is_dir()}


def main(live, new):
    try:
        old, now = entries(live), entries(new)
    except (OSError, zipfile.BadZipFile) as e:
        print("!! pack: %s" % e)
        return 1
    problems = []
    if "pack.mcmeta" not in now:
        problems.append("no pack.mcmeta")
    added = sorted(set(now) - set(old))
    removed = sorted(set(old) - set(now))
    changed = sorted(n for n in set(now) & set(old) if now[n] != old[n])
    for m in MUST:
        if m not in changed:
            problems.append("%s did not change" % m)
    other = [n for n in added + changed if not n.endswith(TAILS)]
    if other:
        problems.append("%d other files differ from the live pack, e.g. %s" % (len(other), ", ".join(other[:5])))
    if removed:
        problems.append("%d files of the live pack are missing, e.g. %s" % (len(removed), ", ".join(removed[:5])))
    print("pack: live %s (%d files) -> new %s (%d files): %d new, %d changed, %d removed"
          % (sha1(live)[:8], len(old), sha1(new)[:8], len(now), len(added), len(changed), len(removed)))
    for n in added + changed:
        print("   %s %s" % ("new" if n in added else "changed", n))
    for p in problems:
        print("!! pack: " + p)
    return 1 if problems else 0


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit(__doc__)
    sys.exit(main(sys.argv[1], sys.argv[2]))
