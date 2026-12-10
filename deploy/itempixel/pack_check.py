#!/usr/bin/env python3
"""The served pack of the item round (2026-12-10, PR 381) against the live one, before the swap.

  python3 pack_check.py <live.zip> <new.zip> <expected.sha256> <overrides.txt>

The new pack is built on the PC with build_served_pack.py from the live zip. This round brings:
  the icons     139 item icons in assets/minecraft/textures/item, redrawn in 16x16
  the pressed   73 icons of the compressed, compacted and refined resources in
                assets/aetherion/textures/item/pressed, each with a model in assets/aetherion/models/item/pressed
                and an override (custom model data) on its vanilla item's model
expected.sha256 names every one of the 212 pictures with the sha256 it has in the merged tree: the new pack must
hold exactly those bytes. overrides.txt names the 73 overrides ("<material> <custom model data> <model>"). Every
override the live pack has on an item model must still be there, and no file of the live pack may be missing:
exit 1 otherwise. A file that differs although the round does not name it is reported as a note (it is something
merged to main since the last pack round). The report is short: counts, no long file lists.
"""
import hashlib
import json
import struct
import sys
import zipfile

ICON = "assets/minecraft/textures/item/"
PRESSED = "assets/aetherion/textures/item/pressed/"
PRESSED_MODEL = "assets/aetherion/models/item/pressed/"
ITEM_MODEL = "assets/minecraft/models/item/"
ITEM_DEF = "assets/minecraft/items/"


def png_size(data):
    if data[:8] != b"\x89PNG\r\n\x1a\n" or data[12:16] != b"IHDR":
        return None
    return struct.unpack(">II", data[16:24])


def overrides_of(zf, names, material):
    """{custom model data: model} of a vanilla item's model in the pack (empty when it has none)."""
    p = ITEM_MODEL + material + ".json"
    if p not in names:
        return None
    try:
        doc = json.loads(zf.read(p).decode("utf-8"))
    except ValueError:
        return None
    out = {}
    for o in doc.get("overrides", []):
        cmd = o.get("predicate", {}).get("custom_model_data")
        if cmd is not None and len(o.get("predicate", {})) == 1:
            out[int(cmd)] = o.get("model")
    return out


def main(live_path, new_path, expected_path, overrides_path):
    live = zipfile.ZipFile(live_path)
    new = zipfile.ZipFile(new_path)
    bad = new.testzip()
    errors = []
    if bad:
        errors.append("the new zip is damaged at %s" % bad)
    ln = {i.filename: i for i in live.infolist() if not i.is_dir()}
    nn = {i.filename: i for i in new.infolist() if not i.is_dir()}
    expected = {}
    for line in open(expected_path, encoding="ascii"):
        line = line.strip()
        if line:
            h, p = line.split(None, 1)
            expected[p.strip()] = h.lower()
    icons = sorted(p for p in expected if p.startswith(ICON))
    pressed = sorted(p for p in expected if p.startswith(PRESSED))
    if len(icons) != 139 or len(pressed) != 73 or len(expected) != 212:
        errors.append("expected.sha256 names %d icons and %d pressed icons (139 and 73)" % (len(icons), len(pressed)))
    wanted = []
    for line in open(overrides_path, encoding="ascii"):
        parts = line.split()
        if len(parts) == 3:
            wanted.append((parts[0], int(parts[1]), parts[2]))
    if len(wanted) != 73:
        errors.append("overrides.txt names %d overrides (73)" % len(wanted))

    wrong = [p for p in expected if p not in nn or hashlib.sha256(new.read(p)).hexdigest() != expected[p]]
    if wrong:
        errors.append("%d of the round's pictures are missing or not the merged ones, e.g. %s" % (len(wrong), ", ".join(wrong[:3])))
    size_bad = [p for p in expected if p in nn and png_size(new.read(p)) != (16, 16)]
    if size_bad:
        errors.append("%d pictures are not 16x16, e.g. %s" % (len(size_bad), ", ".join(size_bad[:3])))
    # an icon nothing draws would be a dead file: some model of the pack must name it
    models = b"\n".join(new.read(p) for p in nn if p.startswith("assets/") and "/models/" in p and p.endswith(".json"))
    unused = [p for p in icons if ('item/%s"' % p[len(ICON):-4]).encode() not in models]
    if unused:
        errors.append("%d icons are named by no model, e.g. %s" % (len(unused), ", ".join(unused[:3])))

    # the pressed resources: model, picture and override belong together
    model_bad, override_bad = [], []
    for material, cmd, model in wanted:
        name = model.split("/")[-1]
        mp = PRESSED_MODEL + name + ".json"
        try:
            doc = json.loads(new.read(mp).decode("utf-8"))
            ok = doc.get("textures", {}).get("layer0") == "aetherion:item/pressed/" + name and PRESSED + name + ".png" in nn
        except (KeyError, ValueError):
            ok = False
        if not ok:
            model_bad.append(name)
        got = overrides_of(new, nn, material)
        if not got or got.get(cmd) != model:
            override_bad.append("%s %d" % (material, cmd))
    if model_bad:
        errors.append("%d pressed models are missing or show another picture, e.g. %s" % (len(model_bad), ", ".join(model_bad[:3])))
    if override_bad:
        errors.append("%d overrides are missing on the vanilla item, e.g. %s" % (len(override_bad), ", ".join(override_bad[:3])))

    # nothing the live pack shows may be lost: every override of every item model stays, no file leaves
    lost = []
    for p in ln:
        if p.startswith(ITEM_MODEL) and p.endswith(".json") and p in nn and ln[p].CRC != nn[p].CRC:
            material = p[len(ITEM_MODEL):-5]
            before, after = overrides_of(live, ln, material) or {}, overrides_of(new, nn, material) or {}
            lost += ["%s %d" % (material, c) for c, m in before.items() if after.get(c) != m]
    if lost:
        errors.append("%d overrides of the live pack are gone or changed, e.g. %s" % (len(lost), ", ".join(lost[:4])))
    missing = sorted(p for p in ln if p not in nn)
    if missing:
        errors.append("%d files of the live pack are missing, e.g. %s" % (len(missing), ", ".join(missing[:5])))

    materials = {m for m, _, _ in wanted}
    ours = set(expected) | {PRESSED_MODEL + m.split("/")[-1] + ".json" for _, _, m in wanted}
    ours |= {ITEM_MODEL + m + ".json" for m in materials} | {ITEM_DEF + m + ".json" for m in materials}
    changed_round = [p for p in expected if p in ln and p in nn and ln[p].CRC != nn[p].CRC]
    new_round = [p for p in expected if p not in ln and p in nn]
    other_changed = sorted(p for p in ln if p in nn and p not in ours
                           and (ln[p].CRC != nn[p].CRC or ln[p].file_size != nn[p].file_size))
    other_new = sorted(p for p in nn if p not in ln and p not in ours)

    print("pack: live %d files, new %d files" % (len(ln), len(nn)))
    print("item icons: %d of 139 are the merged 16x16 ones (%d changed, %d new against live)"
          % (len(icons) - len([p for p in wrong if p in icons]),
             len([p for p in changed_round if p in icons]), len([p for p in new_round if p in icons])))
    print("pressed resources: %d of 73 icons are the merged ones, %d of 73 models, %d of 73 overrides on %d vanilla items"
          % (len(pressed) - len([p for p in wrong if p in pressed]), 73 - len(model_bad), 73 - len(override_bad), len(materials)))
    print("everything else: %d files unchanged, %d changed, %d new, %d missing"
          % (len([p for p in ln if p in nn and p not in ours]) - len(other_changed),
             len(other_changed), len(other_new), len(missing)))
    for label, rest in (("changed", other_changed), ("new", other_new)):
        if rest:
            print("note: %d other files %s (merged to main since the last pack round): %s%s"
                  % (len(rest), label, ", ".join(rest[:8]), " ..." if len(rest) > 8 else ""))
    if not changed_round and not new_round and not errors:
        print("note: none of the round's pictures differ from the live pack (the round is live already?)")
    for e in errors:
        print("!! " + e)
    return 1 if errors else 0


if __name__ == "__main__":
    if len(sys.argv) != 5:
        print(__doc__)
        sys.exit(2)
    sys.exit(main(*sys.argv[1:]))
