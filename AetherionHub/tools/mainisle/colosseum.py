"""The Colosseum: the Watch's proving ring on the hill above the Long Watch.

The wardens who were to hold the wall were tried here first, and the ring is still kept: an eight-sided arena of pale
stone on the shoulder of Southridge, its back to the Long Watch, its gate on the mine road. It ends the combat strand
(the Proctor walks a challenger to the mark in the sand; the Pathwarden answers there).

  the ring      eight sides: the four that face the winds are open arcades (three arches a side, two storeys and an
                attic), the four between them are closed, with the beast pens behind their podium. Inside, a walkway
                on the podium, five rows and a promenade; the sand lies two blocks under the apron
  the Lists     the gatehouse in the west: the portal on the forecourt, the passage down to the sand, a stair hall on
                either side up to the heralds' hall (a balcony over the forecourt, a loggia over the rows) and out
                onto the promenade
  the gates     north, south and east: the middle arch, the ambulatory, three steps down, a gate in the podium
  the lodge     the Proctor's box over the east gate, under the striped canopy
  the forecourt the mine road crosses it: the Proctor north of the portal, the Sphere Proctor south of it

Everything is straight or a plain diagonal, so every arch, cornice and row is cut clean.

The server's zone is a circle round the pad; who has not been walked in by the Proctor is set back to the ring
RING blocks out, at his own height. That ring is level paving all round (the apron) and nothing stands on it.
"""
import math

import numpy as np

import kit
import land
import plan as P
from border import ROOF
from build import Canvas, Mix, stair, slab, pyramid_roof
from civic import ASHLAR, FLAGS

CX, CZ = P.COLOSSEUM
G = 84                                            # the apron's ground block (plate "colosseum")
F = 82                                            # the sand
POD = F + 5                                       # the podium's top: the walkway before the first row
PROM = POD + 6                                    # the promenade behind the last row
# The eight-sided rings, from the sand outwards: a cell lies inside a ring if max(|u|, |v|) <= a and |u| + |v| <= b.
BOUNDS = [(16, 23), (17, 25), (19, 27), (20, 28), (21, 30), (22, 31), (23, 33), (24, 34), (26, 37), (28, 40), (29, 41)]
I_SAND, I_POD, I_WALK, I_PROM, I_WALL, I_CORN = 0, 1, 2, 8, 9, 10
TOPS = {2: POD, 3: POD + 1, 4: POD + 2, 5: POD + 3, 6: POD + 4, 7: POD + 5, 8: PROM}
ZONE, RING, APRON = 32.5, 35.0, 37.0              # the server's zone, where it sets people back to, the paving
C1, C2, TOP = 92, 100, 105                        # the cornices
GATE_TOP = 107                                    # the gatehouse's wall head
GW, GU, GE = 8, -32, -21                          # the gatehouse: |v| <= GW, from its front on u = GU to u = GE
COURT = (-47, -16, -33, 16)                       # the forecourt (u1, v1, u2, v2)
RIBS = (-29, -26, -24, -21)                       # the passage vault's ribs

APRONMIX = Mix([("stone_bricks", 3), ("andesite", 3), ("polished_andesite", 1.6), ("cobblestone", 1.2)],
               scale=2.4, seed=1807)
DARK = Mix([("cobbled_deepslate", 3), ("deepslate_bricks", 1.4), ("tuff_bricks", 1.2)], scale=2.0, seed=1809)
WALL = "sandstone"                                # inside: the coursed wall; outside: the friezes' wave
EXT = "cut_sandstone"                             # the ashlar outside
DRESS = "cut_sandstone"                           # the loggias' piers, the box
FINE = "smooth_sandstone"                         # piers, cornices, arch rings, seats
GREY = "polished_andesite"                        # the footing course
BASE = "polished_tuff"
OPP = {"east": "west", "west": "east", "north": "south", "south": "north"}


def plan(g):
    XI, ZI = land.XI, land.ZI
    d = np.hypot(XI - CX, ZI - CZ)
    u1, v1, u2, v2 = COURT
    court = (XI >= CX + u1 - 1) & (XI <= CX + u2) & (ZI >= CZ + v1 - 1) & (ZI <= CZ + v2 + 1)
    site = ((d <= APRON + 1) | court) & g.land
    road = g.h2 >= 0
    g.Hf[:] = np.where(site & ~road, float(G), g.Hf)
    g.use[site & ((g.use == land.FREE) | (g.use == land.PATH))] = land.SITE


# ------------------------------------------------------------------------------------------------ geometry
def out_dir(u, v):
    if abs(u) >= abs(v):
        return "east" if u > 0 else "west"
    return "south" if v > 0 else "north"


def ring(u, v):
    m, L = max(abs(u), abs(v)), abs(u) + abs(v)
    for i, (a, b) in enumerate(BOUNDS):
        if m <= a and L <= b:
            return i
    return len(BOUNDS)


def post(ax, t, s2):
    """Where the gallery's colonnade stands on the last row."""
    return (abs(t) in (0, 5, 10)) if ax else (abs(s2) in (0, 8))


def in_gate(u, v):
    return GU <= u <= GE and abs(v) <= GW


def along(side, t):
    """The direction along a side toward growing |t| for a cell at offset t."""
    if side in ("east", "west"):
        return "south" if t > 0 else "north"
    return "east" if t > 0 else "west"


def bay_of(side, t):
    """On an arcaded side: (pier?, offset from the arch's middle, signed). The west side's flanks are solid."""
    a = abs(t)
    if a <= 2:
        return False, t
    if a in (3, 4) or a >= 10 or (side == "west" and a >= 9):
        return True, 0
    return False, (a - 7) * (1 if t > 0 else -1)


def arch_cell(y, off, y0, side, t):
    """A five-wide round arch, jambs four high from y0: 'air', a haunch stair, or None (wall)."""
    a = abs(off)
    if y <= y0 + 3:
        return "air"
    away = along(side, off if off else 1)
    if y == y0 + 4:
        return "air" if a <= 1 else stair("smooth_sandstone", away, top=True)
    if y == y0 + 5:
        if a == 0:
            return "air"
        if a == 1:
            return stair("smooth_sandstone", away, top=True)
    return None


# ------------------------------------------------------------------------------------------------ the ring
def drum(u, v, y):
    i = ring(u, v)
    if i > I_CORN:
        return None
    au, av = abs(u), abs(v)
    m, L = max(au, av), au + av
    wx, wz = CX + u, CZ + v
    if i == I_SAND:
        if y > F:
            return "air"
        if y == F:
            if m == 0:
                return "chiseled_tuff_bricks"
            if m <= 2 and L <= 3:
                return GREY
            if m <= 3 and L <= 4:
                return BASE
            return "sand"
        return "sandstone" if y >= F - 2 else None
    ax = m > BOUNDS[i - 1][0]                                  # on one of the four straight sides
    side = out_dir(u, v)
    t = v if au >= av else u
    s2 = av - au
    lane = ax and abs(t) <= (2 if side == "west" else 1) and m <= 21
    box = ax and side == "east" and abs(t) <= 4 and m <= 21
    pen = (not ax) and abs(s2) <= 3
    # ---- the podium
    if i == I_POD:
        if y < F:
            return "tuff_bricks" if y >= F - 3 else None
        if lane and y <= F + 4:
            if y == F + 4 and abs(t) == (2 if side == "west" else 1):
                return stair("polished_andesite", along(side, t), top=True)      # the gate's arch head
            return FLAGS.at(wx, y, wz) if y == F else "air"
        if box:
            if y <= POD + 2:
                return FINE if y == POD + 2 else (BASE if y == F + 1 else ASHLAR.at(wx, y, wz))
            return "sandstone_wall" if y == POD + 3 else "air"
        if pen and F < y <= F + 3 and not (y == F + 3 and abs(s2) >= 2):
            return "iron_bars" if L == BOUNDS[I_POD][1] - 1 else "air"
        if y == F:
            return "tuff_bricks"
        if y == F + 1:
            return BASE
        if y < POD:
            return ASHLAR.at(wx, y, wz)
        if y == POD:
            return GREY
        return "stone_brick_wall" if y == POD + 1 else "air"
    amb = i in (5, 6, 7) or (i == I_PROM and (m == 25 if ax else L == 35))
    low_wall = i == I_PROM and not amb and y <= C1
    # ---- the cavea, the ambulatory under it, the passages
    if i <= I_PROM and not low_wall:
        top = POD + 2 if box else TOPS[i]
        if y > top:
            if box and y == top + 1 and abs(t) == 4 and m <= 19:
                return "sandstone_wall"
            if i >= 7 and y >= C2 - 1:                            # the gallery's roof over the promenade
                if y == C2:
                    return DRESS if i == 7 else FINE
                if y == C2 - 1 and i == 7:
                    return DRESS if post(ax, t, s2) else slab("smooth_sandstone", top=True)
                return "air"
            if i == 7 and post(ax, t, s2):
                return "sandstone_wall"
            return "air"
        if y < F - 1:
            return None
        if lane:
            if m >= 21:
                floor, hi = G, min(88, top - 1)
            elif m == 20:
                floor, hi = G - 1, 87
            elif m == 19:
                floor, hi = G - 2, F + 4
            else:
                floor, hi = F, F + 4
            if m in (19, 20) and y == floor + 1:
                return stair("stone_brick", side)
            if y == floor and m not in (19, 20):
                return FLAGS.at(wx, y, wz)
            if floor < y <= hi:
                return "air"
        if amb:
            if y == G:
                return FLAGS.at(wx, y, wz)
            hi = min(90, top - 2)
            if G < y <= hi:
                if y == hi and ax and abs(t) in (3, 4):
                    return FINE                                   # a rib behind every pier
                return "air"
        if pen and L <= 29 and F < y <= F + 3:
            return "air"
        if (not ax) and abs(s2) <= 5 and L <= 31 and F <= y <= F + 4:
            return "packed_mud" if (y == F and pen and L <= 29) else DARK.at(wx, y, wz)
        if y == top:
            if i == I_PROM:
                return FLAGS.at(wx, y, wz)
            if box:
                return DRESS
            if i == I_WALK:
                return GREY
            if ax:
                return stair("sandstone" if abs(t) in (3, 4) else "smooth_sandstone", side)
            if i in (4, 6) and L == BOUNDS[i - 1][1] + 1:
                return slab("smooth_sandstone")
            return FINE
        return WALL if y >= F else "andesite"
    # ---- the outer wall
    if i <= I_WALL:
        if y < G:
            return None
        if y == G:
            return FLAGS.at(wx, y, wz)
        if y > TOP:
            return None
        if y in (C1, C2, TOP):
            return FINE
        if ax:
            pier, off = bay_of(side, t)
            face = m == 28                                        # the piers' plane; the bays stand one back
            if pier:
                if y == G + 1:
                    return GREY
                return EXT if y in (C1 - 1, C2 - 1, TOP - 1) else FINE
            if y < C1:
                s = arch_cell(y, off, G + 1, side, t)
                if s is not None:
                    return s if (s == "air" or not face) else "air"
                if face:
                    return "air"
                return WALL if y == C1 - 1 else EXT
            if y == C1 + 1:
                return EXT if not face else "air"
            if y < C2:
                if y == C2 - 1:
                    return WALL if not face else "air"
                s = arch_cell(y, off, C1 + 2, side, t)
                if s is not None:
                    if s == "air":
                        return "sandstone_wall" if (y == C1 + 2 and not face) else "air"
                    return s if not face else "air"
                return "air" if face else EXT
            if face:
                return "air"
            return WALL if y == TOP - 1 else EXT
        # a closed side: plain between the corner piers, a niche in its middle
        if abs(s2) <= 2 and L >= 39 and G + 1 < y <= G + 7 and not (y == G + 7 and abs(s2) == 2):
            return "air"
        if y == G + 1:
            return GREY
        if abs(s2) >= 13:
            return EXT if y in (C1 - 1, C2 - 1, TOP - 1) else FINE
        return WALL if y in (C1 - 1, C2 - 1, TOP - 1) else FINE
    # ---- the cornices
    if y in (C1, C2, TOP):
        return slab("smooth_sandstone", top=True)
    return None


# ------------------------------------------------------------------------------------------------ the Lists
def gate(u, v, y):
    """The gatehouse, inside its footprint (u from GU to GE, |v| <= GW)."""
    wx, wz = CX + u, CZ + v
    a = abs(v)
    side = "south" if v > 0 else "north"
    other = "north" if v > 0 else "south"
    edge = u == GU or u == GE or a == GW
    front = u <= GU + 1
    if y > GATE_TOP or y < F - 1:
        return None
    if y < G:
        return "andesite"
    if y == G:
        return FLAGS.at(wx, y, wz)
    # ---- the passage: the portal eight high in the front wall, the vault six high behind it
    if a <= 2:
        if front:
            hi = (90, 91, 92)[2 - a]
        elif u == GE:
            hi = 87
        else:
            hi = 88 if a == 2 else 90
        if y <= hi:
            return "air"
        if a > 0 and y == hi + 1 and (front or (a == 2 and u != GE)):
            return stair("smooth_sandstone", side, top=True)
        if front and y <= 94:
            return FINE
        if y <= 92 and u != GE:
            return FINE if (y == hi + 1 or u in RIBS) else WALL
    # ---- over the hall
    if y > C2:
        if u == GU and a <= 2 and 102 <= y <= 105:
            return "air"                                          # the tablet's recess
        if u == GU + 1 and a <= 2 and 102 <= y <= 105:
            return FINE
        if y == GATE_TOP:
            return FINE
        return EXT if edge else WALL
    if y == C2:
        return FINE
    # ---- the front wall, two thick
    if front:
        if a >= 7 or a == 3:
            return GREY if y == G + 1 else (FINE if y == C2 - 1 else EXT)
        if y <= C1:
            if u == GU and 4 <= a <= 6:                           # the niches
                if y == G + 1:
                    return GREY
                if y == G + 2:
                    return FINE
                if y <= 90 or (y == 91 and a == 5):
                    return "air"
                if y == 91:
                    return stair("smooth_sandstone", other if a == 4 else side, top=True)
            if y == C1:
                return FINE
            return GREY if y == G + 1 else (FINE if u == GU + 1 and 4 <= a <= 6 else EXT)
        if a <= 1 and (y <= 97 or (y == 98 and a == 0)) and y >= 94:
            return "air"
        if a == 1 and y == 98:
            return stair("smooth_sandstone", side, top=True)
        if a <= 2 and y <= 99:
            return FINE
        if a == 5 and 95 <= y <= 97:
            return "air"
        if 4 <= a <= 6 and y in (94, 98):
            return FINE
        return WALL if y == C2 - 1 else EXT
    # ---- the side walls
    if a == GW:
        if u in (-23, -22) and G < y <= G + 3:
            return "air"
        if u in (-26, -25) and 94 <= y <= 96:
            return "air"
        if y == C1:
            return FINE
        if y == C2 - 1:
            return WALL
        return GREY if y == G + 1 else EXT
    # ---- the arena face: the loggia over the rows
    if u == GE:
        if y < 93:
            return FINE if y == C1 else EXT
        if y == 93:
            return FINE
        if a <= 1 or 4 <= a <= 6:
            mid = a in (0, 5)
            if y == 94:
                return "sandstone_wall"
            if y <= 97 or (y == 98 and mid):
                return "air"
            if y == 98:
                low = (a == 1) or (a == 6)                        # the cell further from the middle line
                return stair("smooth_sandstone", side if low else other, top=True)
        return WALL if y == C2 - 1 else EXT
    # ---- the stair halls and the heralds' hall
    if y <= 92:
        if a == 3:
            if u in (-23, -22) and y <= G + 3:
                return "air"
            return FINE if u in RIBS else WALL
        if a <= 2:
            return WALL
    if a >= 4:
        if u <= -29:                                              # the landing
            if y < 89:
                return WALL
            return FLAGS.at(wx, y, wz) if y == 89 else "air"
        if a >= 6 and -28 <= u <= -24:                            # the first flight, rising west
            sy = G + 1 + (-24 - u)
            if y < sy:
                return WALL
            if y == sy:
                return stair("stone_brick", "west")
            if y < 93:
                return "air"
            if y == 93:
                return FLAGS.at(wx, y, wz)
            return "sandstone_wall" if (u == -28 and y == 94) else "air"
        if a <= 5 and -28 <= u <= -25:                            # the second flight, rising east
            sy = 90 + (u + 28)
            if y < sy:
                return WALL
            return stair("stone_brick", "east") if y == sy else "air"
        if y < 93:
            return "air"                                          # the lobby
    if y == 93:
        return FLAGS.at(wx, y, wz)
    if a == 3 and u <= -25:
        return WALL
    return "air"


def gate_trim(c):
    """What stands out from the gatehouse: pilasters, the balcony, the cornices, the roof."""
    front = GU - 1
    pil = (-GW, -GW + 1, -3, 3, GW - 1, GW)
    for v in pil:
        for y in range(G + 1, GATE_TOP + 1):
            s = GREY if y <= G + 2 else (EXT if y in (C1 - 1, C2 - 1, GATE_TOP - 1) else FINE)
            c.set(front, y, v, s)
    top = slab("smooth_sandstone", top=True)
    for v in range(-GW, GW + 1):
        if v in pil:
            continue
        for y in (C1, C2, GATE_TOP):
            if y == C1 and abs(v) <= 2:
                continue
            c.set(front, y, v, top)
    for u in range(GU, GE + 1):                                   # along the sides, where the ring leaves them free
        for v in (-GW - 1, GW + 1):
            c.set(u, GATE_TOP, v, top)
            if ring(u, v) > I_CORN:
                for y in (C1, C2):
                    c.set(u, y, v, top)
    for v in range(-GW - 1, GW + 2):                              # over the arena
        c.set(GE + 1, GATE_TOP, v, top)
        c.set(GE + 1, C2, v, top)
    for v in (-GW - 1, GW + 1):
        c.set(front, GATE_TOP, v, top)
    # the heralds' balcony between the inner pilasters
    for v in range(-2, 3):
        for u in (front, front - 1):
            c.set(u, 93, v, top)
        c.set(front - 1, 94, v, "sandstone_wall")
    for v in (-2, 2):
        c.set(front, 92, v, stair("smooth_sandstone", "east", top=True))
    # the roof: the Watch's own slate
    ridge = pyramid_roof(c, GU, -GW, GE, GW, GATE_TOP + 2, ROOF, overhang=1, steep=True)
    for v in (-2, 2):
        for y in range(ridge + 1, ridge + 7):
            c.set((GU + GE) // 2, y, v, "spruce_fence")
        kit.note(c, "pennant", (GU + GE) // 2, ridge + 6, v, face="west", kind="great")


# ------------------------------------------------------------------------------------------------ the whole
SIDES = {"east": (1, 0), "south": (0, 1), "west": (-1, 0), "north": (0, -1)}


def side_cell(side, m, t):
    du, dv = SIDES[side]
    return (du * m + (0 if du else t), dv * m + (0 if dv else t))


def cypresses(w, c, cells):
    """Slender dark trees: a pair before every closed side, a row along the forecourt."""
    import flora
    from noise import Rng
    lib = flora.Library()
    flora.prepare(w)
    rng = Rng(1811)
    pool = [t for t in lib.kinds.get("spruce", ()) if t.radius <= 2.0 and 13 <= t.height <= 17]
    for u, v in cells:
        if not pool:
            break
        c.set(u, G, v, "podzol")
        flora.stamp(w, rng.pick(pool), CX + u, G + 1, CZ + v, r=rng.int(0, 3))


def arena(w, g, log=print):
    c = Canvas(w, CX, 0, CZ)
    R = BOUNDS[I_CORN][0] + 1
    n = 0
    for v in range(-R, R + 1):
        for u in range(GU - 1, R + 1):
            gate_here = in_gate(u, v)
            if not gate_here and ring(u, v) > I_CORN:
                continue
            for y in range(F - 3, GATE_TOP + 1):
                s = gate(u, v, y) if gate_here else drum(u, v, y)
                if s is not None:
                    c.set(u, y, v, s)
                    n += 1
    gate_trim(c)
    # ---- a mast on every pier, a shield over every arch
    masts = 0
    trees = []
    for side in SIDES:
        for t in (-11, -4, 4, 11):
            if side == "west" and abs(t) <= GW + 1:
                continue
            u, v = side_cell(side, 28, t)
            for y in range(TOP + 1, TOP + 7):
                c.set(u, y, v, "spruce_fence")
            kit.note(c, "pennant", u, TOP + 6, v, face=side)
            masts += 1
        for t in (-7, 0, 7):
            if side == "west":
                continue
            u, v = side_cell(side, 28, t)
            kit.note(c, "shield", u, 104, v, face=side)
    for su in (-1, 1):                                             # the closed sides: a long banner on each half
        for sv in (-1, 1):
            for s2 in (-7, 7):
                au = (39 - s2) // 2
                av = 39 - au
                kit.note(c, "banner", su * au, 99, sv * av, face="east" if su > 0 else "west", kind="long")
            kit.note(c, "statue", su * 19, G + 2, sv * 19, face="east" if su > 0 else "west", kind="warden",
                     turn=45)
            for da in (-13, 13):
                a = math.radians(45 + da)
                trees.append((su * int(round(31.2 * math.cos(a))), sv * int(round(31.2 * math.sin(a)))))
    # ---- the Proctor's box: posts and the striped canopy
    for u, v in ((17, -4), (17, 4), (21, -4), (21, 4)):
        for y in range(POD + 3 + (1 if u == 17 else 0), 95):
            c.set(u, y, v, "sandstone_wall")
    for k in range(3):                                             # three courses of cloth, each one in
        for v in range(-5 + k, 6 - k):
            stripe = "red_wool" if (abs(v) + 1) // 2 % 2 == 0 else "white_wool"
            for u in range(16 + k, 23 - k):
                rim = v in (-5 + k, 5 - k) or u in (16 + k, 22 - k)
                if rim or k == 2:
                    c.set(u, 95 + k, v, stripe)
    for v in range(-5, 6, 2):
        c.set(16, 94, v, "red_wool")
    kit.note(c, "finial", 19, 98, 0)
    kit.note(c, "seat", 20, POD + 3, 0, face="west", kind="proctor")
    kit.note(c, "crest", 15, POD, 0, face="west")
    kit.lamp(c, 19, 94, 0, "hang")
    # ---- lamps
    lamps = 4
    for side in SIDES:
        for t in (-5, 5):                                          # on the podium, facing the sand
            u, v = side_cell(side, 16, t)
            kit.lamp(c, u, F + 4, v, "wall", back=side)
            lamps += 1
        for t in (-7, 7):                                          # in the ambulatory behind the side arches
            if side == "west" and abs(t) <= GW:
                continue
            u, v = side_cell(side, 24, t)
            kit.lamp(c, u, 89, v, "hang")
            lamps += 1
        if side != "west":                                         # at the gates, on the piers
            for t in (-3, 3):
                u, v = side_cell(side, 29, t)
                kit.lamp(c, u, G + 4, v, "wall", back=OPP[side])
                lamps += 1
    for su in (-1, 1):
        for sv in (-1, 1):
            kit.lamp(c, su * 16, 89, sv * 17, "hang")
            lamps += 1
    for v in (-3, 3):                                              # the portal
        kit.lamp(c, GU - 2, G + 4, v, "wall", back="east")
    kit.lamp(c, -27, 90, 0, "hang")
    kit.lamp(c, -25, 99, 0, "hang")
    for v in (-6, 6):
        kit.lamp(c, -23, G + 4, v, "hang")
    for v in (-5, 5):
        kit.note(c, "statue", GU, G + 3, v, face="west", kind="warden")
        kit.note(c, "banner", GU - 1, 106, v, face="west", kind="long")
    kit.note(c, "inscription", GU, 104, 0, face="west", text="THE WATCH PROVES ITS OWN")
    kit.note(c, "crest", GE + 1, 104, 0, face="east", kind="great")
    cypresses(w, c, trees)
    w.marks["colosseum_pad"] = [CX + 0.5, F + 1, CZ + 0.5]
    w.marks["colosseum_zone"] = [CX + 0.5, CZ + 0.5, ZONE]
    w.marks["colosseum_ring"] = [CX + 0.5, CZ + 0.5, RING, G + 1]
    w.marks["colosseum_gates"] = [[CX - 17, F + 1, CZ], [CX + 17, F + 1, CZ], [CX, F + 1, CZ - 17],
                                  [CX, F + 1, CZ + 17]]
    log("colosseum: %d cells, %d masts, %d lamps in the ring, sand y %d, crown y %d, gatehouse eaves y %d"
        % (n, masts, lamps, F, TOP, GATE_TOP + 1))


def apron(w, g, log=print):
    """The paving round the ring and the forecourt across the mine road."""
    c = Canvas(w, CX, 0, CZ)
    u1, v1, u2, v2 = COURT
    R = int(APRON) + 1
    n = 0
    for v in range(-R, R + 1):
        for u in range(u1 - 1, R + 1):
            d = math.hypot(u, v)
            court = u1 <= u <= u2 and v1 <= v <= v2
            i = ring(u, v)
            if not (court or d <= APRON) or i <= I_WALL or in_gate(u, v):
                continue
            wx, wz = CX + u, CZ + v
            if not g.land[wz - P.Z0, wx - P.X0]:
                continue
            for y in range(G + 1, G + 6):
                if not c.is_air(u, y, v):
                    c.set(u, y, v, "air")
            if court and abs(v) <= 2:
                s_ = GREY
            elif court and abs(v) == 3:
                s_ = BASE
            elif court and (v in (v1, v2) or u == u1):
                s_ = "stone_bricks"
            elif court and d > APRON:
                s_ = FLAGS.at(wx, G, wz)
            elif i <= I_CORN + 1:
                s_ = FLAGS.at(wx, G, wz)
            elif d > APRON - 1 and not court:
                s_ = "stone_bricks"
            else:
                s_ = APRONMIX.at(wx, G, wz)
            c.set(u, G, v, s_)
            n += 1
    # ---- the forecourt's people and furniture (props)
    kit.note(c, "stage", -35, G + 1, -12, name="arena_proctor", facing="west")
    kit.note(c, "stage", -35, G + 1, 12, name="sphere_proctor", facing="west")
    kit.note(c, "rollstand", -34, G + 1, -14, face="west")
    kit.note(c, "weaponrack", -34, G + 1, -16, face="west")         # all four clear of the set-back ring
    kit.note(c, "sphererack", -34, G + 1, 14, face="west")
    kit.note(c, "perch", -34, G + 1, 16, face="west")
    for v in (-11, 11):
        kit.note(c, "bench", u1 + 1, G + 1, v, face="east")
    for v in (-5, 5):                                              # the standards, where the road meets the axis
        c.set(u1 + 3, G + 1, v, GREY)
        for y in range(G + 2, G + 9):
            c.set(u1 + 3, y, v, "spruce_fence")
        kit.note(c, "pennant", u1 + 3, G + 8, v, face="west", kind="great")
    cypresses(w, c, [(u1 - 2, v) for v in (-13, -7, 7, 13)])
    for u, v in ((u1, v1), (u1, v2), (u2 - 2, v1), (u2 - 2, v2), (u1, -9), (u1, 9)):
        c.set(u, G + 1, v, GREY)
        c.set(u, G + 2, v, "andesite_wall")
        kit.lamp(c, u, G + 3, v, "post")
    w.marks["colosseum_spawn"] = [CX + u1 + 2.5, G + 1, CZ + 0.5, -90.0]
    w.marks["proctor_walk"] = [[CX - 35 + 0.5, G + 1, CZ - 12 + 0.5], [CX - 35 + 0.5, G + 1, CZ + 0.5],
                               [CX - 21 + 0.5, G + 1, CZ + 0.5], [CX - 17 + 0.5, F + 1, CZ + 0.5],
                               [CX - 2 + 0.5, F + 1, CZ + 0.5]]
    log("colosseum: %d cells of apron and forecourt, zone %.1f, set-back ring %.1f" % (n, ZONE, RING))


def build(w, g, log=print):
    x1, z1, x2, z2 = g.window
    if not (x1 <= CX - 50 and CX + 39 <= x2 and z1 <= CZ - 39 and CZ + 39 <= z2):
        return
    apron(w, g, log)
    arena(w, g, log)
