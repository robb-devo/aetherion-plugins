#!/usr/bin/env python3
"""The served pack of Mining test round 3 (2026-12-04, PR #295, with round 2's PR #294) against the live one, before the swap.

  python3 pack_check.py <live.zip> <new.zip>

The new pack is built on the PC with build_served_pack.py from the live zip. This round brings: the Journal's calling
covers (three animated textures, their models and the book's overrides that name them), the call ring under a chest
(four kit glyphs, kit.json names them), the row-0 line font of the Journal's sub-pages (jrn_line_0.json) and smaller
charms in the hand. Every new file must be in the new pack, kit.json must name the new glyphs, some item model must
name the calling cover, and no file of the live pack may be missing: exit 1 otherwise. Everything else that differs
is listed, not judged (the generators own more than this round's files).
"""
import hashlib
import sys
import zipfile

NEW = ["assets/aetherion/textures/item/gui/journal_call_%s.png" % s for s in ("worn", "bound", "aether")] \
    + ["assets/aetherion/textures/item/gui/journal_call_%s.png.mcmeta" % s for s in ("worn", "bound", "aether")] \
    + ["assets/aetherion/models/item/gui/journal_call_%s.json" % s for s in ("worn", "bound", "aether")] \
    + ["assets/aetherion/textures/font/kit/call_inv_%d.png" % r for r in range(4)] \
    + ["assets/aetherion/font/jrn_line_0.json"] \
    + ["assets/minecraft/textures/item/charm_press.png", "assets/minecraft/models/item/charm_press.json"]
KIT = "assets/aetherion/font/kit.json"
GLYPHS = ["\\ue4c6", "\\ue4c7", "\\ue4c8", "\\ue4c9"]


def sha1(path):
    with open(path, "rb") as f:
        return hashlib.sha1(f.read()).hexdigest()


def entries(path):
    z = zipfile.ZipFile(path)
    bad = z.testzip()
    if bad is not None:
        raise SystemExit("!! %s: %s is damaged" % (path.rsplit("/", 1)[-1], bad))
    return z, {i.filename: i.CRC for i in z.infolist() if not i.is_dir()}


def main(live, new):
    try:
        _, old = entries(live)
        z, now = entries(new)
    except (OSError, zipfile.BadZipFile) as e:
        print("!! pack: %s" % e)
        return 1
    problems = []
    if "pack.mcmeta" not in now:
        problems.append("no pack.mcmeta")
    added = sorted(set(now) - set(old))
    removed = sorted(set(old) - set(now))
    changed = sorted(n for n in set(now) & set(old) if now[n] != old[n])
    for m in NEW:
        if m not in now:
            problems.append("%s is missing" % m)
    if KIT not in now:
        problems.append("%s is missing" % KIT)
    else:
        kit = z.read(KIT).decode("utf-8", "replace").lower()
        miss = [g for g in GLYPHS if g not in kit and g.encode().decode("unicode_escape") not in kit]
        if miss:
            problems.append("kit.json does not name the call ring under a chest (%s)" % ", ".join(miss))
    callers = [n for n in now if n.endswith(".json") and "/journal_call_" not in n
               and (n.startswith("assets/minecraft/models/item/") or n.startswith("assets/minecraft/items/"))
               and b"journal_call_worn" in z.read(n)]
    if not callers:
        problems.append("no item model names the calling cover journal_call_worn")
    press = [n for n in now if n.endswith(".json") and n.rsplit("/", 1)[-1] == "piston.json"
             and (n.startswith("assets/minecraft/models/item/") or n.startswith("assets/minecraft/items/"))
             and b"charm_press" in z.read(n)]
    if not press:
        problems.append("no piston model names the Pocket Press (charm_press)")
    if removed:
        problems.append("%d files of the live pack are missing, e.g. %s" % (len(removed), ", ".join(removed[:5])))
    print("pack: live %s (%d files) -> new %s (%d files): %d new, %d changed, %d removed"
          % (sha1(live)[:8], len(old), sha1(new)[:8], len(now), len(added), len(changed), len(removed)))
    for n in callers:
        print("   %s names the calling cover" % n)
    shown = added + changed
    for n in shown[:60]:
        print("   %s %s" % ("new" if n in added else "changed", n))
    if len(shown) > 60:
        print("   ... %d more" % (len(shown) - 60))
    for p in problems:
        print("!! pack: " + p)
    return 1 if problems else 0


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit(__doc__)
    sys.exit(main(sys.argv[1], sys.argv[2]))
