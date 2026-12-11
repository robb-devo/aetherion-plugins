package de.aetherion.items.menu.dev;

import de.aetherion.core.AetherionCore;
import de.aetherion.items.menu.dev.DevMenu.Page;
import de.aetherion.items.menu.dev.DevTheme.Cat;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The index pages: the dashboard, the category hubs, and the four pages that belong to the menu itself (search, kits,
 * status, confirm). A hub is a list of journal lines, an icon and its name ({@link DevLook#line}); every line opens a
 * page or runs one tool, and every thing has exactly one home.
 */
final class DevHubs {

    /** Search: "give every result" only up to this many gives (a broad word would empty the whole catalogue). */
    static final int SEARCH_BATCH_LIMIT = 36;

    /** Plugins the DEV menu reaches into, and what for (Server › Status). */
    private static final String[][] PLUGINS = {
            {"AetherionCore", "Services for every page"},
            {"BossEngine", "Bosses, boss items, arena spawns"},
            {"SamuraiBoss", "Sakuragi Jinsai"},
            {"AetherionHub", "Camps, spawn anchors, Origin Isle"},
            {"AetherionQuests", "Quests, NPC anchors, NPC studio"},
            {"AetherionTutorial", "Morningbell"},
            {"AetherMobs", "Pets, spheres, treats"},
            {"AetherionDungeons", "Dungeon runs"},
            {"AetherionMining", "Mining Isle, Lullveins"},
            {"AetherionFarming", "Farm Isle, farm kit"},
            {"AetherionFishing", "Fishing Isle"},
            {"AetherionForaging", "Forage Isle, isle weather"},
            {"AetherionStressBots", "Testbots"},
            {"FancyNpcs", "NPC bodies"},
            {"LuckPerms", "Rank groups"},
    };

    private DevHubs() {
    }

    // ------------------------------------------------------------------ the hubs as data

    /** One journal line of an index page: line 0..4 left, 5..9 right; {@code action} what a click does. */
    record Line(int line, Cat cat, Material icon, String label, String action, List<String> lore) {
    }

    private static Line line(int line, Cat cat, Material icon, String label, String action, String... lore) {
        return new Line(line, cat, icon, label, action, List.of(lore));
    }

    /** The pages {@link #index} draws (plus the dashboard). */
    static final List<Page> HUBS = List.of(Page.ROOT, Page.CAT_ITEMS, Page.WEAPONS, Page.ARMOUR, Page.SKILL_GEAR,
            Page.CAT_PLAYER, Page.CAT_BOSSES, Page.CAT_WORLD, Page.BUILDER, Page.NPCS, Page.CAT_SERVER,
            Page.CAT_DANGER, Page.CONTENT_KIT);

    /** What an index page lists. Plain data (no Bukkit call), so a test can read every hub. */
    static List<Line> lines(Page page) {
        return switch (page) {
            case ROOT -> List.of(
                    line(0, Cat.ITEMS, Cat.ITEMS.icon, Cat.ITEMS.label, "page:CAT_ITEMS", "§7" + Cat.ITEMS.tagline + "."),
                    line(1, Cat.PLAYER, Cat.PLAYER.icon, Cat.PLAYER.label, "page:CAT_PLAYER",
                            "§7" + Cat.PLAYER.tagline + "."),
                    line(2, Cat.BOSSES, Cat.BOSSES.icon, Cat.BOSSES.label, "page:CAT_BOSSES",
                            "§7" + Cat.BOSSES.tagline + "."),
                    line(3, Cat.WORLD, Cat.WORLD.icon, Cat.WORLD.label, "page:CAT_WORLD", "§7" + Cat.WORLD.tagline + "."),
                    line(4, Cat.SERVER, Cat.SERVER.icon, Cat.SERVER.label, "page:CAT_SERVER",
                            "§7" + Cat.SERVER.tagline + "."),
                    // right page: the five pages used most, one click away (they still live in their category)
                    line(5, Cat.PLAYER, Material.EXPERIENCE_BOTTLE, "Skills", "page:SKILLS",
                            "§7Set any skill's level, all six at once."),
                    line(6, Cat.BOSSES, Material.DRAGON_HEAD, "All bosses", "page:BOSSES",
                            "§7Every boss on one page: spawn, key,", "§7drops, travel to its home."),
                    line(7, Cat.WORLD, Material.ENDER_PEARL, "Teleports", "page:TELEPORTS",
                            "§7Servers, camps and the Exile's sites."),
                    line(8, Cat.BOSSES, Material.TARGET, "Test arena", "page:TEST_ARENA",
                            "§7The flat arena for boss and gear tests."),
                    line(9, Cat.ITEMS, Material.CHEST, "Kits", "page:KITS",
                            "§7Whole loadouts in one click."));
            case CAT_ITEMS -> List.of(
                    line(0, Cat.ITEMS, Material.NETHERITE_SWORD, "Weapons", "page:WEAPONS",
                            "§7Starter, bows, swords, boss drops,", "§7movement gear and prototypes."),
                    line(1, Cat.ITEMS, Material.NETHERITE_CHESTPLATE, "Armour", "page:ARMOUR",
                            "§7Combat sets, boss sets, crafted gear."),
                    line(2, Cat.ITEMS, Material.GOLDEN_CHESTPLATE, "Skill gear", "page:SKILL_GEAR",
                            "§7Mining, farming, foraging, fishing", "§7and catcher sets, tier by tier."),
                    line(3, Cat.ITEMS, Material.DIAMOND_PICKAXE, "Tools", "page:TOOLS",
                            "§7Pickaxes, hoes, axes, rods, gaffs,", "§7storage and sacks."),
                    line(4, Cat.ITEMS, Material.EMERALD, "Boosters", "page:BOOSTERS",
                            "§7Every booster, and the Booster Lab."),
                    line(5, Cat.ITEMS, Material.MAGMA_CREAM, "Charms", "page:CHARMS", "§7Every charm in every tier."),
                    line(6, Cat.ITEMS, Material.RAW_GOLD, "Resources", "page:RESOURCES",
                            "§7Materials, compressed and isle finds."),
                    line(7, Cat.ITEMS, Material.POTION, "Boss keys", "page:KEYS",
                            "§7Boss spirits, Exile vials, Summons,", "§7echoes and boss items."),
                    line(8, Cat.ITEMS, Material.FILLED_MAP, "Blueprints", "page:BLUEPRINTS",
                            "§7Blueprint stones and the finished tools."),
                    line(9, Cat.ITEMS, Material.WRITTEN_BOOK, "Lore", "page:LORE", "§7Every story page and letter."));
            case WEAPONS -> List.of(
                    line(0, Cat.ITEMS, Material.WOODEN_SWORD, "Starter", "page:WEAPONS_STARTER",
                            "§7The first weapons: blades, rods, staffs."),
                    line(1, Cat.ITEMS, Material.BOW, "Ranged", "page:WEAPONS_BOWS", "§7Every bow, and the Lullbreaker."),
                    line(2, Cat.ITEMS, Material.IRON_SWORD, "Swords", "page:WEAPONS_SWORDS",
                            "§7Progression swords and combat swords I to V."),
                    line(3, Cat.ITEMS, Material.NETHERITE_AXE, "Mainland", "page:WEAPONS_BORDERLANDS",
                            "§7Drops of the mmo-r bosses, Borderlands", "§7and colosseum, Ashen Katana included."),
                    line(4, Cat.ITEMS, Material.NETHER_STAR, "Exile", "page:WEAPONS_EXILE",
                            "§7Drops of the Exile's bosses and Aetherion."),
                    line(5, Cat.ITEMS, Material.HEART_OF_THE_SEA, "Dungeon", "page:WEAPONS_DUNGEON",
                            "§7Relic weapons, cores, schematics."),
                    line(6, Cat.ITEMS, Material.FISHING_ROD, "Movement", "page:WEAPONS_TRAVERSAL",
                            "§7Grappling hook, portal gun, spools."),
                    line(7, Cat.ITEMS, Material.NETHERITE_CHESTPLATE, "Prototypes", "page:TEST_GEAR",
                            "§7Test-arena prototypes and Terminus."));
            case ARMOUR -> List.of(
                    line(0, Cat.ITEMS, Material.IRON_CHESTPLATE, "Combat sets", "page:COMBAT",
                            "§7Simple and Combat I to V, each with its sword."),
                    line(1, Cat.ITEMS, Material.NETHERITE_HELMET, "Boss sets", "page:SETS",
                            "§7Boss and monster sets with their weapons."),
                    line(2, Cat.ITEMS, Material.SMITHING_TABLE, "Crafted", "page:CRAFTED",
                            "§7The six progression pieces."));
            case SKILL_GEAR -> List.of(
                    line(0, Cat.ITEMS, Material.IRON_PICKAXE, "Mining", "page:MINING",
                            "§7Mining sets I to V with their pickaxes."),
                    line(1, Cat.ITEMS, Material.IRON_HOE, "Farming", "page:FARMING",
                            "§7Farming sets I to V with their hoes."),
                    line(2, Cat.ITEMS, Material.IRON_AXE, "Foraging", "page:FORAGING",
                            "§7Foraging sets I to V with their axes."),
                    line(3, Cat.ITEMS, Material.FISHING_ROD, "Fishing", "page:FISHING",
                            "§7Fishing sets I to V with their rods,", "§7and Tideglass."),
                    line(4, Cat.ITEMS, Material.LEAD, "Catcher", "page:CATCHER",
                            "§7Catcher sets I to III with their gaffs."));
            case CAT_PLAYER -> List.of(
                    line(0, Cat.PLAYER, Material.EXPERIENCE_BOTTLE, "Skills", "page:SKILLS",
                            "§7Your level in every skill, step by step", "§7or straight to a milestone."),
                    line(1, Cat.PLAYER, Material.WRITABLE_BOOK, "Quests", "page:QUESTS",
                            "§7Your quests: finish or reset one."),
                    line(2, Cat.PLAYER, Material.KNOWLEDGE_BOOK, "Unlocks", "page:UNLOCKS",
                            "§7Recipes, blueprints, camps, journal."),
                    line(3, Cat.PLAYER, Material.BONE, "Pets", "page:PETS", "§7Every pet, spheres, treats, Aetherlex."),
                    line(4, Cat.PLAYER, Material.AMETHYST_SHARD, "Shards", "page:SHARDS", "§7Give anyone online shards."),
                    line(5, Cat.PLAYER, Material.FEATHER, "Flight", "flight-toggle", "§7Flight on or off for you."));
            case CAT_BOSSES -> List.of(
                    line(0, Cat.BOSSES, Material.DRAGON_HEAD, "All bosses", "page:BOSSES",
                            "§7All eighteen bosses as cards: spawn one", "§7in the arena or here, its key, its drops,",
                            "§7travel to its home."),
                    line(1, Cat.BOSSES, Material.TARGET, "Test arena", "page:TEST_ARENA",
                            "§7Go in, rebuild the pad, test mobs, clear."),
                    line(2, Cat.BOSSES, Material.MOSSY_STONE_BRICKS, "Dungeons", "page:DUNGEONS",
                            "§7Start any floor, or only its boss."),
                    line(3, Cat.BOSSES, Material.ZOMBIE_HEAD, "Monsters", "cmd:monsters show all",
                            "§7Calls up every monster body in front", "§7of you, to look at them.",
                            "", "§8/monsters for the status, /monsters off"));
            case CAT_WORLD -> List.of(
                    line(0, Cat.WORLD, Material.BELL, "Morningbell", "page:MORNINGBELL",
                            "§7The tutorial: steps, skip, done, reset."),
                    line(1, Cat.WORLD, Material.DIAMOND_PICKAXE, "Mining Isle", "page:MINE_ISLE",
                            "§7The isle, its cast, events, progress,", "§7and the Lullveins."),
                    line(2, Cat.WORLD, Material.WHEAT, "Farm Isle", "page:FARM_ISLE",
                            "§7The isle, its cast, props, events, progress."),
                    line(3, Cat.WORLD, Material.COD, "Fishing Isle", "page:FISH_ISLE",
                            "§7The isle, its cast, events, progress."),
                    line(4, Cat.WORLD, Material.OAK_SAPLING, "Forage Isle", "cmd:grove dev",
                            "§7Opens the Forage Isle's own dev page.", "§8Only where the Forage Isle runs."),
                    line(5, Cat.WORLD, Material.END_STONE, "Origin Isle", "cmd:origin dev",
                            "§7Opens Origin's own dev page.", "§8Only where Origin runs."),
                    line(6, Cat.WORLD, Material.ENDER_PEARL, "Teleports", "page:TELEPORTS",
                            "§7Hop servers, camps, the Exile's sites."),
                    line(7, Cat.WORLD, Material.LIGHTNING_ROD, "Weather", "page:ISLE_WEATHER",
                            "§7Force the isle weather here."),
                    line(8, Cat.WORLD, Material.BRICKS, "Builder", "page:BUILDER",
                            "§7Anchors, areas, habitats, props,", "§7place names."));
            case BUILDER -> List.of(
                    line(0, Cat.WORLD, Material.ARMOR_STAND, "NPCs", "page:NPCS",
                            "§7Anchors for every NPC, the NPC studio."),
                    line(1, Cat.WORLD, Material.RED_BED, "Spawns", "page:SPAWN_MARKERS",
                            "§7Camp and spawn anchors."),
                    line(2, Cat.WORLD, Material.GRASS_BLOCK, "Areas", "page:AREAS",
                            "§7Animal and mob zones, areas, maps,", "§7holograms, banners."),
                    line(3, Cat.WORLD, Material.TURTLE_EGG, "Pet habitats", "page:PET_HABITATS",
                            "§7Where each pet lives in the wild."),
                    line(4, Cat.WORLD, Material.LANTERN, "Props", "page:AMBIENT", "§7Scarecrow, hay wagon, ambient props."),
                    line(5, Cat.WORLD, Material.WITHER_SKELETON_SKULL, "Boss lairs", "page:BOSS_ANCHORS",
                            "§7Anchors that mark where a boss lives."),
                    line(6, Cat.WORLD, Material.NAME_TAG, "Places", "cmd:place list",
                            "§7The drawn place names here.", "§8Draw new ones with /place (help lists the steps)."));
            case NPCS -> List.of(
                    line(0, Cat.WORLD, Material.VILLAGER_SPAWN_EGG, "Starter", "page:NPCS_STARTER",
                            "§7Hub and Morningbell NPCs."),
                    line(1, Cat.WORLD, Material.WITHER_SKELETON_SKULL, "Boss givers", "page:NPCS_BOSSES",
                            "§7NPCs that hand out boss quests."),
                    line(2, Cat.WORLD, Material.PLAYER_HEAD, "World", "page:NPCS_WORLD", "§7Every other NPC in the world."),
                    line(3, Cat.WORLD, Material.CHEST, "Services", "page:NPCS_SERVICES",
                            "§7Merchant, chests, NPC remover."),
                    line(5, Cat.WORLD, Material.WRITABLE_BOOK, "NPC studio", "open:aethernpc",
                            "§7Skins, lines and looks: /aethernpc."));
            case CAT_SERVER -> List.of(
                    line(0, Cat.SERVER, Material.COMPARATOR, "Status", "page:STATUS",
                            "§7Plugins, TPS, the search index."),
                    line(1, Cat.SERVER, Material.NAME_TAG, "Ranks", "page:RANKS", "§7Give anyone a rank."),
                    line(2, Cat.SERVER, Material.OBSERVER, "Testbots", "page:TESTBOTS",
                            "§7Start and stop QA and stress bots."),
                    line(3, Cat.SERVER, Material.PAINTING, "HUD samples", "cmd:aehud demo boss event progress detail hint",
                            "§7Shows every HUD element on your screen.", "§8/aehud clear takes them off."),
                    line(5, Cat.KIT, Material.JUNGLE_SAPLING, "Content kit", "page:CONTENT_KIT",
                            "§7What Monkey and Homie see."),
                    line(6, Cat.DANGER, Material.TNT, "Danger", "page:CAT_DANGER", "§7Wipes and resets. Each asks first."));
            case CAT_DANGER -> List.of(
                    line(0, Cat.DANGER, Material.WITHER_ROSE, "Player wipe", "page:PLAYER_WIPE",
                            "§7Wipe any player: everything but the rank."),
                    danger(1, Material.EXPERIENCE_BOTTLE, "My skills", "skills:wipe"),
                    danger(2, Material.BELL, "My tutorial", "tutorial:reset"),
                    danger(3, Material.WRITABLE_BOOK, "My quests", "quests:reset-all"),
                    danger(4, Material.GRASS_BLOCK, "My island", "island:wipe"));
            case CONTENT_KIT -> List.of(
                    line(0, Cat.KIT, Material.RAW_GOLD, "Resources", "page:RESOURCES", "§7Materials for building and tests."),
                    line(1, Cat.KIT, Material.AMETHYST_SHARD, "Shards", "page:SHARDS", "§7Give shards."),
                    line(2, Cat.KIT, Material.LANTERN, "Props", "page:AMBIENT", "§7Scarecrow, hay wagon, ambient props."),
                    line(5, Cat.KIT, Material.WRITABLE_BOOK, "NPC studio", "open:aethernpc",
                            "§7Skins, lines and looks: /aethernpc."),
                    line(6, Cat.KIT, Material.FEATHER, "Flight", "flight-toggle", "§7Flight on or off for you."));
            default -> List.of();
        };
    }

    private static Line danger(int line, Material icon, String label, String action) {
        List<String> lore = new ArrayList<>(confirmDetails(action));
        lore.add("§8Asks first.");
        return new Line(line, Cat.DANGER, icon, label, action, lore);
    }

    /** Draws one line: the icon, its name written beside it, the slots over the name answering like the icon. */
    private static void draw(Inventory inventory, DevLook.Sheet sheet, Line line, List<String> live) {
        List<String> lore = new ArrayList<>(line.lore());
        lore.addAll(live);
        if (line.action().startsWith("page:")) {
            lore.add("");
            lore.add("§8▸ §7Click to open");
        }
        DevLook.line(inventory, sheet, line.line(), line.label(), DevItems.button(line.icon(),
                line.cat().accent + line.label(), line.action(), lore.toArray(String[]::new)));
    }

    private static boolean online(String plugin) {
        Plugin found = Bukkit.getPluginManager().getPlugin(plugin);
        return found != null && found.isEnabled();
    }

    private static List<String> offlinePlugins() {
        List<String> offline = new ArrayList<>();
        for (String[] plugin : PLUGINS) {
            if (!online(plugin[0])) {
                offline.add(plugin[0]);
            }
        }
        return offline;
    }

    private static String tps() {
        double tps = Math.min(20.0, Bukkit.getTPS()[0]);
        String colour = tps >= 19.0 ? "§a" : tps >= 16.0 ? "§e" : "§c";
        return colour + String.format(Locale.ROOT, "%.1f", tps);
    }

    private static String here() {
        try {
            AetherionCore core = AetherionCore.get();
            return core == null || core.router() == null ? "" : core.router().here();
        } catch (RuntimeException | LinkageError error) {
            return "";
        }
    }

    // ------------------------------------------------------------------ dashboard and hubs

    /** Left page: the five categories. Right page: the five pages used most. Row 5: the player's own pins. */
    static void dashboard(DevMenu menu, Inventory inventory, DevLook.Sheet sheet, Player player) {
        for (Line line : lines(Page.ROOT)) {
            draw(inventory, sheet, line, line.action().equals("page:CAT_SERVER") ? serverLore() : List.of());
        }
        List<String> pins = DevPrefs.favorites(player);
        DevIndex.ensureIcons(menu, player, pins);
        for (int i = 0; i < DevLook.PINS.length; i++) {
            int slot = DevLook.PINS[i];
            if (i >= pins.size()) {
                if (i == 0) {
                    inventory.setItem(slot, DevItems.button(Material.LIGHT_GRAY_DYE, "§7No pins yet", "noop",
                            "§7Press §eF §7over anything in the menu", "§7to pin it here. Six pins."));
                }
                continue;
            }
            String action = pins.get(i);
            ItemStack icon = DevIndex.icon(action);
            if (icon == null) {
                icon = DevItems.stub(Material.GRAY_DYE, "§7" + action, action,
                        "§8Not drawn yet this run: open its page", "§8once, or rebuild the search index.");
            }
            inventory.setItem(slot, DevItems.decorate(icon, "pin", List.of("", "§e★ Pinned §8· §7F to unpin")));
        }
    }

    static void index(DevMenu menu, Inventory inventory, DevLook.Sheet sheet, Page page, Player player) {
        for (Line line : lines(page)) {
            draw(inventory, sheet, line, line.action().equals("page:STATUS") ? serverLore() : List.of());
        }
    }

    /** Live lines for the Server entries: where this is, TPS, who is online, which plugins are missing. */
    private static List<String> serverLore() {
        List<String> offline = offlinePlugins();
        String server = here();
        return List.of("",
                "§7Here: §f" + (server.isBlank() ? "this server" : server)
                        + " §8· §7TPS " + tps() + " §8· §7online §f" + Bukkit.getOnlinePlayers().size(),
                offline.isEmpty() ? "§7Plugins: §aall online" : "§7Offline here: §c" + String.join("§8, §c", offline));
    }

    // ------------------------------------------------------------------ kits

    static void kits(DevMenu menu, Inventory inventory, DevLook.Sheet sheet) {
        List<ItemStack> tiles = new ArrayList<>();
        for (DevShelves.Kit kit : menu.shelves.kits()) {
            tiles.add(DevItems.button(kit.icon(), kit.name(), "kit:" + kit.id(),
                    "§7" + kit.blurb(), "", "§e▸ Click §7for the whole kit", "§8What does not fit lands in your stash."));
        }
        menu.drawShelf(inventory, sheet, Page.KITS, 0, tiles);
    }

    // ------------------------------------------------------------------ search

    static void search(DevMenu menu, Inventory inventory, DevLook.Sheet sheet, Player player, DevMenu.Holder spec) {
        String query = spec.query() == null ? "" : spec.query();
        List<DevIndex.Entry> results = DevIndex.search(menu, player, query);
        int[] slots = DevLook.SHELF;
        int pages = Math.max(1, (results.size() + slots.length - 1) / slots.length);
        int index = Math.min(Math.max(0, spec.index()), pages - 1);
        int start = index * slots.length;
        int end = Math.min(results.size(), start + slots.length);
        for (int i = start; i < end; i++) {
            DevIndex.Entry entry = results.get(i);
            inventory.setItem(slots[i - start], DevItems.decorate(entry.icon(), "search", List.of(
                    "",
                    "§8" + entry.path(),
                    entry.page() ? "§e▸ Click to open §8· §7F to pin" : "§e▸ Click to use §8· §7F to pin")));
        }
        sheet.pockets = true;
        if (results.isEmpty()) {
            inventory.setItem(22, DevItems.button(Material.BARRIER, "§cNothing for \"" + query + "\"", "search",
                    "§7Try a shorter word, or one of:",
                    "§fkatana §8· §fdawnbearer §8· §fanchor §8· §fvial",
                    "§fweather §8· §fsphere §8· §fterminus §8· §fwipe",
                    "",
                    "§e▸ Click to search again"));
            sheet.pockets = false;
        }
        menu.pager(inventory, Page.SEARCH, index, pages);
        int gives = 0;
        for (DevIndex.Entry entry : results) {
            if (DevMenu.isBatchGive(entry.action())) {
                gives++;
            }
        }
        if (gives > 1 && gives <= SEARCH_BATCH_LIMIT) {
            inventory.setItem(DevLook.GIVE_ALL, DevItems.button(Material.HOPPER, "§aGive every result", "give-page",
                    "§f" + gives + " §7things in one click.", "§8Pages, tools and anchors are skipped."));
        }
        inventory.setItem(DevLook.INFO, DevItems.button(Material.SPYGLASS, "§dSearch §8» §f\"" + query + "\"", "search",
                "§7" + results.size() + " match" + (results.size() == 1 ? "" : "es")
                        + " §8of §f" + DevIndex.size() + " §8entries",
                "", "§e▸ Click §7to search again"));
    }

    // ------------------------------------------------------------------ status

    /** Line 0: this server; line 5: the search index; below them every plugin the menu reaches into. */
    static void status(Inventory inventory, DevLook.Sheet sheet, Player player) {
        double[] tps = Bukkit.getTPS();
        String server = here();
        String name = server.isBlank() ? "This server" : server;
        DevLook.line(inventory, sheet, 0, name, DevItems.button(Material.COMPARATOR, "§9" + name, "noop",
                "§7TPS §f" + String.format(Locale.ROOT, "%.1f §8/ §f%.1f §8/ §f%.1f", tps[0], tps[1], tps[2])
                        + " §8(1, 5, 15 min)",
                "§7MSPT §f" + String.format(Locale.ROOT, "%.1f", Bukkit.getAverageTickTime()),
                "§7Online §f" + Bukkit.getOnlinePlayers().size() + "§7/§f" + Bukkit.getMaxPlayers()
                        + " §8· §7worlds §f" + Bukkit.getWorlds().size()));
        long age = DevIndex.ageSeconds();
        DevLook.line(inventory, sheet, 5, "Index", DevItems.button(Material.BOOKSHELF, "§dSearch index", "index:rebuild",
                "§7Entries §f" + DevIndex.size(),
                age < 0 ? "§8Not built yet this run." : "§7Built §f" + age + " s §7ago, every 10 min anew.",
                "",
                "§e▸ Click §7to rebuild now"));
        int[] slots = DevLook.SHELF;
        int first = DevLook.COLUMNS.length; // row 1 on: row 0 holds the two lines
        for (int i = 0; i < PLUGINS.length && first + i < slots.length; i++) {
            String plugin = PLUGINS[i][0];
            Plugin found = Bukkit.getPluginManager().getPlugin(plugin);
            boolean enabled = found != null && found.isEnabled();
            Material icon = enabled ? Material.LIME_DYE : found == null ? Material.GRAY_DYE : Material.RED_DYE;
            String state = enabled ? "§aonline" : found == null ? "§8not on this server" : "§cdisabled";
            inventory.setItem(slots[first + i], DevItems.button(icon, (enabled ? "§a" : "§7") + plugin, "noop",
                    state + (found == null ? "" : " §8· v" + found.getPluginMeta().getVersion()),
                    "§7For: §f" + PLUGINS[i][1]));
        }
        sheet.pockets = true;
    }

    // ------------------------------------------------------------------ confirm

    /** Left: what is about to happen. Right: keep, or do it. */
    static void confirm(Inventory inventory, DevLook.Sheet sheet, DevMenu.Holder spec) {
        String action = DevMenu.confirmAction(spec);
        String label = confirmLabel(action);
        List<String> details = confirmDetails(action);
        List<String> about = new ArrayList<>();
        about.add("§7You are about to:");
        about.add("§c" + label);
        about.addAll(details);
        about.add("");
        about.add("§7Nothing happens until you press §cDo it§7.");
        DevLook.line(inventory, sheet, 1, confirmSubject(action),
                DevItems.button(Material.TNT, "§c" + label, "noop", about.toArray(String[]::new)));
        DevLook.line(inventory, sheet, 3, "Ranks stay",
                DevItems.button(Material.NAME_TAG, "§6Ranks stay", "noop",
                        "§7No DEV wipe or reset takes a rank:", "§7Owner, Monkey, Citrus, Beta, MVP++ stay."));
        DevLook.line(inventory, sheet, 6, "Keep",
                DevItems.button(Material.LIME_DYE, "§aKeep, go back", "confirm-no",
                        "§7Back to §f" + DevTheme.pageName(DevMenu.confirmReturn(spec)) + "§7.", "§7Nothing changes."));
        List<String> go = new ArrayList<>(details);
        go.add("");
        go.add("§c▸ Click to do it");
        DevLook.line(inventory, sheet, 8, "Do it",
                DevItems.button(Material.RED_DYE, "§cDo it: " + label, "confirm-yes", go.toArray(String[]::new)));
    }

    /** The short name written on the Confirm page's line (the journal line holds about twelve letters). */
    static String confirmSubject(String action) {
        if (action == null) {
            return "Nothing";
        }
        return switch (action) {
            case "skills:wipe" -> "My skills";
            case "tutorial:reset" -> "My tutorial";
            case "quests:reset-all" -> "My quests";
            case "island:wipe" -> "My island";
            case "testbot:stopall" -> "All testbots";
            case "boss:kill-all" -> "All bosses";
            case "lull:reset" -> "My Lullveins";
            case "farmisle:profile:reset" -> "Farm profile";
            case "farmisle:npcall:remove" -> "Farm cast";
            case "fishisle:profile:reset" -> "Fish profile";
            case "fishisle:npcall:remove" -> "Fish cast";
            case "mineisle:profile:reset" -> "Mine profile";
            case "mineisle:npcall:remove" -> "Mine cast";
            default -> "This";
        };
    }

    static String confirmLabel(String action) {
        if (action == null) {
            return "nothing";
        }
        return switch (action) {
            case "skills:wipe" -> "Wipe my skills";
            case "tutorial:reset" -> "Restart my Morningbell";
            case "quests:reset-all" -> "Reset my quests";
            case "island:wipe" -> "Reset my island";
            case "testbot:stopall" -> "Stop every testbot";
            case "boss:kill-all" -> "Remove every boss";
            case "lull:reset" -> "Reset my Lullveins run";
            case "farmisle:profile:reset" -> "Wipe my Farm Isle profile";
            case "farmisle:npcall:remove" -> "Remove the Farm Isle cast";
            case "fishisle:profile:reset" -> "Wipe my Fishing Isle profile";
            case "fishisle:npcall:remove" -> "Remove the Fishing Isle cast";
            case "mineisle:profile:reset" -> "Wipe my Mining Isle profile";
            case "mineisle:npcall:remove" -> "Remove the Mining Isle cast";
            default -> action;
        };
    }

    static List<String> confirmDetails(String action) {
        if (action == null) {
            return List.of();
        }
        return switch (action) {
            case "skills:wipe" -> List.of("§7Every skill back to level 1,", "§7XP and skill trees gone.");
            case "tutorial:reset" -> List.of("§7Your whole character goes: items, skills,",
                    "§7coins, quests, pets, isles, island, language.",
                    "§7You are kicked. Join again and press §fPlay§7:", "§7Morningbell from the first bell. §6Rank stays.");
            case "quests:reset-all" -> List.of("§7Every quest you started resets.", "§7Character and Morningbell stay.");
            case "island:wipe" -> List.of("§7Your private island, its land and tour.",
                    "§7Claim a fresh one with §f/island§7.");
            case "testbot:stopall" -> List.of("§7Every QA and stress bot of this runner quits.");
            case "boss:kill-all" -> List.of("§7Every boss alive on this server goes,", "§7in every world. No drops.");
            case "lull:reset" -> List.of("§7Your Lullveins run starts over:", "§7depth, drill, splinters, modules.");
            case "farmisle:profile:reset" -> List.of("§7Your plots, mastery, prizes, orders, food.");
            case "farmisle:npcall:remove" -> List.of("§7Removes the whole Farm Isle cast.", "§8Presets place them again.");
            case "fishisle:profile:reset" -> List.of("§7Your log, waters, trophies, rank, bait.");
            case "fishisle:npcall:remove" -> List.of("§7Removes the whole Fishing Isle cast.",
                    "§8Presets place them again.");
            case "mineisle:profile:reset" -> List.of("§7Districts, mastery, cabinet, contracts, marks, rep.");
            case "mineisle:npcall:remove" -> List.of("§7Removes the whole Mining Isle cast.",
                    "§8Presets place them again.");
            default -> List.of();
        };
    }
}
