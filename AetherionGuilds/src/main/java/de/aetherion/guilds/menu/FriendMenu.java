package de.aetherion.guilds.menu;

import de.aetherion.core.api.ChromePage;
import de.aetherion.guilds.model.Guild;
import de.aetherion.guilds.model.GuildRank;
import de.aetherion.guilds.service.FriendService;
import de.aetherion.guilds.service.GuildService;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class FriendMenu {

    public static final String TITLE = "§8Friends";
    public static final int BACK_SLOT = 45;
    public static final int CLOSE_SLOT = 49;

    private final FriendService friends;
    private final GuildService guilds;

    public FriendMenu(FriendService friends, GuildService guilds) {
        this.friends = friends;
        this.guilds = guilds;
    }

    public void open(Player player) {
        Inventory inventory = Bukkit.createInventory(new Holder(), 54, TITLE);
        ItemStack pane = ChromePage.spacer();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, pane.clone());
        }
        List<UUID> incoming = friends.incomingOf(player.getUniqueId());
        List<UUID> list = friends.friendsOf(player.getUniqueId());
        inventory.setItem(4, named(
                Material.PLAYER_HEAD,
                "§bFriends",
                "§7Click a friend for their card:",
                "§7visit, party, guild invite.",
                "§7Pending: §f" + incoming.size(),
                "§7Friends: §f" + list.size(),
                "",
                "§8/friend add <name>",
                "§8/friend visit <name>"
        ));
        int slot = 9;
        for (UUID id : incoming) {
            if (slot >= 18) {
                break;
            }
            inventory.setItem(slot++, head(id, true));
        }
        slot = 18;
        for (UUID id : list) {
            if (slot >= 45) {
                break;
            }
            inventory.setItem(slot++, head(id, false));
        }
        inventory.setItem(BACK_SLOT, named(Material.ARROW, "§eBack"));
        inventory.setItem(CLOSE_SLOT, named(Material.BARRIER, "§cClose"));
        ChromePage.open(player, inventory, ChromePage.Theme.AETHER);
    }

    public void handle(Player player, int slot, ItemStack clicked, boolean shift) {
        if (slot == CLOSE_SLOT) {
            player.closeInventory();
            return;
        }
        if (slot == BACK_SLOT) {
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof Holder h && h.friend != null) {
                open(player);
                return;
            }
            player.closeInventory();
            player.performCommand("guild");
            return;
        }
        UUID targetId = skullId(clicked);
        if (targetId == null) {
            return;
        }
        if (friends.incomingOf(player.getUniqueId()).contains(targetId)) {
            OfflinePlayer other = Bukkit.getOfflinePlayer(targetId);
            friends.accept(player, other.getName() == null ? targetId.toString() : other.getName());
            open(player);
            return;
        }
        OfflinePlayer other = Bukkit.getOfflinePlayer(targetId);
        String name = other.getName() == null ? targetId.toString() : other.getName();
        Player online = Bukkit.getPlayer(targetId);
        Holder holder = player.getOpenInventory().getTopInventory().getHolder() instanceof Holder h ? h : null;
        if (holder == null || holder.friend == null) {
            // Robb 2026-12-19: one click is no trip to their island any more; it opens a small card about the friend
            card(player, targetId);
            return;
        }
        String action = actionOf(clicked);
        if ("visit".equals(action)) {
            friends.visit(player, name);
            player.closeInventory();
            return;
        }
        if ("party".equals(action) && online != null) {
            player.closeInventory();
            player.performCommand("party invite " + name);
            return;
        }
        if ("remove".equals(action)) {
            if (!holder.removeArmed) {
                card(player, targetId);
                Holder again = (Holder) player.getOpenInventory().getTopInventory().getHolder();
                again.removeArmed = true;
                player.getOpenInventory().getTopInventory().setItem(40, act(named(Material.RED_DYE,
                        "§cClick again to remove", "§7" + name + " leaves your list."), targetId, "remove"));
                return;
            }
            friends.remove(player, name);
            open(player);
            return;
        }
        if (!"guild".equals(action) || online == null) {
            return;
        }
        Guild guild = guilds.byPlayer(player.getUniqueId());
        GuildRank rank = guild == null ? null : guild.rank(player.getUniqueId());
        if (guild == null || rank == null || !rank.canInvite()) {
            player.sendMessage("§cYour guild rank cannot invite.");
            return;
        }
        guilds.invite(player, online);
    }

    /** The card about one friend: who and where, and what one can do (visit, party, guild invite, remove). */
    public void card(Player player, UUID id) {
        OfflinePlayer other = Bukkit.getOfflinePlayer(id);
        String name = other.getName() == null ? id.toString().substring(0, 8) : other.getName();
        Player online = Bukkit.getPlayer(id);
        boolean isOnline = online != null && online.isOnline();
        Holder holder = new Holder();
        holder.friend = id;
        Inventory inventory = Bukkit.createInventory(holder, 54, "§8" + name);
        ItemStack pane = ChromePage.spacer();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, pane.clone());
        }
        ItemStack face = head(id, false);
        ItemMeta faceMeta = face.getItemMeta();
        if (faceMeta != null) {
            faceMeta.setLore(List.of(isOnline ? "§aOnline" : "§8Offline"));
            faceMeta.getPersistentDataContainer().remove(new org.bukkit.NamespacedKey("aetherionguilds", "friend"));
            face.setItemMeta(faceMeta);
        }
        inventory.setItem(13, face);
        inventory.setItem(29, act(named(Material.GRASS_BLOCK, "§eVisit their island", "§7Takes you to " + name + "'s island,",
                "§7if they have one."), id, "visit"));
        inventory.setItem(31, isOnline
                ? act(named(Material.CAKE, "§eInvite to your party", "§7They get a line to accept."), id, "party")
                : named(Material.GRAY_DYE, "§8Invite to your party", "§8Only while they are online."));
        inventory.setItem(33, isOnline
                ? act(named(Material.WHITE_BANNER, "§eInvite to your guild", "§7Needs a rank that can invite."), id, "guild")
                : named(Material.GRAY_DYE, "§8Invite to your guild", "§8Only while they are online."));
        inventory.setItem(40, act(named(Material.BARRIER, "§7Remove friend", "§8Asks once more first."), id, "remove"));
        inventory.setItem(BACK_SLOT, named(Material.ARROW, "§eBack"));
        inventory.setItem(CLOSE_SLOT, named(Material.BARRIER, "§cClose"));
        ChromePage.open(player, inventory, ChromePage.Theme.AETHER);
    }

    private ItemStack act(ItemStack item, UUID id, String action) {
        ItemStack out = tagged(item, id);
        ItemMeta meta = out.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(new org.bukkit.NamespacedKey("aetherionguilds", "friend_action"),
                    org.bukkit.persistence.PersistentDataType.STRING, action);
            out.setItemMeta(meta);
        }
        return out;
    }

    private static String actionOf(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        return item.getItemMeta().getPersistentDataContainer().get(
                new org.bukkit.NamespacedKey("aetherionguilds", "friend_action"),
                org.bukkit.persistence.PersistentDataType.STRING);
    }

    private ItemStack head(UUID id, boolean pending) {
        OfflinePlayer other = Bukkit.getOfflinePlayer(id);
        Player online = Bukkit.getPlayer(id);
        boolean isOnline = online != null && online.isOnline();
        String name = other.getName() == null ? id.toString().substring(0, 8) : other.getName();
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        ItemMeta meta = item.getItemMeta();
        if (meta instanceof SkullMeta skull) {
            skull.setOwningPlayer(other);
            meta = skull;
        }
        if (meta != null) {
            meta.setDisplayName((isOnline ? "§a" : "§7") + name);
            List<String> lore = new ArrayList<>();
            lore.add(pending ? "§ePending request" : (isOnline ? "§aOnline" : "§8Offline"));
            if (pending) {
                lore.add("§eClick to accept");
            } else {
                lore.add("§eClick for more");
            }
            meta.setLore(lore);
            item.setItemMeta(meta);
        }
        return tagged(item, id);
    }

    private ItemStack tagged(ItemStack item, UUID id) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(
                    new org.bukkit.NamespacedKey("aetherionguilds", "friend"),
                    org.bukkit.persistence.PersistentDataType.STRING,
                    id.toString()
            );
            item.setItemMeta(meta);
        }
        return item;
    }

    private UUID skullId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        String raw = item.getItemMeta().getPersistentDataContainer().get(
                new org.bukkit.NamespacedKey("aetherionguilds", "friend"),
                org.bukkit.persistence.PersistentDataType.STRING
        );
        if (raw == null) {
            return null;
        }
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private ItemStack named(Material material, String name, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            if (lore.length > 0) {
                meta.setLore(List.of(lore));
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    public static final class Holder implements InventoryHolder {
        /** The friend whose card is open, null on the list. */
        UUID friend;
        boolean removeArmed;

        @Override
        public Inventory getInventory() {
            return null;
        }
    }
}
