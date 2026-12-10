#!/usr/bin/env python3
"""The served pack of the armour round (2026-12-10, PR 380) against the live one, before the swap.

  python3 pack_check.py <live.zip> <new.zip> <expected.sha256>

The new pack is built on the PC with build_served_pack.py from the live zip. This round brings:
  the icons     152 armour icons in assets/minecraft/textures/item, redrawn in 16x16
  the worn look 152 trim textures in assets/aetherion/textures/trims (64x32), wrapped from the same drawings
  and takes     the old CIT armour rules (citresewn/cit/aetherion_armor, optifine/cit/aetherion_armor)
expected.sha256 names every one of the 304 pictures with the sha256 it has in the merged tree: the new pack must
hold exactly those bytes. Each icon must still have its item model. No other file of the live pack may be
missing: exit 1 otherwise. A file that differs although the round does not name it is reported as a note (it is
something merged to main since the last pack round). The report is short: counts, no long file lists.
"""
import hashlib
import struct
import sys
import zipfile

CIT = ("assets/minecraft/citresewn/cit/aetherion_armor/", "assets/minecraft/optifine/cit/aetherion_armor/")
ICON = "assets/minecraft/textures/item/"
TRIM = "assets/aetherion/textures/trims/"


def png_size(data):
    if data[:8] != b"\x89PNG\r\n\x1a\n" or data[12:16] != b"IHDR":
        return None
    return struct.unpack(">II", data[16:24])


def main(live_path, new_path, expected_path):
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
    trims = sorted(p for p in expected if p.startswith(TRIM))
    if len(icons) != 152 or len(trims) != 152 or len(expected) != 304:
        errors.append("expected.sha256 names %d icons and %d trim textures (152 and 152)" % (len(icons), len(trims)))

    wrong = [p for p in expected if p not in nn or hashlib.sha256(new.read(p)).hexdigest() != expected[p]]
    if wrong:
        errors.append("%d of the round's pictures are missing or not the merged ones, e.g. %s" % (len(wrong), ", ".join(wrong[:3])))
    size_bad = [p for p in icons if p in nn and png_size(new.read(p)) != (16, 16)]
    size_bad += [p for p in trims if p in nn and png_size(new.read(p)) != (64, 32)]
    if size_bad:
        errors.append("%d pictures have the wrong size, e.g. %s" % (len(size_bad), ", ".join(size_bad[:3])))
    no_model = []
    for p in icons:
        name = p[len(ICON):-4]
        m = "assets/minecraft/models/item/%s.json" % name
        if m not in nn or ("item/%s\"" % name).encode() not in new.read(m):
            no_model.append(name)
    if no_model:
        errors.append("%d icons have no item model that shows them, e.g. %s" % (len(no_model), ", ".join(no_model[:3])))

    cit_live = [p for p in ln if p.startswith(CIT)]
    cit_new = [p for p in nn if p.startswith(CIT)]
    if cit_new:
        errors.append("%d files of the old CIT armour rules are still in the new pack" % len(cit_new))
    missing = sorted(p for p in ln if p not in nn and not p.startswith(CIT))
    if missing:
        errors.append("%d files of the live pack are missing, e.g. %s" % (len(missing), ", ".join(missing[:5])))

    changed_round = [p for p in expected if p in ln and p in nn and ln[p].CRC != nn[p].CRC]
    new_round = [p for p in expected if p not in ln and p in nn]
    other_changed = sorted(p for p in ln if p in nn and p not in expected
                           and (ln[p].CRC != nn[p].CRC or ln[p].file_size != nn[p].file_size))
    other_new = sorted(p for p in nn if p not in ln and p not in expected)

    print("pack: live %d files, new %d files" % (len(ln), len(nn)))
    print("armour icons: %d of 152 are the merged 16x16 ones (%d changed, %d new against live)"
          % (len(icons) - len([p for p in wrong if p in icons]),
             len([p for p in changed_round if p in icons]), len([p for p in new_round if p in icons])))
    print("worn look: %d of 152 trim textures are the merged ones (%d changed, %d new against live)"
          % (len(trims) - len([p for p in wrong if p in trims]),
             len([p for p in changed_round if p in trims]), len([p for p in new_round if p in trims])))
    print("old CIT armour rules: %d files in the live pack, %d in the new one" % (len(cit_live), len(cit_new)))
    print("everything else: %d files unchanged, %d changed, %d new, %d missing"
          % (len([p for p in ln if p in nn and p not in expected]) - len(other_changed),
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
    if len(sys.argv) != 4:
        print(__doc__)
        sys.exit(2)
    sys.exit(main(*sys.argv[1:]))
