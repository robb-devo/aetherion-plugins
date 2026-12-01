#!/usr/bin/env python3
"""Flies the dragon's greeting way at a desk: does it fit through the big arch, along the shrine bridge and into the
moon gate, and does it keep away from the sky ship's lap?

  python3 flightplan.py <scan.txt from scan_axis.py> [--picture out.png]

The way, the body's sway and the sizes below mirror `HubEvents.Dragon` (the greeting way); change them together.
The scan of 2026-12-01 lies beside this file (`scan_hub_2026-12-01.txt`). Plain Python 3; the picture needs
matplotlib.
"""
import math
import sys

ALPHA = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz"

# --- mirrored from HubEvents.Dragon ---------------------------------------------------------------------------
CENTRE = (-3.0, 66.0, -5.0)            # events.centre
GATE = (-19.0, 71.0, 0.0)              # middle of the moon gate's opening, on the face the players walk into
WAY = [(37.0, 81.5, 0.5), (25.5, 77.5, 0.5), (10.0, 75.5, 0.3), (-4.5, 75.0, 0.0), (-12.0, 73.2, 0.0), GATE]
SPEED = 0.5                            # blocks a tick on the greeting way
LEAD = 36                              # ticks the ring opens before the head comes out
SCALE = 5.2
SEGMENTS = 25
SEG = 16.0 / 16.0 * SCALE * 0.72 * 0.82
SWAY_SIDE = 2.0                        # blocks to each side on the greeting way
SWAY_UP = 1.0
CALM = 24.0                            # blocks before each end over which the sway dies down
WAVE = 38.0
RING = 8.0                             # the entry ring's radius
EMERGE = 4.0                           # blocks over which a body segment shrinks into the gate
EMERGE_HEAD = 6.5                      # the head is longer: its nose would stick through otherwise
SHIP_GAP = 30.0
# sizes in blocks at full size, from gen_hub_props.py (pixels * SCALE / 16; the head is drawn 1.25 times as big)
PX = SCALE / 16.0
BODY = dict(side=4.27 * PX, up=9.0 * PX, down=4.15 * PX)
LEGS = dict(side=7.3 * PX, up=9.0 * PX, down=9.0 * PX)
HEAD = dict(side=7.0 * PX * 1.25, up=12.5 * PX * 1.25, down=7.8 * PX * 1.25)
PLAYER_TOP = 1.8


def catmull(pts, i, u):
    p0 = pts[max(0, i - 1)]
    p1 = pts[i]
    p2 = pts[i + 1]
    p3 = pts[min(len(pts) - 1, i + 2)]
    u2, u3 = u * u, u * u * u
    return tuple(0.5 * ((2 * b) + (-a + c) * u + (2 * a - 5 * b + 4 * c - d) * u2 + (-a + 3 * b - 3 * c + d) * u3)
                 for a, b, c, d in zip(p0, p1, p2, p3))


def build(way):
    path = []
    for i in range(len(way) - 1):
        for k in range(40):
            path.append(catmull(way, i, k / 40.0))
    path.append(tuple(way[-1]))
    lengths = [0.0]
    for a, b in zip(path, path[1:]):
        lengths.append(lengths[-1] + math.dist(a, b))
    return path, lengths


def along(path, lengths, dist):
    total = lengths[-1]
    if dist <= 0:
        a, b = path[0], path[1]
    elif dist >= total:
        a, b = path[-1], path[-2]
        dist = total - dist
    else:
        lo, hi = 0, len(lengths) - 1
        while hi - lo > 1:
            mid = (lo + hi) // 2
            if lengths[mid] <= dist:
                lo = mid
            else:
                hi = mid
        f = (dist - lengths[lo]) / max(1e-9, lengths[hi] - lengths[lo])
        return tuple(path[lo][k] + (path[hi][k] - path[lo][k]) * f for k in range(3))
    d = math.dist(a, b)
    return tuple(a[k] + (a[k] - b[k]) / d * -dist for k in range(3))


def read_scan(fn):
    tops, room_all, room_hard = {}, {}, {}
    mode = None
    box = None
    with open(fn, encoding="utf-8") as f:
        for raw in f:
            line = raw.strip()
            p = line.split(" ")
            if line.startswith("TOPS"):
                mode, box = "tops", [int(v) for v in (p[2], p[3], p[5], p[6], p[8])]
            elif line.startswith("ROOM"):
                mode, box = "all" if p[1] == "ALL" else "hard", [int(v) for v in (p[3], p[4], p[6], p[7], p[9], p[10], p[12])]
            elif line.startswith("NAMES"):
                mode = None
            elif mode == "tops" and p[0] == "z":
                z = int(p[1])
                for i, ch in enumerate(p[2]):
                    if ch != ".":
                        tops[(box[0] + i, z)] = box[4] + ALPHA.index(ch)
            elif mode in ("all", "hard") and p[0] == "x":
                x = int(p[1])
                target = room_all if mode == "all" else room_hard
                for i, field in enumerate(p[2:]):
                    z = box[2] + i
                    if field == "-":
                        continue
                    for k in range(0, len(field), 2):
                        y0, y1 = box[6] + ALPHA.index(field[k]), box[6] + ALPHA.index(field[k + 1])
                        for y in range(y0, y1 + 1):
                            target[(x, y, z)] = True
    return tops, room_all, room_hard, box


def calm_at(d, total):
    """the sway dies down towards both ends, smoothly (smoothstep), as in Dragon.body()"""
    c = max(0.0, min(1.0, min(d, total - d) / CALM))
    return c * c * (3 - 2 * c)


def ship_lap(n=720):
    out = []
    for i in range(n):
        a = math.radians(98) + 2 * math.pi * i / n
        r = 70 - 6 * math.cos(a)
        out.append((CENTRE[0] + math.cos(a) * r, CENTRE[1] + 40 - 4 * math.cos(a) + 0.8 * math.sin(10 * a),
                    CENTRE[2] + math.sin(a) * r))
    return out


def main():
    if len(sys.argv) < 2:
        print(__doc__)
        return 2
    tops, room_all, room_hard, box = read_scan(sys.argv[1])
    path, lengths = build(WAY)
    total = lengths[-1]
    body_len = (SEGMENTS - 1) * SEG
    print("way %.1f blocks, body %.1f blocks (%d segments of %.2f)" % (total, body_len, SEGMENTS, SEG))
    t_head = LEAD + total / SPEED
    print("ring opens at 0.0 s, head out %.1f s, head at the gate %.1f s, tail in %.1f s"
          % (LEAD / 20.0, t_head / 20.0, (t_head + body_len / SPEED) / 20.0))
    for name, x in (("over the spawn", 25.5), ("in the arch", -4.5), ("mid bridge", -12.0), ("one block before the gate", -18.0)):
        best = min(range(len(path)), key=lambda i: abs(path[i][0] - x))
        print("  %-26s x %6.1f  y %5.1f  after %5.1f blocks (head there %.1f s)"
              % (name, path[best][0], path[best][1], lengths[best], (LEAD + lengths[best] / SPEED) / 20.0))

    # the room: every block the swept body touches, with the sway at its widest
    hits = {"hard": [], "soft": []}
    tight = (99.0, None)
    walk = []
    d = 0.0
    while d <= total:
        p = along(path, lengths, d)
        q = along(path, lengths, d + 0.5)
        fx, fz = q[0] - p[0], q[2] - p[2]
        n = math.hypot(fx, fz) or 1.0
        sx, sz = -fz / n, fx / n
        calm = calm_at(d, total)
        for part, size, emerge in (("body", BODY, EMERGE), ("legs", LEGS, EMERGE), ("head", HEAD, EMERGE_HEAD)):
            vis = max(0.0, min(1.0, (total - d) / emerge))
            if vis <= 0:
                continue
            side = SWAY_SIDE * calm + size["side"] * vis
            up = SWAY_UP * calm + size["up"] * vis
            down = SWAY_UP * calm + size["down"] * vis
            steps = int(side / 0.25) + 1
            for k in range(-steps, steps + 1):
                off = side * k / steps
                # an ellipse, not a box: the body is round, the fin and the legs are in the middle
                frac = math.sqrt(max(0.0, 1.0 - (off / side) ** 2)) if side > 0 else 1.0
                x, z = p[0] + sx * off, p[2] + sz * off
                bx, bz = math.floor(x), math.floor(z)
                lo, hi = p[1] - down * frac, p[1] + up * frac
                for by in range(math.floor(lo), math.floor(hi) + 1):
                    key = (bx, by, bz)
                    inside = box[0] <= bx <= box[1] and box[2] <= bz <= box[3] and box[4] <= by <= box[5]
                    if inside:
                        if key in room_hard:
                            hits["hard"].append((part, key, round(d, 1)))
                        elif key in room_all:
                            hits["soft"].append((part, key, round(d, 1)))
                    elif (bx, bz) in tops and tops[(bx, bz)] >= by:
                        hits["hard"].append((part, key, round(d, 1)))
        # how far the bare body (no sway, no head) stays above somebody standing below it
        ground = None
        bx, bz = math.floor(p[0]), math.floor(p[2])
        for y in range(math.floor(p[1]), 59, -1):
            if (bx, y, bz) in room_all or ((bx, bz) in tops and tops[(bx, bz)] == y and not (box[0] <= bx <= box[1])):
                ground = y + 1
                break
        if ground is not None:
            gap = p[1] - BODY["down"] * max(0.0, min(1.0, (total - d) / EMERGE)) - (ground + PLAYER_TOP)
            walk.append((round(p[0], 1), ground, round(p[1], 1), round(gap, 1)))
            if gap < tight[0] and d < total - 0.5:
                tight = (gap, (round(p[0], 1), ground, round(p[1], 1)))
        d += 0.5
    for kind in ("hard", "soft"):
        seen = {}
        for part, key, at in hits[kind]:
            seen.setdefault(key, (part, at))
        print("%s blocks in the swept body: %d" % (kind, len(seen)))
        for key, (part, at) in sorted(seen.items(), key=lambda e: e[1][1])[:40]:
            print("   %s touches %s at %.1f blocks" % (part, key, at))
    print("the body's underside over a standing player's head, least: %.1f blocks at x %.1f (floor %d, way %.1f)"
          % (tight[0], tight[1][0], tight[1][1], tight[1][2]))

    # the entry ring: nothing of the island may stand in it
    cx, cy, cz = WAY[0]
    worst = None
    for k in range(-int(RING), int(RING) + 1):
        z = math.floor(cz + k)
        reach = math.sqrt(max(0.0, RING * RING - k * k))
        for x in (math.floor(cx) - 1, math.floor(cx), math.floor(cx) + 1):
            top = tops.get((x, z))
            if top is not None and top + 1 > cy - reach:
                worst = max(worst or -99, top + 1 - (cy - reach))
    print("entry ring (radius %.0f at %s): %s" % (RING, WAY[0], "clear of the island" if worst is None else
                                                   "the island reaches %.1f blocks into it" % worst))

    lap = ship_lap()
    gap = min(math.dist(p, s) for p in path[::2] for s in lap)
    ring_gap = min(math.dist((cx, cy + RING * math.sin(a), cz + RING * math.cos(a)), s)
                   for a in [k * math.pi / 8 for k in range(16)] for s in lap)
    print("to the ship's way: the dragon's way %.1f blocks, the ring's rim %.1f blocks (%.0f wanted)%s"
          % (gap, ring_gap, SHIP_GAP, "" if gap >= SHIP_GAP else "  TOO CLOSE"))

    if "--picture" in sys.argv:
        import matplotlib
        matplotlib.use("Agg")
        import matplotlib.pyplot as plt
        out = sys.argv[sys.argv.index("--picture") + 1]
        fig, ax = plt.subplots(figsize=(16, 7))
        # side view on the axis: everything within 3 blocks of z = 0, hard dark, soft green
        for (x, y, z) in room_all:
            if -3 <= z <= 2:
                hard = (x, y, z) in room_hard
                ax.add_patch(plt.Rectangle((x, y), 1, 1, color="#555555" if hard else "#7fbf7f", alpha=0.35, lw=0))
        for (x, z), y in tops.items():
            if -3 <= z <= 2 and not (box[0] <= x <= box[1]):
                ax.add_patch(plt.Rectangle((x, 60), 1, y - 59, color="#555555", alpha=0.15, lw=0))
        for (x, z), y in tops.items():
            if -3 <= z <= 2 and y > box[5]:
                ax.add_patch(plt.Rectangle((x, box[5] + 1), 1, y - box[5], color="#999999", alpha=0.12, lw=0))
        xs = [p[0] for p in path]
        ys = [p[1] for p in path]
        ax.plot(xs, ys, color="#7a3fd0", lw=2, label="the way (body middle)")
        up, down = [], []
        for i, p in enumerate(path):
            dd = lengths[i]
            calm = calm_at(dd, total)
            vis = max(0.0, min(1.0, (total - dd) / EMERGE))
            up.append(p[1] + SWAY_UP * calm + BODY["up"] * vis)
            down.append(p[1] - SWAY_UP * calm - BODY["down"] * vis)
        ax.fill_between(xs, down, up, color="#7a3fd0", alpha=0.18, label="body with sway and fin")
        ax.add_patch(plt.Circle((WAY[0][0], WAY[0][1]), RING, fill=False, color="#d060c0", lw=2))
        ax.plot([25.5], [65 + 1.62], "o", color="#d09000", label="a newcomer's eyes at the spawn")
        ax.set_xlim(52, -30)
        ax.set_ylim(60, 115)
        ax.set_aspect("equal")
        ax.set_xlabel("x (east on the left, the gate on the right)")
        ax.set_ylabel("y")
        ax.legend(loc="upper right")
        ax.set_title("The dragon's greeting way, seen from the south (blocks within 3 of the axis)")
        fig.savefig(out, dpi=110, bbox_inches="tight")
        print("picture: " + out)
    return 0


if __name__ == "__main__":
    sys.exit(main())
