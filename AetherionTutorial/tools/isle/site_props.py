"""The island's dressing (2026-12-01, round 4): world props set by hand where a builder would put them, after the
places stand and the plants have grown (sites.after_flora). Robb: "nichts soll da irgendwie zufällig generiert sein
... wir arbeiten ja netzwerkweit extrem viel mit diesen Custom Props".

- finger posts at the forks of the lesson way, each board with the picture of where it goes (decor.signpost);
- the harbour: a rowing boat drawn up on the beach, one moored at the landing steps, a drying rack for the catch
  and lobster pots on the quay;
- sacks of grain at the mill door and at the market, a wheelbarrow at the farm, a rack and pots on the Flat.

Every prop looks for open ground near the spot it was planned for and is left out where there is none, so a moved
building never ends up with a boat in its kitchen.
"""
import layout as L
import decor

SOFTISH = decor.LAMP_SOFT
GROUND = {"grass_block", "dirt", "coarse_dirt", "podzol", "sand", "gravel", "dirt_path", "moss_block", "rooted_dirt",
          "stone", "cobblestone", "andesite", "mossy_cobblestone", "stone_bricks", "mossy_stone_bricks",
          "spruce_planks", "oak_planks", "dark_oak_planks", "polished_andesite", "packed_mud", "mud_bricks",
          "smooth_stone", "cracked_stone_bricks", "tuff", "granite", "diorite", "red_sand", "farmland", "clay"}


def _spot(w, t, x, z, high=2, reach=2, off_path=True, keep=(), fits=None):
    """Open ground at or near (x, z): (x, y, z) with y the first free cell over it, or None. keep: (x, z, r) points
    the spot stays more than r blocks away from (the middle of a cell is x + 0.5); fits(x, y, z): one more test."""
    best = None
    for dx in range(-reach, reach + 1):
        for dz in range(-reach, reach + 1):
            cx, cz = x + dx, z + dz
            if not t.inb(cx, cz) or not t.is_land(cx, cz):
                continue
            if off_path and t.path[cz - L.Z0, cx - L.X0]:
                continue
            if any((cx + 0.5 - kx) ** 2 + (cz + 0.5 - kz) ** 2 < r * r for (kx, kz, r) in keep):
                continue
            y = None
            for yy in range(t.h(cx, cz) + 4, t.h(cx, cz) - 3, -1):
                if w.name(cx, yy - 1, cz) in GROUND and w.name(cx, yy, cz) in SOFTISH:
                    y = yy
                    break
            if y is None or not all(w.name(cx, y + k, cz) in SOFTISH for k in range(high)):
                continue
            if fits is not None and not fits(cx, y, cz):
                continue
            d = dx * dx + dz * dz
            if best is None or d < best[0]:
                best = (d, cx, y, cz)
    return None if best is None else (best[1], best[2], best[3])


def _put(w, t, name, x, z, yaw, high=1, reach=2, solid=False, off_path=True, scale=None):
    at = _spot(w, t, x, z, high, reach, off_path)
    if at is None:
        return False
    sx, sy, sz = at
    decor.put(w, name, sx + 0.5, sy, sz + 0.5, yaw=yaw, scale=scale)
    if solid and w.name(sx, sy, sz) in decor.SOFT:
        w.set(sx, sy, sz, "barrier")
    return True


# Finger posts at the forks of the lesson way: (x, z, [(destination, dx, dz), ...]) the boards top down.
POSTS = [
    (-14, -47, [("camp", 30, -12), ("quarry", -10, 30), ("bell", -40, 0)]),          # the foot of the Bell Steps
    (-15, -16, [("forge", 30, 32), ("camp", 30, -40), ("quarry", -10, -4)]),          # Grett's corner of the quarry
    (10, 20, [("village", 24, 26), ("quarry", -24, -36), ("watch", 60, 10)]),         # by the forge bridge
    (32, 42, [("harbour", -6, 36), ("farm", -40, 6), ("fold", 18, -16)]),             # the village square
    (49, 38, [("fold", 2, -16), ("watch", 22, -8), ("village", -14, 8)]),             # the fork on the Tower Meadow
    (29, 74, [("flat", 44, 14), ("village", 8, -30), ("light", 90, -96)]),            # the harbour
]


def prepare(t):
    pass


def build(w, t):
    pass


def _post_keep(w):
    """Where a finger post must not stand (Robb 2026-12-01: Nell "steht direkt neben einem Schild", the post by the
    forge bridge stood inside the bridge lamp): clear of every prop and lamp by 2.5 blocks, of the people by 3."""
    keep = [(p["x"], p["z"], 2.5) for p in w.props]
    keep += [(lx + 0.5, lz + 0.5, 2.5) for (lx, ly, lz) in decor.lamps(w)]
    import check_cast
    keep += [(m["x"] + 0.5, m["z"] + 0.5, 3.0) for key, m in w.marks.items() if key in check_cast.CAST]
    return keep


def _boards_clear(w, x, y, z):
    """The boards reach a block out from the post at its upper two cells: those cells round it are open."""
    return all(w.name(x + dx, y + up, z + dz) in SOFTISH
               for up in (1, 2) for dx in (-1, 0, 1) for dz in (-1, 0, 1) if dx or dz)


def after_flora(w, t, forest):
    n = 0
    keep = _post_keep(w)
    for (x, z, boards) in POSTS:
        at = None
        for reach in (3, 4, 5):
            at = _spot(w, t, x, z, high=3, reach=reach, keep=keep, fits=lambda cx, cy, cz: _boards_clear(w, cx, cy, cz))
            if at:
                break
        if at and decor.signpost(w, at[0], at[1], at[2], boards):
            keep.append((at[0] + 0.5, at[2] + 0.5, 2.5))
            n += 1
    # the harbour: a boat drawn up on the beach (bow up the sand, the stern to the water)
    _put(w, t, "rowboat", 46, 85, 180, high=1, reach=3, solid=False, off_path=False)
    _put(w, t, "fish_rack", 37, 77, 0, high=2, reach=2, off_path=False)
    _put(w, t, "creels", 30, 77, 15, high=1, reach=2, solid=True, off_path=False)
    _put(w, t, "creels", 20, 76, -40, high=1, reach=2, solid=True, off_path=False)
    # the mill and the market: grain in sacks
    _put(w, t, "sacks", 1, 37, 20, high=1, reach=2, solid=True)
    _put(w, t, "sacks", 44, 54, -150, high=1, reach=1, solid=True)
    _put(w, t, "sacks", 54, 43, 80, high=1, reach=1, solid=True)
    # the farm: a wheelbarrow by the barn, sacks by the farmhouse door
    _put(w, t, "wheelbarrow", -27, 58, 40, high=1, reach=2)
    _put(w, t, "sacks", -33, 58, 120, high=1, reach=2, solid=True)
    # the Flat: the herring weir's rack and pots
    _put(w, t, "fish_rack", 64, 93, 20, high=2, reach=3, off_path=False)
    _put(w, t, "creels", 61, 95, -30, high=1, reach=3, solid=True, off_path=False)
    return n
