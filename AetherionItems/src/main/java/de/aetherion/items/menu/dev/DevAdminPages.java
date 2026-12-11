package de.aetherion.items.menu.dev;

import de.aetherion.core.api.TestBotReport;
import de.aetherion.core.api.TestBotRoleView;
import de.aetherion.core.api.TestBotView;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * DEV › Server and Danger pages that act on other players or on the server: ranks, shards, the full player wipe and
 * the testbots. Each picks a player from the online list first.
 */
final class DevAdminPages {

    private static final long WIPE_ARM_MILLIS = 8_000L;
    private static final int TESTBOT_PER_PAGE = 4;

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

    // ------------------------------------------------------------------ testbots

    private static String[] roles() {
        de.aetherion.core.api.TestBotsAccess access = DevBridges.testBots();
        if (access != null) {
            List<String> ids = access.startableRoles();
            if (ids != null && !ids.isEmpty()) {
                return ids.toArray(String[]::new);
            }
        }
        return new String[]{"mine", "forage", "catch", "roam", "combat", "fish", "trade", "quest", "pad", "general"};
    }

    void drawTestbots(Inventory inventory, int pageIndex) {
        TestBotReport report = DevBridges.testBotsReport();
        if (report == null) {
            inventory.setItem(22, DevItems.button(Material.GRAY_DYE, "§7Testbots are not on this server", "noop",
                    "§8AetherionStressBots runs on mmo-r."));
            return;
        }
        String[] roles = roles();
        int pages = Math.max(1, (roles.length + TESTBOT_PER_PAGE - 1) / TESTBOT_PER_PAGE);
        int page = Math.max(0, Math.min(pages - 1, pageIndex));
        Map<String, TestBotRoleView> byId = new HashMap<>();
        for (TestBotRoleView role : report.roles()) {
            byId.put(role.id(), role);
        }
        for (int i = 0; i < TESTBOT_PER_PAGE; i++) {
            int roleIndex = page * TESTBOT_PER_PAGE + i;
            if (roleIndex >= roles.length) {
                break;
            }
            String id = roles[roleIndex];
            TestBotRoleView role = byId.get(id);
            int online = role == null ? 0 : role.online();
            int desired = role == null ? 0 : role.desired();
            int row = i * 9;
            inventory.setItem(row + 1, DevItems.button(roleIcon(id), roleLabel(id) + " §8· §f" + online,
                    "testbot:list:" + id,
                    "§7Online §f" + online + " §8/ §7wanted §f" + desired + " §8/ §7cap §f"
                            + (role == null ? 20 : role.cap()),
                    "§7Doing §f" + (role == null ? "offline" : role.activityHint()),
                    role != null && !role.lastError().isBlank() ? "§c" + role.lastError() : "§8No error.",
                    "", "§eClick §7for the bot list"));
            inventory.setItem(row + 2, DevItems.button(Material.PAPER, "§fWanted §e" + desired, "testbot:count:" + id,
                    "§eClick §a+1   §eRight-click §c-1", "§eShift §7for five. Then Start."));
            inventory.setItem(row + 3, DevItems.button(Material.LIME_DYE, "§aStart " + id, "testbot:start:" + id,
                    "§7Spawns §f" + Math.max(1, desired) + " §7" + id + " bots."));
            inventory.setItem(row + 5, DevItems.button(Material.RED_DYE, "§cStop " + id, "testbot:stop:" + id,
                    "§7This role quits."));
        }
        inventory.setItem(7, DevItems.button(Material.CLOCK, "§bRunner", "testbot:refresh",
                "§7Enabled " + (report.enabled() ? "§ayes" : "§cno") + " §8· §7runner "
                        + (report.runnerReachable() ? "§aup" : "§cdown"),
                "§8" + report.runnerDetail(),
                "§7TPS §f" + (report.tps() < 0 ? "n/a" : String.format("%.1f", report.tps()))
                        + " §8· §7online §f" + report.onlineTotal() + "§7/§f" + report.maxTotal(),
                "", "§eClick §7to refresh"));
        inventory.setItem(16, DevItems.button(Material.BARRIER, "§cStop every bot", "testbot:stopall",
                "§7Every bot this runner owns. Asks first."));
        inventory.setItem(25, DevItems.button(Material.WRITTEN_BOOK, "§eBot report", "testbot:report",
                "§7/botreport: the full report as a book."));
        menu.pager(inventory, Page.TESTBOTS, page, pages);
    }

    void drawTestbotList(Inventory inventory, int index) {
        String[] roles = roles();
        String role = roles[Math.max(0, Math.min(roles.length - 1, index))];
        TestBotReport report = DevBridges.testBotsReport();
        int shown = 0;
        if (report != null) {
            for (TestBotView bot : report.bots()) {
                if (!role.equalsIgnoreCase(bot.role()) || shown >= DevLook.SHELF.length) {
                    continue;
                }
                double health = DevRankBridge.botNumber(bot, "health");
                String profile = DevRankBridge.botText(bot, "profile");
                inventory.setItem(DevLook.SHELF[shown++], DevItems.button(Material.PLAYER_HEAD, "§e" + bot.displayName(),
                        "testbot:view:" + bot.name(),
                        "§8" + bot.name(),
                        "§7" + bot.world() + String.format(" %.0f %.0f %.0f", bot.x(), bot.y(), bot.z()),
                        health < 0 ? "§8hp n/a" : "§7hp §f" + String.format("%.0f", health),
                        "§7Doing §f" + bot.activity() + (profile.isBlank() ? "" : " §8· §b" + profile),
                        "§7Deaths §f" + bot.deaths(),
                        "", "§eClick §7for a short report"));
            }
        }
        if (shown == 0) {
            inventory.setItem(22, DevItems.button(Material.GRAY_DYE, "§7No " + role + " bot online", "page:TESTBOTS",
                    "§7Start this role on the overview."));
        }
    }

    private void testbots(Player player, String spec, ClickType click) {
        int pageIndex = menu.holderIndex(player);
        if (spec.equals("refresh")) {
            menu.open(player, Page.TESTBOTS, null, pageIndex);
        } else if (spec.equals("stopall")) {
            runIo(player, DevBridges::testBotsStopAll);
        } else if (spec.equals("report")) {
            player.closeInventory();
            player.performCommand("botreport");
        } else if (spec.startsWith("start:")) {
            String role = spec.substring("start:".length());
            int count = Math.max(1, DevBridges.testBots() == null ? 1 : DevBridges.testBots().desired(role));
            runIo(player, () -> DevBridges.testBotsStart(role, count));
        } else if (spec.startsWith("stop:")) {
            String role = spec.substring("stop:".length());
            runIo(player, () -> DevBridges.testBotsStop(role));
        } else if (spec.startsWith("count:")) {
            String role = spec.substring("count:".length());
            int delta = (click.isShiftClick() ? 5 : 1) * (click.isRightClick() ? -1 : 1);
            DevBridges.testBotsAdjust(role, delta);
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.4f);
            menu.open(player, Page.TESTBOTS, null, pageIndex);
        } else if (spec.startsWith("list:")) {
            String role = spec.substring("list:".length());
            String[] roles = roles();
            int index = 0;
            for (int i = 0; i < roles.length; i++) {
                if (roles[i].equalsIgnoreCase(role)) {
                    index = i;
                }
            }
            menu.open(player, Page.TESTBOTS_LIST, null, index);
        } else if (spec.startsWith("view:")) {
            TestBotView bot = DevBridges.testBot(spec.substring("view:".length()));
            if (bot == null) {
                DevSay.tell(player, "§cThat bot is not online.");
                return;
            }
            String state = DevRankBridge.botText(bot, "state");
            String target = DevRankBridge.botText(bot, "target");
            DevSay.tell(player, "§6" + bot.displayName() + " §8· §e" + bot.role() + "\n"
                    + "§7" + bot.activity() + (state.isBlank() ? "" : " §8· §7" + state)
                    + (target.isBlank() ? "" : " §8· §7target §f" + target) + "\n"
                    + "§7last §f" + (bot.lastAction().isBlank() ? "-" : bot.lastAction()) + "\n"
                    + (bot.lastError().isBlank() ? "§8no error" : "§cerror §f" + bot.lastError()));
        }
    }

    /** Runner calls leave the main thread; the answer comes back as a note and the page redraws. */
    private void runIo(Player player, Supplier<String> work) {
        int pageIndex = menu.holderIndex(player);
        AetherionItems plugin = AetherionItems.getInstance();
        if (plugin == null) {
            DevSay.tell(player, work.get());
            return;
        }
        DevSay.tell(player, "§7Asking the testbot runner...");
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            String message = work.get();
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline()) {
                    DevSay.tell(player, message);
                    menu.open(player, Page.TESTBOTS, null, pageIndex);
                }
            });
        });
    }

    private static Material roleIcon(String role) {
        return switch (role) {
            case "mine" -> Material.IRON_PICKAXE;
            case "forage" -> Material.IRON_AXE;
            case "catch" -> Material.SNOWBALL;
            case "combat" -> Material.IRON_SWORD;
            case "fish" -> Material.FISHING_ROD;
            case "trade" -> Material.GOLD_INGOT;
            case "quest" -> Material.WRITABLE_BOOK;
            case "pad" -> Material.SLIME_BLOCK;
            case "general" -> Material.COMPASS;
            default -> Material.LEATHER_BOOTS;
        };
    }

    private static String roleLabel(String role) {
        return switch (role) {
            case "mine" -> "§bMine";
            case "forage" -> "§2Forage";
            case "catch" -> "§dCatch";
            case "roam" -> "§eRoam";
            case "combat" -> "§cCombat";
            case "fish" -> "§3Fish";
            case "trade" -> "§6Trade";
            case "quest" -> "§dQuest";
            case "pad" -> "§aPad";
            case "general" -> "§fGeneral";
            default -> "§f" + role;
        };
    }

    // ------------------------------------------------------------------ clicks

    boolean handle(Player player, String action, ClickType click) {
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
        if (action.startsWith("testbot:")) {
            testbots(player, action.substring("testbot:".length()), click);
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
