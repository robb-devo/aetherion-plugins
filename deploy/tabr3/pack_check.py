#!/usr/bin/env python3
"""The served pack of tab-list round 3 (2026-12-06, PR #335) against the live one, before the swap.

  python3 pack_check.py <live.zip> <new.zip>

The new pack is built on the PC with build_served_pack.py from the live zip. This round brings the fonts
aetherion:tab, tab_name and tab_stat and their bitmaps in textures/font/tab/ (head plate with the wordmark, foot
plate, letters, icons). Every bitmap a tab font names must be in the new pack; the hub compass needs the carrier
font's radar glyphs (live since the MMO compass) in every overlay that has a carrier font; no file of the live pack
may be missing and no item model may lose an override: exit 1 otherwise. Everything else that differs is listed.
"""
import hashlib
import json
import sys
import zipfile

A = "assets/aetherion/"
FONTS = [A + "font/tab.json", A + "font/tab_name.json", A + "font/tab_stat.json", A + "font/tab_row.json"]
TEX = A + "textures/font/tab/"
NEED_TEX = ["head", "foot", "word_0", "word_1", "tab_name", "tab_stat", "icon_people", "icon_gem",
            "icon_ping_0", "icon_ping_1", "icon_ping_2", "icon_ping_3", "tab_row", "row_rule", "row_gem", "row_damage"]
GUI_SHADER = "v1_21_1/assets/minecraft/shaders/core/rendertype_gui.vsh"
PING_UNKNOWN = "assets/minecraft/textures/gui/sprites/icon/ping_unknown.png"
CARRIER = A + "font/carrier.json"
RADAR = (0xE740, 0xE747, 0xE9B3, 0xE9B4, 0xE750, 0xE751) + tuple(range(0xE748, 0xE750))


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
    try:
        model = json.loads(z.read(name).decode("utf-8-sig"))
    except (ValueError, KeyError):
        return None
    if not isinstance(model, dict):
        return None
    return {o.get("predicate", {}).get("custom_model_data") for o in model.get("overrides", [])
            if isinstance(o, dict)} - {None}


def chars_of(font):
    out = set()
    for p in font.get("providers", []):
        for row in p.get("chars", []) or []:
            out.update(ord(c) for c in row)
        for c in (p.get("advances") or {}):
            out.add(ord(c))
    return out


def main(live, new):
    try:
        zo, old = entries(live)
        z, now = entries(new)
    except (OSError, zipfile.BadZipFile) as e:
        print("!! pack: %s" % e)
        return 1
    problems, notes = [], []
    if "pack.mcmeta" not in now:
        problems.append("no pack.mcmeta")
    added = sorted(set(now) - set(old))
    removed = sorted(set(old) - set(now))
    changed = sorted(n for n in set(now) & set(old) if now[n] != old[n])
    for n in NEED_TEX:
        if TEX + n + ".png" not in now:
            problems.append("%s%s.png is missing" % (TEX, n))
    for f in FONTS:
        if f not in now:
            problems.append("%s is missing" % f)
            continue
        try:
            font = json.loads(z.read(f).decode("utf-8-sig"))
        except ValueError:
            problems.append("%s cannot be read" % f)
            continue
        files = [p["file"] for p in font.get("providers", []) if p.get("type") == "bitmap"]
        for fl in files:
            ns, path = fl.split(":", 1) if ":" in fl else ("minecraft", fl)
            if "assets/%s/textures/%s" % (ns, path) not in now:
                problems.append("%s names %s, not in the pack" % (f.rsplit("/", 1)[-1], fl))
        notes.append("%s: %d bitmaps, all there" % (f.rsplit("/", 1)[-1], len(files)))
    if GUI_SHADER not in now:
        problems.append("%s is missing" % GUI_SHADER)
    elif b"TAB_ROW" not in z.read(GUI_SHADER):
        problems.append("the gui shader is not this round's")
    else:
        notes.append("the gui shader drops the tab frame (1.21.1 overlay)")
    if PING_UNKNOWN not in now:
        problems.append("%s is missing" % PING_UNKNOWN)
    fonts = sorted(n for n in now if n == CARRIER or n.endswith("/" + CARRIER))
    for n in fonts:
        try:
            have = chars_of(json.loads(z.read(n).decode("utf-8-sig")))
        except ValueError:
            problems.append("%s cannot be read" % n)
            continue
        miss = [hex(c) for c in RADAR if c not in have]
        if miss:
            problems.append("%s lacks the compass glyphs %s" % (n, ", ".join(miss)))
    if fonts:
        notes.append("the carrier font has the compass glyphs in %d places" % len(fonts))
    else:
        problems.append("no carrier font at all")
    if removed:
        problems.append("%d files of the live pack are missing, e.g. %s" % (len(removed), ", ".join(removed[:5])))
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
            lost.append("%s loses %d overrides" % (n, len(before - after)))
    if lost:
        problems.append("item models lose what hangs on them: " + "; ".join(lost[:6]))
    print("pack: live %s (%d files) -> new %s (%d files): %d new, %d changed, %d removed"
          % (sha1(live)[:8], len(old), sha1(new)[:8], len(now), len(added), len(changed), len(removed)))
    for n in notes:
        print("   " + n)
    shown = added + changed
    for n in shown[:40]:
        print("   %s %s" % ("new" if n in added else "changed", n))
    if len(shown) > 40:
        print("   ... %d more" % (len(shown) - 40))
    for p in problems:
        print("!! pack: " + p)
    return 1 if problems else 0


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit(__doc__)
    sys.exit(main(sys.argv[1], sys.argv[2]))
