#!/usr/bin/env python3
"""The served pack of round exileroad (2026-12-11, PR 384) against the live one, before the swap.

  python3 pack_check.py <live.zip> <new.zip> <expected.sha256>

The new pack is built on the PC with build_served_pack.py from the live zip. This round brings:
  the combat glyphs     assets/aetherion/font/combat.json: the parry/dodge glyphs half their old height
  the attack indicator  five sprites under assets/minecraft/textures/gui/sprites/hud/ (the game's own indicator,
                        retextured: crosshair 16x4 background and progress, 16x16 full, hotbar 18x18 both)
  the burning overlay   assets/minecraft/textures/block/fire_1.png, lower and paler
expected.sha256 names those seven files with the sha256 they have in the merged tree: the new pack must hold exactly
those bytes. No file of the live pack may be missing: exit 1 otherwise. A file that differs although the round does
not name it is reported as a note (something merged to main since the last pack round).
"""
import hashlib
import json
import struct
import sys
import zipfile

SIZES = {
    "crosshair_attack_indicator_background.png": (16, 4),
    "crosshair_attack_indicator_progress.png": (16, 4),
    "crosshair_attack_indicator_full.png": (16, 16),
    "hotbar_attack_indicator_background.png": (18, 18),
    "hotbar_attack_indicator_progress.png": (18, 18),
}


def png_size(data):
    if data[:8] != b"\x89PNG\r\n\x1a\n" or data[12:16] != b"IHDR":
        return None
    return struct.unpack(">II", data[16:24])


def main(live_path, new_path, expected_path):
    live = zipfile.ZipFile(live_path)
    new = zipfile.ZipFile(new_path)
    errors = []
    bad = new.testzip()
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
    if len(expected) != 7:
        errors.append("expected.sha256 names %d files (7)" % len(expected))
    wrong = [p for p in expected if p not in nn or hashlib.sha256(new.read(p)).hexdigest() != expected[p]]
    if wrong:
        errors.append("%d of the round's files are missing or not the merged ones: %s" % (len(wrong), ", ".join(wrong)))
    for p in expected:
        name = p.rsplit("/", 1)[-1]
        if name in SIZES and p in nn and png_size(new.read(p)) != SIZES[name]:
            errors.append("%s is %s, not %s" % (name, png_size(new.read(p)), SIZES[name]))
    font = "assets/aetherion/font/combat.json"
    if font in nn:
        try:
            doc = json.loads(new.read(font).decode("utf-8"))
            heights = sorted({p.get("height") for p in doc.get("providers", []) if "height" in p})
            print("combat glyphs: %d providers, heights %s" % (len(doc.get("providers", [])), heights))
        except ValueError as e:
            errors.append("combat.json does not parse: %s" % e)
    missing = sorted(p for p in ln if p not in nn)
    if missing:
        errors.append("%d files of the live pack are missing, e.g. %s" % (len(missing), ", ".join(missing[:5])))
    changed_round = [p for p in expected if p in ln and p in nn and ln[p].CRC != nn[p].CRC]
    new_round = [p for p in expected if p not in ln and p in nn]
    other_changed = sorted(p for p in ln if p in nn and p not in expected
                           and (ln[p].CRC != nn[p].CRC or ln[p].file_size != nn[p].file_size))
    other_new = sorted(p for p in nn if p not in ln and p not in expected)
    print("pack: live %d files, new %d files" % (len(ln), len(nn)))
    print("this round: %d of 7 files are the merged ones (%d changed, %d new against live)"
          % (7 - len(wrong), len(changed_round), len(new_round)))
    print("everything else: %d files unchanged, %d changed, %d new, %d missing"
          % (len([p for p in ln if p in nn and p not in expected]) - len(other_changed),
             len(other_changed), len(other_new), len(missing)))
    for label, rest in (("changed", other_changed), ("new", other_new)):
        if rest:
            print("note: %d other files %s (merged to main since the last pack round): %s%s"
                  % (len(rest), label, ", ".join(rest[:8]), " ..." if len(rest) > 8 else ""))
    if not changed_round and not new_round and not errors:
        print("note: none of the round's files differ from the live pack (the round is live already?)")
    for e in errors:
        print("!! " + e)
    return 1 if errors else 0


if __name__ == "__main__":
    if len(sys.argv) != 4:
        print(__doc__)
        sys.exit(2)
    sys.exit(main(*sys.argv[1:]))
