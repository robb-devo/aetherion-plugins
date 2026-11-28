"""The Sky Path course of hub round 5: its platforms, the jump check, and the launch arcs of wind and clouds.

Vanilla player movement (1.21), enough of it to tell whether a hop is comfortable:
  ground, sprinting: +0.1274 a tick, friction 0.546;  air, sprinting: +0.02548 a tick, friction 0.91
  jump: vy = 0.42, plus 0.2 forward when sprinting;  gravity: vy = (vy - 0.08) * 0.98 after each move

A thrown player (wind, little clouds) flies with the same numbers; a push along the ground is cut to 0.546 of
its speed in the first tick, a push in the air is not. That is why the plugin throws in two steps (see throw()).

  python skypath.py            prints how far a sprint jump carries
"""
import math

GROUND_ACC = 0.1 * 1.3 * 0.98
AIR_ACC = 0.02 * 1.3 * 0.98
GROUND_FRICTION = 0.6 * 0.91
AIR_FRICTION = 0.91


def jump_reach(runup, dy):
    """How far (blocks, horizontal) a sprint jump carries from the take-off point to where the feet are back at
    height dy (relative to the take-off floor) on the way down, after `runup` blocks of sprinting from a stand."""
    v = 0.0
    x = -runup
    # run up to the edge
    guard = 0
    while x < 0 and guard < 200:
        v += GROUND_ACC
        x += v
        v *= GROUND_FRICTION
        guard += 1
    # the jump tick: still ground acceleration, plus the sprint-jump push, then ground friction once
    v += GROUND_ACC + 0.2
    d = v
    v *= GROUND_FRICTION
    y = 0.42
    vy = (0.42 - 0.08) * 0.98
    best = None
    for _ in range(80):
        v += AIR_ACC
        nd = d + v
        ny = y + vy
        if vy < 0 and ny <= dy:
            # lands during this tick: interpolate
            f = (y - dy) / (y - ny) if y != ny else 1.0
            best = d + (nd - d) * f
            break
        d, y = nd, ny
        v *= AIR_FRICTION
        vy = (vy - 0.08) * 0.98
    return best


def rect_gap(a, b):
    """a, b = (x0, x1, z0, z1) in block coordinates (inclusive). Returns (gap, run-up available on a along the jump)."""
    ax0, ax1, az0, az1 = a[0], a[1] + 1, a[2], a[3] + 1
    bx0, bx1, bz0, bz1 = b[0], b[1] + 1, b[2], b[3] + 1
    dx = max(0.0, bx0 - ax1, ax0 - bx1)
    dz = max(0.0, bz0 - az1, az0 - bz1)
    gap = math.hypot(dx, dz)
    if dx >= dz:
        run = (ax1 - ax0)
    else:
        run = (az1 - az0)
    return gap, run


def hop_margin(a, ay, b, by):
    """Spare distance of a hop from platform a (floor y ay) to b (floor by): reach minus what is needed.
    A player takes off with the feet centre on the edge and needs the centre 0.25 over the far edge at most."""
    gap, run = rect_gap(a, b)
    need = gap - 0.25
    reach = jump_reach(max(0.0, run - 0.6), by - ay)
    if reach is None:
        return -99.0, gap
    return reach - need, gap


POP = 4          # ticks a thrown player goes straight up before the push (HubParkour.POP)
TRIMS = (10, 16)  # ticks into the throw at which the aim is taken again (HubParkour.TRIMS)


def rise(dy, ticks):
    """start speed that lifts the feet by dy within `ticks` ticks of free flight (HubParkour.rise)"""
    a = (1 - 0.98 ** ticks) / 0.02
    return (dy + 3.92 * (ticks - a)) / a


def rise_after(vy0, k):
    """what is left of that speed k ticks later"""
    q = 0.98 ** k
    return vy0 * q - 3.92 * (1 - q)


def carry(dist, ticks, hold=0.5):
    """horizontal start speed that covers dist within `ticks` airborne ticks for a player who holds W `hold` of
    the time (HubParkour.carry)"""
    f = AIR_FRICTION
    s = (1 - f ** ticks) / (1 - f)
    w = AIR_ACC / (1 - f) * (ticks - f * (1 - f ** ticks) / (1 - f))
    return max(0.0, dist - hold * w) / s


def box_hits(solid_fn, x, y, z):
    """does the player's box (0.6 wide, 1.8 tall, feet at y) reach into a solid block?"""
    e = 1e-7
    for bx in range(math.floor(x - 0.3 + e), math.floor(x + 0.3 - e) + 1):
        for bz in range(math.floor(z - 0.3 + e), math.floor(z + 0.3 - e) + 1):
            for by in range(math.floor(y + e), math.floor(y + 1.8 - e) + 1):
                if solid_fn(bx + 0.5, by + 0.5, bz + 0.5):
                    return True
    return False


def throw(pos, to, ticks, solid_fn, forward=None, grounded=True, lag=0, late=None, limit=200, trace=None,
          slow=0):
    """The throw in steps of the plugin (HubParkour.throwPlayer) as a client plays it.
    Tick 0: straight up, so that nobody is on the ground when the push comes (a push along the ground loses
    almost half of its speed in the first tick). Tick POP: the push towards `to`, aimed from where the server
    believes the player is. At each of TRIMS the aim is taken again for the rest of the flight.
      pos, to   (x, y, z) of the feet;  ticks = planned flight time
      forward   unit (fx, fz) the player holds W towards the whole time, None = hands off
      grounded  the player stood on the ground when thrown (first tick: ground acceleration and friction)
      lag       ticks the server's picture of the player is behind;  late = what the plugin takes that for
                (from the ping; None = it knows exactly)
      slow      ticks every step of the plugin comes late (the server hung): a step that would leave less than
                four ticks of flight is left out, as in the plugin
      solid_fn(x, y, z) -> True inside a solid block (every block counts as a full cube)
    The player is a box; it slides along walls, stops rising under a ceiling and lands on whatever its feet meet.
    Returns (landing (x, y, z), ticks, None) or (None, ticks, why)."""
    if late is None:
        late = lag
    late = min(4, late)
    x, y, z = pos
    vy0 = rise(to[1] - y, ticks)
    vx, vy, vz = 0.0, vy0, 0.0
    on_ground = grounded
    trail = [(x, z)]
    push = (0.0, 0.0)
    pushed_at = POP
    steps = [k + slow for k in (POP,) + TRIMS if ticks - (k + slow) >= 4]
    for t in range(limit):
        if t in steps:
            sx, sz = trail[max(0, len(trail) - 1 - lag)]
            for j in range(max(t - late, pushed_at), t):
                f = AIR_FRICTION ** (j - pushed_at)
                sx += push[0] * f
                sz += push[1] * f
            dx, dz = to[0] - sx, to[2] - sz
            dist = math.hypot(dx, dz)
            v = carry(dist, ticks - t)
            push = (dx / dist * v, dz / dist * v) if dist > 1e-6 else (0.0, 0.0)
            pushed_at = t
            vx, vz = push
            vy = rise_after(vy0, t)
        if forward is not None:
            acc = GROUND_ACC if on_ground else AIR_ACC
            vx += forward[0] * acc
            vz += forward[1] * acc
        ny = y + vy
        if box_hits(solid_fn, x, ny, z):
            if vy < 0:
                return (x, math.floor(ny) + 1.0, z), t, None
            ny = y
            vy = 0.0
        nx = x + vx
        if box_hits(solid_fn, nx, ny, z):
            nx = x
            vx = 0.0
        nz = z + vz
        if box_hits(solid_fn, nx, ny, nz):
            nz = z
            vz = 0.0
        x, y, z = nx, ny, nz
        trail.append((x, z))
        if trace is not None:
            trace.append((t, round(x, 2), round(y, 2), round(z, 2), round(vx, 3), round(vy, 3), round(vz, 3)))
        fr = GROUND_FRICTION if on_ground else AIR_FRICTION
        vx *= fr
        vz *= fr
        vy = (vy - 0.08) * 0.98
        on_ground = False
        if y < 30:
            return None, t, "falls into the void"
    return None, limit, "never lands"


if __name__ == "__main__":
    for run in (0.4, 1.4, 2.4, 3.4):
        print("run-up %.1f:" % run, " ".join("dy %+d: %.2f" % (dy, jump_reach(run, dy)) for dy in (-2, -1, 0, 1)))
