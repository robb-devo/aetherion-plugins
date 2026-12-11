package de.aetherion.core.api;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A page that uses the whole window (2026-12-11, the skill trees): while it is open, the player's own inventory rows
 * under a chest page show what the page puts there (invisible items that carry tooltips) instead of the player's
 * items, so the pack can draw over the full height of the window. Nothing in the real inventory changes: only the
 * packets that show it are rewritten, and the moment the page closes the client gets the real contents again.
 *
 * <p>Also changes the title of the open page as a component (fonts and colours), without reopening it.
 *
 * <p>Needs ProtocolLib (every MMO backend has it); without it a page opens as a plain chest page and the inventory
 * shows as always. The packet code lives in {@link Net}, so Core loads without ProtocolLib.
 */
public final class InventoryVeil implements Listener {

    /** Slots of a six-row chest view that show the player's inventory: 27 main, then 9 hotbar. */
    public static final int LOWER_FROM = 54;
    public static final int LOWER_SLOTS = 36;

    private static volatile boolean installed;
    private static volatile JavaPlugin owner;
    private static final Map<UUID, Veil> VEILS = new ConcurrentHashMap<>();

    /** One player's veiled page. */
    static final class Veil {
        /** Window id the client knows the page by; -1 until its open packet went out. */
        volatile int windowId = -1;
        /** True between the call that opens the page and its open packet. */
        volatile boolean opening = true;
        volatile ItemStack[] lower;
        /** The title the next open packet of this window carries (a retitle), as JSON. */
        volatile String title;
    }

    private InventoryVeil() {
    }

    /** Call once ProtocolLib is enabled. */
    public static void install(JavaPlugin plugin) {
        owner = plugin;
        Net.install(plugin);
        Bukkit.getPluginManager().registerEvents(new InventoryVeil(), plugin);
        installed = true;
        plugin.getLogger().info("Inventory veil on: full-window pages hide the inventory rows while open.");
    }

    /** True when pages can hide the inventory rows here. */
    public static boolean available() {
        return installed;
    }

    /**
     * Opens {@code inventory} (a six-row chest page, its title already the page's component) with the 36 inventory
     * slots under it showing {@code lower} (index 0 = the first main row's left slot, 27..35 = the hotbar).
     */
    public static InventoryView open(Player player, Inventory inventory, ItemStack[] lower) {
        if (player == null || inventory == null) {
            return null;
        }
        if (installed) {
            Veil veil = new Veil();
            veil.lower = copy(lower);
            VEILS.put(player.getUniqueId(), veil);
        }
        InventoryView view = player.openInventory(inventory);
        if (view == null || view.getTopInventory() != inventory) {
            VEILS.remove(player.getUniqueId());
        }
        return view;
    }

    /** True while {@code player} has a veiled page open. */
    public static boolean veiled(Player player) {
        return player != null && VEILS.containsKey(player.getUniqueId());
    }

    /** New contents for the inventory rows of the open page; sent at once. */
    public static void lower(Player player, ItemStack[] lower) {
        Veil veil = player == null ? null : VEILS.get(player.getUniqueId());
        if (veil == null) {
            return;
        }
        veil.lower = copy(lower);
        player.updateInventory();
    }

    /**
     * A new title for the open page. With the veil this is the component as it is (fonts, colours); without it, the
     * same text as a plain title.
     */
    public static void retitle(Player player, Component title) {
        if (player == null || title == null) {
            return;
        }
        InventoryView view = player.getOpenInventory();
        Veil veil = VEILS.get(player.getUniqueId());
        if (veil == null || !installed) {
            view.setTitle(LegacyComponentSerializer.legacySection().serialize(title));
            return;
        }
        veil.title = GsonComponentSerializer.gson().serialize(title);
        // the server sends the open packet again (same window), the listener puts the component in, then the items
        view.setTitle("·");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        Veil veil = VEILS.get(player.getUniqueId());
        if (veil == null || veil.opening) {
            // a page that is just opening closed the one before it: that veil is the new page's
            return;
        }
        VEILS.remove(player.getUniqueId());
        JavaPlugin plugin = owner;
        if (plugin != null) {
            // the real inventory back on the client, after whatever opens next has sent its own window
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline() && !veiled(player)) {
                    player.updateInventory();
                }
            });
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        VEILS.remove(event.getPlayer().getUniqueId());
    }

    static Veil veil(Player player) {
        return player == null ? null : VEILS.get(player.getUniqueId());
    }

    private static ItemStack[] copy(ItemStack[] lower) {
        ItemStack[] out = new ItemStack[LOWER_SLOTS];
        if (lower != null) {
            for (int i = 0; i < LOWER_SLOTS && i < lower.length; i++) {
                out[i] = lower[i] == null ? null : lower[i].clone();
            }
        }
        return out;
    }

    /** The packet side (ProtocolLib). */
    static final class Net {

        private Net() {
        }

        static void install(JavaPlugin plugin) {
            com.comphenix.protocol.ProtocolLibrary.getProtocolManager().addPacketListener(
                    new com.comphenix.protocol.events.PacketAdapter(plugin,
                            com.comphenix.protocol.events.ListenerPriority.HIGHEST,
                            com.comphenix.protocol.PacketType.Play.Server.OPEN_WINDOW,
                            com.comphenix.protocol.PacketType.Play.Server.WINDOW_ITEMS,
                            com.comphenix.protocol.PacketType.Play.Server.SET_SLOT) {
                        @Override
                        public void onPacketSending(com.comphenix.protocol.events.PacketEvent event) {
                            rewrite(event);
                        }
                    });
        }

        private static void rewrite(com.comphenix.protocol.events.PacketEvent event) {
            Player player = event.getPlayer();
            Veil veil = veil(player);
            if (veil == null || event.isCancelled()) {
                return;
            }
            com.comphenix.protocol.events.PacketContainer packet = event.getPacket();
            com.comphenix.protocol.PacketType type = event.getPacketType();
            try {
                int window = packet.getIntegers().read(0);
                if (type == com.comphenix.protocol.PacketType.Play.Server.OPEN_WINDOW) {
                    if (veil.opening) {
                        veil.windowId = window;
                        veil.opening = false;
                    }
                    String title = veil.title;
                    if (window == veil.windowId && title != null) {
                        veil.title = null;
                        // shallow: a deep clone copies the packet's MenuType into a new object that is not the
                        // registry's entry, and the encoder then kicks the player ("Can't find id for MenuType")
                        packet = packet.shallowClone();
                        packet.getChatComponents().write(0,
                                com.comphenix.protocol.wrappers.WrappedChatComponent.fromJson(title));
                        event.setPacket(packet);
                    }
                    return;
                }
                if (window == 0 || window == -2) {
                    // the player's own inventory menu (or a direct slot set): the client shares that inventory with
                    // the rows under the page, so nothing of it may arrive while the page is open
                    event.setCancelled(true);
                    return;
                }
                if (window != veil.windowId) {
                    return;
                }
                ItemStack[] lower = veil.lower;
                if (type == com.comphenix.protocol.PacketType.Play.Server.WINDOW_ITEMS) {
                    java.util.List<ItemStack> items = new java.util.ArrayList<>(packet.getItemListModifier().read(0));
                    for (int i = 0; i < LOWER_SLOTS && LOWER_FROM + i < items.size(); i++) {
                        ItemStack shown = lower == null ? null : lower[i];
                        items.set(LOWER_FROM + i, shown == null ? new ItemStack(org.bukkit.Material.AIR) : shown);
                    }
                    packet = packet.shallowClone();
                    packet.getItemListModifier().write(0, items);
                    event.setPacket(packet);
                    return;
                }
                // SET_SLOT: window, state id, slot
                int slot = packet.getIntegers().read(2);
                if (slot >= LOWER_FROM && slot < LOWER_FROM + LOWER_SLOTS) {
                    ItemStack shown = lower == null ? null : lower[slot - LOWER_FROM];
                    packet = packet.shallowClone();
                    packet.getItemModifier().write(0, shown == null ? new ItemStack(org.bukkit.Material.AIR) : shown);
                    event.setPacket(packet);
                }
            } catch (RuntimeException ex) {
                // a packet this ProtocolLib cannot read the usual way goes out as it is
            }
        }
    }
}
