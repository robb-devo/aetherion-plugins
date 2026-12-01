#!/usr/bin/env python3
"""The served pack of the hub polish round (2026-12-01) against the live one, before it is swapped in.

  python3 pack_check.py <live.zip> <new.zip>

The new pack is built on the PC with build_served_pack.py from the live zip: it must be a sound zip, carry the hub
music (assets/aetherion/sounds/hub/hall_of_realms.ogg and the event hub.music in assets/aetherion/sounds.json) and
drop nothing the live pack has. Prints what is new and what changed; exit 0 when it may go live.
"""
import hashlib
import json
import sys
import zipfile

MUSIC = "assets/aetherion/sounds/hub/hall_of_realms.ogg"
SOUNDS = "assets/aetherion/sounds.json"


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
        zl, old = entries(live)
        zn, now = entries(new)
    except (OSError, zipfile.BadZipFile) as e:
        print("!! pack: %s" % e)
        return 1
    problems = []
    if "pack.mcmeta" not in now:
        problems.append("no pack.mcmeta")
    if MUSIC not in now or zn.getinfo(MUSIC).file_size < 500000:
        problems.append("no hub music (%s)" % MUSIC)
    try:
        event = json.loads(zn.read(SOUNDS).decode("utf-8-sig")).get("hub.music") or {}
        sound = (event.get("sounds") or [{}])[0]
        if sound.get("name") != "aetherion:hub/hall_of_realms" or sound.get("stream") is not True:
            problems.append("sounds.json: hub.music is %s" % event)
    except (KeyError, ValueError) as e:
        problems.append("sounds.json: %s" % e)
    added = sorted(set(now) - set(old))
    removed = sorted(set(old) - set(now))
    changed = sorted(n for n in set(now) & set(old) if now[n] != old[n])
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
