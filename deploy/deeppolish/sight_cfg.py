#!/usr/bin/env python3
"""Round deeppolish: the one value of a live plugins/AetherionDungeons/config.yml that must change, in its own line.

  python3 sight_cfg.py plan  <config.yml>
  python3 sight_cfg.py apply <config.yml> <out>

map.secret-sight-value says from which Chest Sight node value on the compass marks the rooms that still hide a secret.
The node's value is its glow reach in blocks (12/24/48 for ranks 1-3); the 3.0 that round deep wrote let every rank
see them. The new jar says 48.0 (rank 3), but a key the live file holds wins over the jar's, so that line changes:
  plan   exit 0: nothing to change (the file says 48.0 already, has no such key so the jar's 48.0 counts, there is no
                 file yet, or it holds another value that someone set by hand: that one stays, with a note);
         exit 10: the line says 3.0 and becomes 48.0;
         exit 1: the file cannot be read as expected (a "!!" line says why).
  apply  writes the file with only that line changed to <out> (the value, nothing else: indentation and a comment on
         the line stay) and proves it: every other line is the same, and with PyYAML at hand the whole file parses to
         the same tree but that one value. Exit 0, else 1 with a "!!" line.
Standard library only (PyYAML when the host has it).
"""
import re
import sys

KEY = "secret-sight-value"
OLD = 3.0
NEW = "48.0"
TOP = re.compile(r"^map:\s*(#.*)?$")
LEAF = re.compile(r"^(?P<indent> +)" + re.escape(KEY) + r":(?P<gap> +)(?P<value>[^#\s]+)(?P<rest>\s*(#.*)?)$")


def find(lines):
    """(index of the value's line or None, note). Raises ValueError when the file is not as expected."""
    tops = [i for i, line in enumerate(lines) if TOP.match(line)]
    if not tops:
        if any(re.match(r"^map\s*:", line) for line in lines):
            raise ValueError("the top-level map: is not a plain block (written inline?)")
        return None, "no map: section in the file"
    if len(tops) > 1:
        raise ValueError("the file has %d top-level map: lines" % len(tops))
    start = tops[0] + 1
    end = start
    while end < len(lines):
        line = lines[end]
        if line.strip() and not line.startswith((" ", "\t", "#")):
            break
        end += 1
    block = [i for i in range(start, end) if lines[i].strip() and not lines[i].lstrip().startswith("#")]
    if not block:
        return None, "map: is empty"
    indent = len(lines[block[0]]) - len(lines[block[0]].lstrip(" "))
    hits = [i for i in block if re.match(r"^ {%d}%s\s*:" % (indent, re.escape(KEY)), lines[i])]
    if not hits:
        return None, "no map.%s in the file" % KEY
    if len(hits) > 1:
        raise ValueError("map.%s stands %d times in the file" % (KEY, len(hits)))
    if not LEAF.match(lines[hits[0]]):
        raise ValueError("the map.%s line is not one plain value: %r" % (KEY, lines[hits[0]].strip()[:80]))
    return hits[0], ""


def value_of(line):
    raw = LEAF.match(line).group("value").strip("'\"")
    try:
        return float(raw)
    except ValueError:
        return None


def plan(path):
    try:
        text = open(path, encoding="utf-8").read()
    except FileNotFoundError:
        print("no config.yml: the plugin writes the jar's own (48.0)")
        return 0
    lines = text.split("\n")
    try:
        at, note = find(lines)
    except ValueError as e:
        print("!! config.yml: %s" % e)
        return 1
    if at is None:
        print("%s: the jar's 48.0 counts" % note)
        return 0
    v = value_of(lines[at])
    if v == OLD:
        print("map.%s 3.0 -> %s (line %d)" % (KEY, NEW, at + 1))
        return 10
    if v == float(NEW):
        print("map.%s is %s already" % (KEY, NEW))
        return 0
    print("NOTE map.%s is %s (set by hand?): left as it is" % (KEY, LEAF.match(lines[at]).group("value")))
    return 0


def apply(path, out):
    raw = open(path, "rb").read()
    text = raw.decode("utf-8")
    crlf = "\r\n" in text
    lines = text.replace("\r\n", "\n").split("\n")
    try:
        at, note = find(lines)
    except ValueError as e:
        print("!! config.yml: %s" % e)
        return 1
    if at is None or value_of(lines[at]) != OLD:
        print("!! config.yml: map.%s is not 3.0 (%s) - nothing to write" % (KEY, note or lines[at].strip()))
        return 1
    m = LEAF.match(lines[at])
    new_lines = list(lines)
    new_lines[at] = m.group("indent") + KEY + ":" + m.group("gap") + NEW + m.group("rest")
    diff = [i for i in range(len(lines)) if lines[i] != new_lines[i]]
    if diff != [at] or len(new_lines) != len(lines):
        print("!! config.yml: the change would touch more than one line")
        return 1
    result = "\n".join(new_lines)
    if crlf:
        result = result.replace("\n", "\r\n")
    try:
        import yaml  # noqa: PLC0415 (only when the host has it)
    except ImportError:
        yaml = None
    if yaml is not None:
        try:
            before = yaml.safe_load(text)
            after = yaml.safe_load(result)
        except yaml.YAMLError as e:
            print("!! config.yml does not parse: %s" % str(e).splitlines()[0][:120])
            return 1
        if not isinstance(after, dict) or float(after.get("map", {}).get(KEY)) != float(NEW):
            print("!! config.yml: the written file does not say map.%s %s" % (KEY, NEW))
            return 1
        after["map"][KEY] = before["map"][KEY]
        if after != before:
            print("!! config.yml: the written file differs in more than map.%s" % KEY)
            return 1
    with open(out, "wb") as f:
        f.write(result.encode("utf-8"))
    print("map.%s 3.0 -> %s written (line %d)%s" % (KEY, NEW, at + 1, "" if yaml is not None else ", no PyYAML here"))
    return 0


if __name__ == "__main__":
    if len(sys.argv) == 3 and sys.argv[1] == "plan":
        sys.exit(plan(sys.argv[2]))
    if len(sys.argv) == 4 and sys.argv[1] == "apply":
        sys.exit(apply(sys.argv[2], sys.argv[3]))
    print(__doc__)
    sys.exit(2)
