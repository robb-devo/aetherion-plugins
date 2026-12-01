"""Wren's fold on the Tower Meadow: the sheep pasture on the slope under the Old Watch, a stone's throw off the trail
that climbs from the village to Hilde's ring.

Until 2026-12-01 Wren stood at the farm's own fold, seven blocks from Hob and his wheat field: two lessons on one
spot, and the newcomer never left the lane between them (Robb: "nicht die Questlinie crampen"). Now the way from
the field to the first pet leads back through the village and up the hill; the fold is the last stop before the
Old Watch. The farm keeps its paddock (see site_farm._pen), with the cows in it.

What stands here: a fenced paddock with a shelter and a trough, the shepherd's camp beside its gate (a lean-to with
her bed roll, a fire with a pot, her workbench), and the open grass south-west of it where the first wild pet
waits. The lesson's marks: shepherd, pet_bench, pet_meadow, sheep_fold.
"""
import layout as L
from build import Canvas, slab, stair, lantern_post, sign
from noise import hash01

G = 69                               # the paddock's ground
X1, Z1, X2, Z2 = 46, 11, 56, 18      # the paddock's fence
GATE = (51, Z2)                      # in the south fence, at the head of the lane
CAMP = Canvas                        # (type hint only)


def prepare(t):
    import sites
    sites.level_box(t, X1 - 1, Z1 - 1, X2 + 1, Z2 + 4, G, 3)
    sites.clear_box(t, X1 - 3, Z1 - 3, X2 + 4, Z2 + 8, 1)
    # the first wild pet's grass: open, no tree in a throw's way
    sites.clear_disc(t, L.PET_MEADOW[0], L.PET_MEADOW[1], 7)
    sites.clear_box(t, 48, 20, 58, 26, 1)


def build(w, t):
    c = Canvas(w, 0, 0, 0)
    _paddock(c, t)
    _camp(c, t)
    wx, wz = L.WREN
    c.mark("shepherd", wx, t.h(wx, wz) + 1, wz, yaw=0)
    bx, bz = L.PET_BENCH
    by = t.h(bx, bz)
    c.set(bx, by + 1, bz, "crafting_table")
    c.set(bx + 1, by + 1, bz, "barrel[facing=up]")
    c.set(bx + 1, by + 2, bz, "flower_pot")
    c.mark("pet_bench", bx, by + 1, bz)
    mx, mz = L.PET_MEADOW
    c.mark("pet_meadow", mx, t.h(mx, mz) + 1, mz, radius=3.5)
    # the fork on the trail: which way is which
    fx, fz = 49, 36
    fy = t.h(fx, fz)
    if c.is_air(fx, fy + 1, fz) and c.is_air(fx, fy + 2, fz):
        c.set(fx, fy + 1, fz, "spruce_fence")
        sign(c, fx, fy + 2, fz, ["", "Wren's Fold", "^", ""], facing="south", wall=False)
    lantern_post(c, 53, t.h(53, 27) + 1, 27, 3, "spruce", arm="west")


def _paddock(c, t):
    for x in range(X1, X2 + 1):
        for z in range(Z1, Z2 + 1):
            if not t.is_land(x, z):
                continue
            y = t.h(x, z)
            edge = x in (X1, X2) or z in (Z1, Z2)
            if edge:
                if (x, z) == GATE:
                    c.set(x, y + 1, z, "spruce_fence_gate[facing=south,open=false,in_wall=false]")
                elif c.is_air(x, y + 1, z):
                    c.set(x, y + 1, z, "spruce_fence")
                continue
            # trodden ground inside: the sheep have had most of the grass
            r = hash01(x, 3, z, 1601)
            if c.name(x, y, z) == "grass_block" and r < 0.3:
                c.set(x, y, z, "coarse_dirt" if r < 0.2 else "podzol")
    # corner posts a block taller, with the gate's lanterns
    for (x, z) in ((X1, Z1), (X2, Z1), (X1, Z2), (X2, Z2)):
        y = t.h(x, z)
        c.set(x, y + 1, z, "stripped_spruce_log[axis=y]")
        c.set(x, y + 2, z, "spruce_fence")
    for dx in (-1, 1):
        y = t.h(GATE[0] + dx, GATE[1])
        c.set(GATE[0] + dx, y + 1, GATE[1], "stripped_spruce_log[axis=y]")
        c.set(GATE[0] + dx, y + 2, GATE[1], "lantern[hanging=false]")
    # the shelter in the north-east corner: a low roof falling into the fold, hay under it
    y = G
    for x in (X2 - 5, X2 - 1):
        for yy in (y + 1, y + 2, y + 3):
            c.set(x, yy, Z1 + 1, "spruce_fence")
        for yy in (y + 1, y + 2):
            c.set(x, yy, Z1 + 3, "spruce_fence")
    for x in range(X2 - 6, X2 + 1):
        c.set(x, y + 4, Z1 + 1, slab("spruce"))
        c.set(x, y + 3, Z1 + 2, slab("spruce", top=True))
        c.set(x, y + 3, Z1 + 3, slab("spruce"))
    c.set(X2 - 3, y + 1, Z1 + 2, "hay_block[axis=x]")
    c.set(X2 - 2, y + 1, Z1 + 2, "hay_block[axis=z]")
    c.set(X2 - 2, y + 2, Z1 + 2, "hay_block[axis=x]")
    # the trough by the west fence
    c.set(X1 + 1, y + 1, Z1 + 3, "water_cauldron[level=3]")
    c.set(X1 + 1, y + 1, Z1 + 4, "water_cauldron[level=2]")
    c.mark("sheep_fold", (X1 + X2) // 2 - 1, y + 1, (Z1 + Z2) // 2 + 1)


def _camp(c, t):
    """The shepherd's camp east of the gate: a lean-to with a bed roll, a fire with a pot, stools."""
    x0, z0 = 55, 21                     # the lean-to's back (north) row starts here, it opens south
    y = t.h(x0 + 1, z0 + 1)
    for x in (x0, x0 + 3):
        for yy in (y + 1, y + 2):
            c.set(x, yy, z0, "stripped_spruce_log[axis=y]")
        c.set(x, y + 1, z0 + 2, "spruce_fence")
    for x in range(x0 - 1, x0 + 5):
        c.set(x, y + 3, z0 - 1, stair("spruce", "south"))
        c.set(x, y + 3, z0, slab("spruce"))
        c.set(x, y + 2, z0 + 1, slab("spruce", top=True))
        c.set(x, y + 2, z0 + 2, slab("spruce"))
    for x in (x0 + 1, x0 + 2):
        c.set(x, y + 1, z0, "white_wool" if x == x0 + 1 else "light_gray_wool")
    # the bed roll (a carpet over wool reads as a pallet), her pack beside it
    c.set(x0 + 1, y + 1, z0 + 1, "red_carpet")
    c.set(x0 + 2, y + 1, z0 + 1, "red_carpet")
    c.set(x0 + 3, y + 1, z0 + 1, "barrel[facing=up]")
    # the fire a few steps out, a pot over it, two stools
    fx, fz = x0 + 1, z0 + 5
    fy = t.h(fx, fz)
    for (dx, dz) in ((-1, 0), (1, 0), (0, -1), (0, 1)):
        gx, gz = fx + dx, fz + dz
        gy = t.h(gx, gz)
        if c.name(gx, gy, gz) == "grass_block":
            c.set(gx, gy, gz, "coarse_dirt")
    c.set(fx, fy, fz, "coarse_dirt")
    c.set(fx, fy + 1, fz, "campfire[lit=true,signal_fire=false,facing=north]")
    c.set(fx - 2, t.h(fx - 2, fz) + 1, fz, "spruce_stairs[facing=east,half=bottom]")
    c.set(fx + 2, t.h(fx + 2, fz) + 1, fz - 1, "spruce_stairs[facing=west,half=bottom]")
    c.set(fx + 1, t.h(fx + 1, fz + 2) + 1, fz + 2, "stripped_oak_log[axis=x]")
