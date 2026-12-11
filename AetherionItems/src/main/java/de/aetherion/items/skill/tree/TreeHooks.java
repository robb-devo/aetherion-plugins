package de.aetherion.items.skill.tree;

import de.aetherion.items.skill.AetherSkill.Category;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Locale;

/**
 * Small lookups the trees need about the world: which skill's tool a player holds (the tool rule) and whether they
 * are in the Lullveins (Deep Fortune). The Mining plugin names its Lullveins world here when it is not the default.
 */
public final class TreeHooks {

    private static volatile String lullveinsWorld = "lullveins";

    private TreeHooks() {
    }

    /** Called by AetherionMining with the world of its Lullveins (config {@code lullveins.world}). */
    public static void lullveinsWorld(String name) {
        if (name != null && !name.isBlank()) {
            lullveinsWorld = name.trim();
        }
    }

    public static boolean inLullveins(Player player) {
        World world = player == null ? null : player.getWorld();
        return world != null && world.getName().equalsIgnoreCase(lullveinsWorld);
    }

    /**
     * The gathering skill whose tool this is: any pickaxe (the Lull Drill is a netherite pickaxe) for Mining, an axe
     * for Foraging, a hoe for Farming, a fishing rod for Fishing; {@code null} for anything else.
     */
    public static Category toolSkill(ItemStack item) {
        if (item == null) {
            return null;
        }
        Material type = item.getType();
        if (type == Material.FISHING_ROD) {
            return Category.FISHING;
        }
        String name = type.name();
        if (name.endsWith("_PICKAXE")) {
            return Category.MINING;
        }
        if (name.endsWith("_AXE")) {
            return Category.FORAGING;
        }
        if (name.endsWith("_HOE")) {
            return Category.FARMING;
        }
        return null;
    }

    /** True when the player holds the tool of {@code skill} in the main hand. */
    public static boolean holdsTool(Player player, Category skill) {
        return player != null && skill != null && toolSkill(player.getInventory().getItemInMainHand()) == skill;
    }

    static String world(Player player) {
        World world = player == null ? null : player.getWorld();
        return world == null ? "" : world.getName().toLowerCase(Locale.ROOT);
    }
}
