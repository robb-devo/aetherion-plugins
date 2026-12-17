#!/usr/bin/env python3
"""The Deep's config.yml for one server: the new jar's file with the live values carried over (round deep).

  python3 dungeons_cfg.py plan  <live config.yml> <new AetherionDungeons jar> <role>
  python3 dungeons_cfg.py write <live config.yml> <new AetherionDungeons jar> <role> <out file>

The live file is the old plugin's (another shape, OPUS.md section 3). Carried over into the jar's file:
  remote-transfer.*   every key the new file has too (the live target-server, return-server, shared-dir, ...)
  hub-portal.*        the Deepgate the round mainisle set (enabled, world, x, y, z, radius, cooldown-ms)
  home-arrival.*      the old return-portal.arrival: where a player stands on mmo-r after the Undercroft's stair
  role                from the server: hub on mmo-r, dungeon on mmo-d
Everything else is the jar's. No YAML library on the host: both files are read line by line (top-level keys, keys
two spaces in, keys four spaces in). plan prints what would be carried ("!!" = stop); write writes it and reads the
result back. Server paths are never printed, only whether one is set.
"""
import re
import sys
import zipfile

CARRY_SIMPLE = ("hub-portal",)
PORTAL_KEYS = ("enabled", "world", "x", "y", "z", "radius", "cooldown-ms")
ARRIVAL_KEYS = ("world", "x", "y", "z", "yaw", "pitch")
DEEPGATE = (56.5, 74.0, -145.5)
KEY = r"([A-Za-z0-9_-]+)"


def value_of(raw):
    """The value text of `key: value  # comment` without the comment (quotes kept)."""
    raw = raw.strip()
    if not raw or raw.startswith("#"):
        return ""
    if raw[0] in "\"'":
        q = raw[0]
        end = raw.find(q, 1)
        return raw[: end + 1] if end > 0 else raw
    return re.sub(r"\s+#.*$", "", raw).strip()


def parse(text):
    """dotted path -> (line index, value text) of every scalar key up to two levels deep."""
    out = {}
    top = sub = None
    for i, line in enumerate(text.split("\n")):
        line = line.rstrip("\r")
        if not line.strip() or line.lstrip().startswith("#"):
            continue
        m = re.match(r"^" + KEY + r":(.*)$", line)
        if m:
            top, sub = m.group(1), None
            v = value_of(m.group(2))
            if v:
                out[top] = (i, v)
            continue
        m = re.match(r"^  " + KEY + r":(.*)$", line)
        if m and top:
            sub = m.group(1)
            v = value_of(m.group(2))
            if v:
                out[top + "." + sub] = (i, v)
            continue
        m = re.match(r"^    " + KEY + r":(.*)$", line)
        if m and top and sub:
            v = value_of(m.group(2))
            if v:
                out[top + "." + sub + "." + m.group(1)] = (i, v)
    return out


def tops(text):
    return [m.group(1) for m in re.finditer(r"^" + KEY + r":", text, re.M)]


def number(v):
    try:
        return float(v.strip("\"'"))
    except ValueError:
        return None


def carry(live, new, role):
    """new path -> value for every key that is carried over, plus notes and stops."""
    want, notes, stops = {}, [], []
    if role not in ("hub", "dungeon"):
        stops.append("no role for this server")
    elif "role" not in new:
        stops.append("the jar's config.yml has no role key")
    else:
        want["role"] = role
        old = live.get("role", (0, ""))[1]
        if old and old.strip("\"'") != role:
            notes.append("the live file said role %s" % old)
    for path in new:
        if path.startswith("remote-transfer.") and path.count(".") == 1 and path in live:
            want[path] = live[path][1]
    if "remote-transfer.enabled" not in live:
        notes.append("the live file has no remote-transfer.enabled: the jar's (%s) stays" % new.get("remote-transfer.enabled", (0, "?"))[1])
    elif live["remote-transfer.enabled"][1] != "true":
        notes.append("remote-transfer.enabled is %s in the live file" % live["remote-transfer.enabled"][1])
    for k in PORTAL_KEYS:
        if "hub-portal." + k in live and "hub-portal." + k in new:
            want["hub-portal." + k] = live["hub-portal." + k][1]
    for k in ARRIVAL_KEYS:
        if "return-portal.arrival." + k in live and "home-arrival." + k in new:
            want["home-arrival." + k] = live["return-portal.arrival." + k][1]
    if role == "hub":
        xyz = tuple(number(want.get("hub-portal." + k, new.get("hub-portal." + k, (0, "nan"))[1]) or "nan") for k in "xyz")
        if xyz != DEEPGATE:
            notes.append("hub-portal is not at the Deepgate %s but %s" % (DEEPGATE, xyz))
        if not all("home-arrival." + k in want for k in ("x", "y", "z")):
            notes.append("the live file has no return-portal.arrival: the jar's home-arrival stays")
    return want, notes, stops


def render(new_text, new, want):
    lines = new_text.split("\n")
    for path, v in want.items():
        i = new[path][0]
        m = re.match(r"^(\s*" + KEY + r":)", lines[i])
        lines[i] = m.group(1) + " " + v
    return "\n".join(lines)


def show(want):
    parts = []
    for path in sorted(want):
        v = want[path]
        if path.endswith("shared-dir"):
            v = "set" if v.strip("\"'") else "blank"
        parts.append("%s=%s" % (path, v))
    return parts


def main(argv):
    if len(argv) < 4 or argv[0] not in ("plan", "write") or (argv[0] == "write" and len(argv) != 5):
        print(__doc__)
        return 2
    mode, live_path, jar, role = argv[:4]
    try:
        live_text = open(live_path, encoding="utf-8-sig").read()
    except OSError:
        print("!! dungeons config: no live config.yml")
        return 1
    try:
        new_text = zipfile.ZipFile(jar).read("config.yml").decode("utf-8")
    except (OSError, KeyError, zipfile.BadZipFile):
        print("!! dungeons config: the new jar has no config.yml")
        return 1
    live, new = parse(live_text), parse(new_text)
    want, notes, stops = carry(live, new, role)
    out = render(new_text, new, want)
    back = parse(out)
    for path, v in want.items():
        if back.get(path, (0, None))[1] != v:
            stops.append("%s did not come out as written" % path)
    if len(out.split("\n")) != len(new_text.split("\n")):
        stops.append("the written file has another number of lines than the jar's")
    gone = [t for t in tops(live_text) if t not in tops(new_text)]
    print("dungeons config (%s): %d values carried: %s" % (role, len(want), ", ".join(show(want))))
    if gone:
        print("  old blocks left out: %s" % ", ".join(gone))
    for n in notes:
        print("  NOTE %s" % n)
    for s in stops:
        print("!! dungeons config: %s" % s)
    if stops:
        return 1
    if mode == "write":
        with open(argv[4], "w", encoding="utf-8", newline="\n") as f:
            f.write(out)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
