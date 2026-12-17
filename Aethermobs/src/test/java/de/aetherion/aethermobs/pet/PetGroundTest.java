package de.aetherion.aethermobs.pet;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What a pet may stand on and under (Robb 2026-12-17: cave pets in or at houses "darf nich sein"): what people built
 * against the rock and earth a cave is made of.
 */
class PetGroundTest {

    @Test
    void housesRoofsAndRoadsAreBuilt() {
        for (Material built : List.of(Material.OAK_PLANKS, Material.SPRUCE_STAIRS, Material.STONE_BRICK_SLAB,
                Material.BRICKS, Material.STONE_BRICKS, Material.COBBLESTONE, Material.MOSSY_COBBLESTONE,
                Material.GLASS, Material.GLASS_PANE, Material.WHITE_WOOL, Material.RED_CARPET, Material.OAK_DOOR,
                Material.SPRUCE_TRAPDOOR, Material.OAK_FENCE, Material.COBBLESTONE_WALL, Material.LANTERN,
                Material.TORCH, Material.WALL_TORCH, Material.RED_BED, Material.CHEST, Material.BARREL,
                Material.CRAFTING_TABLE, Material.HAY_BLOCK, Material.POLISHED_ANDESITE, Material.SMOOTH_STONE,
                Material.CUT_SANDSTONE, Material.DEEPSLATE_TILES, Material.TERRACOTTA, Material.RAIL,
                Material.CHAIN, Material.LADDER, Material.OAK_SIGN, Material.COPPER_BLOCK, Material.GLOWSTONE,
                Material.BELL, Material.BEEHIVE, Material.PACKED_MUD, Material.MUD_BRICKS)) {
            assertTrue(PetGround.built(built), built.name());
        }
    }

    @Test
    void rockEarthTreesAndPlantsAreNot() {
        for (Material wild : List.of(Material.STONE, Material.DEEPSLATE, Material.ANDESITE, Material.TUFF,
                Material.DIRT, Material.GRASS_BLOCK, Material.GRAVEL, Material.SAND, Material.SANDSTONE,
                Material.SMOOTH_BASALT, Material.CALCITE, Material.IRON_ORE, Material.DEEPSLATE_COPPER_ORE,
                Material.RAW_IRON_BLOCK, Material.OAK_LOG, Material.OAK_LEAVES, Material.OAK_WOOD,
                Material.MUSHROOM_STEM, Material.MOSS_CARPET, Material.BEE_NEST, Material.BEDROCK,
                Material.WHEAT, Material.FARMLAND, Material.DIRT_PATH, Material.AIR, Material.WATER)) {
            assertFalse(PetGround.built(wild), wild.name());
        }
    }

    @Test
    void aCaveIsRockOrEarth() {
        for (Material rock : List.of(Material.STONE, Material.DEEPSLATE, Material.GRANITE, Material.DIORITE,
                Material.ANDESITE, Material.TUFF, Material.DRIPSTONE_BLOCK, Material.GRAVEL, Material.DIRT,
                Material.CLAY, Material.COAL_ORE, Material.DEEPSLATE_DIAMOND_ORE, Material.RAW_COPPER_BLOCK,
                Material.AMETHYST_BLOCK, Material.MOSS_BLOCK)) {
            assertTrue(PetGround.rock(rock), rock.name());
        }
        for (Material notRock : List.of(Material.OAK_PLANKS, Material.STONE_BRICKS, Material.COBBLESTONE,
                Material.POLISHED_DEEPSLATE, Material.SMOOTH_STONE, Material.GLASS, Material.AIR,
                Material.OAK_LOG)) {
            assertFalse(PetGround.rock(notRock), notRock.name());
        }
    }
}
