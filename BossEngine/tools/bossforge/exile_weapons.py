"""The Exile's ten weapons as models in the hand, built like the six boss weapons in weapons.py (which lists their
codes and writes them): upright, the grip's middle at the origin, the cutting side to -x, at most 47 texels long.

What each one is comes from its boss and its ability:
    meteor_mace        the Hollow Sun      a lump of fallen star, molten in its cracks, in iron straps
    stormcaller_maul   the Hollow Sun      a slate maul with copper faces and a storm on its crown
    seraphine_needle   Seraphine           a porcelain needle mended with gold, her thread through its eye
    vesper_bell        Seraphine, the Hush a bell in a little bell gable with a rose window, on a staff
    helios_solstice    Helios              a white-gold blade with the sun's ring for a guard
    cataclysm_rod      Helios              four iron claws holding a star's core on a rod of black glass
    cyclone_rod        Helios              a wind-steel rod with a rising spiral of vanes
    echo_blade         Nihil, the Unbroken a blade that forks like a tuning fork, one tine its own afterimage
    worldbite          Nihil               the World Eater's last fang on a jawbone guard
    world_splitter     Nihil               an axe whose bit is torn in two round a seam of void
"""
import math

import numpy as np

from bossforge import noise, speckle, edge, glow
from forge import hx

import weapons
from weapons import ramps, _weapon, _both_z, _wrap


def _veins(P, seed, scale=0.7, width=0.16):
    """Lines that wander (cracks, seams): where a noisy wave crosses zero."""
    wave = np.sin((P.x * 0.9 + P.y * 0.55 + P.z * 0.75) * scale + 3.2 * noise(P, seed, 2.0))
    return np.abs(wave) < width


def _octagon(w, name, cx, cy, apothem, thick, depth, mat, tag):
    """An octagonal ring in the x-y plane: four sides on the axes, four turned 45 degrees about their middles."""
    side = 2.0 * apothem * math.tan(math.radians(22.5)) + 0.5
    inner = apothem - thick
    h = side / 2.0
    w.add(name + "_n", (cx - h, cy + inner, -depth, cx + h, cy + apothem, depth), mat=mat, tag=tag)
    w.add(name + "_s", (cx - h, cy - apothem, -depth, cx + h, cy - inner, depth), mat=mat, tag=tag)
    w.add(name + "_w", (cx - apothem, cy - h, -depth, cx - inner, cy + h, depth), mat=mat, tag=tag)
    w.add(name + "_e", (cx + inner, cy - h, -depth, cx + apothem, cy + h, depth), mat=mat, tag=tag)
    mid = apothem - thick / 2.0
    for i, (sx, sy, deg) in enumerate(((1, 1, -45), (-1, 1, 45), (1, -1, 45), (-1, -1, -45))):
        mx = cx + sx * mid * math.cos(math.radians(45))
        my = cy + sy * mid * math.cos(math.radians(45))
        w.add("%s_d%d" % (name, i), (mx - h, my - thick / 2.0, -depth, mx + h, my + thick / 2.0, depth),
              mat=mat, tag=tag, rot=("z", deg, (mx, my, 0)))


def _lit_where(b, tag, mask_of, ramp_index, light=0.35):
    """Paints the texels a mask picks on the tagged cuboids in another ramp and lights them from inside."""

    @b.paint
    def _paint(P):
        if P.tag != tag:
            return
        m = mask_of(P)
        P.set(m, ramp_index)
        P.light[m] += light
    return _paint


# ================================================================================================ Meteor Mace
def meteor_mace():
    """The Hollow Sun's mace: a lump of fallen star, black glass outside and still molten in its cracks, caged in two
    iron straps and set on an iron haft through a gold collar shaped like the hollow sun."""
    b, w = _weapon("meteor_mace")
    rock, rock_d, molten, molten_h, iron, iron_d, gold, gold_d, leather, leather_d = ramps(
        b, "#2e2630", "#17121a", "#ff6a1a", "#ffd25a", "#8f95a3", "#474a55", "#f0c040", "#b7801f", "#5a3b28", "#3a2618")
    w.add("pommel_cap", (-1.4, -13.5, -1.4, 1.4, -12.5, 1.4), mat=gold, tag="trim")
    w.add("pommel", (-2.2, -12.5, -2.2, 2.2, -10, 2.2), mat=iron, tag="plate")
    w.add("haft", (-1.2, -10, -1.2, 1.2, 17, 1.2), mat=iron_d, tag="haft")
    w.add("grip", (-1.6, -9, -1.6, 1.6, 2, 1.6), mat=leather, tag="grip")
    w.add("band", (-1.8, 6, -1.8, 1.8, 7.2, 1.8), mat=iron, tag="plate")
    # the hollow sun: a gold collar with four short rays where the haft goes into the stone
    w.add("collar", (-3, 15, -3, 3, 17.5, 3), mat=gold, tag="trim")
    for i, (x0, x1, z0, z1) in enumerate(((-4.6, -3, -0.8, 0.8), (3, 4.6, -0.8, 0.8),
                                          (-0.8, 0.8, -4.6, -3), (-0.8, 0.8, 3, 4.6))):
        w.add("ray%d" % i, (x0, 15.6, z0, x1, 16.9, z1), mat=gold_d, tag="trim")
    # the stone: a core and lumps, never a plain box
    w.add("core", (-5.5, 17.5, -5, 5.5, 29, 5), mat=rock, tag="rock")
    w.add("lump_w", (-7, 19.5, -3.5, -5.5, 27, 3.5), mat=rock, tag="rock")
    w.add("lump_e", (5.5, 20, -3, 7, 26, 3.2), mat=rock, tag="rock")
    w.add("lump_n", (-3.5, 19, -6.5, 3.8, 27.5, -5), mat=rock, tag="rock")
    w.add("lump_s", (-4, 20.5, 5, 3, 28, 6.5), mat=rock, tag="rock")
    w.add("crown", (-3.5, 29, -3, 3.5, 31.5, 3.5), mat=rock, tag="rock")
    w.add("crown_tip", (-1.5, 31.5, -1.2, 2, 33, 1.8), mat=rock_d, tag="rock")
    # fins of black glass the stone grew in its fall
    w.add("fin_w", (-8.6, 21.5, -0.8, -7, 25, 0.8), mat=rock_d, tag="fin")
    w.add("fin_e", (7, 21, -0.8, 8.6, 24.5, 0.8), mat=rock_d, tag="fin")
    w.add("fin_s", (-0.8, 22, 6.5, 0.8, 25.5, 8.1), mat=rock_d, tag="fin")
    w.add("fin_n", (-0.8, 21.5, -8.1, 0.8, 24.5, -6.5), mat=rock_d, tag="fin")
    # two iron straps round it
    w.add("strap_x", (-6, 23, -5.6, 6, 24.4, 5.6), mat=iron_d, tag="strap")
    w.add("strap_v", (-0.75, 17.5, -5.7, 0.75, 30.2, 5.7), mat=iron_d, tag="strap")
    _wrap(b, "grip", leather_d)
    speckle(b, rock_d, 0.28, 41, tags=("rock",), cell=1.0)
    _lit_where(b, "rock", lambda P: _veins(P, 43, 0.75, 0.17), molten, 0.45)

    @b.paint
    def _hot(P):                                    # where two cracks meet the stone is white hot
        if P.tag == "rock":
            m = _veins(P, 43, 0.75, 0.07) & (noise(P, 47, 1.0) > 0.55)
            P.set(m, molten_h)
            P.light[m] += 0.55
    edge(b, iron, ("strap",), rows=1, where="both")
    edge(b, gold_d, ("trim",), rows=1, where="bottom")
    for name, face in (("strap_x", "south"), ("strap_x", "north"), ("strap_v", "east"), ("strap_v", "west")):
        f = w.get(name).face(face)
        for u in (1, f.w // 2, f.w - 2):
            f.px(u, f.h // 2, hx("#c9ccd6"))
    return b


# ================================================================================================ Stormcaller Maul
def stormcaller_maul():
    """The Hollow Sun's storm maul: a slate head with copper faces, a ring of storm cloud on its crown round a
    lightning rod, a bolt of light set into both cheeks, on a haft of storm-dark wood bound in copper wire."""
    b, w = _weapon("stormcaller_maul")
    slate, slate_d, copper, verd, wood, wood_d, bolt, cloud, cloud_d = ramps(
        b, "#55627a", "#2c3442", "#c87533", "#4fae95", "#3b3a48", "#24232e", "#ffe86a", "#dde2ea", "#98a1b2")
    w.add("pommel", (-2, -11, -2, 2, -9, 2), mat=copper, tag="copper")
    w.add("haft", (-1.3, -9, -1.3, 1.3, 20, 1.3), mat=wood, tag="haft")
    for i, y in enumerate((-6.5, -3, 0.5, 9, 13.5)):
        w.add("wire%d" % i, (-1.6, y, -1.6, 1.6, y + 1, 1.6), mat=copper, tag="copper")
    w.add("socket", (-2.4, 17.5, -2.4, 2.4, 20.5, 2.4), mat=copper, tag="copper")
    w.add("head", (-7.5, 20.5, -4, 7.5, 28.5, 4), mat=slate, tag="head")
    w.add("head_top", (-6.5, 28.5, -3.2, 6.5, 29.5, 3.2), mat=slate_d, tag="slab")
    w.add("head_low", (-6.5, 19.5, -3.2, 6.5, 20.5, 3.2), mat=slate_d, tag="slab")
    w.add("face_w", (-9, 21.2, -3.3, -7.5, 27.8, 3.3), mat=copper, tag="copper")
    w.add("face_e", (7.5, 21.2, -3.3, 9, 27.8, 3.3), mat=copper, tag="copper")
    w.add("boss_w", (-9.8, 23, -1.6, -9, 26, 1.6), mat=verd, tag="verd")
    w.add("boss_e", (9, 23, -1.6, 9.8, 26, 1.6), mat=verd, tag="verd")
    # the storm on its crown: cloud round the rod, the rod and its lit tip
    w.add("cloud_a", (-4.5, 29.5, -2.5, 4.5, 31.5, 2.5), mat=cloud, tag="cloud")
    w.add("cloud_b", (-3, 29.5, -3.8, 2.5, 31, 3.8), mat=cloud_d, tag="cloud")
    w.add("cloud_c", (-2.5, 31.5, -1.8, 3.5, 32.8, 1.8), mat=cloud, tag="cloud")
    w.add("rod", (-0.6, 32.8, -0.6, 0.6, 35, 0.6), mat=copper, tag="copper")
    w.add("rod_tip", (-0.4, 35, -0.4, 0.4, 36, 0.4), mat=bolt, tag="lit")
    _wrap(b, "haft", wood_d, every=4)
    speckle(b, verd, 0.16, 51, tags=("copper",))
    speckle(b, slate_d, 0.22, 53, tags=("head",), cell=2.0)
    speckle(b, cloud_d, 0.3, 55, tags=("cloud",), cell=1.0)
    glow(b, ("lit",), 0.4)
    # the bolt in both cheeks, drawn texel by texel and lit
    zig = ((9, 0), (8, 1), (7, 2), (6, 3), (7, 3), (8, 3), (9, 3), (8, 4), (7, 5), (6, 6), (5, 7))
    for face in ("south", "north"):
        f = w.get("head").face(face)
        for (u, v) in zig:
            uu = u if face == "south" else f.w - 1 - u
            f.px(uu, v, hx("#ffe86a"))
        f.px((10 if face == "south" else f.w - 11), 0, hx("#fff6c8"))
    return b


# ================================================================================================ Seraphine's Needle
def seraphine_needle():
    """Severance, the Saint's needle: a long porcelain blade mended with gold, its eye near the tip with her golden
    thread through it, a guard like the cross a puppeteer holds, crimson velvet on the grip and a spool for a pommel."""
    b, w = _weapon("seraphine_needle")
    porc, porc_d, gold, gold_d, velvet, velvet_d, wood, thread = ramps(
        b, "#f3eee4", "#cfc6b6", "#ffd66e", "#b8892a", "#9a1f33", "#5a0f1d", "#7a5236", "#ffe9a8")
    w.add("spool_low", (-2.4, -8.5, -2.4, 2.4, -7.5, 2.4), mat=gold, tag="gold")
    w.add("spool", (-1.7, -7.5, -1.7, 1.7, -5.5, 1.7), mat=thread, tag="spool")
    w.add("spool_high", (-2.4, -5.5, -2.4, 2.4, -4.5, 2.4), mat=gold, tag="gold")
    w.add("grip", (-1.2, -4.5, -1.2, 1.2, 4, 1.2), mat=velvet, tag="grip")
    # the guard: a puppeteer's cross, gold caps on its four ends and the strings' rings under them
    w.add("bar", (-6.5, 4, -1, 6.5, 5.5, 1), mat=wood, tag="wood")
    w.add("bar_cross", (-1, 4, -4.5, 1, 5.5, 4.5), mat=wood, tag="wood")
    for i, (x, z) in enumerate(((-6.5, 0), (6.5, 0), (0, -4.5), (0, 4.5))):
        w.add("cap%d" % i, (x - 0.9, 3.7, z - 0.9, x + 0.9, 5.8, z + 0.9), mat=gold, tag="gold")
        w.add("string%d" % i, (x - 0.22, 1.2, z - 0.22, x + 0.22, 3.7, z + 0.22), mat=thread, tag="lit")
    w.add("ricasso", (-1.4, 5.5, -0.75, 1.4, 8, 0.75), mat=gold, tag="gold")
    w.add("blade", (-1.1, 8, -0.45, 1.1, 30, 0.45), mat=porc, tag="porc")
    # the eye: two rails round an open slot, then the point
    w.add("eye_w", (-1.1, 30, -0.45, -0.35, 33.5, 0.45), mat=porc, tag="porc")
    w.add("eye_e", (0.35, 30, -0.45, 1.1, 33.5, 0.45), mat=porc, tag="porc")
    w.add("tip_a", (-0.9, 33.5, -0.4, 0.9, 35.5, 0.4), mat=porc, tag="porc")
    w.add("tip_b", (-0.55, 35.5, -0.3, 0.55, 37, 0.3), mat=porc, tag="porc")
    w.add("tip_c", (-0.25, 37, -0.2, 0.25, 38.5, 0.2), mat=porc_d, tag="porc")
    # her thread: through the eye, down the blade's back, round the ricasso
    w.add("thread_eye", (-0.35, 31.3, -0.85, 0.35, 31.8, 0.85), mat=thread, tag="lit")
    w.add("thread_fall", (1.1, 9.5, 0.15, 1.45, 31.8, 0.45), mat=thread, tag="lit")
    w.add("thread_wind", (-1.55, 6.2, -0.9, 1.55, 6.8, 0.9), mat=thread, tag="lit")
    _wrap(b, "grip", velvet_d, every=2)
    speckle(b, porc_d, 0.1, 61, tags=("porc",))

    @b.paint
    def _kintsugi(P):                               # mended with gold: thin seams across the porcelain
        if P.tag == "porc":
            seam = np.abs(((P.y + 2.2 * P.x + 2.5 * noise(P, 63, 3.0)) % 6.5) - 3.25) < 0.33
            P.set(seam, gold)
            P.light[seam] += 0.2
    _wrap(b, "spool", gold_d, every=2)
    glow(b, ("lit",), 0.3)
    edge(b, gold_d, ("gold",), rows=1, where="bottom")
    return b


# ================================================================================================ Vesper Bell
def vesper_bell():
    """The Vesper Bell: a bronze bell hanging in a little bell gable of pale stone, a rose window in the gable and a
    cross on top, carried on a short staff with gold bands: the basilica it builds, small enough to ring."""
    b, w = _weapon("vesper_bell")
    stone, stone_d, bronze, bronze_d, gold, wood, wood_d, glass = ramps(
        b, "#e6dccb", "#b3a790", "#c8913a", "#7d5524", "#ffd66e", "#4a2f20", "#2e1d14", "#ff5a7a")
    w.add("ferrule", (-1.6, -12, -1.6, 1.6, -10, 1.6), mat=gold, tag="gold")
    w.add("staff", (-1.2, -10, -1.2, 1.2, 12, 1.2), mat=wood, tag="wood")
    w.add("band_a", (-1.6, -4, -1.6, 1.6, -3, 1.6), mat=gold, tag="gold")
    w.add("band_b", (-1.6, 3, -1.6, 1.6, 4, 1.6), mat=gold, tag="gold")
    w.add("knop", (-2.2, 9.5, -2.2, 2.2, 12, 2.2), mat=gold, tag="gold")
    w.add("sill", (-7.5, 12, -2.8, 7.5, 13.8, 2.8), mat=stone, tag="stone")
    w.add("post_w", (-7.5, 13.8, -2.3, -5.3, 25.5, 2.3), mat=stone, tag="stone")
    w.add("post_e", (5.3, 13.8, -2.3, 7.5, 25.5, 2.3), mat=stone, tag="stone")
    w.add("cap_w", (-8, 25.5, -2.6, -4.8, 26.8, 2.6), mat=stone_d, tag="cap")
    w.add("cap_e", (4.8, 25.5, -2.6, 8, 26.8, 2.6), mat=stone_d, tag="cap")
    # the gable: stepped to a point, the rose window in its face
    w.add("gable_a", (-6.5, 26.8, -2, 6.5, 28.6, 2), mat=stone, tag="stone")
    w.add("gable_b", (-4.8, 28.6, -2, 4.8, 30.4, 2), mat=stone, tag="stone")
    w.add("gable_c", (-3, 30.4, -2, 3, 32, 2), mat=stone, tag="stone")
    w.add("gable_d", (-1.4, 32, -2, 1.4, 33, 2), mat=stone_d, tag="cap")
    _both_z(w, "rose", (-2.5, 27, 2, 2.5, 31.2, 2.4), mat=glass, tag="rose")
    w.add("cross_v", (-0.5, 33, -0.5, 0.5, 35, 0.5), mat=gold, tag="gold")
    w.add("cross_h", (-1.3, 33.8, -0.5, 1.3, 34.5, 0.5), mat=gold, tag="gold")
    # the bell under the gable, on its yoke
    w.add("yoke", (-5.3, 25, -0.8, 5.3, 26, 0.8), mat=wood_d, tag="wood")
    w.add("crown", (-1.2, 23.5, -1.2, 1.2, 25, 1.2), mat=bronze_d, tag="bronze")
    w.add("shoulder", (-2.6, 21.8, -2.6, 2.6, 23.5, 2.6), mat=bronze, tag="bronze")
    w.add("waist", (-3.1, 18.5, -3.1, 3.1, 21.8, 3.1), mat=bronze, tag="bronze")
    w.add("flare", (-3.9, 16.6, -3.9, 3.9, 18.5, 3.9), mat=bronze, tag="bronze")
    w.add("lip", (-4.4, 15.6, -4.4, 4.4, 16.6, 4.4), mat=gold, tag="gold")
    w.add("clapper", (-0.8, 14.2, -0.8, 0.8, 15.6, 0.8), mat=bronze_d, tag="bronze")
    speckle(b, stone_d, 0.12, 71, tags=("stone",), cell=1.0)
    speckle(b, bronze_d, 0.14, 73, tags=("bronze",))
    edge(b, bronze_d, ("bronze",), rows=1, where="bottom")
    _wrap(b, "wood", wood_d, every=3)
    rim, petal_a, petal_b, heart = hx("#7d6d55"), hx("#ff5a7a"), hx("#49b6ff"), hx("#ffd66e")
    for name, face in (("rose_a", "south"), ("rose_b", "north")):
        f = w.get(name).face(face)
        cu, cv = (f.w - 1) / 2.0, (f.h - 1) / 2.0
        for u in range(f.w):
            for v in range(f.h):
                du, dv = u - cu, v - cv
                d = math.hypot(du, dv * 1.15)
                if d > 2.45:
                    f.px(u, v, rim)
                elif d < 0.8:
                    f.px(u, v, heart)
                else:
                    f.px(u, v, petal_a if (u + v) % 2 == 0 else petal_b)
    return b


# ================================================================================================ Helios's Solstice
def helios_solstice():
    """Solstice, the Herald's fourth blade: a broad white-gold blade with a lit core, the sun's ring for a guard with
    a cyan stone and a magenta one set in it (the two doors it opens), rays round the ring, a small sun for a pommel."""
    b, w = _weapon("helios_solstice")
    sun, sun_d, white, white_d, leather, cyan, magenta, core = ramps(
        b, "#ffd86b", "#c8962a", "#fff6dc", "#e3d3a4", "#efe2c2", "#50dcff", "#ff5adc", "#fffbe8")
    w.add("pommel", (-2, -10, -2, 2, -7, 2), mat=sun, tag="gold")
    for i, (x0, y0, x1, y1) in enumerate(((-3.3, -9.2, -2, -8), (2, -9.2, 3.3, -8), (-0.6, -10.8, 0.6, -10))):
        w.add("pray%d" % i, (x0, y0, -0.6, x1, y1, 0.6), mat=sun_d, tag="gold")
    w.add("grip", (-1.3, -7, -1.3, 1.3, 2.5, 1.3), mat=leather, tag="grip")
    w.add("root", (-2.2, 2.5, -0.9, 2.2, 11, 0.9), mat=sun_d, tag="gold")
    _octagon(w, "ring", 0, 6.5, 4.7, 1.3, 1.1, sun, "ring")
    # rays: out of the ring's sides and diagonals (the blade and the grip take the top and the bottom)
    w.add("ray_w", (-6.6, 6, -0.5, -4.7, 7, 0.5), mat=sun, tag="ring")
    w.add("ray_e", (4.7, 6, -0.5, 6.6, 7, 0.5), mat=sun, tag="ring")
    for i, (sx, sy, deg) in enumerate(((1, 1, 45), (-1, 1, -45), (1, -1, -45), (-1, -1, 45))):
        cx, cy = sx * 4.4, 6.5 + sy * 4.4
        w.add("ray_d%d" % i, (cx - 0.45, cy - 0.8, -0.45, cx + 0.45, cy + 0.8, 0.45), mat=sun_d, tag="ring",
              rot=("z", deg, (cx, cy, 0)))
    w.add("stone_c", (-4.5, 5.6, -1.45, -3.2, 7.4, 1.45), mat=cyan, tag="lit")
    w.add("stone_m", (3.2, 5.6, -1.45, 4.5, 7.4, 1.45), mat=magenta, tag="lit")
    w.add("blade", (-3, 11, -0.8, 3, 28, 0.8), mat=white, tag="blade")
    w.add("blade_b", (-2.2, 28, -0.7, 2.2, 31.5, 0.7), mat=white, tag="blade")
    w.add("blade_c", (-1.3, 31.5, -0.6, 1.3, 34, 0.6), mat=white, tag="blade")
    w.add("blade_d", (-0.5, 34, -0.4, 0.5, 36, 0.4), mat=white_d, tag="blade")
    w.add("edge_w", (-3.6, 11.5, -0.35, -3, 27.5, 0.35), mat=sun, tag="edge")
    w.add("edge_e", (3, 11.5, -0.35, 3.6, 27.5, 0.35), mat=sun, tag="edge")
    _both_z(w, "core", (-0.6, 12, 0.8, 0.6, 30, 1.0), mat=core, tag="lit")
    _wrap(b, "grip", sun_d, every=3)
    speckle(b, white_d, 0.1, 81, tags=("blade",))
    edge(b, sun_d, ("ring",), rows=1, where="bottom")
    glow(b, ("lit",), 0.4)
    glow(b, ("edge",), 0.2)
    return b


# ================================================================================================ Cataclysm Rod
def cataclysm_rod():
    """The Cataclysm Rod: a rod of black glass veined with fire, banded in iron, and at its head four iron claws
    holding a star's core, white hot, its flares reaching out between them."""
    b, w = _weapon("cataclysm_rod")
    obs, obs_d, vein, iron, iron_d, core, shell = ramps(
        b, "#241a2c", "#110c17", "#ff7a2a", "#8f95a3", "#474a55", "#fffbe8", "#ffb347")
    w.add("spike", (-0.7, -16, -0.7, 0.7, -14, 0.7), mat=iron, tag="iron")
    w.add("ferrule", (-1.6, -14, -1.6, 1.6, -12, 1.6), mat=iron_d, tag="iron")
    w.add("rod", (-1.1, -12, -1.1, 1.1, 17, 1.1), mat=obs, tag="glass")
    w.add("grip", (-1.4, -5, -1.4, 1.4, 4, 1.4), mat=iron_d, tag="grip")
    for i, y in enumerate((-8.5, 7.5, 12)):
        w.add("band%d" % i, (-1.6, y, -1.6, 1.6, y + 1, 1.6), mat=iron, tag="iron")
    w.add("cup", (-3.4, 16.5, -3.4, 3.4, 18.8, 3.4), mat=iron_d, tag="iron")
    w.add("cup_rim", (-4.2, 18.8, -4.2, 4.2, 19.8, 4.2), mat=iron, tag="iron")
    # four claws up from the rim, their upper halves bent in over the core
    w.add("claw_e", (3.1, 19.8, -0.7, 4.2, 24.5, 0.7), mat=iron, tag="claw")
    w.add("claw_e2", (3.1, 24.5, -0.55, 4.0, 29, 0.55), mat=iron_d, tag="claw", rot=("z", 22.5, (3.6, 24.5, 0)))
    w.add("claw_w", (-4.2, 19.8, -0.7, -3.1, 24.5, 0.7), mat=iron, tag="claw")
    w.add("claw_w2", (-4.0, 24.5, -0.55, -3.1, 29, 0.55), mat=iron_d, tag="claw", rot=("z", -22.5, (-3.6, 24.5, 0)))
    w.add("claw_s", (-0.7, 19.8, 3.1, 0.7, 24.5, 4.2), mat=iron, tag="claw")
    w.add("claw_s2", (-0.55, 24.5, 3.1, 0.55, 29, 4.0), mat=iron_d, tag="claw", rot=("x", -22.5, (0, 24.5, 3.6)))
    w.add("claw_n", (-0.7, 19.8, -4.2, 0.7, 24.5, -3.1), mat=iron, tag="claw")
    w.add("claw_n2", (-0.55, 24.5, -4.0, 0.55, 29, -3.1), mat=iron_d, tag="claw", rot=("x", 22.5, (0, 24.5, -3.6)))
    # the star: a white-hot core and its flares, along the diagonals between the claws and up
    w.add("core", (-2.4, 21.4, -2.4, 2.4, 26.2, 2.4), mat=core, tag="star")
    w.add("flare_a", (-3.9, 23.3, -0.5, 3.9, 24.3, 0.5), mat=shell, tag="flare", rot=("y", 45, (0, 23.8, 0)))
    w.add("flare_b", (-0.5, 23.3, -3.9, 0.5, 24.3, 3.9), mat=shell, tag="flare", rot=("y", 45, (0, 23.8, 0)))
    w.add("flare_up", (-0.55, 26.2, -0.55, 0.55, 28.4, 0.55), mat=shell, tag="flare")
    _wrap(b, "grip", obs_d, every=2)
    speckle(b, obs_d, 0.25, 91, tags=("glass",), cell=1.0)
    _lit_where(b, "glass", lambda P: _veins(P, 93, 0.9, 0.2), vein, 0.4)
    edge(b, iron_d, ("iron",), rows=1, where="bottom")
    glow(b, ("star",), 0.6)
    glow(b, ("flare",), 0.4)
    return b


# ================================================================================================ Cyclone Rod
def _vane(w, i, azimuth, y, r0, length, height, mat, tag):
    """A thin plate standing out from the rod at ``azimuth`` degrees (from +x toward -z), as one turned cuboid."""
    k = int(round(azimuth / 90.0)) % 4
    turn = azimuth - 90.0 * round(azimuth / 90.0)
    t = 0.3
    if k == 0:
        box = (r0, y, -t, r0 + length, y + height, t)
    elif k == 1:
        box = (-t, y, -r0 - length, t, y + height, -r0)
    elif k == 2:
        box = (-r0 - length, y, -t, -r0, y + height, t)
    else:
        box = (-t, y, r0, t, y + height, r0 + length)
    kw = {"rot": ("y", turn, (0, y, 0))} if abs(turn) > 1e-6 else {}
    w.add("vane%d" % i, box, mat=mat, tag=tag, **kw)


def cyclone_rod():
    """The Cyclone Rod: a rod of pale wind steel, banded like the rod a breeze is born round, and over its head
    twenty-four vanes in a rising spiral that widens as it climbs, a wind stone at the top."""
    b, w = _weapon("cyclone_rod")
    steel, steel_d, teal, teal_d, wrap, white = ramps(
        b, "#c9d6db", "#8ea2aa", "#5fd8e8", "#2a8f9a", "#2b3f47", "#f2fdff")
    w.add("foot", (-1.5, -14, -1.5, 1.5, -12, 1.5), mat=steel_d, tag="steel")
    w.add("rod", (-1, -12, -1, 1, 28, 1), mat=steel, tag="rod")
    w.add("grip", (-1.4, -6, -1.4, 1.4, 3, 1.4), mat=wrap, tag="grip")
    for i, y in enumerate((-10, 5.5, 9.5)):
        w.add("seg%d" % i, (-1.5, y, -1.5, 1.5, y + 1.2, 1.5), mat=steel_d, tag="steel")
    for i in range(24):                             # a turn and a half, rising and widening
        _vane(w, i, i * 22.5, 11 + i * 0.68, 1.1 + i * 0.11, 1.5 + i * 0.09, 1.25,
              teal if i % 4 == 3 else steel, "vane" if i % 4 != 3 else "lit")
    w.add("crown", (-1.8, 28, -1.8, 1.8, 29, 1.8), mat=steel_d, tag="steel")
    w.add("stone", (-1.5, 29, -1.5, 1.5, 32, 1.5), mat=teal, tag="lit", rot=("y", 45, (0, 30.5, 0)))
    w.add("stone_tip", (-0.6, 32, -0.6, 0.6, 33, 0.6), mat=white, tag="lit")
    _wrap(b, "grip", teal_d, every=3)
    speckle(b, steel_d, 0.1, 101, tags=("rod", "vane"))
    edge(b, white, ("vane",), rows=1, where="top")
    glow(b, ("lit",), 0.35)
    return b


# ================================================================================================ Echo Blade
def echo_blade():
    """The Echo Blade: a blade of dark amethyst steel that forks halfway up like a tuning fork. One tine is steel,
    the other its own afterimage, pale and only half there. A crystal guard and a ring for a pommel, struck once and
    still ringing."""
    b, w = _weapon("echo_blade")
    steel, steel_d, pale, crystal, crystal_d, wrap, ghost = ramps(
        b, "#3d2c5a", "#22183a", "#f0e6ff", "#b08cf0", "#6a4ab8", "#2a1f3a", "#d8b8ff")
    w.add("ring_b", (-2.5, -11, -0.8, 2.5, -10, 0.8), mat=crystal_d, tag="ring")
    w.add("ring_l", (-2.5, -10, -0.8, -1.5, -6.5, 0.8), mat=crystal_d, tag="ring")
    w.add("ring_r", (1.5, -10, -0.8, 2.5, -6.5, 0.8), mat=crystal_d, tag="ring")
    w.add("ring_t", (-2.5, -6.5, -0.8, 2.5, -5.5, 0.8), mat=crystal_d, tag="ring")
    w.add("grip", (-1.2, -5.5, -1.2, 1.2, 4, 1.2), mat=wrap, tag="grip")
    w.add("guard", (-4.5, 4, -1.5, 4.5, 6, 1.5), mat=steel_d, tag="steel")
    w.add("shard_w", (-6, 4.5, -0.8, -4.5, 7.5, 0.8), mat=crystal, tag="crystal", rot=("z", 22.5, (-4.5, 4.5, 0)))
    w.add("shard_e", (4.5, 4.5, -0.8, 6, 7.5, 0.8), mat=crystal, tag="crystal", rot=("z", -22.5, (4.5, 4.5, 0)))
    w.add("stem", (-2.9, 6, -0.75, 2.9, 13, 0.75), mat=steel, tag="steel")
    w.add("tine_a", (-2.9, 13, -0.7, -0.9, 33, 0.7), mat=steel, tag="steel")
    w.add("tine_a_tip", (-2.6, 33, -0.6, -1.2, 35.5, 0.6), mat=steel_d, tag="steel")
    w.add("tine_b", (0.9, 13, -0.65, 2.9, 31, 0.65), mat=ghost, tag="ghost", alpha=140)
    w.add("tine_b_tip", (1.2, 31, -0.55, 2.6, 33, 0.55), mat=ghost, tag="ghost", alpha=140)
    w.add("edge_a", (-3.5, 13.5, -0.35, -2.9, 33, 0.35), mat=pale, tag="lit")
    w.add("edge_stem", (-3.5, 7, -0.35, -2.9, 13.5, 0.35), mat=pale, tag="lit")
    w.add("node", (-0.9, 12, -0.95, 0.9, 13.6, 0.95), mat=crystal, tag="lit")
    _wrap(b, "grip", steel_d, every=2)
    speckle(b, steel_d, 0.14, 111, tags=("steel",), cell=2.0)

    @b.paint
    def _rings(P):                                  # the tine rings: faint bands of light down the afterimage
        if P.tag == "ghost":
            band = np.floor(P.y) % 4 == 0
            P.set(band, pale)
    glow(b, ("lit",), 0.35)
    glow(b, ("ghost",), 0.3)
    glow(b, ("crystal",), 0.15)
    return b


# ================================================================================================ Worldbite
def worldbite():
    """Worldbite, the World Eater's last fang: a great tooth, enamel along its cutting side and a seam of void in its
    root, on a jawbone guard with its molars still in it, a grip of worldhide and a knuckle of bone with a cyan eye."""
    b, w = _weapon("worldbite")
    bone, bone_d, root, hide, hide_d, void, cyan, sinew = ramps(
        b, "#e8dcc0", "#b8a888", "#7a6a58", "#4f5d3a", "#2f3a24", "#8a3cff", "#46c8ff", "#c9b48a")
    w.add("knuckle", (-2.2, -9.5, -2.2, 2.2, -7, 2.2), mat=bone, tag="bone")
    _both_z(w, "eye", (-0.8, -8.9, 2.2, 0.8, -7.6, 2.6), mat=cyan, tag="lit")
    w.add("grip", (-1.4, -7, -1.4, 1.4, 4, 1.4), mat=hide, tag="grip")
    w.add("sinew_a", (-1.6, -3, -1.6, 1.6, -2.2, 1.6), mat=sinew, tag="sinew")
    w.add("sinew_b", (-1.6, 1.5, -1.6, 1.6, 2.3, 1.6), mat=sinew, tag="sinew")
    # the jaw: a bar of bone with molars standing on it
    w.add("jaw", (-6, 4, -1.8, 6, 7, 1.8), mat=bone_d, tag="jaw")
    for i, (x0, x1, h) in enumerate(((-5.8, -4.4, 2.0), (-4.2, -3.0, 1.4), (3.0, 4.2, 1.4), (4.4, 5.8, 2.0))):
        w.add("molar%d" % i, (x0, 7, -1.3, x1, 7 + h, 1.3), mat=bone, tag="bone")
    # the fang: rising, narrowing and bending back to +x
    segs = ((-3.5, 3.5, 7, 12, 1.5), (-3.3, 3.1, 12, 17, 1.35), (-2.7, 2.8, 17, 22, 1.2), (-1.9, 2.7, 22, 27, 1.05),
            (-1.0, 2.6, 27, 31, 0.9), (0.0, 2.4, 31, 34, 0.75), (0.8, 2.2, 34, 36.2, 0.55), (1.35, 2.0, 36.2, 37.5, 0.35))
    for i, (x0, x1, y0, y1, d) in enumerate(segs):
        w.add("fang%d" % i, (x0, y0, -d, x1, y1, d), mat=root if i == 0 else bone, tag="fang" if i else "root")
    # enamel along the cutting side, lit
    enamel = ((-4.1, -3.5, 8, 12), (-3.9, -3.3, 12, 17), (-3.3, -2.7, 17, 22), (-2.5, -1.9, 22, 27), (-1.6, -1.0, 27, 31),
              (-0.6, 0.0, 31, 34), (0.3, 0.8, 34, 36.2))
    for i, (x0, x1, y0, y1) in enumerate(enamel):
        w.add("enamel%d" % i, (x0, y0, -0.4, x1, y1, 0.4), mat=bone, tag="enamel")
    _wrap(b, "grip", hide_d, every=2)
    speckle(b, bone_d, 0.16, 121, tags=("fang", "bone", "jaw"))
    speckle(b, root, 0.3, 123, tags=("fang",), cell=1.0, base=None)

    @b.paint
    def _void(P):                                   # the pulp of the tooth: a seam of void up its root
        if P.tag in ("root", "fang") and P.face.dir in ("south", "north"):
            m = (np.abs(P.x - 0.4) < 0.6) & (P.y < 22) & (noise(P, 125, 1.0) > 0.18)
            P.set(m, void)
            P.light[m] += 0.35
    glow(b, ("enamel",), 0.3)
    glow(b, ("lit",), 0.4)
    return b


# ================================================================================================ World Splitter
def world_splitter():
    """The World Splitter: an axe whose bit is torn in two, the halves peeled apart round a seam of void with a rim
    of wrong light; a poll painted with the world it splits, a haft of black glass bound in gold."""
    b, w = _weapon("world_splitter")
    steel, steel_d, edge_c, void, wrong, gold, obs, land, sea = ramps(
        b, "#5a5668", "#2d2a36", "#dfe4ee", "#8a3cff", "#f0d0ff", "#f0c040", "#241a2c", "#4f9a4a", "#3f7fd0")
    w.add("butt", (-1.8, -12, -1.8, 1.8, -9.5, 1.8), mat=gold, tag="gold")
    w.add("haft", (-1.3, -9.5, -1.3, 1.3, 31, 1.3), mat=obs, tag="haft")
    w.add("grip", (-1.6, -8, -1.6, 1.6, 3, 1.6), mat=steel_d, tag="grip")
    w.add("band_a", (-1.7, 8, -1.7, 1.7, 9.2, 1.7), mat=gold, tag="gold")
    w.add("band_b", (-1.7, 13, -1.7, 1.7, 14.2, 1.7), mat=gold, tag="gold")
    w.add("eye", (-3, 18, -2, 3, 30, 2), mat=steel_d, tag="steel")
    w.add("spike", (-0.9, 30, -0.9, 0.9, 33.5, 0.9), mat=steel, tag="steel")
    w.add("spike_tip", (-0.45, 33.5, -0.45, 0.45, 34.5, 0.45), mat=edge_c, tag="edge")
    # the upper half of the bit, peeled up; the lower half peeled down
    up = ("z", -22.5, (-3, 25, 0))
    down = ("z", 22.5, (-3, 23, 0))
    w.add("bit_up", (-12, 25, -1.1, -3, 30, 1.1), mat=steel, tag="bit", rot=up)
    w.add("edge_up", (-13.5, 25, -0.5, -12, 31, 0.5), mat=edge_c, tag="edge", rot=up)
    w.add("bit_low", (-12, 18, -1.1, -3, 23, 1.1), mat=steel, tag="bit", rot=down)
    w.add("edge_low", (-13.5, 17, -0.5, -12, 23, 0.5), mat=edge_c, tag="edge", rot=down)
    # the seam between them: void, its lips lit with the wrong light
    w.add("seam", (-11.5, 23.2, -0.45, -3, 24.8, 0.45), mat=void, tag="void")
    w.add("lip_up", (-10, 24.8, -0.6, -3, 25.3, 0.6), mat=wrong, tag="wrong")
    w.add("lip_low", (-10, 22.7, -0.6, -3, 23.2, 0.6), mat=wrong, tag="wrong")
    # the poll: the world on the back of the axe
    w.add("poll", (3, 20, -2.4, 8, 28, 2.4), mat=sea, tag="map")
    w.add("poll_face", (8, 21, -1.9, 8.8, 27, 1.9), mat=steel_d, tag="steel")
    speckle(b, steel_d, 0.14, 131, tags=("bit", "steel"), cell=2.0)
    _wrap(b, "grip", obs, every=2)

    @b.paint
    def _map(P):                                    # land and sea on the poll
        if P.tag == "map":
            P.set(noise(P, 133, 2.0) > 0.55, land)
    edge(b, gold, ("map",), rows=1, where="both")
    glow(b, ("void",), 0.5)
    glow(b, ("wrong",), 0.5)
    glow(b, ("edge",), 0.15)
    return b


def all_exile_weapons():
    return [meteor_mace(), stormcaller_maul(), seraphine_needle(), vesper_bell(), helios_solstice(), cataclysm_rod(),
            cyclone_rod(), echo_blade(), worldbite(), world_splitter()]
