"""Put a deep patch into a live plugin YAML, key by key, leaving every other line of the file as it is.

  python3 deep_patch.py <target.yml> <patch.yml> [--dry]

The `*.patch.yml` drafts of places.py name only the leaves that change (an NPC's x, y, z, yaw; a camp's spot; a
pad's box). Each leaf of the patch replaces the leaf of the same path in the target, in its own line; a path the
target does not have yet is added at the end of its parent's block. Nothing else is touched: comments, order, the
keys beside it and the file's own indentation stay ("never overwrite live plugin YAMLs, patch them").
AetherionMining/tools/isle/apply_config.py is the other tool: it swaps whole top-level sections.

The patch must be what places.py writes: nested maps of plain values, two spaces a level, no lists. The target may
be any block-style YAML. A leaf of the target that is a list or a map written in braces is refused (nothing is
written then). With PyYAML at hand the result is proved: target, patched, must equal target deep-merged with patch.
Standard library only otherwise.
"""
import re
import sys

LINE = re.compile(r"^( *)('[^']*'|\"[^\"]*\"|[^\s#:'\"-][^:#]*?) *:(?: +(.*?))? *$")


def name(m):
    k = m.group(2)
    return k[1:-1] if k[0] in "'\"" else k


def read_patch(text):
    """[(path tuple, raw value text)] of every leaf, in the patch's order."""
    out, stack = [], []
    for n, line in enumerate(text.splitlines(), 1):
        if not line.strip() or line.lstrip().startswith("#"):
            continue
        m = LINE.match(line)
        if not m or len(m.group(1)) % 2:
            sys.exit("patch line %d is not 'key: value' on a two-space grid: %r" % (n, line))
        depth = len(m.group(1)) // 2
        key = name(m)
        value = m.group(3)
        if depth > len(stack):
            sys.exit("patch line %d is indented too far" % n)
        del stack[depth:]
        stack.append(key)
        if value is not None and value != "":
            if value[0] in "[{|>&*!":
                sys.exit("patch line %d: only plain values (%r)" % (n, value))
            out.append((tuple(stack), value))
    return out


def indent_of(line):
    return len(line) - len(line.lstrip(" "))


def is_text(line):
    s = line.strip()
    return bool(s) and not s.startswith("#")


def block_end(lines, at):
    """The index after the last line of the block that starts at lines[at] (a 'key:' line)."""
    n = indent_of(lines[at])
    end = at + 1
    for i in range(at + 1, len(lines)):
        if not is_text(lines[i]):
            continue
        k = indent_of(lines[i])
        if k < n or (k == n and not lines[i].lstrip().startswith("- ")):
            break
        end = i + 1
    return end


def child_indent(lines, at, end):
    for i in range(at + 1, end):
        if is_text(lines[i]) and not lines[i].lstrip().startswith("- "):
            return indent_of(lines[i])
    return indent_of(lines[at]) + 2


def find(lines, start, end, indent, key):
    for i in range(start, end):
        if not is_text(lines[i]) or indent_of(lines[i]) != indent:
            continue
        m = LINE.match(lines[i])
        if m and name(m) == key:
            return i, m
    return None, None


def patch(text, leaves):
    lines = text.split("\n")
    tail = ""
    if lines and lines[-1] == "":
        lines.pop()
        tail = "\n"
    log = []
    for path, value in leaves:
        start, end, indent = 0, len(lines), 0
        top = [l for l in lines if is_text(l)]
        if top:
            indent = min(indent_of(l) for l in top)
        at = None
        for depth, key in enumerate(path):
            i, m = find(lines, start, end, indent, key)
            last = depth == len(path) - 1
            if i is None:                                             # add the rest of the path at the block's end
                new = []
                for k, name in enumerate(path[depth:]):
                    pad = " " * (indent + 2 * k)
                    new.append(pad + name + ":" + (" " + value if depth + k == len(path) - 1 else ""))
                while end > start and not is_text(lines[end - 1]):    # before the next block's comment lines
                    end -= 1
                lines[end:end] = new
                log.append(("add", path, value))
                at = None
                break
            old = m.group(3)
            if last:
                if old is None or old == "":
                    if block_end(lines, i) > i + 1 and any(is_text(l) for l in lines[i + 1:block_end(lines, i)]):
                        sys.exit("%s is a map or a list in the target, a plain value in the patch" % ".".join(path))
                elif old[0] in "[{|>":
                    sys.exit("%s is a list or a braced map in the target (%r)" % (".".join(path), old))
                bare = re.sub(r"\s+#.*$", "", old or "") if old and old[0] not in "'\"" else (old or "")
                more = block_end(lines, i)                              # a value that runs on over further lines
                if more > i + 1 and old:
                    bare = " ".join([bare] + [l.strip() for l in lines[i + 1:more] if is_text(l)])
                    del lines[i + 1:more]
                    old = bare
                if bare != value:
                    note = (old or "")[len(bare):] if old and old[0] not in "'\"" else ""
                    lines[i] = "%s%s: %s%s" % (m.group(1), m.group(2), value, note)
                    log.append(("set", path, "%s -> %s" % (bare, value)))
                at = i
                break
            if old not in (None, "") and not old.startswith("#"):
                if old.strip() in ("{}", "~", "null", "''", '""'):
                    lines[i] = "%s%s:" % (m.group(1), m.group(2))          # an empty map: open it
                else:
                    sys.exit("%s is a plain value in the target (%r), a map in the patch" % (".".join(path[:depth + 1]), old))
            e = block_end(lines, i)
            start, end, indent = i + 1, e, child_indent(lines, i, e)
    return "\n".join(lines) + tail, log


def merged(a, b):
    if isinstance(a, dict) and isinstance(b, dict):
        out = dict(a)
        for k, v in b.items():
            out[k] = merged(a[k], v) if k in a else v
        return out
    return b


def main(argv):
    dry = "--dry" in argv
    args = [a for a in argv if not a.startswith("--")]
    if len(args) != 2:
        sys.exit(__doc__)
    target, source = args
    raw = open(target, encoding="utf-8", newline="").read()
    crlf = "\r\n" in raw
    before = raw.replace("\r\n", "\n")
    patch_text = open(source, encoding="utf-8").read()
    leaves = read_patch(patch_text)
    after, log = patch(before, leaves)
    try:
        import yaml
    except ImportError:
        yaml = None
    if yaml is not None:
        want = merged(yaml.safe_load(before) or {}, yaml.safe_load(patch_text) or {})
        if yaml.safe_load(after) != want:
            sys.exit("deep_patch: the patched file is not target + patch; nothing written")
    else:
        got = dict(read_leaves(after))
        miss = [".".join(p) for p, v in leaves if got.get(p) != v]
        if miss:
            sys.exit("deep_patch: not set as asked: %s; nothing written" % ", ".join(miss[:8]))
    for kind, path, what in log:
        print("  %s %s: %s" % (kind, ".".join(path), what))
    print("deep_patch: %d leaves in the patch, %d set, %d added, %d already right%s%s" % (
        len(leaves), sum(k == "set" for k, _, _ in log), sum(k == "add" for k, _, _ in log),
        len(leaves) - len(log), "" if yaml else " (no PyYAML: checked leaf by leaf only)", " (dry run)" if dry else ""))
    if not dry and after != before:
        with open(target, "w", encoding="utf-8", newline="") as fh:
            fh.write(after.replace("\n", "\r\n") if crlf else after)


def read_leaves(text):
    """Every 'key: plain value' line of a block YAML with its path (for the check without PyYAML)."""
    stack = []
    for line in text.split("\n"):
        if not is_text(line):
            continue
        m = LINE.match(line)
        if not m:
            continue
        n = len(m.group(1))
        while stack and stack[-1][0] >= n:
            stack.pop()
        stack.append((n, name(m)))
        v = m.group(3)
        if v:
            yield tuple(k for _, k in stack), (re.sub(r"\s+#.*$", "", v) if v[0] not in "'\"" else v)


if __name__ == "__main__":
    main(sys.argv[1:])
