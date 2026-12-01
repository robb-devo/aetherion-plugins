#!/usr/bin/env python3
"""drift.py <live jar> <base jar> [<new jar>]

Is the live jar the build of main before the merge (the base jar the PC built)? Every entry is compared by its bytes;
zip timestamps, the manifest and META-INF/maven differ from build to build and don't count. Prints one line
"drift: none (<n> entries)" or "drift: <k> entries" with a "!! drift <entry>" line each. With <new jar>, one more line
says how much this round changes against the base. Exit 0 = no drift, 1 = drift, 2 = a jar could not be read.
"""
import hashlib
import sys
import zipfile


def entries(path):
    out = {}
    with zipfile.ZipFile(path) as z:
        for info in z.infolist():
            name = info.filename
            if name.endswith("/") or name == "META-INF/MANIFEST.MF" or name.startswith("META-INF/maven/"):
                continue
            out[name] = hashlib.sha256(z.read(info)).hexdigest()
    return out


def diff(a, b):
    added = sorted(set(b) - set(a))
    removed = sorted(set(a) - set(b))
    changed = sorted(n for n in set(a) & set(b) if a[n] != b[n])
    return added, removed, changed


def main(argv):
    if len(argv) < 3:
        print("usage: drift.py <live jar> <base jar> [<new jar>]")
        return 2
    try:
        live = entries(argv[1])
        base = entries(argv[2])
        new = entries(argv[3]) if len(argv) > 3 else None
    except (OSError, zipfile.BadZipFile, KeyError) as error:
        print("!! a jar could not be read: %s" % error)
        return 2
    added, removed, changed = diff(base, live)
    k = len(added) + len(removed) + len(changed)
    if k == 0:
        print("drift: none (%d entries)" % len(live))
    else:
        print("drift: %d entries (live against the build of main before the merge)" % k)
        for name in changed[:40]:
            print("!! drift changed %s" % name)
        for name in added[:20]:
            print("!! drift only live %s" % name)
        for name in removed[:20]:
            print("!! drift only main %s" % name)
        classes = [n for n in base if n.endswith(".class")]
        if classes and sum(1 for n in changed if n.endswith(".class")) > len(classes) // 2:
            print("!! most classes differ: another compiler than the live build, or another plugin")
    if new is not None:
        a, r, c = diff(base, new)
        print("round: %d entries changed, %d new, %d gone (of %d in the new jar)" % (len(c), len(a), len(r), len(new)))
    return 0 if k == 0 else 1


if __name__ == "__main__":
    sys.exit(main(sys.argv))
