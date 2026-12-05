package de.aetherion.items.listener;

import de.aetherion.items.item.AccessoryItems;
import de.aetherion.items.manager.ItemManager;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.Locale;

/**
 * Shift + left click on a charm in one's own inventory puts it into the off hand; what was there comes back into
 * the charm's slot (Robb 2026-12-04: "können wir evt machen, das charms, mit shift links klick direkt in die off
 * hand gehen? das wäre crazy"). Only with the plain inventory open: in a chest or a menu shift-click keeps moving
 * the item across as always.
 */
public final class CharmQuickSwap implements Listener {

    private static final int OFFHAND_SLOT = 40;

    private final ItemManager items;

    public CharmQuickSwap(ItemManager items) {
        this.items = items;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (event.getClick() != ClickType.SHIFT_LEFT || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getView().getTopInventory().getType() != InventoryType.CRAFTING
                || !(event.getClickedInventory() instanceof PlayerInventory inventory)
                || event.getSlot() == OFFHAND_SLOT || event.getSlotType() == InventoryType.SlotType.ARMOR) {
            return;
        }
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType().isAir() || !charm(clicked)) {
            return;
        }
        event.setCancelled(true);
        ItemStack before = inventory.getItemInOffHand();
        inventory.setItemInOffHand(clicked);
        inventory.setItem(event.getSlot(), before.getType().isAir() ? null : before);
        player.playSound(player.getLocation(), Sound.ITEM_ARMOR_EQUIP_CHAIN, SoundCategory.PLAYERS, 0.7f, 1.4f);
    }

    private boolean charm(ItemStack item) {
        String id = items.getItemId(item);
        if (id == null) {
            return false;
        }
        return AccessoryItems.isCharm(id) || id.toLowerCase(Locale.ROOT).endsWith("_charm");
    }
}
