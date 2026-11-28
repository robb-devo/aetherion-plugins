"""Checks every spot a person of the island stands on.

  python check_cast.py            builds the island in memory and prints one line per spot
  check(w) -> list of problems    used by isle.py: a build with a bad spot is refused

A spot is good when
  * the person stands ON something (a full block or the top of a slab / path under the feet, nothing in the body),
  * three blocks above the feet are free (the name tag and the talk bubble hang there),
  * whoever walks up from the front can see them: the three blocks in front, at foot and eye height, are free,
  * there is room to stand in front (ground within one step up or down, two blocks out and three blocks out).
"""
import math
import sys

import layout as L

CAST = ["tolly", "oda", "burr", "grett", "ansel", "hilde", "captain", "baker", "innkeeper", "market_woman", "fishwife",
        "farmer", "shepherd", "miller", "keeper", "tolly_harbour", "lark"]

SEE_THROUGH = {"air", "short_grass", "tall_grass", "fern", "large_fern", "dandelion", "poppy", "cornflower",
               "oxeye_daisy", "azure_bluet", "allium", "red_tulip", "orange_tulip", "white_tulip", "pink_tulip",
               "lily_of_the_valley", "blue_orchid", "pink_petals", "moss_carpet", "torch", "wall_torch", "water"}
LOW = {"dirt_path", "farmland"}


def free(w, x, y, z):
    return w.name(x, y, z) in SEE_THROUGH


def stands_on(w, x, y, z):
    """What carries the feet at height y: the block below (full), or a low block in the feet cell itself."""
    below = w.name(x, y - 1, z)
    here = w.name(x, y, z)
    if here not in SEE_THROUGH:
        return None, "body inside %s" % here
    if below in SEE_THROUGH:
        return None, "nothing under the feet (%s)" % below
    if below.endswith("_slab") and "type=bottom" in w.get(x, y - 1, z):
        return None, "floats half a block over a bottom slab"
    if below in LOW:
        return below, None
    if below.endswith(("_fence", "_wall", "_fence_gate", "_trapdoor", "_stairs")) or below in ("campfire", "lantern"):
        return None, "stands on %s" % below
    return below, None


def check(w, verbose=False):
    problems = []
    for key in CAST:
        m = w.marks.get(key)
        if not m:
            continue
        x, y, z = m["x"], m["y"], m["z"]
        yaw = m.get("yaw", 0)
        notes = []
        ground, bad = stands_on(w, x, y, z)
        if bad:
            notes.append(bad)
        for up in (1, 2, 3):
            if not free(w, x, y + up, z):
                notes.append("%s %d above the feet" % (w.name(x, y + up, z), up))
        # the way a visitor comes: straight out of the face
        a = math.radians(yaw)
        dx, dz = -math.sin(a), math.cos(a)
        for step in (1, 2, 3):
            fx, fz = int(math.floor(x + 0.5 + dx * step)), int(math.floor(z + 0.5 + dz * step))
            for up in (1, 2):
                if not free(w, fx, y + up, fz):
                    notes.append("%s in front (%d out, %d up)" % (w.name(fx, y + up, fz), step, up))
        for step in (2, 3):
            fx, fz = int(math.floor(x + 0.5 + dx * step)), int(math.floor(z + 0.5 + dz * step))
            ok = False
            for dy in (0, -1, 1):
                if not free(w, fx, y - 1 + dy, fz) and free(w, fx, y + dy, fz) and free(w, fx, y + 1 + dy, fz):
                    ok = True
            if not ok:
                notes.append("no ground to stand on %d blocks in front" % step)
        if verbose:
            print("%-14s (%4d,%3d,%4d) yaw %4d on %-18s %s" % (key, x, y, z, yaw, ground, "; ".join(notes) or "ok"))
        for n in notes:
            problems.append("%s: %s" % (key, n))
    return problems


if __name__ == "__main__":
    import isle
    w, t = isle.build()
    bad = check(w, verbose=True)
    print("%d problem(s)" % len(bad))
    sys.exit(1 if bad else 0)
