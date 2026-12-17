"""The Old Heart (step 4): the mother tree on the summit, the isle's one landmark. Never fellable.

  heart.build(w, g, keep, log)     before the forests (its wood is building timber for their guard)

A fluted, twisting bole about twelve blocks across at the foot; seven buttress roots over the summit (round the
spring path, the spring and Old Hazel's bower) with upright flutes between them, three of them great roots running
down the mountainside; roots hanging out of the isle's underside below it; nine great limbs from the top of the bole
that fork again, and a broad crown of oak and azalea leaves to about y 250.

Never fellable, built so (not left to the plugin alone): no leaf of the Heart stands next to its wood (not within the
26 cells round any log, where the fell's canopy search starts: `ForagingListener.collectConnectedCanopy`). The crown
hangs on twigs of fence between the limbs and the leaves; a log hit on the Heart finds no crown and stays (the
plugin's "deco log"). Opus still adds the no-fell box (`marks.no_fell`) in Java, see OPUS.md.
"""
import math

import numpy as np

import land
import noise
import plan as P
from land import X0, Z0, ROAD, STREET, PATH, RUINROAD, BRIDGE, SITE, YARD, fbm01
from world import base_name

S = land.SEED + 4700
HX, HZ = P.HEART
TRUNK = 30                     # the bole's height (the great limbs leave it from 14 blocks up)
LEAVES = (("oak_leaves", 6.0), ("azalea_leaves", 2.6), ("flowering_azalea_leaves", 1.5))
SHELL = (("oak_wood", 7.0), ("dark_oak_wood", 2.2), ("spruce_wood", 0.8))
WAYS = (ROAD, STREET, PATH, RUINROAD, BRIDGE)


class Heart:
    def __init__(self, w, g, keep):
        self.w, self.g, self.keep = w, g, keep
        self.wood = {}
        self.leaf = {}
        self.rng = noise.Rng(S)

    # ------------------------------------------------------------------ helpers
    def ground(self, x, z):
        i, j = int(z) - Z0, int(x) - X0
        if not (0 <= i < self.g.H.shape[0] and 0 <= j < self.g.H.shape[1]) or not self.g.land[i, j]:
            return None
        return int(self.g.H[i, j])

    def blocked(self, x, z, margin=1):
        """A way, water, a built thing or a kept spot within margin: no root there."""
        g = self.g
        i, j = int(z) - Z0, int(x) - X0
        sub = (slice(max(i - margin, 0), i + margin + 1), slice(max(j - margin, 0), j + margin + 1))
        return bool(np.isin(g.use[sub], WAYS + (SITE, YARD)).any() or (g.water[sub] > -900).any() or
                    not g.land[i, j] or self.keep["mask"][i, j])

    def bark(self, x, y, z):
        n = fbm01(np.array([x * 0.7 + y * 0.05]), np.array([z * 0.7 + y * 0.18]), 3.5, 2, S + 3)[0]
        name = "oak_wood" if n < 0.6 else ("dark_oak_wood" if n < 0.85 else "spruce_wood")
        self.wood[(x, y, z)] = name

    def ball(self, cx, cy, cz, r, below_ok=1):
        """Wood in a ball; under the ground only its top layer or two (a root half sunk in)."""
        R = int(math.ceil(r))
        for dx in range(-R, R + 1):
            for dy in range(-R, R + 1):
                for dz in range(-R, R + 1):
                    if dx * dx + dy * dy + dz * dz > r * r + 0.3:
                        continue
                    x, y, z = int(math.floor(cx + dx + 0.5)), int(math.floor(cy + dy + 0.5)), \
                        int(math.floor(cz + dz + 0.5))
                    gy = self.ground(x, z)
                    if gy is None or y < gy - below_ok:
                        continue
                    self.bark(x, y, z)

    # ------------------------------------------------------------------ parts
    def root_plan(self):
        """Where the buttress roots run: seven, three of them great roots on down the mountainside. The bole's foot
        flares toward them only, so the roots grow out of it and between two roots it stays upright: deep flutes,
        not a stepped cone."""
        rng = self.rng
        n = 7
        self.plan = []
        for k in range(n):
            a = 2 * math.pi * k / n + rng.range(-0.15, 0.15)
            great = k in (1, 3, 5)
            L = rng.range(10, 15) if not great else rng.range(26, 34)
            w0 = rng.range(0.7, 0.95) if not great else 1.15
            h0 = rng.range(9, 12)
            self.plan.append((a, great, L, w0, h0, rng.range(0, 2 * math.pi)))

    def flare(self, a):
        """0.25 between two roots, up to 1.3 right above one (about two blocks wide, as wide as the fin)."""
        best = 0.0
        for ra in (p[0] for p in self.plan):
            c = math.cos(a - ra)
            if c > 0:
                best = max(best, c ** 70)
        return 0.25 + 1.05 * best

    def trunk(self):
        """The bole: fluted (five lobes that turn as it rises), leaning and twisting a little, flaring at the foot
        toward its roots (fins, not a cone)."""
        y0 = self.y0
        for y in range(y0 - 3, y0 + TRUNK + 1):
            t = max(0.0, (y - y0) / float(TRUNK))
            core = 5.4 - 2.1 * t ** 0.9
            fl = 3.4 * math.exp(-max(0, y - y0) / 3.2)
            ox = 1.3 * math.sin(y / 9.0) + 0.04 * (y - y0)
            oz = 1.1 * math.cos(y / 11.0) - 0.03 * (y - y0)
            cx, cz = HX + 0.5 + ox, HZ + 0.5 + oz
            K = int((core + fl) * 1.3) + 2
            for dx in range(-K, K + 1):
                for dz in range(-K, K + 1):
                    x, z = int(math.floor(cx + dx)), int(math.floor(cz + dz))
                    px, pz = x + 0.5 - cx, z + 0.5 - cz
                    d = math.hypot(px, pz)
                    a = math.atan2(pz, px)
                    lob = 0.13 * math.sin(5 * a + y / 7.0) + 0.06 * math.sin(3 * a - y / 5.0)
                    if d <= core * (1 + lob) + fl * self.flare(a):
                        gy = self.ground(x, z)
                        if gy is not None and y < gy - 2:
                            continue
                        self.bark(x, y, z)
        self.top = (HX + 0.5 + 1.3 * math.sin((y0 + TRUNK) / 9.0) + 0.04 * TRUNK, y0 + TRUNK,
                    HZ + 0.5 + 1.1 * math.cos((y0 + TRUNK) / 11.0) - 0.03 * TRUNK)

    def fin(self, x, top, z, w):
        """One slice of a buttress root: a thin upright wall from a block under the ground up to its top edge,
        rounded off along the top."""
        R = int(math.ceil(w)) + 1
        for dx in range(-R, R + 1):
            for dz in range(-R, R + 1):
                d = math.hypot(dx, dz)
                if d > w + 0.25:
                    continue
                xx, zz = int(math.floor(x + dx)), int(math.floor(z + dz))
                gy = self.ground(xx, zz)
                if gy is None:
                    continue
                rough = 1.3 * (fbm01(np.array([xx * 0.45]), np.array([zz * 0.45]), 2.5, 2, S + 11)[0] - 0.5)
                ytop = int(math.floor(top - 0.8 * (d / max(w, 0.5)) ** 2 + rough))
                for y in range(gy - 1, ytop + 1):
                    self.bark(xx, y, zz)

    def roots(self):
        """Buttress roots over the summit, stopping short of the ways, the spring and the bower: tall fins that
        come out of the bole's flare and sink into the ground; three great roots on down the mountainside."""
        made = 0
        for a, great, L, w0, h0, phase in self.plan:
            steps = int(L * 3)
            last = None
            for s_ in range(steps + 1):
                f = s_ / float(steps)
                d = 4.6 + L * f
                aa = a + 0.2 * math.sin(phase + f * 4.2) * min(1.0, f * 3.0)     # it wanders once clear of the bole
                x, z = HX + 0.5 + math.cos(aa) * d, HZ + 0.5 + math.sin(aa) * d
                gy = self.ground(x, z)
                if gy is None or self.blocked(x, z, 1 if f > 0.15 else 0):
                    break
                if great:
                    rise = h0 * max(0.0, 1 - f * 3.2) ** 1.8 + 1.2 * (1 - f)
                    w = max(0.7, w0 * (1 - 0.5 * f))
                else:     # tall at the bole, down into the ground by four fifths, then a low back that dives
                    rise = h0 * max(0.0, 1 - f * 1.25) ** 2.2 + 0.7 * (1 - f)
                    w = max(0.5, w0 * (1 - 0.5 * f))
                self.fin(x, gy + rise, z, w)
                last = (x, gy + rise, z)
            if last:
                made += 1
        self.n_roots = made

    def underside(self):
        """Roots hanging out of the isle's underside below the Heart: strands of wood that thin out, a tuft of
        hanging roots at each end."""
        g, w, rng = self.g, self.w, self.rng
        n = 0
        for k in range(16):
            a = rng.range(0, 2 * math.pi)
            d = rng.range(6, 30)
            x, z = int(HX + math.cos(a) * d), int(HZ + math.sin(a) * d)
            i, j = z - Z0, x - X0
            if not g.land[i, j]:
                continue
            u = int(g.U[i, j])
            L = rng.int(8, 22)
            for s in range(L):
                y = u - 1 - s
                if not w.inside(x, y, z):
                    break
                r = 1.4 * (1 - s / float(L)) + 0.3
                if r > 1.0:
                    for dx, dz in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
                        self.wood[(x + dx, y, z + dz)] = "oak_wood" if rng.next() < 0.8 else "dark_oak_wood"
                else:
                    self.wood[(x, y, z)] = "oak_wood"
                if s > L * 0.4 and rng.next() < 0.25:                  # it wanders a little
                    x += rng.pick([-1, 0, 1])
                    z += rng.pick([-1, 0, 1])
                    self.wood[(x, y, z)] = "oak_wood"
            self.hang.append((x, u - L - 1, z))
            n += 1
        self.n_hanging = n

    def limbs(self):
        """The great limbs: nine, leaving the bole from 14 to 30 blocks up and reaching out 18 to 26, rising; each
        forks into two or three, and those once more; their ends carry the crown. A leader goes on up the middle."""
        rng = self.rng
        tx, ty, tz = self.top
        y0 = self.y0
        n = 9
        self.tips = []
        for k in range(n):
            a = 2 * math.pi * k / n + rng.range(-0.22, 0.22)
            ux, uz = math.cos(a), math.sin(a)
            yb = y0 + 14 + (k * 7 % n) * 16.0 / n + rng.range(-1.5, 1.5)   # heights spread round the bole
            f = (yb - y0) / float(TRUNK)
            bx = HX + 0.5 + 1.3 * math.sin(yb / 9.0) + 0.04 * (yb - y0)
            bz = HZ + 0.5 + 1.1 * math.cos(yb / 11.0) - 0.03 * (yb - y0)
            L = rng.range(18, 25) * (1.05 - 0.25 * f)
            rise = rng.range(8, 13) + 10 * f
            p0 = (bx + ux * 2.5, yb, bz + uz * 2.5)
            mid = (bx + ux * L * 0.55, yb + rise * 0.45, bz + uz * L * 0.55)     # out first, then up: an elbow
            p1 = (bx + ux * L, yb + rise, bz + uz * L)
            self.limb(p0, mid, 2.5, 1.8)
            self.limb(mid, p1, 1.8, 1.1)
            for m in range(rng.int(2, 3)):
                b = a + (m - 1) * 0.75 + rng.range(-0.25, 0.25)
                L2 = rng.range(6, 10)
                p2 = (p1[0] + math.cos(b) * L2, p1[1] + rng.range(3, 7), p1[2] + math.sin(b) * L2)
                self.limb(p1, p2, 1.0, 0.6)
                self.tips.append(p2)
            side = (mid[0] + math.cos(a + 1.2) * 5, mid[1] + 4, mid[2] + math.sin(a + 1.2) * 5)
            self.limb(mid, side, 0.9, 0.6)                                  # a side branch off the elbow
            self.tips.append(side)
            self.tips.append(p1)
        # the leader: up the middle, with its own crown
        lead = (tx, ty + 26, tz)
        self.limb((tx, ty - 2, tz), lead, 2.8, 1.2)
        self.tips.append(lead)
        for k in range(5):
            a = 2 * math.pi * k / 5 + 0.4
            p = (tx + math.cos(a) * 9, ty + 26 + rng.range(-3, 3), tz + math.sin(a) * 9)
            self.limb((tx, ty + 12 + k * 2, tz), p, 1.1, 0.6)
            self.tips.append(p)

    def limb(self, p0, p1, r0, r1):
        n = int(math.dist(p0, p1) * 2) + 1
        for s in range(n + 1):
            f = s / float(n)
            x = p0[0] + (p1[0] - p0[0]) * f
            y = p0[1] + (p1[1] - p0[1]) * f
            z = p0[2] + (p1[2] - p0[2]) * f
            r = r0 + (r1 - r0) * f
            R = int(math.ceil(r))
            for dx in range(-R, R + 1):
                for dy in range(-R, R + 1):
                    for dz in range(-R, R + 1):
                        if dx * dx + dy * dy + dz * dz <= r * r + 0.25:
                            self.bark(int(math.floor(x + dx)), int(math.floor(y + dy)), int(math.floor(z + dz)))

    def crown(self):
        """Clouds of leaves round every limb's end and along the limbs, a broad dome; the underside hangs a little.
        No leaf next to the wood: the cells round it become twigs."""
        rng = self.rng
        clouds = []
        for (x, y, z) in self.tips:
            clouds.append((x, y + 1.0, z, rng.range(5.2, 6.8)))
        tx, ty, tz = self.top
        for k in range(16):                                             # filling the dome between the limbs
            a = 2 * math.pi * k / 16 + rng.range(-0.2, 0.2)
            d = rng.range(8, 20)
            clouds.append((tx + math.cos(a) * d, ty + rng.range(12, 24) - d * 0.3, tz + math.sin(a) * d,
                           rng.range(5.5, 7.0)))
        seed = rng.int(0, 99999)
        cells = set()
        for (cx, cy, cz, r) in clouds:
            R = int(math.ceil(r)) + 1
            for dx in range(-R, R + 1):
                for dy in range(-R, R + 1):
                    for dz in range(-R, R + 1):
                        x, y, z = int(math.floor(cx + dx)), int(math.floor(cy + dy)), int(math.floor(cz + dz))
                        q = ((x + 0.5 - cx) / r) ** 2 + ((y + 0.5 - cy) / (r * 0.62)) ** 2 + ((z + 0.5 - cz) / r) ** 2
                        q += 0.34 * (noise.hash01(x, y, z, seed) - 0.5)
                        if q <= 1.0:
                            cells.add((x, y, z))
        # the underside hangs: a leaf or two below the cloud's bottom here and there
        for (x, y, z) in list(cells):
            if (x, y - 1, z) not in cells and noise.hash01(x, y, z, seed + 5) < 0.3:
                cells.add((x, y - 1, z))
                if noise.hash01(x, y, z, seed + 6) < 0.35:
                    cells.add((x, y - 2, z))
        wood = self.wood
        twig = 0
        for (x, y, z) in cells:
            if (x, y, z) in wood:
                continue
            near = any((x + dx, y + dy, z + dz) in wood for dx in (-1, 0, 1) for dy in (-1, 0, 1) for dz in (-1, 0, 1))
            if near:
                if noise.hash01(x, y, z, seed + 9) < 0.42:
                    self.twigs.add((x, y, z))
                    twig += 1
                continue
            h = noise.hash01(x, y, z, seed + 11) * sum(wt for _, wt in LEAVES)
            for name, wt in LEAVES:
                h -= wt
                if h <= 0:
                    break
            self.leaf[(x, y, z)] = name
        self.n_twig = twig

    # ------------------------------------------------------------------ into the world
    def hold_leaves(self):
        """Every leaf hangs on the tree: leaves not linked by faces (through leaves) to a twig or the wood drop."""
        faces = ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))
        held = set(self.wood) | set(self.twigs)
        seen = set()
        queue = []
        for p in self.leaf:
            if any((p[0] + dx, p[1] + dy, p[2] + dz) in held for dx, dy, dz in faces):
                seen.add(p)
                queue.append(p)
        while queue:
            x, y, z = queue.pop()
            for dx, dy, dz in faces:
                q = (x + dx, y + dy, z + dz)
                if q in self.leaf and q not in seen:
                    seen.add(q)
                    queue.append(q)
        dropped = len(self.leaf) - len(seen)
        self.leaf = {p: n for p, n in self.leaf.items() if p in seen}
        return dropped

    def write(self, log):
        w = self.w
        soft = w._soft_set
        air = w.id("air")
        ground_ok = set(w.ids(["grass_block", "dirt", "podzol", "coarse_dirt", "moss_block", "rooted_dirt", "gravel",
                               "andesite", "tuff", "cobblestone", "mossy_cobblestone", "stone", "snow_block"]))
        n_wood = n_leaf = n_twig = 0
        for (x, y, z), name in self.wood.items():
            if not w.inside(x, y, z):
                continue
            here = int(w.blocks[y - w.y0, z - w.z0, x - w.x0])
            if here in soft or here in ground_ok or here == air:
                w.set(x, y, z, name)
                n_wood += 1
        for (x, y, z) in self.twigs:
            if w.inside(x, y, z) and int(w.blocks[y - w.y0, z - w.z0, x - w.x0]) in soft:
                w.set(x, y, z, "oak_fence")
                n_twig += 1
        for (x, y, z), name in self.leaf.items():
            if w.inside(x, y, z) and int(w.blocks[y - w.y0, z - w.z0, x - w.x0]) in soft:
                w.set(x, y, z, "%s[persistent=true]" % name)
                n_leaf += 1
        # moss on the roots' backs near the ground
        moss = 0
        for (x, y, z) in self.wood:
            if y <= self.y0 + 3 and w.inside(x, y + 1, z) and w.get(x, y + 1, z) == "minecraft:air" and \
                    base_name(w.get(x, y, z)).endswith("_wood") and noise.hash01(x, y, z, S + 21) < 0.3:
                w.set(x, y + 1, z, "moss_carpet")
                moss += 1
        for (x, y, z) in self.hang:
            if w.inside(x, y, z) and w.get(x, y, z) == "minecraft:air" and \
                    base_name(w.get(x, y + 1, z)).endswith("_wood"):
                w.set(x, y, z, "hanging_roots")
        xs = [p[0] for p in self.wood] + [p[0] for p in self.leaf]
        ys = [p[1] for p in self.wood] + [p[1] for p in self.leaf]
        zs = [p[2] for p in self.wood] + [p[2] for p in self.leaf]
        top = max(p[1] for p in self.leaf) if self.leaf else self.y0 + TRUNK
        w.marks["heart"] = dict(x=HX + 0.5, y=self.y0, z=HZ + 0.5, top=int(top), wood=n_wood, leaves=n_leaf,
                                twigs=n_twig)
        # the box the Java no-fell rule keeps (OPUS.md): every block of the Heart, roots and crown
        w.marks["no_fell"] = [min(xs), min(ys), min(zs), max(xs), max(ys), max(zs)]
        log("the Old Heart: %d wood, %d leaves, %d twigs, %d roots, %d hanging, moss %d, crown top y %d" % (
            n_wood, n_leaf, n_twig, self.n_roots, self.n_hanging, moss, top))


def build(w, g, keep, log=print):
    h = Heart(w, g, keep)
    h.y0 = int(g.H[HZ - Z0, HX - X0]) + 1
    h.hang = []
    h.twigs = set()
    h.root_plan()
    h.trunk()
    h.roots()
    h.underside()
    h.limbs()
    h.crown()
    h.hold_leaves()
    h.write(log)
    return h
