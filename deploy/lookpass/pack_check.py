#!/usr/bin/env python3
"""The served pack of round lookpass (2026-12-12, PR 404) against the live one, before the swap.

  python3 pack_check.py <live.zip> <new.zip> <expected.sha256> <overrides.json>

The new pack is built on the PC with build_served_pack.py from the live zip. This round brings Fable's visual pass:
the skill pages' fonts and atlases, the kit's seals (marks_0..5), the book page textures (gui_aetherion_*), the
tooltip sprites, and in the 1.21.1 overlay (v1_21_1/) the text shader, its fragment shader and json (GameTime) and
the GUI shader. expected.sha256 names the 74 files with the sha256 they have in the merged tree: the new pack must hold
exactly those bytes. Kept from round skilltrees (they must still be there): overrides.json, the gun's 4 echo_shard
rows 9018-9021, and sounds_gun.json, its 26 sound events. No file of the live pack may be missing: exit 1
otherwise, apart from the 93 old single skill-tree atlases in gone.txt that the visual pass replaced with sheets.
A file that differs although the round does not name it is reported as a note.
"""
import hashlib
import json
import os
import sys
import zipfile

N_FILES = 74
N_ROWS = 4


def load_json(z, name):
    return json.loads(z.read(name).decode("utf-8-sig"))


def canon(o):
    return json.dumps(o, sort_keys=True, separators=(",", ":"))


def model_file(ref):
    ns, path = ref.split(":", 1) if ":" in ref else ("minecraft", ref)
    return "assets/%s/models/%s.json" % (ns, path)


def main(live_path, new_path, expected_path, overrides_path):
    live = zipfile.ZipFile(live_path)
    new = zipfile.ZipFile(new_path)
    errors = []
    notes = []
    bad = new.testzip()
    if bad:
        errors.append("the new zip is damaged at %s" % bad)
    ln = {i.filename: i for i in live.infolist() if not i.is_dir()}
    nn = {i.filename: i for i in new.infolist() if not i.is_dir()}

    # the round's own files, byte for byte
    expected = {}
    for line in open(expected_path, encoding="ascii"):
        line = line.strip()
        if line:
            h, p = line.split(None, 1)
            expected[p.strip()] = h.lower()
    if len(expected) != N_FILES:
        errors.append("expected.sha256 names %d files (%d)" % (len(expected), N_FILES))
    wrong = [p for p in expected if p not in nn or hashlib.sha256(new.read(p)).hexdigest() != expected[p]]
    if wrong:
        errors.append("%d of the round's files are missing or not the merged ones: %s%s"
                      % (len(wrong), ", ".join(wrong[:6]), " ..." if len(wrong) > 6 else ""))

    # the round's rows in the item models
    rows = json.load(open(overrides_path, encoding="utf-8"))
    if len(rows) != N_ROWS:
        errors.append("overrides.json names %d rows (%d)" % (len(rows), N_ROWS))
    by_material = {}
    for material, code, ref in rows:
        by_material.setdefault(material, []).append((int(code), ref))
    round_paths = set(expected)
    rows_ok = 0
    defs_ok = 0
    defs_left = []
    for material, wanted in sorted(by_material.items()):
        mpath = "assets/minecraft/models/item/%s.json" % material
        dpath = "assets/minecraft/items/%s.json" % material
        round_paths.add(mpath)
        round_paths.add(dpath)
        if mpath not in nn:
            errors.append("%s is missing from the new pack" % mpath)
            continue
        try:
            model = load_json(new, mpath)
        except ValueError as e:
            errors.append("%s does not parse: %s" % (mpath, e))
            continue
        have = {}
        for o in model.get("overrides", []):
            pred = o.get("predicate", {})
            if set(pred) == {"custom_model_data"}:
                have[int(pred["custom_model_data"])] = o.get("model")
        for code, ref in wanted:
            if have.get(code) != ref:
                errors.append("%s: CMD %d shows %s, not %s" % (mpath, code, have.get(code), ref))
            elif model_file(ref) not in nn:
                errors.append("%s: CMD %d names %s, which is not in the pack" % (mpath, code, ref))
            else:
                rows_ok += 1
        if mpath in ln:
            try:
                before = load_json(live, mpath)
                now = {canon(o) for o in model.get("overrides", [])}
                gone = [o for o in before.get("overrides", []) if canon(o) not in now]
                if gone:
                    errors.append("%s: %d overrides of the live pack are gone, e.g. %s" % (mpath, len(gone), canon(gone[0])))
            except ValueError:
                notes.append("the live %s does not parse" % mpath)
        if dpath in nn:
            try:
                entries = load_json(new, dpath).get("model", {}).get("entries", [])
                got = {(float(e.get("threshold")), e.get("model", {}).get("model")) for e in entries}
                missing = [(c, r) for c, r in wanted if (float(c), r) not in got]
                if missing:
                    errors.append("%s (newer clients) lacks %d of the round's rows, e.g. CMD %d" % (dpath, len(missing), missing[0][0]))
                else:
                    defs_ok += 1
            except (ValueError, TypeError, AttributeError) as e:
                errors.append("%s does not read as an item definition: %s" % (dpath, e))
        else:
            defs_left.append(material)

    # the gun's sound events, as written in sounds_gun.json
    gun = json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "sounds_gun.json"), encoding="utf-8"))
    spath = "assets/aetherion/sounds.json"
    round_paths.add(spath)
    try:
        events = load_json(new, spath) if spath in nn else {}
    except ValueError as e:
        events = {}
        errors.append("%s does not parse: %s" % (spath, e))
    off = [k for k in gun if canon(events.get(k)) != canon(gun[k])]
    if off:
        errors.append("%d of the %d gun sound events are missing or differ in %s, e.g. %s" % (len(off), len(gun), spath, off[0]))
    if spath in ln:
        try:
            gone = [k for k in load_json(live, spath) if k not in events]
            if gone:
                errors.append("%s: %d events of the live pack are gone, e.g. %s" % (spath, len(gone), gone[0]))
        except ValueError:
            notes.append("the live %s does not parse" % spath)
    print("this round: %d of %d gun sound events in place" % (len(gun) - len(off), len(gun)))

    # the skill pages' old single atlases that PR 404 replaced with sheets (gone.txt beside this script): the build
    # copies the skilltree folder whole, so these leave the pack on purpose; nothing names them any more
    gone = {l.strip() for l in open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "gone.txt"),
                                     encoding="ascii") if l.strip()}
    left_gone = sorted(p for p in gone if p in nn)
    if left_gone:
        notes.append("%d of the %d retired skill-tree atlases are still in the new pack, e.g. %s" % (len(left_gone), len(gone), left_gone[0]))
    missing_live = sorted(p for p in ln if p not in nn and p not in gone)
    print("retired on purpose: %d of %d old skill-tree atlases left the pack" % (len([p for p in gone if p in ln and p not in nn]), len(gone)))
    if missing_live:
        errors.append("%d files of the live pack are missing, e.g. %s" % (len(missing_live), ", ".join(missing_live[:5])))
    changed_round = [p for p in expected if p in ln and p in nn and ln[p].CRC != nn[p].CRC]
    new_round = [p for p in expected if p not in ln and p in nn]
    others = [p for p in ln if p in nn and p not in round_paths]
    other_changed = sorted(p for p in others if ln[p].CRC != nn[p].CRC or ln[p].file_size != nn[p].file_size)
    other_new = sorted(p for p in nn if p not in ln and p not in round_paths)
    print("pack: live %d files, new %d files" % (len(ln), len(nn)))
    print("this round: %d of %d files are the merged ones (%d changed, %d new against live)"
          % (len(expected) - len(wrong), N_FILES, len(changed_round), len(new_round)))
    print("this round: %d of %d CustomModelData rows in place on %d materials (%s)"
          % (rows_ok, N_ROWS, len(by_material), ", ".join("%s %d" % (m, len(w)) for m, w in sorted(by_material.items()))))
    print("newer clients: %d materials carry the rows in assets/minecraft/items%s"
          % (defs_ok, "; left to the game's own definition: " + ", ".join(defs_left) if defs_left else ""))
    print("everything else: %d files unchanged, %d changed, %d new, %d missing"
          % (len(others) - len(other_changed), len(other_changed), len(other_new), len(missing_live)))
    for label, rest in (("changed", other_changed), ("new", other_new)):
        if rest:
            notes.append("%d other files %s (merged to main since the last pack round): %s%s"
                         % (len(rest), label, ", ".join(rest[:8]), " ..." if len(rest) > 8 else ""))
    if not changed_round and not new_round and not errors:
        notes.append("none of the round's files differ from the live pack (the round is live already?)")
    for n in notes:
        print("note: " + n)
    for e in errors:
        print("!! " + e)
    return 1 if errors else 0


if __name__ == "__main__":
    if len(sys.argv) != 5:
        print(__doc__)
        sys.exit(2)
    sys.exit(main(*sys.argv[1:]))
