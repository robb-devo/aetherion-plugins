"""The way up to the Great Doors (second round).

The old way had terraces two blocks high in the middle and two narrow flights beside them that ran under the
statues' plinths: one could see the doors and not walk to them. Now one stair climbs the whole sixteen blocks on
the palace's axis, in two flights with a landing between, between stepped cheeks with planted heads and lamps.

The Great Doors themselves were a flat wall of planks. They are two leaves now: stiles and rails of stripped oak
before recessed fields, a dark seam between the leaves, three gilded straps from each jamb, iron studs in the
fields, a kick plate of blackstone. One steps up into the gate hall over a stair, the hall has a plinth course and
a band, and lamps hang at the doors and stand at the hall's mouth. The altar's place before the doors
(ExileDoors GREAT_DOORS, -1.5 143 0.5) and the hall's floor stay as they were.
"""
import kit
from kit import st, slab

PLAZA = 126                 # the top of the paving below; one stands at 127
COURT = 142                 # the top of the forecourt's paving
STAIR_Z = 10                # the stair lies from -STAIR_Z to STAIR_Z
EAST, WEST = 49, 33         # its first and its last tread
LANDING = (40, 42)


def tread(x):
    """The y of the stair's block in column x (the landing's floor between the flights)."""
    if x > LANDING[1]:
        return PLAZA + (EAST + 1 - x)
    if x >= LANDING[0]:
        return PLAZA + (EAST - LANDING[1]) + 1
    return PLAZA + (EAST - LANDING[1]) + 1 + (LANDING[0] - x)


def grand_stair(w, log=print):
    kit.drop(w, WEST, PLAZA + 1, -13, EAST + 1, COURT + 10, 13)
    kit.air(w, EAST + 1, PLAZA + 1, -STAIR_Z, EAST + 1, COURT + 9, STAIR_Z)      # the first round's lamps at the foot
    for x in range(WEST, EAST + 1):
        zr = 13 if x >= 37 else STAIR_Z
        kit.air(w, x, PLAZA + 1, -zr, x, COURT + 9, zr)
        h = tread(x)
        kit.box(w, x, PLAZA, -STAIR_Z, x, h - 1, STAIR_Z, "smooth_sandstone")
        flat = LANDING[0] <= x <= LANDING[1]
        for z in range(-STAIR_Z, STAIR_Z + 1):
            runner = abs(z) <= 3
            if flat:
                w.set(x, h, z, "smooth_quartz" if runner else "cut_sandstone")
            else:
                w.set(x, h, z, st("smooth_quartz_stairs" if runner else "smooth_sandstone_stairs", "west"))
    # the landing's inlay, as on the forecourt
    lx = LANDING[0] + 1
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            w.set(lx + dx, tread(lx), dz, "gold_block" if dx == 0 and dz == 0 else "chiseled_quartz_block")
    # the forecourt's edge above the last tread: a clean line of quartz
    kit.box(w, WEST - 1, COURT, -STAIR_Z, WEST - 1, COURT, STAIR_Z, "smooth_quartz")
    kit.air(w, WEST - 1, COURT + 1, -STAIR_Z, WEST - 1, COURT + 3, STAIR_Z)
    for s in (-1, 1):
        # under the plinths, where the old flights ran: closed
        for x in range(WEST, 37):
            for z in (11, 12, 13):
                for y in range(PLAZA + 1, COURT + 1):
                    if not w.name(x, y, s * z).endswith(("tuff", "tuff_bricks")):
                        w.set(x, y, s * z, "smooth_sandstone")
        # the stepped cheeks: a planted head on each, a lamp at each step's east end
        for x1, x2, top in ((47, 50, 130), (40, 46, 135), (37, 39, 139)):
            kit.box(w, x1, PLAZA + 1, s * 11, x2, top - 1, s * 13, "smooth_sandstone")
            kit.box(w, x1, top, s * 11, x2, top, s * 13, "cut_sandstone")
            kit.box(w, x1, top + 1, s * 11, x2, top + 1, s * 13, slab("smooth_quartz_slab"))
            for x in range(x1 + 1, x2 - 1):
                w.set(x, top, s * 12, "grass_block[snowy=false]")
                w.set(x, top + 1, s * 12, kit.leaves("flowering_azalea_leaves" if (x + top) % 3 == 0
                                                    else "azalea_leaves"))
            for z in (11, 12, 13):
                w.set(x2, top - 1, s * z, "chiseled_sandstone")
            w.set(x2, top + 1, s * 12, "smooth_quartz")
            w.set(x2 - 1, top + 1, s * 12, "smooth_quartz")
            kit.stand(w, x2, top + 2, s * 12)
        # the heads of the stair on the forecourt
        for x in (WEST - 1, WEST):
            w.set(x, COURT + 1, s * (STAIR_Z + 0), "air")
        w.set(WEST - 1, COURT + 1, s * 11, "chiseled_sandstone") if w.is_air(WEST - 1, COURT + 1, s * 11) else None
    log("palace: the grand stair, %d treads in two flights, six lamps on its cheeks" % (EAST - WEST + 1 - 3))


DOOR_X = -3                 # the leaves' front; their fields lie one block behind
DOOR_Z = 5
DOOR_Y = (144, 163)
HALL = (-2, 9)              # the gate hall's floor (x), its walls stand at z = -6 and 6
HALL_FLOOR = 143


def great_doors(w, log=print):
    y1, y2 = DOOR_Y
    kit.drop(w, DOOR_X - 1, y1, -DOOR_Z, DOOR_X + 1, y2, DOOR_Z)
    kit.air(w, DOOR_X - 1, y1, -DOOR_Z, DOOR_X, y2, DOOR_Z)
    rails = (y1, 150, 156, y2 - 1, y2)
    for y in range(y1, y2 + 1):
        for z in range(-DOOR_Z, DOOR_Z + 1):
            a = abs(z)
            if a == 0:
                w.set(DOOR_X - 1, y, z, "polished_blackstone")               # the seam between the leaves
                continue
            w.set(DOOR_X - 1, y, z, "dark_oak_planks")
            if y == y1:
                w.set(DOOR_X, y, z, "polished_blackstone")                   # the kick plate
            elif y in rails:
                strap = y in (150, 156) and a >= 3
                w.set(DOOR_X, y, z, "gold_block" if strap else kit.log("stripped_dark_oak_log", "z"))
            elif a in (1, DOOR_Z):
                w.set(DOOR_X, y, z, kit.log("stripped_dark_oak_log", "y"))
            elif a == 3 and y in (146, 148, 152, 154, 158, 160):
                w.set(DOOR_X, y, z, kit.button("polished_blackstone_button", "east"))
    # the ends of the straps: a gilded boss on the inner stile
    for y in (150, 156):
        for s in (-1, 1):
            w.set(DOOR_X, y, s * 2, "raw_gold_block")
    # door rings
    for s in (-1, 1):
        w.set(DOOR_X + 1, 146, s * 1, kit.button("polished_blackstone_button", "east"))
    # the hall: a stair up from the forecourt, a plinth course and a band on the walls, lamps
    x1, x2 = HALL
    for z in range(-DOOR_Z, DOOR_Z + 1):
        if w.is_air(x2 + 1, HALL_FLOOR, z):
            w.set(x2 + 1, HALL_FLOOR, z, st("polished_tuff_stairs", "west"))
    for s in (-1, 1):
        z = s * (DOOR_Z + 1)
        for x in range(x1, x2 + 1):
            if not w.is_air(x, HALL_FLOOR + 1, z):
                w.set(x, HALL_FLOOR + 1, z, "polished_deepslate")
            if not w.is_air(x, HALL_FLOOR + 5, z):
                w.set(x, HALL_FLOOR + 5, z, "chiseled_tuff_bricks")
        out = "south" if s < 0 else "north"
        for x in (1, 6):
            if w.is_air(x, HALL_FLOOR + 3, s * DOOR_Z) and not w.is_air(x, HALL_FLOOR + 3, z):
                kit.sconce(w, x, HALL_FLOOR + 3, s * DOOR_Z, out)
        # beside the leaves
        kit.sconce(w, DOOR_X + 1, 147, s * 4, "east")
        # the old cauldrons on fence posts at the hall's mouth: a pedestal with a standing lamp each
        px = x2 + 3
        kit.air(w, px, HALL_FLOOR, s * 4, px, HALL_FLOOR + 2, s * 4)
        w.set(px, HALL_FLOOR, s * 4, "chiseled_tuff")
        w.set(px, HALL_FLOOR + 1, s * 4, slab("polished_tuff_slab"))
        kit.stand(w, px, HALL_FLOOR + 1, s * 4)
    log("palace: the Great Doors in two leaves, the gate hall's stair, band and lamps")


def build(w, log=print):
    grand_stair(w, log)
    great_doors(w, log)
