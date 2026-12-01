"""Bridges for the island's brook (own designs, 2026-11-30, made to sit with the library builds round them).

Nothing in the downloads carries a three-wide way over a brook three blocks wide, so these are drawn here, from the
same few materials as the church and the Bell Steps, so that they read as the work of the same masons.

Arch: one round arch over the water and a strip of bank either side of it. The arch is turned in upturned stairs and
ringed in dressed stone; the spandrels and abutments are rubble; a dressed course runs along the deck under low
parapet walls with posts at the ends. Where a bank lies lower than the deck a stair goes down to it, its coping
falling with it as on the Bell Steps. Moss, ferns, a few vines and lily pads settle it into its banks.

Timber: a plank bridge for a short span, on log sills that lie on the banks. Log stringers under its edges carry a
fence rail between corner posts (knee braces under them where they leave a bank, if there is room), and a step at
each end comes up from the bank. It belongs with the timber of the Overlook beside the fall.

A bridge runs along x or z. Its own frame: u along the way (from end A, the lower u, to end B), v across it (the
parapets stand at v = -2 and 2, the deck between them). prepare() shapes the water and the ground under it (call it
from a site's prepare, after the ways are cut), build() raises it.
"""
import layout as L
from build import Mix, mix_set, stair
from noise import hash01, value

RUBBLE = Mix([("cobblestone", 3), ("andesite", 2.5), ("stone", 1.5), ("mossy_cobblestone", 1.8),
              ("tuff", 0.8)], scale=2.2, seed=701)
DRESSED = Mix([("stone_bricks", 6), ("mossy_stone_bricks", 1.6), ("cracked_stone_bricks", 1.0)], scale=2.0, seed=703)
DECK = Mix([("stone_bricks", 3), ("cobblestone", 2), ("andesite", 1.6), ("mossy_stone_bricks", 0.8),
            ("cracked_stone_bricks", 0.6), ("polished_andesite", 0.8)], scale=1.8, seed=707)
WALL = Mix([("stone_brick_wall", 5), ("mossy_stone_brick_wall", 1.8)], scale=2.0, seed=709)
ROCK = Mix([("stone", 3), ("andesite", 2.5), ("mossy_cobblestone", 1.6), ("moss_block", 1.4), ("cobblestone", 1.0),
            ("grass_block", 2.5)], scale=2.0, seed=711)
BANK = Mix([("gravel", 3), ("mossy_cobblestone", 1.5), ("andesite", 1.2), ("moss_block", 1.0)], scale=1.6, seed=713)


class Frame:
    """Where a bridge or stair runs: along x or z through `centre` (its middle on the other axis)."""

    def __init__(self, axis, centre):
        self.axis = axis
        self.c = centre

    def xz(self, u, v):
        return (self.c + v, u) if self.axis == "z" else (u, self.c + v)

    def facing(self, d):
        if self.axis == "z":
            return {"a": "north", "b": "south", "-": "west", "+": "east"}[d]
        return {"a": "west", "b": "east", "-": "north", "+": "south"}[d]

    def side(self, v):
        """For a vine outside the frame at v: which face of its cell touches it."""
        return self.facing("+" if v < 0 else "-")

    def along(self):
        """The axis property of a log lying along the way, and of one lying across it."""
        return ("z", "x") if self.axis == "z" else ("x", "z")


class Arch(Frame):
    """One stone arch bridge.

    ends: the first and last cell of its deck along the way; opening: the first and last cell under the arch;
    channel: the cells of it the water runs through (the rest of the opening is dry bank); deck: the y of the deck
    blocks; water: the y of the water surface. The arch rises from just over the bank to just under the deck."""

    def __init__(self, name, axis, centre, ends, opening, deck, water, channel=None, lamps=("a-", "b+")):
        Frame.__init__(self, axis, centre)
        self.name = name
        self.ua, self.ub = ends
        self.o1, self.o2 = opening
        self.c1, self.c2 = channel or opening
        self.deck = deck
        self.water = water
        self.lamps = lamps            # which end posts carry a Harbour Lamp: end a/b, side -/+
        self.ramp = {"a": 0, "b": 0}  # stairs down beyond each end, worked out by prepare()

    def stair_cells(self, end):
        """[(u, y)] of the stair down beyond an end, from the deck outwards."""
        n = self.ramp[end]
        if end == "a":
            return [(self.ua - k, self.deck - k + 1) for k in range(1, n + 1)]
        return [(self.ub + k, self.deck - k + 1) for k in range(1, n + 1)]

    def footprint(self, margin=0):
        """Every (x, z) the bridge stands on, stairs included."""
        out = []
        for u in range(self.ua - self.ramp["a"] - margin, self.ub + self.ramp["b"] + margin + 1):
            for v in range(-2 - margin, 3 + margin):
                out.append(self.xz(u, v))
        return out

    def middle(self):
        return self.xz((self.o1 + self.o2) // 2, 0)

    def arch(self, u):
        """(open_top, stair_y) of the arch at u: open from the floor up to open_top, an upturned stair at stair_y
        (None where the arch is open right up to the deck). A round arch: the further from its sides, the higher."""
        h = self.deck - 1 - self.water                      # rows between the floor and the deck
        half = (self.o2 - self.o1) // 2
        i = min(u - self.o1, self.o2 - u)
        if i >= half:
            return self.deck - 1, None
        row = h - (half - i)                                # the row of the stair, counted from the lowest (0)
        if row < 0:
            return None, None
        return self.water + row, self.water + 1 + row


def prepare(t, br):
    """The water and the ground under a bridge. Across its whole width the water runs through the channel only, and
    carries on two cells either side to meet its stream or pool; the bank under the arch beside it is dry and level
    with the water; the abutments are dry and solid up to the deck. Beyond each end, where the bank lies lower than
    the deck, a stair goes down to it (br.ramp)."""
    import sites
    H = t.H
    for u in range(br.ua, br.ub + 1):
        for v in range(-4, 5):
            x, z = br.xz(u, v)
            if not t.inb(x, z):
                continue
            zi, xi = z - L.Z0, x - L.X0
            if br.c1 <= u <= br.c2:
                t.stream[zi, xi] = True
                t.water[zi, xi] = br.water
                H[zi, xi] = min(int(H[zi, xi]), br.water - 1) if abs(v) > 2 else br.water - 1
            elif abs(v) <= 2:
                t.stream[zi, xi] = False
                t.water[zi, xi] = -1
                H[zi, xi] = br.water if br.o1 <= u <= br.o2 else br.deck
    for end, step in (("a", -1), ("b", 1)):
        u0 = br.ua if end == "a" else br.ub
        bx, bz = br.xz(u0 + step, 0)
        bank = int(H[bz - L.Z0, bx - L.X0])
        br.ramp[end] = max(0, br.deck - bank)
        for (u, y) in br.stair_cells(end):
            for v in range(-2, 3):
                x, z = br.xz(u, v)
                zi, xi = z - L.Z0, x - L.X0
                t.stream[zi, xi] = False
                H[zi, xi] = y - 1
        # the bank at the stair's foot: level with it across the way and a cell either side
        u_foot = u0 + step * (br.ramp[end] + 1)
        for v in range(-2, 3):
            x, z = br.xz(u_foot, v)
            zi, xi = z - L.Z0, x - L.X0
            if not t.stream[zi, xi]:
                H[zi, xi] = bank
    xs = [x for x, _ in br.footprint(2)]
    zs = [z for _, z in br.footprint(2)]
    sites.clear_box(t, min(xs), min(zs), max(xs), max(zs), 1)


class Timber(Frame):
    """A plank bridge. ends: its end steps, one on each bank (the sills lie one cell in from them, the deck runs from
    sill to sill); deck: the y of the deck slabs (sills, stringers and steps one lower, on banks one lower again).
    posts: where rail posts stand along it besides the sills (u values). flush: the ends ("a", "b") that meet a floor
    as high as the step, where the step is a plain block instead of a stair."""

    def __init__(self, name, axis, centre, ends, deck, posts=(), lamps=(), flush=()):
        Frame.__init__(self, axis, centre)
        self.name = name
        self.ua, self.ub = ends
        self.s1, self.s2 = self.ua + 1, self.ub - 1
        self.deck = deck
        self.posts = sorted(set(posts) | {self.s1, self.s2})
        self.lamps = lamps
        self.flush = flush

    def footprint(self, margin=0):
        out = []
        for u in range(self.ua - margin, self.ub + margin + 1):
            for v in range(-2 - margin, 3 + margin):
                out.append(self.xz(u, v))
        return out

    def middle(self):
        return self.xz((self.ua + self.ub) // 2, 0)


def prepare_timber(t, br):
    """Dry, level banks under the sills and the end steps; the water under the span stays as it is."""
    import sites
    for u in (br.ua, br.s1, br.s2, br.ub):
        for v in range(-2, 3):
            x, z = br.xz(u, v)
            zi, xi = z - L.Z0, x - L.X0
            t.stream[zi, xi] = False
            t.water[zi, xi] = -1
            t.H[zi, xi] = br.deck - 2
    xs = [x for x, _ in br.footprint(2)]
    zs = [z for _, z in br.footprint(2)]
    sites.clear_box(t, min(xs), min(zs), max(xs), max(zs), 1)


def build_timber(c, t, br):
    """Raises a Timber bridge (see the top of this file)."""
    import decor
    D = br.deck
    along, across = br.along()
    for u in (br.s1, br.s2):
        for v in range(-2, 3):
            x, z = br.xz(u, v)
            c.set(x, D - 1, z, "stripped_spruce_log[axis=%s]" % across)
            mix_set(c, x, D - 2, z, RUBBLE)
    for u in range(br.s1, br.s2 + 1):
        for v in range(-2, 3):
            x, z = br.xz(u, v)
            for yy in range(D + 1, D + 4):
                c.set(x, yy, z, "air")
            if abs(v) < 2:
                r = float(hash01(x, 3, z, 731))
                c.set(x, D, z, "dark_oak_slab[type=bottom]" if r < 0.22 else "spruce_slab[type=bottom]")
                continue
            if br.s1 < u < br.s2:
                c.set(x, D - 1, z, "stripped_spruce_log[axis=%s]" % along)
            c.set(x, D, z, "stripped_spruce_log[axis=y]" if u in br.posts else "spruce_fence")
    # knee braces under the stringers where they leave the banks (not where they lie on the water)
    for u, toward in ((br.s1 + 1, "a"), (br.s2 - 1, "b")):
        if br.s1 < u < br.s2:
            for v in (-2, 2):
                x, z = br.xz(u, v)
                if c.is_air(x, D - 2, z):
                    c.set(x, D - 2, z, stair("spruce", br.facing(toward), top=True))
    # the steps up from each bank
    for end, u, toward in (("a", br.ua, "b"), ("b", br.ub, "a")):
        for v in range(-1, 2):
            x, z = br.xz(u, v)
            c.set(x, D - 1, z, "spruce_planks" if end in br.flush else stair("spruce", br.facing(toward)))
            mix_set(c, x, D - 2, z, RUBBLE)
            for yy in range(D, D + 4):
                c.set(x, yy, z, "air")
    # Harbour Lamps on the posts named in br.lamps ("a-": the post over sill a, side -)
    for end, u in (("a", br.s1), ("b", br.s2)):
        for v, sign in ((-2, "-"), (2, "+")):
            if end + sign in br.lamps:
                x, z = br.xz(u, v)
                cx, cz = br.xz(u, 0)
                decor.lamp(c.w, x, D + 1, z, toward=(cx - x, cz - z))
    mx, mz = br.middle()
    c.mark("bridge_" + br.name, mx, D + 1, mz)


def _is_open(br, u, y):
    """Is (u, y) inside the arch (air, or the stair that turns it)?"""
    if not br.o1 <= u <= br.o2:
        return False
    top, st = br.arch(u)
    return top is not None and (br.water < y <= top or y == st)


def build(c, t, br):
    """Raises the bridge (see the top of this file)."""
    import decor
    D, W = br.deck, br.water
    ua, ub, o1, o2 = br.ua, br.ub, br.o1, br.o2
    for u in range(ua, ub + 1):
        under = o1 <= u <= o2
        top, st = br.arch(u) if under else (None, None)
        dry = under and not br.c1 <= u <= br.c2
        for v in range(-2, 3):
            x, z = br.xz(u, v)
            face = abs(v) == 2
            # the deck: paving between the parapets, the dressed course under them
            mix_set(c, x, D, z, DRESSED if face else DECK)
            for yy in range(D + 1, D + 5):
                c.set(x, yy, z, "air")
            # under the deck: the arch and its ring, the spandrels, the abutments down into the bank
            low = (min(t.h(*br.xz(u, 3 if v > 0 else -3)), W) - 1) if face else W
            for yy in range(D - 1, low - 1, -1):
                if under and top is not None and W < yy <= top:
                    c.set(x, yy, z, "air")
                elif yy == st:
                    c.set(x, yy, z, stair("stone_brick", br.facing("a" if u - o1 < o2 - u else "b"), top=True))
                elif under and yy <= W:
                    if dry and yy == W:
                        mix_set(c, x, yy, z, BANK)
                else:
                    ring = any(_is_open(br, u + du, yy + dy) for du in (-1, 0, 1) for dy in (-1, 0, 1))
                    if face or ring:
                        mix_set(c, x, yy, z, DRESSED if ring else RUBBLE)
        # the parapets
        for v in (-2, 2):
            x, z = br.xz(u, v)
            mix_set(c, x, D + 1, z, WALL)
    # posts at the ends of the parapets; a Harbour Lamp on the ones named in br.lamps, its lantern over the way
    for end, u in (("a", ua), ("b", ub)):
        for v, sign in ((-2, "-"), (2, "+")):
            x, z = br.xz(u, v)
            mix_set(c, x, D + 1, z, DRESSED)
            if end + sign in br.lamps:
                cx, cz = br.xz(u, 0)
                decor.lamp(c.w, x, D + 2, z, toward=(cx - x, cz - z), kind="lantern_top")
            else:
                c.set(x, D + 2, z, "stone_brick_slab[type=bottom]")
    # stairs down to a lower bank (a single step needs no cheeks: the posts at the end of the deck frame it)
    for end in ("a", "b"):
        cells = br.stair_cells(end)
        flight(c, t, br, cells, br.facing("b" if end == "a" else "a"), floor=W, cheeks=len(cells) > 1)
    _settle(c, t, br)
    mx, mz = br.middle()
    c.mark("bridge_" + br.name, mx, D + 1, mz)


def flight(c, t, fr, cells, up, floor=None, cheeks=True):
    """A three-wide stone stair: cells [(u, y)] from the top down, y the stair block's; `up` the facing that climbs
    it. Treads of stone-brick stairs on rubble, cheeks of dressed stone whose coping falls with them, a newel at the
    foot. Built down to the ground (prepare the ground under it one below each tread)."""
    for i, (u, y) in enumerate(cells):
        last = i == len(cells) - 1
        for v in range(-2, 3):
            x, z = fr.xz(u, v)
            if abs(v) == 2 and not cheeks:
                continue
            for yy in range(y + 1, y + 5):
                c.set(x, yy, z, "air")
            if abs(v) < 2:
                c.set(x, y, z, stair(("stone_brick", "stone_brick", "andesite", "mossy_stone_brick")[
                    int(hash01(x, 0, z, 713) * 97) % 4], up))
                mix_set(c, x, y - 1, z, RUBBLE)
                c.column_down(x, y - 2, z, "stone", 12)
                continue
            mix_set(c, x, y, z, DRESSED)
            _face(c, t, fr, u, v, y - 1, RUBBLE, floor)
            if last:
                mix_set(c, x, y + 1, z, DRESSED)
                c.set(x, y + 2, z, "stone_brick_slab[type=bottom]")
            else:
                c.set(x, y + 1, z, stair("stone_brick", up))


def _face(c, t, fr, u, v, top, mix, floor=None):
    """An outer column, from `top` down to a block under the ground (or water) beside it."""
    x, z = fr.xz(u, v)
    ox, oz = fr.xz(u, 3 if v > 0 else -3)
    low = t.h(ox, oz) - 1 if floor is None else min(t.h(ox, oz), floor) - 1
    for yy in range(top, low - 1, -1):
        mix_set(c, x, yy, z, mix)


def _settle(c, t, br):
    """Moss, ferns and stones where the bridge meets its banks; vines down the outside of the abutments; lily pads
    on the water beside it."""
    D, W = br.deck, br.water
    near = set(br.footprint(3)) - set(br.footprint(0))
    for (x, z) in sorted(near):
        if not t.inb(x, z):
            continue
        y = t.h(x, z)
        # the island's pale rock bands read as stray white blocks this close to dressed stone
        for yy in range(y, W - 4, -1):
            if c.name(x, yy, z) in ("calcite", "diorite"):
                c.set(x, yy, z, "andesite" if float(hash01(x, yy, z, 725)) < 0.6 else "tuff")
        if t.path[z - L.Z0, x - L.X0]:
            continue
        r = float(hash01(x, 9, z, 717))
        if t.stream[z - L.Z0, x - L.X0]:
            if r < 0.18 and c.is_air(x, W + 1, z) and c.name(x, W, z) == "water":
                c.set(x, W + 1, z, "lily_pad")
            continue
        n = c.name(x, y, z)
        if n not in ("grass_block", "dirt", "coarse_dirt"):
            continue
        fall = max(abs(y - t.h(x + dx, z + dz)) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        if fall >= 2 or float(value(x, z, 3.0, 719)) > 0.62:
            mix_set(c, x, y, z, ROCK)
        if c.is_air(x, y + 1, z) and c.name(x, y, z) in ("grass_block", "moss_block"):
            if r < 0.2:
                c.set(x, y + 1, z, "fern")
            elif r < 0.3 and c.is_air(x, y + 2, z):
                c.set(x, y + 1, z, "large_fern[half=lower]")
                c.set(x, y + 2, z, "large_fern[half=upper]")
            elif r < 0.36:
                c.set(x, y + 1, z, "moss_carpet" if r < 0.33 else "andesite_slab[type=bottom]")
    # vines down the outside of the abutments
    for u in list(range(br.ua, br.o1)) + list(range(br.o2 + 1, br.ub + 1)):
        for v in (-3, 3):
            x, z = br.xz(u, v)
            if float(hash01(x, 11, z, 721)) > 0.55:
                continue
            k = 0
            for yy in range(D - 1, W, -1):
                if not c.is_air(x, yy, z) or k >= 1 + int(hash01(x, 12, z, 723) * 3):
                    break
                c.set(x, yy, z, "vine[%s=true]" % br.side(v))
                k += 1
