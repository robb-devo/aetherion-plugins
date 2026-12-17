"""The wayside: what the roads of the isle show a walker between the places (notes for decorate.py).

  forest names   a T-post with the forest's name where the road of the climb first enters it, beside the road,
                 turned to the walker who arrives (the Old Heart's where the summit road begins)
  signposts      at the forks where a path leaves a road: a board for the path's place and one each for where the
                 road goes on and back (the arms point along the roads, as on the main island)
  traces         what the isle's foresters leave by a road in the forests: an axe in a stump, a sawhorse, cut
                 lengths, a basket of mushrooms, a trail cairn; every 26 to 36 blocks of road, by turns left and
                 right, each kind where its forest has it. Optional: the placer leaves one out where it would
                 break a rule (a talk room, a road, a block), never moves it

Nothing here is built of blocks; the places' own notes and the lamps keep their room (no trace within five of
them). Run by sites.dress after Fable's dress passes, before decorate.dress.
"""
import math

import land  # noqa: F401  (sets the import path)
import kit
import plan as P

X0, Z0 = P.X0, P.Z0

# the climb, in order: (road, forest id or None, the name's key)
CLIMB = [("vale_road", "elderwood"), ("frost_road", "frostpine"), ("crown_road", "crown"), ("sun_road", "sunscar"),
         ("gloam_road", "gloamwood"), ("brine_road", "brinefall"), ("blossom_road", "blossom")]

# the forks: (the path that leaves, its place's board, the boards along the road it leaves (on and back))
FORKS = [
    ("gloam_path", "chimney", ("sawyers", "leap")),
    ("draft_path", "draft", ("leap",)),
    ("lodge_path", "frost_lodge", ("letdown", "rangers_gate")),
    ("horn_path", "frost_horn", ("letdown", "rangers_gate")),
    ("camp_path", "camp", ("sunscar_road", "letdown")),
    ("resin_path", "sun_prow", ("sunscar_road", "camp")),
    ("ledger_path", "ledger", ("stilts", "sunscar_road")),
    ("stilt_path", "stilts", ("arch", "ledger")),
    ("shrine2_path", "shrine", ("heart", "arch")),
]

# the traces each forest has (by its code in g.forest)
TRACES = {
    "elderwood": ("axestump", "sawhorse", "cutlengths", "axestump"),
    "frostpine": ("cairn", "axestump", "cutlengths"),
    "crown": ("axestump", "cutlengths", "cairn"),
    "sunscar": ("cairn", "cutlengths"),
    "gloamwood": ("mushroombasket", "cutlengths", "axestump"),
    "brinefall": ("mushroombasket", "cairn"),
    "blossom": ("cairn", "mushroombasket", "sawhorse"),
}
STEP = (26, 36)                                   # blocks of road between two traces
LANDING_ROOM = 16.0                               # the landing has its own posts: Elderwood's name stands beyond
ROOM = 5.0                                        # no trace this near a note or a lamp of the places
OPEN = set(kit.STANDS_IN) | {"snow"}


def _rnd(a, b, salt):
    h = (a * 73856093) ^ (b * 19349663) ^ (salt * 83492791)
    return (h & 0xFFFF) / 65536.0


def ground(w, g, x, z, near_y, reach=3):
    """The free cell over the ground in the column (x, z) within `reach` of near_y, or None: never on water, in a
    trunk, on leaves or on a road."""
    ix, iz = x - X0, z - Z0
    if not (0 <= iz < g.H.shape[0] and 0 <= ix < g.H.shape[1]) or g.h2[iz, ix] >= 0 or g.water[iz, ix] > -900:
        return None
    y = near_y + reach + 2
    while y > near_y - reach - 1 and w.name(x, y, z) in OPEN:
        y -= 1
    n = w.name(x, y, z)
    if n in OPEN or n == "water" or n.endswith(("_leaves", "_log", "_wood", "_fence", "_wall", "_slab", "_stairs")):
        return None
    if abs(y + 1 - near_y) > reach or w.name(x, y + 1, z) not in OPEN or w.name(x, y + 2, z) not in OPEN:
        return None
    return y + 1


def _dir(pts, i, k=3):
    a, b = pts[max(0, i - k)], pts[min(len(pts) - 1, i + k)]
    dx, dz = b[0] - a[0], b[1] - a[1]
    n = math.hypot(dx, dz) or 1.0
    return dx / n, dz / n


def _road_y(g, x, z):
    ix, iz = int(x) - X0, int(z) - Z0
    if 0 <= iz < g.h2.shape[0] and 0 <= ix < g.h2.shape[1] and g.h2[iz, ix] >= 0:
        return int(g.h2[iz, ix]) // 2 + 1
    return None


def _beside(w, g, pts, i, side, out, near_y):
    """The cell `out` blocks off the road's middle at point i on `side` (+1 right of travel, -1 left), on ground."""
    dx, dz = _dir(pts, i)
    px, pz = -dz * side, dx * side
    for extra in (0.0, 0.7, 1.4, -0.6):
        x = int(math.floor(pts[i][0] + px * (out + extra)))
        z = int(math.floor(pts[i][1] + pz * (out + extra)))
        y = ground(w, g, x, z, near_y)
        if y is not None:
            return x, y, z
    return None


def place(w, g, log=print):
    notes = getattr(w, "notes", None)
    if notes is None:
        notes = w.notes = []
    taken = [(n["x"], n["z"]) for n in notes] + [(l["x"], l["z"]) for l in getattr(w, "lamps", [])]

    def roomy(x, z, room=ROOM):
        return all((x - a) ** 2 + (z - b) ** 2 >= room * room for (a, b) in taken)

    def add(**n):
        notes.append(n)
        taken.append((n["x"], n["z"]))

    count = {"forestname": 0, "signpost": 0, "trace": 0}
    code_of = {f: spec["code"] for f, spec in P.FORESTS.items()}
    # the forest names, where the climb's road first runs in the forest
    for road, forest in CLIMB:
        r = g.roads.get(road)
        if r is None:
            continue
        pts = r["points"]
        half = r["width"] / 2.0
        for i in range(len(pts)):
            ix, iz = int(pts[i][0]) - X0, int(pts[i][1]) - Z0
            if g.forest[iz, ix] != code_of[forest]:
                continue
            spot = None
            for j in range(min(len(pts) - 1, i + 6), min(len(pts), i + 40), 2):   # a little way in, on ground
                ry = _road_y(g, pts[j][0], pts[j][1])
                if ry is None or math.hypot(pts[j][0] - P.LANDING[0], pts[j][1] - P.LANDING[2]) < LANDING_ROOM:
                    continue
                for side in (1, -1):
                    spot = _beside(w, g, pts, j, side, half + 1.5, ry)
                    if spot and roomy(spot[0], spot[2], 3.0):
                        break
                    spot = None
                if spot:
                    break
            if spot:
                back = pts[max(0, j - 10)]
                add(key="forestname", x=spot[0], y=spot[1], z=spot[2], name=forest,
                    toward=[round(float(back[0]), 1), round(float(back[1]), 1)])
                count["forestname"] += 1
            else:
                log("wayside: no ground for %s's name by %s" % (forest, road))
            break
    # the Old Heart's name where the summit road begins
    r = g.roads.get("summit_road")
    if r is not None:
        pts = r["points"]
        j = min(len(pts) - 1, 4)
        ry = _road_y(g, pts[j][0], pts[j][1])
        for side in (1, -1):
            spot = _beside(w, g, pts, j, side, r["width"] / 2.0 + 1.5, ry) if ry is not None else None
            if spot and roomy(spot[0], spot[2], 3.0):
                add(key="forestname", x=spot[0], y=spot[1], z=spot[2], name="heart",
                    toward=[round(float(pts[0][0]), 1), round(float(pts[0][1]), 1)])
                count["forestname"] += 1
                break
    # the signposts at the forks: on the corner, beside where the path leaves
    for path, own, others in FORKS:
        r = g.roads.get(path)
        if r is None:
            continue
        pts = r["points"]
        done = False
        for j in range(min(len(pts) - 1, 3), min(len(pts), 12)):      # on the corner, or a little up the path
            ry = _road_y(g, pts[j][0], pts[j][1])
            if ry is None:
                continue
            for side in (1, -1):
                spot = _beside(w, g, pts, j, side, r["width"] / 2.0 + 1.0, ry)
                if spot and roomy(spot[0], spot[2], 3.0):
                    jx, jz = int(pts[0][0]), int(pts[0][1])
                    add(key="signpost", x=spot[0], y=spot[1], z=spot[2], arms=[own] + list(others),
                        junction=[jx, jz])
                    count["signpost"] += 1
                    done = True
                    break
            if done:
                break
        if not done:
            log("wayside: no corner for the signpost where %s leaves its road" % path)
    # the foresters' traces
    for road, r in sorted(g.roads.items()):
        pts = r["points"]
        half = r["width"] / 2.0
        walked, side, k = 0.0, 1, 0
        nxt = STEP[0] + _rnd(len(pts), int(pts[0][0]), 7) * (STEP[1] - STEP[0])
        for i in range(1, len(pts)):
            walked += math.hypot(pts[i][0] - pts[i - 1][0], pts[i][1] - pts[i - 1][1])
            if walked < nxt:
                continue
            walked = 0.0
            nxt = STEP[0] + _rnd(int(pts[i][0]), int(pts[i][1]), 11) * (STEP[1] - STEP[0])
            ix, iz = int(pts[i][0]) - X0, int(pts[i][1]) - Z0
            code = int(g.forest[iz, ix])
            forest = next((f for f, c in code_of.items() if c == code), None)
            if forest is None:
                continue
            ry = _road_y(g, pts[i][0], pts[i][1])
            if ry is None:
                continue
            side = -side
            spot = _beside(w, g, pts, i, side, half + 1.6, ry)
            if spot is None or not roomy(spot[0], spot[2]):
                continue
            kinds = TRACES[forest]
            kind = kinds[(k + int(_rnd(spot[0], spot[2], 3) * len(kinds))) % len(kinds)]
            k += 1
            dx, dz = _dir(pts, i)
            face = _facing(dz * side, -dx * side)                      # turned to the road
            add(key=kind, x=spot[0], y=spot[1], z=spot[2], face=face, optional=True)
            count["trace"] += 1
    log("wayside: %d forest names, %d signposts at the forks, %d traces by the roads" % (
        count["forestname"], count["signpost"], count["trace"]))
    return count


def _facing(dx, dz):
    """The compass word nearest the way (dx, dz)."""
    if abs(dx) >= abs(dz):
        return "east" if dx > 0 else "west"
    return "south" if dz > 0 else "north"
