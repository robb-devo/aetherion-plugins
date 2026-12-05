package de.aetherion.core.api;

import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;

/**
 * The overflow stash (Robb 2026-12-04: "wir brauchen auch sowas, wie ne art overflow stash? wie bei hypixel. falls
 * man voll is, und eig items bekommen sollte. das die, nich random liegen bleiben oder verloren gehen").
 *
 * <p>Whatever the game hands a player (a reward, a craft, a purchase, loot) and that does not fit into the bag goes
 * here instead of onto the ground; {@code /stash} hands it back. AetherionItems keeps the stash and its menu
 * ({@link Backend}); without it the old rule holds and the item drops at the player's feet, owned by them.
 * Blocks one mines with a full bag still drop: that is the bag telling them to bank, not a gift going missing.
 */
public final class Stash {

    /** Whoever keeps the stashes (AetherionItems). */
    public interface Backend {
        /** Keeps {@code item} for this player. False when it could not (then it drops). */
        boolean keep(Player player, ItemStack item);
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
        overflow(player, player.getInventory().addItem(item).values());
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
