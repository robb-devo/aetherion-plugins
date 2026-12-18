"""Checks a built main island against the rules of docs/mainisland/HANDOFF.md.

  python check.py <out dir of isle.py> [--only blocks,trees,...] [--list n]

Reads the dump, isle.json, fields.npz and props.json that isle.py wrote. Every check prints one line per finding group and the
whole run ends with a table; exit code 1 when a check that must be green is not. The checks:

  blocks   nothing in the palette that does not belong on the island (lights, containers, work blocks, ...);
           minable blocks only in the mine; sand and gravel lie on something; snow keeps away from lamps;
           slime only as the four pads
  loose    nothing hangs in the air: every piece that is not joined to the island is a rock of its own off the rim
  trees    the felling rule (Foraging, ForagingListener.createJob): no timber of a building stands in a cluster of
           logs that leaves touch, and no wooden fence, stair, slab, trapdoor, sign or ladder touches a tree
  water    every water cell is held (nothing to flow into) apart from the falls
  roads    no step between neighbouring road cells, the head room over every road, bridges belong to the plan
  stages   every NPC of the roster has a stage; floor, air, the room beside and before it; twelve blocks apart
  lamps    every lamp hangs free and has something to hang on; none stands in an NPC's talk space
  marks    every mark lies in the world and in the open
  arena    the Colosseum's sand is flat and free inside the zone's radius
  pets     every habitat disk lies on the island and holds what it claims; the strict areas cover the island and
           keep off the other isles' boxes
  props    every note has its prop and every lamp mark its lamp and a light block; no prop stands in a block, in
           an NPC's talk room or with its body on a road; every barrier belongs to a prop; props per chunk
  paths    the foot paths walked cell by cell (pathscan.py): no jump, cliff, stray or ragged stair, no tilt across
           the way, no trench, wall of earth, drop, hole, low head room or speckle of another material
  windows  every window is whole (winscan.py): a rectangle of glass in a closed frame, panes joined, nothing
           right before or behind the glass nor a wall one block beyond it, shutters in pairs, whole sills;
           what a later pass did to a window (winscan.blame) is a note that names it
  secret   the Hollow (secret.py) walked as a player moves (Walker): from the mouth to the room and back from every
           stand, crouching where it must; no drop over three blocks, no edge over nothing, no other way in, no
           water, nothing lit near the mouth, the two pads by the room's door empty
"""
import json
import math
import os
import sys

import numpy as np
from scipy import ndimage

import land
import plan as P

# ------------------------------------------------------------------------------------------------- the roster
# Every NPC id of the live game that stands on the main island (AetherionQuests npcs.yml; the Veil Quay's
# ferryman and the other isles' people are not ours).
ROSTER = """ledger quartermaster vince bookie liquidator isle_clerk trader auction_house bazaar gear_trader fence
larder bench_cynic dust lost_tourist painter rook booster_tutor
egon fishmonger fisher merchant town_crier harbourmaster crane_hand lighthouse_keeper shanty_busker lamp_lighter
street_sweeper dock_scaler fry_gossip rivet dockhand
foreman quarry_broker ore_ledger slag_poet surveyor
farmer lark pet_scout chicken_keeper farm_isle_guide beekeeper
vex ash_scout rite_keeper
arena_proctor sphere_proctor tollkeeper
lumberjack timber_clerk mushroom_forager forage_pad_guide hermit""".split()

TALK_APART = 12.0                                # blocks between two talking NPCs
SIDE, HIGH, FRONT = 3, 4, 3                      # a stage: clear cells to each side, air above the feet, floor before

# ------------------------------------------------------------------------------------------------- block classes
LIGHTS = {"torch", "wall_torch", "soul_torch", "soul_wall_torch", "redstone_torch", "redstone_wall_torch", "lantern",
          "soul_lantern", "glowstone", "sea_lantern", "shroomlight", "jack_o_lantern", "redstone_lamp", "end_rod",
          "campfire", "soul_campfire", "glow_lichen", "ochre_froglight", "verdant_froglight", "pearlescent_froglight",
          "magma_block", "lava", "fire", "soul_fire", "beacon", "conduit", "crying_obsidian", "respawn_anchor",
          "sea_pickle", "glow_berries"}
WORK = {"chest", "trapped_chest", "barrel", "furnace", "blast_furnace", "smoker", "crafting_table", "anvil",
        "chipped_anvil", "damaged_anvil", "grindstone", "smithing_table", "fletching_table", "cartography_table",
        "loom", "stonecutter", "brewing_stand", "cauldron", "water_cauldron", "lava_cauldron", "powder_snow_cauldron",
        "composter", "lectern", "enchanting_table", "hopper", "dropper", "dispenser", "jukebox", "note_block",
        "beehive", "bee_nest", "spawner", "ender_chest", "chiseled_bookshelf", "decorated_pot", "crafter", "observer",
        "piston", "sticky_piston", "lever", "tripwire_hook", "daylight_detector", "target", "tnt", "lightning_rod",
        "armor_stand", "item_frame", "glow_item_frame", "scaffolding", "dragon_egg", "end_portal_frame"}
ODD = {"vine", "sugar_cane", "sweet_berry_bush", "spore_blossom", "mycelium", "soul_sand", "soul_soil", "cobweb",
       "structure_void", "structure_block", "command_block", "jigsaw", "ice", "packed_ice", "blue_ice",
       "frosted_ice", "powder_snow", "cactus", "chorus_plant", "chorus_flower", "nether_wart", "weeping_vines",
       "twisting_vines", "weeping_vines_plant", "twisting_vines_plant", "kelp", "kelp_plant", "seagrass",
       "tall_seagrass", "turtle_egg", "sniffer_egg", "frogspawn", "pointed_dripstone", "budding_amethyst",
       "redstone_wire", "repeater", "comparator", "honey_block", "sponge", "wet_sponge", "cake",
       "petrified_oak_slab", "bedrock", "obsidian", "netherrack", "end_stone", "moving_piston", "nether_portal",
       "end_portal", "end_gateway", "reinforced_deepslate", "suspicious_sand", "suspicious_gravel", "hanging_roots"}
ODD_ENDS = ("_bed", "_sapling", "_propagule", "_shulker_box", "shulker_box", "_candle", "candle", "_banner",
            "_wall_banner", "_head", "_skull", "_coral", "_coral_fan", "_coral_block", "_coral_wall_fan",
            "_glazed_terracotta", "_pressure_plate", "_button", "_sign", "_hanging_sign",
            "_command_block", "_sculk", "_cake", "_rail")
ODD_STARTS = ("sculk", "infested_", "copper_", "exposed_", "weathered_", "oxidized_", "cut_copper", "raw_")
MINABLE = {"stone", "deepslate", "coal_block", "copper_block", "iron_block", "gold_block", "redstone_block",
           "lapis_block", "diamond_block", "emerald_block", "netherite_block", "quartz_block", "raw_iron_block",
           "raw_copper_block", "raw_gold_block", "ancient_debris", "amethyst_cluster"}
GRAVITY = {"sand", "red_sand", "gravel"}
PLANTS = {"short_grass", "tall_grass", "fern", "large_fern", "dead_bush", "pink_petals", "dandelion", "poppy",
          "blue_orchid", "allium", "azure_bluet", "red_tulip", "orange_tulip", "white_tulip", "pink_tulip",
          "oxeye_daisy", "cornflower", "lily_of_the_valley", "sunflower", "lilac", "rose_bush", "peony",
          "brown_mushroom", "red_mushroom", "wheat", "carrots", "potatoes", "beetroots", "small_dripleaf",
          "big_dripleaf", "big_dripleaf_stem", "bamboo", "cave_vines", "cave_vines_plant", "torchflower"}
OPEN = {"air", "light", "cave_air"} | PLANTS       # nothing to bump into (and what water flows into)
GROUND = {"grass_block", "dirt", "coarse_dirt", "podzol", "rooted_dirt", "moss_block", "mud", "sand", "gravel",
          "clay", "farmland", "dirt_path", "packed_mud", "snow_block"}
CANOPY = {"nether_wart_block", "warped_wart_block", "shroomlight", "azalea", "flowering_azalea", "mangrove_roots",
          "muddy_mangrove_roots", "vine", "glow_lichen"}
WOODS = ("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "bamboo", "crimson",
         "warped", "pale")
DECOR_ENDS = ("_fence", "_fence_gate", "_slab", "_stairs", "_trapdoor", "_button", "_pressure_plate")


def is_log(b):
    return b.endswith(("_log", "_wood", "_stem", "_hyphae"))


def is_canopy(b):
    return b.endswith("_leaves") or b.endswith("_sapling") or b in CANOPY


def is_decor(b):
    """What the felling takes away with a tree (ForagingListener.isTreeDecor)."""
    if b == "ladder" or "sign" in b:
        return True
    return any(wd in b for wd in WOODS) and b.endswith(DECOR_ENDS)


def is_odd(b):
    if b.endswith("_ore") or b in ("stone_button", "rail"):             # ore: the mine's; buttons: the ships' rivets
        return False
    return b in ODD or b.endswith(ODD_ENDS) or b.startswith(ODD_STARTS)


# ------------------------------------------------------------------------------------------------- the dump
class Dump:
    def __init__(self, out):
        self.out = out
        with open(os.path.join(out, "dump", "meta.json"), encoding="utf-8") as fh:
            m = json.load(fh)
        self.x0, self.y0, self.z0, self.sx, self.sy, self.sz = (m[k] for k in ("x0", "y0", "z0", "sx", "sy", "sz"))
        self.bl = np.memmap(os.path.join(out, "dump", "blocks.u16"), dtype=np.uint16, mode="r",
                            shape=(self.sy, self.sz, self.sx))
        self.pal = [p.replace("minecraft:", "") for p in m["palette"]]
        self.base = [p.split("[")[0] for p in self.pal]
        with open(os.path.join(out, "isle.json"), encoding="utf-8") as fh:
            self.isle = json.load(fh)
        f = np.load(os.path.join(out, "fields.npz"))
        self.f = {k: f[k] for k in f.files}
        self.window = tuple(self.isle["window"])
        used = np.zeros(len(self.pal), bool)
        self.layers = []                                                 # the layers that hold anything
        air = self.lut(lambda b, s: b == "air")
        for iy in range(self.sy):
            u = np.unique(self.bl[iy])
            used[u] = True
            if not air[u].all():
                self.layers.append(iy)
        self.used = used
        self.open = self.lut(lambda b, s: b in OPEN or b.endswith("_carpet") or b in ("snow", "rail", "torch"))

    def lut(self, pred):
        return np.array([bool(pred(b, s)) for b, s in zip(self.base, self.pal)], bool)

    def where(self, lut):
        """World coordinates (n, 3: x, y, z) of every cell whose block the table marks."""
        if not (lut & self.used).any():
            return np.zeros((0, 3), np.int64)
        out = []
        for iy in self.layers:
            zz, xx = np.nonzero(lut[self.bl[iy]])
            if len(zz):
                out.append(np.stack([xx + self.x0, np.full(len(xx), iy + self.y0), zz + self.z0], axis=1))
        return np.concatenate(out) if out else np.zeros((0, 3), np.int64)

    def inside(self, x, y, z):
        return 0 <= x - self.x0 < self.sx and 0 <= y - self.y0 < self.sy and 0 <= z - self.z0 < self.sz

    def id(self, x, y, z):
        return int(self.bl[y - self.y0, z - self.z0, x - self.x0])

    def name(self, x, y, z):
        return self.base[self.id(x, y, z)] if self.inside(x, y, z) else "air"

    def state(self, x, y, z):
        return self.pal[self.id(x, y, z)] if self.inside(x, y, z) else "air"

    def free(self, x, y, z):
        return not self.inside(x, y, z) or bool(self.open[self.id(x, y, z)])

    def volume(self, lut, ya, yb):
        return lut[np.asarray(self.bl[ya:yb])]


def groups(cells, tile=16, most=8):
    """Where a set of cells lies: the fullest tiles, as 'x z (y) n'."""
    if not len(cells):
        return ""
    cells = np.asarray(cells)
    keys = (cells[:, 0] // tile) * 100003 + (cells[:, 2] // tile)
    order = np.argsort(keys, kind="stable")
    uk, first, cnt = np.unique(keys[order], return_index=True, return_counts=True)
    top = np.argsort(-cnt)[:most]
    parts = []
    for i in top:
        x, y, z = cells[order[first[i]]]
        parts.append("%d %d %d (%d)" % (x, y, z, cnt[i]))
    more = len(uk) - len(top)
    return "; ".join(parts) + (" and %d more places" % more if more > 0 else "")


class Report:
    def __init__(self):
        self.rows = []

    def add(self, check, ok, text, must=True):
        self.rows.append((check, ok, text, must))
        print("  %-4s %s" % ("ok" if ok else ("FAIL" if must else "note"), text))

    def failed(self):
        return [r for r in self.rows if not r[1] and r[3]]


# ------------------------------------------------------------------------------------------------- blocks
def in_mine(cells):
    """The Shabby Mine's rock: the ore hall, its tunnel and the rock around them, and the two deep levels under
    them inside the mine's ball (stone and ore on purpose)."""
    import mine
    hx, hz, rx, rz = mine.HALL
    x, y, z = cells[:, 0], cells[:, 1], cells[:, 2]
    box = (x >= mine.PORTAL_X - 6) & (x <= hx + rx + 14) & (z >= hz - rz - 14) & (z <= hz + rz + 14)
    box &= (y <= mine.HEAD_Y + 2) & (y >= mine.FLOOR - 12)
    (cx, cy, cz), r = mine.ZONE
    ball = (x - cx) ** 2 + (y - cy) ** 2 + (z - cz) ** 2 <= r * r
    return box | (ball & (y <= mine.FLOOR - 4))


def check_blocks(d, rep):
    seen = sorted(set(b for b, u in zip(d.base, d.used) if u))
    # one work block stands on purpose: the smith's anvil (mark forge_anvil). The game looks for it beside Temper
    forge = d.isle["marks"].get("forge_anvil")
    anvils = [tuple(int(v) for v in c) for c in d.where(d.lut(lambda b, s: b == "anvil"))]
    if forge is not None or anvils:
        st = next((n for n in d.isle["notes"] if n["key"] == "stage" and n.get("name") == "booster_tutor"), None)
        # at his elbow (the scene swings his arm where he stands), on his floor, and behind his talk plane
        ok = forge is not None and anvils == [tuple(forge)] and st is not None \
            and max(abs(forge[0] - st["x"]), abs(forge[2] - st["z"])) == 1 and forge[1] == st["y"] \
            and d.free(forge[0], forge[1] + 1, forge[2]) and d.name(forge[0], forge[1] - 1, forge[2]) != "cauldron"
        if ok:
            fx, fz = {"north": (0, -1), "south": (0, 1), "west": (-1, 0), "east": (1, 0)}[st["facing"]]
            ok = (forge[0] - st["x"]) * fx + (forge[2] - st["z"]) * fz < 0
        rep.add("blocks", ok, "the smith's anvil: %s; anvil blocks at %s; free-standing, at Temper's elbow and "
                "behind his talk plane" % (forge, anvils))
    for label, pred in (("lights", lambda b: b in LIGHTS),
                        ("containers and work blocks", lambda b: b in WORK and not (b == "anvil" and forge)),
                        ("blocks that do not belong", is_odd)):
        bad = [b for b in seen if pred(b)]
        # the vine curtain over a grotto chest's crack (hidden.py) is the chest's own: within 6 blocks of its cell
        grottos = [c["cell"] for c in d.isle["marks"].get("chests", ()) if c.get("how") == "grotto"]
        curtain = 0
        for b in bad[:]:
            cells = d.where(d.lut(lambda bb, s, b=b: bb == b))
            if b == "vine" and grottos:
                rest = [c for c in cells if not any(max(abs(int(c[0]) - g[0]), abs(int(c[1]) - g[1]),
                                                        abs(int(c[2]) - g[2])) <= 6 for g in grottos)]
                curtain += len(cells) - len(rest)
                cells = rest
                if not cells:
                    bad.remove(b)
                    continue
            rep.add("blocks", False, "%s: %s x%d at %s" % (label, b, len(cells), groups(cells)))
        if curtain:
            rep.add("blocks", True, "the grotto chests' vine curtains: %d vines" % curtain, must=False)
        if not bad:
            rep.add("blocks", True, "%s: none" % label)
    lit = [s for s, u in zip(d.pal, d.used) if u and "lit=true" in s]
    rep.add("blocks", not lit, "lit blocks: %s" % (", ".join(lit) or "none"))
    # slime is the pads' own block (the Hub launches whoever stands on slime inside a pad's box): there and only there
    slime = d.where(d.lut(lambda b, s: b == "slime_block"))
    want, x1, z1, x2, z2 = set(), *d.window
    for k, m in d.isle["marks"].items():
        if k.startswith("leap_") and isinstance(m, dict):
            a, y, c, b, _, e = m["pad"]
            if x1 <= a and b <= x2 and z1 <= c and e <= z2:
                want |= {(x, y, z) for x in range(a, b + 1) for z in range(c, e + 1)}
    have = {tuple(int(v) for v in c) for c in slime}
    capped = [c for c in sorted(want & have) if not (d.free(c[0], c[1] + 1, c[2]) and d.free(c[0], c[1] + 2, c[2]))]
    rep.add("blocks", have == want and not capped, "slime: %d cells, the pads' %d; elsewhere %d, missing %d, under "
            "something %d" % (len(have), len(want), len(have - want), len(want - have), len(capped)))
    # minable blocks only in the mine
    cells = d.where(d.lut(lambda b, s: b in MINABLE or b.endswith("_ore")))
    out = cells[~in_mine(cells)] if len(cells) else cells
    rep.add("blocks", not len(out), "minable blocks outside the mine: %d of %d%s"
            % (len(out), len(cells), " at " + groups(out) if len(out) else ""))
    # sand, gravel: something under them
    cells = d.where(d.lut(lambda b, s: b in GRAVITY or b.endswith("_concrete_powder")))
    loose = np.zeros(len(cells), bool)
    hold = ~d.lut(lambda b, s: b in OPEN or b == "water" or b.endswith("_carpet"))
    for i0 in range(0, len(cells), 2_000_000):
        c = cells[i0:i0 + 2_000_000]
        iy = np.clip(c[:, 1] - 1 - d.y0, 0, d.sy - 1)
        under = d.bl[iy, c[:, 2] - d.z0, c[:, 0] - d.x0]
        loose[i0:i0 + len(c)] = ~hold[under] & (c[:, 1] - 1 >= d.y0)
    rep.add("blocks", not loose.any(), "sand and gravel with nothing under them: %d of %d%s"
            % (int(loose.sum()), len(cells), " at " + groups(cells[loose]) if loose.any() else ""))
    # leaves: placed ones never decay
    drift = [s for s, u in zip(d.pal, d.used) if u and s.split("[")[0].endswith("_leaves") and "persistent=true" not in s]
    rep.add("blocks", not drift, "leaves that could decay: %s" % (", ".join(drift) or "none"))
    # waterlogged blocks and flowing water are listed, not judged
    flow = [s for s, u in zip(d.pal, d.used) if u and s.startswith("water[") and "level=0" not in s]
    rep.add("blocks", True, "flowing water states in use: %d" % len(flow), must=False)
    # snow melts at block light 12: a lamp (15) reaches that three cells out
    snow = d.where(d.lut(lambda b, s: b == "snow"))
    near = 0
    if len(snow):
        lamps = np.array([[l["x"], l["y"], l["z"]] for l in d.isle["lamps"]] or [[0, -999, 0]])
        for l in lamps:
            near += int((np.abs(snow - l).sum(axis=1) <= 3).sum())
    rep.add("blocks", near == 0, "snow layers within three cells of a lamp: %d of %d" % (near, len(snow)))
    farm = d.where(d.lut(lambda b, s: b == "farmland"))
    rep.add("blocks", True, "farmland: %d cells (the fields of Clucksworth; the server keeps them from trampling)"
            % len(farm), must=False)


# ------------------------------------------------------------------------------------------------- loose pieces
def check_loose(d, rep):
    """Everything is one piece with the island (26 neighbours; water joins, air, light and barrier do not), apart
    from the stacks and skerries off the rim, which are rock. dress.sweep takes the crumbs away; what is left here
    was built in the air by mistake."""
    import dress
    ya, yb = min(d.layers), max(d.layers) + 1
    lab, loose = dress.pieces(np.asarray(d.bl[ya:yb]), d.base)
    rocks, bad = 0, []
    for size, sl, k, rocky in loose:
        if size >= 600 and rocky > 0.85:
            rocks += 1
            continue
        mine = lab[sl] == k
        ids, n = np.unique(np.asarray(d.bl[ya:yb][sl])[mine], return_counts=True)
        what = d.base[int(ids[n.argmax()])]
        bad.append("%d of %s at %d %d %d" % (size, what, (sl[2].start + sl[2].stop) // 2 + d.x0,
                                              sl[0].start + ya + d.y0, (sl[1].start + sl[1].stop) // 2 + d.z0))
    rep.add("loose", not bad, "pieces hanging in the air: %d%s" % (len(bad), ": " + "; ".join(bad[:12]) if bad else ""))
    rep.add("loose", True, "%d rocks of their own off the rim" % rocks, must=False)


# ------------------------------------------------------------------------------------------------- trees
def check_trees(d, rep):
    logl, canl, decl = d.lut(lambda b, s: is_log(b)), d.lut(lambda b, s: is_canopy(b)), d.lut(lambda b, s: is_decor(b))
    ys = [iy for iy in d.layers if (logl | canl)[np.unique(d.bl[iy])].any()]
    if not ys:
        rep.add("trees", True, "no wood")
        return
    ya, yb = max(min(ys) - 1, 0), min(max(ys) + 2, d.sy)
    LOG, CAN = d.volume(logl, ya, yb), d.volume(canl, ya, yb)
    full = np.ones((3, 3, 3), bool)
    lab, n = ndimage.label(LOG, structure=full)
    touch = ndimage.binary_dilation(CAN, structure=full) & LOG
    live = np.zeros(n + 1, bool)
    live[np.unique(lab[touch])] = True
    live[0] = False
    LIVE = live[lab]
    del touch
    tree = np.zeros(LOG.shape, bool)
    t = d.f.get("trees")
    if t is not None and len(t):
        ix, iy, iz = t[:, 0] - d.x0, t[:, 1] - d.y0 - ya, t[:, 2] - d.z0
        ok = (ix >= 0) & (ix < d.sx) & (iz >= 0) & (iz < d.sz) & (iy >= 0) & (iy < yb - ya)
        tree[iy[ok], iz[ok], ix[ok]] = True
    bad = LIVE & ~tree
    ids = np.unique(lab[bad])
    rep.add("trees", True, "%d clusters of wood, %d of them trees (leaves touch them)" % (n, int(live.sum())), must=False)
    if len(ids):
        zz = np.argwhere(bad)
        cells = np.stack([zz[:, 2] + d.x0, zz[:, 0] + ya + d.y0, zz[:, 1] + d.z0], axis=1)
        kinds = sorted(set(d.base[int(i)] for i in np.unique(np.asarray(d.bl[ya:yb])[bad])))
        rep.add("trees", False, "timber that a player could fell (not a tree's wood, in a cluster leaves touch): "
                "%d cells in %d clusters (%s) at %s" % (len(cells), len(ids), ", ".join(kinds), groups(cells, 8, 14)))
    else:
        rep.add("trees", True, "no building's timber stands in a tree")
    # what a falling tree would take with it: decor beside a tree's wood, or against its crown
    lc, nc = ndimage.label(CAN)                                          # crowns hang together by faces
    seed = ndimage.binary_dilation(LIVE, structure=full) & CAN
    att = np.zeros(nc + 1, bool)
    att[np.unique(lc[seed])] = True
    att[0] = False
    CROWN = att[lc]
    del lc, seed
    DEC = d.volume(decl, ya, yb)
    hit = DEC & ~tree & (ndimage.binary_dilation(LIVE, structure=full) | ndimage.binary_dilation(CROWN))
    if hit.any():
        zz = np.argwhere(hit)
        cells = np.stack([zz[:, 2] + d.x0, zz[:, 0] + ya + d.y0, zz[:, 1] + d.z0], axis=1)
        kinds = sorted(set(d.base[int(i)] for i in np.unique(np.asarray(d.bl[ya:yb])[hit])))
        rep.add("trees", False, "wooden parts a falling tree would take along: %d cells (%s) at %s"
                % (len(cells), ", ".join(kinds), groups(cells, 8, 14)))
    else:
        rep.add("trees", True, "no fence, stair, slab, trapdoor, sign or ladder touches a tree")


# ------------------------------------------------------------------------------------------------- water
def check_water(d, rep):
    src = d.lut(lambda b, s: b == "water" and ("[" not in s or "level=0" in s))
    wet = d.lut(lambda b, s: b == "water" or "waterlogged=true" in s)
    runs = d.open & ~wet
    leak = []
    total = 0
    for iy in d.layers:
        cur = np.asarray(d.bl[iy])
        m = src[cur]
        if not m.any():
            continue
        total += int(m.sum())
        op = runs[cur]                                                   # what water would run into
        side = np.zeros_like(m)
        side[:, 1:] |= op[:, :-1] & m[:, 1:]
        side[:, :-1] |= op[:, 1:] & m[:, :-1]
        side[1:, :] |= op[:-1, :] & m[1:, :]
        side[:-1, :] |= op[1:, :] & m[:-1, :]
        if iy > 0:
            side |= m & runs[np.asarray(d.bl[iy - 1])]
        if side.any():
            zz, xx = np.nonzero(side)
            leak.append(np.stack([xx + d.x0, np.full(len(xx), iy + d.y0), zz + d.z0], axis=1))
    leak = np.concatenate(leak) if leak else np.zeros((0, 3), np.int64)
    # the falls' lips and the fountain may run: cells that lie within three of a fall's foot print
    falls = [(f["x"], f["z"], max(4.0, math.sqrt(f["cells"]) * 1.6)) for f in d.isle.get("falls", [])]
    wild = np.ones(len(leak), bool)
    for (fx, fz, r) in falls:
        wild &= (leak[:, 0] - fx) ** 2 + (leak[:, 2] - fz) ** 2 > r * r
    rep.add("water", not wild.any(), "water that would run: %d of %d cells (and %d at the falls)%s"
            % (int(wild.sum()), total, int((~wild).sum()), " at " + groups(leak[wild]) if wild.any() else ""))
    edge = wet[np.asarray(d.bl[:, :, 0])].any() or wet[np.asarray(d.bl[:, :, -1])].any() \
        or wet[np.asarray(d.bl[:, 0, :])].any() or wet[np.asarray(d.bl[:, -1, :])].any()
    rep.add("water", True, "water at the box's edge: %s" % ("yes (the sea runs out of the box, as planned)" if edge
                                                            else "no"), must=False)


# ------------------------------------------------------------------------------------------------- roads
def check_roads(d, rep):
    h2, use = d.f["h2"].astype(np.int32), d.f["use"]
    road = (h2 >= 0) & (use != land.BRIDGE)
    hard = road & ((use == land.ROAD) | (use == land.STREET))
    worst = []
    for axis in (0, 1):
        a = [slice(None)] * 2
        b = [slice(None)] * 2
        a[axis], b[axis] = slice(1, None), slice(None, -1)
        both = road[tuple(a)] & road[tuple(b)]
        dh = np.abs(h2[tuple(a)] - h2[tuple(b)])
        lim = np.where(hard[tuple(a)] & hard[tuple(b)], 1, 2)
        zz, xx = np.nonzero(both & (dh > lim))
        for z, x in zip(zz, xx):
            worst.append((int(x) + P.X0, int(z) + P.Z0, int(dh[z, x])))
    cells = np.array([[x, 0, z] for (x, z, _) in worst]) if worst else np.zeros((0, 3), int)
    rep.add("roads", not worst, "steps between neighbouring road cells (half a block on roads and streets, one "
            "block on paths): %d%s" % (len(worst), " at " + groups(cells) if worst else ""))
    # head room and the surface itself, read from the dump
    x1, z1, x2, z2 = d.window
    low, off, bare = [], [], []
    ruin = jamb = 0
    sd = d.f["capital_sd"]
    solid = ~d.open
    zs, xs = np.nonzero(road)
    for z, x in zip(zs, xs):
        wx, wz = int(x) + P.X0, int(z) + P.Z0
        if not (x1 <= wx <= x2 and z1 <= wz <= z2):
            continue
        y = int(h2[z, x]) // 2
        col = np.asarray(d.bl[y - 2 - d.y0:y + 8 - d.y0, wz - d.z0, wx - d.x0])
        s = solid[col]
        top = None
        for k in range(4, -1, -1):                                       # the surface: the top block near y
            if s[k]:
                top = k
                break
        if top is None:
            bare.append((wx, y, wz))
            continue
        if use[z, x] == land.RUINROAD:                                   # the King's Road lies broken, on purpose
            ruin += 1
            continue
        if abs(sd[z, x]) < 3.6 and s[top:top + 4].all() and top >= 2:    # under a gate's jamb: the passage is
            jamb += 1                                                    # two cells narrower than the road
            continue
        if abs(top - 2) > 1:
            off.append((wx, y, wz))
        need = 4 if hard[z, x] else 3
        if s[top + 1:top + 1 + need].any():
            low.append((wx, y, wz))
    n = int(road.sum())
    rep.add("roads", not bare, "road cells without a surface: %d of %d%s" % (len(bare), n, " at " + groups(np.array(bare))
                                                                           if bare else ""))
    rep.add("roads", not off, "road cells whose surface is more than a block off its height: %d%s"
            % (len(off), " at " + groups(np.array(off)) if off else ""))
    rep.add("roads", not low, "road cells with too little head room (4 on roads and streets, 3 on paths): %d%s"
            % (len(low), " at " + groups(np.array(low), 8, 14) if low else ""))
    rep.add("roads", True, "left out: %d cells of the ruined King's Road, %d under the jambs of Lullvane's gates"
            % (ruin, jamb), must=False)
    import bridges
    marks = d.isle["marks"].get("bridges") or []
    if marks and "half" in marks[0]:
        loose = bridges.check(use, marks)
        rep.add("roads", not loose, "road over water that is no bridge of the plan: %s (%d bridges)"
                % (loose or "none", len(marks)))
    else:
        rep.add("roads", True, "bridges not checked here (none in this window)", must=False)


# ------------------------------------------------------------------------------------------------- stages
def stage_room(d, x, y, z, f):
    """What a stage at (x, y, z: the NPC's feet) lacks, as a list of reasons; empty when it has its room: a floor,
    HIGH cells of air, SIDE clear cells to each side (the talk UI's reply column and quest card), FRONT cells of
    floor and air before it, and no lamp or furniture in that space."""
    notes, lamps = d.isle["notes"], d.isle["lamps"]
    fx, fz = {"north": (0, -1), "south": (0, 1), "west": (-1, 0), "east": (1, 0)}[f]
    sx, sz = -fz, fx                                                     # to the NPC's side
    why = []
    if d.free(x, y - 1, z):
        why.append("no floor")
    blocked = [(k, h) for k in range(-SIDE, SIDE + 1) for h in range(HIGH)
               if not d.free(x + sx * k, y + h, z + sz * k)]
    if blocked:
        why.append("talk plane blocked at side/height %s (%s)" % (
            ",".join("%d/%d" % b for b in blocked[:6]),
            d.name(x + sx * blocked[0][0], y + blocked[0][1], z + sz * blocked[0][0])))
    front = [(j, k, h) for j in range(1, FRONT + 1) for k in (-1, 0, 1) for h in range(3)
             if not d.free(x + fx * j + sx * k, y + h, z + fz * j + sz * k)]
    if front:
        j, k, h = front[0]
        why.append("no room before it at %d/%d/%d (%s)" % (j, k, h, d.name(x + fx * j + sx * k, y + h,
                                                                         z + fz * j + sz * k)))
    nofloor = [j for j in range(1, FRONT + 1)
               if d.free(x + fx * j, y - 1, z + fz * j) and d.free(x + fx * j, y - 2, z + fz * j)]
    if nofloor:
        why.append("no floor before it at %s" % nofloor)
    # nothing of the furniture or the lamps in the talk plane (one cell deep on the listener's side as well)
    for o in lamps + [n for n in notes if n.get("key") not in ("stage", "door", "memory") and not n.get("dropped")]:
        ox, oy, oz = o["x"] - x, o["y"] - y, o["z"] - z
        side, depth = ox * sx + oz * sz, ox * fx + oz * fz
        if abs(side) <= SIDE and 0 <= depth <= 1 and -1 <= oy < HIGH and (side, depth) != (0, 0):
            why.append("%s in the talk plane (side %d, before %d, up %d)" % (o.get("key", "lamp"), side, depth, oy))
        if (side, depth) == (0, 0) and 0 <= oy < HIGH and o.get("key") not in ("bench", "sit", None):
            why.append("%s on the NPC's own cell" % o.get("key"))
    return why


def desk_room(d, x, y, z, f):
    """What a stage behind its counter or desk lacks (a stage note with "desk": true; round islelife, roster.py):
    a floor, HIGH cells of air at the NPC; its talk plane SIDE cells each way free (the outermost from a hand over
    the floor: a chair's seat may stand there); the row before it free from a hand over the floor up (the counter
    stands there: the listener's eye and the talk field pass over it, TalkUx); then FRONT - 1 cells of floor and
    air where the listener stands; no lamp or note in the plane."""
    notes, lamps = d.isle["notes"], d.isle["lamps"]
    fx, fz = {"north": (0, -1), "south": (0, 1), "west": (-1, 0), "east": (1, 0)}[f]
    sx, sz = -fz, fx
    why = []
    if d.free(x, y - 1, z):
        why.append("no floor")
    blocked = [(k, h) for k in range(-SIDE, SIDE + 1) for h in (range(HIGH) if abs(k) < SIDE else range(1, HIGH))
               if not d.free(x + sx * k, y + h, z + sz * k)]
    if blocked:
        why.append("talk plane blocked at side/height %s (%s)" % (
            ",".join("%d/%d" % b for b in blocked[:6]),
            d.name(x + sx * blocked[0][0], y + blocked[0][1], z + sz * blocked[0][0])))
    over = [(k, h) for k in (-1, 0, 1) for h in (1, 2) if not d.free(x + fx + sx * k, y + h, z + fz + sz * k)]
    if over:
        why.append("the counter's row is not free over a hand's height at %s" % ",".join("%d/%d" % o for o in over))
    front = [(j, k, h) for j in range(2, FRONT + 1) for k in (-1, 0, 1) for h in range(3)
             if not d.free(x + fx * j + sx * k, y + h, z + fz * j + sz * k)]
    if front:
        j, k, h = front[0]
        why.append("no room for the listener at %d/%d/%d (%s)" % (j, k, h, d.name(x + fx * j + sx * k, y + h,
                                                                                z + fz * j + sz * k)))
    nofloor = [j for j in range(2, FRONT + 1) if d.free(x + fx * j, y - 1, z + fz * j)]
    if nofloor:
        why.append("no floor for the listener at %s" % nofloor)
    for o in lamps + [n for n in notes if n.get("key") not in ("stage", "door", "memory") and not n.get("dropped")]:
        ox, oy, oz = o["x"] - x, o["y"] - y, o["z"] - z
        side, depth = ox * sx + oz * sz, ox * fx + oz * fz
        if abs(side) <= SIDE and 0 <= depth <= 1 and -1 <= oy < HIGH and (side, depth) != (0, 0):
            why.append("%s in the talk plane (side %d, before %d, up %d)" % (o.get("key", "lamp"), side, depth, oy))
        if (side, depth) == (0, 0) and 0 <= oy < HIGH and o.get("key") not in ("bench", "sit", None):
            why.append("%s on the NPC's own cell" % o.get("key"))
    return why


def bed_room(d, bed):
    """What a sleeper's talk room lacks (life.py's sleeping posts of a quest NPC; PLAN.md rule 4: a click wakes it,
    it sits up and talks): three cells of air over its mattress, the floor beyond the bed's foot free to stand in
    (three out, three wide). bed: [x, y, z, yaw] (the mattress's middle, yaw from the head to the foot)."""
    x, y, z, yaw = bed[:4]
    fx, fz = -math.sin(math.radians(yaw)), math.cos(math.radians(yaw))
    fy = int(math.floor(y))
    why = []
    for t in (-0.5, 0.5):
        cx, cz = int(math.floor(x + fx * t)), int(math.floor(z + fz * t))
        if any(not d.free(cx, fy + h, cz) for h in (1, 2, 3)):
            why.append("no air over the bed at %d %d" % (cx, cz))
    sx, sz = -fz, fx
    for j in (1, 2, 3):
        for k in (-1, 0, 1):
            cx = int(math.floor(x + fx * (0.5 + j) + sx * k))
            cz = int(math.floor(z + fz * (0.5 + j) + sz * k))
            if any(not d.free(cx, fy + h, cz) for h in range(3)) or d.free(cx, fy - 1, cz):
                why.append("no room beyond the foot at %d/%d (%s)" % (j, k, d.name(cx, fy, cz)))
                return why
    return why


def sees(d, a, b):
    """Whether two NPCs see each other: nothing but air (or what one walks through) on the line between their eyes.
    A wall, a window or a closed door between them: each is in a place of their own (a counter inside, a stall out)."""
    p = (a["x"] + 0.5, a["y"] + 1.6, a["z"] + 0.5)
    q = (b["x"] + 0.5, b["y"] + 1.6, b["z"] + 0.5)
    ends = {tuple(int(math.floor(v)) for v in p), tuple(int(math.floor(v)) for v in q)}
    n = int(math.dist(p, q) * 4) + 1
    for k in range(1, n):
        t = k / float(n)
        c = tuple(int(math.floor(p[i] + (q[i] - p[i]) * t)) for i in range(3))
        if c not in ends and not d.free(*c):
            return False
    return True


def check_stages(d, rep, listing=0):
    notes, lamps = d.isle["notes"], d.isle["lamps"]
    stages = [n for n in notes if n.get("key") == "stage"]
    x1, z1, x2, z2 = d.window
    whole = (x1, z1, x2, z2) == (P.X0, P.Z0, P.X0 + P.SX - 1, P.Z0 + P.SZ - 1) or (x2 - x1) > 900
    names = [s["name"] for s in stages]
    if whole:
        missing = [n for n in ROSTER if n not in names]
        rep.add("stages", not missing, "NPCs of the roster without a stage: %s" % (", ".join(missing) or "none"))
    twice = sorted(set(n for n in names if names.count(n) > 1))
    rep.add("stages", not twice, "ids with more than one stage: %s" % (", ".join(twice) or "none"))
    extra = sorted(set(n for n in names if n not in ROSTER))
    rep.add("stages", True, "stages for ids the live game does not have yet: %s" % (", ".join(extra) or "none"),
            must=False)
    close, walled = [], []
    for i, a in enumerate(stages):
        for b in stages[i + 1:]:
            dist = math.dist((a["x"], a["y"], a["z"]), (b["x"], b["y"], b["z"]))
            if dist < TALK_APART:
                (close if sees(d, a, b) else walled).append("%s-%s %.1f" % (a["name"], b["name"], dist))
    rep.add("stages", not close, "stages closer than %d blocks that see each other (one heap): %s"
            % (TALK_APART, ", ".join(close) or "none"))
    rep.add("stages", True, "stages closer than %d blocks with a wall between them (one inside at the counter, one "
            "outside): %s" % (TALK_APART, ", ".join(walled) or "none"), must=False)
    bad = []
    for s in stages:
        x, y, z = s["x"], s["y"], s["z"]
        if not (x1 <= x <= x2 and z1 <= z <= z2):
            continue
        why = (desk_room if s.get("desk") else stage_room)(d, x, y, z, s.get("facing") or "south")
        if why:
            bad.append("%s (%d %d %d, %s%s): %s" % (s["name"], x, y, z, s.get("facing"),
                                                     ", at its desk" if s.get("desk") else "", "; ".join(why)))
    rep.add("stages", not bad, "stages with too little room: %d of %d (%d inside behind a counter or desk)" % (
        len(bad), len(stages), sum(1 for s in stages if s.get("desk"))))
    for b in bad:
        print("         " + b)
    if listing:
        for s in stages:
            print("         %-18s %5d %4d %5d %s" % (s["name"], s["x"], s["y"], s["z"], s.get("facing")))
    check_crew(d, rep)


def check_crew(d, rep):
    """The Shabby Mine's crew (AetherionMining MineCrew; notes `crew`, written to mine-scenes.crew by places.py):
    each stands on a floor with feet and head free, has its work in front of it (a face, a heap) unless it hauls,
    and stands 12 from every other talking NPC; a hauler's run to the far end is open floor all the way."""
    notes = d.isle["notes"]
    crew = [n for n in notes if n.get("key") == "crew"]
    x1, z1, x2, z2 = d.window
    crew = [n for n in crew if x1 <= n["x"] <= x2 and z1 <= n["z"] <= z2]
    if not crew:
        return
    talkers = [n for n in notes if n.get("key") in ("stage", "crew")]
    side = {"north": (0, -1), "south": (0, 1), "east": (1, 0), "west": (-1, 0)}

    def stands(x, y, z):
        return d.free(x, y, z) and d.free(x, y + 1, z) and not d.free(x, y - 1, z)

    bad = []
    for n in crew:
        x, y, z = n["x"], n["y"], n["z"]
        why = []
        if not stands(x, y, z):
            why.append("no floor or no room (%s over %s)" % (d.name(x, y, z), d.name(x, y - 1, z)))
        dx, dz = side[n.get("facing") or "south"]
        if n.get("style") != "cart" and all(d.free(x + dx * k, y + h, z + dz * k) for k in (1, 2) for h in (0, 1)):
            why.append("nothing to work at in front")
        for o in talkers:
            if o is not n and math.dist((x, y, z), (o["x"], o["y"], o["z"])) < TALK_APART:
                why.append("%.1f from %s" % (math.dist((x, y, z), (o["x"], o["y"], o["z"])), o.get("name")))
        run = n.get("run")
        if n.get("style") == "cart":
            if not run:
                why.append("a hauler without a run")
            else:
                rx, ry, rz = run
                steps = max(1, int(max(abs(rx - x), abs(rz - z))))
                cells = [(x + round((rx - x) * i / steps), z + round((rz - z) * i / steps)) for i in range(steps + 1)]
                shut = [c for c in cells if not stands(c[0], y, c[1])]
                if ry != y or shut:
                    why.append("the run is not open floor (%s)" % ", ".join("%d %d" % c for c in shut[:4]))
        if why:
            bad.append("%s (%d %d %d, %s, %s): %s" % (n.get("name"), x, y, z, n.get("facing"), n.get("style"),
                                                      "; ".join(why)))
    rep.add("stages", not bad, "Shabby Mine crew spots that do not work: %d of %d" % (len(bad), len(crew)))
    for b in bad:
        print("         " + b)


# ------------------------------------------------------------------------------------------------- lamps
def check_lamps(d, rep):
    lamps = d.isle["lamps"]
    x1, z1, x2, z2 = d.window
    stuck, loose = [], []
    for l in lamps:
        x, y, z = l["x"], l["y"], l["z"]
        if not (x1 <= x <= x2 and z1 <= z <= z2) or not d.inside(x, y, z):
            continue
        kind = l.get("kind")
        if not d.free(x, y, z) and not (kind == "post" and d.name(x, y, z) == "chain"):   # a tall lamp's own post
            stuck.append((x, y, z))
            continue
        if kind == "post":
            held = not d.free(x, y - 1, z)
        elif kind == "hang":
            held = not d.free(x, y + 1, z)
        elif l.get("back"):
            dx, dz = {"north": (0, -1), "south": (0, 1), "west": (-1, 0), "east": (1, 0)}[l["back"]]
            held = not d.free(x + dx, y, z + dz)
        else:
            held = any(not d.free(x + dx, y, z + dz) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        if not held:
            loose.append((x, y, z))
    rep.add("lamps", not stuck, "lamps inside a block: %d of %d%s" % (len(stuck), len(lamps), " at " + groups(
        np.array(stuck)) if stuck else ""))
    rep.add("lamps", not loose, "lamps with nothing to stand on or hang from: %d%s" % (len(loose), " at " + groups(
        np.array(loose)) if loose else ""))
    if lamps:
        c = {}
        for l in lamps:
            c[(l["x"] >> 4, l["z"] >> 4)] = c.get((l["x"] >> 4, l["z"] >> 4), 0) + 1
        rep.add("lamps", True, "%d lamps, at most %d in one chunk" % (len(lamps), max(c.values())), must=False)


# ------------------------------------------------------------------------------------------------- marks
def check_marks(d, rep):
    x1, z1, x2, z2 = d.window
    out, buried = [], []
    for k, v in d.isle["marks"].items():
        if not isinstance(v, (list, tuple)) or len(v) < 3 or not all(isinstance(c, (int, float)) for c in v[:3]):
            continue
        x, y, z = int(math.floor(v[0])), int(math.floor(v[1])), int(math.floor(v[2]))
        if not (x1 <= x <= x2 and z1 <= z <= z2):
            continue
        if v[1] != y and d.inside(x, y, z) and d.name(x, y, z).endswith(("_slab", "_stairs")):
            y += 1                                                       # on a slab: half a block up
        if not d.inside(x, y, z):
            out.append(k)
        elif k.startswith(("spawn_", "vista_")) and (not d.free(x, y, z) or not d.free(x, y + 1, z)
                                                     or d.free(x, y - 1, z)):
            buried.append("%s (%d %d %d: %s over %s)" % (k, x, y, z, d.name(x, y, z), d.name(x, y - 1, z)))
    rep.add("marks", not out, "marks outside the world: %s" % (", ".join(out) or "none"))
    rep.add("marks", not buried, "arrival points that are not two cells of air over a floor: %s"
            % (", ".join(buried) or "none"))
    rep.add("marks", True, "%d marks" % len(d.isle["marks"]), must=False)


# ------------------------------------------------------------------------------------------------- arena
def check_arena(d, rep):
    m = d.isle["marks"].get("colosseum_pad")
    if not m:
        rep.add("arena", True, "no Colosseum in this window", must=False)
        return
    import colosseum as C
    cx, cz = m[0], m[2]
    sand, ring = [], []
    R = int(C.APRON) + 2
    for v in range(-R, R + 1):
        for u in range(-R, R + 1):
            x, z = C.CX + u, C.CZ + v
            a, b = C.BOUNDS[C.I_SAND]
            if max(abs(u), abs(v)) <= a and abs(u) + abs(v) <= b:
                if d.free(x, C.F, z) or any(not d.free(x, C.F + h, z) for h in range(1, 10)):
                    sand.append((x, C.F, z))
            dist = math.hypot(x + 0.5 - cx, z + 0.5 - cz)
            if C.RING - 1.0 <= dist <= C.RING + 1.0:
                if d.free(x, C.G, z) or any(not d.free(x, C.G + h, z) for h in range(1, 4)):
                    ring.append((x, C.G + 1, z))
    rep.add("arena", not sand, "the sand (and the mark in its middle): %d cells not level or not free nine high%s"
            % (len(sand), " at " + groups(np.array(sand), 4) if sand else ""))
    rep.add("arena", not ring, "the set-back ring (%.1f out, where the server puts back who was not walked in): "
            "%d cells not level paving with three of air%s" % (C.RING, len(ring), " at " + groups(np.array(ring), 4)
                                                               if ring else ""))
    on = []
    for o in d.isle["lamps"] + d.isle["notes"]:
        dist = math.hypot(o["x"] + 0.5 - cx, o["z"] + 0.5 - cz)
        if C.RING - 1.2 <= dist <= C.RING + 1.2 and C.G < o["y"] <= C.G + 3:
            on.append("%s %d %d %d" % (o.get("key", "lamp"), o["x"], o["y"], o["z"]))
    rep.add("arena", not on, "things standing on the set-back ring: %s" % (", ".join(on) or "none"))


# ------------------------------------------------------------------------------------------------- pets
WANT = {                                         # habitat: (what must lie in its disk, the least per cell of disk)
    "farm": (("farmland", "wheat", "carrots", "potatoes", "beetroots", "hay_block"), 0.02),
    "swamp": (("mud", "mangrove_roots", "mangrove_leaves", "lily_pad"), 0.05),
    "jungle": (("jungle_log", "jungle_leaves", "jungle_wood", "bamboo"), 0.03),
    "mushroom": (("red_mushroom_block", "brown_mushroom_block", "mushroom_stem", "podzol"), 0.08),
    "snow": (("snow", "snow_block", "calcite", "diorite"), 0.02),
    "lush": (("moss_block", "moss_carpet", "azalea", "flowering_azalea", "big_dripleaf", "small_dripleaf"), 0.10),
    "shore": (("sand", "water", "gravel"), 0.15),
    "dark": (("dark_oak_log", "dark_oak_leaves", "spruce_log", "spruce_leaves"), 0.10),
    "forest": (("oak_log", "oak_leaves", "birch_log", "birch_leaves", "dark_oak_leaves", "spruce_leaves"), 0.10),
    "mountain": (("andesite", "tuff", "cobblestone", "diorite", "granite", "calcite"), 0.10),
    "village": (("stone_bricks", "spruce_planks", "oak_planks", "cobblestone", "bricks"), 0.10),
    "flower": (("dandelion", "poppy", "blue_orchid", "allium", "azure_bluet", "red_tulip", "orange_tulip",
                "white_tulip", "pink_tulip", "oxeye_daisy", "cornflower", "lily_of_the_valley", "sunflower", "lilac",
                "rose_bush", "peony", "pink_petals"), 0.03),
}


def check_pets(d, rep):
    Ld = d.f["land"].astype(bool)
    x1, z1, x2, z2 = d.window
    whole = (x2 - x1) > 900
    XI, ZI = np.meshgrid(np.arange(P.SX) + P.X0, np.arange(P.SZ) + P.Z0)
    poor = []
    for (kind, name, x, z, r) in P.HABITATS:
        if not (x1 <= x - r and x + r <= x2 and z1 <= z - r and z + r <= z2):
            continue
        disk = (XI - x) ** 2 + (ZI - z) ** 2 <= r * r
        share = float((Ld & disk).sum()) / max(1, int(disk.sum()))
        want, least = WANT.get(kind, ((), 0))
        lut = d.lut(lambda b, s, want=want: b in want)
        az, ax = max(z - r, P.Z0) - d.z0, max(x - r, P.X0) - d.x0
        bz, bx = min(z + r, P.Z0 + P.SZ - 1) - d.z0 + 1, min(x + r, P.X0 + P.SX - 1) - d.x0 + 1
        sub = disk[az + d.z0 - P.Z0:bz + d.z0 - P.Z0, ax + d.x0 - P.X0:bx + d.x0 - P.X0]
        n = 0
        for iy in d.layers:
            if iy + d.y0 < 40:
                continue
            n += int((lut[np.asarray(d.bl[iy, az:bz, ax:bx])] & sub).sum())
        dens = n / max(1.0, float(disk.sum()))
        line = "%s %s: %d%% land, %.2f of its kind per cell" % (kind, name, round(share * 100), dens)
        if (kind != "shore" and share < 0.5) or dens < least:
            poor.append(line)
    rep.add("pets", not poor, "habitat disks that do not hold what they claim: %s" % ("; ".join(poor) or "none"))
    if whole:
        cov = np.zeros(Ld.shape, bool)
        for (x, z, r) in P.STRICT:
            cov |= (XI - x) ** 2 + (ZI - z) ** 2 <= r * r
        box = np.zeros(Ld.shape, bool)
        for (bx1, bz1, bx2, bz2) in P.ISLE_BOXES.values():
            box |= (XI >= bx1) & (XI <= bx2) & (ZI >= bz1) & (ZI <= bz2)
        left = Ld & ~cov & ~box
        zz, xx = np.nonzero(left)
        cells = np.stack([xx + P.X0, np.zeros(len(xx), int), zz + P.Z0], axis=1)
        rep.add("pets", not left.any(), "land outside every strict area: %d cells%s"
                % (int(left.sum()), " at " + groups(cells, 32) if len(cells) else ""))
        near = []
        for (x, z, r) in P.STRICT:
            for name, (bx1, bz1, bx2, bz2) in P.ISLE_BOXES.items():
                if name == "veil_quay":
                    continue
                gap = math.hypot(max(bx1 - x, 0, x - bx2), max(bz1 - z, 0, z - bz2)) - r
                if gap < 12:
                    near.append("%d %d r%d to %s %.0f" % (x, z, r, name, gap))
        rep.add("pets", not near, "strict areas closer than 12 to another isle's box: %s" % (", ".join(near) or "none"))
        painted = np.zeros(Ld.shape, bool)
        for (kind, name, x, z, r) in P.HABITATS:
            painted |= (XI - x) ** 2 + (ZI - z) ** 2 <= r * r
        rep.add("pets", True, "%d habitat disks paint %d%% of the island" % (
            len(P.HABITATS), round(100.0 * (painted & Ld).sum() / max(1, Ld.sum()))), must=False)


# ------------------------------------------------------------------------------------------------- props
CHUNK_MOST = 48                                  # props in one chunk (Brightwater's fullest holds about as many)


ON_WATER = {"rowboat", "waterwheel", "eeltraps", "buoy"}        # rightly afloat or in the water, beside PR.AFLOAT


def check_placing(d, rep, plist, full):
    """(round islewalk, Robb: "irgendwo war auch ne custom prop werkbank, voll komisch im wasser platziert ... das
    ausnahmslos alle props wirklich logisch und extrem perfekt platziert sind") What props.Rules holds while it
    places: nothing that stands stands on water, no seat looks into a wall, no thing stands in another one placed
    before it, nothing stands in a door's way."""
    import props as PR
    lines = lambda xs: "".join("\n         " + t for t in xs[:30])
    tag = lambda e: "%s (%s) at %.1f %.1f %.1f" % (e["kind"], e.get("src"), e["x"], e["y"], e["z"])
    wet, walled = [], []
    for e in plist:
        src = e.get("src")
        lo, hi = PR.model_box(e["kind"])
        foot = e["y"] + e["lift"] + (lo[1] - 8.0) / 16.0 * e["scale"]
        x1, _, z1, x2, _, z2 = PR.world_box(e, 0.1)
        if src not in PR.AFLOAT and src not in ON_WATER and src not in PR.WALL_KEYS:
            fy = int(math.floor(foot - 0.05))
            pts = [((x1 + x2) / 2, (z1 + z2) / 2)] + [(px, pz) for px in (x1 + 0.05, x2 - 0.05)
                                                       for pz in (z1 + 0.05, z2 - 0.05)]
            cells = [(int(math.floor(px)), fy, int(math.floor(pz))) for (px, pz) in pts]
            if sum(1 for c in cells if d.inside(*c) and d.name(*c) in PR.WET_FLOORS) >= 3:
                wet.append(tag(e))
        if src in PR.SEATS or e["kind"].endswith("_bench"):
            a = math.radians(e["yaw"])
            bx, bz = int(math.floor(e["x"] - math.sin(a))), int(math.floor(e["z"] + math.cos(a)))
            iy = int(math.floor(foot + 0.3))
            if any(d.inside(bx, y, bz) and full[d.id(bx, y, bz)] for y in (iy, iy + 1)):
                walled.append(tag(e))
    rep.add("props", not wet, "props standing on water: %d%s" % (len(wet), lines(wet)))
    rep.add("props", not walled, "seats before a wall: %d%s" % (len(walled), lines(walled)))
    # in the order they were placed: each one against those before it (the carts on their rails may stand among
    # the rails' things; the lines and ropes that cross others count for nothing)
    grid, twins = {}, []
    for e in plist:
        src = e.get("src")
        if src in PR.CROSSING:
            continue
        b = PR.world_box(e, 0.2)
        keys = [(gx, gz) for gx in range(int(math.floor(b[0])) >> 2, (int(math.floor(b[3])) >> 2) + 1)
                for gz in range(int(math.floor(b[2])) >> 2, (int(math.floor(b[5])) >> 2) + 1)]
        on_rails = src in PR.ROAD_THINGS and d.name(int(math.floor(e["x"])), int(e["y"]),
                                                   int(math.floor(e["z"]))) in PR.RAILS
        seen = set()
        for (o, ob) in (p for k in keys for p in grid.get(k, ())):
            if on_rails or id(o) in seen:
                continue
            seen.add(id(o))
            ix, iy, iz = (min(b[3], ob[3]) - max(b[0], ob[0]), min(b[4], ob[4]) - max(b[1], ob[1]),
                          min(b[5], ob[5]) - max(b[2], ob[2]))
            if min(ix, iy, iz) <= 0:
                continue
            vb, vo = [(q[3] - q[0]) * (q[4] - q[1]) * (q[5] - q[2]) for q in (b, ob)]
            ab, ao = [(q[3] - q[0]) * (q[5] - q[2]) for q in (b, ob)]
            if ix * iy * iz > 0.3 * min(vb, vo) or (ix * iz > 0.5 * min(ab, ao) and iy - 0.4 > 0.25):
                twins.append("%s in %s" % (tag(e), tag(o)))
        for k in keys:
            grid.setdefault(k, []).append((e, b))
    rep.add("props", not twins, "props standing in another: %d%s" % (len(twins), lines(twins)))
    ways = set()
    for rec in d.isle.get("buildings") or []:
        for door in rec.get("doors", []):
            fx, fz = PR.DIRS.get(door.get("face") or "south", (0, 1))
            for (x, y, z) in door.get("cells", []):
                ways.update((x + fx * k, y + dy, z + fz * k) for k in (-1, 0, 1) for dy in (0, 1))
    blocked = []
    for e in plist:                              # the placer's own test (props.Rules): its body, not its skin
        if e.get("src") in PR.WALL_KEYS or e.get("src") in PR.CROSSING:
            continue
        hit = next((c for c in ((int(math.floor(px)), int(math.floor(py)), int(math.floor(pz)))
                                for (px, py, pz) in PR.samples(e, 0.2)) if c in ways), None)
        if hit:
            blocked.append("%s in the way of a door at %d %d %d" % (tag(e), hit[0], hit[1], hit[2]))
    rep.add("props", not blocked, "props in a door's way: %d%s" % (len(blocked), lines(blocked)))


def check_casino(d, rep):
    """Lucky Vince's machines (civic.dress_casino; the Items plugin sets them from island.json's casino marks), by the
    plugin's footprints (C the cell on the floor, U up, F toward the player, R the player's right): C and C+U air
    (no light block), floor under C; a slot cabinet C+2U free too, C+R and C+R+U not solid (its lever); C+F and
    C+F+U free to stand in; no prop in any of those; two machines at least two cells apart."""
    import props as PR
    import kit
    marks = (d.isle.get("marks") or {}).get("casino")
    if marks is None:
        return
    path = os.path.join(d.out, "props.json")
    plist = json.load(open(path))["props"] if os.path.exists(path) else []
    boxes = [(e, PR.world_box(e, 0.05)) for e in plist]

    def prop_in(x, y, z):
        return next((e["kind"] for (e, b) in boxes if b[0] < x + 1 and b[3] > x and b[2] < z + 1 and b[5] > z
                     and b[1] < y + 1 and b[4] > y), None)

    bad = []
    for m in marks:
        x, y, z = m["cell"]
        fx, fz = PR.DIRS[m["facing"]]
        rx, rz = PR.DIRS[kit.RIGHT[m["facing"]]]
        why = []
        if d.open[d.id(x, y - 1, z)]:
            why.append("no floor")
        need = [("C", x, y, z, "air"), ("C+U", x, y + 1, z, "air"), ("C+F", x + fx, y, z + fz, "open"),
                ("C+F+U", x + fx, y + 1, z + fz, "open")]
        if m["kind"] == "slots":
            need += [("C+2U", x, y + 2, z, "open"), ("C+R", x + rx, y, z + rz, "open"),
                     ("C+R+U", x + rx, y + 1, z + rz, "open")]
        for (tag, cx, cy, cz, how) in need:
            ok = d.name(cx, cy, cz) == "air" if how == "air" else (
                d.open[d.id(cx, cy, cz)] and d.name(cx, cy, cz) != "light")
            if not ok:
                why.append("%s is %s" % (tag, d.name(cx, cy, cz)))
            hit = prop_in(cx, cy, cz)
            if hit:
                why.append("%s holds a %s" % (tag, hit))
        for o in marks:
            if o is not m and max(abs(o["cell"][0] - x), abs(o["cell"][2] - z)) < 2 and o["cell"][1] == y:
                why.append("next to %s" % o["id"])
        if why:
            bad.append("%s at %d %d %d facing %s: %s" % (m["id"], x, y, z, m["facing"], ", ".join(why)))
    rep.add("casino", len(marks) >= 5 and not bad, "Lucky Vince's machines: %d (%s)%s" % (
        len(marks), ", ".join("%d %s" % (sum(1 for m in marks if m["kind"] == k), k)
                              for k in sorted({m["kind"] for m in marks})),
        "".join("\n         " + b for b in bad)))


def check_props(d, rep):
    """The props of decor.json (props.py): every note has its thing, every lamp its light, nothing stands in a
    wall, in an NPC's talk space or in a riding road, and no chunk is crowded."""
    import props as PR
    path = os.path.join(d.out, "props.json")
    if not os.path.isfile(path):
        rep.add("props", False, "no props.json: the build ran without its props")
        return
    with open(path, encoding="utf-8") as fh:
        doc = json.load(fh)
    plist, report = doc["props"], doc["report"]
    x1, z1, x2, z2 = d.window
    notes = [n for n in d.isle["notes"] if d.inside(n["x"], n["y"], n["z"])]
    things = [n for n in notes if n["key"] not in PR.MARKERS]
    rep.add("props", not report["missed"], "notes without their prop: %d of %d (%d more are places, not things)%s" % (
        len(report["missed"]), len(things), len(notes) - len(things),
        "".join("\n         %s at %d %d %d: %s" % tuple(m) for m in report["missed"])))
    rep.add("props", True, "notes rightly left out: %s" % (
        ", ".join("%s at %d %d %d (%s)" % tuple(m) for m in report["skipped"]) or "none"), must=False)
    rep.add("props", not report["lamps_lost"], "lamp marks without a lamp: %d" % len(report["lamps_lost"]))
    # every lamp mark is lit
    dark = []
    light = d.lut(lambda b, s: b == "light")
    for l in d.isle["lamps"]:
        x, y, z = l["x"], l["y"], l["z"]
        if not d.inside(x, y, z):
            continue
        box = d.bl[max(0, y - d.y0):y + 6 - d.y0, max(0, z - 2 - d.z0):z + 3 - d.z0, max(0, x - 2 - d.x0):x + 3 - d.x0]
        if not light[np.asarray(box)].any():
            dark.append((x, y, z))
    rep.add("props", not dark, "lamps without a light block: %d of %d%s" % (
        len(dark), len(d.isle["lamps"]), " at " + groups(np.array(dark)) if dark else ""))
    # a prop's body in a block
    full = d.lut(lambda b, s: not (b in PR.NOT_FULL or b.endswith(PR.THIN_ENDS)))
    buried = []
    for e in plist:
        if e.get("src") in PR.IN_BLOCKS:
            continue
        pts = PR.samples(e)
        hit = 0
        for (px, py, pz) in pts:
            c = (int(math.floor(px)), int(math.floor(py)), int(math.floor(pz)))
            if d.inside(*c) and full[d.id(*c)]:
                hit += 1
        if hit * 3 >= len(pts):
            buried.append("%s (%s) at %.1f %d %.1f: %d of %d points in blocks" % (
                e["kind"], e.get("src"), e["x"], e["y"], e["z"], hit, len(pts)))
    rep.add("props", not buried, "props standing in blocks: %d of %d%s" % (
        len(buried), len(plist), "".join("\n         " + b for b in buried[:40])))
    check_placing(d, rep, plist, full)
    # nothing in an NPC's talk space: the plane at the NPC (SIDE cells to each side, HIGH up) and the room to
    # stand before it (FRONT cells out, three wide)
    crowd = []
    boxes = [(e, PR.world_box(e, 0.1)) for e in plist]
    zones = PR.Stages(notes)
    for e, box in boxes:
        who = zones.hit(box, e)
        if who:
            crowd.append("%s: %s (%s) at %.1f %d %.1f" % (who, e["kind"], e.get("src"), e["x"], e["y"], e["z"]))
    rep.add("props", not crowd, "props in an NPC's talk space: %d%s" % (
        len(crowd), "".join("\n         " + c for c in crowd[:60])))
    # nothing to ride into: no barrier or post of a prop on a road's cells
    h2 = d.f["h2"]
    block = d.where(d.lut(lambda b, s: b in ("barrier", "chain")))
    onroad = []
    for (x, y, z) in block.tolist():
        ix, iz = x - P.X0, z - P.Z0
        if 0 <= iz < h2.shape[0] and 0 <= ix < h2.shape[1] and h2[iz, ix] >= 0 and 0 < y - int(h2[iz, ix]) // 2 <= 3 \
                and d.f["use"][iz, ix] != land.BRIDGE:
            onroad.append((x, y, z))
    rep.add("props", not onroad, "barrier or post cells on a road: %d%s" % (
        len(onroad), " at " + groups(np.array(onroad), 16, 30) if onroad else ""))
    # every barrier belongs to a prop, or is a hidden chest's cell (hidden.py: the chest stands on it in the game)
    bar = d.where(d.lut(lambda b, s: b == "barrier"))
    chests = set(tuple(c["cell"]) for c in d.isle["marks"].get("chests", []))
    if chests and len(bar):
        bar = np.array([c for c in bar if tuple(int(v) for v in c) not in chests]).reshape(-1, 3)
    stray = 0
    if len(bar):
        pos = np.array([[e["x"], e["y"] + e["lift"], e["z"]] for e in plist]) if plist else np.zeros((0, 3))
        for i0 in range(0, len(bar), 2000):
            b = bar[i0:i0 + 2000] + 0.5
            dist = np.abs(b[:, None, :] - pos[None, :, :]).max(axis=2).min(axis=1) if len(pos) else np.full(len(b), 99.0)
            stray += int((dist > 3.6).sum())
    rep.add("props", stray == 0, "barriers no prop accounts for: %d of %d" % (stray, len(bar)))
    # the capital's streets keep their riding width: nothing to bump into (a prop's barrier or post) in the three
    # middle cells of a street, the five of a main street; its lanes are for walking
    import capital
    ride = []
    for (name, pts, wd) in capital.MAIN + capital.STREETS:
        half = (wd - 3) // 2
        (ax, az), (bx, bz) = pts
        n = max(abs(bx - ax), abs(bz - az))
        sx, sz = (bx > ax) - (bx < ax), (bz > az) - (bz < az)
        for k in range(n + 1):
            for o in range(-half, half + 1):
                x, z = ax + sx * k + (o if sz else 0), az + sz * k + (o if sx else 0)
                for y in (capital.Y + 1, capital.Y + 2):
                    if d.inside(x, y, z) and d.name(x, y, z) in ("barrier", "chain"):
                        ride.append("%s at %d %d %d" % (name, x, y, z))
    rep.add("props", not ride, "props in the riding width of the capital's streets: %d%s" % (
        len(ride), "".join("\n         " + r for r in ride[:30])))
    rep.add("props", True, "street life left out where it would have broken a rule: %d" % report.get("dropped", 0),
            must=False)
    # the budget
    chunks = {}
    for e in plist:
        c = (int(math.floor(e["x"])) >> 4, int(math.floor(e["z"])) >> 4)
        chunks[c] = chunks.get(c, 0) + 1
    most = max(chunks.items(), key=lambda t: t[1]) if chunks else ((0, 0), 0)
    rep.add("props", most[1] <= CHUNK_MOST, "%d props in %d chunks, the fullest (%d, %d) holds %d (limit %d)" % (
        len(plist), len(chunks), most[0][0], most[0][1], most[1], CHUNK_MOST))
    seats = [e for e in plist if e.get("src") in ("bench", "stonebench", "treebench", "seat")]
    rep.add("props", True, "%d seats on %d benches and chairs" % (
        len(json.load(open(os.path.join(os.path.dirname(path), "decor.json"), encoding="utf-8")).get("seats", [])),
        len(seats)), must=False)


# ------------------------------------------------------------------------------------------------- interiors
def check_interiors(d, rep):
    """The rooms one walks into (interiors.py): every building one can enter is furnished; no piece stands in a
    door's way, on a stair or a hole, before a window (above its sill) or on nothing; what the rooms cost in props."""
    import interiors as IN
    DIRS = IN.DIRS
    path = os.path.join(d.out, "props.json")
    if not os.path.isfile(path):
        rep.add("interiors", False, "no props.json: the build ran without its props")
        return
    with open(path, encoding="utf-8") as fh:
        plist = json.load(fh)["props"]
    inner = [e for e in plist if e.get("src") == IN.SRC]
    bs = [b for b in d.isle.get("buildings", []) if d.inside(b["box"][0], b["box"][1], b["box"][2])
          or d.inside(b["box"][3], b["box"][1], b["box"][5])]
    own = {}
    for e in inner:
        own.setdefault(e.get("building"), []).append(e)
    # every building with a way in and a role is furnished
    bare, ways, theirs = [], 0, []
    for b in bs:
        it = b.get("interior") or {}
        if not it.get("ground"):
            continue
        ways += 1
        if any(e.get("piece") != "lamp" and e["y"] == it["ground"]["feet"] for e in own.get(b["id"], [])):
            continue
        where = "%d (%s) at %d %d %d" % (b["id"], it.get("role"), b["box"][0], b["box"][1], b["box"][2])
        if it.get("held"):                                  # its builder furnished it (its notes' props stand in it)
            theirs.append("%s: %s" % (where, ", ".join(sorted(set(it["held"])))))
        elif it["ground"]["area"] < 6:
            theirs.append("%s: a room of %d cells" % (where, it["ground"]["area"]))
        else:
            bare.append("%s: no room for %s" % (where, ", ".join(it.get("missed") or ["-"])))
    rep.add("interiors", not bare, "buildings one can enter without an interior: %d of %d%s" % (
        len(bare), ways, "".join("\n         " + t for t in bare[:30])))
    rep.add("interiors", True, "rooms their builder furnished (the props of its notes stand in them) or too small "
            "for a piece: %d%s" % (len(theirs), "".join("\n         " + t for t in theirs[:30])), must=False)
    # nothing in a door's way, on a stair or a hole, before a window, on nothing
    floor = d.lut(lambda b, s: not (b in OPEN or b in ("barrier", "light", "water", "air", "cave_air")
                                    or b.endswith(("_stairs", "_door", "ladder", "_trapdoor"))))
    steps = d.lut(lambda b, s: b.endswith("_stairs") or b == "ladder")
    bad = []
    for b in bs:
        mine = [e for e in own.get(b["id"], []) if e.get("cells")]
        if not mine:
            continue
        for dr in b.get("doors", []):
            dx, dz = DIRS[dr["face"]]
            for (x, y, z) in dr["cells"]:
                for e in mine:
                    if [x - dx, z - dz] in e["cells"] and e["y"] == y:
                        bad.append("%s in the door at %d %d %d" % (e["kind"], x, y, z))
        for wd in b.get("windows", []):
            if wd.get("closed"):
                continue
            dx, dz = DIRS[wd["face"]]
            lo = min(c[1] for c in wd["cells"])
            for (x, y, z) in wd["cells"]:
                for e in mine:
                    if e["y"] <= lo < e["top"] - 0.05 and [x - dx, z - dz] in e["cells"] \
                            and [x - dx, z - dz] not in e.get("walk", []):
                        bad.append("%s before the window at %d %d %d" % (e["kind"], x, y, z))
        for e in mine:
            for (x, z) in e["cells"]:
                if not d.inside(x, e["y"] - 1, z):
                    continue
                if steps[d.id(x, e["y"], z)] or steps[d.id(x, e["y"] - 1, z)]:
                    bad.append("%s on a stair at %d %d %d" % (e["kind"], x, e["y"], z))
                elif [x, z] not in e.get("walk", []) and not floor[d.id(x, e["y"] - 1, z)]:
                    bad.append("%s on nothing at %d %d %d" % (e["kind"], x, e["y"] - 1, z))
    bad = sorted(set(bad))
    rep.add("interiors", not bad, "interior pieces in a door's way, on a stair, before a window or on nothing: %d%s" % (
        len(bad), "".join("\n         " + t for t in bad[:30])))
    # what it costs
    n = {}
    for e in inner:
        n[e.get("building")] = n.get(e.get("building"), 0) + 1
    if n:
        roles = {}
        for b in bs:
            if b["id"] in n:
                r = ((b.get("interior") or {}).get("role") or "?").split(":")[0]
                roles.setdefault(r, []).append(n[b["id"]])
        worst = max(n.items(), key=lambda t: t[1])
        chunks = {}
        for e in inner:
            c = (int(math.floor(e["x"])) >> 4, int(math.floor(e["z"])) >> 4)
            chunks[c] = chunks.get(c, 0) + 1
        most = max(chunks.items(), key=lambda t: t[1])
        rep.add("interiors", True, "%d interior props in %d buildings (%.1f a building, the most %d in building %d); "
                "by role: %s; the most in one chunk %d at (%d, %d)" % (
                    len(inner), len(n), len(inner) / float(len(n)), worst[1], worst[0],
                    ", ".join("%s %d x %.1f" % (r, len(v), sum(v) / float(len(v))) for r, v in sorted(roles.items())),
                    most[1], most[0][0], most[0][1]), must=False)


# ------------------------------------------------------------------------------------------------- paths
def check_paths(d, rep):
    """What a walker meets on the foot paths (pathscan.py has the rules): one line per kind of fault."""
    import pathscan
    found = pathscan.scan(d)
    for kind in pathscan.KINDS:
        fk = [f for f in found if f["kind"] == kind]
        cells = np.array([[f["x"], f["y"], f["z"]] for f in fk]) if fk else np.zeros((0, 3), int)
        rep.add("paths", not fk, "%s: %d%s" % (pathscan.TEXT[kind], len(fk), " at " + groups(cells, 16, 10) if fk
                                                else ""))
    n = int(((d.f["use"] == land.PATH) & (d.f["h2"] >= 0)).sum())
    rep.add("paths", True, "%d cells of foot path walked" % n, must=False)


# ------------------------------------------------------------------------------------------------- windows
def check_windows(d, rep):
    import winscan
    wins = winscan.scan(d)
    bad = [w for w in wins if w.bad]
    later = [w for w in bad if winscan.blame(w)]
    own = [w for w in bad if not winscan.blame(w)]

    def where(ws):
        return ", ".join("%d %d %d %s (%s)" % (w.where + (w.face(), "/".join(w.bad))) for w in ws[:8]) + (
            " ..." if len(ws) > 8 else "")
    kinds = winscan.summary(own)
    rep.add("windows", not own, "windows not whole: %d of %d%s%s" % (
        len(own), len(wins), " (" + ", ".join("%s %d" % kv for kv in kinds.items() if kv[1]) + ")" if own else "",
        ": " + where(own) if own else ""))
    if later:
        why = {}
        for w in later:
            why[winscan.blame(w)] = why.get(winscan.blame(w), 0) + 1
        rep.add("windows", False, "windows a later pass spoiled: %d (%s)" % (
            len(later), ", ".join("%s %d" % kv for kv in sorted(why.items(), key=lambda kv: -kv[1]))), must=False)


# ------------------------------------------------------------------------------------------------- the Hollow
class Walker:
    """A player's moves through the blocks: a stand is a column and its floor surface in half blocks (a bottom slab
    is a half), with room to crouch over it (1.5 blocks); from a stand one walks into a side column at the same
    height or half a block up, jumps a whole block up where the head room takes it, or steps off and falls to the
    next floor below. secret.py's way is walked with it (check_secret)."""

    def __init__(self, d):
        self.d = d
        self.free = d.open
        self.slab = d.lut(lambda b, s: b.endswith("_slab") and "type=bottom" in s)
        self.wet = d.lut(lambda b, s: b in ("water", "lava", "bubble_column") or "waterlogged=true" in s)

    def clear(self, x, z, lo, hi):
        """Nothing to bump into from half lo up to half hi (the floor's own slab half excepted)."""
        d = self.d
        for y in range(lo // 2, (hi + 1) // 2):
            if not d.inside(x, y, z):
                continue
            i = d.id(x, y, z)
            if self.free[i] or self.wet[i]:
                continue
            if self.slab[i] and 2 * y + 1 <= lo:
                continue
            return False
        return True

    def floor_at(self, x, z, s):
        """True if half s is a floor surface in column x z."""
        d = self.d
        if s % 2:
            y = (s - 1) // 2
            return d.inside(x, y, z) and bool(self.slab[d.id(x, y, z)])
        y = s // 2 - 1
        if not d.inside(x, y, z):
            return False
        i = d.id(x, y, z)
        return not self.free[i] and not self.slab[i] and not self.wet[i]

    def land(self, x, z, s, low):
        """Where one falls to in column x z from half s: the first floor at or below it (None above half low)."""
        for t in range(s, low - 1, -1):
            if self.floor_at(x, z, t):
                return t
        return None

    def stand(self, x, z, s):
        return self.floor_at(x, z, s) and self.clear(x, z, s, s + 3)

    def moves(self, x, z, s, low):
        """(next stand or None, fall in halves) for each side: None with a fall means the drop has no floor."""
        out = []
        for (ax, az) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            nx, nz = x + ax, z + az
            if self.clear(nx, nz, s, s + 3):
                t = self.land(nx, nz, s, low)
                out.append(((nx, nz, t) if t is not None else None, s - t if t is not None else 99))
                continue
            for up in (1, 2):
                t = s + up
                if self.stand(nx, nz, t) and (up == 1 or self.clear(x, z, s, s + 6)):
                    out.append(((nx, nz, t), 0))
                    break
        return out


def check_secret(d, rep):
    """The Hollow (secret.py): one way from the mouth on the rim to the room at its end and back from everywhere on
    it; no drop of more than three blocks and no edge over nothing; no water; no other way in (every stand on the
    way has rock over it, the gully apart); no light near the mouth; long."""
    m = d.isle["marks"].get("secret")
    if not m:
        rep.add("secret", True, "no Hollow in this window", must=False)
        return
    W = Walker(d)
    x1, y1, z1, x2, y2, z2 = m["box"]
    g = m["gully"]
    gx1, gz1, gx2, gz2 = min(g[0], g[2]) - 2, min(g[1], g[3]) - 2, max(g[0], g[2]) + 3, max(g[1], g[3]) + 2
    low = 2 * y1

    def node(v):
        x, z, y = int(math.floor(v[0])), int(math.floor(v[2])), int(math.floor(v[1]))
        for s in (2 * y, 2 * y - 1, 2 * y + 1, 2 * y - 2):
            if W.stand(x, z, s):
                return (x, z, s)
        return None

    def covered(x, z, s):
        for y in range(s // 2 + 1, min(d.y0 + d.sy, s // 2 + 60)):
            if not d.free(x, y, z):
                return True
        return False

    def in_gully(x, z):
        return gx1 <= x <= gx2 and gz1 <= z <= gz2

    start, room = node(m["mouth"]), node(m["room"])
    rep.add("secret", start is not None and room is not None, "the Hollow's mouth %s and room %s are stands" % (
        start, room))
    if start is None or room is None:
        return
    seen, edges, todo = {start: 0}, {}, [start]
    exits, drops, voids = set(), set(), set()
    k = 0
    while k < len(todo):
        n = todo[k]
        k += 1
        nx = []
        for (t, fall) in W.moves(n[0], n[1], n[2], low):
            if t is None:
                if not in_gully(n[0], n[1]):
                    voids.add(n)
                continue
            if fall > 6 and not in_gully(n[0], n[1]):
                drops.add((n, t))
            inside = x1 <= t[0] <= x2 and z1 <= t[1] <= z2 and low <= t[2] <= 2 * y2
            if not inside or not (covered(*t) or in_gully(t[0], t[1])):
                if not in_gully(n[0], n[1]):
                    exits.add(t)
                continue
            if not covered(*t) and not in_gully(n[0], n[1]) and not in_gully(t[0], t[1]):
                exits.add(t)
                continue
            nx.append(t)
            if t not in seen:
                seen[t] = seen[n] + 1
                todo.append(t)
        edges[n] = nx
    back = {start}
    rev = {}
    for a, bs in edges.items():
        for b in bs:
            rev.setdefault(b, []).append(a)
    todo = [start]
    while todo:
        n = todo.pop()
        for a in rev.get(n, ()):
            if a not in back:
                back.add(a)
                todo.append(a)
    d.secret_walk = (seen, edges)
    stuck = [n for n in seen if n not in back]
    reach = room in seen or any(abs(n[0] - room[0]) + abs(n[1] - room[1]) <= 1 and abs(n[2] - room[2]) <= 1
                                for n in seen)
    rep.add("secret", reach, "the room is reached from the mouth: %s, %d moves on the shortest way (%d stands)" % (
        "yes" if reach else "NO", seen.get(room, -1), len(seen)))
    rep.add("secret", seen.get(room, 0) >= 150, "the way is long: %d moves from the mouth to the room" % seen.get(
        room, -1))
    rep.add("secret", not stuck, "stands with no way back to the mouth: %d%s" % (
        len(stuck), ": " + ", ".join("%d %s %d" % (n[0], n[2] / 2.0, n[1]) for n in stuck[:8]) if stuck else ""))
    rep.add("secret", not drops and not voids, "drops of more than three blocks: %d, edges over nothing: %d%s" % (
        len(drops), len(voids), ": " + ", ".join("%d %s %d" % (n[0], n[2] / 2.0, n[1])
                                                for n in (list(voids) + [a for a, b in drops])[:8])
        if drops or voids else ""))
    rep.add("secret", not exits, "other ways in or out (a stand under the sky away from the gully): %d%s" % (
        len(exits), ": " + ", ".join("%d %s %d" % (n[0], n[2] / 2.0, n[1]) for n in list(exits)[:8]) if exits else ""))
    wet = []
    for y in range(y1, y2 + 1):
        if not (d.y0 <= y < d.y0 + d.sy):
            continue
        sl = np.asarray(d.bl[y - d.y0, max(0, z1 - d.z0):z2 - d.z0 + 1, max(0, x1 - d.x0):x2 - d.x0 + 1])
        zz, xx = np.nonzero(W.wet[sl])
        wet += [(int(x) + max(x1, d.x0), y, int(z) + max(z1, d.z0)) for z, x in zip(zz, xx)]
    rep.add("secret", not wet, "water or lava in the Hollow: %d%s" % (len(wet), " at " + groups(wet) if wet else ""))
    mx, my, mz = m["mouth"]
    lit = d.lut(lambda b, s: b in LIGHTS or b == "light")
    near = []
    for y in range(int(my) - 16, int(my) + 17):
        for z in range(int(mz) - 24, int(mz) + 25):
            for x in range(int(mx) - 24, int(mx) + 25):
                if d.inside(x, y, z) and lit[d.id(x, y, z)]:
                    near.append((x, y, z))
    props = [p for p in d.isle.get("notes", []) if p.get("key") == "secret"
             and math.dist((p["x"], p["y"], p["z"]), (mx, my, mz)) < 20]
    rep.add("secret", not near and not props, "light within 24 blocks of the mouth, things within 20: %d, %d" % (
        len(near), len(props)))
    # the two pads by the room's door stay empty for what comes later: a floor, three cells of air, no thing
    things = []
    path = os.path.join(d.out, "props.json")
    if os.path.isfile(path):
        with open(path, encoding="utf-8") as fh:
            things = json.load(fh)["props"]
    full = []
    for (px1, py1, pz1, px2, py2, pz2) in m.get("pads", ()):
        bad = [(x, y, z) for x in range(px1, px2 + 1) for z in range(pz1, pz2 + 1)
               for y in range(py1, py2 + 1) if d.name(x, y, z) != "air"]
        bad += [(x, py1 - 1, z) for x in range(px1, px2 + 1) for z in range(pz1, pz2 + 1) if d.free(x, py1 - 1, z)]
        bad += [(e["x"], e["y"], e["z"]) for e in things if px1 - 0.25 <= e["x"] <= px2 + 1.25
                and pz1 - 0.25 <= e["z"] <= pz2 + 1.25 and py1 - 1 <= e["y"] <= py2 + 1]
        full += bad
    rep.add("secret", not full and len(m.get("pads", ())) > 0, "the empty pads by the room's door: %d, %s" % (
        len(m.get("pads", ())), "clear" if not full else "not clear at %s" % full[:6]))
    rep.add("secret", True, "the Hollow: mouth %d %d %d, room %d %d %d, %s blocks on its plan" % (
        mx, my, mz, m["room"][0], m["room"][1], m["room"][2], m.get("length")), must=False)


CHECKS = [("blocks", check_blocks), ("loose", check_loose), ("trees", check_trees), ("water", check_water), ("roads", check_roads),
          ("stages", check_stages), ("lamps", check_lamps), ("marks", check_marks), ("arena", check_arena),
          ("pets", check_pets), ("props", check_props), ("casino", check_casino), ("interiors", check_interiors), ("paths", check_paths),
          ("windows", check_windows), ("secret", check_secret)]


def check_life(d, rep):
    """The island's people (life.py; places.py writes quests-life.json into the out dir too): every post a cell to
    stand in, every walk on the floor with a body's width clear, the ambient keepers clear of the talk rooms."""
    import life
    life.check_life(d, rep, os.path.join(d.out, "quests-life.json"))


CHECKS += [("life", check_life)]


def check_island(d, rep):
    """island.json (islandfile.py, round islewalk): what the plugins read beside the blocks. The notice boards stand
    where a board is; every hidden chest's cell is reserved (a barrier) on a floor with its two cells over it free
    and an open side to take it from, off the Borderlands and the Foraging Isle; every herd's home is ground its
    animals stand on, outside the mob zone and Clucksworth's pens; no camel; the casino's machines on a floor."""
    import hidden
    import islandfile
    path = os.path.join(d.out, "island.json")
    if not os.path.isfile(path):
        rep.add("island", False, "no island.json in the out dir (isle.py writes it)")
        return
    doc = json.load(open(path, encoding="utf-8"))
    bad = list(islandfile.problems(doc))
    props = []
    if os.path.isfile(os.path.join(d.out, "props.json")):
        props = json.load(open(os.path.join(d.out, "props.json"), encoding="utf-8"))["props"]
    for b in doc["boards"]:
        x, y, z = b["at"]
        if not any(p.get("kind") == "notice_board" and math.hypot(p["x"] - x, p["z"] - z) < 1.0 for p in props):
            bad.append("board %s: no notice board at %.1f %.1f" % (b["id"], x, z))
        fx, fz = -math.sin(math.radians(b["yaw"])), math.cos(math.radians(b["yaw"]))
        fx, fz = int(math.floor(x + fx * 1.2)), int(math.floor(z + fz * 1.2))
        if not (d.free(fx, int(math.floor(y)) - 1, fz) and d.free(fx, int(math.floor(y)), fz)):
            bad.append("board %s: its face looks into a wall at %d %d" % (b["id"], fx, fz))
    for c in doc["chests"]:
        x, y, z = c["cell"]
        dx, dz = hidden.DIRS[c["facing"]]
        why = []
        if d.name(x, y, z) != "barrier":
            why.append("cell holds %s" % d.name(x, y, z))
        if d.free(x, y - 1, z) or d.name(x, y - 1, z) in ("water", "lava"):
            why.append("no floor (%s)" % d.name(x, y - 1, z))
        if not (d.free(x, y + 1, z) and d.free(x, y + 2, z)):
            why.append("label cells taken (%s, %s)" % (d.name(x, y + 1, z), d.name(x, y + 2, z)))
        if not (d.free(x + dx, y, z + dz) and d.free(x + dx, y + 1, z + dz)):
            why.append("its front is shut (%s)" % d.name(x + dx, y, z + dz))
        if hidden.borderlands(x, z) or hidden.forage(x, z):
            why.append("in the Borderlands or the Foraging Isle's box")
        if why:
            bad.append("chest %s at %d %d %d: %s" % (c["id"], x, y, z, ", ".join(why)))
    pens = [(p["x"], p["z"]) for p in d.isle["marks"].get("pens", [])]
    for h in doc["fauna"]:
        x, y, z = (int(math.floor(v)) for v in h["at"])
        why = []
        if d.free(x, y - 1, z) or d.name(x, y - 1, z) in ("water", "lava"):
            why.append("no ground (%s)" % d.name(x, y - 1, z))
        if not (d.free(x, y, z) and d.free(x, y + 1, z)):
            why.append("no room to stand (%s)" % d.name(x, y, z))
        if hidden.borderlands(x, z) or math.hypot(x - 240.5, z - 140.5) < 186:
            why.append("in the Borderlands' mob zone")
        if any(math.hypot(x - px, z - pz) < 16 for (px, pz) in pens):
            why.append("by Clucksworth's pens")
        if why:
            bad.append("herd %s at %d %d %d: %s" % (h["id"], x, y, z, ", ".join(why)))
    for m in doc["casino"]:
        x, y, z = m["cell"]
        if d.free(x, y - 1, z) or not d.free(x, y, z):
            bad.append("casino %s at %d %d %d: %s on %s" % (m["id"], x, y, z, d.name(x, y, z), d.name(x, y - 1, z)))
    rep.add("island", not bad, "island.json: %d boards, %d casino machines, %d herds (%d animals), %d hidden chests%s"
            % (len(doc["boards"]), len(doc["casino"]), len(doc["fauna"]), sum(h["count"] for h in doc["fauna"]),
               len(doc["chests"]), ": " + "; ".join(bad[:12]) if bad else ""))


CHECKS += [("island", check_island)]


def main(argv):
    out = argv[0]
    only = argv[argv.index("--only") + 1].split(",") if "--only" in argv else None
    d = Dump(out)
    rep = Report()
    for name, fn in CHECKS:
        if only and name not in only:
            continue
        print(name)
        if name == "stages":
            fn(d, rep, "--list" in argv)
        else:
            fn(d, rep)
    bad = rep.failed()
    print("\n%d checks, %d green, %d red" % (len([r for r in rep.rows if r[3]]),
                                             len([r for r in rep.rows if r[3] and r[1]]), len(bad)))
    with open(os.path.join(out, "check.json"), "w", encoding="utf-8") as fh:
        json.dump([{"check": c, "ok": ok, "text": t, "must": m} for (c, ok, t, m) in rep.rows], fh, indent=1)
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
