#!/usr/bin/env python3
"""The served pack of the Exile polish (2026-12-10, PR 369) against the live one, before the swap.

  python3 pack_check.py <live.zip> <new.zip> <AetherionItems.jar>

The new pack is built on the PC with build_served_pack.py from the live zip. This round brings the story props:
every prop of the jar's story-props.json (52 in six sets: lamps, faded, court, keepsakes, patrol, road) is one
custom_model_data on the catalog's material (nautilus_shell) and must show its own model
aetherion:item/story/<set>/<prop>, whose file and textures are in the pack; a nautilus shell without a code must
still be the game's own shell.
Nothing that is live may be lost: no file of the live pack may be missing, and no item model (overlays included)
may lose an override or answer one with another model: exit 1 otherwise. The report is short: counts, no lists.
"""
import json
import sys
import zipfile

ITEM = "assets/minecraft/models/item/%s.json"
SETS = {"lamps", "faded", "court", "keepsakes", "patrol", "road"}
COUNT = 52


def entries(path):
    z = zipfile.ZipFile(path)
    bad = z.testzip()
    if bad is not None:
        raise SystemExit("!! %s: %s is damaged" % (path.rsplit("/", 1)[-1], bad))
    return z, {i.filename: i.CRC for i in z.infolist() if not i.is_dir()}


def is_item_model(name):
    return name.endswith(".json") and (name.startswith("assets/minecraft/models/item/")
                                       or "/assets/minecraft/models/item/" in name)


def read_json(z, name):
    try:
        data = json.loads(z.read(name).decode("utf-8-sig"))
    except (ValueError, KeyError):
        return None
    return data if isinstance(data, dict) else None


def override_list(z, name):
    """[(custom_model_data, model, predicate keys)] of an item model in file order; None when it cannot be read."""
    model = read_json(z, name)
    if model is None:
        return None
    out = []
    for o in model.get("overrides", []):
        if isinstance(o, dict) and isinstance(o.get("predicate"), dict):
            cmd = o["predicate"].get("custom_model_data")
            if cmd is not None:
                out.append((cmd, o.get("model", ""), len(o["predicate"])))
    return out


def answers(rows, cmd):
    """The model an item with exactly that custom_model_data shows: the last override at or below it that asks for
    nothing but the custom_model_data."""
    hit = None
    for value, model, keys in rows:
        if keys == 1 and value <= cmd:
            hit = model
    return hit


def path_of(ref, kind):
    space, _, rest = ref.partition(":")
    if not rest:
        space, rest = "minecraft", ref
    return "assets/%s/%s/%s.%s" % (space, kind, rest, "json" if kind == "models" else "png")


def model_ok(z, now, ref, problems, what):
    path = path_of(ref, "models")
    if path not in now:
        problems.append("%s: the model %s is not in the pack" % (what, ref))
        return False
    model = read_json(z, path)
    if model is None:
        problems.append("%s: %s cannot be read" % (what, path))
        return False
    good = True
    for t in model.get("textures", {}).values():
        if isinstance(t, str) and not t.startswith("#") and path_of(t, "textures") not in now:
            problems.append("%s: the texture %s is not in the pack" % (what, t))
            good = False
    if not model.get("elements") and not model.get("parent"):
        problems.append("%s: %s has neither elements nor a parent" % (what, path))
        good = False
    return good


def main(live, new, jar):
    try:
        zo, old = entries(live)
        z, now = entries(new)
    except (OSError, zipfile.BadZipFile) as e:
        print("!! pack: %s" % e)
        return 1
    problems = []
    notes = []
    # ---- this round: the story props of the jar's catalog
    try:
        catalog = json.loads(zipfile.ZipFile(jar).read("story-props.json").decode("utf-8"))
    except (OSError, KeyError, ValueError, zipfile.BadZipFile) as e:
        catalog = None
        problems.append("the jar's story-props.json cannot be read (%s)" % e)
    if catalog:
        material = str(catalog.get("material", "")).lower()
        props = catalog.get("props", {})
        name = ITEM % material
        rows = override_list(z, name) if name in now else None
        shell = read_json(z, name) if name in now else None
        if rows is None or shell is None:
            problems.append("no readable item model for %s (the story props hang on it)" % material)
        else:
            good = 0
            for key, spec in sorted(props.items()):
                want = "aetherion:item/story/" + key
                got = answers(rows, spec.get("cmd"))
                if got != want:
                    problems.append("story prop %s: %s %s shows %s" % (key, material, spec.get("cmd"), got))
                elif model_ok(z, now, want, problems, "story prop " + key):
                    good += 1
            sets = sorted({key.split("/", 1)[0] for key in props})
            notes.append("story props: %d of %d answer on %s (%s)" % (good, len(props), material, ", ".join(sets)))
            if len(props) != COUNT or set(sets) != SETS:
                problems.append("the jar's story-props.json holds %d props in %s, this round has %d in six sets"
                                % (len(props), ", ".join(sets), COUNT))
            lowest = min((spec.get("cmd") for spec in props.values()), default=0)
            if answers(rows, lowest - 1) is not None and str(answers(rows, lowest - 1)).startswith("aetherion:item/story/"):
                problems.append("%s below %d already shows a story prop" % (material, lowest))
            plain = shell.get("textures", {}).get("layer0", "") or shell.get("parent", "")
            if "nautilus_shell" not in json.dumps(shell.get("textures", {})) and "generated" not in str(shell.get("parent", "")):
                problems.append("%s without a code is not the game's own shell any more (%s)" % (material, plain))
    # ---- nothing live is lost
    missing = [n for n in old if n not in now]
    if missing:
        problems.append("%d files of the live pack are missing (first: %s)" % (len(missing), missing[0]))
    lost = 0
    models = 0
    for name in sorted(old):
        if not is_item_model(name) or name not in now:
            continue
        before = override_list(zo, name)
        after = override_list(z, name)
        if before is None:
            continue
        models += 1
        if after is None:
            problems.append("%s cannot be read in the new pack" % name)
            continue
        have = {(cmd, model, keys) for cmd, model, keys in after}
        gone = [row for row in before if row not in have]
        if gone:
            lost += len(gone)
            problems.append("%s loses %d overrides (first: %s -> %s)" % (name, len(gone), gone[0][0], gone[0][1]))
    notes.append("item models: %d of the live pack read, %d overrides lost" % (models, lost))
    added = [n for n in now if n not in old]
    changed = [n for n in now if n in old and now[n] != old[n]]
    notes.append("files: %d live, %d new pack (%d new, %d changed, %d removed)"
                 % (len(old), len(now), len(added), len(changed), len(missing)))
    story = [n for n in added if "/item/story/" in n]
    notes.append("new files: %d under item/story, %d elsewhere" % (len(story), len(added) - len(story)))
    for line in notes:
        print(line)
    for line in problems[:20]:
        print("!! " + line)
    if len(problems) > 20:
        print("!! and %d more" % (len(problems) - 20))
    return 1 if problems else 0


if __name__ == "__main__":
    if len(sys.argv) != 4:
        raise SystemExit(__doc__)
    sys.exit(main(*sys.argv[1:]))
