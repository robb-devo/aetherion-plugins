"""The professional builds on Morningbell, each taken from its download and fitted to its spot (2026-11-30).

Every function here starts from the author's own file in the builds folder (builds.FOLDER, isle.py --builds; the
files and their licences are listed in BUILDS.md) and changes only what the spot needs: the meadow a build was
saved in, a few bays of length, a bell in a tower that had none. What the authors built stays as they built it.
Results are cached, so a site can ask twice.
"""
import collections

import numpy as np

import builds

PLANTS = {"short_grass", "tall_grass", "fern", "large_fern", "dandelion", "poppy", "cornflower", "allium",
          "oxeye_daisy", "azure_bluet", "blue_orchid", "lily_of_the_valley", "red_tulip", "white_tulip",
          "orange_tulip", "pink_tulip", "rose_bush", "peony", "lilac", "sunflower", "sweet_berry_bush", "dead_bush",
          "pink_petals", "seagrass", "tall_seagrass", "kelp", "kelp_plant", "vine", "glow_lichen", "moss_carpet",
          "brown_mushroom", "red_mushroom", "snow"}
GROUND = {"grass_block", "dirt", "coarse_dirt", "podzol", "rooted_dirt", "mycelium", "dirt_path", "farmland",
          "moss_block", "gravel", "sand", "mud"}

_cache = {}


def get(name):
    """A build by name, prepared once per run."""
    if name not in _cache:
        _cache[name] = RECIPES[name]()
    return _cache[name]


def footprint(b, y1, y2, pred=None):
    """2-D mask [x, z] of the cells a build covers between layers y1..y2, and everything those walls enclose (a
    flood fill from the edge over the open cells)."""
    pred = pred or (lambda n: n != "air" and n not in PLANTS)
    solid = b.mask(pred)[:, y1:y2 + 1, :].any(axis=1)
    sx, sz = solid.shape
    outside = np.zeros_like(solid)
    todo = collections.deque((x, z) for x in range(sx) for z in range(sz)
                             if (x in (0, sx - 1) or z in (0, sz - 1)) and not solid[x, z])
    for p in todo:
        outside[p] = True
    while todo:
        x, z = todo.popleft()
        for nx, nz in ((x + 1, z), (x - 1, z), (x, z + 1), (x, z - 1)):
            if 0 <= nx < sx and 0 <= nz < sz and not outside[nx, nz] and not solid[nx, nz]:
                outside[nx, nz] = True
                todo.append((nx, nz))
    return ~outside


# ---------------------------------------------------------------------------------------------- the summit
CHURCH_FILE = "belltower/hyperboloid-small-medieval-church-world.zip"
CHURCH_SHA = "d5599ba77e1e7e93ad89c5346f00a6890e8e84aaf0d484871481106007732dc9"
CHURCH_BOX = (143, 51, 156, 173, 85, 174)          # in the author's world: the church and the meadow layer under it
CHURCH_BELL = (6, 27, 9)                           # (after the cut) the great bell's crown, under the belfry ceiling


def church():
    """TheHyperboloid's Small Medieval Church ("no need to give credit"), out of its world save. Two of its five
    bays come out (the nave repeats every five blocks, x 16..25), the meadow round it goes, its earth floor becomes
    a stone one, and the belfry, empty in the original, gets its great bell (the one the arrival scene looks at).
    Tower and porch at low x, apse at high x; the porch door faces -x."""
    b = builds.from_world(builds.file(CHURCH_FILE, CHURCH_SHA), CHURCH_BOX)
    b.fill(b.mask(PLANTS), "minecraft:air")
    inside = footprint(b, 1, 8)
    ground = b.mask(GROUND)[:, 0, :]
    for x in range(b.size[0]):
        for z in range(b.size[2]):
            if ground[x, z]:
                b.put(x, 0, z, ("minecraft:polished_andesite" if (x + z) % 2 else "minecraft:stone_bricks")
                      if inside[x, z] else "minecraft:air")
    b.drop_x(16, 25)
    bx, by, bz = CHURCH_BELL
    b.put(bx, by + 1, bz, "minecraft:waxed_exposed_copper")
    b.put(bx, by, bz, "minecraft:waxed_exposed_copper")
    for (dx, dz, f) in ((1, 0, "west"), (-1, 0, "east"), (0, 1, "north"), (0, -1, "south")):
        b.put(bx + dx, by, bz + dz, "minecraft:waxed_exposed_cut_copper_stairs[facing=%s,half=bottom,shape=straight,"
                                    "waterlogged=false]" % f)
    for dx in (-1, 1):
        for dz in (-1, 1):
            b.put(bx + dx, by, bz + dz, "minecraft:waxed_exposed_cut_copper_slab[type=bottom,waterlogged=false]")
    b.put(bx, by - 1, bz, "minecraft:lightning_rod[facing=down,powered=false,waterlogged=false]")
    return b.trim()


# --------------------------------------------------------------------------------------- the harbour mouth
LIGHTHOUSE_FILE = "lighthouse/meowbeard-medieval-lighthouse.schem"
LIGHTHOUSE_SHA = "2616cb771a7ecb8c11a1895fda894bf07d1ae1719aae8be51c39fb174785be27"
LIGHTHOUSE_WATER = 3            # the layer the sea reaches on its rock (the sand below it, the lanterns above it)
LIGHTHOUSE_DOOR = (10, 9, 21)   # the house door onto the west quay (lower half), in the trimmed build
LIGHTHOUSE_QUAY = (8, 9, 21)    # where the keeper stands, on the quay before that door


def lighthouse():
    """Meowbeard's Medieval Lighthouse ("you may use this everywhere"): keeper's house with a quay on the west and
    south, the tower on the rock behind it. Used as drawn, on its own rock."""
    return builds.load(builds.file(LIGHTHOUSE_FILE, LIGHTHOUSE_SHA)).trim()


# --------------------------------------------------------------------------------------------- the downs
MILL_FILE = "windmill/mrbirdy-windmill-medieval.nbt"
MILL_SHA = "64b316a991f925e5ad5d55258b24697ee9fe7dd8cb2542ab4c9535f314cf6835"
MILL_DOOR = (9, 3, 11)          # the door (lower half), facing west onto the landing
MILL_PORCH = (6, 3, 12)         # the landing beside the door, where the miller stands looking down the steps
MILL_STEPS = (6, 0, 6)          # the foot of the steps (they climb south from here to the landing, x 6..7)
# The mill's block sails come off for the sails prop (round islewalk, site_farm.mill_sails); turning.sails finds them.
# Should it ever not, name them here: dict(layers=front layers they fill, hub=(x, y) in the build, reach=blocks).
MILL_SAILS = None


def windmill():
    """MrBirdy's Windmill Medieval ("an empty shell that you're free to use"): a stone foot on a cobbled plinth,
    a timber body, four sails facing south (+z), on the west a flight of steps climbing south to a landing before
    the door; hay and barrels round its foot.
    Its lowest layer stands on the ground. Used as drawn."""
    return builds.load(builds.file(MILL_FILE, MILL_SHA)).trim()


# ------------------------------------------------------------------------------------------------ the quarry
CRANE_FILE = "crane/itzz-aspect-mini-medieval-assets.schem"
CRANE_SHA = "224e22c6cb13e22173ed9f3297d4c24e3d2fe5c06c219c410894786ad0995f95"
CRANE_BOX = (11, 0, 0, 17, 12, 16)  # in the pack: the dockside crane (the stall and the hay wagon stand at low x)
CRANE_MAST = (2, 5)                 # (after the cut) the mast's column; the stepped base round it is z 3..7


def crane():
    """Itzz_Aspect's dockside crane from the Mini Medieval Assets pack ("use these assets on your private or public
    server", credit appreciated): a timber jib on a stepped stone base, a stone counterweight behind, a pallet of
    barrels and chests on the chain. Cut out of the pack, used as drawn; the jib reaches +z."""
    b = builds.load(builds.file(CRANE_FILE, CRANE_SHA))
    b.crop(*CRANE_BOX)
    return b.trim()


# ------------------------------------------------------------------------------------------- Burr's camp
DANNYPAN_FILE = "stall/dannypan-traders-and-travellers.zip"
DANNYPAN_SHA = "882da5d332cae1d5530f9e8f8b2baa7e37e034b0c019e27681bfd4b21fce8451"
DANNYPAN_DIR = "Traders & Travellers - Dannypan - Updated Blueprints/"


def tent():
    """Dannypan's white medium tent, open at both ends (Traders & Travellers pack: "You can use them in public,
    private or paid-for commission projects. Just give credit when due."). Its lowest layer is the ground it stands
    on (grass, podzol, coarse dirt); the ridge runs along x, the open ends face -x and +x."""
    return builds.load(builds.file(DANNYPAN_FILE, DANNYPAN_SHA),
                       DANNYPAN_DIR + "Tents/Schematic/White/tent_medium_1_open.schem").trim()


def log_wagon():
    """Dannypan's large uncovered wagon with a load of oak logs (same pack and licence), the shafts to +x. Its
    lowest layer is the wheels' feet, standing on the ground."""
    return builds.load(builds.file(DANNYPAN_FILE, DANNYPAN_SHA),
                       DANNYPAN_DIR + "Trader Wagons/Schematic/large_wagon_logs_uncovered.schem").trim()


# ----------------------------------------------------------------------------------------------- the harbour
COG_FILE = "ship/diekaltehand-cog-frieda.schem"
COG_SHA = "dc5e9972df1eccbe9f0dad14fe70f235ee385e2174c82ad5eccd72ea8f8a223e"
COG_WATER = 2                   # the layer the sea reaches (the hold above it stays dry)
COG_DECK = 5                    # the main deck between the castles: bottom slabs, x 12..22
COG_MAST = (18, 10)             # the mast's column (x, z); the sail hangs forward of it, x 11..15
COG_GANGWAY = (15, 16)          # the gap in the starboard bulwark (z 15) where the gangway comes aboard
# the red bell on the sail, per layer: how far it reaches either side of the mast (none at 11: the gap above the clapper)
COG_BELL = {20: 1, 19: 2, 18: 2, 17: 2, 16: 2, 15: 3, 14: 3, 13: 4, 12: 4, 10: 1}


def cog():
    """DieKalteHand's Medieval Ship | Cog "Frieda" ("free to use my work as long as you give credits"): a cog of 27
    with fore- and sterncastle, shields along both castles, a crow's nest and one square sail braced round. The bow is
    at low x (the bowsprit reaches to x 1), the starboard side at high z.
    Her two corner markers and the crest on the sail come off; the sail gets the red bell of Morningbell's ferry (the
    Overlook card: the sail with the red bell is your ferry), on its face forward of the mast where the author had
    the crest (behind it the shrouds would cross it), and the pennant turns red with it; the starboard bulwark opens
    for the gangway, and a sheet's end that would hang over the pier goes."""
    b = builds.load(builds.file(COG_FILE, COG_SHA))
    b.fill(b.mask({"yellow_wool", "red_wool", "blue_wool"}), "minecraft:air")
    b.fill(b.mask({"green_wool"}), "minecraft:red_wool")
    mx, mz = COG_MAST
    for y, reach in COG_BELL.items():
        for z in range(mz - reach, mz + reach + 1):
            for x in range(9, mx):
                n = builds.base_name(b.palette[b.ids[x, y, z]])
                if n in ("white_wool", "white_concrete"):
                    b.put(x, y, z, "minecraft:red_" + n[len("white_"):])
                elif n == "quartz_slab" and builds.base_name(b.palette[b.ids[x + 1, y, z]]).endswith(("_wool",
                                                                                                    "_concrete")):
                    b.put(x, y, z, "minecraft:air")         # a white fold over the cloth: the bell shows through
    for x in COG_GANGWAY:
        b.put(x, COG_DECK, 15, "minecraft:oak_slab[type=bottom,waterlogged=false]")
        b.put(x, COG_DECK + 1, 15, "minecraft:air")
    b.put(15, 8, 18, "minecraft:air")
    return b


RECIPES = {
    "church": church,
    "lighthouse": lighthouse,
    "windmill": windmill,
    "crane": crane,
    "tent": tent,
    "log_wagon": log_wagon,
    "cog": cog,
}
