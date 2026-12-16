"""Whole runs without a server: the planner's rules in Python, a run stitched into one world, its pictures.

  python run.py floor1 <seed> <out dir>        plan a run, build it, draw its map and walk-through views

The plan follows the rules of the plugin's planner (`de.aetherion.dungeons.run.RunPlanner`); the random streams
differ, so a seed here is not the same run there. What it proves is that the pool can make runs and how they look.

Rules: lobby -> spine rooms -> the Warden's hall -> the boss -> the exit, each joined to the next through door mouths
that face each other at a fixed gap (the corridor piece); rooms are turned in quarter turns (north -> east) so a
door meets the corridor; branch rooms hang on spare doors of spine rooms; nothing overlaps (2 cells of rock
between); doors nobody uses are walled with the floor's seal block and get the shut door.

Front door: a room whose pool entry names `enter` is only ever entered by that door (the boss arena: its other
door lies behind the inner gate and leads on to the exit).

Shrine rule (DESIGN 4): a room with a `shrine` mark is never drawn for the spine, only as a branch, and a run
holds one such room at most.
"""
import importlib
import json
import math
import os
import random
import sys

import numpy as np

import core
from core import SIDES, W

sys.path.insert(0, core.TOOLKIT)
import build as toolkit_build  # noqa: E402

DIR = {"MINZ": (0, -1), "MAXX": (1, 0), "MAXZ": (0, 1), "MINX": (-1, 0)}
MARGIN = 2

FLOORS = {
    1: {"gap": 9, "spine": [("SMALL", "MEDIUM"), ("MEDIUM", "LARGE"), ("MEDIUM", "LARGE")], "branches": 2,
        "branch": ("SMALL",), "seal": "deepslate_bricks", "door": "dgn_door", "gate": "dgn_portcullis"},
    # Frostbound: four rooms on the spine, the last of them large or huge; unused doors frozen shut (a wall of
    # packed ice behind the shut door's prop)
    2: {"gap": 9, "spine": [("SMALL", "MEDIUM"), ("MEDIUM", "LARGE"), ("MEDIUM", "LARGE"), ("LARGE", "HUGE")],
        "branches": 2, "branch": ("SMALL",), "seal": "packed_ice", "door": "dgn2_door", "gate": "dgn2_gate"},
    # The Throne of Ashes: six rooms on the spine (no SMALL class on this floor), the last one huge, three
    # branches; the corridors are 11 long; unused doors walled up in the court's brick behind the shut door
    3: {"gap": 11, "spine": [("MEDIUM", "LARGE"), ("LARGE",), ("MEDIUM", "LARGE"), ("LARGE", "HUGE"),
                             ("MEDIUM", "LARGE"), ("HUGE",)],
        "branches": 3, "branch": ("MEDIUM",), "seal": "polished_blackstone_bricks", "door": "dgn3_door",
        "gate": "dgn3_gate"},
}


def turned(side, rot):
    return SIDES[(SIDES.index(side) + rot) % 4]


def opposite(side):
    return SIDES[(SIDES.index(side) + 2) % 4]


class Placed:
    def __init__(self, room, rot, cx, cz, role):
        self.room, self.rot, self.cx, self.cz, self.role = room, rot, cx, cz, role
        self.used = {}                                  # world side -> what is behind it ("in", "out", "branch")
        self.S = room.S

    @property
    def doors(self):
        return [turned(s, self.rot) for s in self.room.doors]

    def box(self):
        h = self.S // 2
        return (self.cx - h, self.cz - h, self.cx + h, self.cz + h)


def overlap(a, b, margin=MARGIN):
    return not (a[2] + margin < b[0] or b[2] + margin < a[0] or a[3] + margin < b[1] or b[3] + margin < a[1])


class Plan:
    def __init__(self, floor, seed):
        self.floor, self.seed = floor, seed
        self.rooms = []            # Placed
        self.links = []            # (index a, side of a, index b, corridor id, corridor rot, cx, cz, half)
        self.shrine = False        # a shrine room is in the run

    def free(self, box):
        if any(overlap(box, p.box()) for p in self.rooms):
            return False
        for (_, _, _, _, _, cx, cz, half) in self.links:
            if overlap(box, (cx - half, cz - half, cx + half, cz + half), 1):
                return False
        return True


def plan(pool, floor, seed, tries=200):
    """pool: {id: built Room}. Returns a Plan, or raises if the pool cannot make a run."""
    cfg = FLOORS[floor]
    gap = cfg["gap"]
    by = {}
    for r in pool.values():
        by.setdefault(r.cls, []).append(r)
    for v in by.values():
        v.sort(key=lambda r: r.id)
    corridors = by.get("CORRIDOR", [])
    for attempt in range(tries):
        rng = random.Random(seed * 1000003 + attempt)
        p = Plan(floor, seed)
        used_ids = set()

        def pick(classes, need_doors, branch=False):
            cands = [r for c in classes for r in by.get(c, []) if r.id not in used_ids and len(r.doors) >= need_doors
                     and ("shrine" not in r.marks or (branch and not p.shrine))]
            if not cands:
                return None
            weights = [r.weight for r in cands]
            return rng.choices(cands, weights)[0]

        def attach(prev, side, room, role):
            """Puts `room` behind the `side` door of `prev`. Returns the Placed or None."""
            dx, dz = DIR[side]
            want = opposite(side)
            front = getattr(room, "enter", None)     # an arena is entered by its front door only
            rots = [(SIDES.index(want) - SIDES.index(d)) % 4 for d in room.doors if front in (None, d)]
            rng.shuffle(rots)
            for rot in rots:
                dist = prev.S // 2 + 1 + gap + room.S // 2
                cx, cz = prev.cx + dx * dist, prev.cz + dz * dist
                q = Placed(room, rot, cx, cz, role)
                kx, kz = prev.cx + dx * (prev.S // 2 + 1 + gap // 2), prev.cz + dz * (prev.S // 2 + 1 + gap // 2)
                if not p.free(q.box()):
                    continue
                half = gap // 2
                if any(o is not prev and overlap((kx - half, kz - half, kx + half, kz + half), o.box(), 1)
                       for o in p.rooms):
                    continue
                cor = rng.choice(corridors) if corridors else None
                prev.used[side] = "out" if role != "branch" else "branch"
                q.used[want] = "in"
                p.rooms.append(q)
                p.links.append((p.rooms.index(prev), side, len(p.rooms) - 1, cor.id if cor else None,
                                0 if side in ("MINZ", "MAXZ") else 1, kx, kz, gap // 2))
                used_ids.add(room.id)
                p.shrine = p.shrine or "shrine" in room.marks
                return q
            return None

        lobby = pick(("LOBBY",), 1)
        if lobby is None:
            raise ValueError("the pool has no lobby")
        cur = Placed(lobby, rng.randrange(4), 0, 0, "lobby")
        p.rooms.append(cur)
        used_ids.add(lobby.id)
        ok = True
        chain = [(c, "room") for c in cfg["spine"]] + [(("WARDEN",), "warden"), (("BOSS",), "boss"),
                                                      (("EXIT",), "exit")]
        for classes, role in chain:
            room = pick(classes, 1 if role == "exit" else 2)
            if room is None:
                raise ValueError("the pool has no room of %s" % (classes,))
            sides = [s for s in cur.doors if s not in cur.used]
            rng.shuffle(sides)
            if role == "exit" and cur.role == "boss":           # the way out lies straight across the arena
                straight = opposite(next(s for s, v in cur.used.items() if v == "in"))
                sides = [s for s in sides if s == straight] or sides
            nxt = None
            for side in sides:
                nxt = attach(cur, side, room, role)
                if nxt:
                    break
            if nxt is None:
                ok = False
                break
            cur = nxt
        if not ok:
            continue
        hosts = [q for q in p.rooms if q.role == "room"]
        made = 0
        for _ in range(cfg["branches"] * 6):
            if made >= cfg["branches"]:
                break
            host = rng.choice(hosts)
            sides = [s for s in host.doors if s not in host.used]
            if not sides:
                continue
            room = pick(cfg["branch"], 1, branch=True)
            if room is None:
                break
            if attach(host, rng.choice(sides), room, "branch"):
                made += 1
        if made < cfg["branches"]:
            continue
        return p
    raise ValueError("no run for seed %d in %d tries" % (seed, tries))


# ---------------------------------------------------------------------------------------------- one world
def _paste(w, room, rot, ox, oy, oz, cache):
    """A turned template into the world at its min corner (ox, oz), floor at oy. Returns the turn function for
    points of the template."""
    S = room.S
    key = (id(room), rot)
    if key not in cache:
        ids = np.array([w.id(toolkit_build.turn_state(s, rot)) if i else 0
                        for i, s in enumerate(room.w.palette)], dtype=np.uint16)
        cache[key] = core.turn_cells(ids[room.sub], rot)
    arr = cache[key]
    y0 = oy - room.D - w.y0
    dst = w.blocks[y0:y0 + arr.shape[0], oz - w.z0:oz - w.z0 + S, ox - w.x0:ox - w.x0 + S]
    np.copyto(dst, arr, where=arr != 0)


def turn_point(S, rot, x, z):
    """A point of a template (continuous, cell (0,0) spans 0..1) after `rot` quarter turns."""
    for _ in range(rot % 4):
        x, z = S - z, x
    return x, z


def build(pool, p, y0=16):
    """The run as one toolkit world plus its props (world coordinates) and a list of labels for the map."""
    cfg = FLOORS[p.floor]
    boxes = [q.box() for q in p.rooms]
    x1 = min(b[0] for b in boxes) - 4
    z1 = min(b[1] for b in boxes) - 4
    x2 = max(b[2] for b in boxes) + 4
    z2 = max(b[3] for b in boxes) + 4
    X0, Z0 = (x1 // 16) * 16, (z1 // 16) * 16
    H = max(q.room.H for q in p.rooms) + y0
    w = W.World(X0, Z0, core.ceil16(x2 - X0 + 1), core.ceil16(z2 - Z0 + 1), 0, core.ceil16(H + 2))
    cache = {}
    props = []
    meta = core.props_meta()

    def add_props(room, rot, ox, oz):
        for e in room.prop_list():
            x, z = turn_point(room.S, rot, e["x"], e["z"])
            props.append(dict(e, x=round(ox + x, 3), y=round(e["y"] + y0, 3), z=round(oz + z, 3),
                              yaw=(e["yaw"] + 90.0 * rot) % 360.0))

    for q in p.rooms:
        ox, oz = q.cx - q.S // 2, q.cz - q.S // 2
        _paste(w, q.room, q.rot, ox, y0, oz, cache)
        add_props(q.room, q.rot, ox, oz)
        seal = w.id(W.norm(cfg["seal"]))
        for side in q.doors:
            if side in q.used:
                continue
            local = SIDES[(SIDES.index(side) - q.rot) % 4]
            cells, (ix, iz) = q.room.mouth(local, 0)
            for (x, y, z) in cells:
                tx, tz = turn_point(q.S, q.rot, x + 0.5, z + 0.5)
                w.blocks[y + y0, oz + int(math.floor(tz)) - w.z0, ox + int(math.floor(tx)) - w.x0] = seal
            mid, _ = q.room.mouth(local, 1)
            mx = sum(c[0] for c in mid) / len(mid) + 0.5
            mz = sum(c[2] for c in mid) / len(mid) + 0.5
            tx, tz = turn_point(q.S, q.rot, mx, mz)
            m = meta[cfg["door"]]
            scale = 5.0 / 3.0
            props.append({"item": core.PROP_ITEM, "cmd": m["cmd"], "x": round(ox + tx, 3), "y": y0 + 1.0,
                          "z": round(oz + tz, 3), "yaw": (core.WALL_YAW[{"MINZ": "north", "MAXX": "east",
                                                                         "MAXZ": "south", "MINX": "west"}[side]]),
                          "scale": scale, "lift": round((8.0 - m["foot"]) / 16.0 * scale, 3)})
    for (a, side, b, cid, crot, cx, cz, half) in p.links:
        if cid is None:
            continue
        cor = pool[cid]
        ox, oz = cx - cor.S // 2, cz - cor.S // 2
        _paste(w, cor, crot, ox, y0, oz, cache)
        add_props(cor, crot, ox, oz)
    w.finalize()
    return w, props


def describe(p):
    out = []
    for i, q in enumerate(p.rooms):
        out.append("%2d %-7s %-22s turn %d at (%4d, %4d) doors %s" % (
            i, q.role, q.room.id, q.rot, q.cx, q.cz,
            " ".join("%s:%s" % (s, q.used.get(s, "shut")) for s in q.doors)))
    return "\n".join(out)


def stats(pool, p, w=None, props=None):
    """What a run costs: props (rooms, corridors, shut doors) and placed blocks."""
    if w is None:
        w, props = build(pool, p)
    light = [i for i, st in enumerate(w.palette) if st.split("[")[0] == "minecraft:light"]
    cells = int(np.count_nonzero(w.blocks)) - int(np.isin(w.blocks, light).sum())
    boxes = [q.box() for q in p.rooms]
    return {"rooms": len(p.rooms), "corridors": len(p.links), "props": len(props), "blocks": cells,
            "lights": int(np.isin(w.blocks, light).sum()),
            "span": (max(b[2] for b in boxes) - min(b[0] for b in boxes) + 1,
                     max(b[3] for b in boxes) - min(b[1] for b in boxes) + 1)}


def pictures(pool, p, folder, y0=16):
    import views
    from PIL import Image, ImageDraw
    w, props = build(pool, p, y0)
    st = stats(pool, p, w, props)
    dump = views.prepare(w, os.path.join(folder, "dump"), props)
    cut_y = y0 + 9
    cdump = views.cut(dump, os.path.join(folder, "cut"), above=cut_y,
                      drop=views.unroof_cells(w.blocks, w.palette, y0, cut_y))
    x1, z1, x2, z2 = w.x0, w.z0, w.x0 + w.sx - 1, w.z0 + w.sz - 1
    out = []
    path, (cx, cz, span) = views.top(cdump, os.path.join(folder, "map.png"), x1, z1, x2, z2, y0 + 40, W=1400)
    im = Image.open(path).convert("RGB")
    dr = ImageDraw.Draw(im)
    k = im.width / span
    for i, q in enumerate(p.rooms):
        px, pz = (q.cx + 0.5 - cx) * k + im.width / 2, (q.cz + 0.5 - cz) * k + im.width / 2
        label = "%d %s" % (i, q.room.title)
        dr.text((px - 4 * len(label), pz - 8), label, font=views.font(15), fill=(255, 255, 255), stroke_width=3,
                stroke_fill=(0, 0, 0))
    dr.text((14, 12), "Floor %d, seed %d: %d rooms, %d props, %d blocks" % (p.floor, p.seed, st["rooms"],
                                                                         st["props"], st["blocks"]),
            font=views.font(20), fill=(40, 30, 20))
    im.save(path)
    out.append(path)
    # walking the run: what one sees stepping out of each corridor into the room it leads to
    for n, (a, side, b, cid, crot, kx, kz, half) in enumerate(p.links):
        dx, dz = DIR[side]
        q = p.rooms[b]
        eye = (q.cx + 0.5 - dx * (q.S // 2 - 2.4), y0 + 2.62, q.cz + 0.5 - dz * (q.S // 2 - 2.4))
        out.append(views.look(dump, os.path.join(folder, "walk_%02d_%s.png" % (n, q.room.id)), eye,
                              (q.cx + 0.5, y0 + 3.0, q.cz + 0.5), fov=86, gain=1.2, gamma=views.GAMMA,
                              void=(6, 6, 8)))
    # the seams: a corridor seen from the room it leaves, and a shut door from inside its room
    for n, (a, side, b, cid, crot, kx, kz, half) in enumerate(p.links[:2]):
        dx, dz = DIR[side]
        q = p.rooms[a]
        eye = (q.cx + 0.5 + dx * (q.S // 2 - 6.5), y0 + 2.62, q.cz + 0.5 + dz * (q.S // 2 - 6.5))
        out.append(views.look(dump, os.path.join(folder, "seam_%02d_%s.png" % (n, q.room.id)), eye,
                              (kx + 0.5, y0 + 2.6, kz + 0.5), fov=80, gain=1.2, gamma=views.GAMMA, void=(6, 6, 8)))
    shut = [(q, s) for q in p.rooms for s in q.doors if s not in q.used]
    for n, (q, side) in enumerate(shut[:2]):
        dx, dz = DIR[side]
        eye = (q.cx + 0.5 + dx * (q.S // 2 - 7.5), y0 + 2.62, q.cz + 0.5 + dz * (q.S // 2 - 7.5))
        out.append(views.look(dump, os.path.join(folder, "shut_%02d_%s.png" % (n, q.room.id)), eye,
                              (q.cx + 0.5 + dx * q.S // 2, y0 + 2.8, q.cz + 0.5 + dz * q.S // 2), fov=80, gain=1.2,
                              gamma=views.GAMMA, void=(6, 6, 8)))
    with open(os.path.join(folder, "plan.txt"), "w", encoding="utf-8") as f:
        f.write(describe(p) + "\n" + json.dumps(st) + "\n")
    return out, st


if __name__ == "__main__":
    mod = importlib.import_module(sys.argv[1])
    seed = int(sys.argv[2])
    pool = {rid: fn() for rid, fn in mod.ROOMS.items()}
    floor = next(iter(pool.values())).floor
    p = plan(pool, floor, seed)
    print(describe(p))
    if len(sys.argv) > 3:
        paths, st = pictures(pool, p, sys.argv[3])
        for path in paths:
            print(path)
    else:
        st = stats(pool, p)
    print(json.dumps(st))
