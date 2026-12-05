#!/usr/bin/env python3
"""The served pack of round 2 of Robb's second full run (2026-12-05, PR #312) against the live one, before the swap.

  python3 pack_check.py <live.zip> <new.zip>

The new pack is built on the PC with build_served_pack.py from the live zip. This round brings: the Tiny Ore
Troll (seven models, five textures, six sounds, the popped chorus fruit's overrides at 8701..8707, the sound
events mob.troll.*), the Surveyor's table (its model and two textures, the iron nugget's override at 8612), the
carrier font's screen art (sixteen bitmaps, named by carrier.json) and the text shader that draws it (colour
code 79). The pack tool keeps the real carrier font and the HUD's text shader in overlays only (v1_21_1 for
1.21.1, ae_hud_* for newer clients; the font at the pack's root is the blank one), so those two are checked in
every overlay that has them. Every new file must be in the new pack, the overrides and sound events must be there, the shader must
know code 79, the blue boss bar background must stay as it is (clear, round 1), no file of the live pack may be
missing and no item model may lose an override (pets, props and icons hang on those): exit 1 otherwise.
Everything else that differs is listed, not judged (the generators own more than this round's files).
"""
import hashlib
import json
import sys
import zipfile

A = "assets/aetherion/"
TROLL_MODELS = ("body", "head", "arm_l", "arm_r", "leg_l", "leg_r", "chunk")
TROLL_TEXTURES = ("stone", "belly", "face", "ore", "bits")
TROLL_SOUNDS = ("spawn", "idle1", "idle2", "attack", "hurt", "death")
TROLL_EVENTS = ("mob.troll.spawn", "mob.troll.idle", "mob.troll.attack", "mob.troll.hurt", "mob.troll.death")
SCREEN = ("screen_corner_tl", "screen_corner_tr", "screen_corner_bl", "screen_corner_br",
          "screen_edge_top", "screen_edge_bottom", "screen_edge_left", "screen_edge_right",
          "screen_pendant_top", "screen_pendant_bottom", "screen_shade_top", "screen_shade_bottom",
          "banner_shade", "banner_line_top", "banner_line_bottom", "banner_gem")
NEW = [A + "models/item/mob/troll_%s.json" % s for s in TROLL_MODELS] \
    + [A + "textures/item/mob/troll_%s.png" % s for s in TROLL_TEXTURES] \
    + [A + "sounds/mob/troll_%s.ogg" % s for s in TROLL_SOUNDS] \
    + [A + "textures/font/carrier/%s.png" % s for s in SCREEN] \
    + [A + "models/item/quest/surveyor_table.json", A + "textures/item/quest/plan_roll.png",
       A + "textures/item/quest/survey_map.png"]
CARRIER = A + "font/carrier.json"
SOUNDS = A + "sounds.json"
SHADERS = ("assets/minecraft/shaders/core/rendertype_text.vsh", "assets/minecraft/shaders/core/text.vsh")
FIRST = "v1_21_1/"   # the overlay of 1.21.1 clients, the one the servers run
BLUE = "assets/minecraft/textures/gui/sprites/boss_bar/blue_background.png"
# what went live before this round must still be there: the isle polish (PR #309) and round 1 (PR #310)
KEPT = [A + "models/item/world/pit_lamp_hang.json", A + "models/item/world/hoist_rope.json",
        A + "models/item/gui/journal_full_worn.json", "assets/minecraft/models/item/pet_biscuit.json",
        A + "models/item/quest/horseshoes.json"]
# material -> the custom_model_data values some model of it must answer to
OVERRIDES = {"popped_chorus_fruit": set(range(8701, 8708)), "iron_nugget": {8611, 8612}}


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


def overrides(z, name):
    """The custom_model_data values an item model answers to; None when it cannot be read."""
    try:
        model = json.loads(z.read(name).decode("utf-8-sig"))
    except (ValueError, KeyError):
        return None
    if not isinstance(model, dict):
        return None
    return {o.get("predicate", {}).get("custom_model_data") for o in model.get("overrides", [])
            if isinstance(o, dict)} - {None}


def main(live, new):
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
    for m in NEW + KEPT + [BLUE, SOUNDS, FIRST + CARRIER, FIRST + SHADERS[0]]:
        if m not in now:
            problems.append("%s is missing" % m)
    # the item models that carry this round's overrides
    for material, want in sorted(OVERRIDES.items()):
        models = [n for n in now if n == "assets/minecraft/models/item/%s.json" % material]
        have = overrides(z, models[0]) if models else None
        if have is None:
            problems.append("no readable item model for %s" % material)
        elif want - have:
            problems.append("%s.json lacks the overrides %s" % (material, sorted(want - have)))
        else:
            notes.append("%s answers to %d..%d" % (models[0], min(want), max(want)))
    # the troll's voice
    if SOUNDS in now:
        try:
            events = json.loads(z.read(SOUNDS).decode("utf-8-sig"))
        except ValueError:
            events = None
        if not isinstance(events, dict):
            problems.append("%s cannot be read" % SOUNDS)
        else:
            lacking = [e for e in TROLL_EVENTS if e not in events]
            if lacking:
                problems.append("sounds.json lacks %s" % ", ".join(lacking))
            else:
                notes.append("sounds.json names the troll's %d events (%d events in all)" % (len(TROLL_EVENTS), len(events)))
            if SOUNDS in old:
                try:
                    before = json.loads(zo.read(SOUNDS).decode("utf-8-sig"))
                except ValueError:
                    before = {}
                dropped = sorted(set(before) - set(events))
                if dropped:
                    problems.append("sounds.json loses %d events, e.g. %s" % (len(dropped), ", ".join(dropped[:4])))
    # the screen art: every overlay's carrier font must name it, every overlay's text shader must draw it
    fonts = in_overlays(now, CARRIER)
    bad = [n for n in fonts if any(("carrier/%s.png" % x).encode() not in z.read(n) for x in SCREEN)]
    if bad:
        problems.append("carrier.json without the screen bitmaps in %s" % ", ".join(n.split("/", 1)[0] for n in bad))
    elif fonts:
        notes.append("the carrier font names the %d screen bitmaps in %d overlays (%s)"
                     % (len(SCREEN), len(fonts), ", ".join(n.split("/", 1)[0] for n in fonts)))
    if len(fonts) < len(in_overlays(old, CARRIER)):
        problems.append("fewer overlays carry the carrier font than in the live pack")
    shaders = sorted(n for p in SHADERS for n in in_overlays(now, p))
    bad = [n for n in shaders if any(c not in z.read(n) for c in (b"c.r == 77", b"c.r == 78", b"c.r == 79"))]
    if bad:
        problems.append("the text shader lacks one of the colour codes 77..79 in %s"
                        % ", ".join(n.split("/", 1)[0] for n in bad))
    elif shaders:
        notes.append("the text shader knows colour codes 77..79 in %d overlays (%s)"
                     % (len(shaders), ", ".join(n.split("/", 1)[0] for n in shaders)))
    if len(shaders) < len([n for p in SHADERS for n in in_overlays(old, p)]):
        problems.append("fewer overlays carry the HUD's text shader than in the live pack")
    if len(shaders) != len(fonts):
        problems.append("%d overlays have the text shader but %d the carrier font" % (len(shaders), len(fonts)))
    if BLUE in now and BLUE in old and now[BLUE] != old[BLUE]:
        problems.append("the blue boss bar background changed (it must stay the clear one of round 1)")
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
            lost.append("%s loses %d overrides (e.g. %s)" % (n, len(before - after), sorted(before - after)[:3]))
    if lost:
        problems.append("item models lose what hangs on them: " + "; ".join(lost[:6]))
    print("pack: live %s (%d files) -> new %s (%d files): %d new, %d changed, %d removed"
          % (sha1(live)[:8], len(old), sha1(new)[:8], len(now), len(added), len(changed), len(removed)))
    for n in notes:
        print("   " + n)
    for n in removed:
        print("   removed %s" % n)
    shown = added + changed
    for n in shown[:70]:
        print("   %s %s" % ("new" if n in added else "changed", n))
    if len(shown) > 70:
        print("   ... %d more" % (len(shown) - 70))
    for p in problems:
        print("!! pack: " + p)
    return 1 if problems else 0


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit(__doc__)
    sys.exit(main(sys.argv[1], sys.argv[2]))
