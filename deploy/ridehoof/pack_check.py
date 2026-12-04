#!/usr/bin/env python3
"""The served pack of the ride and horseshoe round (2026-12-04, PR #289) against the live one, before the swap.

  python3 pack_check.py <live.zip> <new.zip>

The new pack is built on the PC with build_served_pack.py from the live zip. This round brings the Iron Horseshoes'
own model and sprite and their code 8611 on minecraft:iron_nugget. Those must be in the new pack and differ from
the live one, and no file of the live pack may be missing: exit 1 otherwise. Everything else that differs is
listed, not judged (the generators own more than this round's files): read the list before the go.

The code sits in the item model of minecraft:iron_nugget: models/item/iron_nugget.json for 1.21.1, in the base pack
or its v1_21_1 overlay. At least one such file must be new or changed and name the code and the horseshoe's model.
"""
import hashlib
import sys
import zipfile

SHOE = ("assets/aetherion/models/item/quest/horseshoes.json", "assets/aetherion/textures/item/quest/horseshoes.png")
NUGGET = "assets/minecraft/models/item/iron_nugget.json"
CODE = "8611"
MODEL = "aetherion:item/quest/horseshoes"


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
    differ = set(added) | set(changed)
    for m in SHOE:
        if m not in now:
            problems.append("%s is missing" % m)
        elif m not in differ:
            problems.append("%s is the live pack's (nothing new in it)" % m)
    nuggets = sorted(n for n in now if n == NUGGET or n.endswith("/" + NUGGET))
    good = []
    for n in nuggets:
        text = z.read(n).decode("utf-8", "replace")
        if CODE in text and MODEL in text:
            good.append(n)
    if not nuggets:
        problems.append("no item model for minecraft:iron_nugget")
    elif not good:
        problems.append("no iron_nugget model names %s and %s" % (CODE, MODEL))
    elif not [n for n in good if n in differ]:
        problems.append("the iron_nugget model with the code is the live pack's (nothing new in it)")
    if removed:
        problems.append("%d files of the live pack are missing, e.g. %s" % (len(removed), ", ".join(removed[:5])))
    print("pack: live %s (%d files) -> new %s (%d files): %d new, %d changed, %d removed"
          % (sha1(live)[:8], len(old), sha1(new)[:8], len(now), len(added), len(changed), len(removed)))
    for n in good:
        print("   the code %s is in %s" % (CODE, n))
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
