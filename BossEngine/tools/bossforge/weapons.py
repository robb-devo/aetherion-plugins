"""The boss weapons as models in the hand: what a Borderlands boss drops looks like what it fought with.

    python3 weapons.py preview <dir> [id,id]   one sheet of all weapons (or of the ones named)
    python3 weapons.py write              models, atlases and the CustomModelData rows

A weapon is built upright: the grip's middle is the origin, the weapon runs up +y, its cutting side looks to -x
and it is thin along z. The display block is not guessed: it is the game's own "handheld" pose (the one every
sword and axe sprite uses), turned by the 45 degrees a sprite lies on its diagonal and moved so that our grip is
where the sprite's grip is. So a weapon sits in the fist like a vanilla one, only modelled.

The code of a weapon is its CustomModelData on its material (de.aetherion.items.item.BossWeaponLook holds the
same numbers). They are below the code of the empty model (9100, bossforge.EMPTY_CODE) on purpose: Minecraft
takes the last override at or below an item's value.
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image

import bossforge
from bossforge import Boss, noise, speckle, edge, glow, forge, render, petexport
from forge import hx, ramp

PACK = bossforge.PACK
MODELS = os.path.join(PACK, "models", "item", "weapon")
TEXTURES = os.path.join(PACK, "textures", "item", "weapon")

# id -> (material, CustomModelData, length in the hand in blocks)
WEAPONS = {
    "bridged_axe": ("golden_axe", 9001, 1.25),
    "warped_blade": ("netherite_sword", 9002, 1.3),
    "skuldugery_shortbow": ("bow", 9003, 1.15),
    "gravwell_cleaver": ("netherite_sword", 9004, 1.45),
    "parity_gauntlets": ("netherite_axe", 9005, 0.62),
    "judgment_staff": ("blaze_rod", 9006, 1.6),
    # 9007 is Vex's grappling hook (props.py). The Exile's ten: what its bosses drop, modelled like the six above.
    "meteor_mace": ("mace", 9008, 1.3),
    "stormcaller_maul": ("mace", 9009, 1.35),
    "seraphine_needle": ("iron_sword", 9010, 1.35),
    "vesper_bell": ("bell", 9011, 1.25),
    "helios_solstice": ("netherite_sword", 9012, 1.4),
    "cataclysm_rod": ("end_rod", 9013, 1.45),
    "cyclone_rod": ("breeze_rod", 9014, 1.4),
    "echo_blade": ("netherite_sword", 9015, 1.35),
    "worldbite": ("netherite_sword", 9016, 1.4),
    "world_splitter": ("netherite_axe", 9017, 1.45),
}


def ramps(b, *cols, noise_=0.03):
    return [b.ramp(ramp(c, noise=noise_)) for c in cols]


def _weapon(sid):
    b = Boss(sid, ppb=16)
    root = b.bone("root", None, (0, 0, 0))
    return b, b.part("weapon", root)


def _both_z(part, name, box, **kw):
    """A cuboid on the +z face and its mirror image on the -z face (an inlay on both cheeks of a blade)."""
    x0, y0, z0, x1, y1, z1 = box
    part.add(name + "_a", box, **kw)
    part.add(name + "_b", (x0, y0, -z1, x1, y1, -z0), **kw)


def _wrap(b, tag, band, every=3):
    """A grip wound round: every third row of texels in the darker ramp."""

    @b.paint
    def _paint(P):
        if P.tag == tag and P.face.dir not in ("up", "down"):
            P.set(np.floor(P.y) % every == 0, band)
    return _paint


# ================================================================================================ Bridged Axe
def bridged_axe():
    """The Bridge Troll's toll axe: a bearded gold bit with an ivory edge, a spike on the back, a shaft wound in
    leather and the toll coin set into both cheeks."""
    b, w = _weapon("bridged_axe")
    gold, gold_d, leather, leather_d, ivory, iron = ramps(b, "#f0c040", "#b7801f", "#6b4630", "#4a2f20", "#ece2c6", "#474a55")
    w.add("shaft", (-1.5, -11, -1.5, 1.5, 29, 1.5), mat=leather, tag="shaft")
    w.add("pommel", (-2.5, -13.5, -2.5, 2.5, -11, 2.5), mat=gold, tag="trim")
    w.add("band_low", (-2, -6.5, -2, 2, -5, 2), mat=gold_d, tag="trim")
    w.add("band_high", (-2, 5, -2, 2, 6.5, 2), mat=gold_d, tag="trim")
    w.add("collar", (-2.5, 15, -2.5, 2.5, 17.5, 2.5), mat=gold, tag="trim")
    w.add("cheek", (-3.5, 18, -1.4, 3.5, 28, 1.4), mat=gold_d, tag="blade")
    w.add("bit_neck", (-7, 19, -1.1, -3.5, 27, 1.1), mat=gold_d, tag="blade")
    w.add("bit", (-11, 16.5, -1.1, -7, 29, 1.1), mat=gold, tag="blade")
    w.add("bit_wide", (-14, 13, -1.1, -11, 30.5, 1.1), mat=gold, tag="blade")
    w.add("beard", (-14, 9, -1.1, -11.8, 13, 1.1), mat=gold, tag="blade")
    w.add("edge", (-15.5, 9, -0.5, -14, 31, 0.5), mat=ivory, tag="edge")
    w.add("back", (3.5, 20, -1.1, 6.5, 26, 1.1), mat=gold_d, tag="blade")
    w.add("back_spike", (6.5, 21.5, -0.7, 10, 24.5, 0.7), mat=ivory, tag="edge")
    w.add("cap", (-2, 29, -2, 2, 31.5, 2), mat=gold, tag="trim")
    _both_z(w, "coin", (-2.5, 20.5, 1.4, 2.5, 25.5, 2.0), mat=gold, tag="coin")
    _wrap(b, "shaft", leather_d)
    speckle(b, gold_d, 0.08, 11, tags=("blade", "trim"))
    edge(b, gold_d, ("trim",), rows=1, where="bottom")
    glow(b, ("edge",), 0.2)
    for name, face in (("coin_a", "south"), ("coin_b", "north")):
        m = w.get(name).face(face)
        for u in range(m.w):
            for v in range(m.h):
                if u in (0, m.w - 1) or v in (0, m.h - 1):
                    m.px(u, v, hx("#8a5c12"))
        for (u, v) in ((1, 1), (3, 1), (1, 3), (2, 3), (3, 3)):
            m.px(u, v, hx("#8a5c12"))
    return b


# ================================================================================================ Warped Blade
def warped_blade():
    """The Hollow Lurker's blade: ink-black, one lit edge, a vein of the same light down its middle, bone for
    guard and pommel and an eye of sculk where the guard meets the blade."""
    b, w = _weapon("warped_blade")
    ink, sculk, bone, cyan, cyan_d = ramps(b, "#141d23", "#0f3138", "#d8d2bd", "#39e0d4", "#1c8f8c")
    w.add("pommel", (-2, -9, -2, 2, -6.5, 2), mat=bone, tag="bone")
    w.add("grip", (-1.3, -6.5, -1.3, 1.3, 4, 1.3), mat=sculk, tag="grip")
    w.add("guard", (-6, 4, -1.6, 6, 6.5, 1.6), mat=bone, tag="bone")
    w.add("horn_l", (-7.5, 5, -1.2, -6, 8.5, 1.2), mat=bone, tag="bone")
    w.add("horn_r", (6, 5, -1.2, 7.5, 8.5, 1.2), mat=bone, tag="bone")
    w.add("blade", (-2.8, 6.5, -0.8, 2.8, 31, 0.8), mat=ink, tag="warp")
    w.add("tip_a", (-2, 31, -0.8, 2.2, 34, 0.8), mat=ink, tag="warp")
    w.add("tip_b", (-1, 34, -0.7, 1.4, 36.5, 0.7), mat=ink, tag="warp")
    w.add("hook", (2.8, 17.5, -0.8, 4.8, 21.5, 0.8), mat=ink, tag="warp")
    w.add("hook_tip", (4.8, 19.5, -0.6, 6, 21.5, 0.6), mat=ink, tag="warp")
    w.add("edge", (-3.7, 7.5, -0.4, -2.8, 31, 0.4), mat=cyan, tag="lit")
    w.add("edge_tip", (-2.8, 31, -0.4, -2, 34, 0.4), mat=cyan, tag="lit")
    _both_z(w, "eye", (-1.5, 4.3, 1.6, 1.5, 6.2, 2.1), mat=cyan, tag="lit")
    _wrap(b, "grip", ink, every=2)
    speckle(b, sculk, 0.10, 5, tags=("warp",), cell=2.0)

    @b.paint
    def _vein(P):                                   # the lit vein: down the middle, broken here and there
        if P.tag == "warp" and P.name == "blade" and P.face.dir in ("south", "north"):
            mid = (np.abs(P.x) < 0.55) & (noise(P, 21, 3.0) > 0.22)
            P.set(mid, cyan_d)
            P.set(mid & (noise(P, 23, 1.0) > 0.7), cyan)
    glow(b, ("lit",), 0.3)
    for name, face in (("eye_a", "south"), ("eye_b", "north")):
        e = w.get(name).face(face)
        e.px(e.w // 2, e.h // 2, hx("#06181b"))
    return b


# ================================================================================================ Skuldugery Shortbow
def skuldugery_shortbow():
    """Skuldugery's bow, cut short: charred wood that still glows in its cracks, bronze at the grip and the nocks,
    a small skull where the arrow rests."""
    b, w = _weapon("skuldugery_shortbow")
    wood, bronze, bronze_d, bone, ember, string = ramps(b, "#3a2a22", "#c08a3c", "#7d5524", "#e8dcc0", "#ff8a2a", "#d9cfb4")
    w.add("grip", (-1.8, -4, -1.6, 1.8, 4, 1.6), mat=bronze_d, tag="bronze")
    w.add("grip_band", (-2.2, -1.5, -1.9, 2.2, 1.5, 1.9), mat=bronze, tag="plate")
    limbs = ((-3.6, -0.6, 4, 9), (-6.4, -3.2, 9, 13.5), (-7.4, -4.4, 13.5, 17.5), (-5.8, -2.8, 17.5, 20.5))
    for sign, tag in ((1, "up"), (-1, "down")):
        for i, (x0, x1, y0, y1) in enumerate(limbs):
            ya, yb = (y0, y1) if sign > 0 else (-y1, -y0)
            w.add("limb_%s%d" % (tag, i), (x0, ya, -1.1, x1, yb, 1.1), mat=wood, tag="wood")
        ya, yb = (20.5, 22.5) if sign > 0 else (-22.5, -20.5)
        w.add("nock_" + tag, (-3.4, ya, -1.3, 0.2, yb, 1.3), mat=bronze, tag="plate")
    w.add("string", (-0.9, -21, -0.25, -0.4, 21, 0.25), mat=string, tag="string")
    w.add("skull", (-3.6, -1.7, -1.5, -1.8, 1.7, 1.5), mat=bone, tag="bone")
    _both_z(w, "ember", (-0.8, -0.8, 1.9, 0.8, 0.8, 2.3), mat=ember, tag="lit")

    @b.paint
    def _cracks(P):                                 # the wood is burnt through in places: it glows from inside
        if P.tag == "wood":
            crack = noise(P, 31, 1.0) > 0.86
            P.set(crack, ember)
    edge(b, bronze_d, ("plate",), rows=1, where="both")
    glow(b, ("lit",), 0.3)
    s = w.get("skull").face("west")                 # the skull looks where the arrow goes
    s.px(0, 1, hx("#1b130f"))
    s.px(2, 1, hx("#1b130f"))
    s.px(1, 2, hx("#5a4a3c"))
    return b


# ================================================================================================ Gravwell Cleaver
def gravwell_cleaver():
    """Torn from the Pathwarden: a cleaver of gate iron, broad, one edge, the fuller lit azure on one cheek and
    crimson on the other (his two blades in one), and the well it opens set into the guard."""
    b, w = _weapon("gravwell_cleaver")
    iron, iron_d, steel, wrap, wrap_d, azure, crimson, violet = ramps(
        b, "#8f95a3", "#474a55", "#dfe4ee", "#3a3140", "#221c28", "#49b6ff", "#ff4d5e", "#8a5cff")
    w.add("pommel", (-2.2, -12, -2.2, 2.2, -9, 2.2), mat=iron, tag="plate")
    w.add("grip", (-1.4, -9, -1.4, 1.4, 4, 1.4), mat=wrap, tag="grip")
    w.add("guard", (-7, 4, -1.8, 5, 6.5, 1.8), mat=iron, tag="plate")
    w.add("spine", (1.5, 6.5, -1.0, 3.5, 32, 1.0), mat=iron_d, tag="spine")
    w.add("blade", (-5, 6.5, -0.8, 1.5, 31, 0.8), mat=iron, tag="cheek")
    w.add("edge", (-6.6, 7.5, -0.4, -5, 30, 0.4), mat=steel, tag="edge")
    w.add("tip_a", (-5, 31, -0.8, 3.5, 33, 0.8), mat=iron, tag="cheek")
    w.add("tip_b", (-2.6, 33, -0.8, 3.5, 34.5, 0.8), mat=iron_d, tag="spine")
    w.add("fuller_azure", (-3.4, 9, 0.8, -2.2, 29, 1.1), mat=azure, tag="lit")
    w.add("fuller_crimson", (-3.4, 9, -1.1, -2.2, 29, -0.8), mat=crimson, tag="lit")
    _both_z(w, "well", (-2.6, 3.9, 1.8, 0.6, 6.6, 2.4), mat=wrap_d, tag="well")
    _wrap(b, "grip", wrap_d)
    speckle(b, iron_d, 0.2, 3, tags=("cheek",), cell=4.0, base=iron)
    speckle(b, steel, 0.02, 5, tags=("cheek", "plate"))
    edge(b, steel, ("plate",), rows=1, where="top")
    glow(b, ("lit", "edge"), 0.25)
    for name, face in (("well_a", "south"), ("well_b", "north")):
        f = w.get(name).face(face)
        f.rect_fill(1, 1, f.w - 1, f.h - 1, hx("#8a5cff"))
        f.px(f.w // 2, f.h // 2, hx("#e9ddff"))
    return b


# ================================================================================================ Parity Gauntlets
def parity_gauntlets():
    """McNugget's gauntlet: white plate over a golden crumb glove, a gold cuff, and one stone on each side of the
    hand, one cold and one warm: the two it wants struck in turn."""
    b, w = _weapon("parity_gauntlets")
    plate, plate_d, crumb, crumb_d, gold, gold_d, azure, warm = ramps(
        b, "#f1ede4", "#c9c2b2", "#d9912b", "#a9661a", "#f0c040", "#b7801f", "#49b6ff", "#ff7a2a")
    w.add("cuff", (-4.5, -8, -4, 4.5, -3, 4), mat=gold_d, tag="cuff")
    w.add("cuff_rim", (-5, -8.5, -4.5, 5, -7, 4.5), mat=gold, tag="rim")
    w.add("cuff_top", (-5, -3.8, -4.5, 5, -2.8, 4.5), mat=gold, tag="rim")
    w.add("wrist", (-3.8, -2.8, -3.4, 3.8, 1, 3.4), mat=crumb, tag="crumb")
    w.add("hand", (-4.6, 1, -3.8, 4.6, 7, 3.8), mat=plate, tag="plate")
    w.add("fingers", (-4.6, 7, -3.8, 4.6, 9.5, 1.2), mat=plate_d, tag="plate")
    for i in range(4):
        x0 = -4.6 + i * 2.35
        w.add("knuckle%d" % i, (x0 + 0.2, 9.5, -3.4, x0 + 1.95, 10.6, 0.6), mat=gold, tag="rim")
    w.add("thumb", (4.6, 1.5, -1.5, 6.4, 5.5, 1.5), mat=plate_d, tag="plate")
    w.add("stone_cold", (-1.6, 2.4, 3.8, 1.6, 5.6, 4.5), mat=azure, tag="lit")
    w.add("stone_warm", (-1.6, 2.4, -4.5, 1.6, 5.6, -3.8), mat=warm, tag="lit")
    for i, x in enumerate((-3.2, -0.8, 1.6)):
        w.add("tuft%d" % i, (x, -10.5 + (i % 2), -1, x + 1.6, -8.5, 1), mat=plate, tag="feather")
    speckle(b, crumb_d, 0.3, 7, tags=("crumb",))
    speckle(b, plate_d, 0.06, 9, tags=("plate",))
    edge(b, gold_d, ("rim",), rows=1, where="bottom")
    edge(b, plate_d, ("plate",), rows=1, where="bottom")
    glow(b, ("lit",), 0.3)
    return b


# ================================================================================================ Judgment Staff
def judgment_staff():
    """The Pathwarden's verdict on a pole: a staff of gate iron whose head is his gate, two posts and a lintel, with
    the judgment between them, half azure and half crimson."""
    b, w = _weapon("judgment_staff")
    iron, iron_d, steel, wrap, wrap_d, azure, crimson = ramps(
        b, "#8f95a3", "#474a55", "#dfe4ee", "#3a3140", "#221c28", "#49b6ff", "#ff4d5e")
    w.add("shaft", (-1.1, -15, -1.1, 1.1, 22, 1.1), mat=iron_d, tag="shaft")
    w.add("ferrule", (-1.6, -15, -1.6, 1.6, -12.5, 1.6), mat=iron, tag="plate")
    w.add("grip", (-1.5, -4.5, -1.5, 1.5, 4.5, 1.5), mat=wrap, tag="grip")
    w.add("collar", (-2.2, 20, -2.2, 2.2, 22.5, 2.2), mat=iron, tag="plate")
    w.add("sill", (-5, 22.5, -1.4, 5, 23.8, 1.4), mat=iron, tag="plate")
    w.add("post_l", (-5, 23.8, -1.2, -3.4, 29.4, 1.2), mat=iron, tag="plate")
    w.add("post_r", (3.4, 23.8, -1.2, 5, 29.4, 1.2), mat=iron, tag="plate")
    w.add("lintel", (-5.6, 29.4, -1.5, 5.6, 31.5, 1.5), mat=iron, tag="plate")
    w.add("verdict_azure", (-2.4, 24.4, -1.0, 0, 28.8, 1.0), mat=azure, tag="lit")
    w.add("verdict_crimson", (0, 24.4, -1.0, 2.4, 28.8, 1.0), mat=crimson, tag="lit")
    _wrap(b, "grip", wrap_d)
    speckle(b, steel, 0.03, 5, tags=("plate", "shaft"))
    edge(b, steel, ("plate",), rows=1, where="top")
    glow(b, ("lit",), 0.3)
    return b


def _deep():
    """The Deep's weapons (deep_weapons.py builds on the helpers above; its codes join WEAPONS on first use)."""
    import deep_weapons
    WEAPONS.update(deep_weapons.WEAPONS)
    return deep_weapons


def all_weapons():
    import exile_weapons                            # the Exile's ten (it builds on the helpers above)
    return [bridged_axe(), warped_blade(), skuldugery_shortbow(), gravwell_cleaver(), parity_gauntlets(),
            judgment_staff()] + exile_weapons.all_exile_weapons() + _deep().all_deep_weapons()


# ------------------------------------------------------------------------------------------------ the pose in the hand
def _rot(x, y, z):
    """Minecraft's display rotation: about x, then y, then z (degrees), as one matrix Rx.Ry.Rz."""
    x, y, z = (math.radians(v) for v in (x, y, z))
    rx = np.array([[1, 0, 0], [0, math.cos(x), -math.sin(x)], [0, math.sin(x), math.cos(x)]])
    ry = np.array([[math.cos(y), 0, math.sin(y)], [0, 1, 0], [-math.sin(y), 0, math.cos(y)]])
    rz = np.array([[math.cos(z), -math.sin(z), 0], [math.sin(z), math.cos(z), 0], [0, 0, 1]])
    return rx @ ry @ rz


# The game's item/handheld: (rotation, translation, scale), and where a sprite's grip is from the sprite's middle.
HANDHELD = {"thirdperson_righthand": ((0, -90, 55), (0, 4.0, 0.5), 0.85),
            "firstperson_righthand": ((0, -90, 25), (1.13, 3.2, 1.13), 0.68)}
SPRITE_GRIP = np.array([-4.5, -4.5, 0.0])
SPRITE_LENGTH = 17.0        # a sword sprite from pommel to tip, in texels


def display(length, grip, blocks):
    """The display block of an upright weapon ``length`` texels long whose grip is ``grip`` texels from its
    middle, shown ``blocks`` long in the third person."""
    out = {}
    for name, (rot, move, scale) in HANDHELD.items():
        # as long in the first person, against a vanilla sword, as it is in the third
        k = blocks * 16.0 / (length * 0.85)
        mine = scale * k
        turned = (rot[0], rot[1], rot[2] - 45)
        at = np.array(move) + _rot(*rot) @ (scale * SPRITE_GRIP) - _rot(*turned) @ (mine * np.array(grip))
        out[name] = {"rotation": list(turned), "translation": [round(float(v), 2) for v in at],
                     "scale": [round(mine, 3)] * 3}
    icon = round(20.0 / length, 3)
    out["gui"] = {"rotation": [0, 0, -45], "translation": [0, 0, 0], "scale": [icon] * 3}
    out["ground"] = {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [round(11.0 / length, 3)] * 3}
    out["fixed"] = {"rotation": [0, 180, 45], "translation": [0, 0, 0], "scale": [round(22.0 / length, 3)] * 3}
    return out


def write():
    os.makedirs(MODELS, exist_ok=True)
    os.makedirs(TEXTURES, exist_ok=True)
    with open(bossforge.ICONS, encoding="utf-8") as f:
        registry = json.load(f)
    aliases = _deep().ALIASES
    ours = {code for (_m, code, _b) in WEAPONS.values()} | {code for (_m, code) in aliases}
    for material in {m for (m, _c, _b) in WEAPONS.values()} | {m for (m, _c) in aliases}:
        registry[material] = [row for row in registry.get(material, []) if row[0] not in ours]
    for body in all_weapons():
        material, code, blocks = WEAPONS[body.id]
        forge.shade(body)
        atlas, size = forge.pack(body)
        ref = "aetherion:item/weapon/%s" % body.id
        Image.fromarray(atlas, "RGBA").save(os.path.join(TEXTURES, body.id + ".png"), optimize=True)
        part = body.parts[0]
        model, shift = petexport.model_json(body, part, size, ref)
        lo, hi = body.bounds()
        length = hi[1] - lo[1]
        model["gui_light"] = "front"
        model["display"] = display(length, (-shift[0], -shift[1], -shift[2]), blocks)
        for d in model["display"].values():
            if any(abs(v) > 80 for v in d["translation"]) or d["scale"][0] > 4:
                raise SystemExit("%s: a display value the game would clamp: %s" % (body.id, d))
        with open(os.path.join(MODELS, body.id + ".json"), "w", encoding="utf-8", newline="\n") as f:
            json.dump(model, f, separators=(",", ":"))
        registry.setdefault(material, []).append([code, ref])
        registry[material] = sorted(registry[material])
        print("%-20s %-16s %d  %2d cuboids, atlas %3d, %.1f texels long" % (
            body.id, material, code, len(part.cuboids), size, length))
    for (material, code), sid in sorted(aliases.items()):
        registry[material] = sorted(registry.setdefault(material, []) + [[code, "aetherion:item/weapon/%s" % sid]])
    with open(bossforge.ICONS, "w", encoding="utf-8", newline="\n") as f:
        json.dump(registry, f, indent=2, sort_keys=True)
        f.write("\n")


def preview(out, only=None):
    os.makedirs(out, exist_ok=True)
    tiles = []
    for body in all_weapons():
        if only and body.id not in only:
            continue
        forge.shade(body)
        for yaw in (-90, -55, 90):
            tiles.append(render.render(body, yaw=yaw, pitch=8, px=9, bg=(40, 44, 56, 255)))
    h = max(t.height for t in tiles) + 16
    w = sum(t.width for t in tiles) + 8 * (len(tiles) + 1)
    sheet = Image.new("RGBA", (w, h), (40, 44, 56, 255))
    x = 8
    for t in tiles:
        sheet.alpha_composite(t, (x, h - 8 - t.height))
        x += t.width + 8
    path = os.path.join(out, "weapons.png")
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
