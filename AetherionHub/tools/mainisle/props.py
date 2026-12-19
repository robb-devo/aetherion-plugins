"""The island's props: every lamp mark and every note of the builders becomes a model of the game.

The districts leave marks where a lamp belongs (kit.lamp) and notes where a thing belongs (kit.note: a bench, a
sign, a wagon, a well). This pass gives each of them its model from the one resource pack: the main island's own
family (AetherionItems/tools/main_props.py) and the pieces the other isles already have. A prop is an item display
(AetherionCore's WorldDecor reads them from <world>/decor.json), so what it needs to be real is placed here as
blocks: a light block where a lantern glows, a chain hidden in a post, a barrier in a wagon's bed, a seat on a
bench (WorldSeats).

Nothing is furniture built of blocks. A note that is only a place (a door, an NPC's stage, a pad's ring) is a
declared marker and gets no prop; check.py holds every other key to one.

Offsets are in the model's own frame, as in the Morningbell toolkit's decor.py: (right, up, front), front = the
model's +z, which looks along the note's `face`.
"""
import math
import os
import sys

import land  # noqa: F401  (sets the toolkit path)
import decor
import kit
import plan as P

ITEMS = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "..", "AetherionItems",
                                      "tools"))
if ITEMS not in sys.path:
    sys.path.append(ITEMS)

FREE = set(kit.STANDS_IN)
CROPS = {"wheat", "carrots", "potatoes", "beetroots"}
DIRS = kit.DIRS
OPP = kit.OPP

# what rightly stands on a road's cells: the rails' carts, the bridges' names, the turnpike across the Tarn Bridge's
# head (round islewalk: the rule pushed it two cells aside onto the keeper's landing, off the path it closes)
ROAD_THINGS = {"minecart", "tipcart", "bridgename", "padsign", "kings_tomb", "rowboat", "mooredboat", "lighter",
               "tollbar"}
# whose box rightly reaches into blocks: a blade in its log, a wheel on its axle, a slanting bar, a lamp on its post
IN_BLOCKS = {"pitsaw", "kibble", "hoist", "cargo", "lamp", "signpost", "windsails", "waterwheel", "sheave", "bell",
             "pump", "tollbar", "wallmap", "kings_tomb", "cranehead", "velvet"}
# the Hollow's flat things (secret.py, round islewalk): tallies, glyphs and frames laid on the rock or a wall
IN_BLOCKS.add("secret_flush")
WALL_KEYS = {"sign", "banner", "crest", "shield", "antlers", "pickrack", "plaque", "inscription", "tollboard", "hoist",
             "wallmap", "awning", "marquee", "sconce", "casinobanner"}

# notes that are places, not things
MARKERS = {"door", "stage", "memory", "padring", "horse", "stable", "curio", "paintstone", "trollprint", "deepgate",
           "crew"}
# the places of Lucky Vince's machines (civic.dress_casino): the Items plugin sets the slot cabinets and roulette
# tables there from island.json's casino marks; the notes only keep the room's furniture off them
MACHINES = {"slots", "roulette"}
# what hangs on a wall above a head: a room's furniture may stand under it (interiors keeps no floor free for it)
UP_HIGH = {"sign", "sconce", "marquee", "casinobanner"}

# two sit on a bench, one on the Proctor's chair: (right, front) of the model's middle at scale 1
decor.SEATS.update({"town_bench": ((-0.47, 0.0), (0.47, 0.0)), "stone_bench": ((-0.47, 0.0), (0.47, 0.0)),
                    "harbour_bench": decor.SEATS["mine_bench"], "proctor_seat": ((0.0, 0.0),)})

# ---------------------------------------------------------------------------------------------------- families
# which lamps and benches a place wears
DISTRICT_FAMILY = {
    "Lullvane": "town", "Anker Harbour": "town", "The Colosseum": "town",
    "Gullrest": "harbour", "Angler's Leap": "harbour", "Seawatch Head": "harbour",
    "Southridge": "mine", "Miner's Leap": "mine",
    "The Borderlands": "border", "King's Reach": "border",
}
TALL = {"town": ("town_lamp", 1.15, False), "harbour": ("harbour_lamp", 1.2, True), "mine": ("pit_lamp", 1.2, True),
        "rustic": ("farm_lamp", 1.2, True), "border": ("pit_lamp", 1.2, True)}
LOW = {"town": "lantern_top", "harbour": "harbour_lamp_stand", "mine": "pit_lamp_stand", "rustic": "farm_lamp_stand",
       "border": "pit_lamp_stand", "crypt": "pit_lamp_stand_soul"}
WALL = {"town": "town_lamp_wall", "harbour": "town_lamp_wall", "mine": "pit_lamp_wall", "rustic": "lamp_wall",
        "border": "pit_lamp_wall", "crypt": "pit_lamp_wall"}
HANG = {"town": "town_lamp_hang", "harbour": "harbour_lamp_hang", "mine": "pit_lamp_hang", "rustic": "farm_lamp_hang",
        "border": "pit_lamp_hang", "crypt": "pit_lamp_hang"}
BENCH = {"town": "town_bench", "harbour": "harbour_bench", "mine": "mine_bench", "rustic": "farm_bench",
         "border": "mine_bench", "crypt": "stone_bench"}


def family(g, x, y, z):
    iz, ix = z - P.Z0, x - P.X0
    if not (0 <= iz < g.H.shape[0] and 0 <= ix < g.H.shape[1]):
        return "rustic"
    if g.border[iz, ix]:
        return "crypt" if y < 58 else "border"
    if g.capital_sd[iz, ix] > -3:
        return "town"
    best, fam = 1e9, "rustic"
    for (name, dx, dz, r) in P.DISTRICTS:
        d = math.hypot(x - dx, z - dz) / (r * 1.1)
        if d <= 1.0 and d < best:
            best, fam = d, DISTRICT_FAMILY.get(name, "rustic")
    return fam


# ---------------------------------------------------------------------------------------------------- the world
def free(w, x, y, z, also=()):
    if not w.inside(x, y, z):
        return False
    n = w.name(x, y, z)
    return n in FREE or n in also


def solid(w, x, y, z):
    return w.inside(x, y, z) and w.name(x, y, z) not in FREE and w.name(x, y, z) not in ("water", "barrier", "chain")


THIN_ENDS = ("_fence", "_fence_gate", "_wall", "_pane", "_slab", "_stairs", "_trapdoor", "_door", "_carpet",
             "_leaves", "_bars", "_rail")
NOT_FULL = FREE | CROPS | {"water", "barrier", "chain", "light", "ladder", "rail", "lily_pad", "iron_bars"}
# what no standing thing may stand on (round islewalk: Robb found a "workbench" in the Foraging Isle's log pond, the
# sawyers' tally desk, set down a block too low onto the water when its note's floor was the pond)
WET_FLOORS = {"water", "lava", "bubble_column", "seagrass", "tall_seagrass", "kelp", "kelp_plant"}
# what may cross other things' boxes: lines strung over a street, ropes, the boats' mooring lines
CROSSING = {"bunting", "laundry", "line", "rope", "ropes", "garland", "velvet"}
RAILS = {"rail", "powered_rail", "detector_rail", "activator_rail"}
SEATS = {"bench", "stonebench", "treebench", "seat", "chair", "stool"}


def full(w, x, y, z):
    """A whole block a prop's body must not stand in."""
    if not w.inside(x, y, z):
        return False
    n = w.name(x, y, z)
    return n not in NOT_FULL and not n.endswith(THIN_ENDS)


def _low_half(state):
    n = state.split("[")[0]
    return (n.endswith("_slab") and "type=bottom" in state) or (n.endswith("_stairs") and "half=bottom" in state)


def _thin(name):
    """How far a thin block's face lies behind its cell's face."""
    if name.endswith("_fence"):
        return 0.375
    if name.endswith("_wall"):
        return 0.25
    if name.endswith("_pane") or name == "iron_bars":
        return 0.4375
    return 0.0


def yaw_of(face):
    return decor.yaw_toward(DIRS[face][0], DIRS[face][1], "front")


def rnd(x, y, z, salt=0):
    h = (x * 73856093) ^ (y * 19349663) ^ (z * 83492791) ^ (salt * 2654435761)
    return ((h & 0xFFFFFF) / float(0x1000000))


def put(w, name, fx, y, fz, yaw=0.0, scale=1.0, up=0.0, src=None):
    e = decor.put(w, name, fx, y, fz, yaw=yaw, scale=scale, raise_by=up, light=0, posts=False)
    e["src"] = src or name
    return e


def glow(w, e, level=15):
    """Light blocks where the prop's lanterns are (or in the nearest free cell beside)."""
    m = decor.WORLD[e["kind"]]
    s, yaw = e["scale"], e["yaw"]
    raised = e["lift"] - (8.0 - m["foot"]) / 16.0 * s
    for (cx, cy, cz) in m["lights"]:
        dx, dz = decor.turnf((cx - 8.0) / 16.0 * s, (cz - 8.0) / 16.0 * s, yaw)
        lx = int(math.floor(e["x"] + dx))
        ly = int(math.floor(e["y"] + (cy - m["foot"]) / 16.0 * s + raised))
        lz = int(math.floor(e["z"] + dz))
        for (ax, ay, az) in ((0, 0, 0), (0, 1, 0), (0, -1, 0), (1, 0, 0), (-1, 0, 0), (0, 0, 1), (0, 0, -1)):
            if free(w, lx + ax, ly + ay, lz + az):
                w.set(lx + ax, ly + ay, lz + az, "light[level=%d]" % level)
                e.setdefault("light", [lx + ax, ly + ay, lz + az])          # the lamp's light block (its first)
                break


def body(w, x, y, z, cells, yaw=0.0):
    """Barriers in the cells a big prop fills ((right, up, front) of its foot cell)."""
    for (r, up, f) in cells:
        dx, dz = decor.turn(r, f, yaw)
        if free(w, x + dx, y + up, z + dz) and w.name(x + dx, y + up, z + dz) != "light":
            w.set(x + dx, y + up, z + dz, "barrier")


def post(w, x, y, z, high=2):
    """A chain hidden in a post: the thin thing one bumps into."""
    for k in range(high):
        if free(w, x, y + k, z) and w.name(x, y + k, z) != "light":
            w.set(x, y + k, z, "chain[axis=y]")


def floor_seat(w, x, y, z, also=(), drop=8):
    """The cell a standing thing stands in and how far its foot lies over (or under) that cell's floor: up out of
    a block, down to the ground, half a block lower on a slab. None where there is no room."""
    up = 0.0
    if not free(w, x, y, z, also):
        if w.inside(x, y, z) and _low_half(w.get(x, y, z)):
            return y, 0.5
        for dy in (1, 2):
            if free(w, x, y + dy, z, also):
                y += dy
                break
        else:
            return None
    k = 0
    while k < drop and free(w, x, y - 1, z, also) and w.name(x, y - 1, z) not in also:
        y -= 1
        k += 1
    if w.inside(x, y - 1, z) and (w.name(x, y - 1, z) in WET_FLOORS or w.name(x, y - 1, z) == "barrier"):
        # (round islewalk) no thing stands on the water's face (the boats float by their own rule), nor on another
        # thing's post (a signpost stood on a street lamp's hitbox, two blocks up)
        return None
    if w.inside(x, y - 1, z) and _low_half(w.get(x, y - 1, z)) and w.name(x, y - 1, z).endswith("_slab"):
        up = -0.5
    return y, up


def near_seat(w, x, y, z, also=(), reach=2):
    """floor_seat, and where a rock or a post has taken the whole place since, the nearest cell beside it with a
    floor and two cells of air: (x, y, z, up) or None."""
    seat = floor_seat(w, x, y, z, also)
    if seat is not None:
        return x, seat[0], z, seat[1]
    best = None
    for ax in range(-reach, reach + 1):
        for az in range(-reach, reach + 1):
            for ay in (0, 1, -1):
                cx, cy, cz = x + ax, y + ay, z + az
                if free(w, cx, cy, cz, also) and free(w, cx, cy + 1, cz) and solid(w, cx, cy - 1, cz):
                    d = (ax * ax + az * az + ay * ay, abs(ax) + abs(az), ax, az)
                    if best is None or d < best[0]:
                        best = (d, cx, cy, cz)
                    break
    if best is None:
        return None
    _, cx, cy, cz = best
    low = w.name(cx, cy - 1, cz).endswith("_slab") and "type=bottom" in w.get(cx, cy - 1, cz)
    return cx, cy, cz, (-0.5 if low else 0.0)


def wall_seat(w, x, y, z, face, reach=3):
    """The air cell before a wall for a thing that hangs on it, looking along `face`, and how far the wall's face
    lies behind that cell. None where no wall is near."""
    dx, dz = DIRS[face]
    for k in range(1, 4):                                                 # the note may lie in the wall itself
        if free(w, x, y, z):
            break
        x, z = x + dx, z + dz
    if not free(w, x, y, z):
        return None
    for k in range(1, reach + 1):
        if solid(w, x - dx * k, y, z - dz * k):
            x, z = x - dx * (k - 1), z - dz * (k - 1)
            return x, y, z, _thin(w.name(x - dx, y, z - dz))
        if not free(w, x - dx * k, y, z - dz * k):
            break
    return None


def on_wall(w, name, x, y, z, face, scale=1.0, up=0.0, behind=0.0, src=None, hang_top=None):
    """A wall prop (its wall at the model's z = 0) in the cell (x, y, z) before the wall. Scaled, its back stays on
    the wall; hang_top (px): its top stays at the cell's top."""
    dx, dz = DIRS[face]
    out = 0.5 * (scale - 1.0) - behind
    if hang_top is not None:
        up += hang_top / 16.0 * (1.0 - scale)
    return put(w, name, x + 0.5 + dx * out, y, z + 0.5 + dz * out, yaw=yaw_of(face), scale=scale, up=up, src=src)


# ---------------------------------------------------------------------------------------------------- lamps
PEDESTAL = ("_wall", "_fence", "_slab", "_log", "_wood", "chiseled_stone_bricks", "chiseled_tuff_bricks")


def _road_side(g, x, z, reach=5):
    """The compass word of the nearest road cell (the way a lamp's arm reaches), or None."""
    best = None
    for r in range(1, reach + 1):
        for d, (dx, dz) in DIRS.items():
            ix, iz = x + dx * r - P.X0, z + dz * r - P.Z0
            if 0 <= iz < g.h2.shape[0] and 0 <= ix < g.h2.shape[1] and g.h2[iz, ix] >= 0:
                return d
    return best


def lamp(w, g, l):
    """One lamp mark's lamp: the family of the place, the kind of the mark. The entry, or None without a wall."""
    x, y, z, kind, back = l["x"], l["y"], l["z"], l.get("kind") or "wall", l.get("back")
    fam = l.get("family") or family(g, x, y, z)                         # the roads' lamps: the town's posts
    if kind == "hang":
        if not free(w, x, y, z) or free(w, x, y + 1, z):
            return None
        up = 0.5 if (w.name(x, y + 1, z).endswith("_slab") and "type=top" in w.get(x, y + 1, z)) else 0.0
        e = put(w, HANG[fam], x + 0.5, y, z + 0.5, up=up, src="lamp")
        w.set(x, y, z, "light[level=15]")
        e["light"] = [x, y, z]
        return e
    if kind == "post":
        if not free(w, x, y, z) or free(w, x, y - 1, z):
            return None
        below = w.name(x, y - 1, z)
        tall = TALL.get(fam)
        e = None
        if tall and not below.endswith(PEDESTAL) and all(free(w, x, y + k, z) for k in range(4)):
            name, s, armed = tall
            yaw = 0.0
            ok = True
            if armed:
                side = _road_side(g, x, z) or "south"
                ok = False
                for d in (side, kit.RIGHT[side], kit.LEFT[side], OPP[side]):
                    ax, az = DIRS[d]
                    if free(w, x + ax, y + 1, z + az) and free(w, x + ax, y + 2, z + az):
                        yaw = decor.yaw_toward(ax, az, "right")
                        ok = True
                        break
            if ok:
                e = put(w, name, x + 0.5, y, z + 0.5, yaw=yaw, scale=s, src="lamp")
                post(w, x, y, z)
                glow(w, e)
        if e is None:
            up = -0.5 if (below.endswith("_slab") and "type=bottom" in w.get(x, y - 1, z)) else 0.0
            e = put(w, LOW[fam], x + 0.5, y, z + 0.5, up=up, src="lamp")
            w.set(x, y, z, "light[level=15]")
            e["light"] = [x, y, z]
        return e
    if back is None or not free(w, x, y, z) or not solid(w, x + DIRS[back][0], y, z + DIRS[back][1]):
        return None
    e = on_wall(w, WALL[fam], x, y, z, OPP[back], behind=_thin(w.name(x + DIRS[back][0], y, z + DIRS[back][1])),
                src="lamp")
    w.set(x, y, z, "light[level=15]")
    e["light"] = [x, y, z]
    return e


def lamps(w, g, rules, log=print):
    """Every lamp mark gets its lamp. One that would stand in an NPC's talk room or on a road moves aside (the
    mark moves with it)."""
    count, lost, moved = {}, [], 0
    for l in getattr(w, "lamps", []):
        if not w.inside(l["x"], l["y"], l["z"]):
            continue
        wall = (l.get("kind") or "wall") == "wall"
        first = None
        # (round islewalk) a room's own lamp (interiors.py) may hang where the mark wants its lamp: one lamp there
        probe = Dry(w)
        e0 = lamp(probe, g, l)
        twin = rules.on_another(e0) if e0 is not None else None
        if twin is not None and "lamp" in twin["kind"]:
            if twin.get("light"):
                l["light"] = list(twin["light"])
            count[twin["kind"]] = count.get(twin["kind"], 0) + 1
            continue
        for c in shifts(dict(l, face=OPP[l["back"]]) if wall and l.get("back") else l, wall=wall):
            dry = Dry(w)
            e = lamp(dry, g, c)
            if e is None:
                if c is l or first is None and "face" in c and c["x"] == l["x"] and c["y"] == l["y"] and c["z"] == l["z"]:
                    break                                               # the mark itself holds no lamp: lost
                continue
            if first is None:
                first = dry
            if rules.broken(dry) is None:
                if (c["x"], c["y"], c["z"]) != (l["x"], l["y"], l["z"]):
                    l["moved"] = [l["x"], l["y"], l["z"]]
                    l["x"], l["y"], l["z"] = c["x"], c["y"], c["z"]
                    moved += 1
                first = dry
                break
        if first is None:
            lost.append((l["x"], l["y"], l["z"]))
            continue
        first.commit()
        k = first.props[0]["kind"]
        count[k] = count.get(k, 0) + 1
        if first.props[0].get("light"):                                 # where the lamp's light is (LampAccess)
            l["light"] = list(first.props[0]["light"])
    log("lamps: " + ", ".join("%s %d" % kv for kv in sorted(count.items())) + "; %d moved out of a talk room or "
        "off a road" % moved + ("; no wall behind %s" % lost if lost else ""))
    return lost


# ---------------------------------------------------------------------------------------------------- signposts
DEST = {
    "Lullvane": ("lullvane", (19, -160)), "Southridge": ("southridge", (40, 100)),
    "The Borderlands": ("borderlands", (162, 4)), "Mount Skyreach": ("skyreach", (-262, -104)),
    "Clucksworth": ("clucksworth", (-200, 100)), "The Tarn": ("tarn", (-206, -222)),
    "Farmer's Leap": ("leap_farmer", (-299, 257)), "Miner's Leap": ("leap_miner", (40, 262)),
    "Angler's Leap": ("leap_angler", (-204, -469)), "Forager's Leap": ("leap_forager", (346, -211)),
    "Gullrest": ("gullrest", (-98, -372)), "Whisperwood": ("whisperwood", (-246, -352)),
    "Whisper Cape": ("cape", (-312, -424)), "Moss's Glade": ("glade", (-290, -311)),
    "Mirror Mere": ("mere", (252, -132)), "Bloomfield": ("bloomfield", (196, -340)),
    "Eastwood": ("eastwood", (215, -195)), "The Greenwell": ("greenwell", (-336, 58)),
    "Heronmere": ("sedge", (-211, 227)), "The Colosseum": ("colosseum", (60, 196)),
    "mine": ("southridge", (92, 122)), "leap": None, "lullvane": ("lullvane", (19, -160)),
    "mill": ("mill", (-232, 106)),
    # the city's lettered boards (ways.py): the Deepgate under the Scholars' Hall, the harbour, the Colosseum's foot
    "The Deepgate": ("deepgate", (56, -146)), "Anker Harbour": ("anker", (32, -290)),
}


def _routes(g, jx, jz, targets):
    """The way each target lies from a junction: along the roads where they lead there, else as the crow flies."""
    import numpy as np
    from collections import deque
    road = g.h2 >= 0
    sz, sx = road.shape

    def nearest(x, z, reach):
        ix, iz = x - P.X0, z - P.Z0
        best = None
        for r in range(0, reach + 1):
            z0, z1, x0, x1 = max(0, iz - r), min(sz, iz + r + 1), max(0, ix - r), min(sx, ix + r + 1)
            zz, xx = np.nonzero(road[z0:z1, x0:x1])
            if len(zz):
                d = (zz + z0 - iz) ** 2 + (xx + x0 - ix) ** 2
                k = int(d.argmin())
                best = (int(xx[k] + x0), int(zz[k] + z0))
                break
        return best
    start = nearest(jx, jz, 8)
    out = {}
    parent = {}
    if start is not None:
        parent[start] = None
        q = deque([start])
        while q:
            cx, cz = q.popleft()
            for ax in (-1, 0, 1):
                for az in (-1, 0, 1):
                    n = (cx + ax, cz + az)
                    if (ax or az) and 0 <= n[0] < sx and 0 <= n[1] < sz and road[n[1], n[0]] and n not in parent:
                        parent[n] = (cx, cz)
                        q.append(n)
    for key, (tx, tz) in targets.items():
        d = None
        end = nearest(tx, tz, 30)
        if end is not None and end in parent:
            path = [end]
            while parent[path[-1]] is not None:
                path.append(parent[path[-1]])
            path.reverse()
            if len(path) > 4:
                px, pz = path[min(len(path) - 1, 12)]
                d = (px - start[0], pz - start[1])
        if d is None or (d[0] == 0 and d[1] == 0):
            d = (tx - jx, tz - jz)
        n = math.hypot(*d)
        out[key] = (d[0] / n, d[1] / n)
    return out


def signpost(w, g, n, log):
    x, y, z = n["x"], n["y"], n["z"]
    seat = floor_seat(w, x, y, z)
    if seat is None:
        return 0
    y = seat[0]
    if "arms" in n:
        names, (jx, jz) = n["arms"], n["junction"]
    else:
        names, (jx, jz) = n["text"].split("|"), (x, z)
    targets = {}
    for nm in names:
        d = DEST.get(nm)
        if d is None and nm == "leap":                                    # the Leap of the district the post is in
            pads = [("leap_miner", (40, 262)), ("leap_farmer", (-299, 257))]
            d = min(pads, key=lambda t: math.hypot(t[1][0] - x, t[1][1] - z))
        targets[nm] = d
    toward = n.get("toward") or {}                                        # the city's posts: where each arm leads
    ways = _routes(g, jx, jz, {nm: d[1] for nm, d in targets.items() if nm not in toward})
    for nm, (tx, tz) in toward.items():
        dx, dz = tx - x, tz - z
        r = math.hypot(dx, dz) or 1.0
        ways[nm] = (dx / r, dz / r)
    s = 1.15
    put(w, "signpost", x + 0.5, y, z + 0.5, scale=s, src="signpost")
    post(w, x, y, z)
    for nm, h in zip(names, decor.BOARD_HEIGHTS):
        dx, dz = ways[nm]
        yaw = round(decor.yaw_toward(dx, dz, "right") / 15.0) * 15.0
        board = "board_" + targets[nm][0]
        if n.get("lettered") and "board_skill_" + targets[nm][0] in decor.WORLD:
            board = "board_skill_" + targets[nm][0]
        put(w, board, x + 0.5, y, z + 0.5, yaw=yaw, scale=s, up=(h + 16.0) / 16.0 * s, src="signpost")
    return 1


# ---------------------------------------------------------------------------------------------------- the table
# key: (model, scale, how) for the plain cases. how:
#   floor  stands on the floor looking along `face` (no face: its own turn from the place, in steps of 22.5)
#   grid   the same, but without a face it stands square to the grid
#   wall   hangs on the wall behind it
# body: barrier cells (right, up, front); extra: post (a chain), glow (a light), seat
SIMPLE = {
    # the town
    "noticeboard": ("notice_board", 1.0, "floor", dict(body=((0, 0, 0),))),
    "oddsboard": ("odds_board", 1.1, "floor", {}),
    "registrydesk": ("desk", 1.1, "floor", dict(body=((0, 0, 0),))),
    "tallydesk": ("desk", 1.1, "floor", dict(body=((0, 0, 0),))),
    "writingdesk": ("desk", 1.0, "floor", dict(body=((0, 0, 0),))),
    "crystaldesk": ("crystal_desk", 1.1, "floor", dict(body=((0, 0, 0),))),
    "fishtable": ("table_fish", 1.0, "grid", dict(body=((0, 0, 0),))),
    "sorttable": ("table_sort", 1.0, "floor", dict(body=((0, 0, 0),))),
    "assaybench": ("table_assay", 1.0, "grid", dict(body=((0, 0, 0),))),
    "maptable": ("table_map", 1.0, "floor", dict(body=((0, 0, 0),))),
    "honeytable": ("table_honey", 1.0, "floor", dict(body=((0, 0, 0),))),
    "hookbench": ("table_hook", 1.0, "floor", dict(body=((0, 0, 0),))),
    "workbench": ("table_work", 1.0, "grid", dict(body=((0, 0, 0),))),
    "easel": ("easel", 1.15, "floor", {}),
    "paintbox": ("paint_box", 1.0, "floor", {}),
    "nest": ("nest", 1.0, "floor", {}),
    "fencecrates": ("cargo", 1.1, "floor", dict(body=((0, 0, 0),))),
    "crate": ("farm_crates", 1.2, "floor", dict(body=((0, 0, 0),))),
    "sacks": ("sacks", 1.15, "floor", dict(body=((0, 0, 0),))),
    "finial": ("finial", 1.4, "grid", {}),
    "rollstand": ("roll_stand", 1.1, "floor", {}),
    "weaponrack": ("weapon_rack", 1.0, "floor", {}),
    "sphererack": ("sphere_rack", 1.1, "floor", dict(body=((0, 0, 0),))),
    "perch": ("pet_perch", 1.2, "floor", {}),
    # the harbour and the shore
    "netrack": ("net_rack", 1.15, "floor", {}),
    "fishrack": ("fish_rack", 1.1, "floor", {}),
    # the mine
    "oreheap": ("ore_heap", 1.25, "floor", dict(body=((0, 0, 0),))),
    "scale": ("scale", 1.0, "floor", dict(body=((0, 0, 0), (0, 1, 0)))),
    "winch": ("winch", 1.2, "floor", dict(body=((0, 0, 0),))),
    "theodolite": ("theodolite", 1.1, "floor", dict(post=1)),
    "barrow": ("wheelbarrow", 1.1, "floor", {}),
    "orebin": ("ore_bin", 1.1, "floor", dict(body=((0, 0, 0),))),
    "railbuffer": ("rail_buffer", 1.0, "floor", {}),
    "rockdrill": ("rock_drill", 1.1, "floor", dict(body=((0, 0, 0),))),
    "cribtable": ("mine_crib", 1.0, "floor", dict(body=((0, 0, 0), (-1, 0, 0)))),
    "coats": ("mine_coats", 1.0, "wall", {}),
    "pump": ("mine_pump", 1.0, "floor", dict(body=((0, 0, 0),))),
    "dangerboard": ("mine_board_danger", 1.0, "floor", {}),
    # the farms
    "haystack": ("hay_rick", 0.85, "floor", dict(body=((0, 0, 0), (0, 1, 0)))),
    "dungheap": ("dung_heap", 1.3, "floor", {}),
    "coop": ("coop", 1.25, "floor", dict(body=((0, 0, 0),))),
    "kennel": ("kennel", 1.2, "floor", dict(body=((0, 0, 0),))),
    "birdcage": ("bird_cage", 1.0, "floor", dict(post=1)),
    "birdbath": ("bird_bath", 1.1, "grid", dict(body=((0, 0, 0),))),
    "birdhouse": ("bird_house", 1.2, "floor", dict(post=1)),
    "petperch": ("pet_perch", 1.1, "floor", {}),
    "millstone": ("millstone", 1.2, "floor", dict(body=((0, 0, 0),))),
    "hive": ("bee_skep", 1.0, "floor", dict(body=((0, 0, 0),))),
    # the timber yard and the woods
    "sawdust": ("sawdust_heap", 1.2, "floor", {}),
    "sawframe": ("saw_frame", 1.5, "floor", dict(body=((0, 0, 0), (0, 1, 0)))),
    "logcarriage": ("log_carriage", 1.3, "floor", dict(body=((0, 0, -1), (0, 0, 0), (0, 0, 1)))),
    "canthook": ("cant_hook", 1.1, "floor", {}),
    "logcrane": ("log_crane", 1.5, "floor", dict(body=((0, 0, 0), (0, 1, 0)))),
    "grindstone": ("grindstone", 1.1, "floor", dict(body=((0, 0, 0),))),
    "choppingblock": ("chopping_block", 1.1, "floor", {}),
    "axeblock": ("chopping_block", 1.1, "floor", {}),
    "woodpile": ("wood_pile", 1.1, "floor", dict(body=((0, 0, 0),))),
    "tallypost": ("tally_post", 1.3, "floor", dict(post=1)),
    "mushroombaskets": ("baskets", 1.1, "floor", {}),
    "baskets": ("baskets", 1.0, "floor", {}),
    "foragerpack": ("pack", 1.0, "floor", {}),
    "bookstack": ("book_stack", 1.0, "floor", {}),
    "meadbarrels": ("barrels", 1.3, "floor", dict(body=((0, 0, 0),))),
    # the Watch, the waste
    "bunks": ("bunks", 1.15, "floor", dict(body=((0, 0, 0), (0, 1, 0)))),
    "armsrack": ("weapon_rack", 1.0, "floor", {}),
    "bedroll": ("bedroll", 1.1, "floor", {}),
    "coldfire": ("cold_fire", 1.1, "floor", {}),
    "hitchrail": ("hitch_rail", 1.2, "floor", dict(post=1)),
    "helmet": ("lost_helmet", 1.0, "floor", {}),
    "shieldheap": ("shield_heap", 1.2, "floor", {}),
    "dummy": ("dummy", 1.15, "floor", dict(post=2)),
    "fieldforge": ("field_forge", 1.2, "floor", dict(body=((0, 0, 0),))),
    "coalheap": ("coal_heap", 1.1, "floor", {}),
    "barricade": ("barricade", 1.2, "floor", dict(body=((-1, 0, 0), (0, 0, 0), (1, 0, 0)))),
    "lances": ("lances", 1.2, "floor", {}),
    "stakes": ("stakes", 1.2, "floor", dict(body=((0, 0, 0),))),
    "lampstump": ("lamp_stump", 1.2, "floor", {}),
    "deadlamp": ("dead_lamp", 1.2, "floor", dict(post=2)),
    "ossuary": ("bones", 1.3, "floor", dict(body=((0, 0, 0),))),
    "offering": ("offering_bowl", 1.0, "floor", {}),
    "offeringbowl": ("offering_bowl", 1.1, "floor", {}),
    "bucket": ("bucket", 1.0, "floor", {}),
    # the wilds
    "trollbones": ("troll_bones", 1.4, "floor", {}),
    "tollbox": ("toll_box", 1.1, "floor", dict(post=1)),
    "tollbar": ("toll_bar", 1.3, "floor", {}),          # spans the path at the Tarn Bridge's head (wilds.toll)
    "roadtools": ("road_tools", 1.1, "floor", {}),
    "eeltraps": ("eel_trap", 1.1, "floor", {}),
    "scarecrow": ("scarecrow", 1.0, "floor", {}),
    "antlers": ("antlers", 1.3, "wall", {}),
    "pickrack": ("tool_rack", 1.0, "wall", dict(glow=12)),
    # the life of the streets (streetlife.py)
    "tubtree": ("tub_tree", 1.15, "floor", dict(body=((0, 0, 0), (0, 1, 0)))),
    "tubbush": ("tub_bush", 1.0, "floor", dict(body=((0, 0, 0),))),
    "trough": ("flower_trough", 1.0, "floor", dict(body=((0, 0, 0),))),
    # 2026-12-17, Lullvane: flowers by a door ("trough" itself is the water trough, Placer.trough), and the goods
    # a shop sets out that say its trade (capital_props.py)
    "flowerbox": ("flower_trough", 1.0, "floor", dict(body=((0, 0, 0),))),
    "longclock": ("ware_clock", 1.0, "floor", dict(body=((0, 0, 0), (0, 1, 0)))),
    "dressform": ("ware_dressform", 1.0, "floor", dict(body=((0, 0, 0),))),
    "bootbench": ("ware_boots", 1.0, "floor", dict(body=((0, 0, 0),))),
    "jewelcase": ("ware_jewels", 1.0, "floor", dict(body=((0, 0, 0),))),
    "meatrack": ("ware_meat", 1.0, "floor", dict(body=((0, 0, 0), (0, 1, 0)))),
    "cask": ("cask", 1.0, "floor", dict(body=((0, 0, 0),))),
    "case": ("case", 1.0, "floor", dict(body=((0, 0, 0),))),
    "pots": ("pots", 1.0, "floor", {}),
    "barrels": ("barrels", 1.1, "floor", dict(body=((0, 0, 0), (1, 0, 0)))),
    "crates": ("cargo", 1.05, "floor", dict(body=((0, 0, 0), (1, 0, 0)))),
    "ropecoil": ("rope_coil", 1.1, "floor", {}),
    # the harbour's boats ashore, its yards' work, the market stalls' wares (2026-12-17)
    "beachedboat": ("boat_beached", 1.5, "floor", dict(body=((0, 0, -1), (0, 0, 0), (0, 0, 1)))),
    "trestleboat": ("boat_trestles", 1.4, "floor", dict(body=((0, 0, -1), (0, 0, 0), (0, 0, 1)))),
    "netpoles": ("net_poles", 1.0, "floor", {}),
    "sailspread": ("sail_spread", 1.3, "floor", {}),
    "cooperwork": ("cooper_work", 1.1, "floor", dict(body=((0, 0, 0),))),
    "ropejack": ("rope_jack", 1.0, "floor", dict(body=((0, 0, 0),))),
    "ropestake": ("rope_stake", 1.0, "floor", {}),
    "breadwares": ("wares_bread", 1.0, "floor", dict(body=((0, 0, 0),))),
    "brinewares": ("wares_brine", 1.0, "floor", dict(body=((0, 0, 0),))),
    "tackwares": ("wares_tack", 1.0, "floor", dict(body=((0, 0, 0),))),
    "aletable": ("ale_table", 1.0, "floor", dict(body=((0, 0, 0),))),
    "oarrack": ("oar_rack", 1.0, "wall", {}),
    # Lucky Vince's (civic.dress_casino, round islewalk)
    "marquee": ("casino_marquee", 1.0, "wall", dict(glow=12)),
    "casinolamp": ("casino_lamp", 1.0, "floor", dict(glow=15, post=2)),
    "velvet": ("velvet_post", 1.0, "floor", {}),       # its post one cell back, its rope to the cell before it
    "planter": ("casino_planter", 1.0, "floor", dict(body=((0, 0, 0),))),
    "sconce": ("gold_sconce", 1.0, "wall", dict(glow=11)),
    "casinobanner": ("casino_banner", 1.0, "wall", {}),
}
# boats on the water: (model, scale, her waterline in the model's px). The note is the cell over the water at her
# middle; "face" is where her bow points, "turn" a few degrees more.
AFLOAT = {"mooredboat": ("boat_moored", 1.5, 3.0), "lighter": ("lighter", 2.2, 3.0)}

STANDING = {"pickrack": ("road_tools", 1.1)}

TRADES = {"The Gilded Ladle": "ladle", "Harbourmaster": "harbour", "The Tarred Gull": "gull",
          "eastwood timber": "timber"}
LEAP_NAME = {"Miner's Leap": "leap_miner", "Farmer's Leap": "leap_farmer", "Angler's Leap": "leap_angler",
             "Forager's Leap": "leap_forager"}
BRIDGE_NAME = {"Bellwater Bridge": "bridge_bellwater", "Sawyer's Bridge": "bridge_sawyer",
               "Millrace Bridge": "bridge_millrace", "Eastbrook Footbridge": "bridge_eastbrook",
               "Tarn Bridge": "bridge_tarn", "Miller's Bridge": "bridge_miller"}
STALLS = ("stall_bakery", "stall_fish", "stall_cloth", "stall_produce", "stall_cloth", "stall_bakery")
FAR = 3.0                                           # the view range of what one sees from afar (the default is 1.5)
WIND = (0.94, 0.34)                                 # the way every pennant streams: the sea wind, out of the west


class Placer:
    def __init__(self, w, g, log, rules=None):
        self.w, self.g, self.log, self.rules = w, g, log, rules
        self.moved, self.crowded = [], []
        self.dropped = 0
        self.count = {}
        self.missed = []                                                 # (key, x, y, z, why)
        self.skipped = []

    def done(self, key, n=1):
        self.count[key] = self.count.get(key, 0) + n

    def miss(self, n, why):
        self.missed.append((n["key"], n["x"], n["y"], n["z"], why))

    def skip(self, n, why):
        """A note that rightly gets nothing (one of a row whose place was built over)."""
        self.skipped.append((n["key"], n["x"], n["y"], n["z"], why))

    # ------------------------------------------------------------------------------------------ the plain cases
    def simple(self, n, name, scale, how, extra):
        w = self.w
        x, y, z = n["x"], n["y"], n["z"]
        face = n.get("face") or n.get("facing")
        if how == "wall":
            if face is None:                                              # whichever wall it stands against
                face = next((d for d in kit.FACES if solid(w, x - DIRS[d][0], y, z - DIRS[d][1])), "south")
            seat = wall_seat(w, x, y, z, face)
            if seat is None:
                if n["key"] in STANDING:                                  # no wall near: its standing cousin
                    return self.simple(n, STANDING[n["key"]][0], STANDING[n["key"]][1], "floor", {})
                return self.miss(n, "no wall")
            x, y, z, behind = seat
            e = on_wall(w, name, x, y, z, face, scale=scale, behind=behind, src=n["key"])
        else:
            seat = near_seat(w, x, y, z, also=CROPS if n["key"] == "scarecrow" else ())
            if seat is None:
                return self.miss(n, "no room")
            x, y, z, up = seat
            if face:
                yaw = yaw_of(face)
            elif how == "grid":
                yaw = 0.0
            else:
                yaw = round(rnd(x, y, z, 7) * 16) * 22.5
            e = put(w, name, x + 0.5, y, z + 0.5, yaw=yaw, scale=scale, up=up, src=n["key"])
            if extra.get("body"):
                body(w, x, y, z, extra["body"], e["yaw"] if face or how == "grid" else 0.0)
            if extra.get("post"):
                post(w, x, y, z, extra["post"])
        if extra.get("glow"):
            glow(w, e, extra["glow"])
        self.done(n["key"])
        return e

    def secret(self, n):
        """The Hollow's things (secret.py, round islewalk): each stands where the generator measured it, at its
        model's own scale (secret_props.SHAPES); barriers in the cells a free-standing one fills, light blocks where
        one glows. A copy moved aside by settle() keeps the shift."""
        w = self.w
        dx, dy, dz = n["x"] - n["ox"], n["y"] - n["oy"], n["z"] - n["oz"]
        e = put(w, n["model"], n["fx"] + dx, n["y"], n["fz"] + dz, yaw=n.get("yaw", 0.0), scale=n["scale"],
                up=n.get("up", 0.0), src="secret_flush" if n.get("flush") else "secret")
        for (bx, by, bz) in n.get("body", ()):
            c = (bx + dx, by + dy, bz + dz)
            if free(w, *c) and w.name(*c) != "light":
                w.set(c[0], c[1], c[2], "barrier")
        if n.get("glow"):
            glow(w, e, n["glow"])
        self.done("secret")
        return e

    # ------------------------------------------------------------------------------------------ the others
    def bench(self, n):
        w = self.w
        x, y, z = n["x"], n["y"], n["z"]
        face = n.get("face") or n.get("facing") or "south"
        seat = near_seat(w, x, y, z)
        if seat is None:
            return self.miss(n, "no room")
        x, y, z, up = seat
        if n["key"] == "treebench":
            for d, (dx, dz) in DIRS.items():
                if w.name(x + dx, y, z + dz).endswith(("_log", "_wood")):
                    face = OPP[d]
        name = {"stonebench": "stone_bench", "treebench": "farm_bench"}.get(n["key"]) or BENCH[family(self.g, x, y, z)]
        e = put(w, name, x + 0.5 + n.get("dx", 0.0), y, z + 0.5 + n.get("dz", 0.0), yaw=yaw_of(face), scale=1.0, up=up,
                src=n["key"])
        decor.seat(w, e)
        self.done(n["key"])

    def stall(self, n):
        w = self.w
        x, y, z = n["x"], n["y"], n["z"]
        kind = n.get("kind") or {"trader": "stall_produce", "gear_trader": "stall_gear"}.get(n.get("npc")) \
            or STALLS[n["n"] % len(STALLS)]
        if kind not in decor.KINDS:                                       # a stall of the world family (capital_props:
            e = put(w, kind, x + 0.5, y, z + 0.5, yaw=yaw_of(n["facing"]), src="stall")   # honey, flowers)
            glow(w, e, 13)
            body(w, x, y, z, decor.STALL_BODY, e["yaw"])
        else:
            e = decor.add(w, kind, x, y, z, yaw=yaw_of(n["facing"]))
        e["src"] = "stall"
        self.done("stall")

    def isle_prop(self, n, kind):
        w = self.w
        seat = floor_seat(w, n["x"], n["y"], n["z"])
        if seat is None:
            return self.miss(n, "no room")
        face = n.get("face") or n.get("facing")
        e = decor.add(w, kind, n["x"], seat[0], n["z"], yaw=yaw_of(face) if face else 0.0,
                      scale=float(n.get("scale", 1.0)))
        if n.get("scale", 1.0) > 1.5:
            e["view"] = FAR
        e["src"] = n["key"]
        self.done(n["key"])

    def banner(self, n):
        w = self.w
        if n.get("kind") == "long":
            name, s = "banner_arena", 2.0
        elif n.get("kind") == "tall":
            name, s = "banner_" + (n.get("text") or "town"), 2.2
        else:
            name, s = "banner_" + (n.get("isle") or n.get("text") or "town"), 1.0
        seat = wall_seat(w, n["x"], n["y"], n["z"], n["face"])
        if seat is None:
            if self.slanting(n, name, s):
                return self.done("banner")
            return self.miss(n, "no wall")
        x, y, z, behind = seat
        e = on_wall(w, name, x, y, z, n["face"], scale=s, behind=behind, src="banner", hang_top=15.4)
        if s > 1.5:
            e["view"] = FAR
        self.done("banner")

    def slanting(self, n, name, s, wide=0.8):
        """A banner on a wall that runs slantwise over the grid (the Colosseum's corners): the cloth hangs in the
        plane that touches the steps' outer corners, looking away from the house's middle."""
        w = self.w
        x, y, z = n["x"], n["y"], n["z"]
        if free(w, x, y, z):
            return False
        cx, cz = P.COLOSSEUM[0], P.COLOSSEUM[1]
        nx, nz = (1 if x > cx else -1) * math.sqrt(0.5), (1 if z > cz else -1) * math.sqrt(0.5)
        tx, tz = -nz, nx
        half = wide * s / 2.0
        d = 0.0
        while d < 4.0:
            px, pz = x + 0.5 + nx * d, z + 0.5 + nz * d
            if all(free(w, int(math.floor(px + tx * t + nx * e)), y - k, int(math.floor(pz + tz * t + nz * e)))
                   for t in (-half, -half / 2, 0.0, half / 2, half) for k in (0, 1) for e in (0.0, 0.06)):
                break
            d += 0.02
        else:
            return False
        out = d + 0.5 * s + 0.01
        e = put(w, name, x + 0.5 + nx * out, y, z + 0.5 + nz * out, yaw=decor.yaw_toward(nx, nz, "front"), scale=s,
                up=15.4 / 16.0 * (1.0 - s), src="banner")
        e["view"] = FAR
        return True

    def pennant(self, n):
        w = self.w
        x, y, z = n["x"], n["y"], n["z"]
        while w.inside(x, y, z) and not free(w, x, y, z):                 # up to the mast's head
            y += 1
        s = 1.7 if n.get("kind") == "great" else 1.2
        name = "pennant_town" if n["key"] == "flag" else "pennant_arena"
        e = put(w, name, x + 0.5, y, z + 0.5, yaw=decor.yaw_toward(WIND[0], WIND[1], "right"), scale=s, src=n["key"])
        e["view"] = FAR
        self.done(n["key"])

    def awning(self, n):
        """A shop's awning: three cells wide over a window, its rod on the wall."""
        w = self.w
        if n.get("hung"):                                                 # from the beam of the storey over it
            x, y, z, behind = n["x"], n["y"], n["z"], 0.0
            if not free(w, x, y, z):
                return self.miss(n, "no room")
        else:
            seat = wall_seat(w, n["x"], n["y"], n["z"], n["face"], reach=1)
            if seat is None:
                return self.miss(n, "no wall")
            x, y, z, behind = seat
        rx, rz = decor.turn(1, 0, yaw_of(n["face"]))
        if not all(free(w, x + rx * k, y, z + rz * k) for k in (-1, 1)):
            return self.miss(n, "no room")
        on_wall(w, "awning_" + n.get("cloth", "red"), x, y, z, n["face"], behind=behind, src="awning")
        self.done("awning")

    def line(self, n, name):
        """A line across a street (pennants, washing): one model, stretched to the street's width, its ends on the
        two walls just under the cell's top."""
        w = self.w
        span = n["span"]
        s = span / 3.0
        if n["axis"] == "x":
            fx, fz, yaw = n["x"] + span / 2.0, n["z"] + 0.5, 0.0
        else:
            fx, fz, yaw = n["x"] + 0.5, n["z"] + span / 2.0, 90.0
        e = put(w, name, fx, n["y"], fz, yaw=yaw, scale=s, up=0.84 - 14.0 / 16.0 * s, src=n["key"])
        e["view"] = 2.0
        self.done(n["key"])

    def banner_pole(self, n):
        w = self.w
        x, y, z = n["x"], n["y"], n["z"]
        seat = floor_seat(w, x, y, z, drop=10)
        if seat is None:
            return self.miss(n, "no room")
        y, up = seat
        if n.get("text") == "town":
            e = put(w, "banner_pole_town", x + 0.5, y, z + 0.5, yaw=yaw_of(n.get("face") or "south"), scale=1.5,
                    up=up, src="banner_pole")
            e["view"] = FAR
            post(w, x, y, z)
            return self.done("banner_pole")
        if n.get("text") == "watch":
            name = "banner_pole_watch"
            yaw = 90.0 if abs(x - P.WALL_X) < 14 and abs(z - P.WALL_Z) > 14 else 0.0
        else:
            name, yaw = "banner_pole_torn", round(rnd(x, y, z, 3) * 16) * 22.5
        e = put(w, name, x + 0.5, y, z + 0.5, yaw=yaw, scale=1.3, up=up, src="banner_pole")
        e["view"] = FAR
        post(w, x, y, z)
        self.done("banner_pole")

    def sign(self, n):
        w = self.w
        face = n.get("face") or n.get("facing")
        trade = TRADES.get(n["text"], n["text"])
        x, y, z = n["x"], n["y"], n["z"]
        if n.get("hang"):                                                 # under a gate's beam: its bracket along it
            while free(w, x, y + 1, z) and y < n["y"] + 3:
                y += 1
            yaw = yaw_of(kit.RIGHT[face])
            put(w, "sign_" + trade, x + 0.5, y, z + 0.5, yaw=yaw, scale=1.25, up=1.0 - 1.25, src="sign")
            return self.done("sign")
        seat = wall_seat(w, x, y, z, face)
        if seat is None:
            return self.miss(n, "no wall")
        x, y, z, behind = seat
        on_wall(w, "sign_" + trade, x, y, z, face, scale=1.25, behind=behind, src="sign", hang_top=16.0)
        self.done("sign")

    def crest(self, n):
        w = self.w
        seat = wall_seat(w, n["x"], n["y"], n["z"], n["face"])
        if seat is None:
            return self.miss(n, "no wall")
        x, y, z, behind = seat
        if n.get("text") in ("watch", "king"):
            name, s = "crest_" + n["text"], 2.0
        else:
            name, s = "crest_arena", (3.0 if n.get("kind") == "great" else 1.6)
        # scaled about its middle: the crest's middle stays in the middle of its cell
        e = on_wall(w, name, x, y, z, n["face"], scale=s, behind=behind, up=0.5 * (1.0 - s), src="crest")
        e["view"] = FAR
        self.done("crest")

    def shield(self, n):
        w = self.w
        seat = wall_seat(w, n["x"], n["y"], n["z"], n["face"])
        if seat is None:
            return self.miss(n, "no wall")
        x, y, z, behind = seat
        name = "wall_shield_" + ("red", "blue", "green")[(x + z) // 7 % 3]
        s = 1.6
        on_wall(w, name, x, y, z, n["face"], scale=s, behind=behind, up=0.5 * (1.0 - s), src="shield")
        self.done("shield")

    def statue(self, n):
        w = self.w
        x, y, z, face = n["x"], n["y"], n["z"], n["face"]
        dx, dz = DIRS[face]
        if not free(w, x, y, z) and free(w, x + dx, y, z + dz):
            x, z = x + dx, z + dz
        seat = floor_seat(w, x, y, z)
        if seat is None:
            return self.miss(n, "no room")
        y, up = seat
        yaw = yaw_of(face)
        if n.get("turn"):
            yaw = decor.yaw_toward(dx, 1 if z > P.COLOSSEUM[1] else -1, "front")
        e = put(w, "statue_warden", x + 0.5, y, z + 0.5, yaw=yaw, scale=1.45, up=up, src="statue")
        e["view"] = FAR
        body(w, x, y, z, ((0, 0, 0), (0, 1, 0), (0, 2, 0)))
        self.done("statue")

    def name(self, n, key, scale, hang=False):
        """A name cut in stone on the wall behind, or painted on a board under the beam above."""
        w = self.w
        x, y, z, face = n["x"], n["y"], n["z"], n.get("face") or "south"
        if hang:
            for k in range(0, 4):
                if solid(w, x, y + k + 1, z):
                    y += k
                    break
            else:
                return self.miss(n, "no beam")
            put(w, "name_" + key, x + 0.5, y, z + 0.5, yaw=yaw_of(face), scale=scale, up=1.0 - scale, src=n["key"])
            return self.done(n["key"])
        seat = wall_seat(w, x, y, z, face)
        if seat is None:
            return self.miss(n, "no wall")
        x, y, z, behind = seat
        on_wall(w, "name_" + key if key else "plaque", x, y, z, face, scale=scale, behind=behind,
                up=0.5 * (1.0 - scale), src=n["key"])
        self.done(n["key"])

    def bridgename(self, n):
        """On the parapet's inner face, where one walks."""
        w = self.w
        x, y, z = n["x"], n["y"], n["z"]
        if w.name(x, y - 1, z).endswith("_fence"):                        # a board on the rail, between two posts
            ax, az = (1, 0) if w.name(x + 1, y - 1, z).endswith("_fence") or w.name(x - 1, y - 1, z).endswith(
                "_fence") else (0, 1)
            posts = [k for k in range(-5, 6) if w.name(x + ax * k, y, z + az * k).endswith("_fence")]
            lo = max([k for k in posts if k <= 0], default=None)
            hi = min([k for k in posts if k > 0], default=None)
            if lo is None or hi is None or (lo == 0 and hi > 4):
                lo2 = max([k for k in posts if k < 0], default=None)
                if lo == 0 and lo2 is not None:
                    lo, hi = lo2, 0
            if lo is None or hi is None:
                mid, gap = 0.0, 3.0
            else:
                mid, gap = (lo + hi) / 2.0, hi - lo - 0.25
            s = min(1.5, (gap - 0.12) / 1.07)
            put(w, "name_" + BRIDGE_NAME[n["text"]], x + 0.5 + ax * mid, y, z + 0.5 + az * mid,
                yaw=0.0 if ax else 90.0, scale=s, src="bridgename")
            return self.done("bridgename")
        for d, (dx, dz) in DIRS.items():
            if free(w, x + dx, y, z + dz) and solid(w, x + dx, y - 1, z + dz) and not solid(w, x - dx, y - 1, z - dz):
                s = 1.0
                off = 0.255 + 0.5 * s
                put(w, "name_" + BRIDGE_NAME[n["text"]], x + 0.5 + dx * off, y, z + 0.5 + dz * off, yaw=yaw_of(d),
                    scale=s, src="bridgename")
                return self.done("bridgename")
        self.miss(n, "no deck beside the parapet")

    def hoist(self, n):
        w = self.w
        x, y, z = n["x"], n["y"], n["z"]
        if w.name(x, y + 1, z) == "chain":
            name = "sling_load" if rnd(x, y, z, 5) < 0.5 else "hoist_hook"
            put(w, name, x + 0.5, y, z + 0.5, yaw=round(rnd(x, y, z, 6) * 4) * 90.0, scale=1.2, up=1.0 - 1.2,
                src="hoist")
            return self.done("hoist")
        face = n.get("face") or "south"
        seat = wall_seat(w, x, y, z, face)
        if seat is None:
            return self.miss(n, "no wall")
        x, y, z, behind = seat
        on_wall(w, "gable_hoist", x, y, z, face, scale=1.2, behind=behind, src="hoist", hang_top=14.8)
        self.done("hoist")

    def cargo(self, n):
        w = self.w
        x, y, z = n["x"], n["y"], n["z"]
        if n.get("hook") or w.name(x, y + 1, z) == "chain":               # on the crane's hook (the scene "cog"
            put(w, "sling_load", x + 0.5, y, z + 0.5, yaw=22.5, scale=1.6, up=1.0 - 1.6, src="cargo")  # takes it)
            return self.done("cargo")
        return self.simple(n, "cargo", 1.25, "floor", dict(body=((0, 0, 0),)))

    def cranehead(self, n):
        """The Great Crane's slewing head (walk_props.crane_head, round islewalk) on the crane house's north gable: its
        post's foot on the ridge's top, at rest looking over the berth (the cog's hatch HOLD_DZ blocks out from the
        gable, west of the post, where the hook takes her crates). The entry keeps the post's foot ("pivot") and the
        rest yaw for scenes.py, whose scene "cog" turns the head and takes this prop."""
        import walk_props as WP
        w = self.w
        x, y, z = n["x"], n["y"], n["z"]
        st = w.get(x, y, z)
        top = y + (0.5 if "_slab" in st and "type=top" not in st and "type=double" not in st else 1.0)
        px, py, pz = x + 0.5, top + 0.05, z + 0.5
        r = WP.CRANE_REACH
        dz = float(n.get("hold_dz", -7.0))
        dx = -math.sqrt(max(0.0, r * r - dz * dz))                     # the berth lies west of the post
        rest = round(math.degrees(math.atan2(-dx, dz)), 2)
        (cx, cy, cz), s = WP.SHAPES["crane_head"]
        a = math.radians(rest)
        fx, fz = px - math.sin(a) * cz, pz + math.cos(a) * cz            # the model's middle, out along the jib
        e = put(w, "crane_head", fx, y, fz, yaw=rest, scale=s, up=(py + cy) - y - 8.0 / 16.0 * s, src="cranehead")
        e["pivot"] = [px, round(py, 3), pz]
        e["rest"] = rest
        e["hold"] = [round(px + dx, 3), round(pz + dz, 3)]
        e["view"] = FAR
        self.done("cranehead")

    def kibble(self, n):
        w = self.w
        x, y, z = n["x"], n["y"], n["z"]
        while free(w, x, y + 1, z) and y < n["y"] + 3:
            y += 1
        put(w, "kibble", x + 0.5, y - 1, z + 0.5, scale=1.0, src="kibble")       # two cells: the bucket, its chain
        self.done("kibble")

    def cage(self, n):
        """The shaft's cage at its station: three blocks every way round the note's cell (the shaft's middle), all
        of them barrier (it is a thing, nobody rides it)."""
        w = self.w
        x, y, z = n["x"], n["y"], n["z"]
        e = put(w, "mine_cage", x + 0.5, y, z + 0.5, yaw=yaw_of(n.get("face") or "west"), scale=1.0, src="cage")
        body(w, x, y, z, [(r, up, f) for r in (-1, 0, 1) for up in (0, 1, 2) for f in (-1, 0, 1)], e["yaw"])
        self.done("cage")

    def levelboard(self, n):
        """The board that names a level of the mine: hung on its chains under the beam over the note. A way board
        (way=True, over an incline's mouth) names the level the incline leads down to on its face and the level it
        hangs in on its back."""
        w = self.w
        x, y, z = n["x"], n["y"], n["z"]
        for k in range(0, 4):
            if solid(w, x, y + k + 1, z):
                y += k
                break
        else:
            return self.miss(n, "no beam")
        name = ("mine_way_" if n.get("way") else "mine_level_") + str(n.get("text") or "2")
        put(w, name, x + 0.5, y, z + 0.5, yaw=yaw_of(n.get("face") or "south"),
            scale=1.3, up=1.0 - 1.3, src="levelboard")
        self.done("levelboard")

    def summitflag(self, n):
        """A torn pennant on the summit: its pole in the note's cell, the cloth streaming with the wind."""
        w = self.w
        x, y, z = n["x"], n["y"], n["z"]
        seat = floor_seat(w, x, y, z)
        if seat is None:
            return self.miss(n, "no room")
        y, up = seat
        e = put(w, "summit_pennant", x + 0.5, y, z + 0.5, yaw=decor.yaw_toward(WIND[0], WIND[1], "right"),
                scale=float(n.get("scale", 1.0)), up=up, src="summitflag")
        e["view"] = FAR                                   # it stands on a wall's post: no chain to bump into
        self.done("summitflag")

    def wheeled(self, n, name, scale, cells):
        w = self.w
        x, y, z, face = n["x"], n["y"], n["z"], n.get("face") or n.get("facing") or "south"
        seat = floor_seat(w, x, y, z)
        if seat is None:
            return self.miss(n, "no room")
        y, up = seat
        e = put(w, name, x + 0.5, y, z + 0.5, yaw=yaw_of(face), scale=scale, up=up, src=n["key"])
        track = getattr(w, "rail_cells", None) or {}
        if track:
            # Robb 2026-12-19: a big cart stood across the minecarts' rails. A wheeled prop keeps two cells off a track.
            box = world_box(e)
            for (rx, ry, rz) in track:
                if abs(ry - y) <= 1 and box[0] - 0.6 <= rx + 0.5 <= box[3] + 0.6 and box[2] - 0.6 <= rz + 0.5 <= box[5] + 0.6:
                    w.props.remove(e)
                    return self.miss(n, "on a track")
        body(w, x, y, z, cells, e["yaw"])
        self.done(n["key"])

    def minecart(self, n, tipped=False):
        w = self.w
        x, y, z = n["x"], n["y"], n["z"]
        yaw = 90.0 if n.get("axis") == "x" else 0.0
        if tipped:
            seat = floor_seat(w, x, y, z)
            if seat is None:
                return self.miss(n, "no room")
            put(w, "cart_tipped", x + 0.5, seat[0], z + 0.5, yaw=yaw, scale=1.0, up=seat[1], src=n["key"])
            return self.done(n["key"])
        if w.name(x, y, z) != "rail" and not free(w, x, y, z):
            return self.miss(n, "no rail")
        put(w, "cart", x + 0.5, y, z + 0.5, yaw=yaw, src=n["key"])
        if n.get("load") == "ore":
            put(w, "cart_load", x + 0.5, y, z + 0.5, yaw=yaw, src=n["key"])
        self.done(n["key"])

    def trough(self, n):
        w = self.w
        x, y, z = n["x"], n["y"], n["z"]
        seat = floor_seat(w, x, y, z)
        if seat is None:
            return self.miss(n, "no room")
        y, up = seat
        face = n.get("face")
        if face:
            yaw = yaw_of(face)
        else:
            along_x = free(w, x - 1, y, z) and free(w, x + 1, y, z)
            yaw = 0.0 if along_x else 90.0
        put(w, "farm_trough", x + 0.5, y, z + 0.5, yaw=yaw, scale=0.8 if n.get("kind") == "chicken" else 1.0, up=up,
            src="trough")
        body(w, x, y, z, ((0, 0, 0),))
        self.done("trough")

    def well(self, n):
        w = self.w
        x, y, z = n["x"], n["y"], n["z"]
        seat = floor_seat(w, x, y, z)
        if seat is None:
            return self.miss(n, "no room")
        y, up = seat
        for ax in (-1, 0, 1):                                             # a well stands on its own ground
            for az in (-1, 0, 1):
                if w.name(x + ax, y, z + az) in FREE and w.name(x + ax, y, z + az) not in ("air", "light"):
                    w.set(x + ax, y, z + az, "air")
        put(w, "well", x + 0.5, y, z + 0.5, yaw=0.0, scale=1.2, up=up, src="well")
        body(w, x, y, z, ((0, 0, 0), (1, 0, 0), (-1, 0, 0), (0, 0, 1), (0, 0, -1), (0, 1, 0)))
        self.done("well")

    def bollard(self, n):
        w = self.w
        x, y, z = n["x"], n["y"], n["z"]
        seat = floor_seat(w, x, y, z)
        if seat is None:
            return self.skip(n, "a wall stands on the quay's edge here")
        y, up = seat
        if n.get("kind") == "great":
            yaw, s = round(rnd(x, y, z, 9) * 8) * 45.0, 1.7
        else:
            yaw, s = yaw_of("north"), 1.0                                 # the quay looks north over the bay
        put(w, "bollard", x + 0.5, y, z + 0.5, yaw=yaw, scale=s, up=up, src="bollard")
        body(w, x, y, z, ((0, 0, 0),))
        self.done("bollard")

    def fire(self, n, name, scale, level):
        w = self.w
        x, y, z = n["x"], n["y"], n["z"]
        seat = near_seat(w, x, y, z)
        if seat is None:
            return self.miss(n, "no room")
        x, y, z, up = seat
        e = put(w, name, x + 0.5, y, z + 0.5, yaw=round(rnd(x, y, z, 2) * 8) * 45.0, scale=scale, up=up, src=n["key"])
        if name == "brazier":
            body(w, x, y, z, ((0, 0, 0),))
        glow(w, e, level)
        self.done(n["key"])

    def wallmap(self, n):
        """The world's map on its panel: the note is the panel's lower corner cell, before the wall."""
        w = self.w
        x, y, z, face = n["x"], n["y"], n["z"], n["facing"]
        dx, dz = DIRS[face]
        size = n.get("size", 7)
        panel = w.name(x - dx, y, z - dz)
        run = (0, 1) if dx else (1, 0)
        lo = hi = 0
        while w.name(x - dx + run[0] * (hi + 1), y, z - dz + run[1] * (hi + 1)) == panel and hi < 12:
            hi += 1
        while w.name(x - dx + run[0] * (lo - 1), y, z - dz + run[1] * (lo - 1)) == panel and lo > -12:
            lo -= 1
        mid = (lo + hi) / 2.0
        s = size / 2.0
        # the sheet's back (model z = 7.2) a hair off the wall
        out = (8.0 - 7.2) / 16.0 * s - 0.5 + 0.02
        put(w, "world_map", x + 0.5 + run[0] * mid + dx * out, y, z + 0.5 + run[1] * mid + dz * out, yaw=yaw_of(face),
            scale=s, up=0.5 * s, src="wallmap")                 # its lower edge on the cell's floor
        self.done("wallmap")

    def turning(self, n, name, span, model_span):
        """The mill's sails, a water wheel: its hub in the middle of the note's cell, its axle along `face`."""
        w = self.w
        s = span / model_span
        e = put(w, name, n["x"] + 0.5, n["y"], n["z"] + 0.5, yaw=yaw_of(n["face"]), scale=s, up=0.5 - 0.5 * s,
                src=n["key"])
        e["view"] = FAR
        self.done(n["key"])

    def at_cell(self, n, name, scale, up=0.0, yaw=0.0, view=None):
        e = put(self.w, name, n["x"] + 0.5, n["y"], n["z"] + 0.5, yaw=yaw, scale=scale, up=up, src=n["key"])
        if view:
            e["view"] = view
        self.done(n["key"])

    def tomb(self, n):
        """The King lies on his chest, along its length."""
        w = self.w
        x, y, z = n["x"], n["y"], n["z"]
        while not free(w, x, y, z) and y < n["y"] + 3:
            y += 1
        chest = w.name(x, y - 1, z)
        ex = ez = 0
        while w.name(x + ex + 1, y - 1, z) == chest and ex < 6:
            ex += 1
        while w.name(x, y - 1, z + ez + 1) == chest and ez < 6:
            ez += 1
        along_x = ex >= ez
        length = 2 * (ex if along_x else ez) + 1
        s = max(0.8, min(1.6, (length - 0.6) / 2.9))
        put(w, "tomb_effigy", x + 0.5, y, z + 0.5, yaw=0.0 if along_x else 90.0, scale=s, src="kings_tomb")
        self.done("kings_tomb")

    def tarp(self, n):
        w = self.w
        x, y, z = n["x"], n["y"], n["z"]
        seat = floor_seat(w, x, y, z, drop=8)
        if seat is None:
            return self.miss(n, "no room")
        put(w, "tarp", x + 0.5, seat[0], z + 0.5, yaw=yaw_of(n["face"]), scale=1.0, up=seat[1], src="tarp")
        self.done("tarp")

    def pitsaw(self, n):
        """The saw in the kerf of the log the yard built: its blade's plane along the log."""
        w = self.w
        x, y, z = n["x"], n["y"], n["z"]
        axis = "x" if "axis=x" in w.get(x, y, z) else "z"
        put(w, "long_saw", x + 0.5, y, z + 0.5, yaw=0.0 if axis == "x" else 90.0, scale=1.0, src="pitsaw")
        self.done("pitsaw")

    def rowboat(self, n):
        w = self.w
        x, y, z = n["x"], n["y"], n["z"]
        put(w, "rowboat", x + 0.5, y, z + 0.5, yaw=yaw_of(n.get("face") or "south") + 12.0, scale=1.15, up=-0.22,
            src="rowboat")
        self.done("rowboat")

    def afloat(self, n, name, scale, line):
        """A boat lying on the water, her waterline at the water's face (0.875 up its cell)."""
        w = self.w
        x, y, z = n["x"], n["y"], n["z"]
        up = 0.875 - 1.0 - line / 16.0 * scale
        put(w, name, x + 0.5 + float(n.get("dx", 0.0)), y, z + 0.5 + float(n.get("dz", 0.0)),
            yaw=yaw_of(n.get("face") or "south") + float(n.get("turn", 0.0)), scale=scale, up=up, src=n["key"])
        self.done(n["key"])

    def eeltraps(self, n):
        w = self.w
        x, y, z = n["x"], n["y"], n["z"]
        seat = floor_seat(w, x, y, z)
        if seat is None:
            return self.miss(n, "no room")
        y, up = seat
        put(w, "eel_trap", x + 0.4, y, z + 0.4, yaw=22.5, scale=1.1, up=up, src="eeltraps")
        put(w, "eel_trap", x + 0.7, y, z + 0.75, yaw=-67.5, scale=1.1, up=up + 0.42, src="eeltraps")
        self.done("eeltraps")

    # ------------------------------------------------------------------------------------------ the dispatcher
    def settle(self, n):
        """Places a note's thing where it breaks no rule: as noted, else moved aside by the least that will do (the
        note moves with it). What finds no such place stands as noted and is named."""
        if n["key"] in MARKERS:
            return
        if n.get("optional"):
            # the life of the streets: what would break a rule where it is noted is left out, never moved
            dry = Dry(self.w)
            t = Placer(dry, self.g, self.log)
            t.place(n)
            bad = "no room" if not dry.props or t.missed else self.rules.broken(dry)
            if bad is None and self.rules.stages.beside(n):
                bad = "beside %s" % self.rules.stages.beside(n)
            if bad is None:
                dry.commit()
                for k, v in t.count.items():
                    self.count[k] = self.count.get(k, 0) + v
            else:
                n["dropped"] = bad
                self.dropped += 1
            return
        first = why = None
        wall = n["key"] in WALL_KEYS and bool(n.get("face") or n.get("facing")) and not n.get("hang")
        ref = None
        for c in shifts(n, wall=wall):
            dry = Dry(self.w)
            t = Placer(dry, self.g, self.log)
            t.place(c)
            if first is None:
                first = (dry, t)
                if not dry.props:                                         # no room, or rightly left out
                    break
                ref = dry.props[0]["y"]
            if not dry.props:
                continue
            if c is not n and not wall and abs(dry.props[0]["y"] - ref) >= 1:
                continue        # (round islewalk) moved aside on its own floor, never up onto a wall or down a bank
            bad = self.rules.broken(dry)
            if bad is None:
                if c is not n:
                    self.moved.append((n["key"], n["x"], n["y"], n["z"], c["x"], c["y"], c["z"], why))
                    n["moved"] = [n["x"], n["y"], n["z"]]
                    n["x"], n["y"], n["z"] = c["x"], c["y"], c["z"]
                first = (dry, t)
                break
            if c is n:
                why = bad
        else:
            self.crowded.append((n["key"], n["x"], n["y"], n["z"], why))
        dry, t = first
        dry.commit()
        for k, v in t.count.items():
            self.count[k] = self.count.get(k, 0) + v
        self.missed += t.missed
        self.skipped += t.skipped

    def place(self, n):
        k = n["key"]
        if k in MARKERS or k in MACHINES:
            return
        if k == "secret":
            return self.secret(n)
        if k in ("bench", "stonebench", "treebench"):
            return self.bench(n)
        if k == "stall":
            return self.stall(n)
        if k == "spyglass":
            return self.isle_prop(n, "telescope")
        if k == "anchor":
            return self.isle_prop(n, "anchor")
        if k == "banner":
            return self.banner(n)
        if k in ("pennant", "flag"):
            return self.pennant(n)
        if k == "banner_pole":
            return self.banner_pole(n)
        if k == "awning":
            return self.awning(n)
        if k in ("bunting", "laundry"):
            return self.line(n, k)
        if k == "sign":
            return self.sign(n)
        if k == "signpost":
            return self.done("signpost", signpost(self.w, self.g, n, self.log))
        if k == "crest":
            return self.crest(n)
        if k == "shield":
            return self.shield(n)
        if k == "statue":
            return self.statue(n)
        if k == "padsign":
            return self.name(n, LEAP_NAME[n["text"]], 2.0, hang=True)
        if k == "bridgename":
            return self.bridgename(n)
        if k == "plaque":
            return self.name(n, "high_bell", 1.6)
        if k == "inscription":
            return self.name(n, "watch", 3.0) if n.get("text") else self.name(n, None, 1.6)
        if k == "tollboard":
            return self.name(n, None, 1.3)
        if k == "hoist":
            return self.hoist(n)
        if k == "cargo":
            return self.cargo(n)
        if k == "cranehead":
            return self.cranehead(n)
        if k == "kibble":
            return self.kibble(n)
        if k == "cage":
            return self.cage(n)
        if k == "levelboard":
            return self.levelboard(n)
        if k == "summitflag":
            return self.summitflag(n)
        if k == "wagon":
            return self.wheeled(n, "wagon", 1.4, ((0, 0, -1), (0, 0, 0), (0, 0, 1)))
        if k == "timberwagon":
            return self.wheeled(n, "wagon_timber", 1.4, ((0, 0, -1), (0, 0, 0), (0, 0, 1), (0, 1, 0)))
        if k == "haycart":
            return self.wheeled(n, "wagon_hay", 1.4, ((0, 0, -1), (0, 0, 0), (0, 0, 1), (0, 1, 0)))
        if k == "handcart":
            return self.wheeled(n, "hand_cart", 1.1, ((0, 0, 0),))
        if k == "minecart":
            return self.minecart(n)
        if k == "tipcart":
            return self.minecart(n, tipped=True)
        if k == "trough":
            return self.trough(n)
        if k == "well":
            return self.well(n)
        if k == "bollard":
            return self.bollard(n)
        if k == "brazier":
            return self.fire(n, "brazier", 1.2, 15)
        if k == "candles":
            return self.fire(n, "candles", 1.0, 11)
        if k == "wallmap":
            return self.wallmap(n)
        if k == "windsails":
            return self.turning(n, "mill_sails", 19.5, 3.0)
        if k == "waterwheel":
            return self.turning(n, "water_wheel", float(n.get("size", 5)), 2.925)
        if k == "beacon":
            return self.at_cell(n, "lighthouse_lamp", 1.6, view=2 * FAR)
        if k == "sheave":
            return self.at_cell(n, "sheave_wheel", 0.7, up=0.967 - 0.35, yaw=0.0 if n.get("axis") == "x" else 90.0)
        if k == "bell":
            return self.at_cell(n, "station_bell", 1.2, up=1.0 - 1.2)
        if k == "seat":
            e = put(self.w, "proctor_seat", n["x"] + 0.5, n["y"], n["z"] + 0.5, yaw=yaw_of(n["face"]), scale=1.2,
                    src="seat")
            decor.seat(self.w, e)
            return self.done("seat")
        if k == "kings_tomb":
            return self.tomb(n)
        if k == "tarp":
            return self.tarp(n)
        if k == "pitsaw":
            return self.pitsaw(n)
        if k == "rowboat":
            return self.rowboat(n)
        if k == "eeltraps":
            return self.eeltraps(n)
        if k in AFLOAT:
            return self.afloat(n, *AFLOAT[k])
        if k == "firepit":
            return self.fire(n, "fire_pit", 1.2, 13)
        if k == "timberstack":
            return self.simple(n, "timber_stack", 1.2, "floor", dict(body=((0, 0, 0),)))
        if k in SIMPLE:
            name, scale, how, extra = SIMPLE[k]
            return self.simple(n, name, scale, how, extra)
        self.miss(n, "no prop for this key")


SIDE, HIGH, FRONT = 3, 4, 3                         # a stage, as check.py holds it
OWN_SEAT = ("bench", "stonebench", "treebench", "seat")


class Stages:
    """The room every NPC's talk needs: the plane at the NPC, SIDE cells to each side and HIGH up, and FRONT cells
    of standing room before it, three wide. Nothing of the props belongs in it (but the seat the NPC sits on)."""

    def __init__(self, notes):
        self.zones = []
        self.notes = [s for s in notes if s.get("key") == "stage"]
        for s in notes:
            if s.get("key") != "stage":
                continue
            fx, fz = DIRS[s.get("facing") or "south"]
            cx, cy, cz = s["x"] + 0.5, s["y"], s["z"] + 0.5
            sx, sz = abs(fz), abs(fx)                                    # the side's axis
            a, b = SIDE + 0.5, 1.5
            plane = (cx - sx * a - sz * 0.5, cy, cz - sz * a - sx * 0.5, cx + sx * a + sz * 0.5, cy + HIGH,
                     cz + sz * a + sx * 0.5)
            m = (0.5 + FRONT + 0.5) / 2.0                                # the standing room's middle, out in front
            h = FRONT / 2.0
            front = (cx + fx * m - abs(fx) * h - sx * b, cy, cz + fz * m - abs(fz) * h - sz * b,
                     cx + fx * m + abs(fx) * h + sx * b, cy + 3.0, cz + fz * m + abs(fz) * h + sz * b)
            self.zones.append((s.get("name"), cx, cz, plane, front))

    def beside(self, n):
        """The name of the NPC in whose talk plane (one cell deep on the listener's side as well: check.py's
        stage_room) the note itself lies, or None."""
        for s in self.notes:
            fx, fz = DIRS[s.get("facing") or "south"]
            ox, oy, oz = n["x"] - s["x"], n["y"] - s["y"], n["z"] - s["z"]
            side, depth = ox * -fz + oz * fx, ox * fx + oz * fz
            if abs(side) <= SIDE and 0 <= depth <= 1 and -1 <= oy < HIGH and (side, depth) != (0, 0):
                return s.get("name")
        return None

    def hit(self, box, e=None):
        """The name of the NPC whose room the box (x1, y1, z1, x2, y2, z2) reaches into, or None."""
        ax, ay, az, bx, by, bz = box
        for (name, cx, cz, plane, front) in self.zones:
            if abs((ax + bx) / 2 - cx) > 12 or abs((az + bz) / 2 - cz) > 12:
                continue
            if e is not None and e.get("src") in OWN_SEAT and abs(e["x"] - cx) < 0.8 and abs(e["z"] - cz) < 0.8:
                continue
            if e is not None and name and e.get("post_of") == name:        # the NPC's own counter or desk
                continue
            for (px, py, pz, qx, qy, qz) in (plane, front):
                if ax < qx - 0.02 and bx > px + 0.02 and az < qz - 0.02 and bz > pz + 0.02 and ay < qy - 0.02 \
                        and by > py + 0.02:
                    return name
        return None


class Dry:
    """The world for one try: what a placement sets is kept apart until it is taken (commit)."""

    def __init__(self, w):
        self.w, self.over, self.props, self.seats = w, {}, [], []

    def inside(self, x, y, z):
        return self.w.inside(x, y, z)

    def get(self, x, y, z):
        s = self.over.get((x, y, z))
        return s if s is not None else self.w.get(x, y, z)

    def name(self, x, y, z):
        s = self.over.get((x, y, z))
        return s.replace("minecraft:", "").split("[")[0] if s is not None else self.w.name(x, y, z)

    def set(self, x, y, z, state):
        self.over[(x, y, z)] = state

    def commit(self):
        for (x, y, z), state in self.over.items():
            self.w.set(x, y, z, state)
        self.w.props.extend(self.props)
        if self.seats:
            if getattr(self.w, "seats", None) is None:
                self.w.seats = []
            self.w.seats.extend(self.seats)


class Rules:
    """Where no prop may stand: in an NPC's talk room, and with its foot, its post or its body on a road."""

    def __init__(self, w, g):
        self.g = g
        self.w = w
        self.stages = Stages(getattr(w, "notes", []))
        self._grid, self._n = {}, 0
        self._doorway = None

    def doorway(self):
        """(round islewalk) The cells a door needs free at feet and head height: its own, the one before it and the
        one behind it (from w.buildings)."""
        if self._doorway is None:
            cells = set()
            for rec in getattr(self.w, "buildings", None) or []:
                for d in rec.get("doors", []):
                    fx, fz = DIRS.get(d.get("face") or "south", (0, 1))
                    for (x, y, z) in d.get("cells", []):
                        for k in (-1, 0, 1):
                            for dy in (0, 1):
                                cells.add((x + fx * k, y + dy, z + fz * k))
            self._doorway = cells
        return self._doorway

    def _index(self):
        props_ = getattr(self.w, "props", [])
        for e in props_[self._n:]:
            if e.get("src") in CROSSING:
                continue
            b = world_box(e, 0.2)
            for gx in range(int(math.floor(b[0])) >> 2, (int(math.floor(b[3])) >> 2) + 1):
                for gz in range(int(math.floor(b[2])) >> 2, (int(math.floor(b[5])) >> 2) + 1):
                    self._grid.setdefault((gx, gz), []).append((e, b))
        self._n = len(props_)

    def on_another(self, e, share=0.3):
        """(round islewalk) The thing already standing whose body this one's would fill by more than `share` of the
        smaller of the two (two lamps hung on one hook, a lamp in a cart, a bench on a bench), or None."""
        self._index()
        b = world_box(e, 0.2)
        vb = max(1e-6, (b[3] - b[0]) * (b[4] - b[1]) * (b[5] - b[2]))
        seen = set()
        for gx in range(int(math.floor(b[0])) >> 2, (int(math.floor(b[3])) >> 2) + 1):
            for gz in range(int(math.floor(b[2])) >> 2, (int(math.floor(b[5])) >> 2) + 1):
                for (o, ob) in self._grid.get((gx, gz), ()):
                    if id(o) in seen:
                        continue
                    seen.add(id(o))
                    ix = min(b[3], ob[3]) - max(b[0], ob[0])
                    iy = min(b[4], ob[4]) - max(b[1], ob[1])
                    iz = min(b[5], ob[5]) - max(b[2], ob[2])
                    if ix <= 0 or iy <= 0 or iz <= 0:
                        continue
                    vo = max(1e-6, (ob[3] - ob[0]) * (ob[4] - ob[1]) * (ob[5] - ob[2]))
                    if ix * iy * iz > share * min(vb, vo):
                        return o
                    # one standing in the other's footprint (a thin lamp inside a signpost's spread of boards)
                    ab = max(1e-6, (b[3] - b[0]) * (b[5] - b[2]))
                    ao = max(1e-6, (ob[3] - ob[0]) * (ob[5] - ob[2]))
                    if ix * iz > 0.5 * min(ab, ao) and iy - 0.4 > 0.25:          # 0.4: the boxes' margins
                        return o
        return None

    def on_road(self, x, y, z):
        g = self.g
        ix, iz = x - P.X0, z - P.Z0
        if not (0 <= iz < g.h2.shape[0] and 0 <= ix < g.h2.shape[1]) or g.h2[iz, ix] < 0:
            return False
        if getattr(g, "use", None) is not None and g.use[iz, ix] == land.BRIDGE:
            return False
        return 0 < y - int(g.h2[iz, ix]) // 2 <= 3

    def broken(self, dry):
        """Why a tried placement will not do, or None."""
        for e in dry.props:
            who = self.stages.hit(world_box(e, 0.1), e)
            if who:
                return "in %s's talk room" % who
            lo, hi = model_box(e["kind"])
            foot = e["y"] + e["lift"] + (lo[1] - 8.0) / 16.0 * e["scale"]
            if abs(foot - e["y"]) < 0.6 and e.get("src") not in ROAD_THINGS and self.on_road(
                    int(math.floor(e["x"])), int(e["y"]), int(math.floor(e["z"]))):
                return "on a road"
            if e.get("src") not in IN_BLOCKS:
                pts = samples(e)
                if 4 * sum(1 for (px, py, pz) in pts if full(dry, int(math.floor(px)), int(math.floor(py)),
                                                             int(math.floor(pz)))) >= len(pts):
                    return "in a block"
            # (round islewalk: "ausnahmslos alle props wirklich logisch und extrem perfekt platziert") no thing on
            # another, none in a door's way, no seat before a wall
            src = e.get("src")
            on_rails = src in ROAD_THINGS and dry.name(int(math.floor(e["x"])), int(e["y"]),
                                                       int(math.floor(e["z"]))) in RAILS
            if src not in CROSSING and not on_rails:
                o = self.on_another(e)
                if o is not None:
                    return "on %s" % o["kind"]
            ways = self.doorway()
            if ways and src not in CROSSING:
                for (px, py, pz) in samples(e, 0.2):
                    if (int(math.floor(px)), int(math.floor(py)), int(math.floor(pz))) in ways:
                        return "in a doorway"
            if src in SEATS:
                fx, fz = -math.sin(math.radians(e["yaw"])), math.cos(math.radians(e["yaw"]))
                cx, cz = int(math.floor(e["x"] + fx)), int(math.floor(e["z"] + fz))
                if full(dry, cx, int(e["y"]), cz) or full(dry, cx, int(e["y"]) + 1, cz):
                    return "before a wall"
        for (x, y, z), state in dry.over.items():
            if state.startswith(("barrier", "chain")) and self.on_road(x, y, z):
                return "on a road"
        return None


def shifts(n, wall=False, reach=4):
    """The note itself, then copies of it moved aside: the nearest first (along its wall and up for what hangs)."""
    yield n
    out = []
    if wall:
        fx, fz = DIRS[n.get("face") or n.get("facing") or "south"]
        ax, az = abs(fz), abs(fx)
        for k in range(1, reach + 1):
            for sgn in (1, -1):
                out.append((k, ax * k * sgn, 0, az * k * sgn))
        for up in (1, 2):
            out.append((up + 0.5, 0, up, 0))
            for k in (1, 2):
                for sgn in (1, -1):
                    out.append((k + up + 0.5, ax * k * sgn, up, az * k * sgn))
    else:
        for dx in range(-reach, reach + 1):
            for dz in range(-reach, reach + 1):
                if dx or dz:
                    out.append((math.hypot(dx, dz), dx, 0, dz))
    for (_, dx, dy, dz) in sorted(out):
        yield dict(n, x=n["x"] + dx, y=n["y"] + dy, z=n["z"] + dz)


_boxes = {}


def model_box(kind):
    """The box a prop's model fills, in the model's px: (lo, hi), from the pack's own model file."""
    import json
    import os
    if kind not in _boxes:
        here = os.path.dirname(os.path.abspath(__file__))
        root = os.path.normpath(os.path.join(here, "..", "..", "..", "AetherionItems", "resourcepack", "assets",
                                             "aetherion", "models", "item"))
        folder, name = ("isle" if kind in decor.KINDS else "world"), kind
        while True:
            with open(os.path.join(root, folder, name + ".json"), encoding="utf-8") as fh:
                m = json.load(fh)
            if "elements" in m or "parent" not in m:
                break
            folder, name = m["parent"].split(":")[-1].split("/")[-2:]
        els = m.get("elements") or [{"from": [0, 0, 0], "to": [16, 16, 16]}]
        _boxes[kind] = ([min(e["from"][i] for e in els) for i in range(3)],
                        [max(e["to"][i] for e in els) for i in range(3)])
    return _boxes[kind]


def world_box(e, shrink=0.0):
    """The eight corners' reach of a placed prop in the world: (x1, y1, z1, x2, y2, z2). shrink: this share of
    each side taken off (what must not stand in a block is its body, not its skin)."""
    lo, hi = model_box(e["kind"])
    s = e["scale"]
    xs, ys, zs = [], [], []
    for cx in (lo[0], hi[0]):
        for cz in (lo[2], hi[2]):
            mx, mz = (lo[0] + hi[0]) / 2.0, (lo[2] + hi[2]) / 2.0
            px, pz = mx + (cx - mx) * (1 - shrink), mz + (cz - mz) * (1 - shrink)
            dx, dz = decor.turnf((px - 8.0) / 16.0 * s, (pz - 8.0) / 16.0 * s, e["yaw"])
            xs.append(e["x"] + dx)
            zs.append(e["z"] + dz)
    my = (lo[1] + hi[1]) / 2.0
    for cy in (lo[1], hi[1]):
        ys.append(e["y"] + e["lift"] + ((my + (cy - my) * (1 - shrink)) - 8.0) / 16.0 * s)
    return min(xs), min(ys), min(zs), max(xs), max(ys), max(zs)


def samples(e, shrink=0.25, n=3):
    """n x n x n points through a prop's body (its box drawn in by `shrink`), in the world."""
    lo, hi = model_box(e["kind"])
    s = e["scale"]
    out = []
    for i in range(n):
        for j in range(n):
            for k in range(n):
                t = [(a + 0.5) / n for a in (i, j, k)]
                p = [(lo[q] + hi[q]) / 2.0 + (hi[q] - lo[q]) * (1 - shrink) * (t[q] - 0.5) for q in range(3)]
                dx, dz = decor.turnf((p[0] - 8.0) / 16.0 * s, (p[2] - 8.0) / 16.0 * s, e["yaw"])
                out.append((e["x"] + dx, e["y"] + e["lift"] + (p[1] - 8.0) / 16.0 * s, e["z"] + dz))
    return out


WEEDS = FREE - {"air", "light"}


def weed(w, log=print):
    """Nothing grows up through a thing: the grass and flowers in the cell a prop stands in (and the upper half of
    tall grass over it) make way."""
    cut = 0
    for e in w.props:
        if e.get("src") == "lamp":
            continue
        x, y, z = int(math.floor(e["x"])), int(e["y"]), int(math.floor(e["z"]))
        for dy in (0, 1):
            if w.inside(x, y + dy, z) and w.name(x, y + dy, z) in WEEDS:
                w.set(x, y + dy, z, "air")
                cut += 1
    log("props: %d cells of grass and flowers cut where a thing stands" % cut)


def rail_cells(w):
    """Every straight rail block of the world: {(x, y, z): yaw of the track prop that replaces it}."""
    import numpy as np
    ids = {}
    for i, name in enumerate(w.palette):
        base = name.replace("minecraft:", "")
        if base.startswith(("rail", "powered_rail", "detector_rail", "activator_rail")):
            if "shape=east_west" in base:
                ids[i] = 90.0
            elif "shape=north_south" in base:
                ids[i] = 0.0
    out = {}
    if ids:
        yy, zz, xx = np.nonzero(np.isin(w.blocks, list(ids)))
        for iy, iz, ix in zip(yy.tolist(), zz.tolist(), xx.tolist()):
            out[(ix + w.x0, iy + w.y0, iz + w.z0)] = ids[int(w.blocks[iy, iz, ix])]
    return out


def rails_to_props(w, cells, log=print):
    """Round walk2 (Robb 2026-12-19: "wir haben auf mmo-t eigene Mine Rails gebaut, wieso nutzt du hier wieder die
    Vanilla"): the island's tracks are the pack's own rail piece, one a block, like the Morningbell quarry's."""
    n = 0
    for (x, y, z), yaw in sorted(cells.items()):
        if w.name(x, y, z).startswith(("rail", "powered_rail", "detector_rail", "activator_rail")):
            w.set(x, y, z, "air")
            put(w, "rail", x + 0.5, y, z + 0.5, yaw=yaw, src="rail")
            n += 1
    log("props: %d vanilla rails became the pack's own rail pieces" % n)
    return n


MOOR_REACH = 9.5                                                    # a line is never longer than this
HULL_BAND = (2, 8)                                                  # the rail: this far above the water


def moor(w, log=print):
    """The ships at the quay are made fast: a line from each bollard and mooring post within reach to the nearest
    rail of the hull, hanging through a little. Lines are "ropes" in decor.json (WorldDecor lays them in lengths)."""
    ships = [s["box"] for s in w.marks.get("ships", []) if s["box"][5] >= P.QUAY_Z - 12]
    if not ships:
        return 0
    eye = decor.WORLD["bollard"]["rope_eye"]
    holds = [(e["x"], e["y"] + eye[1] / 16.0, e["z"] - (eye[2] - 8.0) / 16.0) for e in w.props
             if e.get("src") == "bollard" and abs(e.get("scale", 1.0) - 1.0) < 0.01]
    holds += [(x + 0.5, y + 0.82, z + 0.5) for (x, y, z) in getattr(w, "mooring_posts", [])]
    open_ = ("air", "water", "light", "barrier")

    def rails(box):
        x1, _, z1, x2, _, z2 = box
        lo, hi = P.SEA + HULL_BAND[0], P.SEA + HULL_BAND[1]
        tops = {}
        for x in range(x1, x2 + 1):
            for z in range(z1, z2 + 1):
                if not w.inside(x, hi + 2, z) or w.name(x, hi + 1, z) not in open_ or w.name(x, hi + 2, z) not in open_:
                    continue                                            # a mast or a castle stands here
                for y in range(hi, lo - 1, -1):
                    if w.name(x, y, z) not in open_:
                        tops[(x, z)] = y
                        break
        edge = []
        for (x, z), y in tops.items():
            if any((x + dx, z + dz) not in tops for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                edge.append((x, y, z))
        return edge

    def free(a, b, sag):
        n = int(math.dist(a, b) * 3) + 1
        for k in range(2, n - 1):
            t = k / float(n)
            q = (a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t - sag * 4.0 * t * (1.0 - t), a[2] + (b[2] - a[2]) * t)
            c = (int(math.floor(q[0])), int(math.floor(q[1])), int(math.floor(q[2])))
            if c == tuple(int(math.floor(v)) for v in a):                # the bollard's own cell
                continue
            if w.inside(*c) and w.name(*c) not in ("air", "light"):
                return False
        return True

    made = 0
    for box in ships:
        edge = rails(box)
        if not edge:                                                    # (a window build without the ship)
            continue
        used, held = [], []
        for h in sorted(holds, key=lambda h: min(math.dist(h, (x + 0.5, y + 1.0, z + 0.5)) for x, y, z in edge)):
            if len(held) >= 3 or any(math.dist(h, o) < 12.0 for o in held):
                continue                                                # a few lines well apart, not a fence of them
            best = None
            for x, y, z in edge:
                end = (x + 0.5, y + 1.02, z + 0.5)
                d = math.dist(h, end)
                if d < 2.2 or d > MOOR_REACH or any(math.dist(end, u) < 5.0 for u in used):
                    continue
                if best is None or d < best[0]:
                    best = (d, end)
            if best is None:
                continue
            d, end = best
            sag = round(0.10 + 0.07 * d, 2)
            if not free(h, end, sag):
                continue
            decor.rope(w, h, end, sag=sag)
            used.append(end)
            held.append(h)
            made += 1
    log("moorings: %d lines from the bollards and posts to %d ships" % (made, len(ships)))
    return made


def dress(w, g, log=print):
    """Lamps first (their light cells are taken), then every note."""
    rules = Rules(w, g)
    w.rail_cells = rail_cells(w)                                         # before the notes: a wagon keeps off a track
    lost = lamps(w, g, rules, log)
    p = Placer(w, g, log, rules)
    for n in getattr(w, "notes", []):
        if w.inside(n["x"], n["y"], n["z"]):
            p.settle(n)
    rails_to_props(w, w.rail_cells, log)
    weed(w, log)
    moor(w, log)
    n_props = len(w.props)
    chunks = {}
    for e in w.props:
        c = (int(math.floor(e["x"])) >> 4, int(math.floor(e["z"])) >> 4)
        chunks[c] = chunks.get(c, 0) + 1
    worst = max(chunks.items(), key=lambda t: t[1]) if chunks else ((0, 0), 0)
    log("props: %d in all (%d kinds of note, %d seats), the fullest chunk %s holds %d"
        % (n_props, len(p.count), len(getattr(w, "seats", [])), worst[0], worst[1]))
    for m in p.missed:
        log("  no prop: %s at %d %d %d (%s)" % m)
    for m in p.skipped:
        log("  left out: %s at %d %d %d (%s)" % m)
    for m in p.moved:
        log("  moved: %s from %d %d %d to %d %d %d (%s)" % m)
    for m in p.crowded:
        log("  NO CLEAN PLACE: %s at %d %d %d (%s)" % m)
    if p.dropped:
        log("  street life left out where it would break a rule: %d" % p.dropped)
    w.prop_report = {"missed": p.missed, "skipped": p.skipped, "lamps_lost": lost, "count": p.count,
                     "moved": p.moved, "crowded": p.crowded, "dropped": p.dropped}
    return p
