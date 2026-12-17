package de.aetherion.dungeons.ui;

import de.aetherion.core.api.ChromePage;
import de.aetherion.core.api.JournalBook;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** A leaf of the journal that belongs to the Deep: the page's holder and what a click on each slot does. */
public final class Leaf implements InventoryHolder {

    private final Map<Integer, Consumer<Player>> actions = new HashMap<>();
    private Inventory inventory;

    public Leaf bind(int[] slots, Consumer<Player> action) {
        for (int slot : slots) {
            actions.put(slot, action);
        }
        return this;
    }

    public Leaf bind(int slot, Consumer<Player> action) {
        if (slot >= 0) {
            actions.put(slot, action);
        }
        return this;
    }

    public void open(Player player, JournalBook book) {
        inventory = book.inventory(this);
        book.open(player, inventory, ChromePage.Theme.DUNGEON);
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    /** An icon for a line: its name and what the tooltip says. */
    public static ItemStack icon(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(lore);
            meta.addItemFlags(org.bukkit.inventory.ItemFlag.values());
            item.setItemMeta(meta);
        }
        return item;
    }

    /** Routes the clicks of every open leaf. */
    public static final class Clicks implements Listener {

        @EventHandler
        public void onClick(InventoryClickEvent event) {
            if (!(event.getView().getTopInventory().getHolder() instanceof Leaf leaf)) {
                return;
            }
            event.setCancelled(true);
            if (event.getClickedInventory() != event.getView().getTopInventory()
                    || !(event.getWhoClicked() instanceof Player player)) {
                return;
            }
            Consumer<Player> action = leaf.actions.get(event.getSlot());
            if (action != null) {
                action.accept(player);
            }
        }

        @EventHandler
        public void onDrag(InventoryDragEvent event) {
            if (event.getView().getTopInventory().getHolder() instanceof Leaf) {
                event.setCancelled(true);
            }
        }
    }
}
