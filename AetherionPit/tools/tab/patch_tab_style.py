#!/usr/bin/env python3
"""The tab list in one Lullvane style (2026-12-06): TAB's header-footer off, the layout in the pack's own rows.

  python3 patch_tab_style.py <alias> <TAB folder> --check | --apply
  python3 patch_tab_style.py --network <brand.py> --backup <dir> --check | --apply

TAB/config.yml  header-footer.enabled: false. Header and footer are Core's TabFrame since the second round
                (the pack's art: plate, LULLVANE wordmark, the server's plaque, online and ping); TAB would
                overwrite them. Its designs stay in the file, unused.
                layout: headings (&6&l / &e&l after a slot number) take the brand gold, dividers the dim violet,
                the closing "LULLVANE" line the two brand colours. Nothing else in the layout moves, no slot is
                added or removed. Without a layout block (the hub) that part is simply skipped.
                Round 3 (Robb 2026-12-06 17:16, "ordentlicher, nicer, cleaner"): every heading, divider and stat
                slot is written in the pack's row font (aetherion:tab_row, gen_tab_art.py): headings in the 5x7
                gold lettering behind a violet gem, dividers as one gold ornament, stats
                as their own 7 x 7 icon, the label in soft lavender, the value in white (no emoji any more).
                TPS, RAM, version, status and the LULLVANE name rows leave the list (server data, and the header
                plate carries the name). Lines it does not know
                stay as they are. The layout's info rows get no ping bars (empty-slot-ping-value -1; the pack
                draws the "unknown" ping as nothing).
                Round 4 (2026-12-13): the panel is one plate in ink and brass (the pack's rendertype_gui shader);
                the labels' lavender becomes warm paper and the muted violet dim brass (RECOLOUR).
TAB/animations.yml  animation LullvaneTab (the name with a light sheen running across, every glyph bold) is
                added or replaced. Everything else in the file stays.
Rank prefixes are not touched: groups.yml keeps %aetherion_tab_prefix% (the shared special-rank record).
One display language: no vanilla title, nothing in chat.

--network reads ROOT and BACKENDS (alias -> server folder name) from the ops script brand.py (kept on Robb's PC, the
ids never go into this repo), copies every file it touches to <backup>/tabstyle/<alias>/ first and then patches.
After --apply the servers need `tab reload` (no restart).
"""
import importlib.util
import os
import re
import shutil
import sys

GOLD, VIOLET, DIM, SOFT = "F2C46B", "C99BFF", "5C4A7A", "8D7AA8"
WORD = "✦ LULLVANE ✦"
ANIM = "LullvaneTab"


def hexmix(a, b, t):
    ca = [int(a[i:i + 2], 16) for i in (0, 2, 4)]
    cb = [int(b[i:i + 2], 16) for i in (0, 2, 4)]
    return "".join("%02X" % round(x + (y - x) * t) for x, y in zip(ca, cb))


def base_colour(i, n):
    """gold -> violet -> gold along the word"""
    t = 0.0 if n < 2 else 1 - abs(2 * i / (n - 1) - 1)
    return hexmix(GOLD, VIOLET, t)


def frame(sheen):
    out = []
    n = len(WORD)
    for i, ch in enumerate(WORD):
        if ch == " ":
            out.append(" ")
            continue
        c = base_colour(i, n)
        w = max(0.0, 1 - abs(i - sheen) / 2.5) * 0.85 if sheen is not None else 0.0
        out.append("&#%s&l%s" % (hexmix(c, "FFFFFF", w), ch))
    return "".join(out)


def animation_block():
    frames = [frame(None)] * 18 + [frame(i) for i in range(-2, len(WORD) + 3)]
    return ANIM + ":\n  change-interval: 150\n  texts:\n" + "".join("  - '%s'\n" % f for f in frames)


def top_key(line):
    m = re.match(r"^([^\s#][^:]*):", line)
    return m.group(1).strip() if m else None


def block_end(lines, start):
    return next((i for i in range(start + 1, len(lines)) if top_key(lines[i]) is not None), len(lines))


def patch_header_footer(lines, alias):
    """header-footer.enabled: false. Since 2026-12-06 Core's TabFrame draws header and footer with the pack's art on
    every backend; TAB's own would overwrite it. The designs below stay as they are (switch back = enabled: true)."""
    start = next((i for i, l in enumerate(lines) if top_key(l) == "header-footer"), None)
    if start is None:
        return None, "no header-footer block"
    end = block_end(lines, start)
    k = next((i for i in range(start + 1, end) if re.match(r"^\s+enabled:", lines[i])), None)
    if k is None:
        return None, "header-footer has no enabled line"
    indent = re.match(r"^(\s+)", lines[k]).group(1)
    if indent != re.match(r"^(\s+)", next(l for l in lines[start + 1:end] if l.strip() and not l.lstrip().startswith("#"))).group(1):
        return None, "header-footer.enabled is not a direct child"
    out = list(lines)
    if lines[k].split(":", 1)[1].strip().lower() == "false":
        return out, "header-footer already off (TabFrame draws it)"
    out[k] = indent + "enabled: false"
    return out, "header-footer off (Core's TabFrame draws header and footer)"


HEADING = re.compile(r"(\d+\|)&[6e]&l")
DIV = re.compile(r"(\d+\|)&8&m-")
CLOSE = re.compile(r"(\d+\|)&6✦ LULLVANE ✦")


def patch_layout(lines):
    start = next((i for i, l in enumerate(lines) if top_key(l) == "layout"), None)
    if start is None:
        return lines, "no layout (skipped)"
    end = block_end(lines, start)
    out = list(lines)
    n = 0
    for i in range(start + 1, end):
        new = HEADING.sub(lambda m: m.group(1) + "&#%s&l" % GOLD, out[i])
        new = DIV.sub(lambda m: m.group(1) + "&#%s&m-" % DIM, new)
        new = CLOSE.sub(lambda m: m.group(1) + "&#%s✦ &#%sLULLVANE &#%s✦" % (GOLD, VIOLET, GOLD), new)
        if new != out[i]:
            out[i] = new
            n += 1
    return out, "layout: %d lines restyled" % n


# ----------------------------------------------------------------------------- round 3: the row font

ROW_FONT = "aetherion:tab_row"
CP_ROW_GEM, CP_ROW_ICON, CP_ROW_RULE = 0xE01F, 0xE020, 0xE03F       # gen_tab_art.py
TAB_ICONS = ("damage", "defense", "health", "crit", "crit_damage", "attack_spread", "speed", "mining", "fortune",
             "spread", "harvest", "fish_speed", "fish_catch", "catch", "coins", "shards", "area", "weather", "pet",
             "players", "island", "quarry", "ping")
LAV, WHITE, HEAD_GOLD, MUTED, SKY = "E9D8B4", "FFFFFF", "F2C94C", "9C8466", "8FD3FF"
# round 4 (2026-12-13, one panel in ink and brass): the labels' lavender and the muted violet of round 3 become
# warm paper and dim brass in rows that already carry the row font
RECOLOUR = {"CFC7E6": LAV, "8D7AA8": MUTED}
# placeholder -> (icon, label or "", colour of the value)
STATS = (
    ("aetherion_damage", "damage", "Damage", WHITE),
    ("aetherion_defense", "defense", "Defense", WHITE),
    ("aetherion_health", "health", "Health", WHITE),
    ("aetherion_crit_chance", "crit", "Crit Chance", WHITE),
    ("aetherion_crit_damage", "crit_damage", "Crit Damage", WHITE),
    ("aetherion_attack_spread", "attack_spread", "Atk Spread", WHITE),
    ("aetherion_speed", "speed", "Speed", WHITE),
    ("aetherion_mining_power", "mining", "Mining Power", WHITE),
    ("aetherion_fortune", "fortune", "Fortune", WHITE),
    ("aetherion_spread", "spread", "Spread", WHITE),
    ("aetherion_harvest", "harvest", "Harvest", WHITE),
    ("aetherion_fishing_speed", "fish_speed", "Fish Speed", WHITE),
    ("aetherion_fishing_catch", "fish_catch", "Fish Catch", WHITE),
    ("aetherion_catch_rate", "catch", "Catch Rate", WHITE),
    ("aetherion_coins", "coins", "Coins", HEAD_GOLD),
    ("aetherion_shards", "shards", "Shards", SKY),
    ("aetherion_area", "area", "", WHITE),
    ("aetherion_weather", "weather", "Weather", WHITE),
    ("aethermobs_pet_name", "pet", "", WHITE),
    ("aetherguild_island", "island", "", WHITE),
    ("ping", "ping", "Ping", WHITE),
)
CODES = re.compile(r"&#[0-9A-Fa-f]{6}|&[0-9a-fk-orA-FK-OR]|<[^>]+>")
# server data, not the player's; the brand's name (the header plate carries it); a label whose value row has its own
DROP = ("%tps%", "%memory-used%", "Version:", "Status:", "Aether Shards")


def glyph(cp):
    return "<white><font:%s>%s</font></white>" % (ROW_FONT, chr(cp))


def icon(name):
    return glyph(CP_ROW_ICON + TAB_ICONS.index(name))


def colour(hexcode, text):
    return "<color:#%s>%s</color>" % (hexcode, text)


def plain(text):
    return CODES.sub("", text).strip()


def restyle_slot(text):
    """One fixed slot's text in the row font, unchanged when it is not one we know, None when it goes."""
    if ROW_FONT in text:
        for old, new in RECOLOUR.items():
            text = text.replace("<color:#%s>" % old, "<color:#%s>" % new)
        return text
    bare = plain(text)
    if any(d in text for d in DROP):
        return None
    if "LULLVANE" in bare.upper() and "%" not in bare:
        return None
    if "&m" in text and bare.strip("-") == "":
        return glyph(CP_ROW_RULE)
    m = re.fullmatch(r"([A-Z][A-Z ]*[A-Z])(?:\s+(%online%))?", bare)
    if m and ("&l" in text or "<b>" in text):
        out = glyph(CP_ROW_GEM) + " " + "<color:#%s><font:%s>%s</font></color>" % (HEAD_GOLD, ROW_FONT, m.group(1))
        if m.group(2):
            out += " " + colour(MUTED, m.group(2))
        return out
    if "%online%" in text and "%online_max%" in text:
        return icon("players") + " " + colour(LAV, "Players") + " " + colour(WHITE, "%online%") \
            + colour(MUTED, "/%online_max%")
    for key, name, label, value in STATS:
        token = "%" + key + "%"
        at = bare.find(token)
        if at < 0:
            continue
        tail = bare[at + len(token):]
        unit = "%" if tail.startswith("%") else "ms" if tail.startswith("ms") else ""
        out = icon(name) + " "
        if label:
            out += colour(LAV, label) + " "
        return out + colour(value, token + unit)
    return text


SLOT = re.compile(r"^(\s*-\s*)(['\"]?)(\d+)\|(.*?)\2\s*$")


def patch_layout_art(lines):
    """Round 3 over the layout block: every fixed slot through restyle_slot, the info rows without ping bars."""
    start = next((i for i, l in enumerate(lines) if top_key(l) == "layout"), None)
    if start is None:
        return lines, "row art: no layout (skipped)"
    end = block_end(lines, start)
    out = lines[:start + 1]
    changed = dropped = 0
    columns = set()      # the columns (20 slots each) of this layout that already show something
    for i in range(start + 1, end):
        line = lines[i]
        if re.match(r"^\s+fixed-slots:", line):
            columns = set()
        ping = re.match(r"^(\s+)empty-slot-ping-value:\s*(\S+)\s*$", line)
        if ping:
            if ping.group(2) != "-1":
                line = ping.group(1) + "empty-slot-ping-value: -1"
                changed += 1
            out.append(line)
            continue
        m = SLOT.match(line)
        if not m:
            out.append(line)
            continue
        text = m.group(4)
        if m.group(2) == "'":
            text = text.replace("''", "'")
        new = restyle_slot(text)
        column = (int(m.group(3)) - 1) // 20
        if new is not None and new == glyph(CP_ROW_RULE) and column not in columns:
            new = None       # an ornament with nothing above it in its column divides nothing
        if new is None:
            dropped += 1
            continue
        if plain(new):
            columns.add(column)
        if new == text:
            out.append(line)
            continue
        out.append("%s'%s|%s'" % (m.group(1), m.group(3), new.replace("'", "''")))
        changed += 1
    out += lines[end:]
    return out, "row art: %d slots restyled, %d left the list" % (changed, dropped)


def preview_runs(text, row_font):
    """For tab_preview.py: (font or None, text, rgb) runs of a slot text (the tags this script writes, & colours)."""
    legacy = {"0": (0, 0, 0), "7": (170, 170, 170), "8": (85, 85, 85), "f": (255, 255, 255), "6": (255, 170, 0),
              "e": (255, 255, 85), "a": (85, 255, 85), "b": (85, 255, 255), "c": (255, 85, 85), "3": (0, 170, 170)}
    runs, rgb, stack, font = [], (255, 255, 255), [], None
    for tok in re.split(r"(<[^>]+>|&#[0-9A-Fa-f]{6}|&[0-9a-fk-or])", text):
        if not tok:
            continue
        if tok.startswith("<font:"):
            font = row_font
        elif tok == "</font>":
            font = None
        elif tok.startswith("<color:#"):
            stack.append(rgb)
            rgb = tuple(int(tok[8 + i:10 + i], 16) for i in (0, 2, 4))
        elif tok == "<white>":
            stack.append(rgb)
            rgb = (255, 255, 255)
        elif tok in ("</color>", "</white>"):
            rgb = stack.pop() if stack else (255, 255, 255)
        elif tok.startswith("&#"):
            rgb = tuple(int(tok[2 + i:4 + i], 16) for i in (0, 2, 4))
        elif tok.startswith("&") and len(tok) == 2:
            rgb = legacy.get(tok[1], rgb)
        elif tok.startswith("<"):
            continue
        else:
            runs.append((font, tok, rgb))
    return runs


# The realm's default layout as it is live (round 1 applied), for tab_preview.py and the tests.
SAMPLE_REALM = (
    (2, "&#F2C46B&lPROFILE"), (3, "%aetherion_level_title% &8· &7Lv %aetherion_level_colored%"),
    (6, "&#F2C46B&lPURSE"), (7, "&7Coins &6%aetherion_coins%"), (8, "&7Shards &b%aetherion_shards%"),
    (10, "&#F2C46B&lAREA"), (11, "&f%aetherion_area%"), (12, "&7Weather &f%aetherion_weather%"),
    (14, "&#F2C46B&lPET"), (15, "&f%aethermobs_pet_name%"),
    (22, "&#F2C46B&lPLAYERS &8%online%"),
    (42, "&#F2C46B&lCOMBAT"), (43, "&c⚔ Damage: &f%aetherion_damage%"), (44, "&7🛡 Defense: &f%aetherion_defense%"),
    (45, "&c❤ Health: &f%aetherion_health%"), (46, "&e✧ Crit Chance: &f%aetherion_crit_chance%%"),
    (47, "&6✧ Crit Damage: &f%aetherion_crit_damage%%"), (48, "&c✦ Atk Spread: &f%aetherion_attack_spread%"),
    (49, "&f⚡ Speed: &f%aetherion_speed%%"),
    (62, "&#F2C46B&lGATHERING"), (63, "&b⛏ Power: &f%aetherion_mining_power%"),
    (64, "&a💎 Fortune: &f%aetherion_fortune%"), (65, "&a✦ Spread: &f%aetherion_spread%"),
    (66, "&6🌾 Harvest: &f%aetherion_harvest%"), (67, "&b🎣 Fish Speed: &f%aetherion_fishing_speed%"),
    (68, "&3🐟 Fish Catch: &f%aetherion_fishing_catch%"), (69, "&6☘ Catch Rate: &f%aetherion_catch_rate%%"),
)


def patch_animations(text):
    block = animation_block()
    if re.search(r"(?m)^" + ANIM + r":", text):
        return re.sub(r"(?ms)^" + ANIM + r":\n.*?(?=^\S|\Z)", lambda _m: block, text, count=1)
    return text.rstrip("\n") + "\n\n" + block


def read(path):
    with open(path, encoding="utf-8", newline="") as f:
        raw = f.read()
    return raw, ("\r\n" if "\r\n" in raw else "\n")


def write_like(path, text):
    st = os.stat(path)
    tmp = path + ".tabstyle-tmp"
    with open(tmp, "w", encoding="utf-8", newline="") as f:
        f.write(text)
    os.chmod(tmp, st.st_mode & 0o7777)
    try:
        os.chown(tmp, st.st_uid, st.st_gid)
    except (PermissionError, AttributeError):
        pass
    os.replace(tmp, path)


def plan(alias, tab):
    """-> (list of (path, before, after), notes) or (None, [error])"""
    cfg, anim = os.path.join(tab, "config.yml"), os.path.join(tab, "animations.yml")
    for p in (cfg, anim):
        if not os.path.isfile(p):
            return None, ["%s missing" % p]
    notes, changes = [], []
    raw, nl = read(cfg)
    lines, note = patch_header_footer(raw.split(nl), alias)
    if lines is None:
        return None, ["config.yml: " + note]
    notes.append(note)
    lines, note = patch_layout(lines)
    notes.append(note)
    lines, note = patch_layout_art(lines)
    notes.append(note)
    new = nl.join(lines)
    try:
        import yaml
        doc = yaml.safe_load(new)
        assert doc["header-footer"]["enabled"] is False
    except ImportError:
        pass
    except Exception as exc:
        return None, ["config.yml would not parse: %s" % str(exc).splitlines()[0]]
    changes.append((cfg, raw, new))
    raw, nl = read(anim)
    new = patch_animations(raw.replace("\r\n", "\n")).replace("\n", nl)
    try:
        import yaml
        assert len(yaml.safe_load(new)[ANIM]["texts"]) > 20
    except ImportError:
        pass
    except Exception as exc:
        return None, ["animations.yml would not parse: %s" % str(exc).splitlines()[0]]
    notes.append("animation " + ANIM)
    changes.append((anim, raw, new))
    return changes, notes


def load_brand(path):
    spec = importlib.util.spec_from_file_location("brand_ids", path)
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod.ROOT, mod.BACKENDS


def run(targets, mode, backup):
    plans = {}
    for alias, tab in targets:
        changes, notes = plan(alias, tab)
        print("%-6s %s" % (alias, "; ".join(notes)))
        if changes is None:
            print("!! nothing touched")
            return 1
        plans[alias] = changes
    if mode == "--apply":
        for alias, changes in plans.items():
            for path, before, after in changes:
                if backup:
                    dest = os.path.join(backup, "tabstyle", alias, os.path.basename(path))
                    os.makedirs(os.path.dirname(dest), exist_ok=True)
                    shutil.copy2(path, dest)
        for alias, changes in plans.items():
            for path, before, after in changes:
                if after != before:
                    write_like(path, after)
        print("written; now `tab reload` on each backend")
    return 0


def main(argv):
    if len(argv) == 5 and argv[0] == "--network" and argv[2] == "--backup" and argv[4] in ("--check", "--apply"):
        root, backends = load_brand(argv[1])
        targets = [(a, os.path.join(root, sid, "plugins", "TAB")) for a, sid in backends.items()]
        return run(targets, argv[4], argv[3])
    if len(argv) == 3 and argv[2] in ("--check", "--apply"):
        return run([(argv[0], argv[1])], argv[2], None)
    print(__doc__)
    return 2


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
