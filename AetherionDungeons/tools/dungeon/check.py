"""The checks every room has to pass before it goes into a pool.

  python check.py floor1                  all rooms of a floor module
  python check.py floor1 f1_cell_block    one room

What is checked (HANDOFF 2c, 2d and Robb's rules):
  hull      the room is closed: air touches the template's faces only in its door mouths, no hole into the void
  doors     every mouth 5 x 4 free with a full floor under it
  walk      every pad and the loot anchor can be walked to from every door and back (step up 1, drop 3)
  pads      on walkable floor, 3 of headroom, 6 or more from every mouth, count by class
  light     block light on every pad, and how dark the darkest walkable cell is
  blocks    the audit: nothing that glows, burns, acts, opens or respawns; gravel and sand lie on something
  props     budget by class, no prop inside a block, every lamp has its light block, nothing on a seam
"""
import importlib
import json
import os
import shutil
import sys
import tempfile
from collections import deque

import numpy as np

import core

PASS = ("air", "light", "water")
NO_SUPPORT = PASS + ("iron_bars", "chain", "barrier")
BANNED = ("lantern", "torch", "campfire", "fire", "lava", "magma_block", "glowstone", "sea_lantern", "shroomlight",
          "froglight", "candle", "_bed", "chest", "barrel", "furnace", "smoker", "anvil", "grindstone", "cauldron",
          "lectern", "sculk", "spawner", "crafting_table", "smithing_table", "loom", "brewing_stand", "hopper",
          "dispenser", "dropper", "tnt", "end_rod", "redstone_lamp", "beacon", "conduit", "jack_o_lantern",
          "respawn_anchor", "glow_lichen", "amethyst_cluster", "amethyst_bud", "enchanting_table", "ender_chest",
          "shulker", "composter", "stonecutter", "cartography_table", "fletching_table", "bell", "jukebox",
          "note_block", "piston", "observer", "portal", "command_block", "structure_block", "soul_", "crying_obsidian",
          "pressure_plate", "tripwire", "button", "lever", "door", "sign", "banner", "skull", "head", "pot",
          "item_frame", "armor_stand", "cobweb", "powder_snow", "pointed_dripstone", "sweet_berry", "cactus",
          "wither_rose", "dragon_egg", "bee", "infested")
BANNED_OK = ("iron_trapdoor", "trapdoor")          # closed trapdoors as grates and hatches are scenery
FALLS = ("gravel", "sand", "red_sand", "concrete_powder")
PADS = {"SMALL": (6, 12), "MEDIUM": (8, 14), "LARGE": (10, 18), "HUGE": (12, 22), "WARDEN": (8, 18),
        "BOSS": (0, 30), "LOBBY": (0, 0), "EXIT": (0, 0), "CORRIDOR": (0, 4), "HUB": (0, 0)}
BUDGET = {"SMALL": 60, "MEDIUM": 90, "LARGE": 130, "HUGE": 180, "WARDEN": 150, "BOSS": 180, "LOBBY": 90,
          "EXIT": 70, "CORRIDOR": 14, "HUB": 300}
MIN_PAD_LIGHT = 5
_light = None


def light_of(room):
    """Block light per cell, [y][z][x] of the room's own cells, as the game spreads it."""
    global _light
    if _light is None:
        path = os.path.join(core.REPO, "AetherionMining", "tools", "isle", "light.py")
        spec = importlib.util.spec_from_file_location("isle_light", path)
        _light = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(_light)
    tmp = tempfile.mkdtemp(prefix="dgncheck")
    try:
        room.w.dump(tmp)
        _light.compute(tmp)
        meta = json.load(open(os.path.join(tmp, "meta.json"), encoding="utf-8"))
        lg = np.fromfile(os.path.join(tmp, "light.u8"), dtype=np.uint8).reshape(meta["sy"], meta["sz"], meta["sx"])
        return (lg & 15)[:room.H + room.D, :room.S, :room.S].copy()
    finally:
        shutil.rmtree(tmp, ignore_errors=True)


def names_of(room):
    pal = [core.W.base_name(s) for s in room.w.palette]
    return np.array(pal, dtype=object)[room.sub]


def mouth_cells(room, side):
    c, S, h = room.c, room.S, core.DOOR_HALF
    for a in range(c - h, c + h + 1):
        for y in range(1, core.DOOR_H + 1):
            yield {"MINZ": (a, y, 0), "MAXZ": (a, y, S - 1), "MINX": (0, y, a), "MAXX": (S - 1, y, a)}[side]


def walk_graph(names):
    """feet[y][z][x]: a player or a monster can stand with its feet in this cell."""
    passable = np.isin(names, PASS)
    support = ~np.isin(names, NO_SUPPORT)
    feet = np.zeros(names.shape, bool)
    feet[1:-1] = passable[1:-1] & passable[2:] & support[:-2]
    return feet, passable


def reach(feet, passable, starts, reverse=False):
    """Cells reachable on foot from the start cells: a step up of 1, a drop of up to 3."""
    Y, Z, X = feet.shape
    seen = np.zeros(feet.shape, bool)
    q = deque()
    for s in starts:
        if feet[s]:
            seen[s] = True
            q.append(s)
    while q:
        y, z, x = q.popleft()
        for dz, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            nz, nx = z + dz, x + dx
            if not (0 <= nz < Z and 0 <= nx < X):
                continue
            for dy in ((-1, 0, 1, 2, 3) if reverse else (1, 0, -1, -2, -3)):
                ny = y + dy
                if not (0 < ny < Y - 1) or not feet[ny, nz, nx] or seen[ny, nz, nx]:
                    continue
                # walking the edge a -> b (forward: here -> there; backward search: there -> here)
                (ay, az, ax), (by, bz, bx) = ((ny, nz, nx), (y, z, x)) if reverse else ((y, z, x), (ny, nz, nx))
                hi = max(ay, by)
                if by > ay:                              # a step up: headroom to jump where one stands
                    ok = passable[ay + 2, az, ax] if ay + 2 < Y else False
                else:                                    # level or a drop: the column one falls through is open
                    ok = all(passable[k, bz, bx] for k in range(by, min(hi + 2, Y)))
                if not (ok and passable[hi, bz, bx] and passable[min(hi + 1, Y - 1), bz, bx]):
                    continue
                seen[ny, nz, nx] = True
                q.append((ny, nz, nx))
    return seen


def check(room, strict=True):
    """Returns (errors, notes). A room with errors does not go into a pool."""
    err, note = [], []
    S, H, D = room.S, room.H, room.D
    names = names_of(room)
    sub = room.sub
    air = room.air
    names[(sub == 0) & ~air] = "rock"                # what was never carved is solid, whatever the array holds
    # --- hull
    mouths = set()
    for side in room.doors:
        mouths.update(mouth_cells(room, side))
    edge = np.zeros(air.shape, bool)
    edge[:, 0, :] = edge[:, -1, :] = edge[:, :, 0] = edge[:, :, -1] = True
    edge[0] = edge[-1] = True
    ys, zs, xs = np.nonzero(air & edge)
    abyss = room.abyss if getattr(room, "abyss", None) is not None else np.zeros((S, S), bool)
    leak = [(x, y - D, z) for y, z, x in zip(ys.tolist(), zs.tolist(), xs.tolist())
            if (x, y - D, z) not in mouths and not (y == 0 and abyss[z, x] and 0 < x < S - 1 and 0 < z < S - 1)]
    if leak:
        err.append("hull: air on the template's face outside a door mouth, e.g. %s (%d cells)" % (leak[0], len(leak)))
    void = (sub == 0) & ~air
    near = np.zeros(air.shape, bool)
    near[1:] |= air[:-1]
    near[:-1] |= air[1:]
    near[:, 1:] |= air[:, :-1]
    near[:, :-1] |= air[:, 1:]
    near[:, :, 1:] |= air[:, :, :-1]
    near[:, :, :-1] |= air[:, :, 1:]
    hole = void & near
    if hole.any():
        y, z, x = [int(v[0]) for v in np.nonzero(hole)]
        err.append("hull: a hole into the void beside the air at %s (%d cells)" % ((x, y - D, z), int(hole.sum())))
    # --- doors
    for side in room.doors:
        for (x, y, z) in mouth_cells(room, side):
            if names[y + D, z, x] not in ("air", "light"):
                err.append("doors: %s mouth is not free at %s (%s)" % (side, (x, y, z), names[y + D, z, x]))
                break
            if y == 1 and names[D, z, x] in NO_SUPPORT:
                err.append("doors: no floor under the %s mouth at %s" % (side, (x, 0, z)))
                break
    # --- walk
    feet, passable = walk_graph(names)
    c, h = room.c, core.DOOR_HALF
    door_feet = {"MINZ": (D + 1, 0, c), "MAXZ": (D + 1, S - 1, c), "MINX": (D + 1, c, 0), "MAXX": (D + 1, c, S - 1)}
    goals = []
    for p in room.pads:
        goals.append(("pad %s" % (p,), (D + 1 + (p[2] if len(p) > 2 else 0), p[1], p[0])))
    if room.loot:
        goals.append(("loot %s" % (room.loot,), (D + 1 + (room.loot[2] if len(room.loot) > 2 else 0),
                                                 room.loot[1], room.loot[0])))
    for side in room.doors:
        goals.append(("door " + side, door_feet[side]))
    for key in ("spawn", "warden", "boss", "shrine", "reliquary", "arrival", "keeper", "scribe", "station", "gather",
                "door_f1", "door_f2", "door_f3"):
        for v in room.marks.get(key, []):
            at = v["at"] if isinstance(v, dict) else v            # [x, y, z] or [x, y, z, yaw], y 1 = on the floor
            goals.append(("%s %s" % (key, at), (D + int(at[1]), int(at[2]), int(at[0]))))
    for label, g in goals:
        if not feet[g]:
            err.append("walk: %s is not a place to stand (%s under it, %s in it)"
                       % (label, names[g[0] - 1, g[1], g[2]], names[g]))
    starts = [door_feet[s] for s in room.doors] or [g for _, g in goals[:1]]
    for s in starts:
        fwd = reach(feet, passable, [s])
        back = reach(feet, passable, [s], reverse=True)
        for label, g in goals:
            if feet[g] and not fwd[g]:
                err.append("walk: %s cannot be reached from %s" % (label, s[::-1]))
            elif feet[g] and not back[g]:
                err.append("walk: from %s there is no way back to %s" % (label, s[::-1]))
        break_after_first = len(err) > 12
        if break_after_first:
            break
    if starts:
        both = reach(feet, passable, starts[:1]) & reach(feet, passable, starts[:1], reverse=True)
        trap = reach(feet, passable, starts[:1]) & ~both
        if trap.any():
            y, z, x = [int(v[0]) for v in np.nonzero(trap)]
            (err if strict else note).append("walk: a trap: %d cells can be entered but not left, e.g. %s"
                                             % (int(trap.sum()), (x, y - D, z)))
    # --- pads
    lo, hi = PADS.get(room.cls, (0, 99))
    if not lo <= len(room.pads) <= hi:
        err.append("pads: %d for class %s (%d..%d)" % (len(room.pads), room.cls, lo, hi))
    for p in room.pads:
        y = D + 1 + (p[2] if len(p) > 2 else 0)
        if y + 2 < names.shape[0] and names[y + 2, p[1], p[0]] not in PASS:
            err.append("pads: %s has less than 3 of headroom" % (p,))
        for side in room.doors:
            mx, _, mz = next(iter(mouth_cells(room, side)))
            cx, cz = {"MINZ": (c, 0), "MAXZ": (c, S - 1), "MINX": (0, c), "MAXX": (S - 1, c)}[side]
            if abs(p[0] - cx) + abs(p[1] - cz) < 6 and len(p) < 3:
                err.append("pads: %s is nearer than 6 to the %s mouth" % (p, side))
    # --- light
    lg = light_of(room)
    for p in room.pads:
        y = D + 1 + (p[2] if len(p) > 2 else 0)
        if lg[y, p[1], p[0]] < MIN_PAD_LIGHT:
            err.append("light: pad %s has block light %d (min %d)" % (p, int(lg[y, p[1], p[0]]), MIN_PAD_LIGHT))
    if starts:
        walk = both if both.any() else feet
        vals = lg[walk]
        if vals.size:
            note.append("light on walkable floor: min %d, mean %.1f, %d %% under 4"
                        % (int(vals.min()), float(vals.mean()), int(100 * (vals < 4).mean())))
            if (vals < 4).mean() > 0.30:
                (err if strict else note).append("light: %d %% of the walkable floor is under 4"
                                                 % int(100 * (vals < 4).mean()))
    # --- blocks
    kinds, counts = np.unique(names, return_counts=True)
    for k, n in zip(kinds.tolist(), counts.tolist()):
        if k in ("air", "light", "barrier"):
            continue
        if any(b in k for b in BANNED) and not any(k.endswith(ok) or k == ok for ok in BANNED_OK):
            err.append("blocks: %s x%d is not allowed in a dungeon room" % (k, n))
    for fall in FALLS:
        ys, zs, xs = np.nonzero(names == fall)
        for y, z, x in zip(ys.tolist(), zs.tolist(), xs.tolist()):
            if y == 0 or names[y - 1, z, x] in NO_SUPPORT:
                err.append("blocks: %s at %s lies on nothing" % (fall, (x, y - D, z)))
                break
    note.append("blocks: %d cells, %d kinds" % (int((sub != 0).sum()), len(kinds) - 1))
    # --- props
    budget = BUDGET.get(room.cls, 90)
    if len(room.props) > budget:
        err.append("props: %d over the budget of %d for %s" % (len(room.props), budget, room.cls))
    note.append("props: %d of %d, %d lamps" % (len(room.props), budget, len(room.lamps)))
    meta = core.props_meta()
    for e in room.props:
        if e["name"] not in meta:
            err.append("props: no model %s" % e["name"])
            continue
        x, y, z = int(np.floor(e["x"])), int(np.floor(e["y"] + 0.01)), int(np.floor(e["z"]))
        if not (0 <= x < S and 0 <= z < S and -D <= y < H):
            err.append("props: %s at %s is outside the template" % (e["name"], (e["x"], e["y"], e["z"])))
        elif names[y + D, z, x] not in PASS + ("chain", "barrier", "snow") and not e.get("inset"):
            err.append("props: %s at %s stands inside %s" % (e["name"], (e["x"], e["y"], e["z"]), names[y + D, z, x]))
    for (cell, level, name) in room.lamps:
        if names[cell[1] + D, cell[2], cell[0]] != "light":
            err.append("props: the lamp %s at %s has lost its light block" % (name, cell))
    # --- seams: a seam breaks into water (floe_break, three cells wide), so nothing may stand on it
    for m in room.marks.get("seam", []):
        x1, y1, z1, x2, y2, z2 = m["at"] if isinstance(m, dict) else m
        along_x = x2 - x1 >= z2 - z1
        bx1, bx2 = (x1, x2) if along_x else (x1 - 1, x2 + 1)
        bz1, bz2 = (z1 - 1, z2 + 1) if along_x else (z1, z2)
        for e in room.props:
            x, z = int(np.floor(e["x"])), int(np.floor(e["z"]))
            if bx1 <= x <= bx2 and bz1 <= z <= bz2 and y1 < e["y"] <= y1 + 5:
                err.append("props: %s at %s stands on the seam %s" % (e["name"], (e["x"], e["y"], e["z"]),
                                                                       (x1, y1, z1, x2, y2, z2)))
    return err, note


def main(argv):
    mod = importlib.import_module(argv[1])
    ids = argv[2:] or sorted(mod.ROOMS)
    bad = 0
    for rid in ids:
        room = mod.ROOMS[rid]()
        err, note = check(room)
        print("%-24s %-7s %2d %s  %s" % (rid, room.cls, room.S, "FAIL" if err else "ok  ", "; ".join(note)))
        for e in err:
            print("    " + e)
        bad += bool(err)
    print("%d rooms, %d failed" % (len(ids), bad))
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
