package de.aetherion.items.listener;

import de.aetherion.items.item.AccessoryItems;
import de.aetherion.items.manager.ItemManager;

import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;


/*
 * =========================================================
 * AETHERION ITEM PROTECTION LISTENER
 * =========================================================
 *
 * Verhindert, dass Aetherion-Items vom Spieler
 * aus dem Inventar gedroppt werden können.
 *
 * Normale Minecraft-Items bleiben vollständig
 * normal droppbar.
 *
 */
public class ItemProtectionListener implements Listener {


    /*
     * =========================================================
     * ITEM MANAGER
     * =========================================================
     */

    private final ItemManager itemManager;


    /*
     * =========================================================
     * CONSTRUCTOR
     * =========================================================
     */

    public ItemProtectionListener(
            ItemManager itemManager
    ) {

        this.itemManager = itemManager;

    }


    /*
     * =========================================================
     * ITEM DROP
     * =========================================================
     */

    @EventHandler(
            priority = EventPriority.HIGHEST,
            ignoreCancelled = true
    )
    public void onItemDrop(
            PlayerDropItemEvent event
    ) {

        ItemStack item =
                event.getItemDrop()
                        .getItemStack();


        /*
         * =====================================================
         * KEIN ITEM
         * =====================================================
         */

        if (
                item == null
                        || item.getType().isAir()
        ) {

            return;

        }


        /*
         * =====================================================
         * MUSS AETHERION ITEM SEIN
         * =====================================================
         */

        if (!itemManager.isAetherionItem(item)) {
            return;
        }

        // Our items never land on the ground (no loss, no trade around the market). Until 2026-12-08 the drop was
        // held back without a word, and nobody found a way to get rid of anything ("nicht droppen", 2026-12-06).
        // Now the first press says so, and a second press of the same item within three seconds destroys it.
        org.bukkit.entity.Player player = event.getPlayer();
        String id = itemManager.getItemId(item);
        long now = System.currentTimeMillis();
        String[] last = warned.get(player.getUniqueId());
        if (last != null && id != null && id.equals(last[0]) && now - Long.parseLong(last[1]) <= 3000L) {
            warned.remove(player.getUniqueId());
            event.getItemDrop().remove();
            player.playSound(player.getLocation(), org.bukkit.Sound.BLOCK_LAVA_EXTINGUISH, 0.5f, 1.4f);
            de.aetherion.core.api.ActionBarLane.show(player, de.aetherion.core.exile.Say.t(player,
                    "§7Destroyed §8· §f" + item.getAmount() + "× " + plain(item),
                    "§7Vernichtet §8· §f" + item.getAmount() + "× " + plain(item)), 60);
            return;
        }
        event.setCancelled(true);
        warned.put(player.getUniqueId(), new String[] {id == null ? "" : id, Long.toString(now)});
        de.aetherion.core.api.ActionBarLane.show(player, net.kyori.adventure.text.Component.text()
                .append(net.kyori.adventure.text.Component.text(de.aetherion.core.exile.Say.t(player,
                        "Lullvane items don't drop. Press ", "Lullvane-Items fallen nicht auf den Boden. Drück "),
                        net.kyori.adventure.text.format.NamedTextColor.GRAY))
                .append(net.kyori.adventure.text.Component.keybind("key.drop", net.kyori.adventure.text.format.NamedTextColor.WHITE))
                .append(net.kyori.adventure.text.Component.text(de.aetherion.core.exile.Say.t(player,
                        " again to destroy it", " nochmal, um es zu vernichten"),
                        net.kyori.adventure.text.format.NamedTextColor.GRAY))
                .build(), 70);

    }

    /** Last refused drop per player: item id and when (ms), for the destroy-on-second-press. */
    private final java.util.Map<java.util.UUID, String[]> warned = new java.util.concurrent.ConcurrentHashMap<>();

    private static String plain(ItemStack item) {
        if (item.hasItemMeta() && item.getItemMeta().hasDisplayName()) {
            return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                    .serialize(item.getItemMeta().displayName());
        }
        return item.getType().name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        ItemStack item = event.getItemInHand();
        String itemId = itemManager.getItemId(item);
        if (itemId == null) {
            return;
        }
        if (itemId.startsWith("compressed_")
                || itemId.startsWith("compacted_")
                || itemManager.isWand(item)
                || AccessoryItems.isCharm(itemId)) {
            event.setCancelled(true);
            if (itemId.startsWith("compressed_") || itemId.startsWith("compacted_")) {
                de.aetherion.core.api.ActionBarLane.show(event.getPlayer(), de.aetherion.core.exile.Say.t(event.getPlayer(),
                        "§cCompressed and compacted items cannot be placed.", "§cGepresste Items lassen sich nicht setzen."));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCharmUse(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        ItemStack stack = event.getItem();
        if (!AccessoryItems.isCharm(itemManager.getItemId(stack))) {
            return;
        }
        Material type = stack.getType();
        if (!type.isBlock() && type != Material.WHEAT_SEEDS && !type.name().endsWith("_SEEDS")
                && type != Material.COCOA_BEANS && type != Material.SWEET_BERRIES) {
            return;
        }
        event.setCancelled(true);
        event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
        event.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY);
    }

}