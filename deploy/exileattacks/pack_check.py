#!/usr/bin/env python3
"""The served pack of the Exile bosses' second pass (2026-12-10, PR 367) against the live one, before the swap.

  python3 pack_check.py <live.zip> <new.zip> <BossEngine.jar>

The new pack is built on the PC with build_served_pack.py from the live zip. This round brings:
  the boss matter   every piece of the jar's boss-blocks.json (782 in seven sets: sun, saint, helios, unbroken,
                    nihil, aetherion, sites) is one custom_model_data on the catalog's material and must show its
                    own model aetherion:item/exile/<set>/<piece>, whose file and textures are in the pack
  the boss bodies   every part of the jar's boss-bodies.json answers with its model (17 bodies: the five of the
                    Borderlands and the twelve shades of the Exile's rifts)
  the Exile plates  plates_exile.png, glyphs E96B..E978, in every default font
What the round before brought must still answer: the boss props (37), the grappling hook in the hand
(fishing_rod 9007, every live override of the rod kept), the burning overlay.
What went live before must still be there: the boss plates in every default font, the glyphs of the font
aetherion:vfx (none larger than a page of the client's glyph atlas), the six boss weapons and the empty hand.
Every glyph the live font has must still be in the new one with the same image name. No file of the live pack may
be missing, no item model may lose an override, and every mob voice must still be an event on a recorded sound of
the game: exit 1 otherwise. The report is short: counts by folder, no file lists.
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
# the boss plates: image -> (first glyph, glyphs, rows of the image, height, ascent)
DEFAULT_FONT = "assets/minecraft/font/default.json"
BAR = "aetherion:font/bar/"
PLATES = {"plates.png": (0xE960, 10, 10, 23, 4), "plate_fill.png": (0xE958, 8, 1, 7, -2),
          "plate_pip.png": (0xE96A, 1, 1, 11, 0), "plates_exile.png": (0xE96B, 14, 14, 23, 4)}
# this round: what the fights ask for by name
THROWN = {"needle", "needle_eye", "bolt", "slab", "column", "debris", "meteor", "bomb", "stud", "flare", "corona",
          "sliver", "emitter", "pylon", "ember", "sun", "sunray", "ash"}
MUST_THROW = ("saint/needle@iron_block", "saint/needle_eye@gold_block", "saint/bolt@iron_block", "unbroken/slab@bedrock",
              "unbroken/column@deepslate", "helios/bomb@heavy_core", "helios/meteor@magma_block", "helios/pylon@gold_block",
              "aetherion/ember@magma_block", "aetherion/sun@shroomlight", "aetherion/pylon@obsidian")
# the sets of boss matter and the shades
SETS = {"sun", "saint", "helios", "unbroken", "nihil", "aetherion", "sites"}
SHADES = ("shade_sunguard", "shade_guardsman", "shade_caedmon", "shade_extra", "shade_prompter", "shade_lead",
          "shade_watcher", "shade_novice", "shade_astronomer", "shade_gardener", "shade_brood", "shade_seedling")
SHIFTS = dict([(0xE980 + i, -(1 << i)) for i in range(9)] + [(0xE990 + i, 1 << i) for i in range(9)])
BLUE_WELL = "assets/minecraft/textures/gui/sprites/boss_bar/blue_background.png"
SOUNDS = A + "sounds.json"
HOOK = ("fishing_rod", 9007, "aetherion:item/prop/hook/item")
FIRE = "assets/minecraft/textures/block/fire_1.png"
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


def plates_ok(z, now, problems):
    """The boss plates in every minecraft:default of the pack (the root's and the overlays'). Returns the count."""
    fonts = sorted(n for n in now if n == DEFAULT_FONT or n.endswith("/" + DEFAULT_FONT))
    if DEFAULT_FONT not in fonts:
        problems.append("no %s" % DEFAULT_FONT)
    for name in fonts:
        where = name.split("/assets/")[0] if name != DEFAULT_FONT else "root"
        font = read_json(z, name)
        if font is None or not isinstance(font.get("providers"), list):
            problems.append("default font (%s) cannot be read" % where)
            continue
        owner = {}
        advances = {}
        for p in font["providers"]:
            if not isinstance(p, dict):
                continue
            if p.get("type") == "space":
                advances.update({ord(c): v for c, v in p.get("advances", {}).items() if len(c) == 1})
            for c in "".join(p.get("chars") or []):
                if ord(c) in owner and 0xE900 <= ord(c) <= 0xE9FF:
                    problems.append("default font (%s): glyph %04X is in it twice" % (where, ord(c)))
                owner[ord(c)] = p
        wrong = sorted("%04X" % c for c, v in SHIFTS.items() if advances.get(c) != v)
        if wrong:
            problems.append("default font (%s): the bar's shift glyphs %s are missing or have another advance"
                            % (where, ", ".join(wrong[:6])))
        for image, (first, count, rows, height, ascent) in sorted(PLATES.items()):
            ps = [p for p in font["providers"] if isinstance(p, dict) and p.get("file") == BAR + image]
            if len(ps) != 1:
                problems.append("default font (%s): %d providers for %s (one is needed)" % (where, len(ps), image))
                continue
            p = ps[0]
            chars = [ord(c) for row in (p.get("chars") or []) for c in row]
            if chars != list(range(first, first + count)) or len(p.get("chars") or []) != rows:
                problems.append("default font (%s): %s does not hold the glyphs %04X..%04X in %d rows"
                                % (where, image, first, first + count - 1, rows))
            if p.get("height") != height or p.get("ascent") != ascent:
                problems.append("default font (%s): %s has height %s and ascent %s, not %d and %d"
                                % (where, image, p.get("height"), p.get("ascent"), height, ascent))
    for image, (first, count, rows, height, ascent) in sorted(PLATES.items()):
        path = image_of(BAR + image)
        if path not in now:
            problems.append("the plate image %s is not in the pack" % image)
            continue
        size = png_size(z.read(path))
        per_row = count // rows
        if size is None:
            problems.append("%s is no PNG" % image)
        elif size[1] % rows or size[0] % per_row:
            problems.append("%s is %d x %d: not %d equal rows of %d glyphs" % (image, size[0], size[1], rows, per_row))
        elif size[0] // per_row > PAGE or size[1] // rows > PAGE:
            # the client cuts the sheet into its glyphs; one glyph must fit a page of the glyph atlas
            problems.append("%s: one glyph is %d x %d, larger than a page of the glyph atlas, the client never draws it"
                            % (image, size[0] // per_row, size[1] // rows))
    return len(fonts)


def catalog_of(jar, name, problems):
    try:
        return json.loads(zipfile.ZipFile(jar).read(name).decode("utf-8"))
    except (OSError, KeyError, ValueError, zipfile.BadZipFile) as e:
        problems.append("the BossEngine jar's %s cannot be read (%s)" % (name, e.__class__.__name__))
        return None


def catalog_ok(z, now, catalog, rows_of, problems, what, pairs):
    """Every (label, cmd, model) of ``pairs`` answers on the catalog's material with that model. Returns the count."""
    material = str(catalog.get("material", "")).lower()
    rows = rows_of(material)
    if rows is None:
        problems.append("no readable item model for %s (%s hang on it)" % (material, what))
        return 0, material
    total = bad = 0
    for label, cmd, want in pairs:
        got = answers(rows, cmd)
        if got != want:
            bad += 1
            if bad <= 3:
                problems.append("%s %s (%s) shows %s, not %s" % (what, label, cmd, got, want))
            continue
        model_ok(z, now, got, problems, "%s %s" % (what, label))
        total += 1
    if bad > 3:
        problems.append("%s: %d in all do not answer" % (what, bad))
    return total, material


def main(live, new, jar):
    try:
        zo, old = entries(live)
        z, now = entries(new)
    except (OSError, zipfile.BadZipFile) as e:
        print("!! pack: %s" % e)
        return 1
    problems = []
    notes = []

    def rows_of(material):
        name = ITEM % material
        return override_list(z, name) if name in now else None

    # ---- this round: the matter of the Exile bosses and the bodies (with the shades) of the jar's catalogs
    blocks = catalog_of(jar, "boss-blocks.json", problems)
    if blocks:
        pairs = [(key, cmd, "aetherion:item/exile/" + key.replace("@", "__"))
                 for key, cmd in sorted(blocks.get("blocks", {}).items())]
        total, material = catalog_ok(z, now, blocks, rows_of, problems, "boss piece", pairs)
        sets = sorted({key.split("/", 1)[0] for key, _, _ in pairs})
        notes.append("boss matter: %d of %d pieces answer on %s (%s)" % (total, len(pairs), material, ", ".join(sets)))
        if len(pairs) != 782:
            problems.append("the jar's boss-blocks.json holds %d pieces, this round has 782" % len(pairs))
        thrown = [key for key, _, _ in pairs if "@" in key and key.split("/", 1)[1].split("@")[0] in THROWN]
        notes.append("thrown pieces: %d sculpted (%s)" % (len(thrown), ", ".join(sorted({k.split("/", 1)[1].split("@")[0] for k in thrown}))))
        lacking = [k for k in MUST_THROW if k not in blocks.get("blocks", {})]
        if lacking:
            problems.append("the jar's boss-blocks.json has no %s" % ", ".join(lacking))
        if set(sets) != SETS:
            problems.append("the jar's boss-blocks.json holds the sets %s" % ", ".join(sets))
    bodies = catalog_of(jar, "boss-bodies.json", problems)
    if bodies:
        pairs = [("%s/%s" % (boss, part.get("n")), part.get("cmd"), "aetherion:item/boss/%s/%s" % (boss, part.get("n")))
                 for boss, body in sorted(bodies.get("bodies", {}).items()) for part in body.get("parts", [])]
        total, material = catalog_ok(z, now, bodies, rows_of, problems, "boss body part", pairs)
        notes.append("boss bodies: %d of %d parts of %d bodies answer on %s"
                     % (total, len(pairs), len(bodies.get("bodies", {})), material))
        lacking = [shade for shade in SHADES if shade not in bodies.get("bodies", {})]
        if lacking:
            problems.append("the jar's boss-bodies.json has no %s" % ", ".join(lacking))
        bows = [label for label, _, _ in pairs if label.startswith("skuldugery/drawn")]
        if len(bows) < 2:
            problems.append("the jar's archer has no drawn bows (%s)" % ", ".join(bows))
    # ---- the round before: the props still answer
    props = catalog_of(jar, "boss-props.json", problems)
    if props:
        pairs = [(key, spec.get("cmd"), "aetherion:item/prop/" + key)
                 for key, spec in sorted(props.get("props", {}).items())]
        total, material = catalog_ok(z, now, props, rows_of, problems, "boss prop", pairs)
        notes.append("boss props: %d of %d still answer on %s" % (total, len(pairs), material))
        if len(pairs) != 37:
            problems.append("the jar's boss-props.json holds %d props, 37 are live" % len(pairs))
    material, cmd, want = HOOK
    rows = rows_of(material)
    rod = read_json(z, ITEM % material) if (ITEM % material) in now else None
    if rows is None or rod is None:
        problems.append("no readable item model for %s (the grappling hook hangs on it)" % material)
    else:
        got = answers(rows, cmd)
        if got != want:
            problems.append("%s with %d shows %s, not %s" % (material, cmd, got, want))
        else:
            model_ok(z, now, got, problems, "grappling hook")
        # nothing the live rod model answers may go: neither a custom rod nor (where the live pack has it) the
        # look of a rod that is cast. A live pack without that look stays without it: not this round's business.
        was = read_json(zo, ITEM % material) if (ITEM % material) in old else None
        live_rows = [o for o in (was or {}).get("overrides", []) if isinstance(o, dict)]
        new_rows = [o for o in rod.get("overrides", []) if isinstance(o, dict)]
        gone = [o for o in live_rows if o not in new_rows]
        if gone:
            problems.append("%s.json loses %d of the live pack's overrides (e.g. %s)"
                            % (material, len(gone), json.dumps(gone[0], sort_keys=True)[:120]))

        def casts(rows):
            return [o for o in rows if isinstance(o.get("predicate"), dict) and "cast" in o["predicate"]]

        if casts(new_rows):
            cast_note = "the cast rod's look is kept"
        elif was is None:
            cast_note = "no rod model in the live pack and no cast look in the new one"
            problems.append("%s.json is new in the pack and has no look for a rod that is cast" % material)
        else:
            cast_note = "no cast look in the live pack either (left as it is)"
        notes.append("grappling hook: %s %d shows %s, %d live overrides all kept, %s, %d overrides in all"
                     % (material, cmd, want.rsplit("/", 2)[-2] + "/" + want.rsplit("/", 1)[-1], len(live_rows),
                        cast_note, len(new_rows)))
    if FIRE not in now:
        problems.append("the burning overlay %s is not in the pack" % FIRE)
    elif FIRE + ".mcmeta" not in now:
        problems.append("the burning overlay has no animation file")
    else:
        size = png_size(z.read(FIRE))
        notes.append("burning overlay: block/fire_1 %s, %s" % ("%d x %d" % size if size else "no PNG",
                                                               "new" if FIRE not in old else
                                                               ("changed" if now[FIRE] != old[FIRE] else "as live")))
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

    # ---- the boss plates: in every default font, their images in the pack, the blue bar still the live (clear) one
    n_fonts = plates_ok(z, now, problems)
    old_fonts = [n for n in old if n == DEFAULT_FONT or n.endswith("/" + DEFAULT_FONT)]
    if n_fonts < len(old_fonts):
        problems.append("fewer default fonts than in the live pack (%d, were %d)" % (n_fonts, len(old_fonts)))
    for name in old_fonts:
        was, is_now = read_json(zo, name), read_json(z, name) if name in now else None
        if was is None or is_now is None:
            continue
        gone = []
        for p in was.get("providers", []):
            if isinstance(p, dict) and p.get("type") == "bitmap" and not str(p.get("file", "")).startswith(BAR + "plate"):
                if not any(isinstance(q, dict) and q.get("file") == p.get("file") and q.get("chars") == p.get("chars")
                           and q.get("height") == p.get("height") and q.get("ascent") == p.get("ascent")
                           for q in is_now.get("providers", [])):
                    gone.append(str(p.get("file")))
        if gone:
            problems.append("default font (%s) loses or changes the live providers %s"
                            % (name.split("/assets/")[0] if name != DEFAULT_FONT else "root", ", ".join(gone[:4])))
    if BLUE_WELL not in now:
        problems.append("the BLUE boss bar's background is not in the pack (the plates ride a clear blue bar)")
    elif BLUE_WELL in old and now[BLUE_WELL] != old[BLUE_WELL]:
        problems.append("the BLUE boss bar's background is not the live one any more (it must stay clear)")
    cells = []
    for image, (first, count, rows, height, ascent) in sorted(PLATES.items()):
        size = png_size(z.read(image_of(BAR + image))) if image_of(BAR + image) in now else None
        if size:
            cells.append("%s %d x %dx%d" % (image[:-4], count, size[0] // (count // rows), size[1] // rows))
    notes.append("boss plates: E960..E969, E958..E95F, E96A and the Exile's E96B..E978 in %d default font%s, glyphs %s"
                 % (n_fonts, "" if n_fonts == 1 else "s", ", ".join(cells)))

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
    if len(sys.argv) != 4:
        raise SystemExit(__doc__)
    sys.exit(main(*sys.argv[1:]))
