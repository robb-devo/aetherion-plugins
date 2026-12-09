#!/usr/bin/env python3
"""The served pack of the combat strand (2026-12-09, PR 353) against the live one, before the swap.

  python3 pack_check.py <live.zip> <new.zip> [BossEngine.jar]

The new pack is built on the PC with build_served_pack.py from the live zip. This round brings:
  the boss bodies   every part of the jar's boss-bodies.json is one custom_model_data on the catalog's material
                    (music disc relic, 9101 and up) whose model and atlas must be in the pack
  the empty hand    9100 on golden axe, iron sword, bow, diamond sword and netherite sword: what a hidden boss holds
                    shows nothing
  six boss weapons  9001 Bridged Axe (golden axe), 9002 Warped Blade and 9004 Gravwell Cleaver (netherite sword),
                    9003 Skuldugery Shortbow (bow), 9005 Parity Gauntlets (netherite axe), 9006 Judgment Staff
                    (blaze rod)
No file of the live pack may be missing, no item model may lose an override, what went live before must still be
there, and every mob voice must still be an event on a recorded sound of the game: exit 1 otherwise. The report is
short: counts by folder, no file lists.
"""
import hashlib
import json
import sys
import zipfile

A = "assets/aetherion/"
ITEM = "assets/minecraft/models/item/%s.json"
EMPTY = 9100
HELD = ("golden_axe", "iron_sword", "bow", "diamond_sword", "netherite_sword")
WEAPONS = {"golden_axe": {9001: "bridged_axe"}, "netherite_sword": {9002: "warped_blade", 9004: "gravwell_cleaver"},
           "bow": {9003: "skuldugery_shortbow"}, "netherite_axe": {9005: "parity_gauntlets"},
           "blaze_rod": {9006: "judgment_staff"}}
SOUNDS = A + "sounds.json"
CARRIER = A + "font/carrier.json"
SHADERS = ("assets/minecraft/shaders/core/rendertype_text.vsh", "assets/minecraft/shaders/core/text.vsh")
SHADER_MARKS = (b"c.r == 77", b"c.r == 78", b"c.r == 79", b"p > 3.5", b"cardState == 3", b"c.r >= 80")
# what went live before this round must still be there
KEPT = [A + "models/item/world/pit_lamp_hang.json", A + "models/item/world/station_bell.json",
        A + "models/item/world/lamp.json", A + "models/item/mob/troll_body.json", A + "models/item/mob/kobold_body.json",
        A + "models/item/mob/rat_run.json", A + "models/item/world/lost_note.json",
        A + "models/item/quest/surveyor_table.json", A + "textures/font/carrier/banner_gem.png",
        "assets/minecraft/models/item/pet_biscuit.json", "assets/minecraft/textures/misc/pumpkinblur.png",
        A + "models/item/world/bird_sit.json", A + "models/item/world/world_map.json", A + "font/map.json",
        A + "textures/font/carrier/radar_ring.png", A + "models/item/world/mine_bench.json",
        A + "models/item/world/light_pillar.json", A + "font/jrn_hi_1.json"]
# the overrides of earlier rounds that must still answer
BEFORE = {"turtle_scute": {8401, 8453, 8477, 8480}, "armadillo_scute": {8322, 8326}, "disc_fragment_5": {8119},
          "popped_chorus_fruit": {8701, 8711, 8718, 8721, 8722}, "iron_nugget": {8611, 8612}}


def sha1(path):
    with open(path, "rb") as f:
        return hashlib.sha1(f.read()).hexdigest()


def entries(path):
    z = zipfile.ZipFile(path)
    bad = z.testzip()
    if bad is not None:
        raise SystemExit("!! %s: %s is damaged" % (path.rsplit("/", 1)[-1], bad))
    return z, {i.filename: i.CRC for i in z.infolist() if not i.is_dir()}


def in_overlays(names, path):
    """The copies of ``path`` inside overlays (never the one at the pack's root)."""
    return sorted(n for n in names if n.endswith("/" + path))


def is_item_model(name):
    return name.endswith(".json") and (name.startswith("assets/minecraft/models/item/")
                                       or "/assets/minecraft/models/item/" in name)


def read_json(z, name):
    try:
        data = json.loads(z.read(name).decode("utf-8-sig"))
    except (ValueError, KeyError):
        return None
    return data if isinstance(data, dict) else None


def override_list(z, name):
    """[(custom_model_data, model)] of an item model in file order; None when it cannot be read."""
    model = read_json(z, name)
    if model is None:
        return None
    out = []
    for o in model.get("overrides", []):
        if isinstance(o, dict) and isinstance(o.get("predicate"), dict):
            cmd = o["predicate"].get("custom_model_data")
            if cmd is not None:
                out.append((cmd, o.get("model", ""), len(o["predicate"])))
    return out


def answers(rows, cmd):
    """The model an item with exactly that custom_model_data shows: the last override at or below it that asks for
    nothing but the custom_model_data."""
    hit = None
    for value, model, keys in rows:
        if keys == 1 and value <= cmd:
            hit = model
    return hit


def path_of(ref, kind):
    """aetherion:item/boss/x -> assets/aetherion/<models|textures>/item/boss/x.<json|png>"""
    space, _, rest = ref.partition(":")
    if not rest:
        space, rest = "minecraft", ref
    return "assets/%s/%s/%s.%s" % (space, kind, rest, "json" if kind == "models" else "png")


def model_ok(z, now, ref, problems, what):
    """The model file of ``ref`` is in the pack and so is every texture it names. Returns its texture count."""
    path = path_of(ref, "models")
    if path not in now:
        problems.append("%s: the model %s is not in the pack" % (what, ref))
        return 0
    model = read_json(z, path)
    if model is None:
        problems.append("%s: %s cannot be read" % (what, path))
        return 0
    textures = [t for t in model.get("textures", {}).values() if isinstance(t, str) and not t.startswith("#")]
    for t in textures:
        if path_of(t, "textures") not in now:
            problems.append("%s: the texture %s is not in the pack" % (what, t))
    if not model.get("elements") and not model.get("parent"):
        problems.append("%s: %s has neither elements nor a parent" % (what, path))
    return len(textures)


def main(live, new, jar=None):
    try:
        zo, old = entries(live)
        z, now = entries(new)
    except (OSError, zipfile.BadZipFile) as e:
        print("!! pack: %s" % e)
        return 1
    problems = []
    notes = []
    if "pack.mcmeta" not in now:
        problems.append("no pack.mcmeta")
    added = sorted(set(now) - set(old))
    removed = sorted(set(old) - set(now))
    changed = sorted(n for n in set(now) & set(old) if now[n] != old[n])
    for m in KEPT:
        if m not in now and not in_overlays(now, m):
            problems.append("%s is missing" % m)

    # ---- the boss bodies: every part of the jar's catalog answers with a model that is there
    if jar:
        try:
            catalog = json.loads(zipfile.ZipFile(jar).read("boss-bodies.json").decode("utf-8"))
        except (OSError, KeyError, ValueError, zipfile.BadZipFile) as e:
            catalog = None
            problems.append("the BossEngine jar's boss-bodies.json cannot be read (%s)" % e.__class__.__name__)
        if catalog:
            material = str(catalog.get("material", "")).lower()
            rows = override_list(z, ITEM % material) if (ITEM % material) in now else None
            if rows is None:
                problems.append("no readable item model for %s (the boss bodies hang on it)" % material)
            else:
                total = 0
                for boss, body in sorted(catalog.get("bodies", {}).items()):
                    bad = 0
                    for part in body.get("parts", []):
                        cmd = part.get("cmd")
                        want = "aetherion:item/boss/%s/%s" % (boss, part.get("n"))
                        got = answers(rows, cmd)
                        if got != want:
                            bad += 1
                            if bad == 1:
                                problems.append("boss body %s: %s (%s) shows %s, not %s" % (boss, part.get("n"), cmd, got, want))
                            continue
                        model_ok(z, now, got, problems, "boss body %s" % boss)
                        total += 1
                    if bad > 1:
                        problems.append("boss body %s: %d parts in all do not answer" % (boss, bad))
                notes.append("boss bodies: %d parts of %d bosses answer on %s (%s)"
                             % (total, len(catalog.get("bodies", {})), material, ", ".join(sorted(catalog.get("bodies", {})))))
    else:
        notes.append("no BossEngine jar given: the boss bodies were not checked against its catalog")

    # ---- the empty hand and the six weapons
    for material in sorted(set(HELD) | set(WEAPONS)):
        name = ITEM % material
        rows = override_list(z, name) if name in now else None
        if rows is None:
            problems.append("no readable item model for %s" % material)
            continue
        want = dict(("aetherion:item/weapon/" + w, c) for c, w in WEAPONS.get(material, {}).items())
        if material in HELD:
            want["aetherion:item/boss/empty"] = EMPTY
        for ref, cmd in sorted(want.items(), key=lambda kv: kv[1]):
            got = answers(rows, cmd)
            if got != ref:
                problems.append("%s with %d shows %s, not %s" % (material, cmd, got, ref))
            else:
                model_ok(z, now, ref, problems, "%s %d" % (material, cmd))
        # nothing that was on this material before may now show one of ours
        before = override_list(zo, name) if name in old else []
        ours = set(want.values())
        for value, model, keys in before or []:
            if value in ours:
                continue
            if value >= min(ours):
                problems.append("%s: the live pack already has an override at %d (%s), at or above this round's %d"
                                % (material, value, model, min(ours)))
        notes.append("%s: %s" % (material, ", ".join("%d %s" % (c, r.rsplit("/", 1)[-1])
                                                      for r, c in sorted(want.items(), key=lambda kv: kv[1]))))

    # ---- earlier rounds
    for material, want in sorted(BEFORE.items()):
        name = ITEM % material
        rows = override_list(z, name) if name in now else None
        have = {v for v, _, _ in rows} if rows is not None else None
        if have is None:
            problems.append("no readable item model for %s" % material)
        elif want - have:
            problems.append("%s.json lacks the overrides %s" % (material, sorted(want - have)))
    events = read_json(z, SOUNDS)
    if events is None:
        problems.append("no readable %s" % SOUNDS)
    else:
        bad = []
        for e, entry in events.items():
            if not e.startswith("mob."):
                continue
            sounds = entry.get("sounds") if isinstance(entry, dict) else None
            if not sounds or any(not isinstance(x, dict) or x.get("type") != "event"
                                 or not str(x.get("name", "")).startswith("minecraft:") for x in sounds):
                bad.append(e)
        if bad:
            problems.append("mob voices that are not a recorded game sound: %s" % ", ".join(bad[:6]))
        old_events = read_json(zo, SOUNDS) if SOUNDS in old else None
        if old_events and set(old_events) - set(events):
            problems.append("sounds.json loses %d events" % len(set(old_events) - set(events)))
    still = [n for n in now if (A + "sounds/mob/") in n]
    if still:
        problems.append("synthesized mob voices are in the pack (%d files under sounds/mob)" % len(still))
    fonts = in_overlays(now, CARRIER)
    if len(fonts) < len(in_overlays(old, CARRIER)):
        problems.append("fewer overlays carry the carrier font than in the live pack")
    shaders = sorted(n for p in SHADERS for n in in_overlays(now, p))
    bad = [n for n in shaders if any(c not in z.read(n) for c in SHADER_MARKS)]
    if bad:
        problems.append("the HUD's text shader lacks one of its marks in %s" % ", ".join(n.split("/", 1)[0] for n in bad))
    if len(shaders) < len([n for p in SHADERS for n in in_overlays(old, p)]):
        problems.append("fewer overlays carry the HUD's text shader than in the live pack")

    # ---- nothing of the live pack goes missing, no item model loses what hangs on it
    if removed:
        problems.append("%d files of the live pack are missing, e.g. %s" % (len(removed), ", ".join(removed[:4])))
    lost = []
    for n in sorted(set(now) & set(old)):
        if not is_item_model(n) or now[n] == old[n]:
            continue
        before, after = override_list(zo, n), override_list(z, n)
        if before is None:
            continue
        if after is None:
            lost.append("%s cannot be read" % n)
            continue
        gone = {(v, m) for v, m, _ in before} - {(v, m) for v, m, _ in after}
        if gone:
            lost.append("%s loses %d overrides (e.g. %s)" % (n, len(gone), sorted(gone)[:2]))
    if lost:
        problems.append("item models lose what hangs on them: " + "; ".join(lost[:6]))

    print("pack: live %s (%d files) -> new %s (%d files): %d new, %d changed, %d removed"
          % (sha1(live)[:8], len(old), sha1(new)[:8], len(now), len(added), len(changed), len(removed)))
    for n in notes:
        print("   " + n)
    folders = {}
    for n in added + changed:
        key = ("new " if n in added else "changed ") + n.rsplit("/", 1)[0]
        folders[key] = folders.get(key, 0) + 1
    for key, count in sorted(folders.items(), key=lambda kv: (-kv[1], kv[0]))[:16]:
        print("   %3d %s" % (count, key))
    if len(folders) > 16:
        print("   ... %d more folders" % (len(folders) - 16))
    for p in problems[:30]:
        print("!! pack: " + p)
    if len(problems) > 30:
        print("!! pack: ... %d more" % (len(problems) - 30))
    return 1 if problems else 0


if __name__ == "__main__":
    if len(sys.argv) not in (3, 4):
        raise SystemExit(__doc__)
    sys.exit(main(*sys.argv[1:]))
