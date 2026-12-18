"""Lullvane's special buildings: Ledger Hall with the bell tower, the Exchange, the Counting House, Lucky Vince's,
the Scholars' Hall with the Deepgate, the Storehouse, the Gilded Ladle, Temper's forge.

Each is composed from the kit's wings and finished by hand (arcades, portals, belfry). Each function takes the
world, the town and its lot and returns a dict of the points other passes need (NPC stages, signs, doors).
"""
from build import Canvas, Mix, mix_set, stair, slab
from noise import Rng, hash01
import kit
from kit import FACES

ASHLAR = Mix([("stone_bricks", 6), ("polished_andesite", 1.3), ("andesite", 1.5), ("cracked_stone_bricks", 0.3)],
             scale=3.0, seed=501)
FLAGS = Mix([("polished_andesite", 3), ("stone_bricks", 2), ("andesite", 1)], scale=2.0, seed=503)
HALL = kit.Style("hall", ASHLAR, "polished_tuff", "stripped_dark_oak", kit.WHITE,
                 kit.TEAL.but(eave=True, ridge="dark_oak"), base2=kit.STONE, floor=FLAGS)


def opening(c, cells, y1, y2, arch="stone_brick", left=None, right=None):
    """Clear a doorway or arch through the wall cells (in order along the wall), rows y1..y2; the top row gets
    an upside-down stair at each end (left/right: the directions toward the jambs)."""
    for (x, z) in cells:
        for y in range(y1, y2 + 1):
            c.set(x, y, z, "air")
    if arch and len(cells) >= 2:
        c.set(cells[0][0], y2, cells[0][1], stair(arch, left, top=True))
        c.set(cells[-1][0], y2, cells[-1][1], stair(arch, right, top=True))


def hall(w, t, lot):
    """Ledger Hall: the town's house. A timber hall of two framed storeys on a stone arcade under a great teal
    roof with a middle gable, set back behind its forecourt; the bell tower stands forward at the southern corner."""
    c = lot.canvas(w, t.y + 1)
    W, D = lot.w, lot.d
    G, ST = 6, 5
    b = kit.Building(c, HALL, seed=11, ground=G, storey=ST)
    b.role = "hall"
    b.wing(9, 4, W - 2, 20, floors=3, stone=1, axis="x", prof="tall", jetty={"south": 1}, party=())
    n = W - 2 - 9 + 1
    mid = (n - 1) // 2
    b.dormer(at=mid, width=9, height=6, prof="tall")
    for at in (3, n - 4):
        b.dormer(at=at, width=3, height=3)
    b.chimney(9 + 4, 9, rise=3, wide=2)
    b.chimney(W - 2 - 5, 9, rise=3, wide=2)
    b.build()
    xa, xb = 9, W - 2
    posts, bays = kit.bay_posts(n)
    # the arcade: the ground storey's front wall becomes pillars and arches, the real wall stands three back
    for x in range(xa + 1, xb):
        for y in range(1, G):
            c.set(x, y, 20, "air")
            for z in (18, 19):
                c.set(x, y, z, "air")
            mix_set(c, x, y, 17, ASHLAR if y > 1 else kit.STONE)
    for i in posts:
        x = xa + i
        for y in range(1, G):
            c.set(x, y, 20, "polished_tuff" if y in (1, G - 1) else "stone_bricks")
    for (b0, bw) in bays:
        c.set(xa + b0, G - 1, 20, stair("stone_brick", "west", top=True))
        c.set(xa + b0 + bw - 1, G - 1, 20, stair("stone_brick", "east", top=True))
        # behind each arch: a window, in the middle the portal
        cx = xa + b0 + (bw - 1) // 2
        if b0 <= mid < b0 + bw:
            opening(c, [(xa + mid + k, 17) for k in (-1, 0, 1)], 1, 4, left="west", right="east")
        else:
            for k in range(2 if bw >= 4 else 1):
                for y in (2, 3, 4):
                    c.set(cx + k, y, 17, "glass_pane")
    # the forecourt: a terrace one step above the court, the bell tower on its southern end
    for x in range(0, W):
        for z in range(21, D):
            mix_set(c, x, 0, z, FLAGS)
            for y in range(1, 4):
                if c.name(x, y, z) in ("short_grass", "grass_block"):
                    c.set(x, y, z, "air")
    for x in range(9, W):                                               # one broad step down into the court
        c.set(x, 0, D, stair("stone_brick", "north"))
    tower(w, t, c, 0, 20)
    kit.note(c, "stage", xa + mid, 1, 26, name="ledger", facing="south")
    return b


def tower(w, t, c0, x0, z0):
    """The bell tower: six storeys of stone, a framed belfry that steps out on all sides, a needle spire."""
    c = c0.sub(x0, 0, z0)
    G, ST = 6, 5
    st = HALL.but(base=ASHLAR, quoin="polished_tuff")
    b = kit.Building(c, st, seed=12, ground=G, storey=ST, lit=False)
    b.wing(0, 0, 8, 8, floors=7, stone=6, roof="hip", prof="needle",
           jetty={"south": 1, "north": 1, "west": 1, "east": 1}, plain=FACES)
    b.build()
    # the belfry's openings: each side an arch between the posts, the bell inside
    fy = b.fy(6)
    for cells, l, r in (([(x, 8) for x in (3, 4, 5)], "west", "east"), ([(x, 0) for x in (3, 4, 5)], "west", "east"),
                        ([(0, z) for z in (3, 4, 5)], "north", "south"),
                        ([(8, z) for z in (3, 4, 5)], "north", "south")):
        for (x, z) in cells:
            for y in range(fy + 2, fy + ST):
                c.set(x, y, z, "air")
    c.set(4, fy + ST - 1, 4, "bell[attachment=ceiling,facing=north]")
    # slits up the shaft, a door to the forecourt
    for f in range(1, 6):
        yy = b.fy(f) + 2
        for (x, z) in ((4, 8), (0, 4), (8, 4), (4, 0)):
            if (f + x + z) % 2 == 0:
                c.set(x, yy, z, "air")
                c.set(x, yy + 1, z, "air")
    return b                            # (the spire's finial is the kit's: a post and an iron spike)


def arcade(c, b, wi, G, depth=3, wall=ASHLAR, portal=True, floor=FLAGS, glass="glass_pane"):
    """Turn the ground storey's front wall of wing wi into pillars and arches; the real wall stands `depth` back
    with a window behind each arch and (portal) an open doorway behind the middle one."""
    w = b.wings[wi]
    x1, z1, x2, z2 = w.r0
    n = x2 - x1 + 1
    posts, bays = kit.bay_posts(n)
    mid = (n - 1) // 2
    for x in range(x1 + 1, x2):
        for y in range(1, G):
            for z in range(z2 - depth + 1, z2 + 1):
                c.set(x, y, z, "air")
            mix_set(c, x, y, z2 - depth, wall if y > 1 else kit.STONE)
        for z in range(z2 - depth + 1, z2 + 1):
            mix_set(c, x, 0, z, floor)
    for i in posts:
        for y in range(1, G):
            c.set(x1 + i, y, z2, w.s.quoin if y in (1, G - 1) else "stone_bricks")
    for (b0, bw) in bays:
        c.set(x1 + b0, G - 1, z2, stair("stone_brick", "west", top=True))
        c.set(x1 + b0 + bw - 1, G - 1, z2, stair("stone_brick", "east", top=True))
        cx = x1 + b0 + (bw - 1) // 2
        if portal and b0 <= mid < b0 + bw:
            cells = [(x1 + mid + k, z2 - depth) for k in ((-1, 0, 1) if bw >= 3 else (0,))]
            opening(c, cells, 1, 4, left="west", right="east", arch="stone_brick" if len(cells) > 1 else None)
        else:
            for k in range(2 if bw >= 4 else 1):
                for y in (2, 3, 4):
                    c.set(cx + k, y, z2 - depth, glass)
    return posts, bays


GUILD = kit.Style("guildhall", ASHLAR, "polished_tuff", "stripped_dark_oak", kit.WHITE,
                  kit.SLATE.but(eave=True), base2=kit.STONE, floor=FLAGS)


def exchange(w, t, lot, seed=21, roof=None, eaves=False):
    """The Exchange and the Counting House, left and right of the High Street on the court's north side: guild
    houses with an arcade to the court (the clerks' stages), two framed storeys, a tall roof."""
    c = lot.canvas(w, t.y)
    W, D = lot.w, lot.d
    st = GUILD.but(roof=roof) if roof else GUILD
    b = kit.Building(c, st, seed=seed, ground=6, storey=5)
    b.role = "bank" if eaves else "exchange"           # the counting house keeps the money, the exchange trades
    if eaves:
        b.wing(0, 0, W - 1, D - 2, floors=3, stone=1, axis="x", prof="tall", jetty={"south": 1})
        b.dormer(at=(W - 1) // 2, width=5, height=4, prof="tall")
        b.chimney(3, D // 2 - 1, wide=2)
    else:
        b.wing(0, 0, W - 1, D - 2, floors=3, stone=1, axis="z", prof="flare", jetty={"south": 1}, cap=2)
        b.chimney(3, 3, wide=2, axis="z")
    b.build()
    arcade(c, b, 0, 6)
    kit.note(c, "stage", (W - 1) // 2, 1, D + 2, name="auction_house" if not eaves else "bazaar", facing="south")
    return b


# (round islewalk, Robb: "das darf richtig heftig edel sein") clean red brick over a plinth of polished black
# stone, no rubble, moss or granite patches: the plinth is the hall's dark wainscot inside as well
VINCE = kit.Style("vince", Mix([("bricks", 1)], seed=171), "polished_blackstone_bricks", "stripped_dark_oak",
                  kit.CREAM, kit.REDWOOD.but(eave=True, ridge="dark_oak"),
                  base2=Mix([("polished_blackstone_bricks", 5), ("polished_blackstone", 1.2)], scale=2.4,
                                seed=173))


def casino(w, t, lot):
    """Lucky Vince's: a brick hall with two framed gables to the court and a porch with a balcony between them;
    the island's wall map hangs on its end wall toward the South Street."""
    c = lot.canvas(w, t.y)
    W, D = lot.w, lot.d                     # 27 x 14, the front (z = D - 1) looks at the court
    b = kit.Building(c, VINCE, seed=31, ground=6, storey=5)
    b.role = "casino"
    # between the gables the porch's doorway (cut below) and the balcony: no window of the kit's there
    b.wing(0, 0, W - 1, D - 3, floors=2, stone=2, axis="x", prof="plain", plain=("east", "south"))
    b.wing(2, 3, 10, D - 2, floors=3, stone=1, axis="z", prof="flare", jetty={"south": 1})
    b.wing(W - 11, 3, W - 3, D - 2, floors=3, stone=1, axis="z", prof="flare", jetty={"south": 1})
    b.chimney(W // 2, 3, wide=2)
    b.build()
    # the porch between the gables: a double door under a balcony
    xa, xb = 11, W - 12
    zf = D - 3
    mid = (xa + xb) // 2
    opening(c, [(mid - 1, zf), (mid, zf), (mid + 1, zf)], 1, 4, left="west", right="east")
    for x in range(xa, xb + 1):
        for z in (zf + 1, zf + 2):
            c.set(x, 6, z, "dark_oak_planks" if z == zf + 1 else slab("dark_oak", top=True))
            mix_set(c, x, 0, z, FLAGS)
        c.set(x, 7, zf + 2, "dark_oak_fence")
    for x in (xa, xb):
        for y in range(1, 6):
            c.set(x, y, zf + 2, "stripped_dark_oak_log[axis=y]")
        c.set(x, 7, zf + 2, "stripped_dark_oak_log[axis=y]")
    for z in (zf + 1,):
        c.set(xa, 7, z, "dark_oak_fence")
        c.set(xb, 7, z, "dark_oak_fence")
    # the map's wall: a calm panel seven by seven in a dark frame, on the end toward the South Street
    x = W - 1
    z0 = (D - 3) // 2 - 4
    for z in range(z0, z0 + 9):
        for y in range(2, 11):
            frame = z in (z0, z0 + 8) or y in (2, 10)
            c.set(x, y, z, ("stripped_dark_oak_log[axis=%s]" % ("z" if y in (2, 10) else "y")) if frame
                  else "calcite")
    kit.note(c, "wallmap", x + 1, 3, z0 + 1, facing="east", size=7)
    dress_casino(w, c, W, xa, xb, zf, mid)
    kit.note(c, "stage", mid, 1, D + 2, name="vince", facing="south")
    return b


# x of the slot cabinets on the back wall (its windows are at 2, 10, 11, 20 and 24): two banks of three, a cell
# between two cabinets (the Items plugin's cabinet swings its lever out over its right-hand cell, toward the player
# who faces it: side by side the lever would cut into the neighbour), a window at each bank's end or between two
SLOT_BANKS = (3, 5, 7, 19, 21, 23)
ROULETTES = ((6, 8), (20, 8))          # (x, z) of the roulette tables, in the gables' bays
BACK_SCONCES = (4, 22)                 # x of the gilded sconces on the back wall, between the cabinets (not over one)


def dress_casino(w, c, W, xa, xb, zf, mid):
    """Lucky Vince's dressed as what it is (2026-12-18, Robb on the walk: "das haus, das soll ein casino sein. er is
    ein casino inhaber xD ... das darf richtig heftig edel sein"). Out front a red carpet from the hall through the
    porch into the court between two velvet ropes, each from a porch post to a gilded lamp of three lanterns; the
    house's name in gold over the door, an urn of clipped box and a gilded sconce each side of it, the house's banner
    on each gable's middle post. Inside a red carpet bordered in black from wall to wall, gilded sconces, and the
    places of the house's machines: two banks of three slot cabinets on the back wall between its windows, a roulette
    table in each gable's bay. The Items plugin sets those from island.json's casino marks (w.marks["casino"]); their
    cells stay bare floor with two cells of air."""
    machines = [("slots_%d" % (i + 1), "slots", x, 1) for i, x in enumerate(SLOT_BANKS)]
    machines += [("roulette_%d" % (i + 1), "roulette", x, z) for i, (x, z) in enumerate(ROULETTES)]
    bare = {(x, z) for (_, _, x, z) in machines}
    # (the room's light blocks hang at head height: the carpet runs on under them)
    hall = {(x, z) for x in range(1, W - 1) for z in range(1, zf + 1)
            if c.name(x, 1, z) in ("air", "light") and c.name(x, 2, z) in ("air", "light")
            and c.name(x, 0, z) not in ("air", "light")}
    for (x, z) in sorted(hall - bare):
        door = mid - 1 <= x <= mid + 1 and z == zf                       # the runner goes on through the door
        edge = any((x + dx, z + dz) not in hall for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        c.set(x, 1, z, "black_carpet" if edge and not door else "red_carpet")
    for z in range(zf + 1, zf + 5):                                       # the porch and two cells of the court
        for x in range(mid - 1, mid + 2):
            if c.name(x, 1, z) == "air" and c.name(x, 0, z) != "air":
                c.set(x, 1, z, "red_carpet")
    kit.note(c, "marquee", mid, 5, zf + 1, face="south")
    for x in (xa, xb):
        kit.note(c, "planter", x, 1, zf + 1, face="south")
        kit.note(c, "sconce", x, 3, zf + 1, face="south")
        kit.note(c, "sconce", x, 3, zf - 1, face="north")                # the same inside
        kit.note(c, "velvet", x, 1, zf + 3, face="west")                 # from the porch post out (+x: the front)
        kit.note(c, "casinolamp", x, 1, zf + 4, face="south")
    for x in (6, W - 7):
        kit.note(c, "casinobanner", x, 9, zf + 3, face="south")          # on the jettied gable's middle post
    for x in BACK_SCONCES + (mid,):
        kit.note(c, "sconce", x, 3, 1, face="south")                     # the back wall, between its windows
    for x in (6, W - 7):
        kit.note(c, "sconce", x, 3, zf, face="north")                    # each bay's front, between its windows
    kit.note(c, "sconce", 1, 3, 7, face="east")                          # the end wall, between its windows
    marks = []
    for (mid_, kind, x, z) in machines:
        wx, wy, wz = c.at(x, 1, z)
        assert (x, z) in hall or not w.inside(wx, wy, wz), "casino: no floor and room for %s at %d/%d" % (mid_, x, z)
        kit.note(c, kind, x, 1, z, face="south")
        marks.append({"id": mid_, "kind": kind, "cell": [wx, wy, wz], "facing": kit.turn_dir("south", c.rot)})
    w.marks["casino"] = marks


SCHOOL = kit.Style("school", ASHLAR, "polished_tuff", "stripped_dark_oak", kit.WHITE,
                   kit.SLATE, base2=kit.STONE, floor=FLAGS)


def library(w, t, lot):
    """The Scholars' Hall: the one great house of stone, between stepped gables; in its gate tower the Deepgate,
    the way down to the dungeons, where Rook keeps watch."""
    c = lot.canvas(w, t.y)
    W, D = lot.w, lot.d                     # 21 x 19
    b = kit.Building(c, SCHOOL, seed=41, ground=6, storey=6)
    b.role = "library"
    b.wing(0, 0, W - 1, D - 6, floors=2, stone=2, axis="x", prof="plain", crow=True)
    gx = (W - 1) // 2 - 4
    b.wing(gx, D - 10, gx + 8, D - 1, floors=3, stone=3, roof="hip", prof="spire", plain=("south",))
    # the hall's own door, in the yard beside the gate tower (2026-12-17, Robb: the way down sat in the house's
    # only entrance; now the gate is the Deepgate alone and the scholars come and go by their own door)
    b.door(wing=0, face="south", at=W - 5, wide=2, arch=True)
    b.build()
    deepgate(c, gx + 4, D - 1)
    return b


DEEP_WALL = Mix([("deepslate_bricks", 5), ("deepslate_tiles", 2), ("cracked_deepslate_bricks", 0.6),
                 ("polished_deepslate", 0.5)], scale=2.0, seed=509)
DEEP_STEPS = 40                     # how far the stair is seen to go down (the port takes the walker at its 4th step)
DEEP_LAMPS = (7, 12, 18, 25, 33)    # the last lamps far down, ever further apart: the dark below has no end
DEEP_RIB = 5                        # a rib of polished deepslate every fifth step


def deepgate(c, mx, zf):
    """The Deepgate in the Scholars' Hall's gate tower: a tall arch between two banners of the Watch, a walled
    vestibule, and a stair of three that goes straight down under the hall, forty steps and more into the dark,
    lamps ever fewer. The walker is taken down at the fourth step (the live hub portal at the "deepgate" note);
    the rest is for the eye (2026-12-17, Robb: "visuell brutal weit runter, aber nach ein paar Blöcken geportet")."""
    opening(c, [(mx - 1, zf), (mx, zf), (mx + 1, zf)], 1, 5, left="west", right="east")
    for x in (mx - 2, mx + 2):
        for y in range(1, 7):
            c.set(x, y, zf, "polished_tuff")
    for x in range(mx - 2, mx + 3):
        c.set(x, 7, zf, "chiseled_tuff_bricks" if x == mx else "polished_tuff")
    # the vestibule: walled off from the hall, so the arch leads to the stair and nowhere else; the slit between
    # its walls and the tower's stays air (the tower's side windows look into it) and is shut toward the hall
    for z in range(zf - 5, zf):
        for x in (mx - 2, mx + 2):
            for y in range(0, 6):
                mix_set(c, x, y, z, DEEP_WALL)
        for x in (mx - 2, mx + 2):
            c.set(x, 5, z, "chiseled_deepslate" if z == zf - 3 else "polished_deepslate")
    for x in range(mx - 3, mx + 4):
        for y in range(0, 6):
            mix_set(c, x, y, zf - 6, DEEP_WALL)
    # the stair: three wide, five high under a vaulted ceiling, straight down
    for k in range(DEEP_STEPS + 1):
        z = zf - 1 - k
        top = 5 if k < 5 else -k + 5               # the highest free row (the vestibule is open to its ceiling;
                                                    # five high below: Robb 2026-12-18 "gern noch 1 block höher")
        rib = k >= DEEP_RIB and k % DEEP_RIB == 0
        for x in (mx - 1, mx, mx + 1):
            for y in range(-k + 1, top + 1):
                c.set(x, y, z, "air")
            c.set(x, -k, z, stair("polished_deepslate", "south"))
            c.set(x, -k - 1, z, "deepslate_bricks")
            if k >= 5 and top + 1 < 0:
                c.set(x, top + 1, z, "chiseled_deepslate" if rib and x == mx else
                      ("polished_deepslate" if rib else "deepslate_tiles"))
        for x in (mx - 2, mx + 2):
            lo, hi = -k - 1, (min(top + 1, -1) if k >= 5 else 0)
            for y in range(lo, hi + 1):
                if rib:
                    c.set(x, y, z, "polished_deepslate")
                else:
                    mix_set(c, x, y, z, DEEP_WALL)
        if k >= 5:                                  # the vault's shoulders
            c.set(mx - 1, top, z, stair("deepslate_brick", "west", top=True))
            c.set(mx + 1, top, z, stair("deepslate_brick", "east", top=True))
        if k in DEEP_LAMPS:
            side = -1 if DEEP_LAMPS.index(k) % 2 == 0 else 1
            kit.lamp(c, mx + side, -k + 3, z, "wall", back="west" if side < 0 else "east")
    for x in (mx - 1, mx, mx + 1):                  # the raised grille
        c.set(x, 5, zf - 1, "iron_bars")
    zb = zf - 2 - DEEP_STEPS                        # the bottom: black, as if it went on
    for x in range(mx - 2, mx + 3):
        for y in range(-DEEP_STEPS - 2, -DEEP_STEPS + 7):
            c.set(x, y, zb, "black_concrete" if abs(x - mx) <= 1 and -DEEP_STEPS - 1 <= y <= -DEEP_STEPS + 5
                  else "deepslate_bricks")
    # the Watch's banners on both sides of the arch: a gate on red, the sign of the gate's keepers
    for x in (mx - 3, mx + 3):
        kit.note(c, "banner", x, 6, zf + 1, face="south", text="watch", kind="tall")
    kit.note(c, "stage", mx, 1, zf + 4, name="rook", facing="south")
    kit.note(c, "deepgate", mx, -4, zf - 5, facing="south")


STORE = kit.Style("store", kit.FIELDSTONE, "stone_bricks", "spruce", kit.BOARDS, kit.SHINGLE, base2=kit.ROUGH,
                  wood="dark_oak", shutter="spruce", door="spruce")


def storehouse(w, t, lot):
    """The Storehouse (the Quartermaster's): a warehouse of boards on fieldstone, its gable with the hoist to
    the street."""
    c = lot.canvas(w, t.y)
    W, D = lot.w, lot.d                     # 14 x 16
    b = kit.Building(c, STORE, seed=51, ground=6, storey=5)
    b.role = "storehouse"
    b.wing(0, 0, W - 1, D - 2, floors=3, stone=1, axis="z", prof="tall", jetty={"south": 1})
    b.door(wide=2, arch=True)
    b.build()
    # the hoist: a beam out of the gable, over the door
    top = b.fy(3)
    mx = (W - 1) // 2
    for z in (D - 1, D, D + 1):
        c.set(mx, top + 3, z, "stripped_dark_oak_log[axis=z]")
    c.set(mx, top + 2, D + 1, "chain[axis=y]")
    kit.note(c, "stage", mx + 4, 1, D + 1, name="quartermaster", facing="south")
    return b


INN = kit.STYLES["redwood"].but(roof=kit.REDTILE.but(eave=True, ridge="dark_oak"))


def inn(w, t, lot):
    """The Gilded Ladle, Larder's inn inside the Harbour Gate: a long house on the street with a back wing
    round a yard."""
    c = lot.canvas(w, t.y)
    W, D = lot.w, lot.d                     # 19 x 20
    b = kit.Building(c, INN, seed=61, ground=6, storey=5)
    b.role = "inn"
    b.wing(0, D - 12, W - 1, D - 2, floors=3, stone=1, axis="x", prof="tall", jetty={"south": 1})
    b.wing(0, 0, 8, D - 6, floors=2, stone=1, axis="z", prof="plain")
    b.door(wide=2, arch=True)
    n = W
    b.dormer(at=4, width=3, height=3).dormer(at=n - 5, width=3, height=3)
    b.dormer(at=(n - 1) // 2, width=5, height=4, prof="tall")
    b.chimney(3, D - 8, wide=2, rise=3).chimney(W - 4, D - 7, rise=3)
    b.build()
    kit.note(c, "stage", (W - 1) // 2 + 4, 1, D + 1, name="larder", facing="south")
    kit.note(c, "sign", (W - 1) // 2 - 2, 4, D, facing="south", text="The Gilded Ladle")
    return b


SMITHY = kit.Style("smithy", kit.FIELDSTONE, "stone_bricks", "spruce", kit.WHITE, kit.SLATE, base2=kit.ROUGH,
                   wood="dark_oak", shutter="spruce", door="spruce")


def forge(w, t, lot):
    """Temper's forge at the South Gate: the smithy of stone with its great chimney and an open shoeing porch
    to the street, the stable across the yard."""
    c = lot.canvas(w, t.y)
    W, D = lot.w, lot.d                     # 21 x 19, the front looks at the South Street
    b = kit.Building(c, SMITHY, seed=71, ground=6, storey=5)
    b.role = "forge"
    b.wing(0, 4, 10, D - 6, floors=2, stone=1, axis="z", prof="plain")
    b.door(at=3)
    b.chimney(7, 6, wide=2, rise=4)
    b.build()
    # the shoeing porch: a lean-to on posts, open on three sides (Temper's stage)
    zf = D - 6
    for x in range(0, 11):
        for z in range(zf + 1, zf + 5):
            mix_set(c, x, 0, z, FLAGS)
            k = z - zf - 1
            c.set(x, 5 if k < 2 else 4, z, slab("deepslate_tile", top=(k % 2 == 0)))
    for x in (0, 5, 10):
        for y in range(1, 4):
            c.set(x, y, zf + 4, "spruce_log[axis=y]")
        c.set(x, 4, zf + 4, "spruce_log[axis=y]")
    for x in range(0, 11):
        c.set(x, 4, zf + 4, "spruce_log[axis=x]") if x not in (0, 5, 10) else None
    # the stable: boards on a stone sill, a hayloft under the roof
    sb = kit.Building(c, STORE, seed=72, ground=5, storey=4)
    sb.role = "stable"
    sb.wing(13, 2, W - 1, D - 4, floors=2, stone=0, axis="z", prof="plain")
    sb.door(wide=2)
    sb.build()
    kit.note(c, "stage", 5, 1, zf + 7, name="booster_tutor", facing="south")
    kit.note(c, "stable", 16, 0, D - 2, facing="south")
    # the smith's anvil: the one work block on the island, and a real one on purpose. Quests' MountChain looks for
    # an anvil block within five of Temper and plays the shoeing at it (the iron glows on it, his arm comes down
    # four times; without an anvil the horse is just handed over); Items opens the booster bench on a free-standing
    # anvil. It stands at his elbow, one back and one aside (where the old forge had it), on the shoeing apron
    # before the porch: out of his talk plane, off the street, its long side to whoever stands before him
    c.set(6, 1, zf + 6, "anvil[facing=east]")
    w.marks["forge_anvil"] = list(c.at(6, 1, zf + 6))
    kit.note(c, "bucket", 7, 1, zf + 5)                     # the quench
    kit.note(c, "grindstone", 9, 1, zf + 2)
    kit.note(c, "workbench", 9, 1, zf + 1)
    kit.note(c, "coalheap", 0, 1, zf + 1)
    kit.note(c, "hitchrail", 9, 1, zf + 5, face="south")    # where a horse waits to be shod
    return b
