package de.aetherion.mining;

import org.bukkit.Material;
import org.bukkit.block.Block;

import java.util.Set;
import java.util.function.Predicate;

/**
 * Shared-world mining allowlist — stone, ores, and dense mineral blocks only.
 * Diorite / andesite / granite / wool / slime stay protected.
 */
public final class MiningBlocks {

    public static final Set<Material> TYPES = Set.of(
            Material.STONE,
            Material.DEEPSLATE,

            Material.COAL_ORE,
            Material.IRON_ORE,
            Material.COPPER_ORE,
            Material.GOLD_ORE,
            Material.REDSTONE_ORE,
            Material.LAPIS_ORE,
            Material.DIAMOND_ORE,
            Material.EMERALD_ORE,

            Material.DEEPSLATE_COAL_ORE,
            Material.DEEPSLATE_IRON_ORE,
            Material.DEEPSLATE_COPPER_ORE,
            Material.DEEPSLATE_GOLD_ORE,
            Material.DEEPSLATE_REDSTONE_ORE,
            Material.DEEPSLATE_LAPIS_ORE,
            Material.DEEPSLATE_DIAMOND_ORE,
            Material.DEEPSLATE_EMERALD_ORE,

            Material.ANCIENT_DEBRIS,
            Material.NETHER_QUARTZ_ORE,
            Material.NETHER_GOLD_ORE,

            Material.AMETHYST_CLUSTER,

            Material.COAL_BLOCK,
            Material.RAW_COPPER_BLOCK,
            Material.COPPER_BLOCK,
            Material.RAW_IRON_BLOCK,
            Material.IRON_BLOCK,
            Material.RAW_GOLD_BLOCK,
            Material.GOLD_BLOCK,
            Material.REDSTONE_BLOCK,
            Material.LAPIS_BLOCK,
            Material.DIAMOND_BLOCK,
            Material.EMERALD_BLOCK,
            Material.NETHERITE_BLOCK,
            Material.QUARTZ_BLOCK
    );

    /**
     * Rock the Mining Isle's pillar is banded with besides stone and deepslate. Robb 2026-12-09 ("auf der mining
     * island, bei dem haufen hinter wick, warum sind hier so viele blöcke drinnen, die man nicht abbauen kann. mach
     * das mal nich so gemein"): where {@link #rockHere} says so (the isle under its town, and its quarries), it is
     * mined like stone: it seals and grows back, pays as stone, counts as stone. Everywhere else it stays scenery.
     */
    public static final Set<Material> ROCK = Set.of(
            Material.ANDESITE,
            Material.COBBLESTONE,
            Material.TUFF,
            Material.COBBLED_DEEPSLATE
    );

    private static volatile Predicate<Block> rockHere;

    private MiningBlocks() {
    }

    public static boolean allows(Material material) {
        return material != null && TYPES.contains(material);
    }

    /** {@link #allows(Material)}, plus {@link #ROCK} where the isle lets it be mined. */
    public static boolean allows(Block block) {
        if (block == null) {
            return false;
        }
        Material type = block.getType();
        if (TYPES.contains(type)) {
            return true;
        }
        Predicate<Block> where = rockHere;
        return where != null && ROCK.contains(type) && where.test(block);
    }

    /** True for a {@link #ROCK} block that is mined like stone here. */
    public static boolean minedAsStone(Block block) {
        Predicate<Block> where = rockHere;
        return block != null && where != null && ROCK.contains(block.getType()) && where.test(block);
    }

    /** The isle tells where its banded rock is mined (null: nowhere). */
    public static void rockWhere(Predicate<Block> where) {
        rockHere = where;
    }
}
