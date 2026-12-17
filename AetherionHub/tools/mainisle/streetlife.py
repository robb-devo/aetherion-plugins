"""The life of the streets: what a town sets before its houses once they stand.

The houses come from the kit and the lamps from their marks; a street of them is still empty. This pass reads the
built town and leaves notes for props.py: a tub with a clipped tree beside a door, a trough of flowers under a
window, a cask and a case where a trade is plied, a bench, a trade's sign over the door, an awning over a shop's
window, stores stacked against blank walls and in dead corners, lines of pennants across the high street and of
washing across the lanes. Nothing here is a block (Robb, 2026-12-16: things are props, many and clean, never so
many that anything lags), nothing stands in a doorway, in an NPC's talk room, in a lane too narrow for it or in
the riding width of a street, and what would break one of those rules is left out, not moved (optional notes).

  dress(w, box, y, lines=...)     box: (x1, z1, x2, z2); y: the pavement's block level

A trade's sign and its awning hang only over a shop's door: a door knows its building's role (town.tag_doors puts
it on the door note; else the building records in w.buildings), and only a role 'shop:<trade>' gets them, one each,
with the trade's own wares set out beside the door (Robb, 2026-12-17: every shop once, no sign on any other house).
A calm town (the capital) sets out little else: a bench where one would sit, flowers here and there, a workshop's
stock; nothing is stacked against blank walls.
"""
import decor
import kit
import props as PR

DIRS = kit.DIRS
SOFT = {"grass_block", "dirt", "coarse_dirt", "podzol", "moss_block", "rooted_dirt", "mud", "farmland", "sand",
        "gravel", "dirt_path", "water"}
WET = {"water", "farmland", "mud"}
GREEN = set(kit.STANDS_IN) - {"light"}
TRADES = ("baker", "tailor", "cobbler", "apothecary", "books", "chandler", "butcher", "armourer", "jeweller",
          "saddler", "potter", "clock")
CLOTHS = ("red", "green", "blue", "ochre")
RIGHT = {f: decor.turn(1, 0, PR.yaw_of(f)) for f in kit.FACES}     # a prop's right hand when it looks out of a wall
KEEP = ("stage", "stall", "bench", "sign", "banner")               # notes whose surroundings stay as they are


def rnd(x, z, salt):
    return PR.rnd(x, 0, z, salt)


class Town:
    """What the pass knows of the built town: where one could set a thing against a wall, and what is taken."""

    def __init__(self, w, box, y, soft=False):
        self.w, self.box, self.y = w, box, y
        self.soft = soft                # a village: its yards are trodden earth and grass, and things stand on them
        self.spots = {}                 # (x, z) -> [faces of the walls behind it]
        self.used = set()
        self.notes = []
        x1, z1, x2, z2 = box
        for x in range(x1, x2 + 1):
            for z in range(z1, z2 + 1):
                if not self.open(x, z):
                    continue
                faces = [f for f in kit.FACES if self.wall(x - DIRS[f][0], z - DIRS[f][1])]
                if faces:
                    self.spots[(x, z)] = faces
        notes = [n for n in getattr(w, "notes", []) if x1 <= n["x"] <= x2 and z1 <= n["z"] <= z2
                 and abs(n["y"] - (y + 1)) <= 4]
        roles = door_roles(w)
        self.doors = sorted(((n["x"], n["z"], n["face"], n.get("role") or roles.get((n["x"], n["z"])))
                             for n in notes if n["key"] == "door" and n["y"] == y + 1), key=lambda d: (d[1], d[0]))
        self.signed = set()             # the shops whose sign hangs already (a shop with two doors has one sign)
        self.stages = [(n["x"], n["z"]) for n in notes if n["key"] == "stage"]
        self.signs = [(n["x"], n["z"]) for n in notes if n["key"] == "sign"]
        for n in notes:
            if n["key"] in PR.MARKERS:
                continue
            self.claim(n["x"], n["z"], 2)
        self.lamps = {(l["x"], l["z"]) for l in getattr(w, "lamps", []) if abs(l["y"] - (y + 2)) <= 1}
        self.doorway = set()
        for (x, z, f, _) in self.doors:
            dx, dz = DIRS[f]
            for k in range(0, 3):
                self.doorway.add((x + dx * k, z + dz * k))

    # -------------------------------------------------------------------------------------------- the ground
    def open(self, x, z):
        """Paved ground (in a village: firm ground) with two cells of clear air over it."""
        w, y = self.w, self.y
        if self.soft:                                                    # (what grows there makes way: props.weed)
            return (w.inside(x, y, z) and w.name(x, y + 1, z) in GREEN and w.name(x, y + 2, z) in GREEN
                    and PR.full(w, x, y, z) and w.name(x, y, z) not in WET)
        return (w.inside(x, y, z) and w.name(x, y + 1, z) == "air" and w.name(x, y + 2, z) == "air"
                and PR.full(w, x, y, z) and w.name(x, y, z) not in SOFT)

    def wall(self, x, z):
        """A house's wall (or the town's): something built at least three cells high, no door."""
        w, y = self.w, self.y
        if w.name(x, y + 1, z).endswith(("_door", "_fence", "_fence_gate", "_wall", "_leaves", "_log")):
            return False
        return all(PR.solid(w, x, y + k, z) for k in (1, 2, 3))

    def blank(self, x, z, face):
        dx, dz = DIRS[face]
        return PR.full(self.w, x - dx, self.y + 1, z - dz) and PR.full(self.w, x - dx, self.y + 2, z - dz)

    def window(self, x, z, face):
        dx, dz = DIRS[face]
        return self.w.name(x - dx, self.y + 2, z - dz).endswith("_pane")

    def clear(self, x, z, face, most=12):
        """How many open cells lie before a wall here, the cell at the wall counted."""
        dx, dz = DIRS[face]
        k = 0
        while k < most and self.open(x + dx * k, z + dz * k):
            k += 1
        return k

    def quiet(self, x, z, reach=6):
        return all((x - sx) ** 2 + (z - sz) ** 2 > reach * reach for (sx, sz) in self.stages)

    def can(self, c, face, blank=False):
        return (c in self.spots and face in self.spots[c] and c not in self.used and c not in self.doorway
                and c not in self.lamps and self.quiet(*c) and (not blank or self.blank(c[0], c[1], face)))

    def claim(self, x, z, r=0):
        for ax in range(-r, r + 1):
            for az in range(-r, r + 1):
                self.used.add((x + ax, z + az))

    def note(self, key, c, face, dy=1, r=1, **extra):
        self.notes.append(dict(key=key, x=c[0], y=self.y + dy, z=c[1], face=face, optional=True, **extra))
        if dy == 1:
            self.claim(c[0], c[1], r)


def door_roles(w):
    """(x, z) of the cell before a door -> its building's role, from the building records (w.buildings), if any."""
    out = {}
    for b in getattr(w, "buildings", None) or []:
        role = b.get("role") if isinstance(b, dict) else getattr(b, "role", None)
        for d in (b.get("doors") or []) if isinstance(b, dict) else []:
            o = d.get("outside")
            if o and role:
                out[(int(o[0]), int(o[2]))] = role
    return out


# what a trade sets out beside its door (notes props.py knows), and a workshop its stock
WARES = {"baker": ("sacks",), "butcher": ("meatrack",), "apothecary": ("pots", "baskets"), "books": ("bookstack",),
         "potter": ("pots",), "cobbler": ("bootbench",), "tailor": ("dressform",), "chandler": ("ropecoil", "cask"),
         "jeweller": ("jewelcase", "tubtree"), "clock": ("longclock",), "saddler": ("hitchrail",),
         "armourer": ("weaponrack",), "fish": ("cask", "crate"), "fruit": ("crate", "baskets")}
WORKS = {"cooper": ("barrels",), "carpenter": ("woodpile", "sawdust"), "smith": ("coalheap",)}


def trade_of(role):
    return role[5:] if role and role.startswith("shop:") else None


def wares(t, x, z, f, side, keys, count):
    """A shop's or a workshop's goods beside its door: on the side away from the lamp, the next cell out if the
    first is taken."""
    rx, rz = RIGHT[f]
    k = 1
    for key in keys:
        for j in (k, k + 1, -k, -k - 1):
            c = (x + rx * side * j, z + rz * side * j)
            if t.can(c, f):
                t.note(key, c, f)
                count["wares"] = count.get("wares", 0) + 1
                k = abs(j) + 1
                break


def doors(t, count, trades=0.5, calm=False):
    """Before each house: one of a few small arrangements; before a shop its sign, its awning and its wares (only a
    shop: `trades` is no longer a share of the houses, it stays for the callers). A calm town sets out much less."""
    for (x, z, f, role) in t.doors:
        if not t.quiet(x, z, 5):
            continue
        dx, dz = DIRS[f]
        rx, rz = RIGHT[f]
        width = t.clear(x, z, f)
        if width < 3:
            continue
        narrow = width < 5

        def at(k):
            return (x + rx * k, z + rz * k)
        lamp = 1 if at(1) in t.lamps else (-1 if at(-1) in t.lamps else 0)
        side = -lamp if lamp else (1 if rnd(x, z, 5) < 0.5 else -1)
        roll = rnd(x, z, 11)
        trade = trade_of(role)
        work = role[9:] if role and role.startswith("workshop:") else None
        if calm:
            # the capital: a shop shows its wares, a workshop its stock, a tavern its bench; a house now and then
            # a bench or flowers by the door, most nothing at all
            if trade:
                wares(t, x, z, f, side, WARES.get(trade, ("case",)), count)
            elif work:
                wares(t, x, z, f, side, WORKS.get(work, ("barrels",)), count)
            elif role in ("tavern", "inn"):
                c = at(2 * side) if side > 0 else at(-3)
                if t.can(c, f) and t.can((c[0] + rx, c[1] + rz), f) and width >= 5:
                    t.note("bench", c, f)
                    t.claim(c[0] + rx, c[1] + rz, 1)
                    count["bench"] += 1
            elif roll < 0.16 and width >= 5:
                c = at(2) if side > 0 else at(-3)
                if t.can(c, f) and t.can((c[0] + rx, c[1] + rz), f):
                    t.note("bench", c, f)
                    t.claim(c[0] + rx, c[1] + rz, 1)
                    count["bench"] += 1
            elif roll < 0.30 and t.can(at(side), f):
                t.note("flowerbox", at(side), f)
                count["door"] += 1
        elif t.soft:
            # a farmhouse: no two doors alike, so whichever cell beside this one is free takes what the house
            # keeps out of doors (no clipped trees in tubs out here)
            free = [k for k in (side, -side, 2 * side, -2 * side) if t.can(at(k), f)]
            if free and roll < 0.9:
                k = free[0]
                step = 1 if k > 0 else -1
                pair = [j for j in (k, k - 1) if j not in (0, -1) and t.can(at(j), f) and t.can(at(j + 1), f)]
                if roll < 0.22 and pair and width >= 4:
                    t.note("bench", at(pair[0]), f)
                    t.claim(at(pair[0] + 1)[0], at(pair[0] + 1)[1], 1)
                    count["bench"] += 1
                elif roll < 0.50:
                    t.note("cask", at(k), f)
                    if rnd(x, z, 14) < 0.6 and t.can(at(k + step), f):
                        t.note("case", at(k + step), f)
                    count["door"] += 1
                elif roll < 0.70:
                    t.note("pots", at(k), f)
                    count["door"] += 1
                elif roll < 0.82 and all(t.can(at(k + j), f) for j in (-1, 1)) and abs(k) > 1:
                    t.note("trough", at(k), f)
                    count["door"] += 1
                else:
                    t.note("sacks", at(k), f)
                    count["door"] += 1
        elif narrow:
            a, b = (0.34, 0.6) if getattr(t, "busy", False) else (0.16, 0.28)   # (a harbour's back lanes are fuller)
            if not t.can(at(side), f) and getattr(t, "busy", False):
                side = -side
            if roll < a and t.can(at(side), f):
                t.note("cask", at(side), f)
                count["door"] += 1
            elif roll < b and t.can(at(side), f):
                t.note("pots", at(side), f)
                count["door"] += 1
        elif roll < 0.27:
            kind = "tubtree" if rnd(x, z, 12) < 0.6 else "tubbush"
            if t.can(at(side), f):
                t.note(kind, at(side), f)
                count["door"] += 1
                if not lamp and width >= 6 and rnd(x, z, 13) < 0.6 and t.can(at(-side), f):
                    t.note(kind, at(-side), f)
        elif roll < 0.44:
            if all(t.can(at(side * k), f) for k in (1, 2, 3)):
                t.note("trough", at(side * 2), f)
                count["door"] += 1
        elif roll < 0.60:
            if t.can(at(side), f):
                t.note("cask", at(side), f)
                count["door"] += 1
                if t.can(at(side * 2), f) and rnd(x, z, 14) < 0.7:
                    t.note("case", at(side * 2), f)
        elif roll < 0.71:
            c = at(2) if side > 0 else at(-3)                              # a bench fills its cell and the one to its right
            if t.can(c, f) and t.can((c[0] + rx, c[1] + rz), f) and width >= 5:
                t.note("bench", c, f)
                t.claim(c[0] + rx, c[1] + rz, 1)
                count["bench"] += 1
        elif roll < 0.79:
            if t.can(at(side), f):
                t.note("pots", at(side), f)
                count["door"] += 1
        # a shop: its trade's sign over the door, and where no storey steps out over the street an awning over a
        # window (only a shop, and each shop once)
        if not trade or role in t.signed:
            continue
        if not calm and not t.soft:
            wares(t, x, z, f, side, WARES.get(trade, ("case",))[:1], count)
        t.notes.append(dict(key="sign", x=x, y=t.y + 4, z=z, face=f, text=trade, optional=True))
        t.signs.append((x, z))
        t.signed.add(role)
        count["sign"] += 1
        for k in (2, -2, 3, -3, 4, -4, 5, -5, 6, -6) if not t.soft else ():   # (no awnings on a farmhouse)
            c = at(k)
            if not (c in t.spots and f in t.spots[c] and t.window(c[0], c[1], f) and t.quiet(*c) and not narrow):
                continue
            air = lambda p, q, yy: t.w.name(p, t.y + yy, q) == "air"
            if not all(air(c[0] + rx * j, c[1] + rz * j, 4) for j in (-1, 0, 1)):
                continue
            hung = not air(c[0], c[1], 5)                                  # a storey steps out over it: the awning
            m = (c[0] + dx, c[1] + dz) if hung else c                      # hangs from that storey's beam
            if hung and (width < 5 or not all(air(m[0] + rx * j, m[1] + rz * j, 4) for j in (-1, 0, 1))
                         or air(m[0], m[1], 5) is False):
                continue
            t.notes.append(dict(key="awning", x=m[0], y=t.y + 4, z=m[1], face=f, hung=hung,
                                cloth=CLOTHS[int(rnd(x, z, 24) * 4) % 4], optional=True))
            count["awning"] += 1
            break


STORES = {
    "town": (("barrels", 0.20, 2), ("crates", 0.17, 2), ("sacks", 0.12, 1), ("woodpile", 0.10, 3), ("cask", 0.14, 1),
             ("case", 0.12, 1), ("handcart", 0.06, 1), ("pots", 0.09, 1)),
    "harbour": (("barrels", 0.24, 2), ("crates", 0.24, 2), ("ropecoil", 0.14, 1), ("cask", 0.12, 1),
                ("case", 0.12, 1), ("sacks", 0.10, 1), ("pots", 0.04, 1)),
    "rustic": (("barrels", 0.12, 2), ("sacks", 0.20, 1), ("woodpile", 0.24, 3), ("cask", 0.16, 1), ("case", 0.10, 1),
               ("handcart", 0.08, 1), ("pots", 0.10, 1)),
    "mine": (("barrels", 0.18, 2), ("crates", 0.22, 2), ("sacks", 0.12, 1), ("woodpile", 0.16, 3), ("cask", 0.16, 1),
             ("case", 0.16, 1)),
}


def stores(t, count, share=0.065, table="town", nooks=0.33):
    """Against blank walls: what a town keeps out of doors. In a dead corner more often than along a street."""
    if share <= 0 and nooks <= 0:
        return
    for c in sorted(t.spots, key=lambda c: (c[1], c[0])):
        faces = t.spots[c]
        f = faces[0]
        nook = len(faces) > 1
        if not t.can(c, f, blank=True):
            continue
        width = t.clear(c[0], c[1], f)
        if width < (3 if nook else 5):
            continue
        if any((c[0] + ax, c[1] + az) in t.doorway for ax in (-1, 0, 1) for az in (-1, 0, 1)):
            continue
        if rnd(c[0], c[1], 31) >= (nooks if nook else share):
            continue
        rx, rz = RIGHT[f]
        roll, acc = rnd(c[0], c[1], 32), 0.0
        for (key, p, cells) in STORES[table]:
            acc += p
            if roll < acc:
                break
        need = {1: (0,), 2: (0, 1), 3: (-1, 0, 1)}[cells]
        if not all(t.can((c[0] + rx * k, c[1] + rz * k), f, blank=True) for k in need):
            key, need = "cask", (0,)
        if key == "handcart" and width < 7:
            key = "case"
        t.note(key, c, f, r=4)
        count["store"] += 1


def lines(t, runs, count):
    """Lines across the streets: (key, [(x, z), (x, z)] along the street's middle, a line every so many blocks,
    height over the pavement)."""
    w = t.w
    for (key, (a, b), every, high) in runs:
        length = max(abs(b[0] - a[0]), abs(b[1] - a[1]))
        along = (1 if b[0] > a[0] else -1 if b[0] < a[0] else 0, 1 if b[1] > a[1] else -1 if b[1] < a[1] else 0)
        axis = "z" if along[0] else "x"                                    # the line runs across the street
        k = every // 2
        while k < length:
            done = False
            for jig in (0, 1, -1, 2, -2, 3, -3):
                x, z = a[0] + along[0] * (k + jig), a[1] + along[1] * (k + jig)
                got = _across(t, x, z, axis, t.y + high)
                if got and t.quiet(x, z, 5):
                    lo, span = got
                    n = dict(key=key, x=lo if axis == "x" else x, y=t.y + high, z=z if axis == "x" else lo,
                             axis=axis, span=span, optional=True)
                    t.notes.append(n)
                    count[key] = count.get(key, 0) + 1
                    done = True
                    break
            k += every if done else max(3, every // 3)


def _across(t, x, z, axis, y, most=11):
    """The first free cell and the number of free cells between two full walls at this height, or None."""
    w = t.w
    ax, az = (1, 0) if axis == "x" else (0, 1)
    if w.name(x, y, z) != "air":
        return None
    ends = []
    for sgn in (-1, 1):
        k = 1
        while k <= most and w.name(x + ax * k * sgn, y, z + az * k * sgn) == "air" \
                and w.name(x + ax * k * sgn, y - 1, z + az * k * sgn) == "air":
            k += 1
        if k > most or not PR.full(w, x + ax * k * sgn, y, z + az * k * sgn):
            return None
        ends.append(k)
    span = ends[0] + ends[1] - 1
    if not 3 <= span <= most:
        return None
    return (x if axis == "x" else z) - ends[0] + 1, span


def dress(w, box, y, runs=(), share=0.065, log=print, name="town", table="town", trades=0.5, busy=False, calm=False,
          nooks=0.33):
    t = Town(w, box, y)
    t.busy = busy
    count = dict(door=0, bench=0, sign=0, awning=0, store=0)
    doors(t, count, trades, calm)
    stores(t, count, share, table, nooks)
    lines(t, runs, count)
    if not hasattr(w, "notes"):
        w.notes = []
    w.notes.extend(t.notes)
    log("%s: street life %d notes (%s)" % (name, len(t.notes), ", ".join("%s %d" % kv for kv in sorted(count.items()))))
    return t


def village(w, box, log=print, name="village", table="rustic", share=0.05, trades=0.12, reach=7):
    """The same before the doors of a village that lies on a slope: each door is dressed on its own level, with
    what stands against the walls round it."""
    x1, z1, x2, z2 = box
    count = dict(door=0, bench=0, sign=0, awning=0, store=0)
    if not hasattr(w, "notes"):
        w.notes = []
    found = sorted(((n["x"], n["y"], n["z"]) for n in w.notes if n["key"] == "door"
                    and x1 <= n["x"] <= x2 and z1 <= n["z"] <= z2), key=lambda d: (d[2], d[0]))
    total = 0
    for (x, y, z) in found:
        t = Town(w, (max(x1, x - reach), max(z1, z - reach), min(x2, x + reach), min(z2, z + reach)), y - 1,
                 soft=True)
        t.doors = [d for d in t.doors if (d[0], d[1]) == (x, z)]
        doors(t, count, trades)
        stores(t, count, share, table)
        w.notes.extend(t.notes)
        total += len(t.notes)
    log("%s: street life %d notes at %d doors (%s)" % (name, total, len(found),
                                                       ", ".join("%s %d" % kv for kv in sorted(count.items()))))


VILLAGES = (("Gullrest", "harbour", 0.14), ("Clucksworth", "rustic", 0.12), ("Southridge", "mine", 0.12),
            ("Eastwood", "rustic", 0.10))


def villages(w, log=print):
    """The villages of the island (the capital and its harbour dress themselves)."""
    import plan as P
    for (name, table, trades) in VILLAGES:
        for (n, x, z, r) in P.DISTRICTS:
            if n == name:
                village(w, (x - r, z - r, x + r, z + r), log, name.lower(), table, trades=trades)


def apart(w, x, z, reach=2):
    """No note and no lamp within `reach` cells: a place for one more thing."""
    for n in getattr(w, "notes", []):
        if n["key"] not in ("door", "memory") and abs(n["x"] - x) <= reach and abs(n["z"] - z) <= reach:
            return False
    return all(abs(l["x"] - x) > reach or abs(l["z"] - z) > reach for l in getattr(w, "lamps", []))
