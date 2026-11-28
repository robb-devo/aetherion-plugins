"""Round 5: patch the hub's configs from hub5.json (only the named keys change, everything else stays).

  python3 patch_hub5.py <hub server dir> <hub5.json>

AetherionPit/config.yml: Sky Brawl's keys go (brawl, pit-entrance, pit-board, the brawl and home gates, the shop
prop); new are scrolls, plaques, benches, stall, butterflies, fireflies, runes, guide-path, events and beta-notice; decor,
floaters, parkour and ducklings are rewritten. DeluxeHub: no test announcements, no join firework, no level-up
sound (the hub greets with its own effects). spigot.yml: display entities are tracked as far as the view distance
allows, so the sky ship and the dragon are seen from the whole island. WorldGuard: no PvP anywhere in the `hub`
region (Sky Brawl is gone, and half of the Sky Path and the bell islet lie outside the old `hub_safe` box). On a
running server do that with `rg flag -w world hub pvp deny` instead: WorldGuard rewrites the file.
"""
import json
import re
import sys

import yaml  # only to read the live config's lists

from patch_hub import replace_block
from patch_hub3 import flow


def drop_block(text, key):
    lines = text.split("\n")
    out, i = [], 0
    while i < len(lines):
        if lines[i].startswith(key + ":"):
            i += 1
            while i < len(lines) and (lines[i].startswith(" ") or lines[i].startswith("-")):
                i += 1
            continue
        out.append(lines[i])
        i += 1
    return "\n".join(out)


def point(key, d, indent=""):
    return "%s%s: {world: world, x: %s, y: %s, z: %s, yaw: %s}\n" % (indent, key, float(d["x"]), float(d["y"]), float(d["z"]),
                                                                    float(d.get("yaw", 0.0)))


def patch_pit(path, info):
    t = open(path, encoding="utf-8").read()
    live = yaml.safe_load(t)
    for key in ("brawl", "pit-entrance", "pit-board"):
        t = drop_block(t, key)

    gate = live["portals"]["aetherion"]
    t = replace_block(t, "portals", "portals:\n  enabled: true\n  aetherion:\n    world: world\n    min: %s\n    max: %s\n"
                      % (json.dumps(gate["min"]), json.dumps(gate["max"])))
    props = "props:\n"
    for key in ("discord", "modpack"):
        p = live["props"][key]
        props += "  %s:\n    world: world\n    min: %s\n    max: %s\n    blocks: []\n" % (key, json.dumps(p["min"]), json.dumps(p["max"]))
    t = replace_block(t, "props", props)
    duck = live["duck"]
    t = replace_block(t, "duck", "duck:\n  enabled: true\n  world: world\n  min: %s\n  max: %s\n"
                      % (json.dumps(duck["min"]), json.dumps(duck["max"])))

    # decor: the lamps stay (the one at the stall steps aside), the signpost gets its new boards, the new props join
    decor = []
    for d in live.get("decor", []):
        if d.get("type") == "signpost":
            d = dict(d)
            d["boards"] = [
                {"text": "AETHERION", "x": -20, "z": 0, "y": 2.5},
                {"text": "SKY PATH", "x": 46, "z": 0, "y": 2.1},
                {"text": "DISCORD", "x": 19, "z": -13, "y": 1.7},
                {"text": "MODPACK", "x": 8, "z": -18, "y": 1.3},
                {"text": "OUTFITTER", "x": 28, "z": 18, "y": 0.9}]
        if d.get("type") == "lamp" and abs(d["x"] - 25.5) < 0.1 and abs(d["z"] - 17.5) < 0.1:
            d = dict(d)
            d["x"], d["z"], d["yaw"] = 23.5, 15.5, -45.0
        if d.get("type") == "model":
            continue
        decor.append(d)
    decor += info["toros"]
    decor.append(info["telescope"])
    t = replace_block(t, "decor", flow("decor", decor))

    floaters = [f for f in live.get("floaters", []) if not (f.get("code") == 8106 and abs(f.get("x", 0) + 26.5) < 0.1)]
    floaters.append(info["floater_circle"])
    t = replace_block(t, "floaters", flow("floaters", floaters))

    t = replace_block(t, "parkour", flow("parkour", info["parkour"]))
    t = replace_block(t, "ducklings", flow("ducklings", [
        {"x": 69.5, "y": 70.0, "z": -27.5, "yaw": 200.0},      # on the Sky Path's first rest
        {"x": -56.5, "y": 65.0, "z": 3.5, "yaw": 90.0},        # at the balcony rail
        {"x": 39.5, "y": 64.9, "z": 13.5, "yaw": 90.0},
        {"x": -23.5, "y": 68.0, "z": 5.5, "yaw": 200.0},
        {"x": -32.5, "y": 65.0, "z": -43.5, "yaw": 30.0},      # behind the rune stones
        {"x": 21.5, "y": 65.0, "z": -15.5, "yaw": 20.0},
        {"x": 14.5, "y": 66.0, "z": 24.5, "yaw": 180.0},
    ]))

    scrolls = "scrolls:\n" + "".join(point(k, v, "  ") for k, v in info["scrolls"].items())
    t = replace_block(t, "scrolls", scrolls)
    plaques = "plaques:\n" + "".join(point(k, v, "  ") for k, v in info["plaques"].items())
    t = replace_block(t, "plaques", plaques)
    t = replace_block(t, "benches", flow("benches", info["benches"]))
    st = info["stall"]
    t = replace_block(t, "stall", "stall:\n  world: world\n  yaw: %s\n  wares: %s\n" % (float(st["yaw"]), json.dumps(st["wares"])))
    t = replace_block(t, "butterflies", flow("butterflies", info["butterflies"]))
    t = replace_block(t, "fireflies", flow("fireflies", info.get("fireflies", [])))
    t = replace_block(t, "runes", flow("runes", [info["rune_circle"]]))
    t = replace_block(t, "guide-path", flow("guide-path", info["guide_path"]))
    t = replace_block(t, "events", "events:\n  enabled: true\n  gap-seconds: 150\n  centre: [-3.0, 66.0, -5.0]\n")
    t = replace_block(t, "beta-notice", "beta-notice:\n  minutes: 20\n")
    open(path, "w", encoding="utf-8", newline="\n").write(t)


def patch_deluxehub(path):
    t = open(path, encoding="utf-8").read()
    # announcements: the three test lines go (the hub plugin has one clean beta notice)
    t = re.sub(r"(?m)^(announcements:\n(?:[ \t]*#.*\n)*[ \t]+enabled:) true", r"\1 false", t, count=1)
    # the vanilla first-join firework
    t = re.sub(r"(?m)^([ \t]+firework:\n(?:[ \t]*#.*\n)*[ \t]+enabled:) true", r"\1 false", t, count=1)
    # the level-up sound at every join
    t = re.sub(r'(?m)^[ \t]*- "\[SOUND\] ENTITY_PLAYER_LEVELUP"\n', "", t, count=1)
    open(path, "w", encoding="utf-8", newline="\n").write(t)


def patch_worldguard(path):
    t = open(path, encoding="utf-8").read()
    i = t.index("    hub:")
    j = t.index("    hub_safe:", i) if "    hub_safe:" in t[i:] else len(t)
    t = t[:i] + t[i:j].replace("pvp: allow", "pvp: deny") + t[j:]
    open(path, "w", encoding="utf-8", newline="\n").write(t)


def patch_spigot(path):
    t = open(path, encoding="utf-8").read()
    t = re.sub(r"(?m)^([ \t]+display:) \d+", r"\1 160", t, count=1)
    open(path, "w", encoding="utf-8", newline="\n").write(t)


if __name__ == "__main__":
    H, info_path = sys.argv[1], sys.argv[2]
    info = json.load(open(info_path))
    patch_pit(H + "/plugins/AetherionPit/config.yml", info)
    patch_deluxehub(H + "/plugins/DeluxeHub/config.yml")
    patch_spigot(H + "/spigot.yml")
    patch_worldguard(H + "/plugins/WorldGuard/worlds/world/regions.yml")
    print("patched")
