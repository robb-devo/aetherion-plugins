"""The Exile bosses, one kit each (see exile.py): what every box of their rigs is, and everything they throw."""
import math
import os
import re

import numpy as np

import bossforge
import exile
from exile import Kit, chamfer, spike, ball, lump, band, rel, rig_pieces, rest, n3, smooth3

EMBER = ["#8a2408", "#c8400c", "#f07818", "#ffb53a", "#ffe9a0"]
SRC = os.path.join(bossforge.REPO, "BossEngine", "src", "main", "java", "de", "aetherion", "bossengine")
NOT_BLOCKS = {"air", "barrier", "water", "lava", "fire", "end_gateway"}
# What Nihil tears out of the Last Seed stays what it was in the world: the island's own plants and fences.
PLANTS = {"short_grass", "tall_grass", "sugar_cane", "poppy", "dandelion", "cornflower", "oxeye_daisy", "azure_bluet",
          "dead_bush", "sweet_berry_bush", "lily_pad", "cactus", "crimson_fungus", "chorus_flower", "brain_coral",
          "oak_sign", "deepslate_brick_wall", "stone_brick_wall", "oak_fence", "torch", "sculk_shrieker", "ender_eye"}


def materials(*paths):
    """Every material the named sources show: each gets the boss's own version of it."""
    found = set()
    for p in paths:
        full = os.path.join(SRC, p)
        files = []
        if os.path.isdir(full):
            for root, _dirs, names in os.walk(full):
                files += [os.path.join(root, n) for n in names if n.endswith(".java")]
        else:
            files.append(full)
        for f in files:
            with open(f, encoding="utf-8") as fh:
                found.update(m.lower() for m in re.findall(r"Material\.([A-Z][A-Z_0-9]+)", fh.read()))
    return sorted(found - NOT_BLOCKS)


def terrain():
    """The ground of the Last Seed: what is torn out of it stays the block it was (it is the island, not the boss)."""
    return {m for m, (kind, _c, _o) in exile.LOOKS.items() if kind in ("earth", "leaf", "wood")} | {
        "stone", "cobblestone", "andesite", "tuff", "stone_bricks", "cracked_stone_bricks", "packed_ice", "blue_ice",
        "netherrack", "hay_block"}


def matter_for(kit, names, skip=()):
    """The boss's own version of every plain block its code shows (what has no look anywhere is left out and
    said: it stays the block until someone paints it)."""
    missing = []
    for m in names:
        if m in skip:
            continue
        if m in kit.looks or m in exile.LOOKS:
            kit.matter(m)
        else:
            missing.append(m)
    return missing


# ================================================================================================ Aetherion
def aetherion():
    """The Ashen Sovereign: a hide of black scales with embers in the seams, a belly of fire, horns of ash."""
    b = Kit("aetherion", ppu=9.0, cap=26.0)
    b.look("blackstone", "scale", ["#2e2932", "#1a171e", "#4a4353", EMBER], vein=0.6)
    b.look("polished_blackstone", "scale", ["#262229", "#141217", "#3d3745", EMBER], vein=0.72)
    b.look("basalt", "bone", ["#4a4048", "#2a242a"])
    b.look("bone_block", "bone", ["#e6dcc0", "#b0a27e"])
    b.look("black_stained_glass", "glass", [["#1a0e12", "#2e1418", "#4a1c1c", "#7a2a14", "#e06a1e"]], alpha=215)
    b.look("magma_block", "molten", ["#2a1410", "#3d1a12", EMBER], hot=0.12)
    tip = b.mat("magma_block")

    dark = b.mat("polished_blackstone")
    hide = b.mat("blackstone")
    bone = b.mat("bone_block")
    fire = b.mat("magma_block")
    BODY = {0, 6, 9, 12, 15, 49, 51, 53, 55}

    def shape(i, e, part, f):
        g = e["group"]
        if i == 18:                      # the skull: brow ridges over the eyes, a crest, cheek plates
            chamfer(part, f, hide)
            for sx_ in (-1, 1):
                rel(part, f, "brow%d" % sx_, (sx_ * 0.2, 0.28, 0.02, sx_ * 0.56, 0.6, 0.52), dark)
                rel(part, f, "cheek%d" % sx_, (sx_ * 0.44, -0.4, -0.3, sx_ * 0.58, 0.1, 0.3), dark)
            rel(part, f, "crest", (-0.12, 0.44, -0.5, 0.12, 0.68, 0.3), dark)
            rel(part, f, "crest2", (-0.07, 0.6, -0.56, 0.07, 0.82, -0.1), b.mat("basalt"))
            return True
        if i == 19:                      # the snout: it narrows, two nostrils that burn, the upper teeth
            chamfer(part, f, dark)
            rel(part, f, "nose", (-0.36, -0.34, 0.5, 0.36, 0.34, 0.66), dark)
            rel(part, f, "ridge", (-0.1, 0.44, -0.5, 0.1, 0.62, 0.6), hide)
            for sx_ in (-1, 1):
                rel(part, f, "nostril%d" % sx_, (sx_ * 0.14, 0.2, 0.64, sx_ * 0.3, 0.36, 0.7), fire)
                for j, z in enumerate((-0.42, -0.2, 0.02, 0.24, 0.44)):
                    rel(part, f, "tooth%d_%d" % (sx_, j), (sx_ * 0.36, -0.86 + 0.08 * (j % 2), z, sx_ * 0.47, -0.46, z + 0.1), bone)
            return True
        if i == 31:                      # the jaw: a chin of ash, the lower teeth
            chamfer(part, f, hide)
            rel(part, f, "chin", (-0.3, -0.72, 0.3, 0.3, -0.4, 0.56), dark)
            for sx_ in (-1, 1):
                for j, z in enumerate((-0.3, -0.12, 0.06, 0.24)):
                    rel(part, f, "tooth%d_%d" % (sx_, j), (sx_ * 0.36, 0.44, z, sx_ * 0.48, 1.0 - 0.14 * (j % 2), z + 0.07), bone)
            return True
        if i in BODY:                    # a segment of the body: plates of the back that overlap like armour
            chamfer(part, f, hide)
            n = 3 if f[2] >= 16 else 2
            for j in range(n):
                z0 = -0.5 + j / n
                rel(part, f, "plate%d" % j, (-0.34, 0.42, z0 + 0.04, 0.34, 0.58, z0 + 1.0 / n - 0.06), dark)
                rel(part, f, "flank_l%d" % j, (0.44, -0.12, z0 + 0.1, 0.57, 0.3, z0 + 1.0 / n - 0.12), dark)
                rel(part, f, "flank_r%d" % j, (-0.57, -0.12, z0 + 0.1, -0.44, 0.3, z0 + 1.0 / n - 0.12), dark)
            return True
        if g == "leg" and f[1] > f[2]:   # a thigh: the knee, a spur behind it
            chamfer(part, f, hide)
            rel(part, f, "knee", (-0.6, -0.18, 0.3, 0.6, 0.12, 0.66), dark)
            rel(part, f, "spur", (-0.16, 0.1, -0.86, 0.16, 0.34, -0.44), b.mat("basalt"))
            return True
        if g == "wing":                  # the arm of a wing: knuckles
            chamfer(part, f, dark)
            for j, x in enumerate((-0.36, 0.0, 0.36)):
                rel(part, f, "knuckle%d" % j, (x - 0.03, -0.78, -0.76, x + 0.03, 0.78, 0.76), hide)
            return True
        if g in ("horn", "claw", "spine"):
            axis = int(np.argmax(f))
            # a spine leans back, a claw points forward and down, a horn sweeps back: the far end is the thin one
            sign = 1
            if g == "horn" and axis == 2:
                sign = -1
            if g == "claw" and axis == 2:
                sign = 1
            spike(part, f, b.mat(e["mat"]), axis=axis, sign=sign, steps=4, tip=tip if g != "claw" else None,
                  sharp=0.2)
            return True
        if g == "fang":
            spike(part, f, b.mat(e["mat"]), axis=1, sign=-1 if e["c"][1] > 0 else 1, steps=3, sharp=0.25)
            return True
        if g == "eye":
            k = b.mat("shroomlight")
            part.add("ball", (-f[0] / 2, -f[1] / 2, -f[2] / 2, f[0] / 2, f[1] / 2, f[2] / 2), **k)
            v = b.mat("black_concrete")
            part.add("slit", (f[0] / 2 - 0.2, -f[1] / 2 - 0.1, -f[2] * 0.12, f[0] / 2 + 0.3, f[1] / 2 + 0.1, f[2] * 0.12), **v)
            part.add("slit2", (-f[0] / 2 - 0.3, -f[1] / 2 - 0.1, -f[2] * 0.12, -f[0] / 2 + 0.2, f[1] / 2 + 0.1, f[2] * 0.12), **v)
            return True
        if g == "membrane":
            k = b.mat("black_stained_glass")
            part.add("skin", (-f[0] / 2, -f[1] / 2, -f[2] / 2, f[0] / 2, f[1] / 2, f[2] / 2), **k)
            for j, x in enumerate((-0.42, -0.14, 0.14, 0.42)):
                part.add("rib%d" % j, (x * f[0] - 0.5, -f[1] / 2 - 0.4, -f[2] / 2, x * f[0] + 0.5, f[1] / 2 + 0.4, f[2] / 2), **dark)
            return True
        return False

    rig_pieces(b, "aetherion", shape=shape, fine={18: 1.6, 19: 1.6, 31: 1.6})
    missing = matter_for(b, materials("instance/AshenSovereignDirector.java", "instance/SovereignBody.java"),
                         skip=("netherite_helmet", "netherite_chestplate", "netherite_leggings", "netherite_boots",
                               "netherite_sword", "wither_skeleton_skull", "chest", "bamboo", "copper", "redstone"))
    b.missing = missing
    return b


# ================================================================================================ Seraphine
def saint():
    """The Hanging Saint: a porcelain doll on gold joints, silk and lace, red behind the eyes. And the Hand."""
    b = Kit("saint", ppu=40.0, cap=26.0)
    b.look("smooth_quartz", "porcelain", ["#efe8dc", "#b9ab98"])
    b.look("white_glazed_terracotta", "porcelain", ["#f4eee6", "#c9b7a2"])
    b.look("white_concrete", "porcelain", ["#f6f1e8", "#cdbba6"])
    b.look("silk_a", "cloth", ["#efe9df", "#c1b6a4", "#ffffff"])
    b.look("silk_b", "cloth", ["#e4d9c6", "#b3a388", "#f7f0e2"])
    b.look("gold_block", "metal", ["#e6b23a", "#a06c18", "#ffe58a"])
    b.look("iron_block", "metal", ["#cfd3da", "#868b96", "#f6f8fb"], rivets=False)
    b.look("white_stained_glass", "glass", [["#b9ab98", "#d9cdbb", "#efe8dc", "#fbf7ee", "#ffffff"]], alpha=150)
    b.look("redstone_block", "light", [["#5e0808", "#9c1010", "#da1e1e", "#ff5a4a", "#ffb4a4"]])
    b.look("red_concrete", "light", [["#5e1010", "#8c1a1a", "#b42626", "#cc3a34", "#e06a5e"]])
    b.look("hair", "metal", ["#d4a02e", "#8e5e12", "#f7d774"], rivets=False)
    blush = b.ramp(exile.ramp("#e9a9a0", noise=0.0))
    lid = b.ramp(exile.ramp("#cdbba6", noise=0.0))
    brow = b.ramp(exile.ramp("#8e5e12", noise=0.0))
    q = b.mat("smooth_quartz")
    gold = b.mat("gold_block")
    hair = b.mat("hair")

    def shape(i, e, part, f):
        g = e["group"]
        if i == 8:                       # her head: a cap of painted gold hair, a bun, two curls by the cheeks
            chamfer(part, f, q)
            rel(part, f, "cap", (-0.54, 0.3, -0.56, 0.54, 0.58, 0.42), hair)
            rel(part, f, "back", (-0.54, -0.2, -0.58, 0.54, 0.36, -0.36), hair)
            rel(part, f, "bun", (-0.22, 0.5, -0.5, 0.22, 0.82, -0.08), hair)
            for sx_ in (-1, 1):
                rel(part, f, "curl%d" % sx_, (sx_ * 0.5, -0.5, 0.06, sx_ * 0.62, 0.34, 0.3), hair)
                rel(part, f, "curl_tip%d" % sx_, (sx_ * 0.5, -0.7, 0.1, sx_ * 0.6, -0.48, 0.26), hair)
            return True
        if i == 10:                      # her face: painted, see _face
            part.add("face", (-f[0] / 2, -f[1] / 2, -f[2] / 2, f[0] / 2, f[1] / 2, f[2] / 2), tag="face", mat=b.mat("white_concrete")["mat"])
            return True
        if g == "skirt":                 # a panel of her skirt: silk in folds, lace at the hem
            k = b.mat("silk_a" if e["mat"] == "white_wool" else "silk_b")
            part.add("panel", (-f[0] / 2, -f[1] / 2, -f[2] / 2, f[0] / 2, f[1] / 2, f[2] / 2), **k)
            for j in range(4):
                x0 = -0.5 + j * 0.25
                rel(part, f, "lace%d" % j, (x0 + 0.04, -0.58, -0.5, x0 + 0.21, -0.5, 0.5), b.mat("white_stained_glass"))
            return True
        if g == "needle" and e["mat"] == "iron_block":      # her needle: long, an eye at the top, a point that glints
            spike(part, f, b.mat("iron_block"), axis=1, sign=-1, steps=5, base=1.0, sharp=0.25)
            rel(part, f, "eye_l", (-1.1, 0.44, -0.5, -0.5, 0.5, 0.5), gold)
            rel(part, f, "eye_r", (0.5, 0.44, -0.5, 1.1, 0.5, 0.5), gold)
            rel(part, f, "eye_t", (-1.1, 0.5, -0.5, 1.1, 0.515, 0.5), gold)
            return True
        if g == "veil":                  # her veil: lace, heavier at the hem
            k = b.mat("white_stained_glass")
            part.add("veil", (-f[0] / 2, -f[1] / 2, -f[2] / 2, f[0] / 2, f[1] / 2, f[2] / 2), **k)
            rel(part, f, "hem", (-0.52, -0.5, -0.7, 0.52, -0.46, 0.7), gold)
            return True
        if g == "joint":                 # a ball joint
            ball(part, "j", min(f) / 2.0, gold, layers=3)
            return True
        if g == "body" and e["mat"] == "smooth_quartz" and f[1] > f[0] * 1.8:   # a limb: turned porcelain
            chamfer(part, f, q, cut=max(0.8, f[0] * 0.22))
            return True
        return False

    rig_pieces(b, "saint", shape=shape, fine={8: 1.3, 10: 1.5})

    @b.paint
    def _face(P):
        if P.tag != "face" or P.face.dir != "south":
            return
        fx_ = (P.u + 0.5) / P.w - 0.5
        fy_ = 0.5 - (P.v + 0.5) / P.h
        side = np.abs(np.abs(fx_) - 0.25)
        P.set((side < 0.14) & (np.abs(fy_ - 0.1) < 0.09), lid)                 # the hollows her eyes sit in
        P.set((side < 0.15) & (np.abs(fy_ - 0.26) < 0.025), brow)              # brows, thin and painted
        P.set((np.abs(np.abs(fx_) - 0.3) < 0.1) & (np.abs(fy_ + 0.14) < 0.07), blush)
        P.set((np.abs(fx_) < 0.035) & (fy_ > -0.12) & (fy_ < 0.08), lid)       # the shadow of her nose
        P.set((np.abs(fx_) < 0.5) & (fy_ < -0.44), lid)                        # under the chin
        P.light += 0.06

    # ---- the Hand: marble the colour of sand, a gold cuff and a ring, nails
    b.look("smooth_sandstone", "porcelain", ["#dfd2ab", "#a8966a"])
    stone = b.mat("smooth_sandstone")
    nail = b.mat("white_concrete")
    TIPS = {7, 10, 14, 17, 19}

    def hand_shape(i, e, part, f):
        g = e["group"]
        if g == "finger":
            chamfer(part, f, stone, cut=max(0.8, f[0] * 0.2))
            rel(part, f, "knuckle", (-0.56, 0.36, -0.56, 0.56, 0.52, 0.56), stone)
            if i in TIPS:
                rel(part, f, "nail", (-0.34, -0.5, 0.42, 0.34, -0.05, 0.6), nail)
            return True
        if i == 3:                       # the palm: the lines of it
            chamfer(part, f, stone)
            rel(part, f, "heel", (-0.5, 0.3, 0.3, 0.5, 0.5, 0.62), stone)
            rel(part, f, "line_a", (-0.4, 0.05, 0.5, 0.4, 0.09, 0.53), b.mat("gold_block"))
            rel(part, f, "line_b", (-0.3, -0.2, 0.5, 0.36, -0.16, 0.53), b.mat("gold_block"))
            return True
        return False

    rig_pieces(b, "hand", prefix="h", shape=hand_shape, ppu=5.0, loose=True)
    b.missing = matter_for(b, materials("instance/saint", "loot/SeraphineMusicBox.java"), skip=("skeleton_skull",))
    # Her audience (StageDressing): every seat holds the head of a doll that never got a body. The face is on +z.
    dark = b.mat("black_concrete")
    red = b.mat("redstone_block")
    head = b.cube("head", 16.0)
    head.add("skull", (-5, -5, -5, 5, 5, 5), **q)
    head.add("crown", (-4, 5, -4, 4, 6, 4), **q)
    head.add("jaw", (-3.4, -6.4, -2.6, 3.4, -5, 4.4), **q)
    head.add("neck", (-1.4, -8, -1.4, 1.4, -6.2, 1.4), **gold)
    head.add("hair", (-5.5, 2.4, -5.6, 5.5, 5.6, 1.2), **hair)
    head.add("hair_back", (-5.5, -3.4, -5.6, 5.5, 2.6, -3.4), **hair)
    for sx_ in (-1, 1):
        x0, x1 = (1.3, 3.5) if sx_ > 0 else (-3.5, -1.3)
        head.add("eye%d" % sx_, (x0, -0.6, 4.8, x1, 1.6, 5.3), **dark)
        xp0, xp1 = (2.0, 2.8) if sx_ > 0 else (-2.8, -2.0)
        head.add("pupil%d" % sx_, (xp0, 0.1, 5.2, xp1, 0.9, 5.5), **red)
    head.add("mouth", (-1.2, -3.4, 4.8, 1.2, -2.8, 5.2), **red)
    head.add("crack_a", (2.4, 1.6, 4.9, 2.9, 5, 5.2), **dark)
    head.add("crack_b", (2.9, 3.2, 4.9, 4.4, 3.7, 5.2), **dark)
    return b


# ================================================================================================ the Unbroken
def unbroken():
    """The statue that kneels on the plaza of the Last Seed: bedrock, carved, a seam of violet where it broke,
    and on its head the layers of the world it carried, grass on top."""
    b = Kit("unbroken", ppu=7.0, cap=26.0)
    VIOLET = ["#4a1f9a", "#6a2fd0", "#8d4dff", "#b98aff", "#e6d4ff"]
    b.look("bedrock", "stone", ["#3a3a40", "#222226", "#55555e", VIOLET], vein=0.74)
    b.look("deepslate_tiles", "stone", ["#2e2e34", "#1c1c20", "#45454e"])
    b.look("polished_deepslate", "stone", ["#44444c", "#2a2a30", "#5e5e68"])
    b.look("polished_blackstone", "stone", ["#34303c", "#211e27", "#514b5e"])
    b.look("obsidian", "crystal", ["#1a1426", "#0e0a16", VIOLET], vein=0.07)
    b.look("crying_obsidian", "light", [VIOLET])
    rock = b.mat("bedrock")
    tile = b.mat("deepslate_tiles")
    obs = b.mat("obsidian")
    glow = b.mat("crying_obsidian")
    leaf = b.mat("oak_leaves")

    def shape(i, e, part, f):
        g = e["group"]
        if i == 12:                      # the helm: a brow, cheek guards, a crest
            chamfer(part, f, rock)
            rel(part, f, "brow", (-0.56, 0.12, 0.3, 0.56, 0.34, 0.6), tile)
            for sx_ in (-1, 1):
                rel(part, f, "cheek%d" % sx_, (sx_ * 0.4, -0.5, 0.2, sx_ * 0.58, 0.14, 0.58), tile)
            rel(part, f, "crest", (-0.1, 0.3, -0.56, 0.1, 0.6, 0.5), obs)
            return True
        if i == 5:                       # the breastplate: a carved frame, the sign of the seed in it
            chamfer(part, f, b.mat("polished_deepslate"))
            rel(part, f, "frame_t", (-0.5, 0.36, 0.5, 0.5, 0.5, 0.9), tile)
            rel(part, f, "frame_b", (-0.5, -0.5, 0.5, 0.5, -0.36, 0.9), tile)
            rel(part, f, "frame_l", (-0.5, -0.5, 0.5, -0.4, 0.5, 0.9), tile)
            rel(part, f, "frame_r", (0.4, -0.5, 0.5, 0.5, 0.5, 0.9), tile)
            rel(part, f, "seed", (-0.1, -0.16, 0.5, 0.1, 0.2, 1.0), glow)
            return True
        if i in (20, 32):                # a shoulder: a rim, three studs
            chamfer(part, f, rock)
            rel(part, f, "rim", (-0.56, 0.3, -0.56, 0.56, 0.46, 0.56), tile)
            for j, z in enumerate((-0.3, 0.0, 0.3)):
                rel(part, f, "stud%d" % j, (-0.1, 0.46, z - 0.08, 0.1, 0.64, z + 0.08), obs)
            return True
        if i in (25, 37):                # a fist: the knuckles
            chamfer(part, f, rock)
            for j, x in enumerate((-0.36, -0.12, 0.12, 0.36)):
                rel(part, f, "knuckle%d" % j, (x - 0.1, -0.56, 0.3, x + 0.1, -0.2, 0.6), tile)
            return True
        if i == 19:                      # the top of the crown: grass, and what still grows
            chamfer(part, f, b.mat("grass_block"))
            for j, (x, z, hgt) in enumerate(((-0.3, -0.2, 0.9), (0.24, 0.26, 1.2), (0.1, -0.34, 0.7), (-0.2, 0.3, 0.8))):
                rel(part, f, "tuft%d" % j, (x - 0.07, 0.5, z - 0.07, x + 0.07, 0.5 + hgt, z + 0.07), leaf)
            return True
        if g in ("seam", "visor", "crack", "armcrack0", "armcrack1"):
            part.add("glow", (-f[0] / 2, -f[1] / 2, -f[2] / 2, f[0] / 2, f[1] / 2, f[2] / 2), **glow)
            return True
        return False

    rig_pieces(b, "unbroken", shape=shape, fine={12: 1.3, 5: 1.2})
    b.missing = matter_for(b, materials("instance/worldeater"), skip=PLANTS | terrain())
    b.ground = sorted(PLANTS | terrain() | set(b.missing))       # the ores and stones in the island's ground
    return b


# ================================================================================================ Nihil
def nihil():
    """The World Eater: a head of void with stars in it, plates of obsidian, horns of amethyst, eyes that open."""
    b = Kit("nihil", ppu=6.0, cap=26.0)
    VIOLET = ["#4a1f9a", "#6a2fd0", "#8d4dff", "#b98aff", "#e6d4ff"]
    b.look("sculk", "void", ["#120c1e", "#08050f", VIOLET, ["#2a1650", "#3d2175", "#5a34a8", "#7a4fd0", "#a886e8"]], stars=0.05)
    b.look("black_concrete", "void", ["#0a0812", "#040308", VIOLET], stars=0.02)
    b.look("obsidian", "crystal", ["#1c1530", "#0f0a1c", VIOLET], vein=0.07)
    b.look("crying_obsidian", "light", [VIOLET])
    b.look("pointed_dripstone", "bone", ["#d9cfe8", "#9484b4"])
    b.look("amethyst_cluster", "crystal", ["#7a55c8", "#4f3196", ["#9a72e6", "#b894f6", "#d2b8ff", "#eadcff", "#ffffff"]], vein=0.16)
    b.look("purple_stained_glass", "glass", [["#3a1a7a", "#5a2fb0", "#7a4de0", "#a47aff", "#d9c4ff"]], alpha=150)
    b.look("ender_eye", "light", [["#2a0f5a", "#5a22b8", "#9a5aff", "#d2b0ff", "#ffffff"]])
    skin = b.mat("sculk")
    plate = b.mat("obsidian")
    glow = b.mat("crying_obsidian")
    fang = b.mat("pointed_dripstone")
    dark = b.mat("black_concrete")
    iris = b.mat("ender_eye")

    def shape(i, e, part, f):
        g = e["group"]
        if g == "fang":
            spike(part, f, fang, axis=1, sign=1 if e["bone"] == 2 else -1, steps=4, sharp=0.18)
            return True
        if g == "horn":
            spike(part, f, b.mat("amethyst_cluster"), axis=1, sign=1, steps=5, sharp=0.14, bend=(0.0, -0.5))
            return True
        if g in ("eye", "browEye"):      # an eye: a lid of void, an iris that burns, a slit
            r_ = f[0] / 2.0
            part.add("lid_x", (-r_, -r_ * 0.62, -f[2] / 2, r_, r_ * 0.62, f[2] / 2), **dark)
            part.add("lid_y", (-r_ * 0.62, -r_, -f[2] / 2 + 0.02, r_ * 0.62, r_, f[2] / 2 - 0.02), **dark)
            part.add("iris_x", (-r_ * 0.74, -r_ * 0.44, -f[2] / 2, r_ * 0.74, r_ * 0.44, f[2] / 2 + 0.3), **iris)
            part.add("iris_y", (-r_ * 0.44, -r_ * 0.74, -f[2] / 2, r_ * 0.44, r_ * 0.74, f[2] / 2 + 0.28), **iris)
            part.add("slit", (-r_ * 0.12, -r_ * 0.66, -f[2] / 2, r_ * 0.12, r_ * 0.66, f[2] / 2 + 0.5), **dark)
            return True
        if g == "fin":
            k = b.mat("purple_stained_glass")
            part.add("skin", (-f[0] / 2, -f[1] / 2, -f[2] / 2, f[0] / 2, f[1] / 2, f[2] / 2), **k)
            for j, y in enumerate((-0.36, -0.1, 0.16, 0.4)):
                rel(part, f, "rib%d" % j, (-0.8, y - 0.025, -0.5, 0.8, y + 0.025, 0.5), plate)
            return True
        if i == 4:                       # the skull: plates over the brow, a ridge down the middle
            chamfer(part, f, skin)
            rel(part, f, "ridge", (-0.08, 0.44, -0.5, 0.08, 0.62, 0.5), plate)
            for sx_ in (-1, 1):
                rel(part, f, "temple%d" % sx_, (sx_ * 0.3, 0.3, -0.5, sx_ * 0.54, 0.54, -0.1), plate)
            return True
        if i == 6:                       # the snout: it narrows, slits that glow
            chamfer(part, f, skin)
            rel(part, f, "bridge", (-0.14, 0.4, -0.5, 0.14, 0.58, 0.5), plate)
            for sx_ in (-1, 1):
                for j, z in enumerate((-0.2, 0.06, 0.3)):
                    rel(part, f, "gill%d_%d" % (sx_, j), (sx_ * 0.5, -0.1, z, sx_ * 0.54, 0.24, z + 0.1), glow)
            return True
        if i == 36:                      # the jaw: a keel under it
            chamfer(part, f, skin)
            rel(part, f, "keel", (-0.12, -0.72, -0.4, 0.12, -0.46, 0.46), plate)
            return True
        if g in ("glow", "mouth"):
            part.add("glow", (-f[0] / 2, -f[1] / 2, -f[2] / 2, f[0] / 2, f[1] / 2, f[2] / 2), **glow)
            return True
        return False

    rig_pieces(b, "nihil", shape=shape, fine={29: 1.6, 30: 1.6, 31: 1.6, 32: 1.6, 33: 1.6, 34: 1.6, 35: 1.6})
    b.missing = matter_for(b, materials("instance/worldeater"), skip=PLANTS | terrain())
    # The vault the Last Seed leaves (loot/WorldEaterBonusChest): a little piece of world grows in it, and that
    # stays the blocks of the world; its light, its frame, its heart and the eye Nihil could not eat are his.
    b.look("sculk_catalyst", "void", ["#0c1a24", "#06101a", ["#0e4a58", "#16808c", "#2ad6cc", "#9af6ee", "#ffffff"]])
    world = PLANTS | terrain() | {"bedrock", "deepslate", "diamond_ore", "iron_ore", "emerald_ore", "oak_sapling"}
    b.missing += matter_for(b, materials("loot/WorldEaterBonusChest.java"), skip=world)
    b.ground = sorted(world | set(b.missing))
    tooth = b.prop("fang", (8.0, 24.0, 8.0))
    spike(tooth, (8.0, 24.0, 8.0), fang, axis=1, sign=1, steps=6, sharp=0.1, bend=(0.0, 0.5), tip=glow)
    eye = b.cube("eye", 16.0)
    ball(eye, "s", 6.0, b.mat("black_concrete"), layers=5)
    for sz_ in (-1, 1):
        z0, z1 = (5.2, 6.4) if sz_ > 0 else (-6.4, -5.2)
        eye.add("iris%d" % sz_, (-2.8, -2.8, z0, 2.8, 2.8, z1), **b.mat("amethyst_block"))
        z0, z1 = (6.2, 7.0) if sz_ > 0 else (-7.0, -6.2)
        eye.add("pupil%d" % sz_, (-0.9, -2.2, z0, 0.9, 2.2, z1), **b.mat("crying_obsidian"))
    return b


# ================================================================================================ Helios
def helios():
    """The Herald, a warden in sun-steel and gold with a star in his chest, and Helios himself: a mask that weeps
    gold, a heart of three suns, rings and blades."""
    b = Kit("helios", ppu=40.0, cap=26.0)
    b.look("netherite_block", "metal", ["#3a3542", "#201c26", "#5e566c"])
    b.look("polished_blackstone", "stone", ["#2c2832", "#1a171f", "#454052"])
    b.look("chiseled_polished_blackstone", "metal", ["#34303c", "#1e1b24", "#524b60"], etch=True)
    b.look("gold_block", "metal", ["#efbe3c", "#a8741c", "#fff0a0"])
    b.look("smooth_quartz", "porcelain", ["#f3ecdc", "#c2b08c"])
    b.look("calcite", "porcelain", ["#e9e2d2", "#b5a688"])
    b.look("white_concrete", "light", [["#e9c46a", "#f6de9c", "#fff3cf", "#fffbee", "#ffffff"]])
    b.look("blade_hot", "light", [["#f0a030", "#ffd070", "#fff0c0", "#fffaf0", "#ffffff"]])
    steel = b.mat("netherite_block")
    dark = b.mat("polished_blackstone")
    gold = b.mat("gold_block")
    quartz = b.mat("smooth_quartz")
    sun = b.mat("ochre_froglight")
    white = b.mat("white_concrete")

    def body(name, size, at, **kw):
        return b.piece(name, size, at=rest(at), **kw), None

    def P(name, size, at):
        part = b.piece(name, size, at=rest(at))
        return part, b.frames[name]

    # ---- the Herald (rest: standing, +z is his front)
    p, f = P("h_pelvis", (0.62, 0.28, 0.4), (0, 1.42, 0))
    chamfer(p, f, dark)
    rel(p, f, "belt", (-0.54, 0.1, -0.56, 0.54, 0.4, 0.56), gold)
    rel(p, f, "buckle", (-0.14, -0.1, 0.5, 0.14, 0.5, 0.74), sun)
    p, f = P("h_abdomen", (0.55, 0.42, 0.36), (0, 1.76, 0))
    chamfer(p, f, b.mat("chiseled_polished_blackstone"))
    for j, y in enumerate((-0.3, 0.0, 0.3)):
        rel(p, f, "lame%d" % j, (-0.54, y - 0.1, -0.54, 0.54, y + 0.06, 0.56), steel)
    p, f = P("h_chest", (0.92, 0.62, 0.5), (0, 2.25, 0))
    chamfer(p, f, steel)
    rel(p, f, "collar", (-0.36, 0.42, -0.4, 0.36, 0.6, 0.46), gold)
    for sx_ in (-1, 1):
        rel(p, f, "pect%d" % sx_, (sx_ * 0.08, -0.12, 0.5, sx_ * 0.46, 0.36, 0.62), steel)
        rel(p, f, "rib%d" % sx_, (sx_ * 0.12, -0.42, 0.5, sx_ * 0.44, -0.3, 0.58), gold)
    rel(p, f, "spine", (-0.06, -0.5, -0.62, 0.06, 0.5, -0.5), gold)
    p, f = P("h_coreframe", (0.42, 0.42, 0.08), (0, 2.28, 0.27))
    for nm, bx in (("t", (-0.5, 0.3, -0.5, 0.5, 0.5, 0.5)), ("b", (-0.5, -0.5, -0.5, 0.5, -0.3, 0.5)),
                   ("l", (-0.5, -0.5, -0.5, -0.3, 0.5, 0.5)), ("r", (0.3, -0.5, -0.5, 0.5, 0.5, 0.5))):
        rel(p, f, "bar_" + nm, bx, gold)
    for j, (x, y) in enumerate(((-0.5, -0.5), (0.5, -0.5), (-0.5, 0.5), (0.5, 0.5))):
        rel(p, f, "stud%d" % j, (x - 0.12, y - 0.12, -0.6, x + 0.12, y + 0.12, 0.9), gold)
    p, f = P("h_core", (0.28, 0.28, 0.12), (0, 2.28, 0.3))
    rel(p, f, "disc_x", (-0.5, -0.3, -0.5, 0.5, 0.3, 0.5), sun)
    rel(p, f, "disc_y", (-0.3, -0.5, -0.48, 0.3, 0.5, 0.48), sun)
    rel(p, f, "hot", (-0.2, -0.2, -0.5, 0.2, 0.2, 0.8), white)
    p, f = P("h_head", (0.4, 0.46, 0.44), (0, 2.82, 0))
    chamfer(p, f, steel)
    rel(p, f, "brow", (-0.56, 0.1, 0.3, 0.56, 0.3, 0.6), gold)
    rel(p, f, "nasal", (-0.07, -0.4, 0.5, 0.07, 0.12, 0.62), gold)
    for sx_ in (-1, 1):
        rel(p, f, "cheek%d" % sx_, (sx_ * 0.36, -0.52, 0.1, sx_ * 0.58, -0.04, 0.58), steel)
    rel(p, f, "crest", (-0.06, 0.4, -0.56, 0.06, 0.66, 0.5), gold)
    p, f = P("h_visor", (0.3, 0.05, 0.03), (0, 2.86, 0.23))
    p.add("slit", (-f[0] / 2, -f[1] / 2, -f[2] / 2, f[0] / 2, f[1] / 2, f[2] / 2), **white)
    for s_, nm in ((-1, ""),):
        p, f = P("h_pauldron", (0.46, 0.22, 0.52), (-0.66, 2.5, 0))
        chamfer(p, f, gold)
        rel(p, f, "lame1", (-0.4, 0.4, -0.44, 0.4, 0.7, 0.44), gold)
        rel(p, f, "lame2", (-0.26, 0.66, -0.3, 0.26, 0.92, 0.3), gold)
        rel(p, f, "rim", (-0.56, -0.5, -0.56, 0.56, -0.3, 0.56), steel)
        rel(p, f, "spike", (-0.08, 0.9, -0.08, 0.08, 1.3, 0.08), gold)
    for nm, size, at, k_, cuff in (("h_upper", (0.22, 0.56, 0.22), (-0.66, 2.1, 0), dark, gold),
                                   ("h_thigh", (0.27, 0.62, 0.27), (-0.2, 1.0, 0), dark, gold),
                                   ("h_fore", (0.25, 0.54, 0.25), (-0.66, 1.55, 0), steel, gold),
                                   ("h_shin", (0.25, 0.6, 0.25), (-0.2, 0.42, 0), steel, gold)):
        p, f = P(nm, size, at)
        chamfer(p, f, k_, cut=max(0.8, f[0] * 0.2))
        rel(p, f, "cuff_t", (-0.58, 0.3, -0.58, 0.58, 0.44, 0.58), cuff)
        if nm in ("h_fore", "h_shin"):
            rel(p, f, "ridge", (-0.08, -0.4, 0.5, 0.08, 0.3, 0.64), cuff)
            rel(p, f, "cuff_b", (-0.58, -0.5, -0.58, 0.58, -0.38, 0.58), cuff)
    p, f = P("h_gauntlet", (0.27, 0.2, 0.27), (-0.66, 1.2, 0))
    chamfer(p, f, gold)
    for j, x in enumerate((-0.36, -0.12, 0.12, 0.36)):
        rel(p, f, "finger%d" % j, (x - 0.1, -0.9, 0.1, x + 0.1, -0.4, 0.5), gold)
    rel(p, f, "plate", (-0.4, 0.3, 0.3, 0.4, 0.62, 0.62), steel)
    p, f = P("h_foot", (0.24, 0.1, 0.4), (-0.2, 0.06, 0.08))
    chamfer(p, f, gold)
    rel(p, f, "toe", (-0.3, -0.5, 0.5, 0.3, 0.2, 0.72), gold)
    rel(p, f, "point", (-0.14, -0.5, 0.72, 0.14, 0.0, 0.92), gold)
    rel(p, f, "ankle", (-0.56, 0.3, -0.5, 0.56, 1.0, -0.1), steel)
    p, f = P("h_ray", (0.05, 0.34, 0.05), (0, 3.25, 0))
    spike(p, f, gold, axis=1, sign=1, steps=4, sharp=0.2, tip=white)
    # his blades: a grip, a guard that flares, a long blade of pale stone with gold in its edge
    p = b.prop("h_grip", (4.0, 12.0, 4.0))
    chamfer(p, (4.0, 12.0, 4.0), dark, cut=0.8)
    rel(p, (4.0, 12.0, 4.0), "pommel", (-0.7, -0.6, -0.7, 0.7, -0.4, 0.7), gold)
    p = b.prop("h_guard", (20.0, 4.0, 5.0))
    fg = (20.0, 4.0, 5.0)
    rel(p, fg, "bar", (-0.5, -0.3, -0.4, 0.5, 0.3, 0.4), gold)
    for sx_ in (-1, 1):
        rel(p, fg, "flare%d" % sx_, (sx_ * 0.36, -0.5, -0.5, sx_ * 0.5, 0.9, 0.5), gold)
    rel(p, fg, "gem", (-0.08, -0.4, -0.7, 0.08, 0.4, 0.7), sun)

    def blade(name, k_edge, k_core):
        fb = (8.0, 44.0, 2.0)
        p_ = b.prop(name, fb)
        steps = ((-0.5, 0.2, 0.5), (0.2, 0.36, 0.4), (0.36, 0.45, 0.26), (0.45, 0.5, 0.12))
        for j, (y0, y1, w) in enumerate(steps):
            rel(p_, fb, "edge%d" % j, (-w, y0, -0.3, w, y1 + 0.004, 0.3), k_edge)
            rel(p_, fb, "core%d" % j, (-w * 0.5, y0, -0.5, w * 0.5, y1, 0.5), k_core)
        rel(p_, fb, "fuller", (-0.06, -0.46, -0.7, 0.06, 0.3, 0.7), k_edge)

    blade("h_edge", gold, quartz)
    blade("h_edge@white_concrete", white, b.mat("blade_hot"))
    blade("r_blade", gold, quartz)

    # ---- Helios: the heart (three suns, one inside the other), eclipsed when he turns
    for name, mat_, r_, layers in (("r_heart0", "pearlescent_froglight", 8.0, 5), ("r_heart0@black_concrete", "black_concrete", 8.0, 5),
                                   ("r_heart1", "ochre_froglight", 8.0, 5), ("r_heart1@crying_obsidian", "crying_obsidian", 8.0, 5),
                                   ("r_heart2", "orange_stained_glass", 8.0, 4), ("r_heart2@purple_stained_glass", "purple_stained_glass", 8.0, 4)):
        p = b.cube(name, 16.0)
        ball(p, "s", r_, b.mat(mat_), layers=layers)
        if name.startswith("r_heart1"):
            for j, (dx, dy, dz) in enumerate(((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))):
                p.add("flare%d" % j, (dx * 7 - 1.2, dy * 7 - 1.2, dz * 7 - 1.2, dx * 11 + 1.2 * (dx == 0), dy * 11 + 1.2 * (dy == 0), dz * 11 + 1.2 * (dz == 0)) if (dx + dy + dz) > 0
                      else (dx * 11 - 1.2 * (dx == 0), dy * 11 - 1.2 * (dy == 0), dz * 11 - 1.2 * (dz == 0), dx * 7 + 1.2, dy * 7 + 1.2, dz * 7 + 1.2), **b.mat(mat_))

    # ---- his mask (the offsets are the rig's own: HeliosRig.build)
    MASK = [("smooth_quartz", 0, 0, 0, 1.3, 1.7, 0.14, 0, 0), ("calcite", -0.74, -0.05, -0.12, 0.36, 1.3, 0.12, 0, 0.55),
            ("calcite", 0.74, -0.05, -0.12, 0.36, 1.3, 0.12, 0, -0.55), ("gold_block", 0, 0.38, 0.06, 1.46, 0.16, 0.18, 0, 0),
            ("white_concrete", -0.3, 0.18, 0.09, 0.34, 0.07, 0.03, 0, 0), ("white_concrete", 0.3, 0.18, 0.09, 0.34, 0.07, 0.03, 0, 0),
            ("gold_block", -0.3, -0.18, 0.085, 0.04, 0.5, 0.03, 0, 0), ("gold_block", 0.3, -0.18, 0.085, 0.04, 0.5, 0.03, 0, 0),
            ("black_concrete", 0, -0.52, 0.08, 0.42, 0.04, 0.03, 0, 0)]
    for i_ in range(7):
        a_ = (i_ - 3) * 0.33
        ln = 1.45 - abs(i_ - 3) * 0.17
        MASK.append(("gold_block", -math.sin(a_) * (ln * 0.5 + 0.1), 0.8 + math.cos(a_) * (ln * 0.5 + 0.1), -0.1, 0.07, ln, 0.07, a_, 0))
    for i_, (mat_, x, y, z, sx_, sy_, sz_, roll, yaw) in enumerate(MASK):
        cy_, sy2 = math.cos(yaw), math.sin(yaw)
        cr, sr = math.cos(roll), math.sin(roll)
        ry = np.array([[cy_, 0, sy2], [0, 1, 0], [-sy2, 0, cy_]])
        rz = np.array([[cr, -sr, 0], [sr, cr, 0], [0, 0, 1]])
        m = np.eye(4)
        m[:3, :3] = ry @ rz
        m[:3, 3] = (x + 3.0, y + 2.2, z)
        name = "r_mask%d" % i_
        fine = 20.0 if i_ == 0 else None
        frame = None
        if i_ == 0:
            frame = (24.0, 32.0, 3.0)
        part = b.piece(name, (sx_, sy_, sz_), at=m, frame=frame)
        f = b.frames[name]
        k_ = b.mat(mat_)
        if i_ == 0:                      # the face: a brow bone, a long nose, lips, cheekbones
            part.add("face", (-f[0] / 2, -f[1] / 2, -f[2] / 2, f[0] / 2, f[1] / 2, f[2] / 2), tag="mask", mat=k_["mat"])
            rel(part, f, "nose", (-0.05, -0.14, 0.5, 0.05, 0.22, 1.4), quartz)
            rel(part, f, "nose_tip", (-0.08, -0.18, 0.5, 0.08, -0.1, 1.7), quartz)
            for sx2 in (-1, 1):
                rel(part, f, "cheek%d" % sx2, (sx2 * 0.14, -0.2, 0.5, sx2 * 0.42, -0.08, 1.1), quartz)
                rel(part, f, "browbone%d" % sx2, (sx2 * 0.08, 0.15, 0.5, sx2 * 0.44, 0.2, 1.3), quartz)
            rel(part, f, "lip_u", (-0.14, -0.3, 0.5, 0.14, -0.27, 1.2), quartz)
            rel(part, f, "lip_l", (-0.11, -0.345, 0.5, 0.11, -0.32, 1.1), quartz)
            rel(part, f, "chin", (-0.12, -0.46, 0.5, 0.12, -0.39, 1.0), quartz)
        elif i_ >= 9:                    # a ray of his crown
            spike(part, f, gold, axis=1, sign=1, steps=4, sharp=0.2, tip=white)
        elif i_ == 3:                    # the band over the brow: studs, a sun in the middle
            chamfer(part, f, gold)
            for j, x_ in enumerate((-0.4, -0.2, 0.2, 0.4)):
                rel(part, f, "stud%d" % j, (x_ - 0.03, -0.3, 0.5, x_ + 0.03, 0.3, 0.72), white)
            rel(part, f, "sun", (-0.07, -0.56, 0.5, 0.07, 0.56, 0.86), sun)
        else:
            part.add("box", (-f[0] / 2, -f[1] / 2, -f[2] / 2, f[0] / 2, f[1] / 2, f[2] / 2), **k_)

    shade_ = b.ramp(exile.ramp("#b9a67e", noise=0.0))
    goldline = b.ramp(exile.ramp("#d9a531", noise=0.0))

    @b.paint
    def _mask(P_):
        if P_.tag != "mask":
            return
        if P_.face.dir != "south":
            return
        fx_ = (P_.u + 0.5) / P_.w - 0.5
        fy_ = 0.5 - (P_.v + 0.5) / P_.h
        side = np.abs(np.abs(fx_) - 0.23)
        P_.set((side < 0.16) & (np.abs(fy_ - 0.105) < 0.05), shade_)           # the hollows of the eyes
        P_.set((np.abs(fx_) > 0.46) | (np.abs(fy_) > 0.48), goldline)           # a rim of gold round the face
        crack = np.abs(fx_ * 0.7 + np.sin(fy_ * 9.0) * 0.03 + 0.12) < 0.012
        P_.set(crack & (fy_ < -0.05), goldline)                                # an old break, mended with gold
        P_.light += 0.05 - 0.10 * (np.abs(fx_) > 0.36)

    b.missing = matter_for(b, materials("helios"), skip=("wind_charge", "ender_pearl", "chorus_fruit", "smooth_quartz_stairs", "pointed_dripstone", "heavy_core"))
    for extra in ("pointed_dripstone", "heavy_core"):
        b.matter(extra)
    return b


# ================================================================================================ the Hollow Sun
def sun():
    """Caedmon in the armour the star wears: steel and gold, then iron and fire, then obsidian and amethyst. The
    star in his chest, the mace, and everything the star throws."""
    b = Kit("sun", ppu=36.0, cap=26.0)
    b.look("polished_blackstone", "metal", ["#3c3e56", "#22233a", "#6b6e92"])
    b.look("gold_block", "metal", ["#f0c04a", "#a8741c", "#fff0a8"], rivets=False)
    b.look("gilded_blackstone", "metal", ["#4c2d26", "#2a1612", "#7c4c3c"])
    b.look("obsidian", "crystal", ["#1a1426", "#0d0915", ["#3a2470", "#5a3aa8", "#7a55d0", "#a886f0", "#e2d4ff"]], vein=0.06)
    b.look("amethyst_block", "crystal", ["#8a5ee0", "#5b2fa8", ["#a884f0", "#c4a8ff", "#dcc8ff", "#f0e6ff", "#ffffff"]], vein=0.14)
    b.look("crying_obsidian", "light", [["#5b2fa8", "#8a5ee0", "#b99cf6", "#e2d4ff", "#ffffff"]])
    b.look("polished_basalt", "metal", ["#3a3640", "#1f1c24", "#5c5666"], rivets=False)
    b.look("end_rod", "light", [["#f0a030", "#ffd070", "#fff0c0", "#fffaf0", "#ffffff"]])
    b.look("amethyst_cluster", "light", [["#5b2fa8", "#8a5ee0", "#b99cf6", "#e2d4ff", "#ffffff"]])
    b.look("blackstone", "stone", ["#2c2731", "#1b1820", "#454050", EMBER], vein=0.5)
    FORMS = (("polished_blackstone", "gold_block", "shroomlight"),
             ("gilded_blackstone", "magma_block", "shroomlight"),
             ("obsidian", "amethyst_block", "crying_obsidian"))
    SIZES = {0: (0.24, 0.62, 0.28), 2: (0.3, 0.36, 0.1), 4: (0.34, 0.78, 0.12), 6: (0.78, 0.86, 0.12),
             7: (0.42, 0.28, 0.56), 9: (0.3, 0.06, 0.5), 11: (0.26, 0.36, 0.26), 13: (0.66, 0.12, 0.46),
             14: (0.58, 0.6, 0.62), 15: (0.46, 0.08, 0.03), 16: (0.1, 0.26, 0.56)}
    SAME = {1: 0, 3: 2, 5: 4, 8: 7, 10: 9, 12: 11}
    KIND = {9: 1, 10: 1, 13: 1, 16: 1, 15: 2}

    def plate(i, part, f, K, T, G):
        if i == 0:                       # a greave: the knee, a ridge down the shin, the foot
            chamfer(part, f, K)
            rel(part, f, "knee", (-0.42, 0.28, 0.3, 0.42, 0.6, 0.78), K)
            rel(part, f, "knee_rim", (-0.48, 0.24, 0.36, 0.48, 0.3, 0.84), T)
            rel(part, f, "ridge", (-0.07, -0.4, 0.5, 0.07, 0.26, 0.64), T)
            rel(part, f, "foot", (-0.52, -0.5, 0.2, 0.52, -0.36, 0.96), K)
            rel(part, f, "toe", (-0.3, -0.5, 0.96, 0.3, -0.4, 1.3), T)
        elif i == 2:                     # a tasset: three lames, each over the next
            for j in range(3):
                rel(part, f, "lame%d" % j, (-0.5 - 0.03 * j, 0.5 - (j + 1) / 3.0, -0.5, 0.5 + 0.03 * j, 0.5 - j / 3.0 - 0.02, 0.5 + 0.4 * j), K)
                rel(part, f, "edge%d" % j, (-0.5 - 0.03 * j, 0.5 - (j + 1) / 3.0, 0.5 + 0.4 * j, 0.5 + 0.03 * j, 0.5 - (j + 1) / 3.0 + 0.06, 0.7 + 0.4 * j), T)
        elif i == 4:                     # half the breastplate: the swell of it, ribs, the collar
            chamfer(part, f, K)
            rel(part, f, "swell", (-0.4, 0.04, 0.5, 0.4, 0.4, 1.2), K)
            for j, y in enumerate((-0.12, -0.26, -0.4)):
                rel(part, f, "rib%d" % j, (-0.44, y, 0.5, 0.44, y + 0.04, 0.9), T)
            rel(part, f, "collar", (-0.5, 0.44, -0.5, 0.5, 0.54, 1.0), T)
        elif i == 6:                     # the back: the spine, the blades of the shoulders
            chamfer(part, f, K)
            rel(part, f, "spine", (-0.05, -0.46, -1.3, 0.05, 0.46, -0.5), T)
            for sx_ in (-1, 1):
                rel(part, f, "blade%d" % sx_, (sx_ * 0.12, 0.02, -1.1, sx_ * 0.44, 0.4, -0.5), K)
        elif i == 7:                     # a pauldron: lames that climb, a rim, a spike
            chamfer(part, f, K)
            rel(part, f, "lame1", (-0.42, 0.36, -0.44, 0.42, 0.66, 0.44), K)
            rel(part, f, "lame2", (-0.3, 0.62, -0.32, 0.3, 0.9, 0.32), K)
            rel(part, f, "rim", (-0.56, -0.5, -0.56, 0.56, -0.34, 0.56), T)
            rel(part, f, "spike_a", (-0.1, 0.86, -0.07, 0.1, 1.2, 0.07), T)
            rel(part, f, "spike_b", (-0.05, 1.16, -0.04, 0.05, 1.46, 0.04), G)
        elif i == 9:                     # the trim of a pauldron: studs that burn
            part.add("strip", (-f[0] / 2, -f[1] / 2, -f[2] / 2, f[0] / 2, f[1] / 2, f[2] / 2), **T)
            for j, z in enumerate((-0.34, 0.0, 0.34)):
                rel(part, f, "stud%d" % j, (-0.12, 0.5, z - 0.06, 0.12, 1.3, z + 0.06), G)
        elif i == 11:                    # a gauntlet: the cuff, the knuckles, the fingers
            chamfer(part, f, K)
            rel(part, f, "cuff", (-0.58, 0.26, -0.58, 0.58, 0.5, 0.58), T)
            for j, x in enumerate((-0.36, -0.12, 0.12, 0.36)):
                rel(part, f, "knuckle%d" % j, (x - 0.1, -0.36, 0.5, x + 0.1, -0.16, 0.66), T)
                rel(part, f, "finger%d" % j, (x - 0.09, -0.7, 0.14, x + 0.09, -0.5, 0.5), K)
        elif i == 13:                    # the gorget
            chamfer(part, f, T)
            rel(part, f, "throat", (-0.3, -0.5, 0.3, 0.3, 0.9, 0.58), K)
        elif i == 14:                    # the helm: a brow, cheeks, a nasal, horns that sweep up, a crest down the back
            chamfer(part, f, K)
            rel(part, f, "brow", (-0.56, 0.08, 0.3, 0.56, 0.28, 0.6), T)
            rel(part, f, "nasal", (-0.06, -0.44, 0.5, 0.06, 0.1, 0.62), T)
            for sx_ in (-1, 1):
                rel(part, f, "cheek%d" % sx_, (sx_ * 0.34, -0.54, 0.08, sx_ * 0.58, -0.06, 0.58), K)
                rel(part, f, "horn_a%d" % sx_, (sx_ * 0.5, 0.2, -0.16, sx_ * 0.72, 0.4, 0.12), T)
                rel(part, f, "horn_b%d" % sx_, (sx_ * 0.64, 0.36, -0.14, sx_ * 0.8, 0.7, 0.06), T)
                rel(part, f, "horn_c%d" % sx_, (sx_ * 0.7, 0.66, -0.1, sx_ * 0.8, 0.98, 0.0), G)
            rel(part, f, "ridge", (-0.05, 0.44, -0.56, 0.05, 0.6, 0.5), T)
        elif i == 15:                    # the slit he looks through
            part.add("slit", (-f[0] / 2, -f[1] / 2, -f[2] / 2, f[0] / 2, f[1] / 2, f[2] / 2), **G)
        elif i == 16:                    # the crest: a fin that rises to the back
            for j in range(4):
                z0 = 0.5 - (j + 1) * 0.25
                rel(part, f, "fin%d" % j, (-0.5, -0.5, z0, 0.5, -0.1 + j * 0.2, z0 + 0.25), T)
            rel(part, f, "tip", (-0.3, 0.5, -0.5, 0.3, 0.8, -0.34), G)

    for i in range(17):
        base = SAME.get(i, i)
        kind = KIND.get(i, 0)
        for fi, form in enumerate(FORMS):
            names = ["plate%d@%s" % (i, form[kind])]
            if fi == 0:
                names.append("plate%d" % i)
            if kind == 2 and fi == 1:
                continue                 # the visor burns the same in the first two forms
            for name in names:
                part = b.piece(name, SIZES[base], loose=True)
                plate(base, part, b.frames[name], b.mat(form[0]), b.mat(form[1]), b.mat(form[2]))

    # ---- the star in his chest
    def star(name, mat_, r_=5.0, reach=11.0, w=1.5):
        p = b.cube(name, 16.0)
        k_ = b.mat(mat_)
        ball(p, "s", r_, k_, layers=4)
        for j, (dx, dy, dz) in enumerate(((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))):
            for st, (a0, a1, ww) in enumerate(((r_ * 0.8, r_ + (reach - r_) * 0.55, w), (r_ + (reach - r_) * 0.5, reach, w * 0.5))):
                lo = [-ww, -ww, -ww]
                hi = [ww, ww, ww]
                ax = 0 if dx else (1 if dy else 2)
                sgn = dx + dy + dz
                lo[ax], hi[ax] = (a0, a1) if sgn > 0 else (-a1, -a0)
                p.add("ray%d_%d" % (j, st), (lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]), **k_)

    for m_ in ("ochre_froglight", "shroomlight", "black_concrete", "pearlescent_froglight"):
        star("core_a@" + m_, m_)
    star("core_a", "ochre_froglight")
    star("star", "shroomlight", r_=4.0, reach=12.0, w=1.2)
    star("star@shroomlight", "shroomlight", r_=4.0, reach=12.0, w=1.2)
    for m_ in ("shroomlight", "magma_block", "crying_obsidian", "ochre_froglight", None):
        p = b.cube("core_b" + ("@" + m_ if m_ else ""), 16.0)
        k_ = b.mat(m_ or "shroomlight")
        p.add("x", (-8, -5, -1.2, 8, 5, 1.2), **k_)
        p.add("y", (-1.2, -8, -5, 1.2, 8, 5), **k_)
        p.add("z", (-5, -1.2, -8, 5, 1.2, 8), **k_)
    for m_ in ("orange", "red", "purple", "white", "yellow", None):
        mat_ = (m_ or "orange") + "_stained_glass"
        p = b.cube("shell" + ("@" + mat_ if m_ else ""), 16.0)
        ball(p, "s", 8.0, b.mat(mat_), layers=5)

    # ---- rods (their length is +y): the rays of his crown, the lance, the rays of the last nova
    def rod(name, mat_, frame=(6.0, 36.0, 6.0), tip=None, steps=5, sharp=0.14, base=1.0):
        p = b.prop(name, frame)
        spike(p, frame, b.mat(mat_), axis=1, sign=1, steps=steps, sharp=sharp, base=base, tip=b.mat(tip) if tip else None)
        return p

    # A rod of light was an end rod: a thin rod in the middle of its box, and the fight sized its boxes for that.
    # So these keep to the middle too; the glass a lance turns to at the strike filled its box, and so does ours.
    thin = (12.0, 36.0, 12.0)
    rod("ray", "end_rod", frame=thin, base=0.26, sharp=0.06)
    rod("ray@end_rod", "end_rod", frame=thin, base=0.26, sharp=0.06)
    rod("ray@amethyst_cluster", "amethyst_cluster", frame=thin, base=0.5, sharp=0.08)
    rod("lance", "end_rod", frame=(12.0, 44.0, 12.0), steps=6, base=0.3, sharp=0.05)
    rod("lance@end_rod", "end_rod", frame=(12.0, 44.0, 12.0), steps=6, base=0.3, sharp=0.05)
    rod("lance@white_stained_glass", "white_concrete", frame=(8.0, 44.0, 8.0), steps=6, sharp=0.1)
    rod("dray", "pearlescent_froglight")
    rod("dray@pearlescent_froglight", "pearlescent_froglight")
    rod("dray@white_stained_glass", "white_stained_glass")

    # ---- what falls and what flies
    for name, mat_, seed in (("meteor", "magma_block", 3), ("meteor@magma_block", "magma_block", 3),
                             ("meteor@crying_obsidian", "crying_obsidian", 3),
                             ("crust", "blackstone", 5), ("crust@blackstone", "blackstone", 5), ("crust@black_concrete", "black_concrete", 5),
                             ("chunk", "magma_block", 7), ("chunk@magma_block", "magma_block", 7), ("chunk@shroomlight", "shroomlight", 7),
                             ("chunk@ochre_froglight", "ochre_froglight", 7), ("chunk@crying_obsidian", "crying_obsidian", 7),
                             ("chunk@pearlescent_froglight", "pearlescent_froglight", 7),
                             ("shard", "white_stained_glass", 9), ("shard@white_stained_glass", "white_stained_glass", 9),
                             ("shard@black_stained_glass", "black_stained_glass", 9)):
        p = b.cube(name, 16.0)
        lump(p, "l", 8.0, b.mat(mat_), seed=seed, knobs=10 if name.startswith(("meteor", "chunk")) else 7)
    for name, mat_ in (("blob", "magma_block"), ("blob@magma_block", "magma_block"), ("well", "black_concrete"),
                       ("well@black_concrete", "black_concrete"), ("seed", "black_concrete"), ("seed@black_concrete", "black_concrete"),
                       ("seed@pearlescent_froglight", "pearlescent_froglight"),
                       ("novashell", "white_stained_glass"), ("novashell@white_stained_glass", "white_stained_glass"),
                       ("dshell", "pearlescent_froglight"), ("dshell@pearlescent_froglight", "pearlescent_froglight"),
                       ("dshell@white_stained_glass", "white_stained_glass"), ("dshell@yellow_stained_glass", "yellow_stained_glass"),
                       ("dshell@orange_stained_glass", "orange_stained_glass"), ("dshell@purple_stained_glass", "purple_stained_glass")):
        p = b.cube(name, 16.0)
        ball(p, "s", 8.0, b.mat(mat_), layers=5)
        if name.startswith("well"):
            p.add("ring_x", (-10.5, -0.6, -6.6, 10.5, 0.6, 6.6), **b.mat("amethyst_cluster"))
            p.add("ring_z", (-6.6, -0.58, -10.5, 6.6, 0.58, 10.5), **b.mat("amethyst_cluster"))

    # ---- the mace: a banded shaft, a head of flanges, a star caught in it
    fs = (5.0, 40.0, 5.0)
    p = b.prop("mace_shaft", fs)
    chamfer(p, fs, b.mat("polished_basalt"), cut=0.9)
    for j, y in enumerate((-0.8, -0.3, 0.2, 0.7)):
        band(p, fs, b.mat("gold_block"), axis=1, at=y, width=1.6, grow=0.5, name="band%d" % j)
    rel(p, fs, "pommel", (-0.8, -0.56, -0.8, 0.8, -0.5, 0.8), b.mat("gold_block"))
    for name, K, T in (("mace_head", "gilded_blackstone", "gold_block"),):
        p = b.cube(name, 16.0)
        k_, t_ = b.mat(K), b.mat(T)
        p.add("hub", (-3.2, -6.5, -3.2, 3.2, 6.5, 3.2), **k_)
        for j, (dx, dz) in enumerate(((1, 0), (-1, 0), (0, 1), (0, -1))):
            for st, (r0, r1, h0) in enumerate(((3.0, 6.0, 5.6), (6.0, 8.0, 3.4))):
                lo = [-0.9, -h0, -0.9]
                hi = [0.9, h0, 0.9]
                ax = 0 if dx else 2
                sgn = dx + dz
                lo[ax], hi[ax] = (r0, r1) if sgn > 0 else (-r1, -r0)
                p.add("flange%d_%d" % (j, st), (lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]), **(k_ if st == 0 else t_))
        p.add("cap", (-2.2, 6.5, -2.2, 2.2, 8.0, 2.2), **t_)
        p.add("spike", (-0.8, 8.0, -0.8, 0.8, 11.0, 0.8), **t_)
    for m_ in ("shroomlight", "magma_block", "black_concrete", None):
        star("mace_star" + ("@" + m_ if m_ else ""), m_ or "shroomlight", r_=5.5, reach=9.5, w=1.3)

    b.missing = matter_for(b, materials("instance/HollowSunDirector.java", "instance/HollowArmor.java"))
    return b


# ================================================================================================ the sites
def sites():
    """What stands at the Exile's boss sites before a boss does (Core ``exile/ExileDoors``): Caedmon's sword in
    the crater, in five pieces the way the sword there is posed (blade low and high, the two arms of the guard,
    grip, pommel), the key that winds Seraphine's music box, and the seals of the Great Doors."""
    b = Kit("sites", ppu=12.0, cap=44.0)
    b.look("iron_block", "metal", ["#aeb4c2", "#6c7286", "#eef1f8"], rivets=False)
    b.look("smooth_stone", "metal", ["#5c6072", "#3a3d4c", "#8a8fa6"], rivets=False)
    b.look("gold_block", "metal", ["#f0c04a", "#a8741c", "#fff0a8"], rivets=False)
    b.look("raw_gold_block", "metal", ["#d89a2c", "#8a5a14", "#ffd670"], rivets=False)
    b.look("polished_blackstone", "cloth", ["#2e2a36", "#1a1720", "#4a4458"])
    b.look("shroomlight", "light", [EMBER])
    b.look("black_concrete", "stone", ["#26222e", "#16131c", "#3c3648"])
    steel, fuller, gold, deep, wrap, ember = (b.mat(m) for m in (
        "iron_block", "smooth_stone", "gold_block", "raw_gold_block", "polished_blackstone", "shroomlight"))

    # ---- the blade: the point is in the ground, the fuller runs up it, a sun is cut in under the guard
    lo = b.piece("sword_blade_lo", (1.4, 3.3, 0.34), loose=True)
    lo.add("point_a", (-2.5, -20, -1.4, 2.5, -15, 1.4), **steel)
    lo.add("point_b", (-4.6, -15.4, -1.7, 4.6, -10, 1.7), **steel)
    lo.add("flat", (-6.2, -10.4, -2, 6.2, 20, 2), **steel)
    lo.add("edge_l", (6.0, -9, -1, 8.5, 20, 1), **steel)
    lo.add("edge_r", (-8.5, -9, -1, -6.0, 20, 1), **steel)
    lo.add("fuller", (-1.8, -8, -2.3, 1.8, 20, 2.3), **fuller)
    hi = b.piece("sword_blade_hi", (1.4, 3.3, 0.34), loose=True)
    hi.add("flat", (-6.2, -20, -2, 6.2, 20, 2), **steel)
    hi.add("edge_l", (6.0, -20, -1, 8.5, 20, 1), **steel)
    hi.add("edge_r", (-8.5, -20, -1, -6.0, 20, 1), **steel)
    hi.add("fuller", (-1.8, -20, -2.3, 1.8, 7, 2.3), **fuller)
    hi.add("sun", (-2.6, 10, -2.5, 2.6, 15.2, 2.5), **gold)
    hi.add("ray_up", (-0.7, 15.2, -2.4, 0.7, 19, 2.4), **gold)
    hi.add("ray_down", (-0.7, 6.4, -2.4, 0.7, 10, 2.4), **gold)
    hi.add("ray_l", (2.6, 12, -2.4, 5.4, 13.2, 2.4), **gold)
    hi.add("ray_r", (-5.4, 12, -2.4, -2.6, 13.2, 2.4), **gold)
    hi.add("heart", (-1, 11.6, -2.8, 1, 13.6, 2.8), **ember)
    # ---- the guard: an arm to each side that ends in a flare with an ember in it
    for side, name in ((1, "sword_guard_l"), (-1, "sword_guard_r")):
        g = b.piece(name, (3.2, 0.8, 0.7), loose=True)

        def bx(x0, y0, z0, x1, y1, z1, k, n):
            if side < 0:
                x0, x1 = -x1, -x0
            g.add(n, (x0, y0, z0, x1, y1, z1), **k)
        bx(-19, -3.4, -3.2, 10, 3.4, 3.2, gold, "arm")          # +x of the left arm is its outer end
        bx(-19, -4.6, -4, -13, 4.6, 4, deep, "collar")
        bx(10, -4.8, -4.2, 17, 4.8, 4.2, deep, "flare")
        bx(17, -3.2, -3, 19.2, 3.2, 3, gold, "cap")
        bx(11.6, -1.8, -4.8, 15.4, 1.8, 4.8, ember, "gem")
        bx(-10, -0.8, -3.6, 8, 0.8, 3.6, deep, "groove")
    grip = b.piece("sword_grip", (0.52, 2.8, 0.5), loose=True)
    grip.add("core", (-2.4, -17, -2.4, 2.4, 17, 2.4), **wrap)
    for j in range(6):
        y = -14 + j * 5.6
        grip.add("wire%d" % j, (-3, y, -3, 3, y + 1, 3), **gold)
    pommel = b.piece("sword_pommel", (1.0, 1.0, 0.9), loose=True)
    pommel.add("disc_h", (-6, -3.6, -4.2, 6, 3.6, 4.2), **gold)
    pommel.add("disc_v", (-3.6, -6, -4.2, 3.6, 6, 4.2), **gold)
    pommel.add("boss", (-4.6, -4.6, -5, 4.6, 4.6, 5), **deep)
    pommel.add("gem", (-2, -2, -5.5, 2, 2, 5.5), **ember)

    # ---- the key in the back of the music box
    key = b.prop("key", (16.0, 22.0, 4.0))
    key.add("shaft", (-1.1, -11, -1.1, 1.1, 2, 1.1), **gold)
    key.add("collar", (-2, -1, -1.6, 2, 1.4, 1.6), **deep)
    for sx_ in (-1, 1):
        x0, x1 = (1.0, 8.0) if sx_ > 0 else (-8.0, -1.0)
        key.add("loop_t%d" % sx_, (x0, 9, -1, x1, 11, 1), **gold)
        key.add("loop_b%d" % sx_, (x0, 2, -1, x1, 4, 1), **gold)
        xo0, xo1 = (6.0, 8.0) if sx_ > 0 else (-8.0, -6.0)
        key.add("loop_o%d" % sx_, (xo0, 2, -1, xo1, 11, 1), **gold)
    key.add("heart", (-1, 4, -1.3, 1, 9, 1.3), **ember)

    # ---- a seal of the Great Doors: dark until its stroke of the bell, then it burns
    for name, rune in (("seal", "black_concrete"), ("seal@shroomlight", "shroomlight")):
        k = b.mat(rune)
        seal = b.prop(name, (14.0, 14.0, 4.0))
        seal.add("plate", (-6, -6, -1.2, 6, 6, 1.2), **wrap)
        seal.add("rim_t", (-7, 5.4, -1.8, 7, 7, 1.8), **deep)
        seal.add("rim_b", (-7, -7, -1.8, 7, -5.4, 1.8), **deep)
        seal.add("rim_l", (5.4, -5.4, -1.8, 7, 5.4, 1.8), **deep)
        seal.add("rim_r", (-7, -5.4, -1.8, -5.4, 5.4, 1.8), **deep)
        seal.add("rune_v", (-0.9, -4.2, -1.9, 0.9, 4.2, 1.9), **k)
        seal.add("rune_h", (-4.2, -0.9, -1.9, 4.2, 0.9, 1.9), **k)
        seal.add("rune_c", (-2, -2, -2.1, 2, 2, 2.1), **k)
    return b


# ================================================================================================ what they throw
# The second look at the Exile fights: a boss in a sculpted body still threw its own matter as stretched cubes (a
# needle was a bar of her iron, a meteor a cube of his magma). What flies, falls, bursts out of the floor or stands
# in the arena is a piece of its own now. A fight asks for it by name and material (BossBlocks.resolve looks for
# <name>@<material>); no plain <name> is written, so a material nobody sculpted falls back to the boss's matter.
def _seed(material, salt=0):
    return (sum(ord(ch) for ch in material) * 7 + salt) % 97 + 1


def _each(kit, name, mats, make, frame=16.0):
    """<name>@<material> for every material that has a look; ``frame`` is a cube edge or a box, in pixels."""
    done = []
    for m in mats:
        key = name + "@" + m
        if (m not in kit.looks and m not in exile.LOOKS) or any(p.name == key for p in kit.parts):
            continue
        part = kit.prop(key, frame) if isinstance(frame, tuple) else kit.cube(key, frame)
        make(part, kit.mat(m), m)
        done.append(key)
    return done


def _own(kit):
    """The materials this boss has a version of (its matter pieces)."""
    return sorted(p.name[2:] for p in kit.parts if p.name.startswith("m_"))


def _rock(knobs=10, salt=0):
    def make(part, k, m):
        lump(part, "l", 8.0, k, seed=_seed(m, salt), knobs=knobs)
    return make


def _orb(radius=8.0, layers=5):
    def make(part, k, m):
        ball(part, "s", radius, k, layers=layers)
    return make


def _burst(kit, ray=None, core=5.0, reach=8.0):
    """A ball with six points: a flare, the heart of a sun."""
    def make(part, k, m):
        ball(part, "s", core, k, layers=5)
        kr = kit.mat(ray) if ray else k
        for j, (dx, dy, dz) in enumerate(((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))):
            for st, (a0, a1, w) in enumerate(((core * 0.8, core * 1.25, 1.5), (core * 1.25, reach, 0.8))):
                lo = [-w, -w, -w]
                hi = [w, w, w]
                ax = 0 if dx else (1 if dy else 2)
                lo[ax], hi[ax] = (a0, a1) if dx + dy + dz > 0 else (-a1, -a0)
                part.add("ray%d_%d" % (j, st), (lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]), **kr)
    return make


def _spire(part, k, m):
    """Rock that bursts out of the floor: a broad foot, courses that step in and lean, a broken top. Box 14x28x14."""
    rnd = np.random.RandomState(_seed(m, 3))
    w = 7.0
    y = -14.0
    ox = oz = 0.0
    for i, h in enumerate((9.0, 8.0, 6.0, 3.0)):
        c = w * 0.3
        part.add("c%d_x" % i, (ox - w, y, oz - w + c, ox + w, y + h, oz + w - c), **k)
        part.add("c%d_z" % i, (ox - w + c, y + 0.03, oz - w, ox + w - c, y + h - 0.03, oz + w), **k)
        y += h
        nw = w * (0.84 if i < 2 else 0.7)
        ox = float(np.clip(ox + rnd.uniform(-1, 1) * (w - nw), -(7.0 - nw), 7.0 - nw))
        oz = float(np.clip(oz + rnd.uniform(-1, 1) * (w - nw), -(7.0 - nw), 7.0 - nw))
        w = nw
    for j in range(3):
        sw = rnd.uniform(0.9, 1.6)
        sx = float(np.clip(ox + rnd.uniform(-2, 2), -5.0, 5.0))
        sz = float(np.clip(oz + rnd.uniform(-2, 2), -5.0, 5.0))
        part.add("t%d" % j, (sx - sw, 11.5, sz - sw, sx + sw, 14.0 - j * 0.8, sz + sw), **k)


def _obelisk(f, cap=None):
    """A pylon: a foot, a shaft that narrows in three courses, a collar and a point. Its foot is the box's floor."""
    hx_, hy, hz = f[0] / 2, f[1] / 2, f[2] / 2

    def make(part, k, m):
        kc = cap or k
        part.add("foot", (-hx_, -hy, -hz, hx_, -hy + f[1] * 0.09, hz), **k)
        y = -hy + f[1] * 0.09
        for i, (h, w) in enumerate(((0.36, 0.8), (0.28, 0.68), (0.14, 0.56))):
            part.add("s%d" % i, (-hx_ * w, y - 0.05, -hz * w, hx_ * w, y + f[1] * h, hz * w), **k)
            y += f[1] * h
        part.add("collar", (-hx_ * 0.84, y, -hz * 0.84, hx_ * 0.84, y + f[1] * 0.04, hz * 0.84), **kc)
        y += f[1] * 0.04
        part.add("tip0", (-hx_ * 0.42, y, -hz * 0.42, hx_ * 0.42, y + f[1] * 0.05, hz * 0.42), **kc)
        part.add("tip1", (-hx_ * 0.2, y + f[1] * 0.05, -hz * 0.2, hx_ * 0.2, hy, hz * 0.2), **kc)
    return make


def _ray(f, steps=5, base=1.0, sharp=0.12):
    def make(part, k, m):
        spike(part, f, k, axis=1, sign=1, steps=steps, base=base, sharp=sharp)
    return make


def thrown_saint(b):
    iron, gold = b.mat("iron_block"), b.mat("gold_block")
    # Needlework: a needle as tall as the stage, its point in the boards, a wind of her gold thread under the eye
    p = b.prop("needle@iron_block", (4.0, 48.0, 4.0))
    p.add("shaft_a", (-1.4, -10, -1.0, 1.4, 24, 1.0), **iron)
    p.add("shaft_b", (-1.0, -10.02, -1.4, 1.0, 23.98, 1.4), **iron)
    for i, (y0, y1, w) in enumerate(((-16, -10, 1.1), (-20, -16, 0.8), (-22.5, -20, 0.5), (-24, -22.5, 0.25))):
        p.add("pt%d" % i, (-w, y0, -w, w, y1 + 0.1, w), **iron)
    for i, y in enumerate((14.0, 17.0, 20.0)):
        p.add("wind%d" % i, (-1.8, y, -1.8, 1.8, y + 1.2, 1.8), **gold)
    # its eye: a flat ring of gold with a neck
    p = b.prop("needle_eye@gold_block", (8.0, 16.0, 2.0))
    p.add("neck", (-1.2, -8, -1, 1.2, -5.4, 1), **gold)
    p.add("low", (-3.0, -5.5, -0.98, 3.0, -3.8, 0.98), **gold)
    p.add("left", (-4.0, -4.6, -1, -2.4, 5.6, 1), **gold)
    p.add("right", (2.4, -4.6, -1, 4.0, 5.6, 1), **gold)
    p.add("high", (-3.0, 4.8, -0.98, 3.0, 6.6, 0.98), **gold)
    p.add("crown", (-1.4, 6.5, -1, 1.4, 8, 1), **gold)
    # Stitches: a darning needle thrown end over end, pointed at both ends, thread round its middle
    p = b.prop("bolt@iron_block", (3.0, 30.0, 3.0))
    p.add("shaft", (-0.9, -9, -0.9, 0.9, 9, 0.9), **iron)
    for sgn in (-1, 1):
        for i, (a0, a1, w) in enumerate(((9, 12, 0.65), (12, 14, 0.4), (14, 15, 0.2))):
            y0, y1 = (a0 - 0.1, a1) if sgn > 0 else (-a1, -a0 + 0.1)
            p.add("pt%d_%d" % (sgn + 1, i), (-w, y0, -w, w, y1, w), **iron)
    p.add("wrap", (-1.3, -2, -1.3, 1.3, 2, 1.3), **gold)
    p.add("wrap_b", (-1.2, 3, -1.2, 1.2, 4, 1.2), **gold)


def thrown_unbroken(b):
    _each(b, "debris", _own(b), _rock(8))
    _each(b, "column", ("deepslate", "tuff", "stone", "dirt", "bedrock"), _spire, frame=(14.0, 28.0, 14.0))
    # Keystone: the slab it tears out of the plaza, its underside the rock it broke from, the violet seam in it
    f = (24.0, 12.0, 24.0)
    rock, glow = b.mat("bedrock"), b.mat("crying_obsidian")
    p = b.prop("slab@bedrock", f)
    chamfer(p, f, rock, cut=2.0)
    for j, (x, z, w, d) in enumerate(((-6, -5, 3.0, 3.5), (5, -6, 2.6, 2.8), (4, 6, 3.2, 4.0), (-5, 5, 2.4, 2.2), (0, 0, 3.6, 3.0))):
        p.add("root%d" % j, (x - w, -6 - d, z - w, x + w, -5.6, z + w), **rock)
    p.add("seam_a", (-12.15, -0.7, -3.0, 12.15, 0.7, -1.6), **glow)
    p.add("seam_b", (2.0, -0.7, -12.15, 3.4, 0.7, 12.15), **glow)


def thrown_nihil(b):
    _each(b, "debris", _own(b), _rock(8))


def thrown_helios(b):
    rubble = ("deepslate_tiles", "polished_blackstone", "blackstone", "magma_block", "deepslate_bricks",
              "chiseled_polished_blackstone", "ochre_froglight", "polished_deepslate")
    # the singularity heats what it swallows: its rubble turns to magma, to light, to white
    _each(b, "debris", rubble + ("shroomlight", "white_concrete"), _rock(8))
    _each(b, "meteor", rubble, _rock(12, salt=5))
    gold, white = b.mat("gold_block"), b.mat("white_concrete")
    # the seismic bomb: an iron ball in two straps of gold; its studs are set into it by the fight
    p = b.cube("bomb@heavy_core", 16.0)
    ball(p, "s", 7.2, b.mat("heavy_core"), layers=6)
    p.add("strap_x", (-7.8, -1.1, -5.0, 7.8, 1.1, 5.0), **gold)
    p.add("strap_z", (-5.0, -1.08, -7.8, 5.0, 1.08, 7.8), **gold)
    p.add("strap_y", (-1.1, -7.8, -5.0, 1.1, 7.8, 5.0), **gold)
    _each(b, "stud", ("ochre_froglight",), _orb(8.0, 4))
    _each(b, "flare", ("shroomlight",), _burst(b))
    _each(b, "corona", ("orange_stained_glass",), _orb())
    # a sliver of the mirror
    def sliver(part, k, m):
        part.add("a", (-1.0, -8, -3.5, 1.0, 2, 3.5), **k)
        part.add("b", (-0.9, 2, -2.4, 0.9, 6, 2.0), **k)
        part.add("c", (-0.8, 6, -1.0, 0.8, 8, 0.8), **k)
        part.add("d", (-0.95, -8, 3.5, 0.95, -3, 5.5), **k)
    _each(b, "sliver", ("white_stained_glass",), sliver)
    # the emitters of the laser cage: a lens held in a gold cage, a finial above and below
    p = b.cube("emitter@gold_block", 16.0)
    p.add("lens", (-3.2, -3.2, -3.2, 3.2, 3.2, 3.2), **white)
    p.add("cap_t", (-4.5, 3.2, -4.5, 4.5, 5.2, 4.5), **gold)
    p.add("cap_b", (-4.5, -5.2, -4.5, 4.5, -3.2, 4.5), **gold)
    for j, (sx_, sz_) in enumerate(((1, 1), (1, -1), (-1, 1), (-1, -1))):
        p.add("post%d" % j, (sx_ * 3.6 - 0.9, -3.2, sz_ * 3.6 - 0.9, sx_ * 3.6 + 0.9, 3.2, sz_ * 3.6 + 0.9), **gold)
    p.add("fin_t", (-1.2, 5.2, -1.2, 1.2, 8, 1.2), **gold)
    p.add("fin_b", (-1.2, -8, -1.2, 1.2, -5.2, 1.2), **gold)
    # the pylons the solar wind is strung between
    fp = (8.0, 32.0, 8.0)
    _each(b, "pylon", ("gold_block",), _obelisk(fp, cap=white), frame=fp)


def thrown_aetherion(b):
    _each(b, "debris", _own(b), _rock(8))
    _each(b, "ember", ("magma_block",), _rock(12, salt=5))
    _each(b, "corona", ("orange_stained_glass", "red_stained_glass"), _orb())
    _each(b, "sun", ("shroomlight",), _burst(b, ray="magma_block", core=5.5))
    fr = (6.0, 36.0, 6.0)
    _each(b, "sunray", ("magma_block", "shroomlight"), _ray(fr), frame=fr)
    fa = (6.0, 30.0, 6.0)
    _each(b, "ash", ("gray_concrete", "deepslate", "blackstone", "basalt"), _ray(fa, steps=6, base=0.8, sharp=0.1), frame=fa)
    fp = (12.0, 24.0, 12.0)
    _each(b, "pylon", ("obsidian",), _obelisk(fp, cap=b.mat("crying_obsidian")), frame=fp)


THROWN = {"saint": thrown_saint, "unbroken": thrown_unbroken, "nihil": thrown_nihil, "helios": thrown_helios,
          "aetherion": thrown_aetherion}


def all_kits():
    kits = [sun(), saint(), helios(), unbroken(), nihil(), aetherion(), sites()]
    for kit in kits:
        if kit.id in THROWN:
            THROWN[kit.id](kit)
    return kits
