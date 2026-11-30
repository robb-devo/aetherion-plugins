"""Model props on Morningbell (2026-11-30): the network's Harbour Lamp, the market stalls and the like.

They are models from the one resource pack every server sends (AetherionItems/tools/gen_isle_props.py), shown as item
displays by AetherionCore's WorldDecor, which reads the list this module keeps from <world>/decor.json. What a prop
needs to work in the world is real blocks, placed here: a light block where it glows, barriers where it has a body
to bump into. Nothing else about the island changes because of them.

Offsets below are in the model's own frame, in blocks: (right, up, front), where front is the model's +z (its south
side when it is not turned) and right its +x. A prop's yaw turns that front like a player's yaw (0 south, 90 west).
"""
import math

ITEM = "minecraft:armadillo_scute"

# cmd: the model's custom model data; lift: its centre above the floor of the foot cell (blocks, at scale 1);
# glow: cells with a light block (right, up, front, level); body: cells with a barrier (right, up, front)
KINDS = {
    # the Harbour Lamp: a two-block post, its lantern hangs from an arm out to the model's right
    "lamp": dict(cmd=8301, lift=0.5, glow=((0, 1, 0, 15),), body=((0, 0, 0),)),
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
}

STALL_BODY = tuple((r, 0, f) for r in (-1, 0, 1) for f in (-1, 0, 1))

# what a light block or a barrier may replace
SOFT = {"air", "short_grass", "tall_grass", "fern", "large_fern", "dandelion", "poppy", "oxeye_daisy", "cornflower",
        "azure_bluet", "allium", "red_tulip", "white_tulip", "pink_tulip", "orange_tulip", "lily_of_the_valley",
        "pink_petals", "dead_bush", "snow"}


def turn(r, f, yaw):
    """World (dx, dz) of a model-frame offset (right, front) for a prop turned by yaw."""
    a = math.radians(-yaw)
    dx = r * math.cos(a) + f * math.sin(a)
    dz = -r * math.sin(a) + f * math.cos(a)
    return int(round(dx)), int(round(dz))


def yaw_toward(dx, dz, side="right"):
    """The yaw that turns a model's right (or front) side towards the world direction (dx, dz)."""
    if side == "right":
        return math.degrees(math.atan2(dz, dx))
    return math.degrees(math.atan2(-dx, dz))


def add(w, kind, x, y, z, yaw=0.0, scale=1.0):
    """A prop whose foot is the cell (x, y, z): the air cell over the ground it stands on. Returns the entry."""
    k = KINDS[kind]
    yaw = (float(yaw) + 180.0) % 360.0 - 180.0
    entry = {"kind": kind, "item": ITEM, "cmd": k["cmd"], "x": x + 0.5, "y": y, "z": z + 0.5,
             "yaw": round(yaw, 1), "scale": round(scale, 3), "lift": round(k["lift"] * scale, 4)}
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


def lamp(w, x, y, z, toward=None, yaw=None, scale=1.0):
    """A Harbour Lamp on the cell (x, y, z), its lantern hanging out towards `toward` (a world direction (dx, dz) or
    a compass word)."""
    if yaw is None:
        if isinstance(toward, str):
            toward = {"east": (1, 0), "west": (-1, 0), "south": (0, 1), "north": (0, -1)}[toward]
        dx, dz = toward or (0, 1)
        yaw = yaw_toward(dx, dz, "right")
    return add(w, "lamp", x, y, z, yaw, scale)


def near(w, x, z, r, kinds=("lamp",)):
    """Is a prop of one of these kinds within r blocks (in x and z) of (x, z)?"""
    for p in w.props:
        if p["kind"] in kinds and abs(p["x"] - 0.5 - x) <= r and abs(p["z"] - 0.5 - z) <= r:
            return True
    return False


def listing(w):
    """What decor.json holds: the props in a stable order, without the generator's own notes."""
    keys = ("item", "cmd", "x", "y", "z", "yaw", "scale", "lift")
    out = [{k: p[k] for k in keys} for p in w.props]
    out.sort(key=lambda p: (p["x"], p["z"], p["y"], p["cmd"]))
    return {"props": out}
