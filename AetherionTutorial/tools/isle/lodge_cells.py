"""Cells that turn the live isle's old masons' lodge into the new one (2026-12-02), for a deploy bundle's cells.txt.

Robb edits the live isle by hand, so the world is not swapped: each cell is set only while it still holds what the
old lodge (or the open air around it) left there. Runs the old and the new _lodge on a canvas that only records,
with the ground at the quarry floor as the generator had it (grass, turned to gravel or coarse dirt by the old
lodge), and prints "x y z before after" lines.

    python lodge_cells.py > cells.txt
"""
import site_quarry as Q

G = Q.G

# the lodge as it stood from 2026-11-30 to 2026-12-02 (site_quarry._lodge before this round)
OLD = '''
def old_lodge(c):
    x1, x2, z1, z2 = -20, -13, -8, -5
    y = G + 1
    for (x, z) in ((x1, z1), (x2, z1), (x1, z2), (x2, z2), ((x1 + x2) // 2, z1)):
        for yy in range(y, y + 3):
            c.set(x, yy, z, "stripped_spruce_log[axis=y]")
    for x in range(x1 - 1, x2 + 2):
        c.set(x, y + 3, z1 - 1, stair(ROOF.pick(x, y + 3, z1 - 1), "south"))
        c.set(x, y + 3, z1, "spruce_planks")
        for i, z in enumerate(range(z1 + 1, z2 + 2)):
            c.set(x, y + 3 - (i + 1) // 2, z, slab(ROOF.pick(x, y, z), top=(i % 2 == 0)))
    for x in range(x1 + 1, x2):
        c.set(x, y, z1, "cobblestone_wall" if x % 3 else "stone_brick_wall")
    c.set(x1 + 1, y, z1 + 1, "stonecutter[facing=south]")
    c.set(x1 + 2, y, z1 + 1, "barrel[facing=up]")
    c.set(x2 - 1, y, z1 + 1, "stone_bricks")
    c.set(x2 - 1, y + 1, z1 + 1, "stone_brick_slab[type=bottom]")
    c.set(x2 - 2, y, z1 + 1, "chiseled_stone_bricks")
    c.set(x2 - 1, y, z1 + 2, "stone_brick_stairs[facing=west,half=bottom]")
    c.set((x1 + x2) // 2, y + 2, z1 + 1, "lantern[hanging=true]")
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            if c.name(x, G, z) in ("grass_block", "dirt"):
                c.set(x, G, z, "gravel" if (x * 3 + z) % 4 else "coarse_dirt")
'''
ns = dict(vars(Q))
exec(OLD, ns)


class Rec:
    """A canvas that only records: air above the floor, grass on it."""

    def __init__(self, base=None):
        self.cells = dict(base or {})

    def at(self, x, y, z):
        return x, y, z

    def set(self, x, y, z, state):
        self.cells[(x, y, z)] = state

    def name(self, x, y, z):
        s = self.cells.get((x, y, z))
        if s is None:
            return "grass_block" if y == G else "air"
        return s.split("[")[0]


def full(state):
    if "[" in state:
        name, rest = state.split("[", 1)
    else:
        name, rest = state, ""
    name = name if ":" in name else "minecraft:" + name
    return name + ("[" + rest if rest else "")


def main():
    old = Rec()
    ns["old_lodge"](old)
    new = Rec()
    for (x, y, z), s in old.cells.items():
        if y == G:
            new.cells[(x, y, z)] = s          # the new lodge sees the floor the old one left
    Q._lodge(new)
    keys = sorted(set(old.cells) | set(new.cells), key=lambda k: (-k[1], k[0], k[2]))
    print("# x y z before-this-round after-this-round (Morningbell, world morningbell): the masons' lodge by the "
          "quarry becomes a framed workshop under a gable roof")
    n = 0
    for k in keys:
        before = old.cells.get(k, "grass_block" if k[1] == G else "air")
        after = new.cells.get(k, "grass_block" if k[1] == G else "air")
        if before == after:
            continue
        print("%d %d %d %s %s" % (k[0], k[1], k[2], full(before), full(after)))
        n += 1
    import sys
    print("%d cells" % n, file=sys.stderr)


if __name__ == "__main__":
    main()
