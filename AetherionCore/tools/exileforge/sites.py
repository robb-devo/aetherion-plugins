"""Write what the forge knows about the new island into the plugins' data.

  python sites.py <forge out dir>/sites.json <AetherionItems/src/main/resources/story-sites.json>

The lamp posts the forge turned from blocks into props become fixtures of the Exile's story layer:
`[x, y, z, "lamps/post", yaw, size]`. Running it again replaces them (every fixture with that key is the forge's;
the lamp post beside Dunstan is a prop of his memory, not a fixture).
"""
import json
import sys


def main():
    extra = json.load(open(sys.argv[1], encoding="utf-8"))
    path = sys.argv[2]
    doc = json.load(open(path, encoding="utf-8"))
    exile = doc["exile"]
    rest = [f for f in exile["fixtures"] if f[3] != "lamps/post"]
    posts = sorted(extra.get("posts", []) + extra.get("court_posts", []), key=lambda p: (p[1], p[0], p[2]))
    exile["fixtures"] = rest + [[p[0], p[1], p[2], p[3], p[4], p[5]] for p in posts]
    with open(path, "w", encoding="utf-8") as fh:
        fh.write(json.dumps(doc, ensure_ascii=False, separators=(",", ":")))
    print("story-sites.json: %d fixtures (%d lamp posts of the forge)" % (len(exile["fixtures"]), len(posts)))


if __name__ == "__main__":
    main()
