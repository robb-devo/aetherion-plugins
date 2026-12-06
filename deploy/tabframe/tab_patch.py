#!/usr/bin/env python3
"""The tab list in one Lullvane style (2026-12-06): TAB's header-footer off, tidier layout headings.

  python3 patch_tab_style.py <alias> <TAB folder> --check | --apply
  python3 patch_tab_style.py --network <brand.py> --backup <dir> --check | --apply

TAB/config.yml  header-footer.enabled: false. Header and footer are Core's TabFrame since the second round
                (the pack's art: plate, LULLVANE wordmark, the server's plaque, online and ping); TAB would
                overwrite them. Its designs stay in the file, unused.
                layout: headings (&6&l / &e&l after a slot number) take the brand gold, dividers the dim violet,
                the closing "LULLVANE" line the two brand colours. Nothing else in the layout moves, no slot is
                added or removed. Without a layout block (the hub) that part is simply skipped.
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
