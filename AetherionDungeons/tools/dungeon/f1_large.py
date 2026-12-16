"""Floor 1, the Warden's Prison: the large rooms, the Warden's hall and the boss arena. The floor's story and look: floor1.py."""
import math

import numpy as np

from scipy import ndimage

import core
import kit
from kit import F1, stair, slab

ROOMS = {}


def room(fn):
    ROOMS[fn.__name__] = fn
    return fn


# ------------------------------------------------------------------------------------------------ helpers
SIDE_VEC = {"north": (0, -1), "south": (0, 1), "west": (-1, 0), "east": (1, 0)}


def polar(r, cx, cz):
    """(distance, angle in degrees 0..360, 0 = east, 90 = south) of every cell from a centre."""
    return np.hypot(r.X - cx, r.Z - cz), np.degrees(np.arctan2(r.Z - cz, r.X - cx)) % 360.0


def near(ang, a, half):
    return np.abs((ang - a + 180.0) % 360.0 - 180.0) < half


def side_of(a):
    """The wall side a thing at angle `a` from the centre has behind it."""
    a %= 360.0
    return ("east", "south", "west", "north")[int(((a + 45.0) % 360.0) // 90.0)]


def to_wall(r, x, y, z, side, reach=12):
    """Walks from a cell towards a side until the next cell is masonry: the cell a wall prop hangs in."""
    dx, dz = SIDE_VEC[side]
    for _ in range(reach):
        if not r.is_air(x + dx, y, z + dz):
            return x, z
        x, z = x + dx, z + dz
    return x, z


def wall_lamp(r, x, y, z, side, level=11, scale=1.2, name="dgn_lamp_wall", dy=0.2):
    """A bracket lamp on the first wall met from (x, y, z) towards `side`. Skips a spot that is no free cell."""
    x, z = to_wall(r, x, y, z, side)
    if r.name(x, y, z) != "air" or r.is_air(x + SIDE_VEC[side][0], y, z + SIDE_VEC[side][1]):
        return None
    return r.on_wall(name, x, y, z, side, scale=scale, level=level, dy=dy)


def hang_lamp(r, name, x, z, flame_y, scale=1.0, level=15):
    """A lamp on a chain from the vault, hung so that its light block lies in cell (x, flame_y, z): lamps of one
    row all burn at one height, whatever the vault does above them."""
    meta = core.props_meta()[name]
    lo, hi = core.model_box(name)
    k = (hi - meta["lights"][0][1]) / 16.0 * scale
    top = int(math.ceil(flame_y + k - 1e-6))
    roof = r.roof(x, z, flame_y)
    for y in range(top, roof):
        r.set(x, y, z, "chain[axis=y,waterlogged=false]")
    return r.hang(name, x + 0.5, top, z + 0.5, scale=scale, level=level)


def free(r, x, y, z):
    return r.name(int(math.floor(x)), int(math.floor(y)), int(math.floor(z))) == "air"


def put_prop(r, name, x, y, z, yaw=0.0, scale=1.0, **extra):
    """A standing prop at a point, only where its cell is free."""
    if free(r, x, y, z) and not free(r, x, y - 1, z):
        return r.prop(name, x, y, z, yaw, scale, **extra)
    return None


def column(r, x, z, y1, y2, shaft="deepslate_bricks", foot="polished_deepslate", head="polished_deepslate"):
    for y in range(y1, y2 + 1):
        r.set(x, y, z, foot if y == y1 else (head if y == y2 else
                                             (shaft if core.hash01(x, y, z, r.seed) > 0.14 else "cracked_" + shaft)))


def cell_dress(r, x, y, z, yaw, kind):
    """What one cell holds, round the point (x, z): five kinds, as in Cell Block D."""
    a = math.radians(yaw)
    fx, fz = -math.sin(a), math.cos(a)                       # the way the cell looks out
    sx, sz = math.cos(a), math.sin(a)                        # along its back wall
    if kind in (0, 1, 3):
        put_prop(r, "dgn_bunk" if kind != 1 else "dgn_bunk_torn", x - fx * 0.9, y, z - fz * 0.9, yaw)
    if kind in (0, 2, 4):
        put_prop(r, "dgn_straw", x + sx * 1.2 + fx * 0.3, y, z + sz * 1.2 + fz * 0.3, yaw + 40.0 * kind, 1.1)
    if kind in (0, 3):
        put_prop(r, "dgn_bucket", x - sx * 1.3 + fx * 0.8, y, z - sz * 1.3 + fz * 0.8, 30.0 * kind, 0.9)
    if kind == 2:
        put_prop(r, "dgn_skeleton", x - fx * 1.0, y, z - fz * 1.0, yaw)
    if kind == 4:
        put_prop(r, "dgn_bones", x - sx * 0.8, y, z - sz * 0.8, yaw + 60.0)
    if kind == 1:
        put_prop(r, "dgn_stool", x + sx * 1.0 + fx * 0.6, y, z + sz * 1.0 + fz * 0.6, 20.0, 0.95)


# ---------------------------------------------------------------------------------------------------- LARGE
@room
def f1_panopticon():
    """Panopticon: a round hall under a ribbed dome, two tiers of cells in its wall, a gallery on piers before the
    upper tier, and in the middle the watch tower with its beacon: one turnkey up there saw into every cell.
    The last night the watch drew up the bridges' barricades and held the tower. Nobody relieved them."""
    r = core.Room("f1_panopticon", 41, 20, depth=2, cls="LARGE", title="Panopticon")
    T, c = F1, 20
    X, Y, Z = r.X, r.Y, r.Z
    rr, ang = polar(r, c, c)
    r.carve(kit.dome(r, c, c, 14.5, spring=11, rise=6))
    forced_low, forced_up = (30, 240, 300), (120, 330)
    for a in range(0, 360, 30):
        sector, front = near(ang, a, 10.5), near(ang, a, 6.5)
        if a % 90:
            r.carve(sector & (rr >= 15.9) & (rr < 18.9) & (Y >= 1) & (Y <= 3))
            r.carve(front & (rr >= 14.5) & (rr < 15.9) & (Y >= 1) & (Y <= 3))
        r.carve(sector & (rr >= 15.9) & (rr < 18.9) & (Y >= 6) & (Y <= 8))
        r.carve(front & (rr >= 14.5) & (rr < 15.9) & (Y >= 6) & (Y <= 8))
    for side in core.SIDES:
        r.door(side, deep=6)
    floor, wall, ceil = r.line(T)
    kit.frame(r, T)
    hallwall = wall & (rr < 16.4)
    kit.dado(r, T, hallwall, 1, 2)
    kit.band(r, hallwall, 5, T["band"])
    kit.band(r, hallwall, 9, T["band"])
    kit.band(r, wall & (rr < 15.6), 11, T["trim"])
    # the dome: twelve ribs to a ring round the eye
    for a in range(15, 360, 30):
        d = np.radians(ang - a)
        kit.paint(r, ceil & (Y >= 11) & (np.abs(np.sin(d)) * rr < 0.75) & (np.cos(d) > 0), T["rib"])
    kit.paint(r, ceil & (rr < 3.2), T["rib"])
    kit.paint(r, ceil & (rr < 1.6), T["cap"])
    # the floor: rings of paving round the tower, a dark kerb under the gallery's edge
    kit.paint(r, floor & (Y == 0) & (rr < 10.5), T["aisle"], 4.0)
    kit.paint(r, floor & (Y == 0) & (rr >= 10.5) & (rr < 11.6), T["trim"])
    kit.paint(r, floor & (Y == 0) & (rr >= 5.4) & (rr < 6.4), T["trim"])
    kit.damp(r, T, floor, wall, [(9, 28, 3.5), (31, 11, 3.0), (27, 33, 2.5)])
    # --- the gallery before the upper tier: a ring on twelve piers, a rail on its edge
    ring = r.air & (Y == 5) & (rr >= 10.6) & (rr < 14.5)
    r.put(ring & (rr >= 12.0), slab("polished_tuff", top=True))
    r.put(ring & (rr < 12.0), "polished_deepslate")
    bridge_gap = (np.abs(X - c) <= 1)
    rail = r.air & (Y == 6) & (rr >= 10.6) & (rr < 12.0) & ~bridge_gap
    r.put(rail, "iron_bars")
    for a in range(15, 360, 30):
        px, pz = int(round(c + 11.3 * math.cos(math.radians(a)))), int(round(c + 11.3 * math.sin(math.radians(a))))
        column(r, px, pz, 1, 4)
        r.set(px, 5, pz, "polished_deepslate")
    # --- the grilles: a thick ring of bars before every cell; five were forced
    for a in range(0, 360, 30):
        front = near(ang, a, 6.5) & (rr >= 14.5) & (rr < 15.9)
        if a % 90 and a not in forced_low:
            r.put(front & r.air & (Y >= 1) & (Y <= 3), "iron_bars")
        if a not in forced_up:
            r.put(front & r.air & (Y >= 6) & (Y <= 8), "iron_bars")
    for a in forced_low:                                         # what is left of a forced grille: its top course
        r.put(near(ang, a, 6.5) & (rr >= 14.5) & (rr < 15.9) & r.air & (Y == 3) & near(ang, a + 4, 3.0), "iron_bars")
    # --- the watch tower: a drum of seven by seven, two flights against it, a parapet, the beacon
    for y in range(1, 6):
        for z in range(17, 24):
            for x in range(17, 24):
                corner = (x in (17, 23)) and (z in (17, 23))
                edge = x in (17, 23) or z in (17, 23)
                if y == 5:
                    block = "polished_deepslate" if edge else "deepslate_tiles"
                elif corner:
                    block = "polished_deepslate"
                elif edge and y in (1, 2):
                    block = "deepslate_bricks"
                elif edge:
                    block = "tuff_bricks" if core.hash01(x, y, z, 5) > 0.2 else "tuff"
                else:
                    block = "cobbled_deepslate"
                r.set(x, y, z, block)
    r.open(18, 1, 18, 22, 4, 22)                                 # the guardroom in its foot, a door north and south
    for z, inward in ((17, "south"), (23, "north")):
        r.open(19, 1, z, 21, 3, z)
        r.set(19, 3, z, stair("deepslate_brick", "west", top=True))
        r.set(21, 3, z, stair("deepslate_brick", "east", top=True))
        r.set(20, 4, z, "chiseled_tuff_bricks")
    kit.steps(r, 24, 1, 23, "north", 5, "deepslate_brick")
    kit.steps(r, 16, 1, 17, "south", 5, "deepslate_brick")
    for z in range(17, 24):
        for x in range(17, 24):
            if x in (17, 23) or z in (17, 23):
                if (z in (17, 23) and 19 <= x <= 21) or (x, z) in ((23, 19), (17, 21)):
                    continue
                r.set(x, 6, z, "polished_deepslate_wall")
    # --- two bridges from the tower's head to the gallery, north and south
    for (z1, z2) in ((9, 16), (24, 31)):
        for z in range(z1, z2 + 1):
            for x in range(18, 23):
                if r.name(x, 5, z) == "air":
                    r.set(x, 5, z, "polished_deepslate" if x in (18, 22) else slab("polished_tuff", top=True))
            for x in (18, 22):
                if r.name(x, 6, z) == "air":
                    r.set(x, 6, z, "iron_bars")
        zc = z1 if z1 < c else z2
        for x in (18, 22):                                       # corbels where the bridge springs from the tower
            r.set(x, 4, 16 if z1 < c else 24, stair("deepslate_brick", "north" if z1 < c else "south", top=True))
    # --- light: the beacon, brackets on the piers under the gallery and between the cells
    r.lamp("dgn_beacon", c + 0.5, 6, c + 0.5, 0.0, 15, 1.0, cell=(c, 7, c))
    for i, a in enumerate(range(15, 360, 30)):
        ca, sa = math.cos(math.radians(a)), math.sin(math.radians(a))
        if i % 2 == 0:
            px, pz = int(round(c + 11.3 * ca)), int(round(c + 11.3 * sa))
            sd = side_of(a)
            dx, dz = SIDE_VEC[sd]
            if r.name(px - dx, 3, pz - dz) == "air":
                r.on_wall("dgn_lamp_wall", px - dx, 3, pz - dz, sd, scale=1.2, level=13)
        wall_lamp(r, int(round(c + 12.6 * ca)), 7, int(round(c + 12.6 * sa)), side_of(a), level=12, scale=1.15)
        wall_lamp(r, int(round(c + 12.9 * ca)), 2, int(round(c + 12.9 * sa)), side_of(a), level=12, scale=1.15)
    # --- the cells
    for i, a in enumerate(range(0, 360, 30)):
        ca, sa = math.cos(math.radians(a)), math.sin(math.radians(a))
        yaw = (a + 90.0) % 360.0                                  # looking back at the tower
        if a % 90:
            cell_dress(r, c + 17.3 * ca + 0.5, 1, c + 17.3 * sa + 0.5, yaw, int(core.hash01(a, 1, 7, r.seed) * 5))
        cell_dress(r, c + 17.3 * ca + 0.5, 6, c + 17.3 * sa + 0.5, yaw, (int(core.hash01(a, 2, 9, r.seed) * 5) + i) % 5)
    for a in forced_low:                                         # what was dragged out of the forced cells
        ca, sa = math.cos(math.radians(a + 8)), math.sin(math.radians(a + 8))
        put_prop(r, "dgn_bunk_torn", c + 12.9 * ca + 0.5, 1, c + 12.9 * sa + 0.5, a + 40.0)
        put_prop(r, "dgn_straw", c + 9.3 * ca + 0.5, 1, c + 9.3 * sa + 0.5, a, 1.2)
    # --- the tower's head: the watch's last stand
    r.stand("dgn_barricade", 20, 14, 5 + 1, yaw=0.0, scale=1.15)
    r.stand("dgn_barricade", 20, 26, 5 + 1, yaw=180.0, scale=1.15)
    r.stand("dgn_crates", 18, 18, 6, yaw=20.0, scale=0.9)
    r.stand("dgn_skeleton", 22, 18, 6, yaw=220.0)
    r.stand("dgn_skeleton", 18, 22, 6, yaw=40.0)
    r.stand("dgn_desk", 22, 21, 6, yaw=270.0, scale=0.9)
    r.stand("dgn_bones", 19, 13, 6, yaw=80.0)
    # --- the floor of the hall
    for (x, z, yaw) in ((13, 13, 30.0), (27, 12, 100.0), (12, 27, 200.0), (28, 27, 310.0)):
        put_prop(r, "dgn_bones", x + 0.5, 1, z + 0.5, yaw)
    put_prop(r, "dgn_winch", 25.5, 1, 15.5, 90.0)
    put_prop(r, "dgn_casks", 15.5, 1, 24.5, 30.0, 1.1)
    put_prop(r, "dgn_sacks", 14.5, 1, 23.3, 120.0)
    r.on_wall("dgn_keyboard", 24, 2, 18, "west", scale=1.2)
    r.on_wall("dgn_notice", 16, 2, 22, "east", scale=1.2)
    r.pendant("dgn_lamp_hang", 20, 20, scale=1.1, level=14, y=1)  # the guardroom: a lit door seen from two gates
    r.on_wall("dgn_rack", 18, 1, 20, "west", scale=0.95)
    r.stand("dgn_strongbox", 22, 19, yaw=270.0)
    r.stand("dgn_stool", 22, 21, yaw=30.0)
    for side, (x, z) in (("MINZ", (18, 3)), ("MAXZ", (22, 37)), ("MINX", (3, 22)), ("MAXX", (37, 18))):
        wall_lamp(r, x, 2, z, {"MINZ": "west", "MAXZ": "east", "MINX": "south", "MAXX": "north"}[side], level=12)
    for (x, z, drop, s) in ((13, 20, 2, 1.5), (27, 20, 3, 1.5)):
        r.pendant("dgn_cage", x, z, drop=drop, scale=s, y=7)
    for (x, z, drop) in ((20, 12, 1), (12, 17, 2), (28, 23, 2), (20, 28, 1)):
        r.pendant("dgn_chains_hang", x, z, drop=drop, scale=1.6, y=7, yaw=37.0 * x)
    for (x, z) in ((26, 26), (14, 26), (14, 14), (26, 14)):       # four cage lamps low over the round
        r.pendant("dgn_lamp_hang", x, z, drop=6, scale=1.7, level=15, y=7)
    # --- fights
    r.loot = (20, 22, 5)
    for a in (45, 135, 225, 315):
        ca, sa = math.cos(math.radians(a)), math.sin(math.radians(a))
        r.pad(int(round(c + 8.0 * ca)), int(round(c + 8.0 * sa)))
        r.pad(int(round(c + 13.2 * ca)), int(round(c + 13.2 * sa)), 5)
    for a in (65, 115, 245, 295):
        ca, sa = math.cos(math.radians(a)), math.sin(math.radians(a))
        r.pad(int(round(c + 12.8 * ca)), int(round(c + 12.8 * sa)))
    r.pad(19, 19, 5)
    r.views = [((30.5, 8.6, 30.5), (20, 6, 20)), ((21.6, 8.3, 22.4), (19, 6.5, 6)), ((33.5, 2.6, 25.5), (20, 5, 19))]
    return r.finish()


def bar_window(r, side, a1, a2, y1, y2, line, deep=2):
    """Carves a barred cell window into a wall: `line` is the plane the bars stand in (x for west/east, z for
    north/south), the cell lies `deep` cells behind it. Call before `line`; returns the mask the bars go on."""
    s = {"west": -1, "east": 1, "north": -1, "south": 1}[side]
    lo, hi = sorted((line + s, line + s * deep))
    if side in ("west", "east"):
        r.carve(r.box(lo, y1, a1, hi, y2, a2) | r.box(line, y1, a1, line, y2, a2))
        return r.box(line, y1, a1, line, y2, a2)
    r.carve(r.box(a1, y1, lo, a2, y2, hi) | r.box(a1, y1, line, a2, y2, line))
    return r.box(a1, y1, line, a2, y2, line)


def surround(r, mask, wall, block):
    """Dresses the stone round an opening: the wall cells that touch the mask."""
    kit.paint(r, ndimage.binary_dilation(mask, structure=core.NEIGH) & wall & ~mask, block)


def pack(r, mask):
    """Fills the unlined rock of a mask with the backing stone. check.py walks through unlined rock (it is stored
    as air) and lets a drop pass a floor, so a cavity up to three under a walk reads as a trap until the rock
    between is real."""
    m = mask & (r.sub == 0) & ~r.air
    r.sub[m] = r.w.id(core.W.norm(r.backing))
    r.keep[m] = True


@room
def f1_execution_yard():
    """Execution Yard: the bottom of a shaft whose top is lost in the dark. A cloister runs round it, cell windows
    look down into it from two tiers, and over the north walk the council had its gallery. The scaffold in the
    middle still carries the gibbet: three ropes, one of them cut. Whoever was to hang last did not."""
    r = core.Room("f1_execution_yard", 41, 27, depth=2, cls="LARGE", title="Execution Yard")
    T, c = F1, 20
    X, Y, Z = r.X, r.Y, r.Z
    PIERS = (9, 13, 17, 23, 27, 31)
    BAYS = ((10, 12), (14, 16), (18, 22), (24, 26), (28, 30))
    r.carve(r.box(9, 1, 9, 31, 25, 31))                           # the shaft
    r.carve(kit.hall(r, 3, 3, 7, 37, 3, 2.4, axis="z"))           # the cloister: four low walks
    r.carve(kit.hall(r, 33, 3, 37, 37, 3, 2.4, axis="z"))
    r.carve(kit.hall(r, 3, 3, 37, 7, 3, 2.4, axis="x"))
    r.carve(kit.hall(r, 3, 33, 37, 37, 3, 2.4, axis="x"))
    arches = np.zeros(X.shape, bool)
    for (a1, a2) in BAYS:
        for b in (8, 32):
            arches |= kit.arch_opening(r, "x", a1, a2, b, 1, 3) | kit.arch_opening(r, "z", a1, a2, b, 1, 3)
            # the giant order over the cloister: a tall blind bay between the pilasters, round-headed
            r.carve(kit.arch_opening(r, "x", a1, a2, b, 1, 18 if a2 - a1 < 3 else 17, y0=7))
            r.carve(kit.arch_opening(r, "z", a1, a2, b, 1, 18 if a2 - a1 < 3 else 17, y0=7))
    r.carve(arches)
    r.carve(kit.hall(r, 3, 3, 37, 7, 9, 2.4, axis="x", y0=7))     # the council's gallery over the north walk
    r.carve(r.box(3, 1, 5, 4, 5, 10) | r.box(3, 6, 5, 4, 6, 8))    # its stair, in the north-west corner
    grilles = np.zeros(X.shape, bool)
    for (a1, a2) in BAYS:
        if a2 - a1 > 2:
            a1, a2 = a1 + 1, a2 - 1
        for y in (9, 15):
            grilles |= bar_window(r, "west", a1, a2, y, y + 1, 7)
            grilles |= bar_window(r, "east", a1, a2, y, y + 1, 33)
            grilles |= bar_window(r, "south", a1, a2, y, y + 1, 33)
        grilles |= bar_window(r, "north", a1, a2, 15, 16, 7)
    for side in ("MINX", "MAXX", "MAXZ"):
        r.door(side, deep=3)
    floor, wall, ceil = r.line(T)
    kit.frame(r, T)
    r.put(grilles & r.air, "iron_bars")
    kit.soften(r, arches, T["stair"])
    yard = (X >= 8) & (X <= 32) & (Z >= 8) & (Z <= 32)
    on_line = ((X == 8) | (X == 32) | (Z == 8) | (Z == 32)) & yard
    pil = on_line & (np.isin(Z, PIERS) & ((X == 8) | (X == 32)) | np.isin(X, PIERS) & ((Z == 8) | (Z == 32)))
    kit.dado(r, T, wall & ~yard, 1, 2)
    kit.paint(r, wall & pil & (Y <= 20), T["pier"], 2.0)
    kit.paint(r, wall & pil & ((Y == 1) | (Y == 7)), T["trim"])
    kit.paint(r, (wall | floor) & on_line & (Y == 6), T["band"])
    kit.paint(r, (wall | floor) & on_line & (Y == 5), T["trim"])
    kit.band(r, wall & yard, 13, T["band"])
    kit.paint(r, wall & pil & (Y == 20), T["cap"])
    kit.paint(r, wall & yard & (Y == 21), T["trim"])
    # the top of the shaft goes dark: no lamp up there, and the stone itself blackens
    kit.paint(r, wall & yard & (Y >= 22), [("deepslate_bricks", 3), ("cobbled_deepslate", 2), ("deepslate", 2)])
    kit.paint(r, wall & yard & (Y >= 24), [("blackstone", 3), ("deepslate", 1), ("black_concrete", 2)], 2.0)
    kit.paint(r, ceil & yard & (Y >= 20), "black_concrete")
    # the floors: pale walks in the cloister and from the gates to the scaffold, a dark kerb round it
    kit.paint(r, floor & (Y == 0) & ~yard, T["aisle"], 4.0)
    cross = ((np.abs(X - c) <= 1) & (Z > 24)) | ((np.abs(Z - c) <= 1) & ((X < 16) | (X > 24)))
    kit.paint(r, floor & (Y == 0) & yard & cross, T["aisle"], 4.0)
    kit.paint(r, floor & (Y == 0) & (np.maximum(np.abs(X - c), np.abs(Z - c)) == 6), T["trim"])
    kit.paint(r, floor & (Y == 6) & (Z <= 7), T["aisle"], 4.0)
    dgl = (np.abs(np.abs(X - c) - np.abs(Z - c)) == 0) & (np.abs(X - c) >= 5) & (np.abs(X - c) <= 7)
    kit.paint(r, floor & (Y == 0) & dgl, T["trim"])                # gutters from the scaffold's corners to the drains
    kit.paint(r, floor & (Y == 0) & yard & (np.maximum(np.abs(X - c), np.abs(Z - c)) == 10), T["aisle"], 4.0)
    walk_ribs = ~yard & (np.isin(Z, PIERS) & ((X < 8) | (X > 32)) | np.isin(X, PIERS) & ((Z < 8) | (Z > 32)))
    kit.paint(r, ceil & walk_ribs, T["rib"])                       # a rib over every pier, in the walks and the gallery
    kit.paint(r, wall & walk_ribs & ~yard & ((X == 2) | (X == 38) | (Z == 2) | (Z == 38)) & (Y >= 3), T["rib"])
    kit.damp(r, T, floor, wall, [(10, 10, 3.0), (30, 30, 3.5), (30, 11, 2.5), (11, 30, 2.5), (20, 13, 2.0)])
    # --- the scaffold: a dais of stone two courses high, the trap in it, steps on three sides
    for z in range(16, 25):
        for x in range(16, 25):
            rim = x in (16, 24) or z in (16, 24)
            r.set(x, 1, z, "deepslate_bricks" if rim else "cobbled_deepslate")
            r.set(x, 2, z, "polished_deepslate" if rim else
                  ("deepslate_tiles" if core.hash01(x, 2, z, 3) > 0.2 else "cracked_deepslate_tiles"))
    kit.steps(r, 19, 1, 26, "north", 2, T["stair"], width=3)
    kit.steps(r, 26, 1, 21, "west", 2, T["stair"], width=3)
    kit.steps(r, 14, 1, 19, "east", 2, T["stair"], width=3)
    kit.grate(r, 19, 19, 21, 20, y=2, pit=1)
    for (x, z) in ((13, 13), (26, 13), (13, 26), (26, 26)):       # the drains
        kit.grate(r, x, z, x + 1, z + 1, pit=1)
    # --- the gallery: a parapet between the pilasters, the stair up to it
    for (a1, a2) in BAYS:
        for x in range(a1, a2 + 1):
            r.set(x, 7, 8, "deepslate_brick_wall")
    kit.steps(r, 3, 1, 10, "north", 6, T["stair"], width=2)
    for y in (1, 2):                                              # the cracked course in the stair's flank
        r.set(4, y, 6, "cracked_deepslate_bricks")
    r.clear(3, 1, 6)
    r.clear(3, 2, 6)
    r.mark("secret", 4, 1, 6, cache=[3, 1, 6])
    # --- light: braziers at the scaffold, brackets on the piers and in the walks, the gallery's own lamps
    for (x, z) in ((14, 14), (26, 14), (14, 26), (26, 26)):
        dx, dz = (-1 if x < c else 1), (-1 if z < c else 1)
        r.lamp("dgn_brazier", x + 0.5 + dx * 0.0, 1, z + 0.5 - dz * 1.0 + dz * 0.0, 0.0, 15, 1.35)
    for p in (13, 27):
        r.on_wall("dgn_lamp_wall", 9, 3, p, "west", scale=1.25, level=12)
        r.on_wall("dgn_lamp_wall", 31, 3, p, "east", scale=1.25, level=12)
        r.on_wall("dgn_lamp_wall", p, 3, 31, "south", scale=1.25, level=12)
        r.on_wall("dgn_lamp_wall", p, 3, 9, "north", scale=1.25, level=12)
    for p in (15, 25):
        r.on_wall("dgn_lamp_wall", 3, 3, p, "west", scale=1.15, level=11)
        r.on_wall("dgn_lamp_wall", 37, 3, p, "east", scale=1.15, level=11)
        r.on_wall("dgn_lamp_wall", p, 3, 37, "south", scale=1.15, level=11)
        r.on_wall("dgn_lamp_wall", p, 3, 3, "north", scale=1.15, level=11)
    for (x, z) in ((5, 35), (35, 35), (35, 5), (6, 12)):
        r.pendant("dgn_lamp_hang", x, z, scale=1.0, level=12)
    for x in (9, 20, 31):
        r.pendant("dgn_lamp_hang", x, 5, scale=1.1, level=13, y=7)
    # --- the scaffold's furniture
    r.prop("dgn_gibbet", 20.5, 3, 20.0, 0.0, 2.1)
    r.prop("dgn_block", 17.6, 3, 22.6, 200.0, 1.25)
    r.prop("dgn_bucket", 18.9, 3, 23.2, 40.0, 0.9)
    r.prop("dgn_skeleton", 22.6, 3, 17.6, 130.0)
    r.prop("dgn_effects_heap", 15.2, 1, 23.4, 60.0, 1.1)
    r.prop("dgn_barrow", 27.6, 1, 17.4, 300.0, 1.2)
    r.prop("dgn_bones", 28.6, 1, 16.2, 30.0, 1.1)
    r.prop("dgn_stocks", 12.5, 1, 22.5, 270.0, 1.15)
    r.prop("dgn_stocks", 12.5, 1, 16.5, 270.0, 1.15)
    r.prop("dgn_bones", 11.6, 1, 17.2, 200.0)
    r.prop("dgn_cell_door_fallen", 10.6, 1, 25.4, 20.0)
    r.prop("dgn_chain_pile", 11.5, 1, 27.6, 0.0, 1.1)
    r.prop("dgn_chain_pile", 29.4, 1, 20.6, 70.0, 1.1)
    r.prop("dgn_effects_heap", 23.6, 1, 27.4, 200.0)
    # --- the council's gallery
    for px in (11, 14, 17, 24, 27, 30):
        r.prop("dgn_council_seat", px, 7, 3.5, 0.0, 1.0)
    r.prop("dgn_chair", 20.5, 7, 3.7, 0.0, 1.25)
    r.on_wall("dgn_crown_banner", 20, 9, 3, "north", scale=1.3, dy=0.3)
    for px in (13, 17, 23, 27):
        r.on_wall("dgn_banner", px, 8, 9, "north", scale=1.6, dy=0.2)
    r.prop("dgn_bench_over", 25.5, 7, 6.2, 70.0)
    r.prop("dgn_skeleton", 14.6, 7, 5.6, 80.0)
    r.prop("dgn_skeleton", 21.4, 7, 5.4, 190.0)
    r.prop("dgn_barricade", 6.5, 7, 5.5, 90.0, 1.1)
    r.prop("dgn_door", 37.4, 7, 5.5, 90.0, 1.0)
    # --- the cloister: where the condemned waited (west), the headsman's side (east), the gate walk (south)
    for z in (13, 16, 24, 27):
        r.on_wall("dgn_manacle_rail", 3, 2, z, "west", scale=1.2)
    r.prop("dgn_straw", 4.4, 1, 14.5, 20.0, 1.2)
    r.prop("dgn_straw", 4.6, 1, 26.0, 110.0, 1.1)
    r.prop("dgn_bucket", 3.6, 1, 28.6, 0.0, 0.9)
    r.prop("dgn_skeleton", 4.2, 1, 24.4, 95.0)
    r.prop("dgn_shackles", 3.6, 1, 31.5, 90.0)
    r.prop("dgn_bench", 36.9, 1, 13.5, 90.0, 1.1)
    r.prop("dgn_rack", 36.9, 1, 26.5, 90.0)
    r.prop("dgn_table", 35.6, 1, 29.5, 10.0)
    r.prop("dgn_stool", 34.6, 1, 30.6, 50.0)
    r.prop("dgn_casks", 36.3, 1, 34.6, 30.0, 1.1)
    r.prop("dgn_crates", 30.5, 1, 36.4, 15.0)
    r.prop("dgn_sacks", 28.8, 1, 36.6, 100.0)
    r.prop("dgn_barricade", 12.5, 1, 35.5, 5.0, 1.1)
    r.prop("dgn_bones", 10.6, 1, 34.4, 60.0)
    r.on_wall("dgn_notice", 23, 2, 37, "south", scale=1.2)
    r.on_wall("dgn_notice", 37, 2, 17, "east", scale=1.2)
    r.prop("dgn_winch", 31.5, 1, 4.6, 0.0)
    r.prop("dgn_crates", 13.5, 1, 4.4, 200.0, 0.95)
    # --- what hangs in the shaft: cages on chains that come down out of the dark
    for (x, z, drop, s) in ((12, 12, 15, 1.6), (28, 28, 13, 1.6), (28, 11, 17, 1.5)):
        r.pendant("dgn_cage", x, z, drop=drop, scale=s, y=7)
    for (x, z, drop) in ((11, 27, 14), (20, 11, 12), (29, 20, 16)):
        r.pendant("dgn_chains_hang", x, z, drop=drop, scale=1.7, y=7, yaw=31.0 * x)
    # --- fights
    r.loot = (20, 23, 2)
    for (x, z) in ((12, 12), (28, 12), (12, 28), (28, 28), (20, 12), (20, 29), (11, 20), (29, 20)):
        r.pad(x, z)
    r.pad(17, 18, 2)
    r.pad(23, 22, 2)
    for (x, z) in ((5, 14), (35, 27), (13, 35)):
        r.pad(x, z)
    r.pad(12, 5, 6)
    r.pad(28, 5, 6)
    r.views = [((20.5, 9.7, 4.6), (20.5, 3.5, 20)), ((10.5, 2.7, 30.5), (22, 9, 12)), ((30.5, 2.7, 22.5), (18, 6, 14))]
    return r.finish()


@room
def f1_great_stair():
    """The Great Stair: a hall on three levels round an open well. The cage on its chain took the condemned down
    the well; the turnkeys had the stair, one flight each side from the bottom to the gallery. When it came up
    from below the watch broke the east flight down and held the head of the west one."""
    r = core.Room("f1_great_stair", 41, 20, depth=8, cls="LARGE", title="The Great Stair")
    T, c = F1, 20
    X, Y, Z = r.X, r.Y, r.Z
    RIBS = (8, 14, 20, 26, 32)
    r.carve(kit.hall(r, 3, 3, 37, 37, 12, 6, axis="z", ribs=RIBS))
    r.carve(r.box(13, -5, 13, 27, 0, 27))                          # the well
    grille = kit.arch_opening(r, "z", 15, 25, 2, 1, 11, y0=8)      # the great grille in the north wall
    r.carve(grille | kit.arch_opening(r, "z", 15, 25, 1, 1, 11, y0=8))
    blind = kit.arch_opening(r, "z", 15, 25, 38, 1, 11, y0=8)      # its blind twin over the south gate
    r.carve(blind)
    bars = np.zeros(X.shape, bool)
    for a in (10, 16, 22, 28):                                     # cell windows over the gallery, both sides
        bars |= bar_window(r, "west", a, a + 2, 8, 10, 2, deep=1)
        bars |= bar_window(r, "east", a, a + 2, 8, 10, 38, deep=1)
    for a in (16, 22):                                             # the sumps at the foot of the well
        bars |= bar_window(r, "north", a, a + 2, -5, -4, 12)
        bars |= bar_window(r, "south", a, a + 2, -5, -4, 28)
    r.door("MAXZ", deep=3)
    r.door("MINX", deep=4)
    r.door("MAXX", deep=4)
    floor, wall, ceil = r.line(T)
    kit.frame(r, T)
    r.put((bars | grille) & r.air, "iron_bars")
    pack(r, r.box(13, -3, 7, 27, -1, 12) | r.box(13, -3, 28, 27, -1, 33))
    surround(r, grille, wall, T["trim"])
    surround(r, blind, wall, T["trim"])
    hallwall = wall & (Y >= 1)
    kit.dado(r, T, hallwall, 1, 2)
    kit.dado(r, T, wall, -5, -4)
    kit.band(r, hallwall, 6, T["band"])
    kit.band(r, hallwall, 12, T["band"])
    kit.band(r, wall, -1, T["trim"])
    kit.paint(r, (ceil | wall) & np.isin(Z, RIBS) & (Y >= 7), T["rib"])
    kit.paint(r, ceil & (np.abs(X - c) <= 1) & (Y >= 17), T["rib"])            # the ridge
    kit.paint(r, ceil & (np.abs(X - c) <= 1) & (np.abs(Z - c) <= 1), T["cap"])
    well = (X >= 13) & (X <= 27) & (Z >= 13) & (Z <= 27)
    rim = (np.maximum(np.abs(X - c), np.abs(Z - c)) == 8)
    kit.paint(r, floor & (Y == 0) & (np.maximum(np.abs(X - c), np.abs(Z - c)) <= 12) & ~well, T["aisle"], 4.0)
    kit.paint(r, floor & (Y == 0) & rim, T["trim"])
    kit.paint(r, floor & (Y == -6) & (np.maximum(np.abs(X - c), np.abs(Z - c)) == 3), T["trim"])
    kit.damp(r, T, floor, wall, [(16, 24, 3.0), (24, 16, 2.5), (20, 14, 2.0), (9, 31, 2.5), (33, 6, 2.5)])
    # --- the flights: west side whole from the bottom to the gallery, east side broken above the ground
    kit.steps(r, 13, -5, 19, "north", 5, T["stair"], width=5)
    r.fill(13, -5, 13, 18, -1, 14, "deepslate_bricks")
    r.fill(13, 0, 13, 18, 0, 14, "polished_deepslate")
    kit.steps(r, 13, 1, 12, "north", 5, T["stair"], width=5)
    for i in range(5):                                             # its cheeks: a course of stone above the treads
        for (x, z, y0) in ((18, 19 - i, -5), (12, 12 - i, 1), (18, 12 - i, 1)):
            for y in range(y0, y0 + i + 2):
                r.set(x, y, z, "polished_deepslate" if y == y0 + i + 1 else "deepslate_bricks")
    r.set(18, 1, 13, "deepslate_brick_wall")
    r.set(18, 1, 14, "deepslate_brick_wall")
    kit.steps(r, 27, -5, 21, "south", 5, T["stair"], width=3)
    r.fill(25, -5, 26, 27, -1, 27, "deepslate_bricks")
    r.fill(25, 0, 26, 27, 0, 27, "polished_deepslate")
    kit.steps(r, 27, 1, 28, "south", 2, T["stair"], width=3)
    # --- the gallery: a ring five wide on piers, a rail on its edge, broken where the east flight came up
    gone = (X >= 23) & (X <= 29) & (Z >= 32) & (Z <= 35 + (core.hash01(X, 3, Z, 7) > 0.5))
    ring = r.air & (Y == 6) & ((X <= 7) | (X >= 33) | (Z <= 7) | (Z >= 33)) & ~gone
    edge = ring & ((X == 7) & (Z >= 7) & (Z <= 33) | (X == 33) & (Z >= 7) & (Z <= 33)
                   | (Z == 7) & (X >= 7) & (X <= 33) | (Z == 33) & (X >= 7) & (X <= 33))
    r.put(ring & ~edge, slab("polished_tuff", top=True))
    r.put(ring & np.isin(Z, RIBS) & ((X <= 7) | (X >= 33)), "deepslate_bricks")      # a beam under it at every rib
    r.put(ring & np.isin(X, RIBS) & ((Z <= 7) | (Z >= 33)), "deepslate_bricks")
    r.put(edge, "polished_deepslate")
    up = np.zeros_like(edge)
    up[1:] = edge[:-1]
    r.put(up & r.air & ~((Z == 7) & (X >= 13) & (X <= 17)), "iron_bars")
    for (x, z) in ((7, 7), (33, 7), (7, 33), (33, 33), (7, 11), (7, 17), (7, 23), (7, 29), (33, 11), (33, 17),
                   (33, 23), (33, 29), (12, 7), (18, 7), (23, 7), (29, 7), (11, 33), (17, 33), (23, 33), (30, 33)):
        column(r, x, z, 1, 5)
        if r.name(x, 6, z) != "air":
            r.set(x, 6, z, "polished_deepslate")
    for x in (12, 18):                                             # the newels at the head of the stair
        r.set(x, 7, 7, "polished_deepslate")
        r.set(x, 8, 7, "polished_deepslate_wall")
    # --- the well's parapet, open at the two landings
    for i in range(12, 29):
        for (x, z) in ((12, i), (28, i), (i, 12), (i, 28)):
            if (x == 12 and z in (13, 14)) or (x == 28 and z in (26, 27)) or (z == 12 and 12 <= x <= 18) \
                    or (z == 28 and 25 <= x <= 27):
                continue
            corner = x in (12, 28) and z in (12, 28)
            r.set(x, 1, z, "polished_deepslate" if corner else "deepslate_brick_wall")
    for (x, z) in ((28, 28), (24, 28), (12, 15), (28, 25)):
        r.set(x, 1, z, "polished_deepslate")
        r.set(x, 2, z, "polished_deepslate_wall")
    kit.grate(r, 19, 19, 21, 21, y=-6, pit=1)                      # the way further down, shut
    kit.heap(r, 26, 31, 3.4, 3.6, T, seed=5, lean=(0.0, 1.5))      # what is left of the east flight
    kit.heap(r, 23, 25, 2.2, 1.8, T, y0=-5, seed=9)                # and what went down the well
    # --- light
    for z in (11, 29):                                             # few under the gallery: the piers carry the rest
        r.on_wall("dgn_lamp_wall", 3, 3, z, "west", scale=1.15, level=12)
        r.on_wall("dgn_lamp_wall", 37, 3, z, "east", scale=1.15, level=12)
    for x in (11, 29):
        r.on_wall("dgn_lamp_wall", x, 3, 3, "north", scale=1.15, level=12)
        r.on_wall("dgn_lamp_wall", x, 3, 37, "south", scale=1.15, level=12)
    for (x, z, sd) in ((8, 11, "west"), (8, 29, "west"), (32, 11, "east"), (32, 29, "east"), (23, 8, "north"),
                       (29, 8, "north"), (17, 32, "south"), (11, 32, "south"), (8, 17, "west"), (32, 23, "east"), (8, 23, "west"),
                       (32, 17, "east")):
        r.on_wall("dgn_lamp_wall", x, 3, z, sd, scale=1.2, level=12)
    r.on_wall("dgn_lamp_wall", 20, -3, 13, "north", scale=1.25, level=13)
    r.on_wall("dgn_lamp_wall", 20, -3, 27, "south", scale=1.25, level=13)
    r.lamp("dgn_brazier", 17.5, -5, 23.5, 0.0, 14, 1.25)
    r.lamp("dgn_brazier", 23.5, -5, 16.5, 0.0, 14, 1.25)
    for a in (11, 29):
        wall_lamp(r, 5, 9, a, "west", level=12)
        wall_lamp(r, 35, 9, a, "east", level=12)
        wall_lamp(r, a, 9, 5, "north", level=12)
        wall_lamp(r, a, 9, 35, "south", level=12)
    for (x, z) in ((14, 11), (26, 11), (14, 29), (26, 29), (10, 20), (30, 20)):
        r.pendant("dgn_lamp_hang", x, z, drop=5, scale=1.9, level=15, y=8)
    r.pendant("dgn_lamp_hang", 24, 5, drop=6, scale=1.3, level=13, y=8)
    r.pendant("dgn_lamp_hang", 16, 35, drop=6, scale=1.3, level=13, y=8)
    # --- the cage on its chain, hanging in the mouth of the well; its winch on the north gallery
    r.pendant("dgn_cage", 20, 20, drop=15, scale=1.8, y=1)
    r.prop("dgn_winch", 20.5, 7, 4.6, 0.0, 1.5)
    r.prop("dgn_chain_pile", 22.4, 7, 4.4, 40.0, 1.2)
    # --- the head of the west flight: the watch's barricade; the stair itself
    r.prop("dgn_barricade", 14.2, 7, 6.3, 0.0, 1.2)
    r.prop("dgn_barricade", 16.9, 7, 6.0, 12.0, 1.2)
    r.lamp("dgn_brazier", 12.5, 3, 12.5, 0.0, 14, 1.1)             # fire baskets on the cheeks at the foot of the flight
    r.lamp("dgn_brazier", 18.5, 3, 12.5, 0.0, 14, 1.1)
    r.prop("dgn_crates", 11.4, 7, 5.4, 20.0)
    r.prop("dgn_skeleton", 19.6, 7, 4.8, 250.0)
    r.prop("dgn_skeleton", 14.4, 4, 10.5, 180.0)
    r.prop("dgn_bones", 13.6, 0, 15.3, 30.0)
    r.prop("dgn_bones", 15.3, -2, 17.3, 130.0)
    r.prop("dgn_shore", 24.2, 1, 36.3, 0.0, 1.6)
    r.prop("dgn_shore", 30.5, 1, 34.5, 90.0, 1.6)
    r.prop("dgn_beam_fallen", 24.2, 1, 29.6, 60.0, 1.3)
    # --- the bottom of the well
    for (x, z, yaw) in ((19.6, 16.6, 10.0), (21.2, 22.4, 200.0), (18.2, 25.4, 80.0), (22.6, 14.2, 300.0),
                        (16.8, 21.4, 150.0), (14.4, 24.6, 70.0)):
        r.prop("dgn_bones", x, -5, z, yaw, 1.1)
    r.prop("dgn_skeleton", 19.4, -5, 23.6, 40.0)
    r.prop("dgn_skeleton", 22.4, -5, 18.4, 220.0)
    r.prop("dgn_shackles", 16.6, -5, 26.5, 180.0)
    r.prop("dgn_chain_pile", 21.6, -5, 25.6, 0.0, 1.2)
    r.prop("dgn_cell_door_fallen", 20.6, -5, 14.8, 100.0)
    # --- under the gallery
    r.prop("dgn_bench", 4.0, 1, 13.5, 270.0, 1.1)
    r.prop("dgn_bench", 4.0, 1, 26.5, 270.0, 1.1)
    r.prop("dgn_rack", 36.9, 1, 12.5, 90.0)
    r.prop("dgn_casks", 35.6, 1, 34.8, 30.0, 1.15)
    r.prop("dgn_crates", 5.0, 1, 35.0, 10.0, 1.1)
    r.prop("dgn_sacks", 6.6, 1, 35.6, 80.0)
    r.prop("dgn_table", 35.4, 1, 27.5, 0.0)
    r.prop("dgn_stool", 34.4, 1, 28.6, 40.0)
    r.prop("dgn_bench_over", 9.6, 1, 5.2, 30.0)
    r.prop("dgn_effects_heap", 30.4, 1, 5.4, 110.0)
    r.prop("dgn_bones", 9.5, 1, 30.4, 0.0)
    r.on_wall("dgn_notice", 16, 2, 37, "south", scale=1.2)
    r.on_wall("dgn_keyboard", 3, 2, 15, "west", scale=1.2)
    r.on_wall("dgn_manacle_rail", 37, 2, 15, "east", scale=1.2)
    r.on_wall("dgn_manacle_rail", 37, 2, 25, "east", scale=1.2)
    # --- on the gallery
    r.on_wall("dgn_crown_banner", 18, 10, 37, "south", scale=1.8)
    r.on_wall("dgn_crown_banner", 22, 10, 37, "south", scale=1.8)
    r.prop("dgn_desk", 4.2, 7, 20.5, 270.0)
    r.prop("dgn_stool", 5.4, 7, 21.6, 0.0)
    r.prop("dgn_armour_stand", 36.2, 7, 18.5, 90.0)
    r.prop("dgn_crates", 35.4, 7, 30.4, 50.0)
    r.prop("dgn_bones", 34.6, 7, 9.4, 0.0)
    r.prop("dgn_barricade", 31.6, 7, 35.2, 80.0, 1.1)
    for (x, z, drop) in ((17, 17, 4), (23, 23, 6), (23, 17, 3)):
        r.pendant("dgn_chains_hang", x, z, drop=drop, scale=1.7, y=1, yaw=29.0 * x)
    # --- fights
    r.loot = (20, 23, -6)
    for (x, z) in ((10, 16), (10, 25), (30, 15), (30, 24), (21, 10), (19, 30)):
        r.pad(x, z)
    for (x, z) in ((20, 17), (22, 20), (18, 25), (23, 15)):
        r.pad(x, z, -6)
    for (x, z) in ((5, 12), (35, 14), (24, 5), (10, 35)):
        r.pad(x, z, 6)
    r.views = [((29.5, 9.2, 35.4), (15, 1, 13)), ((22.5, -3.3, 24.5), (15, 5, 9)), ((20.5, 2.7, 31.5), (15.5, 3, 12))]
    return r.finish()


# --------------------------------------------------------------------------------------------------- WARDEN
@room
def f1_turnkeys_hall():
    """The Turnkey's Hall: the Head Turnkey's court of keys. A nave under a ribbed vault between two low aisles,
    every wall a board of keys; where the nave is crossed, his tribune in an apse with the high seat and over it
    the floor's key on its hooks. Before the tribune the bar of his court. He still counts the keys every night:
    the boards on one side are stripped and the keys lie where he tipped them."""
    r = core.Room("f1_turnkeys_hall", 41, 20, depth=2, cls="WARDEN", title="The Turnkey's Hall")
    T, c = F1, 20
    X, Y, Z = r.X, r.Y, r.Z
    RIBS = (7, 13, 27, 33)
    BAYS = ((3, 6), (8, 12), (28, 32), (34, 37))
    r.carve(kit.hall(r, 12, 3, 28, 37, 9, 8, axis="z", ribs=RIBS))             # the nave
    r.carve(kit.hall(r, 6, 3, 10, 37, 3, 2.4, axis="z"))                       # the aisles
    r.carve(kit.hall(r, 30, 3, 34, 37, 3, 2.4, axis="z"))
    arches = np.zeros(X.shape, bool)
    for (a1, a2) in BAYS:
        arches |= kit.arch_opening(r, "x", a1, a2, 11, 1, 3) | kit.arch_opening(r, "x", a1, a2, 29, 1, 3)
    r.carve(arches)
    apse = kit.dome(r, 11.5, 20, 6.5, spring=5, rise=6) & (X <= 11)            # the tribune's apse, west
    great = kit.arch_opening(r, "x", 14, 26, 11, 1, 5) | kit.arch_opening(r, "x", 14, 26, 29, 1, 5)
    r.carve(apse | great)
    r.carve(kit.hall(r, 30, 14, 34, 26, 5, 6, axis="x"))                       # the arm the east gate opens into
    r.door("MINZ", deep=3)
    r.door("MAXZ", deep=3)
    r.door("MAXX", deep=6)
    floor, wall, ceil = r.line(T)
    kit.frame(r, T)
    kit.soften(r, arches, T["stair"])
    nave = (X >= 11) & (X <= 29)
    kit.dado(r, T, wall, 1, 2)
    kit.band(r, wall & nave, 6, T["band"])
    kit.band(r, wall & nave, 9, T["trim"])
    kit.paint(r, (ceil | wall) & nave & np.isin(Z, RIBS) & (Y >= 1), T["rib"])
    kit.paint(r, wall & ((X == 11) | (X == 29)) & np.isin(Z, RIBS) & (Y <= 5), T["pier"], 2.0)
    kit.paint(r, ceil & (np.abs(X - c) <= 0.5) & (Y >= 16), T["rib"])           # the ridge
    surround(r, great, wall | ceil, T["trim"])
    da = np.hypot(X - 11.5, Z - c)
    for k in range(5):                                                         # the apse: five ribs to its crown
        a = math.radians(108 + 36 * k)
        kit.paint(r, (ceil | wall) & (X <= 10) & (Y >= 3) & (da > 1.5)
                  & (np.abs((X - 11.5) * math.sin(a) - (Z - c) * math.cos(a)) < 0.6)
                  & ((X - 11.5) * math.cos(a) + (Z - c) * math.sin(a) > 0), T["rib"])
    # the floor: a pale walk from gate to gate, a dark frame round the crossing, a ring in its middle
    kit.paint(r, floor & (Y == 0) & nave & (np.abs(X - c) <= 2), T["aisle"], 4.0)
    kit.paint(r, floor & (Y == 0) & nave & (np.abs(Z - c) <= 2), T["aisle"], 4.0)
    kit.paint(r, floor & (Y == 0) & (np.maximum(np.abs(X - c), np.abs(Z - c)) == 7), T["trim"])
    rc = np.hypot(X - c, Z - c)
    kit.paint(r, floor & (Y == 0) & (rc >= 3.4) & (rc < 4.4), T["trim"])
    kit.paint(r, floor & (Y == 0) & ~nave, T["aisle"], 4.0)
    kit.damp(r, T, floor, wall, [(8, 35, 2.5), (33, 5, 2.5), (26, 36, 2.0)])
    # --- the tribune: two courses of stone in the apse, a broad stair before it, back stairs from the aisle
    trib = r.air & (X >= 5) & (X <= 11) & (Z >= 14) & (Z <= 26) & (Y >= 1) & (Y <= 2)
    r.put(trib & (Y == 1), "deepslate_bricks")
    r.put(trib & (Y == 2), "polished_tuff")
    r.put(trib & (Y == 2) & ((X == 11) | (Z == 14) | (Z == 26)), "polished_deepslate")
    kit.steps(r, 13, 1, 26, "west", 2, T["stair"], width=13)
    kit.steps(r, 9, 1, 12, "south", 2, T["stair"], width=3)
    kit.steps(r, 7, 1, 28, "north", 2, T["stair"], width=3)
    # --- the bar of the court: a low rail of iron, open in the middle
    for z in list(range(14, 18)) + list(range(23, 27)):
        r.set(17, 1, z, "iron_bars")
    for z in (14, 17, 23, 26):
        r.set(17, 1, z, "polished_deepslate_wall")
    # --- light: the wheels of keys in the nave, brackets on the piers, the aisles, fire baskets by the seat
    r.pendant("dgn_keyring_lamp", 20, 20, drop=7, scale=2.6, level=15)
    r.pendant("dgn_keyring_lamp", 20, 10, drop=8, scale=2.0, level=15)
    r.pendant("dgn_keyring_lamp", 20, 30, drop=8, scale=2.0, level=15)
    r.pendant("dgn_keyring_lamp", 20, 4, drop=8, scale=1.5, level=14)
    r.pendant("dgn_keyring_lamp", 20, 36, drop=8, scale=1.5, level=14)
    for (x, z) in ((29, 17), (29, 23), (17, 13), (17, 27)):
        r.lamp("dgn_lamp_stand", x + 0.5, 1, z + 0.5, 0.0, 13, 1.15, cell=(x, 2, z))
    for z in RIBS:
        r.on_wall("dgn_lamp_wall", 13, 3, z, "west", scale=1.25, level=13)
        r.on_wall("dgn_lamp_wall", 27, 3, z, "east", scale=1.25, level=13)
    for z in (5, 10, 30, 35):
        r.pendant("dgn_lamp_hang", 8, z, scale=1.0, level=12)
        r.pendant("dgn_lamp_hang", 32, z, scale=1.0, level=12)
    r.lamp("dgn_brazier", 9.5, 3, 16.5, 0.0, 14, 1.2)
    r.lamp("dgn_brazier", 9.5, 3, 24.5, 0.0, 14, 1.2)
    r.on_wall("dgn_lamp_wall", 34, 3, 16, "east", scale=1.2, level=12)
    r.on_wall("dgn_lamp_wall", 34, 3, 24, "east", scale=1.2, level=12)
    r.on_wall("dgn_lamp_wall", 37, 2, 18, "north", scale=1.1, level=11)
    # --- the high seat, the floor's key over it
    r.prop("dgn_high_seat", 7.6, 3, 20.5, 270.0, 2.1)
    kx, kz = to_wall(r, 9, 9, 20, "west")
    r.on_wall("dgn_great_key", kx, 9, kz, "west", scale=2.4, dy=-0.6)
    r.mark("key", kx, 9, kz)
    for dz in (-3, 3):
        cx, cz = to_wall(r, 9, 8, 20 + dz, "west")
        r.on_wall("dgn_candle_wall", cx, 8, cz, "west", scale=1.3, level=12)
    for dz in (-4, 4):
        bx, bz = to_wall(r, 9, 5, 20 + dz, "west")
        r.on_wall("dgn_banner", bx, 5, bz, "west", scale=1.5)
    r.mark("warden", 15, 1, 20, 270.0)
    r.loot = (11, 20, 2)
    r.prop("dgn_key_heap", 10.4, 3, 17.6, 30.0, 1.4)
    r.prop("dgn_key_heap", 12.5, 3, 23.4, 100.0, 1.2)
    r.prop("dgn_strongbox", 6.8, 3, 23.6, 300.0, 1.1)
    r.prop("dgn_strongbox", 6.9, 3, 17.2, 250.0, 1.1)
    # --- the boards of keys: in the nave over the arcades, in every bay of the aisles, beside the gates
    for (z, full_w, full_e) in ((10, True, False), (30, True, False)):
        r.on_wall("dgn_keywall" if full_w else "dgn_keywall_bare", 12, 6, z, "west", scale=2.2, dy=0.3)
        r.on_wall("dgn_keywall" if full_e else "dgn_keywall_bare", 28, 6, z, "east", scale=2.2, dy=0.3)
    for z in (5, 10, 30, 35):
        r.on_wall("dgn_keywall", 6, 1, z, "west", scale=1.9 if z in (10, 30) else 1.5, dy=0.5)
        r.on_wall("dgn_keywall_bare", 34, 1, z, "east", scale=1.9 if z in (10, 30) else 1.5, dy=0.5)
    for (x, name) in ((15, "dgn_keywall"), (25, "dgn_keywall_bare")):
        r.on_wall(name, x, 1, 3, "north", scale=2.0, dy=0.6)
        r.on_wall(name, x, 5, 3, "north", scale=2.0, dy=0.2)
        r.on_wall(name, x, 1, 37, "south", scale=2.0, dy=0.6)
        r.on_wall(name, x, 5, 37, "south", scale=2.0, dy=0.2)
    # --- what he tipped out, and what is left of his clerks
    for (x, z, yaw, s) in ((30.6, 9.4, 10.0, 1.5), (32.4, 11.2, 80.0, 1.2), (31.4, 30.6, 200.0, 1.5), (26.4, 31.6, 40.0, 1.3),
                           (26.6, 8.6, 300.0, 1.2), (22.5, 19.4, 150.0, 1.1)):
        r.prop("dgn_key_heap", x, 1, z, yaw, s)
    r.prop("dgn_desk", 32.0, 1, 21.5, 90.0)
    r.prop("dgn_stool", 31.0, 1, 22.6, 60.0)
    r.prop("dgn_skeleton", 31.4, 1, 18.6, 100.0)
    r.prop("dgn_strongbox", 33.6, 1, 25.4, 20.0, 1.1)
    r.prop("dgn_strongbox", 7.4, 1, 35.6, 200.0, 1.1)
    r.prop("dgn_strongbox", 33.4, 1, 4.6, 310.0)
    r.prop("dgn_desk", 7.0, 1, 8.4, 270.0)
    r.prop("dgn_stool", 8.2, 1, 9.4, 0.0)
    r.prop("dgn_bench", 14.0, 1, 32.4, 0.0, 1.1)
    r.prop("dgn_bench", 26.0, 1, 7.6, 0.0, 1.1)
    r.prop("dgn_bench_over", 23.6, 1, 13.6, 40.0)
    r.prop("dgn_skeleton", 18.4, 1, 24.6, 300.0)
    r.prop("dgn_bones", 16.2, 1, 15.4, 0.0)
    r.prop("dgn_shackles", 18.6, 1, 16.4, 90.0)
    r.prop("dgn_rack", 9.9, 1, 4.4, 90.0)
    r.prop("dgn_crates", 8.6, 1, 31.6, 20.0)
    r.on_wall("dgn_keywall", 34, 6, 16, "east", scale=1.8)
    r.on_wall("dgn_keywall_bare", 34, 6, 24, "east", scale=1.8)
    r.on_wall("dgn_notice", 23, 2, 3, "north", scale=1.2)
    r.on_wall("dgn_keyboard", 17, 2, 37, "south", scale=1.2)
    # --- fights
    for (x, z) in ((20, 9), (20, 31), (23, 15), (23, 25), (16, 30), (16, 10), (8, 9), (8, 31), (32, 9), (32, 31),
                   (26, 20)):
        r.pad(x, z)
    r.views = [((25.5, 2.7, 20.5), (8, 5.5, 20)), ((23.5, 2.7, 35.5), (15, 6, 14)), ((8.5, 2.7, 33.5), (8.5, 2.5, 20))]
    return r.finish()


# ----------------------------------------------------------------------------------------------------- BOSS
@room
def f1_counting_hall():
    """The Counting Hall: the Sentinel's arena. Here the prison was counted every night: a ring in the floor for
    every head, the slates of the count along both walls, and over the door the rostrum the roll was called
    from, its lectern still on the rail. One barrel of stone over all of it, cages on their chains under the
    ribs, lamps in seven rows. Both end walls carry the count itself, cut into the stone in strokes as high as
    a man, five to a sheaf; the last sheaf over the gate has two. The hall is empty. The count is not finished."""
    r = core.Room("f1_counting_hall", 51, 25, depth=3, cls="BOSS", title="The Counting Hall")
    T, c = F1, 25
    X, Y, Z = r.X, r.Y, r.Z
    RIBS = (4, 10, 16, 22, 28, 34, 40)
    BAYC = (7, 13, 19, 25, 31, 37)
    LANES = (7, 13, 19, 25, 31, 37, 43)
    LAMP_Y = 7
    r.carve(kit.hall(r, 4, 3, 46, 42, 11, 11, axis="z", ribs=RIBS))
    gate = r.box(22, 1, 43, 28, 7, 44)                             # the inner gate: seven by seven, two thick
    r.carve(gate | r.box(21, 1, 45, 29, 8, 47))                    # and the chamber the Sentinel waits in
    blind_s = kit.arch_opening(r, "z", 19, 31, 43, 1, 9, y0=9)     # a blind arch over the gate, its twin over the door
    blind_n = kit.arch_opening(r, "z", 19, 31, 2, -2, 9, y0=6)    # over the door the arch is the rostrum's niche
    r.carve(blind_s | blind_n)
    # the count, cut into both end walls a cell deep: sheaves of four strokes and the stroke across them, two
    # beside the arch and two over it; the last one over the gate was never finished
    strokes = np.zeros(X.shape, bool)
    for zw in (43, 2):
        for (x0, y0, h, n) in ((8, 12, 5, 4), (36, 12, 5, 4), (16, 18, 4, 4), (28, 18, 4, 2 if zw == 43 else 4)):
            for i in range(n):
                strokes |= r.box(x0 + 2 * i, y0, zw, x0 + 2 * i, y0 + h - 1, zw)
            if n == 4:
                for i in range(9):
                    yy = y0 + int(round(i * (h - 1) / 8.0))
                    strokes |= r.box(x0 - 1 + i, yy, zw, x0 - 1 + i, yy, zw)
    r.carve(strokes)
    bars = np.zeros(X.shape, bool)
    for zc in BAYC:                                                # the cells that were counted from: a window a bay
        bars |= bar_window(r, "west", zc - 1, zc + 1, 7, 9, 3)
        bars |= bar_window(r, "east", zc - 1, zc + 1, 7, 9, 47)
    for a in (8, 14, 34, 40):
        bars |= bar_window(r, "south", a, a + 2, 7, 9, 43)
        bars |= bar_window(r, "north", a, a + 2, 7, 9, 2, deep=1)
    r.door("MINZ", deep=3)
    r.door("MAXZ", deep=3)
    floor, wall, ceil = r.line(T)
    kit.frame(r, T)
    r.put(bars & r.air, "iron_bars")
    hall = (Z >= 2) & (Z <= 43)
    kit.dado(r, T, wall, 1, 2)
    kit.band(r, wall & hall, 6, T["band"])
    kit.band(r, wall & hall, 11, T["trim"])
    kit.paint(r, (ceil | wall) & hall & np.isin(Z, RIBS), T["rib"])
    kit.paint(r, ceil & np.isin(X, (13, 25, 37)) & (Y >= 12), T["rib"])          # three ribs the long way: the hooks
    surround(r, blind_s, wall, T["trim"])
    surround(r, blind_n, wall, T["trim"])
    surround(r, gate, wall | ceil, T["trim"])
    back = np.zeros(X.shape, bool)                                 # dark at the back, so the count reads from afar
    back[:, 1:, :] |= strokes[:, :-1, :] & (Z[:, :-1, :] == 43)
    back[:, :-1, :] |= strokes[:, 1:, :] & (Z[:, 1:, :] == 2)
    kit.paint(r, back & ~r.air, "polished_blackstone")
    kit.paint(r, ndimage.binary_dilation(strokes, structure=core.NEIGH) & (floor | ceil) & ((Z == 43) | (Z == 2))
              & (Y >= 11), T["wall"], 3.0)                         # the cuts' own edges are wall, not floor or vault
    # --- the rostrum over the door: the niche's floor, a ledge on corbels, a rail with the lectern's gap
    for x in range(19, 32):
        r.set(x, 5, 3, "polished_deepslate")
        if x <= 21 or x >= 29:
            r.set(x, 4, 3, stair("deepslate_brick", "north", top=True))
        if x not in (24, 25, 26):
            r.set(x, 6, 3, "polished_deepslate_wall")
    for x in (19, 31):
        r.set(x, 6, 3, "polished_deepslate")
        r.set(x, 7, 3, "chiseled_tuff_bricks")
    kit.paint(r, floor & (Y == 5) & (Z <= 2) & (X >= 19) & (X <= 31), T["aisle"], 4.0)
    for x in (20, 21, 29, 30):                                     # the gate's piers and its lintel
        for y in range(1, 9):
            if not r.is_air(x, y, 43) and r.name(x, y, 43) != "void":
                r.set(x, y, 43, "polished_deepslate" if y in (1, 8) else "deepslate_bricks")
    for x in range(20, 31):
        if not r.is_air(x, 8, 43):
            r.set(x, 8, 43, "chiseled_tuff_bricks" if x == 25 else "polished_deepslate")
    for x in (19, 20, 30, 31):                                     # two buttresses before the gate wall
        for y in range(1, 10):
            r.set(x, y, 42, "polished_deepslate" if y in (1, 6, 9) else
                  ("deepslate_bricks" if core.hash01(x, y, 42, 5) > 0.15 else "cracked_deepslate_bricks"))
        r.set(x, 10, 42, stair("deepslate_brick", "south"))
    # the floor: seven lanes from end to end, a kerb round the hall, a great ring where the count was called
    fl = floor & (Y == 0)
    kit.paint(r, fl & (Z >= 45), T["aisle"], 4.0)
    rc = np.hypot(X - c, Z - 22)
    kit.paint(r, fl & (rc >= 8.5) & (rc < 9.5), T["trim"])
    kit.paint(r, fl & hall & ((X == 4) | (X == 46) | (Z == 3) | (Z == 42)), T["trim"])
    for x in LANES:
        kit.paint(r, fl & (X == x) & (Z >= 4) & (Z <= 41), "chiseled_tuff_bricks")
        kit.paint(r, fl & (X == x) & ((Z == 4) | (Z == 41)), "polished_deepslate")
        r.mark("lane", x, 1, 4)
        r.mark("lane", x, 1, 41)
    kit.damp(r, T, floor, wall, [(6, 40, 3.0), (44, 6, 3.0), (25, 46, 2.0)])
    # --- the grates the Shackled climb out of: three by three over a pit one deep
    for (x, z) in ((10, 7), (40, 7), (10, 19), (22, 19), (28, 19), (40, 19), (10, 31), (40, 31)):
        kit.grate(r, x - 1, z - 1, x + 1, z + 1, pit=1)
        r.mark("grate", x, 1, z)
    # --- six pillars, two by two, of plain stone from the floor to the ribs
    for (x, z) in ((14, 9), (35, 9), (14, 21), (35, 21), (14, 33), (35, 33)):
        for px in (x, x + 1):
            for pz in (z, z + 1):
                top = r.roof(px, pz, 1)
                for y in range(1, top):
                    r.set(px, y, pz, "polished_deepslate" if y in (1, 5) else
                          ("deepslate_bricks" if core.hash01(px, y, pz, 3) > 0.15 else "cracked_deepslate_bricks"))
        r.mark("pillar", x, 1, z)
    # --- the cages' hooks: nine chains from the long ribs, all ending at one height; the cages are the plugin's
    for z in (13, 25, 37):
        for x in (13, 25, 37):
            top = r.roof(x, z, 1)
            for y in range(13, top):
                r.set(x, y, z, "chain[axis=y,waterlogged=false]")
            r.mark("cage", x, top - 1, z)
            r.mark("cage_end", x, 13, z)
    # --- the lamps: seven rows across the hall, every light block of a row in one line of cells
    for z in RIBS:
        r.on_wall("dgn_lamp_wall", 5, LAMP_Y, z, "west", scale=1.4, level=13)
        r.on_wall("dgn_lamp_wall", 45, LAMP_Y, z, "east", scale=1.4, level=13)
        for x in (9, 17, 25, 33, 41):
            hang_lamp(r, "dgn_lamp_hang", x, z, LAMP_Y, scale=1.8, level=15)
        r.mark("lamp_row", 5, LAMP_Y, z, 45, LAMP_Y, z)
    assert all(cell[1] == LAMP_Y and cell[2] in RIBS for cell, _, _ in r.lamps), "a lamp out of its row"
    # --- what burns apart from the rows and stays lit when they go dark: the count on the end walls, the rostrum
    for x in (6, 17, 33, 44):
        r.on_wall("dgn_lamp_wall", x, 13, 42, "south", scale=2.0, level=14)
        r.on_wall("dgn_lamp_wall", x, 13, 3, "north", scale=2.0, level=14)
    for x in (20, 30):
        r.lamp("dgn_brazier", x + 0.5, 6, 2.5, 0.0, 13, 1.1)
    # --- the gate (the plugin lifts this one row of the props file), where the Sentinel arrives
    r.prop("dgn_great_gate", 25.5, 1, 44.0, 0.0, 7.0 / 3.0, role="arena_gate")
    r.mark("gate", 25, 1, 44)
    r.mark("gate_box", 22, 1, 44, 28, 7, 44)
    r.mark("boss", 25, 1, 38, 180.0)
    r.mark("boss_from", 25, 1, 46)
    r.enter = "MINZ"                                               # the door under the rostrum; the other lies behind the gate
    # --- the slates of the count, the lectern of the roll, the struck banners
    for i, zc in enumerate(BAYC):
        r.on_wall("dgn_tally_wall", 4, 1, zc, "west", scale=2.2, dy=0.5)
        r.on_wall("dgn_tally_wall", 46, 1, zc, "east", scale=2.2, dy=0.5)
    for x in (12, 38):
        r.on_wall("dgn_tally_wall", x, 1, 42, "south", scale=2.6, dy=0.5)
        r.on_wall("dgn_tally_wall", x, 1, 3, "north", scale=2.6, dy=0.5)
    r.on_wall("dgn_banner", 22, 10, 43, "south", scale=2.0, dy=0.6)
    r.on_wall("dgn_banner", 28, 10, 43, "south", scale=2.0, dy=0.6)
    r.on_wall("dgn_crown_banner", 22, 8, 1, "north", scale=2.2)
    r.on_wall("dgn_crown_banner", 28, 8, 1, "north", scale=2.2)
    r.prop("dgn_count_lectern", 25.5, 6, 2.9, 0.0, 1.5)             # on the rostrum, facing the hall
    r.prop("dgn_rolls_heap", 23.4, 6, 1.9, 40.0, 1.2)
    r.prop("dgn_stool", 27.5, 6, 2.2, 200.0, 1.1)
    r.prop("dgn_rolls_heap", 31.8, 1, 41.0, 140.0, 1.2)             # what the last count let fall by the gate
    # --- a ring in the floor for every head; a few never left theirs
    k = 0
    for z in (13, 25, 37):
        for x in (10, 16, 22, 28, 34, 40):
            r.prop("dgn_muster_ring", x + 0.5, 1, z + 0.5, 90.0 * ((x + z) % 4), 1.5)
            k += 1
            if k in (2, 9, 11, 16):
                r.prop("dgn_skeleton", x + 0.9, 1, z + 1.3, 47.0 * k)
            if k in (5, 14):
                r.prop("dgn_shackles", x + 1.2, 1, z + 0.2, 90.0 * k)
    for (x, z, yaw) in ((6.4, 16.5, 20.0), (44.6, 28.4, 200.0), (19.6, 5.4, 100.0), (30.4, 4.6, 300.0)):
        r.prop("dgn_bones", x, 1, z, yaw, 1.1)
    r.prop("dgn_chain_pile", 7.6, 1, 40.4, 0.0, 1.3)
    r.prop("dgn_chain_pile", 43.4, 1, 5.6, 120.0, 1.3)
    r.prop("dgn_bench_over", 18.4, 1, 41.0, 20.0, 1.1)
    r.views = [((25.5, 2.7, 6.5), (25.5, 9, 43)), ((25.5, 2.7, 39.5), (25.5, 8, 2)), ((8.5, 9.5, 7.5), (31, 2, 36))]
    return r.finish()
