package de.aetherion.items.stash;

import org.bukkit.event.inventory.ClickType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;

/**
 * An open page of the Stash (Journal › Character › Stash): the overview, one category's shelves, or what waits for a
 * full bag. Quests looks for it to know the player opened their Stash (the red thread's "Open your Stash").
 */
public final class StashHolder implements InventoryHolder {

    /** Which page. */
    public enum Kind { OVERVIEW, CATEGORY, WAITING }

    final UUID owner;
    final Kind kind;
    /** The category a CATEGORY page shows, else null. */
    final StashTable.Category category;
    /** The page of the WAITING list, from 0. */
    final int page;
    final Map<Integer, BiConsumer<Player, ClickType>> actions = new HashMap<>();
    Inventory inventory;

    StashHolder(UUID owner, Kind kind, StashTable.Category category, int page) {
        this.owner = owner;
        this.kind = kind;
        this.category = category;
        this.page = page;
    }

    public Kind kind() {
        return kind;
    }

    void bind(int[] slots, BiConsumer<Player, ClickType> action) {
        if (slots == null || action == null) {
            return;
        }
        for (int slot : slots) {
            if (slot >= 0) {
                actions.put(slot, action);
            }
        }
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
