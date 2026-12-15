package de.aetherion.items.stash;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.CharacterTransport;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.storage.StorageHolder;
import de.aetherion.items.util.QuestProgressHook;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerAttemptPickupItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;

/**
 * The Stash around the player: read on joining, saved on leaving, the old sacks swept out of bag, ender chest and
 * Storage (gone 2026-12-15, no migration before beta), and what the player walks over routed by the category's
 * switch: "Stash first" onto the shelf straight away, "Bag first" onto the shelf only once nothing fits into the bag.
 * Gathering that hands items over directly ({@code InventoryDrops}, Auto-Pickup) asks the Stash itself.
 */
public final class StashListener implements Listener {

    private final AetherionItems plugin;
    private final StashService stash;

    public StashListener(AetherionItems plugin, StashService stash) {
        this.plugin = plugin;
        this.stash = stash;
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        stash.load(player);
        int gone = sweep(player.getInventory()) + sweep(player.getEnderChest());
        if (gone > 0) {
            plugin.getLogger().info("Stash: " + gone + " old sack item(s) of " + player.getName() + " removed.");
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> stash.remind(player), 160L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        stash.forget(event.getPlayer().getUniqueId());
    }

    /** A Storage page can still hold an old sack: it goes when the page opens (the page saves itself on closing). */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        if (event.getInventory().getHolder() instanceof StorageHolder && event.getPlayer() instanceof Player player) {
            int gone = sweep(event.getInventory());
            if (gone > 0) {
                plugin.getLogger().info("Stash: " + gone + " old sack item(s) in the Storage of " + player.getName()
                        + " removed.");
            }
        }
    }

    private int sweep(Inventory inventory) {
        int gone = 0;
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack item = inventory.getItem(slot);
            if (stash.oldSack(item)) {
                inventory.setItem(slot, null);
                gone++;
            }
        }
        return gone;
    }

    /**
     * Walking over a resource. Vanilla's pickup stays untouched wherever the bag takes the item (its events, quests
     * and notes run as always); the Stash steps in only for "Stash first", or when nothing of it fits into the bag.
     * The item on the ground is changed only after this event is cancelled, so nothing is counted twice.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAttemptPickup(PlayerAttemptPickupItemEvent event) {
        Player player = event.getPlayer();
        Item item = event.getItem();
        if (player.getGameMode() == GameMode.SPECTATOR || !player.getCanPickupItems() || !item.isValid()) {
            return;
        }
        UUID owner = item.getOwner();
        if (owner != null && !owner.equals(player.getUniqueId())) {
            return;
        }
        if (held(player) || !stash.unlocked(player)) {
            return;
        }
        ItemStack stack = item.getItemStack();
        StashTable.Entry entry = stack == null ? null : stash.match(stack);
        if (entry == null) {
            return;
        }
        int amount = stack.getAmount();
        boolean stashFirst = stash.mode(player, entry.category()) == StashService.Mode.STASH_FIRST;
        if (!stashFirst && event.getRemaining() < amount) {
            return; // the bag takes it, or part of it: the rest is asked about again next tick
        }
        int put = stash.deposit(player, stack);
        if (put <= 0) {
            return; // the shelf is full: the bag's turn, as without a Stash
        }
        event.setCancelled(true);
        player.playPickupItemAnimation(item, put);
        stash.noteGathered(player, put);
        QuestProgressHook.noteCollected(player, stack.getType(), put);
        if (plugin.recipeUnlocks() != null) {
            plugin.recipeUnlocks().noteObtained(player, stack);
        }
        if (put >= amount) {
            item.remove();
        } else {
            ItemStack rest = stack.clone();
            rest.setAmount(amount - put);
            item.setItemStack(rest);
        }
    }

    /** Between two backends: nothing goes into a Stash that has already left with the character. */
    private static boolean held(Player player) {
        try {
            CharacterTransport transport = AetherServices.transport();
            return transport != null && (transport.isHeld(player.getUniqueId())
                    || transport.isArriving(player.getUniqueId()));
        } catch (LinkageError | RuntimeException ignored) {
            return false;
        }
    }
}
