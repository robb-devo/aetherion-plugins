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
        String recipe = wanted(player);
        if (recipe == null) {
            return;
        }
        NamespacedKey key = new NamespacedKey(plugin, recipe);
        // the window id is only set once the screen is open on the client: one tick later
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && player.getOpenInventory().getTopInventory().getType() == InventoryType.WORKBENCH) {
                de.aetherion.core.api.GhostRecipe.show(player, key);
            }
        }, 2L);
    }

    /** The first recipe id the lesson's Journal call points at, or null. */
    private static String wanted(Player player) {
        try {
            de.aetherion.core.api.QuestProgressAccess quests = de.aetherion.core.api.AetherServices.quests();
            de.aetherion.core.api.QuestProgressAccess.JournalCall call = quests == null ? null : quests.journalCall(player);
            if (call == null || call.focus() == null || !"RECIPES".equalsIgnoreCase(call.tile())) {
                return null;
            }
            for (String id : call.focus().split(",")) {
                String clean = id.trim().toLowerCase(java.util.Locale.ROOT);
                if (!clean.isEmpty() && clean.matches("[a-z0-9_./-]+")) {
                    return clean;
                }
            }
        } catch (LinkageError | RuntimeException ignored) {
            // no quests here
        }
        return null;
    }
}
