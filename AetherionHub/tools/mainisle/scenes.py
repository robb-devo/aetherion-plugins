"""The main island's scenes: what moves by the world's clock (round islelife, docs/mainisland/life2/SCENES.md).

  python3 scenes.py <built out dir> [<write dir>]                    scenes.json and config/scenes-roles.json
  python3 scenes.py <built out dir> <write dir> --look [--dump d]    pictures of every scene at a few moments
                                                                     (<write dir>/scenes-look/*.png)

build(out_dir, write_dir) is what places.py calls. It reads the built island (isle.json's marks, notes, buildings and
lamps, props.json, decor.json, the block dump through check.Dump) and writes

  <write dir>/scenes.json                AetherionCore's world.scene plays it (the world folder, next to decor.json;
                                         export.py and graft.py carry it like decor.json)
  <write dir>/config/scenes-roles.json   the people's half: every scene role's posts and hours, for life.py

Every scene is a pure function of the world's clock: ticks of the day (0 = 06:00, 6000 noon, 12000 18:00, 18000
midnight), a scene of several days counts its own cycle (days x 24000). A rig is a group of item displays at one
point (its keys: tick, x, y, z, yaw, pitch); each part shows a model of scene_props / world_props at its own
translation, rotation and scale in the rig's frame (yaw 0 faces south, +z; the frame's x is the thing's left).

The scenes (PLAN.md, event numbers): 4 the street lamps by the hour and the two lamplighters' rounds, 1 the trade cog
at the crane's berth, 3 the Gullrest boats, 2 the shipwright's smack (only where its slip is clear), 11 the Seawatch
Light, 12 the summit bell at noon, 5 the stall covers at night, 15 Moss's fire. Not here (SCENES.md says why): 8 the
Clucksworth field, 13 the carter, 10 the mine carts.
"""
import json
import math
import os
import sys
import zlib

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
ITEMS = os.path.normpath(os.path.join(HERE, "..", "..", "..", "AetherionItems", "tools"))
if ITEMS not in sys.path:
    sys.path.append(ITEMS)

import plan as P                                                    # noqa: E402
import scene_props as SP                                            # noqa: E402

DAY = 24000
ITEM = "minecraft:turtle_scute"
WATER = 62.875                                                      # the bay's surface (its top water block is P.SEA)
RANGE = 144                                                         # a scene is played while someone is this near
_world = None


def world():
    """world_props.json: every world prop's code, foot and lights (scene props included)."""
    global _world
    if _world is None:
        with open(os.path.join(ITEMS, "world_props.json"), encoding="utf-8") as fh:
            _world = json.load(fh)
    return _world


def cmd(name):
    return world()[name]["cmd"]


def foot(name):
    return world()[name].get("foot", 0)


# ------------------------------------------------------------------------------------------------ rotations
# Quaternions (x, y, z, w) as JOML and scenes.json have them; right-handed, y up.

def q_axis(axis, deg):
    h = math.radians(deg) / 2.0
    s, c = math.sin(h), math.cos(h)
    return {"x": (s, 0.0, 0.0, c), "y": (0.0, s, 0.0, c), "z": (0.0, 0.0, s, c)}[axis]


def q_mul(a, b):
    """a * b: b is applied first."""
    ax, ay, az, aw = a
    bx, by, bz, bw = b
    return (aw * bx + ax * bw + ay * bz - az * by,
            aw * by - ax * bz + ay * bw + az * bx,
            aw * bz + ax * by - ay * bx + az * bw,
            aw * bw - ax * bx - ay * by - az * bz)


def q_rot(q, v):
    x, y, z, w = q
    vx, vy, vz = v
    cx, cy, cz = y * vz - z * vy, z * vx - x * vz, x * vy - y * vx
    ccx, ccy, ccz = y * cz - z * cy, z * cx - x * cz, x * cy - y * cx
    return (vx + 2.0 * (w * cx + ccx), vy + 2.0 * (w * cy + ccy), vz + 2.0 * (w * cz + ccz))


def q_inv(q):
    return (-q[0], -q[1], -q[2], q[3])


def q_entity(yaw, pitch=0.0):
    """An entity's rotation as the client draws a display: rotationYXZ(-yaw, pitch, 0)."""
    return q_mul(q_axis("y", -yaw), q_axis("x", pitch))


def q_between(u, v):
    """The shortest rotation that turns the unit vector u into the unit vector v."""
    d = u[0] * v[0] + u[1] * v[1] + u[2] * v[2]
    if d < -0.999999:
        axis = (0.0, 0.0, 1.0) if abs(u[0]) > 0.5 else (1.0, 0.0, 0.0)
        c = (u[1] * axis[2] - u[2] * axis[1], u[2] * axis[0] - u[0] * axis[2], u[0] * axis[1] - u[1] * axis[0])
        n = math.sqrt(sum(k * k for k in c))
        return (c[0] / n, c[1] / n, c[2] / n, 0.0)
    c = (u[1] * v[2] - u[2] * v[1], u[2] * v[0] - u[0] * v[2], u[0] * v[1] - u[1] * v[0])
    q = (c[0], c[1], c[2], 1.0 + d)
    n = math.sqrt(sum(k * k for k in q))
    return tuple(k / n for k in q)


def yaw_of(dx, dz):
    """The yaw that faces the world direction (dx, dz): 0 south (+z), 90 west, -90 east, 180 north."""
    return math.degrees(math.atan2(-dx, dz))


def facing(yaw):
    a = math.radians(yaw)
    return -math.sin(a), math.cos(a)


def turn(a, b):
    """The shortest signed turn from yaw a to yaw b (positive: to the right)."""
    d = (b - a) % 360.0
    return d - 360.0 if d > 180.0 else d


def in_poly(x, z, poly):
    inside = False
    j = len(poly) - 1
    for i in range(len(poly)):
        xi, zi = poly[i]
        xj, zj = poly[j]
        if (zi > z) != (zj > z) and x < (xj - xi) * (z - zi) / (zj - zi) + xi:
            inside = not inside
        j = i
    return inside


def within(t, a, b, size=DAY):
    """t in [a, b) on a ring of `size` ticks (a > b wraps; a == b is empty), as SceneClock.within."""
    t, a, b = t % size, a % size, b % size
    if a == b:
        return False
    return a <= t < b if a < b else (t >= a or t < b)


def in_windows(t, spans, size=DAY):
    """t inside any of the windows [a, b) of a flat list (a, b, a, b, ...), as SceneClock.Windows; no list: always."""
    if not spans:
        return True
    return any(within(t, spans[i], spans[i + 1], size) for i in range(0, len(spans) - 1, 2))


def r3(v, k=3):
    return [round(float(c), k) for c in v]


# ------------------------------------------------------------------------------------------------ rigs
class Rig:
    """A group of item displays at one point that moves as one (SceneBook.Rig)."""

    def __init__(self, rid, show=None, every=3, spin=0.0, rock=None):
        self.id = rid
        self.keys = []
        self.parts = []
        self.seats = []
        self.show = show
        self.every = every
        self.spin = spin
        self.rock = rock
        self.size = DAY

    def key(self, t, x, y, z, yaw=0.0, pitch=0.0):
        self.keys.append((int(round(t)), float(x), float(y), float(z), float(yaw), float(pitch)))
        return self

    def track(self, keys):
        for k in keys:
            self.key(*k)
        return self

    def part(self, model, t=(0.0, 0.0, 0.0), q=(0.0, 0.0, 0.0, 1.0), s=1.0, looks=None, **kw):
        """One display. model: a world prop's name (or None with looks); looks: [(tick, name or None)]."""
        p = {"cmd": cmd(model) if model else 0, "t": tuple(t), "q": tuple(q), "s": s}
        if looks is not None:
            p["looks"] = [(int(tk), cmd(n) if n else 0) for tk, n in looks]
        p.update(kw)
        self.parts.append(p)
        return p

    def seat(self, t, yaw=0.0, out=None):
        self.seats.append({"t": tuple(t), "yaw": yaw, "out": out})

    def pose(self, tick):
        """(x, y, z, yaw, pitch) at a tick of the scene's cycle: SceneClock.Track, spin and rock as the engine."""
        ks = sorted(self.keys)
        if not ks:
            p = [0.0, 0.0, 0.0, 0.0, 0.0]
        elif tick <= ks[0][0]:
            p = list(ks[0][1:])
        elif tick >= ks[-1][0]:
            p = list(ks[-1][1:])
        else:
            for a, b in zip(ks, ks[1:]):
                if a[0] <= tick <= b[0]:
                    f = 0.0 if b[0] == a[0] else (tick - a[0]) / float(b[0] - a[0])
                    p = [a[i] + (b[i] - a[i]) * f for i in (1, 2, 3)]
                    p.append(a[4] + turn(a[4], b[4]) * f)
                    p.append(a[5] + (b[5] - a[5]) * f)
                    break
        if self.spin:
            p[3] = p[3] + self.spin * tick
        if self.rock and in_windows(tick, self.rock.get("hours"), self.size):
            p[4] += self.rock["deg"] * math.sin(2.0 * math.pi * (tick % self.rock["period"]) / self.rock["period"])
        return p

    def doc(self):
        out = {"id": self.id, "keys": [round(v, 3) if i % 6 else int(v) for k in sorted(self.keys)
                                       for i, v in enumerate(k)]}
        if self.show:
            out["show"] = list(self.show)
        if self.every != 3:
            out["every"] = self.every
        if self.spin:
            out["spin"] = self.spin
        if self.rock:
            out["rock"] = {k: (list(v) if isinstance(v, (list, tuple)) else v) for k, v in self.rock.items()
                           if v is not None}
        parts = []
        for p in self.parts:
            e = {}
            if "looks" in p:
                e["looks"] = [[t, c] for t, c in p["looks"]]
            else:
                e["cmd"] = p["cmd"]
            e["t"] = r3(p["t"])
            if tuple(round(c, 5) for c in p["q"]) != (0.0, 0.0, 0.0, 1.0):
                e["q"] = r3(p["q"], 5)
            s = p["s"]
            e["s"] = round(float(s), 4) if not isinstance(s, (list, tuple)) else r3(s, 4)
            for k in ("view", "bright", "every", "hours"):
                if p.get(k) is not None:
                    e[k] = list(p[k]) if isinstance(p[k], (list, tuple)) else p[k]
            if p.get("frames"):
                e["frames"] = [{"t": r3(f["t"]), "q": r3(f["q"], 5),
                                "s": round(float(f["s"]), 4) if not isinstance(f["s"], (list, tuple)) else r3(f["s"], 4)}
                               for f in p["frames"]]
            parts.append(e)
        out["parts"] = parts
        if self.seats:
            out["seats"] = [dict({"t": r3(s["t"]), "yaw": s["yaw"]}, **({"out": list(s["out"])} if s["out"] else {}))
                            for s in self.seats]
        return out

    def looks_at(self, p, tick):
        """The code a part shows at a tick (0: none), as SceneClock.Steps."""
        if "looks" not in p:
            return p["cmd"]
        ls = sorted(p["looks"])
        cur = ls[-1][1]
        for t, c in ls:
            if tick >= t:
                cur = c
        return cur

    def most(self):
        return len(self.parts)


def frame_of(p, tick, size=DAY):
    """The frame a working part is in at a tick, or -1 (SceneEngine.frameOf)."""
    if not p.get("frames") or not p.get("every"):
        return -1
    if p.get("hours") and not in_windows(tick, p["hours"], size):
        return -1
    return (tick // p["every"]) % len(p["frames"])


def shape_part(rig, name, q=(0.0, 0.0, 0.0, 1.0), at=(0.0, 0.0, 0.0), looks=None, shapes=None, **kw):
    """A part drawn by scene_props.Shape: its frame lands on the rig's frame turned by q and moved by `at` (shapes:
    the SHAPES table of another model module, walk_props' for the crane's head)."""
    centre, scale = (shapes or SP.SHAPES)[name]
    t = q_rot(q, centre)
    return rig.part(None if looks else name, t=(t[0] + at[0], t[1] + at[1], t[2] + at[2]), q=q, s=scale,
                    looks=looks, **kw)


def prop_part(rig, name, at, q=(0.0, 0.0, 0.0, 1.0), s=1.0, looks=None, **kw):
    """A world prop standing with its foot at `at` (rig frame), turned by q, at scale s."""
    up = q_rot(q, (0.0, (8.0 - foot(name)) / 16.0 * s, 0.0))
    return rig.part(None if looks else name, t=(at[0] + up[0], at[1] + up[1], at[2] + up[2]), q=q, s=s, looks=looks,
                    **kw)


class Path:
    """A rig's way: straight runs, turns about a centre, turns on the spot, slides and waits; keys every few blocks.
    `yaw` is the heading of the thing (where its bow points); the rig's yaw is heading + off."""

    def __init__(self, t, x, y, z, yaw, off=0.0):
        self.t, self.x, self.y, self.z, self.yaw, self.pitch, self.off = float(t), x, y, z, yaw, 0.0, off
        self.keys = []
        self._key()

    def _key(self):
        k = (int(round(self.t)), self.x, self.y, self.z, self.yaw + self.off, self.pitch)
        if self.keys and self.keys[-1][0] == k[0]:
            self.keys[-1] = k
        else:
            self.keys.append(k)

    def wait(self, until):
        if until > self.t:
            self.t = float(until)
            self._key()
        return self

    def pivot(self, yaw, rate):
        """Turn on the spot to yaw (the short way) at rate degrees a tick."""
        d = turn(self.yaw, yaw)
        n = max(1, int(abs(d) // 30) + 1)
        for i in range(1, n + 1):
            self.t += abs(d) / rate / n
            self.yaw += d / n
            self._key()
        return self

    def run(self, x, z, speed, rate=1.0, step=4.0):
        """Straight to (x, z), the bow along the way (turning on the spot first if it must), speed blocks a tick."""
        dx, dz = x - self.x, z - self.z
        dist = math.hypot(dx, dz)
        if dist < 1e-6:
            return self
        h = yaw_of(dx, dz)
        if abs(turn(self.yaw, h)) > 0.5:
            self.pivot(h, rate)
        self.yaw = self.yaw + turn(self.yaw, h)
        n = max(1, int(dist // step) + 1)
        x0, z0 = self.x, self.z
        for i in range(1, n + 1):
            self.x, self.z = x0 + dx * i / n, z0 + dz * i / n
            self.t += dist / speed / n
            self._key()
        return self

    def arc(self, deg, r, speed, step=7.5):
        """Turn by deg (positive: to the right) on a circle of radius r."""
        a = math.radians(self.yaw)
        side = (-math.cos(a), -math.sin(a)) if deg > 0 else (math.cos(a), math.sin(a))
        cx, cz = self.x + r * side[0], self.z + r * side[1]
        n = max(1, int(abs(deg) // step) + 1)
        y0 = self.yaw
        for i in range(1, n + 1):
            yw = y0 + deg * i / n
            b = math.radians(yw)
            s2 = (-math.cos(b), -math.sin(b)) if deg > 0 else (math.cos(b), math.sin(b))
            self.x, self.z = cx - r * s2[0], cz - r * s2[1]
            self.yaw = yw
            self.t += abs(math.radians(deg)) * r / speed / n
            self._key()
        return self

    def slide(self, x, y, z, ticks, pitch=None):
        """Move to (x, y, z) in so many ticks without turning (a launch, a drift, a warp off the quay)."""
        self.x, self.y, self.z = x, y, z
        if pitch is not None:
            self.pitch = pitch
        self.t += ticks
        self._key()
        return self


# ------------------------------------------------------------------------------------------------ the island
class Isle:
    """What the scenes read of the built island."""

    def __init__(self, out_dir, log=print):
        import check
        self.out = out_dir
        self.log = log
        self.d = check.Dump(out_dir)
        self.isle = self.d.isle
        self.marks = self.isle.get("marks", {})
        with open(os.path.join(out_dir, "decor.json"), encoding="utf-8") as fh:
            self.decor = json.load(fh)
        path = os.path.join(out_dir, "props.json")
        self.props = json.load(open(path, encoding="utf-8"))["props"] if os.path.isfile(path) else []
        self.buildings = {b["id"]: b for b in self.isle.get("buildings", [])}
        self.warnings = []

    def warn(self, text):
        self.warnings.append(text)
        self.log("scenes: WARN " + text)

    def name(self, x, y, z):
        return self.d.name(int(math.floor(x)), int(math.floor(y)), int(math.floor(z)))

    def free(self, x, y, z):
        return self.d.free(int(math.floor(x)), int(math.floor(y)), int(math.floor(z)))

    def floor_ok(self, x, y, z):
        n = self.d.name(x, y, z)
        return not self.d.free(x, y, z) and n not in ("water", "lava", "barrier") and not n.endswith(("_fence",
                                                                                                        "_wall"))

    def stand(self, x, y, z, reach=3, toward=None):
        """The nearest cell to (x, y, z) a person stands in (a floor, two cells of room): its centre, or None."""
        bx, by, bz = int(math.floor(x)), int(math.floor(y)), int(math.floor(z))
        best = None
        for dy in (0, -1, 1, -2, 2, -3, 3, -4):
            for dx in range(-reach, reach + 1):
                for dz in range(-reach, reach + 1):
                    cx, cy, cz = bx + dx, by + dy, bz + dz
                    if not (self.d.free(cx, cy, cz) and self.d.free(cx, cy + 1, cz) and self.floor_ok(cx, cy - 1, cz)):
                        continue
                    if self.d.name(cx, cy, cz) == "light" and toward is None:
                        pass
                    score = math.hypot(cx + 0.5 - x, cz + 0.5 - z) + 0.6 * abs(cy - y)
                    if best is None or score < best[0]:
                        best = (score, [cx + 0.5, cy, cz + 0.5])
        return best[1] if best else None

    def decor_at(self, name, x, z, r=1.0):
        """The decor props of a model near (x, z)."""
        c = cmd(name)
        return [p for p in self.decor["props"] if p["cmd"] == c and math.hypot(p["x"] - x, p["z"] - z) <= r]

    def clear(self, cells):
        """The cells (x, y, z) that hold a block (not air, light, plants, water)."""
        return [c for c in cells if not self.d.free(*c) and self.d.name(*c) != "water"]

    def hull_hits(self, rig, box, ticks, step=40):
        """Sample a moving hull (box in the rig frame: x0, x1, y0, y1, z0, z1) along its track: (tick, x, y, z) of
        every block it would pass through (water and air are fine)."""
        hits = []
        x0, x1, y0, y1, z0, z1 = box
        for t in range(ticks[0], ticks[1], step):
            x, y, z, yaw, pitch = rig.pose(t)
            q = q_entity(yaw, pitch)
            for lx in frange(x0, x1, 0.9):
                for ly in frange(y0, y1, 0.9):
                    for lz in frange(z0, z1, 0.9):
                        w = q_rot(q, (lx, ly, lz))
                        cx, cy, cz = int(math.floor(x + w[0])), int(math.floor(y + w[1])), int(math.floor(z + w[2]))
                        if not self.d.free(cx, cy, cz) and self.d.name(cx, cy, cz) not in ("water", "kelp",
                                                                                           "kelp_plant", "seagrass",
                                                                                           "tall_seagrass"):
                            hits.append((t, cx, cy, cz, self.d.name(cx, cy, cz)))
        return hits


def frange(a, b, step):
    n = max(1, int(math.ceil((b - a) / step)))
    return [a + (b - a) * i / n for i in range(n + 1)]


def h32(*v):
    return zlib.crc32(("%s" % (v,)).encode()) & 0xFFFFFFFF


class Book:
    """scenes.json and the roles, as they are made."""

    def __init__(self):
        self.lamps = []
        self.scenes = []
        self.roles = []
        self.notes = []

    def role(self, scene, role, npc, posts, note=""):
        self.roles.append({"scene": scene, "role": role, "npc": npc, "posts": posts, "note": note})

    def doc(self):
        out = {"version": 1, "item": ITEM, "lamps": self.lamps, "scenes": []}
        for s in self.scenes:
            e = {k: v for k, v in s.items() if k not in ("rigs", "_rigs")}
            e["rigs"] = [r.doc() for r in s["_rigs"]]
            out["scenes"].append(e)
        return out


def post(key, at, yaw, hours, acts, pose="stand", **kw):
    p = {"key": key, "at": r3(at, 2), "yaw": round(float(yaw), 1), "acts": list(acts),
         "hours": [int(hours[0]) % DAY, int(hours[1]) % DAY], "pose": pose}
    p.update(kw)
    return p


def face(at, target):
    return round(yaw_of(target[0] - at[0], target[2] - at[2]), 1)


def scene(book, sid, name, at, rigs, days=1, range_=RANGE, **kw):
    s = {"id": sid, "name": name, "at": r3(at, 2), "range": range_, "days": days, "_rigs": rigs}
    for r in rigs:
        r.size = days * DAY
    for k, v in kw.items():
        if v:
            s[k] = v
    book.scenes.append(s)
    return s


# ------------------------------------------------------------------------------------------------ 4 the lamps
WALK = 0.06                    # a lamplighter's walk, blocks a tick of the straight line (LifeDirector walks 0.075
                               # on the path, about 1.25 times the straight line)
WORK = 60                      # ticks at each lamp: the pole up, the wick, the pole down
ROUND_MOST = 16                # lamps on one round at most
ROUND_ON, ROUND_OFF = 11800, 22200   # the rounds start before dusk and before first light
ROUND_SPAN = 2300              # and end this much later (by 20:00 and 06:30): the lamps it cannot reach by then are
                               # the town's, lit in a short spread
SLACK = 240                    # a lamp on a round lights (or goes out) by itself this long after the lamplighter's turn
TOWN_ON, TOWN_OFF, TOWN_SPREAD = 12300, 23000, 500
ROAD_ON, ROAD_OFF, ROAD_PER_BLOCK, ROAD_MOST = 12400, 23700, 4, 1800
NOT_ROOF = ("_leaves", "_log", "_wood", "_fence", "_wall", "chain")


def road_hours(dist):
    """A road lamp's hours by its distance from the nearest town gate: the dusk wave runs outwards, the dawn wave
    back in (the farthest lamps go out first)."""
    w = min(ROAD_MOST, int(ROAD_PER_BLOCK * dist))
    return ROAD_ON + w, ROAD_OFF - w // 2


def _light_state(I, c):
    s = I.d.state(*c)
    return "minecraft:" + s


def lamp_cells(I, mark, prop):
    """The light blocks of one street lamp: where its model's lanterns glow (props.glow's cells, or one beside), or
    its own cell. [(x, y, z)], best first."""
    m = world().get(prop["kind"], {})
    s, yaw = prop["scale"], prop["yaw"]
    raised = prop["lift"] - (8.0 - m.get("foot", 0)) / 16.0 * s
    want = []
    for (cx, cy, cz) in m.get("lights", []):
        a = math.radians(-yaw)
        r_, f_ = (cx - 8.0) / 16.0 * s, (cz - 8.0) / 16.0 * s
        dx, dz = r_ * math.cos(a) + f_ * math.sin(a), -r_ * math.sin(a) + f_ * math.cos(a)
        base = (int(math.floor(prop["x"] + dx)), int(math.floor(prop["y"] + (cy - m.get("foot", 0)) / 16.0 * s + raised)),
                int(math.floor(prop["z"] + dz)))
        for (ax, ay, az) in ((0, 0, 0), (0, 1, 0), (0, -1, 0), (1, 0, 0), (-1, 0, 0), (0, 0, 1), (0, 0, -1)):
            c = (base[0] + ax, base[1] + ay, base[2] + az)
            if I.d.name(*c) == "light":
                if c not in want:
                    want.append(c)
                break
    own = (mark["x"], mark["y"], mark["z"])
    if not want and I.d.name(*own) == "light":
        want.append(own)
    return want


def _sky(I, x, y, z, reach=64):
    """Nothing but air, plants and the crowns of trees over the cell up to `reach` blocks."""
    for k in range(0, reach):
        if not I.d.inside(x, y + k, z):
            return True
        b = I.d.name(x, y + k, z)
        if not I.d.free(x, y + k, z) and b != "water" and not b.endswith(NOT_ROOF):
            return False
    return True


def covered(I, x, y, z, reach=3):
    """Under rock or deep inside (the mine, the crypt, an arcade's gallery): no cell of open sky within `reach`
    blocks at the lamp's height. A wall lamp under the jetty of a house sees the sky over the street before it."""
    for r in range(0, reach + 1):
        for dx in range(-r, r + 1):
            for dz in range(-r, r + 1):
                if max(abs(dx), abs(dz)) != r:
                    continue
                for dy in (0, -1):
                    c = (x + dx, y + dy, z + dz)
                    if I.d.free(*c) and _sky(I, c[0], c[1] + 1, c[2]):
                        return False
    return True


def _tour(items, start):
    """Nearest neighbour order from the item nearest to start (x, z)."""
    left = list(items)
    if not left:
        return []
    cur = min(left, key=lambda e: math.hypot(e["stand"][0] - start[0], e["stand"][2] - start[1]))
    out = [cur]
    left.remove(cur)
    while left:
        cur = min(left, key=lambda e: math.hypot(e["stand"][0] - out[-1]["stand"][0], e["stand"][2] - out[-1]["stand"][2]))
        out.append(cur)
        left.remove(cur)
    return out


def _timed(tour):
    """The first lamps of a tour the lamplighter gets round before the round's end (ROUND_SPAN)."""
    out, t, prev = [], 0.0, None
    for e in tour:
        st = e["stand"]
        walk = 0.0 if prev is None else math.hypot(st[0] - prev[0], st[2] - prev[2]) / WALK
        if out and t + walk + WORK > ROUND_SPAN:
            break
        t += walk + WORK
        out.append(e)
        prev = st
    return out


def _pair(I):
    """Each lamp mark with its prop (props.json writes one prop per lamp mark, in the marks' order)."""
    marks = I.isle.get("lamps", [])
    props = [p for p in I.props if p.get("src") == "lamp"]
    out = []
    if len(props) == len(marks):
        for m, p in zip(marks, props):
            if math.hypot(p["x"] - m["x"] - 0.5, p["z"] - m["z"] - 0.5) < 2.0:
                out.append((m, p))
        if len(out) == len(marks):
            return out
    out, used = [], set()
    for m in marks:
        best = None
        for i, p in enumerate(props):
            if i in used:
                continue
            dd = math.hypot(p["x"] - m["x"] - 0.5, p["z"] - m["z"] - 0.5) + abs(p["y"] - m["y"])
            if dd < 2.5 and (best is None or dd < best[0]):
                best = (dd, i)
        if best:
            used.add(best[1])
            out.append((m, props[best[1]]))
    return out


def lamps(I, book):
    """Every street lamp by the hour: out by day (its unlit model, no light block), lit at night. The two rounds
    (capital, harbour) are the lamplighters' (their posts light and put out the lamps); the lamps of the town light
    in a short spread of dusk, those of the roads and villages in a wave from the town gates outwards, out at dawn
    from the far end inwards. Lamps under rock or a deep roof are left as they are (always lit)."""
    gates = [(g[0], g[1]) for g in P.GATES.values()]
    cross = I.marks.get("market_cross", [55.5, 78, -221.5])
    square = I.marks.get("lamp_round_square", [36, 71, -272])
    skipped = {}
    items = []
    for m, p in _pair(I):
        kind = p["kind"]
        if kind + "_unlit" not in world():
            skipped["no unlit model (%s)" % kind] = skipped.get("no unlit model (%s)" % kind, 0) + 1
            continue
        cells = lamp_cells(I, m, p)
        if not cells:
            skipped["no light block"] = skipped.get("no light block", 0) + 1
            continue
        if covered(I, *cells[0]):
            skipped["under rock or roof"] = skipped.get("under rock or roof", 0) + 1
            continue
        lx, ly, lz = cells[0]
        town = in_poly(lx + 0.5, lz + 0.5, P.CAPITAL_WALL)
        harbour = not town and P.HARBOUR_Y <= ly <= 74 and -345 <= lz <= -250 and -60 <= lx <= 130
        items.append({"mark": m, "prop": p, "cells": cells, "town": town, "harbour": harbour,
                      "stand": I.stand(lx + 0.5, ly - 1, lz + 0.5, reach=2) or None})
    # the rounds
    rounds = {}
    cap = sorted([e for e in items if e["town"] and e["stand"]],
                 key=lambda e: math.hypot(e["cells"][0][0] - cross[0], e["cells"][0][2] - cross[2]))[:ROUND_MOST]
    rounds["capital"] = _timed(_tour(cap, (cross[0], cross[2])))
    har = _tour([e for e in items if e["harbour"] and e["stand"]], (square[0], square[2]))[:ROUND_MOST]
    rounds["harbour"] = _timed(har)
    for name, lst in rounds.items():
        on_t, off_t = float(ROUND_ON), float(ROUND_OFF)
        prev = None
        posts = []
        for i, e in enumerate(lst):
            st = e["stand"]
            walk = 0.0 if prev is None else math.hypot(st[0] - prev[0], st[2] - prev[2]) / WALK
            on_t += walk
            off_t += walk
            light = list(e["cells"][0])
            yw = face(st, (light[0] + 0.5, light[1], light[2] + 0.5))
            posts.append(post("lamp_%02d_on" % (i + 1), st, yw, (on_t, on_t + WORK), ["light_lamp"], lamp=light,
                              lamp_on=True))
            posts.append(post("lamp_%02d_off" % (i + 1), st, yw, (off_t, off_t + WORK), ["light_lamp"], lamp=light,
                              lamp_on=False))
            e["on"], e["off"], e["round"] = int(on_t + WORK + SLACK), int(off_t + WORK + SLACK) % DAY, name
            on_t += WORK
            off_t += WORK
            prev = st
        if lst:
            npc = "lamp_lighter" if name == "harbour" else "lamplighter_town"
            book.role("lamps", "lamplighter_" + name, npc, posts,
                      "%d lamps in round order: at dusk he lights each (light_lamp, lamp_on true), before first "
                      "light he puts them out (lamp_on false); a lamp whose lamplighter is not there lights itself "
                      "%d ticks after his turn. Walks at %.2f blocks a tick between them." % (len(lst), SLACK, WALK))
    # the rest: the town's lamps in a short spread, the roads' in a wave from the gates
    for e in items:
        if "on" in e:
            continue
        lx, ly, lz = e["cells"][0]
        h = h32(lx, ly, lz)
        if e["town"] or e["harbour"]:
            e["on"], e["off"], e["round"] = TOWN_ON + h % TOWN_SPREAD, TOWN_OFF + h % TOWN_SPREAD, ""
        else:
            on, off = road_hours(min(math.hypot(lx - gx, lz - gz) for gx, gz in gates))
            e["on"], e["off"], e["round"] = on, off, ""
    for e in items:
        p = e["prop"]
        for c in e["cells"]:
            st = _light_state(I, c)
            book.lamps.append({"at": list(c), "light": st,
                               "dark": "minecraft:water" if "waterlogged=true" in st else "minecraft:air",
                               "prop": [p["x"], p["y"], p["z"]], "lit": p["cmd"], "unlit": cmd(p["kind"] + "_unlit"),
                               "on": e["on"] % DAY, "off": e["off"] % DAY, "round": e["round"]})
    I.log("scenes: lamps: %d street lamps by the hour (%d light blocks), rounds: capital %d, harbour %d; left lit: %s"
          % (len(items), len(book.lamps), len(rounds["capital"]), len(rounds["harbour"]),
             ", ".join("%s %d" % kv for kv in sorted(skipped.items())) or "none"))
    return items


def decor_rig(rid, prop, show=None):
    """A decor prop as WorldDecor shows it (entity at its point, lift up, turned by its yaw), as a scene's rig."""
    rig = Rig(rid, show=show)
    rig.key(0, prop["x"], prop["y"], prop["z"])
    name = _names().get((prop.get("item", ITEM), prop["cmd"]))
    rig.part(name, t=(0.0, prop.get("lift", 0.5), 0.0), q=q_axis("y", -prop.get("yaw", 0.0)),
             s=prop.get("scale", 1.0), view=prop.get("view", 1.5))
    return rig


_inv = None


def _names():
    global _inv
    if _inv is None:
        _inv = {(ITEM, v["cmd"]): k for k, v in world().items() if isinstance(v, dict) and "cmd" in v}
    return _inv


def line_part(rig, a, b, model="crane_rope", thick=0.8, **kw):
    """A straight rope from a to b (rig frame): the crane rope's model (three blocks long) stretched along it."""
    d = (b[0] - a[0], b[1] - a[1], b[2] - a[2])
    n = math.sqrt(sum(k * k for k in d))
    u = (d[0] / n, d[1] / n, d[2] / n)
    mid = ((a[0] + b[0]) / 2.0, (a[1] + b[1]) / 2.0, (a[2] + b[2]) / 2.0)
    return rig.part(None if kw.get("looks") else model, t=mid, q=q_between((0.0, 1.0, 0.0), u), s=(thick, n / 3.0, thick),
                    **kw)


def to_local(origin, yaw, pitch, p):
    """A world point in a rig's frame at (origin, yaw, pitch)."""
    w = (p[0] - origin[0], p[1] - origin[1], p[2] - origin[2])
    return q_rot(q_inv(q_entity(yaw, pitch)), w)


def _times(path_keys, test):
    """The first key tick whose pose passes test(x, z)."""
    for k in path_keys:
        if test(k[1], k[3]):
            return k[0]
    return None


# ------------------------------------------------------------------------------------------------ 1 the trade cog
COG_LANE_X = 72.0              # she comes and goes along this x, between the caravel and the carrack
COG_SEA_Z = -470.0             # where she comes into sight and goes out of it (beyond everyone's range at the quay)
COG_COME = 700                 # she is seen at the bay mouth
COG_CAST_OFF = 8000
SLOT = 60                      # the crane works in slots of three seconds, eight to a lift
LOAD_DROP = 2.53               # a sling load hangs this far below the hook's top (sling_load at 1.6)
HOOK_TOP = 0.8                 # the hook's model centre is this far below the rope's end (at 1.6)
CRATE = "case"
# the crates the crane sets down on the quay, one a lift, in the order it sets them: (degrees from the landing's
# middle round the crane's post, layer). The jib turns, it cannot reach in or out: every crate lies on its circle,
# three on the cobbles, two on them, one on top
STACK = [(-10.0, 0), (0.0, 0), (10.0, 0), (-5.0, 1), (5.0, 1), (0.0, 2)]
COG_LIFTS = len(STACK)
LANDING_YAW = 66.0             # the landing's middle as the post sees it (yaw): on the quay west of the crane house
CRATE_STEP = 1.06              # a crate's height on the stack
CLEAR = 69.6                   # the load's foot while the jib turns: over the cog's stern castle and the quay's heads
REST_TOP = 72.0                # the empty hook's top at rest over the berth (the lighter lies under it)


def cog(I, book):
    """The trade cog (event 1): in through the bay mouth along the lane, round onto the crane's berth, moored while
    the Great Crane lifts six crates out of her hold and sets them on the quay west of the crane house (a stack the
    quay porter carries into the Customs House), warped off and out again. The harbour bell rings as she comes in.

    The crane (round islewalk; Robb: the rope swung sideways "by magic"): its head turns on the crane house's north
    gable (walk_props.crane_head, the prop props.py stood there at rest). The hook hangs straight down from the sheave
    at the jib's end, seven blocks and a bit from the post: it goes down into her hold, comes up clear of her castle,
    the jib turns to the landing, the hook lowers the crate onto its place on the stack, comes up and the jib turns
    back. Every crate lies on the jib's circle, the stack is built where the hook can reach."""
    import walk_props as WP
    head = next((p for p in I.props if p.get("kind") == "crane_head" and "pivot" in p), None)
    if head is None:
        I.warn("cog: no crane head (props.json: crane_head with its pivot) on the crane house: the cog scene is left out")
        return
    R = WP.CRANE_REACH
    piv = tuple(head["pivot"])
    tip_y = piv[1] + WP.CRANE_ROPE_TOP
    rest = float(head["rest"])

    def over(yaw):
        fx, fz = facing(yaw)
        return piv[0] + R * fx, piv[2] + R * fz

    hold = over(rest)
    berth = (hold[0], WATER, hold[1])                                   # her hatch (her middle) under the hook
    # ---- the cog's way
    p = Path(COG_COME, COG_LANE_X, WATER, COG_SEA_Z, 0.0)
    r = min(10.0, berth[0] - COG_LANE_X - 0.5)
    p.run(COG_LANE_X, berth[2] - r, 0.1)
    p.arc(-90.0, r, 0.06)
    p.run(berth[0], berth[2], 0.03)
    moored = int(p.t)
    p.wait(COG_CAST_OFF)
    p.slide(berth[0], WATER, berth[2] - 4.0, 200)
    p.pivot(150.0, 0.3)
    p.run(COG_LANE_X, berth[2] - 27.5, 0.06, rate=0.3)
    p.arc(turn(p.yaw, 180.0), 10.0, 0.08)
    p.run(p.x, COG_SEA_Z, 0.1)
    gone = int(p.t) + 20
    hull = Rig("cog", show=(COG_COME, gone), rock={"deg": 0.8, "period": 140,
                                                   "hours": [COG_COME, moored - 300, COG_CAST_OFF + 600, gone]})
    hull.track(p.keys)
    for name in ("cog_bow", "cog_stern", "cog_mast", "cog_pennant"):
        shape_part(hull, name, view=4.0)
    furl, unfurl = moored - 320, COG_CAST_OFF + 400
    shape_part(hull, "cog_sail", looks=[(furl, "cog_sail_furled"), (unfurl, "cog_sail")], view=4.0)
    # her lines while she lies at the berth (her starboard side to the quay): the bow line to the fender pile before
    # the crane house's wall, the stern line back to the bollard on the quay's edge west of the landing
    bow_pile = (math.floor(berth[0] / 7.0 + 0.5) * 7.0 + 0.5, 65.05, -302.5)
    stern = [q for q in I.props if q.get("kind") == "bollard" and q["x"] < berth[0] - 6 and q["z"] > berth[2]]
    stern.sort(key=lambda q: math.hypot(q["x"] - (berth[0] - 12.0), q["z"] - (berth[2] + 8.0)))
    if not I.name(bow_pile[0], 64, bow_pile[2]).endswith("_log"):
        I.warn("cog: no fender pile for her bow line at %s (%s)" % (r3(bow_pile, 1), I.name(bow_pile[0], 64,
                                                                                            bow_pile[2])))
    if not stern:
        I.warn("cog: no bollard on the quay west of the berth for her stern line")
        return
    eye = world()["bollard"].get("rope_eye", [8.0, 5.6, 8.0])          # the line round the bollard's head
    q0 = stern[0]
    pile = (q0["x"], q0["y"] + q0["lift"] + (eye[1] - 8.0) / 16.0 * q0["scale"], q0["z"])
    for (a, b) in (((-1.7, SP.COG_DECK + 1.2, 5.4), bow_pile), ((-1.7, SP.COG_DECK + 1.6, -5.6), pile)):
        line_part(hull, a, to_local(berth, -90.0, 0.0, b), looks=[(moored + 60, "crane_rope"), (COG_CAST_OFF, None)],
                  view=2.0)
    # ---- the crane: the head turns, the rope's length changes, the hook hangs straight down from the sheave
    lift0 = ((moored + 240 + 8 * SLOT - 1) // (8 * SLOT)) * 8 * SLOT
    lift1 = lift0 + COG_LIFTS * 8 * SLOT
    land_y = 65.0
    spots = []
    for (da, layer) in STACK:
        yaw = LANDING_YAW + da
        x, z = over(yaw)
        spots.append((yaw, x, land_y + layer * CRATE_STEP, z))
    for (yaw, x, y, z) in spots:
        if y == land_y and not (I.floor_ok(int(math.floor(x)), 64, int(math.floor(z))) and I.free(x, 65, z)
                                and I.free(x, 66, z)):
            I.warn("cog: the stack's place at %.1f %.1f is not clear quay (%s, %s)" % (x, z, I.name(x, 64, z),
                                                                                     I.name(x, 65, z)))
    l_hold = tip_y - (WATER + 0.25 + LOAD_DROP)
    l_clear = tip_y - (CLEAR + LOAD_DROP)
    l_rest = tip_y - REST_TOP
    plan = []                                                           # (rope length, yaw at the slot's end)
    for (yaw, x, y, z) in spots:
        l_land = tip_y - (y + LOAD_DROP)
        plan += [(l_hold, rest), (l_hold, rest), (l_clear, rest), (l_clear, yaw), (l_land, yaw), (l_land, yaw),
                 (l_clear, yaw), (l_clear, rest)]
    jib = Rig("crane", every=3)
    jib.key(0, piv[0], piv[1], piv[2], rest, 0.0)
    jib.key(lift0, piv[0], piv[1], piv[2], rest, 0.0)
    for k, (_l, yaw) in enumerate(plan):
        jib.key(lift0 + (k + 1) * SLOT, piv[0], piv[1], piv[2], yaw, 0.0)
    shape_part(jib, "crane_head", shapes=WP.SHAPES, view=4.0)

    def rope(length):
        return {"t": (0.0, WP.CRANE_ROPE_TOP - length / 2.0, R), "q": (0.0, 0.0, 0.0, 1.0), "s": (1.0, length / 3.0, 1.0)}

    def hang(length):
        return {"t": (0.0, WP.CRANE_ROPE_TOP - length - HOOK_TOP, R), "q": (0.0, 0.0, 0.0, 1.0), "s": 1.6}

    first = (lift0 // SLOT) % len(plan)                                 # the frame the engine counts at lift0
    order = [plan[(i - first) % len(plan)] for i in range(len(plan))]
    hours = [lift0, lift1]
    r0 = rope(l_rest)
    jib.part("crane_rope", t=r0["t"], s=r0["s"], frames=[rope(l) for l, _y in order], every=SLOT, hours=hours,
             view=2.0)
    looks = [(0, "hoist_hook")]
    for c in range(COG_LIFTS):
        looks += [(lift0 + c * 8 * SLOT + SLOT + 50, "sling_load"), (lift0 + c * 8 * SLOT + 5 * SLOT + 30, "hoist_hook")]
    h0 = hang(l_rest)
    jib.part(None, t=h0["t"], s=1.6, looks=looks, frames=[hang(l) for l, _y in order], every=SLOT, hours=hours,
             view=2.0)
    # ---- the stack on the quay: each crate where the hook set it down, carried off one by one into the Customs House
    mid = over(LANDING_YAW)
    stack = Rig("quay_stack")
    stack.key(0, mid[0], land_y, mid[1])
    carry0 = lift1 + 160
    for c, (yaw, x, y, z) in enumerate(spots):
        come = lift0 + c * 8 * SLOT + 5 * SLOT + 30
        go = carry0 + (COG_LIFTS - 1 - c) * 300
        prop_part(stack, CRATE, at=(x - mid[0], y - land_y, z - mid[1]), q=q_axis("y", -yaw), s=1.0,
                  looks=[(come, CRATE), (go, None)], view=1.5)
    # ---- the lighter lies at the berth while the cog is away; the head's prop is the scene's while it runs
    rigs = [hull, jib, stack]
    takes = [[head["x"], head["y"], head["z"]]]
    lighter = [q for q in I.props if q.get("kind") == "lighter" and math.hypot(q["x"] - berth[0], q["z"] - berth[2]) < 4]
    if lighter:
        rigs.append(decor_rig("lighter", lighter[0], show=(gone + 100, COG_COME - 100)))
        takes.append([lighter[0]["x"], lighter[0]["y"], lighter[0]["z"]])
    else:
        I.warn("cog: no lighter under the crane's hook at the berth")
    # the harbour bell as she passes the pier heads and as she is made fast
    bells = []
    wharf = I.marks.get("bell_wharf")
    if wharf:
        bx, by, bz = int(math.floor(wharf[0])), int(math.floor(wharf[1])), int(math.floor(wharf[2]))
        for (ax, az) in ((0, 0), (0, -1), (-1, 0), (-1, -1), (0, 1), (1, 0)):
            if I.d.name(bx + ax, by, bz + az) == "bell":
                bx, bz = bx + ax, bz + az
                break
        else:
            I.warn("cog: no bell block at the bell_wharf mark")
        passing = _times(p.keys, lambda x, z: z >= -345.0) or (moored - 500)
        bells.append({"at": [bx, by, bz], "times": [passing, passing + 40, passing + 80, moored, moored + 40],
                      "far": 6})
    hits = I.hull_hits(hull, (-2.4, 2.4, 0.4, 2.6, -7.2, 7.2), (COG_COME, gone), step=40)
    if hits:
        I.warn("cog: her hull meets %d blocks on her way, first at tick %d: %s" % (len(hits), hits[0][0], hits[0][1:]))
    swept = crane_sweep(I, piv, R, tip_y, plan, rest)
    if swept:
        I.warn("cog: the crane's load meets %d blocks as the jib turns, first %s" % (len(swept), swept[0]))
    scene(book, "cog", "The trade cog", (berth[0], 66.0, berth[2]), rigs, bells=bells, takes=takes)
    # ---- the people
    customs = sorted((b for b in I.buildings.values() if b.get("role") == "customs" and b.get("doors")),
                     key=lambda b: math.hypot(b["doors"][0]["outside"][0] - mid[0], b["doors"][0]["outside"][2] - mid[1]))
    door = customs[0]["doors"][0]["outside"] if customs else None
    door_at = I.stand(door[0] + 0.5, door[1], door[2] + 0.5, reach=1) if door else None
    if door_at is None:
        I.warn("cog: no door of the Customs House for the quay porter")
    far = over(LANDING_YAW + 14.0)
    near = over(LANDING_YAW - 14.0)
    by_stack = I.stand(mid[0] - 1.6, land_y, mid[1] + 1.4, reach=1)
    dock = I.stand(far[0] - 1.2, land_y, far[1] + 0.3, reach=1)
    hand = I.stand(near[0] + 0.8, land_y, near[1] + 1.2, reach=1)
    master = I.stand(berth[0] - 9.5, land_y, berth[2] + 11.5, reach=2)
    egon = I.stand(pile[0] + 1.0, land_y, pile[2] + 1.0, reach=1)
    hookline = (mid[0], land_y + 1.6, mid[1])
    if hand:
        book.role("cog", "crane_hand", "crane_hand",
                  [post("crane", hand, face(hand, (hold[0], land_y, hold[1])), (lift0 - 40, lift1 + 20), ["work"])],
                  "Calls the loads from the quay while the crane lifts the cog's crates ashore (the crane's head turns "
                  "on the crane house's gable; its treadwheel is inside, the house has no door).")
    if dock:
        book.role("cog", "dock_hand", "dockhand",
                  [post("landing", dock, face(dock, hookline), (lift0 - 20, lift1 + 40), ["carry"])],
                  "Guides each crate off the hook onto its place on the stack.")
    if by_stack and door_at:
        posts = []
        for j in range(COG_LIFTS):
            t0 = carry0 + j * 300
            posts.append(post("stack_%d" % (j + 1), by_stack, face(by_stack, hookline), (t0 - 60, t0 + 10), ["carry"]))
            posts.append(post("customs_%d" % (j + 1), door_at, face(door_at, (door[0] + 0.5, door[1], door[2] + 1.5)),
                              (t0 + 110, t0 + 190), ["carry"]))
        book.role("cog", "quay_porter", "quay_porter", posts,
                  "Carries the crates one by one from the stack into the Customs House (each crate leaves the stack "
                  "when he picks it up).")
    if master:
        book.role("cog", "harbourmaster", "harbourmaster",
                  [post("berth", master, face(master, berth), (moored - 120, COG_CAST_OFF + 200), ["ledger"])],
                  "On the quay with his ledger while the cog lies at the berth.")
    if egon:
        book.role("cog", "lines", "egon",
                  [post("make_fast", egon, face(egon, pile), (moored - 80, moored + 300), ["work"]),
                   post("cast_off", egon, face(egon, pile), (COG_CAST_OFF - 200, COG_CAST_OFF + 60), ["work"])],
                  "Takes her stern line as she comes in and casts it off.")
    I.log("scenes: cog: in sight %d, moored %d..%d, lifts %d..%d (%d crates, the jib turns %.0f deg, rope %.1f..%.1f), "
          "out of sight %d" % (COG_COME, moored, COG_CAST_OFF, lift0, lift1, COG_LIFTS,
                               abs(turn(rest, LANDING_YAW)), min(l for l, _y in plan), l_hold, gone))


def crane_sweep(I, piv, R, tip_y, plan, rest, step=4.0):
    """The blocks the crane's load (a crate under the hook, its foot LOAD_DROP below the hook's top) would pass
    through while the jib turns from the berth to the stack and back: (x, y, z, block) of each."""
    hits = []
    for (l, yaw) in plan:
        if l > tip_y - (CLEAR + LOAD_DROP) + 0.01:
            continue                                                    # (the turns are made at the clear height)
        d = turn(rest, yaw)
        n = max(2, int(abs(d) / step) + 1)
        for i in range(n + 1):
            fx, fz = facing(rest + d * i / n)
            x, z = piv[0] + R * fx, piv[2] + R * fz
            foot = tip_y - l - LOAD_DROP
            for (ax, az) in ((-0.45, -0.45), (0.45, -0.45), (-0.45, 0.45), (0.45, 0.45), (0.0, 0.0)):
                for dy in (0.05, 0.6, 1.1):
                    c = (int(math.floor(x + ax)), int(math.floor(foot + dy)), int(math.floor(z + az)))
                    if not I.d.free(*c) and I.d.name(*c) not in ("water", "light"):
                        hits.append(c + (I.d.name(*c),))
    return sorted(set(hits))


# ------------------------------------------------------------------------------------------------ 3 Gullrest's boats
GULL_GROUNDS = [(-21.0, -394.0), (-34.0, -409.0)]   # the fishing grounds, east one first
GULL_ROUND_X = 6.0             # the boats go round the jetty's end this far east of it
ROW = 0.06                     # blocks a tick under oars
STROKE = [(30.0, -21.0), (-30.0, -21.0), (-30.0, -8.0), (30.0, -8.0)]   # catch, drive, release, recovery
STROKE_TICKS = 10              # a frame; four frames a stroke
BOAT_SCALE = 1.5


def bpx(px, scale=BOAT_SCALE):
    """A boat model's pixel as blocks from its middle."""
    return (px - 8.0) / 16.0 * scale


def oar_q(side, fore, dip):
    """An oar's turn: its loom out of the boat's side (+1 her left, +x; -1 her right), the blade `fore` degrees toward
    the bow (negative: aft) and `dip` degrees down (negative: down)."""
    a, b = math.radians(fore), math.radians(dip)
    d = (side * math.cos(b) * math.cos(a), math.sin(b), math.cos(b) * math.sin(a))
    psi = math.degrees(math.atan2(-d[2], d[0]))
    return q_mul(q_axis("y", psi), q_axis("z", dip))


def chimney(I, b):
    """The top of a building's chimney: the highest block over its box."""
    x1, y1, z1, x2, y2, z2 = b["box"]
    best = None
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            for y in range(y2 + 10, y1, -1):
                if not I.d.free(x, y, z):
                    if best is None or y > best[1]:
                        best = (x, y, z)
                    break
    return best


def gullrest(I, book):
    """Gullrest's two boats (event 3): at dawn the crews come down to the jetty, row out round its end to their
    grounds, fish all day (the boats drift and rock, a buoy marks the net), row back at dusk; the catch goes to the
    smokehouse and its chimney smokes in the evening."""
    boats = sorted([p for p in I.props if p.get("kind") == "boat_moored" and -110 < p["x"] < -40
                    and -400 < p["z"] < -350], key=lambda p: -p["z"])[:2]
    if len(boats) < 2:
        I.warn("gullrest: two moored boats expected at Gullrest, found %d: the boats scene is left out" % len(boats))
        return
    jetty_x = max(b["x"] for b in boats) + GULL_ROUND_X
    rigs, takes, roles = [], [], []
    seat_no = 0
    smoke_b = next((b for b in I.buildings.values() if b.get("role") == "smokehouse"), None)
    door = smoke_b["doors"][0]["outside"] if smoke_b and smoke_b.get("doors") else None
    door_at = I.stand(door[0] + 0.5, door[1], door[2] + 0.5, reach=2) if door else None
    last_back = 0
    for i, (b, ground) in enumerate(zip(boats, GULL_GROUNDS)):
        x0, y0, z0, yaw0 = b["x"], b["y"] + b["lift"], b["z"], b["yaw"]
        board = 60 + 120 * i
        out0 = 200 + 120 * i
        p = Path(0, x0, y0, z0, yaw0)
        p.wait(out0)
        if facing(yaw0)[0] * (jetty_x - x0) > 0:
            p.run(jetty_x, z0, ROW, rate=1.5)                      # bow first out past the jetty's end
        else:
            p.slide(jetty_x, y0, z0, abs(jetty_x - x0) / (ROW * 0.6))   # backed out stern first
        p.run(ground[0], ground[1], ROW, rate=1.5)
        out1 = int(p.t)
        back0 = 9800 + 120 * i
        for k, t in enumerate(range(out1 + 1400, back0 - 300, 1400)):
            p.slide(ground[0] + 1.2 * math.sin(k * 1.7), y0, ground[1] + 1.0 * math.cos(k * 1.3), t - p.t)
            p.yaw += 12.0 * math.sin(k * 2.3)
            p._key()
        p.wait(back0)
        p.run(jetty_x, z0, ROW, rate=1.5)
        p.pivot(yaw0, 1.5)                                         # turned off the jetty's end, she goes in as she
        p.slide(x0, y0, z0, abs(jetty_x - x0) / (ROW * 0.6))       # lay: stern first or bow first
        back1 = int(p.t)
        last_back = max(last_back, back1)
        rig = Rig("boat_%d" % (i + 1), rock={"deg": 1.5, "period": 90, "hours": [out1, back0]})
        rig.track(p.keys)
        rowing = [(out0, "gull_boat"), (out1, "boat_moored"), (back0, "gull_boat"), (back1, "boat_moored")]
        rig.part(None, s=BOAT_SCALE, looks=rowing, view=2.5)
        hours = [out0, out1, back0, back1]
        for side in (1, -1):
            pin = (side * -bpx(2.1), bpx(8.2), bpx(7.7))
            frames = [{"t": pin, "q": oar_q(side, a, d), "s": BOAT_SCALE} for a, d in STROKE]
            rig.part(None, t=pin, q=oar_q(side, STROKE[3][0], STROKE[3][1]), s=BOAT_SCALE,
                     looks=[(out0, "gull_oar"), (out1, None), (back0, "gull_oar"), (back1, None)],
                     frames=frames, every=STROKE_TICKS, hours=hours, view=2.0)
        rig.seat((0.0, bpx(5.0), bpx(11.9)), 180.0, out=(board, back1 + 60))
        rig.seat((0.0, bpx(5.0), bpx(-5.1)), 0.0, out=(board, back1 + 60))
        rigs.append(rig)
        takes.append([b["x"], b["y"], b["z"]])
        buoy = Rig("buoy_%d" % (i + 1), show=(out1 + 120, back0 - 60), rock={"deg": 7.0, "period": 64})
        buoy.key(0, ground[0] + 3.0, WATER, ground[1] - 2.0)
        prop_part(buoy, "buoy", at=(0.0, -0.55, 0.0), s=0.8, view=1.5)
        rigs.append(buoy)
        hits = I.hull_hits(rig, (-0.6, 0.6, 0.05, 0.7, -1.6, 1.8), (out0, back1), step=20)
        if hits:
            I.warn("gullrest: boat %d meets %d blocks on her way, first at tick %d: %s"
                   % (i + 1, len(hits), hits[0][0], hits[0][1:]))
        jetty = I.stand(x0, 65, (z0 - 372.0) / 2.0, reach=4) or I.stand(x0, 65, z0, reach=5)
        # one fisher a boat (Gullrest has a cottage for each of its folk and no more): he rows out and back and
        # hauls his net on the ground; the net hand's seat in the stern stays empty
        for k, (what, acts) in enumerate((("rower", ["row", "haul_net"]),)):
            posts = []
            if jetty:
                posts.append(post("jetty", jetty, yaw0, (23700, board + 140), ["wait"]))
            posts.append(post("boat", jetty or [x0, 65, z0], yaw0, (board + 140, back1 + 60), acts, pose="sit",
                              ride={"scene": "gullrest_boats", "seat": seat_no}))
            if door_at:
                posts.append(post("catch", door_at, face(door_at, (door[0] + 0.5, door[1], door[2] - 0.5)),
                                  (back1 + 120, back1 + 700), ["carry"]))
                if k == 0:
                    posts.append(post("smokehouse", door_at, face(door_at, (door[0] + 0.5, door[1], door[2] - 0.5)),
                                      (back1 + 700, 16000), ["work"]))
            roles.append(("gull_rower_%s" % "ab"[i], posts, what, i + 1))
        seat_no += 2
    effects = []
    if smoke_b:
        top = chimney(I, smoke_b)
        effects.append({"sprite": "smoke", "at": [top[0] + 0.5, top[1] + 1.1, top[2] + 0.5],
                        "hours": [last_back + 200, 16500], "every": 30, "count": 2, "spread": 0.25, "size": 0.7,
                        "drift": [0.15, 2.2, 0.05], "ticks": 80, "color": "#7d7873"})
    centre = (sum(g[0] for g in GULL_GROUNDS) / 2.0, 66.0, (boats[0]["z"] + GULL_GROUNDS[1][1]) / 2.0)
    scene(book, "gullrest_boats", "Gullrest's boats", centre, rigs, effects=effects, takes=takes)
    for npc, posts, what, boat in roles:
        book.role("gullrest_boats", "fisher_" + what, npc, posts,
                  "A Gullrest fisher (PLAN: the fisherfolk who crew the boats). Boat %d, alone in it: rows (facing "
                  "aft) and hauls the net; sits in the boat's seat while it is out (ride), else waits on the jetty; "
                  "carries the catch to the smokehouse and works there until evening." % boat)
    I.log("scenes: gullrest: two boats out %d..%d and back by %d, seats 0..%d" % (200, 1400, last_back, seat_no - 1))


# ------------------------------------------------------------------------------------------------ 2 the new boat
SLIP_DAYS = 6
SLIP_STAGES = [(0, "smack_keel"), (18000, "smack_ribs"), (42000, "smack_planked"), (66000, "smack_decked"),
               (90000, "smack_done")]
SLIP_KEEL = 138000             # the next keel is laid the night after a launch
LAUNCH = 5 * DAY + 1000        # the sixth morning, 07:00
SLIP_FROM_MARK = (2.5, -4.0)   # the slip's middle from the shipwright's mark (x, z)
SAIL = 0.08                    # blocks a tick under sail
SMACK_OUT = [(118.0, -425.0), (88.0, -478.0)]   # her way out east of the carrack and round the head


def slip(I, book):
    """The shipwright's slip (event 2): a smack grows over five days (keel, frames, planking, deck and mast, paint),
    on the sixth morning she slides sideways off the quay, floats, turns and sails out of the bay; the next keel is
    laid that night. The slip must be clear: a block hull standing there leaves the scene out (SCENES.md)."""
    mark = I.marks.get("shipwright")
    if not mark:
        I.warn("slip: no shipwright mark: the slip scene is left out")
        return
    cx, cz = mark[0] + SLIP_FROM_MARK[0], mark[2] + SLIP_FROM_MARK[1]
    ground = int(round(mark[1]))
    cells = [(x, y, z) for x in range(int(cx) - 5, int(cx) + 6) for y in range(ground, ground + 5)
             for z in range(int(cz) - 2, int(cz) + 2)]
    blocked = I.clear(cells)
    if blocked:
        I.warn("slip: %d blocks stand on the slip (x %d..%d, y %d..%d, z %d..%d), e.g. %s at %s: the smack scene is "
               "left out until the slip is clear (harbour.py's hull on the stocks)"
               % (len(blocked), int(cx) - 5, int(cx) + 5, ground, ground + 4, int(cz) - 2, int(cz) + 1,
                  I.d.name(*blocked[0]), list(blocked[0])))
        return
    build_slip(I, book, cx, cz, ground)


def build_slip(I, book, cx, cz, ground):
    y_slip = ground + 1.7                                        # her waterline's height on the ways
    size = SLIP_DAYS * DAY
    # her frame's z (bow) points east on the slip: the rig's yaw is her heading + 90
    p = Path(0, cx, y_slip, cz, -90.0, off=90.0)
    p.wait(LAUNCH)
    p.slide(cx, y_slip, cz - 3.3, 330)                          # down the ways, sideways to the quay's edge
    p.slide(cx, y_slip - 0.2, cz - 4.4, 40, pitch=-22.0)          # over the edge, heeling
    p.slide(cx, WATER - 0.3, cz - 6.5, 30, pitch=-8.0)            # into the water
    p.slide(cx, WATER, cz - 6.5, 120, pitch=0.0)                 # she rights herself and floats
    p.wait(LAUNCH + 700)
    p.slide(cx, WATER, cz - 11.0, 450)                            # warped off the quay's piles
    p.pivot(180.0, 0.25)                                         # and round, bow to the bay's mouth
    for (x, z) in SMACK_OUT:
        p.run(x, z, SAIL, rate=0.4)
    gone = int(p.t) + 20
    keys = list(p.keys)
    keys.append((SLIP_KEEL - 1,) + tuple(keys[-1][1:]))
    keys.append((SLIP_KEEL, cx, y_slip, cz, 0.0, 0.0))
    rig = Rig("smack", show=(SLIP_KEEL, gone), rock={"deg": 1.2, "period": 120, "hours": [LAUNCH + 900, gone]})
    rig.size = size
    rig.track(keys)
    bow_east = q_axis("y", 90.0)
    looks = [(t, n) for t, n in SLIP_STAGES[1:]] + [(gone, None), (SLIP_KEEL, "smack_keel")]
    shape_part(rig, "smack_done", q=bow_east, looks=looks, view=3.0)
    shape_part(rig, "smack_rig", q=bow_east, looks=[(LAUNCH + 900, "smack_rig"), (gone, None)], view=3.0)
    ways = Rig("slip_ways")
    ways.key(0, cx, y_slip, cz, 0.0)
    shape_part(ways, "slip_ways", q=bow_east, view=2.0)
    rigs = [rig, ways]
    takes = []
    # a boat moored where she comes down is moored a little further east
    for b in I.props:
        if b.get("kind") == "boat_moored" and abs(b["x"] - cx) < 7 and cz - 9 < b["z"] < cz:
            moved = dict(b, x=b["x"] + 14.0)
            rigs.append(decor_rig("moored_boat", moved))
            takes.append([b["x"], b["y"], b["z"]])
    hits = I.hull_hits(rig, (-3.8, 3.3, 0.2, 1.4, -1.2, 1.2), (LAUNCH + 500, gone), step=40)
    if hits:
        I.warn("slip: the smack meets %d blocks on her way out, first at tick %d: %s" % (len(hits), hits[0][0],
                                                                                        hits[0][1:]))
    scene(book, "slip", "The shipwright's new boat", (cx, ground + 2.0, cz), rigs, days=SLIP_DAYS, takes=takes)
    for npc, dx, acts in (("rivet", -2.0, ["hammer"]), ("apprentice", 2.0, ["saw"])):
        st = I.stand(cx + dx, ground, cz + 2.0, reach=2)
        if st:
            book.role("slip", "shipwright" if npc == "rivet" else "apprentice", npc,
                      [post("hull", st, face(st, (cx + dx, ground, cz)), (800, 10800), acts)],
                      "At the hull on the slip by day (the scene runs six days: the hull grows each night, on the "
                      "sixth morning at 07:00 she is launched; the posts are the same every day).")
    I.log("scenes: slip: six days, launched on day 6 at %d, out of sight %d" % (LAUNCH % DAY, gone % DAY))


# ------------------------------------------------------------------------------------------------ 11 the light
LIGHT_ON, LIGHT_OFF = 12300, 23300
BEAM_SPIN = 1.8                # degrees a tick: once round in ten seconds


def lighthouse(I, book):
    """The Seawatch Light (event 11): the keeper climbs at dusk and lights the fire, a beam sweeps the sea all night
    (two sheets of light each way, drawn full bright, see-through), out at dawn. The lamp itself is a lamp by the hour
    with the keeper's own two posts."""
    mark = I.marks.get("seawatch_light")
    lamp = [p for p in I.props if p.get("kind") == "lighthouse_lamp"]
    if not mark or not lamp:
        I.warn("light: no lighthouse lamp: the light scene is left out")
        return
    lp = min(lamp, key=lambda p: math.hypot(p["x"] - mark[0], p["z"] - mark[2]))
    m = world()["lighthouse_lamp"]
    glow_y = lp["y"] + lp["lift"] + (m["lights"][0][1] - 8.0) / 16.0 * lp["scale"]
    cells = lamp_cells(I, {"x": int(math.floor(lp["x"])), "y": int(math.floor(lp["y"])), "z": int(math.floor(lp["z"]))},
                       lp)
    if cells:
        st = _light_state(I, cells[0])
        book.lamps.append({"at": list(cells[0]), "light": st, "dark": "minecraft:air", "prop": [lp["x"], lp["y"], lp["z"]],
                           "lit": lp["cmd"], "unlit": cmd("lighthouse_lamp_unlit"), "on": LIGHT_ON, "off": LIGHT_OFF,
                           "round": "seawatch"})
    else:
        I.warn("light: no light block at the lighthouse lamp")
    beam = Rig("beam", show=(LIGHT_ON, LIGHT_OFF), spin=BEAM_SPIN)
    beam.key(0, lp["x"], glow_y, lp["z"], 0.0)
    shape_part(beam, "light_beam", bright=15, view=6.0)
    scene(book, "seawatch_light", "The Seawatch Light", (lp["x"], glow_y, lp["z"]), [beam], range_=192)
    # the keeper's posts: at the foot of the tower's ladder, inside its door (the people of the days walk, they do
    # not climb: he goes in at dusk, and the lantern up there lights when his work at the ladder is done)
    import shore
    cx, cz = shore.LIGHT
    ladder = (cx + 0.5, shore.LIGHT_Y + 1, cz + 1.5)
    foot = I.stand(cx + 0.5, shore.LIGHT_Y + 1, cz + 2.5, reach=1)
    keeper = I.buildings.get(82)
    if foot and cells:
        light = list(cells[0])
        yaw = face(foot, ladder)
        posts = [post("light_up", foot, yaw, (LIGHT_ON - 300, LIGHT_ON), ["light_lamp"], lamp=light, lamp_on=True),
                 post("put_out", foot, yaw, (LIGHT_OFF - 300, LIGHT_OFF), ["light_lamp"], lamp=light,
                      lamp_on=False)]
        book.role("seawatch_light", "keeper", "lighthouse_keeper", posts,
                  "Goes into the tower at dusk and up its ladder to light the lantern, puts it out at dawn (the beam "
                  "turns while it burns); his posts are at the ladder's foot%s." % ("; his cottage is #82" if keeper
                                                                                     else ""))
    else:
        I.warn("light: no room to stand at the foot of the lighthouse's ladder")


# ------------------------------------------------------------------------------------------------ 12 the summit bell
def summit_bell(I, book):
    """Mount Skyreach's bell at noon (event 12): three strokes, heard far."""
    mark = I.marks.get("bell_summit")
    if not mark:
        I.warn("bell: no bell_summit mark")
        return
    x, y, z = (int(math.floor(c)) for c in mark[:3])
    at = None
    for dy in (0, 1, -1, 2):
        for (dx, dz) in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
            if I.d.name(x + dx, y + dy, z + dz) == "bell":
                at = [x + dx, y + dy, z + dz]
                break
        if at:
            break
    if at is None:
        I.warn("bell: no bell block at the summit mark")
        return
    scene(book, "summit_bell", "The summit bell at noon", (at[0] + 0.5, at[1], at[2] + 0.5), [], range_=240,
          bells=[{"at": at, "times": [6000, 6060, 6120], "far": 14}])


# ------------------------------------------------------------------------------------------------ 5 the stalls at night
COVER_ON, COVER_OFF = 13000, 23400
COVER_SCALE = (1.6, 1.3, 1.0)


def covers(I, book):
    """The market stalls are covered for the night (event 5, the covers): an oiled cloth over each counter from dusk
    until the keeper uncovers it at dawn."""
    rigs = []
    for i, p in enumerate(q for q in I.props if q.get("src") == "stall"):
        ground = p["y"] + p["lift"] - 1.5 * p["scale"]
        rig = Rig("cover_%d" % (i + 1), show=(COVER_ON, COVER_OFF))
        rig.key(0, p["x"], ground, p["z"], p["yaw"])
        rig.part("stall_cover", t=(0.0, 0.5 * COVER_SCALE[1], 1.0 * p["scale"]), s=COVER_SCALE, view=1.5)
        rigs.append(rig)
    if not rigs:
        I.warn("covers: no market stalls")
        return
    cx = sum(r.keys[0][1] for r in rigs) / len(rigs)
    cz = sum(r.keys[0][3] for r in rigs) / len(rigs)
    scene(book, "stall_covers", "The stalls covered at night", (cx, 72.0, cz), rigs, range_=128)


# ------------------------------------------------------------------------------------------------ 15 Moss's fire
FIRE_ON, FIRE_LOW, FIRE_OUT = 12000, 17000, 23500


def glade_fire(I, book):
    """Moss's fire in Whisperwood (event 15): lit at dusk (a fire prop with a light block, never a campfire), burnt
    down to embers at midnight, cold at dawn; smoke while it burns."""
    mark = I.marks.get("moss_glade")
    if not mark:
        I.warn("glade: no moss_glade mark")
        return
    mx, my, mz = mark[0], int(math.floor(mark[1])), mark[2]
    props = [(p["x"], p["z"]) for p in I.decor["props"] if math.hypot(p["x"] - mx, p["z"] - mz) < 12]
    best = None
    for dx in range(-5, 6):
        for dz in range(-5, 6):
            x, z = int(math.floor(mx)) + dx, int(math.floor(mz)) + dz
            r = math.hypot(x + 0.5 - mx, z + 0.5 - mz)
            if not 2.4 <= r <= 5.0:
                continue
            for y in (my, my + 1, my - 1):
                if all(I.d.name(x, y + k, z) == "air" for k in range(3)) and I.floor_ok(x, y - 1, z) \
                        and all(I.d.free(x + ax, y, z + az) for ax, az in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                    near = min([math.hypot(x + 0.5 - px, z + 0.5 - pz) for px, pz in props] or [9.0])
                    if near < 2.2:
                        continue
                    score = abs(r - 3.0) + 0.2 * abs(y - my)
                    if best is None or score < best[0]:
                        best = (score, x, y, z)
                    break
    if best is None:
        I.warn("glade: no free spot for Moss's fire")
        return
    _s, x, y, z = best
    rig = Rig("fire")
    rig.key(0, x + 0.5, y, z + 0.5, 0.0)
    prop_part(rig, "glade_fire", at=(0.0, 0.0, 0.0), looks=[(FIRE_ON, "glade_fire"), (FIRE_LOW, None)], bright=15,
              view=2.0)
    prop_part(rig, "glade_cold", at=(0.0, 0.0, 0.0),
              looks=[(0, "glade_cold"), (FIRE_ON, None), (FIRE_LOW, "glade_embers"), (FIRE_OUT, "glade_cold")], view=2.0)
    blocks = [{"cells": [[x, y, z]], "states": [[0, "minecraft:air"], [FIRE_ON, "minecraft:light[level=13]"],
                                                 [FIRE_LOW, "minecraft:light[level=7]"], [FIRE_OUT, "minecraft:air"]],
               "rest": "minecraft:air"}]
    effects = [{"sprite": "smoke", "at": [x + 0.5, y + 1.0, z + 0.5], "hours": [FIRE_ON, FIRE_LOW + 500], "every": 40,
                "count": 1, "spread": 0.15, "size": 0.5, "drift": [0.05, 1.6, 0.0], "ticks": 60, "color": "#6f6a66"}]
    scene(book, "glade_fire", "Moss's fire", (x + 0.5, y, z + 0.5), [rig], range_=96, blocks=blocks, effects=effects)
    st = I.stand(x + 0.5 + 1.5, y, z + 0.5, reach=2)
    if st:
        book.role("glade_fire", "fire", "hermit",
                  [post("light_fire", st, face(st, (x + 0.5, y, z + 0.5)), (FIRE_ON - 200, FIRE_ON), ["light_fire"]),
                   post("tune", st, face(st, (x + 0.5, y, z + 0.5)), (FIRE_ON, FIRE_ON + 2500), ["play_tune"])],
                  "Moss lights his fire at dusk and plays a tune by it.")


# ------------------------------------------------------------------------------------------------ the book
SCENE_MOST = 30                # displays of one scene (PLAN.md 6)
ALL_MOST = 150                 # displays of all scenes at once
SCENES = (cog, gullrest, slip, lighthouse, summit_bell, covers, glade_fire)


def spot(x, y, z):
    return (round(x * 4), round(y * 4), round(z * 4))


def build(out_dir, write_dir=None, log=print):
    """Writes <write dir>/scenes.json and <write dir>/config/scenes-roles.json; returns the book."""
    write_dir = write_dir or out_dir
    I = Isle(out_dir, log)
    book = Book()
    lamps(I, book)
    for fn in SCENES:
        fn(I, book)
    shown = {spot(p["x"], p["y"], p["z"]) for p in I.decor["props"]}
    for s in book.scenes:
        n = sum(r.most() for r in s["_rigs"])
        s["_displays"] = n
        if n > SCENE_MOST:
            I.warn("%s: %d displays, more than %d" % (s["id"], n, SCENE_MOST))
        for t in s.get("takes", []):
            if spot(*t) not in shown:
                I.warn("%s: takes a prop decor.json does not hold at %s" % (s["id"], t))
    lost = [l for l in book.lamps if spot(*l["prop"]) not in shown]
    if lost:
        I.warn("%d lamps name a prop decor.json does not hold, e.g. %s" % (len(lost), lost[0]["prop"]))
    total = sum(s["_displays"] for s in book.scenes)
    if total > ALL_MOST:
        I.warn("all scenes together: %d displays, more than %d" % (total, ALL_MOST))
    doc = book.doc()
    for s in doc["scenes"]:
        s.pop("_displays", None)
    os.makedirs(os.path.join(write_dir, "config"), exist_ok=True)
    with open(os.path.join(write_dir, "scenes.json"), "w", encoding="utf-8") as fh:
        json.dump(doc, fh, separators=(",", ":"))
    with open(os.path.join(write_dir, "config", "scenes-roles.json"), "w", encoding="utf-8") as fh:
        json.dump({"roles": book.roles}, fh, indent=1)
    log("scenes: %d scenes (%s), %d displays at most, %d lamps by the hour, %d roles, %d warnings -> %s"
        % (len(book.scenes), ", ".join("%s %d" % (s["id"], s["_displays"]) for s in book.scenes), total,
           len(book.lamps), len(book.roles), len(I.warnings), os.path.join(write_dir, "scenes.json")))
    book.isle = I
    return book


# ------------------------------------------------------------------------------------------------ pictures
def _rgba_points(name, step):
    """A model's faces as points with their texture's colour and alpha (prop_preview.points keeps only the opaque)."""
    import numpy as np
    import prop_preview as pp
    import propview
    m = propview.load("world", name)
    pts, cols = [], []
    for e in m["elements"]:
        frm, to = np.array(e["from"], float), np.array(e["to"], float)
        for fname, spec in e.get("faces", {}).items():
            fixed, side, ua, va, shade = pp.FACES[fname]
            ref = spec["texture"]
            while ref.startswith("#"):
                ref = m["textures"].get(ref[1:], "missing")
            t = pp.texture(ref)
            nu = max(2, int((to[ua] - frm[ua]) / step) + 1)
            nv = max(2, int((to[va] - frm[va]) / step) + 1)
            gu, gv = np.meshgrid(np.linspace(0, 1, nu), np.linspace(0, 1, nv))
            p = np.zeros((nv, nu, 3))
            p[..., ua] = frm[ua] + gu * (to[ua] - frm[ua])
            p[..., va] = frm[va] + gv * (to[va] - frm[va])
            p[..., fixed] = to[fixed] if side else frm[fixed]
            u0, v0, u1, v1 = spec.get("uv", [0, 0, 16, 16])
            tu = u0 + gu * (u1 - u0)
            tv = (v1 - gv * (v1 - v0)) if va == 1 else (v0 + gv * (v1 - v0))
            n = t.shape[0]
            c = t[np.clip((tv / 16.0 * n).astype(int), 0, n - 1), np.clip((tu / 16.0 * n).astype(int), 0, n - 1)]
            keep = c[..., 3] > 8
            p, c = p[keep], c[keep].astype(float)
            rot = e.get("rotation")
            if rot and rot.get("angle"):
                a = math.radians(rot["angle"])
                o = np.array(rot["origin"], float)
                q = p - o
                i, j = {"x": (1, 2), "y": (2, 0), "z": (0, 1)}[rot["axis"]]
                qi, qj = q[:, i] * math.cos(a) - q[:, j] * math.sin(a), q[:, i] * math.sin(a) + q[:, j] * math.cos(a)
                q[:, i], q[:, j] = qi, qj
                p = q + o
            pts.append(p)
            cols.append(c)
    return np.concatenate(pts), np.concatenate(cols)


def _lerp_pose(a, b, f):
    t = tuple(a["t"][i] + (b["t"][i] - a["t"][i]) * f for i in range(3))
    qa, qb = a["q"], b["q"]
    dot = sum(qa[i] * qb[i] for i in range(4))
    if dot < 0:
        qb, dot = tuple(-c for c in qb), -dot
    q = tuple(qa[i] + (qb[i] - qa[i]) * f for i in range(4))
    n = math.sqrt(sum(c * c for c in q))
    sa = a["s"] if isinstance(a["s"], (list, tuple)) else (a["s"],) * 3
    sb = b["s"] if isinstance(b["s"], (list, tuple)) else (b["s"],) * 3
    return {"t": t, "q": tuple(c / n for c in q), "s": tuple(sa[i] + (sb[i] - sa[i]) * f for i in range(3))}


def part_pose(p, tick, size=DAY):
    """A part's transformation at a tick: its pose, or where its glide to the frame of the moment has got."""
    base = {"t": p["t"], "q": p["q"], "s": p["s"]}
    f = frame_of(p, tick, size)
    if f < 0:
        return base
    frames = p["frames"]
    into = (tick % p["every"]) / float(p["every"])
    prev = frames[(f - 1) % len(frames)] if frame_of(p, tick - p["every"], size) >= 0 else base
    return _lerp_pose(prev, frames[f], into)


def scene_points(book, tick, eye, fwd, px_per_block):
    """World points, colours, sizes and alpha of every display the scenes show at a tick (a day's tick; a scene of
    several days is shown on its first day unless tick is past 24000)."""
    import numpy as np
    import propview
    out = []
    for s in book.scenes:
        ct = tick % (s["days"] * DAY)
        for rig in s["_rigs"]:
            if rig.show and not within(ct, rig.show[0], rig.show[1], s["days"] * DAY):
                continue
            x, y, z, yaw, pitch = rig.pose(ct)
            qe = q_entity(yaw, pitch)
            for p in rig.parts:
                code = rig.looks_at(p, ct)
                if not code:
                    continue
                name = _names().get((ITEM, code))
                if name is None:
                    continue
                pose = part_pose(p, ct, s["days"] * DAY)
                sc = pose["s"] if isinstance(pose["s"], (list, tuple)) else (pose["s"],) * 3
                dist = max(1.0, float(np.dot(np.array([x, y, z]) - eye, fwd)))
                pxb = px_per_block / dist
                big = max(sc)
                step = 0.25 if pxb * big / 16.0 * 0.5 > 1.0 else (0.5 if pxb * big / 16.0 > 1.0 else 1.0)
                if name == "light_beam":
                    pts, col = _rgba_points(name, max(step, 0.5))
                else:
                    pts, col = propview.points("world", name, step)
                    col = np.concatenate([col, np.full((len(col), 1), 255.0)], 1)
                m = (pts - 8.0) / 16.0 * np.array(sc)
                R = _qmat(q_mul(qe, pose["q"]))
                w = m @ R.T + np.array(q_rot(qe, pose["t"])) + np.array([x, y, z])
                out.append((w, col, np.full(len(w), step / 16.0 * big, np.float32)))
    if not out:
        return None
    return (np.concatenate([o[0] for o in out]), np.concatenate([o[1] for o in out]),
            np.concatenate([o[2] for o in out]))


def _qmat(q):
    import numpy as np
    x, y, z, w = q
    return np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
                     [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                     [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])


def decor_at_tick(book, decor, tick):
    """decor.json as the island shows it at a tick: the props the scenes took away gone, street lamps lit or not."""
    taken = {spot(*t) for s in book.scenes for t in s.get("takes", [])}
    lamp = {}
    for l in book.lamps:
        lamp[spot(*l["prop"])] = l["lit"] if within(tick % DAY, l["on"], l["off"]) else l["unlit"]
    props = []
    for p in decor["props"]:
        k = spot(p["x"], p["y"], p["z"])
        if k in taken:
            continue
        if k in lamp and p["cmd"] == next((l["lit"] for l in book.lamps if spot(*l["prop"]) == k), p["cmd"]):
            p = dict(p, cmd=lamp[k])
        props.append(p)
    return dict(decor, props=props)


def look(book, dump, png, cam, target, tick, fov=70.0, W=1400, H=860, decor=None):
    """One picture: the blocks, the decor as the scenes leave it at the tick, and the scenes' displays."""
    import numpy as np
    from PIL import Image
    import propview
    import views
    yaw, pitch = views.aim(*cam, *target)
    dpath = png + ".depth"
    os.environ["CAST_DEPTH"] = dpath
    try:
        views.shot(dump, png, cam[0], cam[1], cam[2], yaw, pitch, fov, W, H)
    finally:
        del os.environ["CAST_DEPTH"]
    depth = np.fromfile(dpath, dtype=np.float32).reshape(H, W)
    os.remove(dpath)
    img = np.array(Image.open(png).convert("RGB"))
    tmp = png + ".decor.json"
    with open(tmp, "w", encoding="utf-8") as fh:
        json.dump(decor_at_tick(book, decor, tick), fh)
    try:
        propview.overlay(dump, img, depth, cam, target, fov, tmp)
    finally:
        os.remove(tmp)
    _, _, fwd, right, up = propview.camera(cam, target)
    eye = np.array(cam, float)
    tanh, aspect = math.tan(math.radians(fov) / 2.0), W / float(H)
    got = scene_points(book, tick, eye, fwd, (H / 2.0) / tanh)
    if got is not None:
        Pw, C, R = got
        Pw = Pw - eye
        zc = Pw @ fwd
        ok = zc > 0.15
        Pw, C, R, zc = Pw[ok], C[ok], R[ok], zc[ok]
        fx = ((Pw @ right) / (zc * tanh * aspect) + 1.0) * 0.5 * W
        fy = (1.0 - (Pw @ up) / (zc * tanh)) * 0.5 * H
        dist = np.linalg.norm(Pw, axis=1).astype(np.float32)
        size = np.clip(np.ceil(R / zc / tanh * (H / 2.0) + 0.35), 1, 6).astype(np.int32)
        x0 = np.floor(fx - size / 2.0 + 0.5).astype(np.int64)
        y0 = np.floor(fy - size / 2.0 + 0.5).astype(np.int64)
        zbuf = (depth + propview.BIAS).ravel().copy()
        out = img.reshape(-1, 3).astype(np.float32)
        solid = C[:, 3] >= 250
        for opaque in (True, False):
            sel0 = solid if opaque else ~solid
            jobs = []
            for dx in range(6):
                for dy in range(6):
                    sel = sel0 & (size > dx) & (size > dy)
                    if not sel.any():
                        continue
                    xx, yy = x0[sel] + dx, y0[sel] + dy
                    inside = (xx >= 0) & (xx < W) & (yy >= 0) & (yy < H)
                    idx = yy[inside] * W + xx[inside]
                    k = np.nonzero(sel)[0][inside]
                    if opaque:
                        np.minimum.at(zbuf, idx, dist[k])
                    jobs.append((idx, k))
            for idx, k in jobs:
                win = dist[k] <= zbuf[idx] + 1e-5
                if opaque:
                    out[idx[win]] = C[k[win], :3]
                else:
                    a = (C[k[win], 3:4] / 255.0) * 0.55
                    out[idx[win]] = out[idx[win]] * (1.0 - a) + np.minimum(255.0, C[k[win], :3] * 1.3) * a
        img = np.clip(out, 0, 255).astype(np.uint8).reshape(H, W, 3)
    Image.fromarray(img, "RGB").save(png)
    return png


# the pictures: name, camera, target, ticks (a scene of several days: ticks of its cycle), field of view
SHOTS = [
    ("cog_lane", (64.0, 72.0, -298.0), (72.0, 66.0, -380.0), [1500, 2300], 70.0),
    ("cog_moored", (102.0, 74.0, -322.0), (86.0, 68.0, -306.0), [2700], 70.0),
    ("cog_crane", (98.0, 84.0, -330.0), (82.0, 80.0, -302.0), [3050], 70.0),
    ("cog_slew", (70.0, 86.0, -328.0), (82.0, 82.0, -300.0), [3095, 3150], 70.0),
    ("cog_quay", (64.0, 71.0, -307.0), (80.0, 66.0, -298.0), [4300, 5900, 6700], 70.0),
    ("cog_leaving", (60.0, 78.0, -300.0), (78.0, 66.0, -322.0), [8500, 9000], 75.0),
    ("gullrest", (-75.0, 76.0, -358.0), (-40.0, 63.0, -390.0), [150, 700, 5000, 10400], 72.0),
    ("gullrest_row", (-48.0, 66.0, -372.0), (-40.0, 63.0, -385.0), [600], 70.0),
    ("slip", (124.0, 71.0, -306.0), (115.0, 66.5, -298.5), [8000, 30000, 54000, 78000, 102000], 70.0),
    ("slip_launch", (126.0, 69.0, -293.0), (114.0, 64.0, -302.0), [LAUNCH + 200, LAUNCH + 345, LAUNCH + 400,
                                                                    LAUNCH + 1300, LAUNCH + 2000], 75.0),
    ("light", (104.0, 106.0, -462.0), (110.5, 108.0, -481.5), [6000, 18000, 18060], 80.0),
    ("glade", (-283.0, 73.0, -306.0), (-290.0, 70.0, -311.0), [6000, 14000, 20000], 70.0),
    ("covers", (56.0, 84.0, -220.0), (56.0, 78.0, -230.0), [6000, 18000], 80.0),
    ("lamps_harbour", (40.0, 75.0, -282.0), (30.0, 69.0, -268.0), [6000, 18000], 75.0),
]


def pictures(book, out_dir, dump, folder, only=None):
    with open(os.path.join(out_dir, "decor.json"), encoding="utf-8") as fh:
        decor = json.load(fh)
    os.makedirs(folder, exist_ok=True)
    made = []
    for name, cam, target, ticks, fov in SHOTS:
        if only and name not in only:
            continue
        for t in ticks:
            png = os.path.join(folder, "%s_%06d.png" % (name, t))
            look(book, dump, png, cam, target, t, fov=fov, decor=decor)
            made.append(png)
            print(png)
    return made


def main(argv):
    if len(argv) < 2:
        raise SystemExit(__doc__)
    out_dir = argv[1]
    write_dir = argv[2] if len(argv) > 2 and not argv[2].startswith("--") else out_dir
    book = build(out_dir, write_dir)
    if "--look" in argv:
        dump = argv[argv.index("--dump") + 1] if "--dump" in argv else os.path.join(out_dir, "dump")
        only = argv[argv.index("--only") + 1].split(",") if "--only" in argv else None
        pictures(book, out_dir, dump, os.path.join(write_dir, "scenes-look"), only)
    return 0 if not book.isle.warnings else 1


if __name__ == "__main__":
    sys.exit(main(sys.argv))
