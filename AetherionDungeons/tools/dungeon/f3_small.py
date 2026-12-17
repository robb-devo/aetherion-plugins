"""Floor 3, the Throne of Ashes: rooms, part small (the floor has no SMALL class: here go the Herald's Court, the arena and the Crown Vault). See floor3.py (the floor's story, look and the room list PLAN)
and f3_kit.py (the theme F3 and every helper)."""
import math

import numpy as np

import core
import kit
import f3_kit as k3
from f3_kit import F3
from kit import stair, slab

ROOMS = {}


def room(fn):
    ROOMS[fn.__name__] = fn
    return fn


def _yaw_to(x, z, tx, tz):
    """The yaw of something at (x, z) that faces (tx, tz)."""
    return math.degrees(math.atan2(-(tx - x), tz - z)) % 360.0


# ---------------------------------------------------------------------------------------------------- WARDEN
@room
def f3_heralds_court():
    """The Herald's Court: the forecourt of the throne, where whoever came before the Sovereign waited to be
    called. Stands for the orders of the court down both sides under their colonnades, the herald's rostrum on its
    round dais in the middle with a ring of ember bowls about it, and to the north the great doors. The court is
    still in its places, as ash, and the Cinder Herald still stands at the rostrum and calls who comes next."""
    r = k3.room("f3_heralds_court", 51, 24, depth=2, cls="WARDEN", title="The Herald's Court")
    S, c = r.S, r.c
    TOP = 16
    DZ = 21                                                             # the rostrum's dais, its middle (c, DZ)
    k3.coffered(r, 11, 4, 39, 46, top=TOP, pitch=4, ox=13, oz=5)         # the court
    for (x1, x2) in ((4, 10), (40, 46)):
        k3.coffered(r, x1, 6, x2, 44, top=9, pitch=4, ox=x1, oz=6)       # the colonnades over the stands
    hole = k3.fallen_roof(r, 34.0, 38.0, 4.0, TOP + 2, seed=5, rz=3.4, peak=2.0, lean=(0.8, 0.6))
    r.door("MINZ", deep=4)
    r.door("MAXZ", deep=4)
    r.door("MAXX", deep=4)
    floor, wall, ceil = k3.shell(r)
    k3.frame(r)
    k3.band(r, wall, 6)
    k3.band(r, wall & (r.X >= 11) & (r.X <= 39), TOP - 1)
    # the court's floor: rays of pale stone from the dais, a gilt ring, the way from the south doors to the north
    d = np.hypot(r.X - c, r.Z - DZ)
    ang = (np.degrees(np.arctan2(r.Z - DZ, r.X - c)) + 360.0) % 360.0
    court = floor & (r.Y == 0) & (r.X >= 11) & (r.X <= 39)
    kit.paint(r, court & (d > 5) & (d < 16) & ((ang % 30.0) < 3.0), F3["aisle"], 4.0)
    kit.paint(r, court & (np.abs(d - 9.0) < 0.5), F3["gilt"])
    kit.paint(r, court & (np.abs(r.X - c) <= 2) & ((r.Z >= DZ + 5) | (r.Z <= DZ - 5)), F3["aisle"], 4.0)
    # --- the colonnades: piers between the court and the stands
    for x in (10, 39):
        for z in (6, 12, 18, 30, 36, 42):
            k3.pier(r, x, z, 1, 9, w=2 if x == 39 else 1, band=True)
        k3.beam(r, x, 6, x, 44, 10)
    # --- the stands of the orders, three tiers up under the colonnades (the east ones cut for the side doors)
    for (z1, z2) in ((7, 43),):
        k3.dais(r, 4, z1, 9, z2, tiers=3, open=("east", "north", "south"))
    for (z1, z2) in ((7, 20), (30, 43)):
        k3.dais(r, 41, z1, 46, z2, tiers=3, open=("west", "north", "south"))
    # --- the rostrum's dais, the great doors
    k3.dais(r, c - 4, DZ - 4, c + 4, DZ + 4, tiers=1, edge=F3["gilt"])
    for z in range(DZ - 4, DZ + 5):
        for x in range(c - 4, c + 5):
            if math.hypot(x - c, z - DZ) > 4.6 and r.name(x, 1, z) != "air":
                r.clear(x, 1, z)                                        # round off its corners
    for (x, y) in [(c + dx, y) for dx in (-4, 4) for y in range(1, 11)] + [(c + dx, 11) for dx in range(-4, 5)]:
        if not r.is_air(x, y, 3):
            r.set(x, y, 3, F3["gilt"] if y == 11 and abs(x - c) in (0, 4) else F3["trim"])
    for x in range(c - 3, c + 4):
        for y in range(6, 11):
            if not r.is_air(x, y, 3):
                r.set(x, y, 3, F3["band"] if y in (6, 10) else "polished_blackstone_bricks")
    # the portal stands proud of the wall: two piers, the architrave over them, a stepped head with the gold boss
    for x in (c - 5, c + 4):
        k3.pier(r, x, 4, 1, 12, w=2, band=True)
    k3.beam(r, c - 5, 4, c + 5, 4, 13)
    k3.beam(r, c - 5, 5, c + 5, 5, 13)
    for x in range(c - 4, c + 5):
        r.set(x, 14, 4, stair(F3["stair_brick"], "south") if abs(x - c) > 1 else F3["band"])
    r.set(c, 15, 4, F3["cap"])
    for dx in (-1, 1):
        r.set(c + dx, 15, 4, stair(F3["stair"], "east" if dx < 0 else "west"))
    # --- marks, pads, loot
    r.mark("warden", c + 0.5, 2, DZ - 1 + 0.5, 0.0)
    for i in range(8):
        a = math.radians(22.5 + 45.0 * i)
        r.mark("herald_bowl", int(round(c + 7.0 * math.cos(a))), 1, int(round(DZ + 7.0 * math.sin(a))))
    r.loot = (c, DZ + 7)
    for p in ((17, 31), (33, 31), (20, 37), (16, 13), (34, 13), (c, 10), (16, 23), (34, 21)):
        r.pad(*p)
    for p in ((6, 14), (6, 34), (44, 14), (44, 36)):
        r.pad(p[0], p[1], 3)
    # --- the rostrum and the herald's place; the bowls round it
    r.stand("dgn3_rostrum", c, DZ, y=2, yaw=0.0, scale=1.6)
    r.block_prop(c, 2, DZ)
    for i in range(8):
        a = math.radians(22.5 + 45.0 * i)
        x, z = int(round(c + 7.0 * math.cos(a))), int(round(DZ + 7.0 * math.sin(a)))
        k3.bowl(r, x, z, level=13, scale=1.3)
    # --- the great doors' guardians, the court's banners
    r.stand("dgn3_statue_king", c - 8, 5, yaw=15.0, scale=1.4)
    r.stand("dgn3_statue_king_b", c + 8, 5, yaw=345.0, scale=1.4)
    for (x, z, side) in ((11, 3, "north"), (39, 3, "north"), (11, 47, "south"), (39, 47, "south")):
        r.on_wall("dgn3_banner", x, 7, z if z == 3 else 46, side, scale=2.2)
    for z in (12, 24, 36):
        r.on_wall("dgn3_banner", 4, 6, z, "west", scale=1.8)
    # --- the orders in their places on the stands; those waiting to be called, before the dais
    for (x, z, y) in ((5, 10, 4), (5, 16, 4), (5, 26, 4), (5, 38, 4), (8, 21, 3), (8, 32, 3), (45, 11, 4),
                      (45, 17, 4), (45, 34, 4), (45, 40, 4), (42, 14, 3), (42, 37, 3)):
        h = core.hash01(x, 5, z, r.seed)
        name = "dgn3_ash_stand" if h < 0.6 else ("dgn3_ash_kneel" if h < 0.85 else "dgn3_ash_heap")
        r.stand(name, x, z, y=y, yaw=_yaw_to(x, z, c, DZ), scale=1.0)
    for i, z in enumerate((33, 35, 37, 39, 41)):
        r.stand("dgn3_ash_wait", c - 1 + (i % 2), z, yaw=180.0, scale=1.0)   # the line to the dais
    r.stand("dgn3_bench", 15, 40, yaw=90.0, scale=1.0)
    r.stand("dgn3_bench", 35, 9, yaw=270.0, scale=1.0)
    r.stand("dgn3_beam_fallen", 31, 36, yaw=40.0, scale=1.6)
    # --- light: chandeliers over the court, sconces on the colonnades' piers, the stands' own bowls
    for (x, z) in ((18, 10), (32, 10), (18, 32), (c, 42)):
        k3.chandelier(r, x, z, drop=6, level=14, scale=2.4)
    for z in (9, 15, 33, 39):
        k3.sconce(r, 11, 4, z, "west", level=11)
        k3.sconce(r, 38, 4, z, "east", level=11)
    for (x, z) in ((8, 8), (8, 42), (42, 8), (42, 42), (8, 24), (44, 27), (35, 29), (21, 34), (29, 34), (c - 3, 6),
                   (c + 3, 6)):
        k3.bowl(r, x, z, y=r.ground(x, z, 8) or 1, level=12, scale=1.0)
    for (x, z, side) in ((4, 30, "west"), (46, 30, "east"), (46, 14, "east"), (46, 36, "east"), (14, 46, "south"),
                         (36, 46, "south"), (14, 4, "north"), (36, 4, "north")):
        k3.sconce(r, x, 3 if x not in (4, 46) else 6, z, side, level=11)
    k3.seam(r, 20, 30, yaw=30.0, scale=2.2, level=9)
    k3.seam(r, 31, 14, yaw=120.0, scale=2.2, level=9)
    # --- the fire's work, the ash
    drop = hole
    drop()
    k3.scorch(r, floor | wall | ceil, 34, 38, 8.0, top=16, seed=3)
    k3.scorch(r, floor | wall | ceil, c, DZ, 6.0, top=8, seed=4)
    k3.slag(r, c - 4, 2, 2, 10, seed=1)
    k3.slag(r, c + 4, 2, 2, 10, seed=2)
    k3.ash(r, 34.0, 38.0, 4.0, peak=1.4, seed=6, climb=3)
    k3.ash(r, 6.0, 44.0, 2.4, peak=1.2, seed=7, y0=4, climb=0)
    k3.ash_film(r, 11, 4, 39, 46, share=0.35, seed=8)
    k3.ash_film(r, 4, 6, 46, 44, share=0.4, seed=9, y0=2, climb=2)
    r.views = [((c + 0.5, 2.8, 47.0), (c + 0.5, 4.0, 8.0)), ((c + 0.5, 3.6, DZ - 2.5), (c + 0.5, 2.0, 46.0)),
               ((44.5, 5.7, 40.5), (18.0, 2.0, 14.0)), ((c + 0.5, 2.7, 6.5), (c + 0.5, 5.0, 40.0)),
               ((15.5, 2.7, 28.5), (c + 0.5, 6.0, 3.0))]
    return r.finish()


# ---------------------------------------------------------------------------------------------------- BOSS
# The rings of the throne hall (floor3.ARENA): half sides of the square platform, ring 2 and ring 1 about the middle
# cell; the causeways' half width. A ring is everything of the hall's floor between the two half sides, less the
# causeways, which stand to the end.
PLATFORM, RING2, RING1, CAUSEWAY = 20, 32, 45, 2


def _ring_boxes(c, inner, outer, top=5, bottom=-11):
    """A ring's six boxes [x1, y1, z1, x2, y2, z2]: every cell `inner` to `outer` cells out from the middle cell
    (the square rings), the north and south sides cut by the causeway. Everything from the template's lowest layer
    to `top` over them goes when the ring breaks."""
    a, b = c - outer, c + outer
    i0, i1 = c - inner, c + inner
    w0, w1 = c - CAUSEWAY - 1, c + CAUSEWAY + 1
    return [(a, bottom, a, w0, top, i0), (w1, bottom, a, b, top, i0),                  # north, west and east of it
            (a, bottom, i1, w0, top, b), (w1, bottom, i1, b, top, b),                  # south
            (a, bottom, i0 + 1, i0, top, i1 - 1), (i1, bottom, i0 + 1, b, top, i1 - 1)]  # west, east


@room
def f3_throne():
    """The Throne of Ashes: the Sovereign's hall at the island's root, one floor 91 across between walls that stand
    to their cornice and no roof: the vault fell long ago and over the walls is the void. In the middle the throne's
    platform, on its north edge the dais and the throne; round it two rings of the court's floor, the court still
    kneeling on them in its ranks, as ash, facing the throne; two causeways cross the rings, from the Herald's gate
    in the south to the vault's door in the north behind the throne. The rings were never meant to bear what comes:
    at 66 % the outer one breaks away into the void, at 33 % the inner one (91 -> 65 -> 41 across); the platform
    and the causeways stand to the end.

    Director's marks: `boss` (where he stands once he rose), `boss_from` and `throne` (the seat), `platform`,
    `causeway` (boxes of what stands), `ring1` / `ring2` (the boxes of each ring, from the lowest layer to y 5:
    the act `ring` takes them away; what stands on a ring carries its role), `lance` (the eight lanes of the Ember
    Lances from the platform's edge, [x, y, z, yaw]), `decree` (the four places the Decree names), `gate` and
    `gate_box` (the vault's gate in the north door, as on the floors before)."""
    D, H = 12, 44
    r = k3.room("f3_throne", 97, H, depth=D, cls="BOSS", title="The Throne of Ashes")
    S, c = r.S, r.c
    X, Y, Z = r.X, r.Y, r.Z
    HALL = 36                                                           # the hall's air; the void over it
    dist = np.maximum(np.abs(X - c), np.abs(Z - c))
    inner = dist <= RING1                                               # the hall's floor plan, cells 3..93
    plat = dist <= PLATFORM
    cause = (np.abs(X - c) <= CAUSEWAY) & inner & ~plat
    rings = inner & ~plat & ~cause
    ring1 = rings & (dist > RING2)
    ring2 = rings & (dist <= RING2)
    # --- air: the hall to its cornice; over it and over the walls' broken heads the void; under the rings and the
    #     causeways the void too, open at the bottom (an abyss: a player who falls is set back, CONTRACTS 1)
    r.carve(inner & (Y >= 1) & (Y <= HALL))
    n = r.noise(5.0, 31)[0]
    walltop = (29 + n * 8).astype(int)                                  # the walls' heads, [z][x]
    band = (X >= 1) & (X <= S - 2) & (Z >= 1) & (Z <= S - 2) & ~inner
    k3.void(r, band & (Y > walltop[None]))
    k3.void(r, (Y > HALL))
    under = inner & ~plat & (Y <= -2)
    r.carve(under)
    k3.void(r, under & (Y >= -D + 1))
    r.abyss = np.zeros((S, S), bool)
    r.abyss[3:S - 3, 3:S - 3] = ~plat[0, 3:S - 3, 3:S - 3]
    # the causeways' piers, hanging into the void
    for z in list(range(7, c - PLATFORM - 1, 7)) + list(range(c + PLATFORM + 5, S - 3, 7)):
        foot = -6 - int(core.hash01(z, 3, 9, r.seed) * 4)
        for y in range(foot, -1):
            for zz in (z, z + 1):
                for x in range(c - 1, c + 2):
                    b = F3["trim"] if y == -2 else ("cracked_polished_blackstone_bricks"
                                                    if core.hash01(x, y, zz, r.seed) < 0.2 else
                                                    "polished_blackstone_bricks")
                    if y == foot and core.hash01(x, 7, zz, r.seed) < 0.5:
                        continue
                    r.set(x, y, zz, b)
    r.door("MINZ", deep=3)
    r.door("MAXZ", deep=3)
    floor, wall, ceil = k3.shell(r)
    k3.frame(r)
    hall_wall = wall & (Y >= 1)
    k3.band(r, hall_wall, 6)
    k3.band(r, hall_wall, 14)
    k3.band(r, hall_wall & (Y <= walltop[None]), 24)
    PIL = [c + k for k in range(-40, 41, 8)]                            # pilasters: 8, 16, ... 88
    k3.pilasters(r, hall_wall, xs=PIL, zs=PIL, y1=1, y2=60)
    # --- the floor: the platform's border and its sun, the causeways as aisles with gilt kerbs, the rings
    top = floor & (Y == 0)
    d0 = dist[D]
    kit.paint(r, top & cause, F3["aisle"], 4.0)
    kit.paint(r, top & (np.abs(X - c) == CAUSEWAY) & ~plat & inner, F3["trim"])
    kit.paint(r, top & (np.abs(X - c) == CAUSEWAY) & ~plat & inner & (Z % 4 == 0), F3["gilt"])
    kit.paint(r, top & (dist == PLATFORM), F3["trim"])
    kit.paint(r, top & (dist == PLATFORM) & (((X + Z) % 4) == 0), F3["gilt"])
    kit.paint(r, top & (dist == PLATFORM - 1), "polished_blackstone_bricks")
    sun_d = np.hypot(X - c, Z - (c + 4))
    sun_a = (np.degrees(np.arctan2(Z - (c + 4), X - c)) + 360.0) % 360.0
    kit.paint(r, top & plat & (np.abs(sun_d - 14.0) < 0.55), F3["gilt"])
    kit.paint(r, top & plat & (np.abs(sun_d - 7.0) < 0.5), F3["trim"])
    kit.paint(r, top & plat & (sun_d > 7.5) & (sun_d < 13.5) & ((sun_a % 22.5) < 2.6), F3["gilt"])
    kit.paint(r, top & plat & (np.abs(X - c) <= CAUSEWAY) & (Z > c + 16), F3["aisle"], 4.0)
    kit.paint(r, top & rings, [("smooth_basalt", 4), ("polished_blackstone", 2.0), ("blackstone", 1.4),
                               ("basalt", 0.8), ("cobbled_deepslate", 0.5)], 3.0, 17)
    kit.paint(r, top & rings & (dist % 8 == 4) & (((np.abs(X - c) + np.abs(Z - c)) % 2) == 0),
              "polished_blackstone_bricks")
    # the lines each ring will part along: already cracked and charred, the ember showing in places
    for edge in (PLATFORM + 1, RING2 + 1):
        kit.paint(r, top & rings & (dist == edge), F3["char"], 1.6, 18 + edge)
        kit.paint(r, top & rings & (dist == edge + 1) & (r.noise(1.4, 40 + edge) > 0.6), F3["sear"], 1.6, 19)
    # --- the dais and the throne
    dz0, dz1 = c - PLATFORM, c - PLATFORM + 11                          # z 28..39: the top tier 31..36
    k3.dais(r, c - 8, dz0, c + 8, dz1, tiers=4, edge=F3["gilt"])
    TZ = c - PLATFORM + 5                                               # the seat's cell, z 33
    # scale 1.9: the seat 1.38 over the dais (his knee), the arms 2.42 (his forearms rest on them), the sunburst of
    # the crest behind his head; he sits 0.4 forward of the throne's middle, his cape against its back, his feet on
    # the top tier (sovereign_moves.py "enthroned")
    r.stand("dgn3_throne", c, TZ, y=5, yaw=0.0, scale=1.9, role="throne")
    r.mark("throne", c + 0.5, 5, TZ + 0.5, 0.0)
    r.mark("boss_from", c + 0.5, 5, TZ + 0.9, 0.0)
    # the canopy's two piers on the dais' back edge, the architrave over the throne, the gold boss
    for x in (c - 7, c + 6):
        k3.pier(r, x, dz0, 1, 20, w=2, band=True)
    for z in (dz0, dz0 + 1):
        k3.beam(r, c - 7, z, c + 7, z, 21)
    for x in range(c - 6, c + 7):
        r.set(x, 22, dz0, stair(F3["stair_brick"], "south") if abs(x - c) > 2 else F3["band"])
    for x in range(c - 2, c + 3):
        r.set(x, 23, dz0, stair(F3["stair"], "east" if x < c else "west") if x != c else F3["cap"])
    # four great lights on columns at the platform's corners: they stand to the end
    for (x, z) in ((c - 19, c - 19), (c + 18, c - 19), (c - 19, c + 18), (c + 18, c + 18)):
        k3.pier(r, x, z, 1, 9, w=2, band=True)
        k3.bowl(r, x, z, y=10, level=15, scale=2.4, dx=0.5, dz=0.5)
    r.mark("boss", c + 0.5, 1, dz1 + 2.5, 0.0)
    # --- the north wall: the vault's door under a black sun with gilt rays (the court's sign, the void through it)
    sy = 19
    for y in range(sy - 5, sy + 6):
        for x in range(c - 5, c + 6):
            if math.hypot(x - c, y - sy) <= 4.6:
                for z in (1, 2):
                    r.clear(x, y, z)
    k3.void(r, r.box(c - 5, sy - 5, 1, c + 5, sy + 5, 1) & (np.hypot(X - c, Y - sy) <= 4.6))
    for k in range(16):
        a = math.radians(k * 22.5)
        for t in np.arange(5.4, 12.6 if k % 2 == 0 else 9.6, 0.5):
            x, y = int(round(c + t * math.cos(a))), int(round(sy + t * math.sin(a)))
            if y > 6 and not r.is_air(x, y, 2):
                r.set(x, y, 2, F3["cap"] if k % 2 == 0 else F3["gilt"])
    for k in range(48):
        a = math.radians(k * 7.5)
        x, y = int(round(c + 5.2 * math.cos(a))), int(round(sy + 5.2 * math.sin(a)))
        if not r.is_air(x, y, 2):
            r.set(x, y, 2, F3["gilt"])
    # --- the vault's ribs: stumps where the roof sprang from the pilasters, broken off over the void
    for p in PIL[1:-1]:
        for (side, (wx, wz), (ox, oz)) in (("n", (p, 3), (0, 1)), ("s", (p, S - 4), (0, -1)),
                                           ("w", (3, p), (1, 0)), ("e", (S - 4, p), (-1, 0))):
            if abs(p - c) <= CAUSEWAY + 6 and side in ("n", "s"):
                continue
            h = core.hash01(p, 5, ord(side), r.seed)
            reach = 3 + int(h * 6)
            y0 = int(walltop[min(max(wz, 0), S - 1), min(max(wx, 0), S - 1)]) - 4
            for t in range(reach):
                y = y0 + int(round(math.sqrt(max(0.0, 12.0 * 12.0 - (12.0 - t) ** 2)) * 0.55))
                for k in (0, 1):
                    x = wx + ox * t + (k if oz else 0)
                    z = wz + oz * t + (k if ox else 0)
                    if y <= HALL - 1:
                        r.set(x, y, z, F3["rib"] if t < reach - 1 else slab("polished_blackstone", "bottom"))
                        r.set(x, y - 1, z, F3["band"] if t == 0 else F3["rib"])
    # chains of the chandeliers that are gone, hanging out of the void
    for (x, z, low) in ((20, 20, 24), (76, 22, 27), (14, 60, 22), (82, 70, 25), (30, 84, 26), (66, 88, 23),
                        (24, 40, 28), (72, 50, 26)):
        for y in range(low, H - 1):
            r.set(x, y, z, "chain")
    # --- marks: what stands, the rings, the lances and the decrees, the gate
    r.mark("platform", c - PLATFORM, 0, c - PLATFORM, c + PLATFORM, 0, c + PLATFORM)
    r.mark("causeway", c - CAUSEWAY, 0, 3, c + CAUSEWAY, 0, c - PLATFORM - 1)
    r.mark("causeway", c - CAUSEWAY, 0, c + PLATFORM + 1, c + CAUSEWAY, 0, S - 4)
    for b in _ring_boxes(c, RING2 + 1, RING1):
        r.mark("ring1", *b)
    for b in _ring_boxes(c, PLATFORM + 1, RING2):
        r.mark("ring2", *b)
    e0, e1 = c - PLATFORM + 1, c + PLATFORM - 1
    for (x, z, yaw) in ((c - 14, e0, 0.0), (c + 14, e0, 0.0), (c - 10, e1, 180.0), (c + 10, e1, 180.0),
                        (e0, c - 8, 270.0), (e0, c + 10, 270.0), (e1, c - 8, 90.0), (e1, c + 10, 90.0)):
        r.mark("lance", x, 1, z, yaw)
    for (x, z) in ((c - 9, c - 2), (c + 9, c - 2), (c - 9, c + 12), (c + 9, c + 12)):
        r.mark("decree", x, 1, z)
    r.prop("dgn3_gate", c + 0.5, 1, 2.5, 0.0, 5.0 / 3.0, role="arena_gate")
    r.mark("gate", c, 1, 2)
    r.mark("gate_box", c - 2, 1, 2, c + 2, 4, 2)
    r.enter = "MAXZ"
    for (x, z) in ((c - 12, c - 6), (c + 12, c - 6), (c - 15, c + 4), (c + 15, c + 4), (c - 6, c + 10),
                   (c + 6, c + 10), (c - 13, c + 15), (c + 13, c + 15), (c - 4, c + 2), (c + 4, c + 2),
                   (c - 14, c - 9), (c + 14, c - 9)):
        r.pad(x, z)
    # --- light. The platform: great bowls at its corners and sides, two by the throne, two at the dais' foot
    for (x, z) in ((c - 18, c), (c + 18, c), (c - 6, c + 18), (c + 6, c + 18), (c - 10, c + 6), (c + 10, c + 6)):
        k3.bowl(r, x, z, level=15, scale=1.9)
    for (x, z) in ((c - 4, TZ), (c + 4, TZ)):
        k3.bowl(r, x, z, y=5, level=15, scale=1.7)
    for x in (c - 9, c + 9):
        k3.sconce(r, x, 12, 3, "north", level=15, scale=2.2)
    for (x, z) in ((c - 9, dz1 + 2), (c + 9, dz1 + 2)):
        k3.bowl(r, x, z, level=15, scale=1.5)
    # the rings' vigil fires (each goes with its ring), the walls' sconces over the floor's reach
    for (ring, half, ts, role) in ((ring2, (PLATFORM + RING2) // 2 + 1, (-27, -9, 9, 27), "ring2"),
                                   (ring1, (RING2 + RING1) // 2 + 1, (-39, -20, 0, 20, 39), "ring1")):
        pts = []
        for t in ts:
            pts += [(c + t, c - half), (c + t, c + half), (c - half, c + t), (c + half, c + t)]
        for (x, z) in sorted(set(pts)):
            if abs(x - c) <= CAUSEWAY + 2:
                x += 5 if x >= c else -5
            if ring[D, z, x]:
                k3.bowl(r, x, z, level=15, scale=1.6, role=role)
    for p in PIL:
        for (x, z, side) in ((p, 3, "north"), (p, S - 4, "south"), (3, p, "west"), (S - 4, p, "east")):
            if abs(p - c) <= CAUSEWAY + 1 and side in ("north", "south"):
                continue
            if (p - c) % 16 == 8:
                k3.sconce(r, x, 8, z, side, level=15, scale=1.6)
            else:
                r.on_wall("dgn3_banner", x, 9, z, side, scale=3.0)
    # --- the seams: where each ring will part from what stays, the ember already in the crack
    for (inner_half, role, every) in ((PLATFORM + 1, "ring2", 14), (RING2 + 1, "ring1", 16)):
        for t in range(-inner_half + 6, inner_half - 5, every):
            for (x, z, yaw) in ((c + t, c - inner_half, 0.0), (c + t, c + inner_half, 0.0),
                                (c - inner_half, c + t, 90.0), (c + inner_half, c + t, 90.0)):
                if abs(x - c) <= CAUSEWAY + 1:
                    continue
                k3.seam(r, x, z, yaw=yaw, scale=2.6, level=9, role=role)
    # --- the court: kneeling in its ranks on the rings, facing the throne; the old kings by the doors
    def kneel(x, z, role, name="dgn3_ash_rank", sc=1.25):
        yaw = (_yaw_to(x, z, c, TZ) + 180.0) % 360.0 if name == "dgn3_ash_rank" else _yaw_to(x, z, c, TZ)
        r.stand(name, x, z, yaw=yaw, scale=sc, role=role)
    for (zr, role) in ((c + PLATFORM + 4, "ring2"), (c + PLATFORM + 9, "ring2"), (c + RING2 + 4, "ring1"),
                       (c + RING2 + 9, "ring1")):
        for x in list(range(c - 28 if role == "ring2" else c - 40, c - 5, 6)) + \
                list(range(c + 8, c + 29 if role == "ring2" else c + 41, 6)):
            h = core.hash01(x, 11, zr, r.seed)
            if h < 0.22:
                continue
            kneel(x, zr, role, "dgn3_ash_rank" if h > 0.4 else "dgn3_ash_kneel", 1.25 if h > 0.4 else 1.1)
    for (xr, role) in ((c - PLATFORM - 5, "ring2"), (c + PLATFORM + 5, "ring2"), (c - RING2 - 6, "ring1"),
                       (c + RING2 + 6, "ring1")):
        for z in range(c - 12, c + 20, 7):
            h = core.hash01(xr, 13, z, r.seed)
            if h < 0.25:
                continue
            kneel(xr, z, role, "dgn3_ash_rank" if h > 0.45 else "dgn3_ash_stand", 1.25 if h > 0.45 else 1.1)
    for (x, z) in ((c - 4, dz1 + 4), (c + 4, dz1 + 4), (c - 2, dz1 + 6), (c + 3, dz1 + 7)):
        r.stand("dgn3_ash_kneel", x, z, yaw=180.0, scale=1.15)
    for (x, z, yaw, name) in ((c - 8, 6, 20.0, "dgn3_statue_king"), (c + 8, 6, 340.0, "dgn3_statue_king_b"),
                              (c - 8, S - 7, 160.0, "dgn3_statue_broken"), (c + 8, S - 7, 200.0, "dgn3_statue_king")):
        r.stand(name, x, z, yaw=yaw, scale=2.4, role="ring1")
    for (x, z, yaw, role) in ((22, 30, 30.0, "ring1"), (74, 64, 200.0, "ring1"), (30, 74, 120.0, "ring2"),
                              (66, 24, 300.0, "ring2")):
        r.stand("dgn3_chandelier_fallen", x, z, yaw=yaw, scale=2.4, role=role)
    for (x, z, yaw, role) in ((12, 74, 60.0, "ring1"), (86, 26, 250.0, "ring1")):
        r.stand("dgn3_beam_fallen", x, z, yaw=yaw, scale=2.2, role=role)
    # --- ash over all of it, a little; the fire's marks round the throne
    k3.scorch(r, floor | wall, c, TZ, 8.0, top=12, seed=11)
    k3.ash_film(r, 3, 3, S - 4, S - 4, share=0.12, seed=12)
    k3.ash(r, float(c), float(TZ + 4), 3.0, peak=1.0, seed=13, y0=1, climb=0)
    r.views = [((c + 0.5, 2.7, S - 4.5), (c + 0.5, 8.0, TZ)), ((c + 0.5, 3.4, c + 14.5), (c + 0.5, 7.0, TZ - 2.0)),
               ((c + 0.5, 6.6, dz1 + 1.5), (c + 0.5, 2.0, S - 6.0)), ((8.5, 22.0, S - 9.5), (c, 2.0, c - 4.0)),
               ((5.5, 2.7, c + 0.5), (S - 6.0, 4.0, c + 0.5)), ((c + 0.5, 4.0, c + 12.0), (c + 0.5, 18.0, 2.0))]
    return r.finish()


# ---------------------------------------------------------------------------------------------------- EXIT
VAULT = dict(F3, gilt="gold_block", boss="gold_block", cap="raw_gold_block",
             floor_a=[("polished_blackstone", 6), ("polished_blackstone_bricks", 1.0)],
             floor_b=[("smooth_basalt", 5), ("polished_deepslate", 1.0)],
             wall=[("polished_blackstone_bricks", 8), ("polished_blackstone", 1.0)])


@room
def f3_crown_vault():
    """The Crown Vault: behind the throne, where the crown lay between feast days. Its door held, and it is the one
    room of the court the fire never reached: the gilding is still gold, the court's treasure lies in its bays
    behind the grilles as it was counted, the rest of the regalia on its stand. In the middle the dais and on it
    the crown's rest, its cushion still pressed with the crown's ring. The crown is not there: he was wearing it.
    The party's reliquaries stand round the rest; past it the stair goes up into the light, out of the Deep."""
    r = k3.room("f3_crown_vault", 31, 20, depth=2, cls="EXIT", title="The Crown Vault")
    S, c = r.S, r.c
    X, Y, Z = r.X, r.Y, r.Z
    k3.coffered(r, 6, 5, 24, 23, top=11, pitch=3, ox=6, oz=5)                           # the vault
    for (x1, x2) in ((2, 5), (25, 28)):                                                 # the treasure bays
        for z0 in (7, 13, 19):
            r.carve(r.box(x1, 1, z0, x2, 5, z0 + 2))
    r.carve(r.box(c - 3, 1, 3, c + 3, 7, 4))                                            # the door's deep reveal
    for z in range(24, 29):                                                             # the stair up, its tunnel
        r.carve(r.box(c - 2, 1 + max(0, z - 24), z, c + 2, 7 + max(0, z - 24), z))
    r.carve(r.box(c - 2, 5, 29, c + 2, 11, 29))
    r.door("MINZ", deep=3)
    floor, wall, ceil = k3.shell(r, theme=VAULT, chequer=2)
    k3.frame(r, theme=VAULT)
    vault = (X >= 5) & (X <= 25) & (Z >= 4) & (Z <= 24)
    k3.band(r, wall & vault & (Y >= 1), 6, VAULT["band"])
    kit.paint(r, wall & vault & (Y == 10), VAULT["gilt"])
    k3.pilasters(r, wall & vault & (Y >= 1) & (Y <= 9), xs=(9, 15, 21), zs=(6, 12, 18, 24))
    # --- the floor: a gold ring round the dais, rays to the walls; the dais, its stones, the rest
    d = np.hypot(X - c, Z - c)
    top = floor & (Y == 0)
    ang = (np.degrees(np.arctan2(Z - c, X - c)) + 360.0) % 360.0
    kit.paint(r, top & (np.abs(d - 7.5) < 0.5), F3["gilt"])
    kit.paint(r, top & (np.abs(d - 7.5) < 0.5) & (((ang + 4.0) % 45.0) < 8.0), VAULT["gilt"])
    kit.paint(r, top & vault & (d > 8.0) & ((ang % 45.0) < 3.0), "polished_blackstone_bricks")
    dais = (np.hypot(X - c, Z - c) < 5.6) & (Y == 1)
    r.put(dais, VAULT["trim"])
    r.put(dais & (np.hypot(X - c, Z - c) >= 4.6), "polished_blackstone_bricks")
    for (x, z) in ((c, c - 6), (c, c + 6), (c - 6, c), (c + 6, c)):                       # steps up onto it
        if r.name(x, 1, z) == "air":
            facing = "south" if z < c else "north" if z > c else "east" if x < c else "west"
            r.set(x, 1, z, stair(VAULT["stair"], facing))
    STONES = [(c + int(round(4.0 * math.sin(math.radians(a)))), c - int(round(4.0 * math.cos(math.radians(a)))))
              for a in (0.0, 72.0, 144.0, 216.0, 288.0)]
    for (x, z) in STONES:
        r.set(x, 1, z, VAULT["gilt"])
    r.set(c, 1, c, VAULT["cap"])
    r.set(c, 2, c, "chiseled_polished_blackstone")
    r.stand("dgn3_crown_rest", c, c, y=3, yaw=0.0, scale=2.0)
    r.block_prop(c, 3, c)
    # --- the stair up into the light: the end wall pale and lit, a gold arch over the stair's foot
    for z in range(24, 29):
        for x in range(c - 2, c + 3):
            y = max(0, z - 24)
            if y >= 1:
                r.set(x, y, z, stair(VAULT["stair"], "south"))
                for yy in range(1, y):
                    r.set(x, yy, z, "polished_blackstone_bricks")
    end = wall & (Z >= 29) & (np.abs(X - c) <= 3) & (Y >= 4)
    r.sub[end] = core.pick(r.w, [("white_concrete", 3), ("smooth_quartz", 2), ("quartz_bricks", 1)],
                           r.noise(1.6, 9))[end]
    for (x, y) in ((c - 1, 6), (c + 1, 8), (c, 10), (c, 7)):
        r.glow(x, y, 29, 15)
    for y in range(1, 9):
        for x in (c - 3, c + 3):
            if not r.is_air(x, y, 24):
                r.set(x, y, 24, VAULT["gilt"] if y in (1, 8) else VAULT["trim"])
    for x in range(c - 3, c + 4):
        if not r.is_air(x, 9, 24):
            r.set(x, 9, 24, VAULT["gilt"] if x != c else VAULT["cap"])
    # --- the grilles, what lies behind them
    for x in (5, 25):
        for z0 in (7, 13, 19):
            kit.bars_air(r, x, 1, z0, x, 5, z0 + 2)
    for (x, side) in ((3, 270.0), (27, 90.0)):
        for i, z0 in enumerate((7, 13, 19)):
            h = core.hash01(x, 3, z0, r.seed)
            r.stand("dgn3_gold_heap" if (i + (x > c)) % 2 == 0 else "dgn3_coffer_gold", x, z0 + 1, yaw=side,
                    scale=1.4 if h > 0.4 else 1.25)
    for (x, z, yaw) in ((7, 22, 135.0), (23, 22, 225.0)):
        r.stand("dgn3_coffer_gold", x, z, yaw=yaw, scale=1.2)
    r.stand("dgn3_regalia", 8, 6, yaw=315.0, scale=1.3)
    r.stand("dgn3_gold_heap", 22, 6, yaw=45.0, scale=1.1)
    r.stand("dgn3_coins", 9, 9, yaw=20.0, scale=1.2)
    r.stand("dgn3_coins", 21, 20, yaw=200.0, scale=1.1)
    r.stand("dgn3_scales", 22, 9, yaw=250.0, scale=1.1)
    for (x, side, z) in ((5, "west", 10), (5, "west", 16), (25, "east", 10), (25, "east", 16)):
        r.on_wall("dgn3_banner", x + (1 if side == "west" else -1), 6, z, side, scale=1.6)
    r.on_wall("dgn3_banner", 9, 6, 5, "north", scale=1.8)
    r.on_wall("dgn3_banner", 21, 6, 5, "north", scale=1.8)
    # --- light: the chandelier over the rest, bowls at the dais' corners, sconces; nothing here was burnt
    k3.chandelier(r, c, c, drop=3, level=15, scale=2.2)
    for (x, z) in ((9, 9), (21, 9), (9, 21), (21, 21)):
        k3.bowl(r, x, z, level=14, scale=1.3)
    for (x, z, side) in ((6, 13, "west"), (24, 13, "east"), (6, 19, "west"), (24, 19, "east"), (12, 5, "north"),
                         (18, 5, "north")):
        k3.sconce(r, x, 4, z, side, level=13, scale=1.2)
    for z0 in (7, 13, 19):
        r.glow(3, 3, z0 + 1, 9)
        r.glow(27, 3, z0 + 1, 9)
    # --- marks
    for (x, z) in STONES:
        r.mark("reliquary", x + 0.5, 2, z + 0.5, 180.0)
    r.mark("exit", c - 2, 5, 27, c + 2, 8, 28)
    r.views = [((c + 0.5, 2.7, 3.6), (c + 0.5, 3.0, 24.0)), ((c + 0.5, 5.7, 27.5), (c + 0.5, 2.0, 8.0)),
               ((8.5, 3.7, 20.5), (27.0, 2.0, 8.0)), ((c + 0.5, 3.2, 10.5), (3.0, 2.0, 14.0))]
    return r.finish()
