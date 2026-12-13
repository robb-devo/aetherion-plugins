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
    model["display"] = display(body, shift)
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
def write():
    for folder in (MODELS, TEXTURES, REDIRECTS):
        os.makedirs(folder, exist_ok=True)
    for tier, s in TIERS.items():
        body, atlas, size, model, _shift = build(tier)
        Image.fromarray(atlas, "RGBA").save(os.path.join(TEXTURES, tier + ".png"), optimize=True)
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
    first = gun.first_person(MAKERS[tier](tier), lambda sh: display(body, sh))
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


if __name__ == "__main__":
    mode = sys.argv[1] if len(sys.argv) > 1 else "preview"
    if mode == "preview":
        preview(sys.argv[2], sys.argv[3].split(",") if len(sys.argv) > 3 else None)
    elif mode == "write":
        write()
    else:
        raise SystemExit(__doc__)
