"""PoseKit: solving a boss's move keys against his own rig, so what he holds lands where his blows are (2026-12-16).

A clip in de.aetherion.bossengine.body.BodyMoves is a list of keys, each a set of bone angles. For a boss with a
long weapon, angles guessed by eye put the blade over the players' heads or the off hand beside the haft. This kit
works the other way round: give it where a fist should be, which way the haft runs and where the edge faces, and
it finds the angles, the same way the game will pose them.

    kit = posekit.Kit(body, hand_r=("fore_r", (-0.3, -22, 0)), hand_l=("fore_l", (0.3, -22, 0)),
                      weapon="glaive", tip=(0, 96, 4), butt=(0, -30, 0))
    p = kit.solve_arm({}, "r", target, seed)          # the right fist on a world point (px)
    p = kit.wrist_exact(p, along, edge, prev)         # the weapon bone turned exactly, the Euler branch nearest prev
    p = kit.solve_arm(p, "l", kit.haft_point(p, -16), seed)   # the left fist on the haft

A pose is {bone: (pitch, yaw, roll)} in degrees, as BodyMoves keys hold them; the bone rotation order and the
pivots are render._posed's, which BodyMoves mirrors (world = parent . T(pivot) . rest . pose). World space is the
forge's: +x his left, +y up, +z ahead, boss pixels (32 to a block at size 1, so scale by body.size / 32).
frostbound_moves.py is the worked example and writes the Frostbound's clips.
"""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw
from scipy.optimize import minimize

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.normpath(os.path.join(HERE, "..", "..", ".."))
sys.path.insert(0, os.path.join(REPO, "Aethermobs", "tools", "petforge"))

import forge  # noqa: E402
import render  # noqa: E402


def unit(v):
    v = np.array(v, dtype=float)
    return v / np.linalg.norm(v)


def dir_from(bearing_deg, elev_deg):
    """A unit direction: bearing 0 ahead (+z), positive towards his left (+x); elevation positive up."""
    b, e = math.radians(bearing_deg), math.radians(elev_deg)
    return np.array([math.sin(b) * math.cos(e), math.sin(e), math.cos(b) * math.cos(e)])


def bearing(v):
    return math.degrees(math.atan2(v[0], v[2]))


def elevation(v):
    return math.degrees(math.atan2(v[1], math.hypot(v[0], v[2])))


def lerp_pose(a, z, u, base=None):
    """As BodyMoves blends two keys: each named bone's angles lerped; a bone missing in a key sits at base."""
    base = base or {}
    out = {}
    for k in set(a) | set(z):
        p = a.get(k, base.get(k, (0, 0, 0)))
        q = z.get(k, base.get(k, (0, 0, 0)))
        out[k] = tuple(p[i] + (q[i] - p[i]) * u for i in range(3))
    return out


class Kit:
    def __init__(self, body, hand_r, hand_l, weapon, tip, butt):
        forge.shade(body)
        self.body = body
        self.bones = {b.name: b for b in body.bones}
        self.hand_r, self.hand_l = hand_r, hand_l
        self.weapon, self.tip, self.butt = weapon, tip, butt

    # -- where things are ------------------------------------------------------------------------------------
    def pt(self, pose, bone, local):
        m = render._posed(self.bones[bone], pose)
        return (m @ np.array([local[0], local[1], local[2], 1.0]))[:3]

    def axis(self, pose, bone, v):
        return render._posed(self.bones[bone], pose)[:3, :3] @ np.array(v, dtype=float)

    def haft_point(self, pose, s):
        """A point on the weapon's axis, s px from the grip along +y (the blade side)."""
        return self.pt(pose, self.weapon, (0, s, 0))

    def blade(self, pose):
        """(tip, butt, bearing, elevation) of the weapon in this pose."""
        t = self.pt(pose, self.weapon, self.tip)
        b = self.pt(pose, self.weapon, self.butt)
        return t, b, bearing(t - b), elevation(t - b)

    # -- solving ---------------------------------------------------------------------------------------------
    def solve_arm(self, pose, side, target, seed, lam=0.02, bounds=None):
        """arm_<side> (p, y, r) + fore_<side> (p) putting that fist on ``target`` (world px), kept near ``seed``
        (the arm's three angles and the elbow's), so neighbouring keys stay close and the blend stays short."""
        arm, fore = "arm_" + side, "fore_" + side
        hand = self.hand_r if side == "r" else self.hand_l
        target = np.array(target, dtype=float)
        seed = np.array(seed, dtype=float)

        def build(v):
            p = dict(pose)
            p[arm] = (v[0], v[1], v[2])
            p[fore] = (v[3], 0, 0)
            return p

        def cost(v):
            return float(np.sum((self.pt(build(v), *hand) - target) ** 2)) + lam * float(np.sum((v - seed) ** 2))

        bnd = bounds or [(-80, 200), (-100, 100), (-100, 100), (-12, 135)]
        best = None
        for st in (seed, seed + np.array([20, 0, 0, 0]), seed + np.array([-20, 10, 10, 20])):
            r = minimize(cost, st, method="L-BFGS-B", bounds=bnd)
            if best is None or r.fun < best.fun:
                best = r
        out = build([round(float(a), 1) for a in best.x])
        return out, float(np.linalg.norm(self.pt(out, *hand) - target))

    def wrist_exact(self, pose, along, edge, prev=(0, 0, 0)):
        """The weapon bone's angles that turn it exactly to ``along`` (grip -> blade) with its edge (+z) towards
        ``edge`` (made square to along); of the two Euler branches and their whole turns, the one nearest ``prev``."""
        d = unit(along)
        e = np.array(edge, dtype=float)
        e = unit(e - np.dot(e, d) * d)
        g = np.stack([np.cross(d, e), d, e], axis=1)
        f = render._posed(self.bones[self.weapon].parent, pose)[:3, :3]
        rest = forge.euler(*self.bones[self.weapon].rest)[:3, :3]
        w = rest.T @ f.T @ g
        a = math.asin(max(-1.0, min(1.0, -w[1, 2])))
        cands = []
        for aa in (a, math.pi - a):
            ca = math.cos(aa)
            if abs(ca) < 1e-6:
                continue
            psi = math.atan2(w[0, 2] / ca, w[2, 2] / ca)
            phi = math.atan2(w[1, 0] / ca, w[1, 1] / ca)
            cands.append((-math.degrees(aa), math.degrees(psi), math.degrees(phi)))
        best = None
        for c in cands:
            c2 = tuple(v + 360.0 * round((prev[i] - v) / 360.0) for i, v in enumerate(c))
            dist = sum((c2[i] - prev[i]) ** 2 for i in range(3))
            if best is None or dist < best[0]:
                best = (dist, c2)
        out = dict(pose)
        out[self.weapon] = tuple(round(v, 1) for v in best[1])
        assert np.allclose(self.axis(out, self.weapon, (0, 1, 0)), d, atol=0.02)
        assert np.allclose(self.axis(out, self.weapon, (0, 0, 1)), e, atol=0.02)
        return out

    def key(self, name, body, hand, seed_r, along, edge, prev, left_s=None, seed_l=None, show=True):
        """One key: body angles, the right fist on ``hand``, the weapon along/edge, the left fist on the haft
        ``left_s`` px from the grip if given."""
        p, e1 = self.solve_arm(dict(body), "r", hand, seed_r)
        p = self.wrist_exact(p, along, edge, prev)
        e2 = 0.0
        if left_s is not None:
            p, e2 = self.solve_arm(p, "l", self.haft_point(p, left_s), seed_l)
        if show:
            print("%-11s right fist off by %4.1f px, left %4.1f px, %s %s" % (name, e1, e2, self.weapon, p[self.weapon]),
                  file=sys.stderr)
        return p

    # -- looking ---------------------------------------------------------------------------------------------
    def track(self, a, z, steps=6, label=""):
        """The blade through a blend of two keys (smoothstep, as BodyMoves runs it)."""
        for i in range(steps + 1):
            u = i / steps
            p = lerp_pose(a, z, u * u * (3 - 2 * u))
            t, _, br, el = self.blade(p)
            print("  %s u=%.2f tip %s bearing %7.1f elevation %6.1f" % (label, u, np.round(t, 0), br, el))

    def sheet(self, poses, path, views=((-38, 12), (35, 25), (-100, 6)), px=2):
        lo, hi = self.body.bounds()
        grow = 120
        frame = ((lo[0] - grow, lo[1] - 30, lo[2] - grow), (hi[0] + grow, hi[1] + 60, hi[2] + grow))
        tiles = []
        for name, pose in poses:
            row = []
            for (yaw, pitch) in views:
                img = render.render(self.body, yaw=yaw, pitch=pitch, px=px, pose=pose, bg=(40, 44, 56, 255), frame=frame)
                ImageDraw.Draw(img).text((4, 2), "%s %d/%d" % (name, yaw, pitch), fill=(255, 255, 255, 255))
                row.append(img)
            tiles.append(row)
        tw = max(t.width for r in tiles for t in r)
        th = max(t.height for r in tiles for t in r)
        sh = Image.new("RGBA", (len(views) * (tw + 4) + 4, len(tiles) * (th + 4) + 4), (24, 26, 34, 255))
        for i, r in enumerate(tiles):
            for j, t in enumerate(r):
                sh.alpha_composite(t, (4 + j * (tw + 4), 4 + i * (th + 4)))
        sh.save(path)
        print("->", path, sh.size)


# -- Java ----------------------------------------------------------------------------------------------------
def java_key(clip, t, pose, order, lift=None, lean=None, var=None, width=118):
    """A BodyMoves key line, wrapped as the file wraps them."""
    head = "        %s%s.key(%sf)" % ("Key %s = " % var if var else "", clip, "%g" % t)
    if lift is not None:
        head += ".lift(%gf)" % lift
    if lean is not None:
        head += ".lean(%g)" % lean
    lines, cur = [], head
    for k in order:
        if k not in pose:
            continue
        x = '.b("%s", %d, %d, %d)' % (k, round(pose[k][0]), round(pose[k][1]), round(pose[k][2]))
        if len(cur) + len(x) > width:
            lines.append(cur)
            cur = " " * 16
        cur += x
    lines.append(cur + ";")
    return "\n".join(lines)
