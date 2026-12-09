#!/usr/bin/env python3
"""The two live boss files whose loot moved with the combat strand (2026-12-09, PR 353).

  python3 files.py lurker_loot     <plugins/BossEngine/bosses/hollow_lurker.yml> [--check]
  python3 files.py pathwarden_loot <plugins/BossEngine/bosses/pathwarden.yml>    [--check]

BossEngine writes a boss file only when it is missing, so the new jar alone changes nothing on a server that has
the file. These patches change exactly the lines the round is about and leave every other line (hand edits and
comments too) as it is:

  lurker_loot      loot.killer-bonus: the 32 diamond blocks become 4 to 8 diamonds;
                   loot.rank-loot: the Warped Blade's chances 0.40 / 0.16 / 0.06 become 0.10 / 0.04 / 0.02
  pathwarden_loot  loot.killer-bonus: the 4 to 8 diamonds become 32 diamond blocks

The last line printed says what happened: "... TODO ..." (with --check: a change is due), "... patched ...",
"... as wanted already", or "!! ... not as surveyed - left alone" (the file is neither the old nor the new state:
nothing is written). The file keeps its owner, mode and line ends.
"""
import os
import re
import sys

OLD, NEW, ODD = "old", "new", "odd"


def indent(line):
    return len(line) - len(line.lstrip(" "))


def body(line):
    """A line without its line end, its comment and the blanks around it."""
    text = line.rstrip("\r\n")
    cut = re.search(r"(^|\s)#", text)
    if cut:
        text = text[:cut.start()]
    return text.strip()


def block(lines, key, depth, start=0, end=None):
    """(first, last+1) of the lines under ``key:`` at that indent, or None."""
    end = len(lines) if end is None else end
    for i in range(start, end):
        if body(lines[i]) == key + ":" and indent(lines[i]) == depth:
            j = i + 1
            while j < end and (not body(lines[j]) or indent(lines[j]) > depth):
                j += 1
            return i + 1, j
    return None


def entries(lines, first, last):
    """The list entries (``- ...``) between two lines: [(first, last+1), ...] of each."""
    starts = [i for i in range(first, last) if body(lines[i]).startswith("- ")]
    return [(s, e) for s, e in zip(starts, starts[1:] + [last])]


def fields(lines, first, last):
    """{key: (line index, value)} of one list entry."""
    out = {}
    for i in range(first, last):
        text = body(lines[i])
        if text.startswith("- "):
            text = text[2:].strip()
        if ":" in text:
            k, v = text.split(":", 1)
            out[k.strip()] = (i, v.strip().strip("'\""))
    return out


def put(lines, i, key, value):
    """Line ``i`` with another key and value, its indent, list dash and line end kept."""
    line = lines[i]
    end = line[len(line.rstrip("\r\n")):]
    lead = line[:indent(line)]
    if line.lstrip(" ").startswith("- "):
        lead += "- "
    lines[i] = "%s%s: %s%s" % (lead, key, value, end)


def number(text):
    try:
        return float(text)
    except ValueError:
        return None


def loot_block(lines, key):
    loot = block(lines, "loot", 0)
    return block(lines, key, 2, *loot) if loot else None


def diamonds(lines, to_blocks):
    """The killer bonus between 4-8 diamonds and 32 diamond blocks. Returns (state, edit) with edit() changing lines."""
    span = loot_block(lines, "killer-bonus")
    if not span:
        return ODD, None
    small = big = None
    for first, last in entries(lines, *span):
        f = fields(lines, first, last)
        if f.get("source", (0, ""))[1] != "VANILLA":
            continue
        material = f.get("material", (0, ""))[1]
        if material == "DIAMOND_BLOCK":
            big = f if "amount" in f and number(f["amount"][1]) == 32 and "min-amount" not in f else ODD
        elif material == "DIAMOND":
            ok = ("min-amount" in f and "max-amount" in f and "amount" not in f
                  and number(f["min-amount"][1]) == 4 and number(f["max-amount"][1]) == 8
                  and f["max-amount"][0] == f["min-amount"][0] + 1)
            small = f if ok else ODD
    if small == ODD or big == ODD or (small is None) == (big is None):
        return ODD, None
    have_blocks = big is not None
    if have_blocks == to_blocks:
        return NEW, None

    def edit():
        if to_blocks:
            put(lines, small["material"][0], "material", "DIAMOND_BLOCK")
            put(lines, small["min-amount"][0], "amount", "32")
            del lines[small["max-amount"][0]]
        else:
            put(lines, big["material"][0], "material", "DIAMOND")
            put(lines, big["amount"][0], "min-amount", "4")
            line = lines[big["amount"][0]]
            lines.insert(big["amount"][0] + 1, line.replace("min-amount: 4", "max-amount: 8"))
    return OLD, edit


BLADE_OLD = (0.40, 0.16, 0.06)
BLADE_NEW = (0.10, 0.04, 0.02)


def blade(lines):
    """The Warped Blade's three chances in rank-loot."""
    span = loot_block(lines, "rank-loot")
    if not span:
        return ODD, None
    found = []
    for first, last in entries(lines, *span):
        f = fields(lines, first, last)
        if f.get("item-id", (0, ""))[1] == "warped_blade":
            if "chance" not in f:
                return ODD, None
            found.append((f["chance"][0], number(f["chance"][1])))
    values = tuple(v for _, v in found)
    if values == BLADE_NEW:
        return NEW, None
    if values != BLADE_OLD:
        return ODD, None

    def edit():
        for (i, _), v in zip(found, BLADE_NEW):
            put(lines, i, "chance", "%.2f" % v)
    return OLD, edit


PATCHES = {
    "lurker_loot": (
        "32 diamond blocks -> 4 to 8 diamonds, Warped Blade 40/16/6 % -> 10/4/2 %",
        lambda lines: [("the killer bonus", ) + diamonds(lines, False), ("the Warped Blade's chances", ) + blade(lines)]),
    "pathwarden_loot": (
        "4 to 8 diamonds -> 32 diamond blocks",
        lambda lines: [("the killer bonus", ) + diamonds(lines, True)]),
}


def states(what, lines):
    return PATCHES[what][1](lines)


def main(what, path, check):
    name = os.path.basename(path)
    try:
        with open(path, encoding="utf-8", newline="") as f:
            lines = f.readlines()
    except (OSError, UnicodeDecodeError) as e:
        print("!! %s: %s cannot be read (%s) - left alone" % (what, name, e.__class__.__name__))
        return 0
    found = states(what, lines)
    odd = [label for label, state, _ in found if state == ODD]
    if odd:
        print("!! %s: %s not as surveyed (%s) - left alone" % (what, name, ", ".join(odd)))
        return 0
    due = [(label, edit) for label, state, edit in found if state == OLD]
    if not due:
        print("%s: %s as wanted already" % (what, name))
        return 0
    if check:
        print("%s: %s TODO (%s)" % (what, name, PATCHES[what][0]))
        return 0
    # one part at a time: an edit moves line numbers, so the next part is found again in the new text
    for _ in range(len(due)):
        todo = [edit for _, state, edit in states(what, lines) if state == OLD]
        if not todo:
            break
        todo[0]()
    after = states(what, lines)
    if any(state != NEW for _, state, _ in after):
        print("!! %s: %s would not come out right - left alone" % (what, name))
        return 0
    tmp = path + ".combatroad-tmp"
    st = os.stat(path)
    with open(tmp, "w", encoding="utf-8", newline="") as f:
        f.writelines(lines)
    os.chmod(tmp, st.st_mode & 0o7777)
    try:
        os.chown(tmp, st.st_uid, st.st_gid)
    except OSError:
        pass
    os.replace(tmp, path)
    print("%s: %s patched (%s)" % (what, name, PATCHES[what][0]))
    return 0


if __name__ == "__main__":
    args = [a for a in sys.argv[1:] if a != "--check"]
    if len(args) != 2 or args[0] not in PATCHES:
        raise SystemExit(__doc__)
    sys.exit(main(args[0], args[1], "--check" in sys.argv[1:]))
