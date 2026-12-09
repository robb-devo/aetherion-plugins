package de.aetherion.quests.listener;

import de.aetherion.items.AetherionItems;
import de.aetherion.items.manager.ActiveEquipmentStats;
import de.aetherion.items.manager.ItemManager;
import de.aetherion.items.model.ItemCapability;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.Iterator;

/**
 * Temper's Pickaxe, on loan for the six iron of the first horse (Robb 2026-12-03: first check whether the player
 * already has the stats to mine it alone; only if not, lend something briefly, straight into the hotbar). Iron ore
 * wants Mining Power 24; a graduate's own pick stops at 14. Before, the way to the iron led through the Shaft Foreman
 * and the Recipe Book first, which was the back and forth of the first minutes.
 * <p>
 * The pick is Temper's: it stays in the player's own inventory (no drop, no chest, no menu, no frame), it stays
 * through a death, and it goes back when he takes the six iron. A player whose own gear breaks iron ore gets none.
 */
public final class LoanPick implements Listener {

    public static final String ITEM_ID = "temper_pickaxe";
    /** Items {@code HarvestRules.requiredPower(IRON_ORE)}. */
    private static final double IRON_POWER = 24.0;

    public enum Lend { GIVEN, HAS, FULL, FAILED }

    private static ItemManager items() {
        try {
            AetherionItems plugin = AetherionItems.getInstance();
            return plugin == null ? null : plugin.getItemManager();
        } catch (LinkageError ex) {
            return null;
        }
    }

    public static boolean is(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return false;
        }
        ItemManager items = items();
        try {
            return items != null && ITEM_ID.equalsIgnoreCase(items.getItemId(item));
        } catch (LinkageError | RuntimeException ex) {
            return false;
        }
    }

    public static boolean has(Player player) {
        if (player == null) {
            return false;
        }
        for (ItemStack item : player.getInventory().getContents()) {
            if (is(item)) {
                return true;
            }
        }
        return is(player.getItemOnCursor());
    }

    /**
     * The player's own gear breaks iron ore: the best pickaxe in the bag together with everything else that counts
     * (armour, token, pet). The loan itself never counts.
     */
    public static boolean ownGearBreaksIron(Player player) {
        ItemManager items = items();
        if (player == null || items == null) {
            return false;
        }
        try {
            PlayerInventory inv = player.getInventory();
            double total = new ActiveEquipmentStats(items).getStat(player, ItemCapability.MINING_POWER);
            double rest = Math.max(0.0, total - power(items, inv.getItemInMainHand()));
            double best = 0.0;
            for (ItemStack item : inv.getStorageContents()) {
                if (item != null && item.getType().name().endsWith("_PICKAXE") && !is(item)) {
                    best = Math.max(best, power(items, item));
                }
            }
            return rest + best + 0.001 >= IRON_POWER;
        } catch (LinkageError | RuntimeException ex) {
            return false;
        }
    }

    private static double power(ItemManager items, ItemStack item) {
        if (item == null || item.getType().isAir() || !items.isAetherionItem(item)) {
            return 0.0;
        }
        return Math.max(0.0, items.getStat(item, ItemCapability.MINING_POWER));
    }

    /**
     * Into the first free hotbar slot and into the hand. Hotbar full: the item of the held slot moves into the bag.
     * No room anywhere: {@link Lend#FULL}, nothing is touched.
     */
    public static Lend lend(Player player) {
        if (player == null) {
            return Lend.FAILED;
        }
        if (has(player)) {
            return Lend.HAS;
        }
        ItemStack pick;
        try {
            AetherionItems plugin = AetherionItems.getInstance();
            pick = plugin == null || plugin.getCustomItem() == null ? null : plugin.getCustomItem().createById(ITEM_ID);
        } catch (LinkageError | RuntimeException ex) {
            pick = null;
        }
        if (pick == null) {
            return Lend.FAILED;
        }
        PlayerInventory inv = player.getInventory();
        int slot = -1;
        for (int i = 0; i < 9 && slot < 0; i++) {
            ItemStack at = inv.getItem(i);
            if (at == null || at.getType().isAir()) {
                slot = i;
            }
        }
        if (slot < 0) {
            int free = -1;
            for (int i = 9; i < 36 && free < 0; i++) {
                ItemStack at = inv.getItem(i);
                if (at == null || at.getType().isAir()) {
                    free = i;
                }
            }
            if (free < 0) {
                return Lend.FULL;
            }
            slot = inv.getHeldItemSlot();
            inv.setItem(free, inv.getItem(slot));
        }
        inv.setItem(slot, pick);
        inv.setHeldItemSlot(slot);
        return Lend.GIVEN;
    }

    /** Temper takes his pick back (every copy, wherever it sits on the player). */
    public static void takeBack(Player player) {
        if (player == null) {
            return;
        }
        PlayerInventory inv = player.getInventory();
        ItemStack[] contents = inv.getContents();
        for (int i = 0; i < contents.length; i++) {
            if (is(contents[i])) {
                inv.setItem(i, null);
            }
        }
        if (is(player.getItemOnCursor())) {
            player.setItemOnCursor(null);
        }
    }

    // ------------------------------------------------------------------ it stays with the player

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        // the horse is out (handed over on another day or another server): the loan is over
        if (MountChain.flag(player, MountChain.MOUNT) && has(player)) {
            takeBack(player);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (is(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent event) {
        if (is(event.getMainHandItem()) || is(event.getOffHandItem())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        boolean involved = is(event.getCurrentItem()) || is(event.getCursor());
        if (!involved && event.getClick() == ClickType.NUMBER_KEY && event.getHotbarButton() >= 0) {
            involved = is(player.getInventory().getItem(event.getHotbarButton()));
        }
        if (!involved && event.getClick() == ClickType.SWAP_OFFHAND) {
            involved = is(player.getInventory().getItemInOffHand());
        }
        if (!involved) {
            return;
        }
        // any open container or menu: the pick does not move at all
        if (event.getView().getTopInventory().getType() != InventoryType.CRAFTING) {
            event.setCancelled(true);
            return;
        }
        // the player's own inventory: free to move, but not out of it and not into the crafting grid
        InventoryType.SlotType slot = event.getSlotType();
        boolean out = slot == InventoryType.SlotType.OUTSIDE || event.getClick() == ClickType.DROP
                || event.getClick() == ClickType.CONTROL_DROP || event.getClick() == ClickType.SWAP_OFFHAND;
        if (out || slot == InventoryType.SlotType.CRAFTING || slot == InventoryType.SlotType.RESULT
                || slot == InventoryType.SlotType.ARMOR) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        if (!is(event.getOldCursor())) {
            return;
        }
        int top = event.getView().getTopInventory().getSize();
        for (int raw : event.getRawSlots()) {
            if (raw < top) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onEntity(PlayerInteractEntityEvent event) {
        if ((event.getRightClicked() instanceof ItemFrame || event.getRightClicked() instanceof ArmorStand)
                && is(event.getPlayer().getInventory().getItem(event.getHand()))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onStand(PlayerArmorStandManipulateEvent event) {
        if (is(event.getPlayerItem())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent event) {
        if (event.getKeepInventory()) {
            return;
        }
        Iterator<ItemStack> drops = event.getDrops().iterator();
        while (drops.hasNext()) {
            ItemStack drop = drops.next();
            if (is(drop)) {
                drops.remove();
                event.getItemsToKeep().add(drop);
            }
        }
    }
}
