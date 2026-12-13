#!/usr/bin/env python3
"""The served pack of round tool3d (2026-12-13) against the live one, before the swap.

  python3 pack_check.py <live.zip> <new.zip> <expected.sha256> <overrides.json>

The new pack is built on the PC with build_served_pack.py from the live one. This round brings the tools in the hand
as 3D models (PR 423): 30 models and textures under aetherion:item/tool, and the 30 item models the live material
files name for the tools' CustomModelData (minecraft:item/<tool>), which now only point at them; the Journal's
bookmark-name font jrn_y22 (PR 421); and the status tile that grows into the top-left screen corner (PR 424): its four
plates (carrier textures) and the carrier font, which the build puts into the 1.21.1 overlay (v1_21_1/) and the six
HUD overlays (ae_hud_*). expected.sha256 names those 102 files with the sha256 they have in the merged
tree: the new pack must hold exactly those bytes. overrides.json holds the 31 tool rows (material, CustomModelData,
model) that must lead there (the Wooden Rod 2601 shows the first rod) and, kept from the rounds before (they must
still be there), the farm and fish props' 81 turtle_scute rows and the gun's 4 echo_shard rows; sounds_gun.json, the
gun's 26 sound events. A CIT rule (OptiFine / CIT Resewn) on a tool material that would draw its own picture over the
tools, or an overlay that holds its own copy of a file of the round, stops the round too (each is listed). No file of
the live pack may be missing (gone.txt lists files allowed to leave: none this round): exit 1 otherwise, with EVERY
missing path listed. A file that differs although the round does not name it is reported as a note.
"""
import fnmatch
import hashlib
import json
import os
import re
import sys
import zipfile

N_FILES = 102
N_ROWS = 116

# The names the round's tools carry, by material (CustomItem, ForagingItems, FarmingItems, FishingItems): a CIT rule
# on that material whose name condition fits one of them would draw its own picture over the 3D model.
TOOL_NAMES = {
    "wooden_pickaxe": ("Simple Pickaxe",),
    "stone_pickaxe": ("Mining Pickaxe",),
    "iron_pickaxe": ("Iron Mining Pickaxe", "Temper's Pickaxe"),
    "diamond_pickaxe": ("Beginner's Pickaxe", "Diamond Mining Pickaxe"),
    "netherite_pickaxe": ("Netherite Mining Pickaxe", "Mythic Mining Pickaxe"),
    "wooden_sword": ("Simple Sword",),
    "stone_sword": ("Combat Sword",),
    "iron_sword": ("Iron Combat Sword",),
    "diamond_sword": ("Diamond Combat Sword",),
    "netherite_sword": ("Netherite Combat Sword", "Mythic Combat Sword"),
    "wooden_axe": ("Simple Axe", "Kindling Hatchet"),
    "iron_axe": ("Windfall Axe",),
    "diamond_axe": ("The Felling",),
    "netherite_axe": ("Canopy Cleaver", "The Worldroot"),
    "wooden_hoe": ("Simple Hoe", "Furrow Ledger"),
    "iron_hoe": ("Barnstorm Rake",),
    "diamond_hoe": ("The Haymaker",),
    "netherite_hoe": ("Threshlord Scythe", "The Verdant"),
    "fishing_rod": ("Wooden Rod", "Nibble Rod", "Ripple Rod", "The Keelhaul", "Abyssal Rod", "The Leviathan"),
}
# CIT keys that say how a rule draws, not which items it takes
CIT_DRAW_KEYS = {"type", "items", "matchitems", "texture", "model", "weight", "hand", "tile", "blend", "speed",
                 "rotation", "duration", "layer", "cap", "fade", "method"}


def load_json(z, name):
    return json.loads(z.read(name).decode("utf-8-sig"))


def canon(o):
    return json.dumps(o, sort_keys=True, separators=(",", ":"))


def norm(ref):
    """A model reference with its namespace (the game reads "item/x" as "minecraft:item/x")."""
    if not isinstance(ref, str):
        return ref
    return ref if ":" in ref else "minecraft:" + ref


def model_file(ref):
    ns, path = norm(ref).split(":", 1)
    return "assets/%s/models/%s.json" % (ns, path)


def cmd_rows(model):
    """{CustomModelData: model} of the rows that ask for the CustomModelData alone, and the other rows naming one."""
    alone = {}
    more = []
    for o in model.get("overrides", []):
        pred = o.get("predicate", {})
        if "custom_model_data" not in pred:
            continue
        if set(pred) == {"custom_model_data"}:
            alone[int(pred["custom_model_data"])] = norm(o.get("model"))
        else:
            more.append((int(pred["custom_model_data"]), pred, norm(o.get("model"))))
    return alone, more


def check_material(z, names, mpath, dpath, wanted, errors, notes, where):
    """The round's rows of one material in its item model (1.21.1) and its item definition (newer clients)."""
    ok = 0
    model = None
    try:
        model = load_json(z, mpath)
    except ValueError as e:
        errors.append("%s%s does not parse: %s" % (where, mpath, e))
    if model is not None:
        have, more = cmd_rows(model)
        for code, ref in wanted:
            if have.get(code) != norm(ref):
                errors.append("%s%s: CMD %d shows %s, not %s" % (where, mpath, code, have.get(code), ref))
            else:
                ok += 1
        mine = {c: norm(r) for c, r in wanted}
        for code, pred, ref in more:
            if code in mine and ref != mine[code]:
                notes.append("%s%s: CMD %d with %s shows %s (an older picture while that holds)"
                             % (where, mpath, code, canon(pred), ref))
    defs = False
    if dpath in names:
        try:
            entries = load_json(z, dpath).get("model", {}).get("entries", [])
            got = {(float(e.get("threshold")), norm(e.get("model", {}).get("model"))) for e in entries}
            missing = [(c, r) for c, r in wanted if (float(c), norm(r)) not in got]
            if missing:
                errors.append("%s%s (newer clients) lacks %d of the round's rows, e.g. CMD %d"
                              % (where, dpath, len(missing), missing[0][0]))
            else:
                defs = True
        except (ValueError, TypeError, AttributeError) as e:
            errors.append("%s%s does not read as an item definition: %s" % (where, dpath, e))
    return ok, defs


def cit_props(raw):
    props = {}
    for line in raw.decode("utf-8", "replace").splitlines():
        line = line.strip()
        if not line or line[0] in "#!":
            continue
        # CIT Resewn keys hold a colon themselves (components.minecraft:custom_name=...): "=" first
        if "=" in line:
            key, value = line.split("=", 1)
        elif ":" in line:
            key, value = line.split(":", 1)
        else:
            continue
        props[key.strip()] = value.strip()
    return props


def fits(value, text):
    """Does an OptiFine / CIT Resewn match value (pattern:, ipattern:, regex:, iregex:, or plain) fit the text?"""
    for prefix, case in (("ipattern:", False), ("pattern:", True), ("iregex:", False), ("regex:", True)):
        if value.startswith(prefix):
            body = value[len(prefix):]
            if "regex" in prefix:
                try:
                    return re.fullmatch(body, text, 0 if case else re.I) is not None
                except re.error:
                    return True
            return fnmatch.fnmatchcase(text if case else text.lower(), body if case else body.lower())
    return value == text or value.strip('"') == text


def cit_check(nn, new, by_material, errors, notes):
    """Every CIT rule that names one of the round's materials: it must leave the round's tools to their models."""
    hits = 0
    for path in sorted(p for p in nn if "/cit/" in p and p.endswith(".properties")):
        props = cit_props(new.read(path))
        items = props.get("items", props.get("matchItems", ""))
        mats = sorted({i.split(":", 1)[-1] for i in items.split()} & set(TOOL_NAMES) & set(by_material))
        if not mats:
            continue
        hits += 1
        narrow = {k: v for k, v in props.items()
                  if k.lower() not in CIT_DRAW_KEYS and not k.lower().startswith(("texture.", "model."))}
        if not narrow:
            errors.append("CIT %s covers every %s: it would draw its own picture over the round's tools"
                          % (path, ", ".join(mats)))
            continue
        bad = []
        for key, value in narrow.items():
            k = key.lower()
            if "custommodeldata" in k or "custom_model_data" in k:
                nums = re.findall(r"(\d+)(?:\s*-\s*(\d+))?", value)
                for m in mats:
                    for code, _ in by_material[m]:
                        inside = any(int(a) <= code <= int(b or a) for a, b in nums) if nums else fits(value, str(code))
                        if inside:
                            bad.append("%s CMD %d" % (m, code))
            elif "name" in k:
                for m in mats:
                    bad += ["%s '%s'" % (m, n) for n in TOOL_NAMES[m] if fits(value, n)]
        if bad:
            errors.append("CIT %s takes the round's tools (%s): it would draw its own picture over the 3D model"
                          % (path, ", ".join(sorted(set(bad))[:6])))
        else:
            notes.append("CIT %s on %s leaves the round's tools alone (%s)"
                         % (path, ", ".join(mats), "; ".join("%s=%s" % kv for kv in sorted(narrow.items()))[:160]))
    print("CIT: %d rules name one of the tools' materials" % hits)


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

    # the round's rows in the item models: the live pack's material files must name the tools' models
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
        ok, defs = check_material(new, nn, mpath, dpath, wanted, errors, notes, "")
        rows_ok += ok
        for code, ref in wanted:
            if model_file(ref) not in nn:
                errors.append("%s: CMD %d names %s, which is not in the pack" % (mpath, code, ref))
        if defs:
            defs_ok += 1
        elif dpath not in nn:
            defs_left.append(material)
        if mpath in ln:
            try:
                before = load_json(live, mpath)
                now = {canon(dict(o, model=norm(o.get("model")))) for o in load_json(new, mpath).get("overrides", [])}
                gone = [o for o in before.get("overrides", []) if canon(dict(o, model=norm(o.get("model")))) not in now]
                if gone:
                    errors.append("%s: %d overrides of the live pack are gone, e.g. %s" % (mpath, len(gone), canon(gone[0])))
            except ValueError:
                notes.append("the live %s does not parse" % mpath)

    # the tools' item models must lead to the round's tool models (the redirects of expected.sha256)
    tool_refs = sorted({norm(ref) for m, w in by_material.items() if m in TOOL_NAMES for _, ref in w})
    led = 0
    for ref in tool_refs:
        path = model_file(ref)
        try:
            parent = norm(load_json(new, path).get("parent")) if path in nn else None
        except ValueError:
            parent = None
        if parent and parent.startswith("aetherion:item/tool/") and model_file(parent) in nn:
            led += 1
        else:
            errors.append("%s does not lead to a tool model (parent %s)" % (path, parent))
    print("this round: %d of %d tool item models lead to aetherion:item/tool" % (led, len(tool_refs)))

    # CIT rules (clients with CIT Resewn / OptiFine, Robb's modpack) on the tools' materials
    cit_check(nn, new, by_material, errors, notes)

    # overlays: a copy of a round file in an overlay would hide the round's file from the clients that read it
    try:
        overlays = [e.get("directory") for e in load_json(new, "pack.mcmeta").get("overlays", {}).get("entries", [])]
    except (KeyError, ValueError, AttributeError):
        overlays = []
    overlays = [o for o in overlays if o]
    shadowed = 0
    for d in overlays:
        for p, h in sorted(expected.items()):
            op = "%s/%s" % (d, p)
            if op in nn:
                shadowed += 1
                if hashlib.sha256(new.read(op)).hexdigest() != h:
                    errors.append("overlay %s holds its own %s: its clients would not see the round's" % (d, p))
        for material, wanted in sorted(by_material.items()):
            mpath = "%s/assets/minecraft/models/item/%s.json" % (d, material)
            dpath = "%s/assets/minecraft/items/%s.json" % (d, material)
            if mpath in nn:
                shadowed += 1
                check_material(new, nn, mpath, dpath, wanted, errors, notes, "overlay ")
            elif dpath in nn:
                shadowed += 1
                notes.append("overlay %s has its own %s (newer clients)" % (d, dpath))
    print("overlays: %d (%s), %d copies of a round file or a material file in them"
          % (len(overlays), ", ".join(overlays), shadowed))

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
    print("kept: %d of %d gun sound events in place" % (len(gun) - len(off), len(gun)))

    # files allowed to leave the pack (gone.txt beside this script; empty this round)
    gone = {l.strip() for l in open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "gone.txt"),
                                     encoding="ascii") if l.strip()}
    left_gone = sorted(p for p in gone if p in nn)
    if left_gone:
        notes.append("%d of the %d files of gone.txt are still in the new pack, e.g. %s" % (len(left_gone), len(gone), left_gone[0]))
    missing_live = sorted(p for p in ln if p not in nn and p not in gone)
    print("allowed to leave (gone.txt): %d of %d left the pack" % (len([p for p in gone if p in ln and p not in nn]), len(gone)))
    if missing_live:
        errors.append("%d files of the live pack are missing: %s" % (len(missing_live), ", ".join(missing_live[:400])))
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
