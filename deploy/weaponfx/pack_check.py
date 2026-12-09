#!/usr/bin/env python3
"""The served pack of the boss weapons' effects (2026-12-09, PR 356) against the live one, before the swap.

  python3 pack_check.py <live.zip> <new.zip>

The new pack is built on the PC with build_served_pack.py from the live zip. This round brings:
  thirteen glyphs   E520..E52C in the font aetherion:vfx (the swing wake and its mirror, the cut, the shock ring,
                    the crack, coin, shard, spore, the twin mark, the verdict seal, the swirl, ember, pop): each one
                    provider with height 32 and ascent 18 whose image is in the pack
  five made smaller the streak, the bolt, the ribbon, the beam and the pillar were 512 texels long; one glyph must
                    fit a page of the client's glyph atlas (256 x 256) or it is never drawn. No glyph of the font
                    may be larger than that.
Every glyph the live font has must still be in the new one with the same image name. No file of the live pack may
be missing, no item model may lose an override, the boss weapons and what went live before must still be there, and
every mob voice must still be an event on a recorded sound of the game: exit 1 otherwise. The report is short:
counts by folder, no file lists.
"""
import hashlib
import json
import struct
import sys
import zipfile

A = "assets/aetherion/"
ITEM = "assets/minecraft/models/item/%s.json"
EMPTY = 9100
HELD = ("golden_axe", "iron_sword", "bow", "diamond_sword", "netherite_sword")
WEAPONS = {"golden_axe": {9001: "bridged_axe"}, "netherite_sword": {9002: "warped_blade", 9004: "gravwell_cleaver"},
           "bow": {9003: "skuldugery_shortbow"}, "netherite_axe": {9005: "parity_gauntlets"},
           "blaze_rod": {9006: "judgment_staff"}}
VFX = A + "font/vfx.json"
# this round's glyphs: char -> image name
GLYPHS = {0xE520: "w_cleave", 0xE521: "w_gash", 0xE522: "w_shock", 0xE523: "w_crack", 0xE524: "w_coin",
          0xE525: "w_shard", 0xE526: "w_spore", 0xE527: "w_parity", 0xE528: "w_verdict", 0xE529: "w_swirl",
          0xE52A: "w_ember", 0xE52B: "w_pop", 0xE52C: "w_cleave_m"}
# one page of the client's glyph atlas
PAGE = 256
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
        A + "models/item/world/light_pillar.json", A + "font/jrn_hi_1.json",
        A + "models/item/boss/empty.json", A + "models/item/weapon/bridged_axe.json",
        A + "models/item/weapon/judgment_staff.json"]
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


def image_of(ref):
    """aetherion:font/vfx/x.png -> assets/aetherion/textures/font/vfx/x.png (a font names its image with the ending)"""
    space, _, rest = ref.partition(":")
    if not rest:
        space, rest = "minecraft", ref
    return "assets/%s/textures/%s" % (space, rest)


def png_size(data):
    """(width, height) of a PNG, None when it is none."""
    if len(data) < 24 or data[:8] != b"\x89PNG\r\n\x1a\n" or data[12:16] != b"IHDR":
        return None
    return struct.unpack(">II", data[16:24])


def font_glyphs(z, names, problems, what):
    """{char: (image name, height, ascent)} of the font aetherion:vfx; None when it cannot be read."""
    if VFX not in names:
        problems.append("%s: no %s" % (what, VFX))
        return None
    font = read_json(z, VFX)
    if font is None or not isinstance(font.get("providers"), list):
        problems.append("%s: %s cannot be read" % (what, VFX))
        return None
    out = {}
    for p in font["providers"]:
        if not isinstance(p, dict) or p.get("type") != "bitmap":
            continue
        rows = p.get("chars") or []
        chars = [c for row in rows for c in row]
        if len(rows) != 1 or len(chars) != 1:
            problems.append("%s: the provider of %s holds %d glyphs in %d rows (one image a glyph)"
                            % (what, p.get("file"), len(chars), len(rows)))
            continue
        code = ord(chars[0])
        if code in out:
            problems.append("%s: glyph %04X is in the font twice" % (what, code))
        out[code] = (str(p.get("file", "")), p.get("height"), p.get("ascent"))
    return out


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
    for m in KEPT:
        if m not in now and not in_overlays(now, m):
            problems.append("%s is missing" % m)

    # ---- the effect font: this round's glyphs, none larger than a page of the glyph atlas, none of the live ones lost
    glyphs = font_glyphs(z, now, problems, "new pack")
    before = font_glyphs(zo, old, [], "live pack") if VFX in old else {}
    if glyphs is not None:
        sizes = {}
        for code, (ref, height, ascent) in sorted(glyphs.items()):
            path = image_of(ref)
            if path not in now:
                problems.append("glyph %04X: its image %s is not in the pack" % (code, ref))
                continue
            size = png_size(z.read(path))
            if size is None:
                problems.append("glyph %04X: %s is no PNG" % (code, ref))
                continue
            sizes[code] = size
            if size[0] > PAGE or size[1] > PAGE:
                problems.append("glyph %04X (%s) is %d x %d: larger than a page of the glyph atlas, the client never draws it"
                                % (code, ref.rsplit("/", 1)[-1], size[0], size[1]))
            if height != 32 or ascent != 18:
                problems.append("glyph %04X (%s) has height %s and ascent %s, not 32 and 18" % (code, ref, height, ascent))
        missing = []
        for code, name in sorted(GLYPHS.items()):
            want = "aetherion:font/vfx/%s.png" % name
            got = glyphs.get(code)
            if got is None:
                missing.append("%04X" % code)
            elif got[0] != want:
                problems.append("glyph %04X shows %s, not %s" % (code, got[0], want))
        if missing:
            problems.append("the font lacks this round's glyphs %s" % ", ".join(missing))
        for code, (ref, _, _) in sorted((before or {}).items()):
            got = glyphs.get(code)
            if got is None:
                problems.append("glyph %04X (%s) of the live font is gone" % (code, ref))
            elif got[0] != ref:
                problems.append("glyph %04X showed %s, now %s" % (code, ref, got[0]))
        fresh = sorted(set(glyphs) - set(before or {}))
        notes.append("font aetherion:vfx: %d glyphs (%d live before), new %s, largest image %s"
                     % (len(glyphs), len(before or {}),
                        ("%04X..%04X" % (fresh[0], fresh[-1])) if fresh else "none",
                        "%d x %d" % max(sizes.values(), key=lambda wh: wh[0] * wh[1]) if sizes else "?"))
        if before:
            was_big = []
            for code, (ref, _, _) in sorted(before.items()):
                path = image_of(ref)
                size = png_size(zo.read(path)) if path in old else None
                if size and (size[0] > PAGE or size[1] > PAGE) and code in sizes and max(sizes[code]) <= PAGE:
                    was_big.append("%s %dx%d -> %dx%d" % (ref.rsplit("/", 1)[-1][:-4], size[0], size[1], sizes[code][0], sizes[code][1]))
            if was_big:
                notes.append("too large in the live pack, now fitting: " + ", ".join(was_big))

    # ---- the boss weapons and the empty hand of the round before still answer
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
    notes.append("boss weapons 9001..9006 and the empty hand 9100 still answer")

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
    if len(sys.argv) != 3:
        raise SystemExit(__doc__)
    sys.exit(main(*sys.argv[1:]))
