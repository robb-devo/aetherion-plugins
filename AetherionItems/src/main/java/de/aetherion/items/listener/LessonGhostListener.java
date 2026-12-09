package de.aetherion.items.listener;

import de.aetherion.items.AetherionItems;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;

/**
 * A lesson that wants something crafted (the quest's Journal call names the recipe) shows it as a see-through
 * recipe in the crafting table the moment the player opens one (2026-12-04, Robb on Wren's sphere: "öffnet crafting
 * table, und man sieht, wie man es platzieren muss").
 */
public final class LessonGhostListener implements Listener {

    private final AetherionItems plugin;

    public LessonGhostListener(AetherionItems plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        if (event.getInventory().getType() != InventoryType.WORKBENCH || !(event.getPlayer() instanceof Player player)) {
            return;
        }
        // the window id is only set once the screen is open on the client: one tick later
        showLater(player, 2L);
    }

    /**
     * One piece is done: the grid is empty again, so the next piece the lesson wants shows right away (Robb
     * 2026-12-04 on the armour set: "es kam jetz so nur der helm. gecrafted, dann is es empty ... zum nächsten
     * swappen?"). Before, the next one came only with the next time the table was opened.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCraft(org.bukkit.event.inventory.CraftItemEvent event) {
        if (event.getInventory().getType() == InventoryType.WORKBENCH && event.getWhoClicked() instanceof Player player) {
            showLater(player, 3L);
        }
    }

    private void showLater(Player player, long ticks) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline() || player.getOpenInventory().getTopInventory().getType() != InventoryType.WORKBENCH) {
                return;
            }
            if (!gridEmpty(player.getOpenInventory().getTopInventory())) {
                return; // something lies in the grid: the client would not draw a ghost over it
            }
            String recipe = wanted(player);
            if (recipe != null) {
                de.aetherion.core.api.GhostRecipe.show(player, new NamespacedKey(plugin, recipe));
            }
        }, ticks);
    }

    private static boolean gridEmpty(org.bukkit.inventory.Inventory table) {
        for (int slot = 1; slot < table.getSize(); slot++) {
            org.bukkit.inventory.ItemStack item = table.getItem(slot);
            if (item != null && !item.getType().isAir()) {
                return false;
            }
        }
        return true;
    }

    /**
     * The first recipe the lesson's Journal call points at whose result the player does not carry or wear yet
     * (a set of four pieces walks helmet, chestplate, leggings, boots); when they have all of them, the first.
     */
    private String wanted(Player player) {
        try {
            de.aetherion.core.api.QuestProgressAccess quests = de.aetherion.core.api.AetherServices.quests();
            de.aetherion.core.api.QuestProgressAccess.JournalCall call = quests == null ? null : quests.journalCall(player);
            if (call == null || call.focus() == null || !"RECIPES".equalsIgnoreCase(call.tile())) {
                return null;
            }
            String first = null;
            for (String id : call.focus().split(",")) {
                String clean = id.trim().toLowerCase(java.util.Locale.ROOT);
                if (clean.isEmpty() || !clean.matches("[a-z0-9_./-]+")) {
                    continue;
                }
                if (first == null) {
                    first = clean;
                }
                if (!has(player, clean)) {
                    return clean;
                }
            }
            return first;
        } catch (LinkageError | RuntimeException ignored) {
            // no quests here
        }
        return null;
    }

    /** The player carries or wears what this recipe makes. */
    private boolean has(Player player, String recipe) {
        org.bukkit.inventory.Recipe made = Bukkit.getRecipe(new NamespacedKey(plugin, recipe));
        if (made == null || made.getResult().getType().isAir()) {
            return false;
        }
        org.bukkit.inventory.ItemStack result = made.getResult();
        String id = plugin.getItemManager() == null ? null : plugin.getItemManager().getItemId(result);
        for (org.bukkit.inventory.ItemStack item : player.getInventory().getContents()) {
            if (item == null || item.getType().isAir()) {
                continue;
            }
            if (id != null ? id.equals(plugin.getItemManager().getItemId(item)) : item.getType() == result.getType()) {
                return true;
            }
        }
        return false;
    }
}
