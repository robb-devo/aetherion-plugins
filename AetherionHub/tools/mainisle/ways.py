"""The ways' furniture (2026-12-17, the life round's roster half).

Robb, walk 2: "lights/torches along the long roads and paths, lamplighter NPCs at dusk and dawn" and "signposts in
the city to the skill activities and areas". So:

- lamps(): a lamp post every 24 to 32 blocks along the King's Road, the main roads and the long paths, one cell off
  the road on the flatter side (away from the slope, never in the way), the town's own post lamp; none nearer than
  CLEAR to another lamp (the villages and the harbour light themselves). They are lamp marks like every other
  (w.lamps, kind "post", family "town"): dress.settle_lamps seats them and props.lamps stands them. Each carries
  the road's name and how far along it lies ("road", "along"), so the lamps scene can light them in a wave from
  the town gates outwards.
- signposts(): lettered signposts in Lullvane at its gates and main crossings (and one on the quay), their boards
  naming a place and what is done there ("SOUTHRIDGE / MINING", interior_props.SKILL_BOARDS), each arm pointing
  the way to walk from that post. Notes for props.signpost ("lettered", "toward").
"""
import math

import kit
import land
import plan as P
import props as PR
import town as T
from build import Canvas

LONG = ("kings_road", "mine_road", "farm_road", "timber_road", "border_road", "fish_road", "south_ring",
        "shore_walk", "bloom_path", "bloomfield_way", "summit_path", "valley_path", "whisper_path")
GAP = (24, 32)                                   # blocks between two lamps along a road
START = 12                                       # the first lamp this far along (the gate's own lamps reach so far)
CLEAR = 12                                       # no lamp nearer than this to another
SNOW_REACH = 3                                   # snow melts at block light 12: three cells from a lamp's light
NOT_GROUND = ("_log", "_wood", "_leaves", "_fence", "_wall", "_slab", "_stairs", "_trapdoor", "_door", "chain",
              "water", "ice", "lava", "barrier", "_sign")

# Lullvane's lettered signposts: (where, the cell to look near, [(the way's name, the point its arm points to)])
CITY = [
    ("harbour gate", (37, -236), [("Anker Harbour", (32, -256)), ("Gullrest", (32, -256)),
                                  ("The Deepgate", (36, -188))]),
    ("court west", (17, -141), [("Clucksworth", (-71, -139)), ("Mount Skyreach", (-71, -139)),
                                ("Southridge", (20, -72))]),
    ("court east", (47, -167), [("Eastwood", (104, -159)), ("The Deepgate", (56, -146)),
                                ("Anker Harbour", (32, -247))]),
    ("south gate", (25, -84), [("Southridge", (20, -56)), ("The Colosseum", (20, -56)),
                               ("The Borderlands", (20, -56))]),
    ("farm gate", (-61, -134), [("Clucksworth", (-84, -139)), ("Mount Skyreach", (-84, -139)),
                                ("Gullrest", (32, -247))]),
    ("timber gate", (95, -164), [("Eastwood", (116, -159)), ("Southridge", (20, -72))]),
    ("quay", (37, -284), [("Lullvane", (32, -247)), ("Gullrest", (-44, -297)), ("Southridge", (32, -247))]),
]


def _rnd(x, z, salt):
    v = math.sin(x * 12.9898 + z * 78.233 + salt * 37.719) * 43758.5453
    return v - math.floor(v)


def _floor(w, x, z, y0):
    """The standing cell (free, natural ground under it) nearest y0 in the column (x, z), or None. A layer of snow is
    no ground: the post stands in its cell (lamps() clears it)."""
    for dy in (0, 1, -1, 2, -2, 3, -3):
        y = y0 + dy
        free = PR.free(w, x, y, z) or (w.inside(x, y, z) and w.name(x, y, z) == "snow")
        if free and PR.solid(w, x, y - 1, z) and w.name(x, y - 1, z) != "snow":
            if w.name(x, y - 1, z).endswith(NOT_GROUND) or w.name(x, y - 1, z) in NOT_GROUND:
                return None
            return y
    return None


def _room(w, x, y, z):
    """Four cells of air over the floor (a town post is three high) and no trunk beside it."""
    if not all(PR.free(w, x, y + k, z) or (k == 0 and w.name(x, y, z) == "snow") for k in range(4)):
        return False
    for ax in (-1, 0, 1):
        for az in (-1, 0, 1):
            for k in range(4):
                if w.inside(x + ax, y + k, z + az) and w.name(x + ax, y + k, z + az).endswith(("_log", "_wood")):
                    return False
    return True


def lamps(w, g, log=print):
    have = [(l["x"], l["z"]) for l in getattr(w, "lamps", [])]
    if not hasattr(w, "lamps"):
        w.lamps = []
    count, missed = {}, []
    for name in LONG:
        r = g.roads.get(name)
        if r is None:
            continue
        pts = [(float(p[0]), float(p[1])) for p in r["points"]]
        h2 = r["h2"]
        half = r["width"] / 2.0
        along = [0.0]
        for a, b in zip(pts, pts[1:]):
            along.append(along[-1] + math.hypot(b[0] - a[0], b[1] - a[1]))
        s, i, side_was = START, 0, None
        while s < along[-1] - 6:
            while i < len(pts) - 2 and along[i + 1] < s:
                i += 1
            got = None
            for shift in (0, 2, -2, 4, -4, 6):                          # a little along, where the first will not do
                t = s + shift
                j = i
                while j < len(pts) - 2 and along[j + 1] < t:
                    j += 1
                while j > 0 and along[j] > t:
                    j -= 1
                (ax, az), (bx, bz) = pts[j], pts[min(j + 1, len(pts) - 1)]
                seg = math.hypot(bx - ax, bz - az) or 1.0
                f = max(0.0, min(1.0, (t - along[j]) / seg))
                px, pz = ax + (bx - ax) * f, az + (bz - az) * f
                tx, tz = (bx - ax) / seg, (bz - az) / seg
                road_y = int(h2[j]) // 2 + 1                             # the cell one walks in on the road
                best = None
                for sd in (1, -1):
                    for off in (half + 1.2, half + 2.2):
                        x, z = int(math.floor(px - tz * sd * off + 0.5)), int(math.floor(pz + tx * sd * off + 0.5))
                        ix, iz = x - P.X0, z - P.Z0
                        if not (0 <= iz < g.h2.shape[0] and 0 <= ix < g.h2.shape[1]) or not w.inside(x, road_y, z):
                            continue
                        if g.h2[iz, ix] >= 0 or g.use[iz, ix] != land.FREE or g.water[iz, ix] > -900:
                            continue
                        if g.capital_sd[iz, ix] > -6:
                            continue
                        if any(g.h2[iz + b2, ix + a2] >= 0 and g.use[iz + b2, ix + a2] == land.BRIDGE
                               for a2 in (-1, 0, 1) for b2 in (-1, 0, 1)
                               if 0 <= iz + b2 < g.h2.shape[0] and 0 <= ix + a2 < g.h2.shape[1]):
                            continue
                        y = _floor(w, x, z, road_y)
                        if y is None or abs(y - road_y) > 1 or not _room(w, x, y, z):
                            continue
                        if any(math.hypot(x - hx, z - hz) < CLEAR for hx, hz in have):
                            continue
                        score = abs(y - road_y) + 0.3 * (off > half + 2) + (0.2 if side_was not in (None, sd) else 0)
                        if best is None or score < best[0]:
                            best = (score, x, y, z, sd)
                if best is not None:
                    got = best
                    break
            if got is None:
                missed.append((name, int(s)))
            else:
                _, x, y, z, sd = got
                side_was = sd
                for k in range(4):                                       # grass and flowers make way
                    if w.name(x, y + k, z) not in ("air", "light"):
                        w.set(x, y + k, z, "air")
                for a in range(-SNOW_REACH, SNOW_REACH + 1):              # snow would melt in the lamp's light
                    for b in range(-SNOW_REACH, SNOW_REACH + 1):
                        for k in range(-SNOW_REACH, SNOW_REACH + 3):
                            if abs(a) + abs(b) + min(abs(k), abs(k - 2)) <= SNOW_REACH \
                                    and w.inside(x + a, y + k, z + b) and w.name(x + a, y + k, z + b) == "snow":
                                w.set(x + a, y + k, z + b, "air")
                w.lamps.append(dict(x=x, y=y, z=z, kind="post", back=None, family="town", road=name,
                                    along=int(round(s))))
                have.append((x, z))
                count[name] = count.get(name, 0) + 1
            s += GAP[0] + int(_rnd(int(s), len(name), 5) * (GAP[1] - GAP[0] + 1))
    w.road_lamps = sum(count.values())
    log("ways: %d road lamps (%s)%s" % (w.road_lamps, ", ".join("%s %d" % kv for kv in count.items()),
                                       "; no place at %d spots" % len(missed) if missed else ""))
    return count


def _city_ok(w, t, x, z, y, stages, held, strict=True):
    u = t.get(x, z)
    if u not in (T.FORE, T.SQUARE, T.GREEN, T.FREE):
        return False
    near = [t.get(x + ax, z + az) for ax, az in ((1, 0), (-1, 0), (0, 1), (0, -1))]
    if u == T.SQUARE and all(v == T.SQUARE for v in near):             # on a square only at its edge
        return False
    if u != T.SQUARE and not any(v in (T.STREET, T.SQUARE) for v in near):
        return False
    if not PR.solid(w, x, y - 1, z) or not all(PR.free(w, x, y + k, z) for k in range(3)):
        return False
    if strict:
        # Robb 2026-12-19: posts stood weirdly, wedged in an alley beside a bench. A post gets open ground: no house
        # or wall within two cells, no bench, lamp or other note within three.
        for ax in range(-2, 3):
            for az in range(-2, 3):
                if t.get(x + ax, z + az) in (T.BUILT, T.WALL, T.YARD, T.KEEP):
                    return False
    for (hx, hz, r) in held:
        reach = max(r, 3) if strict else r
        if abs(hx - x) <= reach and abs(hz - z) <= reach:
            return False
    if stages.hit((x - 0.2, y, z - 0.2, x + 1.2, y + 3.0, z + 1.2)):
        return False
    return True


def signposts(w, g, log=print):
    t = getattr(g, "towns", {}).get("lullvane")
    if t is None:
        return 0
    held = []
    for b in getattr(w, "buildings", []):
        for d in b.get("doors", []):
            ox, _, oz = d["outside"]
            held.append((ox, oz, 2))
            for c in d.get("cells", []):
                held.append((c[0], c[2], 1))
    for n in getattr(w, "notes", []):
        if n.get("key") in ("door", "stage", "memory", "deepgate"):
            continue
        held.append((n["x"], n["z"], 1))
    for l in getattr(w, "lamps", []):
        held.append((l["x"], l["z"], 1))
    stages = PR.Stages(getattr(w, "notes", []))
    c0 = Canvas(w, 0, 0, 0)
    put, lost = [], []
    for where, (ax, az), arms in CITY:
        if not w.inside(ax, 0, az):
            continue
        best = None
        for strict in (True, False):
            for dx in range(-8 if strict else -6, 9 if strict else 7):
                for dz in range(-8 if strict else -6, 9 if strict else 7):
                    x, z = ax + dx, az + dz
                    y = kit.feet(w, x, z, P.TOWN_Y + 6) if w.inside(x, 0, z) else None
                    if y is None or abs(y - (P.TOWN_Y + 1)) > 2 and where != "quay":
                        continue
                    if where == "quay":
                        if not (PR.solid(w, x, y - 1, z) and all(PR.free(w, x, y + k, z) for k in range(3))):
                            continue
                        if any(abs(hx - x) <= r and abs(hz - z) <= r for (hx, hz, r) in held):
                            continue
                        if stages.hit((x - 0.2, y, z - 0.2, x + 1.2, y + 3.0, z + 1.2)):
                            continue
                        ix, iz = x - P.X0, z - P.Z0
                        if g.h2[iz, ix] >= 0:                                   # beside the quay's road, not on it
                            continue
                        if not any(g.h2[iz + b2, ix + a2] >= 0 for a2, b2 in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                            continue
                    elif not _city_ok(w, t, x, z, y, stages, held, strict):
                        continue
                    d = dx * dx + dz * dz
                    if best is None or d < best[0]:
                        best = (d, x, y, z)
            if best is not None:
                break
        if best is None:
            lost.append(where)
            continue
        _, x, y, z = best
        names = [a for a, _ in arms]
        kit.note(c0, "signpost", x, y, z, arms=names, junction=[x, z], lettered=True,
                 toward={a: list(p) for a, p in arms}, where=where)
        held.append((x, z, 2))
        put.append("%s %d %d %d" % (where, x, y, z))
    log("ways: %d city signposts (%s)%s" % (len(put), "; ".join(put), "; no place: " + ", ".join(lost) if lost else ""))
    return len(put)
