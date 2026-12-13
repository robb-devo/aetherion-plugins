#!/usr/bin/env python3
"""spigot.yml: world-settings > default > entity-tracking-range > display (text edit, the file's layout kept).

  python3 spigot_display.py get <spigot.yml>           prints the value, or "unset (Paper's default)" / "no file"
  python3 spigot_display.py set <spigot.yml> <blocks>  sets it (adds the key under entity-tracking-range when missing),
                                                       prints "a -> b", "already b" or why nothing changed
Round lullmove: the Lullheart must be seen from both districts on mmo-m as it was on mmo-r.
"""
import os
import re
import sys


def find(lines):
    """Index of the display line (or None) and of its entity-tracking-range line, inside world-settings > default."""
    path = []
    etr = None
    for i, raw in enumerate(lines):
        line = raw.rstrip("\r\n")
        if not line.strip() or line.lstrip().startswith("#"):
            continue
        indent = len(line) - len(line.lstrip(" "))
        m = re.match(r"^\s*([A-Za-z0-9_-]+):\s*(.*)$", line)
        if not m:
            continue
        while path and path[-1][0] >= indent:
            path.pop()
        path.append((indent, m.group(1)))
        keys = [k for _, k in path]
        if keys == ["world-settings", "default", "entity-tracking-range"]:
            etr = i
        if keys == ["world-settings", "default", "entity-tracking-range", "display"]:
            return i, etr
    return None, etr


def main():
    if len(sys.argv) < 3:
        print(__doc__)
        return 2
    mode, path = sys.argv[1], sys.argv[2]
    if not os.path.isfile(path):
        print("no file")
        return 1
    with open(path, encoding="utf-8") as fh:
        lines = fh.readlines()
    i, etr = find(lines)
    old = None
    if i is not None:
        old = re.match(r"^\s*display:\s*([^#\s]*)", lines[i]).group(1)
    if mode == "get":
        print(old if old else "unset (Paper's default)")
        return 0
    if mode != "set" or len(sys.argv) < 4 or not sys.argv[3].isdigit():
        print(__doc__)
        return 2
    want = sys.argv[3]
    if old == want:
        print("already " + want)
        return 0
    if i is not None:
        indent = re.match(r"^(\s*)", lines[i]).group(1)
        lines[i] = indent + "display: " + want + "\n"
    elif etr is not None:
        base = len(lines[etr]) - len(lines[etr].lstrip(" "))
        lines.insert(etr + 1, " " * (base + 2) + "display: " + want + "\n")
    else:
        print("no entity-tracking-range under world-settings.default - left as it is")
        return 1
    tmp = path + ".lullmove-tmp"
    with open(tmp, "w", encoding="utf-8") as fh:
        fh.writelines(lines)
    st = os.stat(path)
    os.chmod(tmp, st.st_mode)
    try:
        os.chown(tmp, st.st_uid, st.st_gid)
    except OSError:
        pass
    os.replace(tmp, path)
    print("%s -> %s" % (old or "unset", want))
    return 0


if __name__ == "__main__":
    sys.exit(main())
