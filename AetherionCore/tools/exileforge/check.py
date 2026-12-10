"""What must still be true after the forge ran: the plugins' fixed places stand untouched, the story's lamps,
Faded, books and the rifts' floors are where the data says, nobody is walled in, and nothing was built that the
network does not want (vanilla lanterns and torches, leaves that decay).

  called by forge.py; prints its findings and returns the number of faults.
"""
import json
import os

import numpy as np
from scipy import ndimage

import core
import kit
import scan

HERE = os.path.dirname(os.path.abspath(__file__))
ITEMS = os.path.normpath(os.path.join(HERE, "..", "..", "..", "AetherionItems", "src", "main", "resources"))

# boxes the plugins count on (x1, y1, z1, x2, y2, z2): no cell in them may differ from the survey.
# The second round rebuilt the lift (its shaft, both gates: ExileLift is new with it), the great doors and the
# palace stair, and the court before the crater's bars; what the plugins need there now is asked in round2().
ANCHORS = {
    "spawn": (160, 72, 4, 165, 76, 9),
    "arrival dock and barge": (156, 69, 10, 171, 78, 18),     # ExileArrival copies 157..169 / 70..76 / 12..16
    "crater grille": (71, 117, -72, 75, 121, -72),
    "observatory door": (-96, 157, -168, -94, 159, -165),
    "theatre door": (10, 143, 65, 11, 156, 73),
    "garden gate": (-59, 135, 118, -57, 139, 122),
    "Caedmon's sword": (92, 98, -116, 100, 112, -108),
    "music box": (-38, 145, 67, -33, 149, 72),
    "theatre floor": (-16, 143, 66, -9, 147, 73),
    "the saint's stage": (-30, 200, 60, -11, 240, 80),
    "star ring": (-130, 156, -169, -123, 160, -162),
    "the Maw": (-132, 128, 82, -123, 139, 91),
}
# blocks that only join up with their neighbours: a bar that lost a neighbour is still the bar
JOINING = ("iron_bars", "chain")
# nothing new may stand in these (boss districts): centre x, z, radius, y1, y2
ARENAS = {"crater": (96, -112, 43, 95, 180), "observatory": (-114, -166, 24, 150, 200),
          "garden": (-124, 44, 38, 128, 175)}
THEATRE = (-55, 142, 43, 9, 230, 95)
BANNED = ("lantern", "soul_lantern", "torch", "wall_torch", "soul_torch", "soul_wall_torch", "campfire",
          "soul_campfire", "end_rod", "fire", "lava", "barrel", "chest", "anvil", "furnace", "smoker",
          "blast_furnace", "cherry_leaves", "spore_blossom", "villager")


def op_t_of(w):
    return w.is_name(scan.is_open)


def round2(w, op_t, log):
    """What the plugins need of the places the second round rebuilt."""
    names = w.names()
    B = w.blocks
    faults = 0

    def bad(msg):
        nonlocal faults
        faults += 1
        log("  !! " + msg)

    def nm(x, y, z):
        return names[B[y - core.Y0, z - core.Z0, x - core.X0]]

    def free(x, y, z):
        return bool(op_t[B[y - core.Y0, z - core.Z0, x - core.X0]])

    if not getattr(w, "fix_drop", None):
        return 0                                        # a run of the first round only
    # the King's Lift (ExileLift): the cage's way from the quay's floor to under the head beam, the riders' way
    # through both gates, a barrier in each gate so nobody walks into the shaft
    way = [(x, y, z) for x in (133, 134, 135) for z in (25, 26, 27) for y in range(73, 113)]
    n = sum(1 for c in way if not free(*c))
    if n:
        bad("the lift: %d cells stand in the cage's way" % n)
    for gx, y0, side in ((138, 73, (136, 137, 139, 140)), (130, 105, (131, 132, 129, 128))):
        if any(nm(gx, y0 + dy, z) != "barrier" for dy in (0, 1, 2) for z in (25, 26, 27)):
            bad("the lift: the gate at x %d has no barrier in it" % gx)
        if any(not free(x, y0 + dy, z) for x in side for dy in (0, 1) for z in (25, 26, 27)):
            bad("the lift: the way through the gate at x %d is not free" % gx)
        if any(free(x, y0 - 1, 26) for x in side[2:]):
            bad("the lift: no floor before the gate at x %d" % gx)
    # the great doors' rite (ExileDoors GREAT_DOORS -1.5 143 0.5, four wide and eight high): one stands in the
    # gate hall (its floor is one step over the forecourt) before the leaves and clicks them
    if any(not free(x, y, z) for x in (-1, 0) for y in (144, 145, 146) for z in (-1, 0, 1)) \
            or any(free(x, 143, z) for x in (-1, 0) for z in (-1, 0, 1)):
        bad("the great doors: the place before the leaves is not free")
    if any(free(-4, y, z) for y in (145, 146, 147) for z in (-1, 0, 1)):
        bad("the great doors: no leaf where one clicks")
    # the crater's bars (ExileDoors gate): one stands outside at 73.5 117 -69.5
    if not (free(73, 117, -70) and free(73, 118, -70)) or free(73, 116, -70):
        bad("the crater gate: one cannot stand before the bars")
    # every lamp the round set: its light is there, a post stands on something
    dark = 0
    for f in w.fix:
        x, y, z = int(np.floor(f[0])), int(np.floor(f[1])), int(np.floor(f[2]))
        if f[3].startswith("lamps/post"):
            if nm(x, y, z) != "barrier" or free(x, y - 1, z):
                bad("lamp post at %d %d %d does not stand" % (x, y, z))
            continue
        cells = names[B[y - 1 - core.Y0:y + 2 - core.Y0, z - 1 - core.Z0:z + 2 - core.Z0, x - 1 - core.X0:x + 2 - core.X0]]
        if not (cells == "light").any():
            dark += 1
    if dark:
        bad("%d lamps of the second round have no light" % dark)
    return faults


def run(w, extra, log=print):
    faults = 0
    names = w.names()
    B, O = w.blocks, w.orig
    ch = B != O

    def bad(msg):
        nonlocal faults
        faults += 1
        log("  !! " + msg)

    # ---- the plugins' fixed places
    for name, (x1, y1, z1, x2, y2, z2) in ANCHORS.items():
        sl = w.sl(x1, y1, z1, x2, y2, z2)
        nb, no = names[B[sl]], names[O[sl]]
        n = int((ch[sl] & ~((nb == no) & np.isin(nb, JOINING) | (nb == no) & np.char.endswith(nb, "_wall")
                            | (nb == no) & np.char.endswith(nb, "_fence") | (nb == no) & np.char.endswith(nb, "_pane"))
                 ).sum())
        if n:
            bad("%s: %d cells changed in its box" % (name, n))
    faults += round2(w, op_t_of(w), log)
    zi, xi = np.mgrid[0:core.SZ, 0:core.SX]
    op_t = w.is_name(scan.is_open)
    post_cols = np.zeros((core.SZ, core.SX), bool)        # a lamp post changed for its prop is no fault anywhere
    for x, _y, z, _k, _yaw, _s in extra.get("posts", []):
        post_cols[int(np.floor(z)) - core.Z0 - 1:int(np.floor(z)) - core.Z0 + 2,
                  int(np.floor(x)) - core.X0 - 1:int(np.floor(x)) - core.X0 + 2] = True
    for name, (cx, cz, r, y1, y2) in ARENAS.items():
        # the fight's ground: wherever one could stand in the district, and the room round it
        opv = op_t[O[y1 - core.Y0 - 1:y2 - core.Y0 + 1]]
        st = opv[1:-1] & opv[2:] & ~opv[:-2]
        st &= ((xi + core.X0 - cx) ** 2 + (zi + core.Z0 - cz) ** 2 <= r * r)[None]
        room = ndimage.binary_dilation(st, structure=np.ones((3, 3, 3), bool), iterations=2)
        room[1:] |= room[:-1]
        m = room & ch[y1 - core.Y0:y2 - core.Y0] & ~post_cols[None]
        if m.any():
            ys, zs, xs = np.nonzero(m)
            bad("%s: %d cells changed within two blocks of the fight's ground (first at %d %d %d)" %
                (name, int(m.sum()), int(xs[0]) + core.X0, int(ys[0]) + y1, int(zs[0]) + core.Z0))
    x1, y1, z1, x2, y2, z2 = THEATRE
    n = int(ch[w.sl(x1, y1, z1, x2, y2, z2)].sum())
    if n:
        bad("theatre: %d cells changed in its box" % n)

    # ---- the story's data
    sites = kit.story(w)        # without what the second round took away or wrote itself (round2() asks those)
    gone = 0
    for x, y, z, key, _a, soul, hanging in sites["lamps"]:
        n = names[B[y - core.Y0, z - core.Z0, x - core.X0]]
        if n not in ("lantern", "soul_lantern", "light"):
            gone += 1
    if gone:
        bad("%d of the story's lamps have no lantern or light any more" % gone)
    moved = 0
    for f in sites["fixtures"]:
        if f[3].startswith("lamps/post"):
            continue
        x, y, z = int(np.floor(f[0])), int(np.floor(f[1])), int(np.floor(f[2]))
        if ch[y - 1 - core.Y0:y + 2 - core.Y0, z - 1 - core.Z0:z + 2 - core.Z0, x - 1 - core.X0:x + 2 - core.X0].any():
            moved += 1
    if moved:
        bad("%d wall and hanging lamps of the story: the map changed right at them" % moved)
    for m in sites["memories"]:
        spots = [(m["x"], m["y"], m["z"])] + [(p[1], p[2], p[3]) for p in m["props"]]
        for (fx, fy, fz) in spots:
            x, y, z = int(np.floor(fx)), int(np.floor(fy)), int(np.floor(fz))
            col = B[y - core.Y0:y + 2 - core.Y0, z - core.Z0, x - core.X0]
            was = O[y - core.Y0:y + 2 - core.Y0, z - core.Z0, x - core.X0]
            if (col != was).any() and not op_t[col].all():
                bad("the Faded %s: something new stands at %d %d %d" % (m["id"], x, y, z))
            if ch[y - 1 - core.Y0, z - core.Z0, x - core.X0] and B[y - 1 - core.Y0, z - core.Z0, x - core.X0] == 0:
                bad("the Faded %s: the floor is gone at %d %d %d" % (m["id"], x, y - 1, z))
    for key in sites["books"]:
        x, y, z = (int(v) for v in key.split(","))
        if names[B[y - core.Y0, z - core.Z0, x - core.X0]] != "lectern":
            bad("book at %s: no lectern there" % key)
    with open(os.path.join(ITEMS, "exile-rift-ground.json"), encoding="utf-8") as fh:
        rifts = json.load(fh)["districts"]
    lost = 0
    total = 0
    for d, cells in rifts.items():
        for x, y, z in cells:
            total += 1
            col = B[y - 1 - core.Y0:y + 3 - core.Y0, z - core.Z0, x - core.X0]
            if (col != O[y - 1 - core.Y0:y + 3 - core.Y0, z - core.Z0, x - core.X0]).any():
                lost += 1
    if lost:
        bad("%d of %d rift floors changed" % (lost, total))

    # ---- nobody is walled in: where one could stand on something built before, one still can, and every such
    # place is still joined to what it was joined to
    def stand_of(V):
        op = op_t[V]
        soil = w.is_name(lambda n: n in ("grass_block", "dirt", "coarse_dirt", "rooted_dirt", "moss_block",
                                         "podzol") or n.endswith(("_leaves", "_log", "_wood")))[V]
        st = np.zeros_like(op)
        st[1:-1] = op[1:-1] & op[2:] & ~op[:-2]
        paved = np.zeros_like(op)
        paved[1:-1] = st[1:-1] & ~soil[:-2]
        return st, paved
    y1, y2 = 60 - core.Y0, 240 - core.Y0
    st0, paved0 = stand_of(O[y1:y2])
    st1, _p = stand_of(B[y1:y2])
    lost = paved0 & ~st1
    # a lamp post's own cell was never walkable; the Sun Court's old plinth and stones are gone on purpose
    zz, xx = np.mgrid[0:core.SZ, 0:core.SX]
    court = ((xx + core.X0 + 22) ** 2 + (zz + core.Z0 + 108) ** 2 <= 47 ** 2)[None]
    lost_out = lost & ~court
    lost_out &= ~post_cols[None]                        # the top of an old lamp post was no place to stand
    n = int(lost_out.sum())
    if n:
        ys, zs, xs = np.nonzero(lost_out)
        where = sorted({(int(x) + core.X0, int(y) + y1 + core.Y0, int(z) + core.Z0)
                        for y, z, x in zip(ys[:400], zs[:400], xs[:400])})
        log("  note: %d paved places are no longer free to stand on (first: %s)" % (n, where[:12]))
    struct = np.zeros((3, 3, 3), bool)
    struct[:, 1, :] = True
    struct[:, :, 1] = True
    lab0, _n0 = ndimage.label(st0, structure=struct)
    lab1, _n1 = ndimage.label(st1, structure=struct)
    sizes0 = np.bincount(lab0.ravel())
    split = 0
    for i in np.nonzero(sizes0 >= 400)[0]:
        if i == 0:
            continue
        m = (lab0 == i) & st1
        ids, counts = np.unique(lab1[m], return_counts=True)
        counts = counts[ids != 0]
        if len(counts) > 1:
            small = np.sort(counts)[:-1]
            if small.sum() > 30:
                split += 1
                log("  note: a walked region of %d cells now falls into %d pieces (the lesser ones: %s)"
                    % (int(sizes0[i]), len(counts), small[-6:].tolist()))
    if split:
        bad("%d walked regions were cut apart" % split)

    # ---- nothing the network does not want
    new_ids = np.unique(B[ch])
    for i in new_ids.tolist():
        n = names[i]
        if n in BANNED:
            bad("new %s blocks: %d" % (n, int((B[ch] == i).sum())))
        if n.endswith("_leaves") and "persistent=true" not in w.palette[i]:
            bad("new leaves that would decay: %s" % w.palette[i])
        if n.endswith("candle") and "lit=true" in w.palette[i]:
            bad("new lit candle")
    posts = extra.get("posts", []) + extra.get("court_posts", [])
    for x, y, z, _k, _yaw, _s in posts:
        xi_, yi_, zi_ = int(np.floor(x)) - core.X0, int(y) - core.Y0, int(np.floor(z)) - core.Z0
        if names[B[yi_, zi_, xi_]] != "barrier" or B[yi_ - 1, zi_, xi_] == 0:
            bad("lamp post at %d %d %d does not stand" % (int(np.floor(x)), int(y), int(np.floor(z))))
    log("check: %d faults; %d lamp posts, %d story lamps, %d fixtures, %d Faded, %d books, %d rift floors looked at"
        % (faults, len(posts), len(sites["lamps"]), len(sites["fixtures"]), len(sites["memories"]),
           len(sites["books"]), total))
    return faults
