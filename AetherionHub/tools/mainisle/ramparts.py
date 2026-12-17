"""Town walls, towers and gatehouses.

A wall follows a polygon (three cells thick), stands on whatever ground it meets (down the scarp too), carries a
wall-walk behind a corbelled parapet with merlons, and is interrupted by towers at its corners and by gatehouses.
Towers and gatehouses are kit buildings in masonry; a gatehouse's passage is cut through afterwards.
"""
import numpy as np
from scipy import ndimage

from build import Canvas, Mix, mix_set, stair, slab
from noise import hash01
import kit
import town as T

WALLMIX = Mix([("stone_bricks", 5), ("andesite", 2.4), ("cobblestone", 2.0), ("tuff", 0.8),
               ("cracked_stone_bricks", 0.7), ("mossy_stone_bricks", 0.5)], scale=3.0, seed=301)
FOOTMIX = Mix([("cobblestone", 4), ("mossy_cobblestone", 2.2), ("andesite", 2.0), ("tuff", 1.2),
               ("mossy_stone_bricks", 1.0)], scale=2.6, seed=303)
WALKMIX = Mix([("stone_bricks", 4), ("andesite", 2), ("cobblestone", 1.5)], scale=2.2, seed=305)
DIRS = kit.DIRS

TOWER = kit.Style("tower", WALLMIX, "stone_bricks", "stripped_dark_oak", kit.WHITE, kit.SLATE, base2=FOOTMIX)


def wall(w, town, poly, height=8, skip=()):
    """The curtain wall along poly. skip: boxes (x1, z1, x2, z2) left open (gatehouses and towers stand there).
    Marks the wall's cells in the town's grid (call before the houses are set)."""
    y = town.y
    line = town.poly_mask(poly, outline=3)
    inside = town.poly_mask(poly) & ~line
    for (x1, z1, x2, z2) in skip:
        line[town.sl(x1, z1, x2, z2)] = False
    town.use[line] = T.WALL
    town.use[~inside & ~line & (town.use != T.KEEP)] = T.OUT
    outer = line & ndimage.binary_dilation(~inside & ~line, structure=np.ones((3, 3), bool))
    ring = ~inside & ~line & ndimage.binary_dilation(line, structure=np.ones((3, 3), bool))
    for (x1, z1, x2, z2) in skip:
        ring[town.sl(x1 - 1, z1 - 1, x2 + 1, z2 + 1)] = False
    c = Canvas(w, 0, 0, 0)
    zs, xs = np.nonzero(line)
    for iz, ix in zip(zs.tolist(), xs.tolist()):
        x, z = town.x0 + ix, town.z0 + iz
        for yy in range(y + 1, y + height):
            mix_set(c, x, yy, z, FOOTMIX if yy <= y + 2 else WALLMIX)
        mix_set(c, x, y + height, z, WALKMIX)
        mix_set(c, x, y, z, FOOTMIX)
        c.column_down(x, y - 1, z, FOOTMIX.at(x, y - 3, z), limit=40)
        if outer[iz, ix]:
            mix_set(c, x, y + height + 1, z, WALLMIX)
    # the corbelled parapet: one cell out, on upside-down stairs, with merlons
    zs, xs = np.nonzero(ring)
    for iz, ix in zip(zs.tolist(), xs.tolist()):
        x, z = town.x0 + ix, town.z0 + iz
        face = None
        for d, (dx, dz) in DIRS.items():
            jz, jx = iz + dz, ix + dx
            if 0 <= jz < town.sz and 0 <= jx < town.sx and line[jz, jx]:
                face = d
                break
        if face:
            w.set(x, y + height, z, stair("stone_brick", face, top=True))
        else:
            w.set(x, y + height, z, slab("stone_brick", top=True))
        mix_set(c, x, y + height + 1, z, WALLMIX)
        if (x + z) % 2 == 0:
            w.set(x, y + height + 2, z, "stone_brick_wall" if hash01(x, z, 1, 7) < 0.0 else "stone_bricks")
        else:
            w.set(x, y + height + 2, z, slab("stone_brick"))
    return line


def tower(w, town, x, z, size=7, floors=3, storey=5, roof="hip", prof="steep", style=None, seed=0, face="south"):
    """A square tower with its centre at (x, z). Returns the Building."""
    h = size // 2
    lot = town.reserve(x - h, z - h, x + h, z + h, what=T.KEEP, kind="tower", face=face)
    c = lot.canvas(w, town.y)
    st = style or TOWER
    b = kit.Building(c, st, seed=seed + x * 7 + z, ground=storey, storey=storey, lit=False)
    b.wing(0, 0, size - 1, size - 1, floors=floors, stone=floors, roof=roof, prof=prof,
           plain=("north", "south", "west", "east"))
    b.build()
    # arrow slits, a corbel under the eaves
    top = b.fy(floors)
    for f in range(1, floors):
        yy = b.fy(f) + 2
        for (lx, lz) in ((h, 0), (h, size - 1), (0, h), (size - 1, h)):
            c.set(lx, yy, lz, "air")
            c.set(lx, yy + 1, lz, "air")
    for f in range(floors):
        # a ladderless tower is a shell: floors only
        pass
    # footing down the slope
    for lx in range(size):
        for lz in range(size):
            if lx in (0, size - 1) or lz in (0, size - 1):
                wx, wy, wz = c.at(lx, -1, lz)
                c.column_down(lx, -1, lz, FOOTMIX.at(wx, wy - 2, wz), limit=40)
    return b


def gatehouse(w, town, x, z, side, name="gate", seed=0, passage=5, clear=5, floors=4):
    """A gatehouse in the wall at (x, z); `side`: the side of the town it stands on (its outside looks that way).
    Two towers and a bridge room over the passage. Returns (Building, lot)."""
    half = 9
    deep = 3
    if side in ("north", "south"):
        lot = town.reserve(x - half, z - deep, x + half, z + deep, what=T.KEEP, kind="gate", face=side)
    else:
        lot = town.reserve(x - deep, z - half, x + deep, z + half, what=T.KEEP, kind="gate", face=side)
    c = lot.canvas(w, town.y)
    W, D = 2 * half + 1, 2 * deep + 1
    b = kit.Building(c, TOWER, seed=seed, ground=clear + 1, storey=5, lit=False)
    plain = ("north", "south", "west", "east")
    b.wing(0, 0, 6, D - 1, floors=floors, stone=floors, roof="hip", prof="steep", plain=plain)
    b.wing(W - 7, 0, W - 1, D - 1, floors=floors, stone=floors, roof="hip", prof="steep", plain=plain)
    b.wing(5, 0, W - 6, D - 1, floors=floors - 1, stone=floors - 1, axis="x", roof="gable", prof="tall",
           plain=("west", "east"))
    b.build()
    # the passage
    p0 = half - passage // 2
    for lx in range(p0, p0 + passage):
        for lz in range(-1, D + 1):
            for yy in range(1, clear + 1):
                c.set(lx, yy, lz, "air")
    for lz in (0, D - 1):
        c.set(p0, clear, lz, stair("stone_brick", "west", top=True))
        c.set(p0 + passage - 1, clear, lz, stair("stone_brick", "east", top=True))
        for lx in range(p0 - 1, p0 + passage + 1):
            c.set(lx, clear + 1, lz, "stone_bricks" if (lx - p0) % 2 else "polished_andesite")
    # the portcullis hangs raised in the outer arch
    for lx in range(p0 + 1, p0 + passage - 1):
        c.set(lx, clear, D - 1, "iron_bars")
    # slits in the towers, footings
    for f in range(1, floors):
        yy = b.fy(f) + 2
        for tx in (3, W - 4):
            for lz in (0, D - 1):
                c.set(tx, yy, lz, "air")
                c.set(tx, yy + 1, lz, "air")
    for lx in range(W):
        for lz in range(D):
            if p0 <= lx < p0 + passage:
                continue
            if lx in (0, 6, W - 7, W - 1) or lz in (0, D - 1):
                wx, wy, wz = c.at(lx, -1, lz)
                c.column_down(lx, -1, lz, FOOTMIX.at(wx, wy - 2, wz), limit=40)
    town.gates = getattr(town, "gates", {})
    town.gates[name] = dict(lot=lot, canvas=c, p0=p0, passage=passage, depth=D)
    return b, lot
