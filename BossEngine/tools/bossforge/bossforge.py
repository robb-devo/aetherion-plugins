"""BossForge: the bodies of the bosses as modelled, textured parts (2026-12-09).

Robb, on the combat strand: the T1 bosses "bitte auch einmal wirklich brutal overhaulen. visuell und alles ...
mit möglichst heftigen und smoothen custom modellen ... auf der höchst möglichen qualität". Until now a rite boss
was a vanilla mob in dyed armour. It still is one underneath (unseen: its walking, its hits and its hit box
stay), and wears a body from here: a bone tree with two-jointed limbs, every bone carrying modelled, painted parts.

Built on PetForge (Aethermobs/tools/petforge: forge.py paints and packs, render.py previews); only the export
differs. What comes out:

  * assets/aetherion/models/item/boss/<id>/<part>.json and textures/item/boss/<id>.png (one atlas per boss),
  * the CustomModelData codes on minecraft:music_disc_relic (codes.json, append-only) in gui_icons.json,
  * BossEngine/src/main/resources/boss-bodies.json for de.aetherion.bossengine.body.BossBodies: bones, parts,
    sizes and the named points (a hand, a muzzle) the kits aim effects at.

    python bossforge.py preview <out dir> [id ...]    pictures only, nothing written into the repo
    python bossforge.py write                         models, textures, codes, catalog

Space as in PetForge: +Z forward, +X left, +Y up, in boss pixels (32 to a block at size 1). A cuboid is given
relative to its bone's pivot.
"""
import json
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.normpath(os.path.join(HERE, "..", "..", ".."))
sys.path.insert(0, os.path.join(REPO, "Aethermobs", "tools", "petforge"))

import forge  # noqa: E402
import render  # noqa: E402
import export as petexport  # noqa: E402

PACK = os.path.join(REPO, "AetherionItems", "resourcepack", "assets", "aetherion")
MODELS = os.path.join(PACK, "models", "item", "boss")
TEXTURES = os.path.join(PACK, "textures", "item", "boss")
ICONS = os.path.join(REPO, "AetherionItems", "tools", "gui_icons.json")
CATALOG = os.path.join(REPO, "BossEngine", "src", "main", "resources", "boss-bodies.json")
CODES = os.path.join(HERE, "codes.json")
MATERIAL = "music_disc_relic"
FIRST_CODE = 9101
LAST_CODE = 9300          # 9301.. are the props (props.py), 9401.. the Exile pieces (exile.py)
# The monsters (monsters.py, every body id mob_*) have a range of their own, far above the Exile pieces.
MOB_FIRST = 12001
MOB_LAST = 12600
# BossBodies.NOTHING: the code of the model that shows nothing, on every material a modelled boss holds.
EMPTY_CODE = 9100
HELD = ("golden_axe", "iron_sword", "bow", "diamond_sword", "netherite_sword", "crossbow", "potion")
# What a witch in a monster body throws flies as the Veil Choir's orb (Items MonsterLooks gives the brew this code).
THROWN = ("splash_potion", "lingering_potion")
ORB = "mob_shot_orb/shot"


class Boss(forge.Body):
    """A PetForge body plus what only a boss has: the mob scale it was sized for and named points."""

    def __init__(self, sid, ppb=32):
        super().__init__(sid, "BOSS", ppb)
        self.scale_ref = 1.0          # the template's scale attribute this body's size belongs to
        self.points = {}              # name -> (bone, (x, y, z) pp in the bone's frame)
        self.clips = "HUMANOID"       # which family of moves de.aetherion.bossengine.body.BodyMoves plays

    def point(self, name, bone, at):
        self.points[name] = (bone, tuple(float(v) for v in at))


# ------------------------------------------------------------------------------------------------ building help
def flip(box):
    x0, y0, z0, x1, y1, z1 = box
    return (-x1, y0, z0, -x0, y1, z1)


def flip_rot(rot):
    if not rot:
        return rot
    axis, deg, o = rot
    return (axis, -deg if axis in ("y", "z") else deg, (-o[0], o[1], o[2]))


def add(part, name, box, side=1, **kw):
    """A cuboid given for the left side (+x); ``side`` -1 builds its mirror image (the right limb)."""
    if side < 0:
        box = flip(box)
        if kw.get("rot"):
            kw["rot"] = flip_rot(kw["rot"])
    return part.add(name, box, **kw)


def both(part, name, box, **kw):
    """A cuboid and its mirror image across x in one part (ears, tusks, straps)."""
    a = part.add(name + "_l", box, **kw)
    kw2 = dict(kw)
    if kw2.get("rot"):
        kw2["rot"] = flip_rot(kw2["rot"])
    b = part.add(name + "_r", flip(box), **kw2)
    return a, b


def noise(P, seed, cell=1.0):
    return forge.hash01(np.floor(P.x / cell + 300), np.floor(P.y / cell + 300), np.floor(P.z / cell + 300), seed)


def speckle(b, mat, share, seed, tags=None, parts=None, cell=1.0, base=None):
    """A share of the texels of the named tags or parts in another ramp (warts, soot, rust, moss)."""

    @b.paint
    def _paint(P):
        if tags is not None and P.tag not in tags:
            return
        if parts is not None and P.name not in parts:
            return
        m = noise(P, seed, cell) < share
        if base is not None:
            m = m & (P.ramp == base)
        P.set(m, mat)
    return _paint


def edge(b, mat, tags, rows=1, where="top"):
    """A trim along one edge of every face of the tagged cuboids (a gold rim, a rivet line)."""

    @b.paint
    def _paint(P):
        if P.tag not in tags or P.face.dir in ("up", "down"):
            return
        h, w = P.ramp.shape
        m = np.zeros((h, w), dtype=bool)
        if where == "top":
            m[:rows, :] = True
        elif where == "bottom":
            m[h - rows:, :] = True
        else:
            m[:rows, :] = True
            m[h - rows:, :] = True
        P.set(m, mat)
    return _paint


def glow(b, tags, amount=0.3):
    """Tagged cuboids are painted lighter than the light rules would have them (embers, lit eyes)."""

    @b.paint
    def _paint(P):
        if P.tag in tags:
            P.light += amount
    return _paint


# ------------------------------------------------------------------------------------------------ export
def write(bodies):
    codes = {}
    if os.path.exists(CODES):
        with open(CODES, encoding="utf-8") as f:
            codes = json.load(f)

    def code_for(key):
        if key not in codes:
            first, last = (MOB_FIRST, MOB_LAST) if key.startswith("mob_") else (FIRST_CODE, LAST_CODE)
            codes[key] = max([v for v in codes.values() if first <= v <= last] + [first - 1]) + 1
            if codes[key] > last:
                raise SystemExit("no code left for %s: its range ends at %d" % (key, last))
        return codes[key]

    catalog = {"version": 1, "material": MATERIAL.upper(), "bodies": {}}
    icons = []
    os.makedirs(MODELS, exist_ok=True)
    os.makedirs(TEXTURES, exist_ok=True)
    seen = set()
    for body in bodies:
        forge.shade(body)
        atlas, size = forge.pack(body)
        ref = "aetherion:item/boss/%s" % body.id
        Image.fromarray(atlas, "RGBA").save(os.path.join(TEXTURES, body.id + ".png"), optimize=True)
        folder = os.path.join(MODELS, body.id)
        os.makedirs(folder, exist_ok=True)
        ppb = float(body.ppb)
        lo, hi = body.bounds()
        r = petexport._r
        entry = {"size": r(body.size), "scaleRef": r(body.scale_ref), "clips": body.clips,
                 "height": r(hi[1] / ppb), "bones": [], "parts": [], "points": {}}
        for bone in body.bones:
            entry["bones"].append({"n": bone.name, "p": 0 if bone.parent is None else bone.parent.index,
                                   "x": r(bone.pivot[0] / ppb), "y": r(bone.pivot[1] / ppb), "z": r(bone.pivot[2] / ppb),
                                   "rx": r(bone.rest[0]), "ry": r(bone.rest[1]), "rz": r(bone.rest[2])})
        for part in body.parts:
            model, shift = petexport.model_json(body, part, size, ref)
            with open(os.path.join(folder, part.name + ".json"), "w", encoding="utf-8", newline="\n") as f:
                json.dump(model, f, separators=(",", ":"))
            seen.add((body.id, part.name + ".json"))
            code = code_for("%s/%s" % (body.id, part.name))
            icons.append([code, "aetherion:item/boss/%s/%s" % (body.id, part.name)])
            item = {"n": part.name, "b": part.bone.index, "cmd": code, "s": r(16.0 / ppb)}
            if any(abs(v) > 1e-9 for v in shift):
                item["o"] = [r(shift[0] / ppb), r(shift[1] / ppb), r(shift[2] / ppb)]
            if part.bright:
                item["bright"] = True
            if getattr(part, "alt", False):
                item["alt"] = True          # another look of a part: hidden until the fight shows it
            entry["parts"].append(item)
        for name, (bone, at) in body.points.items():
            entry["points"][name] = [bone.index, r(at[0] / ppb), r(at[1] / ppb), r(at[2] / ppb)]
        catalog["bodies"][body.id] = entry
    with open(CODES, "w", encoding="utf-8", newline="\n") as f:
        json.dump(codes, f, indent=1, sort_keys=True)
        f.write("\n")
    os.makedirs(os.path.dirname(CATALOG), exist_ok=True)
    with open(CATALOG, "w", encoding="utf-8", newline="\n") as f:
        json.dump(catalog, f, separators=(",", ":"))
        f.write("\n")
    # What a hidden boss holds is drawn as nothing: the same item with EMPTY_CODE shows a model without a pixel.
    Image.new("RGBA", (16, 16), (0, 0, 0, 0)).save(os.path.join(TEXTURES, "blank.png"), optimize=True)
    with open(os.path.join(MODELS, "empty.json"), "w", encoding="utf-8", newline="\n") as f:
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "aetherion:item/boss/blank"}}, f,
                  separators=(",", ":"))
    with open(ICONS, encoding="utf-8") as f:
        registry = json.load(f)
    # the bodies own the rows of item/boss on this material; the props (props.py, item/prop) keep theirs
    registry[MATERIAL] = sorted(icons + [row for row in registry.get(MATERIAL, [])
                                         if not row[1].startswith("aetherion:item/boss/")])
    for held in HELD:
        rows = [row for row in registry.get(held, []) if row[0] != EMPTY_CODE]
        rows.append([EMPTY_CODE, "aetherion:item/boss/empty"])
        registry[held] = sorted(rows)
    for thrown in THROWN:
        rows = [row for row in registry.get(thrown, []) if not row[1].startswith("aetherion:item/boss/")]
        if ORB in codes:
            rows.append([codes[ORB], "aetherion:item/boss/" + ORB])
        registry[thrown] = sorted(rows)
    with open(ICONS, "w", encoding="utf-8", newline="\n") as f:
        json.dump(registry, f, indent=2, sort_keys=True)
        f.write("\n")
    for boss in os.listdir(MODELS):
        folder = os.path.join(MODELS, boss)
        if not os.path.isdir(folder):
            continue
        for name in os.listdir(folder):
            if (boss, name) not in seen:
                os.remove(os.path.join(folder, name))
        if not os.listdir(folder):
            os.rmdir(folder)
    return catalog


# ------------------------------------------------------------------------------------------------ preview
def preview(bodies, out, poses=None, px=5):
    os.makedirs(out, exist_ok=True)
    for b in bodies:
        forge.shade(b)
        views = ((-32, 14), (-90, 6), (148, 16), (0, 6))
        tiles = [render.render(b, yaw=y, pitch=p, px=px, bg=(40, 44, 56, 255)) for (y, p) in views]
        for name, pose in (poses or {}).get(b.id, {}).items():
            tiles.append(render.render(b, yaw=-32, pitch=14, px=px, pose=pose, bg=(40, 44, 56, 255)))
        w = sum(t.width for t in tiles) + 8 * (len(tiles) + 1)
        h = max(t.height for t in tiles) + 16
        sheet = Image.new("RGBA", (w, h), (40, 44, 56, 255))
        x = 8
        for t in tiles:
            sheet.alpha_composite(t, (x, h - 8 - t.height))
            x += t.width + 8
        path = os.path.join(out, "boss_%s.png" % b.id)
        sheet.save(path)
        atlas, size = forge.pack(b)
        lo, hi = b.bounds()
        print("%-14s %2d bones, %2d parts, %3d cuboids, atlas %4d, %.2f blocks tall at size %.2f -> %s" % (
            b.id, len(b.bones), len(b.parts), sum(len(p.cuboids) for p in b.parts), size,
            hi[1] / b.ppb * b.size, b.size, path))


def poses(bodies, out, path, px=3):
    """A contact sheet of every move's key poses, a body a sheet: the poses BodyMovesTest wrote from the plugin's
    own tables (BossEngine/target/boss-poses.json), drawn on the forge's bodies. A look at a move without a server."""
    from PIL import ImageDraw
    data = json.load(open(path))
    os.makedirs(out, exist_ok=True)
    order = ["windup", "strike", "slam", "leap", "roar", "stagger", "draw", "loose", "reach", "snap", "spread", "death",
             "fall", "land", "hoist", "emerge", "unfurl", "rage", "cross", "kneel", "rise", "hatch", "shake", "scratch", "volley"]
    only_moves = [m for m in os.environ.get("BOSSFORGE_MOVES", "").split(",") if m]
    if only_moves:
        order = only_moves                 # any move by name, the bosses' own ones too (sweep, chainsweep, ...)
    for b in bodies:
        forge.shade(b)
        family = data[getattr(b, "clips", "HUMANOID")]
        have = set(bone.name for bone in b.bones)
        lo, hi = b.bounds()
        grow = max(hi[1] - lo[1], hi[0] - lo[0], hi[2] - lo[2]) * 0.75
        frame = ((lo[0] - grow, lo[1] - grow * 0.4, lo[2] - grow), (hi[0] + grow, hi[1] + grow * 0.6, hi[2] + grow))
        tiles = []
        for name in order:
            clip = family.get(name)
            if not clip:
                continue
            last = None
            for key in clip["keys"]:
                rot = {k: tuple(v) for k, v in key["rot"].items() if k in have}
                if not rot or rot == last:
                    continue
                last = rot
                img = render.render(b, yaw=-38, pitch=12, px=px, pose=rot, bg=(40, 44, 56, 255), frame=frame)
                ImageDraw.Draw(img).text((4, 2), "%s %.2f" % (name, key["time"]), fill=(255, 255, 255, 255))
                tiles.append(img)
        cols = 6
        rows = (len(tiles) + cols - 1) // cols
        tw = max(t.width for t in tiles)
        th = max(t.height for t in tiles)
        sheet = Image.new("RGBA", (cols * (tw + 4) + 4, rows * (th + 4) + 4), (24, 26, 34, 255))
        for i, t in enumerate(tiles):
            sheet.alpha_composite(t, (4 + (i % cols) * (tw + 4), 4 + (i // cols) * (th + 4)))
        target = os.path.join(out, "moves_%s.png" % b.id)
        sheet.save(target)
        print("%-14s %2d poses -> %s" % (b.id, len(tiles), target))


def main():
    import bodies as catalog_module
    mode = sys.argv[1] if len(sys.argv) > 1 else "preview"
    todo = catalog_module.all_bodies()
    if mode == "preview":
        out = sys.argv[2]
        only = set(sys.argv[3:])
        if only:
            todo = [b for b in todo if b.id in only]
        preview(todo, out, poses=getattr(catalog_module, "POSES", None))
    elif mode == "poses":
        out = sys.argv[2]
        here = os.path.dirname(os.path.abspath(__file__))
        source = os.path.join(here, "..", "..", "target", "boss-poses.json")
        only = set(sys.argv[3:])
        if only:
            todo = [b for b in todo if b.id in only]
        poses(todo, out, source)
    elif mode == "write":
        cat = write(todo)
        print("wrote %d boss bodies, %d parts" % (len(cat["bodies"]), sum(len(b["parts"]) for b in cat["bodies"].values())))
    else:
        raise SystemExit(__doc__)


if __name__ == "__main__":
    main()
