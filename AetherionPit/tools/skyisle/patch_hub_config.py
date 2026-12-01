#!/usr/bin/env python3
"""The hub polish round's config (2026-12-01): the hub's TAB like the game servers, Core leaves the language
question to AetherionPit.

  python3 patch_hub_config.py <hub plugins folder> --check | --apply

TAB/config.yml: in scoreboard-teams, the sorting type GROUPS:admin,default becomes
PLACEHOLDER_A_TO_Z:%aetherion_tab_sort% (AetherionPit's badge order); PLACEHOLDER_A_TO_Z:%player% stays after it.
TAB/groups.yml: _DEFAULT_, default and admin show %aetherion_tab_prefix% as tab and name tag prefix, as on mmo-r.
AetherionCore/config.yml: network.language-picker: false. Core then no longer opens the language menu by itself
50 ticks after the join (over the resource pack's question, with its click even when the open is cancelled);
AetherionPit's HubArrival opens it once the pack is in. Core still handles the menu's clicks and its one re-ask.
Edits single lines only (comments and the rest stay as they are), keeps owner and mode, a second run changes
nothing. TAB/users.yml is only counted: a player with an own tabprefix there keeps it.
"""
import os
import re
import sys

SORT = "PLACEHOLDER_A_TO_Z:%aetherion_tab_sort%"
PREFIX = '"%aetherion_tab_prefix%"'
GROUPS = ("_DEFAULT_", "default", "admin")


def top_key(line):
    m = re.match(r"^([^\s#][^:]*):", line)
    return m.group(1).strip().strip("'\"") if m else None


def block_end(lines, start):
    return next((i for i in range(start + 1, len(lines)) if top_key(lines[i]) is not None), len(lines))


def patch_tab_config(lines):
    out = list(lines)
    start = next((i for i, l in enumerate(out) if top_key(l) == "scoreboard-teams"), None)
    if start is None:
        return None, "no scoreboard-teams block"
    end = block_end(out, start)
    block = range(start + 1, end)
    if any(SORT in out[i] for i in block):
        return out, "sorting already by %aetherion_tab_sort%"
    st = next((i for i in block if re.match(r"^\s+sorting-types:\s*$", out[i])), None)
    if st is None:
        return None, "no sorting-types list in scoreboard-teams"
    items = []
    for i in range(st + 1, end):
        if re.match(r"^\s*(#.*)?$", out[i]):
            continue
        if re.match(r"^\s*-\s", out[i]):
            items.append(i)
            continue
        break
    groups = [i for i in items if re.match(r"""^\s*-\s*['"]?GROUPS:admin,default['"]?\s*$""", out[i])]
    if len(groups) != 1:
        return None, "sorting-types has no single 'GROUPS:admin,default' item: %s" % [out[i].strip() for i in items]
    if not any("%player%" in out[i] for i in items):
        return None, "sorting-types has no %player% item"
    i = groups[0]
    indent = re.match(r"^(\s*)", out[i]).group(1)
    out[i] = indent + "- " + SORT
    return out, "sorting-types: GROUPS:admin,default -> " + SORT


def patch_tab_groups(lines):
    out = list(lines)
    notes = []
    for group in GROUPS:
        start = next((i for i, l in enumerate(out) if top_key(l) == group), None)
        if start is None:
            notes.append("%s: no such group (left alone)" % group)
            continue
        end = block_end(out, start)
        seen = set()
        for i in range(start + 1, end):
            m = re.match(r"^(\s+)(tabprefix|tagprefix):(.*)$", out[i])
            if m:
                seen.add(m.group(2))
                if m.group(3).strip() != PREFIX:
                    notes.append("%s.%s: %s -> %s" % (group, m.group(2), m.group(3).strip() or "(empty)", PREFIX))
                    out[i] = m.group(1) + m.group(2) + ": " + PREFIX
        indent = "  "
        for i in range(start + 1, end):
            m = re.match(r"^(\s+)\S", out[i])
            if m and not out[i].lstrip().startswith("#"):
                indent = m.group(1)
                break
        for key in ("tagprefix", "tabprefix"):
            if key not in seen:
                out.insert(start + 1, indent + key + ": " + PREFIX)
                notes.append("%s.%s: added %s" % (group, key, PREFIX))
    return out, notes


def patch_core(lines):
    out = list(lines)
    start = next((i for i, l in enumerate(out) if top_key(l) == "network"), None)
    if start is None:
        return None, "no network block"
    end = block_end(out, start)
    keys = [i for i in range(start + 1, end) if re.match(r"^\s+[A-Za-z0-9_-]+:", out[i])]
    if not keys:
        return None, "the network block is empty"
    indent = re.match(r"^(\s+)", out[keys[0]]).group(1)
    for i in keys:
        m = re.match(r"^(\s+)language-picker:(.*)$", out[i])
        if m and m.group(1) == indent:
            if m.group(2).strip().lower() == "false":
                return out, "network.language-picker already false"
            note = "network.language-picker: %s -> false" % m.group(2).strip()
            out[i] = indent + "language-picker: false"
            return out, note
    hub = [i for i in keys if re.match(r"^" + indent + r"this-server:\s*['\"]?hub['\"]?\s*(#.*)?$", out[i])]
    if len(hub) != 1:
        return None, "network.this-server is not hub"
    # right under this-server (a plain value, so the new line cannot land inside a list)
    out.insert(hub[0] + 1, indent + "language-picker: false")
    return out, "network.language-picker: added false (AetherionPit asks once the pack is in)"


def users_note(path):
    if not os.path.isfile(path):
        return "TAB users.yml: none"
    with open(path, encoding="utf-8") as f:
        n = sum(1 for l in f if re.match(r"^\s+(tabprefix|tagprefix):", l))
    return "TAB users.yml: %d own tab/tag prefixes (kept as they are)" % n


def read(path):
    with open(path, encoding="utf-8") as f:
        raw = f.read()
    nl = "\r\n" if "\r\n" in raw else "\n"
    return raw, nl


def write_like(path, text):
    """Replaces path in one step, keeping its owner and mode (the server's user must still be able to write it)."""
    st = os.stat(path)
    tmp = path + ".hubpolish-tmp"
    with open(tmp, "w", encoding="utf-8", newline="") as f:
        f.write(text)
    os.chmod(tmp, st.st_mode & 0o7777)
    try:
        os.chown(tmp, st.st_uid, st.st_gid)
    except PermissionError:
        pass
    os.replace(tmp, path)


def main():
    if len(sys.argv) != 3 or sys.argv[2] not in ("--check", "--apply"):
        print(__doc__)
        return 2
    plugins, mode = sys.argv[1], sys.argv[2]
    files = {
        "tab": os.path.join(plugins, "TAB", "config.yml"),
        "groups": os.path.join(plugins, "TAB", "groups.yml"),
        "core": os.path.join(plugins, "AetherionCore", "config.yml"),
    }
    for f in files.values():
        if not os.path.isfile(f):
            print("!! %s missing" % f)
            return 1
    done = {}
    raw, nl = read(files["tab"])
    new, note = patch_tab_config(raw.split(nl))
    if new is None:
        print("!! TAB config.yml: " + note)
        return 1
    print("TAB config.yml: " + note)
    done["tab"] = (raw, nl.join(new))
    raw, nl = read(files["groups"])
    new, notes = patch_tab_groups(raw.split(nl))
    for n in notes:
        print("TAB groups.yml: " + n)
    done["groups"] = (raw, nl.join(new))
    raw, nl = read(files["core"])
    new, note = patch_core(raw.split(nl))
    if new is None:
        print("!! AetherionCore config.yml: " + note)
        return 1
    print("AetherionCore config.yml: " + note)
    done["core"] = (raw, nl.join(new))
    print(users_note(os.path.join(plugins, "TAB", "users.yml")))
    if mode == "--apply":
        for key, (before, after) in done.items():
            if after != before:
                write_like(files[key], after)
        print("hub config: written")
    return 0


if __name__ == "__main__":
    sys.exit(main())
