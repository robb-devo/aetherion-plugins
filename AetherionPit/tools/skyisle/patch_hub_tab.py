#!/usr/bin/env python3
"""The hub's TAB (2026-12-01): sorted like the game servers and wearing the same badges.

  python3 patch_hub_tab.py <hub plugins/TAB folder> --check | --apply

config.yml: in scoreboard-teams, the sorting type GROUPS:admin,default becomes
PLACEHOLDER_A_TO_Z:%aetherion_tab_sort% (AetherionPit's badge order); PLACEHOLDER_A_TO_Z:%player% stays after it.
groups.yml: _DEFAULT_, default and admin show %aetherion_tab_prefix% as tab and name tag prefix, as on mmo-r.
Edits single lines only (comments and the rest stay as they are); a second run changes nothing.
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


def patch_config(lines):
    out = list(lines)
    start = next((i for i, l in enumerate(out) if top_key(l) == "scoreboard-teams"), None)
    if start is None:
        return None, "no scoreboard-teams block"
    end = next((i for i in range(start + 1, len(out)) if top_key(out[i]) is not None), len(out))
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


def patch_groups(lines):
    out = list(lines)
    notes = []
    for group in GROUPS:
        start = next((i for i, l in enumerate(out) if top_key(l) == group), None)
        if start is None:
            notes.append("%s: no such group (left alone)" % group)
            continue
        end = next((i for i in range(start + 1, len(out)) if top_key(out[i]) is not None), len(out))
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


def main():
    if len(sys.argv) != 3 or sys.argv[2] not in ("--check", "--apply"):
        print(__doc__)
        return 2
    tab, mode = sys.argv[1], sys.argv[2]
    cfg, grp = os.path.join(tab, "config.yml"), os.path.join(tab, "groups.yml")
    for f in (cfg, grp):
        if not os.path.isfile(f):
            print("!! TAB: %s missing" % f)
            return 1
    with open(cfg, encoding="utf-8") as f:
        c_raw = f.read()
    with open(grp, encoding="utf-8") as f:
        g_raw = f.read()
    nl_c = "\r\n" if "\r\n" in c_raw else "\n"
    nl_g = "\r\n" if "\r\n" in g_raw else "\n"
    c_new, c_note = patch_config(c_raw.split(nl_c))
    if c_new is None:
        print("!! TAB config.yml: " + c_note)
        return 1
    g_new, g_notes = patch_groups(g_raw.split(nl_g))
    print("TAB config.yml: " + c_note)
    for n in g_notes:
        print("TAB groups.yml: " + n)
    if mode == "--apply":
        c_out, g_out = nl_c.join(c_new), nl_g.join(g_new)
        if c_out != c_raw:
            write_like(cfg, c_out)
        if g_out != g_raw:
            write_like(grp, g_out)
        print("TAB: written")
    return 0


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


if __name__ == "__main__":
    sys.exit(main())
