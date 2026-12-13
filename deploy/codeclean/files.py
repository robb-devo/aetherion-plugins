#!/usr/bin/env python3
"""The one config switch of round codeclean (2026-12-13).

  python3 files.py hush <server dir> <new BossEngine jar> --check | --apply

plugins/BossEngine/hush.yml   enabled: false. The Hush is a showcase boss that never went live; while it is on, every
                              BossEngine server runs its 1-tick task and a scan for its entities (HushModule.enable).
                              Off, the module logs "[Hush] Disabled in hush.yml." and starts nothing; its config,
                              command and boss file stay. Only that one top-level line changes. A server without a
                              hush.yml (BossEngine would write the jar's default, enabled: true, at its next start)
                              gets the jar's own file with that line set to false.
Prints one line: "hush TODO|DONE|ALREADY|SKIP ..." or "!! ..." (then nothing is written).
"""
import os
import re
import sys
import zipfile

REL = os.path.join("plugins", "BossEngine", "hush.yml")
LINE = re.compile(r"^enabled:[ \t]*(true|false)[ \t]*(#.*)?$")


def plan(text):
    nl = "\r\n" if "\r\n" in text else "\n"
    lines = text.replace("\r\n", "\n").split("\n")
    hits = [i for i, l in enumerate(lines) if LINE.match(l)]
    if len(hits) != 1:
        return None, "%d top-level 'enabled:' lines" % len(hits)
    if LINE.match(lines[hits[0]]).group(1) == "false":
        return text, "ALREADY off"
    lines[hits[0]] = "enabled: false"
    new = nl.join(lines)
    try:
        import yaml
        if yaml.safe_load(new).get("enabled") is not False:
            return None, "the patched file would not read enabled: false"
    except ImportError:
        pass
    except Exception as e:
        return None, "the patched file would not parse: %s" % str(e).splitlines()[0]
    return new, "TODO"


def write_like(path, data, ref):
    st = os.stat(ref)
    tmp = path + ".codeclean-tmp"
    with open(tmp, "w", encoding="utf-8", newline="") as f:
        f.write(data)
    os.chmod(tmp, (st.st_mode & 0o666) if os.path.isdir(ref) else (st.st_mode & 0o7777))
    try:
        os.chown(tmp, st.st_uid, st.st_gid)
    except (PermissionError, AttributeError):
        pass
    os.replace(tmp, path)


def hush(server, jar, mode):
    path = os.path.join(server, REL)
    folder = os.path.dirname(path)
    if not os.path.isdir(folder):
        print("hush SKIP no plugins/BossEngine folder")
        return 0
    if os.path.isfile(path):
        text = open(path, encoding="utf-8").read()
        new, note = plan(text)
        if new is None:
            print("!! hush.yml: " + note)
            return 1
        if note.startswith("ALREADY"):
            print("hush ALREADY off")
            return 0
        if mode == "--check":
            print("hush TODO enabled: true -> false")
            return 0
        write_like(path, new, path)
        print("hush DONE enabled: false")
        return 0
    try:
        text = zipfile.ZipFile(jar).read("hush.yml").decode("utf-8")
    except (KeyError, OSError, zipfile.BadZipFile, UnicodeDecodeError):
        print("!! no hush.yml in the new BossEngine jar")
        return 1
    new, note = plan(text)
    if new is None:
        print("!! the jar's hush.yml: " + note)
        return 1
    if mode == "--check":
        print("hush TODO no hush.yml yet: the jar's own one with enabled: false")
        return 0
    write_like(path, new, folder)
    print("hush DONE written from the jar with enabled: false")
    return 0


def main(argv):
    if len(argv) == 4 and argv[0] == "hush" and argv[3] in ("--check", "--apply"):
        try:
            return hush(argv[1], argv[2], argv[3])
        except Exception as e:
            print("!! hush: %s %s" % (type(e).__name__, str(e).splitlines()[0][:120] if str(e) else ""))
            return 1
    print(__doc__)
    return 2


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
