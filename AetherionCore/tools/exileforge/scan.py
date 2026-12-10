"""What the surveyed Exile is made of: which air is outdoors, which cells are rooms, where one can walk."""
import numpy as np
from scipy import ndimage

OPEN_NAMES = {"air", "light", "short_grass", "tall_grass", "fern", "large_fern", "vine", "glow_lichen",
              "hanging_roots", "torch", "wall_torch", "lantern", "soul_lantern", "chain", "ladder", "rail", "lever",
              "tripwire", "string", "snow", "moss_carpet", "dead_bush", "candle", "flower_pot", "pointed_dripstone",
              "dandelion", "poppy", "cornflower", "allium", "oxeye_daisy", "azure_bluet", "blue_orchid",
              "lily_of_the_valley", "rose_bush", "peony", "lilac", "sunflower", "sweet_berry_bush", "pink_petals",
              "cobweb", "water", "end_rod", "redstone_torch", "redstone_wall_torch", "soul_torch", "soul_wall_torch",
              "spore_blossom", "wheat", "carrots", "potatoes", "beetroots", "sugar_cane", "bamboo", "lily_pad",
              "amethyst_cluster", "small_amethyst_bud", "medium_amethyst_bud", "large_amethyst_bud", "cocoa",
              "brown_mushroom", "red_mushroom", "torchflower", "pitcher_plant", "big_dripleaf", "small_dripleaf",
              "cave_vines", "cave_vines_plant", "weeping_vines", "twisting_vines", "seagrass", "tall_seagrass"}
OPEN_SUFFIX = ("_sign", "_carpet", "_button", "_pressure_plate", "_banner", "_sapling", "_tulip", "_candle",
               "_torch", "_rail")


def is_open(n):
    """A cell a body can be in (no collision)."""
    return n in OPEN_NAMES or n.endswith(OPEN_SUFFIX) or n.startswith("potted_")


def is_shut(n):
    """Thin blocks that close a room without filling the cell: a room ends at them."""
    return n.endswith(("_door", "_trapdoor", "_fence_gate", "glass_pane", "_fence", "_wall")) or n == "iron_bars" \
        or n.endswith("glass")


def open_volume(w, box=None):
    v = w.is_name(is_open)[w.blocks if box is None else w.blocks[box]]
    return v


def outdoors(w, box):
    """Open cells of the box that connect to the sky above it through open cells (doors, panes and bars shut)."""
    op = open_volume(w, box)
    lab, _n = ndimage.label(op)
    sky = np.unique(lab[-1])
    sky = sky[sky != 0]
    edge = np.unique(np.concatenate([lab[:, 0].ravel(), lab[:, -1].ravel(), lab[:, :, 0].ravel(), lab[:, :, -1].ravel()]))
    keep = np.union1d(sky, edge[edge != 0])
    return np.isin(lab, keep), op


def floors(w, box, op=None):
    """Cells one can stand in: open, open above, solid below (slabs, stairs and paths count as solid below)."""
    if op is None:
        op = open_volume(w, box)
    st = np.zeros_like(op)
    st[1:-1] = op[1:-1] & op[2:] & ~op[:-2]
    return st
