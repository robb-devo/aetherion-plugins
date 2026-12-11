"""The Lullbreaker: a six-chambered spirit revolver-carbine, the one gun of the network, as models in the hand.

    python3 gun.py preview <dir>     side sheets and what the player sees in the first person (hip, aim, reload)
    python3 gun.py write             models, atlases and the CustomModelData rows on its material

Robb: "ne art revolver ... im fantasy style ... wenn man nich zielt, is es ne art pump gun. wenn man zielt, ne art
jagd gewehr". So it has both barrels: a short fat scatter barrel with a brass bell below, a long rifled barrel
above it, one fat cylinder of six lit chambers feeding both, a pump round the lower barrel and a brass sight tube
on the top strap.

Unlike the boss weapons (weapons.py: upright, the game's sword pose) a gun is built lying: the barrels run along
+z, its top is +y, and every pose is written here. Four models on one material (GUN_MATERIAL):

    lullbreaker        held at the hip, also the picture in a slot and what others see in the hand
    lullbreaker_aim    the same gun, the sight tube open, held so that the eye looks straight through the tube
    lullbreaker_open   the cylinder swung out to the left, held up for the reload
    lullbreaker_shell  one spent casing (thrown out as an item display when the cylinder is emptied)

The plugin swaps the number on the held item (de.aetherion.items.gun.GunLook has the same numbers); the game
answers a changed item with its own lower-and-raise, which is the raise to the eye and the drop for the reload.

The first person, as the game draws it (ItemInHandRenderer and ItemTransform of 1.21.1): a model point q, in
texels from the model's middle, lands in view space (x right, y up, the eye looks down -z, blocks) at
(0.56, -0.52, -0.72) + translation / 16 + scale * R(rotation) q / 16, and the hand is always drawn with a field of
view of 70 degrees whatever the player's is. That is why the sight tube can be put on the crosshair exactly.
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw

import bossforge
from bossforge import Boss, noise, speckle, edge, glow, forge, render, petexport
from forge import hx, ramp

PACK = bossforge.PACK
MODELS = os.path.join(PACK, "models", "item", "weapon")
TEXTURES = os.path.join(PACK, "textures", "item", "weapon")

GUN_MATERIAL = "echo_shard"
# id -> CustomModelData. Below 9100 like every weapon (bossforge.EMPTY_CODE), after the Exile's ten (9008-9017).
GUNS = {
    "lullbreaker": 9018,
    "lullbreaker_aim": 9019,
    "lullbreaker_open": 9020,
    "lullbreaker_shell": 9021,
}

# What the plugin needs to know of the model, written beside it (GunLook reads nothing; GunModelTest compares).
HAND = (0.56, -0.52, -0.72)      # where the game puts a first-person item's middle, blocks in view space
TUBE_AXIS_Y = 7.3                # the sight tube's axis above the cylinder's
TUBE_INNER = 1.7                 # half of its clear opening
TUBE_Z = (0.5, 7.0)
MUZZLE = (0.0, 2.6, 35.6)        # the rifled barrel's mouth
BELL = (0.0, -1.7, 30.0)         # the scatter barrel's mouth
GRIP = (0.0, -8.0, -5.6)         # the middle of the grip, where a fist closes


def ramps(b, *cols, noise_=0.03):
    return [b.ramp(ramp(c, noise=noise_)) for c in cols]


def _both_x(part, name, box, **kw):
    """A cuboid on the +x cheek and its mirror image on the -x cheek."""
    x0, y0, z0, x1, y1, z1 = box
    part.add(name + "_l", box, **kw)
    kw2 = dict(kw)
    if kw2.get("rot"):
        axis, deg, o = kw2["rot"]
        kw2["rot"] = (axis, deg if axis == "x" else -deg, (-o[0], o[1], o[2]))
    part.add(name + "_r", (-x1, y0, z0, -x0, y1, z1), **kw2)


def _prism(part, name, cx, cy, z0, z1, apothem, mat, tag):
    """A solid octagonal prism along z: four slabs through its axis, two of them turned 45 degrees. Each slab ends
    a hair short of the last one, so the four end faces never lie in one plane (they would flicker)."""
    h = apothem * math.tan(math.radians(22.5))
    part.add(name + "_a", (cx - apothem, cy - h, z0, cx + apothem, cy + h, z1), mat=mat, tag=tag)
    part.add(name + "_b", (cx - h, cy - apothem, z0 + 0.04, cx + h, cy + apothem, z1 - 0.04), mat=mat, tag=tag)
    part.add(name + "_c", (cx - apothem, cy - h, z0 + 0.08, cx + apothem, cy + h, z1 - 0.08), mat=mat, tag=tag,
             rot=("z", 45, (cx, cy, 0)))
    part.add(name + "_d", (cx - apothem, cy - h, z0 + 0.12, cx + apothem, cy + h, z1 - 0.12), mat=mat, tag=tag,
             rot=("z", -45, (cx, cy, 0)))


def _tube(part, name, cy, z0, z1, outer, inner, mat, tag):
    """A square tube along z one can look through: four walls round a clear opening."""
    part.add(name + "_top", (-outer, cy + inner, z0, outer, cy + outer, z1), mat=mat, tag=tag)
    part.add(name + "_bottom", (-outer, cy - outer, z0, outer, cy - inner, z1), mat=mat, tag=tag)
    part.add(name + "_left", (inner, cy - inner, z0, outer, cy + inner, z1), mat=mat, tag=tag)
    part.add(name + "_right", (-outer, cy - inner, z0, -inner, cy + inner, z1), mat=mat, tag=tag)


# ================================================================================================ the gun
def gun(sid="lullbreaker", mode="hip"):
    """``mode``: "hip" (the whole gun, lenses in the tube), "aim" (the tube open to look through) or "open" (the
    cylinder swung out on its crane)."""
    b = Boss(sid, ppb=16)
    root = b.bone("root", None, (0, 0, 0))
    w = b.part("weapon", root)
    (steel, steel_d, steel_l, brass, brass_d, brass_l, walnut, walnut_d, teal, teal_d, soot) = ramps(
        b, "#4a4f5c", "#2b2e37", "#8b93a3", "#c9973a", "#8a6424", "#f2d27c", "#6a4530", "#432a1c", "#5fe0d8",
        "#1f8f8c", "#14151a")

    # ---- frame: the shield behind the cylinder, straps above and below it, the block the barrels leave from
    w.add("shield", (-2.9, -3.0, -2.0, 2.9, 3.3, 0.0), mat=steel, tag="frame")
    w.add("shield_rim", (-2.3, -3.6, -1.6, 2.3, 3.6, -0.2), mat=steel_d, tag="frame")
    w.add("hump", (-1.5, -3.0, -4.2, 1.5, 2.4, -2.0), mat=steel, tag="frame")
    w.add("strap_top", (-1.3, 3.5, -2.0, 1.3, 4.5, 9.5), mat=steel, tag="frame")
    w.add("strap_bottom", (-1.3, -4.5, -2.0, 1.3, -3.5, 9.5), mat=steel, tag="frame")
    w.add("block", (-2.5, -4.5, 7.0, 2.5, 4.5, 9.5), mat=steel, tag="frame")
    _both_x(w, "block_plate", (2.5, -2.6, 7.4, 2.9, 2.6, 9.1), mat=brass, tag="plate")
    _both_x(w, "shield_boss", (2.9, -1.2, -1.6, 3.3, 1.2, -0.4), mat=brass, tag="plate")

    # ---- the cylinder: six chambers, lit where a round sits
    if mode == "open":
        cx, cy = 5.0, -2.4
        w.add("crane", (0.6, -3.9, 0.6, 5.0, -2.9, 1.8), mat=steel_l, tag="steel")
        w.add("crane_pin", (-0.5, -0.5, 0.2, 0.5, 0.5, 6.8), mat=steel_d, tag="steel")
        w.add("ejector", (cx - 0.5, cy - 0.5, -1.6, cx + 0.5, cy + 0.5, 0.0), mat=brass_l, tag="plate")
    else:
        cx, cy = 0.0, 0.0
    _prism(w, "cyl", cx, cy, 0.0, 7.0, 3.3, steel_l, "cyl")
    w.add("cyl_band", (cx - 1.42, cy - 3.42, 3.0, cx + 1.42, cy + 3.42, 4.0), mat=brass, tag="cylband")
    w.add("cyl_band_x", (cx - 3.42, cy - 1.42, 3.0, cx + 3.42, cy + 1.42, 4.0), mat=brass, tag="cylband")

    # ---- hammer and grip
    hammer = ("x", -22.5, (0, 3.3, -1.5))
    w.add("hammer", (-0.7, 3.3, -3.2, 0.7, 5.9, -1.6), mat=steel_l, tag="steel", rot=hammer)
    w.add("hammer_spur", (-0.9, 5.1, -5.0, 0.9, 5.9, -3.2), mat=steel_l, tag="steel", rot=hammer)
    lean = ("x", 22.5, (0, -2.5, -3.0))
    w.add("grip", (-1.9, -13.5, -6.2, 1.9, -2.5, -1.8), mat=walnut, tag="grip", rot=lean)
    w.add("grip_flare", (-2.15, -13.5, -6.6, 2.15, -11.2, -1.6), mat=walnut, tag="grip", rot=lean)
    w.add("grip_spine", (-1.2, -13.5, -6.7, 1.2, -3.0, -6.2), mat=steel_d, tag="frame", rot=lean)
    w.add("butt", (-2.2, -14.6, -6.9, 2.2, -13.5, -1.5), mat=brass, tag="plate", rot=lean)
    w.add("lanyard", (-0.5, -15.6, -4.7, 0.5, -14.6, -3.7), mat=brass_d, tag="plate", rot=lean)
    _both_x(w, "medal", (1.9, -8.6, -5.1, 2.3, -6.4, -2.9), mat=brass_l, tag="medal", rot=lean)
    _both_x(w, "medal_eye", (2.3, -8.0, -4.5, 2.6, -7.0, -3.5), mat=teal, tag="lit", rot=lean)
    w.add("guard_front", (-0.5, -7.6, 4.6, 0.5, -4.5, 5.4), mat=brass, tag="plate")
    w.add("guard_bottom", (-0.5, -7.6, -1.4, 0.5, -6.9, 5.4), mat=brass, tag="plate")
    w.add("trigger", (-0.35, -6.5, 1.5, 0.35, -4.5, 2.3), mat=steel_l, tag="steel")

    # ---- the barrels: rifled above (a square and the same square turned: eight flats), the scatter barrel below
    w.add("rifle", (-1.3, 1.3, 9.5, 1.3, 3.9, 33.0), mat=steel, tag="rifle")
    w.add("rifle_flats", (-1.3, 1.3, 9.6, 1.3, 3.9, 32.9), mat=steel_d, tag="rifle", rot=("z", 45, (0, 2.6, 0)))
    w.add("brake", (-1.7, 0.9, 33.0, 1.7, 4.3, 35.6), mat=brass, tag="brake")
    w.add("brake_ring", (-1.9, 0.7, 34.5, 1.9, 4.5, 35.2), mat=brass_l, tag="plate")
    w.add("sight_post", (-0.4, 4.3, 33.6, 0.4, 5.0, 34.6), mat=steel_d, tag="steel")
    w.add("sight_bead", (-0.4, 5.0, 33.6, 0.4, 5.7, 34.6), mat=teal, tag="lit")
    w.add("rib", (-0.6, 0.3, 9.5, 0.6, 1.3, 27.0), mat=steel_d, tag="frame")
    w.add("scatter", (-1.9, -3.7, 9.5, 1.9, 0.3, 27.0), mat=steel, tag="scatter")
    w.add("bell", (-2.4, -4.2, 27.0, 2.4, 0.8, 29.0), mat=brass, tag="bell")
    w.add("bell_lip", (-2.8, -4.6, 29.0, 2.8, 1.2, 30.0), mat=brass_l, tag="bell")
    w.add("band", (-2.2, -4.0, 22.2, 2.2, 4.2, 23.4), mat=brass, tag="plate")
    w.add("band_rear", (-2.2, -4.0, 10.0, 2.2, 4.2, 11.0), mat=brass_d, tag="plate")
    w.add("pump_rod", (-0.5, -4.6, 9.5, 0.5, -3.7, 25.0), mat=steel_l, tag="steel")
    w.add("pump", (-2.6, -5.4, 12.2, 2.6, -0.9, 19.8), mat=walnut, tag="pump")
    w.add("pump_cap_a", (-2.8, -5.6, 11.6, 2.8, -0.7, 12.2), mat=brass_d, tag="plate")
    w.add("pump_cap_b", (-2.8, -5.6, 19.8, 2.8, -0.7, 20.4), mat=brass_d, tag="plate")

    # ---- the sight tube on the top strap
    z0, z1 = TUBE_Z
    for i, z in enumerate((1.4, 4.9)):
        w.add("mount%d" % i, (-0.8, 4.5, z, 0.8, TUBE_AXIS_Y - 2.3, z + 1.4), mat=steel_d, tag="frame")
    _tube(w, "tube", TUBE_AXIS_Y, z0, z1, 2.3, TUBE_INNER, steel_d, "tube")
    _tube(w, "eyepiece", TUBE_AXIS_Y, z0 - 0.7, z0 + 0.4, 2.5, TUBE_INNER, brass_d, "tubering")
    _tube(w, "objective", TUBE_AXIS_Y, z1 - 0.4, z1 + 0.7, 2.6, TUBE_INNER, brass, "tubering")
    _tube(w, "tube_band", TUBE_AXIS_Y, 3.3, 4.3, 2.45, TUBE_INNER + 0.05, brass_d, "tubering")
    w.add("knob", (-0.7, TUBE_AXIS_Y + 2.45, 3.2, 0.7, TUBE_AXIS_Y + 3.2, 4.4), mat=brass, tag="plate")
    if mode != "aim":
        for name, z in (("lens_rear", z0 - 0.4), ("lens_front", z1 + 0.0)):
            w.add(name, (-TUBE_INNER, TUBE_AXIS_Y - TUBE_INNER, z, TUBE_INNER, TUBE_AXIS_Y + TUBE_INNER, z + 0.4),
                  mat=teal, tag="lens")

    # ---------------------------------------------------------------------------------------- paint
    speckle(b, steel_d, 0.07, 5, tags=("frame", "scatter", "rifle"), base=steel)
    speckle(b, brass_d, 0.08, 9, tags=("plate", "bell", "brake"), base=brass)
    edge(b, steel_l, ("frame",), rows=1, where="top")
    edge(b, brass_l, ("plate",), rows=1, where="top")

    @b.paint
    def _grain(P):                                   # walnut: long grain, a checkered panel on the grip's cheeks
        if P.tag not in ("grip", "pump"):
            return
        along = P.z if P.tag == "pump" else P.y
        across = P.y if P.tag == "pump" else P.z
        P.set((noise(P, 3, 1.0) < 0.10) | ((np.floor(across + 40.0) % 3 == 0) & (noise(P, 4, 3.0) < 0.45)), walnut_d)
        if P.tag == "pump":
            P.set(np.floor(P.z) % 2 == 0, walnut_d)           # the grooves a hand pumps by
            P.light[np.floor(P.z) % 2 == 1] += 0.06
        elif P.face.dir in ("east", "west"):
            j, i = np.indices(P.ramp.shape)
            panel = (j >= 3) & (j <= P.ramp.shape[0] - 3) & (i >= 1) & (i <= P.ramp.shape[1] - 2)
            P.set(panel, walnut)
            P.set(panel & ((i + j) % 2 == 0), walnut_d)

    @b.paint
    def _chambers(P):
        if P.tag != "cyl":
            return
        dx, dy = P.x - cx, P.y - cy
        if P.face.dir in ("north", "south"):               # the ends: six chambers round the pin
            r = np.sqrt(dx * dx + dy * dy)
            ang = np.degrees(np.arctan2(dy, dx)) % 60.0
            hole = (np.abs(r - 2.05) < 0.75) & (np.abs(ang - 30.0) < 17.0)
            P.set(hole, soot if mode == "open" else teal)
            if mode != "open":
                P.light[hole] += 0.35
            P.set(r < 0.7, steel_d)
            return
        # the flanks: a lit flute down the middle of every flat, dark where the band crosses it
        t = -P.n[1] * dx + P.n[0] * dy
        flute = (np.abs(t) < 0.55) & (P.z > 0.9) & (P.z < 6.1)
        P.set(flute, soot if mode == "open" else teal)
        if mode != "open":
            P.light[flute] += 0.35
        P.set((np.abs(t) > 0.55) & (np.abs(t) < 1.1) & (P.z > 0.9) & (P.z < 6.1), steel)

    @b.paint
    def _spirit(P):                                   # the vein of light the shot runs down, on the rifled barrel
        if P.tag == "rifle" and P.cub.name == "rifle" and P.face.dir in ("east", "west", "up"):
            line = (np.abs(P.y - 2.6) < 0.5) if P.face.dir != "up" else (np.abs(P.x) < 0.5)
            dash = (np.floor(P.z) % 5 != 4) & (P.z > 12.0) & (P.z < 32.0)
            m = line & dash
            P.set(m, teal_d)
            P.light[m] += 0.3
            P.set(line & dash & (np.floor(P.z) % 5 == 2), teal)

    @b.paint
    def _mouths(P):                                   # the bores, and the dark inside of the sight tube
        if P.face.dir == "south" and P.tag in ("bell", "brake"):
            mx, my = (BELL[0], BELL[1]) if P.tag == "bell" else (MUZZLE[0], MUZZLE[1])
            reach = 1.9 if P.tag == "bell" else 0.9
            P.set(np.hypot(P.x - mx, P.y - my) < reach, soot)
        if P.tag == "brake" and P.face.dir in ("east", "west", "up"):
            P.set((np.floor(P.z * 2.0) % 2 == 1) & (np.abs((P.y - 2.6) if P.face.dir != "up" else P.x) < 0.9), soot)
        if P.tag in ("tube", "tubering"):
            inside = (P.n[1] * (TUBE_AXIS_Y - P.y) + P.n[0] * (0.0 - P.x)) > 0.5      # the face looks at the axis
            if np.any(inside):
                P.set(np.ones(P.ramp.shape, dtype=bool), soot)
                P.light -= 0.08

    @b.paint
    def _engraving(P):                                # a sleeping eye on both cheeks of the frame block's plate
        if P.tag == "plate" and P.cub.name.startswith("block_plate") and P.face.dir in ("east", "west"):
            j, i = np.indices(P.ramp.shape)
            h, wd = P.ramp.shape
            P.set((j == h // 2 - 1) | (j == h // 2 + 1), brass_d)
            eye = (j == h // 2) & (i == wd // 2)
            P.set(eye, teal)
            P.light[eye] += 0.35

    glow(b, ("lit", "lens"), 0.35)
    for name in ("lens_rear", "lens_front"):                # a glint across each lens
        try:
            lens = w.get(name)
        except KeyError:
            continue
        for d in ("north", "south"):
            if d in lens.faces:
                f = lens.face(d)
                f.px(0, 0, hx("#e8fffb"))
                f.px(1, 0, hx("#bff6ef"))
                f.px(0, 1, hx("#bff6ef"))
    return b


def shell():
    """One spent casing: brass, its mouth dark, the last of the spirit still in it."""
    b = Boss("lullbreaker_shell", ppb=16)
    root = b.bone("root", None, (0, 0, 0))
    w = b.part("weapon", root)
    brass, brass_d, brass_l, soot, teal = ramps(b, "#c9973a", "#8a6424", "#f2d27c", "#14151a", "#5fe0d8")
    w.add("case", (-1.0, -1.0, -2.2, 1.0, 1.0, 2.2), mat=brass, tag="case")
    w.add("rim", (-1.3, -1.3, -2.8, 1.3, 1.3, -2.2), mat=brass_l, tag="rim")
    w.add("neck", (-0.8, -0.8, 2.2, 0.8, 0.8, 2.8), mat=brass_d, tag="neck")
    w.add("ember", (-0.5, -0.5, 2.8, 0.5, 0.5, 3.0), mat=teal, tag="lit")

    @b.paint
    def _paint(P):
        if P.tag == "neck" and P.face.dir == "south":
            P.set(np.ones(P.ramp.shape, dtype=bool), soot)
        if P.tag == "case":
            P.set(np.floor(P.z + 2.2) == 0, brass_d)

    glow(b, ("lit",), 0.4)
    return b


# ------------------------------------------------------------------------------------------------ poses
def rot(axis, deg):
    c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    if axis == "x":
        return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])
    if axis == "y":
        return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def turns(*steps):
    """Turns about the fixed axes of the frame the model is shown in, the first one given done first."""
    m = np.eye(3)
    for axis, deg in steps:
        m = rot(axis, deg) @ m
    return m


def euler(m):
    """A turn as the display block's rotation: the angles of Rx.Ry.Rz (what the game builds from the three)."""
    sb = max(-1.0, min(1.0, float(m[0][2])))
    b = math.asin(sb)
    if abs(sb) > 0.99999:
        return [round(math.degrees(math.atan2(m[2][1], m[1][1])), 2), round(math.degrees(b), 2), 0.0]
    a = math.atan2(-m[1][2], m[2][2])
    c = math.atan2(-m[0][1], m[0][0])
    return [round(math.degrees(v), 2) for v in (a, b, c)]


def pose(m, scale, shift, anchor, target):
    """The display entry that turns the model by ``m``, shows it ``scale`` large and puts the gun's point
    ``anchor`` (texels, as built) on ``target`` (texels in the frame the model is shown in)."""
    q = np.array(anchor, dtype=float) - np.array(shift, dtype=float)
    at = np.array(target, dtype=float) - scale * (m @ q)
    return {"rotation": euler(m), "translation": [round(float(v), 2) for v in at], "scale": [round(scale, 3)] * 3}


def view(point):
    """A point of the first-person view (blocks: x right, y up, -z ahead of the eye) as a display target."""
    return [(point[i] - HAND[i]) * 16.0 for i in range(3)]


# The third person. The game puts a held item's middle on the fist; the item's +y looks ahead of the arm, its +z up
# the arm, its +x to the player's right. An arm that holds something hangs 18 degrees forward, so the barrel is
# turned back down by most of that: the gun is carried nearly level.
THIRD = turns(("x", -90), ("y", 180), ("x", -13))


# Where a fist closes on a held item, in that frame: the grip of the game's own sword pose (item/handheld).
FIST = np.array([0.0, 4.0, 0.5]) + rot("x", 0) @ rot("y", -90) @ rot("z", 55) @ (0.85 * np.array([-4.5, -4.5, 0.0]))


def displays(mode, shift):
    """Every pose of one model."""
    back = ("y", 180)                                 # the barrels run along the model's +z; the eye looks down -z
    tube = (0.0, TUBE_AXIS_Y, TUBE_Z[0])
    if mode == "aim":
        # straight down the tube: its axis on the crosshair, its eyepiece a third of a block from the eye
        first = pose(turns(back), 0.50, shift, tube, view((0.0, 0.0, -0.30)))
    elif mode == "open":
        # held up and rolled over, the open cylinder to the eye
        first = pose(turns(back, ("z", 30), ("x", 30), ("y", 24)), 0.44, shift, GRIP, view((0.40, -0.52, -0.66)))
    else:
        # at the hip: low on the right, the barrels a little in toward the crosshair, canted
        first = pose(turns(back, ("z", 7), ("x", 4), ("y", 6)), 0.45, shift, GRIP, view((0.36, -0.44, -0.52)))
    out = {"firstperson_righthand": first,
           "thirdperson_righthand": pose(THIRD, 0.36, shift, GRIP, FIST)}
    middle = (0.0, -2.0, 12.5)
    # in a slot: side on, the muzzle up to the right, turned a little so the cylinder has a body
    out["gui"] = pose(turns(("y", 90), ("y", 22), ("x", 14), ("z", 32)), 0.36, shift, middle, (0.0, 0.0, 0.0))
    out["ground"] = pose(turns(("y", 90)), 0.30, shift, middle, (0.0, 2.0, 0.0))
    out["fixed"] = pose(turns(("y", -90), ("z", 32)), 0.40, shift, middle, (0.0, 0.0, 0.0))
    out["head"] = pose(turns(("y", 90)), 0.5, shift, middle, (0.0, 6.0, 0.0))
    return out


def shell_displays(shift):
    plain = {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]}
    out = {name: dict(plain) for name in ("firstperson_righthand", "thirdperson_righthand", "ground", "fixed", "head")}
    out["gui"] = pose(turns(("y", 90), ("z", 40)), 3.0, shift, (0, 0, 0), (0, 0, 0))
    return out


def all_guns():
    """(body, display block maker) of every model, in the order of GUNS."""
    return [(gun("lullbreaker", "hip"), lambda shift: displays("hip", shift)),
            (gun("lullbreaker_aim", "aim"), lambda shift: displays("aim", shift)),
            (gun("lullbreaker_open", "open"), lambda shift: displays("open", shift)),
            (shell(), shell_displays)]


# ------------------------------------------------------------------------------------------------ export
def build(body, maker):
    forge.shade(body)
    atlas, size = forge.pack(body)
    ref = "aetherion:item/weapon/%s" % body.id
    model, shift = petexport.model_json(body, body.parts[0], size, ref)
    model["gui_light"] = "front"
    model["display"] = maker(shift)
    for name, d in model["display"].items():
        if any(abs(v) > 80 for v in d["translation"]) or d["scale"][0] > 4:
            raise SystemExit("%s: a display value the game would clamp (%s): %s" % (body.id, name, d))
    return model, atlas, size, shift


def write():
    os.makedirs(MODELS, exist_ok=True)
    os.makedirs(TEXTURES, exist_ok=True)
    with open(bossforge.ICONS, encoding="utf-8") as f:
        registry = json.load(f)
    ours = set(GUNS.values())
    rows = [row for row in registry.get(GUN_MATERIAL, []) if row[0] not in ours]
    for body, maker in all_guns():
        model, atlas, size, _shift = build(body, maker)
        Image.fromarray(atlas, "RGBA").save(os.path.join(TEXTURES, body.id + ".png"), optimize=True)
        with open(os.path.join(MODELS, body.id + ".json"), "w", encoding="utf-8", newline="\n") as f:
            json.dump(model, f, separators=(",", ":"))
        rows.append([GUNS[body.id], "aetherion:item/weapon/%s" % body.id])
        lo, hi = body.bounds()
        print("%-18s %-11s %d  %3d cuboids, atlas %3d, %.1f texels long" % (
            body.id, GUN_MATERIAL, GUNS[body.id], len(body.parts[0].cuboids), size, hi[2] - lo[2]))
    registry[GUN_MATERIAL] = sorted(rows)
    with open(bossforge.ICONS, "w", encoding="utf-8", newline="\n") as f:
        json.dump(registry, f, indent=2, sort_keys=True)
        f.write("\n")


# ------------------------------------------------------------------------------------------------ preview
def _quads(body, shift):
    """Every texel of every face as (four corners in model texels from the middle, colour)."""
    out = []
    for cub in body.parts[0].cuboids:
        m = cub.local()
        for d, face in cub.faces.items():
            tl, tr, bl = (np.array(v, dtype=float) for v in render._face_corners(cub, d))
            du, dv = (tr - tl) / face.w, (bl - tl) / face.h
            for v in range(face.h):
                for u in range(face.w):
                    colour = face.img[v, u]
                    if colour[3] < 8:
                        continue
                    corners = []
                    for (a, c) in ((0, 0), (1, 0), (1, 1), (0, 1)):
                        p = tl + du * (u + a) + dv * (v + c)
                        p = (m @ np.array([p[0], p[1], p[2], 1.0]))[:3]
                        corners.append(p - np.array(shift))
                    out.append((corners, tuple(int(x) for x in colour)))
    return out


def first_person(body, maker, size=(960, 540), sky=True):
    """What the player sees: the model in the game's first-person place, a field of view of 70 degrees."""
    forge.shade(body)
    _atlas, tex = forge.pack(body)
    _model, shift = petexport.model_json(body, body.parts[0], tex, "x")
    d = maker(shift)["firstperson_righthand"]
    m = bossforge_rot(d["rotation"])
    t = np.array(d["translation"]) / 16.0
    s = d["scale"][0]
    wpx, hpx = size
    img = Image.new("RGBA", size, (120, 170, 220, 255))
    draw = ImageDraw.Draw(img)
    if sky:
        draw.rectangle([0, hpx * 0.55, wpx, hpx], fill=(96, 132, 84, 255))
    f = (hpx / 2.0) / math.tan(math.radians(35.0))
    polys = []
    for corners, colour in _quads(body, shift):
        pts = []
        depth = 0.0
        ok = True
        for q in corners:
            v = np.array(HAND) + t + s * (m @ q) / 16.0
            if v[2] > -0.05:
                ok = False
                break
            pts.append((wpx / 2.0 + f * v[0] / -v[2], hpx / 2.0 - f * v[1] / -v[2]))
            depth += -v[2]
        if ok:
            polys.append((depth, pts, colour))
    polys.sort(key=lambda p: -p[0])
    for _depth, pts, colour in polys:
        draw.polygon(pts, fill=colour)
    cx, cy = wpx // 2, hpx // 2
    draw.line([cx - 6, cy, cx + 6, cy], fill=(255, 255, 255, 255))
    draw.line([cx, cy - 6, cx, cy + 6], fill=(255, 255, 255, 255))
    return img


def bossforge_rot(angles):
    return rot("x", angles[0]) @ rot("y", angles[1]) @ rot("z", angles[2])


def preview(out):
    os.makedirs(out, exist_ok=True)
    tiles = []
    for body, _maker in all_guns():
        forge.shade(body)
        for yaw, pitch in ((90, 6), (55, 14), (-125, 18), (180, 4), (0, 4)):
            tiles.append(render.render(body, yaw=yaw, pitch=pitch, px=9, bg=(40, 44, 56, 255)))
    h = max(t.height for t in tiles) + 16
    wd = sum(t.width for t in tiles) + 8 * (len(tiles) + 1)
    sheet = Image.new("RGBA", (wd, h), (40, 44, 56, 255))
    x = 8
    for t in tiles:
        sheet.alpha_composite(t, (x, h - 8 - t.height))
        x += t.width + 8
    sheet.save(os.path.join(out, "gun_sides.png"))
    for body, maker in all_guns()[:3]:
        first_person(body, maker).save(os.path.join(out, "first_%s.png" % body.id))
    print(out)


if __name__ == "__main__":
    mode = sys.argv[1] if len(sys.argv) > 1 else "preview"
    if mode == "preview":
        preview(sys.argv[2])
    elif mode == "write":
        write()
    else:
        raise SystemExit(__doc__)
