"""Windows that are not whole: the scanner behind check.py's rule "windows".

  python winscan.py <out dir> [--list n] [--kind k[,k]] [--near x z r]

A window is the glass (panes or blocks) that touches in one wall's plane. A cell of glass lies in the wall whose
two sides hold it (glass, a post, the wall) and looks out where they do not; its outside is the side from which
the open sky is reached first. For every window the scanner reads the blocks round it as one sees them from the
street, and names what is not whole:

  hole      the opening is not a rectangle of glass: a pane missing, a block in it
  frame     a side of the opening is open: glass against air in the wall's plane (no jamb, head or sill)
  pane      a pane that does not join its neighbour in the wall's plane: it stands as a thin post (the stored state)
  covered   a block right before the glass: a post, a beam, a bracket, a roof course, the eave of a jetty
  wall      the window looks into a wall or a roof one block beyond its frame (two from the glass)
  shutter   shutters on one side only (also where the one there hangs between it and the next window, one cell
            apart), or shorter than the window
  sill      a sill (before the wall) or a cut head or sill (in the wall) under or over some columns, not all
  blind     a block right behind the glass: nothing to look into

Glass that lies flat (a floor of glass) is no window, nor is glass with a block on both sides (an inlay), and
the glass of a ruin (winscan._ruins) is broken on purpose. The scanner reads the dump and writes nothing.

blame() tells what the kit made from what a later pass did to a window: a chain, a bell, a garden wall, a fence
or a prop's barrier set before the glass, a shutter taken off (dress.clear_shutters over a road or in a talk
room, a prop), the panes of the windmill's round wall (farm.py).
"""
import collections
import json
import os
import sys

import numpy as np

KINDS = ("hole", "frame", "pane", "covered", "wall", "shutter", "sill", "blind")
H = {"north": (0, -1), "south": (0, 1), "west": (-1, 0), "east": (1, 0)}


def is_glass(b):
    return b in ("glass", "tinted_glass", "glass_pane") or b.endswith(("_stained_glass", "_stained_glass_pane"))


def props(state):
    if "[" not in state:
        return {}
    return dict(p.split("=", 1) for p in state.split("[", 1)[1].rstrip("]").split(",") if p)


class Window:
    __slots__ = ("cells", "axis", "pc", "u1", "u2", "y1", "y2", "n", "enclosed", "bad", "what", "gone")

    def __init__(self, cells, axis, pc):
        self.cells = cells                                  # {(u, y)}: u along the wall, y up
        self.axis, self.pc = axis, pc                       # axis "x": the wall runs along x at z = pc
        us = [u for u, _ in cells]
        ys = [y for _, y in cells]
        self.u1, self.u2, self.y1, self.y2 = min(us), max(us), min(ys), max(ys)
        self.n = 0                                          # +1 / -1: the outward side along the wall's normal
        self.enclosed = False                               # no side reaches the open sky (a narrow covered gap)
        self.bad = collections.OrderedDict()                # kind -> text
        self.what = {}                                      # kind -> names of the blocks in the way
        self.gone = False                                   # a shutter missing on one side: its cells are air

    def xyz(self, u, y, k=0):
        """The world cell of (u, y) in the wall's plane moved k cells outward."""
        if self.axis == "x":
            return u, y, self.pc + k * self.n
        return self.pc + k * self.n, y, u

    @property
    def where(self):
        x, y, z = self.xyz(self.u1, self.y1)
        return x, y, z

    def face(self):
        if self.axis == "x":
            return "south" if self.n > 0 else "north"
        return "east" if self.n > 0 else "west"


def tops(d, solid):
    """Per column (z, x): the highest cell of a block that keeps the sky off (leaves do not), -1 where none."""
    top = np.full((d.sz, d.sx), -1, np.int32)
    for iy in sorted(d.layers, reverse=True):
        m = solid[np.asarray(d.bl[iy])] & (top < 0)
        if m.any():
            top[m] = iy + d.y0
    return top


def scan(d):
    """Every window of the dump with what is not whole about it: [Window]."""
    glass = d.lut(lambda b, s: is_glass(b))
    view = d.open | d.lut(lambda b, s: b in ("barrier", "flower_pot") or b.startswith("potted_"))
    roofs = ~view & d.lut(lambda b, s: not b.endswith("_leaves") and not is_glass(b))
    top = tops(d, roofs)
    cells = d.where(glass)
    G = set(map(tuple, cells.tolist()))

    def gl(x, y, z):
        return (x, y, z) in G

    def seen(x, y, z):                                      # nothing in the way of the eye
        return d.free(x, y, z) or (d.inside(x, y, z) and bool(view[d.id(x, y, z)]))

    def sky(x, z, y):
        if not (0 <= x - d.x0 < d.sx and 0 <= z - d.z0 < d.sz):
            return True
        return top[z - d.z0, x - d.x0] < y

    # the wall each cell of glass lies in
    planes = collections.defaultdict(set)
    flat = 0
    for (x, y, z) in G:
        hold = {f: gl(x + dx, y, z + dz) or not seen(x + dx, y, z + dz) for f, (dx, dz) in H.items()}
        along_x = hold["west"] and hold["east"]
        along_z = hold["north"] and hold["south"]
        if along_x and not along_z:
            axis = "x"
        elif along_z and not along_x:
            axis = "z"
        else:
            # a corner, a free pane or a pane in a block: the side its neighbours in glass run along, else the
            # side that holds more
            nx = gl(x - 1, y, z) + gl(x + 1, y, z) + hold["west"] + hold["east"]
            nz = gl(x, y, z - 1) + gl(x, y, z + 1) + hold["north"] + hold["south"]
            axis = "x" if nx >= nz else "z"
            if not (gl(x, y - 1, z) or gl(x, y + 1, z)) and all(gl(x + dx, y, z + dz) for dx, dz in H.values()):
                flat += 1                                   # inside a sheet of flat glass
                continue
        if axis == "x":
            planes[("x", z)].add((x, y))
        else:
            planes[("z", x)].add((z, y))
    wins = []
    for (axis, pc), S in planes.items():
        left = set(S)
        while left:
            c = left.pop()
            comp, st = {c}, [c]
            while st:
                u, y = st.pop()
                for q in ((u + 1, y), (u - 1, y), (u, y + 1), (u, y - 1)):
                    if q in left:
                        left.discard(q)
                        comp.add(q)
                        st.append(q)
            w = Window(comp, axis, pc)
            if w.y1 == w.y2 and w.u2 - w.u1 >= 1 and all(
                    (gl(*w.xyz(u, w.y1, 1)) and gl(*w.xyz(u, w.y1, -1))) for u, _ in comp):
                continue                                    # a strip of a glass floor
            wins.append(w)
    ruins = _ruins()
    keep = []
    for w in wins:
        x, y, z = w.where
        if any(x1 <= x <= x2 and z1 <= z <= z2 for (x1, z1, x2, z2) in ruins):
            continue
        _outside(w, d, seen, sky, gl)
        if all(not seen(*w.xyz(u, y, k)) and not gl(*w.xyz(u, y, k)) for (u, y) in w.cells for k in (1, -1)):
            continue                                        # an inlay: glass with a block on either side
        _judge(w, d, seen, gl)
        keep.append(w)
    return keep


def _ruins():
    """Boxes of what is broken on purpose (its glass too): the toll house in the waste."""
    try:
        import waste
        x1, z1, x2, z2 = waste.TOLL
        return [(x1 - 2, z1 - 2, x2 + 2, z2 + 2)]
    except Exception:
        return []


def _outside(w, d, seen, sky, gl):
    """Which side of the wall is the street's: the side whose ray reaches a column open to the sky first. Where
    neither does (a window into a narrow covered gap), the side its shutters, sill and pots stand on, else the
    side with the longer view."""
    best = {}
    run = {}
    for n in (1, -1):
        w.n = n
        hits = []
        far = 0
        for (u, y) in w.cells:
            dist = None
            for k in range(1, 11):
                x, yy, z = w.xyz(u, y, k)
                if not seen(x, yy, z) and not gl(x, yy, z):
                    far = max(far, k - 1)
                    break
                if sky(x, z, w.y1):
                    dist = k
                    break
            else:
                far = 10
            if dist is not None:
                hits.append(dist)
        run[n] = far
        if hits:
            best[n] = (-len(hits), min(hits))
    if best:
        w.n = min(best, key=lambda n: best[n])
        return
    w.enclosed = True
    ev = {}
    for n in (1, -1):
        w.n = n
        e = 0
        for u in (w.u1 - 1, w.u2 + 1):
            for y in range(w.y1, w.y2 + 1):
                if d.name(*w.xyz(u, y, 1)).endswith("_trapdoor"):
                    e += 2
        for u in range(w.u1, w.u2 + 1):
            if d.name(*w.xyz(u, w.y1 - 1, 1)).endswith(("_trapdoor", "_stairs", "_slab")):
                e += 1
            if d.name(*w.xyz(u, w.y1, 1)).startswith("potted_"):
                e += 1
        ev[n] = (e, run[n])
    w.n = max(ev, key=lambda n: ev[n])


def _judge(w, d, seen, gl):
    cells = w.cells
    width, height = w.u2 - w.u1 + 1, w.y2 - w.y1 + 1
    name = lambda c: d.name(*c)
    # hole: the opening is a rectangle of glass
    holes = [(u, y) for u in range(w.u1, w.u2 + 1) for y in range(w.y1, w.y2 + 1) if (u, y) not in cells]
    if holes:
        w.bad["hole"] = "%d of %d cells not glass (%s)" % (len(holes), width * height, ", ".join(sorted(set(
            name(w.xyz(u, y)) for u, y in holes))))
    # frame: every cell round the opening in the wall's plane holds something
    ring = [(w.u1 - 1, y) for y in range(w.y1, w.y2 + 1)] + [(w.u2 + 1, y) for y in range(w.y1, w.y2 + 1)] + \
           [(u, w.y1 - 1) for u in range(w.u1, w.u2 + 1)] + [(u, w.y2 + 1) for u in range(w.u1, w.u2 + 1)]
    ring += [(u, y) for (u, y) in holes]
    gaps = [c for c in ring if seen(*w.xyz(*c)) and not gl(*w.xyz(*c))]
    if gaps:
        w.bad["frame"] = "%d cells of its frame open (%s)" % (len(gaps), ", ".join(sorted(set(
            name(w.xyz(*c)) for c in gaps))))
    # pane: a pane joins its neighbours in the wall's plane
    sides = ("west", "east") if w.axis == "x" else ("north", "south")
    loose = 0
    for (u, y) in cells:
        st = d.state(*w.xyz(u, y))
        if st.split("[")[0].endswith("_pane"):
            p = props(st)
            if not all(p.get(s) == "true" for s in sides):
                loose += 1
    if loose:
        w.bad["pane"] = "%d of %d panes stand as posts" % (loose, len(cells))
    # covered: the cell right before the glass is free; blind: the cell behind it
    cov = [(u, y) for (u, y) in cells if not seen(*w.xyz(u, y, 1)) and not gl(*w.xyz(u, y, 1))]
    if cov:
        w.what["covered"] = set(name(w.xyz(u, y, 1)) for u, y in cov)
        w.bad["covered"] = "%d of %d cells (%s)" % (len(cov), len(cells), ", ".join(sorted(w.what["covered"])))
    blind = [(u, y) for (u, y) in cells if not seen(*w.xyz(u, y, -1)) and not gl(*w.xyz(u, y, -1))]
    if blind:
        w.bad["blind"] = "%d of %d cells (%s)" % (len(blind), len(cells), ", ".join(sorted(set(
            name(w.xyz(u, y, -1)) for u, y in blind))))
    # wall: one block beyond the frame's plane (two from the glass) the view goes on
    if not cov:
        hit = []
        for (u, y) in cells:
            c = w.xyz(u, y, 2)
            if not seen(*c) and not gl(*c) and not name(c).endswith("_leaves"):
                hit.append(name(c))
        if hit and len(hit) * 2 >= len(cells):
            w.what["wall"] = set(hit)
            w.bad["wall"] = "%d of %d cells look into %s" % (len(hit), len(cells), ", ".join(sorted(set(hit))))
    # shutter: open trapdoors beside the opening, one before the glass's plane, on both sides and as tall
    count = []
    for u in (w.u1 - 1, w.u2 + 1):
        k = 0
        for y in range(w.y1, w.y2 + 1):
            st = d.state(*w.xyz(u, y, 1))
            if st.split("[")[0].endswith("_trapdoor") and "open=true" in st:
                k += 1
        count.append(k)
    if (count[0] > 0) != (count[1] > 0):
        u = w.u1 - 1 if count[0] == 0 else w.u2 + 1
        # the one there may hang between this window and the next, one cell apart: it is that one's, and the
        # other was never here
        v = w.u2 + 2 if count[0] == 0 else w.u1 - 2
        shared = any(gl(*w.xyz(v, y)) for y in range(w.y1, w.y2 + 1))
        w.gone = not shared and all(d.name(*w.xyz(u, y, 1)) == "air" for y in range(w.y1, w.y2 + 1))
        w.bad["shutter"] = "on one side only (%d / %d rows)%s" % (tuple(count) + (
            ", the other is the next window's" if shared else "",))
    elif any(0 < k < height for k in count):
        w.bad["shutter"] = "shorter than the window (%d / %d of %d rows)" % (count[0], count[1], height)
    # sill: before the wall under the opening, all columns or none; the cut head and sill in the wall likewise
    def sillish(c):
        st = d.state(*c)
        b = st.split("[")[0]
        return (b.endswith("_trapdoor") and "open=false" in st) or b.endswith(("_stairs", "_slab"))
    parts = []
    for label, k, y in (("sill", 1, w.y1 - 1), ("cut sill", 0, w.y1 - 1), ("cut head", 0, w.y2 + 1)):
        have = [u for u in range(w.u1, w.u2 + 1) if sillish(w.xyz(u, y, k))]
        if 0 < len(have) < width:
            parts.append("%s under %d of %d columns" % (label, len(have), width) if "head" not in label
                         else "%s over %d of %d columns" % (label, len(have), width))
    if parts:
        w.bad["sill"] = "; ".join(parts)


LATER_ENDS = ("_wall", "_fence", "_fence_gate")
LATER = {"chain", "bell", "barrier", "lantern", "iron_bars"}


def _windmill():
    try:
        import farm
        return farm.WINDMILL
    except Exception:
        return None


def blame(w):
    """None when the kit is to blame for what is not whole about this window, else what later pass is: a block
    set before the glass that no house is made of (a chain, a bell, a garden wall, a prop's barrier), a shutter
    taken off (its cells are air: dress.clear_shutters, a prop), the panes of the windmill's round wall."""
    why = []
    mill = _windmill()
    for k in w.bad:
        if k in ("covered", "wall") and all(n in LATER or n.endswith(LATER_ENDS) for n in w.what.get(k, ())):
            why.append("%s before it" % "/".join(sorted(w.what[k])))
        elif k == "shutter" and w.gone:
            why.append("a shutter taken off")
        elif k in ("frame", "pane") and mill and abs(w.where[0] - mill[0]) <= 8 and abs(w.where[2] - mill[1]) <= 8:
            why.append("the windmill's round wall (farm.py)")
        else:
            return None
    return "; ".join(dict.fromkeys(why))


def district(x, z):
    import plan as P
    best, bd = "the wilds", 1e9
    for (nm, cx, cz, r) in P.DISTRICTS:
        dd = ((x - cx) ** 2 + (z - cz) ** 2) ** 0.5 / r
        if dd < bd:
            best, bd = nm, dd
    return best if bd <= 1.3 else "the wilds"


def summary(wins):
    """kind -> number of windows with it."""
    out = collections.OrderedDict((k, 0) for k in KINDS)
    for w in wins:
        for k in w.bad:
            out[k] += 1
    return out


def load(out):
    """check.py's Dump of an out dir; for a bare dump (demo.py's: no isle.json) the blocks alone."""
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import land  # noqa: F401  (the toolkit's path)
    import check
    if os.path.isfile(os.path.join(out, "isle.json")):
        return check.Dump(out)
    d = check.Dump.__new__(check.Dump)
    d.out = out
    with open(os.path.join(out, "dump", "meta.json"), encoding="utf-8") as fh:
        m = json.load(fh)
    d.x0, d.y0, d.z0, d.sx, d.sy, d.sz = (m[k] for k in ("x0", "y0", "z0", "sx", "sy", "sz"))
    d.bl = np.memmap(os.path.join(out, "dump", "blocks.u16"), dtype=np.uint16, mode="r", shape=(d.sy, d.sz, d.sx))
    d.pal = [p.replace("minecraft:", "") for p in m["palette"]]
    d.base = [p.split("[")[0] for p in d.pal]
    d.used = np.zeros(len(d.pal), bool)
    d.layers = []
    for iy in range(d.sy):
        u = np.unique(d.bl[iy])
        d.used[u] = True
        if (u != 0).any():
            d.layers.append(iy)
    d.open = d.lut(lambda b, s: b in check.OPEN or b.endswith("_carpet") or b in ("snow", "rail", "torch"))
    return d


def main(argv):
    out = argv[0]
    many = int(argv[argv.index("--list") + 1]) if "--list" in argv else 12
    only = argv[argv.index("--kind") + 1].split(",") if "--kind" in argv else None
    near = [float(v) for v in argv[argv.index("--near") + 1:argv.index("--near") + 4]] if "--near" in argv else None
    d = load(out)
    wins = scan(d)
    bad = [w for w in wins if w.bad]
    print("%d windows, %d not whole, %d of them by a later pass (%d look into a narrow covered gap: noted, not "
          "counted)" % (len(wins), len(bad), sum(1 for w in bad if blame(w)), sum(1 for w in wins if w.enclosed)))
    for k, n in summary(wins).items():
        print("  %-8s %d" % (k, n))
    by = collections.Counter(district(w.where[0], w.where[2]) for w in bad)
    print("  where: " + ", ".join("%s %d" % kv for kv in by.most_common()))
    for k in KINDS:
        if only and k not in only:
            continue
        ws = [w for w in bad if k in w.bad]
        if near:
            ws = [w for w in ws if abs(w.where[0] - near[0]) <= near[2] and abs(w.where[2] - near[1]) <= near[2]]
        if not ws:
            continue
        print("\n%s (%d)" % (k, len(ws)))
        for w in ws[:many]:
            x, y, z = w.where
            why = blame(w)
            print("  %5d %4d %5d  %-5s %dx%d  %-16s %s%s" % (x, y, z, w.face(), w.u2 - w.u1 + 1, w.y2 - w.y1 + 1,
                                                         district(x, z)[:16], w.bad[k],
                                                         "  [later: %s]" % why if why else ""))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
