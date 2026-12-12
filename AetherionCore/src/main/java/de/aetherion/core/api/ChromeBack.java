package de.aetherion.core.api;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

/**
 * The folded corner's click for kit menus (2026-12-12, UI pass step 4). {@link ChromePage#backToCorner} moves a
 * menu's own Back button to the bottom-left slot, where every page of the book has it; the menu's click logic still
 * knows the button at its old slot. A click on the corner is therefore handed on: the button goes home for a
 * moment, the menu gets the same click on the old slot, and if the page is still open afterwards the button returns
 * to the corner. Runs last (MONITOR), after the menu saw the click on the corner itself, which it takes for a
 * click on bare paper.
 */
public final class ChromeBack implements Listener {

    private boolean passing;

    public static void install(Plugin plugin) {
        Bukkit.getPluginManager().registerEvents(new ChromeBack(), plugin);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClick(InventoryClickEvent event) {
        if (passing || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        Inventory top = event.getView().getTopInventory();
        int corner = top.getSize() - 9;
        if (event.getRawSlot() != corner || corner < 0) {
            return;
        }
        ItemStack back = top.getItem(corner);
        int from = ChromePage.backFrom(back);
        if (from < 0 || from >= top.getSize()) {
            return;
        }
        event.setCancelled(true);
        if (!top.equals(player.getOpenInventory().getTopInventory())) {
            return;                              // the menu took the click on the corner itself and moved on
        }
        ItemStack under = top.getItem(from);
        top.setItem(from, ChromePage.backHome(back));
        top.setItem(corner, under != null && ChromePage.isFiller(under) ? under : null);
        passing = true;
        try {
            Bukkit.getPluginManager().callEvent(new InventoryClickEvent(event.getView(),
                    InventoryType.SlotType.CONTAINER, from, event.getClick(), event.getAction()));
        } finally {
            passing = false;
        }
        if (top.equals(player.getOpenInventory().getTopInventory())) {
            ChromePage.dressNav(top);
            ChromePage.backToCorner(top, null);  // same page still open (a toggle, a full bag): back on the corner
        }
    }
}
