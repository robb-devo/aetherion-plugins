"""Every house gets what a builder gives a house last (second round): a sill under each window that looks
outside, shutters beside the windows of the timber houses, a hood over each front door, a lamp and a planted tub
beside it, and something standing before the houses along the ways. The Chapel of the Bells gets the bell tower
its name promises.

Nothing is rebuilt here: the pass only adds to faces that look outside (a face looks outside when open sky is at
most three cells in front of it: roofs overhang). It keeps away from everything the plugins hold: the arenas, the
theatre, the story's lamps, the Faded, the rift floors, the gates.
"""
import json
import os

import numpy as np

import check
import core
import decor
import kit
from kit import st

DIRS = {"east": (1, 0), "west": (-1, 0), "south": (0, 1), "north": (0, -1)}
SOFT = ("air", "cave_air", "void_air", "light", "short_grass", "tall_grass", "fern", "large_fern", "vine",
        "dandelion", "poppy", "azure_bluet", "oxeye_daisy", "cornflower", "allium", "pink_petals", "dead_bush",
        "moss_carpet", "snow", "glow_lichen")
TIMBER = ("calcite", "white_terracotta", "diorite", "polished_diorite", "smooth_quartz", "quartz_block",
          "white_concrete", "bricks", "mud_bricks", "packed_mud", "stone_bricks", "cobblestone",
          "mossy_cobblestone", "mossy_stone_bricks", "terracotta", "brown_terracotta", "red_terracotta")
STONE = ("smooth_sandstone", "cut_sandstone", "sandstone", "chiseled_sandstone", "tuff_bricks", "polished_tuff",
         "deepslate_bricks", "polished_deepslate")


def _is_glass(n):
    return n.endswith("glass_pane") or n in ("glass", "tinted_glass") or n.endswith("stained_glass")


def _wood(n):
    return n.endswith(("_planks", "_log", "_wood")) or n.startswith("stripped_")


class Faces:
    def __init__(self, w):
        self.w = w
        names = w.names()
        skip = np.array([n in SOFT or n.endswith(("_leaves", "_banner", "_carpet", "_sign")) or n == "barrier"
                         for n in names])
        solid = ~skip[w.blocks]
        self.top = np.where(solid.any(0), solid.shape[0] - 1 - np.argmax(solid[::-1], 0) + core.Y0, core.Y0 - 1)
        self.keep = self._kept()

    def _kept(self):
        """Cells the pass may not change: what the plugins hold (the same list the check reads)."""
        w = self.w
        k = np.zeros(w.blocks.shape, bool)
        for (x1, y1, z1, x2, y2, z2) in list(check.ANCHORS.values()) + [check.THEATRE]:
            k[w.sl(x1 - 1, y1 - 1, z1 - 1, x2 + 1, y2 + 1, z2 + 1)] = True
        zi, xi = np.mgrid[0:core.SZ, 0:core.SX]
        for (cx, cz, r, _y1, _y2) in check.ARENAS.values():
            k[:, (xi + core.X0 - cx) ** 2 + (zi + core.Z0 - cz) ** 2 <= (r + 4) ** 2] = True
        sites = kit.story(w)
        spots = [(f[0], f[1], f[2], 2) for f in sites["fixtures"]] + [(l[0], l[1], l[2], 2) for l in sites["lamps"]]
        for m in sites["memories"]:
            spots.append((m["x"], m["y"], m["z"], 3))
            spots += [(p[1], p[2], p[3], 2) for p in m["props"]]
        for key in sites["books"]:
            x, y, z = (int(v) for v in key.split(","))
            spots.append((x, y, z, 2))
        with open(os.path.join(check.ITEMS, "exile-rift-ground.json"), encoding="utf-8") as fh:
            for cells in json.load(fh)["districts"].values():
                spots += [(x, y, z, 1) for x, y, z in cells]
        for f in getattr(w, "fix", []):
            spots.append((f[0], f[1], f[2], 2))
        self.lamps = [(f[0], f[1], f[2]) for f in sites["fixtures"]] + [(l[0], l[1], l[2]) for l in sites["lamps"]] \
            + [(f[0], f[1], f[2]) for f in getattr(w, "fix", [])]
        for (fx, fy, fz, r) in spots:
            x, y, z = int(np.floor(fx)), int(np.floor(fy)), int(np.floor(fz))
            k[w.sl(x - r, y - 2, z - r, x + r, y + 3, z + r)] = True
        return k

    def kept(self, x, y, z):
        return bool(self.keep[y - core.Y0, z - core.Z0, x - core.X0])

    def soft(self, x, y, z):
        return self.w.name(x, y, z) in SOFT

    def outside(self, x, y, z, d, reach=3):
        """Does the face of the cell (x, y, z) that looks along d look outside?"""
        dx, dz = DIRS[d]
        for k in range(1, reach + 1):
            cx, cz = x + dx * k, z + dz * k
            if not self.w.inside(cx, y, cz) or not self.soft(cx, y, cz):
                return False
            if y > self.top[cz - core.Z0, cx - core.X0]:
                return True
        return False

    def out_dir(self, x, y, z, pair, reach=3):
        hits = [d for d in pair if self.outside(x, y, z, d, reach)]
        return hits[0] if len(hits) == 1 else None


def windows(w, f, log=print):
    names = w.names()
    glass = np.array([_is_glass(n) for n in names])
    ys, zs, xs = np.nonzero(glass[w.blocks])
    sills = shutters = 0
    for yi, zi, xi in zip(ys.tolist(), zs.tolist(), xs.tolist()):
        x, y, z = xi + core.X0, yi + core.Y0, zi + core.Z0
        if not (core.X0 + 4 < x < core.X0 + core.SX - 4 and core.Z0 + 4 < z < core.Z0 + core.SZ - 4):
            continue
        if f.kept(x, y, z):
            continue
        along_x = not f.soft(x + 1, y, z) and not f.soft(x - 1, y, z)
        along_z = not f.soft(x, y, z + 1) and not f.soft(x, y, z - 1)
        if along_x == along_z:
            continue
        d = f.out_dir(x, y, z, ("south", "north") if along_x else ("east", "west"))
        if d is None:
            continue
        dx, dz = DIRS[d]
        tx, tz = (1, 0) if along_x else (0, 1)
        sides = [w.name(x + tx, y, z + tz), w.name(x - tx, y, z - tz)]
        below = w.name(x, y - 1, z)
        hint = [n for n in sides + [below] if not _is_glass(n)]
        timber = any(n in TIMBER or _wood(n) for n in hint)
        stone = any(n in STONE for n in hint) and not any(_wood(n) for n in hint)
        if not (timber or stone):
            continue
        dark = (x // 14 + z // 14) % 2 == 0
        wood = "dark_oak" if dark else "spruce"
        # the sill: under the lowest pane, one cell out
        sx, sy, sz = x + dx, y - 1, z + dz
        if not _is_glass(below) and below not in SOFT and not below.endswith(("_door", "_trapdoor")) \
                and w.is_air(sx, sy, sz) and f.soft(sx + dx, sy, sz + dz) and not f.kept(sx, sy, sz):
            if stone:
                w.set(sx, sy, sz, kit.slab("smooth_sandstone_slab", top=True))
            else:
                w.set(sx, sy, sz, st(wood + "_stairs", kit.OPP[d], "top"))
            sills += 1
        if not timber:
            continue
        for s in (1, -1):
            ax, az = x + tx * s, z + tz * s
            n = w.name(ax, y, az)
            if _is_glass(n) or n in SOFT or n.endswith(("_door", "_trapdoor", "_stairs", "_slab", "_fence", "_wall")):
                continue
            ox, oz = ax + dx, az + dz
            if w.is_air(ox, y, oz) and not f.kept(ox, y, oz) and f.soft(ox + dx, y, oz + dz):
                w.set(ox, y, oz, kit.trap(wood + "_trapdoor", d))
                shutters += 1
    log("dress: %d window sills, %d shutters" % (sills, shutters))


PAVED = ("stone_bricks", "cracked_stone_bricks", "mossy_stone_bricks", "andesite", "polished_andesite", "gravel",
         "cobblestone", "smooth_stone", "polished_tuff", "tuff_bricks", "smooth_sandstone", "cut_sandstone")

GROUND = ("grass_block", "dirt_path", "coarse_dirt", "dirt", "podzol", "moss_block", "rooted_dirt")
ROOM = ("_planks", "_carpet", "_wool")


def door_out(w, f, x, y, z, along_x):
    """Which way the door whose lower half is (x, y, z) leads outside. Open sky within six cells says so (a door
    stands back under a jetty and a roof's edge; a room has none). Where a lane is roofed over, the floors say it:
    paving or ground before the door, boards or a carpet behind it."""
    pair = ("south", "north") if along_x else ("east", "west")
    d = f.out_dir(x, y, z, pair, reach=6)
    if d is not None:
        return d

    def floors(way):
        dx, dz = DIRS[way]
        return [w.name(x + dx * k, y - 1, z + dz * k) for k in (1, 2)]

    def street(way):
        dx, dz = DIRS[way]
        return f.soft(x + dx, y, z + dz) and f.soft(x + dx, y + 1, z + dz) \
            and all(n in PAVED or n in GROUND for n in floors(way))

    def room(way):
        dx, dz = DIRS[way]
        return any(n.endswith(ROOM) for n in floors(way)) or w.name(x + dx, y, z + dz).endswith("_carpet")

    for out, back in (pair, pair[::-1]):
        if street(out) and room(back) and not street(back):
            return out
    return None


def doors(w, f, log=print):
    names = w.names()
    lower = np.array([n.endswith("_door") and "half=lower" in s for n, s in zip(names, w.palette)])
    ys, zs, xs = np.nonzero(lower[w.blocks])
    lamps = tubs = hoods = 0
    for yi, zi, xi in zip(ys.tolist(), zs.tolist(), xs.tolist()):
        x, y, z = xi + core.X0, yi + core.Y0, zi + core.Z0
        if f.kept(x, y, z) and not any(abs(fx - x) + abs(fz - z) < 7 for fx, _fy, fz in f.lamps):
            continue
        along_x = not f.soft(x + 1, y, z) or not f.soft(x - 1, y, z)
        d = door_out(w, f, x, y, z, along_x)
        if d is None:
            continue
        dx, dz = DIRS[d]
        tx, tz = (1, 0) if along_x else (0, 1)
        hoods += _hood(w, f, x, y, z, d, tx, tz)
        lit = any(abs(fx - x) + abs(fz - z) < 5 and abs(fy - y) < 5 for fx, fy, fz in f.lamps)
        for s in (1, -1):
            ax, az = x + tx * s, z + tz * s
            if w.name(ax, y, az).endswith("_door"):
                ax, az = ax + tx * s, az + tz * s          # a double door: beside the pair
            lx, ly, lz = ax + dx, y + 1, az + dz
            wall = w.name(ax, y + 1, az)
            if not lit and wall not in SOFT and not _is_glass(wall) and not wall.endswith(("_door", "_trapdoor")) \
                    and w.is_air(lx, ly, lz) and not f.kept(lx, ly, lz):
                kit.sconce(w, lx, ly, lz, d)
                f.lamps.append((x, y, z))
                lamps += 1
                lit = True
                continue
            gx, gz = ax + dx, az + dz
            if w.is_air(gx, y, gz) and w.is_air(gx, y + 1, gz) and not f.kept(gx, y, gz) \
                    and w.name(gx, y - 1, gz) not in SOFT and f.soft(gx + dx, y, gz + dz) \
                    and w.name(ax, y, az) not in SOFT and not w.name(ax, y, az).endswith("_door"):
                decor.add(w, "planter", gx, y, gz, yaw=0)
                tubs += 1
    log("dress: %d door hoods, %d door lamps, %d planted tubs" % (hoods, lamps, tubs))


NAME_OF = {v: k for k, v in DIRS.items()}


def _hood(w, f, x, y, z, d, tx, tz):
    """A small hipped hood over the door whose lower half is (x, y, z) and which looks out along d: a slab over
    the door, a stair falling away to either side. Wood on a timber house, sandstone on a stone one. Only where
    the wall goes on above the door and nothing juts out over it already."""
    dx, dz = DIRS[d]
    hy = y + 2
    over = w.name(x, hy, z)
    if over in SOFT or _is_glass(over) or over.endswith(("_door", "_trapdoor", "_stairs", "_slab", "_leaves")):
        return 0
    cells = [(x + dx + tx * s, hy, z + dz + tz * s, s) for s in (-1, 0, 1)]
    for cx, cy, cz, _s in cells:
        if not w.is_air(cx, cy, cz) or f.kept(cx, cy, cz) or not w.is_air(cx, cy + 1, cz) \
                or not f.soft(cx + dx, cy, cz + dz) or not f.soft(cx + dx, cy - 1, cz + dz):
            return 0
    # the two ends lean on a wall too (a door at a corner gets none)
    if any(w.name(x + tx * s, hy, z + tz * s) in SOFT for s in (-1, 1)):
        return 0
    stone = over in STONE
    wood = "dark_oak" if (x // 14 + z // 14) % 2 == 0 else "spruce"
    for cx, cy, cz, s in cells:
        if s == 0:
            w.set(cx, cy, cz, kit.slab("smooth_sandstone_slab" if stone else wood + "_slab", top=True))
        else:
            w.set(cx, cy, cz, st("smooth_sandstone_stairs" if stone else wood + "_stairs",
                                 NAME_OF[(-tx * s, -tz * s)]))
    return 1





def streets(w, f, log=print):
    """What stands before the houses along the paved ways: a bench with its back to a wall, a tub, crates, a
    barrel under a net; one every so often, never before a door, never where the way is narrow."""
    import random
    rng = random.Random(7320)
    names = w.names()
    paved = np.isin(names, PAVED)[w.blocks]
    air = (w.blocks == 0)
    spot = paved[:-3] & air[1:-2] & air[2:-1] & air[3:]
    ys, zs, xs = np.nonzero(spot)
    order = list(range(len(ys)))
    rng.shuffle(order)
    put = []
    for i in order:
        x, y, z = int(xs[i]) + core.X0, int(ys[i]) + core.Y0 + 1, int(zs[i]) + core.Z0
        if not (20 <= x <= 132 and -60 <= z <= 140) or y - 1 != f.top[z - core.Z0, x - core.X0]:
            continue
        if f.kept(x, y, z) or any(abs(px - x) + abs(pz - z) < 8 for px, pz in put):
            continue
        for d, (dx, dz) in DIRS.items():
            back = w.name(x - dx, y, z - dz)
            if back in SOFT or _is_glass(back) or back.endswith(("_door", "_stairs", "_slab", "_fence", "_wall",
                                                               "_trapdoor", "_leaves")):
                continue
            if w.name(x - dx, y + 1, z - dz) in SOFT or w.name(x - dx, y + 2, z - dz) in SOFT:
                continue
            if not all(f.soft(x + dx * k, y + h, z + dz * k) for k in (1, 2, 3) for h in (0, 1)):
                continue
            tx, tz = (0, 1) if dx else (1, 0)
            near_door = any(w.name(x - dx + tx * s, y, z - dz + tz * s).endswith("_door") or
                            f.soft(x - dx + tx * s, y, z - dz + tz * s) for s in (-2, -1, 1, 2))
            if near_door:
                continue
            kind = kit.pick(rng, (("bench", 5), ("planter", 3), ("crates", 2), ("net_barrel", 2)))
            decor.add(w, kind, x, y, z, yaw=kit.yaw_of(dx, dz))
            put.append((x, z))
            break
    log("dress: %d benches, tubs, crates and barrels before the houses" % len(put))


# ------------------------------------------------------------------ the Chapel of the Bells
TOWER = (57, 39, 61, 43)        # the chapel tower's shaft (x1, z1, x2, z2); its masonry ends at y 138
BELFRY = 139


def belfry(w, log=print):
    """The chapel's tower ended in a lump of copper blocks. It gets what a bell tower has: a cornice, an open
    bell chamber on four piers with a bell in it, and a stepped copper helm with a gilded finial."""
    x1, z1, x2, z2 = TOWER
    cx, cz = (x1 + x2) // 2, (z1 + z2) // 2
    copper = "waxed_oxidized_cut_copper"
    n = kit.replace(w, x1 - 1, BELFRY, z1 - 1, x2 + 1, BELFRY + 8, z2 + 1, lambda b: b == copper, "air")

    def ring(y, r, state_for, corner):
        for z in range(cz - r, cz + r + 1):
            for x in range(cx - r, cx + r + 1):
                ex, ez = abs(x - cx) == r, abs(z - cz) == r
                if not (ex or ez) or not w.is_air(x, y, z):
                    continue
                if ex and ez:
                    w.set(x, y, z, corner)
                elif ex:
                    w.set(x, y, z, state_for("west" if x > cx else "east"))
                else:
                    w.set(x, y, z, state_for("north" if z > cz else "south"))

    y = BELFRY
    kit.box(w, x1, y, z1, x2, y, z2, "smooth_sandstone")
    ring(y, 3, lambda d: st("smooth_sandstone_stairs", d, "top"), kit.slab("smooth_sandstone_slab", top=True))
    # the bell chamber: four piers, a low sill in each opening, an arch head over it
    for px, pz in ((x1, z1), (x2, z1), (x1, z2), (x2, z2)):
        kit.box(w, px, y + 1, pz, px, y + 3, pz, "smooth_sandstone")
    for k in (-1, 0, 1):
        for sx, sz in ((cx + k, z1), (cx + k, z2), (x1, cz + k), (x2, cz + k)):
            w.set(sx, y + 1, sz, kit.slab("smooth_sandstone_slab"))
    for k in (-1, 1):
        w.set(cx + k, y + 3, z1, st("smooth_sandstone_stairs", "west" if k < 0 else "east", "top"))
        w.set(cx + k, y + 3, z2, st("smooth_sandstone_stairs", "west" if k < 0 else "east", "top"))
        w.set(x1, y + 3, cz + k, st("smooth_sandstone_stairs", "north" if k < 0 else "south", "top"))
        w.set(x2, y + 3, cz + k, st("smooth_sandstone_stairs", "north" if k < 0 else "south", "top"))
    # the helm: three steps of copper, each a ring of stairs round a filled middle
    kit.box(w, x1, y + 4, z1, x2, y + 4, z2, copper)
    ring(y + 4, 3, lambda d: st(copper + "_stairs", d), kit.slab(copper + "_slab"))
    kit.box(w, x1 + 1, y + 5, z1 + 1, x2 - 1, y + 5, z2 - 1, copper)
    for z in range(z1, z2 + 1):
        for x in range(x1, x2 + 1):
            if (x in (x1, x2)) or (z in (z1, z2)):
                w.set(x, y + 5, z, "air")
    ring(y + 5, 2, lambda d: st(copper + "_stairs", d), kit.slab(copper + "_slab"))
    w.set(cx, y + 6, cz, copper)
    ring(y + 6, 1, lambda d: st(copper + "_stairs", d), kit.slab(copper + "_slab"))
    w.set(cx, y + 7, cz, "gold_block")
    w.set(cx, y + 8, cz, "lightning_rod[facing=up,powered=false,waterlogged=false]")
    w.set(cx, y + 3, cz, "bell[attachment=ceiling,facing=north,powered=false]")
    log("dress: the chapel's bell tower (%d copper blocks became a bell chamber and a helm)" % n)


def build(w, log=print):
    f = Faces(w)
    windows(w, f, log)
    doors(w, f, log)
    streets(w, f, log)
    belfry(w, log)
