"""Morningbell's turning things as props (round islewalk; Robb, 2026-12-18: "ebenso, allen windmühlen, das custom
windrad geben. einheit, für alles quasi."): the windmill's sails and the forge's water wheel are the same models as on
every other isle, mill_sails (8484) and water_wheel (8485), turned by AetherionCore's WorldDecor; no block sails and
no block wheel are left.

- MrBirdy's windmill (library.windmill) comes with block sails on its front (+z). sails() finds them in the build:
  the front layers whose blocks form a pattern that a quarter turn about one point maps onto itself (four sails on a
  hub; the tower's wall below its cap does not), the cells of that pattern within its radius, and the windshaft
  between them and the cap. site_farm takes them off before it pastes the mill and stands the sails prop on the hub,
  as big as the sails were. When the build does not show four sails that clearly, it stops and says so: MILL_SAILS in
  library.py can then name the sails by hand.
- The forge's wheel was drawn in blocks until round islewalk; site_forge.WHEEL_CELLS keeps the cells it used.

For a live world (no new island):

    python3 turning.py --builds <morningbell-builds folder> <out dir>

writes <out>/turning_patch.json (the cells to clear in the live world, with the state each gets, and the two props
for its decor.json; apply_turning.py applies it) and <out>/turning_sails.png (the mill's front and side: the cells
taken off in red, the hub in blue) to look at before it goes live.

    python3 turning.py --selftest

finds the sails of a made-up windmill (tower, cap, shaft, four lattice sails, a landing and hay at its foot).
"""
import json
import math
import os
import sys

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
SOFT = {"air", "cave_air", "void_air", "structure_void"}
# the sails prop's reach (blocks per unit of scale) from its hub to a sail's tip: mill_sails.json, gen_world_props
SAILS_REACH = 1.5
WHEEL_REACH = 1.45
MIN_SYMMETRY = 0.6


def _name(state):
    s = state.split("[", 1)[0]
    return s.split(":", 1)[1] if ":" in s else s


def _solid(palette, ids):
    hard = np.array([_name(s) not in SOFT for s in palette])
    return hard[ids]


def _symmetry(grid, hx2, hy2):
    """How much of the cells a quarter turn about (hx2 / 2, hy2 / 2) maps onto cells: 0..1."""
    xs, ys = np.nonzero(grid)
    if not xs.size:
        return 0.0
    # (x, y) -> (hx - (y - hy), hy + (x - hx)); integer when hx2 and hy2 are both even or both odd
    rx = (hx2 + hy2) // 2 - ys
    ry = (hy2 - hx2) // 2 + xs
    ok = (rx >= 0) & (rx < grid.shape[0]) & (ry >= 0) & (ry < grid.shape[1])
    hit = np.zeros(xs.size, bool)
    hit[ok] = grid[rx[ok], ry[ok]]
    return float(hit.mean())


def _best_hub(grid):
    best = (0.0, 0, 0)
    sx, sy = grid.shape
    for hx2 in range(2, 2 * sx - 2):
        for hy2 in range(2, 2 * sy - 2):
            if (hx2 + hy2) % 2:
                continue
            s = _symmetry(grid, hx2, hy2)
            if s > best[0]:
                best = (s, hx2, hy2)
    return best


def sails(palette, ids, low=2, by_hand=None):
    """The block sails on the build's front (+z): (cells [(x, y, z)], hub (x, y, z) of its middle in build cells, may
    be halves, reach in blocks from the hub's middle to the farthest tip). Cells below y = low (hay, barrels at the
    foot) never count. Raises ValueError when the front shows no four sails. by_hand (library.MILL_SAILS): dict(layers=
    k, hub=(x, y), reach=r) names them instead: the front k layers, the cells within r of the hub."""
    solid = _solid(palette, ids)
    sx, sy, sz = solid.shape
    if by_hand:
        k = int(by_hand["layers"])
        hx, hy = (float(v) for v in by_hand["hub"])
        reach = float(by_hand["reach"])
        cells = _take(solid, k, hx, hy, reach, low)
        return cells, (hx, hy, _plane(cells, hx, hy)), reach
    found = None
    for k in range(1, 5):                                   # the sails' slab: the front k layers
        z1 = sz - k
        if z1 < 0:
            break
        grid = solid[:, :, z1:].any(axis=2)
        grid[:, :low] = False
        if grid.sum() < 24:
            continue
        score, hx2, hy2 = _best_hub(grid)
        if score < MIN_SYMMETRY:
            if found:
                break                                       # this layer brought the tower in: the slab ends before
            continue
        found = (k, score, hx2, hy2, grid)
    if not found:
        raise ValueError("no four sails on the front of the build (no quarter-turn pattern in its front layers)")
    k, score, hx2, hy2, grid = found
    hx, hy = hx2 / 2.0, hy2 / 2.0
    # the reach: the farthest cell that the quarter turn maps onto a cell (a sail's tip), plus half a cell
    xs, ys = np.nonzero(grid)
    rx = (hx2 + hy2) // 2 - ys
    ry = (hy2 - hx2) // 2 + xs
    ok = (rx >= 0) & (rx < sx) & (ry >= 0) & (ry < sy)
    hit = np.zeros(xs.size, bool)
    hit[ok] = grid[rx[ok], ry[ok]]
    dist = np.hypot(xs - hx, ys - hy)
    reach = float(dist[hit].max()) + 0.5
    if reach < 4.0:
        raise ValueError("the pattern on the front is too small for sails (reach %.1f)" % reach)
    for name, d in (("right", xs - hx), ("left", hx - xs), ("up", ys - hy), ("down", hy - ys)):
        if not ((d >= 2.5) & hit).any():
            raise ValueError("the sails do not reach %s of the hub" % name)
    cells = _take(solid, k, hx, hy, reach, low)
    return cells, (hx, hy, _plane(cells, hx, hy)), reach


def _plane(cells, hx, hy):
    """The z of the sails' middle: the mean of the cells away from the hub (the shaft and the boss left out); the
    sails prop has its sails in its own middle plane."""
    arms = [z for (x, y, z) in cells if math.hypot(x - hx, y - hy) >= 1.5]
    return sum(arms) / len(arms) if arms else max(z for (_, _, z) in cells)


def _take(solid, k, hx, hy, reach, low):
    """The cells of the front k layers within reach of the hub, and the windshaft behind them."""
    sx, sy, sz = solid.shape
    cells = []
    z1 = sz - k
    for x in range(sx):
        for y in range(low, sy):
            if math.hypot(x - hx, y - hy) > reach:
                continue
            for z in range(z1, sz):
                if solid[x, y, z]:
                    cells.append((x, y, z))
    # the windshaft: from the slab back along the hub while it stands alone (air round it), into the cap
    if hx == int(hx) and hy == int(hy):
        x, y = int(hx), int(hy)
        for z in range(z1 - 1, -1, -1):
            if not solid[x, y, z]:
                break
            around = [solid[x + dx, y + dy, z] for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))
                      if 0 <= x + dx < sx and 0 <= y + dy < sy]
            if any(around):
                break
            cells.append((x, y, z))
    return cells


def sails_prop(hub, reach, x0, y0, z0, yaw=0.0):
    """decor.json's entry for the sails prop on a hub found by sails(), the build's min corner at (x0, y0, z0)."""
    scale = round(reach / SAILS_REACH, 3)
    return {"item": "minecraft:turtle_scute", "cmd": 8484, "x": round(x0 + hub[0] + 0.5, 3), "y": y0 + int(math.floor(hub[1])),
            "z": round(z0 + hub[2] + 0.5, 3), "yaw": yaw, "scale": scale,
            "lift": round(hub[1] - math.floor(hub[1]) + 0.5, 4), "view": 3.0}


def _colour(name):
    for key, c in (("wool", (236, 236, 230)), ("log", (92, 66, 40)), ("wood", (92, 66, 40)), ("planks", (150, 112, 70)),
                   ("fence", (120, 90, 56)), ("trapdoor", (130, 98, 60)), ("stone", (128, 128, 128)),
                   ("cobble", (110, 110, 110)), ("brick", (150, 90, 70)), ("glass", (180, 210, 220)),
                   ("hay", (200, 170, 60)), ("barrel", (120, 84, 50)), ("terracotta", (160, 100, 80))):
        if key in name:
            return c
    return (170, 160, 140)


def preview(palette, ids, cells, hub, path):
    """The build's front (looking north) and its west side, the cells taken off in red, the hub in blue."""
    from PIL import Image
    solid = _solid(palette, ids)
    sx, sy, sz = solid.shape
    taken = np.zeros_like(solid)
    for (x, y, z) in cells:
        taken[x, y, z] = True
    k = 12
    img = Image.new("RGB", ((sx + sz + 3) * k, (sy + 2) * k), (214, 226, 236))
    px = img.load()

    def cell(ix, iy, c):
        for a in range(k - 1):
            for b in range(k - 1):
                px[ix * k + a, (sy - iy) * k + b] = c

    for x in range(sx):                                     # front: the first solid cell from +z
        for y in range(sy):
            for z in range(sz - 1, -1, -1):
                if solid[x, y, z]:
                    cell(x, y, (214, 40, 40) if taken[x, y, z] else _colour(_name(palette[ids[x, y, z]])))
                    break
    for z in range(sz):                                     # west side: the first solid cell from -x
        for y in range(sy):
            for x in range(sx):
                if solid[x, y, z]:
                    cell(sx + 2 + z, y, (214, 40, 40) if taken[x, y, z] else _colour(_name(palette[ids[x, y, z]])))
                    break
    hx, hy = hub[0], hub[1]
    cx, cy = int((hx + 0.5) * k), int((sy - hy + 0.5) * k)
    for a in range(-3, 4):
        for b in range(-3, 4):
            if 0 <= cx + a < img.size[0] and 0 <= cy + b < img.size[1]:
                px[cx + a, cy + b] = (30, 60, 220)
    img.save(path)


def _made_up_mill():
    """A windmill like MrBirdy's as far as the sails go: a stone foot, a timber body, a cap, a shaft, four lattice
    sails on the front (two with cloth), a landing with steps on the west and hay round the foot."""
    palette = ["minecraft:air", "minecraft:cobblestone", "minecraft:spruce_planks", "minecraft:dark_oak_log[axis=z]",
               "minecraft:spruce_fence", "minecraft:white_wool", "minecraft:hay_block", "minecraft:spruce_stairs"]
    sx, sy, sz = 21, 26, 16
    ids = np.zeros((sx, sy, sz), np.int32)
    for x in range(6, 15):
        for z in range(3, 12):
            for y in range(0, 15):
                if (x - 10) ** 2 + (z - 7) ** 2 <= 17:
                    ids[x, y, z] = 1 if y < 6 else 2
            for y in range(15, 18):
                if (x - 10) ** 2 + (z - 7) ** 2 <= 10:
                    ids[x, y, z] = 3 if y == 15 else 2
    hub = (10, 15)
    for z in (12, 13):
        ids[hub[0], hub[1], z] = 3                           # the windshaft out of the cap
    for i in range(1, 10):                                   # four arms on the front layer z = 14 and 15
        for (dx, dy) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            x, y = hub[0] + dx * i, hub[1] + dy * i
            if 0 <= y < sy:
                ids[x, y, 14] = 3
                if i >= 2:
                    ox, oy = (dy, -dx)
                    ids[x + ox, y + oy, 15] = 4
                    if (dx, dy) in ((1, 0), (-1, 0)):
                        ids[x + 2 * ox, y + 2 * oy, 15] = 5
    ids[hub[0], hub[1], 14] = 3
    ids[hub[0], hub[1], 15] = 3
    for x in range(2, 6):                                   # the landing and steps on the west
        for z in range(10, 13):
            ids[x, 2, z] = 2
    for z in range(2, 10):
        ids[4, z // 4, z] = 7
    for x in range(3, 18, 3):                               # hay round the foot, also in front
        ids[x, 0, 15] = 6
        ids[x, 1, 15] = 6
    return palette, ids


def selftest():
    palette, ids = _made_up_mill()
    cells, hub, reach = sails(palette, ids)
    want = set()
    solid = _solid(palette, ids)
    for x in range(ids.shape[0]):
        for y in range(2, ids.shape[1]):
            for z in (14, 15):
                if solid[x, y, z]:
                    want.add((x, y, z))
    want |= {(10, 15, 12), (10, 15, 13)}
    got = set(cells)
    assert hub[:2] == (10.0, 15.0) and 14.0 <= hub[2] <= 15.0, hub
    assert got == want, (sorted(want - got)[:8], sorted(got - want)[:8])
    assert 9.0 <= reach <= 10.5, reach
    assert not any(y < 2 for (_, y, _) in cells), "the hay stays"
    prop = sails_prop(hub, reach, -10, 72, 25)
    assert prop["cmd"] == 8484 and abs(prop["x"] - 0.5) < 1e-9 and prop["y"] == 87 and prop["lift"] == 0.5, prop
    print("selftest: %d cells, hub %s, reach %.1f, scale %.2f" % (len(cells), hub, reach, prop["scale"]))


def main(argv):
    if argv[:1] == ["--selftest"]:
        selftest()
        return
    if len(argv) != 3 or argv[0] != "--builds":
        print(__doc__)
        sys.exit(2)
    import builds
    import library
    import site_farm
    import site_forge
    builds.FOLDER = argv[1]
    out = argv[2]
    os.makedirs(out, exist_ok=True)
    b = library.get("windmill")
    cells, hub, reach, x0, y0, z0 = site_farm.mill_sails(b)
    preview(b.palette, b.ids, [(x, y, z) for (x, y, z) in cells], hub, os.path.join(out, "turning_sails.png"))
    # each cell: where, the state it gets, the state it had (the rollback puts that back)
    clear = [[x0 + x, y0 + y, z0 + z, "minecraft:air", b.palette[b.ids[x, y, z]]] for (x, y, z) in cells]
    clear += [list(c) for c in site_forge.WHEEL_CELLS]
    props = [sails_prop(hub, reach, x0, y0, z0), site_forge.wheel_prop()]
    with open(os.path.join(out, "turning_patch.json"), "w", encoding="utf-8") as f:
        json.dump({"world": "morningbell", "clear": clear, "props": props}, f, indent=1)
    print("windmill: %d cells of sails off, hub %s, reach %.1f -> sails prop scale %.2f" % (
        len(cells), hub, reach, props[0]["scale"]))
    print("forge: %d cells of the block wheel off -> water_wheel prop" % len(site_forge.WHEEL_CELLS))
    print("wrote %s and turning_sails.png" % os.path.join(out, "turning_patch.json"))


if __name__ == "__main__":
    main(sys.argv[1:])
