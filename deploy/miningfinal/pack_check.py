#!/usr/bin/env python3
"""The served pack of the last mining run (2026-12-09, PR 349) against the live one, before the swap.

  python3 pack_check.py <live.zip> <new.zip>

The new pack is built on the PC with build_served_pack.py from the live zip. This round brings: the Kobold's and
the rats' models and textures (popped chorus fruit 8711..8718, 8721, 8722), the things Jost left behind (turtle
scute 8477..8480), and the mob voices as events on the game's own recorded sounds: every "mob." event in
sounds.json must be of type "event" on a minecraft: sound, and the synthesized troll files under sounds/mob must be
GONE (they are the only files of the live pack that may be missing). What went live before must still be there and
no item model may lose an override: exit 1 otherwise. Everything else that differs is listed, not judged.
"""
import hashlib
import json
import sys
import zipfile

A = "assets/aetherion/"
SCREEN = ("screen_corner_tl", "screen_edge_top", "screen_pendant_top", "screen_shade_bottom", "banner_shade",
          "banner_gem", "burst_0", "burst_3", "burst_rays", "caption_line_top", "caption_line_low", "caption_gem",
          "caption_shade")
NEW = ([A + "models/item/mob/%s.json" % n for n in ("kobold_body", "kobold_head", "kobold_arm_l", "kobold_arm_r",
                                                       "kobold_leg_l", "kobold_leg_r", "kobold_chunk", "kobold_lamp",
                                                       "rat_sit", "rat_run")]
       + [A + "textures/item/mob/%s.png" % n for n in ("kobold_skin", "kobold_face", "kobold_cloth", "kobold_wear",
                                                        "kobold_bits", "rat_fur")]
       + [A + "models/item/world/%s.json" % n for n in ("lost_note", "lost_tin", "lost_pick", "lost_helmet")]
       + [A + "textures/item/world/note.png"])
# the only files of the live pack that may (and must) be gone: the synthesized mob voices
GONE = A + "sounds/mob/"
MOB_EVENTS = (["mob.troll." + n for n in ("spawn", "idle", "attack", "hurt", "death")]
              + ["mob.kobold." + n for n in ("spawn", "idle", "attack", "hurt", "death", "gone")]
              + ["mob.rat.squeak", "mob.rat.scurry"])
# must differ from the live pack: the mob voices
CHANGED = [A + "sounds.json"]
SOUNDS = A + "sounds.json"
EVENTS = ("ui.level_up", "ui.level_up_big", "ui.skill_up", "npc.talk.harp", "npc.talk.page")
CARRIER = A + "font/carrier.json"
SHADERS = ("assets/minecraft/shaders/core/rendertype_text.vsh", "assets/minecraft/shaders/core/text.vsh")
SHADER_MARKS = (b"c.r == 77", b"c.r == 78", b"c.r == 79", b"p > 3.5", b"cardState == 3", b"c.r >= 80")
FIRST = "v1_21_1/"   # the overlay of 1.21.1 clients, the one the servers run
BLUE = "assets/minecraft/textures/gui/sprites/boss_bar/blue_background.png"
# what went live before this round must still be there
KEPT = [A + "models/item/world/pit_lamp_hang.json", A + "models/item/world/hoist_rope.json",
        A + "models/item/world/mooring_rope.json", A + "models/item/world/bollard.json",
        A + "models/item/world/station_bell.json", A + "models/item/isle/stall_cloth.json",
        A + "models/item/world/lamp.json", A + "models/item/mob/troll_body.json",
        A + "models/item/quest/surveyor_table.json", A + "models/item/quest/horseshoes.json",
        A + "textures/font/carrier/banner_gem.png", "assets/minecraft/models/item/pet_biscuit.json",
        A + "models/item/isle/stall_gear.json", "assets/minecraft/textures/misc/pumpkinblur.png",
        "assets/minecraft/textures/gui/sprites/hud/experience_bar_background.png",
        A + "models/item/world/bird_sit.json", A + "models/item/world/bird_fly_up.json",
        A + "models/item/world/bird_fly_down.json", A + "textures/item/world/world_map.png",
        A + "models/item/world/world_map.json", A + "font/map.json", A + "textures/font/map/mine_top.png",
        A + "textures/font/carrier/radar_ring.png", A + "textures/font/carrier/card4_left.png",
        A + "models/item/world/mine_bench.json", A + "models/item/world/light_pillar.json",
        "assets/minecraft/textures/entity/beacon_beam.png", A + "font/jrn_hi_1.json"] + [
        A + "textures/font/carrier/%s.png" % n for n in ("burst_0", "burst_rays", "caption_line_top", "caption_gem")]
# material -> the custom_model_data values some model of it must answer to
OVERRIDES = {"turtle_scute": {8401, 8453, 8454, 8458, 8460, 8461, 8462, 8463, 8464, 8465, 8466, 8470, 8471, 8472, 8473,
                              8474, 8475, 8476, 8477, 8478, 8479, 8480},
             "armadillo_scute": {8322, 8323, 8324, 8325, 8326}, "disc_fragment_5": {8119},
             "popped_chorus_fruit": set(range(8701, 8708)) | set(range(8711, 8719)) | {8721, 8722}, "iron_nugget": {8611, 8612}}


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
    for m in NEW + KEPT + [BLUE, FIRST + CARRIER, FIRST + SHADERS[0]]:
        if m not in now and not in_overlays(now, m):
            problems.append("%s is missing" % m)
    for m in CHANGED:
        if m in now and m in old and now[m] == old[m]:
            problems.append("%s is the live one (the round's version did not get in)" % m)
    # the round's sound events (from round 1: they must stay)
    try:
        events = json.loads(z.read(SOUNDS).decode("utf-8-sig"))
    except (KeyError, ValueError):
        events = None
    if not isinstance(events, dict):
        problems.append("no readable %s" % SOUNDS)
    else:
        gone = [e for e in EVENTS if e not in events]
        if gone:
            problems.append("sounds.json lacks the events %s" % ", ".join(gone))
        else:
            notes.append("sounds.json names %d events, the level-up and the NPC voices among them" % len(events))
        bad = []
        for e in MOB_EVENTS:
            entry = events.get(e)
            sounds = entry.get("sounds") if isinstance(entry, dict) else None
            if not sounds or any(not isinstance(x, dict) or x.get("type") != "event"
                                 or not str(x.get("name", "")).startswith("minecraft:") for x in sounds):
                bad.append(e)
        bad += [e for e, entry in events.items() if e.startswith("mob.") and e not in MOB_EVENTS]
        if bad:
            problems.append("mob voices that are missing or not a recorded game sound: %s" % ", ".join(bad))
        else:
            notes.append("%d mob voice events, every one on a recorded sound of the game" % len(MOB_EVENTS))
        if SOUNDS in old:
            try:
                lost_events = sorted(set(json.loads(zo.read(SOUNDS).decode("utf-8-sig"))) - set(events))
            except ValueError:
                lost_events = []
            if lost_events:
                problems.append("sounds.json loses %d events (e.g. %s)" % (len(lost_events), ", ".join(lost_events[:3])))
    # the item models that carry this round's overrides
    for material, want in sorted(OVERRIDES.items()):
        models = [n for n in now if n == "assets/minecraft/models/item/%s.json" % material]
        have = overrides(z, models[0]) if models else None
        if have is None:
            problems.append("no readable item model for %s" % material)
        elif want - have:
            problems.append("%s.json lacks the overrides %s" % (material, sorted(want - have)))
        else:
            notes.append("%s answers to %s" % (models[0], ", ".join(str(v) for v in sorted(want))))
    # the screen art of the round before: every overlay's carrier font still names it, the text shader draws it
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
    bad = [n for n in shaders if any(c not in z.read(n) for c in SHADER_MARKS)]
    if bad:
        problems.append("the text shader lacks one of the colour codes 77..79, the caption's GUI px, the notes' "
                        "left column (cardState == 3) or the minimap's tiles (c.r >= 80) in %s"
                        % ", ".join(n.split("/", 1)[0] for n in bad))
    if shaders and not bad:
        notes.append("the text shader knows colour codes 77..82 in %d overlays (%s)"
                     % (len(shaders), ", ".join(n.split("/", 1)[0] for n in shaders)))
    if len(shaders) < len([n for p in SHADERS for n in in_overlays(old, p)]):
        problems.append("fewer overlays carry the HUD's text shader than in the live pack")
    if len(shaders) != len(fonts):
        problems.append("%d overlays have the text shader but %d the carrier font" % (len(shaders), len(fonts)))
    if BLUE in now and BLUE in old and now[BLUE] != old[BLUE]:
        problems.append("the blue boss bar background changed (it must stay the clear one of round 1)")
    lost_files = [n for n in removed if GONE not in n]
    if lost_files:
        problems.append("%d files of the live pack are missing, e.g. %s" % (len(lost_files), ", ".join(lost_files[:5])))
    still = sorted(n for n in now if GONE in n)
    if still:
        problems.append("the synthesized mob voices are still in the pack: %s" % ", ".join(still[:4]))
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
