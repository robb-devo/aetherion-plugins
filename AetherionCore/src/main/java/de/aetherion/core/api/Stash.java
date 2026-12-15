package de.aetherion.core.api;

import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;

/**
 * The Stash (Robb 2026-12-15, in place of the old sacks): every resource of every skill has its own place in it,
 * Journal › Character › Stash. It also keeps the overflow (Robb 2026-12-04: "wir brauchen auch sowas, wie ne art
 * overflow stash? wie bei hypixel. falls man voll is, und eig items bekommen sollte. das die, nich random liegen
 * bleiben oder verloren gehen").
 *
 * <p>Whatever the game hands a player (a reward, a craft, a purchase, loot) and that does not fit into the bag goes
 * here instead of onto the ground: a resource onto its shelf, anything else onto the "waiting" page, and
 * {@code /stash} hands it back. AetherionItems keeps the Stash and its menu ({@link Backend}); without it the old
 * rule holds and the item drops at the player's feet, owned by them.
 *
 * <p>Resources are named by a key: a plain vanilla item by its material in lower case ({@code iron_ingot}), an
 * Aetherion item by its id ({@code compressed_coal}). Code that wants resources from a player (a quest hand-in,
 * an NPC's price, a recipe) counts and takes them with {@link #count} and {@link #take} after the bag.
 */
public final class Stash {

    /** Whoever keeps the stashes (AetherionItems). */
    public interface Backend {
        /** Keeps {@code item} for this player. False when it could not (then it drops). */
        boolean keep(Player player, ItemStack item);

        /** How many of the resource {@code key} this player has in their Stash. */
        default int count(Player player, String key) {
            return 0;
        }

        /** Takes up to {@code amount} of the resource {@code key} out of the Stash; returns how many it took. */
        default int take(Player player, String key, int amount) {
            return 0;
        }

        /**
         * The Stash's turn before the bag: a resource whose shelf is set to "Stash first" goes in as far as it
         * fits. Returns what is left for the bag (null when nothing is).
         */
        default ItemStack first(Player player, ItemStack item) {
            return item;
        }
    }

    private static volatile Backend backend;

    private Stash() {
    }

    public static void backend(Backend keeper) {
        backend = keeper;
    }

    /** Gives {@code item}: into the bag, and what does not fit into the stash. */
    public static void give(Player player, ItemStack item) {
        if (player == null || item == null || item.getType().isAir()) {
            return;
        }
        ItemStack rest = item;
        Backend keeper = backend;
        if (keeper != null) {
            try {
                rest = keeper.first(player, item);
            } catch (RuntimeException failed) {
                rest = item;
            }
        }
        if (rest == null || rest.getType().isAir() || rest.getAmount() <= 0) {
            return;
        }
        overflow(player, player.getInventory().addItem(rest).values());
    }

    /** How many of the resource {@code key} ({@code iron_ingot}, {@code compressed_coal}) wait in the Stash. */
    public static int count(Player player, String key) {
        Backend keeper = backend;
        if (player == null || key == null || keeper == null) {
            return 0;
        }
        try {
            return Math.max(0, keeper.count(player, key));
        } catch (RuntimeException failed) {
            return 0;
        }
    }

    /** {@link #count} for a plain vanilla item. */
    public static int count(Player player, org.bukkit.Material material) {
        return material == null ? 0 : count(player, key(material));
    }

    /** Takes up to {@code amount} of {@code key} out of the Stash; returns how many it took. */
    public static int take(Player player, String key, int amount) {
        Backend keeper = backend;
        if (player == null || key == null || amount <= 0 || keeper == null) {
            return 0;
        }
        try {
            return Math.max(0, keeper.take(player, key, amount));
        } catch (RuntimeException failed) {
            return 0;
        }
    }

    /** {@link #take} for a plain vanilla item. */
    public static int take(Player player, org.bukkit.Material material, int amount) {
        return material == null ? 0 : take(player, key(material), amount);
    }

    /** The Stash key of a plain vanilla item. */
    public static String key(org.bukkit.Material material) {
        return material.name().toLowerCase(java.util.Locale.ROOT);
    }

    /** What an {@code addItem} call returned as not fitting: into the stash. */
    public static void overflow(Player player, Collection<ItemStack> rest) {
        if (player == null || rest == null) {
            return;
        }
        for (ItemStack item : rest) {
            overflow(player, item);
        }
    }

    public static void overflow(Player player, ItemStack item) {
        if (player == null || item == null || item.getType().isAir()) {
            return;
        }
        Backend keeper = backend;
        try {
            if (keeper != null && keeper.keep(player, item)) {
                return;
            }
        } catch (RuntimeException failed) {
            // falls to the ground below, never lost
        }
        Item dropped = player.getWorld().dropItem(player.getLocation().add(0, 0.2, 0), item);
        dropped.setOwner(player.getUniqueId());
        dropped.setPickupDelay(10);
    }
}
