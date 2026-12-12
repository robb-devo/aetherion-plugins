"""Model props on Morningbell: lamps, market stalls, benches, the quarry's track, finger posts, boats and the like.

The props are models from the one resource pack every server sends, shown as item displays by AetherionCore's
WorldDecor, which reads the list this module keeps from <world>/decor.json. Two families:

- the isle props (AetherionItems/tools/gen_isle_props.py, minecraft:armadillo_scute): the market stalls, the bench,
  the telescope, crates, barrels and the like (KINDS, add());
- the world props (gen_world_props.py, minecraft:turtle_scute, since 2026-12-01): the island's own lamps, the
  quarry's track and bunker, finger posts, rowing boats, racks and sacks (put(), lamp(), lamp_wall(), signpost()).
  Their codes, feet and the places where they glow come from AetherionItems/tools/world_props.json, which that
  generator writes.

What a prop needs to work in the world is real blocks, placed here: a light block where a lantern glows, a chain
hidden in a post (a thin thing to bump into), barriers under a stall counter. Nothing else about the island changes
because of them.

The lamps (Robb, 2026-12-01: "Custom Props, nicht einfach nur diese normalen Blöcke ... was zu dieser Tutorial Map
passt"): a street lamp three and a half blocks high in dark timber, black iron and stone, its lantern hanging out
over the way; a twin one for squares; a lantern on a wrought bracket beside every front door; a low stone lantern on
bridges and steps; a lantern on a mooring pile on the quay. Each has a light block at its lantern.

Offsets below are in the model's own frame: (right, up, front), where front is the model's +z (its south side when
it is not turned) and right its +x. A prop's yaw turns that front like a player's yaw (0 south, 90 west).
"""
import json
import math
import os

ITEM = "minecraft:armadillo_scute"
WORLD_ITEM = "minecraft:turtle_scute"

# cmd: the model's custom model data; lift: its centre above the floor of the foot cell (blocks, at scale 1);
# glow: cells with a light block (right, up, front, level); body: cells with a barrier (right, up, front)
KINDS = {
    "bench": dict(cmd=8304, lift=0.5, glow=(), body=()),
    "telescope": dict(cmd=8305, lift=0.5, glow=(), body=((0, 0, 0),)),
    "crates": dict(cmd=8309, lift=0.5, glow=(), body=((0, 0, 0),)),
    "net_barrel": dict(cmd=8310, lift=0.5, glow=(), body=((0, 0, 0),)),
    "bollard": dict(cmd=8311, lift=0.5, glow=(), body=()),
    "planter": dict(cmd=8312, lift=0.5, glow=(), body=()),
    "anchor": dict(cmd=8308, lift=0.5, glow=(), body=((0, 0, 0),)),
    # the market stalls: three by three, the counter fills the front row; barriers under all of it (people stand in
    # front of the counter: a name tag under the awning would cut into it)
    "stall_produce": dict(cmd=8322, lift=1.5, glow=((0, 2, 0, 13),), body="stall"),
    "stall_fish": dict(cmd=8323, lift=1.5, glow=((0, 2, 0, 13),), body="stall"),
    "stall_bakery": dict(cmd=8324, lift=1.5, glow=((0, 2, 0, 13),), body="stall"),
    "stall_cloth": dict(cmd=8325, lift=1.5, glow=((0, 2, 0, 13),), body="stall"),
    "stall_gear": dict(cmd=8326, lift=1.5, glow=((0, 2, 0, 13),), body="stall"),
}

STALL_BODY = tuple((r, 0, f) for r in (-1, 0, 1) for f in (-1, 0, 1))

# what a light block or a barrier may replace
SOFT = {"air", "short_grass", "tall_grass", "fern", "large_fern", "dandelion", "poppy", "oxeye_daisy", "cornflower",
        "azure_bluet", "allium", "red_tulip", "white_tulip", "pink_tulip", "orange_tulip", "lily_of_the_valley",
        "pink_petals", "dead_bush", "snow"}
# what a lamp may stand in and reach through (leaves in its way are cut back)
LAMP_SOFT = SOFT | {"oak_leaves", "birch_leaves", "spruce_leaves", "azalea_leaves", "flowering_azalea_leaves", "vine"}
LEAVES = LAMP_SOFT - SOFT

_HERE = os.path.dirname(os.path.abspath(__file__))
_META_PATH = os.path.normpath(os.path.join(_HERE, "..", "..", "..", "AetherionItems", "tools", "world_props.json"))
with open(_META_PATH, encoding="utf-8") as _f:
    WORLD = json.load(_f)
BOARD_HEIGHTS = tuple(WORLD["_board_heights"])

# the scale each world prop stands at, when the caller does not say
SCALE = {"lamp": 1.2, "lamp_twin": 1.2, "lamp_quay": 1.1, "signpost": 1.15, "bell_frame": 1.25,
         # the Mining Isle's pit lamps: drawn to stand on the same spots as the street lamps and reach as far
         "pit_lamp": 1.2, "pit_lamp_twin": 1.2,
         # the Farming Isle's crook lamp: the same spots and reach again
         "farm_lamp": 1.2}
# the hidden chain in a post (the cells a body can bump into): (right, up, front) at the prop's scale
POSTS = {"lamp": ((0, 0, 0), (0, 1, 0)), "lamp_twin": ((0, 0, 0), (0, 1, 0)), "lamp_quay": ((0, 0, 0), (0, 1, 0)),
         "pit_lamp": ((0, 0, 0), (0, 1, 0)), "pit_lamp_twin": ((0, 0, 0), (0, 1, 0)),
         "farm_lamp": ((0, 0, 0), (0, 1, 0)),
         "lamp_low": ((0, 0, 0),), "signpost": ((0, 0, 0), (0, 1, 0)),
         # the summit bell's two posts, one block either side of the bell at scale 1.25
         "bell_frame": tuple((r, up, 0) for r in (-1, 1) for up in (0, 1, 2))}


def turn(r, f, yaw):
    """World (dx, dz) of a model-frame offset (right, front) for a prop turned by yaw."""
    dx, dz = turnf(r, f, yaw)
    return int(round(dx)), int(round(dz))


def turnf(r, f, yaw):
    a = math.radians(-yaw)
    return r * math.cos(a) + f * math.sin(a), -r * math.sin(a) + f * math.cos(a)


def yaw_toward(dx, dz, side="right"):
    """The yaw that turns a model's right (or front) side towards the world direction (dx, dz)."""
    if side == "right":
        return math.degrees(math.atan2(dz, dx))
    return math.degrees(math.atan2(-dx, dz))


def _norm_yaw(yaw):
    return round((float(yaw) + 180.0) % 360.0 - 180.0, 1)


def add(w, kind, x, y, z, yaw=0.0, scale=1.0):
    """An isle prop (KINDS) whose foot is the cell (x, y, z): the air cell over the ground it stands on."""
    k = KINDS[kind]
    yaw = _norm_yaw(yaw)
    entry = {"kind": kind, "item": ITEM, "cmd": k["cmd"], "x": x + 0.5, "y": y, "z": z + 0.5,
             "yaw": yaw, "scale": round(scale, 3), "lift": round(k["lift"] * scale, 4)}
    w.props.append(entry)
    for (r, up, f, level) in k["glow"]:
        dx, dz = turn(r, f, yaw)
        _put(w, x + dx, y + up, z + dz, "light[level=%d]" % level)
    body = STALL_BODY if k["body"] == "stall" else k["body"]
    for (r, up, f) in body:
        dx, dz = turn(r, f, yaw)
        _put(w, x + dx, y + up, z + dz, "barrier")
    return entry


def _put(w, x, y, z, state):
    if w.name(x, y, z) in SOFT:
        w.set(x, y, z, state)


# ----------------------------------------------------------------------------------------------- world props

def put(w, name, fx, y, fz, yaw=0.0, scale=None, raise_by=0.0, light=15, posts=True):
    """A world prop standing on the floor of the cell row y at the point (fx, fz) (the middle of a cell is x + 0.5).
    Light blocks go where its lanterns are, a chain into its post. Returns the entry."""
    m = WORLD[name]
    s = SCALE.get(name, 1.0) if scale is None else scale
    yaw = _norm_yaw(yaw)
    lift = (8.0 - m["foot"]) / 16.0 * s + raise_by
    entry = {"kind": name, "item": WORLD_ITEM, "cmd": m["cmd"], "x": round(fx, 3), "y": y, "z": round(fz, 3),
             "yaw": yaw, "scale": round(s, 3), "lift": round(lift, 4)}
    w.props.append(entry)
    if light:
        for (cx, cy, cz) in m["lights"]:
            r, f = (cx - 8.0) / 16.0 * s, (cz - 8.0) / 16.0 * s
            up = (cy - m["foot"]) / 16.0 * s + raise_by
            dx, dz = turnf(r, f, yaw)
            lx, ly, lz = int(math.floor(fx + dx)), y + int(math.floor(up)), int(math.floor(fz + dz))
            if w.name(lx, ly, lz) in LAMP_SOFT:
                w.set(lx, ly, lz, "light[level=%d]" % light)
    if posts:
        bx, bz = int(math.floor(fx)), int(math.floor(fz))
        for (r, up, f) in POSTS.get(name, ()):
            dx, dz = turn(r, f, yaw)
            if w.name(bx + dx, y + up, bz + dz) in LAMP_SOFT:
                w.set(bx + dx, y + up, bz + dz, "chain[axis=y]")
    return entry


def _free(w, x, y, z):
    return w.name(x, y, z) in LAMP_SOFT


def _clear_leaves(w, cells):
    for (x, y, z) in cells:
        if w.name(x, y, z) in LEAVES:
            w.set(x, y, z, "air")


# what a lamp needs free: (right, up, front) cells at its scale
NEEDS = {
    "lamp": ((0, 0, 0), (0, 1, 0), (0, 2, 0), (0, 3, 0), (1, 1, 0), (1, 2, 0)),
    "lamp_twin": ((0, 0, 0), (0, 1, 0), (0, 2, 0), (0, 3, 0), (1, 1, 0), (1, 2, 0), (-1, 1, 0), (-1, 2, 0)),
    "lamp_low": ((0, 0, 0), (0, 1, 0)),
    "lamp_quay": ((0, 0, 0), (0, 1, 0), (0, 2, 0)),
    "lantern_top": ((0, 0, 0),),
}
NEEDS["pit_lamp"] = NEEDS["lamp"]
NEEDS["pit_lamp_twin"] = NEEDS["lamp_twin"]
NEEDS["farm_lamp"] = NEEDS["lamp"]
ARMED = ("lamp", "lamp_twin", "pit_lamp", "pit_lamp_twin", "farm_lamp")      # lamps with an arm: they may turn to find room


def lamps(w):
    out = getattr(w, "lamps", None)
    if out is None:
        out = w.lamps = []
    return out


def lamp(w, x, y, z, toward=None, yaw=None, scale=None, foot=None, kind="lamp"):
    """A lamp on the cell (x, y, z), the air cell over the ground it stands on. The street lamp's arm (and its
    lantern) reaches out towards `toward` (a world direction (dx, dz) or a compass word) or along `yaw` (the model's
    right side, see yaw_toward); where it has no room on that side it turns to another; where there is no head room
    for it, it is a low stone lantern. kind: lamp, lamp_twin, lamp_low, lamp_quay, pit_lamp or pit_lamp_twin. Returns the lantern's cell (or
    None when nothing fits). `foot` belonged to the block posts and no longer matters."""
    if isinstance(toward, str):
        toward = {"east": (1, 0), "west": (-1, 0), "south": (0, 1), "north": (0, -1)}[toward]
    if yaw is None:
        dx, dz = toward or (0, 1)
        yaw = yaw_toward(dx, dz, "right")
    tries = [yaw, yaw + 90.0, yaw - 90.0, yaw + 180.0] if kind in ARMED else [yaw]
    kinds = [kind] if kind != "lamp" else ["lamp"]
    for k in kinds + ([] if kind in ("lamp_low", "lantern_top") else ["lamp_low"]):
        s = SCALE.get(k, 1.0) if scale is None or k != kind else scale
        for yw in (tries if k == kind else [yaw]):
            cells = []
            for (r, up, f) in NEEDS[k]:
                dx, dz = turn(r, f, yw)
                cells.append((x + dx, y + up, z + dz))
            if not all(_free(w, *c) for c in cells):
                continue
            _clear_leaves(w, cells)
            entry = put(w, k, x + 0.5, y, z + 0.5, yaw=yw, scale=s)
            lamps(w).append((x, y, z))
            m = WORLD[k]
            cx, cy, cz = m["lights"][0]
            r, f = (cx - 8.0) / 16.0 * s, (cz - 8.0) / 16.0 * s
            ddx, ddz = turnf(r, f, entry["yaw"])
            return (int(math.floor(x + 0.5 + ddx)), y + int(math.floor((cy - m["foot"]) / 16.0 * s)),
                    int(math.floor(z + 0.5 + ddz)))
    return None


def lamp_wall(w, x, y, z, back, kind="lamp_wall"):
    """A lantern on a wrought bracket in the air cell (x, y, z), its rose on the wall that is `back` of it (a world
    direction (dx, dz) or a compass word). The lantern hangs a little into the cell below. False when the cell is not
    free or there is no wall behind it. kind: lamp_wall, or pit_lamp_wall (a miner's lamp on a spike, underground)."""
    if isinstance(back, str):
        back = {"east": (1, 0), "west": (-1, 0), "south": (0, 1), "north": (0, -1)}[back]
    bx, bz = back
    if not _free(w, x, y, z) or _free(w, x + bx, y, z + bz):
        return False
    put(w, kind, x + 0.5, y, z + 0.5, yaw=yaw_toward(-bx, -bz, "front"))
    lamps(w).append((x, y, z))
    return True


def lamp_hang(w, x, y, z, kind="pit_lamp_hang", light=15):
    """A lamp hanging in the air cell (x, y, z) from whatever is over it (a beam, a chain, a roof); its light is a
    light block in the same cell. False when the cell is not free."""
    if not _free(w, x, y, z) and w.name(x, y, z) != "light":
        return False
    put(w, kind, x + 0.5, y, z + 0.5, yaw=0.0, light=0)
    w.set(x, y, z, "light[level=%d]" % light)
    lamps(w).append((x, y, z))
    return True


def lamp_stand(w, x, y, z, kind="pit_lamp_stand", light=15):
    """A lamp standing on the floor of the air cell (x, y, z): on a wall head, a post, a shelf."""
    return lamp_hang(w, x, y, z, kind=kind, light=light)


def signpost(w, x, y, z, boards, scale=None):
    """A finger post on the cell (x, y, z) with a board for each (destination, dx, dz): the board points along
    (dx, dz) and shows the destination's picture (gen_world_props.BOARDS). Up to three boards, top first."""
    if not (_free(w, x, y, z) and _free(w, x, y + 1, z) and _free(w, x, y + 2, z)):
        return False
    s = SCALE["signpost"] if scale is None else scale
    put(w, "signpost", x + 0.5, y, z + 0.5, yaw=0, scale=s)
    for (dest, dx, dz), h in zip(boards, BOARD_HEIGHTS):
        put(w, "board_" + dest, x + 0.5, y, z + 0.5, yaw=yaw_toward(dx, dz, "right"), scale=s,
            raise_by=(h + 16.0) / 16.0 * s, light=0, posts=False)
    return True


def near(w, x, z, r, kinds=("lamp",)):
    """Is a lamp (or a prop of one of these kinds) within r blocks (in x and z) of (x, z)?"""
    if "lamp" in kinds:
        for (lx, ly, lz) in getattr(w, "lamps", ()):
            if abs(lx - x) <= r and abs(lz - z) <= r:
                return True
    for p in w.props:
        if p["kind"] in kinds and abs(p["x"] - 0.5 - x) <= r and abs(p["z"] - 0.5 - z) <= r:
            return True
    return False


def rope(w, a, b, sag=0.25, thick=1.0, name="mooring_rope"):
    """A line hanging between two points (x, y, z in blocks, not cells): a ship's mooring line. WorldDecor lays it
    as short lengths of the rope model along a curve that hangs through by `sag` blocks in the middle."""
    if not hasattr(w, "ropes"):
        w.ropes = []
    w.ropes.append({"item": WORLD_ITEM, "cmd": WORLD[name]["cmd"], "from": [round(v, 3) for v in a],
                    "to": [round(v, 3) for v in b], "sag": round(sag, 3), "thick": round(thick, 3)})


def mooring(w, x, y, z, to_x, hull_y=None, sag=0.22):
    """A ship made fast along +x: a bollard in the cell (x, y, z) on the quay's edge, its line running east to the
    ship's side at x = to_x (the west face of the first hull cell)."""
    put(w, "bollard", x + 0.5, y, z + 0.5, yaw=yaw_toward(1, 0, "front"), light=0, posts=False)
    eye = WORLD["bollard"]["rope_eye"]
    start = (x + 0.5 + (eye[2] - 8.0) / 16.0, y + eye[1] / 16.0, z + 0.5)
    rope(w, start, (float(to_x), (y + 0.55) if hull_y is None else hull_y, z + 0.5), sag=sag)


def listing(w):
    """What decor.json holds: the props in a stable order, without the generator's own notes."""
    keys = ("item", "cmd", "x", "y", "z", "yaw", "scale", "lift")
    out = [dict({k: p[k] for k in keys}, **({"view": p["view"]} if "view" in p else {})) for p in w.props]
    out.sort(key=lambda p: (p["x"], p["z"], p["y"], p["cmd"], p["yaw"]))
    doc = {"props": out}
    ropes = getattr(w, "ropes", None)
    if ropes:
        doc["ropes"] = sorted(ropes, key=lambda r: (r["from"], r["to"]))
    seats = getattr(w, "seats", None)
    if seats:
        doc["seats"] = sorted(seats, key=lambda s: (s["x"], s["z"], s["y"]))
    return doc


# where one sits on a prop: (right, front) of the model's middle in blocks at scale 1, and the seat's top (px over
# the prop's foot; gen_world_props.SEAT_TOP). AetherionCore's WorldSeats makes each a seat.
SEAT_TOP = 8.6
SEATS = {"mine_bench": ((-0.52, 0.0), (0.16, 0.0)), "mine_chair": ((0.0, 0.0),),
         "farm_bench": ((-0.52, 0.0), (0.16, 0.0))}


def seat(w, entry):
    """The seats of a bench or stool that put() placed (entry is what put() returned): one sits looking the way the
    prop faces and gets up half a step in front of it."""
    out = getattr(w, "seats", None)
    if out is None:
        out = w.seats = []
    s, yaw = entry["scale"], entry["yaw"]
    for (r, f) in SEATS[entry["kind"]]:
        dx, dz = turnf(r * s, f * s, yaw)
        ex, ez = turnf(r * s, (f + 0.95) * s, yaw)
        out.append({"x": round(entry["x"] + dx, 3), "y": round(entry["y"] + SEAT_TOP / 16.0 * s, 3),
                    "z": round(entry["z"] + dz, 3), "yaw": yaw,
                    "out": [round(entry["x"] + ex, 3), entry["y"], round(entry["z"] + ez, 3)]})
