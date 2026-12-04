"""Cells that put the old graveyard (site_graves.py) onto a live isle, for a deploy bundle's cells.txt, and the
marks the plugin carries for an isle whose isle.json does not know the graveyard yet.

Robb edits the live isle by hand, so the world is not swapped: the island is built here as the generator builds it,
without the graveyard, then the graveyard is laid on top and every cell it changed is printed as
"x y z before after". The bundle sets a cell only while it still holds what stood there before.

    python graves_cells.py > cells.txt
    python graves_cells.py --resource ../../src/main/resources/isle/graveyard.json > cells.txt

The landmarks from the builds folder (BUILDS.md) are left out when the folder is not there (--builds or
ISLE_BUILDS): none of them stands within sixty blocks of the graveyard, and the ground under it is the same.
"""
import json
import os
import sys

import layout as L
import builds
import library
import paths
import sites
import site_graves
import terrain
from build import Canvas
from world import World


class Rec:
    """The world, with a memory of what every cell held before it was first set."""

    def __init__(self, w):
        self.w = w
        self.before = {}
        self.marks = {}

    def set(self, x, y, z, state):
        self.before.setdefault((x, y, z), self.w.get(x, y, z))
        self.w.set(x, y, z, state)

    def set_if_air(self, x, y, z, state):
        if self.w.is_air(x, y, z):
            self.set(x, y, z, state)
            return True
        return False

    def get(self, x, y, z):
        return self.w.get(x, y, z)

    def name(self, x, y, z):
        return self.w.name(x, y, z)

    def is_air(self, x, y, z):
        return self.w.is_air(x, y, z)

    def mark(self, key, x, y, z, **extra):
        self.marks[key] = dict({"x": x, "y": y, "z": z}, **extra)


def base():
    """The island without the graveyard (and without the landmarks whose downloads are not here)."""
    have = bool(builds.FOLDER) and os.path.isdir(builds.FOLDER)
    if not have:
        def missing(name):
            raise LookupError(name)
        library.get = missing
    w = World(L.X0, L.Z0, L.SX, L.SZ, L.Y0, L.SY)
    t = terrain.shape()
    paths.carve(t)
    sites.prepare(t)
    terrain.seal_water(t)
    terrain.paint(w, t)
    terrain.dress_stream(w, t)
    paths.pave(w, t)
    skipped = []
    for s in sites.SITES:
        try:
            s.build(w, t)
        except LookupError as ex:
            skipped.append(str(ex))
    paths.footbridges(w, t)
    paths.lamps(w, t)
    import flora
    forest = flora.build(w, t)
    for s in sites.SITES:
        if hasattr(s, "after_flora") and s is not site_graves:
            s.after_flora(w, t, forest)
    flora.trim_canopy_off_buildings(w, forest)
    if skipped:
        print("left out (no builds folder): " + ", ".join(skipped), file=sys.stderr)
    return w


def full(state):
    name, _, rest = state.partition("[")
    name = name if ":" in name else "minecraft:" + name
    return name + ("[" + rest if rest else "")


def main():
    if "--builds" in sys.argv:
        builds.FOLDER = sys.argv[sys.argv.index("--builds") + 1]
    else:
        builds.FOLDER = os.environ.get("ISLE_BUILDS")
    w = base()
    rec = Rec(w)
    site_graves.lay(Canvas(rec, 0, 0, 0))
    print("# x y z before after (Morningbell, world morningbell): the old graveyard under the Old Watch, on the "
          "lawn by the lane to the lighthouse")
    n = 0
    for k in sorted(rec.before, key=lambda k: (-k[1], k[0], k[2])):
        before, after = rec.before[k], w.get(*k)
        if before == after:
            continue
        print("%d %d %d %s %s" % (k[0], k[1], k[2], full(before), full(after)))
        n += 1
    print("%d cells, %d marks" % (n, len(rec.marks)), file=sys.stderr)
    if "--resource" in sys.argv:
        path = sys.argv[sys.argv.index("--resource") + 1]
        os.makedirs(os.path.dirname(os.path.abspath(path)), exist_ok=True)
        with open(path, "w", encoding="utf-8", newline="\n") as f:
            json.dump({"marks": rec.marks, "after": [float(v) for v in L.GRAVES_AFTER],
                       "spur": [[float(x), float(z)] for x, z in L.GRAVES_SPUR]}, f)
            f.write("\n")
    return w, rec


if __name__ == "__main__":
    main()
