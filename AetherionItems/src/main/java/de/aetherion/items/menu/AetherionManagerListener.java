package de.aetherion.items.menu;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.core.ItemKeys;
import de.aetherion.items.listener.LoadoutListener;
import de.aetherion.items.listener.StorageListener;
import de.aetherion.items.progress.ProgressionService;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

public class AetherionManagerListener implements Listener {

    public static final int HOTBAR_SLOT = 8;

    private static AetherionManagerListener instance;

    private final AetherionManager manager;

    public AetherionManagerListener(AetherionManager manager) {
        this.manager = manager;
        instance = this;
        AetherionItems plugin = AetherionItems.getInstance();
        if (plugin != null) {
            // Robb 2026-12-04: when a lesson wants the Journal, the book in the hotbar itself calls (a gold glow
            // round the cover, from the pack), not only the glint. Kept in step every two seconds.
            Bukkit.getScheduler().runTaskTimer(plugin, this::syncCalls, 60L, 40L);
        }
    }

    /** CustomModelData of the calling cover: {@code CALL_CMD + coverStage} on BOOK (gen_journal_cover.calls). */
    static final int CALL_CMD = 7910;

    /**
     * CustomModelData of the cover for a full bag: {@code FULL_CMD + coverStage} on BOOK (gen_journal_cover.fulls),
     * an ember glow and a lit frame round the whole hotbar slot (Robb 2026-12-04: "wenn storage voll is, journal
     * farblich markieren ... auch den slot ... via TP etwas visuell hervorheben").
     */
    static final int FULL_CMD = 7920;

    /** The cover the book wears now: full bag before a calling lesson before the plain cover. */
    private static int coverBase(Player player) {
        if (player != null && de.aetherion.items.util.FullBagNote.marked(player)) {
            return FULL_CMD;
        }
        return player != null && calling(player) ? CALL_CMD : JournalMenu.COVER_CMD;
    }

    /** True when something in the Journal waits for this player (a tip, or a lesson that names its tile). */
    static boolean calling(Player player) {
        if (player == null) {
            return false;
        }
        if (JournalMenu.itemTip(player) != null) {
            return true;
        }
        try {
            de.aetherion.core.api.QuestProgressAccess quests = de.aetherion.core.api.AetherServices.quests();
            return quests != null && quests.journalCall(player) != null;
        } catch (LinkageError | RuntimeException ex) {
            return false;
        }
    }

    private void syncCalls() {
        if (!de.aetherion.core.api.JournalText.enabled()) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            ItemStack item = player.getInventory().getItem(HOTBAR_SLOT);
            if (item == null || item.getType() != Material.BOOK || !isManagerItem(item)) {
                continue;
            }
            ItemMeta meta = item.getItemMeta();
            int stage = JournalMenu.coverStage(player);
            int want = coverBase(player) + stage;
            if (meta == null || (meta.hasCustomModelData() && meta.getCustomModelData() == want)) {
                continue;
            }
            player.getInventory().setItem(HOTBAR_SLOT, createJournalItem(player));
        }
    }

    /** Soft refresh from Quests (e.g. lesson_manager accepted → glow star). */
    public static void refreshManagerItem(Player player) {
        if (instance != null && player != null) {
            instance.giveManager(player);
        }
    }

    /** Runs one Manager tile's click (its gate hint included) for the Aether Journal's lines. */
    static void runTile(Player player, int slot) {
        if (instance != null && player != null) {
            instance.handleManagerClick(player, slot);
        }
    }

    public ItemStack createManagerItem(Player player) {
        if (de.aetherion.core.api.JournalText.enabled()) {
            return createJournalItem(player);
        }
        ItemStack item = new ItemStack(Material.NETHER_STAR);
        ItemMeta meta = item.getItemMeta();

        if (meta != null) {
            boolean skillsQuest = player != null
                    && de.aetherion.items.util.QuestProgressHook.isQuestActive(player, "lesson_manager");
            boolean petsQuest = !skillsQuest && player != null
                    && de.aetherion.items.util.QuestProgressHook.shouldGuidePetsEquip(player);
            boolean craftQuest = !skillsQuest && !petsQuest && player != null
                    && de.aetherion.items.util.QuestProgressHook.isQuestActive(player, "a_simple_craft");
            boolean spawnTip = !skillsQuest && !petsQuest && !craftQuest && player != null && hasHomesteadMarkerTip(player);
            meta.setDisplayName(skillsQuest || petsQuest || craftQuest || spawnTip
                    ? "§6§l★ Aetherion Manager ★"
                    : "§6§lAetherion Manager");
            if (skillsQuest) {
                meta.setDisplayName("§d§l★ Aetherion Manager ★");
                meta.setLore(List.of(
                        "§d§lQUEST TIP",
                        "§fOpen me → click Skills → learn a node.",
                        "§7Miss Ledger is watching.",
                        "",
                        "§eRecipes §8• §eStats §8• §eSkills",
                        "§eBestiary §8• §eCollection",
                        "",
                        "§eClick to open"
                ));
                meta.addEnchant(org.bukkit.enchantments.Enchantment.UNBREAKING, 1, true);
            } else if (petsQuest) {
                meta.setDisplayName("§d§l★ Aetherion Manager ★");
                meta.setLore(List.of(
                        "§d§lPET TIP",
                        "§fOpen me → Pets (blinking) → Equip.",
                        "§7Lark wants your catch equipped.",
                        "",
                        "§eRecipes §8• §eStats §8• §eSkills",
                        "§eBestiary §8• §eCollection",
                        "§eLoadouts §8• §ePets §8• §eSpawns",
                        "",
                        "§eClick to open"
                ));
                meta.addEnchant(org.bukkit.enchantments.Enchantment.UNBREAKING, 1, true);
            } else if (craftQuest) {
                meta.setDisplayName("§e§l★ Aetherion Manager ★");
                meta.setLore(List.of(
                        "§e§lCRAFT TIP",
                        "§fGreen Recipe Book unlocked in the Manager.",
                        "§7Craft a Mining Pickaxe for the Craftsman.",
                        "",
                        "§eRecipes §8• §eStats §8• §eSkills",
                        "§eBestiary §8• §eCollection",
                        "§eLoadouts §8• §ePets §8• §eSpawns",
                        "",
                        "§eClick to open"
                ));
                meta.addEnchant(org.bukkit.enchantments.Enchantment.UNBREAKING, 1, true);
            } else if (spawnTip) {
                meta.setLore(List.of(
                        "§6§lSPAWN TIP",
                        "§fRight-click the campfire Marker,",
                        "§fthen open Spawns (blinking).",
                        "",
                        "§eRecipes §8• §eStats §8• §eSkills",
                        "§eBestiary §8• §eCollection",
                        "§eLoadouts §8• §ePets §8• §eSpawns",
                        "",
                        "§eClick to open"
                ));
                meta.addEnchant(org.bukkit.enchantments.Enchantment.UNBREAKING, 1, true);
            } else {
                meta.setLore(List.of(
                        "§7Open your central Aetherion hub.",
                        "§7Tabs unlock as you quest.",
                        "",
                        "§eRecipes §8• §eStats §8• §eSkills",
                        "§eBestiary §8• §eCollection",
                        "§eLoadouts §8• §ePets §8• §eSpawns",
                        "",
                        "§eClick to open"
                ));
            }
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            meta.setMaxStackSize(1);
            meta.setCustomModelData(3500);
            meta.getPersistentDataContainer().set(
                    ItemKeys.manager(),
                    PersistentDataType.BYTE,
                    (byte) 1
            );
            item.setItemMeta(meta);
        }

        return item;
    }

    /** The Aether Journal in slot 9: same key as the Nether Star, so every Manager item check still holds. */
    private ItemStack createJournalItem(Player player) {
        ItemStack item = new ItemStack(Material.BOOK);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            String tip = JournalMenu.itemTip(player);
            boolean full = player != null && de.aetherion.items.util.FullBagNote.marked(player);
            String name = player == null ? "§6§lWorn Journal" : JournalMenu.coverName(player);
            if (full) {
                // the name turns ember with the cover
                name = "§c§l" + org.bukkit.ChatColor.stripColor(name);
            }
            meta.setDisplayName(name);
            java.util.List<String> lore = new java.util.ArrayList<>();
            lore.add("§7New chapters appear as you find them.");
            lore.add("§7It writes itself. Mostly.");
            if (full) {
                lore.add("");
                lore.add("§c" + de.aetherion.items.util.FullBagNote.tip(player));
            }
            if (tip != null) {
                lore.add("");
                lore.add(tip);
                meta.setEnchantmentGlintOverride(true);
            }
            lore.add("");
            lore.add("§eRight-click to open §8· /journal");
            meta.setLore(lore);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            meta.setMaxStackSize(1);
            meta.setCustomModelData(coverBase(player) + JournalMenu.coverStage(player));
            meta.getPersistentDataContainer().set(ItemKeys.manager(), PersistentDataType.BYTE, (byte) 1);
            item.setItemMeta(meta);
        }
        return item;
    }

    private static boolean hasHomesteadMarkerTip(Player player) {
        de.aetherion.core.api.HubAccess hub = de.aetherion.core.api.AetherServices.hub();
        return hub != null && hub.hasUnlockItem(player);
    }

    public boolean isManagerItem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }

        return item.getItemMeta()
                .getPersistentDataContainer()
                .has(ItemKeys.manager(), PersistentDataType.BYTE);
    }

    public ItemStack createDungeonMapItem() {
        ItemStack item = new ItemStack(Material.MAP);
        ItemMeta meta = item.getItemMeta();

        if (meta != null) {
            meta.setDisplayName("§5§lDungeon Map");
            meta.setLore(List.of(
                    "§7Floor layout while you are inside.",
                    "§7Chambers, boss and the exit portal.",
                    "",
                    "§eClick to open"
            ));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            meta.setMaxStackSize(1);
            meta.getPersistentDataContainer().set(
                    ItemKeys.manager(),
                    PersistentDataType.BYTE,
                    (byte) 1
            );
            item.setItemMeta(meta);
        }

        return item;
    }

    public void giveManager(Player player) {
        var inventory = player.getInventory();

        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (slot == HOTBAR_SLOT) {
                continue;
            }

            if (isManagerItem(inventory.getItem(slot))) {
                inventory.setItem(slot, null);
            }
        }

        if (isManagerItem(player.getItemOnCursor())) {
            player.setItemOnCursor(null);
        }

        boolean dungeon = player.getWorld() != null && player.getWorld().getName().startsWith("aedun_");
        inventory.setItem(HOTBAR_SLOT, dungeon ? dungeonMapOrFallback(player) : createManagerItem(player));
    }

    private ItemStack dungeonMapOrFallback(Player player) {
        try {
            var plugin = Bukkit.getPluginManager().getPlugin("AetherionDungeons");
            if (plugin != null && plugin.isEnabled()) {
                Object created = plugin.getClass().getMethod("createDungeonMap", Player.class).invoke(plugin, player);
                if (created instanceof ItemStack stack && stack.getType() != Material.AIR) {
                    return stack;
                }
            }
        } catch (Exception ignored) {
        }
        return createDungeonMapItem();
    }

    @EventHandler
    public void onManagerClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        if (event.getInventory().getHolder() instanceof AetherionManagerGUI.Holder) {
            AetherionManagerGUI.stopSkillsBlink(player);
        }
        if (event.getInventory().getHolder() instanceof JournalMenu.Holder) {
            manager.getJournal().stopPulse(player);
            if (event.getReason() == InventoryCloseEvent.Reason.PLAYER) {
                JournalSounds.close(player);
            }
        }
        // Always kill ghost manager on the cursor when any inventory closes.
        if (isManagerItem(player.getItemOnCursor())) {
            player.setItemOnCursor(null);
            giveManager(player);
            player.updateInventory();
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        giveManagerLater(event.getPlayer(), 5L);
        giveManagerLater(event.getPlayer(), 20L);
    }

    @EventHandler
    public void onQuit(org.bukkit.event.player.PlayerQuitEvent event) {
        manager.getJournal().forget(event.getPlayer());
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        giveManagerLater(event.getPlayer(), 5L);
        giveManagerLater(event.getPlayer(), 20L);
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        giveManagerLater(event.getPlayer(), 5L);
        giveManagerLater(event.getPlayer(), 20L);
    }

    private void giveManagerLater(Player player, long delayTicks) {
        Bukkit.getScheduler().runTaskLater(
                AetherionItems.getInstance(),
                () -> {
                    if (player.isOnline()) {
                        giveManager(player);
                    }
                },
                delayTicks
        );
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onInteract(PlayerInteractEvent event) {
        Action action = event.getAction();

        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        if (!isManagerItem(event.getItem())) {
            return;
        }

        if (event.getItem().getType() == Material.FILLED_MAP && !event.getPlayer().isSneaking()) {
            return;
        }

        event.setCancelled(true);
        event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
        event.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY);
        restore(event.getPlayer());
        manager.open(event.getPlayer());
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        if (isManagerItem(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        if (event.getView().getTopInventory().getHolder() instanceof AetherionManagerGUI.Holder) {
            event.setCancelled(true);
            handleManagerClick(player, event.getRawSlot());
            return;
        }

        if (event.getView().getTopInventory().getHolder() instanceof JournalMenu.Holder holder) {
            event.setCancelled(true);
            manager.getJournal().click(player, holder, event.getRawSlot());
            return;
        }

        if (event.getView().getTopInventory().getHolder() instanceof StatsOverviewGUI.Holder) {
            event.setCancelled(true);

            if (event.getRawSlot() == (de.aetherion.core.api.JournalText.enabled()
                    ? StatsOverviewGUI.BACK_SLOT : StatsOverviewGUI.OLD_BACK_SLOT)) {
                manager.back(player, de.aetherion.core.api.JournalPage.Chapter.CHARACTER);
            }

            return;
        }

        // Every Codex page (Collection, Bestiary, Journal, detail, hub) routes through CodexMenus.
        if (event.getView().getTopInventory().getHolder() instanceof de.aetherion.items.codex.CodexView) {
            event.setCancelled(true);
            return;
        }

        ItemStack current = event.getCurrentItem();
        ItemStack cursor = event.getCursor();

        if (isManagerItem(current)) {
            event.setCancelled(true);
            // Clear cursor first — cancelled clicks still leave a client-side ghost star.
            restore(player);
            // Open while another inventory (chest, player inv view, etc.) is open —
            // players often click the hotbar Nether Star without closing first.
            if (event.getClickedInventory() != null
                    && event.getClickedInventory().equals(player.getInventory())
                    && current.getType() != Material.FILLED_MAP) {
                Bukkit.getScheduler().runTask(AetherionItems.getInstance(), () -> {
                    if (player.isOnline()) {
                        manager.open(player);
                    }
                });
            }
            return;
        }

        if (isManagerItem(cursor)) {
            event.setCancelled(true);
            restore(player);
            return;
        }

        if (event.getClick().isKeyboardClick() && event.getHotbarButton() == HOTBAR_SLOT) {
            event.setCancelled(true);
            restore(player);
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof AetherionManagerGUI.Holder
                || event.getView().getTopInventory().getHolder() instanceof JournalMenu.Holder
                || event.getView().getTopInventory().getHolder() instanceof StatsOverviewGUI.Holder
                || event.getView().getTopInventory().getHolder() instanceof de.aetherion.items.codex.CodexView) {
            event.setCancelled(true);
            return;
        }

        if (isManagerItem(event.getOldCursor())) {
            event.setCancelled(true);

            if (event.getWhoClicked() instanceof Player player) {
                restore(player);
            }
        }
    }

    private void handleManagerClick(Player player, int slot) {
        ProgressionService progress = AetherionItems.getInstance() == null
                ? null
                : AetherionItems.getInstance().progress();
        switch (slot) {
            case AetherionManagerGUI.BAZAAR_SLOT -> {
                if (progress != null && !progress.bazaar(player)) {
                    lockedBar(player, progress.hint(player, ProgressionService.Flag.TRADER));
                    return;
                }
                if (NetworkHooks.marketOnMain(player, "bazaar")) {
                    player.closeInventory();
                    return;
                }
                var market = AetherionItems.getInstance().getMarket();
                if (market == null) {
                    player.sendMessage("§cBazaar is not loaded.");
                    return;
                }
                market.openBazaar(player);
            }
            case AetherionManagerGUI.AUCTION_SLOT -> {
                if (progress != null && !progress.auction(player)) {
                    lockedBar(player, progress.hint(player, ProgressionService.Flag.TRADER));
                    return;
                }
                if (NetworkHooks.marketOnMain(player, "ah")) {
                    player.closeInventory();
                    return;
                }
                var market = AetherionItems.getInstance().getMarket();
                if (market == null) {
                    player.sendMessage("§cAuction House is not loaded.");
                    return;
                }
                market.openAuction(player);
            }
            case AetherionManagerGUI.SKILLS_SLOT -> {
                if (progress != null && !progress.skills(player)) {
                    lockedBar(player, progress.hint(player, ProgressionService.Flag.SKILLS));
                    return;
                }
                var pages = AetherionItems.getInstance().getSkillPages();
                if (pages == null) {
                    player.sendMessage("§cSkills are not loaded.");
                    return;
                }
                pages.open(player, de.aetherion.items.skill.tree.SkillPages.Origin.JOURNAL);
            }
            case AetherionManagerGUI.SHOP_SLOT -> {
                var shop = AetherionItems.getInstance().getShardShop();
                if (shop == null) {
                    player.sendMessage("§cShop is not loaded.");
                    return;
                }
                shop.open(player);
            }
            case AetherionManagerGUI.RECIPE_SLOT -> {
                if (progress != null && !progress.recipeBook(player)) {
                    lockedBar(player, progress.hint(player, ProgressionService.Flag.WORKBENCH));
                    return;
                }
                if (manager.getRecipeBookGUI() != null) {
                    manager.getRecipeBookGUI().open(player);
                }
            }
            case AetherionManagerGUI.STATS_SLOT -> manager.getStatsGUI().open(player);
            case AetherionManagerGUI.CODEX_SLOT -> {
                boolean anyBook = progress == null || progress.collection(player) || progress.bestiary(player)
                        || de.aetherion.items.codex.JournalHubGUI.available(player);
                if (!anyBook) {
                    lockedBar(player, progress.collectionHint());
                    return;
                }
                de.aetherion.items.codex.CodexMenus.openHub(player);
            }
            case AetherionManagerGUI.ISLAND_SLOT -> {
                if (!NetworkHooks.islandsAvailable()) {
                    player.sendMessage("§cIslands are not loaded.");
                    return;
                }
                if (progress != null && !progress.island(player)) {
                    lockedBar(player, progress.islandHint());
                    return;
                }
                player.closeInventory();
                player.performCommand("island");
            }
            case AetherionManagerGUI.GUILD_SLOT -> {
                if (!NetworkHooks.islandsAvailable()) {
                    player.sendMessage("§cGuilds are not loaded.");
                    return;
                }
                if (progress != null && !progress.guildJoin(player)) {
                    lockedBar(player, progress.guildJoinHint());
                    return;
                }
                player.closeInventory();
                player.performCommand("guild");
            }
            case AetherionManagerGUI.STORAGE_SLOT -> {
                StorageListener storageListener = AetherionItems.getInstance().getStorageListener();

                if (storageListener != null) {
                    storageListener.openStorage(player);
                }
            }
            case AetherionManagerGUI.STASH_SLOT -> {
                if (progress != null && !progress.has(player, ProgressionService.Flag.STASH)) {
                    lockedBar(player, progress.hint(player, ProgressionService.Flag.STASH));
                    return;
                }
                de.aetherion.items.stash.StashMenu stashMenu = AetherionItems.getInstance().stashMenu();
                if (stashMenu != null) {
                    stashMenu.open(player);
                }
            }
            case AetherionManagerGUI.LOADOUT_SLOT -> {
                LoadoutListener loadoutListener = AetherionItems.getInstance().getLoadoutListener();

                if (loadoutListener != null) {
                    loadoutListener.openLoadoutMenu(player);
                }
            }
            case AetherionManagerGUI.SPAWN_SLOT -> {
                if (!Bukkit.getPluginManager().isPluginEnabled("AetherionHub")) {
                    player.sendMessage("§cSpawn menu is not loaded.");
                    return;
                }
                if (progress != null && !progress.spawns(player)) {
                    lockedBar(player, progress.hint(player, ProgressionService.Flag.SPAWN_UNLOCKER));
                    return;
                }
                player.closeInventory();
                player.performCommand("spawns");
            }
            case AetherionManagerGUI.PETS_SLOT -> {
                if (progress != null && !progress.pets(player)) {
                    lockedBar(player, progress.hint(player, ProgressionService.Flag.PETS));
                    return;
                }
                if (!manager.hasPetMenu()) {
                    player.sendMessage("§cAetherMobs is not loaded.");
                    return;
                }

                manager.openPets(player);
            }
            case AetherionManagerGUI.CRAFT_SLOT -> {
                if (progress != null && !progress.craftingTable(player)) {
                    lockedBar(player, progress.hint(player, ProgressionService.Flag.WORKBENCH));
                    return;
                }
                player.closeInventory();
                Bukkit.getScheduler().runTask(AetherionItems.getInstance(), () ->
                        player.openWorkbench(player.getLocation(), true));
            }
            case AetherionManagerGUI.ANVIL_SLOT -> {
                if (progress != null && !progress.anvil(player)) {
                    lockedBar(player, progress.hint(player, ProgressionService.Flag.ANVIL));
                    return;
                }
                de.aetherion.items.util.QuestProgressHook.noteUsed(player, "AETHER_ANVIL");
                player.closeInventory();
                Bukkit.getScheduler().runTask(AetherionItems.getInstance(), () ->
                        de.aetherion.items.menu.BoosterSocketMenu.open(player));
            }
            default -> {
            }
        }
    }

    /**
     * Puts the Journal back on its slot after a cancelled click. Only a Journal on the cursor is cleared: until
     * 2026-12-05 this wiped whatever the cursor held, so an item dragged onto the Journal's slot was deleted
     * (Vlad lost a blueprint that way). The click is cancelled, so the dragged item simply stays on the cursor.
     */
    private void restore(Player player) {
        if (isManagerItem(player.getItemOnCursor())) {
            player.setItemOnCursor(null);
        }
        giveManager(player);
        player.updateInventory();
    }

    /** A locked tile says why in the action bar (chat rule, 2026-11-27); the tile's own lore says it too. */
    private static void lockedBar(Player player, String hint) {
        if (player == null || hint == null || hint.isBlank()) {
            return;
        }
        ActionBarLane.show(player, net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection()
                .deserialize(hint));
        player.playSound(player.getLocation(), org.bukkit.Sound.BLOCK_IRON_TRAPDOOR_CLOSE, 0.5f, 0.8f);
    }
}
