"""Puts round islewalk's turning props into the live Morningbell world without a new island (see turning.py):

    python3 apply_turning.py <turning_patch.json> --commands <apply.rcon> --rollback-commands <rollback.rcon>
        [--dimension minecraft:overworld]
    python3 apply_turning.py <turning_patch.json> --decor <world folder>/decor.json
    python3 apply_turning.py <turning_patch.json> --decor-rollback <world folder>/decor.json

--commands writes the console lines that take the block sails and the block wheel off (each cell to the state the
patch gives it: air, or the race's water), between a forceload of their chunks and its removal; --rollback-commands
the lines that put every cell back as it was. Send them over rcon while the server runs, one line at a time.
--decor adds the sails and the wheel to decor.json (once: a prop already there is not added again; the file as it
was is kept beside it as decor.json.pre-islewalk), --decor-rollback puts that copy back. WorldDecor reads decor.json
when it starts: restart the server after either. Standard library only.
"""
import json
import os
import shutil
import sys

BACKUP = ".pre-islewalk"


def _arg(argv, name):
    return argv[argv.index(name) + 1] if name in argv else None


def _chunks(cells):
    xs = [c[0] for c in cells]
    zs = [c[2] for c in cells]
    return min(xs), min(zs), max(xs), max(zs)


def commands(cells, dim, back=False):
    out = []
    x1, z1, x2, z2 = _chunks(cells)
    out.append("execute in %s run forceload add %d %d %d %d" % (dim, x1, z1, x2, z2))
    for c in cells:
        x, y, z, now, was = c
        out.append("execute in %s run setblock %d %d %d %s" % (dim, x, y, z, was if back else now))
    out.append("execute in %s run forceload remove %d %d %d %d" % (dim, x1, z1, x2, z2))
    return out


def merge_decor(path, props):
    with open(path, encoding="utf-8") as f:
        doc = json.load(f)
    have = doc.setdefault("props", [])
    added = 0
    for p in props:
        p = {k: v for k, v in p.items() if k != "kind"}
        if any(q.get("cmd") == p["cmd"] and abs(q.get("x", 0) - p["x"]) < 0.01 and abs(q.get("z", 0) - p["z"]) < 0.01
               for q in have):
            continue
        have.append(p)
        added += 1
    if added:
        if not os.path.exists(path + BACKUP):
            shutil.copy2(path, path + BACKUP)
        tmp = path + ".tmp"
        with open(tmp, "w", encoding="utf-8") as f:
            json.dump(doc, f, indent=1)
        os.replace(tmp, path)
    return added


def main(argv):
    if not argv or argv[0].startswith("--"):
        print(__doc__)
        sys.exit(2)
    with open(argv[0], encoding="utf-8") as f:
        patch = json.load(f)
    dim = _arg(argv, "--dimension") or "minecraft:overworld"
    done = False
    if _arg(argv, "--commands"):
        with open(_arg(argv, "--commands"), "w", encoding="utf-8") as f:
            f.write("\n".join(commands(patch["clear"], dim)) + "\n")
        print("%d cells -> %s" % (len(patch["clear"]), _arg(argv, "--commands")))
        done = True
    if _arg(argv, "--rollback-commands"):
        with open(_arg(argv, "--rollback-commands"), "w", encoding="utf-8") as f:
            f.write("\n".join(commands(patch["clear"], dim, back=True)) + "\n")
        print("rollback -> %s" % _arg(argv, "--rollback-commands"))
        done = True
    if _arg(argv, "--decor"):
        print("decor.json: %d props added" % merge_decor(_arg(argv, "--decor"), patch["props"]))
        done = True
    if _arg(argv, "--decor-rollback"):
        path = _arg(argv, "--decor-rollback")
        if os.path.exists(path + BACKUP):
            shutil.copy2(path + BACKUP, path)
            print("decor.json put back from %s" % (path + BACKUP))
        else:
            print("no %s: decor.json was never changed by this patch" % (path + BACKUP))
        done = True
    if not done:
        print(__doc__)
        sys.exit(2)


if __name__ == "__main__":
    main(sys.argv[1:])
