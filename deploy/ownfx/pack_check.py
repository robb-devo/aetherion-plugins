#!/usr/bin/env python3
"""The served pack of round ownfx (2026-12-13, PR 441) against the live one, before the swap.

  python3 pack_check.py <live.zip> <new.zip> <expected.sha256> <gone.txt>

The new pack is built on the PC with build_served_pack.py from the live one and the same main as the jars.
expected.sha256 names the round's 27 files with the bytes they have in main: the vfx font (three new sprites smoke,
drop, bubble) and our paint for the 23 particles the client draws by itself (textures/particle). gone.txt names the
16 synthesized sounds that leave the pack. The merged sounds.json must point the 16 events (ui, combat, boss, hub
bell/chime/horn) at recorded game sounds. A text file also counts when only its line ends differ. Stops (exit 1) when
a round file is missing or not main's, a sound event of the round still names a file of ours, a file of the live
pack is missing that gone.txt does not name, or the new zip is damaged. Everything else is a note.
"""
import hashlib
import json
import sys
import zipfile

N_FILES = 27
N_GONE = 16
# the events whose synthesized files leave: each must name a recorded sound of the game now
ROUND_EVENTS = ("ui.click", "ui.open", "ui.confirm", "ui.deny", "ui.quest_ping", "ui.levelup", "combat.slash",
                "combat.heavy", "combat.ring", "boss.telegraph", "boss.impact", "boss.rune", "boss.appear",
                "hub.bell", "hub.chime", "hub.horn")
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
        errors.append("%d of the %d synthesized sounds are still in the pack: %s" % (len(still), len(gone), ", ".join(still)))

    # the sound events: the round's 16 on recorded game sounds; every other file our events name must be in the zip
    try:
        events = json.loads(new.read("assets/aetherion/sounds.json").decode("utf-8-sig"))
    except (KeyError, ValueError) as e:
        events = {}
        errors.append("assets/aetherion/sounds.json unreadable: %s" % e)
    synth = []
    for ev in ROUND_EVENTS:
        sounds = events.get(ev, {}).get("sounds", [])
        if not sounds or any(not (isinstance(x, dict) and x.get("type") == "event"
                                  and str(x.get("name", "")).startswith("minecraft:")) for x in sounds):
            synth.append(ev)
    if synth:
        errors.append("%d sound events of the round do not name a recorded game sound: %s" % (len(synth), ", ".join(synth)))
    lost = []
    for ev, body in sorted(events.items()):
        for x in body.get("sounds", []) if isinstance(body, dict) else []:
            name = x.get("name") if isinstance(x, dict) else x
            if not isinstance(name, str) or (isinstance(x, dict) and x.get("type") == "event"):
                continue
            ns, _, path = name.partition(":") if ":" in name else ("minecraft", "", name)
            if ns == "aetherion" and "assets/aetherion/sounds/%s.ogg" % path not in nn:
                lost.append("%s -> %s" % (ev, name))
    if lost:
        notes.append("%d events name an aetherion file the pack does not have (silent, as before?): %s"
                     % (len(lost), ", ".join(lost[:10])))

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
    print("this round (own fx, PR 441): %d of %d files are main's (%d changed, %d new against live); "
          "synthesized sounds: %d of %d left the pack, %d round sound events on recorded sounds"
          % (len(expected) - len(wrong), N_FILES, len(changed_round), len(new_round),
             len([p for p in gone if p in ln and p not in nn]), len(gone), len(ROUND_EVENTS) - len(synth)))
    print("overlays: %d (%s)" % (len(overlays), ", ".join(overlays)))
    print("everything else: %d files unchanged, %d changed, %d new, %d missing"
          % (len(others) - len(other_changed), len(other_changed), len(other_new), len(missing)))
    for label, rest in (("changed", other_changed), ("new", other_new)):
        if rest:
            notes.append("%d other files %s: %s%s" % (len(rest), label, ", ".join(rest[:8]), " ..." if len(rest) > 8 else ""))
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
