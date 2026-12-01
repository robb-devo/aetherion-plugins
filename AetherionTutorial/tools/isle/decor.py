"""Model props on Morningbell (2026-11-30): the market stalls, benches, the telescope and the like. And the lamps.

The props are models from the one resource pack every server sends (AetherionItems/tools/gen_isle_props.py), shown as
item displays by AetherionCore's WorldDecor, which reads the list this module keeps from <world>/decor.json. What a
prop needs to work in the world is real blocks, placed here: a light block where it glows, barriers where it has a
body to bump into. Nothing else about the island changes because of them.

The lamps are not props any more (2026-12-01, Robb: the network's Harbour Lamp looks very small here, he wants
something of the island's own with a real light source). A lamp is a post built of blocks, four high, with a real
lantern hanging from its arm: it reads at the scale of the church and the cog, it is lit for every client and every
shader, and it is made of the same timber and stone as the houses around it.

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


POST = "spruce_fence"
# the foot of a lamp: mostly cobble, some of it gone mossy, dressed stone where masons built (the church, the quay)
FOOT = ("cobblestone_wall", "cobblestone_wall", "mossy_cobblestone_wall", "cobblestone_wall", "andesite_wall")
# what a lamp post may stand in and reach through
LAMP_SOFT = SOFT | {"oak_leaves", "birch_leaves", "spruce_leaves", "azalea_leaves", "flowering_azalea_leaves", "vine"}


def lamp(w, x, y, z, toward=None, yaw=None, scale=1.0, foot=None):
    """A lamp post on the cell (x, y, z), the air cell over the ground it stands on: a stone foot, a timber post,
    an arm out towards `toward` (a world direction (dx, dz) or a compass word; `yaw` is the old prop's angle for the
    same thing) and a lantern hanging from the arm. Where the arm has no room on that side it turns to another;
    where the post has no head room (under a roof, a branch) it is a short post with the lantern on top.
    Returns the lantern's cell."""
    if toward is None and yaw is not None:
        a = math.radians(yaw)                       # yaw_toward(dx, dz, "right") is atan2(dz, dx)
        toward = (math.cos(a), math.sin(a))
    if isinstance(toward, str):
        toward = {"east": (1, 0), "west": (-1, 0), "south": (0, 1), "north": (0, -1)}[toward]
    dx, dz = toward or (0, 1)
    first = ((1 if dx > 0 else -1), 0) if abs(dx) >= abs(dz) else (0, (1 if dz > 0 else -1))
    second = (0, (1 if dz > 0 else -1)) if first[1] == 0 else ((1 if dx > 0 else -1), 0)
    sides = [first, second, (-second[0], -second[1]), (-first[0], -first[1])]
    if foot is None:
        foot = FOOT[(x * 7 + z * 13 + y) % len(FOOT)]
    lamps = getattr(w, "lamps", None)
    if lamps is None:
        lamps = w.lamps = []

    def free(cx, cy, cz):
        return w.name(cx, cy, cz) in LAMP_SOFT

    column = all(free(x, y + k, z) for k in range(4))
    if column:
        for (ax, az) in sides:
            if free(x + ax, y + 3, z + az) and free(x + ax, y + 2, z + az) and free(x + ax, y + 1, z + az):
                w.set(x, y, z, foot)
                for k in (1, 2, 3):
                    w.set(x, y + k, z, POST)
                w.set(x + ax, y + 3, z + az, POST)
                w.set(x + ax, y + 2, z + az, "lantern[hanging=true]")
                lamps.append((x, y, z))
                return (x + ax, y + 2, z + az)
    # no room for the tall one: a short post, the lantern standing on it
    if free(x, y, z) and free(x, y + 1, z) and free(x, y + 2, z):
        w.set(x, y, z, foot)
        w.set(x, y + 1, z, POST)
        w.set(x, y + 2, z, "lantern[hanging=false]")
        lamps.append((x, y, z))
        return (x, y + 2, z)
    if free(x, y, z) and free(x, y + 1, z):
        w.set(x, y, z, foot)
        w.set(x, y + 1, z, "lantern[hanging=false]")
        lamps.append((x, y, z))
        return (x, y + 1, z)
    return None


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


def listing(w):
    """What decor.json holds: the props in a stable order, without the generator's own notes."""
    keys = ("item", "cmd", "x", "y", "z", "yaw", "scale", "lift")
    out = [{k: p[k] for k in keys} for p in w.props]
    out.sort(key=lambda p: (p["x"], p["z"], p["y"], p["cmd"]))
    return {"props": out}
