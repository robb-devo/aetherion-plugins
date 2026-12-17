"""Town planning on a grid: streets and squares as cells, houses along their fronts, paving, a town wall.

A Town is a rectangle of cells on one ground level. Streets are axis-aligned bands (a town of block houses is built
on right angles; the life comes from jogs, closed views, squares and from no two houses being alike), squares are
rectangles, special buildings reserve their plots first. frontage() then walks every street front and sets houses
on it: wall to wall in rows with an alley now and then, widths and depths mixed, corners taken by the better street.
What is left behind the houses are the yards.
"""
import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage

from build import Canvas, Mix, mix_set, stair, slab
from noise import Rng, hash01, value
import kit

FREE, STREET, SQUARE, BUILT, YARD, WALL, OUT, FORE, GREEN, KEEP = range(10)
DIRS = kit.DIRS
ROT = {"south": 0, "west": 1, "north": 2, "east": 3}        # the canvas turn that makes a house look this way
HORIZ = ["north", "east", "south", "west"]


def unturn(face, r):
    """The local face of a building turned by r that looks toward the world's `face`."""
    return HORIZ[(HORIZ.index(face) - r) % 4]


class Lot:
    def __init__(self, x1, z1, x2, z2, face, rank, kind="house"):
        self.x1, self.z1, self.x2, self.z2 = x1, z1, x2, z2
        self.face, self.rank, self.kind = face, rank, kind
        self.party = set()          # world faces that touch a neighbour
        self.open = set()           # world faces that look at a street or square (besides the front)
        self.id = 0

    @property
    def w(self):                    # along the street
        return (self.x2 - self.x1 + 1) if self.face in ("north", "south") else (self.z2 - self.z1 + 1)

    @property
    def d(self):
        return (self.z2 - self.z1 + 1) if self.face in ("north", "south") else (self.x2 - self.x1 + 1)

    def canvas(self, w, y):
        """The canvas of a building whose local rectangle is (0, 0) .. (w - 1, d - 1), front at z = d - 1."""
        r = ROT[self.face]
        o = {0: (self.x1, self.z1), 1: (self.x2, self.z1), 2: (self.x2, self.z2), 3: (self.x1, self.z2)}[r]
        return Canvas(w, o[0], y, o[1], r)

    def local(self, faces):
        r = ROT[self.face]
        return tuple(unturn(f, r) for f in faces)


class Town:
    def __init__(self, name, box, y, seed=1):
        self.name = name
        self.x0, self.z0, self.x1, self.z1 = box
        self.sx, self.sz = self.x1 - self.x0 + 1, self.z1 - self.z0 + 1
        self.y = y
        self.use = np.full((self.sz, self.sx), FREE, np.uint8)
        self.rank = np.zeros((self.sz, self.sx), np.uint8)
        self.lot_id = np.zeros((self.sz, self.sx), np.int32)
        self.lots = []
        self.rng = Rng(seed)
        self.seed = seed

    # ------------------------------------------------------------------ cells
    def sl(self, x1, z1, x2, z2):
        return (slice(max(min(z1, z2) - self.z0, 0), max(min(max(z1, z2) + 1 - self.z0, self.sz), 0)),
                slice(max(min(x1, x2) - self.x0, 0), max(min(max(x1, x2) + 1 - self.x0, self.sx), 0)))

    def poly_mask(self, poly, outline=0):
        im = Image.new("L", (self.sx, self.sz), 0)
        pts = [(x - self.x0, z - self.z0) for x, z in poly]
        dr = ImageDraw.Draw(im)
        if outline:
            dr.line(pts + [pts[0]], fill=1, width=outline, joint="curve")
        else:
            dr.polygon(pts, fill=1, outline=1)
        return np.array(im, dtype=bool)

    def get(self, x, z):
        if self.x0 <= x <= self.x1 and self.z0 <= z <= self.z1:
            return int(self.use[z - self.z0, x - self.x0])
        return OUT

    def street(self, pts, width, rank=2):
        """A street through the points (each leg along x or z), `width` cells wide."""
        lo, hi = width // 2, (width - 1) // 2
        for (xa, za), (xb, zb) in zip(pts, pts[1:]):
            s = self.sl(min(xa, xb) - lo, min(za, zb) - lo, max(xa, xb) + hi, max(za, zb) + hi)
            free = np.isin(self.use[s], (FREE, STREET, FORE))
            self.use[s] = np.where(free, STREET, self.use[s])
            self.rank[s] = np.where(free, np.maximum(self.rank[s], rank), self.rank[s])

    def square(self, x1, z1, x2, z2, rank=4):
        s = self.sl(x1, z1, x2, z2)
        self.use[s] = SQUARE
        self.rank[s] = rank

    def reserve(self, x1, z1, x2, z2, what=BUILT, kind="civic", face="south"):
        lot = Lot(min(x1, x2), min(z1, z2), max(x1, x2), max(z1, z2), face, 9, kind)
        self._add(lot, what)
        return lot

    def _add(self, lot, what=BUILT):
        lot.id = len(self.lots) + 1
        self.lots.append(lot)
        s = self.sl(lot.x1, lot.z1, lot.x2, lot.z2)
        self.use[s] = what
        self.lot_id[s] = lot.id

    def is_free(self, x1, z1, x2, z2):
        if x1 < self.x0 or z1 < self.z0 or x2 > self.x1 or z2 > self.z1:
            return False
        return bool((self.use[self.sl(x1, z1, x2, z2)] == FREE).all())

    def clear_of(self, x1, z1, x2, z2, margin, ignore=()):
        s = self.sl(x1 - margin, z1 - margin, x2 + margin, z2 + margin)
        ids = self.lot_id[s]
        hit = ((self.use[s] == BUILT) | (self.use[s] == WALL) | (self.use[s] == KEEP))
        if ignore:
            hit &= ~np.isin(ids, list(ignore))
        return not hit.any()

    # ------------------------------------------------------------------ houses along the fronts
    def _compose(self, L, widths, gaps, pg, rng):
        """Cut L cells of frontage into houses: [(offset, width, gap after)]; the least is left over."""
        ws = sorted(widths)
        memo = {}

        def left(R):
            if R in memo:
                return memo[R]
            best = R if R < ws[0] else 99
            for wd in ws:
                if wd == R:
                    best = 0
                for gp in gaps:
                    if wd + gp <= R:
                        best = min(best, left(R - wd - gp))
            memo[R] = best
            return best
        out, R, off = [], L, 0
        target = left(L)
        if target >= ws[0] + 99:
            return out
        while R >= ws[0]:
            opts = []
            for wd in ws:
                if wd == R and target == 0:
                    opts.append((wd, None, widths[wd] * 1.5))
                for gp in gaps:
                    if wd + gp <= R and left(R - wd - gp) == target:
                        wt = widths[wd] * (pg if gp == 0 else (1 - pg) / max(1, len(gaps) - 1))
                        if R - wd - gp < ws[0]:
                            wt *= 0.25 if gp else 1.0
                        opts.append((wd, gp, wt))
            if not opts:
                break
            wd, gp, _ = rng.weighted([(o, o[2]) for o in opts])
            out.append((off, wd, gp or 0))
            off += wd + (gp or 0)
            R -= wd + (gp or 0)
        return out

    def frontage(self, ranks, widths, depths, pg=0.6, gaps=(0, 3), margin=2, kind="house", faces=None, where=None):
        """Set house lots on every free front that looks at a street or square of one of `ranks`."""
        rng = self.rng
        street = (np.isin(self.use, (STREET, SQUARE))) & np.isin(self.rank, ranks)
        for face in (faces or ("south", "north", "east", "west")):
            dx, dz = DIRS[face]
            sh = np.zeros_like(street)
            if face == "south":
                sh[:-1, :] = street[1:, :]
            elif face == "north":
                sh[1:, :] = street[:-1, :]
            elif face == "east":
                sh[:, :-1] = street[:, 1:]
            else:
                sh[:, 1:] = street[:, :-1]
            cand = (self.use == FREE) & sh
            if where is not None:
                cand &= where
            along_x = face in ("north", "south")
            lines = range(self.sz) if along_x else range(self.sx)
            for li in lines:
                row = cand[li, :] if along_x else cand[:, li]
                idx = np.nonzero(row)[0]
                if idx.size == 0:
                    continue
                runs = np.split(idx, np.nonzero(np.diff(idx) > 1)[0] + 1)
                for run in runs:
                    a, b = int(run[0]), int(run[-1])
                    self._run(face, li, a, b, widths, depths, pg, gaps, margin, kind, rng)

    def _run(self, face, li, a, b, widths, depths, pg, gaps, margin, kind, rng):
        L = b - a + 1
        along_x = face in ("north", "south")
        parts = self._compose(L, widths, gaps, pg, rng)
        if not parts:
            return
        left = L - (parts[-1][0] + parts[-1][1])
        shift = rng.int(0, left) if left > 0 else 0
        prev = None
        for (off, wd, gp) in parts:
            s0 = a + off + shift
            placed = None
            dl = list(depths)
            first = rng.weighted([(d, wt) for d, wt in depths.items()])
            order = [first] + [d for d in sorted(dl, reverse=True) if d != first]
            for d in order:
                if along_x:
                    x1, x2 = self.x0 + s0, self.x0 + s0 + wd - 1
                    z = self.z0 + li
                    z1, z2 = (z - d + 1, z) if face == "south" else (z, z + d - 1)
                else:
                    z1, z2 = self.z0 + s0, self.z0 + s0 + wd - 1
                    x = self.x0 + li
                    x1, x2 = (x - d + 1, x) if face == "east" else (x, x + d - 1)
                ign = (prev.id,) if (prev is not None and prev_gap == 0) else ()
                if self.is_free(x1, z1, x2, z2) and self.clear_of(x1, z1, x2, z2, margin, ign):
                    placed = Lot(x1, z1, x2, z2, face, int(self.rank[self._front_cell(face, li, s0)]), kind)
                    break
            if placed is None:
                prev = None
                continue
            self._add(placed)
            if prev is not None and prev_gap == 0:
                lo, hi = ("west", "east") if along_x else ("north", "south")
                prev.party.add(hi)
                placed.party.add(lo)
            prev, prev_gap = placed, gp
        return

    def _front_cell(self, face, li, s0):
        dx, dz = DIRS[face]
        if face in ("north", "south"):
            return (min(max(li + dz, 0), self.sz - 1), s0)
        return (s0, min(max(li + dx, 0), self.sx - 1))

    def open_sides(self):
        """Which sides of each lot (besides its front) look at a street: there a house shows a face, not a flank."""
        for lot in self.lots:
            for face in ("north", "south", "west", "east"):
                if face == lot.face or face in lot.party:
                    continue
                dx, dz = DIRS[face]
                if face in ("north", "south"):
                    z = (lot.z1 - 1) if face == "north" else (lot.z2 + 1)
                    cells = [(x, z) for x in range(lot.x1, lot.x2 + 1)]
                else:
                    x = (lot.x1 - 1) if face == "west" else (lot.x2 + 1)
                    cells = [(x, z) for z in range(lot.z1, lot.z2 + 1)]
                n = sum(1 for (x, z) in cells if self.get(x, z) in (STREET, SQUARE, FORE))
                if n >= len(cells) * 0.6:
                    lot.open.add(face)

    def yards(self):
        """What no street, square or building took: the yards. Narrow gaps between houses on a street: alleys."""
        free = self.use == FREE
        street = np.isin(self.use, (STREET, SQUARE))
        built = self.use == BUILT
        # an alley: a free cell with a building within 2 on both sides along one axis, reached from a street
        near_x = ndimage.binary_dilation(built, structure=np.ones((1, 5), bool))
        gap_x = free & ndimage.binary_closing(built, structure=np.ones((1, 6), bool))
        gap_z = free & ndimage.binary_closing(built, structure=np.ones((6, 1), bool))
        alley = gap_x | gap_z
        lab, n = ndimage.label(alley)
        touch = ndimage.binary_dilation(street, structure=np.ones((3, 3), bool))
        keep = np.zeros_like(alley)
        for i in range(1, n + 1):
            m = lab == i
            if (m & touch).any():
                keep |= m
        self.use[free & keep] = FORE
        # slivers (strips under three wide) that touch a street are paved too: no garden fits there
        free = self.use == FREE
        wide = ndimage.binary_opening(free, structure=np.ones((3, 3), bool))
        lab, n = ndimage.label(free & ~wide)
        touch = ndimage.binary_dilation(np.isin(self.use, (STREET, SQUARE, FORE)), structure=np.ones((3, 3), bool))
        ids = np.unique(lab[touch & (lab > 0)])
        self.use[np.isin(lab, ids) & (lab > 0)] = FORE
        self.use[self.use == FREE] = YARD

    # ------------------------------------------------------------------ paving
    def pave(self, w, mixes):
        """Lay the streets, squares and alleys. mixes: dict of Mix by name (main, kerb, street, lane, square, edge,
        fore, yard)."""
        y = self.y
        street = np.isin(self.use, (STREET, SQUARE, FORE))
        d_in = ndimage.distance_transform_cdt(street, metric="chessboard")
        c = Canvas(w, 0, 0, 0)
        for iz in range(self.sz):
            for ix in range(self.sx):
                u = self.use[iz, ix]
                x, z = self.x0 + ix, self.z0 + iz
                if u == STREET:
                    r = self.rank[iz, ix]
                    d = d_in[iz, ix]
                    if r >= 3:
                        m = mixes["kerb"] if d <= 1 else mixes["main"]
                    elif r == 2:
                        m = mixes["kerb"] if d <= 1 and hash01(x, z, 0, 5) < 0.7 else mixes["street"]
                    else:
                        m = mixes["lane"]
                elif u == SQUARE:
                    d = d_in[iz, ix]
                    m = mixes["edge"] if d <= 1 else mixes["square"]
                elif u == FORE:
                    m = mixes["fore"]
                elif u == YARD:
                    m = mixes["yard"]
                else:
                    continue
                w.set(x, y, z, m.at(x, y, z))
                for yy in range(y + 1, y + 4):
                    if not w.is_air(x, yy, z):
                        w.set(x, yy, z, "air")

    # ------------------------------------------------------------------ a picture of the plan
    def picture(self, path, scale=5):
        col = {FREE: (120, 160, 90), STREET: (170, 170, 170), SQUARE: (200, 195, 180), BUILT: (150, 90, 60),
               YARD: (110, 150, 80), WALL: (90, 90, 100), OUT: (60, 80, 60), FORE: (150, 150, 140),
               GREEN: (90, 140, 70), KEEP: (70, 70, 70)}
        im = np.zeros((self.sz, self.sx, 3), np.uint8)
        for k, v in col.items():
            im[self.use == k] = v
        main = (self.use == STREET) & (self.rank >= 3)
        im[main] = (190, 185, 175)
        img = Image.fromarray(im).resize((self.sx * scale, self.sz * scale), Image.NEAREST)
        dr = ImageDraw.Draw(img)
        for lot in self.lots:
            x1, z1 = (lot.x1 - self.x0) * scale, (lot.z1 - self.z0) * scale
            x2, z2 = (lot.x2 + 1 - self.x0) * scale - 1, (lot.z2 + 1 - self.z0) * scale - 1
            dr.rectangle([x1, z1, x2, z2], outline=(40, 20, 10))
            fx, fz = DIRS[lot.face]
            cx, cz = (x1 + x2) / 2, (z1 + z2) / 2
            dr.line([cx, cz, cx + fx * (x2 - x1) / 2, cz + fz * (z2 - z1) / 2], fill=(255, 230, 120), width=2)
            for f in lot.party:
                px, pz = DIRS[f]
                if px:
                    xx = x1 if px < 0 else x2
                    dr.line([xx, z1, xx, z2], fill=(255, 60, 60), width=2)
                else:
                    zz = z1 if pz < 0 else z2
                    dr.line([x1, zz, x2, zz], fill=(255, 60, 60), width=2)
        img.save(path)
        return path


# ----------------------------------------------------------------------------------------------- houses
def house(w, town, lot, palette, rng, tall=0.35, ground=5):
    """An ordinary town house on its lot. palette: [(Style, weight)]. Returns the Building."""
    style = rng.weighted(palette)
    W, D = lot.w, lot.d
    party = lot.local(lot.party)
    side_open = lot.local(lot.open)
    c = lot.canvas(w, town.y)
    seed = lot.id * 31 + town.seed
    floors = 3 if rng.chance(tall) else 2
    if W <= 5:
        floors = 2 if rng.chance(0.6) else 3
    jet = {"south": 1} if lot.rank >= 2 else {}                         # a lane is too narrow for a jetty
    deep = lot.rank >= 3                                                # only a wide street takes two steps out
    b = kit.Building(c, style, seed=seed, ground=ground)
    b.role = getattr(lot, "role", None) or "home"
    gable_front = W <= 7 or (W == 9 and rng.chance(0.45))
    narrow = min(W, D)
    if gable_front:
        prof = rng.weighted([("flare", 3), ("tall", 2), ("plain", 2 if W >= 9 else 0.5)])
        b.wing(0, 0, W - 1, D - 1, floors=floors, axis="z", jetty=jet, party=party, prof=prof,
               cap=2 if (deep and rng.chance(0.4)) else 1, plain=() if side_open else ())
        b.door()
        if rng.chance(0.6):
            b.chimney(rng.int(2, W - 3), rng.int(2, max(2, D // 2)))
    elif W >= 11 and D >= 9 and rng.chance(0.4) and "west" not in party[:0]:
        # a cross gable: the long house with a front gable wing
        prof = rng.weighted([("plain", 3), ("tall", 2 if D <= 9 else 0.6)])
        gw = 7 if W <= 13 else 9
        gx = rng.pick([0, W - gw]) if rng.chance(0.7) else (W - gw) // 2
        b.wing(0, 0, W - 1, D - 3, floors=floors, axis="x", party=party, prof=prof)
        wing_party = tuple(f for f in party if (f == "west" and gx == 0) or (f == "east" and gx == W - gw))
        b.wing(gx, 2, gx + gw - 1, D - 1, floors=floors, axis="z", jetty=jet, party=wing_party,
               prof="flare" if prof == "tall" else rng.pick(["plain", "flare"]))
        b.door(wing=1)
        if rng.chance(0.7):
            b.chimney(rng.int(2, W - 3), max(1, (D - 3) // 2))
    else:
        prof = rng.weighted([("plain", 3 if D >= 11 else 2), ("tall", 2.5 if D <= 9 else 0.8), ("flare", 1.2)])
        hip = rng.chance(0.12) and not party
        b.wing(0, 0, W - 1, D - 1, floors=floors, axis="x", jetty=jet, party=party, prof=prof,
               roof="half" if hip else "gable")
        b.door()
        n = W
        if W >= 9 and rng.chance(0.7):
            if W >= 13 and rng.chance(0.5):
                b.dormer(at=3)
                b.dormer(at=n - 4)
            else:
                b.dormer(at=rng.pick([n // 2, 3, n - 4]) if W >= 11 else n // 2)
        if rng.chance(0.7):
            b.chimney(rng.int(2, W - 3), max(1, D // 2 + rng.int(-1, 1)))
    b.build()
    return b
