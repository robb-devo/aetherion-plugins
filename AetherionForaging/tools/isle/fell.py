"""How the Foraging plugin fells a tree (ForagingListener.collectLogs / collectConnectedCanopy), once, for the
generator (forests.py) and the checks (check.py) alike.

  logs_from(cells, start)          the logs one axe hit takes: faces, the eight round it and the nine above it,
                                   as far as 8 across and 28 up or down from the hit, at most 96
  split(cells)                     the logs that some low hit (up to HIT_UP over the lowest log) would leave standing
  canopy(logs, can, near, off)     the canopy the fell takes, in the plugin's order, until its cap of 384
"""
from collections import deque

import numpy as np

MAX_LOGS, SPAN, RISE = 96, 8, 28            # ForagingListener: MAX_LOGS, MAX_HORIZONTAL, MAX_VERTICAL
LEAF_ACROSS, LEAF_UP, CANOPY_MAX = 5, 7, 384  # nearAnyLog (MAX_LEAF_RADIUS + 2, + 4) and the canopy walk's cap
HIT_UP = 6                                  # a player on the ground hits a log up to this far over the stump
FACES = ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))
STEPS = FACES + tuple((dx, dy, dz) for dx in (-1, 0, 1) for dz in (-1, 0, 1) if dx or dz for dy in (0, 1))
RING = FACES + tuple((dx, dy, dz) for dx in (-1, 0, 1) for dy in (-1, 0, 1) for dz in (-1, 0, 1)
                     if dx or dy or dz)
NEAR = (2 * LEAF_UP + 1, 2 * LEAF_ACROSS + 1, 2 * LEAF_ACROSS + 1)   # (y, z, x) box of nearAnyLog


CANOPY_NAMES = ("nether_wart_block", "warped_wart_block", "shroomlight", "azalea", "flowering_azalea",
                "mangrove_roots", "muddy_mangrove_roots", "vine", "glow_lichen")


def is_log(name):
    """ForagingListener.isLog: the log tag, and anything named _wood, _hyphae or _stem (mushroom stems too)."""
    return name.endswith(("_log", "_wood", "_stem", "_hyphae"))


def is_canopy(name):
    """ForagingListener.isCanopy: leaves, saplings, wart blocks, shroomlight, azalea bushes, mangrove roots, vines,
    glow lichen."""
    return name.endswith(("_leaves", "_sapling")) or name in CANOPY_NAMES


def logs_from(cells, start):
    """ForagingListener.collectLogs from one log, in its order."""
    found, seen, queue = [], {start}, deque([start])
    while queue and len(found) < MAX_LOGS:
        c = queue.popleft()
        if c not in cells:
            continue
        if max(abs(c[0] - start[0]), abs(c[2] - start[2])) > SPAN or abs(c[1] - start[1]) > RISE:
            continue
        found.append(c)
        for dx, dy, dz in STEPS:
            q = (c[0] + dx, c[1] + dy, c[2] + dz)
            if q not in seen:
                seen.add(q)
                queue.append(q)
    return found


def starts(cells):
    low = min(c[1] for c in cells)
    return sorted(c for c in cells if c[1] <= low + HIT_UP)


def split(cells):
    """The logs some low hit leaves standing (empty when every low hit fells the whole tree)."""
    cells = set(cells)
    left = set()
    for s in starts(cells):
        got = logs_from(cells, s)
        if len(got) < len(cells):
            left |= cells - set(got)
    return left


def stump(cells):
    """The tree's base (TreeJob.baseLocation): a log of the lowest layer, the one nearest its middle."""
    low = min(c[1] for c in cells)
    base = [c for c in cells if c[1] == low]
    mx, mz = sum(c[0] for c in base) / len(base), sum(c[2] for c in base) / len(base)
    return min(base, key=lambda c: (c[0] - mx) ** 2 + (c[2] - mz) ** 2)


def canopy(logs, can, near, off):
    """ForagingListener.collectConnectedCanopy in its own order: the canopy round each log (faces, then the 26),
    then on by faces while near a log, until 384. `can` and `near` are (y, z, x) boxes whose first cell is at
    `off` (x, y, z); `logs` in the order the fell found them. Returns the box of what it takes."""
    x0, y0, z0 = off
    sy, sz, sx = can.shape
    out = np.zeros(can.shape, bool)
    found = [0]
    queue = deque()

    def take(x, y, z):
        i, j, k = y - y0, z - z0, x - x0
        if 0 <= i < sy and 0 <= j < sz and 0 <= k < sx and can[i, j, k] and not out[i, j, k]:
            out[i, j, k] = True
            found[0] += 1
            queue.append((x, y, z))

    for (x, y, z) in logs:
        for dx, dy, dz in RING:
            take(x + dx, y + dy, z + dz)
    while queue and found[0] < CANOPY_MAX:
        x, y, z = queue.popleft()
        for dx, dy, dz in FACES:
            i, j, k = y + dy - y0, z + dz - z0, x + dx - x0
            if 0 <= i < sy and 0 <= j < sz and 0 <= k < sx and near[i, j, k]:
                take(x + dx, y + dy, z + dz)
    return out
