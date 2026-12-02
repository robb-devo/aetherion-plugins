#!/usr/bin/env python3
"""The served pack of Morningbell round 5 (2026-12-02) against the live one, before it is swapped in.

  python3 pack_check.py <live.zip> <new.zip>

The new pack is built on the PC with build_served_pack.py from the live zip. This round changes exactly one file:
the weapon rack model (no coplanar faces any more). Anything else new, changed or missing means the build is not
what this round is: exit 1. Prints what changed; exit 0 when it may go live.
"""
import hashlib
import json
import sys
import zipfile

RACK = "assets/aetherion/models/item/world/weapon_rack.json"
ALLOWED = {RACK}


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
        zl, old = entries(live)
        zn, now = entries(new)
    except (OSError, zipfile.BadZipFile) as e:
        print("!! pack: %s" % e)
        return 1
    problems = []
    if "pack.mcmeta" not in now:
        problems.append("no pack.mcmeta")
    added = sorted(set(now) - set(old))
    removed = sorted(set(old) - set(now))
    changed = sorted(n for n in set(now) & set(old) if now[n] != old[n])
    if RACK not in changed:
        problems.append("the weapon rack model is not new (%s)" % RACK)
    else:
        try:
            els = json.loads(zn.read(RACK).decode("utf-8"))["elements"]
            posts = [e for e in els if e["from"][1] == 2.0 and e["to"][1] == 20.0]
            if len(posts) != 2:
                problems.append("the rack's posts do not stand on the beam")
        except (KeyError, ValueError) as e:
            problems.append("weapon rack model: %s" % e)
    other = [n for n in added + changed if n not in ALLOWED]
    if other:
        problems.append("%d other files differ from the live pack, e.g. %s" % (len(other), ", ".join(other[:5])))
    if removed:
        problems.append("%d files of the live pack are missing, e.g. %s" % (len(removed), ", ".join(removed[:5])))
    print("pack: live %s (%d files) -> new %s (%d files): %d new, %d changed, %d removed"
          % (sha1(live)[:8], len(old), sha1(new)[:8], len(now), len(added), len(changed), len(removed)))
    for kind, names in (("new", added), ("changed", changed)):
        for n in names[:12]:
            print("   %s %s" % (kind, n))
        if len(names) > 12:
            print("   ... %d more %s" % (len(names) - 12, kind))
    for p in problems:
        print("!! pack: " + p)
    return 1 if problems else 0


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit(__doc__)
    sys.exit(main(sys.argv[1], sys.argv[2]))
