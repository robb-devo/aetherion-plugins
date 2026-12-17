"""Interiors: every room a player can walk into is furnished by what its house is for, with props.

Robb, 2026-12-16, on the capital: "ebenso, gibts quasi faktisch KEINE inneneinrichtung. sehr schade." On the
harbour: "bzw, auch hier keine inneneinrichtung". On props: "nich einfach überall hinklatschen. das tankt VIEL zu
viel performance. oder, optimier es." His rule: furniture and objects are never built from blocks, always props;
many and clean, but not so many that a server or a client lags (small pieces joined into one model, moderate
cubes and textures, almost all static).

So a room gets three to six props, each a whole corner of it (AetherionItems/tools/interior_props.py: a bed with
its chest and rug is one model, a hearth with its fire, armchair and log basket another), placed by the room's
role (kit.Building.role; town houses take lot.role, else 'home'; a home with a trade's sign at its door is that
shop; where a builder set none, made_by says what it is: MAKER). A room gets one piece for every PER cells of its
floor, a house or a shop four at most (SMALL), a hall, an inn or a library as many as its role lists. Every
interior prop renders only near a player (decor.json "view", WorldDecor's item display view range: view * 64
blocks at the client's default entity distance): far enough to see the whole room from anywhere in it or its door,
and into it from the street through its windows (VIEW, about 19 blocks), at most VIEW_MOST in a great hall. The
models drop every face nobody can see (interior_props.hide). Its body is barriers (one bumps into a table, not
through it); a light block sits at its flame; the stools and benches of an inn, a tavern, a hall, a library and
the casino are seats (WorldSeats).

What stays free: the cells inside a door or an opening and the next two in, every stair and hole, the way from
the door to every free cell of the room (nothing is placed that cuts the room in two), the cell before a window
for anything that rises above its sill, every NPC's talk room, the cells round a note another pass turns into a
prop (a room its builder furnished keeps its own things), the light blocks. Nothing floats: a piece stands on the
floor of its room, a lamp hangs from its ceiling.

The storeys over the ground storey are closed rooms (the kit builds no stair): they get one piece (two in a big
building) only where a window looks at its front ("furnish what the windows show"), and only while the chunk's
props stay under BUDGET. Every building takes its pieces in turn, one a round, so the first pieces of every house
in a chunk come before the last of any. The rooms are read from the blocks as they stand (a builder may cut an
arcade or a porch after the kit), so the pass furnishes whatever stands, however many houses a town has.
check.py's "interiors" rule tests it all on the dump.

    furnish(w, g, log)        after the districts and the street life, before props.dress
"""
import math

import land  # noqa: F401  (sets the toolkit path)
import decor
import kit
import props as PR

DIRS = kit.DIRS
OPP = kit.OPP
FACES = kit.FACES
AIRY = {"air", "cave_air", "light"}
VIEW = 0.3                      # the view range of an interior prop: about 19 blocks at the default entity distance
VIEW_MOST = 0.45                # ... and in a hall, its far corner seen from its door (about 29 blocks)
BUDGET = 40                     # props in one chunk at most, with everything the props pass will add (check: 48)
UPPER_MOST = 2                  # pieces in the closed storeys of a big building (a house: one)
SRC = "interior"


# ---------------------------------------------------------------------------------------------------- the pieces
class Piece:
    """A furniture model as the room sees it. cells: the floor cells it covers, (right, front) of its foot cell in
    the model's frame (front = the way it faces, into the room); the row with the least front stands against a
    wall when `wall`. body: cells that get a barrier (right, front, up). tall: how high it rises (blocks over the
    floor). seats: (right, front, yaw turn) of each seat (decor.seat), keeper: where whoever serves stands (a
    post for the town's life, kept free), use: the cells before it that must stay free to reach it."""

    def __init__(self, kind, cells, body=None, wall=True, tall=1.0, seats=(), keeper=(), use=None, glow=13,
                 walk=()):
        self.kind = kind
        self.cells = tuple(cells)
        self.body = tuple(body) if body is not None else tuple((r, f, 0) for (r, f) in cells if (r, f) not in walk)
        self.wall = wall
        self.tall = tall
        self.seats = tuple(seats)
        self.keeper = tuple(keeper)
        self.walk = tuple(walk)                                  # cells of it one walks over (a rug)
        back = min(f for _, f in self.cells)
        if use is None:
            front = max(f for _, f in self.cells)
            use = tuple((r, front + 1) for (r, f) in self.cells if f == front)
        self.use = tuple(use)
        self.back = back
        self.glow = glow


def P(kind, cells, **kw):
    return Piece(kind, cells, **kw)


W2 = ((0, 0), (1, 0))                                           # two cells along a wall
W3 = ((-1, 0), (0, 0), (1, 0))
SQ = ((0, 0), (1, 0), (0, 1), (1, 1))

PIECES = {
    # the home
    "bed": P("in_bed_red", SQ, body=((0, 0, 0), (0, 1, 0), (1, 0, 0)), walk=((1, 1),), tall=1.0, glow=10),
    "hearth": P("in_hearth", W3 + ((-1, 1), (0, 1), (1, 1)), body=((-1, 0, 0), (0, 0, 0), (1, 0, 0), (1, 1, 0),
                                                                      (-1, 0, 1), (0, 0, 1), (1, 0, 1)),
                walk=((0, 1), (-1, 1)), tall=3.0, glow=14),
    "table": P("in_table", SQ, body=((0, 0, 0), (1, 0, 0)), walk=(), tall=1.0, glow=11),
    "dresser": P("in_dresser", W2, tall=2.3),
    "wardrobe": P("in_wardrobe", W2, tall=2.3),
    "kitchen": P("in_kitchen", W2, tall=2.2, glow=0),
    # trade
    "counter": P("in_counter", W3, wall=False, tall=1.3, keeper=((0, -1),)),
    # the tavern, the inn, the halls
    "bar": P("in_bar", ((-1, -1), (0, -1), (1, -1), (-1, 0), (0, 0), (1, 0), (-1, 1), (0, 1), (1, 1)), tall=2.6,
             walk=((-1, 0), (0, 0), (1, 0)), keeper=((0, 0),), use=((-1, 2), (0, 2), (1, 2))),
    "round_table": P("in_round_table", ((0, 0), (0, 1), (0, -1), (1, 0), (-1, 0)), body=((0, 0, 0),), wall=False,
                     tall=1.0, seats=((0, 1, 180), (0, -1, 0), (1, 0, 90), (-1, 0, -90)),
                     use=((1, 1), (-1, -1), (1, -1), (-1, 1)), glow=11),
    "long_table": P("in_long_table", ((0, -1), (1, -1), (0, 0), (1, 0), (0, 1), (1, 1)), body=((0, 0, 0), (1, 0, 0)),
                    wall=False, tall=1.0, seats=((0, 1, 180), (1, 1, 180), (0, -1, 0), (1, -1, 0)),
                    use=((-1, 0), (2, 0)), glow=11),
    # stores
    "cargo": P("in_cargo", SQ, body=((0, 0, 0), (1, 0, 0), (0, 0, 1), (1, 0, 1), (0, 1, 0), (1, 1, 0)), tall=2.4),
    "barrel_rack": P("in_barrel_rack", W2, body=tuple((r, 0, u) for r in (0, 1) for u in (0, 1)), tall=2.0),
    "hand_cart": P("in_hand_cart", ((0, 0), (0, 1)), body=((0, 0, 0),), wall=False, tall=1.2),
    # work
    "workbench": P("in_workbench", W2, tall=2.2, glow=0),
    "lumber": P("in_lumber", W2, tall=2.6),
    # the clerks, the books
    "desk": P("in_clerk_desk", ((0, -1), (1, -1), (0, 0), (1, 0)), body=((0, 0, 0), (1, 0, 0)), wall=False,
              tall=1.2, walk=((0, -1), (1, -1)), keeper=((0, -1),), glow=11),
    "cabinet": P("in_cabinet", W2, tall=2.6),
    "bookcase": P("in_bookcase", W2, body=tuple((r, 0, u) for r in (0, 1) for u in (0, 1, 2)), tall=3.0),
    "study_table": P("in_study_table", ((0, -1), (1, -1), (0, 0), (1, 0), (0, 1), (1, 1)),
                     body=((0, 0, 0), (1, 0, 0)), wall=False, tall=1.1,
                     seats=((0, 1, 180), (1, 1, 180), (0, -1, 0), (1, -1, 0)), use=((-1, 0), (2, 0)), glow=11),
    "strongbox": P("in_strongbox", ((0, 0),), tall=1.0),
    "lectern": P("in_lectern", ((0, 0),), wall=False, tall=1.6, glow=11),
    # animals
    "stall": P("in_stall", SQ, body=((0, 0, 0), (1, 0, 0)), walk=((0, 1), (1, 1)), tall=1.6),
    "tack": P("in_tack", W2, tall=2.0),
    "hay": P("in_hay", SQ, body=tuple((r, f, u) for (r, f) in SQ for u in (0, 1)), tall=2.0),
    # water and smoke
    "boat": P("in_boat", ((0, -1), (0, 0), (0, 1)), wall=False, tall=1.6, use=((1, 0), (-1, 0))),
    "smoke_rack": P("in_smoke_rack", W2, tall=2.6, glow=9),
    "nets": P("in_nets", W2, tall=2.2),
    # the smith
    "forge": P("in_forge", SQ, body=((0, 0, 0), (1, 0, 0), (0, 0, 1), (1, 0, 1)), walk=((0, 1), (1, 1)), tall=3.0,
               glow=14),
    "anvil": P("in_anvil", W2, wall=False, tall=1.2, use=((0, 1), (1, 1), (0, -1), (1, -1))),
    "smith_rack": P("in_smith_rack", W2, tall=2.2),
    # play
    "card_table": P("in_card_table", ((0, -1), (1, -1), (0, 0), (1, 0), (0, 1), (1, 1)),
                    body=((0, 0, 0), (1, 0, 0)), wall=False, tall=1.0,
                    seats=((0, 1, 180), (1, 1, 180), (0, -1, 0), (1, -1, 0)), use=((-1, 0), (2, 0)), glow=11),
    # the mill
    "flour": P("in_flour", SQ, body=((0, 0, 0), (1, 0, 0), (0, 0, 1), (1, 0, 1), (0, 1, 0), (1, 1, 0)), tall=1.8),
    # the watch
    "arms": P("in_arms", W2, tall=2.2),
    "bunk": P("in_bunk", W2, body=((0, 0, 0), (1, 0, 0), (0, 0, 1), (1, 0, 1)), tall=2.2),
}

TRADES = ("baker", "tailor", "cobbler", "apothecary", "books", "chandler", "butcher", "armourer", "jeweller",
          "saddler", "potter", "clock", "fishmonger", "greengrocer")
for _t in TRADES:
    PIECES["wares_" + _t] = P("in_wares_" + _t, W2, tall=2.4)
QUILTS = ("red", "blue", "green", "ochre")

# what a room is furnished with, by its house's role: the pieces in order (the first ones matter most), the piece
# the closed storeys over it show their windows, and whether a lamp hangs from the ceiling
ROLES = {
    "home": (("hearth", "bed", "table", "dresser", "kitchen"), ("wardrobe", "dresser"), False),
    "cottage": (("hearth", "bed", "table", "kitchen", "dresser"), ("wardrobe",), False),
    "shop": (("@wares", "counter", "@wares", "table"), ("wardrobe", "dresser"), True),   # the trade twice: one is seen
    "tavern": (("bar", "round_table", "hearth", "round_table", "long_table", "round_table", "barrel_rack",
                "round_table", "long_table", "cargo"), ("wardrobe", "bed"), True),
    "inn": (("bar", "long_table", "hearth", "round_table", "round_table", "long_table", "barrel_rack", "round_table",
             "long_table", "round_table", "hearth", "cargo"), ("bed", "wardrobe"), True),
    "warehouse": (("cargo", "barrel_rack", "cargo", "hand_cart", "cargo", "barrel_rack", "cargo", "cargo"),
                  ("cargo",), True),
    "storehouse": (("cargo", "barrel_rack", "hand_cart", "cargo", "barrel_rack", "cargo", "cargo", "hand_cart"),
                   ("cargo",), True),
    "workshop": (("workbench", "lumber", "table", "cargo"), ("cargo",), True),
    "office": (("desk", "cabinet", "strongbox", "bookcase"), ("cabinet",), True),
    "customs": (("desk", "cabinet", "strongbox", "cargo"), ("cabinet",), True),
    "bank": (("desk", "strongbox", "cabinet", "desk", "cabinet", "strongbox", "bookcase", "desk"), ("cabinet",),
             True),
    "exchange": (("desk", "cabinet", "desk", "strongbox", "cabinet", "long_table", "desk", "bookcase"),
                 ("cabinet",), True),
    "hall": (("long_table", "cabinet", "desk", "bookcase", "cabinet", "long_table", "lectern", "bookcase", "desk"),
             ("bookcase",), True),
    "library": (("bookcase", "study_table", "bookcase", "lectern", "bookcase", "study_table", "bookcase",
                 "cabinet", "bookcase", "study_table", "bookcase"), ("bookcase",), True),
    "casino": (("card_table", "bar", "card_table", "round_table", "card_table", "round_table", "card_table",
                "cabinet"), ("cabinet",), True),
    "forge": (("forge", "anvil", "smith_rack", "workbench", "cargo", "arms"), ("cargo",), True),
    "stable": (("stall", "stall", "tack", "hay", "stall"), ("hay",), True),
    "barn": (("hay", "cargo", "hay", "hand_cart"), ("hay",), True),
    "smokehouse": (("smoke_rack", "smoke_rack", "cargo"), ("smoke_rack",), False),
    "fish_hall": (("smoke_rack", "cargo"), (), True),
    "boathouse": (("boat", "nets", "lumber"), ("nets",), True),
    "shipwright": (("boat", "lumber", "workbench"), ("lumber",), True),
    "net_loft": (("nets", "nets", "cargo"), ("nets",), True),
    "ropewalk": (("nets", "cargo", "workbench"), ("nets",), True),
    "chandlery": (("wares_chandler", "counter", "cargo", "barrel_rack"), ("cargo",), True),
    "guardhouse": (("arms", "long_table", "bunk", "barrel_rack"), ("bunk",), True),
    "barracks": (("bunk", "bunk", "long_table", "arms", "bunk"), ("bunk",), True),
    "mill": (("flour", "cargo", "hand_cart", "flour"), ("flour",), True),
    "lodge": (("hearth", "long_table", "bunk", "bunk", "lumber"), ("bunk",), True),
}
SMALL = {"home": 4, "cottage": 4, "shop": 4, "workshop": 4, "office": 4, "customs": 4}   # pieces at most
MOST = {"warehouse": 6, "storehouse": 6}                         # goods along the walls, the floor kept for carts
PER = 9.0                                       # floor cells a piece needs, on average (a room of 36 gets four)
# the trade of a shop's role, read off its word: shop:<trade>; the words streetlife's signs use are the same
TRADE_OF = {"books": "books", "bookseller": "books", "clockmaker": "clock", "fish": "fishmonger", "fruit":
            "greengrocer", "grocer": "greengrocer", "greengrocer": "greengrocer", "jewels": "jeweller",
            "potions": "apothecary", "candles": "chandler", "meat": "butcher", "armour": "armourer",
            "armor": "armourer", "shoes": "cobbler", "cloth": "tailor", "bread": "baker", "saddles": "saddler",
            "pots": "potter", "clocks": "clock"}
# a builder that set no role: what its function builds (made_by, innermost first)
MAKER = {
    "ramparts.tower": None, "ramparts.gatehouse": "guardhouse",
    "harbour.warehouse": "warehouse", "harbour.fishhall": "fish_hall", "harbour.master": "office",
    "harbour.tavern": "tavern", "harbour.shed": "shipwright", "harbour.crane": None,
    "shore.smokehouse": "smokehouse", "shore.lighthouse": "cottage", "shore.gullrest": "cottage",
    "mine.shift_house": "office", "mine.weigh_house": "office", "mine.assay_office": "workshop:assay",
    "mine.sorting_shed": "workshop:sorting", "mine.cart_shed": "storehouse", "mine.winch_house": "workshop:winch",
    "mine.row": "cottage", "farm.stable": "stable", "farm.build": "cottage", "timber.sawmill": "workshop:sawyer",
    "timber.store": "storehouse", "wilds.toll": "customs", "wilds.glade": "cottage", "wilds.mead": "cottage",
    "waste.toll_house": None, "civic.tower": None,
}


def role_of(rec):
    """The role a record's house has: its builder's word, else what made it."""
    b = rec.get("building")
    role = getattr(b, "role", None) if b is not None else None
    role = role or rec.get("role")
    if role:
        return role
    for m in rec.get("made_by", ()):
        if m in MAKER:
            return MAKER[m]
    return "home" if rec.get("lit") else None


def kind_of(role):
    """(the furnishing's key in ROLES, the trade or craft after the colon)."""
    base, _, sub = (role or "").partition(":")
    if base == "shop":
        return "shop", TRADE_OF.get(sub, sub) if sub else None
    return base, sub or None


# ---------------------------------------------------------------------------------------------------- the rooms
def airy(w, x, y, z):
    return w.inside(x, y, z) and w.name(x, y, z) in AIRY


def solid(w, x, y, z):
    if not w.inside(x, y, z):
        return False
    n = w.name(x, y, z)
    return n not in AIRY and n not in ("water", "barrier") and not n.endswith(("_door", "_pane")) and n != "glass"


def glassy(w, x, y, z):
    if not w.inside(x, y, z):
        return False
    n = w.name(x, y, z)
    return n.endswith("_pane") or n in ("glass", "tinted_glass") or n.endswith("_stained_glass")


class Room:
    """One storey of a building as its blocks stand: the cells one stands in (feet at y = floor + 1), the ways in,
    the windows, what must stay free."""

    def __init__(self, w, rec, s, upper):
        self.w, self.rec, self.s, self.upper = w, rec, s, upper
        self.F = s["floor"]
        self.feet = self.F + 1
        self.ceil = s["ceiling"]
        self.height = self.ceil - self.feet                       # free cells over the floor
        cand = set()
        for (x1, z1, x2, z2) in s["rooms"]:
            for x in range(x1, x2 + 1):
                for z in range(z1, z2 + 1):
                    cand.add((x, z))
        self.cand = cand
        y = self.feet
        self.cells = {c for c in cand if solid(w, c[0], self.F, c[1]) and airy(w, c[0], y, c[1])
                      and airy(w, c[0], y + 1, c[1])}
        self.doors_in = {c for c in cand if w.inside(c[0], y, c[1]) and w.name(c[0], y, c[1]).endswith("_door")}
        self.entries = {}                                        # cell -> [direction out]
        self.windows = {}                                        # cell -> (lowest glass y, direction)
        self.holes = set()                                       # cells beside a stair or a hole in the floor
        for (x, z) in self.cells:
            for d, (dx, dz) in DIRS.items():
                n = (x + dx, z + dz)
                if n in self.cells or n in self.doors_in:
                    continue
                if not upper and w.inside(n[0], y, n[1]) and w.name(n[0], y, n[1]).endswith("_door"):
                    self.entries.setdefault((x, z), []).append(d)
                elif not upper and airy(w, n[0], y, n[1]) and airy(w, n[0], y + 1, n[1]):
                    if n in cand or not solid(w, n[0], self.F, n[1]):
                        self.holes.add((x, z))                   # a stair down, a hole, a gap in the floor
                    if n not in cand:
                        self.entries.setdefault((x, z), []).append(d)
                for yy in range(y, min(self.ceil, y + 4)):
                    if glassy(w, n[0], yy, n[1]):
                        lo = self.windows.get((x, z), (99999, d))[0]
                        if yy < lo:
                            self.windows[(x, z)] = (yy, d)
                        break
        self.reach = self._reach()
        self.keep = set()
        for (x, z), ds in self.entries.items():
            self.keep.add((x, z))
            for d in ds:                                         # two cells in from every way in
                dx, dz = DIRS[d]
                for k in (1, 2):
                    self.keep.add((x - dx * k, z - dz * k))
        for (x, z) in self.holes:
            for ax in (-1, 0, 1):
                for az in (-1, 0, 1):
                    self.keep.add((x + ax, z + az))
        self.taken = set()                                       # cells under a piece
        self.blocked = set()                                     # cells one cannot walk through
        self.no_tall = set()                                     # cells under a hanging lamp
        self.lights = {(x, z) for (x, y2, z) in [tuple(p) for p in rec.get("lights", [])] if y2 == self.F + 2}

    def _reach(self):
        """The cells one walks to from a way in (through the doors inside the room too)."""
        if self.upper:
            return set(self.cells)
        seen = set(self.entries)
        todo = list(seen)
        while todo:
            x, z = todo.pop()
            for dx, dz in DIRS.values():
                n = (x + dx, z + dz)
                if n in seen:
                    continue
                if n in self.cells or n in self.doors_in:
                    seen.add(n)
                    todo.append(n)
        return seen & self.cells

    def area(self):
        return len(self.reach)

    def connected(self, extra_blocked, need):
        """Do all free cells (and every cell in `need`) stay reachable from the ways in, with extra_blocked taken?"""
        blocked = self.blocked | extra_blocked
        free = {c for c in self.reach if c not in blocked}
        starts = [c for c in self.entries if c in free] if not self.upper else list(free)[:1]
        if not starts:
            return False
        seen = set(starts)
        todo = list(starts)
        while todo:
            x, z = todo.pop()
            for dx, dz in DIRS.values():
                n = (x + dx, z + dz)
                if n not in seen and (n in free or n in self.doors_in):
                    seen.add(n)
                    todo.append(n)
        if self.upper:
            return all(c in seen for c in need)
        return free <= seen and all(c in seen for c in need)


# ---------------------------------------------------------------------------------------------------- placing
def turn(r, f, face):
    """World (dx, dz) of a model offset (right, front) for a piece whose front looks to `face`."""
    return decor.turn(r, f, PR.yaw_of(face))


class Plan:
    """One piece in one place of a room: its foot cell, the way it looks, its world cells."""

    def __init__(self, room, key, piece, origin, face):
        self.room, self.key, self.piece, self.origin, self.face = room, key, piece, origin, face
        ox, oz = origin

        def at(rf):
            a, b = turn(rf[0], rf[1], face)
            return ox + a, oz + b
        self.cells = [at(c) for c in piece.cells]
        self.walk = {at(c) for c in piece.walk}
        self.use = [at(c) for c in piece.use]
        self.keeper = [at(c) for c in piece.keeper]
        self.body = [at((r, f)) + (u,) for (r, f, u) in piece.body]
        self.blocks = set(self.cells) - self.walk


def fits(room, pl):
    """Does the piece stand here: on the room's own free floor, clear of the ways in and the windows, its back
    against a whole wall (no door, no glass) as high as it rises?"""
    piece = pl.piece
    if piece.tall > room.height + 0.05:
        return False
    for c in pl.cells:
        if c not in room.reach or c in room.taken or c in room.keep:
            return False
    top = room.feet + piece.tall
    bx, bz = DIRS[pl.face]
    for c, (r, f) in zip(pl.cells, piece.cells):
        win = room.windows.get(c)
        if win and top > win[0] + 0.05 and c not in pl.walk:
            return False                                         # it would stand before the glass
        if piece.tall > 1.6 and c in room.no_tall:
            return False                                         # under the hanging lamp
        if piece.wall and f == piece.back:
            wx, wz = c[0] - bx, c[1] - bz
            for y in range(room.feet, min(room.ceil, int(math.ceil(top - 0.05)))):
                if not solid(room.w, wx, y, wz) or glassy(room.w, wx, y, wz):
                    return False
    for k in pl.keeper:
        if k not in room.reach or k in room.taken or (k in room.blocked):
            return False
    return True


DEEP = {"bed", "hearth", "wardrobe", "dresser", "bookcase", "forge", "stall", "bunk", "cargo", "hay", "flour",
        "smoke_rack", "kitchen", "cabinet", "barrel_rack", "lumber", "nets", "arms", "tack", "smith_rack", "workbench"}
FACING = {"counter", "desk", "bar"}


def score(room, pl, salt, toward=None):
    """Lower is better: a wall piece with its back in a corner, beds and hearths deep in the room, counters and
    bars looking at the way in, the pieces spread along the walls; a little of the house's own dice."""
    piece, key, cells = pl.piece, pl.key, pl.cells
    entries = sorted(room.entries) or [min(room.reach)]
    d_in = min(abs(c[0] - e[0]) + abs(c[1] - e[1]) for c in cells for e in entries)
    s = 0.0
    if piece.wall:
        sides = (DIRS[kit.RIGHT[pl.face]], DIRS[kit.LEFT[pl.face]])
        own = set(cells)
        for c, (r, f) in zip(cells, piece.cells):
            if f != piece.back:
                continue
            for (sx, sz) in sides:
                n = (c[0] + sx, c[1] + sz)
                if n not in own and solid(room.w, n[0], room.feet, n[1]):
                    s -= 1.5
    if key in DEEP or key.startswith("wares"):
        s -= 0.6 * min(d_in, 8)
    elif key in FACING:
        fx, fz = DIRS[pl.face]
        ox, oz = pl.origin
        e = min(entries, key=lambda e: abs(e[0] - ox) + abs(e[1] - oz))
        ahead = (e[0] - ox) * fx + (e[1] - oz) * fz
        s -= 2.0 * (ahead > 0) + 0.2 * min(max(ahead, 0), 6)
        s += 0.3 * abs(d_in - 3)
    else:
        s += 0.15 * abs(d_in - 3)
    if toward is not None:
        fx, fz = DIRS[pl.face]
        ox, oz = pl.origin
        s -= 2.0 * (((toward[0] - ox) * fx + (toward[1] - oz) * fz) > 0)
    if room.taken:                                               # spread out: not all in one heap
        gap = min(abs(c[0] - t[0]) + abs(c[1] - t[1]) for c in cells for t in room.taken)
        s -= 0.25 * min(gap, 4)
    if room.upper:
        s += view_bonus(room, pl)
    s += PR.rnd(pl.origin[0], room.feet, pl.origin[1], salt) * 1.2
    return s


def view_bonus(room, pl):
    """A closed storey's piece is for the street: much better where a window looks at its front."""
    fx, fz = DIRS[pl.face]
    for (x, z) in pl.cells:
        for k in range(1, 14):
            c = (x + fx * k, z + fz * k)
            if c in room.windows and room.windows[c][1] == pl.face:
                return -4.0
            if c not in room.cells:
                break
    return 3.0


def choose(room, key, piece, salt, toward=None):
    """The best place for a piece that keeps the room whole (every free cell still reached from the door, the
    cells before the piece and its keeper's place too), or None."""
    best = None
    for c in sorted(room.reach):
        if c in room.taken or c in room.keep:
            continue
        for face in FACES:
            pl = Plan(room, key, piece, c, face)
            if not fits(room, pl):
                continue
            free_use = [u for u in pl.use if u in room.reach and u not in room.taken and u not in pl.blocks
                        and u not in room.blocked]
            if pl.use and not free_use and not room.upper:
                continue
            if not room.upper and not room.connected(pl.blocks, free_use + pl.keeper):
                continue
            if room.upper and view_bonus(room, pl) > 0:
                continue                                         # a closed room's piece is there to be seen
            sc = score(room, pl, salt, toward)
            if best is None or sc < best[0]:
                best = (sc, pl)
    return best[1] if best else None


# ---------------------------------------------------------------------------------------------------- the pass
SMALL_NOTES = {"cask", "case", "crates", "pots", "barrels", "bucket", "baskets", "rope_coil", "lamp"}   # one cell
SEATED = {"tavern", "inn", "library", "casino", "hall", "lodge"}      # rooms where one sits down
GRAND = {"inn", "tavern", "hall", "library", "casino", "exchange", "bank"}
LANTERN, CHANDELIER = "town_lamp_hang", "in_chandelier"


def chunk(x, z):
    return int(math.floor(x)) >> 4, int(math.floor(z)) >> 4


class Budget:
    """The props of every chunk: what stands, what the notes and the lamp marks will bring, what this pass adds."""

    def __init__(self, w):
        self.n = {}
        for e in w.props:
            self.add(e["x"], e["z"])
        for n in getattr(w, "notes", []):
            if n.get("key") not in PR.MARKERS and w.inside(n["x"], n["y"], n["z"]):
                self.add(n["x"], n["z"])
        for m in getattr(w, "lamps", []):
            self.add(m["x"], m["z"])

    def add(self, x, z, k=1):
        c = chunk(x, z)
        self.n[c] = self.n.get(c, 0) + k

    def room(self, x, z, most=BUDGET):
        return self.n.get(chunk(x, z), 0) < most


def view_in(room, x, z):
    """The view range of a prop standing at x z: the room's farthest cell and a step out of its door in reach,
    never less than VIEW (the street before the windows), never more than VIEW_MOST."""
    far = max(math.hypot(cx + 0.5 - x, cz + 0.5 - z) for (cx, cz) in room.cells)
    return round(min(VIEW_MOST, max(VIEW, (far + 4.0) / 64.0)), 2)


class Job:
    """One building: its role, its rooms, the pieces it wants, what it got."""

    def __init__(self, w, rec, signs, held, stages):
        self.w, self.rec = w, rec
        role = role_of(rec)
        kind, sub = kind_of(role)
        if kind == "home":                                       # a trade's sign at its door makes it a shop
            for d in rec.get("doors", []):
                ox, _, oz = d["outside"]
                t = next((signs[(ox + ax, oz + az)] for ax in (-1, 0, 1) for az in (-1, 0, 1)
                          if (ox + ax, oz + az) in signs), None)
                if t in TRADES or t in TRADE_OF:                 # a trade's sign, not a place's ("barn", "pets")
                    role, kind, sub = "shop:" + t, "shop", TRADE_OF.get(t, t)
                    break
        self.role, self.kind, self.sub = role, kind, sub
        self.salt = 7919 + rec["id"] * 31
        self.report = dict(role=role, props=0, pieces=[], lamp=None, seats=0, posts=[], missed=[], crowded=0)
        self.rooms, self.ground, self.uppers = [], None, []
        if kind not in ROLES or not rec.get("storeys"):
            self.report["why"] = "no interior for %s" % (role or "a building without a role")
            return
        storeys = rec["storeys"]
        g = Room(w, rec, storeys[0], upper=False)
        if g.entries:
            self.ground = g
        else:
            self.uppers.append(Room(w, rec, storeys[0], upper=True))
        self.uppers += [Room(w, rec, s, upper=True) for s in storeys[1:]]
        self.rooms = ([self.ground] if self.ground else []) + self.uppers
        if self.ground is not None:
            self.report["ground"] = dict(feet=g.feet, area=g.area(), entries=sorted([x, z] for (x, z) in g.entries))
        for room in self.rooms:
            self._hold(room, held, stages)
        ground, upper, self.hang = ROLES[kind]
        self.queue = []
        for key in ground:
            if key == "@wares":
                trade = sub if sub in TRADES else TRADES[int(PR.rnd(rec["id"], 0, 0, 77) * len(TRADES))]
                key = "wares_" + trade
            self.queue.append(key)
        if kind in ("home", "cottage") and len(self.queue) > 2:  # every home its own: the order after hearth and bed
            rest = self.queue[2:]
            rest.sort(key=lambda k: PR.rnd(rec["id"], len(k), 3, 91))
            self.queue = self.queue[:2] + rest
        self.quota = {False: 0, True: 1 if kind in SMALL else UPPER_MOST}
        if self.ground is not None:                              # as many pieces as the room has floor for
            most = max(2, int(round(self.ground.area() / PER)))
            self.quota[False] = min(most, SMALL.get(kind, MOST.get(kind, len(self.queue))), len(self.queue))
        self.upper_queue = list(upper)
        self.next = {False: 0, True: 0}
        self.placed = {False: 0, True: 0}
        self.quilt = QUILTS[int(PR.rnd(rec["id"], 1, 2, 5) * len(QUILTS))]

    def _hold(self, room, held, stages):
        """What stays free in a room: every NPC's talk room, the cells round a note another pass furnishes."""
        for (x, z) in room.cand:
            if stages.hit((x, room.feet, z, x + 1, room.feet + 2.9, z + 1)):
                room.keep.add((x, z))
        for (x, y, z, key) in held:
            if room.F <= y <= room.ceil and any((x + ax, z + az) in room.cand for ax in (-1, 0, 1)
                                                for az in (-1, 0, 1)):
                r = 1 if key in SMALL_NOTES else 2
                for ax in range(-r, r + 1):
                    for az in range(-r, r + 1):
                        room.keep.add((x + ax, z + az))
                if (x, z) in room.cand and not room.upper:
                    self.report.setdefault("held", []).append(key)

    def piece(self, key):
        p = PIECES[key]
        if key == "bed":
            p = Piece("in_bed_" + self.quilt, p.cells, body=p.body, wall=p.wall, tall=p.tall, walk=p.walk,
                      glow=p.glow)
        return p

    def lamp(self, budget, rules):
        """A lamp hangs from the middle of the ceiling of a shop, a hall, an inn (before the pieces: what is tall
        keeps from under it)."""
        room = self.ground
        if not self.hang or room is None or room.height < 3 or room.area() < 9:
            return
        cx = sum(c[0] for c in room.reach) / float(len(room.reach))
        cz = sum(c[1] for c in room.reach) / float(len(room.reach))
        y = room.ceil - 1
        kind = CHANDELIER if self.kind in GRAND and room.area() >= 24 else LANTERN
        for (x, z) in sorted(room.reach, key=lambda c: ((c[0] + 0.5 - cx) ** 2 + (c[1] + 0.5 - cz) ** 2, c)):
            if not airy(self.w, x, y, z) or not solid(self.w, x, room.ceil, z) or not budget.room(x, z):
                continue
            dry = PR.Dry(self.w)
            e = PR.put(dry, kind, x + 0.5, y, z + 0.5, yaw=0.0, src=SRC)
            e["view"], e["building"], e["piece"] = view_in(room, x + 0.5, z + 0.5), self.rec["id"], "lamp"
            dry.set(x, y, z, "light[level=13]")
            if rules.broken(dry) is not None:
                continue
            dry.commit()
            room.no_tall.add((x, z))
            budget.add(x, z)
            self.report["lamp"] = [x, y, z]
            self.report["props"] += 1
            return

    def step(self, budget, rules, upper):
        """The next piece this building wants that has a place: at most one a round (every building in a chunk
        gets its first pieces before any gets its last); a piece with no place leaves its turn to the next."""
        queue = self.upper_queue if upper else self.queue
        rooms = self.uppers if upper else ([self.ground] if self.ground else [])
        while self.placed[upper] < self.quota[upper] and self.next[upper] < len(queue):
            k = self.next[upper]
            self.next[upper] += 1
            key = queue[k]
            piece = self.piece(key)
            for room in rooms:
                pl = choose(room, key, piece, self.salt + k)
                if pl is None:
                    continue
                if not budget.room(pl.origin[0], pl.origin[1], BUDGET - (4 if upper else 0)):
                    self.report["crowded"] += 1
                    return
                if self.place(room, pl, rules):
                    budget.add(pl.origin[0], pl.origin[1])
                    self.placed[upper] += 1
                    return
            self.report["missed"].append(key)

    def place(self, room, pl, rules):
        w, piece = self.w, pl.piece
        yaw = PR.yaw_of(pl.face)
        ox, oz = pl.origin
        dry = PR.Dry(w)
        e = PR.put(dry, piece.kind, ox + 0.5, room.feet, oz + 0.5, yaw=yaw, src=SRC)
        e["view"], e["building"], e["piece"] = view_in(room, ox + 0.5, oz + 0.5), self.rec["id"], pl.key
        e["cells"] = sorted([x, z] for (x, z) in pl.cells)       # for check.py: where it stands, how high
        e["walk"] = sorted([x, z] for (x, z) in pl.walk)
        e["top"] = round(room.feet + piece.tall, 2)
        if not room.upper:
            for (x, z, u) in pl.body:
                y = room.feet + u
                if dry.name(x, y, z) in ("air", "cave_air"):
                    dry.set(x, y, z, "barrier")
            if piece.glow and decor.WORLD[piece.kind]["lights"]:
                PR.glow(dry, e, piece.glow)
            if self.kind in SEATED:
                for (r, f, t) in piece.seats:
                    dx, dz = decor.turnf(r, f, yaw)
                    sx, sz = round(ox + 0.5 + dx, 3), round(oz + 0.5 + dz, 3)
                    dry.seats.append({"x": sx, "y": round(room.feet + decor.SEAT_TOP / 16.0, 3), "z": sz,
                                      "yaw": decor._norm_yaw(yaw + t), "out": [sx, room.feet, sz]})
        if rules.broken(dry) is not None:
            return False
        dry.commit()
        room.taken.update(pl.cells)
        room.blocked.update(pl.blocks)
        room.keep.update(pl.keeper)
        self.report["props"] += 1
        self.report["pieces"].append(pl.key)
        self.report["seats"] += len(dry.seats)
        self.report["posts"] += [[x, room.feet, z] for (x, z) in pl.keeper]
        return True


def furnish(w, g, log=print):
    """Every building a player walks into gets its interior, by role (see the module's doc)."""
    recs = [r for r in (getattr(w, "buildings", None) or []) if w.inside(r["box"][0], r["box"][1], r["box"][2])
            or w.inside(r["box"][3], r["box"][1], r["box"][5])]
    notes = getattr(w, "notes", [])
    stages = PR.Stages(notes)
    rules = PR.Rules(w, g)
    budget = Budget(w)
    signs = {(n["x"], n["z"]): n.get("text") for n in notes if n.get("key") == "sign"}
    held = [(n["x"], n["y"], n["z"], n.get("key")) for n in notes if n.get("key") not in PR.MARKERS
            and n.get("key") != "sign"]
    held += [(m["x"], m["y"], m["z"], "lamp") for m in getattr(w, "lamps", [])]
    jobs = [Job(w, rec, signs, held, stages) for rec in recs]
    for job in jobs:
        job.rec["interior"] = job.report
    live = [j for j in jobs if j.rooms]
    for job in live:
        job.lamp(budget, rules)
    for _ in range(max([len(j.queue) for j in live] or [0])):
        for job in live:
            if job.ground is not None:
                job.step(budget, rules, upper=False)
    for _ in range(UPPER_MOST):
        for job in live:
            job.step(budget, rules, upper=True)
    # what came of it
    by_role, n_props, n_upper, n_seats, empty = {}, 0, 0, 0, []
    for job in live:
        r = job.report
        n_props += r["props"]
        n_seats += r["seats"]
        n_upper += job.placed[True]
        base = job.kind
        c = by_role.setdefault(base, [0, 0])
        c[0] += 1
        c[1] += r["props"]
        if job.ground is not None and not job.placed[False]:
            empty.append((job.rec["id"], job.role, job.rec["box"][:3], r["missed"], r["crowded"]))
    inner = {}
    for e in w.props:
        if e.get("src") == SRC:
            c = chunk(e["x"], e["z"])
            inner[c] = inner.get(c, 0) + 1
    worst = max(budget.n.items(), key=lambda t: t[1]) if budget.n else ((0, 0), 0)
    log("interiors: %d of %d buildings furnished, %d props (%.1f a building), %d seats; %s" % (
        len([j for j in live if j.report["props"]]), len(recs), n_props, n_props / max(1, len(live)), n_seats,
        ", ".join("%s %d (%d)" % (k, v[0], v[1]) for k, v in sorted(by_role.items()))))
    log("  %d pieces in closed upper storeys (seen through their windows); the fullest chunk %s will hold %d props "
        "(%d of them inside); no role, no interior: %d" % (n_upper, worst[0], worst[1], inner.get(worst[0], 0),
                                                           len(jobs) - len(live)))
    for (i, role, at, missed, crowded) in empty:
        log("  NOTHING INSIDE: building %d (%s) at %d %d %d: no room for %s%s" % (
            i, role, at[0], at[1], at[2], ", ".join(missed) or "-", ", %d crowded out" % crowded if crowded else ""))
    return jobs
