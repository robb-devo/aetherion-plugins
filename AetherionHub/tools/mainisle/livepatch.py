"""Block patch for the live main island, for a round that changes only a few hundred cells and no trees.

    python3 livepatch.py <live out> <new out> <patch dir> [--skip x1,z1,x2,z2 ...] [--cherry x1,y1,z1,x2,y2,z2 ...]

<live out> is a build of the island as it is live and <new out> one of the new generator, both from isle.py with
the same flags (``--bare`` is fine and fast: the cells a building round changes are never a tree's). Every cell whose
block state differs between the two dumps becomes one ``setblock`` line, the way back one more; cells in a --skip box
(block coordinates, another isle's graft) are left alone. Lines run inside a forceload of their chunks.

--cherry boxes: the bloom trees on live stand on acacia (flora.py takes cherry since 2026-12-19). Each box gets
``fill ... replace`` lines in pieces of at most 32768 cells, per axis, acacia log/wood (stripped too) to cherry; no
building on the island uses acacia logs or wood (the bare build holds none), so only trees are touched.

Writes <patch dir>/apply.rcon, rollback.rcon (setblocks back; the cherry fill the other way), patch.json (the
cells, counts) and decor_patch.json (the props and seats only one build has). Send the .rcon lines over rcon while the
server runs, one line at a time. Props are no blocks: the live decor.json is patched, never replaced (a bare build
has no tree-side props), and WorldDecor reads it when the server starts:

    python3 livepatch.py --decor <patch dir>/decor_patch.json <world>/decor.json [--back]

takes the old entries out and puts the new ones in (--back: the other way); the file as it was stays beside it as
decor.json.pre-livepatch.
"""
import json
import os
import sys

import numpy as np

DIM = "minecraft:overworld"
FILL_MAX = 32768
WOODS = ("acacia_log", "acacia_wood", "stripped_acacia_log", "stripped_acacia_wood")


def _load(out):
    with open(os.path.join(out, "dump", "meta.json"), encoding="utf-8") as fh:
        m = json.load(fh)
    a = np.memmap(os.path.join(out, "dump", "blocks.u16"), dtype="<u2", mode="r").reshape(m["sy"], m["sz"], m["sx"])
    return m, a


def _boxes(argv, name, n):
    out = []
    for i, v in enumerate(argv):
        if v == name:
            out.append(tuple(int(t) for t in argv[i + 1].split(",")))
            assert len(out[-1]) == n, "%s takes %d numbers" % (name, n)
    return out


def diff_cells(live, new, skip=()):
    ml, al = _load(live)
    mn, an = _load(new)
    for k in ("x0", "y0", "z0", "sx", "sy", "sz"):
        assert ml[k] == mn[k], "the two builds cover different boxes (%s)" % k
    pl = np.array(ml["palette"])
    pn = np.array(mn["palette"])
    cells = []
    for y in range(ml["sy"]):
        sl, sn = pl[al[y]], pn[an[y]]
        zs, xs = np.nonzero(sl != sn)
        for z, x in zip(zs.tolist(), xs.tolist()):
            wx, wz = x + ml["x0"], z + ml["z0"]
            if any(b[0] <= wx <= b[2] and b[1] <= wz <= b[3] for b in skip):
                continue
            cells.append((wx, y + ml["y0"], wz, str(sn[z, x]), str(sl[z, x])))
    # a door's lower half first: the upper half takes hinge and facing from it
    cells.sort(key=lambda c: (c[0] >> 4, c[2] >> 4, "half=upper" in c[3], c[1], c[0], c[2]))
    return cells


def _short(state):
    return state[len("minecraft:"):] if state.startswith("minecraft:") else state


def setblocks(cells, back=False):
    lines = []
    by_chunk = {}
    for c in cells:
        by_chunk.setdefault((c[0] >> 4, c[2] >> 4), []).append(c)
    for (cx, cz), group in sorted(by_chunk.items()):
        lines.append("execute in %s run forceload add %d %d" % (DIM, cx * 16, cz * 16))
        doors = [c for c in group if "_door[" in c[3] or "_door[" in c[4]]
        # a door over a door does not take: the other half follows its own and puts it back (live 2026-12-19,
        # 43 of 44 doors). Doors go to air first, both halves, then lower and upper
        for x, y, z, now, was in doors:
            lines.append("execute in %s run setblock %d %d %d air" % (DIM, x, y, z))
        for x, y, z, now, was in group:
            if (x, y, z, now, was) not in doors:
                lines.append("execute in %s run setblock %d %d %d %s" % (DIM, x, y, z, _short(was if back else now)))
        for x, y, z, now, was in doors:
            lines.append("execute in %s run setblock %d %d %d %s" % (DIM, x, y, z, _short(was if back else now)))
        lines.append("execute in %s run forceload remove %d %d" % (DIM, cx * 16, cz * 16))
    return lines


def cherry(boxes, back=False):
    lines = []
    for (x1, y1, z1, x2, y2, z2) in boxes:
        for bx in range(x1, x2 + 1, 32):
            for bz in range(z1, z2 + 1, 32):
                ex, ez = min(bx + 31, x2), min(bz + 31, z2)
                lines.append("execute in %s run forceload add %d %d %d %d" % (DIM, bx, bz, ex, ez))
                for by in range(y1, y2 + 1, 32):
                    ey = min(by + 31, y2)
                    assert (ex - bx + 1) * (ey - by + 1) * (ez - bz + 1) <= FILL_MAX
                    for wood in WOODS:
                        new = wood.replace("acacia", "cherry")
                        a, b = (new, wood) if back else (wood, new)
                        for axis in ("x", "y", "z"):
                            lines.append("execute in %s run fill %d %d %d %d %d %d %s[axis=%s] replace %s[axis=%s]"
                                         % (DIM, bx, by, bz, ex, ey, ez, b, axis, a, axis))
                lines.append("execute in %s run forceload remove %d %d %d %d" % (DIM, bx, bz, ex, ez))
    return lines


def main(argv):
    live, new, target = argv[1], argv[2], argv[3]
    skip = _boxes(argv, "--skip", 4)
    boxes = _boxes(argv, "--cherry", 6)
    cells = diff_cells(live, new, skip)
    os.makedirs(target, exist_ok=True)
    with open(os.path.join(target, "apply.rcon"), "w", encoding="utf-8", newline="\n") as fh:
        fh.write("\n".join(setblocks(cells) + cherry(boxes)) + "\n")
    with open(os.path.join(target, "rollback.rcon"), "w", encoding="utf-8", newline="\n") as fh:
        fh.write("\n".join(setblocks(cells, back=True) + cherry(boxes, back=True)) + "\n")
    chunks = sorted({(c[0] >> 4, c[2] >> 4) for c in cells})
    decor_same = None
    dl, dn = os.path.join(live, "decor.json"), os.path.join(new, "decor.json")
    if os.path.isfile(dl) and os.path.isfile(dn):
        with open(dl, encoding="utf-8") as a, open(dn, encoding="utf-8") as b:
            old, fresh = json.load(a), json.load(b)
        decor_same = old == fresh
        patch = {}
        for key in sorted(set(old) | set(fresh)):
            was = {json.dumps(e, sort_keys=True) for e in old.get(key, [])}
            now = {json.dumps(e, sort_keys=True) for e in fresh.get(key, [])}
            patch[key] = {"remove": [json.loads(e) for e in sorted(was - now)],
                          "add": [json.loads(e) for e in sorted(now - was)]}
        with open(os.path.join(target, "decor_patch.json"), "w", encoding="utf-8") as fh:
            json.dump(patch, fh, indent=1)
    with open(os.path.join(target, "patch.json"), "w", encoding="utf-8") as fh:
        json.dump({"cells": cells, "chunks": chunks, "skip": skip, "cherry": boxes, "decor_same": decor_same}, fh)
    print("%d cells in %d chunks, %d cherry boxes; decor.json %s"
          % (len(cells), len(chunks), len(boxes),
             {True: "unchanged", False: "changed: decor_patch.json (--decor), then restart", None: "not compared"}[decor_same]))


def apply_decor(patch_path, decor_path, back=False):
    import shutil
    with open(patch_path, encoding="utf-8") as fh:
        patch = json.load(fh)
    with open(decor_path, encoding="utf-8") as fh:
        doc = json.load(fh)
    counts = {}
    for key, change in patch.items():
        out_, in_ = (change["add"], change["remove"]) if back else (change["remove"], change["add"])
        gone = {json.dumps(e, sort_keys=True) for e in out_}
        have = doc.setdefault(key, [])
        kept = [e for e in have if json.dumps(e, sort_keys=True) not in gone]
        there = {json.dumps(e, sort_keys=True) for e in kept}
        kept += [e for e in in_ if json.dumps(e, sort_keys=True) not in there]
        counts[key] = (len(have) - len(kept) + len(in_), len(in_))
        doc[key] = kept
    if not os.path.exists(decor_path + ".pre-livepatch"):
        shutil.copy2(decor_path, decor_path + ".pre-livepatch")
    tmp = decor_path + ".tmp"
    with open(tmp, "w", encoding="utf-8") as fh:
        json.dump(doc, fh, indent=0)
    os.replace(tmp, decor_path)
    print("decor.json patched (%s): %s" % ("back" if back else "forward",
                                          ", ".join("%s %d" % (k, len(doc[k])) for k in sorted(doc))))


if __name__ == "__main__":
    if len(sys.argv) > 1 and sys.argv[1] == "--decor":
        apply_decor(sys.argv[2], sys.argv[3], "--back" in sys.argv)
    else:
        main(sys.argv)
