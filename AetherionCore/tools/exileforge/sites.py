"""Write what the forge knows about the new island into the plugins' data.

  python sites.py <forge out dir>/sites.json <AetherionItems/src/main/resources/story-sites.json>

First round: the lamp posts the forge turned from blocks into props become fixtures of the Exile's story layer,
`[x, y, z, "lamps/post", yaw, size]` (every fixture with that key is the forge's; the lamp post beside Dunstan is a
prop of his memory, not a fixture).

Second round: where the forge rebuilt a place (the palace stair and doors, the crater gate, the quay's landing, the
lift) the story's old lamps and fixtures in it go, and the lamps the forge set there come in. What it wrote is kept
in round2.json beside this script, so running it again replaces its own and nothing else, and the forge can read
the story as it was before the round (kit.story).
"""
import json
import os
import sys

import kit


def main():
    extra = json.load(open(sys.argv[1], encoding="utf-8"))
    path = sys.argv[2]
    doc = json.load(open(path, encoding="utf-8"))
    exile = doc["exile"]
    r2 = extra.get("round2", {})
    boxes = r2.get("fix_drop", [])
    was = set()
    if os.path.isfile(kit.ROUND2):
        was = {kit._key(f) for f in json.load(open(kit.ROUND2, encoding="utf-8"))["fix"]}
    lamps = [l for l in exile["lamps"] if not kit.in_boxes(boxes, l[0], l[1], l[2])]
    rest = [f for f in exile["fixtures"] if f[3] != "lamps/post" and kit._key(f) not in was
            and not kit.in_boxes(boxes, f[0], f[1], f[2])]
    posts = sorted(extra.get("posts", []) + extra.get("court_posts", []), key=lambda p: (p[1], p[0], p[2]))
    fix = [list(f) for f in r2.get("fix", [])]
    gone = (len(exile["lamps"]) - len(lamps), len([f for f in exile["fixtures"] if f[3] != "lamps/post"]) - len(rest))
    exile["lamps"] = lamps
    exile["fixtures"] = rest + [[p[0], p[1], p[2], p[3], p[4], p[5]] for p in posts] + fix
    with open(path, "w", encoding="utf-8") as fh:
        fh.write(json.dumps(doc, ensure_ascii=False, separators=(",", ":")))
    with open(kit.ROUND2, "w", encoding="utf-8") as fh:
        json.dump(dict(fix=fix, fix_drop=boxes), fh, separators=(",", ":"))
        fh.write("\n")
    print("story-sites.json: %d lamps, %d fixtures (%d lamp posts of the forge, %d lamps of the second round; "
          "%d lamps and %d fixtures gone with what was rebuilt or replaced by this run)"
          % (len(lamps), len(exile["fixtures"]), len(posts), len(fix), gone[0], gone[1]))


if __name__ == "__main__":
    main()
