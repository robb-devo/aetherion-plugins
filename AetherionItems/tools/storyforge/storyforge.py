"""StoryForge: the props that tell the Exile's and the Borderlands' story, as models (2026-12-10).

Robb, on the night's chain: the Exile "ähnlich von der Qualität her ... wie jetzt die neue Mining Island" and
"bisschen so Environmental Storytelling" in the Borderlands and the Exile. The Exile map is vanilla blocks only and
the Borderlands' wrecks were scaled vanilla blocks; what tells a story there is a model from here now: the court's
own lamps, the Faded (the afterimage of someone who faded mid-gesture), what they left, the lost patrol's wrecks
and what is left of the King's Road.

    python3 storyforge.py preview <dir> [set ...]   one sheet per set, nothing written into the repo
    python3 storyforge.py write                     models, atlases, CustomModelData rows and the catalog

The Exile's gates (sets `gates` and `gatework`, 2026-12-11) are in gateforge.py.

Built on the boss forge (BossEngine/tools/bossforge) and through it on PetForge: a set is one atlas, a prop one
part, so one item display shows it. Space: +Z is the prop's front, +X its left, +Y up; a prop stands with its foot
at the origin (a hanging lamp hangs from it, a wall lamp has the wall behind it at z = 0). Sets are drawn at 16
pixels to a block (the density of the blocks they stand among) unless they are small things held close (32).

What comes out:
  * assets/aetherion/models/item/story/<set>/<prop>.json and textures/item/story/<set>.png,
  * CustomModelData rows on minecraft:nautilus_shell from 8901 (story_codes.json, append-only) in gui_icons.json,
  * AetherionItems/src/main/resources/story-props.json for de.aetherion.items.world.StoryProps.
"""
import json
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.normpath(os.path.join(HERE, "..", "..", ".."))
sys.path.insert(0, os.path.join(REPO, "BossEngine", "tools", "bossforge"))

import bossforge  # noqa: E402
from bossforge import Boss, noise, speckle, edge, glow, forge, render, petexport  # noqa: E402
from forge import ramp  # noqa: E402

PACK = bossforge.PACK
MODELS = os.path.join(PACK, "models", "item", "story")
TEXTURES = os.path.join(PACK, "textures", "item", "story")
CATALOG = os.path.join(REPO, "AetherionItems", "src", "main", "resources", "story-props.json")
CODES = os.path.join(HERE, "story_codes.json")
MATERIAL = "nautilus_shell"
FIRST_CODE = 8901
REF = "aetherion:item/story/"


def ramps(b, *cols, noise_=0.04):
    return [b.ramp(ramp(c, noise=noise_)) for c in cols]


def _set(sid, ppb=16):
    b = Boss(sid, ppb=ppb)
    b.root = b.bone("root", None, (0, 0, 0))
    return b


def _prop(b, name, bright=False):
    return b.part(name, b.root, bright=bright)


def planks(b, tags, dark, along="x", every=4):
    """Board joints on the tagged cuboids: a dark line every few texels across the grain."""

    @b.paint
    def _p(P):
        if P.tag not in tags:
            return
        c = {"x": P.z, "z": P.x, "y": P.x + P.z}[along]
        P.set(np.floor(c + 100.25) % every == 0, dark)
    return _p


def bands(b, tags, mat, every=6, axis="y", phase=0):
    @b.paint
    def _p(P):
        if P.tag not in tags:
            return
        c = {"x": P.x, "y": P.y, "z": P.z}[axis]
        P.set(np.floor(c + 100 + phase) % every == 0, mat)
    return _p


# ================================================================================================ the court's lamps
def lamps():
    """The lamps of the Hofstadt: black-green bronze gone to verdigris, a gilt crown, and in the glass the
    aether-wick the King's workshop made ("212 lamps. All humming."). The soul ones are the lamps that are going
    out: the same make, the light gone thin and blue."""
    b = _set("lamps")
    bronze, verd, gilt, glass, wick, glass_s, wick_s, stone, soot = ramps(
        b, "#2c3a33", "#4f8f7c", "#d9b24a", "#f6d98a", "#fff6cf", "#7fb4d6", "#d6f2ff", "#8f8a80", "#16191a")

    def lantern(part, y0, k=1.0, soul=False, tag=""):
        """A six-pane lantern: foot ring at y0, body 7 high and 5 wide at k = 1, a crown and a gilt finial."""
        g, w = (glass_s, wick_s) if soul else (glass, wick)
        a = 2.5 * k
        part.add(tag + "foot", (-a - 0.5, y0, -a - 0.5, a + 0.5, y0 + 1 * k, a + 0.5), mat=bronze, tag="bronze")
        part.add(tag + "glass", (-a + 0.5, y0 + 1 * k, -a + 0.5, a - 0.5, y0 + 6 * k, a - 0.5), mat=g, tag="glass")
        part.add(tag + "wick", (-0.8 * k, y0 + 1.5 * k, -0.8 * k, 0.8 * k, y0 + 5 * k, 0.8 * k), mat=w, tag="wick")
        for i, (sx, sz) in enumerate(((-1, -1), (1, -1), (-1, 1), (1, 1))):
            part.add(tag + "bar%d" % i, (sx * a - 0.5 * k, y0 + 1 * k, sz * a - 0.5 * k, sx * a + 0.5 * k, y0 + 6 * k, sz * a + 0.5 * k),
                     mat=bronze, tag="bronze")
        part.add(tag + "cap", (-a - 0.5, y0 + 6 * k, -a - 0.5, a + 0.5, y0 + 7 * k, a + 0.5), mat=bronze, tag="bronze")
        part.add(tag + "crown", (-a + 1 * k, y0 + 7 * k, -a + 1 * k, a - 1 * k, y0 + 8 * k, a - 1 * k), mat=verd, tag="verd")
        part.add(tag + "finial", (-0.5 * k, y0 + 8 * k, -0.5 * k, 0.5 * k, y0 + 9.5 * k, 0.5 * k), mat=gilt, tag="gilt")
        return y0 + 9.5 * k

    # hangs from the origin (the underside of what it hangs on): a short chain, then the lantern
    for name, soul in (("hang", False), ("hang_soul", True)):
        h = _prop(b, name)
        h.add("chain_a", (-0.5, -2, -0.5, 0.5, 0, 0.5), mat=bronze, tag="chain")
        h.add("ring", (-1, -3, -0.5, 1, -2, 0.5), mat=gilt, tag="gilt")
        lantern(h, -12.5, 1.0, soul)
    # stands on the floor, a table, a fence post
    for name, soul in (("stand", False), ("stand_soul", True)):
        s = _prop(b, name)
        s.add("base", (-3.5, 0, -3.5, 3.5, 1, 3.5), mat=verd, tag="verd")
        top = lantern(s, 1, 1.0, soul)
        s.add("handle_l", (-3, top - 3, -0.5, -2, top + 1, 0.5), mat=bronze, tag="bronze")
        s.add("handle_r", (2, top - 3, -0.5, 3, top + 1, 0.5), mat=bronze, tag="bronze")
        s.add("handle_t", (-3, top + 1, -0.5, 3, top + 2, 0.5), mat=bronze, tag="bronze")
    # on a wall: the wall is behind it at z = 0, the origin at the middle of the wall plate
    for name, soul in (("sconce", False), ("sconce_soul", True)):
        w = _prop(b, name)
        w.add("plate", (-2, -4, 0, 2, 4, 1), mat=bronze, tag="bronze")
        w.add("rose", (-1, -1, 1, 1, 1, 1.6), mat=gilt, tag="gilt")
        w.add("arm", (-0.5, 1, 1, 0.5, 2, 6), mat=bronze, tag="bronze")
        w.add("brace", (-0.5, -3.2, 1, 0.5, -2.2, 5), mat=verd, tag="verd", rot=("x", -45, (0, -2.7, 1)))
        w.add("drop", (-0.5, -1, 5, 0.5, 1, 6), mat=bronze, tag="chain")
        lantern(w, -9.5, 0.8, soul, tag="l_")
        for c in w.cuboids:
            if c.name.startswith("l_"):
                x0, y0, z0, x1, y1, z1 = c.box
                c.box = (x0, y0, z0 + 5.5, x1, y1, z1 + 5.5)
    # the street lamp of the processional ways: a stone foot, a fluted bronze post, a gilt collar, one lantern
    for name, lit in (("post", True), ("post_dark", False)):
        p = _prop(b, name)
        p.add("plinth", (-4, 0, -4, 4, 3, 4), mat=stone, tag="stone")
        p.add("plinth2", (-3, 3, -3, 3, 5, 3), mat=stone, tag="stone")
        p.add("shaft_lo", (-1.5, 5, -1.5, 1.5, 14, 1.5), mat=bronze, tag="flute")
        p.add("collar", (-2, 14, -2, 2, 15.5, 2), mat=gilt, tag="gilt")
        p.add("shaft_hi", (-1, 15.5, -1, 1, 34, 1), mat=bronze, tag="flute")
        p.add("yoke", (-3.5, 33, -0.5, 3.5, 34, 0.5), mat=verd, tag="verd")
        p.add("yoke_l", (-3.5, 34, -0.5, -2.5, 36, 0.5), mat=verd, tag="verd")
        p.add("yoke_r", (2.5, 34, -0.5, 3.5, 36, 0.5), mat=verd, tag="verd")
        if lit:
            lantern(p, 35, 1.0, False, tag="l_")
        else:
            # the lamp that went out: the glass gone, the cage bent, soot where the wick was
            a = 2.5
            p.add("d_foot", (-3, 35, -3, 3, 36, 3), mat=bronze, tag="bronze")
            p.add("d_wick", (-0.8, 36, -0.8, 0.8, 38, 0.8), mat=soot, tag="soot")
            for i, (sx, sz) in enumerate(((-1, -1), (1, -1), (-1, 1))):
                p.add("d_bar%d" % i, (sx * a - 0.5, 36, sz * a - 0.5, sx * a + 0.5, 41, sz * a + 0.5), mat=bronze, tag="bronze")
            p.add("d_bar3", (a - 0.5, 36, a - 0.5, a + 0.5, 40, a + 0.5), mat=bronze, tag="bronze", rot=("x", 22.5, (a, 36, a)))
            p.add("d_cap", (-3, 41, -3, 3, 42, 3), mat=bronze, tag="bronze", rot=("z", 22.5, (-3, 41, 0)))

    @b.paint
    def _glass(P):
        if P.tag == "glass" and P.face.dir not in ("up", "down"):
            # lead between the panes, a brighter heart
            h, w = P.ramp.shape
            P.light += 0.18
            mid = np.abs(np.arange(w) - (w - 1) / 2.0) < 0.6
            P.light[:, mid] += 0.1
        if P.tag == "wick":
            P.light += 0.45
        if P.tag == "flute" and P.face.dir not in ("up", "down"):
            P.set(np.floor(P.x + P.z + 100) % 2 == 0, verd)
            P.light -= 0.04
        if P.tag == "stone":
            P.light += 0.04
    speckle(b, verd, 0.22, 3, tags=("bronze", "chain"), cell=1.0)
    speckle(b, bronze, 0.18, 5, tags=("verd",), cell=1.0)
    speckle(b, soot, 0.10, 7, tags=("stone",), cell=2.0)
    return b


# ================================================================================================ the Faded
def faded():
    """Someone who faded mid-gesture, a thousand years ago: a pale cast of light where they stood, coming apart
    towards the floor and at the hands. No face. They are not ghosts and do nothing; they are what is left."""
    b = _set("faded")
    pale, warm, hollow, wood = ramps(b, "#ece6d4", "#d9c58a", "#b9b29e", "#8a6a48", noise_=0.03)

    def body(part, ox=0.0, oz=0.0, legs="stand", arm_l="down", arm_r="down", k=1.0, lean=0.0, tag="f"):
        """A figure 30 px tall at k = 1 (1.9 blocks), feet at the origin plus (ox, oz), facing +z."""
        t = tag
        hip = 12 * k
        if legs == "stand":
            part.add(t + "leg_l", (ox + 0.2 * k, 0, oz - 1.6 * k, ox + 3.6 * k, hip, oz + 1.6 * k), mat=pale, tag="fade_low")
            part.add(t + "leg_r", (ox - 3.6 * k, 0, oz - 1.6 * k, ox - 0.2 * k, hip, oz + 1.6 * k), mat=pale, tag="fade_low")
        elif legs == "sit":
            hip = 8 * k
            part.add(t + "thigh_l", (ox + 0.2 * k, hip - 3 * k, oz - 1 * k, ox + 3.6 * k, hip, oz + 7 * k), mat=pale, tag="fade")
            part.add(t + "thigh_r", (ox - 3.6 * k, hip - 3 * k, oz - 1 * k, ox - 0.2 * k, hip, oz + 7 * k), mat=pale, tag="fade")
            part.add(t + "shin_l", (ox + 0.4 * k, 0, oz + 4.4 * k, ox + 3.4 * k, hip - 3 * k, oz + 7 * k), mat=pale, tag="fade_low")
            part.add(t + "shin_r", (ox - 3.4 * k, 0, oz + 4.4 * k, ox - 0.4 * k, hip - 3 * k, oz + 7 * k), mat=pale, tag="fade_low")
        elif legs == "kneel":
            hip = 7 * k
            part.add(t + "thigh_l", (ox + 0.2 * k, hip - 3 * k, oz - 1 * k, ox + 3.6 * k, hip, oz + 6 * k), mat=pale, tag="fade")
            part.add(t + "shin_l", (ox + 0.4 * k, 0, oz + 3.4 * k, ox + 3.4 * k, hip - 3 * k, oz + 6 * k), mat=pale, tag="fade_low")
            part.add(t + "thigh_r", (ox - 3.6 * k, 0, oz - 1.4 * k, ox - 0.2 * k, hip, oz + 1.8 * k), mat=pale, tag="fade")
            part.add(t + "shin_r", (ox - 3.4 * k, 0, oz - 7 * k, ox - 0.4 * k, 2.6 * k, oz - 1.4 * k), mat=pale, tag="fade_low")
        elif legs == "floor":
            hip = 3 * k
            part.add(t + "leg_l", (ox + 0.2 * k, 0, oz - 1 * k, ox + 3.6 * k, 3 * k, oz + 9 * k), mat=pale, tag="fade_low",
                     rot=("y", 22.5, (ox, 0, oz)))
            part.add(t + "leg_r", (ox - 3.6 * k, 0, oz - 1 * k, ox - 0.2 * k, 3 * k, oz + 9 * k), mat=pale, tag="fade_low",
                     rot=("y", -22.5, (ox, 0, oz)))
        rot = ("x", lean, (ox, hip, oz)) if lean else None
        part.add(t + "torso", (ox - 3.8 * k, hip, oz - 2 * k, ox + 3.8 * k, hip + 11 * k, oz + 2 * k), mat=pale, tag="fade", rot=rot)
        part.add(t + "head", (ox - 3 * k, hip + 11.4 * k, oz - 3 * k, ox + 3 * k, hip + 17.4 * k, oz + 3 * k), mat=pale, tag="head", rot=rot)
        sh = hip + 11 * k
        for side, state in ((1, arm_l), (-1, arm_r)):
            x0, x1 = (ox + 3.8 * k, ox + 6.6 * k) if side > 0 else (ox - 6.6 * k, ox - 3.8 * k)
            n = t + ("arm_l" if side > 0 else "arm_r")
            if state == "down":
                part.add(n, (x0, sh - 10 * k, oz - 1.4 * k, x1, sh, oz + 1.4 * k), mat=pale, tag="fade_hand", rot=rot)
            elif state == "forward":
                part.add(n, (x0, sh - 3 * k, oz - 1 * k, x1, sh, oz + 9 * k), mat=pale, tag="fade_hand_z", rot=rot)
            elif state == "up":
                part.add(n, (x0, sh - 2 * k, oz - 1.4 * k, x1, sh + 9 * k, oz + 1.4 * k), mat=pale, tag="fade_hand_up", rot=rot)
            elif state == "reach":
                part.add(n, (x0, sh - 2 * k, oz - 1.4 * k, x1, sh + 9 * k, oz + 1.4 * k), mat=pale, tag="fade_hand_up",
                         rot=("x", 22.5, (ox, sh - 1 * k, oz)))
            elif state == "hold":
                part.add(n + "a", (x0, sh - 6 * k, oz - 1.4 * k, x1, sh, oz + 1.4 * k), mat=pale, tag="fade", rot=rot)
                part.add(n + "b", (x0, sh - 6 * k, oz + 1.4 * k, x1, sh - 3.2 * k, oz + 7 * k), mat=pale, tag="fade_hand_z", rot=rot)
        return sh

    # standing, hands down: a guard at a post, someone in a doorway
    p = _prop(b, "stand")
    body(p)
    # standing, carrying something that is no longer there
    p = _prop(b, "carry")
    body(p, arm_l="hold", arm_r="hold")
    # the lamplighter: one arm up along his pole, the other on it lower down
    p = _prop(b, "reach")
    body(p, arm_l="reach", arm_r="hold")
    p.add("pole", (4.6, 4, 7.4, 5.6, 46, 8.4), mat=wood, tag="wood", rot=("x", -22.5, (5, 4, 8)))
    p.add("hook", (4.3, 44, 7.1, 5.9, 46.6, 8.7), mat=warm, tag="warm", rot=("x", -22.5, (5, 4, 8)))
    # the ringer: both hands up on a rope that goes on up into the dark
    p = _prop(b, "pull")
    body(p, arm_l="up", arm_r="up")
    p.add("rope", (-0.5, 14, 2.4, 0.5, 47, 3.4), mat=wood, tag="rope")
    # sitting (the stool is part of the cast): at a table, at a desk
    p = _prop(b, "sit")
    body(p, legs="sit", arm_l="forward", arm_r="forward")
    p.add("stool", (-4.5, 0, -3.5, 4.5, 5, 3), mat=wood, tag="wood")
    # sitting back, hands in the lap: someone who waited
    p = _prop(b, "wait")
    body(p, legs="sit", arm_l="hold", arm_r="hold", lean=0)
    p.add("stool", (-4.5, 0, -3.5, 4.5, 5, 3), mat=wood, tag="wood")
    # kneeling over something on the floor, both hands in it
    p = _prop(b, "kneel")
    body(p, legs="kneel", arm_l="forward", arm_r="forward", lean=22.5)
    # a child standing, and one sitting on the floor in the middle of a game
    p = _prop(b, "child")
    body(p, k=0.62, arm_l="down", arm_r="hold")
    p = _prop(b, "child_floor")
    body(p, legs="floor", k=0.62, arm_l="forward", arm_r="down")
    # two who held on to each other
    p = _prop(b, "pair")
    body(p, ox=-3.4, oz=-1.0, arm_l="hold", arm_r="down", tag="a_")
    body(p, ox=3.6, oz=3.2, k=0.94, arm_l="down", arm_r="hold", tag="b_")
    # a grown-up with a child by the hand
    p = _prop(b, "with_child")
    body(p, ox=-2.5, arm_l="down", arm_r="down", tag="a_")
    body(p, ox=6.2, oz=0.5, k=0.6, arm_l="down", arm_r="up", tag="b_")

    @b.paint
    def _cast(P):
        if P.tag in ("wood", "rope", "warm"):
            if P.tag == "rope":
                P.set(np.floor(P.y + 100) % 3 == 0, hollow)
            return
        n = noise(P, 11, 1.0)
        # a warm seam where the light gathers: shoulders, the crown of the head
        if P.face.dir == "up":
            P.set(n > 0.35, warm)
        if P.tag == "head" and P.face.dir == "south":
            h, w = P.ramp.shape
            yy, xx = np.mgrid[0:h, 0:w]
            oval = ((xx - (w - 1) / 2.0) ** 2 / max(1.0, (w * 0.34) ** 2) + (yy - (h - 1) / 2.0 - 0.3) ** 2 / max(1.0, (h * 0.36) ** 2)) < 1.0
            P.set(oval, hollow)
            P.light[oval] -= 0.10
        P.light += 0.16
    b.dissolve = True
    return b


def _dissolve(body):
    """After shading: the Faded come apart. Texels drop out towards the floor and at the hands, and a few
    everywhere, so the cast reads as light and not as a statue."""
    for part in body.parts:
        m = part.bone.matrix()
        ys = [c.box[4] for c in part.cuboids if c.tag.startswith("f") or c.tag == "head"]
        top = max(ys) if ys else 30.0
        for cub in part.cuboids:
            if cub.tag in ("wood", "rope", "warm"):
                continue
            ml = m @ cub.local()
            for d, face in cub.faces.items():
                X, Y, Z = face.points()
                pts = np.stack([X, Y, Z, np.ones_like(X)], axis=-1) @ ml.T
                y = pts[..., 1]
                n = forge.hash01(np.floor(pts[..., 0] * 1.0), np.floor(y), np.floor(pts[..., 2]), 23)
                drop = 0.07 + np.zeros_like(y)
                if cub.tag == "fade_low":
                    drop = 0.10 + 0.75 * np.clip(1.0 - y / max(1.0, top * 0.36), 0, 1)
                elif cub.tag == "fade_hand":
                    x0, y0, z0, x1, y1, z1 = cub.box
                    drop = 0.08 + 0.6 * np.clip(1.0 - (Y - y0) / max(1.0, (y1 - y0) * 0.6), 0, 1)
                elif cub.tag == "fade_hand_z":
                    x0, y0, z0, x1, y1, z1 = cub.box
                    drop = 0.08 + 0.6 * np.clip((Z - z0) / max(1.0, (z1 - z0)) - 0.35, 0, 1)
                elif cub.tag == "fade_hand_up":
                    x0, y0, z0, x1, y1, z1 = cub.box
                    drop = 0.08 + 0.6 * np.clip((Y - y0) / max(1.0, (y1 - y0)) - 0.4, 0, 1)
                gone = n < drop
                face.img[..., 3][gone] = 0
                face.img[..., 3][~gone] = 232


# ================================================================================================ what they left
def court():
    """What the Hofstadt was in the middle of: a trunk half packed, a table set for someone who did not come, a
    mould that was never broken open."""
    b = _set("court")
    oak, dark, iron, cloth, linen, red, blue, brass, paper, wax, bronze, sand, tin, bread, green = ramps(
        b, "#8a6238", "#4d3622", "#3a3d42", "#b7a078", "#e4dcc6", "#9a3b34", "#3d5a8c", "#c9a24a", "#e9dfc0", "#f1ead6",
        "#7a6a3c", "#c9b68a", "#9aa3a6", "#b88a4e", "#4f7a4a")

    # a travelling trunk, lid open, half packed: one per family
    t = _prop(b, "trunk_open")
    t.add("box", (-9, 0, -5, 9, 8, 5), mat=oak, tag="planks")
    t.add("band_l", (-7, 0, -5.4, -5, 8.2, 5.4), mat=iron, tag="iron")
    t.add("band_r", (5, 0, -5.4, 7, 8.2, 5.4), mat=iron, tag="iron")
    t.add("lid", (-9, 8, -6.5, 9, 18, -5), mat=oak, tag="planks")
    t.add("lid_in", (-8, 9, -5, 8, 17, -4.6), mat=red, tag="lining")
    t.add("linen", (-8, 8, -4, 1, 9.5, 4), mat=linen, tag="cloth")
    t.add("coat", (0, 8, -3, 8, 10.5, 2), mat=blue, tag="cloth")
    t.add("sleeve", (5, 6, 5, 8, 10, 6.5), mat=blue, tag="cloth")
    t.add("frame", (-6, 9.5, -1, -1, 10.2, 3), mat=brass, tag="brass")
    t.add("left_out", (-13, 0, 3, -10, 2.4, 8), mat=red, tag="cloth", rot=("y", 22.5, (-11.5, 0, 5.5)))
    t.add("shoe", (11, 0, 2, 13, 1.6, 6), mat=dark, tag="dark")
    # the same trunk shut and roped: this one was ready
    t = _prop(b, "trunk_shut")
    t.add("box", (-9, 0, -5, 9, 8, 5), mat=oak, tag="planks")
    t.add("lid", (-9.4, 8, -5.4, 9.4, 11, 5.4), mat=oak, tag="planks")
    t.add("band_l", (-7, 0, -5.6, -5, 11.2, 5.6), mat=iron, tag="iron")
    t.add("band_r", (5, 0, -5.6, 7, 11.2, 5.6), mat=iron, tag="iron")
    t.add("lock", (-1, 6, 5.4, 1, 9, 6), mat=brass, tag="brass")
    t.add("rope", (-0.6, 0, -5.8, 0.6, 11.4, 5.8), mat=cloth, tag="rope")
    t.add("bundle", (-6, 11, -3, 3, 15, 3), mat=linen, tag="cloth")
    # a table set for two; one place was used, the other never
    t = _prop(b, "table_set")
    t.add("top", (-9, 11, -7, 9, 12.5, 7), mat=oak, tag="planks")
    for i, (x, z) in enumerate(((-8, -6), (6.5, -6), (-8, 4.5), (6.5, 4.5))):
        t.add("leg%d" % i, (x, 0, z, x + 1.5, 11, z + 1.5), mat=dark, tag="dark")
    t.add("cloth", (-6, 12.5, -7.2, 6, 12.9, 7.2), mat=linen, tag="cloth")
    t.add("plate_a", (-4.5, 12.9, 1.5, -0.5, 13.4, 5.5), mat=tin, tag="tin")
    t.add("plate_b", (0.5, 12.9, -5.5, 4.5, 13.4, -1.5), mat=tin, tag="tin")
    t.add("bread", (1.2, 13.4, -4.8, 3.8, 14.8, -2.6), mat=bread, tag="bread")
    t.add("cup_a", (0.5, 12.9, 3, 2, 15, 4.5), mat=tin, tag="tin")
    t.add("cup_b", (-4, 12.9, -4, -1.6, 14.4, -2.5), mat=tin, tag="tin", rot=("y", 22.5, (-2.8, 12.9, -3.2)))
    t.add("candle", (-0.7, 12.9, -0.7, 0.7, 14.4, 0.7), mat=wax, tag="wax")
    t.add("wick", (-0.2, 14.4, -0.2, 0.2, 15, 0.2), mat=dark, tag="dark")
    t.add("chair_seat", (-4, 6, 9, 4, 7.2, 16), mat=oak, tag="planks", rot=("y", 22.5, (0, 6, 12.5)))
    t.add("chair_back", (-4, 7.2, 15, 4, 17, 16), mat=oak, tag="planks", rot=("y", 22.5, (0, 6, 12.5)))
    t.add("chair_leg_a", (-4, 0, 9, -3, 6, 10), mat=dark, tag="dark", rot=("y", 22.5, (0, 6, 12.5)))
    t.add("chair_leg_b", (3, 0, 9, 4, 6, 10), mat=dark, tag="dark", rot=("y", 22.5, (0, 6, 12.5)))
    t.add("chair_leg_c", (-4, 0, 15, -3, 6, 16), mat=dark, tag="dark", rot=("y", 22.5, (0, 6, 12.5)))
    t.add("chair_leg_d", (3, 0, 15, 4, 6, 16), mat=dark, tag="dark", rot=("y", 22.5, (0, 6, 12.5)))
    # a clerk's standing desk: a ledger open, the quill still in the well
    t = _prop(b, "desk")
    t.add("leg_l", (-7, 0, -3, -5.5, 16, 3), mat=dark, tag="dark")
    t.add("leg_r", (5.5, 0, -3, 7, 16, 3), mat=dark, tag="dark")
    t.add("rail", (-5.5, 4, -0.7, 5.5, 5.5, 0.7), mat=dark, tag="dark")
    t.add("top", (-8, 16, -5, 8, 17.5, 5), mat=oak, tag="planks", rot=("x", 22.5, (0, 16, 0)))
    t.add("ledger", (-5, 17.5, -3, 3, 18.3, 3), mat=paper, tag="paper", rot=("x", 22.5, (0, 16, 0)))
    t.add("spine", (-1.3, 17.5, -3, -0.7, 18.5, 3), mat=red, tag="lining", rot=("x", 22.5, (0, 16, 0)))
    t.add("well", (5, 16.4, -4.6, 7, 18.4, -2.6), mat=iron, tag="iron")
    t.add("quill", (5.7, 18.4, -3.9, 6.3, 23.4, -3.3), mat=linen, tag="cloth", rot=("z", -22.5, (6, 18.4, -3.6)))
    # the post's last sacks and the letters nobody could deliver
    t = _prop(b, "letters")
    t.add("sack_a", (-9, 0, -4, -1, 9, 4), mat=cloth, tag="sack")
    t.add("sack_a_top", (-7, 9, -2.5, -3, 11.5, 2.5), mat=cloth, tag="sack")
    t.add("tie", (-7.4, 8.4, -2.9, -2.6, 9.4, 2.9), mat=red, tag="lining")
    t.add("sack_b", (0, 0, -6, 9, 5, 1), mat=cloth, tag="sack", rot=("y", 22.5, (4.5, 0, -2.5)))
    for i, (x, y, z, r) in enumerate(((1, 0, 3, 0), (4, 0.5, 4, 22.5), (-3, 0, 6, -22.5), (6, 0, 7, 45), (2, 1, 5.5, -45), (-6, 0, 8, 22.5))):
        t.add("letter%d" % i, (x, y, z, x + 4, y + 0.5, z + 2.6), mat=paper, tag="letter", rot=("y", r, (x + 2, y, z + 1.3)))
    # mould VIII, bound in iron, in its bed of casting sand: never broken open
    t = _prop(b, "bell_mould")
    t.add("bed", (-11, 0, -11, 11, 2.5, 11), mat=sand, tag="sand")
    t.add("base", (-8, 2.5, -8, 8, 7, 8), mat=bronze, tag="loam")
    t.add("mid", (-7, 7, -7, 7, 15, 7), mat=bronze, tag="loam")
    t.add("top", (-5, 15, -5, 5, 20, 5), mat=bronze, tag="loam")
    t.add("sprue", (-1.5, 20, -1.5, 1.5, 23, 1.5), mat=bronze, tag="loam")
    t.add("hoop_a", (-8.4, 5, -8.4, 8.4, 6, 8.4), mat=iron, tag="iron")
    t.add("hoop_b", (-7.4, 12, -7.4, 7.4, 13, 7.4), mat=iron, tag="iron")
    t.add("hoop_c", (-5.4, 17, -5.4, 5.4, 18, 5.4), mat=iron, tag="iron")
    t.add("numeral", (-3, 8, 7, 3, 11, 7.3), mat=brass, tag="numeral", faces=("south",))
    t.add("ladle", (10, 2.5, -2, 12, 4, 9), mat=iron, tag="iron", rot=("y", 22.5, (11, 2.5, 3)))
    # a longcase clock, stopped
    t = _prop(b, "clock")
    t.add("foot", (-5, 0, -3.5, 5, 3, 3.5), mat=dark, tag="dark")
    t.add("case", (-4, 3, -3, 4, 22, 3), mat=oak, tag="planks")
    t.add("door", (-2.5, 6, 3, 2.5, 19, 3.4), mat=dark, tag="dark")
    t.add("pendulum", (-0.5, 8, 3.4, 0.5, 16, 3.8), mat=brass, tag="brass", rot=("z", 22.5, (0, 18, 3.6)))
    t.add("hood", (-5, 22, -3.5, 5, 31, 3.5), mat=oak, tag="planks")
    t.add("face", (-3.5, 23, 3.5, 3.5, 30, 3.9), mat=paper, tag="clockface", faces=("south",))
    t.add("crest", (-3, 31, -2, 3, 33, 2), mat=dark, tag="dark")
    t.add("finial", (-0.7, 33, -0.7, 0.7, 35, 0.7), mat=brass, tag="brass")
    # a school slate on its easel
    t = _prop(b, "slate")
    t.add("leg_l", (-6, 0, 0, -5, 22, 1), mat=oak, tag="planks", rot=("x", -22.5, (0, 0, 0)))
    t.add("leg_r", (5, 0, 0, 6, 22, 1), mat=oak, tag="planks", rot=("x", -22.5, (0, 0, 0)))
    t.add("leg_b", (-0.5, 0, -8, 0.5, 20, -7), mat=oak, tag="planks", rot=("x", 22.5, (0, 0, -7.5)))
    t.add("board", (-8, 9, 1, 8, 21, 2), mat=iron, tag="slate", rot=("x", -22.5, (0, 0, 0)))
    t.add("ledge", (-8, 8, 2, 8, 9, 4), mat=oak, tag="planks", rot=("x", -22.5, (0, 0, 0)))
    # the washing that never came off the line
    t = _prop(b, "washing")
    t.add("post_l", (-22, 0, -1, -20, 26, 1), mat=dark, tag="dark")
    t.add("post_r", (20, 0, -1, 22, 26, 1), mat=dark, tag="dark")
    t.add("line", (-20, 24, -0.3, 20, 24.6, 0.3), mat=cloth, tag="rope")
    t.add("shirt", (-16, 14, -0.4, -8, 24, 0.4), mat=linen, tag="cloth")
    t.add("sleeve_a", (-18, 19, -0.4, -16, 23, 0.4), mat=linen, tag="cloth")
    t.add("sleeve_b", (-8, 19, -0.4, -6, 23, 0.4), mat=linen, tag="cloth")
    t.add("sheet", (-3, 8, -0.4, 9, 24, 0.4), mat=blue, tag="cloth")
    t.add("sock_a", (12, 18, -0.4, 14, 24, 0.4), mat=red, tag="cloth")
    t.add("sock_b", (15, 19, -0.4, 17, 24, 0.4), mat=red, tag="cloth")
    t.add("basket", (-4, 0, 3, 5, 5, 10), mat=cloth, tag="sack")
    # the tavern's barrel table: two cups, both full
    t = _prop(b, "tavern_table")
    t.add("barrel", (-6, 0, -6, 6, 14, 6), mat=oak, tag="staves")
    t.add("hoop_a", (-6.4, 2, -6.4, 6.4, 3.5, 6.4), mat=iron, tag="iron")
    t.add("hoop_b", (-6.4, 10.5, -6.4, 6.4, 12, 6.4), mat=iron, tag="iron")
    t.add("top", (-8, 14, -8, 8, 15.2, 8), mat=dark, tag="planks")
    t.add("mug_a", (-5, 15.2, -1, -2, 19, 2), mat=tin, tag="tin")
    t.add("ale_a", (-4.6, 19, -0.6, -2.4, 19.3, 1.6), mat=bread, tag="bread")
    t.add("handle_a", (-6, 16, 0, -5, 18.4, 1), mat=tin, tag="tin")
    t.add("mug_b", (2, 15.2, -3, 5, 19, 0), mat=tin, tag="tin")
    t.add("ale_b", (2.4, 19, -2.6, 4.6, 19.3, -0.4), mat=bread, tag="bread")
    t.add("handle_b", (5, 16, -2, 6, 18.4, -1), mat=tin, tag="tin")
    t.add("coins", (-1, 15.2, 3.5, 2, 15.8, 6), mat=brass, tag="brass")
    # the baker's trough, the dough for the next morning still under its cloth
    t = _prop(b, "trough")
    t.add("leg_a", (-9, 0, -4, -7.5, 8, -2.5), mat=dark, tag="dark")
    t.add("leg_b", (7.5, 0, -4, 9, 8, -2.5), mat=dark, tag="dark")
    t.add("leg_c", (-9, 0, 2.5, -7.5, 8, 4), mat=dark, tag="dark")
    t.add("leg_d", (7.5, 0, 2.5, 9, 8, 4), mat=dark, tag="dark")
    t.add("tub", (-10, 8, -5, 10, 13, 5), mat=oak, tag="planks")
    t.add("dough", (-8.5, 13, -3.8, 8.5, 15.5, 3.8), mat=linen, tag="cloth")
    t.add("hump", (-5, 15.5, -2.5, 4, 16.8, 2.5), mat=linen, tag="cloth")
    t.add("peel", (11, 0, -1, 12.4, 26, 0.4), mat=oak, tag="planks", rot=("z", 22.5, (11.7, 0, 0)))
    t.add("blade", (9.4, 24, -3, 14, 25, 3), mat=oak, tag="planks", rot=("z", 22.5, (11.7, 0, 0)))
    # the stable's saddle rack: the halter still on its peg
    t = _prop(b, "tack")
    t.add("post_l", (-8, 0, -1, -6.5, 16, 1), mat=dark, tag="dark")
    t.add("post_r", (6.5, 0, -1, 8, 16, 1), mat=dark, tag="dark")
    t.add("beam", (-9, 16, -1.5, 9, 18, 1.5), mat=oak, tag="planks")
    t.add("saddle", (-5, 18, -4, 5, 20, 4), mat=red, tag="leather")
    t.add("pommel", (-2, 20, -4, 2, 22, -2), mat=red, tag="leather")
    t.add("flap_a", (-5, 12, 4, 5, 18, 4.6), mat=red, tag="leather")
    t.add("flap_b", (-5, 12, -4.6, 5, 18, -4), mat=red, tag="leather")
    t.add("halter", (9, 8, -0.5, 10, 17, 0.5), mat=cloth, tag="rope")
    t.add("halter_loop", (9, 6, -2, 10, 8, 2), mat=cloth, tag="rope")
    t.add("bucket", (-14, 0, 3, -9, 6, 8), mat=oak, tag="staves")
    t.add("bucket_rim", (-14.3, 5, 2.7, -8.7, 6, 8.3), mat=iron, tag="iron")
    # the gardener's can and trowel, by a seed tray somebody kept watering anyway
    t = _prop(b, "garden")
    t.add("tray", (-9, 0, -5, 3, 3, 5), mat=oak, tag="planks")
    t.add("soil", (-8, 3, -4, 2, 3.6, 4), mat=dark, tag="soil")
    for i, (x, z) in enumerate(((-6, -2), (-3, 1), (0, -1), (-5, 3), (-1, 3))):
        t.add("sprout%d" % i, (x, 3.6, z, x + 1, 6 + (i % 2), z + 1), mat=green, tag="green")
    t.add("can", (5, 0, -3, 11, 8, 3), mat=tin, tag="tin")
    t.add("spout", (11, 4, -0.7, 16, 5.4, 0.7), mat=tin, tag="tin", rot=("z", 22.5, (11, 4.7, 0)))
    t.add("handle", (7, 8, -0.6, 9, 11, 0.6), mat=tin, tag="tin")
    t.add("handle_t", (5.5, 10.4, -0.6, 10.5, 11.4, 0.6), mat=tin, tag="tin")
    t.add("trowel", (4, 0, 6, 5.4, 0.8, 12), mat=iron, tag="iron", rot=("y", -22.5, (4.7, 0, 9)))

    @b.paint
    def _detail(P):
        if P.tag == "clockface" and P.face.dir == "south":
            h, w = P.ramp.shape
            yy, xx = np.mgrid[0:h, 0:w]
            cx, cy = (w - 1) / 2.0, (h - 1) / 2.0
            r = np.sqrt((xx - cx) ** 2 + (yy - cy) ** 2)
            P.set((r > min(w, h) / 2.0 - 1.1) & (r < min(w, h) / 2.0 + 0.2), dark)
            P.set((np.abs(xx - cx) < 0.6) & (yy <= cy) & (yy > 1), iron)                 # the long hand, straight up
            P.set((np.abs(yy - cy) < 0.6) & (xx >= cx) & (xx < w - 2), iron)             # the short one at three
        if P.tag == "slate" and P.face.dir in ("south",):
            h, w = P.ramp.shape
            yy, xx = np.mgrid[0:h, 0:w]
            for i in range(3):                                                           # three chalk rows, the third breaks off
                row = (yy == 2 + i * 3) & (xx > 1) & (xx < (w - 2 if i < 2 else w // 2))
                P.set(row & (np.floor(xx) % 4 != 0), linen)
        if P.tag == "numeral":
            h, w = P.ramp.shape
            yy, xx = np.mgrid[0:h, 0:w]
            P.set((xx == 0) | (xx == 2) | (xx == 4) | (xx == 5) | ((yy == h - 1) & (xx <= 2)), brass)   # V I I I, more or less
            P.set(~((xx == 0) | (xx == 2) | (xx == 4) | (xx == 5) | ((yy == h - 1) & (xx <= 2))), bronze)
        if P.tag == "letter" and P.face.dir == "up":
            h, w = P.ramp.shape
            yy, xx = np.mgrid[0:h, 0:w]
            P.set((np.abs(xx - (w - 1) / 2.0) < 0.8) & (np.abs(yy - (h - 1) / 2.0) < 0.8), red)   # the seal
        if P.tag == "staves" and P.face.dir not in ("up", "down"):
            P.set(np.floor(P.x + P.z + 100.5) % 3 == 0, dark)
        if P.tag == "sack":
            P.set(noise(P, 3, 1.0) > 0.8, linen)
        if P.tag == "soil":
            P.set(noise(P, 4, 1.0) > 0.7, oak)
        if P.tag == "leather" and P.face.dir == "up":
            P.light += 0.08
    planks(b, ("planks",), dark, along="x", every=5)
    speckle(b, dark, 0.10, 9, tags=("iron",), cell=1.0)
    speckle(b, linen, 0.06, 2, tags=("cloth",), cell=1.0)
    return b


def keepsakes():
    """Small things somebody loved, drawn at twice the density: they are looked at from close by."""
    b = _set("keepsakes", ppb=32)
    wood, dark, red, gold, cloth, hair, chalk, blue, straw = ramps(
        b, "#b08a58", "#5a4028", "#b0443c", "#e2c35a", "#e8dcc2", "#6a4a2c", "#f2efe6", "#5a78b0", "#d8be72")

    # Her Majesty the Hen (by order of Princess Elin): a pull-along hen on wheels, a paper crown, half painted
    h = _prop(b, "toy_hen")
    h.add("board", (-5, 2, -8, 5, 3.5, 8), mat=wood, tag="wood")
    for i, (x, z) in enumerate(((-6, -6), (5, -6), (-6, 4), (5, 4))):
        h.add("wheel%d" % i, (x, 0, z, x + 1, 4, z + 4), mat=dark, tag="dark")
    h.add("body", (-4, 3.5, -6, 4, 11, 5), mat=cloth, tag="hen")
    h.add("tail", (-2.5, 9, -9, 2.5, 15, -6), mat=cloth, tag="hen", rot=("x", -22.5, (0, 9, -6)))
    h.add("neck", (-2.5, 9, 3, 2.5, 15, 7), mat=cloth, tag="hen")
    h.add("head", (-2.5, 14, 4, 2.5, 19, 9), mat=cloth, tag="hen")
    h.add("beak", (-1, 15, 9, 1, 17, 11), mat=gold, tag="gold")
    h.add("comb", (-0.6, 19, 5, 0.6, 20.4, 8), mat=red, tag="red")
    h.add("wattle", (-0.6, 13, 8.4, 0.6, 15, 9.6), mat=red, tag="red")
    h.add("crown", (-3, 19, 4, 3, 21.5, 9.4), mat=gold, tag="crown", inflate=0.3)
    h.add("string", (-0.3, 2.6, 8, 0.3, 3.2, 20), mat=cloth, tag="string")
    # a rag doll, sat up against nothing
    d = _prop(b, "doll")
    d.add("skirt", (-5, 0, -4, 5, 6, 4), mat=blue, tag="dress")
    d.add("leg_l", (1, 0, 3, 3.6, 2.4, 11), mat=cloth, tag="rag")
    d.add("leg_r", (-3.6, 0, 3, -1, 2.4, 11), mat=cloth, tag="rag")
    d.add("body", (-3.5, 6, -2.5, 3.5, 13, 2.5), mat=blue, tag="dress")
    d.add("arm_l", (3.5, 5, -1.2, 6, 12.4, 1.2), mat=cloth, tag="rag", rot=("z", 22.5, (3.5, 12.4, 0)))
    d.add("arm_r", (-6, 5, -1.2, -3.5, 12.4, 1.2), mat=cloth, tag="rag", rot=("z", -22.5, (-3.5, 12.4, 0)))
    d.add("head", (-4, 13, -3.6, 4, 20.5, 3.6), mat=cloth, tag="face")
    d.add("hair", (-4.4, 16.5, -4, 4.4, 21.2, 1), mat=hair, tag="hair")
    d.add("plait_l", (4, 9, -2, 5.6, 17, 0), mat=hair, tag="hair")
    d.add("plait_r", (-5.6, 9, -2, -4, 17, 0), mat=hair, tag="hair")
    # a game on the ground in chalk: sixteen squares, a pebble on the third
    c = _prop(b, "chalk_game")
    c.add("sheet", (-22, 0.1, -22, 22, 0.2, 22), mat=chalk, tag="chalk", faces=("up",))
    c.add("pebble", (-3, 0, -13, 0, 1.6, -10.4), mat=dark, tag="dark")
    c.add("stub", (9, 0, 12, 13, 1, 13.2), mat=chalk, tag="stub", rot=("y", 22.5, (11, 0, 12.6)))
    # a paper lantern a child made, for somebody afraid of the dark
    n = _prop(b, "night_light")
    n.add("foot", (-4, 0, -4, 4, 1.5, 4), mat=wood, tag="wood")
    n.add("shade", (-3.5, 1.5, -3.5, 3.5, 12, 3.5), mat=straw, tag="shade")
    n.add("cap", (-4, 12, -4, 4, 13.2, 4), mat=wood, tag="wood")
    n.add("loop", (-1.5, 13.2, -0.4, 1.5, 16, 0.4), mat=dark, tag="dark")

    @b.paint
    def _k(P):
        if P.tag == "hen":
            # half painted: the front in colour, the back still bare cloth with pencil lines
            P.set((P.z > 0.5) & (noise(P, 6, 2.0) > 0.25), red)
            P.set((P.z > 0.5) & (noise(P, 8, 1.0) > 0.86), gold)
        if P.tag == "crown" and P.face.dir not in ("up", "down"):
            h, w = P.ramp.shape
            yy, xx = np.mgrid[0:h, 0:w]
            P.face.img[..., 3][(yy < 2) & (xx % 3 == 1)] = 0
        if P.tag == "face" and P.face.dir == "south":
            h, w = P.ramp.shape
            P.face.px(2, h - 4, (60, 44, 34))
            P.face.px(w - 3, h - 4, (60, 44, 34))
            P.face.px(w // 2 - 1, h - 2, (170, 70, 60))
            P.face.px(w // 2, h - 2, (170, 70, 60))
        if P.tag == "chalk":
            h, w = P.ramp.shape
            yy, xx = np.mgrid[0:h, 0:w]
            line = (xx % 11 == 0) | (yy % 11 == 0)
            keep = line & (noise(P, 3, 1.0) > 0.18)
            P.face.img[..., 3] = 0
            P.face.locked[...] = True
            P.face.img[keep] = (236, 232, 222, 255)
        if P.tag == "shade":
            P.light += 0.2
            P.set(np.floor(P.y) % 4 == 0, wood)
        if P.tag == "dress":
            P.set(noise(P, 5, 1.0) > 0.82, cloth)
    return b


# ================================================================================================ the Borderlands
def patrol():
    """What the lost patrol left inside the wall. The same eight scenes as before (a cart, a shield, a camp, a
    tally, a skull, a forge, the banner, a blade), sculpted instead of put together from scaled vanilla blocks."""
    b = _set("patrol")
    wood, dark, iron, rust, red, cloth, bone, stone, moss, ash, hide = ramps(
        b, "#7a5a3a", "#3f2e20", "#6f7478", "#9a5a34", "#8a2f2a", "#b9a77e", "#d9d2bc", "#7d7b76", "#5f7446", "#2a2623", "#6b4a30")

    # a supply cart, down on one corner: the axle broke
    c = _prop(b, "cart")
    c.add("bed", (-9, 5, -13, 9, 7, 13), mat=wood, tag="planks", rot=("z", -22.5, (9, 5, 0)))
    c.add("side_l", (8, 7, -13, 9, 12, 13), mat=wood, tag="planks", rot=("z", -22.5, (9, 5, 0)))
    c.add("side_r", (-9, 7, -13, -8, 12, 13), mat=wood, tag="planks", rot=("z", -22.5, (9, 5, 0)))
    c.add("tail", (-9, 7, -13, 9, 12, -12), mat=wood, tag="planks", rot=("z", -22.5, (9, 5, 0)))
    c.add("axle", (-12, 3.4, -1, 6, 5, 1), mat=dark, tag="dark", rot=("z", -22.5, (9, 5, 0)))
    c.add("wheel_up", (10, 0, -5, 11.6, 10, 5), mat=dark, tag="wheel")
    c.add("wheel_off", (-21, 0, 2, -11, 1.6, 12), mat=dark, tag="wheel_flat", rot=("y", 22.5, (-16, 0, 7)))
    c.add("shaft_l", (4, 4, 13, 5.4, 5.4, 24), mat=wood, tag="planks", rot=("x", 22.5, (4.7, 4.7, 13)))
    c.add("shaft_r", (-5.4, 2, 13, -4, 3.4, 24), mat=wood, tag="planks", rot=("x", 22.5, (-4.7, 2.7, 13)))
    c.add("sack", (-2, 6, -9, 5, 11, -3), mat=cloth, tag="sack", rot=("z", -22.5, (9, 5, 0)))
    c.add("keg", (-12, 0, -9, -6, 6, -3), mat=wood, tag="staves")
    c.add("keg_hoop", (-12.3, 2, -9.3, -5.7, 3.4, -2.7), mat=iron, tag="iron")
    # a shield split down the middle, and what did it stuck in the stone behind
    s = _prop(b, "shield")
    s.add("rock", (-7, 0, -7, 6, 6, 1), mat=stone, tag="stone")
    s.add("rock2", (-3, 6, -6, 4, 9, -1), mat=stone, tag="stone")
    s.add("half_l", (0.6, 0, 1, 7, 14, 2.2), mat=red, tag="shield", rot=("z", -22.5, (0.6, 0, 1.6)))
    s.add("rim_l", (6.4, 0, 0.8, 7.4, 14, 2.4), mat=iron, tag="iron", rot=("z", -22.5, (0.6, 0, 1.6)))
    s.add("half_r", (-10, 0, 4, -2, 1.2, 13), mat=red, tag="shield_flat", rot=("y", 22.5, (-6, 0, 8.5)))
    s.add("boss", (-7.4, 1.2, 7, -4.6, 2.2, 10), mat=iron, tag="iron", rot=("y", 22.5, (-6, 0, 8.5)))
    s.add("blade", (3, 6, -4, 4, 20, -2.6), mat=iron, tag="blade", rot=("z", 22.5, (3.5, 6, -3.3)))
    s.add("guard", (0.6, 19, -4.4, 6.4, 20.4, -2.2), mat=rust, tag="rust", rot=("z", 22.5, (3.5, 6, -3.3)))
    s.add("grip", (3, 20.4, -4, 4, 25, -2.6), mat=hide, tag="hide", rot=("z", 22.5, (3.5, 6, -3.3)))
    # three bedrolls round a cold fire; one was never unrolled
    k = _prop(b, "camp")
    for i, (x, z, w, d) in enumerate(((-3, -4, 6, 2), (-3, 2, 6, 2), (-4, -2, 2, 4), (2, -2, 2, 4))):
        k.add("ring%d" % i, (x, 0, z, x + w, 1.6, z + d), mat=stone, tag="stone")
    k.add("ashes", (-2, 0, -2, 2, 0.8, 2), mat=ash, tag="ash")
    k.add("log_a", (-2.4, 0.8, -0.6, 2.4, 2, 0.6), mat=dark, tag="char", rot=("y", 22.5, (0, 0.8, 0)))
    k.add("log_b", (-0.6, 0.8, -2.4, 0.6, 2, 2.4), mat=dark, tag="char", rot=("y", 22.5, (0, 0.8, 0)))
    k.add("roll_a", (9, 0, -10, 15, 1.4, 8), mat=red, tag="blanket", rot=("y", 22.5, (12, 0, -1)))
    k.add("pillow_a", (9.6, 1.4, 4, 14.4, 2.6, 7.4), mat=cloth, tag="sack", rot=("y", 22.5, (12, 0, -1)))
    k.add("roll_b", (-16, 0, -8, -10, 1.4, 10), mat=red, tag="blanket", rot=("y", -22.5, (-13, 0, 1)))
    k.add("pillow_b", (-15.4, 1.4, 6, -10.6, 2.6, 9.4), mat=cloth, tag="sack", rot=("y", -22.5, (-13, 0, 1)))
    k.add("roll_c", (-4, 0, -18, 4, 5, -13), mat=red, tag="blanket_roll")
    k.add("strap", (-1, 0, -18.3, 1, 5.3, -12.7), mat=hide, tag="hide")
    k.add("pot", (4, 0, 5, 9, 4, 10), mat=iron, tag="iron")
    k.add("pot_rim", (3.6, 4, 4.6, 9.4, 4.8, 10.4), mat=iron, tag="iron")
    # a plank with nine tally marks; the tenth is only a scratch
    t = _prop(b, "tally")
    t.add("stake", (-1, 0, -3, 1, 14, -1.4), mat=dark, tag="dark", rot=("x", 22.5, (0, 0, -2.2)))
    t.add("plank", (-8, 4, -1, 8, 22, 0.6), mat=wood, tag="tally", rot=("x", -22.5, (0, 4, 0)))
    t.add("stone_a", (-9, 0, 1, -4, 3, 5), mat=stone, tag="stone")
    t.add("stone_b", (3, 0, 0, 9, 4, 5), mat=stone, tag="stone")
    t.add("knife", (9, 0, 5, 10, 0.8, 11), mat=iron, tag="blade", rot=("y", 22.5, (9.5, 0, 8)))
    # a skull on a spear, turned to face the wall
    k2 = _prop(b, "skull")
    k2.add("cairn_a", (-5, 0, -5, 5, 3, 5), mat=stone, tag="stone")
    k2.add("cairn_b", (-3, 3, -3, 3, 5.5, 3), mat=stone, tag="stone")
    k2.add("spear", (-0.7, 5.5, -0.7, 0.7, 34, 0.7), mat=dark, tag="dark")
    k2.add("head", (-3.4, 33, -3.4, 3.4, 39.4, 3.6), mat=bone, tag="skullface")
    k2.add("jaw", (-2.6, 31, -1, 2.6, 33, 3.4), mat=bone, tag="bone")
    k2.add("rag", (-0.4, 22, 0.7, 0.4, 31, 4), mat=red, tag="rag")
    k2.add("point", (-0.5, 39.4, -0.5, 0.5, 42, 0.5), mat=iron, tag="blade")
    # a field forge, half built: they meant to hold out
    f = _prop(b, "forge")
    f.add("hearth", (-10, 0, -7, 4, 8, 7), mat=stone, tag="stone")
    f.add("hearth_back", (-10, 8, -7, -4, 14, 7), mat=stone, tag="stone")
    f.add("coals", (-3.6, 8, -5, 2.8, 9, 5), mat=ash, tag="ash")
    f.add("grate", (-4, 8.6, -5.6, 3.4, 9.4, 5.6), mat=iron, tag="grate", faces=("up",))
    f.add("anvil_block", (8, 0, -3, 14, 6, 3), mat=dark, tag="dark")
    f.add("anvil", (7, 6, -2, 15, 9, 2), mat=iron, tag="iron")
    f.add("horn", (15, 7, -1, 18, 8.6, 1), mat=iron, tag="iron")
    f.add("tongs", (4.6, 0, 8, 5.6, 0.9, 17), mat=rust, tag="rust", rot=("y", 22.5, (5, 0, 12)))
    f.add("bar_stock", (9, 0, 5, 16, 1, 6.2), mat=rust, tag="rust", rot=("y", -22.5, (12, 0, 5.6)))
    f.add("stones", (-16, 0, -4, -11, 3, 2), mat=stone, tag="stone")
    # the patrol's banner, trodden into the ground, its pole snapped
    n = _prop(b, "banner")
    n.add("stump", (-1, 0, -1, 1, 9, 1), mat=dark, tag="dark", rot=("z", 22.5, (0, 0, 0)))
    n.add("pole", (2, 0, -1, 28, 1.6, 0.6), mat=dark, tag="dark", rot=("y", 22.5, (2, 0, 0)))
    n.add("cloth", (4, 0.1, 2, 20, 0.6, 14), mat=red, tag="banner", rot=("y", 22.5, (2, 0, 0)))
    n.add("fold", (8, 0.6, 5, 15, 1.6, 9), mat=red, tag="banner_fold", rot=("y", 22.5, (2, 0, 0)))
    n.add("boot", (10, 0.6, 10, 13, 1.0, 13.6), mat=ash, tag="ash", rot=("y", 22.5, (2, 0, 0)))
    # a broken blade with the gate's crest, set in a cairn: as far as any of them came
    bl = _prop(b, "blade")
    bl.add("cairn_a", (-7, 0, -6, 7, 4, 6), mat=stone, tag="stone")
    bl.add("cairn_b", (-4, 4, -4, 5, 7, 4), mat=stone, tag="stone")
    bl.add("cairn_c", (-2, 7, -2, 2, 9, 2), mat=stone, tag="stone")
    bl.add("blade", (-1, 9, -0.5, 1, 19, 0.5), mat=iron, tag="blade")
    bl.add("break", (-1, 19, -0.5, 0.2, 20.6, 0.5), mat=iron, tag="blade")
    bl.add("guard", (-4, 20.6, -0.9, 4, 22, 0.9), mat=rust, tag="crest")
    bl.add("grip", (-0.8, 22, -0.8, 0.8, 27, 0.8), mat=hide, tag="hide")
    bl.add("pommel", (-1.2, 27, -1.2, 1.2, 29, 1.2), mat=rust, tag="rust")
    bl.add("tip", (8, 0, 3, 9.6, 0.8, 11), mat=iron, tag="blade", rot=("y", 22.5, (8.8, 0, 7)))
    bl.add("helm", (-12, 0, 2, -7, 4.6, 7), mat=iron, tag="iron")
    bl.add("helm_crest", (-10, 4.6, 2, -9, 6, 7), mat=red, tag="rag")

    @b.paint
    def _p(P):
        if P.tag == "tally" and P.face.dir == "south":
            h, w = P.ramp.shape
            yy, xx = np.mgrid[0:h, 0:w]
            marks = np.zeros_like(P.ramp, dtype=bool)
            for i in range(9):
                col, row = 2 + (i % 5) * 2 + (i // 5), 3 + (i // 5) * 7
                marks |= (xx == min(w - 1, col + (i // 5) * 1)) & (yy >= row) & (yy < row + 5)
            marks |= (xx == min(w - 2, 11)) & (yy >= 10) & (yy < 12)                     # the tenth: a scratch
            P.set(marks, bone)
        if P.tag == "skullface" and P.face.dir == "south":
            h, w = P.ramp.shape
            for (u, v) in ((1, 2), (2, 2), (1, 3), (2, 3), (w - 3, 2), (w - 2, 2), (w - 3, 3), (w - 2, 3)):
                P.face.px(u, v, (26, 22, 20))
            P.face.px(w // 2, 4, (26, 22, 20))
            P.face.px(w // 2 - 1, 4, (26, 22, 20))
        if P.tag in ("banner", "shield_flat") and P.face.dir == "up" or P.tag == "shield" and P.face.dir in ("south", "north"):
            h, w = P.ramp.shape
            yy, xx = np.mgrid[0:h, 0:w]
            cx, cy = (w - 1) / 2.0, (h - 1) / 2.0
            gate = (np.abs(xx - cx) < w * 0.22) & (np.abs(yy - cy) < h * 0.3) & ~((np.abs(xx - cx) < w * 0.09) & (yy > cy - h * 0.12))
            P.set(gate, cloth)                                                          # the gate's crest, pale on red
            if P.tag == "banner":
                P.set(noise(P, 9, 2.0) > 0.72, ash)                                      # trodden in
        if P.tag in ("wheel", "wheel_flat"):
            flat = P.tag == "wheel_flat"
            if (P.face.dir == "up") if flat else (P.face.dir in ("east", "west")):
                h, w = P.ramp.shape
                yy, xx = np.mgrid[0:h, 0:w]
                cx, cy = (w - 1) / 2.0, (h - 1) / 2.0
                r = np.sqrt((xx - cx) ** 2 + (yy - cy) ** 2)
                rim = (r > min(w, h) / 2.0 - 1.6)
                spokes = (np.abs(xx - cx) < 0.7) | (np.abs(yy - cy) < 0.7) | (r < 1.6)
                hole = ~(rim | spokes) | (r > min(w, h) / 2.0 + 0.2)
                P.face.img[..., 3][hole] = 0
                P.face.locked[hole] = True
                P.set(rim & (r > min(w, h) / 2.0 - 0.8), iron)
        if P.tag == "staves" and P.face.dir not in ("up", "down"):
            P.set(np.floor(P.x + P.z + 100.5) % 3 == 0, dark)
        if P.tag == "blanket" and P.face.dir == "up":
            P.set(np.floor(P.z + 100) % 6 == 0, cloth)
        if P.tag == "blanket_roll" and P.face.dir in ("east", "west"):
            h, w = P.ramp.shape
            yy, xx = np.mgrid[0:h, 0:w]
            P.set(((xx + yy) % 3 == 0), cloth)
        if P.tag == "grate":
            h, w = P.ramp.shape
            yy, xx = np.mgrid[0:h, 0:w]
            P.face.img[..., 3][(xx % 2 == 1)] = 0
            P.face.locked[(xx % 2 == 1)] = True
        if P.tag == "crest" and P.face.dir in ("south", "north"):
            h, w = P.ramp.shape
            P.face.px(w // 2, 0, (201, 162, 74))
            P.face.px(w // 2 - 1, 0, (201, 162, 74))
        if P.tag == "char":
            P.set(noise(P, 2, 1.0) > 0.7, ash)
    planks(b, ("planks",), dark, along="x", every=4)
    speckle(b, moss, 0.16, 4, tags=("stone",), cell=1.0)
    speckle(b, rust, 0.30, 6, tags=("iron", "blade"), cell=1.0)
    speckle(b, dark, 0.08, 8, tags=("sack",), cell=1.0)
    return b


def road():
    """What is left of the King's Road through the Borderlands: the way the court took to the quay, and what the
    Council did to it in the Year of Silence. The same lamps as beyond the Veil, the same chain, a name cut out."""
    b = _set("road")
    stone, dark_s, moss, bronze, verd, gilt, iron, rust, wood, dark, wax, red, bone, soot = ramps(
        b, "#8d8a82", "#5c5a56", "#5f7446", "#2c3a33", "#4f8f7c", "#c9a24a", "#6f7478", "#9a5a34", "#7a5a3a", "#3f2e20",
        "#d8ccb0", "#8a2f2a", "#d9d2bc", "#16191a")

    # a milestone of the King's Road: the sun crest left alone, the name under it cut out with a chisel
    m = _prop(b, "milestone")
    m.add("foot", (-6, 0, -4, 6, 3, 4), mat=dark_s, tag="stone")
    m.add("stone", (-5, 3, -3, 5, 22, 3), mat=stone, tag="mile")
    m.add("cap", (-4, 22, -3, 4, 24, 3), mat=stone, tag="stone")
    m.add("chips", (-9, 0, 4, -5, 1.4, 8), mat=stone, tag="stone", rot=("y", 22.5, (-7, 0, 6)))
    m.add("chip2", (5, 0, 5, 8, 1, 7), mat=stone, tag="stone")
    # the head of a statue, a crown on it, the face taken off with care
    h = _prop(b, "statue_head")
    h.add("neck", (-5, 0, -9, 5, 6, -1), mat=stone, tag="stone", rot=("x", 22.5, (0, 0, -5)))
    h.add("head", (-8, 2, -6, 8, 18, 9), mat=stone, tag="statue", rot=("z", 22.5, (0, 2, 0)))
    h.add("crown", (-8.6, 15, -6.6, 8.6, 21, 9.6), mat=gilt, tag="crown", rot=("z", 22.5, (0, 2, 0)))
    h.add("rubble_a", (9, 0, 2, 15, 3, 8), mat=dark_s, tag="stone")
    h.add("rubble_b", (-16, 0, -2, -11, 2, 3), mat=dark_s, tag="stone")
    h.add("nose", (11, 0, 10, 13.6, 1.6, 13), mat=stone, tag="stone", rot=("y", 22.5, (12, 0, 11.5)))
    # a link of mooring chain, big as a cart, half in the ground
    c = _prop(b, "chain_link")
    c.add("side_a", (-11, 0, -2, -7, 18, 2), mat=bronze, tag="chain", rot=("z", -22.5, (-9, 0, 0)))
    c.add("side_b", (5, 0, -2, 9, 12, 2), mat=bronze, tag="chain", rot=("z", -22.5, (-9, 0, 0)))
    c.add("top", (-11, 14, -2, 9, 18, 2), mat=bronze, tag="chain", rot=("z", -22.5, (-9, 0, 0)))
    c.add("next", (4, 0, -8, 8, 5, 6), mat=bronze, tag="chain", rot=("y", 22.5, (6, 0, -1)))
    c.add("earth", (-13, 0, -6, 14, 1.4, 7), mat=dark, tag="earth")
    # a roadside shrine: a small bell with no clapper, candle ends, nothing written
    s = _prop(b, "shrine")
    s.add("base", (-6, 0, -5, 6, 4, 5), mat=dark_s, tag="stone")
    s.add("post_l", (-5, 4, -1.5, -3, 20, 1.5), mat=stone, tag="stone")
    s.add("post_r", (3, 4, -1.5, 5, 20, 1.5), mat=stone, tag="stone")
    s.add("roof", (-7, 20, -4, 7, 22, 4), mat=dark_s, tag="stone")
    s.add("ridge", (-5, 22, -2.5, 5, 24, 2.5), mat=dark_s, tag="stone")
    s.add("yoke", (-3, 18, -0.6, 3, 19.2, 0.6), mat=wood, tag="wood")
    s.add("bell_top", (-1.5, 15.5, -1.5, 1.5, 18, 1.5), mat=bronze, tag="bell")
    s.add("bell", (-2.5, 11, -2.5, 2.5, 15.5, 2.5), mat=bronze, tag="bell")
    s.add("bell_lip", (-3, 10, -3, 3, 11, 3), mat=verd, tag="bell")
    for i, (x, z, hh) in enumerate(((-4, 3, 2.4), (-1.5, 3.6, 1.4), (2, 3, 3), (4, 3.4, 1))):
        s.add("candle%d" % i, (x, 4, z, x + 1.2, 4 + hh, z + 1.2), mat=wax, tag="wax")
    # a soldier's grave by the road: a cairn, a helmet with the sun on it, a shield face down
    g = _prop(b, "grave")
    g.add("cairn_a", (-8, 0, -11, 8, 4, 11), mat=stone, tag="stone")
    g.add("cairn_b", (-6, 4, -9, 6, 7, 8), mat=stone, tag="stone")
    g.add("cairn_c", (-3, 7, -6, 3, 9, 4), mat=dark_s, tag="stone")
    g.add("marker", (-1, 7, -11, 1, 22, -9.4), mat=wood, tag="wood")
    g.add("cross", (-4, 16, -11, 4, 17.6, -9.4), mat=wood, tag="wood")
    g.add("helm", (-3, 20, -12.4, 3, 25.4, -7), mat=gilt, tag="helm")
    g.add("plume", (-0.6, 25.4, -12, 0.6, 28, -8), mat=red, tag="red")
    g.add("shield", (9, 0, -5, 17, 1.4, 5), mat=gilt, tag="sunshield", rot=("y", 22.5, (13, 0, 0)))
    # a crate nailed shut, the Council's seal on every side
    k = _prop(b, "sealed_crate")
    k.add("crate", (-8, 0, -8, 8, 14, 8), mat=wood, tag="planks")
    k.add("brace_a", (-8.5, 0, -8.5, -6.5, 14.4, 8.5), mat=dark, tag="dark")
    k.add("brace_b", (6.5, 0, -8.5, 8.5, 14.4, 8.5), mat=dark, tag="dark")
    k.add("seal", (-3, 4, 8, 3, 10, 8.5), mat=red, tag="seal", faces=("south",))
    k.add("seal_top", (-3, 14, -3, 3, 14.5, 3), mat=red, tag="seal", faces=("up",))
    k.add("small", (10, 0, -3, 18, 7, 5), mat=wood, tag="planks", rot=("y", 22.5, (14, 0, 1)))
    k.add("small_seal", (12, 7, -1, 16, 7.4, 3), mat=red, tag="seal", faces=("up",), rot=("y", 22.5, (14, 0, 1)))
    # the toll bar of the old road, lifted for good, and its lamp, of the make they have beyond the Veil
    t = _prop(b, "toll_bar")
    t.add("post", (-2, 0, -2, 2, 20, 2), mat=dark, tag="dark")
    t.add("weight", (-9, 12, -2, -3, 18, 2), mat=dark_s, tag="stone")
    t.add("bar", (-9, 15, -1, 4, 17, 1), mat=wood, tag="bar")
    t.add("bar_up", (3, 15, -1, 24, 17, 1), mat=wood, tag="bar", rot=("z", 45, (3, 16, 0)))
    t.add("rest", (20, 0, -1.5, 22, 12, 1.5), mat=dark, tag="dark")
    t.add("rest_fork", (19, 12, -1.5, 23, 13, 1.5), mat=dark, tag="dark")
    # a dead lamp of the King's make, fallen, its glass gone
    d = _prop(b, "lamp_fallen")
    d.add("plinth", (-4, 0, -4, 4, 3, 4), mat=stone, tag="stone")
    d.add("stub", (-1.5, 3, -1.5, 1.5, 8, 1.5), mat=bronze, tag="flute")
    d.add("shaft", (2, 0, -1.2, 30, 2.4, 1.2), mat=bronze, tag="flute", rot=("y", 22.5, (2, 0, 0)))
    d.add("collar", (10, -0.2, -1.6, 11.6, 2.8, 1.6), mat=gilt, tag="gilt", rot=("y", 22.5, (2, 0, 0)))
    d.add("cage_foot", (30, 0, -3, 31, 6, 3), mat=bronze, tag="bronze", rot=("y", 22.5, (2, 0, 0)))
    d.add("cage_a", (31, 0, -3, 37, 1, -2), mat=bronze, tag="bronze", rot=("y", 22.5, (2, 0, 0)))
    d.add("cage_b", (31, 0, 2, 37, 1, 3), mat=bronze, tag="bronze", rot=("y", 22.5, (2, 0, 0)))
    d.add("cage_c", (31, 5, -3, 37, 6, -2), mat=bronze, tag="bronze", rot=("y", 22.5, (2, 0, 0)))
    d.add("cage_cap", (37, 0, -3, 38, 6, 3), mat=verd, tag="verd", rot=("y", 22.5, (2, 0, 0)))
    d.add("soot", (31.5, 1, -1, 34, 3, 1), mat=soot, tag="soot", rot=("y", 22.5, (2, 0, 0)))

    @b.paint
    def _r(P):
        if P.tag == "mile" and P.face.dir == "south":
            h, w = P.ramp.shape
            yy, xx = np.mgrid[0:h, 0:w]
            cx = (w - 1) / 2.0
            r = np.sqrt((xx - cx) ** 2 + (yy - 5.0) ** 2)
            P.set((r < 2.2), gilt)                                                       # the sun
            ray = ((np.abs(xx - cx) < 0.6) | (np.abs(yy - 5.0) < 0.6)) & (r >= 2.2) & (r < 4.4)
            P.set(ray, gilt)
            cut = (yy >= 10) & (yy <= 14) & (xx >= 1) & (xx < w - 1)
            P.set(cut, dark_s)                                                           # where the name was
            P.light[cut] -= 0.12
            P.set(cut & (noise(P, 5, 1.0) > 0.6), stone)
            P.set((yy >= 16) & (yy <= 17) & (xx >= 2) & (xx < w - 2) & (xx % 2 == 0), dark_s)   # a number of miles, left alone
        if P.tag == "statue" and P.face.dir == "south":
            h, w = P.ramp.shape
            yy, xx = np.mgrid[0:h, 0:w]
            face = (xx >= 3) & (xx < w - 3) & (yy >= 4) & (yy < h - 2)
            P.set(face, dark_s)
            P.light[face] -= 0.14
            P.set(face & ((xx + yy) % 3 == 0), stone)                                    # the chisel's rows
        if P.tag == "crown" and P.face.dir not in ("up", "down"):
            h, w = P.ramp.shape
            yy, xx = np.mgrid[0:h, 0:w]
            gone = (yy < 2) & (xx % 4 >= 2)
            P.face.img[..., 3][gone] = 0
            P.face.locked[gone] = True
        if P.tag in ("seal",):
            h, w = P.ramp.shape
            yy, xx = np.mgrid[0:h, 0:w]
            cx, cy = (w - 1) / 2.0, (h - 1) / 2.0
            r = np.sqrt((xx - cx) ** 2 + (yy - cy) ** 2)
            out = r > min(w, h) / 2.0
            P.face.img[..., 3][out] = 0
            P.face.locked[out] = True
            P.set((r < 1.2), wax)
        if P.tag in ("sunshield",) and P.face.dir == "up" or P.tag == "helm" and P.face.dir == "south":
            h, w = P.ramp.shape
            yy, xx = np.mgrid[0:h, 0:w]
            cx, cy = (w - 1) / 2.0, (h - 1) / 2.0
            r = np.sqrt((xx - cx) ** 2 + (yy - cy) ** 2)
            P.set(r < 1.6, red)
        if P.tag == "bar":
            P.set(np.floor((P.x + P.y) / 3.0 + 100) % 2 == 0, red)
        if P.tag == "flute" and P.face.dir not in ("up", "down"):
            P.set(np.floor(P.x + P.z + P.y + 100) % 2 == 0, verd)
        if P.tag == "earth":
            P.set(noise(P, 4, 1.0) > 0.6, moss)
        if P.tag == "bell":
            P.set(noise(P, 6, 1.0) > 0.55, verd)
    planks(b, ("planks",), dark, along="x", every=4)
    speckle(b, moss, 0.2, 4, tags=("stone", "mile", "statue"), cell=1.0)
    speckle(b, verd, 0.3, 3, tags=("chain", "bronze"), cell=1.0)
    speckle(b, rust, 0.2, 7, tags=("chain",), cell=2.0)
    return b


def all_sets():
    import gateforge
    return [lamps(), faded(), court(), keepsakes(), patrol(), road()] + gateforge.all_gates()


# ------------------------------------------------------------------------------------------------ export
def _bounds(part):
    lo = np.array([1e9] * 3)
    hi = -lo
    for c in part.cuboids:
        m = c.local()
        for corner in forge.corners(c):
            v = (m @ np.array([corner[0], corner[1], corner[2], 1.0]))[:3]
            lo = np.minimum(lo, v)
            hi = np.maximum(hi, v)
    return lo, hi


def _shade(body):
    forge.shade(body)
    if getattr(body, "dissolve", False):
        _dissolve(body)


def write():
    codes = {}
    if os.path.exists(CODES):
        with open(CODES, encoding="utf-8") as f:
            codes = json.load(f)

    def code_for(key):
        if key not in codes:
            codes[key] = max(list(codes.values()) + [FIRST_CODE - 1]) + 1
        return codes[key]

    catalog = {"version": 1, "material": MATERIAL.upper(), "props": {}}
    rows = []
    seen = set()
    os.makedirs(TEXTURES, exist_ok=True)
    r = petexport._r
    for body in all_sets():
        _shade(body)
        atlas, size = forge.pack(body)
        ref = REF + body.id
        Image.fromarray(atlas, "RGBA").save(os.path.join(TEXTURES, body.id + ".png"), optimize=True)
        folder = os.path.join(MODELS, body.id)
        os.makedirs(folder, exist_ok=True)
        ppb = float(body.ppb)
        for part in body.parts:
            model, shift = petexport.model_json(body, part, size, ref)
            with open(os.path.join(folder, part.name + ".json"), "w", encoding="utf-8", newline="\n") as f:
                json.dump(model, f, separators=(",", ":"))
            seen.add((body.id, part.name + ".json"))
            key = "%s/%s" % (body.id, part.name)
            code = code_for(key)
            rows.append([code, "%s/%s" % (ref, part.name)])
            lo, hi = _bounds(part)
            entry = {"cmd": code, "s": r(16.0 / ppb),
                     "lo": [r(v / ppb) for v in lo], "hi": [r(v / ppb) for v in hi]}
            if any(abs(v) > 1e-9 for v in shift):
                entry["o"] = [r(shift[0] / ppb), r(shift[1] / ppb), r(shift[2] / ppb)]
            catalog["props"][key] = entry
        print("%-10s %2d props, atlas %4d" % (body.id, len(body.parts), size))
    with open(CODES, "w", encoding="utf-8", newline="\n") as f:
        json.dump(codes, f, indent=1, sort_keys=True)
        f.write("\n")
    with open(CATALOG, "w", encoding="utf-8", newline="\n") as f:
        json.dump(catalog, f, separators=(",", ":"))
        f.write("\n")
    with open(bossforge.ICONS, encoding="utf-8") as f:
        registry = json.load(f)
    registry[MATERIAL] = sorted(rows)
    with open(bossforge.ICONS, "w", encoding="utf-8", newline="\n") as f:
        json.dump(registry, f, indent=2, sort_keys=True)
        f.write("\n")
    for sid in os.listdir(MODELS):
        folder = os.path.join(MODELS, sid)
        if not os.path.isdir(folder):
            continue
        for name in os.listdir(folder):
            if (sid, name) not in seen:
                os.remove(os.path.join(folder, name))
        if not os.listdir(folder):
            os.rmdir(folder)
    print("%d props on %s from %d" % (len(rows), MATERIAL, FIRST_CODE))


def preview(out, only=()):
    os.makedirs(out, exist_ok=True)
    for body in all_sets():
        if only and body.id not in only:
            continue
        _shade(body)
        tiles = []
        px = 3 if body.ppb >= 32 else 5
        for part in body.parts:
            one = Boss(body.id, ppb=body.ppb)
            one.bones, one.ramps = body.bones, body.ramps
            one.parts = [part]
            for (yaw, pitch) in ((-30, 20), (140, 14)):
                tiles.append(render.render(one, yaw=yaw, pitch=pitch, px=px, bg=(40, 44, 56, 255)))
        cols = 6
        tw = max(t.width for t in tiles) + 8
        th = max(t.height for t in tiles) + 8
        rows_ = (len(tiles) + cols - 1) // cols
        sheet = Image.new("RGBA", (cols * tw + 8, rows_ * th + 8), (40, 44, 56, 255))
        for i, t in enumerate(tiles):
            sheet.alpha_composite(t, (8 + (i % cols) * tw, 8 + (i // cols) * th + th - 8 - t.height))
        path = os.path.join(out, "story_%s.png" % body.id)
        sheet.save(path)
        print(path, sheet.size)


if __name__ == "__main__":
    mode = sys.argv[1] if len(sys.argv) > 1 else "preview"
    if mode == "preview":
        preview(sys.argv[2], set(sys.argv[3:]))
    elif mode == "write":
        write()
    else:
        raise SystemExit(__doc__)
