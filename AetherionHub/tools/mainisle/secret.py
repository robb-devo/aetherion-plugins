"""The Hollow (round islewalk, 2026-12-18): the secret under Mount Skyreach's west rim.

Robb, 2026-12-18: "gern evt auch irgendwo auf der insel, wirklich behindert krank gut versteckt, das man es eigentlich
nicht finden kann, einmal ein extrem langen tunnel oder höhle machen. aber mit gern teils iwie gruseligen props, oder
kryptischen dingen. am ende, evt mit nem kleinen raum. dort, kann gern was völlig sci-fi mäßiges sein. gern klein
halten. gern custom prop. extrem ausrasten. das soll völlig fehl am platz und kryptisch sein. Ohne auch nur irgend
eine erklärung. hab da ne idee für später." and "der tunnel, soll aber iwo cool auf der mmor main insel sein."

Where: the west rim of Skyreach, the island's emptiest edge (no road, path, NPC or reason to come within a hundred
blocks). The rim there slopes down to the sea of sky. Five blocks above the edge, in the grass of the slope, the
ground has a hole of two by two, no bigger than a fox's earth and below the eye of anyone on the slope above it. Steps
go down through it, north and then west under the turf, to the very edge of the world, where a gallery runs north
inside the cliff, slits of sky at the left, the drop under them. Nothing marks it, nothing lights it; only someone who
walks the bare slope at the island's edge and looks down at their feet finds it, and the gallery then leads on.

What one walks, in order (about 330 blocks; the mouth is a hole of two by two in the slope at -397 76 -86):
  the gallery     along the cliff face under the rim; the lip under the slit cannot be stood on
  the fissure     a cleft that bends twice, so no daylight follows
  the squeeze     five blocks one gets through only crouching
  the hall        a cave room whose floor drops three blocks (no harm); a scree of steps along its side leads back up
  the long dark   a natural passage that winds north and comes back, down seven blocks
  the bore        dead straight, its rock polished smooth: here the cave stops being a cave. Tallies on its walls, a
                  faint light at its end that comes from nothing
  the chair room  a cube cut in the rock: a chair facing a door set flat on the rock, a lantern gone out at its foot,
                  a wall of tallies, a glyph over the door
  the spiral      a perfect helix round a pillar, down fifteen blocks
  the corridor    ninety-four blocks straight west, square, dark stone; halfway along something stands in it, facing
                  whoever comes
  the room        white. A black seed hovers over its plinth inside two rings, a pod, a terminal, a round window that
                  looks out of the cliff into the sky: the room lies twenty-five blocks under the gully, in the same face.
                  Before the window stands the wooden chair from the tunnel's chair room, turned to the sky

No sign, no text, no story. Two 3x3 pads by the room's door stay empty, three blocks of air over each, for what Robb
wants there later. The props are secret_props.py's (AetherionItems/tools); every one is a note for props.py
(key "secret"), placed exactly where this file measured it. check.py's "secret" rules walk it: from the rim to the
room and back from every cell one can reach, no drop over three blocks, no other way in, no water, no light near
the mouth, the pads empty.
"""
import math
import os
import sys

import numpy as np
from scipy.spatial import cKDTree

import kit
import land
import plan as P
from build import Canvas
from noise import hash01, value

ITEMS = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "..", "AetherionItems",
                                      "tools"))
if ITEMS not in sys.path:
    sys.path.append(ITEMS)                                           # secret_props: the models' frames and scales

# ------------------------------------------------------------------------------------------------- the plan
LEDGE_Y = 70                      # the gallery's floor block (one stands at 71); the slit is at 72
GALLERY = (-97, -89)              # its north and south rows (z): it runs along the face, one and two cells in
GULLY = (-88, -87)                # the rows where the gallery climbs east under the rim's turf to a hole in the slope
SLIT_POSTS = (-93,)               # rows where the slit keeps a post of rock (two slits, not one cut)
FISSURE = [(-400, 70, -97), (-399, 70, -98), (-397, 70, -100), (-395, 70, -101)]
SQUEEZE = (-393, -389, -101)      # x1, x2, z: a slab floor at 70 and the roof at 72 (1.5 high); one crouches through
HALL = (-381.0, -100.5, 6.5, 5.0)  # the hall's middle (x, z) and radii
HALL_DROP = -382                  # cells from here east lie three lower (67)
RAMP = {-382: 69, -381: 68}       # the scree back up, along the hall's north side (rows RAMP_Z)
RAMP_Z = (-105, -104)
DARK = [(-376, 67, -101), (-372, 67, -106), (-367, 66, -112), (-361, 66, -116), (-354, 65, -116), (-349, 64, -112),
        (-347, 63, -106), (-348, 62, -100), (-345, 62, -94), (-340, 61, -91), (-335, 60, -89), (-332, 60, -88)]
BORE = (-331, -293, -88, 60)      # x from, x to, the axis row (z), floor block; round, five wide, four high
CHAIR = (-292, -286, -91, -85, 60)  # the chair room: x1, x2, z1, z2, floor block (five high)
PASSAGE = ((-290, -289), (-84, -83))  # from the chair room's south wall to the spiral
SPIRAL = (-289.0, -78.0)          # the helix's axis (a cell corner); its ring of cells lies 2.6 .. 5.3 out
SPIRAL_TOP, SPIRAL_FOOT = 61.0, 46.0  # floor surfaces where it starts (north) and ends (west, after 1.8 turns)
SPIRAL_OUT = 5.3                  # the ring's outer radius (4.3 until round walk2: a block wider)
SPIRAL_FROM, SPIRAL_TO = -20.0, 640.0  # its angle (degrees clockwise from north, unwound)
CORRIDOR = (-294, -387, -79, 45)  # x from, x to, the middle row (z), floor block: three wide, three high
ROOM = (-399, -389, -83, -75, 45)  # the room inside: x1, x2, z1, z2, floor block; five high, walls round it
PADS = ((-391, -83), (-391, -77))  # the two empty 3x3 pads by the door (their north-west cells)
WINDOW = (-80, -78, 47, 49)       # the round window in the west wall: z1, z2, y1, y2 (glass in x = -400)

# what may be cut: the island's rock, soil and what grows on it (anything else is left and named)
CUT_OK = {"air", "andesite", "tuff", "cobblestone", "mossy_cobblestone", "cobbled_deepslate", "calcite",
          "smooth_basalt", "blackstone", "gravel", "dirt", "coarse_dirt", "grass_block", "podzol", "moss_block",
          "rooted_dirt", "mud", "clay", "snow_block", "snow", "short_grass", "tall_grass", "fern", "large_fern",
          "moss_carpet", "dead_bush", "andesite_slab", "cobblestone_slab", "tuff_slab", "andesite_stairs",
          "cobblestone_stairs", "tuff_stairs", "mossy_cobblestone_slab", "mossy_cobblestone_stairs", "light"}
POLISH = {"andesite": "polished_andesite", "tuff": "polished_tuff", "cobblestone": "polished_andesite",
          "mossy_cobblestone": "polished_andesite", "cobbled_deepslate": "polished_deepslate",
          "blackstone": "polished_blackstone", "gravel": "polished_tuff", "dirt": "polished_tuff",
          "coarse_dirt": "polished_tuff", "calcite": "calcite", "smooth_basalt": "smooth_basalt"}
FLOOR_MIX = ("gravel", "coarse_dirt", "tuff", "andesite", "cobblestone")
OPEN = {"air", "light", "cave_air"}


class Cutter:
    """Cuts only rock and soil; counts what it had to leave."""

    def __init__(self, w):
        self.w = w
        self.left = {}
        self.cut = set()                                                 # every cell made open, for the record
        self.mine = set()                                                # every block the Hollow laid (it may cut them)

    def ok(self, x, y, z):
        n = self.w.name(x, y, z)
        if n in CUT_OK or n.split("[")[0] in CUT_OK or (x, y, z) in self.mine:
            return True
        self.left[n] = self.left.get(n, 0) + 1
        return False

    def air(self, x, y, z):
        if self.w.inside(x, y, z) and self.ok(x, y, z):
            self.w.set(x, y, z, "air")
            self.cut.add((x, y, z))

    def put(self, x, y, z, state):
        """A block of the secret's own (floor, lining, step) where rock was, or where this cut opened."""
        if self.w.inside(x, y, z) and ((x, y, z) in self.cut or self.ok(x, y, z)):
            self.w.set(x, y, z, state)
            self.cut.discard((x, y, z))
            self.mine.add((x, y, z))

    def solid(self, x, y, z, state="andesite"):
        """Rock back where a cut went too far (a roof, a wall the squeeze needs)."""
        if self.w.inside(x, y, z) and self.w.name(x, y, z) in OPEN:
            self.w.set(x, y, z, state)
            self.cut.discard((x, y, z))
            self.mine.add((x, y, z))


def plan(g):
    """Keep the island's trees and boulders off the gully and the gallery: flora plants nothing on a site."""
    for z in range(GALLERY[0] - 1, GULLY[1] + 2):
        for x in range(-404, -388):
            ix, iz = x - P.X0, z - P.Z0
            if 0 <= iz < g.use.shape[0] and 0 <= ix < g.use.shape[1] and g.use[iz, ix] == land.FREE \
                    and g.land[iz, ix]:
                g.use[iz, ix] = land.SITE


def build(w, g, log=print):
    if not (w.inside(-403, 0, GALLERY[0]) and w.inside(CHAIR[1], 0, ROOM[3]) and w.inside(-286, 0, -120)):
        return                                                           # (a window without the whole of it)
    c0 = Canvas(w, 0, 0, 0)
    cut = Cutter(w)
    face = {z: _face(w, z) for z in range(GALLERY[0] - 2, GULLY[1] + 2)}
    mouth, gully = _gully(w, cut, face)
    _gallery(w, cut, face)
    _tube(w, cut, FISSURE, width=1.5, height=3.3, seed=1)
    _squeeze(w, cut)
    _hall(w, cut, c0)
    _tube(w, cut, DARK, width=2.6, height=4.0, seed=2)
    _dark_things(w, c0)
    _bore(w, cut, c0)
    _chair_room(w, cut, c0)
    _spiral(w, cut, c0)
    _corridor(w, cut, c0)
    _room(w, cut, c0)
    _squeeze(w, cut)                                                     # once more: no later cut opens its roof
    length = _walk_length()
    xs = [c[0] for c in cut.cut] + [-403, ROOM[0] - 1]
    zs = [c[2] for c in cut.cut]
    ys = [c[1] for c in cut.cut]
    w.marks["secret"] = {
        "mouth": mouth,                                                  # where one stands on the rim to go down
        "gully": gully,                                                  # x1, z1, x2, z2: from the face to the hole
        "fissure": [FISSURE[0][0] + 0.5, LEDGE_Y + 1.0, FISSURE[0][2] + 0.5],
        "squeeze": [SQUEEZE[0], LEDGE_Y, SQUEEZE[2], SQUEEZE[1], LEDGE_Y + 1, SQUEEZE[2]],
        "room": [ROOM[1] - 0.5, ROOM[4] + 1.0, (ROOM[2] + ROOM[3]) / 2.0 + 0.5],    # inside the door
        "pads": [[px, ROOM[4] + 1, pz, px + 2, ROOM[4] + 3, pz + 2] for (px, pz) in PADS],
        "window": [-400, WINDOW[2], WINDOW[0], -400, WINDOW[3], WINDOW[1]],
        "terminal": [ROOM[0] + 1, ROOM[4] + 1, ROOM[3]],                 # the console's cell: a barrier that can be pressed
        "core": [(ROOM[0] + ROOM[1]) / 2.0 + 0.5, ROOM[4] + 1.0 + 1.55, (ROOM[2] + ROOM[3]) / 2.0 + 0.5],
        "box": [min(xs) - 2, min(ys) - 2, min(zs) - 2, max(xs) + 2, max(ys) + 2, max(zs) + 2],
        "length": length,
    }
    log("the Hollow: %d cells cut, about %d blocks from the gully to the room%s" % (
        len(cut.cut), length, "; left standing: " + ", ".join("%s x%d" % kv for kv in sorted(cut.left.items()))
        if cut.left else ""))


# ------------------------------------------------------------------------------------------------- helpers
def _face(w, z, y=LEDGE_Y + 2):
    """The westmost rock of the cliff in row z at the slit's height."""
    for x in range(w.x0, w.x0 + w.sx):
        n = w.name(x, y, z)
        if n not in OPEN and not n.endswith("_leaves") and n not in ("short_grass", "fern", "tall_grass"):
            return x
    return None


def _ground(w, x, z, top=140):
    y = top
    while y > LEDGE_Y and (w.name(x, y, z) in OPEN or w.name(x, y, z) in kit.STANDS_IN):
        y -= 1
    return y


def _floor(w, cut, x, y, z, salt):
    """A cave floor block: the rock, gravel, grit or tuff, never loose over nothing."""
    r = hash01(x, salt, z, 4001)
    n = FLOOR_MIX[int(r * len(FLOOR_MIX)) % len(FLOOR_MIX)]
    if n == "gravel" and w.name(x, y - 1, z) in OPEN:
        n = "tuff"
    if w.name(x, y, z) in OPEN or r < 0.55:
        cut.put(x, y, z, n)


def _note(c0, model, fx, y, fz, yaw=0.0, up=0.0, body=(), glow=0, flush=False):
    import secret_props as SP
    x, z = int(math.floor(fx)), int(math.floor(fz))
    kit.note(c0, "secret", x, y, z, ox=x, oy=y, oz=z, model=model, fx=round(fx, 3), fz=round(fz, 3), yaw=yaw,
             up=up, scale=SP.SHAPES[model][1], body=[list(b) for b in body], glow=glow, flush=flush)


def _light(w, x, y, z, level):
    """A light that comes from nothing: a light block in a cell of air."""
    if w.name(x, y, z) == "air":
        w.set(x, y, z, "light[level=%d]" % level)


# ------------------------------------------------------------------------------------------------- the way in
def _gully(w, cut, face):
    """Where the gallery comes up: from its floor at the face the steps climb east a block a step under the rim's own
    turf (three cells of air, the slope's rock and soil left over them), turn south along the slope and come out of
    it through a hole of two by two: from above only that hole shows, in the grass of a slope nobody walks. Returns
    the mouth (where one stands by the hole) and the gully's box."""
    f = min(face[z] for z in GULLY)
    steps = [[(f + 1, z) for z in GULLY] + [(f + 2, z) for z in GULLY]]          # the landing at the gallery's foot
    steps += [[(f + 3 + k, z) for z in GULLY] for k in range(3)]               # east, under the turf
    steps[-1] += [(f + 6, z) for z in GULLY]                                    # the turn
    steps += [[(f + 5, z), (f + 6, z)] for z in range(GULLY[1] + 1, GULLY[1] + 8)]  # south, out of the slope
    cells, top = [], None
    for i, step in enumerate(steps):
        floor = LEDGE_Y + i
        out = False
        for (x, z) in step:
            g = _ground(w, x, z)
            if floor >= g:
                out = True
                continue
            hole = g <= floor + 3                                        # the steps come out under the sky
            for y in range(floor + 1, (g if hole else floor + 3) + 1):
                cut.air(x, y, z)
            _floor(w, cut, x, floor, z, 11)
            cells.append((x, z))
            if hole:
                top = (x, floor + 1, z)
            out = out or g <= floor + 1
        if out:
            break                                                        # level with the slope: out
    gx, gy, gz = top
    mouth = [gx + 0.5, float(_ground(w, gx, gz + 1) + 1), gz + 1.5]
    xs, zs = [c[0] for c in cells], [c[1] for c in cells]
    return mouth, [min(xs), min(zs), max(xs), max(zs)]


def _gallery(w, cut, face):
    """Along the face, one and two cells in: air 71..73 over a floor at 70; the face's own rock is the lip at 71,
    the slit at 72 (sky and the drop), the roof from 73 (so the lip cannot be stood on)."""
    for z in range(GALLERY[0], GALLERY[1] + 1):
        f = face[z]
        for x in (f + 1, f + 2):
            for y in range(LEDGE_Y + 1, LEDGE_Y + 4):
                cut.air(x, y, z)
            _floor(w, cut, x, LEDGE_Y, z, 12)
        cut.solid(f, LEDGE_Y + 1, z)                                     # the lip
        roofed = _ground(w, f, z) >= LEDGE_Y + 5
        if roofed:
            cut.solid(f, LEDGE_Y + 3, z)                                 # the slit's head
        if roofed and GALLERY[0] < z < GALLERY[1] and z not in SLIT_POSTS:
            cut.air(f, LEDGE_Y + 2, z)
        cut.solid(f + 3, LEDGE_Y + 1, z)                                 # the back wall stays rock
    for x in (face[GALLERY[0]] + 1, face[GALLERY[0]] + 2):               # the gallery's north end is closed
        for y in range(LEDGE_Y + 1, LEDGE_Y + 4):
            cut.solid(x, y, GALLERY[0] - 1)


def _tube(w, cut, pts, width, height, seed):
    """A natural passage along pts [(x, floor block, z), ...] (cell coordinates): a smoothed line; every column
    within a body's width of it (never less than 1.2 blocks to each side, so it never pinches shut) is cut from the
    floor of its nearest point of the line to a vaulted roof at least three blocks up, a little uneven, wider here
    and there."""
    samples = []
    for i in range(len(pts) - 1):
        (x0, f0, z0), (x1, f1, z1) = pts[i], pts[i + 1]
        pm = pts[i - 1] if i > 0 else pts[i]
        pn = pts[i + 2] if i + 2 < len(pts) else pts[i + 1]
        n = max(2, int(math.hypot(x1 - x0, z1 - z0) * 4))
        for k in range(n):
            t = k / float(n)
            t2, t3 = t * t, t * t * t
            cx = 0.5 * ((2 * x0) + (-pm[0] + x1) * t + (2 * pm[0] - 5 * x0 + 4 * x1 - pn[0]) * t2
                        + (-pm[0] + 3 * x0 - 3 * x1 + pn[0]) * t3)
            cz = 0.5 * ((2 * z0) + (-pm[2] + z1) * t + (2 * pm[2] - 5 * z0 + 4 * z1 - pn[2]) * t2
                        + (-pm[2] + 3 * z0 - 3 * z1 + pn[2]) * t3)
            samples.append((cx + 0.5, cz + 0.5, f0 + (f1 - f0) * t))
    samples.append((pts[-1][0] + 0.5, pts[-1][2] + 0.5, float(pts[-1][1])))
    sxz = np.array([(s[0], s[1]) for s in samples])
    tree = cKDTree(sxz)
    x1, x2 = int(sxz[:, 0].min() - width - 2), int(sxz[:, 0].max() + width + 2)
    z1, z2 = int(sxz[:, 1].min() - width - 2), int(sxz[:, 1].max() + width + 2)
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            d, i = tree.query((x + 0.5, z + 0.5))
            half = max(1.2, width / 2.0 + (value(x, z, 4.0, 4100 + seed) - 0.5) * 1.2)
            if d > half:
                continue
            floor = int(round(samples[i][2]))
            q = min(1.0, d / max(half, 0.5))
            roof = floor + max(3, int(round(height * (1.0 - 0.35 * q * q)
                                            + (value(x, z, 3.0, 4200 + seed) - 0.5) * 1.6)))
            for y in range(floor + 1, roof + 1):
                cut.air(x, y, z)
            _floor(w, cut, x, floor, z, 13 + seed)


def _squeeze(w, cut):
    """Five cells with a slab floor at 70 and the roof at 72: 1.5 blocks, crouching height. A cell before and after
    it with the same floor and the roof at 73, so one can crouch in and stand up out of it."""
    x1, x2, z = SQUEEZE
    for x in range(x1 - 1, x2 + 2):
        inner = x1 <= x <= x2
        cut.put(x, LEDGE_Y, z, "tuff_slab[type=bottom,waterlogged=false]")
        cut.air(x, LEDGE_Y + 1, z)
        if inner:
            cut.solid(x, LEDGE_Y + 2, z, "andesite")
        else:
            cut.air(x, LEDGE_Y + 2, z)
            cut.solid(x, LEDGE_Y + 3, z, "andesite")
        for side in (z - 1, z + 1):
            for y in range(LEDGE_Y, LEDGE_Y + (3 if inner else 4)):
                cut.solid(x, y, side, "tuff")
    cut.solid(x1 - 1, LEDGE_Y + 3, z, "andesite")


def _hall(w, cut, c0):
    """A cave room: its west part's floor at 70, its east part three lower; along the north side a scree of single
    steps between the two (the drop does no harm, the scree is the way back)."""
    hx, hz, rx, rz = HALL
    for x in range(int(hx - rx) - 1, int(hx + rx) + 2):
        for z in range(int(hz - rz) - 1, int(hz + rz) + 2):
            q = ((x + 0.5 - hx) / rx) ** 2 + ((z + 0.5 - hz) / rz) ** 2 + (value(x, z, 3.0, 4301) - 0.5) * 0.25
            if q > 1.0:
                continue
            floor = LEDGE_Y if x < HALL_DROP else LEDGE_Y - 3
            if z <= RAMP_Z[1] and x in RAMP:                              # the scree, and the hall's north edge with it
                floor = RAMP[x]
            roof = LEDGE_Y + 3 + max(0, int(round(3.4 * (1.0 - q) + (value(x, z, 2.5, 4303) - 0.5) * 1.4)))
            for y in range(floor + 1, roof + 1):
                cut.air(x, y, z)
            for y in range(LEDGE_Y - 3, floor):
                cut.solid(x, y, z, "tuff")
            _floor(w, cut, x, floor, z, 14)
    # bones on the lower floor, against the south wall
    _note(c0, "secret_bones", -378.6, LEDGE_Y - 2, -97.4, yaw=35.0)


def _feet(w, x, z, top):
    """The first cell of air over a floor in column x z, looking down from top through the rock."""
    y = top
    while y > 0 and w.name(x, y, z) not in OPEN:
        y -= 1
    while y > 0 and w.name(x, y - 1, z) in OPEN:
        y -= 1
    return y


def _dark_things(w, c0):
    """The long dark is still a cave, but someone stood here (round walk2, Robb: "die random stühle gern weg"): at its
    far bend, where a chair was, a figure now faces the rock with its back to whoever comes; further on a cold lamp
    stands on the floor that flickers."""
    y = _feet(w, -362, -117, 72)
    _note(c0, "secret_figure", -361.5, y, -116.6, yaw=180.0, body=((-362, y, -117), (-362, y + 1, -117)))
    y = _feet(w, -348, -100, 68)
    _note(c0, "secret_beacon", -347.4, y, -99.6, yaw=-40.0, glow=4)


# ------------------------------------------------------------------------------------------------- the wrong part
def _line(w, cut, cells, mapping=None, default="polished_andesite"):
    """The rock round a cut made smooth: every solid neighbour of the cells becomes its polished self."""
    for (x, y, z) in cells:
        for (ax, ay, az) in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
            p = (x + ax, y + ay, z + az)
            n = w.name(*p)
            if n in OPEN or p in cells:
                continue
            if mapping is None:
                st = POLISH.get(n)
                if st is None:
                    if n.startswith(("polished_", "smooth_", "deepslate_tiles", "tuff_bricks", "chiseled_")):
                        continue
                    st = default
            else:
                st = mapping(p, n)
                if st is None:
                    continue
            if n in CUT_OK or p in cut.mine:
                w.set(p[0], p[1], p[2], st)
                cut.mine.add(p)


def _bore(w, cut, c0):
    """Forty blocks due east, round: five wide and four high over a flat floor, its rock polished smooth."""
    xa, xb, zc, f = BORE
    cells = set()
    for x in range(xa, xb + 1):
        for y in range(f + 1, f + 5):
            for z in range(zc - 2, zc + 3):
                if (y - (f + 2)) ** 2 + (z - zc) ** 2 <= 6.25:
                    cut.air(x, y, z)
                    cells.add((x, y, z))
        for z in range(zc - 2, zc + 3):
            cut.put(x, f, z, "polished_tuff")
    _line(w, cut, cells)
    for (x, wall) in ((-325, -1), (-316, 1), (-308, -1), (-301, 1)):     # tallies, scratched at eye height
        fz = zc - 2.0 if wall < 0 else zc + 3.0
        _note(c0, "secret_tally", x + 0.5, f + 1, fz, yaw=0.0 if wall < 0 else 180.0, up=0.85, flush=True)
    for (x, side) in ((-318, 1), (-304, -1)):                            # cold lamps at the wall's foot, flickering
        _note(c0, "secret_beacon", x + 0.5, f + 1, zc + 1.5 * side + 0.5, yaw=0.0, glow=4)
    _light(w, xb - 1, f + 3, zc, 4)                                      # the faint light at its end


def _chair_room(w, cut, c0):
    """A cube cut in the rock: a chair before the east wall, where a door stands flat on the rock; a lantern gone
    out at the chair's foot; the north wall scratched full of tallies; over the door a glyph."""
    x1, x2, z1, z2, f = CHAIR
    cells = set()
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            for y in range(f + 1, f + 6):
                cut.air(x, y, z)
                cells.add((x, y, z))
            cut.put(x, f, z, "polished_tuff")
    (pa, pb), (qa, qb) = PASSAGE
    for x in (pa, pb):
        for z in range(qa, qb + 1):
            for y in range(f + 1, f + 4):
                cut.air(x, y, z)
                cells.add((x, y, z))
            cut.put(x, f, z, "polished_tuff")
    _line(w, cut, cells)
    mz = (z1 + z2) / 2.0 + 0.5
    _note(c0, "secret_door", x2 + 1.0, f + 1, mz, yaw=90.0, flush=True)
    # round walk2 (Robb: "der raum mit tür und dem stuhl etwas anders"): no chair. Something stands before the
    # scratched wall with its back to the room, and a cold lamp flickers at the door's foot
    fx = (x1 + x2) // 2
    _note(c0, "secret_figure", fx + 0.5, f + 1, z1 + 1.4, yaw=180.0, body=((fx, f + 1, z1 + 1), (fx, f + 2, z1 + 1)))
    _note(c0, "secret_beacon", x2 - 0.6, f + 1, mz + 1.4, yaw=0.0, glow=5)
    _note(c0, "secret_tally_wall", (x1 + x2) / 2.0 + 0.5, f + 1, z1 + 0.0, yaw=0.0, up=0.55, flush=True)
    _note(c0, "secret_glyph", x2 + 1.0, f + 1, mz, yaw=90.0, up=2.75, flush=True)
    _light(w, x1, f + 5, z2, 3)


def _spiral(w, cut, c0):
    """A helix round a pillar of dressed tuff: the ring of cells 2.6 to 5.3 out from the axis, each at the floor its
    angle gives (half a block a step), four blocks of air over it, polished tuff round it. It starts north, where the
    passage comes in, and ends west, where the corridor goes on."""
    cx, cz = SPIRAL
    per = (SPIRAL_TOP - SPIRAL_FOOT) / (SPIRAL_TO - 20.0 - SPIRAL_FROM)  # floor per degree (reaches the foot at 620)
    ring = []
    for x in range(int(cx) - 7, int(cx) + 7):
        for z in range(int(cz) - 7, int(cz) + 7):
            dx, dz = x + 0.5 - cx, z + 0.5 - cz
            r = math.hypot(dx, dz)
            if 2.6 < r <= SPIRAL_OUT:
                ring.append((x, z, math.degrees(math.atan2(dx, -dz)) % 360.0))
    cells, floors = set(), {}
    for (x, z, a) in ring:
        for k in (-1, 0, 1, 2):
            u = a + 360.0 * k
            if not (SPIRAL_FROM <= u <= SPIRAL_TO):
                continue
            s = max(SPIRAL_FOOT, SPIRAL_TOP - (u - SPIRAL_FROM) * per)
            s = round(s * 2.0) / 2.0
            if s == int(s):
                fb, state = int(s) - 1, "polished_tuff"
            else:
                fb, state = int(math.floor(s)), "polished_tuff_slab[type=bottom,waterlogged=false]"
            for y in range(fb + 1, fb + 5):
                cut.air(x, y, z)
                cells.add((x, y, z))
            floors[(x, fb, z)] = state
    for (x, fb, z), state in floors.items():
        cut.put(x, fb, z, state)
        cells.discard((x, fb, z))

    def dressed(p, n):
        dx, dz = p[0] + 0.5 - cx, p[2] + 0.5 - cz
        if math.hypot(dx, dz) <= 2.6:
            return "chiseled_tuff_bricks" if p[1] % 6 == 0 else "tuff_bricks"   # the pillar, banded
        if (p[0], p[1], p[2]) in floors:
            return None
        return "polished_tuff"
    _line(w, cut, cells, dressed)
    # round walk2 (Robb: "die wendeltreppe erkenntlicher"): a cold lamp on the rim every half turn, seen from above
    for u in (60.0, 240.0, 420.0, 600.0):
        s = round(max(SPIRAL_FOOT, SPIRAL_TOP - (u - SPIRAL_FROM) * per) * 2.0) / 2.0
        ang = math.radians(u)
        bx, bz = cx + (SPIRAL_OUT - 0.45) * math.sin(ang), cz - (SPIRAL_OUT - 0.45) * math.cos(ang)
        _note(c0, "secret_beacon", bx, int(math.floor(s)), bz, yaw=0.0, up=s - math.floor(s), glow=5)
    # two glyphs on the pillar's flat east and west faces (three out from the axis), facing out: one on the first
    # turn, one at the foot by the corridor
    for (u, side) in ((90.0, 1), (630.0, -1)):
        s = round(max(SPIRAL_FOOT, SPIRAL_TOP - (u - SPIRAL_FROM) * per) * 2.0) / 2.0
        _note(c0, "secret_glyph", cx + 3.0 * side, int(math.floor(s)), cz, yaw=-90.0 * side,
              up=s - math.floor(s) + 0.9, flush=True)


def _corridor(w, cut, c0):
    """Ninety-four blocks due west, three wide and three high, dark stone squared off: polished deepslate round a
    floor of deepslate tiles. Glyphs at long, uneven intervals; about halfway the figure stands in it, facing east,
    in a little light that comes from nothing."""
    xa, xb, zc, f = CORRIDOR
    cells = set()
    for x in range(xb, xa + 1):
        for z in range(zc - 1, zc + 2):
            for y in range(f + 1, f + 4):
                cut.air(x, y, z)
                cells.add((x, y, z))
            cut.put(x, f, z, "deepslate_tiles")

    def dark(p, n):
        return "deepslate_tiles" if p[1] == f else "polished_deepslate"
    _line(w, cut, cells, dark)
    for (x, side) in ((-311, -1), (-352, 1), (-371, -1)):
        fz = zc - 1.0 if side < 0 else zc + 2.0
        _note(c0, "secret_glyph", x + 0.5, f + 1, fz, yaw=0.0 if side < 0 else 180.0, up=0.8, flush=True)
    fx = -336
    _note(c0, "secret_figure", fx + 0.5, f + 1, zc + 0.5, yaw=-90.0, body=((fx, f + 1, zc), (fx, f + 2, zc)))
    _light(w, fx, f + 3, zc, 4)


def _room(w, cut, c0):
    """White: walls, floor and ceiling of concrete and quartz, a grey edge round the floor, pilasters; the round
    window in the west wall (glass in the wall, a recess outside it in the cliff); the door in the east wall where
    the corridor ends. Then its things."""
    x1, x2, z1, z2, f = ROOM
    top = f + 6                                                          # the ceiling block (air f+1 .. f+5)
    for x in range(x1 - 1, x2 + 2):
        for z in range(z1 - 1, z2 + 2):
            for y in range(f, top + 1):
                inside = x1 <= x <= x2 and z1 <= z <= z2
                if inside and f < y < top:
                    cut.air(x, y, z)
                    continue
                edge = (x in (x1 - 1, x2 + 1)) + (z in (z1 - 1, z2 + 1)) + (y in (f, top))
                if y == f and inside:
                    pad = any(px <= x <= px + 2 and pz <= z <= pz + 2 for (px, pz) in PADS)
                    rim = x in (x1, x2) or z in (z1, z2)
                    st = "smooth_quartz" if pad else ("light_gray_concrete" if rim else "white_concrete")
                elif edge >= 2:
                    st = "light_gray_concrete"
                elif z in (z1 - 1, z2 + 1) and (x - x1) % 3 == 2 and y < top:
                    st = "smooth_quartz"                                 # the pilasters
                else:
                    st = "white_concrete"
                cut.put(x, y, z, st)
    za, zb, ya, yb = WINDOW
    for z in range(za, zb + 1):
        for y in range(ya, yb + 1):
            cut.put(x1 - 1, y, z, "glass")
            cut.air(x1 - 2, y, z)                                        # the recess in the cliff outside
    for z in range(CORRIDOR[2] - 1, CORRIDOR[2] + 2):                    # the door: the corridor's own section
        for y in range(f + 1, f + 4):
            cut.air(x2 + 1, y, z)
    mx, mz = (x1 + x2) / 2.0 + 0.5, (z1 + z2) / 2.0 + 0.5               # -393.5, -78.5
    cx, cz = int(math.floor(mx)), int(math.floor(mz))
    core_body = [(cx + a, f + 1, cz + b) for a in (-1, 0, 1) for b in (-1, 0, 1)] + [(cx, f + 2, cz), (cx, f + 3, cz)]
    _note(c0, "secret_core", mx, f + 1, mz, yaw=0.0, body=core_body, glow=15)
    import secret_props as SP
    _note(c0, "secret_core_ring", mx, f + 1, mz, yaw=0.0, up=SP.CORE_Y)
    _note(c0, "secret_pod", x1 + 1.5, f + 1, z1 + 1.0, yaw=0.0, glow=11,
          body=[(x1 + 1, f + y, z1 + 1) for y in (1, 2, 3)])
    _note(c0, "secret_terminal", x1 + 1.5, f + 1, z2 + 0.5, yaw=180.0, glow=10, body=[(x1 + 1, f + 1, z2)])
    _note(c0, "secret_porthole", x1 + 0.0, (WINDOW[2] + WINDOW[3]) // 2, (WINDOW[0] + WINDOW[1]) / 2.0 + 0.5,
          yaw=-90.0, up=0.5, flush=True)
    for px in (x1 + 2.5, mx, x2 - 1.5):
        _note(c0, "secret_panel_light", px, top, mz, yaw=0.0, glow=13, flush=True)
    for px in (mx - 1.0, mx + 2.0):                                      # the strips where floor meets wall
        _note(c0, "secret_strip", px, f + 1, z1 + 0.0, yaw=0.0, flush=True)
        _note(c0, "secret_strip", px, f + 1, z2 + 1.0, yaw=180.0, flush=True)
    # the cables from the plinth to the pod and to the terminal
    for (tx, tz) in ((x1 + 1.5, z1 + 1.4), (x1 + 1.5, z2 - 0.4)):
        sx, sz = mx - 0.9, mz + (-0.6 if tz < mz else 0.6)
        yaw = math.degrees(math.atan2(-(tx - sx), tz - sz))
        _note(c0, "secret_cable", (sx + tx) / 2.0, f + 1, (sz + tz) / 2.0, yaw=round(yaw, 1), flush=True)
    _note(c0, "secret_chair", x1 + 1.5, f + 1, mz, yaw=90.0, body=((x1 + 1, f + 1, int(math.floor(mz))),))
    _note(c0, "secret_portal", x2 + 1.0, f + 1, mz, yaw=90.0, flush=True)
    _note(c0, "secret_vent", mx + 2.0, f + 1, z1 + 0.0, yaw=0.0, up=3.3, flush=True)
    _note(c0, "secret_vent", mx - 1.0, f + 1, z2 + 1.0, yaw=180.0, up=3.3, flush=True)


def _walk_length():
    """The way's length in blocks along its middle (for the record)."""
    n = (GALLERY[1] - GALLERY[0]) + 6                                    # the gully and the gallery
    for pts in (FISSURE, DARK):
        n += sum(math.hypot(b[0] - a[0], b[2] - a[2]) for a, b in zip(pts, pts[1:]))
    n += (SQUEEZE[1] - SQUEEZE[0] + 3) + 2 * HALL[2]
    n += (BORE[1] - BORE[0]) + (CHAIR[1] - CHAIR[0]) + 4
    n += (SPIRAL_TO - SPIRAL_FROM) / 360.0 * 2 * math.pi * 3.45
    n += (CORRIDOR[0] - CORRIDOR[1]) + (ROOM[1] - ROOM[0])
    return int(round(n))
