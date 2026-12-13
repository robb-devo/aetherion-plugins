#!/usr/bin/env python3
"""The served pack of round codeclean (2026-12-13) against the live one, before the swap.

  python3 pack_check.py <live.zip> <new.zip> <expected.sha256> <gone.txt>

The new pack is built on the PC with build_served_pack.py from the live one and the same main as the jars. The
cleanup PRs (#425-#435) change no pack file; the pack part of this round is PR #432, the tab list as one ink-and-brass
panel with the hand-set pixel wordmark: expected.sha256 names its 25 files with the bytes they have in main (23 at the
pack root, the two rendertype_gui shaders under v1_21_1/, where newer_clients.py puts shaders/core). A text file
(.json .vsh .fsh .glsl .mcmeta .properties .txt) also counts when only its line ends differ (a deploy clone with
autocrlf). gone.txt names the 3 files of the old tab art that may leave the pack. Stops (exit 1) when a round file
is missing or not main's, when a file of the live pack is missing that gone.txt does not name, or when the new zip is
damaged. A copy of a round file in another overlay, other changed or new files and gone files still in the pack are
notes.
"""
import hashlib
import json
import sys
import zipfile

N_FILES = 25
N_GONE = 3
TEXT = (".json", ".vsh", ".fsh", ".glsl", ".mcmeta", ".properties", ".txt")


def sha(data):
    return hashlib.sha256(data).hexdigest()


def same_bytes(path, data, want):
    if sha(data) == want:
        return True
    return path.endswith(TEXT) and sha(data.replace(b"\r\n", b"\n")) == want


def main(live_path, new_path, expected_path, gone_path):
    live = zipfile.ZipFile(live_path)
    new = zipfile.ZipFile(new_path)
    errors, notes = [], []
    bad = new.testzip()
    if bad:
        errors.append("the new zip is damaged at %s" % bad)
    ln = {i.filename: i for i in live.infolist() if not i.is_dir()}
    nn = {i.filename: i for i in new.infolist() if not i.is_dir()}

    expected = {}
    for line in open(expected_path, encoding="ascii"):
        if line.strip():
            h, p = line.split(None, 1)
            expected[p.strip()] = h.lower()
    if len(expected) != N_FILES:
        errors.append("expected.sha256 names %d files, not %d" % (len(expected), N_FILES))
    wrong = [p for p in sorted(expected) if p not in nn or not same_bytes(p, new.read(p), expected[p])]
    if wrong:
        errors.append("%d of the round's files are missing or not main's: %s" % (len(wrong), ", ".join(wrong)))
    crlf = [p for p in expected if p in nn and sha(new.read(p)) != expected[p] and p not in wrong]
    if crlf:
        notes.append("%d round files differ only in their line ends (CRLF): %s" % (len(crlf), ", ".join(crlf[:4])))

    gone = [l.strip() for l in open(gone_path, encoding="ascii") if l.strip()]
    if len(gone) != N_GONE:
        errors.append("gone.txt names %d files, not %d" % (len(gone), N_GONE))
    still = [p for p in gone if p in nn]
    if still:
        notes.append("%d of the %d old tab files are still in the pack (unused): %s" % (len(still), len(gone), ", ".join(still)))

    # a round file shadowed in an overlay (which one wins depends on the overlay order): noted
    try:
        overlays = [e.get("directory") for e in json.loads(new.read("pack.mcmeta").decode("utf-8-sig"))
                    .get("overlays", {}).get("entries", []) if e.get("directory")]
    except (KeyError, ValueError, AttributeError):
        overlays = []
    shadow = []
    for p, h in sorted(expected.items()):
        base = p.split("/", 1)[1] if p.split("/", 1)[0] in overlays else p
        for d in overlays:
            op = "%s/%s" % (d, base)
            if op != p and op in nn and not same_bytes(op, new.read(op), h):
                shadow.append(op)
    if shadow:
        notes.append("%d overlay copies of a round file with other bytes: %s" % (len(shadow), ", ".join(shadow[:6])))

    missing = sorted(p for p in ln if p not in nn and p not in gone)
    if missing:
        errors.append("%d files of the live pack are missing: %s" % (len(missing), ", ".join(missing[:200])))
    changed_round = [p for p in expected if p in ln and p in nn and ln[p].CRC != nn[p].CRC]
    new_round = [p for p in expected if p not in ln and p in nn]
    others = [p for p in ln if p in nn and p not in expected]
    other_changed = sorted(p for p in others if ln[p].CRC != nn[p].CRC or ln[p].file_size != nn[p].file_size)
    other_new = sorted(p for p in nn if p not in ln and p not in expected)
    print("pack: live %d files, new %d files" % (len(ln), len(nn)))
    print("this round (tab panel, PR 432): %d of %d files are main's (%d changed, %d new against live); "
          "old tab art: %d of %d left" % (len(expected) - len(wrong), N_FILES, len(changed_round), len(new_round),
                                         len([p for p in gone if p in ln and p not in nn]), len(gone)))
    print("overlays: %d (%s)" % (len(overlays), ", ".join(overlays)))
    print("everything else: %d files unchanged, %d changed, %d new, %d missing"
          % (len(others) - len(other_changed), len(other_changed), len(other_new), len(missing)))
    for label, rest in (("changed", other_changed), ("new", other_new)):
        if rest:
            notes.append("%d other files %s: %s%s" % (len(rest), label, ", ".join(rest[:8]), " ..." if len(rest) > 8 else ""))
    if not changed_round and not new_round and not errors:
        notes.append("none of the round's files differ from the live pack (the tab panel is live already?)")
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
