#!/usr/bin/env python3
"""The proxy's face in the server list in the brand Robb chose 2026-12-13 (pixel title A, brass on ink).

  python3 proxy_brand.py <proxy dir> <new server-icon.png> --check | --apply

server-icon.png  replaced by the 64 x 64 icon (the L of the pixel title on an ink plate; gen_brand.icon()).
velocity.toml    only the FIRST line of the motd: "✦ LULLVANE ✦" in brass instead of lavender. The second line
                 (the tagline) stays as it is. A motd this does not understand (no single-line motd = "...", no
                 LULLVANE in its first line, legacy & or § codes) is left alone and said so.
--apply copies both files to <name>.brandtab-<time> beside them first. Velocity reads both at its start: a proxy
restart afterwards (or `velocity reload` on its console). Prints one line per file: TODO / ALREADY / SKIP / DONE.
"""
import os
import re
import shutil
import struct
import sys
import time

LINE1 = "<#F4D27A>✦ <#D9A441><bold>LULLVANE</bold> <#F4D27A>✦"
MOTD = re.compile(r'^(\s*motd\s*=\s*)"((?:[^"\\]|\\.)*)"(\s*(?:#.*)?)$')
BREAKS = ("\\n", "<newline>", "<br>")


def png_size(data):
    if data[:8] != b"\x89PNG\r\n\x1a\n" or data[12:16] != b"IHDR":
        return None
    return struct.unpack(">II", data[16:24])


def plan_motd(text):
    """(new text or None, note)"""
    lines = text.split("\n")
    hits = [i for i, l in enumerate(lines) if MOTD.match(l.rstrip("\r"))]
    if len(hits) != 1:
        return None, "SKIP no single-line motd = \"...\" (%d found)" % len(hits)
    i = hits[0]
    raw = lines[i]
    cr = "\r" if raw.endswith("\r") else ""
    m = MOTD.match(raw.rstrip("\r"))
    value = m.group(2)
    if "&" in value or "§" in value or "\\u00a7" in value.lower():
        return None, "SKIP legacy colour codes in the motd"
    cut = [(value.find(b), b) for b in BREAKS if value.find(b) >= 0]
    pos, brk = min(cut) if cut else (len(value), "")
    first, rest = value[:pos], value[pos:]
    if "LULLVANE" not in first.upper():
        return None, "SKIP the motd's first line has no LULLVANE"
    if first == LINE1:
        return None, "ALREADY motd first line"
    lines[i] = m.group(1) + '"' + LINE1 + rest + '"' + m.group(3) + cr
    return "\n".join(lines), "TODO motd first line (was %d chars, the second line stays)" % len(first)


def main(argv):
    if len(argv) != 3 or argv[2] not in ("--check", "--apply"):
        print(__doc__)
        return 2
    px, icon_path, mode = argv
    icon = open(icon_path, "rb").read()
    if png_size(icon) != (64, 64):
        print("!! the new icon is not a 64 x 64 PNG")
        return 1
    stamp = time.strftime("%Y%m%d-%H%M%S")
    plugins = sorted(f for f in os.listdir(os.path.join(px, "plugins")) if f.endswith(".jar")) \
        if os.path.isdir(os.path.join(px, "plugins")) else []
    print("proxy plugins: %s" % ", ".join(plugins))
    # the icon
    target = os.path.join(px, "server-icon.png")
    old = open(target, "rb").read() if os.path.isfile(target) else None
    if old == icon:
        print("icon ALREADY")
    else:
        print("icon %s (live %s)" % ("TODO" if mode == "--check" else "DONE",
                                     "none" if old is None else "%dx%d" % (png_size(old) or (0, 0))))
        if mode == "--apply":
            if old is not None:
                shutil.copy2(target, target + ".brandtab-" + stamp)
            tmp = target + ".brandtab-tmp"
            open(tmp, "wb").write(icon)
            if old is not None:
                shutil.copymode(target, tmp)
            os.replace(tmp, target)
    # the motd
    toml = os.path.join(px, "velocity.toml")
    if not os.path.isfile(toml):
        print("motd SKIP no velocity.toml")
        return 0
    text = open(toml, encoding="utf-8").read()
    new, note = plan_motd(text)
    if new is None or mode == "--check":
        print("motd " + note)
        return 0
    shutil.copy2(toml, toml + ".brandtab-" + stamp)
    tmp = toml + ".brandtab-tmp"
    with open(tmp, "w", encoding="utf-8", newline="") as f:
        f.write(new)
    shutil.copymode(toml, tmp)
    os.replace(tmp, toml)
    print("motd DONE first line in brass (copy: velocity.toml.brandtab-%s)" % stamp)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
