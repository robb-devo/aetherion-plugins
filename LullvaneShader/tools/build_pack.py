#!/usr/bin/env python3
"""Assembles the LULLVANE SHADER shader pack from the sources:

  pack/shaders/lib, program, lang     hand-written GLSL + translations
  pack/shaders/shaders.properties.in  template (program switches + atmosphere are spliced in)
  tools/gen_atmosphere.py             district / grove / boss controller (custom uniforms)

Output: dist/LullvaneShader/shaders/...  and  dist/LullvaneShader_<ver>.zip
"""
import json
import os
import shutil
import sys
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
SRC = os.path.join(ROOT, "pack", "shaders")
DIST = os.path.join(ROOT, "dist")
VERSION = "2.0.0"
sys.path.insert(0, HERE)
import gen_atmosphere  # noqa: E402

WORLDS = {
    "world0": ("WORLD_OVERWORLD", ["minecraft:overworld"]),
    "world-1": ("WORLD_NETHER", ["minecraft:the_nether"]),
    "world1": ("WORLD_END", ["minecraft:the_end"]),
    "world_exile": ("WORLD_EXILE", ["minecraft:aetherion_exile"]),
    "world_isle": ("WORLD_ISLE", ["minecraft:aether_islands", "minecraft:aether_guilds", "minecraft:aether_farm_island"]),
    "world_helios": ("WORLD_HELIOS", ["minecraft:helios_requiem"]),
    "world_void": ("WORLD_VOID", ["minecraft:world_eater"]),
    "world_veins": ("WORLD_VEINS", ["minecraft:aether_veins"]),
    "world_aux": ("WORLD_AUX", ["*"]),
}

# program -> (source file, flavour define)
PROGRAMS = {
    "gbuffers_basic": ("gbuffers_forward", "FW_BASIC"),
    "gbuffers_line": ("gbuffers_line", None),
    "gbuffers_textured": ("gbuffers_forward", "FW_PARTICLES"),
    "gbuffers_textured_lit": ("gbuffers_forward", "FW_PARTICLES"),
    "gbuffers_particles": ("gbuffers_forward", "FW_PARTICLES"),
    "gbuffers_particles_translucent": ("gbuffers_forward", "FW_PARTICLES"),
    "gbuffers_skybasic": ("gbuffers_deferred", "GB_SKY"),
    "gbuffers_skytextured": ("gbuffers_deferred", "GB_SKY"),
    "gbuffers_clouds": ("gbuffers_forward", "FW_CLOUDS"),
    "gbuffers_terrain": ("gbuffers_deferred", "GB_TERRAIN"),
    "gbuffers_damagedblock": ("gbuffers_deferred", "GB_DAMAGED"),
    "gbuffers_block": ("gbuffers_deferred", "GB_BLOCK"),
    "gbuffers_block_translucent": ("gbuffers_forward", "FW_BLOCK_TRANS"),
    "gbuffers_beaconbeam": ("gbuffers_forward", "FW_BEAM"),
    "gbuffers_item": ("gbuffers_deferred", "GB_ENTITY"),
    "gbuffers_entities": ("gbuffers_deferred", "GB_ENTITY"),
    "gbuffers_entities_glowing": ("gbuffers_deferred", "GB_ENTITY"),
    "gbuffers_entities_translucent": ("gbuffers_forward", "FW_ENT_TRANS"),
    "gbuffers_lightning": ("gbuffers_forward", "FW_LIGHTNING"),
    "gbuffers_armor_glint": ("gbuffers_forward", "FW_GLINT"),
    "gbuffers_spidereyes": ("gbuffers_forward", "FW_EYES"),
    "gbuffers_hand": ("gbuffers_deferred", "GB_HAND"),
    "gbuffers_hand_water": ("gbuffers_forward", "FW_WATER"),
    "gbuffers_weather": ("gbuffers_forward", "FW_WEATHER"),
    "gbuffers_water": ("gbuffers_forward", "FW_WATER"),
    "shadow": ("shadow", None),
    "deferred": ("deferred", None),
    "composite": ("composite_translucent", None),
    "composite1": ("composite_volumetric", None),
    "composite2": ("composite_atmosphere", None),
    "composite3": ("composite_taa", None),
    "composite4": ("composite_bloom", "BLOOM_SOURCE"),
    "composite5": ("composite_bloom", "BLOOM_TILES"),
    "final": ("final", None),
}

HEADER = "// LULLVANE SHADER - %s (%s). Generated stub: the code lives in /program and /lib.\n"


def stub(world_define, prog, stage, src, flavour):
    lines = []
    if stage == "csh":
        lines.append("#version 430")
    elif prog == "gbuffers_line":
        lines.append("#version 330")          # Iris takes lines through its core path: no compatibility profile
    else:
        lines.append("#version 330 compatibility")
        if prog == "shadow" and stage == "vsh":
            lines.append("#extension GL_ARB_shader_image_load_store : enable")
    lines.append(HEADER.rstrip() % (prog, world_define))
    lines.append("#define %s 1" % world_define)
    lines.append("#define STAGE_%s 1" % {"vsh": "VERTEX", "fsh": "FRAGMENT", "csh": "COMPUTE"}[stage])
    if flavour:
        lines.append("#define %s 1" % flavour)
    lines.append('#include "/program/%s.glsl"' % src)
    return "\n".join(lines) + "\n"


def program_switches():
    out = []
    for w in WORLDS:
        out.append("#if !defined IRIS_FEATURE_COMPUTE_SHADERS || !defined IRIS_FEATURE_CUSTOM_IMAGES")
        out.append("program.%s/shadowcomp.enabled = false" % w)
        out.append("#else")
        out.append("program.%s/shadowcomp.enabled = COLORED_LIGHT" % w)
        out.append("#endif")
        out.append("#if VOLUMETRICS == 0")
        out.append("program.%s/composite1.enabled = false" % w)
        out.append("#endif")
        out.append("#if AA_MODE != 2")
        out.append("program.%s/composite3.enabled = false" % w)
        out.append("#endif")
        out.append("program.%s/composite4.enabled = BLOOM" % w)
        out.append("program.%s/composite5.enabled = BLOOM" % w)
    return "\n".join(out)


DYES = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan",
        "purple", "blue", "brown", "green", "red", "black"]
WOODS = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "cherry", "mangrove"]


def mc(*names):
    return " ".join("minecraft:" + n for n in names)


def family(base, *kinds):
    """base + its slab / stairs / wall / fence variants ("s", "st", "w", "f")."""
    return [base + {"s": "_slab", "st": "_stairs", "w": "_wall", "f": "_fence"}[k] for k in kinds]


STONE = ["stone", "cobblestone", "mossy_cobblestone", "stone_bricks", "mossy_stone_bricks", "cracked_stone_bricks",
         "chiseled_stone_bricks", "andesite", "diorite", "granite", "deepslate", "cobbled_deepslate", "deepslate_bricks",
         "cracked_deepslate_bricks", "deepslate_tiles", "cracked_deepslate_tiles", "chiseled_deepslate", "reinforced_deepslate",
         "tuff", "tuff_bricks", "chiseled_tuff", "chiseled_tuff_bricks", "blackstone", "chiseled_polished_blackstone",
         "cracked_polished_blackstone_bricks", "gilded_blackstone", "basalt", "smooth_basalt", "polished_basalt", "end_stone",
         "end_stone_bricks", "purpur_block", "purpur_pillar", "dripstone_block", "packed_mud", "netherrack",
         *family("stone", "s", "st"), *family("cobblestone", "s", "st", "w"), *family("mossy_cobblestone", "s", "st", "w"),
         *family("stone_brick", "s", "st", "w"), *family("mossy_stone_brick", "s", "st", "w"), *family("andesite", "s", "st", "w"),
         *family("diorite", "s", "st", "w"), *family("granite", "s", "st", "w"), *family("cobbled_deepslate", "s", "st", "w"),
         *family("deepslate_brick", "s", "st", "w"), *family("deepslate_tile", "s", "st", "w"), *family("tuff", "s", "st", "w"),
         *family("tuff_brick", "s", "st", "w"), *family("blackstone", "s", "st", "w"), *family("end_stone_brick", "s", "st", "w"),
         *family("purpur", "s", "st")]
WOODS_ALL = WOODS + ["bamboo", "crimson", "warped"]
PLANKS = ([w + "_planks" for w in WOODS_ALL] + [w + "_slab" for w in WOODS_ALL] + [w + "_stairs" for w in WOODS_ALL]
          + [w + "_fence" for w in WOODS_ALL] + ["stripped_%s_log" % w for w in WOODS] + ["stripped_%s_wood" % w for w in WOODS]
          + ["stripped_crimson_stem", "stripped_warped_stem", "stripped_crimson_hyphae", "stripped_warped_hyphae",
             "stripped_bamboo_block", "bamboo_mosaic", "bamboo_mosaic_slab", "bamboo_mosaic_stairs"])
LOGS = ([w + "_log" for w in WOODS] + [w + "_wood" for w in WOODS]
        + ["crimson_stem", "warped_stem", "crimson_hyphae", "warped_hyphae", "bamboo_block"])
ORES = ["coal_ore", "iron_ore", "copper_ore", "gold_ore", "emerald_ore", "lapis_ore", "diamond_ore",
        "deepslate_coal_ore", "deepslate_iron_ore", "deepslate_copper_ore", "deepslate_gold_ore", "deepslate_emerald_ore",
        "deepslate_lapis_ore", "deepslate_diamond_ore", "nether_gold_ore", "nether_quartz_ore", "ancient_debris"]
BRICKS = ["bricks", "nether_bricks", "red_nether_bricks", "cracked_nether_bricks", "chiseled_nether_bricks", "mud_bricks",
          *family("brick", "s", "st", "w"), *family("nether_brick", "s", "st", "w", "f"), *family("red_nether_brick", "s", "st", "w"),
          *family("mud_brick", "s", "st", "w")]
DIRT = ["dirt", "coarse_dirt", "rooted_dirt", "grass_block", "podzol", "mycelium", "mud", "gravel", "clay", "farmland",
        "dirt_path", "soul_sand", "soul_soil", "moss_block", "crimson_nylium", "warped_nylium"]


def check_unique(text):
    """A block (or block state) may carry one id only; Iris would silently keep one of them."""
    seen = {}
    for line in text.splitlines():
        if not line.startswith("block."):
            continue
        key, vals = line.split("=", 1)
        for v in vals.split():
            if v in seen:
                raise SystemExit("%s is in %s and %s" % (v, seen[v], key.strip()))
            seen[v] = key.strip()


def block_properties():
    tall = ["tall_grass", "large_fern", "sunflower", "lilac", "rose_bush", "peony", "pitcher_plant"]
    copper = []
    for ox in ["", "exposed_", "weathered_", "oxidized_"]:
        for wax in ["", "waxed_"]:
            for kind in (["copper_block"] if ox == "" else [ox + "copper"]):
                copper.append(wax + kind)
            for k in ["cut_copper", "chiseled_copper", "copper_grate", "cut_copper_slab", "cut_copper_stairs", "copper_door", "copper_trapdoor"]:
                copper.append(wax + ox + k)
    bulbs = []
    for ox in ["", "exposed_", "weathered_", "oxidized_"]:
        for wax in ["", "waxed_"]:
            bulbs.append("minecraft:%s%scopper_bulb:lit=true" % (wax, ox))
    candles = ["candle"] + [d + "_candle" for d in DYES]
    candle_states = " ".join("minecraft:%s:lit=true" % c for c in candles + [c + "_cake" for c in ["candle"] + [d + "_candle" for d in DYES]])
    L = []
    A = L.append
    A("# LULLVANE SHADER - material ids. Shader side: shaders/lib/materials.glsl")
    A("# foliage")
    A("block.1 = " + mc(*[w + "_leaves" for w in WOODS if w != "cherry"], "azalea_leaves", "flowering_azalea_leaves"))
    A("block.5 = " + mc("cherry_leaves"))
    A("block.2 = " + mc("short_grass", "fern", "dead_bush", "dandelion", "poppy", "blue_orchid", "allium", "azure_bluet",
                         "red_tulip", "orange_tulip", "white_tulip", "pink_tulip", "oxeye_daisy", "cornflower",
                         "lily_of_the_valley", "wither_rose", "torchflower", "sweet_berry_bush", "wheat", "carrots",
                         "potatoes", "beetroots", "torchflower_crop", "pitcher_crop", "mangrove_propagule", "bamboo_sapling",
                         "crimson_roots", "warped_roots", "nether_sprouts", "azalea", "flowering_azalea",
                         *[w + "_sapling" for w in WOODS if w != "mangrove"]) + " " +
      " ".join("minecraft:%s:half=lower" % t for t in tall))
    A("block.3 = " + " ".join("minecraft:%s:half=upper" % t for t in tall) + " " + mc("hanging_roots", "spore_blossom"))
    A("block.4 = " + mc("vine", "weeping_vines", "weeping_vines_plant", "twisting_vines", "twisting_vines_plant") +
      " minecraft:cave_vines:berries=false minecraft:cave_vines_plant:berries=false")
    A("# fluids, ice, snow, sand")
    A("block.8 = " + mc("water"))
    A("block.9 = " + mc("lava"))
    A("block.10 = " + mc("ice", "frosted_ice"))
    A("block.11 = " + mc("packed_ice", "blue_ice"))
    A("block.12 = " + mc("snow", "snow_block", "powder_snow"))
    A("block.13 = " + mc("sand", "red_sand", "sandstone", "red_sandstone", "smooth_sandstone", "smooth_red_sandstone",
                          "cut_sandstone", "cut_red_sandstone"))
    A("# metals, void stone, polished stone")
    A("block.14 = " + mc("iron_block", "gold_block", "netherite_block", "raw_iron_block", "raw_gold_block", "heavy_core", "chain", "iron_bars"))
    A("block.15 = " + mc(*copper))
    A("block.16 = " + mc("obsidian", "black_concrete", "black_glazed_terracotta", "polished_blackstone", "polished_blackstone_bricks",
                          "black_terracotta", "coal_block", *family("polished_blackstone", "s", "st", "w"),
                          *family("polished_blackstone_brick", "s", "st", "w")))
    A("block.17 = " + mc("polished_andesite", "polished_diorite", "polished_granite", "quartz_block", "smooth_quartz",
                          "quartz_pillar", "quartz_bricks", "chiseled_quartz_block", "calcite", "polished_deepslate", "polished_tuff",
                          "smooth_stone", "smooth_stone_slab", "prismarine", "prismarine_bricks", "dark_prismarine",
                          *family("polished_andesite", "s", "st"), *family("polished_diorite", "s", "st"),
                          *family("polished_granite", "s", "st"), *family("smooth_quartz", "s", "st"), *family("quartz", "s", "st"),
                          *family("polished_deepslate", "s", "st", "w"), *family("polished_tuff", "s", "st", "w"),
                          *family("prismarine", "s", "st", "w"), *family("prismarine_brick", "s", "st"),
                          *family("dark_prismarine", "s", "st")))
    A("block.19 = " + mc("slime_block", "honey_block"))
    A("# surface classes for the integrated materials (smoothness, metal, generated normals): 100..110")
    A("block.100 = " + mc(*STONE))
    A("block.101 = " + mc(*PLANKS))
    A("block.102 = " + mc(*LOGS))
    A("block.103 = " + mc(*ORES) + " minecraft:redstone_ore:lit=false minecraft:deepslate_redstone_ore:lit=false")
    A("block.104 = " + mc("diamond_block", "emerald_block", "lapis_block", "redstone_block"))
    A("block.105 = " + mc(*[d + "_glazed_terracotta" for d in DYES if d != "black"]))
    A("block.106 = " + mc(*[d + "_concrete" for d in DYES if d != "black"]))
    A("block.107 = " + mc("terracotta", *[d + "_terracotta" for d in DYES if d != "black"]))
    A("block.108 = " + mc(*BRICKS))
    A("block.109 = " + mc(*DIRT))
    A("block.110 = " + mc(*[d + "_wool" for d in DYES], *[d + "_carpet" for d in DYES]))
    A("# glass: 20..35 blocks, 36..51 panes (dye order), 52 clear, 53 tinted, 54 nether portal")
    for i, d in enumerate(DYES):
        A("block.%d = minecraft:%s_stained_glass" % (20 + i, d))
    for i, d in enumerate(DYES):
        A("block.%d = minecraft:%s_stained_glass_pane" % (36 + i, d))
    A("block.52 = " + mc("glass", "glass_pane"))
    A("block.53 = " + mc("tinted_glass"))
    A("block.54 = " + mc("nether_portal"))
    A("# light sources")
    A("block.60 = " + mc("torch", "wall_torch", "lantern", "fire") + " minecraft:campfire:lit=true")
    A("block.61 = " + mc("soul_torch", "soul_wall_torch", "soul_lantern", "soul_fire") + " minecraft:soul_campfire:lit=true")
    A("block.62 = " + mc("glowstone"))
    A("block.63 = " + mc("shroomlight"))
    A("block.64 = " + mc("sea_lantern"))
    A("block.65 = " + mc("ochre_froglight"))
    A("block.66 = " + mc("verdant_froglight"))
    A("block.67 = " + mc("pearlescent_froglight"))
    A("block.68 = " + mc("magma_block"))
    A("block.69 = " + mc("end_rod"))
    A("block.70 = " + mc("beacon"))
    A("block.71 = " + mc("amethyst_block", "budding_amethyst"))
    A("block.72 = " + mc("amethyst_cluster", "large_amethyst_bud", "medium_amethyst_bud", "small_amethyst_bud"))
    A("block.73 = " + mc("glow_lichen"))
    A("block.74 = minecraft:cave_vines:berries=true minecraft:cave_vines_plant:berries=true")
    A("block.75 = minecraft:redstone_torch:lit=true minecraft:redstone_wall_torch:lit=true minecraft:redstone_lamp:lit=true "
      "minecraft:redstone_ore:lit=true minecraft:deepslate_redstone_ore:lit=true")
    A("block.76 = " + mc("jack_o_lantern"))
    A("block.77 = " + candle_states)
    A("block.78 = " + " ".join("minecraft:respawn_anchor:charges=%d" % c for c in range(1, 5)))
    A("block.80 = " + mc("end_portal", "end_gateway"))
    A("block.81 = " + mc("sculk", "sculk_vein", "sculk_catalyst", "sculk_sensor", "calibrated_sculk_sensor", "sculk_shrieker"))
    A("block.82 = " + mc("crying_obsidian"))
    A("block.83 = " + mc("conduit"))
    A("block.84 = " + " ".join(bulbs))
    A("block.85 = " + mc("light"))
    A("block.86 = minecraft:furnace:lit=true minecraft:smoker:lit=true minecraft:blast_furnace:lit=true")
    A("block.87 = " + mc("enchanting_table", "ender_chest"))
    A("block.88 = " + mc("sea_pickle"))
    return "\n".join(L) + "\n"


def entity_properties():
    return "\n".join([
        "# LULLVANE SHADER - entity ids (gbuffers_entities / entities_translucent / shadow)",
        "entity.1001 = minecraft:block_display",
        "entity.1002 = minecraft:item_display",
        "entity.1003 = minecraft:text_display",
        "entity.1004 = minecraft:lightning_bolt",
        "entity.1005 = minecraft:glow_item_frame",
        "entity.1006 = minecraft:experience_orb",
        "entity.1007 = minecraft:end_crystal",
        "entity.1008 = minecraft:player",
        "entity.1009 = minecraft:glow_squid minecraft:blaze minecraft:magma_cube minecraft:allay minecraft:vex",
        "entity.1010 = minecraft:interaction",
    ]) + "\n"


def item_properties():
    return "\n".join([
        "# LULLVANE SHADER - held / dropped item ids (block items use block.properties ids automatically)",
        "item.60 = " + mc("torch", "lantern", "campfire", "blaze_rod", "fire_charge"),
        "item.61 = " + mc("soul_torch", "soul_lantern", "soul_campfire"),
        "item.62 = " + mc("glowstone", "glowstone_dust"),
        "item.63 = " + mc("shroomlight"),
        "item.64 = " + mc("sea_lantern", "prismarine_crystals"),
        "item.65 = " + mc("ochre_froglight"),
        "item.66 = " + mc("verdant_froglight"),
        "item.67 = " + mc("pearlescent_froglight"),
        "item.68 = " + mc("magma_block", "magma_cream"),
        "item.69 = " + mc("end_rod"),
        "item.70 = " + mc("beacon", "nether_star"),
        "item.72 = " + mc("amethyst_cluster", "large_amethyst_bud", "amethyst_shard"),
        "item.73 = " + mc("glow_lichen", "glow_ink_sac"),
        "item.74 = " + mc("glow_berries"),
        "item.75 = " + mc("redstone_torch", "redstone_lamp"),
        "item.76 = " + mc("jack_o_lantern"),
        "item.82 = " + mc("crying_obsidian"),
        "item.83 = " + mc("conduit", "heart_of_the_sea"),
        "item.84 = " + mc("copper_bulb", "exposed_copper_bulb", "weathered_copper_bulb", "oxidized_copper_bulb"),
        "item.9 = " + mc("lava_bucket"),
    ]) + "\n"


def dimension_properties():
    out = ["# LULLVANE SHADER - every Aetherion world gets its own look",
           "#   world0      main overworlds (mmo-r Origin + Eldervale isles, hub, other backends)",
           "#   world_exile aetherion_exile (mmo-c ferry through the Veil)",
           "#   world_isle  personal + guild islands (mmo-i): clean void, perf-first",
           "#   world_helios Helios Requiem arena  -  world_void World Eater  -  world_veins Amethyst Mine",
           "#   world_aux   dungeon instances (aedun_*) and any world not listed"]
    for folder, (_, ids) in WORLDS.items():
        out.append("dimension.%s = %s" % (folder, " ".join(ids)))
    return "\n".join(out) + "\n"


def build(out_root):
    shaders = os.path.join(out_root, "shaders")
    if os.path.exists(out_root):
        shutil.rmtree(out_root)
    os.makedirs(shaders)
    for d in ("lib", "program", "lang"):
        shutil.copytree(os.path.join(SRC, d), os.path.join(shaders, d))
    tpl = open(os.path.join(SRC, "shaders.properties.in"), encoding="utf-8").read()
    tpl = tpl.replace("@@PROGRAM_SWITCHES@@", program_switches())
    tpl = tpl.replace("@@ATMOSPHERE@@", gen_atmosphere.emit())
    open(os.path.join(shaders, "shaders.properties"), "w", encoding="utf-8").write(tpl)
    blocks = block_properties()
    check_unique(blocks)
    open(os.path.join(shaders, "block.properties"), "w", encoding="utf-8").write(blocks)
    open(os.path.join(shaders, "entity.properties"), "w", encoding="utf-8").write(entity_properties())
    open(os.path.join(shaders, "item.properties"), "w", encoding="utf-8").write(item_properties())
    open(os.path.join(shaders, "dimension.properties"), "w", encoding="utf-8").write(dimension_properties())
    for folder, (define, _) in WORLDS.items():
        fd = os.path.join(shaders, folder)
        os.makedirs(fd)
        for prog, (src, flavour) in PROGRAMS.items():
            for stage in ("vsh", "fsh"):
                open(os.path.join(fd, "%s.%s" % (prog, stage)), "w").write(stub(define, prog, stage, src, flavour))
        open(os.path.join(fd, "shadowcomp.csh"), "w").write(stub(define, "shadowcomp", "csh", "floodfill", None))
    return shaders


def zip_pack(out_root, zip_path):
    with zipfile.ZipFile(zip_path, "w", zipfile.ZIP_DEFLATED) as z:
        for dp, dn, fn in os.walk(out_root):
            dn.sort()
            for f in sorted(fn):
                p = os.path.join(dp, f)
                z.write(p, os.path.relpath(p, out_root))


if __name__ == "__main__":
    out = os.path.join(DIST, "LullvaneShader")
    build(out)
    for extra in ("README.md", "LICENSE.txt"):
        p = os.path.join(ROOT, "pack", extra)
        if os.path.exists(p):
            shutil.copy(p, out)
    zp = os.path.join(DIST, "LullvaneShader_v%s.zip" % VERSION)
    if os.path.exists(zp):
        os.remove(zp)
    zip_pack(out, zp)
    print("built", out, "and", zp)
