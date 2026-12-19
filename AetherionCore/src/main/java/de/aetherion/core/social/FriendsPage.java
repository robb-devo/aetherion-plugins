package de.aetherion.core.social;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.ChromePage;
import de.aetherion.core.api.LangAccess;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

/**
 * The friends page on every game server ({@code /friend}, the journal's Friends button): the requests waiting
 * (click to accept, right-click to decline) and the friends, online anywhere in the network or not. A click on a
 * friend opens their card (Robb 2026-12-19: no instant trip): visit their island, party invite, write, remove. Reads {@link FriendBook}, so it shows the same list everywhere.
 */
public final class FriendsPage implements Listener, PluginMessageListener {

    private static final String CHANNEL = "BungeeCord";
    private static final int SIZE = 54;
    private static final int INFO = 4;
    private static final int CLOSE = 49;
    private static final long NETWORK_MS = 8000L;

    private final JavaPlugin plugin;
    private final BiConsumer<Player, String> visit;
    /** Everyone online in the network (the proxy's PlayerList ALL), lower case, and when it was heard. */
    private volatile Set<String> network = Set.of();
    private volatile long heard;

    private FriendsPage(JavaPlugin plugin, BiConsumer<Player, String> visit) {
        this.plugin = plugin;
        this.visit = visit;
    }

    public static FriendsPage start(JavaPlugin plugin, BiConsumer<Player, String> visit) {
        FriendsPage page = new FriendsPage(plugin, visit);
        Bukkit.getPluginManager().registerEvents(page, plugin);
        if (!Bukkit.getMessenger().isOutgoingChannelRegistered(plugin, CHANNEL)) {
            Bukkit.getMessenger().registerOutgoingPluginChannel(plugin, CHANNEL);
        }
        Bukkit.getMessenger().registerIncomingPluginChannel(plugin, CHANNEL, page);
        return page;
    }

    private static boolean de(Player player) {
        LangAccess lang = AetherServices.lang();
        return lang != null && lang.german(player);
    }

    private static String t(Player player, String en, String de) {
        return de(player) ? de : en;
    }

    // ------------------------------------------------------------------ the page

    public void open(Player player) {
        ask(player);
        Holder holder = new Holder();
        Inventory inventory = Bukkit.createInventory(holder, SIZE, t(player, "Friends", "Freunde"));
        holder.inventory = inventory;
        fill(player, holder);
        ChromePage.open(player, inventory, ChromePage.Theme.AETHER);
    }

    private void fill(Player player, Holder holder) {
        Inventory inventory = holder.inventory;
        ItemStack pane = ChromePage.spacer();
        for (int i = 0; i < SIZE; i++) {
            inventory.setItem(i, pane.clone());
        }
        holder.slots.clear();
        holder.friend = null;
        holder.removeArmed = false;
        FriendBook.Page page = FriendBook.read(player.getUniqueId());
        inventory.setItem(INFO, named(Material.PLAYER_HEAD, "§f" + t(player, "Friends", "Freunde"),
                t(player, "§7Friends: §f", "§7Freunde: §f") + page.friends.size() + " §8/ " + FriendBook.MAX_FRIENDS,
                t(player, "§7Requests: §f", "§7Anfragen: §f") + page.incoming.size(),
                "",
                t(player, "§8Add someone: §7/friend add <name>", "§8Jemanden hinzufügen: §7/friend add <Name>")));
        int slot = 10;
        for (Map.Entry<UUID, Long> ask : page.incoming.entrySet()) {
            if (slot > 16) {
                break;
            }
            String name = page.nameOf(ask.getKey());
            inventory.setItem(slot, head(ask.getKey(), "§e" + name,
                    t(player, "§eWants to be your friend", "§eMöchte dein Freund sein"),
                    "",
                    t(player, "§aClick §7to accept", "§aKlick §7zum Annehmen"),
                    t(player, "§cRight-click §7to decline", "§cRechtsklick §7zum Ablehnen")));
            holder.slots.put(slot, new Entry(ask.getKey(), name, true));
            slot++;
        }
        slot = 19;
        for (UUID friend : page.friends) {
            if (slot > 43) {
                break;
            }
            if (slot % 9 == 8) {
                slot += 2;
            }
            String name = page.nameOf(friend);
            String where = Presence.where(friend);
            boolean online = !where.isEmpty() || online(name);
            inventory.setItem(slot, head(friend, (online ? "§a" : "§7") + name,
                    online ? t(player, "§aOnline", "§aOnline") + (where.isEmpty() ? "" : " §8· §7" + where)
                            : t(player, "§8Offline", "§8Offline"),
                    "",
                    t(player, "§eClick §7for more", "§eKlick §7für mehr")));
            holder.slots.put(slot, new Entry(friend, name, false));
            slot++;
        }
        if (page.friends.isEmpty() && page.incoming.isEmpty()) {
            inventory.setItem(31, named(Material.PAPER, "§7" + t(player, "No friends yet", "Noch keine Freunde"),
                    t(player, "§8/friend add <name> sends a request.", "§8/friend add <Name> schickt eine Anfrage.")));
        }
        ItemStack close = new ItemStack(Material.BARRIER);
        ItemMeta meta = close.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§c" + t(player, "Close", "Schließen"));
            close.setItemMeta(meta);
        }
        inventory.setItem(CLOSE, close);
    }

    private boolean online(String name) {
        Player here = Bukkit.getPlayerExact(name);
        if (here != null) {
            return true;
        }
        return System.currentTimeMillis() - heard < 60_000L && network.contains(name.toLowerCase(Locale.ROOT));
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof Holder holder) || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        event.setCancelled(true);
        if (event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        int slot = event.getRawSlot();
        if (slot == CLOSE) {
            player.closeInventory();
            return;
        }
        Entry entry = holder.slots.get(slot);
        if (entry == null) {
            return;
        }
        UUID me = player.getUniqueId();
        if (entry.asking()) {
            if (event.getClick() == ClickType.RIGHT || event.getClick() == ClickType.SHIFT_RIGHT) {
                FriendBook.deny(me, entry.id());
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.4f, 0.8f);
            } else if (FriendBook.accept(me, player.getName(), entry.id())) {
                player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.5f, 1.6f);
            }
            fill(player, holder);
            ChromePage.retitle(player, ChromePage.Theme.AETHER, t(player, "Friends", "Freunde"));
            return;
        }
        if (holder.friend == null) {
            // Robb 2026-12-19: one click is no trip to their island any more, it opens a small card about the friend
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.4f, 1.2f);
            card(player, holder, entry);
            return;
        }
        Entry friend = holder.friend;
        switch (entry.action()) {
            case BACK -> {
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.4f, 0.9f);
                fill(player, holder);
                ChromePage.retitle(player, ChromePage.Theme.AETHER, t(player, "Friends", "Freunde"));
            }
            case VISIT -> {
                player.closeInventory();
                visit.accept(player, friend.name());
            }
            case PARTY -> {
                player.closeInventory();
                player.performCommand("party invite " + friend.name());
            }
            case MESSAGE -> {
                player.closeInventory();
                player.sendMessage(net.kyori.adventure.text.Component.text(
                                t(player, "Click to write to " + friend.name(), "Klick, um " + friend.name() + " zu schreiben"),
                                net.kyori.adventure.text.format.NamedTextColor.YELLOW)
                        .clickEvent(net.kyori.adventure.text.event.ClickEvent.suggestCommand("/msg " + friend.name() + " ")));
            }
            case REMOVE -> {
                if (!holder.removeArmed) {
                    holder.removeArmed = true;
                    player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.4f, 0.6f);
                    card(player, holder, friend);
                    return;
                }
                FriendBook.remove(me, friend.id());
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.4f, 0.7f);
                fill(player, holder);
                ChromePage.retitle(player, ChromePage.Theme.AETHER, t(player, "Friends", "Freunde"));
            }
            default -> {
            }
        }
    }

    /** The card about one friend: who and where, and what one can do (visit, party, write, remove). */
    private void card(Player player, Holder holder, Entry entry) {
        Inventory inventory = holder.inventory;
        boolean armed = holder.removeArmed && holder.friend != null && holder.friend.id().equals(entry.id());
        ItemStack pane = ChromePage.spacer();
        for (int i = 0; i < SIZE; i++) {
            inventory.setItem(i, pane.clone());
        }
        holder.slots.clear();
        holder.friend = entry;
        holder.removeArmed = armed;
        String where = Presence.where(entry.id());
        boolean online = !where.isEmpty() || online(entry.name());
        inventory.setItem(13, head(entry.id(), (online ? "§a" : "§7") + entry.name(),
                online ? t(player, "§aOnline", "§aOnline") + (where.isEmpty() ? "" : " §8· §7" + where)
                        : t(player, "§8Offline", "§8Offline")));
        put(holder, 29, named(Material.GRASS_BLOCK, "§e" + t(player, "Visit their island", "Ihre Insel besuchen"),
                t(player, "§7Takes you to " + entry.name() + "'s island,", "§7Bringt dich zur Insel von " + entry.name() + ","),
                t(player, "§7if they have one.", "§7wenn es eine gibt.")), Action.VISIT);
        if (online) {
            put(holder, 31, named(Material.CAKE, "§e" + t(player, "Invite to your party", "In deine Party einladen"),
                    t(player, "§7They get a line to accept.", "§7Sie bekommen eine Zeile zum Annehmen.")), Action.PARTY);
            put(holder, 33, named(Material.WRITABLE_BOOK, "§e" + t(player, "Write a message", "Nachricht schreiben"),
                    "§8/msg " + entry.name()), Action.MESSAGE);
        } else {
            inventory.setItem(31, named(Material.GRAY_DYE, "§8" + t(player, "Invite to your party", "In deine Party einladen"),
                    t(player, "§8Only while they are online.", "§8Nur wenn sie online sind.")));
            inventory.setItem(33, named(Material.GRAY_DYE, "§8" + t(player, "Write a message", "Nachricht schreiben"),
                    t(player, "§8Only while they are online.", "§8Nur wenn sie online sind.")));
        }
        put(holder, 40, named(armed ? Material.RED_DYE : Material.BARRIER,
                armed ? "§c" + t(player, "Click again to remove", "Nochmal klicken zum Entfernen")
                        : "§7" + t(player, "Remove friend", "Freund entfernen"),
                armed ? t(player, "§7" + entry.name() + " leaves your list.", "§7" + entry.name() + " verlässt deine Liste.")
                        : t(player, "§8Asks once more first.", "§8Fragt vorher noch einmal.")), Action.REMOVE);
        put(holder, 45, ChromePage.icon(named(Material.ARROW, "§7" + t(player, "Back", "Zurück")), ChromePage.BACK), Action.BACK);
        ItemStack close = new ItemStack(Material.BARRIER);
        ItemMeta meta = close.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§c" + t(player, "Close", "Schließen"));
            close.setItemMeta(meta);
        }
        inventory.setItem(CLOSE, close);
        ChromePage.retitle(player, ChromePage.Theme.AETHER, entry.name());
    }

    private static void put(Holder holder, int slot, ItemStack item, Action action) {
        holder.inventory.setItem(slot, item);
        holder.slots.put(slot, new Entry(holder.friend.id(), holder.friend.name(), false, action));
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof Holder) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> FriendBook.seen(player.getUniqueId(), player.getName()));
    }

    // ------------------------------------------------------------------ who is online in the network

    private void ask(Player via) {
        if (System.currentTimeMillis() - heard < NETWORK_MS) {
            return;
        }
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            out.writeUTF("PlayerList");
            out.writeUTF("ALL");
            via.sendPluginMessage(plugin, CHANNEL, bytes.toByteArray());
        } catch (IOException | RuntimeException ignored) {
            // no proxy: online means online here
        }
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (!CHANNEL.equals(channel)) {
            return;
        }
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(message))) {
            if (!"PlayerList".equals(in.readUTF()) || !"ALL".equals(in.readUTF())) {
                return;
            }
            Set<String> names = ConcurrentHashMap.newKeySet();
            for (String name : in.readUTF().split(", ")) {
                if (!name.isBlank()) {
                    names.add(name.trim().toLowerCase(Locale.ROOT));
                }
            }
            network = names;
            heard = System.currentTimeMillis();
            // a page that is open now shows the answer
            Bukkit.getScheduler().runTask(plugin, () -> {
                for (Player online : Bukkit.getOnlinePlayers()) {
                    if (online.getOpenInventory().getTopInventory().getHolder() instanceof Holder holder
                            && holder.friend == null) {
                        fill(online, holder);
                    }
                }
            });
        } catch (IOException | RuntimeException ignored) {
            // another plugin's message
        }
    }

    // ------------------------------------------------------------------ items

    private static ItemStack head(UUID id, String name, String... lore) {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        ItemMeta meta = item.getItemMeta();
        if (meta instanceof SkullMeta skull) {
            OfflinePlayer other = Bukkit.getOfflinePlayer(id);
            skull.setOwningPlayer(other);
            meta = skull;
        }
        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(List.of(lore));
            item.setItemMeta(meta);
        }
        return item;
    }

    private static ItemStack named(Material material, String name, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(new ArrayList<>(List.of(lore)));
            item.setItemMeta(meta);
        }
        return item;
    }

    private enum Action { NONE, BACK, VISIT, PARTY, MESSAGE, REMOVE }

    private record Entry(UUID id, String name, boolean asking, Action action) {
        Entry(UUID id, String name, boolean asking) {
            this(id, name, asking, Action.NONE);
        }
    }

    private static final class Holder implements InventoryHolder {
        Inventory inventory;
        final Map<Integer, Entry> slots = new HashMap<>();
        /** The friend whose card is open, null on the list. */
        Entry friend;
        boolean removeArmed;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
