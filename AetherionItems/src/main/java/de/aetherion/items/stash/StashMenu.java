package de.aetherion.items.stash;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.ChromePage;
import de.aetherion.core.api.JournalBook;
import de.aetherion.core.api.JournalPage;
import de.aetherion.core.api.JournalText;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.core.ItemKeys;
import de.aetherion.items.util.GuiItems;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * The Stash's pages in the Journal (Character › Stash), built like the skill pages' way in (Robb 2026-12-15: "Du
 * siehst quasi jede Kategorie, kannst sie anklicken und danach öffnet sich quasi eine Seite mit den ganzen Ressourcen
 * davon"):
 * <ul>
 * <li><b>Stash</b>: the five categories down the left page; on the right what waits for a full bag, "Put all in"
 * and how it works. A click opens a category, a right-click flips its switch.</li>
 * <li><b>Stash · Mining</b> (and the others): every resource of the category on its shelf, five rows a page. Left
 * click takes a stack, right click one, shift-click all that fits; an item on the cursor or shift-clicked in the
 * bag goes in. Along the bottom the other categories (they glide), the category's switch ("Bag first" / "Stash
 * first", "einen kleinen Schalter") and "Put all in".</li>
 * <li><b>Stash · Waiting</b>: what the game handed over while the bag was full (before 2026-12-15 its own
 * {@code /stash}); a click takes a stack back.</li>
 * </ul>
 * Nothing on these pages is a real item: every click on the book is cancelled and the Stash moves the items itself.
 */
public final class StashMenu implements Listener, CommandExecutor {

    private static final int SIZE = 54;
    private static final int BACK = JournalBook.BACK_SLOT;
    /** A category page: the categories' tabs from here (they glide), the switch, "Put all in". */
    private static final int FIRST_TAB = 46;
    private static final int MODE = 52;
    private static final int PUT_IN = 53;
    /** The waiting page: forty stacks (both pages, not the spine), turning, "Take all". */
    private static final int PER_PAGE = 40;
    private static final int PREV = 47;
    private static final int TAKE_ALL = 49;
    private static final int NEXT = 51;
    /** The waiting pages glide after the categories. */
    private static final int WAITING_ORDER = 5;

    private final AetherionItems plugin;
    private final StashService stash;

    public StashMenu(AetherionItems plugin, StashService stash) {
        this.plugin = plugin;
        this.stash = stash;
    }

    // ------------------------------------------------------------------------------------------------ the overview

    /** The Stash, as the Journal's line opens it; before the Quartermaster only what waits (if anything does). */
    public void open(Player player) {
        if (player == null) {
            return;
        }
        boolean german = StashService.german(player);
        if (!stash.unlocked(player)) {
            if (stash.waitingCount(player) > 0) {
                openWaiting(player, 0);
            } else {
                ActionBarLane.show(player, german
                        ? "§7Deinen Vorrat gibt dir der Quartermaster in der Hauptstadt."
                        : "§7The Quartermaster in the Capital hands you your Stash.", 80);
            }
            return;
        }
        StashHolder holder = new StashHolder(player.getUniqueId(), StashHolder.Kind.OVERVIEW, null, 0);
        JournalBook book = JournalBook.of(JournalPage.Chapter.CHARACTER, "Stash");
        List<StashTable.Category> categories = stash.table().categories();
        for (int i = 0; i < categories.size() && i < JournalBook.ROWS; i++) {
            StashTable.Category category = categories.get(i);
            boolean stashFirst = stash.mode(player, category) == StashService.Mode.STASH_FIRST;
            holder.bind(book.line(i, false, categoryTip(player, category, german), category.name(german),
                    stashFirst ? JournalPage.Ink.AMBER : JournalPage.Ink.INK), (viewer, click) -> {
                if (click.isRightClick()) {
                    flip(viewer, category);
                    open(viewer);
                } else {
                    turn(viewer);
                    openCategory(viewer, category);
                }
            });
        }
        int waiting = stash.waitingCount(player);
        holder.bind(book.line(0, true, waitingTip(waiting, german), german ? "Wartet" : "Waiting",
                waiting > 0 ? JournalPage.Ink.FRESH : JournalPage.Ink.FADED), (viewer, click) -> {
            if (stash.waitingCount(viewer) > 0) {
                turn(viewer);
                openWaiting(viewer, 0);
            } else {
                deny(viewer, german ? "§7Nichts wartet auf dich." : "§7Nothing waits for you.");
            }
        });
        holder.bind(book.line(1, true, putAllTip(null, german), german ? "Alles einlagern" : "Put all in",
                JournalPage.Ink.INK), (viewer, click) -> {
            putAll(viewer, null);
            open(viewer);
        });
        book.line(4, true, guideTip(german), german ? "So geht's" : "How it works", JournalPage.Ink.FADED);
        holder.bind(new int[] {book.back(german, german ? "Charakter" : "Character")},
                (viewer, click) -> JournalBook.up(viewer, JournalPage.Chapter.CHARACTER));
        holder.inventory = book.inventory(holder);
        book.open(player, holder.inventory, ChromePage.Theme.STORAGE);
    }

    private ItemStack categoryTip(Player player, StashTable.Category category, boolean german) {
        int level = stash.skillLevel(player, category);
        int capacity = stash.capacity(player, category);
        int next = stash.table().nextDoubling(level);
        long total = stash.total(player, category);
        int shelves = 0;
        for (StashTable.Entry entry : category.entries()) {
            if (stash.stored(player, entry) > 0) {
                shelves++;
            }
        }
        String skill = de.aetherion.items.skill.tree.SkillPages.name(category.skill(), german);
        List<String> lore = new ArrayList<>();
        lore.add((german ? "§7Fasst §f" : "§7Holds §f") + number(capacity, german)
                + (german ? " §7von jedem Item." : " §7of each item."));
        lore.add(next > 0
                ? (german ? "§7Doppelt so viel ab §f" : "§7Twice as much at §f") + skill + " " + next + "§7."
                : (german ? "§7Größer wird es nicht." : "§7As big as it gets."));
        lore.add(total > 0
                ? (german ? "§7Drin: §f" + number(total, german) + " §7in §f" + shelves + "§7 Fächern."
                        : "§7Inside: §f" + number(total, german) + " §7on §f" + shelves + "§7 shelves.")
                : (german ? "§8Noch leer." : "§8Empty so far."));
        lore.add("");
        lore.add(modeLine(stash.mode(player, category), german));
        lore.add("");
        lore.add(german ? "§eKlick §7öffnet · §eRechtsklick §7schaltet um" : "§eClick §7to open · §eRight-click §7to switch");
        return GuiItems.named(category.icon(), "§f" + category.name(german), lore);
    }

    private static ItemStack waitingTip(int waiting, boolean german) {
        List<String> lore = new ArrayList<>();
        if (waiting > 0) {
            lore.add((german ? "§f" + waiting + " §7Items warten auf dich." : "§f" + waiting + " §7items wait for you."));
        } else {
            lore.add(german ? "§8Nichts wartet auf dich." : "§8Nothing waits for you.");
        }
        lore.add(german ? "§7Was das Spiel dir gibt, während dein" : "§7What the game hands you while your");
        lore.add(german ? "§7Inventar voll ist, wartet hier." : "§7bag is full waits here.");
        if (waiting > 0) {
            lore.add("");
            lore.add(german ? "§eKlick §7öffnet" : "§eClick §7to open");
        }
        ItemStack icon = GuiItems.named(Material.CHEST, german ? "§fWartet auf dich" : "§fWaiting for you", lore);
        if (waiting > 0) {
            glint(icon);
        }
        return icon;
    }

    private static ItemStack putAllTip(StashTable.Category category, boolean german) {
        String what = category == null
                ? (german ? "§7Alles in deinem Inventar, das ein Fach hat," : "§7Everything in your bag that has a shelf")
                : (german ? "§7Jedes Item von §f" + category.name(true) + "§7 in deinem Inventar"
                        : "§7Every " + category.name(false) + " item in your bag");
        return GuiItems.named(Material.HOPPER, german ? "§fAlles einlagern" : "§fPut all in", List.of(
                what,
                german ? "§7kommt in sein Fach, so weit es passt." : "§7goes onto its shelf, as far as it fits.",
                "",
                german ? "§eKlick §7lagert ein" : "§eClick §7to put it in"));
    }

    private ItemStack guideTip(boolean german) {
        int base = stash.table().base();
        int every = stash.table().doubleEvery();
        List<String> lore = german ? List.of(
                "§7Jede Ressource hat hier ein Fach. Es fasst",
                "§7am Anfang §f" + base + "§7 und verdoppelt sich alle §f" + every,
                "§7Level des passenden Skills.",
                "",
                "§fInventar zuerst§7: Funde füllen dein Inventar,",
                "§7der Vorrat nimmt, was nicht mehr passt.",
                "§6Vorrat zuerst§7: Funde kommen direkt hierher.",
                "",
                "§7Rezeptbuch und Quest-Abgaben nehmen",
                "§7auch aus dem Vorrat.",
                "",
                "§7Klick: ein Stapel · Rechtsklick: eins",
                "§7Shift-Klick: alles, was passt",
                "§7Shift-Klick im Inventar: einlagern")
                : List.of(
                "§7Every resource has a shelf here. It holds",
                "§f" + base + "§7 at the start and doubles every §f" + every,
                "§7levels of its skill.",
                "",
                "§fBag first§7: finds fill your bag, the Stash",
                "§7takes what no longer fits.",
                "§6Stash first§7: finds come straight here.",
                "",
                "§7The Recipe Book and quest hand-ins take",
                "§7from your Stash too.",
                "",
                "§7Click: a stack · Right-click: one",
                "§7Shift-click: all that fits",
                "§7Shift-click in your bag: put it in");
        return GuiItems.named(Material.BOOK, german ? "§fSo geht's" : "§fHow it works", lore);
    }

    private static String modeLine(StashService.Mode mode, boolean german) {
        return mode == StashService.Mode.STASH_FIRST
                ? (german ? "§6Vorrat zuerst§7: Funde kommen direkt hierher." : "§6Stash first§7: finds come straight here.")
                : (german ? "§fInventar zuerst§7: hierher kommt, was nicht passt." : "§fBag first§7: what no longer fits comes here.");
    }

    // ------------------------------------------------------------------------------------------------ a category

    /** One category's shelves. */
    public void openCategory(Player player, StashTable.Category category) {
        if (player == null || category == null) {
            return;
        }
        if (!stash.unlocked(player)) {
            open(player);
            return;
        }
        boolean german = StashService.german(player);
        StashHolder holder = new StashHolder(player.getUniqueId(), StashHolder.Kind.CATEGORY, category, 0);
        Map<Integer, ChromePage.Mark> marks = new HashMap<>();
        for (StashTable.Entry entry : category.entries()) {
            marks.put(entry.slot(), ChromePage.Mark.POCKET);
        }
        int tabs = Math.min(5, stash.table().categories().size());
        for (int i = 0; i < tabs; i++) {
            marks.put(FIRST_TAB + i, ChromePage.Mark.BUTTON);
        }
        marks.put(MODE, ChromePage.Mark.BUTTON);
        marks.put(PUT_IN, ChromePage.Mark.BUTTON);
        marks.put(BACK, ChromePage.Mark.BUTTON);
        show(player, holder, "Stash · " + category.english(), category.index(), FIRST_TAB + category.index(), marks,
                categoryItems(player, holder, german), category.name(german));
    }

    private ItemStack[] categoryItems(Player player, StashHolder holder, boolean german) {
        StashTable.Category category = holder.category;
        ItemStack[] items = new ItemStack[SIZE];
        int capacity = stash.capacity(player, category);
        for (StashTable.Entry entry : category.entries()) {
            items[entry.slot()] = shelf(player, entry, capacity, german);
        }
        List<StashTable.Category> categories = stash.table().categories();
        for (int i = 0; i < categories.size() && i < 5; i++) {
            StashTable.Category other = categories.get(i);
            boolean here = other == category;
            List<String> lore = new ArrayList<>();
            lore.add((german ? "§7Fasst §f" : "§7Holds §f") + number(stash.capacity(player, other), german)
                    + (german ? " §7von jedem Item." : " §7of each item."));
            lore.add(here ? (german ? "§8Diese Seite" : "§8This page") : (german ? "§eKlick §7öffnet" : "§eClick §7to open"));
            items[FIRST_TAB + i] = GuiItems.named(other.icon(), (here ? "§6" : "§f") + other.name(german), lore);
            if (!here) {
                holder.actions.put(FIRST_TAB + i, (viewer, click) -> {
                    turn(viewer);
                    openCategory(viewer, other);
                });
            }
        }
        StashService.Mode mode = stash.mode(player, category);
        boolean stashFirst = mode == StashService.Mode.STASH_FIRST;
        ItemStack toggle = GuiItems.named(stashFirst ? Material.BARREL : Material.CHEST,
                stashFirst ? (german ? "§6Vorrat zuerst" : "§6Stash first") : (german ? "§fInventar zuerst" : "§fBag first"),
                List.of(
                        german ? "§7Wohin " + category.name(true) + "-Funde zuerst gehen." : "§7Where " + category.name(false) + " finds go first.",
                        "",
                        (stashFirst ? "§8" : "§f") + (german ? "Inventar zuerst§7: dein Inventar; der Vorrat" : "Bag first§7: your bag; the Stash takes"),
                        german ? "§7nimmt, was nicht mehr passt." : "§7what no longer fits.",
                        (stashFirst ? "§6" : "§8") + (german ? "Vorrat zuerst§7: direkt hierher; ins" : "Stash first§7: straight here; the bag"),
                        german ? "§7Inventar erst, wenn das Fach voll ist." : "§7only once the shelf is full.",
                        "",
                        german ? "§eKlick §7schaltet um" : "§eClick §7to switch"));
        if (stashFirst) {
            glint(toggle);
        }
        items[MODE] = toggle;
        holder.actions.put(MODE, (viewer, click) -> {
            flip(viewer, category);
            refresh(viewer, holder);
        });
        items[PUT_IN] = putAllTip(category, german);
        holder.actions.put(PUT_IN, (viewer, click) -> {
            putAll(viewer, category);
            refresh(viewer, holder);
        });
        items[BACK] = back(german);
        holder.actions.put(BACK, (viewer, click) -> {
            turn(viewer);
            open(viewer);
        });
        return items;
    }

    /** A shelf: the item itself, how much is in, how to take it. Full shelves shine. */
    private ItemStack shelf(Player player, StashTable.Entry entry, int capacity, boolean german) {
        ItemStack icon = stash.icon(entry);
        icon.setAmount(1);
        int have = stash.stored(player, entry);
        ItemMeta meta = icon.getItemMeta();
        if (meta == null) {
            return icon;
        }
        String name = stash.name(entry, german);
        String colour = "§f";
        if (entry.custom() && meta.hasDisplayName()) {
            String own = meta.getDisplayName();
            if (own.length() >= 2 && own.charAt(0) == '§') {
                colour = own.substring(0, 2);
            }
        }
        meta.setDisplayName(colour + name);
        List<String> lore = new ArrayList<>();
        lore.add((german ? "§7Im Vorrat: §f" : "§7Stored: §f") + number(have, german) + " §8/ §7" + number(capacity, german));
        lore.add(bar(have, capacity));
        lore.add("");
        if (have > 0) {
            lore.add(german ? "§eKlick §7nimmt einen Stapel" : "§eClick §7takes a stack");
            lore.add(german ? "§eRechtsklick §7nimmt eins" : "§eRight-click §7takes one");
            lore.add(german ? "§eShift-Klick §7nimmt alles, was passt" : "§eShift-click §7takes all that fits");
        } else {
            lore.add(german ? "§8Leer. Shift-Klick es im Inventar," : "§8Empty. Shift-click it in your bag");
            lore.add(german ? "§8um es hier einzulagern." : "§8to put it in here.");
        }
        meta.setLore(lore);
        // a picture, not the item: no Aetherion id (nothing re-reads its lore), marked as a page item
        meta.getPersistentDataContainer().remove(ItemKeys.item());
        meta.getPersistentDataContainer().set(ItemKeys.guiDisplay(), PersistentDataType.BYTE, (byte) 1);
        GuiItems.hideVanilla(meta);
        if (have >= capacity) {
            meta.setEnchantmentGlintOverride(true);
        }
        icon.setItemMeta(meta);
        return icon;
    }

    private static String bar(int have, int capacity) {
        int cells = 20;
        int full = capacity <= 0 ? 0 : (int) Math.min(cells, Math.round(cells * (have / (double) capacity)));
        if (have > 0 && full == 0) {
            full = 1;
        }
        String colour = full >= cells ? "§6" : "§a";
        return colour + "|".repeat(full) + "§8" + "|".repeat(cells - full);
    }

    /** A category page drawn again where it is (a take, a put, the switch): the window stays, the cursor too. */
    private void refresh(Player player, StashHolder holder) {
        Inventory top = player.getOpenInventory().getTopInventory();
        if (top == null || top.getHolder() != holder || holder.inventory == null) {
            return;
        }
        holder.actions.clear();
        holder.inventory.setContents(categoryItems(player, holder, StashService.german(player)));
    }

    private void clickShelf(Player player, StashHolder holder, InventoryClickEvent event) {
        ItemStack cursor = event.getCursor();
        boolean german = StashService.german(player);
        if (cursor != null && !cursor.getType().isAir()) {
            // putting in: what the cursor holds goes onto its own shelf
            if (stash.match(cursor) == null) {
                deny(player, german ? "§7Dafür gibt es kein Fach." : "§7There is no shelf for that.");
                return;
            }
            ItemStack offer = cursor.clone();
            if (event.getClick() == ClickType.RIGHT) {
                offer.setAmount(1);
            }
            int put = stash.deposit(player, offer);
            if (put <= 0) {
                deny(player, german ? "§7Das Fach ist voll." : "§7That shelf is full.");
                return;
            }
            ItemStack rest = cursor.clone();
            rest.setAmount(cursor.getAmount() - put);
            player.setItemOnCursor(rest.getAmount() > 0 ? rest : null);
            sound(player, Sound.ITEM_BUNDLE_INSERT, 1.0f);
            refresh(player, holder);
            return;
        }
        StashTable.Entry entry = holder.category.at(event.getSlot());
        if (entry == null) {
            return;
        }
        int have = stash.stored(player, entry);
        if (have <= 0) {
            deny(player, german ? "§7Das Fach ist leer." : "§7That shelf is empty.");
            return;
        }
        int amount = switch (event.getClick()) {
            case LEFT -> Math.max(1, stash.icon(entry).getMaxStackSize());
            case RIGHT -> 1;
            case SHIFT_LEFT, SHIFT_RIGHT -> have;
            default -> 0;
        };
        if (amount <= 0) {
            return;
        }
        int moved = stash.takeOut(player, entry, amount);
        if (moved <= 0) {
            deny(player, german ? "§7Kein Platz im Inventar." : "§7No room in your bag.");
            return;
        }
        sound(player, Sound.ITEM_BUNDLE_REMOVE_ONE, 1.0f);
        refresh(player, holder);
    }

    /** Shift-click in the bag under a Stash page: the stack onto its shelf. */
    private void shiftIn(Player player, StashHolder holder, InventoryClickEvent event) {
        ItemStack current = event.getCurrentItem();
        if (current == null || current.getType().isAir() || event.getClickedInventory() == null) {
            return;
        }
        boolean german = StashService.german(player);
        StashTable.Entry entry = stash.match(current);
        if (entry == null) {
            deny(player, german ? "§7Dafür gibt es kein Fach." : "§7There is no shelf for that.");
            return;
        }
        int put = stash.deposit(player, current);
        if (put <= 0) {
            deny(player, german ? "§7Das Fach ist voll." : "§7That shelf is full.");
            return;
        }
        ItemStack rest = current.clone();
        rest.setAmount(current.getAmount() - put);
        event.getClickedInventory().setItem(event.getSlot(), rest.getAmount() > 0 ? rest : null);
        sound(player, Sound.ITEM_BUNDLE_INSERT, 1.0f);
        if (holder.kind == StashHolder.Kind.CATEGORY) {
            if (holder.category != entry.category()) {
                ActionBarLane.show(player, "§7+§f" + number(put, german) + " §7" + stash.name(entry, german)
                        + " §8→ §f" + entry.category().name(german), 50);
            }
            refresh(player, holder);
        } else if (holder.kind == StashHolder.Kind.OVERVIEW) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline() && player.getOpenInventory().getTopInventory().getHolder() == holder) {
                    open(player);
                }
            });
        }
    }

    // ------------------------------------------------------------------------------------------------ waiting

    /** What waits for a full bag, forty stacks a page. */
    public void openWaiting(Player player, int page) {
        if (player == null) {
            return;
        }
        boolean german = StashService.german(player);
        List<ItemStack> waiting = stash.waiting(player);
        if (waiting.isEmpty()) {
            if (stash.unlocked(player)) {
                open(player);
            } else {
                player.closeInventory();
                ActionBarLane.show(player, german ? "§7Nichts wartet auf dich." : "§7Nothing waits for you.", 60);
            }
            return;
        }
        int pages = Math.max(1, (waiting.size() + PER_PAGE - 1) / PER_PAGE);
        int at = Math.max(0, Math.min(page, pages - 1));
        StashHolder holder = new StashHolder(player.getUniqueId(), StashHolder.Kind.WAITING, null, at);
        ItemStack[] items = new ItemStack[SIZE];
        Map<Integer, ChromePage.Mark> marks = new HashMap<>();
        for (int k = 0; k < PER_PAGE && at * PER_PAGE + k < waiting.size(); k++) {
            int slot = waitingSlot(k);
            items[slot] = waiting.get(at * PER_PAGE + k).clone();
            marks.put(slot, ChromePage.Mark.POCKET);
        }
        items[BACK] = back(german);
        marks.put(BACK, ChromePage.Mark.BUTTON);
        holder.actions.put(BACK, (viewer, click) -> {
            turn(viewer);
            if (stash.unlocked(viewer)) {
                open(viewer);
            } else {
                JournalBook.up(viewer, JournalPage.Chapter.CHARACTER);
            }
        });
        items[TAKE_ALL] = GuiItems.named(Material.HOPPER, german ? "§aAlles nehmen" : "§aTake all", List.of(
                german ? "§7Nimmt, was ins Inventar passt." : "§7Takes what fits into your bag.",
                german ? "§8Klick auf ein Item nimmt nur das." : "§8A click on an item takes just that."));
        marks.put(TAKE_ALL, ChromePage.Mark.SEAL);
        holder.actions.put(TAKE_ALL, (viewer, click) -> {
            takeAll(viewer);
            openWaiting(viewer, at);
        });
        if (at > 0) {
            items[PREV] = ChromePage.icon(GuiItems.named(Material.ARROW, german ? "§7Zurück" : "§7Back",
                    List.of((german ? "§7Seite §f" : "§7Page §f") + at)), ChromePage.PREV);
            marks.put(PREV, ChromePage.Mark.BUTTON);
            holder.actions.put(PREV, (viewer, click) -> {
                turn(viewer);
                openWaiting(viewer, at - 1);
            });
        }
        if (at < pages - 1) {
            items[NEXT] = ChromePage.icon(GuiItems.named(Material.ARROW, german ? "§7Weiter" : "§7Next",
                    List.of((german ? "§7Seite §f" : "§7Page §f") + (at + 2))), ChromePage.NEXT);
            marks.put(NEXT, ChromePage.Mark.BUTTON);
            holder.actions.put(NEXT, (viewer, click) -> {
                turn(viewer);
                openWaiting(viewer, at + 1);
            });
        }
        show(player, holder, "Stash · Waiting", WAITING_ORDER + at, -1, marks, items, german ? "Wartet" : "Waiting");
    }

    /** Waiting stacks fill the left page, then the right one; the spine stays free. */
    static int waitingSlot(int k) {
        int side = k / 20;
        int within = k % 20;
        return 9 * (within / 4) + (side == 0 ? 0 : 5) + within % 4;
    }

    /** The place in the waiting list of a slot on page {@code page}, or -1. */
    static int waitingIndex(int page, int slot) {
        if (slot < 0 || slot >= 45 || slot % 9 == 4) {
            return -1;
        }
        int row = slot / 9;
        int column = slot % 9;
        int k = column < 4 ? row * 4 + column : 20 + row * 4 + (column - 5);
        return page * PER_PAGE + k;
    }

    private void clickWaiting(Player player, StashHolder holder, int slot) {
        int index = waitingIndex(holder.page, slot);
        if (index < 0 || index >= stash.waiting(player).size()) {
            return;
        }
        if (stash.takeWaiting(player, index)) {
            sound(player, Sound.ITEM_BUNDLE_REMOVE_ONE, 1.1f);
        } else {
            deny(player, StashService.german(player) ? "§7Kein Platz im Inventar." : "§7No room in your bag.");
        }
        openWaiting(player, holder.page);
    }

    private void takeAll(Player player) {
        boolean german = StashService.german(player);
        boolean any = stash.takeAllWaiting(player);
        int left = stash.waitingCount(player);
        ActionBarLane.show(player, left == 0
                ? (german ? "§aAlles abgeholt." : "§aAll taken.")
                : any ? (german ? "§7Noch §f" + left + "§7 Items warten." : "§f" + left + "§7 items still wait.")
                : (german ? "§cKein Platz im Inventar." : "§cNo room in your bag."), 60);
        player.playSound(player.getLocation(), any ? Sound.ITEM_BUNDLE_DROP_CONTENTS : Sound.BLOCK_NOTE_BLOCK_BASS,
                SoundCategory.PLAYERS, 0.8f, 1.0f);
    }

    // ------------------------------------------------------------------------------------------------ shared

    private void flip(Player player, StashTable.Category category) {
        boolean german = StashService.german(player);
        StashService.Mode next = stash.mode(player, category) == StashService.Mode.STASH_FIRST
                ? StashService.Mode.INVENTORY_FIRST : StashService.Mode.STASH_FIRST;
        stash.setMode(player, category, next);
        String name = category.name(german);
        ActionBarLane.show(player, next == StashService.Mode.STASH_FIRST
                ? (german ? "§6" + name + "§7-Funde gehen jetzt zuerst in den Vorrat." : "§6" + name + "§7 finds now go to your Stash first.")
                : (german ? "§f" + name + "§7-Funde gehen jetzt zuerst ins Inventar." : "§f" + name + "§7 finds now go to your bag first."), 60);
        player.playSound(player.getLocation(), Sound.BLOCK_LEVER_CLICK, SoundCategory.PLAYERS, 0.6f,
                next == StashService.Mode.STASH_FIRST ? 1.2f : 0.9f);
    }

    private void putAll(Player player, StashTable.Category only) {
        boolean german = StashService.german(player);
        int put = stash.putAll(player, only);
        if (put <= 0) {
            deny(player, german ? "§7Nichts zum Einlagern (oder die Fächer sind voll)."
                    : "§7Nothing to put in (or the shelves are full).");
            return;
        }
        ActionBarLane.show(player, german ? "§7+§f" + number(put, german) + "§7 eingelagert."
                : "§7+§f" + number(put, german) + "§7 put in.", 50);
        sound(player, Sound.ITEM_BUNDLE_INSERT, 0.9f);
    }

    /** A sub-page of Character › Stash: the journal's leaf while the journal is on, else the kit page. */
    private void show(Player player, StashHolder holder, String label, int order, int pick,
                      Map<Integer, ChromePage.Mark> marks, ItemStack[] items, String plain) {
        boolean journal = JournalText.enabled();
        Inventory inventory;
        if (journal) {
            JournalPage.Leaf leaf = JournalPage.leaf(JournalPage.Chapter.CHARACTER, SIZE / 9, label).order(order);
            marks.forEach(leaf::mark);
            if (pick >= 0) {
                leaf.pick(pick);
            }
            inventory = Bukkit.createInventory(holder, SIZE, leaf.title());
        } else {
            inventory = Bukkit.createInventory(holder, SIZE, plain);
        }
        inventory.setContents(items);
        holder.inventory = inventory;
        if (journal) {
            player.openInventory(inventory);
        } else {
            ChromePage.open(player, inventory, ChromePage.Theme.STORAGE, plain, marks);
        }
    }

    private static ItemStack back(boolean german) {
        ItemStack item = GuiItems.named(Material.ARROW, german ? "§eZurück" : "§eBack",
                List.of(german ? "§7Zu: §fVorrat" : "§7To: §fStash"));
        return ChromePage.icon(item, ChromePage.BACK);
    }

    private static void glint(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setEnchantmentGlintOverride(true);
            item.setItemMeta(meta);
        }
    }

    static String number(long value, boolean german) {
        return NumberFormat.getIntegerInstance(german ? Locale.GERMAN : Locale.ENGLISH).format(value);
    }

    private static void deny(Player player, String why) {
        ActionBarLane.show(player, why, 50);
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, SoundCategory.PLAYERS, 0.5f, 0.7f);
    }

    private static void sound(Player player, Sound sound, float pitch) {
        player.playSound(player.getLocation(), sound, SoundCategory.PLAYERS, 0.7f, pitch);
    }

    private static void turn(Player player) {
        player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, SoundCategory.PLAYERS, 0.5f, 1.1f);
    }

    // ------------------------------------------------------------------------------------------------ events

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof StashHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player) || !holder.owner.equals(player.getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        if (event.getAction() == InventoryAction.COLLECT_TO_CURSOR || event.getClick() == ClickType.DOUBLE_CLICK) {
            // a double click would gather the page's pictures onto the cursor
            event.setCancelled(true);
            return;
        }
        Inventory clicked = event.getClickedInventory();
        if (clicked == null) {
            return;
        }
        if (clicked != event.getView().getTopInventory()) {
            // the bag stays the player's own; a shift-click puts the stack in
            if (event.isShiftClick()) {
                event.setCancelled(true);
                if (holder.kind != StashHolder.Kind.WAITING && stash.unlocked(player)) {
                    shiftIn(player, holder, event);
                }
            }
            return;
        }
        event.setCancelled(true);
        int slot = event.getSlot();
        BiConsumer<Player, ClickType> action = holder.actions.get(slot);
        if (action != null) {
            ClickType click = event.getClick();
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, SoundCategory.MASTER, 0.4f, 1.3f);
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline() && player.getOpenInventory().getTopInventory().getHolder() == holder) {
                    action.accept(player, click);
                }
            });
            return;
        }
        if (holder.kind == StashHolder.Kind.CATEGORY) {
            clickShelf(player, holder, event);
        } else if (holder.kind == StashHolder.Kind.WAITING) {
            clickWaiting(player, holder, slot);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof StashHolder)) {
            return;
        }
        int top = event.getView().getTopInventory().getSize();
        for (int raw : event.getRawSlots()) {
            if (raw < top) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        if (args.length > 0 && (args[0].equalsIgnoreCase("all") || args[0].equalsIgnoreCase("alles"))) {
            if (stash.waitingCount(player) > 0) {
                takeAll(player);
            } else {
                ActionBarLane.show(player, StashService.german(player) ? "§7Nichts wartet auf dich." : "§7Nothing waits for you.", 60);
            }
            return true;
        }
        open(player);
        return true;
    }
}
