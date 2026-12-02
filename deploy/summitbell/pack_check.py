#!/usr/bin/env python3
"""The served pack of the summit bell round (2026-12-02) against the live one, before it is swapped in.

  python3 pack_check.py <live.zip> <new.zip>

The new pack is built on the PC with build_served_pack.py from the live zip. This round adds two world props (the
bell's frame and the bell, gen_world_props.py) and their two overrides on minecraft:turtle_scute (8445, 8446) in the
item model and in the item definition for newer clients. Nothing else may be new, changed or missing: exit 1 then.
The notes under the compass draw with glyphs the pack has already. Prints what changed; exit 0 when it may go live.
"""
import hashlib
import json
import sys
import zipfile

NEW_MODELS = {
    "assets/aetherion/models/item/world/bell_frame.json": (8445, "aetherion:item/world/bell_frame"),
    "assets/aetherion/models/item/world/morning_bell.json": (8446, "aetherion:item/world/morning_bell"),
}
ITEM_MODEL = "assets/minecraft/models/item/turtle_scute.json"
ITEM_DEF = "assets/minecraft/items/turtle_scute.json"
CHANGED = {ITEM_MODEL, ITEM_DEF}
OURS = {cmd: ref for cmd, ref in NEW_MODELS.values()}


def sha1(path):
    with open(path, "rb") as f:
        return hashlib.sha1(f.read()).hexdigest()


def entries(path):
    z = zipfile.ZipFile(path)
    bad = z.testzip()
    if bad is not None:
        raise SystemExit("!! %s: %s is damaged" % (path.rsplit("/", 1)[-1], bad))
    return z, {i.filename: i.CRC for i in z.infolist() if not i.is_dir()}


def load(z, name):
    return json.loads(z.read(name).decode("utf-8-sig"))


def ns(ref):
    return ref if ":" in ref else "minecraft:" + ref


def check_model(zn, now, name, problems):
    """A new prop model: elements, and every texture of ours it names is in the pack (vanilla ones are the client's)."""
    try:
        m = load(zn, name)
    except (KeyError, ValueError) as e:
        problems.append("%s: %s" % (name, e))
        return
    if not m.get("elements"):
        problems.append("%s has no elements" % name)
    for key, ref in sorted(m.get("textures", {}).items()):
        if ref.startswith("#"):
            continue
        space, _, path = ns(ref).partition(":")
        if space == "minecraft":
            continue
        tex = "assets/%s/textures/%s.png" % (space, path)
        if tex not in now:
            problems.append("%s: texture %s (%s) is not in the pack" % (name.rsplit("/", 1)[-1], key, tex))


def overrides(z, name):
    return [(o.get("predicate", {}), o.get("model")) for o in load(z, name).get("overrides", [])]


def check_item_model(zl, zn, problems):
    try:
        old, new = overrides(zl, ITEM_MODEL), overrides(zn, ITEM_MODEL)
    except (KeyError, ValueError) as e:
        problems.append("turtle_scute item model: %s" % e)
        return
    ours = [(p, m) for p, m in new if p.get("custom_model_data") in OURS and set(p) == {"custom_model_data"}]
    rest = [(p, m) for p, m in new if (p, m) not in ours]
    if rest != old:
        problems.append("turtle_scute item model: overrides other than 8445/8446 differ from the live pack")
    got = {p["custom_model_data"]: ns(m) for p, m in ours}
    if got != OURS:
        problems.append("turtle_scute item model: 8445/8446 point at %s, want %s" % (got, OURS))
    cmds = [p.get("custom_model_data", 0) for p, _m in new]
    if cmds != sorted(cmds):
        problems.append("turtle_scute item model: overrides are not in ascending order")


def check_item_def(zl, zn, problems):
    def table(z):
        model = load(z, ITEM_DEF)["model"]
        return model.get("fallback"), {e["threshold"]: e["model"].get("model") for e in model.get("entries", [])}
    try:
        fall_old, old = table(zl)
        fall_new, new = table(zn)
    except (KeyError, ValueError, TypeError, AttributeError) as e:
        problems.append("turtle_scute item definition: %s" % e)
        return
    added = {k: ns(v) for k, v in new.items() if k not in old}
    if fall_old != fall_new or any(new.get(k) != v for k, v in old.items()):
        problems.append("turtle_scute item definition: entries other than 8445/8446 differ from the live pack")
    if added != {float(c): r for c, r in OURS.items()}:
        problems.append("turtle_scute item definition: new entries %s, want 8445/8446" % added)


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
    for name in NEW_MODELS:
        if name not in added:
            problems.append("%s is not new in the pack" % name)
        else:
            check_model(zn, now, name, problems)
    for name in CHANGED:
        if name not in changed:
            problems.append("%s did not change" % name)
    if ITEM_MODEL in changed:
        check_item_model(zl, zn, problems)
    if ITEM_DEF in changed:
        check_item_def(zl, zn, problems)
    other = [n for n in added + changed if n not in NEW_MODELS and n not in CHANGED]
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
