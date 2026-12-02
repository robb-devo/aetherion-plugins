#!/usr/bin/env python3
"""The served pack of the first-minutes round (2026-12-02, PR #234) against the live one, before it is swapped in.

  python3 pack_check.py <live.zip> <new.zip>

The new pack is built on the PC with build_served_pack.py from the live zip. This round adds the casino's art:
three menu pages (font/gui_aetherion_casino*.png, glyphs E02D-E02F appended to every minecraft:default font) and
19 menu items (item/gui/casino_*: model, texture, most with an .mcmeta animation) with their overrides on eleven
stained glass panes and gold_block (CMD 8500-8522) in the item model and in the item definition for newer clients.
Nothing else may be new, changed or missing: exit 1 then. Prints what changed; exit 0 when it may go live.
"""
import hashlib
import json
import sys
import zipfile

CASINO = {
    "black_stained_glass_pane": {8500: "bulb_off"},
    "yellow_stained_glass_pane": {8501: "bulb_gold", 8510: "lamp_yellow", 8521: "felt_won"},
    "orange_stained_glass_pane": {8502: "bulb_amber"},
    "red_stained_glass_pane": {8503: "bulb_red", 8512: "lamp_red"},
    "white_stained_glass_pane": {8504: "bulb_white"},
    "magenta_stained_glass_pane": {8505: "bulb_pink", 8514: "lamp_magenta"},
    "purple_stained_glass_pane": {8506: "bulb_purple"},
    "lime_stained_glass_pane": {8507: "bulb_lime", 8513: "lamp_lime"},
    "light_blue_stained_glass_pane": {8508: "bulb_sky", 8511: "lamp_aqua"},
    "gray_stained_glass_pane": {8515: "lamp_off", 8522: "veil"},
    "light_gray_stained_glass_pane": {8520: "reel_blank"},
    "gold_block": {8516: "lamp_win"},
}
# the art that only shows one frame (no .mcmeta)
STILL = {"bulb_off", "lamp_off", "reel_blank", "veil"}
PAGES = {
    "minecraft:font/gui_aetherion_casino.png": "",
    "minecraft:font/gui_aetherion_casino_slots.png": "",
    "minecraft:font/gui_aetherion_casino_roulette.png": "",
}
NAMES = sorted(n for table in CASINO.values() for n in table.values())
NEW_FILES = set()
for n in NAMES:
    NEW_FILES.add("assets/aetherion/models/item/gui/casino_%s.json" % n)
    NEW_FILES.add("assets/aetherion/textures/item/gui/casino_%s.png" % n)
    if n not in STILL:
        NEW_FILES.add("assets/aetherion/textures/item/gui/casino_%s.png.mcmeta" % n)
for f in PAGES:
    NEW_FILES.add("assets/minecraft/textures/" + f.split(":", 1)[1])
ITEM_MODELS = {"assets/minecraft/models/item/%s.json" % m: m for m in CASINO}
ITEM_DEFS = {"assets/minecraft/items/%s.json" % m: m for m in CASINO}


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


def want(material):
    return {cmd: "aetherion:item/gui/casino_" + n for cmd, n in CASINO[material].items()}


def check_model(zn, now, name, problems):
    """A new casino model: names a texture of ours that is in the pack."""
    try:
        m = load(zn, name)
    except (KeyError, ValueError) as e:
        problems.append("%s: %s" % (name, e))
        return
    refs = [r for r in m.get("textures", {}).values() if not r.startswith("#")]
    if not refs:
        problems.append("%s names no texture" % name)
    for ref in refs:
        space, _, path = ns(ref).partition(":")
        if space != "minecraft" and "assets/%s/textures/%s.png" % (space, path) not in now:
            problems.append("%s: texture %s is not in the pack" % (name.rsplit("/", 1)[-1], ref))


def check_mcmeta(zn, name, problems):
    try:
        a = load(zn, name)["animation"]
        assert a.get("frametime", 1) >= 1
    except (KeyError, ValueError, AssertionError, TypeError) as e:
        problems.append("%s: no usable animation (%s)" % (name, e))


def check_font(zl, zn, name, problems):
    try:
        old, new = load(zl, name).get("providers", []), load(zn, name).get("providers", [])
    except (KeyError, ValueError) as e:
        problems.append("%s: %s" % (name, e))
        return
    added = [p for p in new if p not in old]
    if [p for p in new if p in old] != old:
        problems.append("%s: providers of the live pack differ or are missing" % name)
    got = {p.get("file"): "".join(p.get("chars", [])) for p in added if p.get("type") == "bitmap"}
    if got != PAGES or len(added) != len(PAGES):
        problems.append("%s: added %s, want the three casino pages" % (name, sorted(got)))


def overrides(z, name):
    return [(o.get("predicate", {}), ns(o.get("model", ""))) for o in load(z, name).get("overrides", [])]


def check_item_model(zl, zn, name, problems):
    m = ITEM_MODELS[name]
    try:
        old, new = overrides(zl, name), overrides(zn, name)
    except (KeyError, ValueError) as e:
        problems.append("%s item model: %s" % (m, e))
        return
    mine = want(m)
    ours = [(p, r) for p, r in new if p.get("custom_model_data") in mine and set(p) == {"custom_model_data"}]
    rest = [(p, r) for p, r in new if (p, r) not in ours]
    if rest != old:
        problems.append("%s item model: overrides other than the casino's differ from the live pack" % m)
    got = {p["custom_model_data"]: r for p, r in ours}
    if got != mine:
        problems.append("%s item model: casino codes point at %s, want %s" % (m, got, mine))
    cmds = [p.get("custom_model_data", 0) for p, _r in new]
    old_cmds = [p.get("custom_model_data", 0) for p, _r in old]
    if old_cmds == sorted(old_cmds) and cmds != sorted(cmds):
        problems.append("%s item model: overrides are not in ascending order" % m)


def check_item_def(zl, zn, name, problems):
    m = ITEM_DEFS[name]

    def table(z):
        model = load(z, name)["model"]
        return model.get("fallback"), {e["threshold"]: ns(e["model"].get("model", "")) for e in model.get("entries", [])}
    try:
        fall_old, old = table(zl)
        fall_new, new = table(zn)
    except (KeyError, ValueError, TypeError, AttributeError) as e:
        problems.append("%s item definition: %s" % (m, e))
        return
    added = {k: v for k, v in new.items() if k not in old}
    if fall_old != fall_new or any(new.get(k) != v for k, v in old.items()):
        problems.append("%s item definition: entries other than the casino's differ from the live pack" % m)
    if added != {float(c): r for c, r in want(m).items()}:
        problems.append("%s item definition: new entries %s, want %s" % (m, added, want(m)))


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
    fonts = [n for n in changed if n.endswith("assets/minecraft/font/default.json")]
    for name in sorted(NEW_FILES):
        if name not in added:
            problems.append("%s is not new in the pack" % name)
        elif name.endswith(".json"):
            check_model(zn, now, name, problems)
        elif name.endswith(".mcmeta"):
            check_mcmeta(zn, name, problems)
    if "assets/minecraft/font/default.json" not in fonts:
        problems.append("the base minecraft:default font did not change (no casino pages)")
    for name in fonts:
        check_font(zl, zn, name, problems)
    for table, check in ((ITEM_MODELS, check_item_model), (ITEM_DEFS, check_item_def)):
        for name in sorted(table):
            if name not in changed:
                problems.append("%s did not change" % name)
            else:
                check(zl, zn, name, problems)
    expected = NEW_FILES | set(fonts) | set(ITEM_MODELS) | set(ITEM_DEFS)
    other = [n for n in added + changed if n not in expected]
    if other:
        problems.append("%d other files differ from the live pack, e.g. %s" % (len(other), ", ".join(other[:5])))
    if removed:
        problems.append("%d files of the live pack are missing, e.g. %s" % (len(removed), ", ".join(removed[:5])))
    print("pack: live %s (%d files) -> new %s (%d files): %d new, %d changed, %d removed"
          % (sha1(live)[:8], len(old), sha1(new)[:8], len(now), len(added), len(changed), len(removed)))
    print("   new: %d casino files (3 pages, %d models, %d textures, %d animations)"
          % (len(added), len(NAMES), len(NAMES), len(NAMES) - len(STILL)))
    for n in changed:
        print("   changed %s" % n)
    for p in problems:
        print("!! pack: " + p)
    return 1 if problems else 0


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit(__doc__)
    sys.exit(main(sys.argv[1], sys.argv[2]))
