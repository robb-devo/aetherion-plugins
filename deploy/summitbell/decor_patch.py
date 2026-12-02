#!/usr/bin/env python3
"""The summit bell's frame in the island's decor.json (2026-12-02), patched in place instead of a world swap.

  python3 decor_patch.py add <decor.json> <frame.json>      append the frame (once), in the generator's order
  python3 decor_patch.py remove <decor.json> <frame.json>   take it out again (rollback)
  python3 decor_patch.py check <decor.json> <frame.json>    exit 0 when the frame is in, 3 when not

Everything else in the file stays as it is (Robb's live edits included); the order and layout are the generator's
(tools/isle/decor.listing: sorted by x, z, y, cmd, yaw; json indent 1), the file keeps its owner and mode and is
replaced in one step. Prints the prop count and the new sha256; exit 1 when it could not be read or written.
"""
import hashlib
import json
import os
import sys

KEYS = ("item", "cmd", "x", "y", "z", "yaw", "scale", "lift")


def same(a, b):
    return all(a.get(k) == b.get(k) for k in KEYS)


def main(mode, path, frame_path):
    with open(frame_path, encoding="utf-8") as f:
        frame = json.load(f)
    with open(path, encoding="utf-8") as f:
        root = json.load(f)
    props = root["props"] if isinstance(root, dict) else root
    hits = [p for p in props if same(p, frame)]
    frames = [p for p in props if p.get("cmd") == frame["cmd"] and str(p.get("item", "")).endswith("turtle_scute")]
    if mode == "check":
        print("decor.json: %d props, the frame %s" % (len(props), "in" if hits else "not in"))
        return 0 if hits else 3
    if mode == "add":
        if hits:
            print("decor.json: the frame is in already (%d props)" % len(props))
            return 0
        if frames:
            print("!! decor.json has another bell frame (%s) - left alone" % frames[0])
            return 1
        props.append({k: frame[k] for k in KEYS})
    elif mode == "remove":
        if not hits:
            print("decor.json: no frame to take out (%d props)" % len(props))
            return 0
        props[:] = [p for p in props if not same(p, frame)]
    else:
        raise SystemExit(__doc__)
    props.sort(key=lambda p: (p["x"], p["z"], p["y"], p["cmd"], p["yaw"]))
    text = json.dumps(root, indent=1)
    tmp = path + ".bell-tmp"
    with open(tmp, "w", encoding="utf-8") as f:
        f.write(text)
    # the new file keeps the old one's owner and mode (the server runs as its own user)
    st = os.stat(path)
    os.chown(tmp, st.st_uid, st.st_gid)
    os.chmod(tmp, st.st_mode & 0o7777)
    os.replace(tmp, path)
    print("decor.json: %d props, sha256 %s" % (len(props), hashlib.sha256(text.encode("utf-8")).hexdigest()[:8]))
    return 0


if __name__ == "__main__":
    if len(sys.argv) != 4:
        raise SystemExit(__doc__)
    sys.exit(main(sys.argv[1], sys.argv[2], sys.argv[3]))
