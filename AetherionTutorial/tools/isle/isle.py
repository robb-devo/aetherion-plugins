"""Builds Morningbell.

  python isle.py <out dir> --builds <folder> [--no-region] [--stage N]

--builds: the folder with the downloaded builds the isle's landmarks come from (BUILDS.md lists every file, its
author, licence and checksum; they are not in the repository). Without it the run stops before writing anything.

Writes <out>/dump (raw array for previews), <out>/region (Anvil files), <out>/isle.json (points for the plugin) and
<out>/decor.json (the model props AetherionCore shows: lamps, market stalls).
Stages (for quick previews): 1 ground, 2 + ways, 3 + sites, 4 + plants.
"""
import json
import os
import sys
import time

import layout as L
import terrain
import paths
from world import World


def build(stage=99):
    w = World(L.X0, L.Z0, L.SX, L.SZ, L.Y0, L.SY)
    clock = time.time()
    t = terrain.shape()
    if stage >= 2:
        paths.carve(t)
    if stage >= 3:
        import sites
        sites.prepare(t)
    raised = terrain.seal_water(t)
    terrain.paint(w, t)
    terrain.dress_stream(w, t)
    if stage >= 2:
        paths.pave(w, t)
    print("ground %.1fs (%d bank columns raised, %d sills, %d films)" % (time.time() - clock, raised, len(t.sills),
                                                                         len(t.films)))
    forest = None
    if stage >= 3:
        clock = time.time()
        sites.build(w, t)
        decks = paths.footbridges(w, t)
        n = len(paths.lamps(w, t))
        print("sites %.1fs, %d lamps along the route, %d deck blocks over the stream" % (time.time() - clock, n, decks))
    if stage >= 4:
        import flora
        clock = time.time()
        forest = flora.build(w, t)
        if stage >= 3:
            sites.after_flora(w, t, forest)
        cut = flora.trim_canopy_off_buildings(w, forest)
        print("plants %.1fs (%d trees, %d leaves trimmed off buildings)" % (time.time() - clock, len(forest.trees), cut))
    if stage >= 4:
        import check_cast
        wild = check_cast.place_wild(w, t)
        moved = check_cast.settle(w)
        print("people: %d moved to a good spot; %d wild pet spots" % (len(moved), len(wild)))
        for line in moved:
            print("   ", line)
    clock = time.time()
    w.finalize()
    import water
    bad = water.leaks(w)
    print("finalize %.1fs, water that could start to run: %d" % (time.time() - clock, len(bad)))
    for item in bad[:12]:
        print("   ", item)
    return w, t


def trail(parts=None):
    """The lesson trail as points about two blocks apart: [[x, z], ...] (see layout.TRAIL)."""
    import paths
    ways = {name: pts for name, _kind, pts in L.PATHS}
    line = []
    for part in (L.TRAIL if parts is None else parts):
        if isinstance(part, str):
            # the way as it was really cut (corners rounded), not its control points
            pts = paths.centre_line(ways[part.lstrip("-")])
            pts = list(reversed(pts)) if part.startswith("-") else list(pts)
            line.extend((float(x), float(z)) for x, z in pts)
        else:
            line.append((float(part[0]), float(part[1])))
    out = []
    for x, z in paths.resample(line, spacing=2.0):
        if not out or (round(x, 1), round(z, 1)) != tuple(out[-1]):
            out.append([round(x, 1), round(z, 1)])
    return out


def links():
    """The ways that join the trail (layout.LINKS), each as points about two blocks apart."""
    return [trail(parts) for parts in L.LINKS]


def links_resource(path):
    """Writes the links for the plugin's own copy (src/main/resources/isle/links.json): an island built before them
    gets them from the jar."""
    with open(path, "w", encoding="utf-8") as f:
        json.dump({"links": links()}, f)


def datapack(folder):
    """The data pack that defines the island's biome. It belongs into <world>/datapacks/ before the first start."""
    ns, name = L.BIOME.split(":")
    target = os.path.join(folder, "data", ns, "worldgen", "biome")
    os.makedirs(target, exist_ok=True)
    with open(os.path.join(folder, "pack.mcmeta"), "w", encoding="utf-8") as f:
        json.dump({"pack": {"pack_format": 48, "description": "Morningbell: the tutorial isle"}}, f, indent=1)
    biome = {
        "has_precipitation": False, "temperature": 0.7, "downfall": 0.4,
        "effects": dict(L.BIOME_LOOK, mood_sound={"sound": "minecraft:ambient.cave", "tick_delay": 6000,
                                                  "block_search_extent": 8, "offset": 2.0}),
        "spawners": {}, "spawn_costs": {}, "carvers": {}, "features": [],
    }
    with open(os.path.join(target, name + ".json"), "w", encoding="utf-8") as f:
        json.dump(biome, f, indent=1)


if __name__ == "__main__":
    out = sys.argv[1]
    import builds
    if "--builds" in sys.argv:
        builds.FOLDER = sys.argv[sys.argv.index("--builds") + 1]
    else:
        builds.FOLDER = os.environ.get("ISLE_BUILDS")
    stage = 99
    if "--stage" in sys.argv:
        stage = int(sys.argv[sys.argv.index("--stage") + 1])
    w, t = build(stage)
    if stage >= 4:
        import check_cast
        bad = check_cast.check(w) + check_cast.check_trail(w, trail())
        for line in bad:
            print("  !", line)
        if bad and "--force" not in sys.argv:
            raise SystemExit("%d problem(s) with the people's spots or the lesson trail: nothing written "
                             "(--force writes it anyway)" % len(bad))
    w.dump(os.path.join(out, "dump"))
    with open(os.path.join(out, "isle.json"), "w", encoding="utf-8") as f:
        json.dump({"marks": w.marks, "sea": L.SEA, "trail": trail(), "links": links(),
                   "lines": getattr(w, "lines", {})}, f, indent=1)
    # the model props (lamps, stalls): AetherionCore's WorldDecor shows them from the world folder's decor.json
    import decor
    with open(os.path.join(out, "decor.json"), "w", encoding="utf-8") as f:
        json.dump(decor.listing(w), f, indent=1)
    print("decor.json: %d props" % len(w.props))
    if "--no-region" not in sys.argv:
        clock = time.time()
        w.save(os.path.join(out, "region"), ocean_biome=L.BIOME)
        datapack(os.path.join(out, "datapacks", "morningbell"))
        print("region %.1fs" % (time.time() - clock))
