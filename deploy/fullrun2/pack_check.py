#!/usr/bin/env python3
"""The served pack of round 1 of Robb's second full run (2026-12-05, PR #310) against the live one, before the swap.

  python3 pack_check.py <live.zip> <new.zip>

The new pack is built on the PC with build_served_pack.py from the live zip. This round brings: the Pet Biscuit
(texture, model, the cookie's override at 3210), the Journal's full-bag covers (three animated textures, their
models, the book's overrides at 7920..7922) and a clear blue boss bar background; the position_tex shader leaves
the pack (the only files that may go). Every new file must be in the new pack, the cookie must name the biscuit,
some book model must name the full-bag cover, no other file of the live pack may be missing and no item model may
lose an override (pets, props and icons hang on those): exit 1 otherwise. Everything else that differs is listed,
not judged (the generators own more than this round's files).
"""
import hashlib
import json
import sys
import zipfile

COVERS = ("worn", "bound", "aether")
NEW = ["assets/aetherion/textures/item/gui/journal_full_%s.png" % s for s in COVERS] \
    + ["assets/aetherion/textures/item/gui/journal_full_%s.png.mcmeta" % s for s in COVERS] \
    + ["assets/aetherion/models/item/gui/journal_full_%s.json" % s for s in COVERS] \
    + ["assets/minecraft/textures/item/pet_biscuit.png", "assets/minecraft/models/item/pet_biscuit.json"]
BLUE = "assets/minecraft/textures/gui/sprites/boss_bar/blue_background.png"
# the isle polish (PR #309) went live before this round: its models must still be there
KEPT = ["assets/aetherion/models/item/world/pit_lamp_hang.json", "assets/aetherion/models/item/world/hoist_rope.json"]
MAY_GO = ("shaders/core/position_tex.vsh", "shaders/core/position_tex.fsh")


def sha1(path):
    with open(path, "rb") as f:
        return hashlib.sha1(f.read()).hexdigest()


def entries(path):
    z = zipfile.ZipFile(path)
    bad = z.testzip()
    if bad is not None:
        raise SystemExit("!! %s: %s is damaged" % (path.rsplit("/", 1)[-1], bad))
    return z, {i.filename: i.CRC for i in z.infolist() if not i.is_dir()}


def is_item_model(name):
    return name.endswith(".json") and (name.startswith("assets/minecraft/models/item/")
                                       or "/assets/minecraft/models/item/" in name)


def overrides(z, name):
    """The custom_model_data values an item model answers to; None when it cannot be read."""
    try:
        model = json.loads(z.read(name).decode("utf-8-sig"))
    except (ValueError, KeyError):
        return None
    if not isinstance(model, dict):
        return None
    return {o.get("predicate", {}).get("custom_model_data") for o in model.get("overrides", [])
            if isinstance(o, dict)} - {None}


def main(live, new):
    try:
        zo, old = entries(live)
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
    for m in NEW + KEPT + [BLUE]:
        if m not in now:
            problems.append("%s is missing" % m)
    cookie = [n for n in now if is_item_model(n) and n.rsplit("/", 1)[-1] == "cookie.json"
              and b"pet_biscuit" in z.read(n)]
    if not cookie:
        problems.append("no cookie model names the Pet Biscuit (pet_biscuit)")
    full = [n for n in now if is_item_model(n) and "/journal_full_" not in n and b"journal_full_worn" in z.read(n)]
    if not full:
        problems.append("no item model names the full-bag cover journal_full_worn")
    still = [n for n in now if n.endswith(MAY_GO)]
    if still:
        problems.append("the position_tex shader is still in the pack (%s)" % ", ".join(still))
    gone = [n for n in removed if not n.endswith(MAY_GO)]
    if gone:
        problems.append("%d files of the live pack are missing, e.g. %s" % (len(gone), ", ".join(gone[:5])))
    lost = []
    for n in sorted(set(now) & set(old)):
        if not is_item_model(n) or now[n] == old[n]:
            continue
        before, after = overrides(zo, n), overrides(z, n)
        if before is None:
            continue
        if after is None:
            lost.append("%s cannot be read" % n)
        elif before - after:
            lost.append("%s loses %d overrides (e.g. %s)" % (n, len(before - after), sorted(before - after)[:3]))
    if lost:
        problems.append("item models lose what hangs on them: " + "; ".join(lost[:6]))
    print("pack: live %s (%d files) -> new %s (%d files): %d new, %d changed, %d removed"
          % (sha1(live)[:8], len(old), sha1(new)[:8], len(now), len(added), len(changed), len(removed)))
    for n in cookie:
        print("   %s names the Pet Biscuit" % n)
    for n in full:
        print("   %s names the full-bag cover" % n)
    for n in removed:
        print("   removed %s" % n)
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
