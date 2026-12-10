"""The street lamps. The map's lamp posts were stacks of blocks (a sandstone foot, two or three wall blocks, a
copper grate as the head, a copper cap with four trapdoors, a lightning rod) and gave no light. Each becomes a
lamp-post prop of the story set (`lamps/post`, shown by AetherionItems' StorySites) with a real light in its head.

What stays in the world per post: two barrier cells (one cannot walk through the post) and one light block. The
prop itself is a line in story-sites.json: `[x, y, z, "lamps/post", yaw, size]`.
"""
import numpy as np

import core

HEAD = "waxed_oxidized_copper_grate"
CAP = "waxed_oxidized_cut_copper"
SHAFT = ("sandstone_wall", "polished_blackstone_wall")
FOOT = "chiseled_sandstone"
LIGHT = "light[level=14,waterlogged=false]"
BARRIER = "barrier[waterlogged=false]"
PROP = "lamps/post"
PROP_HEIGHT = 2.78                       # of the prop at size 1 (story-props.json)


def posts(w, log=print):
    """Take the block posts out, leave barrier and light. Returns the props: [x, y, z, key, yaw, size]."""
    names = w.names()
    B = w.blocks
    ys, zs, xs = np.nonzero(w.where(lambda n: n == HEAD))
    out, odd = [], 0
    air = 0
    light, barrier = w.id(LIGHT), w.id(BARRIER)
    for y, z, x in zip(ys.tolist(), zs.tolist(), xs.tolist()):
        if names[B[y + 1, z, x]] != CAP or names[B[y - 1, z, x]] != "polished_blackstone_wall":
            odd += 1
            continue
        k = y - 1
        while names[B[k, z, x]] in SHAFT:
            k -= 1
        if names[B[k, z, x]] != FOOT or y - k > 5 or B[k - 1, z, x] == 0:
            odd += 1                                   # one of the few special ones (on a pillar, on a slab): stays
            continue
        cells = [(yy, z, x) for yy in range(k, y + 2)]
        if names[B[y + 2, z, x]] == "lightning_rod":
            cells.append((y + 2, z, x))
        for dz, dx in ((0, 1), (0, -1), (1, 0), (-1, 0)):
            if names[B[y + 1, z + dz, x + dx]] == "waxed_oxidized_copper_trapdoor":
                cells.append((y + 1, z + dz, x + dx))
        for c in cells:
            B[c] = air
        tall = y - k                                    # the head sat this many blocks above the foot's cell
        B[k, z, x] = barrier
        B[k + 1, z, x] = barrier
        B[k + tall - 1, z, x] = light
        size = round((tall + 0.45) / PROP_HEIGHT, 2)    # the prop's lantern comes to where the head was
        out.append([x + core.X0 + 0.5, float(k + core.Y0), z + core.Z0 + 0.5, PROP, 0.0, size])
    log("lamps: %d block posts became props with a light, %d special ones stay" % (len(out), odd))
    return out
