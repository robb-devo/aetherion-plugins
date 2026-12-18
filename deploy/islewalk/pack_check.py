#!/usr/bin/env python3
"""The served pack of round islewalk (2026-12-18, the island walked through) against the live one, before the swap.

  python3 pack_check.py <live.zip> <new.zip> <pack_expected.json>

The new pack is built on the PC with build_served_pack.py from the live one (served since round questplaces, built at
main ac252cb4; round vexfirst changed no served pack) and the same main as the jars (a4afb63e).
pack_expected.json (made in the cloud from main ac252cb4..a4afb63e; rehearsed there with both trees' build_served_pack.py)
names:
  files      the 134 files of the repo pack the round brings, as build_served_pack.py copies them, with the bytes
             they have in main: 91 world models and 31 world textures (the crane, the toll, Vince's house and
             machines, the Hollow's props, the shipwrights' tools, the dim lamps *_dim and lantern_glass_dim.png, the
             flags' wave_*.png), the 6 NPC key sounds (sounds/npc/key), the Undercroft's map sheet
             (textures/font/map/deep_hall.png), and in the 1.21.1 overlay (newer_clients.py moves them there) the two
             cloth shaders rendertype_entity_translucent_cull / rendertype_item_entity_translucent_cull (.vsh, .json)
             and the minimap's font map.json;
  gone       files of the repo pack main removed since: the 4 old NPC talk sounds sounds/npc/talk_*.ogg (renamed to
             the key sounds; their events point at sounds/npc/key now);
  overrides  new item rows (none this round);
  plates     the bar plates' font providers of round deep: every minecraft:default font of the pack (base and
             overlays) must still hold them;
  sound_events  events of ours that must be in the merged assets/aetherion/sounds.json, every aetherion: sound of
             them a file of the pack (the NPCs' key strokes, Quests NpcVoice and Pit HubGreeter).
A text file also counts when only its line ends differ (a Windows checkout). Stops (exit 1) when a round file is
missing or not main's, a plate provider is missing, a sound event or its file is missing, any event still names a
removed sound file, a file of the live pack is missing that gone does not name, or the new zip is damaged.
Everything else is a note.
"""
import hashlib
import json
import sys
import zipfile

TEXT = (".json", ".vsh", ".fsh", ".glsl", ".mcmeta", ".properties", ".txt")
N_FILES = 134
N_OVERRIDES = 0


def sha(data):
    return hashlib.sha256(data).hexdigest()


def same_bytes(path, data, want):
    if sha(data) == want:
        return True
    return path.endswith(TEXT) and sha(data.replace(b"\r\n", b"\n")) == want


def load_json(z, name):
    return json.loads(z.read(name).decode("utf-8-sig"))


def ns_path(ref, kind, ext):
    """'aetherion:item/deep/x' -> ('aetherion', 'assets/aetherion/<kind>/item/deep/x<ext>')"""
    ns, _, path = ref.partition(":") if ":" in ref else ("minecraft", "", ref)
    return ns, "assets/%s/%s/%s%s" % (ns, kind, path, ext)


def main(live_path, new_path, expected_path):
    live = zipfile.ZipFile(live_path)
    new = zipfile.ZipFile(new_path)
    errors, notes = [], []
    bad = new.testzip()
    if bad:
        errors.append("the new zip is damaged at %s" % bad)
    ln = {i.filename: i for i in live.infolist() if not i.is_dir()}
    nn = {i.filename: i for i in new.infolist() if not i.is_dir()}
    with open(expected_path, encoding="utf-8") as f:
        exp = json.load(f)

    # 1. the round's files, main's bytes
    files = exp["files"]
    if len(files) != N_FILES:
        errors.append("pack_expected.json names %d files, not %d" % (len(files), N_FILES))
    wrong = [p for p in sorted(files) if p not in nn or not same_bytes(p, new.read(p), files[p])]
    if wrong:
        errors.append("%d of the round's files are missing or not main's: %s%s"
                      % (len(wrong), ", ".join(wrong[:12]), " ..." if len(wrong) > 12 else ""))
    crlf = [p for p in files if p in nn and p not in wrong and sha(new.read(p)) != files[p]]
    if crlf:
        notes.append("%d round files differ only in their line ends (CRLF): %s" % (len(crlf), ", ".join(crlf[:4])))

    # 2. what the round's models name: every texture and parent of ours must be in the pack
    holes = []
    for p in sorted(files):
        if not (p.endswith(".json") and "/models/" in p) or p not in nn:
            continue
        try:
            model = load_json(new, p)
        except ValueError:
            holes.append("%s (not JSON)" % p)
            continue
        refs = [("textures", ".png", t) for t in (model.get("textures") or {}).values()
                if isinstance(t, str) and not t.startswith("#")]
        if isinstance(model.get("parent"), str):
            refs.append(("models", ".json", model["parent"]))
        for kind, ext, ref in refs:
            ns, path = ns_path(ref, kind, ext)
            if ns != "minecraft" and path not in nn:
                holes.append("%s -> %s" % (p.rsplit("/", 1)[-1], ref))
    if holes:
        errors.append("%d references of the round's models are not in the pack: %s%s"
                      % (len(holes), ", ".join(holes[:10]), " ..." if len(holes) > 10 else ""))

    # 3. the new gui_icons rows: an override of their vanilla item's model, pointing at a model the pack has
    rows = exp["overrides"]
    if len(rows) != N_OVERRIDES:
        errors.append("pack_expected.json names %d new rows, not %d" % (len(rows), N_OVERRIDES))
    models = {}
    lost, nomodel = [], []
    for material, cmd, ref in rows:
        name = "assets/minecraft/models/item/%s.json" % material
        if material not in models:
            try:
                models[material] = {o.get("predicate", {}).get("custom_model_data"): o.get("model")
                                    for o in load_json(new, name).get("overrides", [])}
            except (KeyError, ValueError):
                models[material] = {}
        if models[material].get(cmd) != ref:
            lost.append("%s %d" % (material, cmd))
        ns, path = ns_path(ref, "models", ".json")
        if ns != "minecraft" and path not in nn:
            nomodel.append("%s %d -> %s" % (material, cmd, ref))
    if lost:
        errors.append("%d new rows are not an override of their item: %s%s"
                      % (len(lost), ", ".join(lost[:10]), " ..." if len(lost) > 10 else ""))
    if nomodel:
        errors.append("%d new rows name a model the pack does not have: %s%s"
                      % (len(nomodel), ", ".join(nomodel[:10]), " ..." if len(nomodel) > 10 else ""))
    # clients from 1.21.4 on read assets/minecraft/items (newer_clients.py builds them from the overrides)
    later = []
    for material in sorted({m for m, _, _ in rows}):
        name = "assets/minecraft/items/%s.json" % material
        if name not in nn:
            later.append("%s (no definition: shown as vanilla there)" % material)
            continue
        try:
            entries = load_json(new, name).get("model", {}).get("entries", [])
            have = {int(e.get("threshold", -1)) for e in entries}
        except (ValueError, AttributeError, TypeError):
            have = set()
        miss = [c for m, c, _ in rows if m == material and c not in have]
        if miss:
            later.append("%s (%d rows missing)" % (material, len(miss)))
    if later:
        notes.append("clients from 1.21.4 on: %d materials without all new rows: %s" % (len(later), ", ".join(later)))

    # 4. the bar plates in every minecraft:default font (base and overlays)
    fonts = sorted(p for p in nn if p.endswith("assets/minecraft/font/default.json"))
    if not fonts:
        errors.append("no minecraft:default font in the pack")
    for p in fonts:
        try:
            providers = load_json(new, p).get("providers", [])
        except ValueError:
            errors.append("%s is not JSON" % p)
            continue
        for want in exp["plates"]:
            got = [q for q in providers if q.get("file") == want["file"]]
            if len(got) != 1 or got[0].get("chars") != want["chars"] or got[0].get("height") != want["height"] \
                    or got[0].get("ascent") != want["ascent"]:
                errors.append("%s: the provider of %s is %s" % (p, want["file"].rsplit("/", 1)[-1],
                                                                "missing" if not got else "not main's"))
        for want in exp["plates"]:
            _, img = ns_path(want["file"], "textures", "")
            if img not in nn:
                errors.append("the plate image %s is not in the pack" % img)

    # 4b. the sound events of the round point at files of the pack, and no event names a sound file main removed
    sounds_name = "assets/aetherion/sounds.json"
    if sounds_name not in nn:
        errors.append("the pack has no %s" % sounds_name)
    else:
        try:
            events = load_json(new, sounds_name)
        except ValueError:
            events = None
            errors.append("%s is not JSON" % sounds_name)
        if events is not None:
            for ev in exp.get("sound_events", []):
                if ev not in events:
                    errors.append("sound event aetherion:%s is not in sounds.json" % ev)
            nofile = []
            for ev, body in sorted(events.items()):
                for snd in (body or {}).get("sounds", []):
                    if isinstance(snd, dict):
                        if snd.get("type", "file") != "file":
                            continue
                        name = snd.get("name", "")
                    else:
                        name = snd
                    if not isinstance(name, str) or not name.startswith("aetherion:"):
                        continue
                    rel = name.split(":", 1)[1]
                    gone_file = "assets/aetherion/sounds/%s.ogg" % rel in exp["gone"]
                    if ev not in exp.get("sound_events", []) and not gone_file:
                        continue
                    if "assets/aetherion/sounds/%s.ogg" % rel not in nn:
                        nofile.append("%s -> %s" % (ev, name))
            if nofile:
                errors.append("%d sound events name a file the pack does not have: %s" % (len(nofile), ", ".join(nofile[:10])))

    # 5. nothing of the live pack lost but what main deleted
    gone = set(exp["gone"])
    missing = sorted(p for p in ln if p not in nn and p not in gone)
    if missing:
        errors.append("%d files of the live pack are missing: %s" % (len(missing), ", ".join(missing[:60])))
    still = sorted(p for p in gone if p in nn)
    if still:
        errors.append("%d files main deleted are still in the pack: %s" % (len(still), ", ".join(still[:10])))

    changed_round = [p for p in files if p in ln and p in nn and ln[p].CRC != nn[p].CRC]
    new_round = [p for p in files if p not in ln and p in nn]
    others = [p for p in ln if p in nn and p not in files]
    other_changed = sorted(p for p in others if ln[p].CRC != nn[p].CRC or ln[p].file_size != nn[p].file_size)
    other_new = sorted(p for p in nn if p not in ln and p not in files)
    print("pack: live %d files, new %d files" % (len(ln), len(nn)))
    print("this round (world models, cloth shaders, key sounds, the Undercroft map): %d of %d files are main's (%d changed, %d new against live); %d of %d new "
          "rows are overrides; plates in %d default fonts"
          % (len(files) - len(wrong), N_FILES, len(changed_round), len(new_round), len(rows) - len(lost),
             len(rows), len(fonts)))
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
    if len(sys.argv) != 4:
        print(__doc__)
        sys.exit(2)
    try:
        sys.exit(main(*sys.argv[1:]))
    except (OSError, zipfile.BadZipFile, KeyError, ValueError) as e:
        print("!! pack_check: %s: %s" % (type(e).__name__, e))
        sys.exit(1)
