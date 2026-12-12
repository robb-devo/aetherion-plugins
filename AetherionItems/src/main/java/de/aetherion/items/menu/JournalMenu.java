package de.aetherion.items.menu;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.ChromePage;
import de.aetherion.core.api.IslandAccess;
import de.aetherion.core.api.JournalPage.Chapter;
import de.aetherion.core.api.JournalPage.Ink;
import de.aetherion.core.api.JournalPage.Look;
import de.aetherion.core.api.JournalPage;
import de.aetherion.core.api.QuestProgressAccess;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.codex.CodexRewards;
import de.aetherion.items.core.ItemKeys;
import de.aetherion.items.guide.GuideAdvice;
import de.aetherion.items.progress.ProgressionService;
import de.aetherion.items.util.GuiIcons;
import de.aetherion.items.util.GuiItems;
import de.aetherion.items.util.QuestProgressHook;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.command.Command;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The Aether Journal: the Manager as a book ({@code journal.enabled} in config.yml, off = the old Nether Star
 * Manager). Nine chapters behind silk ribbons in row 0; each chapter is one open spread of at most eight lines
 * (rows 1..4, left and right page), drawn into the inventory title by {@link JournalPage}. Chapters appear along
 * the unlock gates the Manager already had, so the book grows with the player; the one that opens next shows as
 * a pale ribbon. The tiles keep their Manager actions and gate hints ({@link AetherionManagerListener#runTile}).
 *
 * <p>Tutorial texts point here through {@link de.aetherion.core.api.JournalText} ("Journal › Character ›
 * Skills"); the chapter of every tile below must match the chapter there.
 */
public final class JournalMenu {

    private static final int BACK_SLOT = 45;
    private static final int TOOLTIP_WIDTH = 36;
    /**
     * True while a German reader's page is written: {@link #wrap} translates the whole sentence before it breaks it
     * into lines (2026-11-29: the tile texts stayed English, the dictionary knows sentences, not their pieces).
     */
    private static final ThreadLocal<Boolean> GERMAN_PAGE = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private final AetherionManager manager;
    private final Map<UUID, Bookmark> bookmarks = new ConcurrentHashMap<>();
    private final Map<UUID, BukkitTask> pulses = new ConcurrentHashMap<>();

    private record Bookmark(Chapter chapter, long at) {
    }

    JournalMenu(AetherionManager manager) {
        this.manager = manager;
    }

    /* =========================================================
     * Chapters and tiles
     * ========================================================= */

    static String name(Chapter chapter) {
        return switch (chapter) {
            case TODAY -> "Today";
            case CHARACTER -> "Character";
            case JOURNEY -> "Journey";
            case ATLAS -> "Atlas";
            case WORKSHOP -> "Workshop";
            case MARKET -> "Market";
            case CODEX -> "Codex";
            case COMPANY -> "Company";
            case SETTINGS -> "Settings";
        };
    }

    private static String blurb(Chapter chapter) {
        return switch (chapter) {
            case TODAY -> "What to do now, what waits for you, where you stand.";
            case CHARACTER -> "Stats, skills, pets, storage, loadouts.";
            case JOURNEY -> "Your quests; the Codex, the Handbook, the guide and the talk log.";
            case ATLAS -> "Teleports, dungeons and the isles' journals.";
            case WORKSHOP -> "Crafting, recipes and the anvil; Shop, Bazaar and Auction House.";
            case MARKET -> "Shop, Bazaar and Auction House.";
            case CODEX -> "Collection, Bestiary, bosses and milestones.";
            case COMPANY -> "Party, friends, island and guild.";
            case SETTINGS -> "Language, talk mode, ground arrows; reports.";
        };
    }

    private static ChromePage.Theme theme(Chapter chapter) {
        return JournalPage.theme(chapter);
    }

    /** Manager tiles by chapter. Labels are the names the tutorial texts use (JournalText's line names). */
    private enum Tile {
        STATS(AetherionManagerGUI.STATS_SLOT, "Stats", Material.EXPERIENCE_BOTTLE, Chapter.CHARACTER,
                "Your level, gear and active stats."),
        SKILLS(AetherionManagerGUI.SKILLS_SLOT, "Skills", Material.NETHERITE_SCRAP, Chapter.CHARACTER,
                "Your skills and their trees. Levels give points; spend them on nodes."),
        PETS(AetherionManagerGUI.PETS_SLOT, "Pets", Material.LEAD, Chapter.CHARACTER,
                "Your caught pets and the Aetherlex, their encyclopedia. Equip one: they add stats, quietly."),
        STORAGE(AetherionManagerGUI.STORAGE_SLOT, "Storage", Material.ENDER_CHEST, Chapter.CHARACTER,
                "Your personal storage. Extra pages for the pack rat."),
        LOADOUTS(AetherionManagerGUI.LOADOUT_SLOT, "Loadouts", Material.ARMOR_STAND, Chapter.CHARACTER,
                "Save and swap armour sets."),
        SHOP(AetherionManagerGUI.SHOP_SLOT, "Shop", Material.AMETHYST_SHARD, Chapter.MARKET,
                "Spend Aether Crystals. Always open."),
        BAZAAR(AetherionManagerGUI.BAZAAR_SLOT, "Bazaar", Material.CHEST, Chapter.MARKET,
                "Player listings for resources. The trader buys them too."),
        AUCTION(AetherionManagerGUI.AUCTION_SLOT, "Auction", Material.GOLD_BLOCK, Chapter.MARKET,
                "Auction House: gear and tools, buyout listings."),
        TELEPORTS(AetherionManagerGUI.SPAWN_SLOT, "Teleports", Material.COMPASS, Chapter.ATLAS,
                "Every camp you have walked into, one click away. Boss quests unlock more."),
        CODEX(AetherionManagerGUI.CODEX_SLOT, "Codex", Material.WRITABLE_BOOK, Chapter.CODEX,
                "Collection, Bestiary, bosses and milestones in one book."),
        CRAFTING(AetherionManagerGUI.CRAFT_SLOT, "Crafting", Material.CRAFTING_TABLE, Chapter.WORKSHOP,
                "A portable workbench."),
        RECIPES(AetherionManagerGUI.RECIPE_SLOT, "Recipes", Material.KNOWLEDGE_BOOK, Chapter.WORKSHOP,
                "The Recipe Book: every Aetherion recipe."),
        ANVIL(AetherionManagerGUI.ANVIL_SLOT, "Anvil", Material.ANVIL, Chapter.WORKSHOP,
                "Socket boosters into your gear: item on top, boosters below. Swap any time."),
        ISLAND(AetherionManagerGUI.ISLAND_SLOT, "Island", Material.GRASS_BLOCK, Chapter.COMPANY,
                "Your private island: a click takes you home. Without one, the island menu opens."),
        GUILD(AetherionManagerGUI.GUILD_SLOT, "Guild", Material.YELLOW_BANNER, Chapter.COMPANY,
                "Shared island, invites, ranks and guild quarries: the guild menu.");

        final int slot;
        final String label;
        final Material icon;
        final Chapter chapter;
        final String about;

        Tile(int slot, String label, Material icon, Chapter chapter, String about) {
            this.slot = slot;
            this.label = label;
            this.icon = icon;
            this.chapter = chapter;
            this.about = about;
        }

        static Tile bySlot(int slot) {
            for (Tile tile : values()) {
                if (tile.slot == slot) {
                    return tile;
                }
            }
            return null;
        }
    }

    /** How a tile reads today. */
    private enum State { OPEN, NEXT, LOCKED, LATER, HIDDEN }

    /** The one thing a lesson wants opened: its line glows, its ribbon sparks, Today points at it. */
    private record Guide(Tile tile, String tip) {
    }

    /* =========================================================
     * Everything one open needs, read once
     * ========================================================= */

    private final class Read {
        final Player player;
        final ProgressionService progress;
        final Map<Integer, AetherionManagerGUI.Gate> gates = new HashMap<>();
        final AetherionManagerGUI.Gate next;
        final EnumSet<Chapter> visible = EnumSet.noneOf(Chapter.class);
        final Chapter nextChapter;
        final int seen;
        final Guide guide;
        final List<QuestProgressAccess.JournalQuest> quests;

        Read(Player player) {
            this.player = player;
            AetherionItems plugin = AetherionItems.getInstance();
            this.progress = plugin == null ? null : plugin.progress();
            AetherionManagerGUI.Gate first = null;
            for (AetherionManagerGUI.Gate gate : manager.getGui().gates(player, progress)) {
                gates.put(gate.slot(), gate);
                if (!gate.open() && first == null) {
                    first = gate;
                }
            }
            this.next = first;

            visible.add(Chapter.TODAY);
            visible.add(Chapter.CHARACTER);
            visible.add(Chapter.JOURNEY);
            visible.add(Chapter.MARKET);
            visible.add(Chapter.SETTINGS);
            boolean hub = Bukkit.getPluginManager().isPluginEnabled("AetherionHub");
            if (progress == null || (hub ? state(Tile.TELEPORTS) == State.OPEN : anyCommand(ATLAS_LINES))) {
                visible.add(Chapter.ATLAS);
            }
            if (state(Tile.CRAFTING) == State.OPEN || state(Tile.RECIPES) == State.OPEN
                    || state(Tile.ANVIL) == State.OPEN) {
                visible.add(Chapter.WORKSHOP);
            }
            if (AetherionManagerGUI.codexOpen(player, progress)) {
                visible.add(Chapter.CODEX);
            }
            if (companyOpen()) {
                visible.add(Chapter.COMPANY);
            }
            Tile nextTile = next == null ? null : Tile.bySlot(next.slot());
            Chapter nextHome = nextTile == null ? null : JournalPage.spread(nextTile.chapter);
            this.nextChapter = nextHome != null && !shown(nextHome) ? nextHome : null;

            PersistentDataContainer data = player.getPersistentDataContainer();
            NamespacedKey key = ItemKeys.key("journal_seen");
            Integer stored = data.get(key, PersistentDataType.INTEGER);
            if (stored == null) {
                // The first open finds the book as it is: only what opens later is new.
                stored = mask(visible);
                data.set(key, PersistentDataType.INTEGER, stored);
            }
            this.seen = stored;
            this.guide = findGuide();
            QuestProgressAccess access = AetherServices.quests();
            List<QuestProgressAccess.JournalQuest> list = access == null ? null : access.journalQuests(player);
            this.quests = list == null ? List.of() : list;
        }

        State state(Tile tile) {
            switch (tile) {
                case PETS -> {
                    if (!manager.hasPetMenu()) {
                        return State.HIDDEN;
                    }
                }
                case TELEPORTS -> {
                    if (!Bukkit.getPluginManager().isPluginEnabled("AetherionHub")) {
                        return State.HIDDEN;
                    }
                }
                case ISLAND, GUILD -> {
                    if (!NetworkHooks.islandsAvailable()) {
                        return State.HIDDEN;
                    }
                }
                default -> {
                }
            }
            AetherionManagerGUI.Gate gate = gates.get(tile.slot);
            if (gate == null || gate.open()) {
                return State.OPEN;
            }
            if (next != null && gate.group().equals(next.group())) {
                return State.NEXT;
            }
            return tile == Tile.ISLAND || tile == Tile.GUILD ? State.LATER : State.LOCKED;
        }

        String hint(Tile tile) {
            AetherionManagerGUI.Gate gate = gates.get(tile.slot);
            return gate == null || gate.hint() == null ? "§7Not open yet." : gate.hint();
        }

        /** True when this spread is in the book: the chapter itself or one it took in is open. */
        boolean shown(Chapter spread) {
            for (Chapter chapter : visible) {
                if (JournalPage.spread(chapter) == spread) {
                    return true;
                }
            }
            return false;
        }

        /** The seen-bits of a spread: its own chapter's and those of the open chapters written on it. */
        int bits(Chapter spread) {
            int out = 0;
            for (Chapter chapter : visible) {
                if (JournalPage.spread(chapter) == spread) {
                    out |= bit(chapter);
                }
            }
            return out;
        }

        /** A spread is new while something written on it has not been looked at. */
        boolean isNew(Chapter spread) {
            return (bits(spread) & ~seen) != 0;
        }

        Chapter firstNew() {
            for (Chapter chapter : Chapter.values()) {
                if (JournalPage.column(chapter) >= 0 && isNew(chapter)) {
                    return chapter;
                }
            }
            return null;
        }

        /** A ribbon's look; null for a chapter without a ribbon and for one not in the book yet. */
        Look look(Chapter chapter, Chapter active) {
            if (JournalPage.column(chapter) < 0) {
                return null;
            }
            if (chapter == active) {
                return Look.ACTIVE;
            }
            if (shown(chapter)) {
                return isNew(chapter) || (guide != null && JournalPage.spread(guide.tile().chapter) == chapter)
                        ? Look.NEW : Look.OPEN;
            }
            return chapter == nextChapter ? Look.NEXT : null;
        }

        private boolean companyOpen() {
            if (progress == null || state(Tile.ISLAND) == State.OPEN || state(Tile.GUILD) == State.OPEN) {
                return true;
            }
            // Party and friends wait until the harbour lets go of the player (orientation stamped).
            QuestProgressAccess quests = AetherServices.quests();
            return quests == null || quests.isQuestCompleted(player, "orientation");
        }

        private Guide findGuide() {
            // A lesson that names its tile itself (the tutorial isle: Hilde's skill tree, Wren's pet) comes first.
            QuestProgressAccess.JournalCall call = null;
            QuestProgressAccess quests = AetherServices.quests();
            try {
                call = quests == null ? null : quests.journalCall(player);
            } catch (LinkageError | RuntimeException ignored) {
                // an older quest service
            }
            if (call != null && call.tile() != null) {
                for (Tile tile : Tile.values()) {
                    if (tile.name().equalsIgnoreCase(call.tile()) && state(tile) == State.OPEN) {
                        return new Guide(tile, call.tip() == null ? "" : call.tip());
                    }
                }
            }
            if (state(Tile.STORAGE) == State.OPEN && de.aetherion.items.util.FullBagNote.marked(player)) {
                return new Guide(Tile.STORAGE, de.aetherion.items.util.FullBagNote.tip(player));
            }
            if (state(Tile.SKILLS) == State.OPEN
                    && QuestProgressHook.isQuestActive(player, AetherionManagerGUI.SKILLS_QUEST_ID)) {
                return new Guide(Tile.SKILLS, "Miss Ledger wants one node learned: pick a skill and click its first node.");
            }
            if (state(Tile.PETS) == State.OPEN && QuestProgressHook.shouldGuidePetsEquip(player)) {
                return new Guide(Tile.PETS, "Lark wants your catch equipped: open Pets and equip it.");
            }
            if (state(Tile.RECIPES) == State.OPEN
                    && QuestProgressHook.isQuestActive(player, AetherionManagerGUI.CRAFT_QUEST_ID)) {
                return new Guide(Tile.RECIPES, "Find the Mining Pickaxe (2nd recipe): Simple Pickaxe in the middle, coal around it.");
            }
            if (state(Tile.TELEPORTS) == State.OPEN && AetherionManagerGUI.hasHomesteadMarker(player)) {
                return new Guide(Tile.TELEPORTS, "Right-click the campfire Marker, then set your camp in Teleports.");
            }
            return null;
        }
    }

    private static int bit(Chapter chapter) {
        return 1 << chapter.ordinal();
    }

    private static int mask(EnumSet<Chapter> chapters) {
        int out = 0;
        for (Chapter chapter : chapters) {
            out |= bit(chapter);
        }
        return out;
    }

    /* =========================================================
     * Opening
     * ========================================================= */

    /**
     * The book as the hotbar item opens it: always on Today (Robb 2026-12-05 and again 2026-12-06: "ich sagte doch,
     * man öffnet das journal, und man is auf today"). Until now a new chapter, a lesson's chapter or the page the
     * book was left on came first. Today itself points at what a lesson wants and at what is new.
     */
    public void open(Player player) {
        if (player == null) {
            return;
        }
        open(player, Chapter.TODAY, new Read(player));
    }

    /** Turns straight to {@code chapter} (Today when it is not in the book yet). */
    public void open(Player player, Chapter chapter) {
        if (player != null) {
            open(player, chapter, new Read(player));
        }
    }

    /**
     * Back from a sub-menu: the chapter the player came from (the bookmark, even while a lesson glows), else the
     * book as the hotbar item opens it.
     */
    public void back(Player player) {
        if (player == null) {
            return;
        }
        Bookmark mark = bookmarks.get(player.getUniqueId());
        if (mark != null) {
            open(player, mark.chapter());
            return;
        }
        open(player);
    }

    /** Lays the bookmark on {@code home}: the next {@link #back} opens that chapter's spread. */
    public void bookmark(Player player, Chapter home) {
        if (player != null && home != null) {
            bookmarks.put(player.getUniqueId(), new Bookmark(JournalPage.spread(home), System.currentTimeMillis()));
        }
    }

    private void open(Player player, Chapter chapter, Read read) {
        // a chapter without a ribbon (Market, Codex) opens the spread it is written on
        chapter = chapter == null ? Chapter.TODAY : JournalPage.spread(chapter);
        if (!read.shown(chapter)) {
            chapter = Chapter.TODAY;
        }
        boolean fresh = read.isNew(chapter);
        if (fresh) {
            player.getPersistentDataContainer().set(ItemKeys.key("journal_seen"), PersistentDataType.INTEGER,
                    read.seen | read.bits(chapter));
        }
        Holder holder = new Holder(chapter);
        List<Entry> entries;
        GERMAN_PAGE.set(AetherServices.german(player));
        try {
            entries = pack(entries(read, chapter));
        } finally {
            GERMAN_PAGE.set(Boolean.FALSE);
        }

        Map<Chapter, Look> ribbons = new EnumMap<>(Chapter.class);
        for (Chapter each : Chapter.values()) {
            Look look = each == chapter ? Look.ACTIVE : read.look(each, chapter);
            if (look != null) {
                ribbons.put(each, look);
            }
        }
        int strong = -1;
        // The one line a lesson wants opened: the call ring round its icon (2026-11-29, Robb: really visible,
        // from our own pack, not only the glint).
        int called = -1;
        boolean german = AetherServices.german(player);
        List<JournalPage.Line> lines = new ArrayList<>();
        for (Entry entry : entries) {
            lines.add(new JournalPage.Line(entry.row(), entry.right(),
                    german ? JournalDe.t(entry.label()) : entry.label(), entry.ink()));
            if (entry.strong() && strong < 0) {
                strong = JournalPage.slot(entry.row(), entry.right());
            }
            if (entry.pulse() && called < 0) {
                called = JournalPage.slot(entry.row(), entry.right());
            }
        }
        Inventory inventory = Bukkit.createInventory(holder, 54,
                JournalPage.title(theme(chapter), "Journal · " + (german ? JournalDe.t(name(chapter)) : name(chapter)),
                        ribbons, strong, called, lines));
        ItemStack spacer = GuiIcons.spacer();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, spacer.clone());
        }
        ribbons(read, chapter, ribbons, inventory, holder);
        int pulse = -1;
        for (Entry entry : entries) {
            int first = JournalPage.slot(entry.row(), entry.right());
            inventory.setItem(first, entry.icon());
            ItemStack carrier = carrier(entry.icon());
            for (int i = 1; i <= 3; i++) {
                inventory.setItem(first + i, carrier.clone());
            }
            if (entry.action() != null) {
                for (int i = 0; i <= 3; i++) {
                    holder.actions.put(first + i, entry.action());
                }
            }
            if (entry.pulse() && pulse < 0) {
                pulse = first;
            }
        }
        boolean today = chapter == Chapter.TODAY;
        List<String> backLore = today ? List.<String>of() : List.of("§8Or pick a ribbon along the top.");
        inventory.setItem(BACK_SLOT, carrier(today ? "§7Close the journal" : "§e‹ Back to Today", backLore));
        Runnable back = today ? () -> {
            JournalSounds.close(player);
            player.closeInventory();
        } : () -> turn(player, Chapter.TODAY);
        holder.actions.put(BACK_SLOT, back);
        if (german) {
            for (ItemStack item : inventory.getContents()) {
                JournalDe.localize(item);
            }
        }

        stopPulse(player);
        // Turning a ribbon inside the open book, or taking the book out of the hotbar (or back from a sub-menu).
        Inventory before = player.getOpenInventory().getTopInventory();
        boolean turning = before.getHolder() instanceof Holder;
        if (before.getHolder() instanceof Holder was && was.chapter != chapter
                && de.aetherion.core.api.PageMotion.active()) {
            stage(player, inventory, before, JournalPage.column(chapter) >= JournalPage.column(was.chapter));
        }
        player.openInventory(inventory);
        bookmarks.put(player.getUniqueId(), new Bookmark(chapter, System.currentTimeMillis()));
        if (fresh) {
            JournalSounds.reveal(player);
            String freshLine = "✦ New chapter in your journal: " + name(chapter);
            ActionBarLane.show(player, net.kyori.adventure.text.Component.text(german ? JournalDe.t(freshLine) : freshLine,
                    net.kyori.adventure.text.format.NamedTextColor.GOLD));
        } else {
            if (turning) {
                JournalSounds.turn(player, chapter.ordinal());
            } else {
                JournalSounds.open(player, coverStage(player));
            }
            Chapter guided = read.guide == null ? null : JournalPage.spread(read.guide.tile().chapter);
            if (read.guide != null && (today || chapter == guided)) {
                String glowing = "→ " + name(guided) + " › " + read.guide.tile().label + " is glowing";
                ActionBarLane.show(player, net.kyori.adventure.text.Component.text(german ? JournalDe.t(glowing) : glowing,
                        net.kyori.adventure.text.format.NamedTextColor.LIGHT_PURPLE));
            }
        }
        if (pulse >= 0) {
            startPulse(player, holder, inventory, pulse);
        }
    }

    /**
     * A ribbon turns the page ({@link de.aetherion.core.api.PageMotion}: a sheet swings over from one page to the
     * other), and the client draws items over everything a title can draw. So the line icons follow the sheet:
     * the page it leaves is bare until the sheet has uncovered its icon column, the page it lands on keeps its old
     * icons (mute: no tooltip) until the sheet lies on it. Ticks: tools/journal_anim.py STAGE_TICKS.
     */
    private void stage(Player player, Inventory inventory, Inventory before, boolean forward) {
        AetherionItems plugin = AetherionItems.getInstance();
        if (plugin == null || before.getSize() != inventory.getSize()) {
            return;
        }
        int leaves = forward ? 5 : 0;
        int lands = forward ? 0 : 5;
        Map<Integer, ItemStack> uncovered = new HashMap<>();
        Map<Integer, ItemStack> landed = new HashMap<>();
        ItemStack spacer = GuiIcons.spacer();
        for (int row = 1; row <= 4; row++) {
            uncovered.put(9 * row + leaves, inventory.getItem(9 * row + leaves));
            landed.put(9 * row + lands, inventory.getItem(9 * row + lands));
            inventory.setItem(9 * row + leaves, spacer.clone());
            ItemStack old = before.getItem(9 * row + lands);
            ItemStack mute = old == null ? spacer.clone() : old.clone();
            ItemMeta meta = mute.getItemMeta();
            if (meta != null) {
                meta.setHideTooltip(true);
                meta.setEnchantmentGlintOverride(false);
                mute.setItemMeta(meta);
            }
            inventory.setItem(9 * row + lands, mute);
        }
        int[] ticks = JournalArt.stageTicks(forward);
        Bukkit.getScheduler().runTaskLater(plugin, () -> place(player, inventory, uncovered), ticks[0]);
        Bukkit.getScheduler().runTaskLater(plugin, () -> place(player, inventory, landed), ticks[1]);
    }

    private static void place(Player player, Inventory inventory, Map<Integer, ItemStack> items) {
        if (player.isOnline() && player.getOpenInventory().getTopInventory() == inventory) {
            items.forEach(inventory::setItem);
        }
    }

    /** A ribbon or Back: flip the page in place. */
    private void turn(Player player, Chapter chapter) {
        open(player, chapter, new Read(player));
    }

    private void ribbons(Read read, Chapter active, Map<Chapter, Look> ribbons, Inventory inventory, Holder holder) {
        for (Map.Entry<Chapter, Look> ribbon : ribbons.entrySet()) {
            Chapter chapter = ribbon.getKey();
            int slot = JournalPage.column(chapter);
            if (slot < 0) {
                continue;
            }
            List<String> lore = new ArrayList<>();
            String title;
            switch (ribbon.getValue()) {
                case ACTIVE -> title = "§6" + name(chapter) + " §8· this page";
                case NEW -> title = "§6" + name(chapter) + (read.isNew(chapter) ? " §c✦ new" : " §d✦ glowing");
                case NEXT -> title = "§8" + name(chapter) + " · not written yet";
                default -> title = "§6" + name(chapter);
            }
            if (ribbon.getValue() == Look.NEXT) {
                Tile tile = read.next == null ? null : Tile.bySlot(read.next.slot());
                lore.add("§7The next chapter to open.");
                if (tile != null) {
                    lore.add("");
                    lore.addAll(wrap(read.hint(tile), "§7"));
                }
                inventory.setItem(slot, carrier(title, lore));
                holder.actions.put(slot, () -> locked(read.player, tile == null ? null : read.hint(tile)));
                continue;
            }
            lore.addAll(wrap(blurb(chapter), "§7"));
            if (ribbon.getValue() != Look.ACTIVE) {
                lore.add("");
                lore.add("§eClick to turn here");
            }
            inventory.setItem(slot, carrier(title, lore));
            if (chapter != active) {
                holder.actions.put(slot, () -> turn(read.player, chapter));
            }
        }
    }

    /* =========================================================
     * Pages
     * ========================================================= */

    /** One line of a page: where, what it says, its tooltip icon and what a click does. */
    private record Entry(int row, boolean right, String label, Ink ink, ItemStack icon, Runnable action,
                         boolean strong, boolean pulse) {
    }

    /**
     * Commands a chapter lists when this server has them: label, command line, its journal picture (or a Manager
     * icon by material when {@code icon} is null), tooltip.
     */
    private record Cmd(String label, String command, JournalIcon icon, Material material, String about) {
        Cmd(String label, String command, JournalIcon icon, String about) {
            this(label, command, icon, null, about);
        }

        ItemStack item(String name, List<String> lore) {
            return icon != null ? icon.item(name, lore) : ManagerIcons.apply(GuiItems.named(material, name, lore));
        }
    }

    /** The Lullveins page shows once the player has been down there (AetherionMining marks them). */
    private static final String LULLVEINS = "Lullveins";
    private static final NamespacedKey LULL_SEEN = NamespacedKey.fromString("aetherionmining:lull_seen");

    private static final List<Cmd> ATLAS_LINES = List.of(
            new Cmd("Dungeons", "dhub", JournalIcon.DUNGEONS, "The dungeon hub, from anywhere."),
            new Cmd("Exile", "exile", JournalIcon.EXILE, "Cross to the exile island, or come back."),
            new Cmd("Capital", "capital", JournalIcon.CAPITAL, "Back to the Capital, once you have been there."));
    private static final List<Cmd> ISLE_JOURNALS = List.of(
            new Cmd("Grove", "grove", JournalIcon.GROVE, "Foraging Isle: journal, tour and wayfinder."),
            new Cmd("Mine Isle", "mineisle", JournalIcon.MINE_ISLE, "Mining Isle: journal, compass and crew tour."),
            new Cmd("Origin", "origin", JournalIcon.ORIGIN, "Origin Journal: districts, glowcaps, bells, skyways."),
            new Cmd(LULLVEINS, "lullveins journal", null, Material.AMETHYST_SHARD,
                    "The Lullveins: what to do down there in three steps, your finds and your drill."));

    private static boolean hidden(Player player, Cmd cmd) {
        return LULLVEINS.equals(cmd.label()) && (LULL_SEEN == null
                || !player.getPersistentDataContainer().has(LULL_SEEN, PersistentDataType.BYTE));
    }

    /** The road tile from Quests (skill strands), or null before Ledger's stamp or without Quests. */
    private static QuestProgressAccess.StrandTile strandTile(Player player) {
        QuestProgressAccess quests = AetherServices.quests();
        try {
            return quests == null ? null : quests.strandTile(player);
        } catch (LinkageError | RuntimeException ignored) {
            return null;
        }
    }

    /** The Handbook (a written book): how every system works, and the player's path. */
    private static final Cmd HANDBOOK = new Cmd("Handbook", "handbook", null, Material.BOOK,
            "How everything works, and your path.");

    private List<Entry> entries(Read read, Chapter chapter) {
        List<Entry> out = new ArrayList<>();
        switch (chapter) {
            case TODAY -> today(read, out);
            case CHARACTER -> {
                // left: who you are and who walks with you; right: what you carry. The Aetherlex is a tab of Pets
                // (docs/journal/STRUCTURE.md: one home per thing).
                tile(read, out, 1, false, Tile.STATS);
                tile(read, out, 2, false, Tile.SKILLS);
                tile(read, out, 3, false, Tile.PETS);
                tile(read, out, 1, true, Tile.STORAGE);
                tile(read, out, 2, true, Tile.LOADOUTS);
            }
            case JOURNEY -> journey(read, out);
            case ATLAS -> {
                tile(read, out, 1, false, Tile.TELEPORTS);
                commands(read, out, false, ATLAS_LINES, 2);
                commands(read, out, true, ISLE_JOURNALS, 1);
            }
            case WORKSHOP, MARKET -> {
                // one spread since 2026-12-09: making on the left page, trading on the right
                tile(read, out, 1, false, Tile.CRAFTING);
                tile(read, out, 2, false, Tile.RECIPES);
                tile(read, out, 3, false, Tile.ANVIL);
                tile(read, out, 1, true, Tile.SHOP);
                tile(read, out, 2, true, Tile.BAZAAR);
                tile(read, out, 3, true, Tile.AUCTION);
            }
            case CODEX -> journey(read, out);
            case COMPANY -> {
                commands(read, out, false, List.of(
                        new Cmd("Party", "party", JournalIcon.PARTY, "Make or manage a party."),
                        new Cmd("Friends", "friend", JournalIcon.FRIENDS, "Friends list, visits and guild invites.")), 1);
                tile(read, out, 1, true, Tile.ISLAND);
                if (read.state(Tile.ISLAND) == State.OPEN) {
                    commands(read, out, true, List.of(new Cmd("Isle menu", "island menu", JournalIcon.ISLE_MENU,
                            "Your island's menu: quarries, friends, land and biome.")), 2);
                }
                tile(read, out, 3, true, Tile.GUILD);
            }
            case SETTINGS -> {
                // left: what you set; right: what you send to the team, and the staff's doors
                commands(read, out, false, List.of(
                        new Cmd("Language", "language", JournalIcon.LANGUAGE, "Quest and hint language."),
                        new Cmd("Talk mode", "npctalk", JournalIcon.TALK_MODE, "Bubbles and reply chips, or classic chat."),
                        new Cmd("Ground arrows", "arrows", null, Material.MAGENTA_DYE,
                                "The magenta arrows on the way to your hint: on or off.")), 1);
                commands(read, out, true, List.of(
                        new Cmd("Report", "report", JournalIcon.REPORT, "Send a bug report to the team."),
                        new Cmd("Checklist", "checklist", JournalIcon.CHECKLIST, "The beta checklist."),
                        new Cmd("Dev menu", "devmenu", null, Material.COMMAND_BLOCK, "Staff: the Aetherion DEV chest."),
                        new Cmd("Raid ban", "raidban", JournalIcon.RAID_BAN, "Staff: the anti bot-raid menu.")), 1);
            }
        }
        return out;
    }

    private void today(Read read, List<Entry> out) {
        Player player = read.player;
        GuideAdvice.Result advice = GuideAdvice.next(player);
        QuestProgressAccess.JournalQuest focus = read.quests.isEmpty() ? null : read.quests.get(0);
        IslandAccess.IslandGoal island = islandGoal(player);
        boolean strong = read.guide == null;

        // Left page, line 1: the one thing to do now. The quest's step, else the island's goal, else a tip.
        if (focus != null) {
            out.add(questLine(read, 1, focus, advice, strong));
        } else if (island != null) {
            out.add(islandLine(player, 1, island, strong));
        } else {
            out.add(tipLine(player, advice, strong));
        }

        // Line 2: what else wants you. A lesson's glowing tile, a new chapter, turn-ins, rewards, the island.
        if (read.guide != null) {
            Tile tile = read.guide.tile();
            List<String> guide = new ArrayList<>();
            guide.add("§d§lQUEST TIP");
            guide.addAll(wrap(read.guide.tip(), "§f"));
            guide.add("");
            Chapter where = JournalPage.spread(tile.chapter);
            guide.add("§7In §f" + name(where) + " › " + tile.label);
            guide.add("§eClick to turn there");
            out.add(new Entry(2, false, tile.label, Ink.INK, glow(icon(tile.icon, "§d" + tile.label, guide, true)),
                    () -> turn(player, where), true, true));
        } else if (read.firstNew() != null) {
            Chapter fresh = read.firstNew();
            out.add(new Entry(2, false, name(fresh), Ink.FRESH,
                    JournalIcon.CHAPTER.item("§c✦ New chapter: §6" + name(fresh),
                            withClick(wrap(blurb(fresh), "§7"), "§eClick to turn there")),
                    () -> turn(player, fresh), false, false));
        } else {
            List<String> ready = new ArrayList<>();
            for (QuestProgressAccess.JournalQuest quest : read.quests) {
                if (quest.ready() && quest != focus) {
                    ready.add("§a✔ §f" + quest.title() + (quest.where() == null ? "" : " §8· §7" + quest.where()));
                }
            }
            int claims = read.visible.contains(Chapter.CODEX) ? CodexRewards.claimableTotal(player) : 0;
            if (!ready.isEmpty()) {
                int count = ready.size();
                ready.add(0, "§7Done. Bring these back:");
                ready.add("");
                ready.add("§eClick for your Journey");
                out.add(new Entry(2, false, "Turn in " + count, Ink.AMBER,
                        glow(JournalIcon.QUEST_READY.item("§eReady to turn in", ready)),
                        () -> turn(player, Chapter.JOURNEY), false, false));
            } else if (claims > 0) {
                out.add(new Entry(2, false, "Claim " + claims, Ink.AMBER,
                        glow(JournalIcon.CLAIM.item("§6" + claims + (claims == 1 ? " reward" : " rewards") + " to claim",
                                withClick(wrap("Collection, Bestiary and skill seals have tiers waiting for you.",
                                        "§7"), "§eClick to open the Codex"))),
                        () -> point(player, Chapter.JOURNEY, AetherionManagerGUI.CODEX_SLOT), false, false));
            } else if (focus != null && island != null) {
                out.add(islandLine(player, 2, island, false));
            }
        }

        // After Ledger's stamp the road (skill strand) takes the third line: its name, its step, and a click to
        // switch it. Before it, what opens next stands there.
        QuestProgressAccess.StrandTile strand = strandTile(player);
        Tile nextTile = read.next == null ? null : Tile.bySlot(read.next.slot());
        if (strand != null) {
            List<String> lore = new ArrayList<>();
            for (String line : strand.lore()) {
                if (line == null || line.isEmpty()) {
                    lore.add("");
                } else {
                    String colour = line.length() > 1 && line.charAt(0) == '§' ? line.substring(0, 2) : "§7";
                    lore.addAll(wrap(line, colour));
                }
            }
            out.add(new Entry(3, false, org.bukkit.ChatColor.stripColor(strand.label()), Ink.AMBER,
                    icon(Material.COMPASS, "§6" + strand.label(), lore, true),
                    () -> {
                        player.closeInventory();
                        QuestProgressAccess quests = AetherServices.quests();
                        if (quests != null) {
                            quests.openStrandChooser(player);
                        }
                    }, false, false));
        } else if (nextTile != null) {
            List<String> next = new ArrayList<>();
            next.add("§e➜ Opens next");
            next.add("");
            next.addAll(wrap(read.hint(nextTile), "§7"));
            next.add("");
            next.add("§8Lives in " + name(nextTile.chapter) + " › " + nextTile.label);
            out.add(new Entry(3, false, nextTile.label, Ink.AMBER,
                    ManagerIcons.next(GuiItems.named(Material.LIME_DYE, "§e" + nextTile.label + " §8· next",
                            next), nextTile.icon),
                    () -> locked(player, read.hint(nextTile)), false, false));
        }

        // Right page: where you stand. The path (GRUNDLAGEN §7), then your level. Nothing lives here: both lines
        // point at their homes (the Handbook under Journey, Stats under Character), and the shortcuts that stood
        // here until 2026-12-12 are gone (docs/journal/STRUCTURE.md: one home per thing).
        int row = 1;
        if (strand == null && available(player, "handbook")) {
            boolean german = AetherServices.german(player);
            List<de.aetherion.items.progress.PathLadder.Step> steps =
                    de.aetherion.items.progress.PathLadder.steps(player, german);
            int done = de.aetherion.items.progress.PathLadder.doneCount(steps);
            List<String> lore = new ArrayList<>();
            for (de.aetherion.items.progress.PathLadder.Step step : steps) {
                String mark = switch (step.state()) {
                    case DONE -> "§a✔ §7";
                    case NOW -> "§6➜ §f";
                    default -> "§8• ";
                };
                lore.add(mark + step.name());
            }
            List<String> goals = de.aetherion.items.progress.PathLadder.nextGoals(player, german);
            if (!goals.isEmpty()) {
                lore.add("");
                lore.add(german ? "§6Deine nächsten Ziele" : "§6Your next goals");
                for (String goal : goals) {
                    lore.addAll(wrap("§e› §7" + goal, "§7"));
                }
            }
            lore.add("");
            lore.add(german ? "§eKlicken §7öffnet das Handbuch" : "§eClick §7to open the Handbook");
            out.add(new Entry(row++, true, "Path " + done + "/" + steps.size(), Ink.AMBER,
                    JournalIcon.GUIDE.item(german ? "§6Dein Weg" : "§6Your path", lore),
                    () -> {
                        bookmarks.put(player.getUniqueId(), new Bookmark(Chapter.JOURNEY, System.currentTimeMillis()));
                        openHandbook(player);
                    }, false, false));
        }
        AetherionItems plugin = AetherionItems.getInstance();
        int level = plugin == null || plugin.getSkills() == null ? 0 : plugin.getSkills().accountLevel(player);
        List<String> profile = new ArrayList<>(List.of(AetherionManagerGUI.profileLines(player)));
        profile.add("");
        profile.add("§8Lives in " + name(Chapter.CHARACTER) + " › " + Tile.STATS.label);
        profile.add("§eClick §7for your active stats");
        out.add(new Entry(row, true, level > 0 ? "Level " + level : "Stats", Ink.INK,
                icon(Material.EXPERIENCE_BOTTLE, "§b" + player.getName(), profile, true),
                () -> point(player, Chapter.CHARACTER, AetherionManagerGUI.STATS_SLOT), false, false));
    }

    /**
     * A pointer on Today: opens a tile that lives in {@code home} and lays the bookmark there, so the sub-page's
     * Back walks up the real tree (to its chapter) instead of coming back to Today.
     */
    private void point(Player player, Chapter home, int tileSlot) {
        bookmarks.put(player.getUniqueId(), new Bookmark(JournalPage.spread(home), System.currentTimeMillis()));
        AetherionManagerListener.runTile(player, tileSlot);
    }

    /**
     * A quest as one line: what to do now (the quest bar's step), where that is and how far, and a click that shows
     * the way there. {@code advice} adds the tutorial's own tips (Today only).
     */
    private Entry questLine(Read read, int row, QuestProgressAccess.JournalQuest quest, GuideAdvice.Result advice,
                            boolean strong) {
        Player player = read.player;
        List<String> lore = new ArrayList<>();
        lore.add(quest.ready() ? "§a§l✔ READY TO TURN IN" : quest.tracked() ? "§6§lYOUR QUEST" : "§7§lACTIVE");
        lore.add("§f" + quest.title());
        if (quest.step() != null && !quest.step().isBlank()) {
            lore.addAll(wrap("§7Now: " + quest.step(), "§7"));
        }
        String where = whereLine(player, quest.where(), quest.target());
        if (where != null) {
            lore.add(where);
        }
        List<String> detail = wrap(quest.detail(), "§8");
        if (!detail.isEmpty()) {
            lore.add("");
            lore.addAll(detail.subList(0, Math.min(4, detail.size())));
        }
        if (advice != null && advice.tutorial && advice.tips != null && !advice.tips.isEmpty()) {
            lore.add("");
            for (String tip : advice.tips.subList(0, Math.min(2, advice.tips.size()))) {
                lore.addAll(wrap("§e› §7" + tip, "§7"));
            }
        }
        boolean way = canShowWay(player, quest.target());
        lore.add("");
        lore.add(way ? "§eClick §7to show the way" : "§eClick §7for the next step in chat");
        ItemStack icon = (quest.ready() ? JournalIcon.QUEST_READY : JournalIcon.QUEST)
                .item((quest.ready() ? "§a" : "§6") + quest.title(), lore);
        String name = quest.where() != null ? quest.where() : quest.title();
        Runnable click = way ? () -> showWay(player, quest.target(), name) : () -> command(player, "guide");
        return new Entry(row, false, shortTitle(quest.title()), quest.ready() ? Ink.AMBER : Ink.INK,
                quest.ready() ? glow(icon) : icon, click, strong, false);
    }

    /** The island's next goal (tour step or factory goal) as a line; a click opens the island menu. */
    private Entry islandLine(Player player, int row, IslandAccess.IslandGoal goal, boolean strong) {
        List<String> lore = new ArrayList<>();
        lore.add("§a§lISLAND GOAL");
        lore.addAll(wrap("§f" + goal.title(), "§f"));
        if (goal.how() != null && !goal.how().isBlank()) {
            lore.addAll(wrap(goal.how(), "§7"));
        }
        if (goal.total() > 0) {
            lore.add("");
            lore.add("§7Step §f" + Math.min(goal.total(), goal.done() + 1) + " §7of §f" + goal.total());
        }
        boolean menu = available(player, "island");
        lore.add("");
        lore.add(menu ? "§eClick §7for your island menu" : "§7On the island server: §f/island menu");
        return new Entry(row, false, "Island goal", Ink.INK, JournalIcon.ISLAND_GOAL.item("§aIsland goal", lore),
                menu ? () -> command(player, "island menu") : null, strong, false);
    }

    /** No quest and no island goal: the guide's next tips; every tip in chat on a click. */
    private Entry tipLine(Player player, GuideAdvice.Result advice, boolean strong) {
        List<String> lore = new ArrayList<>();
        lore.add("§6§lNEXT STEP");
        if (advice != null && advice.tips != null) {
            for (String tip : advice.tips.subList(0, Math.min(3, advice.tips.size()))) {
                lore.addAll(wrap("§e› §7" + tip, "§7"));
            }
        }
        lore.add("");
        lore.add("§eClick §7for every tip in chat");
        return new Entry(1, false, "Next step", Ink.INK, JournalIcon.GUIDE.item("§6Next step", lore),
                () -> command(player, "guide"), strong, false);
    }

    private static IslandAccess.IslandGoal islandGoal(Player player) {
        IslandAccess islands = AetherServices.islands();
        if (islands == null) {
            return null;
        }
        try {
            return islands.nextGoal(player);
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    private void journey(Read read, List<Entry> out) {
        Player player = read.player;
        int row = 1;
        for (QuestProgressAccess.JournalQuest quest : read.quests) {
            if (row > 4) {
                break;
            }
            out.add(questLine(read, row, quest, null, row == 1 && quest.tracked() && !quest.ready()));
            row++;
        }
        if (read.quests.isEmpty()) {
            out.add(new Entry(1, false, "No quest", Ink.FADED,
                    JournalIcon.QUEST_NONE.item("§7No quest right now",
                            List.of("§7Talk to the people around you.", "§7Some of them have work.")),
                    null, false, false));
        }
        // Right page: what you know. The Codex (one book: Collection, Bestiary, bosses, milestones; its line turns
        // amber while it owes you rewards), the Handbook, the guide and the talk log.
        int right = 1;
        int claims = AetherionManagerGUI.codexOpen(player, read.progress) ? CodexRewards.claimableTotal(player) : 0;
        if (claims > 0 && read.state(Tile.CODEX) == State.OPEN) {
            List<String> lore = new ArrayList<>(wrap(Tile.CODEX.about, "§7"));
            lore.add("");
            lore.add("§6✦ " + claims + (claims == 1 ? " reward" : " rewards") + " to claim");
            lore.add("");
            lore.add("§eClick to open");
            out.add(new Entry(right++, true, Tile.CODEX.label, Ink.AMBER,
                    glow(icon(Tile.CODEX.icon, "§6" + Tile.CODEX.label, lore, true)),
                    () -> AetherionManagerListener.runTile(player, Tile.CODEX.slot), false, false));
        } else {
            tile(read, out, right++, true, Tile.CODEX);
        }
        commands(read, out, true, List.of(HANDBOOK,
                new Cmd("Guide", "guide", JournalIcon.GUIDE, "Next steps, and where to find a recipe.")), right);
        // The talk log answers /aetalk from a chat listener (no command-map entry), so it goes out as chat.
        if (Bukkit.getPluginManager().isPluginEnabled("AetherionQuests")) {
            out.add(new Entry(4, true, "Talk log", Ink.INK,
                    JournalIcon.TALK_LOG.item("§fTalk log", withClick(wrap("Your recent conversations, as a book.",
                            "§7"), "§eClick §8· /aetalk log")),
                    () -> chat(player, "/aetalk log"), false, false));
        }
    }

    /** A Manager tile as a line: open, opens next, locked or far off. */
    private void tile(Read read, List<Entry> out, int row, boolean right, Tile tile) {
        Player player = read.player;
        State state = read.state(tile);
        if (state == State.HIDDEN) {
            return;
        }
        boolean guided = read.guide != null && read.guide.tile() == tile;
        // Shut tiles knock (the Manager's hint follows in chat); open ones do what their Manager tile did.
        Runnable click = state == State.OPEN
                ? () -> AetherionManagerListener.runTile(player, tile.slot)
                : () -> {
                    locked(player, null);
                    AetherionManagerListener.runTile(player, tile.slot);
                };
        switch (state) {
            case OPEN -> {
                List<String> lore = new ArrayList<>();
                if (guided) {
                    lore.add("§d§lQUEST TIP");
                    lore.addAll(wrap(read.guide.tip(), "§f"));
                    lore.add("");
                }
                lore.addAll(wrap(tile.about, "§7"));
                if (tile == Tile.STATS) {
                    lore.add("");
                    lore.addAll(List.of(AetherionManagerGUI.profileLines(player)));
                }
                lore.add("");
                lore.add("§eClick to open");
                ItemStack icon = icon(tile.icon, (guided ? "§d" : "§f") + tile.label, lore, true);
                out.add(new Entry(row, right, tile.label, Ink.INK, guided ? glow(icon) : icon, click, guided, guided));
            }
            case NEXT -> {
                List<String> lore = new ArrayList<>();
                lore.add("§e➜ Opens next");
                lore.add("");
                lore.addAll(wrap(read.hint(tile), "§7"));
                out.add(new Entry(row, right, tile.label, Ink.AMBER,
                        ManagerIcons.next(GuiItems.named(Material.LIME_DYE, "§e" + tile.label + " §8· next", lore),
                                tile.icon),
                        click, false, false));
            }
            case LATER -> out.add(new Entry(row, right, tile.label, Ink.FADED,
                    ManagerIcons.later(GuiItems.named(Material.LIGHT_GRAY_STAINED_GLASS_PANE,
                            "§8" + tile.label + " · later", wrap(read.hint(tile), "§7")), tile.icon),
                    click, false, false));
            default -> {
                List<String> lore = new ArrayList<>();
                lore.add("§7Locked");
                lore.add("");
                lore.addAll(wrap(read.hint(tile), "§7"));
                out.add(new Entry(row, right, tile.label, Ink.FADED,
                        ManagerIcons.locked(GuiItems.named(Material.GRAY_DYE, "§8" + tile.label, lore), tile.icon),
                        click, false, false));
            }
        }
    }

    /** Command lines this server has, from {@code row} down; staff lines only for staff. */
    private void commands(Read read, List<Entry> out, boolean right, List<Cmd> cmds, int row) {
        Player player = read.player;
        for (Cmd cmd : cmds) {
            if (row > 4) {
                return;
            }
            if (!available(player, cmd.command()) || hidden(player, cmd)) {
                continue;
            }
            out.add(new Entry(row++, right, cmd.label(), Ink.INK,
                    cmd.item("§f" + cmd.label(), withClick(wrap(cmd.about(), "§7"), "§eClick §8· /" + cmd.command())),
                    () -> command(player, cmd.command()), false, false));
        }
    }

    private boolean anyCommand(List<Cmd> cmds) {
        for (Cmd cmd : cmds) {
            if (Bukkit.getCommandMap().getCommand(cmd.command().split(" ", 2)[0]) != null) {
                return true;
            }
        }
        return false;
    }

    /** True when this server knows {@code line}'s command and the player may run it. */
    /** The Handbook as a written book (closes the Journal first; a book can't open over a chest). */
    private static void openHandbook(Player player) {
        player.closeInventory();
        AetherionItems plugin = AetherionItems.getInstance();
        if (plugin == null) {
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                HandbookBook.open(player);
            }
        });
    }

    private static boolean available(Player player, String line) {
        Command command = Bukkit.getCommandMap().getCommand(line.split(" ", 2)[0]);
        if (command == null) {
            return false;
        }
        if (command instanceof PluginCommand plugin && !plugin.getPlugin().isEnabled()) {
            return false;
        }
        return command.testPermissionSilent(player);
    }

    /* =========================================================
     * Clicks
     * ========================================================= */

    void click(Player player, Holder holder, int rawSlot) {
        if (player == null || holder == null || rawSlot < 0 || rawSlot >= 54) {
            return;
        }
        Runnable action = holder.actions.get(rawSlot);
        if (action != null) {
            action.run();
        }
    }

    /** Closes the book and runs {@code line} next tick, so chat answers are not hidden behind the page. */
    private static void command(Player player, String line) {
        player.closeInventory();
        AetherionItems plugin = AetherionItems.getInstance();
        if (plugin == null) {
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                player.performCommand(line);
            }
        });
    }

    /** Like {@link #command}, for commands only a chat listener answers. */
    private static void chat(Player player, String line) {
        player.closeInventory();
        AetherionItems plugin = AetherionItems.getInstance();
        if (plugin == null) {
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                player.chat(line);
            }
        });
    }

    private static void locked(Player player, String hint) {
        JournalSounds.locked(player);
        if (hint != null && !hint.isBlank()) {
            player.sendMessage(hint);
        }
    }

    /* =========================================================
     * Showing the way
     * ========================================================= */

    /** Beyond this the light stops short; the compass carries the rest. */
    private static final double WAY_REACH = 24.0;

    /** True when {@code target} is in the player's world and further than a step away. */
    private static boolean canShowWay(Player player, Location target) {
        return target != null && target.getWorld() != null && target.getWorld().equals(player.getWorld())
                && target.distanceSquared(player.getLocation()) > 9.0;
    }

    /**
     * Closes the book and points the way: a comet of light runs out from the player's eyes toward {@code target}
     * (only they see it), with a chime and the distance on the action bar. Close targets get a ring where they stand.
     */
    private static void showWay(Player player, Location target, String name) {
        player.closeInventory();
        AetherionItems plugin = AetherionItems.getInstance();
        if (plugin == null || !canShowWay(player, target)) {
            return;
        }
        Location eye = player.getEyeLocation();
        Vector to = target.clone().add(0, 1.2, 0).toVector().subtract(eye.toVector());
        double length = to.length();
        Vector dir = to.clone().normalize();
        double reach = Math.min(length - 0.8, WAY_REACH);
        Location feet = player.getLocation();
        double dx = target.getX() - feet.getX();
        double dz = target.getZ() - feet.getZ();
        long metres = Math.round(Math.sqrt(dx * dx + dz * dz));
        String plain = name == null ? "" : name.replaceAll("§.", "").trim();
        JournalSounds.way(player);
        ActionBarLane.show(player, net.kyori.adventure.text.Component.text(
                "➜ " + (plain.isEmpty() ? "" : plain + " · ") + metres + " m " + compassWord(dx, dz),
                net.kyori.adventure.text.format.NamedTextColor.GOLD));
        Particle.DustOptions tail = new Particle.DustOptions(Color.fromRGB(255, 206, 96), 0.9f);
        new BukkitRunnable() {
            private int tick;

            @Override
            public void run() {
                if (!player.isOnline() || !eye.getWorld().equals(player.getWorld()) || tick > 20) {
                    cancel();
                    return;
                }
                double head = 1.6 + tick * 1.2;
                for (int k = 0; k < 4; k++) {
                    double d = head - k * 0.5;
                    if (d < 1.2 || d > reach) {
                        continue;
                    }
                    Location at = eye.clone().add(dir.clone().multiply(d)).subtract(0, 0.3, 0);
                    if (k == 0) {
                        player.spawnParticle(Particle.END_ROD, at, 1, 0, 0, 0, 0);
                    } else {
                        player.spawnParticle(Particle.DUST, at, 1, 0, 0, 0, 0, tail);
                    }
                }
                if (head - 1.5 > reach && length <= WAY_REACH + 1.0) {
                    // the comet arrived: a quiet ring where the target stands and a chime from there, then done
                    JournalSounds.arrive(player, target);
                    for (int i = 0; i < 12; i++) {
                        double angle = Math.PI * 2 * i / 12;
                        player.spawnParticle(Particle.END_ROD, target.clone().add(Math.cos(angle) * 0.8, 0.2,
                                Math.sin(angle) * 0.8), 1, 0, 0, 0, 0);
                    }
                    cancel();
                    return;
                }
                tick++;
            }
        }.runTaskTimer(plugin, 2L, 1L);
    }

    /** "Where: Corin · 42 m north-east" for a tooltip, or null when the quest names no place. */
    private static String whereLine(Player player, String where, Location target) {
        String name = where == null || where.isBlank() ? null : where;
        if (target == null || target.getWorld() == null) {
            return name == null ? null : "§7Where: §f" + name;
        }
        if (!target.getWorld().equals(player.getWorld())) {
            return "§7Where: §f" + (name == null ? "elsewhere" : name) + " §8· §7another area";
        }
        Location feet = player.getLocation();
        double dx = target.getX() - feet.getX();
        double dz = target.getZ() - feet.getZ();
        long metres = Math.round(Math.sqrt(dx * dx + dz * dz));
        String lead = "§7Where: " + (name == null ? "" : "§f" + name + " §8· ");
        return metres < 4 ? lead + "§aright here" : lead + "§e" + metres + " m §7" + compassWord(dx, dz);
    }

    /** One of eight compass words for a horizontal offset (north is -Z). */
    static String compassWord(double dx, double dz) {
        double degrees = Math.toDegrees(Math.atan2(dx, -dz));
        int octant = (int) Math.floorMod(Math.round(degrees / 45.0), 8L);
        return switch (octant) {
            case 0 -> "north";
            case 1 -> "north-east";
            case 2 -> "east";
            case 3 -> "south-east";
            case 4 -> "south";
            case 5 -> "south-west";
            case 6 -> "west";
            default -> "north-west";
        };
    }

    /**
     * Each page fills from the top in the order its lines were asked for, so a line this server or player does
     * not have leaves no gap (Atlas without Teleports, Today without a second line). Never more than four a page.
     */
    private static List<Entry> pack(List<Entry> entries) {
        List<Entry> out = new ArrayList<>(entries.size());
        for (boolean right : new boolean[] {false, true}) {
            List<Entry> side = new ArrayList<>();
            for (Entry entry : entries) {
                if (entry.right() == right) {
                    side.add(entry);
                }
            }
            side.sort(Comparator.comparingInt(Entry::row));
            int row = 1;
            for (Entry entry : side) {
                if (row > 4) {
                    break;
                }
                out.add(new Entry(row++, right, entry.label(), entry.ink(), entry.icon(), entry.action(),
                        entry.strong(), entry.pulse()));
            }
        }
        return out;
    }

    /* =========================================================
     * The glow trail
     * ========================================================= */

    private void startPulse(Player player, Holder holder, Inventory inventory, int slot) {
        AetherionItems plugin = AetherionItems.getInstance();
        if (plugin == null) {
            return;
        }
        final boolean[] on = {true};
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!player.isOnline() || player.getOpenInventory().getTopInventory().getHolder() != holder) {
                stopPulse(player);
                return;
            }
            ItemStack item = inventory.getItem(slot);
            ItemMeta meta = item == null ? null : item.getItemMeta();
            if (meta == null) {
                stopPulse(player);
                return;
            }
            on[0] = !on[0];
            meta.setEnchantmentGlintOverride(on[0]);
            item.setItemMeta(meta);
            inventory.setItem(slot, item);
        }, 8L, 8L);
        BukkitTask old = pulses.put(player.getUniqueId(), task);
        if (old != null) {
            old.cancel();
        }
    }

    void stopPulse(Player player) {
        if (player == null) {
            return;
        }
        BukkitTask task = pulses.remove(player.getUniqueId());
        if (task != null) {
            task.cancel();
        }
    }

    void forget(Player player) {
        if (player != null) {
            stopPulse(player);
            bookmarks.remove(player.getUniqueId());
        }
    }

    /* =========================================================
     * The hotbar book
     * ========================================================= */

    /** Cover by how far the player is: worn, then bound (skills and the market open), then Aether at level 75. */
    static String coverName(Player player) {
        return switch (coverStage(player)) {
            case 2 -> "§d§lAether Journal";
            case 1 -> "§6§lBound Journal";
            default -> "§6§lWorn Journal";
        };
    }

    /** CustomModelData of the hotbar book's cover: {@code COVER_CMD + coverStage} on BOOK (tools/gen_journal_cover.py). */
    static final int COVER_CMD = 7900;

    /** 0 Worn (new), 1 Bound (Skills and the Bazaar open), 2 Aether (account level 75). */
    static int coverStage(Player player) {
        AetherionItems plugin = AetherionItems.getInstance();
        int level = plugin == null || plugin.getSkills() == null || player == null
                ? 0 : plugin.getSkills().accountLevel(player);
        if (level >= 75) {
            return 2;
        }
        ProgressionService progress = plugin == null ? null : plugin.progress();
        if (progress != null && player != null && progress.skills(player) && progress.bazaar(player)) {
            return 1;
        }
        return 0;
    }

    /** The hotbar book's quest tip, or null: the same four lessons the glow trail follows. */
    static String itemTip(Player player) {
        if (player == null) {
            return null;
        }
        AetherionItems plugin = AetherionItems.getInstance();
        ProgressionService progress = plugin == null ? null : plugin.progress();
        if ((progress == null || progress.skills(player))
                && QuestProgressHook.isQuestActive(player, AetherionManagerGUI.SKILLS_QUEST_ID)) {
            return "§d✦ Character › Skills is glowing";
        }
        if ((progress == null || progress.pets(player)) && QuestProgressHook.shouldGuidePetsEquip(player)) {
            return "§d✦ Character › Pets is glowing";
        }
        if ((progress == null || progress.recipeBook(player))
                && QuestProgressHook.isQuestActive(player, AetherionManagerGUI.CRAFT_QUEST_ID)) {
            return "§e✦ Workshop › Recipes is glowing";
        }
        if ((progress == null || progress.spawns(player)) && AetherionManagerGUI.hasHomesteadMarker(player)) {
            return "§6✦ Atlas › Teleports: set your camp";
        }
        return null;
    }

    /* =========================================================
     * Items
     * ========================================================= */

    /** An icon with its tooltip; Manager icons where the material has one. */
    private static ItemStack icon(Material material, String name, List<String> lore, boolean managerIcon) {
        ItemStack item = GuiItems.named(material, name, lore);
        return managerIcon ? ManagerIcons.apply(item) : item;
    }

    private static ItemStack glow(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setEnchantmentGlintOverride(true);
            item.setItemMeta(meta);
        }
        return item;
    }

    /** The invisible slot over a line's text (or a ribbon): no picture, the same tooltip as its icon. */
    private static ItemStack carrier(ItemStack icon) {
        ItemMeta source = icon == null ? null : icon.getItemMeta();
        return carrier(source == null ? " " : source.getDisplayName(),
                source == null || source.getLore() == null ? List.of() : source.getLore());
    }

    private static ItemStack carrier(String name, List<String> lore) {
        ItemStack item = GuiIcons.spacer();
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setHideTooltip(false);
            meta.setDisplayName(name);
            meta.setLore(lore == null || lore.isEmpty() ? null : lore);
            item.setItemMeta(meta);
        }
        return item;
    }

    private static List<String> withClick(List<String> lines, String click) {
        List<String> out = new ArrayList<>(lines);
        out.add("");
        out.add(click);
        return out;
    }

    /**
     * A quest title as one left-page line: "Lesson: Steel" reads "Steel", a title too wide keeps its last words
     * ("Your Loadout" reads "Loadout"). The tooltip keeps the whole title.
     */
    static String shortTitle(String title) {
        if (title == null) {
            return "";
        }
        String plain = title.replaceAll("§.", "").trim();
        if (plain.startsWith("Lesson: ")) {
            plain = plain.substring("Lesson: ".length()).trim();
        }
        if (JournalPage.fits(plain, false)) {
            return plain;
        }
        String[] words = plain.split("\\s+");
        for (int from = 1; from < words.length; from++) {
            String tail = String.join(" ", java.util.Arrays.copyOfRange(words, from, words.length));
            if (JournalPage.fits(tail, false)) {
                return tail;
            }
        }
        return plain;
    }

    /** Word-wraps {@code text} for a tooltip, each line in {@code colour} (legacy codes in the text survive). */
    static List<String> wrap(String text, String colour) {
        List<String> out = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return out;
        }
        if (Boolean.TRUE.equals(GERMAN_PAGE.get())) {
            text = JournalDe.t(text);
        }
        String lead = text.startsWith("§") ? "" : colour;
        StringBuilder line = new StringBuilder();
        int visible = 0;
        for (String word : text.trim().split("\\s+")) {
            int length = word.replaceAll("§.", "").length();
            if (visible > 0 && visible + 1 + length > TOOLTIP_WIDTH) {
                out.add(lead + line);
                lead = colour + lastColours(line.toString());
                line.setLength(0);
                visible = 0;
            }
            if (visible > 0) {
                line.append(' ');
                visible++;
            }
            line.append(word);
            visible += length;
        }
        if (!line.isEmpty()) {
            out.add(lead + line);
        }
        return out;
    }

    /** The colour codes still in force at the end of {@code text}, so a wrapped line keeps its colour. */
    private static String lastColours(String text) {
        int at = text.lastIndexOf('§');
        while (at >= 0 && at + 1 < text.length()) {
            char code = Character.toLowerCase(text.charAt(at + 1));
            if ((code >= '0' && code <= '9') || (code >= 'a' && code <= 'f') || code == 'r') {
                return "§" + code;
            }
            at = text.lastIndexOf('§', at - 1);
        }
        return "";
    }

    public static final class Holder implements InventoryHolder {
        private final Chapter chapter;
        private final Map<Integer, Runnable> actions = new HashMap<>();

        Holder(Chapter chapter) {
            this.chapter = chapter;
        }

        public Chapter chapter() {
            return chapter;
        }

        @Override
        public Inventory getInventory() {
            return null;
        }
    }
}
