package de.aetherion.items.menu.dev;

import de.aetherion.items.AetherionItems;
import de.aetherion.items.economy.ShardService;
import de.aetherion.items.menu.dev.DevMenu.Page;
import de.aetherion.items.rank.RankBadgeService;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * DEV › Server and Danger pages that act on other players or on the server: ranks, shards, and the full player wipe.
 * Each picks a player from the online list first.
 */
final class DevAdminPages {

    private static final long WIPE_ARM_MILLIS = 8_000L;

    private static final String[] PROGRESSION = {
            "adventurer", "veteran", "champion", "legend", "mythwright", "aetherborn", "celestine",
            "sovereign", "ascendant", "empyrean", "eternal", "aetherion"
    };

    private final DevMenu menu;

    DevAdminPages(DevMenu menu) {
        this.menu = menu;
    }

    // ------------------------------------------------------------------ ranks

    void drawRanks(Inventory inventory, UUID target) {
        RankBadgeService ranks = ranks();
        if (target == null) {
            picker(inventory, "rank-player:", "§7Click to set their rank.");
            return;
        }
        OfflinePlayer selected = Bukkit.getOfflinePlayer(target);
        String current = ranks == null ? "default" : ranks.rankOf(target);
        RankBadgeService.Rank extra = ranks == null ? null : ranks.extraFor(target);
        inventory.setItem(1, head(selected, "§e" + nameOf(selected),
                "§7Now: " + (ranks == null ? "§7?" : ranks.rankByGroup(current).display()),
                extra == null ? "§8Click a rank below." : "§7Special: " + extra.display()));
        int[] slots = {10, 11, 12, 14, 15, 16, 19, 20, 21, 23, 24, 25};
        int i = 0;
        for (String group : PROGRESSION) {
            RankBadgeService.Rank rank = ranks == null ? null : ranks.rankByGroup(group);
            if (rank == null || i >= slots.length) {
                continue;
            }
            boolean active = rank.group().equalsIgnoreCase(current);
            inventory.setItem(slots[i++], DevItems.button(rankIcon(rank.group()),
                    (active ? "§a▶ " : "§f") + rank.display(), "rank-set:" + rank.group(),
                    active ? "§aOn now." : "§7Click to give it.",
                    "§7Stays until §fMatch the account level§7.", "§8LuckPerms group: " + rank.group()));
        }
        inventory.setItem(28, special(extra, "admin", "§6§lOwner", "§7Robb only. OP does not give it."));
        inventory.setItem(29, special(extra, "coowner", "§x§f§f§3§f§b§f§lCo-Owner", "§7Shuminite only."));
        inventory.setItem(30, homie(ranks, extra, "monkey", "§b§lMonkey", "§7Celestial dye, then the level tag.",
                "§7Content Kit: flight, NPC studio, resources,", "§7props, own shards. Not full admin."));
        inventory.setItem(31, homie(ranks, extra, "builder", "§a§lBuilder",
                "§7Own game mode (/gamemode) and the Content Kit:", "§7flight, resources, props. Not full DEV."));
        inventory.setItem(32, homie(ranks, extra, "citrus", "§e§lCitrus", "§7Citrus dye, then the level tag."));
        inventory.setItem(33, homie(ranks, extra, "beta", "§d§lBeta", "§7Rainbow dye, then the level tag."));
        inventory.setItem(34, special(extra, "mvpplusplus", "§6MVP§c++", "§7Gold and red, then the level tag."));
        inventory.setItem(39, DevItems.button(Material.EXPERIENCE_BOTTLE, "§eMatch the account level", "rank-sync",
                "§7Drops the DEV level-rank override.", "§7Special ranks stay: click them to remove."));
    }

    private ItemStack special(RankBadgeService.Rank extra, String group, String name, String line) {
        boolean on = extra != null && extra.group().equals(group);
        return DevItems.button(rankIcon(group), (on ? "§a▶ " : "") + name, "rank-set:" + group, line,
                "§7Stays on top of the level tag.", on ? "§eClick again to remove." : "§7Click to give it.");
    }

    /** Homie ranks: a live toggle when this build's rank service knows the group, a grey note otherwise. */
    private ItemStack homie(RankBadgeService ranks, RankBadgeService.Rank extra, String group, String name,
                            String... lore) {
        List<String> lines = new ArrayList<>(List.of(lore));
        if (ranks == null || !ranks.isExtra(group)) {
            lines.add("§8Needs the special-rank backend.");
            return DevItems.button(Material.GRAY_DYE, "§8" + org.bukkit.ChatColor.stripColor(name), "noop",
                    lines.toArray(String[]::new));
        }
        boolean on = extra != null && extra.group().equals(group);
        lines.add(on ? "§eClick again to remove." : "§7Click to give it.");
        return DevItems.button(rankIcon(group), (on ? "§a▶ " : "") + name, "rank-set:" + group,
                lines.toArray(String[]::new));
    }

    private void setRank(Player player, String group) {
        UUID target = menu.holderTarget(player);
        RankBadgeService ranks = ranks();
        if (target == null || ranks == null) {
            DevSay.tell(player, "§cPick a player first.");
            return;
        }
        String name = nameOf(Bukkit.getOfflinePlayer(target));
        if (DevRankBridge.isHomieExtra(group) && !ranks.isExtra(group)) {
            DevSay.tell(player, "§c" + group + " needs the special-rank backend (not in this build).");
        } else if (ranks.isExtra(group) && ranks.extraFor(target) != null
                && ranks.extraFor(target).group().equalsIgnoreCase(group)) {
            DevSay.tell(player, DevRankBridge.clearExtra(ranks, target, group)
                    ? "§eRemoved §f" + ranks.rankByGroup(group).display() + " §efrom §f" + name + "§e."
                    : "§eThis build cannot remove special ranks from the menu.");
        } else if (!ranks.setRank(target, group)) {
            DevSay.tell(player, "admin".equalsIgnoreCase(group) && !DevRankBridge.isRobb(target)
                    ? "§cOwner is Robb's rank. OP does not give it."
                    : "coowner".equalsIgnoreCase(group) ? "§cCo-Owner is Shuminite's rank only."
                    : "§cCould not set that rank.");
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.5f, 1f);
        } else {
            DevSay.tell(player, "§aRank set: §f" + name + " §7» " + ranks.rankByGroup(group).display());
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 1.3f);
        }
        menu.open(player, Page.RANKS, target);
    }

    private static Material rankIcon(String group) {
        return switch (group) {
            case "adventurer" -> Material.IRON_INGOT;
            case "veteran" -> Material.GOLD_INGOT;
            case "champion" -> Material.DIAMOND;
            case "legend" -> Material.NETHERITE_INGOT;
            case "mythwright" -> Material.AMETHYST_CLUSTER;
            case "aetherborn" -> Material.END_CRYSTAL;
            case "celestine" -> Material.PRISMARINE_CRYSTALS;
            case "sovereign" -> Material.GOLDEN_HELMET;
            case "ascendant" -> Material.HEART_OF_THE_SEA;
            case "empyrean" -> Material.BLAZE_POWDER;
            case "eternal" -> Material.ECHO_SHARD;
            case "aetherion" -> Material.DRAGON_EGG;
            case "mvpplusplus" -> Material.NETHER_STAR;
            case "admin" -> Material.BEACON;
            case "coowner" -> Material.PINK_DYE;
            case "monkey" -> Material.LIGHT_BLUE_DYE;
            case "citrus" -> Material.LIME_DYE;
            case "beta" -> Material.MAGENTA_DYE;
            case "builder" -> Material.BRICKS;
            default -> Material.GRAY_DYE;
        };
    }

    // ------------------------------------------------------------------ shards

    void drawShards(Inventory inventory, UUID target) {
        ShardService shards = shards();
        if (target == null) {
            picker(inventory, "shard-player:", "§7Click to give them shards.");
            return;
        }
        OfflinePlayer selected = Bukkit.getOfflinePlayer(target);
        long balance = shards == null ? 0L : shards.get(target);
        inventory.setItem(1, head(selected, "§b" + nameOf(selected), "§7Balance §b" + String.format("%,d", balance),
                "§8Click an amount below."));
        long[] amounts = {1L, 10L, 100L, 500L, 1_000L, 5_000L};
        for (int i = 0; i < amounts.length; i++) {
            inventory.setItem(18 + DevLook.COLUMNS[i], DevItems.button(Material.AMETHYST_SHARD, "§b+" + String.format("%,d", amounts[i]),
                    "shard-add:" + amounts[i], "§7Gives §b" + amounts[i] + " §7Aether Shards."));
        }
    }

    private void addShards(Player player, String raw) {
        UUID target = menu.holderTarget(player);
        ShardService shards = shards();
        if (target == null || shards == null) {
            DevSay.tell(player, "§cPick a player first.");
            return;
        }
        if (DevMenu.contentOnly(player) && !player.getUniqueId().equals(target)) {
            DevSay.tell(player, "§cThe Content Kit gives shards to yourself only.");
            return;
        }
        long amount;
        try {
            amount = Long.parseLong(raw);
        } catch (NumberFormatException exception) {
            amount = 0L;
        }
        if (amount <= 0L) {
            DevSay.tell(player, "§cThat is no amount.");
            return;
        }
        shards.add(target, amount);
        DevSay.tell(player, "§aGave §b" + amount + " §ashards to §f" + nameOf(Bukkit.getOfflinePlayer(target))
                + "§a. Balance §b" + shards.get(target));
        Player online = Bukkit.getPlayer(target);
        if (online != null && !online.equals(player)) {
            DevSay.tell(online, "§b+" + amount + " Aether Shards");
        }
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.4f);
        menu.open(player, Page.SHARDS, target);
    }

    // ------------------------------------------------------------------ player wipe

    void drawWipe(Inventory inventory, UUID target, long armedUntil) {
        if (target == null) {
            inventory.setItem(DevLook.INFO, DevItems.button(Material.LAVA_BUCKET, "§4Full player wipe", "noop",
                    "§7Pick an online player. Back to a new", "§7character: items, skills, coins, quests,",
                    "§7pets, isles, island, hub, Morningbell", "§7ticket and language. Online players are",
                    "§7kicked; their next §fPlay §7lands on Morningbell.", "", "§6Ranks are never touched.",
                    "§8Pick, look, arm, confirm."));
            picker(inventory, "wipe-player:", "§cClick to look at a wipe for this player.");
            return;
        }
        OfflinePlayer selected = Bukkit.getOfflinePlayer(target);
        boolean online = selected.isOnline();
        long left = armedUntil - System.currentTimeMillis();
        inventory.setItem(1, head(selected, "§c" + nameOf(selected),
                online ? "§aOnline §7(kicked after the wipe)" : "§7Offline (disk only)",
                "§7This cannot be undone.", "§6Special ranks stay."));
        inventory.setItem(20, DevItems.button(Material.LIME_CONCRETE, "§aKeep §7(cancel)", "wipe-cancel",
                "§7Back to the list. Nothing is touched."));
        RankBadgeService ranks = ranks();
        RankBadgeService.Rank extra = ranks == null ? null : ranks.extraFor(target);
        inventory.setItem(7, DevItems.button(Material.PAPER, "§fWhat goes", "noop",
                "§c✖ §7Inventory, ender chest, XP",
                "§c✖ §7Skills, trees, storage",
                "§c✖ §7Coins, shards, XP boosts",
                "§c✖ §7Progress, codex, recipes, blueprints",
                "§c✖ §7Quests, NPC memory, hub, pets, colosseum",
                "§c✖ §7Market listings, beta milestones",
                "§c✖ §7Isle profiles, private island (this server)",
                "§c✖ §7Character files on every backend,",
                "§7   ledger, Morningbell ticket, language",
                "",
                extra == null ? "§a✔ §7No special rank on file." : "§a✔ §7Kept: " + extra.display(),
                "§a✔ §7The level rank follows the XP reset."));
        if (left > 0) {
            inventory.setItem(24, DevItems.glow(DevItems.button(Material.RED_CONCRETE, "§4§lWIPE NOW §c(click again)",
                    "wipe-confirm", "§cArmed §7for §f" + Math.max(1, (left + 999) / 1000) + " s",
                    "§7Everything of §f" + nameOf(selected) + " §7goes.")));
        } else {
            inventory.setItem(24, DevItems.button(Material.RED_CONCRETE, "§cArm the wipe §8(step 1 of 2)",
                    "wipe-confirm", "§7Arms it for §f8 s§7; click again to fire.",
                    "§8Walk away and it disarms itself."));
        }
    }

    private void wipe(Player player) {
        UUID target = menu.holderTarget(player);
        if (target == null) {
            DevSay.tell(player, "§cPick a player first.");
            return;
        }
        // two steps: the first press only arms (8 s); the second, while armed, wipes
        DevMenu.Holder current = menu.currentHolder(player);
        if (current == null || current.armedUntil() < System.currentTimeMillis()) {
            player.playSound(player.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 0.9f, 0.6f);
            DevSay.tell(player, "§4ARMED §7· click §cWIPE NOW §7within §f8 s §7to wipe §f"
                    + nameOf(Bukkit.getOfflinePlayer(target)) + "§7.");
            menu.open(player, new DevMenu.Holder(Page.PLAYER_WIPE, target, 0, null, null,
                    System.currentTimeMillis() + WIPE_ARM_MILLIS));
            return;
        }
        player.closeInventory();
        AetherionItems plugin = AetherionItems.getInstance();
        if (plugin == null) {
            DevSay.tell(player, "§cAetherionItems is not loaded.");
            return;
        }
        PlayerWipeService.wipe(plugin, target, player);
        player.playSound(player.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 0.55f, 0.7f);
    }

    // ------------------------------------------------------------------ clicks

    boolean handle(Player player, String action, ClickType click) {
        if ((action.startsWith("rank-") || action.equals("rank-sync")) && !DevMenu.ownsRanks(player)) {
            DevSay.tell(player, "§cRanks are Robb's to give.");
            return true;
        }
        if (action.startsWith("rank-player:")) {
            menu.open(player, Page.RANKS, uuid(action.substring("rank-player:".length())));
            return true;
        }
        if (action.startsWith("rank-set:")) {
            setRank(player, action.substring("rank-set:".length()));
            return true;
        }
        if (action.equals("rank-sync")) {
            UUID target = menu.holderTarget(player);
            RankBadgeService ranks = ranks();
            if (target == null || ranks == null) {
                DevSay.tell(player, "§cPick a player first.");
                return true;
            }
            ranks.syncToLevel(target);
            DevSay.tell(player, "§aRank matches the account level: §f" + nameOf(Bukkit.getOfflinePlayer(target))
                    + " §7» " + ranks.rankByGroup(ranks.rankOf(target)).display());
            menu.open(player, Page.RANKS, target);
            return true;
        }
        if (action.startsWith("shard-player:")) {
            UUID picked = uuid(action.substring("shard-player:".length()));
            if (DevMenu.contentOnly(player) && !player.getUniqueId().equals(picked)) {
                DevSay.tell(player, "§cThe Content Kit gives shards to yourself only.");
                return true;
            }
            menu.open(player, Page.SHARDS, picked);
            return true;
        }
        if (action.startsWith("shard-add:")) {
            addShards(player, action.substring("shard-add:".length()));
            return true;
        }
        if (action.startsWith("wipe-player:")) {
            menu.open(player, Page.PLAYER_WIPE, uuid(action.substring("wipe-player:".length())));
            return true;
        }
        if (action.equals("wipe-confirm")) {
            wipe(player);
            return true;
        }
        if (action.equals("wipe-cancel")) {
            menu.open(player, Page.PLAYER_WIPE);
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ helpers

    /** Online players as heads in the shelf slots; a click acts with {@code prefix + uuid}. */
    private static void picker(Inventory inventory, String prefix, String hint) {
        int shown = 0;
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (shown >= DevLook.SHELF.length) {
                break;
            }
            inventory.setItem(DevLook.SHELF[shown++], DevItems.tag(head(online, "§e" + online.getName(), hint),
                    prefix + online.getUniqueId()));
        }
        if (shown == 0) {
            inventory.setItem(22, DevItems.button(Material.GRAY_DYE, "§7Nobody online", "noop"));
        }
    }

    private static ItemStack head(OfflinePlayer player, String name, String... lore) {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        ItemMeta meta = item.getItemMeta();
        if (meta instanceof SkullMeta skull) {
            skull.setOwningPlayer(player);
            skull.setDisplayName(name);
            if (lore.length > 0) {
                skull.setLore(List.of(lore));
            }
            item.setItemMeta(skull);
        }
        return item;
    }

    private static UUID uuid(String raw) {
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    static String nameOf(OfflinePlayer player) {
        if (player == null) {
            return "unknown";
        }
        String name = player.getName();
        return name == null || name.isBlank() ? player.getUniqueId().toString() : name;
    }

    private static RankBadgeService ranks() {
        AetherionItems plugin = AetherionItems.getInstance();
        return plugin == null ? null : plugin.ranks();
    }

    private static ShardService shards() {
        AetherionItems plugin = AetherionItems.getInstance();
        return plugin == null ? null : plugin.getShards();
    }
}
