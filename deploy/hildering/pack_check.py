#!/usr/bin/env python3
"""The served pack of the Hilde round (2026-12-04, PR #277 with #276) against the live one, before the swap.

  python3 pack_check.py <live.zip> <new.zip>

The new pack is built on the PC with build_served_pack.py from the live zip. This round brings the swing ring (ten
glyphs and the carrier font that names them) and the Lull Drill's own model and sprite. Those must be in the new
pack and differ from the live one, and no file of the live pack may be missing: exit 1 otherwise. Everything else
that differs is listed, not judged (the generators own more than this round's files): read the list before the go.

The real carrier font lies in the overlay v1_21_1 and in the ae_hud_* overlays for newer clients (newer_clients.py);
the base pack keeps a blank one. Each real one must name the ten glyphs.
"""
import hashlib
import sys
import zipfile

CARRIER = "assets/aetherion/font/carrier.json"
GLYPHS = tuple("assets/aetherion/textures/font/carrier/swing_%s.png" % k for k in list(range(9)) + ["flash"])
DRILL = ("assets/aetherion/models/item/lull/drill.json", "assets/aetherion/textures/item/lull/drill.png")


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
    for m in (CARRIER,) + GLYPHS + DRILL:
        if m not in now:
            problems.append("%s is missing" % m)
        elif m not in differ:
            problems.append("%s is the live pack's (nothing new in it)" % m)
    # the fonts that really draw the HUD: the overlays' (a pack without overlays: the base one)
    real = sorted(n for n in now if n.endswith("/" + CARRIER))
    if not real:
        real = [CARRIER] if CARRIER in now else []
    elif "v1_21_1/" + CARRIER not in real:
        problems.append("no v1_21_1 overlay with the carrier font")
    for r in real:
        if r not in differ:
            problems.append("%s is the live pack's (nothing new in it)" % r)
        font = z.read(r).decode("utf-8", "replace")
        missing = [g.rsplit("/", 1)[1] for g in GLYPHS if g.rsplit("/", 1)[1] not in font]
        if missing:
            problems.append("%s does not name %s" % (r, ", ".join(missing)))
    if removed:
        problems.append("%d files of the live pack are missing, e.g. %s" % (len(removed), ", ".join(removed[:5])))
    print("pack: live %s (%d files) -> new %s (%d files): %d new, %d changed, %d removed"
          % (sha1(live)[:8], len(old), sha1(new)[:8], len(now), len(added), len(changed), len(removed)))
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
