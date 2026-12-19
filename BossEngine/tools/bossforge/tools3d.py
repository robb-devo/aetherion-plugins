"""The base progression tools as models in the hand: one master pickaxe, built for every tier of its line.

    python tools3d.py preview <dir> [id,id]   a sheet per named tier (sides, slot, first person); without ids
                                              the iron master and the sheet of all tiers
    python tools3d.py write                   models, atlases and the redirects of the old model names

A tool is built like a boss weapon (weapons.py): upright, the fist at the origin, running up +y, thin along z,
16 texels per block. ``pickaxe(tier)`` is ONE body plan; a tier is a row in TIERS (colours, the lengths of the
arms, and a few marks: lashing or collar, gem, inlay, crest, shards). The display block is weapons.display()
(the game's own handheld pose); only the slot and the item frame are fitted here, because a pickaxe is as wide
as it is long and would hang over the slot at a sword's scale.

How to add the sword, axe, hoe and rod families: docs/items/TOOL3D_EXTEND.md.
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw

import bossforge
from bossforge import noise, speckle, glow, forge, render, petexport
from forge import ramp
import gun
import weapons

ASSETS = os.path.dirname(bossforge.PACK)
MODELS = os.path.join(bossforge.PACK, "models", "item", "tool")
TEXTURES = os.path.join(bossforge.PACK, "textures", "item", "tool")
REDIRECTS = os.path.join(ASSETS, "minecraft", "models", "item")
REF = "aetherion:item/tool/%s"

TEXEL_BLOCKS = 1.0 / 34.0      # how long one texel is in the third person: the iron pickaxe is one block
SLOT_FILL = 15.6               # how much of the 16 units of a slot the icon may take
EYE = 20.0                     # the height of the head's middle above the fist

# colours every tier needs: haft, grip, grip_d (the winding), trim (collar, bands, rivets), pommel,
# head, head_d (the eye and the wear), bit (the two points). Marks:
#   lash    cord round the eye instead of a collar, cheeks and langets (a tool somebody tied together)
#   metal   the head is polished: harder light, a lit spine
#   tip     colour of the outer third of each arm when it is of another material (a crystal set in steel)
#   gem     a stone in both cheeks (the colour of the tier's name), gem_glow how much it shines
#   inlay   a line let into the spine of the arms; rune = broken into signs; inlay_glow
#   crest   a spike on top of the eye (texels), shards = splinters floating over the arms
#   ribbon  a cloth tied under the head
BASE = dict(lash=False, metal=True, tip=None, gem=None, gem_glow=0.0, inlay=None, rune=False, inlay_glow=0.0,
            crest=0, crest_col=None, shards=False, ribbon=None, bit_glow=0.2, thick=0, arms=(4, 4, 3),
            bits=(2, 2), speck=0.07)

TIERS = {
    # the tutorial's first tool: friendly copper on pale ash, a blue cloth
    "beginner_pickaxe": dict(BASE, material="diamond_pickaxe", cmd=1001,
                             haft="#b08d5c", grip="#3f6fb5", grip_d="#2b4c86", trim="#b4b9c2", pommel="#b4b9c2",
                             head="#cf8a4e", head_d="#9c5f38", bit="#f3cfa4", arms=(4, 3, 3), bits=(2, 1),
                             ribbon="#3f6fb5"),
    # wood: a head carved from pale hardwood, its points charred hard, tied on with cord
    "simple_pickaxe": dict(BASE, material="wooden_pickaxe", cmd=1002, lash=True, metal=False,
                           haft="#7b5636", grip="#c9b27e", grip_d="#9c8656", trim="#c9b27e", pommel="#5d3f28",
                           head="#b58d59", head_d="#8f6a40", bit="#3d2d21", tip="#5e4532", arms=(4, 3, 3),
                           bits=(2, 1), bit_glow=0.0, speck=0.16),
    # stone: knapped grey flint, flaked pale at the points, green cord and a green bead
    "mining_pickaxe": dict(BASE, material="stone_pickaxe", cmd=1015, lash=True, metal=False, thick=1,
                           haft="#7d5a3a", grip="#5b3d2a", grip_d="#3f2a1d", trim="#5fa34a", pommel="#6c6f78",
                           head="#8f939b", head_d="#6a6e78", bit="#ced2d8", arms=(4, 3, 3), bits=(2, 1),
                           gem="#63d24a", bit_glow=0.1, speck=0.24),
    # iron (the master): forged steel, brass collar and rivets, walnut and leather, an aqua stone
    "mining_pickaxe_2": dict(BASE, material="iron_pickaxe", cmd=2221,
                             haft="#7a4f2e", grip="#4f3527", grip_d="#33221a", trim="#cda24a", pommel="#cda24a",
                             head="#98a3b1", head_d="#646d7b", bit="#eef4f8", gem="#3fd6e0", gem_glow=0.15,
                             bits=(3, 2)),
    # diamond: silver steel with cyan crystal points, gold trim, a purple stone
    "mining_pickaxe_3": dict(BASE, material="diamond_pickaxe", cmd=2241,
                             haft="#3d4a66", grip="#27304c", grip_d="#181f36", trim="#e6bd4e", pommel="#e6bd4e",
                             head="#c5ced9", head_d="#8792a3", bit="#c9fff8", tip="#4fe3d8", arms=(4, 4, 4),
                             bits=(3, 2), gem="#a65be8", gem_glow=0.2, bit_glow=0.3),
    # netherite: black metal, gold let into the spine, a crest, crimson leather, an ember
    "mining_pickaxe_4": dict(BASE, material="netherite_pickaxe", cmd=2261, thick=1,
                             haft="#3b3034", grip="#7c2731", grip_d="#551a22", trim="#e8b93c", pommel="#e8b93c",
                             head="#4d464c", head_d="#332e35", bit="#9a8f98", arms=(5, 4, 4), bits=(3, 2),
                             gem="#ff8a2a", gem_glow=0.3, inlay="#e8b93c", crest=3, crest_col="#e8b93c"),
    # Mythic: night violet, pink crystal that shines, runes in the spine, splinters in the air
    "mining_pickaxe_5": dict(BASE, material="netherite_pickaxe", cmd=2281, thick=1,
                             haft="#2b2242", grip="#6b3fa8", grip_d="#48297a", trim="#d9b9ff", pommel="#d9b9ff",
                             head="#44306b", head_d="#2b1d48", bit="#ffd0f4", tip="#ff6fd3", arms=(5, 4, 4),
                             bits=(3, 3), gem="#ff5fd0", gem_glow=0.4, inlay="#ff9be6", rune=True,
                             inlay_glow=0.35, crest=4, crest_col="#ff6fd3", shards=True, bit_glow=0.4),
}
MASTER = "mining_pickaxe_2"


# ====================================================================================================== body
def _mirror(part, name, box, rot=None, **kw):
    """A cuboid and its mirror image on the other side of the haft (the two arms of a head)."""
    x0, y0, z0, x1, y1, z1 = box
    part.add(name + "_r", box, rot=rot, **kw)
    left = (rot[0], -rot[1], (-rot[2][0], rot[2][1], rot[2][2])) if rot else None
    part.add(name + "_l", (-x1, y0, z0, -x0, y1, z1), rot=left, **kw)


def _arms(w, s, mat):
    """Both arms of the head: three pieces that bend down by 22.5 degrees each and taper, a raised spine on
    each (the bevel), and a two-step point. The upper edge runs through; the taper is cut from below."""
    heights = (5 + s["thick"], 4 + s["thick"], 3)
    halves = (1.5, 1.25, 1.0)
    angles = (0.0, -22.5, -45.0)
    tip = mat["tip"] if s["tip"] else mat["head"]
    mats = (mat["head"], mat["head"], tip)
    tags = ("head", "head", "tip" if s["tip"] else "head")
    p = np.array([2.5, EYE + 2.5 + s["thick"] / 2.0 - heights[0] / 2.0])
    prev_a, prev_h = 0.0, heights[0]
    for i, (length, h, t, a) in enumerate(zip(s["arms"], heights, halves, angles)):
        n = np.array([-math.sin(math.radians(prev_a)), math.cos(math.radians(prev_a))])
        p = p + n * (prev_h - h) / 2.0
        over = 0.5 if i == 0 else 1.0
        rot = ("z", a, (p[0], p[1], 0.0)) if a else None
        _mirror(w, "arm%d" % i, (p[0] - over, p[1] - h / 2.0, -t, p[0] + length, p[1] + h / 2.0, t),
                rot=rot, mat=mats[i], tag=tags[i])
        sh = max(1.0, h - 2.0)
        _mirror(w, "spine%d" % i, (p[0] - over + 0.5, p[1] - sh / 2.0, -t - 0.45, p[0] + length - 0.4,
                                   p[1] + sh / 2.0, t + 0.45),
                rot=rot, mat=mats[i], tag="tipspine" if tags[i] == "tip" else "spine")
        p = p + length * np.array([math.cos(math.radians(a)), math.sin(math.radians(a))])
        prev_a, prev_h = a, h
    a = angles[-1]
    for i, (length, h, t) in enumerate(zip(s["bits"], (2.0, 1.0), (0.75, 0.45))):
        _mirror(w, "bit%d" % i, (p[0] - 0.3, p[1] - h / 2.0, -t, p[0] + length, p[1] + h / 2.0, t),
                rot=("z", a, (p[0], p[1], 0.0)), mat=mat["bit"], tag="bit")
        p = p + length * np.array([math.cos(math.radians(a)), math.sin(math.radians(a))])


def _materials(b, s):
    """The colour ramps of a row, by their key (metal ones with a harder light when the tier is polished)."""
    hard = 1.18 if s["metal"] else 1.0
    mat = {}
    for key in ("haft", "grip", "grip_d", "trim", "pommel", "head", "head_d", "bit", "tip", "gem", "inlay",
                "crest_col", "ribbon"):
        if s.get(key):
            metal = key in ("trim", "head", "head_d", "bit", "tip", "crest_col")
            mat[key] = b.ramp(ramp(s[key], noise=0.03, contrast=hard if metal else 1.0))
    return mat


def pickaxe(tier):
    """The pickaxe of one tier (an id of TIERS)."""
    s = TIERS[tier]
    b, w = weapons._weapon(tier)
    mat = _materials(b, s)
    th = s["thick"] / 2.0

    # the haft: wood right through the eye, a wound grip, a pommel
    w.add("haft", (-1.5, -5, -1.5, 1.5, EYE + 3 + th, 1.5), mat=mat["haft"], tag="haft")
    w.add("haft_top", (-1.4, EYE + 3 + th, -1.4, 1.4, EYE + 4.2 + th, 1.4), mat=mat["haft"], tag="haft_top")
    w.add("grip", (-1.8, -5, -1.8, 1.8, 5, 1.8), mat=mat["grip"], tag="grip")
    w.add("band", (-2.1, 5, -2.1, 2.1, 6, 2.1), mat=mat["trim"], tag="trim")
    w.add("pommel", (-2.2, -7.5, -2.2, 2.2, -5, 2.2), mat=mat["pommel"], tag="pommel")
    w.add("knob", (-1.3, -8.8, -1.3, 1.3, -7.5, 1.3), mat=mat["head_d"], tag="knob")

    # the eye the haft goes through
    w.add("eye", (-2.5, EYE - 3 - th, -2.5, 2.5, EYE + 3 + th, 2.5), mat=mat["head_d"], tag="eye")
    if s["lash"]:
        for i, y in enumerate((EYE - 5 - th, EYE - 6.6 - th)):
            w.add("cord%d" % i, (-2.0 + 0.2 * i, y, -2.0 + 0.2 * i, 2.0 - 0.2 * i, y + 1.6, 2.0 - 0.2 * i),
                  mat=mat["trim"], tag="cord")
        for i, a in enumerate((45.0, -45.0)):
            for j, z in enumerate((2.5, -3.0)):
                w.add("lash%d%d" % (i, j), (-3.4, EYE - 0.6, z, 3.4, EYE + 0.6, z + 0.5),
                      rot=("z", a, (0.0, EYE, 0.0)), mat=mat["trim"], tag="cord")
        if s["gem"]:
            weapons._both_z(w, "gem", (-0.75, EYE - 0.75, 3.0, 0.75, EYE + 0.75, 3.5), mat=mat["gem"], tag="gem")
    else:
        w.add("collar", (-2.2, EYE - 4.6 - th, -2.2, 2.2, EYE - 3 - th, 2.2), mat=mat["trim"], tag="trim")
        weapons._both_z(w, "langet", (-1, EYE - 10.6 - th, 1.5, 1, EYE - 4.6 - th, 1.95), mat=mat["head_d"],
                        tag="langet")
        weapons._both_z(w, "cheek", (-1.5, EYE - 2, 2.5, 1.5, EYE + 2, 3.0), mat=mat["head"], tag="cheek")
        if s["gem"]:
            weapons._both_z(w, "gem", (-1, EYE - 1, 3.0, 1, EYE + 1, 3.5), mat=mat["gem"], tag="gem")
    # a strap over the eye and a lug under each arm: the head is forged round the haft, not stuck on it
    w.add("strap", (-3.1, EYE + 2.4 + th, -1.9, 3.1, EYE + 3.4 + th, 1.9), mat=mat["head"], tag="strap")
    _mirror(w, "lug", (2.5, EYE - 3.7 - th, -1.1, 4.6, EYE - 2.4 - th, 1.1), mat=mat["head_d"], tag="eye")
    _arms(w, s, mat)

    top = EYE + 4.2 + th
    if s["crest"]:
        w.add("crest_foot", (-1.2, top - 0.4, -1.2, 1.2, top + 1, 1.2), mat=mat["trim"], tag="trim")
        w.add("crest", (-0.7, top + 1, -0.7, 0.7, top + 1 + s["crest"], 0.7), mat=mat["crest_col"], tag="bit")
    if s["shards"]:
        for i, (x, y) in enumerate(((6.5, EYE + 6.5), (11.0, EYE + 3.5))):
            _mirror(w, "shard%d" % i, (x - 0.8, y - 0.8, -0.4, x + 0.8, y + 0.8, 0.4),
                    rot=("z", 45.0, (x, y, 0.0)), mat=mat["tip"], tag="bit")
    if s["ribbon"]:
        y = EYE - 6.2
        w.add("ribbon", (-1.9, y, -1.9, 1.9, y + 1.4, 1.9), mat=mat["ribbon"], tag="ribbon")
        w.add("ribbon_tail", (1.9, y - 3, -0.6, 2.9, y + 1, 0.6), rot=("z", 22.5, (1.9, y + 1, 0.0)),
              mat=mat["ribbon"], tag="ribbon")
        w.add("ribbon_tail2", (1.9, y - 2, -1.3, 2.7, y + 1, -0.4), rot=("z", 45.0, (1.9, y + 1, 0.0)),
              mat=mat["ribbon"], tag="ribbon")
    _paint(b, s, mat)
    return b


def _paint(b, s, mat):
    """The texel work: grain, the winding, wear, rivets, the lit spine, the stone's facets, the inlay."""
    seed = s["cmd"]
    speckle(b, mat["head_d"], s["speck"], seed, tags=("head", "cheek") if s["metal"] else ("head", "spine"))
    if not s["metal"]:
        speckle(b, mat["bit"] if s["material"] == "stone_pickaxe" else mat["head_d"], 0.07, seed + 5,
                tags=("head", "spine", "eye"))
    glow(b, ("bit",), s["bit_glow"])
    glow(b, ("edge",), s["bit_glow"] * 0.5)
    glow(b, ("gem",), s["gem_glow"])

    @b.paint
    def _detail(P):
        side = P.face.dir not in ("up", "down")
        h, wd = P.ramp.shape
        v, u = np.indices((h, wd))
        if P.tag == "haft" and side:
            # grain runs up the haft: some columns darker, broken every few texels, a knot here and there
            streak = forge.hash01(np.floor(P.x * 2), np.floor(P.y / 6.0), np.floor(P.z * 2), seed) < 0.34
            P.light[streak] -= 0.2
            P.light[noise(P, seed + 3) < 0.03] -= 0.3
        elif P.tag == "haft_top" and P.face.dir == "up":
            P.set((u == wd // 2), mat["head_d"])            # the wedge driven into the haft's end
        elif P.tag == "grip" and side:
            turn = np.floor(P.y + 100)                           # wound round: one dark turn in three
            P.set(turn % 3 == 0, mat["grip_d"])
            P.light[turn % 3 == 2] += 0.2
        elif P.tag == "cord" and side:
            P.light[(u + v) % 2 == 0] -= 0.2
        elif P.tag in ("trim", "pommel") and side and h >= 2:
            P.light[0, :] += 0.2
        elif P.tag == "knob":
            P.light -= 0.1
        elif P.tag == "langet" and P.face.dir in ("north", "south"):
            for row in (1, h - 2):
                P.ramp[row, :] = mat["trim"]
                P.light[row, :] += 0.2
        elif P.tag == "cheek" and P.face.dir in ("north", "south"):
            P.ramp[0, 0] = P.ramp[0, -1] = P.ramp[-1, 0] = P.ramp[-1, -1] = mat["trim"]
        elif P.tag == "gem" and P.face.dir in ("north", "south"):
            P.light[0, 0] += 0.3
            P.light[-1, -1] -= 0.2
        elif P.tag == "eye" and side:
            P.light -= 0.05
        elif P.tag == "strap":
            P.light += 0.2
        elif P.tag == "head" and side and s["metal"] and h >= 3 and P.cub.name != "blade1":
            P.light[-1, :] -= 0.2                            # the cut under the bevel
        elif P.tag in ("spine", "tipspine") and P.face.dir in ("north", "south"):
            if s["metal"] or P.tag == "tipspine":
                P.light += 0.2                               # the ridge of the bevel catches the light
            if s["inlay"] and P.tag == "spine" and h > wd:
                col = wd // 2                                # an upright ridge (a blade): the line runs up it
                on = (v[:, col] % 4 != 3) if s["rune"] else np.ones(h, dtype=bool)
                if s["rune"]:
                    on &= forge.hash01(v[:, col], col, h, seed) > 0.18
                P.ramp[on, col] = mat["inlay"]
                P.light[on, col] += s["inlay_glow"]
            elif s["inlay"] and P.tag == "spine":
                row = h // 2
                on = (u[row] % 4 != 3) if s["rune"] else np.ones(wd, dtype=bool)
                if s["rune"]:
                    on &= forge.hash01(u[row], row, wd, seed) > 0.18
                P.ramp[row, on] = mat["inlay"]
                P.light[row, on] += s["inlay_glow"]
        elif P.tag == "head" and side and not s["metal"]:
            # carved wood and knapped stone: scars along the arm
            P.light[forge.hash01(np.floor(P.x / 2.0), np.floor(P.y), 7, seed) < 0.22] -= 0.2
        if P.tag in ("tip", "tipspine") and side and s["metal"]:
            # a cut crystal: facets run across it
            P.light[(np.floor(P.x) + np.floor(P.y)) % 3 == 0] += 0.2
            P.light[(np.floor(P.x) - np.floor(P.y)) % 4 == 0] -= 0.15
            P.light += 0.08
        if P.tag == "ribbon" and side:
            P.light[(u + v) % 3 == 0] -= 0.15


# every id of TIERS -> the function that builds it. A new family (sword, axe, hoe, rod) adds its rows to TIERS
# and its builder here; build(), write() and the previews then cover it without another change.
MAKERS = {tier: pickaxe for tier in TIERS}


# ==================================================================================================== swords
GUARD = 7.5                    # the top of the guard above the fist
EDGE = 0.6                     # how wide the ground edge of a blade is


def sword(tier):
    """The sword of one tier: the pickaxe's materials and marks on a blade. The blade has depth: a thin lit
    edge, a flank and a raised ridge (which carries the inlay), in two widths, and a point turned by 45."""
    s = TIERS[tier]
    b, w = weapons._weapon(tier)
    mat = _materials(b, s)
    g = GUARD
    hw = 2.0 if s["thick"] else 1.5                       # half the width of the flank at the base
    w.add("grip", (-1.3, -4.6, -1.3, 1.3, 4.6, 1.3), mat=mat["grip"], tag="grip")
    w.add("pommel", (-2, -7.2, -1.6, 2, -4.6, 1.6), mat=mat["pommel"], tag="pommel")
    w.add("pommel_turn", (-1.75, -7.65, -1.2, 1.75, -4.15, 1.2), rot=("z", 45.0, (0.0, -5.9, 0.0)),
          mat=mat["pommel"], tag="pommel")
    w.add("knob", (-0.9, -8.9, -0.9, 0.9, -7.2, 0.9), mat=mat["head_d"], tag="knob")

    if s["lash"]:
        # a crosspiece of wood, tied on
        w.add("guard", (-2, g - 3, -1.8, 2, g, 1.8), mat=mat["haft"], tag="haft")
        w.add("bar", (-6, g - 2.5, -1.3, 6, g - 0.5, 1.3), mat=mat["haft"], tag="haft")
        w.add("cord0", (-1.7, g - 4.2, -1.7, 1.7, g - 3, 1.7), mat=mat["trim"], tag="cord")
        _mirror(w, "barcord", (4.0, g - 2.8, -1.6, 5.1, g - 0.2, 1.6), mat=mat["trim"], tag="cord")
        for i, a in enumerate((45.0, -45.0)):
            for j, z in enumerate((1.8, -2.3)):
                w.add("lash%d%d" % (i, j), (-2.7, g - 2.0, z, 2.7, g - 1.0, z + 0.5),
                      rot=("z", a, (0.0, g - 1.5, 0.0)), mat=mat["trim"], tag="cord")
        if s["gem"]:
            weapons._both_z(w, "gem", (-0.75, g - 2.25, 2.3, 0.75, g - 0.75, 2.8), mat=mat["gem"], tag="gem")
    else:
        # a guard whose arms sweep up to the blade and end in a knob
        pivot = (4.8, g - 1.5, 0.0)
        w.add("guard", (-2.4, g - 3, -2.0, 2.4, g, 2.0), mat=mat["trim"], tag="trim")
        _mirror(w, "quillon", (2.4, g - 2.5, -1.3, 4.8, g - 0.5, 1.3), mat=mat["trim"], tag="trim")
        _mirror(w, "quillon_out", (4.3, g - 2.4, -1.1, 7.0, g - 0.6, 1.1), rot=("z", 22.5, pivot),
                mat=mat["trim"], tag="trim")
        _mirror(w, "finial", (6.6, g - 2.7, -1.5, 8.2, g - 0.3, 1.5), rot=("z", 22.5, pivot),
                mat=mat["head_d"], tag="knob")
        if s["crest"]:
            _mirror(w, "horn", (6.9, g - 0.3, -0.6, 7.9, g - 0.3 + s["crest"] * 0.8, 0.6),
                    rot=("z", 22.5, pivot), mat=mat["crest_col"], tag="bit")
        w.add("grip_ring", (-1.55, -0.5, -1.55, 1.55, 0.5, 1.55), mat=mat["trim"], tag="trim")
        weapons._both_z(w, "cheek", (-1.5, g - 2.8, 2.0, 1.5, g - 0.2, 2.5), mat=mat["head"], tag="cheek")
        if s["gem"]:
            weapons._both_z(w, "gem", (-1, g - 2.5, 2.5, 1, g - 0.5, 3.0), mat=mat["gem"], tag="gem")

    # the blade. A cut crystal makes the whole flank; a charred point only the upper part.
    y1, y2 = g + round(s["blade"] * 0.6), g + s["blade"]
    low, low_tag = (mat["tip"], "tip") if s["tip"] and s["metal"] else (mat["head"], "head")
    up, up_tag = (mat["tip"], "tip") if s["tip"] else (mat["head"], "head")
    ridge_up = mat["tip"] if s["tip"] and not s["metal"] else mat["head"]
    w.add("ricasso", (-hw - 1, g, -0.9, hw + 1, g + 2, 0.9), mat=mat["head_d"], tag="eye")
    w.add("blade0", (-hw, g + 2, -0.6, hw, y1, 0.6), mat=low, tag=low_tag)
    w.add("blade1", (-hw + 0.5, y1, -0.6, hw - 0.5, y2, 0.6), mat=up, tag=up_tag)
    _mirror(w, "edge0", (hw, g + 2, -0.25, hw + EDGE, y1, 0.25), mat=mat["bit"], tag="edge")
    _mirror(w, "edge1", (hw - 0.5, y1, -0.25, hw - 0.5 + EDGE, y2, 0.25), mat=mat["bit"], tag="edge")
    w.add("ridge0", (-0.5, g + 1, -1.0, 0.5, y1, 1.0), mat=mat["head"], tag="spine")
    w.add("ridge1", (-0.5, y1, -0.9, 0.5, y2 - 0.5, 0.9), mat=ridge_up, tag="spine")
    for name, half, z, m, tag in (("point", (hw - 0.5 + EDGE) / math.sqrt(2), 0.2, mat["bit"], "edge"),
                                  ("point_in", (hw - 0.5) / math.sqrt(2), 0.55, up, up_tag)):
        w.add(name, (-half, y2 - half, -z, half, y2 + half, z), rot=("z", 45.0, (0.0, y2, 0.0)), mat=m, tag=tag)
    if s["shards"]:
        for i, (x, y) in enumerate(((hw + 3.2, g + 9.0), (hw + 2.6, g + 17.0))):
            _mirror(w, "shard%d" % i, (x - 0.8, y - 0.8, -0.4, x + 0.8, y + 0.8, 0.4),
                    rot=("z", 45.0, (x, y, 0.0)), mat=mat["tip"], tag="bit")
    _paint(b, s, mat)
    return b


# a sword row is the pickaxe row of its tier (so a tier reads the same in both lines) with its own material,
# CustomModelData and blade length in texels
SWORDS = {
    "simple_sword": dict(TIERS["simple_pickaxe"], material="wooden_sword", cmd=1004, blade=18, bit="#d8b780"),
    "combat_sword": dict(TIERS["mining_pickaxe"], material="stone_sword", cmd=1014, blade=19),
    "combat_sword_2": dict(TIERS["mining_pickaxe_2"], material="iron_sword", cmd=2121, blade=22),
    "combat_sword_3": dict(TIERS["mining_pickaxe_3"], material="diamond_sword", cmd=2141, blade=24),
    "combat_sword_4": dict(TIERS["mining_pickaxe_4"], material="netherite_sword", cmd=2161, blade=25),
    "combat_sword_5": dict(TIERS["mining_pickaxe_5"], material="netherite_sword", cmd=2181, blade=26),
}
TIERS.update(SWORDS)
MAKERS.update({tier: sword for tier in SWORDS})
FAMILIES = {"pickaxe": pickaxe, "sword": sword}


# ====================================================================================================== axes
AXE_EYE = 21.0                 # the middle of an axe's head above the fist


def _haft(w, mat, top):
    """The pickaxe's haft (wood up to ``top``, its wedged end, the wound grip, the band, pommel and knob)."""
    w.add("haft", (-1.5, -5, -1.5, 1.5, top, 1.5), mat=mat["haft"], tag="haft")
    w.add("haft_top", (-1.4, top, -1.4, 1.4, top + 1.2, 1.4), mat=mat["haft"], tag="haft_top")
    w.add("grip", (-1.8, -5, -1.8, 1.8, 5, 1.8), mat=mat["grip"], tag="grip")
    w.add("band", (-2.1, 5, -2.1, 2.1, 6, 2.1), mat=mat["trim"], tag="trim")
    w.add("pommel", (-2.2, -7.5, -2.2, 2.2, -5, 2.2), mat=mat["pommel"], tag="pommel")
    w.add("knob", (-1.3, -8.8, -1.3, 1.3, -7.5, 1.3), mat=mat["head_d"], tag="knob")


def axe(tier):
    """The axe of one tier: the pickaxe's haft, eye and marks under a one-sided head. The cutting side looks to
    -x (forward in the hand, up-left in a slot, like the game's own axes); a bearded bit whose edge is lit, a raised
    spine along the neck that carries the inlay, a short poll behind the eye."""
    s = TIERS[tier]
    b, w = weapons._weapon(tier)
    mat = _materials(b, s)
    th = s["thick"] / 2.0
    e = AXE_EYE
    top = e + 4 + th
    _haft(w, mat, top)
    _eye(w, s, mat, e, th, top)

    # the head: a neck as thick as the eye allows, then the blade, thinner, its top rising to the toe and its
    # beard sweeping down at 45 degrees; a cut crystal (diamond, Mythic) makes the whole blade
    nt = 1.6 + th * 0.6
    bt = 1.1 + th * 0.4
    crystal = s["tip"] and s["metal"]
    blade, blade_tag = (mat["tip"], "tip") if crystal else (mat["head"], "head")
    # (pieces that overlap differ a hair in depth, so no two faces lie in one plane: they would flicker)
    w.add("neck", (-5.6, e - 2.0, -nt, -2.5, e + 3.0, nt), mat=mat["head"], tag="head")
    w.add("core", (-13.0, e - 2.4, -bt, -5.6, e + 3.0, bt), mat=blade, tag=blade_tag)
    w.add("toe", (-13.6, e + 0.6, -bt + 0.05, -5.6, e + 3.0, bt - 0.05), rot=("z", -22.5, (-5.6, e + 3.0, 0.0)),
          mat=blade, tag=blade_tag)
    w.add("beard", (-14.1, e - 2.0, -bt + 0.1, -5.6, e + 0.8, bt - 0.1), rot=("z", 45.0, (-5.6, e - 2.0, 0.0)),
          mat=blade, tag=blade_tag)
    w.add("heel", (-13.0, e - 6.6, -bt + 0.05, -9.4, e - 2.4, bt - 0.05), mat=blade, tag=blade_tag)
    if s["tip"] and not crystal:
        # carved wood: the outer band charred hard
        w.add("band_out", (-13.05, e - 7.6, -bt - 0.1, -11.4, e + 5.4, bt + 0.1), mat=mat["tip"], tag="head")
    # the edge, ground thin and lit, bowed out in three steps
    w.add("edge", (-14.6, e - 3.6, -0.5, -13.0, e + 2.8, 0.5), mat=mat["bit"], tag="bit")
    w.add("edge_top", (-14.3, e + 2.8, -0.5, -13.0, e + 6.0, 0.5), mat=mat["bit"], tag="bit")
    w.add("edge_low", (-14.3, e - 8.0, -0.5, -13.0, e - 3.6, 0.5), mat=mat["bit"], tag="bit")
    # the raised spine along the neck (it carries the inlay), on both cheeks
    _both_spine(w, (-6.0 if crystal else -11.0, e + 0.3, bt - 0.2, -2.5, e + 2.3, nt + 0.45), mat["head"])
    _crest_shards(w, s, mat, top, ((-16.0, e + 5.5), (-15.5, e - 6.0), (7.5, e + 4.0)))
    _paint(b, s, mat)
    return b


def _eye(w, s, mat, e, th, top):
    """The eye of a one-sided head (axe, hoe) round the haft at height ``e``: a strap over it, a short poll behind
    it, and the tier's fixing (cord crossed over it and a bead, or a collar, langets, cheeks and the stone)."""
    w.add("eye", (-2.5, e - 4 - th, -2.5, 2.5, top, 2.5), mat=mat["head_d"], tag="eye")
    w.add("strap", (-3.1, top - 0.6, -1.9, 3.1, top + 0.4, 1.9), mat=mat["head"], tag="strap")
    w.add("poll", (2.5, e - 2.2, -2.0 - th, 4.4, e + 2.6, 2.0 + th), mat=mat["head"], tag="head")
    w.add("poll_face", (4.4, e - 1.7, -1.6 - th, 5.0, e + 2.1, 1.6 + th), mat=mat["head_d"], tag="eye")
    if s["lash"]:
        # tied on: cord above and below the head and crossed over the eye, a bead in it
        for i, y in enumerate((e - 4 - th - 1.6, e - 4 - th - 3.2)):
            w.add("cord%d" % i, (-2.0 + 0.2 * i, y, -2.0 + 0.2 * i, 2.0 - 0.2 * i, y + 1.6, 2.0 - 0.2 * i),
                  mat=mat["trim"], tag="cord")
        for i, a in enumerate((45.0, -45.0)):
            for j, z in enumerate((2.5, -3.0)):
                out = 0.06 * i                   # where the two cross, the second lies a hair further out
                w.add("lash%d%d" % (i, j), (-3.4, e - 0.6, z - out * j, 3.4, e + 0.6, z + 0.5 + out * (1 - j)),
                      rot=("z", a, (0.0, e, 0.0)), mat=mat["trim"], tag="cord")
        if s["gem"]:
            weapons._both_z(w, "gem", (-0.75, e - 0.75, 3.06, 0.75, e + 0.75, 3.5), mat=mat["gem"], tag="gem")
    else:
        w.add("collar", (-2.2, e - 5.6 - th, -2.2, 2.2, e - 4 - th, 2.2), mat=mat["trim"], tag="trim")
        weapons._both_z(w, "langet", (-1, e - 11.6 - th, 1.5, 1, e - 5.6 - th, 1.95), mat=mat["head_d"],
                        tag="langet")
        weapons._both_z(w, "cheek", (-1.5, e - 2, 2.5, 1.5, e + 2, 3.0), mat=mat["head"], tag="cheek")
        if s["gem"]:
            weapons._both_z(w, "gem", (-1, e - 1, 3.0, 1, e + 1, 3.5), mat=mat["gem"], tag="gem")


def _crest_shards(w, s, mat, top, shards):
    """The marks over a one-sided head: the crest on the haft's end, the splinters at ``shards`` (x, y)."""
    if s["crest"]:
        w.add("crest_foot", (-1.2, top + 0.8, -1.2, 1.2, top + 2.2, 1.2), mat=mat["trim"], tag="trim")
        w.add("crest", (-0.7, top + 2.2, -0.7, 0.7, top + 2.2 + s["crest"], 0.7), mat=mat["crest_col"], tag="bit")
    if s["shards"]:
        for i, (x, y) in enumerate(shards):
            w.add("shard%d" % i, (x - 0.8, y - 0.8, -0.4, x + 0.8, y + 0.8, 0.4), rot=("z", 45.0, (x, y, 0.0)),
                  mat=mat["tip"], tag="bit")


def _both_spine(w, box, m):
    """A raised spine on both cheeks of a head (``box`` is the +z one): lit, and where an inlay goes."""
    x0, y0, z0, x1, y1, z1 = box
    w.add("spine_a", box, mat=m, tag="spine")
    w.add("spine_b", (x0, y0, -z1, x1, y1, -z0), mat=m, tag="spine")


# an axe row is the pickaxe row of its tier, so a tier reads the same in every line (Foraging's materials and
# CustomModelData from ForagingItems.axe and CustomItem.createSimpleAxe; the names the live pack maps them to)
AXES = {
    "simple_axe": dict(TIERS["simple_pickaxe"], material="wooden_axe", cmd=1003),
    "foraging_axe": dict(TIERS["mining_pickaxe"], material="wooden_axe", cmd=3105),
    "foraging_axe_2": dict(TIERS["mining_pickaxe_2"], material="iron_axe", cmd=3110),
    "foraging_axe_3": dict(TIERS["mining_pickaxe_3"], material="diamond_axe", cmd=3115),
    "foraging_axe_4": dict(TIERS["mining_pickaxe_4"], material="netherite_axe", cmd=3120),
    "foraging_axe_5": dict(TIERS["mining_pickaxe_5"], material="netherite_axe", cmd=3125),
}
TIERS.update(AXES)
MAKERS.update({tier: axe for tier in AXES})
FAMILIES["axe"] = axe


# ================================================================================================== scythes
SCYTHE_EYE = 23.0              # the middle of a scythe's eye above the fist (a longer snath than an axe's haft)
# the blade from the eye outward, piece by piece: (direction in degrees, length along the back, width under the
# back, half depth). It sweeps out to -x and bends down in steps of 22.5 degrees, narrowing to the point; each
# piece is a hair thinner than the last, so the faces where two pieces overlap never lie in one plane.
SCYTHE_BLADE = ((157.5, 3.6, 3.9, 0.80), (180.0, 5.6, 3.5, 0.72), (202.5, 5.2, 3.0, 0.64), (225.0, 4.4, 2.5, 0.56),
                (247.5, 3.4, 1.9, 0.48))
SCYTHE_POINT = ((247.5, 2.2, 1.2, 0.40), (247.5, 1.6, 0.6, 0.32))
SCYTHE_EDGE = 0.9              # how wide the lit edge is along the inside of the bend
SCYTHE_SPINE = 1.3             # how wide the raised back is


def _strip(w, name, p, deg, length, in0, in1, t, mat, tag):
    """A cuboid that runs from point ``p`` along direction ``deg`` (a multiple of 22.5 degrees) for ``length``,
    and from ``in0`` to ``in1`` to the left of that direction (the inside of a bend that turns left), ``t``
    either side of z = 0. It turns about its own middle by what is left of ``deg`` after whole quarter turns."""
    d = np.array([math.cos(math.radians(deg)), math.sin(math.radians(deg))])
    n = np.array([-d[1], d[0]])
    c = p + d * length / 2.0 + n * (in0 + in1) / 2.0
    quarter = int(math.floor(deg / 90.0 + 0.5))
    turn = deg - quarter * 90.0
    lx, ly = (length, in1 - in0) if quarter % 2 == 0 else (in1 - in0, length)
    w.add(name, (c[0] - lx / 2.0, c[1] - ly / 2.0, -t, c[0] + lx / 2.0, c[1] + ly / 2.0, t),
          rot=("z", turn, (c[0], c[1], 0.0)) if turn else None, mat=mat, tag=tag)
    return p + d * length


def scythe(tier):
    """The farming tool of one tier, as a scythe: the axe's haft (longer) and eye with the tier's marks, and out of
    the eye a long blade that sweeps to -x and bends down to its point in four pieces. Each piece has a raised back
    (lit, it carries the inlay), the blade under it and the edge, ground thin and lit, along the inside of the
    bend. The outer half of the blade is the tier's second material (cut crystal, or charred wood); the point is
    the tier's bit, like the pickaxe's points."""
    s = TIERS[tier]
    b, w = weapons._weapon(tier)
    mat = _materials(b, s)
    th = s["thick"] / 2.0
    e = SCYTHE_EYE
    top = e + 4 + th
    _haft(w, mat, top)
    _eye(w, s, mat, e, th, top)

    p = np.array([-2.0, top - 0.4])
    for i, (deg, length, width, t) in enumerate(SCYTHE_BLADE):
        outer = s["tip"] and i >= 2
        m = mat["tip"] if outer else mat["head"]
        tag = "tip" if outer and s["metal"] else "head"
        width += th if i < 2 else 0.0
        _strip(w, "blade%d" % i, p, deg, length, SCYTHE_SPINE, width, t, m, tag)
        _strip(w, "back%d" % i, p, deg, length, 0.0, SCYTHE_SPINE, t + 0.35, m,
               "tipspine" if tag == "tip" else "spine")
        p = _strip(w, "edge%d" % i, p, deg, length, width, width + SCYTHE_EDGE, max(0.22, t - 0.3), mat["bit"],
                   "bit")
    for i, (deg, length, width, t) in enumerate(SCYTHE_POINT):
        p = _strip(w, "point%d" % i, p, deg, length, 0.0, width, t, mat["bit"], "bit")
    _crest_shards(w, s, mat, top, ((-12.0, top + 2.5), (-23.0, top - 13.0), (7.5, e + 4.0)))
    _paint(b, s, mat)
    return b


# a scythe row is the pickaxe row of its tier. The items are Farming's hoes (materials and CustomModelData from
# FarmingItems.hoe and CustomItem.createSimpleHoe, the names the live pack maps them to); Robb wants them to read
# as scythes (2026-12-13).
HOES = {
    "simple_hoe": dict(TIERS["simple_pickaxe"], material="wooden_hoe", cmd=1005),
    "farming_hoe": dict(TIERS["mining_pickaxe"], material="wooden_hoe", cmd=2805),
    "farming_hoe_2": dict(TIERS["mining_pickaxe_2"], material="iron_hoe", cmd=2810),
    "farming_hoe_3": dict(TIERS["mining_pickaxe_3"], material="diamond_hoe", cmd=2815),
    "farming_hoe_4": dict(TIERS["mining_pickaxe_4"], material="netherite_hoe", cmd=2820),
    "farming_hoe_5": dict(TIERS["mining_pickaxe_5"], material="netherite_hoe", cmd=2825),
}
TIERS.update(HOES)
MAKERS.update({tier: scythe for tier in HOES})
FAMILIES["scythe"] = scythe


# ====================================================================================================== rods
ROD_TIP = 28.0                 # the fist to the end of the tip-top ring (rod_display pins it where the line starts)
REEL_Y = 6.9                   # the middle of the reel, on the reel seat; it hangs below the rod (+x)
# the blank's sections: (top, half its width; a thick tier adds THICK) and its guides: (height, how far the ring
# stands off, the ring's half depth)
BLANK = ((19.4, 0.72), (24.2, 0.55), (ROD_TIP - 0.8, 0.4))
GUIDES = ((15.6, 2.5, 0.6), (21.2, 1.85, 0.5), (25.6, 1.3, 0.42))
THICK = 0.08


def _octagon(w, name, cx, cy, z0, z1, apothem, mat, tag):
    """An octagonal disc whose axis runs along z (a reel's plate or its spool): gun._prism, four slabs."""
    gun._prism(w, name, cx, cy, z0, z1, apothem, mat, tag)


def reel_of(s):
    """(x, y, apothem) of a row's reel: it grows with the tier (the row's ``reel``), clear of the seat."""
    ap = s["reel"]
    return (1.15 + 0.55 + ap, REEL_Y, ap)


def rod(tier):
    """The fishing rod of one tier: the pickaxe's colours and marks on a rod. A wound rear grip under a reel seat,
    a fly reel hanging below the rod (+x, where the game's own sprite lets its line hang) with the tier's stone in
    its hub and windows onto the wound line, a fore grip, a blank in three sections that thins out, guides whose
    rings stand off the blank, and the line itself running from the reel through the rings to the tip-top. No hook
    hangs from the tip: the same model has to serve while the line is out (the game draws it from the tip, see
    rod_display). The reel grows with the tier, like a pickaxe's arms."""
    s = TIERS[tier]
    b, w = weapons._weapon(tier)
    mat = _materials(b, s)
    line = b.ramp(ramp(s["line"], noise=0.02))
    wrap = "cord" if s["lash"] else "trim"
    cx, cy, ap = reel_of(s)
    t = s["thick"] * THICK * 2

    # the butt: a knob, the cap, the rear grip wound like a haft's, the check ring
    w.add("knob", (-1.1, -9.3, -1.1, 1.1, -8.0, 1.1), mat=mat["head_d"], tag="knob")
    w.add("butt", (-1.9 - t, -8.0, -1.9 - t, 1.9 + t, -5.8, 1.9 + t), mat=mat["pommel"], tag="pommel")
    w.add("grip", (-1.5 - t, -5.8, -1.5 - t, 1.5 + t, 3.4, 1.5 + t), mat=mat["grip"], tag="grip")
    w.add("check", (-1.8 - t, 3.4, -1.8 - t, 1.8 + t, 4.2, 1.8 + t), mat=mat["trim"], tag=wrap)
    # the reel seat: a metal tube between two rings, the reel's foot on it
    w.add("seat", (-1.15, 4.2, -1.15, 1.15, 9.6, 1.15), mat=mat["head_d"], tag="eye")
    w.add("seat_ring", (-1.55, 9.6, -1.55, 1.55, 10.4, 1.55), mat=mat["trim"], tag=wrap)
    w.add("foot", (1.0, cy - 1.0, -0.55, cx - ap + 0.4, cy + 1.0, 0.55), mat=mat["head_d"], tag="eye")
    # the fore grip and its cap
    w.add("fore", (-1.3 - t, 10.4, -1.3 - t, 1.3 + t, 13.2, 1.3 + t), mat=mat["grip"], tag="grip")
    w.add("fore_cap", (-1.0, 13.2, -1.0, 1.0, 13.8, 1.0), mat=mat["trim"], tag="trim")

    # the reel: two plates, the wound line between them, the stone in the hub, a crank on the face we see
    _octagon(w, "plate_a", cx, cy, 0.8, 1.4, ap, mat["head"], "reel")
    _octagon(w, "plate_b", cx, cy, -1.4, -0.8, ap, mat["head"], "reel")
    _octagon(w, "spool", cx, cy, -0.8, 0.8, ap - 0.6, line, "coil")
    w.add("axle", (cx - 0.65, cy - 0.65, -1.65, cx + 0.65, cy + 0.65, 1.65), mat=mat["trim"], tag="trim")
    if s["gem"]:
        weapons._both_z(w, "gem", (cx - 0.9, cy - 0.9, 1.4, cx + 0.9, cy + 0.9, 1.85), mat=mat["gem"], tag="gem")
    w.add("crank", (cx - 0.3, cy - 0.38, 1.4, cx + ap - 0.6, cy + 0.38, 1.8), mat=mat["head_d"], tag="eye")
    w.add("crank_knob", (cx + ap - 1.4, cy - 0.65, 1.8, cx + ap - 0.3, cy + 0.65, 3.0), mat=mat["pommel"],
          tag="pommel")
    if s["crest"]:
        # a fin on the reel's outer rim
        w.add("fin", (cx + ap - 0.2, cy - 0.75, -0.45, cx + ap + s["crest"] * 0.75, cy + 0.75, 0.45),
              mat=mat["crest_col"], tag="bit")

    # the blank: three sections, thinner each time, a ferrule at each joint; a cut crystal makes the last one
    y0 = 13.8
    halves = [hw + s["thick"] * THICK for (_top, hw) in BLANK]
    for i, ((y1, _hw), half) in enumerate(zip(BLANK, halves)):
        last = i == len(BLANK) - 1
        m, tag = (mat["tip"], "tip") if last and s["tip"] else (mat["haft"], "blank")
        w.add("blank%d" % i, (-half, y0, -half, half, y1, half), mat=m, tag=tag)
        if not last:
            w.add("ferrule%d" % i, (-half - 0.12, y1 - 0.4, -half - 0.12, half + 0.12, y1 + 0.3, half + 0.12),
                  mat=mat["trim"] if s["lash"] else mat["head_d"], tag=wrap if s["lash"] else "eye")
        y0 = y1
    if s["inlay"]:
        weapons._both_z(w, "spine", (-0.4, 14.2, halves[0] - 0.15, 0.4, BLANK[0][0] - 0.8, halves[0] + 0.3),
                        mat=mat["haft"], tag="spine")
    w.add("tiptop", (-0.6, ROD_TIP - 0.9, -0.6, 0.6, ROD_TIP, 0.6), mat=mat["bit"], tag="bit")

    # the guides: a whipped foot on the blank, a lit ring standing off it; the line runs through the rings
    xs = [g[1] for g in GUIDES] + [0.75]
    for i, (gy, gx, rh) in enumerate(GUIDES):
        half = next(hw for (top, _h), hw in zip(BLANK, halves) if gy < top)
        w.add("wrap%d" % i, (-half - 0.18, gy - 0.6, -half - 0.18, half + 0.18, gy + 0.8, half + 0.18),
              mat=mat["trim"], tag=wrap)
        w.add("stand%d" % i, (half, gy - 0.05, -0.2, gx - 0.3, gy + 0.35, 0.2), mat=mat["head_d"], tag="eye")
        w.add("ring%d" % i, (min(xs[i + 1], gx) - 0.35, gy - 0.2, -rh, gx + 0.45, gy + 0.6, rh), mat=mat["bit"],
              tag="bit")
    lows = [cy + ap - 0.8] + [g[0] + 0.2 for g in GUIDES]
    highs = [g[0] + 0.2 for g in GUIDES] + [ROD_TIP - 0.5]
    for i, (lo, hi, x) in enumerate(zip(lows, highs, xs)):
        w.add("line%d" % i, (x - 0.15, lo, -0.15, x + 0.15, hi, 0.15), mat=line, tag="line")

    if s["shards"]:
        for i, (x, y) in enumerate(((3.6, 23.0), (-2.6, 19.0), (-2.2, 26.8))):
            w.add("shard%d" % i, (x - 0.7, y - 0.7, -0.35, x + 0.7, y + 0.7, 0.35), rot=("z", 45.0, (x, y, 0.0)),
                  mat=mat["tip"], tag="bit")
    _paint(b, s, mat)
    _paint_rod(b, s, mat, line)
    return b


def _paint_rod(b, s, mat, line):
    """What only a rod has: the wound line on the spool, the reel's rim, the blank's gloss, a glowing line."""
    glow(b, ("line",), 0.25 + s["bit_glow"] * 0.5)

    @b.paint
    def _rod(P):
        side = P.face.dir not in ("up", "down")
        h, wd = P.ramp.shape
        v, u = np.indices((h, wd))
        if P.tag == "coil" and side:
            P.light[(np.floor(P.x + P.y + P.z * 2) % 2) == 0] -= 0.18      # turns of line on the spool
        elif P.tag == "reel" and P.face.dir in ("north", "south"):
            # the plate: a lit rim, four windows onto the wound line between the spokes, the hub
            cx, cy, ap = reel_of(s)
            r = np.hypot(P.x - cx, P.y - cy)
            ang = np.degrees(np.arctan2(P.y - cy, P.x - cx)) % 90.0
            P.light += 0.12 if s["metal"] else 0.0
            P.light[r > ap - 0.6] += 0.15
            P.set((r > 1.2) & (r < ap - 1.0) & (ang > 18) & (ang < 72), line)
            P.light[(r > 1.2) & (r < ap - 1.0) & (ang > 18) & (ang < 72)] -= 0.25
        elif P.tag == "blank" and side:
            P.light[:, 0] += 0.18 if s["metal"] or not s["lash"] else 0.08  # varnish catches the light
            P.light[(np.floor(P.y) % 7) == 0] -= 0.08


# a rod row is the pickaxe row of its tier, so a tier reads the same in every line (Fishing's material and
# CustomModelData from FishingItems.rod), plus the colour of its line. The models keep the names the live pack's
# fishing_rod file maps the codes to (fishing_rod_t1..t5); the Wooden Rod (2601, a wand) shows t1 there as well.
RODS = {
    "fishing_rod_t1": dict(TIERS["mining_pickaxe"], material="fishing_rod", cmd=2905, reel=3.1, line="#e9e4d2"),
    "fishing_rod_t2": dict(TIERS["mining_pickaxe_2"], material="fishing_rod", cmd=2910, reel=3.3, line="#e4eef2"),
    "fishing_rod_t3": dict(TIERS["mining_pickaxe_3"], material="fishing_rod", cmd=2915, reel=3.5, line="#c9fff8"),
    "fishing_rod_t4": dict(TIERS["mining_pickaxe_4"], material="fishing_rod", cmd=2920, reel=3.7, line="#f0c75a"),
    "fishing_rod_t5": dict(TIERS["mining_pickaxe_5"], material="fishing_rod", cmd=2925, reel=3.9, line="#ff9be6"),
}
TIERS.update(RODS)
MAKERS.update({tier: rod for tier in RODS})
FAMILIES["rod"] = rod


# The game's item/handheld_rod: a rod is held turned the other way round than a sword (y +90, not -90) and further
# out. Its line is drawn by FishingHookRenderer from a fixed spot, which the vanilla sprite's tip meets: in the third
# person that tip, in the first person the spot itself (0.525 of the half width right of the screen's middle,
# 0.1 of the half height below it, at 16:9), given as the point of the sprite's plane that lies under it.
HANDHELD_ROD = {"thirdperson_righthand": ((0, 90, 55), (0, 4.0, 2.5), 0.85),
                "firstperson_righthand": ((0, 90, 25), (0, 1.6, 0.8), 0.68)}
ROD_SPRITE_TIP = {"thirdperson_righthand": (6.5, 6.5, 0.0), "firstperson_righthand": (7.57, 5.82, 0.0)}


def rod_display(body, shift):
    """display() for the slot, the frame and the ground; the hands in the handheld_rod pose with the fist where
    the sprite's grip is and the tip-top where the game starts the line."""
    out = display(body, shift)
    grip = -np.array(shift, dtype=float)
    for name, (rot, move, scale) in HANDHELD_ROD.items():
        v = np.array(ROD_SPRITE_TIP[name]) - weapons.SPRITE_GRIP
        theta = math.degrees(math.atan2(v[1], v[0]))
        mine = scale * float(np.linalg.norm(v)) / ROD_TIP
        turned = (rot[0], rot[1], rot[2] + theta - 90.0)
        at = (np.array(move) + weapons._rot(*rot) @ (scale * weapons.SPRITE_GRIP)
              - weapons._rot(*turned) @ (mine * grip))
        out[name] = {"rotation": [round(float(a), 2) for a in turned],
                     "translation": [round(float(a), 2) for a in at], "scale": [round(mine, 3)] * 3}
    return out


DISPLAY_OF = {tier: rod_display for tier in RODS}


# The blueprint tools from the ore trolls and the Surveyor (BlueprintKind; Robb 2026-12-19: "die ore troll tools
# müssen auch 3d werden"). Each one is the iron row of its family with colours of its own, so it reads as a special
# piece beside the tier line: the names the live material files map their codes to (CustomItem.create...).
BLUEPRINTS = {
    # Vein Siphon (iron_pickaxe 3102): dark steel, a violet stone and a violet vein let into the spine
    "vein_siphon": (pickaxe, dict(TIERS["mining_pickaxe_2"], material="iron_pickaxe", cmd=3102,
                                  haft="#4a3326", grip="#3a2f4f", grip_d="#262036", trim="#b9bfcc", pommel="#b9bfcc",
                                  head="#7d8796", head_d="#535b69", bit="#e3d4ff", gem="#a35bff", gem_glow=0.35,
                                  inlay="#b98cff", inlay_glow=0.3, bits=(3, 2))),
    # Canopy Cleaver (iron_axe 3112): a broad pale-green blade, green leather, a leaf-green stone
    "canopy_cleaver": (axe, dict(TIERS["mining_pickaxe_2"], material="iron_axe", cmd=3112,
                                 haft="#6b4a2e", grip="#2f5a35", grip_d="#1f3d24", trim="#c9b27e", pommel="#c9b27e",
                                 head="#a9b8a4", head_d="#73836f", bit="#eef7e6", gem="#5fd36a", gem_glow=0.25)),
    # Bounty Hoe (iron_hoe 3122, drawn as a scythe like every hoe): a golden blade on walnut
    "bounty_hoe": (scythe, dict(TIERS["mining_pickaxe_2"], material="iron_hoe", cmd=3122,
                                haft="#7a4f2e", grip="#7a3b22", grip_d="#552816", trim="#f0c75a", pommel="#f0c75a",
                                head="#e2b04a", head_d="#a8792a", bit="#fff1c2", gem="#ffcf4a", gem_glow=0.3)),
    # Tide Latch (fishing_rod 3142): a sea-blue rod, brass fittings, an aqua line
    "tide_latch": (rod, dict(TIERS["mining_pickaxe_2"], material="fishing_rod", cmd=3142, reel=3.5, line="#bff6ff",
                             haft="#2f6f9e", grip="#d8c79a", grip_d="#a8976a", trim="#e0b55a", pommel="#e0b55a",
                             head="#4fa6d8", head_d="#2f6f9e", bit="#dff7ff", gem="#3fd6e0", gem_glow=0.3)),
    # Resonance Scythe (netherite_hoe 3303): night-violet blade, lavender runes that ring, splinters over it
    "resonance_scythe": (scythe, dict(TIERS["mining_pickaxe_5"], material="netherite_hoe", cmd=3303,
                                      haft="#2a2230", grip="#4b3a6b", grip_d="#31264a", trim="#cfc3ff",
                                      pommel="#cfc3ff", head="#4a4160", head_d="#2e283f", bit="#efe8ff",
                                      tip="#b9a8ff", gem="#c7b6ff", inlay="#d9ceff", crest_col="#b9a8ff")),
}
TIERS.update({tier: row for tier, (_maker, row) in BLUEPRINTS.items()})
MAKERS.update({tier: maker for tier, (maker, _row) in BLUEPRINTS.items()})
DISPLAY_OF["tide_latch"] = rod_display


# =================================================================================================== display
def build(tier):
    """(body, atlas, atlas size, model, display's shift) of one tier, shaded and packed."""
    body = MAKERS[tier](tier)
    forge.shade(body)
    atlas, size = forge.pack(body)
    if size > 128:
        raise SystemExit("%s: atlas %d, a tool must stay at 128" % (tier, size))
    model, shift = petexport.model_json(body, body.parts[0], size, REF % tier)
    model["gui_light"] = "front"
    model["display"] = DISPLAY_OF.get(tier, display)(body, shift)
    for d in model["display"].values():
        if any(abs(v) > 80 for v in d["translation"]) or d["scale"][0] > 4:
            raise SystemExit("%s: a display value the game would clamp: %s" % (tier, d))
    return body, atlas, size, model, np.array(shift, dtype=float)


def _fit(points, rotation, fill):
    """A display entry that turns the model and makes its outline fill ``fill`` units, centred."""
    q = points @ weapons._rot(*rotation).T
    lo, hi = q.min(axis=0), q.max(axis=0)
    k = fill / max(hi[0] - lo[0], hi[1] - lo[1])
    mid = (lo + hi) / 2.0 * k
    return {"rotation": list(rotation), "translation": [round(float(-mid[0]), 2), round(float(-mid[1]), 2), 0],
            "scale": [round(float(k), 3)] * 3}


def display(body, shift):
    """weapons.display() for the hands and the ground; the slot and the item frame fitted to the outline."""
    shift = np.array(shift, dtype=float)
    lo, hi = body.bounds()
    length = float(hi[1] - lo[1])
    out = weapons.display(length, tuple(-shift), TEXEL_BLOCKS * length)
    points = []
    for c in body.parts[0].cuboids:
        m = c.local()
        for corner in forge.corners(c):
            points.append((m @ np.array([corner[0], corner[1], corner[2], 1.0]))[:3] - shift)
    points = np.array(points)
    out["gui"] = _fit(points, (0, 0, -45), SLOT_FILL)
    out["fixed"] = _fit(points, (0, 180, 45), SLOT_FILL)
    return out


# ===================================================================================================== write
def _save_atlas(atlas, path):
    """Writes the atlas unless the file there already holds the same texels (another Pillow or zlib packs the
    same picture into other bytes; an unchanged tool should not show up as changed)."""
    if os.path.exists(path):
        with Image.open(path) as old:
            if old.size == (atlas.shape[1], atlas.shape[0]) and np.array_equal(np.array(old.convert("RGBA")), atlas):
                return
    Image.fromarray(atlas, "RGBA").save(path, optimize=True)


def write():
    for folder in (MODELS, TEXTURES, REDIRECTS):
        os.makedirs(folder, exist_ok=True)
    for tier, s in TIERS.items():
        body, atlas, size, model, _shift = build(tier)
        _save_atlas(atlas, os.path.join(TEXTURES, tier + ".png"))
        with open(os.path.join(MODELS, tier + ".json"), "w", encoding="utf-8", newline="\n") as f:
            json.dump(model, f, separators=(",", ":"))
        # the name the live material file already maps the CustomModelData to: it only points at ours now
        with open(os.path.join(REDIRECTS, tier + ".json"), "w", encoding="utf-8", newline="\n") as f:
            json.dump({"parent": REF % tier}, f, separators=(",", ":"))
            f.write("\n")
        lo, hi = body.bounds()
        print("%-18s %-18s %d  %2d cuboids, atlas %3d, %.1f x %.1f texels" % (
            tier, s["material"], s["cmd"], len(body.parts[0].cuboids), size, hi[0] - lo[0], hi[1] - lo[1]))


# =================================================================================================== preview
BG = (40, 44, 56, 255)
SLOT = (139, 139, 139, 255)


def slot_view(body, model, shift, px):
    """The icon as a slot of ``px`` screen pixels shows it (drawn four times as fine, then averaged)."""
    d = model["display"]["gui"]
    m, t, k = weapons._rot(*d["rotation"]), np.array(d["translation"], dtype=float), d["scale"][0]
    f = px * 4 / 16.0
    polys = []
    for corners, colour in gun._quads(body, shift):
        v = [t + k * (m @ q) for q in corners]
        polys.append((sum(p[2] for p in v), [((8 + p[0]) * f, (8 - p[1]) * f) for p in v], colour))
    polys.sort(key=lambda p: p[0])
    img = Image.new("RGBA", (px * 4, px * 4), SLOT)
    draw = ImageDraw.Draw(img)
    for _z, pts, colour in polys:
        draw.polygon(pts, fill=colour)
    return img.resize((px, px), Image.BOX)


def _row(tiles, gap=8, bg=BG):
    h = max(t.height for t in tiles) + 2 * gap
    sheet = Image.new("RGBA", (sum(t.width for t in tiles) + gap * (len(tiles) + 1), h), bg)
    x = gap
    for t in tiles:
        sheet.alpha_composite(t.convert("RGBA"), (x, h - gap - t.height))
        x += t.width + gap
    return sheet


def _slots(body, model, shift):
    """One tile: the slot at 32 and 48 pixels as it is, and the 32 one enlarged to look at."""
    small, mid = slot_view(body, model, shift, 32), slot_view(body, model, shift, 48)
    tile = Image.new("RGBA", (128, 128 + 8 + 48), BG)
    tile.alpha_composite(small.resize((128, 128), Image.NEAREST), (0, 0))
    tile.alpha_composite(small, (8, 136))
    tile.alpha_composite(mid, (56, 136))
    return tile


def sheet_of(tier):
    """Sides, the slot and the first person of one tier."""
    body, _atlas, _size, model, shift = build(tier)
    tiles = [render.render(body, yaw=yaw, pitch=pitch, px=9, bg=BG) for yaw, pitch in
             ((-90, 6), (-55, 14), (-10, 10))]
    tiles.append(_slots(body, model, shift))
    shown = DISPLAY_OF.get(tier, display)
    first = gun.first_person(MAKERS[tier](tier), lambda sh: shown(body, sh))
    if shown is rod_display:
        # where the game starts the line while the rod is out, and a stretch of that line
        draw = ImageDraw.Draw(first)
        x, y = 480 + 0.525 * 480, 270 + 0.1 * 270
        draw.line([x, y, x - 150, y + 60], fill=(30, 30, 30, 255), width=1)
        draw.ellipse([x - 4, y - 4, x + 4, y + 4], outline=(255, 60, 60, 255))
    tiles.append(first.crop((440, 170, 960, 540)))
    return _row(tiles)


def tier_sheet(maker):
    """Every tier of one family side by side: upright, and in a slot."""
    tiles = []
    for tier in TIERS:
        if MAKERS[tier] is not maker:
            continue
        body, _atlas, _size, model, shift = build(tier)
        up = render.render(body, yaw=-18, pitch=10, px=5, bg=BG)
        slots = _slots(body, model, shift)
        top = max(215, up.height)
        tile = Image.new("RGBA", (max(up.width, 128), top + 8 + slots.height), BG)
        tile.alpha_composite(up, ((tile.width - up.width) // 2, top - up.height))
        tile.alpha_composite(slots, ((tile.width - 128) // 2, top + 8))
        tiles.append(tile)
    return _row(tiles, gap=6)


# the tiers every family shares, by the pickaxe row its colours come from (the beginner pickaxe has no others)
SET_ROWS = ("simple_pickaxe", "mining_pickaxe", "mining_pickaxe_2", "mining_pickaxe_3", "mining_pickaxe_4",
            "mining_pickaxe_5")


def set_sheet():
    """Every family under every tier, as one set: a row per family, upright above, the 48 px slot below."""
    cell_w, up_h, slot = 120, 190, 96
    families = list(FAMILIES.values())
    sheet = Image.new("RGBA", (8 + cell_w * len(SET_ROWS), 8 + (up_h + slot + 12) * len(families)), BG)
    for j, maker in enumerate(families):
        for i, row in enumerate(SET_ROWS):
            colours = tuple(TIERS[row][k] for k in ("head", "grip", "trim"))
            tier = next((t for t in TIERS if MAKERS[t] is maker
                         and tuple(TIERS[t][k] for k in ("head", "grip", "trim")) == colours), None)
            if tier is None:
                continue
            body, _atlas, _size, model, shift = build(tier)
            up = render.render(body, yaw=-18, pitch=10, px=4, bg=BG)
            icon = slot_view(body, model, shift, 48).resize((slot, slot), Image.NEAREST)
            x, y = 8 + i * cell_w, 8 + j * (up_h + slot + 12)
            sheet.alpha_composite(up, (x + (cell_w - 8 - up.width) // 2, y + max(0, up_h - up.height)))
            sheet.alpha_composite(icon, (x + (cell_w - 8 - slot) // 2, y + up_h + 4))
    return sheet


def preview(out, only=None):
    os.makedirs(out, exist_ok=True)
    for tier in only or (MASTER,):
        path = os.path.join(out, "tool_%s.png" % tier)
        sheet_of(tier).save(path)
        print(path)
    for family, maker in ({} if only else FAMILIES).items():
        path = os.path.join(out, "%s_tiers.png" % family)
        sheet = tier_sheet(maker)
        sheet.save(path)
        print(path, sheet.size)
    if not only:
        path = os.path.join(out, "set.png")
        sheet = set_sheet()
        sheet.save(path)
        print(path, sheet.size)


if __name__ == "__main__":
    mode = sys.argv[1] if len(sys.argv) > 1 else "preview"
    if mode == "preview":
        preview(sys.argv[2], sys.argv[3].split(",") if len(sys.argv) > 3 else None)
    elif mode == "write":
        write()
    else:
        raise SystemExit(__doc__)
