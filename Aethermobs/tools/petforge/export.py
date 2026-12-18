"""Writes what PetForge bodies become: item models and atlases for the resource pack, the CustomModelData codes,
and the catalog the plugin reads (pet-bodies.json).

The codes live in codes.json next to this file and are append-only: a part keeps its number for ever, so a pack
and a jar from different days still agree about what a number shows.
"""
import json
import math
import os

import numpy as np
from PIL import Image

import forge

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.normpath(os.path.join(HERE, "..", "..", ".."))
PACK = os.path.join(REPO, "AetherionItems", "resourcepack", "assets", "aetherion")
MODELS = os.path.join(PACK, "models", "item", "pet")
TEXTURES = os.path.join(PACK, "textures", "item", "pet")
ICONS = os.path.join(REPO, "AetherionItems", "tools", "gui_icons.json")
CATALOG = os.path.join(REPO, "Aethermobs", "src", "main", "resources", "pet-bodies.json")
CODES = os.path.join(HERE, "codes.json")
MATERIAL = "phantom_membrane"
FIRST_CODE = 20001
SWAP = {"north": "south", "south": "north", "east": "west", "west": "east", "up": "up", "down": "down"}


def _r(v):
    v = round(float(v), 4)
    return int(v) if v == int(v) else v


def load_codes():
    if os.path.exists(CODES):
        with open(CODES, encoding="utf-8") as f:
            return json.load(f)
    return {}


def code_for(codes, key):
    if key not in codes:
        codes[key] = max(list(codes.values()) + [FIRST_CODE - 1]) + 1
    return codes[key]


def part_shift(part):
    """Where the part's model origin sits relative to the bone pivot (pp), so every coordinate stays inside the
    -16..32 box a model may use. (0, 0, 0) whenever the part fits around the pivot."""
    lo = np.array([1e9] * 3)
    hi = -lo
    for c in part.cuboids:
        m = c.local()
        for corner in forge.corners(c):
            v = (m @ np.array([corner[0], corner[1], corner[2], 1.0]))[:3]
            lo = np.minimum(lo, v)
            hi = np.maximum(hi, v)
        if c.rot:
            # the element is written unturned with its own origin: its unturned box must fit as well
            for corner in forge.corners(c):
                lo = np.minimum(lo, corner)
                hi = np.maximum(hi, corner)
    if lo.min() >= -23.5 and hi.max() <= 23.5:
        return (0.0, 0.0, 0.0)
    mid = (lo + hi) / 2.0
    shift = tuple(float(round(v * 2.0) / 2.0) for v in mid)
    span = (hi - lo).max()
    if span > 47.0:
        raise ValueError("part %s is %.1f px long: more than a model can hold (47)" % (part.name, span))
    return shift


def model_json(body, part, size, texture):
    shift = part_shift(part)
    elements = []
    for c in part.cuboids:
        x0, y0, z0, x1, y1, z1 = c.box
        g = c.inflate
        frm = [8 + x0 - g - shift[0], 8 + y0 - g - shift[1], 8 + z0 - g - shift[2]]
        to = [8 + x1 + g - shift[0], 8 + y1 + g - shift[1], 8 + z1 + g - shift[2]]
        faces = {}
        for d, face in c.faces.items():
            x, y = face.rect
            k = 16.0 / size
            faces[d] = {"uv": [_r(x * k), _r(y * k), _r((x + face.w) * k), _r((y + face.h) * k)], "texture": "#0"}
        el = {"from": [_r(v) for v in frm], "to": [_r(v) for v in to], "faces": faces}
        if c.rot:
            axis, deg, origin = c.rot
            if abs(deg) > 45.0001 or abs(deg / 22.5 - round(deg / 22.5)) > 1e-6:
                raise ValueError("%s/%s: an element turns in steps of 22.5 up to 45, not %s" % (part.name, c.name, deg))
            el["rotation"] = {"origin": [_r(8 + origin[0] - shift[0]), _r(8 + origin[1] - shift[1]),
                                         _r(8 + origin[2] - shift[2])], "axis": axis, "angle": _r(deg)}
        for v in el["from"] + el["to"]:
            if v < -16 or v > 32:
                raise ValueError("%s/%s leaves the model box: %s" % (part.name, c.name, v))
        elements.append(el)
    return {"textures": {"0": texture, "particle": texture}, "elements": elements}, shift


def icon_json(body, names, size, texture):
    """One item model for menus: the named parts (a head with its ears, a collar) put together where they sit on
    the body at rest, turned three-quarters towards the viewer. Parts must hang on bones without a rest turn."""
    parts = [body.get(n) for n in names]
    root = parts[0].bone

    def offset(bone):
        x = y = z = 0.0
        while bone is not None and bone is not root:
            if any(abs(v) > 1e-9 for v in bone.rest):
                raise ValueError("%s: icon parts need bones without a rest turn (%s)" % (body.id, bone.name))
            x, y, z = x + bone.pivot[0], y + bone.pivot[1], z + bone.pivot[2]
            bone = bone.parent
        if bone is None:
            raise ValueError("%s: icon part outside the first part's bone" % body.id)
        return x, y, z

    placed = []
    lo = np.array([1e9] * 3)
    hi = -lo
    for part in parts:
        ox, oy, oz = offset(part.bone)
        for c in part.cuboids:
            x0, y0, z0, x1, y1, z1 = c.box
            g = c.inflate
            box = (x0 + ox - g, y0 + oy - g, z0 + oz - g, x1 + ox + g, y1 + oy + g, z1 + oz + g)
            placed.append((c, box, (ox, oy, oz)))
            lo = np.minimum(lo, box[:3])
            hi = np.maximum(hi, box[3:])
    mid = (lo + hi) / 2.0
    k = 16.0 / size
    elements = []
    for c, box, (ox, oy, oz) in placed:
        frm = [8 + box[i] - mid[i] for i in range(3)]
        to = [8 + box[3 + i] - mid[i] for i in range(3)]
        faces = {}
        for d, face in c.faces.items():
            x, y = face.rect
            faces[d] = {"uv": [_r(x * k), _r(y * k), _r((x + face.w) * k), _r((y + face.h) * k)], "texture": "#0"}
        el = {"from": [_r(v) for v in frm], "to": [_r(v) for v in to], "faces": faces}
        if c.rot:
            axis, deg, origin = c.rot
            el["rotation"] = {"origin": [_r(8 + origin[0] + ox - mid[0]), _r(8 + origin[1] + oy - mid[1]),
                                         _r(8 + origin[2] + oz - mid[2])], "axis": axis, "angle": _r(deg)}
        elements.append(el)
    span = float((hi - lo).max())
    scale = _r(min(1.0, 13.0 / span))
    view = {"rotation": [18, -32, 0], "translation": [0, 0, 0], "scale": [scale, scale, scale]}
    return {"textures": {"0": texture, "particle": texture}, "elements": elements,
            "display": {"gui": view, "fixed": view,
                        "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.4, 0.4, 0.4]}}}


def write(bodies, clean=True):
    codes = load_codes()
    catalog = {"version": 1, "material": MATERIAL.upper(), "species": {}}
    icons = []
    os.makedirs(MODELS, exist_ok=True)
    os.makedirs(TEXTURES, exist_ok=True)
    seen_models = set()
    for body in bodies:
        forge.shade(body)
        atlas, size = forge.pack(body)
        tex_ref = "aetherion:item/pet/%s" % body.id
        Image.fromarray(atlas, "RGBA").save(os.path.join(TEXTURES, body.id + ".png"))
        # the shiny coat: same layout, other ramps
        shiny = _shiny_atlas(body, size)
        Image.fromarray(shiny, "RGBA").save(os.path.join(TEXTURES, body.id + "_shiny.png"))
        folder = os.path.join(MODELS, body.id)
        os.makedirs(folder, exist_ok=True)
        lo, hi = body.bounds()
        ppb = float(body.ppb)
        entry = {
            "skeleton": body.skeleton,
            "dragon": bool(body.dragon),
            "size": body.size,
            "top": _r(((body.top if body.top is not None else hi[1] + 0.22 * ppb)) / ppb),
            "middle": _r(((body.middle if body.middle is not None else (lo[1] + hi[1]) / 2.0)) / ppb),
            "bodyHalf": _r(((body.body_half if body.body_half is not None else (hi[1] - lo[1]) / 4.0)) / ppb),
            "bounds": [_r(lo[0] / ppb), _r(lo[1] / ppb), _r(lo[2] / ppb), _r(hi[0] / ppb), _r(hi[1] / ppb),
                       _r(hi[2] / ppb)],
            "bones": [],
            "roles": {},
            "parts": [],
        }
        for b in body.bones:
            entry["bones"].append({"n": b.name, "p": 0 if b.parent is None else b.parent.index,
                                   "x": _r(b.pivot[0] / ppb), "y": _r(b.pivot[1] / ppb), "z": _r(b.pivot[2] / ppb),
                                   "rx": _r(b.rest[0]), "ry": _r(b.rest[1]), "rz": _r(b.rest[2])})
        for role, value in body.roles.items():
            if isinstance(value, (list, tuple)):
                entry["roles"][role] = [b.index for b in value]
            else:
                entry["roles"][role] = value.index
        index_of = {}
        for part in body.parts:
            model, shift = model_json(body, part, size, tex_ref)
            name = part.name
            with open(os.path.join(folder, name + ".json"), "w", encoding="utf-8", newline="\n") as f:
                json.dump(model, f, separators=(",", ":"))
            with open(os.path.join(folder, name + "_shiny.json"), "w", encoding="utf-8", newline="\n") as f:
                json.dump({"parent": "aetherion:item/pet/%s/%s" % (body.id, name),
                           "textures": {"0": tex_ref + "_shiny", "particle": tex_ref + "_shiny"}}, f,
                          separators=(",", ":"))
            seen_models.add((body.id, name + ".json"))
            seen_models.add((body.id, name + "_shiny.json"))
            code = code_for(codes, "%s/%s" % (body.id, name))
            shiny_code = code_for(codes, "%s/%s/shiny" % (body.id, name))
            icons.append([code, "aetherion:item/pet/%s/%s" % (body.id, name)])
            icons.append([shiny_code, "aetherion:item/pet/%s/%s_shiny" % (body.id, name)])
            if part.alt_of:
                owner = index_of[part.alt_of[0]]
                entry["parts"][owner].setdefault("alt", {})[part.alt_of[1]] = [code, shiny_code]
                continue
            index_of[name] = len(entry["parts"])
            item = {"n": name, "b": part.bone.index, "cmd": code, "shiny": shiny_code, "s": _r(16.0 / ppb),
                    "tier": part.tier}
            if any(abs(v) > 1e-9 for v in shift):
                item["o"] = [_r(shift[0] / ppb), _r(shift[1] / ppb), _r(shift[2] / ppb)]
            if part.bright:
                item["bright"] = True
            if part.shadow:
                item["shadow"] = True
            if part.view is not None:
                item["view"] = part.view
            if part.min_rarity:
                item["min"] = part.min_rarity
            entry["parts"].append(item)
        icon = getattr(body, "icon", None)
        if icon:
            model = icon_json(body, icon, size, tex_ref)
            with open(os.path.join(folder, "icon.json"), "w", encoding="utf-8", newline="\n") as f:
                json.dump(model, f, separators=(",", ":"))
            seen_models.add((body.id, "icon.json"))
            code = code_for(codes, "%s/icon" % body.id)
            icons.append([code, "aetherion:item/pet/%s/icon" % body.id])
            entry["icon"] = code
        catalog["species"][body.id] = entry
    with open(CODES, "w", encoding="utf-8", newline="\n") as f:
        json.dump(codes, f, indent=1, sort_keys=True)
    os.makedirs(os.path.dirname(CATALOG), exist_ok=True)
    with open(CATALOG, "w", encoding="utf-8", newline="\n") as f:
        json.dump(catalog, f, separators=(",", ":"))
    # the override list of the carrier material (merged into the served pack by merge_gui_overrides.py)
    with open(ICONS, encoding="utf-8") as f:
        registry = json.load(f)
    registry[MATERIAL] = sorted(icons)
    with open(ICONS, "w", encoding="utf-8", newline="\n") as f:
        json.dump(registry, f, indent=2)
        f.write("\n")
    if clean:
        # models of parts that no longer exist would stay in the pack for ever
        for species in os.listdir(MODELS):
            folder = os.path.join(MODELS, species)
            if not os.path.isdir(folder):
                continue
            for name in os.listdir(folder):
                if (species, name) not in seen_models:
                    os.remove(os.path.join(folder, name))
            if not os.listdir(folder):
                os.rmdir(folder)
    return catalog


def _shiny_atlas(body, size):
    """The same body painted with its shiny ramps (decal pixels keep their colours unless the body says otherwise)."""
    normal = body.ramps
    override = body.shiny or {}
    body.ramps = [override.get(i, forge.shiny_ramp(r)) if not isinstance(override.get(i), str) else r
                  for i, r in enumerate(normal)]
    saved = []
    for part in body.parts:
        for c in part.cuboids:
            for face in c.faces.values():
                saved.append((face, face.img.copy(), face.light.copy(), face.ramp_of.copy()))
                face.light[:] = 0
    forge.shade(body)
    atlas = np.zeros((size, size, 4), dtype=np.uint8)
    for part in body.parts:
        for c in part.cuboids:
            for face in c.faces.values():
                x, y = face.rect
                atlas[y:y + face.h, x:x + face.w] = face.img
                atlas[y - 1, x:x + face.w] = face.img[0]
                atlas[y + face.h, x:x + face.w] = face.img[-1]
                atlas[y - 1:y + face.h + 1, x - 1] = atlas[y - 1:y + face.h + 1, x]
                atlas[y - 1:y + face.h + 1, x + face.w] = atlas[y - 1:y + face.h + 1, x + face.w - 1]
    for face, img, light, ramp_of in saved:
        face.img[:] = img
        face.light[:] = light
        face.ramp_of[:] = ramp_of
    body.ramps = normal
    return atlas
