"""Checks, and where it can repairs, the spots the island's people and wild pets stand on and the way the
lessons walk.

  python check_cast.py            builds the island in memory and prints one line per spot
  settle(w)                       moves every person whose spot is bad to the nearest good one (isle.py does this)
  check(w) -> list of problems    people: a build with a bad spot is refused
  check_trail(w, pts) -> list     the lesson trail: no drop of more than a block, no wading
  place_wild(w, t)                names the spots of the island's own wild pets (wild_<species>_<n>)

A person's spot is good when
  * they stand ON something (a full block or the top of a path under the feet, nothing in the body),
  * three blocks above the feet are free (the name tag and the talk bubble hang there),
  * whoever walks up from the front can see them: three blocks out at eye height are free, and nothing hangs
    right in front of the face,
  * there is room to stand in front (ground within one step up or down, two blocks out and three blocks out).
"""
import math
import sys

import layout as L

CAST = ["tolly", "oda", "burr", "grett", "ansel", "hilde", "captain", "baker", "innkeeper", "market_woman", "fishwife",
        "farmer", "shepherd", "miller", "keeper", "tolly_harbour", "lark"]

SEE_THROUGH = {"air", "short_grass", "tall_grass", "fern", "large_fern", "dandelion", "poppy", "cornflower",
               "oxeye_daisy", "azure_bluet", "allium", "red_tulip", "orange_tulip", "white_tulip", "pink_tulip",
               "lily_of_the_valley", "blue_orchid", "pink_petals", "moss_carpet", "torch", "wall_torch", "water",
               "light"}
LOW = {"dirt_path", "farmland"}
NATURAL = {"grass_block", "dirt", "coarse_dirt", "podzol", "sand", "gravel", "dirt_path", "moss_block", "rooted_dirt",
           "stone", "cobblestone", "andesite", "mossy_cobblestone", "packed_mud", "mud"}

# The island's own wild pets: (mark, x, z, how far it strays). Heights are read from the finished world.
WILD = [
    ("wild_rabbit_1", 36, 8, 4.5), ("wild_rabbit_2", 60, 17, 4.0),            # the Tower Meadow about the fold
    ("wild_farm_rabbit_1", -24, 62, 4.0),                                     # by the barn
    ("wild_frog_1", 18, 38, 2.5),                                             # the stream above the village
    ("wild_butterfly_1", 40, 49, 4.0),                                        # the village green
    ("wild_bee_1", -37, 60, 3.0),                                             # the hives at the farmhouse
    ("wild_owl_1", 70, 21, 3.0),                                              # the Old Watch
    # 2026-12-01 (Robb: "die Anzahl von Pets ein kleines bisschen erhöhen"): a few more, five more kinds, so the
    # Aetherlex already fills up a little on the island (every third new entry pays spheres, AetherMobs)
    ("wild_cat_1", 30, 52, 3.5),                                              # the village, by the bakery
    ("wild_pigeon_1", 38, 40, 3.0),                                           # the village square
    ("wild_hawk_1", -66, -40, 4.0),                                           # the slopes under the church
    ("wild_turtle_1", 54, 88, 3.0),                                           # the beach on the way to the Flat
    ("wild_rabbit_4", 70, 50, 4.0),                                           # the slope down to the Flat
]

# Areas (2026-12-02, Robb: "Burr's whole first forest one area with a fixed count", more pets in the world): the
# mark is the middle, radius the area, count how many live in it, kinds which ones in turn. The plugin
# (Wildlife) puts each on open ground somewhere in the area. Replaces the squirrel, fox and deer spots of the
# wood and the rabbit spot of the Downs.
WILD_AREAS = [
    ("wilds_burr_wood", 20, -68, 22.0, 9, "squirrel,deer,squirrel,fox"),        # Burr's wood, the whole of it
    ("wilds_downs", -26, 40, 15.0, 5, "rabbit,butterfly,rabbit"),               # the Downs
]


def free(w, x, y, z):
    return w.name(x, y, z) in SEE_THROUGH


def stands_on(w, x, y, z):
    """What carries the feet at height y: the block below (full), or a low block in the feet cell itself."""
    below = w.name(x, y - 1, z)
    here = w.name(x, y, z)
    if here not in SEE_THROUGH or here == "water":
        return None, "body inside %s" % here
    if below in SEE_THROUGH:
        return None, "nothing under the feet (%s)" % below
    if below.endswith("_slab") and "type=bottom" in w.get(x, y - 1, z):
        return None, "floats half a block over a bottom slab"
    if below in LOW:
        return below, None
    if below.endswith(("_fence", "_wall", "_fence_gate", "_trapdoor", "_stairs", "_leaves")) or below in ("campfire", "lantern"):
        return None, "stands on %s" % below
    return below, None


def spot_problems(w, x, y, z, yaw):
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
        if not free(w, fx, y + 1, fz):
            notes.append("%s in front (%d out, eye height)" % (w.name(fx, y + 1, fz), step))
        if step == 1 and not free(w, fx, y + 2, fz):
            notes.append("%s right in front of the face" % w.name(fx, y + 2, fz))
    for step in (2, 3):
        fx, fz = int(math.floor(x + 0.5 + dx * step)), int(math.floor(z + 0.5 + dz * step))
        ok = False
        for dy in (0, -1, 1):
            if not free(w, fx, y - 1 + dy, fz) and free(w, fx, y + dy, fz) and free(w, fx, y + 1 + dy, fz):
                ok = True
        if not ok:
            notes.append("no ground to stand on %d blocks in front" % step)
    return ground, notes


def settle(w, reach=4):
    """Moves every person whose spot is bad to the nearest good one (first keeping the way they face, then
    turning them in steps of 45 degrees). Returns what was moved."""
    moved = []
    offsets = sorted(((dx, dy, dz) for dx in range(-reach, reach + 1) for dz in range(-reach, reach + 1)
                      for dy in (0, -1, 1, -2, 2)), key=lambda o: (o[0] * o[0] + o[2] * o[2]) * 4 + abs(o[1]))
    for key in CAST:
        m = w.marks.get(key)
        if not m:
            continue
        yaw = m.get("yaw", 0)
        if not spot_problems(w, m["x"], m["y"], m["z"], yaw)[1]:
            continue
        found = None
        for turn in (0, 45, -45, 90, -90, 135, -135, 180):
            for (dx, dy, dz) in offsets:
                x, y, z = m["x"] + dx, m["y"] + dy, m["z"] + dz
                if not spot_problems(w, x, y, z, yaw + turn)[1]:
                    found = (x, y, z, yaw + turn)
                    break
            if found:
                break
        if found:
            moved.append("%s: (%d,%d,%d) yaw %d -> (%d,%d,%d) yaw %d" % (key, m["x"], m["y"], m["z"], yaw,
                                                                       found[0], found[1], found[2], found[3]))
            m["x"], m["y"], m["z"] = found[0], found[1], found[2]
            if "yaw" in m or found[3] != 0:
                m["yaw"] = ((found[3] + 180) % 360) - 180
    return moved


def check(w, verbose=False):
    problems = []
    for key in CAST:
        m = w.marks.get(key)
        if not m:
            continue
        x, y, z = m["x"], m["y"], m["z"]
        yaw = m.get("yaw", 0)
        ground, notes = spot_problems(w, x, y, z, yaw)
        if verbose:
            print("%-14s (%4d,%3d,%4d) yaw %4d on %-18s %s" % (key, x, y, z, yaw, ground, "; ".join(notes) or "ok"))
        for n in notes:
            problems.append("%s: %s" % (key, n))
    return problems


# ------------------------------------------------------------------------------------------------ the lesson trail
def walk_height(w, x, z, near):
    """Height of the surface somebody walking at about ``near`` stands on in this column (a float: slabs count
    half), and what it is. None when there is nothing to stand on within reach."""
    best = None
    for y in range(int(math.floor(near)) + 4, int(math.floor(near)) - 6, -1):
        name = w.name(x, y, z)
        if name in SEE_THROUGH or name.endswith(("_fence", "_wall", "_fence_gate", "_leaves")):
            continue
        if not (free(w, x, y + 1, z) or w.name(x, y + 1, z).endswith(("_slab", "_stairs", "_carpet"))):
            continue
        if not free(w, x, y + 2, z) and not (w.name(x, y + 1, z).endswith(("_slab", "_stairs")) and free(w, x, y + 3, z)):
            continue
        top = y + 1.0
        if name.endswith("_slab") and "type=bottom" in w.get(x, y, z):
            top = y + 0.5
        above = w.name(x, y + 1, z)
        if above.endswith("_slab") and "type=bottom" in w.get(x, y + 1, z):
            top = y + 1.5
        elif above.endswith("_stairs"):
            top = y + 2.0
        if best is None or abs(top - near) < abs(best[0] - near):
            best = (top, name, w.name(x, int(math.floor(top)), z))
    return best


def check_trail(w, points, start_y=None, verbose=False):
    """Walks the lesson trail a block at a time: a step of more than one block, or water where the feet are, is a
    problem (somebody would have to jump, fall or wade)."""
    problems = []
    if not points:
        return problems
    near = start_y if start_y is not None else w.marks.get("arrival", {}).get("y", L.BELL_Y + 1)
    prev = None
    for i in range(len(points) - 1):
        ax, az = points[i]
        bx, bz = points[i + 1]
        n = max(1, int(math.ceil(math.hypot(bx - ax, bz - az))))
        for k in range(n):
            x = int(math.floor(ax + (bx - ax) * k / n))
            z = int(math.floor(az + (bz - az) * k / n))
            # the line is drawn straight through a place: a post, a well or a trunk on it is walked around, so the
            # columns beside it count too. Only when none of them carries on within a step is it a real break.
            got = None
            for (ox, oz) in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (-1, 1), (1, -1), (-1, -1),
                             (2, 0), (-2, 0), (0, 2), (0, -2)):
                cand = walk_height(w, x + ox, z + oz, near)
                if cand is None or cand[2] == "water" or cand[1] == "water":
                    continue
                if prev is None or abs(cand[0] - prev[0]) <= 1.01:
                    got = cand
                    break
            if got is None:
                here = walk_height(w, x, z, near)
                if here is None:
                    problems.append("trail at (%d,%d): nothing to stand on near y %d" % (x, z, near))
                    continue
                top, ground, feet = here
                if feet == "water" or ground == "water":
                    problems.append("trail at (%d,%d): in water" % (x, z))
                else:
                    problems.append("trail at (%d,%d): a step of %.1f blocks (from %.1f to %.1f)" % (
                        x, z, abs(top - prev[0]), prev[0], top))
                prev = (top, (x, z))
                near = top
                continue
            top, ground, feet = got
            if verbose:
                print("%4d %4d  %.1f  %s" % (x, z, top, ground))
            prev = (top, (x, z))
            near = top
    # the same spot is passed twice on the way out and back: report each place once
    return sorted(set(problems), key=problems.index)


# ------------------------------------------------------------------------------------------------ wild pets
def place_wild(w, t):
    """Names the spots of the island's own wild pets. Each is put on open natural ground at or near the place
    it was planned for."""
    placed = []
    for key, x0, z0, roam in WILD:
        best = None
        for (dx, dz) in sorted(((dx, dz) for dx in range(-5, 6) for dz in range(-5, 6)), key=lambda o: o[0] * o[0] + o[1] * o[1]):
            x, z = x0 + dx, z0 + dz
            if not t.inb(x, z) or not t.is_land(x, z):
                continue
            y = t.h(x, z) + 1
            if w.name(x, y - 1, z) not in NATURAL:
                continue
            if w.name(x, y, z) == "water" or not all(free(w, x, y + up, z) for up in (0, 1, 2)):
                continue
            # a little room about it
            room = sum(1 for ax in (-1, 0, 1) for az in (-1, 0, 1) if free(w, x + ax, y, z + az) and free(w, x + ax, y + 1, z + az))
            if room < 7:
                continue
            best = (x, y, z)
            break
        if best:
            w.mark(key, best[0], best[1], best[2], radius=roam)
            placed.append(key)
    for key, x, z, radius, count, kinds in WILD_AREAS:
        if t.inb(x, z):
            w.mark(key, x, t.h(x, z) + 1, z, radius=radius, count=count, kinds=kinds)
            placed.append(key)
    return placed


if __name__ == "__main__":
    import isle
    w, t = isle.build()
    bad = check(w, verbose=True)
    bad += check_trail(w, isle.trail())
    for line in bad:
        print("  !", line)
    print("%d problem(s)" % len(bad))
    sys.exit(1 if bad else 0)
