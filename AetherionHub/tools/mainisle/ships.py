"""Ships in the bay: thebigbaron's carrack, cog, caravels and longboat (licences in BUILDS.md beside this file).

The files are old (numeric ids, their own slab of sea) or carry things this island does not use. load() cleans one:
torches, chests and cobwebs go (light and cargo are props), the coal becomes blackstone, the ballast gravel
cobblestone, the glass that stood for rigging iron bars. moor() sets her into the bay with the sea at her own
waterline: the sea stays outside the hull, the hold is dry.

  b = ships.load("carrack")
  ships.moor(w, b, x, z, rot)          min corner of the turned hull at (x, z); returns the box and her deck marks
"""
import numpy as np
from scipy import ndimage

import assets
import builds
import plan as P
from world import base_name

# name -> (file under the assets folder, the layer of her own sea's top or None, what is known of her)
FILES = {
    "carrack": ("ablage/largecarrack1.schematic", 10),
    "cog": ("ablage/largecog1.schematic", 6),
    "longboat": ("ablage/smalllongboat1.schematic", 4),
    "caravels": ("ablage/medievalcaravels.schem", None),
}
GONE = {"wall_torch", "torch", "chest", "trapped_chest", "cobweb", "redstone_torch", "redstone_wall_torch",
        "glowstone", "sea_lantern", "lantern", "soul_lantern", "jack_o_lantern", "oak_sign", "oak_wall_sign",
        "spruce_sign", "spruce_wall_sign", "flower_pot", "brewing_stand", "cauldron", "anvil", "white_bed", "red_bed"}
SWAP = {"coal_block": "minecraft:polished_blackstone", "gravel": "minecraft:cobblestone",
        "glass": "minecraft:iron_bars", "grindstone": "minecraft:spruce_fence",
        "crafting_table": "minecraft:spruce_planks", "furnace": "minecraft:cobblestone",
        "barrel": "minecraft:spruce_planks", "iron_block": "minecraft:polished_andesite",
        "gold_block": "minecraft:yellow_terracotta", "smooth_sandstone": "minecraft:birch_planks",
        "stone": "minecraft:andesite", "hay_block": "minecraft:yellow_wool"}
VOID = "minecraft:structure_void"
_cache = {}


def load(name, part=None):
    """The cleaned ship, cut to her hull. `part`: for a file with more than one ship, which (0, 1, ...) from low x.
    Returns the Build with .waterline (the build's layer the sea's top block lies in) and .legacy."""
    key = (name, part)
    if key in _cache:
        return _cache[key]
    path, sea = FILES[name]
    src = assets.load(path)
    if src is None:
        _cache[key] = None
        return None
    b = builds.Build(src.name, src.ids.copy(), [s.replace("petrified_oak_slab", "oak_slab") for s in src.palette],
                     {}, src.data_version)
    names = [base_name(s) for s in b.palette]
    wet = np.array([n == "water" for n in names])[b.ids]
    b.fill(b.mask(GONE), "minecraft:air")
    for old, new in SWAP.items():
        m = b.mask({old})
        if m.any():
            b.fill(m, new)
    air_i = b.index("minecraft:air")
    void_i = b.index(VOID)
    if sea is not None:
        # her own sea goes; the air under her waterline is her hold
        low = np.zeros(b.ids.shape, bool)
        low[:, :sea + 1, :] = True
        hold = (b.ids == air_i) & low & ~wet
        b.ids[wet] = air_i
        b.ids[hold] = void_i
    solid = b.ids != air_i
    if part is not None:
        lab, n = ndimage.label(solid.any(axis=1), structure=np.ones((3, 3), bool))
        order = sorted(range(1, n + 1), key=lambda i: np.nonzero(lab == i)[0].min())
        order = [i for i in order if (lab == i).sum() > 40]
        keep = lab == order[part]
        b.ids[~np.repeat(keep[:, None, :], b.ids.shape[1], axis=1)] = air_i
        solid = b.ids != air_i
    xs, ys, zs = np.nonzero(solid)
    y0 = int(ys.min())
    b.crop(int(xs.min()), y0, int(zs.min()), int(xs.max()), int(ys.max()), int(zs.max()))
    b.waterline = (sea - y0) if sea is not None else None
    b.legacy = path.endswith(".schematic")
    _cache[key] = b
    return b


def set_waterline(b, layer):
    """For a ship that came without her sea: the layer the sea's top lies in; the air inside the hull below it
    becomes her hold (found by flooding each layer from its rim)."""
    air_i = b.index("minecraft:air")
    void_i = b.index(VOID)
    for y in range(0, layer + 1):
        lay = b.ids[:, y, :]
        open_ = lay == air_i
        pad = np.pad(open_, 1, constant_values=True)
        lab, n = ndimage.label(pad)
        outside = lab == lab[0, 0]
        inside = open_ & ~outside[1:-1, 1:-1]
        lay[inside] = void_i
    b.waterline = layer
    return b


def moor(w, b, x, z, rot=0, sea=P.SEA):
    """Set her into the water: the turned build's min corner at (x, z), her waterline on the sea."""
    y = sea - b.waterline
    box = builds.paste(w, b, x, y, z, rot=rot, air=False, frozen=not b.legacy)
    vid = w.id(VOID)
    x1, y1, z1, x2, y2, z2 = box
    sl = (slice(max(y1 - w.y0, 0), y2 - w.y0 + 1), slice(max(z1 - w.z0, 0), z2 - w.z0 + 1),
          slice(max(x1 - w.x0, 0), x2 - w.x0 + 1))
    sub = w.blocks[sl]
    sub[sub == vid] = w.id("minecraft:air")
    return box
