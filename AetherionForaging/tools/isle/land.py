"""The ground of the Foraging Isle as 2-D fields: outline, terraces, water, road. No blocks yet (fill.py makes them).

  g = land.shape()        everything the forests, the sites and the fill need to know about the ground

Fields are arrays [z - Z0, x - X0] over the plan's box. Heights are the ground block's y (a player stands one higher).
Roads keep their height in half blocks (h2), so a rideable road climbs in slabs, never in whole steps.

This module also sets the import path for the whole generator: this folder first (its plan, land, fill, check,
views shadow the main island's), then the main island's generator (AetherionHub/tools/mainisle: flora, kit,
rockwork, dress, props, export, graft ... are used as they are), then the Morningbell toolkit (world, build, noise,
decor, render, anvil, nbt). The generic helpers below (raster, sdist, line_field, Geo, settle_roads, finish) are
the main island's own, copied so its modules find them under the same names.
"""
import math
import os
import sys

import numpy as np
from scipy import ndimage

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.normpath(os.path.join(HERE, "..", "..", ".."))
TOOLKIT = os.environ.get("ISLE_TOOLKIT") or os.path.join(REPO, "AetherionTutorial", "tools", "isle")
MAINISLE = os.path.join(REPO, "AetherionHub", "tools", "mainisle")
PROPS_TOOLS = os.path.join(REPO, "AetherionItems", "tools")


def fix_path():
    """This folder, then the main island's generator, then the toolkit (call again after a module moved them)."""
    for p in (TOOLKIT, MAINISLE, HERE):
        while p in sys.path:
            sys.path.remove(p)
        sys.path.insert(0, p)


fix_path()

import noise  # noqa: E402
import plan as P  # noqa: E402
from plan import X0, Z0, SX, SZ, SEA  # noqa: E402

SEED = 9431
XI = (X0 + np.arange(SX))[None, :] + np.zeros((SZ, 1), dtype=np.int64)
ZI = (Z0 + np.arange(SZ))[:, None] + np.zeros((1, SX), dtype=np.int64)

# what a cell of the ground is used for (the main island's codes; its modules test against them)
FREE, ROAD, STREET, PATH, RUINROAD, SITE, WATER, BANK, YARD, FIELD, WALLLINE, BRIDGE = range(12)
ROAD_KIND = {"main": ROAD, "street": STREET, "path": PATH, "ruin": RUINROAD}
# what a cell of the isle is part of (g.part)
OFF, RING1, RING2, SUMMIT, SPINE, GORGE, CLEFT, SHELF, ISLET, CLIFF2, CLIFF3 = range(11)


def fbm01(x, z, scale, octaves, seed):
    return 0.5 + 0.5 * noise.fbm(x, z, scale, octaves, seed)


def smooth(x, a, b):
    return noise.smoothstep(x, a, b)


def raster(poly, closed=True):
    """Boolean mask of the cells inside a polygon given in world coordinates."""
    from PIL import Image, ImageDraw
    im = Image.new("1", (SX, SZ), 0)
    ImageDraw.Draw(im).polygon([(x - X0, z - Z0) for x, z in poly], fill=1)
    return np.array(im, dtype=bool)


def sdist(mask):
    """Signed distance to the mask's border: positive inside."""
    return ndimage.distance_transform_edt(mask) - ndimage.distance_transform_edt(~mask)


def closed_smooth(poly, step=4.0):
    pts = list(poly)
    n = len(pts)
    out = []
    for i in range(n):
        p0, p1, p2, p3 = pts[(i - 1) % n], pts[i], pts[(i + 1) % n], pts[(i + 2) % n]
        k = max(2, int(math.hypot(p2[0] - p1[0], p2[1] - p1[1]) / step))
        for j in range(k):
            t = j / k
            t2, t3 = t * t, t * t * t
            out.append(tuple(0.5 * (2 * p1[a] + (-p0[a] + p2[a]) * t + (2 * p0[a] - 5 * p1[a] + 4 * p2[a] - p3[a]) * t2
                                    + (-p0[a] + 3 * p1[a] - 3 * p2[a] + p3[a]) * t3) for a in (0, 1)))
    return out


def seg_dist(px, pz, a, b):
    """Distance of every cell to the segment a-b, and the position 0..1 along it."""
    ax, az = a[0], a[1]
    bx, bz = b[0], b[1]
    vx, vz = bx - ax, bz - az
    L2 = vx * vx + vz * vz
    t = np.clip(((px - ax) * vx + (pz - az) * vz) / L2, 0.0, 1.0) if L2 > 0 else np.zeros_like(px, dtype=np.float64)
    return np.hypot(px - (ax + t * vx), pz - (az + t * vz)), t


def line_field(points, values=None, reach=40):
    """Distance to a polyline for every cell (within `reach`, else a large number), the nearest point's index
    and, if given, the value interpolated along the line."""
    d = np.full((SZ, SX), 1e9)
    idx = np.zeros((SZ, SX), dtype=np.int32)
    val = np.zeros((SZ, SX)) if values is not None else None
    for i in range(len(points) - 1):
        a, b = points[i], points[i + 1]
        x1 = int(max(min(a[0], b[0]) - reach - X0, 0))
        x2 = int(min(max(a[0], b[0]) + reach + 1 - X0, SX))
        z1 = int(max(min(a[1], b[1]) - reach - Z0, 0))
        z2 = int(min(max(a[1], b[1]) + reach + 1 - Z0, SZ))
        if x1 >= x2 or z1 >= z2:
            continue
        px, pz = XI[z1:z2, x1:x2] + 0.5, ZI[z1:z2, x1:x2] + 0.5
        dd, t = seg_dist(px, pz, (a[0] + 0.5, a[1] + 0.5), (b[0] + 0.5, b[1] + 0.5))
        sub = d[z1:z2, x1:x2]
        better = dd < sub
        sub[better] = dd[better]
        idx[z1:z2, x1:x2][better] = i
        if values is not None:
            v = values[i] + (values[i + 1] - values[i]) * t
            val[z1:z2, x1:x2][better] = v[better]
    return d, idx, val


class Geo:
    """Everything the pieces need to know about the ground."""

    def h(self, x, z):
        return int(self.H[z - Z0, x - X0])

    def is_land(self, x, z):
        return bool(self.land[z - Z0, x - X0])

    def sl(self, x1, z1, x2, z2):
        return (slice(max(min(z1, z2) - Z0, 0), min(max(z1, z2) + 1 - Z0, SZ)),
                slice(max(min(x1, x2) - X0, 0), min(max(x1, x2) + 1 - X0, SX)))

    def take(self, x1, z1, x2, z2, what=SITE):
        self.use[self.sl(x1, z1, x2, z2)] = what

    def level(self, x1, z1, x2, z2, y, margin=3, what=SITE):
        """A building plot: the ground inside the box becomes y, and blends out over `margin` blocks."""
        s = self.sl(x1 - margin, z1 - margin, x2 + margin, z2 + margin)
        xs, zs = XI[s], ZI[s]
        dx = np.maximum(np.maximum(min(x1, x2) - xs, xs - max(x1, x2)), 0)
        dz = np.maximum(np.maximum(min(z1, z2) - zs, zs - max(z1, z2)), 0)
        d = np.maximum(dx, dz)
        w = np.clip(1.0 - d / (margin + 1.0), 0, 1)
        keep = (self.use[s] == ROAD) | (self.use[s] == STREET) | (self.water[s] > -900)
        new = self.Hf[s] * (1 - w) + y * w
        self.Hf[s] = np.where(keep, self.Hf[s], new)
        inner = self.sl(x1, z1, x2, z2)
        self.use[inner] = np.where((self.use[inner] == FREE) | (self.use[inner] == PATH), what, self.use[inner])

    def level_disk(self, x, z, r, y, margin=3, what=SITE):
        """A round plot: the ground within r becomes y and blends out over `margin` blocks."""
        s = self.sl(int(x - r - margin - 1), int(z - r - margin - 1), int(x + r + margin + 1), int(z + r + margin + 1))
        d = np.hypot(XI[s] + 0.5 - x, ZI[s] + 0.5 - z)
        w = np.clip(1.0 - (d - r) / (margin + 1.0), 0, 1)
        keep = (self.use[s] == ROAD) | (self.use[s] == STREET) | (self.water[s] > -900)
        self.Hf[s] = np.where(keep, self.Hf[s], self.Hf[s] * (1 - w) + y * w)
        inner = (d <= r) & ((self.use[s] == FREE) | (self.use[s] == PATH))
        self.use[s] = np.where(inner, what, self.use[s])


def _interp(tab, v):
    keys = np.array([k for k, _ in tab], dtype=np.float64)
    vals = np.array([y for _, y in tab], dtype=np.float64)
    return np.interp(v, keys, vals)


def _phi_table(tab, phi):
    """A table over bearing 0..360 (its last key 360 equals the first)."""
    return _interp(tab, phi % 360.0)


def ledge(t, steps, jag):
    """0..1 in `steps` ledges: flat shelves joined by short steep faces (the main island's rock shelves)."""
    steps = np.maximum(steps, 1)
    f = np.clip(t, 0, 1) * steps
    k = np.floor(f)
    return np.clip((k + smooth(f - k, 0.5 + jag * 0.35, 1.0)) / steps, 0, 1)


def poly_mask(points, extra=0.0):
    """Cells within each point's half width of a polyline (x, z, half width), the half width interpolated."""
    pts = [(x, z) for x, z, _ in points]
    hw = [w + extra for _, _, w in points]
    d, idx, val = line_field(pts, values=hw, reach=int(max(hw)) + 4)
    return d <= val, d, val


U0 = 195.0                                      # the inner ring's tables start at the Ember Lift (u = phi from here)
# where water falls over the inner cliffs, the mountainside stands sheer: (bearing, half width in degrees)
SHEER = [(342.5, 3.0), (97.0, 3.0), (52.5, 3.0), (203.0, 3.5), (338.0, 3.0)]
INNER_LAKES = {"brine_upper", "brine_middle", "brine_lower", "brine_west", "brine_east", "gloam_mere", "koi_pond",
               "petal_pool"}
OUTER_LAKES = {"frost_pool", "sawyers_pond", "crown_pool", "gorge_pool", "oasis"}


def _keep_lists():
    """What each terrace must keep on itself, as disks (x, z, margin): roads, paths, pools, stages, landings."""
    keep = {"ring1": [], "ring2": [], "summit": []}
    ring_of = {"gloam_road": "ring2", "brine_road": "ring2", "blossom_road": "ring2", "ledger_path": "ring2",
               "stilt_path": "ring2", "shrine2_path": "ring2", "draft2_path": "ring2", "spring_path": "summit",
               "vale_road": "ring1", "frost_road": "ring1", "crown_road": "ring1", "sun_road": "ring1",
               "lodge_path": "ring1", "horn_path": "ring1", "camp_path": "ring1", "resin_path": "ring1",
               "pond_path": "ring1", "shrine_path": "ring1", "draft_path": "ring1", "gloam_path": "ring1"}
    for name, ring in ring_of.items():
        kind, width, pts = P.ROADS[name]
        for (x, z) in P.catmull(pts, 3.0):
            keep[ring].append((x, z, width / 2.0 + (4.0 if ring == "ring1" else 5.0)))
    for (name, lx, lz, lr, ly) in P.LAKES:
        if name in INNER_LAKES:
            keep["ring2"].append((lx, lz, lr + 4.0))
        elif name in OUTER_LAKES:
            keep["ring1"].append((lx, lz, lr + 3.0))
        elif name == "heart_spring":
            keep["summit"].append((lx, lz, lr + 3.0))
    for key, c in P.CAST.items():
        x, z = c["at"]
        r, _ = P.polar(x, z)
        ring = "summit" if r < 32 else ("ring2" if r < 80 else "ring1")
        if key != "forage_grove_guide":
            keep[ring].append((x, z, 9.0))
    for (phi, r, rad, hh) in P.BUTTES:
        x, z = P.at(phi, r)
        keep["ring1"].append((x, z, rad + 4.0))
    lx, lz = P.LIFT["x"] + 0.5, P.LIFT["face_z"]                   # the lift squares its own cliff: nothing kept
    for ring in ("ring1", "ring2"):                                 # near it pushes the edge about
        keep[ring] = [(x, z, m) for (x, z, m) in keep[ring] if math.hypot(x - lx, z - lz) > 12]
    for upd in P.UPDRAFTS:
        if upd["id"] == "heart_draft":
            keep["ring2"].append(upd["base"] + (5.0,))
            keep["summit"].append(upd["top"] + (4.0,))
    for name, rv in P.RIVERS.items():                 # the rivers on a terrace (not where they fall over a cliff)
        for (x, z, y) in rv["pts"]:
            r, _ = P.polar(x, z)
            if name in ("elderbrook", "crown_river") and r >= 100:
                keep["ring1"].append((x, z, rv["width"] / 2.0 + 3.0))
            elif name in ("gloam_spill", "brine_falls", "petal_spill", "blossom_falls") and y >= 140 and r > 45:
                keep["ring2"].append((x, z, rv["width"] / 2.0 + 3.0))
    keep["summit"].append(P.HEART + (16.0,))           # the Old Heart's trunk and its roots' first reach
    return keep


def _clearance(deg, disks, sign):
    """For every bearing: the furthest (sign +1) or nearest (sign -1) radius any of the disks reaches along it; an
    edge kept beyond (+1) or inside (-1) that radius leaves every disk whole on its terrace."""
    out = np.full(deg.shape, -1e9 if sign > 0 else 1e9)
    a = np.radians(deg)
    ux, uz = np.sin(a), -np.cos(a)
    for (x, z, m) in disks:
        dx, dz = x - P.HEART[0], z - P.HEART[1]
        along = dx * ux + dz * uz                     # the disk's centre projected on the bearing's ray
        across = np.abs(dx * uz - dz * ux)
        hit = (across <= m) & (along > 0)
        half = np.sqrt(np.maximum(m * m - across * across, 0.0))
        if sign > 0:
            out = np.where(hit, np.maximum(out, along + half), out)
        else:
            out = np.where(hit, np.minimum(out, along - half), out)
    return out


# ------------------------------------------------------------------------------------------------ the shape
def shape():
    g = Geo()
    hx, hz = P.HEART
    dx, dz = XI + 0.5 - hx, ZI + 0.5 - hz
    R = np.hypot(dx, dz)
    PHI = np.degrees(np.arctan2(dx, -dz)) % 360.0
    g.R, g.PHI = R, PHI
    # One wobble of the bearing for all that is laid out by it (the steps between the forests, their borders, the
    # spine, the wall), so no border is a ruled line and each border still runs along its own step. It keeps still
    # where a road has to meet its step: the gates, the lift, the gorge.
    wob = (fbm01(XI, ZI, 46, 2, SEED + 90) - 0.5) * 12.0 + (fbm01(XI, ZI, 13, 2, SEED + 91) - 0.5) * 3.0
    pins = [P.at(P.GATE1_PHI, 139), P.at(P.GATE4_PHI, 69), P.LIFT["base"], P.LIFT["top"]]
    # the Ember Lift's cliff: one face along z = face_z, square to the north-south road (a distance from the Heart
    # made up from z alone near the lift, blended back into the true one between 9 and 22 blocks off)
    lx, lz = P.LIFT["x"] + 0.5, P.LIFT["face_z"]
    lw = 1 - smooth(np.hypot(XI + 0.5 - lx, ZI + 0.5 - lz), 9, 22)
    LIFT_R = 104.5
    RT = R * (1 - lw) + (LIFT_R + (ZI + 0.5 - lz)) * lw
    g.lift_w, g.RT = lw, RT
    lift_phi = P.polar(lx, lz)[1]
    pins += [(x, z) for x, z, _ in P.GORGE]
    still = np.ones((SZ, SX))
    for (px, pz) in pins:
        still = np.minimum(still, smooth(np.hypot(XI + 0.5 - px, ZI + 0.5 - pz), 12, 44))
    PHIW = (PHI + wob * still) % 360.0
    # At the two gates on a step the step turns to run north-south along the gate's x, so the gate stands square on
    # an east-west road: a bearing made up from x alone (the gate's bearing, half a degree per block east), blended
    # back into the true one between 16 and 34 blocks off.
    g.gate_w = np.zeros((SZ, SX))
    for key, gs in P.GATE_STEPS.items():
        w = 1 - smooth(np.hypot(XI + 0.5 - gs["x"], ZI + 0.5 - gs["z"]), 16, 34)
        fake = gs["phi"] + (XI + 0.5 - gs["x"]) * 0.5
        off = (PHIW - fake + 180.0) % 360.0 - 180.0
        PHIW = np.where(w > 0, (fake + off * (1 - w)) % 360.0, PHIW)
        g.gate_w = np.maximum(g.gate_w, w)
    g.PHIW = PHIW

    # ---- outline
    body = raster(closed_smooth(P.OUTLINE, 3))
    sd = sdist(body)
    coast = (fbm01(XI, ZI, 38, 3, SEED + 1) - 0.5) * 14 + (fbm01(XI, ZI, 11, 2, SEED + 2) - 0.5) * 5
    calm = np.zeros((SZ, SX))
    lx, _, lz = P.LANDING
    keep_pts = [(lx, lz), (555, -220), (563, -190), P.BRIDGE_ENDS["gorge"][0], P.BRIDGE_ENDS["gorge"][1]]
    for rv in P.RIVERS.values():
        keep_pts.append(rv["pts"][-1][:2])                        # where a river leaves the rim
    for (px, pz) in keep_pts:
        calm = np.maximum(calm, 1 - smooth(np.hypot(XI - px, ZI - pz), 10, 34))
    for name, (kind, width, pts) in P.ROADS.items():               # no cove bites a road off the isle
        d, _, _ = line_field(P.catmull(pts, 4.0), reach=40)
        calm = np.maximum(calm, 1 - smooth(d, 10, 30))
    edge = sd + coast * (1 - 0.85 * calm)
    land = edge > 0
    bite = (1 - np.abs(noise.fbm(XI, ZI, 52, 3, SEED + 40))) ** 6 * 26 * (1 - calm)
    land = (edge - bite) > 0
    # a river keeps its banks on the isle all the way to its mouth (no cove opens beside it to spill it sideways)
    for rv in P.RIVERS.values():
        pts = P.catmull([(x, z) for x, z, _ in rv["pts"]], 1.0)
        if len(pts) > 8:
            d, _, _ = line_field(pts[:-6], reach=12)
            land |= (d < rv["width"] / 2.0 + 3.0) & (sd > -14)
    lab, n = ndimage.label(land)
    if n > 1:
        sizes = ndimage.sum(land, lab, range(1, n + 1))
        land = lab == (1 + int(np.argmax(sizes)))
    # no slot-thin inlet and no hole through the isle: coves stay coves
    yy, xx = np.mgrid[-4:5, -4:5]
    land = ndimage.binary_closing(land, structure=(xx * xx + yy * yy) <= 16, border_value=0)
    land = ndimage.binary_fill_holes(land)
    g.main = land.copy()
    # hanging pools under the rim, and the loose rocks
    g.shelf = np.zeros((SZ, SX), dtype=bool)
    g.shelves = {}
    g.shelf_water = {}
    for name, sh in P.SHELVES.items():
        rv = _to_rim(P.RIVERS[sh["river"]], land)
        pts = P.catmull([(x, z) for x, z, _ in rv], 1.0)
        k = next(i for i, p in enumerate(pts) if not land[int(round(p[1])) - Z0, int(round(p[0])) - X0])
        (ax, az), (bx, bz) = pts[max(k - 4, 0)], pts[k]
        L = math.hypot(bx - ax, bz - az) or 1.0
        rad = sh["radius"]
        cx, cz = bx + (bx - ax) / L * (rad - 3), bz + (bz - az) / L * (rad - 3)
        d = np.hypot(XI + 0.5 - cx, ZI + 0.5 - cz) + (fbm01(XI, ZI, 4, 2, SEED + 70) - 0.5) * 3
        m = (d < rad) & ~land
        g.shelves[name] = m
        g.shelf |= m
        g.shelf_water[name] = rv[-1][2] - sh["drop"]
    g.islet = np.zeros((SZ, SX), dtype=np.int16)
    for i, (name, ix, iz, ir, iy) in enumerate(P.ISLETS):
        d = np.hypot(XI - ix, ZI - iz) + (fbm01(XI, ZI, 6, 2, SEED + 50 + i) - 0.5) * ir * 0.7
        g.islet[(d < ir) & ~land & ~g.shelf] = i + 1
    land = land | g.shelf | (g.islet > 0)
    g.land = land
    g.ed = np.where(land, ndimage.distance_transform_edt(land), 0.0)     # distance to the rim, inside
    g.bay = np.zeros((SZ, SX), dtype=bool)                                # (the main island's: no bay here)
    g.bay_sd = np.full((SZ, SX), -999.0)

    # ---- the terraces' edges, as profiles round the Heart (a value every half degree). The inner cliff wanders in
    # lobes and gullies, keeps clear of every road, pool and stage on both terraces, and is a broad mountainside (a
    # rock crown, bands of rock with ledges, a talus foot), except where water falls: there it stands sheer.
    DEG = np.arange(0.0, 360.0, 0.5)
    c1x, c1z = 100.0 * np.sin(np.radians(DEG)), -100.0 * np.cos(np.radians(DEG))

    def circ(scale, octaves, seed):
        return fbm01(c1x, c1z, scale, octaves, seed) * 2.0 - 1.0

    def per_cell(prof):
        return np.interp(PHI, np.r_[DEG, 360.0], np.r_[prof, prof[0]])

    keep = _keep_lists()
    need2, limit1 = _clearance(DEG, keep["ring2"], +1), _clearance(DEG, keep["ring1"], -1)
    need3, limit2 = _clearance(DEG, keep["summit"], +1), _clearance(DEG, keep["ring2"], -1)
    th_deg = (DEG - P.WALL_PHI) % 360.0 + P.WALL_PHI
    u_deg = (DEG - U0) % 360.0 + U0
    h1_deg = _interp(P.RING1_Y, th_deg) + 9.0                             # the outer ring at the cliff's foot
    h2_deg = _interp(P.RING2_Y, u_deg)
    sheer = np.zeros(DEG.shape)
    for phi_s, half in SHEER:
        dd = np.abs((DEG - phi_s + 180.0) % 360.0 - 180.0)
        sheer = np.maximum(sheer, 1 - smooth(dd, half, half + 5))
    g.sheer_deg = sheer

    gul = (1 - np.abs(noise.fbm(c1x, c1z, 7, 2, SEED + 30))) ** 14
    r2top = _phi_table(P.R2, DEG) + 12.0 * circ(55, 2, SEED + 3) + 4.0 * circ(16, 2, SEED + 4) - 9.0 * gul
    r2top = np.maximum(r2top, need2)
    drop2 = np.maximum(h2_deg - h1_deg, 0.0)
    # as broad as the room between the two terraces' places allows: a slope of about one in one
    w2 = np.clip(1.0 * drop2, 14.0, 42.0) * (0.85 + 0.15 * (circ(24, 2, SEED + 32) + 1.0))
    w2 = w2 * (1 - sheer) + 5.0 * sheer
    r2foot = np.minimum(r2top + w2, limit1)
    r2top = np.where(r2foot - r2top < w2, np.maximum(need2, np.minimum(r2top, r2foot - w2)), r2top)
    r2foot = np.maximum(r2foot, r2top + 4.0)
    lk = 1 - smooth(np.abs((DEG - lift_phi + 180.0) % 360.0 - 180.0), 7, 12)
    r2top = r2top * (1 - lk) + (LIFT_R - 0.3) * lk                     # the lift's face: one block, sheer
    r2foot = r2foot * (1 - lk) + (LIFT_R + 0.3) * lk
    r3top = _phi_table(P.R3, DEG) + 3.0 * circ(18, 2, SEED + 5)
    r3top = np.maximum(r3top, need3)
    drop3 = np.maximum(P.SUMMIT_Y - h2_deg, 0.0)
    w3 = np.clip(0.5 * drop3, 6.0, 20.0)
    r3foot = np.maximum(np.minimum(r3top + w3, limit2), r3top + 4.0)
    g.squeezed = dict(ring2=float(np.where(lk < 0.5, r2top + w2 - r2foot, 0.0).max()),
                      summit=float((r3top + w3 - r3foot).max()))

    rag = (fbm01(XI, ZI, 6, 2, SEED + 31) - 0.5) * 2.4 * (1 - lw)         # no edge is a drawn curve (but the lift's)
    R2top = per_cell(r2top) + rag
    R2foot = per_cell(r2foot) + rag * 0.6
    R3top = per_cell(r3top) + rag * 0.6
    R3foot = per_cell(r3foot) + rag * 0.4
    g.R2top, g.R2foot, g.R3top, g.R3foot = R2top, R2foot, R3top, R3foot
    g.R2f, g.R3f = R2top, R3top                                         # (older names)
    g.profiles = dict(deg=DEG, r2top=r2top, r2foot=r2foot, r3top=r3top, r3foot=r3foot, need2=need2,
                      limit1=limit1, need3=need3, limit2=limit2)
    jag = fbm01(XI, ZI, 5, 2, SEED + 6)
    in_spine = (PHIW >= P.SPINE[0]) & (PHIW <= P.SPINE[1])
    # spurs and gullies down the mountainsides: lines along the bearing, bent and broken by the ground's own noise
    phib = np.radians(PHI + 8.0 * (fbm01(XI, ZI, 30, 2, SEED + 36) - 0.5))
    bx_, bz_ = 100.0 * np.sin(phib), -100.0 * np.cos(phib)
    spur = (1 - np.abs(noise.fbm(bx_, bz_, 8, 2, SEED + 35))) ** 5 * smooth(fbm01(XI, ZI, 10, 2, SEED + 37), 0.3, 0.8)
    gully = (1 - np.abs(noise.fbm(bx_, bz_, 11, 2, SEED + 38))) ** 10 * fbm01(XI, ZI, 16, 2, SEED + 39)
    g.gully = gully

    # ---- the outer ring: height along theta, then the forests' own cross-profiles
    theta0 = (PHIW - P.WALL_PHI) % 360.0 + P.WALL_PHI                 # 212 .. 572, the wall at both ends
    d2 = np.maximum(RT - R2foot, 0.0)                                   # from the inner cliff's foot
    s1 = d2 / (d2 + g.ed + 1e-3)                                        # 0 at the inner cliff, 1 at the rim
    tj = (fbm01(XI, ZI, 9, 2, SEED + 10) - 0.5) * 3.0 * (1 - g.gate_w)  # the steps' lines are ragged (not at a gate)

    roll = (fbm01(XI, ZI, 34, 3, SEED + 11) - 0.5) * 5 + (fbm01(XI, ZI, 12, 2, SEED + 12) - 0.5) * 2
    hum = (fbm01(XI, ZI, 9, 3, SEED + 13) - 0.5)
    ridged = (1 - np.abs(noise.fbm(XI, ZI, 17, 3, SEED + 14))) ** 3

    def ring1(theta):
        base = _interp(P.RING1_Y, theta + tj)
        elder = 1 - smooth(theta, 330, 336)
        frost = smooth(theta, 330, 336) * (1 - smooth(theta, 410, 414))
        crown = smooth(theta, 416, 420) * (1 - smooth(theta, 484, 496))
        sun = smooth(theta, 484, 496)
        # the hillside under the inner cliff: a forested slope rising to the cliff's foot, ribbed by spurs
        slope = (1 - smooth(d2, 0, 42)) ** 1.5
        rib = spur * (1 - smooth(d2, 0, 18)) * 5.0
        h = base + roll + rib
        h += elder * (9.0 * slope - 2.2 * np.sin(np.pi * np.clip(s1, 0, 1)) ** 2)
        lip = smooth(s1, 0.5, 0.95)
        h += frost * (9.0 * slope + 7.0 * lip + ridged * 7.0 * smooth(s1, 0.6, 0.92) + hum * 2)
        h += crown * (8.0 * slope + hum * 6.0)
        h += sun * (6.0 * slope - roll * 0.6 + (fbm01(XI, ZI, 22, 2, SEED + 15) - 0.5) * 2)
        return h

    H1 = ring1(theta0)
    # the Sunscar Wall: where the ring's end stands over its start, a cliff in ledges
    sw = np.minimum(theta0 - P.WALL_PHI, 572.0 - theta0) * R * np.pi / 180.0     # arc distance to the wall
    near_wall = sw < 4.5
    if near_wall.any():
        side = np.where(theta0 - P.WALL_PHI < 572.0 - theta0, 1.0, -1.0)          # +1 vale side, -1 Sunscar side
        t = np.clip((side * sw + 4.5) / 9.0, 0, 1)
        h_sun = ring1(np.full(R.shape, 571.9))
        h_vale = ring1(np.full(R.shape, 212.1))
        steps = np.maximum(np.round(np.abs(h_sun - h_vale) / 9.0), 1)
        blend = h_sun + (h_vale - h_sun) * ledge(t, steps, jag)
        H1 = np.where(near_wall, blend, H1)

    # Sunscar's buttes and Frostpine's crags: flat-topped towers and rock teeth on the outer ring
    for (phi, r, rad, hh) in P.BUTTES:                             # sheer sides, a cap tier, a skirt of scree
        bx, bz = P.at(phi, r)
        d = np.hypot(XI + 0.5 - bx, ZI + 0.5 - bz) + (fbm01(XI, ZI, 4, 2, SEED + 16 + int(phi)) - 0.5) * rad * 0.45
        body = 1 - smooth(d, rad, rad + 0.8)
        cap = 1 - smooth(d, rad * 0.62, rad * 0.62 + 0.8)
        skirt = (1 - smooth(d, rad, rad + 4.5)) * (0.6 + 0.4 * jag)
        H1 = H1 + np.maximum(hh * (0.78 * body + 0.22 * cap), 3.0 * skirt)
    for (phi, r, rad, hh) in P.CRAGS:
        cx, cz = P.at(phi, r)
        d = np.hypot(XI + 0.5 - cx, ZI + 0.5 - cz) + (fbm01(XI, ZI, 4, 2, SEED + 17 + int(phi)) - 0.5) * rad * 0.6
        w = (1 - smooth(d, 0, rad + 2)) ** 1.4
        H1 = H1 + hh * w * (0.75 + 0.5 * ridged)

    # ---- the inner ring
    u = (PHIW - U0) % 360.0 + U0                                       # 195 .. 555 from the Ember Lift round
    s2 = np.clip((RT - R3foot) / np.maximum(R2top - R3foot, 1.0), 0, 1)  # 0 at the summit cliff's foot, 1 at the edge
    uj = (fbm01(XI, ZI, 8, 2, SEED + 18) - 0.5) * 2.5 * (1 - g.gate_w)
    H2 = _interp(P.RING2_Y, u + uj)
    gloam = 1 - smooth(u, 294, 302)
    brine = smooth(u, 294, 302) * (1 - smooth(u, 380, 384))
    bloss = smooth(u, 380, 384)
    rim2 = smooth(s2, 0.84, 0.98)
    H2 = H2 + 2.5 * (1 - smooth(s2, 0, 0.3)) + roll * 0.3              # a short slope up to the summit's cliff
    H2 = H2 + gloam * (-6.5 * np.sin(np.pi * s2) ** 1.4 + 3.0 * rim2 + hum * 2.5 + roll * 0.4)
    H2 = H2 + brine * (hum * 1.6)
    H2 = H2 + bloss * (2.0 * (1 - s2) + hum * 2.0 + roll * 0.3)
    # the Heart's Spine: a rock ridge from the summit down to the Sunscar cliff. Beside it the inner ring's ground
    # runs on from Blossom's end down to Gloamwood's start; the ridge's ledged flanks stand between the two.
    k_sp = np.clip((PHIW - P.SPINE[0]) / (P.SPINE[1] - P.SPINE[0]), 0, 1)
    base_sp = _interp(P.RING2_Y, 510.0) + (_interp(P.RING2_Y, 195.0) - _interp(P.RING2_Y, 510.0)) * smooth(k_sp, 0.1, 0.9)
    mid_sp = 0.5 * (P.SPINE[0] + P.SPINE[1])
    arc_sp = np.abs((PHIW - mid_sp + 180.0) % 360.0 - 180.0) * np.pi / 180.0 * np.maximum(R, 1.0)
    crest = P.SUMMIT_Y + 2 - 30 * smooth(R, R3top, R2foot) + (ridged - 0.4) * 6
    reach = 9.0 + 0.16 * R + (fbm01(XI, ZI, 14, 2, SEED + 19) - 0.5) * 8
    ridge_t = np.clip(1 - arc_sp / reach, 0, 1)
    rise = np.maximum(crest - base_sp, 6.0)
    Hs = base_sp + hum * 2 + rise * ledge(ridge_t, np.maximum(np.round(rise / 4.0), 2), jag)

    # ---- the summit: a low dome round the trunk
    Hc = P.SUMMIT_Y + 1.6 * np.clip(1 - (R / np.maximum(R3top, 1)) ** 2, 0, 1) + hum * 1.2

    # ---- put the terraces together: mountainsides between them
    def band(t, drop, sheer_k, seed):
        """0..1 down a mountainside: a rock crown, bands of rock with ledges, a talus foot (sheer: one face)."""
        lipf = 0.12 + 0.10 * fbm01(XI, ZI, 23, 2, seed)
        talus = 0.22 * (1 - sheer_k)
        rockf = 1 - lipf - talus
        steps = np.maximum(np.round(drop * rockf / 4.5), 2)
        te = np.clip(t - 0.24 * spur * (1 - t) + 0.12 * gully * t, 0, 1)
        f = (lipf * smooth(te, 0.0, 0.07)
             + rockf * ledge(np.clip((te - 0.06) / (0.62 + 0.3 * sheer_k), 0, 1), steps, jag)
             + talus * smooth(te, 0.55, 1.0))
        return f

    sheer_c = per_cell(sheer)
    t3 = np.clip((R - R3top) / np.maximum(R3foot - R3top, 1.0), 0, 1)  # summit -> inner ring
    inner = np.where(R < R3top, Hc, np.where(R < R3foot, Hc + (H2 - Hc) * band(t3, np.abs(Hc - H2), 0.0, SEED + 41),
                                             H2))
    inner = np.where(in_spine & (R >= R3top), Hs, inner)
    t2 = np.clip((RT - R2top) / np.maximum(R2foot - R2top, 1.0), 0, 1)  # inner ring -> outer ring
    edge_in = np.where(in_spine, Hs, H2)
    cliff = edge_in + (H1 - edge_in) * band(t2, np.abs(edge_in - H1), sheer_c, SEED + 42)
    H = np.where(RT < R2top, inner, np.where(RT < R2foot, cliff, H1))

    part = np.full((SZ, SX), OFF, dtype=np.uint8)
    part[land & (RT >= R2foot)] = RING1
    part[land & (RT >= R2top) & (RT < R2foot)] = CLIFF2
    part[land & (R >= R3foot) & (RT < R2top)] = RING2
    part[land & (R >= R3top) & (R < R3foot)] = CLIFF3
    part[land & in_spine & (R >= R3top) & (R < R2foot)] = SPINE
    part[land & (R < R3top)] = SUMMIT

    # ---- the gorge and the cleft
    gm, gd, gw = poly_mask(P.GORGE)
    gm &= land & (R > R2top)
    cm, cd, cw = poly_mask(P.CLEFT)
    cm &= land
    g.gorge_mask, g.cleft_mask = gm, cm
    part[gm] = GORGE
    part[cm] = CLEFT
    part[g.shelf] = SHELF
    part[g.islet > 0] = ISLET
    g.part = part
    g.theta, g.u, g.s1, g.s2, g.d2 = theta0, u, s1, s2, d2
    g.in_spine = in_spine

    # the gorge's floor sinks to the river; the cleft's floor is the Vale's at its mouth
    gr = P.RIVERS["gorge_river"]["pts"]
    gdist, gidx, glev = line_field([(x, z) for x, z, _ in gr], values=[y for _, _, y in gr], reach=20)
    H = np.where(gm, np.minimum(H, glev + 1.0 + 3.0 * smooth(gd, 2.5, 6.0)), H)
    H = np.where(cm, 95.0 + 0.6 * smooth(cd, 3, 6), H)

    # the landing and other plates
    for (name, px, pz, pr, py, ps) in P.PLATES:
        w = (1 - smooth(np.hypot(XI + 0.5 - px, ZI + 0.5 - pz), pr, pr + 12)) * ps
        H = H * (1 - w) + py * w

    # ---- the rim: no cliff top is a knife; the very edge breaks a little lower
    H = np.where(land & (part == RING1), H - 1.4 * (1 - smooth(g.ed, 0, 4)), H)

    # ---- hanging pools and loose rocks
    g.water = np.full((SZ, SX), -999, dtype=np.int32)
    g.bed = np.zeros((SZ, SX))
    for name, sh in P.SHELVES.items():
        m = g.shelves[name]
        wy = g.shelf_water[name]
        rim = g.ed < 2.6 + (fbm01(XI, ZI, 5, 2, SEED + 60) - 0.5) * 1.6
        H = np.where(m, np.where(rim, wy + 1.0 + fbm01(XI, ZI, 4, 2, SEED + 61) * 1.8, wy - 1.0), H)
        pool = m & ~rim
        g.water[pool] = wy
        g.bed = np.where(pool, wy - 1.4 - 2.6 * smooth(g.ed, 3, 9), g.bed)
    for i, (name, ix, iz, ir, iy) in enumerate(P.ISLETS):
        m = g.islet == i + 1
        d = np.hypot(XI - ix, ZI - iz)
        H = np.where(m, iy + 2.4 * (1 - (d / ir) ** 2) + (fbm01(XI, ZI, 5, 2, SEED + 62) - 0.5) * 2.0, H)

    g.Hpre = H.copy()                                                   # before the water shaped it
    _waters(g, H)
    g.Hf = H
    g.use = np.zeros((SZ, SX), dtype=np.uint8)
    g.use[g.water > -900] = WATER
    g.h2 = None
    g.roads = {}
    g.forest = forest_map(g)
    return g


def _to_rim(rv, land):
    """A river that leaves the isle runs on to two blocks past the rim (the coast's noise moved the rim)."""
    pts = rv["pts"]
    (ax, az, _), (bx, bz, by) = pts[-2], pts[-1]
    L = math.hypot(bx - ax, bz - az) or 1.0
    ux, uz = (bx - ax) / L, (bz - az) / L
    inside = lambda x, z: 0 <= int(round(z)) - Z0 < SZ and 0 <= int(round(x)) - X0 < SX and \
        land[int(round(z)) - Z0, int(round(x)) - X0]
    if inside(bx, bz):
        s = 0.0
        while inside(bx + ux * s, bz + uz * s) and s < 60:
            s += 1.0
        pts = pts[:-1] + [(int(round(bx + ux * (s + 2))), int(round(bz + uz * (s + 2))), by)]
    else:
        s = 0.0
        while not inside(bx - ux * s, bz - uz * s) and s < 30:
            s += 1.0
        pts = pts[:-1] + [(int(round(bx - ux * (s - 3))), int(round(bz - uz * (s - 3))), by)]
    rv["pts"] = pts
    return pts


def _passed(p, a, b):
    """True when point p has gone past b on the way from a."""
    vx, vz = b[0] - a[0], b[1] - a[1]
    return (p[0] - b[0]) * vx + (p[1] - b[1]) * vz >= -0.5


def _waters(g, H):
    """Lakes and rivers. A lake makes a hollow where the land is higher and a rim where it is lower, but only on its
    own terrace; a river shapes its banks only where the ground is near its level, and at a fall it cuts a slot
    through the cliff, so the falling water always hangs against rock."""
    water, bed = g.water, g.bed
    pre = g.Hpre
    for (name, lx, lz, lr, ly) in P.LAKES:
        d = np.hypot(XI - lx, ZI - lz) + (fbm01(XI, ZI, 7, 2, SEED + 10 + lr) - 0.5) * lr * 0.45
        lake = (d < lr) & g.land
        mine = np.abs(pre - ly) < 12
        ring = smooth(d, lr, lr + 8)
        up = smooth(d, lr + 1.5, lr + 12)
        hollow = (H >= ly + 1.2) & (d < lr + 8)
        rise = (H < ly + 1.2) & (d < lr + 12) & mine
        H[:] = np.where(hollow, (ly + 1.2) * (1 - ring) + H * ring, np.where(rise, (ly + 1.2) * (1 - up) + H * up, H))
        water[lake] = ly
        bed[:] = np.where(lake, ly - 1.0 - 3.6 * np.clip((lr - d - 2.0) / (lr * 0.6), 0, 1), bed)
    g.rivers = {}
    river_d = np.full((SZ, SX), 1e9)
    for name, rv in P.RIVERS.items():
        raw = rv["pts"]
        pts = P.catmull([(x, z, y) for x, z, y in raw], 1.0)
        # the level of each point: the upstream raw point's, the fall where the next raw point is passed; but a big
        # fall (a cliff between two terraces) drops where the ground drops, not at the plan's point
        seg = 0
        levels = []
        for p in pts:
            if seg + 1 < len(raw) and _passed(p, raw[seg], raw[seg + 1]):
                seg += 1
            levels.append(raw[min(seg, len(raw) - 1)][2])
        levels = np.array(levels, dtype=np.float64)
        for k in range(1, len(pts)):
            if levels[k] < levels[k - 1] - 8:                      # a big fall planned at point k
                hi = levels[k - 1]
                j0 = k
                while j0 > 1 and levels[j0 - 1] == hi:
                    j0 -= 1
                first = k
                for j in range(j0, k + 1):                          # the first point where the ground has dropped
                    x, z = int(round(pts[j][0])), int(round(pts[j][1]))
                    if pre[z - Z0, x - X0] < hi - 3:
                        first = j
                        break
                levels[first:k] = levels[k]
        d, idx, _ = line_field([(p[0], p[1]) for p in pts], reach=26)
        lev = levels[np.clip(idx, 0, len(levels) - 1)]
        half = rv["width"] / 2.0 + (fbm01(XI, ZI, 11, 2, SEED + 12) - 0.5) * 1.4
        chan = (d < half + 0.6) & g.main
        wet = (d < half) & g.main
        t = smooth(d, half + 1.5, half + 11)
        near = (d < half + 11) & (np.abs(pre - lev) < 9)
        soft = ndimage.uniform_filter(lev, size=7, mode="nearest")
        jag = (fbm01(XI, ZI, 4, 2, SEED + 13) - 0.5) * 4
        levb = np.where(np.abs(soft - lev) > 0.4, np.clip(soft + jag, np.minimum(lev, soft), np.maximum(lev, soft)), lev)
        bank = (levb + 1.3) * (1 - t) + H * t
        H[:] = np.where(near & ~chan, np.where(H > levb + 1.3, bank, np.maximum(H, bank)), H)
        H[:] = np.where(chan, np.minimum(H, lev + 1.0), H)          # the channel: the slot through a cliff too
        newer = wet & ((water < -900) | (lev < water))
        water[newer] = lev[newer].astype(np.int32)
        bed[:] = np.where(newer, lev - 1.0 - 1.2 * np.clip(1 - d / np.maximum(half, 0.1), 0, 1), bed)
        river_d = np.minimum(river_d, d - half)
        g.rivers[name] = dict(points=pts, levels=levels.tolist(), width=rv["width"])
    g.river_d = river_d


def forest_map(g):
    """Which forest every land cell belongs to (codes of isle/Grove.java, 0 = none: the summit, the spine)."""
    f = np.zeros((SZ, SX), dtype=np.uint8)
    phi = g.PHIW
    for key, fo in P.FORESTS.items():
        a, b = fo["span"]
        inside = ((phi >= a) & (phi < b)) if a < b else ((phi >= a) | (phi < b))
        if fo["ring"] == 1:                                     # a cliff band belongs to the terrace at its foot
            m = inside & np.isin(g.part, (RING1, CLIFF2, GORGE, CLEFT, SHELF))
        else:
            m = inside & np.isin(g.part, (RING2, CLIFF3))
        f[m & g.land] = fo["code"]
    # the gorge is the border between Frostpine (its north-west side) and the Canopy Crown (south-east), whatever
    # the bearing says: within 34 blocks of its line the side decides
    gpts = [(x, z) for x, z, _ in P.GORGE]
    d, idx, _ = line_field(gpts, reach=34)
    a = np.array(gpts, dtype=np.float64)
    i = np.clip(idx, 0, len(gpts) - 2)
    vx, vz = a[i + 1, 0] - a[i, 0], a[i + 1, 1] - a[i, 1]
    cross = vx * (ZI + 0.5 - a[i, 1]) - vz * (XI + 0.5 - a[i, 0])        # > 0: right of the line going outward
    near = (d < 34) & g.land & np.isin(g.part, (RING1, CLIFF2, SHELF)) & np.isin(f, (1, 7))
    f[near & (cross > 0)] = P.FORESTS["crown"]["code"]
    f[near & (cross <= 0)] = P.FORESTS["frostpine"]["code"]
    f[g.part == GORGE] = P.FORESTS["frostpine"]["code"]         # the gorge's floor is Frostpine's (one walks into it)
    # where a fall has cut its slot through the inner cliff, the slot's foot (far below the ring round it) belongs to
    # the terrace the water falls to
    ring2 = np.isin(f, [fo["code"] for fo in P.FORESTS.values() if fo["ring"] == 2])
    H = g.Hf if getattr(g, "Hf", None) is not None else None
    if H is not None:
        top = ndimage.maximum_filter(np.where(ring2, H, -999.0), size=13)
        deep = ring2 & (H < top - 14)
        if deep.any():
            outer = np.isin(f, [fo["code"] for fo in P.FORESTS.values() if fo["ring"] == 1]) & g.land
            idx = ndimage.distance_transform_edt(~outer, return_distances=False, return_indices=True)
            f[deep] = f[idx[0], idx[1]][deep]
    f[g.islet > 0] = 0
    return f


# ------------------------------------------------------------------------------------------------ the gates hold
def tiers(g):
    """Per cell the gate after which a player may walk there: 0 the Vale, then one per gate in plan.GATES order (the
    summit and the Spine with the last); -1 off the isle."""
    t = np.full(g.forest.shape, -1, dtype=np.int8)
    t[g.land] = 0
    for i, gate in enumerate(P.GATES, 1):
        for key in gate["opens"]:
            if key in P.FORESTS:
                t[g.forest == P.FORESTS[key]["code"]] = i
    t[np.isin(g.part, (SUMMIT, SPINE)) & g.land] = len(P.GATES)
    t[g.part == ISLET] = -1
    t[~g.land] = -1
    return t


def _stand(g):
    """Where a player's feet are, per column: on the ground, on the road, at the water's top (swimming)."""
    feet = g.H + 1.0
    feet = np.where(g.h2 >= 0, g.h2 / 2.0 + 1.0, feet)
    return np.where((g.water > -900) & (g.h2 < 0), np.maximum(g.water + 1.0, feet), feet)


def walk(g, stage, feet=None, tier=None, up=1.25, down=12.0):
    """On foot from the landing with the gates up to `stage` open (the Let-Down Bridge and the lift as links): the
    columns reached, and every step out of them into a forest that is not open yet (a leak)."""
    from collections import deque
    feet = _stand(g) if feet is None else feet
    tier = tiers(g) if tier is None else tier
    def cell(p):
        return int(math.floor(p[1])) - Z0, int(math.floor(p[0])) - X0
    links = {}
    if stage >= 2:
        a, b = P.BRIDGE_ENDS["gorge"]
        links.setdefault(cell(a), []).append(cell(b))
        links.setdefault(cell(b), []).append(cell(a))
    if stage >= 3:
        a, b = cell(P.LIFT["base"]), cell(P.LIFT["top"])
        links.setdefault(a, []).append(b)
        links.setdefault(b, []).append(a)
    gate_road = np.zeros(feet.shape, bool)
    for gate in P.GATES:
        gx, gz = gate["at"]
        gate_road[gz - 8 - Z0:gz + 9 - Z0, gx - 8 - X0:gx + 9 - X0] = True
    gate_road &= g.h2 >= 0
    lx, _, lz = P.LANDING
    seed = cell((lx, lz))
    seen = np.zeros(feet.shape, bool)
    seen[seed] = True
    q = deque([seed])
    leaks = []
    sz, sx = feet.shape
    while q:
        z, x = q.popleft()
        h = feet[z, x]
        for nb in links.get((z, x), ()):
            if not seen[nb]:
                seen[nb] = True
                q.append(nb)
        for dz, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            nz, nx = z + dz, x + dx
            if not (0 <= nz < sz and 0 <= nx < sx) or seen[nz, nx] or tier[nz, nx] < 0:
                continue
            hn = feet[nz, nx]
            if hn - h > up or h - hn > down:
                continue
            if tier[nz, nx] > stage:
                if not (gate_road[z, x] or gate_road[nz, nx]):
                    leaks.append((z, x, nz, nx))
                continue
            seen[nz, nx] = True
            q.append((nz, nx))
    return seen, leaks


def seal(g, log=print):
    """No way round a gate on foot: wherever a player could step from an open forest into one that a later gate
    opens, the far cell becomes a rock step at least two and a half blocks over the near one (the border's step made
    sheer where the landform left it walkable). Roads and water are never raised: a road that crosses a border outside
    a gate is named; a pool at a fall's foot that lies over the border is left (the fall is the step; swimming up a
    fall is for the Java district check, docs/foraging/OPUS.md)."""
    tier = tiers(g)
    raised, cells, left, pools = 0, set(), [], set()
    for rnd in range(6):
        feet = _stand(g)
        todo = {}
        for stage in range(len(P.GATES)):
            _, leaks = walk(g, stage, feet, tier)
            for (z, x, nz, nx) in leaks:
                need = feet[z, x] + 2.6 - feet[nz, nx]
                if g.h2[nz, nx] >= 0:
                    left.append((int(nx) + X0, int(nz) + Z0))
                    continue
                if g.water[nz, nx] > -900:                       # a pool at a fall's foot: the fall is the step
                    pools.add((int(nx) + X0, int(nz) + Z0))
                    continue
                todo[(nz, nx)] = max(todo.get((nz, nx), 0.0), need)
        if not todo:
            break
        for (z, x), need in todo.items():
            k = int(math.ceil(need))
            g.H[z, x] += k
            g.Hf[z, x] = max(g.Hf[z, x], float(g.H[z, x]))
            raised += k
            cells.add((z, x))
    g.sealed = sorted((int(x) + X0, int(z) + Z0) for z, x in cells)
    g.seal_left = sorted(set(left))
    log("gates hold: %d cells raised (%d blocks in all), %d pool cells at falls' feet%s" % (
        len(cells), raised, len(pools), "; A ROAD CROSSES A BORDER outside a gate at %s" % g.seal_left[:12] if left
        else ""))


LEAP_Y = {}


# ------------------------------------------------------------------------------------------------ the road
PINNED_AT = {}                                  # filled in lay_roads from the bridge decks


def lay_roads(g):
    """Grade every road: heights in half blocks, at most half a block per block; lays them into the ground."""
    H = g.Hf
    h2 = np.full((SZ, SX), -1, dtype=np.int32)             # road surface in half blocks (-1: no road)
    g.road_e = np.ones((SZ, SX))                           # 0 on a road's centre line, 1 at its edge
    a, b = P.BRIDGE_ENDS["gorge"]
    deck = int(round(max(H[int(round(a[1])) - Z0, int(round(a[0])) - X0], H[int(round(b[1])) - Z0, int(round(b[0])) - X0])))
    g.gorge_deck = deck
    pinned = {"frost_road": [("end", deck)], "crown_road": [("start", deck)]}
    # a gate on a step: the high side's ground at the gate is where the low road arrives and the high road leaves;
    # the low road's last stretch is a walled ramp (no slope beside it), so the step stays a step
    g.gate_y, ramp_of = {}, {}
    for key, gs in P.GATE_STEPS.items():
        gx, gz = gs["x"] - X0, gs["z"] - Z0
        east = float(np.median(H[gz - 3:gz + 4, gx + 3:gx + 10]))
        west = float(np.median(H[gz - 3:gz + 4, gx - 9:gx - 2]))
        y = int(round(max(east, west)))
        g.gate_y[key] = y
        pinned.setdefault(gs["low"], []).append(("end", y))
        pinned.setdefault(gs["high"], []).append(("start", y))
        ramp_of[gs["low"]] = key
    g.ramps = {}
    for name in P.ROAD_ORDER:
        kind, width, raw = P.ROADS[name]
        pts = P.catmull(raw, 1.0)
        ys = np.array([H[int(round(p[1])) - Z0, int(round(p[0])) - X0] for p in pts])
        for end, y in pinned.get(name, []):                             # the pinned ends, before the smoothing
            ys[0 if end == "start" else -1] = y
        wide = ndimage.maximum_filter(g.water, size=2 * int(np.ceil(width / 2.0)) + 1)   # water under any lane
        wet = np.array([wide[int(round(p[1])) - Z0, int(round(p[0])) - X0] for p in pts])
        lift = 3.6 if kind in ("main", "street") else 2.6               # a stone bridge is humped
        ys = np.where(wet > -900, wet + lift, ys)                       # a bridge's deck clears the water
        k = 9 if kind != "path" else 5
        pad = np.concatenate([np.full(k, ys[0]), ys, np.full(k, ys[-1])])
        ys = np.convolve(pad, np.ones(2 * k + 1) / (2 * k + 1), mode="valid")
        ys = np.where(wet > -900, np.maximum(ys, wet + lift - 0.1), ys)
        grade = 0.5 if kind in ("main", "street") else 1.0
        for end, y in pinned.get(name, []):
            ys[0 if end == "start" else -1] = y
        for i in range(1, len(ys)):                                     # limit the slope, both ways
            ys[i] = min(max(ys[i], ys[i - 1] - grade), ys[i - 1] + grade)
        for i in range(len(ys) - 2, -1, -1):
            ys[i] = min(max(ys[i], ys[i + 1] - grade), ys[i + 1] + grade)
        need = np.where(wet > -900, wet + lift - 0.1, -1e9)             # the deck keeps its height over the water;
        ys = np.maximum(ys, need)                                       # the road climbs to it on ramps
        for i in range(1, len(ys)):
            ys[i] = max(ys[i], ys[i - 1] - grade)
        for i in range(len(ys) - 2, -1, -1):
            ys[i] = max(ys[i], ys[i + 1] - grade)
        for end, y in pinned.get(name, []):                             # a deck or a gate: arrive exactly there
            j = 0 if end == "start" else len(ys) - 1
            ys[j] = y
            rng_ = range(1, len(ys)) if end == "start" else range(len(ys) - 2, -1, -1)
            step = 1 if end == "start" else -1
            for i in rng_:
                prev = ys[i - step]
                ys[i] = min(max(ys[i], prev - grade), prev + grade)
        ramp = np.zeros(len(pts), dtype=bool)
        if name in ramp_of:                                             # the walled ramp up to the gate
            ground = np.array([H[int(round(p[1])) - Z0, int(round(p[0])) - X0] for p in pts])
            j = len(pts) - 1
            ex, ez = pts[-1][0], pts[-1][1]
            while j > 0 and len(pts) - j < 30 and (math.hypot(pts[j - 1][0] - ex, pts[j - 1][1] - ez) < 4 or (
                    ys[j - 1] > ground[j - 1] + 0.75 and ys[j - 1] <= ys[j] - 0.25)):
                j -= 1
            ramp[j:] = True
            g.ramps[name] = dict(gate=ramp_of[name], points=[(float(p[0]), float(p[1])) for p in pts[j:]],
                                 ys=[float(v) for v in ys[j:]], width=width)
        q = np.round(ys * 2).astype(np.int32) if kind in ("main", "street") else np.round(ys).astype(np.int32) * 2
        d, idx, _ = line_field([(p[0], p[1]) for p in pts], reach=14)
        rh = q[np.clip(idx, 0, len(q) - 1)]
        half = width / 2.0
        on = (d <= half) & g.land
        code = ROAD_KIND[kind]
        bridge = on & (g.water > -900)
        dry = on & ~bridge
        h2[on] = rh[on]
        g.road_e[on] = np.clip(d[on] / half, 0, 1)
        g.use[dry] = code
        g.use[bridge] = BRIDGE
        # the ground under and beside the road follows it (not beside a walled ramp)
        sh = 4.0 if kind != "path" else 2.5
        t = smooth(d, half, half + sh)
        near = (d < half + sh) & (g.water < -900) & g.land
        if ramp.any():
            near &= ~(ramp[np.clip(idx, 0, len(ramp) - 1)] & (d > half - 0.5))
        for key, gs in P.GATE_STEPS.items():                            # the step beside a gate stays sheer
            low = (XI < gs["x"]) & (np.hypot(XI + 0.5 - gs["x"], ZI + 0.5 - gs["z"]) < 10) & (d > half - 0.5)
            near &= ~low
        H[:] = np.where(near, (rh / 2.0) * (1 - t) + H * t, H)
        g.roads[name] = dict(kind=kind, width=width, points=pts, h2=q)
    g.h2 = h2
    settle_roads(g)
    return g


def _nb(a, fill):
    """The four neighbours of every cell of a (z, x) field, as a (4, SZ, SX) stack."""
    p = np.pad(a, 1, constant_values=fill)
    return np.stack([p[1:-1, 2:], p[1:-1, :-2], p[2:, 1:-1], p[:-2, 1:-1]])


def settle_roads(g):
    """Where ways meet they meet level (the main island's rule, unchanged): roads and streets never more than half
    a block between neighbours, paths never more than one block to a road beside them and to each other."""
    h = g.h2.astype(np.int32)
    before = h.copy()
    on = h >= 0
    soft = on & (g.use == PATH)
    fixed = on & (g.use == BRIDGE)
    hard = on & ~soft
    BIG = 10 ** 6
    for _ in range(60):
        top = _nb(np.where(hard, h, -BIG), -BIG).max(axis=0)
        m = hard & ~fixed & (h < top - 1)
        if not m.any():
            break
        h[m] = (top - 1)[m]
    up = np.where(hard, h, BIG).astype(np.int64)
    lo = np.where(hard, h, -BIG).astype(np.int64)
    for _ in range(80):
        u2 = np.minimum(up, _nb(np.where(on, up, BIG), BIG).min(axis=0) + 2)
        l2 = np.maximum(lo, _nb(np.where(on, lo, -BIG), -BIG).max(axis=0) - 2)
        u2, l2 = np.where(soft, u2, up), np.where(soft, l2, lo)
        if (u2 == up).all() and (l2 == lo).all():
            break
        up, lo = u2, l2
    upe = np.where(up < BIG // 2, up - (up % 2), up)
    loe = np.where(lo > -BIG // 2, lo + (lo % 2), lo)
    h = np.where(soft, np.clip(h, np.minimum(loe, upe), upe), h).astype(np.int32)
    for _ in range(80):
        top = _nb(np.where(soft, h, -BIG), -BIG).max(axis=0)
        want = np.minimum(top - 2, upe)
        m = soft & (h < want)
        if not m.any():
            break
        h[m] = want[m]
    h = np.where(soft, h - (h % 2), h).astype(np.int32)
    g.h2 = np.where(on, h, g.h2)
    delta = np.where(on, (h - before) / 2.0, 0.0)
    g.roads_settled = int((delta != 0).sum())
    if g.roads_settled:
        rise = ndimage.grey_dilation(np.maximum(delta, 0), size=(7, 7))
        fall = ndimage.grey_erosion(np.minimum(delta, 0), size=(7, 7))
        d = ndimage.distance_transform_edt(delta == 0)
        wgt = np.clip(1.0 - d / 4.0, 0, 1)
        beside = ~on & g.land & (g.water < -900)
        g.Hf[:] = np.where(beside, g.Hf + (rise + fall) * wgt, g.Hf)
        g.Hf[:] = np.where(on & (delta != 0), g.h2 / 2.0, g.Hf)


def finish(g):
    """Integer heights. Call after the sites have levelled their plots. (The main island's rule: water is held, a
    rock lip beside every fall, shore shelves to wade in from.)"""
    H = np.floor(g.Hf + 0.5).astype(np.int32)
    road = g.h2 >= 0
    H = np.where(road, g.h2 // 2, H)
    wet = g.water > -900
    bedi = np.floor(g.bed).astype(np.int32)
    H = np.where(wet, np.minimum(bedi, g.water - 1), H)
    dry = ~wet & g.land
    g.held = {}
    for size, drop in ((3, 0), (5, 3), (7, 8)):
        lv = ndimage.maximum_filter(g.water, size=size, mode="nearest")
        up = dry & (lv > -900) & (H < lv - drop) & (~road | (size == 3))
        up &= ~(g.shelf & (lv - H > 6))             # a hanging pool's rock is not a bank of the river falling to it
        g.held[size] = np.argwhere(up)
        H = np.where(up, lv - drop, H)
        g.Hf = np.where(up, np.maximum(g.Hf, lv - drop), g.Hf)
    was = np.where(wet, g.water, 9999)
    calm = ndimage.minimum_filter(was, size=7, mode="nearest") == ndimage.maximum_filter(g.water, size=7, mode="nearest")
    clear = ndimage.minimum_filter(((g.use == FREE) | wet).astype(np.uint8), size=5, mode="nearest") > 0
    stretch = fbm01(XI, ZI, 13, 2, SEED + 90)
    shelf = np.zeros(H.shape, dtype=bool)
    for size, more in ((3, 0.0), (5, 0.13)):
        lv = ndimage.maximum_filter(g.water, size=size, mode="nearest")
        m = dry & (g.use == FREE) & clear & calm & (lv > -900) & (H == lv + 1) & (stretch > 0.43 + more)
        if size == 5:
            m &= ndimage.maximum_filter(shelf.astype(np.uint8), size=3, mode="nearest") > 0
        H = np.where(m, lv, H)
        g.Hf = np.where(m, np.minimum(g.Hf, lv + 0.3), g.Hf)
        shelf |= m
    g.shore = shelf
    g.H = H
    g.half = road & (g.h2 % 2 == 1) & (g.use != BRIDGE)
    return g
