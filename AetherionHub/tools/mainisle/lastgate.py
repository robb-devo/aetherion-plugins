"""The Borderlands' far end: the Last Gate, the King's Reach and the King's Causeway.

The neck of land in the south-east is shut by the Last Gate: the same wall and the same gate as Vex's, built by the
same masons, but nobody held it. Its south tower lies in the road's ditch, the arch broke at the crown and only the
north half still reaches out over the road, with what is left of the portcullis hanging in it. The wall's ends went
over the rim with the ground they stood on.

Behind it the King's Road falls along the reach to the royal moorings: a paved quay round the tip, the great
bollards' footings with their chains cut and hanging, two jetties broken off over the void. From the tip the King's
Causeway crosses to the Veil Quay: five arches on four skerries (rocks that float there; the builders used what the
sky gave them). One crown fell and was patched in timber by whoever keeps the crossing now; they also keep its lamps
lit, the only ones on this side of the wall.

The causeway ends on the islet's own landing. The islet is not ours to change: the only cells written inside its box
are the deck's last row (x = P.CAUSEWAY[1]), and export.py writes them only where the islet has air.
"""
import math

import numpy as np

import border
import kit
import land
import plan as P
import rockwork
from border import FOOT, MAIN, OLD, WALK, RUBBLE, PAVE, PARAPET, SOFT, T_HALF, H, is_land, stone, stone_at
from build import Canvas, Mix, stair, slab
from noise import Rng, hash01, value

LX, LZ = P.LAST_GATE
GY = 68                                           # the ground block in the gate (plate "last_gate")
CX = LX - 1                                       # the gate's and its towers' middle line
DECK = P.VEIL_QUAY_LANDING[1]                     # the causeway's deck block: the islet's landing
PIERS = (501, 515, 530, 544)                      # the west face of each pier, three thick
BAYS = ((490, 500), (504, 514), (518, 529), (533, 543), (547, 556))
PATCH = (521, 526)                                # the third bay's crown, in timber
SPRING, ARCH = 43, 3.7
SKERRY_TOP = (37, 35, 38, 36)
TIP = (474, 318)                                  # the middle of the moorings

DECKMIX = Mix([("stone_bricks", 3.4), ("andesite", 3), ("cobblestone", 2), ("polished_andesite", 1.1),
               ("cracked_stone_bricks", 0.9), ("mossy_cobblestone", 0.6)], scale=2.4, seed=1701)
QUAY = Mix([("andesite", 3.4), ("stone_bricks", 2.6), ("cobblestone", 2.2), ("mossy_cobblestone", 1.0),
            ("cracked_stone_bricks", 0.9), ("gravel", 0.6)], scale=2.6, seed=1703)
TOPS = ("cobblestone_slab", "andesite_slab", "stone_brick_slab", "mossy_cobblestone_slab", "cobblestone",
        "cobbled_deepslate_slab")

rockwork.TONES.setdefault("skerry", dict(
    bands=["cobbled_deepslate", "tuff", "tuff", "andesite", "tuff", "cobbled_deepslate", "andesite", "andesite",
           "tuff"],
    cap=["andesite", "tuff", "moss_block", "coarse_dirt"], foot=["cobbled_deepslate", "smooth_basalt", "tuff"]))


# ------------------------------------------------------------------------------------------------ ground
def plan(g):
    XI, ZI = land.XI, land.ZI
    gate = (XI >= LX - 12) & (XI <= LX + 14) & (np.abs(ZI - LZ) <= 20) & g.land
    g.use[gate & (g.use == land.FREE)] = land.SITE
    quay = (XI >= 458) & (ZI >= 296) & g.land
    g.use[quay & (g.use == land.FREE)] = land.SITE


def _free(w, g, x, z):
    """Open ground that is neither road nor built on."""
    if not is_land(g, x, z) or border._roadcell(g, x, z):
        return False
    gy = H(g, x, z)
    return w.name(x, gy + 1, z) in SOFT


def rubble_fan(w, g, cx, cz, reach, height, seed, squash=(1.0, 1.0)):
    """What fell: a mound that thins out from (cx, cz), never on the road, with broken stones on its skin."""
    n = 0
    for x in range(int(cx - reach - 1), int(cx + reach + 2)):
        for z in range(int(cz - reach - 1), int(cz + reach + 2)):
            if not _free(w, g, x, z):
                continue
            d = math.hypot((x - cx) / squash[0], (z - cz) / squash[1])
            if d > reach:
                continue
            h = height * (1 - d / reach) ** 1.25 + (value(x, z, 2.4, seed) - 0.5) * 1.5
            k = int(round(h))
            gy = H(g, x, z)
            for yy in range(gy + 1, gy + 1 + k):
                w.set(x, yy, z, RUBBLE.at(x, yy, z) if hash01(x, yy, z, seed + 1) > 0.22 else OLD.at(x, yy, z))
                n += 1
            r = hash01(x, 2, z, seed + 2)
            if k >= 0 and h > -0.4 and r < 0.42 and w.name(x, gy + 1 + max(k, 0), z) in SOFT:
                name = TOPS[int(r * 97) % len(TOPS)]
                w.set(x, gy + 1 + max(k, 0), z, name + "[type=bottom]" if name.endswith("_slab") else name)
    return n


# ------------------------------------------------------------------------------------------------ the Last Gate
def _gate_cut(x, z):
    """How high the gate's masonry still stands over a cell: the north half to the broken crown, the south a stump."""
    n = float(value(x * 0.8 + 1.3, z * 0.8 - 2.1, 2.6, 1711))
    if abs(z - LZ) <= 2:                                              # over the road: the arch to its keystone
        return GY + 7.6 - 0.9 * (z - LZ) + (0.9 if z < LZ else 0.0) * n
    north = GY + 11.4 - 1.0 * (z - (LZ - 4)) + (n - 0.5) * 1.2
    return max(north, GY + 1.4 + 3.0 * float(value(x + 9.1, z - 4.2, 2.2, 1713)))


def gate(w, g, wy):
    c = Canvas(w, 0, 0, 0)
    x1, x2, z1, z2 = CX - 3, CX + 3, LZ - 4, LZ + 4
    top = wy + 5
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            dz = z - LZ
            w.set(x, GY, z, PAVE.at(x, GY, z) if abs(dz) <= 2 else FOOT.at(x, GY, z))
            lim = _gate_cut(x, z)
            for yy in range(GY + 1, top + 1):
                if yy > lim:
                    break
                room = wy < yy < top and x1 < x < x2 and z1 < z < z2
                if border._arch_open(dz, yy - GY) or room:
                    w.set(x, yy, z, "air")
                elif yy == wy and x1 < x < x2 and z1 < z < z2:
                    w.set(x, yy, z, WALK.at(x, yy, z))
                else:
                    stone(w, x, yy, z, GY, top, 1.0)
            # the vault's haunches, where the vault is still there
            if abs(dz) == 2 and GY + 6 <= lim:
                w.set(x, GY + 5, z, stair("stone_brick", "north" if dz < 0 else "south", top=True))
            if abs(dz) == 1 and GY + 7 <= lim:
                w.set(x, GY + 6, z, stair("stone_brick", "north" if dz < 0 else "south", top=True))
    for x in (x1, x2):                                             # the arch's dressed ring, as far as it stands
        for dz, h in [(-3, k) for k in range(1, 7)] + [(3, k) for k in range(1, 7)] + \
                     [(-2, 6), (2, 6), (-2, 7), (-1, 7), (0, 7), (1, 7), (2, 7)]:
            if GY + h <= _gate_cut(x, LZ + dz):
                w.set(x, GY + h, LZ + dz, "chiseled_stone_bricks" if (dz, h) == (0, 7)
                      else "polished_andesite" if (dz + h) % 2 == 0 else "stone_bricks")
    # what is left of the portcullis hangs in the north half
    if w.name(x1 + 1, GY + 6, LZ - 1) != "air":
        w.set(x1 + 1, GY + 5, LZ - 1, "iron_bars")
        w.set(x1 + 1, GY + 4, LZ - 1, "iron_bars")
    if w.name(x1 + 1, GY + 5, LZ - 2) != "air":
        w.set(x1 + 1, GY + 4, LZ - 2, "iron_bars")
    # the south half's dressed stones lie where they fell, off the road (the keystone still hangs)
    for (x, z, name) in ((x2 + 4, LZ + 4, "polished_andesite"), (x2 + 3, LZ + 5, "polished_andesite"),
                         (x2 + 6, LZ + 3, "stone_bricks"), (x2 + 5, LZ + 6, "polished_andesite"),
                         (x1 - 3, LZ + 4, "stone_bricks"), (x1 - 4, LZ + 5, "polished_andesite")):
        if _free(w, g, x, z):
            gy = H(g, x, z)
            w.set(x, gy + 1, z, name)
    # rubble along the passage's south side: the road keeps four clear cells
    for x in range(x1, x2 + 1):
        if hash01(x, 3, LZ, 1715) < 0.5:
            w.set(x, GY + 1, LZ + 2, RUBBLE.at(x, GY + 1, LZ + 2) if hash01(x, 4, LZ, 1715) < 0.4
                  else "cobblestone_slab[type=bottom]")
    kit.note(c, "deadlamp", x1 - 1, GY + 1, LZ - 4)
    kit.note(c, "crest", x1, GY + 7, LZ - 2, face="west", text="king", broken=True)
    w.marks["last_gate"] = [CX + 0.5, GY + 1, LZ + 0.5]


def ruin_wing(w, g, r):
    """The wall's two stubs between the towers and the rim: lower towards the rim, where the ground went."""
    for t in r.ts():
        if r.blocked(t):
            continue
        end = min(t - r.a, r.b - t)
        for o in range(-3, 5):
            x, z = r.at(t, o)
            if not is_land(g, x, z):
                continue
            gy = H(g, x, z)
            lim = gy + 2.2 + end * 1.5 + 3.2 * float(value(x * 0.9 + 4, z * 0.9 - 1, 2.8, 1721))
            for yy in range(int(lim) + 1, r.wy[t] + 6):
                if w.name(x, yy, z) != "air":
                    w.set(x, yy, z, "air")


def last_gate(w, g, log=print):
    _, _, lastw = border.runs(g)
    wy = lastw.profile(g)[LZ]
    n = border.curtain(w, g, lastw, (P.VEX_GATE[0], P.WALL_Z), log)
    ruin_wing(w, g, lastw)
    # the north tower: it stands to its upper room, broken open towards the gate
    zn = LZ - 9

    def cut_n(x, z):
        return wy + 5.2 + 5.0 * float(value(x * 0.9 + 3, z * 0.9 - 2, 3.1, 1722)) + 0.55 * ((zn + T_HALF) - z) \
            - 0.25 * (x - (CX - T_HALF))
    border.tower(w, g, CX, zn, wy, "broken", doors=("north", "south"), rooms=2, age=1.0, seed=71, cut=cut_n)
    # the south tower: a stump that still reaches the wall-walk in its far corner; the rest lies in a fan to the east
    zs = LZ + 9

    def cut(x, z):
        return GY + 1.8 + 3.4 * float(value(x * 0.9 + 3, z * 0.9 - 2, 3.0, 1723)) + 0.55 * (z - (zs - T_HALF)) \
            + 0.3 * ((CX - T_HALF) - x + 8)
    border.tower(w, g, CX, zs, wy, "broken", doors=(), rooms=1, age=1.0, seed=72, cut=cut)
    gate(w, g, wy)
    m = rubble_fan(w, g, CX + 7, zs - 1, 10.5, 4.2, 1725, squash=(1.25, 0.9))
    m += rubble_fan(w, g, CX - 6, zs + 1, 6.0, 2.2, 1727)
    m += rubble_fan(w, g, CX + 5, LZ - 9, 5.5, 1.8, 1729)
    log("last gate: %d blocks of curtain, two towers, %d of rubble, wall-walk y %d" % (n, m, wy))


# ------------------------------------------------------------------------------------------------ the moorings
def _rim(g, x, z):
    return float(g.ed[z - P.Z0, x - P.X0])


def pad(w, g, c, x, z, seed, chain=True):
    """A great bollard's footing in the quay (the bollard is a prop) and its cut chain over the rim."""
    gy = H(g, x, z)
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            if is_land(g, x + dx, z + dz) and not border._roadcell(g, x + dx, z + dz):
                w.set(x + dx, H(g, x + dx, z + dz), z + dz, "polished_andesite" if (dx or dz) else "chiseled_stone_bricks")
    kit.note(c, "bollard", x, gy + 1, z, kind="great", cut=True)
    if not chain:
        return
    # the nearest way off the land
    best = None
    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        k = 1
        while k < 7 and is_land(g, x + dx * k, z + dz * k):
            k += 1
        if k < 7 and (best is None or k < best[0]):
            best = (k, dx, dz)
    if best is None:
        return
    k, dx, dz = best
    ex, ez = x + dx * k, z + dz * k                                  # the first cell over the void
    px, pz = x + dx * (k - 1), z + dz * (k - 1)                      # a link on the kerb, then the fall
    py = H(g, px, pz) + 1
    if k >= 3 and w.name(px, py, pz) == "air":
        w.set(px, py, pz, "chain[axis=%s]" % ("x" if dx else "z"))
    drop = 2 + int(hash01(x, 5, z, seed) * 5)
    for i in range(drop):
        if w.inside(ex, gy - i, ez) and w.name(ex, gy - i, ez) == "air":
            w.set(ex, gy - i, ez, "chain[axis=y]")


def jetty(w, g, c, x0, toward, length, seed):
    """A stone jetty three wide, run out from the rim and broken off: its deck is the quay's."""
    z = TIP[1]
    while is_land(g, x0 + 1, z + toward):
        z += toward
    gy = H(g, x0 + 1, z)
    n = 0
    for i in range(-2, length + 1):
        zz = z + toward * i
        for k in range(3):
            x = x0 + k
            broke = i - (length - 3) - 2.4 * hash01(x, 6, 0, seed)
            if broke > 0:
                continue
            if i <= 0 and is_land(g, x, zz):
                w.set(x, H(g, x, zz), zz, QUAY.at(x, gy, zz))
                continue
            w.set(x, gy, zz, QUAY.at(x, gy, zz) if k == 1 else MAIN.at(x, gy, zz))
            thick = 3 if i < length * 0.35 else 2 if i < length * 0.7 else 1
            for dy in range(1, thick):
                stone(w, x, gy - dy, zz, gy - 6, gy, 0.8)
            n += thick
        # the corbel under each change of thickness
        for k in range(3):
            x = x0 + k
            for dy in (1, 2):
                if w.name(x, gy - dy, zz) == "air" and w.name(x, gy - dy, zz - toward) not in ("air",) \
                        and not is_land(g, x, zz):
                    if "stairs" not in w.name(x, gy - dy, zz - toward) and "chain" not in w.name(x, gy - dy, zz - toward):
                        w.set(x, gy - dy, zz, stair("stone_brick", "north" if toward > 0 else "south", top=True))
                        break
    bz = z + toward * (length - 5)
    w.set(x0 + 1, gy, bz, "chiseled_stone_bricks")
    kit.note(c, "bollard", x0 + 1, gy + 1, bz, kind="great", cut=True)
    for i in range(3 + int(hash01(x0, 7, 0, seed) * 3)):
        if w.name(x0 - 1, gy - i, bz) == "air":
            w.set(x0 - 1, gy - i, bz, "chain[axis=y]")
    return n


def moorings(w, g, log=print):
    c = Canvas(w, 0, 0, 0)
    x1, z1, x2, z2 = g.window
    # the quay: a paved band round the tip, worn through in places
    n = 0
    cand = []
    for x in range(max(458, x1), min(492, x2) + 1):
        for z in range(max(296, z1), min(334, z2) + 1):
            if not _free(w, g, x, z):
                continue
            ed = _rim(g, x, z)
            wear = float(value(x, z, 5.0, 1731))
            if ed < 3.4 + (wear - 0.5) * 2.2 and x >= 462 + (wear - 0.5) * 6:
                gy = H(g, x, z)
                w.set(x, gy, z, "polished_andesite" if ed < 1.5 and wear > 0.3 else QUAY.at(x, gy, z))
                n += 1
            if 2.0 <= ed < 3.0 and x >= 464 and not (x > 478 and abs(z - P.CAUSEWAY[2]) < 9):
                cand.append((math.atan2(z - TIP[1], x - TIP[0]), x, z))
    cand.sort()
    pads = []
    for _, x, z in cand:
        if all(math.hypot(x - px, z - pz) >= 9.5 for px, pz in pads) and not border._roadcell(g, x, z, 2):
            pads.append((x, z))
    for i, (x, z) in enumerate(pads):
        pad(w, g, c, x, z, 1733 + i)
    j = jetty(w, g, c, 470, -1, 11, 1741) + jetty(w, g, c, 465, 1, 8, 1743)
    w.marks["moorings"] = [TIP[0] + 0.5, H(g, *TIP) + 1, TIP[1] + 0.5]
    log("moorings: %d cells of quay, %d bollard footings, two jetties (%d blocks)" % (n, len(pads), j))


# ------------------------------------------------------------------------------------------------ the causeway
def _soffit(x):
    """The highest open cell under the causeway at x (None inside a pier or an abutment)."""
    for a, b in BAYS:
        if a <= x <= b:
            mid, half = (a + b) / 2.0, (b - a + 1) / 2.0 + 0.3
            return int(math.floor(SPRING + ARCH * math.sqrt(max(0.0, 1 - ((x - mid) / half) ** 2))))
    return None


def skerry(w, x, top, z, seed, size=1.0):
    parts = [(0, -3.2, 0, 5.0 * size, 3.4, 7.2 * size), (0.4, -8.2, 0.5, 3.4 * size, 4.8, 4.5 * size),
             (-0.3, -14.0, -0.4, 1.9 * size, 5.2, 2.2 * size)]
    return rockwork.rock(w, x, top, z, parts, seed, "skerry", rough=0.6, soft=("air",))


def causeway(w, g, log=print):
    c = Canvas(w, 0, 0, 0)
    xa, xb, cz = P.CAUSEWAY
    za, zb = cz - 3, cz + 3                                          # the kerbs' lines; the deck lies between
    if not (g.window[0] <= xa - 6 and xb <= g.window[2] and g.window[1] <= za - 8 and zb + 8 <= g.window[3]):
        return
    # the skerries and the rock under the tip's abutment
    for i, px in enumerate(PIERS):
        skerry(w, px + 1, SKERRY_TOP[i], cz + (1, -1, 0, 1)[i], 1751 + i, (1.0, 0.9, 1.12, 0.95)[i])
    rockwork.rock(w, xa - 3, 43, cz, [(0, -2.5, 0, 5.5, 4.5, 8.0), (-2, -8, 0.5, 3.6, 4.5, 4.6)], 1759, "skerry",
                  rough=0.6, soft=("air",))
    blocks = 0
    # the abutment in the tip
    for x in range(xa - 2, xa + 1):
        for z in range(za - 1, zb + 2):
            for yy in range(SPRING - 4, DECK):
                if w.name(x, yy, z) == "air" or (x == xa and abs(z - cz) <= 4):
                    w.set(x, yy, z, stone_at(x, yy, z, SPRING - 6, DECK, 0.6))
    # piers: a shaft with a battered foot, a sloped buttress on both faces
    for i, px in enumerate(PIERS):
        foot = SKERRY_TOP[i] - 2
        for x in range(px - 1, px + 4):
            for z in range(za - 1, zb + 2):
                inner = px <= x <= px + 2
                edge = z in (za - 1, zb + 1)
                hi = (DECK - 1 if not edge else DECK - 2) if inner else foot + 3
                for yy in range(foot, hi + 1):
                    w.set(x, yy, z, "polished_andesite" if yy == SPRING and inner
                          else stone_at(x, yy, z, foot, DECK, 0.6))
                    blocks += 1
                if not inner:
                    w.set(x, foot + 4, z, stair("stone_brick", "east" if x < px else "west"))
                elif edge:
                    w.set(x, DECK - 1, z, stair("stone_brick", "south" if z < cz else "north"))
    # the arches: spandrels from the soffit to the deck, a dressed ring on both faces
    for x in range(xa + 1, xb + 1):
        s = _soffit(x)
        timber = PATCH[0] <= x <= PATCH[1]
        if s is None:
            continue
        for z in range(za, zb + 1):
            face = z in (za, zb)
            for yy in range(s + 1, DECK):
                if timber:
                    continue
                if yy == s + 1:
                    name = ("polished_andesite" if x % 2 else "stone_bricks") if face else MAIN.at(x, yy, z)
                else:
                    name = stone_at(x, yy, z, SPRING - 6, DECK, 0.6)
                w.set(x, yy, z, name)
                blocks += 1
            # the curve's steps
            for side, facing in ((-1, "west"), (1, "east")):
                t = _soffit(x + side)
                if t is None:
                    t = s - 1 if s > SPRING + 1 else s
                if t < s and not timber and not (PATCH[0] <= x + side <= PATCH[1]):
                    w.set(x, s, z, stair("stone_brick", facing, top=True))
    # the deck, its kerbs and parapets, the cornice under them
    for x in range(xa + 1, xb + 1):
        timber = PATCH[0] <= x <= PATCH[1]
        on_pier = any(px <= x <= px + 2 for px in PIERS)
        for z in range(za, zb + 1):
            face = z in (za, zb)
            if timber:
                if face:
                    w.set(x, DECK, z, "dark_oak_log[axis=x]")
                    w.set(x, DECK + 1, z, "dark_oak_fence")
                else:
                    w.set(x, DECK, z, "dark_oak_planks" if hash01(x, 8, z, 1761) < 0.22 else "spruce_planks")
                    if z in (za + 1, cz, zb - 1):
                        w.set(x, DECK - 1, z, "dark_oak_log[axis=x]")
                continue
            if not face:
                w.set(x, DECK, z, DECKMIX.at(x, DECK, z))
                continue
            w.set(x, DECK, z, OLD.at(x, DECK, z) if hash01(x, 9, z, 1763) < 0.4 else MAIN.at(x, DECK, z))
            gap = value(x * 0.7, z * 3.1, 2.2, 1765) > 0.78 and not on_pier and x < xb - 2 and x > xa + 3
            if not gap:
                w.set(x, DECK + 1, z, PARAPET[int(hash01(x, 10, z, 1767) * 2.6) % 4])
            if not on_pier and w.name(x, DECK - 1, z + (-1 if z == za else 1)) == "air":
                w.set(x, DECK - 1, z + (-1 if z == za else 1),
                      stair("stone_brick", "south" if z == za else "north", top=True))
    # the timber patch: the beams under the planks bear on the stone at both ends
    for x in (PATCH[0] - 1, PATCH[1] + 1):
        for z in (za + 1, cz, zb - 1):
            w.set(x, DECK - 1, z, "dark_oak_log[axis=x]")
    # the last row lies on the islet's own ledge
    for z in range(za, zb + 1):
        for yy in range(DECK - 3, DECK):
            w.set(xb, yy, z, stone_at(xb, yy, z, SPRING - 6, DECK, 0.6))
    for x in (PATCH[0], PATCH[1]):
        for z in (za, zb):
            w.set(x, DECK + 2, z, "dark_oak_fence")
    # a pedestal and a lamp over every pier, on both sides
    for px in PIERS:
        for z in (za, zb):
            w.set(px + 1, DECK + 1, z, "stone_bricks")
            w.set(px + 1, DECK + 2, z, slab("stone_brick"))
            kit.lamp(c, px + 1, DECK + 3, z, "post")
    # the head of the causeway on the tip: two pylons, a lamp on each inner face
    for z0, back in ((za - 2, "north"), (zb + 1, "south")):
        px = xa - 3
        for x in range(px - 1, px + 3):
            for z in range(z0 - 1, z0 + 3):
                core = px <= x <= px + 1 and z0 <= z <= z0 + 1
                corner = x in (px - 1, px + 2) and z in (z0 - 1, z0 + 2)
                face = "east" if x < px else "west" if x > px + 1 else "south" if z < z0 else "north"
                if core:
                    gy = H(g, x, z) if is_land(g, x, z) else DECK
                    for yy in range(gy - 1, DECK + 9):
                        rel = yy - DECK
                        w.set(x, yy, z, FOOT.at(x, yy, z) if rel <= 0 else "polished_andesite" if rel in (1, 8)
                              else "chiseled_stone_bricks" if rel == 6 else MAIN.at(x, yy, z))
                    w.set(x, DECK + 9, z, slab("stone_brick"))
                    continue
                on_road = border._roadcell(g, x, z) if is_land(g, x, z) else False
                if not on_road and not corner:                        # a splayed foot, a cornice under the cap
                    if is_land(g, x, z) and w.name(x, H(g, x, z) + 1, z) in SOFT:
                        w.set(x, H(g, x, z) + 1, z, stair("stone_brick", face))
                if not corner:
                    w.set(x, DECK + 8, z, stair("stone_brick", face, top=True))
                else:
                    w.set(x, DECK + 8, z, slab("stone_brick", top=True))
        kit.lamp(c, px, DECK + 10, z0, "post")
        zf = z0 + 3 if back == "north" else z0 - 2
        kit.lamp(c, px + 1, DECK + 5, zf, "wall", back=back)
    w.marks["causeway_west"] = [xa + 0.5, DECK + 1, cz + 0.5]
    w.marks["causeway_east"] = [xb + 0.5, DECK + 1, cz + 0.5]
    w.marks["causeway_stitch"] = [xb, cz - 3, xb, cz + 3]
    log("causeway: %d blocks, deck y %d from x %d to %d, piers at %s, timber patch x %d..%d"
        % (blocks, DECK, xa, xb, list(PIERS), PATCH[0], PATCH[1]))


def build(w, g, log=print):
    x1, z1, x2, z2 = g.window
    if x1 <= LX - 14 and LX + 16 <= x2 and z1 <= LZ - 24 and LZ + 24 <= z2:
        last_gate(w, g, log)
    if x1 <= 456 and 492 <= x2 and z1 <= 294 and z2 >= 334:
        moorings(w, g, log)
    causeway(w, g, log)
