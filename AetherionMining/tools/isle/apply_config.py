"""Put generated config sections into a plugin's YAML file, leaving everything else in it as it is.

  python apply_config.py <target.yml> <sections.yml> [--remove key ...] [--dry]

Every top-level section of <sections.yml> replaces the section of the same name in <target.yml> (with the comment
lines right above it); a section the target does not have yet is added at the end. --remove drops top-level
sections that are gone for good. The file is edited as text, so comments and the order of the other sections stay.
Used twice: on the jar's default config in the repo, and on the live file of a server in the swap round
("never overwrite live plugin YAMLs, patch them").
"""
import re
import sys

KEY = re.compile(r"^([A-Za-z0-9_-]+):")


def blocks(lines):
    """[(key or None, [lines])]: a head of loose lines, then one block per top-level key. A block starts at the
    comment lines right above its key and ends before the next block's comment lines."""
    starts = []
    for i, line in enumerate(lines):
        m = KEY.match(line)
        if m:
            j = i
            while j > 0 and lines[j - 1].startswith("#"):
                j -= 1
            starts.append((j, m.group(1)))
    out = []
    if not starts or starts[0][0] > 0:
        out.append((None, lines[:starts[0][0]] if starts else lines))
    for n, (j, key) in enumerate(starts):
        end = starts[n + 1][0] if n + 1 < len(starts) else len(lines)
        out.append((key, lines[j:end]))
    return out


def apply(target_text, sections_text, remove=()):
    new = {k: body for k, body in blocks(sections_text.splitlines()) if k}
    out, seen, changed = [], set(), []
    for key, body in blocks(target_text.splitlines()):
        if key in remove:
            changed.append("removed " + key)
            continue
        if key in new:
            tail = []
            while body and not body[-1].strip():          # keep the blank lines that separated it from the next
                tail.append(body.pop())
            fresh = list(new[key])
            while fresh and not fresh[-1].strip():
                fresh.pop()
            if fresh != body:
                changed.append("replaced " + key)
            out.extend(fresh + (tail or [""]))
            seen.add(key)
        else:
            out.extend(body)
    for key, body in new.items():
        if key not in seen:
            if out and out[-1].strip():
                out.append("")
            out.extend(body)
            changed.append("added " + key)
    return "\n".join(out).rstrip("\n") + "\n", changed


if __name__ == "__main__":
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    remove, dry = set(), "--dry" in sys.argv
    argv = sys.argv[1:]
    for i, a in enumerate(argv):
        if a == "--remove":
            remove.add(argv[i + 1])
            args.remove(argv[i + 1])
    target, sections = args[0], args[1]
    text, changed = apply(open(target, encoding="utf-8").read(), open(sections, encoding="utf-8").read(), remove)
    print("\n".join(changed) if changed else "nothing to change")
    if not dry:
        with open(target, "w", encoding="utf-8", newline="\n") as fh:
            fh.write(text)
