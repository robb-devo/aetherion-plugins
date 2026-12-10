"""Small building helpers of the second round (the polish of what stands on the island).

Lamps are never blocks here: a lamp is a prop of the story layer (AetherionItems StorySites draws every fixture of
story-sites.json) over an invisible light block. The helpers below place the light and note the fixture in
`w.fix`; `w.fix_drop` holds the boxes whose old lamps and fixtures the round took away (sites.py reads both).
Props of the world's decor.json (crates, bollards, stalls, ropes: Core WorldDecor) come from the isle toolkit's
decor module, which keeps them in `w.props` and `w.ropes`.
"""
import json
import math
import os

HERE = os.path.dirname(os.path.abspath(__file__))
ITEMS = os.path.normpath(os.path.join(HERE, "..", "..", "..", "AetherionItems", "src", "main", "resources"))
ROUND2 = os.path.join(HERE, "round2.json")      # what sites.py last wrote into the story data for this round

FACING = {"east": (1, 0), "west": (-1, 0), "south": (0, 1), "north": (0, -1)}
YAW = {"south": 0.0, "west": 90.0, "north": 180.0, "east": -90.0}
OPP = {"east": "west", "west": "east", "south": "north", "north": "south"}
LEFT = {"east": "north", "north": "west", "west": "south", "south": "east"}
RIGHT = {v: k for k, v in LEFT.items()}


def st(name, facing, half="bottom"):
    """A stair: one walks up it towards `facing`."""
    return "%s[facing=%s,half=%s,waterlogged=false]" % (name, facing, half)


def slab(name, top=False):
    return "%s[type=%s,waterlogged=false]" % (name, "top" if top else "bottom")


def log(name, axis="y"):
    return "%s[axis=%s]" % (name, axis)


def leaves(name="azalea_leaves"):
    return "%s[distance=7,persistent=true,waterlogged=false]" % name


def trap(name, facing, top=False, open_=True):
    return "%s[facing=%s,half=%s,open=%s,powered=false,waterlogged=false]" % (
        name, facing, "top" if top else "bottom", "true" if open_ else "false")


def button(name, facing):
    """A stud on a wall: it sticks out towards `facing`."""
    return "%s[face=wall,facing=%s,powered=false]" % (name, facing)


def box(w, x1, y1, z1, x2, y2, z2, state):
    w.fill(x1, y1, z1, x2, y2, z2, state)


def air(w, x1, y1, z1, x2, y2, z2):
    w.fill(x1, y1, z1, x2, y2, z2, "air")


def cells(x1, y1, z1, x2, y2, z2):
    x1, x2 = sorted((x1, x2))
    y1, y2 = sorted((y1, y2))
    z1, z2 = sorted((z1, z2))
    for y in range(y1, y2 + 1):
        for z in range(z1, z2 + 1):
            for x in range(x1, x2 + 1):
                yield x, y, z


def replace(w, x1, y1, z1, x2, y2, z2, pred, state):
    """Every cell of the box whose base name satisfies pred becomes `state`. Returns how many."""
    n = 0
    for x, y, z in cells(x1, y1, z1, x2, y2, z2):
        if pred(w.name(x, y, z)):
            w.set(x, y, z, state)
            n += 1
    return n


def pick(rng, table):
    """One of table's (state, weight) pairs."""
    total = sum(wt for _s, wt in table)
    r = rng.random() * total
    for s, wt in table:
        r -= wt
        if r <= 0:
            return s
    return table[-1][0]


# ------------------------------------------------------------------ the story layer's lamps
def _fix(w):
    if not hasattr(w, "fix"):
        w.fix = []
        w.fix_drop = []
    return w.fix


def drop(w, x1, y1, z1, x2, y2, z2):
    """The round rebuilt this box: the story's old lamps and fixtures in it go (their lights with them)."""
    _fix(w)
    x1, x2 = sorted((x1, x2))
    y1, y2 = sorted((y1, y2))
    z1, z2 = sorted((z1, z2))
    w.fix_drop.append([x1, y1, z1, x2, y2, z2])
    replace(w, x1, y1, z1, x2, y2, z2, lambda n: n in ("light", "lantern", "soul_lantern"), "air")


def in_boxes(boxes, x, y, z):
    return any(b[0] <= x <= b[3] + 1 and b[1] <= y <= b[4] + 1 and b[2] <= z <= b[5] + 1 for b in boxes)


def dropped(w, x, y, z):
    return in_boxes(getattr(w, "fix_drop", ()), x, y, z)


def _key(f):
    return (round(float(f[0]), 3), round(float(f[1]), 3), round(float(f[2]), 3), f[3])


def story(w):
    """The Exile's story data as the round found it: the file without the fixtures the round itself wrote into it
    (round2.json lists them) and without the lamps and fixtures in the boxes the round rebuilt. The forge reads
    the story only through this, so a second run sees what the first one saw."""
    with open(os.path.join(ITEMS, "story-sites.json"), encoding="utf-8") as fh:
        exile = json.load(fh)["exile"]
    mine = set()
    if os.path.isfile(ROUND2):
        with open(ROUND2, encoding="utf-8") as fh:
            mine = {_key(f) for f in json.load(fh)["fix"]}
    exile["fixtures"] = [f for f in exile["fixtures"]
                         if _key(f) not in mine and not dropped(w, f[0], f[1], f[2])]
    exile["lamps"] = [l for l in exile["lamps"] if not dropped(w, l[0], l[1], l[2])]
    return exile


def post(w, x, y, z, size=1.24, key="lamps/post"):
    """A street lamp standing in the cell (x, y, z): the post is a prop, two barriers give it a body, its light
    sits where its lantern is."""
    tall = max(3, int(round(size * 2.78 - 0.45)))
    for k in range(tall - 1):
        w.set(x, y + k, z, "barrier")
    w.set(x, y + tall - 1, z, "light[level=14,waterlogged=false]")
    _fix(w).append([x + 0.5, float(y), z + 0.5, key, 0.0, size])


def stand(w, x, y, z, soul=False):
    """A lantern standing on the floor of the cell (x, y, z): on a pedestal, a wall head, a table."""
    w.set(x, y, z, "light[level=14,waterlogged=false]")
    _fix(w).append([x + 0.5, float(y), z + 0.5, "lamps/stand_soul" if soul else "lamps/stand", 0.0])


def hang(w, x, y, z, soul=False):
    """A lantern hanging in the cell (x, y, z) from what is over it."""
    w.set(x, y, z, "light[level=14,waterlogged=false]")
    _fix(w).append([x + 0.5, float(y + 1), z + 0.5, "lamps/hang_soul" if soul else "lamps/hang", 0.0])


def sconce(w, x, y, z, out, soul=False):
    """A lantern on a bracket in the air cell (x, y, z), on the wall behind it; it reaches out towards `out`."""
    dx, dz = FACING[out]
    w.set(x, y, z, "light[level=13,waterlogged=false]")
    fx = x + 0.5 - dx * 0.5
    fz = z + 0.5 - dz * 0.5
    _fix(w).append([fx, y + 0.62, fz, "lamps/sconce_soul" if soul else "lamps/sconce", YAW[out]])


def yaw_of(dx, dz):
    """A player's yaw looking along (dx, dz)."""
    return math.degrees(math.atan2(-dx, dz))
