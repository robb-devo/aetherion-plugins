#!/usr/bin/env python3
"""What a live plugin jar holds that the new one does not (docs/tools/jar-surface-diff.ps1 in Python), sorted out.

  python3 surface.py <live jar> <new jar> <expected_missing.txt> [<explained.txt>]

Surface = classes, resources (outside META-INF), plugin.yml commands, config.yml top-level keys. A MISSING item is
  expected    one of the lines of expected_missing.txt (round deep: what main removed since the jars of rounds
              curvestash, mainisle and the fishing fix, 129 lines: the old dungeon engine, the old dungeon gear,
              the old Sentinel rite and snowman, the old Floor 1 rooms, the Ore Ridge camp's command; a class by its
              name, anything else as "<kind> <name>"),
  earlier     removed from main by an earlier PR (explained.txt, optional: deleted files, removed type
              declarations, plugin.yml commands and config.yml keys in main's history),
  anonymous   a numbered inner class (Outer$1): javac numbers them anew whenever the outer class changes,
or none of these: then "!!" - the live jar holds something main never removed (built from another tree?).
Prints one summary line and one "!!" line per unexplained item; exit 1 when there is one.
"""
import re
import sys
import zipfile


def surface(path):
    z = zipfile.ZipFile(path)
    out = {"class": set(), "resource": set(), "command": set(), "config": set()}
    for n in z.namelist():
        if n.endswith("/"):
            continue
        if n.endswith(".class"):
            out["class"].add(n[:-6].replace("/", "."))
        elif not n.startswith("META-INF/"):
            out["resource"].add(n)
        if n in ("plugin.yml", "config.yml"):
            text = z.read(n).decode("utf-8", "replace")
            if n == "plugin.yml":
                inside = False
                for line in re.split(r"\r?\n", text):
                    if re.match(r"^commands:\s*$", line):
                        inside = True
                        continue
                    if inside and re.match(r"^\S", line):
                        inside = False
                    m = re.match(r"^  ([A-Za-z0-9_-]+):", line)
                    if inside and m:
                        out["command"].add(m.group(1))
            else:
                for line in re.split(r"\r?\n", text):
                    m = re.match(r"^([A-Za-z0-9_-]+):", line)
                    if m:
                        out["config"].add(m.group(1))
    return out


def load_explained(path):
    classes, nested, other = set(), set(), set()
    lines = [] if path in (None, "-") else open(path, encoding="utf-8")
    for line in lines:
        parts = line.split()
        if not parts:
            continue
        if parts[0] == "class":
            classes.add(parts[1])
        elif parts[0] == "nested" and len(parts) == 3:
            nested.add((parts[1], parts[2]))
        elif len(parts) == 2:
            other.add((parts[0], parts[1]))
    pkgs = {}
    for outer, name in nested:
        pkgs.setdefault(outer.rsplit(".", 1)[0], set()).add(name)
    return classes, nested, other, pkgs


def earlier(kind, name, ex):
    classes, nested, other, pkgs = ex
    if kind != "class":
        return (kind, name) in other
    if name in classes:
        return True
    top = name.split("$", 1)[0]
    if top in classes:
        return True
    inner = name.rsplit("$", 1)[-1] if "$" in name else None
    if inner and (top, inner) in nested:
        return True
    if not inner:
        # a second top-level class in another file of the same package
        pkg, simple = name.rsplit(".", 1)
        return simple in pkgs.get(pkg, set())
    return False


def main(old_path, new_path, expected_path, explained_path=None):
    old, new = surface(old_path), surface(new_path)
    expected = {l.strip() for l in open(expected_path, encoding="utf-8") if l.strip()}
    ex = load_explained(explained_path)
    counts = {"expected": 0, "earlier": 0, "anonymous": 0}
    bad = []
    total = 0
    for kind in ("class", "command", "config", "resource"):
        for name in sorted(old[kind] - new[kind]):
            total += 1
            if (kind == "class" and name in expected) or ("%s %s" % (kind, name)) in expected:
                counts["expected"] += 1
            elif earlier(kind, name, ex):
                counts["earlier"] += 1
            elif kind == "class" and re.search(r"\$\d+$", name):
                counts["anonymous"] += 1
            else:
                bad.append("%s %s" % (kind, name))
    added = sum(len(new[k] - old[k]) for k in new)
    print("MISSING %d = %d expected + %d removed earlier in main + %d anonymous%s; %d added"
          % (total, counts["expected"], counts["earlier"], counts["anonymous"],
             " + %d UNEXPLAINED" % len(bad) if bad else "", added))
    for b in bad[:40]:
        print("!! MISSING %s (main never removed it)" % b)
    if len(bad) > 40:
        print("!! ... and %d more" % (len(bad) - 40))
    return 1 if bad else 0


if __name__ == "__main__":
    if len(sys.argv) not in (4, 5):
        print(__doc__)
        sys.exit(2)
    try:
        sys.exit(main(*sys.argv[1:]))
    except (OSError, zipfile.BadZipFile) as e:
        print("!! surface: %s" % type(e).__name__)
        sys.exit(1)
