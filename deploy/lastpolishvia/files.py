#!/usr/bin/env python3
"""The file work of the last mining polish (2026-12-09). Standard library only.

  python3 files.py via <proxy>/plugins/viaversion/config.yml [--check]
      C2 / R26: players were kicked with "You are sending too many packets!" right after a client hitch (death
      screen, timeout, Lullveins). That is ViaVersion's packet limit on the proxy: after a freeze the client sends
      everything it held back at once (GrimAC's ping answers among them). The limit goes off on the proxy only
      (current ViaVersion: packet-limiter enabled false; old ViaVersion: max-pps -1, tracking-period -1);
      Paper's own packet limiter on every backend stays as it is.
      Last line: "via TODO ...", "via DONE ...", "via ALREADY ..." or "via SKIP ..." (nothing written).

  python3 files.py find <server dir>...
      R5: the first-join line on the hub that says to click the chat to go to Lullvane is in none of our plugins.
      Read only: lists the lines of the third-party plugin files (and the server's own text files) that name Lullvane
      together with a click, a command or a link, so the next step knows where it lives. Prints "find NONE" when
      nothing matches.
"""
import os
import re
import sys

VIA_WANT = {"max-pps": "-1", "tracking-period": "-1"}
OURS = re.compile(r"^(Aetherion|Aether|AetherMobs|aetherion)", re.I)
TEXT = (".yml", ".yaml", ".json", ".toml", ".conf", ".txt", ".properties", ".lang", ".mm", ".msg")
CLICK = re.compile(r"click|klick|open_url|run_command|suggest_command|<click|/lullvane|clickEvent", re.I)
NAME = re.compile(r"lullvane", re.I)


def write(path, text):
    tmp = path + ".lastpolish-tmp"
    with open(tmp, "w", encoding="utf-8", newline="") as fh:
        fh.write(text)
    st = os.stat(path)
    try:
        os.chown(tmp, st.st_uid, st.st_gid)
    except OSError:
        pass
    os.chmod(tmp, st.st_mode & 0o7777)
    os.replace(tmp, path)


def via(path, check):
    """Two layouts. Old ViaVersion: top-level max-pps / tracking-period (set both to -1). Current ViaVersion
    (5.x): a top-level block "packet-limiter:" with "enabled: true" inside; enabled goes to false, which turns the
    per-second and the sustained kick off together. Nothing else in the file changes, line endings stay."""
    text = open(path, encoding="utf-8", newline="").read()
    lines = text.splitlines(keepends=True)
    # the current layout: the indented lines under a top-level "packet-limiter:"
    block, inside = None, False
    for i, line in enumerate(lines):
        bare = line.rstrip("\r\n")
        if re.match(r"^packet-limiter:\s*(#.*)?$", bare):
            if block is not None:
                return "SKIP packet-limiter appears twice", 1
            block, inside = [], True
            continue
        if inside:
            if bare.strip() == "" or bare.lstrip().startswith("#"):
                continue
            if not bare.startswith((" ", "\t")):
                inside = False
                continue
            m = re.match(r"^(\s+)enabled:\s*(true|false)\s*(#.*)?$", bare, re.I)
            if m:
                block.append((i, m.group(1), m.group(2).lower()))
    if block is not None:
        if len(block) != 1:
            return "SKIP packet-limiter has %d enabled lines" % len(block), 1
        i, indent, now = block[0]
        if now == "false":
            return "ALREADY packet-limiter enabled false", 0
        if check:
            return "TODO packet-limiter enabled true -> false", 0
        end = "\r\n" if lines[i].endswith("\r\n") else "\n"
        lines[i] = "%senabled: false%s" % (indent, end)
        write(path, "".join(lines))
        return "DONE packet-limiter enabled true -> false", 0
    # the old layout
    found = {}
    for i, line in enumerate(lines):
        m = re.match(r"^([a-z-]+):\s*(-?\d+)\s*(#.*)?$", line.rstrip("\r\n"))
        if m and m.group(1) in VIA_WANT:
            if m.group(1) in found:
                return "SKIP %s appears twice" % m.group(1), 1
            found[m.group(1)] = (i, m.group(2))
    missing = [k for k in VIA_WANT if k not in found]
    if missing:
        return "SKIP neither packet-limiter: nor top-level %s in the file" % ", ".join(missing), 1
    now = ", ".join("%s %s" % (k, found[k][1]) for k in VIA_WANT)
    if all(found[k][1] == v for k, v in VIA_WANT.items()):
        return "ALREADY %s" % now, 0
    if check:
        return "TODO %s -> %s" % (now, ", ".join("%s %s" % kv for kv in VIA_WANT.items())), 0
    for k, v in VIA_WANT.items():
        i, _ = found[k]
        end = "\r\n" if lines[i].endswith("\r\n") else "\n"
        lines[i] = "%s: %s%s" % (k, v, end)
    write(path, "".join(lines))
    return "DONE %s -> %s" % (now, ", ".join("%s %s" % kv for kv in VIA_WANT.items())), 0


def scrub(line):
    line = re.sub(r"[a-z]+://\S+", "<url>", line)
    line = re.sub(r"\d{1,3}(\.\d{1,3}){3}", "<ip>", line)
    return line.strip()[:200]


def find(dirs):
    hits = []
    for root in dirs:
        root = os.path.realpath(root)
        if not os.path.isdir(root):
            continue
        tag = os.path.basename(root)
        places = []
        for name in os.listdir(root):
            full = os.path.join(root, name)
            if os.path.isfile(full) and name.lower().endswith(TEXT) and name != "server.properties":
                places.append(full)
        plugins = os.path.join(root, "plugins")
        if os.path.isdir(plugins):
            for name in sorted(os.listdir(plugins)):
                folder = os.path.join(plugins, name)
                if not os.path.isdir(folder) or OURS.match(name) or name.startswith("."):
                    continue
                for base, subdirs, files in os.walk(folder):
                    depth = base[len(folder):].count(os.sep)
                    if depth >= 2:
                        subdirs[:] = []
                    subdirs[:] = [d for d in subdirs if d.lower() not in ("userdata", "players", "data", "logs",
                                                                         "cache", "libs", "backups", "skins")]
                    for f in files:
                        if f.lower().endswith(TEXT):
                            places.append(os.path.join(base, f))
        for path in places:
            try:
                if os.path.getsize(path) > 2_000_000:
                    continue
                with open(path, encoding="utf-8", errors="replace") as fh:
                    for n, line in enumerate(fh, 1):
                        if NAME.search(line) and CLICK.search(line):
                            hits.append("%s:%s:%d: %s" % (tag, os.path.relpath(path, root), n, scrub(line)))
            except OSError:
                continue
    if not hits:
        print("find NONE (no third-party file names Lullvane with a click, command or link)")
        return 0
    for h in hits[:30]:
        print("find " + h)
    if len(hits) > 30:
        print("find ... %d more" % (len(hits) - 30))
    return 0


def main():
    check = "--check" in sys.argv
    args = [a for a in sys.argv[1:] if a != "--check"]
    if len(args) >= 2 and args[0] == "find":
        return find(args[1:])
    if len(args) != 2 or args[0] != "via":
        print(__doc__)
        return 2
    try:
        msg, code = via(args[1], check)
    except (OSError, ValueError) as ex:
        msg, code = "SKIP %s" % ex, 1
    print("via " + msg)
    return code


if __name__ == "__main__":
    sys.exit(main())
