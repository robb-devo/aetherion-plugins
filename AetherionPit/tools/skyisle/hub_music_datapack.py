#!/usr/bin/env python3
"""The hub's own music (2026-12-01): a data pack that makes Robb's track "Hall of Realms" the music of every
overworld biome on the hub server.

  python3 hub_music_datapack.py <vanilla 1.21.1 jar> <out.zip>     build it (client or server jar, same data)
  python3 hub_music_datapack.py --check <zip>                      check a built one (the deploy does this)

The game picks its music from the biome a player stands in, so this is how vanilla does it: no plugin timer, the
Music slider works, and no vanilla track plays over it (replace_current_music). Each biome is the vanilla one from
the jar with only effects.music set, so the hub looks exactly as before. Nether and End biomes stay vanilla. The
sound event aetherion:hub.music lives in the served pack (AetherionItems/tools/gen_hub_sounds.py); a client
without the pack does not know it and simply stays silent, so the order of pack swap and hub restart does not matter.

Goes into <hub>/<level-name>/datapacks/. The server loads a new data pack by itself at the next start
("Found new data pack file/..., loading it automatically"); removing the zip undoes it at the next start.
Clients newer than 1.21.1 get the biomes sent in full and ViaVersion moves the music into their format
(1.21.4: a weighted list, 1.21.11: the background music attribute).
"""
import io
import json
import re
import sys
import zipfile

EVENT = "aetherion:hub.music"
PACK_NAME = "aetherion_hub_music"
PACK_FORMAT = 48                      # data packs of 1.21 and 1.21.1
VERSION = "1.21.1"
# The game waits 5 to 15 seconds between two plays (and before the first one, once the pack is in).
MUSIC = {"sound": {"sound_id": EVENT}, "min_delay": 100, "max_delay": 300, "replace_current_music": True}
NETHER = {"nether_wastes", "soul_sand_valley", "crimson_forest", "warped_forest", "basalt_deltas"}
END = {"the_end", "end_highlands", "end_midlands", "small_end_islands", "end_barrens"}
BIOMES = re.compile(r"^data/minecraft/worldgen/biome/([a-z0-9_]+)\.json$")
STAMP = (2026, 1, 1, 0, 0, 0)
MIN_BIOMES = 50                       # 1.21.1 has 54 overworld biomes


def vanilla(jar):
    """The jar's version.json and its biome files; a server bundler jar is searched one level deep."""
    z = zipfile.ZipFile(jar)
    names = z.namelist()
    version = json.loads(z.read("version.json")) if "version.json" in names else None
    if not any(BIOMES.match(n) for n in names):
        inner = [n for n in names if n.startswith("META-INF/versions/") and n.endswith(".jar")]
        if len(inner) == 1:
            z = zipfile.ZipFile(io.BytesIO(z.read(inner[0])))
            names = z.namelist()
            if "version.json" in names:
                version = json.loads(z.read("version.json"))
    return version, z, names


def build(jar, out):
    version, z, names = vanilla(jar)
    if version is None:
        raise SystemExit("%s: no version.json, not a Minecraft jar" % jar)
    if VERSION not in (version.get("id"), version.get("name")):
        raise SystemExit("%s is Minecraft %s, not %s" % (jar, version.get("id"), VERSION))
    data_version = (version.get("pack_version") or {}).get("data") if isinstance(version.get("pack_version"), dict) else None
    if data_version not in (None, PACK_FORMAT):
        raise SystemExit("%s: data pack format %s, not %d" % (jar, data_version, PACK_FORMAT))
    files = {}
    for name in sorted(names):
        m = BIOMES.match(name)
        if not m or m.group(1) in NETHER or m.group(1) in END:
            continue
        biome = json.loads(z.read(name))
        effects = biome.get("effects")
        if not isinstance(effects, dict):
            raise SystemExit("%s: no effects" % name)
        effects = dict(effects)
        effects["music"] = MUSIC
        biome["effects"] = dict(sorted(effects.items()))
        files[name] = (json.dumps(biome, indent=2) + "\n").encode("utf-8")
    if len(files) < MIN_BIOMES:
        raise SystemExit("%s: only %d overworld biomes found" % (jar, len(files)))
    mcmeta = {"pack": {"pack_format": PACK_FORMAT,
                       "description": "Lullvane hub: Hall of Realms is the music of every overworld biome"}}
    files["pack.mcmeta"] = (json.dumps(mcmeta, indent=2) + "\n").encode("utf-8")
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as zo:
        for name in sorted(files):
            info = zipfile.ZipInfo(name, STAMP)
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = 0o644 << 16
            zo.writestr(info, files[name])
    print("%s: %d overworld biomes play %s (5-15 s apart), from Minecraft %s"
          % (out, len(files) - 1, EVENT, version.get("id")))
    return check(out)


def check(path):
    """True when the zip is a 1.21.1 data pack that only sets the music of vanilla overworld biomes to ours."""
    try:
        z = zipfile.ZipFile(path)
        bad = z.testzip()
    except (OSError, zipfile.BadZipFile) as e:
        print("!! %s: %s" % (path, e))
        return False
    if bad is not None:
        print("!! %s: %s is damaged" % (path, bad))
        return False
    problems = []
    names = z.namelist()
    if "pack.mcmeta" not in names:
        problems.append("no pack.mcmeta")
    else:
        fmt = json.loads(z.read("pack.mcmeta")).get("pack", {}).get("pack_format")
        if fmt != PACK_FORMAT:
            problems.append("pack_format %s, not %d" % (fmt, PACK_FORMAT))
    biomes = 0
    for name in names:
        if name == "pack.mcmeta":
            continue
        m = BIOMES.match(name)
        if not m:
            problems.append("unexpected file " + name)
            continue
        if m.group(1) in NETHER or m.group(1) in END:
            problems.append("not an overworld biome: " + name)
            continue
        biome = json.loads(z.read(name))
        music = (biome.get("effects") or {}).get("music")
        if music != MUSIC:
            problems.append("%s: music is %s" % (name, music))
            continue
        for key in ("temperature", "downfall", "has_precipitation", "features", "spawners"):
            if key not in biome:
                problems.append("%s: no %s" % (name, key))
        biomes += 1
    if biomes < MIN_BIOMES:
        problems.append("only %d biomes" % biomes)
    for p in problems[:10]:
        print("!! hub music pack: " + p)
    if problems:
        return False
    print("hub music pack ok: %d overworld biomes, music %s, pack format %d" % (biomes, EVENT, PACK_FORMAT))
    return True


if __name__ == "__main__":
    if len(sys.argv) == 3 and sys.argv[1] == "--check":
        sys.exit(0 if check(sys.argv[2]) else 1)
    if len(sys.argv) == 3:
        sys.exit(0 if build(sys.argv[1], sys.argv[2]) else 1)
    raise SystemExit(__doc__)
