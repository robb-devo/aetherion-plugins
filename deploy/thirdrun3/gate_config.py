#!/usr/bin/env python3
"""The hub's moon gate at five wide (2026-12-05): the lines of the live AetherionPit config.yml that name a place
on the moved half of the hub's middle. Only these lines are changed, nothing else of the file is touched.

  gate_config.py check <config.yml>    last line: CONFIG OLD | NEW | MIXED
  gate_config.py apply <config.yml>    every OLD line becomes its NEW line (a line that is NEW already stays)
"""
import os
import sys

# (what it is, the line as it stands, the line as it should stand); compared without the indent
LINES = [
    ("the gate's box, one wider to the north",
     'max: [-20, 73, 2]',
     'max: [-20, 73, 3]'),
    ("the floating lantern north of the bridge, now as far out as its twin in the south",
     '- {"type": "model", "code": 8106, "x": -13.5, "y": 71.2, "z": 3.5, "scale": 1.25, "bob": 0.3, "spin": -45, "tilt": 0}',
     '- {"type": "model", "code": 8106, "x": -13.5, "y": 71.2, "z": 5.5, "scale": 1.25, "bob": 0.3, "spin": -45, "tilt": 0}'),
    ("the bridge's north lamp",
     '- {"type": "lamp", "x": -13.5, "y": 68.0, "z": 2.5, "yaw": 180.0}',
     '- {"type": "lamp", "x": -13.5, "y": 68.0, "z": 3.5, "yaw": 180.0}'),
    ("the duckling behind the gate",
     '- {"x": -23.5, "y": 68.0, "z": 5.5, "yaw": 200.0}',
     '- {"x": -23.5, "y": 68.0, "z": 6.5, "yaw": 200.0}'),
    ("the way to the gate: up the stairs in their middle", '- [-7.0, 67.0, 0.0]', '- [-7.0, 67.0, 0.5]'),
    ("the way to the gate: the bridge", '- [-12.0, 68.0, 0.0]', '- [-12.0, 68.0, 0.5]'),
    ("the way to the gate: the bridge's end", '- [-17.0, 68.0, 0.0]', '- [-17.0, 68.0, 0.5]'),
    ("the way to the gate: the gate", '- [-20.0, 68.0, 0.0]', '- [-20.0, 68.0, 0.5]'),
]


def main():
    if len(sys.argv) != 3 or sys.argv[1] not in ("check", "apply"):
        print(__doc__)
        return 2
    mode, path = sys.argv[1:]
    with open(path, "r", encoding="utf-8", newline="") as f:
        text = f.read()
    lines = text.split("\n")
    stripped = [l.strip() for l in lines]
    old = new = 0
    todo = []
    for what, was, now in LINES:
        n_was = stripped.count(was)
        n_now = stripped.count(now)
        if n_was == 1 and n_now == 0:
            old += 1
            todo.append((stripped.index(was), was, now))
        elif n_was == 0 and n_now == 1:
            new += 1
        else:
            print("  config: %s: found %d times as it was, %d times as it should be" % (what, n_was, n_now))
    total = len(LINES)
    state = "OLD" if old == total else "NEW" if new == total else "MIXED"
    if mode == "check" or old + new != total:
        print("config: %d of %d lines as before, %d already moved" % (old, total, new))
        print("CONFIG " + state)
        return 0 if mode == "check" else 1
    for i, was, now in todo:
        lines[i] = lines[i].replace(was, now)
    if todo:
        st = os.stat(path)
        tmp = path + ".gate-tmp"
        with open(tmp, "w", encoding="utf-8", newline="") as f:
            f.write("\n".join(lines))
        os.chmod(tmp, st.st_mode & 0o7777)
        try:
            os.chown(tmp, st.st_uid, st.st_gid)
        except OSError:
            pass
        os.replace(tmp, path)
    print("config: %d lines moved, %d were moved already" % (len(todo), new))
    print("CONFIG NEW")
    return 0


if __name__ == "__main__":
    sys.exit(main())
