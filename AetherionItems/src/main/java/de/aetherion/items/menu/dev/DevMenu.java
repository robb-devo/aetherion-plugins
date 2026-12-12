package de.aetherion.items.menu.dev;

import de.aetherion.items.AetherionItems;
import de.aetherion.items.core.ItemKeys;
import de.aetherion.items.item.CustomItem;
import de.aetherion.items.rank.RankBadgeService;
import de.aetherion.items.storage.AetherionStorage;
import de.aetherion.items.world.AnimalZoneService;
import de.aetherion.items.world.AreaService;
import de.aetherion.items.world.BuildingBannerService;
import de.aetherion.items.world.CryptHologramService;
import de.aetherion.items.world.MobZoneService;
import de.aetherion.items.world.PetHabitatZoneService;
import de.aetherion.items.world.WorldMapService;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The staff DEV menu ({@code /dev}): a dashboard, five categories (Items, Player, Bosses, World, Server) and Danger
 * under Server. This class opens pages, routes clicks and owns pins, confirms, search and giving; what is on each
 * page lives in the page classes ({@link DevHubs}, {@link DevShelves}, {@link DevPlayerPages}, {@link DevBossPages},
 * {@link DevWorldPages}, {@link DevAdminPages}, the isle pages), the map in {@link DevTheme}, the look in
 * {@link DevLook}. Every reply is a HUD note ({@link DevSay}), never chat.
 */
public class DevMenu {

    public static final int BOOSTER_WELL_SLOT = DevBoosterLab.WELL;

    public enum Page {
        ROOT,
        SEARCH,
        CONFIRM,
        KITS,
        CONTENT_KIT,
        // Items
        CAT_ITEMS,
        WEAPONS,
        WEAPONS_STARTER,
        WEAPONS_BOWS,
        WEAPONS_SWORDS,
        WEAPONS_BORDERLANDS,
        WEAPONS_EXILE,
        WEAPONS_DUNGEON,
        WEAPONS_TRAVERSAL,
        TEST_GEAR,
        ARMOUR,
        COMBAT,
        SETS,
        CRAFTED,
        SKILL_GEAR,
        MINING,
        FARMING,
        FORAGING,
        FISHING,
        CATCHER,
        TOOLS,
        BOOSTERS,
        BOOSTER_LAB,
        CHARMS,
        RESOURCES,
        KEYS,
        BLUEPRINTS,
        LORE,
        // Player
        CAT_PLAYER,
        SKILLS,
        QUESTS,
        UNLOCKS,
        PETS,
        SHARDS,
        // Bosses
        CAT_BOSSES,
        BOSSES,
        TEST_ARENA,
        DUNGEONS,
        // World
        CAT_WORLD,
        TELEPORTS,
        MORNINGBELL,
        MINE_ISLE,
        MINE_ISLE_SPOTS,
        MINE_ISLE_NPCS,
        MINE_ISLE_EVENTS,
        MINE_ISLE_PROGRESS,
        LULLVEINS,
        FARM_ISLE,
        FARM_ISLE_SPOTS,
        FARM_ISLE_NPCS,
        FARM_ISLE_PROPS,
        FARM_ISLE_EVENTS,
        FARM_ISLE_PROGRESS,
        FISH_ISLE,
        FISH_ISLE_SPOTS,
        FISH_ISLE_NPCS,
        FISH_ISLE_EVENTS,
        FISH_ISLE_PROGRESS,
        ISLE_WEATHER,
        BUILDER,
        NPCS,
        NPCS_STARTER,
        NPCS_BOSSES,
        NPCS_WORLD,
        NPCS_SERVICES,
        SPAWN_MARKERS,
        AREAS,
        PET_HABITATS,
        AMBIENT,
        BOSS_ANCHORS,
        // Server
        CAT_SERVER,
        STATUS,
        RANKS,
        TESTBOTS,
        TESTBOTS_LIST,
        // Danger
        CAT_DANGER,
        PLAYER_WIPE
    }

    private final CustomItem customItem;
    final DevShelves shelves;
    final DevPlayerPages playerPages;
    final DevBossPages bossPages;
    final DevWorldPages worldPages;
    final DevAdminPages adminPages;
    final DevBoosterLab lab;
    private final FarmIsleDevPages farmIsle;
    private final FishIsleDevPages fishIsle;
    private final MineIsleDevPages mineIsle;

    public DevMenu(
            CustomItem customItem,
            AetherionStorage storage,
            AnimalZoneService animalZones,
            MobZoneService mobZones,
            PetHabitatZoneService petHabitats,
            AreaService areas,
            WorldMapService worldMaps,
            CryptHologramService cryptHolograms,
            BuildingBannerService buildingBanners
    ) {
        this.customItem = customItem;
        this.shelves = new DevShelves(customItem, storage);
        this.playerPages = new DevPlayerPages(this);
        this.bossPages = new DevBossPages(this);
        this.worldPages = new DevWorldPages(this, animalZones, mobZones, petHabitats, areas, worldMaps,
                cryptHolograms, buildingBanners);
        this.adminPages = new DevAdminPages(this);
        this.lab = new DevBoosterLab(this);
        this.farmIsle = new FarmIsleDevPages();
        this.fishIsle = new FishIsleDevPages();
        this.mineIsle = new MineIsleDevPages();
    }

    // ------------------------------------------------------------------ who may open what

    public static boolean canUse(Player player) {
        return isFullDev(player) || hasContentKit(player);
    }

    public static boolean isFullDev(Player player) {
        return player != null && (player.isOp() || player.hasPermission("aetherion.dev"));
    }

    public static boolean hasContentKit(Player player) {
        return player != null && player.hasPermission("aetherion.dev.content");
    }

    /**
     * Monkey / Homie content role sees the Content Kit, never the full tree, even with a leftover
     * {@code aetherion.dev} node. Ops and Robb's Owner rank keep the full menu.
     */
    public static boolean preferContentKit(Player player) {
        if (player == null || player.isOp()) {
            return false;
        }
        if (DevRankBridge.isRobb(player.getUniqueId())) {
            return false;
        }
        AetherionItems items = AetherionItems.getInstance();
        if (items != null && items.ranks() != null) {
            RankBadgeService.Rank extra = items.ranks().extraRank(player);
            if (extra != null && "admin".equalsIgnoreCase(extra.group())) {
                return false;
            }
        }
        if (isContentRole(player)) {
            return true;
        }
        return hasContentKit(player) && !player.hasPermission("aetherion.dev");
    }

    private static boolean isContentRole(Player player) {
        if (player.hasPermission("group.monkey") || player.hasPermission("aetherion.rank.monkey")) {
            return true;
        }
        AetherionItems items = AetherionItems.getInstance();
        if (items != null && items.ranks() != null) {
            RankBadgeService.Rank extra = items.ranks().extraRank(player);
            return extra != null && "monkey".equalsIgnoreCase(extra.group());
        }
        return false;
    }

    static boolean contentOnly(Player player) {
        return preferContentKit(player) || !isFullDev(player);
    }

    private static boolean canOpenPage(Player player, Page page) {
        if (page == null) {
            return false;
        }
        if (preferContentKit(player)) {
            return isContentPage(page);
        }
        if (isFullDev(player)) {
            return true;
        }
        return hasContentKit(player) && isContentPage(page);
    }

    private static boolean isContentPage(Page page) {
        return page == Page.ROOT || page == Page.RESOURCES || page == Page.SHARDS || page == Page.AMBIENT;
    }

    private static boolean contentActionAllowed(Player player, String action) {
        if (action == null || action.isBlank()) {
            return false;
        }
        if (action.equals("journal") || action.equals("exit") || action.equals("back") || action.equals("noop")
                || action.equals("root") || action.equals("flight-toggle") || action.equals("open:aethernpc")) {
            return true;
        }
        if (action.startsWith("page:") || action.startsWith("pageidx:")) {
            String name = action.substring(action.indexOf(':') + 1).split(":")[0];
            try {
                return canOpenPage(player, Page.valueOf(name));
            } catch (IllegalArgumentException ignored) {
                return false;
            }
        }
        return action.startsWith("shard-player:")
                || action.startsWith("shard-add:")
                || action.equals("give-page")
                || action.startsWith("item:")
                || action.startsWith("ambient:")
                || action.equals("farmtool:scarecrow")
                || action.equals("farmtool:haywagon");
    }

    // ------------------------------------------------------------------ opening

    public void open(Player player) {
        open(player, Page.ROOT, null);
    }

    public void open(Player player, Page page) {
        open(player, page, null);
    }

    public void open(Player player, Page page, UUID target) {
        open(player, page, target, 0);
    }

    public void open(Player player, Page page, UUID target, int index) {
        open(player, new Holder(page, target, index));
    }

    /** Opens a page from a full spec (search query, confirm payload, wipe arm timer ride along). */
    void open(Player player, Holder spec) {
        if (!canUse(player)) {
            DevSay.tell(player, "§cDEV only.");
            return;
        }
        Page page = spec.page();
        if (page == Page.ROOT && contentOnly(player)) {
            spec = new Holder(Page.CONTENT_KIT, null, 0);
            page = Page.CONTENT_KIT;
        } else if (!canOpenPage(player, page)) {
            DevSay.tell(player, "§cThe Content Kit cannot open that page.");
            return;
        }
        if (page == Page.SHARDS && contentOnly(player) && spec.target() == null) {
            spec = new Holder(page, player.getUniqueId(), spec.index(), spec.query(), spec.payload(), spec.armedUntil());
        }
        Holder previous = currentHolder(player);
        Inventory inventory = Bukkit.createInventory(spec, DevLook.SIZE, "DEV");
        DevLook.Sheet sheet = new DevLook.Sheet();
        try (de.aetherion.items.item.LoreLocale.Scope ignored = de.aetherion.items.item.LoreLocale.viewing(player)) {
            render(inventory, spec, player, sheet);
        }
        nav(inventory, spec, player);
        DevLook.show(player, inventory, DevTheme.info(page).cat().theme, DevTheme.plate(page, plateSuffix(spec)), sheet);
        if (previous == null || previous.page() != page) {
            DevLook.sound(player, page);
        }
    }

    private String plateSuffix(Holder spec) {
        if (spec.target() != null && (spec.page() == Page.RANKS || spec.page() == Page.SHARDS
                || spec.page() == Page.PLAYER_WIPE)) {
            String name = DevAdminPages.nameOf(Bukkit.getOfflinePlayer(spec.target()));
            return name.length() > 12 ? name.substring(0, 12) : name;
        }
        return null;
    }

    /** Draws a page into any inventory: used by {@link #open} and by the search harvester. */
    void render(Inventory inventory, Holder spec, Player player, DevLook.Sheet sheet) {
        Page page = spec.page();
        int index = Math.max(0, spec.index());
        switch (page) {
            case ROOT -> DevHubs.dashboard(this, inventory, sheet, player);
            case CAT_ITEMS, CAT_PLAYER, CAT_BOSSES, CAT_WORLD, CAT_SERVER, CAT_DANGER, CONTENT_KIT,
                 WEAPONS, ARMOUR, SKILL_GEAR, BUILDER, NPCS -> DevHubs.index(this, inventory, sheet, page, player);
            case SEARCH -> DevHubs.search(this, inventory, sheet, player, spec);
            case CONFIRM -> DevHubs.confirm(inventory, sheet, spec);
            case STATUS -> DevHubs.status(inventory, sheet, player);
            case KITS -> DevHubs.kits(this, inventory, sheet);
            case BOOSTER_LAB -> {
                lab.draw(inventory, null);
                DevBoosterLab.look(sheet);
            }
            case SKILLS -> playerPages.drawSkills(inventory, sheet, player);
            case QUESTS -> playerPages.drawQuests(inventory, sheet, player, index);
            case UNLOCKS -> playerPages.drawUnlocks(inventory, sheet, player);
            case BOSSES -> bossPages.drawBosses(inventory, sheet, index);
            case TEST_ARENA -> bossPages.drawArena(inventory, sheet, index);
            case DUNGEONS -> bossPages.drawDungeons(inventory, sheet);
            case TELEPORTS -> worldPages.drawTeleports(inventory, sheet, player);
            case MORNINGBELL -> worldPages.drawMorningbell(inventory, sheet, player);
            case LULLVEINS -> worldPages.drawLullveins(inventory, sheet);
            case ISLE_WEATHER -> worldPages.drawWeather(inventory, sheet, player);
            case RANKS -> adminPages.drawRanks(inventory, spec.target());
            case SHARDS -> adminPages.drawShards(inventory, spec.target());
            case PLAYER_WIPE -> adminPages.drawWipe(inventory, spec.target(), spec.armedUntil());
            case TESTBOTS -> adminPages.drawTestbots(inventory, index);
            case TESTBOTS_LIST -> adminPages.drawTestbotList(inventory, index);
            default -> {
                if (FarmIsleDevPages.owns(page)) {
                    farmIsle.draw(inventory, page, player);
                } else if (FishIsleDevPages.owns(page)) {
                    fishIsle.draw(inventory, page, player);
                } else if (MineIsleDevPages.owns(page)) {
                    mineIsle.draw(inventory, page, player);
                } else if (shelves.isGrid(page)) {
                    shelves.drawGrid(this, inventory, sheet, page, index);
                } else {
                    drawShelf(inventory, sheet, page, index, shelf(page, player));
                }
            }
        }
    }

    /** A list page's entries, in order; empty when its plugin is offline. */
    List<ItemStack> shelf(Page page, Player player) {
        List<ItemStack> fromWorld = worldPages.shelf(page);
        if (fromWorld != null) {
            return fromWorld;
        }
        List<ItemStack> fromPlayer = playerPages.shelf(page);
        if (fromPlayer != null) {
            return fromPlayer;
        }
        return shelves.shelf(page);
    }

    /** A shelf: rows 0..4, columns 1..7, paged; "give the whole page" when more than one thing gives. */
    void drawShelf(Inventory inventory, DevLook.Sheet sheet, Page page, int index, List<ItemStack> contents) {
        int[] slots = DevLook.SHELF;
        int pages = Math.max(1, (contents.size() + slots.length - 1) / slots.length);
        index = Math.min(Math.max(0, index), pages - 1);
        int start = index * slots.length;
        int end = Math.min(contents.size(), start + slots.length);
        for (int i = start; i < end; i++) {
            inventory.setItem(slots[i - start], contents.get(i));
        }
        sheet.pockets = contents.size() > 12;
        if (contents.isEmpty()) {
            inventory.setItem(22, DevItems.button(Material.GRAY_DYE, "§7Nothing here right now", "noop",
                    "§8The plugin that fills this page may be", "§8offline here: see §fServer › Status§8."));
        }
        pager(inventory, page, index, pages);
        int gives = 0;
        for (int i = start; i < end; i++) {
            if (isBatchGive(DevItems.actionOf(contents.get(i)))) {
                gives++;
            }
        }
        if (gives > 1) {
            inventory.setItem(DevLook.GIVE_ALL, DevItems.button(Material.HOPPER, "§aGive the whole page", "give-page",
                    "§7Everything on this page that gives:", "§f" + gives + " §7things in one click.",
                    "§8What does not fit lands in your stash."));
        }
    }

    /** Page arrows in row 5. */
    void pager(Inventory inventory, Page page, int index, int pages) {
        if (index > 0) {
            inventory.setItem(DevLook.PREV, DevItems.button(Material.ARROW, "§e◀ Previous page",
                    "pageidx:" + page.name() + ":" + (index - 1), "§7Page §f" + index + "§7 of §f" + pages));
        }
        if (index + 1 < pages) {
            inventory.setItem(DevLook.NEXT, DevItems.button(Material.ARROW, "§eNext page ▶",
                    "pageidx:" + page.name() + ":" + (index + 1), "§7Page §f" + (index + 2) + "§7 of §f" + pages));
        }
    }

    /** Row 5 the same on every page: Back (or the Journal), Close, page help, Search. */
    private void nav(Inventory inventory, Holder spec, Player player) {
        Page page = spec.page();
        if (page == Page.ROOT || page == Page.CONTENT_KIT && contentOnly(player)) {
            inventory.setItem(DevLook.BACK, DevItems.button(Material.ARROW,
                    de.aetherion.core.api.JournalText.t("§a← Journal"), "journal", "§7Back to the Aether Journal."));
        } else {
            Page parent = contentOnly(player) ? Page.CONTENT_KIT : backTarget(spec);
            inventory.setItem(DevLook.BACK, DevItems.button(Material.ARROW, "§a← Back", "back",
                    "§7To §f" + DevTheme.pageName(parent)));
        }
        inventory.setItem(DevLook.CLOSE, DevItems.button(Material.BARRIER, "§cClose", "exit"));
        if (page != Page.ROOT && inventory.getItem(DevLook.INFO) == null) {
            List<String> lore = new ArrayList<>();
            lore.add("§8" + DevTheme.breadcrumb(page));
            lore.add("");
            lore.addAll(DevTheme.controls());
            inventory.setItem(DevLook.INFO, DevItems.button(Material.KNOWLEDGE_BOOK,
                    DevTheme.info(page).cat().accent + DevTheme.pageName(page), "noop", lore.toArray(String[]::new)));
        }
        if (!contentOnly(player)) {
            inventory.setItem(DevLook.SEARCH, DevItems.button(Material.SPYGLASS, "§dSearch", "search",
                    "§7Find any item, page, boss, NPC or tool.", "§7Type the words in chat after the click.",
                    "", "§8Also: §f/dev <words>"));
        }
    }

    /** Where Back lands: a picker steps back to its list, Confirm to where it came from. */
    private Page backTarget(Holder spec) {
        Page page = spec.page();
        if (spec.target() != null && (page == Page.RANKS || page == Page.SHARDS || page == Page.PLAYER_WIPE)) {
            return page;
        }
        if (page == Page.CONFIRM) {
            return confirmReturn(spec);
        }
        Page parent = DevTheme.info(page).parent();
        return parent == null ? Page.ROOT : parent;
    }

    private void goBack(Player player) {
        Holder current = currentHolder(player);
        if (current == null || contentOnly(player)) {
            open(player, Page.ROOT);
            return;
        }
        Holder back = new Holder(backTarget(current), null, 0);
        open(player, back);
    }

    Holder currentHolder(Player player) {
        return player.getOpenInventory().getTopInventory().getHolder() instanceof Holder holder ? holder : null;
    }

    /** Reopens what the player looks at (after a change), or nothing when no DEV page is open. */
    void refresh(Player player) {
        Holder current = currentHolder(player);
        if (current != null) {
            open(player, current);
        }
    }

    UUID holderTarget(Player player) {
        Holder current = currentHolder(player);
        return current == null ? null : current.target();
    }

    int holderIndex(Player player) {
        Holder current = currentHolder(player);
        return current == null ? 0 : current.index();
    }

    CustomItem customItem() {
        return customItem;
    }

    // ------------------------------------------------------------------ clicks

    public void handle(Player player, ItemStack clicked, int slot) {
        handle(player, clicked, slot, ClickType.LEFT);
    }

    public void handle(Player player, ItemStack clicked, int slot, ClickType click) {
        // items the admin receives are written in the admin's own language
        try (de.aetherion.items.item.LoreLocale.Scope ignored = de.aetherion.items.item.LoreLocale.viewing(player)) {
            handleLocalized(player, clicked, click == null ? ClickType.LEFT : click);
        }
    }

    private void handleLocalized(Player player, ItemStack clicked, ClickType click) {
        String action = DevItems.actionOf(clicked);
        if (action == null || action.isBlank()) {
            return;
        }
        if (contentOnly(player) && !contentActionAllowed(player, action)) {
            DevSay.tell(player, "§cThe Content Kit cannot use that.");
            return;
        }
        // Pins and search results are decorated clones: act on the pristine shelf item.
        if (DevItems.viaOf(clicked) != null || DevLook.isCarrier(clicked)) {
            ItemStack pristine = DevIndex.icon(action);
            if (pristine == null && action.startsWith("item:")) {
                ItemStack resolved = shelves.resolveItem(action.substring("item:".length()));
                pristine = resolved == null ? null : DevItems.tag(resolved.clone(), action);
            }
            if (pristine != null) {
                clicked = pristine;
            } else if (action.startsWith("item:") && click != ClickType.SWAP_OFFHAND) {
                DevSay.tell(player, "§eThat pin is cold: open its page once, or rebuild the index under Server › Status.");
                return;
            }
        }
        if (click == ClickType.SWAP_OFFHAND) {
            togglePin(player, action, clicked);
            return;
        }
        if (requiresConfirm(action)) {
            openConfirm(player, action);
            return;
        }
        if (DevItems.viaOf(clicked) == null && !DevLook.isCarrier(clicked)) {
            DevIndex.remember(action, clicked);
        }
        dispatch(player, clicked, click, action);
    }

    /** The action router, reached after the pin / confirm pre-pass in {@link #handle}. */
    private void dispatch(Player player, ItemStack clicked, ClickType click, String action) {
        switch (action) {
            case "noop", "lab-info", "lab-well" -> {
                return;
            }
            case "exit" -> {
                player.closeInventory();
                return;
            }
            case "journal" -> {
                de.aetherion.items.util.ManagerNav.openManager(player);
                return;
            }
            case "root" -> {
                open(player, Page.ROOT);
                return;
            }
            case "back" -> {
                goBack(player);
                return;
            }
            case "search" -> {
                promptSearch(player);
                return;
            }
            case "index:rebuild" -> {
                long started = System.nanoTime();
                DevIndex.invalidate();
                int size = DevIndex.catalog(this, player).size();
                DevSay.tell(player, "§aSearch index rebuilt: §f" + size + " §7entries in §f"
                        + ((System.nanoTime() - started) / 1_000_000L) + " ms§7.");
                open(player, Page.STATUS);
                return;
            }
            case "give-page" -> {
                givePage(player);
                return;
            }
            case "confirm-no" -> {
                Holder current = currentHolder(player);
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 0.8f);
                open(player, current == null ? Page.CAT_DANGER : confirmReturn(current));
                return;
            }
            case "confirm-yes" -> {
                runConfirmed(player);
                return;
            }
            case "open:aethernpc" -> {
                openNpcStudio(player);
                return;
            }
            case "flight-toggle" -> {
                player.closeInventory();
                if (!player.performCommand("flight") && !player.performCommand("fly")) {
                    DevSay.tell(player, "§cNo flight command on this server.");
                }
                return;
            }
            default -> {
            }
        }
        if (action.startsWith("page:") || action.startsWith("pageidx:")) {
            turnPage(player, action);
            return;
        }
        if (action.startsWith("confirm:")) {
            openConfirm(player, action.substring("confirm:".length()));
            return;
        }
        if (action.startsWith("kit:")) {
            giveKit(player, action.substring("kit:".length()));
            return;
        }
        if (action.startsWith("cmd:")) {
            player.closeInventory();
            String line = action.substring("cmd:".length());
            if (!player.performCommand(line)) {
                DevSay.tell(player, "§c/" + line + " is not on this server.");
            }
            return;
        }
        if (action.startsWith("item:")) {
            ItemStack give = clean(clicked);
            if (click.isShiftClick() && !click.isRightClick() && give.getMaxStackSize() > 1) {
                give.setAmount(give.getMaxStackSize());
            }
            give(player, give);
            return;
        }
        if (action.startsWith("set:")) {
            if (!shelves.giveSet(this, player, action.substring("set:".length()))) {
                DevSay.tell(player, "§cUnknown set.");
            }
            return;
        }
        if (action.startsWith("testgear:")) {
            ItemStack gear = testGear(action.substring("testgear:".length()));
            if (gear == null) {
                DevSay.tell(player, "§cUnknown prototype.");
                return;
            }
            give(player, gear);
            return;
        }
        if (action.startsWith(FarmIsleDevPages.PREFIX)) {
            Page reopen = farmIsle.handle(player, action, click, currentPage(player, Page.FARM_ISLE));
            if (reopen != null) {
                open(player, reopen);
            }
            return;
        }
        if (action.startsWith(FishIsleDevPages.PREFIX)) {
            Page reopen = fishIsle.handle(player, action, click, currentPage(player, Page.FISH_ISLE));
            if (reopen != null) {
                open(player, reopen);
            }
            return;
        }
        if (action.startsWith(MineIsleDevPages.PREFIX)) {
            Page reopen = mineIsle.handle(player, action, click, currentPage(player, Page.MINE_ISLE));
            if (reopen != null) {
                open(player, reopen);
            }
            return;
        }
        if (lab.handles(action)) {
            return;
        }
        if (playerPages.handle(player, action, click)) {
            return;
        }
        if (bossPages.handle(player, action, click)) {
            return;
        }
        if (worldPages.handle(player, action, click)) {
            return;
        }
        if (adminPages.handle(player, action, click)) {
            return;
        }
        DevSay.tell(player, "§cThat button does nothing any more §8(" + action + ")§c.");
    }

    private Page currentPage(Player player, Page fallback) {
        Holder current = currentHolder(player);
        return current == null ? fallback : current.page();
    }

    private void turnPage(Player player, String action) {
        boolean indexed = action.startsWith("pageidx:");
        String[] parts = action.substring(action.indexOf(':') + 1).split(":");
        Page next;
        try {
            next = Page.valueOf(parts[0]);
        } catch (IllegalArgumentException ignored) {
            DevSay.tell(player, "§cThat page is gone.");
            return;
        }
        if (!canOpenPage(player, next)) {
            DevSay.tell(player, "§cThe Content Kit cannot open that page.");
            return;
        }
        int index = 0;
        if (indexed && parts.length > 1) {
            try {
                index = Integer.parseInt(parts[1]);
            } catch (NumberFormatException ignored) {
            }
        }
        Holder current = currentHolder(player);
        if (indexed) {
            String query = current != null && current.page() == next ? current.query() : null;
            UUID target = current != null && current.page() == next ? current.target() : null;
            player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.6f, 1.4f);
            open(player, new Holder(next, target, index, query, null, 0L));
            return;
        }
        open(player, next, next == Page.SHARDS && contentOnly(player) ? player.getUniqueId() : null);
    }

    /** Opens the NPC studio ({@code /aethernpc}); never FancyNpcs {@code /npc}. */
    private void openNpcStudio(Player player) {
        if (!player.hasPermission("aetherion.npc.editor") && !isFullDev(player)) {
            DevSay.tell(player, "§cNeeds aetherion.npc.editor (Monkey or admin).");
            return;
        }
        player.closeInventory();
        if (!player.performCommand("aethernpc") && !player.performCommand("npceditor")) {
            DevSay.tell(player, "§c/aethernpc failed. Is AetherionQuests on this server?");
        }
    }

    // ------------------------------------------------------------------ giving

    void give(Player player, ItemStack item) {
        if (item == null) {
            return;
        }
        giveQuiet(player, item);
        player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.7f, 1.2f);
    }

    /** @return stacks that did not fit and went to the stash. */
    int giveQuiet(Player player, ItemStack item) {
        if (item == null) {
            return 0;
        }
        HashMap<Integer, ItemStack> overflow = player.getInventory().addItem(item);
        de.aetherion.core.api.Stash.overflow(player, overflow.values());
        return overflow.size();
    }

    void giveAll(Player player, List<ItemStack> items, String label) {
        int given = 0;
        int dropped = 0;
        for (ItemStack item : items) {
            if (item != null) {
                given++;
                dropped += giveQuiet(player, item.clone());
            }
        }
        reportBatch(player, label, given, dropped);
    }

    /** Shelf stack to the real item: the DEV tag and decoration taken off. */
    static ItemStack clean(ItemStack shelf) {
        ItemStack give = shelf.clone();
        ItemMeta meta = give.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().remove(ItemKeys.devAction());
            meta.getPersistentDataContainer().remove(DevItems.VIA);
            if (de.aetherion.items.storage.SackItems.isSack(give)) {
                // Each given sack gets its own contents file, not the shelf icon's.
                meta.getPersistentDataContainer().set(ItemKeys.sackId(), PersistentDataType.STRING,
                        UUID.randomUUID().toString());
            }
            give.setItemMeta(meta);
        }
        return give;
    }

    ItemStack testGear(String id) {
        List<ItemStack> pool = new ArrayList<>(TestGear.all());
        pool.addAll(TestGear.flagships());
        for (ItemStack gear : pool) {
            if (id.equals(TestGear.idOf(gear))) {
                return gear.clone();
            }
        }
        return null;
    }

    private void giveKit(Player player, String id) {
        for (DevShelves.Kit kit : shelves.kits()) {
            if (!kit.id().equals(id)) {
                continue;
            }
            List<ItemStack> items;
            try {
                items = kit.items().get();
            } catch (RuntimeException error) {
                DevSay.tell(player, "§cThat kit failed to build: " + error.getClass().getSimpleName());
                return;
            }
            giveAll(player, items, kit.name());
            return;
        }
        DevSay.tell(player, "§cUnknown kit " + id + ".");
    }

    static boolean isBatchGive(String action) {
        return action != null && (action.startsWith("item:") || action.startsWith("testgear:")
                || action.startsWith("ambient:") || action.startsWith("sphere:"));
    }

    private void givePage(Player player) {
        Holder current = currentHolder(player);
        if (current == null) {
            return;
        }
        List<ItemStack> shown = new ArrayList<>();
        if (current.page() == Page.SEARCH) {
            for (DevIndex.Entry entry : DevIndex.search(this, player, current.query())) {
                if (isBatchGive(entry.action()) && shown.size() < DevHubs.SEARCH_BATCH_LIMIT) {
                    shown.add(entry.icon());
                }
            }
        } else {
            Inventory scratch = Bukkit.createInventory(current, DevLook.SIZE, "batch");
            render(scratch, current, player, new DevLook.Sheet());
            for (int slot = 0; slot < 45; slot++) {
                ItemStack item = scratch.getItem(slot);
                if (!DevLook.isCarrier(item) && isBatchGive(DevItems.actionOf(item))) {
                    shown.add(item);
                }
            }
        }
        List<ItemStack> stacks = new ArrayList<>();
        for (ItemStack item : shown) {
            ItemStack stack = batchStack(DevItems.actionOf(item), item);
            if (stack != null) {
                stacks.add(stack);
            }
        }
        giveAll(player, stacks, "§aWhole page");
    }

    /** One entry to the stack it gives, or null. */
    private ItemStack batchStack(String action, ItemStack shown) {
        if (action == null) {
            return null;
        }
        if (action.startsWith("item:")) {
            return clean(shown);
        }
        if (action.startsWith("testgear:")) {
            return testGear(action.substring("testgear:".length()));
        }
        if (action.startsWith("ambient:")) {
            var items = AetherionItems.getInstance();
            return items == null || items.ambientProps() == null ? null
                    : items.ambientProps().tool(action.substring("ambient:".length()));
        }
        if (action.startsWith("sphere:")) {
            return DevBridges.catchSphere(action.substring("sphere:".length()));
        }
        return null;
    }

    void reportBatch(Player player, String label, int given, int dropped) {
        if (given == 0) {
            DevSay.tell(player, "§7Nothing there gives.");
            return;
        }
        DevSay.tell(player, label + " §8» §f" + given + " §7thing" + (given == 1 ? "" : "s") + " handed over"
                + (dropped > 0 ? "§7, §e" + dropped + " §7in your stash" : "") + "§7.");
        player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.9f, 0.8f);
        player.playSound(player.getLocation(), Sound.BLOCK_ENDER_CHEST_OPEN, 0.4f, 1.6f);
    }

    // ------------------------------------------------------------------ pins · confirms · search

    /** Destructive actions: wherever their button sits, a click lands on Confirm first. */
    static boolean requiresConfirm(String action) {
        return switch (action) {
            case "skills:wipe", "tutorial:reset", "quests:reset-all", "island:wipe", "testbot:stopall",
                 "boss:kill-all",
                 "farmisle:profile:reset", "farmisle:npcall:remove",
                 "fishisle:profile:reset", "fishisle:npcall:remove",
                 "mineisle:profile:reset", "mineisle:npcall:remove",
                 "lull:reset" -> true;
            default -> false;
        };
    }

    private void togglePin(Player player, String action, ItemStack shown) {
        if (contentOnly(player) || !DevIndex.isPinnable(action)) {
            DevSay.tell(player, "§7That one can't be pinned.");
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.4f, 1.2f);
            return;
        }
        if (DevItems.viaOf(shown) == null && !DevLook.isCarrier(shown)) {
            DevIndex.remember(action, shown);
        }
        String name = DevIndex.plainName(shown);
        switch (DevPrefs.toggleFavorite(player, action)) {
            case PINNED -> {
                DevSay.tell(player, "§ePinned §f" + name + " §7to the dashboard.");
                player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.6f);
            }
            case UNPINNED -> {
                DevSay.tell(player, "§7Unpinned §f" + name + "§7.");
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 0.7f);
            }
            case FULL -> {
                DevSay.tell(player, "§cAll " + DevPrefs.SLOTS + " pins are taken: press §eF §cover a pin to free one.");
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.5f, 1f);
            }
        }
        Holder current = currentHolder(player);
        if (current != null && current.page() == Page.ROOT) {
            open(player, Page.ROOT);
        }
    }

    void openConfirm(Player player, String action) {
        if (!requiresConfirm(action)) {
            DevSay.tell(player, "§cNothing to confirm.");
            return;
        }
        Holder current = currentHolder(player);
        // Search results would reopen without their query: land on Danger instead.
        Page back = current == null || current.page() == Page.CONFIRM || current.page() == Page.SEARCH
                ? Page.CAT_DANGER : current.page();
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.8f, 0.6f);
        open(player, new Holder(Page.CONFIRM, null, 0, null, back.name() + "|" + action, 0L));
    }

    static Page confirmReturn(Holder holder) {
        String payload = holder == null ? null : holder.payload();
        if (payload == null || payload.indexOf('|') < 0) {
            return Page.CAT_DANGER;
        }
        try {
            return Page.valueOf(payload.substring(0, payload.indexOf('|')));
        } catch (IllegalArgumentException ignored) {
            return Page.CAT_DANGER;
        }
    }

    static String confirmAction(Holder holder) {
        String payload = holder == null ? null : holder.payload();
        return payload == null || payload.indexOf('|') < 0 ? null : payload.substring(payload.indexOf('|') + 1);
    }

    private void runConfirmed(Player player) {
        Holder current = currentHolder(player);
        String action = current == null || current.page() != Page.CONFIRM ? null : confirmAction(current);
        if (action == null || !requiresConfirm(action)) {
            DevSay.tell(player, "§cNothing to confirm.");
            return;
        }
        Page back = confirmReturn(current);
        player.playSound(player.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 0.35f, 1.3f);
        // Reopen the origin first so handlers that reopen "the current page" land there, not on the modal.
        open(player, back);
        // Shift-left satisfies the isle pages' sneak-to-confirm handlers.
        dispatch(player, DevItems.stub(Material.TNT, "§cconfirmed", action), ClickType.SHIFT_LEFT, action);
    }

    private static final Map<UUID, Long> SEARCH_PROMPTS = new ConcurrentHashMap<>();
    private static final long SEARCH_PROMPT_MILLIS = 60_000L;

    void promptSearch(Player player) {
        if (contentOnly(player)) {
            DevSay.tell(player, "§cSearch is for full DEV only.");
            return;
        }
        player.closeInventory();
        SEARCH_PROMPTS.put(player.getUniqueId(), System.currentTimeMillis() + SEARCH_PROMPT_MILLIS);
        DevSay.tell(player, "§dSearch: §7type the words in chat §8(nobody sees them)§7.\n"
                + "§8Try katana, dawnbearer, anchor, vial. §7cancel §8stops it.");
        player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.8f, 1.0f);
    }

    /** Chat hook (async-safe): true if this player's next message is a pending search query. */
    public boolean takeSearchPrompt(Player player) {
        Long until = SEARCH_PROMPTS.remove(player.getUniqueId());
        return until != null && until >= System.currentTimeMillis();
    }

    public void clearSearchPrompt(UUID playerId) {
        SEARCH_PROMPTS.remove(playerId);
    }

    public void openSearch(Player player, String query) {
        if (!canUse(player) || contentOnly(player)) {
            DevSay.tell(player, "§cSearch is for full DEV only.");
            return;
        }
        String q = query == null ? "" : query.trim();
        if (q.isEmpty() || q.equalsIgnoreCase("cancel")) {
            DevSay.tell(player, "§7Search cancelled.");
            open(player, Page.ROOT);
            return;
        }
        if (q.length() > 40) {
            q = q.substring(0, 40);
        }
        open(player, new Holder(Page.SEARCH, null, 0, q, null, 0L));
    }

    /** Renders every indexable page off-screen and collects its entries: search finds what the pages show. */
    List<DevIndex.Entry> harvestIndex(Player player) {
        java.util.LinkedHashMap<String, DevIndex.Entry> found = new java.util.LinkedHashMap<>();
        for (Page page : Page.values()) {
            if (!indexable(page)) {
                continue;
            }
            for (int index = 0; index < 12; index++) {
                Holder spec = new Holder(page, null, index);
                Inventory scratch = Bukkit.createInventory(spec, DevLook.SIZE, "index");
                try {
                    render(scratch, spec, player, new DevLook.Sheet());
                } catch (RuntimeException | LinkageError error) {
                    break; // one page with an offline plugin must not take search down
                }
                String path = DevTheme.breadcrumb(page);
                for (int slot = 0; slot < scratch.getSize(); slot++) {
                    ItemStack item = scratch.getItem(slot);
                    String action = DevItems.actionOf(item);
                    if (action == null || DevLook.isCarrier(item) || DevIndex.isChrome(action)
                            || found.containsKey(action)) {
                        continue;
                    }
                    String entryPath = path;
                    if (action.startsWith("page:")) {
                        try {
                            entryPath = DevTheme.breadcrumb(Page.valueOf(action.substring(5)));
                        } catch (IllegalArgumentException ignored) {
                        }
                    }
                    found.put(action, DevIndex.entry(action, item, entryPath));
                    DevIndex.rememberIfAbsent(action, item);
                }
                String next = DevItems.actionOf(scratch.getItem(DevLook.NEXT));
                if (next == null || !next.startsWith("pageidx:")) {
                    break;
                }
            }
        }
        return new ArrayList<>(found.values());
    }

    private static boolean indexable(Page page) {
        return switch (page) {
            case ROOT, SEARCH, CONFIRM, RANKS, SHARDS, PLAYER_WIPE, BOOSTER_LAB, TESTBOTS, TESTBOTS_LIST,
                 STATUS, CONTENT_KIT -> false;
            default -> true;
        };
    }

    // ------------------------------------------------------------------ booster lab (its own click rules)

    public void handleBoosterLab(Player player, InventoryClickEvent event) {
        lab.click(player, event);
    }

    public void returnLabItem(Player player, Inventory inventory) {
        lab.returnItem(player, inventory);
    }

    public static final class Holder implements InventoryHolder {
        private final Page page;
        private final UUID target;
        private final int index;
        private final String query;
        private final String payload;
        private final long armedUntil;

        Holder(Page page, UUID target) {
            this(page, target, 0);
        }

        Holder(Page page, UUID target, int index) {
            this(page, target, index, null, null, 0L);
        }

        Holder(Page page, UUID target, int index, String query, String payload, long armedUntil) {
            this.page = page;
            this.target = target;
            this.index = index;
            this.query = query;
            this.payload = payload;
            this.armedUntil = armedUntil;
        }

        public Page page() {
            return page;
        }

        public UUID target() {
            return target;
        }

        public int index() {
            return index;
        }

        /** SEARCH: the query shown. */
        public String query() {
            return query;
        }

        /** CONFIRM: {@code <RETURN_PAGE>|<action>}. */
        public String payload() {
            return payload;
        }

        /** PLAYER_WIPE: epoch millis until which CONFIRM fires instead of arming. */
        public long armedUntil() {
            return armedUntil;
        }

        @Override
        public Inventory getInventory() {
            return null;
        }
    }
}
