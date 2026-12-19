package de.aetherion.beta.listener;

import de.aetherion.beta.AetherionBeta;
import de.aetherion.beta.menu.AdminBetaMenu;
import de.aetherion.beta.menu.BetaMenus;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public final class MenuListener implements Listener {

    private final AetherionBeta plugin;

    public MenuListener(AetherionBeta plugin) {
        this.plugin = plugin;
    }

    /** Nothing on the journal's pages is an item to take: drags over them stay put. */
    @EventHandler
    public void onDrag(org.bukkit.event.inventory.InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof BetaMenus.Holder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getView().getTopInventory().getHolder() instanceof BetaMenus.Holder holder) {
            event.setCancelled(true);
            if (event.getClickedInventory() != null
                    && event.getClickedInventory().equals(event.getView().getTopInventory())) {
                BetaMenus.click(player, holder, event.getRawSlot(), event.getClick());
            }
            return;
        }
        if (event.getView().getTopInventory().getHolder() instanceof AdminBetaMenu.RootHolder) {
            event.setCancelled(true);
            if (event.getClickedInventory() != null
                    && event.getClickedInventory().equals(event.getView().getTopInventory())) {
                AdminBetaMenu.handleRoot(plugin, player, event.getSlot(), event.getCurrentItem());
            }
            return;
        }
        if (event.getView().getTopInventory().getHolder() instanceof AdminBetaMenu.PlayerHolder) {
            event.setCancelled(true);
            if (event.getClickedInventory() != null
                    && event.getClickedInventory().equals(event.getView().getTopInventory())) {
                AdminBetaMenu.handlePlayer(plugin, player, event.getSlot());
            }
        }
    }

    @EventHandler
    public void onBook(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        ItemStack item = event.getItem();
        if (!plugin.book().isBook(item)) {
            return;
        }
        switch (event.getAction()) {
            case RIGHT_CLICK_AIR, RIGHT_CLICK_BLOCK -> {
                event.setCancelled(true);
                BetaMenus.open(plugin, event.getPlayer());
            }
            default -> {
            }
        }
    }
}
